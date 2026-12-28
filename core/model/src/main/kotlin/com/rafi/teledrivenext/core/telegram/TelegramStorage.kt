package com.rafi.teledrivenext.core.telegram

import java.util.Locale

/**
 * Title of the dedicated private storage channel. Kept as the original
 * "TeleDrive Next Storage" even after the app rename to TG Drive, so existing
 * channels are always found; "TG Drive Storage" is accepted as an alias
 * candidate for the future. The channel itself is never renamed.
 */
const val STORAGE_CHANNEL_TITLE = "TeleDrive Next Storage"
const val STORAGE_CHANNEL_TITLE_ALIAS = "TG Drive Storage"
val STORAGE_CHANNEL_TITLES = listOf(STORAGE_CHANNEL_TITLE, STORAGE_CHANNEL_TITLE_ALIAS)

/**
 * Exact legacy/alias titles, plus multi-channel titles created by TG Drive
 * 0.9.0+: "TG Drive Storage - <name>" (and the legacy prefix equivalent).
 */
fun isStorageChannelTitle(title: String): Boolean =
    title in STORAGE_CHANNEL_TITLES ||
        title.startsWith("$STORAGE_CHANNEL_TITLE_ALIAS - ") ||
        title.startsWith("$STORAGE_CHANNEL_TITLE - ")

/**
 * Caption sent with uploaded documents. It intentionally contains no filename,
 * folder name, or any other user metadata: the document itself already carries
 * the file name inside Telegram, and captions must stay free of sensitive data.
 */
const val STORAGE_FILE_CAPTION = "TeleDrive Next file"

/** Conservative per-file upload limit for this slice (standard Telegram accounts). */
const val MAX_UPLOAD_BYTES: Long = 2_000_000_000L

data class StorageChannelCandidate(
    val chatId: Long,
    val title: String,
    /** Epoch seconds of the channel's last message, 0 if unknown/none. */
    val lastMessageEpochSeconds: Int = 0,
    /** Documents seen in the first history page; -1 = not counted yet. */
    val documentCountEstimate: Int = -1,
    /** True when the first page was full, so the real count may be higher. */
    val documentCountCapped: Boolean = false,
)

/** State of the "Find storage channel again" rediscovery flow. */
sealed interface StorageRediscoveryState {
    data object Idle : StorageRediscoveryState
    data object Searching : StorageRediscoveryState
    data class Found(
        val candidates: List<StorageChannelCandidate>,
        val currentChatId: Long?,
        /** True when this was an automatic check (bound channel looked empty
         *  while another candidate has files) rather than a manual search. */
        val automaticPrompt: Boolean = false,
    ) : StorageRediscoveryState
    data class Failed(val message: String) : StorageRediscoveryState
}

/**
 * Should we prompt the user to switch storage channels? Only when the bound
 * channel has no documents and a *different* candidate clearly has files.
 * Never switches automatically and never merges/deletes channels.
 */
fun betterStorageCandidate(
    currentChatId: Long?,
    currentDocumentCount: Int,
    candidates: List<StorageChannelCandidate>,
): StorageChannelCandidate? {
    if (currentDocumentCount > 0) return null
    return candidates
        .filter { it.chatId != currentChatId && it.documentCountEstimate > 0 }
        .maxByOrNull { it.documentCountEstimate }
}

/** Merge chat ids from local + server search, de-duplicated, order preserved. */
fun mergeCandidateChatIds(vararg sources: List<Long>): List<Long> =
    sources.flatMap { it }.distinct()

/**
 * Decide whether another GetChatHistory page is needed: keep paging while we
 * have fewer than [targetDocuments] files (5000 default = several hundred
 * at least, paging 100 messages/page), the last page was full, and
 * we have not hit the page cap. Prevents service messages (channel created,
 * pinned, etc.) from hiding real files beyond the first page.
 */
fun shouldFetchMoreHistory(
    documentsSoFar: Int,
    lastPageMessageCount: Int,
    pageSize: Int,
    pagesFetched: Int,
    targetDocuments: Int = 5000,
    maxPages: Int = 50,
): Boolean =
    documentsSoFar < targetDocuments &&
        lastPageMessageCount >= pageSize &&
        pagesFetched < maxPages

sealed interface StorageSetupState {
    data object NotChecked : StorageSetupState
    data object Searching : StorageSetupState
    data object NoneFound : StorageSetupState
    data class NeedsChoice(val candidates: List<StorageChannelCandidate>) : StorageSetupState
    data object Creating : StorageSetupState
    data class Ready(val chatId: Long, val title: String) : StorageSetupState
    data class Failed(val message: String) : StorageSetupState
}

