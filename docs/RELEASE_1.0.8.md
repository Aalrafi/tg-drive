# TG Drive 1.0.8 (code 36) — 2026-12-27
Deep performance fix; 1.0.7 animation removal was not the root cause.
Snapshot: snapshots/teledrive-next-1.0.7-source-2026-12-27.tar.gz
(sha256 3c50942dd6af03ac727561fa5156a91c705c257e6ceebedf6f0c45d2467332b9)

Actually present (verified in code):
- Static composition locals (starred/downloaded/selected/pinned + fresh
  lambdas every recomposition) invalidated the WHOLE subtree; plus a
  previousScreen state write right after each tab switch = second full
  recomposition per tap. Fixed: tracked locals, remembered lambdas,
  non-state direction var, strings remembered.
- No scroll-state preservation: every tab return jumped to top and
  recomposed/reloaded all visible thumbnails. Fixed: per-destination
  LazyList/Grid/Scroll states kept across switches.
- Whole-screen alpha screenEnter layer on tab switch: removed (no-op).
- Expensive row/list body: Files filter+sort and folder counts O(n) per
  folder on EVERY recomposition; Recent/Starred/Media filter unmemoized;
  Media timeline/memories/years/places recomputed per entry (also for
  Recent/Starred); caption regexes compiled per file per call; row
  subtitle date-format+caption parse per recompose. All memoized/gated;
  regexes hoisted to top-level vals.
- Thumbnail: minithumbnail decoded on MAIN thread in composition;
  512px decode for 46dp rows; unlimited concurrent IO jobs; no negative
  cache (TDLib re-asked per re-entry); mini never cached; VideoInfo
  retriever re-opened per entry; Menu profile photo decoded on main
  every entry. Fixed: off-main, 256px, semaphore(4), negative+mini
  cache, VideoInfo cache, profile off-main+cached.
- Baseline profile: library-only, app classes absent. Added manual
  rules app/src/main/baselineProfiles/baseline-prof.txt (MainActivity,
  DriveUi, Motion, AppLockUi, DriveLogic, FolderState, ViewModel);
  profileinstaller already transitive. profgen validated at build.
Not present: listing/TDLib refresh on tab switch (none), backup scan on
Tools entry (none), blur/backdrop (none; GlassCard is static gradient).

Frozen: look/features/upload/backup/dedupe/lock/security/login/cloud.
Same cert 3b59519a...0587, install-over 1.0.7.
Tests: 98 run via JUnitCore, 96 pass; 2 AppTypographyTest fail only on
missing material3 jar in manual classpath (excluded in prior releases
too). assembleRelease+Debug BUILD SUCCESSFUL, lint vital in release.
APK arm64 sha256 79709967e4579528f9f3414d38626a04655f84978748dfb7d50c921ee529cc90
NOT phone-verified.
