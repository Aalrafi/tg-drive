package com.rafi.teledrivenext.drive

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.rafi.teledrivenext.auth.TelegramClientProvider
import com.rafi.teledrivenext.core.telegram.MAX_UPLOAD_BYTES
import com.rafi.teledrivenext.core.telegram.StorageSetupState
import com.rafi.teledrivenext.core.telegram.TelegramAuthState
import com.rafi.teledrivenext.security.VaultCrypto
import com.rafi.teledrivenext.security.VaultStore
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

const val AUTO_BACKUP_FOLDER_NAME = "Auto Backup"
const val BACKUP_MAX_FILES_PER_RUN = 500
/** Metadata scan cap per source; uploads per run stay capped above. */
const val BACKUP_MAX_SCAN_PER_SOURCE = 20_000
private const val HASH_MAX_BYTES = 2_000_000L

data class BackupSettings(
    val treeUri: String? = null,
    val treeLabel: String? = null,
    /** Extra SAF folders added in 0.9.9; [treeUri] stays the legacy first. */
    val extraTrees: List<BackupTree> = emptyList(),
    val galleryPhotos: Boolean = false,
    val galleryVideos: Boolean = false,
    val screenshots: Boolean = false,
    val downloads: Boolean = false,
    val documents: Boolean = false,
    val enabled: Boolean = false,
    val wifiOnly: Boolean = true,
    val lastRunMillis: Long = 0L,
    val lastResult: String? = null,
) {
    /** All chosen SAF folders, legacy first, deduped by uri. */
    fun allTrees(): List<BackupTree> {
        val legacy = treeUri?.let { listOf(BackupTree(it, treeLabel ?: it)) }
            ?: emptyList()
        return (legacy + extraTrees).distinctBy { it.uri }
    }
    fun hasAnySource(): Boolean =
        allTrees().isNotEmpty() || galleryPhotos || galleryVideos ||
            screenshots || downloads || documents
}

class BackupStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("teledrive_backup", Context.MODE_PRIVATE)

    fun load(): BackupSettings = BackupSettings(
        treeUri = prefs.getString("tree_uri", null),
        treeLabel = prefs.getString("tree_label", null),
        extraTrees = BackupTreeCodec.decode(prefs.getString("extra_trees", null)),
        galleryPhotos = prefs.getBoolean("gallery_photos", false),
        galleryVideos = prefs.getBoolean("gallery_videos", false),
        screenshots = prefs.getBoolean("screenshots", false),
        downloads = prefs.getBoolean("downloads", false),
        documents = prefs.getBoolean("documents", false),
        enabled = prefs.getBoolean("enabled", false),
        wifiOnly = prefs.getBoolean("wifi_only", true),
        lastRunMillis = prefs.getLong("last_run", 0L),
        lastResult = prefs.getString("last_result", null),
    )

    fun save(settings: BackupSettings) {
        prefs.edit()
            .putString("tree_uri", settings.treeUri)
            .putString("tree_label", settings.treeLabel)
            .putString("extra_trees", BackupTreeCodec.encode(settings.extraTrees))
            .putBoolean("gallery_photos", settings.galleryPhotos)
            .putBoolean("gallery_videos", settings.galleryVideos)
            .putBoolean("screenshots", settings.screenshots)
            .putBoolean("downloads", settings.downloads)
            .putBoolean("documents", settings.documents)
            .putBoolean("enabled", settings.enabled)
            .putBoolean("wifi_only", settings.wifiOnly)
            .putLong("last_run", settings.lastRunMillis)
            .putString("last_result", settings.lastResult)
            .apply()
    }

    /**
     * Dedupe ledger is per target channel (0.9.0): switching the backup
     * channel must not skip files that only exist in the old channel.
     * The legacy single ledger seeds the first per-channel ledger.
     */
    fun loadLedger(chatId: Long): Map<String, BackupLedgerEntry> {
        val perChannel = prefs.getString("ledger_$chatId", null)
        if (perChannel != null) return BackupLedgerCodec.decode(perChannel)
        return BackupLedgerCodec.decode(prefs.getString("ledger", null))
    }

    fun saveLedger(chatId: Long, entries: Map<String, BackupLedgerEntry>) {
        prefs.edit()
            .putString("ledger_$chatId", BackupLedgerCodec.encode(entries.values))
            .apply()
    }

    /**
     * Cancelled auto-backup items (issue #6). Separate from the uploaded
     * ledger so a skip never pretends the file is already in cloud.
     */
    fun loadSkipped(chatId: Long): Map<String, BackupSkipEntry> =
        BackupSkipCodec.decode(prefs.getString("skip_$chatId", null))

    fun saveSkipped(chatId: Long, entries: Map<String, BackupSkipEntry>) {
        prefs.edit()
            .putString("skip_$chatId", BackupSkipCodec.encode(entries.values))
            .apply()
    }
}

