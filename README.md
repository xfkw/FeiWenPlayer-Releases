<div align="center">

# 飞文 · FeiWen

**一个好看、好用、没有广告的本地与家庭 NAS 音视频播放器**

把手机、平板与车机里的歌和视频，用最舒服的方式放出来。

[![官方发布页](https://img.shields.io/badge/%E5%AE%98%E6%96%B9%E5%8F%91%E5%B8%83%E9%A1%B5-xfkw.github.io-1d1d1f?style=for-the-badge)](https://xfkw.github.io/FeiWenPlayer-Releases/)
[![下载最新版](https://img.shields.io/github/v/release/xfkw/FeiWenPlayer-Releases?label=%E4%B8%8B%E8%BD%BD%E6%9C%80%E6%96%B0%E7%89%88&style=for-the-badge&color=ff2d55)](https://github.com/xfkw/FeiWenPlayer-Releases/releases/latest)

[🌐 官方介绍与下载页](https://xfkw.github.io/FeiWenPlayer-Releases/) · [📦 GitHub Releases](https://github.com/xfkw/FeiWenPlayer-Releases/releases/latest) · [隐私政策](./PRIVACY_POLICY.md) · [开源组件声明](./THIRD_PARTY_NOTICES.md) · [English](./README_EN.md)

![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white)
![Size](https://img.shields.io/badge/%E5%AE%89%E8%A3%85%E5%8C%85-%E7%BA%A6%2011%20MB-blue?style=flat-square)
![No Ads](https://img.shields.io/badge/%E6%97%A0%E5%B9%BF%E5%91%8A-%E9%9B%B6%E9%A2%84%E7%BD%AE%E9%9F%B3%E6%BA%90-orange?style=flat-square)
![License](https://img.shields.io/badge/License-Freeware-orange?style=flat-square)
![Languages](https://img.shields.io/badge/%E4%B8%AD%20%7C%20EN%20%7C%20%E6%97%A5%20%7C%20%ED%95%9C-4%20%E7%A7%8D%E8%AF%AD%E8%A8%80-purple?style=flat-square)

</div>

---

## 为什么选飞文？

- 🎧 **本地 + 家庭 NAS 一站通吃**：支持本机存储以及家庭 **WebDAV / SMB2 / SMB3** 局域网无损串流（凭据经 Android Keystore `AES-GCM` 硬件加密保存在本机）。
- 🚗 **手机 / 平板 / 车机全场景横屏自适应**：横屏自动切换为左侧大字号导航栏 + 双栏仪表盘首页 + 全尺寸黑胶/3D 唱片流播放舞台。
- 🚫 **干净纯粹**：无广告、无开屏、无需注册登录，**不内置任何默认在线音源**。
- 🪶 **轻巧全能**：安装包约 11 MB，内置 Media3 + FFmpeg 软解、10 段均衡器、人声消除、视频提取 MP3 与铃声裁剪。
- 🎨 **高颜值与零麦克风频谱**：5 套主题、封面动态流光、直接从解码 PCM 提取真实 FFT 频谱（**无需录音权限**）。
- 🔒 **签名防篡改校验**：应用内更新下载后自动核对官方签名证书 SHA-256 指纹。

---

## 🎵 音频与视频能力

- **无损与主流音频直播**：`FLAC` `APE` `ALAC` `WAV` `DSF` `OPUS` `WMA` `M4A` `MP3` 等免转码播放。
- **歌词与封面补全（可选）**：本地 `.lrc` 与内嵌封面优先；缺失时可选通过 **LRCLIB**、**iTunes Search API**、**MusicBrainz / Cover Art Archive** 等补全（可在设置中随时关闭）。
- **影院级本地视频**：支持 `MP4` `MKV` `MOV` `WebM` `AVI` `RMVB`，多音轨/字幕切换、手势调光调音/上下滑切视频、长按 2 倍速、画中画小窗与后台听音。
- **5 套主题 & 4 种语言**：经典随身听 / 液态玻璃 / 动态暖调 / 云母高光 / 电光霓虹；**简体中文 · English · 日本語 · 한국어** 即时切换。

---

## 📱 兼容性、权限与隐私说明

- **系统要求**：Android 8.0 及以上（`minSdk 26`，`arm64-v8a` / `armeabi-v7a`）。
- **媒体读取/导出权限**（`READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` / `READ_MEDIA_VISUAL_USER_SELECTED` / `READ_EXTERNAL_STORAGE` / Android 9 及以下 `WRITE_EXTERNAL_STORAGE`）：仅用于扫描、播放本机媒体与导出裁剪音频。
- **无麦克风权限**：频谱动画直接从播放器内部解码后的 PCM 流计算，**不声明、不申请 `RECORD_AUDIO` 权限**。
- **桌面悬浮窗权限**（`SYSTEM_ALERT_WINDOW`，可选）：默认不申请，仅在您主动开启「桌面悬浮灵动岛（播放胶囊）」时引导授权。
- **安装更新包权限**（`REQUEST_INSTALL_PACKAGES`，仅直装渠道）：仅在您确认更新且安装包官方签名证书校验通过后调起系统安装器。
- **联网与匿名诊断说明**：直装版默认开启基于随机可重置匿名 ID（`dev_<UUID>`，**不读取 `ANDROID_ID`、IMEI、MAC 或广告 ID**）的服务心跳与崩溃诊断（连接 `v.exdnd.com` 用于获取公告及排查闪退），您可随时在 **「设置 → 隐私与诊断」** 中一键关闭或重置匿名 ID。完整字段列表请参阅 [PRIVACY_POLICY.md](./PRIVACY_POLICY.md)。

---

## 📜 许可证、开源组件与无预置音源声明

- **使用许可**：本应用主体为免费专有软件（Freeware，供个人免费非商业使用，详见 [LICENSE](./LICENSE)）。
- **LGPL-2.1+ / 开源组件合规**：本应用使用未经修改的 **AndroidX Media3**（Apache-2.0）、**Jellyfin Media3 FFmpeg Decoder / FFmpeg**（[LGPL-2.1+](https://github.com/jellyfin/jellyfin-androidx-media)）、**jump3r**（LGPL-2.0）、OkHttp、Coil、Room、SMBJ 等开源组件；完整清单与 LGPL 动态库替换说明详见 [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)。
- **零预置音源声明**：本应用与本发布仓库**不预置、不托管、不推荐、不自动同步任何第三方在线音源清单或内容脚本**。自定义脚本扩展沙箱（内置公网 HTTPS 与 SSRF 防护）默认为空白，用户需自行对所导入脚本的合法性与版权合规负责。

---

## ⬇️ 下载与官方签名校验

- **[官方发布页（GitHub Pages）](https://xfkw.github.io/FeiWenPlayer-Releases/)** / **[备用发布页](https://v.exdnd.com/feiwen/)**
- **[GitHub Releases 最新版本](https://github.com/xfkw/FeiWenPlayer-Releases/releases/latest)**：下载 `FeiWen-v*-android-release.apk`

官方签名证书 SHA-256 指纹：
```
6C02809A63E016898D82789726C7EAB440D826EE53093B664E4D47B71F8BE2AF
```

---

<div align="center">

**开发者：叮咚哥（`DingDongGe` / `@xfkw`）** · [问题反馈 (GitHub Issues)](https://github.com/xfkw/FeiWenPlayer-Releases/issues)

</div>
