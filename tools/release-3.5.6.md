# 3.5.6 · restic 增量快照（去重备份 + 校验 + 保留清理 + 列表恢复 + 每日自动增量）

- 版本：`3.5.6` / `versionCode 298`
- 日期：2026-12-20
- APK：`build-356\app\outputs\apk\debug\app-debug.apk`，191,978,974 B
- SHA256：`64a238efbaf04ec7a20f7ee5fe53b007e7828fc4ee4e40bfd4cbf34e7be2d279`

## 变更

### restic 增量快照核心（`CloudBackup.java` + `probe.c`）
- **内置 restic 0.20.0（linux-arm64）**：随 APK 以 gzip 资源 `app/src/main/assets/restic/restic-arm64.bin` 打包（12.2 MB，解压 36.0 MB）；首次使用释放到 rootfs `/usr/local/bin/restic`（0755）。
- **增量去重**：复用 3.5.5 的网盘配置与 rclone crypt（WebDAV / S3 / OpenList + 主备目标），远端 `restic` 目录作为仓库；首次自动 `restic init`，之后每次 `restic backup --tag agentos --json` 仅上传变化数据块；备份后 `restic forget --keep-last N --prune` 与 `restic check`，结果记录快照 ID、本次新增数据量与校验状态。
- **关键数据 staging**：`stageForRestic` 直接整理站点目录 `/opt/maccms10` 并执行 `mysqldump` 导出到 stage；MySQL 未运行或导出失败时删除半截 sql 并输出 `__MYSQL_FAIL__…`，Java 侧直接中止本次备份并提示先到概览「全部重启服务」，不再生成缺数据库的空快照。
- **guest 路径翻译补 xattr**：`probe.c` PATHTAB 补 `setxattr/lsetxattr/listxattr/llistxattr/removexattr/lremovexattr` 六条 syscall 翻译，修复 restic 对每个节点 `xattr.list` 拿到未翻译 guest 路径返回 ENOENT 的问题；备份严格 `rc == 0`（回退此前容忍 rc=3 的错误做法）。
- **锁清理**：`init / snapshots / restore / check` 前统一执行 `restic unlock`，修复进程被强杀后残留锁文件导致列表/校验静默返回空的问题。
- **恢复**：`restic restore <id> --target … --exclude-xattr '*'` 跳过快照内 selinux 等 xattr，避免恢复阶段 `security.selinux: permission denied` 返回 rc=1；随后复制回 `/` 并导入数据库。快照时间经 `ResticSnap.localTime()` 从 UTC 转为本地 `yyyy-MM-dd HH:mm`，列表、确认框与结果均显示本地时间。
- **主备切换与定时**：备份/列表/恢复/校验均按主目标→备用目标重试；配置弹窗新增 restic 仓库密码与「每日自动增量备份（restic）」开关（默认关），`AutoStartService.resticDue` 每日触发。
- **测试环境修正**：本地测试 WebDAV 脚本 `artifacts/_webdav_test.py` 补标准 Range（206/416）以支持 restic 按需读取 blob；仅为测试脚本，不随 App 提交。

### 界面（`MainActivity.java`）
- 环境页「网盘备份」卡片新增第三行按钮「增量备份」「增量恢复」，摘要追加增量快照上次成功信息（本地时间、主/备目标、快照 ID、新增数据量）。
- 配置弹窗下半部增加 restic 仓库密码与每日自动增量开关；增量恢复弹窗列出各快照（本地时间 · 短 ID · 目标），并提供「校验仓库」入口。

## 真机验证

- 一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.6 / 298，`lastUpdateTime=2026-12-20 10:52:51`；装包由 `install-apk.ps1` 自动点击系统安装确认页并校验版本。
- **首次增量**：10:47:31 自动 init，成功 `a7b2c9f2`，新增 355.8 MB，check 通过（主 WebDAV 18080）。
- **第二次增量**：10:48:31 `515e7098` 仅新增 3.0 MB，去重生效，check 通过。
- **保留清理**：配置 keep 从 5 改为 1 后再备份成功，恢复列表只剩 1 条，旧快照被 forget/prune 清理。
- **恢复**：10:49:45 开始 → 10:50:59 成功（约 74 秒，含下载、复制回 `/`、导入 maccms10 数据库），重启服务后影视站 `https://192.168.0.19:8444/` 返回 200。
- **校验仓库**：弹窗显示「✓ 主目标（WebDAV · http://192.168.0.63:18080）：校验通过」「· 备用目标：尚未初始化增量仓库」。
- **主备切换**：此前版本流程实测停掉 18080 后自动切 18081，初始化备用仓库并成功 `cceb7eca` 163.6 MB、check 通过（当时服务被停未含 DB；修复 DB 失败中止后备用仓库未重新跑切备）。
- **最终界面**：恢复列表显示本地时间 `2026-12-20 10:48 · 515e7098 · 主目标`；环境页摘要显示增量快照信息；配置弹窗可见增量仓库密码与每日自动增量开关，均已截图。
- 二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍处系统密码锁屏，未升级，待解锁后补装并做双机互绑回归。
- frp 按用户要求继续暂停，本版未改动、未测试。

## Gitee

- 新建 Release v3.5.6，上传 `apk-manifest.json / apk.part0 / apk.part1 / apk.part2`。
- 清理 v3.5.4 旧 APK 附件，保持最近两版 v3.5.5 / v3.5.6。
- `dist/app-update.json` 更新为 3.5.6 / 298（apkUrl 指向 v3.5.6 发布页）。
- `artifacts/_split.py` 指向 `build-356` / `apk-parts-3.5.6` / 3.5.6 / 298。