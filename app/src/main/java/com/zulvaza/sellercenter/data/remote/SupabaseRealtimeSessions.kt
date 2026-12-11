package com.zulvaza.sellercenter.data.remote

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight Supabase Realtime (Phoenix Channels v2) WebSocket client subscribed to
 * public.seller_sessions postgres_changes for instant cross-device session updates & remote logout.
 */
class SupabaseRealtimeSessions(
    private val onSessionsChanged: () -> Unit,
    private val onCurrentDeviceRevoked: () -> Unit,
    private val onNotificationsChanged: () -> Unit = {}
) {
    private val client = OkHttpClient.Builder()
        .dns(Ipv4FirstDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val refCounter = AtomicInteger(1)

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var heartbeatJob: Job? = null
    @Volatile private var reconnectJob: Job? = null
    @Volatile private var activeUserId: String? = null
    @Volatile private var activeAccessToken: String? = null
    @Volatile private var activeLocalDeviceId: String? = null
    @Volatile private var activeTopic: String? = null
    @Volatile private var shouldStayConnected: Boolean = false

    fun connect(userId: String, accessToken: String, localDeviceId: String) {
        if (userId.isBlank() || accessToken.isBlank()) return
        val sameUser = shouldStayConnected && activeUserId == userId && activeLocalDeviceId == localDeviceId
        activeUserId = userId
        activeAccessToken = accessToken
        activeLocalDeviceId = localDeviceId

        if (sameUser && webSocket != null) {
            updateAccessToken(accessToken)
            return
        }

        disconnectInternal(keepDesiredState = true)
        shouldStayConnected = true
        openSocket()
    }

    fun updateAccessToken(accessToken: String) {
        activeAccessToken = accessToken
        val ws = webSocket ?: return
        val topic = activeTopic ?: return
        val msg = JSONObject().apply {
            put("topic", topic)
            put("event", "access_token")
            put("payload", JSONObject().put("access_token", accessToken))
            put("ref", refCounter.getAndIncrement().toString())
        }
        runCatching { ws.send(msg.toString()) }
    }

    fun disconnect() {
        disconnectInternal(keepDesiredState = false)
    }

    private fun disconnectInternal(keepDesiredState: Boolean) {
        if (!keepDesiredState) {
            shouldStayConnected = false
            activeUserId = null
            activeAccessToken = null
        }
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        val ws = webSocket
        val topic = activeTopic
        webSocket = null
        activeTopic = null
        if (ws != null) {
            if (topic != null) {
                runCatching {
                    val leave = JSONObject().apply {
                        put("topic", topic)
                        put("event", "phx_leave")
                        put("payload", JSONObject())
                        put("ref", refCounter.getAndIncrement().toString())
                    }
                    ws.send(leave.toString())
                }
            }
            runCatching { ws.close(1000, "disconnect") }
        }
    }

    private fun openSocket() {
        val userId = activeUserId ?: return
        val accessToken = activeAccessToken ?: return
        val channelName = "sessions-${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val topic = "realtime:$channelName"
        activeTopic = topic

        val wsUrl = SupabaseConfig.SUPABASE_URL
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") +
            "/realtime/v1/websocket?apikey=${SupabaseConfig.SUPABASE_ANON_KEY}&vsn=1.0.0"

        val request = runCatching { Request.Builder().url(wsUrl).build() }.getOrNull() ?: return
        runCatching {
            webSocket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val joinPayload = JSONObject().apply {
                        put("config", JSONObject().apply {
                            put("broadcast", JSONObject().put("self", false))
                            put("presence", JSONObject().put("key", ""))
                            put("postgres_changes", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("event", "*")
                                    put("schema", "public")
                                    put("table", "seller_sessions")
                                    put("filter", "seller_id=eq.$userId")
                                })
                                put(JSONObject().apply {
                                    put("event", "*")
                                    put("schema", "public")
                                    put("table", "seller_notifications")
                                    put("filter", "seller_id=eq.$userId")
                                })
                            })
                        })
                        put("access_token", accessToken)
                    }
                    val joinMsg = JSONObject().apply {
                        put("topic", topic)
                        put("event", "phx_join")
                        put("payload", joinPayload)
                        put("ref", refCounter.getAndIncrement().toString())
                    }
                    runCatching { webSocket.send(joinMsg.toString()) }
                    startSocketHeartbeat(webSocket)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching { handleIncomingMessage(text) }
                }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (this@SupabaseRealtimeSessions.webSocket === webSocket) {
                    this@SupabaseRealtimeSessions.webSocket = null
                    heartbeatJob?.cancel()
                    scheduleReconnect()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@SupabaseRealtimeSessions.webSocket === webSocket) {
                    this@SupabaseRealtimeSessions.webSocket = null
                    heartbeatJob?.cancel()
                    if (shouldStayConnected) {
                        scheduleReconnect()
                    }
                }
            }
            })
        }
    }

    private fun startSocketHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && shouldStayConnected && webSocket === ws) {
                delay(25_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                val sent = runCatching { ws.send(hb.toString()) }.getOrDefault(false)
                if (!sent) break
            }
        }
    }

    private fun scheduleReconnect() {
        if (!shouldStayConnected) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(5_000L)
            if (shouldStayConnected && webSocket == null) {
                openSocket()
            }
        }
    }

    private fun handleIncomingMessage(raw: String) {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val event = root.optString("event")
        if (event != "postgres_changes") return

        val payload = root.optJSONObject("payload")
        val dataObj = payload?.optJSONObject("data") ?: payload
        val table = dataObj?.optString("table")?.takeIf { it.isNotBlank() }
            ?: payload?.optString("table")?.takeIf { it.isNotBlank() }
            ?: ""

        if (table.equals("seller_notifications", ignoreCase = true)) {
            onNotificationsChanged()
            return
        }

        val record = dataObj?.optJSONObject("record")
            ?: dataObj?.optJSONObject("new")
            ?: payload?.optJSONObject("new")

        onSessionsChanged()

        if (record != null) {
            val removedAt = record.optString("removed_at").takeIf {
                it.isNotBlank() && !it.equals("null", ignoreCase = true)
            }
            val rowDeviceId = record.optString("device_id")
            val localId = activeLocalDeviceId
            if (removedAt != null && !localId.isNullOrBlank() && rowDeviceId == localId) {
                onCurrentDeviceRevoked()
            }
        }
    }
}
