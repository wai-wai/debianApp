# debian-app 3.5.120（versionCode 411）

## 本版重点：LanPortal 共享文件夹音视频播放列表投屏连播

### 1. 主 App 代码

- `LanCastBridge.java`：
  - 新增 `LAST_END_TTL_MS=30000`、`LastEnd{reason,at,title,path}`；自有 LanPortal 直连投屏结束（`onCastEnded`）后保留短时最近结束记录，`kind` 映射 `completed→completed`、`low_battery→low_battery`、`interrupted→interrupted`、`start_failed→failed`、其余（manual/notification/navigation/auto_next_end）→`stopped`，并取当前 `active` 的 `title/path`；下次成功 `startCast` 清空 `lastEnd`；`startCastDirect` 失败写 `failed`。
  - `Active` / `StartResult` 增 `path/playlistIndex/currentKind/udn`；`startCast(..., portalPort, playlistIndex)` 记录 `rel` 与播放列表下标。
  - `statusJson` 增 `path`、`playlistIndex`（非 active 返回 `""`/`-1`）、`currentKind`、`udn`、`lastEnd`（`owned` 或超过 30s 返回 null）。
  - 修复竞态：CastService 已置 `active=false` 但 `onCastEnded` 尚未写入 `lastEnd` 时，`statusJson` 不抢先清 `active`，避免偶发丢失 completed/stopped 等结束原因。
  - `discover()` 结果为 0 台且已有非空缓存时不覆盖 `cache/cacheDevices`、刷新 `cacheAt` 并返回旧缓存（解决 AVD/后台瞬时 SSDP `IOException` 导致自动连播找不到上次设备）。
- `LanPortal.java`：
  - `Host.castStart` 增 `int playlistIndex`；`/api/cast/start` 解析 `playlistIndex`（兼容 `index`，非法/越界置 `-1`），响应回传 `path/playlistIndex`。
  - `castUiHtml` 自动连播：新增 `autoNextBusy/handledEndAt/autoStartDone/endWaitSince`、`plItems()/plCurIdx()/castMode()/autoNextOn()/castEndText()`、`currentUdn()`；`screenState` 识别 `activeOwned && lastEnd` 且 `lastEnd.path` 与当前 `rel` 一致后调用 `handleCastEnd`（path 不一致视为上一项残留直接返回）；`!owned && !lastEnd` 时短暂保持轮询（5s）防结束回调竞态。
  - `handleCastEnd` 仅在 `lastEnd.reason==='completed'`、path 匹配、非图片、`#autoNext` 勾选时触发：顺序取下一项、列表循环末尾回开头、单曲循环重投当前、随机从非当前项随机（单元素回落当前）；UDN 取 `currentUdn()||lastUdn()`（为空才 `/api/cast/devices?refresh=1`）；去掉目标 `data-url` 的 `autoplay` 并附 `castAuto=1&castUdn=<udn>` 整页跳转，天然更新播放列表高亮、本地源与进度且本地保持暂停；跳转前 `resetPanel()` 并提示「本集投屏播放结束，正在自动连播下一项…」。非 completed 显示「投屏播放结束/已停止投屏/低电量已停止投屏/投屏中断/投屏失败」等中文提示；无下一项或自动连播关闭显示「投屏播放结束」；`handledEndAt` + `autoNextBusy` 防重复。
  - `btnStart` / `switchGo` 的 `/api/cast/start` 请求体增 `playlistIndex`；手动开始成功清防重标记。页面加载解析 `castAuto/castUdn`：非图片且两者存在时先 GET status，若已 owned/active 仅清参数并恢复面板；否则 POST start（`startMs=0&playlistIndex=当前下标`）、暂停本地、亮面板并轮询；完成后 `history.replaceState` 清除自动参数，普通页面仍直接 `pollStatus()`。
- `MainActivity.java`：匿名 `Host.castStart` 同步增 `playlistIndex` 并传 `LanCastBridge.startCast`。
- `CastService.java`：诊断标题改「投屏诊断（3.5.120）」。
- `app/build.gradle.kts`：versionCode `411` / versionName `3.5.120`。
- AVD 测试壳同步副本并升 `3.5.120-emu / 10`（不提交）。

### 2. 接收端

