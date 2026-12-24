# Release 3.5.102 · 服务商店新增 OliveTin / Gopeed / BentoPDF / SSHwifty，服务详情增加「后台管理」直达

## 基本信息

- 版本：`versionName 3.5.102` / `versionCode 394`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.102`（Release ID `1504881`，附件 13 个已全部上传校验）
- 构建：`v3.5.102`，`app-debug.apk` 191,244,913 B，SHA-256 `b46cd3e40e3cc1dce2d0089a54d6d0d3001e0008353fa043418d2b643f0766f2`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终包安装 3.5.102 / 394，lastUpdateTime `2026-12-24 11:41:07`

## 本次改动

1. **服务商店扩展到 62 个模板 / 6 类**：新增 4 个日常实用工具，均一键安装、自动记录随机凭据到详情页登录卡。
2. **OliveTin 网页运维面板（`:8133`，`/opt/olivetin`）**：固定 `3000.24.3` arm64；安装时启动临时实例调用 `/api/PasswordHash` 生成 `admin` 随机密码，写入 `config.yaml` 与 `.admin-pwd`，内置 6 个可点按钮（查看磁盘、内存、系统信息、本机 IP、前 12 进程、生成随机密码）；补生成空的 `sessions.yaml`（`{}`）消除日志 `Failed to read sessions.yaml` 告警；修复解包前清理旧目录，避免重复安装残留。
3. **Gopeed 全能下载器（`:8134`，`/opt/gopeed`）**：固定 `v2.0.0` arm64；监听 `0.0.0.0:8134`，登录 `admin` + 随机强密码，支持 HTTP/HTTPS、FTP、HLS、BitTorrent 与磁力链接下载，下载目录 `/root/Downloads`。
4. **BentoPDF 本地 PDF 工具箱（`:8135`，`/opt/bentopdf`）**：固定 `2.8.12` 静态版；`php -S` + 重写的 `router.php` 提供 HTTP Basic（`admin` + 随机强密码）、防目录穿越、禁止访问 `router.php` / 点文件，并自行输出静态资源（HTML/JS/CSS/WASM 等 MIME 正确，`Cross-Origin-Opener-Policy: same-origin` 与 `Cross-Origin-Embedder-Policy: require-corp`，保证 PDF/WASM 工具箱的跨源隔离环境可用）。
5. **SSHwifty 网页 SSH 客户端（`:8136`，`/opt/sshwifty`）**：固定 `0.4.15-beta` arm64；访问口令为随机强密码（`.admin-pwd`），打开页面输入口令后连接任意 SSH/Telnet 主机。
6. **服务详情页新增「后台管理」直达行**：对带管理后台的 15 个模板（OpenList `/@manage`、FileBrowser `/settings`、Gitea `/-/admin`、maccms `/admin8.php`、Vaultwarden `/admin`、SFTPGo `/web/admin`、Baikal `/admin/`、Statping-ng `/dashboard`、Cloudreve `/admin`、Gokapi `/admin`、LinkAce `/dashboard`、Shaarli `/admin`、DokuWiki `/doku.php?id=start&do=admin`、PicoShare `/login`、PocketBase `/_/`），详情页在「访问」下方显示「后台管理」行（路径 + 点一下直达），点击走内置网页视图打开 `http(s)://127.0.0.1:端口 + 后台路径`，账号密码仍在下方登录卡。
7. **guest 运行时修复**：`probe.c` 的路径翻译表补充 `inotify_add_watch`（arm64 syscall 27，第 1 参数为路径），修复 Go 程序（OliveTin 等）通过 fsnotify 监听 guest 配置文件时拿到未翻译路径报 `no such file or directory`；界面内部命令 `guestRun()` 在 3 号槽被开机自启占用时退到任意空闲槽（0/1/2），避免模板安装 apt 阶段被「繁忙」打断。
8. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 394` / `versionName "3.5.102"`；`artifacts/_split.py` 指向 `build-35102`，分卷 3.5.102。

## 真机验证（五号机 `2020ba9a`，3.5.102 / 394）

- 先安装 11:24:46 构建验证 OliveTin/Gopeed，再应用 `sessions.yaml` 与 BentoPDF 路由修复后于 11:40:36 构建、11:41:07 安装最终包；安装后 4 个服务全部运行中（端口 8133 / 8134 / 8135 / 8136）。
- **OliveTin**：重装后自动生成 `sessions.yaml`（`{}`）与包含该步骤的新 `start.sh`；日志无 warning/error，`/` 返回 200；详情页顶部无黄色告警。
- **Gopeed**：HTTP 200，`<title>Gopeed</title>`；日志 `Server start success on http://[::]:8134`；详情页显示 `admin` + 随机密码卡片，无告警；内存约 28 MB。
- **BentoPDF**：匿名访问 401；`admin` + `.admin-pwd` 访问 200（20,856 B）；`/`、主 JS 与 `*.wasm` 均带 COOP/COEP 响应头，WASM 为 `application/wasm`；`/router.php` 与 `/.admin-pwd` 返回 404；内存约 28 MB。
- **SSHwifty**：HTTP 200（11,508 B，`Sshwifty Web SSH Client`）；详情页显示访问口令卡片，无告警；内存约 15 MB。
- **后台管理行**：PocketBase 详情页显示「后台管理 `/_/ · 点一下直达`」，点击打开内置网页视图并加载 `http://127.0.0.1:8131/_/`；另实测运行中的 PocketBase `/_/` 200、maccms `/admin8.php` 200、Gitea `/-/admin` 303 → 登录页 200、SFTPGo `/web/admin` 302 → 登录页 200、Baikal `/admin/` 200、Cloudreve `/admin` 200、Gokapi `/admin` 200、DokuWiki 后台 200、PicoShare `/login` 200。OpenList / Vaultwarden / Statping-ng / LinkAce / Shaarli 当时未运行，映射待对应服务运行时再验。

## 附件与校验

- 本次附件：`apk.part0` ~ `apk.part11` 共 12 个分卷（每卷 16 MB，末卷 6,695,537 B）+ `apk-manifest.json`（含各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。
- 上传前删除 `v3.5.101` 的 13 个旧 APK 附件，仓库仅保留最新 `v3.5.102` 的 13 个附件。
- 合并后 APK：191,244,913 B，SHA-256 `b46cd3e40e3cc1dce2d0089a54d6d0d3001e0008353fa043418d2b643f0766f2`。

## 截图

- `artifacts/3.5.102/olivetin-detail.png`：OliveTin 详情页，端口 8133 运行中，无黄色告警
- `artifacts/3.5.102/gopeed-detail.png`：Gopeed 详情页，端口 8134 运行中，`admin` 随机密码卡片
- `artifacts/3.5.102/bentopdf-detail.png`：BentoPDF 详情页，端口 8135 运行中，`admin` 随机密码卡片
- `artifacts/3.5.102/sshwifty-detail.png`：SSHwifty 详情页，端口 8136 运行中，访问口令卡片
- `artifacts/3.5.102/home.png`：3.5.102 概览页（arm64 用户态 · v3.5.102）

## 备注

- 同期独立交付了带数据库的 maccms10 Linux 部署包（`dist/maccms10-linux-standalone-20261224.zip`），不属于 App 版本提交内容。
- 荣耀 6 / 乐视 X500 属独立任务，本版未改动。