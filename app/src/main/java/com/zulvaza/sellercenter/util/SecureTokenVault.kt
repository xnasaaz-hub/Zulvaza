package com.zulvaza.sellercenter.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM helper for encrypting session tokens
 * before persisting them to app-private DataStore preferences.
 * Never logs or exposes plaintext tokens.
 */
object SecureTokenVault {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "zulvaza_session_tokens_aes256"
    private const val ENCRYPTED_PREFIX = "enc:v1:"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128

    @Volatile
    private var cachedKey: SecretKey? = null

    private fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }
        synchronized(this) {
            cachedKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) {
                cachedKey = existing
                return existing
            }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            val created = generator.generateKey()
            cachedKey = created
            return created
        }
    }

    fun isEncrypted(storedValue: String): Boolean = storedValue.startsWith(ENCRYPTED_PREFIX)

    fun protectToken(plaintext: String): String {
        if (plaintext.isBlank()) return ""
        val key = getOrCreateKey()
        val encrypted = encryptWithKey(key, plaintext.toByteArray(Charsets.UTF_8))
        return ENCRYPTED_PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun revealToken(storedValue: String): String? {
        if (storedValue.isBlank()) return null
        if (!isEncrypted(storedValue)) {
            // Legacy plaintext token from pre-Keystore build; caller should re-save encrypted.
            return storedValue
        }
        return runCatching {
            val encoded = storedValue.removePrefix(ENCRYPTED_PREFIX)
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            val key = getOrCreateKey()
            String(decryptWithKey(key, payload), Charsets.UTF_8)
        }.getOrNull()
    }

    internal fun encryptWithKey(key: SecretKey, plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == GCM_IV_LEN) { "Unexpected GCM IV length: ${iv.size}" }
        val cipherText = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(iv.size + cipherText.size)
            .put(iv)
            .put(cipherText)
            .array()
    }

    internal fun decryptWithKey(key: SecretKey, payload: ByteArray): ByteArray {
        require(payload.size > GCM_IV_LEN + 16) { "Encrypted token payload is truncated" }
        val iv = payload.copyOfRange(0, GCM_IV_LEN)
        val cipherText = payload.copyOfRange(GCM_IV_LEN, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }
}
