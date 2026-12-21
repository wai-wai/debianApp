# 3.5.14 发版记录 · 跨机手动停止 / 维护暂停保护

- 日期：2026-12-20
- 版本：`3.5.14` / `versionCode 306`
- 构建命令：`gradlew.bat -I artifacts/_build3514.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3514\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,894,502 B
  - sha256：`6ca1922d77bc297b385cc62559bbb91d10f63536af49300cd5eb202be56df2f2`

## 分卷（`artifacts/apk-parts-3.5.14/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `4f6caa0abf490ae5f5c86129f28ddde8453fea7edae44a0911e4c08be391a77b` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,122,342 B | `bdc1abaf1c454d6851806f643ee45c898fd22e5f9a472a8f3b6167c05c456c8b` |

## Gitee Release

- Release：`v3.5.14` · id `1483016` · name「v3.5.14 · 跨机手动停止 / 维护暂停保护」
- 附件：`apk-manifest.json` → 4247455；`apk.part0` → 4247461；`apk.part1` → 4247465；`apk.part2` → 4247466
- 清理：v3.5.12（id 1482847）四个 APK 附件 4246840 / 4246843 / 4246844 / 4246847 已删除（204）；当前保留最近两版 v3.5.13 / v3.5.14 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.14 / 306，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.14`。

## 实现要点

- **维护暂停上报协议**：`PeerManager.SvcInfo` 新增 `held` 字段，解析对端 `/api/status` 的 `held`，仅当本机服务处于 `peer_hold` 维护暂停时在 `/api/status` 输出 `"held": true`。`peerLocalServiceList()` 读取 `peer_hold` 中端口布尔值并传入。
- **本机手动停止写入暂停**：服务详情页「停止服务」在停止并关闭自启/守夜后写入 `peer_hold[port]=true`，toast 提示「停了，已关自启和守夜，并记为手动暂停」；`AutoStart.startPending()` 启动待拉起服务时跳过仍处于 `peer_hold` 的端口。
- **本机主动操作解除暂停**：新增 `clearPeerHoldLocal(port)`，在概览守夜熔断「再试一次」/启动、商店启动、服务详情「重新启动」、frp/mihomo 配置重启与重新加载节点、`restartAllServices()` 全部重启前清除对应端口暂停；远程 `/api/svc start|restart` 既有清除 `peer_hold` 逻辑保持不变。
- **跨机保护与界面**：`maybePeerAutoHeal()` 跳过 `held` 服务；`buildPeerCard()` 服务摘要显示「✓ / ·手动停 / ·停」；`fillPeerServiceRows()` 对 `held` 显示「手动暂停」橙色徽标与「对方手动暂停，自动守护不会拉起；远程启动可恢复」；`buildPeerInspectResultDialog()` 汇总与设备行单独显示手动暂停项并说明不会自动拉起，且不进入「启动全部已停止」清单；多机页页脚安全说明补充 3.5.14。

## 真机验证

- 安装：四台 USB 真机均经 `install-apk.ps1` 安装并复核 `versionName=3.5.14 / versionCode=306`——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、三号机 `d803a8e7`（vivo X21A）、第五台 USB `2020ba9a`（vivo V1921A）。WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。
- 本机手动停止：四号机进入 Memos 轻量笔记详情页点「停止服务」，约 5 秒后 `peer_hold.xml` 为 `5230=true`、端口 5230 关闭；经 `adb forward` 查询 `/api/status` 返回 `{"name":"Memos 轻量笔记","port":"5230","running":false,"held":true}`。
- 自动守护尊重暂停：一号机 `peer_heal` 保持 `enabled=true`，前台停留约 20 秒后四号机 `/api/status` 仍为 `running:false, held:true`；多机卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记 · 手动停」。一号机「一键巡检全部设备」结果显示「服务：运行 0 / 共 1 项 · 手动暂停 1 项」，FRD-AL10 卡片显示「手动暂停 1 项：Memos 轻量笔记（5230）· 自动守护与批量启动不会拉起」，且不出现「启动全部已停止」按钮；管理服务弹窗显示 Memos 行「手动暂停」徽标与「对方手动暂停，自动守护不会拉起；远程启动可恢复」。
- 解除与回归：一号机管理弹窗点「启动」后四号机 `peer_hold.xml` 清空、`/api/status` 恢复 `running:true`；随后在四号机 `run-as` 杀掉 Memos 进程（PID 6294）模拟意外崩溃，1 秒后 `running:false`，约 16 秒后一号机自动守护将其拉起为 `running:true`，`peer_hold.xml` 保持空；再由主机 `POST /api/svc stop` 远程停止后卡片恢复显示「手动停」，远程 `start` 恢复运行。
- frp 按用户要求保持暂停，本版未改动、未测试。

## 交付截图（`artifacts/3.5.14/`）

- `peer-held-card.png`：一号机多机协同页 FRD-AL10 f43c 卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记 · 手动停」
- `peer-held-inspect.png`：一号机多机巡检结果汇总「服务：运行 0 / 共 1 项 · 手动暂停 1 项」，FRD-AL10 卡片单独列出「手动暂停 1 项…自动守护与批量启动不会拉起」且无批量启动按钮
- `peer-held-services.png`：一号机管理四号机服务弹窗中 Memos 行「手动暂停」徽标与说明