# Phase 3 Report — First usable storage slice (0.3.0)

Date: 2026-12-14

## Implemented (real, no fake data)

- **Single TDLib client**: storage lives in the same `TelegramAuthClient` instance
  created once by `TelegramClientProvider`. No second `Client.create`, so the
  `td.binlog` double-start bug cannot return through storage. TDLib types stay
  inside `:core:telegram`; UI uses app-owned models (`DriveFile`,
  `StorageSetupState`, `TransferProgress`, … in `TelegramStorage.kt`).
- **Storage channel setup** after sign-in:
  - Searches known chats (`LoadChats` + `SearchChats`) for a private channel
    titled exactly `TeleDrive Next Storage` (channel type + no public username,
    verified via `GetChat`/`GetSupergroup`).
  - One candidate → offer "Use this channel". Multiple → user chooses; nothing
    is merged or deleted. None → offer create, behind an in-app Caution
    confirmation (adds a private channel to the Telegram account, no public
    link, nobody added, deletable later; deleting it deletes stored files).
  - Creation via `CreateNewSupergroupChat(isChannel = true)`.
  - Chosen chatId persisted in app-private prefs, bound to the Telegram
    account id that chose it. Limitation: local binding only — a different
    account signing in on this device ignores the stored channel and setup
    runs again. True multi-account isolation is a later phase.
- **File list**: `GetChatHistory` first 100 messages, document messages only,
  showing name, size, date, mime type, downloaded marker. Honest empty state.
  Refresh button; list also refreshes on new/delete/send updates.
- **Upload**: system document picker (`OpenMultipleDocuments`), stream copied to
  app cache with original display name, sent as `InputMessageDocument`.
  Caption is the constant `TeleDrive Next file` — never contains the filename
  or other metadata. Progress from `UpdateFile` (uploaded bytes); completion /
  failure from `UpdateMessageSendSucceeded` / `UpdateMessageSendFailed`.
  Files over 2 GB are rejected with a clear message before upload.
- **Download/open**: tap Open → `DownloadFile` with progress from `UpdateFile`,
  then opens through a `FileProvider` intent with read grant. Already-downloaded
  files open immediately. No-app-to-open is reported honestly.
- **Delete**: confirmation dialog, then `DeleteMessages(revoke = true)`, refresh.
- **Drive home UI** replaces the Phase 2 stop screen after sign-in: account
  header, storage status, Upload/Refresh, file list, sign out. Midnight Navy,
  medium typography kept.
- **Borrowed ideas (not code) from friend's TeleDrive fork**: text-size setting
  (Small/Medium/Large, persisted, scales typography) and English/বাংলা toggle
  for main drive strings (persisted). No code, assets, or credentials were
  copied from that GPL-3.0 repository.

## Verification

- `:core:telegram:testDebugUnitTest` — passed (new `TelegramStorageTest`:
  size formatting, caption safety, 2 GB limit, candidate selection).
- `:app:testDebugUnitTest` — passed (Phase 3 foundation assertions).
- `:app:assembleDebug` — BUILD SUCCESSFUL.
- APK: `releases/teledrive-next-0.3.0-debug.apk`, versionCode 5, versionName
  0.3.0, package `com.rafi.teledrivenext`, minSdk 26, targetSdk 37
  (aapt2 badging verified). Size ~95 MB.
- SHA-256: `ea97b09543d74b84f087c21a98831b391415ba224cee52dc6059089816dc6f45`
- Not yet verified on a real phone: channel search/create, upload, download,
  delete against Rafi's account. That is the next test step.

## Limitations (honest)

- Document messages only; photos/videos sent as media (not documents) in the
  channel are not listed yet.
- First 100 history messages only; no pagination/load-more yet.
- 2 GB upload cap for everyone; Telegram Premium 4 GB is not detected yet.
- No folders, search, rename, trash/versions, sharing links yet.
- No client-side encryption yet — files are stored as normal Telegram
  documents in the private channel. Do not claim encrypted storage.
- No biometric/PIN lock, auto-backup, or image viewer yet (friend's fork has
  these; they are planned, not present).
- Uploads run while the app process is alive; no foreground service /
  WorkManager queue or pause/resume yet. Closing the app mid-upload can
  interrupt it; TDLib send state is reported on next launch via history.
- Bangla covers main drive strings only, not auth/setup dialogs.
- Account binding of the stored channel is local-only (see above).

## Next

1. Rafi tests 0.3.0 on phone: setup → create/use channel → upload small file →
   appears in list → open/download → delete.
2. Fix any real-account issues found.
3. Then: pagination, folders/metadata journal, transfer queue with foreground
   service, image preview, biometric lock, auto-backup, encryption design.

## 0.4.0 — Premium Drive UI, folders with covers, Videos, auto backup, storage overview

- Drive-style shell (layout inspiration only, no Google assets/branding): layered
  Midnight Navy gradients/glows, glass cards, top app bar with minimal cloud-peak
  logo + account avatar menu, rounded search filtering loaded files/folders,
  bottom navigation Home / Files / Transfers / Shared / Settings (all real),
  "+ New" FAB bottom sheet. Status-bar overlap fixed via Scaffold insets.
- Minimal logo: single cloud outline + small peak, one cyan-blue gradient;
  launcher icon, login and top bar consistent; smaller wordmark.
- Virtual folders: unlimited, create/rename/delete (files return to root,
  never deleted), breadcrumb/back, upload into current folder, move via
  overflow. Optional user-chosen cover picture per folder (sampled/compressed
  copy in app-private `folder_covers/`, change/remove in overflow; deleting a
  folder deletes only its local cover copy). Folder metadata is **local-only**
  in this slice, bound to account + storage chat; channel metadata
  sync/journal is next phase — no cross-device folder sync is claimed.
- Files: sort (name/date/size), persisted grid/list toggle, category chips
  All/Photos/Videos/Documents/Audio, Home category shortcuts, file-type icons,
  image + video thumbnails when downloaded (MediaMetadataRetriever frame),
  video duration/resolution when local metadata exists, overflow menu
  Open/Download/Share/Move/Remove download/Delete. Tap opens.
- Videos/photos upload as original documents — never transcoded/compressed;
  "Original quality" stated in UI; 2 GB per-file limit stated clearly.
- Transfers: live upload/download progress + in-memory recent history.
  Shared: honest not-built explanation, no fake links.
- Auto backup (real): SAF OpenDocumentTree with persisted URI permission,
  enable + Wi-Fi-only toggles, Run backup now, last run result/count.
  Recursive scan bounded to 500 files/run, persisted dedupe ledger
  (relative path + size + lastModified + SHA-256 for files ≤2 MB),
  new/changed files upload sequentially into virtual folder "Auto Backup".
  Periodic WorkManager 6h (work-runtime-ktx 2.12.0) with UNMETERED/CONNECTED
  constraint; worker reuses the single TDLib client, runs only when signed in
  + storage connected, otherwise records the skipped reason. SAF only, no
  broad storage permission. No client-side encryption yet — stated in UI.
- Storage overview: total files/size, category breakdown with bars,
  per-folder count/size sorted largest first (tap opens), root/unfiled,
  largest files. Totals cover loaded files (first 100) until pagination;
  labelled when truncated.
- Cache management: Settings shows app cache + downloaded size, Clear cache
  (upload staging/thumbnails only; never TDLib database/session/cloud files).
  Upload staging copies are deleted after each upload attempt. "Remove
  download" uses TDLib DeleteFile when the local copy can be deleted.
  Downloaded badge only when a local copy is present.
- Tests: search filter, sort, file-type classification, folder
  create/move/rename/delete-to-root + codec, backup dedupe + ledger codec.
  `:core:telegram:testDebugUnitTest`, `:app:testDebugUnitTest`,
  `:app:assembleDebug` passed. APK 0.4.0 (code 6), ~96 MB,
  SHA-256 `d6a077e7becc9630a5ecd26cefd7bf3b3b308cfd89ad11377dfae5a51bc9981f`.
- Limitations: documents only in channel listing (media messages not listed),
  first 100 messages/no pagination, 2 GB cap for all accounts, no
  encryption/biometric/trash/versions/sharing links yet, folder metadata
  local-only, transfers only while app process alive except periodic backup
  worker, Bangla covers main drive strings.

