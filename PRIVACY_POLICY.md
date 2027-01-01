# 飞文播放器隐私政策 / Privacy Policy — FeiWen Player

**适用版本**：v1.3.50 及后续版本 ｜ **更新日期**：2027-01-01 ｜ **生效日期**：2027-01-01  
**开发者**：DingDongGe / 叮咚哥（GitHub：`@xfkw`） ｜ **包名**：`com.lumen.player`

飞文播放器（下称“本应用”）是一款面向个人用户的免费本地及家庭局域网音视频播放工具，无需注册账号，不接入任何第三方商业广告或第三方追踪统计 SDK。为保证完整透明，本政策如实说明本应用在本机处理的数据、默认或按需发起的联网请求及您的控制权。

---

## 一、在您设备本地处理的信息

- **本地音视频媒体库**：用于在本机扫描、分类、编辑标签、音视频裁剪/转码（视频提取 MP3、铃声剪辑）与播放。您的本地媒体文件和曲库列表**不会**上传至我们的服务器。
- **音频律动频谱（无录音权限）**：直接从本机播放管线解码后的 PCM 音频流中实时计算 FFT 频谱，**不申请 `RECORD_AUDIO`（麦克风录音）权限**，绝不采集任何环境声音。
- **歌单、播放记录与本地缓存**：保存在本机应用私有目录，且已禁用系统自动云备份（`android:allowBackup="false"`）。
- **家庭 NAS 凭据（WebDAV / SMB2 / SMB3）**：服务器地址保存在本机；您填写的 NAS 账号密码及收藏流地址均使用 **Android Keystore 硬件级密钥（`AES/GCM/NoPadding`）加密存储于本机**，凭据仅在直连您本人配置的精确主机、端口与协议时发送给您的 NAS。

---

## 二、发送到我们服务器（`v.exdnd.com`）的信息

在 GitHub / 官网直装渠道中，本应用**默认开启**基础匿名心跳与崩溃诊断（Google Play 渠道构建默认关闭），您可随时在应用内关闭：

| 功能 | 传输的数据字段 | 用途 |
| --- | --- | --- |
| **匿名设备心跳**（每 5 分钟一次，仅 HTTPS） | 应用内随机生成的匿名标识 `deviceId`（格式 `dev_<随机UUID>`，**不读取 `ANDROID_ID`、IMEI、MAC 地址或 OAID/GAID 广告标识**）、`appVersion`、`versionCode`、`deviceModel`（机型）、`manufacturer`（厂商）、`androidVersion`、`sdkInt`、`packageName`、`deviceType`（`phone` / `car`） | 统计在线版本分布、下发版本公告与安全风险提示 |
| **网络基础信息** | 请求时的公网 IP 地址及服务端据此临时解析的粗粒度地区 | 基础网络通信、速率限制与粗粒度地域统计 |
| **未捕获崩溃上报**（仅发生闪退时，仅 HTTPS） | 上述随机匿名 `deviceId`、`appVersion`、`deviceModel`、异常类名 `type`（≤60 字符）、异常摘要 `message`（≤500 字符）及截断堆栈 `stack`（≤2000 字符，不含本地曲库清单） | 定位与修复闪退故障 |
| **服务提示下行** | 接收公告消息、更新提示或问题插件风险提示（注：客户端仅作文字提示展示，**不会**远程强制锁死本机播放或静默禁用功能） | 故障告知与版本维护提示 |
| **版本更新检查**（仅直装渠道） | 请求 `https://v.exdnd.com/feiwen/version.json` 及 GitHub Releases 接口获取最新版本号、安装包地址与 SHA-256 校验值 | 检测新版本并在安装前核验官方签名证书 |

- **如何关闭或重置标识**：打开应用 **「设置 → 隐私与诊断」**，即可随时**一键关闭**心跳与崩溃诊断上报，或点击 **「重置匿名 ID」** 立即销毁旧标识并生成全新的随机 UUID。

---

## 三、第三方网络服务（按功能触发）

本应用在纯离线环境下可正常播放本地媒体。启用下列功能时，本应用会直接请求对应第三方服务（接收方将看到您的连接 IP 地址、User-Agent 与相应查询词）：

1. **在线歌词与封面自动补全**（可在 **「设置」** 中随时关闭）：
   - 当本地音频缺失歌词或封面时，发送曲目的**歌曲名、歌手名**（及可用的专辑名、时长）至 **LRCLIB**（`lrclib.net`）、**Apple iTunes Search API**（`itunes.apple.com`）、**MusicBrainz / Cover Art Archive**（`musicbrainz.org` / `coverartarchive.org`），以及回退源 **网易云音乐**（`music.163.com`）与 **酷我音乐**（`kuwo.cn`）进行匹配，结果缓存在本机。
2. **自定义在线音源插件**（仅直装渠道保留空白沙箱能力，**零预置音源**）：
   - 本应用及官方仓库**不内置、不托管、不自动同步任何默认第三方音源清单或脚本**。
   - 仅当您自行填入自定义 HTTPS 订阅地址或从本机导入 `.js` 脚本并确认安装后，插件才会在内置公网 DNS / SSRF 防护（拦截环回、局域网与云元数据地址）的沙箱内运行，并直接连接该脚本所指向的第三方服务器。第三方脚本访问的服务不受我们控制，请仅使用您信任且合法合规的来源。