data class DriveFile(
    val messageId: Long,
    val fileId: Int,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val dateEpochSeconds: Int,
    val localPath: String?,
    val isDownloaded: Boolean,
    val canDeleteLocal: Boolean = false,
    /** True for TG Drive client-side-encrypted documents (.tgenc). */
    val encrypted: Boolean = false,
    /** Channel this file belongs to (multi-channel, 0.9.0); 0 = unknown. */
    val chatId: Long = 0L,
    /** TDLib thumbnail file id (video/document/photo/animation), 0.9.6.
     *  Downloading it fetches only the small preview, never the full file. */
    val thumbnailFileId: Int? = null,
    /** Local path when the thumbnail is already downloaded by TDLib. */
    val thumbnailLocalPath: String? = null,
    val thumbnailWidth: Int = 0,
    val thumbnailHeight: Int = 0,
    /** Tiny JPEG minithumbnail bytes for instant blur preview, if present. */
    val minithumbnail: ByteArray? = null,
    /** Message caption text (0.10.0 taken-date metadata lives here). */
    val caption: String? = null,
) {
    // ByteArray needs content equality for stable list/diff behaviour.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DriveFile) return false
        return messageId == other.messageId && fileId == other.fileId &&
            name == other.name && sizeBytes == other.sizeBytes &&
            mimeType == other.mimeType && dateEpochSeconds == other.dateEpochSeconds &&
            localPath == other.localPath && isDownloaded == other.isDownloaded &&
            canDeleteLocal == other.canDeleteLocal && encrypted == other.encrypted &&
            chatId == other.chatId && thumbnailFileId == other.thumbnailFileId &&
            thumbnailLocalPath == other.thumbnailLocalPath &&
            thumbnailWidth == other.thumbnailWidth &&
            thumbnailHeight == other.thumbnailHeight && caption == other.caption &&
            (minithumbnail?.contentEquals(other.minithumbnail ?: byteArrayOf())
                ?: (other.minithumbnail == null))
    }

    override fun hashCode(): Int {
        var r = messageId.hashCode()
        r = 31 * r + fileId; r = 31 * r + name.hashCode()
        r = 31 * r + sizeBytes.hashCode(); r = 31 * r + mimeType.hashCode()
        r = 31 * r + dateEpochSeconds; r = 31 * r + (localPath?.hashCode() ?: 0)
        r = 31 * r + isDownloaded.hashCode(); r = 31 * r + canDeleteLocal.hashCode()
        r = 31 * r + encrypted.hashCode(); r = 31 * r + chatId.hashCode()
        r = 31 * r + (thumbnailFileId ?: 0)
        r = 31 * r + (thumbnailLocalPath?.hashCode() ?: 0)
        r = 31 * r + thumbnailWidth; r = 31 * r + thumbnailHeight
        r = 31 * r + (minithumbnail?.contentHashCode() ?: 0)
        r = 31 * r + (caption?.hashCode() ?: 0)
        return r
    }
}

/** Real listed-file totals for one storage channel (vault blob excluded). */
data class ChannelFileStats(
    val chatId: Long,
    val fileCount: Int,
    val totalBytes: Long,
    val encryptedCount: Int,
    val plainCount: Int,
) {
    companion object {
        fun of(chatId: Long, files: List<DriveFile>): ChannelFileStats {
            val visible = files.filterNot { it.name.lowercase().endsWith(".tgvault") }
            return ChannelFileStats(
                chatId = chatId,
                fileCount = visible.size,
                totalBytes = visible.sumOf { it.sizeBytes },
                encryptedCount = visible.count { it.encrypted },
                plainCount = visible.count { !it.encrypted },
            )
        }
    }
}

data class TransferProgress(
    val label: String,
    val fileName: String,
    /** 0f..1f, or null when total size is unknown. */
    val fraction: Float?,
    val isUpload: Boolean,
)

data class DownloadedDriveFile(
    val fileId: Int,
    val name: String,
    val mimeType: String,
    val localPath: String,
    val messageId: Long = 0L,
    val chatId: Long = 0L,
)

/** Result of deciding what to do with storage-channel candidates found in chats. */
sealed interface CandidateSelection {
    data object None : CandidateSelection
    data class Single(val candidate: StorageChannelCandidate) : CandidateSelection
    data class Multiple(val candidates: List<StorageChannelCandidate>) : CandidateSelection
}

fun selectStorageCandidates(candidates: List<StorageChannelCandidate>): CandidateSelection {
    val distinct = candidates.distinctBy { it.chatId }
    return when {
        distinct.isEmpty() -> CandidateSelection.None
        distinct.size == 1 -> CandidateSelection.Single(distinct.first())
        else -> CandidateSelection.Multiple(
            distinct.sortedByDescending { it.lastMessageEpochSeconds },
        )
    }
}

/**
 * Existing-user restore after login / reinstall. Prefer the channel that
 * already holds files. Never merges, deletes, or creates a channel.
 */
sealed interface ExistingUserRestore {
    data object NoneFound : ExistingUserRestore
    data class AutoBind(val candidate: StorageChannelCandidate) : ExistingUserRestore
    data class NeedsChoice(val candidates: List<StorageChannelCandidate>) : ExistingUserRestore
}

