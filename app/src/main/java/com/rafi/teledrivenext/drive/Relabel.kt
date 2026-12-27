package com.rafi.teledrivenext.drive

import android.content.Context
import android.content.pm.PackageManager
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.rafi.teledrivenext.auth.TelegramClientProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class RelabelResult(
    val edited: Int, val skipped: Int, val failed: Int, val message: String,
    val fromPhone: Int = 0, val fromFilename: Int = 0,
    val uploadFallback: Int = 0, val noDate: Int = 0,
)

private data class GalleryMatch(
    val takenMillis: Long, val uri: Uri, val sourceLabel: String,
)

/**
 * Adds clean human date labels to OLD cloud files (1.0.1) by editing
 * captions IN PLACE via TDLib EditMessageCaption — no re-upload, no
 * delete, same message/file. Taken date: existing caption, else phone
 * gallery match by name+size, else filename date, else upload date.
 * Also removes the old ugly "tgdrive:…" machine line. Already-labelled
 * files are skipped, so re-running is safe.
 */
object RelabelEngine {
    val stopController = BackupStopController()
    fun requestStop() = stopController.requestStop()

    private fun scanGalleryMatches(context: Context): Map<Pair<String, Long>, GalleryMatch> {
        val result = mutableMapOf<Pair<String, Long>, GalleryMatch>()
        val collections = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "Gallery Photos",
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "Gallery Videos",
        )
        for ((collection, label) in collections) {
            runCatching {
                context.contentResolver.query(
                    collection,
                    arrayOf(
                        MediaStore.MediaColumns._ID,
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.DATE_MODIFIED,
                        "datetaken",
                    ),
                    null, null, null,
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val takenIdx = cursor.getColumnIndex("datetaken")
                    while (cursor.moveToNext()) {
                        val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                            ?.takeIf { it.isNotBlank() } ?: continue
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx))
                            cursor.getLong(sizeIdx) else -1L
                        if (size <= 0L) continue
                        val taken = if (takenIdx >= 0 && !cursor.isNull(takenIdx))
                            cursor.getLong(takenIdx) else 0L
                        val modified = if (dateIdx >= 0 && !cursor.isNull(dateIdx))
                            cursor.getLong(dateIdx) * 1000L else 0L
                        val key = name.lowercase() to size
                        if (key !in result) {
                            result[key] = GalleryMatch(
                                takenMillis = if (taken > 0L) taken else modified,
                                uri = android.content.ContentUris.withAppendedId(
                                    collection, cursor.getLong(idIdx)),
                                sourceLabel = label,
                            )
                        }
                    }
                }
            }
        }
        return result
    }

    private fun exifPlace(
        context: Context, uri: Uri, cache: MutableMap<String, String?>,
    ): String? {
        if (ContextCompat.checkSelfPermission(
                context, "android.permission.ACCESS_MEDIA_LOCATION",
            ) != PackageManager.PERMISSION_GRANTED
        ) return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                val latLon = FloatArray(2)
                if (!exif.getLatLong(latLon)) return@use null
                placeNameFor(
                    context, latLon[0].toDouble(), latLon[1].toDouble(), cache)
            }
        }.getOrNull()
    }

    suspend fun run(
        context: Context,
        chatId: Long,
        onProgress: (String) -> Unit = {},
    ): RelabelResult = withContext(Dispatchers.IO) {
        stopController.reset()
        val app = context.applicationContext
        val client = TelegramClientProvider.get(app as android.app.Application)
        onProgress("Loading cloud files…")
        val files = withTimeoutOrNull(90_000) {
            client.fetchChannelDocumentsAwait(chatId)
        } ?: return@withContext RelabelResult(0, 0, 0,
            "Could not load cloud files. Nothing was changed. Try again.")
        val gallery = scanGalleryMatches(app)
        val placeCache = mutableMapOf<String, String?>()
        var edited = 0
        var skipped = 0
        var failed = 0
        var fromPhone = 0
        var fromFilename = 0
        var uploadFallback = 0
        var noDate = 0
        var stopped = false
        val todo = files.filter { !it.encrypted }
        for ((index, file) in todo.withIndex()) {
            if (stopController.stopRequested) { stopped = true; break }
            if (hasHumanDateLabel(file.caption)) { skipped++; continue }
            val match = gallery[file.name.lowercase() to file.sizeBytes]
            val captionTaken = parseTakenCaption(file.caption)
            val phoneTaken = match?.takenMillis?.takeIf { it > 0L }
            val nameTaken = filenameTakenMillis(file.name)
            val uploadTaken = (file.dateEpochSeconds * 1000L).takeIf { it > 0L }
            val taken = captionTaken ?: phoneTaken ?: nameTaken ?: uploadTaken
            // Reason tracking (1.0.5): why some videos seemed missing.
            val source = when {
                captionTaken != null -> "caption"
                phoneTaken != null -> "phone"
                nameTaken != null -> "filename"
                uploadTaken != null -> "upload"
                else -> "none"
            }
            val place = parseCaptionPlace(file.caption)
                ?: match?.let { exifPlace(app, it.uri, placeCache) }
            val caption = takenCaption(
                takenMillis = taken,
                kind = classifyFile(file.name, file.mimeType),
                place = place,
                // Upload-date fallback is labelled honestly, never
                // presented as the taken date.
                sourceLabel = if (source == "upload") "Uploaded"
                    else match?.sourceLabel,
            )
            if (taken == null) { noDate++; skipped++; continue }
            if (caption == file.caption) { skipped++; continue }
            onProgress("Adding date labels ${index + 1}/${todo.size}: ${file.name}")
            val ok = client.editCaptionAwait(chatId, file.messageId, caption)
            if (ok) {
                edited++
                when (source) {
                    "phone" -> fromPhone++
                    "filename" -> fromFilename++
                    "upload" -> uploadFallback++
                }
            } else failed++
            delay(350) // pace edits; avoid Telegram flood limits
        }
        val message = (if (stopped) "Date labels stopped. " else "Date labels done. ") +
            "$edited labelled ($fromPhone from phone gallery, " +
            "$fromFilename from file name, $uploadFallback upload-date " +
            "fallback marked Uploaded), $skipped already labelled" +
            (if (noDate > 0) ", $noDate with no date found anywhere" else "") +
            (if (failed > 0) ", $failed failed (try again)" else "") +
            ". No file was re-uploaded or deleted."
        RelabelResult(edited, skipped, failed, message,
            fromPhone, fromFilename, uploadFallback, noDate)
    }
}
