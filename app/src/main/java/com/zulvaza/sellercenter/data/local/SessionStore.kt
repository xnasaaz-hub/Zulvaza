package com.zulvaza.sellercenter.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.SocialProfile
import com.zulvaza.sellercenter.data.model.UserSession
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.theme.ThemeMode
import com.zulvaza.sellercenter.ui.theme.ThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.sellerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zulvaza_seller_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class OfflineWorkspaceCache(
    val verification: SellerVerification = SellerVerification(),
    val store: SellerStore? = null,
    val products: List<ProductItem> = emptyList()
)

class SessionStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CACHE_VERIFICATION = stringPreferencesKey("cache_verification")
        val CACHE_STORE = stringPreferencesKey("cache_store")
        val CACHE_PRODUCTS = stringPreferencesKey("cache_products")
        val PERMISSIONS_PROMPT_DONE = booleanPreferencesKey("permissions_prompt_done")
        val APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
        val APP_PIN_ENABLED = booleanPreferencesKey("app_pin_enabled")
        val APP_BIOMETRIC_ENABLED = booleanPreferencesKey("app_biometric_enabled")
        val PENDING_FCM_TOKEN = stringPreferencesKey("pending_fcm_token")
        val DEVICE_REGISTERED_FOR_PUSH = booleanPreferencesKey("device_registered_for_push")
        val AUTO_DOWNLOAD_UPDATES = booleanPreferencesKey("auto_download_updates")
        val ACTIVE_UPDATE_DOWNLOAD_ID = longPreferencesKey("active_update_download_id")
        val ACTIVE_UPDATE_VERSION_CODE = intPreferencesKey("active_update_version_code")
        val GUEST_MODE_ACTIVE = booleanPreferencesKey("guest_mode_active")
    }

    private fun pushDedupeKey(userId: String): Preferences.Key<String> =
        stringPreferencesKey("push_dedupe_v4_${userId.trim()}")

    private fun pinOfferedKey(userId: String): Preferences.Key<Boolean> =
        booleanPreferencesKey("pin_setup_offered_${userId.trim()}")

    private fun hashPin(pin: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("zulvaza_seller_pin_v1:${pin.trim()}".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Volatile
    private var inMemoryFallbackDeviceId: String? = null

    private fun getDevicePrefsOrNull(): SharedPreferences? {
        return runCatching {
            context.getSharedPreferences("zulvaza_device_prefs", Context.MODE_PRIVATE)
        }.getOrNull()
    }

    private val safePrefsFlow: Flow<Preferences> = context.sellerDataStore.data
        .catch { emit(emptyPreferences()) }

    private suspend fun readPrefsSafely(): Preferences {
        return runCatching { safePrefsFlow.first() }.getOrElse { emptyPreferences() }
    }

    private suspend fun safeEdit(transform: suspend (MutablePreferences) -> Unit) {
        runCatching {
            context.sellerDataStore.edit(transform)
        }
    }

    val themeModeFlow: Flow<ThemeMode> = safePrefsFlow.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        runCatching { ThemeMode.valueOf(raw ?: ThemeMode.LIGHT.name) }
            .getOrDefault(ThemeMode.LIGHT)
    }

    val themePresetFlow: Flow<ThemePreset> = safePrefsFlow.map { prefs ->
        val raw = prefs[Keys.THEME_PRESET]
        runCatching { ThemePreset.valueOf(raw ?: ThemePreset.SUNSET.name) }
            .getOrDefault(ThemePreset.SUNSET)
    }

    val autoDownloadUpdatesFlow: Flow<Boolean> = safePrefsFlow.map {
        it[Keys.AUTO_DOWNLOAD_UPDATES] ?: true
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefsHandle = getDevicePrefsOrNull()
        val persisted = runCatching {
            prefsHandle?.getString("zulvaza-seller-device", null)?.trim()
        }.getOrNull()
        if (!persisted.isNullOrBlank()) return persisted

        val prefs = readPrefsSafely()
        val legacy = prefs[Keys.DEVICE_ID]?.trim()?.takeIf { it.isNotBlank() }
        val resolved = legacy
            ?: inMemoryFallbackDeviceId
            ?: java.util.UUID.randomUUID().toString()
        inMemoryFallbackDeviceId = resolved
        runCatching {
            prefsHandle?.edit()?.putString("zulvaza-seller-device", resolved)?.apply()
        }
        return resolved
    }

    suspend fun saveSession(session: UserSession) {
        val encAccess = runCatching {
            com.zulvaza.sellercenter.util.SecureTokenVault.protectToken(session.accessToken)
        }.getOrNull()
        val encRefresh = runCatching {
            com.zulvaza.sellercenter.util.SecureTokenVault.protectToken(session.refreshToken)
        }.getOrNull()
        if (encAccess.isNullOrBlank() || encRefresh.isNullOrBlank()) {
            // Never fall back to persisting unencrypted auth tokens.
            return
        }
        safeEdit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = encAccess
            prefs[Keys.REFRESH_TOKEN] = encRefresh
            prefs[Keys.EXPIRES_AT] = session.expiresAtEpochSec
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.USER_EMAIL] = session.email
        }
    }

    suspend fun loadSession(): UserSession? {
        val prefs = readPrefsSafely()
        val storedAccess = prefs[Keys.ACCESS_TOKEN] ?: return null
        val storedRefresh = prefs[Keys.REFRESH_TOKEN] ?: return null
        val userId = prefs[Keys.USER_ID] ?: return null
        val email = prefs[Keys.USER_EMAIL] ?: ""
        val expiresAt = prefs[Keys.EXPIRES_AT] ?: 0L
        val access = com.zulvaza.sellercenter.util.SecureTokenVault.revealToken(storedAccess) ?: return null
        val refresh = com.zulvaza.sellercenter.util.SecureTokenVault.revealToken(storedRefresh) ?: return null
        if (access.isBlank() || userId.isBlank()) return null
        val loaded = UserSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = expiresAt,
            userId = userId,
            email = email
        )
        // Seamlessly migrate any legacy plaintext tokens to Keystore-encrypted storage
        if (!com.zulvaza.sellercenter.util.SecureTokenVault.isEncrypted(storedAccess) ||
            !com.zulvaza.sellercenter.util.SecureTokenVault.isEncrypted(storedRefresh)
        ) {
            saveSession(loaded)
        }
        return loaded
    }

    suspend fun clearSession() {
        safeEdit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.CACHE_VERIFICATION)
            prefs.remove(Keys.CACHE_STORE)
            prefs.remove(Keys.CACHE_PRODUCTS)
            prefs.remove(Keys.PENDING_FCM_TOKEN)
            prefs[Keys.DEVICE_REGISTERED_FOR_PUSH] = false
        }
    }

    suspend fun isGuestModeActive(): Boolean {
        return readPrefsSafely()[Keys.GUEST_MODE_ACTIVE] ?: false
    }

    suspend fun setGuestModeActive(active: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.GUEST_MODE_ACTIVE] = active
        }
    }

    suspend fun savePendingFcmToken(token: String) {
        if (token.isBlank()) return
        safeEdit { prefs ->
            prefs[Keys.PENDING_FCM_TOKEN] = token
        }
    }

    suspend fun loadPendingFcmToken(): String? {
        return readPrefsSafely()[Keys.PENDING_FCM_TOKEN]?.takeIf { it.isNotBlank() }
    }

    suspend fun setDeviceRegisteredForPush(registered: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.DEVICE_REGISTERED_FOR_PUSH] = registered
        }
    }

    suspend fun isDeviceRegisteredForPush(): Boolean {
        return readPrefsSafely()[Keys.DEVICE_REGISTERED_FOR_PUSH] ?: false
    }

    /**
     * Checks whether any of [keys] has already been recorded for [userId].
     */
    suspend fun hasAnyPushDedupe(userId: String, keys: Collection<String>): Boolean {
        val cleanKeys = keys.map { it.trim() }.filter { it.isNotBlank() }
        if (userId.isBlank() || cleanKeys.isEmpty()) return false
        val raw = readPrefsSafely()[pushDedupeKey(userId)] ?: return false
        val existing = hashSetOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) existing.add(item)
            }
        }
        return cleanKeys.any { it in existing }
    }

    /**
     * Records [keys] in the dedupe history scoped to [userId].
     */
    suspend fun recordPushDedupeKeys(userId: String, keys: Collection<String>) {
        val cleanKeys = keys.map { it.trim() }.filter { it.isNotBlank() }
        if (userId.isBlank() || cleanKeys.isEmpty()) return
        val prefKey = pushDedupeKey(userId)
        safeEdit { prefs ->
            val raw = prefs[prefKey]
            val existing = linkedSetOf<String>()
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i)
                        if (item.isNotBlank()) existing.add(item)
                    }
                }
            }
            existing.addAll(cleanKeys)
            val trimmed = if (existing.size > 160) existing.toList().takeLast(160) else existing.toList()
            prefs[prefKey] = JSONArray(trimmed).toString()
        }
    }

    /**
     * Records a notification dedupe key scoped to [userId].
     * Returns true if this key was already recorded (duplicate), false if newly recorded.
     */
    suspend fun checkAndRecordPushDedupe(userId: String, dedupeKey: String): Boolean {
        if (userId.isBlank() || dedupeKey.isBlank()) return false
        var alreadySeen = false
        val prefKey = pushDedupeKey(userId)
        safeEdit { prefs ->
            val raw = prefs[prefKey]
            val existing = linkedSetOf<String>()
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i)
                        if (item.isNotBlank()) existing.add(item)
                    }
                }
            }
            if (dedupeKey in existing) {
                alreadySeen = true
            } else {
                existing.add(dedupeKey)
                val trimmed = if (existing.size > 160) existing.toList().takeLast(160) else existing.toList()
                prefs[prefKey] = JSONArray(trimmed).toString()
            }
        }
        return alreadySeen
    }

    suspend fun setAutoDownloadUpdates(enabled: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.AUTO_DOWNLOAD_UPDATES] = enabled
        }
    }

    suspend fun isAutoDownloadUpdatesEnabled(): Boolean {
        return readPrefsSafely()[Keys.AUTO_DOWNLOAD_UPDATES] ?: true
    }

    suspend fun saveActiveUpdateDownload(downloadId: Long, versionCode: Int) {
        safeEdit { prefs ->
            prefs[Keys.ACTIVE_UPDATE_DOWNLOAD_ID] = downloadId
            prefs[Keys.ACTIVE_UPDATE_VERSION_CODE] = versionCode
        }
    }

    suspend fun loadActiveUpdateDownload(): Pair<Long, Int>? {
        val prefs = readPrefsSafely()
        val id = prefs[Keys.ACTIVE_UPDATE_DOWNLOAD_ID] ?: -1L
        val versionCode = prefs[Keys.ACTIVE_UPDATE_VERSION_CODE] ?: 0
        return if (id > 0L && versionCode > 0) id to versionCode else null
    }

    suspend fun clearActiveUpdateDownload() {
        safeEdit { prefs ->
            prefs.remove(Keys.ACTIVE_UPDATE_DOWNLOAD_ID)
            prefs.remove(Keys.ACTIVE_UPDATE_VERSION_CODE)
        }
    }

    suspend fun isPermissionsPromptDone(): Boolean {
        val prefs = readPrefsSafely()
        return prefs[Keys.PERMISSIONS_PROMPT_DONE] ?: false
    }

    suspend fun setPermissionsPromptDone() {
        safeEdit { it[Keys.PERMISSIONS_PROMPT_DONE] = true }
    }

    // ==================== 5-DIGIT APP LOCK PIN ====================

    suspend fun hasAppPin(): Boolean {
        val hash = readPrefsSafely()[Keys.APP_PIN_HASH]
        return !hash.isNullOrBlank()
    }

    suspend fun isAppPinEnabled(): Boolean {
        val prefs = readPrefsSafely()
        val hash = prefs[Keys.APP_PIN_HASH]
        val enabled = prefs[Keys.APP_PIN_ENABLED] ?: false
        return enabled && !hash.isNullOrBlank()
    }

    suspend fun isAppBiometricEnabled(): Boolean {
        val prefs = readPrefsSafely()
        val hash = prefs[Keys.APP_PIN_HASH]
        val bio = prefs[Keys.APP_BIOMETRIC_ENABLED] ?: false
        return bio && !hash.isNullOrBlank()
    }

    suspend fun setAppPin(
        pin: String,
        enabled: Boolean = true,
        biometricEnabled: Boolean? = null
    ) {
        val clean = pin.filter { it.isDigit() }
        require(clean.length == 5) { "PIN must be 5 digits" }
        context.sellerDataStore.edit { prefs ->
            prefs[Keys.APP_PIN_HASH] = hashPin(clean)
            prefs[Keys.APP_PIN_ENABLED] = enabled
            if (biometricEnabled != null) {
                prefs[Keys.APP_BIOMETRIC_ENABLED] = biometricEnabled && enabled
            }
        }
    }

    suspend fun verifyAppPin(pin: String): Boolean {
        val clean = pin.filter { it.isDigit() }
        if (clean.length != 5) return false
        val stored = readPrefsSafely()[Keys.APP_PIN_HASH] ?: return false
        return stored == hashPin(clean)
    }

    suspend fun setAppPinEnabled(enabled: Boolean) {
        safeEdit { prefs ->
            val hasHash = !prefs[Keys.APP_PIN_HASH].isNullOrBlank()
            prefs[Keys.APP_PIN_ENABLED] = enabled && hasHash
        }
    }

    suspend fun setAppBiometricEnabled(enabled: Boolean) {
        safeEdit { prefs ->
            val hasHash = !prefs[Keys.APP_PIN_HASH].isNullOrBlank()
            prefs[Keys.APP_BIOMETRIC_ENABLED] = enabled && hasHash
        }
    }

    suspend fun deleteAppPin() {
        safeEdit { prefs ->
            prefs.remove(Keys.APP_PIN_HASH)
            prefs[Keys.APP_PIN_ENABLED] = false
            prefs[Keys.APP_BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun wasPinSetupOffered(userId: String): Boolean {
        if (userId.isBlank()) return true
        return readPrefsSafely()[pinOfferedKey(userId)] ?: false
    }

    suspend fun markPinSetupOffered(userId: String) {
        if (userId.isBlank()) return
        safeEdit { it[pinOfferedKey(userId)] = true }
    }

    suspend fun saveWorkspaceCache(
        verification: SellerVerification,
        store: SellerStore?,
        products: List<ProductItem>
    ) {
        val serialized = runCatching {
            val verJson = JSONObject().apply {
                put("sellerId", verification.sellerId)
                put("status", verification.status.raw)
                put("reason", verification.reason ?: "")
                put("fullName", verification.details.fullName)
                put("cnic", verification.details.cnic)
                put("gender", verification.details.gender)
                put("dateOfBirth", verification.details.dateOfBirth)
                put("issueDate", verification.details.issueDate)
                put("expiryDate", verification.details.expiryDate)
                put("cnicFront", verification.details.cnicFront)
                put("cnicBack", verification.details.cnicBack)
                put("facePhoto", verification.details.facePhoto)
                put("phone", verification.details.phone)
                put("whatsapp", verification.details.whatsapp)
                put("city", verification.details.city)
                put("street", verification.details.street)
                put("state", verification.details.state)
                put("address", verification.details.address)
                put("address2", verification.details.address2)
                put("zipCode", verification.details.zipCode)
            }.toString()

            val storeJson = store?.let { st ->
                JSONObject().apply {
                    put("sellerId", st.sellerId)
                    put("shopName", st.shopName)
                    put("slug", st.slug)
                    put("bio", st.bio)
                    put("introduction", st.introduction)
                    put("logoPath", st.logoPath ?: "")
                    put("bannerPath", st.bannerPath ?: "")
                    val socials = JSONArray()
                    st.socialProfiles.forEach { sp ->
                        socials.put(JSONObject().apply {
                            put("platform", sp.platform)
                            put("url", sp.url)
                            put("active", sp.active)
                        })
                    }
                    put("socialProfiles", socials)
                }.toString()
            }

            val productsArr = JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("sellerId", p.sellerId)
                        put("name", p.name)
                        put("description", p.description)
                        put("price", p.price)
                        put("stock", p.stock)
                        put("sales", p.sales)
                        put("status", p.status.raw)
                        put("rejectionReason", p.rejectionReason ?: "")
                        put("imagePaths", JSONArray(p.imagePaths))
                        put("videoPath", p.videoPath ?: "")
                        put("productCode", p.productCode)
                        put("category", p.category)
                        put("subcategory", p.subcategory)
                        put("attributes", JSONObject(p.attributes))
                        put("createdAt", p.createdAt ?: "")
                    })
                }
            }.toString()

            Triple(verJson, storeJson, productsArr)
        }.getOrNull() ?: return

        safeEdit { prefs ->
            prefs[Keys.CACHE_VERIFICATION] = serialized.first
            if (serialized.second != null) prefs[Keys.CACHE_STORE] = serialized.second!! else prefs.remove(Keys.CACHE_STORE)
            prefs[Keys.CACHE_PRODUCTS] = serialized.third
        }
    }

    suspend fun loadWorkspaceCache(): OfflineWorkspaceCache? {
        val prefs = readPrefsSafely()
        val verStr = prefs[Keys.CACHE_VERIFICATION] ?: return null
        return try {
            val vObj = JSONObject(verStr)
            val verification = SellerVerification(
                sellerId = vObj.optString("sellerId"),
                status = VerificationStatus.fromRaw(vObj.optString("status")),
                reason = vObj.optString("reason").takeIf { it.isNotBlank() },
                details = SellerIdentityDetails(
                    fullName = vObj.optString("fullName"),
                    cnic = vObj.optString("cnic"),
                    gender = vObj.optString("gender", "male"),
                    dateOfBirth = vObj.optString("dateOfBirth"),
                    issueDate = vObj.optString("issueDate"),
                    expiryDate = vObj.optString("expiryDate"),
                    cnicFront = vObj.optString("cnicFront"),
                    cnicBack = vObj.optString("cnicBack"),
                    facePhoto = vObj.optString("facePhoto"),
                    phone = vObj.optString("phone"),
                    whatsapp = vObj.optString("whatsapp"),
                    city = vObj.optString("city"),
                    street = vObj.optString("street"),
                    state = vObj.optString("state"),
                    address = vObj.optString("address"),
                    address2 = vObj.optString("address2"),
                    zipCode = vObj.optString("zipCode")
                )
            )
            val store = prefs[Keys.CACHE_STORE]?.let { stStr ->
                val sObj = JSONObject(stStr)
                val sArr = sObj.optJSONArray("socialProfiles") ?: JSONArray()
                val socials = buildList {
                    for (i in 0 until sArr.length()) {
                        val sp = sArr.optJSONObject(i) ?: continue
                        add(SocialProfile(sp.optString("platform"), sp.optString("url"), sp.optBoolean("active", true)))
                    }
                }
                SellerStore(
                    sellerId = sObj.optString("sellerId"),
                    shopName = sObj.optString("shopName"),
                    slug = sObj.optString("slug"),
                    bio = sObj.optString("bio"),
                    introduction = sObj.optString("introduction"),
                    logoPath = sObj.optString("logoPath").takeIf { it.isNotBlank() },
                    bannerPath = sObj.optString("bannerPath").takeIf { it.isNotBlank() },
                    socialProfiles = socials
                )
            }
            val products = prefs[Keys.CACHE_PRODUCTS]?.let { pStr ->
                val pArr = JSONArray(pStr)
                buildList {
                    for (i in 0 until pArr.length()) {
                        val pObj = pArr.optJSONObject(i) ?: continue
                        val imgArr = pObj.optJSONArray("imagePaths") ?: JSONArray()
                        val imgs = buildList {
                            for (j in 0 until imgArr.length()) {
                                val s = imgArr.optString(j)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                        val attrsObj = pObj.optJSONObject("attributes")
                        val attrs = buildMap {
                            if (attrsObj != null) {
                                val keys = attrsObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    put(k, attrsObj.optString(k))
                                }
                            }
                        }
                        add(
                            ProductItem(
                                id = pObj.optString("id"),
                                sellerId = pObj.optString("sellerId"),
                                name = pObj.optString("name"),
                                description = pObj.optString("description"),
                                price = pObj.optDouble("price", 0.0),
                                stock = pObj.optInt("stock", 0),
                                sales = pObj.optInt("sales", 0),
                                status = ProductStatus.fromRaw(pObj.optString("status")),
                                rejectionReason = pObj.optString("rejectionReason").takeIf { it.isNotBlank() },
                                imagePaths = imgs,
                                videoPath = pObj.optString("videoPath").takeIf { it.isNotBlank() },
                                productCode = pObj.optString("productCode"),
                                category = pObj.optString("category"),
                                subcategory = pObj.optString("subcategory"),
                                attributes = attrs,
                                createdAt = pObj.optString("createdAt").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }.orEmpty()
            OfflineWorkspaceCache(verification = verification, store = store, products = products)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        safeEdit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        safeEdit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.name
        }
    }

    companion object {
        const val DEVICE_PUSH_SCOPE = "__device__"
    }
}
