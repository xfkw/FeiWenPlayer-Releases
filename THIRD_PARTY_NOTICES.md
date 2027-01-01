# 第三方开源组件与合规声明 (Third-Party Open-Source Notices)

**飞文播放器（FeiWen Player，`com.lumen.player`）** 主体应用为免费专有软件（详见 [LICENSE](LICENSE)），应用中使用了以下第三方开源软件组件。我们向所有开源社区作者致以诚挚感谢。

---

## 1. LGPL 动态链接 / 库组件合规声明（LGPL-2.1+ / LGPL-2.0）

本应用以**未经修改的官方二进制构件（Maven Central 原版依赖）**形式使用了以下 LGPL 组件，未对其源代码做任何修改：

1. **Jellyfin Media3 FFmpeg Audio Decoder & FFmpeg**
   - Maven 构件：`org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1`
   - 许可证：GNU Lesser General Public License v2.1 or later ([LGPL-2.1+](https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html))
   - 上游源码仓库与构建脚本：https://github.com/jellyfin/jellyfin-androidx-media
   - FFmpeg 上游项目源码：https://ffmpeg.org/download.html
   - 动态库替换说明（LGPL-2.1 第 6 条）：该组件在 APK 的 `lib/arm64-v8a/` 与 `lib/armeabi-v7a/` 目录下以独立共享动态库（`libffmpegJNI.so` 等）打包。用户可根据 LGPL-2.1+ 条款，从上述上游仓库编译兼容版本的动态库，使用标准 Android 打包工具（如 `apktool` / `zip` + `apksigner` 自签名）替换 APK 中对应的 `.so` 文件以供个人使用与调试。（注：自签名后的安装包与官方发布证书指纹不同，将无法直接覆盖官方签名包或使用官方通道覆盖自更新。）

2. **jump3r（纯 Java LAME MP3 编码器移植版，用于视频提取 MP3 与铃声裁剪）**
   - Maven 构件：`io.github.raphimc:jump3r:1.0.6`
   - 许可证：GNU Lesser General Public License v2.0 ([LGPL-2.0](https://www.gnu.org/licenses/old-licenses/lgpl-2.0.html))
   - 上游源码仓库：https://github.com/RaphiMC/jump3r

---

## 2. Apache License 2.0 开源组件

以下组件均遵循 [Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0)：

- **AndroidX Core / Activity / Lifecycle / DocumentFile / Palette / Room (`2.6.1`) / DataStore (`1.1.1`)** — Copyright (c) The Android Open Source Project
- **Jetpack Compose (`2024.09.03` BOM)** — Copyright (c) The Android Open Source Project
- **AndroidX Media3 ExoPlayer / Session / UI / Common (`1.5.1`)** — Copyright (c) The Android Open Source Project
- **Kotlin Standard Library / Coroutines / Kotlinx Serialization (`1.7.3`)** — Copyright (c) JetBrains s.r.o.
- **OkHttp (`com.squareup.okhttp3:okhttp:4.12.0`)** — Copyright (c) Square, Inc.
- **Coil (`io.coil-kt:coil-compose:2.7.0`, `coil-video:2.7.0`)** — Copyright (c) Coil Contributors
- **SMBJ (`com.hierynomus:smbj:0.13.0`, SMB2/SMB3 局域网 NAS 客户端)** — Copyright (c) Jeroen van Erp (`@hierynomus`)
- **Android Desugar JDK Libs (`com.android.tools:desugar_jdk_libs:2.0.4`)** — Copyright (c) The Android Open Source Project

---

## 3. 隐私、在线服务与无预置音源声明

- **零麦克风权限**：本应用通过 Media3 `AudioProcessor` 直接读取播放管线内解码后的 PCM 数据计算 FFT 频谱，**不声明、不申请 `RECORD_AUDIO` 权限**。
- **匿名服务心跳与崩溃诊断**：GitHub 直装版默认开启匿名心跳与崩溃上报（仅使用可随时重置的应用内随机标识 `dev_<UUID>`，不读取 `ANDROID_ID`、IMEI、MAC 或广告 ID），用户可随时在 **「设置 → 隐私与诊断」** 中一键关闭或重置匿名 ID。完整字段与说明见 [PRIVACY_POLICY.md](PRIVACY_POLICY.md)。
- **在线歌词与封面版权**：可选的在线歌词匹配（LRCLIB 等）与封面补全（iTunes Search API / MusicBrainz / Cover Art Archive 等）均可在设置中关闭；检索到的歌词与封面图像版权归原著作权人所有，仅限个人本地曲库展示。
- **零预置音源声明**：本应用与官方发布仓库**不内置、不托管、不推荐任何第三方在线音源清单或内容脚本**。自定义插件功能仅提供带公网 HTTPS / SSRF 防护的空白脚本运行沙箱，用户需自行承担导入及使用第三方脚本的版权与安全责任。
