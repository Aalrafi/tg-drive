# TeleDrive Next — Target Architecture

Status: Proposed Phase 0 architecture; not yet implemented

## Architectural goals

- Keep Telegram types out of UI and domain layers.
- Make every transfer and metadata mutation recoverable.
- Treat Room as a local materialized view, not the only source of truth.
- Keep encryption keys separated from encrypted content.
- Prefer fewer, meaningful modules over a large number of empty modules.

## Proposed module graph

```text
app
├── core:common
├── core:designsystem
├── core:database
├── core:datastore
├── core:security
├── core:telegram
├── core:transfer
├── core:notifications
├── domain
├── data
└── feature:*
    ├── authentication
    ├── home
    ├── files
    ├── transfers
    ├── shared
    ├── backup
    ├── search
    ├── trash
    ├── storage
    ├── account
    └── settings
```

Dependency rules:

- `feature:*` depends on `domain`, `core:designsystem`, and narrowly scoped core APIs.
- `domain` contains models, repository interfaces, and use cases; it does not depend on Android, Room, Compose, or TDLib.
- `data` implements domain repositories using local and Telegram data sources.
- `core:telegram` is the only module allowed to expose or translate TDLib objects.
- `app` owns dependency-injection composition and navigation assembly.

Additional modules should be created only when code exists to justify them.

## Core domain model

### DriveFile

- `id: UUID`
- `accountId`
- `parentFolderId`
- `displayName`
- `mimeType`
- `sizeBytes`
- `createdAt`, `modifiedAt`, `uploadedAt`
- `favorite`
- `trashedAt`
- `currentVersionId`
- `contentSha256`
- `encryptionState`

### FileVersion

- `id: UUID`
- `fileId`
- `versionNumber`
- `sizeBytes`
- `plaintextSha256`
- `storedSha256`
- `telegramChatId`
- `telegramMessageId`
- `telegramRemoteFileId`
- `encryptionKeyVersion`
- `wrappedDataKeyReference`
- `createdAt`
- `state`: pending, uploading, available, failed, deleted

### DriveFolder

- `id: UUID`
- `accountId`
- `parentFolderId`
- `name`
- `color`
- `icon`
- `createdAt`, `modifiedAt`
- `trashedAt`

### Transfer

- `id: UUID`
- `accountId`
- `fileVersionId`
- `direction`: upload or download
- `state`: queued, running, paused, waitingForNetwork, failed, cancelled, completed
- `bytesTransferred`, `totalBytes`
- `attemptCount`
- `lastErrorCode`
- `networkPolicy`
- `createdAt`, `updatedAt`

### MetadataRecord

- `recordId: UUID`
- `accountId`
- `deviceId`
- `logicalClock`
- `schemaVersion`
- `entityType`, `entityId`
- `operation`
- `encryptedPayload`
- `previousRecordHash`
- `recordHash`

## Storage-channel layout

The private channel contains:

1. File-version documents
2. Encrypted metadata snapshots
3. Encrypted metadata journal segments
4. A small non-sensitive discovery marker

Captions must contain no filename, folder name, or other sensitive metadata. A caption may contain an opaque TeleDrive schema marker and version UUID if needed for reconciliation.

The channel must have:

- No public username
- No auto-delete timer
- No unnecessary members
- Protected-content settings reviewed for actual effect before use
- Ownership/admin state verified before upload

## Synchronization and recovery

Local mutations follow this order:

1. Validate the operation.
2. Write the local entity change and an outbox metadata record in one Room transaction.
3. Upload the metadata record or batched journal segment.
4. Mark the outbox record acknowledged only after Telegram confirms the message.
5. Periodically create an encrypted snapshot and verify it can be parsed.

Restore follows this order:

1. Authenticate.
2. Locate candidate storage channels.
3. Let the user confirm the correct candidate if ambiguity exists.
4. Download and decrypt the newest valid snapshot.
5. Replay later journal records in deterministic order.
6. Reconcile Telegram messages that have no metadata record as recoverable orphan candidates.
7. Never delete orphans automatically.

## Transfer engine

- Persist the queue before starting work.
- Limit concurrency by direction and network type.
- Use TDLib file updates for progress; smooth speed/ETA calculations in the data layer.
- Verify final size and SHA-256 before marking completion.
- Treat Telegram message confirmation as the upload commit point.
- Download to a temporary location, verify, then atomically move/export.
- Preserve enough state to retry after process death.
- Classify errors as retryable, user-action-required, quota/limit, authentication, or permanent.

## Encryption design requirements

- Envelope encryption with a random key per file version
- Streaming chunk encryption for large files
- Authenticated metadata for chunk order, final-chunk status, file version, and plaintext length
- Unique nonce material per chunk
- Key versioning and rotation by rewrapping file keys where possible
- Android Keystore wrapping for device-local access
- Independent recovery wrapping using a user-held recovery key/passphrase
- Test decryption before encrypted backup is enabled
- Secure deletion of temporary plaintext where Android storage semantics permit

No encrypted-backup UI is enabled until recovery tests pass, including wrong-key and reinstall/restore scenarios.

## Backup engine

- Storage Access Framework for user-selected directories
- MediaStore only for media categories the user explicitly enables
- Persist URI grants and handle revoked access
- Detect duplicates using size plus content hash; filename alone is never sufficient
- WorkManager constraints for network, charging, and battery
- Incremental scan state with explicit handling for renamed, modified, and deleted source files
- Backup deletion policy separate from local deletion; never mirror-delete cloud files by default

## UI architecture

- Single-activity Compose application
- Material 3 with a custom Midnight Navy design system
- Bottom navigation: Home, Files, Transfers, Shared, Settings
- State hoisting and unidirectional data flow
- Paging/lazy collections for large file sets
- Accessible touch targets, content descriptions, font scaling, and reduced-motion behavior
- Honest empty, offline, permission, and error states

## Testing strategy

- Domain unit tests for folder rules, trash, versions, duplicate detection, and conflict resolution
- Repository tests with fake Telegram and local data sources
- Room migration and transaction tests
- Encryption format and recovery tests
- Transfer state-machine tests
- Compose UI tests for critical flows
- TDLib integration tests against Telegram's test environment where supported
- Dedicated-account manual tests for authentication, channel creation, upload, download, interruption, and restore

## Release gates

A phase is complete only when:

- The project compiles.
- Relevant tests pass.
- Error and empty states are implemented.
- Known limitations are documented.
- No production path depends on fake data.
- The phase report lists files changed and verification performed.
