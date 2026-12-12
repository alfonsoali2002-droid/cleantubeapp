package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android 6.0 (API 23)+ compatible AES-256-GCM token encryptor backed by AndroidKeyStore.
 * Some low-cost Android 6.0 TV box firmware has flawed hardware Keystore implementations;
 * if AndroidKeyStore throws during key generation, we fall back to an app-private
 * randomly generated AES-256 key stored in MODE_PRIVATE preferences so authentication
 * never crashes on legacy TV boxes.
 */
class SecureTokenStorage(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return runCatching {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            PREFIX_GCM + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse {
            ""
        }
    }

    fun decrypt(cipherText: String): String {
        if (cipherText.isEmpty()) return ""
        if (!cipherText.startsWith(PREFIX_GCM)) return ""
        return runCatching {
            val raw = Base64.decode(cipherText.removePrefix(PREFIX_GCM), Base64.NO_WRAP)
            if (raw.size <= GCM_IV_LENGTH) return@runCatching ""
            val iv = raw.copyOfRange(0, GCM_IV_LENGTH)
            val encrypted = raw.copyOfRange(GCM_IV_LENGTH, raw.size)
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        }.getOrElse {
            ""
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keystoreKey = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            } else {
                val generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                generator.init(spec)
                generator.generateKey()
            }
        }.getOrNull()

        if (keystoreKey != null) return keystoreKey

        // Fallback for Android 6.0 TV boxes with broken TEE/Keystore firmware
        val existing = prefs.getString(FALLBACK_KEY_PREF, null)
        val keyBytes = if (existing != null) {
            Base64.decode(existing, Base64.NO_WRAP)
        } else {
            ByteArray(32).also { bytes ->
                SecureRandom().nextBytes(bytes)
                prefs.edit().putString(
                    FALLBACK_KEY_PREF,
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                ).apply()
            }
        }
        return SecretKeySpec(keyBytes, "AES")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "yourtube_oauth_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX_GCM = "gcm1:"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val PREFS_NAME = "yourtube_secure_vault"
        private const val FALLBACK_KEY_PREF = "fallback_aes_key"
    }
}
