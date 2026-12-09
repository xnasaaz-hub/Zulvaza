package com.example.service

import android.util.Log
import com.example.data.local.SessionStore
import com.example.data.remote.DashboardApiClient
import com.example.data.remote.SupabaseClient
import com.example.util.NotificationHelper
import com.example.util.PushEventBus
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ZulvazaFirebaseMessagingService : FirebaseMessagingService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("ZulvazaFcmService", "Uncaught FCM coroutine error", throwable)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        serviceScope.launch {
            runCatching {
                val sessionStore = SessionStore(applicationContext)
                sessionStore.savePendingFcmToken(token)
                val session = sessionStore.loadSession() ?: return@runCatching
                if (!sessionStore.isDeviceRegisteredForPush()) return@runCatching
                val deviceId = sessionStore.getOrCreateDeviceId()
                val supabase = SupabaseClient()
                val api = DashboardApiClient()
                val (updatedSession, _) = api.registerSellerPushToken(
                    session = session,
                    deviceId = deviceId,
                    fcmToken = token,
                    refreshSession = { current ->
                        runCatching {
                            val refreshed = supabase.refreshSession(current.refreshToken)
                            sessionStore.saveSession(refreshed)
                            refreshed
                        }.getOrNull()
                    }
                )
                if (updatedSession != session) {
                    sessionStore.saveSession(updatedSession)
                }
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val eventKey = data["event_key"]?.trim().orEmpty()
        val eventId = data["event_id"]?.trim()
        val versionCode = data["version_code"]?.trim()
        val title = remoteMessage.notification?.title
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: data["heading"]?.takeIf { it.isNotBlank() }
        val body = remoteMessage.notification?.body
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: data["message"]?.takeIf { it.isNotBlank() }

        if (title.isNullOrBlank() && body.isNullOrBlank()) return

        serviceScope.launch {
            runCatching {
                val sessionStore = SessionStore(applicationContext)
                val session = sessionStore.loadSession() ?: return@runCatching

                val safeTitle = title?.trim().orEmpty().ifBlank { "Seller Center" }
                val safeBody = body?.trim().orEmpty()
                val dedupeKey = NotificationHelper.buildNotificationDedupeKey(
                    eventKey = eventKey,
                    eventId = eventId,
                    versionCode = versionCode,
                    title = safeTitle,
                    body = safeBody
                )

                val isDuplicate = sessionStore.checkAndRecordPushDedupe(session.userId, dedupeKey)
                if (isDuplicate) {
                    return@runCatching
                }

                val rawImageUrl = remoteMessage.notification?.imageUrl?.toString()
                    ?: data["image_url"]
                    ?: data["image"]
                val productBitmap = NotificationHelper.fetchBoundedImageBitmap(rawImageUrl)

                val notificationId = "${session.userId}:$dedupeKey".hashCode()
                NotificationHelper.postPushNotification(
                    context = applicationContext,
                    notificationId = notificationId,
                    title = safeTitle,
                    body = safeBody,
                    routePath = data["path"],
                    productBitmap = productBitmap
                )

                PushEventBus.emitEvent(eventKey.ifBlank { "general" })
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
