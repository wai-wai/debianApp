# debian-app 3.5.118（versionCode 409）

## 本版重点：LanPortal 共享文件夹媒体预览页一键 DLNA 投屏 + 接收端 1.0.3 图片投屏

### 1. 主 App LanPortal 投屏桥接与 API
- 新增 `LanCastBridge`：复用 `DlnaSender` / `CastService`，SSDP 发现（最多等待 3s，15s 短缓存，`refresh=1` 强制刷新）过滤带 `avControlUrl` 的设备并按 UDN 去重；`startCast` 只接受服务端缓存设备 UDN（缓存未命中强制刷新一次，绝不接受客户端传入的 location / URL），校验低电保护（`PowerGuard.castBlockedByPower`）与已有投屏会话，生成 32 位随机 hex 只读 token，构造直连 URL `http://<lanIp>:<portalPort>/castmedia/<token>/<urlEncoded filename>`（TTL 6 小时），调用 `CastService.startCastDirect`，并在会话结束时清理 token。
- `LanPortal.Host` 新增 `castDevices / castStart / castStatusJson / castStop`；`MainActivity` 全部实现并委托 `LanCastBridge`。
- 新增同源 Basic 鉴权接口：
  - `GET /api/cast/devices?refresh=1`：返回发现设备的 `name / ip / udn / model`。
  - `POST /api/cast/start`：只接受相对文件路径 + 服务端缓存设备 UDN + 可选 `startMs`（图片强制 0，钳制 0~24h）；只允许共享目录内普通文件，拒绝空路径/反斜杠/NUL/前导斜杠/`../`/`/./`/尾部 `/..`、回收站与上传目录、符号链接、canonical 越界；按扩展名识别视频 / 音频 / 图片，不支持格式返回 415 与中文说明；低电或已有投屏会话返回 409 明确中文拒绝。
  - `GET /api/cast/status`：返回 `{ok,active,owned,direct,device,deviceIp,state,stateText,title,posMs,durMs,lastError,tokenValid}`，其中 `owned` 表示当前会话是否属于内网共享文件投屏（`lanportal://cast`）。
  - `POST /api/cast/stop`：仅停止本桥接发起的共享文件投屏；若当前是 maccms 等其它投屏会话返回 409「当前投屏不是内网共享文件会话，未停止」。
- 新增免 Basic 的只读 token 媒体端点 `GET/HEAD /castmedia/<token>/<filename>`：仅局域网客户端（loopback/私网/链路本地）、仅当前投屏文件、仅有效随机 token；路径必须正好两段，禁止列举/穿越/其它文件；支持 HEAD、Range（206/416）、Content-Type、Content-Length、Accept-Ranges；投屏停止或超时会话后 token 立即失效（404）。
- `CastService` 新增「直连 URL 模式」：`startCastDirect(...)` / `EXTRA_DIRECT` / `EXTRA_MIME`，跳过 `CastMediaProxy`，仍完整走 `DlnaSender`、GENA 订阅、轮询、通知栏控制与低电联动；该模式禁用 maccms 自动连播/下一集（通知隐藏「下一集」，`handleNaturalEnd` 直接以 `completed` 结束），页面来源标记 `lanportal://cast` 用于会话归属判断；诊断升级为「投屏诊断（3.5.118）」，直连模式下代理端口显示「直连 URL（内网共享文件）」；`DlnaSender` 按 MIME 生成 DIDL `imageItem.photo` / `audioItem.musicTrack` / `videoItem`。新增 `stopForBridge()` 供桥接停止。
- `LanPortal` 视频/音频/图片预览页新增「📺 投屏到电视」卡片：打开设备列表（名称/IP，`localStorage` 记住上次设备）、开始投屏（音视频带当前 `currentTime*1000` 作为起始进度，投屏时暂停本地预览）、显示「正在投屏到 X（IP） · 状态/进度」与停止按钮、1.5s 轮询状态、结束/错误中文提示；图片页提示需 `AgentOS 投屏 1.0.3+` 或支持图片的 DLNA 设备。

