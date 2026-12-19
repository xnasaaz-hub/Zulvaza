package com.zulvaza.sellercenter.service

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import com.zulvaza.sellercenter.data.remote.SupabaseClient
import com.zulvaza.sellercenter.util.NotificationHelper
import com.zulvaza.sellercenter.util.PushEventBus
import com.zulvaza.sellercenter.worker.ApkUpdateCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class ZulvazaFirebaseMessagingService : FirebaseMessagingService() {

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(12_000L) {
                runCatching {
                    val sessionStore = SessionStore(applicationContext)
                    sessionStore.savePendingFcmToken(token)
                    val session = sessionStore.loadSession() ?: return@runCatching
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
                }.onFailure { err ->
                    Log.w("ZulvazaFcmService", "Failed syncing refreshed FCM token — queuing retry", err)
                    ApkUpdateCheckWorker.enqueueImmediateSync(applicationContext)
                }
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        NotificationHelper.ensureChannel(applicationContext)

        val data = remoteMessage.data
        val eventKey = data["event_key"]?.trim().orEmpty()
        val eventId = data["event_id"]?.trim()?.takeIf { it.isNotBlank() }
            ?: data["notification_id"]?.trim()?.takeIf { it.isNotBlank() }
            ?: data["id"]?.trim()?.takeIf { it.isNotBlank() }
        val versionCode = data["version_code"]?.trim()?.takeIf { it.isNotBlank() }
        val title = remoteMessage.notification?.title
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: data["heading"]?.takeIf { it.isNotBlank() }
        val body = remoteMessage.notification?.body
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: data["message"]?.takeIf { it.isNotBlank() }

        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(14_000L) {
                runCatching {
                    val sessionStore = SessionStore(applicationContext)
                    val session = sessionStore.loadSession()

                    // Silent data-only wake-up push: immediately fetch unread server notifications in background
                    if (title.isNullOrBlank() && body.isNullOrBlank()) {
                        if (session != null) {
                            val supabase = SupabaseClient()
                            val api = DashboardApiClient()
                            val (updatedSession, items) = api.fetchSellerNotifications(
                                session = session,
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
                            NotificationHelper.dispatchUnreadServerNotifications(
                                context = applicationContext,
                                sessionStore = sessionStore,
                                userId = updatedSession.userId,
                                items = items,
                                fetchImages = true
                            )
                        } else {
                            ApkUpdateCheckWorker.enqueueImmediateSync(applicationContext)
                        }
                        PushEventBus.emitEvent(eventKey.ifBlank { "general" })
                        return@runCatching
                    }

                    val isPublicUpdate = eventKey.equals("app_update_available", ignoreCase = true) ||
                        data["path"]?.trim()?.equals("/app-update", ignoreCase = true) == true
                    if (session == null && !isPublicUpdate) return@runCatching
                    val scopeKey = if (isPublicUpdate) SessionStore.DEVICE_PUSH_SCOPE else (session?.userId ?: "public")

                    if (isPublicUpdate) {
                        val installedVer = NotificationHelper.getInstalledVersionCode(applicationContext)
                        val candidateVer = versionCode
                            ?: data["versionCode"]?.trim()?.takeIf { it.isNotBlank() }
                            ?: NotificationHelper.extractVersionCodeFromText("${title.orEmpty()} ${body.orEmpty()}")?.toString()
                        if (!NotificationHelper.isAppUpdateVersionNewer(candidateVer, installedVer)) {
                            return@runCatching
                        }
                    }

                    val safeTitle = title?.trim().orEmpty().ifBlank { "ZULVAZA Seller Center" }
                    val safeBody = body?.trim().orEmpty()
                    val effectiveEventKey = if (isPublicUpdate) "app_update_available" else eventKey
                    val dedupeKey = NotificationHelper.buildNotificationDedupeKey(
                        eventKey = effectiveEventKey,
                        eventId = eventId,
                        versionCode = versionCode,
                        title = safeTitle,
                        body = safeBody
                    )
                    val contentKey = if (eventId != null) {
                        NotificationHelper.buildNotificationDedupeKey(
                            eventKey = effectiveEventKey,
                            eventId = null,
                            versionCode = versionCode,
                            title = safeTitle,
                            body = safeBody
                        )
                    } else {
                        null
                    }
                    val keysToCheck = listOfNotNull(dedupeKey, contentKey)

                    val alreadyPosted = sessionStore.hasAnyPushDedupe(scopeKey, keysToCheck) ||
                        sessionStore.hasAnyPushDedupe(SessionStore.DEVICE_PUSH_SCOPE, keysToCheck) ||
                        (session != null && sessionStore.hasAnyPushDedupe(session.userId, keysToCheck))
                    if (alreadyPosted) {
                        PushEventBus.emitEvent(effectiveEventKey.ifBlank { "general" })
                        return@runCatching
                    }

                    val rawImageUrl = remoteMessage.notification?.imageUrl?.toString()
                        ?: data["image_url"]
                        ?: data["image"]
                    val productBitmap = withTimeoutOrNull(4_000L) {
                        NotificationHelper.fetchBoundedImageBitmap(rawImageUrl)
                    }

                    val routePath = data["path"]
                        ?: data["route"]
                        ?: data["link"]

                    val notificationId = "$scopeKey:$dedupeKey".hashCode()
                    val posted = NotificationHelper.postPushNotification(
                        context = applicationContext,
                        notificationId = notificationId,
                        title = safeTitle,
                        body = safeBody,
                        routePath = routePath,
                        productBitmap = productBitmap
                    )

                    if (posted) {
                        sessionStore.recordPushDedupeKeys(scopeKey, keysToCheck)
                        sessionStore.recordPushDedupeKeys(SessionStore.DEVICE_PUSH_SCOPE, keysToCheck)
                        if (session != null && scopeKey != session.userId) {
                            sessionStore.recordPushDedupeKeys(session.userId, keysToCheck)
                        }
                    }

                    PushEventBus.emitEvent(effectiveEventKey.ifBlank { "general" })
                }.onFailure { err ->
                    Log.w("ZulvazaFcmService", "Error processing incoming FCM message", err)
                    ApkUpdateCheckWorker.enqueueImmediateSync(applicationContext)
                }
            }
        }
    }
}
