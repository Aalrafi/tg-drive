package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import java.util.Base64
import java.util.UUID

enum class FileKind { Image, Video, Audio, Pdf, Document, Archive, Apk, Other }

fun classifyFile(name: String, mimeType: String): FileKind {
    val mime = mimeType.lowercase()
    val ext = name.substringAfterLast('.', "").lowercase()
    return when {
        mime.startsWith("image/") || ext in setOf("jpg","jpeg","png","gif","webp","bmp","heic","svg") -> FileKind.Image
        mime.startsWith("video/") || ext in setOf("mp4","mkv","mov","avi","webm","3gp") -> FileKind.Video
        mime.startsWith("audio/") || ext in setOf("mp3","m4a","wav","ogg","flac","aac") -> FileKind.Audio
        mime == "application/pdf" || ext == "pdf" -> FileKind.Pdf
        ext == "apk" || mime == "application/vnd.android.package-archive" -> FileKind.Apk
        ext in setOf("zip","rar","7z","tar","gz","xz") ||
            mime in setOf("application/zip","application/x-rar-compressed","application/x-7z-compressed") -> FileKind.Archive
        mime.startsWith("text/") || ext in setOf("doc","docx","xls","xlsx","ppt","pptx","txt","md","csv","odt") -> FileKind.Document
        else -> FileKind.Other
    }
}

enum class DriveSort { Name, DateNewest, DateOldest, SizeLargest, SizeSmallest, TakenNewest }

fun sortDriveFiles(files: List<DriveFile>, sort: DriveSort): List<DriveFile> = when (sort) {
    DriveSort.Name -> files.sortedBy { it.name.lowercase() }
    DriveSort.DateNewest -> files.sortedByDescending { it.dateEpochSeconds }
    DriveSort.DateOldest -> files.sortedBy { it.dateEpochSeconds }
    DriveSort.SizeLargest -> files.sortedByDescending { it.sizeBytes }
    DriveSort.SizeSmallest -> files.sortedBy { it.sizeBytes }
    DriveSort.TakenNewest -> files.sortedByDescending { fileTakenDate(it).millis }
}

fun filterDriveFiles(files: List<DriveFile>, query: String): List<DriveFile> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return files
    val date = parseDateQuery(query)
    return files.filter { file ->
        file.name.lowercase().contains(q) ||
            filePlace(file)?.lowercase()?.contains(q) == true ||
            (date != null && takenMatches(fileTakenDate(file).millis, date))
    }
}

// ---- Taken date (0.10.0): caption metadata, filename, upload fallback ----

enum class TakenDateSource { Caption, Filename, Upload }

data class TakenDate(val millis: Long, val source: TakenDateSource)

/**
 * Human-only caption (1.0.1), e.g.
 * "🎬 Video • 16 Jul 2022 • Chattogram • Gallery videos".
 * No machine line: Rafi saw "tgdrive:taken=…" under the label in
 * Telegram and it looked broken. The human line itself is parseable
 * (date + place below); old captions with a tgdrive: line still parse.
 */
fun takenCaption(
    takenMillis: Long?,
    kind: FileKind? = null,
    place: String? = null,
    latitude: Double? = null,
    longitude: Double? = null,
    sourceLabel: String? = null,
): String {
    val icon = when (kind) {
        FileKind.Image -> "📷 Photo"
        FileKind.Video -> "🎬 Video"
        FileKind.Audio -> "🎵 Audio"
        else -> "📄 File"
    }
    val parts = mutableListOf(icon)
    if (takenMillis != null && takenMillis > 0L) {
        val d = java.time.Instant.ofEpochMilli(takenMillis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        parts += "${d.dayOfMonth} ${MONTH_LABELS_EN[d.monthValue - 1].take(3)} ${d.year}"
    }
    place?.takeIf { it.isNotBlank() }?.let { parts += it.trim() }
    sourceLabel?.takeIf { it.isNotBlank() }?.let { parts += it.trim() }
    return parts.joinToString(" • ")
}

// Compiled once (1.0.8): these ran per file on the main thread.
private val PLACE_REGEX = Regex("tgdrive:[^\\n]*place=([^;\\n]+)")
private val LOC_REGEX = Regex("loc=(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)")
private val HUMAN_DATE_REGEX = Regex("^(\\d{1,2}) ([A-Z][a-z]{2}) (20\\d\\d)$")
private val TAKEN_REGEX = Regex("tgdrive:taken=(\\d{10,})")
private val FILENAME_DATE_REGEX =
    Regex("(20\\d\\d)[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\\d|3[01])")

private val KNOWN_SOURCE_LABELS = setOf(
    "gallery photos", "gallery videos", "screenshots", "downloads",
    "documents", "auto backup",
)

fun parseCaptionPlace(caption: String?): String? {
    caption ?: return null
    PLACE_REGEX.find(caption)?.let {
        return runCatching {
            java.net.URLDecoder.decode(it.groupValues[1], "UTF-8")
        }.getOrNull()?.takeIf { p -> p.isNotBlank() }
    }
    // Human line: "🎬 Video • 16 Jul 2022 • Chattogram • Gallery videos"
    val segments = caption.lineSequence().firstOrNull()
        ?.split(" • ")?.map { it.trim() } ?: return null
    if (segments.size < 3) return null
    val dateIndex = segments.indexOfFirst { parseHumanDate(it) != null }
    if (dateIndex < 0) return null
    val rest = segments.drop(dateIndex + 1)
        .filter { it.lowercase() !in KNOWN_SOURCE_LABELS }
    // With a source label present the place is the segment before it;
    // a lone trailing segment that is a known source is not a place.
    return rest.firstOrNull()?.takeIf { it.isNotBlank() }
}

fun parseCaptionLatLon(caption: String?): Pair<Double, Double>? =
    caption?.let {
        LOC_REGEX.find(it)
    }?.let {
        val lat = it.groupValues[1].toDoubleOrNull()
        val lon = it.groupValues[2].toDoubleOrNull()
        if (lat != null && lon != null) lat to lon else null
    }

fun filePlace(file: DriveFile): String? = parseCaptionPlace(file.caption)

/** Places found in captions with counts, most photos first. */
fun placesWithCounts(files: List<DriveFile>): List<Pair<String, Int>> =
    files.mapNotNull { filePlace(it) }
        .groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }
            .thenBy { it.key.lowercase() })
        .map { it.key to it.value }

