# 3.5.5 调研：绑定网盘类工具实现数据备份

调研日期：2026-12-20
状态：仅调研，未改代码；待确认后纳入版本计划。

## 1. 结论

**可行，且不需要从零对接各家网盘开放平台。** 推荐分两步走：

1. **先做通用备份通道（3.5.5）**：内置 `rclone`（arm64 静态二进制，随模板/资源包分发）作为上传引擎，支持两类目标：
   - **WebDAV 目标**：可直接连 NAS、Nextcloud、AList/OpenList 等标准 WebDAV；也可以复用 App 已内置的 OpenList（5244）——用户在 OpenList 网页里挂载各家网盘后，备份程序只连本机 `http://127.0.0.1:5244/dav`，由 OpenList 负责网盘适配。
   - **S3 兼容目标**：阿里云 OSS、腾讯云 COS、MinIO、Cloudflare R2、AWS S3 等（填 endpoint/bucket/AK/SK 即可，无需 OAuth）。
   - 上传前统一走 `rclone crypt` 端到端加密；支持手动备份、每日本地定时、仅 Wi‑Fi、失败重试/断点续传、远端保留最近 N 份、测试连接。
   - 备份内容先做**“关键数据包”**（站点数据库/备份、各服务 data 与配置、Gitea 仓库、Vaultwarden、OpenList 配置等），而不是每次上传约 900MB 的整包 rootfs。
2. **再做增量快照（3.5.6）**：引入 `restic` 客户端，经 `rclone` 后端写入云端仓库（`restic -r rclone:<remote>:<path>`），实现去重、增量、快照版本、校验与 `forget/prune` 保留策略；同时补“从网盘下载 → 校验 → 解密 → 恢复”的恢复向导。
3. **可选增强（3.5.7）**：在 App 内做 OpenList 存储配置引导/一键生成备份专用 WebDAV 账号；不建议做各家国内个人网盘的直连 SDK/OAuth。

**不建议第一阶段直连各家网盘 SDK/OAuth**：百度网盘/阿里云盘/夸克/115 等个人网盘开放接口普遍要求开发者应用资质、回调域名或仅开放部分能力（相册/分享/Open 平台），登录态与风控策略变动频繁，维护成本高；OpenList 已内置 80+ 存储驱动，让它承担适配层更稳。

## 2. 现状盘点

### 2.1 已有能力

| 能力 | 现状 | 与网盘备份的关系 |
|---|---|---|
| 整机 rootfs 备份 | `RootfsBackup.java`：自实现 ustar+gzip 到应用私有目录 `files/backups/rootfs-YYYYMMDD-HHmm.tar.gz`，解包前 rootfs 约 900MB，耗时约 1–3 分钟；需手动“导出”才能带走 | 可复用做低频整机快照，但每次全量上传体积大，不适合每日自动跑 |
| 站点备份 | `/opt/backup-site.sh` 导出数据库 SQL + 站点 tar 到 `/opt/backups/`，只留最近 3 份 | 适合作为“关键数据包”的一部分上传 |
| OpenList 模板 | 已内置，端口 5244，HTTPS 反代端口 8457，随机管理员密码；支持本地、WebDAV、S3/OSS/COS、OneDrive、Google Drive、阿里云盘、夸克、115、123 盘、天翼、移动云盘、迅雷、百度网盘等大量驱动；所有已挂载存储统一通过 `/dav` 提供 WebDAV | 可直接作为“网盘聚合网关”，备份程序只需对接标准 WebDAV |
| restic 模板 | 已内置的是 **restic REST Server**（服务端，端口 8096，HTTPS 8466，随机密码），没有 restic 客户端 | 可作为手机本地/局域网仓库；要备份到网盘需另配 restic 客户端 + rclone 后端 |
| Syncthing 模板 | 已内置，端口 8384 | 可把备份目录同步到另一台在线设备/PC，但依赖对端在线，不是网盘 |
| 手机内其他服务 | Gitea、Vaultwarden、Radicale、Shiori、Readeck、Navidrome、Memos、Gotify、ntfy、AdGuard Home、Gatus 等，数据都在 guest 的 `/opt/<服务>`、`/etc`、`/var` 下 | 属于需要纳入备份范围的关键数据 |

### 2.2 缺口

