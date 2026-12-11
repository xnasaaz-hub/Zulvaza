package com.zulvaza.sellercenter.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for storing sensitive
 * CNIC and live-selfie biometric bytes strictly inside app-private storage.
 */
object BiometricCryptoVault {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "zulvaza_kyc_biometric_aes256"
    private const val VAULT_DIR_NAME = "kyc_vault"
    private const val MAGIC = 0x5A564B59 // "ZVKY"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128

    const val SLOT_CNIC_FRONT_ORIGINAL = "cnic_front_orig"
    const val SLOT_CNIC_BACK_ORIGINAL = "cnic_back_orig"
    const val SLOT_SELFIE_ORIGINAL = "face_selfie_orig"
    const val SLOT_CNIC_PORTRAIT = "cnic_portrait"

    @Volatile
    private var cachedSecretKey: SecretKey? = null

    private fun getOrCreateKey(): SecretKey {
        cachedSecretKey?.let { return it }
        synchronized(this) {
            cachedSecretKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) {
                cachedSecretKey = existing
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
            cachedSecretKey = created
            return created
        }
    }

    private fun vaultDir(context: Context): File {
        return File(context.filesDir, VAULT_DIR_NAME).apply {
            runCatching { if (!exists()) mkdirs() }
        }
    }

    private fun slotFile(context: Context, slotKey: String): File {
        val safeName = slotKey.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".enc"
        return File(vaultDir(context), safeName)
    }

    fun saveEncrypted(context: Context, slotKey: String, plainBytes: ByteArray): Boolean {
        if (plainBytes.isEmpty()) return false
        return runCatching {
            val key = getOrCreateKey()
            val encrypted = encryptWithKey(key, plainBytes)
            val target = slotFile(context, slotKey)
            val tmp = File(vaultDir(context), "${target.name}.tmp")
            tmp.writeBytes(encrypted)
            if (target.exists()) {
                overwriteAndDeleteFile(target)
            }
            if (!tmp.renameTo(target)) {
                target.writeBytes(encrypted)
                overwriteAndDeleteFile(tmp)
            }
            true
        }.getOrDefault(false)
    }

    fun readDecrypted(context: Context, slotKey: String): ByteArray? {
        return runCatching {
            val file = slotFile(context, slotKey)
            if (!file.exists() || !file.isFile) return null
            val key = getOrCreateKey()
            decryptWithKey(key, file.readBytes())
        }.getOrNull()
    }

    fun hasEncrypted(context: Context, slotKey: String): Boolean {
        return runCatching {
            val file = slotFile(context, slotKey)
            file.exists() && file.length() > (4 + GCM_IV_LEN + 16)
        }.getOrDefault(false)
    }

    fun secureDeleteSlot(context: Context, slotKey: String): Boolean {
        return runCatching {
            val file = slotFile(context, slotKey)
            overwriteAndDeleteFile(file)
        }.getOrDefault(false)
    }

    /**
     * Securely wipes all encrypted KYC files and any residual cache preview files.
     */
    fun secureDeleteAll(context: Context): Int {
        return runCatching {
            var deletedCount = 0
            val dir = vaultDir(context)
            dir.listFiles()?.forEach { file ->
                if (overwriteAndDeleteFile(file)) deletedCount++
            }
            context.cacheDir.listFiles()?.forEach { file ->
                val name = file.name
                if (name.startsWith("kyc_preview_") || name.startsWith("face_preview_")) {
                    if (overwriteAndDeleteFile(file)) deletedCount++
                }
            }
            deletedCount
        }.getOrDefault(0)
    }

    fun storedSlotCount(context: Context): Int {
        return runCatching {
            vaultDir(context).listFiles()?.count { it.isFile && it.name.endsWith(".enc") } ?: 0
        }.getOrDefault(0)
    }

    private fun overwriteAndDeleteFile(file: File): Boolean {
        if (!file.exists()) return false
        return runCatching {
            val len = file.length().toInt().coerceAtLeast(0)
            if (len > 0) {
                RandomAccessFile(file, "rw").use { raf ->
                    val zeros = ByteArray(minOf(len, 8192))
                    var remaining = len
                    raf.seek(0L)
                    while (remaining > 0) {
                        val chunk = minOf(remaining, zeros.size)
                        raf.write(zeros, 0, chunk)
                        remaining -= chunk
                    }
                    raf.fd.sync()
                }
            }
            file.delete()
        }.getOrElse { file.delete() }
    }

    /**
     * Pure AES-GCM codec also testable directly on JVM unit tests.
     */
    fun encryptWithKey(key: SecretKey, plainBytes: ByteArray, ivOverride: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        if (ivOverride != null) {
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, ivOverride))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        }
        val iv = cipher.iv
        require(iv.size == GCM_IV_LEN) { "Unexpected GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + iv.size + ciphertext.size)
            .putInt(MAGIC)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decryptWithKey(key: SecretKey, envelope: ByteArray): ByteArray {
        require(envelope.size > 4 + GCM_IV_LEN + 16) { "Corrupted encrypted biometric envelope" }
        val buffer = ByteBuffer.wrap(envelope)
        val magic = buffer.int
        require(magic == MAGIC) { "Invalid biometric vault header" }
        val iv = ByteArray(GCM_IV_LEN)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun wipeByteArray(bytes: ByteArray?) {
        if (bytes != null) {
            bytes.fill(0)
        }
    }

    fun randomNonce(size: Int = 12): ByteArray {
        return ByteArray(size).also { SecureRandom().nextBytes(it) }
    }
}
