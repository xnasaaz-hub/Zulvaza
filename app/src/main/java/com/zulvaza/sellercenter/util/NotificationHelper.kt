package com.zulvaza.sellercenter.util

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.MainActivity
import com.zulvaza.sellercenter.R
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.model.SellerNotificationItem
import com.zulvaza.sellercenter.data.remote.ZulvazaHttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    const val DOWNLOAD_CHANNEL_ID = "app_update_download"
    const val DOWNLOAD_CHANNEL_NAME = "App update downloads"
    const val DOWNLOAD_CHANNEL_DESC = "Silent download progress for ZULVAZA Seller Center updates"
    const val UPDATE_DOWNLOAD_NOTIFICATION_ID = 90_421
    const val EXTRA_NOTIFICATION_PATH = "extra_notification_path"
    const val TOPIC_SELLER_CENTER = "seller-center"

    private const val LEGACY_CHANNEL_ID = "zulvaza_seller_alerts"
    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
    private const val MAX_IMAGE_DIMENSION_PX = 1024
    private const val MAX_SERVER_SYNC_AGE_SEC = 7L * 24L * 3600L
    private const val MAX_SERVER_SYNC_BURST = 5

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
                        setShowBadge(true)
                    }
                    manager.createNotificationChannel(channel)
                }
                if (manager.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                    val downloadChannel = NotificationChannel(
                        DOWNLOAD_CHANNEL_ID,
                        DOWNLOAD_CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = DOWNLOAD_CHANNEL_DESC
                        enableLights(false)
                        enableVibration(false)
                        setSound(null, null)
                        setShowBadge(false)
                    }
                    manager.createNotificationChannel(downloadChannel)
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

    fun areSystemNotificationsReady(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        val appEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
        if (!appEnabled) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ensureChannel(context)
            val channelBlocked = runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = manager?.getNotificationChannel(CHANNEL_ID)
                channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE
            }.getOrDefault(false)
            if (channelBlocked) return false
        }
        return true
    }

    fun openAppNotificationSettings(context: Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(fallback)
            }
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

    @Suppress("DEPRECATION")
    fun getInstalledVersionCode(context: Context): Long {
        val pkgInfo = runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                pm.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
        return pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
            ?: BuildConfig.VERSION_CODE.toLong()
    }

    fun isAppUpdateVersionNewer(rawVersionCode: String?, installedVersionCode: Long): Boolean {
        val parsed = rawVersionCode?.trim()?.filter { it.isDigit() }?.toLongOrNull() ?: return false
        return parsed > installedVersionCode
    }

    fun extractVersionCodeFromText(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        val match = Regex("\\b(?:build|code|vcode)\\s*[:#]?\\s*(\\d{1,6})\\b", RegexOption.IGNORE_CASE)
            .find(text)
        return match?.groupValues?.getOrNull(1)?.toLongOrNull()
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
    ): Boolean {
        ensureChannel(context)
        if (!areSystemNotificationsReady(context)) return false

        val safeTitle = title.trim().ifBlank { "ZULVAZA Seller Center" }
        val safeBody = body.trim()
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
            .setContentTitle("ZULVAZA Seller Center")
            .setContentText("You have a new seller notification")
            .build()

        val style: NotificationCompat.Style = if (productBitmap != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(productBitmap)
                .setBigContentTitle(safeTitle)
                .setSummaryText(safeBody)
                .bigLargeIcon(null as Bitmap?)
        } else {
            NotificationCompat.BigTextStyle().bigText(safeBody)
        }

        return runCatching {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_zulvaza)
                .setColor(0xFFFF5A1F.toInt())
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setStyle(style)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVibrate(longArrayOf(0L, 220L, 120L, 220L))
                .setOnlyAlertOnce(false)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicFallback)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    /**
     * Fallback dispatcher: converts unread recent server inbox notifications into native Android
     * status-bar/shade notifications when they haven't already been shown on this device (for
     * example if FCM was delayed/throttled by OEM battery rules or token sync lagged).
     */
    suspend fun dispatchUnreadServerNotifications(
        context: Context,
        sessionStore: SessionStore,
        userId: String,
        items: List<SellerNotificationItem>,
        fetchImages: Boolean = true
    ): Int {
        if (userId.isBlank() || items.isEmpty()) return 0
        if (!areSystemNotificationsReady(context)) return 0

        val nowEpochSec = System.currentTimeMillis() / 1000L
        var unparsedCount = 0
        val recentUnread = items
            .asSequence()
            .filter { !it.isRead && (it.heading.isNotBlank() || it.message.isNotBlank()) }
            .filter { item ->
                val createdEpoch = Formatters.parseIsoEpochSec(item.createdAt)
                if (createdEpoch > 0L) {
                    (nowEpochSec - createdEpoch) <= MAX_SERVER_SYNC_AGE_SEC
                } else {
                    unparsedCount++
                    unparsedCount <= 3
                }
            }
            .take(MAX_SERVER_SYNC_BURST)
            .toList()
            .asReversed()

        val installedVersionCode = getInstalledVersionCode(context)
        var postedCount = 0
        for (item in recentUnread) {
            val eventKey = item.eventKey.raw.trim().lowercase(Locale.US)
            val isAppUpdateEvent = eventKey == "app_update_available" ||
                item.path?.trim()?.equals("/app-update", ignoreCase = true) == true
            val explicitEventId = item.extraData["event_id"]?.trim()?.takeIf { it.isNotBlank() }
            val versionCode = item.extraData["version_code"]?.trim()?.takeIf { it.isNotBlank() }
                ?: item.extraData["versionCode"]?.trim()?.takeIf { it.isNotBlank() }
                ?: if (isAppUpdateEvent) {
                    extractVersionCodeFromText("${item.heading} ${item.message}")?.toString()
                } else null
            val title = item.heading.trim().ifBlank { "ZULVAZA Seller Center" }
            val body = item.message.trim()

            // Never post an app-update alert unless version_code is strictly newer than the installed APK
            if (isAppUpdateEvent && !isAppUpdateVersionNewer(versionCode, installedVersionCode)) {
                continue
            }

            val primaryKey = buildNotificationDedupeKey(
                eventKey = if (isAppUpdateEvent) "app_update_available" else eventKey,
                eventId = explicitEventId ?: item.id,
                versionCode = versionCode,
                title = title,
                body = body
            )
            val fallbackContentKey = if (explicitEventId == null) {
                buildNotificationDedupeKey(
                    eventKey = if (isAppUpdateEvent) "app_update_available" else eventKey,
                    eventId = null,
                    versionCode = versionCode,
                    title = title,
                    body = body
                )
            } else {
                null
            }
            val keysToCheck = listOfNotNull(primaryKey, fallbackContentKey)

            // Dedupe both per-user and device-wide so logging into another account on this phone
            // never re-fires already-shown update/device notifications.
            if (sessionStore.hasAnyPushDedupe(userId, keysToCheck) ||
                sessionStore.hasAnyPushDedupe(SessionStore.DEVICE_PUSH_SCOPE, keysToCheck)
            ) {
                continue
            }

            val bitmap = if (fetchImages && !item.imageUrl.isNullOrBlank()) {
                withTimeoutOrNull(3_500L) {
                    fetchBoundedImageBitmap(item.imageUrl)
                }
            } else {
                null
            }

            val notifScope = if (isAppUpdateEvent) SessionStore.DEVICE_PUSH_SCOPE else userId
            val notificationId = "$notifScope:$primaryKey".hashCode()
            val posted = postPushNotification(
                context = context,
                notificationId = notificationId,
                title = title,
                body = body,
                routePath = item.path ?: "/notifications",
                productBitmap = bitmap
            )
            if (posted) {
                sessionStore.recordPushDedupeKeys(userId, keysToCheck)
                if (isAppUpdateEvent) {
                    sessionStore.recordPushDedupeKeys(SessionStore.DEVICE_PUSH_SCOPE, keysToCheck)
                } else if (fallbackContentKey != null) {
                    sessionStore.recordPushDedupeKeys(SessionStore.DEVICE_PUSH_SCOPE, listOf(fallbackContentKey))
                }
                postedCount++
            }
        }
        return postedCount
    }

    fun showUpdateDownloadProgress(
        context: Context,
        percent: Int,
        indeterminate: Boolean = false
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val clampedPct = percent.coerceIn(0, 100)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_PATH, "/app-update")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_DOWNLOAD_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_zulvaza)
                .setColor(0xFFFF5A1F.toInt())
                .setContentTitle("Downloading new version")
                .setContentText(if (indeterminate) "Starting..." else "$clampedPct%")
                .setProgress(100, clampedPct, indeterminate)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(UPDATE_DOWNLOAD_NOTIFICATION_ID, builder.build())
        }
    }

    fun showUpdateReadyNotification(
        context: Context,
        versionName: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_PATH, "/app-update")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_DOWNLOAD_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cleanVersion = versionName.trim().removePrefix("v").ifBlank { "latest" }

        runCatching {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_zulvaza)
                .setColor(0xFFFF5A1F.toInt())
                .setContentTitle("Update ready to install")
                .setContentText("ZULVAZA Seller Center v$cleanVersion is ready. Tap to install.")
                .setOngoing(false)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(UPDATE_DOWNLOAD_NOTIFICATION_ID, builder.build())
        }
    }

    fun cancelUpdateDownloadNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(UPDATE_DOWNLOAD_NOTIFICATION_ID)
        }
    }
}