fun isOnWifi(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

fun hasInternet(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private data class ScannedFile(
    val uri: Uri,
    /** Ledger key: legacy relative path, or source-prefixed for new sources. */
    val key: String,
    val sourceLabel: String,
    val relativePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    /** When the photo/video was taken (DATE_TAKEN), 0 = unknown. */
    val takenMillis: Long = 0L,
)

/** Recursive SAF tree scan using DocumentsContract only (no broad storage permission). */
private fun scanTree(
    context: Context, treeUri: Uri, limit: Int,
    keyPrefix: String, sourceLabel: String,
): List<ScannedFile> {
    val resolver = context.contentResolver
    val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
    val result = mutableListOf<ScannedFile>()
    val queue = ArrayDeque<Pair<String, String>>() // docId to relative dir
    queue.add(rootDocId to "")
    while (queue.isNotEmpty() && result.size < limit) {
        val (parentId, relDir) = queue.removeFirst()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext() && result.size < limit) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                    val mime = cursor.getString(2).orEmpty()
                    val rel = if (relDir.isEmpty()) name else "$relDir/$name"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        queue.add(docId to rel)
                    } else {
                        result += ScannedFile(
                            uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                            key = keyPrefix + rel,
                            sourceLabel = sourceLabel,
                            relativePath = rel,
                            displayName = name,
                            sizeBytes = if (cursor.isNull(3)) -1L else cursor.getLong(3),
                            lastModifiedMillis = if (cursor.isNull(4)) 0L else cursor.getLong(4),
                            takenMillis = if (cursor.isNull(4)) 0L else cursor.getLong(4),
                        )
                    }
                }
            }
        }
    }
    return result
}


/** Whole-gallery MediaStore scan (not one folder), oldest first. */
private fun scanGallery(
    context: Context, kind: PhoneMediaKind, limit: Int,
    selection: String? = null, selectionArgs: Array<String>? = null,
    keyPrefix: String = "gallery:${kind.name.lowercase()}",
    sourceLabel: String = if (kind == PhoneMediaKind.Videos)
        "Gallery videos" else "Gallery photos",
): List<ScannedFile> {
    val collection = if (kind == PhoneMediaKind.Videos)
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED,
        "datetaken",
    )
    val result = mutableListOf<ScannedFile>()
    runCatching {
        context.contentResolver.query(
            collection, projection, selection, selectionArgs,
            "${MediaStore.MediaColumns.DATE_MODIFIED} ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val takenIdx = cursor.getColumnIndex("datetaken")
            while (cursor.moveToNext() && result.size < limit) {
                val id = cursor.getLong(idIdx)
                val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                    ?.takeIf { it.isNotBlank() } ?: continue
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx))
                    cursor.getLong(sizeIdx) else -1L
                if (size <= 0L) continue
                val modifiedSec = if (dateIdx >= 0 && !cursor.isNull(dateIdx))
                    cursor.getLong(dateIdx) else 0L
                val taken = if (takenIdx >= 0 && !cursor.isNull(takenIdx))
                    cursor.getLong(takenIdx) else 0L
                result += ScannedFile(
                    uri = android.content.ContentUris.withAppendedId(collection, id),
                    key = "$keyPrefix:$id",
                    sourceLabel = sourceLabel,
                    relativePath = name,
                    displayName = name,
                    sizeBytes = size,
                    lastModifiedMillis = modifiedSec * 1000L,
                    takenMillis = if (taken > 0L) taken else modifiedSec * 1000L,
                )
            }
        }
    }
    return result
}


