package com.rafi.teledrivenext

/**
 * Shared list/grid insets for Step 2 polish. The + FAB is 60dp and sits
 * above the tab bar, so the last file or folder name needs room to scroll
 * clear of it, including at large font scale.
 */
internal const val DRIVE_LIST_BOTTOM_PADDING_DP = 128

/** Compact file-row thumbnail; stays dp so large fonts do not stretch it. */
internal const val DRIVE_FILE_THUMB_DP = 56

/**
 * Home quick chips fill the row. Offline is a real Downloads shortcut,
 * not a placeholder, so the fourth MEGA-style chip stays.
 */
internal val HOME_QUICK_CHIP_LABELS = listOf("Favourites", "Videos", "Offline", "Recent")

/**
 * Home section keys in display order. Quick tiles sit after storage/chips
 * and before Recent, matching the owner phone-test layout.
 */
internal val HOME_SECTION_ORDER = listOf(
    "storage-card",
    "quick-chips",
    "quick-actions",
    "pinned-header",
    "recent-header",
    "my-drive-header",
)
