package com.rafi.teledrivenext.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EncryptionState(
    val configured: Boolean = false,
    val enabled: Boolean = false,
    val vaultMessageId: Long = 0L,
)

/**
 * On-device vault storage. Only wrapped keys are persisted:
 *  - master key wrapped by an Android Keystore AES-256-GCM key (daily use)
 *  - master key wrapped by the recovery passphrase (see VaultCrypto)
 * The plaintext master key and passphrase are never stored or logged.
 */
class VaultStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Volatile private var cachedMasterKey: ByteArray? = null

    fun state(): EncryptionState = EncryptionState(
        configured = prefs.getString(KEY_MASTER_KEYSTORE, null) != null,
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        vaultMessageId = prefs.getLong(KEY_VAULT_MESSAGE, 0L),
    )

    fun isEnabled(): Boolean = state().let { it.configured && it.enabled }

    /** Master key for daily use, unwrapped via Android Keystore. Null if not set up. */
    @Synchronized
    fun masterKey(): ByteArray? {
        cachedMasterKey?.let { return it.copyOf() }
        val encoded = prefs.getString(KEY_MASTER_KEYSTORE, null) ?: return null
        val master = keystoreDecrypt(encoded) ?: return null
        if (master.size != 32) return null
        cachedMasterKey = master
        return master.copyOf()
    }

    fun passphraseWrapped(): VaultCrypto.WrappedMasterKey? {
        val salt = prefs.getString(KEY_SALT, null)?.let { decode(it) } ?: return null
        val wrapped = prefs.getString(KEY_WRAPPED, null)?.let { decode(it) } ?: return null
        val iterations = prefs.getInt(KEY_ITERATIONS, 0)
        if (iterations <= 0) return null
        return VaultCrypto.WrappedMasterKey(
            salt, iterations, wrapped, prefs.getLong(KEY_CREATED, 0L),
        )
    }

    @Synchronized
    fun saveVault(
        masterKey: ByteArray,
        passphraseWrapped: VaultCrypto.WrappedMasterKey,
        enabled: Boolean,
        vaultMessageId: Long,
    ): Boolean {
        val ok = prefs.edit()
            .putString(KEY_MASTER_KEYSTORE, keystoreEncrypt(masterKey))
            .putString(KEY_SALT, encode(passphraseWrapped.salt))
            .putString(KEY_WRAPPED, encode(passphraseWrapped.wrapped))
            .putInt(KEY_ITERATIONS, passphraseWrapped.iterations)
            .putLong(KEY_CREATED, passphraseWrapped.createdAtMillis)
            .putBoolean(KEY_ENABLED, enabled)
            .putLong(KEY_VAULT_MESSAGE, vaultMessageId)
            .commit()
        if (ok) cachedMasterKey = masterKey.copyOf()
        return ok
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setVaultMessageId(messageId: Long) {
        prefs.edit().putLong(KEY_VAULT_MESSAGE, messageId).apply()
    }

    // ---- Local encrypted-file metadata cache.
    // Keyed by "chatId:messageId" (0.9.0 multi-channel: messageIds repeat
    // across channels). Legacy entries decode as "0:messageId" and are
    // used as a fallback until rewritten with a real chatId.
    // Lets the file list show real names without downloading ciphertext.
    // After reinstall this is empty until names are recovered from headers.

    fun metadataKey(chatId: Long, messageId: Long): String = "$chatId:$messageId"

    fun metadataCache(): Map<String, VaultCrypto.FileMetadata> {
        val raw = prefs.getString(KEY_METADATA, null) ?: return emptyMap()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size != 4) return@mapNotNull null
            val key = parts[0].takeIf { it.isNotBlank() } ?: return@mapNotNull null
            // Legacy numeric messageId -> "0:messageId".
            val normalized = if (key.contains(':')) key
                else key.toLongOrNull()?.let { "0:$it" } ?: return@mapNotNull null
            val name = decode(parts[1])?.decodeToString() ?: return@mapNotNull null
            val mime = decode(parts[2])?.decodeToString() ?: return@mapNotNull null
            val size = parts[3].toLongOrNull() ?: return@mapNotNull null
            normalized to VaultCrypto.FileMetadata(name, mime, size)
        }.toMap()
    }

    private fun saveMetadataCache(cache: Map<String, VaultCrypto.FileMetadata>) {
        val raw = cache.entries.joinToString("\n") { (key, meta) ->
            listOf(
                key,
                encode(meta.name.toByteArray(Charsets.UTF_8)),
                encode(meta.mimeType.toByteArray(Charsets.UTF_8)),
                meta.sizeBytes.toString(),
            ).joinToString("\t")
        }
        prefs.edit().putString(KEY_METADATA, raw).apply()
    }

    @Synchronized
    fun cacheMetadata(chatId: Long, messageId: Long, metadata: VaultCrypto.FileMetadata) {
        saveMetadataCache(
            metadataCache() - metadataKey(0L, messageId) +
                (metadataKey(chatId, messageId) to metadata))
    }

    fun removeMetadata(chatId: Long, messageId: Long) {
        saveMetadataCache(
            metadataCache() - metadataKey(chatId, messageId) -
                metadataKey(0L, messageId))
    }

    // ---- Android Keystore wrapping (same pattern as SecureTelegramStore) ----

    private fun keystoreEncrypt(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return encode(cipher.iv + cipher.doFinal(plaintext))
    }

    private fun keystoreDecrypt(encoded: String): ByteArray? = runCatching {
        val combined = decode(encoded) ?: return null
        require(combined.size > 12)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE, secretKey(),
            GCMParameterSpec(128, combined.copyOfRange(0, 12)),
        )
        cipher.doFinal(combined.copyOfRange(12, combined.size))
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

    private fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String): ByteArray? =
        runCatching { Base64.decode(text, Base64.NO_WRAP) }.getOrNull()

    private companion object {
        const val PREFS = "teledrive_vault"
        const val KEY_MASTER_KEYSTORE = "master_keystore_v1"
        const val KEY_SALT = "passphrase_salt_v1"
        const val KEY_WRAPPED = "passphrase_wrapped_v1"
        const val KEY_ITERATIONS = "pbkdf2_iterations_v1"
        const val KEY_CREATED = "vault_created_v1"
        const val KEY_ENABLED = "encryption_enabled_v1"
        const val KEY_VAULT_MESSAGE = "vault_message_id_v1"
        const val KEY_METADATA = "encrypted_metadata_cache_v1"
        const val KEY_ALIAS = "tg_drive_vault_master_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
