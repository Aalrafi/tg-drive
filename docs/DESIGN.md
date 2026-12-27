# TG Drive Design System (1.0.0, 2026-12-23)

Direction: clean silver + black + one accent. Anti-AI-slop rules applied:
no purple-gradient wash, no emoji labels, no decorative pills, consistent
spacing, type hierarchy by size/weight, colour only where it means something.

## Tokens
- Light canvas `#F4F4F6`, white cards, hairline border `#E6E8ED`, ink `#111318`,
  secondary text `#646B7A`, chip `#EEF0F3`.
- Dark canvas `#0B0B10`, cards `#14141B`–`#1B1B24`, text `#F5F5F7`,
  secondary `#A7A7B3`, chip white 8%.
- Accent = user-chosen app colour (default purple `#7C5CFF`), used for the
  active nav pill, primary actions and selection — not as a background wash.
- Black storage card `#111318` in both themes; big real total, 2×2 legend
  (whole items, large-font safe), backup status row inside the same card.
- Bottom nav: floating black pill (light) / dark pill (dark), accent active
  pill, icon + label always, 48dp+ targets, content padded clear of it.
- Radius: cards 20dp, storage 24dp, chips/pills full, tiles 14–16dp.
- Spacing: 4pt scale; screen gutter 16dp; card padding 16–20dp; gaps 10–12dp.
- Icons: one line-icon set, centred in fixed tiles, soft tint per category.
- Motion: cheap only — PIN dot spring pop, PIN key press squash, tab colour
  change. No looping/decorative animation, nothing blocks the task.
- Large font: no fixed-height text containers (min-height only), legends wrap
  as whole items, chip rows scroll, ellipsis only on single-line labels.
- English only (Rafi, 2026-12-23). Theme: Light (default) / Dark / System in
  Settings > Appearance; app colour system unchanged.

## Data safety
Redesign is look-only. No migration, no cache clear, no file move/delete/
re-upload on upgrade. Login, folders, stars, backup ledger and cloud files
(386 files / 32.6 GB at redesign time) are untouched.
Rollback: reinstall `releases/teledrive-next-0.10.0-arm64-release.apk`
(same signing key, installs over 1.0.0? No — Android blocks downgrade
install-over; rollback = uninstall 1.0.0 then install 0.10.0 and sign in
again; cloud files stay in the Telegram channel, local folders/stars would
need re-creating). Source snapshot:
`snapshots/teledrive-next-0.10.0-source-2026-12-23.tar.gz`.
