# 3.5.20 · 副本自动补齐支持本机目标

## 功能
- `peerReplicaDeployPlan(nodes, shown)` 在原有已绑定在线设备之外，加入当前操作本机作为备用节点目标：本机未安装该模板、端口不空、且当前没有其他模板安装任务时参与统一性能分配。
- 分配策略不变：轻量服务优先，每台（含本机）每次最多 2 项，磁盘预留 800 MB、内存预留 250 MB；已有备用、备用未就绪、备用接管中、未运行的服务不重复部署；已装模板或端口被占不参与。
- 本机正在安装其他服务时在自动方案中暂不占用本机，无方案提示中会说明本机忙碌。
- 确认弹窗区分「本机（设备名）」与远端设备；确认后本机推荐项通过 `startLocalPerfInstall` 排队顺序安装，远端项继续走 `startPeerDeploy` 分发；toast 汇总本机安装项数。

## 实现
- `MainActivity.java`：`ReplicaDeployPlan` 增加 `localBusy`；`peerReplicaDeployPlan` 加入 `peerLocalPerfTarget()` 并将本机未装候选纳入分配；`confirmReplicaAutoDeploy` 支持本机安装与文案更新；自动补齐按钮说明与无方案提示同步更新。
- 版本升至 `versionCode 312` / `versionName 3.5.20`；构建脚本 `artifacts/_build3520.gradle`。

## 真机验证
- 四号机 `GSLDU16704010571`（荣耀 FRD-AL10，3.5.20 / 312）作为主控，绑定在线五号机 `2020ba9a`（vivo V1921A ee05，3.5.20 / 312）与离线一号机；三号机锁屏数字密码未解锁保持 3.5.16；WiFi 在线机按要求跳过；frp 保持暂停。
- 四号机升级后启动 Memos，五号机 9 项已装服务保持运行；副本总览显示「服务副本：共 11 项 · 已有备用 1 项 · 单点运行 10 项」「按性能自动补齐备用（可补 4 项）」。
- 确认弹窗显示：本机（FRD-AL10 f43c）评分 81，推荐部署 2 项：FileBrowser 文件管理、AdGuard Home 广告过滤；V1921A ee05 评分 89，推荐部署 2 项：restic 备份仓库、Shiori 书签稍后读；本次未分配 6 项；另 1 台离线。
- 点「开始补齐」后约 90 秒核验：四号机 `/api/status` 的 `installedKeys` 新增 `filebrowser`、`adguardhome` 且对应服务运行中；五号机 `installedKeys` 新增 `restic`、`shiori` 且 8096 / 8094 运行中。
- 返回四号机副本总览刷新为「服务副本：共 11 项 · 已有备用 5 项 · 单点运行 6 项」，自动补齐按钮更新为「可补 3 项」。

## 发版
- Gitee Release `v3.5.20`（id `1484842`）：附件 `apk-manifest.json` 4252444、`apk.part0` 4252447、`apk.part1` 4252456、`apk.part2` 4252460；上传前清理 v3.5.18（id `1484615`）旧 APK 附件 4251747 / 4251751 / 4251754 / 4251756（204），保留最近两版 v3.5.19 / v3.5.20。
- `dist/app-update.json` → 3.5.20 / 312；`artifacts/_split.py` 指向 `build-3520` / `apk-parts-3.5.20` / 3.5.20 / 312。
- APK：190,910,886 B，sha256 `6b65c83bedff61d69ce3b00ccc5d283ef54b4048e6ab09f3aec99fe51ab99fa0`。