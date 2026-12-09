<div align="center">

# FeiWen (飞文)

**A clean, ad-free, high-craft local music & video player for Android phones, tablets, and car head units.**

[![Latest Release](https://img.shields.io/github/v/release/xfkw/FeiWenPlayer-Releases?label=Download%20Latest&style=for-the-badge&color=ff2d55)](https://github.com/xfkw/FeiWenPlayer-Releases/releases/latest)

![Android](https://img.shields.io/badge/Android-10%2B-3ddc84?style=flat-square&logo=android&logoColor=white)
![Size](https://img.shields.io/badge/Size-~10%20MB-blue?style=flat-square)
![No Ads](https://img.shields.io/badge/No%20Ads-No%20Login-orange?style=flat-square)
![Languages](https://img.shields.io/badge/ZH%20%7C%20EN%20%7C%20JA%20%7C%20KO-4%20Languages-purple?style=flat-square)

[中文文档](./README.md) · [Privacy Policy](./PRIVACY_POLICY.md) · [Third-Party Notices](./THIRD_PARTY_NOTICES.md)

</div>

---

## Highlights

- **All-in-One Local Media**: Plays lossless audio (`FLAC`, `APE`, `ALAC`, `WAV`, `DSF`, `OPUS`, `WMA`, `M4A`, `MP3`) and videos (`MP4`, `MKV`, `MOV`, `WebM`, `AVI`, `RMVB`) powered by **AndroidX Media3 + Jellyfin FFmpeg Decoder**.
- **Dedicated Automotive Cockpit Mode**: Auto-activates on car head units and large tablets (phones stay in mobile UI even in landscape). Includes **2 layouts** (*Aurora Split* & *Obsidian Night*), **6 color palettes**, spinning vinyl cover art, left/right swipe track switching, up/down swipe volume control, and a bottom FFT music-reactive visualizer.
- **Zero Clutter**: No ads, no splash promos, no login required.
- **4 Languages & 5 Themes**: Instant switching across **简体中文 / English / 日本語 / 한국어** and 5 handcrafted themes.
- **Dual Distribution Channels**:
  - `github` APK: Supports silent startup update checks (with "Skip This Version" memory) & certificate-verified in-app APK updates.
  - `play` AAB: Google Play compliant bundle without `REQUEST_INSTALL_PACKAGES`.

## Permissions & Open Source Compliance

- `RECORD_AUDIO` is used solely to read the active playback session's FFT spectrum in Car Mode (`Visualizer(audioSessionId)`). No microphone audio is ever recorded.
- See [PRIVACY_POLICY.md](./PRIVACY_POLICY.md) and [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md) for full details on LGPL-2.1+ FFmpeg attribution and third-party metadata.

## Official Signing Fingerprint (SHA-256)

```
6C02809A63E016898D82789726C7EAB440D826EE53093B664E4D47B71F8BE2AF
```
