# 3.5.125 发版说明 — 投屏设备手动添加 / 按 IP 直连

- 日期：2026-12-29
- 版本：`versionCode 416 / versionName 3.5.125`
- 平台：Android 8+ / arm64（主线）
- 主题：在 SiteView 与 LanPortal 投屏设备选择中新增「＋ 手动添加设备」，支持输入 `IP` 或 `IP:端口` 主动探测 DLNA `desc.xml`，解析并持久化设备；直连设备与 SSDP 设备统一展示/投屏/控制/删除，重启 App 仍保留。
- 真机状态：**本轮物理手机/平板离线，真机安装与交互待晚上按夜间清单补测**；本版软件闭环基于 AVD 3.5.125 + 非默认端口 49155、SSDP 不可达的 Mock DMR 完成 E2E 与 UI 验证，详见下文。

## 1. 功能与代码
- 新增 `CastManualStore.java`：SharedPreferences `cast_manual_devices` 持久化完整 `DlnaSender.Device`（UDN/friendlyName/IP/location/AVTransport 与 RenderingControl 控制地址及 SCPD 动作表）；输入校验（空、空格、IP/主机名、端口 1~65535），支持 `IP`、`IP:端口`、`http(s)://IP[:端口][/desc.xml]`；未填端口依次探测 `1400 / 49152 / 49153 / 80 / 8080 / 49154 / 49155 / 8060 / 9197`，显式端口只探测该端口；探测连接 650ms / 读取 1200ms；按 UDN/location/控制地址去重，最多 24 台；`list / add / remove / merge / isManual`。
- `DlnaSender.java`：`Device.manual` 标记；`fetchDescription` 包内可见并增加 `(location, connectTimeoutMs, readTimeoutMs)` 重载供手动探测短超时。
- `LanCastBridge.java`：`DeviceInfo.manual` 及 `/api/cast/devices` JSON `manual` 字段；`discover()` 合并手动设备并去重（SSDP 命中同设备时标记 manual）；新增 `discoverDevices(ctx, cb)`、`addManualDevice`、`removeManualDevice`；`startCast` 缓存未命中时按 UDN 兜底查手动设备。
- `LanPortal.java`：`Host` 新增 `castAddDevice(addr)` / `castRemoveDevice(udn)`（`MainActivity` 实现）；新增 `POST /api/cast/devices/add`（form `addr`）与 `POST /api/cast/devices/remove`（form `udn`），中文错误 400/404/409/500；预览页投屏面板新增「＋ 手动添加设备」「删除手动设备」按钮、内联输入与删除选择行，设备标签追加「· 手动」，添加/删除后刷新设备列表，选择/切换设备/上次设备记忆兼容。
- `SiteView.java`：投屏设备弹层新增「＋ 手动添加设备」「删除手动设备」按钮；添加对话框后台探测并回主线程显示错误/成功；列表显示 `【手动】` 与 `手动直连`；`refreshDiscovery` 改用合并后的 `LanCastBridge.discoverDevices`，保留上次设备置顶与投屏/切换逻辑。
- `app/build.gradle.kts`：414/3.5.123 → 415/3.5.124 → **416/3.5.125**；`artifacts/_build35125.gradle` 输出 `build-35125`。

