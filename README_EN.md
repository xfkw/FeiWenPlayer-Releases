<div align="center">

# FeiWen (飞文)

**A clean, ad-free local & Home NAS music and video player for Android phones, tablets, and car head units.**

[![Official Website](https://img.shields.io/badge/Website-xfkw.github.io-1d1d1f?style=for-the-badge)](https://xfkw.github.io/FeiWenPlayer-Releases/)
[![Latest Release](https://img.shields.io/github/v/release/xfkw/FeiWenPlayer-Releases?label=Download%20Latest&style=for-the-badge&color=ff2d55)](https://github.com/xfkw/FeiWenPlayer-Releases/releases/latest)

![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white)
![Size](https://img.shields.io/badge/Size-~11%20MB-blue?style=flat-square)
![No Ads](https://img.shields.io/badge/No%20Ads-Zero%20Preset%20Sources-orange?style=flat-square)
![License](https://img.shields.io/badge/License-Freeware-orange?style=flat-square)
![Languages](https://img.shields.io/badge/ZH%20%7C%20EN%20%7C%20JA%20%7C%20KO-4%20Languages-purple?style=flat-square)

[中文文档](./README.md) · [Privacy Policy](./PRIVACY_POLICY.md) · [Third-Party Notices](./THIRD_PARTY_NOTICES.md) · [License](./LICENSE)

</div>

---

## Highlights

- **All-in-One Local & LAN Media**: Plays lossless audio (`FLAC`, `APE`, `ALAC`, `WAV`, `DSF`, `OPUS`, `WMA`, `M4A`, `MP3`) and videos (`MP4`, `MKV`, `MOV`, `WebM`, `AVI`, `RMVB`) from local storage or **WebDAV / SMB2 / SMB3 Home NAS** (credentials encrypted via Android Keystore `AES-GCM`).
- **Adaptive Landscape & Car UI**: Auto-adapting left navigation rail, dual-pane dashboard, and full-stage vinyl / 3D cover flow across phones, tablets, and automotive head units.
- **Zero Clutter & Zero Preset Sources**: No ads, no splash promos, no user accounts, and no bundled or hosted third-party audio source manifests.
- **4 Languages & 5 Themes**: Instant switching across **简体中文 / English / 日本語 / 한국어** and 5 handcrafted themes.

## Permissions, Privacy & Open-Source Compliance

- **System Requirements**: Android 8.0+ (`minSdk 26`, `arm64-v8a` / `armeabi-v7a`).
- **Zero Microphone Permission**: Audio FFT visuals are computed directly from decoded PCM inside the Media3 pipeline. **`RECORD_AUDIO` is never declared or requested.**
- **Optional Permissions**: `SYSTEM_ALERT_WINDOW` is requested only when you enable the desktop floating playback capsule; `REQUEST_INSTALL_PACKAGES` (direct-APK flavor only) is used for signature-verified self-updates.
- **Transparent Diagnostics**: Direct-APK builds enable anonymous heartbeat & crash diagnostics (`v.exdnd.com`) by default using a random, resettable app UUID (`dev_...` — **never** `ANDROID_ID`, IMEI, or ad IDs). You can turn off diagnostics or reset the anonymous ID at any time under **Settings → Privacy & Diagnostics**.
- **License & LGPL-2.1+ Attribution**: FeiWen is proprietary freeware (see [LICENSE](./LICENSE)). Third-party libraries — including unmodified `org.jellyfin.media3:media3-ffmpeg-decoder` (`LGPL-2.1+`) and `jump3r` (`LGPL-2.0`) — remain under their respective open-source licenses; see [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md) and [PRIVACY_POLICY.md](./PRIVACY_POLICY.md) for full disclosures and LGPL dynamic library replacement instructions.

## Official Signing Fingerprint (SHA-256)

```
6C02809A63E016898D82789726C7EAB440D826EE53093B664E4D47B71F8BE2AF
```
