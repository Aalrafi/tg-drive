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
}
