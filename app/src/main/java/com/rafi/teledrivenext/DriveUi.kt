package com.rafi.teledrivenext

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rafi.teledrivenext.auth.DriveLanguage
import com.rafi.teledrivenext.auth.DriveTextSize
import com.rafi.teledrivenext.auth.TelegramAuthViewModel
import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.StorageChannelCandidate
import com.rafi.teledrivenext.core.telegram.StorageRediscoveryState
import com.rafi.teledrivenext.core.telegram.StorageSetupState
import com.rafi.teledrivenext.core.telegram.TelegramAuthState
import com.rafi.teledrivenext.core.telegram.formatFileSize
import com.rafi.teledrivenext.drive.AppearanceSettings
import com.rafi.teledrivenext.drive.AppColorPreset
import com.rafi.teledrivenext.drive.AppThemeMode
import com.rafi.teledrivenext.drive.DriveFolder
import com.rafi.teledrivenext.drive.formatHexColor
import com.rafi.teledrivenext.drive.parseHexColor
import com.rafi.teledrivenext.drive.FolderCategory
import com.rafi.teledrivenext.drive.fileBadgeLabel
import com.rafi.teledrivenext.drive.storageBreakdown
import com.rafi.teledrivenext.drive.DriveCategory
import com.rafi.teledrivenext.drive.DriveSort
import com.rafi.teledrivenext.drive.filterByCategory
import com.rafi.teledrivenext.drive.FileKind
import com.rafi.teledrivenext.drive.classifyFile
import com.rafi.teledrivenext.drive.filterDriveFiles
import com.rafi.teledrivenext.drive.backupDestinationFolderName
import com.rafi.teledrivenext.drive.fileTakenDate
import com.rafi.teledrivenext.drive.filePlace
import com.rafi.teledrivenext.drive.mediaTimeline
import com.rafi.teledrivenext.drive.placesWithCounts
import com.rafi.teledrivenext.drive.takenYearMonth
import com.rafi.teledrivenext.drive.MONTH_LABELS_EN
import com.rafi.teledrivenext.drive.TakenDateSource
import com.rafi.teledrivenext.drive.memoriesOnThisDay
import com.rafi.teledrivenext.drive.sortDriveFiles
import com.rafi.teledrivenext.drive.isWideLayout
import com.rafi.teledrivenext.drive.mediaFiles
import com.rafi.teledrivenext.drive.recentFiles
import com.rafi.teledrivenext.drive.starredFiles
import com.rafi.teledrivenext.drive.PhoneMediaItem
import com.rafi.teledrivenext.drive.PhoneMediaKind
import com.rafi.teledrivenext.drive.UploadJob
import com.rafi.teledrivenext.drive.UploadJobState
import com.rafi.teledrivenext.drive.UploadService
import com.rafi.teledrivenext.drive.dedupeUploadJobs
import com.rafi.teledrivenext.drive.showTransferBanner
import com.rafi.teledrivenext.drive.DownloadedRecord
import com.rafi.teledrivenext.drive.KillSwitchGate
import com.rafi.teledrivenext.drive.selectDriveTab
import com.rafi.teledrivenext.drive.duplicateGroups
import com.rafi.teledrivenext.drive.fileNameForUi
import com.rafi.teledrivenext.drive.largeFiles
import com.rafi.teledrivenext.security.showBiometricPrompt
import com.rafi.teledrivenext.security.BiometricAvailability
import com.rafi.teledrivenext.security.biometricAvailability
import com.rafi.teledrivenext.drive.filterPhoneMedia
import com.rafi.teledrivenext.drive.formatMediaDuration
import com.rafi.teledrivenext.drive.likelyDuplicates
import com.rafi.teledrivenext.drive.PhoneUploadStatus
import com.rafi.teledrivenext.drive.phoneUploadStatus
import com.rafi.teledrivenext.drive.largeUploadSummary
import com.rafi.teledrivenext.drive.isLargeUpload
import com.rafi.teledrivenext.drive.backupStatusWarning
import com.rafi.teledrivenext.drive.isOnWifi
import com.rafi.teledrivenext.drive.hasInternet
import com.rafi.teledrivenext.drive.mediaSelectionSummary
import com.rafi.teledrivenext.drive.phoneMediaAccessGranted
import com.rafi.teledrivenext.drive.phoneMediaPermission
import com.rafi.teledrivenext.drive.toggleMediaSelection
import com.rafi.teledrivenext.core.telegram.ChannelFileStats
import com.rafi.teledrivenext.drive.ChannelMode
import com.rafi.teledrivenext.drive.ChannelRegistry
import com.rafi.teledrivenext.drive.StorageChannel
import com.rafi.teledrivenext.drive.appPermissionsForSdk
import com.rafi.teledrivenext.drive.missingPermissions
import com.rafi.teledrivenext.security.AppLockGrace
import com.rafi.teledrivenext.security.CrashCapture
import com.rafi.teledrivenext.security.AppLockSettings
import com.rafi.teledrivenext.security.AppLockStore
import androidx.activity.result.ActivityResultLauncher
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class DriveTab { Home, Files, Transfers, Tools }

/** Overlay file views (Recent / Starred / Media), real filtered lists. */
private enum class DriveView { Main, Recent, Starred, Media }

/**
 * Step 3 Phase 1 surfaces from [DesignTokens]. Solid fills, subtle
 * borders, no gradient/glass wash. Accent stays on selection and actions.
 */
private data class DriveColors(
    val text: Color, val subText: Color, val canvas: Color,
    val surface: Color, val elevated: Color, val cardFill: Color,
    val cardBorder: Color, val chip: Color, val light: Boolean,
)

private fun darkDriveColors() = DriveColors(
    text = Color(DesignTokens.DarkText),
    subText = Color(DesignTokens.DarkTextSecondary),
    canvas = Color(DesignTokens.DarkBg),
    surface = Color(DesignTokens.DarkSurface),
    elevated = Color(DesignTokens.DarkElevated),
    cardFill = Color(DesignTokens.DarkSurface),
    cardBorder = Color(DesignTokens.DarkBorder),
    chip = Color(DesignTokens.DarkChip),
    light = false,
)
private fun lightDriveColors() = DriveColors(
    text = Color(DesignTokens.LightText),
    subText = Color(DesignTokens.LightTextSecondary),
    canvas = Color(DesignTokens.LightBg),
    surface = Color(DesignTokens.LightSurface),
    elevated = Color(DesignTokens.LightElevated),
    cardFill = Color(DesignTokens.LightSurface),
    cardBorder = Color(DesignTokens.LightBorder),
    chip = Color(DesignTokens.LightChip),
    light = true,
)
private val LocalDriveColors = staticCompositionLocalOf { lightDriveColors() }

@Composable
private fun driveColors(): DriveColors = LocalDriveColors.current

/** Starred state threaded via composition local to avoid param plumbing. */
private val LocalStarred = compositionLocalOf<Set<Long>> { emptySet() }
private val LocalToggleStar = staticCompositionLocalOf<(DriveFile) -> Unit> { {} }
/** MessageIds with a verified phone copy in Download/TG Drive (0.9.7). */
private val LocalDownloadedIds = compositionLocalOf<Set<Long>> { emptySet() }
/** Multi-select state (0.9.7): long-press a file to select. */
private val LocalSelectedIds = compositionLocalOf<Set<Long>> { emptySet() }
/** Pinned-to-Home folder ids + toggle (1.0.5). */
private val LocalPinnedIds = compositionLocalOf<Set<String>> { emptySet() }
private val LocalTogglePin = staticCompositionLocalOf<(String) -> Unit> { {} }
private val LocalToggleSelect = staticCompositionLocalOf<(DriveFile) -> Unit> { {} }

/** Loads ONLY the small TDLib thumbnail for a file (0.9.6), returning its
 *  local path. Threaded via composition local to avoid param plumbing. */
private val LocalThumbnailLoader =
    staticCompositionLocalOf<suspend (DriveFile) -> String?> { { null } }


/**
 * Launching system UI (picker) must not trigger the app lock on return,
 * and a launch failure must surface as a message, never a crash.
 * (0.7.1 crash: FragmentActivity rejected ActivityResultRegistry
 * request codes above 16 bits on every picker launch.)
 */
private fun <I> ActivityResultLauncher<I>.launchGuarded(
    input: I,
    onError: (String) -> Unit = {},
) {
    AppLockGrace.mark()
    runCatching { launch(input) }.onFailure {
        AppLockGrace.consume()
        onError("Could not open the picker. Please try again.")
    }
}
private enum class DownloadAction { Open, Share, DownloadOnly }

private data class DriveStrings(
    val myDrive: String, val home: String, val files: String, val transfers: String,
    val shared: String, val settings: String, val searchHint: String, val newItem: String,
    val uploadFile: String, val uploadMedia: String, val newFolder: String,
    val signOut: String, val textSize: String, val language: String, val refresh: String,
    val setupTitle: String, val searching: String, val noneFound: String,
    val createChannel: String, val useChannel: String, val emptyFiles: String,
    val delete: String, val cancel: String, val storageReady: String,
    val loadingFiles: String, val retry: String, val recent: String, val open: String,
    val download: String, val share: String, val moveTo: String, val rename: String,
    val folderName: String, val create: String, val save: String, val items: String,
    val noTransfers: String, val transferHistory: String, val sharedTitle: String,
    val sharedBody: String, val account: String, val storage: String, val about: String,
    val autoBackup: String, val sortBy: String, val tools: String,
)

private fun driveStrings(): DriveStrings = DriveStrings(
        myDrive = "Cloud drive", home = "Home", files = "Cloud drive", transfers = "Transfers",
        shared = "Shared", settings = "Settings", searchHint = "Search in TG Drive",
        newItem = "New", uploadFile = "Upload file", uploadMedia = "Upload photo / video",
        newFolder = "New folder", signOut = "Sign out", textSize = "Text size",
        language = "Language", refresh = "Refresh", setupTitle = "Set up private storage",
        searching = "Looking for your private storage channel…",
        noneFound = "No private storage channel was found in this account. TG Drive looks for \"TeleDrive Next Storage\" and \"TG Drive Storage\".",
        createChannel = "Create private storage channel", useChannel = "Use this channel",
        emptyFiles = "No files yet. Tap + New to upload your first file.",
        delete = "Delete", cancel = "Cancel", storageReady = "Private storage connected",
        loadingFiles = "Loading files…", retry = "Search again", recent = "Recent files",
        open = "Open", download = "Download", share = "Share", moveTo = "Move to folder",
        rename = "Rename", folderName = "Folder name", create = "Create", save = "Save",
        items = "items", noTransfers = "No transfers yet. Uploads and downloads will appear here.",
        transferHistory = "Recent transfers", sharedTitle = "Sharing is not built yet",
        sharedBody = "Files live in your private Telegram channel, which has no public link. " +
            "Real sharing needs a managed link system with expiry and revoke controls, " +
            "so TG Drive does not pretend private-channel messages are share links. " +
            "You can still use Share on a file to send a downloaded copy through another app.",
        account = "Account", storage = "Storage", about = "About", autoBackup = "Auto backup",
        sortBy = "Sort by", tools = "Menu",
    )

private fun kindIcon(kind: FileKind): Int = when (kind) {
    FileKind.Image -> R.drawable.ic_image
    FileKind.Video -> R.drawable.ic_video
    FileKind.Audio -> R.drawable.ic_audio
    FileKind.Pdf -> R.drawable.ic_pdf
    FileKind.Document -> R.drawable.ic_doc
    FileKind.Archive -> R.drawable.ic_zip
    FileKind.Apk -> R.drawable.ic_apk
    FileKind.Other -> R.drawable.ic_file
}

private fun kindColor(kind: FileKind): Color = when (kind) {
    FileKind.Image -> Color(0xFF2E9BFF)
    FileKind.Video -> Color(0xFF8B5CF6)
    FileKind.Audio -> Color(0xFFA855F7)
    FileKind.Pdf -> Color(0xFFFF4757)
    FileKind.Document -> Color(0xFF2E7CF6)
    FileKind.Archive -> Color(0xFFF5B921)
    FileKind.Apk -> Color(0xFF12B5A5)
    FileKind.Other -> Color(0xFF7C8DA6)
}

/** Reference-style badge colour by exact extension (DOC blue, XLS green, PPT orange…). */
private fun fileBadgeColor(file: DriveFile): Color =
    when (file.name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> Color(0xFFFF4757)
        "doc", "docx", "odt" -> Color(0xFF2E7CF6)
        "xls", "xlsx", "csv" -> Color(0xFF1DB954)
        "ppt", "pptx" -> Color(0xFFFF7A1A)
        "mp4", "mkv", "mov", "avi", "webm" -> Color(0xFF8B5CF6)
        "jpg", "jpeg", "png", "gif", "webp", "heic" -> Color(0xFF2E9BFF)
        "mp3", "m4a", "wav", "ogg", "flac" -> Color(0xFFA855F7)
        "zip", "rar", "7z", "tar", "gz" -> Color(0xFFF5B921)
        "apk" -> Color(0xFF12B5A5)
        else -> kindColor(classifyFile(file.name, file.mimeType))
    }

private fun folderCategoryColor(category: FolderCategory): Color = when (category) {
    FolderCategory.General -> Color(0xFF3FA9F5)
    FolderCategory.Study -> Color(0xFF9B6DFF)
    FolderCategory.Movies -> Color(0xFFFF5A5F)
    FolderCategory.Series -> Color(0xFF2ECC71)
    FolderCategory.Anime -> Color(0xFFFF9F2E)
    FolderCategory.Projects -> Color(0xFF5B6CFF)
}

private fun folderCategoryIcon(category: FolderCategory): Int = when (category) {
    FolderCategory.General -> R.drawable.ic_folder
    FolderCategory.Study -> R.drawable.ic_book
    FolderCategory.Movies -> R.drawable.ic_play
    FolderCategory.Series -> R.drawable.ic_film
    FolderCategory.Anime -> R.drawable.ic_cat
    FolderCategory.Projects -> R.drawable.ic_code
}

/** Colourful two-tone folder, symmetric and perfectly centered. */
@Composable
private fun FolderIcon(folder: DriveFolder, size: androidx.compose.ui.unit.Dp) {
    val base = folderCategoryColor(folder.category)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width; val h = this.size.height
            // Back panel with tab; body spans x 8%..92% so it is centered.
            val back = Path().apply {
                moveTo(w * 0.08f, h * 0.86f)
                lineTo(w * 0.08f, h * 0.26f)
                quadraticTo(w * 0.08f, h * 0.17f, w * 0.17f, h * 0.17f)
                lineTo(w * 0.38f, h * 0.17f)
                lineTo(w * 0.47f, h * 0.28f)
                lineTo(w * 0.83f, h * 0.28f)
                quadraticTo(w * 0.92f, h * 0.28f, w * 0.92f, h * 0.37f)
                lineTo(w * 0.92f, h * 0.86f)
                quadraticTo(w * 0.92f, h * 0.92f, w * 0.86f, h * 0.92f)
                lineTo(w * 0.14f, h * 0.92f)
                quadraticTo(w * 0.08f, h * 0.92f, w * 0.08f, h * 0.86f)
                close()
            }
            drawPath(back, color = base.copy(alpha = 0.50f))
            // Front panel: symmetric rounded rectangle, centered on the tile.
            val front = Path().apply {
                moveTo(w * 0.08f, h * 0.42f)
                quadraticTo(w * 0.08f, h * 0.34f, w * 0.16f, h * 0.34f)
                lineTo(w * 0.84f, h * 0.34f)
                quadraticTo(w * 0.92f, h * 0.34f, w * 0.92f, h * 0.42f)
                lineTo(w * 0.92f, h * 0.86f)
                quadraticTo(w * 0.92f, h * 0.92f, w * 0.86f, h * 0.92f)
                lineTo(w * 0.14f, h * 0.92f)
                quadraticTo(w * 0.08f, h * 0.92f, w * 0.08f, h * 0.86f)
                close()
            }
            drawPath(front, color = base)
            drawLine(Color.White.copy(alpha = 0.55f),
                Offset(w * 0.16f, h * 0.355f), Offset(w * 0.84f, h * 0.355f),
                strokeWidth = h * 0.022f)
        }
        // Category glyph centered in the front panel (panel centre ~63% height).
        Icon(painterResource(folderCategoryIcon(folder.category)), folder.category.name,
            tint = Color.White, modifier = Modifier.size(size * 0.34f)
                .offset(y = size * 0.13f))
    }
}

/** Folder tile used in rows: fixed size, icon/cover dead-center. */
@Composable
private fun FolderTile(folder: DriveFolder, tileSize: androidx.compose.ui.unit.Dp = 56.dp) {
    val cover = rememberCoverBitmap(folder)
    Box(
        Modifier.size(tileSize).clip(RoundedCornerShape(16.dp))
            .background(folderCategoryColor(folder.category).copy(alpha = 0.16f))
            .border(1.dp, folderCategoryColor(folder.category).copy(alpha = 0.35f),
                RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(cover.asImageBitmap(), folder.name,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            FolderIcon(folder, tileSize * 0.86f)
        }
    }
}

private val driveDateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
private val folderDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
private val shortDateFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
private fun formatDate(epochSeconds: Int): String =
    synchronized(driveDateFormat) { driveDateFormat.format(Date(epochSeconds * 1000L)) }
private fun formatWith(format: SimpleDateFormat, millis: Long): String =
    synchronized(format) { format.format(Date(millis)) }

/**
 * Scroll positions kept across tab switches (1.0.8). Screens are disposed
 * on switch, so without this every return jumped to the top and
 * recomposed/reloaded every visible row thumbnail.
 */
private object DriveListStates {
    val home = LazyListState()
    val files = LazyListState()
    val filesGrid = LazyGridState()
    val recent = LazyListState()
    val starred = LazyListState()
    val media = LazyListState()
    val tools = ScrollState(0)
}

private object VideoInfoCache {
    private val map = HashMap<String, VideoInfo>()
    fun get(path: String): VideoInfo? = synchronized(map) { map[path] }
    fun put(path: String, info: VideoInfo) = synchronized(map) {
        if (map.size > 500) map.clear(); map[path] = info
    }
}

private object ThumbnailCache {
    // Files Telegram has no thumbnail for: remember the miss so scrolling
    // past them again does not re-request from TDLib every time (1.0.8).
    private val misses = HashSet<String>()
    fun isMiss(key: String): Boolean = synchronized(cache) { key in misses }
    fun markMiss(key: String) = synchronized(cache) {
        if (misses.size > 2000) misses.clear()
        misses.add(key)
    }
    // At most 4 thumbnail decodes/downloads at once; fast scrolling used
    // to launch one IO job per visible row and flood the main thread
    // with completions.
    val gate = kotlinx.coroutines.sync.Semaphore(4)
    private const val MAX_BYTES = 24 * 1024 * 1024
    private val cache = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {}
    private var bytes = 0
    fun get(path: String): Bitmap? = synchronized(cache) { cache[path] }
    fun put(path: String, bitmap: Bitmap) = synchronized(cache) {
        cache.remove(path)?.let { bytes -= it.byteCount }
        cache[path] = bitmap
        bytes += bitmap.byteCount
        val it = cache.entries.iterator()
        while (bytes > MAX_BYTES && it.hasNext()) {
            val eldest = it.next()
            bytes -= eldest.value.byteCount
            it.remove()
        }
    }
}

data class VideoInfo(val durationMs: Long, val width: Int, val height: Int)

@Composable
private fun rememberVideoInfo(file: DriveFile): VideoInfo? {
    if (file.encrypted) return null // ciphertext is not a video file
    val path = file.localPath?.takeIf { file.isDownloaded } ?: return null
    if (classifyFile(file.name, file.mimeType) != FileKind.Video) return null
    val info by produceState<VideoInfo?>(VideoInfoCache.get(path), path) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(path)
                val duration = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION,
                )?.toLongOrNull() ?: 0L
                val width = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,
                )?.toIntOrNull() ?: 0
                val height = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,
                )?.toIntOrNull() ?: 0
                retriever.release()
                VideoInfo(duration, width, height)
            }.getOrNull()?.also { VideoInfoCache.put(path, it) }
        }
    }
    return info
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val sec = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

private fun decodeSampledBitmap(path: String, maxPx: Int = 512): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxPx ||
            bounds.outHeight / sample > maxPx
        ) sample *= 2
        BitmapFactory.decodeFile(
            path, BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }.getOrNull()

private fun decodeLocalMediaFrame(path: String, kind: FileKind): Bitmap? =
    runCatching {
        if (kind == FileKind.Video) {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(path)
                val frame = retriever.getFrameAtTime(
                    1_000_000,
                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                )
                frame?.let {
                    val scale = minOf(256f / it.width, 256f / it.height, 1f)
                    if (scale < 1f) Bitmap.createScaledBitmap(
                        it,
                        (it.width * scale).toInt().coerceAtLeast(1),
                        (it.height * scale).toInt().coerceAtLeast(1),
                        true,
                    ) else it
                }
            } finally {
                retriever.release()
            }
        } else {
            decodeSampledBitmap(path)
        }
    }.getOrNull()

/**
 * Preview bitmap for a cloud file (0.9.6). Order: memory cache ->
 * minithumbnail (instant blur) -> already-downloaded local file frame ->
 * TDLib thumbnail download (small file only, low priority, visible items
 * only because lazy lists only compose visible rows/cards; leaving the
 * composition cancels the wait). The full video/photo is never downloaded
 * for a preview. Placeholder badge shows while loading / when Telegram
 * has no thumbnail for the file.
 */
