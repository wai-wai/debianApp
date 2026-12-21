# 3.4.96 · 安全体检「一键加固」补齐 HTTPS 入口 + 加固提速 + 概览即时刷新

- 版本：`3.4.96` / `versionCode 288`
- 日期：2026-12-19
- APK：`build-396\app\outputs\apk\debug\app-debug.apk`，154,658,090 B
- SHA256：`d23914f5dacccf8b997ab50e885e1480b4af7ebc0ea965af91197faec67003e0`

## 变更

### 一键加固扩展到 HTTPS 入口 + 自动复检（`MainActivity.java`）
- 新增 `securityHttpsNeeded()`：Caddy 已装且以下任一不满足即为待补齐——HTTPS 8448 未开、证书缺失、Caddyfile 无 `basic_auth`、Caddyfile 里服务反代块数量少于已登记可反代服务数。
- 概览「安全体检」副标题在弱口令之外增加「HTTPS 加密入口待补齐 · 点这里一键加固」。
- `runSecurityAudit()` 重构为 `showSecurityAudit(String banner)`：报告支持顶部显示本次加固摘要；HTTPS 反代缺失/门户未开/证书缺失均标 ✗ 并提示点「立即加固」；弹窗标题和按钮按「弱口令 + HTTPS 待补齐」合计项数判断。
- `runSecurityHarden()`：先跑 `hardenServiceAuthNow()`，再跑 `hardenSecurityHttpsNow()`（写 `.https-map` → `plantMaccmsSiteConf()` → 后台执行 `https-toggle.sh on` 重建证书/nginx 门户/Caddy 8448/服务反代块），完成后 toast 并自动弹出复检报告，标题「安全体检 · 通过」且顶部带「【本次加固】随机强密码 + HTTPS 加密入口（本次已补齐）」。

### 加固提速与概览卡片即时刷新
- `assets/tpl/https-toggle.sh`：IP 未变时不再强制重签证书（`tls-gen.sh --ip` 自身在 IP 变化时会自动重签），自测 curl 超时缩短，避免每次加固都重新生成 RSA 密钥。
- 加固流程改走 `startSvcAsync` 后台执行 + 轮询 `securityHttpsNeeded()` 判定补齐（配置变化后留 2.2 秒等 Caddy 重启），不再用阻塞式 `nativeExecExternal` 等到 90 秒超时；二号机实测「立即加固」从约 90 秒降到约 8 秒（连界面复检 10.7 秒内出现通过弹窗）。
- 新增 `homeSecuritySub / homeHttpsSub` 与 `refreshSecuritySubtitle()`：加固完成以及回前台自动同步反代块后，立即刷新概览「安全体检」「HTTPS 与证书」两张卡的副标题，无需重进概览页。

## 真机验证

- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）：`lastUpdateTime=2026-12-19 21:37:44`，`versionName=3.4.96 / versionCode 288`。
  - 人为删除 Caddyfile 里的服务反代块 → 重启 App：概览显示「安全体检：HTTPS 加密入口待补齐 · 点这里一键加固」；点开弹窗标题「安全体检 · 1 项待加固」，内容「✗ 内置服务 HTTPS 加密入口还没生成——点下方『立即加固』自动补齐」，按钮「立即加固」。
  - 点「立即加固」约 8 秒后自动复检：弹窗刷新为「安全体检 · 通过」+「【本次加固】随机强密码 + HTTPS 加密入口（本次已补齐）」+「✓ 内置服务 HTTPS 加密入口已开启（1 个 · 8449 起 · 同一证书 + 统一 Basic Auth 防爆破）」，Caddyfile 恢复 1 个反代块。
  - 关闭弹窗后概览即时刷新：「安全体检：3 个内置服务均已设随机强密码」「HTTPS 与证书：已开启 · 门户 8448 + 服务 HTTPS 1 + 影视站 8444 · 证书有效」。
- 一号机 `2020ba9a`（vivo V1921A，Android 10，LAN 192.168.0.5）：`lastUpdateTime=2026-12-19 21:38:10`，`versionName=3.4.96 / versionCode 288`。
  - 概览显示「HTTPS 与证书：已开启 · 门户 8448 + 服务 HTTPS 7 + 影视站 8444 · 证书有效」「安全体检：9 个内置服务均已设随机强密码」。
  - 点开安全体检弹窗直接「安全体检 · 通过」，无「立即加固」按钮；9 个服务随机强密码与 7 个 HTTPS 加密入口全部 ✓，不误报待补齐。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.96，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.94 的旧 APK 附件（保持最近两版 v3.4.95 与 v3.4.96），v3.4.94 保留说明页。
- `dist/app-update.json` 更新为 3.4.96 / 288（apkUrl 指向 v3.4.96 发布页）。