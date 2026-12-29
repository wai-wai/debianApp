# 3.5.129 发版说明 — 投屏历史记录与一键重投

- 日期：2026-12-29
- 版本：`versionCode 420 / versionName 3.5.129`
- 平台：Android 8+ / arm64（主线）
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.129 + 接收端 1.0.5 + PC Mock DMR + 无头 Edge CDP 完成（`ui_e2e_129.mjs` 28/28、`e2e_129_api.py` 12/12、`e2e_129_extra.py` 4/4、maccms/再投/SiteView UI 均通过）。未改接收端。

## 本版重点
- **持久化投屏历史（最多 30 条，重启保留）**：新增 `CastHistoryStore.java`，SharedPreferences/JSON 持久化，最近优先去重（同一 `id` 或同 `source + path + udn + startAt` 覆盖更新）。字段：`id`、`source`（`lanportal`/`maccms`/其他）、`title`、`path`（LanPortal 为共享目录相对路径，不落盘 token/完整临时 URL）、`pageUrl`（maccms 页面地址，自动去 token/sid/auth/sign/key/expire/session 等临时敏感参数与长 token 值，仅保存 http/https）、`deviceName`、`deviceIp`、`udn`、`startAt`、`endAt`、`durationMs`、`result`、`reason`、`positionMs`、`mediaDurationMs`；结果映射 `completed/stopped/failed/interrupted/low_battery` → 已完成/已停止/失败/已中断/低电量停止。`exists`/`replayable` 实时校验共享文件仍存在。所有磁盘读写走单线程后台 executor，主线程只投递异步任务，不做磁盘 I/O；LanPortal HTTP 线程同步等待读取结果。
- **统一会话写入，避免重复**：`CastService` 新增 `EXTRA_HIST_SOURCE/PATH/ID` 与带历史元数据重载；`handleStart` 记录会话元数据，`failStart` 写 `failed`（低电写 `low_battery`），`endSession` 统一写一次历史，`recordHistoryOnce` 防止同会话重复；新建会话替换旧会话时旧会话先写 `stopped`。`LanCastBridge` 为 LanPortal 投屏生成 `lp-` 会话 ID，低电/已有会话/IP 缺失/设备不在列表/启动失败分别写 `low_battery`/`failed`（中文 reason 与设备信息，同 ID 去重）；`SiteView` 为影视站投屏生成 `mm-` 会话 ID，低电、无手机 IP、服务启动失败写历史。
- **LanPortal 历史 API 与「最近投屏」卡片**：新增 Basic 鉴权 `GET /api/cast/history?limit=`、`POST /api/cast/history/delete`（`id`）、`POST /api/cast/history/clear`；首页、视频/音频预览页、图片预览页均增加「最近投屏」卡片——显示标题、来源徽章、中文结果标签、设备名/IP、时间、时长、路径/错误 reason；空态友好提示；支持单条删除与清空。`lanportal` 来源且文件仍存在提供「再投」，点击先以 `/api/cast/devices?refresh=1&probe=1` 检查目标 UDN 是否在线，再复用 `/api/cast/start`（设备在线与手动设备均支持）；文件已删除或设备离线给出明确中文提示且不启动投屏。`maccms` 来源展示脱敏后的页面地址与「打开页面」入口。
- **主 App SiteView「最近投屏」入口**：投屏设备弹层新增「最近投屏」按钮，弹窗后台 `listAsync` 读取最近 15 条（与 LanPortal 同源），展示标题、来源、设备、结果中文标签、时间、时长、失败原因/页面地址，支持刷新与清空历史；原有投屏面板、设备管理、手动设备、自动连播、轮播、音频队列全部行为保持不回归。
- **不改接收端**：本版仅主 App / LanPortal / CastService 软件闭环，兼容接收端 1.0.4/1.0.5 与通用 Mock DMR。