/** "16 Jul 2022" -> epoch millis at local midnight. */
fun parseHumanDate(text: String): Long? {
    val m = HUMAN_DATE_REGEX
        .matchEntire(text.trim()) ?: return null
    val month = MONTH_LABELS_EN.indexOfFirst { it.startsWith(m.groupValues[2]) } + 1
    if (month == 0) return null
    return runCatching {
        java.time.LocalDate.of(m.groupValues[3].toInt(), month,
            m.groupValues[1].toInt())
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant().toEpochMilli()
    }.getOrNull()
}

fun parseTakenCaption(caption: String?): Long? {
    caption ?: return null
    // Backward compat: old machine line.
    TAKEN_REGEX.find(caption)?.groupValues?.get(1)
        ?.toLongOrNull()?.takeIf { it in 1..4_102_444_800_000L }
        ?.let { return it }
    // Human line date segment.
    return caption.lineSequence().firstOrNull()
        ?.split(" • ")?.firstNotNullOfOrNull { parseHumanDate(it) }
}

/** Already has a clean human date label (no machine line): skip relabel. */
fun hasHumanDateLabel(caption: String?): Boolean {
    if (caption.isNullOrBlank() || caption.contains("tgdrive:")) return false
    return parseTakenCaption(caption) != null
}

