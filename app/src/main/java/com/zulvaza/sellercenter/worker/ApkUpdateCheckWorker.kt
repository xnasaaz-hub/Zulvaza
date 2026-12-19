package com.zulvaza.sellercenter.worker

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import com.zulvaza.sellercenter.data.remote.SupabaseClient
import com.zulvaza.sellercenter.util.NotificationHelper
import java.util.concurrent.TimeUnit

class ApkUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            NotificationHelper.ensureChannel(applicationContext)
            val sessionStore = SessionStore(applicationContext)
            var session = sessionStore.loadSession() ?: return Result.success()
            val supabase = SupabaseClient()
            val api = DashboardApiClient()

            val refreshHandler: suspend (com.zulvaza.sellercenter.data.model.UserSession) -> com.zulvaza.sellercenter.data.model.UserSession? = { current ->
                runCatching {
                    val refreshed = supabase.refreshSession(current.refreshToken)
                    sessionStore.saveSession(refreshed)
                    refreshed
                }.getOrNull()
            }

            // Refresh token proactively if expired before calling authenticated endpoints
            if (session.isExpired() && session.refreshToken.isNotBlank()) {
                refreshHandler(session)?.let { session = it }
            }

            // 1. Ensure any pending FCM token is synced to the backend in the background
            runCatching {
                val pendingToken = sessionStore.loadPendingFcmToken()
                if (!pendingToken.isNullOrBlank()) {
                    val deviceId = sessionStore.getOrCreateDeviceId()
                    val (updated, _) = api.registerSellerPushToken(
                        session = session,
                        deviceId = deviceId,
                        fcmToken = pendingToken,
                        refreshSession = refreshHandler
                    )
                    if (updated != session) {
                        session = updated
                        sessionStore.saveSession(updated)
                    }
                }
            }

            // 2. Sync unread server notifications and post native high-priority alerts immediately
            runCatching {
                val (updatedSession, notifications) = api.fetchSellerNotifications(
                    session = session,
                    refreshSession = refreshHandler
                )
                if (updatedSession != session) {
                    session = updatedSession
                    sessionStore.saveSession(updatedSession)
                }
                NotificationHelper.dispatchUnreadServerNotifications(
                    context = applicationContext,
                    sessionStore = sessionStore,
                    userId = session.userId,
                    items = notifications,
                    fetchImages = true
                )
            }

            // 3. Check APK update availability
            runCatching {
                val installedVersionCode = getInstalledVersionCode(applicationContext)
                val response = api.checkAppUpdate(
                    currentVersionCode = installedVersionCode,
                    packageName = applicationContext.packageName,
                    accessToken = session.accessToken
                )
                val rel = response.release
                val packageMatches = rel != null &&
                    (rel.packageName.isNullOrBlank() || rel.packageName == applicationContext.packageName)
                val isStrictlyNewer = rel != null && rel.versionCode.toLong() > installedVersionCode
                if (response.updateAvailable &&
                    rel != null &&
                    packageMatches &&
                    isStrictlyNewer &&
                    rel.apkUrl.startsWith("https://", ignoreCase = true)
                ) {
                    val dedupeKey = NotificationHelper.buildNotificationDedupeKey(
                        eventKey = "app_update_available",
                        eventId = rel.versionCode.toString(),
                        versionCode = rel.versionCode.toString(),
                        title = "Update available",
                        body = rel.releaseNotes
                    )
                    val alreadyNotified = sessionStore.hasAnyPushDedupe(session.userId, listOf(dedupeKey)) ||
                        sessionStore.hasAnyPushDedupe(SessionStore.DEVICE_PUSH_SCOPE, listOf(dedupeKey))
                    if (!alreadyNotified) {
                        val notesSnippet = rel.releaseNotes.trim().ifBlank {
                            "ZULVAZA Seller Center v${rel.versionName} is ready to download."
                        }
                        val posted = NotificationHelper.postPushNotification(
                            context = applicationContext,
                            notificationId = "${SessionStore.DEVICE_PUSH_SCOPE}:$dedupeKey".hashCode(),
                            title = "ZULVAZA Seller Center v${rel.versionName} available",
                            body = notesSnippet,
                            routePath = "/app-update"
                        )
                        if (posted) {
                            sessionStore.recordPushDedupeKeys(session.userId, listOf(dedupeKey))
                            sessionStore.recordPushDedupeKeys(SessionStore.DEVICE_PUSH_SCOPE, listOf(dedupeKey))
                        }
                    }
                }
            }
            Result.success()
        } catch (t: Throwable) {
            Log.w("ApkUpdateCheckWorker", "Background sync failed", t)
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledVersionCode(context: Context): Long {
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

    companion object {
        private const val UNIQUE_WORK_NAME = "zulvaza_apk_update_check"
        private const val IMMEDIATE_SYNC_WORK_NAME = "zulvaza_immediate_notif_sync"

        fun schedulePeriodic(context: Context) {
            runCatching {
                val appContext = context.applicationContext ?: context
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = PeriodicWorkRequestBuilder<ApkUpdateCheckWorker>(15L, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()

                // KEEP preserves the running 15-minute schedule instead of resetting it on every app open
                WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }.onFailure { err ->
                Log.w("ApkUpdateCheckWorker", "Unable to schedule periodic sync", err)
            }
        }

        fun enqueueImmediateSync(context: Context) {
            runCatching {
                val appContext = context.applicationContext ?: context
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = OneTimeWorkRequestBuilder<ApkUpdateCheckWorker>()
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    IMMEDIATE_SYNC_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }.onFailure { err ->
                Log.w("ApkUpdateCheckWorker", "Unable to enqueue immediate sync", err)
            }
        }
    }
}
