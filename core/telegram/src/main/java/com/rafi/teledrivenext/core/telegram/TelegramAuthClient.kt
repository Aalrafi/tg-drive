package com.rafi.teledrivenext.core.telegram

import android.content.Context
import android.os.Build
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

data class TelegramApiCredentials(
    val apiId: Int,
    val apiHash: String,
) {
    fun isValid(): Boolean = apiId > 0 && apiHash.matches(Regex("[0-9a-fA-F]{32}"))

    override fun toString(): String = "TelegramApiCredentials(apiId=$apiId, apiHash=<redacted>)"
}

data class TelegramAccount(
    val id: Long,
    val displayName: String,
    val username: String?,
    val phoneNumber: String,
    /** Local path of the small Telegram profile photo, when downloaded. */
    val profilePhotoPath: String? = null,
)

sealed interface TelegramAuthState {
    data object Starting : TelegramAuthState
    data object NeedsApiCredentials : TelegramAuthState
    data object WaitPhoneNumber : TelegramAuthState

    data class WaitCode(
        val phoneNumber: String,
        val codeLength: Int?,
        val timeoutSeconds: Int,
        val canResend: Boolean,
    ) : TelegramAuthState

    data class WaitPassword(val hint: String) : TelegramAuthState
    data class WaitOtherDeviceConfirmation(val link: String) : TelegramAuthState

    data class Unsupported(
        val title: String,
        val message: String,
        val canUsePhoneNumber: Boolean = true,
    ) : TelegramAuthState

    data class Ready(val account: TelegramAccount?) : TelegramAuthState
    data object LoggingOut : TelegramAuthState
    data object Closing : TelegramAuthState
    data object Closed : TelegramAuthState
}

