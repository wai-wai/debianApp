# Release 3.5.106 · 修复 dufs 启动 Permission denied 与 SearXNG 下载安装失败

## 基本信息

- 版本：`versionName 3.5.106` / `versionCode 398`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.106`（Release ID `__RELEASE_ID__`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`；自动源码包 2 个）
- 构建：`v3.5.106`，clean 离线构建，`app-debug.apk` 191,865,949 B，SHA-256 `217c42fae971c00c99b9e805897642b3f79ee882e8fd1520f6e852ca9977fd2f`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终 clean 包安装 3.5.106 / 398，lastUpdateTime `2026-12-25 05:38:51`

## 问题与根因

- 用户反馈（设备日志包 `agentos-logs-20261225-050347.zip`，机型 vivo V2338A / Android 16，服务 OpenList / Cloudreve / Memos / Gitea）：dufs 启动失败，原始日志为 `/tmp/agentos-svc-5050.log` 的 `Error: Failed to get local interface addresses / Caused by: Permission denied (os error 13)`。
- 根因：dufs v0.48 绑定 `0.0.0.0` 这类通配地址时会先调用 `getifaddrs` 枚举本机网卡地址；在 Android 11+ 上 guest 进程调用该接口被系统 seccomp/SELinux 拒绝（EACCES），导致启动退出。dufs 源码 `if has_unspecified { interface_addrs()? }` 从 v0.30 至 v0.48 及 main 分支均保留；`-b` 绑定具体 IP 时不会触发枚举。
- SearXNG：原先下载走 `proxyFirst` GitHub 加速镜像，个别网络下容易超时或返回错误页，导致下载/安装阶段失败，日志包中无服务记录；另外 after 步骤在 venv 缺 pip 或 pip 源超时/需要编译时没有兜底。

## 本次改动

1. **dufs 显式绑定本机与局域网 IP**：`MainActivity` 中把 `lanIp()` 改为静态方法并新增 `writeGuestLanIp(filesDir)`；`nativeExecExternal` / `nativeExecAnyExternal` 每次执行 guest 命令前把当前 WiFi IPv4 写入 `/tmp/agentos-lan-ip`（宿主文件 `files/rootfs/tmp/agentos-lan-ip`，无 WiFi 写 `127.0.0.1`）。`Templates.java` 的 dufs after 与 `MainActivity.migrateDufsServeOnce()` 把 `serve.sh` 改为读取该文件，`BIND=127.0.0.1,$IP`（IP 为 127.0.0.1 时只绑 127.0.0.1），执行 `./dufs ... -b $BIND -p 5050 /root`，不再使用 `-b 0.0.0.0`。旧版脚本（不含 `./dufs` 或含 `BIND=`）在 App `onCreate` 延时 300ms 自动重写并记录日志「dufs 启动脚本已修复…」。
2. **dufs 内置浏览器打开体验**：`MainActivity.openLocalUrl` 把 `5050` 纳入 App 内置浏览器端口；`SiteView` 加载 `:5050` 前从 `rootfs/opt/dufs/.dufs-pwd` 读取密码，预注册 HTTP Basic 账号（`admin`，realm `dufs` / `DUFS`），`onReceivedHttpAuthRequest` 按端口 5050 或 realm 含 `dufs` 回填，打开 `http://127.0.0.1:5050/` 直接进入 Dufs 目录页、不弹登录框。
3. **SearXNG 稳定下载与安装兜底**：下载从 `proxyFirst` 改为 `preferGitee("searxng-83df62b0.tar.gz", github)`，并把 7,000,639 B 的 tarball（SHA-256 `c4ba14fb953c2bebf4510afe2ad4c8ef00c6287251be435799f72943f4170a18`）上传到 Gitee `tpl` Release 附件（attach_id `4336040`，`https://gitee.com/smalleryuan/debian-app/releases/download/tpl/searxng-83df62b0.tar.gz`，HEAD 302）。after 步骤 apt 依赖补 `unzip`；创建 venv 前若 `venv/bin/pip` 不存在则 `rm -rf venv` 后重建；pip 改为 `--no-cache-dir -q --prefer-binary --retries 3 --timeout 60`，先走清华源，失败自动改用阿里云源。
4. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 398` / `versionName "3.5.106"`；`artifacts/_split.py` 指向 `build-35106`，生成 3.5.106 分卷与 `apk-manifest.json`。

## 真机验证（五号机 `2020ba9a`，3.5.106 / 398）

- dufs 旧脚本迁移：设备上原 `serve.sh` 含 `-b 0.0.0.0`，安装最终 clean 包并启动 App 后自动迁移为读取 `/tmp/agentos-lan-ip` 的脚本，IP 文件值为 `192.168.0.5`；启动日志显示 `Listening on: http://127.0.0.1:5050/` 与 `http://192.168.0.5:5050/`。
- dufs 访问：本机转发与 `http://192.168.0.5:5050/` 匿名请求均返回 401，带 `admin` + `.dufs-pwd`（`fAgk3wyY1G`）返回 200；App 内置浏览器打开 `http://127.0.0.1:5050/` 直接显示 `Index of / - Dufs`，截图 `artifacts/3.5.106/dufs-detail.png`、`dufs-web.png`。
- SearXNG 全新安装：删除设备 `/opt/searxng` 后在服务商店重新安装并启动，约 112 秒后生成 `agentos-tpl-after.log`，输出 `SEARXNG-OK` / `__TPL_RC__=0`；端口 8145 匿名请求 401，`admin` + `38ea04a51d850320` Basic 认证 200；`/search?q=debian&format=json&engines=github` 返回 200 与 30 条结果（默认国际引擎在当前网络下超时，属网络环境限制，不是安装或服务问题）；App 内置浏览器正常渲染搜索页，截图 `artifacts/3.5.106/searxng-detail.png`、`searxng-web.png`。
- 说明：用户反馈的一号机 vivo V2338A（Android 16）不在 adb（`192.168.0.141` 5555 拒绝连接，8090/8145/5050 无响应），本次用同架构 arm64 的五号机（Android 10）完成真机验证；根因判断来自用户日志包机型与原始报错。

