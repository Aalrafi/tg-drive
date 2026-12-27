package com.rafi.teledrivenext.drive

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Downloaded-on-phone files (0.9.7). Downloads are exported to the visible
 * Download/TG Drive folder and the TDLib cache copy is deleted afterwards,
 * so a file is never kept twice (no double storage). The mapping
 * messageId -> local Uri is persisted; existence is verified on read.
 */
data class DownloadedRecord(
    val messageId: Long,
    val chatId: Long,
    val name: String,
    val mimeType: String,
    val uri: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
)

object DownloadedCodec {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

    fun encode(records: List<DownloadedRecord>): String =
        records.joinToString("\n") { r ->
            listOf(r.messageId.toString(), r.chatId.toString(), enc(r.name),
                enc(r.mimeType), enc(r.uri), r.sizeBytes.toString(),
                r.downloadedAtMs.toString()).joinToString("\t")
        }

    fun decode(raw: String?): List<DownloadedRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        // Corrupt/legacy rows must never crash startup (0.9.8).
        return raw.lines().mapNotNull { line ->
            runCatching {
                val p = line.split("\t")
                if (p.size < 7) null else DownloadedRecord(
                    messageId = p[0].toLongOrNull() ?: return@runCatching null,
                    chatId = p[1].toLongOrNull() ?: 0L,
                    name = dec(p[2]), mimeType = dec(p[3]), uri = dec(p[4]),
                    sizeBytes = p[5].toLongOrNull() ?: 0L,
                    downloadedAtMs = p[6].toLongOrNull() ?: 0L,
                )
            }.getOrNull()
        }.distinctBy { it.messageId }
    }
}

/** "video.mp4" -> "video (1).mp4" when the name is already taken. */
fun dedupeDownloadName(name: String, taken: Set<String>): String {
    if (name !in taken) return name
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var i = 1
    while ("$base ($i)$ext" in taken) i++
    return "$base ($i)$ext"
}

/** Badge logic: a cloud file is "downloaded" only if its record exists. */
fun downloadedMessageIds(records: List<DownloadedRecord>): Set<Long> =
    records.map { it.messageId }.toSet()

class DownloadedStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(
        "teledrive_downloads", Context.MODE_PRIVATE)

    fun load(): List<DownloadedRecord> =
        DownloadedCodec.decode(prefs.getString("records", null))

    fun save(records: List<DownloadedRecord>) {
        prefs.edit().putString(
            "records", DownloadedCodec.encode(records.distinctBy { it.messageId }),
        ).apply()
    }

    fun put(record: DownloadedRecord): List<DownloadedRecord> {
        val next = load().filterNot { it.messageId == record.messageId } + record
        save(next)
        return next
    }

    fun remove(messageId: Long): List<DownloadedRecord> {
        val next = load().filterNot { it.messageId == messageId }
        save(next)
        return next
    }

    fun clear() = prefs.edit().remove("records").apply()

    /** True if the local copy still exists on the phone. */
    fun exists(record: DownloadedRecord): Boolean = runCatching {
        val uri = Uri.parse(record.uri)
        if (uri.scheme == "file") File(uri.path ?: "").isFile
        else app.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    /** Records whose file is really still there; prunes the rest. */
    fun loadVerified(): List<DownloadedRecord> = runCatching {
        val all = load()
        val alive = all.filter { exists(it) }
        if (alive.size != all.size) runCatching { save(alive) }
        alive
    }.getOrDefault(emptyList())

    fun deleteLocal(record: DownloadedRecord): Boolean = runCatching {
        val uri = Uri.parse(record.uri)
        if (uri.scheme == "file") File(uri.path ?: "").delete()
        else app.contentResolver.delete(uri, null, null) > 0
    }.getOrDefault(false)

    /**
     * Copies [source] into Download/TG Drive (MediaStore on API 29+, no
     * MANAGE_EXTERNAL_STORAGE; app external dir on older Android) and
     * returns the record. Caller deletes the cache source afterwards so
     * only one copy remains.
     */
    fun exportToDownloads(
        source: File, messageId: Long, chatId: Long,
        displayName: String, mimeType: String,
    ): DownloadedRecord? {
        val safeName = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "file" }
        val taken = load().map { it.name }.toSet()
        val name = dedupeDownloadName(safeName, taken)
        val uri: Uri = if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE,
                    mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/TG Drive")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val inserted = app.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val ok = runCatching {
                app.contentResolver.openOutputStream(inserted)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                } != null
            }.getOrDefault(false)
            if (!ok) {
                runCatching { app.contentResolver.delete(inserted, null, null) }
                return null
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            app.contentResolver.update(inserted, values, null, null)
            inserted
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "TG Drive").apply { mkdirs() }
            val target = File(dir, dedupeDownloadName(
                safeName, dir.list()?.toSet() ?: emptySet()))
            runCatching {
                source.inputStream().use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
            }.getOrElse { return null }
            Uri.fromFile(target)
        }
        val record = DownloadedRecord(
            messageId = messageId, chatId = chatId, name = name,
            mimeType = mimeType, uri = uri.toString(),
            sizeBytes = source.length(),
            downloadedAtMs = System.currentTimeMillis(),
        )
        put(record)
        return record
    }
}
