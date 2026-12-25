<div align="center">

# FeiWen (飞文)

**A clean, ad-free, high-craft local music & video player for Android phones, tablets, and car head units.**

[![Official Website](https://img.shields.io/badge/Website-xfkw.github.io-1d1d1f?style=for-the-badge)](https://xfkw.github.io/FeiWenPlayer-Releases/)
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

- `RECORD_AUDIO` is used solely to read the active playback session's FFT spectrum in Car Mode (`Visualizer(audioSessionId)`). No microphone audio is ever recorded. `SYSTEM_ALERT_WINDOW` is not requested or used in the current release.
- Optional online capabilities (lyrics/artwork metadata matching, user-configured media addresses) are user-configurable and can be disabled or left unconfigured in **Settings**.
- See [PRIVACY_POLICY.md](./PRIVACY_POLICY.md) and [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md) for full details on LGPL-2.1+ FFmpeg attribution and third-party components.

## Copyright & Compliance

FeiWen is a **local media playback and library management tool only**. It does not provide, host, distribute, or preload any music, video, lyrics, or cover art, and contains no built-in catalogue or content source. Media files stay on the user's device. Online capabilities access only user-configured, publicly accessible addresses or metadata services; the App is not affiliated with, authorized by, or partnered with any third-party content platform, and offers no way to bypass authorization or payment mechanisms.

Track names, lyrics, and artwork shown on the product page are illustrative placeholders and do not correspond to real works. Third-party names and trademarks are used solely to describe compatibility and remain the property of their respective owners. Users are responsible for using only lawfully obtained content and complying with applicable laws and service terms. Rightsholders may request adjustments via [GitHub Issues](https://github.com/xfkw/FeiWenPlayer-Releases/issues).

## Official Signing Fingerprint (SHA-256)

```
6C02809A63E016898D82789726C7EAB440D826EE53093B664E4D47B71F8BE2AF
```
