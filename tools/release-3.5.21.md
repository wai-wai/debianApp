# 3.5.21 · 副本一键补齐全部可补（连续多轮/多批次）

## 功能
- `peerReplicaDeployPlan(nodes, shown)` 取消单台总数 2 项限制：按性能评分、可用内存/存储预算与轻量优先规则，一次分配全部可补项；磁盘预留 800 MB、内存预留 250 MB，已有备用/未就绪备用/备用接管中/未运行的服务不重复部署，本机与在线已绑定设备共同参与。
- `confirmReplicaAutoDeploy(plan)` 统计总项数与批次数（`REPLICA_DEPLOY_MAX_PER_PEER = 2`）：确认框显示「本机顺序安装」和远端「分 N 批下发」，标题/开头说明共约几轮；仅真正因资源或性能门槛不足的项进入跳过列表。
- 执行时本机项交给 `startLocalPerfInstall` 排队顺序安装；远端同一设备超过 2 项时按每批最多 2 项切分后依次调用 `startPeerDeploy` 下发，远端单线程部署队列逐批顺序执行。
- 按钮改为「按性能自动补齐全部备用（可补 N 项）」，提示文案同步说明分批下发规则。

## 实现
- `MainActivity.java`：`peerReplicaDeployPlan` 移除 `assigned.size() >= REPLICA_DEPLOY_MAX_PER_PEER` 限制；`confirmReplicaAutoDeploy` 增加轮次/批次数计算、分批 `startPeerDeploy` 循环与新文案；按钮及说明更新。
- 版本升至 `versionCode 313` / `versionName 3.5.21`；构建脚本 `artifacts/_build3521.gradle`；分卷脚本指向 `build-3521` / `apk-parts-3.5.21` / 3.5.21 / 313。
- 规划文档：`tools/plan-3.5.21-replica-all-batches.md`。

## 真机验证
- 三台在线真机均升级 3.5.21 / 313：四号机 `GSLDU16704010571`（荣耀 FRD-AL10，评分 81，原 3.5.20 / 312）、五号机 `2020ba9a`（vivo V1921A，评分 89，原 3.5.20 / 312）、三号机 `d803a8e7`（vivo X21A，评分 89，原 3.5.16 / 308，已解锁）；三号机通过四号机「手动 IP 绑定」+ 三号机确认码「同意绑定」加入四号机绑定列表，四号机副本总览显示已绑定 3 台（在线 2 台）。WiFi 机按要求跳过；frp 保持暂停。
- 五号机作为主控（已绑定在线四号机）：副本总览显示「服务副本：共 11 项 · 已有备用 4 项 · 单点运行 7 项」「按性能自动补齐全部备用（可补 6 项）」。
- 确认弹窗显示 6 项：本机（V1921A ee05）推荐安装 Syncthing 同步盘 1 项（顺序安装）；FRD-AL10 f43c 推荐部署 Gotify 消息推送、Caddy 网站服务器、Navidrome 音乐库、苹果CMS 影视站、qBittorrent 下载机 5 项（分 3 批下发）；共约 3 轮。
- 点「开始补齐」后，五号机本机先安装并运行 Syncthing 8384；四号机按批次依次安装 qBittorrent 8085、Navidrome 4533、苹果CMS 8091、Gotify 5255、Caddy 8088（其中苹果CMS需 apt 安装 PHP 等依赖约 10 分钟），每批 2 项由远端部署队列串行执行，无重复安装。
- 完成后核验：四号机 `/api/status` `installedKeys` 为 filebrowser,syncthing,maccms,adguardhome,memos,navidrome,gotify,qbittorrent,caddy,shiori,restic（11 项），服务端口 8080 / 8384 / 8091 / 5060 / 5230 / 4533 / 5255 / 8085 / 8088 / 8094 / 8096 全部运行；五号机 installedKeys 12 项（含新增 syncthing），服务 12 项全部运行（含 8384）。五号机副本总览刷新为「服务副本：共 11 项 · 已有备用 11 项 · 单点运行 0 项」，各服务均显示「已有备用 ✓ 运行 2 台：本机 V1921A ee05、FRD-AL10 f43c」。

## 发版
- Gitee Release `v3.5.21`（id `1485056`）：附件 `apk-manifest.json` 4253023、`apk.part0` 4253029、`apk.part1` 4253035、`apk.part2` 4253038；上传前清理 v3.5.19（id `1484690`）旧 APK 附件 4251978 / 4251983 / 4251992 / 4251997（204），保留最近两版 v3.5.20 / v3.5.21。
- `dist/app-update.json` → 3.5.21 / 313；`artifacts/_split.py` 指向 `build-3521` / `apk-parts-3.5.21` / 3.5.21 / 313。
- APK：190,910,886 B，sha256 `26c7d63c11e9731aa3d543acbd64cfa1a7a9825bd124b3e5b7704b4b80dae2dc`。