/**
 * Downloads/Documents categories via MediaStore (Drive/Files style).
 * Android 13+ has no general "read all downloads/documents" permission, so
 * this returns only what Android allows this app to see; custom folders
 * cover the rest. No MANAGE_EXTERNAL_STORAGE, ever.
 */
private fun scanMediaCollection(
    context: Context, collection: Uri, limit: Int,
    selection: String?, selectionArgs: Array<String>?,
    keyPrefix: String, sourceLabel: String,
): List<ScannedFile> {
    val projection = arrayOf(
        MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED,
        "datetaken",
    )
    val result = mutableListOf<ScannedFile>()
    runCatching {
        context.contentResolver.query(
            collection, projection, selection, selectionArgs,
            "${MediaStore.MediaColumns.DATE_MODIFIED} ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val takenIdx = cursor.getColumnIndex("datetaken")
            while (cursor.moveToNext() && result.size < limit) {
                val id = cursor.getLong(idIdx)
                val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                    ?.takeIf { it.isNotBlank() } ?: continue
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx))
                    cursor.getLong(sizeIdx) else -1L
                if (size <= 0L) continue
                val modifiedSec = if (dateIdx >= 0 && !cursor.isNull(dateIdx))
                    cursor.getLong(dateIdx) else 0L
                val taken = if (takenIdx >= 0 && !cursor.isNull(takenIdx))
                    cursor.getLong(takenIdx) else 0L
                result += ScannedFile(
                    uri = android.content.ContentUris.withAppendedId(collection, id),
                    key = "$keyPrefix:$id",
                    sourceLabel = sourceLabel,
                    relativePath = name,
                    displayName = name,
                    sizeBytes = size,
                    lastModifiedMillis = modifiedSec * 1000L,
                )
            }
        }
    }
    return result
}

private fun scanScreenshots(context: Context, limit: Int): List<ScannedFile> {
    // Bucket/relative-path match; column names differ pre-API-29.
    val (selection, args) = if (Build.VERSION.SDK_INT >= 29) {
        ("${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
            "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} LIKE ?") to
            arrayOf("%Screenshots%", "%Screenshot%")
    } else {
        @Suppress("DEPRECATION")
        ("${MediaStore.MediaColumns.DATA} LIKE ?") to arrayOf("%/Screenshots/%")
    }
    return scanGallery(
        context, PhoneMediaKind.Photos, limit, selection, args,
        keyPrefix = "gallery:screenshots", sourceLabel = "Screenshots",
    )
}

private fun scanDownloads(context: Context, limit: Int): List<ScannedFile> =
    if (Build.VERSION.SDK_INT >= 29) {
        scanMediaCollection(
            context, MediaStore.Downloads.EXTERNAL_CONTENT_URI, limit,
            null, null, "media:downloads", "Downloads",
        )
    } else {
        scanMediaCollection(
            context, MediaStore.Files.getContentUri("external"), limit,
            "${MediaStore.MediaColumns.DATA} LIKE ?",
            arrayOf("%/Download/%"), "media:downloads", "Downloads",
        )
    }

private fun scanDocuments(context: Context, limit: Int): List<ScannedFile> {
    val mimes = listOf(
        "application/pdf", "text/plain", "text/csv",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )
    val selection = mimes.joinToString(" OR ") {
        "${MediaStore.MediaColumns.MIME_TYPE} = ?"
    }
    return scanMediaCollection(
        context, MediaStore.Files.getContentUri("external"), limit,
        selection, mimes.toTypedArray(), "media:documents", "Documents",
    )
}

