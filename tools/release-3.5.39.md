# 3.5.39 发布记录

## 版本
- versionName：`3.5.39`
- versionCode：`331`
- 构建：`gradlew.bat clean assembleDebug -I artifacts/_build3539.gradle --offline`（JDK17，输出 `build-3539`）
- APK：190,992,966 B，sha256 `6df9c6f3c0d9bca9bba93f49c0562efec59720cc9317039c5ce43358647398ca`

## 功能
- 日志总览 `/services/logs` 每张卡片新增操作表单：运行中显示「重启服务」，未运行显示「启动服务」；复用 `/services/control` 与 `h.controlService`，携带 `back=logs`。
- `handleServiceControl` 支持 `back=logs`：操作完成后 303 回到 `/services/logs?msg=<结果>#svc-<端口>`，总览页顶部显示绿色结果横幅；未带 `back=logs` 时保持回首页原行为。
- 未运行卡片黄框淡黄底（`.stopcard`，错误红框优先），meta 增加「已停止 N」胶囊；卡片增加 `id="svc-<端口>"` 锚点；按钮点击后禁用并提示「处理中…」。
- 日志页、下载、筛选高亮自动刷新、首页启停、Basic Auth 均不回归。

## 真机与电脑端验证
- 五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）通过 `install-apk.ps1` 安装成功：versionName 3.5.39 / versionCode 331，lastUpdateTime 2026-12-21 11:52:28；桌面图标启动后前台运行。
- HTTPS 8446（Basic Auth）：`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.39 (331)`、`httpsPort=8446`、`httpsAvailable=true`；`/services/logs` 200（18,459 字节），17 张卡片：9 个「重启服务」、8 个「启动服务」、17 个 `back=logs` 表单、2 张黄框停止卡、11 张红框错误卡、meta 含「已停止 8」。
- 操作实测：
  - POST `port=3000&action=restart&back=logs` → 303，`Location: /services/logs?msg=Gitea 私有 Git 已重启…%23svc-3000`；跟随访问显示横幅「✓ Gitea 私有 Git 已重启：✓ 端口 3000 上没别人了，接着起」。
  - POST `port=8080&action=start&back=logs` → 303，`Location: /services/logs?msg=FileBrowser 文件管理 已启动…`；跟随访问显示横幅「✓ FileBrowser 文件管理 已启动：✓ 端口 8080 上没别人了，接着起」。
- 回归：非法 action 400、未登记端口 404、未认证 401、HEAD 200、HTTP 8086 总览 200。
- 截图：`artifacts/3.5.39/logs-actions.png`（1000x1991 整页，含横幅、黄框停止卡、红框错误卡、重启/启动按钮）、`artifacts/3.5.39/logs-banner-action.png`（1000x800 顶部特写）。
- 其余手机：三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机按用户要求跳过，晚上统一回归；frp 保持暂停。

## 分卷
目录 `artifacts/apk-parts-3.5.39/`：
- `apk-manifest.json`：662 B，sha256 `e0c407d8a64b38db4dec716204085c2bfa936e4c361a0764371fc3e9fbdd6aa4`
- `apk.part0`：83,886,080 B，sha256 `caadc10c3f3edb36386bd5f2d8adac1d88e39266b37c344427e4fa1b39a7211e`
- `apk.part1`：83,886,080 B，sha256 `75045e601cd4e316aa6ed340bd3d8fd22f1c897a80db89fa9cdf6b825a754dfa`
- `apk.part2`：23,220,806 B，sha256 `4e02aa1b83bd4d756428fb6d45a12d96516b1796c1c2dc8e334ec8714ba8ae37`
- 合并 sha256 与 APK 一致：`6df9c6f3c0d9bca9bba93f49c0562efec59720cc9317039c5ce43358647398ca`

## Gitee Release
- Release `v3.5.39`，id `1487445`，标题「v3.5.39 日志总览卡片直接启动与重启服务」。
- 上传前删除旧版 v3.5.37 的 4 个 APK 附件（`4260184`/`4260190`/`4260194`/`4260196`），仓库仅保留最近两版 APK 附件（v3.5.38 / v3.5.39）。
- 新附件：`apk-manifest.json`（`4260564`）、`apk.part0`（`4260568`）、`apk.part1`（`4260571`）、`apk.part2`（`4260572`）。
- 匿名下载校验：4 个附件均 HTTP 200，大小与 sha256 与本地一致；manifest 标注 3.5.39/331 与 APK sha256。
- 发布时自动生成的 tag 指向旧 HEAD，提交后用 annotated tag `v3.5.39` 强制推送修正。

## 回填
- `README.md` 顶部进度表新增 P155、末尾新增 3.5.39 小节与两张截图。
- `tools/roadmap-remaining.md` 第 9 项标记已完成。
- `dist/app-update.json` 更新为 3.5.39 / 331。
- `artifacts/_split.py` 指向 `build-3539` / `apk-parts-3.5.39` / 3.5.39 / 331。