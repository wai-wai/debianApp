# 3.5.18 副本批量一键修复

## 背景
3.5.17 已能对单个服务一键恢复备用节点或本机服务，但多机环境下往往同时存在多项可恢复副本（多个单点服务对应的已装未运行备用节点、以及备用接管中的本机服务），需要逐张卡片点击。

## 目标
- 副本总览顶部新增「一键修复全部可恢复（N 项）」：汇总当前所有可恢复动作，确认后顺序执行，结束时汇总成功/失败并刷新总览。
- 巡检结果的服务副本摘要追加「可一键修复 N 项」，点击摘要仍进入副本总览执行。
- 可恢复项定义沿用 3.5.17：
  - 单点运行 + 在线、非本机、已登记端口服务的已装未运行备用节点 → 恢复备用（远程 start，并清除手动跳过标记与对端手动暂停）；
  - 备用接管中（本机已装未运行、备用在跑）→ 恢复本机服务（本机 start，清除 peer_hold 并恢复自动守护）。
- 不做新装服务、不触碰其它运行中服务；离线备用节点仍只提示不自动处理。

## 实现要点
- `MainActivity.java`：新增 `ReplicaFixAction`、`peerReplicaFixActions(nodes, shown)`；`showPeerReplicaOverviewWith()` 顶部加入批量修复按钮；新增 `confirmReplicaFixAll()`、`runReplicaFixAll()`、`startReplicaFixNext()`（进度弹窗 + `peerSvcBusy`/`peerInspectBusy` 防并发，远端走 `PeerManager.serviceAction`，本机走 `peerControlLocalService`）；`buildPeerInspectResultDialog()` 摘要行追加可修复数量。
- 版本升至 `versionCode 310` / `versionName 3.5.18`，构建脚本 `artifacts/_build3518.gradle`。

## 真机验证
- 一号机副本总览先出现多项可恢复项（四号机 Syncthing / Memos 已装未运行 + 本机 Memos 被备用接管），顶部显示「一键修复全部可恢复（3 项）」。
- 确认弹窗列出每项动作；执行后进度逐项推进，完成弹窗汇总成功项，两台手机服务全部 running，副本总览恢复「已有备用」。
- WiFi 测试机按用户要求跳过；frp 保持暂停不改动。