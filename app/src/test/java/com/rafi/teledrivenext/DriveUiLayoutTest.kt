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

    @Test fun menuShortcutsStayUniqueWithoutPlaceholders() {
        assertEquals(MENU_SHORTCUT_LABELS.distinct(), MENU_SHORTCUT_LABELS)
        assertEquals(
            listOf(
                "Transfers", "Storage overview", "Auto backup", "Recent",
                "Starred", "Offline files", "Cleanup",
            ),
            MENU_SHORTCUT_LABELS,
        )
        assertTrue("Settings" !in MENU_SHORTCUT_LABELS)
        assertTrue("Shared" !in MENU_SHORTCUT_LABELS)
        assertTrue("Trash" !in MENU_SHORTCUT_LABELS)
        assertEquals(1, SETTINGS_HEADING_COUNT)
    }

    @Test fun settingsGroupsStayUnique() {
        assertEquals(SETTINGS_GROUP_TITLES.distinct(), SETTINGS_GROUP_TITLES)
        assertEquals("Appearance", SETTINGS_GROUP_TITLES.first())
        assertEquals("Danger zone", SETTINGS_GROUP_TITLES.last())
        assertEquals(listOf("System", "Light", "Dark"), THEME_SELECTOR_LABELS)
    }

    @Test fun lockScreenStaysFingerprintFirstWithMediumUnlock() {
        assertEquals("Unlock", LOCK_UNLOCK_LABEL)
        assertEquals("Use PIN", LOCK_USE_PIN_LABEL)
        assertEquals(176, LOCK_UNLOCK_WIDTH_DP)
        assertEquals(48, LOCK_UNLOCK_HEIGHT_DP)
        assertTrue(LOCK_UNLOCK_HEIGHT_DP >= 48)
    }
}