- 没有任何自动上传网盘/WebDAV/S3/对象存储的代码与界面。
- 备份只存在应用私有目录，换机或清数据会丢；现有“导出”是 Android 文件选择器手动路径，不能定时。
- 没有备份加密、远端保留策略、恢复演练入口。

## 3. 方案对比

| 方案 | 做法 | 优点 | 缺点/风险 | 结论 |
|---|---|---|---|---|
| A. WebDAV 目标 + rclone 上传 | rclone 配置 `webdav` remote（外部 WebDAV 或本机 OpenList `/dav`），再套 `crypt` 加密 | 标准协议、实现简单；复用 OpenList 的网盘适配能力；NAS/Nextcloud 均可；rclone 支持断点续传、校验、限速 | 用户需先在 OpenList 里配好存储（部分网盘要填开放平台凭据或 Cookie，有失效风险）；大文件完全依赖 OpenList 链路稳定性 | **推荐，作为默认通用目标** |
| B. S3/对象存储目标 + rclone | rclone 配置 `s3` remote（OSS/COS/MinIO/R2/S3），同样套 `crypt` | 最稳定、无 OAuth；国内 OSS/COS 直连快；适合长期自动备份 | 需要用户有对象存储桶与 AK/SK，存在少量费用 | **推荐，作为第二个目标类型** |
| C. rclone 原生消费级网盘 | rclone 直接配 OneDrive/Google Drive/Dropbox 等 | 支持 40+ 服务，成熟 | 消费级网盘需 OAuth，手机端无浏览器流程，通常要在 PC 生成 token 后导入，token 可能过期；不支持国内个人网盘（阿里云盘/夸克/百度等） | 作为高级选项，不在首版强推 |
| D. rclone + restic | restic 通过 `rclone:remote:path` 写云端仓库 | 去重、增量、加密、快照、校验、保留策略完整；多次备份只传变化块 | 需多带一个 restic 客户端；首次全量仍大；密码丢失不可恢复；恢复流程更复杂 | **第二阶段推荐，用于定时增量备份** |
| E. 直连各家网盘 SDK/OAuth | 在 App 内分别对接百度/阿里/夸克/115 等 | 体验最原生 | 开放平台资质、接口权限有限、风控与协议频繁变化、维护成本高；个人网盘无官方接口时不可行 | 暂不做 |
| F. Android SAF / 系统云盘 | 用系统文件选择器导出到 Google Drive/OneDrive 等 | 零后端 | 每次需手动选目标，不能后台定时，不适合自动备份 | 保留为手动兜底导出 |

## 4. 推荐架构（3.5.5）

### 4.1 备份目标

- 在“环境与备份”页新增 **“网盘备份”** 卡片：
  - 目标类型：`WebDAV` / `S3 兼容` / `OpenList（本机聚合）`
  - 字段：地址、用户名、密码（或 AK/SK）、远端目录（默认 `agentos-backup/<设备名>`）
  - 开关：启用加密（默认开，自动生成保存 32 位随机口令，可查看/复制，提示丢失不可恢复）
  - 选项：仅 Wi‑Fi、定时（关闭/每天/每周）、远端保留份数（默认 5）
  - 操作：测试连接、立即备份、恢复/下载历史、查看日志
- “OpenList（本机聚合）”只做引导：检测并启动 OpenList，打开其管理页让用户添加网盘存储，再自动使用 `http://127.0.0.1:5244/dav` + OpenList 管理员账号（随机密码从现有服务信息读取）作为 WebDAV 目标。
- 凭据保存在应用私有配置中；不写日志、不回显密码、不在截图中展示；外部地址优先要求 HTTPS，自签/HTTP 需明确风险提示。

### 4.2 上传引擎

- 在 guest 内放 `rclone` arm64 静态二进制（建议从 Gitee 模板资源或内置 assets 下载，版本取 Debian sid 的 1.75.x / 上游 1.76.x；Debian 12 官方源也有 1.60.1，如走 apt 需实测）。
- rclone 配置写在 guest 内 `root/.config/rclone/rclone.conf`（权限 600），或由 App 每次生成临时配置；密码用 rclone obscure 后写入，仍属于可逆混淆，因此文件必须限制权限并放在 sandbox 内。
- 上传链路：
  - 本地生成备份包到应用私有目录/guest 临时目录；
  - `rclone copy --retries 5 --low-level-retries 10 --bwlimit ...` 上传到 `crypt:` 远端；
  - 成功后清理临时包，保留本地最近一份；调用 `rclone delete --min-age` 或 `lsjson` 按份数清理远端旧备份。
