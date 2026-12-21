# 3.5.5 实现规划：网盘备份（rclone + 加密 + 主备目标）

日期：2026-12-20
状态：实施中

## 目标

在「我的 → 环境与备份」中提供网盘备份：支持 WebDAV（含本机 OpenList `/dav`）与 S3 兼容目标，主目标 + 备用目标自动切换，上传前强制/默认加密，支持手动备份与每日定时、仅 Wi‑Fi、远端保留份数、恢复。

## 设计

1. **上传引擎**
   - 随 APK 内置 `rclone v1.76.1 linux-arm64`（`assets/rclone/rclone-arm64.gz`，解压约 77 MB），首次使用时释放到 rootfs `/usr/local/bin/rclone`。
   - guest 内 `/root/.config/rclone/rclone.conf`（0600）由 App 生成：`[base]` 是 WebDAV 或 S3 远端，`[crypt]` 包一层 `crypt`（默认开启）；密码用 `rclone obscure` 在 guest 内转换，不出现在命令行明文。
2. **目标与主备**
   - 最多两个目标：主目标（WebDAV / S3）+ 可选备用目标（WebDAV / S3）。
   - 上传/测试时主目标失败自动切换备用目标；成功后记录所用目标；恢复时可列出所有目标里的备份文件（按主→备顺序）。
   - WebDAV 目标字段：URL（如 `http://127.0.0.1:5244/dav` 或外部 WebDAV）、用户名、密码。
   - S3 目标字段：endpoint、bucket、Access Key、Secret Key、region（默认 `us-east-1`）。
   - 本机 OpenList 引导：在配置弹窗提示先打开 OpenList 网页后台添加网盘/本地存储，再填 `http://127.0.0.1:5244/dav` 与 OpenList 管理员账号密码。
3. **备份内容**
   - 默认「关键数据包」：先把现有 `/opt/backup-site.sh` 生成的最新站点备份复制到临时目录；打包 `/etc` 与服务数据目录（OpenList、Gitea、Vaultwarden、Radicale、Shiori、Readeck、Navidrome、Memos、Gotify、ntfy、Gatus、aria2、qBittorrent 配置、/opt/backups 中最新站点备份），排除下载/缓存/日志。
   - 实测发现 `/opt/<服务>` 目录里混着二进制/安装包（Gitea、OpenList、qBittorrent 等合计 1GB+），因此按服务白名单挑选数据库、配置、data 目录与站点备份，不打包二进制/安装包；实测关键数据包约 177 MB（其中站点备份约 174 MB）。
   - 输出 `agentos-data-yyyyMMdd-HHmmss.tar.gz`，上传后删除临时包。
   - 整机 rootfs 快照仍走现有本地「备份/导出」；整包上传与增量去重放到 3.5.6（restic）一起做，避免 3.5.5 首版把 700MB 整包每次全量传云端。
4. **加密**
   - 默认启用 crypt；首次保存配置生成 24 位随机口令并展示在配置框；提示丢失不可恢复。
   - rclone 配置写 guest 私有文件（0600），不写日志、不显示在截图。
5. **保留策略**
   - 远端按 `kind`（data/full）分别保留最近 N 份（默认 5，可配 1–50），上传成功后清理更旧文件。
6. **界面**
   - 「环境与备份」页增加网盘备份卡片：状态文案（主/备类型、加密、每日、仅 Wi‑Fi、上次结果）+「网盘配置」「测试连接」「立即备份」「恢复」四按钮。
   - 配置弹窗：主目标/备用目标字段、远端目录、加密开关与恢复口令、保留份数、仅 Wi‑Fi、每日自动。
7. **定时与后台**
   - `lastAttemptDay`/`lastSuccessDay` 记录在 SharedPreferences；App 回前台与开机自启服务收尾时检查是否到点（每日一次，仅 Wi‑Fi 开启时要求当前网络为 Wi‑Fi）。
   - 运行期间调用 `KeepAliveService.start("正在同步网盘")`，结束后按现有状态恢复前台服务；状态写 `cloudbackup` prefs + `files/cloudbackup.log`。
8. **恢复**
   - 「恢复」按钮后台列远端（主→备合并去重），选中后确认；下载到 guest `/opt/cloudbackup/restore.tgz`，`tar tzf` 校验后 `tar xzf -C /` 解压，完成后提示重启服务。
9. **入口**
   - `CloudBackup.java` 新增全部核心逻辑；`MainActivity.java` 接入 UI/线程/保活/定时检查；`AutoStartService.java` 收尾检查每日备份；`build.gradle.kts` 版本 3.5.5 / 297。

## 验收

- 构建通过并真机安装（一号机）。
- 在 PC 起临时 WebDAV（Basic auth）作为主目标，另起一个作为备用目标；手机配置主备、测试连接通过。
- 立即备份：实测生成 177.4 MB 关键数据包，加密上传主目标成功（约 13 秒），远端落地为 crypt 随机名密文对象；主目标停掉后自动切备用目标成功（约 12 秒）；保留份数改为 1 再传，旧密文对象被删除；恢复列表可见 `agentos-data-*.tar.gz`，下载解密校验并解压成功。
- 关闭/限制网络时给出明确失败提示；Wi‑Fi 开关生效（逻辑复用同一 `onWifi` 判断）。
- 更新 README/tools/release-3.5.5.md/dist/app-update.json/截图/Gitee Release/分卷并交付。