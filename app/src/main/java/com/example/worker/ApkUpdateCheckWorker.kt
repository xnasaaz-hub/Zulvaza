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
import com.example.util.NotificationHelper
import java.util.concurrent.TimeUnit

class ApkUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val sessionStore = SessionStore(applicationContext)
            val session = sessionStore.loadSession() ?: return Result.success()
            val api = DashboardApiClient()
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
                val alreadyNotified = sessionStore.checkAndRecordPushDedupe(session.userId, dedupeKey)
                if (!alreadyNotified) {
                    val notesSnippet = rel.releaseNotes.trim().ifBlank {
                        "Seller Center v${rel.versionName} is ready to download."
                    }
                    NotificationHelper.postPushNotification(
                        context = applicationContext,
                        notificationId = "${session.userId}:$dedupeKey".hashCode(),
                        title = "Seller Center v${rel.versionName} available",
                        body = notesSnippet,
                        routePath = "/app-update"
                    )
                }
            }
            Result.success()
        } catch (t: Throwable) {
            Log.w("ApkUpdateCheckWorker", "Background update check failed", t)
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

                val request = PeriodicWorkRequestBuilder<ApkUpdateCheckWorker>(12L, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }.onFailure { err ->
                Log.w("ApkUpdateCheckWorker", "Unable to schedule periodic update check", err)
            }
        }
    }
}
