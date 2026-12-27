# TG Drive 1.0.6 (code 34) — 2026-12-27

Motion/polish only. No feature/system change: upload/backup/dedupe/queue,
lock/security, login/cloud/channel/data untouched; no migration or cache
clear. Same package `com.rafi.teledrivenext`, same signing cert as 1.0.5
(SHA-256 `3b59519a…0587`, verified with apksigner), installs over 1.0.5.
1.0.5 source snapshot first:
`snapshots/teledrive-next-1.0.5-source-2026-12-27.tar.gz`
(sha256 `1c85803b68c6172fa7e3cff7e2f4a2dd585a0d2e21d543dbbacac2c0e600b4af`;
no keystore/APK/.so/build output, signing passwords redacted).

## What is animated (new `Motion.kt`, transform/alpha only)

- Tab/screen/folder enter: incoming content crossfade + slight
  direction-aware slide/scale (240 ms). Outgoing screen is not kept
  composed, so no duplicate lists/launchers/side effects; scroll state
  and search text are preserved exactly as before.
- Bottom nav: selection pill + icon/label colour animate (220 ms),
  selected icon springs to 1.12×. Wide sidebar icon scale likewise.
- Press scale (~0.94–0.99, spring back) on quick chips, category/filter
  chips, quick-action tiles, storage card, file/folder rows and grid
  cards, sheet items, move rows, folder-category chips, primary buttons
  (upload, show-all, setup, transfers pause/resume/cancel, login primary
  + segment), wide New button, nav items and FAB. Implemented as a
  non-consuming pointer observer, so click/long-click/ripple/scroll are
  unchanged; scrolling past touch slop cancels the pressed look.
- List/grid appear: staggered fade+rise, first 12 items only, once per
  item per app session (scrolling back does not replay), plus Lazy
  `animateItem` placement animation on Home/Cloud/Media/Recent/Starred
  lists and grids. Home storage card/quick chips/quick actions fade in.
- FAB: scale+fade appear/disappear; + icon rotates 45° while the New
  sheet is open and springs back on close.
- Upload banner: expand/fade/slide in and out (last transfer kept for
  the exit). Bulk-selection bar slides/fades. Exiting elements swallow
  touches so they cannot be tapped while leaving.
- Dialogs/bottom sheet: Material 3 built-in settle animation kept as-is
  (no custom wrapper; dismissal/back unchanged). AppLock PIN animations
  from before untouched.
- No new dependency: `androidx.compose.animation` already arrived
  transitively with Material 3.

## Reduced motion

`Settings.Global.ANIMATOR_DURATION_SCALE == 0` (animations off in
developer/accessibility settings) disables every helper above: content
appears instantly at final state, banner/FAB/bulk bar use no enter/exit
transition. Read once per DriveScreen composition and provided via
composition local (login reads it directly). Toggling the system setting
while the app is open takes effect on next app start.

Large-font safe (no layout/size changes, transform only), icons centred,
circular logo, English only, light/dark + colour system unchanged.

## Tests / build

- Unit tests: 124/124 OK via JUnitCore (121 existing + 3 new MotionTest:
  stagger cap, appear-gate once-only/bounded). Gradle test worker cannot
  run in this sandbox (loopback TCP intercepted), so test classes were
  compiled by Gradle and run directly with JUnitCore on the resolved
  test runtime classpath.
- `assembleRelease` + `assembleDebug` OK (in-process Gradle with matched
  JVM args; manual in-process javac init script for AGP's worker-isolated
  javac task — same sandbox loopback limit). Lint vital passed as part
  of assembleRelease. Only pre-existing deprecation warnings.
- aapt2: package `com.rafi.teledrivenext`, versionCode 34,
  versionName 1.0.6, minSdk 26, targetSdk 37 on all three APKs.

## Files

- `releases/teledrive-next-1.0.6-arm64-release.apk` — 34,054,865 bytes
  sha256 `8c94c900d2812a710acc4a68fb993fef669ddf51640d4a8359a9937d99693f55`
- `releases/teledrive-next-1.0.6-universal-release.apk` — 88,191,069 bytes
  sha256 `355c9fcb9b9bf99e556d733ebe4bf7eca2d0f747f0a2216b1cc747ba3ff7d194`
- `releases/teledrive-next-1.0.6-debug.apk` (arm64) — 47,020,606 bytes
  sha256 `84b4bf3888d110579b73df4e87b29c7c714b43d0be6034c40c2a48c976364b6e`

## Limits / phone test

NOT phone-verified. No startup smoke (no emulator/device here).
Riskiest first on the HONOR 200 (large font):

1. Install over 1.0.5: login, lock (fingerprint/PIN), cloud file count
   and folders unchanged; no re-login.
2. Tab switching Home/Cloud/Media/Menu + folder open/back: smooth, no
   flicker, no lost scroll/search, back behaviour unchanged.
3. Long-press multi-select + bulk bar slide in/out; file row tap still
   opens, menu (⋮) still works, scrolling lists does not shrink rows.
4. Upload a small file: banner slides in, Pause/Cancel still work,
   banner slides out at the end; FAB + sheet open/close, icon rotation.
5. Quick chips/category chips press feel; delete/move dialogs and New
   sheet dismiss normally (back + tap outside).
6. Optional: animations off in system settings → everything instant.
