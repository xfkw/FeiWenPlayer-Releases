# Privacy Policy — FeiWen (飞文播放器)

_Last updated: 2026-12-09_

**FeiWen** ("the App") is an offline-first local audio and video player developed by **DingDongGe** (`@xfkw`). We respect your privacy and do not operate user accounts, tracking analytics, or advertising SDKs.

## 1. Information We Access Locally

- **Local Media Access** (`READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`): Used solely to scan, organize, edit metadata, and play audio/video files stored locally on your device. Your media library stays strictly on your device.
- **Audio Session Spectrum** (`RECORD_AUDIO`): Used exclusively in Automotive Cockpit mode via Android's `android.media.audiofx.Visualizer(audioSessionId)` API to read real-time FFT frequency data of the App's own playback session for the bottom ambient visualizer. **FeiWen never records, stores, or transmits microphone room audio.**
- **Floating Overlay** (`SYSTEM_ALERT_WINDOW`, optional): Requested only if you explicitly enable the system-wide floating playback capsule.

## 2. Optional Network Requests

- **Version Updates** (GitHub APK channel only): Checks `xfkw/FeiWenPlayer-Releases` for new releases and verifies APK signing certificates before installation.
- **Online Lyrics & Album Artwork** (optional, enabled by default and toggleable in **Settings**): Queries **LRCLIB** (`https://lrclib.net`) for synced lyrics and **iTunes Search API** (`https://itunes.apple.com`) for missing album cover art using track title/artist metadata.

## 3. Data Sharing & Retention

- We do not collect, sell, or share personal data with third-party advertisers or data brokers.
- Cached lyrics and artwork thumbnails are stored locally in the App's private database and can be cleared anytime from **Settings**.

## 4. Contact

For privacy or compliance inquiries, please open an issue at https://github.com/xfkw/FeiWenPlayer-Releases/issues.