## 0.5.0 — Reference UI + Liquid Glass / Telegram language

- Following Rafi's reference image (`docs/design/drive-reference-2026-12-15.png`)
  mobile panel, blended with Apple Liquid Glass + Telegram UI: dark navy,
  translucent layered glass cards (gradient fills, specular top edge,
  bright-to-faint borders, soft shadows — layered brushes, no fake blur
  claim), rounded 24–32dp, floating glass bottom-nav pill
  (Home / Files / Transfers / Tools), floating circular gradient + FAB,
  search pill, clean Telegram-style list rows, avatar + overflow.
- Top: small filled-cloud logo (original, no Telegram paper-plane) +
  TeleDrive wordmark with "Next" pill, avatar right.
- Home: storage glass card with REAL used size + file/folder counts and a
  segmented category breakdown bar (Photos/Videos/Documents/Audio/Other).
  No invented 1 TB / 42% quota — Telegram has no fixed quota shown.
  Quick-action glass tiles Upload / New Folder / Videos / Backup (all real;
  no fake Scan), auto-backup strip, "My Drive" header with sort + grid/list
  toggles, category chips, folders, recent files.
- Colourful folder categories: General blue, Study purple, Movies red,
  Series green, Anime orange, Projects indigo — two-tone Canvas folder with
  category glyph, user picks colour/category in create/edit folder dialog,
  persisted in folder codec (pre-0.5.0 folders migrate to General); cover
  picture still overrides. Folder rows show item count + created date.
- Colourful file-type badge tiles by extension (PDF red, DOC blue, XLS
  green, PPT orange, MP4/MKV purple, JPG blue, MP3 purple, ZIP yellow,
  APK teal) with folded corner + label; downloaded image/video thumbnails
  still shown in list/grid.
- Tools tab: Storage overview, Auto backup, Shared (honest not-built),
  Trash (honest: delete is permanent after confirmation in this version,
  restorable trash planned), then Settings (text size, English/বাংলা,
  cache, account, sign out). Every tab/row is real.
- Original Canvas empty-state artwork: folder (Drive empty, with Upload
  button), cloud (Transfers), share folder, trash bin. No copied assets,
  no "end-to-end protection" claim (no E2E yet).
- All 0.4.0 features kept: auth, storage setup, folders+covers, Videos/
  Photos original quality, auto backup (SAF + WorkManager), storage
  overview, search/sort/grid, transfers, settings, cache management.
- Tests added: folder category persistence + legacy migration, storage
  breakdown fractions, file badge labels. `:core:telegram:testDebugUnitTest`,
  `:app:testDebugUnitTest`, `:app:assembleDebug` passed.
  APK 0.5.0 (code 7), ~96 MB,
  SHA-256 `ba7ef6dddbb5bdc2beccd2d88a24104bb21149b48217538977043c019b1eb94b`.
- Limitations unchanged: folder metadata local-only, first 100 files,
  2 GB/file cap, no encryption/biometric/restorable trash/sharing links yet,
  Bangla covers main drive strings, glass is layered brushes not backdrop blur.

## 0.6.0 — App lock (PIN + fingerprint)

- Settings (Tools tab) > App lock card: enable/disable, set/change
  4-6 digit PIN, fingerprint toggle, lock timeout
  (Immediately / 1 minute / 5 minutes), all persisted app-private.
- PIN stored only as random salt + PBKDF2-HMAC-SHA256 hash
  (120k iterations), constant-time verify; never plaintext.
  Disabling or changing the PIN requires the current PIN.
- Biometrics via androidx.biometric 1.1.0 (stable;
  biometric-ktx has no stable release), BIOMETRIC_STRONG,
  USE_BIOMETRIC permission, MainActivity is a FragmentActivity.
  Not-enrolled / no-hardware states are explained honestly and
  the PIN still works.
- Premium glass lock screen: logo, PIN dots, keypad, fingerprint
  button + auto-prompt, wrong-PIN shake, lockout after 5 failures
  (30s doubling to 5 min cap). No bypass.
- Locks on cold start and on return from background beyond the
  timeout (lifecycle observer). System UI launched by the app
  (file pickers, share/open choosers, biometric prompt) uses a
  grace window so it never triggers the lock on return.
- Forgot PIN: no in-app reset (anyone holding the phone could use
  it); honest recovery is clearing app data / reinstalling and
  signing in again — files stay safe in the private channel.
- Signing: same stable keystore as 0.5.1, so 0.6.0 installs over
  0.5.1 without uninstalling.
- Tests added: PIN hash/verify, salt uniqueness, PIN validation,
  lock-timeout decisions, lockout delay curve.

## 0.6.1 — Performance/stability fix (from Rafi's screen recording)

Root causes found:
- Settings crash: ToolsContent (verticalScroll) contained SettingsContent
  with fillMaxSize + its own verticalScroll — nested same-direction
  scrollables crash with infinite-height measurement. Settings is now a
  plain Column; Tools scrolls.
- "0 B / 0 files" after reinstall: storage discovery did one LoadChats(100)
  + local-only SearchChats on a fresh TDLib database, missing the existing
  channel and risking a duplicate empty one. Now: repeated LoadChats pages,
  local + SearchChatsOnServer merged, candidates sorted most-recently-active
  first with last-activity shown. GetChatHistory now pages (100 msgs/page,
  up to 10 pages) until 100 documents or history ends, so service messages
  cannot hide files. History errors surface with Retry instead of false-empty;
  storage card shows "Loading your files…" instead of false 0 B.
- Start ghosting/overlap: Ready(account=null) composed Drive before account
  load. Single root state machine now: splash (Starting / Ready-no-account)
  -> auth OR drive, never both.
- Jank: full-screen radial glow boxes removed; GlassCard uses static brushes
  + 2dp shadow (was per-card gradient allocations + 10dp shadow);
  transfer progress/history collection isolated so progress updates no longer
  recompose the whole Drive screen; Home lists/breakdown remembered;
  typography remembered; folder-cover decode downsampled to 512px (was
  full-size); single shared date formatter.
- Tests added: candidate id merge (local+server), candidate recency sort,
  history paging decision. Signing cert unchanged (3b59519a...), installs
  over 0.6.0. Not phone-verified yet.

## 0.6.2 — New Folder crash, permissions, crash capture, channel rediscovery

From Rafi's recording/screenshot: Home showed 0 files, + -> New folder
exited the app, app-lock fingerprint worked, Android showed no permissions.

- New Folder crash root cause: `FolderNameDialog` registered its cover-picture
  `rememberLauncherForActivityResult` inside a conditionally-composed dialog.
  First composition happens on tap, after the activity is RESUMED; late
  activity-result registration throws and kills the app. Fix: all launchers
  (upload, backup tree, folder cover, dialog cover, permissions) are now
  registered unconditionally at DriveScreen top level; the dialog receives
  cover state + callbacks. Sheet items also defer their action until after
  the bottom sheet dismisses (280 ms), so no dialog/picker opens in the same
  frame the sheet window closes. Audit: no other conditional launchers;
  AppLockUi/MainActivity have none; no nested-scroll pattern remains.
- Crash capture: `CrashCapture` uncaught-exception handler installed in
  MainActivity writes version/device/thread/stack trace to app-private
  `files/crash/last_crash.txt`, then chains to the previous handler.
  Settings shows "Last crash" with Copy/Share/Clear. Nothing is uploaded.
- Permissions: READ_MEDIA_IMAGES/VIDEO/AUDIO (API 33+),
  READ_EXTERNAL_STORAGE maxSdk 32, POST_NOTIFICATIONS (API 33+);
  USE_BIOMETRIC already present. Settings > Permissions lists each with
  Allowed/Not allowed, rationale, Allow / Allow all / Open app settings;
  statuses refresh after request and on resume. Notification permission is
  also requested when auto backup is enabled. Upload pickers and the SAF
  backup folder need no permission; media permission only enables future
  gallery/backup scanning. MANAGE_EXTERNAL_STORAGE is never requested.