@Composable
private fun rememberThumbnail(file: DriveFile): Bitmap? {
    if (file.encrypted) return null
    val kind = classifyFile(file.name, file.mimeType)
    val loader = LocalThumbnailLoader.current
    val key = "thumb:${file.chatId}:${file.messageId}:${file.thumbnailFileId ?: 0}"
    // 1.0.8: minithumbnail decode moved OFF the main thread (it ran in
    // composition for every row entering the screen).
    val bitmap by produceState<Bitmap?>(ThumbnailCache.get(key), key) {
        if (ThumbnailCache.get(key) != null) {
            value = ThumbnailCache.get(key)
            return@produceState
        }
        if (ThumbnailCache.isMiss(key)) return@produceState
        ThumbnailCache.gate.acquire()
        val loaded = try {
            withContext(Dispatchers.IO) {
            // Instant blur first, decoded on IO.
            file.minithumbnail?.takeIf { it.isNotEmpty() }?.let { bytes ->
                runCatching {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            }?.let { mini -> ThumbnailCache.put(key, mini); value = mini }
            // 1) Already-downloaded full file: extract a frame locally.
            val local = file.localPath?.takeIf { file.isDownloaded }
            if (local != null &&
                (kind == FileKind.Image || kind == FileKind.Video)
            ) {
                decodeLocalMediaFrame(local, kind)?.let { return@withContext it }
            }
            // 2) Thumbnail already on disk from TDLib.
            file.thumbnailLocalPath?.takeIf { it.isNotBlank() }
                ?.let { decodeSampledBitmap(it, 256) }
                ?.let { return@withContext it }
            // 3) Download only the thumbnail file (low priority).
            if (file.thumbnailFileId != null) {
                val path = runCatching { loader(file) }.getOrNull()
                if (!path.isNullOrBlank()) {
                    decodeSampledBitmap(path, 256)?.let { return@withContext it }
                }
            }
            null
            }
        } finally {
            ThumbnailCache.gate.release()
        }
        if (loaded != null) {
            ThumbnailCache.put(key, loaded)
            value = loaded
        } else {
            // No full thumbnail: don't re-ask TDLib on every re-entry.
            // (Mini, if any, is already cached above.)
            ThumbnailCache.markMiss(key)
        }
    }
    return bitmap
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DriveScreen(
    state: TelegramAuthState.Ready,
    error: String?,
    viewModel: TelegramAuthViewModel,
    appLockStore: AppLockStore,
    appLockSettings: AppLockSettings,
    onAppLockSettingsChanged: () -> Unit,
) {
    val setup by viewModel.storageSetup.collectAsState()
    val rawFiles by viewModel.driveFiles.collectAsState()
    val encryptedMetadata by viewModel.encryptedMetadata.collectAsState()
    // Hide the vault recovery blob from the drive; show original names for
    // encrypted files from the local metadata cache when known.
    val files = remember(rawFiles, encryptedMetadata) {
        rawFiles.filterNot { com.rafi.teledrivenext.security.VaultCrypto.isVaultFileName(it.name) }
            .map { file ->
                if (!file.encrypted) file
                else {
                    val meta = encryptedMetadata["${file.chatId}:${file.messageId}"]
                        ?: encryptedMetadata["0:${file.messageId}"]
                    if (meta != null) {
                        file.copy(name = meta.name, mimeType = meta.mimeType, sizeBytes = meta.sizeBytes)
                    } else {
                        file.copy(name = "Encrypted file", mimeType = "application/octet-stream")
                    }
                }
            }
    }
    val filesLoading by viewModel.filesLoading.collectAsState()
    val filesError by viewModel.filesError.collectAsState()
    val status by viewModel.storageStatus.collectAsState()
    val localMessage by viewModel.localMessage.collectAsState()
    val downloaded by viewModel.downloadedFile.collectAsState()
    val textSize by viewModel.textSize.collectAsState()
    val language by viewModel.language.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val gridView by viewModel.gridView.collectAsState()
    val folderState by viewModel.folderState.collectAsState()
    val backupSettings by viewModel.backupSettings.collectAsState()
    val appearance by viewModel.appearance.collectAsState()
    val backupRunning by viewModel.backupRunning.collectAsState()
    val backupStopping by viewModel.backupStopping.collectAsState()
    val relabelRunning by viewModel.relabelRunning.collectAsState()
    val relabelProgress by viewModel.relabelProgress.collectAsState()
    val relabelStopping by viewModel.relabelStopping.collectAsState()
    val backupProgress by viewModel.backupProgress.collectAsState()
    val backupCounts by viewModel.backupCounts.collectAsState()
    val backupCounting by viewModel.backupCounting.collectAsState()
    val cacheSize by viewModel.cacheSizeBytes.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val uploadJobs by viewModel.uploadJobs.collectAsState()
    val killSwitchProgress by viewModel.killSwitchProgress.collectAsState()
    val rediscovery by viewModel.rediscovery.collectAsState()
    val channelRegistry by viewModel.channelRegistry.collectAsState()
    val activeChannel = channelRegistry.active()
    val strings = remember { driveStrings() }
    val context = LocalContext.current

    var tab by remember {
        mutableStateOf(
            if ((context as? android.app.Activity)?.intent
                    ?.getBooleanExtra(UploadService.EXTRA_OPEN_TRANSFERS, false) == true
            ) DriveTab.Transfers else DriveTab.Home)
    }
    var view by remember { mutableStateOf(DriveView.Main) }
    var query by remember { mutableStateOf("") }
    var currentFolderId by remember { mutableStateOf<String?>(null) }
    var showNewSheet by remember { mutableStateOf(false) }
    var showCreateConfirm by remember { mutableStateOf(false) }
    var fileToDelete by remember { mutableStateOf<DriveFile?>(null) }
    var folderToDelete by remember { mutableStateOf<DriveFolder?>(null) }
    var folderToRename by remember { mutableStateOf<DriveFolder?>(null) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var fileToMove by remember { mutableStateOf<DriveFile?>(null) }
    var showBackup by remember { mutableStateOf(false) }
    var showStorage by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showCleanup by remember { mutableStateOf(false) }
    var showKillSwitch by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var bulkDeleteConfirm by remember { mutableStateOf(false) }
    var bulkMovePicker by remember { mutableStateOf(false) }
    // Phone gallery overlay (Videos/Photos on this phone, MediaStore).
    var galleryKind by remember { mutableStateOf<PhoneMediaKind?>(null) }
    var category by remember { mutableStateOf(DriveCategory.All) }
    var coverTargetFolder by remember { mutableStateOf<DriveFolder?>(null) }
    var downloadAction by remember { mutableStateOf(DownloadAction.Open) }
    var accountMenu by remember { mutableStateOf(false) }
    // Cover chosen inside the create/edit folder dialog. The picker launcher
    // lives HERE (unconditional, top level): registering a launcher inside a
    // conditionally-composed dialog crashes when the dialog first appears
    // after the activity is RESUMED (the New Folder crash).
    var dialogCoverUri by remember { mutableStateOf<Uri?>(null) }
    // Sheet actions run only after the sheet has dismissed, so a dialog or
    // picker never opens in the same frame as the sheet window closing.
    var pendingSheetAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var permissionTick by remember { mutableStateOf(0) }

    val account = state.account
    val readySetup = setup as? StorageSetupState.Ready
    val currentFolder = folderState.folder(currentFolderId)

    LaunchedEffect(account?.id) {
        // Storage activation is owned by the ViewModel registry observer
        // (multi-channel); calling ensureStorageSetup here could race it
        // and re-activate the legacy single channel.
        viewModel.refreshCacheSize()
    }
    LaunchedEffect(account?.id, readySetup?.chatId) {
        if (account != null && readySetup != null) {
            viewModel.bindFolders(account.id, readySetup.chatId)
        }
    }
    // Switching channel: folders belong to the old channel, start at root.
    LaunchedEffect(readySetup?.chatId) {
        currentFolderId = null
        category = DriveCategory.All
    }
    // Downloads list is the single source of truth; re-verify local files
    // whenever its screens open so totals never disagree (1.0.2).
    LaunchedEffect(showDownloads, showStorage) {
        if (showDownloads || showStorage) viewModel.refreshDownloads()
    }
    BackHandler(enabled = showBackup) { showBackup = false }
    BackHandler(enabled = showStorage) { showStorage = false }
    BackHandler(enabled = showDownloads) { showDownloads = false }
    BackHandler(enabled = showCleanup) { showCleanup = false }
    BackHandler(enabled = showKillSwitch) { showKillSwitch = false }
    BackHandler(enabled = selectedIds.isNotEmpty()) { selectedIds = emptySet() }
    BackHandler(enabled = galleryKind != null) { galleryKind = null }
    BackHandler(enabled = view != DriveView.Main) { view = DriveView.Main }
    BackHandler(enabled = !showBackup && currentFolderId != null) { currentFolderId = null }

    LaunchedEffect(downloaded) {
        val downloadedFile = downloaded ?: return@LaunchedEffect
        // Encrypted files are decrypted+verified into cache first; partial
        // plaintext is never opened (prepareDownloaded returns null).
        val file = viewModel.prepareDownloaded(downloadedFile)
        if (file == null) {
            viewModel.consumeDownloadedFile()
            return@LaunchedEffect
        }
        try {
            // Move to Download/TG Drive (no double copy); fall back to the
            // cache file only if export failed.
            val record = viewModel.exportDownloaded(file)
            val uri = record?.let { Uri.parse(it.uri) } ?: FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", File(file.localPath),
            )
            when (downloadAction) {
                DownloadAction.Open -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, file.mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    AppLockGrace.mark()
                    context.startActivity(Intent.createChooser(intent, file.name))
                }
                DownloadAction.Share -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = file.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    AppLockGrace.mark()
                    context.startActivity(Intent.createChooser(intent, file.name))
                }
                DownloadAction.DownloadOnly ->
                    viewModel.showLocalMessage(
                        if (record != null)
                            "Saved to Download/TG Drive: ${record.name}"
                        else "Downloaded ${file.name} (could not save to Downloads folder).")
            }
        } catch (e: ActivityNotFoundException) {
            viewModel.showLocalMessage("No app on this phone can open ${file.name}.")
        } catch (e: Exception) {
            viewModel.showLocalMessage("Downloaded ${file.name}, but opening it failed: ${e.message}")
        }
        viewModel.consumeDownloadedFile()
        viewModel.refreshCacheSize()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissionTick++ }

    fun requestPermissions(permissions: List<String>) {
        val missing = missingPermissions(
            appPermissionsForSdk(Build.VERSION.SDK_INT)
                .filter { it.permission in permissions },
        ) {
            ContextCompat.checkSelfPermission(context, it) ==
                PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launchGuarded(missing.toTypedArray()) {
                viewModel.showLocalMessage(
                    "Could not open the permission request. " +
                        "Grant permissions in Android Settings > Apps > TG Drive.",
                )
            }
        }
    }

    // Refresh permission statuses when returning from system settings.

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        requestPermissions(listOf("android.permission.POST_NOTIFICATIONS"))
        viewModel.uploadPickedFiles(uris, currentFolderId)
    }
    val backupTreePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null }
                ?: uri.toString()
            viewModel.setBackupTree(uri, label)
        }
    }

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val target = coverTargetFolder
        if (uri != null && target != null) viewModel.setFolderCover(target.id, uri)
        coverTargetFolder = null
    }

    val dialogCoverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? -> if (uri != null) dialogCoverUri = uri }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(showNewSheet, pendingSheetAction) {
        val action = pendingSheetAction
        if (!showNewSheet && action != null) {
            delay(280)
            pendingSheetAction = null
            action()
        }
    }

    fun openFile(file: DriveFile, action: DownloadAction) {
        downloadAction = action
        viewModel.downloadDriveFile(file)
    }

    val appDark = LocalAppDark.current
    val canvasColor = if (appDark) Color(DesignTokens.DarkBg) else Color(DesignTokens.LightBg)

    fun selectDestination(destination: String) {
        // 1.0.1: every tab/destination tap clears ALL subpages first.
        // Bottom nav used to only set `tab`, so Cleanup/Downloads stayed
        // on top and only system Back escaped (Rafi's recording).
        selectDriveTab(destination) // nav model: tab tap = no subpage/view
        showBackup = false; showStorage = false
        showDownloads = false; showCleanup = false; showKillSwitch = false
        galleryKind = null
        selectedIds = emptySet()
        view = DriveView.Main
        when (destination) {
            "home" -> tab = DriveTab.Home
            "drive" -> { tab = DriveTab.Files; currentFolderId = null }
            "recent" -> view = DriveView.Recent
            "starred" -> view = DriveView.Starred
            "media" -> view = DriveView.Media
            "transfers" -> tab = DriveTab.Transfers
            "tools" -> tab = DriveTab.Tools
        }
    }
    val selectedDestination = when {
        view == DriveView.Recent -> "recent"
        view == DriveView.Starred -> "starred"
        view == DriveView.Media -> "media"
        tab == DriveTab.Home -> "home"
        tab == DriveTab.Files -> "drive"
        tab == DriveTab.Transfers -> "transfers"
        else -> "tools"
    }
    val pageTitle = when {
        galleryKind != null -> "Phone ${galleryKind!!.label.lowercase()}"
        showBackup -> strings.autoBackup
        showStorage -> "Storage"
        showDownloads -> "Downloads"
        showCleanup -> "Cleanup"
        showKillSwitch -> "Danger zone"
        view == DriveView.Recent -> "Recent"
        view == DriveView.Starred -> "Starred"
        view == DriveView.Media -> "Media"
        currentFolder != null -> currentFolder.name
        tab == DriveTab.Home -> strings.home
        tab == DriveTab.Files -> strings.myDrive
        tab == DriveTab.Transfers -> strings.transfers
        else -> strings.tools
    }

    // 1.0.6 motion: reduced-motion flag + direction-aware screen enter.
    val motionOn = rememberMotionEnabled()
    val destinationIndex = listOf(
        "home", "drive", "media", "tools", "transfers", "recent", "starred",
    ).indexOf(selectedDestination).coerceAtLeast(0)
    val screenKey = listOf(
        galleryKind, view, showDownloads, showCleanup, showKillSwitch,
        showStorage, showBackup, tab, currentFolderId, readySetup == null,
    ).joinToString("|")
    // Plain remembered var, NOT state: writing it must not trigger a
    // second full recomposition right after every tab switch (1.0.8).
    val previousScreenRef = remember { arrayOfNulls<Triple<String, Int, String?>>(1) }
    val previousScreen = previousScreenRef[0]
    val screenDirection = when {
        previousScreen == null -> 1
        previousScreen.third != currentFolderId && tab == DriveTab.Files ->
            if (currentFolderId != null) 1 else -1
        destinationIndex >= previousScreen.second -> 1
        else -> -1
    }
    SideEffect {
        previousScreenRef[0] = Triple(screenKey, destinationIndex, currentFolderId)
    }

    @Composable
    fun DriveContent() {
        Column(Modifier.fillMaxSize()) {
                if (error != null) {
                    ErrorBanner(error) { viewModel.clearError() }
                    Spacer(Modifier.height(10.dp))
                }
                val notice = localMessage ?: status
                // Success/info banner auto-dismisses after 4 seconds
                // (0.9.3); a new notice resets the timer, X still works.
                LaunchedEffect(notice) {
                    if (notice != null) {
                        delay(4_000)
                        viewModel.clearLocalMessage(); viewModel.clearStorageStatus()
                    }
                }
                if (notice != null) {
                    NoticeBanner(notice) {
                        viewModel.clearLocalMessage(); viewModel.clearStorageStatus()
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (filesError != null && readySetup != null) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Could not load files: $filesError",
                                color = Color(0xFFFFD7DC),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::refreshDriveFiles) {
                                Text(strings.retry)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                TransferBanner(
                    viewModel,
                    enabled = showTransferBanner(tab == DriveTab.Transfers &&
                        view == DriveView.Main && !showBackup),
                )
                // Prominent rediscovery: 0 files may mean an empty duplicate
                // channel is bound. Never bury this only in Settings.
                if (readySetup != null && !filesLoading && files.isEmpty() &&
                    view == DriveView.Main && tab == DriveTab.Home && !showBackup
                ) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("No files found in this storage channel",
                                color = driveColors().text, fontWeight = FontWeight.Bold)
                            Text(
                                "If you uploaded files before, TG Drive may be using " +
                                    "an empty duplicate channel. Search again and switch " +
                                    "to the channel with your files — nothing is merged or deleted.",
                                color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = viewModel::findStorageChannelAgain,
                                modifier = Modifier.pressScale()) {
                                Icon(painterResource(R.drawable.ic_search), null,
                                    modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Find storage channel again", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                // STRUCTURAL FIX (0.7.1): banners are fixed-height; the screen
                // area below MUST be bounded. Previously the screen `when` was
                // an unweighted Column child, so scrollable screens
                // (LazyColumn / verticalScroll) could be measured with
                // unbounded height and crash. Box(weight(1f)) guarantees a
                // finite max height for every screen.
                Box(Modifier.weight(1f).fillMaxWidth()
                    .clipToBounds()
                    .screenEnter(screenKey, screenDirection)) {
                key(screenKey) {
                when {
                    galleryKind != null -> PhoneGalleryContent(
                        kind = galleryKind!!,
                        permissionTick = permissionTick,
                        cloudNameSizes = remember(files) {
                            files.mapTo(mutableSetOf()) { it.name to it.sizeBytes }
                        },
                        uploadingNameSizes = remember(uploadJobs) {
                            uploadJobs.filter {
                                it.state == com.rafi.teledrivenext.drive.UploadJobState.Queued ||
                                    it.state == com.rafi.teledrivenext.drive.UploadJobState.Uploading
                            }.mapTo(mutableSetOf()) { it.displayName to it.sizeBytes }
                        },
                        onRequestPermission = { requestPermissions(listOf(it)) },
                        onUpload = { uris ->
                            requestPermissions(
                                listOf("android.permission.POST_NOTIFICATIONS"))
                            galleryKind = null
                            viewModel.uploadPickedFiles(uris, currentFolderId)
                            tab = DriveTab.Transfers
                        },
                        onOpenCloud = {
                            val kind = galleryKind
                            galleryKind = null
                            category = if (kind == PhoneMediaKind.Videos)
                                DriveCategory.Videos else DriveCategory.Photos
                            tab = DriveTab.Files
                        },
                        onMessage = viewModel::showLocalMessage,
                    )
                    view == DriveView.Recent -> FileListView(
                        strings = strings, title = "Recent",
                        files = remember(files, query) { recentFiles(filterDriveFiles(files, query)) },
                        loading = filesLoading, query = query,
                        emptyMessage = "No recent files yet. Uploads will appear here, newest first.",
                        onOpenFile = { openFile(it, DownloadAction.Open) },
                        onFileAction = { file, action -> openFile(file, action) },
                        onDeleteFile = { fileToDelete = it },
                        onMoveFile = { fileToMove = it },
                        onRemoveDownload = viewModel::removeDownload,
                    )
                    view == DriveView.Starred -> FileListView(
                        strings = strings, title = "Starred",
                        files = remember(files, query, folderState.starred) { starredFiles(filterDriveFiles(files, query), folderState.starred) },
                        loading = filesLoading, query = query,
                        emptyMessage = "No starred files yet. Use a file's menu to star it. " +
                            "Stars are saved on this phone only in this version.",
                        onOpenFile = { openFile(it, DownloadAction.Open) },
                        onFileAction = { file, action -> openFile(file, action) },
                        onDeleteFile = { fileToDelete = it },
                        onMoveFile = { fileToMove = it },
                        onRemoveDownload = viewModel::removeDownload,
                    )
                    view == DriveView.Media -> FileListView(
                        grouped = true,
                        strings = strings, title = "Media",
                        files = remember(files, query) { mediaFiles(filterDriveFiles(files, query)) },
                        loading = filesLoading, query = query,
                        emptyMessage = "No photos or videos yet. Media uploads keep original quality.",
                        onOpenFile = { openFile(it, DownloadAction.Open) },
                        onFileAction = { file, action -> openFile(file, action) },
                        onDeleteFile = { fileToDelete = it },
                        onMoveFile = { fileToMove = it },
                        onRemoveDownload = viewModel::removeDownload,
                    )
                    showDownloads -> DownloadsContent(
                        downloads = downloads,
                        cacheSizeBytes = cacheSize,
                        cloudFiles = files,
                        onDeleteLocal = viewModel::deleteDownloadedLocal,
                        onClearDownloads = viewModel::clearAllDownloads,
                        onClearCache = viewModel::clearCache,
                        onMessage = viewModel::showLocalMessage,
                    )
                    showCleanup -> CleanupContent(
                        files = files,
                        onDeleteFile = { fileToDelete = it },
                        onBulkDelete = viewModel::bulkDelete,
                    )
                    showKillSwitch -> KillSwitchContent(
                        fileCount = files.size,
                        totalBytes = files.sumOf { it.sizeBytes },
                        downloadsCount = downloads.size,
                        appLockStore = appLockStore,
                        progress = killSwitchProgress,
                        onRun = viewModel::runKillSwitch,
                        onCancel = { showKillSwitch = false },
                        onMessage = viewModel::showLocalMessage,
                    )
                    showStorage && readySetup != null -> StorageContent(
                        strings = strings, files = files, folderState = folderState,
                        cacheSizeBytes = cacheSize,
                        downloadedBytes = downloads.sumOf { it.sizeBytes },
                        onOpenFolder = { showStorage = false; category = DriveCategory.All; currentFolderId = it; tab = DriveTab.Files },
                        onOpenFile = { openFile(it, DownloadAction.Open) },
                        onFileAction = { file, action -> openFile(file, action) },
                        onDeleteFile = { fileToDelete = it },
                        onMoveFile = { fileToMove = it },
                        onRemoveDownload = viewModel::removeDownload,
                    )
                    showBackup -> BackupScreen(
                        strings = strings,
                        settings = backupSettings,
                        running = backupRunning,
                        progress = backupProgress,
                        counts = backupCounts,
                        counting = backupCounting,
                        permissionTick = permissionTick,
                        onRefreshCounts = {
                            viewModel.refreshBackupCounts(readySetup?.chatId)
                        },
                        onChooseFolder = { backupTreePicker.launchGuarded(null) { viewModel.showLocalMessage(it) } },
                        onRemoveFolder = viewModel::removeBackupTree,
                        onGalleryPhotos = { enabled ->
                            viewModel.setBackupGalleryPhotos(enabled)
                            if (enabled) requestPermissions(
                                listOf(phoneMediaPermission(
                                    PhoneMediaKind.Photos, Build.VERSION.SDK_INT)),
                            )
                        },
                        onGalleryVideos = { enabled ->
                            viewModel.setBackupGalleryVideos(enabled)
                            if (enabled) requestPermissions(
                                listOf(phoneMediaPermission(
                                    PhoneMediaKind.Videos, Build.VERSION.SDK_INT)),
                            )
                        },
                        onScreenshots = { enabled ->
                            viewModel.setBackupScreenshots(enabled)
                            if (enabled) requestPermissions(
                                listOf(phoneMediaPermission(
                                    PhoneMediaKind.Photos, Build.VERSION.SDK_INT)),
                            )
                        },
                        onDownloads = viewModel::setBackupDownloads,
                        onDocuments = viewModel::setBackupDocuments,
                        onRequestPermission = { requestPermissions(listOf(it)) },
                        onEnabled = { enabled ->
                            viewModel.setBackupEnabled(enabled)
                            if (enabled) {
                                requestPermissions(
                                    listOf("android.permission.POST_NOTIFICATIONS"),
                                )
                            }
                        },
                        onWifiOnly = viewModel::setBackupWifiOnly,
                        onRunNow = viewModel::runBackupNow,
                        stopping = backupStopping,
                        onStop = viewModel::stopBackup,
                    )
                    readySetup == null &&
                        (setup is StorageSetupState.NotChecked ||
                            setup is StorageSetupState.Searching) -> {
                        // Single state machine: splash while storage settles
                        // (e.g. right after fingerprint unlock) — Drive chrome
                        // and setup card never ghost over Home.
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            TeleDriveLogo(size = 76.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(strings.searching, color = driveColors().text,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(14.dp))
                            CircularProgressIndicator(color = AccentCyan,
                                modifier = Modifier.size(26.dp))
                        }
                    }
                    readySetup == null -> SetupContent(
                        setup = setup, strings = strings, viewModel = viewModel,
                        onCreate = { showCreateConfirm = true },
                    )
                    else -> Column(Modifier.fillMaxSize()) {
                        if (tab == DriveTab.Home || tab == DriveTab.Files || view != DriveView.Main) {
                            SearchBar(query, strings.searchHint) { query = it }
                            Spacer(Modifier.height(12.dp))
                        }
                        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        when (tab) {
                            DriveTab.Home -> HomeContent(
                                strings = strings, files = files, loading = filesLoading,
                                folderState = folderState, query = query,
                                storageTitle = readySetup.title,
                                activeChannel = activeChannel,
                                backupLabel = backupStatusWarning(
                                    backupSettings.enabled,
                                    backupSettings.hasAnySource())
                                    ?: backupSettings.lastResult
                                    ?: if (backupSettings.enabled) "On" else "Off",
                                onOpenBackup = { showBackup = true },
                                onOpenStorage = { showStorage = true },
                                onOpenCategory = { cat ->
                                    when (cat) {
                                        DriveCategory.Videos ->
                                            galleryKind = PhoneMediaKind.Videos
                                        DriveCategory.Photos ->
                                            galleryKind = PhoneMediaKind.Photos
                                        else -> { category = cat; tab = DriveTab.Files }
                                    }
                                },
                                onOpenFolder = { category = DriveCategory.All; currentFolderId = it; tab = DriveTab.Files },
                                onOpenFile = { openFile(it, DownloadAction.Open) },
                                onFileAction = { file, action -> openFile(file, action) },
                                onDeleteFile = { fileToDelete = it },
                                onMoveFile = { fileToMove = it },
                                onRemoveDownload = viewModel::removeDownload,
                                cacheSizeBytes = cacheSize,
                                onChangeCover = { coverTargetFolder = it; coverPicker.launchGuarded(arrayOf("image/*")) { viewModel.showLocalMessage(it) } },
                                onRemoveCover = { viewModel.setFolderCover(it.id, null) },
                                onRenameFolder = { dialogCoverUri = null; folderToRename = it },
                                onDeleteFolder = { folderToDelete = it },
                                sort = sort, gridView = gridView,
                                onSort = viewModel::setSort,
                                onGridView = viewModel::setGridView,
                                onUpload = { picker.launchGuarded(arrayOf("*/*")) { viewModel.showLocalMessage(it) } },
                                onNewFolder = { dialogCoverUri = null; showCreateFolder = true },
                                onOpenVideos = { galleryKind = PhoneMediaKind.Videos },
                                onOpenPhotos = { galleryKind = PhoneMediaKind.Photos },
                                onSeeAllFolders = { tab = DriveTab.Files },
                                onOpenDownloads = { showDownloads = true },
                                onOpenStarred = { view = DriveView.Starred },
                                onOpenCloudVideos = {
                                    category = DriveCategory.Videos
                                    currentFolderId = null; tab = DriveTab.Files
                                },
                                onOpenRecent = { view = DriveView.Recent },
                            )
                            DriveTab.Files -> FilesContent(
                                onOpenPhoneGallery = { galleryKind = it },
                                strings = strings, files = files, loading = filesLoading,
                                folderState = folderState, currentFolder = currentFolder,
                                query = query, sort = sort, gridView = gridView,
                                category = category, onCategory = { category = it },
                                onSort = viewModel::setSort,
                                onGridView = viewModel::setGridView,
                                onOpenFolder = { category = DriveCategory.All; currentFolderId = it },
                                onBackToRoot = { category = DriveCategory.All; currentFolderId = null },
                                onRenameFolder = { dialogCoverUri = null; folderToRename = it },
                                onDeleteFolder = { folderToDelete = it },
                                onChangeCover = { coverTargetFolder = it; coverPicker.launchGuarded(arrayOf("image/*")) { viewModel.showLocalMessage(it) } },
                                onRemoveCover = { viewModel.setFolderCover(it.id, null) },
                                onOpenFile = { openFile(it, DownloadAction.Open) },
                                onFileAction = { file, action -> openFile(file, action) },
                                onDeleteFile = { fileToDelete = it },
                                onMoveFile = { fileToMove = it },
                                onRemoveDownload = viewModel::removeDownload,
                            )
                            DriveTab.Transfers -> TransfersTab(
                                strings = strings, viewModel = viewModel,
                                backupRunning = backupRunning,
                                backupProgress = backupProgress,
                                backupStopping = backupStopping,
                                onStopBackup = viewModel::stopBackup,
                            )
                            DriveTab.Tools -> ToolsContent(
                                strings = strings,
                                onOpenStorage = { showStorage = true },
                                onOpenBackup = { showBackup = true },
                                accountName = account?.displayName,
                                username = account?.username,
                                profilePhotoPath = account?.profilePhotoPath,
                                storageBytes = files.sumOf { it.sizeBytes },
                                fileCount = files.size,
                                onOpenTransfers = { selectDestination("transfers") },
                                onOpenRecent = { view = DriveView.Recent },
                                onOpenStarred = { view = DriveView.Starred },
                                onOpenMedia = { view = DriveView.Media },
                                onOpenDownloads = {
                                    view = DriveView.Main; viewModel.refreshDownloads(); showDownloads = true
                                },
                                onOpenCleanup = { view = DriveView.Main; showCleanup = true },
                                relabelRunning = relabelRunning,
                                relabelProgress = relabelProgress,
                                relabelStopping = relabelStopping,
                                onRelabel = viewModel::runRelabel,
                                onStopRelabel = viewModel::stopRelabel,
                            ) {
                                SettingsContent(
                                strings = strings, accountName = account?.displayName,
                                username = account?.username, storageTitle = readySetup.title,
                                textSize = textSize, language = language,
                                cacheSizeBytes = cacheSize,
                                downloadedBytes = downloads.sumOf { it.sizeBytes },
                                cloudBytes = files.sumOf { it.sizeBytes },
                                fileCount = files.size,
                                        onTextSize = viewModel::setTextSize,
                                onLanguage = viewModel::setLanguage,
                                onOpenBackup = { showBackup = true },
                                onOpenStorage = { showStorage = true },
                                onClearCache = { viewModel.clearCache() },
                                onSignOut = viewModel::logout,
                                appLockStore = appLockStore,
                                appLockSettings = appLockSettings,
                                onAppLockSettingsChanged = onAppLockSettingsChanged,
                                permissionTick = permissionTick,
                                onRequestPermissions = ::requestPermissions,
                                onFindStorageChannel = viewModel::findStorageChannelAgain,
                                appearance = appearance,
                                onAppearance = viewModel::setAppearance,
                                onKillSwitch = { showKillSwitch = true },
                                )
                            }
                        }
                        }
                    }
                }
                }
                }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = isWideLayout(maxWidth.value.toInt())
        val driveColorsNow = remember(appDark) {
            if (appDark) darkDriveColors() else lightDriveColors()
        }
        CompositionLocalProvider(
            LocalMotionEnabled provides motionOn,
            LocalDriveColors provides driveColorsNow,
            LocalStarred provides folderState.starred,
            LocalToggleStar provides remember(viewModel) { viewModel::toggleStar },
            LocalThumbnailLoader provides remember(viewModel) { viewModel::loadThumbnail },
            LocalDownloadedIds provides remember(downloads) { downloads.map { it.messageId }.toSet() },
            LocalSelectedIds provides selectedIds,
            LocalPinnedIds provides folderState.pinnedFolderIds,
            LocalTogglePin provides remember(viewModel) { viewModel::togglePinFolder },
            LocalToggleSelect provides remember {
                { file: DriveFile ->
                    selectedIds = if (file.messageId in selectedIds)
                        selectedIds - file.messageId else selectedIds + file.messageId
                }
            },
        ) {
            if (wide) {
                // Wide/tablet: dark navy sidebar + light workspace (spec).
                Row(Modifier.fillMaxSize().background(canvasColor)) {
                    DriveSidebar(
                        strings = strings,
                        selected = selectedDestination,
                        totalBytes = files.sumOf { it.sizeBytes },
                        fileCount = files.size,
                        loading = filesLoading,
                        onSelect = ::selectDestination,
                    )
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showBackup || showStorage || 
                                showDownloads || showCleanup || showKillSwitch ||
                                galleryKind != null ||
                                view != DriveView.Main || currentFolderId != null
                            ) {
                                IconButton(onClick = {
                                    when {
                                        galleryKind != null -> galleryKind = null
                                        showBackup -> showBackup = false
                                        showStorage -> showStorage = false
                                        showDownloads -> showDownloads = false
                                        showCleanup -> showCleanup = false
                                        showKillSwitch -> showKillSwitch = false
                                        view != DriveView.Main -> view = DriveView.Main
                                        else -> currentFolderId = null
                                    }
                                }) {
                                    Icon(painterResource(R.drawable.ic_arrow_back), "Back",
                                        tint = driveColors().text)
                                }
                            }
                            Text(pageTitle, style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold, color = driveColors().text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f))
                            if (readySetup != null) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(14.dp))
                                        .background(Brush.horizontalGradient(
                                            listOf(accentColor(), AccentPurple)))
                                        .pressScale()
                                        .clickable { showNewSheet = true }
                                        .padding(horizontal = 18.dp, vertical = 11.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(R.drawable.ic_plus), null,
                                            tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.newItem, color = Color.White,
                                            fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            IconButton(onClick = viewModel::refreshDriveFiles) {
                                Icon(painterResource(R.drawable.ic_refresh), strings.refresh,
                                    tint = driveColors().text)
                            }
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = accentColor().copy(alpha = 0.16f),
                                    modifier = Modifier.size(38.dp)
                                        .clickable { accountMenu = true }
                                        .border(1.dp, accentColor().copy(alpha = 0.45f), CircleShape),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            (account?.displayName?.firstOrNull() ?: 'T').uppercase(),
                                            color = accentColor(), fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                DropdownMenu(expanded = accountMenu,
                                    onDismissRequest = { accountMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(strings.signOut, color = ErrorRed) },
                                        onClick = { accountMenu = false; viewModel.logout() },
                                    )
                                }
                            }
                        }
                        Box(Modifier.weight(1f).padding(horizontal = 24.dp)) {
                            DriveContent()
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().background(canvasColor)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = canvasColor,
                    ),
                    navigationIcon = {
                        if (showBackup || showStorage || showDownloads || showCleanup || showKillSwitch || galleryKind != null || view != DriveView.Main || currentFolderId != null) {
                            IconButton(onClick = {
                                when { galleryKind != null -> galleryKind = null
                                    showBackup -> showBackup = false; showStorage -> showStorage = false
                                    showDownloads -> showDownloads = false
                                    showCleanup -> showCleanup = false
                                    showKillSwitch -> showKillSwitch = false
                                    view != DriveView.Main -> view = DriveView.Main
                                    else -> currentFolderId = null }
                            }) {
                                Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = driveColors().text)
                            }
                        } else {
                            Box(Modifier.padding(start = 12.dp)) { TeleDriveLogo(size = 38.dp) }
                        }
                    },
                    title = {
                        if (showBackup || showStorage || showDownloads || showCleanup || showKillSwitch || galleryKind != null || view != DriveView.Main || currentFolder != null) {
                            Text(
                                when {
                                    galleryKind != null ->
                                        "Phone ${galleryKind!!.label.lowercase()}"
                                    showBackup -> strings.autoBackup
                                    showStorage -> "Storage"
                                    showDownloads -> "Downloads"
                                    showCleanup -> "Cleanup"
                                    showKillSwitch -> "Danger zone"
                                    view == DriveView.Recent -> "Recent"
                                    view == DriveView.Starred -> "Starred"
                                    view == DriveView.Media -> "Media"
                                    else -> currentFolder?.name ?: strings.myDrive
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold, color = driveColors().text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("TG Drive", style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold, color = driveColors().text)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::refreshDriveFiles) {
                            Icon(painterResource(R.drawable.ic_refresh), strings.refresh, tint = driveColors().text)
                        }
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = accentColor().copy(alpha = 0.16f),
                                modifier = Modifier.size(38.dp).clickable { accountMenu = true }
                                    .border(1.dp, accentColor().copy(alpha = 0.40f), CircleShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        (account?.displayName?.firstOrNull() ?: 'T').uppercase(),
                                        color = accentColor(), fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.signOut, color = ErrorRed) },
                                    onClick = { accountMenu = false; viewModel.logout() },
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                    },
                )
            },
            bottomBar = {
                if (readySetup != null) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Transparent,
                            shadowElevation = DesignTokens.ElevationNavDp.dp,
                            modifier = Modifier.fillMaxWidth().border(
                                1.dp,
                                if (appDark) Color(DesignTokens.DarkBorder)
                                else Color(DesignTokens.LightBorder),
                                RoundedCornerShape(28.dp)),
                        ) {
                            Box(Modifier.background(
                                if (appDark) Color(DesignTokens.DarkElevated)
                                else Color(DesignTokens.LightSurface))) {
                                Row(Modifier.fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly) {
                                    // Home / Cloud drive / Media / Menu.
                                    // Transfers lives in Menu only.
                                    listOf(
                                        Triple("home", R.drawable.ic_home, strings.home),
                                        Triple("drive", R.drawable.ic_cloud, strings.files),
                                        Triple("media", R.drawable.ic_image, "Media"),
                                        Triple("tools", R.drawable.ic_tools, strings.tools),
                                    ).forEach { (destination, icon, label) ->
                                        val iconLabel = icon to label
                                        val selected = selectedDestination == destination
                                        val navFg by animateColorAsState(
                                            if (selected) accentColor()
                                            else if (appDark) Color(DesignTokens.DarkTextSecondary)
                                            else Color(DesignTokens.LightTextSecondary),
                                            tween(DesignTokens.MotionMs), label = "navFg")
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.weight(1f)
                                                .clip(RoundedCornerShape(18.dp))
                                                .pressScale(0.96f)
                                                .clickable {
                                                    selectDestination(destination)
                                                }
                                                .padding(vertical = 6.dp, horizontal = 2.dp),
                                        ) {
                                            Box(
                                                Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        if (selected) accentColor().copy(alpha = 0.14f)
                                                        else Color.Transparent,
                                                    )
                                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(painterResource(iconLabel.first), iconLabel.second,
                                                    tint = navFg,
                                                    modifier = Modifier.size(22.dp))
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(iconLabel.second,
                                                color = navFg,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.SemiBold
                                                    else FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                val fabVisible = !showBackup && !showStorage && !showDownloads &&
                    !showCleanup && !showKillSwitch && galleryKind == null &&
                    view == DriveView.Main && readySetup != null &&
                    tab != DriveTab.Tools
                AnimatedVisibility(
                    visible = fabVisible,
                    enter = if (motionOn) scaleIn(
                        spring(dampingRatio = 0.6f, stiffness = 550f),
                        initialScale = 0.6f) + fadeIn(tween(180))
                    else EnterTransition.None,
                    exit = if (motionOn) scaleOut(tween(160),
                        targetScale = 0.6f) + fadeOut(tween(160))
                    else ExitTransition.None,
                ) {
                    val fabIconRotation by animateFloatAsState(
                        if (showNewSheet) 45f else 0f,
                        spring(dampingRatio = 0.65f, stiffness = 600f),
                        label = "fabIcon")
                    Surface(
                        shape = CircleShape, color = Color.Transparent,
                        shadowElevation = 16.dp,
                        modifier = Modifier.size(60.dp)
                            .then(if (fabVisible) Modifier
                                else Modifier.blockTouches())
                            .pressScale(0.92f)
                            .clickable { showNewSheet = true },
                    ) {
                        Box(Modifier.background(accentColor()),
                            contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_plus), strings.newItem,
                                tint = onAccentColor(),
                                modifier = Modifier.size(28.dp)
                                    .graphicsLayer {
                                        rotationZ = fabIconRotation
                                    })
                        }
                    }
                }
            },
        ) { padding ->
                    Box(
                        Modifier.fillMaxSize().padding(padding)
                            .padding(horizontal = 16.dp)
                            .clipToBounds(),
                    ) {
                        DriveContent()
                        val selectedNow = files.filter {
                            it.messageId in selectedIds }
                        var lastSelected by remember {
                            mutableStateOf(selectedNow)
                        }
                        SideEffect {
                            if (selectedNow.isNotEmpty()) {
                                lastSelected = selectedNow
                            }
                        }
                        AnimatedVisibility(
                            visible = selectedIds.isNotEmpty(),
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = if (motionOn) slideInVertically(
                                tween(240)) { it } + fadeIn(tween(200))
                            else EnterTransition.None,
                            exit = if (motionOn) slideOutVertically(
                                tween(200)) { it } + fadeOut(tween(180))
                            else ExitTransition.None,
                        ) {
                            val selectedFiles =
                                selectedNow.ifEmpty { lastSelected }
                            GlassCard(
                                Modifier.fillMaxWidth()
                                    .then(if (selectedIds.isNotEmpty())
                                        Modifier else Modifier.blockTouches())
                                    .padding(bottom = 86.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        "${selectedFiles.size} selected · " +
                                            formatFileSize(selectedFiles
                                                .sumOf { it.sizeBytes }),
                                        color = driveColors().text,
                                        fontWeight = FontWeight.Bold)
                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.horizontalScroll(
                                            rememberScrollState())) {
                                        TextButton(onClick = {
                                            viewModel.bulkDownload(selectedFiles)
                                            selectedIds = emptySet()
                                        }) { Text("Download") }
                                        TextButton(onClick = {
                                            viewModel.bulkStar(selectedFiles)
                                            selectedIds = emptySet()
                                        }) { Text("Star") }
                                        TextButton(onClick = {
                                            bulkMovePicker = true
                                        }) { Text("Move") }
                                        TextButton(onClick = {
                                            bulkDeleteConfirm = true
                                        }) {
                                            Text("Delete", color = ErrorRed)
                                        }
                                        TextButton(onClick = {
                                            selectedIds = emptySet()
                                        }) { Text("Close") }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // Dialogs/sheet keep Material 3's built-in settle animation; the
    // provider only lets pressScale inside them respect reduced motion.
    CompositionLocalProvider(LocalMotionEnabled provides motionOn) {
    if (showNewSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(strings.newItem, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface)
                if (activeChannel != null) {
                    Text(
                        "Uploads go to your private storage channel.",
                        color = AccentCyan, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (currentFolder != null) {
                    Text(
                        "Uploads go into \"${currentFolder.name}\"",
                        color = AccentCyan, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(12.dp))
                SheetItem(R.drawable.ic_folder, strings.newFolder) {
                    pendingSheetAction = { dialogCoverUri = null; showCreateFolder = true }
                    showNewSheet = false
                }
                SheetItem(R.drawable.ic_upload, strings.uploadFile) {
                    pendingSheetAction = { picker.launchGuarded(arrayOf("*/*")) { viewModel.showLocalMessage(it) } }
                    showNewSheet = false
                }
                SheetItem(R.drawable.ic_video, "Phone videos · Original quality") {
                    pendingSheetAction = { galleryKind = PhoneMediaKind.Videos }
                    showNewSheet = false
                }
                SheetItem(R.drawable.ic_image, "Phone photos · Original quality") {
                    pendingSheetAction = { galleryKind = PhoneMediaKind.Photos }
                    showNewSheet = false
                }
                Text(
                    "Videos and photos upload as original files. TG Drive never " +
                        "compresses or reduces quality. Limit: 2 GB per file in this version.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreateFolder) {
        FolderNameDialog(
            title = strings.newFolder, label = strings.folderName,
            confirm = strings.create, cancel = strings.cancel, initial = "",
            coverUri = dialogCoverUri,
            onPickCover = { dialogCoverPicker.launchGuarded(arrayOf("image/*")) { viewModel.showLocalMessage(it) } },
            onClearCover = { dialogCoverUri = null },
            onDismiss = { showCreateFolder = false; dialogCoverUri = null },
            onConfirm = { name, coverUri, category ->
                val problem = viewModel.createFolder(name, coverUri, category)
                if (problem == null) { showCreateFolder = false; dialogCoverUri = null }
                else viewModel.showLocalMessage(problem)
            },
        )
    }
    folderToRename?.let { folder ->
        FolderNameDialog(
            title = "Edit folder", label = strings.folderName,
            confirm = strings.save, cancel = strings.cancel, initial = folder.name,
            initialCategory = folder.category,
            coverUri = dialogCoverUri,
            onPickCover = { dialogCoverPicker.launchGuarded(arrayOf("image/*")) { viewModel.showLocalMessage(it) } },
            onClearCover = { dialogCoverUri = null },
            onDismiss = { folderToRename = null; dialogCoverUri = null },
            onConfirm = { name, coverUri, category ->
                val problem = viewModel.updateFolder(folder.id, name, category, coverUri)
                if (problem == null) { folderToRename = null; dialogCoverUri = null }
                else viewModel.showLocalMessage(problem)
            },
        )
    }
    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("Delete folder \"${folder.name}\"?") },
            text = {
                Text(
                    "The folder will be removed. Files inside it will move back to " +
                        "My Drive — no file will be deleted.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (currentFolderId == folder.id) currentFolderId = null
                        viewModel.deleteFolder(folder.id); folderToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) { Text(strings.cancel) }
            },
        )
    }
    fileToMove?.let { file ->
        AlertDialog(
            onDismissRequest = { fileToMove = null },
            title = { Text(strings.moveTo) },
            text = {
                Column {
                    MoveTargetRow(strings.myDrive, folderState.assignments[file.messageId] == null) {
                        viewModel.moveFileToFolder(file, null); fileToMove = null
                    }
                    folderState.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                        MoveTargetRow(
                            folder.name,
                            folderState.assignments[file.messageId] == folder.id,
                        ) {
                            viewModel.moveFileToFolder(file, folder.id); fileToMove = null
                        }
                    }
                    if (folderState.folders.isEmpty()) {
                        Text(
                            "No folders yet. Tap + New → New folder first.",
                            color = driveColors().subText,
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { fileToMove = null }) { Text(strings.cancel) }
            },
        )
    }
    if (showCreateConfirm) {
        AlertDialog(
            onDismissRequest = { showCreateConfirm = false },
            title = { Text("Create private storage channel?") },
            text = {
                Text(
                    "Caution: this adds one private channel named " +
                        "\"TG Drive Storage\" to your Telegram account. " +
                        "Existing channels named \"TeleDrive Next Storage\" are found on login and are not renamed. " +
                        "It has no public link, nobody is added, and no message is sent " +
                        "to anyone. Your uploaded files will be stored in this channel. " +
                        "You can delete the channel later in Telegram, but deleting it " +
                        "would delete the stored files.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCreateConfirm = false; viewModel.createStorageChannel()
                }) { Text(strings.createChannel) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateConfirm = false }) { Text(strings.cancel) }
            },
        )
    }
    when (val rediscoveryState = rediscovery) {
        is StorageRediscoveryState.Searching -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Finding storage channel…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("Searching your Telegram channels. Nothing will be merged or deleted.")
                }
            },
            confirmButton = {},
        )
        is StorageRediscoveryState.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismissRediscovery,
            title = { Text("Could not search") },
            text = { Text(rediscoveryState.message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissRediscovery) { Text("OK") }
            },
        )
        is StorageRediscoveryState.Found -> AlertDialog(
            onDismissRequest = viewModel::dismissRediscovery,
            title = {
                Text(
                    if (rediscoveryState.automaticPrompt)
                        "Another storage channel has your files"
                    else "Storage channels found",
                )
            },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        if (rediscoveryState.automaticPrompt)
                            "The channel TG Drive is using now has no files, but " +
                                "another private storage channel does. Switch to it? " +
                                "Nothing will be merged or deleted."
                        else
                            "Choose which private channel TG Drive should use. " +
                                "Nothing will be merged or deleted.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (rediscoveryState.candidates.isEmpty()) {
                        Text("No private storage channel was found.")
                    }
                    rediscoveryState.candidates.forEach { candidate ->
                        val isCurrent = candidate.chatId == rediscoveryState.currentChatId
                        val registered = channelRegistry.channel(candidate.chatId)
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(
                                    (registered?.displayName ?: candidate.title) +
                                        if (isCurrent) "  ·  Active" else "",
                                    color = driveColors().text, fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (isCurrent) "Current storage channel"
                                    else "Private storage channel",
                                    color = AccentCyan,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    candidateSummary(candidate),
                                    color = driveColors().subText,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (!isCurrent) {
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = {
                                        viewModel.useStorageCandidateAsChannel(candidate)
                                    }) {
                                        Text("Use this channel")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::dismissRediscovery) {
                    Text(if (rediscoveryState.automaticPrompt) "Keep current" else strings.cancel)
                }
            },
        )
        is StorageRediscoveryState.Idle -> Unit
    }
    if (bulkDeleteConfirm) {
        val selectedFiles = files.filter { it.messageId in selectedIds }
        AlertDialog(
            onDismissRequest = { bulkDeleteConfirm = false },
            title = { Text("Delete ${selectedFiles.size} files?") },
            text = { Text(
                "These cloud files (${formatFileSize(
                    selectedFiles.sumOf { it.sizeBytes })}) will be deleted " +
                    "from your private channel. No trash, no undo.") },
            confirmButton = {
                Button(onClick = {
                    bulkDeleteConfirm = false
                    viewModel.bulkDelete(selectedFiles)
                    selectedIds = emptySet()
                }, colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorRed, contentColor = Color.White)) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
    if (bulkMovePicker) {
        AlertDialog(
            onDismissRequest = { bulkMovePicker = false },
            title = { Text("Move ${selectedIds.size} files to") },
            text = {
                Column {
                    TextButton(onClick = {
                        viewModel.bulkMoveToFolder(
                            files.filter { it.messageId in selectedIds }, null)
                        bulkMovePicker = false; selectedIds = emptySet()
                    }) { Text("My Drive (root)") }
                    folderState.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.bulkMoveToFolder(
                                files.filter { it.messageId in selectedIds },
                                folder.id)
                            bulkMovePicker = false; selectedIds = emptySet()
                        }) { Text(folder.name) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { bulkMovePicker = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
    fileToDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete this file?") },
            text = {
                Text(
                    "\"${file.name}\" will be permanently deleted from your " +
                        "cloud (private storage channel). This cannot be " +
                        "undone. A copy already downloaded on this phone, " +
                        "if any, is not deleted by this.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        fileToDelete = null
                        viewModel.deleteDriveFileAndAssignment(file)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) { Text(strings.cancel) }
            },
        )
    }
    } // LocalMotionEnabled provider (dialogs/sheet)
}

/** Wide-layout dark navy sidebar (#111827) per spec; real destinations only. */
@Composable
private fun DriveSidebar(
    strings: DriveStrings, selected: String,
    totalBytes: Long, fileCount: Int, loading: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(
        Modifier.width(248.dp).fillMaxHeight()
            .background(Color(0xFF111827))
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).clickable { onSelect("home") }
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TeleDriveLogo(size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Text("TG Drive", color = Color.White, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(22.dp))
        listOf(
            Triple("home", R.drawable.ic_home, strings.home),
            Triple("drive", R.drawable.ic_cloud, strings.myDrive),
            Triple("recent", R.drawable.ic_recent, "Recent"),
            Triple("starred", R.drawable.ic_star, "Starred"),
            Triple("media", R.drawable.ic_image, "Media"),
            Triple("transfers", R.drawable.ic_transfers, strings.transfers),
            Triple("tools", R.drawable.ic_tools, strings.tools),
        ).forEach { (destination, icon, label) ->
            val isSelected = selected == destination
            val sideIconScale by animateFloatAsState(
                if (isSelected) 1.12f else 1f,
                spring(dampingRatio = 0.6f, stiffness = 600f),
                label = "sideIcon")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .pressScale(0.97f)
                    .background(
                        if (isSelected) Brush.horizontalGradient(
                            listOf(accentColor(), AccentPurple))
                        else Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Transparent)))
                    .clickable { onSelect(destination) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon), label,
                    tint = if (isSelected) Color.White else Color(0xFFB9C7DE),
                    modifier = Modifier.size(21.dp).graphicsLayer {
                        scaleX = sideIconScale; scaleY = sideIconScale
                    })
                Spacer(Modifier.width(12.dp))
                Text(label,
                    color = if (isSelected) Color.White else Color(0xFFD7E1F2),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.weight(1f))
        // Real storage usage — no invented quota/percentage.
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            Column {
                Text(strings.storage, color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (loading && fileCount == 0) "Loading your files…"
                    else "${formatFileSize(totalBytes)} · $fileCount ${strings.files}",
                    color = Color(0xFFB9C7DE),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))) {
                    if (fileCount > 0) {
                        Box(Modifier.fillMaxWidth(0.65f).fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(
                                listOf(AccentCyan, accentColor(), AccentPurple))))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Private Telegram channel · no fixed quota",
                    color = Color(0xFF8FA3C4),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Real filtered file list for Recent / Starred / Media.
 *  Media (grouped) shows a month/year timeline with year, month and
 *  place filter chips (0.10.0). */
@Composable
private fun FileListView(
    strings: DriveStrings, title: String, files: List<DriveFile>,
    loading: Boolean, query: String, emptyMessage: String,
    onOpenFile: (DriveFile) -> Unit,
    onFileAction: (DriveFile, DownloadAction) -> Unit,
    onDeleteFile: (DriveFile) -> Unit, onMoveFile: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
    grouped: Boolean = false,
) {
    var yearFilter by remember { mutableStateOf<Int?>(null) }
    var monthFilter by remember { mutableStateOf<Int?>(null) }
    var placeFilter by remember { mutableStateOf<String?>(null) }
    val years = remember(files, grouped) {
        if (!grouped) emptyList() else files
            .mapNotNull { takenYearMonth(fileTakenDate(it).millis)?.first }
            .distinct().sortedDescending()
    }
    val places = remember(files, grouped) {
        if (grouped) placesWithCounts(files) else emptyList()
    }
    val memories = remember(files, grouped) {
        if (grouped) memoriesOnThisDay(files, java.time.LocalDate.now()) else emptyList()
    }
    val shown = remember(files, yearFilter, monthFilter, placeFilter) {
        files.filter { file ->
            val ym = takenYearMonth(fileTakenDate(file).millis)
            (yearFilter == null || ym?.first == yearFilter) &&
                (monthFilter == null || ym?.second == monthFilter) &&
                (placeFilter == null || filePlace(file) == placeFilter)
        }
    }
    val timeline = remember(shown, grouped) {
        if (grouped) mediaTimeline(shown) else emptyList()
    }
    Column(Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
            color = driveColors().elevated,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, driveColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(DesignTokens.SpaceLgDp.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold, color = driveColors().text)
                Spacer(Modifier.height(4.dp))
                Text("${shown.size} ${strings.files}" +
                    if (grouped) " · search year, month or place (2024, January 2024, Chattogram)" else "",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        if (grouped && files.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
                color = driveColors().elevated,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(label = "All years", selected = yearFilter == null) {
                        yearFilter = null; monthFilter = null
                    }
                    years.forEach { year ->
                        FilterChip(label = year.toString(), selected = yearFilter == year) {
                            yearFilter = if (yearFilter == year) null else year
                            monthFilter = null
                        }
                    }
                }
            }
            if (yearFilter != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
                    color = driveColors().elevated,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, driveColors().cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(label = "All months", selected = monthFilter == null) {
                            monthFilter = null
                        }
                        MONTH_LABELS_EN.forEachIndexed { index, name ->
                            FilterChip(label = name.take(3),
                                selected = monthFilter == index + 1) {
                                monthFilter = if (monthFilter == index + 1) null else index + 1
                            }
                        }
                    }
                }
            }
            if (places.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
                    color = driveColors().elevated,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, driveColors().cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(label = "All places", selected = placeFilter == null) {
                            placeFilter = null
                        }
                        places.forEach { (place, count) ->
                            FilterChip(label = "$place ($count)",
                                selected = placeFilter == place) {
                                placeFilter = if (placeFilter == place) null else place
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            loading && files.isEmpty() -> SkeletonRows()
            shown.isEmpty() -> EmptyState(
                R.drawable.ic_folder,
                if (query.isNotBlank()) "No results for \"$query\"." else emptyMessage,
                art = EmptyArt.Folder,
            )
            grouped -> LazyColumn(
                state = DriveListStates.media,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (memories.isNotEmpty() && yearFilter == null &&
                    monthFilter == null && placeFilter == null) {
                    item(key = "memories") {
                        Surface(
                            shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
                            color = driveColors().elevated,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, driveColors().cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Memories — on this day",
                                    fontWeight = FontWeight.Bold, color = driveColors().text)
                                Text("${memories.size} from previous years",
                                    color = driveColors().subText,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    itemsIndexed(memories.take(5),
                        key = { _, it -> "mem-" + it.messageId }) { index, file ->
                        Box(Modifier.appearOnce("media-mem-${file.messageId}", index)) {
                            DriveFileRow(strings, file, onOpenFile, onFileAction,
                                onDeleteFile, onMoveFile, onRemoveDownload)
                        }
                    }
                }
                timeline.forEach { (header, group) ->
                    item(key = "h-$header") {
                        Text(header, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = driveColors().text,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                    itemsIndexed(group,
                        key = { _, it -> it.messageId }, contentType = { _, _ -> "file" }) { index, file ->
                        Box(Modifier.appearOnce("media-file-${file.messageId}", index)) {
                            DriveFileRow(strings, file, onOpenFile, onFileAction,
                                onDeleteFile, onMoveFile, onRemoveDownload)
                        }
                    }
                }
            }
            else -> LazyColumn(
                state = if (title == "Starred") DriveListStates.starred
                    else DriveListStates.recent,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                itemsIndexed(shown,
                    key = { _, it -> it.messageId }, contentType = { _, _ -> "file" }) { index, file ->
                    Box(Modifier.appearOnce("$title-file-${file.messageId}", index)) {
                        DriveFileRow(strings, file, onOpenFile, onFileAction,
                            onDeleteFile, onMoveFile, onRemoveDownload)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val chipColor by animateColorAsState(
        if (selected) accentColor() else driveColors().chip,
        tween(DesignTokens.MotionMs), label = "chipColor")
    val chipText by animateColorAsState(
        if (selected) onAccentColor() else driveColors().text,
        tween(DesignTokens.MotionMs), label = "chipText")
    Surface(
        shape = RoundedCornerShape(50),
        color = chipColor,
        modifier = Modifier.heightIn(min = DesignTokens.ButtonHeightDp.dp)
            .pressScale(0.94f).clickable(onClick = onClick),
    ) {
        Text(label, color = chipText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

/** Collects transfer progress in isolation so frequent progress updates do
 *  not recompose the whole Drive screen / file lists. */
@Composable
private fun TransferBanner(
    viewModel: TelegramAuthViewModel,
    enabled: Boolean = true,
) {
    val transfer by viewModel.transfer.collectAsState()
    val backupRunning by viewModel.backupRunning.collectAsState()
    val backupStopping by viewModel.backupStopping.collectAsState()
    val motionOn = motionEnabled()
    // Keep the last transfer so the exit animation still has content.
    var lastActive by remember { mutableStateOf(transfer) }
    SideEffect { if (transfer != null) lastActive = transfer }
    AnimatedVisibility(
        visible = enabled && transfer != null,
        // In-flow expand only. A slide drew the banner over the screen
        // below and left it covering titles after a tab switch.
        enter = if (motionOn) expandVertically(tween(180)) + fadeIn(tween(160))
        else EnterTransition.None,
        exit = if (motionOn) shrinkVertically(tween(160)) + fadeOut(tween(140))
        else ExitTransition.None,
        modifier = Modifier.fillMaxWidth().clipToBounds(),
    ) {
    (transfer ?: lastActive)?.let { active ->
        // In-flow compact strip: takes layout space above the list and
        // never overlays file names. Pause/Cancel stay available.
        Column(Modifier.fillMaxWidth()
            .then(if (enabled && transfer != null) Modifier
                else Modifier.blockTouches())) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = driveColors().surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(if (active.isUpload) R.drawable.ic_upload
                                else R.drawable.ic_download),
                            null, tint = accentColor(), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${active.label} · ${active.fileName}",
                            color = driveColors().text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val fraction = active.fraction
                        if (fraction != null) {
                            Spacer(Modifier.width(8.dp))
                            Text("${(fraction * 100).toInt()}%",
                                color = accentColor(), fontWeight = FontWeight.SemiBold,
                                maxLines = 1)
                        }
                    }
                    if (backupRunning || active.isUpload) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (backupRunning) {
                                TextButton(onClick = viewModel::stopBackup,
                                    enabled = !backupStopping) {
                                    Text(if (backupStopping) "Stopping…" else "Stop",
                                        color = ErrorRed, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                val pausedNow by viewModel.uploadsPaused.collectAsState()
                                TextButton(onClick = {
                                    if (pausedNow) viewModel.resumeUploads()
                                    else viewModel.pauseUploads()
                                }) {
                                    Text(if (pausedNow) "Resume" else "Pause",
                                        fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = viewModel::cancelAllUploads) {
                                    Text("Cancel", color = ErrorRed,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    }
}

@Composable
private fun TransfersTab(
    strings: DriveStrings, viewModel: TelegramAuthViewModel,
    backupRunning: Boolean, backupProgress: String?,
    backupStopping: Boolean = false, onStopBackup: () -> Unit = {},
) {
    val transfer by viewModel.transfer.collectAsState()
    val history by viewModel.transferHistory.collectAsState()
    val jobs by viewModel.uploadJobs.collectAsState()
    val paused by viewModel.uploadsPaused.collectAsState()
    val systemPaused by viewModel.uploadsSystemPaused.collectAsState()
    TransfersContent(
        strings = strings,
        // Download card only when no upload job already shows it (dedupe).
        activeLabel = transfer?.takeIf {
            !it.isUpload || jobs.none { j -> j.state == UploadJobState.Uploading }
        }?.let { "${it.label}: ${it.fileName}" },
        activeFraction = transfer?.fraction,
        jobs = dedupeUploadJobs(jobs),
        paused = paused,
        systemPaused = systemPaused,
        onPause = viewModel::pauseUploads,
        onResume = viewModel::resumeUploads,
        onCancelJob = viewModel::cancelUpload,
        onRetryJob = viewModel::retryUpload,
        history = history.map { Triple(it.label, it.fileName, it.success to it.atEpochMillis) },
        backupRunning = backupRunning,
        backupProgress = backupProgress,
        backupStopping = backupStopping,
        onStopBackup = onStopBackup,
        onClearCompleted = viewModel::clearCompletedTransfers,
        onCancelAll = viewModel::cancelAllUploads,
    )
}

/**
 * Liquid-Glass surface: translucent layered gradient, specular top edge,
 * bright-to-faint border and soft shadow. (Layered brushes, not real blur.)
 */
@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = driveColors()
    val shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.cardFill,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = DesignTokens.ElevationCardDp.dp,
        content = content,
    )
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor =
        if (driveColors().light) Color(0xFFFDECEC) else Color(0xFF3A1420)),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(message, color = if (driveColors().light) Color(0xFFB4232E) else Color(0xFFFFD7DC),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss) {
                Icon(painterResource(R.drawable.ic_close), "Dismiss", tint = driveColors().text)
            }
        }
    }
}

@Composable
private fun NoticeBanner(message: String, onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor =
        if (driveColors().light) Color(0xFFE6F4EA) else Color(0xFF0C2B26)),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_check), null, tint = SuccessGreen,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, color = SuccessGreen,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss) {
                Icon(painterResource(R.drawable.ic_close), "Dismiss", tint = driveColors().text)
            }
        }
    }
}

@Composable
private fun TransferCard(label: String, fileName: String, fraction: Float?, isUpload: Boolean) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (isUpload) R.drawable.ic_upload else R.drawable.ic_download),
                    null, tint = accentColor(),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("$label…", color = driveColors().text, fontWeight = FontWeight.SemiBold)
                    Text(fileName, color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (fraction != null) {
                    Text("${(fraction * 100).toInt()}%", color = accentColor(),
                        fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (fraction != null) {
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(),
                    color = accentColor(), trackColor = driveColors().chip)
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accentColor(),
                    trackColor = driveColors().chip)
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, hint: String, onQuery: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(DesignTokens.RadiusSearchDp.dp),
        color = driveColors().surface,
        modifier = Modifier.fillMaxWidth().heightIn(min = DesignTokens.ButtonHeightDp.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, driveColors().cardBorder),
        shadowElevation = 0.dp,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_search), null,
                    tint = driveColors().subText, modifier = Modifier.size(20.dp))
            }
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                placeholder = { Text(hint, color = driveColors().subText) },
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(painterResource(R.drawable.ic_close), "Clear search", tint = driveColors().text)
                }
            }
        }
    }
}

@Composable
private fun SheetItem(iconRes: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = accentColor().copy(alpha = 0.18f),
            modifier = Modifier.size(42.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(painterResource(iconRes), null, tint = accentColor(),
                    modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun FolderNameDialog(
    title: String, label: String, confirm: String, cancel: String, initial: String,
    initialCategory: FolderCategory = FolderCategory.General,
    // Cover picker launcher is hoisted to DriveScreen (unconditional).
    // Registering it here, inside a conditionally-composed dialog, crashed
    // the app when New Folder was tapped after the activity was RESUMED.
    coverUri: Uri?,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit,
    onDismiss: () -> Unit, onConfirm: (String, Uri?, FolderCategory) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Text("Folder colour / category",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                // Two rows of three category chips with colour dot + glyph.
                FolderCategory.entries.chunked(3).forEach { rowCategories ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)) {
                        rowCategories.forEach { option ->
                            val selected = option == category
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected)
                                    folderCategoryColor(option).copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.pressScale(0.94f)
                                    .clickable { category = option },
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(folderCategoryIcon(option)), null,
                                        tint = if (selected) Color.White
                                            else folderCategoryColor(option),
                                        modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(option.name,
                                        color = if (selected) Color.White
                                            else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold
                                            else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
                Text("Cover picture overrides the folder icon.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onPickCover) {
                    Icon(painterResource(R.drawable.ic_image), null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (coverUri == null) "Choose cover picture (optional)" else "Cover picture chosen ✓")
                }
                if (coverUri != null) {
                    TextButton(onClick = onClearCover) { Text("Remove cover") }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), coverUri, category) },
                enabled = name.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancel) } },
    )
}

@Composable
private fun rememberCoverBitmap(folder: DriveFolder): Bitmap? {
    val path = folder.coverPath ?: return null
    val bitmap by produceState<Bitmap?>(ThumbnailCache.get("cover:$path"), path) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
                    BitmapFactory.decodeFile(
                        path, BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                }.getOrNull()
                    ?.also { ThumbnailCache.put("cover:$path", it) }
            }
        }
    }
    return bitmap
}

