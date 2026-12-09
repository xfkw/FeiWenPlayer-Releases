# 第三方开源组件与隐私合规声明 (Third-Party Notices)

本应用 **飞文 (FeiWen)** 使用了以下第三方开源软件与公开接口服务：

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
- **悬浮窗权限**（`SYSTEM_ALERT_WINDOW`）：仅在用户主动开启「应用外全局悬浮胶囊」时申请使用。

## 3. 在线元数据与版权说明

- 在线歌词搜索与同步由开放歌词数据库 **LRCLIB** (`https://lrclib.net`) 提供；专辑封面补全通过公开 **iTunes Search API** (`https://itunes.apple.com`) 检索展示。
- 用户可在「设置 → 在线歌词与封面补全」中随时关闭上述联网功能。歌词及专辑封面版权归原著作权人或唱片发行方所有，仅限个人学习与本地管理展示。
