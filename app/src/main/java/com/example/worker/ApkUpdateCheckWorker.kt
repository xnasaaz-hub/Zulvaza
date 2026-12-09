package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.local.SessionStore
import com.example.data.remote.DashboardApiClient
import com.example.data.remote.SupabaseClient
import com.example.util.NotificationHelper
import java.util.concurrent.TimeUnit

class ApkUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val sessionStore = SessionStore(applicationContext)
            var session = sessionStore.loadSession() ?: return Result.success()
            val supabase = SupabaseClient()
            val api = DashboardApiClient()

            // Refresh token proactively if expired before calling authenticated endpoints
            if (session.isExpired() && session.refreshToken.isNotBlank()) {
                val refreshed = runCatching { supabase.refreshSession(session.refreshToken) }.getOrNull()
                if (refreshed != null) {
                    session = refreshed
                    sessionStore.saveSession(refreshed)
                }
            }

            // 1. Sync unread server notifications and post native system notifications if not yet shown
            runCatching {
                val (updatedSession, notifications) = api.fetchSellerNotifications(
                    session = session,
                    refreshSession = { current ->
                        runCatching {
                            val refreshed = supabase.refreshSession(current.refreshToken)
                            sessionStore.saveSession(refreshed)
                            refreshed
                        }.getOrNull()
                    }
                )
                session = updatedSession
                NotificationHelper.dispatchUnreadServerNotifications(
                    context = applicationContext,
                    sessionStore = sessionStore,
                    userId = session.userId,
                    items = notifications,
                    fetchImages = true
                )
            }

            // 2. Check APK update availability
            runCatching {
                val response = api.checkAppUpdate(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    accessToken = session.accessToken
                )
                val rel = response.release
                if (response.updateAvailable && rel != null && rel.apkUrl.startsWith("https://", ignoreCase = true)) {
                    val dedupeKey = NotificationHelper.buildNotificationDedupeKey(
                        eventKey = "app_update_available",
                        eventId = rel.versionCode.toString(),
                        versionCode = rel.versionCode.toString(),
                        title = "Update available",
                        body = rel.releaseNotes
                    )
                    val alreadyNotified = sessionStore.hasAnyPushDedupe(session.userId, listOf(dedupeKey))
                    if (!alreadyNotified) {
                        val notesSnippet = rel.releaseNotes.trim().ifBlank {
                            "Seller Center v${rel.versionName} is ready to download."
                        }
                        val posted = NotificationHelper.postPushNotification(
                            context = applicationContext,
                            notificationId = "${session.userId}:$dedupeKey".hashCode(),
                            title = "Seller Center v${rel.versionName} available",
                            body = notesSnippet,
                            routePath = "/app-update"
                        )
                        if (posted) {
                            sessionStore.recordPushDedupeKeys(session.userId, listOf(dedupeKey))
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

    companion object {
        private const val UNIQUE_WORK_NAME = "zulvaza_apk_update_check"

        fun schedulePeriodic(context: Context) {
            runCatching {
                val appContext = context.applicationContext ?: context
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = PeriodicWorkRequestBuilder<ApkUpdateCheckWorker>(15L, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            }.onFailure { err ->
                Log.w("ApkUpdateCheckWorker", "Unable to schedule periodic sync", err)
            }
        }
    }
}
