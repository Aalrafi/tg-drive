package com.rafi.teledrivenext.drive

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rafi.teledrivenext.MainActivity
import com.rafi.teledrivenext.R
import com.rafi.teledrivenext.auth.TelegramClientProvider
import com.rafi.teledrivenext.core.telegram.MAX_UPLOAD_BYTES
import com.rafi.teledrivenext.core.telegram.StorageSetupState
import com.rafi.teledrivenext.core.telegram.TelegramAuthState
import com.rafi.teledrivenext.core.telegram.formatFileSize
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class UploadJobState { Queued, Uploading, Failed }

data class UploadJob(
    val id: String,
    val uri: String,
    val displayName: String,
    val sizeBytes: Long = -1L,
    val folderId: String? = null,
    val state: UploadJobState = UploadJobState.Queued,
    val progress: Float? = null,
    val error: String? = null,
    /** Gallery taken date for caption metadata (0.10.0), 0 = unknown. */
    val takenMillis: Long = 0L,
)

/** One card per job id, everywhere (0.9.3 duplicate-card fix). */
fun dedupeUploadJobs(jobs: List<UploadJob>): List<UploadJob> =
    jobs.distinctBy { it.id }

/** Global banner is hidden on Transfers: that screen lists the jobs itself. */
fun showTransferBanner(onTransfersTab: Boolean): Boolean = !onTransfersTab

/**
 * Should the foreground service exist at all? (0.9.7 crash fix)
 * Android 15+ caps dataSync/mediaProcessing FGS at ~6 h per 24 h while the
 * app is in the background; exceeding it without stopping in onTimeout()
 * kills the app (ForegroundServiceDidNotStopInTimeException, Rafi's
 * 2026-12-16 report). A paused/idle queue must therefore NOT keep the FGS
 * alive burning that budget: it runs only while a file is uploading, work
 * is queued and not paused, or auto backup is running. dataSync is the
 * compliant type for user-initiated uploads; mediaProcessing is for local
 * transcoding/processing and has the same cap, so it is not an escape.
 */
fun shouldRunForeground(
    jobs: List<UploadJob>, paused: Boolean, systemPaused: Boolean,
    backupActive: Boolean,
): Boolean = backupActive ||
    jobs.any { it.state == UploadJobState.Uploading } ||
    (!paused && !systemPaused &&
        jobs.any { it.state == UploadJobState.Queued })

/**
 * Queue state after Android stops the FGS at its time cap: the in-flight
 * file goes back to Queued (honest restart from the beginning, no fake
 * byte-resume), everything else is untouched. Nothing is lost.
 */
fun applySystemTimeout(jobs: List<UploadJob>): List<UploadJob> = jobs.map {
    if (it.state == UploadJobState.Uploading) it.copy(
        state = UploadJobState.Queued, progress = null,
        error = "Paused by Android time limit — will restart from the beginning",
    ) else it
}

object UploadJobCodec {
    private fun enc(s: String?): String =
        URLEncoder.encode(s ?: "", "UTF-8")
    private fun dec(s: String): String? =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrNull()?.ifBlank { null }

    fun encode(jobs: List<UploadJob>): String = jobs.joinToString("\n") { j ->
        listOf(enc(j.id), enc(j.uri), enc(j.displayName), j.sizeBytes.toString(),
            enc(j.folderId), j.state.name, enc(j.error),
            j.takenMillis.toString()).joinToString("\t")
    }

    fun decode(raw: String?): List<UploadJob> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 7) return@mapNotNull null
            val state = runCatching { UploadJobState.valueOf(p[5]) }
                .getOrDefault(UploadJobState.Queued)
            UploadJob(
                id = dec(p[0]) ?: return@mapNotNull null,
                uri = dec(p[1]) ?: return@mapNotNull null,
                displayName = dec(p[2]) ?: "file",
                sizeBytes = p[3].toLongOrNull() ?: -1L,
                folderId = dec(p[4]),
                // Process died mid-upload: re-queue, never claim progress.
                state = if (state == UploadJobState.Uploading)
                    UploadJobState.Queued else state,
                error = dec(p[6]),
                takenMillis = p.getOrNull(7)?.toLongOrNull() ?: 0L,
            )
        }.let(::dedupeUploadJobs)
    }
}

/**
 * Persistent upload queue owned by [UploadService] (foreground, dataSync),
 * so uploads continue with the screen off / app in background. Pause
 * semantics are honest: the current file finishes, then the queue stops
 * before the next file. No fake byte-level resume.
 */
