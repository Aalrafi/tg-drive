package com.rafi.teledrivenext.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.9.1 simplification: one plain channel, uploads always plain. */
class StorageChannelsTest {

    private fun registry(active: Long = -1001L) = ChannelRegistry(
        accountId = 42L,
        channels = listOf(
            StorageChannel(-1001L, "TeleDrive Next Storage", label = "Main",
                mode = ChannelMode.Normal, addedAtMillis = 1L),
            StorageChannel(-1002L, "TG Drive Storage - Private", label = "Private",
                mode = ChannelMode.EncryptedOnly, addedAtMillis = 2L),
        ),
        activeChatId = active,
    )

    @Test
    fun simplificationKeepsNormalChannelWhenActiveWasEncryptedOnly() {
        val single = registry(active = -1002L).simplifiedToSingle()
        assertEquals(1, single.channels.size)
        assertEquals(-1001L, single.active()?.chatId)
        assertEquals(ChannelMode.Normal, single.active()?.mode)
        assertNull(single.backupChatId)
        assertEquals(-1001L, single.resolveBackupTarget()?.chatId)
    }

    @Test
    fun simplificationKeepsOnlyChannelAsPlain() {
        val only = ChannelRegistry(42L, listOf(
            StorageChannel(-1002L, "TG Drive Storage - Private",
                mode = ChannelMode.EncryptedOnly)), activeChatId = -1002L)
        val single = only.simplifiedToSingle()
        assertEquals(-1002L, single.active()?.chatId)
        assertEquals(ChannelMode.Normal, single.active()?.mode)
        assertFalse(single.active()!!.isEncryptedOnly)
    }

    @Test
    fun codecDecodeSimplifiesLegacyMultiChannelData() {
        val decoded = ChannelRegistryCodec.decode(
            ChannelRegistryCodec.encode(registry(active = -1002L)
                .copy(backupChatId = -1002L)))
        assertEquals(1, decoded.channels.size)
        assertEquals(-1001L, decoded.active()?.chatId)
        assertEquals("Main", decoded.active()?.label)
        assertNull(decoded.backupChatId)
    }

    @Test
    fun codecRejectsDanglingIds() {
        val decoded = ChannelRegistryCodec.decode(
            "R\t42\t-9999\t-8888\n" +
                "C\t-1001\tEncryptedOnly\t1\t" +
                java.util.Base64.getUrlEncoder().withoutPadding()
                    .encodeToString("TeleDrive Next Storage".toByteArray()) +
                "\t\n",
        )
        assertEquals(-1001L, decoded.active()?.chatId)
        assertEquals(ChannelMode.Normal, decoded.active()?.mode)
        assertNull(decoded.backupChatId)
    }

    @Test
    fun legacySingleChannelMigratesToNormalActive() {
        val migrated = ChannelRegistry.migrated(
            42L, -1001L, "TeleDrive Next Storage", nowMillis = 5L)
        assertEquals(1, migrated.channels.size)
        assertEquals(ChannelMode.Normal, migrated.active()?.mode)
        assertEquals(-1001L, migrated.resolveBackupTarget()?.chatId)
    }

    @Test
    fun addReplacesWithSinglePlainChannel() {
        val added = registry().add(
            StorageChannel(-1003L, "TG Drive Storage - Other",
                mode = ChannelMode.EncryptedOnly))
        assertEquals(listOf(-1003L), added.channels.map { it.chatId })
        assertEquals(ChannelMode.Normal, added.active()?.mode)
    }

    @Test
    fun modeAndBackupTargetCannotBringBackEncryption() {
        val single = registry().simplifiedToSingle()
        assertEquals(ChannelMode.Normal,
            single.setMode(-1001L, ChannelMode.EncryptedOnly).active()?.mode)
        assertNull(single.setBackupTarget(-1002L).backupChatId)
        assertEquals(-1001L, single.resolveBackupTarget()?.chatId)
    }

    @Test
    fun uploadsAreAlwaysPlain() {
        for (mode in ChannelMode.entries) {
            for (enabled in listOf(true, false)) {
                for (configured in listOf(true, false)) {
                    assertEquals(
                        UploadEncryptionDecision.Plain,
                        uploadEncryptionDecision(mode, enabled, configured))
                }
            }
        }
    }

    @Test
    fun removeLastChannelLeavesEmptyRegistry() {
        val removed = registry().simplifiedToSingle().remove(-1001L)
        assertTrue(removed.channels.isEmpty())
        assertNull(removed.active())
        assertNull(removed.resolveBackupTarget())
    }

    @Test
    fun channelTitleIsDiscoverable() {
        assertEquals("TG Drive Storage - Private", channelTitleFor("  Private "))
    }

    @Test
    fun folderStateIsKeyedPerAccountAndChannel() {
        assertFalse(FolderStore.keyFor(42L, -1001L) == FolderStore.keyFor(42L, -1002L))
        assertFalse(FolderStore.keyFor(42L, -1001L) == FolderStore.keyFor(43L, -1001L))
        val main = FolderState().createFolder("Docs", 1L, id = "f1")
            .moveFile(100L, "f1").toggleStar(100L)
        assertEquals("f1", main.assignments[100L])
        assertTrue(main.isStarred(100L))
    }
}
