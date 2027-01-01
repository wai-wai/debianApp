# 接收端 1.0.32/33 真机回归记录（2027-01-01）

环境：在线五台（USB：2020ba9a、KBUS、d803a8e7、平板 A3FEUN4104H03842；无线：V2055A `192.168.0.141:5555`、平板 `192.168.0.142:5555` 备用固定端口），媒体音量全程 0/静音；主 App 保持 3.5.162/453 不重发。接收端最终构建 SHA-256 `11096b579741d5e5f0a0c67925931cb1a9c4fcfb34d2fbd552f3edc26b3691cc`。

## 1. 借 1.0.32 发布验证 1.0.31「发现新版本」分支（升级前，三台 PASS）

- 发布 `castreceiver-v1.0.32` 后、升级前，2020ba9a / d803a8e7 / V2055A 仍装 1.0.31/32；依次在首页点「检查更新」均成功弹出较新版本弹窗：`发现新版本 v1.0.32 / 当前版本：v1.0.31 / 最新版本：v1.0.32 / 发布时间：2027-01-01 15:52`、纯文本更新说明（Markdown 原样纯文本安全显示）、提示「下载附件：AgentOS-CastReceiver-1.0.32.apk（匿名下载可能返回 403，建议在发布页下载）…不会自动下载或安装更新」、按钮「打开下载页 / 复制下载链接 / 关闭」；证据 `artifacts/castreceiver-1.0.32/2020_update_1.0.32_dialog.png/.xml`、`d803_update_1.0.32_dialog.png/.xml`、`V2055A_update_1.0.32_dialog.png/.xml`。
- 2020ba9a：点「复制下载链接」触发复制 Toast/动作；点「打开下载页」成功跳到 vivo 浏览器 `com.vivo.browser` 打开 Gitee Release 页面（页面标题/版本/附件名可见，`2020_open_release_page.png/.xml`）；随后返回并关闭弹窗。d803/V2055A 均验证弹窗并关闭。

## 2. 设备名称 + 待机连接信息真机验证（2020ba9a）

1. **默认态**：启动 1.0.32 后 `/desc.xml` HTTP 200，`<friendlyName>V1921A</friendlyName>`；待机连接信息卡显示 `设备名称：V1921A / 局域网 IP：192.168.0.7 / HTTP 控制端口：49152（描述文件 http://192.168.0.7:49152/desc.xml）/ SSDP 端口：1900（UDP 组播）/ 主 App 手动添加：192.168.0.7:49152` 与中文说明（修复后截图 `2020_connection_card.png`、`2020_home_cards6.xml`；确认初版漏端口 bug 已修复）。
2. **对话框修复与非法输入**：初版真机打开修改对话框仅 48 px 宽且文字竖排；第一次修复后宽度正常但横排三按钮「取消」被挤压不可见；最终版（纵向全宽三按钮）真机显示正常（`2020_rename_dialog.png/.xml`）。在输入框输入单字符 `A` 点「保存」，对话框不关闭并显示中文错误「设备名称需为 2–32 个字符（当前 1 个）」（`2020_rename_invalid.png/.xml`）。
3. **合法改名 `Living Room 2020`（英文+空格+数字）**：保存成功，首页设备名称卡更新为「当前设备名称：Living Room 2020」（`2020_after_rename.png/.xml`）；`http://192.168.0.7:49152/desc.xml` HTTP 200 且 `<friendlyName>Living Room 2020</friendlyName>`；PC 单播 M-SEARCH 到 192.168.0.7:1900 响应 `FRIENDLYNAME: Living Room 2020`、`LOCATION: http://192.168.0.7:49152/desc.xml`（`2020_rename_ssdp_response.log`）。
4. **发送端发现显示新名称**：在 d803a8e7 启动主 App（3.5.162/453）电脑访问面板「启动服务」（LanPortal HTTP :8087，账号 agentos），从 PC 调用主 App 发送端发现接口 `GET /api/cast/devices?refresh=1`（Basic Auth），返回设备 `name/displayName/originalName = Living Room 2020`、`addr=192.168.0.7:49152`、`online=true`、`latencyMs=8`（`2020_rename_sender_discovery.json`）；测试后点击「停止服务」恢复默认关闭。d803 主 App 未改动。
5. **恢复默认名称**：在 2020 修改对话框点「恢复默认名称」，首页显示「当前设备名称：V1921A」（`2020_after_restore.png/.xml`）；`/desc.xml` 返回 `V1921A`，SSDP 响应 `FRIENDLYNAME: V1921A`（`2020_restore_ssdp_response.log`）；发送端发现接口返回 `displayName=V1921A / online=true / latencyMs=5`（`2020_restore_sender_discovery.json`）。
6. 其余四台保持旧安装自定义名优先：KBUS `/desc.xml` 为 `AgentOS-V1986A`、平板为 `AgentOS-HEY2`，d803 为 `vivo X21A`、V2055A 为 `V2055A`；均为合理名称，无测试名称残留。

