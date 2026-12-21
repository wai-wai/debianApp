# 3.4.83 发版说明

- 版本：versionCode 275 / versionName 3.4.83
- APK：app-debug.apk，152,693,765 B，sha256 4bbb99363930cac08f07eec2bdf4b2c4dd45c3e0ff9fe7ce38eb154a0b16b801（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.83/apk.part0（83886080 B，sha256 63c83247dfe3a2d10857a475ab3fc2e917c9a508187a4b49dbccb0b6d281c29a）、apk.part1（68807685 B，sha256 2acbd27099c1f869a570ce5a4afb58ae461484240eb08427b3893ae56086458e）、apk-manifest.json

## 变更

1. **新模板 Navidrome 音乐库**（key `navidrome`，端口 4533，目录 `/opt/navidrome`，下载约 24 MB）：
   - 包：`navidrome-0.65.0-linux-arm64.tar.gz`（官方 v0.65.0 的 linux arm64 包），走 `preferGitee` 通道——优先 Gitee tpl 附件（本次新上传，附件 id 4228950），GitHub 官方与镜像兜底。
   - after：解包 `navidrome.pkg` → `chmod +x navidrome` → 建 `data` / `music` → 写 `serve.sh`（`ND_ADDRESS=0.0.0.0`、`ND_PORT=4533`、`ND_DATAFOLDER=/opt/navidrome/data`、`ND_MUSICFOLDER=/opt/navidrome/music`、`ND_LOGLEVEL=info`，`exec ./navidrome`）→ `sh -n` → `test -x`。
   - 启动命令 `startCmd("/opt/navidrome", "./serve.sh", "4533")`；「改配置」指向 `serve.sh`。
2. **新模板 Gotify 消息推送**（key `gotify`，端口 5255，目录 `/opt/gotify`，下载约 15 MB）：
   - 包：`gotify-3.2.0-linux-arm64.zip`（官方 v3.2.0），走 `preferGitee` 通道（Gitee tpl 附件 id 4228951），apt 依赖 `unzip`。
   - after：解包 → 改名 `gotify`、`chmod +x` → 建 `data` → 写 `serve.sh`（export `GOTIFY_SERVER_PORT=5255`、`GOTIFY_SERVER_LISTENADDR=0.0.0.0`、`GOTIFY_DATABASE_DIALECT=sqlite3`、`GOTIFY_DATABASE_CONNECTION=data/gotify.db`、`GOTIFY_DEFAULTUSER_NAME=admin`、`GOTIFY_DEFAULTUSER_PASS=admin`，`exec ./gotify`）→ `sh -n` → grep 校验 → `test -x`。
   - **真机踩坑**：最初把配置写成工作目录 `config.yml`（server.port: 5255 等），真机日志报 `listen tcp :80: bind: permission denied`——gotify 3.2 没读这个文件；改用官方环境变量（与官方 Docker 镜像同一套变量名）后正常监听 5255。故删掉 config.yml，改配置统一看 `serve.sh`。
3. **图标**：`storeIcon` 里 `navidrome` → `Icons.SAVE`、`gotify` → `Icons.PLUG`；`sizeMb` 补 24 / 15。
4. **真机验证（一号机 2020ba9a，3.4.83 / 275）**：
   - 服务商店显示「13 个模板 · 已装 7 · 在跑 7」；搜索 `Navidrome` / `Gotify` 都能筛出卡片。
   - Navidrome：卡片点「安装」→ 确认弹层（端口 4533　目录 /opt/navidrome　要下载约 24 MB）→「装并启动」→ 下载（走 Gitee 附件）→ 解包 → 启动 → 详情页「端口 4533 · 运行中 · 刚起来 · pid 19042 · 内存 36.8 MB」；日志 `Navidrome server is ready! address="0.0.0.0:4533"`（仅提示缺 ffmpeg 转码不可用，直连播放不受影响）；`http://192.168.0.5:4533/ping` → 200、`/app/` → 200（3017 字节）。
   - Gotify：首次安装（旧 config.yml 版）服务停在「已停止」，日志 `listen tcp :80: bind: permission denied`；手工改 serve.sh 为环境变量版后「重新启动」成功（`Listen address=[::]:5255`，`/health` → 200 `{"health":"green","database":"green"}`，首页 200）。代码同步改成环境变量版 → 重装 APK → 详情页「从列表里去掉」→ 清空 /opt/gotify → 重新搜索安装一次到位：安装后直接「端口 5255 · 运行中」，日志两行即监听成功，`/health` 200。
   - 回归：一号机 8080 / 8091 / 5230 / 5060 / 4533 / 5255 均 200（7890 为代理口，普通 HTTP GET 返回 400 属正常）。
   - 双机装 clean 包：一号机 lastUpdateTime 10:42:09，二号机 10:42:39（二号机本次脚本一次通过）。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.82 → 3.4.83 升级后概览正常（v3.4.83），影视站 8091 返回 200；一号机 8091 200。

## Gitee

- tpl 发布（id 1464196）新增附件：navidrome-0.65.0-linux-arm64.tar.gz（4228950）、gotify-3.2.0-linux-arm64.zip（4228951）。
- 新建 Release v3.4.83（id 1477105），上传 apk.part0 / apk.part1 / apk-manifest.json（附件 id 4229256 / 4229259 / 4229260）。
- 删除 v3.4.81（id 1476805）的 APK 附件（4228387 / 4228388 / 4228389），保持只留最近两版 APK：v3.4.82 与 v3.4.83。
- `dist/app-update.json` 现为 3.4.83 / 275（apkUrl 指向 v3.4.83 发布页）。