/** IMG_20240115, VID-2024-01-15, Screenshot_20240115-123456, 2024.01.15 … */
fun filenameTakenMillis(name: String): Long? {
    val m = FILENAME_DATE_REGEX
        .find(name) ?: return null
    val (y, mo, d) = m.destructured
    return runCatching {
        java.time.LocalDate.of(y.toInt(), mo.toInt(), d.toInt())
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrNull()
}

/** Best taken date: stored caption, else filename date, else upload date. */
fun fileTakenDate(file: DriveFile): TakenDate {
    parseTakenCaption(file.caption)?.let { return TakenDate(it, TakenDateSource.Caption) }
    filenameTakenMillis(file.name)?.let { return TakenDate(it, TakenDateSource.Filename) }
    return TakenDate(file.dateEpochSeconds * 1000L, TakenDateSource.Upload)
}

data class DateQuery(val year: Int?, val month: Int?)

private val MONTH_NAMES: Map<String, Int> = buildMap {
    val en = listOf("january","february","march","april","may","june","july",
        "august","september","october","november","december")
    en.forEachIndexed { i, n -> put(n, i + 1); put(n.take(3), i + 1) }
    put("sept", 9)
    listOf("জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন","জুলাই",
        "আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর")
        .forEachIndexed { i, n -> put(n, i + 1) }
}

private fun banglaDigitsToAscii(text: String): String =
    text.map { c -> if (c in '০'..'৯') ('0' + (c - '০')) else c }.joinToString("")

/**
 * "2024", "২০২৪", "January 2024", "জানুয়ারি ২০২৪", "2024-01", "01/2024",
 * or a month name alone. Null when the query is not date-like.
 */
fun parseDateQuery(query: String): DateQuery? {
    val q = banglaDigitsToAscii(query.trim().lowercase())
    if (q.isEmpty()) return null
    Regex("^(20\\d\\d)$").matchEntire(q)?.let {
        return DateQuery(it.groupValues[1].toInt(), null)
    }
    Regex("^(20\\d\\d)[-/](0?[1-9]|1[0-2])$").matchEntire(q)?.let {
        return DateQuery(it.groupValues[1].toInt(), it.groupValues[2].toInt())
    }
    Regex("^(0?[1-9]|1[0-2])[/-](20\\d\\d)$").matchEntire(q)?.let {
        return DateQuery(it.groupValues[2].toInt(), it.groupValues[1].toInt())
    }
    val tokens = q.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
    if (tokens.size in 1..2) {
        val month = tokens.firstNotNullOfOrNull { MONTH_NAMES[it] }
        val year = tokens.firstNotNullOfOrNull {
            Regex("^20\\d\\d$").matchEntire(it)?.value?.toInt()
        }
        if (month != null && tokens.all { MONTH_NAMES[it] != null || it == year?.toString() }) {
            return DateQuery(year, month)
        }
    }
    return null
}

fun takenMatches(millis: Long, query: DateQuery): Boolean {
    if (millis <= 0L) return false
    val d = java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return (query.year == null || d.year == query.year) &&
        (query.month == null || d.monthValue == query.month)
}

val MONTH_LABELS_EN = listOf("January","February","March","April","May","June",
    "July","August","September","October","November","December")

fun takenYearMonth(millis: Long): Pair<Int, Int>? {
    if (millis <= 0L) return null
    val d = java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return d.year to d.monthValue
}

/**
 * Always-visible date label for rows and grid cards. Caption/filename dates
 * stay honest taken dates; upload fallback is marked Uploaded so old videos
 * without a phone match still show a date.
 */
fun fileDateLabel(file: DriveFile): String {
    val taken = fileTakenDate(file)
    val d = java.time.Instant.ofEpochMilli(taken.millis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val date = "${d.dayOfMonth} ${MONTH_LABELS_EN[d.monthValue - 1].take(3)} ${d.year}"
    val labelled = if (taken.source == TakenDateSource.Upload) "Uploaded $date" else date
    val place = filePlace(file)
    return if (place.isNullOrBlank()) labelled else "$labelled · $place"
}

/** Media timeline: "January 2024" groups, newest first, taken-date order. */
fun mediaTimeline(files: List<DriveFile>): List<Pair<String, List<DriveFile>>> =
    files.sortedByDescending { fileTakenDate(it).millis }
        .groupBy { file ->
            takenYearMonth(fileTakenDate(file).millis)
                ?.let { (y, m) -> "${MONTH_LABELS_EN[m - 1]} $y" } ?: "Unknown date"
        }.entries.map { it.key to it.value }

/**
 * Destination virtual folder for one backup source (0.10.0). Folder system
 * is flat (no nesting), so "Auto Backup – Gallery Photos"; a custom folder
 * keeps its own (last path segment) name: "Auto Backup – PhotosEditor".
 */
fun backupDestinationFolderName(sourceLabel: String): String {
    val clean = sourceLabel.trim().trim('/').substringAfterLast('/')
        .replace(Regex("\\s+"), " ").trim()
        .take(60).ifBlank { "Files" }
    return "Auto Backup – $clean"
}

/**
 * Display name that keeps a short extension together so large-font wrapping
 * cannot split "clip.mp4" into "clip.m" / "p4". Word joiners are invisible.
 */
fun fileNameForUi(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot >= name.lastIndex) return name
    val ext = name.substring(dot + 1)
    if (ext.length > 8 || ext.any { it.isWhitespace() }) return name
    return name.substring(0, dot) + "\u2060.\u2060" + ext
}

/** Collapse dash variants and spaces so Auto Backup folder names can match. */
fun normalizeFolderName(name: String): String =
    name.trim()
        .replace('\u2013', '-')
        .replace('\u2014', '-')
        .replace('\u2212', '-')
        .replace(Regex("\\s+"), " ")
        .lowercase()

fun isAutoBackupFolderName(name: String): Boolean {
    val n = normalizeFolderName(name)
    return n == "auto backup" || n.startsWith("auto backup -") || n.startsWith("auto backup-")
}

/** Per-source backup folders created since 0.10.0. */
fun isAutoBackupSourceFolderName(name: String): Boolean {
    val clean = name.trim()
    return clean.startsWith("Auto Backup –") ||
        clean.startsWith("Auto Backup -") ||
        clean.startsWith("Auto Backup —")
}

/**
 * Older builds kept a single "Auto Backup" folder. After per-source folders
 * exist, an empty leftover "Auto Backup" still shows as a second folder.
 * Drop only that empty leftover. Files stay assigned; nothing is uploaded
 * or deleted in the channel.
 */
fun pruneEmptyLegacyAutoBackup(state: FolderState): FolderState {
    if (state.folders.none { isAutoBackupSourceFolderName(it.name) }) return state
    val emptyLegacy = state.folders.filter { folder ->
        folder.name.equals("Auto Backup", ignoreCase = true) &&
            state.assignments.values.none { it == folder.id }
    }
    if (emptyLegacy.isEmpty()) return state
    return emptyLegacy.fold(state) { next, folder -> next.deleteFolder(folder.id) }
}

/**
 * Local-only merge of duplicate Auto Backup folders (same normalized name).
 * File assignments move to the keeper folder. Cloud files are never deleted,
 * moved, or re-uploaded. An empty generic "Auto Backup" folder is dropped
 * from local metadata when a more specific Auto Backup folder already exists.
 */
fun mergeDuplicateAutoBackupFolders(state: FolderState): FolderState {
    var next = state
    val groups = next.folders
        .filter { isAutoBackupFolderName(it.name) }
        .groupBy { normalizeFolderName(it.name) }
    groups.values.forEach { group ->
        if (group.size < 2) return@forEach
        val keeper = group.sortedWith(
            compareByDescending<DriveFolder> { folder ->
                next.assignments.values.count { it == folder.id }
            }.thenBy { it.createdAtMillis },
        ).first()
        group.filter { it.id != keeper.id }.forEach { dup ->
            next = next.copy(
                folders = next.folders.filterNot { it.id == dup.id },
                assignments = next.assignments.mapValues { (_, folderId) ->
                    if (folderId == dup.id) keeper.id else folderId
                },
                pinnedFolderIds = buildSet {
                    addAll(next.pinnedFolderIds - dup.id)
                    if (dup.id in next.pinnedFolderIds) add(keeper.id)
                },
            )
        }
    }
    return pruneEmptyLegacyAutoBackup(next)
}

/**
 * Keep the extension visible when a long file name must be shortened.
 * Compose rows still ellipsize on screen; this is the same rule for tests
 * and any non-Compose labels.
 */
fun ellipsizeFileName(name: String, maxChars: Int): String {
    if (maxChars <= 0) return ""
    if (name.length <= maxChars) return name
    if (maxChars == 1) return "…"
    val dot = name.lastIndexOf('.')
    val extension = if (dot > 0 && dot < name.lastIndex && name.length - dot in 2..8) {
        name.substring(dot)
    } else {
        ""
    }
    val ellipsis = "…"
    if (extension.isEmpty() || extension.length + ellipsis.length >= maxChars) {
        return name.take(maxChars - ellipsis.length) + ellipsis
    }
    val baseBudget = maxChars - ellipsis.length - extension.length
    if (baseBudget <= 0) return ellipsis + extension.takeLast(maxChars - ellipsis.length)
    return name.take(baseBudget) + ellipsis + extension
}

// ---- Virtual folders (local metadata only in this slice) ----

/** Folder colour/category chosen by the user; cover picture overrides the icon. */
enum class FolderCategory { General, Study, Movies, Series, Anime, Projects }

data class DriveFolder(
    val id: String,
    val name: String,
    val createdAtMillis: Long,
    val coverPath: String? = null,
    val category: FolderCategory = FolderCategory.General,
)

data class FolderState(
    val folders: List<DriveFolder> = emptyList(),
    /** messageId -> folderId; absent means root (My Drive). */
    val assignments: Map<Long, String> = emptyMap(),
    /** Starred file messageIds (local only, like folder metadata). */
    val starred: Set<Long> = emptySet(),
    /** Folder ids pinned to Home (1.0.5, local only). */
    val pinnedFolderIds: Set<String> = emptySet(),
) {
    fun togglePin(folderId: String): FolderState = copy(
        pinnedFolderIds = if (folderId in pinnedFolderIds)
            pinnedFolderIds - folderId else pinnedFolderIds + folderId)
    fun isPinned(folderId: String): Boolean = folderId in pinnedFolderIds
    fun toggleStar(messageId: Long): FolderState =
        copy(starred = if (messageId in starred) starred - messageId else starred + messageId)
    fun isStarred(messageId: Long): Boolean = messageId in starred
    fun folder(id: String?): DriveFolder? = folders.firstOrNull { it.id == id }
    fun filesIn(files: List<DriveFile>, folderId: String?): List<DriveFile> =
        files.filter { assignments[it.messageId] == folderId }
    fun countIn(files: List<DriveFile>, folderId: String): Int =
        files.count { assignments[it.messageId] == folderId }

    fun createFolder(
        name: String, nowMillis: Long, id: String = UUID.randomUUID().toString(),
        category: FolderCategory = FolderCategory.General,
    ): FolderState {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Folder name must not be blank" }
        require(folders.none { it.name.equals(clean, ignoreCase = true) }) { "Folder already exists" }
        return copy(folders = folders + DriveFolder(id, clean, nowMillis, category = category))
    }

    fun setCategory(id: String, category: FolderCategory): FolderState =
        copy(folders = folders.map { if (it.id == id) it.copy(category = category) else it })

    fun setCover(id: String, coverPath: String?): FolderState =
        copy(folders = folders.map { if (it.id == id) it.copy(coverPath = coverPath) else it })

    fun renameFolder(id: String, newName: String): FolderState {
        val clean = newName.trim()
        require(clean.isNotEmpty()) { "Folder name must not be blank" }
        require(folders.none { it.id != id && it.name.equals(clean, ignoreCase = true) }) { "Folder already exists" }
        return copy(folders = folders.map { if (it.id == id) it.copy(name = clean) else it })
    }

    /** Deleting a folder never deletes files: its files return to root. */
    fun deleteFolder(id: String): FolderState = copy(
        folders = folders.filterNot { it.id == id },
        assignments = assignments.filterValues { it != id },
        pinnedFolderIds = pinnedFolderIds - id,
    )

    fun moveFile(messageId: Long, folderId: String?): FolderState {
        if (folderId != null) require(folder(folderId) != null) { "Unknown folder" }
        return copy(
            assignments = if (folderId == null) assignments - messageId
            else assignments + (messageId to folderId),
        )
    }

    fun removeFile(messageId: Long): FolderState =
        copy(assignments = assignments - messageId, starred = starred - messageId)

    fun ensureFolder(name: String, nowMillis: Long): Pair<FolderState, DriveFolder> {
        folderByName(name)?.let { return this to it }
        val created = createFolder(name, nowMillis)
        return created to created.folderByName(name)!!
    }
    fun folderByName(name: String): DriveFolder? =
        folders.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun filterFolders(query: String): List<DriveFolder> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return folders
        return folders.filter { it.name.lowercase().contains(q) }
    }
}

