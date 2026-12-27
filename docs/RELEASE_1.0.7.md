# TG Drive 1.0.7 (code 35) — 2026-12-27

Lag/stutter fix for Rafi's 1.0.6 phone video (tab taps felt stuck,
repeated Cloud frames). Research: staggered appear + Lazy animateItem
on large lists and slide/scale of heavy screens cause Compose jank;
animation state read in composition recomposes rows.

Changes (surgical, motion only):
- List/grid staggered appear removed (appearOnce = no-op).
- Lazy animateItem removed everywhere (Home/Cloud/Media/Recent/Starred).
- Tab/screen transition: 240ms slide+scale+fade -> 100ms fade only
  (0.85->1), content tappable immediately, taps not blocked.
- Press scale removed from file/folder rows, grid cards, sheet/move
  rows; kept on buttons/chips/nav/FAB/tiles. Spring settles faster.
- Nav/chip colour tweens 220/200ms -> 120ms.

Frozen: MEGA look/features, upload/backup/dedupe/queue, lock/security,
login/cloud/data. Same package/cert (3b59519a...0587), install-over
1.0.6. Snapshot: snapshots/teledrive-next-1.0.6-source-2026-12-27.tar.gz
(sha256 c82fd2bc89ae46cc681d013e3e20fcd1ecee7a53b9cfb2f8781a0d609054c961).

Tests: 124/124 JUnitCore. assembleRelease BUILD SUCCESSFUL, lint vital.
APK: releases/teledrive-next-1.0.7-arm64-release.apk, 34,038,481 B,
sha256 f8fc2e6d161a5c47e5362967ea7a68350db080a2a7b175df20f258f537e2132e.
NOT phone-verified.
