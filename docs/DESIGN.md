# TG Drive Design System (1.1.0, 2026-12-27)

Direction: MEGA structure mixed with Google Drive layout ideas. No copied
code, assets, or branding. Anti-slop rules stay: no decorative wash, no
placeholder destinations, colour only where it means something.

## Tokens
- Light canvas `#F6F7F9`, white cards, hairline `#E4E7EC`, ink `#111318`,
  secondary `#5F6775`, chip `#EEF1F5`.
- Dark canvas `#0C0D12`, cards `#14161D`–`#1A1C24`, text `#F4F5F8`,
  secondary `#A8ADB8`, chip white 8%.
- Accent = user-chosen app colour (default `#7C5CFF`) for selection,
  primary actions, and the selected tab — never a full-screen wash.
- Home storage card stays dark in both themes; real totals only.
- Bottom bar: Drive-like light/dark surface, MEGA four tabs
  (Home / Cloud / Media / Menu), accent selected pill, 48dp targets.
- Search: Drive-like rounded pill on Home and Cloud.
- Home: MEGA chips + Drive recent strip from real channel dates.
- Radius: cards 20dp, storage 24dp, search/nav 28dp, chips full.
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