/** Line encoding for app-private prefs; names are Base64 so any name is safe. */
object FolderStateCodec {
    fun encode(state: FolderState): String {
        val sb = StringBuilder()
        state.folders.forEach { f ->
            sb.append("F\t").append(f.id).append('\t').append(f.createdAtMillis).append('\t')
                .append(Base64.getUrlEncoder().withoutPadding().encodeToString(f.name.toByteArray(Charsets.UTF_8)))
                .append('\t')
                .append(f.coverPath?.let {
                    Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray(Charsets.UTF_8))
                } ?: "")
                .append('\t').append(f.category.name)
                .append('\n')
        }
        state.assignments.forEach { (msg, folder) ->
            sb.append("A\t").append(msg).append('\t').append(folder).append('\n')
        }
        state.starred.sorted().forEach { msg ->
            sb.append("S\t").append(msg).append('\n')
        }
        state.pinnedFolderIds.sorted().forEach { id ->
            sb.append("P\t").append(id).append('\n')
        }
        return sb.toString()
    }
    fun decode(text: String?): FolderState {
        if (text.isNullOrBlank()) return FolderState()
        val folders = mutableListOf<DriveFolder>()
        val assignments = mutableMapOf<Long, String>()
        val starred = mutableSetOf<Long>()
        val pinned = mutableSetOf<String>()
        text.lineSequence().forEach { line ->
            val p = line.split('\t')
            when {
                // 4/5-field lines are pre-0.5.0 folders: they migrate to General.
                p.size in 4..6 && p[0] == "F" -> runCatching {
                    folders += DriveFolder(
                        p[1],
                        String(Base64.getUrlDecoder().decode(p[3]), Charsets.UTF_8),
                        p[2].toLong(),
                        p.getOrNull(4)?.takeIf { it.isNotBlank() }?.let {
                            String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8)
                        },
                        p.getOrNull(5)?.let { name ->
                            FolderCategory.entries.firstOrNull { it.name == name }
                        } ?: FolderCategory.General,
                    )
                }
                p.size == 3 && p[0] == "A" -> p[1].toLongOrNull()?.let { assignments[it] = p[2] }
                p.size == 2 && p[0] == "S" -> p[1].toLongOrNull()?.let { starred += it }
                p.size == 2 && p[0] == "P" -> pinned += p[1]
            }
        }
        val validIds = folders.map { it.id }.toSet()
        return mergeDuplicateAutoBackupFolders(
            FolderState(folders, assignments.filterValues { it in validIds }, starred,
                pinned.filterTo(mutableSetOf()) { it in validIds }),
        )
    }
}

