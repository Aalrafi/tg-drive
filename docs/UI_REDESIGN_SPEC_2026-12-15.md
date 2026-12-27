# TeleDrive Next — Complete UI Redesign Specification (from Rafi, 2026-12-15)

Objective: redesign to closely match premium cloud-storage reference image. UI/UX only; preserve backend, Telegram API, auth, storage, upload/download, data structures, working features. Do not remove functionality to match reference.

## Design identity
Premium modern cloud storage; professional SaaS; clean typography; rounded cards/buttons; consistent spacing; subtle shadows; colorful file/folder icons; blue/purple branding.
Colors: Primary blue #2563EB, Purple #5145CD, Dark navy #0B1733, Sidebar #111827, Cyan #06B6D4, Light bg #F8FAFC, Card #FFFFFF.
Light workspace + dark navy sidebar on wide/desktop; premium dark navy mobile with blue/cyan accents.

## Branding/header
Cloud logo, TeleDrive wordmark, Next badge blue-purple gradient, avatar, refresh, notification where appropriate. Consistent header.

## Wide layout (tablet/desktop-width Android)
Two-column: left dark sidebar (Logo, My Drive, Shared with me, Recent, Starred, Media, Transfers, Tools, Trash, storage usage), main light workspace (search, notification/profile, page title, primary actions, folder cards, file listing). Note: Recent/Starred/Shared/Trash must be real or honestly marked planned — no fake functionality.

## File manager
Search/filter, grid/list, sort, folder cards, file icons, size/date, context menu, upload/new-folder. Folder categories: General blue, Study purple, Movies red, Series green, Anime orange, Projects blue. Real data only, no fake folders/files.

## Home dashboard
Storage overview (real stats), auto backup status (real), Videos/Photos/Documents/Audio shortcuts, recent files, floating New button.

## Transfers
Active uploads/downloads, progress bars, %, name/size, completed, failed, retry/cancel where supported, empty-state illustrations.

## Shared
Honest: distinguish external-app sharing vs managed share links vs planned. Only supported actions.

## Settings cards
Account, storage overview, auto backup, text size, language, phone storage, clear cache, about, sign out. Preserve functionality.

## Illustrations/icons
Empty folder, uploading, synchronizing, sharing, empty trash. File icons PDF DOC XLS PPT MP4 MKV JPG MP3 ZIP APK. Rounded colorful, vector/SVG-style, no emoji icons.

## Responsive
Wide: sidebar+workspace, file tables, responsive grids. Mobile: compact header, search, stacked cards, horizontal shortcuts, floating New, fixed bottom nav. Tablet: adaptive.

## UX
Hover/press states, consistent buttons, loading skeletons, toasts, confirmation dialogs, helpful empty states, accessible contrast, consistent icon sizing. Avoid excessive animation/effects (also performance: Rafi reported slowness/crashes in 0.6.0).

## Rules
Inspect existing project first; reuse components; don't break auth/storage architecture; no mock data; don't remove features; don't invent functionality; maintain API contracts; all navigation works; test wide+mobile layouts; fix regressions. Prioritize visual consistency, functionality, maintainability.