fun decideExistingUserRestore(
    candidates: List<StorageChannelCandidate>,
): ExistingUserRestore {
    val unique = candidates.distinctBy { it.chatId }
        .sortedWith(
            compareByDescending<StorageChannelCandidate> {
                it.documentCountEstimate.coerceAtLeast(0)
            }.thenByDescending { it.lastMessageEpochSeconds },
        )
    if (unique.isEmpty()) return ExistingUserRestore.NoneFound
    if (unique.size == 1) return ExistingUserRestore.AutoBind(unique.first())
    val withFiles = unique.filter { it.documentCountEstimate > 0 }
    if (withFiles.size == 1) return ExistingUserRestore.AutoBind(withFiles.first())
    if (withFiles.isEmpty()) return ExistingUserRestore.AutoBind(unique.first())
    return ExistingUserRestore.NeedsChoice(unique)
}

fun isUploadSizeAllowed(sizeBytes: Long): Boolean =
    sizeBytes in 1..MAX_UPLOAD_BYTES

fun formatFileSize(bytes: Long): String {
    if (bytes < 0) return "Unknown size"
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
}

/** Caption safety: the storage caption must never embed a user filename. */
fun storageCaptionFor(fileName: String): String {
    require(fileName.isNotBlank()) { "fileName must not be blank" }
    return STORAGE_FILE_CAPTION
}

data class UploadedDriveFile(val messageId: Long, val name: String, val chatId: Long = 0L)

data class TransferRecord(
    val label: String,
    val fileName: String,
    val isUpload: Boolean,
    val success: Boolean,
    val atEpochMillis: Long,
)

/** Diagnostics from the last channel listing, shown in Storage/Settings. */
data class ListingDiagnostics(
    val historyMessages: Int = 0,
    val historyFiles: Int = 0,
    val historyPages: Int = 0,
    val searchFiles: Int = 0,
    val totalFiles: Int = 0,
    val note: String = "",
) {
    fun summary(): String =
        "Listing check: history $historyFiles files ($historyMessages msgs, " +
            "$historyPages pages) · search $searchFiles · total $totalFiles" +
            if (note.isNotBlank()) " · $note" else ""
}

/**
 * TDLib GetChatHistory returns a TDLib-chosen number of messages, often far
 * fewer than the limit on first calls for a chat whose history is not loaded
 * locally (frequently only the last message). A short page is therefore NOT
 * the end of history: keep paging from the oldest id seen while pages make
 * progress. Stop only on an empty page, no progress, or caps.
 * Returns next fromMessageId, or null to stop.
 */
fun nextHistoryFromMessageId(
    pageMessageIds: List<Long>,
    fromMessageId: Long,
    pagesFetched: Int,
    filesSoFar: Int,
    maxPages: Int = 100,
    maxFiles: Int = 5000,
): Long? {
    if (pageMessageIds.isEmpty() || pagesFetched >= maxPages || filesSoFar >= maxFiles) return null
    val oldest = pageMessageIds.min()
    if (fromMessageId != 0L && oldest >= fromMessageId) return null // no progress
    return oldest
}

/** Search paging: continue while TDLib gives a fresh nextFromMessageId. */
fun nextSearchFromMessageId(
    nextFromMessageId: Long,
    fromMessageId: Long,
    pagesFetched: Int,
    maxPages: Int = 100,
): Long? =
    if (nextFromMessageId == 0L || nextFromMessageId == fromMessageId ||
        pagesFetched >= maxPages
    ) null else nextFromMessageId

/** Merge history + search results, dedupe by message id, newest first. */
fun mergeDriveFiles(vararg sources: List<DriveFile>): List<DriveFile> =
    sources.flatMap { it }
        .distinctBy { it.messageId }
        .sortedWith(compareByDescending<DriveFile> { it.dateEpochSeconds }
            .thenByDescending { it.messageId })

/** Insert or replace one listed file without re-reading the whole channel. */
fun upsertDriveFile(files: List<DriveFile>, file: DriveFile): List<DriveFile> =
    mergeDriveFiles(files.filterNot { it.messageId == file.messageId }, listOf(file))

fun removeDriveFileIds(files: List<DriveFile>, messageIds: Collection<Long>): List<DriveFile> {
    if (messageIds.isEmpty()) return files
    val drop = messageIds.toSet()
    return files.filterNot { it.messageId in drop }
}

/** Upload confirmation replaces the temporary outgoing message id. */
fun replaceDriveFileId(files: List<DriveFile>, oldMessageId: Long, file: DriveFile): List<DriveFile> =
    upsertDriveFile(removeDriveFileIds(files, listOf(oldMessageId)), file)

fun patchDriveFileDownload(
    files: List<DriveFile>,
    messageId: Long,
    localPath: String?,
    downloaded: Boolean,
): List<DriveFile> = files.map { file ->
    if (file.messageId != messageId) file
    else file.copy(
        localPath = localPath,
        isDownloaded = downloaded,
        canDeleteLocal = downloaded,
    )
}

fun patchDriveFileCaption(
    files: List<DriveFile>,
    messageId: Long,
    caption: String?,
): List<DriveFile> = files.map { file ->
    if (file.messageId != messageId) file else file.copy(caption = caption)
}