@Composable
private fun MoveTargetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_folder), null, tint = Color(0xFFFFC95C))
        Spacer(Modifier.width(12.dp))
        Text(label, modifier = Modifier.weight(1f))
        if (selected) Icon(painterResource(R.drawable.ic_check), null, tint = AccentCyan)
    }
}

private fun candidateSummary(candidate: StorageChannelCandidate): String {
    val activity = if (candidate.lastMessageEpochSeconds > 0)
        "Last activity: ${formatDate(candidate.lastMessageEpochSeconds)}"
    else "No messages yet"
    val files = when {
        candidate.documentCountEstimate < 0 -> "file count unknown"
        candidate.documentCountEstimate == 0 -> "0 files"
        candidate.documentCountCapped ->
            "at least ${candidate.documentCountEstimate} files"
        else -> "${candidate.documentCountEstimate} files"
    }
    return "$activity · $files"
}

@Composable
private fun SetupContent(
    setup: StorageSetupState, strings: DriveStrings,
    viewModel: TelegramAuthViewModel, onCreate: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(DriveListStates.tools)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Icon(painterResource(R.drawable.ic_cloud), null, tint = AccentCyan,
                    modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(12.dp))
                Text(strings.setupTitle, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = driveColors().text)
                Spacer(Modifier.height(8.dp))
                when (setup) {
                    is StorageSetupState.NotChecked, is StorageSetupState.Searching ->
                        LoadingRow(strings.searching)
                    is StorageSetupState.Creating ->
                        LoadingRow("Creating private storage channel…")
                    is StorageSetupState.NoneFound -> {
                        Text(strings.noneFound, color = driveColors().subText)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onCreate, modifier = Modifier.pressScale(0.98f).fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor())) {
                            Text(strings.createChannel, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = viewModel::searchStorageCandidates,
                            modifier = Modifier.fillMaxWidth()) { Text(strings.retry) }
                    }
                    is StorageSetupState.NeedsChoice -> {
                        Text(
                            if (setup.candidates.size == 1)
                                "Found one private storage channel. Use it for TG Drive?"
                            else "Found ${setup.candidates.size} private storage channels. " +
                                "Choose which one TG Drive should use. Nothing will be merged or deleted.",
                            color = driveColors().subText,
                        )
                        Spacer(Modifier.height(14.dp))
                        setup.candidates.forEach { candidate ->
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(candidate.title, fontWeight = FontWeight.SemiBold, color = driveColors().text)
                                    Text(
                                        if (candidate.lastMessageEpochSeconds > 0)
                                            "Last activity: ${formatDate(candidate.lastMessageEpochSeconds)}"
                                        else "No messages yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AccentCyan,
                                    )
                                    Text("Channel ID: ${candidate.chatId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = driveColors().subText)
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { viewModel.useStorageCandidateAsChannel(candidate) },
                                        modifier = Modifier.fillMaxWidth()) { Text(strings.useChannel) }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        OutlinedButton(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                            Text(strings.createChannel)
                        }
                    }
                    is StorageSetupState.Failed -> {
                        Text(setup.message, color = driveColors().subText)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = viewModel::searchStorageCandidates,
                            modifier = Modifier.fillMaxWidth()) { Text(strings.retry) }
                    }
                    is StorageSetupState.Ready -> LoadingRow(strings.loadingFiles)
                }
            }
        }
    }
}

