package com.rafi.teledrivenext.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadQueueTest {
    private fun job(id: String, state: UploadJobState = UploadJobState.Queued) =
        UploadJob(id, "content://media/$id", "VID_$id.mp4", 123L, "folder1", state)

    @Test fun duplicateCardsDedupedById() {
        val dup = listOf(job("a", UploadJobState.Uploading),
            job("a", UploadJobState.Uploading), job("b"))
        assertEquals(listOf("a", "b"), dedupeUploadJobs(dup).map { it.id })
    }

    @Test fun bannerHiddenOnTransfersOnly() {
        assertFalse(showTransferBanner(onTransfersTab = true))
        assertTrue(showTransferBanner(onTransfersTab = false))
    }

    @Test fun codecRoundTripAndUploadingRequeues() {
        val jobs = listOf(job("a", UploadJobState.Uploading),
            job("b", UploadJobState.Failed).copy(error = "nope"))
        val decoded = UploadJobCodec.decode(UploadJobCodec.encode(jobs))
        assertEquals(2, decoded.size)
        assertEquals(UploadJobState.Queued, decoded[0].state)
        assertEquals("VID_a.mp4", decoded[0].displayName)
        assertEquals("folder1", decoded[0].folderId)
        assertEquals(UploadJobState.Failed, decoded[1].state)
        assertEquals("nope", decoded[1].error)
    }

    @Test fun pausedOrIdleQueueDoesNotHoldForegroundService() {
        val queued = listOf(job("a"))
        // Active work runs; paused/system-paused/idle must stop the FGS so
        // it cannot burn Android's dataSync cap and crash on timeout.
        assertTrue(shouldRunForeground(queued, false, false, false))
        assertFalse(shouldRunForeground(queued, true, false, false))
        assertFalse(shouldRunForeground(queued, false, true, false))
        assertFalse(shouldRunForeground(emptyList(), false, false, false))
        assertFalse(shouldRunForeground(
            listOf(job("a", UploadJobState.Failed)), false, false, false))
        // A file still uploading finishes even when pause was requested.
        assertTrue(shouldRunForeground(
            listOf(job("a", UploadJobState.Uploading)), true, false, false))
        assertTrue(shouldRunForeground(emptyList(), true, true, true))
    }

    @Test fun systemTimeoutRequeuesInFlightFileOnly() {
        val jobs = listOf(
            job("a", UploadJobState.Uploading).copy(progress = 0.82f),
            job("b"),
            job("c", UploadJobState.Failed).copy(error = "nope"),
        )
        val after = applySystemTimeout(jobs)
        assertEquals(UploadJobState.Queued, after[0].state)
        assertEquals(null, after[0].progress)
        assertTrue(after[0].error!!.contains("Android time limit"))
        assertEquals(jobs[1], after[1])
        assertEquals(jobs[2], after[2])
        // And the timed-out queue no longer holds the FGS.
        assertFalse(shouldRunForeground(after, false, true, false))
    }

    @Test fun codecHandlesEmpty() {
        assertTrue(UploadJobCodec.decode(null).isEmpty())
        assertTrue(UploadJobCodec.decode("").isEmpty())
    }
}
