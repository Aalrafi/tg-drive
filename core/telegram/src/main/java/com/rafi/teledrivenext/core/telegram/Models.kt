package com.rafi.teledrivenext.core.telegram

const val MAX_UPLOAD_BYTES: Long = 2L * 1024L * 1024L * 1024L

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (value >= 10) {
        "${value.toInt()} ${units[unit]}"
    } else {
        String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
    }
}

data class TelegramApiCredentials(
    val apiId: Int,
    val apiHash: String,
) {
    fun isValid(): Boolean =
        apiId > 0 && apiHash.matches(Regex("^[0-9a-fA-F]{32}$"))
}

data class TelegramAccount(
    val id: Long,
    val displayName: String,
    val username: String?,
    val phoneNumber: String,
    val profilePhotoPath: String? = null,
)

sealed class TelegramAuthState {
    data object Starting : TelegramAuthState()
    data object NeedsApiCredentials : TelegramAuthState()
    data object WaitPhoneNumber : TelegramAuthState()
    data class WaitCode(
        val phoneNumber: String,
        val codeLength: Int?,
        val canResend: Boolean,
        val timeoutSeconds: Int,
    ) : TelegramAuthState()
    data class WaitPassword(val hint: String) : TelegramAuthState()
    data class WaitOtherDeviceConfirmation(val link: String) : TelegramAuthState()
    data class Unsupported(
        val title: String,
        val message: String,
        val canUsePhoneNumber: Boolean,
    ) : TelegramAuthState()
    data class Ready(val account: TelegramAccount?) : TelegramAuthState()
    data object LoggingOut : TelegramAuthState()
    data object Closing : TelegramAuthState()
    data object Closed : TelegramAuthState()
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
    val caption: String? = null,
    val chatId: Long = 0L,
    val encrypted: Boolean = false,
    val canDeleteLocal: Boolean = true,
    val thumbnailFileId: Int? = null,
    val thumbnailLocalPath: String? = null,
    val minithumbnail: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DriveFile) return false
        return messageId == other.messageId &&
            fileId == other.fileId &&
            name == other.name &&
            sizeBytes == other.sizeBytes &&
            mimeType == other.mimeType &&
            dateEpochSeconds == other.dateEpochSeconds &&
            localPath == other.localPath &&
            isDownloaded == other.isDownloaded &&
            caption == other.caption &&
            chatId == other.chatId &&
            encrypted == other.encrypted &&
            canDeleteLocal == other.canDeleteLocal &&
            thumbnailFileId == other.thumbnailFileId &&
            thumbnailLocalPath == other.thumbnailLocalPath &&
            minithumbnail.contentEquals(other.minithumbnail)
    }

    override fun hashCode(): Int {
        var result = messageId.hashCode()
        result = 31 * result + fileId
        result = 31 * result + name.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + dateEpochSeconds
        result = 31 * result + (localPath?.hashCode() ?: 0)
        result = 31 * result + isDownloaded.hashCode()
        result = 31 * result + (caption?.hashCode() ?: 0)
        result = 31 * result + chatId.hashCode()
        result = 31 * result + encrypted.hashCode()
        result = 31 * result + canDeleteLocal.hashCode()
        result = 31 * result + (thumbnailFileId ?: 0)
        result = 31 * result + (thumbnailLocalPath?.hashCode() ?: 0)
        result = 31 * result + (minithumbnail?.contentHashCode() ?: 0)
        return result
    }
}

data class DownloadedDriveFile(
    val fileId: Int,
    val name: String,
    val mimeType: String,
    val localPath: String,
    val messageId: Long = 0L,
    val chatId: Long = 0L,
)

data class StorageChannelCandidate(
    val chatId: Long,
    val title: String,
    val lastMessageEpochSeconds: Int = 0,
    val documentCountEstimate: Int = -1,
    val documentCountCapped: Boolean = false,
)

sealed class StorageSetupState {
    data object NotChecked : StorageSetupState()
    data object Searching : StorageSetupState()
    data object Creating : StorageSetupState()
    data object NoneFound : StorageSetupState()
    data class NeedsChoice(val candidates: List<StorageChannelCandidate>) : StorageSetupState()
    data class Ready(val chatId: Long, val title: String) : StorageSetupState()
    data class Failed(val message: String) : StorageSetupState()
}

sealed class StorageRediscoveryState {
    data object Idle : StorageRediscoveryState()
    data object Searching : StorageRediscoveryState()
    data class Found(
        val candidates: List<StorageChannelCandidate>,
        val currentChatId: Long?,
        val automaticPrompt: Boolean,
    ) : StorageRediscoveryState()
    data class Failed(val message: String) : StorageRediscoveryState()
}

data class TransferProgress(
    val label: String,
    val fileName: String,
    val fraction: Float?,
    val isUpload: Boolean,
)

data class TransferHistoryItem(
    val label: String,
    val fileName: String,
    val success: Boolean,
    val atEpochMillis: Long,
)

data class UploadedDriveFile(
    val messageId: Long,
    val name: String,
)

data class ChannelFileStats(
    val chatId: Long,
    val fileCount: Int,
    val totalBytes: Long,
)

data class ListingDiagnostics(
    val historyFiles: Int = 0,
    val historyMessages: Int = 0,
    val historyPages: Int = 0,
    val searchFiles: Int = 0,
    val total: Int = 0,
)

data class KillSwitchResult(
    val deleted: Int,
    val remaining: Int,
    val error: String?,
)
