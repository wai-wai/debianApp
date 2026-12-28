# debian-app 3.5.119（versionCode 410）

## 本版重点：LanPortal 投屏完整遥控面板（暂停/继续/Seek/音量/静音/切换设备/刷新恢复）+ 接收端 1.0.4 GIF 动画与图片拟合切换

### 1. 主 App 代码

- `CastService.java`：`Snapshot` 增 `volume/volumeKnown/canSeek/canPause/canVolume`；实例字段 `volume/volumeKnown/posGuardUntil/posGuardMs`；`beginSession` 重置音量与进度锁；`onCastStarted` 刷新音量（图片直连跳过）；新增 `ControlOutcome` 与 `controlForBridge(action, hasPos, posArg, volumeSet, volumeDelta, muteTarget)` — 主线程校验仅 `active && device != null && directMode && lanportal://cast`，异步调用 `DlnaSender.pause/play/seek/getVolume/setVolume/setMute`，成功后回主线程同步 `state/posMs/volume/volumeKnown/muted/lastError/notifyState/updateNotification`（15s 超时中文错误）；图片拒绝 pause/resume/seek，无 `rcControlUrl` 拒绝音量/静音；Seek 成功设置 2.5s 进度保护窗（防止接收端异步生效期间轮询/GENA 回跳）；`adjustVolume` 同步快照；诊断标题「投屏诊断（3.5.119）」。
- `LanCastBridge.java`：`statusJson` 增 `deviceName/paused/playing/positionMs/durationMs/canSeek/canPause/canVolume/volume/volumeKnown/muted/mime/image`；新增 `ControlResult` 与 `control(...)`（无会话/非直连/非 LanPortal 返回 409 中文错误，DLNA 失败 502，图片不支持 409）；修复启动宽限仅对「新 Service 尚未处理 start Intent（无标题）」生效，已结束/失败会话立即 `owned=false/tokenValid=false` 并清 token，避免短暂误判；成功日志 `lan cast control action=... ok=... err=...`。
- `LanPortal.java`：`Host` 增 `castControl(...)`；新增同源 Basic 鉴权 `POST /api/cast/control`（`action=pause|resume|toggle|seek|volume|mute`；`seek` 兼容 `posMs/positionMs` 0~24h；`volume` 支持 `volume/value` 0~100 或 `delta/step` -100~100；`mute` 支持 `muted/mute` 1/0/true/false/on/off，缺省翻转；未知动作 400；成功返回 `{ok:true,action,message,status}`）；`/api/cast/status` 字段补齐、`/api/cast/stop` 保持；`castUiHtml` 重写为 3.5.119 完整遥控面板：进度条（`input` 节流 Seek、`change` 立即提交）、当前/总时长、暂停/继续、停止、音量−/静音/音量+（按 `canVolume/volumeKnown` 显隐与显示百分比）、切换设备（保留当前进度，缓存设备优先填充避免首次为空）、1.5s 轮询、刷新按 status `owned` 自动恢复面板、投屏中本地视频暂停并拦截本地 `play()` 事件提示「投屏中已暂停本地视频；停止投屏后可继续本地播放」、停止恢复本地预览并提示「已停止投屏，本地预览已恢复」、失败中文提示；图片页仅状态/停止/切换设备。
- `MainActivity.java`：匿名 `Host` 实现 `castControl`，其余同源委托 `LanCastBridge`。
- `app/build.gradle.kts`：versionCode `410` / versionName `3.5.119`。

### 2. 接收端辅助仓 `cast-receiver` 1.0.4