## 3. 最终五台设备状态（`artifacts/castreceiver-1.0.32/verify-all-1.0.32.log`、`final-state-1.0.32.log`、`install-hashes-1.0.32.log`）

- 构建：clean 离线 `2m 14s` BUILD SUCCESSFUL；`:domain:test` 264 tests / 0 failures / 0 errors（31 XML，新增 `DeviceNamePolicyTest` 19 例，旧 245 零回归）；aapt 12 权限，DANGEROUS_MATCH=0，SO_COUNT=0；APK 5,725,277 B / SHA-256 `11096b57…3691cc`；SHA256SUMS 98 B / SHA-256 `5f801a04…a4b26`。
- Gitee Release `castreceiver-v1.0.32` 最终附件 attach ids `4500846`（APK）/ `4500847`（SHA256SUMS），匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（`release-verify.log`）；Release 描述公开页已含最终 SHA-256 且无旧初版哈希。

| 设备 | 接收端 | base.apk SHA-256 | HTTP `/desc.xml` / friendlyName | FGS / WakeLock / WiFiLock | 媒体音量 | 主 App | 电量/状态 |
|---|---|---|---|---|---|---|---|
| 2020ba9a | 1.0.32/33（16:45:13） | 11096b57…3691cc | 200 / V1921A（临时改名/恢复均验证） | FGS true；ScreenOffKeepAlive ACQ；WifiHighPerf 持有 | 0 | 3.5.162/453（17:43:48 补装官方包） | 100% 充电中 Awake |
| d803a8e7 | 1.0.32/33（16:51:27） | 11096b57…3691cc | 200 / vivo X21A | FGS true；ScreenOffKeepAlive ACQ；WifiHighPerf 持有 | 0 | 3.5.162/453 | 76% Awake |
| V2055A（192.168.0.141:5555） | 1.0.32/33（16:51:35） | 11096b57…3691cc | 200 / V2055A | FGS true（types=00000002）；ScreenOffKeepAlive ACQ；WifiHighPerf 持有 | 0 | 3.5.162/453 | 100% 充电中 Awake |
| KBUS（KBUSQGGE998HH6R4） | 1.0.32/33（16:51:45） | 11096b57…3691cc | 200 / AgentOS-V1986A | FGS true；ScreenOffKeepAlive ACQ；WifiHighPerf 持有 | 0 | 3.5.162/453 | 100% 充电中 Awake |
| 平板（192.168.0.142:5555） | 1.0.32/33（16:52:21） | 11096b57…3691cc | 200 / AgentOS-HEY2 | FGS true（types=00000002）；ScreenOffKeepAlive ACQ；WifiHighPerf 持有 | 0 | 3.5.162/453 | 87% Awake |

## 4. 剩余 / 说明

- 真机改名覆盖英文+空格+数字 `Living Room 2020` 与非法单字符报错；中文名称、控制/零宽/双向字符、XML 特殊字符、2/32/33 长度边界与转义由 `DeviceNamePolicyTest` 19 例覆盖（测试机仅 Sogou 输入法，adb 文本注入不支持中文）。
- `reannounce()` 的 byebye/alive 由保存时触发（alive 头单测覆盖）；PC 端组播监听在当前网络环境未收到通知包，真机实时验证了改名后的 M-SEARCH 响应、`/desc.xml` 与主 App 发送端发现实时刷新，未做原始 byebye/alive 组播抓包。
- 1.0.31 的仅手动检查更新、不自动下载/安装、错误中文提示与重试语义不变；OEM 息屏 freezer 仍为系统限制，1.0.30 检测/提醒/恢复语义不变；五台媒体音量保持 0。
- 平板本轮 USB 序列掉线，改用固定无线 ADB `192.168.0.142:5555` 完成最终安装与状态核对。

## 5. 最终跨机回归与协议回归（2027-01-01 17:30–18:10，1.0.32 最终包；不升 1.0.33）

### 5.1 单机协议回归（d803a8e7，1.0.32/33）

- 全量控制点 E2E 86 项：**85 PASS / 0 FAIL / 1 WARN**；唯一 WARN 为 `T014 超长 header（20KiB 头值）` 的 `ConnectionResetError [WinError 10054]` 干净断连（不挂起、不崩溃，按规则允许）。命令：`python tools\e2e_control_point.py http://192.168.0.63:18765/demo-video.mp4 --target http://192.168.0.3:49152 --adb d803a8e7 --iface 192.168.0.63 --report-dir D:\work\virtual\artifacts\castreceiver-1.0.32\regression\d803a8e7`；日志 `regression\d803a8e7\e2e-results.md/.json`、`e2e-run.log`。
- 字幕专项 16 项：**16/16 PASS**（UTF-8/GBK/VTT/ASS/BOM/Big5 加载与失败隔离分支 404/bad-format/403/oversize/garbage-encoding/timeout/unknown-host、no-subtitle、non-zero instance 718、idle）；日志 `regression\d803a8e7\subtitle-e2e.json`、`sub-e2e-run.log`、`sub-*.png`。
- 说明：E2E 脚本调用时未传 `--adb-path` 导致其内部自动降音量步骤 `FileNotFoundError`，但系统媒体音量全程实测保持 0，测试前/后均通过 SOAP `SetVolume=0 / SetMute=1` 复位接收端 UPnP 音量状态。

