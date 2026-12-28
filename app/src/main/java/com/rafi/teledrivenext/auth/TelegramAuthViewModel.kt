package com.rafi.teledrivenext.auth

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rafi.teledrivenext.core.telegram.TelegramApiCredentials
import com.rafi.teledrivenext.core.telegram.TelegramAuthState
import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.MAX_UPLOAD_BYTES
import com.rafi.teledrivenext.core.telegram.StorageChannelCandidate
import com.rafi.teledrivenext.core.telegram.formatFileSize
import com.rafi.teledrivenext.core.telegram.StorageSetupState
import com.rafi.teledrivenext.drive.AppearanceSettings
import com.rafi.teledrivenext.drive.ChannelMode
import com.rafi.teledrivenext.drive.ChannelRegistry
import com.rafi.teledrivenext.drive.ChannelStore
import com.rafi.teledrivenext.drive.StorageChannel
import com.rafi.teledrivenext.drive.UploadEncryptionDecision
import com.rafi.teledrivenext.drive.channelTitleFor
import com.rafi.teledrivenext.drive.mergeDuplicateAutoBackupFolders
import com.rafi.teledrivenext.drive.restoreFoldersFromCaptions
import com.rafi.teledrivenext.drive.uploadEncryptionDecision
import com.rafi.teledrivenext.drive.BackupEngine
import com.rafi.teledrivenext.drive.BackupScheduler
import com.rafi.teledrivenext.drive.BackupSettings
import com.rafi.teledrivenext.drive.BackupStore
import com.rafi.teledrivenext.drive.DriveSort
import com.rafi.teledrivenext.drive.FolderCategory
import com.rafi.teledrivenext.drive.FolderState
import com.rafi.teledrivenext.drive.FolderStore
import com.rafi.teledrivenext.drive.DownloadedRecord
import com.rafi.teledrivenext.drive.DownloadedStore
import com.rafi.teledrivenext.drive.UploadQueue
import com.rafi.teledrivenext.core.telegram.DownloadedDriveFile
import com.rafi.teledrivenext.security.EncryptionState
import com.rafi.teledrivenext.security.SecureTelegramStore
import com.rafi.teledrivenext.security.VaultCrypto
import com.rafi.teledrivenext.security.VaultStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TelegramAuthViewModel(application: Application) : AndroidViewModel(application) {
    private val secureStore = SecureTelegramStore(application)
    private val client = TelegramClientProvider.get(application)

    val state: StateFlow<TelegramAuthState> = client.state
    val lastError: StateFlow<String?> = client.lastError

    // Phase 3 storage, sharing the same single TDLib client.
    val storageSetup = client.storageSetup
    val driveFiles = client.driveFiles
    val filesLoading = client.filesLoading
    val filesError = client.filesError
    val listingDiagnostics = client.listingDiagnostics
    val transfer = client.transfer
    val storageStatus = client.storageStatus
    val downloadedFile = client.downloadedFile
    val transferHistory = client.transferHistory
    fun clearCompletedTransfers() = client.clearCompletedTransfers()
    val rediscovery = client.rediscovery
    val channelStats = client.channelStats

    // Multi-channel registry (0.9.0): Normal + EncryptedOnly channels.
    private val channelStore = ChannelStore(application)
    private val _channelRegistry = MutableStateFlow(ChannelRegistry())
    val channelRegistry: StateFlow<ChannelRegistry> = _channelRegistry.asStateFlow()
    private val _channelBusy = MutableStateFlow(false)
    val channelBusy: StateFlow<Boolean> = _channelBusy.asStateFlow()
    @Volatile private var registryAccountId: Long? = null

    private fun saveRegistry(registry: ChannelRegistry) {
        // 0.9.1: one plain channel only; extra 0.9.0 channels unbind here.
        val single = registry.simplifiedToSingle()
        _channelRegistry.value = single
        if (single.accountId != -1L) channelStore.save(single)
        client.suppressBetterChannelPrompt = false
    }

    fun activeChannel(): StorageChannel? = _channelRegistry.value.active()

    /** Uploads are always plain (0.9.1). Decrypt-on-open stays hidden. */
    fun activeUploadDecision(): UploadEncryptionDecision =
        UploadEncryptionDecision.Plain

    private val driveSettings = DriveSettings(application)
    private val _textSize = MutableStateFlow(driveSettings.loadTextSize())
    val textSize: StateFlow<DriveTextSize> = _textSize.asStateFlow()
    private val _localMessage = MutableStateFlow<String?>(null)
    val localMessage: StateFlow<String?> = _localMessage.asStateFlow()

    private val _sort = MutableStateFlow(driveSettings.loadSort())
    val sort: StateFlow<DriveSort> = _sort.asStateFlow()
    private val _gridView = MutableStateFlow(driveSettings.loadGridView())
    val gridView: StateFlow<Boolean> = _gridView.asStateFlow()
    private val _appearance = MutableStateFlow(driveSettings.loadAppearance())
    val appearance: StateFlow<AppearanceSettings> = _appearance.asStateFlow()

    // Virtual folders (local metadata bound to account + storage chat).
    private val folderStore = FolderStore(application)
    private val _folderState = MutableStateFlow(FolderState())
    val folderState: StateFlow<FolderState> = _folderState.asStateFlow()
    private var folderBinding: Pair<Long, Long>? = null // accountId to chatId
    private val pendingUploadFolders = mutableMapOf<String, ArrayDeque<String?>>()

    // Client-side encryption vault.
    private val vaultStore = VaultStore(application)
    private val _encryptionState = MutableStateFlow(vaultStore.state())
    val encryptionState: StateFlow<EncryptionState> = _encryptionState.asStateFlow()
    private val _encryptionBusy = MutableStateFlow(false)
    val encryptionBusy: StateFlow<Boolean> = _encryptionBusy.asStateFlow()
    private val _encryptedMetadata =
        MutableStateFlow(vaultStore.metadataCache())
    val encryptedMetadata: StateFlow<Map<String, VaultCrypto.FileMetadata>> =
        _encryptedMetadata.asStateFlow()

    private fun refreshEncryptionState() {
        _encryptionState.value = vaultStore.state()
        _encryptedMetadata.value = vaultStore.metadataCache()
    }

    /** True when a vault recovery file exists in the channel listing. */
    fun vaultRecoveryFile(): DriveFile? = client.driveFiles.value
        .filter { VaultCrypto.isVaultFileName(it.name) }
        .maxByOrNull { it.dateEpochSeconds }

    /**
     * Enables encryption: generates the master key, runs an encrypt/decrypt
     * self-test, wraps the key (Keystore + passphrase), uploads the recovery
     * blob to the private channel, and only then turns encryption on.
     * Any failure leaves encryption OFF. Returns an error message or null.
     */
    fun enableEncryption(passphrase: String, onDone: (String?) -> Unit) {
        if (passphrase.length < VaultCrypto.MIN_PASSPHRASE_LENGTH) {
            onDone("Passphrase must be at least ${VaultCrypto.MIN_PASSPHRASE_LENGTH} characters.")
            return
        }
        if (_encryptionBusy.value) return
        _encryptionBusy.value = true
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    // Already configured (turned off earlier): verify the
                    // passphrase against the EXISTING vault and re-enable.
                    // Generating a new master key here would orphan every
                    // previously encrypted file.
                    val existing = vaultStore.passphraseWrapped()
                    if (existing != null && vaultStore.state().configured) {
                        VaultCrypto.unwrapMasterKey(existing, passphrase.toCharArray()).fill(0)
                        // Recovery blob must exist in every encrypted-only
                        // channel (and the active one) before re-enabling.
                        for (target in vaultBlobTargets()) {
                            val docs = client.fetchChannelDocumentsAwait(target.chatId)
                            if (docs?.none { VaultCrypto.isVaultFileName(it.name) } != false) {
                                check(uploadVaultBlob(target.chatId, existing) != null) {
                                    "Could not put the recovery file in " +
                                        "${target.displayName}. Encryption was not enabled."
                                }
                            }
                        }
                        vaultStore.setEnabled(true)
                        return@runCatching
                    }
                    val master = VaultCrypto.generateMasterKey()
                    check(VaultCrypto.selfTest(master)) {
                        "Encryption self-test failed. Encryption was not enabled."
                    }
                    val wrapped = VaultCrypto.wrapMasterKey(master, passphrase.toCharArray())
                    // Verify passphrase round-trip before trusting it.
                    check(
                        VaultCrypto.unwrapMasterKey(wrapped, passphrase.toCharArray())
                            .contentEquals(master),
                    ) { "Passphrase verification failed. Encryption was not enabled." }
                    // Recovery blob goes to every encrypted-only channel
                    // plus the active channel; any failure fails closed.
                    val targets = vaultBlobTargets()
                    check(targets.isNotEmpty()) {
                        "Set up a storage channel first. Encryption was not enabled."
                    }
                    var messageId: Long? = null
                    val uploadedTo = mutableListOf<Pair<Long, Long>>()
                    for (target in targets) {
                        val id = uploadVaultBlob(target.chatId, wrapped)
                        if (id == null) {
                            // Roll back blobs uploaded in this attempt.
                            uploadedTo.forEach { (chatId, msgId) ->
                                client.deleteDriveFile(
                                    DriveFile(msgId, 0, VaultCrypto.VAULT_FILE_NAME,
                                        0, "application/octet-stream", 0, null,
                                        false, chatId = chatId),
                                )
                            }
                            error(
                                "Could not upload the recovery file to " +
                                    "${target.displayName}. Encryption was not enabled. " +
                                    "Check storage setup and try again.",
                            )
                        }
                        uploadedTo += target.chatId to id
                        if (target.chatId == activeChannel()?.chatId) messageId = id
                    }
                    val vaultMessageId = messageId ?: uploadedTo.first().second
                    check(vaultStore.saveVault(master, wrapped, enabled = true, vaultMessageId)) {
                        "Could not save the vault on this phone. Encryption was not enabled."
                    }
                    master.fill(0)
                }.exceptionOrNull()?.message
            }
            _encryptionBusy.value = false
            refreshEncryptionState()
            if (error == null) {
                _localMessage.value =
                    "Encryption is ON. New uploads are encrypted on this phone " +
                        "before upload. Keep your passphrase safe — without it, " +
                        "encrypted files cannot be recovered."
                client.refreshDriveFiles()
            }
            onDone(error)
        }
    }

    /** Disabling stops encrypting new uploads; keys stay so old files decrypt. */
    fun disableEncryption(passphrase: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    val wrapped = vaultStore.passphraseWrapped()
                        ?: error("Encryption is not set up on this phone.")
                    VaultCrypto.unwrapMasterKey(wrapped, passphrase.toCharArray()).fill(0)
                    vaultStore.setEnabled(false)
                }.exceptionOrNull()?.message
            }
            refreshEncryptionState()
            if (error == null) {
                _localMessage.value =
                    "Encryption is OFF for normal channels. Encrypted-only " +
                        "channels still always encrypt. Already-encrypted files " +
                        "stay encrypted and can still be opened on this phone."
            }
            onDone(error)
        }
    }

    fun changePassphrase(old: String, new: String, onDone: (String?) -> Unit) {
        if (new.length < VaultCrypto.MIN_PASSPHRASE_LENGTH) {
            onDone("New passphrase must be at least ${VaultCrypto.MIN_PASSPHRASE_LENGTH} characters.")
            return
        }
        if (_encryptionBusy.value) return
        _encryptionBusy.value = true
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    val wrapped = vaultStore.passphraseWrapped()
                        ?: error("Encryption is not set up on this phone.")
                    val master = VaultCrypto.unwrapMasterKey(wrapped, old.toCharArray())
                    val rewrapped = VaultCrypto.wrapMasterKey(master, new.toCharArray())
                    val targets = vaultBlobTargets()
                    check(targets.isNotEmpty()) {
                        "No storage channel is set up. Passphrase unchanged."
                    }
                    var messageId: Long? = null
                    val newBlobs = mutableListOf<Pair<Long, Long>>()
                    for (target in targets) {
                        val id = uploadVaultBlob(target.chatId, rewrapped)
                        check(id != null) {
                            "Could not upload the new recovery file to " +
                                "${target.displayName}. Passphrase unchanged."
                        }
                        newBlobs += target.chatId to id
                        if (target.chatId == activeChannel()?.chatId) messageId = id
                    }
                    val vaultMessageId = messageId ?: newBlobs.first().second
                    check(
                        vaultStore.saveVault(
                            master, rewrapped, vaultStore.state().enabled, vaultMessageId,
                        ),
                    ) { "Could not save the new passphrase on this phone." }
                    master.fill(0)
                    // Remove old recovery blobs in every target channel so
                    // the old passphrase stops working. Best effort; the
                    // newest blob wins during recovery anyway.
                    for (target in targets) {
                        val docs = client.fetchChannelDocumentsAwait(target.chatId)
                            .orEmpty()
                        docs.filter { VaultCrypto.isVaultFileName(it.name) }
                            .filter { file ->
                                newBlobs.none { (chatId, msgId) ->
                                    chatId == target.chatId && msgId == file.messageId
                                }
                            }
                            .forEach { client.deleteDriveFile(it) }
                    }
                }.exceptionOrNull()?.message
            }
            _encryptionBusy.value = false
            refreshEncryptionState()
            if (error == null) _localMessage.value = "Recovery passphrase changed."
            onDone(error)
        }
    }

    /**
     * Reinstall / new phone: restore the vault from a recovery blob.
     * Searches every registered channel (encrypted-only channels hold a
     * copy), not just the active one.
     */
    fun restoreVault(passphrase: String, onDone: (String?) -> Unit) {
        if (_encryptionBusy.value) return
        _encryptionBusy.value = true
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    val registry = _channelRegistry.value
                    val chatIds = (registry.channels.map { it.chatId } +
                        listOfNotNull(registry.active()?.chatId)).distinct()
                    var vaultFile: DriveFile? = vaultRecoveryFile()
                    if (vaultFile == null) {
                        for (chatId in chatIds) {
                            val docs = client.fetchChannelDocumentsAwait(chatId)
                                .orEmpty()
                            vaultFile = docs
                                .filter { VaultCrypto.isVaultFileName(it.name) }
                                .maxByOrNull { it.dateEpochSeconds }
                            if (vaultFile != null) break
                        }
                    }
                    val found = vaultFile ?: error(
                        "No vault recovery file found in your storage channels yet. " +
                            "Wait for files to load, add your encrypted channel, " +
                            "or enable encryption first.",
                    )
                    val path = client.downloadFileAwait(found)
                        ?: error("Could not download the vault recovery file.")
                    val wrapped = VaultCrypto.decodeRecoveryBlob(File(path).readBytes())
                    val master = VaultCrypto.unwrapMasterKey(wrapped, passphrase.toCharArray())
                    check(VaultCrypto.selfTest(master)) { "Vault self-test failed." }
                    check(
                        vaultStore.saveVault(
                            master, wrapped, enabled = true, found.messageId,
                        ),
                    ) { "Could not save the restored vault on this phone." }
                    master.fill(0)
                }.exceptionOrNull()?.message
            }
            _encryptionBusy.value = false
            refreshEncryptionState()
            if (error == null) {
                _localMessage.value =
                    "Vault restored. Encrypted files can now be opened. " +
                        "Use Recover file names to show original names."
            }
            onDone(error)
        }
    }

    /**
     * Recovers original names for encrypted files whose local metadata cache
     * is empty (e.g. after reinstall). Honest cost: each file is downloaded
     * in full by TDLib, then only its header is read.
     */
    fun recoverEncryptedNames() {
        if (_encryptionBusy.value) return
        val master = vaultStore.masterKey()
        if (master == null) {
            _localMessage.value =
                "Restore your vault with your recovery passphrase first (Settings > Encryption)."
            return
        }
        _encryptionBusy.value = true
        viewModelScope.launch {
            var recovered = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                val known = vaultStore.metadataCache()
                val targets = client.driveFiles.value.filter {
                    it.encrypted &&
                        vaultStore.metadataKey(it.chatId, it.messageId) !in known &&
                        vaultStore.metadataKey(0L, it.messageId) !in known
                }
                for ((index, file) in targets.withIndex()) {
                    _localMessage.value =
                        "Recovering file names (${index + 1}/${targets.size})…"
                    val ok = runCatching {
                        val path = client.downloadFileAwait(file) ?: return@runCatching false
                        val meta = File(path).inputStream().use {
                            VaultCrypto.readMetadata(it, master)
                        }
                        vaultStore.cacheMetadata(file.chatId, file.messageId, meta)
                        true
                    }.getOrDefault(false)
                    if (ok) recovered++ else failed++
                }
            }
            master.fill(0)
            _encryptionBusy.value = false
            refreshEncryptionState()
            _localMessage.value = when {
                recovered == 0 && failed == 0 -> "All encrypted file names are already known."
                failed == 0 -> "Recovered names for $recovered encrypted file(s)."
                else -> "Recovered $recovered name(s); $failed could not be read " +
                    "(different vault key or damaged file)."
            }
        }
    }

    /**
     * Prepares a downloaded file for open/share. Plain files pass through.
     * Encrypted files are decrypted (streaming, verified) into cache with
     * their original name. Returns null and sets a message on failure;
     * partial plaintext is deleted, never presented.
     */
    suspend fun prepareDownloaded(file: DownloadedDriveFile): DownloadedDriveFile? {
        val source = File(file.localPath)
        val encrypted = VaultCrypto.isEncryptedFileName(file.name) ||
            withContext(Dispatchers.IO) {
                runCatching { source.inputStream().use { VaultCrypto.hasEncryptedHeader(it) } }
                    .getOrDefault(false)
            }
        if (!encrypted) return file
        val master = vaultStore.masterKey()
        if (master == null) {
            _localMessage.value =
                "This file was encrypted by an older TG Drive version and " +
                    "its key is not on this phone, so it cannot be opened."
            return null
        }
        return withContext(Dispatchers.IO) {
            try {
                _localMessage.value = "Decrypting…"
                val dir = File(
                    getApplication<Application>().cacheDir,
                    "decrypted/${UUID.randomUUID()}",
                ).apply { mkdirs() }
                val temp = File(dir, "decrypting.tmp")
                val meta = source.inputStream().use { input ->
                    temp.outputStream().use { output ->
                        VaultCrypto.decryptStream(input, output, master)
                    }
                }
                val target = File(dir, sanitizeFileName(meta.name))
                check(temp.renameTo(target)) { "Could not finish decryption." }
                // Cache metadata against the message when we can match it.
                client.driveFiles.value.firstOrNull { it.fileId == file.fileId }?.let {
                    vaultStore.cacheMetadata(it.chatId, it.messageId, meta)
                }
                refreshEncryptionState()
                _localMessage.value = null
                DownloadedDriveFile(
                    file.fileId, meta.name, meta.mimeType, target.absolutePath,
                    file.messageId, file.chatId,
                )
            } catch (e: Exception) {
                _localMessage.value =
                    "Could not decrypt this file: ${e.message ?: "wrong key or damaged file."} " +
                        "No partial file was opened."
                null
            } finally {
                master.fill(0)
            }
        }
    }

    // Auto backup.
    private val backupStore = BackupStore(application)
    private val _backupSettings = MutableStateFlow(backupStore.load())
    val backupSettings: StateFlow<BackupSettings> = _backupSettings.asStateFlow()
    private val _backupRunning = MutableStateFlow(false)
    val backupRunning: StateFlow<Boolean> = _backupRunning.asStateFlow()
    private val _backupProgress = MutableStateFlow<String?>(null)
    val backupProgress: StateFlow<String?> = _backupProgress.asStateFlow()
    private val _backupCounts =
        MutableStateFlow<com.rafi.teledrivenext.drive.BackupSourceCounts?>(null)
    val backupCounts: StateFlow<com.rafi.teledrivenext.drive.BackupSourceCounts?> =
        _backupCounts.asStateFlow()
    private val _backupCounting = MutableStateFlow(false)
    val backupCounting: StateFlow<Boolean> = _backupCounting.asStateFlow()
    private val _backupStopping = MutableStateFlow(false)
    val backupStopping: StateFlow<Boolean> = _backupStopping.asStateFlow()

    private val _relabelRunning = MutableStateFlow(false)
    val relabelRunning: StateFlow<Boolean> = _relabelRunning.asStateFlow()
    private val _relabelProgress = MutableStateFlow<String?>(null)
    val relabelProgress: StateFlow<String?> = _relabelProgress.asStateFlow()
    private val _relabelStopping = MutableStateFlow(false)
    val relabelStopping: StateFlow<Boolean> = _relabelStopping.asStateFlow()

    /** Add human date labels to old cloud files, captions edited in place. */
    fun runRelabel() {
        if (_relabelRunning.value) return
        val chatId = (client.storageSetup.value as?
            com.rafi.teledrivenext.core.telegram.StorageSetupState.Ready)?.chatId
        if (chatId == null) {
            _localMessage.value = "Private storage is not connected yet."
            return
        }
        _relabelRunning.value = true
        _relabelStopping.value = false
        viewModelScope.launch {
            try {
                val result = com.rafi.teledrivenext.drive.RelabelEngine.run(
                    getApplication(), chatId,
                ) { progress ->
                    if (!_relabelStopping.value) _relabelProgress.value = progress
                }
                _localMessage.value = result.message
                client.refreshDriveFiles()
            } finally {
                _relabelRunning.value = false
                _relabelStopping.value = false
                _relabelProgress.value = null
            }
        }
    }

    fun stopRelabel() {
        if (!_relabelRunning.value) return
        com.rafi.teledrivenext.drive.RelabelEngine.requestStop()
        _relabelStopping.value = true
        _relabelProgress.value = "Stopping…"
    }

    /** Stop backup and cancel the current file now (1.0.5 / issue #6). */
    fun stopBackup() {
        if (!_backupRunning.value) return
        com.rafi.teledrivenext.drive.BackupEngine.requestStop()
        // Stop/Off cancels the current file now. That item is marked
        // skipped so auto backup does not retry it. Manual upload of
        // the same file stays allowed. Already-uploaded files stay.

        client.cancelPendingUploads()
        _backupStopping.value = true
        _backupProgress.value = "Stopping…"
    }

    val uploadJobs = UploadQueue.jobs
    val uploadsPaused = UploadQueue.paused
    val uploadsSystemPaused = UploadQueue.systemPaused
    fun pauseUploads() = UploadQueue.pause(getApplication())
    fun resumeUploads() = UploadQueue.resume(getApplication())
    fun cancelUpload(id: String) = UploadQueue.cancel(getApplication(), id)
    fun cancelAllUploads() = UploadQueue.cancelAll(getApplication())
    fun retryUpload(id: String) = UploadQueue.retry(getApplication(), id)

    // Downloads/kill-switch state MUST be declared before init{} (0.9.8):
    // in 0.9.7 these were declared after init, so refreshDownloads() in
    // init touched uninitialized (null) backing fields -> startup NPE
    // on every launch, debug and release. Kotlin runs property
    // initializers and init blocks in declaration order.
    private val downloadedStore = DownloadedStore(application)
    private val _downloads = MutableStateFlow<List<DownloadedRecord>>(emptyList())
    val downloads: StateFlow<List<DownloadedRecord>> = _downloads.asStateFlow()
    private val _killSwitchProgress = MutableStateFlow<String?>(null)
    val killSwitchProgress: StateFlow<String?> = _killSwitchProgress.asStateFlow()

    init {
        // 0.9.8: optional features must never crash startup. Each guarded
        // and deferred until after first frame / auth start.
        runCatching { UploadQueue.init(application) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(1500)
            runCatching { refreshDownloads() }
            runCatching { client.capStorageFileCache(500L * 1024 * 1024) }
            // Only restart uploads if not system-paused (budget spent):
            // auto-starting then can kill the app at splash.
            runCatching {
                if (!UploadQueue.systemPaused.value &&
                    UploadQueue.jobs.value.any {
                        it.state == com.rafi.teledrivenext.drive.UploadJobState.Queued }) {
                    UploadQueue.startService(application)
                }
            }
        }
        // 0.9.1: encryption removed. Turn it off; keys stay on the phone so
        // any old encrypted files still decrypt when opened.
        vaultStore.setEnabled(false)
        refreshEncryptionState()
        client.start()
        // Load the channel registry for the signed-in account. With a
        // registry, activate its active channel directly; without one, run
        // the legacy single-channel setup and migrate the result to Normal.
        viewModelScope.launch {
            client.state.collect { authState ->
                val account = (authState as? TelegramAuthState.Ready)?.account
                    ?: return@collect
                if (registryAccountId == account.id) return@collect
                registryAccountId = account.id
                val registry = channelStore.load(account.id)
                saveRegistry(registry)
                val active = registry.active()
                if (active != null) {
                    bindFolders(account.id, active.chatId)
                    client.activateStorageChannel(active.chatId, active.title)
                    client.refreshChannelStats(registry.channels.map { it.chatId })
                } else {
                    client.ensureStorageSetup()
                }
            }
        }
        viewModelScope.launch {
            client.storageSetup.collect { setup ->
                if (setup !is StorageSetupState.Ready) return@collect
                val accountId = registryAccountId ?: return@collect
                val registry = _channelRegistry.value
                if (registry.channels.isEmpty()) {
                    saveRegistry(ChannelRegistry.migrated(
                        accountId, setup.chatId, setup.title,
                        System.currentTimeMillis()))
                    bindFolders(accountId, setup.chatId)
                }
            }
        }
        // After a reinstall the channel listing is the history. Rebuild
        // Auto Backup folders from captions only when this phone has none.
        viewModelScope.launch {
            client.driveFiles.collect { files ->
                if (files.isEmpty() || folderBinding == null) return@collect
                val current = _folderState.value
                val restored = mergeDuplicateAutoBackupFolders(
                    restoreFoldersFromCaptions(
                        current, files, System.currentTimeMillis()),
                )
                if (restored != current) updateFolderState { restored }
            }
        }
        // Assign freshly uploaded files to the folder they were uploaded into.
        viewModelScope.launch {
            client.lastUploaded.collect { uploaded ->
                if (uploaded == null) return@collect
                val queue = synchronized(pendingUploadFolders) {
                    pendingUploadFolders[uploaded.name]
                }
                val folderId = synchronized(pendingUploadFolders) {
                    if (queue.isNullOrEmpty()) null else queue.removeFirst()
                }
                if (folderId != null) {
                    updateFolderState { it.moveFile(uploaded.messageId, folderId) }
                }
                client.consumeLastUploaded()
            }
        }
    }

    fun saveCredentials(apiIdText: String, apiHash: String): Boolean {
        val apiId = apiIdText.trim().toIntOrNull()
        val credentials = apiId?.let {
            TelegramApiCredentials(apiId = it, apiHash = apiHash.trim())
        }
        if (credentials == null || !credentials.isValid()) return false
        if (!secureStore.saveCredentials(credentials)) return false
        client.clearError()
        client.restart()
        return true
    }

    fun submitPhoneNumber(phoneNumber: String) = client.submitPhoneNumber(phoneNumber)

    fun submitCode(code: String) = client.submitCode(code)

    fun resendCode() = client.resendCode()

    fun submitPassword(password: String) = client.submitPassword(password)

    fun requestQrCodeAuthentication() = client.requestQrCodeAuthentication()

    fun usePhoneNumberAgain() {
        // TDLib allows setAuthenticationPhoneNumber from several pending states.
        // The UI collects the number again before calling submitPhoneNumber.
        client.clearError()
    }

    fun logout() = client.logout()

    fun restart() = client.restart()

    fun clearError() = client.clearError()

    fun ensureStorageSetup() = client.ensureStorageSetup()

    /** Small preview only (0.9.6): downloads the TDLib thumbnail file at
     *  low priority, never the full video/photo. Null = no thumbnail. */
    suspend fun loadThumbnail(file: DriveFile): String? =
        client.downloadThumbnailAwait(file)
    fun searchStorageCandidates() = client.searchStorageCandidates()
    fun createStorageChannel() = client.createStorageChannel()
    fun findStorageChannelAgain() = client.findStorageChannelAgain()
    fun dismissRediscovery() = client.dismissRediscovery()

    // ---- Multi-channel operations ----

    fun switchChannel(channel: StorageChannel) {
        val registry = _channelRegistry.value.switchTo(channel.chatId)
        saveRegistry(registry)
        registryAccountId?.let { bindFolders(it, channel.chatId) }
        client.activateStorageChannel(channel.chatId, channel.title)
        client.refreshChannelStats(registry.channels.map { it.chatId })
_localMessage.value = "Now in ${channel.displayName}."
    }

    /**
     * Rediscovery / setup choice: a registered channel is switched to;
     * an unregistered one is added as Normal and switched to. Never
     * merges or deletes channels.
     */
    fun useStorageCandidateAsChannel(candidate: StorageChannelCandidate) {
        val existing = _channelRegistry.value.channel(candidate.chatId)
        if (existing != null) {
            switchChannel(existing)
        } else {
            addChannel(
                StorageChannel(candidate.chatId, candidate.title,
                    mode = ChannelMode.Normal,
                    addedAtMillis = System.currentTimeMillis()),
                switch = true,
            )
        }
    }

    /** Adds an existing private channel found by discovery, then switches. */
    fun addExistingChannel(
        candidate: StorageChannelCandidate, mode: ChannelMode, label: String,
    ) {
        if (_channelRegistry.value.isRegistered(candidate.chatId)) {
            _localMessage.value = "That channel is already in TG Drive."
            return
        }
        addChannel(
            StorageChannel(candidate.chatId, candidate.title, label.trim(), mode,
                System.currentTimeMillis()),
            switch = true,
        )
    }

    /** Creates a new private channel "TG Drive Storage - <name>". */
    fun createChannel(name: String, mode: ChannelMode) {
        if (_channelBusy.value) return
        val title = runCatching { channelTitleFor(name) }.getOrElse {
            _localMessage.value = it.message; return
        }
        _channelBusy.value = true
        client.createPrivateChannel(title) { candidate, error ->
            _channelBusy.value = false
            if (candidate == null) {
                _localMessage.value = error ?: "Could not create the channel."
                return@createPrivateChannel
            }
            addChannel(
                StorageChannel(candidate.chatId, candidate.title,
                    label = name.trim(), mode = mode,
                    addedAtMillis = System.currentTimeMillis()),
                switch = true,
            )
            _localMessage.value = "Private channel ${name.trim()} created."
        }
    }

    private fun addChannel(channel: StorageChannel, switch: Boolean) {
        val accountId = registryAccountId ?: return
        var registry = _channelRegistry.value
        if (registry.accountId == -1L) registry = registry.copy(accountId = accountId)
        saveRegistry(registry.add(channel, makeActive = switch))
        if (switch) {
            bindFolders(accountId, channel.chatId)
            client.activateStorageChannel(channel.chatId, channel.title)
        }
        client.refreshChannelStats(_channelRegistry.value.channels.map { it.chatId })
        if (channel.isEncryptedOnly) ensureVaultBlobInChannel(channel)
    }

    fun renameChannelLabel(channel: StorageChannel, label: String) {
        saveRegistry(_channelRegistry.value.rename(channel.chatId, label))
        _localMessage.value = "Channel label saved on this phone."
    }

    fun setChannelMode(channel: StorageChannel, mode: ChannelMode) {
        if (channel.mode == mode) return
        saveRegistry(_channelRegistry.value.setMode(channel.chatId, mode))
        val updated = _channelRegistry.value.channel(channel.chatId) ?: return
        if (mode == ChannelMode.EncryptedOnly) {
            ensureVaultBlobInChannel(updated)
            _localMessage.value =
                "${updated.displayName} is now encrypted-only. New uploads are " +
                    "always encrypted" +
                    if (!vaultStore.state().configured) {
                        " — set up Encryption first, uploads are blocked until then."
                    } else "."
        } else {
            _localMessage.value =
                "${updated.displayName} is now a normal channel. Existing " +
                    "encrypted files stay encrypted."
        }
    }

    /** Unbinds only — the Telegram channel and its files are never deleted. */
    fun removeChannel(channel: StorageChannel) {
        val wasActive = _channelRegistry.value.active()?.chatId == channel.chatId
        val registry = _channelRegistry.value.remove(channel.chatId)
        saveRegistry(registry)
        val fallback = registry.active()
        when {
            fallback != null && wasActive -> {
                registryAccountId?.let { bindFolders(it, fallback.chatId) }
                client.activateStorageChannel(fallback.chatId, fallback.title)
            }
            fallback == null -> {
                folderBinding = null
                _folderState.value = FolderState()
                client.resetStorageSetup()
                client.ensureStorageSetup()
            }
        }
        _localMessage.value =
            "${channel.displayName} removed from TG Drive. The Telegram channel " +
                "and its files were not deleted."
    }

    fun setBackupChannel(chatId: Long?) {
        saveRegistry(_channelRegistry.value.setBackupTarget(chatId))
        val target = _channelRegistry.value.resolveBackupTarget()
        _localMessage.value = if (target != null) {
            "Auto backup will upload to ${target.displayName}" +
                if (target.isEncryptedOnly) " (encrypted-only)." else "."
        } else "Auto backup target cleared."
    }

    fun refreshChannelStats() {
        client.refreshChannelStats(_channelRegistry.value.channels.map { it.chatId })
    }

    /** Discovery list for "add existing channel" (excludes registered). */
    fun searchAddableChannels(
        onDone: (List<StorageChannelCandidate>, String?) -> Unit,
    ) {
        if (_channelBusy.value) return
        _channelBusy.value = true
        client.searchChannelCandidates { result ->
            result.fold(
                onSuccess = { candidates ->
                    val addable = candidates.filterNot {
                        _channelRegistry.value.isRegistered(it.chatId)
                    }
                    client.countCandidates(addable) { counted ->
                        _channelBusy.value = false
                        onDone(counted.sortedByDescending {
                            it.lastMessageEpochSeconds
                        }, null)
                    }
                },
                onFailure = { e ->
                    _channelBusy.value = false
                    onDone(emptyList(), e.message ?: "Search failed")
                },
            )
        }
    }

    /**
     * Ensures the vault recovery blob exists in [channel] (encrypted
     * channels must be recoverable after reinstall). No-op without a vault.
     */
    fun ensureVaultBlobInChannel(channel: StorageChannel) {
        val wrapped = vaultStore.passphraseWrapped() ?: return
        if (!vaultStore.state().configured) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val docs = client.fetchChannelDocumentsAwait(channel.chatId)
                        ?: return@runCatching false
                    if (docs.any { VaultCrypto.isVaultFileName(it.name) }) {
                        return@runCatching true
                    }
                    uploadVaultBlob(channel.chatId, wrapped) != null
                }.getOrDefault(false)
            }
            if (!ok) {
                _localMessage.value =
                    "Could not put the vault recovery file in ${channel.displayName}. " +
                        "Encrypted files there may not be recoverable after reinstall " +
                        "until this succeeds — check connection and re-open the channel."
            }
        }
    }

    /** Uploads the recovery blob to one channel; returns messageId or null. */
    private suspend fun uploadVaultBlob(
        chatId: Long, wrapped: VaultCrypto.WrappedMasterKey,
    ): Long? {
        val app = getApplication<Application>()
        val dir = File(app.cacheDir, "vault").apply { mkdirs() }
        val blob = File(dir, VaultCrypto.VAULT_FILE_NAME)
        return try {
            blob.writeBytes(VaultCrypto.encodeRecoveryBlob(wrapped))
            client.uploadDocumentAwait(
                blob.absolutePath, VaultCrypto.VAULT_FILE_NAME, blob.length(),
                caption = "TG Drive vault recovery", chatId = chatId,
            )
        } finally {
            blob.delete()
        }
    }

    /** Channels that must hold the vault blob: encrypted-only + active. */
    private fun vaultBlobTargets(): List<StorageChannel> {
        val registry = _channelRegistry.value
        val targets = registry.channels.filter { it.isEncryptedOnly }.toMutableList()
        registry.active()?.let { active ->
            if (targets.none { it.chatId == active.chatId }) targets += active
        }
        return targets
    }
    fun refreshDriveFiles() = client.refreshDriveFiles()
    fun clearFilesError() = client.clearFilesError()
    // ---- Downloads on phone (0.9.7): Download/TG Drive, no double copy ----

    fun refreshDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { _downloads.value = downloadedStore.loadVerified() }
        }
    }

    /**
     * Exports a just-downloaded cache file to Download/TG Drive, records
     * it, then deletes the cache copy so only ONE copy stays on the phone.
     * Returns the record, or null if export failed (cache copy kept then).
     */
    suspend fun exportDownloaded(file: DownloadedDriveFile): DownloadedRecord? {
        val existing = withContext(Dispatchers.IO) {
            downloadedStore.loadVerified()
                .firstOrNull { it.messageId == file.messageId && file.messageId != 0L }
        }
        if (existing != null) {
            // Already saved on phone: drop the fresh cache duplicate.
            client.deleteLocalCachedFile(file.fileId)
            withContext(Dispatchers.IO) { runCatching { File(file.localPath).delete() } }
            _downloads.value = downloadedStore.loadVerified()
            return existing
        }
        val record = withContext(Dispatchers.IO) {
            downloadedStore.exportToDownloads(
                File(file.localPath), file.messageId, file.chatId,
                file.name, file.mimeType)
        } ?: return null
        // Move, not copy: remove TDLib cache + any decrypted temp.
        client.deleteLocalCachedFile(file.fileId)
        withContext(Dispatchers.IO) {
            runCatching { File(file.localPath).delete() }
            _downloads.value = downloadedStore.loadVerified()
        }
        refreshCacheSize()
        return record
    }

    /** Deletes the phone copy only; the cloud file stays. */
    fun deleteDownloadedLocal(record: DownloadedRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            downloadedStore.deleteLocal(record)
            _downloads.value = downloadedStore.remove(record.messageId)
            _localMessage.value =
                "Deleted phone copy of ${record.name}. Cloud copy kept."
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            downloadedStore.load().forEach { downloadedStore.deleteLocal(it) }
            downloadedStore.clear()
            _downloads.value = emptyList()
            _localMessage.value = "Downloaded phone copies cleared. Cloud files kept."
        }
    }

    // ---- Kill switch (0.9.7) ----

    /**
     * Deletes every file in the storage channel + local folders/stars/
     * queue/downloads/cache. Login, channel, app lock and settings stay.
     * UI must gate this behind PIN/fingerprint + typing DELETE.
     */
    fun runKillSwitch() {
        viewModelScope.launch {
            _killSwitchProgress.value = "Stopping uploads…"
            UploadQueue.clearAll(getApplication())
            _killSwitchProgress.value = "Deleting cloud files…"
            val result = client.deleteAllStorageFiles { deleted ->
                _killSwitchProgress.value = "Deleted $deleted files…"
            }
            withContext(Dispatchers.IO) {
                // Local metadata + phone copies + cache.
                folderBinding?.let { (accountId, chatId) ->
                    folderStore.save(accountId, chatId, FolderState())
                }
                _folderState.value = FolderState()
                downloadedStore.load().forEach { downloadedStore.deleteLocal(it) }
                downloadedStore.clear()
                _downloads.value = emptyList()
                getApplication<Application>().cacheDir
                    .listFiles()?.forEach { it.deleteRecursively() }
            }
            client.capStorageFileCache(0)
            refreshCacheSize()
            client.refreshDriveFiles()
            _killSwitchProgress.value = null
            _localMessage.value = when {
                result.error == null ->
                    "Kill switch done: ${result.deleted} cloud files deleted. " +
                        "Login and channel kept."
                result.remaining > 0 ->
                    "Deleted ${result.deleted} files, but ${result.remaining} " +
                        "remain (${result.error}). Run it again to retry."
                else ->
                    "Deleted ${result.deleted} files. Could not verify the " +
                        "rest (${result.error}). Check Files and retry if needed."
            }
        }
    }

    // ---- Bulk actions (multi-select, 0.9.7) ----
    fun bulkDelete(files: List<DriveFile>) {
        files.forEach { client.deleteDriveFile(it) }
        _localMessage.value = "Deleting ${files.size} files…"
    }

    fun bulkStar(files: List<DriveFile>) {
        updateFolderState { state ->
            state.copy(starred = state.starred + files.map { it.messageId })
        }
        _localMessage.value = "Starred ${files.size} files."
    }

    fun bulkMoveToFolder(files: List<DriveFile>, folderId: String?) {
        updateFolderState { state ->
            var next = state
            files.forEach { next = next.moveFile(it.messageId, folderId) }
            next
        }
        _localMessage.value = "Moved ${files.size} files."
    }

    fun bulkDownload(files: List<DriveFile>) {
        files.forEach { client.downloadDriveFile(it) }
        _localMessage.value = "Downloading ${files.size} files to Download/TG Drive…"
    }

    fun downloadDriveFile(file: DriveFile) = client.downloadDriveFile(file)
    fun removeDownload(file: DriveFile) = client.removeDownload(file)
    fun deleteDriveFile(file: DriveFile) = client.deleteDriveFile(file)
    fun consumeDownloadedFile() = client.consumeDownloadedFile()
    fun clearStorageStatus() = client.clearStorageStatus()
    fun clearLocalMessage() { _localMessage.value = null }
    fun showLocalMessage(message: String) { _localMessage.value = message }

    fun setTextSize(size: DriveTextSize) {
        _textSize.value = size
        driveSettings.saveTextSize(size)
    }

    fun setSort(sort: DriveSort) {
        _sort.value = sort
        driveSettings.saveSort(sort)
    }

    fun setGridView(grid: Boolean) {
        _gridView.value = grid
        driveSettings.saveGridView(grid)
    }

    fun setAppearance(settings: AppearanceSettings) {
        _appearance.value = settings
        driveSettings.saveAppearance(settings)
    }

    fun bindFolders(accountId: Long, chatId: Long) {
        if (folderBinding == accountId to chatId) return
        folderBinding = accountId to chatId
        val loaded = folderStore.load(accountId, chatId)
        val restored = mergeDuplicateAutoBackupFolders(
            restoreFoldersFromCaptions(
                loaded, client.driveFiles.value, System.currentTimeMillis()),
        )
        _folderState.value = restored
        if (restored != loaded) persistFolderState()
    }

    private val folderSaveLock = Any()

    private fun persistFolderState() {
        val binding = folderBinding ?: return
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(folderSaveLock) {
                folderStore.save(binding.first, binding.second, _folderState.value)
            }
        }
    }

    private fun updateFolderState(transform: (FolderState) -> FolderState) {
        if (folderBinding == null) return
        _folderState.value = transform(_folderState.value)
        // Encode + prefs write off the main thread so starring/moving a file
        // does not hitch a ~400-file list. Always persist the latest state.
        persistFolderState()
    }

    fun createFolder(name: String, coverUri: Uri? = null, category: FolderCategory = FolderCategory.General): String? = runCatching {
        updateFolderState { it.createFolder(name, System.currentTimeMillis(), category = category) }
        if (coverUri != null) {
            _folderState.value.folderByName(name.trim())?.let { setFolderCover(it.id, coverUri) }
        }
        null
    }.getOrElse { it.message ?: "Could not create folder." }

    /** Copies a sampled/compressed cover into app-private folder_covers/. */
    fun setFolderCover(folderId: String, uri: Uri?) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(app.filesDir, "folder_covers").apply { mkdirs() }
            val target = File(dir, "$folderId.jpg")
            if (uri == null) {
                target.delete()
                withContext(Dispatchers.Main) { updateFolderState { it.setCover(folderId, null) } }
                return@launch
            }
            val ok = runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
                val bitmap = app.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(
                        it, null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                } ?: return@runCatching false
                target.outputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                }
                true
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (ok) updateFolderState { it.setCover(folderId, target.absolutePath) }
                else _localMessage.value = "Could not use that cover picture."
            }
        }
    }

    fun renameFolder(id: String, name: String): String? = runCatching {
        updateFolderState { it.renameFolder(id, name) }
        null
    }.getOrElse { it.message ?: "Could not rename folder." }

    fun updateFolder(id: String, name: String, category: FolderCategory, coverUri: Uri? = null): String? =
        runCatching {
            updateFolderState { it.renameFolder(id, name).setCategory(id, category) }
            if (coverUri != null) setFolderCover(id, coverUri)
            null
        }.getOrElse { it.message ?: "Could not update folder." }

    /** Files inside return to My Drive root; they are never deleted.
     *  Only the folder's local cover copy is deleted with it. */
    fun deleteFolder(id: String) {
        _folderState.value.folder(id)?.coverPath?.let { File(it).delete() }
        updateFolderState { it.deleteFolder(id) }
    }

    fun moveFileToFolder(file: DriveFile, folderId: String?) =
        updateFolderState { it.moveFile(file.messageId, folderId) }

    fun toggleStar(file: DriveFile) = updateFolderState { it.toggleStar(file.messageId) }

    fun togglePinFolder(folderId: String) =
        updateFolderState { it.togglePin(folderId) }

    fun deleteDriveFileAndAssignment(file: DriveFile) {
        vaultStore.removeMetadata(file.chatId, file.messageId)
        refreshEncryptionState()
        updateFolderState { it.removeFile(file.messageId) }
        client.deleteDriveFile(file)
    }

    // ---- Cache management (never touches TDLib database/session) ----

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSizeBytes.value = getApplication<Application>().cacheDir
                .walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheDir = getApplication<Application>().cacheDir
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            _cacheSizeBytes.value = 0L
            _localMessage.value = "Cache cleared. Your Telegram login and cloud files were not touched."
        }
    }

    // ---- Auto backup ----

    /** First chosen folder fills the legacy slot; later ones are added. */
    fun setBackupTree(uri: Uri, label: String) {
        val current = _backupSettings.value
        val uriString = uri.toString()
        val updated = when {
            current.allTrees().any { it.uri == uriString } -> current
            current.treeUri == null ->
                current.copy(treeUri = uriString, treeLabel = label)
            else -> current.copy(
                extraTrees = current.extraTrees +
                    com.rafi.teledrivenext.drive.BackupTree(uriString, label),
            )
        }
        applyBackupSettings(updated)
    }

    fun removeBackupTree(uriString: String) {
        val current = _backupSettings.value
        val updated = if (current.treeUri == uriString) {
            current.copy(treeUri = null, treeLabel = null)
        } else {
            current.copy(extraTrees = current.extraTrees.filter { it.uri != uriString })
        }
        applyBackupSettings(updated)
    }

    fun setBackupGalleryPhotos(enabled: Boolean) =
        applyBackupSettings(_backupSettings.value.copy(galleryPhotos = enabled))

    fun setBackupGalleryVideos(enabled: Boolean) =
        applyBackupSettings(_backupSettings.value.copy(galleryVideos = enabled))

    fun setBackupScreenshots(enabled: Boolean) =
        applyBackupSettings(_backupSettings.value.copy(screenshots = enabled))

    fun setBackupDownloads(enabled: Boolean) =
        applyBackupSettings(_backupSettings.value.copy(downloads = enabled))

    fun setBackupDocuments(enabled: Boolean) =
        applyBackupSettings(_backupSettings.value.copy(documents = enabled))

    private fun applyBackupSettings(updated: BackupSettings) {
        _backupSettings.value = updated
        backupStore.save(updated)
        if (updated.enabled && updated.hasAnySource()) {
            BackupScheduler.schedule(getApplication(), updated.wifiOnly)
        } else if (updated.enabled) {
            BackupScheduler.cancel(getApplication())
        }
    }

    /** Real found/pending counts for the Auto backup screen (IO, guarded). */
    fun refreshBackupCounts(storageChatId: Long?) {
        if (_backupCounting.value) return
        _backupCounting.value = true
        viewModelScope.launch {
            try {
                // Keep last good counts on failure: never flicker to
                // "0 files found" while a backup is running (1.0.1).
                runCatching {
                    com.rafi.teledrivenext.drive.BackupEngine
                        .countSources(getApplication(), storageChatId)
                }.getOrNull()?.let { _backupCounts.value = it }
            } finally {
                _backupCounting.value = false
            }
        }
    }

    fun setBackupEnabled(enabled: Boolean) {
        if (!enabled) stopBackup()
        val updated = _backupSettings.value.copy(enabled = enabled)
        _backupSettings.value = updated
        backupStore.save(updated)
        if (enabled && updated.hasAnySource()) {
            BackupScheduler.schedule(getApplication(), updated.wifiOnly)
        } else {
            BackupScheduler.cancel(getApplication())
        }
    }

    fun setBackupWifiOnly(wifiOnly: Boolean) {
        val updated = _backupSettings.value.copy(wifiOnly = wifiOnly)
        _backupSettings.value = updated
        backupStore.save(updated)
        if (updated.enabled && updated.hasAnySource()) {
            BackupScheduler.schedule(getApplication(), wifiOnly)
        }
    }

    fun runBackupNow() {
        if (_backupRunning.value) return
        UploadQueue.backupActive.value = true
        UploadQueue.startService(getApplication())
        _backupRunning.value = true
        _backupStopping.value = false
        viewModelScope.launch {
            try {
                val result = BackupEngine.run(
                    getApplication(),
                    onProgress = { progress ->
                        if (!_backupStopping.value) _backupProgress.value = progress
                    },
                    onPending = { pending ->
                        // Live pending count, decreasing as files finish.
                        _backupCounts.value = _backupCounts.value?.copy(pending = pending)
                    },
                )
                _backupSettings.value = backupStore.load()
                _localMessage.value = result.message
                // Reload folders: backup may have created "Auto Backup"
                // in its target channel (which may not be the active one).
                folderBinding?.let { (accountId, chatId) ->
                    val loaded = folderStore.load(accountId, chatId)
                    val pruned = mergeDuplicateAutoBackupFolders(loaded)
                    _folderState.value = pruned
                    if (pruned != loaded) persistFolderState()
                }
                client.refreshDriveFiles()
                refreshChannelStats()
            } finally {
                UploadQueue.backupActive.value = false
                _backupRunning.value = false
                _backupStopping.value = false
                _backupProgress.value = null
                val chatId = (client.storageSetup.value as?
                    com.rafi.teledrivenext.core.telegram.StorageSetupState.Ready)?.chatId
                refreshBackupCounts(chatId)
            }
        }
    }

    /**
     * Queues picked files into the persistent background upload queue
     * (0.9.3): a foreground service uploads them one by one, continuing
     * with the screen off / app in background, with pause/resume.
     */
    fun uploadPickedFiles(uris: List<Uri>, folderId: String? = null) {
        if (uris.isEmpty()) return
        val added = UploadQueue.enqueue(getApplication(), uris, folderId)
        _localMessage.value = when {
            added == 0 -> "Those files are already in the upload queue."
            UploadQueue.paused.value ->
                "$added file(s) queued. Uploads are paused — resume in Transfers."
            else -> "$added file(s) queued for upload. " +
                "Uploads continue in the background; see the notification."
        }
    }

    /**
     * Uploads a staging file, encrypting first when the vault is enabled.
     * Encrypted uploads use a random .tgenc name and a generic caption, so
     * Telegram never sees the original filename. Returns messageId or null.
     */
    private suspend fun uploadPossiblyEncrypted(
        file: File, displayName: String, mimeType: String,
    ): Long? {
        when (activeUploadDecision()) {
            UploadEncryptionDecision.Plain ->
                return client.uploadDocumentAwait(
                    file.absolutePath, displayName, file.length())
            UploadEncryptionDecision.BlockedNeedsVault -> {
                _localMessage.value =
                    "This channel is encrypted-only and encryption is not set " +
                        "up. $displayName was NOT uploaded."
                return null
            }
            UploadEncryptionDecision.Encrypt -> Unit
        }
        val master = vaultStore.masterKey()
        if (master == null) {
            _localMessage.value =
                "Encryption is required here but the vault key is missing on " +
                    "this phone. $displayName was NOT uploaded. Restore the " +
                    "vault in Settings > Encryption."
            return null
        }
        val app = getApplication<Application>()
        val encDir = File(app.cacheDir, "encrypting/${UUID.randomUUID()}").apply { mkdirs() }
        val uploadName = VaultCrypto.encryptedUploadName()
        val encFile = File(encDir, uploadName)
        try {
            _localMessage.value = "Encrypting $displayName…"
            val meta = VaultCrypto.FileMetadata(displayName, mimeType, file.length())
            val encryptedOk = withContext(Dispatchers.IO) {
                runCatching {
                    file.inputStream().use { input ->
                        encFile.outputStream().use { output ->
                            VaultCrypto.encryptStream(input, output, master, meta)
                        }
                    }
                }.isSuccess
            }
            if (!encryptedOk || encFile.length() == 0L) {
                _localMessage.value =
                    "Encryption failed for $displayName. It was NOT uploaded."
                return null
            }
            if (encFile.length() > MAX_UPLOAD_BYTES) {
                _localMessage.value =
                    "$displayName is too large after encryption (2 GB limit). Not uploaded."
                return null
            }
            _localMessage.value = null
            val messageId = client.uploadDocumentAwait(
                encFile.absolutePath, uploadName, encFile.length(),
                caption = "TG Drive encrypted file",
            )
            if (messageId != null) {
                vaultStore.cacheMetadata(
                    activeChannel()?.chatId ?: 0L, messageId, meta)
                refreshEncryptionState()
            }
            return messageId
        } finally {
            master.fill(0)
            encDir.deleteRecursively()
        }
    }

    private data class PickedFile(val file: File?, val displayName: String, val sizeBytes: Long)

    private fun copyToCache(app: Application, uri: Uri): PickedFile? {
        val resolver = app.contentResolver
        var displayName = "file"
        var declaredSize = -1L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    declaredSize = cursor.getLong(sizeIndex)
                }
            }
        }
        if (declaredSize > MAX_UPLOAD_BYTES) {
            return PickedFile(file = null, displayName = displayName, sizeBytes = declaredSize)
        }
        val dir = File(app.cacheDir, "uploads/${UUID.randomUUID()}").apply { mkdirs() }
        val target = File(dir, sanitizeFileName(displayName))
        val input = resolver.openInputStream(uri) ?: return null
        input.use { stream ->
            target.outputStream().use { output -> stream.copyTo(output) }
        }
        return PickedFile(file = target, displayName = displayName, sizeBytes = target.length())
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[\\/:*?\"<>|]"), "_").ifBlank { "file" }
}