## 附件与校验

- 本次附件：`apk.part0` ~ `apk.part11` 共 12 个分卷（每卷 16 MB，末卷 7,316,573 B）+ `apk-manifest.json`（含各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。
- 上传前删除 `v3.5.105` 的 13 个旧 APK 附件释放仓库 1 GB 附件配额（旧版本仅保留源码包），仓库仅保留最新 `v3.5.106` 的 13 个 APK 附件；上传后从公开下载链接逐卷回读校验 12 个分卷与清单，大小与 SHA-256 全部一致，合并 SHA-256 与 APK 一致。
- 合并后 APK：191,865,949 B，SHA-256 `217c42fae971c00c99b9e805897642b3f79ee882e8fd1520f6e852ca9977fd2f`。
- Gitee `tpl` Release 新增模板附件：`searxng-83df62b0.tar.gz`（7,000,639 B，SHA-256 `c4ba14fb953c2bebf4510afe2ad4c8ef00c6287251be435799f72943f4170a18`），供 SearXNG 模板下载首选。

## 截图

- `artifacts/3.5.106/dufs-detail.png`：dufs 详情页，运行中，本机地址 `http://127.0.0.1:5050/`、同 WiFi `http://192.168.0.5:5050/`
- `artifacts/3.5.106/dufs-web.png`：App 内置浏览器打开 dufs，直接显示 `Index of / - Dufs`
- `artifacts/3.5.106/searxng-detail.png`：SearXNG 详情页，端口 8145 运行中、`admin` 凭据卡、下载缓存 6.7 MB
- `artifacts/3.5.106/searxng-web.png`：App 内置浏览器自动回填 Basic 凭据后渲染的 SearXNG 搜索页

## 备注

- 本版只改动 dufs / SearXNG 模板、内置浏览器 Basic 自动认证与版本 / 发布材料，未改动荣耀 6 / 乐视 X500 独立任务。
- 测试期间为减少干扰临时改写过五号机 `shared_prefs/services.xml`（备份见 `artifacts/_services_backup_2020ba9a.xml`），不属于发布物。
