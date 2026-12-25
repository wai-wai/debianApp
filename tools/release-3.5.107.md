# Release 3.5.107 · 服务商店新增 PairDrop / Draw.io / RustDesk 中继并修复重启脚本 else 语法错误

## 基本信息

- 版本：`versionName 3.5.107` / `versionCode 399`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.107`（Release ID `__RELEASE_ID__`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- 构建：clean 离线构建，`app-debug.apk` 191,867,771 B，SHA-256 `2e17b7d2175ffa86a79c6f1a02e330ffc4b555a421954a322c8209354a604fa1`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终 clean 包安装 3.5.107 / 399，lastUpdateTime `2026-12-25 09:16:35`

## 本次新增模板（服务商店 74 个模板 / 6 类）

1. **PairDrop 局域网互传**（key `pairdrop`，端口 8146，目录 `/opt/pairdrop`）
   - 上游 v1.11.5 打为离线 bundle `pairdrop-1.11.5-bundle.tar.gz`（12,686,850 B，SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6`），内含 express / ws 等纯 JS 依赖；修正上游 `server/peer.js` 对 ua-parser-js v2 的默认导入（改为 `import {UAParser as parser}`），避免启动 `SyntaxError`。
   - 启动脚本 `PORT=8146 exec node server/index.js`，apt 依赖 `nodejs`；WebRTC 点对点传输，文件不经过服务器。
   - 验证：安装 `PAIRDROP-OK` / `__TPL_RC__=0`；HTTP `http://192.168.0.5:8146/` 返回 200（62,404 B，标题 `PairDrop | Transfer Files Cross-Platform. No Setup, No Signup.`）；`ws://192.168.0.5:8146/ws` 返回 `display-name` / `ws-config` 信令；App 内置浏览器正常渲染中文界面。
2. **Draw.io 离线流程图**（key `drawio`，端口 8147，目录 `/opt/drawio`）
   - 采用官方 `draw.war` **v21.6.8** 的静态 webapp 部分（剔除 WEB-INF/META-INF/sourcemap，48,266,546 B，SHA-256 `cd836a9decb7586f499f27f8782f084e736279dbd9f26ccd2c29b55e8769c44d`），由 `php -S 0.0.0.0:8147 -t /opt/drawio/web` 托管；apt 依赖 `php8.2-cli unzip`。
   - 兼容性记录：先试 v33.0.2，在五号机 Android 10 系统 WebView 83 中弹出 `Uncaught SyntaxError: Unexpected token '='`（`js/extensions.min.js` 使用 `??=` / `&&=`），无法加载；改用不含逻辑赋值运算符的 v21.6.8 后正常渲染编辑器（可选 `Decide later` 进入 `Untitled Diagram - draw.io`）。模板按 `.version` 标记在重装时自动替换旧版本。
   - 下载源走 `proxyFirst`（gh-proxy.com 优先，GitHub 直连兜底），避免占用 Gitee 1 GB 附件配额；`/opt/drawio/web/index.html` 打开 200，`js/app.min.js` 200（`application/javascript`）。
3. **RustDesk 远程中继**（key `rustdesk`，端口 8148 + 21115-21119，目录 `/opt/rustdesk`）
   - 服务端 1.1.16 arm64（`rustdesk-server-linux-arm64v8.zip`，5,488,673 B，SHA-256 `6a4ae3c5ca257a4278ded72fd17eb2ca4eeb0356a5425e63a3e7fcb0ec6c155c`），同时启动 `hbbs`（ID/打洞）与 `hbbr`（中继）；附带 `rustdesk-seed.zip`（start.sh + 8148 状态页）。
   - 8148 状态页显示局域网 IP、公钥 Key 与端口说明；安装时临时启动 hbbs 生成 `id_ed25519.pub` 并复制到 `.admin-pwd`，详情页「登录与安全」卡显示公钥并提供「复制公钥」按钮；`MainActivity` 增加 8148 内置浏览器/图标/认证映射与门户元信息。
   - 验证：安装 `RUSTDESK-OK` / `__TPL_RC__=0`；`http://192.168.0.5:8148/` 返回 200（状态页内容包含 `192.168.0.5` 与公钥）；TCP 21115、21116、21117、21118、21119 全部可连接；详情页显示 4 个进程与公钥；点击「重新启动」后 hbbs/hbbr 子进程全部回收重建（pid 23011/23009 -> 29934/29933），6 个端口与状态页恢复正常。

