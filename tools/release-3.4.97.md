# 3.4.97 · 安全体检加固后自动实时验证 + HTTPS 手动开关更可靠

- 版本：`3.4.97` / `versionCode 289`
- 日期：2026-12-19
- APK：`build-397\app\outputs\apk\debug\app-debug.apk`，154,659,434 B
- SHA256：`4d5f2f0ad8f36edfbd5a681310d0900d7e87ea08e4b8970ec0410aa2dca443ba`

## 变更

### 安全体检加固后自动实时验证（`MainActivity.java`）
- 将 3.4.93 的实时验证逻辑抽成同步的 `buildSecurityLiveAudit()`（返回 `LiveAuditResult`：明细、通过/异常/跳过计数、摘要）；手动「实时验证」按钮改为调用它，行为保持不变。
- `runSecurityHarden()` 在随机密码与 HTTPS 加固结束后自动执行一遍实时验证：对运行中的服务真发请求确认随机口令可登、旧默认口令/无认证被拒，并对 HTTPS 入口实测（带密码放行、无认证 401），结果写入 App 日志（不含明文密码）。
- `showSecurityAudit(banner, live)` 支持追加【实时验证】小节并重算标题：全部通过时显示「安全体检 · 通过 · 实时验证通过 N（跳过 M）」，有异常时计入待加固项数并保留「立即加固」按钮；toast 同步带上实时验证摘要。

### HTTPS 手动开关修复（`MainActivity.java`）
- 修复 `runHttpsToggle()` 用 `TaskRunner.submitSilent` 回调里的 `t.textNow()` 判断 `HTTPS-ON/HTTPS-OFF` 的竞态误报（脚本会拉起 nginx/Caddy 常驻进程，任务回调可能早于末尾输出写入，导致实际成功却提示失败）：开启改为后台执行 + 轮询 `securityHttpsNeeded()`，关闭改为后台执行 + 轮询 `httpsOn()` 直到门户与 8448 都撤掉；成功后写入 `caddyproxy` 签名。
- 开/关完成后立即调用 `refreshSecuritySubtitle()` 刷新概览「HTTPS 与证书」「安全体检」两张卡副标题，并记录日志「HTTPS 手动开关：已开启/已关闭 成功/失败」。

## 真机验证

- 二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19），最终包 `lastUpdateTime=2026-12-19 22:06:11`，`versionName=3.4.97 / versionCode 289`。
  - HTTPS 手动开关：打开「HTTPS 与证书」→ 点「关掉 HTTPS 与 SSL ›」→ 确认「关掉」→ 约 10 秒后弹窗状态变为「HTTPS 与 SSL 未开启（8091 / 8088 的 http 入口照常可用）」，按钮变为「开 HTTPS + SSL（自签证书）›」；再点开启 → 约 11 秒恢复「HTTPS 与 SSL 已开启 · 统一导航 8448 / 内置服务 HTTPS 1 个 / 门户 8443 / 影视站 8444」，关闭弹窗后概览副标题即时显示「已开启 · 门户 8448 + 服务 HTTPS 1 + 影视站 8444 · 证书有效」。改走真实配置轮询，不再依赖任务输出文本。
  - 加固后自动实时验证：人为删除 Caddyfile 里的 `AGENTOS-PROXY-BEGIN..END` 反代块 → 重启 App 概览显示「安全体检：HTTPS 加密入口待补齐 · 点这里一键加固」→ 点开「安全体检 · 1 项待加固」→ 点「立即加固」约 14 秒后自动弹出：「安全体检 · 通过 · 实时验证通过 2（跳过 1）」，顶部「【本次加固】随机强密码 + HTTPS 加密入口（本次已补齐）；实时验证：通过 2 · 跳过 1」，正文【实时验证】「✓ Caddy：实时验证通过（随机密码 200 · 无认证 401 被拒）/ · qBittorrent 下载机：服务没在跑，跳过实时验证 / ✓ 苹果CMS：首页实时可达 HTTP 200（后台登录已在加固流程校验）」；关闭弹窗后概览即时刷新为「3 个内置服务均已设随机强密码」。App 日志记录「一键加固 HTTPS 入口：已补齐」「安全体检实时验证：实时验证：通过 2 · 跳过 1」。
- 一号机 `2020ba9a`（vivo V1921A，Android 10，LAN 192.168.0.5），最终包 `lastUpdateTime=2026-12-19 22:06:37`，`versionName=3.4.97 / versionCode 289`。
  - 概览显示「HTTPS 与证书：已开启 · 门户 8448 + 服务 HTTPS 7 + 影视站 8444 · 证书有效」「安全体检：9 个内置服务均已设随机强密码」；点开安全体检直接「安全体检 · 通过」，无「立即加固」按钮；9 个服务随机强密码与 7 个 HTTPS 加密入口全部 ✓。
- 两机最终包均通过 `android-apk-install` 技能自动安装（versionCode 289、versionName 3.4.97、lastUpdateTime 已校验）。
- frp 按用户要求继续暂停，本版未改动、未测试 frp。

## Gitee

- 新建 Release v3.4.97，上传 `apk-manifest.json / apk.part0 / apk.part1`。
- 清理 v3.4.95 的旧 APK 附件（保持最近两版 v3.4.96 与 v3.4.97），v3.4.95 保留说明页。
- `dist/app-update.json` 更新为 3.4.97 / 289（apkUrl 指向 v3.4.97 发布页）。
- `artifacts/_split.py` 指向 `build-397` / `apk-parts-3.4.97` / 3.4.97 / 289。