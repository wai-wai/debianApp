# Release 3.5.104 · 服务商店新增 Wakapi / Wallabag / go2rtc

## 基本信息

- 版本：`versionName 3.5.104` / `versionCode 396`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.104`（Release ID `1506865`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`；自动源码包 2 个）
- 构建：`v3.5.104`，clean 离线构建，`app-debug.apk` 191,163,005 B，SHA-256 `8d2f979f49c8fb3436098e8c2859dcd6315b125397ed7ac12ca08e81ebeca644`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终 clean 包安装 3.5.104 / 396，lastUpdateTime `2026-12-24 16:26:30`

## 本次改动

1. **服务商店扩展到 68 个模板 / 6 类**：新增 3 个实用工具模板，均一键安装、自动把随机凭据写入详情页登录卡；补充 `sizeMb()`、`catOf()`、`recommended()`、`adminPathOf()`、商店图标、凭据文件 / 目录 / 名称识别和统一门户元数据。
2. **Wakapi 编程统计（`:8140`，`/opt/wakapi`）**：固定 `v2.20.0` arm64 单二进制，`config.yml` 监听 `0.0.0.0:8140`、SQLite `/opt/wakapi/data/wakapi.db`、随机 `password_salt`；临时开放注册创建 `admin`（随机强密码写入 `.admin-pwd`），随后把 `allow_signup` / `invite_codes` 置 false 并落 `.admin-ready`；`start.sh` 用 `exec /opt/wakapi/wakapi -config /opt/wakapi/config.yml`。电脑端实测首页 / 登录页 200、`POST /login` 302 → `/summary` 拿到 `wakapi_auth` Cookie。
3. **Wallabag 稍后读（`:8141`，`/opt/wallabag`）**：固定 `v2.6.19`，`tar xzf wallabag.tar.gz --strip-components=1` 一次直解（替换耗时的二次拷贝）；`parameters.yml` 写入 SQLite（`database_path` 按 YAML 规则加双引号）、`domain_name: http://127.0.0.1:8141`、`locale: zh`、`fosuser_registration: false`、随机 secret；`wallabag:install --env=prod --no-interaction` 建库与默认配置，再用 `fos:user:create admin ... --super-admin` 确定性创建管理员、`fos:user:deactivate wallabag` 停用安装器默认账号，并用 PHP PDO 直查 DB 确认 `admin enabled=1`；`start.sh` 启用 OPcache（`opcache.enable_cli=1`、64 MB、`validate_timestamps=0`、20000 文件），首次 GET 3.0s / 后续 0.45s。详情页标注后台管理 `/settings`。
4. **go2rtc 摄像头网关（`:8142`，`/opt/go2rtc`）**：固定 `v1.11.0` arm64，额外端口 `8554 8555`；`go2rtc.yaml` 配 `api.listen 0.0.0.0:8142`、`rtsp.listen 0.0.0.0:8554`、`webrtc.listen :8555`，`admin` 与随机密码同时用于 Web Basic 与 RTSP（写入 `.admin-pwd`）。电脑端无认证 401、认证后首页 / `/api/streams` 200，8554 TCP 可连。
5. **App 内 go2rtc 自动 Basic 认证**：`MainActivity.openLocalUrl` 将 8139 / 8142 路由到内置浏览器 `SiteView`；`SiteView` 在加载前读取 `rootfs/opt/go2rtc/.admin-pwd` 并调用 `web.setHttpAuthUsernamePassword` 预注册 `127.0.0.1` / `localhost` 的 `go2rtc` realm 凭据，同时 `onReceivedHttpAuthRequest` 保留 `:8142` / realm / 入口 URL 兜底与 `handler.proceed("admin", pwd)`；真机 App 内点「本机地址」直接进入 go2rtc Dashboard，不再弹系统登录框。
6. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 396` / `versionName "3.5.104"`；`artifacts/_split.py` 指向 `build-35104`，生成 3.5.104 分卷。

## 真机验证（五号机 `2020ba9a`，3.5.104 / 396）

- 安装与模板安装日志：Wakapi、go2rtc 一次安装成功并输出 `WAKAPI-OK` / `GO2RTC-OK`；Wallabag 重装修复后 `WALLABAG-OK` / `__TPL_RC__=0` / `__TPL_DONE__`，DB 中仅存在 `admin enabled=1 ROLE_SUPER_ADMIN`。
- Wakapi：详情页显示端口 8140 运行中与 `admin` 随机密码卡；`http://192.168.0.5:8140/` 200，`/login` 200，`POST /login` 302 → `/summary` 并拿到 `wakapi_auth`。
- Wallabag：详情页显示端口 8141 运行中、后台管理 `/settings` 与 `admin` 随机密码卡；`http://192.168.0.5:8141/` 302 → `/login`，登录页含 `_username/_password/_csrf_token`，`POST /login_check` 302 → `/` 再 302 → `/quickstart`，App 内置浏览器登录后显示「欢迎来到 wallabag！」快速开始页。
- go2rtc：详情页显示端口 8142 运行中、内存约 5 MB 与 `admin` / RTSP 共用密码卡；无认证 401，Basic 认证 `/api/streams` 200；App 内置 WebView 打开本机地址直接渲染 go2rtc Dashboard（版本 1.11.0，配置文件 `/opt/go2rtc/go2rtc.yaml`）。
- clean 构建（16:26:30 安装）后重新打开 App，确认 `8140` 200、`8141` 302 → `/login`、`8142` 401，App 内 go2rtc 自动认证 Dashboard 仍正常；随后逐项重测三个服务页面与登录。

## 附件与校验

- 本次附件：`apk.part0` ~ `apk.part11` 共 12 个分卷（每卷 16 MB，末卷 6,613,629 B）+ `apk-manifest.json`（含各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。
- 上传后删除 `v3.5.103` 的 13 个旧 APK 附件，仓库仅保留最新 `v3.5.104` 的 13 个附件。
- 合并后 APK：191,163,005 B，SHA-256 `8d2f979f49c8fb3436098e8c2859dcd6315b125397ed7ac12ca08e81ebeca644`。

## 截图

- `artifacts/3.5.104/wakapi-detail.png`：Wakapi 详情页，端口 8140 运行中，`admin` 随机密码卡片
- `artifacts/3.5.104/wallabag-detail.png`：Wallabag 详情页，端口 8141 运行中，后台管理 `/settings` 与 `admin` 随机密码卡片
- `artifacts/3.5.104/wallabag-login.png`：Wallabag 中文登录页
- `artifacts/3.5.104/wallabag-web.png`：Wallabag 登录后的「欢迎来到 wallabag！」快速开始页
- `artifacts/3.5.104/go2rtc-detail.png`：go2rtc 详情页，端口 8142 运行中，内存 10.2 MB，`admin` / RTSP 共用密码卡片
- `artifacts/3.5.104/go2rtc-web.png`：App 内置浏览器自动 Basic 认证后的 go2rtc Dashboard

## 备注

- 本版只改动主线模板、内置浏览器 Basic 自动认证与版本/发布材料，未改动荣耀 6 / 乐视 X500 独立任务。
- 修复了 Wallabag 管理员创建不可靠的问题：不再依赖交互式隐藏密码输入，改用 `fos:user:create --super-admin` 并用 PDO 校验启用状态；安装器默认 `wallabag` 账号已停用。
- 修复了 go2rtc 在 App 内打开时走外部浏览器 / 弹系统 Basic 登录框的问题：服务详情与商店「打开」改走内置 `SiteView` 并预注册随机凭据。