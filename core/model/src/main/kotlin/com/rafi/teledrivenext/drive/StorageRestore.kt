package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.ExistingUserRestore
import com.rafi.teledrivenext.core.telegram.StorageChannelCandidate
import com.rafi.teledrivenext.core.telegram.decideExistingUserRestore
import com.rafi.teledrivenext.core.telegram.isStorageChannelTitle as coreIsStorageChannelTitle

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

fun isStorageChannelTitle(title: String): Boolean = coreIsStorageChannelTitle(title)

fun decideStorageRestore(
    candidates: List<StorageChannelCandidate>,
): StorageRestoreDecision = when (val restore = decideExistingUserRestore(candidates)) {
    is ExistingUserRestore.NoneFound -> StorageRestoreDecision.NoneFound
    is ExistingUserRestore.AutoBind -> StorageRestoreDecision.AutoBind(restore.candidate)
    is ExistingUserRestore.NeedsChoice -> StorageRestoreDecision.NeedsChoice(restore.candidates)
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
