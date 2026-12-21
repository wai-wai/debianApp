# 3.5.10 发版记录 · 多机一键巡检 + 跨设备启动全部已停止

- 日期：2026-12-20
- 版本：`3.5.10` / `versionCode 302`
- 提交：`700e65f`（feat: 3.5.10 多机一键巡检 + 跨设备启动全部已停止）；标签 `v3.5.10`
- 构建命令：`gradlew.bat -I artifacts/_build3510.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3510\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,894,502 B
  - sha256：`de8b5c2dd39c2c4a0df93ccd7ce1b8385cf082ae84b103c57909e7721ffe1941`

## 分卷（`artifacts/apk-parts-3.5.10/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `3e1be8827b90773a4536a6a99b57ed04c9aea5fae724b64986556a34a0717acf` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,122,342 B | `da34f233401610fa459a58dad6f31fda847670d94b65af62330901329e932470` |

## Gitee Release

- Release：`v3.5.10` · id `1482641` · name「v3.5.10 · 多机一键巡检 + 跨设备启动全部已停止」
- 附件：`apk-manifest.json` → 4246285；`apk.part0` → 4246291；`apk.part1` → 4246293；`apk.part2` → 4246296
- 清理：v3.5.8（id 1482541）四个 APK 附件 4245888 / 4245907 / 4245917 / 4245918 已删除（204）；当前保留最近两版 v3.5.9 / v3.5.10 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.10 / 302，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.10`。

## 真机验证

- 四台均通过 `install-apk.ps1` 安装最终 APK 并校验 `versionName=3.5.10 / versionCode=302`：
  - 一号机 `KBUSQGGE998HH6R4`（vivo V1986A / Android 12 / 192.168.0.19）
  - 二号机 `192.168.0.15:5555`（vivo V2055A / Android 14 / 192.168.0.15）
  - 三号机 `d803a8e7`（vivo X21A / Android 9 / 192.168.0.8）
  - 四号机 `GSLDU16704010571`（荣耀 FRD-AL10 / Android 8.0 / 192.168.0.7）
- 一号机多机协同页点「一键巡检全部设备」：结果弹窗显示「巡检时间 13:20:07 · 已绑定 3 台 / 在线 2 台 · 离线 1 台 / 服务：运行 0 / 共 1 项 · 已停止 1 项」；V2055A 卡片显示 `v3.5.10 · 已装 1 项 · 服务运行 0 / 共 1` 与「已停止 1 项：Memos 轻量笔记（5230）」；X21A 显示离线提示；FRD-AL10 显示在线、未登记服务。
- 点「启动全部已停止（1）」确认框列出 `V2055A 2dd3 / Memos 轻量笔记（5230）`；点「全部启动」约 6 秒后汇总弹窗显示 `批量启动完成 / 成功 1 项`；`/api/status` 返回 `running:true`，重新巡检显示「服务：运行 1 / 共 1 项 · 全部运行中」与「已登记服务全部运行中 ✓」。
- 巡检结果卡片点「管理服务（运行 1 / 1）」正常进入「管理「V2055A 2dd3」的服务」远程弹窗（打开/日志/重启/停止）。
- 初始构建发现总服务数为 0 时汇总误显示「全部运行中」以及启动按钮换行，已在最终包修正为「暂无登记服务」和「启动全部已停止（N）」；最终包重新安装四台并复测。
- frp 按用户要求保持暂停，本版未改动、未测试。

## 交付截图（`artifacts/3.5.10/`）

- `peer-inspect-result.png`：巡检结果（在线 2 / 离线 1，V2055A 已停止 1 项，提供启动全部已停止（1））
- `peer-inspect-confirm.png`：跨设备启动确认框
- `peer-inspect-done.png`：批量启动完成「成功 1 项」
- `peer-inspect-allok.png`：启动后重新巡检显示全部运行中 ✓