@Composable
private fun LoadingRow(message: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = AccentCyan, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(message, color = driveColors().subText)
    }
}

enum class EmptyArt { Folder, Cloud, Trash, Share, Transfers, Sync }

/** Original Canvas illustration for empty states (no copied assets). */
@Composable
private fun EmptyArtwork(art: EmptyArt) {
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(120.dp).background(Brush.radialGradient(listOf(
            accentColor().copy(alpha = 0.30f), Color.Transparent)), CircleShape))
        Canvas(Modifier.size(104.dp)) {
            val w = size.width; val h = size.height
            when (art) {
                EmptyArt.Folder, EmptyArt.Share -> {
                    val back = Path().apply {
                        moveTo(w*0.10f,h*0.82f); lineTo(w*0.10f,h*0.30f)
                        quadraticTo(w*0.10f,h*0.20f,w*0.20f,h*0.20f)
                        lineTo(w*0.42f,h*0.20f); lineTo(w*0.52f,h*0.32f)
                        lineTo(w*0.84f,h*0.32f)
                        quadraticTo(w*0.92f,h*0.32f,w*0.92f,h*0.42f)
                        lineTo(w*0.92f,h*0.82f); close()
                    }
                    drawPath(back, Color(0xFF2E7CF6).copy(alpha = 0.55f))
                    val front = Path().apply {
                        moveTo(w*0.08f,h*0.84f); lineTo(w*0.15f,h*0.42f)
                        quadraticTo(w*0.16f,h*0.34f,w*0.25f,h*0.34f)
                        lineTo(w*0.88f,h*0.34f)
                        quadraticTo(w*0.96f,h*0.34f,w*0.95f,h*0.44f)
                        lineTo(w*0.92f,h*0.84f)
                        quadraticTo(w*0.92f,h*0.90f,w*0.84f,h*0.90f)
                        lineTo(w*0.16f,h*0.90f)
                        quadraticTo(w*0.08f,h*0.90f,w*0.08f,h*0.84f); close()
                    }
                    drawPath(front, Brush.verticalGradient(
                        listOf(Color(0xFF57B6FF), Color(0xFF1B6FE0))))
                    drawLine(Color.White.copy(alpha=0.6f),
                        Offset(w*0.20f,h*0.355f), Offset(w*0.90f,h*0.355f),
                        strokeWidth = h*0.02f)
                    if (art == EmptyArt.Share) {
                        drawCircle(Color(0xFF7C5CFF), radius = w*0.17f,
                            center = Offset(w*0.80f, h*0.78f))
                        drawCircle(Color.White, radius = w*0.17f,
                            center = Offset(w*0.80f, h*0.78f),
                            style = Stroke(width = w*0.02f))
                    }
                }
                EmptyArt.Cloud, EmptyArt.Transfers, EmptyArt.Sync -> {
                    val cloud = Path().apply {
                        moveTo(w*0.24f,h*0.78f)
                        cubicTo(w*0.06f,h*0.78f,w*0.06f,h*0.50f,w*0.26f,h*0.47f)
                        cubicTo(w*0.33f,h*0.28f,w*0.55f,h*0.20f,w*0.68f,h*0.30f)
                        cubicTo(w*0.84f,h*0.26f,w*0.96f,h*0.40f,w*0.94f,h*0.56f)
                        cubicTo(w*1.0f,h*0.66f,w*0.94f,h*0.78f,w*0.80f,h*0.78f)
                        close()
                    }
                    drawPath(cloud, Brush.verticalGradient(
                        listOf(Color.White.copy(alpha=0.95f), Color(0xFF9CC8FF))))
                    val arrow = Path().apply {
                        moveTo(w*0.50f,h*0.78f); lineTo(w*0.50f,h*0.52f)
                        moveTo(w*0.38f,h*0.62f); lineTo(w*0.50f,h*0.48f); lineTo(w*0.62f,h*0.62f)
                    }
                    drawPath(arrow, Color(0xFF1B6FE0),
                        style = Stroke(width = w*0.055f))
                }
                EmptyArt.Trash -> {
                    val bin = Path().apply {
                        moveTo(w*0.24f,h*0.34f); lineTo(w*0.76f,h*0.34f)
                        lineTo(w*0.70f,h*0.86f)
                        quadraticTo(w*0.69f,h*0.92f,w*0.62f,h*0.92f)
                        lineTo(w*0.38f,h*0.92f)
                        quadraticTo(w*0.31f,h*0.92f,w*0.30f,h*0.86f); close()
                    }
                    drawPath(bin, Brush.verticalGradient(
                        listOf(Color(0xFFB9A7FF), Color(0xFF6D5DF0))))
                    drawLine(Color(0xFF8B7CFF), Offset(w*0.18f,h*0.30f),
                        Offset(w*0.82f,h*0.30f), strokeWidth = h*0.05f)
                    drawLine(Color.White.copy(alpha=0.75f), Offset(w*0.42f,h*0.44f),
                        Offset(w*0.44f,h*0.80f), strokeWidth = w*0.035f)
                    drawLine(Color.White.copy(alpha=0.75f), Offset(w*0.58f,h*0.44f),
                        Offset(w*0.56f,h*0.80f), strokeWidth = w*0.035f)
                }
            }
        }
        if (art == EmptyArt.Share) {
            Icon(painterResource(R.drawable.ic_share), null, tint = Color.White,
                modifier = Modifier.size(26.dp).offset(x = 31.dp, y = 29.dp))
        }
        if (art == EmptyArt.Sync) {
            Icon(painterResource(R.drawable.ic_refresh), null, tint = accentColor(),
                modifier = Modifier.size(30.dp).offset(y = 10.dp))
        }
    }
}

