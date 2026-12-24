# Release 3.5.103 · 服务商店新增 Uptime Kuma / Rclone / Kopia

## 基本信息

- 版本：`versionName 3.5.103` / `versionCode 395`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.103`（Release ID `1505630`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`；自动源码包 2 个）
- 构建：`v3.5.103`，clean 离线构建，`app-debug.apk` 191,163,005 B，SHA-256 `7b82fd80457bbdf4c43fe83c2463559218ffdc560317c1ecbf7675729a71efcc`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终 clean 包安装 3.5.103 / 395，lastUpdateTime `2026-12-24 13:58:58`
- 模板资源：Uptime Kuma 离线 bundle 已上传到 Gitee `tpl` release（Release ID `1486914`）：`https://gitee.com/smalleryuan/debian-app/releases/download/tpl/uptime-kuma-1.23.16-bundle.tar.gz`（12,422,858 B，SHA-256 `6b2c04d118d31ba7f5319bb80fc6c80e054e28e4ca253534df59a9e1a7aaa41f`）

## 本次改动

1. **服务商店扩展到 65 个模板 / 6 类**：新增 3 个实用工具模板，均一键安装、自动把随机凭据写入详情页登录卡；补充 `sizeMb()`、`catOf()`、`recommended()`、商店图标、凭据文件 / 目录 / 名称识别和统一门户元数据。
2. **Uptime Kuma 网站监控（`:8137`，`/opt/uptime-kuma`）**：固定 `1.23.16`（兼容 rootfs 的 Debian 12 Node 18.20.4）；模板下载 12 MB 离线 bundle，内含前端 `dist/` 源码与 npm 10.9.2，手机端执行 `npm install --omit=dev --ignore-scripts` 后复制预编译 `node_sqlite3.node`（napi-v6-linux-arm64）并校验 sqlite 可加载；首次启动临时实例后通过 socket.io 创建管理员 `admin`（随机强密码写入 `.admin-pwd`）并自动跳过首次安装向导，之后生成 `start.sh` 由 App 管理启停。手机实测 npm 安装 743 个包约 3 分钟、启动完成自动建库并创建管理员成功。
3. **Rclone 云盘传输（`:8138`，`/opt/rclone`）**：固定 `v1.76.1` arm64；`rclone.conf` 为空配置并 chmod 600；由于 `rclone gui` 没有 `--rc-web-gui` 且必须手工填 RC API 地址，内置 Python 管理脚本 `gui-8138.py`：拉起 `rclone-8138`（`rclone` 符号链接，命令行带端口便于 App 识别）执行 `gui --config ... --addr 0.0.0.0:18138 --api-addr 0.0.0.0:5572 --no-open-browser --user admin --pass <随机密码>`，监听 `:8138` 并按请求 Host 302 跳转到 `http://<host>:18138/login?user=admin&pass=<密码>&url=http://<host>:5572/`，实现网页自动登录；额外交由模板占用端口 `5572 18138`（修正 Tpl 构造参数，避免误填到 `todo` 导致显示「暂不可用」）。
4. **Kopia 备份恢复（`:8139`，`/opt/kopia`）**：固定 `v0.23.1` arm64；首次安装自动创建本机 filesystem 仓库 `/opt/kopia/repo` 与客户端配置，随机密码同时作为仓库加密密码；`start.sh` 以 `--insecure --address=http://0.0.0.0:8139 --server-username=admin --server-password=<随机密码>` 启动网页服务；`SiteView.onReceivedHttpAuthRequest` 对 `:8139` 自动用 `admin` + `.admin-pwd` 回填本机 Basic Auth。
5. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 395` / `versionName "3.5.103"`；`artifacts/_split.py` 指向 `build-35103`，生成 3.5.103 分卷。

## 真机验证（五号机 `2020ba9a`，3.5.103 / 395）

- 安装过程与模板安装日志显示 `ADMIN-CREATED` / `UPTIMEKUMA-OK` / `__TPL_RC__=0` / `__TPL_DONE__`，`.boot.log` 显示 `Listening on 8137`；打开本机地址进入登录页，使用详情页凭据卡账号 `admin` 与随机密码登录成功进入「状态速览」管理面板。
- 修正 Rclone 模板参数后 clean 离线重编并装最终包（13:58:58）；商店检索 Rclone 显示「未安装」可点安装，安装日志 `rclone v1.76.1` / `GUI-PY-OK` / `RCLONE-OK` / `__TPL_DONE__`；网页访问 `:8138` 302 到 18138 并自动登录进入 Rclone Web Dashboard（REMOTES 0 / OK，版本 v1.76.1），详情页显示 `admin` + 随机密码卡片，内存约 69 MB。
- Kopia 安装日志 `KOPIA-OK` / `__TPL_DONE__`，`/opt/kopia/repo` 与 `config` 已生成；详情页显示 `端口 8139 · 运行中`、`admin` + 随机密码卡片与「密码同时用于加密仓库」说明，内存约 31 MB；电脑端用 `admin` + `.admin-pwd` 请求 `http://192.168.0.5:8139/` 返回 HTTP 200（匿名受 Basic Auth 保护）。
- 最终 clean 包重装后自动拉取自启服务，电脑端复测 `8137` 302（→ 登录 / 仪表盘）、`8138` 302（→ 18138 自动登录）、`8139` Basic 200，三个新服务均正常。

## 附件与校验

- 本次附件：`apk.part0` ~ `apk.part11` 共 12 个分卷（每卷 16 MB，末卷 6,613,629 B）+ `apk-manifest.json`（含各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。
- 上传后删除 `v3.5.102` 的 13 个旧 APK 附件，仓库仅保留最新 `v3.5.103` 的 13 个附件。
- 合并后 APK：191,163,005 B，SHA-256 `7b82fd80457bbdf4c43fe83c2463559218ffdc560317c1ecbf7675729a71efcc`。

## 截图

- `artifacts/3.5.103/uptimekuma-detail.png`：Uptime Kuma 详情页，端口 8137 运行中，`admin` 随机密码卡片
- `artifacts/3.5.103/uptimekuma-web.png`：Uptime Kuma 登录页
- `artifacts/3.5.103/uptimekuma-dashboard.png`：使用随机凭据登录后的 Uptime Kuma 状态速览
- `artifacts/3.5.103/rclone-detail.png`：Rclone 详情页，端口 8138 运行中，`admin` 随机密码卡片
- `artifacts/3.5.103/rclone-web.png`：Rclone 网页自动登录后的 Dashboard
- `artifacts/3.5.103/kopia-detail.png`：Kopia 详情页，端口 8139 运行中，`admin` 随机密码卡片
- `artifacts/3.5.103/home.png`：3.5.103 概览页（arm64 用户态 · v3.5.103）

## 备注

- 本版只改动主线模板与凭据/门户映射，未改动荣耀 6 / 乐视 X500 独立任务。
- 修复了首轮提交前发现的 Rclone 模板 `todo` 参数误填：`"5572 18138"` 应作为 `extra` 传入，否则商店显示「暂不可用」。