fun galleryBackupAccessGranted(context: Context, kind: PhoneMediaKind): Boolean =
    phoneMediaAccessGranted(kind, Build.VERSION.SDK_INT) { permission ->
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

/** Real per-source counts for the Auto backup screen. */
data class BackupSourceCounts(
    val galleryPhotosFound: Int? = null,
    val galleryVideosFound: Int? = null,
    val screenshotsFound: Int? = null,
    val downloadsFound: Int? = null,
    val documentsFound: Int? = null,
    val galleryPhotosBytes: Long = 0L,
    val galleryVideosBytes: Long = 0L,
    val screenshotsBytes: Long = 0L,
    val downloadsBytes: Long = 0L,
    val documentsBytes: Long = 0L,
    val folderFound: Map<String, Int> = emptyMap(),
    val folderBytes: Map<String, Long> = emptyMap(),
    /** Merged files not yet in the ledger; null when chat/ledger unknown. */
    val pending: Int? = null,
    val totalFound: Int = 0,
)

private data class SourceScan(
    val files: List<ScannedFile>,
    val photos: List<ScannedFile>?,
    val videos: List<ScannedFile>?,
    val screenshots: List<ScannedFile>?,
    val downloads: List<ScannedFile>?,
    val documents: List<ScannedFile>?,
    val folderFound: Map<String, Int>,
    val folderBytes: Map<String, Long>,
    val deniedSources: List<String>,
    val unreadableFolders: List<String>,
)

/**
 * Scan categories (for real counts, Drive/Files style) and collect files
 * from enabled sources only. Never throws: denied/revoked sources report.
 */
private fun scanAllSources(context: Context, settings: BackupSettings): SourceScan {
    val files = mutableListOf<ScannedFile>()
    val denied = mutableListOf<String>()
    val unreadable = mutableListOf<String>()
    val photos = if (galleryBackupAccessGranted(context, PhoneMediaKind.Photos)) {
        scanGallery(context, PhoneMediaKind.Photos, BACKUP_MAX_SCAN_PER_SOURCE)
    } else {
        if (settings.galleryPhotos) denied += "Gallery photos"
        null
    }
    val videos = if (galleryBackupAccessGranted(context, PhoneMediaKind.Videos)) {
        scanGallery(context, PhoneMediaKind.Videos, BACKUP_MAX_SCAN_PER_SOURCE)
    } else {
        if (settings.galleryVideos) denied += "Gallery videos"
        null
    }
    val screenshots = if (galleryBackupAccessGranted(context, PhoneMediaKind.Photos)) {
        scanScreenshots(context, BACKUP_MAX_SCAN_PER_SOURCE)
    } else {
        if (settings.screenshots) denied += "Screenshots"
        null
    }
    // No dedicated permission exists for these on Android 13+; MediaStore
    // returns only what Android allows. Empty is an honest result.
    val downloads = scanDownloads(context, BACKUP_MAX_SCAN_PER_SOURCE)
    val documents = scanDocuments(context, BACKUP_MAX_SCAN_PER_SOURCE)
    if (settings.galleryPhotos) photos?.let { files += it }
    if (settings.galleryVideos) videos?.let { files += it }
    if (settings.screenshots) screenshots?.let { files += it }
    if (settings.downloads) files += downloads
    if (settings.documents) files += documents
    val folderFound = mutableMapOf<String, Int>()
    val folderBytes = mutableMapOf<String, Long>()
    settings.allTrees().forEachIndexed { index, tree ->
        val uri = runCatching { Uri.parse(tree.uri) }.getOrNull()
        // Legacy first folder keeps plain relative-path ledger keys so
        // existing dedupe history still applies; others are prefixed.
        val prefix = if (index == 0 && tree.uri == settings.treeUri) ""
            else "tree:${tree.uri.hashCode().toUInt().toString(16)}/"
        val found = if (uri == null) emptyList() else runCatching {
            scanTree(context, uri, BACKUP_MAX_SCAN_PER_SOURCE, prefix, tree.label)
        }.getOrDefault(emptyList())
        folderFound[tree.uri] = found.size
        folderBytes[tree.uri] = found.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        if (found.isEmpty()) unreadable += tree.label
        files += found
    }
    return SourceScan(
        files, photos, videos, screenshots, downloads, documents,
        folderFound, folderBytes, denied, unreadable,
    )
}

private fun mergedCandidates(files: List<ScannedFile>): List<Pair<MergedBackupCandidate, ScannedFile>> {
    val byKey = files.associateBy { it.key }
    return mergeBackupCandidates(files.map {
        BackupSourceCandidate(it.key, it.displayName, it.sizeBytes, it.lastModifiedMillis)
    }).mapNotNull { merged -> byKey[merged.primary.key]?.let { merged to it } }
}

private fun sha256Of(context: Context, uri: Uri): String? = runCatching {
    val digest = MessageDigest.getInstance("SHA-256")
    context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    } ?: return null
    digest.digest().joinToString("") { "%02x".format(it) }
}.getOrNull()

