# 飞文 · FeiWen

> 一款极简、高效、高颜值且支持全格式本地音视频的 Android 播放器（Kotlin + Jetpack Compose + Media3 + Jellyfin FFmpeg）。内置 **简体中文 / English / 日本語 / 한국어** 四语切换。

## 下载与更新

- 公开正式发布页：[xfkw/FeiWenPlayer-Releases](https://github.com/xfkw/FeiWenPlayer-Releases/releases)（本仓库为私有源码库）
- 支持在 App 内 **设置 → 关于与在线更新** 自动检测新版本并校验证书后下载安装。
- 作者：叮咚哥（[@xfkw](https://github.com/xfkw)）

## 核心特性

- **iPod touch 极简随身听美学 × 极小不遮挡当前播放显示**：
  - **44dp 极简单行无缝窄条**：在底栏上方无缝嵌入，不遮挡歌单与列表；包含封面/视频微标、滚动标题、视频快捷直达按钮、**环形进度与播放/暂停融合按钮**及下一首按钮（可在设置中开关）。
  - **对称自适应顶部灵动胶囊**：自动读取 `displayCutout.boundingRects` 包裹居中挖孔，左侧显示封面与音/视频类型标识，右侧滚动显示当前歌曲/视频名称与律动波形；支持展开悬浮控制卡、左右滑切歌与**应用外全局悬浮胶囊**。
  - **音频/视频库高亮**：音频列表与视频卡片实时高亮当前播放项目，配合「正在播放」徽章与排序/播放次数统计。
  - **默认沉浸隐藏顶部状态栏**（顶部下拉临时显示时间与信号），可在设置内随时切换。
- **Infuse / IINA 影院级本地视频播放与手势**：
  - 移除繁重外层 dock 框，采用**无外框简洁底部进度条** + **上一个 / 播放暂停 / 下一个** 快捷控制按钮。
  - **三分区竖向滑动手势**：左侧滑亮度、右侧滑音量、**中间区域上下滑动切换上一个/下一个本地视频**。
  - 支持竖屏 / 横屏全屏切换与全系统栏沉浸、画面比例切换（适应 / 铺满 / 拉伸）、防误触锁屏、3.5 秒自动隐藏 HUD、分区双击快进快退 10 秒、长按 2.0x 倍速、画中画（PiP）与**一键后台纯音频听**。
- **全格式本地音视频管理（编辑、重命名与安全删除）**：
  - 基于 AndroidX Media3 + `org.jellyfin.media3:media3-ffmpeg-decoder`，覆盖 `FLAC / APE / ALAC / WAV / OPUS / WMA / DSF / MP3 / M4A` 与 `MP4 / MKV / MOV / WebM / AVI / RMVB`。
  - 支持对任意歌曲/视频进行**标题/歌手/专辑编辑**并可选**同步重命名本地磁盘文件**。
  - 音乐库与视频库均支持按文件夹分组，删除单个文件或**整个文件夹**时明确双选：**「仅从列表中移除」**（可在设置恢复）或 **「永久删除本地文件」**。
- **动态流光、黑胶与 3D Cover Flow**：
  - Android 13+ 原生 **AGSL `RuntimeShader`** 流光背景；专辑 **Cover Flow** 3D 画廊；全屏 **3D 封面滑切** 与 **黑胶唱片动态唱臂**；混合 **LRCLIB + 网易云 + iTunes** 歌词与高清封面。
- **5 套主题与 4 国语言实时切换**：
  - 支持 **iPod 极简 / Apple 液态玻璃 / Google Material 3 / Microsoft Fluent 2 / ByteDance 汽水风**，以及 **简体中文 / English / 日本語 / 한국어** 一键即时切换。

## 构建与安全校验

- 环境要求：JDK 17 + Android SDK 34（minSdk 29 / Android 10+）
- 本地构建 Debug APK：
  ```bash
  ./gradlew assembleDebug
  ```
- 发布版开启 R8 代码混淆/资源压缩、`arm64-v8a` / `armeabi-v7a` 双架构精简，并内置 **APK 签名一致性自检与在线更新安装包证书校验**（禁用明文流量与系统备份导出）。
- 官方 Release 签名证书 SHA-256 指纹：
  `6C02809A63E016898D82789726C7EAB440D826EE53093B664E4D47B71F8BE2AF`