object UploadQueue {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _jobs = MutableStateFlow<List<UploadJob>>(emptyList())
    val jobs: StateFlow<List<UploadJob>> = _jobs.asStateFlow()
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()
    /** Android stopped the FGS at the dataSync time cap (0.9.7). */
    private val _systemPaused = MutableStateFlow(false)
    val systemPaused: StateFlow<Boolean> = _systemPaused.asStateFlow()
    /** True while auto backup runs: keeps the FGS (and TDLib) alive. */
    val backupActive = MutableStateFlow(false)
    @Volatile var completedThisSession = 0
        private set
    @Volatile private var processing = false
    @Volatile private var processingJob: Job? = null
    /** Job ids the user cancelled mid-upload (1.0.5): suppress Failed. */
    private val cancelledIds = mutableSetOf<String>()
    @Volatile private var loaded = false
    private val placeCache = mutableMapOf<String, String?>()

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences("teledrive_upload_queue", Context.MODE_PRIVATE)

    @Synchronized
    fun init(context: Context) {
        if (loaded) return
        loaded = true
        // Corrupt persisted queue must never crash startup (0.9.8).
        runCatching {
            val p = prefs(context)
            _jobs.value = UploadJobCodec.decode(p.getString("jobs", null))
            _paused.value = p.getBoolean("paused", false)
            _systemPaused.value = p.getBoolean("system_paused", false)
        }
    }

    private fun persist(context: Context) {
        prefs(context).edit()
            .putString("jobs", UploadJobCodec.encode(_jobs.value))
            .putBoolean("paused", _paused.value)
            .putBoolean("system_paused", _systemPaused.value)
            .apply()
    }

    private fun update(context: Context, transform: (List<UploadJob>) -> List<UploadJob>) {
        _jobs.value = dedupeUploadJobs(transform(_jobs.value))
        persist(context)
    }

