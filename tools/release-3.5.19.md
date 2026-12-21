# 3.5.19 · 副本按性能自动补齐

## 功能
- 服务副本总览头部新增「按性能自动补齐备用（可补 N 项）」：只处理单点运行且尚无任何备用安装记录的服务，已有备用、备用未就绪（由 3.5.18 一键修复）、备用接管中、未运行的服务不重复部署。
- 复用已绑定在线手机上报的性能数据，沿用资源门槛：磁盘预留 800 MB、内存预留 250 MB，按模板体量与性能评分分配候选。
- 分配策略：轻量服务优先（模板体量从小到大），优先分给当前已分配项数最少、评分更高且存储余量更足的设备；每台每次最多 2 项，资源不足时装多少是多少。
- 确认弹窗列出各节点性能摘要、推荐部署项、本次未分配（每台上限或余量不足）跳过项，以及离线或性能未知设备；点「开始补齐」复用 `startPeerDeploy` 分发，对方已装模板自动跳过。
- 无可用方案但存在候选时，在按钮位置给出说明提示。

## 实现
- `MainActivity.java`：新增 `REPLICA_DEPLOY_MAX_PER_PEER = 2`、`ReplicaDeployPlan`、`peerReplicaDeployPlan(nodes, shown)`、`confirmReplicaAutoDeploy(plan)`；在副本总览批量修复按钮下方展示自动补齐按钮/提示。
- 版本升至 `versionCode 311` / `versionName 3.5.19`；构建脚本 `artifacts/_build3519.gradle`。

## 真机验证
- 一号机 / 四号机 / 第五台 USB 真机安装并复核 `versionName=3.5.19 / versionCode=311`；三号机 `d803a8e7` 锁屏数字密码无法无人值守解锁，保持 3.5.16；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。
- 一号机副本总览显示「按性能自动补齐备用（可补 2 项）」，确认弹窗显示 `FRD-AL10 f43c` 评分 81、推荐部署 `restic 备份仓库` 与 `Shiori 书签稍后读`，并列出每台上限或余量不足未分配的 10 项。
- 点「开始补齐」后四号机接收任务并依次安装启动：`/api/status` 最终 `installedKeys` 含 `shiori`、`restic`，服务运行 `Shiori 8094=true`、`restic 8096=true`、`Syncthing 8384=true`、`Memos 5230=true`。
- 返回一号机副本总览刷新为「服务副本：共 16 项 · 已有备用 4 项 · 单点运行 10 项 · 未运行 2 项」；Shiori 与 restic 均显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。

## 发版
- Gitee Release `v3.5.19`（id `1484690`）：附件 `apk-manifest.json` 4251978、`apk.part0` 4251983、`apk.part1` 4251992、`apk.part2` 4251997；上传前清理 v3.5.17（id `1484276`）旧 APK 附件 4250889 / 4250893 / 4250895 / 4250896（204），保留最近两版 v3.5.18 / v3.5.19。
- `dist/app-update.json` → 3.5.19 / 311；`artifacts/_split.py` 指向 `build-3519` / `apk-parts-3.5.19` / 3.5.19 / 311。
- APK：191,577,877 B，sha256 `f148b9578c43038f60d8bc65b1376b0fc6a412e1b9fbc32e50aec8d1c366754f`。