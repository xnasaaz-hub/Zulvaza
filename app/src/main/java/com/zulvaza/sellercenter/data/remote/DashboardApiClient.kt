package com.zulvaza.sellercenter.data.remote

import android.util.Log
import com.zulvaza.sellercenter.data.model.AppUpdateCheckResponse
import com.zulvaza.sellercenter.data.model.AppUpdateReleaseInfo
import com.zulvaza.sellercenter.data.model.NotificationEventKey
import com.zulvaza.sellercenter.data.model.SellerDeviceRegistrationResult
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerNotificationItem
import com.zulvaza.sellercenter.data.model.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

class DashboardApiException(
    message: String,
    val statusCode: Int = 0,
    val requiresRelogin: Boolean = false
) : Exception(message)

sealed class SellerAuthCodeResult {
    data object Success : SellerAuthCodeResult()
    data class ApiError(val message: String, val statusCode: Int) : SellerAuthCodeResult()
    data class NetworkError(val message: String) : SellerAuthCodeResult()
}

class DashboardApiClient(
    private val baseUrl: String = SupabaseConfig.DASHBOARD_API_BASE_URL
) {
    private val client: OkHttpClient = ZulvazaHttpClientFactory.create(
        connectTimeoutSec = 20L,
        readTimeoutSec = 30L,
        writeTimeoutSec = 30L,
        pingIntervalSec = 0L
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildRequest(
        method: String,
        url: String,
        bodyJson: String? = null,
        accessToken: String? = null
    ): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-store")
        if (!accessToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        val reqBody = bodyJson?.toRequestBody(jsonMediaType)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "DELETE" -> if (reqBody != null) builder.delete(reqBody) else builder.delete()
        }
        return builder.build()
    }

    private suspend fun executeRaw(request: Request): Pair<Int, String> = withContext(Dispatchers.IO) {
        var lastError: IOException? = null
        for (attempt in 0..1) {
            try {
                return@withContext client.newCall(request).execute().use { response ->
                    NetworkReachability.markServerReachable()
                    val text = response.body?.string().orEmpty()
                    response.code to text
                }
            } catch (e: IOException) {
                lastError = e
                Log.w(
                    "DashboardApi",
                    "HTTP ${request.method} ${request.url.encodedPath} attempt ${attempt + 1} failed: ${e.javaClass.simpleName}"
                )
                val retryable = errorShouldRetry(request, e)
                if (attempt == 0 && retryable) {
                    delay(250L)
                    continue
                }
                break
            }
        }
        throw DashboardApiException(mapIoErrorMessage(lastError ?: IOException("Network error")))
    }

    private fun errorShouldRetry(request: Request, error: IOException): Boolean {
        if (error is SSLException) return false
        if (request.method.equals("GET", ignoreCase = true)) return true
        return error is EOFException || error is SocketException || error is ProtocolException
    }

    private fun mapIoErrorMessage(error: IOException): String {
        return when (error) {
            is UnknownHostException,
            is ConnectException,
            is NoRouteToHostException -> "Unable to reach ZULVAZA server. Check your internet connection."
            is SocketTimeoutException -> "Server request timed out. Please try again."
            is SSLException -> "Secure connection failed. Check your device date & time."
            else -> "Network interruption. Please try again."
        }
    }

    private suspend fun executeAuthenticated(
        method: String,
        pathWithQuery: String,
        bodyJson: String? = null,
        session: UserSession,
        refreshSession: (suspend (UserSession) -> UserSession?)? = null,
        errorMapper: ((Int, String) -> String)? = null
    ): Pair<UserSession, String> {
        var activeSession = session
        var request = buildRequest(method, "$baseUrl$pathWithQuery", bodyJson, activeSession.accessToken)
        var (code, text) = executeRaw(request)

        if (code == 401 && refreshSession != null) {
            val refreshed = runCatching { refreshSession(activeSession) }.getOrNull()
            if (refreshed == null || refreshed.accessToken.isBlank()) {
                throw DashboardApiException(
                    message = "Session expired. Please sign in again.",
                    statusCode = 401,
                    requiresRelogin = true
                )
            }
            activeSession = refreshed
            request = buildRequest(method, "$baseUrl$pathWithQuery", bodyJson, activeSession.accessToken)
            val retryResult = executeRaw(request)
            code = retryResult.first
            text = retryResult.second
        }

        if (code == 401) {
            throw DashboardApiException(
                message = "Session expired. Please sign in again.",
                statusCode = 401,
                requiresRelogin = true
            )
        }

        if (code !in 200..299) {
            val mapped = errorMapper?.invoke(code, text) ?: parseApiError(text, "Request failed ($code)")
            throw DashboardApiException(message = mapped, statusCode = code)
        }

        return activeSession to text
    }

    suspend fun sendSellerAuthCode(
        action: String,
        email: String,
        password: String? = null
    ): SellerAuthCodeResult {
        val cleanEmail = email.trim().lowercase(Locale.US)
        val payload = JSONObject().apply {
            put("action", action)
            put("email", cleanEmail)
            if (!password.isNullOrEmpty()) {
                put("password", password)
            }
        }
        val request = buildRequest(
            method = "POST",
            url = "$baseUrl/api/public/seller-auth-code",
            bodyJson = payload.toString()
        )
        return try {
            val (code, resp) = executeRaw(request)
            parseSellerAuthCodeResult(code, resp)
        } catch (e: DashboardApiException) {
            SellerAuthCodeResult.NetworkError(
                e.message ?: "Unable to reach ZULVAZA server. Check your internet connection."
            )
        }
    }

    suspend fun registerSellerDevice(
        session: UserSession,
        deviceId: String,
        online: Boolean,
        deviceType: String,
        os: String,
        browser: String = "ZULVAZA Seller Center App",
        refreshSession: (suspend (UserSession) -> UserSession?)? = null
    ): Pair<UserSession, SellerDeviceRegistrationResult> {
        val payload = JSONObject().apply {
            put("device_id", deviceId)
            put("online", online)
            put("device_type", deviceType)
            put("os", os)
            put("browser", browser)
        }
        val (updatedSession, resp) = executeAuthenticated(
            method = "POST",
            pathWithQuery = "/api/public/seller-device",
            bodyJson = payload.toString(),
            session = session,
            refreshSession = refreshSession
        )
        return updatedSession to parseDeviceRegistrationResponse(resp)
    }

    suspend fun registerSellerPushToken(
        session: UserSession,
        deviceId: String,
        fcmToken: String,
        refreshSession: (suspend (UserSession) -> UserSession?)? = null
    ): Pair<UserSession, Boolean> {
        val payload = JSONObject().apply {
            put("device_id", deviceId)
            put("token", fcmToken)
        }
        val (updatedSession, resp) = executeAuthenticated(
            method = "POST",
            pathWithQuery = "/api/public/seller-push",
            bodyJson = payload.toString(),
            session = session,
            refreshSession = refreshSession
        )
        val registered = runCatching { JSONObject(resp).optBoolean("registered", true) }.getOrDefault(true)
        return updatedSession to registered
    }

    suspend fun unregisterSellerPushToken(
        accessToken: String,
        deviceId: String
    ): Boolean {
        if (accessToken.isBlank() || deviceId.isBlank()) return false
        val payload = JSONObject().apply { put("device_id", deviceId) }
        val request = buildRequest(
            method = "DELETE",
            url = "$baseUrl/api/public/seller-push",
            bodyJson = payload.toString(),
            accessToken = accessToken
        )
        return runCatching {
            val (code, resp) = executeRaw(request)
            if (code !in 200..299) false
            else JSONObject(resp).optBoolean("removed", true)
        }.getOrDefault(false)
    }

    suspend fun fetchSellerNotifications(
        session: UserSession,
        refreshSession: (suspend (UserSession) -> UserSession?)? = null
    ): Pair<UserSession, List<SellerNotificationItem>> {
        val (updatedSession, resp) = executeAuthenticated(
            method = "GET",
            pathWithQuery = "/api/public/seller-notifications",
            session = session,
            refreshSession = refreshSession
        )
        return updatedSession to parseNotificationsResponse(resp)
    }

    suspend fun markNotificationRead(
        session: UserSession,
        notificationId: String,
        refreshSession: (suspend (UserSession) -> UserSession?)? = null
    ): Pair<UserSession, Boolean> {
        val payload = JSONObject().apply { put("id", notificationId) }
        val (updatedSession, resp) = executeAuthenticated(
            method = "POST",
            pathWithQuery = "/api/public/seller-notifications",
            bodyJson = payload.toString(),
            session = session,
            refreshSession = refreshSession
        )
        val read = runCatching { JSONObject(resp).optBoolean("read", true) }.getOrDefault(true)
        return updatedSession to read
    }

    suspend fun submitSellerVerification(
        session: UserSession,
        details: SellerIdentityDetails,
        refreshSession: (suspend (UserSession) -> UserSession?)? = null
    ): UserSession {
        val detailsJson = JSONObject().apply {
            put("full_name", details.fullName.trim())
            put("date_of_birth", details.dateOfBirth.trim())
            put("cnic", details.cnic.filter { it.isDigit() })
            put("gender", details.gender)
            put("issue_date", details.issueDate.trim())
            put("expiry_date", details.expiryDate.trim())
            put("cnic_front", details.cnicFront)
            put("cnic_back", details.cnicBack)
            if (details.facePhoto.isNotBlank()) {
                put("face_photo", details.facePhoto)
            }
            put("phone", details.phone.trim())
            put("whatsapp", details.whatsapp.trim())
            put("city", details.city.trim())
            put("street", details.street.trim())
            put("state", details.state.trim())
            put("address", details.address.trim())
            put("address2", details.address2.trim())
            put("zip_code", details.zipCode.filter { it.isDigit() })
            put("latitude", details.latitude ?: JSONObject.NULL)
            put("longitude", details.longitude ?: JSONObject.NULL)
            put("cnic_face_detected", details.cnicFaceDetected)
            put("ocr_match_passed", details.ocrMatchPassed)
            if (details.faceMatchScore != null) {
                put("face_match_score", details.faceMatchScore.toDouble())
            }
            if (details.faceMatchVerdict.isNotBlank()) {
                put("face_match_verdict", details.faceMatchVerdict)
            }
            put("biometric_consent_accepted", details.biometricConsentAccepted)
            if (details.ocrMatchSummary.isNotBlank()) {
                put("ocr_match_summary", details.ocrMatchSummary)
            }
            if (details.ocrFrontText.isNotBlank()) {
                put("ocr_front_text", details.ocrFrontText.take(4000))
            }
            if (details.ocrBackText.isNotBlank()) {
                put("ocr_back_text", details.ocrBackText.take(4000))
            }
        }
        val payload = JSONObject().apply { put("details", detailsJson) }
        val (updatedSession, _) = executeAuthenticated(
            method = "POST",
            pathWithQuery = "/api/public/seller-verification",
            bodyJson = payload.toString(),
            session = session,
            refreshSession = refreshSession,
            errorMapper = { code, body -> mapVerificationErrorMessage(code, body) }
        )
        return updatedSession
    }

    suspend fun checkAppUpdate(
        currentVersionCode: Long,
        packageName: String = "com.zulvaza.sellercenter",
        accessToken: String? = null
    ): AppUpdateCheckResponse {
        val request = buildRequest(
            method = "GET",
            url = buildAppUpdateCheckUrl(baseUrl, currentVersionCode, packageName),
            accessToken = accessToken
        )
        val (code, resp) = executeRaw(request)
        if (code !in 200..299) {
            throw DashboardApiException(
                message = parseApiError(resp, "Unable to check app updates ($code)"),
                statusCode = code
            )
        }
        return parseAppUpdateResponse(resp)
    }

    companion object {
        fun buildAppUpdateCheckUrl(
            baseUrl: String = SupabaseConfig.DASHBOARD_API_BASE_URL,
            currentVersionCode: Long,
            packageName: String = "com.zulvaza.sellercenter"
        ): String {
            val encodedPkg = URLEncoder.encode(packageName, "UTF-8")
            return "${baseUrl.trimEnd('/')}/api/public/app-update?current_version=$currentVersionCode&package_name=$encodedPkg"
        }

        fun parseSellerAuthCodeResult(statusCode: Int, rawJson: String): SellerAuthCodeResult {
            val obj = runCatching { PureJsonParser.parseObject(rawJson) }.getOrNull()
            return if (statusCode in 200..299) {
                if (obj != null && !PureJsonParser.optBoolean(obj, "ok", true)) {
                    SellerAuthCodeResult.ApiError(
                        message = parseApiError(rawJson, "Unable to send code ($statusCode)"),
                        statusCode = statusCode
                    )
                } else {
                    SellerAuthCodeResult.Success
                }
            } else {
                SellerAuthCodeResult.ApiError(
                    message = parseApiError(rawJson, "Unable to send code ($statusCode)"),
                    statusCode = statusCode
                )
            }
        }

        fun parseApiError(body: String, fallback: String): String {
            if (body.isBlank()) return fallback
            return runCatching {
                val obj = PureJsonParser.parseObject(body) ?: return fallback
                listOf("error", "message", "msg", "error_description", "detail")
                    .firstNotNullOfOrNull { k -> PureJsonParser.optString(obj, k) }
                    ?: fallback
            }.getOrDefault(fallback)
        }

        fun mapVerificationErrorMessage(statusCode: Int, body: String): String {
            val parsed = parseApiError(body, "Verification submission failed ($statusCode)")
            val lower = parsed.lowercase()
            return when {
                statusCode == 409 ||
                    (lower.contains("cnic") && (lower.contains("already") || lower.contains("duplicate") || lower.contains("exist") || lower.contains("another"))) ->
                    "This CNIC is already registered with another ZULVAZA seller account."
                lower.contains("18") || lower.contains("age") || lower.contains("underage") ->
                    "You must be at least 18 years old to register as a seller."
                else -> parsed
            }
        }

        fun parseDeviceRegistrationResponse(rawJson: String): SellerDeviceRegistrationResult {
            val obj = runCatching { PureJsonParser.parseObject(rawJson) }.getOrNull()
                ?: return SellerDeviceRegistrationResult(recorded = false, revoked = false)
            return SellerDeviceRegistrationResult(
                recorded = PureJsonParser.optBoolean(obj, "recorded", false),
                revoked = PureJsonParser.optBoolean(obj, "revoked", false)
            )
        }

        fun parseNotificationsResponse(rawJson: String): List<SellerNotificationItem> {
            val root = runCatching { PureJsonParser.parseObject(rawJson) }.getOrNull() ?: return emptyList()
            val arr = root["notifications"] as? List<*> ?: return emptyList()
            return buildList {
                for (entry in arr) {
                    @Suppress("UNCHECKED_CAST")
                    val obj = entry as? Map<String, Any?> ?: continue
                    val id = PureJsonParser.optString(obj, "id") ?: continue
                    @Suppress("UNCHECKED_CAST")
                    val dataObj = obj["data"] as? Map<String, Any?>
                    val extraMap = buildMap {
                        dataObj?.forEach { (k, rawVal) ->
                            val v = rawVal?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                            if (v != null) put(k, v)
                        }
                    }
                    val path = dataObj?.let { PureJsonParser.optString(it, "path") }
                        ?: PureJsonParser.optString(obj, "path")
                    val imageUrl = PureJsonParser.optString(obj, "image_url")
                        ?: dataObj?.let { PureJsonParser.optString(it, "image_url") }
                    add(
                        SellerNotificationItem(
                            id = id,
                            eventKey = NotificationEventKey.fromRaw(PureJsonParser.optString(obj, "event_key")),
                            heading = PureJsonParser.optString(obj, "heading") ?: "ZULVAZA Seller Center Update",
                            message = PureJsonParser.optString(obj, "message").orEmpty(),
                            imageUrl = imageUrl,
                            path = path,
                            createdAt = PureJsonParser.optString(obj, "created_at"),
                            readAt = PureJsonParser.optString(obj, "read_at"),
                            extraData = extraMap
                        )
                    )
                }
            }
        }

        fun parseAppUpdateResponse(rawJson: String): AppUpdateCheckResponse {
            val root = runCatching { PureJsonParser.parseObject(rawJson) }.getOrNull()
                ?: return AppUpdateCheckResponse(updateAvailable = false, release = null)
            val updateAvailable = PureJsonParser.optBoolean(root, "update_available", false)
            @Suppress("UNCHECKED_CAST")
            val relObj = root["release"] as? Map<String, Any?>
            val release = if (relObj != null) {
                val versionCode = PureJsonParser.optInt(relObj, "version_code", 0)
                val versionName = PureJsonParser.optString(relObj, "version_name").orEmpty()
                val apkUrl = PureJsonParser.optString(relObj, "apk_url").orEmpty()
                val releaseNotes = PureJsonParser.optString(relObj, "release_notes").orEmpty()
                val mandatory = PureJsonParser.optBoolean(relObj, "mandatory", false)
                val packageName = PureJsonParser.optString(relObj, "package_name")
                if (versionCode > 0 && apkUrl.isNotBlank()) {
                    AppUpdateReleaseInfo(
                        versionCode = versionCode,
                        versionName = versionName.ifBlank { versionCode.toString() },
                        apkUrl = apkUrl,
                        releaseNotes = releaseNotes,
                        mandatory = mandatory,
                        packageName = packageName
                    )
                } else null
            } else null

            return AppUpdateCheckResponse(
                updateAvailable = updateAvailable && release != null,
                release = release
            )
        }
    }
}

