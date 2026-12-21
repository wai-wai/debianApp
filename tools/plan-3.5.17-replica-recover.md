# 3.5.17 副本一键恢复

## 背景
3.5.16 已能在副本总览识别「备用未就绪（已装未运行）」与「备用接管中」，但只给提示，用户还需要手动进入对方服务管理或本机服务详情逐个启动，恢复路径偏长。

## 目标
- 单点运行且存在在线已装未运行的备用节点（含手动暂停）时，卡片直接提供「恢复备用节点（N 台可恢复）」按钮：顺序远程启动并解除手动暂停保护，完成后刷新状态并重新展示副本总览。
- 备用接管中（本机已装未运行、在线备用在跑）时，卡片提供「恢复本机服务（:端口）」按钮：复用本机服务远程控制通道启动本机已登记服务，清掉手动暂停并恢复守夜看护，然后刷新副本总览。
- 离线备用节点不可远程启动，继续只显示未就绪提示；有额外空余在线节点时仍保留「部署备用节点」入口。

## 实现要点
- `MainActivity.java`：`ReplicaState` 增加 `unreadyNodes`，`classifyReplica()` 记录未就绪节点；新增 `peerReplicaRecoverableNodes()` 过滤在线、非本机且已登记该端口服务的节点；新增 `recoverReplicaBackups()` / `startReplicaRecoverNext()` 复用 `PeerManager.serviceAction(..., "start")` 顺序执行并维护 `peerSvcBusy`、成功时清除 `peer_heal` 手动跳过标记；新增 `recoverReplicaLocal()` 复用 `peerControlLocalService(port, "start")`。
- 版本升至 `versionCode 309` / `versionName 3.5.17`，构建脚本 `artifacts/_build3517.gradle`。

## 真机验证
- 一号机：让四号机 Syncthing 处于已装未运行（在线手动暂停），副本总览显示「恢复备用节点（1 台可恢复）」；点击后四号机 8384 恢复运行，总览回到「已有备用 ✓ 运行 2 台」。
- 备用接管分支：本机服务停止且备用在跑时显示「恢复本机服务（:端口）」，点击后本机服务恢复、接管状态解除。
- WiFi 测试机继续按要求跳过；frp 保持暂停不改动。