// ---- Auto-backup dedupe ----

data class BackupCandidate(
    val relativePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val sha256: String? = null,
)

data class BackupLedgerEntry(
    val relativePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val sha256: String? = null,
)

enum class BackupDecision { UploadNew, UploadChanged, SkipUnchanged }

fun backupDecision(candidate: BackupCandidate, ledger: Map<String, BackupLedgerEntry>): BackupDecision {
    val existing = ledger[candidate.relativePath] ?: return BackupDecision.UploadNew
    if (candidate.sha256 != null && existing.sha256 != null) {
        return if (candidate.sha256 == existing.sha256) BackupDecision.SkipUnchanged
        else BackupDecision.UploadChanged
    }
    return if (existing.sizeBytes == candidate.sizeBytes &&
        existing.lastModifiedMillis == candidate.lastModifiedMillis
    ) BackupDecision.SkipUnchanged else BackupDecision.UploadChanged
}

object BackupLedgerCodec {
    fun encode(entries: Collection<BackupLedgerEntry>): String = entries.joinToString("\n") { e ->
        listOf(
            Base64.getUrlEncoder().withoutPadding().encodeToString(e.relativePath.toByteArray(Charsets.UTF_8)),
            e.sizeBytes.toString(), e.lastModifiedMillis.toString(), e.sha256.orEmpty(),
        ).joinToString("\t")
    }
    fun decode(text: String?): Map<String, BackupLedgerEntry> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.lineSequence().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size != 4) return@mapNotNull null
            runCatching {
                val path = String(Base64.getUrlDecoder().decode(p[0]), Charsets.UTF_8)
                path to BackupLedgerEntry(path, p[1].toLong(), p[2].toLong(), p[3].ifBlank { null })
            }.getOrNull()
        }.toMap()
    }
}

