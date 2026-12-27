package com.rafi.teledrivenext.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Client-side encryption for TG Drive (0.8.0).
 *
 * Pure JVM crypto (no Android APIs) so it is unit-testable on the host.
 *
 * Key hierarchy:
 *  - Vault master key: random 256-bit, generated on device.
 *  - Wrapped by Android Keystore for daily use (see VaultStore) and by a
 *    passphrase-derived KEK (PBKDF2-HMAC-SHA256, >=210k iterations, random
 *    salt) for recovery. Only wrapped forms are ever stored/uploaded.
 *  - Per-file DEK: random 256-bit per file, wrapped by the master key inside
 *    the encrypted file header.
 *
 * File format v1:
 *  magic "TGDRVENC" (8) | version (1) | headerLen (4, BE) | header | chunks
 *  header = wrappedDekLen(4)+wrappedDek(nonce12+cipher) | baseNonce(12) |
 *           chunkSize(4) | plainSize(8) | metaLen(4)+metaCipher(nonce12+cipher)
 *  metaCipher encrypts (name, mime, size) under the DEK.
 *  chunk record = cipherLen(4) | finalFlag(1) | cipher bytes (incl. GCM tag)
 *  Chunk nonce = baseNonce with last 8 bytes XOR chunk index.
 *  Chunk AAD = SHA-256(header) | index(8) | finalFlag(1) | plainLen(4).
 *
 * Any tampering, reordering, truncation, wrong key or wrong passphrase fails
 * GCM verification and raises [VaultException]; callers must not present
 * partial plaintext.
 */
object VaultCrypto {
    const val FORMAT_VERSION = 1
    const val CHUNK_SIZE = 1024 * 1024
    const val PBKDF2_ITERATIONS = 210_000
    const val MIN_PASSPHRASE_LENGTH = 10
    const val ENCRYPTED_EXTENSION = ".tgenc"
    const val VAULT_FILE_NAME = "tg-drive-vault.tgvault"

    private val FILE_MAGIC = "TGDRVENC".toByteArray(Charsets.US_ASCII)
    private val VAULT_MAGIC = "TGDRVLT1".toByteArray(Charsets.US_ASCII)
    private const val GCM_TAG_BITS = 128
    private const val NONCE_BYTES = 12
    private const val KEY_BYTES = 32
    private const val SALT_BYTES = 32
    private const val MAX_HEADER_BYTES = 64 * 1024

    class VaultException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    data class FileMetadata(val name: String, val mimeType: String, val sizeBytes: Long)

    /** Passphrase-wrapped master key; safe to store and to upload for recovery. */
    data class WrappedMasterKey(
        val salt: ByteArray,
        val iterations: Int,
        val wrapped: ByteArray, // nonce + ciphertext
        val createdAtMillis: Long,
    ) {
        override fun equals(other: Any?): Boolean =
            other is WrappedMasterKey && salt.contentEquals(other.salt) &&
                iterations == other.iterations && wrapped.contentEquals(other.wrapped) &&
                createdAtMillis == other.createdAtMillis

        override fun hashCode(): Int =
            salt.contentHashCode() * 31 + wrapped.contentHashCode()
    }

    fun randomBytes(count: Int): ByteArray =
        ByteArray(count).also { SecureRandom().nextBytes(it) }

    fun generateMasterKey(): ByteArray = randomBytes(KEY_BYTES)

    fun isEncryptedFileName(name: String): Boolean =
        name.lowercase().endsWith(ENCRYPTED_EXTENSION)

    fun isVaultFileName(name: String): Boolean =
        name.lowercase().endsWith(".tgvault")

    /** Random, non-revealing document name for an encrypted upload. */
    fun encryptedUploadName(): String {
        val id = randomBytes(16).joinToString("") { "%02x".format(it) }
        return "$id$ENCRYPTED_EXTENSION"
    }

    // ---- Passphrase key wrapping ----

    private fun deriveKek(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        require(iterations >= 100_000) { "PBKDF2 iterations too low" }
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BYTES * 8)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun wrapMasterKey(
        masterKey: ByteArray,
        passphrase: CharArray,
        iterations: Int = PBKDF2_ITERATIONS,
        createdAtMillis: Long = System.currentTimeMillis(),
    ): WrappedMasterKey {
        require(masterKey.size == KEY_BYTES) { "master key must be 256-bit" }
        val salt = randomBytes(SALT_BYTES)
        val kek = deriveKek(passphrase, salt, iterations)
        try {
            val wrapped = aesGcmEncrypt(kek, masterKey, aad = VAULT_MAGIC)
            return WrappedMasterKey(salt, iterations, wrapped, createdAtMillis)
        } finally {
            kek.fill(0)
        }
    }

