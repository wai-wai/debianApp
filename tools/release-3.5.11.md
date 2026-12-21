# 3.5.11 发版记录 · 远程批量服务操作：全部重启 / 全部停止（带计划预览）

- 日期：2026-12-20
- 版本：`3.5.11` / `versionCode 303`
- 构建命令：`gradlew.bat -I artifacts/_build3511.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3511\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,894,502 B
  - sha256：`53231e8466c2897f5c07ece206e26cc553f948468aaca319a2ff679b23739cf4`

## 分卷（`artifacts/apk-parts-3.5.11/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `8869da8bcb29f55ed7cb7362c4ee77210c72714251ae0fef0c92699a5a8e78ea` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,122,342 B | `4943a245aa1fa08977f5a84babc4f93078efe3085055879df3e7e366ff77d623` |

## Gitee Release

- Release：`v3.5.11` · id `1482752` · name「v3.5.11 · 远程批量服务操作：全部重启 / 全部停止（带计划预览）」
- 附件：`apk-manifest.json` → 4246607；`apk.part0` → 4246611；`apk.part1` → 4246612；`apk.part2` → 4246613
- 清理：v3.5.9（id 1482592）四个 APK 附件 4246076 / 4246081 / 4246084 / 4246085 已删除（204）；当前保留最近两版 v3.5.10 / v3.5.11 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.11 / 303，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.11`。

## 真机验证

- 按用户说明本轮跳过 WiFi 在线机（`192.168.0.15:5555`，正在测试其他软件，保持 3.5.10 未安装、未打扰）。
- 已安装 3.5.11 / 303 并复核 `dumpsys package` 的三台：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、三号机 `d803a8e7`（vivo X21A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）。
- 测试样本：一号机通过既有「分发部署」向四号机部署 Memos 轻量笔记（5230），显示「分发完成：成功 1 · 跳过 0 · 失败 0」「服务：运行 1 / 共 1 项 · Memos 轻量笔记✓」。
- 一号机打开四号机「管理服务（运行 1 / 1）」：顶部显示「重启全部运行中（1）」「停止全部运行中（1）」。
- 停止全部：确认预览「停止全部运行中（1 项） · 将按顺序停止「FRD-AL10 f43c」上 1 项运行中服务：· Memos 轻量笔记（端口 5230）」→ 全部停止 → 显示「✓ 批量停止完成：成功 1 项 / 共登记 1 项服务，当前运行 0 项」，服务行显示 ○ 已停止、启动/日志，顶部出现「启动全部已停止（1 项）」。
- 启动全部：确认后「✓ 批量启动完成：成功 1 项 / 当前运行 1 项」，恢复 ● 运行中。
- 重启全部：确认预览列出 FRD-AL10 f43c / Memos 轻量笔记（端口 5230）与短暂中断说明 → 全部重启 → 显示「✓ 批量重启完成：成功 1 项」；`/api/status` 返回 `version 3.5.11`、`services:[{"name":"Memos 轻量笔记","port":"5230","running":true}]`。
- frp 按用户要求保持暂停，本版未改动、未测试。

## 交付截图（`artifacts/3.5.11/`）

- `peer-batch-buttons.png`：管理弹窗顶部新增重启全部运行中（1）/ 停止全部运行中（1）
- `peer-stop-confirm.png`：停止全部计划预览确认框
- `peer-stop-done.png`：批量停止完成「成功 1 项」与启动全部已停止入口
- `peer-restart-done.png`：批量重启完成「成功 1 项」