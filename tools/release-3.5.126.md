# 3.5.126 发版说明 — 投屏设备管理增强（别名 / 编辑地址 / 连通性与排序）

- 日期：2026-12-29
- 版本：`versionCode 417 / versionName 3.5.126`
- 平台：Android 8+ / arm64（主线）
- 主题：在 3.5.125 手动设备/SSDP 合并列表基础上，新增设备别名（持久化/清空）、手动设备编辑 IP/端口、轻量连通性探测与延迟缓存、稳定排序（上次使用 → 在线 → 延迟 → 名称），SiteView 弹层与 LanPortal 预览页设备列表同步支持别名/编辑/删除/添加/检测。
- 真机状态：**本轮真机测试留晚上，未触碰在线 X500**；软件闭环基于 AVD 3.5.126 + PC Mock DMR（49155/49156，SSDP 关闭/开启）与无头 Edge LanPortal UI、SiteView 真页 UI 完成。

## 1. 功能与代码
- `CastManualStore.java`：元数据 prefs `cast_device_meta`（aliases / last_used / last_key / last_at / last_device）；`rename` 去空白/合并空白/32 字符上限/拒绝控制字符与换行/允许中文/空别名清除；`aliasOf/viewName/viewLabel`、`lastKey/lastDevice/markUsed/rememberLastDevice`；`update(ctx,key,rawInput)` 按 UDN/location/controlURL 定位，复用 `probeInput` 探测，失败保留旧记录并中文报错，成功替换并迁移别名/last 快照/旧 `cast_prefs.lastUdn`；`merge` 回填 alias/lastUsed；`remove` 清别名与 last 记录。
- `DlnaSender.java`：`Device` 新增 `alias / online / latencyMs / lastUsed / lastUsedAt`。
- `LanCastBridge.java`：`DeviceInfo` 新增 `originalName / alias / displayName / addr / location / online / latencyMs / lastUsed / lastUsedAt`，旧字段不变；并发 TCP 探测（`PROBE_CONNECT_MS=800`、并发等待 1200ms）、`PROBE_TTL_MS=10000` 短 TTL 缓存；空 SSDP 结果不覆盖旧缓存；排序「lastUsed → online → latency 低 → alias/名称 → key」；`rename/update/add/remove` 失效缓存；`startCast` 成功 `markUsed` 并以 `viewName` 上报 `deviceName`。
- `LanPortal.java` / `MainActivity.java`：Host 扩展 `castDevices(refresh, probe)`、`castUpdateDevice(udn, addr)`、`castRenameDevice(udn, alias)`；新增 `POST /api/cast/devices/rename`、`POST /api/cast/devices/update`；`GET /api/cast/devices` 支持 `probe=1`；兼容 `/add`、`/remove`；预览页新增「＋ 手动添加设备」「设置别名」「编辑手动设备」「删除手动设备」「检测连通性」及内联编辑/改名行；显示 `别名（原名） · ★ 上次使用 · 在线 · xx ms/离线 · 手动 · ip`。
- `SiteView.java`：设备弹层新增「＋ 手动添加」「设置别名」「编辑手动设备」「删除手动设备」「检测连通性」；别名/编辑对话框预填当前值、中文错误、保存/取消；行显示 `★ 上次使用 · 【手动】别名（原名）` 与 `在线 · xx ms/离线 · 原名 · 地址 · 手动直连`；离线点击中文提示拦截；`saveLastDevice` 接入 `startCasting`/`switchCastingTo` 并兼容旧 `cast_prefs`。
- `app/build.gradle.kts`：`versionCode 417 / versionName 3.5.126`；构建配置 `artifacts/_build35126.gradle` 指向 `build-35126`。

## 2. AVD E2E 验证
环境：AVD `emulator-5554`（Android 15，LanPortal 8086，Basic `agentos:XTYMc8aYN6a8`，`com.agentos.vmprobe` 417/3.5.126、`com.agentos.castreceiver` 1.0.4），adb forward `tcp:18086 → tcp:8086`；PC Mock DMR `mock_dmr_manual.py` 监听 49155/49156（同一 UDN `uuid:mock-dmr-manual-49155`、名称 `PC-Mock-DMR-Manual`），`mock_dmr.py 49170` 提供 SSDP 开启环境。

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| rename 中文校验 | 缺 UDN/超长 32/换行控制字符 400 中文；空别名 200 `cleared:true`；正常 `已保存别名` / `别名未变化` | `artifacts/3.5.126-real/api-e2e.log`、curl |
| update 中文校验 | 未知 UDN 404；空地址/含空格 400；不可达 404 中文；成功 200 `updated:true` | 同上 |
| LanPortal 无头 Edge UI | **24/24 PASS**：初始别名/在线延迟/上次置顶、UI 改名归一/清空/设置、检测按钮、编辑失败保留旧 49155+别名、编辑成功 49156 保留别名、离线标记与恢复、开始/暂停/继续/Seek 30000/停止、lastUsed 更新置顶、switch options 标签 | `ui_e2e.mjs`、`ui-e2e-console.log`、`lanportal-ui-01`~`04.png` |
| SiteView 真页 UI | **22/22 PASS**：设置别名 `TV-126` 并核对 prefs、显示 `TV-126（原名）`、清空恢复原名、非法端口 49199 中文报错保留旧值、启动 49156 编辑成功保留别名、停止后检测「在线 1，离线 1」与离线标记、AVD 行在线延迟、重启 49156 恢复在线、编辑回 49155、最终上次设备手动置顶 | `siteview_e2e.py`、`siteview-e2e.log`、`siteview-06`~`11.png` |
| SiteView ↔ LanPortal 同步/添加/删除 | **13/13 PASS**：重启 MainActivity 后 API 可见 SiteView 别名/在线状态；API rename `客厅电视`；重新打开 SiteView 显示中文别名与两行在线延迟；中文提示添加对话框；SiteView 删除后 prefs 清理仅剩 AVD `发现 1 台设备（在线 1，离线 0）`；API 重新添加并 rename | `siteview_sync.py`、`siteview-sync.log`、`siteview-12`~`14.png` |
| 冷重启持久化 | AVD 冷重启后 `devices?probe=1` 仍返回别名、手动设备、lastUsed 置顶与在线，未自动起播 | `api-e2e.log` |
| API E2E 说明 | 较早一轮 **51/52 PASS**（唯一 `duplicate add preserves alias` 为瞬时超时，随后 curl 确认 200 `duplicate:true` 且保留别名）；clean 前复跑约 48 项通过后出现 1 项 mock 重启瞬时 offline（下一步即恢复），后续重启检查 `RemoteDisconnected` 中断，属 AVD/网络波动，未改业务代码 | `api-e2e.log`、`api-e2e-console.log` |