// ---- Auto-backup sources (0.9.9): gallery + multiple folders ----

/** One chosen SAF backup folder. */
data class BackupTree(val uri: String, val label: String)

object BackupTreeCodec {
    fun encode(trees: List<BackupTree>): String = trees.joinToString("\n") { t ->
        listOf(t.uri, t.label).joinToString("\t") {
            Base64.getUrlEncoder().withoutPadding()
                .encodeToString(it.toByteArray(Charsets.UTF_8))
        }
    }
    fun decode(text: String?): List<BackupTree> {
        if (text.isNullOrBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 2) return@mapNotNull null
            runCatching {
                BackupTree(
                    String(Base64.getUrlDecoder().decode(parts[0]), Charsets.UTF_8),
                    String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8),
                )
            }.getOrNull()
        }.filter { it.uri.isNotBlank() }.distinctBy { it.uri }.toList()
    }
}

/** A file found by one backup source, before cross-source dedupe. */
data class BackupSourceCandidate(
    val key: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val sha256: String? = null,
)

/**
 * Identity used to spot the same phone file seen by two sources (e.g. a
 * gallery photo that also sits inside a chosen SAF folder): exact hash when
 * known, else name + size + modified-second. Name+size+second can in theory
 * collide for two different files; that only risks skipping one backup copy
 * of a same-named, same-sized, same-second file.
 */
fun backupIdentitySignature(c: BackupSourceCandidate): String =
    if (!c.sha256.isNullOrBlank()) "sha:${c.sha256}"
    else "meta:${c.displayName.lowercase()}|${c.sizeBytes}|${c.lastModifiedMillis / 1000}"

/** Same file from several sources merged: upload [primary] once, ledger all [keys]. */
data class MergedBackupCandidate(
    val primary: BackupSourceCandidate,
    val keys: List<String>,
)

fun mergeBackupCandidates(
    candidates: List<BackupSourceCandidate>,
): List<MergedBackupCandidate> {
    val bySignature = LinkedHashMap<String, MutableList<BackupSourceCandidate>>()
    val seenKeys = mutableSetOf<String>()
    for (c in candidates) {
        if (!seenKeys.add(c.key)) continue
        bySignature.getOrPut(backupIdentitySignature(c)) { mutableListOf() } += c
    }
    return bySignature.values.map { group ->
        MergedBackupCandidate(group.first(), group.map { it.key })
    }
}

/**
 * Skip when ANY source key for this file is already in the ledger unchanged,
 * or when its exact hash was backed up under any other key.
 */
fun mergedBackupDecision(
    merged: MergedBackupCandidate,
    ledger: Map<String, BackupLedgerEntry>,
): BackupDecision {
    val p = merged.primary
    if (!p.sha256.isNullOrBlank() &&
        ledger.values.any { it.sha256 == p.sha256 }
    ) return BackupDecision.SkipUnchanged
    var sawChanged = false
    for (key in merged.keys) {
        val decision = backupDecision(
            BackupCandidate(key, p.sizeBytes, p.lastModifiedMillis, p.sha256), ledger,
        )
        if (decision == BackupDecision.SkipUnchanged) return BackupDecision.SkipUnchanged
        if (decision == BackupDecision.UploadChanged) sawChanged = true
    }
    return if (sawChanged) BackupDecision.UploadChanged else BackupDecision.UploadNew
}

