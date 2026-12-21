# 3.5.13 发版记录 · 多机自动守护增强：全页面前台巡检 + 单台设备暂停

- 日期：2026-12-20
- 版本：`3.5.13` / `versionCode 305`
- 构建命令：`gradlew.bat -I artifacts/_build3513.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3513\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,894,502 B
  - sha256：`378b0565c027929cfb198de95e4495413e58751beac241471c4f061650adf06e`

## 分卷（`artifacts/apk-parts-3.5.13/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `38c70d207c13e8d319c609ea51f1900dba16532edae7df9ba67b412f4f19cabc` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,122,342 B | `7f7cce41e1c7ab083a8a77fb0ccdfdcdaca766e501e72fc5097edb855cce818a` |

## Gitee Release

- Release：`v3.5.13` · id `1482891` · name「v3.5.13 · 多机自动守护增强：全页面前台巡检 + 单台设备暂停」
- 附件：`apk-manifest.json` → 4246990；`apk.part0` → 4246994；`apk.part1` → 4246995；`apk.part2` → 4246996
- 清理：v3.5.11（id 1482752）四个 APK 附件 4246607 / 4246611 / 4246612 / 4246613 已删除（204）；当前保留最近两版 v3.5.12 / v3.5.13 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.13 / 305，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.13`。

## 实现要点

- **全页面前台巡检**：`peerTick` 从「必须在多机协同页」放宽为 `uiVisible && (多机页可见 || peerAutoHeal)`；`armPeerTick()`、`onResume()`、`selectTab()`、`togglePeerAutoHeal()` 同步调整，App 处于前台任意页面时每约 8 秒沿用既有 `refreshBoundPeers(false)` 链路刷新并触发自动守护；退到后台/息屏按 Android 限制暂停，不新增常驻前台服务。
- **单台设备暂停守护**：新增 `peerHealPausedDevices` 集合，随 `peer_heal` 偏好 `paused` 持久化（逗号分隔设备 ID/回退 IP）。每张已绑定设备卡片新增自动守护状态按钮「自动守护：看护本机中（点此暂停本机）」/「自动守护：已暂停本机（点此恢复）」/「自动守护：未开启」，点击 `peerHealToggleDevice()` 切换并持久化；`maybePeerAutoHeal()` 完全跳过已暂停设备，恢复时立即重新参与巡检，其他设备不受影响。
- **状态与说明**：自动守护信息行更新为「App 在前台任意页面每 8 秒自动巡检」，并显示「已暂停 N 台设备」「已保护 N 项手动停止」「最近：…」；多机页页脚安全说明补充 3.5.13。既有手动停止保护（`skip`）、失败 60 秒不重试、目标机维护暂停 `peer_hold`、令牌鉴权与不重复部署保持不变。

## 真机验证

- 安装：四台 USB 真机均经 `install-apk.ps1` 安装并复核 `versionName=3.5.13 / versionCode=305`——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、三号机 `d803a8e7`（vivo X21A）、第五台 USB `2020ba9a`（vivo V1921A）。WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。
- 全页面前台守护：一号机保持停留在「概览」页（未进入多机协同页），主机直接向四号机 `POST /api/svc {"port":"5230","action":"stop"}` 返回「Memos 轻量笔记 已停止：✓ 已停止：端口 5230 上没别人了」；等待 15 秒后四号机 `/api/status` 恢复 `running:true`，一号机随后进入多机页显示「已开启：App 在前台任意页面每 8 秒自动巡检 · 最近：✓ 14:23:51 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」。
- 单台暂停：一号机在四号机卡片点击「自动守护：看护本机中（点此暂停本机）」后变为「自动守护：已暂停本机（点此恢复）」，`peer_heal.xml` 记录 `paused=f43c0158db12268c`；主机外部停止四号机 Memos 并等待 16 秒，四号机 `/api/status` 仍为 `running:false`，一号机卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记·停」，未被自动拉起。
- 单台恢复：一号机点击「点此恢复」后，等待 7 秒四号机 `/api/status` 恢复 `running:true`；`peer_heal.xml` 的 `paused` 清空，状态行显示「✓ 14:25:26 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」。
- 手动停止保护回归：一号机四号机管理弹窗点「停止全部运行中（1）」→ 确认「全部停止」→「✓ 批量停止完成：成功 1 项 / 共登记 1 项服务，当前运行 0 项」；等待 12 秒后四号机 `/api/status` 仍为 `running:false`，`peer_heal.xml` 的 `skip=f43c0158db12268c:5230`；点「启动全部已停止（1 项）」→「全部启动」→「✓ 批量启动完成：成功 1 项 / 当前运行 1 项」，`skip` 清空，`/api/status` 恢复 `running:true`。
- frp 按用户要求保持暂停，本版未改动、未测试。

## 交付截图（`artifacts/3.5.13/`）

- `auto-heal-allpages.png`：一号机多机协同页显示自动守护已开启「App 在前台任意页面每 8 秒自动巡检」，最近记录「✓ 14:25:26 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」
- `auto-heal-paused-device.png`：四号机卡片显示「自动守护：已暂停本机（点此恢复）」与服务运行 0 / 共 1 项，外部停止等待 16 秒未被自动拉起