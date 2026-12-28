# TG Drive for iPhone (iOS)

Separate native iPhone app for TG Drive. This replaces the old Safari/PWA
web app (`tg-drive-web`, deleted at the owner's word on 2026-12-28).

## Status

Phase 1 — SwiftUI shell (Home / Cloud / Media / Menu) with an XcodeGen
project (`project.yml`); GitHub Actions builds it unsigned on a macOS
runner and uploads an unsigned IPA artifact for sideload testing.
Sign-in and drive features are not built yet.
Android remains the main, phone-verified app; iOS work must not touch it.

## Chosen route (researched 2026-12-28)

- **Native Swift / SwiftUI**, not a PWA and not a WebView wrapper.
  The old PWA stored the Telegram session in browser localStorage
  (plaintext) — a native app keeps it in the iOS Keychain instead.
- **Telegram engine: TDLib** (same as Android), via the prebuilt
  `Swiftgram/TDLibFramework` XCFramework / `TDLibKit` Swift wrapper
  (Swift Package Manager). Each user signs in with their own Telegram
  API credentials, same model as the Android public repo. No embedded
  credentials, no secrets in this repo.
- **Build without owning a Mac: GitHub Actions macOS runners.**
  This repo is public, so standard macOS runners are free. The workflow
  `.github/workflows/ios-build.yml` does an unsigned compile check first.
- **Getting it onto an iPhone — two honest options:**
  1. **Free sideload (start here, $0):** publish an unsigned `.ipa` in
     GitHub Releases; install with SideStore/AltStore using a free Apple
     ID. Limits: app stops opening after **7 days** unless refreshed,
     max **3 sideloaded apps** per device, Developer Mode must be on.
  2. **TestFlight / App Store (later, paid):** needs the Apple Developer
     Program, **US$99/year**. Then TestFlight builds last 90 days and
     anyone with the link can install; App Store listing is included.
     No sign-up or spending without the owner's explicit go-ahead.

## Phases (one at a time, test before the next)

1. **Phase 1 — compile proof:** SwiftUI shell (Home / Cloud / Media /
   Menu, matching Android) builds green on GitHub Actions macOS runner.
2. **Phase 2 — sign-in:** TDLibKit login with own API credentials,
   session in Keychain, restore/bind the existing storage channel.
3. **Phase 3 — core drive:** file list, upload, download, "On phone"
   state, folders — same rules as Android (one channel, no encryption,
   no duplicate storage, English only, circular logo).
4. **Phase 4 — publish:** unsigned IPA in GitHub Releases + sideload
   guide; TestFlight only if the owner approves the $99/year program.

## Rules carried over from Android

- One storage channel, no encryption, no multi-channel.
- Clean Home, downloads identifiable, no duplicate entry points,
  no fake files/storage, no unbuilt placeholder options.
- English only. Logo always circular.
- Never delete phone copies to free space.
- Never claim a fix works before a real iPhone test.