## 2. AVD E2E 验证
环境：`emulator-5554`（Android 15，LanPortal 8086，Basic `agentos:XTYMc8aYN6a8`，`com.agentos.vmprobe` 416/3.5.125，`com.agentos.castreceiver` 1.0.4）；adb forward `tcp:18086 → tcp:8086`。
手动目标：`artifacts/3.5.125-real/mock_dmr_manual.py`（PC Mock DMR 副本：UDN `uuid:mock-dmr-manual-49155`、名称 `PC-Mock-DMR-Manual`，绑定 `192.168.0.63:49155`，**禁用 SSDP 线程**，SSDP 不可达；带 `CAST_FETCH_REWRITE=10.0.2.15:8086=127.0.0.1:18086` 使 mock 能经 adb forward 拉取代理媒体）。

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 初始 `GET /api/cast/devices?refresh=1` | 仅自动设备 `AgentOS 投屏`（`manual:false`），无 `PC-Mock-DMR-Manual` | `manual-api-e2e.log` |
| 非法输入：空 / 含空格 / 端口 99999 | 均 400 + 中文提示（请输入合法 IP/IP:端口 等） | 同上 |
| 非 DLNA 地址 `192.168.0.63:8099` | 404 + 中文提示「未在该地址发现 DLNA 投屏设备…」 | 同上 |
| 不可达端口 `192.168.0.63:49999` | 404 + 中文提示「连接超时…」 | 同上 |
| 手动添加 `192.168.0.63:49155` | 200，返回设备 `manual:true`、UDN/名称/AV/RenderingControl 完整；`refresh=1` 列表含手动设备 | 同上 |
| 仅填 `192.168.0.63`（默认端口探测） | 命中 49155 原设备，`duplicate:true`「设备已存在，已更新」，去重生效 | 同上 |
| 直连投屏 `path=reg35125/ep1.mp4` + UDN 手动设备 | `POST /api/cast/start` → `PLAYING`；Mock 日志 `SetAVTransportURI` → `Play` → 代理媒体 `GET 206`（`bytes 0-1023/54224`） | `dmr.log` |
| 暂停 / 继续 / Seek 30s / 停止 | `PAUSED_PLAYBACK` → `PLAYING` → `positionMs=30000` → `inactive`（`lastEnd.reason=stopped`） | `manual-api-e2e.log`、`dmr.log` |
| 重启 App（force-stop + 启动） | `devices?refresh=1` 仍返回手动设备；`shared_prefs/cast_manual_devices.xml` 保留 UDN、AVControlURL、RCControlURL、avActions/rcActions | `manual-api-e2e.log` |
| 删除手动设备 / 重复删除 | 首次 200，列表恢复仅自动设备；再次 404 + 中文提示 | 同上 |
| LanPortal 预览页 UI（无头 Edge） | 点「＋ 手动添加设备」→ 输入 49155 → 添加后自动选中「PC-Mock-DMR-Manual（192.168.0.63） · 手动」；UI 开始/暂停/继续/Seek 30s/停止成功；UI 删除成功后再次添加成功 | `manual-ui-e2e.log`、`manual-ui-panel.png` |
| SSDP 自动发现回归（AVD 8 次） | **8/8** 同时返回 `AgentOS 投屏`（`manual:false`）+ `PC-Mock-DMR-Manual`（`manual:true`），1690~1841ms；logcat `ssdp reply` 正常 | `manual-api-e2e.log`、`ssdp-regression-logcat.log` |

说明：本轮 AVD 重启后模拟器组播仅回环至 AVD 自身 `AgentOS 投屏 1.0.4` 接收端，宿主 `PC-Mock-DMR`（49170/1900）未参与该轮 SSDP；PC-Mock-DMR 的 SSDP 多设备发现沿用 3.5.124 AVD 8/8 既有证据，真机多设备 SSDP 与 SiteView 弹层交互列入 `tools/night-regression-3.5.125.md` 晚上补测。

## 3. 构建与分卷
- clean 离线构建日志：`artifacts/3.5.125-real/build-35125-clean.log`（`gradlew -p D:\work\virtual -I artifacts\_build35125.gradle clean assembleDebug --offline --console=plain`）。
- APK：`build-35125/app/outputs/apk/debug/app-debug.apk`，`192,045,189 B`，SHA-256 `ab35553100efc45409dcc1ab675e87c0314ead6e8a0d7f8b305ec73ceb0ab6b2`。
- 分卷目录：`artifacts/apk-parts-3.5.125/`（`apk-manifest.json` + 12 卷），本地重组校验 `recombine 192045189 True`。

