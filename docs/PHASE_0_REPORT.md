# TeleDrive Next — Phase 0 Report

Date: 2026-12-14
Status: Research and environment check completed; toolchain installation awaiting approval

## Executive conclusion

TeleDrive Next is technically feasible as a native Android TDLib client, but it is a multi-phase product, not a single code-generation task. The highest-risk areas are not the Compose screens. They are:

1. Reproducible TDLib Android builds and ABI packaging
2. Recoverable, synchronized virtual-folder metadata
3. Transfer recovery after process death and network loss
4. Client-side encryption key recovery
5. Honest sharing semantics for files stored in a private channel
6. Android background-execution limits
7. Telegram API policy and account-safety compliance

No existing TeleDrive project was found in the workspace. No APK has been built or tested yet.

## What has been verified from primary documentation

### TDLib is the correct integration layer

Telegram describes TDLib as a fully functional, cross-platform Telegram client library. It supports Android and provides Java/JNI bindings. Its API is asynchronous and authorization is driven by authorization-state updates.

Sources:

- https://core.telegram.org/tdlib
- https://core.telegram.org/tdlib/getting-started#tdlib-glossary

### The app needs its own Telegram API credentials

TDLib initialization requires an `api_id` and `api_hash` obtained from `https://my.telegram.org`. Telegram's API terms also require each application to obtain its own `api_id`.

Sources:

- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1set_tdlib_parameters.html
- https://core.telegram.org/api/terms

Implications:

- Rafi, as the app owner, should create the Telegram application credentials.
- Credentials must not be sent in ordinary chat or committed to Git.
- An `api_hash` embedded in an APK is extractable. Obfuscation may slow extraction but is not a security boundary.
- The app must prominently disclose that it uses the Telegram API.
- The app title must not include the word “Telegram”; “TeleDrive Next” does not.
- The official Telegram logo must not be used.

### Required authentication states exist

TDLib exposes phone-number, code, two-step-password, and QR/other-device confirmation states. In particular:

- `authorizationStateWaitPassword` leads to `checkAuthenticationPassword`.
- `authorizationStateWaitOtherDeviceConfirmation` provides a rotating `tg://` link for QR confirmation.

Sources:

- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1authorization_state_wait_password.html
- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1authorization_state_wait_other_device_confirmation.html

QR login is practical when another logged-in Telegram device can scan the code. Phone + OTP remains the primary flow on the user's only phone.

### A dedicated private channel can be created through TDLib

`createNewSupergroupChat` can create a channel when `is_channel` is true. TeleDrive must create it without a public username, verify ownership/admin rights, and persist its chat and supergroup identifiers.

Source:

- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1create_new_supergroup_chat.html

Channel discovery after reinstall cannot rely only on the title. The design uses a non-sensitive TeleDrive marker plus an encrypted metadata manifest. If multiple candidate channels exist, the user must choose; the app must never silently merge or delete candidates.

### Download pause exists; upload pause must not be promised yet

TDLib provides `toggleDownloadIsPaused` for downloads in its download list. It also provides preliminary upload and cancellation operations. That does not by itself prove a safe, user-visible pause/resume semantic for every upload state.

Source:

- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1toggle_download_is_paused.html

Product rule:

- Downloads may expose pause/resume after integration tests prove the behavior.
- Uploads initially expose cancel and retry. A pause control is added only if interruption/restart tests prove that partial state is retained safely.

### File-size limits are per file and account-dependent

Current secondary reporting of Telegram's FAQ consistently states 2 GB per file for standard accounts and 4 GB for Premium accounts. The app must still treat limits as server-controlled, handle Telegram's actual error response, and avoid promising a permanent quota.

Reference checked during Phase 0:

- https://telegramchannels.io/articles/telegram-file-size-limit

Version 1 decision:

- Reject a single file above the account's currently supported limit with a clear explanation.
- Do not silently split files in v1. Chunked multi-part storage is a later, separately tested feature because it complicates encryption, integrity, resume, deletion, and sharing.

### Android background transfers are constrained

For apps targeting Android 15 or higher, `dataSync` foreground services are limited to six hours in a 24-hour period while the app is in the background, after which `Service.onTimeout()` must stop the service promptly.

Source:

- https://developer.android.com/develop/background-work/services/fgs/timeout

Design consequence:

- WorkManager owns deferrable backup and retry scheduling.
- A typed foreground service is reserved for user-visible, user-started long transfers.
- Transfer state is persisted in Room so timeout, process death, or reboot becomes a resumable/retryable state rather than data loss.

## Critical product decisions

### 1. Metadata must be recoverable, not only local

Room alone is insufficient. If the phone is lost or the app is reinstalled, Telegram messages remain but virtual folders, names, trash state, favorites, versions, and encryption metadata would be lost.

Required design:

- Every file and folder has a stable UUID.
- Local Room state is a materialized view.
- Mutations are recorded in an append-only metadata journal.
- Periodic encrypted snapshots and journal segments are stored as documents in the private storage channel.
- Each record contains schema version, device ID, logical clock, entity ID, operation, and integrity hash.
- Restore replays the newest valid snapshot plus later journal records.
- Conflicts use deterministic rules and preserve losing versions where data loss is possible.

### 2. Encryption needs envelope keys and proven recovery

Planned design:

- Random data-encryption key per file version.
- Streaming authenticated encryption in bounded chunks; never load a whole large file into memory.
- Unique nonce material for every chunk.
- File keys wrapped by a vault master key.
- Vault master key wrapped separately by Android Keystore and by a recovery passphrase/key.
- Recovery setup requires the user to re-enter or verify the recovery material and complete a test decryption before encrypted backup can be enabled.
- Encryption keys are never uploaded beside the encrypted file in usable form.

The exact KDF and chunk format require a focused security design review before implementation. AES-256-GCM is the baseline cipher, but nonce construction and chunk authentication must be specified precisely.

### 3. Private-channel sharing has real limits

A message in a private channel is not a public download link. TeleDrive must distinguish:

- Forward/copy a file to another Telegram chat
- Export/download and use the Android Sharesheet
- Invite someone to a channel, which would expose more than one file and is not the default
- A future TeleDrive-managed link, which would require a backend or another explicitly designed access mechanism

Expiration and revocation must not be claimed for ordinary Telegram message links. A managed-link backend is out of scope for the first local-first release unless Rafi explicitly chooses to add server infrastructure.

### 4. Account switching means isolated TDLib state

Each Telegram account needs separate:

- TDLib database and files directories
- Database encryption key
- Room metadata database or strict account partitioning
- Transfer queue
- Storage-channel binding
- Backup configuration

Version 1 should run one active TDLib client at a time and switch by cleanly closing one client and opening another. Simultaneous multi-account sync is deferred.

### 5. Build TDLib from pinned official source

Do not depend on an unknown prebuilt AAR for a security-sensitive client.

Required approach:

- Pin an official `tdlib/td` commit.
- Build native libraries in CI for the supported ABIs.
- Record compiler, NDK, OpenSSL, and TDLib versions.
- Publish checksums for generated artifacts.
- Start with `arm64-v8a`, `armeabi-v7a`, and `x86_64`; decide on 32-bit x86 based on APK size and device support.
- Verify 16 KB page-size compatibility for current Android devices.

## Environment status

Checked on 2026-12-14 with Rafi's approval:

- Linux x86_64, 4 CPU cores
- 7.8 GiB total RAM; limited available RAM during the check
- About 149 GiB free disk space
- Git, CMake, and Clang are available
- Java/JDK, Gradle, Kotlin, Android SDK, `adb`, emulator, and Ninja are missing

The selected toolchain and installation plan are recorded in `docs/TOOLCHAIN.md`. Downloads and installation require a separate Caution-level approval explanation.

## Decisions made by Rafi

On 2026-12-14, Rafi approved these defaults:

1. Personal use first, with a public-release-ready structure.
2. Private source repository.
3. Provisional package name: `com.rafi.teledrivenext`.
4. Dedicated Telegram test account for early testing.
5. Rafi will create the Telegram `api_id`/`api_hash` as app owner when Phase 2 begins.

## Recommended next milestone

Phase 0 completion, then Phase 1 foundation:

1. Check the build environment.
2. Pin compatible Android, Kotlin, Compose, Gradle, and TDLib versions.
3. Create the Gradle multi-module skeleton.
4. Add the Midnight Navy design system and navigation shell with honest empty states.
5. Add Room/DataStore foundations and unit-test infrastructure.
6. Compile and run the first tests before implementing authentication.
