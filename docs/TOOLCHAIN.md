# TeleDrive Next — Toolchain Plan

Date checked: 2026-12-14
Status: Installed and compile-verified for the Phase 1 foundation

## Approved product defaults

- Personal use first, with a public-release-ready structure
- Private source repository
- Provisional package name: `com.rafi.teledrivenext`
- Dedicated Telegram test account for early testing

## Build-machine check

Initial check found Linux x86_64, 4 CPU cores, 7.8 GiB total RAM, about 149 GiB free disk space, Git 2.43.0, CMake, and Clang. Java/JDK, Gradle, the Kotlin compiler, Android SDK tools, `adb`, an emulator, and Ninja were missing.

After Rafi's approval, the following were installed under Munna's home/workspace directories and verified:

- Temurin JDK 17.0.21.1+2
- Android command-line tools 22.0
- Gradle 9.9.4
- Android platform 37.1
- Android build-tools 36.0.0
- Android platform-tools 37.0.4
- Android NDK 28.2.13676358
- Android SDK CMake 3.31.6

No emulator or Ninja installation has been verified yet. Local TDLib compilation may be memory-constrained, so CI should be the primary native-build path and local native builds should use conservative parallelism.

## Selected versions

The Phase 1 foundation compile-verified Gradle 9.9.4, AGP 9.5.3, Kotlin/Compose compiler 2.5.0, Compose BOM 2026.12.00, compile SDK 37.1, target SDK 37, and minimum SDK 26. KSP, Navigation, Lifecycle, Room, DataStore, WorkManager, and Hilt remain selected for later modules but were not added to the minimal foundation and therefore are not yet compile-verified in this project.

| Component | Version | Reason |
|---|---:|---|
| JDK | Temurin 17 latest patch | AGP 9.5 requires JDK 17 |
| Gradle | 9.9.4 | Current security-patched 9.9 line |
| Android Gradle Plugin | 9.5.3 | Current stable AGP |
| Kotlin / Compose compiler | 2.5.0 | Current stable Kotlin |
| KSP | 2.3.15 | Current KSP line for Hilt/Room |
| Compose BOM | 2026.12.00 | Compose 1.13.1 and Material 3 1.5.0 |
| Navigation Compose | 2.10.2 | Current stable Navigation 2 line |
| Lifecycle | 2.11.1 | Current stable Lifecycle |
| Room | 2.8.5 | Current stable Room 2 line |
| DataStore | 1.3.0 | Current stable DataStore |
| WorkManager | 2.12.0 | Current stable WorkManager |
| Hilt | 2.61 | Current Dagger/Hilt line |
| Android compile SDK | 37.1 | Required by current Compose BOM |
| Android target SDK | 37 | Current Android API level |
| Android minimum SDK | 26 | Android 8.0 requirement |
| NDK | 28.2.13676358 | AGP 9.5 default NDK |

Compatibility note: Kotlin 2.5 lists Gradle 9.8.1 and AGP 9.4.1 as the maximum *fully supported* versions, while allowing newer Gradle/AGP releases with possible deprecation warnings. The selected Gradle 9.9.4 + AGP 9.5.3 + Kotlin 2.5.0 combination compiled and passed the Phase 1 unit test and debug APK build on 2026-12-14. Keep watching for deprecation warnings as modules are added; fall back to Gradle 9.8.1 + AGP 9.4.1 if a later module exposes an incompatibility.

## Installation record

Install only under Munna's home/workspace directories. No administrator/root installation.

1. Download Eclipse Temurin JDK 17 for Linux x64 from Adoptium.
2. Verify its published SHA-256 checksum before extraction.
3. Download Android command-line tools from Google.
4. Verify the archive using Google's published checksum where available.
5. Install Android SDK packages:
   - `platform-tools`
   - `platforms;android-37.1` or the closest available API 37 package
   - `build-tools;36.0.0`
   - `ndk;28.2.13676358`
   - a pinned CMake package for later TDLib work
6. Accept Android SDK licenses for the local SDK installation.
7. Download Gradle 9.9.4 from Gradle's official distribution service and verify SHA-256.
8. Generate the project wrapper with the distribution checksum pinned.
9. Scaffold the smallest runnable app module first, compile it, and run unit tests.
10. Add modules incrementally; compile after each meaningful step.

Expected download/install size is several gigabytes. This affects only Munna's computer. It does not access Rafi's phone, Telegram account, Binance account, wallet, or money.

## Sources checked

- Android Gradle Plugin 9.5 compatibility: https://developer.android.com/build/releases/agp-9-5-0-release-notes
- Compose setup and BOM: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
- AndroidX stable releases: https://developer.android.com/jetpack/androidx/versions/stable-channel
- Kotlin 2.5 compatibility: https://kotlinlang.org/docs/whatsnew25.html
- Adoptium archive installation and checksum guidance: https://adoptium.net/installation/archives
