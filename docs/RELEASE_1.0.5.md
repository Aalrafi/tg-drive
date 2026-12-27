# TG Drive 1.0.5 (code 33) — 2026-12-27
MEGA-style Home/Cloud drive/Media/Menu, quick chips, pin folder to Home,
Menu profile+storage. Shared/Trash placeholder removed. Duplicate Settings
heading fixed. Fingerprint icon clean/tintable. Date-label report counts.
Pause (current finishes) / Cancel current+all (immediate, TDLib unsent
message delete) / Stop backup+Off immediate. MediaStore content-trigger
backup + 6h periodic, battery-not-low, unique work, cloud-aware dedupe.
Security: no cleartext, data-extraction excluded, allowBackup false,
exported=false except launcher, Log stripped in release, PIN PBKDF2
120k->210k migration on success, FLAG_SECURE lock. No encryption system.
Tests: 95 unit tests OK via JUnitCore (Gradle test worker loopback fails
in sandbox; javac via manual init script). assembleRelease+Debug OK.
NOT phone-verified. No startup smoke (no emulator/device).