### 2. 接收端「AgentOS 投屏」1.0.3 图片投屏
- 辅助仓 `cast-receiver`：`CastSession` 新增 `isImage`；`DidlParser.isImage` 识别 DIDL `imageItem` / `object.item.photo`、`protocolInfo` 含 `image/` 或 URI 扩展名 `jpg/jpeg/png/webp/gif/bmp`；图片会话跳过 prepare/play/pause/seek，位置/时长返回 0，状态机与 MediaSession 沿用。
- `PlayerActivity` 新增黑底全屏 `ImageView`（`FIT_CENTER` 居中完整显示）；后台线程下载（连接 8s / 读取 12s 超时、最大 48 MB、`inJustDecodeBounds` 校验），按屏幕尺寸 2 的幂次 `inSampleSize` 采样解码防 OOM；成功 `onPlayerPrepared` → `PLAYING`，失败 Toast「图片加载失败：…」→ `STOPPED` 并延迟返回。
- `GetProtocolInfo` Sink 新增 `image/webp`、`image/gif`、`image/bmp`（已有 jpeg/png）；`GetTransportInfo` / `GetPositionInfo` / MediaSession 元数据正常。
- 构建：APK `6,934,925 B`，SHA-256 `a9dc349c754c6b74d7cac872e8ec04e84e7e97b9a2d2ef8c6dd87a19399cf35e`，versionCode 4 / versionName 1.0.3；tag `castreceiver-v1.0.3`，Release `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.3`，匿名下载哈希校验通过。

### 3. AVD 端到端验证（`emulator-5554` Android 15 + 测试壳 `3.5.118-emu` + 真实接收端 1.0.3）
- 测试壳 `LanPortalTest`（8088，stub Host 指向共享目录）发现 3 台设备（AVD `AgentOS 投屏`、另一接收端、`PC-Mock-DMR`）。
- 视频直连：`demo-video.mp4`（80s，1,266,214 B）→ AVD 真实接收端 `PLAYING`；停止后 token 立即 404。音频：`demo-audio.wav` `startMs=2000` 正常 Seek，4s 自然播完走 `completed`（即使自动连播偏好开启也不自动连播）；20s 音频 `startMs=5000` 状态 `posMs≈7000`。
- 图片：JPEG（1280x720）、PNG（1080x1080）、WebP（1280x822）、BMP（640x480）、GIF（640x480）全部解码 `PLAYING` 并截图确认黑底全屏居中完整显示；`bad.jpg` 错误图片触发「图片加载失败：不是有效的图片文件」→ `STOPPED`，主端会话以 `interrupted` 结束；SOAP `GetTransportInfo/GetPositionInfo/GetProtocolInfo` 与 `dumpsys media_session` 正常。
- token 访问控制：无/错 token → 404；有效 token 换其它文件名 → 404；`/castmedia/<token>/../demo-audio.wav` → 403；HEAD 200、Range `bytes=0-99` → 206 且实际内容 100 B；`start` 路径穿越 → 400「路径不允许」、`notes.txt` → 415 中文提示、重复 start → 409。
- 投屏互斥：通过测试壳 `SiteView` + PC 侧测试页向 `PC-Mock-DMR` 发起 maccms 投屏期间，`/api/cast/start` 返回 409「已有投屏会话进行中，请先停止当前投屏」，`/api/cast/stop` 返回 409「当前投屏不是内网共享文件会话，未停止」，maccms 会话保持不受影响。
- 低电联动（直连模式）：直连投屏中模拟 `level 9 / unplug / status 1` 立即停止投屏并释放资源；低电期间 `/api/cast/start` 返回 409「低电量保护中，已暂停投屏…」；`dumpsys battery reset` 后恢复。
- 预览页 UI（无头 Edge CDP，412x915 移动视口 + Basic 头）：视频页点击「投屏到电视」→ 发现设备 → 选 AVD → 设 `currentTime=3` 开始 → 页面显示「正在投屏到 AgentOS 投屏（10.0.2.15） · 缓冲中/正在播放 · 00:03 / 01:20」、本地预览暂停、`localStorage` 记住设备、停止恢复本地；图片页自动选中上次设备、显示 1.0.3+ 提示、投 `photo.jpg` 显示「正在播放」、停止恢复；截图 `artifacts/cast118-test/07-ui-video-casting.png`、`08-ui-image-casting.png`；无设备时显示「未发现投屏设备，请确认电视与手机在同一局域网…」中文提示。
- 回归：`DlnaSender` / `CastService` 既有视频/音频路径未改；本轮未重跑完整 DASH/FLV/MKV 与 autoplay 全量用例（接收端 1.0.3 视频/音频/字幕路径未改动，`CastService` 直连分支不影响 maccms 代理分支；五号机夜间回归统一补测）。

