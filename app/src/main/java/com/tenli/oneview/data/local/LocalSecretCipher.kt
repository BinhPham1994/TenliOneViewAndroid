package com.tenli.oneview.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Mã hóa cục bộ chuỗi nhạy cảm (JWT, mật khẩu lưu để re-login) bằng khóa AES-256-GCM trong Android Keystore.
 * Tương thích ngược hoàn toàn với dữ liệu plaintext cũ (chỉ giải mã khi có tiền tố `enc_v1:`).
 */
internal object LocalSecretCipher {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "tenli_oneview_session_aes_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc_v1:"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    private val lock = Any()

    /** Cache khóa Keystore để tránh mỗi lần mã hóa/giải mã lại phải `KeyStore.load()` + `getEntry()` (IPC tới keystore). */
    @Volatile
    private var cachedKey: SecretKey? = null

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty() || plainText.startsWith(PREFIX)) return plainText
        return synchronized(lock) {
            runCatching {
                val key = getOrCreateSecretKey() ?: return@runCatching plainText
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                val combined = ByteArray(iv.size + encrypted.size)
                System.arraycopy(iv, 0, combined, 0, iv.size)
                System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
                PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            }.getOrDefault(plainText)
        }
    }

    fun decrypt(stored: String?): String {
        if (stored.isNullOrEmpty()) return ""
        if (!stored.startsWith(PREFIX)) return stored
        return synchronized(lock) {
            runCatching {
                val key = getExistingSecretKey() ?: return@runCatching ""
                val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
                if (raw.size <= GCM_IV_LENGTH) return@runCatching ""
                val iv = raw.copyOfRange(0, GCM_IV_LENGTH)
                val ciphertext = raw.copyOfRange(GCM_IV_LENGTH, raw.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            }.getOrDefault("")
        }
    }

    private fun getExistingSecretKey(): SecretKey? {
        cachedKey?.let { return it }
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?.also { cachedKey = it }
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey().also { cachedKey = it }
    }
}
