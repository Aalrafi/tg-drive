package com.rafi.teledrivenext.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramStorageTest {
    @Test
    fun formatFileSizeUsesHumanUnits() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("1.0 KB", formatFileSize(1024))
        assertEquals("1.5 MB", formatFileSize(1536L * 1024))
        assertEquals("2.0 GB", formatFileSize(2L * 1024 * 1024 * 1024))
        assertEquals("Unknown size", formatFileSize(-1))
    }

    @Test
    fun captionNeverContainsFileName() {
        val caption = storageCaptionFor("passport-scan-secret.pdf")
        assertEquals(STORAGE_FILE_CAPTION, caption)
        assertFalse(caption.contains("passport"))
        assertFalse(caption.contains(".pdf"))
    }

    @Test
    fun uploadSizeLimitIsTwoGigabytes() {
        assertTrue(isUploadSizeAllowed(1))
        assertTrue(isUploadSizeAllowed(MAX_UPLOAD_BYTES))
        assertFalse(isUploadSizeAllowed(MAX_UPLOAD_BYTES + 1))
        assertFalse(isUploadSizeAllowed(0))
    }

    @Test
    fun mergeCandidateChatIdsDedupesLocalAndServerSearch() {
        // After reinstall: local search knows nothing, server finds the channel.
        assertEquals(listOf(-1009L), mergeCandidateChatIds(emptyList(), listOf(-1009L)))
        assertEquals(
            listOf(-1001L, -1002L, -1003L),
            mergeCandidateChatIds(listOf(-1001L, -1002L), listOf(-1002L, -1003L)),
        )
        assertTrue(mergeCandidateChatIds(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun multipleCandidatesSortedMostRecentlyActiveFirst() {
        val emptyNew = StorageChannelCandidate(-1002L, STORAGE_CHANNEL_TITLE, 0)
        val existingWithFiles =
            StorageChannelCandidate(-1001L, STORAGE_CHANNEL_TITLE, 1_700_000_000)
        val selection = selectStorageCandidates(listOf(emptyNew, existingWithFiles))
        assertTrue(selection is CandidateSelection.Multiple)
        assertEquals(
            existingWithFiles,
            (selection as CandidateSelection.Multiple).candidates.first(),
        )
    }

    @Test
    fun storageChannelTitlesIncludeMultiChannelPrefix() {
        assertTrue(isStorageChannelTitle("TeleDrive Next Storage"))
        assertTrue(isStorageChannelTitle("TG Drive Storage"))
        assertTrue(isStorageChannelTitle("TG Drive Storage - Private"))
        assertTrue(isStorageChannelTitle("TeleDrive Next Storage - Movies"))
        assertFalse(isStorageChannelTitle("TG Drive Storage Private"))
        assertFalse(isStorageChannelTitle("My Private Channel"))
        assertEquals("TG Drive Storage", STORAGE_CHANNEL_TITLE_ALIAS)
        assertEquals("TeleDrive Next Storage", STORAGE_CHANNEL_TITLE)
    }

    @Test
    fun channelStatsExcludeVaultBlob() {
        val files = listOf(
            DriveFile(1L, 1, "a.pdf", 100L, "application/pdf", 0, null, false,
                encrypted = false, chatId = -1001L),
            DriveFile(2L, 2, "x.tgenc", 200L, "application/octet-stream", 0,
                null, false, encrypted = true, chatId = -1001L),
            DriveFile(3L, 3, "tg-drive-vault.tgvault", 50L,
                "application/octet-stream", 0, null, false, chatId = -1001L),
        )
        val stats = ChannelFileStats.of(-1001L, files)
        assertEquals(2, stats.fileCount)
        assertEquals(300L, stats.totalBytes)
        assertEquals(1, stats.encryptedCount)
        assertEquals(1, stats.plainCount)
    }

    @Test
    fun historyPagingContinuesPastServiceMessages() {
        // Full page but few documents (service messages) -> keep paging.
        assertTrue(shouldFetchMoreHistory(1, 100, 100, pagesFetched = 1))
        // Short page = end of history.
        assertFalse(shouldFetchMoreHistory(1, 3, 100, pagesFetched = 1))
        // Beyond the old 100-file cap: full pages keep paging (0.9.4).
        assertTrue(shouldFetchMoreHistory(100, 100, 100, pagesFetched = 1))
        // Page cap (50 pages x 100 = 5000 messages).
        assertFalse(shouldFetchMoreHistory(1, 100, 100, pagesFetched = 50))
    }

    @Test
    fun candidateSelectionHandlesNoneSingleMultipleAndDuplicates() {
        assertTrue(selectStorageCandidates(emptyList()) is CandidateSelection.None)
        val one = StorageChannelCandidate(-1001L, STORAGE_CHANNEL_TITLE)
        val single = selectStorageCandidates(listOf(one, one))
        assertTrue(single is CandidateSelection.Single)
        assertEquals(one, (single as CandidateSelection.Single).candidate)
        val two = StorageChannelCandidate(-1002L, STORAGE_CHANNEL_TITLE)
        val multiple = selectStorageCandidates(listOf(one, two))
        assertTrue(multiple is CandidateSelection.Multiple)
        assertEquals(2, (multiple as CandidateSelection.Multiple).candidates.size)
    }

    @Test
    fun betterCandidateOnlyWhenCurrentEmptyAndOtherHasFiles() {
        val current = StorageChannelCandidate(-1001L, STORAGE_CHANNEL_TITLE,
            documentCountEstimate = 0)
        val withFiles = StorageChannelCandidate(-1002L, STORAGE_CHANNEL_TITLE,
            documentCountEstimate = 5)
        val alsoEmpty = StorageChannelCandidate(-1003L, STORAGE_CHANNEL_TITLE,
            documentCountEstimate = 0)
        assertEquals(withFiles,
            betterStorageCandidate(-1001L, 0, listOf(current, alsoEmpty, withFiles)))
        // Current channel has files -> never prompt.
        assertEquals(null,
            betterStorageCandidate(-1001L, 3, listOf(current, withFiles)))
        // No other candidate with files -> no prompt.
        assertEquals(null,
            betterStorageCandidate(-1001L, 0, listOf(current, alsoEmpty)))
        // Unknown counts (-1) do not count as having files.
        val unknown = StorageChannelCandidate(-1004L, STORAGE_CHANNEL_TITLE)
        assertEquals(null,
            betterStorageCandidate(-1001L, 0, listOf(current, unknown)))
    }

    @Test
    fun existingUserRestorePrefersChannelWithFiles() {
        val empty = StorageChannelCandidate(-1001L, STORAGE_CHANNEL_TITLE,
            documentCountEstimate = 0, lastMessageEpochSeconds = 90)
        val withFiles = StorageChannelCandidate(-1002L, STORAGE_CHANNEL_TITLE,
            documentCountEstimate = 386, lastMessageEpochSeconds = 10)
        val restore = decideExistingUserRestore(listOf(empty, withFiles))
        assertTrue(restore is ExistingUserRestore.AutoBind)
        assertEquals(-1002L, (restore as ExistingUserRestore.AutoBind).candidate.chatId)
    }
}
