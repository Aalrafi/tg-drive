# Phase 2 report — Telegram sign-in APK

Date: 2026-12-14

## Implemented

- Official TDLib 1.8.72 built from pinned commit `ba53e6aefe05047ca11c476bfad519c5d580e7d5`.
- OpenSSL 3.5.10 LTS from pinned commit `938b2b47eb2a7c2d12fd0f23aa14b560249883ca`.
- Native `libtdjni.so` for `arm64-v8a`, `armeabi-v7a`, and `x86_64` at Android API 26.
- Build type `MinSizeRel` without LTO (full LTO exceeded local build memory).
- Generated TDLib Java bindings integrated in `core:telegram`.
- Auth state wrapper for API credentials, phone number, code/resend, two-step password, QR/other-device confirmation, unsupported states, ready account, logout, close/restart, and errors.
- `api_id`/`api_hash` and TDLib database key stored encrypted with AES-256-GCM under Android Keystore.
- Midnight Navy Compose login UI based on Rafi's reference, without Telegram's official logo or an "unlimited storage" claim.

## Verified

- `:core:telegram:testDebugUnitTest` passed.
- `:app:testDebugUnitTest` passed.
- `:app:assembleDebug` passed (`BUILD SUCCESSFUL in 5m 14s`).
- APK: `releases/teledrive-next-0.2.0-debug.apk`
- Package: `com.rafi.teledrivenext`
- Version: code 2, name 0.2.0
- Min SDK 26, target SDK 37
- APK size: about 95 MB (contains three native TDLib libraries)
- APK SHA-256: `0c327b653aea12296aeeb738db3e55f077ee02fa438364e7a879b0228ebf21e6`
- APK contains `libtdjni.so` for all three ABIs.
- 64-bit native libraries have 16 KB ELF LOAD alignment.

## Not yet verified / limitations

- No real Telegram login has been tested yet.
- App has not yet been run on Rafi's phone.
- Storage channel, upload/download, folders, and file management are Phase 3+.
- QR flow currently provides Telegram's confirmation link; built-in QR image rendering is still to be added.
- Deprecated password/clipboard Compose APIs produced warnings and should be migrated.

## Next step

Rafi creates his own Telegram `api_id`/`api_hash` at my.telegram.org and enters them directly in the app (never in chat), then tests sign-in with a dedicated test account.