data class BackupRunResult(val uploaded: Int, val skipped: Int, val failed: Int, val message: String)

/**
 * Real auto backup: scans gallery + SAF folder sources, skips unchanged files via the
 * persisted ledger, uploads new/changed files sequentially into the
 * per-source "Auto Backup – <source>" virtual folder (0.10.0).
 * Uploads go to the chosen backup channel (default: active). An
 * EncryptedOnly target always encrypts and blocks when no vault exists;
 * a Normal target follows the global encryption toggle.
 */
object BackupEngine {
    /** Stop control (1.0.1): UI sets it, the run loop checks between files. */
    val stopController = BackupStopController()

    fun requestStop() = stopController.requestStop()

    // Short-lived cloud listing cache so counts don't refetch every open.
    @Volatile private var cloudCache: Triple<Long, Long, List<Pair<String, Long>>>? = null

    private suspend fun cloudIndex(
        context: Context, chatId: Long, maxAgeMillis: Long = 45_000L,
    ): CloudFileIndex? {
        val cached = cloudCache
        if (cached != null && cached.first == chatId &&
            System.currentTimeMillis() - cached.second < maxAgeMillis
        ) return CloudFileIndex(cached.third)
        val client = TelegramClientProvider.get(
            context.applicationContext as android.app.Application)
        val files = withTimeoutOrNull(90_000) {
            client.fetchChannelDocumentsAwait(chatId)
        } ?: return null
        val pairs = files.map { it.name to it.sizeBytes }
        cloudCache = Triple(chatId, System.currentTimeMillis(), pairs)
        return CloudFileIndex(pairs)
    }

