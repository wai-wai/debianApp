# 3.5.6 · restic 增量快照（网盘仓库）

日期：2026-12-20
版本：3.5.6 / versionCode 298

## 目标

在 3.5.5 关键数据整包备份（`agentos-data-*.tar.gz`）之外，增加基于 restic 0.20.0 的增量快照备份：

- 同一份网盘配置（WebDAV / S3 / OpenList + 可选备用目标 + rclone crypt 上传加密），新增 restic 仓库（远端目录 `restic`）。
- 首次自动 `restic init`；之后每次 `restic backup` 只上传变化的数据块，重复内容去重。
- 备份内容沿用 3.5.5 关键数据白名单：`/etc`、各服务数据/配置/凭据与最新 maccms 站点备份；由 `stageForRestic` 整理到 guest `/opt/cloudbackup/restic-stage` 后交给 restic。
- 备份后自动 `restic forget --keep-last N --prune` 与 `restic check`；界面/日志显示本次新增数据量、快照 ID 与校验结果。
- 从快照恢复：列出所有目标上的 restic 快照，选择后 `restic restore` 到临时目录，再复制回 guest `/`；主目标失败自动尝试备用目标。
- 仓库密码随机生成，保存在 SharedPreferences 配置里并在配置弹窗可见；guest 内 `/root/.config/agentos/restic.pass` 0600，命令行不出现明文。
- 每日自动增量开关（默认关，避免升级后突然触发）；开启后 AutoStartService 每日巡检执行增量备份。

## 技术实现（最终版）

- 资源：`app/src/main/assets/restic/restic-arm64.bin`（restic 0.20.0 linux-arm64 的 gzip，12,192,634 B，解压 35,979,424 B），首次使用释放到 rootfs `/usr/local/bin/restic`（0755）。
- `probe.c` guest 路径翻译 PATHTAB 补齐 xattr 系列 syscall：`setxattr(5)`、`lsetxattr(6)`、`listxattr(11)`、`llistxattr(12)`、`removexattr(14)`、`lremovexattr(15)`，修复 restic 枚举 xattr 时拿到未翻译 guest 路径返回 ENOENT 的问题。
- CloudBackup 扩展：
  - `ensureRestic`：释放二进制并校验大小。
  - `writeResticPass`：写 `/root/.config/agentos/restic.pass` 0600。
  - `resticRepo(remote)`：`rclone:crypt:restic`（加密）或 `rclone:base:<path>/restic`（不加密）。
  - `stageForRestic`：站点目录直存 `/opt/cloudbackup/restic-stage/opt/maccms10`，并执行 `mysqldump` 导出数据库到 stage 内 `opt/cloudbackup/maccms-db.sql`；MySQL 未运行或导出失败时删除半截 sql 并输出 `__MYSQL_FAIL__<原因>`，Java 侧直接抛错中止本次备份（提示先到概览「全部重启服务」再备份）。
  - `resticBackup`：主目标→备用目标依次尝试；每个目标 `setupRclone`、确保仓库 `init`、`restic unlock`、`backup --tag agentos --json`（严格 `rc == 0`，否则失败并保留 `files/last-restic-backup.log` 供排查）、解析 summary（data_added / snapshot_id）、`forget --keep-last keep --prune`、`check`；记录 last* 字段并写日志。
  - `resticList`：主→备列出 `restic snapshots --json`，每条命令前自动 `restic unlock`（防止进程被强杀后残留锁文件导致静默返回空列表），合并按时间倒序。
  - `ResticSnap.localTime()`：把 restic 的 UTC RFC3339 时间转换为本地 `yyyy-MM-dd HH:mm`，用于列表、恢复确认与成功消息。
  - `resticRestore`：命令前 `restic unlock`；按快照 id 主→备尝试 `restic restore <id> --target /opt/cloudbackup/restic-restore --exclude-xattr '*'`（restic 0.18+ 支持，跳过快照中的 selinux 等 xattr，避免恢复时 `security.selinux: permission denied` 导致 rc=1），校验 stage 目录存在后复制回 `/` 并导入数据库。
  - `resticCheck`：命令前 `restic unlock`，手动校验（主→备）。
- MainActivity：
  - 环境页网盘备份卡片新增第三行按钮「增量备份」「增量恢复」，摘要追加增量快照上次成功信息（本地时间、主/备目标、快照 ID、新增数据量）。
  - 配置弹窗「备份设置」新增 restic 仓库密码与「每日自动增量备份（restic）」开关。
  - 增量恢复弹窗列出快照（本地时间、短 ID、目标），带「校验仓库」入口；恢复确认与结果均显示本地时间。
- AutoStartService：`resticDue` 到点时后台执行增量备份并写日志。

## 验收与真机结果

1. 首次增量备份：自动 init，上传完整仓库，快照 `a7b2c9f2` 新增 355.8 MB，check 通过（主目标 18080）。
2. 连续第二次备份：增量去重生效，快照 `515e7098` 新增 3.0 MB，check 通过。
3. 主备切换：此前实测停掉主目标 18080 后自动切备用 18081，初始化备用仓库并成功 `cceb7eca` 163.6 MB、check 通过（当时因服务被停未含 DB；修复 DB 失败中止后备用仓库未重新跑切备）。
4. 列表/恢复：恢复列表显示最新快照 `2026-12-20 10:48 · 515e7098 · 主目标`；恢复 10:49:45 开始 → 10:50:59 成功，约 74 秒，重启服务后影视站 `https://192.168.0.19:8444/` 返回 200。
5. 保留策略：keep=1 后再备份成功，列表仅剩 1 条，旧快照被 forget/prune 清理；手动「校验仓库」返回「主目标：校验通过，备用目标：尚未初始化增量仓库」。
6. 3.5.5 整包备份/恢复/测试连接不受影响；备份前 MySQL 未运行会明确失败并中止，不再生成缺数据库的空快照。
7. 发版：README、release-3.5.6.md、dist/app-update.json、_split.py、分卷、Gitee Release v3.5.6、清理 v3.5.4 旧附件（保留 v3.5.5/v3.5.6）。

## 测试环境说明

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.6 / 298，`lastUpdateTime=2026-12-20 10:52:51`。
- 本地测试 WebDAV 脚本 `artifacts/_webdav_test.py` 的 `do_GET` 原先忽略 Range 恒返回 200，导致 rclone serve restic / restic 恢复时无限重试；已给测试脚本补标准 Range（206 + `Content-Range` / 416），仅测试脚本改动，不随 App 提交。