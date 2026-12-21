# 3.5.5 · 网盘备份（WebDAV / S3 / OpenList + rclone 加密 + 主备自动切换 + 恢复 + 每日定时）

- 版本：`3.5.5` / `versionCode 297`
- 日期：2026-12-20
- APK：`build-355\app\outputs\apk\debug\app-debug.apk`，182,653,574 B
- SHA256：`7cfacd662b59419a7b74dbe3e7a6901b28f2c073001267ae0ba9de537605b1d9`

## 变更

### 网盘备份核心（新增 `CloudBackup.java`）
- **内置 rclone v1.76.1（linux-arm64）**：随 APK 以 gzip 资源 `app/src/main/assets/rclone/rclone-arm64.bin` 打包（26.1 MB，解压后 77.3 MB）；首次使用时释放到 rootfs `/usr/local/bin/rclone`（0755）。
- **目标类型**：WebDAV（完整 URL，可填本机 OpenList `http://127.0.0.1:5244/dav` 或坚果云/Nextcloud 等）与 S3 兼容对象存储（OSS / COS / MinIO / R2，Endpoint + Bucket + Access Key + Secret Key + Region）。可启用**备用目标**，支持主备各自独立类型与凭据。
- **主备自动切换**：备份或恢复时主目标失败（连接失败/超时/上传出错）自动遍历备用目标重试，日志与结果明确标注「主目标 / 备用目标」；两端都失败时汇报最近一次失败原因。
- **加密上传**：默认启用 rclone `crypt`（文件名与内容均加密，远端只看到随机密文对象），口令由用户设置；WebDAV 密码、crypt 口令/盐通过 `rclone obscure` 转换后写入 guest 内 0600 权限的 `/root/.config/rclone/rclone.conf`，命令行不出现明文。
- **备份内容（关键数据白名单）**：`/etc`、OpenList 数据、Gitea 数据与 custom、Vaultwarden / qBittorrent / ntfy / Readeck / Shiori / Gatus / Gotify / Radicale / Syncthing / Memos / Navidrome / aria2 等数据与各服务 `.admin-pwd`、`serve.sh`、`.secret-key`、配置；备份前先调用 `/opt/backup-site.sh` 生成最新 maccms 站点备份并纳入包内。排除各服务二进制、安装包与日志，实测首版包体从 631.9 MB 降到 177.4 MB（其中站点备份约 174 MB）。
- **保留策略**：远端保留最近 N 份（1–50，默认 5），按 `agentos-data-*` 排序清理更旧对象；只管理本 App 生成的备份对象。
- **恢复**：`从网盘恢复` 列出远端 `agentos-data-*` 备份（主目标优先，失败切备用，多目标合并去重），选择后下载、`tar tzf` 完整性校验，通过后解包覆盖回 rootfs `/`。
- **定时与条件**：`仅 Wi‑Fi 下备份`、`每日自动备份一次`（由 `AutoStartService.runOnce` 检查 `CloudBackup.due`，当天满足条件时触发并记录 `lastAttemptDay`），`lastSuccess / lastResult / lastTarget / lastAttempt` 持久化到 SharedPreferences `cloudbackup`；日志写 `files/cloudbackup.log`（512 KB 滚动）。

### 界面与定时接线（`MainActivity.java`、`AutoStartService.java`）
- 「我的 → 环境与备份」页新增「网盘备份」摘要行（主/备目标类型与地址、加密开关、每日、保留份数、上次成功时间与目标）与 2×2 按钮区：**网盘配置 / 测试连接 / 立即备份 / 从网盘恢复**。
- 配置弹窗：主目标区（类型、地址、Bucket、用户名、密码、Region）+ 启用备用目标区（同字段）+ 备份设置（远端目录、加密口令、保留份数、上传前加密、仅 Wi‑Fi、每日自动）；保存后立即刷新摘要与配置。
- 测试连接：逐个探测主/备目标并弹出 ✓/✗ 结果；立即备份与恢复均有确认框和进度/结果日志；备份恢复期间保持原生槽位重试（最多 16 次），避免与环境页刷新冲突。
- 每日自动备份接入 `AutoStartService` 启动巡检，条件满足时以「开始备份（每日自动）」在后台执行。

## 真机验证

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.5 / 297，`lastUpdateTime=2026-12-20 08:55:11`；装包全程由 `install-apk.ps1` 自动点击系统安装确认页并校验版本。
- 测试环境：PC `192.168.0.63` 上两个本地 WebDAV 测试服务（主 `18080`、备 `18081`，Basic 账号 `agentos`），手机配置为双 WebDAV、启用加密、远端目录 `agentos-backup`、保留 5 份、关闭仅 Wi‑Fi、开启每日自动。
- **测试连接**：弹窗显示「✓ 主目标（WebDAV · http://192.168.0.63:18080）：连接成功」「✓ 备用目标（WebDAV · http://192.168.0.63:18081）：连接成功」。
- **加密上传**：08:46:22 首次优化后备份成功（177.4 MB，主目标，约 13 秒），远端只看到随机 76 字符密文对象（约 186 MB）。
- **主备切换**：停掉 18080 后重新备份，08:48:11 主目标连接失败后立即切换备用目标，08:48:32 成功，结果与日志标注「备用目标」。
- **保留清理**：将保留份数改为 1 后再备份，旧密文对象被清理，仅保留最新对象。
- **从网盘恢复**：列表正确显示两份备份 `agentos-data-20261220-005306.tar.gz` 与 `agentos-data-20261220-004558.tar.gz`；选择最新份下载、`tar tzf` 校验通过并成功解包回 `/`（08:47:25）。
- **每日自动**：`daily=true` 且当天未尝试时，重启 App 后 08:52:18 自动触发「开始备份（每日自动）」，主目标失败自动切备用成功（08:53:36），写入 `lastAttemptDay=20261220`。
- **UI**：配置弹窗、主备连接测试、恢复列表、状态摘要均已截图；`网盘配置 / 测试连接 / 立即备份 / 从网盘恢复` 改为两行两列，按钮文案不再折行；配置弹窗点保存生效。
- 二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍处系统密码锁屏，未升级，待解锁后补装并做双机互绑回归。
- **关于备用节点**：本版实现的是「备份主目标 + 备用目标自动切换」（存储与恢复高可用）；内置服务实例本身仍为单机部署，尚未做双活/主备接管。
- frp 按用户要求继续暂停，本版未改动、未测试。

## Gitee

- 新建 Release v3.5.5，上传 `apk-manifest.json / apk.part0 / apk.part1 / apk.part2`。
- 清理 v3.5.3 旧 APK 附件，保持最近两版 v3.5.4 / v3.5.5。
- `dist/app-update.json` 更新为 3.5.5 / 297（apkUrl 指向 v3.5.5 发布页）。
- `artifacts/_split.py` 指向 `build-355` / `apk-parts-3.5.5` / 3.5.5 / 297。