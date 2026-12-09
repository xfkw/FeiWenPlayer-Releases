# 第三方开源组件与隐私合规声明 (Third-Party Notices)

本应用 **飞文 (FeiWen)** 使用了以下第三方开源软件，并可由用户自行配置公开可访问的元数据服务：

## 1. 开源组件

- **AndroidX / Jetpack Compose / Media3 / Room / DataStore / Palette**
  - License: Apache License 2.0
  - Copyright (c) The Android Open Source Project
- **Jellyfin Media3 FFmpeg Decoder (`org.jellyfin.media3:media3-ffmpeg-decoder`) & FFmpeg**
  - License: GNU Lesser General Public License v2.1 or later (LGPL-2.1+)
  - Source Repository: https://github.com/jellyfin/jellyfin-androidx-media
  - FFmpeg Project: https://ffmpeg.org/
- **Coil (`io.coil-kt:coil-compose`, `coil-video`)**
  - License: Apache License 2.0
- **OkHttp (`com.squareup.okhttp3:okhttp`)**
  - License: Apache License 2.0
- **Kotlinx Serialization (`org.jetbrains.kotlinx:kotlinx-serialization-json`)**
  - License: Apache License 2.0

## 2. 权限与隐私说明

- **存储 / 媒体读取权限**（`READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE`）：仅用于扫描、管理及播放用户本地设备中的音视频文件。
- **音频频谱读取权限**（`RECORD_AUDIO`）：仅在车机模式下通过 Android 系统 `Visualizer(audioSessionId)` API 读取播放器自身音频会话的 FFT 频谱数据，用于驱动底部可视化波浪动效；**本应用不会录制、保存或上传任何麦克风环境音频**。若拒绝该权限，车机界面仍可正常播放音乐并自动降级为平滑动画。
- **悬浮窗权限**（`SYSTEM_ALERT_WINDOW`）：当前版本未使用，不申请该权限。

## 3. 在线元数据与版权说明

- 可选的在线歌词与专辑封面匹配，仅访问**用户自行配置且公开可访问**的元数据服务；本应用不预置、不推荐、不托管任何内容源或曲库，相关功能均可在「设置」中关闭或不配置。
- 媒体地址仅由用户自行配置；本应用不提供任何绕过授权或付费机制的能力，与任何第三方内容平台不存在关联、授权或合作关系。
- 歌词及专辑封面等内容的版权归原著作权人或发行方所有，仅限用户对其合法取得的内容进行个人本地管理与展示。
- 文档与页面中的曲目名称、歌词、封面均为界面演示占位内容，不对应真实作品；提及的第三方名称与商标仅用于说明兼容性，权利归各自所有者。
- 使用者应确保内容来源合法并遵守所在地区法律法规及相关服务条款。权利人或平台如需调整，可通过 [GitHub Issues](https://github.com/xfkw/FeiWenPlayer-Releases/issues) 联系处理。
