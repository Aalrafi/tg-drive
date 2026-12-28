package com.rafi.teledrivenext.core.model

import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.STORAGE_CHANNEL_TITLE
import com.rafi.teledrivenext.core.telegram.mergeDriveFiles
import com.rafi.teledrivenext.drive.TakenDateSource
import com.rafi.teledrivenext.drive.fileDateLabel
import com.rafi.teledrivenext.drive.fileTakenDate
import com.rafi.teledrivenext.drive.isStorageChannelTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedDriveModelTest {
    private fun file(id: Long, name: String, date: Int = id.toInt()) = DriveFile(
        messageId = id, fileId = id.toInt(), name = name, sizeBytes = 100L,
        mimeType = "video/mp4", dateEpochSeconds = date,
        localPath = null, isDownloaded = false,
    )

    @Test fun restoreTitlesStayStableForEveryClient() {
        assertTrue(isStorageChannelTitle(STORAGE_CHANNEL_TITLE))
        assertTrue(isStorageChannelTitle("TG Drive Storage"))
        assertTrue(isStorageChannelTitle("TG Drive Storage - Private"))
    }

    @Test fun listingMergeAndDateLabelsWorkWithoutAndroid() {
        val merged = mergeDriveFiles(listOf(file(1, "a.mp4")), listOf(file(2, "b.mp4")))
        assertEquals(listOf(2L, 1L), merged.map { it.messageId })
        val unlabeled = file(3, "clip.mp4", date = 1_700_000_000)
        assertEquals(TakenDateSource.Upload, fileTakenDate(unlabeled).source)
        assertTrue(fileDateLabel(unlabeled).startsWith("Uploaded "))
    }
}