3. **网络广播电台**（仅在主动打开「电台播客」页时）：
   - 从社区开源电台目录 **radio-browser.info** 镜像获取电台分类与列表，播放时直连所选电台自身的流媒体地址。
4. **静态语料与首次默认偏好同步**：
   - 通过 **GitHub**（`xfkw.github.io`、`raw.githubusercontent.com`）及 **jsDelivr CDN**（`cdn.jsdelivr.net`、`fastly.jsdelivr.net`）拉取静态陪伴提示语（`whispers.json`）、歌曲故事（`song_stories.json`）或首次安装默认偏好（`settings.json`，仅首次安装生效一次，不会覆盖本机设置或注入音源地址）。

---

## 四、系统权限说明

| 权限名称 | 具体用途 |
| --- | --- |
| `READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` / `READ_MEDIA_VISUAL_USER_SELECTED` / `READ_EXTERNAL_STORAGE` | 扫描、整理与播放设备本地存储中的音频和视频文件 |
| `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下，`maxSdkVersion="28"`） | 在旧版系统上导出视频转 MP3、铃声裁剪结果或管理本地媒体 |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 用于上述更新检查、歌词封面补全、局域网 NAS、电台及可选诊断 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `WAKE_LOCK` | 保障息屏与后台持续播放音视频 |
| `POST_NOTIFICATIONS` | 显示系统媒体播放控制通知（含澎湃 OS 超级岛媒体按钮）与更新下载状态 |
| `REQUEST_INSTALL_PACKAGES`（仅 GitHub 直装渠道声明） | 下载新版安装包并校验官方签名证书 SHA-256 一致后，调起系统安装界面 |
| `SYSTEM_ALERT_WINDOW`（悬浮窗，默认不申请） | 仅在您于设置中主动开启「桌面悬浮灵动岛（播放胶囊）」时引导授权，用于在桌面显示迷你播放状态与切歌按钮 |

---

## 五、传输安全、数据保留与您的权利

- **传输安全与明文流量说明**：心跳上报、崩溃上报与远程插件清单/脚本下载均强制要求 `HTTPS` 并禁止协议降级重定向。直装渠道为兼容用户自建局域网 HTTP WebDAV NAS、部分传统 HTTP 广播电台流及用户自导插件接口，允许发起明文 HTTP 连接；连接非 HTTPS 第三方地址时链路未加密，请仅在可信网络下连接可信地址。
- **数据保留与不共享承诺**：我们不出售、不出租用户信息，不向任何广告商或数据经纪商共享数据。服务端匿名诊断与心跳日志仅用于故障排查与基础版本统计，定期清理超期日志。
- **数据控制与删除请求**：您可随时在应用内关闭上报、重置随机匿名 ID、清除缓存或卸载应用（卸载即清除全部本机私有数据）。如需请求删除服务端与您当前匿名 `dev_...` ID 关联的崩溃记录，或有任何隐私与合规疑问，请通过下方公开渠道反馈（提交公开 Issue 时请勿附上个人敏感隐私信息）。

---

## 六、联系方式 / Contact

- **GitHub Issues**：https://github.com/xfkw/FeiWenPlayer-Releases/issues

---

## English Summary

**FeiWen Player** (`com.lumen.player`), developed by **DingDongGe** (`@xfkw`), is an offline-first freeware local & LAN media player with no user accounts, no ad SDKs, and no third-party tracking SDKs.

1. **Local-Only Media & Encryption**: Your local audio/video files and playlists never leave your device. Audio spectrum visuals are computed directly from decoded PCM (`RECORD_AUDIO` is **never** requested). Home NAS (WebDAV / SMB2 / SMB3) credentials are encrypted on-device with the **Android Keystore (`AES-GCM`)**.
2. **Anonymous Heartbeat & Crash Diagnostics (`v.exdnd.com`)**: Enabled by default on direct-APK builds (disabled by default on Google Play builds) and **toggleable anytime in Settings → Privacy & Diagnostics**. Uses only a random, user-resettable app UUID (`dev_...` — **never** `ANDROID_ID`, IMEI, MAC, or advertising IDs), app version, device model/OS version, and truncated crash stack traces over HTTPS every 5 minutes / on crash. Server-side advisory notices never forcibly lock local playback.
3. **Zero Preset Audio Sources**: Neither the App nor the official release repository bundles, hosts, or auto-syncs any third-party online music source scripts. External JS plugin support (direct-APK builds only, guarded against SSRF) runs strictly on scripts or HTTPS manifests explicitly configured or imported by the user.
4. **Optional Third-Party Requests**: Missing lyrics/artwork lookup (LRCLIB, iTunes Search, MusicBrainz/Cover Art Archive, NetEase/Kuwo fallback — toggleable in Settings), community radio directory (`radio-browser.info`, only when opening Radio), and static corpus/update checks via GitHub & jsDelivr (`xfkw.github.io`, `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `fastly.jsdelivr.net`).
5. **Permissions**: Media storage read/write for local playback & audio tools; `SYSTEM_ALERT_WINDOW` only if you enable the floating desktop capsule; `REQUEST_INSTALL_PACKAGES` (direct-APK flavor only) for signature-verified self-updates.
6. **Contact**: https://github.com/xfkw/FeiWenPlayer-Releases/issues
