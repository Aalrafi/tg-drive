package com.rafi.teledrivenext.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rafi.teledrivenext.core.telegram.TelegramApiCredentials
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureTelegramStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadCredentials(): TelegramApiCredentials? {
        val encrypted = preferences.getString(KEY_CREDENTIALS, null) ?: return null
        val plaintext = decrypt(encrypted) ?: return null
        val parts = plaintext.decodeToString().split("\n", limit = 2)
        if (parts.size != 2) return null
        val apiId = parts[0].toIntOrNull() ?: return null
        return TelegramApiCredentials(apiId = apiId, apiHash = parts[1])
            .takeIf { it.isValid() }
    }

    fun saveCredentials(credentials: TelegramApiCredentials): Boolean {
        if (!credentials.isValid()) return false
        val plaintext = "${credentials.apiId}\n${credentials.apiHash}".encodeToByteArray()
        return preferences.edit()
            .putString(KEY_CREDENTIALS, encrypt(plaintext))
            .commit()
    }

    fun clearCredentials() {
        preferences.edit().remove(KEY_CREDENTIALS).apply()
    }

    fun loadOrCreateDatabaseEncryptionKey(): ByteArray {
        val encrypted = preferences.getString(KEY_DATABASE_KEY, null)
        if (encrypted != null) {
            decrypt(encrypted)?.takeIf { it.size == DATABASE_KEY_BYTES }?.let { return it }
        }

        val key = ByteArray(DATABASE_KEY_BYTES).also { SecureRandom().nextBytes(it) }
        check(
            preferences.edit()
                .putString(KEY_DATABASE_KEY, encrypt(key))
                .commit(),
        ) { "Could not save the encrypted Telegram database key." }
        return key
    }

    private fun encrypt(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(plaintext)
        val combined = cipher.iv + ciphertext
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): ByteArray? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > GCM_IV_BYTES)
        val iv = combined.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(ciphertext)
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "secure_telegram_store"
        const val KEY_CREDENTIALS = "api_credentials_v1"
        const val KEY_DATABASE_KEY = "database_key_v1"
        const val KEY_ALIAS = "teledrive_next_telegram_store_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val DATABASE_KEY_BYTES = 32
    }
}
