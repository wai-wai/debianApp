# 3.4.92 · 一键安全体检 + 全部日志打包导出

- 版本：`3.4.92` / `versionCode 284`
- 日期：2026-12-19
- APK：`build-392\app\outputs\apk\debug\app-debug.apk`，153,457,466 B
- SHA256：`e1135c7e1a550d834d9475daae1980888f6e079b71f909130845aafe9bb750a1`

## 变更

### A. 一键安全体检（MainActivity.java）
- 概览「常用操作」新增「安全体检」卡片，副标题实时统计已登记内置服务里还没设随机强口令的数量；全部通过时显示「N 个内置服务均已设随机强密码」。
- 点开弹窗逐服务列出：FileBrowser / Gotify / qBittorrent / Navidrome / Memos / Caddy / mihomo / 苹果CMS / AdGuard Home 的随机密码或 Secret 状态（只显示位数，不显示明文）；frp 显示「已暂停」。
- 判定「随机强口令」= 至少 12 位且不是 admin / admin888 / agentos123 / agentos / 占位符。
- 同时检查访问入口：Caddy HTTPS 8448 统一导航、Caddy 门户 Basic Auth、HTTPS 总开关、SSH 是否默认关闭，并提示明文 HTTP 不要映射到公网。
- 有弱口令/未设口令时提供「立即加固」按钮，线程内调用 `hardenServiceAuthNow()` 并回报剩余未完成项；全部通过则只显示「知道了 / 关闭」。
- `hardenServiceAuthNow()` 改为与安全体检共用 `tplKeyOfDir()` 服务识别逻辑，避免两套映射漂移。

### B. 全部日志一键打包 zip（MainActivity.java、DiagBundle.java）
- 概览「常用操作」新增「打包全部日志」卡片：后台线程把以下内容合成一个 zip：
  - `rootfs/tmp/*.log`（服务日志、sshd 日志、模板执行日志）各保留最后 512 KB
  - `files/app.log`、`files/boot-log.txt`
  - `files/tasks/*.out` 最近任务输出各保留最后 128 KB
  - `info.txt`：打包时间、App 版本、已登记服务列表
- zip 先写应用私有 `files/diag/agentos-logs-<时间>.zip`，再通过 MediaStore 写公共「下载」目录（`application/zip`，Android 10+ 无需存储权限）；老系统退化到公共 Download 路径。
- 完成后 toast 告知打包份数与落盘位置，例如「已打包 58 份日志 → 下载/agentos-logs-….zip」。

## 真机验证

- 一号机 `2020ba9a`（vivo V1921A，Android 10）：`lastUpdateTime=2026-12-19 18:51:01`，`versionName=3.4.92 / versionCode=284`。
  - 概览安全体检副标题「9 个内置服务均已设随机强密码」。
  - 安全体检弹窗：Caddy 14 位、qBittorrent 16 位、Gotify 14 位、Navidrome 16 位、mihomo 16 位、苹果CMS 12 位、Memos 16 位、AdGuard Home 12 位、FileBrowser 14 位；HTTPS 8448 + Caddy Basic Auth 已启用；SSH 默认关闭。
  - 打包日志：生成 `agentos-logs-20261219-185236.zip`（59,694 B），下载目录与 `files/diag` 均有副本；PC 拉取后 `zipfile.testzip()=None`，共 58 个条目（rootfs-tmp 日志 + app/boot 日志 + 29 份任务输出 + info.txt）。
- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12）：`lastUpdateTime=2026-12-19 18:51:27`，`versionName=3.4.92 / versionCode=284`。
  - 安全体检副标题「3 个内置服务均已设随机强密码」；弹窗：Caddy 14 位、qBittorrent 16 位、苹果CMS 12 位，HTTPS 8448 + Caddy Basic Auth 已启用，SSH 默认关闭。
  - 打包日志：生成 `agentos-logs-20261219-185354.zip`（113,919 B），`/sdcard/Download` 可见。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.92，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.90 的旧 APK 附件（保持最近两版 APK：v3.4.91 与 v3.4.92），v3.4.90 保留说明页。
- `dist/app-update.json` 更新为 3.4.92 / 284（apkUrl 指向 v3.4.92 发布页）。