    /** Returns how many were newly queued (already-queued URIs skipped). */
    fun enqueue(context: Context, uris: List<Uri>, folderId: String?): Int {
        init(context)
        val app = context.applicationContext
        var added = 0
        for (uri in uris) {
            // Persist read access where the picker offers it, so the queue
            // survives process death. MediaStore URIs rely on media
            // permission instead; failure is honest at upload time.
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (_jobs.value.any { it.uri == uri.toString() &&
                    it.state != UploadJobState.Failed }) continue
            var name = "file"
            var size = -1L
            var taken = 0L
            runCatching {
                app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (ni >= 0) c.getString(ni)?.takeIf { it.isNotBlank() }
                            ?.let { name = it }
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                        val ti = c.getColumnIndex("datetaken")
                        if (ti >= 0 && !c.isNull(ti)) taken = c.getLong(ti)
                        if (taken <= 0L) {
                            val mi = c.getColumnIndex("date_modified")
                            if (mi >= 0 && !c.isNull(mi)) taken = c.getLong(mi) * 1000L
                        }
                    }
                }
            }
            update(app) {
                it + UploadJob(UUID.randomUUID().toString(), uri.toString(),
                    name, size, folderId, takenMillis = taken)
            }
            added++
        }
        if (added > 0) {
            // Enqueue is a foreground user action: a system-paused queue
            // may run again (0.9.7).
            if (_systemPaused.value) { _systemPaused.value = false; persist(app) }
            startService(app)
        }
        return added
    }

    fun pause(context: Context) {
        init(context)
        _paused.value = true
        persist(context)
        // If a file is uploading the service stays to finish it and shows
        // Paused/Resume; if only queued, refresh() stops the service so a
        // paused queue never burns the Android FGS time budget (0.9.7).
        startService(context)
    }

    fun resume(context: Context) {
        init(context)
        _paused.value = false
        _systemPaused.value = false
        persist(context)
        startService(context)
    }

    /**
     * Android called Service.onTimeout: the dataSync FGS budget is spent.
     * Persist the queue as system-paused and cancel the in-flight upload
     * attempt. The file restarts from the beginning on resume; note the
     * already-sent TDLib message may still complete server-side, so a rare
     * duplicate in the channel is possible after a timeout mid-file.
     */
    fun onSystemTimeout(context: Context) {
        init(context)
        _systemPaused.value = true
        _jobs.value = dedupeUploadJobs(applySystemTimeout(_jobs.value))
        persist(context)
        processingJob?.cancel()
    }

    /** User opened the app: resume a system-paused queue (0.9.7). */
    fun onAppForegrounded(context: Context) {
        // 0.9.8: do NOT auto-restart the FGS on app open after a system
        // timeout. If the dataSync budget is still spent, startForeground
        // can fail and Android kills the app at splash (likely 0.9.7
        // startup crash). Queue stays system-paused; Transfers shows
        // Resume, and enqueue/Resume (user actions) restart it.
        runCatching { init(context) }
    }

    fun hasActiveWork(): Boolean = shouldRunForeground(
        _jobs.value, _paused.value, _systemPaused.value, backupActive.value)

    /**
     * Cancel one job anytime (1.0.5): queued/failed just leave the
     * queue; the uploading file is cancelled immediately via TDLib
     * (unsent message deleted), not after it finishes. A cancelled
     * file can be picked again; backup re-checks the cloud first, so
     * no duplicate is created on a later run.
     */
    fun cancel(context: Context, id: String) {
        init(context)
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        if (job.state == UploadJobState.Uploading) {
            synchronized(cancelledIds) { cancelledIds += id }
            TelegramClientProvider.get(
                context.applicationContext as Application)
                .cancelPendingUploads()
        }
        update(context) { list -> list.filterNot { it.id == id } }
        startService(context)
    }

    /** Cancel everything: current file now + all queued (1.0.5). */
    fun cancelAll(context: Context) {
        init(context)
        synchronized(cancelledIds) {
            cancelledIds += _jobs.value.map { it.id }
        }
        TelegramClientProvider.get(context.applicationContext as Application)
            .cancelPendingUploads()
        update(context) { emptyList() }
        startService(context)
    }

    fun retry(context: Context, id: String) {
        init(context)
        update(context) { list ->
            list.map { if (it.id == id) it.copy(
                state = UploadJobState.Queued, error = null, progress = null) else it }
        }
        _paused.value = false
        _systemPaused.value = false
        persist(context)
        startService(context)
    }

    /** Kill switch: drop every queued/failed job and pause (0.9.7). */
    fun clearAll(context: Context) {
        init(context)
        _paused.value = true
        _jobs.value = emptyList()
        persist(context)
        processingJob?.cancel()
    }

    fun startService(context: Context) {
        init(context)
        // Never start the FGS when there is nothing to do: an idle/paused
        // service only burns Android's ~6 h/day dataSync budget (0.9.7).
        // If it is already running, its flow collectors stop it.
        if (!hasActiveWork()) return
        runCatching {
            ContextCompat.startForegroundService(
                context.applicationContext,
                Intent(context.applicationContext, UploadService::class.java)
                    .setAction(UploadService.ACTION_START),
            )
        }
    }

    /** Called by the service; runs the queue until empty or paused. */
    fun ensureProcessing(context: Context) {
        init(context)
        synchronized(this) {
            if (processing) return
            processing = true
        }
        processingJob = scope.launch {
            try {
                processLoop(context.applicationContext)
            } catch (e: CancellationException) {
                // System timeout: queue already persisted as system-paused.
                throw e
            } finally {
                synchronized(this@UploadQueue) { processing = false }
                // Jobs may have arrived while finishing.
                if (!_paused.value && !_systemPaused.value &&
                    _jobs.value.any { it.state == UploadJobState.Queued }) {
                    ensureProcessing(context)
                }
            }
        }
    }

    private suspend fun processLoop(app: Context) {
        val client = TelegramClientProvider.get(app as Application)
        client.start()
        // Mirror TDLib progress onto the uploading job.
        val progressJob = scope.launch {
            client.transfer.collect { transfer ->
                if (transfer == null || !transfer.isUpload) return@collect
                val current = _jobs.value.firstOrNull {
                    it.state == UploadJobState.Uploading &&
                        it.displayName == transfer.fileName
                } ?: return@collect
                if (current.progress != transfer.fraction) {
                    update(app) { list ->
                        list.map { if (it.id == current.id)
                            it.copy(progress = transfer.fraction) else it }
                    }
                }
            }
        }
        try {
            while (true) {
                if (_paused.value || _systemPaused.value) return
                val job = _jobs.value.firstOrNull {
                    it.state == UploadJobState.Queued } ?: return
                update(app) { list -> list.map {
                    if (it.id == job.id) it.copy(
                        state = UploadJobState.Uploading, progress = 0f) else it } }
                val error = uploadOne(app, job)
                val wasCancelled = synchronized(cancelledIds) {
                    cancelledIds.remove(job.id)
                }
                if (wasCancelled) {
                    update(app) { list -> list.filterNot { it.id == job.id } }
                } else if (error == null) {
                    completedThisSession++
                    update(app) { list -> list.filterNot { it.id == job.id } }
                } else {
                    update(app) { list -> list.map {
                        if (it.id == job.id) it.copy(
                            state = UploadJobState.Failed, progress = null,
                            error = error) else it } }
                }
            }
        } finally {
            progressJob.cancel()
        }
    }

    /** Returns null on success, honest error text on failure. */
    private suspend fun uploadOne(app: Context, job: UploadJob): String? {
        val uri = Uri.parse(job.uri)
        val dir = File(app.cacheDir, "upload_queue/${job.id}").apply { mkdirs() }
        try {
            val safeName = job.displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .ifBlank { "file" }
            val staged = File(dir, safeName)
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        staged.outputStream().use { input.copyTo(it) }
                    } != null
                }.getOrDefault(false)
            }
            if (!copied || !staged.exists() || staged.length() == 0L) {
                return "Could not read this file anymore (permission lost?). " +
                    "Pick it again to retry."
            }
            if (staged.length() > MAX_UPLOAD_BYTES) {
                return "${job.displayName} is ${formatFileSize(staged.length())}, " +
                    "larger than the 2 GB limit of this version."
            }
            val client = TelegramClientProvider.get(app as Application)
            val kind = classifyFile(job.displayName,
                app.contentResolver.getType(uri) ?: "")
            val meta = if (kind == FileKind.Image || kind == FileKind.Video) {
                readPhotoMeta(staged)
            } else PhotoMeta()
            val place = if (meta.latitude != null && meta.longitude != null) {
                placeNameFor(app, meta.latitude, meta.longitude, placeCache)
            } else null
            val caption = takenCaption(
                takenMillis = job.takenMillis.takeIf { it > 0L }
                    ?: meta.takenMillis
                    ?: filenameTakenMillis(job.displayName),
                kind = kind, place = place,
                latitude = meta.latitude, longitude = meta.longitude)
            val messageId = client.uploadDocumentAwait(
                staged.absolutePath, job.displayName, staged.length(),
                caption = caption)
                ?: return "Upload failed. Check connection and retry."
            // Folder assignment (local metadata), if a folder was chosen.
            if (job.folderId != null) {
                val account = (client.state.value as? TelegramAuthState.Ready)?.account
                val chatId = (client.storageSetup.value as?
                    StorageSetupState.Ready)?.chatId
                if (account != null && chatId != null) {
                    val store = FolderStore(app)
                    val state = store.load(account.id, chatId)
                    store.save(account.id, chatId,
                        state.moveFile(messageId, job.folderId))
                }
            }
            return null
        } finally {
            dir.deleteRecursively()
        }
    }
}

class UploadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        UploadQueue.init(this)
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Uploads",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "TG Drive background upload progress"
            })
        scope.launch {
            UploadQueue.jobs.collect { refresh() }
        }
        scope.launch {
            UploadQueue.paused.collect { refresh() }
        }
        scope.launch {
            UploadQueue.backupActive.collect { refresh() }
        }
        scope.launch {
            UploadQueue.systemPaused.collect { refresh() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> UploadQueue.pause(this)
            ACTION_RESUME -> UploadQueue.resume(this)
            ACTION_CANCEL_ALL -> UploadQueue.cancelAll(this)
        }
        // startForegroundService() contract: must call startForeground
        // promptly even if refresh() then stops us for having no work.
        if (!startForegroundWith(buildNotification())) {
            // Budget spent / not allowed: stop now instead of letting
            // Android kill the whole app for missing startForeground.
            UploadQueue.onSystemTimeout(this)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (UploadQueue.hasActiveWork()) UploadQueue.ensureProcessing(this)
        refresh()
        // NOT_STICKY (0.9.7): the queue is persisted; a sticky restart from
        // the background could re-enter the FGS with no user action and
        // burn the dataSync budget. Resume happens on app open / enqueue.
        return START_NOT_STICKY
    }

    /**
     * Android 15+ (API 35): dataSync FGS reached its ~6 h/24 h background
     * cap. We have only a few seconds to stop, or the system kills the app
     * with ForegroundServiceDidNotStopInTimeException (the 2026-12-16
     * crash). Persist + notify + stop immediately; no heavy work here.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        handleSystemTimeout(startId)
    }

    override fun onTimeout(startId: Int) {
        handleSystemTimeout(startId)
    }

    private fun handleSystemTimeout(startId: Int) {
        UploadQueue.onSystemTimeout(this)
        releaseWakeLock()
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(TIMEOUT_NOTIFICATION_ID, timeoutNotification())
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun timeoutNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_upload)
            .setContentTitle("Uploads paused by Android time limit")
            .setContentText(
                "Open TG Drive to resume — files restart from the beginning")
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()

    private fun refresh() = runCatching { refreshLocked() }.getOrDefault(Unit)

    private fun refreshLocked() {
        val jobs = UploadQueue.jobs.value
        // Paused/idle/system-paused: stop, never burn the FGS cap (0.9.7).
        val active = UploadQueue.hasActiveWork()
        if (!active) {
            releaseWakeLock()
            if (UploadQueue.completedThisSession > 0 &&
                jobs.none { it.state == UploadJobState.Queued }) {
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(DONE_NOTIFICATION_ID, doneNotification(
                    UploadQueue.completedThisSession,
                    jobs.count { it.state == UploadJobState.Failed }))
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        if (jobs.any { it.state == UploadJobState.Uploading }) acquireWakeLock()
        else releaseWakeLock()
        startForegroundWith(buildNotification())
    }

    private fun startForegroundWith(notification: Notification): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "TGDrive:upload").apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L) // 1 h chunks; refresh re-acquires, idle releases
        }
    }

    private fun releaseWakeLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_TRANSFERS, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(this, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(this, requestCode,
            Intent(this, UploadService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun buildNotification(): Notification {
        val jobs = UploadQueue.jobs.value
        val uploading = jobs.firstOrNull { it.state == UploadJobState.Uploading }
        val queued = jobs.count { it.state == UploadJobState.Queued }
        val paused = UploadQueue.paused.value
        val percent = uploading?.progress?.let { (it * 100).toInt() }
        val title = when {
            paused && uploading != null -> "Uploading — pauses after this file (Cancel stops now)"
            paused -> "Uploads paused"
            uploading != null -> "Uploading ${uploading.displayName}"
            UploadQueue.backupActive.value -> "Auto backup running"
            else -> "Uploads queued"
        }
        val text = buildString {
            if (percent != null) append("$percent%")
            if (queued > 0) {
                if (isNotEmpty()) append(" · ")
                append("$queued more waiting")
            }
            if (isEmpty()) append("TG Drive is uploading in the background")
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_upload)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (uploading != null && percent != null) {
            builder.setProgress(100, percent, false)
        } else if (uploading != null) {
            builder.setProgress(0, 0, true)
        }
        if (paused) {
            builder.addAction(R.drawable.ic_play, "Resume",
                actionIntent(ACTION_RESUME, 3))
        } else {
            builder.addAction(R.drawable.ic_close, "Pause",
                actionIntent(ACTION_PAUSE, 2))
        }
        builder.addAction(R.drawable.ic_close, "Cancel all",
            actionIntent(ACTION_CANCEL_ALL, 4))
        return builder.build()
    }

    private fun doneNotification(completed: Int, failed: Int): Notification {
        val text = if (failed > 0) {
            "$completed uploaded, $failed failed — open Transfers to retry"
        } else {
            "$completed file(s) uploaded to TG Drive"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_check)
            .setContentTitle("Uploads finished")
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
    }

    companion object {
        const val ACTION_START = "com.rafi.teledrivenext.action.UPLOAD_START"
        const val ACTION_PAUSE = "com.rafi.teledrivenext.action.UPLOAD_PAUSE"
        const val ACTION_RESUME = "com.rafi.teledrivenext.action.UPLOAD_RESUME"
        const val ACTION_CANCEL_ALL = "com.rafi.teledrivenext.action.UPLOAD_CANCEL_ALL"
        const val EXTRA_OPEN_TRANSFERS = "open_transfers"
        private const val CHANNEL_ID = "tg_drive_uploads"
        private const val NOTIFICATION_ID = 4201
        private const val DONE_NOTIFICATION_ID = 4202
        private const val TIMEOUT_NOTIFICATION_ID = 4203
    }
}