### 4. 构建与限制
- clean 构建 409 / 3.5.118：`191,991,063 B`，SHA-256 `d574a59163fe8fafb681e9ff0b397905931d9882f9a6747376b27f41914cdcb8`，12 卷 + `apk-manifest.json`，本机重组校验一致。
- AVD 测试壳无 `MainActivity`，真实主 App 的 `MainActivity` Host 实现已编译通过，页面 UI 与路径校验通过测试壳（同源代码 `LanCastBridge` / `CastService` / `LanPortal`）验证，真机 `MainActivity` 低电/宿主路径留五号机夜间回归。
- Android 15 后台 Activity 启动限制（BAL）：接收端 App 在后台时系统会拦截 `PlayerActivity` 启动，图片投屏前需先打开「AgentOS 投屏」主界面；电视盒子/Android TV 常驻前台不受影响。
- 单机 AVD 上两个 App 无法同时处于前台，接收端进入缓存后 SSDP 发现可能短暂为空（测试壳前台运行时正常发现）；真实手机+电视/盒子跨设备不受此影响。
- 图片 GIF 仅静态显示首帧；五号机 `2020ba9a` 本版仍离线，3.5.111~3.5.118 真机回归待夜间补测。

## 发布记录

- 代码提交：`010f34f`（`feat(cast): 3.5.118 LanPortal 共享文件夹媒体预览一键 DLNA 投屏 + 只读 token 直连媒体端点 + CastService 直连 URL 模式`，6 files changed +893/-31，新增 `LanCastBridge.java`）
- Tag：`v3.5.118`（annotated，已推送 origin master）
- Gitee Release：ID `1530797`，https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.118
- 附件（15）：`v3.5.118.zip`、`v3.5.118.tar.gz`（源码归档）+ `apk-manifest.json`（id 4407789）+ `apk.part0`~`apk.part11`（id 4407737/4407738/4407740/4407743/4407746/4407749/4407759/4407761/4407762/4407764/4407769/4407770）
- 匿名逐卷校验：`artifacts/_verify_35118.log`，12 卷大小与 SHA-256 全部 `True`，重组总大小 191,991,063 B、完整 SHA-256 `d574a59163fe8fafb681e9ff0b397905931d9882f9a6747376b27f41914cdcb8` 一致，`all_ok True`；下载校验副本 `artifacts/apk-parts-3.5.118-dl/`
- 旧附件清理：Gitee 仓库 1 GB 附件配额所限，通过编辑页删除 v3.5.117 的 13 个 APK 附件（id 4406466/4406469/4406471/4406473/4406480/4406483/4406485/4406492/4406495/4406498/4406500/4406506/4406507），v3.5.117 仅保留 `v3.5.117.zip`、`v3.5.117.tar.gz`，本地备份 `artifacts/apk-parts-3.5.117/` 保留；`artifacts/_del_35117.log`、`artifacts/_upload_35118.log`、`artifacts/_upload_35118_manifest.log` 存证
- 分卷：`artifacts/apk-parts-3.5.118/`（12 卷 + `apk-manifest.json`，`_split_35118.py` 校验 recombine True）
- 接收端辅助仓：`cast-receiver` commit `9f87f7e`、tag `castreceiver-v1.0.3`，Release ID `1530766`，APK `AgentOS-CastReceiver-1.0.3.apk`（6,934,925 B，SHA-256 `a9dc349c754c6b74d7cac872e8ec04e84e7e97b9a2d2ef8c6dd87a19399cf35e`），匿名下载校验 `artifacts/_verify_cast103.log` 全部通过
- 文档：`README.md` P234、`tools/roadmap-remaining.md` 行 88、`tools/casting-research.md` 第 14 节、`dist/app-update.json`、`tools/night-regression-3.5.118.md/.ps1`
