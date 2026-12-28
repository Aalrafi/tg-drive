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

/**
 * Menu shortcuts. Each destination appears once. Settings is the section
 * below, not a second shortcut. Shared/Trash stay off the list.
 */
internal val MENU_SHORTCUT_LABELS = listOf(
    "Transfers",
    "Storage overview",
    "Auto backup",
    "Recent",
    "Starred",
    "Offline files",
    "Cleanup",
)

/** Grouped Settings cards, in display order. One Settings heading on Menu. */
internal val SETTINGS_GROUP_TITLES = listOf(
    "Appearance",
    "Account",
    "Security",
    "Phone storage",
    "Permissions",
    "About",
    "Danger zone",
)

internal const val SETTINGS_HEADING_COUNT = 1

/** Theme chips on Settings > Appearance. System / Light / Dark. */
internal val THEME_SELECTOR_LABELS = listOf("System", "Light", "Dark")

/** Lock screen stays fingerprint-first; PIN is behind Use PIN. */
internal const val LOCK_UNLOCK_LABEL = "Unlock"
internal const val LOCK_USE_PIN_LABEL = "Use PIN"
internal const val LOCK_UNLOCK_WIDTH_DP = 176
internal const val LOCK_UNLOCK_HEIGHT_DP = 48
