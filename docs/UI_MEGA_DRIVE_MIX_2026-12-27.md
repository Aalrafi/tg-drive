# TG Drive UI proposal — MEGA + Google Drive mix (2026-12-27)

Owner request: a more beautiful UI using MEGA and Google Drive as layout
references only. No copied code, assets, or branding. Existing users come
first: login with their own Telegram API must bring files and history back
from the same private storage channel. Nothing deleted, moved, or re-uploaded.

## Mix (ideas only)

From MEGA:
- Four real tabs: Home / Cloud / Media / Menu
- Quick chips: Favourites, Videos, Offline, Recent
- Chronological Media grid
- Pin folder to Home
- Menu: profile, real storage total, Transfers / Offline / Cleanup / Settings
- Clean light and dark surfaces

From Google Drive:
- Persistent search pill at the top of Home and Cloud
- Suggested / recent files on Home (real channel dates, no mock rows)
- Folder cards, list/grid toggle, breadcrumb inside a folder
- Colourful file-type tiles
- Storage card with real totals (no invented quota)
- New FAB / New button

Skipped (clutter or not built): Chat, VPN, Pass, contacts, achievements,
Shared placeholder, Trash placeholder.

## Visual system

- Light canvas `#F6F7F9`, white cards, hairline `#E4E7EC`, ink `#111318`
- Dark canvas `#0C0D12`, cards `#16171F`
- Accent remains the user colour (default `#7C5CFF`), used for selection
  and primary actions only
- Circular TG Drive logo unchanged
- English only
- Bottom bar: Drive-like light/dark surface, MEGA four tabs, accent selected
  pill, 48dp targets
- Search: Drive-like rounded pill
- Home storage: MEGA-like dark card with real totals
- No looping animation; keep 1.0.8 tab/scroll performance work

## Frozen systems

Upload/download, auto-backup dedupe, Pause/Cancel/Off, app lock
(fingerprint first, PIN behind Use PIN), circular logo, English only,
no placeholder options.

## Existing-user restore

After login with the user's own `api_id` / `api_hash`:

1. Discover private channels titled `TeleDrive Next Storage`,
   `TG Drive Storage`, or `TG Drive Storage - …`
2. Prefer the channel that already holds files
3. One clear winner → bind automatically and list every file
4. Several channels with files → ask; never merge or delete
5. Never create a new channel when an existing storage channel is found
6. File history = channel messages (name, size, date, caption labels)
7. Recent = newest channel files
8. If this phone has no folders yet, rebuild Auto Backup folders from
   caption source labels only (local metadata; cloud files stay put)
9. Stars stay local to the phone (they were never stored in the channel)

## Implementation plan

1. Restore the missing `core:telegram` module so login and listing work
2. Harden restore decisions with unit tests
3. Apply the mixed UI on login, Home, Cloud, Media, Menu, and the tab bar
4. Keep list virtualization and memoized filters for ~400 files
5. Leave iPhone / web / Mac for a later request

## Out of scope this PR

Platform ports, trash/restore, share links, folder sync of user-created
folders that were never written to the channel.
