package com.zulvaza.sellercenter.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.SubcomposeAsyncImage
import com.zulvaza.sellercenter.ui.icons.BrokenImage
import com.zulvaza.sellercenter.ui.icons.PlayCircle
import com.zulvaza.sellercenter.ui.theme.LocalThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale


sealed class ProductMediaSlide {
    data class Photo(val url: String?, val isUploading: Boolean = false) : ProductMediaSlide()
    data class Video(val url: String, val isUploading: Boolean = false) : ProductMediaSlide()
}

private data class VideoPreviewMeta(
    val thumbnail: Bitmap? = null,
    val durationLabel: String? = null,
    val width: Int = 0,
    val height: Int = 0
) {
    val resolutionLabel: String?
        get() = if (width > 0 && height > 0) "$width × $height" else null
}

@Composable
private fun rememberVideoPreviewMeta(videoUrl: String): VideoPreviewMeta {
    val context = LocalContext.current
    var meta by remember(videoUrl) { mutableStateOf(VideoPreviewMeta()) }

    LaunchedEffect(videoUrl) {
        val loaded = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                if (videoUrl.startsWith("content://", ignoreCase = true) ||
                    videoUrl.startsWith("file://", ignoreCase = true)
                ) {
                    retriever.setDataSource(context, Uri.parse(videoUrl))
                } else {
                    retriever.setDataSource(videoUrl, emptyMap())
                }
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                val durationLabel = if (durationMs > 0L) {
                    val totalSec = (durationMs / 1000L).coerceAtLeast(1L)
                    val mins = totalSec / 60L
                    val secs = totalSec % 60L
                    String.format(Locale.US, "%d:%02d", mins, secs)
                } else {
                    null
                }
                val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val (trueW, trueH) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
                val frame = runCatching {
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()
                VideoPreviewMeta(
                    thumbnail = frame,
                    durationLabel = durationLabel,
                    width = trueW.takeIf { it > 0 } ?: (frame?.width ?: 0),
                    height = trueH.takeIf { it > 0 } ?: (frame?.height ?: 0)
                )
            } catch (_: Exception) {
                VideoPreviewMeta()
            } finally {
                runCatching { retriever.release() }
            }
        }
        meta = loaded
    }
    return meta
}

@Composable
fun SignedRemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onIntrinsicSize: ((Int, Int) -> Unit)? = null
) {
    if (url.isNullOrBlank()) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            ShimmerBox(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
        }
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onSuccess = { state ->
                val d = state.result.drawable
                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                    onIntrinsicSize?.invoke(d.intrinsicWidth, d.intrinsicHeight)
                }
            },
            loading = {
                ShimmerBox(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            modifier = modifier
        )
    }
}

