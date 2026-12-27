package com.rafi.teledrivenext.core.telegram

import android.content.Context
import android.os.Build
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Single TDLib client for TG Drive. Existing users recover files by
 * rediscovering the private storage channel; this class never deletes
 * or recreates a channel that already holds files.
 */
class TelegramAuthClient(
    context: Context,
    private val applicationVersion: String,
    private val credentialsProvider: () -> TelegramApiCredentials?,
    private val databaseEncryptionKeyProvider: () -> ByteArray,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendMutex = Mutex()

    private val _state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Starting)
    val state: StateFlow<TelegramAuthState> = _state.asStateFlow()
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _storageSetup = MutableStateFlow<StorageSetupState>(StorageSetupState.NotChecked)
    val storageSetup: StateFlow<StorageSetupState> = _storageSetup.asStateFlow()
    private val _driveFiles = MutableStateFlow<List<DriveFile>>(emptyList())
    val driveFiles: StateFlow<List<DriveFile>> = _driveFiles.asStateFlow()
    private val _filesLoading = MutableStateFlow(false)
    val filesLoading: StateFlow<Boolean> = _filesLoading.asStateFlow()
    private val _filesError = MutableStateFlow<String?>(null)
    val filesError: StateFlow<String?> = _filesError.asStateFlow()
    private val _listingDiagnostics = MutableStateFlow(ListingDiagnostics())
    val listingDiagnostics: StateFlow<ListingDiagnostics> = _listingDiagnostics.asStateFlow()
    private val _transfer = MutableStateFlow<TransferProgress?>(null)
    val transfer: StateFlow<TransferProgress?> = _transfer.asStateFlow()
    private val _storageStatus = MutableStateFlow<String?>(null)
    val storageStatus: StateFlow<String?> = _storageStatus.asStateFlow()
    private val _downloadedFile = MutableStateFlow<DownloadedDriveFile?>(null)
    val downloadedFile: StateFlow<DownloadedDriveFile?> = _downloadedFile.asStateFlow()
    private val _transferHistory = MutableStateFlow<List<TransferHistoryItem>>(emptyList())
    val transferHistory: StateFlow<List<TransferHistoryItem>> = _transferHistory.asStateFlow()
    private val _rediscovery = MutableStateFlow<StorageRediscoveryState>(StorageRediscoveryState.Idle)
    val rediscovery: StateFlow<StorageRediscoveryState> = _rediscovery.asStateFlow()
    private val _channelStats = MutableStateFlow<Map<Long, ChannelFileStats>>(emptyMap())
    val channelStats: StateFlow<Map<Long, ChannelFileStats>> = _channelStats.asStateFlow()
    private val _lastUploaded = MutableStateFlow<UploadedDriveFile?>(null)
    val lastUploaded: StateFlow<UploadedDriveFile?> = _lastUploaded.asStateFlow()

    @Volatile var suppressBetterChannelPrompt: Boolean = false

    private var client: Client? = null
    private var storageChatId: Long? = null
    private var storageTitle: String = "TG Drive Storage"
    private val pendingUploads = ConcurrentHashMap<Long, PendingUpload>()
    private val pendingDownloads = ConcurrentHashMap<Int, PendingDownload>()
    private var listingJobActive = false

    fun start() {
        if (client != null) return
        val credentials = credentialsProvider()
        if (credentials == null || !credentials.isValid()) {
            _state.value = TelegramAuthState.NeedsApiCredentials
            return
        }
        _state.value = TelegramAuthState.Starting
        try {
            System.loadLibrary("tdjni")
        } catch (error: Throwable) {
            _lastError.value = "Could not load the Telegram engine: ${error.message}"
            _state.value = TelegramAuthState.Closed
            return
        }
        client = Client.create(::onUpdate, { }, { error ->
            _lastError.value = error.message
        })
    }

    fun restart() {
        closeInternal()
        start()
    }

    fun logout() {
        scope.launch {
            _state.value = TelegramAuthState.LoggingOut
            runCatching { send(TdApi.LogOut()) }
        }
    }

    fun clearError() { _lastError.value = null }
    fun clearStorageStatus() { _storageStatus.value = null }
    fun consumeDownloadedFile() { _downloadedFile.value = null }
    fun consumeLastUploaded() { _lastUploaded.value = null }
    fun clearCompletedTransfers() {
        _transferHistory.value = _transferHistory.value.filterNot { it.success }
    }

    fun submitPhoneNumber(phoneNumber: String) {
        scope.launch {
            runCatching {
                send(TdApi.SetAuthenticationPhoneNumber(phoneNumber, null))
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun submitCode(code: String) {
        scope.launch {
            runCatching { send(TdApi.CheckAuthenticationCode(code)) }
                .onFailure { _lastError.value = it.message }
        }
    }

    fun resendCode() {
        scope.launch {
            runCatching { send(TdApi.ResendAuthenticationCode()) }
                .onFailure { _lastError.value = it.message }
        }
    }

    fun submitPassword(password: String) {
        scope.launch {
            runCatching { send(TdApi.CheckAuthenticationPassword(password)) }
                .onFailure { _lastError.value = it.message }
        }
    }

    fun requestQrCodeAuthentication() {
        scope.launch {
            runCatching { send(TdApi.RequestQrCodeAuthentication(longArrayOf())) }
                .onFailure { _lastError.value = it.message }
        }
    }

    fun ensureStorageSetup() {
        scope.launch { discoverAndBind(autoCreate = false) }
    }

    fun searchStorageCandidates() {
        scope.launch { discoverAndBind(autoCreate = false) }
    }

    fun createStorageChannel() {
        scope.launch {
            _storageSetup.value = StorageSetupState.Creating
            runCatching {
                val created = createPrivateChannelAwait("TeleDrive Next Storage")
                activateStorageChannel(created.chatId, created.title)
            }.onFailure {
                _storageSetup.value = StorageSetupState.Failed(
                    it.message ?: "Could not create the private storage channel.",
                )
            }
        }
    }

    fun activateStorageChannel(chatId: Long, title: String) {
        storageChatId = chatId
        storageTitle = title
        _storageSetup.value = StorageSetupState.Ready(chatId, title)
        refreshDriveFiles()
    }

    fun resetStorageSetup() {
        storageChatId = null
        _driveFiles.value = emptyList()
        _storageSetup.value = StorageSetupState.NotChecked
    }

    fun refreshDriveFiles() {
        val chatId = storageChatId ?: return
        if (listingJobActive) return
        listingJobActive = true
        scope.launch {
            _filesLoading.value = true
            _filesError.value = null
            try {
                val listed = listChannelFiles(chatId)
                _driveFiles.value = listed.files
                _listingDiagnostics.value = listed.diagnostics
                maybePromptBetterChannel(listed.files.size)
            } catch (error: Exception) {
                _filesError.value = error.message ?: "Could not load files."
            } finally {
                _filesLoading.value = false
                listingJobActive = false
            }
        }
    }

    fun findStorageChannelAgain() {
        scope.launch {
            _rediscovery.value = StorageRediscoveryState.Searching
            runCatching {
                val candidates = countCandidatesAwait(discoverCandidates())
                _rediscovery.value = StorageRediscoveryState.Found(
                    candidates = candidates,
                    currentChatId = storageChatId,
                    automaticPrompt = false,
                )
            }.onFailure {
                _rediscovery.value = StorageRediscoveryState.Failed(
                    it.message ?: "Could not search storage channels.",
                )
            }
        }
    }

    fun dismissRediscovery() {
        _rediscovery.value = StorageRediscoveryState.Idle
    }

    fun searchChannelCandidates(onDone: (Result<List<StorageChannelCandidate>>) -> Unit) {
        scope.launch {
            onDone(runCatching { discoverCandidates() })
        }
    }

    fun countCandidates(
        candidates: List<StorageChannelCandidate>,
        onDone: (List<StorageChannelCandidate>) -> Unit,
    ) {
        scope.launch { onDone(countCandidatesAwait(candidates)) }
    }

    fun createPrivateChannel(
        title: String,
        onDone: (StorageChannelCandidate?, String?) -> Unit,
    ) {
        scope.launch {
            runCatching { createPrivateChannelAwait(title) }
                .onSuccess { onDone(it, null) }
                .onFailure { onDone(null, it.message) }
        }
    }

    fun refreshChannelStats(chatIds: List<Long>) {
        scope.launch {
            val stats = chatIds.associateWith { chatId ->
                val files = runCatching { listChannelFiles(chatId).files }.getOrDefault(emptyList())
                ChannelFileStats(chatId, files.size, files.sumOf { it.sizeBytes })
            }
            _channelStats.value = stats
        }
    }

    suspend fun fetchChannelDocumentsAwait(chatId: Long): List<DriveFile>? =
        runCatching { listChannelFiles(chatId).files }.getOrNull()

    suspend fun uploadDocumentAwait(
        path: String,
        displayName: String,
        sizeBytes: Long,
        caption: String? = null,
        chatId: Long? = null,
    ): Long? {
        val target = chatId ?: storageChatId ?: return null
        if (sizeBytes > MAX_UPLOAD_BYTES) return null
        _transfer.value = TransferProgress("Uploading", displayName, 0f, true)
        return try {
            val content = TdApi.InputMessageDocument(
                TdApi.InputDocument(TdApi.InputFileLocal(path), null, true),
                TdApi.FormattedText(caption.orEmpty(), null),
            )
            val sent = send(TdApi.SendMessage(target, null, null, null, null, content)) as TdApi.Message
            val messageId = awaitUpload(sent, displayName)
            if (messageId != null) {
                _lastUploaded.value = UploadedDriveFile(messageId, displayName)
                addHistory("Uploaded", displayName, true)
                if (target == storageChatId) refreshDriveFiles()
            } else {
                addHistory("Upload failed", displayName, false)
            }
            messageId
        } catch (error: Exception) {
            _lastError.value = error.message
            addHistory("Upload failed", displayName, false)
            null
        } finally {
            _transfer.value = null
        }
    }

    fun downloadDriveFile(file: DriveFile) {
        scope.launch {
            _transfer.value = TransferProgress("Downloading", file.name, 0f, false)
            try {
                val path = downloadFileAwait(file) ?: error("Download failed.")
                _downloadedFile.value = DownloadedDriveFile(
                    file.fileId, file.name, file.mimeType, path, file.messageId, file.chatId,
                )
                addHistory("Downloaded", file.name, true)
                refreshDriveFiles()
            } catch (error: Exception) {
                _lastError.value = error.message
                addHistory("Download failed", file.name, false)
            } finally {
                _transfer.value = null
            }
        }
    }

    suspend fun downloadFileAwait(file: DriveFile): String? {
        if (file.isDownloaded && !file.localPath.isNullOrBlank() && File(file.localPath).exists()) {
            return file.localPath
        }
        val downloaded = send(TdApi.DownloadFile(file.fileId, 32, 0L, 0L, true)) as TdApi.File
        return downloaded.local?.path?.takeIf { downloaded.local.isDownloadingCompleted }
    }

    suspend fun downloadThumbnailAwait(file: DriveFile): String? {
        val thumbId = file.thumbnailFileId ?: return file.thumbnailLocalPath
        file.thumbnailLocalPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { return it }
        val downloaded = runCatching {
            send(TdApi.DownloadFile(thumbId, 1, 0L, 0L, true)) as TdApi.File
        }.getOrNull() ?: return null
        return downloaded.local?.path?.takeIf { downloaded.local.isDownloadingCompleted }
    }

    fun deleteDriveFile(file: DriveFile) {
        scope.launch {
            val chatId = file.chatId.takeIf { it != 0L } ?: storageChatId ?: return@launch
            runCatching {
                send(TdApi.DeleteMessages(chatId, longArrayOf(file.messageId), true))
            }.onFailure { _lastError.value = it.message }
            if (chatId == storageChatId) refreshDriveFiles()
        }
    }

    fun removeDownload(file: DriveFile) {
        scope.launch { deleteLocalCachedFile(file.fileId) }
    }

    suspend fun deleteLocalCachedFile(fileId: Int) {
        runCatching { send(TdApi.DeleteFile(fileId)) }
    }

    fun cancelPendingUploads() {
        scope.launch {
            pendingUploads.keys.forEach { messageId ->
                val chatId = storageChatId ?: return@forEach
                runCatching {
                    send(TdApi.DeleteMessages(chatId, longArrayOf(messageId), true))
                }
            }
            pendingUploads.clear()
            _transfer.value = null
        }
    }

    suspend fun editCaptionAwait(chatId: Long, messageId: Long, caption: String): Boolean =
        runCatching {
            send(
                TdApi.EditMessageCaption(
                    chatId,
                    messageId,
                    null,
                    TdApi.FormattedText(caption, null),
                    false,
                ),
            )
            true
        }.getOrDefault(false)

    suspend fun deleteAllStorageFiles(onProgress: (Int) -> Unit): KillSwitchResult {
        val chatId = storageChatId ?: return KillSwitchResult(0, 0, "No storage channel.")
        var deleted = 0
        var error: String? = null
        repeat(20) {
            val files = fetchChannelDocumentsAwait(chatId).orEmpty()
            if (files.isEmpty()) return KillSwitchResult(deleted, 0, error)
            files.chunked(100).forEach { chunk ->
                runCatching {
                    send(TdApi.DeleteMessages(chatId, chunk.map { it.messageId }.toLongArray(), true))
                    deleted += chunk.size
                    onProgress(deleted)
                }.onFailure { error = it.message }
            }
            delay(400)
        }
        val remaining = fetchChannelDocumentsAwait(chatId)?.size ?: -1
        return KillSwitchResult(deleted, remaining.coerceAtLeast(0), error)
    }

    suspend fun capStorageFileCache(bytes: Long) {
        runCatching {
            send(
                TdApi.OptimizeStorage(
                    bytes,
                    -1,
                    -1,
                    -1,
                    null,
                    longArrayOf(),
                    longArrayOf(),
                    false,
                    0,
                ),
            )
        }
    }

    private suspend fun discoverAndBind(autoCreate: Boolean) {
        if (_state.value !is TelegramAuthState.Ready) return
        _storageSetup.value = StorageSetupState.Searching
        try {
            val candidates = countCandidatesAwait(discoverCandidates())
            when (val decision = decideRestore(candidates)) {
                RestorePick.None -> {
                    _storageSetup.value = if (autoCreate) {
                        createStorageChannel()
                        StorageSetupState.Creating
                    } else {
                        StorageSetupState.NoneFound
                    }
                }
                is RestorePick.Bind -> activateStorageChannel(decision.candidate.chatId, decision.candidate.title)
                is RestorePick.Choose -> _storageSetup.value = StorageSetupState.NeedsChoice(decision.candidates)
            }
        } catch (error: Exception) {
            _storageSetup.value = StorageSetupState.Failed(
                error.message ?: "Could not find the private storage channel.",
            )
        }
    }

    private suspend fun discoverCandidates(): List<StorageChannelCandidate> {
        loadAllChats()
        val found = linkedMapOf<Long, StorageChannelCandidate>()
        suspend fun consider(chatId: Long) {
            val chat = runCatching { send(TdApi.GetChat(chatId)) as TdApi.Chat }.getOrNull() ?: return
            val candidate = candidateFromChat(chat) ?: return
            found[candidate.chatId] = candidate
        }
        val local = runCatching {
            send(TdApi.GetChats(TdApi.ChatListMain(), 200)) as TdApi.Chats
        }.getOrNull()
        local?.chatIds?.forEach { consider(it) }
        listOf("TeleDrive Next Storage", "TG Drive Storage").forEach { query ->
            val searched = runCatching {
                send(TdApi.SearchChatsOnServer(query, TdApi.SearchChatTypeFilterChannel(), 50)) as TdApi.Chats
            }.getOrNull()
            searched?.chatIds?.forEach { consider(it) }
            val localSearch = runCatching {
                send(TdApi.SearchChats(query, TdApi.SearchChatTypeFilterChannel(), 50)) as TdApi.Chats
            }.getOrNull()
            localSearch?.chatIds?.forEach { consider(it) }
        }
        return found.values.sortedByDescending { it.lastMessageEpochSeconds }
    }

    private suspend fun loadAllChats() {
        repeat(20) {
            val result = runCatching { send(TdApi.LoadChats(TdApi.ChatListMain(), 100)) }.getOrNull()
            if (result is TdApi.Error && result.code == 404) return
            if (result is TdApi.Ok && it > 0) delay(50)
        }
    }

    private suspend fun candidateFromChat(chat: TdApi.Chat): StorageChannelCandidate? {
        val type = chat.type as? TdApi.ChatTypeSupergroup ?: return null
        if (!type.isChannel) return null
        val supergroup = runCatching {
            send(TdApi.GetSupergroup(type.supergroupId)) as TdApi.Supergroup
        }.getOrNull() ?: return null
        if (!supergroup.status.let { it is TdApi.ChatMemberStatusCreator || it is TdApi.ChatMemberStatusAdministrator }) {
            // Still accept channels the user created; membership can lag after login.
        }
        val username = supergroup.usernames?.activeUsernames?.firstOrNull()
        if (!username.isNullOrBlank()) return null
        if (!isStorageTitle(chat.title)) return null
        return StorageChannelCandidate(
            chatId = chat.id,
            title = chat.title,
            lastMessageEpochSeconds = chat.lastMessage?.date ?: 0,
        )
    }

    private suspend fun countCandidatesAwait(
        candidates: List<StorageChannelCandidate>,
    ): List<StorageChannelCandidate> = candidates.map { candidate ->
        val files = runCatching { listChannelFiles(candidate.chatId, cap = 200).files.size }.getOrDefault(-1)
        candidate.copy(
            documentCountEstimate = files,
            documentCountCapped = files >= 200,
        )
    }

    private suspend fun createPrivateChannelAwait(title: String): StorageChannelCandidate {
        val chat = send(
            TdApi.CreateNewSupergroupChat(title, false, true, "TG Drive private storage", null, 0, false),
        ) as TdApi.Chat
        return StorageChannelCandidate(chat.id, chat.title, chat.lastMessage?.date ?: 0, 0, false)
    }

    private suspend fun listChannelFiles(chatId: Long, cap: Int = 5000): ListedFiles {
        runCatching { send(TdApi.OpenChat(chatId)) }
        val byId = linkedMapOf<Long, DriveFile>()
        var fromMessageId = 0L
        var pages = 0
        var historyMessages = 0
        var lastOldest = Long.MAX_VALUE
        while (pages < 80 && byId.size < cap) {
            val history = send(TdApi.GetChatHistory(chatId, fromMessageId, 0, 100, false)) as TdApi.Messages
            val messages = history.messages ?: emptyArray()
            if (messages.isEmpty()) break
            pages++
            historyMessages += messages.size
            messages.forEach { message ->
                mapMessage(chatId, message)?.let { byId[it.messageId] = it }
            }
            val oldest = messages.minOf { it.id }
            if (oldest >= lastOldest) {
                delay(400)
                val retry = send(TdApi.GetChatHistory(chatId, oldest, 0, 100, false)) as TdApi.Messages
                val retryMessages = retry.messages ?: emptyArray()
                if (retryMessages.isEmpty() || retryMessages.minOf { it.id } >= oldest) break
                retryMessages.forEach { message ->
                    mapMessage(chatId, message)?.let { byId[it.messageId] = it }
                }
                fromMessageId = retryMessages.minOf { it.id }
            } else {
                fromMessageId = oldest
            }
            lastOldest = fromMessageId
            if (messages.size < 20 && pages > 2) {
                // TDLib can return a short first page while it syncs; keep going
                // until history stops moving.
            }
        }
        val historyCount = byId.size
        var searchCount = 0
        val filters = listOf(
            TdApi.SearchMessagesFilterDocument(),
            TdApi.SearchMessagesFilterVideo(),
            TdApi.SearchMessagesFilterPhoto(),
            TdApi.SearchMessagesFilterAudio(),
            TdApi.SearchMessagesFilterAnimation(),
            TdApi.SearchMessagesFilterVoiceNote(),
            TdApi.SearchMessagesFilterVideoNote(),
        )
        filters.forEach { filter ->
            var nextFrom = 0L
            repeat(40) {
                val found = runCatching {
                    send(
                        TdApi.SearchChatMessages(
                            chatId, null, "", null, nextFrom, 0, 100, filter,
                        ),
                    ) as TdApi.FoundChatMessages
                }.getOrNull() ?: return@forEach
                found.messages?.forEach { message ->
                    mapMessage(chatId, message)?.let {
                        if (byId.put(it.messageId, it) == null) searchCount++
                    }
                }
                if (found.nextFromMessageId == 0L || found.nextFromMessageId == nextFrom) return@forEach
                nextFrom = found.nextFromMessageId
            }
        }
        val files = byId.values.sortedByDescending { it.dateEpochSeconds }.take(cap)
        return ListedFiles(
            files = files,
            diagnostics = ListingDiagnostics(historyCount, historyMessages, pages, searchCount, files.size),
        )
    }

    private fun mapMessage(chatId: Long, message: TdApi.Message): DriveFile? {
        val mapped = when (val content = message.content) {
            is TdApi.MessageDocument -> content.document?.let { doc ->
                MappedFile(
                    file = doc.document,
                    name = doc.fileName.ifBlank { "document" },
                    mime = doc.mimeType.ifBlank { "application/octet-stream" },
                    thumbnail = doc.thumbnail,
                    mini = doc.minithumbnail,
                )
            }
            is TdApi.MessageVideo -> content.video?.let { video ->
                MappedFile(
                    file = video.video,
                    name = video.fileName.ifBlank { "video.mp4" },
                    mime = video.mimeType.ifBlank { "video/mp4" },
                    thumbnail = video.thumbnail,
                    mini = video.minithumbnail,
                )
            }
            is TdApi.MessagePhoto -> content.photo?.sizes?.maxByOrNull { it.width * it.height }?.let { size ->
                MappedFile(
                    file = size.photo,
                    name = "photo_${message.id}.jpg",
                    mime = "image/jpeg",
                    thumbnail = content.photo.sizes.minByOrNull { it.width * it.height },
                    mini = content.photo.minithumbnail,
                )
            }
            is TdApi.MessageAudio -> content.audio?.let { audio ->
                MappedFile(
                    file = audio.audio,
                    name = audio.fileName.ifBlank { audio.title.ifBlank { "audio" } },
                    mime = audio.mimeType.ifBlank { "audio/mpeg" },
                    thumbnail = audio.albumCoverThumbnail,
                    mini = audio.albumCoverMinithumbnail,
                )
            }
            is TdApi.MessageAnimation -> content.animation?.let { animation ->
                MappedFile(
                    file = animation.animation,
                    name = animation.fileName.ifBlank { "animation.mp4" },
                    mime = animation.mimeType.ifBlank { "video/mp4" },
                    thumbnail = animation.thumbnail,
                    mini = animation.minithumbnail,
                )
            }
            is TdApi.MessageVoiceNote -> content.voiceNote?.let { voice ->
                MappedFile(voice.voice, "voice_${message.id}.ogg", voice.mimeType.ifBlank { "audio/ogg" }, null, null)
            }
            is TdApi.MessageVideoNote -> content.videoNote?.let { note ->
                MappedFile(note.video, "video_note_${message.id}.mp4", "video/mp4", note.thumbnail, note.minithumbnail)
            }
            else -> null
        } ?: return null
        val remote = mapped.file ?: return null
        val local = remote.local
        val caption = captionOf(message)
        val encrypted = mapped.name.endsWith(".tgenc", ignoreCase = true)
        return DriveFile(
            messageId = message.id,
            fileId = remote.id,
            name = mapped.name,
            sizeBytes = when {
                remote.size > 0 -> remote.size
                remote.expectedSize > 0 -> remote.expectedSize
                else -> 0L
            },
            mimeType = mapped.mime,
            dateEpochSeconds = message.date,
            localPath = local?.path,
            isDownloaded = local?.isDownloadingCompleted == true,
            caption = caption,
            chatId = chatId,
            encrypted = encrypted,
            canDeleteLocal = local?.canBeDeleted != false,
            thumbnailFileId = mapped.thumbnailFileId,
            thumbnailLocalPath = mapped.thumbnailPath,
            minithumbnail = mapped.mini?.data,
        )
    }

    private fun captionOf(message: TdApi.Message): String? = when (val content = message.content) {
        is TdApi.MessageDocument -> content.caption?.text
        is TdApi.MessageVideo -> content.caption?.text
        is TdApi.MessagePhoto -> content.caption?.text
        is TdApi.MessageAudio -> content.caption?.text
        is TdApi.MessageAnimation -> content.caption?.text
        else -> null
    }?.takeIf { it.isNotBlank() }

    private suspend fun maybePromptBetterChannel(currentCount: Int) {
        if (suppressBetterChannelPrompt || currentCount > 0) return
        val current = storageChatId ?: return
        val candidates = runCatching { countCandidatesAwait(discoverCandidates()) }.getOrDefault(emptyList())
        val better = candidates.filter { it.chatId != current && it.documentCountEstimate > 0 }
        if (better.isNotEmpty()) {
            _rediscovery.value = StorageRediscoveryState.Found(
                candidates = candidates,
                currentChatId = current,
                automaticPrompt = true,
            )
        }
    }

    private fun onUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> onAuth(update.authorizationState)
            is TdApi.UpdateFile -> onFile(update.file)
            is TdApi.UpdateMessageSendSucceeded -> {
                pendingUploads.remove(update.oldMessageId)?.complete(update.message.id)
            }
            is TdApi.UpdateMessageSendFailed -> {
                pendingUploads.remove(update.oldMessageId)?.complete(null)
                _lastError.value = update.error?.message ?: "Upload failed."
            }
            is TdApi.UpdateNewMessage -> {
                if (update.message.chatId == storageChatId) refreshDriveFiles()
            }
            is TdApi.UpdateDeleteMessages -> {
                if (update.chatId == storageChatId && update.isPermanent) refreshDriveFiles()
            }
        }
    }

    private fun onAuth(auth: TdApi.AuthorizationState) {
        when (auth) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> scope.launch { setTdlibParameters() }
            is TdApi.AuthorizationStateWaitPhoneNumber -> _state.value = TelegramAuthState.WaitPhoneNumber
            is TdApi.AuthorizationStateWaitCode -> {
                val info = auth.codeInfo
                _state.value = TelegramAuthState.WaitCode(
                    phoneNumber = info?.phoneNumber.orEmpty(),
                    codeLength = (info?.type as? TdApi.AuthenticationCodeTypeSms)?.length
                        ?: (info?.type as? TdApi.AuthenticationCodeTypeTelegramMessage)?.length,
                    canResend = (info?.timeout ?: 0) >= 0,
                    timeoutSeconds = info?.timeout ?: 0,
                )
            }
            is TdApi.AuthorizationStateWaitPassword ->
                _state.value = TelegramAuthState.WaitPassword(auth.passwordHint.orEmpty())
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation ->
                _state.value = TelegramAuthState.WaitOtherDeviceConfirmation(auth.link.orEmpty())
            is TdApi.AuthorizationStateReady -> scope.launch { loadAccount() }
            is TdApi.AuthorizationStateLoggingOut -> _state.value = TelegramAuthState.LoggingOut
            is TdApi.AuthorizationStateClosing -> _state.value = TelegramAuthState.Closing
            is TdApi.AuthorizationStateClosed -> {
                client = null
                _state.value = TelegramAuthState.Closed
            }
            else -> _state.value = TelegramAuthState.Unsupported(
                title = "Unsupported Telegram step",
                message = auth.javaClass.simpleName,
                canUsePhoneNumber = true,
            )
        }
    }

    private suspend fun setTdlibParameters() {
        val credentials = credentialsProvider() ?: run {
            _state.value = TelegramAuthState.NeedsApiCredentials
            return
        }
        val dbDir = File(appContext.filesDir, "tdlib").apply { mkdirs() }
        val filesDir = File(appContext.filesDir, "tdlib-files").apply { mkdirs() }
        runCatching {
            send(
                TdApi.SetTdlibParameters(
                    false,
                    dbDir.absolutePath,
                    filesDir.absolutePath,
                    databaseEncryptionKeyProvider(),
                    true,
                    true,
                    true,
                    false,
                    credentials.apiId,
                    credentials.apiHash,
                    "en",
                    Build.MODEL ?: "Android",
                    Build.VERSION.RELEASE ?: "Android",
                    applicationVersion,
                ),
            )
        }.onFailure {
            _lastError.value = it.message
            _state.value = TelegramAuthState.NeedsApiCredentials
        }
    }

    private suspend fun loadAccount() {
        _state.value = TelegramAuthState.Ready(null)
        val me = runCatching { send(TdApi.GetMe()) as TdApi.User }.getOrNull()
        val photoPath = me?.profilePhoto?.small?.let { file ->
            runCatching {
                val downloaded = send(TdApi.DownloadFile(file.id, 1, 0L, 0L, true)) as TdApi.File
                downloaded.local?.path
            }.getOrNull()
        }
        val name = listOfNotNull(me?.firstName, me?.lastName).joinToString(" ").ifBlank { "Telegram user" }
        _state.value = TelegramAuthState.Ready(
            me?.let {
                TelegramAccount(
                    id = it.id,
                    displayName = name,
                    username = it.usernames?.activeUsernames?.firstOrNull(),
                    phoneNumber = it.phoneNumber.orEmpty(),
                    profilePhotoPath = photoPath,
                )
            },
        )
        if (storageChatId != null) refreshDriveFiles()
    }

    private fun onFile(file: TdApi.File) {
        pendingDownloads[file.id]?.let { pending ->
            val size = if (file.size > 0) file.size else file.expectedSize
            val fraction = if (size > 0) file.local.downloadedSize.toFloat() / size.toFloat() else null
            _transfer.value = TransferProgress("Downloading", pending.name, fraction, false)
        }
        pendingUploads.values.firstOrNull { it.fileId == file.id }?.let { pending ->
            val size = if (file.size > 0) file.size else file.expectedSize
            val fraction = if (size > 0) file.remote.uploadedSize.toFloat() / size.toFloat() else null
            _transfer.value = TransferProgress("Uploading", pending.name, fraction, true)
        }
    }

    private suspend fun awaitUpload(message: TdApi.Message, name: String): Long? {
        if (message.sendingState == null) return message.id
        val pending = PendingUpload(name, fileIdFrom(message))
        pendingUploads[message.id] = pending
        return pending.await()
    }

    private fun fileIdFrom(message: TdApi.Message): Int? = when (val content = message.content) {
        is TdApi.MessageDocument -> content.document?.document?.id
        else -> null
    }

    private fun addHistory(label: String, fileName: String, success: Boolean) {
        _transferHistory.value = listOf(
            TransferHistoryItem(label, fileName, success, System.currentTimeMillis()),
        ) + _transferHistory.value.take(49)
    }

    private suspend fun send(function: TdApi.Function<*>): TdApi.Object = sendMutex.withLock {
        val active = client ?: error("Telegram engine is not running.")
        suspendCancellableCoroutine { cont ->
            active.send(function) { result ->
                if (result is TdApi.Error) {
                    cont.resumeWithException(IllegalStateException(result.message ?: "Telegram error ${result.code}"))
                } else {
                    cont.resume(result)
                }
            }
        }
    }

    private fun closeInternal() {
        runCatching { client?.send(TdApi.Close()) {} }
        client = null
        _state.value = TelegramAuthState.Closing
    }

    private data class ListedFiles(val files: List<DriveFile>, val diagnostics: ListingDiagnostics)

    private class PendingUpload(val name: String, val fileId: Int?) {
        private val done = kotlinx.coroutines.CompletableDeferred<Long?>()
        fun complete(messageId: Long?) { done.complete(messageId) }
        suspend fun await(): Long? = done.await()
    }

    private class PendingDownload(val name: String)

    private sealed class RestorePick {
        data object None : RestorePick()
        data class Bind(val candidate: StorageChannelCandidate) : RestorePick()
        data class Choose(val candidates: List<StorageChannelCandidate>) : RestorePick()
    }

    private fun decideRestore(candidates: List<StorageChannelCandidate>): RestorePick {
        val unique = candidates.distinctBy { it.chatId }
            .sortedWith(
                compareByDescending<StorageChannelCandidate> { it.documentCountEstimate.coerceAtLeast(0) }
                    .thenByDescending { it.lastMessageEpochSeconds },
            )
        if (unique.isEmpty()) return RestorePick.None
        if (unique.size == 1) return RestorePick.Bind(unique.first())
        val withFiles = unique.filter { it.documentCountEstimate > 0 }
        if (withFiles.size == 1) return RestorePick.Bind(withFiles.first())
        if (withFiles.isEmpty()) return RestorePick.Bind(unique.first())
        return RestorePick.Choose(unique)
    }

    private fun isStorageTitle(title: String): Boolean {
        val clean = title.trim()
        return clean == "TeleDrive Next Storage" ||
            clean == "TG Drive Storage" ||
            clean.startsWith("TG Drive Storage - ")
    }

    private data class MappedFile(
        val file: TdApi.File?,
        val name: String,
        val mime: String,
        val thumbnail: Any?,
        val mini: TdApi.Minithumbnail?,
    ) {
        val thumbnailFileId: Int?
            get() = when (thumbnail) {
                is TdApi.Thumbnail -> thumbnail.file?.id
                is TdApi.PhotoSize -> thumbnail.photo?.id
                else -> null
            }
        val thumbnailPath: String?
            get() = when (thumbnail) {
                is TdApi.Thumbnail -> thumbnail.file?.local?.path
                is TdApi.PhotoSize -> thumbnail.photo?.local?.path
                else -> null
            }
    }
}