| 分卷 | 大小(B) | SHA-256 |
| --- | ---: | --- |
| apk.part0 | 16,777,216 | `8af4b27dcc897f0947048319aadbe32e9d68594b9b2bf85992d4a2cdf05c729e` |
| apk.part1 | 16,777,216 | `9f577fbfce03c13a344fdf656ef60d03f1393895ea185a32908e52d818f91e20` |
| apk.part2 | 16,777,216 | `ff6e886ced3e03a9762fb2250ea84cb8b7adb3ffca134ea4d0309fb26443b60e` |
| apk.part3 | 16,777,216 | `87ab01e57bc81f4bacfe5e325b765988f29134d7946b4a9abc29e9c941d9f517` |
| apk.part4 | 16,777,216 | `cc8c59b426ed6411dd8296e922ed3555df6a40f650b4ebdb1a59363a69516b09` |
| apk.part5 | 16,777,216 | `f7bc56bb8e593b62985fc0d9ec4708ee4f8dc926cd0f194b69c8f345abeeed9f` |
| apk.part6 | 16,777,216 | `93ce5926f536a8f8aa99392c5253fc7b2e5d2868bb100ec19b09620d02f9e474` |
| apk.part7 | 16,777,216 | `aa9f351a320fd46c7c3d325488b0d812f3056d0ca4efa9161054ea15e71446a2` |
| apk.part8 | 16,777,216 | `58186ad7f3d9095f353f206f55803dcbd82cb46111932c0b80144f6b1445bfc0` |
| apk.part9 | 16,777,216 | `661150bacdd06d50d35047d0ccfe16871fbfc75f5fc4cacc317f14c2ed688ebc` |
| apk.part10 | 16,777,216 | `dfcaa2b07a16930e4288a911aeb1e60bc22f372a6213834cee27097b8ec17090` |
| apk.part11 | 7,495,813 | `fd5b6b154b19164d3ecdb98df43e2f98995626d9722cf30f622523040d175ad3` |

## 4. Gitee 发版与附件清理
- Gitee Release：`v3.5.125`，Release id `1534599`，地址 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.125`，tag `v3.5.125` 已推送。
- 附件：13 个（`apk-manifest.json` + `apk.part0`~`apk.part11`），Release 编辑页核对 13 个附件齐全。
- 匿名校验：`artifacts/_verify_35125.py` 逐卷 SHA-256 + 整包重组输出 `total 192045189 full_sha_ok True all_ok True`，日志 `artifacts/3.5.125-real/release-verify.log`。
- 旧版清理：已清理 `v3.5.124` 的 13 个旧 APK 分卷附件（编辑页附件数从 13 → 0），Release 说明、tag 与本地备份（`artifacts/apk-parts-3.5.124/`、`build-35124/`）保留；因 Gitee 附件配额，先完成旧附件清理后上传本版 13 附件并校验通过。
- Gitee Release 说明已更新为最终版（含发版/校验结果）。

## 5. 真机待补（晚上）
合并 3.5.124 + 3.5.125 的待补项见 `tools/night-regression-3.5.125.md`（预检脚本 `tools/night-regression-3.5.125.ps1`）：
- 四机/平板（`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`、`d803a8e7`，`95897164690050H` 在线可补）UI 模拟安装 3.5.125（vivo「继续安装」、荣耀风险勾选 + 锁屏密码 250601），核对 `versionCode=416/3.5.125` 与 `base.apk` SHA-256；3.5.124（vc415）如需单测同样安装校验。
- 3.5.124 待补：PC-Mock-DMR + 真机接收端多设备 SSDP 同时发现、投屏/暂停/Seek/停止、图片轮播、视频连播、maccms 页面与会员页回归。
- 3.5.125 待补：SiteView 弹层与 LanPortal 页面手动添加（非默认端口 Mock/真机）、非法/超时/非 DLNA 中文错误、直连起播/暂停/Seek/停止、重启 App 保留、手动设备删除、上次设备记忆、SSDP 自动发现回归与去重、真机多设备统一展示。
- 晚上补测后按实际结果回填 `README.md`、`tools/roadmap-remaining.md`、`tools/release-3.5.124.md`、`tools/release-3.5.125.md`、`tools/night-regression-3.5.125.md` 与 `dist/app-update.json`，不得用 AVD 结果代替真机。