## 实现位置
- 新增 `app/src/main/java/com/agentos/vmprobe/CastHistoryStore.java`：历史模型与持久化、`add/recordAsync/recordSync/list/json/delete/clear/newId/sanitizePageUrl`、结果中文映射与 `exists/replayable`。
- `app/src/main/java/com/agentos/vmprobe/CastService.java`：`EXTRA_HIST_*`、历史元数据会话字段、`startCast/startCastDirect` 新重载、`failStart/endSession/recordHistoryOnce` 统一写入。
- `app/src/main/java/com/agentos/vmprobe/LanCastBridge.java`：`lp-` 历史 ID、启动失败/低电/前置校验失败历史写入与去重。
- `app/src/main/java/com/agentos/vmprobe/SiteView.java`：`mm-` 历史 ID、投屏失败/低电写入；设备弹层「最近投屏」按钮与 `showCastHistoryDialog()`。
- `app/src/main/java/com/agentos/vmprobe/LanPortal.java`：Host 接口 `castHistoryJson/castHistoryDelete/castHistoryClear`；三个历史 API；`recentCastWidgetHtml()` 卡片、再投、删除/清空与首页/三类预览页挂载。
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：实现三个 Host 方法，调用 `CastHistoryStore.json(this, limit, lanPortalShareDir())` / delete / clear。
- `app/build.gradle.kts`：`versionCode = 420 / versionName = "3.5.129"`；构建配置 `artifacts/_build35129.gradle` 指向 `build-35129`。

## 验证（AVD emulator-5554 + 接收端 1.0.5 + PC Mock DMR + 无头 Edge CDP，Android 15，3.5.129 vc420）
- 环境：AVD `com.agentos.vmprobe` 420/3.5.129；接收端 `AgentOS 投屏` 1.0.5（模拟电视 `uuid:4a0c5615-8245-3277-a9aa-af413aa636ec`，10.0.2.15）+ 手动 Mock DMR `PC-Mock-DMR-Manual`（客厅电视 `uuid:mock-dmr-manual-49155`，192.168.0.63:49155）同时在线；测试共享目录 `q128/a`、`q128/b`、`reg35125/ep1.mp4`。
- **`artifacts/3.5.129-test/ui_e2e_129.mjs`：28/28 PASS**（报告 `ui-e2e.json`，日志 `ui-e2e.log`/`ui-e2e-run.log`）：
  1. 首页「最近投屏」空态；设备探测后同时识别接收端「模拟电视」与手动设备「客厅电视」。
  2. 视频投屏手动停止写 `stopped`（已停止）；自然播完写 `completed`（已完成）；失败设备 404 写 `failed`（失败）。
  3. 卡片显示标题、设备、时间、中文结果徽章、时长；单条删除、清空历史生效；`lanportal` 记录「再投」成功；文件被删后点击「再投」中文提示且不启动投屏（`exists=false`）。
  4. Mock DMR 离线后点击「再投」中文离线提示；恢复 Mock 后正常。
  5. 3.5.128 回归：图片轮播控件正常；跨目录音频队列 `q128/a/a1.wav → q128/b/b1.wav` 自然播完自动连播并分别写入两条 `completed` 历史；音频预览页卡片正确。
  6. `am force-stop` 重启 App 后历史记录仍保留（持久化）。
- **`artifacts/3.5.129-test/e2e_129_api.py`：12/12 PASS**（日志 `api-e2e.log`）：未鉴权 401、35 次失败投屏后上限 30 条且保留最新 30、ID 唯一、`limit=5`、删除单条、重复删除 404、缺 `id` 400、清空成功且清空后为空。
- **`artifacts/3.5.129-test/e2e_129_extra.py`：4/4 PASS**（日志 `extra-e2e.log`）：远端提前停止（Mock `/debug/stop?pos=5`）写 `interrupted`/已中断且 positionMs≥4000；投屏中模拟低电（`dumpsys battery set level 8/status 3`）停止并写 `low_battery`/低电量停止（reason「低电量已停止投屏…」）；低电期间新建投屏返回 409 中文提示「低电保护中，已禁止新建投屏…」并写 `low_battery`；`dumpsys battery reset` 后恢复正常投屏。
- **maccms 端到端**：`probe_maccms.py` 打开 `http://127.0.0.1:8765/page127/fallback-ep1.html?token=SECRET_TOKEN_ABC1234567890&sid=abcdef123456&uid=42` 并投屏到手动 Mock DMR，自然播完写入 `source=maccms`、`title=127 兜底 EP1`、`result=completed`、`pageUrl=http://192.168.0.63:8766/page127/fallback-ep1.html?uid=42`（token/sid 已去除），`sourceLabel=影视站`（日志 `maccms-history-run.log`）。
- **maccms UI**：`probe_maccms_ui.mjs` PASS（`maccms-ui.json`/`maccms-ui-run.log`）：卡片显示「影视站」与结果，`打开页面` 链接已脱敏。
- **主 App UI**：`probe_siteview_history.py` PASS（`siteview-history-run.log`）：SiteView 设备弹层「最近投屏」弹窗显示 maccms 记录、来源、中文结果、时长、页面地址，提供刷新/清空/关闭；截图 `129-siteview-history-dialog.png`。
- **在线非手动设备再投**：`probe_replay_receiver.mjs` 2/2 PASS（`replay-receiver.log`）：接收端「模拟电视」产生的记录点击「再投」提示「已重新投屏到 模拟电视（10.0.2.15）」且 `/api/cast/status` active=true。
- 截图证据：`artifacts/3.5.129-test/129-01-recent-empty.png`、`129-02-recent-card-filled.png`、`129-03-replay-success.png`、`129-04-missing-file-prompt.png`、`129-05-device-offline-prompt.png`、`129-06-preview-history-audio.png`、`129-07-maccms-recent-card.png`、`129-08-replay-receiver.png`、`129-maccms-casting.png`、`129-siteview-history-dialog.png`。
- 真机测试留晚上统一执行（见 `tools/night-regression-3.5.129.md`），未触碰在线 X500；未冒充实测。

