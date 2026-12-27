package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveUiLayoutTest {
    @Test fun listBottomPaddingClearsFab() {
        // FAB is 60dp; padding must leave the last file name visible above it.
        assertTrue(DRIVE_LIST_BOTTOM_PADDING_DP >= 120)
        assertEquals(46, DRIVE_FILE_THUMB_DP)
    }
}
