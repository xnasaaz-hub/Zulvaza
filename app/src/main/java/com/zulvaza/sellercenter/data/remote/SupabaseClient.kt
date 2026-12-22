package com.zulvaza.sellercenter.data.remote

import android.util.Base64
import android.util.Log
import com.zulvaza.sellercenter.data.model.ActiveDeviceSession
import com.zulvaza.sellercenter.data.model.LoginResult
import com.zulvaza.sellercenter.data.model.MarketplaceCategory
import com.zulvaza.sellercenter.data.model.MarketplaceSubcategory
import com.zulvaza.sellercenter.data.model.MfaFactor
import com.zulvaza.sellercenter.data.model.MfaTotpEnrollment
import com.zulvaza.sellercenter.data.model.ProductDraft
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.SocialProfile
import com.zulvaza.sellercenter.data.model.UserSession
import com.zulvaza.sellercenter.data.model.VerificationEvent
import com.zulvaza.sellercenter.data.model.VerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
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

class SupabaseException(
    message: String,
    val statusCode: Int = 0,
    val pgCode: String? = null
) : Exception(message)

enum class PasswordChangeOtpMode {
    REAUTHENTICATE_NONCE,
    EMAIL_OTP
}

class SupabaseClient {

    private val client: OkHttpClient = ZulvazaHttpClientFactory.create(
        connectTimeoutSec = 25L,
        readTimeoutSec = 45L,
        writeTimeoutSec = 90L,
        pingIntervalSec = 20L
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseHeaders(accessToken: String? = null): Request.Builder {
        val builder = Request.Builder()
            .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer ${accessToken ?: SupabaseConfig.SUPABASE_ANON_KEY}")
        return builder
    }

    private fun parseErrorDetails(body: String, fallback: String): Pair<String, String?> {
        if (body.isBlank()) return fallback to null
        return try {
            val json = JSONObject(body)
            val msg = listOf("msg", "error_description", "message", "error", "hint")
                .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() && it != "null" } }
                ?: fallback
            val pgCode = json.optString("code").takeIf { it.isNotBlank() && it != "null" }
            msg to pgCode
        } catch (_: Exception) {
            fallback to null
        }
    }

    private fun parseErrorMessage(body: String, fallback: String): String =
        parseErrorDetails(body, fallback).first

    private fun isTransientRetryable(request: Request, error: IOException): Boolean {
        if (error is SSLException) return false
        if (request.method.equals("GET", ignoreCase = true) || request.method.equals("HEAD", ignoreCase = true)) {
            return true
        }
        val name = error.javaClass.simpleName
        return error is EOFException ||
            error is SocketException ||
            error is ProtocolException ||
            name.contains("StreamReset", ignoreCase = true) ||
            name.contains("ConnectionShutdown", ignoreCase = true)
    }

    private fun mapIoErrorMessage(error: IOException): String {
        return when (error) {
            is UnknownHostException,
            is ConnectException,
            is NoRouteToHostException -> "Unable to reach ZULVAZA server. Please check your internet connection."
            is SocketTimeoutException -> "Connection timed out. Please check your signal and try again."
            is SSLException -> "Secure connection failed. Please check your device date & time."
            else -> "Connection interrupted. Please try again."
        }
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
                    "SupabaseClient",
                    "HTTP ${request.method} ${request.url.encodedPath} attempt ${attempt + 1} failed: ${e.javaClass.simpleName}: ${e.message}"
                )
                if (attempt == 0 && isTransientRetryable(request, e)) {
                    delay(280L)
                    continue
                }
                break
            }
        }
        throw SupabaseException(mapIoErrorMessage(lastError ?: IOException("Unknown network error")))
    }

    private suspend fun executeJson(
        method: String,
        url: String,
        bodyJson: String? = null,
        accessToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val reqBody = bodyJson?.toRequestBody(jsonMediaType)
        val builder = baseHeaders(accessToken)
            .url(url)
            .header("Content-Type", "application/json")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "DELETE" -> builder.delete(reqBody)
        }
        val (code, text) = executeRaw(builder.build())
        if (code !in 200..299) {
            val (msg, pgCode) = parseErrorDetails(text, "Request failed ($code)")
            throw SupabaseException(
                message = msg,
                statusCode = code,
                pgCode = pgCode
            )
        }
        return text
    }

    // ==================== AUTH ====================

    suspend fun verifySignupOtp(email: String, token: String): UserSession {
        val payload = JSONObject().apply {
            put("email", email.trim().lowercase(Locale.US))
            put("token", token.trim())
            put("type", "signup")
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/verify",
            bodyJson = payload.toString()
        )
        val session = parseSession(JSONObject(resp))
        if (session.accessToken.isBlank() || session.userId.isBlank()) {
            throw SupabaseException("Invalid or expired code", statusCode = 400)
        }
        return session
    }

    suspend fun checkMfaChallengeForSession(session: UserSession): LoginResult {
        val aal = decodeJwtAal(session.accessToken)
        val factors = getMfaFactors(session)
        val verifiedTotp = factors.firstOrNull {
            it.factorType.equals("totp", ignoreCase = true) && it.status.equals("verified", ignoreCase = true)
        }
        val needsMfa = verifiedTotp != null && aal != "aal2"
        return LoginResult(
            session = session,
            requiresMfa = needsMfa,
            verifiedTotpFactorId = verifiedTotp?.id
        )
    }

    suspend fun signInWithPassword(email: String, password: String): LoginResult {
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=password",
            bodyJson = payload.toString()
        )
        val json = JSONObject(resp)
        val session = parseSession(json)
        return checkMfaChallengeForSession(session)
    }

    suspend fun sendEmailLoginOtp(email: String) {
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("create_user", false)
        }
        executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/otp",
            bodyJson = payload.toString()
        )
    }

    suspend fun verifyEmailLoginOtp(email: String, token: String): LoginResult {
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("token", token.trim())
            put("type", "email")
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/verify",
            bodyJson = payload.toString()
        )
        val session = parseSession(JSONObject(resp))
        val aal = decodeJwtAal(session.accessToken)
        val factors = getMfaFactors(session)
        val verifiedTotp = factors.firstOrNull {
            it.factorType.equals("totp", ignoreCase = true) && it.status.equals("verified", ignoreCase = true)
        }
        val needsMfa = verifiedTotp != null && aal != "aal2"
        return LoginResult(
            session = session,
            requiresMfa = needsMfa,
            verifiedTotpFactorId = verifiedTotp?.id
        )
    }

    suspend fun verifyRecoveryOtp(
        email: String,
        token: String
    ): UserSession {
        val verifyPayload = JSONObject().apply {
            put("email", email.trim().lowercase(Locale.US))
            put("token", token.trim())
            put("type", "recovery")
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/verify",
            bodyJson = verifyPayload.toString()
        )
        val session = parseSession(JSONObject(resp))
        if (session.accessToken.isBlank() || session.userId.isBlank()) {
            throw SupabaseException("Invalid or expired code", statusCode = 400)
        }
        return session
    }

    suspend fun updatePasswordWithRecoveryToken(
        accessToken: String,
        newPassword: String
    ) {
        val payload = JSONObject().apply {
            put("password", newPassword)
        }
        executeJson(
            method = "PUT",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/user",
            bodyJson = payload.toString(),
            accessToken = accessToken
        )
    }

    suspend fun refreshSession(refreshToken: String): UserSession {
        val payload = JSONObject().apply { put("refresh_token", refreshToken) }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token",
            bodyJson = payload.toString()
        )
        return parseSession(JSONObject(resp))
    }

    suspend fun getMfaFactors(session: UserSession): List<MfaFactor> {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/user",
            accessToken = session.accessToken
        )
        val json = JSONObject(resp)
        val arr = json.optJSONArray("factors") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    MfaFactor(
                        id = obj.optString("id"),
                        factorType = obj.optString("factor_type"),
                        status = obj.optString("status"),
                        friendlyName = obj.optString("friendly_name").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun mfaEnrollTotp(session: UserSession): MfaTotpEnrollment {
        val payload = JSONObject().apply {
            put("factor_type", "totp")
            put("friendly_name", "ZULVAZA Seller App")
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/factors",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
        val json = JSONObject(resp)
        val totp = json.optJSONObject("totp") ?: JSONObject()
        return MfaTotpEnrollment(
            factorId = json.optString("id"),
            qrCodeSvgUri = totp.optString("qr_code"),
            secret = totp.optString("secret"),
            totpUri = totp.optString("uri")
        )
    }

    suspend fun mfaChallengeAndVerify(
        session: UserSession,
        factorId: String,
        code: String
    ): UserSession {
        val challengeResp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/factors/$factorId/challenge",
            bodyJson = "{}",
            accessToken = session.accessToken
        )
        val challengeId = JSONObject(challengeResp).optString("id")
        val verifyPayload = JSONObject().apply {
            put("challenge_id", challengeId)
            put("code", code.trim())
        }
        val verifyResp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/factors/$factorId/verify",
            bodyJson = verifyPayload.toString(),
            accessToken = session.accessToken
        )
        val json = JSONObject(verifyResp)
        return if (json.has("access_token")) parseSession(json) else session
    }

    suspend fun mfaUnenroll(session: UserSession, factorId: String) {
        executeJson(
            method = "DELETE",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/factors/$factorId",
            accessToken = session.accessToken
        )
    }

    suspend fun updatePassword(
        session: UserSession,
        newPassword: String,
        reauthNonce: String? = null
    ) {
        val payload = JSONObject().apply {
            put("password", newPassword)
            if (!reauthNonce.isNullOrBlank()) {
                put("nonce", reauthNonce.trim())
            }
        }
        executeJson(
            method = "PUT",
            url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/user",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
    }

    suspend fun sendReauthenticateNonce(session: UserSession): PasswordChangeOtpMode {
        val req = baseHeaders(session.accessToken)
            .url("${SupabaseConfig.SUPABASE_URL}/auth/v1/reauthenticate")
            .get()
            .build()
        val (code, _) = executeRaw(req)
        if (code in 200..299) {
            return PasswordChangeOtpMode.REAUTHENTICATE_NONCE
        }
        // Fallback when GoTrue reauthenticate endpoint isn't enabled on project
        sendEmailLoginOtp(session.email)
        return PasswordChangeOtpMode.EMAIL_OTP
    }

    suspend fun signOut(session: UserSession) {
        signOutLocal(session)
    }

    suspend fun signOutLocal(session: UserSession) {
        try {
            executeJson(
                method = "POST",
                url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/logout?scope=local",
                bodyJson = "{}",
                accessToken = session.accessToken
            )
        } catch (_: Exception) {
        }
    }

    data class RecordDeviceSessionResult(
        val revoked: Boolean,
        val deviceId: String
    )

    suspend fun recordDeviceSession(
        session: UserSession,
        deviceId: String,
        online: Boolean,
        deviceType: String,
        os: String,
        browser: String,
        userAgent: String
    ): RecordDeviceSessionResult {
        val payload = JSONObject().apply {
            put("_device_id", deviceId)
            put("_online", online)
            put("_device_type", deviceType)
            put("_os", os)
            put("_browser", browser)
            put("_user_agent", userAgent.take(500))
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/record_device_session",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        ).trim()

        val obj = when {
            resp.startsWith("{") -> JSONObject(resp)
            resp.startsWith("[") -> JSONArray(resp).optJSONObject(0) ?: JSONObject()
            else -> JSONObject()
        }
        return RecordDeviceSessionResult(
            revoked = obj.optBoolean("revoked", false),
            deviceId = obj.optString("device_id", deviceId).ifBlank { deviceId }
        )
    }

    suspend fun fetchSellerSessions(
        session: UserSession,
        currentDeviceId: String
    ): List<ActiveDeviceSession> {
        val encodedUserId = URLEncoder.encode(session.userId, "UTF-8")
        val url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/seller_sessions" +
            "?select=*&seller_id=eq.$encodedUserId&removed_at=is.null&order=last_seen_at.desc"
        val resp = executeJson(
            method = "GET",
            url = url,
            accessToken = session.accessToken
        )
        return parseSellerSessionsJson(resp, currentDeviceId)
    }

    suspend fun removeDeviceSessionById(
        session: UserSession,
        rowId: String
    ) {
        val payload = JSONObject().apply {
            put("_id", rowId)
        }
        executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/remove_device_session",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
    }

    companion object {
        fun parseSellerSessionsJson(
            rawJson: String,
            currentDeviceId: String
        ): List<ActiveDeviceSession> {
            val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
            val list = mutableListOf<ActiveDeviceSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val dId = obj.optString("device_id").takeIf { it.isNotBlank() && !it.equals("null", true) } ?: continue
                val rowId = obj.optString("id").takeIf { !it.equals("null", true) }.orEmpty()
                val lastSeenIso = obj.optString("last_seen_at").takeIf { !it.equals("null", true) }.orEmpty()
                val createdIso = obj.optString("created_at").takeIf { !it.equals("null", true) }.orEmpty()
                val ip = obj.optString("ip_address").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: obj.optString("ip").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: "Unknown"
                list.add(
                    ActiveDeviceSession(
                        rowId = rowId,
                        deviceId = dId,
                        deviceType = obj.optString("device_type", "Mobile").ifBlank { "Mobile" },
                        os = obj.optString("os", "Unknown OS").ifBlank { "Unknown OS" },
                        browser = obj.optString("browser", "Unknown Browser").ifBlank { "Unknown Browser" },
                        userAgent = obj.optString("user_agent", "").takeIf { !it.equals("null", true) }.orEmpty(),
                        ipAddress = ip,
                        city = obj.optString("city", "").takeIf { !it.equals("null", true) }.orEmpty(),
                        country = obj.optString("country", "").takeIf { !it.equals("null", true) }.orEmpty(),
                        isOnlineRaw = obj.optBoolean("is_online", false),
                        lastSeenAtIso = lastSeenIso,
                        createdAtIso = createdIso,
                        lastSeenEpochSec = com.zulvaza.sellercenter.util.Formatters.parseIsoEpochSec(lastSeenIso),
                        createdAtEpochSec = com.zulvaza.sellercenter.util.Formatters.parseIsoEpochSec(createdIso),
                        isCurrentDevice = dId == currentDeviceId
                    )
                )
            }
            return list
        }
    }

    private fun parseSession(json: JSONObject): UserSession {
        val accessToken = json.optString("access_token")
        val user = json.optJSONObject("user")
        val expiresIn = json.optLong("expires_in", 3600L)
        val now = System.currentTimeMillis() / 1000L
        val expiresAt = json.optLong("expires_at", now + expiresIn)
        val userId = user?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
            ?: decodeJwtClaim(accessToken, "sub")
            ?: ""
        val email = user?.optString("email")?.takeIf { it.isNotBlank() && it != "null" }
            ?: decodeJwtClaim(accessToken, "email")
            ?: ""
        return UserSession(
            accessToken = accessToken,
            refreshToken = json.optString("refresh_token"),
            expiresAtEpochSec = expiresAt,
            userId = userId,
            email = email
        )
    }

    private fun decodeJwtClaim(jwt: String, claim: String): String? {
        return try {
            val parts = jwt.split(".")
            if (parts.size < 2) return null
            val decoded = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
            JSONObject(decoded).optString(claim).takeIf { it.isNotBlank() && it != "null" }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeJwtAal(jwt: String): String {
        return decodeJwtClaim(jwt, "aal") ?: "aal1"
    }

    private fun resolveAuthUserId(session: UserSession): String {
        val jwtSub = decodeJwtClaim(session.accessToken, "sub")
            ?.takeIf { it.isNotBlank() && it != "null" }
        return jwtSub ?: session.userId.trim()
    }

    suspend fun getAuthenticatedUserId(session: UserSession): String {
        if (session.accessToken.isBlank()) {
            throw SupabaseException("Seller is not authenticated", statusCode = 401)
        }
        val jwtSub = decodeJwtClaim(session.accessToken, "sub")
            ?.takeIf { it.isNotBlank() && it != "null" }
        return try {
            val resp = executeJson(
                method = "GET",
                url = "${SupabaseConfig.SUPABASE_URL}/auth/v1/user",
                accessToken = session.accessToken
            )
            JSONObject(resp).optString("id").takeIf { it.isNotBlank() && it != "null" }
                ?: jwtSub
                ?: session.userId.takeIf { it.isNotBlank() }
                ?: throw SupabaseException("Seller is not authenticated", statusCode = 401)
        } catch (e: SupabaseException) {
            if (e.statusCode == 401 || e.statusCode == 403) throw e
            jwtSub ?: session.userId.takeIf { it.isNotBlank() }
                ?: throw e
        }
    }

    // ==================== ROLES & VERIFICATION ====================

    suspend fun fetchUserRole(session: UserSession): String? {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/user_roles?user_id=eq.${session.userId}&select=user_id,role",
            accessToken = session.accessToken
        )
        val arr = JSONArray(resp)
        if (arr.length() == 0) return null
        return arr.optJSONObject(0)?.optString("role")
    }

    suspend fun fetchVerification(session: UserSession): SellerVerification {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/seller_verifications?seller_id=eq.${session.userId}&select=*",
            accessToken = session.accessToken
        )
        val arr = JSONArray(resp)
        if (arr.length() == 0) {
            return SellerVerification(sellerId = session.userId, status = VerificationStatus.UNSUBMITTED)
        }
        val obj = arr.optJSONObject(0) ?: return SellerVerification(sellerId = session.userId)
        val detailsObj = obj.optJSONObject("details") ?: JSONObject()
        val details = SellerIdentityDetails(
            fullName = detailsObj.optString("full_name"),
            cnic = detailsObj.optString("cnic"),
            gender = detailsObj.optString("gender", "male").ifBlank { "male" },
            dateOfBirth = listOf("dob", "date_of_birth")
                .firstNotNullOfOrNull { k -> detailsObj.optString(k).takeIf { it.isNotBlank() && it != "null" } }
                .orEmpty(),
            issueDate = detailsObj.optString("issue_date"),
            expiryDate = detailsObj.optString("expiry_date"),
            cnicFront = detailsObj.optString("cnic_front"),
            cnicBack = detailsObj.optString("cnic_back"),
            facePhoto = detailsObj.optString("face_photo").takeIf { it != "null" }.orEmpty(),
            phone = detailsObj.optString("phone"),
            whatsapp = detailsObj.optString("whatsapp"),
            city = detailsObj.optString("city"),
            street = detailsObj.optString("street"),
            state = detailsObj.optString("state"),
            address = detailsObj.optString("address"),
            address2 = detailsObj.optString("address2"),
            zipCode = detailsObj.optString("zip_code"),
            latitude = if (detailsObj.isNull("latitude")) null else detailsObj.optDouble("latitude").takeIf { !it.isNaN() },
            longitude = if (detailsObj.isNull("longitude")) null else detailsObj.optDouble("longitude").takeIf { !it.isNaN() },
            ocrFrontText = detailsObj.optString("ocr_front_text"),
            ocrBackText = detailsObj.optString("ocr_back_text"),
            ocrMatchPassed = detailsObj.optBoolean("ocr_match_passed", false),
            ocrMatchSummary = detailsObj.optString("ocr_match_summary"),
            cnicFaceDetected = detailsObj.optBoolean("cnic_face_detected", false),
            faceMatchScore = if (detailsObj.isNull("face_match_score")) null else detailsObj.optDouble("face_match_score").takeIf { !it.isNaN() }?.toFloat(),
            faceMatchVerdict = detailsObj.optString("face_match_verdict").takeIf { it != "null" }.orEmpty(),
            biometricConsentAccepted = detailsObj.optBoolean("biometric_consent_accepted", false)
        )
        return SellerVerification(
            sellerId = obj.optString("seller_id", session.userId),
            status = VerificationStatus.fromRaw(obj.optString("status")),
            details = details,
            reason = obj.optString("reason").takeIf { it.isNotBlank() && it != "null" },
            submittedAt = obj.optString("submitted_at").takeIf { it.isNotBlank() && it != "null" },
            reviewedAt = obj.optString("reviewed_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    suspend fun submitSellerIdentity(session: UserSession, details: SellerIdentityDetails) {
        val detailsJson = JSONObject().apply {
            put("full_name", details.fullName.trim())
            put("cnic", details.cnic.filter { it.isDigit() })
            put("gender", details.gender)
            if (details.dateOfBirth.isNotBlank()) {
                put("dob", details.dateOfBirth.trim())
            }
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
        val payload = JSONObject().apply { put("_details", detailsJson) }
        executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/submit_seller_identity",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
    }

    suspend fun fetchVerificationEvents(session: UserSession): List<VerificationEvent> {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/seller_verification_events?seller_id=eq.${session.userId}&select=*&order=created_at.desc",
            accessToken = session.accessToken
        )
        val arr = JSONArray(resp)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val status = listOf("status", "new_status", "event_type", "action")
                    .firstNotNullOfOrNull { k -> obj.optString(k).takeIf { it.isNotBlank() && it != "null" } }
                    ?: "update"
                val reason = listOf("reason", "note", "notes", "message", "comment")
                    .firstNotNullOfOrNull { k -> obj.optString(k).takeIf { it.isNotBlank() && it != "null" } }
                add(
                    VerificationEvent(
                        id = obj.optString("id", i.toString()),
                        status = status,
                        reason = reason,
                        createdAt = obj.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    // ==================== STORE ====================

    suspend fun fetchStore(session: UserSession): SellerStore? {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/seller_stores?seller_id=eq.${session.userId}&select=*",
            accessToken = session.accessToken
        )
        val arr = JSONArray(resp)
        if (arr.length() == 0) return null
        val obj = arr.optJSONObject(0) ?: return null
        val socialArr = obj.optJSONArray("social_profiles") ?: JSONArray()
        val socials = buildList {
            for (i in 0 until socialArr.length()) {
                val s = socialArr.optJSONObject(i) ?: continue
                add(
                    SocialProfile(
                        platform = s.optString("platform", "website"),
                        url = s.optString("url"),
                        active = s.optBoolean("active", true)
                    )
                )
            }
        }
        return SellerStore(
            sellerId = obj.optString("seller_id", session.userId),
            shopName = obj.optString("shop_name"),
            slug = obj.optString("slug"),
            bio = obj.optString("bio"),
            introduction = obj.optString("introduction"),
            logoPath = obj.optString("logo_path").takeIf { it.isNotBlank() && it != "null" },
            bannerPath = obj.optString("banner_path").takeIf { it.isNotBlank() && it != "null" },
            socialProfiles = socials
        )
    }

    suspend fun checkStoreUsername(session: UserSession, username: String): String {
        val payload = JSONObject().apply {
            put("_username", username.trim().lowercase())
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/check_store_username",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
        return resp.trim().trim('"').lowercase()
    }

    suspend fun saveSellerStore(session: UserSession, store: SellerStore) {
        val socialsArr = JSONArray().apply {
            store.socialProfiles.forEach { sp ->
                put(
                    JSONObject().apply {
                        put("platform", sp.platform)
                        put("url", sp.url.trim())
                        put("active", sp.active)
                    }
                )
            }
        }
        val storeObj = JSONObject().apply {
            put("shop_name", store.shopName.trim())
            put("slug", store.slug.trim().lowercase())
            put("bio", store.bio.trim())
            put("introduction", store.introduction.trim())
            put("logo_path", store.logoPath ?: JSONObject.NULL)
            put("banner_path", store.bannerPath ?: JSONObject.NULL)
            put("social_profiles", socialsArr)
        }
        val payload = JSONObject().apply { put("_store", storeObj) }
        executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/rpc/save_seller_store",
            bodyJson = payload.toString(),
            accessToken = session.accessToken
        )
    }

    suspend fun clearStoreMediaColumn(session: UserSession, isLogo: Boolean) {
        val column = if (isLogo) "logo_path" else "banner_path"
        val body = JSONObject().apply { put(column, JSONObject.NULL) }
        executeJson(
            method = "PATCH",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/seller_stores?seller_id=eq.${session.userId}",
            bodyJson = body.toString(),
            accessToken = session.accessToken
        )
    }

    // ==================== MARKETPLACE CATEGORIES (READ-ONLY) ====================

    suspend fun fetchMarketplaceCategories(session: UserSession?): List<MarketplaceCategory> {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/marketplace_categories?select=slug,name,icon,sort_order,enabled&enabled=eq.true&order=sort_order.asc,name.asc",
            accessToken = session?.accessToken
        )
        val arr = JSONArray(resp)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!obj.optBoolean("enabled", true)) continue
                val slug = obj.optString("slug").takeUnless { it == "null" }.orEmpty().trim()
                val name = obj.optString("name").takeUnless { it == "null" }.orEmpty().trim()
                if (slug.isBlank() || name.isBlank()) continue
                add(
                    MarketplaceCategory(
                        slug = slug,
                        name = name,
                        icon = obj.optString("icon").takeUnless { it == "null" }.orEmpty().trim(),
                        sortOrder = obj.optInt("sort_order", 0),
                        enabled = true
                    )
                )
            }
        }.sortedWith(compareBy<MarketplaceCategory> { it.sortOrder }.thenBy { it.name.lowercase(Locale.US) })
    }

    suspend fun fetchMarketplaceSubcategories(session: UserSession?): List<MarketplaceSubcategory> {
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/marketplace_subcategories?select=id,category_slug,name,sort_order,enabled&enabled=eq.true&order=sort_order.asc,name.asc",
            accessToken = session?.accessToken
        )
        val arr = JSONArray(resp)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!obj.optBoolean("enabled", true)) continue
                val id = obj.optString("id").takeUnless { it == "null" }.orEmpty().trim()
                val categorySlug = obj.optString("category_slug").takeUnless { it == "null" }.orEmpty().trim()
                val name = obj.optString("name").takeUnless { it == "null" }.orEmpty().trim()
                if (categorySlug.isBlank() || name.isBlank()) continue
                add(
                    MarketplaceSubcategory(
                        id = id,
                        categorySlug = categorySlug,
                        name = name,
                        sortOrder = obj.optInt("sort_order", 0),
                        enabled = true
                    )
                )
            }
        }.sortedWith(compareBy<MarketplaceSubcategory> { it.sortOrder }.thenBy { it.name.lowercase(Locale.US) })
    }

    // ==================== PRODUCTS & DRAFTS ====================

    suspend fun fetchProducts(session: UserSession): List<ProductItem> {
        val authId = resolveAuthUserId(session)
        val resp = executeJson(
            method = "GET",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/products?seller_id=eq.$authId&select=*&order=created_at.desc",
            accessToken = session.accessToken
        )
        val arr = JSONArray(resp)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseProduct(obj, authId))
            }
        }
    }

    suspend fun insertProduct(session: UserSession, product: ProductItem): ProductItem {
        val authId = resolveAuthUserId(session)
        val body = productToJson(authId, product, includeSellerId = true)
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/products",
            bodyJson = body.toString(),
            accessToken = session.accessToken,
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        val arr = JSONArray(resp)
        return if (arr.length() > 0) parseProduct(arr.getJSONObject(0), authId) else product.copy(sellerId = authId)
    }

    suspend fun updateProduct(session: UserSession, product: ProductItem): ProductItem {
        val authId = resolveAuthUserId(session)
        val body = productToJson(authId, product, includeSellerId = false)
        val resp = executeJson(
            method = "PATCH",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/products?id=eq.${product.id}&seller_id=eq.$authId",
            bodyJson = body.toString(),
            accessToken = session.accessToken,
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        val arr = JSONArray(resp)
        return if (arr.length() > 0) parseProduct(arr.getJSONObject(0), authId) else product.copy(sellerId = authId)
    }

    suspend fun deleteProduct(session: UserSession, productId: String) {
        val authId = resolveAuthUserId(session)
        executeJson(
            method = "DELETE",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/products?id=eq.$productId&seller_id=eq.$authId",
            accessToken = session.accessToken
        )
    }

    suspend fun updateProductStock(session: UserSession, productId: String, newStock: Int): ProductItem? {
        val authId = resolveAuthUserId(session)
        val body = JSONObject().apply {
            put("stock", newStock.coerceAtLeast(0))
        }
        val resp = executeJson(
            method = "PATCH",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/products?id=eq.$productId&seller_id=eq.$authId",
            bodyJson = body.toString(),
            accessToken = session.accessToken,
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        val arr = JSONArray(resp)
        return if (arr.length() > 0) parseProduct(arr.getJSONObject(0), authId) else null
    }

    private fun productToJson(
        sellerId: String,
        product: ProductItem,
        includeSellerId: Boolean = true
    ): JSONObject {
        val cleanedImages = product.imagePaths.map { it.trim() }.filter { it.isNotBlank() }
        val images = JSONArray().apply { cleanedImages.forEach { put(it) } }
        val attrs = JSONObject().apply { product.attributes.forEach { (k, v) -> put(k, v) } }
        return JSONObject().apply {
            if (includeSellerId) {
                put("seller_id", sellerId)
            }
            put("name", product.name.trim())
            put("description", product.description.trim())
            put("price", product.price)
            put("stock", product.stock.coerceAtLeast(0))
            put("status", ProductStatus.PENDING.raw)
            put("image_paths", images)
            put("video_path", product.videoPath?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("product_code", product.productCode.trim())
            put("category", product.category.trim())
            put("subcategory", product.subcategory.trim())
            put("attributes", attrs)
        }
    }

    private fun parseProduct(obj: JSONObject, fallbackSellerId: String): ProductItem {
        val imgArr = obj.optJSONArray("image_paths") ?: JSONArray()
        val images = buildList {
            for (i in 0 until imgArr.length()) {
                val p = imgArr.optString(i)
                if (p.isNotBlank() && p != "null") add(p)
            }
        }
        val attrsObj = obj.optJSONObject("attributes")
        val attrs = buildMap {
            if (attrsObj != null) {
                val keys = attrsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, attrsObj.optString(k))
                }
            }
        }
        return ProductItem(
            id = obj.optString("id"),
            sellerId = obj.optString("seller_id", fallbackSellerId),
            name = obj.optString("name"),
            description = obj.optString("description"),
            price = obj.optDouble("price", 0.0),
            stock = obj.optInt("stock", 0),
            sales = obj.optInt("sales", 0),
            status = ProductStatus.fromRaw(obj.optString("status")),
            rejectionReason = obj.optString("rejection_reason").takeIf { it.isNotBlank() && it != "null" },
            imagePaths = images,
            videoPath = obj.optString("video_path").takeIf { it.isNotBlank() && it != "null" },
            productCode = obj.optString("product_code"),
            category = if (obj.isNull("category")) "" else obj.optString("category").takeUnless { it == "null" }.orEmpty(),
            subcategory = if (obj.isNull("subcategory")) "" else obj.optString("subcategory").takeUnless { it == "null" }.orEmpty(),
            attributes = attrs,
            createdAt = obj.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    suspend fun fetchDrafts(session: UserSession): List<ProductDraft> {
        val authId = resolveAuthUserId(session)
        val resp = try {
            executeJson(
                method = "GET",
                url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/product_drafts?seller_id=eq.$authId&select=*&order=updated_at.desc",
                accessToken = session.accessToken
            )
        } catch (_: Exception) {
            executeJson(
                method = "GET",
                url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/product_drafts?seller_id=eq.$authId&select=*&order=created_at.desc",
                accessToken = session.accessToken
            )
        }
        val arr = JSONArray(resp)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseDraft(obj, authId))
            }
        }
    }

    suspend fun saveDraft(session: UserSession, draft: ProductDraft): ProductDraft {
        val authId = resolveAuthUserId(session)
        val images = JSONArray().apply { draft.imagePaths.filter { it.isNotBlank() }.forEach { put(it) } }
        val attrs = JSONObject().apply { draft.attributes.forEach { (k, v) -> put(k, v) } }
        val basePayload = JSONObject().apply {
            put("name", draft.name)
            put("description", draft.description)
            put("price", draft.price ?: JSONObject.NULL)
            put("stock", draft.stock ?: JSONObject.NULL)
            put("image_paths", images)
            put("video_path", draft.videoPath?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("category", draft.category.trim())
            put("subcategory", draft.subcategory.trim())
            put("attributes", attrs)
        }
        if (draft.id.isNotBlank()) {
            val patched = runCatching {
                val resp = executeJson(
                    method = "PATCH",
                    url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/product_drafts?id=eq.${draft.id}&seller_id=eq.$authId",
                    bodyJson = basePayload.toString(),
                    accessToken = session.accessToken,
                    extraHeaders = mapOf("Prefer" to "return=representation")
                )
                JSONArray(resp)
            }.getOrNull()
            if (patched != null && patched.length() > 0) {
                return parseDraft(patched.getJSONObject(0), authId)
            }
        }
        val insertPayload = JSONObject(basePayload.toString()).apply {
            put("seller_id", authId)
        }
        val resp = executeJson(
            method = "POST",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/product_drafts",
            bodyJson = insertPayload.toString(),
            accessToken = session.accessToken,
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        val arr = JSONArray(resp)
        return if (arr.length() > 0) parseDraft(arr.getJSONObject(0), authId) else draft.copy(sellerId = authId)
    }

    suspend fun deleteDraft(session: UserSession, draftId: String) {
        val authId = resolveAuthUserId(session)
        executeJson(
            method = "DELETE",
            url = "${SupabaseConfig.SUPABASE_URL}/rest/v1/product_drafts?id=eq.$draftId&seller_id=eq.$authId",
            accessToken = session.accessToken
        )
    }

    private fun parseDraft(obj: JSONObject, fallbackSellerId: String): ProductDraft {
        val dataObj = obj.optJSONObject("data") ?: obj
        val imgArr = dataObj.optJSONArray("image_paths") ?: obj.optJSONArray("image_paths") ?: JSONArray()
        val images = buildList {
            for (i in 0 until imgArr.length()) {
                val p = imgArr.optString(i)
                if (p.isNotBlank() && p != "null") add(p)
            }
        }
        val attrsObj = dataObj.optJSONObject("attributes") ?: obj.optJSONObject("attributes")
        val attrs = buildMap {
            if (attrsObj != null) {
                val keys = attrsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, attrsObj.optString(k))
                }
            }
        }
        return ProductDraft(
            id = obj.optString("id"),
            sellerId = obj.optString("seller_id", fallbackSellerId),
            name = dataObj.optString("name", obj.optString("name")),
            description = dataObj.optString("description", obj.optString("description")),
            price = if (dataObj.isNull("price")) null else dataObj.optDouble("price"),
            stock = if (dataObj.isNull("stock")) null else dataObj.optInt("stock"),
            category = extractOptionalText(dataObj, obj, "category"),
            subcategory = extractOptionalText(dataObj, obj, "subcategory"),
            imagePaths = images,
            videoPath = dataObj.optString("video_path").takeIf { it.isNotBlank() && it != "null" },
            attributes = attrs,
            updatedAt = obj.optString("updated_at").takeIf { it.isNotBlank() && it != "null" },
            createdAt = obj.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun extractOptionalText(primary: JSONObject, fallback: JSONObject, key: String): String {
        val raw = when {
            primary.has(key) && !primary.isNull(key) -> primary.optString(key)
            fallback.has(key) && !fallback.isNull(key) -> fallback.optString(key)
            else -> ""
        }
        return raw.takeUnless { it == "null" }.orEmpty()
    }

    // ==================== STORAGE ====================

    suspend fun uploadBytesWithProgress(
        session: UserSession,
        bucket: String,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String,
        upsert: Boolean = false,
        onProgress: (Float) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val authId = resolveAuthUserId(session)
        if (session.accessToken.isBlank() || authId.isBlank()) {
            throw SupabaseException("Seller is not authenticated", statusCode = 401)
        }
        val cleanPath = objectPath.trimStart('/')
        require(cleanPath.startsWith("$authId/")) {
            "Storage path must begin with authenticated seller userId"
        }
        val encodedPath = cleanPath.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val mediaType = mimeType.toMediaType()
        val progressBody = object : RequestBody() {
            override fun contentType(): MediaType = mediaType
            override fun contentLength(): Long = bytes.size.toLong()
            override fun writeTo(sink: BufferedSink) {
                val chunkSize = 8192
                var uploaded = 0L
                val total = bytes.size.toLong().coerceAtLeast(1L)
                var offset = 0
                while (offset < bytes.size) {
                    val count = minOf(chunkSize, bytes.size - offset)
                    sink.write(bytes, offset, count)
                    offset += count
                    uploaded += count
                    onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
        }

        val request = baseHeaders(session.accessToken)
            .url("${SupabaseConfig.SUPABASE_URL}/storage/v1/object/$bucket/$encodedPath")
            .header("x-upsert", if (upsert) "true" else "false")
            .header("cache-control", "3600")
            .post(progressBody)
            .build()

        val (code, text) = executeRaw(request)
        if (code !in 200..299) {
            Log.e("SupabaseStorage", "Storage upload error [$bucket/$cleanPath] ($code): $text")
            throw SupabaseException(
                parseErrorMessage(text, "Upload failed ($code)"),
                statusCode = code
            )
        }
        onProgress(1f)
        cleanPath
    }

    suspend fun uploadVerificationDocument(
        session: UserSession,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): String {
        return uploadBytesWithProgress(
            session = session,
            bucket = SupabaseConfig.BUCKET_SELLER_KYC,
            objectPath = objectPath,
            bytes = bytes,
            mimeType = mimeType,
            upsert = true
        )
    }

    suspend fun uploadFacePhoto(
        session: UserSession,
        objectPath: String,
        bytes: ByteArray
    ): String {
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) {
            "Face photo must be between 1 byte and 5 MB"
        }
        return uploadBytesWithProgress(
            session = session,
            bucket = SupabaseConfig.BUCKET_SELLER_FACES,
            objectPath = objectPath,
            bytes = bytes,
            mimeType = "image/jpeg",
            upsert = false
        )
    }

    suspend fun deleteStorageObject(
        session: UserSession,
        bucket: String,
        objectPath: String
    ) = withContext(Dispatchers.IO) {
        val cleanPath = objectPath.trimStart('/')
        if (cleanPath.isBlank()) return@withContext
        val prefixes = JSONObject().apply {
            put("prefixes", JSONArray().apply { put(cleanPath) })
        }
        val batchRequest = baseHeaders(session.accessToken)
            .url("${SupabaseConfig.SUPABASE_URL}/storage/v1/object/$bucket")
            .header("Content-Type", "application/json")
            .delete(prefixes.toString().toRequestBody(jsonMediaType))
            .build()
        val (code, text) = executeRaw(batchRequest)
        if (code !in 200..299 && code != 404) {
            Log.w("SupabaseStorage", "Batch delete failed [$bucket/$cleanPath] ($code): $text")
            val encodedPath = cleanPath.split("/").joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            val singleRequest = baseHeaders(session.accessToken)
                .url("${SupabaseConfig.SUPABASE_URL}/storage/v1/object/$bucket/$encodedPath")
                .delete()
                .build()
            val (sCode, sText) = executeRaw(singleRequest)
            if (sCode !in 200..299 && sCode != 404) {
                Log.w("SupabaseStorage", "Single delete failed [$bucket/$cleanPath] ($sCode): $sText")
            }
        }
    }

    suspend fun createSignedUrl(
        session: UserSession,
        bucket: String,
        objectPath: String,
        expiresInSec: Int = 3600
    ): String? {
        if (objectPath.startsWith("http://") ||
            objectPath.startsWith("https://") ||
            objectPath.startsWith("content://") ||
            objectPath.startsWith("file://")
        ) {
            return objectPath
        }
        val cleanPath = objectPath.trimStart('/')
        val encodedPath = cleanPath.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val payload = JSONObject().apply { put("expiresIn", expiresInSec) }
        return try {
            val resp = executeJson(
                method = "POST",
                url = "${SupabaseConfig.SUPABASE_URL}/storage/v1/object/sign/$bucket/$encodedPath",
                bodyJson = payload.toString(),
                accessToken = session.accessToken
            )
            val json = JSONObject(resp)
            val rawSigned = listOf("signedURL", "signedUrl")
                .firstNotNullOfOrNull { k -> json.optString(k).takeIf { it.isNotBlank() && it != "null" } }
                ?: return null
            when {
                rawSigned.startsWith("http://") || rawSigned.startsWith("https://") -> rawSigned
                rawSigned.startsWith("/storage/v1/") -> "${SupabaseConfig.SUPABASE_URL}$rawSigned"
                rawSigned.startsWith("/") -> "${SupabaseConfig.SUPABASE_URL}/storage/v1$rawSigned"
                else -> "${SupabaseConfig.SUPABASE_URL}/storage/v1/$rawSigned"
            }
        } catch (e: Exception) {
            Log.e("SupabaseStorage", "Signed URL error [$bucket/$cleanPath]: ${e.message}")
            null
        }
    }

    suspend fun createSignedVerificationUrl(
        session: UserSession,
        objectPath: String,
        expiresInSec: Int = 3600
    ): String? {
        return createSignedUrl(
            session = session,
            bucket = SupabaseConfig.BUCKET_SELLER_KYC,
            objectPath = objectPath,
            expiresInSec = expiresInSec
        )
    }

    suspend fun downloadAuthenticatedStorageBytes(
        session: UserSession,
        bucket: String,
        objectPath: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val signedUrl = createSignedUrl(session, bucket, objectPath, expiresInSec = 600)
            ?: throw SupabaseException("Unable to access stored document")
        val req = Request.Builder().url(signedUrl).get().build()
        try {
            client.newCall(req).execute().use { resp ->
                NetworkReachability.markServerReachable()
                if (!resp.isSuccessful) {
                    throw SupabaseException("Failed to read stored document (${resp.code})", statusCode = resp.code)
                }
                resp.body?.bytes() ?: throw SupabaseException("Stored document is empty")
            }
        } catch (e: IOException) {
            throw SupabaseException(mapIoErrorMessage(e))
        }
    }
}