@Composable
private fun EmptyState(iconRes: Int, message: String, art: EmptyArt = EmptyArt.Folder) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyArtwork(art)
        Spacer(Modifier.height(14.dp))
        Text(message, color = driveColors().subText,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun SkeletonRows() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(driveColors().chip))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Box(Modifier.fillMaxWidth(0.6f).height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(driveColors().chip))
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(0.35f).height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(driveColors().chip))
                    }
                }
            }
        }
    }
}

@Composable
private fun FileMenu(
    strings: DriveStrings, file: DriveFile,
    onAction: (DriveFile, DownloadAction) -> Unit,
    onDelete: (DriveFile) -> Unit, onMove: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val starred = LocalStarred.current
    val toggleStar = LocalToggleStar.current
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), "More actions",
                tint = driveColors().subText)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(strings.open) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_file), null) },
                onClick = { expanded = false; onAction(file, DownloadAction.Open) },
            )
            DropdownMenuItem(
                text = { Text(strings.download) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_download), null) },
                onClick = { expanded = false; onAction(file, DownloadAction.DownloadOnly) },
            )
            DropdownMenuItem(
                text = { Text(strings.share) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_share), null) },
                onClick = { expanded = false; onAction(file, DownloadAction.Share) },
            )
            DropdownMenuItem(
                text = { Text(if (file.messageId in starred) "Unstar" else "Star") },
                leadingIcon = {
                    Icon(
                        painterResource(
                            if (file.messageId in starred) R.drawable.ic_star
                            else R.drawable.ic_star_border),
                        null, tint = Color(0xFFF5B921),
                    )
                },
                onClick = { expanded = false; toggleStar(file) },
            )
            DropdownMenuItem(
                text = { Text(strings.moveTo) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_move), null) },
                onClick = { expanded = false; onMove(file) },
            )
            if (file.isDownloaded && file.canDeleteLocal) {
                DropdownMenuItem(
                    text = { Text("Remove download") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_close), null) },
                    onClick = { expanded = false; onRemoveDownload(file) },
                )
            }
            DropdownMenuItem(
                text = { Text(strings.delete, color = ErrorRed) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null, tint = ErrorRed) },
                onClick = { expanded = false; onDelete(file) },
            )
        }
    }
}

