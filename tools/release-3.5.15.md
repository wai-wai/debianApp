# 3.5.15 发版记录 · 多机服务副本 / 备用节点

- 日期：2026-12-20
- 版本：`3.5.15` / `versionCode 307`
- 构建命令：`gradlew.bat -I artifacts/_build3515.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3515\app\outputs\apk\debug\app-debug.apk`
  - 大小：191,548,009 B
  - sha256：`5981416001369b6800335d23f365a6fd586a5ed3ecf8efcf9511e588ee2119a8`

## 分卷（`artifacts/apk-parts-3.5.15/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `7d3163e20ade3027c6fdd38540870079c5960fd27e17af6b28b802b41b4b4392` |
| apk.part1 | 83,886,080 B | `af72af6af03b4c0f9f771c5ff7900ffbae1744460ea4e824296f612a5bdd5030` |
| apk.part2 | 23,775,849 B | `5e60443cc76809b265224005f2b553cc02afa4c642b5eba06881633c89b1510e` |

## Gitee Release

- Release：`v3.5.15` · id `1483449` · name「v3.5.15 · 多机服务副本 / 备用节点」
- 附件：`apk-manifest.json` → 4248330；`apk.part0` → 4248382；`apk.part1` → 4248385；`apk.part2` → 4248386
- 清理：上传前先删除 v3.5.13（id 1482891）旧 APK 附件 4246994 / 4246995 / 4246996（以及此前已删除的 manifest 4246990，204），释放 1 GB 仓库附件配额；当前保留最近两版 v3.5.14 / v3.5.15 的 APK 附件。删除 Gitee Release 附件接口需要 URL 末尾带 `/`，否则返回 404。
- `dist/app-update.json` 更新为 3.5.15 / 307，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.15`。

## 实现要点

- **集群节点模型**：`PeerReplicaNode` 记录本机与每台已绑定设备的已装模板 key、登记服务（端口/运行/手动暂停）、在线状态；本机数据来自 `peerLocalDeployableKeys()` 与 `peerLocalServiceList()`，对端来自 `PeerManager.peersSnapshot()`。
- **副本总览**：`showPeerReplicaOverview()` 按模板中心顺序列出本机或已绑定设备上已装的可远程部署服务，统计在线运行节点、已装节点、手动暂停节点；运行 ≥2 台显示「已有备用 ✓ 运行 n 台」，仅 1 台运行显示「单点运行：… · 暂无备用节点」，0 台运行显示当前 0 台运行及已装节点。弹窗支持「刷新节点状态」和「关闭」。
- **一键部署备用节点**：`peerReplicaMissingCandidates()` 只从在线（非本机）、未安装该模板、端口未被占用的已绑定设备中选候选，按 `peerPerfScore` 从高到低排序（未上报性能排最后）；`showReplicaDeployPicker()` 展示「推荐 · 设备名 · IP / 评分 · 可用内存 · 可用存储」，点击后调用 `startPeerDeploy(target, singletonList(t.key))` 复用既有 `/api/deploy` 安装并启动，已装设备不会出现在候选里。
- **两处真机问题修复**：`showPeerReplicaOverview()` 的 `portAlive()` 会连接本机端口，放到后台线程取快照后再回主线程构造弹窗，避免主线程 `NetworkOnMainThreadException` 让所有本机服务被误判成 0 运行；候选弹窗改用自定义垂直列表替代 `setMessage + setItems` 混用，避免候选列表不显示。
- 入口：`buildPeersPage()` 在「一键巡检全部设备」下方新增全宽按钮「服务副本 / 备用节点（跨设备）」，页脚安全说明补充 3.5.15；`app/build.gradle.kts` 升至 `versionCode 307` / `versionName 3.5.15`。

## 真机验证

- 安装：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，3.5.15 最终版 / 307）、三号机 `d803a8e7`（vivo X21A，3.5.15 最终版 / 307）、第五台 USB `2020ba9a`（vivo V1921A，3.5.15 最终版 / 307）经 `install-apk.ps1` 安装并复核版本。四号机 `GSLDU16704010571` 之前已安装 3.5.15 / 307 候选构建（16:03 安装）；最终复装阶段该机 USB 掉线、`adb connect 192.168.0.7:5555` 超时，未能复装最终修订版。WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过。
- 种子服务状态：一号机重装后服务自启恢复，`/api/status` 显示 15 项登记服务，其中 13 项运行（含 Syncthing 8384、OpenList 5244、Gitea 3000、苹果CMS 8091 等）；三号机已装 `filebrowser,syncthing,adguardhome,memos,navidrome`。
- 副本总览：一号机打开「服务副本 / 备用节点」显示「节点：本机 + 已绑定 3 台（在线 1 台）」，Syncthing 8384、OpenList 5244 等已装服务先显示「单点运行：本机 V1986A a71c · 暂无备用节点」并提供「部署备用节点（1 台可选）」按钮；三号机为在线候选。
- 候选推荐：点 Syncthing 卡片「部署备用节点（1 台可选）」，候选弹窗显示「推荐 · vivo X21A 7b4c · 192.168.0.8 / 评分 89 · 可用内存 2507.8 MB · 可用存储 74707.4 MB」，无其它已装节点。
- 部署闭环：点选候选后一号机 toast「正在把「Syncthing 同步盘」部署到「vivo X21A 7b4c」作为备用节点…」；三号机进入「正在装 Syncthing 同步盘 · 登记到「我的服务」并起服务…」；轮询三号机 `/api/status`，`installedKeys` 出现 `syncthing` 且服务 `8384:running=true`。
- 备节点确认：返回一号机重新打开副本总览显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、vivo X21A 7b4c」，单点卡片与多台卡片并存；frp 按用户要求继续暂停，未改动未测试。

## 交付截图（`artifacts/3.5.15/`）

- `replica-single.png`：一号机服务副本总览的单点运行状态与「部署备用节点（1 台可选）」按钮
- `replica-picker.png`：部署备用节点候选弹窗，推荐 vivo X21A 并显示性能评分与可用资源
- `replica-done.png`：部署完成后 Syncthing 显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、vivo X21A 7b4c」