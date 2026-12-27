# TG Drive

A personal Android cloud drive that stores your files in your own private Telegram channel, using the official TDLib. Unofficial third-party client, not affiliated with Telegram.

Developed with AI, guided by Abdullah Al Rafi.

## Use your own Telegram API

TG Drive ships with **no API credentials**. Every user brings their own:

1. Go to https://my.telegram.org and create an app to get your `api_id` and `api_hash`.
2. Install TG Drive, enter your own `api_id` / `api_hash`, then log in with your phone number.
3. The app creates a private storage channel in your account. Your files stay in your Telegram account only.

Never share your `api_hash`, OTP, or Telegram password with anyone.

## Features

- Upload/download original-quality photos, videos and documents (up to 2 GB per file)
- Folders, search, sort, grid/list, Media timeline, Starred, Recent
- Auto backup from gallery folders with duplicate protection
- Background uploads with Pause / Cancel / Off controls
- Downloads saved once to `Download/TG Drive`, "On phone" badges
- App lock: fingerprint first, PIN behind "Use PIN"
- Light/dark themes, colour options

## Build

Requirements: JDK 17+, Android SDK 37, TDLib 1.8.72 native libraries for arm64-v8a (build from https://github.com/tdlib/td).

Release signing uses your own keystore via environment variables `TGDRIVE_KEYSTORE` and `TGDRIVE_KEY_PASSWORD`.

## Licence

MIT - see LICENSE.
