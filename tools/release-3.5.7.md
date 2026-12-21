# 3.5.7 · 旧内核兼容（Android 8/9）+ 多机协同体验修复

- 版本：`3.5.7` / `versionCode 299`
- 日期：2026-12-20
- APK：`build-357\app\outputs\apk\debug\app-debug.apk`，190,949,510 B
- SHA256：`cd4aa8a9d80577200a8279685efeb46c301c0e7d84fe3434bac2165f2006136e`

## 变更

### 旧内核兼容（`probe.c`、`Rootfs.java`、`build.gradle.kts`）
- **minSdk 26**：最低支持 Android 8.0；`versionCode 299` / `versionName 3.5.7`。
- **`probe.c` 动态 syscall 相位对齐**：新增 `set_sysno / get_sysno`（`regs[8]` + `PTRACE_SETREGSET` `NT_ARM_SYSTEM_CALL=0x404`）。Android 9 / kernel 4.4 的 seccomp 判定发生在 ptrace 入口停点之前，被拦或内核不认识的 syscall（`set_robust_list(99)`、`rseq(293)`、`faccessat2(439)`）只有入口停点没有出口停点。监督循环在期待出口时若 `get_sysno(p)` 与上次入口号不同且 `sn >= 0`，判定上一 syscall 缺失出口，当前停点按新入口处理（日志 `[realign]`）；正常出口号与入口相同，成功 `execve` 出口 `sn=-1` 仍按出口处理。
- **移除旧内核 old-emu 与误 remap**：去掉 `g_oldkernel` 把 blocked syscall 改写成 `getpid` 的逻辑；`g_oldkernel` 下禁用 202/439 remap、不再对 statx 强制换 syscall，避免真正的 `faccessat(48)` 入口停点被误判成出口导致路径不翻译、`apt-key` 报 keyring 不可读。
- **`Rootfs.java` 解包权限**：引入 `android.system.Os`，按 tar header `mode & 0777` 对目录/普通文件 `chmod`，rootfs 根目录补 0755；修复 App 进程 umask 0077 导致 644 文件全变 600、目录变 700 的问题。

### 多机协同体验（`MainActivity.java`）
- **绑定状态刷新**：`renderPeerFound()` 按 `d.id` 对照 `PeerManager.peersSnapshot()` 动态判断已绑定并回写 `d.bound`；`startPeerPair()` 成功回调同步标记 `peerFoundList` 对应项 `bound=true`；发现列表名称显示「· 已绑定」，按钮变「重新绑定」，无需重新扫描。
- **被绑端同意后刷新**：请求弹窗点「同意绑定」→ `resolvePairRequest(req, true)` 后立即 `refreshPeersPage()` + `refreshBoundPeers(true)`。
- **全套差集推荐均衡**：在满足性能门槛、磁盘预留 800MB、内存预留 250MB 后，优先选「当前分到项数最少」的设备；项数相同时优先评分高、余量足；重型模板仍受 minScore 限制，装不下自动跳过（能装多少是多少）。确认框说明文案同步更新。

## 真机验证

四台真机均在线，全部安装 3.5.7 / 299（由 `install-apk.ps1` 自动点击系统安装确认页并校验版本）：

| 设备 | 型号 / 系统 | LAN | 安装结果 |
|---|---|---|---|
| 一号机 `KBUSQGGE998HH6R4` | vivo V1986A / Android 12 | 192.168.0.19 | 3.5.7 / 299，12:03:51 |
| 二号机 `192.168.0.15:5555` | vivo V2055A / Android 14 | 192.168.0.15 | 3.5.7 / 299，12:03:28 |
| 三号机 `d803a8e7` | vivo X21A / Android 9 / kernel 4.4.153 | 192.168.0.8 | 3.5.7 / 299，12:02:55 |
| 四号机 `GSLDU16704010571` | 荣耀 FRD-AL10 / Android 8.0 / kernel 4.4.23 | 192.168.0.7 | 3.5.7 / 299，12:03:44 |

- **三号机（Android 9 / kernel 4.4.153）**：`apt-get update` 成功拉取 15.7 MB 索引并验签（1m27s）；`apt-get install -y sl` 成功（libncurses6 + sl + libc-bin trigger），exit 0。
- **四号机荣耀 8（Android 8.0 / kernel 4.4.23）全新安装**：首次启动 0 秒带出 141 MB 基础镜像，`files/rootfs` 约 505 MB；`files/rootfs`、`etc`、`etc/apt`、`trusted.gpg.d` 均为 `drwxr-xr-x`，keyring 文件 `-rw-r--r--`（755/644，umask 修复生效）；`apt-get update` 1m30s 完成（16.0 MB，exit 0）；`apt-get install -y sl` 5.3s 完成（exit 0）。
- **四机局域网发现与绑定**：一号机扫描到 3 台设备（FRD-AL10 f43c、V2055A 2dd3、vivo X21A 7b4c），全部显示「· 已绑定 / 重新绑定」。一号机向荣耀 8 发起绑定，双方确认码一致（`999968`），荣耀 8 点「同意绑定」后一号机提示「绑定成功：以后可以给「FRD-AL10 f43c」分发部署服务」，发现列表 FRD 条目立即变「已绑定 / 重新绑定」、已绑定数变 3，无需重扫；`shared_prefs/peers.xml` 双向记录 id 与同一枚 32 字节随机令牌（`de2b2a93…1303`）。
- **全套差集安装自动推荐**：19 项已覆盖 15 项、缺 4 项，推荐结果为本机 1 项（Navidrome 音乐库）、V2055A 2 项（Memos 轻量笔记、FileBrowser 文件管理）、FRD-AL10 1 项（AdGuard Home 广告过滤），不再全部堆给评分最低的一台；另 1 台离线未参与（三号机打开 App 后重新扫描恢复在线）。
- **回归**：一号机/二号机升级后保留既有绑定关系；三号机 `apt-get update` / `apt-get install sl` 仍通；本版未改动 frp，按用户要求继续暂停。

## 截图

- `artifacts/3.5.7/honor8-apt-sl.png`：荣耀 8 上 `apt-get install -y sl` 5.3 s 完成。
- `artifacts/3.5.7/peer-bound-refreshed.png`：一号机四机发现 3 台全部已绑定、绑定数 3。
- `artifacts/3.5.7/fullset-balanced.png`：一号机全套差集自动推荐按 1/2/1 均衡分配。

## Gitee

- 新建 Release `v3.5.7`（id `1482420`），上传 `apk-manifest.json`（4245435）、`apk.part0`（4245469）、`apk.part1`（4245477）、`apk.part2`（4245482）。
- 清理 v3.5.5 旧 APK 附件（4243291 / 4243294 / 4243309 / 4243310），保留最近两版 APK 附件 v3.5.6 / v3.5.7；另因仓库附件配额 1GB（tpl / rootfs / lib 等模板与镜像占用约 670MB），上传前先删旧版腾出空间，v3.5.6 附件保留未动。
- `dist/app-update.json` 更新为 3.5.7 / 299（apkUrl 指向 v3.5.7 发布页）。
- `artifacts/_split.py` 指向 `build-357` / `apk-parts-3.5.7` / 3.5.7 / 299。