- Storage 0 files: Settings > "Find storage channel again" re-runs local +
  server discovery and counts documents in each candidate's first history
  page ("N files" / "at least N files" / "0 files", last activity, Current
  badge); tapping "Use this channel" rebinds and reloads. If the bound
  channel loads 0 documents and another candidate has files, the app prompts
  once per channel to switch. Channels are never merged or deleted, and
  switching is never automatic.
- Tests added: permission sets per SDK, never-all-files-access, missing
  filter, crash report format, better-candidate switch decision.


## 0.7.0 — UI redesign per spec + Backup/ghost/0-files fixes

- Palette per spec: blue #2563EB, purple #5145CD, navy #0B1733, sidebar
  #111827, cyan #06B6D4, light workspace #F8FAFC, white cards. Themed
  `DriveColors` composition local (static brushes, performance-safe):
  mobile (<840dp) dark navy with compact header (logo, wordmark + gradient
  Next badge, bell->Transfers, refresh, avatar), search pill, real storage
  card, auto-backup strip, horizontal category shortcuts, recent files,
  floating New, fixed bottom nav Home/Files/Transfers/Tools.
- Wide (>=840dp, landscape/tablet): dark sidebar (Home, My Drive, Shared
  with me, Recent, Starred, Media, Transfers, Tools, Trash, real storage
  usage — no invented quota) + light workspace with page title, gradient
  New button, bell/refresh/avatar. Same content composables, light theme.
- Real Starred: star/unstar in file menu, amber star indicator, persisted
  in FolderState codec (`S` lines, legacy data migrates), local-only like
  folders. Recent = newest first; Media = photos+videos. All three also in
  mobile Tools. No mock data anywhere.
- Shared: two honest cards — external-app sharing (works today) vs managed
  share links (planned). Transfers: active % + Completed/Failed sections;
  cancel/retry honestly noted as unsupported. Empty artwork incl. new Sync
  variant; skeletons, confirmation dialogs, badges/folder categories kept.
