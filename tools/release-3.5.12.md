# 3.5.12 发版记录 · 多机自动守护（发现服务意外停止自动远程启动）

- 日期：2026-12-20
- 版本：`3.5.12` / `versionCode 304`
- 构建命令：`gradlew.bat -I artifacts/_build3512.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3512\app\outputs\apk\debug\app-debug.apk`
  - 大小：191,540,926 B
  - sha256：`67e5a99ab82ea8d7d3c0de2306d43fc501cc765ce661126c3678bde86c5ddc2e`

## 分卷（`artifacts/apk-parts-3.5.12/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `21a41f7301d2b062b91890989a0720bb3af14c6515926b928cce2e0fd28a7af4` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,768,766 B | `2ba451da30e80401c643949eaf5ce3cb1451ad8a35c7749e91bec297967a5fa8` |

## Gitee Release

- Release：`v3.5.12` · id `1482847` · name「v3.5.12 · 多机自动守护（发现服务意外停止自动远程启动）」
- 附件：`apk-manifest.json` → 4246840；`apk.part0` → 4246843；`apk.part1` → 4246844；`apk.part2` → 4246847
- 清理：v3.5.10（id 1482641）四个 APK 附件 4246285 / 4246291 / 4246293 / 4246296 已删除（204）；当前保留最近两版 v3.5.11 / v3.5.12 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.12 / 304，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.12`。

## 实现要点

- **自动守护**：多机协同页新增全宽开关按钮「自动守护：已关闭（点开启）」，开启后持久化到 `peer_heal` 偏好。停留多机协同页时随每约 8 秒的 peerTick 刷新检查全部已绑定在线设备，发现非运行中服务自动调用 `/api/svc start`，状态行显示最近一次结果「✓ HH:mm:ss 自动启动 设备 / 服务（端口）」。
- **手动停止保护**：通过本机远程管理执行停止/停止全部成功后记录跳过键 `peerId:port`（`peer_heal` 偏好的 `skip`）；自动守护跳过这些项，界面显示「已保护 N 项手动停止」；之后远程手动启动/重启成功会解除保护。自动启动失败记录时间，60 秒内不重试。关闭再开启自动守护会清空保护与失败重试状态。
- **与本地守夜的配合修复（真机验证发现）**：远程 `/api/svc stop` 停掉服务后，对方 App 本地「守夜」原本会在 60 秒周期内把 watch=1 的服务重新拉起，导致远程停止不可持续。修复：`peerControlLocalService()` 远程停止成功后写入 `peer_hold` 偏好的端口维护暂停（持久化），`svcWatchScan()` 跳过暂停中的端口；远程启动/重启成功后移除暂停、清零守夜失败计数并解除内存暂停，让守夜恢复看护。

## 真机验证

- 安装：四台 USB 真机均安装最终版 3.5.12 / 304（`dumpsys package` 复核 versionName=3.5.12 / versionCode=304）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A，14:05:53）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10，14:07:53）、三号机 `d803a8e7`（vivo X21A，14:09:11，安装确认页按钮坐标手动点「继续安装」）、新第五台 USB `2020ba9a`（vivo V1921A，14:10:21）。WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。
- 自动守护开启：一号机进入多机协同页，点击自动守护开关后显示「自动守护：已开启（发现停止自动启动）」，说明行「已开启：每 8 秒随状态刷新自动巡检」。
- 自动拉起：主机直接向四号机 `POST /api/svc {"port":"5230","action":"stop"}` 返回「Memos 轻量笔记 已停止：✓ 已停止：端口 5230 上没别人了」；等待后一号机状态行出现「✓ 14:11:39 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」，四号机 `/api/status` 返回 `running:true`。
- 手动停止保护：重置自动守护后，一号机打开四号机「管理服务（运行 1 / 1）」→「停止全部运行中（1）」→ 确认「全部停止」→ 显示「✓ 批量停止完成：成功 1 项 / 共登记 1 项服务，当前运行 0 项」，Memos ○ 已停止；回顶部状态行显示「已开启：每 8 秒随状态刷新自动巡检 · 已保护 1 项手动停止 · 最近：✓ 14:11:39 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」。四号机 `peer_hold.xml` 记录 `5230=true`，一号机 `peer_heal` 的 `skip` 记录 `f43c0158db12268c:5230`；等待 32 秒及后续界面操作超过 1 分钟后再次查询四号机 `/api/status`，Memos 仍为 `running:false`（不再被本地守夜拉回）。
- 恢复与解除：一号机在四号机管理弹窗点击「启动全部已停止（1 项）」→ 确认「全部启动」→ 显示「✓ 批量启动完成：成功 1 项 / 共登记 1 项服务，当前运行 1 项」，Memos 恢复 ● 运行中；四号机 `peer_hold.xml` 变为空 `<map />`，一号机 `peer_heal.xml` 的 `skip` 清空，`/api/status` 返回 `running:true`。
- frp 按用户要求保持暂停，本版未改动、未测试。

## 交付截图（`artifacts/3.5.12/`）

- `auto-heal-enabled.png`：一号机多机协同页自动守护已开启状态
- `auto-heal-done.png`：外部停止四号机 Memos 后自动守护状态行显示「✓ 14:11:39 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」
- `auto-heal-protected-dialog.png`：一号机管理四号机弹窗「✓ 批量停止完成：成功 1 项 / 当前运行 0 项」
- `auto-heal-protected.png`：手动停止保护状态行「已保护 1 项手动停止」（此时等待 32 秒以上四号机服务保持停止）