- 为什么用 rclone 而不是纯 Java WebDAV 客户端：rclone 已覆盖 WebDAV/S3/几十种后端，内置断点续传、校验、限速、重试、加密（crypt），避免自行处理 WebDAV 方法/TLS/分块上传。Android 端只需管理配置与进程。

### 4.3 备份范围拆分

**L1 关键数据包（默认、可每日自动）**

- 站点：最新 `/opt/backups/` 中的数据库 SQL + 站点 tar（先触发或复用 `/opt/backup-site.sh`）
- 各服务数据与配置：`/opt/openlist/data`、`/opt/gitea`（含仓库与配置）、`/opt/vaultwarden`、`/opt/radicale`、`/opt/shiori`、`/opt/readeck`、`/opt/navidrome`、`/opt/memos`、`/opt/gotify`、`/opt/ntfy`、`/opt/gatus`、`/opt/aria2`、`/opt/qbittorrent`、`/opt/readeck` 等实际目录、`/etc` 中相关配置
- 排除：rootfs 系统二进制、apt/dpkg 缓存、下载/媒体大文件、`/tmp`、日志
- 打包前对 SQLite/数据库做一致性处理（站点用现有 mysqldump 脚本；其他 SQLite 用 `.backup` 或停服务后复制）；服务可运行但需避免边写边打包导致损坏。
- 输出 `agentos-data-<设备>-<时间>.tar.gz`（或加密后直接由 rclone 传）。

**L2 整机 rootfs 快照（低频、手动）**

- 复用 `RootfsBackup` 整包；只建议升级前或大改前手动上传，默认不定时。
- 上传前提示体积与耗时，仅 Wi‑Fi、建议充电；保留远端最近 2 份。
- 如需每日全量，第二阶段用 restic 去重后也可接受。

### 4.4 定时与后台

- 复用现有前台保活服务/通知，备份任务在前台服务中执行并显示进度通知；仅 Wi‑Fi 开关通过 `ConnectivityManager` 判断。
- 失败重试（网络恢复/下次触发时继续）；记录最近一次成功时间、文件大小、远端路径。
- 预计新增/修改：`MainActivity.java`（备份 UI + 任务调度 + 配置）、新增 `CloudBackup.java`（rclone 配置生成、打包、上传、保留、恢复）、`Templates.java` 增加 rclone 资源或模板、`RootfsBackup.java` 小改（保留策略/手动上传入口）。

## 5. 第二阶段：restic 增量快照（3.5.6）

- 引入 `restic` 客户端（arm64 静态二进制）。
- 通过 rclone 后端访问云端：`restic -r rclone:<crypt-remote>:<path> init`，或 `rclone serve restic --stdio` 方式；复用同一份 rclone 配置与加密。
- 首次 `restic init` 生成仓库密码（随机，App 展示/可复制），后续：
  - `restic backup <数据目录> --exclude ...` 生成快照；
  - `restic forget --keep-last N --prune` 清理旧快照；
  - `restic check` 校验；
  - 恢复：`restic restore latest --target <临时目录>` → 校验 → 走现有恢复流程。
- 适合每日增量备份关键数据；整包 rootfs 也可作为单独 tag 低频快照。
- 注意：restic 不解决“运行中数据库一致性”，仍需先用 dump/`.backup` 输出一致副本再备份。

## 6. 安全要求

- 所有上传默认启用 `rclone crypt`（XSalsa20+Poly1305 / AES-256 加密，文件名/目录名可加密）；云端只看到密文。
- 加密口令与 restic 仓库密码随机生成，展示给用户并提示“丢失无法恢复”；不写日志、不进备份报告截图。
- WebDAV/OpenList 账号使用随机强密码；本机 OpenList 走回环 `127.0.0.1:5244/dav`，避免局域网明文暴露；外部目标要求 HTTPS（或明确提示 HTTP 风险）。
- rclone 配置文件权限 600，位于沙箱内；不把 token/AK/SK 写进公开脚本、README 或 Release。
- 上传内容本身已加密，但仍建议 L1 数据包排除明显无关的缓存/日志，减少泄露面与体积。
- 远端保留策略 + 恢复校验：上传后可选做 `rclone check`/`restic check`，恢复前校验压缩包/仓库。

