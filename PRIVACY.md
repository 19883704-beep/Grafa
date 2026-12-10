# Privacy Policy

**Grafeno** is a privacy-first Android video player. Your media library, watch history, and preferences stay strictly on your device.

## 1. Data Collected and Stored Locally

Grafeno stores the following data **exclusively on your device** (inside private Room SQLite and Jetpack DataStore storage):

- Linked folder URIs (Storage Access Framework) and file metadata (title, duration, resolution, container, subtitles, local thumbnail cache).
- Local playback positions and optional watch-time statistics.
- Private Vault status (`isPrivateVault`) for videos you choose to hide behind biometric/device lock.
- Optional user-entered Gemini API key, encrypted on-device with AndroidKeyStore AES-256-GCM.
- Optional local diagnostic error logs (sanitized, opt-in only, and clearable at any time in **Ajustes → Sistema y caché**).

Grafeno contains **no ads**, **no analytics**, and **no telemetry servers**.

## 2. Optional Network Features

All network access is disabled or dormant until explicitly triggered by you:

- **Public Catalog Metadata Lookups** *(optional)*: Queries public metadata endpoints (e.g., AniList, TVMaze, Open Movie/iTunes catalogs) using sanitized title queries when you request metadata or cover art lookup.
- **Bring-Your-Own Gemini API Key** *(optional)*: When configured by you in Settings, metadata identification requests are sent directly from your device to Google's Gemini API using your own key.
- **Public HTTPS Stream Links** *(optional)*: Streams only the HTTPS URLs you explicitly add. Cleartext HTTP and local/private network addresses are blocked.
- **On-Device Subtitle Translation** *(optional)*: Uses Google ML Kit on-device translation models downloaded on demand to translate subtitles locally without sending video content.

## 3. Permissions Used

- `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE` *(API ≤ 32)*: Optional permission requested only if you scan shared gallery folders (`MediaStore`). You may alternatively select individual folders via SAF or individual files via Android's zero-permission Photo Picker.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` + `POST_NOTIFICATIONS` *(API 33+)*: Used only when you enable background audio playback and leave the player with PiP disabled.
- `INTERNET` / `ACCESS_NETWORK_STATE`: Used only for optional metadata/poster lookups, ML Kit model downloads, or explicit HTTPS stream links.
- `VIBRATE`: Used for optional haptic feedback.

## 4. Data Control & Deletion

You can clear cached thumbnails, metadata cache, watch statistics, diagnostic logs, or reset preferences at any time inside Grafeno Settings, or wipe all local data by uninstalling the app.