private object PureJsonParser {
    fun parseObject(raw: String): Map<String, Any?>? {
        val reader = Reader(raw)
        val parsed = reader.parseValue()
        @Suppress("UNCHECKED_CAST")
        return parsed as? Map<String, Any?>
    }

    fun optString(map: Map<String, Any?>, key: String): String? {
        val v = map[key] ?: return null
        val s = v.toString()
        return s.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    fun optBoolean(map: Map<String, Any?>, key: String, default: Boolean = false): Boolean {
        return when (val v = map[key]) {
            is Boolean -> v
            is String -> when {
                v.equals("true", ignoreCase = true) -> true
                v.equals("false", ignoreCase = true) -> false
                else -> default
            }
            else -> default
        }
    }

    fun optInt(map: Map<String, Any?>, key: String, default: Int = 0): Int {
        return when (val v = map[key]) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull() ?: default
            else -> default
        }
    }

    private class Reader(private val input: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) error("Unexpected end of JSON")
            return when (val c = input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expectLiteral("true"); true }
                'f' -> { expectLiteral("false"); false }
                'n' -> { expectLiteral("null"); null }
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '$c' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                require(pos < input.length && input[pos] == ':') { "Expected ':' after key" }
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (pos >= input.length) error("Unterminated JSON object")
                when (input[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
            error("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = arrayListOf<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= input.length) error("Unterminated JSON array")
                when (input[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
            error("Unterminated JSON array")
        }

        private fun parseString(): String {
            require(pos < input.length && input[pos] == '"') { "Expected '\"'" }
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val c = input[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) error("Unterminated escape")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= input.length) { "Invalid unicode escape" }
                                val hex = input.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (input[pos] == '-') pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
            var isDouble = false
            if (pos < input.length && input[pos] == '.') {
                isDouble = true
                pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                isDouble = true
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            val token = input.substring(start, pos)
            return if (isDouble) token.toDouble() else token.toLongOrNull() ?: token.toDouble()
        }

        private fun expectLiteral(lit: String) {
            require(input.startsWith(lit, pos)) { "Expected $lit at $pos" }
            pos += lit.length
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos] in charArrayOf(' ', '\t', '\r', '\n')) {
                pos++
            }
        }
    }
}