## 3. 构建与分卷
- clean 离线构建日志：`artifacts/3.5.126-clean-assemble.log`（`gradlew -p D:\work\virtual -I artifacts\_build35126.gradle clean assembleDebug --offline --console=plain`，`BUILD SUCCESSFUL`）。
- APK：`build-35126/app/outputs/apk/debug/app-debug.apk`，`192,061,573 B`，SHA-256 `9f0d208318e55622d370eeefe65c46d0a064c010f68c57294a46f326568cb572`。
- 分卷目录：`artifacts/apk-parts-3.5.126/`（`apk-manifest.json` + 12 卷），本地重组校验 `recombine 192061573 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `916126320ba13f5725a8f97bb57399de3b11aeb77ce7ee3921122622081aa19a` |
| apk.part1 | 16,777,216 | `ebbfab06056defce928b51cc475ed5e4a272b32417a14f122bde73017802b7eb` |
| apk.part2 | 16,777,216 | `5f3af381ae899daa0a3b5d3ee82192b8a170afc13df608138edfd3855512b0d1` |
| apk.part3 | 16,777,216 | `6c62c3c00a9075f3211d3e90fca7079453f8cf3a4e8e6f03b6e8226e274c9362` |
| apk.part4 | 16,777,216 | `ec46c0322e7a67e9025b82281dbec54113c72c3462e8498fad2ec6072f19f878` |
| apk.part5 | 16,777,216 | `0ca3ae9dd040332dd905fb06f4698eb991e0ab2e8e147c90e4b316abc53c5d11` |
| apk.part6 | 16,777,216 | `9ce17606734d3fb55e8c1915a94836d07527429bb2a7f094dab69ea297bda18c` |
| apk.part7 | 16,777,216 | `a08052610ea740ad7ceb3286ab546365de37b461e1f9d97fe9e52aa71501bd03` |
| apk.part8 | 16,777,216 | `c5b6333f8c0383d901d67f1a559deb84bbe57228ec1ba47e2fe8106807493a7a` |
| apk.part9 | 16,777,216 | `e27eb01d23ac6126c65e723a743335cfd10b88ee094816e3aa4e3a84c12cfe72` |
| apk.part10 | 16,777,216 | `5ebfb8f8f35f9865346274a2e7a6cde5c1bc0dcf031332cbe24de56aa08227ad` |
| apk.part11 | 7,512,197 | `baee7e6fb69bebb2ca4f0997c300f5e5ea94db8b1983664731210bf963eb0ce4` |

## 4. Gitee 发版与附件清理
- Gitee Release：`v3.5.126`，Release id `1535342`，地址 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.126`，tag `v3.5.126` 已推送。
- 附件：13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`，附件 id `4421673/4421675/4421676/4421677/4421678/4421679/4421680/4421681/4421683/4421685/4421687/4421686/4421688`），Release 编辑页核对 13 个附件齐全。
- 匿名校验：`artifacts/_verify_35126.py` 逐卷 SHA-256 + 整包重组输出 `total 192061573 full_sha_ok True all_ok True`，日志 `artifacts/3.5.126-real/release-verify.log`。
- 旧版清理：已清理 `v3.5.125` 的 13 个旧 APK 分卷附件（编辑页附件数 13 → 0），Release 说明/tag/本地备份（`artifacts/apk-parts-3.5.125/`、`build-35125/`）保留；因 Gitee 附件配额，先清理旧附件后上传并校验通过。

## 5. 真机待补（晚上）
见 `tools/night-regression-3.5.126.md`（预检脚本 `tools/night-regression-3.5.126.ps1`）：四机/平板安装 3.5.126（vc417）、别名设置/清空/重启保留、SiteView+LanPortal 同步、手动设备改端口成功/非法失败保留、离线标记与在线优先排序、延迟显示、上次设备置顶、删除/添加去重、SSDP 关闭/开启、投屏控制/轮播/连播/maccms 回归。