- `PlayerActivity.kt`：`LoadedImage`（bitmap/drawable/width/height/animated）与 `imageFitCrop`；下载后按 GIF87a/GIF89a 魔数识别，Android 9+（API 28+）使用 `ImageDecoder.decodeDrawable` 解码 `AnimatedImageDrawable`（按屏幕宽高 2 次幂目标尺寸限幅、`REPEAT_INFINITE`、intrinsic 尺寸校验）循环播放，失败回退 `BitmapFactory` 静态 Bitmap；Android 8 及以下走 `BitmapFactory` 静态首帧；JPEG/PNG/WebP/BMP 沿用采样解码与 `bad.jpg` 失败提示/回退；UA `AgentOSCastReceiver/1.0.4`。
- 图片页 OK/中心键在「适应屏幕 FIT_CENTER」与「裁切铺满 CENTER_CROP」间切换并显示中文 OSD「图片显示：… / 按遥控器 OK 键切换『适应屏幕 / 裁切铺满』」；换图自动重置 FIT_CENTER；图片模式隐藏 bottomBar，MENU/INFO/UP 仅显示当前模式提示，播放/暂停与方向键不干扰图片，BACK 保持两段退出。
- `app/build.gradle.kts` versionCode 5 / 1.0.4；`README.md` 与 `docs/VERIFY.md` 增 1.0.4 说明与验证记录。
- 构建：APK `6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，versionCode 5 / versionName 1.0.4。
- 辅助仓：commit `f6d4ede`、tag `castreceiver-v1.0.4`（已推 origin master）、Release `1531110`，https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.4；附件 `AgentOS-CastReceiver-1.0.4.apk`（id 4408678）/`RELEASE_NOTES.md`（4408668）/`SHA256SUMS.txt`（4408670）/`VERIFY.md`（4408672），匿名下载与哈希校验 `artifacts/_verify_cast104.log` 全部通过。

### 3. 验证（AVD `emulator-5554` Android 15 + 测试壳 `3.5.119-emu` + 真实接收端 1.0.4 + PC Mock DMR + 无头 Edge）

- **视频面板 UI E2E**（412x915 移动视口；`artifacts/cast119-test/ui-e2e.json`、`ui-e2e-rerun.log`）：本地播放 3.4s 开始投屏 → 本地暂停（`localPaused:true`），面板「正在投屏到 AgentOS 投屏（10.0.2.15） · 正在播放 · 00:07 / 01:20」、滑条 max 80000、音量 30%；投屏中调用本地 `play()` 被暂停并提示「投屏中已暂停本地视频；停止投屏后可继续本地播放」；暂停 → `PAUSED_PLAYBACK/paused:true`、按钮「继续」；暂停态拖动 Seek 到 30000（input+change）→ `positionMs=30000`、时间 `00:30 / 01:20`、消息「已调整进度」；继续 → `PLAYING 30000`；音量+ 30→35、静音/取消静音 `muted` true/false 与按钮文案同步；停止 → 面板隐藏、消息「已停止投屏，本地预览已恢复」、本地自动续播（`localPaused:false, t:9.6`）、会话清空。
- **刷新恢复与切换设备**：API 重新 `start(startMs=30000)` 后整页刷新 → 自动恢复面板（`00:33 / 01:20`、滑条 33000、暂停/停止/音量三键/切换设备 3 项、本地暂停）；选择 `uuid:mock-dmr-111` 切换 → status/UI `PC-Mock-DMR`、消息「已切换到 PC-Mock-DMR，从 00:33 继续播放」、面板显示 `PC-Mock-DMR（192.168.0.63） · 正在播放 · 00:33`，随后停止清理会话。
- **图片页**：`photo.jpg` 投屏 → 面板「正在投屏到 AgentOS 投屏（10.0.2.15） · 正在播放」，进度条/暂停/音量控件全部隐藏，停止/切换设备可见（首次打开即含当前设备与其它设备 3 项，缓存优先填充已生效），刷新自动恢复同样面板，停止隐藏并清理。
- **API 手测**：视频 `toggle / seek posMs=30000 / toggle / volume delta=10 / volume volume=20 / mute muted=1 / mute muted=0 / resume / pause` 全部 `ok:true` 且 status 同步；未知 `action` → 400「不支持的控制动作，仅支持 pause/resume/toggle/seek/volume/mute」；图片 `pause`/`seek` → 409「图片投屏不支持暂停/继续」「图片投屏不支持调整进度」，status `image:true,canSeek:false,canPause:false,canVolume:false,volume:-1,volumeKnown:false`；音频 `demo-audio20.wav startMs=5000` → PLAYING 5000/20000，pause 后 seek 12000 保持 12000，resume 后 13000，停止正常（`audio-regression.log`）。
- **访问控制与 token 回归**（`api-access.log`、`token-regression.log`）：`SiteView` maccms 投屏（测试页投 `PC-Mock-DMR`）期间 `/api/cast/status` 返回 `active:true,owned:false,direct:false,canSeek:false,canPause:false,canVolume:false`；无 Basic `/api/cast/control` → 401 HTML；Basic `action=pause` → 409「当前投屏会话不属于内网共享文件投屏，无法控制」；`/api/cast/stop` → 409「当前投屏不是内网共享文件会话，未停止」且原会话保持 PLAYING；直连会话 `/castmedia/<token>/<file>`：无 Basic HEAD 正确 token 200 `Content-Length 1266214`、Range `bytes=0-99` → 206 且 100 B、错 token 404、换文件名 notes.txt 404、`..%2fnotes.txt` 403、start notes.txt 415；停止后 status inactive。
- **接收端 1.0.4**：`animated.gif`（GIF89a，320x240，8 帧，23,354 B，8 GCE；生成器 `artifacts/cast119-test/GifGen.java`）→ 日志 `image decoded animated=true src=23354B out=320x240`、`image loaded 320x240 animated=true`；间隔 700ms 两张截图 `03-gif-anim-fit.png`（#8 红底）/`04-gif-anim-second.png`（#5 蓝底）哈希不同确认动画；旧单帧 `photo.gif`（1 GCE）静态显示 `animated=false` 正常；`KEYCODE_DPAD_CENTER` → 日志 `image fit mode=CENTER_CROP`，截图 `05-gif-crop-osd.png` 显示裁切放大画面 + OSD，1.2s 后 `06-gif-crop.png` 为裁切 GIF，再按恢复 `FIT_CENTER`；格式回归 `photo.jpg/photo.png/photo.webp/photo.bmp/photo.gif/animated.gif` 全部 `PLAYING`（`image-format-regression.log`）；`bad.jpg` 失败后主端状态 `active=false, owned=false, tokenValid=false, lastError=接收端已停止播放` 并清空会话。
- **截图**：`artifacts/cast119-test/01-ui-video-controls.png`、`02-ui-video-paused.png`、`03-ui-video-refresh-restored.png`、`04-ui-video-switched-mock.png`、`05-ui-image-controls.png`、`01-gif-frame-a.png`/`02-gif-frame-b.png`、`03-gif-anim-fit.png`、`04-gif-anim-second.png`、`05-gif-crop-osd.png`、`06-gif-crop.png`。

### 4. 构建与限制

- clean 构建：`gradlew.bat -p D:\work\virtual -I D:\work\virtual\artifacts\_build35119.gradle clean assembleDebug --offline --console=plain`（BUILD SUCCESSFUL，1m39s）；APK `app-debug.apk` version 3.5.119 / 410，`192,007,451 B`，SHA-256 `05b3e89c10ea4b7f982f954d9a2be90a5f691c2065babc912f47aea09d47da90`；分卷 `artifacts/apk-parts-3.5.119/`（12 卷 + `apk-manifest.json`，`_split_35119.py` 校验 recombine True）。
- AVD 测试壳无 `MainActivity`，真实主 App 的 `MainActivity` Host 实现已编译通过，页面 UI/控制链路以同源代码测试壳验证；真机 `MainActivity` Host、真实电视/盒子遥控面板、低电/息屏与通知权限留五号机夜间补测。
- 音量 ± / 静音依赖接收端 RenderingControl 兼容性：AVD 真实接收端与 Mock DMR 均通过；部分通用电视/盒子可能未实现 RenderingControl 或返回未知音量（页面隐藏数字/返回中文 409），验收以状态/停止/暂停/Seek 为主并如实记录兼容差异。
- Android 15 BAL 导致 AVD 上图片投屏前需先让接收端 `MainActivity` 前台；单机前台竞争时 SSDP 发现依赖测试壳前台刷新；真实手机 + 电视/盒子不受此影响。
- Android 8 及以下 GIF 静态首帧兜底未在低版本真机单独复测；五号机 `2020ba9a` 本版仍离线，3.5.111~3.5.119 真机回归待夜间补测。

## 发布记录

- 代码/文档提交：`af6582b`（`feat(cast): 3.5.119 LanPortal cast remote control panel + receiver 1.0.4 GIF/fit toggle`，11 files changed +799/-29，新增 `tools/night-regression-3.5.119.md/.ps1`）
- Tag：`v3.5.119`（annotated，已推送 origin master）
- Gitee Release：ID `1531163`，https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.119
- 附件（15）：`v3.5.119.zip`、`v3.5.119.tar.gz`（源码归档）+ `apk-manifest.json`（id 4408850）+ `apk.part0`~`apk.part11`（id 4408860/4408865/4408871/4408873/4408879/4408884/4408891/4408895/4408898/4408903/4408906/4408907）
- 匿名逐卷校验：`artifacts/_verify_35119.log`，12 卷大小与 SHA-256 全部 `True`，重组总大小 192,007,451 B、完整 SHA-256 `05b3e89c10ea4b7f982f954d9a2be90a5f691c2065babc912f47aea09d47da90` 一致，`all_ok True`；下载校验副本 `artifacts/apk-parts-3.5.119-dl/`
- 旧附件清理：Gitee 1 GB 附件配额所限，通过 v3.5.118 编辑页删除 13 个 APK 附件（manifest id 4407789 + part0~11 id 4407737/4407738/4407740/4407743/4407746/4407749/4407759/4407761/4407762/4407764/4407769/4407770），v3.5.118 仅保留 `v3.5.118.zip`、`v3.5.118.tar.gz`，本地备份 `artifacts/apk-parts-3.5.118/` 保留；`artifacts/_del_35118.log`、`artifacts/_upload_35119_{a,b,c}.log` 存证
- 分卷：`artifacts/apk-parts-3.5.119/`（12 卷 + `apk-manifest.json`，`_split_35119.py` 校验 recombine True）
- 接收端辅助仓：`cast-receiver` commit `f6d4ede`、tag `castreceiver-v1.0.4`，Release ID `1531110`，APK `AgentOS-CastReceiver-1.0.4.apk`（6,937,789 B，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`），匿名下载校验 `artifacts/_verify_cast104.log` 全部通过
- 文档：`README.md` P235、`tools/roadmap-remaining.md` 行 89/后续候选、`tools/casting-research.md` 第 14 节、`dist/app-update.json`、`tools/night-regression-3.5.119.md/.ps1`
- 校验备注：`_verify_cast104.py` 针对 1.0.4 文档用词「图片体验」与 API 资产无 `size` 字段已适配；接收端 Release 额外由 Gitee 自动生成 `castreceiver-v1.0.4.zip/.tar.gz`。