class TelegramAuthClient(
    context: Context,
    private val applicationVersion: String,
    private val credentialsProvider: () -> TelegramApiCredentials?,
    private val databaseEncryptionKeyProvider: () -> ByteArray,
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Starting)
    val state: StateFlow<TelegramAuthState> = _state.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    // ---- Phase 3 storage (shares this single TDLib Client; never create a second) ----
    private val _storageSetup = MutableStateFlow<StorageSetupState>(StorageSetupState.NotChecked)
    val storageSetup: StateFlow<StorageSetupState> = _storageSetup.asStateFlow()

    private val _driveFiles = MutableStateFlow<List<DriveFile>>(emptyList())
    val driveFiles: StateFlow<List<DriveFile>> = _driveFiles.asStateFlow()

    private val _filesLoading = MutableStateFlow(false)
    val filesLoading: StateFlow<Boolean> = _filesLoading.asStateFlow()

    /** Non-null when the last history load failed; UI must not show false-empty. */
    private val _listingDiagnostics = MutableStateFlow(ListingDiagnostics())
    val listingDiagnostics: StateFlow<ListingDiagnostics> = _listingDiagnostics.asStateFlow()

    private val _filesError = MutableStateFlow<String?>(null)
    val filesError: StateFlow<String?> = _filesError.asStateFlow()

    private val _transfer = MutableStateFlow<TransferProgress?>(null)
    val transfer: StateFlow<TransferProgress?> = _transfer.asStateFlow()

    private val _storageStatus = MutableStateFlow<String?>(null)
    val storageStatus: StateFlow<String?> = _storageStatus.asStateFlow()

    private val _downloadedFile = MutableStateFlow<DownloadedDriveFile?>(null)
    val downloadedFile: StateFlow<DownloadedDriveFile?> = _downloadedFile.asStateFlow()

    private val _lastUploaded = MutableStateFlow<UploadedDriveFile?>(null)
    val lastUploaded: StateFlow<UploadedDriveFile?> = _lastUploaded.asStateFlow()

    private val _transferHistory = MutableStateFlow<List<TransferRecord>>(emptyList())
    val transferHistory: StateFlow<List<TransferRecord>> = _transferHistory.asStateFlow()

    private val _channelStats =
        MutableStateFlow<Map<Long, ChannelFileStats>>(emptyMap())
    val channelStats: StateFlow<Map<Long, ChannelFileStats>> = _channelStats.asStateFlow()

    /** Set by the app when multiple channels are registered: an empty
     *  EncryptedOnly channel is intentional, never nag to switch away. */
    @Volatile var suppressBetterChannelPrompt: Boolean = false

    private val _rediscovery =
        MutableStateFlow<StorageRediscoveryState>(StorageRediscoveryState.Idle)
    val rediscovery: StateFlow<StorageRediscoveryState> = _rediscovery.asStateFlow()
    /** Chat ids already auto-checked for a better channel this session. */
    private val autoCheckedChatIds = mutableSetOf<Long>()

    /** Clear completed history only; failed entries stay for retry (1.0.2). */
    fun clearCompletedTransfers() {
        _transferHistory.value = _transferHistory.value.filterNot { it.success }
    }

    private fun recordTransfer(label: String, name: String, isUpload: Boolean, success: Boolean) {
        _transferHistory.value = (listOf(
            TransferRecord(label, name, isUpload, success, System.currentTimeMillis()),
        ) + _transferHistory.value).take(50)
    }

    @Volatile private var currentAccountId: Long? = null
    @Volatile private var storageChatId: Long? = null
    private val pendingUploadNames = mutableMapOf<Long, Pair<String, Long>>() // oldMessageId -> name to chatId
    private val uploadFileIds = mutableMapOf<Int, String>() // fileId -> name
    private val pendingDownloads = mutableMapOf<Int, DriveFile>() // fileId -> file
    private val uploadWaiters = mutableMapOf<Long, CompletableDeferred<Long?>>()
    private val downloadWaiters = mutableMapOf<Int, CompletableDeferred<String?>>()
    private val awaitDownloadIds = mutableSetOf<Int>()
    /** Thumbnail downloads (0.9.6): separate from full downloads so a
     *  preview never fires transfer UI, history, or the open-file flow. */
    private val thumbnailWaiters =
        mutableMapOf<Int, MutableList<CompletableDeferred<String?>>>()
    private val thumbnailSemaphore = Semaphore(4)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var client: Client? = null

    @Synchronized
    fun start() {
        if (client != null) return
        _lastError.value = null
        _state.value = TelegramAuthState.Starting

        try {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
        } catch (_: Exception) {
            // Logging configuration must never block authentication.
        }

        client = Client.create(
            { update -> handleUpdate(update) },
            { error -> reportError(error) },
            { error -> reportError(error) },
        )
    }

    @Synchronized
    fun restart() {
        val existing = client
        if (existing == null) {
            start()
            return
        }
        _state.value = TelegramAuthState.Closing
        existing.send(TdApi.Close()) { result ->
            if (result is TdApi.Error) reportTdError(result)
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun submitPhoneNumber(phoneNumber: String) {
        val normalized = phoneNumber.filter { it.isDigit() || it == '+' }
        if (!normalized.matches(Regex("\\+[1-9][0-9]{6,14}"))) {
            _lastError.value = "Enter the phone number in international format, for example +8801XXXXXXXXX."
            return
        }
        send(
            TdApi.SetAuthenticationPhoneNumber(
                normalized,
                TdApi.PhoneNumberAuthenticationSettings(
                    false,
                    false,
                    false,
                    false,
                    false,
                    null,
                    emptyArray(),
                ),
            ),
        )
    }

    fun submitCode(code: String) {
        val normalized = code.trim()
        if (normalized.isEmpty()) {
            _lastError.value = "Enter the authentication code Telegram sent you."
            return
        }
        send(TdApi.CheckAuthenticationCode(normalized))
    }

    fun resendCode() {
        send(TdApi.ResendAuthenticationCode(null))
    }

    fun submitPassword(password: String) {
        if (password.isEmpty()) {
            _lastError.value = "Enter your Telegram two-step verification password."
            return
        }
        send(TdApi.CheckAuthenticationPassword(password))
    }

    fun requestQrCodeAuthentication() {
        send(TdApi.RequestQrCodeAuthentication(LongArray(0)))
    }

    fun logout() {
        _state.value = TelegramAuthState.LoggingOut
        send(TdApi.LogOut())
    }

    private fun send(query: TdApi.Function<*>) {
        val activeClient = client
        if (activeClient == null) {
            _lastError.value = "Telegram engine is not running yet. Please restart the app."
            return
        }
        _lastError.value = null
        activeClient.send(query) { result ->
            if (result is TdApi.Error) reportTdError(result)
        }
    }

    private fun handleUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(update.authorizationState)
            is TdApi.UpdateFile -> handleFileUpdate(update.file)
            is TdApi.UpdateMessageSendSucceeded -> handleSendSucceeded(update)
            is TdApi.UpdateMessageSendFailed -> handleSendFailed(update)
            is TdApi.UpdateNewMessage -> {
                if (update.message.chatId == storageChatId) applyIncomingMessage(update.message)
            }
            is TdApi.UpdateDeleteMessages -> {
                if (update.chatId == storageChatId && update.isPermanent) {
                    applyDeletedMessages(update.messageIds.toList())
                }
            }
            is TdApi.UpdateMessageContent -> {
                if (update.chatId == storageChatId) {
                    applyCaptionUpdate(update.messageId, captionFromContent(update.newContent))
                }
            }
        }
    }

    /** Keep the in-memory list in sync without a full channel re-list. */
    private fun publishDriveFiles(files: List<DriveFile>) {
        val chatId = storageChatId ?: return
        _driveFiles.value = files
        _channelStats.value = _channelStats.value +
            (chatId to ChannelFileStats.of(chatId, files))
        // A full refresh that started earlier must not overwrite this change.
        if (refreshInFlight) refreshPending = true
    }

    private fun applyIncomingMessage(message: TdApi.Message) {
        val chatId = storageChatId ?: return
        val mapped = driveFileFromMessage(message, chatId)
        if (mapped == null) return
        if (_driveFiles.value.isEmpty() && _filesLoading.value) {
            refreshDriveFiles()
            return
        }
        publishDriveFiles(upsertDriveFile(_driveFiles.value, mapped))
    }

    private fun applyDeletedMessages(messageIds: List<Long>) {
        if (_driveFiles.value.isEmpty()) {
            refreshDriveFiles()
            return
        }
        publishDriveFiles(removeDriveFileIds(_driveFiles.value, messageIds))
    }

    private fun applyCaptionUpdate(messageId: Long, caption: String?) {
        if (_driveFiles.value.none { it.messageId == messageId }) return
        publishDriveFiles(patchDriveFileCaption(_driveFiles.value, messageId, caption))
    }

    private fun applyDownloadState(messageId: Long, localPath: String?, downloaded: Boolean) {
        if (_driveFiles.value.none { it.messageId == messageId }) {
            refreshDriveFiles()
            return
        }
        publishDriveFiles(
            patchDriveFileDownload(_driveFiles.value, messageId, localPath, downloaded),
        )
    }

    @Volatile private var lastTransferEmitMillis = 0L
    @Volatile private var lastTransferFraction = -1f

    /** Throttle progress state: max ~4 updates/sec or 1% steps (0.9.1 perf). */
    private fun emitTransfer(progress: TransferProgress) {
        val now = System.currentTimeMillis()
        val fraction = progress.fraction ?: -1f
        val done = fraction >= 1f
        if (!done && now - lastTransferEmitMillis < 250 &&
            kotlin.math.abs(fraction - lastTransferFraction) < 0.01f
        ) return
        lastTransferEmitMillis = now
        lastTransferFraction = fraction
        _transfer.value = progress
    }

    private fun handleFileUpdate(file: TdApi.File) {
        if (file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
            val waiters = synchronized(thumbnailWaiters) {
                thumbnailWaiters.remove(file.id)
            }
            waiters?.forEach { it.complete(file.local.path) }
        }
        uploadFileIds[file.id]?.let { name ->
            val total = if (file.size > 0) file.size else file.expectedSize
            val fraction = if (total > 0) {
                (file.remote.uploadedSize.toFloat() / total).coerceIn(0f, 1f)
            } else {
                null
            }
            emitTransfer(TransferProgress("Uploading", name, fraction, isUpload = true))
        }
        pendingDownloads[file.id]?.let { driveFile ->
            val total = if (file.size > 0) file.size else file.expectedSize
            val fraction = if (total > 0) {
                (file.local.downloadedSize.toFloat() / total).coerceIn(0f, 1f)
            } else {
                null
            }
            emitTransfer(TransferProgress("Downloading", driveFile.name, fraction, isUpload = false))
            if (file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
                pendingDownloads.remove(file.id)
                synchronized(downloadWaiters) { downloadWaiters.remove(file.id) }
                    ?.complete(file.local.path)
                _transfer.value = null
                recordTransfer("Downloaded", driveFile.name, isUpload = false, success = true)
                val suppressOpen = synchronized(downloadWaiters) { awaitDownloadIds.remove(file.id) }
                if (!suppressOpen) _downloadedFile.value = DownloadedDriveFile(
                    fileId = file.id,
                    name = driveFile.name,
                    mimeType = driveFile.mimeType,
                    localPath = file.local.path,
                    messageId = driveFile.messageId,
                    chatId = driveFile.chatId,
                )
                applyDownloadState(driveFile.messageId, file.local.path, downloaded = true)
            }
        }
    }

    private fun handleSendSucceeded(update: TdApi.UpdateMessageSendSucceeded) {
        val (name, uploadChatId) = pendingUploadNames.remove(update.oldMessageId) ?: return
        contentFileId(update.message.content)?.let { uploadFileIds.remove(it) }
        _transfer.value = null
        _storageStatus.value = "Uploaded $name"
        _lastUploaded.value = UploadedDriveFile(update.message.id, name, uploadChatId)
        recordTransfer("Uploaded", name, isUpload = true, success = true)
        synchronized(uploadWaiters) { uploadWaiters.remove(update.oldMessageId) }
            ?.complete(update.message.id)
        if (uploadChatId == storageChatId) {
            val mapped = driveFileFromMessage(update.message, uploadChatId)
            if (mapped != null) {
                publishDriveFiles(replaceDriveFileId(_driveFiles.value, update.oldMessageId, mapped))
            } else {
                refreshDriveFiles()
            }
        } else refreshChannelStats(listOf(uploadChatId))
    }

    private fun handleSendFailed(update: TdApi.UpdateMessageSendFailed) {
        val (name, uploadChatId) = pendingUploadNames.remove(update.oldMessageId) ?: return
        contentFileId(update.message.content)?.let { uploadFileIds.remove(it) }
        _transfer.value = null
        _lastError.value = "Upload failed for $name: " +
            friendlyError(update.error.code, update.error.message)
        recordTransfer("Upload failed", name, isUpload = true, success = false)
        synchronized(uploadWaiters) { uploadWaiters.remove(update.oldMessageId) }
            ?.complete(null)
        if (uploadChatId == storageChatId) {
            publishDriveFiles(removeDriveFileIds(_driveFiles.value, listOf(update.oldMessageId)))
        }
    }

    // ---- Storage channel setup ----

    private fun storagePrefs() =
        appContext.getSharedPreferences("teledrive_storage", Context.MODE_PRIVATE)

    /**
     * Persisted chatId is bound to the Telegram account id that chose it.
     * Limitation: this is a local binding only; if the same device later signs
     * in with a different account, the stored channel is ignored and setup runs
     * again. True multi-account isolation is a later phase.
     */
    private fun persistStorageChat(chatId: Long, title: String) {
        storageChatId = chatId
        storagePrefs().edit()
            .putLong("chat_id", chatId)
            .putString("chat_title", title)
            .putLong("account_id", currentAccountId ?: -1L)
            .apply()
    }

    fun ensureStorageSetup() {
        if (_storageSetup.value is StorageSetupState.Ready ||
            _storageSetup.value is StorageSetupState.Searching ||
            _storageSetup.value is StorageSetupState.Creating
        ) {
            return
        }
        val prefs = storagePrefs()
        val savedChatId = prefs.getLong("chat_id", 0L)
        val savedAccountId = prefs.getLong("account_id", -1L)
        val accountId = currentAccountId
        if (savedChatId != 0L && accountId != null && savedAccountId == accountId) {
            _storageSetup.value = StorageSetupState.Searching
            validateStorageChat(savedChatId) { candidate ->
                if (candidate != null) {
                    storageChatId = candidate.chatId
                    _storageSetup.value = StorageSetupState.Ready(candidate.chatId, candidate.title)
                    refreshDriveFiles()
                } else {
                    searchStorageCandidates()
                }
            }
        } else {
            searchStorageCandidates()
        }
    }

    fun searchStorageCandidates() {
        _storageSetup.value = StorageSetupState.Searching
        findStorageCandidates { result ->
            result.fold(
                onSuccess = { candidates ->
                    // Count files first so a returning user lands on the
                    // channel that already holds their files and history.
                    countCandidateDocuments(candidates) { counted ->
                        when (val restore = decideExistingUserRestore(counted)) {
                            is ExistingUserRestore.NoneFound ->
                                _storageSetup.value = StorageSetupState.NoneFound
                            is ExistingUserRestore.AutoBind ->
                                useStorageCandidate(restore.candidate)
                            is ExistingUserRestore.NeedsChoice ->
                                _storageSetup.value =
                                    StorageSetupState.NeedsChoice(restore.candidates)
                        }
                    }
                },
                onFailure = { _storageSetup.value = StorageSetupState.Failed(it.message ?: "Search failed") },
            )
        }
    }

    /**
     * "Find storage channel again": re-run discovery (local + server) with a
     * document-count estimate per candidate, so the user can switch away from
     * an empty duplicate channel. Never merges or deletes any channel.
     */
    fun findStorageChannelAgain() {
        if (_rediscovery.value is StorageRediscoveryState.Searching) return
        _rediscovery.value = StorageRediscoveryState.Searching
        findStorageCandidates { result ->
            result.fold(
                onSuccess = { candidates ->
                    countCandidateDocuments(candidates) { counted ->
                        _rediscovery.value = StorageRediscoveryState.Found(
                            candidates = counted.sortedWith(
                                compareByDescending<StorageChannelCandidate> {
                                    it.documentCountEstimate
                                }.thenByDescending { it.lastMessageEpochSeconds },
                            ),
                            currentChatId = storageChatId,
                        )
                    }
                },
                onFailure = {
                    _rediscovery.value =
                        StorageRediscoveryState.Failed(it.message ?: "Search failed")
                },
            )
        }
    }

    fun dismissRediscovery() {
        _rediscovery.value = StorageRediscoveryState.Idle
    }

    /** Bound channel loaded 0 documents: silently check once per channel
     *  whether another candidate has files, and prompt (never auto-switch). */
    private fun maybePromptBetterChannel(currentChatId: Long) {
        if (suppressBetterChannelPrompt) return
        synchronized(autoCheckedChatIds) {
            if (!autoCheckedChatIds.add(currentChatId)) return
        }
        if (_rediscovery.value !is StorageRediscoveryState.Idle) return
        findStorageCandidates { result ->
            val candidates = result.getOrNull() ?: return@findStorageCandidates
            if (candidates.none { it.chatId != currentChatId }) return@findStorageCandidates
            countCandidateDocuments(candidates) { counted ->
                val better = betterStorageCandidate(currentChatId, 0, counted)
                if (better != null &&
                    _rediscovery.value is StorageRediscoveryState.Idle &&
                    storageChatId == currentChatId
                ) {
                    _rediscovery.value = StorageRediscoveryState.Found(
                        candidates = counted,
                        currentChatId = currentChatId,
                        automaticPrompt = true,
                    )
                }
            }
        }
    }

    private fun countCandidateDocuments(
        candidates: List<StorageChannelCandidate>,
        done: (List<StorageChannelCandidate>) -> Unit,
    ) {
        val activeClient = client
        if (activeClient == null || candidates.isEmpty()) { done(candidates); return }
        val counted = mutableListOf<StorageChannelCandidate>()
        var remaining = candidates.size
        candidates.forEach { candidate ->
            activeClient.send(
                TdApi.GetChatHistory(candidate.chatId, 0L, 0, 100, false),
            ) { result ->
                val messages = (result as? TdApi.Messages)?.messages?.toList().orEmpty()
                val docs = messages.count { isFileMessage(it) }
                synchronized(counted) {
                    counted.add(
                        candidate.copy(
                            documentCountEstimate =
                                if (result is TdApi.Messages) docs else -1,
                            documentCountCapped = messages.size >= 100,
                        ),
                    )
                    remaining--
                    if (remaining == 0) done(counted.toList())
                }
            }
        }
    }

    private fun findStorageCandidates(
        callback: (Result<List<StorageChannelCandidate>>) -> Unit,
    ) {
        val activeClient = client ?: run {
            callback(Result.failure(IllegalStateException("Telegram is not connected yet")))
            return
        }
        // After a reinstall the local TDLib database knows almost no chats, so
        // a single LoadChats + local SearchChats can miss the existing storage
        // channel entirely (this caused a duplicate empty channel + "0 files").
        // Load the chat list repeatedly, then merge local AND server search.
        loadChatListPages(activeClient, pagesLeft = 5) {
            // Search both title bases locally AND on the server; prefix
            // search also finds "TG Drive Storage - <name>" channels.
            val queries = listOf(
                STORAGE_CHANNEL_TITLE_ALIAS, STORAGE_CHANNEL_TITLE,
            )
            val foundIds = mutableListOf<Long>()
            var remaining = queries.size * 2
            var lastError: TdApi.Error? = null
            fun step() {
                synchronized(foundIds) {
                    remaining--
                    if (remaining > 0) return
                    val merged = mergeCandidateChatIds(foundIds.toList())
                    if (merged.isEmpty() && lastError != null) {
                        callback(Result.failure(IllegalStateException(
                            friendlyError(lastError!!.code, lastError!!.message))))
                    } else {
                        collectCandidates(merged, callback)
                    }
                }
            }
            queries.forEach { query ->
                activeClient.send(TdApi.SearchChats(query, null, 50)) { result ->
                    if (result is TdApi.Chats) synchronized(foundIds) {
                        foundIds.addAll(result.chatIds.toList())
                    } else if (result is TdApi.Error) lastError = result
                    step()
                }
                activeClient.send(TdApi.SearchChatsOnServer(query, null, 50)) { result ->
                    if (result is TdApi.Chats) synchronized(foundIds) {
                        foundIds.addAll(result.chatIds.toList())
                    } else if (result is TdApi.Error) lastError = result
                    step()
                }
            }
        }
    }

    private fun loadChatListPages(activeClient: Client, pagesLeft: Int, done: () -> Unit) {
        if (pagesLeft <= 0) { done(); return }
        activeClient.send(TdApi.LoadChats(TdApi.ChatListMain(), 100)) { result ->
            // 404 = everything already loaded; any error ends paging.
            if (result is TdApi.Error) done()
            else loadChatListPages(activeClient, pagesLeft - 1, done)
        }
    }

    private fun collectCandidates(
        chatIds: List<Long>,
        callback: (Result<List<StorageChannelCandidate>>) -> Unit,
    ) {
        if (chatIds.isEmpty()) {
            callback(Result.success(emptyList()))
            return
        }
        val found = mutableListOf<StorageChannelCandidate>()
        var remaining = chatIds.size
        chatIds.forEach { chatId ->
            validateStorageChat(chatId) { candidate ->
                synchronized(found) {
                    if (candidate != null) found.add(candidate)
                    remaining--
                    if (remaining == 0) callback(Result.success(found.toList()))
                }
            }
        }
    }

    /** A candidate must be a channel with the exact title and no public username. */
    private fun validateStorageChat(chatId: Long, callback: (StorageChannelCandidate?) -> Unit) {
        val activeClient = client ?: run { callback(null); return }
        activeClient.send(TdApi.GetChat(chatId)) { result ->
            val chat = result as? TdApi.Chat
            val type = chat?.type as? TdApi.ChatTypeSupergroup
            if (chat == null || type == null || !type.isChannel ||
                !isStorageChannelTitle(chat.title)
            ) {
                callback(null)
                return@send
            }
            activeClient.send(TdApi.GetSupergroup(type.supergroupId)) { sgResult ->
                val supergroup = sgResult as? TdApi.Supergroup
                val usernames = supergroup?.usernames
                val isPrivate = supergroup != null && supergroup.isChannel &&
                    (usernames == null ||
                        (usernames.editableUsername.isNullOrBlank() &&
                            usernames.activeUsernames.isNullOrEmpty()))
                callback(if (isPrivate) StorageChannelCandidate(chat.id, chat.title, chat.lastMessage?.date ?: 0) else null)
            }
        }
    }

    /** Discovery for "add existing channel" / rediscovery. Never switches. */
    fun searchChannelCandidates(
        callback: (Result<List<StorageChannelCandidate>>) -> Unit,
    ) = findStorageCandidates(callback)

    fun countCandidates(
        candidates: List<StorageChannelCandidate>,
        done: (List<StorageChannelCandidate>) -> Unit,
    ) = countCandidateDocuments(candidates, done)

    /** Makes [chatId] the active storage channel and reloads its files. */
    fun activateStorageChannel(chatId: Long, title: String) {
        persistStorageChat(chatId, title)
        _storageSetup.value = StorageSetupState.Ready(chatId, title)
        _rediscovery.value = StorageRediscoveryState.Idle
        _driveFiles.value = emptyList()
        _filesError.value = null
        _filesLoading.value = false
        refreshDriveFiles()
    }

    fun useStorageCandidate(candidate: StorageChannelCandidate) {
        _storageStatus.value = "Using private storage channel"
        activateStorageChannel(candidate.chatId, candidate.title)
    }

    /** No channel bound (last one removed): back to setup/discovery. */
    fun resetStorageSetup() {
        storageChatId = null
        storagePrefs().edit().remove("chat_id").remove("chat_title").apply()
        _driveFiles.value = emptyList()
        _filesError.value = null
        _filesLoading.value = false
        _storageSetup.value = StorageSetupState.NotChecked
    }

    /**
     * Creates a new private channel with [title] without touching the
     * active-channel state. Caller (UI) must show confirmation first.
     */
    fun createPrivateChannel(
        title: String,
        callback: (StorageChannelCandidate?, String?) -> Unit,
    ) {
        val activeClient = client ?: run {
            callback(null, "Telegram is not connected yet"); return
        }
        activeClient.send(
            TdApi.CreateNewSupergroupChat(
                title,
                false,
                true,
                "Private storage channel for TG Drive. Files uploaded by the app are stored here.",
                null,
                0,
                false,
            ),
        ) { result ->
            when (result) {
                is TdApi.Chat -> callback(
                    StorageChannelCandidate(result.id, result.title), null)
                is TdApi.Error -> callback(
                    null, friendlyError(result.code, result.message))
                else -> callback(null, "Could not create the channel.")
            }
        }
    }

    /** Caller (UI) must show the Caution confirmation before invoking this. */
    fun createStorageChannel() {
        _storageSetup.value = StorageSetupState.Creating
        createPrivateChannel(STORAGE_CHANNEL_TITLE_ALIAS) { candidate, error ->
            if (candidate != null) {
                _storageStatus.value = "Private storage channel created"
                activateStorageChannel(candidate.chatId, candidate.title)
            } else {
                _storageSetup.value = StorageSetupState.Failed(
                    error ?: "Could not create the channel.")
            }
        }
    }

    // ---- Files ----

    @Volatile private var refreshToken = 0
    @Volatile private var refreshPending = false
    @Volatile private var refreshInFlight = false
    @Volatile private var chatRecoveryTried = false
    fun clearFilesError() { _filesError.value = null }
    private fun isChatNotFound(m: String) = m.contains("Chat not found", true) || m.contains("chat not found", true)
    private fun recoverStorageChat(staleChatId: Long) {
        validateStorageChat(staleChatId) { candidate ->
            if (candidate != null) { _filesError.value = null; refreshDriveFiles() }
            else searchStorageCandidates()
        }
    }

    fun refreshDriveFiles() {
        val chatId = storageChatId ?: return
        if (client == null) return
        if (refreshInFlight) { refreshPending = true; return }
        refreshInFlight = true
        // Keep the current list on screen while a refresh runs. Only the
        // first empty load should flip the loading flag and recompose lists.
        if (_driveFiles.value.isEmpty()) _filesLoading.value = true
        _filesError.value = null
        val token = ++refreshToken
        fetchChannelDocuments(chatId) { result ->
            // Ignore stale results after a channel switch.
            if (token != refreshToken || storageChatId != chatId) {
                refreshInFlight = false
                return@fetchChannelDocuments
            }
            refreshInFlight = false
            _filesLoading.value = false
            if (refreshPending) { refreshPending = false; refreshDriveFiles() }
            result.fold(
                onSuccess = { files ->
                    chatRecoveryTried = false
                    _driveFiles.value = files
                    _channelStats.value = _channelStats.value +
                        (chatId to ChannelFileStats.of(chatId, files))
                    if (files.none { !it.name.lowercase().endsWith(".tgvault") }) {
                        maybePromptBetterChannel(chatId)
                    }
                },
                onFailure = { e ->
                    val msg = e.message ?: "Could not load files."
                    if (isChatNotFound(msg) && !chatRecoveryTried) {
                        chatRecoveryTried = true
                        recoverStorageChat(chatId)
                    } else {
                        _filesError.value = if (isChatNotFound(msg))
                            "Storage channel not found. Open Settings > Account details > Find storage channel again."
                        else msg
                    }
                },
            )
        }
    }

    /**
     * Loads ALL files in a channel. Deep fix for 0.9.4 showing 1 file:
     * GetChatHistory returns a TDLib-chosen count, often only the locally
     * known last message for a chat that was never opened, and the old code
     * treated any short page (<100) as end-of-history. Now: OpenChat first,
     * page history while it makes progress (retrying a no-progress page a
     * few times while TDLib loads older messages from the server), then
     * SearchChatMessages per file filter, and merge deduped by message id.
     */
    fun fetchChannelDocuments(
        chatId: Long,
        done: (Result<List<DriveFile>>) -> Unit,
    ) {
        val activeClient = client ?: run {
            done(Result.failure(IllegalStateException("Telegram is not connected yet")))
            return
        }
        // Opening the chat makes TDLib load its history/updates for channels.
        activeClient.send(TdApi.OpenChat(chatId)) {
            val acc = ListingAccumulator()
            fetchHistoryPage(activeClient, chatId, 0L, acc, pages = 0, stalls = 0) {
                fetchSearchFilters(activeClient, chatId, acc, filterIndex = 0) {
                    val merged = mergeDriveFiles(acc.historyFiles, acc.searchFiles)
                    _listingDiagnostics.value = ListingDiagnostics(
                        historyMessages = acc.historyMessages,
                        historyFiles = acc.historyFiles.distinctBy { it.messageId }.size,
                        historyPages = acc.historyPages,
                        searchFiles = acc.searchFiles.distinctBy { it.messageId }.size,
                        totalFiles = merged.size,
                        note = acc.firstError.orEmpty(),
                    )
                    if (merged.isEmpty() && acc.firstError != null) {
                        done(Result.failure(IllegalStateException(acc.firstError)))
                    } else {
                        done(Result.success(merged))
                    }
                }
            }
        }
    }

    private class ListingAccumulator {
        val historyFiles = mutableListOf<DriveFile>()
        val searchFiles = mutableListOf<DriveFile>()
        var historyMessages = 0
        var historyPages = 0
        var firstError: String? = null
    }

    private fun fetchHistoryPage(
        activeClient: Client, chatId: Long, fromMessageId: Long,
        acc: ListingAccumulator, pages: Int, stalls: Int, done: () -> Unit,
    ) {
        activeClient.send(TdApi.GetChatHistory(chatId, fromMessageId, 0, 100, false)) { result ->
            when (result) {
                is TdApi.Messages -> {
                    val messages = result.messages.toList()
                    acc.historyPages++
                    acc.historyMessages += messages.size
                    messages.mapNotNullTo(acc.historyFiles) { driveFileFromMessage(it, chatId) }
                    val next = nextHistoryFromMessageId(
                        messages.map { it.id }, fromMessageId, pages + 1,
                        acc.historyFiles.size,
                    )
                    when {
                        next != null ->
                            fetchHistoryPage(activeClient, chatId, next, acc, pages + 1, 0, done)
                        // No progress: TDLib may still be loading older history
                        // from the server. Retry same page a few times.
                        messages.isNotEmpty() && stalls < 3 ->
                            android.os.Handler(android.os.Looper.getMainLooper())
                                .postDelayed({
                                    fetchHistoryPage(activeClient, chatId, fromMessageId,
                                        acc, pages, stalls + 1, done)
                                }, 800L)
                        else -> done()
                    }
                }
                is TdApi.Error -> {
                    if (acc.firstError == null) {
                        acc.firstError = friendlyError(result.code, result.message)
                    }
                    done()
                }
                else -> done()
            }
        }
    }

    private fun fetchSearchFilters(
        activeClient: Client, chatId: Long, acc: ListingAccumulator,
        filterIndex: Int, done: () -> Unit,
    ) {
        val filters: List<TdApi.SearchMessagesFilter> = listOf(
            TdApi.SearchMessagesFilterDocument(),
            TdApi.SearchMessagesFilterVideo(),
            TdApi.SearchMessagesFilterPhoto(),
            TdApi.SearchMessagesFilterAudio(),
            TdApi.SearchMessagesFilterAnimation(),
            TdApi.SearchMessagesFilterVoiceNote(),
            TdApi.SearchMessagesFilterVideoNote(),
        )
        if (filterIndex >= filters.size) { done(); return }
        fetchSearchPage(activeClient, chatId, filters[filterIndex], 0L, acc, pages = 0) {
            fetchSearchFilters(activeClient, chatId, acc, filterIndex + 1, done)
        }
    }

    private fun fetchSearchPage(
        activeClient: Client, chatId: Long, filter: TdApi.SearchMessagesFilter,
        fromMessageId: Long, acc: ListingAccumulator, pages: Int, done: () -> Unit,
    ) {
        activeClient.send(
            TdApi.SearchChatMessages(chatId, null, "", null, fromMessageId, 0, 100, filter),
        ) { result ->
            when (result) {
                is TdApi.FoundChatMessages -> {
                    result.messages.toList()
                        .mapNotNullTo(acc.searchFiles) { driveFileFromMessage(it, chatId) }
                    val next = nextSearchFromMessageId(
                        result.nextFromMessageId, fromMessageId, pages + 1)
                    if (next != null) {
                        fetchSearchPage(activeClient, chatId, filter, next, acc, pages + 1, done)
                    } else done()
                }
                is TdApi.Error -> {
                    if (acc.firstError == null && acc.historyFiles.isEmpty()) {
                        acc.firstError = friendlyError(result.code, result.message)
                    }
                    done()
                }
                else -> done()
            }
        }
    }

    /** Suspend version of [fetchChannelDocuments]; null on failure. */
    suspend fun fetchChannelDocumentsAwait(chatId: Long): List<DriveFile>? {
        val deferred = CompletableDeferred<List<DriveFile>?>()
        fetchChannelDocuments(chatId) { deferred.complete(it.getOrNull()) }
        return deferred.await()
    }

    /** Refreshes real listed-file totals for the given channels. */
    fun refreshChannelStats(chatIds: Collection<Long>) {
        chatIds.distinct().forEach { chatId ->
            fetchChannelDocuments(chatId) { result ->
                result.getOrNull()?.let { files ->
                    _channelStats.value = _channelStats.value +
                        (chatId to ChannelFileStats.of(chatId, files))
                }
            }
        }
    }

    /**
     * Edits a message caption IN PLACE (1.0.1 relabel old files):
     * no re-upload, no delete, same message/file. True on success.
     */
    suspend fun editCaptionAwait(chatId: Long, messageId: Long, caption: String): Boolean {
        val activeClient = client ?: return false
        val deferred = CompletableDeferred<Boolean>()
        activeClient.send(
            TdApi.EditMessageCaption(
                chatId, messageId, null,
                TdApi.FormattedText(caption, emptyArray()), false,
            ),
        ) { result ->
            deferred.complete(result is TdApi.Message)
        }
        return deferred.await()
    }

    /** Uploads and suspends until Telegram confirms; returns new messageId or null. */
    suspend fun uploadDocumentAwait(
        localPath: String, fileName: String, sizeBytes: Long, caption: String? = null,
        chatId: Long? = null,
    ): Long? {
        val deferred = CompletableDeferred<Long?>()
        uploadDocumentInternal(localPath, fileName, sizeBytes, deferred, caption, chatId)
        return deferred.await()
    }

    /**
     * Cancel the in-flight upload NOW (1.0.5). TDLib has no
     * cancelUploadFile for message uploads (only
     * CancelPreliminaryUploadFile); deleting the still-unsent message
     * is TDLib's documented way to stop it. Only messages still in
     * pendingUploadNames (removed the moment send succeeds) are
     * touched, so a completed cloud file is never deleted here.
     * Returns how many pending uploads were cancelled.
     */
    fun cancelPendingUploads(): Int {
        val activeClient = client ?: return 0
        val pending = pendingUploadNames.entries.toList()
        if (pending.isEmpty()) return 0
        pending.forEach { (oldId, nameChat) ->
            pendingUploadNames.remove(oldId)
            contentFileIdCacheRemove(nameChat.first)
            synchronized(uploadWaiters) { uploadWaiters.remove(oldId) }
                ?.complete(null)
            activeClient.send(
                TdApi.DeleteMessages(nameChat.second, longArrayOf(oldId), true),
            ) { }
        }
        _transfer.value = null
        recordTransfer("Upload cancelled", pending.first().value.first,
            isUpload = true, success = false)
        return pending.size
    }

    private fun contentFileIdCacheRemove(fileName: String) {
        uploadFileIds.entries.removeAll { it.value == fileName }
    }

    fun uploadDocument(localPath: String, fileName: String, sizeBytes: Long) =
        uploadDocumentInternal(localPath, fileName, sizeBytes, null)

    private fun uploadDocumentInternal(
        localPath: String,
        fileName: String,
        sizeBytes: Long,
        waiter: CompletableDeferred<Long?>?,
        caption: String? = null,
        targetChatId: Long? = null,
    ) {
        val chatId = targetChatId ?: storageChatId
        if (chatId == null) {
            _lastError.value = "Set up the private storage channel before uploading."
            waiter?.complete(null)
            return
        }
        if (!isUploadSizeAllowed(sizeBytes)) {
            _lastError.value = "$fileName is larger than 2 GB and cannot be uploaded " +
                "in this version. Telegram Premium 4 GB uploads are not detected yet."
            waiter?.complete(null)
            return
        }
        val activeClient = client ?: run { waiter?.complete(null); return }
        _transfer.value = TransferProgress("Uploading", fileName, 0f, isUpload = true)
        // 0.9.6: attach a generated JPEG thumbnail for video/photo documents.
        // With content-type detection off, Telegram does not create one for
        // documents, so without this new uploads would show a generic badge
        // forever. Generation is best-effort on IO; failure uploads plain.
        ioScope.launch {
            val thumb = generateUploadThumbnail(localPath, fileName)
            sendUploadMessage(activeClient, chatId, localPath, fileName, caption, thumb, waiter)
        }
    }

    private fun sendUploadMessage(
        activeClient: Client,
        chatId: Long,
        localPath: String,
        fileName: String,
        caption: String?,
        thumb: TdApi.InputThumbnail?,
        waiter: CompletableDeferred<Long?>?,
    ) {
        activeClient.send(
            TdApi.SendMessage(
                chatId,
                null,
                null,
                null,
                null,
                TdApi.InputMessageDocument(
                    // disableContentTypeDetection=true: keep the original file as a
                    // document; with detection on Telegram reclassifies MOV/MP4
                    // as MessageVideo (0.9.3 listing bug).
                    TdApi.InputDocument(TdApi.InputFileLocal(localPath), thumb, true),
                    TdApi.FormattedText(caption ?: storageCaptionFor(fileName), emptyArray()),
                ),
            ),
        ) { result ->
            when (result) {
                is TdApi.Message -> {
                    pendingUploadNames[result.id] = fileName to chatId
                    if (waiter != null) synchronized(uploadWaiters) { uploadWaiters[result.id] = waiter }
                    contentFileId(result.content)?.let { uploadFileIds[it] = fileName }
                }
                is TdApi.Error -> {
                    _transfer.value = null
                    _lastError.value = "Upload failed for $fileName: " +
                        friendlyError(result.code, result.message)
                    recordTransfer("Upload failed", fileName, isUpload = true, success = false)
                    waiter?.complete(null)
                }
            }
        }
    }

    /**
     * Downloads ONLY the small TDLib thumbnail for [file] at low priority
     * (1 of 32) and suspends until its local path is ready. Never touches
     * transfer UI/history and never downloads the full file. Concurrency is
     * capped so a fast scroll cannot flood TDLib. Returns null when the
     * file has no thumbnail or the download fails.
     */
    suspend fun downloadThumbnailAwait(file: DriveFile): String? {
        file.thumbnailLocalPath?.takeIf { it.isNotBlank() }?.let { return it }
        val thumbId = file.thumbnailFileId ?: return null
        val activeClient = client ?: return null
        return thumbnailSemaphore.withPermit {
            val deferred = CompletableDeferred<String?>()
            val first = synchronized(thumbnailWaiters) {
                val list = thumbnailWaiters.getOrPut(thumbId) { mutableListOf() }
                list += deferred
                list.size == 1
            }
            if (first) {
                activeClient.send(TdApi.DownloadFile(thumbId, 1, 0L, 0L, false)) { result ->
                    when (result) {
                        is TdApi.File -> {
                            if (result.local.isDownloadingCompleted &&
                                result.local.path.isNotBlank()
                            ) {
                                val waiters = synchronized(thumbnailWaiters) {
                                    thumbnailWaiters.remove(thumbId)
                                }
                                waiters?.forEach { it.complete(result.local.path) }
                            }
                            // Otherwise completion arrives via UpdateFile.
                        }
                        is TdApi.Error -> {
                            val waiters = synchronized(thumbnailWaiters) {
                                thumbnailWaiters.remove(thumbId)
                            }
                            waiters?.forEach { it.complete(null) }
                        }
                    }
                }
            }
            try {
                deferred.await()
            } catch (e: Exception) {
                synchronized(thumbnailWaiters) {
                    thumbnailWaiters[thumbId]?.remove(deferred)
                    if (thumbnailWaiters[thumbId]?.isEmpty() == true) {
                        thumbnailWaiters.remove(thumbId)
                    }
                }
                if (e is kotlinx.coroutines.CancellationException) throw e
                null
            }
        }
    }

    /** Best-effort JPEG thumbnail (max 320px, <200 KB) for a video/photo
     *  document upload; null for other types or on any failure. */
    private fun generateUploadThumbnail(
        localPath: String,
        fileName: String,
    ): TdApi.InputThumbnail? {
        if (fileName.lowercase().endsWith(".tgenc")) return null
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val isVideo = ext in setOf("mp4", "mov", "mkv", "webm", "avi", "3gp", "m4v")
        val isImage = ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
        if (!isVideo && !isImage) return null
        return runCatching {
            val bitmap: android.graphics.Bitmap? = if (isVideo) {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(localPath)
                    retriever.getFrameAtTime(
                        1_000_000,
                        android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ) ?: retriever.getFrameAtTime(
                        0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                } finally {
                    retriever.release()
                }
            } else {
                val bounds = android.graphics.BitmapFactory.Options()
                    .apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(localPath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 640 ||
                    bounds.outHeight / sample > 640
                ) sample *= 2
                android.graphics.BitmapFactory.decodeFile(
                    localPath,
                    android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                )
            }
            bitmap ?: return null
            val scale = minOf(320f / bitmap.width, 320f / bitmap.height, 1f)
            val scaled = if (scale < 1f) {
                android.graphics.Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else bitmap
            val dir = File(appContext.cacheDir, "upload-thumbs").apply { mkdirs() }
            val out = File(dir, "thumb-${localPath.hashCode()}-${fileName.hashCode()}.jpg")
            var quality = 80
            do {
                out.outputStream().use { stream ->
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, stream)
                }
                quality -= 15
            } while (out.length() >= 200_000 && quality >= 35)
            if (out.length() == 0L || out.length() >= 200_000) return null
            TdApi.InputThumbnail(
                TdApi.InputFileLocal(out.absolutePath), scaled.width, scaled.height,
            )
        }.getOrNull()
    }

    fun downloadDriveFile(file: DriveFile) {
        val localPath = file.localPath
        if (file.isDownloaded && !localPath.isNullOrBlank()) {
            _downloadedFile.value = DownloadedDriveFile(
                file.fileId, file.name, file.mimeType, localPath,
                file.messageId, file.chatId,
            )
            return
        }
        val activeClient = client ?: return
        pendingDownloads[file.fileId] = file
        _transfer.value = TransferProgress("Downloading", file.name, 0f, isUpload = false)
        activeClient.send(TdApi.DownloadFile(file.fileId, 32, 0L, 0L, false)) { result ->
            if (result is TdApi.Error) {
                pendingDownloads.remove(file.fileId)
                _transfer.value = null
                recordTransfer("Download failed", file.name, isUpload = false, success = false)
                _lastError.value = "Download failed for ${file.name}: " +
                    friendlyError(result.code, result.message)
            }
            // Completion is delivered through UpdateFile.
        }
    }

    /**
     * Downloads (if needed) and suspends until the local path is ready.
     * Used for decryption and vault recovery, where the UI open/share flow
     * (downloadedFile) must not fire. Returns null on failure.
     */
    suspend fun downloadFileAwait(file: DriveFile): String? {
        val localPath = file.localPath
        if (file.isDownloaded && !localPath.isNullOrBlank()) return localPath
        val activeClient = client ?: return null
        val deferred = CompletableDeferred<String?>()
        synchronized(downloadWaiters) { downloadWaiters[file.fileId] = deferred; awaitDownloadIds += file.fileId }
        pendingDownloads[file.fileId] = file
        _transfer.value = TransferProgress("Downloading", file.name, 0f, isUpload = false)
        activeClient.send(TdApi.DownloadFile(file.fileId, 32, 0L, 0L, false)) { result ->
            if (result is TdApi.Error) {
                pendingDownloads.remove(file.fileId)
                synchronized(downloadWaiters) { downloadWaiters.remove(file.fileId) }
                _transfer.value = null
                _lastError.value = "Download failed for ${file.name}: " +
                    friendlyError(result.code, result.message)
                deferred.complete(null)
            }
        }
        return deferred.await()
    }

    /** Deletes only the local downloaded copy from TDLib's file cache. */
    fun removeDownload(file: DriveFile) {
        val activeClient = client ?: return
        activeClient.send(TdApi.DeleteFile(file.fileId)) { result ->
            when (result) {
                is TdApi.Ok -> {
                    _storageStatus.value = "Removed download of ${file.name}. Cloud copy kept."
                    applyDownloadState(file.messageId, localPath = null, downloaded = false)
                }
                is TdApi.Error -> reportTdError(result)
            }
        }
    }

    fun consumeDownloadedFile() {
        _downloadedFile.value = null
    }

    fun consumeLastUploaded() {
        _lastUploaded.value = null
    }

    fun clearStorageStatus() {
        _storageStatus.value = null
    }

    /** Caller (UI) must show a confirmation dialog before invoking this. */
    fun deleteDriveFile(file: DriveFile) {
        val chatId = file.chatId.takeIf { it != 0L } ?: storageChatId ?: return
        val activeClient = client ?: return
        activeClient.send(TdApi.DeleteMessages(chatId, longArrayOf(file.messageId), true)) { result ->
            when (result) {
                is TdApi.Ok -> {
                    _storageStatus.value = "Deleted ${file.name}"
                    if (chatId == storageChatId) applyDeletedMessages(listOf(file.messageId))
                    else refreshChannelStats(listOf(chatId))
                }
                is TdApi.Error -> reportTdError(result)
            }
        }
    }


    data class DeleteAllResult(
        val deleted: Int, val remaining: Int, val error: String?,
    )

    /**
     * Kill switch (0.9.7): deletes ALL file messages in the storage channel
     * only — never the channel itself, never other chats. Pages by
     * re-listing until none remain; batches of 100, revoke=true.
     * Partial failure reports how many remain for an honest retry.
     */
    suspend fun deleteAllStorageFiles(
        onProgress: (deleted: Int) -> Unit = {},
    ): DeleteAllResult {
        val chatId = storageChatId
            ?: return DeleteAllResult(0, -1, "Storage channel is not connected.")
        val activeClient = client
            ?: return DeleteAllResult(0, -1, "Telegram is not connected yet.")
        var deleted = 0
        repeat(30) {
            val files = fetchChannelDocumentsAwait(chatId)
                ?: return DeleteAllResult(deleted, -1,
                    "Could not list files to verify deletion.")
            if (files.isEmpty()) {
                _driveFiles.value = emptyList()
                return DeleteAllResult(deleted, 0, null)
            }
            for (batch in files.chunked(100)) {
                val deferred = CompletableDeferred<String?>()
                activeClient.send(TdApi.DeleteMessages(
                    chatId, batch.map { it.messageId }.toLongArray(), true,
                )) { result ->
                    deferred.complete(
                        if (result is TdApi.Error)
                            friendlyError(result.code, result.message) else null)
                }
                val error = deferred.await()
                if (error != null) {
                    val remaining = fetchChannelDocumentsAwait(chatId)?.size ?: -1
                    refreshDriveFiles()
                    return DeleteAllResult(deleted, remaining, error)
                }
                deleted += batch.size
                onProgress(deleted)
            }
        }
        val remaining = fetchChannelDocumentsAwait(chatId)?.size ?: -1
        refreshDriveFiles()
        return DeleteAllResult(deleted, remaining,
            if (remaining > 0) "Some files still remain." else null)
    }

    /** Deletes one TDLib-cached local file (after export to Downloads). */
    fun deleteLocalCachedFile(fileId: Int) {
        client?.send(TdApi.DeleteFile(fileId)) { }
    }

    /**
     * Caps TDLib's file cache for the storage channel only (0.9.7, no
     * double storage): OptimizeStorage scoped to this chat, thumbnails
     * included. maxBytes=0 clears it.
     */
    fun capStorageFileCache(maxBytes: Long) {
        val chatId = storageChatId ?: return
        client?.send(TdApi.OptimizeStorage(
            maxBytes, 0, -1, 0,
            arrayOf(
                TdApi.FileTypeThumbnail(), TdApi.FileTypeDocument(),
                TdApi.FileTypeVideo(), TdApi.FileTypePhoto(),
                TdApi.FileTypeAudio(), TdApi.FileTypeAnimation(),
                TdApi.FileTypeVoiceNote(), TdApi.FileTypeVideoNote(),
            ),
            longArrayOf(chatId), LongArray(0), false, 0,
        )) { }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendTdlibParameters()
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _state.value = TelegramAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val info = state.codeInfo
                _state.value = TelegramAuthState.WaitCode(
                    phoneNumber = info.phoneNumber,
                    codeLength = codeLength(info.type),
                    timeoutSeconds = info.timeout,
                    canResend = info.nextType != null,
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _state.value = TelegramAuthState.WaitPassword(state.passwordHint.orEmpty())
            }
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> {
                _state.value = TelegramAuthState.WaitOtherDeviceConfirmation(state.link)
            }
            is TdApi.AuthorizationStateWaitRegistration -> {
                _state.value = TelegramAuthState.Unsupported(
                    title = "New account registration is not supported yet",
                    message = "TG Drive currently signs in to an existing Telegram account. " +
                        "Use the dedicated test account that already exists, or go back and enter a different phone number.",
                )
            }
            is TdApi.AuthorizationStateWaitEmailAddress,
            is TdApi.AuthorizationStateWaitEmailCode -> {
                _state.value = TelegramAuthState.Unsupported(
                    title = "Email sign-in is not supported yet",
                    message = "Telegram asked for email authentication. TG Drive Phase 2 supports phone, code, " +
                        "two-step password, and QR confirmation. Go back and use phone-number sign-in if Telegram allows it.",
                )
            }
            is TdApi.AuthorizationStateWaitPremiumPurchase -> {
                _state.value = TelegramAuthState.Unsupported(
                    title = "Telegram Premium purchase required",
                    message = "Telegram requires a Premium purchase before this account can finish signing in. " +
                        "TG Drive cannot complete that purchase. Use a different existing test account.",
                )
            }
            is TdApi.AuthorizationStateReady -> {
                _state.value = TelegramAuthState.Ready(account = null)
                loadCurrentAccount()
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                _state.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosing -> {
                _state.value = TelegramAuthState.Closing
            }
            is TdApi.AuthorizationStateClosed -> {
                synchronized(this) { client = null }
                _state.value = TelegramAuthState.Closed
            }
            else -> {
                _state.value = TelegramAuthState.Unsupported(
                    title = "Unsupported Telegram sign-in state",
                    message = "Telegram returned a sign-in state this version does not handle yet: " +
                        state.javaClass.simpleName,
                    canUsePhoneNumber = false,
                )
            }
        }
    }

    private fun sendTdlibParameters() {
        val credentials = credentialsProvider()
        if (credentials == null || !credentials.isValid()) {
            _state.value = TelegramAuthState.NeedsApiCredentials
            return
        }

        val accountRoot = File(appContext.filesDir, "tdlib/account-primary")
        val databaseDirectory = File(accountRoot, "database")
        val filesDirectory = File(accountRoot, "files")
        databaseDirectory.mkdirs()
        filesDirectory.mkdirs()

        val language = Locale.getDefault().toLanguageTag().ifBlank { "en" }
        val deviceModel = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Android device" }

        send(
            TdApi.SetTdlibParameters(
                false,
                databaseDirectory.absolutePath,
                filesDirectory.absolutePath,
                databaseEncryptionKeyProvider(),
                true,
                true,
                true,
                false,
                credentials.apiId,
                credentials.apiHash,
                language,
                deviceModel,
                "Android ${Build.VERSION.RELEASE}",
                applicationVersion,
            ),
        )
    }

    private fun loadCurrentAccount() {
        val activeClient = client ?: return
        activeClient.send(TdApi.GetMe()) { result ->
            when (result) {
                is TdApi.User -> {
                    val displayName = listOf(result.firstName, result.lastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { "Telegram account" }
                    val username = result.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                        ?: result.usernames?.activeUsernames?.firstOrNull { it.isNotBlank() }
                    currentAccountId = result.id
                    val account = TelegramAccount(
                        id = result.id,
                        displayName = displayName,
                        username = username,
                        phoneNumber = result.phoneNumber.orEmpty(),
                        profilePhotoPath = result.profilePhoto?.small?.local
                            ?.takeIf { it.isDownloadingCompleted }
                            ?.path?.takeIf { it.isNotBlank() },
                    )
                    _state.value = TelegramAuthState.Ready(account)
                    // Fetch the small profile photo for the lock-screen
                    // avatar if it is not on disk yet (best-effort).
                    val small = result.profilePhoto?.small
                    if (account.profilePhotoPath == null && small != null) {
                        activeClient.send(
                            TdApi.DownloadFile(small.id, 1, 0L, 0L, false),
                        ) { dl ->
                            if (dl is TdApi.File && dl.local.isDownloadingCompleted &&
                                dl.local.path.isNotBlank()
                            ) {
                                val current = _state.value
                                if (current is TelegramAuthState.Ready &&
                                    current.account?.id == account.id
                                ) {
                                    _state.value = TelegramAuthState.Ready(
                                        account.copy(profilePhotoPath = dl.local.path),
                                    )
                                }
                            }
                        }
                    }
                }
                is TdApi.Error -> reportTdError(result)
            }
        }
    }

    private fun codeLength(type: TdApi.AuthenticationCodeType?): Int? = when (type) {
        is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length
        is TdApi.AuthenticationCodeTypeSms -> type.length
        is TdApi.AuthenticationCodeTypeCall -> type.length
        is TdApi.AuthenticationCodeTypeFlashCall -> null
        is TdApi.AuthenticationCodeTypeMissedCall -> type.length
        is TdApi.AuthenticationCodeTypeFirebaseAndroid -> type.length
        is TdApi.AuthenticationCodeTypeFirebaseIos -> type.length
        else -> null
    }

    private fun reportTdError(error: TdApi.Error) {
        _lastError.value = friendlyError(error.code, error.message)
    }

    private fun reportError(error: Throwable) {
        _lastError.value = error.message?.takeIf { it.isNotBlank() }
            ?: "Telegram engine reported an unexpected error."
    }

    private fun friendlyError(code: Int, message: String?): String {
        val raw = message.orEmpty()
        return when {
            raw.contains("FLOOD_WAIT", ignoreCase = true) -> {
                val seconds = Regex("\\d+").find(raw)?.value
                if (seconds != null) {
                    "Telegram asked us to wait $seconds seconds before trying again."
                } else {
                    "Telegram asked us to wait before trying again."
                }
            }
            raw.contains("PHONE_NUMBER_INVALID", ignoreCase = true) ->
                "Telegram rejected that phone number. Check the country code and number."
            raw.contains("PHONE_CODE_INVALID", ignoreCase = true) ->
                "That authentication code is incorrect."
            raw.contains("PHONE_CODE_EXPIRED", ignoreCase = true) ->
                "That authentication code has expired. Request a new code."
            raw.contains("PASSWORD_HASH_INVALID", ignoreCase = true) ->
                "That two-step verification password is incorrect."
            raw.isNotBlank() -> "Telegram error $code: $raw"
            else -> "Telegram error $code."
        }
    }
}
