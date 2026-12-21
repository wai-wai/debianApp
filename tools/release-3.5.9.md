# 3.5.9 · 多机远程服务日志 + 一键启动全部已停止

- 版本：`3.5.9` / `versionCode 301`
- 日期：2026-12-20
- APK：`build-359\app\outputs\apk\debug\app-debug.apk`，190,878,118 B
- SHA256：`fbecf80cee97eb7e7479cc565adb75867ca7b33cd853d777fe7693c1f4b269ea`

## 变更

### 远程日志协议（`PeerManager.java`）
- `Host` 接口新增 `void serviceLog(String port, InstallDone done)`：`done.ok` 为真时 `done.msg` 返回日志文本；新增 `SvcLogListener`。
- 新增 `POST /api/svc_log`（Bearer 绑定令牌鉴权）：请求 `{"port":"5230"}`；端口格式不合法 400 `bad_request`，未登记端口 404 `service_not_found`，Host 不可用 503 `unavailable`；服务端调用 `Host.serviceLog` 最长等 12 秒，返回 `{ok, log, message}`；日志超过 24,000 字符时保留尾部并加截断说明。
- 主控端 `PeerManager.serviceLog(Peer, port, listener)`：15 秒超时 POST，失败映射中文提示（含对端冻结/超时说明）；`pairErrText` 补 `service_not_found` / `unavailable` 文案。

### 本机日志读取与界面（`MainActivity.java`）
- 新增 `peerLocalServiceLog(port, done)`：只认 `myServices()` 中已登记端口，执行既有 `svcLogCmd(port)`（读取 `/tmp/agentos-svc-<port>.log` 或旧服务 `/tmp/agentos-web.log` 最后 120 行），输出超过 24,000 字符保留尾部。
- 远端服务行新增「日志」按钮：运行中为 打开 / 日志 / 重启 / 停止，已停止为 启动 / 日志。
- 新增 `showPeerServiceLog(p, si)` 弹窗：标题「「服务名」日志 · 对方名」，说明「端口 x · 只读日志尾部（最多 120 行）」，`ScrollView + TextView` 等宽 10.5sp 可滚动可选中，打开即拉取并滚到底部；按钮「刷新」「关闭」，失败显示原因与息屏冻结提示。
- 有已停止服务时，在汇总行下新增全宽按钮「启动全部已停止（N 项）」；`confirmPeerStartAllStopped` 列出待启动服务并说明不会重启运行中服务；确认后 `runPeerStartAllStopped` 置 `peerSvcBusy`，按顺序对每项调用 `PeerManager.serviceAction(..., "start", ...)`，状态行实时显示「正在启动 i / n：名称」，结束后提示「✓ 批量启动完成：成功 x 项，失败 y 项」并重填列表、刷新卡片。
- 弹窗顶部说明与多机页安全说明同步补 3.5.9 文案。

## 真机验证

四台真机均安装最终包 3.5.9 / 301（`install-apk.ps1` 自动点安装确认页并校验版本）：

| 设备 | 型号 / 系统 | LAN | 安装结果 |
|---|---|---|---|
| 一号机 `KBUSQGGE998HH6R4` | vivo V1986A / Android 12 | 192.168.0.19 | 3.5.9 / 301，12:58:52 |
| 二号机 `192.168.0.15:5555` | vivo V2055A / Android 14 | 192.168.0.15 | 3.5.9 / 301，13:01:58 |
| 三号机 `d803a8e7` | vivo X21A / Android 9 | 192.168.0.8 | 3.5.9 / 301，13:02:36 |
| 四号机 `GSLDU16704010571` | 荣耀 FRD-AL10 / Android 8.0 | 192.168.0.7 | 3.5.9 / 301，13:04:23 |

- **协议 curl 实测**（二号机 192.168.0.15，Memos 5230）：`POST /api/svc_log {"port":"5230"}` 返回 `ok:true` 与日志文本（`Memos 26.11.3 started successfully!`、数据目录、SQLite、端口 5230、Access 模式等）；无令牌 401、端口 `abc` 400、未登记端口 9999 404；远程停止 Memos 后（`running:false`）仍可读取同一份日志。
- **一号机界面实测**：多机协同页 V2055A 卡片显示「服务：运行 1 / 共 1 项 · Memos 轻量笔记✓」；管理弹窗中运行中服务提供 打开 / 日志 / 重启 / 停止。点「日志」弹窗标题「「Memos 轻量笔记」日志 · V2055A 2dd3」，完整显示 `agentos-svc-5230.log` 最后 120 行内容（270 字节）。远程停止 Memos 后弹窗显示「共登记 1 项服务，当前运行 0 项」、顶部出现「启动全部已停止（1 项）」，服务行提供 启动 / 日志；点该按钮弹出确认框列出「Memos 轻量笔记（端口 5230）」及顺序启动说明；点「全部启动」约 6 秒后显示「✓ 批量启动完成：成功 1 项」、服务恢复「运行中」，卡片摘要同步回到运行 1 / 1。
- **回归**：四机升级后既有绑定保留；`/api/status` 仍正常上报 3.5.9 与 services；frp 按用户要求继续暂停，本版未改动、未测试。

## 截图

- `artifacts/3.5.9/peer-service-log.png`：一号机查看二号机 Memos 远程日志弹窗（等宽字体完整日志）。
- `artifacts/3.5.9/peer-batch-stopped.png`：远程停止后弹窗显示「启动全部已停止（1 项）」与服务行 启动 / 日志。
- `artifacts/3.5.9/peer-batch-done.png`：一键启动完成后提示「批量启动完成：成功 1 项」、Memos 恢复运行中。
- `artifacts/3.5.9/peer-batch-confirm.png`：启动全部已停止确认框（列出服务与端口）。

## Gitee

- 新建 Release `v3.5.9`（id `1482592`），上传 `apk-manifest.json`（4246076）、`apk.part0`（4246081）、`apk.part1`（4246084）、`apk.part2`（4246085）。
- 清理 v3.5.7 旧 APK 附件（4245435 / 4245469 / 4245477 / 4245482）腾出配额，保留最近两版 APK 附件 v3.5.8 / v3.5.9。
- `dist/app-update.json` 更新为 3.5.9 / 301（apkUrl 指向 v3.5.9 发布页）。
- `artifacts/_split.py` 指向 `build-359` / `apk-parts-3.5.9` / 3.5.9 / 301。