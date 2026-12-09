package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.remote.ZulvazaHttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.Locale

object PushEventBus {
    private val _incomingEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val incomingEvents: SharedFlow<String> = _incomingEvents.asSharedFlow()

    fun emitEvent(eventKey: String) {
        _incomingEvents.tryEmit(eventKey)
    }
}

object NotificationHelper {
    const val CHANNEL_ID = "seller_center_updates"
    const val CHANNEL_NAME = "Seller Center updates"
    const val CHANNEL_DESC = "Product reviews, seller verification status, device security alerts, and app releases"
    const val EXTRA_NOTIFICATION_PATH = "extra_notification_path"
    const val TOPIC_SELLER_CENTER = "seller-center"

    private const val LEGACY_CHANNEL_ID = "zulvaza_seller_alerts"
    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
    private const val MAX_IMAGE_DIMENSION_PX = 1024

    val ALLOWLISTED_PATHS: Set<String> = setOf(
        "/products",
        "/settings/verification",
        "/settings/devices",
        "/notifications",
        "/app-update"
    )

    private val imageHttpClient by lazy {
        ZulvazaHttpClientFactory.create(
            connectTimeoutSec = 5L,
            readTimeoutSec = 8L,
            writeTimeoutSec = 5L,
            pingIntervalSec = 0L
        )
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                        enableLights(true)
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sanitizeAllowlistedPath(rawPath: String?): String? {
        val trimmed = rawPath?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        if (trimmed.contains("://")) return null
        val withoutQuery = trimmed.substringBefore('?').substringBefore('#').trimEnd('/')
        val normalized = if (withoutQuery.startsWith("/")) withoutQuery else "/$withoutQuery"
        val lower = normalized.lowercase(Locale.US)
        return if (lower in ALLOWLISTED_PATHS) lower else null
    }

    fun buildNotificationDedupeKey(
        eventKey: String?,
        eventId: String?,
        versionCode: String?,
        title: String?,
        body: String?
    ): String {
        val cleanEventKey = eventKey?.trim().orEmpty().lowercase(Locale.US).ifBlank { "general" }
        if (cleanEventKey == "app_update_available") {
            val ver = versionCode?.trim()?.takeIf { it.isNotBlank() }
                ?: eventId?.trim()?.takeIf { it.isNotBlank() }
                ?: title?.trim().orEmpty()
            return "$cleanEventKey:$ver"
        }
        val identifier = eventId?.trim()?.takeIf { it.isNotBlank() }
            ?: "${title?.trim().orEmpty()}:${body?.trim().orEmpty()}"
        return "$cleanEventKey:$identifier"
    }

    suspend fun fetchBoundedImageBitmap(imageUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        val cleanUrl = imageUrl?.trim().orEmpty()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) return@withContext null

        val bytes = runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("Cache-Control", "no-store")
                .get()
                .build()
            imageHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                val contentLength = body.contentLength()
                if (contentLength > MAX_IMAGE_BYTES) return@use null
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) return@use null
                        out.write(buf, 0, read)
                    }
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return@withContext null

        if (bytes.isEmpty()) return@withContext null
        return@withContext decodeDownsampledBitmap(bytes, MAX_IMAGE_DIMENSION_PX)
    }

    private fun decodeDownsampledBitmap(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val width = boundsOpts.outWidth
            val height = boundsOpts.outHeight
            if (width <= 0 || height <= 0) return null

            var sampleSize = 1
            while ((width / sampleSize) > maxDimPx || (height / sampleSize) > maxDimPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }.getOrNull()
    }

    fun postPushNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        routePath: String?,
        productBitmap: Bitmap? = null
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val safePath = sanitizeAllowlistedPath(routePath) ?: "/notifications"
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_PATH, safePath)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicFallback = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_zulvaza)
            .setColor(0xFFFF5A1F.toInt())
            .setContentTitle("Seller Center")
            .setContentText("You have a new seller notification")
            .build()

        val style: NotificationCompat.Style = if (productBitmap != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(productBitmap)
                .setBigContentTitle(title)
                .setSummaryText(body)
                .bigLargeIcon(null as Bitmap?)
        } else {
            NotificationCompat.BigTextStyle().bigText(body)
        }

        runCatching {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_zulvaza)
                .setColor(0xFFFF5A1F.toInt())
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(style)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicFallback)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