/**
 * Owner-cancelled auto-backup item (issue #6). Skip while the phone file
 * is unchanged. Manual upload of the same file is a separate path and
 * stays allowed. A later size/mtime change is treated as a new file.
 */
data class BackupSkipEntry(
    val key: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
)

object BackupSkipCodec {
    fun encode(entries: Collection<BackupSkipEntry>): String = entries.joinToString("\n") { e ->
        listOf(
            Base64.getUrlEncoder().withoutPadding()
                .encodeToString(e.key.toByteArray(Charsets.UTF_8)),
            e.sizeBytes.toString(),
            e.lastModifiedMillis.toString(),
        ).joinToString("\t")
    }

    fun decode(text: String?): Map<String, BackupSkipEntry> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.lineSequence().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size != 3) return@mapNotNull null
            runCatching {
                val key = String(Base64.getUrlDecoder().decode(p[0]), Charsets.UTF_8)
                key to BackupSkipEntry(key, p[1].toLong(), p[2].toLong())
            }.getOrNull()
        }.toMap()
    }
}

fun isBackupSkipped(
    merged: MergedBackupCandidate,
    skipped: Map<String, BackupSkipEntry>,
): Boolean {
    val p = merged.primary
    return merged.keys.any { key ->
        val entry = skipped[key] ?: return@any false
        entry.sizeBytes == p.sizeBytes &&
            entry.lastModifiedMillis == p.lastModifiedMillis
    }
}

fun markBackupSkipped(
    skipped: MutableMap<String, BackupSkipEntry>,
    merged: MergedBackupCandidate,
) {
    val p = merged.primary
    merged.keys.forEach { key ->
        skipped[key] = BackupSkipEntry(key, p.sizeBytes, p.lastModifiedMillis)
    }
}

// ---- Navigation (1.0.1): a bottom-tab tap always leaves subpages ----

/**
 * Minimal nav model behind the boolean subpage flags in the UI. Selecting
 * a main tab clears any open subpage (Cleanup, Downloads, Auto backup…),
 * special view (Recent/Starred/Media) and phone-gallery overlay, so the
 * tapped tab's content actually shows instead of only its highlight
 * changing (Rafi's 2026-12-23 recording: stuck in Cleanup).
 */
data class DriveNavState(
    val tab: String = "home",
    val subpage: String? = null,
    val view: String = "Main",
    val galleryOpen: Boolean = false,
)

fun selectDriveTab(tab: String): DriveNavState = DriveNavState(tab = tab)

fun openDriveSubpage(state: DriveNavState, subpage: String): DriveNavState =
    state.copy(subpage = subpage)

// ---- Cloud-aware backup dedupe (1.0.1) ----

/**
 * Files already in the cloud channel, as a multiset of name+size. The
 * backup ledger only knows files this app backed up; files uploaded
 * before (manual uploads, older versions) were re-uploaded as duplicates
 * (Rafi's recording: VID_20240209 etc. twice). Each cloud copy can
 * satisfy one phone candidate: [consume] returns true once per copy.
 */
class CloudFileIndex(cloudFiles: Collection<Pair<String, Long>>) {
    private val counts = mutableMapOf<Pair<String, Long>, Int>()

    init {
        for ((name, size) in cloudFiles) {
            if (size <= 0L || name.isBlank()) continue
            val key = name.lowercase() to size
            counts[key] = (counts[key] ?: 0) + 1
        }
    }

    /** True (once per cloud copy) when name+size already exists in cloud. */
    fun consume(name: String, sizeBytes: Long): Boolean {
        val key = name.lowercase() to sizeBytes
        val left = counts[key] ?: return false
        if (left <= 1) counts.remove(key) else counts[key] = left - 1
        return true
    }

    /** Record a file just uploaded this run so it is never sent twice. */
    fun add(name: String, sizeBytes: Long) {
        if (sizeBytes <= 0L || name.isBlank()) return
        val key = name.lowercase() to sizeBytes
        counts[key] = (counts[key] ?: 0) + 1
    }

    fun copy(): CloudFileIndex {
        val clone = CloudFileIndex(emptyList())
        clone.counts.putAll(counts)
        return clone
    }
}

/** Stop flag for a running backup; checked between files (1.0.1). */
class BackupStopController {
    @Volatile var stopRequested: Boolean = false
        private set

    fun requestStop() { stopRequested = true }
    fun reset() { stopRequested = false }
}