### 5.2 四机跨机互投矩阵（2020ba9a / KBUS / d803a8e7 / V2055A，全 12 对）

- 结果：**12/12 对 PASS，0 FAIL，421/421 项检查 PASS**（每对视频+音频各 17 项 + 1 项发现/直连；首对含手动添加 d803 + 列表核验共 36 项，其余 35 项）。聚合证据 `artifacts\castreceiver-1.0.32\regression\matrix-results.md/.json`，逐批日志 `matrix-batch1..5.log`、脚本 `matrix_run.py` / `consolidate_matrix.py`。
- 覆盖：每台手机作为发送端 3 次、接收端 3 次；每对验证发现/直连（首对 2020→d803 另验证 `POST /api/cast/devices/add` 手动添加与列表出现、结束时 remove）、短视频（`demo-video.mp4`）与音频（12s 8kHz 单声道全零 PCM WAV）、PLAYING、接收端 SOAP PLAYING+URI、初始音量 0/静音、进度推进、远程音量 0、远程静音取消/恢复（音量仍 0）、暂停/恢复、Seek（视频 3s/音频 2s）、队列预载下一项（`nextRel`/`nextPrefetched=true`）、SOAP `Next` 切换下一项并保持 PLAYING、停止、结束后 UPnP 音量 0/静音。全程系统媒体音量 0。
- 首轮两处非产品失败已复核：① 2020→V2055A 首轮因 V2055A 接收端在后台被 OriginOS freezer 冻结（HTTP/SOAP 超时，`ps` 显示 `D` 状态），将接收端切回前台解冻后重跑 35/35 PASS（确认 OEM 息屏/后台冻结限制，不属矩阵功能 FAIL）；② V2055A→d803 首轮 1 项“初始音量0/静音”读到发送端状态刷新前 `volume=-1/muted=False`（接收端 SOAP 已 `(0,1)`），脚本改为轮询等待后重跑 35/35 PASS，非产品缺陷。均无 P1/P2 需要 1.0.33。
- 2020ba9a 本轮补装官方主 App 3.5.162/453（APK `artifacts\3.5.162-main\AgentOS-3.5.162-debug.apk`，UI 安装 `lastUpdateTime=2027-01-01 17:43:48`，`base.apk` SHA-256 `148f2324…ed82b8`）；rootfs 未初始化不影响 LanPortal 发送端测试；测试用 `matrix/*` 共享文件与 `/data/local/tmp/matrix_*` 已清理。

### 5.3 清理与最终状态（`artifacts\castreceiver-1.0.32\regression\final-state-after-matrix.log`，RESULT ALL_OK）

- 收尾：四机发送端 `POST /api/cast/stop`；五台 `am force-stop com.agentos.vmprobe` 停止临时 LanPortal（五台 8086/8087 均不可达）；五台接收端回到 `com.agentos.castreceiver/.app.MainActivity` 默认首页；接收端 SOAP `Stop` + `SetMute=1/SetVolume=0`；系统媒体音量 0。
- 五台一致：接收端均 1.0.32/33，`base.apk` SHA-256 全为 `11096b579741d5e5f0a0c67925931cb1a9c4fcfb34d2fbd552f3edc26b3691cc`，requested 权限 12 项一致（无危险权限、无 `.so`）；主 App 均 3.5.162/453（2020/d803/V2055A/KBUS/平板五台全部），`base.apk` SHA-256 全为 `148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8`（静态 manifest/权限随同一 APK 一致）。
- 五台 `/desc.xml` 全 HTTP 200：2020 `V1921A`、d803 `vivo X21A`、V2055A `V2055A`、KBUS 保留 `AgentOS-V1986A`、平板保留 `AgentOS-HEY2`；五台 FGS `isForeground=true`、`AgentOSCastReceiver:ScreenOffKeepAlive` PARTIAL_WAKE_LOCK ACQ、`AgentOSCastReceiver:WifiHighPerf` WiFiLock 持有；SOAP 状态 `STOPPED/NO_MEDIA_PRESENT`、音量 `(0,1)`；系统音量均 0；电量 2020 100%(充电)、d803 73%、V2055A 100%、KBUS 100%、平板 82%。
