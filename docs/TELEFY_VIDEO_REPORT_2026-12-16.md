# Telefy Cloud video report (2026-12-16)

Source: Facebook reel by Agent Hunter, posted 2026-12-15, 128s, Bengali promo.
Method: downloaded video, extracted frames every 3s, read on-screen text/subtitles,
attempted voiceover transcription (partial). Ideas only — no code/assets copied.

## What they claim
- 87,033 files, 32 folders, all in own Telegram account, phone stays light.
- Phone storage 95% full (102/107 GB) yet files live in Telegram.
- "Bishal update": own music player, cloud gallery, private share link, folder re-sync.

## Screens / UI seen
- Home: greeting + name + avatar, search "files, photos, people", black Telefy Cloud
  card (Connected to Telegram, file/folder count, Upload/Folder/refresh), Folders
  horizontal cards (490), Private Vault card (E2E encrypted, PIN), Library list
  (Photos & videos, Music, People grouped by face, Starred), On this device chips
  (Images/Videos/Audio counts), Phone storage bar. Bottom pill nav: Home, Files,
  Telegram-plane centre, Search, grid/apps.
- Cloud overview: by type Photos 14,744 (25.1GB), Videos 1,858 (79.2GB), Audio,
  Documents, APKs, Archives, Other with %; Largest folders list.
- Cloud tab: coloured folder grid, top icon row (search/gallery/music/sort/list/more),
  + FAB, folder colours, "Synced to phone" badge.
- Sync dialog: Two-way sync (recommended) vs Download only; "Nothing is ever deleted
  on either side". Synced folder appears in Internal Storage/Telefy/<folder> in file manager.
- Cloud gallery: 16,616 items, All/Photos/Videos tabs, month sections (December 2026),
  masonry grid.
- Music: search songs/artists/albums; Songs/Albums/Artists/Folders/Playlists tabs;
  album art grid; library 353→375 songs; full player (dark, cover, seek, shuffle/repeat,
  like), "Now playing - Telefy Cloud".
- Settings: Show file extensions, Use recycle bin (30 days), Confirm before deleting,
  App lock (fingerprint/face/screen lock), Private Vault (E2E, PIN, recovery key,
  auto-lock), Share links (copy, see downloads, turn off), Upload on Wi-Fi only,
  Folder sync section. Silver Glass theme mentioned.
- Style: light silver-glass, white rounded cards, black pill buttons/nav, colourful
  folder tiles, clean typography. Music player dark.

## Vs TG Drive 0.9.8
Same: Telegram storage, folders+colours, storage overview by type/largest, gallery
thumbnails, starred, app lock, themes/colours, Wi-Fi-only backup, downloads badge.
Telefy has, we don't: music player (albums/artists/playlists/stream), cloud gallery
month masonry at 16k scale (our listing cap 5000), two-way folder sync to real phone
folder, private E2E share links with download counts/revoke, recycle bin 30d,
People face grouping, APK/Archive categories, phone-storage bar, search people.
We have, not shown there: kill switch, multi-select bulk, cleanup duplicates/large,
background upload queue pause/resume, auto backup folder, Bangla UI, colour presets.

## Worth adding (ranked for Rafi)
1. Music player (stream from cloud, albums/artists) — big visible win.
2. Recycle bin 30 days — safety.
3. Folder sync two-way — powerful but storage/battery cost, careful.
4. Cloud gallery month view + raise 5000 cap with paging/index.
5. Share links — needs backend/encryption design, risky; later.
6. People face grouping — heavy ML, skip for now.