    /** @throws VaultException on wrong passphrase or tampered blob. */
    fun unwrapMasterKey(wrapped: WrappedMasterKey, passphrase: CharArray): ByteArray {
        val kek = deriveKek(passphrase, wrapped.salt, wrapped.iterations)
        try {
            val master = aesGcmDecrypt(kek, wrapped.wrapped, aad = VAULT_MAGIC)
            if (master.size != KEY_BYTES) throw VaultException("Recovered key has wrong size.")
            return master
        } catch (e: AEADBadTagException) {
            throw VaultException("Wrong passphrase, or the recovery data is damaged.", e)
        } finally {
            kek.fill(0)
        }
    }

    // ---- Recovery blob (uploaded to the private channel) ----

    fun encodeRecoveryBlob(wrapped: WrappedMasterKey): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            data.write(VAULT_MAGIC)
            data.writeByte(FORMAT_VERSION)
            data.writeInt(wrapped.iterations)
            data.writeLong(wrapped.createdAtMillis)
            data.writeInt(wrapped.salt.size); data.write(wrapped.salt)
            data.writeInt(wrapped.wrapped.size); data.write(wrapped.wrapped)
        }
        return out.toByteArray()
    }

    fun decodeRecoveryBlob(bytes: ByteArray): WrappedMasterKey {
        try {
            DataInputStream(ByteArrayInputStream(bytes)).use { data ->
                val magic = ByteArray(VAULT_MAGIC.size).also { data.readFully(it) }
                if (!magic.contentEquals(VAULT_MAGIC)) {
                    throw VaultException("This is not a TG Drive vault recovery file.")
                }
                val version = data.readByte().toInt()
                if (version != FORMAT_VERSION) {
                    throw VaultException("Unsupported vault format version $version.")
                }
                val iterations = data.readInt()
                val created = data.readLong()
                val salt = readBounded(data, 1024)
                val wrapped = readBounded(data, 4096)
                return WrappedMasterKey(salt, iterations, wrapped, created)
            }
        } catch (e: VaultException) {
            throw e
        } catch (e: Exception) {
            throw VaultException("Vault recovery file is damaged.", e)
        }
    }

    // ---- File encryption ----

    /**
     * Streaming encryption. [plainSize] must be the exact plaintext length
     * (known from the staging file). [onProgress] receives plaintext bytes done.
     */
    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        masterKey: ByteArray,
        metadata: FileMetadata,
        chunkSize: Int = CHUNK_SIZE,
        onProgress: (Long) -> Unit = {},
    ) {
        require(masterKey.size == KEY_BYTES) { "master key must be 256-bit" }
        require(chunkSize in 1024..(16 * 1024 * 1024)) { "bad chunk size" }
        val dek = randomBytes(KEY_BYTES)
        try {
            val baseNonce = randomBytes(NONCE_BYTES)
            val wrappedDek = aesGcmEncrypt(masterKey, dek, aad = FILE_MAGIC)
            val metaPlain = encodeMetadata(metadata)
            val metaCipher = aesGcmEncrypt(dek, metaPlain, aad = FILE_MAGIC)
            val header = ByteArrayOutputStream().also { buffer ->
                DataOutputStream(buffer).use { data ->
                    data.writeInt(wrappedDek.size); data.write(wrappedDek)
                    data.write(baseNonce)
                    data.writeInt(chunkSize)
                    data.writeLong(metadata.sizeBytes)
                    data.writeInt(metaCipher.size); data.write(metaCipher)
                }
            }.toByteArray()
            val headerHash = sha256(header)

            val out = DataOutputStream(output)
            out.write(FILE_MAGIC)
            out.writeByte(FORMAT_VERSION)
            out.writeInt(header.size)
            out.write(header)

            val buffer = ByteArray(chunkSize)
            var index = 0L
            var totalRead = 0L
            var pending: ByteArray? = readChunk(input, buffer)
            if (pending == null) pending = ByteArray(0) // empty file: one final chunk
            while (true) {
                val chunk = pending!!
                val next = if (chunk.size < chunkSize) null else readChunk(input, buffer)
                val isFinal = next == null
                val cipher = aesGcmEncryptWithNonce(
                    dek, chunkNonce(baseNonce, index), chunk,
                    aad = chunkAad(headerHash, index, isFinal, chunk.size),
                )
                out.writeInt(cipher.size)
                out.writeByte(if (isFinal) 1 else 0)
                out.write(cipher)
                totalRead += chunk.size
                onProgress(totalRead)
                if (isFinal) break
                pending = next
                index++
            }
            out.flush()
            if (totalRead != metadata.sizeBytes) {
                throw VaultException(
                    "File changed while encrypting (expected ${metadata.sizeBytes} bytes, read $totalRead).",
                )
            }
        } finally {
            dek.fill(0)
        }
    }

    /** Reads and verifies the header only; returns original metadata. */
    fun readMetadata(input: InputStream, masterKey: ByteArray): FileMetadata {
        val header = readHeader(input)
        val dek = unwrapDek(header, masterKey)
        try {
            return decryptMetadata(header, dek)
        } finally {
            dek.fill(0)
        }
    }

    fun hasEncryptedHeader(input: InputStream): Boolean {
        val magic = ByteArray(FILE_MAGIC.size)
        var read = 0
        while (read < magic.size) {
            val n = input.read(magic, read, magic.size - read)
            if (n < 0) return false
            read += n
        }
        return magic.contentEquals(FILE_MAGIC)
    }

    /**
     * Streaming decryption with full verification. On any failure throws
     * [VaultException]; whatever was written to [output] is partial and the
     * caller must delete it, never present it.
     */
    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        masterKey: ByteArray,
        onProgress: (Long) -> Unit = {},
    ): FileMetadata {
        val header = readHeader(input)
        val dek = unwrapDek(header, masterKey)
        try {
            val metadata = decryptMetadata(header, dek)
            if (metadata.sizeBytes != header.plainSize) {
                throw VaultException("Encrypted file header is inconsistent.")
            }
            val headerHash = sha256(header.raw)
            val data = DataInputStream(input)
            var index = 0L
            var totalWritten = 0L
            while (true) {
                val cipherLen = try {
                    data.readInt()
                } catch (e: EOFException) {
                    throw VaultException("Encrypted file is truncated.", e)
                }
                val finalFlag = data.readByte().toInt()
                if (finalFlag != 0 && finalFlag != 1) {
                    throw VaultException("Encrypted file is damaged.")
                }
                val isFinal = finalFlag == 1
                if (cipherLen < 16 || cipherLen > header.chunkSize + 16) {
                    throw VaultException("Encrypted file is damaged.")
                }
                val cipher = ByteArray(cipherLen)
                try {
                    data.readFully(cipher)
                } catch (e: EOFException) {
                    throw VaultException("Encrypted file is truncated.", e)
                }
                val plainLen = cipherLen - 16
                if (!isFinal && plainLen != header.chunkSize) {
                    throw VaultException("Encrypted file is damaged.")
                }
                val plain = try {
                    aesGcmDecryptWithNonce(
                        dek, chunkNonce(header.baseNonce, index), cipher,
                        aad = chunkAad(headerHash, index, isFinal, plainLen),
                    )
                } catch (e: AEADBadTagException) {
                    throw VaultException(
                        "Decryption failed: wrong key or the file was tampered with.", e,
                    )
                }
                output.write(plain)
                totalWritten += plain.size
                onProgress(totalWritten)
                index++
                if (isFinal) break
            }
            output.flush()
            if (totalWritten != metadata.sizeBytes) {
                throw VaultException("Decrypted size does not match the original file.")
            }
            // No trailing data may follow the final chunk.
            if (data.read() != -1) throw VaultException("Encrypted file has trailing data.")
            return metadata
        } finally {
            dek.fill(0)
        }
    }

    /** Enable-time self test: encrypt + decrypt a test blob and verify bytes. */
    fun selfTest(masterKey: ByteArray): Boolean = runCatching {
        val plain = randomBytes(100_003)
        val encrypted = ByteArrayOutputStream()
        encryptStream(
            ByteArrayInputStream(plain), encrypted, masterKey,
            FileMetadata("self-test.bin", "application/octet-stream", plain.size.toLong()),
            chunkSize = 16 * 1024,
        )
        val decrypted = ByteArrayOutputStream()
        val meta = decryptStream(
            ByteArrayInputStream(encrypted.toByteArray()), decrypted, masterKey,
        )
        meta.name == "self-test.bin" && decrypted.toByteArray().contentEquals(plain)
    }.getOrDefault(false)

    // ---- Internals ----

    private class Header(
        val raw: ByteArray,
        val wrappedDek: ByteArray,
        val baseNonce: ByteArray,
        val chunkSize: Int,
        val plainSize: Long,
        val metaCipher: ByteArray,
    )

    private fun readHeader(input: InputStream): Header {
        val data = DataInputStream(input)
        try {
            val magic = ByteArray(FILE_MAGIC.size).also { data.readFully(it) }
            if (!magic.contentEquals(FILE_MAGIC)) {
                throw VaultException("This file is not a TG Drive encrypted file.")
            }
            val version = data.readByte().toInt()
            if (version != FORMAT_VERSION) {
                throw VaultException("Unsupported encrypted file version $version.")
            }
            val headerLen = data.readInt()
            if (headerLen !in 1..MAX_HEADER_BYTES) {
                throw VaultException("Encrypted file header is damaged.")
            }
            val raw = ByteArray(headerLen).also { data.readFully(it) }
            DataInputStream(ByteArrayInputStream(raw)).use { h ->
                val wrappedDek = readBounded(h, 4096)
                val baseNonce = ByteArray(NONCE_BYTES).also { h.readFully(it) }
                val chunkSize = h.readInt()
                if (chunkSize !in 1024..(16 * 1024 * 1024)) {
                    throw VaultException("Encrypted file header is damaged.")
                }
                val plainSize = h.readLong()
                if (plainSize < 0) throw VaultException("Encrypted file header is damaged.")
                val metaCipher = readBounded(h, MAX_HEADER_BYTES)
                return Header(raw, wrappedDek, baseNonce, chunkSize, plainSize, metaCipher)
            }
        } catch (e: VaultException) {
            throw e
        } catch (e: Exception) {
            throw VaultException("Encrypted file is damaged or truncated.", e)
        }
    }

    private fun unwrapDek(header: Header, masterKey: ByteArray): ByteArray {
        require(masterKey.size == KEY_BYTES) { "master key must be 256-bit" }
        return try {
            aesGcmDecrypt(masterKey, header.wrappedDek, aad = FILE_MAGIC)
                .also { if (it.size != KEY_BYTES) throw VaultException("Bad file key.") }
        } catch (e: AEADBadTagException) {
            throw VaultException(
                "Cannot decrypt: this file belongs to a different vault key.", e,
            )
        }
    }

    private fun decryptMetadata(header: Header, dek: ByteArray): FileMetadata {
        val plain = try {
            aesGcmDecrypt(dek, header.metaCipher, aad = FILE_MAGIC)
        } catch (e: AEADBadTagException) {
            throw VaultException("Encrypted file metadata is damaged.", e)
        }
        try {
            DataInputStream(ByteArrayInputStream(plain)).use { data ->
                val name = readBounded(data, 8192).decodeToString()
                val mime = readBounded(data, 1024).decodeToString()
                val size = data.readLong()
                if (name.isBlank() || size < 0) throw VaultException("Bad metadata.")
                return FileMetadata(name, mime.ifBlank { "application/octet-stream" }, size)
            }
        } catch (e: VaultException) {
            throw e
        } catch (e: Exception) {
            throw VaultException("Encrypted file metadata is damaged.", e)
        }
    }

    private fun encodeMetadata(metadata: FileMetadata): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            val name = metadata.name.toByteArray(Charsets.UTF_8)
            val mime = metadata.mimeType.toByteArray(Charsets.UTF_8)
            data.writeInt(name.size); data.write(name)
            data.writeInt(mime.size); data.write(mime)
            data.writeLong(metadata.sizeBytes)
        }
        return out.toByteArray()
    }

    private fun readBounded(data: DataInputStream, max: Int): ByteArray {
        val len = data.readInt()
        if (len !in 0..max) throw VaultException("Damaged data.")
        return ByteArray(len).also { data.readFully(it) }
    }

    private fun readChunk(input: InputStream, buffer: ByteArray): ByteArray? {
        var read = 0
        while (read < buffer.size) {
            val n = input.read(buffer, read, buffer.size - read)
            if (n < 0) break
            read += n
        }
        return if (read == 0) null else buffer.copyOf(read)
    }

    private fun chunkNonce(baseNonce: ByteArray, index: Long): ByteArray {
        val nonce = baseNonce.copyOf()
        for (i in 0 until 8) {
            nonce[NONCE_BYTES - 1 - i] =
                (nonce[NONCE_BYTES - 1 - i].toInt() xor (index ushr (8 * i)).toInt()).toByte()
        }
        return nonce
    }

    private fun chunkAad(
        headerHash: ByteArray, index: Long, isFinal: Boolean, plainLen: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            data.write(headerHash)
            data.writeLong(index)
            data.writeByte(if (isFinal) 1 else 0)
            data.writeInt(plainLen)
        }
        return out.toByteArray()
    }

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    private fun aesGcmEncrypt(key: ByteArray, plain: ByteArray, aad: ByteArray): ByteArray {
        val nonce = randomBytes(NONCE_BYTES)
        return nonce + aesGcmEncryptWithNonce(key, nonce, plain, aad)
    }

    private fun aesGcmDecrypt(key: ByteArray, combined: ByteArray, aad: ByteArray): ByteArray {
        if (combined.size < NONCE_BYTES + 16) throw VaultException("Damaged encrypted data.")
        val nonce = combined.copyOfRange(0, NONCE_BYTES)
        val cipher = combined.copyOfRange(NONCE_BYTES, combined.size)
        return aesGcmDecryptWithNonce(key, nonce, cipher, aad)
    }

    private fun aesGcmEncryptWithNonce(
        key: ByteArray, nonce: ByteArray, plain: ByteArray, aad: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, nonce),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(plain)
    }

    private fun aesGcmDecryptWithNonce(
        key: ByteArray, nonce: ByteArray, cipherBytes: ByteArray, aad: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, nonce),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(cipherBytes)
    }
}
