# 3.5.22 全套差集安装负载均衡与分批下发

## 背景
3.5.21 让副本自动补齐可以一次规划全部可补项并分批下发，但多机协同页的「全套差集安装（自动推荐）」仍存在两个不足：
1. 分配时只看本次已分配项数，不看每台手机当前已装了多少服务，已有 11~12 项服务的手机仍可能与只有 1 项服务的空闲手机分到相近数量的新服务，无法充分利用空闲手机。
2. 远端一次收到全部推荐项（如 5 项）只下发一个部署任务，没有沿用 3.5.21 的「每批最多 2 项」分批节奏与确认框轮次说明。

## 方案
- `PeerPerfTarget` 增加 `existing`（当前已装的可远程部署服务数）：本机取 `peerLocalDeployableKeys().size()`，远端取 `p.installed` 中去重且可部署的数量。
- 新增 `peerDeployableInstalledCount(PeerManager.Peer)` 与 `peerPreferTarget(c, best)`：先比较 `existing + assigned.size()`（当前总负载，优先空闲手机），负载相同再比较本次已分项数、性能评分、磁盘余量。
- `showFullSetDiffInstall` 与 `peerReplicaDeployPlan` 统一使用该比较器；全套差集确认框展示每台设备当前已装数、推荐新增数、补齐后约多少项、本机顺序安装或远端分几批及共约几轮，执行时远端按每批最多 2 项切分后依次 `startPeerDeploy`。
- 全套差集执行后 toaster 汇总总项数、本机安装项数与远端批次数并刷新设备状态。

## 影响文件
- `app/src/main/java/com/agentos/vmprobe/MainActivity.java`
- `app/build.gradle.kts`（versionCode 314 / versionName 3.5.22）
- `artifacts/_build3522.gradle`、`artifacts/_split.py`

## 验证要点
- 三台在线真机（四号机 FRD-AL10、五号机 V1921A、三号机 vivo X21A）安装 3.5.22。
- 四号机作为主控打开「全套差集安装（自动推荐）」，确认框显示各机当前已装数（三号机明显更少），推荐新增项优先落到空闲手机并展示分批数/轮次。
- 点「开始安装」后远端分批下发、逐批顺序安装；安装完成后核对 `/api/status` 的 `installedKeys` 与可远程部署服务覆盖数提升。

## 实施结果（2026-12-20）
- 3.5.22 / 314 构建 APK 190,910,886 B，sha256 `53bb718e12414faa2e8b94c270bd50daf73af62c0b93cb91a1222309f0c52ea6`。
- 四号机 `GSLDU16704010571`、五号机 `2020ba9a`、三号机 `d803a8e7` 均安装并复核 versionName=3.5.22 / versionCode=314；WiFi 机跳过；frp 保持暂停。
- 四号机多机协同页（在线五号机、三号机，一号机离线）：全套可远程部署 19 项已覆盖 11 项、缺 8 项。确认框显示四号机当前已装 11 项推荐 1 项（Radicale，本机顺序安装）、五号机当前已装 11 项推荐 1 项（Gatus，1 批）、三号机当前已装 5 项推荐 6 项（Gitea、OpenList、aria2、Vaultwarden、ntfy、Readeck，分 3 批下发），共约 3 轮。
- 执行后四号机 `installedKeys` 12 项（新增 radicale，12/12 运行）、五号机 13 项（新增 gatus，13/13 运行，含 mihomo）、三号机 11 项（新增 gitea/openlist/aria2/vaultwarden/ntfy/readeck，6 个新服务全部运行；原有 Syncthing 仍为手动暂停）。
- 四号机多机协同页刷新为「全套可远程部署 19 项 · 本机+已绑定设备已覆盖 19 项，缺 0 项」；截图 `artifacts/3.5.22/{confirm,done,peers}.png`。