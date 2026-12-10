package com.example.core.util

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class KeyDecryptResult(
    val key: String,
    val isLegacyPlaintext: Boolean = false,
    val keystoreInvalidated: Boolean = false,
)

/**
 * Encrypts sensitive user credentials (such as the user's Gemini API key) at rest
 * using AES-256-GCM backed by AndroidKeyStore.
 */
object ApiKeyCipher {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "grafeno_api_key_aes_v1"
    private const val LEGACY_KEY_ALIAS = "lumacine_api_key_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc:v1:"
    private const val GCM_TAG_BITS = 128

    @Volatile
    private var robolectricTestKey: SecretKey? = null

    fun encrypt(plainText: String): String {
        val clean = plainText.trim()
        if (clean.isBlank()) return ""
        val key = getOrCreateKey() ?: return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$PREFIX$ivB64:$dataB64"
        }.getOrDefault("")
    }

    fun decrypt(storedValue: String): String = decryptWithStatus(storedValue).key

    fun decryptWithStatus(storedValue: String): KeyDecryptResult {
        if (storedValue.isBlank()) return KeyDecryptResult(key = "")
        if (!storedValue.startsWith(PREFIX)) {
            return KeyDecryptResult(
                key = storedValue.trim(),
                isLegacyPlaintext = true,
                keystoreInvalidated = false,
            )
        }
        val payload = storedValue.removePrefix(PREFIX)
        val parts = payload.split(':')
        if (parts.size != 2) {
            return KeyDecryptResult(key = "", keystoreInvalidated = true)
        }
        val iv = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull()
            ?: return KeyDecryptResult(key = "", keystoreInvalidated = true)
        val cipherBytes = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull()
            ?: return KeyDecryptResult(key = "", keystoreInvalidated = true)

        val primaryKey = getOrCreateKey()
        if (primaryKey != null) {
            decryptWithKey(primaryKey, iv, cipherBytes)?.let {
                return KeyDecryptResult(key = it)
            }
        }
        val legacyKey = findExistingKey(LEGACY_KEY_ALIAS)
        if (legacyKey != null) {
            decryptWithKey(legacyKey, iv, cipherBytes)?.let {
                return KeyDecryptResult(key = it, isLegacyPlaintext = true)
            }
        }
        return KeyDecryptResult(key = "", keystoreInvalidated = true)
    }

    private fun decryptWithKey(key: SecretKey, iv: ByteArray, cipherBytes: ByteArray): String? {
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    fun isEncryptedFormat(storedValue: String): Boolean = storedValue.startsWith(PREFIX)

    private fun isRobolectricEnvironment(): Boolean {
        return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true) ||
            Build.PRODUCT.contains("robolectric", ignoreCase = true) ||
            runCatching {
                Class.forName("org.robolectric.RuntimeEnvironment")
                true
            }.getOrDefault(false)
    }

    private fun findExistingKey(alias: String): SecretKey? {
        if (isRobolectricEnvironment()) return null
        return runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey? {
        if (isRobolectricEnvironment()) {
            return getOrCreateRobolectricKey()
        }
        return runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) return@runCatching existing

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            generator.generateKey()
        }.getOrNull()
    }

    private fun getOrCreateRobolectricKey(): SecretKey {
        robolectricTestKey?.let { return it }
        synchronized(this) {
            robolectricTestKey?.let { return it }
            val gen = KeyGenerator.getInstance("AES")
            gen.init(256)
            return gen.generateKey().also { robolectricTestKey = it }
        }
    }
}
