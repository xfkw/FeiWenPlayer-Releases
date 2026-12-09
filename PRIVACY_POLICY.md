# Privacy Policy — FeiWen (飞文播放器)

_Last updated: 2026-12-10_

**FeiWen** ("the App") is an offline-first local audio and video player developed by **DingDongGe** (`@xfkw`). We respect your privacy and do not operate user accounts, tracking analytics, or advertising SDKs.

## 1. Information We Access Locally

- **Local Media Access** (`READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`): Used solely to scan, organize, edit metadata, and play audio/video files stored locally on your device. Your media library stays strictly on your device.
- **Audio Session Spectrum** (`RECORD_AUDIO`): Used exclusively in Automotive Cockpit mode via Android's `android.media.audiofx.Visualizer(audioSessionId)` API to read real-time FFT frequency data of the App's own playback session for the bottom ambient visualizer. **FeiWen never records, stores, or transmits microphone room audio.**
- **Floating Overlay** (`SYSTEM_ALERT_WINDOW`): Not requested or used in the current release.

## 2. Optional Network Requests

- **Version Updates** (GitHub APK channel only): Checks `xfkw/FeiWenPlayer-Releases` for new releases and verifies APK signing certificates before installation.
- **Online Lyrics & Artwork Metadata** (optional, user-configurable and toggleable in **Settings**): Queries publicly accessible metadata services that the user chooses to configure, using local track title/artist metadata to match synced lyrics and album artwork. No media content, catalogue, or content source is bundled with the App.
- **User-Configured Media Addresses** (optional, inactive unless configured by the user): The App may access publicly accessible media addresses supplied by the user themselves. The App does not preconfigure, recommend, host, or distribute any content source, and provides no capability to bypass authorization or payment mechanisms. All online capabilities can be turned off or left unconfigured in **Settings**.

## 3. Data Sharing & Retention

- We do not collect, sell, or share personal data with third-party advertisers or data brokers.
- Cached lyrics and artwork thumbnails are stored locally in the App's private database and can be cleared anytime from **Settings**.

## 4. Copyright & Compliance

FeiWen is a **local media playback and library management tool only**. It does not provide, host, distribute, or preload any music, video, lyrics, or cover art, and contains no built-in content catalogue. Media files remain on the user's device. The App is not affiliated with, authorized by, or partnered with any third-party content platform.

Users are solely responsible for ensuring that any content they play and any service they configure is lawfully obtained and used in compliance with applicable laws and the terms of the relevant services. Track names, lyrics, and artwork shown in documentation or product pages are illustrative placeholders and do not correspond to real works. Third-party names and trademarks are used solely to describe compatibility and remain the property of their respective owners. Rightsholders or platforms requesting adjustment or removal may contact us via the address below.

## 5. Contact

For privacy or compliance inquiries, please open an issue at https://github.com/xfkw/FeiWenPlayer-Releases/issues.
