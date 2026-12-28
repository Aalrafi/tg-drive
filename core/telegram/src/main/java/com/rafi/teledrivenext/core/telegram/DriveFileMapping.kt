package com.rafi.teledrivenext.core.telegram

import org.drinkless.tdlib.TdApi

/**
 * Map ANY file-bearing message to a DriveFile.
 *
 * Root cause of the 0.9.3 "36 files in Telegram, 2 in app" bug: uploads were
 * sent as InputMessageDocument with content-type detection ENABLED, so
 * Telegram reclassified .MOV/.mp4 uploads as MessageVideo. The listing only
 * accepted MessageDocument, so every reclassified video vanished from the
 * app (files were always safe in the channel). Listing must therefore accept
 * every file content type, whatever Telegram classified it as.
 *
 * 0.9.6: also capture the TDLib thumbnail (file id + already-local path) and
 * minithumbnail bytes, so the UI can show a real preview image by
 * downloading only the small thumbnail file — never the full video/photo.
 * Before this, previews only appeared for files already downloaded locally,
 * which is why most grid cards showed a generic MP4 badge.
 */

/** Thumbnail data extracted from a message content. */
data class ThumbnailInfo(
    val fileId: Int? = null,
    val localPath: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val minithumbnail: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ThumbnailInfo) return false
        return fileId == other.fileId && localPath == other.localPath &&
            width == other.width && height == other.height &&
            (minithumbnail?.contentEquals(other.minithumbnail ?: byteArrayOf())
                ?: (other.minithumbnail == null))
    }

    override fun hashCode(): Int {
        var r = fileId ?: 0
        r = 31 * r + (localPath?.hashCode() ?: 0)
        r = 31 * r + width; r = 31 * r + height
        r = 31 * r + (minithumbnail?.contentHashCode() ?: 0)
        return r
    }
}

/** Formats Android BitmapFactory can decode directly. MPEG4/TGS thumbnails
 *  (animated stickers) are skipped; the minithumbnail still shows. */
private fun isDecodableThumbnailFormat(format: TdApi.ThumbnailFormat?): Boolean =
    format == null ||
        format is TdApi.ThumbnailFormatJpeg ||
        format is TdApi.ThumbnailFormatPng ||
        format is TdApi.ThumbnailFormatWebp ||
        format is TdApi.ThumbnailFormatGif

fun thumbnailInfo(
    thumbnail: TdApi.Thumbnail?,
    minithumbnail: TdApi.Minithumbnail?,
): ThumbnailInfo {
    val mini = minithumbnail?.data?.takeIf { it.isNotEmpty() }
    val file = thumbnail?.file
    if (thumbnail == null || file == null || !isDecodableThumbnailFormat(thumbnail.format)) {
        return ThumbnailInfo(minithumbnail = mini)
    }
    val localPath = file.local?.path?.takeIf {
        it.isNotBlank() && file.local.isDownloadingCompleted
    }
    return ThumbnailInfo(
        fileId = file.id,
        localPath = localPath,
        width = thumbnail.width,
        height = thumbnail.height,
        minithumbnail = mini,
    )
}

/** Pick a small photo variant as the preview (largest up to ~320px wide,
 *  otherwise the smallest) so grids never download the full photo. */
fun photoThumbnailInfo(photo: TdApi.Photo?): ThumbnailInfo {
    val mini = photo?.minithumbnail?.data?.takeIf { it.isNotEmpty() }
    val sizes = photo?.sizes?.filter { it.photo != null }.orEmpty()
    if (sizes.isEmpty()) return ThumbnailInfo(minithumbnail = mini)
    val chosen = sizes.filter { it.width in 1..320 }.maxByOrNull { it.width }
        ?: sizes.minByOrNull { if (it.width > 0) it.width else Int.MAX_VALUE }
        ?: return ThumbnailInfo(minithumbnail = mini)
    val file = chosen.photo
    val localPath = file.local?.path?.takeIf {
        it.isNotBlank() && file.local.isDownloadingCompleted
    }
    return ThumbnailInfo(
        fileId = file.id,
        localPath = localPath,
        width = chosen.width,
        height = chosen.height,
        minithumbnail = mini,
    )
}

