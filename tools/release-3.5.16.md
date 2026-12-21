# 3.5.16 发版记录 · 副本冗余体检增强

- 日期：2026-12-20
- 版本：`3.5.16` / `versionCode 308`
- 构建命令：`gradlew.bat -I artifacts/_build3516.gradle assembleDebug --offline -q`
- 最终 APK：`D:\work\virtual\build-3516\app\outputs\apk\debug\app-debug.apk`
  - 大小：190,910,886 B
  - sha256：`18e7c317e88c574901b0d04927ef244f02410bce340918fdd0a0d1a7fbbce98c`

## 分卷（`artifacts/apk-parts-3.5.16/`）

| 文件 | 大小 | sha256 |
| --- | --- | --- |
| apk-manifest.json | 662 B | — |
| apk.part0 | 83,886,080 B | `86bfe39425b5ea2629383fdb6bee41a1b2dc862c3358d6d951775709b99ecb8b` |
| apk.part1 | 83,886,080 B | `c8d3c25ab438f22b32b896bceced6fba14025ac9cda249ae9bc951da3652d692` |
| apk.part2 | 23,138,726 B | `a540358aa8eadb7c4103ce2cdda41690ea6750457aab9c172102895cd23b2b33` |

## Gitee Release

- Release：`v3.5.16` · id `1483924` · name「v3.5.16 · 副本冗余体检增强」
- 附件：`apk-manifest.json` → 4249594；`apk.part0` → 4249625；`apk.part1` → 4249632；`apk.part2` → 4249633
- 清理：上传前删除 v3.5.14（id 1483016）旧 APK 附件 4247455 / 4247461 / 4247465 / 4247466（204），释放 1 GB 仓库附件配额；首次上传 part0 返回 400「文件大小已超出仓库附件配额：1 GB」，清理后重传成功。当前保留最近两版 v3.5.15 / v3.5.16 的 APK 附件。
- `dist/app-update.json` 更新为 3.5.16 / 308，apkUrl 指向 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.16`。

## 实现要点

- **副本状态模型**（`MainActivity.java`）：新增 `ReplicaState` 与 `classifyReplica(t, nodes)`，按本机与每个已绑定节点的模板已装、服务登记、运行、手动暂停、在线状态，将每个服务归为 0 未运行 / 1 单点运行 / 2 已有备用 / 3 备用接管中；`ReplicaStats` / `replicaStats()` 统计总数、已有备用、单点运行、备用接管、未运行；抽出 `peerReplicaShownTemplates()` 复用已装可远程部署模板过滤。
- **副本总览增强**：头部新增汇总行（风险时橙色、完整时绿色）；单点但有其它已装节点未运行/离线/手动暂停/未登记服务时显示「备用未就绪（已装未运行：…）」，无候选时提示先恢复已有已装节点；本机已装未运行但备用在跑时显示「备用接管中 ✓」；0 台运行时列出已装节点与手动暂停提示。
- **巡检接入**：`showPeerInspectDialog()` 在后台线程刷新设备并采集 `peerReplicaNodes()`，传入 `buildPeerInspectResultDialog(ps, replicaNodes)`；巡检结果弹窗新增服务副本摘要行（共 N 项 · 已有备用 A 项 · 单点运行 B 项 · [备用接管 C 项] · [未运行 D 项]），有风险时追加「点此查看并补备用 ›」，点击关闭巡检并打开副本总览。
- `app/build.gradle.kts` 升至 `versionCode 308` / `versionName 3.5.16`；构建脚本 `artifacts/_build3516.gradle`。

## 真机验证

- 安装：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、三号机 `d803a8e7`（vivo X21A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）均经 `install-apk.ps1` 安装并复核 `versionName=3.5.16 / versionCode=308`。三号机首次因锁屏双指上滑提示无法解锁导致安装未进行，稍后恢复后重试成功。WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过。
- 巡检副本摘要：一号机打开「一键巡检全部设备」，结果顶部出现「服务副本：共 16 项 · 已有备用 1 项 · 单点运行 14 项 · 未运行 1 项 · 点此查看并补备用 ›」；点击该摘要行直接关闭巡检并打开服务副本总览。
- 备用部署与已有备用：一号机向在线四号机 `FRD-AL10 f43c`（192.168.0.7）部署 Syncthing 同步盘作为备用节点，四号机 `/api/status` 返回已装 `syncthing`、8384 运行中；一号机副本总览显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。
- 备用未就绪：临时 `am force-stop com.agentos.vmprobe` 关闭四号机 App 模拟备用离线后，巡检摘要变为「已有备用 0 项 · 单点运行 14 项 · 未运行 2 项」，副本总览 Syncthing 显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c（离线））」并提示先恢复已有已装节点；重新启动四号机 App 并远程恢复 Syncthing / Memos 后回到「已有备用 1 项 / 运行 2 台」。frp 保持暂停，未改动未测试。

## 交付截图（`artifacts/3.5.16/`）

- `inspect-replica.png`：一号机多机巡检结果顶部新增服务副本摘要行与「点此查看并补备用 ›」入口
- `replica-ok.png`：副本总览顶部汇总与 Syncthing「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」
- `replica-unready.png`：四号机离线后 Syncthing 显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c（离线））」