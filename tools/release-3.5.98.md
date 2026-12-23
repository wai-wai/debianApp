# Release 3.5.98 · 服务商店新增 LinkAce 书签 / Netdata 与 Glances 监控

- 日期：2026-12-23
- 版本：`versionName 3.5.98` / `versionCode 390`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.98`（ID `1502094`，tag `v3.5.98` 指向 `3e4b0d9`）
- APK：191,146,605 B，sha256 `a46a4db199bfaf50968a4bc884c8f93550911d92b69a6d3a01eb9e66532cd0bb`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），clean 安装 3.5.98 / 390，lastUpdateTime `2026-12-23 21:03:47`

## 变更

1. **服务商店扩充到 48 个模板 / 6 类**：新增「LinkAce 书签管理」（`:8122`）、「Netdata 实时监控」（`:19999`）与「Glances 系统监控」（`:61208`）；`Templates.java` 与 `MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。
2. **LinkAce 书签管理（固定 v2.6.5）**：PHP 8.2 + Laravel + SQLite，数据目录 `/opt/linkace`，after 复制 `.env.sqlite.production` 并写入 `APP_URL=http://__LAN_IP__:8122`、`DB_DATABASE=/opt/linkace/database/database.sqlite`，执行 `key:generate`、`migrate`、`setup:complete`，生成 `/opt/linkace/.admin-pwd` 随机强密码；因 LinkAce 预置 `id=0` 的 System 用户，创建管理员判断改为 `select count(*) from users where id>0`，修复管理员未创建问题。真机数据库确认 `(0,'System')` 与 `(1,'admin','admin@example.com')`，`POST /login` 返回 302 到 `/dashboard` 后访问 200；`authPwdOf()` 改为优先读取 `.admin-pwd` 真实值后，详情页显示真实随机密码并支持复制邮箱账号密码。
3. **Netdata 实时监控（`:19999`）**：apt 直接安装 netdata 会因 postinst `useradd/usermod` 在 proot 下报 `Cannot open audit interface` 失败，改为仅 apt 安装依赖，再 `apt-get -o APT::Sandbox::User=root download netdata-core netdata-web netdata-plugins-bash`，解包到 `/opt/netdata/pkg` 后 `cp -a /opt/netdata/pkg/usr/. /usr/` 并清理；修复早期直接 `dpkg-deb -x ... /` 覆盖 rootfs `/lib -> usr/lib` 符号链接导致动态 ELF `not found` 的事故，rootfs 已恢复并验证 `/lib -> usr/lib`。禁用 apps/charts.d/cups/go.d/nfacct/node.d/perf/python.d/statsd/tc/idlejitter 等高噪声或不可用插件，配置 `/opt/netdata` 独立目录与日志，`start.sh` 重定向 stderr 避免日志权限误报。真机全新安装成功、after 日志 `NETDATA-OK`、服务日志 0 字节、详情页运行中无告警，`/api/v1/info` 与 `/api/v1/charts` 均 200；Android SELinux 限制 App 读取 `/proc/stat`、`/proc/net/dev`、`/proc/uptime` 等，112 个图表中可用内存/磁盘等（`system.ram`、`mem.available`、`disk_space._dev` 等），模板文案已如实说明 CPU/网络/进程图表可能为空。
4. **Glances 系统监控（`:61208`）**：避免 apt Recommends 约 1.3GB，仅安装 `python3-pkg-resources python3-defusedxml python3-packaging python3-psutil python3-ujson python3-bottle` 后 `apt-get download glances` 解包复制；Glances 3.3.1 的 `--username/--password` 是无值交互参数，改为 after 脚本预生成 `/root/.config/glances/admin.pwd`（`salt$sha256(salt+sha256(明文))`）并以 `-u admin` 非交互启动，随机密码存 `/opt/glances/.admin-pwd`。因 Android App 域读取 `/proc/stat` 会 `PermissionError` 崩溃，启动加 `--disable-plugin all --enable-plugin mem,fs` 并重定向 stdout/stderr 到 `/dev/null`，服务日志 0 字节、详情页无告警；真机无认证返回 401，HTTP Basic `admin:<随机密码>` 访问首页 200（标题 `Glances`）、`/api/3/mem` 200 且包含内存统计，`fs` 在 Android 挂载限制下为空，模板文案已如实说明可查看内存占用等可用指标。
5. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 390` / `versionName "3.5.98"`；`artifacts/_split.py` 指向 build-3598 / apk-parts-3.5.98 / 3.5.98 / 390；clean 构建 APK 191,146,605 B（sha256 `a46a4db199bfaf50968a4bc884c8f93550911d92b69a6d3a01eb9e66532cd0bb`），按 16 MB 分卷共 12 卷（part0 ~ part11，part11 为 6,597,229 B）。

## 真机验证

- V1986A（`KBUSQGGE998HH6R4`）clean 安装 3.5.98 / 390 成功，`dumpsys package` 显示 `versionName=3.5.98`、`versionCode=390`、`lastUpdateTime=2026-12-23 21:03:47`；概览页显示「Debian 环境 · arm64 用户态 · v3.5.98」，商店显示 `48 个模板 · 6 类`。
- LinkAce：真机运行中（端口 8122），目录 `/opt/linkace` 有效，管理员账号 `admin@example.com` 与随机强密码可登录后台（302 → `/dashboard` 200），详情页实测展示真实随机密码并支持复制账号密码。
- Netdata：真机全新安装成功，端口 19999 运行中，pid 7506，目录 `/opt/netdata` 约 9.6 MB / 25 个文件，详情页运行中且无告警，`/api/v1/info` 200、`/api/v1/charts` 112 个图表；重启 App 后自启正常。
- Glances：真机全新安装成功，端口 61208 运行中，pid 1749，目录 `/opt/glances` 约 305 KB / 3 个文件，详情页运行中、无告警、随机密码卡片；无认证 401，Basic `admin:<随机密码>` 首页 200、`/api/3/mem` 200。
- 五号机 `2020ba9a` 离线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4308572，2,031 B，sha256 `e443d6e6f3338f844bb6e87d8d508dcddf32b30ab6e780f85e6d5515ca327e18`
- `apk.part0`：4308576，16,777,216 B，sha256 `04d2416fb1b45b21d66e7d83686349e6f172e4d5f863134a7bf068194b7e0303`
- `apk.part1`：4308577，16,777,216 B，sha256 `8971daf933f2f78e2da2ce8e097be494d1dabb27ddbc1667cd4ac48043e92c51`
- `apk.part2`：4308579，16,777,216 B，sha256 `15c321848167da448c10f962667908067f5ea38b3b37f80b1e585777cdcb854c`
- `apk.part3`：4308580，16,777,216 B，sha256 `4108cf8461cb6611c29932d1497dc583fe0acb4af62e7ffeaf3a8c8127dbf672`
- `apk.part4`：4308583，16,777,216 B，sha256 `e4a076f7115bcb0d002bfbbc3829d0aeaaddfbc2b03fa027aea79c1d23ede6bc`
- `apk.part5`：4308588，16,777,216 B，sha256 `aae45f84ac57ebdaa1f61f9f4020f3356b561b8a85e597a341ec8519a26adeb2`
- `apk.part6`：4308589，16,777,216 B，sha256 `5d54aec8e89ff7f2497d58009073482e0f2b997b03774166b0fb6a294916436b`
- `apk.part7`：4308590，16,777,216 B，sha256 `caac1747c5d295afeca115c9d39f10e66727859984060c41af374521a967f061`
- `apk.part8`：4308591，16,777,216 B，sha256 `9d5cb3f186669114aac847f2b546fb2985f30a9c7a6069b182611f4ddbea6023`
- `apk.part9`：4308594，16,777,216 B，sha256 `63532cf9e847d947f327bb5f5db6616a2b5296704b89a2e958fe7c2ab656e4d7`
- `apk.part10`：4308595，16,777,216 B，sha256 `30ea40103bbb5d077cf69cbc4a8767bc45904eb8b5432d544c247402cadf91e8`
- `apk.part11`：4308596，6,597,229 B，sha256 `e2fd840b1ce471ac9057a212cd3067605151823180a2077f6903a910465a951c`

上传前删除 v3.5.97 的 13 个旧 APK 附件（4306816 / 4306820 / 4306823 / 4306824 / 4306827 / 4306829 / 4306837 / 4306863 / 4306864 / 4306865 / 4306867 / 4306869 / 4306870）释放约 192 MB 配额；当前仓库 APK 附件仅保留最新 `v3.5.98` 的 13 个分卷（rootfs / tpl / lib 模板资源附件仍保留）。

匿名下载校验：13 个附件全部 HTTP 200，大小与本地一致；下载后逐卷 sha256 与本地完全一致，12 卷合并后 191,146,605 B，整包 sha256 `a46a4db199bfaf50968a4bc884c8f93550911d92b69a6d3a01eb9e66532cd0bb` 与 `apk-manifest.json`、clean 构建 APK 一致。临时 CORS 上传服务已停止并清理脚本与校验文件。

## 截图

- `artifacts/3.5.98/linkace-detail.png`：LinkAce 书签管理详情页，端口 8122 运行中，随机账号 `admin@example.com` 与真实随机密码
- `artifacts/3.5.98/netdata-detail.png`：Netdata 实时监控详情页，端口 19999 运行中，无告警
- `artifacts/3.5.98/glances-detail.png`：Glances 系统监控详情页，端口 61208 运行中，无告警，随机密码卡片
- `artifacts/3.5.98/home.png`：clean 3.5.98 启动后的概览页（arm64 用户态 · v3.5.98）