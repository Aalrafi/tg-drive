package com.rafi.teledrivenext.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListingEngineTest {
    private fun file(id: Long, date: Int = id.toInt()) =
        DriveFile(id, id.toInt(), "f$id.mp4", 100L, "video/mp4", date, null, false)

    @Test fun shortFirstPageIsNotEndOfHistory() {
        // 0.9.4 bug: first page = 1 message, code stopped -> 1 file shown.
        assertEquals(900L, nextHistoryFromMessageId(listOf(900L), 0L, 1, 1))
        assertEquals(800L, nextHistoryFromMessageId(listOf(900L, 850L, 800L), 900L, 2, 3))
    }

    @Test fun historyStopsOnEmptyNoProgressOrCaps() {
        assertNull(nextHistoryFromMessageId(emptyList(), 900L, 1, 1))
        assertNull(nextHistoryFromMessageId(listOf(900L), 900L, 2, 1))
        assertNull(nextHistoryFromMessageId(listOf(100L), 900L, 100, 1))
        assertNull(nextHistoryFromMessageId(listOf(100L), 900L, 2, 5000))
    }

    @Test fun searchPagingTermination() {
        assertEquals(500L, nextSearchFromMessageId(500L, 0L, 1))
        assertNull(nextSearchFromMessageId(0L, 500L, 2))
        assertNull(nextSearchFromMessageId(500L, 500L, 2))
        assertNull(nextSearchFromMessageId(400L, 500L, 100))
    }

    @Test fun mergeHistoryAndSearchDedupesNewestFirst() {
        val history = listOf(file(3), file(1))
        val search = listOf(file(2), file(3), file(4))
        assertEquals(listOf(4L, 3L, 2L, 1L),
            mergeDriveFiles(history, search).map { it.messageId })
    }

    @Test fun diagnosticsSummary() {
        val d = ListingDiagnostics(40, 36, 3, 36, 36)
        assertEquals(
            "Listing check: history 36 files (40 msgs, 3 pages) · search 36 · total 36",
            d.summary())
    }

    @Test fun upsertReplacesSameMessageAndKeepsNewestFirst() {
        val current = listOf(file(3), file(1))
        val updated = file(3).copy(name = "renamed.mp4")
        val added = file(4)
        assertEquals(listOf(4L, 3L, 1L),
            upsertDriveFile(current, added).map { it.messageId })
        assertEquals("renamed.mp4",
            upsertDriveFile(current, updated).first { it.messageId == 3L }.name)
    }

    @Test fun removeAndReplaceKeepOtherFiles() {
        val current = listOf(file(4), file(3), file(1))
        assertEquals(listOf(4L, 1L),
            removeDriveFileIds(current, listOf(3L)).map { it.messageId })
        val sent = file(9)
        assertEquals(listOf(9L, 4L, 1L),
            replaceDriveFileId(current, 3L, sent).map { it.messageId })
    }

    @Test fun patchDownloadAndCaptionWithoutRelisting() {
        val current = listOf(file(2), file(1))
        val downloaded = patchDriveFileDownload(current, messageId = 2L,
            localPath = "/tmp/f2.mp4", downloaded = true)
        assertEquals("/tmp/f2.mp4", downloaded.first { it.messageId == 2L }.localPath)
        assertEquals(true, downloaded.first { it.messageId == 2L }.isDownloaded)
        assertEquals(false, downloaded.first { it.messageId == 1L }.isDownloaded)
        val labelled = patchDriveFileCaption(current, 1L, "Video • 12 Dec 2024")
        assertEquals("Video • 12 Dec 2024",
            labelled.first { it.messageId == 1L }.caption)
        assertEquals(null, labelled.first { it.messageId == 2L }.caption)
    }
}