fun driveFileFromMessage(message: TdApi.Message, chatId: Long): DriveFile? {
    fun make(
        file: TdApi.File?,
        name: String,
        mime: String,
        thumb: ThumbnailInfo = ThumbnailInfo(),
        caption: TdApi.FormattedText? = null,
    ): DriveFile? {
        file ?: return null
        return DriveFile(
            messageId = message.id,
            fileId = file.id,
            name = name.ifBlank { "Unnamed file" },
            sizeBytes = if (file.size > 0) file.size else file.expectedSize,
            mimeType = mime.ifBlank { "application/octet-stream" },
            dateEpochSeconds = message.date,
            localPath = file.local?.path?.takeIf { it.isNotBlank() },
            isDownloaded = file.local?.isDownloadingCompleted == true &&
                !file.local.path.isNullOrBlank(),
            canDeleteLocal = file.local?.canBeDeleted == true,
            encrypted = name.lowercase().endsWith(".tgenc"),
            chatId = chatId,
            // Never surface a thumbnail for encrypted blobs: the preview
            // would be of ciphertext metadata, not the real content.
            thumbnailFileId = if (name.lowercase().endsWith(".tgenc")) null else thumb.fileId,
            thumbnailLocalPath = if (name.lowercase().endsWith(".tgenc")) null else thumb.localPath,
            thumbnailWidth = thumb.width,
            thumbnailHeight = thumb.height,
            minithumbnail = if (name.lowercase().endsWith(".tgenc")) null else thumb.minithumbnail,
            caption = caption?.text?.takeIf { it.isNotBlank() },
        )
    }
    return when (val c = message.content) {
        is TdApi.MessageDocument -> make(
            c.document?.document, c.document?.fileName.orEmpty(),
            c.document?.mimeType.orEmpty(),
            thumbnailInfo(c.document?.thumbnail, c.document?.minithumbnail), c.caption,
        )
        is TdApi.MessageVideo -> make(
            c.video?.video,
            c.video?.fileName?.ifBlank { "video_${message.id}.mp4" } ?: "video_${message.id}.mp4",
            c.video?.mimeType?.ifBlank { "video/mp4" } ?: "video/mp4",
            thumbnailInfo(c.video?.thumbnail, c.video?.minithumbnail), c.caption,
        )
        is TdApi.MessagePhoto -> {
            val largest = c.photo?.sizes?.maxByOrNull {
                if ((it.photo?.size ?: 0) > 0) it.photo.size else it.photo?.expectedSize ?: 0
            }
            make(largest?.photo, "photo_${message.id}.jpg", "image/jpeg",
                photoThumbnailInfo(c.photo), c.caption)
        }
        is TdApi.MessageAudio -> make(
            c.audio?.audio,
            c.audio?.fileName?.ifBlank { c.audio.title.ifBlank { "audio_${message.id}.mp3" } }
                ?: "audio_${message.id}.mp3",
            c.audio?.mimeType?.ifBlank { "audio/mpeg" } ?: "audio/mpeg",
            thumbnailInfo(c.audio?.albumCoverThumbnail, c.audio?.albumCoverMinithumbnail), c.caption,
        )
        is TdApi.MessageAnimation -> make(
            c.animation?.animation,
            c.animation?.fileName?.ifBlank { "animation_${message.id}.mp4" } ?: "animation_${message.id}.mp4",
            c.animation?.mimeType?.ifBlank { "video/mp4" } ?: "video/mp4",
            thumbnailInfo(c.animation?.thumbnail, c.animation?.minithumbnail), c.caption,
        )
        is TdApi.MessageVoiceNote -> make(c.voiceNote?.voice, "voice_${message.id}.ogg", c.voiceNote?.mimeType?.ifBlank { "audio/ogg" } ?: "audio/ogg")
        is TdApi.MessageVideoNote -> make(
            c.videoNote?.video, "video_note_${message.id}.mp4", "video/mp4",
            thumbnailInfo(c.videoNote?.thumbnail, c.videoNote?.minithumbnail),
        )
        else -> null
    }
}

fun isFileMessage(message: TdApi.Message): Boolean =
    driveFileFromMessage(message, message.chatId) != null

/** Caption text from any file-bearing content, or null when absent. */
fun captionFromContent(content: TdApi.MessageContent?): String? {
    val text = when (content) {
        is TdApi.MessageDocument -> content.caption?.text
        is TdApi.MessageVideo -> content.caption?.text
        is TdApi.MessagePhoto -> content.caption?.text
        is TdApi.MessageAudio -> content.caption?.text
        is TdApi.MessageAnimation -> content.caption?.text
        else -> null
    }
    return text?.takeIf { it.isNotBlank() }
}

/** File id inside any file-bearing content (upload progress cleanup). */
fun contentFileId(content: TdApi.MessageContent?): Int? = when (content) {
    is TdApi.MessageDocument -> content.document?.document?.id
    is TdApi.MessageVideo -> content.video?.video?.id
    is TdApi.MessagePhoto -> content.photo?.sizes?.maxByOrNull { it.photo?.size ?: 0 }?.photo?.id
    is TdApi.MessageAudio -> content.audio?.audio?.id
    is TdApi.MessageAnimation -> content.animation?.animation?.id
    is TdApi.MessageVoiceNote -> content.voiceNote?.voice?.id
    is TdApi.MessageVideoNote -> content.videoNote?.video?.id
    else -> null
}

/** Dedupe by message id, newest first (history order preserved). */
fun dedupeDriveFiles(files: List<DriveFile>): List<DriveFile> =
    files.distinctBy { it.messageId }
