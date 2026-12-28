<div align="center">

<img src="app/src/main/res/drawable-nodpi/tg_drive_logo.png" width="120" alt="TG Drive logo" />

# TG Drive

**Your private Telegram cloud drive for Android.**

Store photos, videos, and documents in your own private Telegram channel —
original quality, no extra cloud account, no subscription.

[![Platform](https://img.shields.io/badge/platform-Android-3DDC84)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF)](#tech-stack)
[![TDLib](https://img.shields.io/badge/TDLib-1.8.72-26A5E4)](#tech-stack)
[![License](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

[![Download TG Drive APK](https://img.shields.io/badge/%E2%AC%87%20Download%20TG%20Drive-APK%20for%20Android-2ea44f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Aalrafi/tg-drive/releases/latest)

*Developed with AI, guided by Abdullah Al Rafi.*

</div>

---

> ## ⬇️ Download the app (Android APK)
>
> **Tap the green “Download TG Drive — APK for Android” button above**, then:
>
> 1. On the release page, scroll to **Assets**.
> 2. Tap the file ending in **`.apk`** (for example `teledrive-next-…-arm64-release.apk`) to download it.
> 3. Open the downloaded APK and tap **Install**. If Android asks, allow **Install unknown apps** for your browser, then tap Install again.
> 4. Open TG Drive and follow the in-app sign-in guide.
>
> Already have TG Drive? Install the new APK over the old one — your login and cloud files stay.

## What is TG Drive?

TG Drive turns a private Telegram channel into a personal cloud drive.
Files are uploaded as normal Telegram documents to a channel only you can
see, and the app presents them as a clean drive: folders, search, media
timeline, downloads, and auto backup.

It is an **unofficial third-party client** built on the official
[TDLib](https://core.telegram.org/tdlib). It is not affiliated with Telegram.

## Highlights

- **Bring your own Telegram API** — no credentials are shipped with the app.
  Each user creates their own at [my.telegram.org](https://my.telegram.org)
  and signs in with their own phone number.
- **Existing files come back on login** — the app rediscovers your private
  storage channel and lists its full history. Nothing is re-uploaded,
  moved, or deleted.
- **Original quality** — photos and videos are uploaded as documents,
  never transcoded or compressed (up to 2 GB per file).
- **Drive experience** — Home / Cloud drive / Media / Menu, virtual
  folders, search by name, year, month, or place, sort, grid and list
  views, starred files, and a media timeline.
- **Auto backup** — gallery photos, videos, screenshots, downloads, and
  documents, plus custom folders, with cloud-aware duplicate protection:
  files already in the cloud are skipped, never uploaded twice.
- **Transfers you control** — background uploads with Pause, Cancel, and
  Off. Cancelling never deletes a file that already reached the cloud.
- **Downloads without duplicates** — saved once to `Download/TG Drive`,
  with clear "On phone" badges in the cloud list.
- **App lock** — fingerprint first, PIN behind a small "Use PIN" option.
- **Premium dark/light UI** — deep black surfaces, charcoal cards, teal
  accent, grouped settings, per-part colour customization (folder, icon,
  background), and large-font-safe layouts throughout.

## Privacy and security

- Your `api_id` / `api_hash` are stored encrypted on the device with
  Android Keystore and never leave the phone.
- No analytics, no ads, no third-party servers. The app talks to
  Telegram only, through TDLib/MTProto.
- Backups are disabled for app data (`allowBackup=false`), cleartext
  traffic is blocked, and only the launcher activity is exported.
- The app lock protects the UI; it is not file encryption. Anyone with
  your unlocked phone or Telegram account can reach your files — protect
  both.
- Never share your `api_hash`, login code, or Telegram password with
  anyone, including in chat or issues.

## Requirements

- Android 8.0 (API 26) or newer, arm64-v8a recommended
- Your own Telegram account
- Your own `api_id` / `api_hash` from
  [my.telegram.org](https://my.telegram.org) → *API development tools*
  (one-time setup; the app has a built-in step-by-step guide)

## Getting started

1. Create your app at [my.telegram.org](https://my.telegram.org) and copy
   your `api_id` and `api_hash`.
2. Install TG Drive and enter them on the sign-in screen
   (tap **ⓘ How to get api_id / api_hash** if you need the guide).
3. Sign in with your phone number and the code Telegram sends you.
4. TG Drive finds your existing private storage channel, or offers to
   create one. Your files appear automatically.

## Build from source

Requirements: JDK 17+, Android SDK 37, NDK 28.2.13676358, CMake 3.31.6.

The TDLib native libraries (`libtdjni.so`) are **not committed** to this
repository. Build TDLib 1.8.72 first — see
[`core/telegram/TDLIB_PROVENANCE.md`](core/telegram/TDLIB_PROVENANCE.md):

```bash
./scripts/build-tdlib-android.sh
./gradlew :app:assembleDebug
```

Release builds are signed with your own keystore, provided through
environment variables (never commit signing material):

```bash
export TGDRIVE_KEYSTORE=/path/to/your.keystore
export TGDRIVE_KEY_PASSWORD=your-password
./gradlew :app:assembleRelease
```

Run the unit tests with:

```bash
./gradlew test
```

## Tech stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Telegram | Official TDLib 1.8.72 (MTProto), OpenSSL 3.5 LTS |
| Background work | Foreground service + WorkManager |
| Shared model | `:core:model` (JVM) for future web / iPhone / Mac clients — see [`docs/PLATFORM_PREP.md`](docs/PLATFORM_PREP.md) |
| Min / target SDK | 26 / 37 |

## Project layout

```
app/              Android app (Compose UI, drive, backup, app lock)
core/telegram/    TDLib wrapper: auth, storage channel, listing
core/model/       Shared JVM drive model for other platforms
docs/             Design and platform notes
scripts/          TDLib build script
```

## Known limits

- Listing is capped at 5,000 files; single-file limit is 2 GB
  (Telegram Premium 4 GB is not detected).
- Folders and stars are stored on the phone and do not sync across
  devices yet.
- No restorable trash, share links, file versions, or two-way folder sync.
- Android may pause long background uploads (dataSync foreground-service
  cap); uploads resume when you reopen the app. Set TG Drive battery use
  to *Unrestricted* for reliable auto backup.

## Roadmap

- Web, iPhone, and Mac clients on the shared `:core:model`
- Folder/star sync across devices
- Managed share links and restorable trash

## Contributing

Issues and pull requests are welcome. Please keep changes small and
verified, never commit credentials, keystores, or native libraries, and
do not paste your `api_hash` or login codes into issues.

## License

MIT — see [LICENSE](LICENSE).

---

<div align="center">

**TG Drive** · Developed with AI, guided by Abdullah Al Rafi.

Unofficial third-party app using the Telegram API. Not affiliated with Telegram.

</div>
