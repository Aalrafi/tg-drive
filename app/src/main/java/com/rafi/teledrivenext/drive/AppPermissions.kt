package com.rafi.teledrivenext.drive

/**
 * Runtime permissions TG Drive may request, by Android version.
 *
 * Honest scope:
 * - Upload pickers (system document/photo/video picker) and the auto-backup
 *   folder (Storage Access Framework) work WITHOUT any of these.
 * - Media permissions only enable future gallery/backup scanning of the
 *   phone's photos/videos/audio library.
 * - Notifications are for transfer/backup completion alerts.
 * - MANAGE_EXTERNAL_STORAGE ("all files access") is deliberately never used.
 */
data class AppPermissionInfo(
    val id: String,
    val label: String,
    val permission: String,
    val rationale: String,
)

fun appPermissionsForSdk(sdkInt: Int): List<AppPermissionInfo> {
    val media = if (sdkInt >= 33) {
        listOf(
            AppPermissionInfo(
                "photos", "Photos", "android.permission.READ_MEDIA_IMAGES",
                "Lets TG Drive find photos on this phone for gallery backup. " +
                    "Uploading through the picker works without it.",
            ),
            AppPermissionInfo(
                "videos", "Videos", "android.permission.READ_MEDIA_VIDEO",
                "Lets TG Drive find videos on this phone for gallery backup. " +
                    "Uploading through the picker works without it.",
            ),
            AppPermissionInfo(
                "media_location", "Photo location (optional)",
                "android.permission.ACCESS_MEDIA_LOCATION",
                "Lets TG Drive read the place (GPS) inside photos so you can " +
                    "search by place, e.g. Chattogram. It stays in your " +
                    "private channel caption. Backup works without it.",
            ),
            AppPermissionInfo(
                "audio", "Audio", "android.permission.READ_MEDIA_AUDIO",
                "Lets TG Drive find audio files on this phone for backup scanning.",
            ),
        )
    } else {
        listOf(
            AppPermissionInfo(
                "storage", "Storage (photos, videos, audio)",
                "android.permission.READ_EXTERNAL_STORAGE",
                "Lets TG Drive find media on this phone for backup scanning. " +
                    "Uploading through the picker works without it.",
            ),
        )
    }
    val notifications = if (sdkInt >= 33) {
        listOf(
            AppPermissionInfo(
                "notifications", "Notifications",
                "android.permission.POST_NOTIFICATIONS",
                "Shows upload, download and auto-backup completion alerts.",
            ),
        )
    } else {
        emptyList()
    }
    return media + notifications
}

/** Permissions from [infos] that are not yet granted, in display order. */
fun missingPermissions(
    infos: List<AppPermissionInfo>,
    isGranted: (String) -> Boolean,
): List<String> = infos.map { it.permission }.filterNot(isGranted)