enum class DriveCategory { All, Photos, Videos, Documents, Audio }

fun filterByCategory(files: List<DriveFile>, category: DriveCategory): List<DriveFile> =
    when (category) {
        DriveCategory.All -> files
        DriveCategory.Photos -> files.filter { classifyFile(it.name, it.mimeType) == FileKind.Image }
        DriveCategory.Videos -> files.filter { classifyFile(it.name, it.mimeType) == FileKind.Video }
        DriveCategory.Documents -> files.filter {
            classifyFile(it.name, it.mimeType) in setOf(FileKind.Document, FileKind.Pdf)
        }
        DriveCategory.Audio -> files.filter { classifyFile(it.name, it.mimeType) == FileKind.Audio }
    }

// ---- Storage breakdown (real listed files only; no invented quota) ----

data class CategoryUsage(val label: String, val count: Int, val bytes: Long, val fraction: Float)

fun storageBreakdown(files: List<DriveFile>): List<CategoryUsage> {
    val total = files.sumOf { it.sizeBytes }
    fun usage(label: String, subset: List<DriveFile>): CategoryUsage {
        val bytes = subset.sumOf { it.sizeBytes }
        return CategoryUsage(label, subset.size, bytes,
            if (total > 0) bytes.toFloat() / total.toFloat() else 0f)
    }
    val other = files.filter {
        classifyFile(it.name, it.mimeType) !in
            setOf(FileKind.Image, FileKind.Video, FileKind.Document, FileKind.Pdf, FileKind.Audio)
    }
    return listOf(
        usage("Photos", filterByCategory(files, DriveCategory.Photos)),
        usage("Videos", filterByCategory(files, DriveCategory.Videos)),
        usage("Documents", filterByCategory(files, DriveCategory.Documents)),
        usage("Audio", filterByCategory(files, DriveCategory.Audio)),
        usage("Other", other),
    )
}

/** Short badge label shown on the colourful file-type tile, e.g. PDF, MKV. */
fun fileBadgeLabel(name: String, mimeType: String): String {
    val ext = name.substringAfterLast('.', "").uppercase()
    if (ext.length in 2..4 && ext.all { it.isLetterOrDigit() }) return ext
    return when (classifyFile(name, mimeType)) {
        FileKind.Image -> "IMG"; FileKind.Video -> "VID"; FileKind.Audio -> "AUD"
        FileKind.Pdf -> "PDF"; FileKind.Document -> "DOC"; FileKind.Archive -> "ZIP"
        FileKind.Apk -> "APK"; FileKind.Other -> "FILE"
    }
}


/** Wide (tablet/desktop-width) layout breakpoint, dp. */
fun isWideLayout(widthDp: Int): Boolean = widthDp >= 840

/** Most recently added files first (real dates from the channel). */
fun recentFiles(files: List<DriveFile>, limit: Int = 50): List<DriveFile> =
    files.sortedByDescending { it.dateEpochSeconds }.take(limit)

/** Starred files, newest first. */
fun starredFiles(files: List<DriveFile>, starred: Set<Long>): List<DriveFile> =
    files.filter { it.messageId in starred }.sortedByDescending { it.dateEpochSeconds }

/** Photos + videos only, newest first. */
fun mediaFiles(files: List<DriveFile>): List<DriveFile> =
    files.filter {
        val kind = classifyFile(it.name, it.mimeType)
        kind == FileKind.Image || kind == FileKind.Video
    }.sortedByDescending { it.dateEpochSeconds }

/** Duplicate groups: same name (case-insensitive) + same size (0.9.7). */
fun duplicateGroups(files: List<DriveFile>): List<List<DriveFile>> =
    files.filter { it.sizeBytes > 0 }
        .groupBy { it.name.lowercase() to it.sizeBytes }
        .values.filter { it.size > 1 }
        .map { group -> group.sortedByDescending { it.dateEpochSeconds } }
        .sortedByDescending { it.first().sizeBytes * (it.size - 1) }

/** Largest files first, for the cleanup view (0.9.7). */
fun largeFiles(files: List<DriveFile>, limit: Int = 20): List<DriveFile> =
    files.sortedByDescending { it.sizeBytes }.take(limit)

/** Memories: taken on this day/month in previous years (0.10.0). */
fun memoriesOnThisDay(files: List<DriveFile>, today: java.time.LocalDate): List<DriveFile> =
    files.filter { file ->
        val taken = fileTakenDate(file)
        if (taken.source == TakenDateSource.Upload) return@filter false
        val d = java.time.Instant.ofEpochMilli(taken.millis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        d.year < today.year && d.monthValue == today.monthValue &&
            d.dayOfMonth == today.dayOfMonth
    }.sortedByDescending { fileTakenDate(it).millis }