## 构建
- clean 离线构建：`artifacts/3.5.129-test/clean-build.log`（`BUILD SUCCESSFUL in 23s`，`assembleDebug --offline`）；APK `build-35129/app/outputs/apk/debug/app-debug.apk`，`192,094,341 B`，SHA-256 `a3e81ec87994805d442c695fb23e72c4c5dccdedbeec60b3d76a31cb4294431a`；AVD `dumpsys package` 核对 `versionCode=420 versionName=3.5.129`；已 `adb install -r` clean APK 并冒烟 `/api/cast/history` 返回 200（保留历史 2 条）。
- 分卷：`artifacts/apk-parts-3.5.129/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 16MB + 尾部 `7,544,965 B`），本地重组校验 `recombine 192094341 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `857146c1e982a7f063d7ac82e5b47edd648c1e00717f5216dccf6e3729442ebd` |
| apk.part1 | 16,777,216 | `14d28cc8f8a67ffa42013e5256a9c2305b7527832c9efe5d1e066adbbcfbf3f1` |
| apk.part2 | 16,777,216 | `c9d4f99cd83adbfb26bd7c9029dbaea1f82a3303bcbb2c56eaab2f4fd3345302` |
| apk.part3 | 16,777,216 | `698f5b16ad98a3970094a6c13a2dcc797521f8ea417e422425cf60d5c5d1a294` |
| apk.part4 | 16,777,216 | `8fe5e9241435284f83bb838c51284b75e7a7d27d5e1e0e4ca45af108b1ff7e90` |
| apk.part5 | 16,777,216 | `1a2eea039b9a73078b58ba2c42ed38142f07f2cdeef2b0654404301ca54a0969` |
| apk.part6 | 16,777,216 | `18f7b11594247c7ad67c6484ec0486860ce10ab18a6469cb6792bd508122feec` |
| apk.part7 | 16,777,216 | `f494473b54568f30f85f091fced1757d5cdcafd7b1ce458fed3871be62ac281f` |
| apk.part8 | 16,777,216 | `294626a3bd696d86157a5e6e0c76924c89d9728126949be3ddca47a3a14587ac` |
| apk.part9 | 16,777,216 | `d2e431cb089cac942e064d172f34f7d84810748dbfd8dc9fc209542c29a8dfdc` |
| apk.part10 | 16,777,216 | `78a12f1f108fb609fcf966a8741be74075b204cf1ffcb82bc7e29135bf8eedbe` |
| apk.part11 | 7,544,965 | `db2f718441b880a6d36449e25099e1b40fa6fa440cfbee90bdebf7e74cebfcd5` |

## 发版
- Gitee Release `v3.5.129`（id `1536911`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.129
- 附件 13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4427915/4427919/4427926/4427934/4427941/4427944/4427954/4427964/4427970/4427992/4427997/4428011/4428012`）；匿名逐卷下载与整包重组校验 `total 192094341 full_sha_ok True all_ok True`（日志 `artifacts/3.5.129-test/release-verify.log`）。
- 旧版清理：已清理 `v3.5.128` 的 13 个旧 APK 分卷附件（日志 `artifacts/_del_35128_attachments.log`，编辑页附件数 13 → 0，Release 说明/tag/本地备份保留）；受 Gitee 1GB 附件配额限制，先清理旧附件再上传并校验通过。

## 真机待补（晚上统一执行）
- 见 `tools/night-regression-3.5.129.md`：四机/平板安装 3.5.129（vc420）并补测 3.5.129 投屏历史/结果中文映射/持久化/上限 30/删除清空/一键再投/文件被删与设备离线中文提示/maccms pageUrl 脱敏与打开页面/SiteView 最近投屏弹窗；同时累积 3.5.128 轮播与音频队列、接收端 1.0.5 夜间清单。
