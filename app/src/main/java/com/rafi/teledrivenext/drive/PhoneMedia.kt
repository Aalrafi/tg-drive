package com.rafi.teledrivenext.drive

/** Phone gallery (MediaStore) logic — pure, unit-tested. */

enum class PhoneMediaKind(val label: String) {
    Videos("Videos"),
    Photos("Photos"),
}

data class PhoneMediaItem(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val durationMs: Long = 0L,
    val mimeType: String = "",
)

/** Runtime permission needed to list this kind on this Android version. */
fun phoneMediaPermission(kind: PhoneMediaKind, sdkInt: Int): String = when {
    sdkInt >= 33 && kind == PhoneMediaKind.Videos ->
        "android.permission.READ_MEDIA_VIDEO"
    sdkInt >= 33 -> "android.permission.READ_MEDIA_IMAGES"
    else -> "android.permission.READ_EXTERNAL_STORAGE"
}

/**
 * Whether the gallery may list media: full permission, or (Android 14+)
 * limited/partial photo-video access, which shows only user-selected media.
 */
fun phoneMediaAccessGranted(
    kind: PhoneMediaKind,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
): Boolean {
    if (isGranted(phoneMediaPermission(kind, sdkInt))) return true
    return sdkInt >= 34 &&
        isGranted("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
}

fun toggleMediaSelection(selected: Set<Long>, id: Long): Set<Long> =
    if (id in selected) selected - id else selected + id

data class MediaSelectionSummary(val count: Int, val totalBytes: Long)

fun mediaSelectionSummary(
    items: List<PhoneMediaItem>,
    selected: Set<Long>,
): MediaSelectionSummary {
    val chosen = items.filter { it.id in selected }
    return MediaSelectionSummary(chosen.size, chosen.sumOf { it.sizeBytes })
}

fun filterPhoneMedia(items: List<PhoneMediaItem>, query: String): List<PhoneMediaItem> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return items
    return items.filter { it.name.lowercase().contains(q) }
}

/**
 * Heuristic duplicate check: same display name (case-insensitive) AND same
 * byte size as a file already in the cloud drive. Honest limit: a renamed
 * or re-encoded copy will not be detected, and two different files with the
 * same name+size would false-positive — so this only warns, never blocks.
 */
fun likelyDuplicates(
    selected: List<PhoneMediaItem>,
    cloudNameSizes: Set<Pair<String, Long>>,
): List<PhoneMediaItem> {
    val cloud = cloudNameSizes.mapTo(mutableSetOf()) { (name, size) ->
        name.lowercase() to size
    }
    return selected.filter { (it.name.lowercase() to it.sizeBytes) in cloud }
}

/** "0:07", "12:34", "1:02:03". Negative/unknown durations show "0:00". */
fun formatMediaDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val sec = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Upload state of a phone item, from cloud index + live queue (1.0.2). */
enum class PhoneUploadStatus { Uploaded, Uploading, NotUploaded }

fun phoneUploadStatus(
    item: PhoneMediaItem,
    cloudNameSizes: Set<Pair<String, Long>>,
    uploadingNameSizes: Set<Pair<String, Long>>,
): PhoneUploadStatus {
    val key = item.name.lowercase() to item.sizeBytes
    fun Set<Pair<String, Long>>.has() = any { (n, s) -> n.lowercase() to s == key }
    return when {
        uploadingNameSizes.has() -> PhoneUploadStatus.Uploading
        cloudNameSizes.has() -> PhoneUploadStatus.Uploaded
        else -> PhoneUploadStatus.NotUploaded
    }
}

data class LargeUploadSummary(
    val count: Int, val totalBytes: Long,
    val alreadyUploaded: Int, val newCount: Int, val newBytes: Long,
)

fun largeUploadSummary(
    chosen: List<PhoneMediaItem>,
    cloudNameSizes: Set<Pair<String, Long>>,
): LargeUploadSummary {
    val dupIds = likelyDuplicates(chosen, cloudNameSizes).mapTo(mutableSetOf()) { it.id }
    val fresh = chosen.filterNot { it.id in dupIds }
    return LargeUploadSummary(
        count = chosen.size,
        totalBytes = chosen.sumOf { it.sizeBytes },
        alreadyUploaded = dupIds.size,
        newCount = fresh.size,
        newBytes = fresh.sumOf { it.sizeBytes },
    )
}

/** Confirm before bulk uploads that could eat data/time (1.0.2). */
fun isLargeUpload(count: Int, totalBytes: Long): Boolean =
    count >= 20 || totalBytes >= 500_000_000L
