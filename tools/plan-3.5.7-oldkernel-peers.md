# 3.5.7 · 旧内核兼容（Android 8/9 / kernel 4.4）+ 多机协同体验修复

日期：2026-12-20
版本：3.5.7 / versionCode 299

## 目标

1. 让 Android 8.0 / 8.1 / 9（API 26–28，kernel 4.4）真机可用：放宽 `minSdk` 到 26，修正 guest 路径翻译与旧内核 syscall 相位问题，使 `apt-get update`、`apt-get install` 与 dpkg 完整跑通。
2. 修复多机协同体验：#496 绑定成功后「发现的设备」仍显示「绑定」；全套差集推荐把全部缺口堆给评分最低的一台。
3. 四机在线（Android 8 / 9 / 12 / 14）安装同一份 3.5.7 包，验证局域网发现、绑定状态刷新、双向令牌落盘与差集推荐均衡。

## 技术实现

### A. 旧内核兼容（`probe.c`、`Rootfs.java`、`build.gradle.kts`）
- `build.gradle.kts`：`minSdk 24 → 26`，`versionCode 298 → 299`，`versionName 3.5.7`。
- `probe.c`：
  - 新增 `set_sysno / get_sysno`（`regs[8]` + `PTRACE_SETREGSET` `NT_ARM_SYSTEM_CALL=0x404`）；`get_sysno` 区分入口/出口停点。
  - 识别旧内核（Android 9 / kernel 4.4）的 seccomp 行为：被拦截或内核不认识的 syscall（`set_robust_list(99)`、`rseq(293)`、`faccessat2(439)`）只有入口停点、没有出口停点，入口改写 syscallno 不能补出口。
  - 监督循环改为动态相位对齐：期待出口时若 `get_sysno(p)` 与上次入口号不同且 `sn >= 0`，判定上一 syscall 缺失出口，当前停点按新入口处理（日志 `[realign]`）；正常出口号与入口相同，成功 `execve` 出口 `sn=-1` 仍按出口处理。
  - 移除旧 `g_oldkernel` 把 blocked syscall 改写成 `getpid` 的整段 old-emu 逻辑；`g_oldkernel` 下禁用 202/439 的 remap，不再对 statx 强制换 syscall，避免把真正的 `faccessat(48)` 入口误判成出口导致不翻译路径、`apt-key` 报 keyring 不可读。
- `Rootfs.java`：引入 `android.system.Os`，解包时按 tar header `mode & 0777` 对目录/普通文件 `chmod`，并为 rootfs 根目录补 0755；修复 App 进程 umask 0077 导致解包后 644 文件变 600、目录变 700 的问题。

### B. 多机协同体验（`MainActivity.java`）
- `renderPeerFound()`：按 `d.id` 对照 `PeerManager.peersSnapshot()` 动态判断已绑定（并回写 `d.bound`），发现列表名称显示「· 已绑定」、按钮变「重新绑定」。
- `startPeerPair()` 成功回调：同步标记 `peerFoundList` 对应项 `bound=true`，绑定后无需重新扫描即可刷新。
- 收到对方绑定请求点「同意绑定」：`resolvePairRequest(req, true)` 后刷新发现列表与已绑定列表。
- `showFullSetDiffInstall()` 推荐均衡：满足性能门槛、磁盘预留 800MB、内存预留 250MB 后，优先选「当前分到项数最少」的设备；项数相同时优先评分高、余量足；重型模板仍受 minScore 门槛约束，装不下自动跳过（能装多少是多少）。确认框文案同步更新。

## 验收与真机结果

### A. 旧内核兼容
1. 三号机 vivo X21A（`d803a8e7`，Android 9 / API 28 / kernel 4.4.153，192.168.0.8）：`apt-get update` 成功拉取 15.7 MB 索引并验签；`apt-get install -y sl` 成功（libncurses6 + sl，libc-bin trigger），exit 0。
2. 四号机荣耀 8（`GSLDU16704010571`，Android 8.0 / API 26 / kernel 4.4.23，192.168.0.7）全新安装 3.5.7：`files/rootfs` 约 505 MB；`files/rootfs` / `etc` / `etc/apt` / `trusted.gpg.d` 均为 `drwxr-xr-x`，keyring 文件 `-rw-r--r--`（755/644），umask 权限修复生效；`apt-get update` 1 m 30 s 完成（16.0 MB，exit 0）；`apt-get install -y sl` 5.3 s 完成（exit 0）。

### B. 多机协同
1. 四台均安装 3.5.7 / 299：一号机 `KBUSQGGE998HH6R4`（V1986A / Android 12 / 192.168.0.19）、二号机 `192.168.0.15:5555`（V2055A / Android 14 / 192.168.0.15）、三号机 `d803a8e7`（vivo X21A / Android 9 / 192.168.0.8）、四号机 `GSLDU16704010571`（FRD-AL10 / Android 8.0 / 192.168.0.7）。
2. 一号机扫描到 3 台局域网设备（FRD-AL10 f43c、V2055A 2dd3、vivo X21A 7b4c），全部显示「· 已绑定」与「重新绑定」；已绑定设备（3）。
3. 一号机向四号机发起绑定，双方确认码一致（`999968`），荣耀 8 点「同意绑定」后：一号机提示「绑定成功：以后可以给「FRD-AL10 f43c」分发部署服务」，发现列表该条目立即变「已绑定 / 重新绑定」、已绑定数 3，无需重新扫描；`shared_prefs/peers.xml` 核对双方 `id` 与 32 字节随机令牌一致（`de2b2a93…1303`）。
4. 全套差集安装自动推荐：19 项已覆盖 15 项、缺 4 项，分配为本机 1 项（Navidrome 音乐库）、V2055A 2 项（Memos 轻量笔记、FileBrowser 文件管理）、FRD-AL10 1 项（AdGuard Home 广告过滤），不再全部堆给评分最低的设备；另 1 台离线未参与（三号机打开 App 后重新扫描恢复在线）。
5. frp 按用户要求继续暂停，本版未改动、未测试。

## 测试环境说明

- 三号机与四号机为旧内核真机（kernel 4.4.153 / 4.4.23），均已从 3.5.7 包全新/升级安装并验证 apt 通道。
- 三号机 `files/trace2`（level=2 诊断日志）仍存在，仅诊断产物，不随仓库提交；rootfs 旧文件权限仍是升级前状态（同 UID 下功能正常），重新解包后将应用新 chmod 逻辑。
- 测试截图归档 `artifacts/3.5.7/`：`honor8-apt-sl.png`、`peer-bound-refreshed.png`、`fullset-balanced.png`。
- 发版：`tools/release-3.5.7.md`、README 3.5.7 小节、`dist/app-update.json`、`artifacts/_split.py`、Gitee Release v3.5.7（分卷 `apk-manifest.json / apk.part0 / apk.part1 / apk.part2`，清理 v3.5.5 旧附件只保留 v3.5.6 / v3.5.7）。