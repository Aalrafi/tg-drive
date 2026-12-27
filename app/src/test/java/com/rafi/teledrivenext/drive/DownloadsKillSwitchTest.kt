package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsKillSwitchTest {
    @Test fun killSwitchNeedsPinAuthAndTypedDelete() {
        assertFalse(KillSwitchGate().canDelete)
        assertFalse(KillSwitchGate(hasPin = true).canDelete)
        assertFalse(KillSwitchGate(hasPin = true, authenticated = true).canDelete)
        assertFalse(KillSwitchGate(hasPin = true, typedText = "DELETE").canDelete)
        assertFalse(KillSwitchGate(
            hasPin = false, authenticated = true, typedText = "DELETE").canDelete)
        assertFalse(KillSwitchGate(
            hasPin = true, authenticated = true, typedText = "delete").canDelete)
        assertFalse(KillSwitchGate(
            hasPin = true, authenticated = true, typedText = "DELETE ").canDelete)
        assertTrue(KillSwitchGate(
            hasPin = true, authenticated = true, typedText = "DELETE").canDelete)
    }

    @Test fun downloadedCodecRoundTrip() {
        val records = listOf(
            DownloadedRecord(11L, -100L, "my video (1).mp4", "video/mp4",
                "content://media/external/downloads/42", 12345L, 999L),
            DownloadedRecord(12L, -100L, "doc.pdf", "application/pdf",
                "file:///storage/emulated/0/Download/TG Drive/doc.pdf", 10L, 1000L),
        )
        assertEquals(records, DownloadedCodec.decode(DownloadedCodec.encode(records)))
        assertTrue(DownloadedCodec.decode(null).isEmpty())
        assertEquals(setOf(11L, 12L), downloadedMessageIds(records))
    }

    @Test fun dedupeDownloadName() {
        assertEquals("a.mp4", dedupeDownloadName("a.mp4", emptySet()))
        assertEquals("a (1).mp4", dedupeDownloadName("a.mp4", setOf("a.mp4")))
        assertEquals("a (2).mp4",
            dedupeDownloadName("a.mp4", setOf("a.mp4", "a (1).mp4")))
        assertEquals("README (1)", dedupeDownloadName("README", setOf("README")))
    }

    private fun file(id: Long, name: String, size: Long, date: Int = 0) =
        DriveFile(id, id.toInt(), name, size, "video/mp4", date, null, false)

    @Test fun duplicateGroupsAndLargeFiles() {
        val files = listOf(
            file(1, "VID.mp4", 100, date = 10),
            file(2, "vid.mp4", 100, date = 20),
            file(3, "VID.mp4", 200, date = 30),
            file(4, "other.mp4", 500, date = 40),
            file(5, "zero.mp4", 0), file(6, "zero.mp4", 0),
        )
        val groups = duplicateGroups(files)
        assertEquals(1, groups.size)
        assertEquals(listOf(2L, 1L), groups[0].map { it.messageId }) // newest first
        assertEquals(listOf(4L, 3L), largeFiles(files, 2).map { it.messageId })
    }
}
