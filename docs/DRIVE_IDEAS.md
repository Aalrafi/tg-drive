# TG Drive — ideas roadmap (from Google Drive / MEGA / Dropbox patterns)

Ideas only; no assets, code, or branding copied. Keep lightweight, no clutter.
Implemented in 0.9.7: multi-select bulk actions, duplicate finder + large
files cleanup, Downloads section with on-phone badge, kill switch.

## Later, in rough priority order
- **Offline files**: pin files for offline; today Downloads already covers
  the visible-copy case, so this is mostly a label/filter.
- **Trash with 30-day restore**: needs a trash channel or message-move
  design; delete is permanent today and labelled as such.
- **Versions**: keep old copies when a file is re-uploaded with the same
  name; needs version metadata synced in the channel.
- **Activity log**: per-file upload/download/delete history (Transfers
  history is the seed).
- **Smart search**: filter by type/size/date/folder in search; name search
  only today, deliberately simple.
- **Rename file**: not honestly supported today — the document file name
  in Telegram cannot be edited in place (caption edit would not rename
  the file), so rename is skipped rather than faked. A future option is
  re-upload under a new name + delete old, with clear labelling.
- **Folder/star sync** across reinstall via a metadata message in the
  private channel.
- **Share links**: only with a real, revocable design; no fake links.
