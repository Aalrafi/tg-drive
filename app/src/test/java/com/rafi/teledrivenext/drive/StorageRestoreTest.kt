package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.StorageChannelCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageRestoreTest {
    private fun candidate(
        id: Long,
        title: String = "TeleDrive Next Storage",
        files: Int = 0,
        activity: Int = 1,
    ) = StorageChannelCandidate(id, title, activity, files, false)

    @Test fun titlesAccepted() {
        assertTrue(isStorageChannelTitle("TeleDrive Next Storage"))
        assertTrue(isStorageChannelTitle("TG Drive Storage"))
        assertTrue(isStorageChannelTitle("TG Drive Storage - Private"))
        assertTrue(!isStorageChannelTitle("Random chat"))
    }

    @Test fun oneExistingChannelAutoBinds() {
        val decision = decideStorageRestore(listOf(candidate(-1001, files = 386)))
        assertTrue(decision is StorageRestoreDecision.AutoBind)
        assertEquals(-1001L, (decision as StorageRestoreDecision.AutoBind).candidate.chatId)
    }

    @Test fun emptyDuplicateLosesToChannelWithFiles() {
        val decision = decideStorageRestore(
            listOf(
                candidate(-1001, files = 0, activity = 90),
                candidate(-1002, files = 386, activity = 10),
            ),
        )
        assertEquals(-1002L, (decision as StorageRestoreDecision.AutoBind).candidate.chatId)
    }

    @Test fun twoChannelsWithFilesNeedChoice() {
        val decision = decideStorageRestore(
            listOf(candidate(-1001, files = 10), candidate(-1002, files = 20)),
        )
        assertTrue(decision is StorageRestoreDecision.NeedsChoice)
        assertEquals(2, (decision as StorageRestoreDecision.NeedsChoice).candidates.size)
    }

    @Test fun noneFoundWhenEmpty() {
        assertEquals(StorageRestoreDecision.NoneFound, decideStorageRestore(emptyList()))
    }

    @Test fun restoreBackupFoldersFromCaptionsWithoutTouchingFiles() {
        val files = listOf(
            DriveFile(1, 1, "a.jpg", 10, "image/jpeg", 1, null, false,
                caption = "📷 Photo • 12 Dec 2024 • Gallery Photos"),
            DriveFile(2, 2, "b.mp4", 20, "video/mp4", 2, null, false,
                caption = "🎬 Video • 16 Jul 2022 • Gallery Videos"),
            DriveFile(3, 3, "c.pdf", 30, "application/pdf", 3, null, false),
        )
        val restored = restoreFoldersFromCaptions(FolderState(), files, 1000L)
        assertEquals(2, restored.folders.size)
        assertEquals("Auto Backup – Gallery Photos", restored.folders[0].name)
        assertEquals(restored.folders[0].id, restored.assignments[1])
        assertEquals(restored.folders[1].id, restored.assignments[2])
        assertEquals(null, restored.assignments[3])
        // Existing local folders are left alone.
        val existing = FolderState().createFolder("Docs", 1L, id = "docs")
        assertEquals(existing, restoreFoldersFromCaptions(existing, files, 1000L))
    }
}
