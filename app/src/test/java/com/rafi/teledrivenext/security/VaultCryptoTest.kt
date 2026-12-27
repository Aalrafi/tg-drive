package com.rafi.teledrivenext.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultCryptoTest {
    private val master = VaultCrypto.generateMasterKey()

    private fun encrypt(plain: ByteArray, chunkSize: Int = 64 * 1024): ByteArray {
        val out = ByteArrayOutputStream()
        VaultCrypto.encryptStream(
            ByteArrayInputStream(plain), out, master,
            VaultCrypto.FileMetadata("photo 01.jpg", "image/jpeg", plain.size.toLong()),
            chunkSize = chunkSize,
        )
        return out.toByteArray()
    }

    private fun decrypt(bytes: ByteArray, key: ByteArray = master): Pair<ByteArray, VaultCrypto.FileMetadata> {
        val out = ByteArrayOutputStream()
        val meta = VaultCrypto.decryptStream(ByteArrayInputStream(bytes), out, key)
        return out.toByteArray() to meta
    }

    @Test fun roundTripSmall() {
        val plain = "hello tg drive".toByteArray()
        val (decrypted, meta) = decrypt(encrypt(plain))
        assertArrayEquals(plain, decrypted)
        assertEquals("photo 01.jpg", meta.name)
        assertEquals("image/jpeg", meta.mimeType)
        assertEquals(plain.size.toLong(), meta.sizeBytes)
    }

    @Test fun roundTripEmpty() {
        val (decrypted, meta) = decrypt(encrypt(ByteArray(0)))
        assertEquals(0, decrypted.size)
        assertEquals(0L, meta.sizeBytes)
    }

    @Test fun roundTripMultiChunk() {
        val plain = VaultCrypto.randomBytes(300_001)
        val encrypted = encrypt(plain, chunkSize = 64 * 1024)
        assertFalse(encrypted.contentEquals(plain))
        val (decrypted, _) = decrypt(encrypted)
        assertArrayEquals(plain, decrypted)
    }

    @Test fun exactChunkBoundary() {
        val plain = VaultCrypto.randomBytes(128 * 1024)
        val (decrypted, _) = decrypt(encrypt(plain, chunkSize = 64 * 1024))
        assertArrayEquals(plain, decrypted)
    }

    @Test fun headerMetadataWithoutDecrypting() {
        val plain = VaultCrypto.randomBytes(1000)
        val meta = VaultCrypto.readMetadata(ByteArrayInputStream(encrypt(plain)), master)
        assertEquals("photo 01.jpg", meta.name)
        assertEquals(1000L, meta.sizeBytes)
    }

    @Test fun tamperedChunkFails() {
        val encrypted = encrypt(VaultCrypto.randomBytes(5000))
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(VaultCrypto.VaultException::class.java) { decrypt(encrypted) }
    }

    @Test fun tamperedHeaderFails() {
        val encrypted = encrypt(VaultCrypto.randomBytes(5000))
        // Flip a byte inside the header (after magic+version+headerLen).
        encrypted[20] = (encrypted[20].toInt() xor 1).toByte()
        assertThrows(VaultCrypto.VaultException::class.java) { decrypt(encrypted) }
    }

    @Test fun truncatedFails() {
        val encrypted = encrypt(VaultCrypto.randomBytes(200_000), chunkSize = 64 * 1024)
        assertThrows(VaultCrypto.VaultException::class.java) {
            decrypt(encrypted.copyOf(encrypted.size - 10))
        }
        assertThrows(VaultCrypto.VaultException::class.java) {
            decrypt(encrypted.copyOf(100))
        }
    }

    @Test fun reorderedChunksFail() {
        // Two full chunks + final: swap chunk records 0 and 1.
        val plain = VaultCrypto.randomBytes(64 * 1024 * 2 + 10)
        val encrypted = encrypt(plain, chunkSize = 64 * 1024)
        val headerLen = java.nio.ByteBuffer.wrap(encrypted, 9, 4).int
        val chunksStart = 13 + headerLen
        val recordLen = 4 + 1 + 64 * 1024 + 16
        val reordered = encrypted.copyOf()
        System.arraycopy(encrypted, chunksStart, reordered, chunksStart + recordLen, recordLen)
        System.arraycopy(encrypted, chunksStart + recordLen, reordered, chunksStart, recordLen)
        assertThrows(VaultCrypto.VaultException::class.java) { decrypt(reordered) }
    }

    @Test fun wrongMasterKeyFails() {
        val encrypted = encrypt("secret".toByteArray())
        assertThrows(VaultCrypto.VaultException::class.java) {
            decrypt(encrypted, VaultCrypto.generateMasterKey())
        }
    }

    @Test fun trailingDataFails() {
        val encrypted = encrypt("secret".toByteArray()) + byteArrayOf(1, 2, 3)
        assertThrows(VaultCrypto.VaultException::class.java) { decrypt(encrypted) }
    }

    @Test fun unsupportedVersionRejected() {
        val encrypted = encrypt("secret".toByteArray())
        encrypted[8] = 99
        assertThrows(VaultCrypto.VaultException::class.java) { decrypt(encrypted) }
    }

    @Test fun passphraseWrapRoundTripAndWrongPassphrase() {
        val wrapped = VaultCrypto.wrapMasterKey(master, "correct horse battery".toCharArray())
        assertArrayEquals(
            master,
            VaultCrypto.unwrapMasterKey(wrapped, "correct horse battery".toCharArray()),
        )
        assertThrows(VaultCrypto.VaultException::class.java) {
            VaultCrypto.unwrapMasterKey(wrapped, "wrong passphrase".toCharArray())
        }
        assertTrue(wrapped.iterations >= 210_000)
        assertFalse(wrapped.wrapped.contentEquals(master))
    }

    @Test fun recoveryBlobRoundTrip() {
        val wrapped = VaultCrypto.wrapMasterKey(master, "recovery-pass-123".toCharArray())
        val decoded = VaultCrypto.decodeRecoveryBlob(VaultCrypto.encodeRecoveryBlob(wrapped))
        assertEquals(wrapped, decoded)
        assertArrayEquals(
            master,
            VaultCrypto.unwrapMasterKey(decoded, "recovery-pass-123".toCharArray()),
        )
    }

    @Test fun recoveryBlobTamperFails() {
        val wrapped = VaultCrypto.wrapMasterKey(master, "recovery-pass-123".toCharArray())
        val blob = VaultCrypto.encodeRecoveryBlob(wrapped)
        blob[blob.lastIndex] = (blob.last().toInt() xor 1).toByte()
        val decoded = VaultCrypto.decodeRecoveryBlob(blob)
        assertThrows(VaultCrypto.VaultException::class.java) {
            VaultCrypto.unwrapMasterKey(decoded, "recovery-pass-123".toCharArray())
        }
    }

    @Test fun selfTestPasses() {
        assertTrue(VaultCrypto.selfTest(master))
    }

    @Test fun encryptedNamesDoNotRevealOriginal() {
        val name = VaultCrypto.encryptedUploadName()
        assertTrue(name.endsWith(".tgenc"))
        assertFalse(name.contains("photo"))
        assertTrue(VaultCrypto.isEncryptedFileName(name))
        assertTrue(VaultCrypto.isVaultFileName(VaultCrypto.VAULT_FILE_NAME))
    }
}