## 7. 风险与限制

1. **OpenList 网盘驱动的可用性**：国内个人网盘多依赖非公开接口/开放平台凭据/Cookie，可能被风控、限流或失效；OpenList 升级也可能改变驱动参数。因此 WebDAV/S3 是稳定基线，OpenList 只是聚合入口。
2. **大文件与网络**：整包 rootfs 约 900MB 解包体积，压缩后仍可能数百 MB；手机上传耗时且可能被系统杀后台。首版默认只自动传 L1 关键数据包，整包仅手动。
3. **存储空间**：打包与上传需要临时空间，执行前检查可用空间（建议至少为预计包体积的 2 倍），完成后删除临时文件。
4. **Android 后台限制**：定时任务依赖前台服务/保活，息屏或省电策略可能中断；仅 Wi‑Fi 与充电约束可降低影响。
5. **恢复一致性**：rootfs 跨版本恢复后仍需现有 `Env.config`/`GuestEtc.ensureGroupNames` 校准；数据库需先停对应服务再还原。
6. **合规**：不内置网盘账号凭据，不绕过网盘会员/限速/权限限制；由用户自行在 OpenList/对象存储中授权。

## 8. 分阶段计划与验收

### 3.5.5（先落地）

- 目标：备份到 WebDAV / S3 / 本机 OpenList 可用，默认加密、可手动/每日、可保留、可恢复下载。
- 任务项：
  1. 内置 rclone arm64 与配置生成（或模板资源分发），在 guest 实测 `rclone version`/WebDAV/S3 连通。
  2. 新增 `CloudBackup.java`：配置存取、L1 打包、crypt 目标、上传、清理、恢复下载与校验。
  3. “环境与备份”页新增网盘备份卡片与弹窗；备份历史与最近成功时间；仅 Wi‑Fi 开关。
  4. 定时调度接入现有保活/前台服务。
  5. 真机验证：OpenList 挂一个本地目录（PoC 不依赖外网网盘）→ 上传 → 下载恢复；再用一个外部 WebDAV/S3 目标验证（可用测试 minio/WebDAV 服务）。
  6. README/发行说明/截图/发版。

### 3.5.6（增量）

- 目标：restic 客户端 + 云端仓库，定时增量、去重、加密、保留策略、恢复向导。
- 验收：连续两次备份第二次仅上传增量；`restic snapshots/check/restore` 通过；模拟删本地数据后从网盘恢复。

### 3.5.7（可选）

- OpenList 备份向导：检测安装/启动 OpenList、创建备份专用 WebDAV 用户/目录、跳转管理页挂载网盘、自动回填；多设备备份目录隔离与冲突提示。

## 9. 待确认

- 首版优先支持哪类目标：`WebDAV（含本机 OpenList）`、`S3 兼容`，还是两者都做？（建议两者都做，界面按目标类型切换字段）
- 默认自动备份内容是否只做 L1 关键数据包（推荐），整包 rootfs 仅手动上传？
- 定时频率默认每天一次、仅 Wi‑Fi，是否可接受？

## 10. 参考来源

- OpenList 支持存储与官方文档：https://www.oplist.org/ecosystem/official_worker
- OpenList WebDAV `/dav` 使用说明：https://www.cloudimg.co.uk/guides/openlist-on-ubuntu-24-04-azure/ 、https://ofplayer.cn/zh/tutorials/openlist-setup-guide
- rclone 支持的后端列表：https://rclone.org/
- rclone WebDAV 配置：https://rclone.org/webdav/
- rclone crypt 加密：https://rclone.org/crypt/
- restic 通过 rclone 访问后端：https://restic.readthedocs.io/en/v0.15.2/030_preparing_a_new_repo.html
- rclone serve restic：https://rclone.org/commands/rclone_serve_restic/
- restic 设计原则（去重/增量/加密/校验）：https://restic.readthedocs.io/en/v0.7.1/index.html
- Debian rclone 版本（sid 1.75.2 / trixie 1.60.1，bookworm 1.60.1 需在 guest apt 实测）：https://packages.debian.org/sid/rclone 、https://deb.griffio.io/ja/install-latest-rclone-in-debian.html