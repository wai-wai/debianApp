# 3.5.12 · 多机自动守护：服务意外停止自动拉起（手动停止保护）

- 版本：`3.5.12` / `versionCode 304`
- 日期：2026-12-20
- 前置：3.5.10 多机一键巡检、3.5.11 远程批量重启/停止

## 目标

多机协同目前需要人工点巡检或进管理弹窗才能发现服务停了。3.5.12 增加可选「自动守护」：
1. 多机协同页新增「自动守护：已关闭（点开启）/ 已开启（发现停止自动启动）」开关，状态持久化到 SharedPreferences（`peer_heal`，默认关闭）。
2. 开启后，只要本机停留在多机协同页且 App 在前台，每约 8 秒随状态刷新检查所有已绑定在线设备；发现已登记服务 `running=false` 且不是用户通过本机手动停止的，就自动调用既有 `/api/svc start` 拉起，一次只执行一个动作（复用 `peerSvcBusy` 防并发）。
3. **手动停止保护**：通过本机对某个服务执行「停止」或「停止全部运行中」成功后，将该设备+端口记入保护集合（持久化），自动守护不会拉起它；之后在本机执行「启动 / 重启 / 启动全部 / 重启全部」成功后解除保护。开启守护开关时清空保护集合，开始全新守护。
4. 失败退避：自动启动失败记下原因与时间，同一设备+端口 60 秒内不重试；状态行显示最近一次自动守护结果（时间、设备、服务、成功/失败原因）以及当前保护数量。
5. 页面说明自动守护仅在本机处于多机协同页前台时工作；frp 保持暂停。
6. 真机验证发现：远端 `/api/svc stop` 停掉的服务会被对方本地「守夜」（每 60 秒）重新拉起，导致远程停止不可持续。3.5.12 同步修复：`peerControlLocalService()` 远程停止成功后写入 `peer_hold` 维护暂停（持久化），`svcWatchScan()` 跳过暂停中的端口；远程启动/重启成功后解除暂停并清零守夜失败计数，让守夜恢复看护。

## 实现

- `MainActivity.java`：
  - 新增字段 `peerAutoHeal`、`peerAutoHealRunning`、`peerAutoHealBtn/Info`、`peerHealLastNote`、`peerHealSkip`、`peerHealFailAt`；`onCreate` 读取 `peer_heal` 的 `enabled/skip`。
  - 多机页 `inspectBtn` 下新增自动守护开关按钮与状态说明文字；`togglePeerAutoHeal()` 切换并保存，开启时清空保护集合、提示并立即尝试；`updatePeerAutoHealUi()` 刷新按钮颜色/文案与状态行。
  - `refreshBoundPeers()` 主线程收尾调用 `updatePeerAutoHealUi()` 与 `maybePeerAutoHeal()`；后者遍历在线绑定设备，跳过已运行、保护集合内和 60 秒内失败过的端口，调用 `PeerManager.serviceAction(p, port, "start", ...)` 并在回调中记录成功/失败、toast、刷新绑定卡片与状态。
  - `runPeerServiceAction()`、`startPeerNextBatch()` 成功后调用 `peerHealMarkSkip(p, port, "stop".equals(action))`；3.5.10 跨设备批量启动 `startInspectNext()` 成功后解除保护。
  - 页脚安全说明补充 3.5.12；`versionCode 304` / `versionName 3.5.12`。
- `app/build.gradle.kts` 与 `artifacts/_build3512.gradle`。

## 验收

- 构建 3.5.12 APK，按用户说明跳过 WiFi 在线机，安装可用 USB 设备并复核版本。
- 一号机多机协同页打开自动守护，按钮显示「自动守护：已开启（发现停止自动启动）」，状态行显示已开启说明。
- 用外部请求（绕过主控手动停止保护）停止四号机 Memos（5230）后等待 ≤12 秒：自动守护自动拉起，状态行显示「✓ HH:mm:ss 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」，`/api/status` 返回 running=true，截图。
- 开启守护状态下在一号机通过远程管理弹窗执行「停止全部运行中」停止 Memos：等待 ≥12 秒服务保持已停止，状态行显示「已保护 1 项手动停止」，验证手动停止不会被自动拉起，截图。
- 通过「启动全部已停止」恢复后，保护解除，服务运行中。
- 发版：分卷上传、Release v3.5.12、清理 v3.5.10 APK 附件（保留 v3.5.11/v3.5.12）、README 与 app-update 更新、commit/push、交付 APK 与截图。