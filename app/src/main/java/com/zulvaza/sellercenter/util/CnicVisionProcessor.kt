package com.zulvaza.sellercenter.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class CardQuad(
    val topLeft: NormalizedPoint,
    val topRight: NormalizedPoint,
    val bottomRight: NormalizedPoint,
    val bottomLeft: NormalizedPoint
) {
    fun orderedPoints(): List<NormalizedPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

data class CnicQualityReport(
    val meanLuma: Double,
    val blurScore: Double,
    val glareRatio: Double,
    val shadowImbalance: Double,
    val borderContrast: Double,
    val texturedQuadrants: Int,
    val isSteady: Boolean,
    val quadDetected: Boolean,
    val detectedQuad: CardQuad? = null,
    val signature: IntArray = IntArray(0)
) {
    val isTooDark: Boolean get() = meanLuma < 52.0
    val isOverExposed: Boolean get() = meanLuma > 212.0
    val isBlurry: Boolean get() = blurScore < 13.5
    val hasGlare: Boolean get() = glareRatio > 0.065
    val hasShadowIssue: Boolean get() = shadowImbalance > 74.0
    val lightingScoreOk: Boolean get() = !isTooDark && !isOverExposed && !hasGlare && !hasShadowIssue
    val sharpnessOk: Boolean get() = !isBlurry
}

data class ProcessedCnicPair(
    val originalCardBitmap: Bitmap,
    val enhancedCardBitmap: Bitmap,
    val originalJpegBytes: ByteArray,
    val enhancedJpegBytes: ByteArray,
    val usedQuad: CardQuad,
    val perspectiveCorrected: Boolean
)

/**
 * Pure-Kotlin/Android Computer Vision processor for Pakistani CNIC cards:
 * - Real-time Sobel gradient edge detection & 4-corner quadrilateral fitting
 * - Blur (Laplacian gradient variance), specular glare & quadrant shadow analysis
 * - True 4-point homography perspective rectification (`Matrix.setPolyToPoly`) to 85.6:54 ID-1 ratio
 * - Non-destructive enhancement generating OCR/display copy while preserving original card image
 */
object CnicVisionProcessor {

    const val CNIC_ASPECT_RATIO = 85.6f / 54.0f
    private const val RECTIFIED_WIDTH = 1370
    private const val RECTIFIED_HEIGHT = 864 // 1370 / (85.6/54) = 864.25

    fun analyzeCameraFrame(
        proxy: ImageProxy,
        rotationDegrees: Int,
        prevSignature: IntArray?
    ): CnicQualityReport {
        val plane = proxy.planes.firstOrNull()
            ?: return CnicQualityReport(120.0, 20.0, 0.0, 0.0, 0.0, 0, false, false)

        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val rawW = proxy.width
        val rawH = proxy.height
        if (rawW < 32 || rawH < 32) {
            return CnicQualityReport(120.0, 0.0, 0.0, 0.0, 0.0, 0, false, false)
        }

        // Downsample & orient Y luminance plane into upright portrait/display space [gridW x gridH]
        val rot = ((rotationDegrees % 360) + 360) % 360
        val uprightW = if (rot == 90 || rot == 270) rawH else rawW
        val uprightH = if (rot == 90 || rot == 270) rawW else rawH
        val gridW = 160
        val gridH = ((gridW.toFloat() * uprightH / uprightW.coerceAtLeast(1)).roundToInt()).coerceIn(90, 220)
        val luma = IntArray(gridW * gridH)

        for (gy in 0 until gridH) {
            val uy = (gy * uprightH) / gridH
            for (gx in 0 until gridW) {
                val ux = (gx * uprightW) / gridW
                val (sx, sy) = when (rot) {
                    90 -> uy to (rawH - 1 - ux)
                    180 -> (rawW - 1 - ux) to (rawH - 1 - uy)
                    270 -> (rawW - 1 - uy) to ux
                    else -> ux to uy
                }
                val offset = sy.coerceIn(0, rawH - 1) * rowStride + sx.coerceIn(0, rawW - 1)
                luma[gy * gridW + gx] = if (offset in 0 until buffer.limit()) {
                    buffer.get(offset).toInt() and 0xFF
                } else {
                    128
                }
            }
        }

        return analyzeLumaGrid(luma, gridW, gridH, prevSignature)
    }

    /**
     * Pure integer luminance-grid CV analyzer (also testable directly on JVM unit tests).
     */
    fun analyzeLumaGrid(
        luma: IntArray,
        w: Int,
        h: Int,
        prevSignature: IntArray?
    ): CnicQualityReport {
        require(luma.size == w * h && w >= 40 && h >= 40)

        // Expected default guide zone for computing interior quality metrics
        val guideL = (w * 0.06f).roundToInt().coerceIn(2, w - 10)
        val guideR = (w * 0.94f).roundToInt().coerceIn(guideL + 10, w - 2)
        val guideTop = ((h - (guideR - guideL) / CNIC_ASPECT_RATIO) / 2f).roundToInt().coerceIn(4, h - 20)
        val guideBot = (guideTop + ((guideR - guideL) / CNIC_ASPECT_RATIO)).roundToInt().coerceIn(guideTop + 12, h - 4)

        val quad = detectCnicQuadInLuma(luma, w, h, guideL, guideTop, guideR, guideBot)

        val evalL = quad?.let { (min(it.topLeft.x, it.bottomLeft.x) * w).roundToInt().coerceIn(2, w - 10) } ?: guideL
        val evalR = quad?.let { (max(it.topRight.x, it.bottomRight.x) * w).roundToInt().coerceIn(evalL + 10, w - 2) } ?: guideR
        val evalT = quad?.let { (min(it.topLeft.y, it.topRight.y) * h).roundToInt().coerceIn(2, h - 10) } ?: guideTop
        val evalB = quad?.let { (max(it.bottomLeft.y, it.bottomRight.y) * h).roundToInt().coerceIn(evalT + 10, h - 2) } ?: guideBot

        val midX = (evalL + evalR) / 2
        val midY = (evalT + evalB) / 2

        var lumaSum = 0L
        var glareCount = 0
        var laplacianAbsSum = 0L
        var sampleCount = 0
        val quadLumaSums = LongArray(4)
        val quadCounts = IntArray(4)
        val quadEdgeSums = LongArray(4)

        for (y in (evalT + 1) until (evalB - 1)) {
            val rowOff = y * w
            for (x in (evalL + 1) until (evalR - 1)) {
                val c = luma[rowOff + x]
                val l = luma[rowOff + x - 1]
                val r = luma[rowOff + x + 1]
                val u = luma[(y - 1) * w + x]
                val d = luma[(y + 1) * w + x]
                val lap = abs(4 * c - l - r - u - d)
                val grad = abs(c - r) + abs(c - d)
                lumaSum += c
                laplacianAbsSum += lap
                if (c >= 244) glareCount++
                sampleCount++

                val qIdx = (if (y >= midY) 2 else 0) + (if (x >= midX) 1 else 0)
                quadLumaSums[qIdx] += c.toLong()
                quadEdgeSums[qIdx] += grad.toLong()
                quadCounts[qIdx]++
            }
        }

        val count = sampleCount.coerceAtLeast(1)
        val meanLuma = lumaSum.toDouble() / count
        val blurScore = laplacianAbsSum.toDouble() / count
        val glareRatio = glareCount.toDouble() / count

        var minQuadLuma = 255.0
        var maxQuadLuma = 0.0
        var texturedQuads = 0
        for (q in 0..3) {
            val qc = quadCounts[q].coerceAtLeast(1)
            val qLuma = quadLumaSums[q].toDouble() / qc
            val qEdge = quadEdgeSums[q].toDouble() / qc
            if (qLuma < minQuadLuma) minQuadLuma = qLuma
            if (qLuma > maxQuadLuma) maxQuadLuma = qLuma
            if (qEdge >= 4.2) texturedQuads++
        }
        val shadowImbalance = maxQuadLuma - minQuadLuma

        // Border contrast across top & bottom boundaries of detected/guide quad
        var borderDiffSum = 0L
        var borderSamples = 0
        val pad = 4
        for (x in evalL..evalR step 2) {
            val tOut = luma[(evalT - pad).coerceIn(0, h - 1) * w + x]
            val tIn = luma[(evalT + pad).coerceIn(0, h - 1) * w + x]
            val bIn = luma[(evalB - pad).coerceIn(0, h - 1) * w + x]
            val bOut = luma[(evalB + pad).coerceIn(0, h - 1) * w + x]
            borderDiffSum += abs(tOut - tIn) + abs(bIn - bOut)
            borderSamples += 2
        }
        val borderContrast = borderDiffSum.toDouble() / borderSamples.coerceAtLeast(1)

        // Motion steadiness signature (8x5 grid inside region)
        val sigCols = 8
        val sigRows = 5
        val sig = IntArray(sigCols * sigRows)
        var sIdx = 0
        for (r in 0 until sigRows) {
            val sy = (evalT + ((evalB - evalT) * (r + 0.5f) / sigRows).toInt()).coerceIn(0, h - 1)
            for (c in 0 until sigCols) {
                val sx = (evalL + ((evalR - evalL) * (c + 0.5f) / sigCols).toInt()).coerceIn(0, w - 1)
                sig[sIdx++] = luma[sy * w + sx]
            }
        }
        val isSteady = if (prevSignature != null && prevSignature.size == sig.size) {
            var diff = 0
            for (i in sig.indices) diff += abs(sig[i] - prevSignature[i])
            (diff.toDouble() / sig.size) < 9.5
        } else {
            false
        }

        return CnicQualityReport(
            meanLuma = meanLuma,
            blurScore = blurScore,
            glareRatio = glareRatio,
            shadowImbalance = shadowImbalance,
            borderContrast = borderContrast,
            texturedQuadrants = texturedQuads,
            isSteady = isSteady,
            quadDetected = quad != null,
            detectedQuad = quad,
            signature = sig
        )
    }

    /**
     * Fits the 4 straight boundaries of a rectangular card around the target guide window
     * using radial gradient peaks and verifies convexity + ID-1 CNIC aspect ratio.
     */
    fun detectCnicQuadInLuma(
        luma: IntArray,
        w: Int,
        h: Int,
        guideL: Int,
        guideTop: Int,
        guideR: Int,
        guideBot: Int
    ): CardQuad? {
        val gW = (guideR - guideL).coerceAtLeast(24)
        val gH = (guideBot - guideTop).coerceAtLeast(16)
        val cx = (guideL + guideR) / 2
        val cy = (guideTop + guideBot) / 2

        // Scan 7 vertical columns for strongest top & bottom horizontal border edges
        val topPts = mutableListOf<Pair<Float, Float>>()
        val botPts = mutableListOf<Pair<Float, Float>>()
        val topSearchMinY = (guideTop - gH * 0.28f).roundToInt().coerceIn(2, cy - 8)
        val topSearchMaxY = (guideTop + gH * 0.25f).roundToInt().coerceIn(topSearchMinY + 4, cy - 4)
        val botSearchMinY = (guideBot - gH * 0.25f).roundToInt().coerceIn(cy + 4, h - 6)
        val botSearchMaxY = (guideBot + gH * 0.28f).roundToInt().coerceIn(botSearchMinY + 4, h - 3)

        for (step in 1..7) {
            val x = (guideL + gW * (step / 8f)).roundToInt().coerceIn(2, w - 3)
            var bestTopY = -1
            var bestTopGrad = 14
            for (y in topSearchMinY..topSearchMaxY) {
                val grad = abs(luma[(y - 2) * w + x] - luma[(y + 2) * w + x])
                if (grad > bestTopGrad) {
                    bestTopGrad = grad
                    bestTopY = y
                }
            }
            if (bestTopY >= 0) topPts += x.toFloat() to bestTopY.toFloat()

            var bestBotY = -1
            var bestBotGrad = 14
            for (y in botSearchMinY..botSearchMaxY) {
                val grad = abs(luma[(y - 2) * w + x] - luma[(y + 2) * w + x])
                if (grad > bestBotGrad) {
                    bestBotGrad = grad
                    bestBotY = y
                }
            }
            if (bestBotY >= 0) botPts += x.toFloat() to bestBotY.toFloat()
        }

        // Scan 5 horizontal rows for strongest left & right vertical border edges
        val leftPts = mutableListOf<Pair<Float, Float>>()
        val rightPts = mutableListOf<Pair<Float, Float>>()
        val leftSearchMinX = (guideL - gW * 0.14f).roundToInt().coerceIn(2, cx - 10)
        val leftSearchMaxX = (guideL + gW * 0.22f).roundToInt().coerceIn(leftSearchMinX + 4, cx - 4)
        val rightSearchMinX = (guideR - gW * 0.22f).roundToInt().coerceIn(cx + 4, w - 6)
        val rightSearchMaxX = (guideR + gW * 0.14f).roundToInt().coerceIn(rightSearchMinX + 4, w - 3)

        for (step in 1..5) {
            val y = (guideTop + gH * (step / 6f)).roundToInt().coerceIn(2, h - 3)
            var bestLeftX = -1
            var bestLeftGrad = 14
            for (x in leftSearchMinX..leftSearchMaxX) {
                val grad = abs(luma[y * w + (x - 2)] - luma[y * w + (x + 2)])
                if (grad > bestLeftGrad) {
                    bestLeftGrad = grad
                    bestLeftX = x
                }
            }
            if (bestLeftX >= 0) leftPts += bestLeftX.toFloat() to y.toFloat()

            var bestRightX = -1
            var bestRightGrad = 14
            for (x in rightSearchMinX..rightSearchMaxX) {
                val grad = abs(luma[y * w + (x - 2)] - luma[y * w + (x + 2)])
                if (grad > bestRightGrad) {
                    bestRightGrad = grad
                    bestRightX = x
                }
            }
            if (bestRightX >= 0) rightPts += bestRightX.toFloat() to y.toFloat()
        }

        if (topPts.size < 4 || botPts.size < 4 || leftPts.size < 3 || rightPts.size < 3) {
            return null
        }

        // Fit y = a*x + b for top/bottom, and x = c*y + d for left/right using trimmed least squares
        val topLine = fitHorizontalLine(topPts) ?: return null
        val botLine = fitHorizontalLine(botPts) ?: return null
        val leftLine = fitVerticalLine(leftPts) ?: return null
        val rightLine = fitVerticalLine(rightPts) ?: return null

        val tl = intersectHV(topLine, leftLine) ?: return null
        val tr = intersectHV(topLine, rightLine) ?: return null
        val br = intersectHV(botLine, rightLine) ?: return null
        val bl = intersectHV(botLine, leftLine) ?: return null

        val candidate = CardQuad(
            topLeft = NormalizedPoint((tl.first / w).coerceIn(0f, 1f), (tl.second / h).coerceIn(0f, 1f)),
            topRight = NormalizedPoint((tr.first / w).coerceIn(0f, 1f), (tr.second / h).coerceIn(0f, 1f)),
            bottomRight = NormalizedPoint((br.first / w).coerceIn(0f, 1f), (br.second / h).coerceIn(0f, 1f)),
            bottomLeft = NormalizedPoint((bl.first / w).coerceIn(0f, 1f), (bl.second / h).coerceIn(0f, 1f))
        )
        return if (isValidCardQuad(candidate)) candidate else null
    }

    fun isValidCardQuad(quad: CardQuad): Boolean {
        val pts = quad.orderedPoints()
        // Convexity check via signed cross products around polygon
        var sign = 0f
        for (i in 0 until 4) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % 4]
            val p2 = pts[(i + 2) % 4]
            val cross = (p1.x - p0.x) * (p2.y - p1.y) - (p1.y - p0.y) * (p2.x - p1.x)
            if (abs(cross) < 1e-4f) return false
            if (sign == 0f) sign = cross else if (sign * cross <= 0f) return false
        }

        // Area check (Shoelace formula)
        var area2 = 0f
        for (i in 0 until 4) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % 4]
            area2 += (p0.x * p1.y - p1.x * p0.y)
        }
        val area = abs(area2) * 0.5f
        if (area < 0.18f || area > 0.92f) return false

        val topW = hypot((quad.topRight.x - quad.topLeft.x).toDouble(), (quad.topRight.y - quad.topLeft.y).toDouble())
        val botW = hypot((quad.bottomRight.x - quad.bottomLeft.x).toDouble(), (quad.bottomRight.y - quad.bottomLeft.y).toDouble())
        val leftH = hypot((quad.bottomLeft.x - quad.topLeft.x).toDouble(), (quad.bottomLeft.y - quad.topLeft.y).toDouble())
        val rightH = hypot((quad.bottomRight.x - quad.topRight.x).toDouble(), (quad.bottomRight.y - quad.topRight.y).toDouble())
        if (leftH <= 0.12 || rightH <= 0.12 || topW <= 0.25 || botW <= 0.25) return false

        val avgRatio = ((topW + botW) / 2.0) / ((leftH + rightH) / 2.0)
        // Perspective tolerance around Pakistani CNIC aspect ratio (~1.585)
        return avgRatio in 1.18..2.15
    }

    private fun fitHorizontalLine(pts: List<Pair<Float, Float>>): Pair<Float, Float>? {
        val sortedY = pts.map { it.second }.sorted()
        val medianY = sortedY[sortedY.size / 2]
        val filtered = pts.filter { abs(it.second - medianY) <= 12f }
        if (filtered.size < 3) return null
        val n = filtered.size.toFloat()
        val sx = filtered.sumOf { it.first.toDouble() }.toFloat()
        val sy = filtered.sumOf { it.second.toDouble() }.toFloat()
        val sxx = filtered.sumOf { (it.first * it.first).toDouble() }.toFloat()
        val sxy = filtered.sumOf { (it.first * it.second).toDouble() }.toFloat()
        val denom = n * sxx - sx * sx
        val slope = if (abs(denom) > 1e-3f) ((n * sxy - sx * sy) / denom).coerceIn(-0.22f, 0.22f) else 0f
        val intercept = (sy - slope * sx) / n
        return slope to intercept
    }

    private fun fitVerticalLine(pts: List<Pair<Float, Float>>): Pair<Float, Float>? {
        val sortedX = pts.map { it.first }.sorted()
        val medianX = sortedX[sortedX.size / 2]
        val filtered = pts.filter { abs(it.first - medianX) <= 12f }
        if (filtered.size < 2) return null
        val n = filtered.size.toFloat()
        val sx = filtered.sumOf { it.first.toDouble() }.toFloat()
        val sy = filtered.sumOf { it.second.toDouble() }.toFloat()
        val syy = filtered.sumOf { (it.second * it.second).toDouble() }.toFloat()
        val sxy = filtered.sumOf { (it.first * it.second).toDouble() }.toFloat()
        val denom = n * syy - sy * sy
        val slope = if (abs(denom) > 1e-3f) ((n * sxy - sx * sy) / denom).coerceIn(-0.22f, 0.22f) else 0f
        val intercept = (sx - slope * sy) / n
        return slope to intercept
    }

    private fun intersectHV(hLine: Pair<Float, Float>, vLine: Pair<Float, Float>): Pair<Float, Float>? {
        val (a, b) = hLine // y = a*x + b
        val (c, d) = vLine // x = c*y + d
        val det = 1f - a * c
        if (abs(det) < 1e-3f) return null
        val y = (a * d + b) / det
        val x = c * y + d
        return x to y
    }

    /**
     * Converts preview-normalized quad (after FILL_CENTER camera-to-view projection) or fallback guide box
     * directly to bitmap pixel coordinates and applies 4-point projective homography to `1370x864` (85.6:54).
     * Returns both unmodified original crop bytes and a brightness/contrast-enhanced OCR/preview copy.
     */
    fun rectifyAndEnhanceCard(
        fullCameraBitmap: Bitmap,
        previewWidthPx: Int,
        previewHeightPx: Int,
        topOffsetPx: Float,
        detectedViewQuad: CardQuad?
    ): ProcessedCnicPair {
        val bmpW = fullCameraBitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = fullCameraBitmap.height.toFloat().coerceAtLeast(1f)

        val fallbackViewQuad = computeGuideQuadInView(previewWidthPx, previewHeightPx, topOffsetPx)
        val targetViewQuad = detectedViewQuad ?: fallbackViewQuad
        val usedPerspective = detectedViewQuad != null

        val srcPoints: FloatArray = if (previewWidthPx > 0 && previewHeightPx > 0) {
            val viewW = previewWidthPx.toFloat()
            val viewH = previewHeightPx.toFloat()
            val scale = max(viewW / bmpW, viewH / bmpH)
            val offsetX = (viewW - bmpW * scale) / 2f
            val offsetY = (viewH - bmpH * scale) / 2f
            fun toBmp(pt: NormalizedPoint): Pair<Float, Float> {
                val vx = pt.x * viewW
                val vy = pt.y * viewH
                return ((vx - offsetX) / scale).coerceIn(0f, bmpW - 1f) to
                    ((vy - offsetY) / scale).coerceIn(0f, bmpH - 1f)
            }
            val p0 = toBmp(targetViewQuad.topLeft)
            val p1 = toBmp(targetViewQuad.topRight)
            val p2 = toBmp(targetViewQuad.bottomRight)
            val p3 = toBmp(targetViewQuad.bottomLeft)
            floatArrayOf(
                p0.first, p0.second,
                p1.first, p1.second,
                p2.first, p2.second,
                p3.first, p3.second
            )
        } else {
            val cropW = bmpW * 0.88f
            val cropH = cropW / CNIC_ASPECT_RATIO
            val left = (bmpW - cropW) / 2f
            val top = ((bmpH - cropH) / 2f).coerceAtLeast(0f)
            floatArrayOf(
                left, top,
                left + cropW, top,
                left + cropW, (top + cropH).coerceAtMost(bmpH),
                left, (top + cropH).coerceAtMost(bmpH)
            )
        }

        val dstPoints = floatArrayOf(
            0f, 0f,
            RECTIFIED_WIDTH.toFloat(), 0f,
            RECTIFIED_WIDTH.toFloat(), RECTIFIED_HEIGHT.toFloat(),
            0f, RECTIFIED_HEIGHT.toFloat()
        )

        val rectifiedOriginal = Bitmap.createBitmap(RECTIFIED_WIDTH, RECTIFIED_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rectifiedOriginal)
        val matrix = Matrix().apply {
            setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(fullCameraBitmap, matrix, paint)

        val enhancedBitmap = createEnhancedDisplayAndOcrCopy(rectifiedOriginal)

        val origBaos = ByteArrayOutputStream()
        rectifiedOriginal.compress(Bitmap.CompressFormat.JPEG, 97, origBaos)
        val origBytes = origBaos.toByteArray()

        val enhBaos = ByteArrayOutputStream()
        enhancedBitmap.compress(Bitmap.CompressFormat.JPEG, 96, enhBaos)
        val enhBytes = enhBaos.toByteArray()

        return ProcessedCnicPair(
            originalCardBitmap = rectifiedOriginal,
            enhancedCardBitmap = enhancedBitmap,
            originalJpegBytes = origBytes,
            enhancedJpegBytes = enhBytes,
            usedQuad = targetViewQuad,
            perspectiveCorrected = usedPerspective
        )
    }

    fun computeGuideQuadInView(
        viewWidthPx: Int,
        viewHeightPx: Int,
        topOffsetPx: Float
    ): CardQuad {
        val w = viewWidthPx.toFloat().coerceAtLeast(100f)
        val h = viewHeightPx.toFloat().coerceAtLeast(100f)
        val frameW = w * 0.88f
        val frameH = frameW / CNIC_ASPECT_RATIO
        val l = ((w - frameW) / 2f) / w
        val r = ((w + frameW) / 2f) / w
        val t = (((h - frameH) / 2f - topOffsetPx) / h).coerceIn(0.05f, 0.90f)
        val b = (((h + frameH) / 2f - topOffsetPx) / h).coerceIn(t + 0.08f, 0.96f)
        return CardQuad(
            topLeft = NormalizedPoint(l, t),
            topRight = NormalizedPoint(r, t),
            bottomRight = NormalizedPoint(r, b),
            bottomLeft = NormalizedPoint(l, b)
        )
    }

    /**
     * Produces a contrast- and brightness-normalized bitmap for crisp preview & OCR
     * without mutating the original bitmap pixels.
     */
    fun createEnhancedDisplayAndOcrCopy(source: Bitmap): Bitmap {
        return runCatching {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            // Sample average luma to compute adaptive brightness lift
            var sum = 0L
            var n = 0
            val sx = (source.width / 24).coerceAtLeast(1)
            val sy = (source.height / 16).coerceAtLeast(1)
            for (y in 0 until source.height step sy) {
                for (x in 0 until source.width step sx) {
                    val p = source.getPixel(x, y)
                    sum += (((p shr 16) and 0xFF) * 3 + ((p shr 8) and 0xFF) * 6 + (p and 0xFF)) / 10
                    n++
                }
            }
            val avg = (sum.toFloat() / n.coerceAtLeast(1))
            val brightnessLift = ((134f - avg) * 0.35f).coerceIn(-14f, 22f)
            val contrast = 1.12f
            val translate = (-0.5f * contrast + 0.5f) * 255f + brightnessLift
            val matrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(matrix)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)
            out
        }.getOrElse { source }
    }
}
