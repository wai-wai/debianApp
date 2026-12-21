# 3.5.17 发版记录 · 副本一键恢复

- 日期：2026-12-20
- 版本：`3.5.17` / `versionCode 309`
- 构建命令：`gradlew.bat -I artifacts/_build3517.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3517\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,910,886 B
  - sha256：`488e43999151b109e024bef3450b0792b9593502b29db85fa1fe1cf079ec7a84`

## 分卷（`artifacts/apk-parts-3.5.17/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `ce3c47f0cc2ae88813b6349a1567cfc6890f2364ac7e3d0138196dc7cf622f7c` |
| apk.part1 | 83,886,080 B | `c8d3c25ab438f22b32b896bceced6fba14025ac9cda249ae9bc951da3652d692` |
| apk.part2 | 23,138,726 B | `7ba13f87a458eb42c7b1b7e3e9f9a005a71ba38b9000da537e579491bfa4121c` |

## Gitee Release

- Release：`v3.5.17` · id `1484276` · name「v3.5.17 · 副本一键恢复」
- 附件：`apk-manifest.json` → 4250889；`apk.part0` → 4250893；`apk.part1` → 4250895；`apk.part2` → 4250896
- 清理：上传前删除 v3.5.15（id 1483449）旧 APK 附件 4248330 / 4248382 / 4248385 / 4248386（204），保留最近两版 v3.5.16 / v3.5.17 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.17 / 309，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.17`。

## 实现要点

- `MainActivity.java`：`ReplicaState` 增加 `unreadyNodes`，`classifyReplica()` 在每个未运行/未登记/离线/手动暂停节点分支记录原始节点；新增 `peerReplicaRecoverableNodes(t, state)` 过滤在线、非本机、已登记该端口服务的可恢复节点。
- 新增 `recoverReplicaBackups(t, nodes)` 与 `startReplicaRecoverNext()`：复用 `PeerManager.serviceAction(p, t.port, "start", cb)` 顺序启动全部可恢复备用节点，成功时清除 `peer_heal` 手动跳过标记并汇总成功/失败 toast；复用 `peerSvcBusy` 防重入，结束后 `refreshBoundPeers(true)` 并延时重新展示副本总览。
- 新增 `recoverReplicaLocal(t)`：复用 `peerControlLocalService(t.port, "start", cb)` 启动本机已登记服务，内部清除 `peer_hold` 手动暂停保护并恢复自动守护，完成后刷新并重新展示总览。
- 副本总览卡片：kind==1 且存在可恢复备用时显示「恢复备用节点（N 台可恢复）」，kind==3 显示「恢复本机服务（:端口）」；两种状态仍有空余在线节点时保留「部署备用节点 / 再部署一台备用节点」入口，都无候选时显示未就绪提示。
- `app/build.gradle.kts` 升至 `versionCode 309` / `versionName 3.5.17`；构建脚本 `artifacts/_build3517.gradle`。

## 真机验证

- 安装：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）经 `install-apk.ps1` 安装并复核 `versionName=3.5.17 / versionCode=309`。三号机 `d803a8e7` 当前锁屏为数字密码界面，无法无人值守解锁，安装失败保持 3.5.16；PE-TL10 Android 6.0 低于 minSdk 26 不可安装；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停未改动。
- 一号机为控制端，四号机 `FRD-AL10 f43c`（192.168.0.7）在线。通过接口停止四号机 Memos（5230，手动暂停保护 `held=true`），刷新巡检/副本总览后显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c 手动暂停）」与「恢复备用节点（1 台可恢复）」；点击后 toast 汇总恢复完成，四号机 `/api/status` 返回 5230 `running=true` 且手动暂停保护解除，重新打开的总览显示「已有备用 1 项」与 Memos「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。
- 备用接管：通过接口停止一号机本机 Memos（5230）模拟接管，刷新巡检显示「服务：运行 1 / 共 2 项 · 手动暂停 1 项」及服务副本摘要「备用接管 1 项」，副本总览 Memos 显示「备用接管中 ✓：FRD-AL10 f43c 运行中（本机手动暂停）」与「恢复本机服务（:5230）」；点击后本机 `/api/status` 返回 5230 `running=true` 且 `held` 解除，总览回到「已有备用 1 项」。测试后两台手机 Syncthing 8384 与 Memos 5230 均恢复运行，一号机自动守护重新开启。

## 交付截图（`artifacts/3.5.17/`）

- `recover-unready.png`：Memos 卡片显示「备用未就绪（FRD-AL10 f43c 手动暂停）」与「恢复备用节点（1 台可恢复）」
- `recover-ok.png`：恢复完成后 Memos 显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」
- `recover-local.png`：本机暂停且备用运行时 Memos 显示「备用接管中 ✓：FRD-AL10 f43c 运行中（本机手动暂停）」与「恢复本机服务（:5230）」