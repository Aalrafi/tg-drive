# TG Drive platform prep — web / iPhone / Mac

Date: 2026-12-28
Status: shared model extracted; native ports not started

Owner asked for platform prep with plan and code where possible. This
step does **not** ship a web, iPhone, or Mac app. It extracts the
Android-free drive rules so those clients can reuse the same restore,
listing, folder, and date-label behaviour later.

## What exists now

- Android app (`:app`) with Compose UI, WorkManager backup, app lock
- TDLib 1.8.72 Android JNI (`:core:telegram`)
- Shared JVM model (`:core:model`): `DriveFile`, channel titles,
  existing-user restore decisions, listing merge/incremental patches,
  folder codec, search/sort, taken-date labels

`:core:model` has no Android, Compose, or TDLib types. Unit tests run
on the JVM.

## Frozen rules every future client must keep

- User brings their own `api_id` / `api_hash`
- Files stay in the user's private Telegram channel
- Existing channel titles: `TeleDrive Next Storage`, `TG Drive Storage`,
  `TG Drive Storage - …`
- One matching channel with files binds automatically; several ask
- Never delete, move, or re-upload existing files to "migrate"
- English only
- No fake quota, Shared placeholder, or Trash placeholder
- Current Android nav labels stay Home / Cloud drive / Media / Menu
  unless the owner approves a rename

## Shared contract

A future client needs:

1. Telegram auth with the user's API credentials
2. Channel discovery using `isStorageChannelTitle` +
   `decideExistingUserRestore`
3. Full history listing on login/restore (`GetChatHistory` paging +
   search filters), then incremental upsert/remove/caption patches
4. Original-quality upload/download, 2 GB cap
5. Caption date labels (`fileDateLabel` / relabel rules)
6. Local folder/star metadata until a channel journal exists

## Web

Plan:

- Browser client using TDLib WASM or a small local helper process
- Reuse `:core:model` via Kotlin/JS or by porting the same functions
- Same login: api_id, api_hash, phone, code, optional 2FA
- Same restore: find the existing private channel and list files
- Downloads go to the browser download folder; no Android MediaStore

Not in this PR: web UI, WASM TDLib build, hosting.

## iPhone

Plan:

- Native iOS app with TDLib iOS build
- Same restore and listing contract as Android
- Files app / Photos export instead of `Download/TG Drive`
- Face ID first, PIN behind a secondary action, matching the Android
  fingerprint-first lock
- No Bengali language option

Not in this PR: Xcode project, iOS TDLib binaries, App Store packaging.

## Mac

Plan:

- Mac app can share the iOS TDLib/storage layer or use TDLib macOS
- Wide layout already has an Android tablet breakpoint; Mac should keep
  Home / Cloud drive / Media / Menu
- Same channel restore so a Mac login shows the existing Android files

Not in this PR: Mac target, notarization, desktop installer.

## Suggested order after Android is stable

1. Keep `:core:model` as the source of restore/list/label rules
2. iPhone read-only restore + list + download
3. Mac read-only restore + list + download
4. Web read-only restore + list + download
5. Upload/backup only after read-only restore is proven on that platform

## Verification for this prep step

- `./gradlew :core:model:test`
- `./gradlew :app:testDebugUnitTest :core:telegram:testDebugUnitTest`
- `./gradlew :app:assembleDebug`
