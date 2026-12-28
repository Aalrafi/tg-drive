# TG Drive Design System (Step 3 Phase 4, 2026-12-28)

Direction: deep-black dark surfaces, lavender accent, rounded cards,
subtle borders. MEGA/Drive structure stays. No copied code, assets, or
branding. Anti-slop rules stay: no decorative wash, no placeholder
destinations, colour only where it means something.

## Tokens
- Dark canvas `#0B0A10`, surface `#15131D`, elevated `#1D1A27`, accent
  `#A98BFF`, secondary accent `#8461E8`, text `#F5F2FA`, secondary
  `#AAA4B5`.
- Light canvas `#F6F4FB`, surface `#FFFFFF`, elevated `#F0ECF8`, accent
  `#8057DD`, text `#17131F`, secondary `#777080`.
- Accent = user-chosen app colour. Default lavender follows the theme
  (`#A98BFF` dark, `#8057DD` light) for selection, primary actions, and
  the selected tab — never a full-screen wash.
- Home storage card uses the elevated surface in both themes; real
  totals only, no invented quota.
- Bottom bar: floating pill, current tabs Home / Cloud drive / Media /
  Menu, accent selected pill, 48dp targets.
- Search: rounded pill on Home and Cloud.
- Home: four equal-width chips Favourites / Videos / Offline / Recent
  fill the row. Videos / Photos / New folder tiles sit after storage
  and chips, above Recent. Recent strip uses real channel dates.
- Cloud drive: segmented category pills, rounded breadcrumb/sort bar,
  same file and folder cards as Home.
- Media: elevated header, segmented year/month/place filters, timeline
  list of real photos and videos.
- Menu: elevated profile card with real name and storage totals, one
  grouped shortcut card (Transfers, Storage overview, Auto backup,
  Recent, Starred, Offline files, Cleanup). Settings heading once.
- Settings: grouped cards Appearance / Account / Security / Phone
  storage / Permissions / About / Danger zone. Theme selector is
  System / Light / Dark. No language picker. No duplicate Auto backup
  or Storage shortcuts inside Settings.
- Transfers: elevated header with real queue/history counts, stacked
  Pause / Cancel all controls, accent progress, Completed and Failed
  history.
- Login / API setup: theme canvas and surface card, no glow wash.
  Number-first sign-in stays; first-time api_id/api_hash stays.
- Lock: fingerprint first, medium Unlock, PIN behind Use PIN, circular
  logo. Theme surfaces; lock logic unchanged.
- Dialogs and the + New sheet use rounded theme surfaces. Empty and
  loading states use an outline icon on an elevated circle, no glow.
- Cancelled auto-backup items are skipped on later runs until the phone
  file changes. Manual upload of the same file stays allowed.
- Radius: cards 20dp, storage 24dp, search/nav 28dp, chips full.
- Motion: 150–250ms colour/press transitions; list appear stays instant.
- English only. Circular logo unchanged. Theme Light / Dark / System.
- Type: Material 3 roles on the platform sans (Roboto). No downloadable
  fonts — the app must work offline, and a bundled family adds size and
  license work. File names ellipsize on one line; rows stay thumbnail
  left, name + size/date right, “On phone” inline.

## Step 2 polish (phone-test 1.1.0)
Keep Home / Cloud drive / Media / Menu. Compact file rows at large font,
no mid-extension wraps, tab switches replace the previous screen, upload
banner stays in flow, lists pad above the + FAB, empty leftover
“Auto Backup” folder is dropped when per-source backup folders exist.
- Platform sans (Roboto) with Material 3 sizes/weights. No bundled font.
- File rows: 56dp thumbnail left, name 1–2 lines ellipsized with the
  extension kept together, size/date/On phone on one meta line.
- One outlined 24dp icon set, same stroke weight, no mixed filled glyphs.
- Settings, Transfers, Downloads, and Auto backup each have one Menu entry.

## Data safety
UI update plus restore-on-login. Existing channel files are listed, never
re-uploaded, moved, or deleted. One matching storage channel binds
automatically. Several channels with files ask the user. Auto Backup
folders are rebuilt from captions only when this phone has no folders yet.