- `AgentOS 投屏` 接收端本轮无改动，沿用 `castreceiver-v1.0.4`（辅助仓 `cast-receiver` HEAD `f6d4ede`、tag `castreceiver-v1.0.4`、Release `1531110`、APK `6,937,789 B` SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`），无需升级或新发。

### 3. 验证（AVD `emulator-5554` Android 15 + 测试壳 `3.5.120-emu/10` + 真实接收端 1.0.4 + Mock DMR + 无头 Edge）

- 脚本：`artifacts/cast120-test/_ui_playlist_test.mjs`（412x915 移动视口；注入 Basic），共享目录 `plt/ep1.mp4`/`ep2.mp4`/`ep3.mp4`（各 6s，ffmpeg 生成，红/绿/蓝底+330/660/990Hz）；最终报告 `artifacts/cast120-test/ui-playlist-e2e.json`、`ui-playlist-e2e.log`：**ALL_PASS**（2026-12-28 18:17:49）。
- **状态接口**：投 `plt/ep1.mp4` 时 status 返回 `path=plt/ep1.mp4,playlistIndex=0,currentKind=video,udn=uuid:4a0c5615-8245-3277-a9aa-af413aa636ec,lastEnd=null`；自然结束后 `lastEnd={reason:completed,title:ep3.mp4,path:plt/ep3.mp4}`；手动停止 `lastEnd={reason:stopped,title:ep1.mp4,path:plt/ep1.mp4}`；低电 `low_battery`（demo-video.mp4）、接收端强杀 `interrupted`、`bad.jpg` `interrupted/path=bad.jpg`；再次 start 后 `lastEnd=null,path=demo-video.mp4,playlistIndex=2`。
- **顺序模式**：ep1→ep2→ep3 自动连播；ep2 页 `url=/files/preview?path=plt/ep2.mp4,currentRel=plt/ep2.mp4,plCurPos=共 3 个音视频 · 当前第 2 / 3 个,localPaused=true,localSrc=/files/plt/ep2.mp4?inline=1,mode=seq,autoNext=true,msg=已自动连播下一项：ep2.mp4`；ep3 页第 3/3、`localPaused=true`；ep3 自然播完（`session end kind=completed pos=6000`）不再新建投屏，`lastEnd.reason=completed path=plt/ep3.mp4`，面板 `ctlDisplay=none`、`msg=投屏播放结束`。
- **列表循环**：ep3→ep1 自动跳转（第 1/3、`mode=list,autoNext=true,localPaused=true`）；手动停止后 `lastEnd.reason=stopped,title=ep1.mp4,path=plt/ep1.mp4`，不继续连播。截图 `02-list-loop-ep1.png`。
- **单曲循环**：ep2 自然播完页面重载并重新投 `plt/ep2.mp4`（`playlistIndex=1,state=TRANSITIONING,posMs=0`），面板 `mode=one,autoNext=true,currentRel=plt/ep2.mp4`。
- **随机**：ep1 播完跳 `plt/ep2.mp4`，再播完跳 `plt/ep1.mp4`（均非当前项），`mode=shuffle,autoNext=true`，不重复卡死。
- **自动连播关闭**：ep2 播完 `lastEnd.reason=completed,title/path=ep2.mp4`，3.2s 后仍停留 ep2、`ctlDisplay=none`、`msg=投屏播放结束`、`active=false,owned=false`，无新投屏。
- **非自然结束不误触发**：手动停止（demo-video 80s）`lastEnd.reason=stopped,path=demo-video.mp4`、页面停留、面板隐藏、`msg=已停止投屏，本地预览已恢复`；接收端强杀 `interrupted,path=demo-video.mp4`、`msg=投屏中断,msgClass=castmsg err`；`bad.jpg` 失败 `lastEnd.reason=interrupted,path=bad.jpg`、`ctlDisplay=none`、`msg=投屏中断`、`active=false`；低电 `lastEnd.reason=low_battery,path=demo-video.mp4`、`msg=低电量已停止投屏,msgClass=castmsg err`、`active=false`。
- **刷新恢复**：ep1 投屏中暂停 → 重载 ep1 页 → 面板恢复 `ctlDisplay=block,state=正在投屏到 AgentOS 投屏（10.0.2.15） · 已暂停 · 00:00 / 00:06,pauseText=继续,mode=seq,autoNext=true,status.owned=true,path=plt/ep1.mp4,playlistIndex=0,state=PAUSED_PLAYBACK,paused=true`；点继续后自然播完自动投 ep2（`index=1`）。截图 `03-refresh-restore.png`。
- **3.5.119 控制面板回归**：本地播到 3.3s 开始投 `demo-video.mp4`（`playlistIndex=2`）；暂停 `PAUSED_PLAYBACK 7000/80000,pauseText=继续`；Seek 30000 后 `posMs=30000,timeText=00:30 / 01:20`；继续 `PLAYING`；音量 33→38；静音 on/off；刷新恢复面板（`ctlDisplay=block,currentRel=demo-video.mp4,switchOptions=2,timeText=00:33 / 01:20`）；切换 `PC-Mock-DMR` 成功（`owned=true,device=PC-Mock-DMR,path=demo-video.mp4,playlistIndex=2`，提示「已切换到 PC-Mock-DMR，从 00:32 继续播放」）；停止 `lastEnd.reason=stopped,path=demo-video.mp4`、面板隐藏、提示「已停止投屏，本地预览已恢复」、本地保持暂停待恢复。截图 `04-control-panel-regression.png`。
- **截图**：`artifacts/cast120-test/01-seq-ep2-autonext.png`（97,600 B）、`02-list-loop-ep1.png`（93,519 B）、`03-refresh-restore.png`（91,887 B）、`04-control-panel-regression.png`（95,816 B）。
- **测试脚本修复记录**：`startCastViaUI` 改等 `owned && PLAYING && dur>0`（避免乐观 PLAYING 提前返回）；自动连播等待放宽至 24s；`bad.jpg` 必须匹配 `lastEnd.path=bad.jpg` 并核对面板隐藏/中文提示/非 active；切换设备下拉断言改为 `>=2 且含 PC-Mock-DMR`（本次发现 192.168.0.186 离线，发现 2 台仍足以验证切换）。

### 4. 构建与发版

- clean 构建：`gradlew.bat -p D:\work\virtual -I D:\work\virtual\artifacts\_build35120.gradle clean assembleDebug --offline --console=plain`（BUILD SUCCESSFUL，1m45s，日志 `artifacts/_build35120.log`）；APK `build-35120/app/outputs/apk/debug/app-debug.apk`，`versionCode=411 / versionName=3.5.120`，`192,007,451 B`，SHA-256 `b88b5fb772d9bfb6961710086ca4bec1dfa75342e409d03a3367a495ecea9797`。
- 分卷：`artifacts/apk-parts-3.5.120/`（12 卷 16MB + 尾部 7,458,075 B + `apk-manifest.json`），`_split_35120.py` 本地重组校验 `recombine 192007451 True`。
- 提交：`ace0720`（`feat(cast): 3.5.120 LanPortal playlist cast auto-next`，11 files changed +401/-26），tag `v3.5.120`（annotated，已推送 origin master/tag）。
- Gitee Release：ID `1531647`，https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.120 ；附件 13：`apk-manifest.json`（id 4410382）+ `apk.part0`~`apk.part11`（id 4410384/4410387/4410390/4410391/4410394/4410395/4410397/4410400/4410403/4410405/4410407/4410408）；**上传后已执行 `_gitee_save.mjs` 保存**。
- 匿名逐卷校验：`artifacts/_verify_35120.log`，12 卷大小与 SHA-256 全部 `True`，重组总大小 192,007,451 B、完整 SHA-256 `b88b5fb7...` 一致，`all_ok True`；校验副本 `artifacts/apk-parts-3.5.120-dl/`。
- 旧附件清理：为 Gitee 1GB 附件配额删除 v3.5.119 的 13 个 APK 附件（manifest 4408850 + part0~11 4408860/4408865/4408871/4408873/4408879/4408884/4408891/4408895/4408898/4408903/4408906/4408907），全部返回 `error:0 删除附件成功`，刷新编辑页确认 `del:0`；本地分卷保留 `artifacts/apk-parts-3.5.119/`。

### 5. 限制与待办

- **页面关闭不自动连播**：自动连播依赖预览页保持打开并轮询；关闭/离开页面或手机浏览器后台彻底冻结页面定时器时不会自动连播（已写入 README/roadmap/casting-research/夜间清单与 release notes）。
- 音量 ± / 静音依赖接收端 RenderingControl 兼容性，沿用 3.5.119 说明，真机以状态/停止/暂停/Seek 为主并如实记录差异。
- AVD Android 15 后台 SSDP 瞬时失败已用缓存兜底；单机前台竞争仍存在，真机需复核。
- 五号机 `2020ba9a` 本版仍离线，3.5.111~3.5.120 真机回归留待晚上设备上线按 `tools/night-regression-3.5.120.md/.ps1` 补测；任务 #29 保持 pending。
- 文档回填：`README.md` P236、`tools/roadmap-remaining.md` 行 90/后续候选、`tools/casting-research.md` 末尾 3.5.120 本版/验证/剩余项、`dist/app-update.json`（3.5.120/411）、`tools/night-regression-3.5.120.md/.ps1`、本文件。
