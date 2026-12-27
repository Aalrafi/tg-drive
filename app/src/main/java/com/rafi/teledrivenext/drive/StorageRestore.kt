package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.StorageChannelCandidate

/**
 * Existing-user restore after login / reinstall.
 *
 * Files live in the private Telegram channel. This helper only chooses
 * which already-found channel to open. It never deletes, merges, or
 * creates a channel.
 */
sealed class StorageRestoreDecision {
    data object NoneFound : StorageRestoreDecision()
    data class AutoBind(val candidate: StorageChannelCandidate) : StorageRestoreDecision()
    data class NeedsChoice(val candidates: List<StorageChannelCandidate>) : StorageRestoreDecision()
}

fun isStorageChannelTitle(title: String): Boolean {
    val clean = title.trim()
    return clean == "TeleDrive Next Storage" ||
        clean == "TG Drive Storage" ||
        clean.startsWith("TG Drive Storage - ")
}

fun decideStorageRestore(
    candidates: List<StorageChannelCandidate>,
): StorageRestoreDecision {
    val unique = candidates.distinctBy { it.chatId }
        .sortedWith(
            compareByDescending<StorageChannelCandidate> { it.documentCountEstimate.coerceAtLeast(0) }
                .thenByDescending { it.lastMessageEpochSeconds },
        )
    if (unique.isEmpty()) return StorageRestoreDecision.NoneFound
    if (unique.size == 1) return StorageRestoreDecision.AutoBind(unique.first())

    val withFiles = unique.filter { it.documentCountEstimate > 0 }
    if (withFiles.size == 1) return StorageRestoreDecision.AutoBind(withFiles.first())
    if (withFiles.isEmpty()) {
        // Several empty storage channels: keep the most recently active one
        // so a returning user is not blocked, and never create another.
        return StorageRestoreDecision.AutoBind(unique.first())
    }
    return StorageRestoreDecision.NeedsChoice(unique)
}

private val SOURCE_FOLDER_NAMES = mapOf(
    "gallery photos" to "Auto Backup – Gallery Photos",
    "gallery videos" to "Auto Backup – Gallery Videos",
    "screenshots" to "Auto Backup – Screenshots",
    "downloads" to "Auto Backup – Downloads",
    "documents" to "Auto Backup – Documents",
    "auto backup" to "Auto Backup",
)

fun captionSourceLabel(caption: String?): String? {
    val first = caption?.lineSequence()?.firstOrNull() ?: return null
    val last = first.split(" • ").lastOrNull()?.trim()?.lowercase() ?: return null
    return SOURCE_FOLDER_NAMES[last]
}

/**
 * Rebuild local Auto Backup folders from captions after a reinstall.
 * Cloud files are not moved. Existing local folders are left unchanged.
 */
fun restoreFoldersFromCaptions(
    state: FolderState,
    files: List<DriveFile>,
    nowMillis: Long,
): FolderState {
    if (state.folders.isNotEmpty() || files.isEmpty()) return state
    var next = state
    val folderIds = mutableMapOf<String, String>()
    files.forEach { file ->
        val folderName = captionSourceLabel(file.caption) ?: return@forEach
        val folderId = folderIds.getOrPut(folderName) {
            val id = "restore-${folderName.lowercase().replace(Regex("[^a-z0-9]+"), "-")}"
            next = next.createFolder(folderName, nowMillis, id = id)
            id
        }
        next = next.moveFile(file.messageId, folderId)
    }
    return next
}
