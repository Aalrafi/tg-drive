# TeleDrive Next — Phase 2 Plan (TDLib + Authentication Design)

Date prepared: 2026-12-14
Status: Approved and in progress. Rafi tapped "Start official TDLib build" on
2026-12-14 after the Caution-level explanation. Official TDLib and OpenSSL
source checkouts have been pinned and inspected, missing host tools have been
installed user-locally with checksum verification. The OpenSSL Android build
completed for all three initial ABIs. The first TDLib Android Java/JNI build
generated `Client.java`/`TdApi.java` and compiled all `arm64-v8a` objects, but
the final LTO link was OOM-killed on this memory-limited machine. A
single-threaded low-memory link retry (`--threads=1`, `--no-keep-memory`) also
OOM-killed, proving full LTO exceeds this machine's memory limit. The build
was restarted as `MinSizeRel` without LTO for all three ABIs; this trades some
size/performance optimization for a reliable local build and must be revisited
in CI/release hardening. No Telegram login has happened.

## Already verified before the gate

- Phase 1 foundation builds and its unit test passes (see PHASE_1_REPORT.md).
- Build machine disk: about 146 GB free of 150 GB at plan time, so the
  several-GB native build fits comfortably.
- Official TDLib 1.8.72 is pinned at commit
  `ba53e6aefe05047ca11c476bfad519c5d580e7d5`.
- OpenSSL 3.5.10 LTS is pinned at tag object
  `777d7e2866af4d21e9b1080c696ba5422b953d4f` / commit
  `938b2b47eb2a7c2d12fd0f23aa14b560249883ca`, instead of the TDLib script's
  old OpenSSL 1.1.1 default.
- Initial native ABIs are `arm64-v8a`, `armeabi-v7a`, and `x86_64`, built for
  Android API 26 with NDK 28.2.13676358. 32-bit `x86` is deferred.
- The upstream scripts were inspected. Small local changes allow ABI/API/job
  selection, use of installed CMake 3.31.6 and Android 37.1 `android.jar`, and
  use of the commit-verified OpenSSL checkout instead of an unverified archive.
- Missing `php`, `gperf`, and `ninja` host tools were extracted from Ubuntu
  24.04 packages under the workspace after SHA-256 verification against
  Ubuntu package indexes; no administrator installation was used.

## Steps after approval

1. Pin and record: exact official TDLib commit, OpenSSL version (check it is
   current, do not blindly accept an old bundled default), and source URLs.
2. Inspect upstream Android build scripts before running them; note every
   network fetch and code-generation step they perform.
3. Build the Java/JNI TDLib library for the target ABIs; record build time,
   artifact sizes, and SHA-256 of produced `.so`/`.jar` outputs.
4. Add a `core:telegram` boundary so no TDLib types leak into UI/domain
   (per ARCHITECTURE.md). Modules are created only when code justifies them.
5. Authentication state machine design first, code second: phone number →
   code → optional 2FA password → ready, plus logout and session recovery.
   Dedicated test account only; never Rafi's main account for early testing.
6. Credential rules (non-negotiable):
   - Rafi creates his own Telegram `api_id`/`api_hash` as app owner.
   - Those values, OTPs, and the Telegram password are never pasted into
     chat and never committed to Git.
   - For the personal-use-first build, API credentials are entered directly
     in the app on Rafi's phone and stored encrypted with an Android
     Keystore-backed key. A random TDLib database encryption key is generated
     on-device and wrapped with Android Keystore before storage.
   - A later public-release build may inject owner credentials through CI
     secrets. Values embedded in an APK can be extracted; they are not
     account secrets.
7. Verification gates before calling Phase 2 done:
   - `:app:testDebugUnitTest` and `:app:assembleDebug` pass with TDLib linked.
   - App reaches an honest "waiting for login" state on a real run; no fake
     files, no non-functional controls, no claim of connected storage.
   - Auth errors (wrong code, flood wait, 2FA) shown honestly.

## Explicitly out of scope for Phase 2

Storage-channel creation, upload/download, encryption, backup/restore,
sharing, trash, search, widgets, release signing, and the private GitHub
repository (still not created). Each gets its own verified phase.

## Risks to keep visible

- Native build time and proxy/download reliability on the build machine.
- Telegram API limits and flood-wait behaviour during auth testing.
- Session/database storage security on-device (backup stays disabled until
  the credential-storage design is reviewed, as in Phase 1).