    /** Metadata-only counts for the UI; no hashing, no uploads. */
    suspend fun countSources(
        context: Context, storageChatId: Long?,
    ): BackupSourceCounts = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val store = BackupStore(app)
        val settings = store.load()
        val scan = scanAllSources(app, settings)
        val merged = mergedCandidates(scan.files)
        val pending = storageChatId?.let { chatId ->
            val ledger = store.loadLedger(chatId)
            val skipped = store.loadSkipped(chatId)
            // Cloud-aware (1.0.1): files already in the channel are not
            // pending, even if this phone's ledger never saw them.
            val cloud = cloudIndex(app, chatId)
            merged.count { (group, file) ->
                file.sizeBytes <= MAX_UPLOAD_BYTES &&
                    mergedBackupDecision(group, ledger) != BackupDecision.SkipUnchanged &&
                    !isBackupSkipped(group, skipped) &&
                    cloud?.consume(file.displayName, file.sizeBytes) != true
            }
        }
        BackupSourceCounts(
            galleryPhotosFound = scan.photos?.size,
            galleryVideosFound = scan.videos?.size,
            screenshotsFound = scan.screenshots?.size,
            downloadsFound = scan.downloads?.size,
            documentsFound = scan.documents?.size,
            galleryPhotosBytes = scan.photos?.sumOf { it.sizeBytes } ?: 0L,
            galleryVideosBytes = scan.videos?.sumOf { it.sizeBytes } ?: 0L,
            screenshotsBytes = scan.screenshots?.sumOf { it.sizeBytes } ?: 0L,
            downloadsBytes = scan.downloads?.sumOf { it.sizeBytes } ?: 0L,
            documentsBytes = scan.documents?.sumOf { it.sizeBytes } ?: 0L,
            folderFound = scan.folderFound,
            folderBytes = scan.folderBytes,
            pending = pending,
            totalFound = merged.size,
        )
    }

    suspend fun run(
        context: Context,
        onProgress: (String) -> Unit = {},
        onPending: (Int) -> Unit = {},
    ): BackupRunResult = withContext(Dispatchers.IO) {
        stopController.reset()
        val app = context.applicationContext
        val store = BackupStore(app)
        val settings = store.load()
        fun finish(uploaded: Int, skipped: Int, failed: Int, message: String): BackupRunResult {
            store.save(settings.copy(lastRunMillis = System.currentTimeMillis(), lastResult = message))
            return BackupRunResult(uploaded, skipped, failed, message)
        }
        if (!settings.hasAnySource()) {
            return@withContext finish(0, 0, 0,
                "Skipped: no backup source chosen. Turn on Gallery photos/videos " +
                    "or choose a folder.")
        }
        if (!hasInternet(app)) return@withContext finish(0, 0, 0, "Skipped: no internet connection.")
        if (settings.wifiOnly && !isOnWifi(app)) {
            return@withContext finish(0, 0, 0, "Skipped: Wi-Fi only is on and Wi-Fi is not connected.")
        }

        val client = TelegramClientProvider.get(app as android.app.Application)
        client.start()
        val account = withTimeoutOrNull(30_000) {
            var found: com.rafi.teledrivenext.core.telegram.TelegramAccount? = null
            while (found == null) {
                val state = client.state.value
                if (state is TelegramAuthState.Ready) found = state.account
                if (found == null) delay(500)
            }
            found
        } ?: return@withContext finish(0, 0, 0, "Skipped: not signed in to Telegram.")
        // Backup target channel (0.9.0): chosen channel, else active, else
        // first Normal. Uploads go directly to it without switching the
        // channel the user is browsing.
        val registry = ChannelStore(app).load(account.id)
        val target = registry.resolveBackupTarget()
        val storageChatId: Long
        val targetMode: ChannelMode
        if (target != null) {
            storageChatId = target.chatId
            targetMode = target.mode
        } else {
            client.ensureStorageSetup()
            val storage = withTimeoutOrNull(30_000) {
                var ready: StorageSetupState.Ready? = null
                while (ready == null) {
                    val setup = client.storageSetup.value
                    if (setup is StorageSetupState.Ready) ready = setup
                    if (setup is StorageSetupState.NoneFound ||
                        setup is StorageSetupState.NeedsChoice ||
                        setup is StorageSetupState.Failed
                    ) break
                    if (ready == null) delay(500)
                }
                ready
            } ?: return@withContext finish(0, 0, 0, "Skipped: private storage is not set up yet.")
            storageChatId = storage.chatId
            targetMode = ChannelMode.Normal
        }
        val vaultState = VaultStore(app).state()
        val decision = uploadEncryptionDecision(
            targetMode, vaultState.enabled, vaultState.configured)
        if (decision == UploadEncryptionDecision.BlockedNeedsVault) {
            return@withContext finish(0, 0, 0,
                "Skipped: backup channel is encrypted-only but encryption " +
                    "is not set up. Nothing was uploaded plain.")
        }

        onProgress("Checking files already in cloud…")
        // Cloud-aware dedupe (1.0.1): never re-upload a file that is
        // already in the channel. If the listing cannot be verified,
        // upload nothing rather than risk duplicates.
        val cloud = cloudIndex(app, storageChatId, maxAgeMillis = 0L)
            ?: return@withContext finish(0, 0, 0,
                "Skipped: could not check files already in cloud, so " +
                    "nothing was uploaded (to avoid duplicates). Try again.")
        onProgress("Scanning backup sources…")
        val scan = scanAllSources(app, settings)
        val ledger = store.loadLedger(storageChatId).toMutableMap()
        val skipEntries = store.loadSkipped(storageChatId).toMutableMap()
        val merged = mergedCandidates(scan.files)
        val pendingCheck = cloud.copy()
        var remainingPending = merged.count { (group, file) ->
            file.sizeBytes <= MAX_UPLOAD_BYTES &&
                mergedBackupDecision(group, ledger) != BackupDecision.SkipUnchanged &&
                !isBackupSkipped(group, skipEntries) &&
                !pendingCheck.consume(file.displayName, file.sizeBytes)
        }
        onPending(remainingPending)
        val folderStore = FolderStore(app)
        var folderState = folderStore.load(account.id, storageChatId)
        // 0.10.0: each source backs up into its own folder
        // ("Auto Backup – Gallery Photos", custom folder keeps its name).
        // Already-backed-up files stay where they are; nothing moves.
        val destinationBySource = mutableMapOf<String, DriveFolder>()
        val placeCache = mutableMapOf<String, String?>()
        fun destinationFor(sourceLabel: String): DriveFolder {
            val name = backupDestinationFolderName(sourceLabel)
            destinationBySource[name]?.let { return it }
            val (updated, folder) = folderState.ensureFolder(
                name, System.currentTimeMillis())
            folderState = updated
            folderStore.save(account.id, storageChatId, folderState)
            destinationBySource[name] = folder
            return folder
        }

        var uploaded = 0
        var skipped = 0
        var failed = 0
        var attempted = 0
        var stopped = false
        // A source toggled OFF mid-run stops its remaining files (1.0.1).
        fun sourceStillEnabled(label: String): Boolean {
            val now = store.load()
            return when (label) {
                "Gallery photos" -> now.galleryPhotos
                "Gallery videos" -> now.galleryVideos
                "Screenshots" -> now.screenshots
                "Downloads" -> now.downloads
                "Documents" -> now.documents
                else -> now.allTrees().any { it.label == label }
            }
        }
        for ((group, file) in merged) {
            if (stopController.stopRequested) { stopped = true; break }
            if (file.sizeBytes > MAX_UPLOAD_BYTES) { failed++; continue }
            if (mergedBackupDecision(group, ledger) == BackupDecision.SkipUnchanged) {
                skipped++
                continue
            }
            if (isBackupSkipped(group, skipEntries)) {
                skipped++
                continue
            }
            if (cloud.consume(file.displayName, file.sizeBytes)) {
                // Already in the cloud channel (uploaded before this
                // ledger knew it): skip and record, never duplicate.
                skipped++
                group.keys.forEach { key ->
                    ledger[key] = BackupLedgerEntry(
                        key, file.sizeBytes, file.lastModifiedMillis, null)
                }
                store.saveLedger(storageChatId, ledger)
                continue
            }
            if (!sourceStillEnabled(file.sourceLabel)) continue
            if (attempted >= BACKUP_MAX_FILES_PER_RUN) continue
            attempted++
            val hash = if (file.sizeBytes in 1..HASH_MAX_BYTES) sha256Of(app, file.uri) else null
            if (hash != null && ledger.values.any { it.sha256 == hash }) {
                // Exact same content already backed up from another source.
                skipped++; remainingPending--; onPending(remainingPending)
                group.keys.forEach { key ->
                    ledger[key] = BackupLedgerEntry(
                        key, file.sizeBytes, file.lastModifiedMillis, hash)
                }
                store.saveLedger(storageChatId, ledger)
                continue
            }
            onProgress("Backing up ${file.displayName} " +
                "(${uploaded + 1} uploaded · $remainingPending pending)…")
            val dir = File(app.cacheDir, "backup/${UUID.randomUUID()}").apply { mkdirs() }
            val target = File(dir, file.displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
            val copied = runCatching {
                app.contentResolver.openInputStream(file.uri)?.use { input ->
                    target.outputStream().use { input.copyTo(it) }
                } != null
            }.getOrDefault(false)
            if (!copied || target.length() == 0L && file.sizeBytes > 0) {
                failed++; dir.deleteRecursively(); continue
            }
            // Encrypt first when the vault is enabled; never fall back to
            // plaintext silently if encryption was requested.
            val vault = VaultStore(app)
            var uploadFile = target
            var uploadName = file.displayName
            // Taken-date + place metadata in caption (plain uploads only;
            // encrypted captions stay generic so no metadata leaks).
            // EXIF GPS needs ACCESS_MEDIA_LOCATION; absent = no location.
            val kind = classifyFile(file.displayName,
                app.contentResolver.getType(file.uri) ?: "")
            val photoMeta = if (kind == FileKind.Image || kind == FileKind.Video) {
                readPhotoMeta(target)
            } else PhotoMeta()
            val place = if (photoMeta.latitude != null && photoMeta.longitude != null) {
                placeNameFor(app, photoMeta.latitude, photoMeta.longitude, placeCache)
            } else null
            var caption: String? = takenCaption(
                takenMillis = file.takenMillis.takeIf { it > 0L }
                    ?: photoMeta.takenMillis
                    ?: filenameTakenMillis(file.displayName)
                    ?: file.lastModifiedMillis.takeIf { it > 0L },
                kind = kind, place = place,
                latitude = photoMeta.latitude, longitude = photoMeta.longitude,
                sourceLabel = file.sourceLabel)
            var encDir: File? = null
            var meta: VaultCrypto.FileMetadata? = null
            if (decision == UploadEncryptionDecision.Encrypt) {
                val master = vault.masterKey()
                if (master == null) {
                    failed++; dir.deleteRecursively(); continue
                }
                encDir = File(app.cacheDir, "encrypting/${UUID.randomUUID()}")
                    .apply { mkdirs() }
                uploadName = VaultCrypto.encryptedUploadName()
                uploadFile = File(encDir, uploadName)
                meta = VaultCrypto.FileMetadata(
                    file.displayName,
                    app.contentResolver.getType(file.uri) ?: "application/octet-stream",
                    target.length(),
                )
                val ok = runCatching {
                    target.inputStream().use { input ->
                        uploadFile.outputStream().use { output ->
                            VaultCrypto.encryptStream(input, output, master, meta)
                        }
                    }
                }.isSuccess
                master.fill(0)
                if (!ok || uploadFile.length() > MAX_UPLOAD_BYTES) {
                    failed++; encDir.deleteRecursively(); dir.deleteRecursively(); continue
                }
                caption = "TG Drive encrypted file"
                onProgress("Backing up encrypted file (${uploaded + 1})…")
            }
            if (stopController.stopRequested) {
                // Stop pressed while preparing: this file was not sent.
                // Still mark it skipped — the owner cancelled this item.
                markBackupSkipped(skipEntries, group)
                store.saveSkipped(storageChatId, skipEntries)
                stopped = true
                encDir?.deleteRecursively(); dir.deleteRecursively()
                break
            }
            val messageId = client.uploadDocumentAwait(
                uploadFile.absolutePath, uploadName, uploadFile.length(),
                caption = caption, chatId = storageChatId,
            )
            encDir?.deleteRecursively()
            dir.deleteRecursively()
            if (messageId != null && meta != null) {
                vault.cacheMetadata(storageChatId, messageId, meta)
            }
            if (messageId == null && stopController.stopRequested) {
                // Issue #6: cancelling this auto-backup item marks it
                // skipped so the next app open does not retry it.
                markBackupSkipped(skipEntries, group)
                store.saveSkipped(storageChatId, skipEntries)
                stopped = true
                break
            } else if (messageId == null) {
                failed++
            } else {
                uploaded++
                remainingPending--; onPending(remainingPending)
                cloud.add(file.displayName, file.sizeBytes)
                group.keys.forEach { key ->
                    ledger[key] = BackupLedgerEntry(
                        key, file.sizeBytes, file.lastModifiedMillis, hash,
                    )
                }
                store.saveLedger(storageChatId, ledger)
                folderState = folderState.moveFile(messageId, destinationFor(file.sourceLabel).id)
                folderStore.save(account.id, storageChatId, folderState)
            }
        }
        val targetName = target?.displayName ?: "private channel"
        val notes = buildList {
            if (remainingPending > 0) {
                add("$remainingPending still pending (next run continues)")
            }
            if (scan.deniedSources.isNotEmpty()) {
                add("permission needed for ${scan.deniedSources.joinToString(", ")}")
            }
            if (scan.unreadableFolders.isNotEmpty()) {
                add("could not read folder: ${scan.unreadableFolders.joinToString(", ")}")
            }
        }
        cloudCache = null // listing changed; counts must refetch
        val message = (if (stopped) "Backup stopped: " else
            "Backup to $targetName done: ") +
            "$uploaded uploaded, " +
            "$skipped duplicates/unchanged skipped" +
            (if (failed > 0) ", $failed failed/too large" else "") +
            (if (notes.isNotEmpty()) "; " + notes.joinToString("; ") else "") + "."
        finish(uploaded, skipped, failed, message)
    }
}

/** Honest backup status line; null = normal counts line applies (1.0.2). */
fun backupStatusWarning(enabled: Boolean, hasAnySource: Boolean): String? = when {
    enabled && !hasAnySource ->
        "Automatic backup is on, but no source is selected — nothing is " +
            "being backed up. Choose a source below."
    !enabled && hasAnySource ->
        "Automatic backup is off. Sources are chosen, but nothing backs " +
            "up automatically until you turn it on below."
    else -> null
}
