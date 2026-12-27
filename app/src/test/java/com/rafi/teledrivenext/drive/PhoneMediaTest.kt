package com.rafi.teledrivenext.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneMediaTest {
    private val items = listOf(
        PhoneMediaItem(1, "beach.mp4", 1000, 300, 65_000, "video/mp4"),
        PhoneMediaItem(2, "City.MP4", 2000, 200, 3_723_000, "video/mp4"),
        PhoneMediaItem(3, "beach.jpg", 500, 100, 0, "image/jpeg"),
    )

    @Test fun selectionToggleAndSummary() {
        var selected = emptySet<Long>()
        selected = toggleMediaSelection(selected, 1)
        selected = toggleMediaSelection(selected, 2)
        assertEquals(setOf(1L, 2L), selected)
        selected = toggleMediaSelection(selected, 1)
        assertEquals(setOf(2L), selected)
        val summary = mediaSelectionSummary(items, setOf(1L, 3L, 99L))
        assertEquals(2, summary.count)
        assertEquals(1500L, summary.totalBytes)
        assertEquals(0, mediaSelectionSummary(items, emptySet()).count)
    }

    @Test fun searchFilter() {
        assertEquals(items, filterPhoneMedia(items, ""))
        assertEquals(listOf(1L, 3L), filterPhoneMedia(items, "BEACH").map { it.id })
        assertTrue(filterPhoneMedia(items, "zzz").isEmpty())
    }

    @Test fun durationFormat() {
        assertEquals("0:00", formatMediaDuration(0))
        assertEquals("0:07", formatMediaDuration(7_400))
        assertEquals("1:05", formatMediaDuration(65_000))
        assertEquals("1:02:03", formatMediaDuration(3_723_000))
        assertEquals("0:00", formatMediaDuration(-5))
    }

    @Test fun duplicateHeuristic() {
        val cloud = setOf("Beach.mp4" to 1000L, "city.mp4" to 999L)
        // Name+size both match (case-insensitive) -> likely duplicate.
        // Same name but different size -> not flagged.
        assertEquals(listOf(1L), likelyDuplicates(items, cloud).map { it.id })
        assertTrue(likelyDuplicates(items, emptySet()).isEmpty())
    }

    @Test fun permissionPerSdk() {
        assertEquals(
            "android.permission.READ_MEDIA_VIDEO",
            phoneMediaPermission(PhoneMediaKind.Videos, 36),
        )
        assertEquals(
            "android.permission.READ_MEDIA_IMAGES",
            phoneMediaPermission(PhoneMediaKind.Photos, 33),
        )
        assertEquals(
            "android.permission.READ_EXTERNAL_STORAGE",
            phoneMediaPermission(PhoneMediaKind.Videos, 32),
        )
        assertEquals(
            "android.permission.READ_EXTERNAL_STORAGE",
            phoneMediaPermission(PhoneMediaKind.Photos, 26),
        )
    }

    @Test fun accessGrantedFullPartialDenied() {
        val full = { p: String -> p == "android.permission.READ_MEDIA_VIDEO" }
        assertTrue(phoneMediaAccessGranted(PhoneMediaKind.Videos, 36, full))
        val partial = { p: String ->
            p == "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        }
        // Partial access counts on Android 14+ only.
        assertTrue(phoneMediaAccessGranted(PhoneMediaKind.Videos, 34, partial))
        assertFalse(phoneMediaAccessGranted(PhoneMediaKind.Videos, 33, partial))
        assertFalse(phoneMediaAccessGranted(PhoneMediaKind.Photos, 36) { false })
        // Video permission does not grant photos.
        assertFalse(phoneMediaAccessGranted(PhoneMediaKind.Photos, 36, full))
    }

    @Test fun uploadStatusBadges() {
        val item = PhoneMediaItem(1, "VID_1.mp4", 1000, 0)
        assertEquals(PhoneUploadStatus.Uploaded,
            phoneUploadStatus(item, setOf("vid_1.mp4" to 1000L), emptySet()))
        assertEquals(PhoneUploadStatus.Uploading,
            phoneUploadStatus(item, setOf("VID_1.mp4" to 1000L),
                setOf("VID_1.mp4" to 1000L)))
        // Same name, different size = not uploaded (not filename alone).
        assertEquals(PhoneUploadStatus.NotUploaded,
            phoneUploadStatus(item, setOf("VID_1.mp4" to 999L), emptySet()))
    }

    @Test fun largeUploadSummaryAndThreshold() {
        val chosen = listOf(
            PhoneMediaItem(1, "a.mp4", 100, 0),
            PhoneMediaItem(2, "b.mp4", 200, 0),
            PhoneMediaItem(3, "c.mp4", 300, 0),
        )
        val sum = largeUploadSummary(chosen, setOf("a.mp4" to 100L))
        assertEquals(3, sum.count); assertEquals(600L, sum.totalBytes)
        assertEquals(1, sum.alreadyUploaded)
        assertEquals(2, sum.newCount); assertEquals(500L, sum.newBytes)
        assertTrue(isLargeUpload(20, 0)); assertTrue(isLargeUpload(1, 500_000_000))
        assertFalse(isLargeUpload(19, 499_999_999))
    }

    @Test fun backupStatusWarningStates() {
        assertTrue(backupStatusWarning(true, false)!!.contains("no source"))
        assertTrue(backupStatusWarning(false, true)!!.contains("off"))
        assertEquals(null, backupStatusWarning(true, true))
        assertEquals(null, backupStatusWarning(false, false))
    }
}
