package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveUiLayoutTest {
    @Test fun listBottomPaddingClearsFab() {
        // FAB is 60dp; padding must leave the last file name visible above it.
        assertTrue(DRIVE_LIST_BOTTOM_PADDING_DP >= 120)
        assertEquals(56, DRIVE_FILE_THUMB_DP)
    }

    @Test fun homeQuickChipsFillFourSlots() {
        assertEquals(
            listOf("Favourites", "Videos", "Offline", "Recent"),
            HOME_QUICK_CHIP_LABELS,
        )
        assertEquals(4, HOME_QUICK_CHIP_LABELS.size)
    }

    @Test fun homeQuickTilesSitAboveRecent() {
        val chips = HOME_SECTION_ORDER.indexOf("quick-chips")
        val tiles = HOME_SECTION_ORDER.indexOf("quick-actions")
        val recent = HOME_SECTION_ORDER.indexOf("recent-header")
        assertTrue(chips >= 0 && tiles >= 0 && recent >= 0)
        assertTrue(chips < tiles)
        assertTrue(tiles < recent)
    }
}