@Composable
fun ProductMediaGallery(
    imageUrls: List<String?>,
    videoUrl: String? = null,
    modifier: Modifier = Modifier,
    uploadedPhotoCount: Int = imageUrls.size,
    isVideoUploading: Boolean = false,
    showCoverBadge: Boolean = false,
    onRemovePhoto: ((Int) -> Unit)? = null,
    onRemoveVideo: (() -> Unit)? = null,
    heroOverlay: (@Composable () -> Unit)? = null
) {
    val slides = remember(imageUrls, uploadedPhotoCount, videoUrl, isVideoUploading) {
        buildList {
            imageUrls.forEachIndexed { idx, url ->
                add(ProductMediaSlide.Photo(url = url, isUploading = idx >= uploadedPhotoCount))
            }
            if (!videoUrl.isNullOrBlank()) {
                add(ProductMediaSlide.Video(url = videoUrl, isUploading = isVideoUploading))
            }
        }
    }

    if (slides.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("No product media yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val thumbListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val videoMeta = if (!videoUrl.isNullOrBlank()) rememberVideoPreviewMeta(videoUrl) else null
    val isEditable = onRemovePhoto != null || onRemoveVideo != null
    val photoResolutions = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    var fullScreenPhotoIndex by remember { mutableStateOf<Int?>(null) }
    var fullScreenVideoUrl by remember { mutableStateOf<String?>(null) }

    val activeFullScreenPhotoIdx = fullScreenPhotoIndex
    if (activeFullScreenPhotoIdx != null) {
        val validPhotoUrls = imageUrls.filterNotNull().filter { it.isNotBlank() }
        if (validPhotoUrls.isNotEmpty()) {
            FullScreenImagePreviewDialog(
                imageUrls = validPhotoUrls,
                initialIndex = activeFullScreenPhotoIdx.coerceIn(0, validPhotoUrls.lastIndex),
                knownResolutions = photoResolutions,
                onDismiss = { fullScreenPhotoIndex = null }
            )
        }
    }

    val activeFullScreenVideo = fullScreenVideoUrl
    if (activeFullScreenVideo != null) {
        FullScreenVideoPreviewDialog(
            videoUrl = activeFullScreenVideo,
            initialWidth = videoMeta?.width ?: 0,
            initialHeight = videoMeta?.height ?: 0,
            onDismiss = { fullScreenVideoUrl = null }
        )
    }

    LaunchedEffect(slides.size) {
        if (pagerState.currentPage >= slides.size) {
            runCatching { pagerState.scrollToPage((slides.size - 1).coerceAtLeast(0)) }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (slides.size > 1) {
            runCatching { thumbListState.animateScrollToItem(pagerState.currentPage) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Large Hero Swipeable Preview — ContentScale.Fit preserves exact native resolution & framing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E1420))
                .testTag("product_media_gallery_hero")
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (val slide = slides[page]) {
                    is ProductMediaSlide.Photo -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(enabled = !slide.isUploading && !slide.url.isNullOrBlank()) {
                                    fullScreenPhotoIndex = page
                                }
                                .testTag("gallery_hero_photo_$page")
                        ) {
                            SignedRemoteImage(
                                url = slide.url,
                                contentDescription = "Product image ${page + 1} — tap to preview full screen",
                                contentScale = ContentScale.Fit,
                                onIntrinsicSize = { w, h -> photoResolutions[page] = w to h },
                                modifier = Modifier.fillMaxSize()
                            )
                            val res = photoResolutions[page]
                            if (res != null && !slide.isUploading) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.62f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${res.first} × ${res.second}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (slide.isUploading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }

                    is ProductMediaSlide.Video -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0E1726))
                                .clickable(enabled = !slide.isUploading) {
                                    fullScreenVideoUrl = slide.url
                                }
                                .testTag("product_gallery_video_play"),
                            contentAlignment = Alignment.Center
                        ) {
                            val thumbBitmap = videoMeta?.thumbnail
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap.asImageBitmap(),
                                    contentDescription = "Product video preview — tap to play full screen",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f))
                            )
                            if (slide.isUploading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.58f),
                                    border = BorderStroke(2.dp, Color.White),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play product video full screen",
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                            }
                            val videoMetaBadge = listOfNotNull(
                                videoMeta?.durationLabel,
                                videoMeta?.resolutionLabel
                            ).joinToString(" • ")
                            if (videoMetaBadge.isNotBlank()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = videoMetaBadge,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (heroOverlay != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    heroOverlay()
                }
            }

            // Bottom-right dark counter pill (e.g. 1/5)
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Text(
                    text = "${(pagerState.currentPage + 1).coerceAtMost(slides.size)}/${slides.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Single Bottom Horizontal Thumbnail Strip (Active Blue Border + Optional Cross Remove Buttons)
        if (slides.size > 1 || isEditable) {
            LazyRow(
                state = thumbListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_media_gallery_thumbs")
            ) {
                itemsIndexed(slides) { idx, slide ->
                    val selected = idx == pagerState.currentPage
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        label = "thumbBorder"
                    )
                    val borderWidth = if (selected) 2.5.dp else 1.dp

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage(idx)
                                }
                            }
                            .testTag("gallery_thumb_$idx")
                    ) {
                        when (slide) {
                            is ProductMediaSlide.Photo -> {
                                SignedRemoteImage(
                                    url = slide.url,
                                    contentDescription = "Thumbnail ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (slide.isUploading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (showCoverBadge && idx == 0 && !slide.isUploading) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(bottomEnd = 8.dp),
                                        modifier = Modifier.align(Alignment.TopStart)
                                    ) {
                                        Text(
                                            text = "Cover",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (onRemovePhoto != null && !slide.isUploading) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                            .clickable { onRemovePhoto(idx) }
                                            .testTag("gallery_remove_photo_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove photo ${idx + 1}",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            is ProductMediaSlide.Video -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF1F2937)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val thumbBitmap = videoMeta?.thumbnail
                                    if (thumbBitmap != null) {
                                        Image(
                                            bitmap = thumbBitmap.asImageBitmap(),
                                            contentDescription = "Video thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.36f))
                                    )
                                    if (slide.isUploading) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.48f),
                                            border = BorderStroke(1.5.dp, Color.White),
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Video slide",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(5.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = videoMeta?.durationLabel ?: "VIDEO",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (onRemoveVideo != null && !slide.isUploading) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.72f))
                                                .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                                .clickable { onRemoveVideo() }
                                                .testTag("gallery_remove_video"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove video",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductImageCarousel(
    imageUrls: List<String?>,
    videoUrl: String? = null,
    modifier: Modifier = Modifier
) {
    ProductMediaGallery(
        imageUrls = imageUrls,
        videoUrl = videoUrl,
        modifier = modifier
    )
}

@OptIn(UnstableApi::class)
@Composable
fun ProductVideoPlayer(
    videoUrl: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false
) {
    val context = LocalContext.current
    var videoAspectRatio by remember(videoUrl) { mutableFloatStateOf(16f / 9f) }

    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
            prepare()
            playWhenReady = autoPlay
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    videoAspectRatio = ratio.coerceIn(0.6f, 2.2f)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A0C10),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(videoAspectRatio)
            .heightIn(min = 180.dp, max = 380.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A1120))
        )
    }
}

@Composable
fun VideoUploadThumbnailCard(
    localUri: Uri?,
    uploadedPath: String?,
    progress: Float,
    isUploading: Boolean,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(preset.ribbonBottom, preset.ribbonMid)
                )
            )
    ) {
        if (isUploading) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0.05f, 1f))
                    .background(Color.White.copy(alpha = 0.22f))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (uploadedPath != null && !isUploading) Icons.Default.CheckCircle else Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = if (uploadedPath != null && !isUploading) Color(0xFF4ADE80) else Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isUploading -> "Uploading product video..."
                        uploadedPath != null -> "Product video ready"
                        localUri != null -> "Video selected"
                        else -> "Required product video"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        isUploading -> "${(progress * 100).toInt()}% uploaded to ZULVAZA Media"
                        uploadedPath != null -> uploadedPath.substringAfterLast('/')
                        else -> "Tap to select a short showcase video (MP4)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
                if (isUploading) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun FullScreenImagePreviewDialog(
    imageUrls: List<String>,
    initialIndex: Int = 0,
    knownResolutions: Map<Int, Pair<Int, Int>> = emptyMap(),
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val pagerState = rememberPagerState(
            initialPage = initialIndex.coerceIn(0, (imageUrls.size - 1).coerceAtLeast(0)),
            pageCount = { imageUrls.size }
        )
        val liveResolutions = remember { mutableStateMapOf<Int, Pair<Int, Int>>().apply { putAll(knownResolutions) } }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_image_preview_dialog")
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.4f
                                    }
                                }
                            )
                        }
                        .pointerInput(page, scale) {
                            if (scale > 1.05f) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    offset = if (newScale > 1.05f) offset + pan else Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SignedRemoteImage(
                        url = imageUrls[page],
                        contentDescription = "Full screen image ${page + 1}",
                        contentScale = ContentScale.Fit,
                        onIntrinsicSize = { w, h -> liveResolutions[page] = w to h },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50)
                ) {
                    val activeRes = liveResolutions[pagerState.currentPage]
                    val label = buildString {
                        append("${pagerState.currentPage + 1}/${imageUrls.size}")
                        if (activeRes != null) {
                            append("  •  ${activeRes.first} × ${activeRes.second}")
                        }
                    }
                    Text(
                        text = label,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .testTag("fullscreen_image_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close image preview",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FullScreenVideoPreviewDialog(
    videoUrl: String,
    initialWidth: Int = 0,
    initialHeight: Int = 0,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val context = LocalContext.current
        var videoWidth by remember(videoUrl) { mutableIntStateOf(initialWidth) }
        var videoHeight by remember(videoUrl) { mutableIntStateOf(initialHeight) }

        val exoPlayer = remember(videoUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
                prepare()
                playWhenReady = true
            }
        }

        DisposableEffect(exoPlayer) {
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoWidth = videoSize.width
                        videoHeight = videoSize.height
                    }
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_video_preview_dialog")
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50)
                ) {
                    val label = if (videoWidth > 0 && videoHeight > 0) {
                        "Video  •  $videoWidth × $videoHeight"
                    } else {
                        "Video Preview"
                    }
                    Text(
                        text = label,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .testTag("fullscreen_video_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close video preview",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