@Composable
private fun FileThumb(
    file: DriveFile,
    thumbSize: androidx.compose.ui.unit.Dp,
    wide: Boolean = false,
) {
    val kind = classifyFile(file.name, file.mimeType)
    // Downloaded ciphertext must never be fed to image/video thumbnailers.
    val thumbnail = if (file.encrypted) null else rememberThumbnail(file)
    if (thumbnail != null) {
        Box(
            (if (wide) Modifier.fillMaxWidth().height(thumbSize)
            else Modifier.size(thumbSize))
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color.White.copy(alpha = 0.18f),
                    RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(thumbnail.asImageBitmap(), file.name,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (kind == FileKind.Video) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_play), "Video",
                        tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        return
    }
    // Colourful document badge like the reference (PDF red, DOC blue, XLS green…).
    val color = fileBadgeColor(file)
    Box(
        if (wide) Modifier.fillMaxWidth().height(thumbSize)
        else Modifier.size(thumbSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(width = thumbSize * 0.78f, height = thumbSize)
                .clip(RoundedCornerShape(9.dp))
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
        ) {
            // folded corner
            Canvas(Modifier.fillMaxSize()) {
                val badgeW = size.width; val badgeH = size.height
                val fold = Path().apply {
                    moveTo(badgeW * 0.72f, 0f)
                    lineTo(badgeW, badgeH * 0.20f)
                    lineTo(badgeW * 0.72f, badgeH * 0.20f)
                    close()
                }
                drawPath(fold, Color.White.copy(alpha = 0.45f))
            }
            Column(
                Modifier.fillMaxSize().padding(top = thumbSize * 0.12f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(painterResource(kindIcon(kind)), null,
                    tint = Color.White,
                    modifier = Modifier.size(thumbSize * 0.34f))
                Text(fileBadgeLabel(file.name, file.mimeType), color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Taken date + place suffix when metadata is known. */
private fun takenPlaceSuffix(file: DriveFile): String {
    val taken = fileTakenDate(file)
    val place = filePlace(file)
    if (taken.source == TakenDateSource.Upload && place == null) return ""
    val d = java.time.Instant.ofEpochMilli(taken.millis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return " · ${d.dayOfMonth} ${MONTH_LABELS_EN[d.monthValue - 1].take(3)} ${d.year}" +
        (place?.let { " · $it" } ?: "")
}

@Composable
private fun DriveFileRow(
    strings: DriveStrings, file: DriveFile,
    onOpen: (DriveFile) -> Unit,
    onAction: (DriveFile, DownloadAction) -> Unit,
    onDelete: (DriveFile) -> Unit, onMove: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
) {
    val selected = file.messageId in LocalSelectedIds.current
    val toggleSelect = LocalToggleSelect.current
    val selectionMode = LocalSelectedIds.current.isNotEmpty()
    val onPhone = file.messageId in LocalDownloadedIds.current || file.isDownloaded
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.RadiusRowDp.dp))
            .background(driveColors().surface)
            .border(
                1.dp,
                if (selected) accentColor() else driveColors().cardBorder,
                RoundedCornerShape(DesignTokens.RadiusRowDp.dp),
            )
            .combinedClickable(
                onClick = { if (selectionMode) toggleSelect(file) else onOpen(file) },
                onLongClick = { toggleSelect(file) },
            )
            .padding(start = 8.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(painterResource(R.drawable.ic_check), "Selected",
                tint = accentColor(), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        FileThumb(file, DRIVE_FILE_THUMB_DP.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                fileNameForUi(file.name),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = driveColors().text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val videoInfo = rememberVideoInfo(file)
            val subtitle = remember(file, videoInfo) {
                "${formatFileSize(file.sizeBytes)} · ${formatDate(file.dateEpochSeconds)}" +
                    takenPlaceSuffix(file) +
                    (videoInfo?.let {
                        " · ${formatDuration(it.durationMs)}" +
                            if (it.width > 0) " · ${it.width}×${it.height}" else ""
                    } ?: "")
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = driveColors().subText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (file.encrypted) {
                    Spacer(Modifier.width(6.dp))
                    Icon(painterResource(R.drawable.ic_lock), "Encrypted",
                        tint = AccentCyan, modifier = Modifier.size(14.dp))
                }
                if (file.messageId in LocalStarred.current) {
                    Spacer(Modifier.width(6.dp))
                    Icon(painterResource(R.drawable.ic_star), "Starred",
                        tint = Color(0xFFF5B921), modifier = Modifier.size(14.dp))
                }
                if (onPhone) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "On phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
            }
        }
        FileMenu(strings, file, onAction, onDelete, onMove, onRemoveDownload)
    }
}

@Composable
private fun DriveFileGridCard(
    strings: DriveStrings, file: DriveFile,
    onOpen: (DriveFile) -> Unit,
    onAction: (DriveFile, DownloadAction) -> Unit,
    onDelete: (DriveFile) -> Unit, onMove: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
) {
    val selected = file.messageId in LocalSelectedIds.current
    val toggleSelect = LocalToggleSelect.current
    val selectionMode = LocalSelectedIds.current.isNotEmpty()
    GlassCard(Modifier.fillMaxWidth().then(
        if (selected) Modifier.border(2.dp, accentColor(), RoundedCornerShape(DesignTokens.RadiusCardDp.dp))
        else Modifier)) {
        Column(Modifier.combinedClickable(
            onClick = { if (selectionMode) toggleSelect(file) else onOpen(file) },
            onLongClick = { toggleSelect(file) },
        ).padding(12.dp)) {
            Box {
                FileThumb(file, 110.dp, wide = true)
                if (selected) {
                    Icon(painterResource(R.drawable.ic_check), "Selected",
                        tint = accentColor(),
                        modifier = Modifier.align(Alignment.TopStart).size(24.dp))
                }
                if (file.messageId in LocalDownloadedIds.current) {
                    Text("✓ On phone", color = SuccessGreen,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .background(Color.Black.copy(alpha = 0.55f),
                                RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(fileNameForUi(file.name), style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium, color = driveColors().text,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        formatFileSize(file.sizeBytes) +
                            if (file.messageId in LocalDownloadedIds.current)
                                " · On phone" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = driveColors().subText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
                FileMenu(strings, file, onAction, onDelete, onMove, onRemoveDownload)
            }
        }
    }
}

@Composable
private fun FolderRow(
    strings: DriveStrings, folder: DriveFolder, count: Int,
    onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit,
    onChangeCover: (DriveFolder) -> Unit = {}, onRemoveCover: (DriveFolder) -> Unit = {},
    sizeBytes: Long = 0L,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = driveColors().surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, driveColors().cardBorder),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen)
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolderTile(folder, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(folder.name, style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium, color = driveColors().text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "$count ${strings.items} · ${formatFileSize(sizeBytes)}" +
                        (if (folder.id in LocalPinnedIds.current) " · Pinned" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = driveColors().subText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), "Folder actions",
                        tint = driveColors().subText)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text(strings.open) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_folder), null) },
                        onClick = { expanded = false; onOpen() },
                    )
                    DropdownMenuItem(
                        text = { Text(strings.rename) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null) },
                        onClick = { expanded = false; onRename() },
                    )
                    val pinnedIds = LocalPinnedIds.current
                    val togglePin = LocalTogglePin.current
                    DropdownMenuItem(
                        text = { Text(if (folder.id in pinnedIds)
                            "Unpin from Home" else "Pin to Home") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_star), null) },
                        onClick = { expanded = false; togglePin(folder.id) },
                    )
                    DropdownMenuItem(
                        text = { Text("Change cover picture") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_image), null) },
                        onClick = { expanded = false; onChangeCover(folder) },
                    )
                    if (folder.coverPath != null) {
                        DropdownMenuItem(
                            text = { Text("Remove cover") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_close), null) },
                            onClick = { expanded = false; onRemoveCover(folder) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(strings.delete, color = ErrorRed) },
                        leadingIcon = {
                            Icon(painterResource(R.drawable.ic_delete), null, tint = ErrorRed)
                        },
                        onClick = { expanded = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderGridCard(
    strings: DriveStrings, folder: DriveFolder, count: Int,
    onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit,
    onChangeCover: (DriveFolder) -> Unit = {}, onRemoveCover: (DriveFolder) -> Unit = {},
    sizeBytes: Long = 0L,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = driveColors().surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, driveColors().cardBorder),
    ) {
        Column(Modifier.clickable(onClick = onOpen).padding(12.dp)) {
            val cover = rememberCoverBitmap(folder)
            Box(
                Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(14.dp))
                    .background(folderCategoryColor(folder.category).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(cover.asImageBitmap(), folder.name,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                            ),
                        ),
                    )
                } else {
                    FolderIcon(folder, 72.dp)
                }
                var expanded by remember { mutableStateOf(false) }
                Box(Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { expanded = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), "Folder actions",
                            tint = if (cover != null) Color.White else driveColors().subText)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text(strings.rename) },
                            onClick = { expanded = false; onRename() })
                        val pinnedIds = LocalPinnedIds.current
                        val togglePin = LocalTogglePin.current
                        DropdownMenuItem(
                            text = { Text(if (folder.id in pinnedIds)
                                "Unpin from Home" else "Pin to Home") },
                            onClick = { expanded = false; togglePin(folder.id) })
                        DropdownMenuItem(text = { Text("Change cover picture") },
                            onClick = { expanded = false; onChangeCover(folder) })
                        if (folder.coverPath != null) {
                            DropdownMenuItem(text = { Text("Remove cover") },
                                onClick = { expanded = false; onRemoveCover(folder) })
                        }
                        DropdownMenuItem(text = { Text(strings.delete, color = ErrorRed) },
                            onClick = { expanded = false; onDelete() })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(folder.name, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, color = driveColors().text,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$count ${strings.items} · ${formatFileSize(sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = driveColors().subText,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HomeContent(
    strings: DriveStrings, files: List<DriveFile>, loading: Boolean,
    folderState: com.rafi.teledrivenext.drive.FolderState, query: String,
    storageTitle: String, backupLabel: String, cacheSizeBytes: Long,
    activeChannel: StorageChannel? = null,
    onOpenBackup: () -> Unit, onOpenStorage: () -> Unit,
    onOpenCategory: (DriveCategory) -> Unit, onOpenFolder: (String) -> Unit,
    onOpenFile: (DriveFile) -> Unit,
    onFileAction: (DriveFile, DownloadAction) -> Unit,
    onDeleteFile: (DriveFile) -> Unit, onMoveFile: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
    onChangeCover: (DriveFolder) -> Unit, onRemoveCover: (DriveFolder) -> Unit,
    onRenameFolder: (DriveFolder) -> Unit, onDeleteFolder: (DriveFolder) -> Unit,
    sort: DriveSort, gridView: Boolean,
    onSort: (DriveSort) -> Unit, onGridView: (Boolean) -> Unit,
    onUpload: () -> Unit, onNewFolder: () -> Unit, onOpenVideos: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenPhotos: () -> Unit = {}, onSeeAllFolders: () -> Unit = {},
    onOpenStarred: () -> Unit = {}, onOpenCloudVideos: () -> Unit = {},
    onOpenRecent: () -> Unit = {},
) {
    val searching = query.isNotBlank()
    // Drive-style Home shows a short recent strip from real channel dates.
    // Full history stays in Recent. Search still lists every match.
    val recentHome = remember(files) { recentFiles(files, 6) }
    val shownFiles = remember(files, query, sort) {
        if (searching) sortDriveFiles(filterDriveFiles(files, query), sort)
        else emptyList()
    }
    val shownFolders = remember(folderState, query) {
        if (searching) folderState.filterFolders(query)
        else folderState.folders.sortedBy { it.name.lowercase() }
    }
    val folderCounts = remember(files, folderState) {
        files.groupingBy { folderState.assignments[it.messageId] }.eachCount()
    }
    val folderSizes = remember(files, folderState) {
        files.groupBy { folderState.assignments[it.messageId] }
            .mapValues { (_, group) -> group.sumOf { it.sizeBytes } }
    }
    val pinnedFolders = remember(folderState) {
        folderState.folders.filter { it.id in folderState.pinnedFolderIds }
            .sortedBy { it.name.lowercase() }
    }
    val breakdown = remember(files) { storageBreakdown(files) }
    val totalBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val breakdownColors = listOf(
        Color(0xFF2E9BFF), Color(0xFF8B5CF6), Color(0xFFFF4757),
        Color(0xFFA855F7), Color(0xFF7C8DA6),
    )
    LazyColumn(
        state = DriveListStates.home,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!searching) {
            item(key = "storage-card") {
                // Real totals only. Telegram has no fixed quota, so this
                // card never invents a percentage or remaining space.
                val storageText = driveColors().text
                val storageSub = driveColors().subText
                Surface(
                    shape = RoundedCornerShape(DesignTokens.RadiusStorageDp.dp),
                    color = driveColors().elevated,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, driveColors().cardBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth().appearOnce("home-storage", 0)
                        .pressScale(0.99f).clickable(onClick = onOpenStorage),
                ) {
                    Column(Modifier.padding(DesignTokens.SpaceXlDp.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Cloud Storage", color = storageSub,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f))
                            Box(Modifier.size(8.dp).clip(CircleShape)
                                .background(SuccessGreen))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.storageReady, color = storageSub,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (loading && files.isEmpty()) "Loading…"
                            else formatFileSize(totalBytes),
                            color = storageText,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${files.size} ${strings.files} · " +
                                "${folderState.folders.size} folders · " +
                                (activeChannel?.displayName ?: storageTitle),
                            color = storageSub,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(16.dp))
                        if (files.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(driveColors().chip))
                        } else {
                            Row(Modifier.fillMaxWidth().height(8.dp)
                                .clip(RoundedCornerShape(50))) {
                                breakdown.forEachIndexed { index, usage ->
                                    if (usage.fraction > 0f) {
                                        Box(Modifier.weight(usage.fraction)
                                            .fillMaxSize()
                                            .background(breakdownColors[index]))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        breakdown.take(4).chunked(2).forEachIndexed { rowIndex, rowItems ->
                            if (rowIndex > 0) Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEachIndexed { colIndex, usage ->
                                    val index = rowIndex * 2 + colIndex
                                    Row(Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(8.dp).clip(CircleShape)
                                            .background(breakdownColors[index]))
                                        Spacer(Modifier.width(6.dp))
                                        Text(usage.label, color = storageSub,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false))
                                        Spacer(Modifier.width(6.dp))
                                        Text(formatFileSize(usage.bytes),
                                            color = storageText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1)
                                    }
                                    if (colIndex == 0 && rowItems.size > 1)
                                        Spacer(Modifier.width(16.dp))
                                }
                            }
                        }
                        if (files.size >= 5000) {
                            Spacer(Modifier.height(6.dp))
                            Text("Showing the first 5,000 files.",
                                color = storageSub,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = driveColors().cardBorder)
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_upload), null,
                                tint = accentColor(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("${strings.autoBackup}: $backupLabel",
                                color = storageText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item(key = "quick-chips") {
                // Four MEGA-style chips fill the row: Favourites / Videos /
                // Offline / Recent. Equal weights leave no empty gap.
                val chipActions = listOf(
                    onOpenStarred, onOpenCloudVideos, onOpenDownloads, onOpenRecent,
                )
                val chipIcons = listOf(
                    R.drawable.ic_star, R.drawable.ic_video,
                    R.drawable.ic_download, R.drawable.ic_recent,
                )
                Surface(
                    shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
                    color = driveColors().elevated,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, driveColors().cardBorder),
                    modifier = Modifier.fillMaxWidth()
                        .appearOnce("home-quick-chips", 1),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HOME_QUICK_CHIP_LABELS.forEachIndexed { index, label ->
                            Surface(shape = RoundedCornerShape(50),
                                color = driveColors().chip,
                                modifier = Modifier.weight(1f)
                                    .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                                    .pressScale(0.94f)
                                    .clickable(onClick = chipActions[index])) {
                                Column(
                                    Modifier.fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(painterResource(chipIcons[index]), label,
                                        tint = accentColor(),
                                        modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.height(2.dp))
                                    Text(label, color = driveColors().text,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "quick-actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                        .appearOnce("home-quick-actions", 2)) {
                    listOf(
                        Triple(R.drawable.ic_video, "Videos", onOpenVideos),
                        Triple(R.drawable.ic_image, "Photos", onOpenPhotos),
                        Triple(R.drawable.ic_folder, strings.newFolder, onNewFolder),
                    ).forEach { (icon, label, action) ->
                        GlassCard(Modifier.weight(1f).pressScale(0.95f)
                            .clickable(onClick = action)) {
                            Column(Modifier.padding(vertical = 14.dp, horizontal = 4.dp)
                                .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                                        .background(accentColor().copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(painterResource(icon), label, tint = accentColor(),
                                        modifier = Modifier.size(25.dp))
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(label, color = driveColors().text,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (folderState.pinnedFolderIds.isNotEmpty()) {
                item(key = "pinned-header") {
                    Text("Pinned folders",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = driveColors().text,
                        modifier = Modifier.padding(top = 4.dp))
                }
                itemsIndexed(
                    pinnedFolders,
                    key = { _, it -> "pinned-${it.id}" },
                ) { index, folder ->
                    Box(Modifier.appearOnce("home-pinned-${folder.id}", index + 3)) {
                        FolderRow(strings, folder,
                            folderCounts[folder.id] ?: 0,
                            onOpen = { onOpenFolder(folder.id) },
                            onRename = { onRenameFolder(folder) },
                            onDelete = { onDeleteFolder(folder) },
                            onChangeCover = onChangeCover,
                            onRemoveCover = onRemoveCover,
                            sizeBytes = folderSizes[folder.id] ?: 0L)
                    }
                }
            }
            if (recentHome.isNotEmpty()) {
                item(key = "recent-header") {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)) {
                        Text("Recent", style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold, color = driveColors().text,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenRecent) {
                            Text("See all ›", color = accentColor(),
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                itemsIndexed(recentHome,
                    key = { _, it -> "home-recent-${it.messageId}" },
                    contentType = { _, _ -> "file" }) { _, file ->
                    DriveFileRow(strings, file, onOpenFile, onFileAction,
                        onDeleteFile, onMoveFile, onRemoveDownload)
                }
            }
            item(key = "my-drive-header") {
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)) {
                    Text("Folders", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold, color = driveColors().text,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onSeeAllFolders) {
                        Text("See all ›", color = accentColor(),
                            fontWeight = FontWeight.Bold)
                    }
                    var sortMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(painterResource(R.drawable.ic_sort), strings.sortBy,
                                tint = driveColors().text)
                        }
                        DropdownMenu(expanded = sortMenu,
                            onDismissRequest = { sortMenu = false }) {
                            listOf(
                                DriveSort.Name to "Name",
                                DriveSort.DateNewest to "Date (newest)",
                                DriveSort.DateOldest to "Date (oldest)",
                                DriveSort.SizeLargest to "Size (largest)",
                                DriveSort.SizeSmallest to "Size (smallest)",
                        DriveSort.TakenNewest to "Taken date (newest)",
                            ).forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    trailingIcon = if (sort == value) {
                                        { Icon(painterResource(R.drawable.ic_check), null,
                                            tint = accentColor()) }
                                    } else null,
                                    onClick = { onSort(value); sortMenu = false },
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onGridView(!gridView) }) {
                        Icon(painterResource(
                            if (gridView) R.drawable.ic_list else R.drawable.ic_grid),
                            if (gridView) "List view" else "Grid view", tint = driveColors().text)
                    }
                }
            }
        }
        if (loading && files.isEmpty()) {
            item(key = "skeleton") { SkeletonRows() }
        } else if (shownFolders.isEmpty() && (!searching || shownFiles.isEmpty())) {
            item(key = "empty") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(
                        R.drawable.ic_folder,
                        if (searching) "No results for \"$query\"."
                        else if (files.isEmpty())
                            "Your Drive is empty. Upload files or create a folder to get started."
                        else "No folders yet. Create a folder, or open Files to see everything.",
                        art = EmptyArt.Folder,
                    )
                    if (!searching) {
                        Button(onClick = onUpload,
                            modifier = Modifier.pressScale(),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor())) {
                            Icon(painterResource(R.drawable.ic_upload), null,
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Upload files", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            if (gridView && !searching) {
                itemsIndexed(shownFolders.chunked(2),
                    key = { _, row -> row.joinToString { it.id } }) { index, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier) {
                        row.forEachIndexed { col, folder ->
                            Box(Modifier.weight(1f).appearOnce("home-folder-${folder.id}",
                                    index * 2 + col + 3)) {
                                FolderGridCard(strings, folder,
                                    folderCounts[folder.id] ?: 0,
                                    onOpen = { onOpenFolder(folder.id) },
                                    onRename = { onRenameFolder(folder) },
                                    onDelete = { onDeleteFolder(folder) },
                                    onChangeCover = onChangeCover,
                                    onRemoveCover = onRemoveCover,
                                    sizeBytes = folderSizes[folder.id] ?: 0L)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                itemsIndexed(shownFolders,
                    key = { _, it -> "folder-${it.id}" }, contentType = { _, _ -> "folder" }) { index, folder ->
                    Box(Modifier.appearOnce("home-folder-${folder.id}", index + 3)) {
                        FolderRow(strings, folder,
                            folderCounts[folder.id] ?: 0,
                            onOpen = { onOpenFolder(folder.id) },
                            onRename = { onRenameFolder(folder) },
                            onDelete = { onDeleteFolder(folder) },
                            onChangeCover = onChangeCover,
                            onRemoveCover = onRemoveCover,
                            sizeBytes = folderSizes[folder.id] ?: 0L)
                    }
                }
            }
            if (gridView && !searching) {
                itemsIndexed(shownFiles.chunked(2),
                    key = { _, row ->
                        row.joinToString { it.messageId.toString() }
                    }) { index, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier) {
                        row.forEachIndexed { col, file ->
                            Box(Modifier.weight(1f).appearOnce("home-file-${file.messageId}",
                                    index * 2 + col)) {
                                DriveFileGridCard(strings, file, onOpenFile, onFileAction,
                                    onDeleteFile, onMoveFile, onRemoveDownload)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                itemsIndexed(shownFiles,
                    key = { _, it -> it.messageId }, contentType = { _, _ -> "file" }) { index, file ->
                    Box(Modifier.appearOnce("home-file-${file.messageId}", index)) {
                        DriveFileRow(strings, file, onOpenFile, onFileAction,
                            onDeleteFile, onMoveFile, onRemoveDownload)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = driveColors().text, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleSmall)
        Text(label, color = driveColors().subText,
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FilesContent(
    strings: DriveStrings, files: List<DriveFile>, loading: Boolean,
    folderState: com.rafi.teledrivenext.drive.FolderState,
    currentFolder: DriveFolder?, query: String,
    sort: DriveSort, gridView: Boolean,
    category: DriveCategory, onCategory: (DriveCategory) -> Unit,
    onSort: (DriveSort) -> Unit, onGridView: (Boolean) -> Unit,
    onOpenFolder: (String) -> Unit, onBackToRoot: () -> Unit,
    onRenameFolder: (DriveFolder) -> Unit, onDeleteFolder: (DriveFolder) -> Unit,
    onChangeCover: (DriveFolder) -> Unit, onRemoveCover: (DriveFolder) -> Unit,
    onOpenFile: (DriveFile) -> Unit,
    onFileAction: (DriveFile, DownloadAction) -> Unit,
    onDeleteFile: (DriveFile) -> Unit, onMoveFile: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
    onOpenPhoneGallery: (PhoneMediaKind) -> Unit = {},
) {
    val searching = query.isNotBlank()
    // 1.0.8: was filter+sort of all 388 files on EVERY recomposition.
    val folders = remember(folderState, query, currentFolder) {
        when {
            searching -> folderState.filterFolders(query)
            currentFolder == null -> folderState.folders.sortedBy { it.name.lowercase() }
            else -> emptyList()
        }
    }
    val visibleFiles = remember(files, folderState, query, currentFolder, category, sort) {
        sortDriveFiles(
            filterByCategory(
                when {
                    searching -> filterDriveFiles(files, query)
                    else -> folderState.filesIn(files, currentFolder?.id)
                },
                category,
            ),
            sort,
        )
    }
    val folderCounts = remember(files, folderState) {
        files.groupingBy { folderState.assignments[it.messageId] }.eachCount()
    }
    val folderSizes = remember(files, folderState) {
        files.groupBy { folderState.assignments[it.messageId] }
            .mapValues { (_, group) -> group.sumOf { it.sizeBytes } }
    }
    Column(Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
            color = driveColors().elevated,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, driveColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
                    .padding(4.dp),
            ) {
                DriveCategory.entries.forEach { cat ->
                    val selected = cat == category
                    val catColor by animateColorAsState(
                        if (selected) accentColor() else driveColors().chip,
                        tween(DesignTokens.MotionMs), label = "catColor")
                    val catText by animateColorAsState(
                        if (selected) onAccentColor() else driveColors().text,
                        tween(DesignTokens.MotionMs), label = "catText")
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = catColor,
                        modifier = Modifier.heightIn(min = DesignTokens.ButtonHeightDp.dp)
                            .pressScale(0.94f)
                            .clickable { onCategory(cat) },
                    ) {
                        Text(cat.name, color = catText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold
                                else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                }
            }
        }
        if (category == DriveCategory.Videos || category == DriveCategory.Photos) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusRowDp.dp),
                color = driveColors().surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Cloud ${category.name.lowercase()} · original quality, never " +
                            "compressed. Limit 2 GB per file.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        onOpenPhoneGallery(
                            if (category == DriveCategory.Videos) PhoneMediaKind.Videos
                            else PhoneMediaKind.Photos,
                        )
                    }) {
                        Text("Phone ${category.name.lowercase()} ›",
                            color = accentColor(), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(DesignTokens.RadiusRowDp.dp),
            color = driveColors().surface,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, driveColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (currentFolder == null) strings.myDrive
                    else "${strings.myDrive}  ›  ${currentFolder.name}",
                    color = driveColors().text, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                        .clickable(enabled = currentFolder != null, onClick = onBackToRoot),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                var sortMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(painterResource(R.drawable.ic_sort), strings.sortBy, tint = driveColors().text)
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf(
                            DriveSort.Name to "Name",
                            DriveSort.DateNewest to "Date (newest)",
                            DriveSort.DateOldest to "Date (oldest)",
                            DriveSort.SizeLargest to "Size (largest)",
                            DriveSort.SizeSmallest to "Size (smallest)",
                            DriveSort.TakenNewest to "Taken date (newest)",
                        ).forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = if (sort == value) {
                                    { Icon(painterResource(R.drawable.ic_check), null, tint = accentColor()) }
                                } else null,
                                onClick = { onSort(value); sortMenu = false },
                            )
                        }
                    }
                }
                IconButton(onClick = { onGridView(!gridView) }) {
                    Icon(
                        painterResource(if (gridView) R.drawable.ic_list else R.drawable.ic_grid),
                        if (gridView) "List view" else "Grid view", tint = driveColors().text,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        when {
            loading && files.isEmpty() -> SkeletonRows()
            folders.isEmpty() && visibleFiles.isEmpty() -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val unfiltered = if (searching) filterDriveFiles(files, query)
                    else folderState.filesIn(files, currentFolder?.id)
                EmptyState(
                    R.drawable.ic_folder,
                    when {
                        searching -> "No results for \"$query\"."
                        category != DriveCategory.All && unfiltered.isNotEmpty() ->
                            "No ${category.name.lowercase()} here. " +
                                "This folder has ${unfiltered.size} other file(s) " +
                                "hidden by the ${category.name} filter."
                        currentFolder != null ->
                            "This folder is empty. Tap + New to upload into it."
                        else -> strings.emptyFiles
                    },
                )
                if (category != DriveCategory.All && unfiltered.isNotEmpty()) {
                    Button(onClick = { onCategory(DriveCategory.All) },
                        modifier = Modifier.pressScale(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor())) {
                        Text("Show all files", fontWeight = FontWeight.Bold)
                    }
                }
            }
            gridView -> LazyVerticalGrid(
                state = DriveListStates.filesGrid,
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                gridItemsIndexed(folders,
                    key = { _, it -> "folder-${it.id}" }, contentType = { _, _ -> "folder" }) { index, folder ->
                    Box(Modifier.appearOnce("files-folder-${folder.id}", index)) {
                        FolderGridCard(strings, folder,
                            folderCounts[folder.id] ?: 0,
                            onOpen = { onOpenFolder(folder.id) },
                            onRename = { onRenameFolder(folder) },
                            onDelete = { onDeleteFolder(folder) },
                            onChangeCover = onChangeCover,
                            onRemoveCover = onRemoveCover,
                            sizeBytes = folderSizes[folder.id] ?: 0L)
                    }
                }
                gridItemsIndexed(visibleFiles,
                    key = { _, it -> it.messageId }, contentType = { _, _ -> "file" }) { index, file ->
                    Box(Modifier.appearOnce("files-file-${file.messageId}",
                            index + folders.size)) {
                        DriveFileGridCard(strings, file, onOpenFile,
                            onFileAction, onDeleteFile, onMoveFile,
                            onRemoveDownload)
                    }
                }
            }
            else -> LazyColumn(
                state = DriveListStates.files,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                itemsIndexed(folders,
                    key = { _, it -> "folder-${it.id}" }, contentType = { _, _ -> "folder" }) { index, folder ->
                    Box(Modifier.appearOnce("files-folder-${folder.id}", index)) {
                        FolderRow(strings, folder,
                            folderCounts[folder.id] ?: 0,
                            onOpen = { onOpenFolder(folder.id) },
                            onRename = { onRenameFolder(folder) },
                            onDelete = { onDeleteFolder(folder) },
                            onChangeCover = onChangeCover,
                            onRemoveCover = onRemoveCover,
                            sizeBytes = folderSizes[folder.id] ?: 0L)
                    }
                }
                itemsIndexed(visibleFiles,
                    key = { _, it -> it.messageId }, contentType = { _, _ -> "file" }) { index, file ->
                    Box(Modifier.appearOnce("files-file-${file.messageId}",
                            index + folders.size)) {
                        DriveFileRow(strings, file, onOpenFile, onFileAction,
                            onDeleteFile, onMoveFile, onRemoveDownload)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransfersContent(
    strings: DriveStrings, activeLabel: String?, activeFraction: Float?,
    jobs: List<UploadJob>, paused: Boolean, systemPaused: Boolean,
    onPause: () -> Unit, onResume: () -> Unit,
    onCancelJob: (String) -> Unit, onRetryJob: (String) -> Unit,
    history: List<Triple<String, String, Pair<Boolean, Long>>>,
    backupRunning: Boolean, backupProgress: String?,
    backupStopping: Boolean = false, onStopBackup: () -> Unit = {},
    onClearCompleted: () -> Unit = {}, onCancelAll: () -> Unit = {},
) {
    val completedCount = history.count { it.third.first }
    val failedCount = history.count { !it.third.first }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "transfers-header") {
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
                color = driveColors().elevated,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(DesignTokens.SpaceLgDp.dp)) {
                    Text(strings.transfers, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold, color = driveColors().text)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            jobs.isNotEmpty() || activeLabel != null || backupRunning ->
                                buildString {
                                    if (jobs.isNotEmpty()) append("${jobs.size} in queue")
                                    if (activeLabel != null) {
                                        if (isNotEmpty()) append(" · ")
                                        append("1 active")
                                    }
                                    if (backupRunning) {
                                        if (isNotEmpty()) append(" · ")
                                        append("backup running")
                                    }
                                }
                            history.isEmpty() -> "Uploads and downloads appear here"
                            else -> "$completedCount completed · $failedCount failed"
                        },
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (jobs.isNotEmpty()) {
            item(key = "queue-controls") {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            when {
                                systemPaused ->
                                    "Paused by Android time limit"
                                paused -> "Upload queue paused"
                                else -> "Upload queue (${jobs.size})"
                            },
                            color = driveColors().text,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (systemPaused)
                                "Android limits background uploads to " +
                                    "about 6 hours a day. Tap Resume " +
                                    "to continue; the interrupted file " +
                                    "restarts from the beginning."
                            else
                                "Uploads continue in the background " +
                                    "with the screen off. Pause lets " +
                                    "the current file finish, then " +
                                    "stops. Cancel stops the current " +
                                    "file now.",
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (paused || systemPaused) {
                                Button(
                                    onClick = onResume,
                                    modifier = Modifier.weight(1f)
                                        .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                                        .pressScale(),
                                ) { Text("Resume") }
                            } else {
                                Button(
                                    onClick = onPause,
                                    modifier = Modifier.weight(1f)
                                        .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                                        .pressScale(),
                                ) { Text("Pause") }
                            }
                            Button(
                                onClick = onCancelAll,
                                modifier = Modifier.weight(1f)
                                    .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                                    .pressScale(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ErrorRed),
                            ) {
                                Text("Cancel all")
                            }
                        }
                    }
                }
            }
            items(jobs, key = { "job-${it.id}" }) { job ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_upload), null,
                                tint = accentColor())
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when (job.state) {
                                        UploadJobState.Uploading ->
                                            if (paused) "Uploading (pausing after this file)"
                                            else "Uploading"
                                        UploadJobState.Queued ->
                                            if (paused) "Paused" else "Waiting"
                                        UploadJobState.Failed -> "Failed"
                                    },
                                    color = driveColors().text,
                                    fontWeight = FontWeight.SemiBold)
                                Text(job.displayName, color = driveColors().subText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (job.sizeBytes > 0) {
                                    Text(
                                        formatFileSize(job.sizeBytes) +
                                            if (job.progress != null)
                                                " · " + formatFileSize(
                                                    (job.sizeBytes * job.progress)
                                                        .toLong()) + " sent"
                                            else "",
                                        color = driveColors().subText,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                if (job.error != null) {
                                    Text(job.error, color = ErrorRed,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (job.state == UploadJobState.Uploading &&
                                job.progress != null) {
                                Text("${(job.progress * 100).toInt()}%",
                                    color = accentColor(), fontWeight = FontWeight.Bold)
                            }
                            if (job.state == UploadJobState.Failed) {
                                TextButton(onClick = { onRetryJob(job.id) }) {
                                    Text("Retry")
                                }
                            }
                            IconButton(onClick = { onCancelJob(job.id) }) {
                                Icon(painterResource(R.drawable.ic_close),
                                    if (job.state == UploadJobState.Uploading)
                                        "Cancel this upload now"
                                    else "Remove from queue",
                                    tint = if (job.state ==
                                        UploadJobState.Uploading) ErrorRed
                                        else driveColors().subText)
                            }
                        }
                        if (job.state == UploadJobState.Uploading) {
                            Spacer(Modifier.height(10.dp))
                            if (job.progress != null) {
                                LinearProgressIndicator(
                                    progress = { job.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = accentColor(),
                                    trackColor = driveColors().chip)
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = accentColor(),
                                    trackColor = driveColors().chip)
                            }
                        }
                    }
                }
            }
        }
        if (activeLabel != null) {
            item(key = "active") {
                TransferCard(activeLabel.substringBefore(':'), activeLabel.substringAfter(": ", activeLabel),
                    activeFraction, activeLabel.startsWith("Upload"))
            }
        }
        if (backupRunning) {
            item(key = "backup-active") {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = accentColor(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(backupProgress ?: "Auto backup running…",
                                color = driveColors().text, modifier = Modifier.weight(1f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onStopBackup, enabled = !backupStopping,
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ErrorRed),
                        ) {
                            Text(if (backupStopping) "Stopping…" else "Stop backup")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Stop cancels the current file now. " +
                            "Files already uploaded stay in cloud.",
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item(key = "history-title") {
            Text(strings.transferHistory, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = driveColors().text)
        }
        if (history.isEmpty() && activeLabel == null && !backupRunning && jobs.isEmpty()) {
            item(key = "empty") { EmptyState(R.drawable.ic_transfers, strings.noTransfers, art = EmptyArt.Cloud) }
        } else {
            val completed = history.filter { it.third.first }
            val failed = history.filter { !it.third.first }
            if (completed.isNotEmpty()) {
                item(key = "completed-title") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Completed (${completed.size})", color = SuccessGreen,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearCompleted) {
                            Text("Clear completed")
                        }
                    }
                }
            }
            items(completed, key = { "ok-${it.second}-${it.third.second}" }) { record ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(
                                if (record.third.first) R.drawable.ic_check else R.drawable.ic_close,
                            ),
                            null,
                            tint = if (record.third.first) SuccessGreen else ErrorRed,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${record.first}: ${record.second}", color = driveColors().text,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                formatWith(shortDateFormat, record.third.second),
                                style = MaterialTheme.typography.bodySmall,
                                color = driveColors().subText,
                            )
                        }
                    }
                }
            }
            if (failed.isNotEmpty()) {
                item(key = "failed-title") {
                    Text("Failed (${failed.size})", color = ErrorRed,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall)
                }
                items(failed, key = { "fail-${it.second}-${it.third.second}" }) { record ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_close), null, tint = ErrorRed)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${record.first}: ${record.second}",
                                    color = driveColors().text,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    formatWith(shortDateFormat, record.third.second) +
                                        " · Try the upload/download again from Files.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = driveColors().subText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsContent(
    strings: DriveStrings,
    onOpenStorage: () -> Unit, onOpenBackup: () -> Unit,
    accountName: String? = null, username: String? = null,
    profilePhotoPath: String? = null,
    storageBytes: Long = 0L, fileCount: Int = 0,
    onOpenTransfers: () -> Unit = {},
    onOpenRecent: () -> Unit, onOpenStarred: () -> Unit, onOpenMedia: () -> Unit,
    onOpenDownloads: () -> Unit = {}, onOpenCleanup: () -> Unit = {},
    relabelRunning: Boolean = false, relabelProgress: String? = null,
    relabelStopping: Boolean = false,
    onRelabel: () -> Unit = {}, onStopRelabel: () -> Unit = {},
    settings: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(strings.tools, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold, color = driveColors().text)
        // Menu profile card: real Telegram name/photo when available,
        // real storage total, no invented quota.
        Surface(
            shape = RoundedCornerShape(DesignTokens.RadiusStorageDp.dp),
            color = driveColors().elevated,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, driveColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                val photo by produceState<Bitmap?>(
                    profilePhotoPath?.let { ThumbnailCache.get("profile:$it") },
                    profilePhotoPath,
                ) {
                    if (value == null && profilePhotoPath != null) {
                        value = withContext(Dispatchers.IO) {
                            decodeSampledBitmap(profilePhotoPath, 256)
                        }?.also { ThumbnailCache.put("profile:$profilePhotoPath", it) }
                    }
                }
                val photoBitmap = photo
                if (photoBitmap != null) {
                    Image(photoBitmap.asImageBitmap(), null,
                        Modifier.size(54.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop)
                } else {
                    Box(Modifier.size(54.dp).clip(CircleShape)
                        .background(accentColor().copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center) {
                        Text((accountName?.firstOrNull() ?: 'T').uppercase(),
                            color = accentColor(), fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(accountName ?: "TG Drive",
                        color = driveColors().text, fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                            "${formatFileSize(storageBytes)} · $fileCount files",
                        ).joinToString(" · "),
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                TeleDriveLogo(size = 40.dp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                val shortcuts = listOf(
                    Triple(R.drawable.ic_transfers, MENU_SHORTCUT_LABELS[0],
                        "Uploads, downloads and backup progress") to onOpenTransfers,
                    Triple(R.drawable.ic_cloud, MENU_SHORTCUT_LABELS[1],
                        "Totals, categories, per-folder usage") to onOpenStorage,
                    Triple(R.drawable.ic_upload, MENU_SHORTCUT_LABELS[2],
                        "Gallery, screenshots and folders, automatically") to onOpenBackup,
                    Triple(R.drawable.ic_recent, MENU_SHORTCUT_LABELS[3],
                        "Newest files first") to onOpenRecent,
                    Triple(R.drawable.ic_star, MENU_SHORTCUT_LABELS[4],
                        "Files you starred on this phone") to onOpenStarred,
                    Triple(R.drawable.ic_download, MENU_SHORTCUT_LABELS[5],
                        "Downloads saved on this phone (Download/TG Drive)") to onOpenDownloads,
                    Triple(R.drawable.ic_cloud, MENU_SHORTCUT_LABELS[6],
                        "Duplicates and large files") to onOpenCleanup,
                )
                shortcuts.forEachIndexed { index, (item, action) ->
                    if (index > 0) HorizontalDivider(
                        color = driveColors().cardBorder,
                        modifier = Modifier.padding(start = 72.dp))
                    Row(Modifier.fillMaxWidth().clickable(onClick = action)
                        .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                            .background(accentColor().copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center) {
                            Icon(painterResource(item.first), null, tint = accentColor(),
                                modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.second, color = driveColors().text,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.third, color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("›", color = driveColors().subText,
                            style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("Date labels for old files",
                    color = driveColors().text, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Add the taken-date label (like new uploads show) to " +
                        "files already in cloud, and remove the old machine " +
                        "line. Captions are edited in place — nothing is " +
                        "re-uploaded or deleted. Safe to run again. The result shows "
                        + "how many came from your phone, the file name, or "
                        + "the upload date (marked Uploaded).",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                if (relabelRunning) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = accentColor(),
                                modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(relabelProgress ?: "Adding date labels…",
                                color = driveColors().text,
                                modifier = Modifier.weight(1f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Button(onClick = onStopRelabel, enabled = !relabelStopping,
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ErrorRed)) {
                            Text(if (relabelStopping) "Stopping…" else "Stop")
                        }
                    }
                } else {
                    Button(onClick = onRelabel,
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor())) {
                        Text("Add date labels to old files",
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text(strings.settings, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold, color = driveColors().text,
            modifier = Modifier.padding(top = 6.dp))
        settings()
        Text(
            "TG Drive · Developed with AI, guided by Abdullah Al Rafi",
            color = driveColors().subText,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun SettingsContent(
    strings: DriveStrings, accountName: String?, username: String?,
    storageTitle: String, textSize: DriveTextSize, language: DriveLanguage,
    cacheSizeBytes: Long, downloadedBytes: Long, cloudBytes: Long, fileCount: Int,
    onTextSize: (DriveTextSize) -> Unit, onLanguage: (DriveLanguage) -> Unit,
    onOpenBackup: () -> Unit, onOpenStorage: () -> Unit, onClearCache: () -> Unit, onSignOut: () -> Unit,
    appLockStore: AppLockStore, appLockSettings: AppLockSettings,
    onAppLockSettingsChanged: () -> Unit,
    permissionTick: Int,
    onRequestPermissions: (List<String>) -> Unit,
    onFindStorageChannel: () -> Unit,
    appearance: AppearanceSettings,
    onAppearance: (AppearanceSettings) -> Unit,
    onKillSwitch: () -> Unit = {},
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    // NOTE: no verticalScroll/fillMaxSize here — ToolsContent already scrolls.
    // Nesting a same-direction scrollable with fillMaxSize inside a scrolling
    // Column crashes with infinite-height measurement (Settings crash).
    Column(
        Modifier.fillMaxWidth().padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[0])
        AppearanceCard(
            appearance = appearance,
            onAppearance = onAppearance,
            textSize = textSize,
            onTextSize = onTextSize,
        )
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[1])
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                SettingsTitle(strings.account)
                Text(accountName ?: "Telegram account", color = driveColors().text,
                    fontWeight = FontWeight.SemiBold)
                if (!username.isNullOrBlank()) {
                    Text("@$username", color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                SettingsTitle(strings.storage)
                Text("$storageTitle · $fileCount ${strings.files} · ${formatFileSize(cloudBytes)} cloud",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Files showing 0? TG Drive may be using an empty duplicate " +
                        "channel. Search again and switch to the channel with your files.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onFindStorageChannel,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_search), null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Find storage channel again")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Folders are saved on this phone only in this version. " +
                        "Folder sync through the channel is the next phase, so folders " +
                        "do not appear on another device yet.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[2])
        AppLockSettingsCard(
            store = appLockStore,
            settings = appLockSettings,
            onSettingsChanged = onAppLockSettingsChanged,
        )
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[3])
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                SettingsTitle("Phone storage")
                Text("App cache: ${formatFileSize(cacheSizeBytes)}",
                    color = driveColors().text, fontWeight = FontWeight.SemiBold)
                Text(
                    "Downloaded files on this phone: ${formatFileSize(downloadedBytes)}. " +
                        "Clearing cache removes upload staging copies and temporary files only — " +
                        "it never deletes your Telegram login, session, or cloud files. " +
                        "Use a file's \"Remove download\" to delete its downloaded copy.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear cache")
                }
            }
        }
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[4])
        PermissionsCard(
            permissionTick = permissionTick,
            onRequestPermissions = onRequestPermissions,
        )
        LastCrashCard()
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[5])
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                SettingsTitle(strings.about)
                Text(
                    "TG Drive " + com.rafi.teledrivenext.BuildConfig.VERSION_NAME +
                        " · Unofficial third-party app using the " +
                        "Telegram API. Not affiliated with Telegram. Files are stored " +
                        "as normal documents in your one private storage channel.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Developed with AI, guided by Abdullah Al Rafi.",
                    color = driveColors().text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                ) {
                    Text(strings.signOut, color = ErrorRed)
                }
            }
        }
        SettingsGroupLabel(SETTINGS_GROUP_TITLES[6])
        // Danger zone (0.9.7 kill switch), bottom of Settings.
        GlassCard(Modifier.fillMaxWidth().border(
            1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(DesignTokens.RadiusCardDp.dp))) {
            Column(Modifier.padding(18.dp)) {
                Text("Danger zone", color = ErrorRed,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Delete every TG Drive file: all $fileCount cloud files " +
                        "(${formatFileSize(cloudBytes)}), downloaded phone " +
                        "copies, folders and stars. No trash, no undo. " +
                        "Login and channel stay.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onKillSwitch,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRed, contentColor = Color.White),
                ) { Text("Delete everything…") }
            }
        }
    }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear cache?") },
            text = {
                Text(
                    "This clears ${formatFileSize(cacheSizeBytes)} of temporary cache " +
                        "(upload staging copies and thumbnails). Your Telegram login, " +
                        "session, downloaded files, and cloud files are not deleted.",
                )
            },
            confirmButton = {
                Button(onClick = { showClearConfirm = false; onClearCache() }) {
                    Text("Clear cache")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            },
        )
    }
}

@Composable
private fun AppearanceCard(
    appearance: AppearanceSettings,
    onAppearance: (AppearanceSettings) -> Unit,
    textSize: DriveTextSize,
    onTextSize: (DriveTextSize) -> Unit,
) {
    var hexText by remember(appearance.accentArgb) {
        mutableStateOf(formatHexColor(appearance.accentArgb))
    }
    var hexError by remember { mutableStateOf(false) }
    val themeModes = listOf(
        AppThemeMode.System, AppThemeMode.Light, AppThemeMode.Dark,
    )
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            SettingsTitle("Appearance")
            Text("Theme", color = driveColors().text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusChipDp.dp),
                color = driveColors().elevated,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    themeModes.forEachIndexed { index, mode ->
                        val selected = appearance.themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) accentColor() else driveColors().chip,
                            modifier = Modifier.weight(1f)
                                .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                                .pressScale(0.96f)
                                .clickable {
                                    onAppearance(appearance.copy(themeMode = mode))
                                },
                        ) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center) {
                                Text(
                                    THEME_SELECTOR_LABELS[index],
                                    color = if (selected) onAccentColor()
                                        else driveColors().text,
                                    fontWeight = if (selected) FontWeight.Bold
                                        else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Text size", color = driveColors().text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DriveTextSize.entries.forEach { size ->
                    val selected = size == textSize
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) accentColor() else driveColors().chip,
                        modifier = Modifier.weight(1f)
                            .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                            .clickable { onTextSize(size) },
                    ) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center) {
                            Text(size.name,
                                color = if (selected) onAccentColor() else driveColors().text,
                                fontWeight = if (selected) FontWeight.SemiBold
                                    else FontWeight.Medium,
                                maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("App color", color = driveColors().text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(end = 4.dp),
            ) {
                AppColorPreset.entries.forEach { preset ->
                    val selected = appearance.accentArgb == preset.argb
                    Box(
                        Modifier.size(38.dp).clip(CircleShape)
                            .background(Color(preset.argb))
                            .border(
                                if (selected) 3.dp else 1.dp,
                                if (selected) driveColors().text
                                else driveColors().text.copy(alpha = 0.25f),
                                CircleShape,
                            )
                            .clickable {
                                onAppearance(appearance.copy(accentArgb = preset.argb))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(painterResource(R.drawable.ic_check), preset.label,
                                tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { hexText = it; hexError = false },
                    label = { Text("Custom color (hex)") },
                    placeholder = { Text("#A98BFF") },
                    singleLine = true,
                    isError = hexError,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = {
                        val parsed = parseHexColor(hexText)
                        if (parsed == null) hexError = true
                        else onAppearance(appearance.copy(accentArgb = parsed))
                    },
                    modifier = Modifier.heightIn(min = DesignTokens.ButtonHeightDp.dp),
                ) { Text("Apply") }
            }
            if (hexError) {
                Text("Enter a hex color like #A98BFF.",
                    color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PermissionsCard(
    permissionTick: Int,
    onRequestPermissions: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    val infos = remember { appPermissionsForSdk(Build.VERSION.SDK_INT) }
    // permissionTick changes after a request / on resume, refreshing statuses.
    val granted = remember(permissionTick) {
        infos.associate { info ->
            info.permission to (ContextCompat.checkSelfPermission(
                context, info.permission,
            ) == PackageManager.PERMISSION_GRANTED)
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            SettingsTitle("Permissions")
            Text(
                "Upload pickers and the auto-backup folder work without any " +
                    "permission. Media permissions only help TG Drive find " +
                    "photos, videos and audio on this phone for backup scanning. " +
                    "TG Drive never asks for all-files access.",
                color = driveColors().subText,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            infos.forEach { info ->
                val isGranted = granted[info.permission] == true
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(info.label, color = driveColors().text,
                            fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isGranted) "Allowed" else "Not allowed",
                            color = if (isGranted) SuccessGreen else ErrorRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(info.rationale,
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (!isGranted) {
                        OutlinedButton(onClick = {
                            onRequestPermissions(listOf(info.permission))
                        }) { Text("Allow") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val missing = infos.filter { granted[it.permission] != true }
                    .map { it.permission }
                if (missing.isNotEmpty()) {
                    Button(onClick = { onRequestPermissions(missing) }) {
                        Text("Allow all")
                    }
                }
                OutlinedButton(onClick = {
                    AppLockGrace.mark()
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + context.packageName),
                            ),
                        )
                    }
                }) { Text("Open app settings") }
            }
        }
    }
}

@Composable
private fun LastCrashCard() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var crash by remember { mutableStateOf(CrashCapture.lastCrash(context)) }
    val report = crash ?: return
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            SettingsTitle("Last crash")
            Text(
                report.lineSequence().take(7).joinToString("\n"),
                color = if (driveColors().light) Color(0xFFB4232E)
                    else Color(0xFFFFD7DC),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    clipboard.setText(AnnotatedString(report))
                }) { Text("Copy") }
                OutlinedButton(onClick = {
                    AppLockGrace.mark()
                    runCatching {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "TG Drive crash report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, "Share crash report"),
                        )
                    }
                }) { Text("Share") }
                TextButton(onClick = {
                    CrashCapture.clear(context); crash = null
                }) { Text("Clear") }
            }
        }
    }
}

@Composable
private fun SettingsTitle(text: String) {
    Text(text.uppercase(), color = driveColors().subText,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingsGroupLabel(text: String) {
    Text(
        text,
        color = driveColors().subText,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun BackupScreen(
    strings: DriveStrings,
    settings: com.rafi.teledrivenext.drive.BackupSettings,
    running: Boolean, progress: String?,
    counts: com.rafi.teledrivenext.drive.BackupSourceCounts?,
    counting: Boolean,
    permissionTick: Int,
    onRefreshCounts: () -> Unit,
    onChooseFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onGalleryPhotos: (Boolean) -> Unit,
    onGalleryVideos: (Boolean) -> Unit,
    onScreenshots: (Boolean) -> Unit,
    onDownloads: (Boolean) -> Unit,
    onDocuments: (Boolean) -> Unit,
    onRequestPermission: (String) -> Unit,
    onEnabled: (Boolean) -> Unit,
    onWifiOnly: (Boolean) -> Unit, onRunNow: () -> Unit,
    stopping: Boolean = false, onStop: () -> Unit = {},
) {
    val context = LocalContext.current
    fun granted(kind: PhoneMediaKind): Boolean =
        phoneMediaAccessGranted(kind, Build.VERSION.SDK_INT) { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        }
    val photosGranted = remember(permissionTick, settings.galleryPhotos) {
        granted(PhoneMediaKind.Photos)
    }
    val videosGranted = remember(permissionTick, settings.galleryVideos) {
        granted(PhoneMediaKind.Videos)
    }
    // Real counts when the screen opens and after source/permission changes.
    LaunchedEffect(settings, permissionTick, running) {
        if (!running) onRefreshCounts()
    }
    fun foundText(found: Int?, bytes: Long = 0L): String = when {
        counting && counts == null -> "Counting…"
        found == null -> "Permission needed to count"
        bytes > 0L -> "$found found · ${formatFileSize(bytes)}"
        else -> "$found found"
    }
    // LazyColumn, not fillMaxSize+verticalScroll: Backup is composed inside
    // the Drive content Column, and scrollable-in-column measurement is the
    // crash pattern that killed Settings (0.6.0) and Backup (0.6.2 video).
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "backup-intro") {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_upload), null, tint = accentColor(),
                        modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(strings.autoBackup, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = driveColors().text)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Back up whole gallery photos/videos and/or chosen folders " +
                        "into its own \"Auto Backup – <source>\" folder (shown under " +
                        "each source) in your private channel, " +
                        "original quality. Unchanged files are skipped.",
                    color = driveColors().subText,
                )
                Spacer(Modifier.height(8.dp))
                val statusWarning = backupStatusWarning(
                    settings.enabled, settings.hasAnySource())
                if (statusWarning != null && !running) {
                    Text(statusWarning, color = ErrorRed,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    when {
                        running ->
                            "Backup running" +
                                (counts?.pending?.let { " · $it pending" } ?: "") +
                                (progress?.let { "\n$it" } ?: "")
                        counting && counts == null -> "Counting files…"
                        counts == null -> "Counts not loaded yet."
                        else ->
                            "${counts.totalFound} files found" +
                                (counts.pending?.let { " · $it not backed up yet" } ?: "")
                    },
                    color = accentColor(), fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (settings.lastRunMillis > 0L)
                        "Last backup: " +
                            formatWith(driveDateFormat, settings.lastRunMillis) +
                            (counts?.pending?.let {
                                " · $it pending"
                            } ?: "")
                    else "Backup has not run yet.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        }
        item(key = "backup-sources") {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                SettingsTitle("Backup sources")
                ToggleRow(
                    "Gallery photos",
                    "All photos on this phone · " +
                        foundText(counts?.galleryPhotosFound, counts?.galleryPhotosBytes ?: 0L) +
                        "\n→ " + backupDestinationFolderName("Gallery Photos"),
                    settings.galleryPhotos, onGalleryPhotos,
                )
                if (settings.galleryPhotos && !photosGranted) {
                    Text(
                        "Photos permission is needed, otherwise gallery photos " +
                            "cannot be read. Nothing is uploaded without backup running.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = {
                        onRequestPermission(phoneMediaPermission(
                            PhoneMediaKind.Photos, Build.VERSION.SDK_INT))
                    }) { Text("Allow photos") }
                }
                if (settings.galleryPhotos &&
                    ContextCompat.checkSelfPermission(context,
                        "android.permission.ACCESS_MEDIA_LOCATION") !=
                        PackageManager.PERMISSION_GRANTED) {
                    Text(
                        "Optional: allow photo location so backup can save " +
                            "the place (e.g. Chattogram) and you can search " +
                            "by place. It stays in your private channel " +
                            "caption only. Backup works without it.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = {
                        onRequestPermission("android.permission.ACCESS_MEDIA_LOCATION")
                    }) { Text("Allow photo location (optional)") }
                }
                ToggleRow(
                    "Gallery videos",
                    "All videos on this phone · " +
                        foundText(counts?.galleryVideosFound, counts?.galleryVideosBytes ?: 0L) +
                        "\n→ " + backupDestinationFolderName("Gallery Videos"),
                    settings.galleryVideos, onGalleryVideos,
                )
                if (settings.galleryVideos && !videosGranted) {
                    Text(
                        "Videos permission is needed, otherwise gallery videos " +
                            "cannot be read. Nothing is uploaded without backup running.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = {
                        onRequestPermission(phoneMediaPermission(
                            PhoneMediaKind.Videos, Build.VERSION.SDK_INT))
                    }) { Text("Allow videos") }
                }
                ToggleRow(
                    "Screenshots",
                    "Screenshots folder · " +
                        foundText(counts?.screenshotsFound, counts?.screenshotsBytes ?: 0L) +
                        "\n→ " + backupDestinationFolderName("Screenshots"),
                    settings.screenshots, onScreenshots,
                )
                ToggleRow(
                    "Downloads",
                    "Download folder files Android allows · " +
                        foundText(counts?.downloadsFound, counts?.downloadsBytes ?: 0L) +
                        "\n→ " + backupDestinationFolderName("Downloads"),
                    settings.downloads, onDownloads,
                )
                ToggleRow(
                    "Documents",
                    "PDF/Word/Excel/text Android allows · " +
                        foundText(counts?.documentsFound, counts?.documentsBytes ?: 0L) +
                        "\n→ " + backupDestinationFolderName("Documents"),
                    settings.documents, onDocuments,
                )
                Text(
                    "Android does not allow selecting the whole phone / root " +
                        "folder (\"Can't use this folder\" — privacy protection). " +
                        "That is normal, not a TG Drive fault. Use the categories " +
                        "above like Google Drive/Files, and add specific folders " +
                        "below for anything else.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
                HorizontalDivider(
                    Modifier.padding(vertical = 14.dp),
                    color = driveColors().text.copy(alpha = 0.10f),
                )
                SettingsTitle("Custom folders (advanced)")
                if (settings.allTrees().isEmpty()) {
                    Text(
                        "No folder chosen yet",
                        color = driveColors().subText,
                    )
                }
                settings.allTrees().forEach { tree ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_folder), null,
                            tint = accentColor(), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tree.label, color = driveColors().text,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(foundText(counts?.folderFound?.get(tree.uri),
                                counts?.folderBytes?.get(tree.uri) ?: 0L) +
                                "\n→ " + backupDestinationFolderName(tree.label),
                                color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onRemoveFolder(tree.uri) }) {
                            Text("Remove")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onChooseFolder) {
                    Icon(painterResource(R.drawable.ic_folder), null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add folder")
                }
                HorizontalDivider(
                    Modifier.padding(vertical = 14.dp),
                    color = driveColors().text.copy(alpha = 0.10f),
                )
                ToggleRow(
                    "Automatic backup",
                    "Check every 6 hours in the background (only when signed in " +
                        "and private storage is connected).",
                    settings.enabled, onEnabled,
                )
                ToggleRow(
                    "Wi-Fi only",
                    "Do not back up on mobile data.",
                    settings.wifiOnly, onWifiOnly,
                )
            }
        }
        }
        item(key = "backup-run") {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Button(
                    onClick = onRunNow,
                    enabled = !running && settings.hasAnySource(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor()),
                ) {
                    if (running) {
                        CircularProgressIndicator(color = Color.White,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(progress ?: "Backing up…",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text("Run backup now",
                            fontWeight = FontWeight.Bold)
                    }
                }
                if (running) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onStop,
                        enabled = !stopping,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    ) {
                        Text(if (stopping) "Stopping after current file…"
                            else "Stop backup", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Stop finishes the current file first, then stops. " +
                        "Turning a source off also stops its remaining files. " +
                        "Already uploaded files stay in cloud.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        settings.lastRunMillis > 0L ->
                            "Last run: " +
                                formatWith(driveDateFormat, settings.lastRunMillis) +
                                (settings.lastResult?.let { "\n$it" } ?: "")
                        else -> "Backup has not run yet."
                    },
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = driveColors().text, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = driveColors().subText,
                style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StorageContent(
    strings: DriveStrings, files: List<DriveFile>,
    folderState: com.rafi.teledrivenext.drive.FolderState,
    cacheSizeBytes: Long,
    downloadedBytes: Long = 0L,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (DriveFile) -> Unit,
    onFileAction: (DriveFile, DownloadAction) -> Unit,
    onDeleteFile: (DriveFile) -> Unit, onMoveFile: (DriveFile) -> Unit,
    onRemoveDownload: (DriveFile) -> Unit,
) {
    val totalBytes = files.sumOf { it.sizeBytes }
    val breakdown = storageBreakdown(files)
    val breakdownColors = listOf(
        Color(0xFF2E9BFF), Color(0xFF8B5CF6), Color(0xFFFF4757),
        Color(0xFFA855F7), Color(0xFF7C8DA6),
    )
    val folderRows = folderState.folders.map { folder ->
        val inFolder = folderState.filesIn(files, folder.id)
        Triple(folder, inFolder.size, inFolder.sumOf { it.sizeBytes })
    }.sortedByDescending { it.third }
    val rootFiles = folderState.filesIn(files, null)
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "total") {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_cloud), null, tint = accentColor(),
                            modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("${files.size} files · ${formatFileSize(totalBytes)}",
                                color = driveColors().text, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Cloud storage in your private channel" +
"",
                                color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (files.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().height(10.dp)
                            .clip(RoundedCornerShape(50))) {
                            breakdown.forEachIndexed { index, usage ->
                                if (usage.fraction > 0f) {
                                    Box(Modifier.weight(usage.fraction).fillMaxSize()
                                        .background(breakdownColors[index]))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Real usage of listed files — Telegram storage has no fixed quota shown here.",
                            color = driveColors().subText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()) {
                        StorageStat(formatFileSize(downloadedBytes), "Downloaded")
                        StorageStat(formatFileSize(cacheSizeBytes), "App cache")
                        StorageStat("${folderState.folders.size}", "Folders")
                    }
                }
            }
        }
        item(key = "by-category-title") {
            Text("By category", color = driveColors().text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        item(key = "by-category") {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    breakdown.forEachIndexed { index, usage ->
                        val (label, count, bytes) = Triple(usage.label, usage.count, usage.bytes)
                            Column {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(label, color = driveColors().text, fontWeight = FontWeight.SemiBold)
                                    Text("$count · ${formatFileSize(bytes)}",
                                        color = driveColors().subText,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { usage.fraction },
                                    modifier = Modifier.fillMaxWidth()
                                        .height(8.dp).clip(RoundedCornerShape(50)),
                                    color = breakdownColors[index],
                                    trackColor = driveColors().chip,
                                )
                            }
                        }
                }
            }
        }
        item(key = "by-folder-title") {
            Text("By folder", color = driveColors().text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        if (folderRows.isEmpty()) {
            item(key = "no-folders") {
                Text("No folders yet. Tap + New → New folder.",
                    color = driveColors().subText)
            }
        } else {
            items(folderRows, key = { it.first.id }) { (folder, count, bytes) ->
                GlassCard(Modifier.fillMaxWidth().clickable { onOpenFolder(folder.id) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        FolderTile(folder, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(folder.name, color = driveColors().text, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$count ${strings.items}",
                                color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatFileSize(bytes), color = accentColor(),
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item(key = "root") {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_home), null, tint = accentColor())
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${strings.myDrive} (unfiled)", color = driveColors().text,
                            fontWeight = FontWeight.SemiBold)
                        Text("${rootFiles.size} ${strings.items}",
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatFileSize(rootFiles.sumOf { it.sizeBytes }),
                        color = accentColor(), fontWeight = FontWeight.Bold)
                }
            }
        }
        item(key = "largest-title") {
            Text("Largest files", color = driveColors().text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        items(files.sortedByDescending { it.sizeBytes }.take(5), key = { it.messageId }) { file ->
            DriveFileRow(strings, file, onOpenFile, onFileAction,
                onDeleteFile, onMoveFile, onRemoveDownload)
        }
    }
}

// ---------------------------------------------------------------------------
// Phone gallery (0.8.1): all videos/photos on this phone via MediaStore.
// Tapping Videos/Photos opens this; cloud media stays in Files/Media.
// ---------------------------------------------------------------------------

private fun phoneMediaUri(kind: PhoneMediaKind, id: Long): Uri =
    android.content.ContentUris.withAppendedId(
        if (kind == PhoneMediaKind.Videos)
            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        id,
    )

private fun queryPhoneMedia(
    context: android.content.Context,
    kind: PhoneMediaKind,
): List<PhoneMediaItem> {
    val collection = if (kind == PhoneMediaKind.Videos)
        android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    else
        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val idCol = android.provider.MediaStore.MediaColumns._ID
    val nameCol = android.provider.MediaStore.MediaColumns.DISPLAY_NAME
    val sizeCol = android.provider.MediaStore.MediaColumns.SIZE
    val dateCol = android.provider.MediaStore.MediaColumns.DATE_MODIFIED
    val mimeCol = android.provider.MediaStore.MediaColumns.MIME_TYPE
    val projection = mutableListOf(idCol, nameCol, sizeCol, dateCol, mimeCol)
    // DURATION column exists from API 29; older devices report 0.
    if (kind == PhoneMediaKind.Videos && Build.VERSION.SDK_INT >= 29) {
        projection += android.provider.MediaStore.Video.Media.DURATION
    }
    val items = mutableListOf<PhoneMediaItem>()
    context.contentResolver.query(
        collection, projection.toTypedArray(), null, null, "$dateCol DESC",
    )?.use { cursor ->
        val idIdx = cursor.getColumnIndexOrThrow(idCol)
        val nameIdx = cursor.getColumnIndex(nameCol)
        val sizeIdx = cursor.getColumnIndex(sizeCol)
        val dateIdx = cursor.getColumnIndex(dateCol)
        val mimeIdx = cursor.getColumnIndex(mimeCol)
        val durIdx = if (kind == PhoneMediaKind.Videos && Build.VERSION.SDK_INT >= 29)
            cursor.getColumnIndex(android.provider.MediaStore.Video.Media.DURATION)
        else -1
        while (cursor.moveToNext()) {
            items += PhoneMediaItem(
                id = cursor.getLong(idIdx),
                name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "file" else "file",
                sizeBytes = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx))
                    cursor.getLong(sizeIdx) else 0L,
                dateModifiedSec = if (dateIdx >= 0 && !cursor.isNull(dateIdx))
                    cursor.getLong(dateIdx) else 0L,
                durationMs = if (durIdx >= 0 && !cursor.isNull(durIdx))
                    cursor.getLong(durIdx) else 0L,
                mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else "",
            )
        }
    }
    return items
}

private object PhoneThumbCache {
    private val cache = mutableMapOf<String, Bitmap>()
    fun get(key: String): Bitmap? = synchronized(cache) { cache[key] }
    fun put(key: String, bitmap: Bitmap) = synchronized(cache) {
        if (cache.size > 120) cache.clear()
        cache[key] = bitmap
    }
}

@Composable
private fun rememberPhoneThumbnail(kind: PhoneMediaKind, item: PhoneMediaItem): Bitmap? {
    val context = LocalContext.current
    val key = "${kind.name}-${item.id}"
    val bitmap by produceState<Bitmap?>(PhoneThumbCache.get(key), key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = phoneMediaUri(kind, item.id)
                    val thumb: Bitmap? = if (Build.VERSION.SDK_INT >= 29) {
                        context.contentResolver.loadThumbnail(
                            uri, android.util.Size(360, 360), null,
                        )
                    } else if (kind == PhoneMediaKind.Photos) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val bytes = input.readBytes()
                            val bounds = BitmapFactory.Options()
                                .apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > 360 ||
                                bounds.outHeight / sample > 360) sample *= 2
                            BitmapFactory.decodeByteArray(
                                bytes, 0, bytes.size,
                                BitmapFactory.Options().apply { inSampleSize = sample },
                            )
                        }
                    } else {
                        null // pre-API-29 video thumbnail: placeholder icon
                    }
                    thumb?.also { PhoneThumbCache.put(key, it) }
                }.getOrNull()
            }
        }
    }
    return bitmap
}

@Composable
private fun PhoneGalleryContent(
    kind: PhoneMediaKind,
    permissionTick: Int,
    cloudNameSizes: Set<Pair<String, Long>>,
    uploadingNameSizes: Set<Pair<String, Long>> = emptySet(),
    onRequestPermission: (String) -> Unit,
    onUpload: (List<Uri>) -> Unit,
    onOpenCloud: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val granted = remember(kind, permissionTick) {
        phoneMediaAccessGranted(kind, Build.VERSION.SDK_INT) { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        }
    }
    var search by remember(kind) { mutableStateOf("") }
    var selected by remember(kind) { mutableStateOf<Set<Long>>(emptySet()) }
    var showDuplicateDialog by remember(kind) { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Phone ${kind.label.lowercase()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold, color = driveColors().text,
                )
                Text(
                    "On this phone · tap to select, ▶ to preview. " +
                        "Uploads keep original quality" +
                        ".",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onOpenCloud) {
                Text("Cloud ${kind.label.lowercase()} ›")
            }
        }
        Spacer(Modifier.height(10.dp))

        if (!granted) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Icon(
                        painterResource(
                            if (kind == PhoneMediaKind.Videos) R.drawable.ic_video
                            else R.drawable.ic_image,
                        ),
                        null, tint = AccentCyan, modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Allow access to phone ${kind.label.lowercase()}",
                        color = driveColors().text, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "TG Drive needs the ${kind.label} permission to list the " +
                            "${kind.label.lowercase()} on this phone so you can pick " +
                            "and upload them. Nothing is uploaded until you tap " +
                            "Upload, and TG Drive never asks for all-files access.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onRequestPermission(
                                phoneMediaPermission(kind, Build.VERSION.SDK_INT),
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor(),
                        ),
                    ) { Text("Allow ${kind.label}", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        AppLockGrace.mark()
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }.onFailure {
                            AppLockGrace.consume()
                            onMessage("Open Android Settings > Apps > TG Drive > Permissions.")
                        }
                    }) { Text("Open app settings") }
                }
            }
            return@Column
        }

        val itemsState by produceState<List<PhoneMediaItem>?>(null, kind, permissionTick) {
            value = withContext(Dispatchers.IO) {
                runCatching { queryPhoneMedia(context, kind) }
                    .getOrElse { emptyList() }
            }
        }
        val items = itemsState
        if (items == null) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(color = AccentCyan)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Finding ${kind.label.lowercase()} on this phone…",
                    color = driveColors().subText,
                )
            }
            return@Column
        }
        // Drop selections that no longer exist after a reload.
        val validSelected = remember(items, selected) {
            val ids = items.mapTo(mutableSetOf()) { it.id }
            selected.intersect(ids)
        }
        val shown = remember(items, search) { filterPhoneMedia(items, search) }
        val summary = remember(items, validSelected) {
            mediaSelectionSummary(items, validSelected)
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search ${kind.label.lowercase()} by name") },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_search), null,
                    tint = driveColors().subText)
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${shown.size} of ${items.size} ${kind.label.lowercase()} · newest first",
                color = driveColors().subText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { selected = shown.mapTo(mutableSetOf()) { it.id } },
                enabled = shown.isNotEmpty(),
            ) { Text("Select all") }
            TextButton(
                onClick = { selected = emptySet() },
                enabled = validSelected.isNotEmpty(),
            ) { Text("None") }
        }

        Text(
            "✓ green = already in cloud · ↑ = uploading now · no mark = not uploaded yet",
            color = driveColors().subText, style = MaterialTheme.typography.labelSmall,
        )
        Spacer(Modifier.height(6.dp))
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EmptyState(
                    if (kind == PhoneMediaKind.Videos) R.drawable.ic_video
                    else R.drawable.ic_image,
                    when {
                        search.isNotBlank() ->
                            "No ${kind.label.lowercase()} match \"$search\"."
                        items.isEmpty() ->
                            "No ${kind.label.lowercase()} found on this phone. " +
                                "Android only lists media it has indexed; a " +
                                "brand-new folder may need a media scan or a " +
                                "restart before it appears."
                        else -> "Nothing to show."
                    },
                    art = EmptyArt.Folder,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                gridItems(shown, key = { it.id }) { item ->
                    PhoneMediaCard(
                        kind = kind,
                        item = item,
                        uploadStatus = phoneUploadStatus(
                            item, cloudNameSizes, uploadingNameSizes),
                        isSelected = item.id in validSelected,
                        onToggle = {
                            selected = toggleMediaSelection(validSelected, item.id)
                        },
                        onPreview = {
                            AppLockGrace.mark()
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(
                                        phoneMediaUri(kind, item.id),
                                        item.mimeType.ifBlank {
                                            if (kind == PhoneMediaKind.Videos)
                                                "video/*" else "image/*"
                                        },
                                    )
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(intent, item.name),
                                )
                            }.onFailure {
                                AppLockGrace.consume()
                                onMessage("No app on this phone can open ${item.name}.")
                            }
                        },
                    )
                }
            }
        }

        // Selection / upload bar (bounded, below the grid).
        GlassCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (summary.count == 0) "Nothing selected"
                        else "${summary.count} selected · " +
                            formatFileSize(summary.totalBytes),
                        color = driveColors().text, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Original quality · not compressed",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    enabled = summary.count > 0,
                    onClick = {
                        val chosen = items.filter { it.id in validSelected }
                        if (likelyDuplicates(chosen, cloudNameSizes).isNotEmpty() ||
                            isLargeUpload(chosen.size, chosen.sumOf { it.sizeBytes })) {
                            showDuplicateDialog = true
                        } else {
                            onUpload(chosen.map { phoneMediaUri(kind, it.id) })
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor(),
                    ),
                ) {
                    Icon(painterResource(R.drawable.ic_upload), null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Upload", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (showDuplicateDialog) {
            val chosen = items.filter { it.id in validSelected }
            val duplicates = likelyDuplicates(chosen, cloudNameSizes)
            val summary = largeUploadSummary(chosen, cloudNameSizes)
            val onWifi = remember { isOnWifi(context) }
            val online = remember { hasInternet(context) }
            AlertDialog(
                onDismissRequest = { showDuplicateDialog = false },
                title = { Text(
                    if (duplicates.isNotEmpty()) "Already in your drive?"
                    else "Start this upload?") },
                text = {
                    Text(
                        "${summary.count} ${kind.label.lowercase()} selected · " +
                            formatFileSize(summary.totalBytes) + " total.\n" +
                            "Already in cloud: ${summary.alreadyUploaded} · " +
                            "New: ${summary.newCount} (" +
                            formatFileSize(summary.newBytes) + ").\n" +
                            when {
                                !online -> "No internet connection right now."
                                onWifi -> "You are on Wi-Fi."
                                else -> "⚠ You are on mobile data — this " +
                                    "upload can use a lot of data."
                            } +
                            if (duplicates.isNotEmpty())
                                "\n\nSame name and size as cloud files:\n" +
                                    duplicates.take(5)
                                        .joinToString("\n") { "• ${it.name}" } +
                                    if (duplicates.size > 5)
                                        "\n• …and ${duplicates.size - 5} more"
                                    else ""
                            else "",
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        showDuplicateDialog = false
                        onUpload(chosen.map { phoneMediaUri(kind, it.id) })
                    }) { Text(if (duplicates.isNotEmpty())
                        "Upload anyway" else "Start upload") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            showDuplicateDialog = false
                            val duplicateIds = duplicates.mapTo(mutableSetOf()) { it.id }
                            val rest = chosen.filterNot { it.id in duplicateIds }
                            if (rest.isEmpty()) {
                                onMessage("All selected files already look uploaded.")
                            } else {
                                onUpload(rest.map { phoneMediaUri(kind, it.id) })
                            }
                        }) { Text("Skip duplicates") }
                        TextButton(onClick = { showDuplicateDialog = false }) {
                            Text("Cancel")
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun PhoneMediaCard(
    kind: PhoneMediaKind,
    item: PhoneMediaItem,
    uploadStatus: PhoneUploadStatus = PhoneUploadStatus.NotUploaded,
    isSelected: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    val thumbnail = rememberPhoneThumbnail(kind, item)
    GlassCard(
        Modifier.fillMaxWidth()
            .border(
                if (isSelected) 2.dp else 0.dp,
                if (isSelected) accentColor() else Color.Transparent,
                RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onToggle),
    ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(92.dp)
                    .background(driveColors().chip),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbnail != null) {
                    Image(
                        thumbnail.asImageBitmap(), item.name,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        painterResource(
                            if (kind == PhoneMediaKind.Videos) R.drawable.ic_video
                            else R.drawable.ic_image,
                        ),
                        null, tint = AccentCyan, modifier = Modifier.size(34.dp),
                    )
                }
                if (uploadStatus != PhoneUploadStatus.NotUploaded) {
                    Box(
                        Modifier.align(Alignment.TopStart).padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (uploadStatus == PhoneUploadStatus.Uploaded)
                                    SuccessGreen else accentColor())
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            if (uploadStatus == PhoneUploadStatus.Uploaded)
                                "✓ Cloud" else "↑ Uploading",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                }
                // Selection check (top-end) — tap card to toggle.
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .size(24.dp).clip(CircleShape)
                        .background(
                            if (isSelected) accentColor()
                            else Color.Black.copy(alpha = 0.45f),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(painterResource(R.drawable.ic_check), "Selected",
                            tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
                // Preview (bottom-start): opens the system player/viewer.
                Box(
                    Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .size(28.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onPreview),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(
                        if (kind == PhoneMediaKind.Videos) R.drawable.ic_play
                        else R.drawable.ic_image), "Preview",
                        tint = Color.White, modifier = Modifier.size(16.dp))
                }
                if (kind == PhoneMediaKind.Videos && item.durationMs > 0) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            formatMediaDuration(item.durationMs),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                Text(
                    item.name, color = driveColors().text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatFileSize(item.sizeBytes) +
                        if (item.dateModifiedSec > 0)
                            " · " + formatDate(item.dateModifiedSec.toInt())
                        else "",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---- 0.9.7: Downloads / Cleanup / Kill switch ----

@Composable
private fun DownloadsContent(
    downloads: List<DownloadedRecord>,
    cacheSizeBytes: Long,
    cloudFiles: List<DriveFile>,
    onDeleteLocal: (DownloadedRecord) -> Unit,
    onClearDownloads: () -> Unit,
    onClearCache: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var clearConfirm by remember { mutableStateOf(false) }
    val totalBytes = downloads.sumOf { it.sizeBytes }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
                color = driveColors().elevated,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Downloads on this phone",
                        color = driveColors().text, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${downloads.size} files · ${formatFileSize(totalBytes)} " +
                            "in Download/TG Drive. Cache: " +
                            "${formatFileSize(cacheSizeBytes)} (capped, " +
                            "auto-cleaned). A downloaded file is kept once — " +
                            "the cache copy is deleted after saving.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { clearConfirm = true },
                            enabled = downloads.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                                .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                        ) {
                            Text("Clear downloads", color = ErrorRed, maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            modifier = Modifier.weight(1f)
                                .heightIn(min = DesignTokens.ButtonHeightDp.dp),
                        ) {
                            Text("Clear cache", maxLines = 2)
                        }
                    }
                }
            }
        }
        if (downloads.isEmpty()) {
            item {
                Text(
                    "Nothing downloaded yet. Open or Download a cloud file " +
                        "and it will be saved to Download/TG Drive and " +
                        "listed here with an “On phone” badge.",
                    color = driveColors().subText,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(downloads.sortedByDescending { it.downloadedAtMs },
            key = { "dl-${it.messageId}" }) { record ->
            val cloud = cloudFiles.firstOrNull { it.messageId == record.messageId }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cloud != null) FileThumb(cloud, 46.dp)
                        else Icon(painterResource(R.drawable.ic_download), null,
                            tint = accentColor(), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(record.name, color = driveColors().text,
                                fontWeight = FontWeight.SemiBold, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatFileSize(record.sizeBytes)} · " +
                                    formatWith(driveDateFormat, record.downloadedAtMs) +
                                    " · ✓ On phone",
                                color = driveColors().subText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(record.uri),
                                        record.mimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                AppLockGrace.mark()
                                context.startActivity(
                                    Intent.createChooser(intent, record.name))
                            }.onFailure {
                                onMessage("No app on this phone can open ${record.name}.")
                            }
                        }) { Text("Open") }
                        TextButton(onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = record.mimeType
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(record.uri))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                AppLockGrace.mark()
                                context.startActivity(
                                    Intent.createChooser(intent, record.name))
                            }
                        }) { Text("Share") }
                        IconButton(onClick = { onDeleteLocal(record) }) {
                            Icon(painterResource(R.drawable.ic_delete),
                                "Delete phone copy only", tint = ErrorRed)
                        }
                    }
                }
            }
        }
        item {
            Text("Deleting here removes only the phone copy. " +
                "The cloud file stays in your private channel.",
                color = driveColors().subText,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (clearConfirm) {
        AlertDialog(
            onDismissRequest = { clearConfirm = false },
            title = { Text("Clear downloaded phone copies?") },
            text = { Text(
                "${downloads.size} files (${formatFileSize(totalBytes)}) " +
                    "will be deleted from Download/TG Drive. Cloud files stay.") },
            confirmButton = {
                Button(onClick = { clearConfirm = false; onClearDownloads() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRed, contentColor = Color.White)) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CleanupContent(
    files: List<DriveFile>,
    onDeleteFile: (DriveFile) -> Unit,
    onBulkDelete: (List<DriveFile>) -> Unit,
) {
    val groups = remember(files) { duplicateGroups(files) }
    val large = remember(files) { largeFiles(files) }
    var deleteExtrasGroup by remember { mutableStateOf<List<DriveFile>?>(null) }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
                color = driveColors().elevated,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, driveColors().cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Cleanup",
                        color = driveColors().text, fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text("Duplicates (same name + size)",
                        color = driveColors().text, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    if (groups.isEmpty()) {
                        Text("No duplicates found.",
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        items(groups, key = { "dup-${it.first().messageId}" }) { group ->
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("${group.first().name} × ${group.size}",
                        color = driveColors().text,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis, softWrap = false)
                    Text(
                        "${formatFileSize(group.first().sizeBytes)} each · " +
                            "wasted ${formatFileSize(
                                group.first().sizeBytes * (group.size - 1))}",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { deleteExtrasGroup = group }) {
                        Text("Keep newest, delete ${group.size - 1} extra",
                            color = ErrorRed)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Large files",
                color = driveColors().text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        items(large, key = { "large-${it.messageId}" }) { file ->
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    FileThumb(file, 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = driveColors().text,
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis, softWrap = false)
                        Text("${formatFileSize(file.sizeBytes)} · " +
                            formatDate(file.dateEpochSeconds),
                            color = driveColors().subText,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteFile(file) }) {
                        Icon(painterResource(R.drawable.ic_delete),
                            "Delete", tint = ErrorRed)
                    }
                }
            }
        }
    }
    deleteExtrasGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { deleteExtrasGroup = null },
            title = { Text("Delete duplicate copies?") },
            text = { Text(
                "Keep the newest \"${group.first().name}\" and delete " +
                    "${group.size - 1} older copies " +
                    "(${formatFileSize(group.first().sizeBytes * (group.size - 1))})? " +
                    "No trash, no undo.") },
            confirmButton = {
                Button(onClick = {
                    onBulkDelete(group.drop(1))
                    deleteExtrasGroup = null
                }, colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorRed, contentColor = Color.White)) {
                    Text("Delete extras")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteExtrasGroup = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun KillSwitchContent(
    fileCount: Int,
    totalBytes: Long,
    downloadsCount: Int,
    appLockStore: AppLockStore,
    progress: String?,
    onRun: () -> Unit,
    onCancel: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { appLockStore.settings() }
    var authenticated by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    val gate = KillSwitchGate(
        hasPin = settings.hasPin, authenticated = authenticated, typedText = typed)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(bottom = DRIVE_LIST_BOTTOM_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth().border(
            1.dp, ErrorRed.copy(alpha = 0.7f), RoundedCornerShape(20.dp))) {
            Column(Modifier.padding(18.dp)) {
                Text("⚠️ Delete EVERYTHING",
                    color = ErrorRed, fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "This permanently deletes:\n" +
                        "• All $fileCount cloud files (${formatFileSize(totalBytes)}) " +
                        "in your private storage channel\n" +
                        "• $downloadsCount downloaded phone copies " +
                        "(Download/TG Drive)\n" +
                        "• Folders, stars, upload queue and cache\n\n" +
                        "There is NO trash and NO undo. Your Telegram login, " +
                        "the channel itself, app lock and settings stay. " +
                        "Other chats are never touched.",
                    color = driveColors().text,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (progress != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = ErrorRed,
                        modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(progress, color = driveColors().text)
                }
            }
        } else if (!settings.hasPin) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Set an app PIN first",
                        color = driveColors().text,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "For safety, the kill switch needs your app PIN " +
                            "(or fingerprint). Go to Tools → Settings → " +
                            "App lock, set a PIN, then come back.",
                        color = driveColors().subText,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (authenticated) "✓ Identity confirmed"
                        else "1) Confirm it's you",
                        color = if (authenticated) SuccessGreen
                            else driveColors().text,
                        fontWeight = FontWeight.Bold)
                    if (!authenticated) {
                        if (biometricAvailability(context) ==
                            BiometricAvailability.Available) {
                            Button(onClick = {
                                val activity = context as? android.app.Activity
                                if (activity != null) showBiometricPrompt(
                                    activity,
                                    onSuccess = { authenticated = true },
                                    onError = { onMessage(it) },
                                )
                            }) { Text("Use fingerprint") }
                        }
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter { c -> c.isDigit() }
                                .take(6) },
                            label = { Text("App PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(onClick = {
                            if (appLockStore.verifyPin(pin)) {
                                appLockStore.recordSuccess()
                                authenticated = true
                            } else {
                                appLockStore.recordFailure()
                                onMessage("Wrong PIN.")
                            }
                            pin = ""
                        }) { Text("Confirm PIN") }
                    }
                    Text("2) Type DELETE exactly",
                        color = driveColors().text,
                        fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text("Type DELETE") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Button(
            onClick = onRun,
            enabled = gate.canDelete && progress == null,
            colors = ButtonDefaults.buttonColors(
                containerColor = ErrorRed, contentColor = Color.White,
                disabledContainerColor = ErrorRed.copy(alpha = 0.35f),
                disabledContentColor = Color.White.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Delete everything ($fileCount files) — no undo")
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel — keep my files")
        }
    }
}