## 修复：tasks/9.out `Syntax error: "else" unexpected`

- 用户日志包 `tasks/9.out` 中 `files/rootfs/usr/bin/sh: 1: Syntax error: "else" unexpected` 来自 `MainActivity.killPortCmd()`：重启用「先收掉端口占用」脚本在同一个 `if ...; then ... else ... else ... fi` 写了两个 `else` 分支，完整脚本在解析阶段即报错，导致收端口一步没有任何输出。
- 修复：`if probe; then echo '✓ 端口空了，接着重新启动'; else echo '· 端口还被占着…'; fi` 改为单一 `then/else`；同时把自检脚本里的 `; else if ...` 规范为 `; elif ...`（原语法可运行但易混淆）。
- 验证：五号机对 Draw.io 点「重新启动」，新任务输出 `先把 8147 上还占着的收掉：收掉登记的进程 26832（连它的子进程一起）✓ 端口 8147 上没别人了，接着起`，无语法错误，8147 返回 200。

## 附件配额与下载源调整

- Gitee 仓库 1 GB 附件配额在 3.5.106 发版后接近上限。为上传新模板资源并给 3.5.107 APK 留出空间：
  - 删除 v3.5.106 的 13 个 APK 附件（旧版本只保留源码包）；
  - 上传 `pairdrop-1.11.5-bundle.tar.gz`（attach_id `4337108`）与 `rustdesk-server-linux-arm64v8.zip`（attach_id `4337109`）到 Gitee `tpl` Release；
  - 删除 `tpl` 中已弃用的 `dufs-arm64.tar.gz` 旧附件，并将 `qbittorrent-nox-5.3.1-arm64` 附件移除，qBittorrent 模板下载改为 `proxyFirst`（`https://github.com/userdocs/qbittorrent-nox-static/releases/download/release-5.3.1_v2.1.3/aarch64-qbittorrent-nox`）；
  - Draw.io 资源不进 Gitee 附件，使用 `proxyFirst` 下载 `v21.6.8/draw.war`。
- 本次附件：`apk.part0` ~ `apk.part11` 共 12 卷（每卷 16 MB，末卷 7,318,395 B）+ `apk-manifest.json`（各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。上传后从公开链接逐卷回读校验。

## 真机验证与截图

- 五号机 `2020ba9a` clean 构建（3.5.107 / 399）安装成功，三个新模板均从服务商店安装并启动；安装日志 `PAIRDROP-OK`、`DRAWIO-OK`、`RUSTDESK-OK`，均 `__TPL_RC__=0`。
- 截图目录 `artifacts/3.5.107/`：
  - `pairdrop-detail.png`：PairDrop 详情页，运行中、本机 :8146 与局域网地址
  - `pairdrop-web.png`：App 内置浏览器打开 PairDrop 中文界面
  - `drawio-detail.png`：Draw.io 详情页，运行中、端口 8147
  - `drawio-web.png`：App 内置浏览器打开 draw.io 编辑器（v21.6.8，Android 10 WebView 83）
  - `rustdesk-detail.png`：RustDesk 详情页，运行中、4 个进程、登录与安全卡显示公钥
  - `rustdesk-web.png`：8148 状态页，显示局域网 IP、公钥与监听端口
- 一号机（192.168.0.141）本次不在线（ping 失败，adb 无设备），3.5.106 的 dufs/SearXNG 在一号机 Android 16 上的补验未执行；五号机上的 3.5.107 验证不受影响。

## 备注

- 五号机测试期间登记的服务列表已从 56 扩到 59（新增 3 个模板）；测试前备份在 `artifacts/_services_backup_2020ba9a_35107.xml`。
- 本版未改动荣耀 6 / 乐视 X500 独立任务。
