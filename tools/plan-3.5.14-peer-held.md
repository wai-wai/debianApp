# 3.5.14 规划 · 跨机手动停止 / 维护暂停保护

- 版本：`3.5.14` / `versionCode 306`
- 目标：让「手动停止」意图跨设备生效，自动守护不再把其他手机本机手动停止（或维护暂停）的服务重新拉起。

## 背景

3.5.12 手动停止保护只记录在发起操作的控制器本机（`peer_heal` 的 `skip`）。如果用户直接在被管理手机的本机服务页点「停止服务」，目标机虽关闭自启/守夜并把 `peer_hold` 留空，但其他已绑定并开启自动守护的手机会看到 `running=false` 并远程拉起，违背用户手动停止的意图。此外目标机 App 重启时 `AutoStart.startPending()` 只检查 auto 标记，不会跳过持久化的 `peer_hold` 维护暂停端口。

## 需求

1. **本机手动停止写入维护暂停**：服务详情页点「停止服务」后，除既有 `setServiceAuto(false)`、`setServiceWatch(false)` 外，把 `peer_hold` 偏好该端口写为 `true`（持久化）；toast 提示已记为手动暂停。
2. **`/api/status` 上报 `held`**：`PeerManager.SvcInfo` 新增 `final boolean held`（四参构造），`peerLocalServiceList()` 读取本机 `peer_hold` 端口写入；服务端 `/api/status` 在 `held=true` 时输出 `"held":true`（旧版本无此字段，解析默认 false）；`PeerManager` 解析 `held`。
3. **自动守护跳过对端手动暂停**：`maybePeerAutoHeal()` 对 `si.running || si.held` 均跳过；状态行/绑定卡片能看出该服务是手动暂停（卡片服务摘要显示「·手动停」）。
4. **巡检不把维护暂停当作待恢复停止项**：`buildPeerInspectResultDialog()` 将非运行服务区分为 `held`（手动暂停/维护暂停）与普通停止；`held` 不进入「启动全部已停止」批量清单，汇总与设备行注明手动暂停项数/标注。
5. **本机重启/启动解除维护暂停**：新增 `clearPeerHoldLocal(port)`，在概览卡片启动/「再试一次」、服务商店启动、服务详情「重新启动」、配置修改后的重启、全部重启服务等本机主动启动入口清除对应端口的 `peer_hold`；既有远程 `/api/svc start|restart` 已清除，保持不变。
6. **开机自启遵守维护暂停**：`AutoStart.startPending()` 跳过 `peer_hold` 为 true 的端口，避免目标机 App 进程重启后把远程维护暂停的服务自动拉起。
7. **兼容**：令牌鉴权、绑定/部署去重、全页面前台自动守护、单台暂停、60 秒失败不重试、frp 保持暂停均不变。

## 真机验证计划

1. 四台 USB 真机安装 3.5.14 / 306（WiFi 机按要求跳过）。
2. 四号机本机进入 Memos 服务详情点「停止服务」→ 检查 `peer_hold.xml` 端口 5230=true；主机 `GET /api/status`（或一号机刷新）显示 Memos `running:false, held:true`。
3. 一号机开启自动守护并刷新四号机状态，等待 15 秒以上确认 Memos 未被自动拉起；卡片摘要显示「Memos 轻量笔记·手动停」或类似标注；巡检汇总不把该服务列为可一键启动停止项。
4. 一号机远程「启动全部已停止」或管理弹窗对 Memos 启动 → 四号机服务恢复运行，`peer_hold.xml` 空，`/api/status` 返回 `running:true` 且无 `held`。
5. 回归：外部直接 `POST /api/svc stop` 停止四号机 Memos → 一号机自动守护仍能自动拉起（`held` 被远程启动清除），记录最近结果。
6. 发版：README、tools/release-3.5.14.md、app-update.json、分卷、Release、保留最近两版（删 v3.5.12 旧 APK 附件）、commit/push/tag、交付 APK+截图。