- Urgent 0.6.2-video fixes: (1) Backup exit — BackupScreen converted from
  fillMaxSize+verticalScroll Column to LazyColumn (scrollable-in-column
  crash pattern); WorkManager schedule/cancel wrapped in runCatching so a
  WorkManager init failure can never kill the UI; audit: all launchers
  remain unconditional at DriveScreen top level, remaining verticalScroll
  uses are root/dialog/bounded screens with plain (non-scrollable) children.
  (2) Post-unlock ghost — while storage is NotChecked/Searching the Drive
  shows a full settling splash (logo + "Looking for your private storage
  channel…") and bottom nav/FAB stay hidden; single splash->lock->drive
  state machine, setup card only for NoneFound/NeedsChoice/Failed.
  (3) 0 files — prominent Home card "No files found in this storage
  channel" with "Find storage channel again" button whenever 0 files load;
  automatic better-channel prompt and Settings entry remain.
- Tests: starred toggle/codec/legacy, wide breakpoint, recent/starred/media
  helpers. `:core:telegram:testDebugUnitTest`, `:app:testDebugUnitTest`,
  `:app:assembleDebug` pass. APK 0.7.0 code 12, same stable signing cert
  3b59519a…, installs over 0.6.2. Not phone-verified.
- Limitations: stars/folders local-only; first 100 files; 2 GB/file; no
  encryption/restorable trash/managed links; app-lock settings card keeps
  its dark glass style in wide light workspace; Bangla covers main strings
  (new Recent/Starred/Media labels English); glass is layered brushes.

## 0.7.1 — TG Drive rename, appearance, structural scroll fix
- Sorry-note: Backup crash repeated in 0.7.0. Video shows Backup fully renders then exits ~1s later. Structural fix: DriveContent banners fixed, screen area now `Box(Modifier.weight(1f).fillMaxWidth())`; Home/Files tab area likewise bounded Column+Box(weight); FileListView/FilesContent lists use `Modifier.weight(1f)`; rediscovery dialog scroll height-bounded (420dp). Every scrollable audited (see report). CrashCapture verified installed before setContent; new one-time "crashed last time — Send report" dialog on next launch.
- Renamed app to **TG Drive** (label/wordmark/About/lock/backup copy). Package + signing key unchanged; storage channel title stays "TeleDrive Next Storage", "TG Drive Storage" accepted as candidate alias.
- Settings > Appearance: app colour presets (Blue/Purple/Cyan/Green/Orange/Pink/Red) + custom hex, accent app-wide with luminance-based on-accent contrast; font Default/Serif/Monospace/Handwriting (system fonts), persisted, combines with text size.
- Tests: core+app unit tests pass (new AppearanceTest). APK 0.7.1 code 13, SHA-256 08a53841e34fce347c7108abed3a8d640a15ecec6f9949b21c482f28762a34c6, cert 3b59519a… installs over 0.7.0. Not phone-verified; no emulator available.

## 0.7.2 — proven requestCode crash fix
- Proven root cause from Rafi's phone crash report (HONOR, SDK 36): `IllegalArgumentException: Can only use lower 16 bits for requestCode` at FragmentActivity.startActivityForResult via ActivityResultRegistry launch (DriveUi launchGuarded, Upload picker). MainActivity extended FragmentActivity only for androidx.biometric; ComponentActivity's registry generates >16-bit request codes that FragmentActivity rejects, so any picker/permission launch could crash.
- Fix: MainActivity back to ComponentActivity; biometric moved to framework `android.hardware.biometrics.BiometricPrompt` (API 28+, BIOMETRIC_STRONG on API 30+, BiometricManager availability API 29+, hardware-feature check API 28, honest PIN-only on API 26-27 with toggle disabled + explanation). androidx.biometric dependency removed (stable framework API preferred over 1.2.0-alpha05). App lock behavior preserved: auto-prompt, fingerprint button, PIN fallback, lockout, grace.
- launchGuarded wraps launch in runCatching and surfaces errors via in-app message at all 9 picker call sites + permission launcher; no launch failure can crash the app.
- Tests: :core:telegram:testDebugUnitTest and :app:testDebugUnitTest pass, :app:assembleDebug BUILD SUCCESSFUL. APK 0.7.2 code 14, label TG Drive, SHA-256 aaaa67d684778e31708fa332ae942200080f68fbfcc1e595a7e85092aa44643f, cert 3b59519a… installs over 0.7.1. Not phone-verified yet.

## 0.8.0 — client-side encryption + font fix

- Opt-in vault (Settings > Encryption): random 256-bit master key wrapped by
  Android Keystore (daily) and by a recovery passphrase (PBKDF2-HMAC-SHA256,
  210k iterations, random salt). Enable runs an encrypt/decrypt self-test and
  uploads a recovery blob (`tg-drive-vault.tgvault`, wrapped key only) to the
  private channel before turning on; any failure leaves encryption OFF.
- Per-file random DEK wrapped by master key in the header; streaming
  AES-256-GCM, 1 MiB chunks, nonce = base XOR chunk index, AAD binds header
  hash + index + final flag + length. Original name/mime/size live only in
  the encrypted metadata section; Telegram sees a random `.tgenc` name and a
  generic caption.
- Uploads (picker + auto backup) encrypt to cache staging when ON and never
  silently fall back to plaintext. Download/open/share decrypts with full
  GCM verification; tamper/wrong key = clear error, partial plaintext deleted.
- Reinstall recovery: restore vault from the channel blob with the passphrase;
  "Recover encrypted file names" downloads each file in full (TDLib has no
  partial-header fetch here) and reads only the header. Forgotten passphrase
  = encrypted files unrecoverable, no reset. Telegram still sees sizes/timing.
  App lock is not encryption. Existing plain files stay plain.
- Font fix: chosen family now applies to all 15 Material typography styles
  AND LocalTextStyle, so plain Text() without a style follows it too (root
  cause of "font choice not working"). Font chips preview their own family;
  colour/font rows scroll horizontally (red circle was clipped).

## 0.8.1 — font choice removed + phone Videos/Photos gallery

- Font picker deleted from Settings > Appearance at Rafi's request
  ("previous font was better and font system not working"). Typography is
  system default family on all 15 styles + LocalTextStyle; text-size and
  app-colour settings kept. Persisted legacy "accent|fontName" values
  decode with the font part ignored and are rewritten accent-only.
- Videos now opens the phone gallery: Home quick action, Home
  Videos/Photos category chips, and + New "Phone videos/photos" list ALL
  MediaStore videos/photos on the phone (newest first), instead of the
  system picker. Cloud videos/photos remain reachable via Files category
  chips (with a "Phone videos ›" entry) and Tools > Media; the gallery
  header has a "Cloud videos ›" link back.
- Gallery: 3-column grid, thumbnails (ContentResolver.loadThumbnail
  API 29+, sampled decode for photos below, placeholder icon for pre-29
  videos), duration badge, name/size/date, search by name, tap to select
  (check badge), ▶ preview in the system player/viewer, Select all/None,
  selection bar with count + total size, Upload selected at original
  quality through the existing upload path (encryption setting applies,
  progress in Transfers, current folder honoured).
- Duplicate warning: selected items whose name+size match a cloud file
  trigger a dialog (Upload anyway / Skip duplicates / Cancel) — heuristic
  only, never blocks.
- Permission states: rationale card with Allow (READ_MEDIA_VIDEO /
  READ_MEDIA_IMAGES on API 33+, READ_EXTERNAL_STORAGE below) and Open
  app settings; Android 14+ partial access honoured (shows selected
  media only). Loading and empty states explain MediaStore indexing
  limits (unindexed folders may need a media scan/restart).
- Tests: new PhoneMediaTest (selection, summary, search, duration,
  duplicate heuristic, permission per SDK, partial access); Appearance
  codec legacy migration; typography default-family. Core+app unit tests
  and assembleDebug pass. APK 0.8.1 code 16, SHA-256
  5dc869db9c04a880f089fb1fbe1fe34bb688b3f610db89336f272c8340bd82bd,
  cert 3b59519a… installs over 0.8.0. Not phone-verified.

## 0.9.0 — multiple storage channels (Normal + EncryptedOnly)

- Rafi's use case: Channel 1 normal for all his things, Channel 2
  encrypted-only for encrypted files.
- Channel registry (app-private, bound to account): chatId, Telegram
  title, local label, mode Normal|EncryptedOnly, addedAt; active channel
  and auto-backup target persisted. Pre-0.9.0 single bound channel
  migrates to Normal + active. Removing a channel only unbinds it; the
  Telegram channel/messages are never deleted or merged.
- Home storage card: channel switcher chips (lock badge for
  encrypted-only), active-channel totals plus all-channels total,
  plain-file warning inside an encrypted-only channel. Storage overview
  lists every channel with real listed totals and tap-to-switch; wide
  sidebar total spans all channels.
- Settings > Storage channels: switch, rename local label, change mode
  (warning dialogs), set backup target, remove (confirmation), create new
  private channel "TG Drive Storage - <name>" with mode choice and
  Caution confirmation, add existing private channel from discovery
  (already-registered excluded, document counts shown, mode + label).
- Per-channel state: file list reloads on switch; folders/stars keyed by
  account+chatId; encrypted-name metadata cache keyed chatId:messageId
  (legacy messageId entries fall back); backup dedupe ledger per target
  channel. Uploads (picker, phone gallery, + New) go to the active
  channel + current folder.
- EncryptedOnly enforcement: uploads always encrypt (even when the
  global toggle is off); without a configured vault they are blocked
  with a setup prompt, never plain fallback. Normal channels follow the
  global toggle. Auto backup uploads directly to its target channel
  without switching the browsed channel, with the same enforcement.
- Vault recovery blob is uploaded to every EncryptedOnly channel plus
  the active channel on enable/re-enable/change-passphrase (old blobs
  deleted), ensured when an encrypted channel is added/created/mode-
  changed, and recovery searches all registered channels.
- Discovery searches both title bases locally and on the server and
  accepts "TG Drive Storage - <name>" titles; rediscovery shows
  Registered/Normal/Encrypted-only/Active state and never auto-switches,
  merges, or deletes. The automatic better-channel prompt is suppressed
  when multiple channels are registered (an empty encrypted channel is
  intentional).
- Tests: StorageChannelsTest (registry codec/migration, switching,
  remove/backup fallback, mode enforcement, per-channel folder keying),
  core title-prefix + channel-stats tests.
- Verification: core+app unit tests and assembleDebug pass (only
  pre-existing deprecation/unused warnings). APK 0.9.0 code 17, ~96 MB,
  SHA-256 819ba9c1bcae29e3781f34cda1d51020b576fdca90d675e749cad225d76637d6,
  signing cert 3b59519a… (same stable key, installs over 0.8.1),
  aapt2 package com.rafi.teledrivenext / label TG Drive / targetSdk 37.
  Not phone-verified.

## 0.9.1 — simplification + lightweight (Rafi voice request)

- Encryption removed from UI: no Encryption card/toggle/passphrase flow;
  vault forced OFF at startup; every upload (picker, phone gallery,
  auto backup) is plain. Hidden decrypt-on-open kept: old `.tgenc`
  files still open when vault keys exist on the phone; no new encrypted
  uploads are possible.
- One channel only: channel switcher chips, Storage channels settings,
  create/add channel, mode picker and backup-target selector removed.
  0.9.0 registry migrates to a single Normal channel (Normal wins over
  an EncryptedOnly active channel); extra channels are unbound locally,
  Telegram channels/messages never deleted. Rediscovery still lets Rafi
  choose the one channel if files show 0. Totals = single channel.
- Folder design: folder icon redrawn symmetric (body 8%..92% of tile),
  category glyph white and centered in the front panel; fixed-size
  centered FolderTile (soft category tint + border, cover center-crop)
  in rows and Storage; grid cards taller cover area, larger centered
  icon, centered name/count.
- Lightweight: bounded LRU thumbnail cache (~24 MB by bytes),
  transfer-progress state throttled (~4/sec or 1% steps), shared date
  formatters (no per-row SimpleDateFormat), dead encryption/multi-
  channel UI code deleted (~900 lines from DriveUi), R8 minify +
  resource shrink on release (TDLib JNI kept), per-ABI splits with
  universal APK kept.
- Sizes: 0.9.0 universal debug 100,412,060 B → 0.9.1 universal debug
  100,266,119 B; 0.9.1 universal release 87,498,453 B; 0.9.1 arm64
  release 33,362,249 B (Rafi's phone ABI).
- Verification: `:core:telegram:testDebugUnitTest`,
  `:app:testDebugUnitTest` (StorageChannelsTest rewritten for single-
  plain-channel migration + always-plain uploads), `:app:assembleDebug`
  and `:app:assembleRelease` BUILD SUCCESSFUL. apksigner cert
  3b59519a… on debug + release (same stable key, installs over 0.9.0);
  aapt2 package com.rafi.teledrivenext, code 18, 0.9.1, minSdk 26,
  targetSdk 37. SHA-256 debug
  9421338f77d3b86b8a24f5522d49cdcb7ae7815de2f5d6da26f2cee2a37bb51b,
  arm64 release
  20d40bc248685f8860fcb33443cb6a63b4c82c75fefeb35b408f471f988f38e4.
  Not phone-verified; R8 release especially needs a phone test
  (login, upload, download, fingerprint) before trusting it daily.

## 0.9.2 — purple liquid glass (Design 2), clean Home

- UI only; all 0.9.1 systems unchanged (single plain channel, no
  encryption UI, phone gallery, backup, app lock, permissions, Share to
  other apps, honest Shared screen, simple name search — no filter/
  metadata clutter).
- Default accent is purple (#7C5CFF); Appearance presets/custom colour
  stay and re-tint glass cards, borders, background, bottom nav and FAB.
  Glass = static layered brushes + specular top highlight, no blur.
- Home: Cloud Storage card (real totals, no fake quota), quick actions
  Upload/Videos/Photos/Backup, category shortcuts, Folders + See all.
  No history/recent files on Home; Recent/Transfers keep history.
  Search results still list matching files/folders by name.
- Icon/logo centering audit: header logo + avatar, storage tile, quick
  action tiles, category chips, folder icon/tile/grid (name balanced
  against menu button), file badge icon+label centered, file/folder
  rows, bottom nav, FAB, +New sheet items, search icon, empty states,
  settings/sidebar rows — fixed badge vertical centering, sheet/search
  icon boxes, empty-state text, folder-grid name balance.
- Login: number-first. Saved credentials skip API setup entirely.
  First time still needs one-time api_id/api_hash (TDLib requirement),
  explained in Bangla + English as advanced setup. No credentials are
  embedded; true built-in number-only login would require Rafi to
  approve embedding his own api_id/api_hash, which anyone can extract
  from the APK (misuse / Telegram flood-block risk).
- Verification: core+app unit tests, assembleDebug, assembleRelease
  BUILD SUCCESSFUL; apksigner cert 3b59519a… debug+release; aapt2
  com.rafi.teledrivenext code 19, 0.9.2, minSdk 26, targetSdk 37,
  label TG Drive. SHA-256 debug
  c3e7c31e8f3d006f1f5285b0a5f4735a38e81ea3ee0de24c177d4b1d9798dfed,
  arm64 release
  bafd0a26515cad68208b8ab92c23df531f968400badbf31dbd9bd3f1d7aa00ad.
  Not phone-verified.

## 0.9.3 — background uploads, pause/resume, duplicate-card fix

Rafi phone-tested 0.9.2 (uploads work, 34 files / 2.3 GB) and reported:
leaving the app / screen off stops uploads; same video shown twice as
"Uploading 82%"; success banner stays until crossed. Requested:
background upload + notification, auto-dismiss banner, pause/resume.

- Root cause duplicate: the global TransferBanner rendered above every
  screen AND the Transfers screen rendered the same active transfer.
  Fix: banner hidden on Transfers; Transfers lists queue jobs deduped
  by stable job id; download card only when no upload job shows it.
- UploadQueue (drive/UploadQueue.kt): persistent queue (SharedPrefs
  codec; Uploading re-queues after process death), persistable URI
  permission taken where offered, already-queued URIs skipped, folder
  assignment on completion, progress mirrored from TDLib transfer flow.
- UploadService: foreground service, dataSync type (manifest +
  FOREGROUND_SERVICE / FOREGROUND_SERVICE_DATA_SYNC / WAKE_LOCK),
  startForeground with type on API 29+, partial wake lock only while a
  file is uploading, ongoing notification (file, %, waiting count,
  progress bar, Pause/Resume action, tap opens Transfers), completion
  summary notification. Notification permission requested when an
  upload starts; if denied, uploads still run but the notification may
  be hidden by Android.
- Pause semantics (honest): current file finishes, queue stops before
  the next file; no byte-level resume is faked. Cancel removes
  queued/failed jobs; failed jobs have Retry. Paused state persists.
- Auto backup: manual run and WorkManager worker hold the same FGS
  while running (background FGS start is best-effort; WorkManager
  still keeps the worker alive).
- Success/info banner auto-dismisses after 4 s; new notice resets the
  timer; X still works. Error banner stays until dismissed.
- Battery note: FGS + wake lock keep the CPU/network active while
  uploading by design; Android 15+ caps dataSync FGS at ~6 h/day.
- Verification: :app:testDebugUnitTest (new UploadQueueTest: dedupe,
  banner rule, codec round-trip/re-queue) + :core:telegram tests +
  assembleDebug + assembleRelease BUILD SUCCESSFUL. apksigner cert
  3b59519a… debug+release; aapt2 com.rafi.teledrivenext code 20,
  0.9.3, minSdk 26, targetSdk 37, label TG Drive. SHA-256 arm64
  release f8f08f904e43dbed13f3c003b459fe7ff4cc4710810a74f817a0a0d2830b7dbd,
  debug 556bbfe33d222ca6dbf9660443c4acd9fa5fc0e86d7406bb3af4ab9e4bb47029,
  universal release
  f82a8ae809a2fb2d9e9d5bf7d428f5c5d950083ce1077969081f132abe32d301.
  Not phone-verified yet.

## 0.9.4 — file listing bug (36 in Telegram, 2 in app)

Root cause (proven in code, matches screenshots): uploads were sent as
InputMessageDocument with content-type detection ENABLED
(InputDocument(..., disableContentTypeDetection=false)), so Telegram
reclassified .MOV/.mp4 uploads as MessageVideo. The history listing only
accepted MessageDocument, so reclassified videos vanished from the app
(2 remaining documents / 446.1 MB) while all 36 files stayed safe in the
channel. Earlier "34 files / 2.3 GB" was the optimistic/local document
state before server reclassification settled.

Fix:
- Listing maps ALL file-bearing content (Document, Video, Photo largest
  size, Audio, Animation, VoiceNote, VideoNote) via DriveFileMapping.kt,
  deduped by message id; folder assignment by message id unchanged.
- Paging: GetChatHistory 100/page until a short page, cap 50 pages /
  5000 files (was stop at 100 documents / 10 pages); loop guard on
  repeated last message id. Totals computed from the full list.
- Uploads now disableContentTypeDetection=true so new files stay
  documents with original names; old MessageVideo files list/download
  normally either way.
- Candidate channel document count counts all file types.
- Refresh requested while a load is in flight is queued, not dropped.
- Tests: DriveFileMappingTest (MessageVideo .MOV regression, document/
  photo/audio, text ignored, dedupe, paging beyond 100) + updated
  TelegramStorageTest paging expectations.
- Verification: :core:telegram:testDebugUnitTest + :app:testDebugUnitTest
  + assembleDebug + assembleRelease BUILD SUCCESSFUL; apksigner cert
  3b59519a… debug+release; aapt2 com.rafi.teledrivenext code 21, 0.9.4,
  minSdk 26, targetSdk 37, label TG Drive. SHA-256 arm64 release
  bdb574635928ba262635fff4c3bbd7e04b7eef2c86ebf879607b637f78b5f26a,
  debug 8da828f1d244716eafdb728b564dc92e91e1b40fbe8ac9fcf49038d195e2fe26,
  universal release
  2938ddfdbaa8b7d255ba8c69f51e30246564b74fcf34c036167345cfbd6e1f9a.
  Not phone-verified yet: Home should show ~36 files with total size
  matching the channel.


## 0.9.5 — deep listing fix (0.9.4 showed 1 file, channel 36+)

Root cause proven in code: `shouldFetchMoreHistory` required a full
100-message page to continue, but TDLib `GetChatHistory` returns a
TDLib-chosen count — for a channel never opened in the app it commonly
returns only the locally known last message. Short page was treated as
end-of-history, so listing stopped at 1 file (0.9.3: 2 documents).
No `OpenChat` was ever sent; no search fallback existed.

Fix: `OpenChat` before loading; history pages continue while they make
progress (oldest id decreases), retrying a no-progress page 3x at 800ms
while TDLib loads older history from server; then `SearchChatMessages`
(empty query) for Document/Video/Photo/Audio/Animation/VoiceNote/
VideoNote filters, paging via `nextFromMessageId`; merge deduped by
message id, newest first. Visible diagnostic in Storage overview and
Settings storage card: "Listing check: history X files (Y msgs, Z pages)
· search S · total T". New `ListingEngineTest` (short-page regression,
termination, merge, diagnostics).

Build: tests + debug + release BUILD SUCCESSFUL; arm64 release
33,378,245 B SHA-256
8e7c75cefb403f2cdde5c8070f2629ca95a62e2664b651fc86408b13fab9451f;
debug universal SHA-256
5def0242d0f0cb6ce32da47fc7a8936e48969a9ea8602dee36e1722e6289450e;
universal release SHA-256
96b39c738feec64cd8f971932a6d9ce9026ca3b4e6ad46df4761a25b01850055.
Signing cert 3b59519a… debug+release; aapt2 com.rafi.teledrivenext
code 22, 0.9.5, minSdk 26 targetSdk 37. Not phone-verified yet:
install over 0.9.4, pull refresh, wait, Home should show ~36 files;
screenshot Storage overview listing-check line either way.


## 0.9.6 — video/photo thumbnails (grid showed generic MP4 badge)

Root cause: previews were only extracted from already-downloaded local
files; cloud videos that were never downloaded had no image, so Rafi
could not tell videos apart. Fix: DriveFile mapping captures TDLib
thumbnail file id/local path/dimensions + minithumbnail bytes for
MessageVideo, MessageDocument, MessagePhoto (small ~320px variant, not
the full photo), MessageAnimation, MessageVideoNote and audio album
cover; non-decodable formats (MPEG4/TGS) skipped, encrypted .tgenc
never gets a thumbnail. UI: minithumbnail blur instantly, then the
small thumbnail file is downloaded at TDLib priority 1 (concurrency
capped at 4, visible lazy items only, stale waits cancelled), decoded
sampled, kept in the existing 24 MB byte-bounded LRU cache; grid cards
show a wide crop preview with play overlay, list/search/recent rows
show square previews; placeholder badge while loading or when Telegram
has no thumbnail. The full file is never downloaded for a preview.
New video/photo document uploads now attach a generated JPEG
thumbnail (max 320px, <200 KB, best-effort) because with content-type
detection off Telegram creates none for documents. First grid/list row
top clipping fixed with top content padding.

Tests: DriveFileMappingTest thumbnail extraction (video+mini, document/
animation not-yet-downloaded, photo small variant, MPEG4 skipped,
encrypted none). Verification: :core:telegram:testDebugUnitTest +
:app:testDebugUnitTest + assembleDebug + assembleRelease BUILD
SUCCESSFUL; apksigner cert 3b59519a… debug+release; aapt2
com.rafi.teledrivenext code 23, 0.9.6, minSdk 26, targetSdk 37.
SHA-256 arm64 release
43a8e81cae9918c2e3c0d4d7ed16e10c0d5c5d31bab2e1ef503c6def9fb055ce
(33,378,245 B), debug
6f84b571912e90ecbd03868510b9b4c4e94efb09f121951448860359c93ea7ca,
universal release
efc4dda3550711a958e13dbb1356f6ea8888142c87dfd6230b36919849c61cb8.
Not phone-verified yet. Honest limit: older document uploads that
Telegram stored without any thumbnail still show the badge until
downloaded once (then a local frame is used); new uploads carry a
thumbnail.

## 0.9.7 (2026-12-16) — FGS timeout crash fix, kill switch, Downloads, bulk/cleanup

Crash: ForegroundServiceDidNotStopInTimeException (dataSync UploadService,
2026-12-16 12:27, HONOR SDK 36). Root causes, proven in code: (1) no
Service.onTimeout handler — Android 15+ caps dataSync FGS at ~6 h/24 h in
background and kills the app if it does not stop within seconds of
onTimeout; (2) a paused/idle queue kept the FGS alive indefinitely
(refresh() treated queued-but-paused as active, pause()/cancel() started
the service unconditionally, START_STICKY could restart it), burning the
cap for nothing. Also the crash report said "0.9.2": CrashCapture was
installed with a hardcoded version string (and Settings About likewise);
both now use BuildConfig.VERSION_NAME.

Fix: onTimeout(startId) + onTimeout(startId, fgsType) persist the queue
as system-paused (in-flight file re-queued, honest restart from beginning;
a rare server-side duplicate is possible if the sent message completes),
release wake lock, post "Uploads paused by Android time limit — open TG
Drive to resume", stopForeground + stopSelf immediately. FGS now runs
only with real active work (shouldRunForeground), startService is guarded,
START_NOT_STICKY, wake lock in 1 h chunks. Auto-resume when the app comes
to foreground / on enqueue / Resume button; Transfers shows the
system-paused state. dataSync kept as the compliant type for
user-initiated uploads (mediaProcessing is for local transcoding and has
the same cap — not an escape).

Kill switch: Settings → Danger zone (bottom, red). Warning with exact
file count/total size, irreversible/no trash; requires app PIN set first,
then fingerprint or PIN, then typing DELETE exactly (KillSwitchGate,
unit-tested — final button needs both). Deletes ALL file messages in the
storage channel only (batch DeleteMessages revoke=true, re-list until
none, progress, partial-failure count + retry), plus downloaded phone
copies, folders/stars, queue, cache. Login/channel/app lock/settings
kept; other chats never touched.

Downloads: downloads export to visible Download/TG Drive (MediaStore
API 29+, no MANAGE_EXTERNAL_STORAGE; app external dir below), original
name with dedupe naming, then the TDLib cache copy is deleted — move, not
copy, no double storage. Persistent messageId→Uri mapping, existence
verified/pruned. Tools → Downloads lists phone copies (thumbnail, size,
date, open/share/delete-local-only), total phone storage + Clear
downloads/cache. Cloud cards/rows show "✓ On phone" badge. TDLib file
cache capped ~500 MB via OptimizeStorage scoped to the storage chat.
Existing cache-only downloads are not retro-indexed (honest limit); they
export on next open/download.

Drive ideas (docs/DRIVE_IDEAS.md): multi-select in Files (long-press,
count/size bar, bulk download/star/move/delete with confirm), Tools →
Cleanup (duplicate groups same name+size, keep newest/delete extras with
confirm; large files list). Rename skipped honestly: Telegram document
file names cannot be edited in place.

Verification: assembleDebug + assembleRelease BUILD SUCCESSFUL; aapt2
0.9.7 code 24; apksigner cert 3b59519a… debug+release. Gradle test
executor cannot start in this sandbox (loopback), so all 103 unit tests
(app + core, incl. new UploadQueue timeout/foreground rules,
KillSwitchGate, downloads codec/dedupe/badge, duplicates/large) were run
directly with JUnitCore on the compiled classes: OK (103 tests).
SHA-256 arm64 release
79850aa3c42f82fce7dbb3045dd52c0b685905cdd29f0fe2de37d082a659ecd8
(33,411,009 B), debug
86c99bd94a03c09ab65a39374d7ce19af995a8579b0e5e8c7f60c48cd6ffad41,
universal release
716383048803140aa9c02d03f7af47572d062afa0ba5f05b5b1783b1e4e62cef.
Not phone-verified yet.

## 0.9.8 (2026-12-16) — startup crash fix (0.9.7 splash -> home)

Root cause PROVEN in code: TelegramAuthViewModel init{} called
refreshDownloads(), but downloadedStore/_downloads (and kill-switch
progress) were declared AFTER the init block. Kotlin runs property
initializers and init blocks in declaration order, so init touched
uninitialized null backing fields -> NPE in a viewModelScope coroutine
on every launch, debug and release alike (Rafi confirmed debug too).
Fix: declarations moved before init.
Defensive hardening: TgDriveApplication installs CrashCapture earliest;
optional startup work (downloads indexing, cache cap, service resume)
guarded with runCatching and deferred ~1.5 s; no auto FGS restart after
system timeout (budget spent -> startForeground failure could kill app
at splash; Resume/enqueue are the restart points); startForeground
failure stops service + marks system-paused instead of app death;
ensureProcessing only with active work; corrupt queue/downloads codec
rows ignored; R8 keeps for Application/MainActivity/UploadService/
WorkManager workers.
Build: assembleDebug + assembleRelease BUILD SUCCESSFUL; aapt2 0.9.8
code 25. SHA-256 arm64 release
b275a6b0d797e37a7e741d1ea590717330cb415c813a079dfb8f48a138d32f9c
(33,411,025 B), debug
f40d4f8748480fbe6b1019fbabbbde2b82f1f91c96bdc387751b985fba5a67db,
universal release
28eb10bf274b5abfa4854390258f1ee0d1b45578cebc1a6f60e2b9fb67120af7.
Not phone-verified yet.

## 0.9.9 (2026-12-23) — auto backup sources (Drive/Files style)

Rafi: auto backup felt stuck in one folder (DCIM/PhotosEditor); Android
picker blocks root folder ("Can't use this folder"). Auto backup screen now
has in-app categories with real counts+sizes and toggles: Gallery photos,
Gallery videos, Screenshots (MediaStore bucket/relative-path), Downloads,
Documents (MediaStore; Android 13+ returns only what it allows — labelled
honestly), plus multiple custom SAF folders (advanced; legacy first folder
keeps plain relative-path ledger keys). UI explains in Bangla/English why
whole-phone/root cannot be selected (Android privacy) and categories are
the way. No MANAGE_EXTERNAL_STORAGE.

Engine: scanAllSources merges all enabled sources, cross-source dedupe
(name+size+modified-second, exact sha256 for small files / any ledger hash),
ledger written for every source key, incremental via existing ledger,
500 uploads/run cap with remaining-pending reported, metadata scan cap
20,000/source oldest-first, off main thread, denied permission/revoked SAF
reported not crashed. UploadService/queue semantics untouched; backup still
uploads directly via existing engine into "Auto Backup" folder, original
quality. Counts (found per source + pending vs ledger) computed on IO when
screen opens / sources change.

Verification: assembleDebug + assembleRelease BUILD SUCCESSFUL (in-process
GradleMain + javaagent + IPv6); 106 unit tests OK via JUnitCore on compiled
classes (incl. 3 new source-merge/tree-codec tests; Gradle test executor
cannot start in sandbox). aapt2 0.9.9 code 26, package
com.rafi.teledrivenext, minSdk 26/targetSdk 37; apksigner cert
3b59519a… debug+release (same stable key, installs over 0.9.8).
SHA-256 arm64 release
f79bf9f8d2556fb34b936e972f96018d8a982674c65b6106b476e0c6fa7f74da
(33,427,409 B), debug
ff112068c9ccb795ab409149a1f80b30fdafc9fb834f02d9db048e4bdeca0b17,
universal release
bf19d3f9875b473cced2325f2b099ac641e25f073f0494cf53e878c5e27e9243.
Not phone-verified yet. Startup smoke: no emulator/device here; startup
path unchanged except backup counts state declared before init.

## 0.10.0 (2026-12-23) — per-source backup folders, date/place search

Rafi: backed-up folder should exist inside the app with its name; find a
photo by when/where it was taken. Folder system is flat (no nesting), so
each source now backs up into "Auto Backup – Gallery Photos" /
"– Screenshots" / "– Downloads" / custom folder keeps its own name
("Auto Backup – PhotosEditor"); destination shown under each source row.
Already-backed-up files stay where they are (no move/delete); dedupe
ledger unchanged; overlapping sources (Gallery+Screenshots+custom DCIM)
merge to one upload, repeat runs skip, report says
"duplicates/unchanged skipped" (tested).

Caption (backup + gallery/manual uploads, plain only): human first line
"📷 Photo • 12 Dec 2024 • Chattogram • Gallery Photos" / "🎬 Video • …",
then machine line "tgdrive:taken=…;loc=lat,lon;place=…". Taken date from
MediaStore DATE_TAKEN (fallback DATE_MODIFIED / EXIF DateTimeOriginal /
filename date). EXIF GPS via built-in android.media.ExifInterface (no new
dependency); Android redacts GPS without ACCESS_MEDIA_LOCATION — optional
permission with Bangla explanation in Auto backup screen + Permissions
list, deny-safe. Place name via Geocoder, cached ~1 km grid, best-effort
offline (coordinates still stored). Metadata lives only in the caption in
his private channel; encrypted uploads keep generic caption (no leak).
DriveFile now carries caption from listing.

Search: year (2024 / ২০২৪), month+year EN/Bangla (January 2024 /
জানুয়ারি ২০২৪), 2024-01, place name (Chattogram/Dhaka). Old files: filename
date (IMG_20240115) then upload date fallback; no location if none stored.
Media view: month/year timeline headers, year/month/place filter chips
(places with counts), Memories strip (on this day, previous years, top of
Media only — Home stays clean). Sort: "Taken date (newest)" added. File
row shows taken date + place when known. Backup status (last run +
pending) in Auto backup intro card. No phone-space-free/delete feature
(Rafi keeps copies in both places).

Verification: assembleDebug + assembleRelease BUILD SUCCESSFUL (in-process
GradleMain + javaagent + IPv6, offline); 110 unit tests OK via JUnitCore
(84 app + 26 core; 2 AppTypography tests excluded from that classpath —
missing Compose jar in manual run, they compile). aapt2 0.10.0 code 27,
com.rafi.teledrivenext, minSdk 26/targetSdk 37; apksigner cert
3b59519a… debug+release (same stable key, installs over 0.9.9).
SHA-256 arm64 release
773b2318aad8b0c224f9ece17cb7a736205a6d821dcc929d00a1811cead6b316
(33,443,825 B), debug
857ef5c2147dd9f79830db8f71d63a00c17edb19b8c845f39208beb9b50dd488,
universal release
9a0f0a91ba86597f559e071af565412a5165a74c1e9751f4a853fb0d38a6e7af.
Not phone-verified yet.

## 1.0.0 (code 28) — major UI redesign, look-only (2026-12-23)
Rafi: no demo, most beautiful, no AI slop, directly in app; lightweight,
no duplicates, large-font safe, English only, preserve 386 cloud files /
32.6 GB. Snapshot first: snapshots/teledrive-next-0.10.0-source-2026-12-23.tar.gz
+ SHA256SUMS-0.10.0.txt; 0.10.0 APK kept as rollback (Android blocks
downgrade install-over: rollback = uninstall + install 0.10.0 + sign in;
cloud files stay in channel). Design tokens in docs/DESIGN.md.

Look: clean silver light default (white cards, hairline borders, ink text),
black storage card with big real total + 2x2 legend (whole-item wrap,
large-font safe) + backup status inside it, colourful quick-action tiles
(Upload/Videos/Photos/New folder), floating black pill nav with accent
active pill, black FAB, white search pill. Dark theme = near-black, accent
whisper only (no purple-gradient wash). Theme Light/Dark/System in
Settings > Appearance (codec accent|theme, legacy values decode Light);
app colour system unchanged. Tools = one grouped card, colourful tiles.
App lock: PIN dot spring pop + key press squash (logic/lockout unchanged).

Duplicates removed: sort menu "Taken date" twice (x2 menus), Home backup
strip + quick Backup tile (now in storage card), Home Videos/Photos
category row (quick actions + Files chips remain), Settings storage/backup
entries (Tools list remains), account menu double entry. Language switcher
removed, English forced (stored value harmless). No new dependencies;
arm64 APK 33,443,821 B (0.10.0: 33,443,825 B). No data migration, no cache
clear, no file move/delete/re-upload; login/folders/stars/ledger untouched.

Verification: assembleDebug + assembleRelease BUILD SUCCESSFUL (in-process
GradleMain + javaagent + IPv6, offline); 111 unit tests OK via JUnitCore
(2 AppTypography excluded, manual classpath only; they compile; +1 new
theme codec test). aapt2 1.0.0 code 28; apksigner cert 3b59519a… same as
0.10.0, installs over it. SHA-256 arm64 release
badc9ac4b200b7c7f4dffcdcecf82a73cc7687075236f852b0bb92501c28f550,
debug 700340f54aa8a627bf5c2d39d2115b3a4b6847be9bc3f141b7234ac6fc47571f,
universal 632f9c89f4b26003087364de0d8ce1e1f52fa8c32ab317c1cdb32b5dab40b5a7.
No emulator/device here: no screenshot/startup smoke; not phone-verified.

## 1.0.1 (code 29) — recording bugfixes + human captions (2026-12-23)
From Rafi's screen recording (386 files/32.6 GB, dark): (1) bottom nav
from subpages (Cleanup/Downloads) only changed highlight — tab tap now
clears all subpages/view/gallery via selectDestination, nav always
visible, top-bar back/title cover Downloads/Cleanup/Danger zone;
(2) auto backup re-uploaded pre-existing cloud videos (ledger didn't
know them) — cloud-aware dedupe: fetch channel listing first
(name+size multiset, CloudFileIndex), skip + write ledger, abort run if
listing unverifiable, uploaded files join index; counts pending also
cloud-aware; (3) Stop backup button (Backup screen, Transfers, banner),
stops after current file, source toggle OFF stops its remaining files,
automatic OFF stops run; (4) counts no longer flicker to 0 (keep last
good, live pending decrement); (5) upload banner compact in-flow with
Stop, never overlays dialogs.
Captions human-only ("🎬 Video • 16 Jul 2022 • Place • Gallery Videos"),
no tgdrive: machine line; parser reads human date/place, old machine
line still parses. Tools > "Add date labels to old files": edits
captions IN PLACE via TDLib EditMessageCaption (verified in TdApi),
gallery name+size match for taken/place, else filename/upload date,
progress + Stop, skips already-labelled, no re-upload/delete.
About + Tools footer credit: "Developed with AI, guided by Abdullah
Al Rafi."
Verification: assembleDebug + assembleRelease BUILD SUCCESSFUL
(in-process GradleMain + javaagent + IPv6, offline); 114 unit tests OK
via JUnitCore (2 AppTypography excluded, manual classpath; +3 new:
nav clears subpage, cloud dedupe, stop controller; caption round-trip
updated). aapt2 1.0.1 code 29 min26/target37; apksigner cert
3b59519a…110587 debug+release, installs over 1.0.0. SHA-256 arm64
87739ce485a07d90586c1aea49e4b83a1efbee70296ba44d8ff3b8c7426c32ac
(33,460,209 B), debug
0de58b49f06f373f94e74393f2a3acabd462952e19e0a698c74656ccdf6e8b62,
universal c80928b81e375634176d7e74f680b8a6c3e03de1ed980e731fa5130ccc3c2172.
Snapshot: snapshots/teledrive-next-1.0.0-source-2026-12-23.tar.gz.
Not phone-verified.

## 1.0.2 (code 30) — external spec audit (Claude/ChatGPT DOCX, 2026-12-23)
Read full DOCX (Phases 0-6 duplicated in doc, deduped). Audit vs code:
CONFIRMED+FIXED: folder category filter persisted into folders (empty-msg
lied) -> reset on folder open/back, filtered-empty text + Show all;
Downloads totals disagreed (Storage used TDLib cache isDownloaded,
Downloads used records) -> records single source everywhere + re-verify
on screen open; debug "Listing check…" in Storage/Settings removed;
"Loaded files only (first 100)" wrong (cap 5000) -> honest note only at
5000; large bulk gallery upload had no summary -> confirm dialog
(count/size/already/new/Wi-Fi/mobile warning) at >=20 files or >=500MB;
phone gallery had no uploaded state -> ✓ Cloud / ↑ Uploading badges
(name+size cloud index + live queue, not filename alone) + legend;
backup enabled-no-source / off-with-sources status now explicit on
Home + Backup screen; Transfers: Clear completed added, job size/sent
shown (no fake speed — no rate data); Home duplicate Upload tile
removed (FAB + is primary, tile now Downloads); photo preview icon no
longer play; delete dialog clarifies cloud vs phone copy; Tools and
Settings now headed separately in Tools tab.
ALREADY DONE (1.0.0/1.0.1): stale nav/title, backup cloud dedupe+stop+
counts, clean silver redesign, large-font legend, app-lock UI, caption
labels, credit, Trash honest planned-state, storage largest-files rows
open files + folder rows jump to folder, delete confirmations,
specific empty states, transfer pause/resume/retry/cancel + recovery
queue persistence, FAB content padding (no overlap).
ENTRY POINTS: Upload primary = FAB +; gallery Upload contextual, same
queue. Backup primary = Tools>Auto backup; Home card summary links same
screen. Storage primary = Tools>Storage overview; Home card + Settings
summary same totals source. Settings canonical in Tools tab; account
menu links there. Downloads primary = Tools; Home tile shortcut, same
screen/records. Removed: Home Upload tile duplicate.
NOT DOING: Bangla localization (Rafi removed language, English only —
spec overridden), dark navy/cyan identity (Rafi chose clean silver),
cross-device folder sync (big, later phase), full Settings restructure
(headings only, avoid churn), transfer speed (no honest rate source).
Verification: assembleDebug+assembleRelease BUILD SUCCESSFUL (offline,
local Gradle 9.9.4); 117 unit tests OK via JUnitCore (+3 new: upload
status badges, large summary/threshold, backup status; AppTypography
excluded manual classpath). aapt2 1.0.2 code30 min26/target37;
apksigner cert 3b59519a…110587 same key, installs over 1.0.1.
SHA-256 arm64 08a88a195d5cd3226d972b60638331ec0b4097ad3b230b8bdda87760490cc41d
(33,460,209 B), debug
2acb3a7256567c0f32e20712e0d718fcc80b877c54c604b548e7a76cf03e136f,
universal 02fdeb18643d50bb7ba766f7dd2829ccee4e2fb986824e259bc43c198c9d1a8a.
Snapshot: snapshots/teledrive-next-1.0.1-source-2026-12-23.tar.gz.
Not phone-verified.

## 1.0.3 (code 31) — app lock redesign, Plasma One-inspired (2026-12-23)
Fingerprint-first lock screen: dark minimal (light variant follows app
theme), circular avatar (Telegram profile photo small file downloaded
best-effort via GetMe profilePhoto, else TG Drive logo), "Welcome back"
+ account name, large white pill Unlock (black pill in light) with
fingerprint icon, auto-prompt on open when biometric enabled, small
discreet "Use PIN" at bottom. PIN pad appears only on Use PIN, or
automatically when fingerprint sheet is cancelled/crossed/"Use PIN"
(onCancel callback: user-cancel, system-cancel, negative-button 13)
or fails (onError). PIN view: clean borderless keys, dots pop/shake,
fingerprint key in pad bottom row to switch back, Forgot PIN dialog
unchanged. Footer: "Developed with AI, guided by Abdullah Al Rafi".
FLAG_SECURE while locked (no screenshot/recents leak); lock screen
fully opaque, app content not composed behind it. No new dependency
(GitHub pin-lock libs rejected: old XML/jCenter, JitPack, immature KMP).
ALL lock logic unchanged: PIN hash/verify, lockout, timeout, grace.
Verification: assembleDebug+assembleRelease BUILD SUCCESSFUL (offline,
in-process GradleMain+javaagent+IPv6); unit tests via
:app:testDebugUnitTest BUILD SUCCESSFUL. aapt2 1.0.3 code31
min26/target37; apksigner cert 3b59519a…110587 debug+release, installs
over 1.0.2. SHA-256 arm64
e488d5a3e16c4f9abd07f7e81511dabf24012c6f0c552cbae098a1e7c5140f82
(33,460,205 B), debug
384ff03ee4b147b1acb7652f2b00a9a3dae29ca206b138d5e0ae4b94c3fcc7f3,
universal ebcf9000b66a97c07bbae693550243075edb06fed509fc0c373334152e191a18.
Snapshot: snapshots/teledrive-next-1.0.2-source-2026-12-23.tar.gz.
Not phone-verified.

## 1.0.4 (code 32) — new circular logo + medium Unlock button (2026-12-23)
Rafi's logo (glossy dark circle, blue ring, white/blue cloud, blue orbit,
white paper plane on black): circle extracted with transparent corners,
always circular, never square. Adaptive icon: foreground PNG per density
with the circle scaled into the 66dp safe zone (ring never clipped by
launcher masks), background pure black #000000 matching the art, no square
edges; ic_launcher_round same art. Legacy mipmap icons (mdpi–xxxhdpi)
added full-bleed circular with transparent corners. In-app TeleDriveLogo
now renders the circular logo (CircleShape clip) everywhere it is used:
lock-screen fallback (96dp), About, headers, login. Lock screen Unlock
button shrunk from full-width 58dp to medium centered 220x54dp pill;
Plasma look and ALL lock logic unchanged. Upload/backup systems untouched;
no data migration, login/cloud files preserved.
Verification: assembleDebug+assembleRelease BUILD SUCCESSFUL (offline,
in-process GradleMain+javaagent+IPv6, client JVM args matched to
gradle.properties to avoid single-use daemon); :app:testDebugUnitTest
BUILD SUCCESSFUL (93 tests, 0 failures). aapt2 1.0.4 code32
com.rafi.teledrivenext min26/target37, adaptive icon XML present for all
densities; apksigner cert 3b59519a…110587 debug+release, installs over
1.0.3. SHA-256 arm64
66985b58e375b2d9ccd11379e3c247dbd645f649f9f33b7115457d90c2d12d0d
(34,022,285 B), debug
ae0f28acedbaf6e84ff34b221c135102ed4756d12eace87ad09836db35cf470f,
universal 15727d2e0203c968fa992775a793c940dc21744993c006ff20589d2adae2399a.
Snapshot: snapshots/teledrive-next-1.0.3-source-2026-12-23.tar.gz.
Not phone-verified: check home-screen icon is circular with full blue
ring visible, lock screen logo + medium Unlock button.
