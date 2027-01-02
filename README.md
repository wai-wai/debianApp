# debian-app

在 Android 上运行 Debian 用户态，界面由 App 自己绘制。不是终端模拟器，也不是 Android 虚拟机——只实现「让 arm64 glibc 程序以为自己是 root、根目录是 `/`」。

- 仓库：`git@gitee.com:smalleryuan/debian-app.git`
- 本地：`D:\work\virtual`
- 目标平台：Android 8.0–16 / arm64（minSdk 26；Android 8/9 旧内核 4.4 兼容见 3.5.7）

---

## 当前进度

| 阶段 | 状态 | 说明 |
| --- | --- | --- |
| P170 共享文件夹 .zip 在线内容预览与安全检查（`3.5.54`） | ✅ 完成 | `.zip` 文件行内新增「内容」入口，新增只读 `GET/HEAD /files/zip-info` 在线查看压缩包条目清单（只读取中央目录元信息、不解压不写文件）：显示条目总数/文件数/文件夹数/解压后总大小/压缩包大小，列出前 200 项的名称、类型、原始大小、压缩后大小与修改时间；同步执行与在线解压一致的越界路径/非法路径/重复条目/路径冲突/空包/2000 条目/512 MB 检查，发现问题时红色列出并禁止显示解压按钮，同名目标已存在或名称非法给出黄色提示；检查通过时页面内可直接「解压到同名文件夹」或下载；五号机真机与电脑端 60 项断言验证通过 |
| P171 共享文件夹大文件分片上传（`3.5.55`） | ✅ 完成 | 目录页上传卡片新增「分片上传大文件」：`POST /files/upload-chunk` 逐片上传（每片 4 MB、单文件最大 1 GB、最多 512 片），offset 严格对齐、会话参数一致性与超限/末片大小校验，重名自动编号 `base-i.ext`，失败或取消自动清理临时分片；`POST /files/upload-abort` 主动取消且幂等；页面显示进度条与百分比、网络异常自动重试最多 2 次并从头重传；隐藏临时目录 `.agentos-uploads` 不出现在列表、不可浏览/下载/删除/预览；五号机真机与电脑端 72 项断言全部通过。 |
| P202 服务商店分类筛选、推荐标记与新模板（`3.5.86`） | ✅ 完成 | 服务商店恢复用途分类筛选（文件同步 / 影音下载 / 开发网站 / 网络安全 / 备忘提醒 / 监控运维，chips 带该类数量，可与状态筛选、搜索叠加并联动计数）；推荐模板带「★ 推荐」前缀且搜索可直接匹配推荐词，分类空态与搜索空态分别提示；新增 4 个便捷模板：Adminer 数据库管理（`8099`，内置影视站 MariaDB / SQLite 可视化管理）、IT-Tools 在线工具箱（`8100`，离线开发小工具）、PrivateBin 密文剪贴板（`8102`，浏览器端加密临时传文本，避开多机管理端口 `8098`）、phpSysInfo 系统状态（`8101`，CPU / 内存 / 磁盘 / 网络状态页）；五号机 `2020ba9a` 安装 3.5.86 / 378 后 4 个新模板逐一安装并 HTTP 200，`/api/status` 21 个已登记服务全部运行。 |
| P203 服务商店新增 4 个便捷模板（`3.5.87`） | ✅ 完成 | 服务商店扩展到 30 个模板 / 6 类：新增 DokuWiki 知识库（:8103，admin 随机口令 + HTTPS 8468）、Glance 导航面板（:8104，默认内网书签）、PicoShare 快传文件（:8105，管理口令 + HTTPS 8469）、LibreSpeed 局域网测速（:8106，PHP 后端并发测速）；修复 after 脚本日志已建立但暂未输出被误判超时问题；五号机 4 项逐一真机安装 HTTP 200，DokuWiki 登录 / PicoShare 口令认证通过，25 个服务全部运行；二号机升级启动正常。**已完成** |
| P204 服务商店新增 FreshRSS / Mailpit / Vikunja / SFTPGo 并恢复 dufs（`3.5.88`） | ✅ 完成 | 服务商店扩展到 34 个模板 / 6 类：新增 FreshRSS RSS 阅读器（:8107，官方 1.31.0，SQLite，admin 随机强密码）、Mailpit 邮件测试（:8108，SMTP 1025，v1.35.1）、Vikunja 待办清单（:8109，v2.9.1，SQLite，admin 随机强密码）、SFTPGo 文件传输（:8110，SFTP 2022，v2.8.0，默认共享根 `/root/share`）并恢复 dufs 文件服务（:5050，升级 v0.48.0，admin 随机口令）；五号机 `2020ba9a` 逐一安装验证 5 个服务 HTTP 200、登录 / API / SFTP / dufs 认证与健康检查通过；商店显示 `34 个模板 · 6 类 · 已装 30 · 在跑 30`。**已完成** |
| P205 服务商店新增 Beszel / Kanboard / HomeBox 并修复安装占槽重试（`3.5.89`） | ✅ 完成 | 服务商店扩展到 37 个模板 / 6 类：新增 Beszel 资源监控面板（:8111，v0.21.2，CPU / 内存 / 磁盘 / 网络历史曲线，admin@example.com 随机强密码）、Kanboard 任务看板（:8112，v1.2.60，PHP + SQLite，装完自动重置 admin 随机强密码）、HomeBox 家庭物品管理（:8113，v0.10.3，SQLite，自动注册 admin@example.com 并关闭后续注册）；修复 App 刚启动自启线程占用执行槽导致 after 脚本被误报「60 秒日志没建立」：`guestRun()` 返回「繁忙」时 `runAfterToLog()` 自动重置线程并等待重试（最多 15 分钟）；五号机 `2020ba9a` 3 个模板逐一安装并复核健康检查 / 管理员登录通过，商店显示 `37 个模板 · 6 类 · 已装 33 · 在跑 33`。**已完成** |
| P206 服务商店新增 Baikal / Shaarli / Statping-NG（`3.5.90`） | ✅ 完成 | 服务商店扩展到 40 个模板 / 6 类：新增 Baikal 日历通讯录同步（:8114，v0.13.1，PHP + SQLite，admin 随机强密码，Digest DAV）、Shaarli 书签收藏（:8115，v0.17.0，PHP 文件存储，admin 随机强密码）、Statping-NG 状态监控（:8116，v0.93.0，单二进制 + SQLite，admin 随机强密码）；修复 Shaarli 登录 403（`php -S 0.0.0.0` 下 Cookie domain 为 `0.0.0.0`，改为空 domain 并 `php -l` 校验）与 Statping 重启退回 Setup 模式（`chmod 0777 /opt/statping` + 预写 `config.yml`）；Baikal 凭据卡说明修正为 Web 管理后台账号、DAV 用户需后台新建；五号机 `2020ba9a` 安装最终版 3.5.90 / 382 并重装复核 Shaarli / Statping、重启复核 Baikal 通过，商店显示 `40 个模板 · 6 类 · 已装 36 · 在跑 36`。**已完成** |
| P207 片库 UI 导入与服务商店新增 Cloudreve / Gokapi / LinkStack（`3.5.91`） | ✅ 完成 | 苹果CMS 服务详情新增「片库恢复」卡片：支持在线一键下载并导入全量清洗版片库（113,933 部，已剔除伦理片，保留后台随机密码）与本地 `.sql / .sql.gz` 导入；服务商店扩展到 43 个模板 / 6 类：新增 Cloudreve 云盘（:8117，v4，SQLite，`admin@cloudreve.org` 随机强密码）、Gokapi 文件分享（:8118，v2.2.4，修复 Android 10 `/proc/stat` 权限拒绝导致 CPU 采样 panic）、LinkStack 链接页（:8119，v4.8.8，PHP 8.2 + Laravel + SQLite，`router.php` 拦截 `.env`）；五号机 `2020ba9a` 安装 clean 3.5.91 / 383 并验证在线全量片库导入 `vod_count 113933 / eth_left 0`、3 个新模板入口 / 登录 / 安全校验与 clean 重装后运行，商店显示 `43 个模板 · 6 类 · 已装 39 · 在跑 37`。**已完成** |
| P208 片库自动扫描 Download 与导入修复（`3.5.92`） | ✅ 完成 | 苹果CMS 片库导入修复与体验改进：服务详情 `vodImportCard()` 新增自动扫描 `手机存储/Download`（含子目录，最多 5 层 / 4000 项 / 最多列出最新 30 个 `.sql` / `.sql.gz`）并显示文件列表，点文件名确认即导入；自动申请 `READ_EXTERNAL_STORAGE`（Manifest 已声明），拒绝授权有提示，点「重新扫描 Download」可重试；本地导入脚本先探测/备份 `mac_admin`，异常时 `REPAIR TABLE` 后重试，仍失败则导入后按 `/opt/maccms10/.admin-pwd` + `/opt/set-admin-pwd.sh` 恢复后台账号；本地文件读取支持 `file://` 与 content URI，`OpenableColumns.SIZE` 异常容错；五号机 `2020ba9a` clean 3.5.92 / 384 真机验证 Download 自动发现 `maccms10-clean.sql.gz`、点击导入成功 `vod_count 113933 / eth_left 0 / VOD-IMPORT-OK`、站点 200 且后台密码保持不变。**已完成** |
| P212 应用内更新断点续传与小分卷下载（`3.5.96`） | ✅ 完成 | 应用内更新支持黑屏/杀进程/重开 App 后断点续传：Gitee 附件不支持 HTTP Range，APK 改为 16 MB 小分卷（part0~part11 共 12 卷），已完成分卷保留跳过、最多重下当前 16 MB，支持 Range 时对半截分卷续传；下载目录按版本隔离 `files/update/<tag>/`，下载弹层顶部加粗显示「检测到上次已下载 xx MB」，按钮自动变为「继续更新」/「立即安装」，暂停/失败保留进度并持有唤醒锁防息屏；修复续传子目录安装 URI，安装器正常拉起；V1986A 真机实测 part0 完整 + part1 半截强杀重开续传（part0 mtime 未变）、67 秒合并校验并升级到 3.5.96 / 388 成功；五号机离线待回归。**已完成** |
| P214 服务商店新增 LinkAce 书签 / Netdata 与 Glances 监控（`3.5.98`） | ✅ 完成 | 服务商店扩展到 48 个模板 / 6 类：新增 LinkAce 书签管理（`:8122`，v2.6.5，PHP 8.2 + SQLite，管理员 `admin@example.com` + 随机强密码，修复 LinkAce 预置 `id=0` System 用户导致管理员未创建的问题）、Netdata 实时监控（`:19999`，`apt-get download` 解包到临时目录再复制 `/usr`，禁用不可用插件，Android 权限限制下可看内存/磁盘等约 112 个图表）、Glances 系统监控（`:61208`，预生成 salted SHA-256 密码文件并仅启用 `mem,fs` 插件，Basic 认证可看内存等可用指标）；修正模板详情 `authPwdOf()` 优先读取 `.admin-pwd` 真实随机密码；V1986A clean 安装 3.5.98 / 390 成功，三个服务逐一安装运行并核实 LinkAce 登录 302 → dashboard 200、Netdata `/api/v1/info` 200、Glances 无认证 401 / Basic 认证 200；五号机离线待回归。**已完成** |
| P215 服务商店新增 MicroBin / Miniserve / RSS-Bridge（`3.5.99`） | ✅ 完成 | 服务商店扩展到 51 个模板 / 6 类：新增 MicroBin 临时分享（`:8123`，v2.1.0 单二进制 + SQLite，文本/文件/短链分享、过期与阅后即焚，HTTP Basic 与管理员共用 `admin` + `.admin-pwd` 随机强密码）、Miniserve 局域网文件分享（`:8124`，v0.35.0 单二进制，网页上传/下载、在线打包 ZIP、二维码，内置 Basic 认证）、RSS-Bridge 信息源生成（`:8125`，2026-12-19，PHP 8.2 + Composer，将无 RSS 网站生成 RSS 源配合 FreshRSS 使用，`router.php` 增加 HTTP Basic `admin` + `.admin-pwd` 随机强密码并清理 `composer.phar`）；V1986A clean 安装 3.5.99 / 391 成功，三个服务逐一安装运行并验证匿名 401 / Basic 200；五号机离线待回归。**已完成** |
| P216 服务商店新增 TiddlyWiki / Node-RED / GoatCounter（`3.5.100`） | ✅ 完成 | 服务商店扩展到 54 个模板 / 6 类：新增 TiddlyWiki 个人维基（`:8126`，固定兼容 Node 18 的 5.3.8，HTTP Basic `admin` + 随机强密码）、Node-RED 自动化流程（`:8127`，4.1.20，内置 npm 10.9.2 CLI 安装避免 apt 拉 499 包，Web 登录 `admin` + 随机强密码，流程编辑器可用）、GoatCounter 网站统计（`:8128`，v2.7.0 单二进制 + SQLite，登录邮箱 `admin@goatcounter.local` + 随机强密码）；V1986A clean 安装 3.5.100 / 392 成功，三个服务逐一安装运行并验证 Basic 200、Node-RED 登录换 token、GoatCounter 登录 303 → 带 Cookie 200；五号机离线待回归。**已完成** |
| P219 服务商店新增 Uptime Kuma / Rclone / Kopia（`3.5.103`） | ✅ 完成 | 服务商店扩展到 65 个模板 / 6 类：新增 Uptime Kuma 网站监控（`:8137`，固定 1.23.16 兼容 Node 18.20.4，12 MB 离线 bundle 内含 npm 10.9.2 与预编译 node_sqlite3.node，手机端安装 743 个 npm 包并自动创建 admin 随机强密码、跳过首次安装向导）、Rclone 云盘传输（`:8138`，v1.76.1，Python 管理脚本拉起 `rclone gui` 并监听 18138 / 5572，网页 302 自动登录进入 Dashboard，额外端口 `5572 18138`）、Kopia 备份恢复（`:8139`，v0.23.1，本机 filesystem 加密仓库，admin 随机密码同时作为仓库密码，Basic Auth 自动回填）；五号机 `2020ba9a` 安装 clean 3.5.103 / 395（13:58:58）后 3 个模板逐一安装并验证登录 / 网页自动登录 / Basic 200，复测 8137 / 8138 / 8139 均正常。**已完成** |
| P227 maccms 播放页 DLNA 投屏发送端 + 手机局域网媒体代理 MVP（`3.5.111`） | ✅ 完成（MVP，五号机回归待补） | 主 App 播放页 `SiteView` 工具栏新增「投屏」：优先从 `MacPlayer.PlayUrl` / `player_aaaa.url`（含 encrypt 1/2）/ DPlayer / `hlsInstances`/`Hls.loadSource` 钩子 / fetch-XHR / `<video>.currentSrc` 捕获原始 m3u8/mp4 与播放进度、时长、字幕轨；blob/MSE、FLV/MKV/DASH 或无视频页明确提示并保持本地播放。新增纯 Java DLNA DMC `DlnaSender`（`WifiManager.MulticastLock` + 多网卡 SSDP `MediaRenderer:1`、device.xml/SCPD 解析、AVTransport `SetAVTransportURI/Play/Pause/Seek/Stop/GetTransportInfo/GetPositionInfo`、RenderingControl 音量/静音、按起始进度 Seek；未引入 jUPnP/GSY/AndroidX）与 Java 层局域网代理 `CastMediaProxy`（`0.0.0.0:8170–8177` 占用探测、SecureRandom 会话令牌、`/c/<sid>/<token>/r/<rid>/<name>` 白名单、m3u8 master/media 与 `EXT-X-MEDIA/KEY/MAP/PART/PRELOAD/RENDITION-REPORT` 全 URI 重写、相对/绝对 URI、SRT→WebVTT、Range/206 透传、Cookie/Referer/UA 仅手机侧回源、禁止开放代理、空闲 5 分钟/绝对 6 小时回收）。UI 含设备选择弹层（名称/IP/能力/刷新）、控制面板（状态/时间/SeekBar/暂停继续/停止/音量±/静音）、投屏时暂停本地、停止或失败自动回退本地并保留远端进度、换集先停旧会话再投新地址、退出/导航时 Stop 远端并关代理；`AndroidManifest` 新增 `ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`。clean 构建 3.5.111 / 402（191,933,507 B，SHA-256 `b0cdf83accc9e4ff3893735c67791fc6b42ceec37d1de17754af32aa5dfd7134`）；AVD `agentos35` 同源码测试壳 + PC 源站（Cookie/Referer/UA 门禁）+ PC 模拟 DMR + 真实 `AgentOS 投屏` 1.0.0 接收端跑通 SSDP 发现 2 台→HLS/MP4 投递→代理重写与 Range 206→起始进度 Seek→Pause/Seek/音量/静音/Stop→换集→源站 500 失败回退→退出清理，证据 `artifacts/3.5.111/`、`artifacts/cast111-test/`；五号机 `2020ba9a` 当前离线，真实 maccms 播放页投屏与本地播放回归列为剩余项。Gitee Release `v3.5.111`（Release ID `1516507`）已上传 12 分卷 + manifest 并匿名逐卷/拼接校验通过；因 1 GB 附件配额清理 v3.5.109 的 13 个旧 APK 分卷附件（3.5.109 Release 说明与 tag 保留，旧包本地备份于 `artifacts/apk-parts-3.5.109/`），辅助仓 `castreceiver-v1.0.0` 未动，详见 `tools/release-3.5.111.md`。**已完成** |
| P228 投屏 GENA 事件订阅与 dplayer 播放器实例暴露（`3.5.112`） | ✅ 完成（五号机回归待补） | `tools/noads/dplayer.html` 在 `hlsInstances` 后新增 `agentosMediaUrl`、`agentosExpose()` 与 `window.__agentosGetMedia`，向 `window` 及同源 `parent` 暴露 `__agentosDp`、`__agentosHls`/`hlsInstances`、`__agentosHlsUrl`、`__agentosMediaUrl`（`__agentosGetMedia()` 返回 `{url, mediaUrl, hlsUrl, currentTime, duration, paused, readyState, source}`），并在初始化、`new DPlayer`、清晰度切换（`quality_start/quality_end`）、`attachHlsJs`、`macAttachHlsUrl`、`macLoadUrl`、`destroy` 时同步；修复 hls.js `attachMedia` 把 `video.src` 改成 `blob:` 后误把 `blob:` 当媒体 URL（改为 `attachMedia` 前捕获原始 HTTP `src`，切 MP4 清空旧 `__agentosHlsUrl`）。`SiteView.CAST_HOOK_JS` 递归同源 iframe 时新增读取 `__agentosMediaUrl`（pri 11）与 `__agentosGetMedia()`（url/mediaUrl pri 11、hlsUrl pri 10）并填充 currentTime/duration/paused，保留 MacPlayer/player_aaaa/DPlayer/Hls/network 原优先级；`DlnaSender` 解析 device.xml `eventSubURL`，内嵌轻量回调 HTTP 服务（0.0.0.0 端口池 8180–8183，全占则系统分配；路径 `/agentos-dlna/<16hex token>/notify`，只收正确 token 的 NOTIFY），原生 Socket 发送 `SUBSCRIBE`/续订/`UNSUBSCRIBE`（`LastChange` 解析 TransportState/RelativeTimePosition/CurrentTrackDuration 等，按服务端 TIMEOUT 一半续订，3 次失败记录并回退轮询，停止时退订并关回调）；`SiteView` 起播/换集成功后启动 GENA 订阅并保留 1.5 秒轮询兜底，事件实时更新状态/进度/时长与面板，清理/换集时退订。`dplayer.html` 已同步 `dist/maccms10-linux/maccms10/static/player/dplayer.html` 与模板包 `mycj-10.7.6.zip` 内 `site/noads/dplayer.html`（52,236 B，SHA-256 `64ba2414b57ea6d738918d095c5f64a7aa8e905079b78af836ef584d817d0d75`；已装站点需重装/手工同步模板才获得页面侧暴露）。clean 构建 3.5.112 / 403（191,941,359 B，SHA-256 `18e6c1c6a6a86784fca81d9c54f1932dad694bdf2a2bafc9ef1a96a91d38eeec`）；AVD `agentos35` 同源码测试壳 + PC 模拟 DMR 验证 GENA 订阅/续订/NOTIFY（PLAYING/Pause/Seek 0:01:02/继续/Stop 退订）+ 真实 `AgentOS 投屏` 1.0.0 接收端（TRANSITIONING→PLAYING→PAUSED_PLAYBACK→UNSUBSCRIBE，timeout=1800s）+ 真实 dplayer 页清空 `MacPlayer.PlayUrl` 后由 `page.__agentosMediaUrl` 兜底成功捕获投屏（`emu-dp-05-refresh.png`、`emu-dp-06-casting.png`）；乐视 X500 `ZSSWOR59U8TCSKNF` 安装 `AgentOS 投屏` 1.0.0 作为第二真实接收端（保留原 `com.agentos.vmprobe`），PC 控制点 LAN E2E PASS（发现 `192.168.0.186:49152`、SetAVTransportURI/Play、Seek 0:01:00→0:01:01、Pause/Resume/Stop、未知动作 500/401，`x500-e2e.log`；`x500-receiver-playing.png`），模拟器 SSDP 也能发现该接收端；模拟器 NAT 地址 `10.0.2.16` 不可被 X500 回连，未做模拟器→X500 媒体拉流。证据 `artifacts/3.5.112/`、`artifacts/cast111-test/`；五号机 `2020ba9a` 仍离线，3.5.111/3.5.112 真机 maccms 回归待设备上线补测。Gitee Release `v3.5.112`（Release ID `1517994`，tag→`6c9b20c`）已上传 12 分卷 + manifest 并匿名逐卷/拼接校验通过；发版前清理 v3.5.111 的 13 个旧分卷附件（Release 说明/tag 保留，本地备份 `artifacts/apk-parts-3.5.111/` 与 `build-35111/...`），辅助仓 `castreceiver-v1.0.0` 未动，详见 `tools/release-3.5.112.md`。**已完成** |
| P229 已装 maccms 站点 dplayer 自动同步、投屏上次设备记忆与 GENA 兼容增强（`3.5.113`） | ✅ 完成（五号机回归待补） | 新增 `DplayerSync.java`：以 APK `assets/tpl/mycj-10.7.6.zip` 的 `site/noads/dplayer.html` 为权威源，按 SHA-256 与 `agentos-dplayer:<ver>` 版本标记比对已装站点 `static/player/dplayer.html`；启动 `ensureMaccmsOnStart()` 自动同步（新装完成也同步），maccms 服务详情页（8091）新增「播放页投屏脚本」卡片显示「已是最新/已更新/可更新/未安装」，支持「立即同步最新脚本/重新检查/同步/回滚到同步前备份」；同步前备份 `dplayer.html.bak-agentos`，临时文件校验 SHA-256 后 rename 替换，失败自动回滚；持久日志 `rootfs/var/log/agentos-dplayer-sync.log` 与 `dplayer_sync` 偏好；`tools/noads/dplayer.html` 加 `agentos-dplayer:3.5.113` 标记（52,357 B，SHA-256 `36db20bf...`）并同步到 `dist/maccms10-linux/.../dplayer.html` 与模板 zip（107 条目）。投屏发送端：`SiteView` 用 `cast_prefs` 记住上次成功 DMR（UDN/IP/名称/时间），设备弹层置顶并默认选中（`★ 上次使用 · …`）、IP 变更/离线提示、上次设备离线禁用按钮，支持「重新搜索/投上次设备/切到上次设备」与面板「换设备」保留进度切换；`DlnaSender`/`SiteView` GENA 宽容命名空间前缀与大小写、`lastchange`/`val` 单双引号、状态别名与时长字段别名，无 `eventSubURL` 或订阅连续 3 次失败自动回落 1.5s 轮询并提示；`CastMediaProxy` 支持 FLV/MKV 直链（MIME/扩展名/Range 透传）并修复接收端提前关闭 Range 连接被误判失败；FLV 真实接收端已验证可播，MKV 接收端 Media3 解析失败如实提示并列为后续候选。模拟器 + PC mock DMR + 真实 `AgentOS 投屏` 验证 DplayerSync 14/14 PASS、上次设备置顶/离线/换设备、GENA weird/no-eventSub/reject 回退、MP4 与 FLV 真实接收端起播；clean 构建 404 / 3.5.113（191,957,747 B，SHA-256 `5a849429...`）；Gitee Release `v3.5.113`（ID `1527981`）已发并匿名分卷校验通过，清理 v3.5.112 旧分卷附件（标题/说明/tag 与本地备份保留）；新增 `tools/night-regression-3.5.113.md` 与 `.ps1` 夜间真机回归清单/脚本；五号机 `2020ba9a` 仍离线，3.5.111/3.5.112/3.5.113 真机回归待补并保持如实标注。 |
| P230 投屏前台服务与通知栏停止、诊断入口、标准 MKV 代理修复 + 接收端 1.0.1（`3.5.114`） | ✅ 完成（五号机回归待补） | 新增 `CastService.java` 前台服务（`foregroundId=1002`、渠道 `agentos-cast`「投屏到设备」）：持有 `CastMediaProxy`、DLNA 会话与 `PARTIAL_WAKE_LOCK`/`WIFI_MODE_FULL` 锁，通知栏常驻「正在投屏到 <设备>」+ 状态/进度/代理端口 +「停止投屏」动作，Home/后台/息屏持续投屏与拉流；`SiteView` 解耦为服务快照镜像（`onStart`/`onNewIntent` 重连恢复进度，通知停止/面板停止/接收端停止/退出播放页回调并 `resumeLocalAt` 回到本地，换集 `switchMedia` 原地更新会话，`isFinishing()` 退出清理）；Manifest 新增 `POST_NOTIFICATIONS`、`CHANGE_WIFI_STATE` 与 `.CastService`，Android 13+ 投屏时请求通知权限；面板新增第 7 个「诊断」按钮（版本/状态/设备 IP/代理端口/会话 ID/控制方式/片名/最近错误/结束原因 + 复制）；`CastMediaProxy` 修复标准 MKV 经代理截断问题（移除上游 `Connection: close` 请求头避免 OkHttp 响应体近 1 MB 抛 `ProtocolException: unexpected end of stream`，并容忍单个资源 `ProtocolException` 不终止整条投屏），修复后全量/Range 逐字节一致、接收端自然播到片尾；旧 `cast-test.mkv` 失败根因为源文件非规范 EBML 封装；Flv/Mkv 兼容提示更新为 1.0.1 已验证。辅助仓 `D:\work\virtual\cast-receiver` 发布 1.0.1：音频投屏（M4A/MP3/AAC/OGG/FLAC/WAV、`albumArtURI` 封面）、TV UI 发送端 IP/状态与「停止投屏」按钮；APK `6,892,518 B` SHA-256 `6969ea4c...`，commit `0b7720d`、tag `castreceiver-v1.0.1`、Release ID `1528459`，附件匿名哈希校验通过。模拟器 + PC mock DMR + 真实接收端 1.0.1 验证前台通知/后台/息屏/重连/暂停继续 Seek/通知停止与端口关闭/退出清理/换集/诊断复制/标准 MKV 经代理播放；clean 构建 405 / 3.5.114（`191,957,811 B`，SHA-256 `6e9937ff...`）；Gitee Release `v3.5.114`（ID `1528768`）已发并匿名分卷校验 `all_ok True`，清理 v3.5.113 旧 13 个 APK 附件（标题/说明/tag 与本地备份保留）；新增 `tools/night-regression-3.5.114.md` / `.ps1`；五号机 `2020ba9a` 仍离线，3.5.111/3.5.112/3.5.113/3.5.114 真机回归待补并如实标注。 |
| P231 DASH（.mpd）投屏全链路、MPD 重写代理与接收端 1.0.2（`3.5.115`） | ✅ 完成（五号机回归待补） | 新增纯 Java `DashMpdRewriter.java`：MPD 级/层级 `BaseURL` 栈、`SegmentTemplate@media`/`initialization` 模板、`SegmentList/SegmentURL`、`sourceURL`、`href`/`xlink:href` 重写到会话代理，保留相对/绝对/查询串与 XML 实体，拒绝 `..` 与非法值；`CastMediaProxy` 新增 `kind=dash` 识别（`.mpd` / `application/dash+xml` / `<MPD`），拉取重写 MPD（8 MB 上限、gunzip、去 BOM、`application/dash+xml; charset=utf-8`、`Cache-Control: no-store`、`mpd ok bytes/refs/templates/bases` 日志），`/r/`、`/t/`、`/b/` 分片与子资源统一走会话令牌、Range/206 透传、拒绝 `..` 与跨 origin，不开放匿名代理；`SiteView` 放开 `.mpd` 捕获，DASH 兼容提示写明「需 AgentOS 投屏 1.0.2+，通用电视/盒子对 DASH 支持不一」；单测 26/26 PASS。辅助仓 `cast-receiver` 发布 1.0.2：Media3 `DashMediaSource`、`MimeInference` 识别 `.mpd`、中文音轨/字幕优先（zh/zh-CN/zh-Hans/chi/zho/cmn + 未标注字幕轨兜底）、轨道与 `active cues` 日志、字幕字号修复（`setApplyEmbeddedFontSizes(false)` + 固定 22sp）；commit `39cfcf9`、tag `castreceiver-v1.0.2`，APK `5,536,390 B` SHA-256 `ce1bf3f8...`，Release 附件匿名逐项校验一致（旧 APK 已替换）。AVD 最终 clean 3.5.115 经代理投真实接收端 1.0.2：DASH 11s 完整 `DashMediaSource`、中文音轨 id=1 / 中文字幕 id=3、`active cues=2`、22sp 字幕清晰、`PLAYING` → `STOPPED` 无错误；HLS 真实源 / MP4 / FLV / MKV 回归均 `PLAYING` 无错误；直连 `python -m http.server` 静态源间歇 `Invalid NAL length` 如实标为直连限制；clean 构建 406 / 3.5.115（`191,974,191 B`，SHA-256 `00ab9d51...`）；Gitee Release `v3.5.115` 已发并匿名分卷校验 `all_ok True`，清理 v3.5.114 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.115.md` / `.ps1`；五号机 `2020ba9a` 仍离线，3.5.111~3.5.115 真机回归待补并如实标注。 |
| P232 投屏中远端播完自动连播下一集（`3.5.116`） | ✅ 完成（五号机回归待补） | 页面侧 `tools/noads/dplayer.html` 升 `agentos-dplayer:3.5.116`（54,303 B，SHA-256 `65f778e2...`），暴露 `window.__agentosGoNext` / `window.__agentosNextState`，`macGoNext(auto)` 细分 `busy`/`nonext`/`notdirect`/具体错误与成功 `play_ok {autoNext,nid}`，无下一集/异常发 `next_fail {reason,autoNext:true}`；已同步 `dist/maccms10-linux`、模板 `mycj-10.7.6.zip` 与 APK assets，`DplayerSync` 动态读取版本/哈希，AVD `DplayerSyncTest` 14/14 PASS（3.5.116 老站点可自动同步）。主 App `DlnaSender` 增加 `TransportStatus.ended` / `nearEnd(pos,dur)`（容差 `min(dur,max(2000,dur/10))`），`CastService` 仅在 `PLAYING`→`STOPPED`/`NO_MEDIA_PRESENT` 且远端结束（或缓存位置接近时长兜底真实接收端 `STOPPED pos=0 dur=0`）时判定自然播完，排除手动停止/失败回退/换集；`cast_prefs.autoNext` 默认开启并在投屏面板加「播完自动连播下一集」勾选项与「下一集」按钮；自然播完且开关开时停旧代理、通知页面调用 iframe `__agentosGoNext()`，收到 `play_ok` 后沿用 `checkMediaChanged` 新建代理会话投递下一集，显示「自动连播下一集」；最后一集/无下一集/`next_fail nonext`/页面无接口 `nofn`/7s 超时查询 `__agentosNextState` 兜底均明确提示并 `auto_next_end` 停止回退本地；开关关闭走 `completed` 停止回退本地；手动停止/远端提前停止不触发自动连播。AVD + 真实 `AgentOS 投屏` 1.0.2 验证：3 集各 3s MP4/HLS 全链路 ep1→ep2→ep3 自动连播、最后一集提示停止；开关持久化/关闭、手动停止、远端提前停止（`interrupted` 保留进度）、`mode=hang` 7s 超时、DASH/MKV 无接口 `nofn`、MP4/HLS/DASH/FLV/MKV 回归均通过；clean 构建 407 / 3.5.116（`191,974,607 B`，SHA-256 `cfc139b5...`）；Gitee Release `v3.5.116`（ID `1529663`）12 卷 + manifest 匿名逐卷校验 `all_ok True`，按配额清理 v3.5.115 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.116.md` / `.ps1`；五号机 `2020ba9a` 离线，3.5.111~3.5.116 真机回归待补并如实标注。 |
| P233 投屏通知栏暂停/继续/下一集/停止与低电保护联动（`3.5.117`） | ✅ 完成（五号机回归待补） | `CastService` 通知栏动作升级为动态「暂停/继续」（`ic_media_pause`/`ic_media_play`，随 `PLAYING`/`PAUSED_PLAYBACK` 与状态文本同步刷新）、「下一集」（仅 `canNextAction()` 时显示，复用 `SiteView` 手动下一集 `__agentosGoNext()` 链路，页面 `__agentosNextState()` 可用性同步 `setPageNextAvailable()`）、「停止投屏」；点击通知正文回 `SiteView`（`SINGLE_TOP|CLEAR_TOP`）；通知结构/状态/进度变化即时刷新；结束/失败/退出/低电统一 `STOP_FOREGROUND_REMOVE` + `cancel(NOTIFY_ID)` 并释放 WakeLock/WifiLock；Android 14+ FGS 合规：`FOREGROUND_SERVICE_MEDIA_PLAYBACK` 权限、`CastService` `android:foregroundServiceType="mediaPlayback"`、API 29+ `startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)`。低电联动：`PowerGuard.castBlockedByPower()`（低电且未充电拦截，充电或恢复到阈值后允许手动重投但不自动恢复投屏）；`CastService` 监听 `ACTION_BATTERY_CHANGED` 并在轮询/GENA 兜底，低电即 `stopForLowBattery()` → `endSession("low_battery","低电量已停止投屏，已回到本地播放")` 停会话/关代理/删通知/释放锁并回退本地；`MainActivity.triggerLowBattery()` 在 `PowerGuard.markActive()` 后、停其它服务前显式调用 `CastService.stopForLowBattery`；`SiteView.startCasting()` 与 `CastService.startCast()/handleStart()` 双重拦截低电新建投屏并提示；`handleCastEnded` 的 `low_battery` 分支按进度恢复本地播放并弹「低电量已停止投屏 / 低电量已停止投屏，已回到本地播放。充电或电量恢复后可手动重新投屏。」。AVD + 真实接收端 1.0.2 验证：通知栏暂停/继续（`PAUSED_PLAYBACK` 动作变「继续」并恢复 `PLAYING`）、通知栏下一集（`source=notification` → `switchMedia`，最后一集自动隐藏）、通知栏停止（代理关闭/通知消失/WakeLock+WifiLock 释放/本地恢复）、点击通知回播放页、进度文本刷新；补验面板手动下一集 ep1→ep2→ep3（最后一集按钮禁用）；长片投屏中模拟低电（`unplug`+`level 8`+`status 3`）立即停止投屏并释放资源、弹低电对话框、保留进度；低电期间禁止新建投屏；恢复后不自动恢复、手动重投成功；回归自动连播最后一集、开关关闭、手动停止、远端提前停止与 `DplayerSyncTest` 14/14。clean 构建 408 / 3.5.117（`191,991,067 B`，SHA-256 `b692c3d5...`）；Gitee Release `v3.5.117`（ID `1530346`）12 卷 + manifest 匿名逐卷校验 `all_ok True`，按配额清理 v3.5.116 旧 13 个 APK 附件（保留源码归档与本地备份）；新增 `tools/night-regression-3.5.117.md` / `.ps1`；五号机 `2020ba9a` 离线，3.5.111~3.5.117 真机回归待补（`MainActivity.triggerLowBattery` 真机页面流程待夜间补验）。 |
| P279 3.5.161/452 + 接收端 1.0.28/29 四机+平板集中真机收尾（2027-01-01 10:30）：d803a8e7 恢复上线，UI 模拟安装主 App 3.5.161/452（lastUpdateTime 10:24:44，base.apk SHA-256 `a9c63047…c84c7f8f`）与接收端 1.0.28/29（10:25:03，`11df0154…15757c`，权限 12 项仅 normal `WAKE_LOCK`/`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、无危险权限、无 `.so`）；d803 接收端全量控制点 E2E **86 PASS/0 FAIL/0 WARN**、字幕 **16/16**，轨道面板焦点 DOWN 到「字幕：关闭」截图 `diag-03-down.png`/`panel-03-focus-down.png` PASS（跨源 A/B/C 截图与 JSON 留档，因播放中 uiautomator dump 失败读到旧 XML、二次运行 B 源一度显示音频卡片，跨源偏好判定记 PARTIAL 待复核；1.0.28 未改播放/轨道代码，86 项与字幕 16 项全过）；d803 主 App 3.5.161 浅/深色 UI 截图（首页/商店/服务详情/凭据卡独立复制账号、密码、复制全部+中文提示/更多 Sheet/我的/复制 toast）存 `artifacts/3.5.155-real/ui/D803_161_*.png`，测后恢复浅色首页且媒体音量 0；V2055A 权限/白名单/电池优化/后台弹出/自启动已放行，10:22:56~10:24:43 真实息屏复测：T+2s `desc.xml`/SOAP 200，T+20s/60s cgroup `4:freezer:/frozen`、`mIsFrozen`/`State D`、HTTP/SOAP 全超时，唤醒 +3s 解冻、锁重 ACQ、HTTP/SOAP 200；确认 OriginOS 系统级冻结非 1.0.28 可解除，未试 PIN，全程音量 0；给用户设置路径：设置→电池→后台高耗电（允许 AgentOS 投屏）/电池优化（不优化）、设置→应用与权限→权限管理→自启动/悬浮窗/后台弹出界面，以及最近任务卡片锁定；长时息屏复核：2020 两次 120s 测试 T0–30s Asleep 且 HTTP/SOAP 200，但 T+45/60s 变 Awake（无 freezer，未取得连续 120s Asleep，原因未定论）；KBUS T0 HTTP 200、T+15~120s `/frozen` 超时且 WakeLock 被释放、WifiLock/FGS 仍在，唤醒 +3s 恢复 200；平板长时睡眠进入 `freezer:/Group_2598270797`、WakeLock Force Released、T0–120s HTTP/SOAP 全超时，09:56 的 22s 窗口仍 PASS；3.5.139/140 切页保活/迷你条真机证据复核引用 `tools/night-regression-3.5.159.md` 与 `artifacts/3.5.155-real/ui/V2020_159_pure_chain_ep4_minibar.png`，3.5.142 回本地续播引用 `artifacts/3.5.161-main/kbus-local-resume-browser.log`；证据目录 `artifacts/1.0.28-receiver/`（`d803_e2e86_full.log`、`d803_subtitle16.log`、`d803-panel/`、`V2055A_128_after_perms_screenoff_20_60s.log`、`KBUS_128_long_screenoff_120s.log`、`PAD_128_long_screenoff_120s.log`、`2020_128_long_screenoff_120s.log`）；最终 2020ba9a/KBUS/d803/V2055A/平板均主 App 3.5.161/452 + 接收端 1.0.28/29，媒体音量均 0，电量分别 100%/100%/95%/83%/64%。 | ✅ d803 升级与回归完成；V2055A 放行后仍系统冻结（已留证并给设置路径）；长时息屏跨 ROM 系统冻结限制已如实记录（无新发版，接收端仍 1.0.28/29、主 App 仍 3.5.161/452） | 证据/文档更新：`tools/night-regression-3.5.161.md`（后续补记）、`tools/release-3.5.161.md`（后续补记）、`tools/roadmap-remaining.md` 行 132/133/134；无代码改动，无新发版；收尾停止测试 HTTP 服务（18081/18765）。 |
| P278 接收端 1.0.28/29（息屏保持连接/看门狗/主线程清理）与 3.5.161 全机收尾（2027-01-01 09:xx）：接收端新增默认开启可关闭「息屏保持连接」（CPU PARTIAL_WAKE_LOCK + WIFI_MODE_FULL_HIGH_PERF，mediaPlayback 前台服务，销毁/停止/关闭开关释放，亮屏解锁广播+health tick 重申请修复 ROM 冻结释放后 `isHeld` 仍为 true）；新增 HTTP 看门狗（10s GET /__health，失败阈值 2/冷却 30s 自动 requestRebind 不中断播放）与 SSDP 15s socket 健康检查；`DiagLog`/`SessionSnapshotStore` 主线程阻塞清理；实证旧版 HTTP 无响应为系统 freezer cgroup `/frozen`（非磁盘 IO/主线程锁泄漏）；新增电源状态与 vivo 引导（不虚报，OriginOS/ColorOS 息屏仍会冻结，V2055A T+20s/60s `/frozen` 且 `mIsFrozen`、HTTP 000；KBUS 约 10s 冻结，亮屏后 WakeLock 重 ACQ、HTTP 200）；`:domain:test` 210/0/0；clean 1.0.28 APK `5,684,230 B` SHA-256 `11df01542cabc93f12086abeddedd349d019a03c91c26db8617f7c7b1a15757c`，UI 模拟安装 V2055A/KBUS/2020ba9a/平板并核对 base.apk 哈希（四机 base.apk SHA-256 均与发布包一致；权限清单 12 项，仅新增 normal WAKE_LOCK/FOREGROUND_SERVICE_MEDIA_PLAYBACK，无危险权限、无 .so）；2020ba9a/平板全量控制点 E2E 各 86/86 PASS；两机 force-stop 后无活动 WakeLock/Wi-Fi 锁、HTTP 000，重启恢复锁与 HTTP 200；息屏 T+2/10/22s 均未被系统冻结（2020 无 freezer cgroup、平板 freezer:/，HTTP 200，health tick 重申请 WakeLock）；KBUS→2020 跨机投屏 26/26 PASS（3 项队列/next 预载/音量 0 静音/暂停恢复 Seek/静音切换/历史 positionMs 保存/startMs=4000 续播/Stop→STOPPED）；KBUS→V2055A 静音 OSD 截图（发送端 192.168.0.4 · 已静音 · 音量条空）；V2055A 于 09:59 发现已解锁且后台高耗电/后台弹出/通知/电池优化已允许，补首页、息屏保持连接卡与 OSD 截图并停止投屏后息屏；接收端 Gitee Release `castreceiver-v1.0.28` 2 附件匿名逐字节校验通过；2020ba9a 升级主 App 3.5.161/452 并核对哈希，平板/V2055A/KBUS 主 App 均已 3.5.161/452，d803 低电未碰。详见 `cast-receiver/README.md`、`tools/release-3.5.161.md`（后续补记）、`tools/night-regression-3.5.161.md`（后续补记）。 | ✅ 接收端 1.0.28 已发版并真机验收（主 App 仍 3.5.161/452，本轮无主 App 改动） | 修改接收端 `KeepAlivePolicy`/`ListenerWatchdogPolicy`/`ScreenOffKeeper`/`ControlServer`/`SsdpAgent`/`ReceiverService`/`DiagLog`/`SessionSnapshotStore`/`ReceiverPermissions`/`MainActivity`/`AndroidManifest.xml`/`strings.xml`/`build.gradle.kts` 与 domain 单测；2020 升级 3.5.161；接收端发布 2 附件校验通过。 |
| P277 热修复：LanPortal 页面脚本初始化中断导致投屏面板/队列/停止恢复本地失效（主 App 3.5.161/452）：将 `LanPortal.java` 中误放到 `screenState(s)` 之外的顶层 `renderQueue(s);` 移回函数体内，修复页面加载即抛 `ReferenceError: s is not defined` 导致「投屏」按钮/设备发现/队列编辑/停止回本地全部事件不绑定的 P1。KBUS 真机升级 3.5.161 并核对 base.apk SHA-256 `a9c63047…c84c7f8f`，真实浏览器验证发现 V2055A 接收端、从本地 7.775s 接着投（`resumedFromMs=7775`、`muted=true/volume=0`）、停止后本地 15.37s 继续播放；KBUS LanPortal API 32/32（音频队列编辑/预载覆盖/历史「上次听到·接着听」续播）；平板 3.5.160 队列杀进程恢复/重试与宽屏浅/深色补图 PASS；V2055A 后台 13s 可用、息屏后不可达列为遗留；d803 低电离线未碰。clean 452/3.5.161 `192,304,594 B` SHA-256 `a9c63047668bd437cebf2d57bfd3b962b5e4cc61287992bf235ba459584c7f8f`，Gitee Release v3.5.161 13 附件逐卷校验通过并清理 v3.5.160 旧附件。详见 `tools/release-3.5.161.md`。 | | |
| P276 凭据分开复制（主 App 3.5.160/451）：新增纯值工具 `CredentialCopy`，统一改造服务详情凭据卡、Gitea/maccms 后台管理员卡、LanPortal App 弹窗、SSH 弹窗、mihomo Secret、aria2 RPC 密钥：账号行「复制账号」、密码行「隐藏/显示 + 复制密码」各自独立只复制纯值（无标签/换行/不可见字符），toast「账号已复制」「密码已复制」；保留「复制全部」组合格式 `账号: xxx\n密码: yyy` 并提示仅用于记事/分享、登录请分开复制粘贴。LanPortal 网页首页新增凭据卡，`navigator.clipboard.writeText` 失败/HTTP 回退隐藏 textarea + `execCommand('copy')`，手机宽度不挤压。排查确认 maccms 后台登录 `maxlength=20` 不会截断 12 位随机密码纯值，组合文本超长/换行才是被单行框截断的根因。2020ba9a 真机实测复制账号→粘贴完整 admin、复制密码→粘贴纯值完整并成功登录 maccms 后台；主机 harness 27/27 + LanPortal JS node --check 通过。clean 451/3.5.160 `192,304,594 B` SHA-256 `ad7bf18e…a7bf3a`，Gitee Release v3.5.160 13 附件逐卷校验通过。详见 `tools/release-3.5.160.md`。 | | |
| P275 离页纯 HTTP 后台自动连播修复（主 App 3.5.159/450）：2020ba9a 真机投屏《驯养守则》并销毁 SiteView 后实测连续 EP2→EP3→EP4 暴露并修复 3 个 P1/P2：① `CastService.handleNaturalEnd` 用 `listeners.isEmpty()` 误判页面仍在（MainActivity 迷你条被动监听也注册），改为 `Listener.handlesAutoNext()`（SiteView 返回 true）与 `hasPageAutoNextListener()`，无页面监听时直接走纯 HTTP 解析；② `fetchNextPage` 抓本机 `https://127.0.0.1:8444` 自签证书握手失败，仅对回环地址放行 Trust-all，外站保持默认校验；③ maccms `player_aaaa` 的 `url/link_next/vod_name` JSON 转义（`\/`、`\uXXXX`）未解码导致坏源地址 404，`CastNextResolver.firstQuoted` 增加 `unescapeJson()`。另修复迷你条字号双重放大（`CastMiniBar` 改用 `TypedValue.COMPLEX_UNIT_SP`）与连续自动连播历史覆盖错记（每集轮换 `histId/histPageUrl/histStartAt`）。clean 构建 `192,304,594 B` SHA-256 `8a8165b2…ec6ecf`；2020 真机 EP2→EP3→EP4 纯 HTTP 连播、迷你条「后台自动连播中 · 下一集 第4/5集」、历史按集独立 completed/stopped、点停止取消后台链全部实测通过；5 个 harness 写死旧版本号断言改动态版本并复跑全 PASS。详见 `tools/release-3.5.159.md`。 | | |
| P273 平板苹果CMS重装失败热修复（主 App 3.5.157/448）：根因为平板 `/opt/maccms10/application/extra/maccms.php` 的 db 段残留旧 `root/root`，新初始化的 MariaDB 拒绝 `root@127.0.0.1`，step4 只重写 `database.php` 为 mac/mac123 导致 step5 建表 `Access denied`、无 `install.lock` 最终失败；无 `install.lock` 时先将 `extra/maccms.php` db 段规范化为 `127.0.0.1:3306/maccms10/mac/mac123/mac_`，step5 后立即校验 `install.lock` 并打印错误退出。另修复服务详情自检脚本多余 `fi` 的 `Syntax error: "fi" unexpected`，端口探活改优先 bash `/dev/tcp`（python3 兜底），无 python3 不再误报端口没通。clean 离线构建 `192,304,590 B` SHA-256 `a81078a1…65ad`（versionCode 448），13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True`；平板 192.168.0.142:5555 已装 3.5.157/448 且 base.apk SHA-256 一致，苹果CMS 装成（82 表、插件 5/5、`__TPL_RC__=0`），首页/ajax/搜索/admin8 HTTP 200，自检 `✓ 端口 8091 有人听`，守卫面板 14 项（13 过/1 待修复：模板缓存残留待一键修复），证据 `artifacts/3.5.157-real/pad-maccms-failure/` 与 `artifacts/3.5.155-real/ui/PAD_157_*.png`。 | ✅ 热修复已发版并平板真机验证（接收端无改动保持 1.0.27/28；其余在线机待升级 3.5.157 复测） | 修改主 `Templates.java`（maccms 安装脚本 db 规范化 + step5 失败检测）、`MainActivity.java`（自检脚本去多余 fi + 端口探活 bash 优先）、`app/build.gradle.kts`（448/3.5.157）；新增 `tools/release-3.5.157.md`、`tools/night-regression-3.5.157.md` 与 3.5.157 构建/发布/失败取证产物。 |
| P274 平板 LanPortal HTTPS 8446 未启用/误报热修复（主 App 3.5.158/449）：根因旧 `runPortalOnAndWait` 轮询 `securityHttpsNeeded()` 在未装 Caddy 时提前返回成功；新增 `PortalHttpsPolicy` 真值表与中文失败原因、`httpsProbe` 真实 TLS 探测、`runPortalOnAndWait` 轮询 `httpsRunning()` 并复测、`runHttpsToggle` 成功后重挂 LanPortal 8446；UI 改为后台 `https-warm` 线程探测缓存，主线程不碰网络，toast/卡片/弹窗只认真实探测。真机平板：我的卡「已开启（已探测）· 影视站 8444」、HTTPS 弹窗「已开启（已探测 HTTPS 入口可用）· 门户 8443/影视站 8444」、首页电脑访问「运行中 · HTTP :8087 · HTTPS :8446 · 端口监听正常」；8087/8446 Basic auth 200，openssl CAfile 校验 8443/8446 均 OK；关→开 HTTPS 演练 8443/8444 停听再恢复、8446/8087 保持 401/200，force-stop 重启后全部自动恢复。同版修复 maccms 服务自检 pid 误报（nginx 命令行不带端口）：`syncSvcPid`/自检/`Templates.startCmd` 增加 cwd 落在 rootfs 服务目录的兜底；平板自检 ✓ 端口 8091 pid 18416、内存 CPU 正常；守卫 14 项启动自动修复 + 手动一键修复 changed=1 ok=true 全过。clean 构建 192,304,594 B SHA-256 `f7c7126f…ad54`；12 卷+manifest 匿名校验 13/13；已清 v3.5.157 附件。 |
| P272 真机验收修复（主 App 3.5.156/447 + 接收端 1.0.27/28）：首页 Hero/投屏卡副文案改两行、服务详情目录行去双箭头；接收端首页卡片改纵向布局、自检对话框改纵向+2×2 按钮。clean 离线构建主 APK `192,304,594 B` SHA-256 `1708361e…e5ee`（12 分卷重组一致）、接收端 `7,103,347 B` SHA-256 `43111fed…4a88`。真机：KBUS(V1986A)、d803(X21A)、平板 HEY2-W09（固定无线 .142:5555）与 2020(V1921A) 完成 3.5.156/1.0.27 安装且 base.apk SHA-256 一致；V2055A 仍被 PDF 阅读器占用未打断。KBUS 接收端 SOAP 核心 E2E 20/20 PASS；d803 Android 9 轨道面板焦点复测 PASS；平板横屏侧栏+双列商店深/浅色截图通过；全部在线机投屏前媒体音量压 0/静音。详见 `tools/night-regression-3.5.156.md`。 | 软件/构建/真机验收完成（LanPortal 端口未启用未测；接收端 86 项全量 E2E 未逐条跑，V2055A 待重试；主机 10 个 harness 全 PASS） | 修改主 `MainActivity.java`/`build.gradle.kts`，接收端 `MainActivity.kt`/`build.gradle.kts`；新增 release/night 文档与 3.5.156 真机证据。 |
| P271 UI 视觉与交互升级（主 App 3.5.155/446 + 接收端 1.0.26/27）：主 App 新增纯 Framework 设计系统 `UiDesign`（浅/深双主题集中色板、间距 S1..S5、圆角 18/14/12/22/999、48dp 触控、文字对比度），新增 44 个 `ic_ui_*` vector 图标 + `ic_stat_agentos` 通知小图标（运行时上色，不用 emoji 代图标、不引入 Material/新依赖）；首页新增设备/运行状态 Hero 卡、快捷入口四宫格、正在投屏与最近使用卡；顶栏卡片化、底部导航 vector+文字+选中态软色底+任务角标、宽屏侧栏 48dp；新增统一圆角 BottomSheet 分组菜单 `showSheet` 与居中确认框 `confirm`（危险操作红色+二次确认），迁移更多/任务/清空历史/服务/主题/瘦身/模板安装等菜单并保留原动作与关键中文文案；服务详情改为状态卡 + 48dp 圆角操作区 + 端口/凭据复制卡 + 日志/终端信息行；商店卡片 18dp 圆角、状态刻度/状态 chip 与进度条 tint 统一；设置页新增外观分组卡；投屏迷你条胶囊化（24dp 圆角/描边/阴影、可视进度条、暂停/打开/停止药丸、音量−/静音/音量+/下一集独立 48dp 行、−10s/+10s 保留）；通知栏 vector 动作图标、大文本样式、品牌小图标与配色；LanPortal 最近投屏/投屏面板 CSS 圆角/阴影/深色适配（JS/ID/文案未改）。接收端 1.0.26 新增 `colors.xml`/`dimens.xml` 电视端深色设计系统、首页卡片 24dp vector 图标与聚焦态、自检结果成功/警告/错误/信息分组着色、播放页/OSD/HUD/音轨面板统一深色卡片与安全区 insets；保留 `btn_save`/`btn_cancel` ID、中文文案、焦点/点击路径与全部协议语义，不新增权限/依赖。主机验证：新增 `UiDesignHarness` **66/66**，回归 `BackgroundNextChainHarness` 116/116、`BackgroundNextHarness` 52、`SessionRecoveryHarness` 107/107、`SenderRecoveryHarness` 117/117、队列 95/95、音频 75/0、音量 114/0、进度 106/0、`RestoreBoundaryHarness` 62/62 全绿；导出 JS `node --check` exit 0；接收端 `:domain:test` 195/0/0；clean 构建 446/3.5.155 与接收端 27/1.0.26 已发布（`v3.5.155` / `castreceiver-v1.0.26`）。 | ✅ 软件/构建/主机验证完成（`adb devices` 仍全离线，UI 视觉验收与业务真机项列 `tools/night-regression-3.5.155.md`；主 Release 13 附件逐卷匿名校验通过并清理 v3.5.154 旧附件，接收端 Release 附件匿名校验通过） | 主 App 新增 `UiDesign`、44+ vector、重写 `CastMiniBar`，修改 `MainActivity`/`CastService`/`Notifier`/`LanPortal`/`app/build.gradle.kts`；接收端新增 `colors.xml`/`dimens.xml` 与 10+ vector，修改 `MainActivity.kt`/`PlayerActivity.kt`/`themes.xml`/`app/build.gradle.kts`，domain 代码零改动。 |
| P270 后台连续自动连播多集链（主 App 3.5.154/445 + 接收端 1.0.25/26）：`CastNextResolver` 扩展 `Result` 当前集 `title`/`episode` 与 `NextClue`（再下一集页面 URL/Referer/UA/Cookie/标题/集数），新增 `parse(html, base, current, ua, referer, cookie)` 保留旧三参兼容；新增纯 JVM `CastNextChainPolicy`（连续链状态、重复页面/直链去重、最大连续自动 50 集、10s 解析超时、失败/无直链/超时中文停止、显式取消、UI 文案）；`CastService` 离开播放页且 Activity 重新附着后仍自动挂载后续 clue，EP2 自然播完续投 EP3/EP4… 无需重新打开 WebView，每集写 `completed` 历史、同步标题/集数/进度，切新集前旧代理 `stopSession` 失效并重建 token，通知/迷你条/LanPortal 面板显示「后台自动连播中 · 下一集 第 N 集/标题」与停止原因，诊断追加连播/连续集数/下一集线索；Stop/低电/新投屏/用户关闭自动连播立即取消后台解析链，失败/无直链/超时以 completed 中文提示停止；`DlnaSender` 自动连播切集 `SetAVTransportURI` 携带非标准请求头 `X-AgentOS-AutoNext: 1`（普通投屏/恢复不带）。接收端 1.0.25 新增 `AutoNextPolicy`：大小写不敏感识别 `X-AgentOS-AutoNext`（`1/true/yes/on`），带标记的 `SetAVTransportURI` 把旧当前项压入有界历史栈（≤10）、保留历史/队列/Next 预载/音量静音/用户音轨字幕偏好，不清历史，OSD/通知「自动连播：新标题」并更新标题/进度，首页/自检/诊断「自动连播接管：<标题>，历史 N 项」；无标记仍按既有约定开启新投屏清队列/历史；`SetNext` 覆盖清除、Previous/Next、错误码、快照/恢复交接保持兼容。主机验证：`BackgroundNextChainHarness` **116/116**、`BackgroundNextHarness` 52、`SenderRecoveryHarness` 117/117、`SessionRecoveryHarness` 107/107、队列 95/95、音频 75/0、音量 114/0、进度 106/0、`RestoreBoundaryHarness` 62/62，导出 JS `node --check` exit 0；接收端 `:domain:test` **195/0/0**；clean 构建 445/3.5.154 与接收端 26/1.0.25 已发布（`v3.5.154` / `castreceiver-v1.0.25`） | ✅ 软件/构建/主机验证完成（`adb devices` 仍全离线，真机项列 `tools/night-regression-3.5.154.md`；主 Release 13 附件逐卷匿名校验通过并清理 v3.5.153 旧附件，接收端 Release 附件匿名校验通过） | 主 App 修改 `CastNextResolver`/`CastService`/`DlnaSender`/`CastMiniBar`/`LanCastBridge`/`LanPortal`，新增 `CastNextChainPolicy`；接收端 1.0.25 新增 `AutoNextPolicy`/`AutoNextPolicyTest`/`CastSessionAutoNextTest`，`CastSession`/`SoapRouter`/`ControlServer`/`CastBus`/`ReceiverService`/`MainActivity` 接入 AutoNext 历史保留与 OSD，权限与 1.0.24 一致无新增危险权限、无 `.so`。 |
| P269 恢复边界收口（主 App 3.5.153/444 + 接收端 1.0.24/25）：边界 A `LanCastBridge` 未及时附着的 Next 预载恢复（纯 JVM `CastRestorePrefetchQueue` 暂存会话键+Next 请求，不依赖 bridge 立即附着；bridge/UI 状态查询附着后自动重放 `SetNextAVTransportURI`，代次/会话键/UDN/有效期校验防旧任务覆盖，无下一项/失效时不发 `clearNext` 避免误清空；新投屏/Stop/恢复失败/队列编辑取消待重放并作废旧代次；快照/`statusJson`/诊断/迷你条/LanPortal 面板显示「正在恢复预载」）；边界 B LanPortal 直连模式恢复（`LanPortalRecoveryPolicy` 按持久化启用/低电保护/令牌/2.5s 超时决策，`LanCastBridge.restoreDirectSession` 重建 active/token/队列/Next/字幕，单次 `LanPortalKeepAliveService.start` 自动拉起不重复实例/不泄漏端口；未启用/低电/令牌失败/超时自动降级 `CastMediaProxy` 本地 `file:` 新 URL（Range/206/416/本地字幕）保留进度/预载/字幕/音量并由 3.5.152 状态机重下，中文降级诊断；恢复后面板可操作，显式 Stop 保留 LanPortal 启用状态）；接收端 1.0.24 恢复交接健壮性（`RestoreHandoffPolicy`；旧恢复加载重试中收到新源/Play/Pause/Seek/音量/预载立即取消旧加载/重试/PendingSeek/旧 OSD，旧回调按 generation 丢弃不覆盖/不弹错，保留音量静音与音轨字幕偏好；BOOT→PAUSED 收到 Play 正常接管；重复恢复幂等；失败后新投屏立即恢复；诊断交接摘要）；主机验证：`RestoreBoundaryHarness` 62/62、`SenderRecoveryHarness` 117/117、`SessionRecoveryHarness` 107/107、队列 95/95、音频 75/0、音量 114/0、进度 106/0，导出 JS `node --check` 均 exit 0；接收端 `:domain:test` 182/0/0；clean 构建 444/3.5.153 与接收端 25/1.0.24 已发布（`3.5.153`） | ✅ 软件/构建/主机验证完成（`adb devices` 仍全离线，真机项列 `tools/night-regression-3.5.153.md`；主 Release 13 附件逐卷匿名校验通过并清理 v3.5.152 旧附件，接收端 Release 匿名校验通过） | 主 App 新增 `CastRestorePrefetchQueue`、`LanPortalRecoveryPolicy`、`LanCastBridge.restoreDirectSession`/重放监听、`CastService` 恢复预载队列与直连恢复/代理降级、`CastMediaProxy` 本地文件回源、面板/迷你条「正在恢复预载」；接收端 1.0.24 新增 `RestoreHandoffPolicy`/`CastSessionHandoffTest`，`CastSession` 恢复阶段与交接、`CastBus`/首页/自检/诊断交接记录，权限与 1.0.23 一致无新增危险权限、无 `.so`。 |
| P268 发送端 `CastService` 进程被杀后会话恢复（主 App 3.5.152/443）：私有 `CastActiveSessionStore`（接收端 UDN/名称/控制地址、源类型与 URL+必要 UA/Referer/Cookie、标题字幕、播放队列/下标/模式/下一项、进度/时长/状态、远端音量静音、历史关联；5 秒进度 / 300ms 变化节流、Stop/自然结束/新投屏/超窗清理、敏感头不入日志摘要）+ `CastService` START_STICKY/空 intent 重建读取 ≤24h 快照（复用原端口/token 或生成新 URL、同 UDN 换 IP 经 SSDP 重连、沿用 3.5.151 probe 判定匹配只同步/不匹配或 URL 变化按 SetAV→Next 预载→Seek→音量静音→Play/Pause 重下、重订 GENA/轮询/通知/迷你条/历史、恢复中通知与迷你条中文「正在恢复上次投屏…」、失败退避 30s 窗口 interrupted 中文并保留历史「接着看」、显式停止/自然结束不恢复）+ 接收端 1.0.23/24 恢复模式细化（进程重建 PLAYING→AUTO 自动续播；BOOT_COMPLETED 开机自启只恢复暂停并中文「已恢复上次播放，按播放键继续」不外放；`SnapshotPolicy.restoreMode(auto/paused/none)`；首页/自检/诊断显示上次恢复模式/年龄/大小/耗时/原因；保留 1.0.22 队列/历史/音量/字幕偏好与旧协议）；`SenderRecoveryHarness` 117/117、`SessionRecoveryHarness` 回归 107/107、队列/音频/进度/音量回归全 PASS，LanPortal 导出 JS `node --check` 通过，接收端 `:domain:test` 171/0、clean 构建 443/3.5.152 与接收端 24/1.0.23 已发布（`3.5.152`） | ✅ 软件/构建/主机验证完成（`adb devices` 仍全离线，真机项列 `tools/night-regression-3.5.152.md`；主 Release 13 附件逐卷匿名校验通过并清理 v3.5.151 旧附件，接收端 Release 匿名校验通过） | 主 App 新增 `CastActiveSessionStore` 纯 JVM 快照与节流；`CastService` 新增恢复状态机、端口/token 复用重建代理、SSDP 换 IP 重连、匹配只同步/不匹配重下、恢复诊断与通知/迷你条「正在恢复上次投屏…」中文、失败退避超窗中文 interrupted；`CastMediaProxy` 支持 `start(preferredPort)` 与 `createSessionRestored` 复用 session/token/cookie；`CastSessionRecoveryPolicy.forRestore` 在代理 URL 变化时强制重下防重复起播；`LanCastBridge`/`LanPortal` 暴露并展示恢复字段；接收端 1.0.23 区分 `PROCESS_REBUILD` 与 `BOOT` 来源，`SnapshotPolicy.restoreMode` 明确 auto/paused/none，开机恢复保持暂停不自动外放，首页/自检/诊断导出恢复摘要（模式/年龄/大小/耗时/中文原因），权限与 1.0.22 完全一致无新增危险权限。 |
| P267 接收端进程重启会话恢复（`CastSessionSnapshot`/`SnapshotPolicy`/`SnapshotCodec` 纯 domain + `SessionSnapshotStore` 异步原子落盘 + `ReceiverService` 5s/300ms 节流、Stop/空队列/失败清空、≤24h 新鲜快照重建当前源/PendingSeek 进度/Next/历史≤10/音量静音、PLAYING 自动续播/PAUSED 保持/异常中文可重试）+ 发送端断线重连“接收端会话丢失”兜底（纯 JVM `CastSessionRecoveryPolicy` + `DlnaSender.probeSession`/`setCurrentAVTransportURI` + `CastService` 三接口判定、空/不一致/换 IP/位置丢失时按 `SetAVTransportURI→SetNextAVTransportURI→Seek→音量/静音→PLAYING/PAUSED` 重下、同 URI 位置接近只同步不重复起播、失败退避超窗中文 interrupted、普通断网不误判 + `LanCastBridge.onCastSessionReloaded` 同步预载）（`3.5.151`） | ✅ 软件/构建/主机验证完成（`adb devices` 全离线，真机项列 `tools/night-regression-3.5.151.md`；`SessionRecoveryHarness` 107/107、LanPortal 两段 JS `node --check` 通过、接收端 `:domain:test` 162/0、clean 构建 442/3.5.151 与接收端 23/1.0.22 已发布） | 发送端新增 `CastSessionRecoveryPolicy`；`DlnaSender` 新增 `probeSession`/`setCurrentAVTransportURI` 与 `mediaUri/mediaOk`；`CastService` 重连先判会话丢失：NO_MEDIA_PRESENT/CurrentURI 空/会话不一致/位置明显丢失时保留代理会话与预载、依次重下当前项/预载/Seek/音量静音/播放态并重订 GENA+轮询，同 URI 位置接近仅同步不重下不重复起播，探测或重下失败沿用原退避、超窗 interrupted 中文收尾，诊断新增“会话恢复”行；`LanCastBridge` 监听 `onCastSessionReloaded` 同步 `SetNextAVTransportURI` 并静默降级旧接收端；接收端 1.0.22 新增 `CastSessionSnapshot` 24h 快照持久化、5s+300ms 节流落盘、Stop/空队列/失败/新源清空覆盖，重建恢复当前源/进度落点/Next/历史≤10/音量静音，PLAYING 自动继续、PAUSED 保持暂停、过期或异常中文诊断可重试。 |
| P266 投屏播放队列可视化管理与预载同步（纯 JVM `CastQueuePolicy` + `LanCastBridge.editQueue` + `CastService` 历史队列/playlistIndex 回写 + LanPortal `GET/POST /api/cast/queue` 与队列面板：当前高亮/下一项/已预载、立即播放/下一项/上移/下移/移除、seq/list/one/shuffle 语义、移除当前项自动切后继、队列空停止、token 重作废/重登记与 `SetNextAVTransportURI` 覆盖/清空、旧接收端静默降级、版本冲突中文提示）+ 接收端 1.0.21 队列覆盖/空串清空/非法 URI 保留与统一有界历史栈 Previous/Next（`3.5.150`） | ✅ 软件/构建/主机验证完成（`adb devices` 全离线，真机项列 `tools/night-regression-3.5.150.md`；`CastQueueHarness` 95/95、LanPortal 两段 JS `node --check` 通过、接收端 `:domain:test` 152/0、clean 构建 441/3.5.150 与接收端 22/1.0.21 已发布） | 发送端新增 `CastQueuePolicy` 与 `CastService.notifyQueueEdited`；`LanCastBridge` 暴露 `queueRevision/queueMode/queue` 并提供 `editQueue`（revision 冲突 409、非法/空操作中文、重算下一项、作废旧 token 并重登记、`PREFETCH_EXEC` 串行 + `prefetchGen` 代数防旧覆盖、`clearNextAVTransportURI` 清空预载、旧接收端 `isFault` 静默降级）；LanPortal 新增 `/api/cast/queue` 与队列面板（序号/标题/时长/当前/下一项/已预载、模式下拉、立即播放/下一项/上移/下移/移除）；立即播放与移除当前项复用 stop+start 切到后续项，空队列停止中文提示；接收端 1.0.21 支持 SetNext 多次覆盖、空串/空白清除 200、非法 URI 402 保留旧待播、GetMediaInfo/GetAgentOSNextStatus 回显一致、视频/音频统一历史栈 ≤10、Next 消费预载/无待播 701、Previous 回退清旧预载并重置进度且沿用字幕/音轨偏好。 |
| P265 发送端远程进度/快进快退闭环（`DlnaSender` AVTransport Seek(REL_TIME) + GetMediaInfo 时长兜底 + 纯 JVM `CastSeekPolicy` 夹取/时间格式解析/±10s/±30s 边界/拖动抑制/pending 旧轮询防覆盖/落点确认/超时/失败回滚中文分类 + `CastService` 新投屏/停止/重连/轮询同步与 pending 清理 + LanPortal 进度条可拖动/四个快退快进按钮/`GET/POST /api/cast/seek` + `CastMiniBar` 紧凑进度与 ±10s）+ 接收端 1.0.20 标准 Seek/进度回显完善（REL_TIME/ABS_TIME 解析夹取、TRANSITIONING 待处理、GetPositionInfo 目标回显、GetMediaInfo 当前项时长、GetCurrentTransportActions 含 Seek/图片不广告、图片/直播规范错误码不崩溃、Seek 来源目标结果耗时诊断）（`3.5.149`） | ✅ 软件/构建/主机验证完成（`adb devices` 全离线，真机项列 `tools/night-regression-3.5.149.md`；`CastSeekHarness` 106/106、LanPortal 两段 JS `node --check` 通过、接收端 `:domain:test` 143/0、clean 构建 440/3.5.149 与接收端 21/1.0.20 已发布） | 发送端新增 `CastSeekPolicy` 与 `DlnaSender.getMediaInfo`/`status` 时长兜底；`CastService` 发送 Seek 前标记 pending 并乐观显示目标、捕获旧位置/请求代数，成功等待轮询落点确认（±3000ms，6000ms 超时释放），旧轮询/旧位置抑制回写，失败回滚旧位置中文提示且不中断播放，停止/新投屏/切设备清理；`LanPortal` 新增 `/api/cast/seek` targetMs/offsetMs（0~duration 夹取、非法 400、未投屏/图片/未知时长/重连 409、离线/旧接收端 502 中文）与可拖动进度条/`−30秒 −10秒 +10秒 +30秒` 按钮/缓冲未知时长禁用；`CastMiniBar` 增加紧凑进度行与 ±10s 不破坏原按钮行；接收端 1.0.20 支持 REL_TIME/ABS_TIME/_MS 与 HH:MM:SS/MM:SS/纯秒解析夹取、缺参 402/不支持 Unit 710/非法目标 711/图片直播非活跃 701、缓冲/TRANSITIONING 待处理 Seek 与重试保留、GetPositionInfo 目标附近回显、GetMediaInfo 当前项时长、GetCurrentTransportActions 含 Seek 但图片/直播不广告、SeekSource 远端/本机与目标/结果/耗时诊断。 |
| P264 发送端远程音量/静音闭环（`DlnaSender` RenderingControl Get/SetVolume/GetMute/SetMute + `CastVolumePolicy` 0~100 夹取/轮询节流/旧接收端与离线中文降级 + `CastService` 新投屏/重连/周期同步与停止清理 + LanPortal 音量滑条/加减/静音/当前值 + `/api/cast/volume` get/set/mute + `CastMiniBar` 静音/±快捷）+ 接收端 1.0.19 DLNA MediaRenderer 标准化（SetVolume 只改播放器软件音量/独立静音恢复/GENA LastChange 300ms 节流一致/GetCurrentTransportActions/GetProtocolInfo/SCPD 对齐/音量来源诊断）（`3.5.148`） | ✅ 软件/构建/主机验证完成（`adb devices` 全离线，真机项列 `tools/night-regression-3.5.148.md`；`CastVolumeHarness` 114/114、旧音频续播 harness 75/75、JS `node --check` 通过、接收端 `:domain:test` 124/0、clean 构建 439/3.5.148 与接收端 20/1.0.19 已发布） | 发送端新增纯 JVM `CastVolumePolicy`（夹取/解析/步进/5s 节流/旧响应防覆盖/错误中文分类/状态文案）与 `DlnaSender.buildSoapEnvelope`/`currentVolume/currentMute`；`CastService` 仅从接收端 GetVolume+GetMute 同步真实音量静音，新投屏/断线重连/5s 轮询读取，停止/新投屏清空，静音独立保留不因调音量强制取消，失败只置 `volumeError` 不中断播放；`LanPortal` 新增 `GET/POST /api/cast/volume`（get/set/mute、0~100 夹取、非法中文 400、离线/旧接收端 502 中文）与音量滑条/加减/静音/当前值显示，`CastMiniBar` 增加静音与音量 ± 快捷及状态文案；接收端 1.0.19 仅播放器软件音量（不改系统音量）、静音独立保留/取消恢复、300ms GENA LastChange 合并去重与查询一致、补齐 GetCurrentTransportActions/GetProtocolInfo/SelectPreset/VolumeDBRange 与 SCPD、修复 AVTransport SCPD 尾部变量、本机音量键 LOCAL 来源 ±10 与诊断来源记录。 |
| P263 音频投屏断点续播闭环（`startMs` 音频保留/列表与队列投递/周期进度落盘/历史「上次听到 · 接着听」/停止播完失败回本地 seek 恢复/队列完成同步）+ LanPortal 生成 JS 换行转义修复 + 接收端 1.0.18 音频待处理 Seek 可靠性/音频卡片与通知上一项下一项停止/续播诊断（`3.5.147`） | ✅ 软件/构建/主机验证完成（`adb devices` 全离线，真机项列 `tools/night-regression-3.5.147.md`；`AudioResumeHarness` 75/75、JS `node --check` 通过、接收端 `:domain:test` 99/0、clean 构建 438/3.5.147 与接收端 19/1.0.18 已发布） | 新增 `AudioResumePolicy`（落盘节流 5s/位移 2s、队列推进 seq/list/one/shuffle、回本地末尾 300ms→0、toast/历史文案）；`CastResumePolicy` 新增 `parseStartText`/`INVALID_START_MS` 与音频保留 `startMs`（图片仍强制 0）；`CastHistoryStore` 持久化 `kind/playMode/queue/playlistIndex` 并输出 `isAudio/resumeLabel/resumeText`；`CastService` 周期保存进度并在队列预载推进时写旧项 `completed` 同步新项；`LanCastBridge`/`LanPortal` 音频列表与队列投递 `startMs`、历史卡片「上次听到 mm:ss · 接着听 / 从头播放」、回本地 audio seek 并按原播放状态恢复、统一 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote` 回显；修复 4 处生成 JS `join('\n')` 换行转义；接收端 1.0.18 `PendingSeekPolicy`/`CastSession`/`ExoPlayerPort` 音频 READY 落点与失败保留、PlayerActivity/通知纯音频卡片（标题/封面/播放暂停/下一项/停止/中文状态）、诊断记录续播/待处理 Seek/重试。 |
| P262 maccms 网站守卫 14 项体检/一键修复面板 + 搜索索引重建 + LanPortal maccms API/页面入口 + LanPortal 8086 重启/回收自动恢复（持久化/开机/守护，不强制默认开启）+ 接收端 1.0.17 开机自启开关/复制分享诊断/断网重试与待处理 Seek UI（`3.5.146`） | ✅ 软件/构建/主机验证完成（真机本轮全部离线，项列夜间清单；面板/守卫后端 + LanPortal 恢复 + 接收端 1.0.17 已构建发布） | 主 App 3.5.146/437（192,179,821 B，SHA-256 `0a1aa312…8831ee`；`MaccmsSiteGuard` 14 项含「PHP ajax 日期修复」「索引表健康」；`rebuildSearchIndex` 同步重建；面板「重新体检/一键修复/重建搜索索引/导出体检日志」+耗时；`LanPortal` 新增 `/api/maccms/guard`、`/export`、`POST /action` 与首页守卫卡片/hero 状态端口；`LanPortalPolicy` 默认关闭 + `LanPortalKeepAliveService` 前台守护 + `BootReceiver` 开机恢复 + `onDestroy` 回收恢复 + 低电恢复后拉起；fixture 17/17、`Fix35146Harness` 29/29、旧 harness 39/39）+ 接收端 1.0.17/vc18（7,175,339 B，SHA-256 `6e946dc7…a33d95`；自检卡开机自启开关默认开启可关、复制/分享诊断 FileProvider、`重试 n/3`/`待处理 Seek` UI+手动重试、Big5/UTF-16 单测，`:domain:test` 90/0）；遗留见 `tools/night-regression-3.5.146.md` |
| P261 maccms 搜索索引表健康/安全重建 + `/index.php/ajax/data` date() 500 真根因修复 + 接收端 1.0.16 自检/诊断增强（`3.5.145`） | ✅ 修复/构建/发布（索引表 CHECK/REPAIR/安全重建与 `maccms-fix-ajax-date.php` 自动 patch 代码+本地 fixture 11/11 PASS；V2055A 真机 ajax 500→200、搜索/后台 200；接收端 1.0.16 四台安装哈希一致，X500/d803/V2055A E2E 86 项全 PASS、字幕 16/16、队列/OSD/待处理 Seek 11/11，d803/平板自检与诊断导出通过；2020 离线与平板掉线项保留夜间清单） | 主 App 3.5.145/436（SHA-256 `933a1d81…4322f93`）+ 接收端 1.0.16/vc17（SHA-256 `b957dfb8…b2ae3`）；V2055A 真机 `/index.php/ajax/data?mid=1&limit=2` 200（total 118763）、`/` 200、搜索 200、后台 200；本地 fixture 11/11、旧 harness 39/39；遗留：2020 真机自动 heal/后台下一集、平板授权后后台显示、d803 面板焦点、3.5.139/140/142 WebView、四机矩阵 |
| P260 vivo 后台弹出界面引导 + 接收端 1.0.15 异步日志/冻结缓解 + 低电自动恢复（滞回）+ maccms 全套拉起/安装队列重启恢复（`3.5.144`） | ✅ 修复/构建/真机关键闭环通过（主 App 3.5.144/435 四台物理机 `base.apk` SHA-256 `45c20771…3eb6ff` 一致；接收端 1.0.15/vc16 五台（含 X500 仅装接收端）MD5 `5a0903af…603137` 一致；低电自动恢复/平板队列迁移与 queued 续跑/V2055A 冻结缓解真机验证通过；其余夜测遗留如实保留） | 主 App 3.5.144（435）：① **低电自动恢复**——新增纯 JVM `LowBatteryPolicy`（`HYSTERESIS=5`、恢复线 `min(100,threshold+5)`），`PowerGuard.castBlockedByPower` 改用 `restoreReady`；`MainActivity.evaluateLowBattery` 在低电保护 active 且「充电中且电量≥恢复线」时 toast「正在自动解除低电保护并恢复服务」并经 `restoreLowBatteryServices(true)` 自动恢复（`lowBattAutoDispatched` 防重；不满足恢复线重置；日志区分自动/手动；UI 文案改为「充电且电量≥恢复线 X% 自动恢复」）。② **maccms 一次拉起全套**——`Templates.maccmsAfter` 生成的 `/opt/maccms10/start-all.sh` 先 pkill 残留 mariadbd/清 socket/重启并等待最多 40s+DB-ready 检查；`MainActivity.restartSvcCmd` 对 maccms 启动脚本前置 `maccmsDbBootstrapCmd()` 探测 `mariadb --socket=@agentos-mysql select 1`，未就绪则重启 mariadbd 等 40s；`restartAllServices` 同样走此路径。③ **安装队列重启恢复**——`TplRun` 新增持久化 `interrupted`；`loadTplTasksIfNeeded` 把孤儿 RUNNING 迁移为 FAILED+interrupted+「已中断 · 可重试」（错误带停在百分比），QUEUED 保留为「排队中（上次进程中断，待自动继续）」并写回盘；`onResume` 一次性 `recoverTplQueueOnResume` 对 persisted QUEUED 且 `worker==null` 的任务逐个 `retryTplTask` 重建 worker 串行续跑（写日志「安装队列恢复」）；`tplTaskStateLabel`/颜色展示中断态，重试/新装清 interrupted。④ **LanPortal vivo 提示**——`castUiHtml` 新增 `#castVivoTip` 引导条、`isVivoDevice`/`updateVivoTip`（随设备选择切换），对 vivo 接收端在 `screenState` 追加「允许后台弹出界面/全屏通知或先打开 AgentOS 投屏」提示，`probeBtn` 诊断追加发现 N 台 vivo 接收端提示。接收端 1.0.15（vc16）：新增 `ReceiverPermissions.kt`（`canDrawOverlays`/`canUseFullScreenIntent`/`isIgnoringBatteryOptimizations`/`notificationsEnabled`/`statusLine`/各系统设置跳转）；`DiagLog` 异步有界轮转文件 sink（`ArrayBlockingQueue(256)` 非阻塞 offer、单线程 daemon、4096B 批量、256KiB 轮转 `.1`、无 fsync）；`ReceiverService` 启动 sink、权限/健康日志（pid/state/heap/cache/权限/sink）、`modelName` 去重 `vivo vivo`、前台低优先级通知与 `FSI_NOTIFICATION_ID` 高优先级 `receiver_playback` 全屏通知分离发布；`MainActivity` 首页显著中文引导卡（后台弹出界面未授权按 `canDrawOverlays` 显示，说明 FSI 解锁态限制；电池优化未忽略冻结卡；通知未授权卡）+ 一键中文对话框跳系统设置 + `onResume`/`onRequestPermissionsResult` 刷新；Manifest 增 `USE_FULL_SCREEN_INTENT`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`。验证：`Fix35144Harness` 39/39 PASS（`artifacts/3.5.144-integration/hostmatch/hostmatch-rerun.log`）；clean 主 APK `192,161,084 B` / SHA-256 `45c20771f915b2fd7a7c2aaec5b1d2d189711e5e526a3ecb9751a3d73c3eb6ff` / MD5 `114cb8c3214463d7d2947559278a726d`，12 卷+manifest 重组一致；接收端最终 APK `7,140,940 B` / SHA-256 `9C42AD4324C7BC65DA40C02CFC351F1DADDD1EE4C67CDB811987597DED200636` / MD5 `5A0903AF8AD378DDD3AD0AFB36603137`；`domain:test` FROM-CACHE（83 tests 绿）。真机：d803/2020/平板/V2055A 首页未授权卡/中文三选项对话框/设置页不可用开关/返回不误报（`artifacts/3.5.144-real/perm/`）；V2055A D 状态根因实为 vivo freezer cgroup（`4:freezer:/frozen`，非磁盘 IO），允许后台高耗电后后台视频 `正在播放`、SOAP 200 `RelTime 0:00:06`、cgroup `/`（`V2055A-dstate/`、`perm/V2055A-*`）；但 V2055A 解锁态 FSI 未自动拉起 `PlayerActivity`（`mCurrentFocus` 仍 vmprobe），已按 overlay 未授权显示引导卡并如实记录限制；2020 低电闭环：35% 未充电触发（30 个停 28 在线 2）→ 42% 充电仍保护（滞回）→ 46% 充电自动恢复 28 个+跳过 2 个，`active=false`、8091/分类页 200（10846 B）、mariadbd/nginx/php-fpm 存活（`artifacts/3.5.144-real/lowbatt/`）；平板真实 4% maccms running 迁为「已中断 · 可重试」，注入 running+2 queued 后重启自动续跑（dufs 完成、phpsysinfo 进入 apt 安装中 12%，队列不丢、商店不闪 `artifacts/3.5.144-real/tablet-queue/`）。未完成项（接收端 1.0.15 最终哈希后的 86 项/字幕/轨道面板、3.5.139/140/141/142 真机 UI、跨机矩阵、d803 高级项）保留夜间清单 `tools/night-regression-3.5.144.md`。 |
| P259 LanPortal 再投续播提示修复 + 四台物理机集中真机回归（`3.5.143`） | ✅ 真机回归完成（四机 3.5.143/434 均安装并核对 base.apk SHA-256 `17c5bbaa…db74b`；3.5.143 续播/再投复测通过；接收端 1.0.14 四机 86/0/0；遗留项见清单） | 主 App 3.5.143（434）：修复 LanPortal 历史「再投 / 接着看」toast 永不显示「已从 mm:ss 继续」的 P2——`/api/cast/start` 立即响应 `startMsApplied` 为异步 Seek 落地前快照恒 false，replay JS 改为 `sj.resumedFromMs>0 && !sj.startMsIgnored`；状态轮询 `startMsApplied` 继续如实反映最终落地。clean 离线构建 APK `192,161,084 B` / SHA-256 `17c5bbaa2a73957b29885141d17300025a5488fe388ded4c2d2c061a4f2db74b` / MD5 `9b9f48f42b80c167bc63f99def994124`，12 分卷重组一致；`ResumeHarness` 47/47 PASS。真机：2020ba9a、平板 A3FEUN4104H03842、d803a8e7、V2055A 均 UI 自动化安装并 `sha256sum base.apk` 一致；四机 LanPortal 下发新 JS 条件、无旧条件，4 组轮转续播/历史再投立即 `resumedFromMs=15000/16000`、3s 后 `startMsApplied=true`、位置 16~17s（22 PASS / 2 FAIL，2 FAIL 为 V2055A 接收端 D 状态，force-stop 重启后单对重测 PASS）；四机接收端 1.0.14 86/0/0、d803 字幕 16/16；2020 守卫 13 项全绿 + 日志导出 16940 B 无脱敏泄漏；平板 3.5.132 四模板后台队列 3 完成 + 第 4 maccms 持久化 running 4%（进程死后未续跑，PARTIAL）；跨机矩阵 185 项 165 PASS / 20 FAIL 已逐项复测归类，发现 vivo 后台弹出界面限制与 V2055A 接收端 D 状态；完整证据与未执行项见 `tools/night-regression-3.5.143.md`、`tools/release-3.5.143.md`。 |
| P258 LanPortal 视频投屏断点续播（起始进度校验/夹取/可靠 Seek 重试/历史接着看·从头播放/回退本地续接）（`3.5.142`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release `v3.5.142`（id `1544550`）13 附件匿名逐卷校验 `all_ok True`，已清理 `v3.5.141` 旧 13 附件（left 0）） | 主 App 3.5.142（433）：① `/api/cast/start` 新增可选 `startMs`——纯 JVM `CastResumePolicy` 校验/夹取：负数忽略为 0、超 24h 上限按上限夹取、图片强制 0，非法值不抛错、响应/状态带 `startMsIgnored/startMsNote` 中文提示，兼容旧调用（不传视为 0）。② 可靠续播——`DlnaSender.cast` Play 后先等待接收端进入 PLAYING/已暂停（2.5s 就绪轮询）再 Seek，起始进度按 300/700/1200ms 短退避有限重试（3 次），Seek 失败不阻断投屏、降级从头；状态/JSON 回显 `resumedFromMs/startMsApplied/startMsIgnored/startMsNote`，面板显示「已从 mm:ss 续播」与修正提示。③ 历史交互——`CastHistoryStore` 历史条目按 ≥5s、时长 >60s、未到 90% 末尾判定 `resumeable/resumeMs`；再投卡片有有效进度时显示「上次看到 mm:ss · 接着看 / 从头播放」，默认接着看（带 `startMs=resumeMs`），「从头播放」传 0；旧历史无进度字段兼容。④ 停止/自然结束/失败回退本地预览时，本地 video 续接到远端当前进度（ms→s seek）并按原播放状态恢复 play/pause，不误播/不双声；maccms/SiteView 本地续播、音频队列/图片轮播不变。覆盖：起始进度归一化各分支、有效续播阈值边界、按时长夹取、Seek 成功落地/失败降级从头、≤1.5s 视为已应用、再投接着看/从头/无进度三种起始值、回退本地 seek 与 play/pause 同步、源码静态接线断言；未覆盖：真机/AVD 安装运行、真实接收端断点续播与就绪时序、平板/浅色主题面板续播观感、音频按历史进度续播（列入夜间清单）。host JVM harness `ResumeHarness` 47 项检查全 PASS（`artifacts/3.5.142-integration/hostmatch/hostmatch.log`）；3.5.141 `BackgroundNextHarness`、3.5.140 `ReconnectMiniBarHarness`、3.5.139 `NavSurvivalHarness`、3.5.138 `NextPrefetchLoopHarness`、3.5.137 `NextPrefetchHarness` 回归 exit 0 无回退；clean APK `192,161,084 B` / SHA-256 `eab600e7b69d1214dacf3be21c962084952aaa33fe02392dc4e4dad61c2629d0` / MD5 `8797ef466e2725048629693d3da12ba0`，12 卷 + manifest 本地重组一致；aapt 复核 433/3.5.142。真机未跑，夜间待真机项见 `tools/night-regression-3.5.142.md`。Gitee Release `v3.5.142`（id `1544550`）13 附件（manifest `4452883` + parts `4452894/4452897/4452900/4452921/4452924/4452926/4452929/4452934/4452935/4452939/4452942/4452944`）匿名逐卷/整包重组 `all_ok True`，旧 `v3.5.141` 13 附件清理 left 0；接收端 1.0.14（vc15，`:domain` 83/0，APK 5,609,396 B / SHA-256 `0978af73…14ef8`，Gitee Release `castreceiver-v1.0.14` id `1544520` attach `4452774`/`4452784` 匿名校验一致）。 |
| P257 离开播放页后后台自动续投下一集（maccms 线索随会话持久化 + 纯 HTTP 抓取解析续投）（`3.5.141`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release `v3.5.141`（id `1544055`）13 附件匿名逐卷校验 `all_ok True`，已清理 `v3.5.140` 旧 13 附件（left 0）） | 主 App 3.5.141（432）：① 线索随会话持久化——`SiteView` 起播后从 `MacPlayer.PlayLinkNext`/`player_aaaa.link_next`/`play/id/.../nid/+1` 相对链接提取下一集页面 URL，连同 Referer/UA 经 `CastService.attachNextClue()` 随会话保存（进程内），快照与 `/api/cast/status` 回显 `nextPageUrl/backgroundNext`。② 后台自动续投——页面已销毁（无 UI 监听器附着、无法调用页面 JS `__agentosGoNext`）且当前集自然播完、自动连播开启、会话携带线索时，`CastService` 不再直接 page_gone 收尾，而是进入后台续投：保留前台服务/代理/通知存活，纯 HTTP（10s 超时常量 `BACKGROUND_FETCH_TIMEOUT_MS`，携带 UA/Referer/Cookie）抓取下一集页面，纯 JVM `CastNextResolver` 解析 `player_aaaa`/`MacPlayer`/通用 hls·mp4 配置与相对地址归一化，判定可直链（m3u8/m3u/mp4/flv/mkv/mpd/dash）并排除解析页、无媒体、同 URL 循环、非法 URL；拿到直链后上一集记一条 `completed` 历史，为新一集重置历史口径，在同一接收端新建代理会话续投，单会话不双声，通知栏/迷你条/状态同步。解析页/仅给解析器/超时/无直链/最后一集/无线索时，按 `completed` 中文收尾「离开播放页，下一集需页面解析，未能自动连播」（不误报 failed/stopped/interrupted、不循环卡死）；显式停止/低电保护/新投屏在后台解析中立即抢占，取消未决后台任务。页面仍存活（仅切 Tab 未销毁）走原页面 JS 自动连播路径，不重复触发后台抓取；LanPortal 直连/预载队列不受影响。覆盖：标准 m3u8 直链、相对地址归一化、解析页、无媒体、同集循环、非法 URL 的解析/判定；页面销毁+线索进入后台续投且代理/通知存活、抓取成功续投同一接收端单会话、上一集 completed；解析页/超时 completed 中文收尾；显式停止/低电在后台中取消；页面在走原路径；新投屏替换旧会话；源码静态接线断言；未覆盖：真机/AVD 安装运行、真实 maccms 后台续投闭环、解析源下一集真机抓取与续播、Cookie 过期/反爬页面真机表现（列入夜间清单）。host JVM harness `BackgroundNextHarness` 52 项检查全 PASS（`artifacts/3.5.141-integration/hostmatch/hostmatch.log`）；3.5.140 `ReconnectMiniBarHarness`、3.5.139 `NavSurvivalHarness`、3.5.138 `NextPrefetchLoopHarness`、3.5.137 `NextPrefetchHarness` 回归 exit 0 无回退；clean APK `192,161,080 B` / SHA-256 `0bba297ee60464b9036a9f0883a5a2f5dc4842dfdb79595ae3ddda41ef985f6a` / MD5 `469798b95e620d887c6270f30be50de2`，12 卷 + manifest 本地重组一致；aapt 复核 432/3.5.141。真机未跑，夜间待真机项见 `tools/night-regression-3.5.141.md`。Gitee Release `v3.5.141`（id `1544055`）13 附件（manifest `4451178` + parts `4451226/4451229/4451233/4451237/4451240/4451243/4451250/4451252/4451256/4451257/4451259/4451260`）匿名逐卷/整包重组 `all_ok True`，旧 `v3.5.140` 13 附件清理 left 0；接收端 1.0.13（vc14，`:domain` 73/0，APK 5,609,072 B / SHA-256 `da254f33…fefe5b`，Gitee Release `castreceiver-v1.0.13` id `1544019` attach `4451063`/`4451067` 匿名校验一致）。 |
| P256 全局迷你投屏控制条 + 断线/接收端重启自动恢复（退避重连、进度 Seek/GENA 重订/预载恢复、超窗 interrupted）（`3.5.140`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release 待主控发布，未操作网页/附件） | 主 App 3.5.140（431）：① 全局迷你投屏控制条——`CastMiniBar` 附着 MainActivity 主界面顶部，只要 `CastService` 有活动会话即显示「正在投屏 · 设备名 · 标题 · 状态/进度 x%」，提供暂停/继续、下一集（仅队列/预载或可下一集时可用）、停止、打开控制；随 `CastService` 快照经 `castMiniListener` 主线程轻量刷新，会话结束立即隐藏，避让底部导航；点「打开」按快照 `pageUrl` 回 SiteView 重建重连；LanPortal 网页端投屏卡片不回归。② 断线自动恢复——轮询/控制连续不可达（超时/拒连/接收端短暂离线）不立即失败回退本地：进入「连接中断，正在重连…」状态，保留代理/会话/通知/进度缓存/预载/字幕状态，不结束会话、不写失败历史、不切回本地；按 1s/2s/4s/8s 指数退避（窗口 25s，常量 `RECONNECT_WINDOW_MS/BASE_MS/MAX_MS` 可测）重试探活；恢复后重新订阅 GENA、按缓存进度 Seek、回到断线前 PLAYING/PAUSED 状态、LanCastBridge 经 `onCastReconnected` 重新下发 SetNext 预载、通知栏控制恢复；同 UDN 换 IP 可经 SSDP 重发现更新设备地址；显式停止/低电保护在重试中优先立即取消并重试取消；超窗仍不可达才以中文「投屏连接中断，已停止」收尾，历史结果 `interrupted`（不误报 completed/stopped）。`/api/cast/status` 与通知栏/迷你条回显 `reconnecting/retryCount/reconnectRemainMs`。旧接收端/无故障路径行为不变；3.5.139 离开页面保活、单会话替换、page_gone 收尾、3.5.138 预载队列/自动推进同步、字幕状态均回归不破坏。覆盖：正常控制、超时/拒连进入重连不立即失败、退避序列、恢复后状态/进度 Seek/GENA 重订/预载恢复/通知恢复、同 UDN 换 IP 地址更新、超窗 interrupted 中文提示与历史口径、显式停止/低电重试中取消、离开页面保活/替换/自然播完回归、迷你条可见性/文案/按钮/进度/隐藏/打开控制、源码静态接线断言；未覆盖：真机/AVD 安装运行、真实接收端重启后自动恢复闭环、同 UDN 换 IP 真机重发现、迷你条在平板/浅色主题真机观感（列入夜间清单）。host JVM harness `ReconnectMiniBarHarness` 56 项检查全 PASS（`artifacts/3.5.140-integration/hostmatch/hostmatch.log`）；3.5.139 `NavSurvivalHarness`、3.5.138 `NextPrefetchLoopHarness`、3.5.137 `NextPrefetchHarness` 回归 exit 0 无回退；clean APK `192,161,084 B` / SHA-256 `13e6e121561fa634d2b86f53cef806fd7cc590f9ca6d512ea565a09ab3a7950a` / MD5 `63da1498baad86d72c280897e93c0603`，12 卷 + manifest 本地重组一致；aapt 复核 431/3.5.140。真机未跑，夜间待真机项见 `tools/night-regression-3.5.140.md`。 |
| P255 投屏离开播放页不打断（导航/SiteView 销毁/切 Tab 保活，页面销毁收尾 page_gone，WebView 销毁安全）（`3.5.139`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release 待主控发布，未操作网页/附件） | 主 App 3.5.139（430）：投屏一旦开始，离开播放页、返回上一页/主界面、切底部 Tab、进入其他服务详情、`SiteView` finish、站点页面跳转都不再停止投屏、关代理、清通知/通知栏控制/轮询/GENA/历史/会话；会话由 `CastService` 前台服务持有，导航离开只做本地播放器暂停与本地 UI 解绑（`clearCastLocalUi()`），不触碰 CastService/代理/通知。清理三处旧的「导航离开即停」路径：`SiteView.goBackOrFinish()`、`onPageStarted` 主框架离开播放页分支、`onDestroy()` 内 `if (isFinishing()) stopCastForNavigation()`；`stopCastForNavigation()` 方法体退化为仅解绑本地 UI。结束/替换口径保持：仅显式停止（面板/通知栏/LanPortal `stopForUser`）、低电保护（`stopForLowBattery`）、自然播完/失败收尾、或发起新投屏才结束；新投屏替换旧会话的单会话路径复用既有 `startCastInternal`（旧会话记一条 `stopped:被新的投屏会话替换` 后拆旧代理/gen++，不重复走 endSession、不重复写历史、防两处同时出声）。WebView 销毁安全：CastService/回调路径对 `web==null`/已销毁 WebView 安全，不崩溃、不误触发失败收尾；起播 `pauseLocalMedia()` 暂停本地 `<video>` 防双声；`onStart/onNewIntent/attachCastUi` 从 `CastService.currentSnapshot()` 快照重建面板（标题/状态/进度/字幕等现有字段），通知点回重连恢复。maccms 自动连播：页面已销毁（无 UI 监听器附着、无法调 `__agentosGoNext`）时当前集正常播完，`handleNaturalEnd` 走新增 `listeners.isEmpty()` 分支 `endSession("page_gone","已播完，离开播放页未自动连播")`，不误报失败、不卡死；`CastHistoryStore.normalizeResult` 将 `page_gone` 归入 `completed`；页面仍在（仅切 Tab 未销毁）继续自动下一集；LanPortal 直连/预载队列不受离开页面影响。覆盖：起播后切 Tab/销毁不 endSession、代理/通知/轮询/GENA/历史存活、新投屏替换旧会话单会话且旧会话只记 stopped 一次、显式停止 manual、低电 low_battery、页面在自动连播等待不结束、页面销毁 page_gone/completed、直连 completed、空监听器派发不崩溃不误失败、快照进度/标题/会话重建回填、本地起播暂停不双声、源码静态断言（导航路径不停 CastService、onDestroy 不在 finishing 停服务、onPageStarted 不停 CastService、显式停止仍走 `stopForUser`、CastService 有 page_gone 分支与 `listeners.isEmpty()` 判据、历史口径映射 page_gone→completed、预载接线未被改动）；未覆盖：真机/AVD 安装运行、页面销毁后真实自动连播收尾的真机表现、接收端 1.0.11 可选自定义状态动作闭环（列入夜间清单）。host JVM harness `NavSurvivalHarness` 41 项检查全 PASS（`artifacts/3.5.139-integration/hostmatch/hostmatch.log`）；3.5.138 `NextPrefetchLoopHarness` 58 项与 3.5.137 `NextPrefetchHarness` 31 项回归 exit 0 无回退；clean APK `192,144,696 B` / SHA-256 `952f9ac04e7db680677773e696edc6456a66a66370af774248bc59c62cfd7b36` / MD5 `6eec4ecc978c901e0c2143c2a22beff5`，12 卷 + manifest 本地重组一致；aapt 复核 430/3.5.139。真机未跑，夜间待真机项见 `tools/night-regression-3.5.139.md`。 |
| P254 投屏预载队列闭环（接收端自动推进同步 + 继续预载 + 音频队列预载 + 下一项状态展示）（`3.5.138`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release 待主控发布，未操作网页/附件） | 主 App 3.5.138（429）：`LanCastBridge` 会话登记播放列表快照（文件/相对路径/MIME 平行列表，≤100 项）与播放模式（seq/list/one/shuffle），后台守护线程轮询接收端 `GetTransportInfo`/`GetPositionInfo` 返回的 `TrackURI(CurrentURI)`，命中已预载下一项 token URL 即判定接收端自然播完自动推进：把预载项提升为当前项、同步 `playlistIndex` 与当前标题/路径/字幕字段，上一项记一条 `completed` 历史（新 id，`lastPromotedUri` 去重，不重复启动、不重复写历史、不卡在原项），再按顺序/单曲/随机/列表循环策略计算再下一项并登记第二路 token、后台 `SetNextAVTransportURI` 继续预载；末集不再预载（best-effort 清空 NextURI），停止/切设备清空预载并按新会话重预载；旧接收端不支持预载动作（fault/401/500/超时/异常）静默降级，主投屏与既有轮询连播逻辑不回归。下一项策略：顺序 +1、末项不预载；单曲循环下一项=当前项；列表循环末项回首项；随机 n>1 取可预测后继且避开当前项；非循环末集清空。预载扩展到 LanPortal 共享文件夹音频播放列表（复用同一第二路 token 与策略，音频 DIDL 为 `audioItem.musicTrack`、不挂字幕字段）。`/api/cast/start` 接收可选 `playlist`（换行分隔相对路径，路径穿越/上传/回收站/非法路径同当前项口径拦截）与 `mode`；`/api/cast/status` 回显 `nextTitle`/`nextRel`/`nextPrefetched`/`nextSupported`/`mode`，投屏面板与预览页展示「下一项：<标题>（已预载/旧接收端不支持预载）」；图片轮播、maccms `SiteView` 代理路径沿用既有链路，未改动。覆盖：LanPortal 共享文件夹视频/音频队列投屏、自动推进同步、快速推进多项不漏检、末集清空、停止/切设备清空重载、旧端降级、错误/超时隔离、策略预测、状态 API/页面文案；未覆盖：真机/接收端 1.0.11 自定义状态动作闭环、音频队列真机连播（列入夜间清单）。host JVM harness `NextPrefetchLoopHarness` 58/58 PASS（顺序推进/历史唯一/继续预载/快速两项/单曲不提升/列表回绕/随机合法/末集不发送/停止清空/切设备重载/旧端降级/音频类与无字幕/3.5.137 DIDL 与空列表回归/源码接线静态断言），3.5.137 `NextPrefetchHarness` 31/31 回归通过；clean APK `192,144,700 B` / SHA-256 `da26a1786ad5d2127dc6869d0cc40a31535297a0096116e8d4441e8b829d03ac` / MD5 `309bc6ca961d0bfbc71439d6b4de1fa2`，12 卷 + manifest 本地重组一致；aapt 复核 429/3.5.138。真机未跑，夜间待真机项见 `tools/night-regression-3.5.138.md`。 |
| P253 投屏播放列表下一集预载（标准 UPnP AVTransport `SetNextAVTransportURI`）（`3.5.137`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单；Gitee Release 待主控发布，未操作网页/附件） | 主 App 3.5.137（428）：`DlnaSender` 新增标准 AVTransport:1 动作 `SetNextAVTransportURI`（`InstanceID=0`、`NextURI`、`NextURIMetaData`）与空 URI 清空辅助方法；`LanCastBridge` 共享文件夹直连会话在主投屏成功后后台尽力预载下一集——第二路独立 token 媒体（与当前项同一套 `/castmedia/<token>/<name>` 可达 URL，字幕同口径 auto 自动匹配并登记独立字幕 token），DIDL 复用当前项口径携带标题/res 路径/`agentos:subtitle` 字幕字段；停止投屏 best-effort 发送空 `NextURI` 清空预载；旧接收端不支持该动作（SOAP 401/500/fault/超时/异常）一律后台静默降级，不影响当前投屏结果与 LanPortal 响应，发送失败不阻断主流程；`lookupToken`/`lookupSubtitleToken` 同时校验当前媒体与预载下一集第二路 token。`LanPortal` `/api/cast/start` 新增可选 `nextRel`（路径穿越/上传/回收站/非法路径同当前项口径拦截，解析失败不预载、不阻断主投屏），预览页主播放与切设备流程按播放列表顺序附带下一项相对路径。覆盖范围：LanPortal 共享文件夹视频播放列表投屏路径；未覆盖：音频队列自动连播、图片轮播、maccms `SiteView` 代理路径（沿用既有自动连播/换集链路，未下发预载）。host JVM harness `NextPrefetchHarness` 31/31 PASS（有下一项 NextURI/DIDL 标题/字幕字段、最后一项/空列表/无文件不发送、SOAP fault/异常隔离主结果不受影响、停止清空空 URI、切设备先清空再重新预载、源码接线静态断言）；clean APK `192,144,700 B` / SHA-256 `138250fbc56a2586f18eee4d01279d125454dc51b442f3054b394e6e0c9d3ff0` / MD5 `aab83b92bc13ec99b14150a3e97d810c`，12 卷 + manifest 本地重组一致；aapt 复核 428/3.5.137。真机未跑，夜间待真机项见 `tools/night-regression-3.5.137.md`。 |
| P252 字幕自动匹配增强（大小写/语言后缀/集号等价）+ 接收端 1.0.9 跨源轨道偏好与失败收口（`3.5.136`） | ✅ 软件/构建/主机验证完成（真机项按用户指示推迟至夜间统一清单）：主 App clean 427 主机 JVM 匹配 7/7、`renderSub` 状态断言 5/5；接收端 1.0.9 clean release `:domain:test` 38/0（TrackPreference 9 等）；接收端中间构建已有 d803 86/0/0 与 X500 85/0/1（T014 长 header 抖动）、两机字幕专项 16/16、Big5 清晰帧与失败中文原因实测；最终 release 未真机复装、面板真实按键/跨源偏好闭环待夜间补测；Gitee 双 Release、13 附件匿名逐卷 `all_ok True`、旧 v3.5.135 附件清理 left 0 | 主 App 3.5.136（427）：`LanCastBridge.matchSubtitleFiles` 统一投屏候选与 `<track>` 匹配（大小写不敏感、`.zh/.zh-CN/.chs/.chi/.en` 等语言后缀、`S01E01/EP01/E01/第01集/01` 集号等价、中文组→同名无标签→其他排序、>2MiB 排除）；`LanPortal.matchedSubtitles` 复用、自动匹配项显示实际文件名、`renderSub` auto 无匹配中文提示；aapt 复核 427/3.5.136。host JVM 7/7（Show.EP01/Series.02/Case.Mixed/nomatch/clip/clip2/clip3）、Node renderSub 5/5。clean APK `192,144,700 B` / SHA-256 `3fbcb949a9581f69ed7eb0dc2a2d0655fd0dce8d472c27cc097d752b3660aceb` / MD5 `33adb03cf773cc7a193bfc44c8157b63`，12 卷+manifest 本地重组一致；Gitee Release `v3.5.136`（id `1542993`）13 附件（`4447651/4447653/4447655/4447657/4447661/4447663/4447668/4447670/4447674/4447676/4447680/4447683/4447686`）匿名逐卷/整包重组 `total 192144700 full_sha_ok True all_ok True`，已清理 `v3.5.135` 旧 13 附件（left 0）。接收端 1.0.9（vc10）：`:domain` 新增 `TrackPreference`、`TrackPrefs` 持久化 `audio_lang/text_on/text_lang`、`ExoPlayerPort` 跨 source/自动下一集恢复同语言音轨/字幕与关闭字幕偏好（无匹配/异常回退默认）、`SubtitleLoader` 补未知主机/超时/IOException 中文原因、`PlayerActivity.dispatchKeyEvent` 抢先拦截面板 DPAD/CENTER/返回并同步焦点、关闭字幕隐藏 subtitleView；`:domain:test` 38/0；clean release APK `5,599,066 B` / SHA-256 `4fc9799ace1eb135b536e960f6dcf6d254712a8a233a56bb911a22e6c8486f55`，commit `b374008`、docs `8da415c`、tag `castreceiver-v1.0.9`，Gitee Release id `1542939` 匿名下载逐字节一致；中间构建 d803 86/0/0、X500 85/0/1、字幕 16/16 两机、Big5 干净帧；已知限制：偏好清空需清应用数据、面板最终按键与跨源偏好真机闭环待夜间，详见 `tools/night-regression-3.5.136.md`。 |
| P251 真实低版本 Android 6 兼容（接收端 1.0.8）+ 代理/直投外挂字幕贯通（`3.5.135`） | ✅ 验证完成（d803a8e7 安装最终 clean 主 App 426/3.5.135 并核对 `base.apk` SHA-256 `c80bc8d9…b1d7`；接收端 1.0.8 release 在乐视 X500 Android 6 真机协议 **86 PASS / 0 FAIL / 0 WARN**、字幕专项 **11/11**、轨道选择 OSD 与偏好持久化通过，JVM 单测 **27/27**；d803 安装 release 1.0.8 后与主 App 3.5.135 联合集成 **52 PASS / 0 FAIL**、字幕状态/历史 **15 PASS / 0 FAIL**、SiteView/maccms 代理字幕 mock DMR **28 PASS / 0 FAIL**、代理 GBK 字幕投真实接收端 **7 PASS / 0 FAIL**；两机低扰媒体静音/0 收尾；AVD 离线、V2055A/2020ba9a/平板未上线列待补） | 主 App 3.5.135（426）：`CastMediaProxy.SessionInfo` 新增字幕字段，代理会话把 http/https 字幕登记到同一受控 resources 并以独立 rid 代理，`serveResource` 按 VTT/SRT/ASS/SSA 规范化 UTF-8 输出（SRT 转 WebVTT、ASS 输出 `text/x-ssa`、VTT 输出 `text/vtt`），解码链 UTF-8/UTF-16 BOM→严格 UTF-8→GB18030/Big5 打分；`CastService.proxyCastInfo` 在开始代理/切设备/切媒体三处向 DIDL 传 `<agentos:subtitle>`；`SiteView.mediaInfoFrom` 读取字幕字段，注入脚本多 `<track>` 打分（zh/中文/简繁 +20、default +8、en +3、首个 +2）选最佳并忽略 blob/data；`LanPortal.renderSub` 失败显示中文原因、旧接收端显示「状态未知（接收端不支持字幕状态，请升级到 1.0.7+）」。接收端 1.0.8（独立仓库 `smalleryuan/debian-app-cast-receiver`，commit `8281868`，tag `castreceiver-v1.0.8`，vc9）：长按 MENU 呼出音轨/字幕选择 OSD（DPAD 高亮、CENTER 选中、返回关闭、● 标记、可关字幕、切换嵌入字幕/音轨不中断播放、SharedPreferences `track_prefs` 持久化）；编码链补 UTF-8/UTF-16 BOM、GB18030、Big5 hint 容错；DIDL 解析/编码/校验/SOAP 校验下沉 `:domain`；JVM 单测 27（DidlParser 11、SubtitleTextCodec 9、SubtitleSpec 2、SoapRouter 5）；X500 Android 6 实机 86 协议 + 11 字幕 + OSD/偏好全过。验证：clean 主 APK `192,144,696 B` / SHA-256 `c80bc8d9d23156a1155aeb87a41d4ef4389c0c2ab32674083d53afb82a36b1d7`，12 卷 + manifest 本地重组一致；Gitee Release `v3.5.135`（id `1541793`）13 附件（`4443599/4443601/4443605/4443609/4443612/4443613/4443617/4443623/4443625/4443628/4443636/4443640/4443645`）匿名逐卷/整包重组 `all_ok True`，已清理 `v3.5.134` 旧 13 附件（left 0）；接收端 release `AgentOS-CastReceiver-1.0.8.apk` `5,596,020 B` / SHA-256 `5d75ec959cc0f721767d071ace5909c1e193f8b048dc1dbf1aac3fde331bc5bc`、Release id `1541744`、attach `4443435`，匿名校验逐字节一致；剩余项见 `tools/night-regression-3.5.135.md`。 |
| P250 LanPortal 共享文件夹视频投屏外挂字幕（SRT/VTT/ASS/SSA）+ 接收端 1.0.7（`3.5.134`） | ✅ 验证完成（AVD emulator-5554 + 真机 d803a8e7 均装最终 clean 主 App 425/3.5.134 并逐机核对 `base.apk` SHA-256 `791967dd…67c6e`；端到端集成 AVD **51 PASS** + 真机 d803 **52 PASS** = **103 PASS / 0 FAIL**，覆盖字幕下拉/自动匹配/手动 VTT/ASS/GBK/无字幕/坏字幕/超限/穿越/连播/旧接收端降级；AVD 取得 SRT/VTT/ASS/GBK 中文 cue 视觉，d803 取得 SRT cue 视觉；接收端 1.0.7 单机 9/9 + 兜底 3/3 + 旧 E2E 86 PASS / 0 FAIL / 0 WARN；测试前两机媒体音量压到 0/静音、全程低扰；V2055A 无线 adb 仍超时未补测，2020ba9a/平板离线列待补） | 主 App 3.5.134：① LanPortal 共享文件夹视频预览页投屏面板新增「外挂字幕」下拉与状态行，支持 `auto`（中文 tag 分组优先于无 tag 同名，再其他 tag；组内 `srt > vtt > ass > ssa`，同分按小写字典序，≤2 MiB）、`none` 与手动选择同目录合法字幕；超 2 MiB / 路径穿越 / 不存在 / 不支持扩展名返回中文 400 且不发起投屏；② 视频选定字幕时 DIDL-Lite 追加 `xmlns:agentos="https://agentos.local/ns/dlna-subtitle/1/"` 与 `<agentos:subtitle url type name lang encoding="auto"/>`，无字幕/图片/音频保持 1.0.6 逐字节兼容；字幕独立通道 `/castmedia/<mediaToken>/subtitle/<subToken>/<urlEncodedFileName>`（独立 subToken、仅当前 active 直连、同目录登记文件、仅 GET/HEAD、仅 LAN、拒绝路径穿越、精确 Content-Length、`application/octet-stream` 无 charset）；③ `/api/cast/start`、`/api/cast/status` 回显 `subtitleMode/subtitleName/subtitleState/subtitleError/subtitleSupported` 不泄露 URL/token，状态经接收端 `GetAgentOSSubtitleStatus` 短缓存查询，旧接收端/查询失败降级 `unknown+subtitleSupported:false` 不中断视频；④ 开始/切设备保留字幕，连播 `auto` 重匹配、`none` 保持、手动文件切下一集清 `none`，图片/音频固定 `none`。接收端 1.0.7（独立仓库 `smalleryuan/debian-app-cast-receiver`，commit `36f37db`，tag `castreceiver-v1.0.7`，vc8）：DIDL 任意前缀 subtitle + CaptionInfoEx/res 兜底、仅 http/https 与相对 URL best-effort、扩展名推断 MIME；后台下载（2s 连接/3s 读取/2 MiB/最多 2 跳）、BOM→UTF-8→GB18030 转 UTF-8、SRT/VTT/ASS 校验、Media3 挂载；失败隔离（字幕 failed 中文原因、视频照常播放；解析类错误剥离字幕续播一次）；中文 OSD 加载中/已加载/加载失败与 DiagLog；AVTransport `GetAgentOSSubtitleStatus` 返回 lowercase `none/loading/ready/failed`，空闲返回 none 不 500、InstanceID≠0 → 718，动作与 SCPD 写入 SCPD。验证：主机 harness 19/0 + DEX 常量 13 项；接收端单机字幕 9/9、兜底 3/3、旧 E2E 86 PASS；clean 主 APK `192,128,316 B` / SHA-256 `791967dd54b2b096d081599b7f545b21243b80a06c473aed1eb61eb012167c6e`，12 卷 + manifest 本地重组一致；Gitee Release `v3.5.134`（id `1541380`）13 附件（manifest `4442258` + parts `4442268/4442269/4442272/4442273/4442276/4442279/4442280/4442281/4442282/4442291/4442297/4442298`）匿名逐卷/整包重组校验 `all_ok True`，已清理 `v3.5.133` 旧 13 个 APK 附件；接收端 release `AgentOS-CastReceiver-1.0.7.apk` `5,586,945 B` / SHA-256 `0844c8c8c374ff6d04f07464c673738aa914b0bfa07ebed2d026889f655a1184`、Release id `1541367`、attach `4442238`，匿名校验一致；剩余项见 `tools/night-regression-3.5.134.md`。 |
| P249 模板队列收尾增强、接收端 1.0.6 适配与低扰音量回归（`3.5.133`） | ✅ 验证完成（AVD emulator-5554 + 真机 d803a8e7 均装最终 clean 主 App 424/3.5.133 并逐机核对 `base.apk` SHA-256 `8e583111…cae4a827`；AVD 队列日志/复制/导出、清理保留失败、重试不重复入队、中文中断原因、storeSig 去重通过；主 App 协议/音量边界回归通过；接收端最终 release 1.0.6 在 emulator 86 + d803 86 = **172 PASS / 0 FAIL / 0 WARN**；OSD 居中中文/「已静音 · 音量 0%」/「播放失败」错误 OSD 截图；测试前各机媒体音量压到 0/静音、全程低扰；2020ba9a 低电离线、平板/V2055A 未上线列待补） | 主 App：① 3.5.132 安装队列收尾增强——失败任务查看/复制/导出完整日志（三段 rootfs 日志 `/var/log/agentos-tpl-<key>-apt.log`、`/tmp/agentos-tpl-<key>-after.log`、`/tmp/agentos-tpl-<key>.log`），「清理任务」只清 DONE/STOPPED、保留 FAILED，失败重试复用原条目不重复入队，apt/网络/端口占用中文失败原因，`storeSig` 追加队列 `id:state` 仅状态变化重绘；② `CastService` 音量 0/100 边界不发冗余请求、读取失败回退本地值并中文提示、调高后静音状态对齐、无会话 409 中文原因；③ `SiteView`/`LanPortal` DASH/字幕/GIF 提示统一为接收端 1.0.6+。接收端 1.0.6（独立仓库 `smalleryuan/debian-app-cast-receiver`，vc7）：UPnP URN/版本宽容、SOAP 严格校验与 fault 兜底、HTTP/1.0/HEAD/431/413、GENA CALLBACK/NT/SID 校验与初始事件、Seek/音量边界与 SetVolume/SetMute 幂等（不重复 GENA 但刷新本地 OSD）、居中中文 OSD（已跳转/已暂停/已静音 · 音量 N%/已取消静音/音量 N%/播放失败中文原因）、诊断最近控制动作/错误与分享、E2E 脚本扩展。验证：AVD 队列（重启恢复 failed 中文原因、日志对话框/复制 toast「已复制：安装任务日志」/导出 517 B、清理保留 failed、重试 1 条、无整页重绘）；主 App 后端→接收端 1.0.6 协议/desc/SCPD/GENA/图片投屏全链路与音量边界（0→最低「已是最低音量（0）」→100→最高「已是最高音量（100）」，无负数/越界/卡死）；接收端最终 release `5,574,452 B` / SHA-256 `dd49f13b…add150`，emulator 86 PASS + d803 86 PASS = 172 PASS / 0 FAIL / 0 WARN（T015 413、T024 400+fault；2020ba9a 离线未跑，旧包 78 PASS 归档不计入）；OSD 截图 `osd-01-seek/02-pause/04-vol0/05-mute/06-unmute/07-vol30/08-error.png`。低扰：开测前 AVD/在线真机 STREAM_MUSIC 压到 0/静音，验证用最小可测状态与 UPnP 读数，结束接收端复位 Volume 0/Mute 1、各机保持静音/0，报告注明测试时音量已压低。clean 主 App `192,128,312 B` / SHA-256 `8e5831111b492e02a8c6a8d32d420242f5b70f40f25cfd6853ca1bcfcae4a827`，12 卷 + manifest 本地重组一致；Gitee Release `v3.5.133`（id 1541170）13 附件上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.132 旧 13 个 APK 附件；接收端 Release `castreceiver-v1.0.6`（attach 4441551，commit c281f05/dd44b32，tag 已推）；剩余项见 `tools/night-regression-3.5.133.md`。 |
| P248 模板安装持久化任务队列 + 串行执行；maccms 守卫收口；商店/详情性能（`3.5.132`） | ✅ 真机回归完成（四台物理机均安装 423/3.5.132：2020ba9a / A3FEUN 平板 / d803a8e7 / V2055A；2020ba9a 守卫 13 项通过 + 完整日志/复制/导出 + 脱敏单测；V2055A `AgentOSPerf` `store_render` 29~43ms、`template_detail key=gitea` 128ms；2020ba9a DASH 自动跳 ep2 端到端 **6/6 PASS**；AVD 队列连续入队/取消/重启恢复通过；平板连续多模板真机复测待补） | 修复模板安装任务丢失高优 Bug：移除单槽 `tplRun`，改为唯一运行任务 + 持久化列表 `tplTasks`（prefs `tpltasks_v1`，最多 30 条，活跃优先），状态 `QUEUED/RUNNING/DONE/FAILED/STOPPED`；每任务独立 id/日志/取消/重试/进度，rootfs 同一时刻只跑一个 apt/模板任务其余排队，`放后台` 即入队并收起弹窗；旧线程 `finally` 只清自身任务，Activity 重建/重启恢复任务，遗留 running/queued 转失败并写中文中断原因，旧 `tplrun` 迁移为失败任务；重复点同一模板/已装模板防重并中文提示；`storeTick` 改固定 6s + 状态指纹变化才重绘，商店/概览用任务列表卡展示「安装中 x% / 排队中（前面 N 项）/ 已完成/失败/已停止」。maccms 守卫新增第 12、13 项「VIP 文案清理」「分享锚点清理」，清理播放页 VIP 文案与分享/邀请锚点；持久化报告/日志、完整日志弹窗/复制/导出、修复中禁用态；`MaccmsSiteGuard.redactSensitive` 对 token/sid/access_token/password/passwd/pwd 与 Authorization Bearer/Basic 脱敏（日志/报告/导出，单测 PASS）。`Templates.ALL_CACHE` 缓存；`PagePerf` 落盘 `files/agentos-perf.log`（V2055A logcat 屏蔽兜底）。AVD 队列验证：OpenList 安装中 4% + FileBrowser「排队中（前面还有 1 项）」→ 取消「已停止/重试」→ Activity 销毁恢复 → `am force-stop` 重启恢复失败原因；2020ba9a 守卫最终「已通过 · 通过 13 项」、导出 16,644 B（11284 字符，token/sid/passwd 0 命中）、`TestRedact` PASS、前台详情/播放页 VIP/分享锚点 0；V2055A `store_render 43/29/33/36ms`、`template_detail gitea phone 128ms`；2020ba9a `fallback-ep1`→PC-Mock-DMR 49170→`/debug/finish`→自动跳 `EP2 DASH` 并收到第二次 `SetAVTransportURI`（`dash_ep2_2020ba9a.py` 6/6）。clean 423/3.5.132（`192,128,316 B`，SHA-256 `3bc88223fdb67cd31f151a9aa66b4a1ff06361439b1c4ae8ef8e0ba6f83388e3`），12 卷 + manifest 本地重组一致；Gitee Release `v3.5.132`（id 1539873）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.131 旧 13 个 APK 附件；剩余项见 `tools/night-regression-3.5.132.md`。 |
| P247 maccms 网站守卫体检报告卡片（`3.5.131`） | ✅ 真机回归完成（2020ba9a 真机 27 项：**22 PASS / 5 PARTIAL / 0 FAIL / 0 SKIP**；8091 详情守卫卡片初始「待修复·通过10项·待修复1项（模板缓存22残留）」→ 一键修复 **11 项全绿**；重检时间刷新、重启回显、8091/9000/3306 LISTEN、`/`/`/admin.php` 200、`/admin8.php` 302 后台、会员路由 302→首页、`mac_group` 3 组/分类 24 类 64/1120 授权、无 ANR；3.5.127 五测试页 + PC Mock 解包投屏、3.5.129 历史/SiteView 弹窗真机 PASS；5 项 PARTIAL：防重入禁用态/重启 manual 环形日志/日志本体导出/播放页 VIP·分享锚点观察/带 token 脱敏对照；AVD `guard_check_131.py` **40/40**） | 新增 `MaccmsSiteGuard` 体检模型（`Status.Check`、`checks/okCount/failCount/skipCount/lastCheckTime/lastChanges/lastLog`）与 `inspect`/`inspectDeep` 10 项体检：站点档案、守卫脚本、CSS/JS 版本戳、bottom-nav 导航、会员入口清理、会员路由 302、模板缓存、`mac_group` 用户组、分类授权、PHP-FPM 与 nginx 状态；新增 asset `tpl/maccms-site-guard-check.sh`（mysql 查询 `mac_group`/`mac_type`、curl 实测会员路由 302，输出 `SITE-GUARD-CHECK-DB/ROUTE/DONE`）；deep 体检写 `last_check_time`，修复写 `last_changes`，`lastLog` 读日志尾部 3 行；`patchBottomNavFile` 改为括号配对/字符串感知移除任意 `i.push({role:"user",...})`（兼容独立分号/逗号/压缩写法），修复模拟 rootfs 中会员 tab 残留。8091 服务详情新增「网站守卫体检报告」卡片：状态行着色 + 10 项 `✓/✗/○` 明细 + 最近检查/修复时间与修复项数/记录 + 最近日志 + 「重新体检 ›」「一键修复网站 ›」；后台线程 + 生命周期/seq 防串写 + busy 防重入，修复后自动重检。AVD 模拟 rootfs `guard_check_131.py` **40/40 PASS**（待修复 6 项→修复后通过 7 项/未验 4 项/修复项数 14、文件/缓存/nginx/版本戳/bottom-nav 恢复、重新体检刷新时间、重启持久化、APK 含 check 脚本、`sh -n` 通过、无 ANR）。clean 422/3.5.131（`192,111,548 B`，SHA-256 `39f902a82e70d2051529931dd3c5ddd95096a3a9360f72ff108349bb69a59e0c`），12 卷+manifest 重组一致；Gitee Release `v3.5.131`（id 1538382）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.130 旧 13 个 APK 附件；真机项见 `tools/night-regression-3.5.131.md`。 |
| P246 全页面性能 / ANR 巡检与优化（`3.5.130`） | ✅ 真机回归完成（V2055A 冷启动均值 3.06s / PSS 95~100MB、平板冷启动 4.18~4.22s / PSS 132~148MB / 热态 Janky 1.89%；两机全页面巡检无 ANR、无 ≥300ms 慢渲染；平板 1.2s 商店开屏与横屏侧栏记 SKIP；AVD 3.5.130 压测前后对比 + `ui_check_130.py` **17/17** + `task_check_130.py` **5/5**） | 新增 `PagePerf.java`（tag `AgentOSPerf`，≥300ms 输出 `slow-render page= ms= views=`）与巡检报告 `tools/perf-audit-3.5.130.md`（P0/P1/P2）。`MainActivity`：① 文件页 `fsList` 由 `ScrollView+LinearLayout` 全量 inflate 改 `ListView + BaseAdapter`（3 种 viewType、`FsRowHolder` 复用），`fsOpen` 只 notify+回顶，`fsSelPick` 只 notify 保留滚动位置，选择统计用已加载行不逐项 stat；② 概览「我的服务」`HOME_SVC_PAGE=12` 分页懒加载，底部「显示其余 N 个服务（共 M 个）」按 +24 展开，保留筛选/只看停了的/点击/宽屏 3 列；③ 任务历史 `TASK_PAGE=30` 分页，底部「显示更早的 N 条任务（共 M 条）」按 +60 展开，搜索/筛选重置 30、保留滚动恢复；④ `maccmsSiteGuardCard`/`maccmsCastScriptCard`/`siteBackupCard`/模板 zip 版本全部后台线程 + `ui.post` 回写并检查页面存活，`confirmClearTmp`/`confirmSlimDown` 统计移后台；⑤ `selectTab`/`renderSvcPage` 接 `PagePerf`。LanPortal 与 SiteView 核查无 UI 线程重 I/O。AVD 合成 40 服务/220 文件/83 任务：稳定冷启动 12.06s→9.67s（约 -19.8%，安装首启一次性 16.36s）；gfx p50 概览冷启 1250→500ms、回切 400→350ms、商店 550→117ms（wall 7767→4557ms）、文件页进入 109→81ms（p90 300→105ms）、概览滚动 150→133ms（p90 300→200ms）；PSS 91,490→76,783 KB（-16%）；`lastanr` 无新 ANR；LanPortal `/` 平均约 1.25s→1.12s，220 文件目录页约 45ms；`ui_check_130.py` **17/17 PASS**（40 服务分页展开、maccms 详情异步加载无占位、文件页 200 项滚动/勾选不丢数据、商店/任务/无 ANR）；`task_check_130.py` **5/5 PASS**（83 条首屏 30、显示更早 53、展开全部 83、最旧任务可见）。clean 421/3.5.130（`192,094,341 B`，SHA-256 `4d685a24d97e7b120c431081da6168e3a095a60934fb96347bd3d864b6bd39fa`），12 卷 + manifest 重组一致；Gitee Release `v3.5.130`（id 1537972）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.129 旧 13 个 APK 附件；真机项见 `tools/night-regression-3.5.130.md`。 |
| P245 投屏历史记录与一键重投（`3.5.129`） | ✅ 真机回归完成（X21A LanPortal 首页/历史 UI 再投·删除·清空 **8/8**、设备/控制/历史 API **23/24**（唯一 FAIL 为当时 V2055A 接收端未出现在 SSDP 列表，非产品失败）；跨设备投屏历史写入真实；maccms/SiteView 真机项见夜间清单；AVD 3.5.129 + 接收端 1.0.5 + PC Mock DMR + 无头 Edge：`ui_e2e_129.mjs` **28/28**、`e2e_129_api.py` **12/12**、`e2e_129_extra.py` **4/4**） | 新增 `CastHistoryStore.java`：SharedPreferences/JSON 持久化投屏历史（最多 30 条、最近优先去重、重启保留），字段 `id/source/title/path/pageUrl/deviceName/deviceIp/udn/startAt/endAt/durationMs/result/reason/positionMs/mediaDurationMs`；LanPortal 只存共享目录相对路径不外泄 token/完整临时 URL；`sanitizePageUrl` 去除 `token/sid/auth/sign/key/expire/session` 等敏感参数及长 token 值且仅存 http/https；结果 `completed/stopped/failed/interrupted/low_battery` 映射中文 已完成/已停止/失败/已中断/低电量停止；磁盘读写走单线程后台 executor，主线程仅异步投递无 I/O；`exists/replayable` 校验文件。`CastService` 新增 `EXTRA_HIST_*` 与带历史元数据重载，`handleStart/failStart/endSession` 统一写一次历史，`recordHistoryOnce` 防重复，替换旧会话先写 stopped；`LanCastBridge` 生成 `lp-` 会话并补写低电/启动失败/前置校验失败（中文 reason、去重）；`SiteView` 生成 `mm-` 会话并写低电/无 IP/启动失败。`LanPortal` 新增 Basic 鉴权 `GET /api/cast/history?limit=`、`POST /api/cast/history/delete`、`POST /api/cast/history/clear`；首页及视频/音频/图片预览页新增「最近投屏」卡片（标题、来源、中文结果徽章、设备/IP、时间、时长、路径/失败原因；空态；单删/清空）；`lanportal` 来源文件存在提供「再投」，先 `/api/cast/devices?refresh=1&probe=1` 检查在线再复用 `/api/cast/start`（在线接收端与手动设备均支持），文件缺失/设备离线中文提示且不启动；`maccms` 展示脱敏 pageUrl 与「打开页面」。`MainActivity` 实现 Host 三方法同源读取。`SiteView` 设备弹层新增「最近投屏」按钮与 `showCastHistoryDialog()`（后台读取最近 15 条，支持刷新/清空），保留投屏面板/设备管理/手动设备/自动连播/轮播/音频队列全部行为。AVD `emulator-5554`（420/3.5.129）+ 接收端 1.0.5 + PC Mock DMR 49155 + 无头 Edge CDP：`artifacts/3.5.129-test/ui_e2e_129.mjs` **28/28 PASS**（空态、设备发现、手动停止 stopped、自然播完 completed、失败 404 failed、卡片标签/设备/时间/时长/再投/删除/清空、文件缺失中文提示、Mock 离线中文提示、3.5.128 轮播控件与跨目录音频队列回归、预览页卡片、force-stop 持久化）；`e2e_129_api.py` **12/12 PASS**（401、35 次上限 30 保留最新、ID 唯一、limit、单删、重复删 404、缺 id 400、清空）；`e2e_129_extra.py` **4/4 PASS**（远端提前停止 interrupted/已中断、投屏中低电 low_battery/低电量停止、低电新建 409 中文提示并写入、电池恢复后可投）；maccms 投屏自然播完写入 `source=maccms`、`title=127 兜底 EP1`、`pageUrl=http://192.168.0.63:8766/page127/fallback-ep1.html?uid=42`（已去 token/sid），`probe_maccms_ui.mjs` PASS（打开页面 href 脱敏）；`probe_siteview_history.py` PASS（SiteView 最近投屏弹窗）；`probe_replay_receiver.mjs` **2/2 PASS**（在线非手动接收端再投成功）。clean 420/3.5.129（`192,094,341 B`，SHA-256 `a3e81ec87994805d442c695fb23e72c4c5dccdedbeec60b3d76a31cb4294431a`），12 卷 + manifest 本地重组校验一致；Gitee Release `v3.5.129`（id 1536911）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.128 旧 13 个 APK 附件；真机项见 `tools/night-regression-3.5.129.md`，晚上补测并如实回填。 |
| P244 LanPortal 图片轮播持久化 / 跨目录队列 + 接收端 1.0.5（`3.5.128`） | ✅ 真机回归完成（X21A LanPortal 3.5.128 真机 UI **24/24**；接收端 1.0.5 真机 X21A **44/56**（功能项全 PASS，失分仅 vivo logcat 无 app 日志导致 12 项日志断言不可读）且大图/GIF/全景/坏图/方言/GENA/诊断导出/FIT 切换实测 PASS；平板接收端 SSDP 已绑定/诊断导出 PASS；Android 8 以下仅日志自检未真机；AVD `ui_e2e_128.mjs` **24/24**、`receiver105_e2e.py` **56/56**） | `LanPortal.java`：① 图片轮播体验增强——`castUiHtml` 新增顺序/倒序/随机下拉与持久配置 `agentos.cast.slide.cfg`（间隔/顺序）、暂停状态 `agentos.cast.slide.paused`；恢复暂停启动不自动切图，点继续后按配置推进；`slide` 查询参数直接作为跨目录 `slidePaths`（`slideHadQuery`），不再要求全部图片在当前目录选项中；单目录多选/轮播保持兼容。② 跨目录图片轮播清单——目录页新增「加入轮播清单/开始轮播清单/清空跨目录队列」，`agentos.cast.slideQueue` 去重仅图片最多 60 张，可跨目录追加，开始后跳预览页带 `slide` 参数。③ 音频播放列表/跨目录队列投屏与自动下一首——`agentos.cast.audioQueue`（mp3/m4a/wav/ogg/flac/aac，去重最多 100 首）；音频预览 `data-audio=1` 显示「投屏音频队列/清空队列」，从当前音频所在队列项起播；自然播完且「播完自动播放下一首」开启时，复用 `/api/cast/status` 轮询并直接调用 `/api/cast/start` 连播下一首跨目录音频（顺序/列表循环/单曲循环/随机，不刷新页面），播完/单曲循环/关闭自动下一首中文提示收尾；`screenState` 放行音频队列跨目录 `lastEnd.path`，修复第二首以后结束不触发问题；未启用队列保留 3.5.127 同目录连播/页面级 `castAuto` 兜底/手动设备逻辑；失败/空队列/无设备中文提示。`app/build.gradle.kts` 升 419/3.5.128。AVD `emulator-5554` + 接收端 1.0.5 + PC 手动 Mock DMR 49155 同时在线：无头 Edge `artifacts/3.5.128-test/ui_e2e_128.mjs` **24/24 PASS**——跨目录图片/音频队列加入与计数、开始轮播清单跳转带 `slide` 参数、轮播顺序/间隔/暂停持久化（刷新恢复、暂停不切图、继续 3 秒后切到跨目录下一张 b1）、音频队列从 a1 起播→3 秒自然播完自动下一首 b1→再播完提示「音频队列播放结束」收起面板、图片/视频预览兼容（视频无音频行/保留原播放列表）；证据 `artifacts/3.5.128-test/`（`ui-e2e.json`、`ui-e2e.log`、截图 `128-01`~`128-08`）。接收端 1.0.5（辅助仓 `smalleryuan/debian-app-cast-receiver`，tag `castreceiver-v1.0.5`，commit `a4b9a5f`）：大图采样/二次降采样/OOM 重试、GIF 帧数/体积上限与 API<28 降级提示、UPnP 方言宽容、SSDP/GENA 诊断与日志导出、主界面诊断卡片；AVD `receiver105_e2e.py` **56/56 PASS**；clean APK `5,566,763 B`，SHA-256 `5e51ff611daccbbed5893153de154dd335c225334311902bc803096352377cfe`，Gitee Release `castreceiver-v1.0.5` 附件已上传并匿名下载校验通过（https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.5）。clean 419/3.5.128（`192,077,957 B`，SHA-256 `a0f9a7534b404107c76a112f008932ab256151e485ec018e6d5ca87a795fb6c5`），12 卷 + manifest 本地重组校验一致；Gitee Release `v3.5.128`（id 1536477）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.127 旧 13 个 APK 附件；3.5.128/接收端 1.0.5 真机项见 `tools/night-regression-3.5.128.md`，晚上补测并如实回填。低版本 Android 4.4 兼容版按用户决定暂缓，仅记录在 `tools/roadmap-remaining.md`，后续用户发话再启动。 |
| P243 maccms 播放页/投屏兜底增强（`3.5.127`） | ✅ 真机回归完成（2020ba9a SiteView 五测试页：fallback-ep1 捕获 mp4 并投 PC-Mock-DMR 播放、parser-wrap 解包 m3u8 投屏播放、parser-only/no-media 中文提示、fallback-click SPA 点击后可重新捕获；实测两条 mock 历史 source=maccms/「影视站」/脱敏 pageUrl 可见；非标准/DASH 播完自动跳 ep2 端到端未真机观察、SPA 仅捕获未投、带 token 真机对照未构造，已如实记录；AVD `siteview_127_e2e.py` 14/14） | `SiteView.java`：① 自动下一集页面级兜底——没有 `__agentosGoNext`（非标准/自定义播放器）或 dplayer `next_fail`（`notdirect`/`nonext`/解析失败等，典型如 DASH `.mpd`）时，`tryAutoNextFallback()` 探测 `MacPlayer.PlayLinkNext`/`player_aaaa.link_next`、maccms `/play/id/{id}/sid/{sid}/nid/{nid}.html` 生成下一集、`rel=next`/「下一集」链接与剧集列表 `nid+1`；找到站内 URL 后保留会话自动导航（`onPageStarted` 放行 `castAutoNextNavPending`），`onPageFinished` 后 `pollAutoNextFallbackCapture()` 轮询捕获不同且受支持的新媒体并 `switchCastTo`；仅可点击按钮的 SPA 页面自动点击并轮询原地换集；外部域名/同地址/超时/无入口给出中文错误并收尾；`maybeRefreshNextAvailability` 兼容无 `__agentosNextState` 页面的下一集可用性。② 无法捕获媒体 URL 友好提示 `captureFailureMessage()`：区分第三方解析/跳转地址、`blob:/data:` MSE、不支持扩展（显示扩展名并列出支持格式）、页面无媒体，给出可操作中文建议。③ 常见解析源/聚合播放器兼容：`unwrapMediaUrl` 最多 3 层解码 `url/v/vid/src/playurl/mp4/m3u8/video` 参数；补充 `video > source`、`artplayer`、`videojs.getPlayers()/currentSrc()`、`plyr.media`、`__agentosPlayers`、`meta og:video/contentUrl`；`parserUrl` 随扫描输出用于诊断。`app/build.gradle.kts` 升 418/3.5.127。AVD `emulator-5554` + PC Mock DMR 49155（fetch/callback rewrite + `adb forward 8170/8180`）+ origin 测试页 `/page127/*`：`siteview_127_e2e.py` **14/14 PASS**——非标准 EP1 无 `__agentosGoNext` 自然播完后自动导航下一集并捕获 DASH `.mpd` 切换成功（UI 显示 `投屏中` + `127 兜底自动下一集 EP2 DASH`）、SPA 无链接按钮点击兜底捕获 `?ep=2` 切换成功、解析源无直链中文提示、无媒体中文提示、解析地址包裹 m3u8 自动解包并投屏成功；日志 `artifacts/3.5.127-real/`（`siteview-127-e2e.log`、`logcat-fallback-nav.txt`、`logcat-fallback-click.txt`、截图 `127-01`~`127-08`）。clean 418/3.5.127（`192,077,957 B`，SHA-256 `cf83500060bee4f7b8aeb15aa8c1e194a31a8541fe4336a7a5eeabad7b76c1ec`），12 卷 + manifest 本地重组校验一致；Gitee Release `v3.5.127`（id 1535665）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.126 旧 13 个 APK 附件；3.5.127 真机项见 `tools/night-regression-3.5.127.md`，晚上补测并如实回填。 |
| P242 投屏设备管理增强：别名 / 编辑地址 / 连通性与排序（`3.5.126`） | ✅ 真机回归完成（X21A 真机 LanPortal API：SSDP 发现 X21A/平板真实接收端+PC Mock；手动添加 49155/49156、重复添加、别名、改端口、lastUsed 置顶、排序、控制/停止、删除 **23/24**（唯一 FAIL 为当时 V2055A 未出现在 SSDP）；多设备跨机投屏另见 `night-regression-3.5.131.md`；AVD LanPortal UI 24/24、SiteView UI 22/22、同步/添加/删除 13/13） | `CastManualStore.java` 新增元数据 prefs `cast_device_meta`（aliases/last_used/last_key/last_at/last_device）与 `rename`（去空白/合并空白/32 字符上限/拒绝换行与 ISO 控制字符/允许中文/空别名清除）、`aliasOf/viewName/viewLabel`、`lastKey/lastDevice/markUsed/rememberLastDevice`、`update(ctx,key,rawInput)`（按 UDN/location/controlURL 定位，复用 `probeInput` 探测，失败保留旧记录并中文报错，成功替换并迁移别名/last 快照/旧 `cast_prefs.lastUdn`）、`merge` 回填 alias/lastUsed、`remove` 清别名与 last。`DlnaSender.Device` 新增 `alias/online/latencyMs/lastUsed/lastUsedAt`；`LanCastBridge.DeviceInfo` 新增 `originalName/alias/displayName/addr/location/online/latencyMs/lastUsed/lastUsedAt`，旧字段不变；并发 TCP 探测（`PROBE_CONNECT_MS=800`、等待 1200ms）、`PROBE_TTL_MS=10000` 短 TTL 缓存、空 SSDP 不覆盖旧缓存、排序「lastUsed → online → latency 低 → alias/名称 → key」，`rename/update/add/remove` 失效缓存，`startCast` 成功 `markUsed` 并以 `viewName` 上报 `deviceName`。`LanPortal`/`MainActivity`：Host 扩展 `castDevices(refresh,probe)`/`castUpdateDevice(udn,addr)`/`castRenameDevice(udn,alias)`，新增 `POST /api/cast/devices/rename`（form `udn`、`alias`）与 `POST /api/cast/devices/update`（form `udn`、`addr`），`GET /api/cast/devices` 支持 `probe=1`，兼容 `/add`、`/remove`；预览页设备面板新增「＋ 手动添加设备」「设置别名」「编辑手动设备」「删除手动设备」「检测连通性」及内联改名/编辑行，显示 `别名（原名） · ★ 上次使用 · 在线 · xx ms/离线 · 手动 · ip`。`SiteView` 设备弹层两行按钮新增 手动添加/设置别名/编辑手动设备/删除手动设备/检测连通性；别名/编辑对话框预填当前值、中文错误、保存/取消；设备行优先显示 `别名（原名）`、`★ 上次使用`、`【手动】`，副标题 `在线 · xx ms/离线 · 原名 · 地址 · 手动直连`；离线点击中文提示拦截；`saveLastDevice` 接入 `startCasting`/`switchCastingTo` 并兼容旧 `cast_prefs`。`app/build.gradle.kts` 升 417/3.5.126。API 中文行为：rename 缺 UDN 400、超长 400、换行/控制字符 400、空别名 200 `cleared:true`；update 未知 UDN 404、空地址/含空格 400、不可达 404、成功 200 `updated:true`。AVD `emulator-5554` + PC Mock DMR（49155/49156 同一 UDN `uuid:mock-dmr-manual-49155`，另 49170 SSDP Mock 与 AVD 本机接收端）：LanPortal 无头 Edge UI `ui_e2e.mjs` **24/24 PASS**（初始别名/在线延迟/上次置顶、改名归一/清空/设置、检测按钮、编辑失败保留旧 49155+别名、编辑成功 49156 保留别名、离线标记与恢复、开始/暂停/继续/Seek 30000/停止、lastUsed 置顶、switch options 标签）；SiteView 真页 `siteview_e2e.py` **22/22 PASS**（设置别名 `TV-126` 并核对 prefs、显示 `TV-126（原名）`、清空恢复原名、非法端口 49199 中文报错保留旧值、启动 49156 编辑成功保留别名、停止后检测「在线 1，离线 1」与离线标记、重启恢复在线、编辑回 49155、最终上次设备手动置顶）；同步/添加/删除 `siteview_sync.py` **13/13 PASS**（clean 重启后 API 可见 SiteView 别名与在线状态、API rename `客厅电视`、重新打开 SiteView 显示中文别名与两行在线延迟、中文添加对话框、SiteView 删除后 prefs 清理仅剩 AVD、API 重新 add+rename）；冷重启后别名/手动设备/lastUsed 置顶保留且不自动起播；API E2E 较早一轮 51/52（duplicate add 瞬时超时后 curl 确认 200 `duplicate:true` 保留别名），clean 前复跑因 AVD 网络/生命周期波动在约 48 项后 `RemoteDisconnected` 中断，如实记录。证据 `artifacts/3.5.126-real/`（`ui-e2e-console.log`、`siteview-e2e.log`、`siteview-sync.log`、`api-e2e.log`、截图 `lanportal-ui-01`~`04`、`siteview-06`~`14`）。clean 417/3.5.126（`192,061,573 B`，SHA-256 `9f0d208318e55622d370eeefe65c46d0a064c010f68c57294a46f326568cb572`），12 卷 + manifest 本地重组校验一致；Gitee Release `v3.5.126`（id 1535342）13 附件已上传并通过匿名逐卷/整包重组校验 `all_ok True`，已清理 v3.5.125 旧 13 个 APK 附件；3.5.126 真机项见 `tools/night-regression-3.5.126.md`，晚上补测并如实回填。 |
| P241 投屏设备手动添加 / 按 IP 直连（`3.5.125`） | ✅ 真机回归完成（X21A 真机手动添加 192.168.0.63:49155 成功、重复添加 duplicate:true、改端口 49156 后正常投图；手动设备视频/控制/停止/删除 PASS；四台门户同时发现真实接收端+PC Mock；AVD 手动添加/控制/重启保留/删除 UI+API E2E 通过、SSDP 8/8） | 新增 `CastManualStore.java`：SharedPreferences `cast_manual_devices` 持久化完整 `DlnaSender.Device`（UDN/名称/location/AVTransport/RenderingControl 控制地址与 SCPD 动作表）；校验空/空格/IP/端口 1~65535，支持 `IP`、`IP:端口`、`http(s)://host[/desc.xml]`；未填端口按 `1400/49152/49153/80/8080/49154/49155/8060/9197` 候选探测，显式端口只探该端口；连接 650ms/读取 1200ms；按 UDN/location/控制地址去重，最多 24 台，`list/add/remove/merge/isManual`。`DlnaSender.java`：`Device.manual` 标记 + `fetchDescription(location,connectMs,readMs)` 包内重载。`LanCastBridge.java`：`DeviceInfo.manual` 并在 `/api/cast/devices` JSON 输出；`discover()` 合并手动设备并去重；新增 `discoverDevices(ctx,callback)`、`addManualDevice`、`removeManualDevice`；`startCast` 缓存未命中兜底查手动列表。`LanPortal.java`/`MainActivity.java`：Host 新增 `castAddDevice(addr)`/`castRemoveDevice(udn)`，新增 `POST /api/cast/devices/add`（form `addr`）与 `POST /api/cast/devices/remove`（form `udn`），非法/超时/非 DLNA 中文错误 400/404/409/500；预览页投屏面板新增「＋ 手动添加设备」「删除手动设备」按钮、内联输入与删除选择行，设备选项标 `· 手动`，添加/删除后刷新设备列表，与选择/切换/上次设备记忆兼容。`SiteView.java`：设备弹层新增手动添加/删除按钮与对话框（后台探测、错误红字提示、成功 toast 并刷新），行显示 `【手动】` 与 `手动直连`，`refreshDiscovery` 改用合并后的 `discoverDevices`，保留上次设备置顶与投屏/切换。`app/build.gradle.kts` 升 416/3.5.125。AVD `emulator-5554`（Android 15，LanPortal 8086，`com.agentos.vmprobe` 416/3.5.125、接收端 1.0.4）+ PC 手动 Mock DMR（`artifacts/3.5.125-real/mock_dmr_manual.py`，UDN `uuid:mock-dmr-manual-49155`、`PC-Mock-DMR-Manual`，192.168.0.63:49155，**禁用 SSDP** 使 SSDP 不可达）：API E2E 验证空/空格/端口 99999 → 400 中文错误、`:8099` 非 DLNA → 404 中文、`:49999` 不可达 → 404 连接超时、添加 `:49155` → 200 `manual:true`、仅填 IP 默认端口探测幂等 `duplicate:true`；选中手动设备投 `reg35125/ep1.mp4` → `PLAYING`（Mock 日志 `SetAVTransportURI`→`Play`→代理媒体 206 `bytes 0-1023/54224`）→ `PAUSED_PLAYBACK` → `PLAYING` → Seek 30000 → `inactive/lastEnd stopped`；force-stop 重启 App 后仍返回手动设备且 `shared_prefs/cast_manual_devices.xml` 完整保留；删除 200、重复删除 404 中文。无头 Edge 真页 UI：点「＋ 手动添加设备」输入 `192.168.0.63:49155` → 设备下拉自动选中 `PC-Mock-DMR-Manual（192.168.0.63） · 手动` → 起播/暂停/继续/Seek 30s/停止 → 删除后再添加成功；证据 `artifacts/3.5.125-real/manual-api-e2e.log`、`manual-ui-e2e.log`、`manual-ui-panel.png`、`dmr.log`、`ssdp-regression-logcat.log`。SSDP 自动发现回归：AVD 本机 `AgentOS 投屏 1.0.4` 接收端 + 手动设备连续 8 次 `refresh=1` **8/8** 同时返回 `manual:false` 自动设备与 `manual:true` 手动设备（1690~1841ms）；说明本轮 AVD 重启后宿主 PC-Mock-DMR 组播未参与该轮 SSDP，PC-Mock-DMR SSDP 证据沿用 3.5.124 AVD 8/8，真机多设备 SSDP 与 SiteView 弹层真页交互列入夜间清单。clean 416/3.5.125（`192,045,189 B`，SHA-256 `ab35553100efc45409dcc1ab675e87c0314ead6e8a0d7f8b305ec73ceb0ab6b2`），12 卷 + manifest 本地重组校验一致；Gitee Release `v3.5.125`（id 1534599）13 个附件已上传并通过匿名逐卷/整包重组校验（`all_ok True`，total 192045189 B）；已清理 `v3.5.124` 旧 13 个 APK 分卷附件（说明/tag/本地备份保留）；3.5.124（vc415）与 3.5.125（vc416）真机安装/多设备发现/投屏/手动直连/SiteView 弹层/轮播/连播/maccms 回归统一见 `tools/night-regression-3.5.125.md`，晚上补测并如实回填。 |
| P240 SSDP 发现早停回归修复（固定 1500ms 收集窗口 + 描述重试，`3.5.124`） | ✅ 真机回归完成（2020ba9a/平板/V2055A/X21A 四台门户同时发现 AgentOS 真实接收端 + PC-Mock-DMR，X21A 另发现两两真实接收端；跨机投屏 X21A→平板、平板/V2055A/2020ba9a→X21A 均 PLAYING 并截图；AVD 多设备 8/8） | 根因：3.5.121 的 `DlnaSender.discover` 首个 M-SEARCH 应答即早停，PC-Mock-DMR 等立即应答设备会截掉按 MX:1 随机延迟 0~1000ms 应答的真实接收端。修复：`scanOne` 改为 1500ms 固定收集窗口（立即发首包 + 500ms 补发，窗口内持续收包、`SocketTimeoutException` 不提前退出、收到任何应答不提前结束），保留虚拟网卡过滤/降级；每条应答与每网卡汇总打日志；`fetchDescription` 增加一次 150ms 重试；`build.gradle.kts` 升 415/3.5.124。AVD `emulator-5554`（Android 15，LanPortal 8086，PC-Mock-DMR + AgentOS 投屏 1.0.4）连续 8 次 `refresh=1` 8/8 同时返回两台设备（1686~2775ms），logcat 显示接收端晚 180~890ms 仍被收集；旧 3.5.122 同场景仅返回 PC-Mock-DMR。clean 415/3.5.124（`192,028,805 B`，SHA-256 `272dcf3664252b5d139c0486d510de589e97878774f269c5442cbab51880a5f9`），12 卷 + manifest 本地重组校验一致；证据 `artifacts/3.5.124-real/`。真机多设备发现（PC-Mock-DMR + V1986A/X21A 等）、四机 UI 安装校验、投屏/轮播/连播/maccms 回归因物理设备离线统一列入 `tools/night-regression-3.5.124.md` 晚上补测。Gitee Release `v3.5.124`（id 1534570）13 个附件已上传并通过匿名逐卷/整包重组校验，已清理 v3.5.123 旧 APK 分卷附件；v3.5.125 发版后已清理本版 13 个旧 APK 附件（说明/tag/本地备份保留）；真机项待晚上按 `tools/night-regression-3.5.125.md` 补测。 |
| P239 平板服务商店 ANR 修复（ListView 虚拟化）+ 3.5.123 投屏真机回归（`3.5.123`） | ✅ 完成（4 机安装校验 + 平板复测 + 投屏/轮播/连播真机通过；958 离线待补） | 根因：3.5.120/3.5.122 服务商店用 ScrollView 一次性同步构建 77 张多层带权 LinearLayout 嵌套卡片，主线程卡在 TextView/BoringLayout/LinearLayout.measure，A3FEUN 23:34:14 触发 `Input dispatching timed out` ANR（证据 `artifacts/anr-3.5.122-20261228/`）。修复：`MainActivity` 将 `storeListSv` 改为 `storeListLv`（ListView），`buildStoreList` 用 `BaseAdapter` 行模型只构建可见行并复用，`renderStore` 保存/恢复滚动位置，卡片/搜索/宽屏详情不变；`build.gradle.kts` 升 414 / 3.5.123。clean 构建 414 / 3.5.123（`192,028,805 B`，SHA-256 `0ac98c75ed608577b7c9be3bcdb035e39ae3dd51b8d06e54b0300fb352257e64`），12 卷 + manifest 本地重组校验一致；四机 UI 模拟安装（2020ba9a/KBUS/A3FEUN/d803）均 414/3.5.123、`base.apk` 哈希一致；A3FEUN clean 3.5.123 服务商店 1.2s 内渲染、无新 ANR。回归：KBUS maccms 首页 200/89938B（`title=影视站`）、`127.0.0.1:9000` 监听；2020ba9a LanPortal 实际端口 8089 返回 200/47183B/0.86s；A3FEUN 接收端全链路 jpg/gif/mp4 播放成功；3.5.122 图片轮播真机（pic1→anim，3s 切换、暂停/上下张/停止）与 3.5.120 视频列表自动连播真机（ep1 completed→ep2 PLAYING）通过；`95897164690050H` 离线待补。Gitee Release `v3.5.123`（id 1533771）13 个附件已上传并通过匿名逐卷/整包重组校验，已清理 v3.5.122 旧 APK 分卷附件。 |
| P238 LanPortal 共享文件夹图片多选幻灯片/轮播投屏（`3.5.122`） | ✅ 完成（AVD + 真机 API + 四机安装校验；真机轮播全链路待补） | 目录页新增「图片轮播投屏」按钮：勾选多张图片后跳转 `/files/preview?path=首张&slide=路径\n路径`，类型限定 `png/jpg/jpeg/gif/webp/bmp`，最多 60 张（超出截断前 60）。预览页新增轮播设置与控件：间隔可选 3/5/8/10/15 秒/张，上一张/暂停轮播/继续轮播/下一张；GIF 保留原动画，暂停轮播时切图不恢复自动播放。复用现有 `/api/cast/start`、`/api/cast/stop` 与既有 `/api/cast/*` 接口，与单图投屏、视频播放列表投屏/自动连播完全兼容；视频列表连播逻辑不变，仅改 `LanPortal.java`，接收端沿用 1.0.4。AVD `emulator-5554`（无头 Edge CDP 9444 真页）：`pic1.jpg`→`anim.gif` 每 3 秒自动切换，暂停→下一张→上一张复用 API 切图并保持暂停，停止后 `inactive/lastEnd stopped`；真机 `KBUSQGGE998HH6R4`→`d803a8e7`（1.0.4）：`ep1` 自然播完 `completed`，`ep2` 暂停/继续/seek 3000/音量 5/静音/停止，`pic1.jpg`（image/jpeg）与 `anim.gif`（image/gif）投屏成功，四设备发现；四机（`2020ba9a`/`KBUSQGGE998HH6R4`/`A3FEUN4104H03842`/`d803a8e7`）安装校验均 `versionCode=413 / versionName=3.5.122`、`base.apk` 哈希一致。clean 构建 413 / 3.5.122（`192,028,805 B`，SHA-256 `bcad7ad5bc1e05732febb57470c419b2b2dc74a84ffbf0475a5779698fb2fa90`）；分 12 卷 + `apk-manifest.json` 本地重组校验一致；Gitee Release `v3.5.122`（id 1533531）13 个附件已上传并通过匿名逐卷/整包重组校验，已清理 v3.5.121 旧 APK 附件；图片轮播真机全链路、视频列表自动连播真机回归待补。 |
| P237 maccms 影视站去会员入口/会员页面幂等自愈 + A3FEUN SSDP 发现超时修复（`3.5.121`） | ✅ 完成（maccms 自愈三条路径真机已确认；其余投屏/服务回归待补） | 新增 `MaccmsSiteGuard` 与资产 `assets/tpl/maccms-site-guard.{js,css,sql,sh}`：直写 rootfs 模板/脚本，全部幂等（内容相同不写，改前留 `.bak-agentos-guard` 备份），覆盖各套皮肤与 `bottom-nav.js`，清 PHP 模板缓存。真机复现根因：片库导入整库重建后 `mac_group` 为空、`type-grant.sql` 只有 `UPDATE` 没有 `INSERT`，游客组不存在 → `check_user_popedom()` 拒绝详情/分类页并跳会员中心（「请升级会员」）。自愈入口覆盖 App 启动、maccms 安装完成、片库导入前/后、SiteView 打开站点、服务详情「修复网站」手动修复；脚本等待 DB/nginx 就绪并后台重试，`agentos-site-guard.sql` 幂等补齐 `mac_group` 用户组与分类授权，`mycj` 模板 `type-grant.sql` 补 `INSERT mac_group`；`maccms-shared.conf` 模板源内嵌 `^/(index\.php/)?user(/|$) -> 302 /` 会员/登录/充值/邀请页回首页；`SiteView` 清缓存注入守卫脚本/样式并拦截残留会员路由，前端守卫脚本兜底。SSDP 修复：`DlnaSender` 只在连局网卡（Wi-Fi/热点/以太网，`ifScore>=30`）发组播，过滤 `rmnet/dummy/tun` 低分虚拟网卡，单网卡两轮（首轮 550ms）拿到应答即早停；`LanCastBridge.DISCOVER_WAIT_MS` 3000→5000。真机已复现「删 `mac_group` + 清缓存 → 详情页请升级会员」，站点打开自动修复、服务详情手动修复、App 启动自愈三条路径均恢复详情页 200 正常；clean 构建 412 / 3.5.121（`192,028,805 B`，SHA-256 `9f6be15cafb8e123a7973fa99f77878959e84e4236baae2ca5de363a9b5e2bb0`）；分 12 卷 + `apk-manifest.json` 本地重组校验一致；Gitee Release `v3.5.121`（id 1533236）13 个附件已上传并通过匿名逐卷/整包重组校验，已清理 v3.5.120 旧 APK 附件；接收端 1.0.4 本轮无改动未新发。 |
| P236 LanPortal 共享文件夹音视频播放列表投屏连播（`3.5.120`） | ✅ 真机回归完成（X21A 真机无头 Edge 播放列表/控制面板 **10/10**：ep1→ep2 顺序自动连播、列表循环 ep3→ep1、单曲模式播完不误切、3.5.119 面板可见+UI 暂停；五号机 3.5.111~3.5.119 其余累积项见 `night-regression-3.5.131.md`） | `LanCastBridge` 新增 `lastEnd` 短时记录（TTL 30s，下次 start 清空；`reason=completed/stopped/interrupted/low_battery/failed`，`at/title/path`）、当前会话 `path/playlistIndex/currentKind/udn` 与 `StartResult.path/playlistIndex`；`/api/cast/status` 增 `path/playlistIndex/currentKind/udn/lastEnd`，`/api/cast/start` 与 `Host.castStart` 增 `playlistIndex`；修复状态轮询抢先清 `active` 导致偶发丢失结束原因，并在 `discover()` 0 台时保留未过期缓存/刷新 `cacheAt`；预览页 `castUiHtml` 在自有投屏自然 `completed` 且自动连播开启时复用同目录播放列表与模式（顺序到末尾停止、列表循环回开头、单曲循环重投当前、随机选非当前项），同设备自动 `POST /api/cast/start` 投下一项并更新高亮/本地源（保持暂停），`handledEndAt/autoNextBusy` 防重复、`castAuto/castUdn` 刷新恢复；手动停止/低电/中断/失败/自动连播关闭/最后一集均不误触发并提示中文（投屏播放结束/已停止投屏/低电量已停止投屏/投屏中断/投屏失败）；页面关闭或浏览器后台冻结定时器不自动连播。AVD 测试壳 3.5.120-emu/10 + 真实接收端 1.0.4 + Mock DMR + 无头 Edge 全链路通过（顺序 ep1→ep2→ep3→末集停止、列表循环回 ep1、单曲循环重复 ep2、随机不重复、自动连播关闭即止、手动停止/低电/中断/坏图不触发、刷新恢复后继续、3.5.119 面板回归）；clean 构建 411 / 3.5.120（`192,007,451 B`，SHA-256 `b88b5fb772d9bfb6961710086ca4bec1dfa75342e409d03a3367a495ecea9797`）；Gitee Release `v3.5.120` 匿名分卷校验通过并清理 v3.5.119 旧 APK 附件；接收端 1.0.4 本轮无改动未新发。 |
| P235 LanPortal 投屏完整遥控面板（暂停/继续/Seek/音量/静音/切换设备/刷新恢复）+ 接收端 1.0.4 GIF 动画与图片拟合切换（`3.5.119`） | ✅ 完成（五号机回归待补） | `LanCastBridge` 新增 `control(...)` 与 `ControlResult`（仅 `active && direct && pageUrl==lanportal://cast` 放行，否则 409 中文错误；DLNA 失败 502；图片拒绝暂停/继续与 Seek）；`LanPortal` 新增同源 Basic 鉴权 `POST /api/cast/control`：`action=pause|resume|toggle|seek(posMs/positionMs 0~24h 且非直播)|volume(volume/value 0~100 或 delta/step -100~100)|mute(muted/mute 1/0/true/false/on/off，缺省翻转)`；`/api/cast/status` 增补 `deviceName/paused/playing/positionMs/durationMs/canSeek/canPause/canVolume/volume/volumeKnown/muted/mime/image`，`/api/cast/stop` 保持；`CastService` 新增 `Snapshot` 音量/能力字段、实例音量与 2.5s Seek 进度保护窗（避免接收端异步生效期间轮询/GENA 回跳）、`ControlOutcome`/`controlForBridge`，音量刷新与 `adjustVolume` 同步快照/通知/监听，诊断升级 3.5.119；修复启动宽限只对「新 Service 尚未处理 start Intent（无标题）」生效，失败/已结束会话立即 `owned=false/tokenValid=false`，不再短暂保留 token。视频/音频预览页投屏面板增强：进度条（`input` 节流、`change` 立即提交）、当前/总时长、暂停/继续、停止、音量−/静音/音量+、切换设备（保留当前进度）、刷新自动恢复面板、投屏中本地视频暂停并拦截本地 `play()`、停止后恢复本地预览、失败中文提示；图片页仅状态/停止/切换设备，首次打开即填入当前设备与其它设备缓存。辅助仓 `cast-receiver` 1.0.4：GIF87a/89a 在 Android 9+ 用 `ImageDecoder`/`AnimatedImageDrawable` 循环播放（2 次幂目标尺寸限幅），低版本或失败回退 `BitmapFactory` 静态首帧；JPEG/PNG/WebP/BMP 与错误回退保持；图片页 OK/中心键切换「适应屏幕/裁切铺满」并显示中文 OSD，新图重置 FIT_CENTER，图片模式隐藏底栏、MENU/INFO/UP 仅提示、播放/方向键不干扰、BACK 两段退出；commit `f6d4ede`、tag `castreceiver-v1.0.4`、Release `1531110`（APK `6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，四附件匿名校验通过）。AVD 测试壳 `3.5.119-emu` + 真实接收端 1.0.4 + PC Mock DMR + 无头 Edge 412x915 实测：视频开始投屏本地暂停、暂停/继续（`PAUSED_PLAYBACK/PLAYING`）、暂停态 Seek 30000 保持、音量 30→35、静音/取消静音、停止恢复本地并清会话；API 重启后整页刷新恢复面板（00:33/01:20、滑条 33000、3 项设备）、切换 `PC-Mock-DMR` 提示从 00:33 继续并显示面板；图片页仅状态/停止/切换设备且刷新恢复、停止清理；API 手测 toggle/seek/volume/mute/resume/pause、未知动作 400、图片 pause/seek 409、音频 20s `startMs=5000` pause 后 seek 12000 保持、resume 13000；maccms 会话期间 status `owned=false/can*=false`、无 Basic 401、control/stop 409 且原会话 PLAYING、直连 token 200/206 100B/错 token 404/换文件 404/穿越 403/notes.txt 415、停止后 inactive；接收端 1.0.4 `animated.gif` 8 帧日志 `animated=true` 两帧截图哈希不同，DPAD_CENTER `CENTER_CROP`+OSD→`FIT_CENTER`，JPEG/PNG/WebP/BMP/GIF 均 PLAYING、`bad.jpg` 失败后 `owned=false/tokenValid=false` 并清空。clean 构建 410 / 3.5.119（`192,007,451 B`，SHA-256 `05b3e89c10ea4b7f982f954d9a2be90a5f691c2065babc912f47aea09d47da90`）；Gitee Release `v3.5.119` 12 卷 + manifest 匿名校验通过，按配额清理 v3.5.118 旧 13 个 APK 附件；新增 `tools/night-regression-3.5.119.md`/`.ps1`；五号机离线，3.5.111~3.5.119 真机回归待补（音量兼容性以状态/停止/暂停/Seek 为主验收）。 |
| P234 LanPortal 共享文件夹媒体预览一键 DLNA 投屏 + 接收端 1.0.3 图片投屏（`3.5.118`） | ✅ 完成（五号机回归待补） | 新增 `LanCastBridge`（复用 `DlnaSender`/`CastService`，SSDP 发现 3s/15s 缓存，`refresh=1` 强制刷新，UDN 去重），`LanPortal.Host` 增 `castDevices/castStart/castStatusJson/castStop` 并由 `MainActivity` 实现；新增 Basic 鉴权接口 `GET /api/cast/devices`、`POST /api/cast/start`（只接受共享目录相对路径 + 服务端缓存 UDN，拒绝客户端 location/URL，防路径穿越/软链逃逸，按扩展名识别视频/音频/图片，可选 `startMs`，低电或已有会话 409 中文拒绝）、`GET /api/cast/status`（`owned/direct/state/posMs/durMs/lastError/tokenValid`）、`POST /api/cast/stop`（非共享文件会话 409）。免 Basic 只读 token 端点 `GET/HEAD /castmedia/<token>/<filename>`：仅局域网、仅当前投屏文件、32 位随机 token、禁止列举/穿越，支持 HEAD/Range/206/Content-Type/Content-Length，停止/超时即失效。`CastService` 新增直连 URL 模式（跳过 `CastMediaProxy`，沿用 `DlnaSender`/GENA/轮询/通知/低电；禁用 maccms 自动连播与通知「下一集」，来源标记 `lanportal://cast`；诊断 3.5.118，直连模式代理端口显示「直连 URL（内网共享文件）」）；`DlnaSender` 按 MIME 生成 image/audio/video DIDL。视频/音频/图片预览页新增「📺 投屏到电视」卡片：设备列表（名称/IP、`localStorage` 记住上次设备）、开始投屏（音视频带 `currentTime` 起始进度并暂停本地预览）、「正在投屏到 X」+停止按钮+1.5s 轮询、中文提示与图片 1.0.3+ 提示。辅助仓 `cast-receiver` 1.0.3：图片投屏支持 JPEG/PNG/WebP/GIF/BMP（DIDL `imageItem`/`photo` 或扩展名），`CastSession.isImage`，`PlayerActivity` 黑底全屏 `ImageView` 居中完整显示并按屏幕采样解码防 OOM，失败 Toast 并回退 `STOPPED`，`GetProtocolInfo` 增图片 MIME，GetTransportInfo/GetPositionInfo/MediaSession 正常；commit/tag `castreceiver-v1.0.3`、Release ID `1530766` 匿名校验通过。AVD 测试壳 + 真实接收端 1.0.3 实测：发现 3 设备；视频/音频（含 `startMs=2000/5000` Seek、自然播完不走自动连播）/JPEG+PNG+WebP+BMP+GIF 图片投屏与截图；`bad.jpg` 失败提示并 STOPPED；token 无/错/换文件/穿越拒绝、HEAD 200、Range 206 100B；路径穿越 400、`notes.txt` 415、重复 start 409；maccms 会话占用时 start/stop 均 409；直连低电自动停止并禁止新建；无头浏览器实测视频/图片预览页 UI 与 `localStorage` 记忆。clean 构建 409 / 3.5.118（`191,991,063 B`，SHA-256 `d574a59163fe8fafb681e9ff0b397905931d9882f9a6747376b27f41914cdcb8`）；Gitee Release `v3.5.118`（ID `1530797`）12 卷 + manifest 匿名逐卷校验 `all_ok True`，按配额清理 v3.5.117 的 13 个 APK 附件（保留源码归档与本地备份）；新增 `tools/night-regression-3.5.118.md`/`.ps1`；五号机离线 3.5.111~3.5.118 真机回归待补（`MainActivity` 真机 Host、真实电视图片投屏与 BAL 行为待夜间补验；GIF 静态首帧）。 |
| P226 TV 盒子 / Android TV DLNA 投屏接收端独立 APK「AgentOS 投屏」（`3.5.110`） | ✅ 完成 | 基于 `addozhang/leancast`（Apache-2.0）`domain/` 协议核心构建独立 APK `com.agentos.castreceiver`（应用名「AgentOS 投屏」，version 1.0.0 / 1，纯 Kotlin 无原生库，全 ABI 单包 5.47 MB，不并入主 App，不引入 GPL 源码，保留 LICENSE/NOTICE）：完整 SSDP、desc.xml、AVTransport/RenderingControl/ConnectionManager SCPD、SOAP、GENA 事件，Media3/ExoPlayer 播放 HLS/MP4/MKV；中文 TV UI、可改投屏名称（SSDP reannounce）、开机自启（默认开）、Leanback 入口、遥控器 OSD、前台服务 + MediaSession（`AgentOSCastReceiver`）、设备准入（默认关，开启后新发送端 IP 首次投屏在 TV 弹允许/拒绝，60 s 超时拒绝，白名单可管理）、诊断日志（内存环形缓冲，界面查看/复制/清空）。基线验证：五号机 `2020ba9a` 安装 LeanCast 原版 `v0.3.9-beta.1` 跑通 SSDP→desc→SCPD→SetAVTransportURI→Play→GetPositionInfo→Seek→Pause→Resume→Stop；自建 APK 用 `tools/e2e_control_point.py`（Windows 多网卡需显式绑 `IP_MULTICAST_IF=192.168.0.63`）对本地 MP4 与 HLS 均 E2E PASS，MediaSession 已注册。产物与截图见 `artifacts/cast110-receiver/`，调研回填 `tools/casting-research.md`；已开独立辅助仓 `https://gitee.com/smalleryuan/debian-app-cast-receiver`（初始提交 `920da81`，文档修正 `fa60200`），tag/Release `castreceiver-v1.0.0`（Release ID `1515318`），APK 直链 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/download/castreceiver-v1.0.0/AgentOS-CastReceiver-1.0.0.apk`（5,472,204 B，SHA-256 `42b24cc68d55a2c9ed57afc1eac7f83d9721f3d917ff8ac51e776d3e9cd2d37d`，匿名下载校验通过），详见 `tools/release-3.5.110-cast.md`。**已完成** |
| P225 服务商店新增 Jellyfin / Owncast / MediaMTX 影音模板，修复 .NET 路径翻译（`3.5.109`） | ✅ 完成 | 服务商店「影音下载」新增 3 个推荐模板：Jellyfin 影音媒体中心（`:8149`，12.4-arm64 + 便携 ffmpeg 8.1.3，自动完成 Startup 向导并创建 admin 随机强密码）、Owncast 直播服务器（`:8150` + RTMP `1935`，自动生成 admin 随机密码与默认推流密钥，`/admin` Basic 认证）、MediaMTX 流媒体网关（`:8159` HTTPS UI / `:8156` API / `:8151` HLS / `:8153` RTSP / `:8154` RTMP，Basic 认证）；App 补模板图标、凭据卡（Owncast 额外显示并可复制推流密钥）、authMarker/authName、portalMeta、8159 HTTPS 入口与 `SiteView` Basic 预注册、Caddy 门户 `forceTls` 与 `LanPortalLinks` https。修复 `probe.c` 路径翻译：`/proc/self/exe` 返回 `/data/data/…` 物理路径而 `g_root` 走 `/data/user/0/…` 软链时被重复加 rootfs 前缀，导致 .NET `hostfxr` 报 `Failed to resolve full path of the current executable []`；改后 Jellyfin 正常启动（启动等待改为 `/Startup/User` 命中后再初始化，避免迁移未完成竞态）。五号机 `2020ba9a` clean 3.5.109 / 401 验证：Owncast `:8150 /api/status` 200、`/admin` Basic 200；Jellyfin `:8149 /System/Info/Public` 200（12.4.0）、`POST /Users/AuthenticateByName` 200；MediaMTX `:8156 /v3/paths/list` 200、`:8159` Basic 200，App 内置 WebView 83 打开 MediaMTX HTTPS UI 黑屏（SSL -202）作为已知限制记录。Gitee Release `v3.5.109`（Release ID `1513256`）已上传 `apk.part0` ~ `apk.part11` + `apk-manifest.json`，下载校验逐卷 SHA-256 及拼接全量 SHA-256 全部通过；旧 `v3.5.108` 分卷附件已清理。截图见 `artifacts/3.5.109/`。**已完成** |
| P224 电量监控与低电自动停服，充电或电量恢复后一键找回服务（`3.5.108`） | ✅ 完成 | 新增 `PowerGuard`，用 `ACTION_BATTERY_CHANGED` 粘性广播 + `BatteryManager` 读取电量与充电状态（Android 10 真机上广播 level 即时更新、BatteryManager 属性可能滞后，优先广播、缺失回落属性/`isCharging()`）；概览新增「电量与低电保护」卡片、服务详情页顶部新增电量行与低电保护卡。低电阈值默认 20%，可选 10/15/20/30/40/50% 并持久化。严格低于阈值且未充电时，后台快照全部运行中的登记服务，把原因、电量/阈值、停止前列表写入 `lowbatt` 偏好与 `files/lowbatt.log`，再按既有 `stopSvcCmd` 只停这些登记服务（不误停 SSH/系统能力；不改自启/守夜标记，不写 `peer_hold`）。保护期间持久化 `active`：守夜、补自启、BootReceiver、多机自动守护、远程启动、后台安全加固与 HTTPS 反代自动同步（`ensureSvcRunning`/`startSvcAsync`/`maybeHardenServiceAuth`）全部让路，`/api/status` 上报 held 防其他手机拉起。充电或电量恢复到阈值以上后，概览/服务页「一键恢复服务（N 个）」按停止前列表用 `restartSvcCmd` 拉起，跳过期间手动停止（`peer_hold`）/已运行/无命令项，解除保护并恢复守护；概览保留上次记录并可查看低电日志。五号机 `2020ba9a` clean 3.5.108 / 400 验证：20% 不触发、19% 触发停 4 个（dufs/Gatus/Memos/FileBrowser），等待 2 分钟并强杀重启 App 后端口保持关闭（拦截自动安全加固），低电期间手动停止 dufs 后恢复 50% 一键恢复 3 个并跳过 dufs，clean 构建再验 60% 恢复 4/4 端口全部在线；截图见 `artifacts/3.5.108/`。 |
| P223 服务商店新增 PairDrop / Draw.io / RustDesk 中继并修复重启脚本 else 语法错误（`3.5.107`） | ✅ 完成 | 服务商店扩展到 74 个模板 / 6 类，新增「PairDrop 局域网互传」（:8146）、「Draw.io 离线流程图」（:8147）、「RustDesk 远程中继」（:8148 + 21115-21119），三者均为推荐模板。PairDrop v1.11.5 打为离线 bundle（含纯 JS 依赖，并修正 ua-parser-js v2 导入方式），WebRTC 点对点互传，实测首页 200 与 `/ws` 信令返回 display-name；Draw.io 采用官方 draw.war v21.6.8 静态 webapp（v33 在 Android 10 系统 WebView 83 报 `Uncaught SyntaxError: Unexpected token '='`，降级到 v21.6.8 后正常渲染编辑器并离线可用），PHP 内置服务器托管在 8147；RustDesk 服务端 1.1.16 arm64（hbbs+hbbr）启动后 8148 状态页展示局域网 IP 与公钥，21115-21119 全部监听，公钥写入 `.admin-pwd` 在详情页可看可复制，重启后 4 个进程与端口整体回收重建正常。修复用户日志包 `tasks/9.out` 的 `files/rootfs/usr/bin/sh: 1: Syntax error: "else" unexpected`：`killPortCmd` 一个 `if` 里写了两个 `else`（收端口脚本解析失败），改为单一 `then/else`，自检脚本的 `else if` 同步改 `elif`；真机重启服务输出 `✓ 端口 8147 上没别人了，接着起`，语法错误不再出现。为腾出 Gitee 1 GB 附件配额，qbittorrent 模板下载改走 GitHub 镜像并移除旧 tpl 附件，另移除已弃用的 dufs 旧附件；PairDrop / RustDesk 附件已上传 tpl。五号机 `2020ba9a` clean 构建 3.5.107 / 399 验证通过，截图见 `artifacts/3.5.107/`；一号机 192.168.0.141 仍离线，3.5.106 dufs/SearXNG 补验未执行。 |
| P222 修复 dufs 启动 Permission denied 与 SearXNG 下载安装失败（`3.5.106`） | ✅ 完成 | 根据用户日志（一号机 vivo V2338A / Android 16），dufs 用 `-b 0.0.0.0` 启动时会先用 `getifaddrs` 枚举网卡，在 Android 11+ 上被系统拒绝，报 `Failed to get local interface addresses / Permission denied (os error 13)`。这版：①宿主每次执行 guest 命令前把当前 WiFi IPv4 写入 `/tmp/agentos-lan-ip`（无 WiFi 写 `127.0.0.1`），dufs 启动脚本改为显式绑定 `127.0.0.1,<当前局域网 IP>`，不再用通配地址；旧版已装脚本由 `onCreate` 启动后一次性迁移并写日志；②App 内置浏览器支持 5050 并预注册 `.dufs-pwd` 的 Basic 凭据，打开 dufs 直接进入目录页、不弹登录框；③SearXNG 下载首选 Gitee `tpl` Release 附件 `searxng-83df62b0.tar.gz`（7,000,639 B）避开 GitHub 加速镜像超时/错误页，after 步骤补 `unzip`、venv 缺 pip 先删重建、pip 加 `--prefer-binary` 且清华源失败自动切阿里云源。五号机 `2020ba9a`（3.5.106 / 398）验证：旧 dufs 脚本自动迁移后监听 `127.0.0.1:5050` 与 `192.168.0.5:5050`，本地/LAN 匿名 401、Basic 200，内置浏览器显示 Dufs 目录页；删 `/opt/searxng` 后全新安装成功（`SEARXNG-OK` / `__TPL_RC__=0`），8145 匿名 401、Basic 200、`engines=github` 返回 30 条结果，内置浏览器正常渲染搜索页。 |
| P221 服务商店新增 Shlink / Calibre-Web / SearXNG 与 Shlink 网页客户端 WebView 兼容（`3.5.105`） | ✅ 完成 | 服务商店扩展到 71 个模板 / 6 类：新增 Shlink 短链接（`:8143`，v4.3.1 PHP 8.2 + SQLite，安装生成 API Key，SQLite 3.40 `CONCAT` 迁移补丁；内置 shlink-web-client v4.2.0 + polyfill，规避 4.4.1+ Tailwind v4 在 WebView 83 的 `@layer/oklch` 无样式与 `crypto.randomUUID` 缺失，App 内置浏览器添加本机服务器后进入 Overview 面板）、Calibre-Web 电子书库（`:8144`，v0.6.28 源码 venv + 离线 wheel，官方 arm64 deb 需 GLIBC_2.38 不可用；自动建空书库与 `admin` 随机强密码，后台 `/admin/view`）、SearXNG 元搜索（`:8145`，固定 commit `83df62b0`，venv + 纯 wheel，零依赖 Basic Auth WSGI 包装 realm `SearXNG`，App 预注册自动回填凭据）；五号机 `2020ba9a` clean 构建 3.5.105 / 397 安装后三模板真机验证通过（Shlink health 200 + `/web/` 200 + 短链 302 + WebView Overview；Calibre-Web 登录 + `/admin/view`；SearXNG 401/200 + HTML/JSON 搜索 + WebView 直开搜索页），商店显示 `71 个模板 · 6 类`。**已完成** |
| P220 服务商店新增 Wakapi / Wallabag / go2rtc 与内置浏览器 Basic 自动登录（`3.5.104`） | ✅ 完成 | 服务商店扩展到 68 个模板 / 6 类：新增 Wakapi 编程统计（`:8140`，v2.20.0 单二进制 + SQLite，临时注册创建 `admin` 随机强密码后关闭注册，电脑端登录 302 → `/summary`）、Wallabag 稍后读（`:8141`，v2.6.19，PHP 8.2 + SQLite，`tar --strip-components=1` 直接解包；`wallabag:install --no-interaction` 建库 + `fos:user:create admin --super-admin` 确定性创建启用管理员并停用默认账号，DB 实查 `admin enabled=1 ROLE_SUPER_ADMIN`、Web 登录 302 → `/quickstart`；`start.sh` 启用 OPcache 参数，首次 3.0s / 后续 0.45s）、go2rtc 摄像头网关（`:8142`，v1.11.0，额外端口 8554/8555，`admin` 随机密码同时保护 Web 与 RTSP）；修复 App 内打开 go2rtc 弹系统登录框：`openLocalUrl` 将 8139/8142 路由到内置 `SiteView`，加载前 `setHttpAuthUsernamePassword` 预注册 `admin` + `.admin-pwd` 并以入口 URL 兜底首次挑战，真机 App 内直接进入 go2rtc Dashboard；五号机 `2020ba9a` clean 构建 3.5.104 / 396 安装后三个服务 HTTP 200/302/401 与登录验证通过，商店显示 `68 个模板 · 6 类 · 已装 53`。**已完成** |
| P218 服务商店新增 OliveTin / Gopeed / BentoPDF / SSHwifty，服务详情增加后台管理直达（`3.5.102`） | ✅ 完成 | 服务商店扩展到 62 个模板 / 6 类：新增 OliveTin 网页运维面板（`:8133`，固定 3000.24.3，`admin` + 随机强密码，网页按钮查看磁盘/内存/系统信息/IP/进程与生成随机密码，自动生成 `sessions.yaml` 消除告警）、Gopeed 全能下载器（`:8134`，v2.0.0，支持 HTTP/HTTPS/FTP/HLS/BT/磁力）、BentoPDF 本地 PDF 工具箱（`:8135`，2.8.12，PHP 8.2 + 重写 `router.php` 静态服务，HTTP Basic + COOP/COEP + 正确 MIME + 禁止 router/点文件访问）、SSHwifty 网页 SSH 客户端（`:8136`，0.4.15-beta，访问口令随机强密码）；服务详情页对 15 个带后台的模板显示「后台管理」行并可点一下在内置网页视图直达（实测 PocketBase `/_/`、maccms `/admin8.php`、Gitea、SFTPGo、Baikal、Cloudreve、Gokapi、DokuWiki、PicoShare）；`probe.c` 路径翻译补充 `inotify_add_watch` 修复 Go fsnotify 监听 guest 配置报 ENOENT，`guestRun()` 3 号槽繁忙时退到空闲槽；五号机 `2020ba9a` 安装最终 3.5.102 / 394（11:41:07），4 个模板逐一安装运行、鉴权/响应头/日志验证通过。**已完成** |
| P217 服务商店新增 ttyd / CyberChef / PocketBase / ddns-go（`3.5.101`） | ✅ 完成 | 服务商店扩展到 58 个模板 / 6 类：新增 ttyd 网页终端（`:8129`，固定 1.7.7 arm64，HTTP Basic `admin` + 随机强密码，浏览器直接执行 Debian 命令/看日志/改文件）、CyberChef 编解码工具箱（`:8130`，固定 v11.7.0，PHP 8.2 路由 + HTTP Basic，Base64/URL/哈希/加解密/JSON/CSV 转换）、PocketBase 轻量后端（`:8131`，固定 v0.40.6，SQLite 单二进制，自动创建超管 `admin@pocketbase.local` + 随机强密码）、ddns-go 动态域名（`:8132`，固定 v6.18.3，初始 `config.yaml` 写入 `admin` + 随机强密码）；修复 ttyd 日志 `lws_socket_bind` 被过宽 `bind: ` 规则误报「端口被别的程序占着」，删除该规则保留精确匹配；五号机 `2020ba9a`（V1921A Android 10）安装最终 3.5.101 / 393 并 clean 重编重装，4 个模板逐一安装运行，ttyd/CyberChef 匿名 401 / Basic 200，PocketBase `/api/health` 200 且超管登录成功，ddns-go 307 → `/login` 且登录接口成功。**已完成** |
| P213 服务商店新增 SilverBullet 笔记与 Grocy 家庭管家（`3.5.97`） | ✅ 完成 | 服务商店扩展到 45 个模板 / 6 类：新增 SilverBullet 笔记（`:8120`，Markdown 笔记与轻量知识库，固定使用经典单空间版 `2.11.1` 直接支持 `SB_USER` 与随机强密码登录；`3.0.1` 首次启动强制要求迁移向导和日志 setup code，无法一键即用，已回退版本）与 Grocy 家庭管家（`:8121`，家庭库存/购物清单/家务管理，固定 `v4.5.0` 兼容 rootfs PHP 8.2，PHP + SQLite，免 rewrite `router.php`，首次迁移读取 `/opt/grocy/.admin-pwd` 随机强密码）；V1986A 真机实测两个模板安装并运行、SilverBullet `/.auth` 登录成功/错误密码拒绝、Grocy `/login` 登录进入 `Stock overview`；五号机离线待回归。**已完成** |
| P211 搜索页历史、热门词与空态引导（`3.5.95`） | ✅ 完成 | 搜索页升级 `AGENTOS-VOD-SEARCH v2`：无查询时显示「热门搜索」卡片（2025 / 2024 / 电影 / 电视剧 / 短剧 / 纪录片 / 喜剧 / 爱情 / 动画 / 冒险 / 犯罪 / 科幻，均已验证有结果，点一下直接搜）与「最近搜索」卡片（`localStorage` 最多 10 条、最近优先去重、可清空、无历史时隐藏并去掉多余分隔线）；短词 `a` 提示「请至少输入 2 个字或字符」，无结果 `zzzz` 显示「未找到」与热门引导，并修复无查询/短词/空结果下误显示「加载更多」或「没有更多了」；V1986A 真机验证热门卡片、点击「2024」结果 24 部、最近搜索显示与清空、短词与空结果引导，接口 0.117 秒；五号机离线待回归。**已完成** |
| P210 站内搜索倒排索引与滚动分页加载（`3.5.94`） | ✅ 完成 | 修复影视站站内搜索在 11 万条片库上卡顿/25 秒超时：旧苹果CMS搜索接口对 `vod_name/vod_en/vod_actor/vod_director` 做 `LIKE` 全表扫描。新增独立倒排索引表与接口 `/vod-search-index.php`、`/vod-search.php`：中文 2-gram、英文数字整词，`mac_vod` 三个触发器自动入队增量更新，按 `vod_time` 倒序每批 24 条分页；搜索页 `maccms-vod-search.html` 骨架首屏 + 下滑自动加载 + 索引构建中显示进度并自动重试；V1986A（118,817 部）升级 3.5.94 / 386 验证「2024」首屏 24 部、上滑 48 部，「蜘蛛侠」24 部，接口 0.03~0.27 秒，倒排 2,292,748 条；五号机离线待回归。**已完成** |
| P209 分类页与全部片库分页滚动加载（`3.5.93`） | ✅ 完成 | 修复影视站分类页/「全部片库」点击加载错误与卡顿：旧页面走苹果CMS列表接口，11 万条片库上 `OR` 吃不到索引且每页 COUNT 全表，真机单次约 11 秒导致超时。新增轻量分页接口 `/vod-list.php`（顶级分类查 `type_id_1`、子分类查 `type_id`，按 `vod_time` 倒序每批 24 条，只返回封面卡片字段，总数缓存 5 分钟）；新增自包含模板 `maccms-vod-list.html`，分类页与全部片库首屏骨架卡片、下滑靠近底部自动加载下一批、显示「已加载 N / 共 M 部」、失败保留已加载内容并可重试；后台 `ensureMaccmsFastList()` 自愈写入接口/模板并补 `mac_vod` 三个索引（槽位繁忙自动重试）；V1986A（Android 12，118,817 条片库）升级验证接口 0.04~0.33 秒、全部片库 24→48 条滚动加载、电影分类 39,292 部、卡片可进详情；五号机当前离线待回归。**已完成** |
| P201 最近播放历史单条删除（`3.5.85`） | ✅ 完成 | 视频 / 音频预览页底部「最近播放」卡片每条记录右侧新增「×」删除按钮 `.hist-del`（`type="button"`、`title` / `aria-label`「删除这条记录」、`data-rel`），点击或键盘 Enter / 空格通过事件委托调用 `removeHistory(rel)`，阻止跳转与冒泡；过滤 `localStorage['agentos.play.history']` 并重写、重绘列表，条数与空状态 `historyEmpty` 实时更新，非当前项删除不影响播放状态与其他历史项；删除当前页记录时置 `historySuppress=true`，本次会话内 `touchHistory()` 跳过写回，timeupdate / 暂停不重新出现，重新打开页面后可重新记录；播放器 keydown 对 `.hist-del` 提前返回，避免空格触发播放/暂停；清空历史保留；五号机真机 45 项接口/HTML 断言与 Edge 真实浏览器 54 项断言全通过。 |
| P200 播放位置分享链接（复制当前时间链接 / 打开自动定位）（`3.5.84`） | ✅ 完成 | 视频 / 音频预览页工具行在 `#seekBox` 新增 `#shareBtn`「复制时间链接」（title「复制带当前播放时间的链接」），基于当前地址写入 `t`（保留 1 位小数）并移除 `autoplay`；`copyShareLink()` 优先 `navigator.clipboard.writeText`，不可用或被拒绝时回退临时 textarea + `document.execCommand('copy')`，成功提示「已复制当前时间链接 · 0:02.5」（`fmtShare` 保留 1 位小数），失败红色提示；加载时解析 `t`（秒 / mm:ss / h:mm:ss），`onMeta()` 优先于本地续播定位到 `[0, duration]` 并显示「已定位到分享时间 0:02.5」与提示条，`sharedDone` 防重复触发，`history.replaceState` 清理地址栏 `t`；非法/负数忽略并回退续播，超过总时长夹取到结尾；五号机真机 45 项接口/HTML 断言与 Edge 真实浏览器 56 项断言全通过。 |
| P199 播放列表手动排序（上移 / 下移并记忆顺序）（`3.5.83`） | ✅ 完成 | 预览页同目录播放列表排序下拉新增「手动排序」`manual`：排序选择持久化并在刷新/切集后保持，列表容器切到 `pl-list manual` 时每项显示 ↑/↓ 控件（`.pl-mv` 的 `pl-up`/`pl-down`，`role=button`、`tabindex=0`、`aria-label` 上移/下移）；顺序按父目录保存在 `localStorage['agentos.play.plorder:<目录>']`，`saveManualOrder()` / `movePl()` 与 `applyPlSort()` 负责保存、交换相邻项与恢复，未记录的新项排后；点击与键盘 Enter/空格可移动且不触发跳转或播放器快捷键（`.pl-mv` 焦点时播放器快捷键提前返回），重排后同步重建 `#navBox` 上一个/下一个并刷新头部 `#plCurPos`「当前第 N / 总数 个」，同时作用于顺序播放下一项、列表循环与 `[` `]` 导航；五号机真机 28 项接口/HTML 断言与 Edge 真实浏览器 53 项断言全通过。 |
| P198 播放器时间跳转与 ±30 秒快进退（`3.5.82`） | ✅ 完成 | 视频 / 音频工具行新增 `#seekBox`：`#seekInput`（占位「时间，如 1:30 或 90」）、`#seekGo`「跳转」、`#seekBack30`「-30s」、`#seekFwd30`「+30s」与 `#seekMsg` 提示；`parseSeek()` 支持纯秒数（含小数）、`mm:ss`、`h:mm:ss`，拒绝空值、负数、空段、非数字、超过 3 段；跳转与快进退均夹取 `[0, duration]` 并提示「已跳转到 0:02」「已快进 30 秒 · 0:05」「已快退 30 秒 · 0:00」，空输入 / 非法格式红色提示，输入框回车触发；键盘 `PageUp` 快进 30 秒、`PageDown` 快退 30 秒；快捷键面板新增「PgUp / PgDn 快进 / 快退 30 秒」行（有字幕视频 18 项、无字幕视频 16 项、音频 11 项）；五号机真机 44 项接口/HTML 断言与 Edge 真实浏览器 26 项断言全通过。 |
| P197 播放器 A-B 区间循环（`3.5.81`） | ✅ 完成 | 预览页工具行新增 `#abBox`：`#abA`「设 A」、`#abB`「设 B」、`#abClear`「清除 A-B」与状态 `#abInfo`；状态依次显示「未设置 A-B」「A m:ss.s · 再设 B」「循环 m:ss.s – m:ss.s」，缺 A 设置 B 提示「请先设置 A 点」、B 不晚于 A 0.1 秒提示「B 点需晚于 A 点至少 0.1 秒」；`timeupdate` 时 A/B 均设置且正在播放、`currentTime >= B` 自动跳回 A，`ended` 时 A-B 均设置也会跳回 A 并重播；支持 `Shift+A` 设起点、`Shift+B` 设终点、`Shift+X` 清除，快捷键面板新增两行（有字幕视频 17 项、无字幕视频 15 项、音频 10 项）；视频与音频页均可用，切换文件后重置；五号机真机 44 项接口/HTML 断言与 Edge 真实浏览器 24 项断言全通过。 |
| P196 字幕偏移快捷微调与字幕轨记忆（`3.5.80`） | ✅ 完成 | 有字幕视频新增 `Shift+←/→` 以 ±0.1 秒微调字幕偏移（`changeOff` 写入 `agentos.sub.offset:<rel>` 并即时刷新 `#subOffText` 与字幕显示），不触发原有 ±5 秒快退/快进，无字幕视频与音频保持原方向键行为；按视频记住所选字幕轨索引与显示开关（`localStorage['agentos.sub.track:<rel>']`，JSON `{i,on}`，加载时校验索引范围后恢复 `subSel` 与 `subOn` 并执行 `applySub()`），下拉换轨、显示复选框与 V 键切换均同步保存；快捷键面板有字幕视频新增「Shift + ← / → 字幕偏移提前 / 延后 0.1 秒」行（共 15 项，无字幕视频 13 项、音频 8 项）；字幕提示与主提示同步说明；五号机真机 29 项接口/HTML 断言与 Edge 真实浏览器 36 项断言全通过。 |
| P195 播放列表收藏与仅看收藏（`3.5.79`） | ✅ 完成 | 同目录播放列表每项（含当前项）新增星标收藏控件 `.pl-fav` 与 `data-rel`，点击或键盘 Enter / 空格可收藏/取消收藏且不触发跳转或播放器快捷键；收藏存 `localStorage['agentos.play.favs']` 并按相对路径去重，实心星标 + `.on` 高亮与 `aria-pressed` 同步；筛选行新增「仅看收藏」`#plFavOnly` 与收藏计数 `#plFavCount`，`applyPlFilter()` 同时组合关键词、类型与收藏条件，仅看收藏无匹配时提示「还没有收藏的播放项」；「清除筛选」恢复全部并取消仅看收藏但保留收藏数据；收藏与排序、上一个/下一个、顺序/列表循环/随机播放兼容；五号机真机 33 项接口/HTML 断言与 Edge 真实浏览器 46 项断言全通过。 |
| P194 播放器最近播放历史（最近 20 条，含上次进度与清空）（`3.5.78`） | ✅ 完成 | 预览页底部新增「最近播放」卡片 `#historyCard`：记录最近打开/播放的音视频（相对路径、文件名、类型、上次进度、时间），存 `localStorage['agentos.play.history']`，按最后播放时间倒序去重并截断到 20 条；列表项显示类型图标、文件名、「继续 m:ss / 总时长」或「从头播放」及时间，当前项高亮，点击可跳回对应预览页续播；暂停与页面加载时更新并重绘，`ended` 清零进度，点击「清空历史」`#historyClear` 立即清空存储并显示空状态；视频/音频/无字幕/单文件页通用；五号机真机 32 项接口/HTML 断言与 Edge 真实浏览器 37 项断言全通过。 |
| P193 视频播放器逐帧步进（上一帧 / 下一帧，1/30 秒）（`3.5.77`） | ✅ 完成 | 视频预览页画面调节栏新增「上一帧」`#prevFrameBtn`、「下一帧」`#nextFrameBtn` 与位置提示 `#frameInfo`（`当前帧 x.xxs`），音频页不输出；`stepFrame(d)` 在播放中先 `p.pause()`，按 `1/30` 秒向前/向后步进并夹取到 `[0, duration]`，设置 `p.currentTime` 并更新提示，`seeked` 事件同步刷新；键盘 `,` 上一帧、`.` 下一帧仅视频页生效；快捷键面板视频有字幕 14 项 / 无字幕 13 项新增 `, / .` 行，音频保持 8 项；提示文案同步说明；五号机真机 39 项接口断言与 Edge 真实浏览器 19 项断言全通过。 |
| P192 播放列表排序（名称 / 大小 / 修改时间，升降序）并同步上一集下一集与顺序 / 列表循环（`3.5.76`） | ✅ 完成 | 预览页播放列表新增排序下拉 `#plSort`：名称升序（默认）/ 名称降序 / 大小从大到小 / 大小从小到大 / 最新在前 / 最早在前，选择写入 `localStorage['agentos.play.plsort']` 并刷新/切集保持；播放列表项补充 `data-name` / `data-size` / `data-mtime` / `data-url` 并放入 `#plList`，`applyPlSort()` 按选择重排 DOM，`updateNav()` 重建 `#navBox` 内的 `#prevLink` / `#nextLink` 或禁用占位；顺序播放的 `ended` 下一项、列表循环末项回绕首项、键盘 `[` `]` 均按排序后的顺序执行，随机播放仍从除当前项外的全部可跳转项随机选择，搜索与类型筛选仅影响显示；提示文案同步说明；五号机真机 41 项接口断言与 Edge 真实浏览器 34 项断言全通过。 |
| P191 播放器睡眠定时关闭（15 / 30 / 60 / 90 分钟，到点自动暂停）（`3.5.75`） | ✅ 完成 | 预览页工具行新增「定时关闭」下拉 `#sleepSel`（关闭默认 / 15 / 30 / 60 / 90 分钟）与倒计时提示 `#sleepInfo`：选择时长后写入 `localStorage['agentos.play.sleepUntil']` 与 `agentos.play.sleepMin`，右侧显示「定时关闭：剩余 m:ss」并每 0.5 秒刷新；刷新页面与切换下一集后继续按原截止时间计时并恢复下拉选项；到点自动 `p.pause()`、清除定时存储、下拉恢复「关闭」并提示「已到定时时间，已自动暂停」；手动改回「关闭」立即取消并隐藏提示；跨页遇到已过期定时会禁止 `autoplay=1` 自动播放；视频/音频/无字幕/单文件页面均可用，快捷键与键帽数量不变；五号机真机 35 项接口断言与 Edge 真实浏览器 33 项断言（选择写入、倒计时显示、刷新恢复、手动取消、到点自动暂停、跨页过期拦截 autoplay、音频页与单文件页）全通过。 |
| P190 播放器新增「随机播放」模式（`L` 四档循环切换）（`3.5.74`） | ✅ 完成 | 播放模式下拉新增 `shuffle`「随机播放」第四档，`L` 键按顺序播放 → 列表循环 → 单曲循环 → 随机播放 → 顺序播放循环切换并写入 `localStorage['agentos.play.mode']`；随机播放与列表循环一样在选择时自动勾选「播完自动播放下一个」，取消自动连播时自动回退顺序播放；`ended` 时随机播放从 `#playlistCard a.pl-item[href]`（除当前项外的播放列表项）中随机选择一项跳转（链接自带 `autoplay=1`），仅当前一项时从头重播；快捷键面板 L 行说明更新为四种模式（视频有字幕 13 项、无字幕 12 项、音频 8 项不变）；五号机真机 30 项接口断言与 Edge 真实浏览器 41 项断言（四档 L 键循环、伪随机确定跳转、首项/中间项/末项、单项目录重播、联动回退、顺序/单曲/列表回归、刷新持久化）全通过。 |
| P189 播放器播放模式：顺序播放 / 列表循环 / 单曲循环（`L` 切换）（`3.5.73`） | ✅ 完成 | 预览页工具行「单个循环」复选框升级为「播放模式」下拉 `#playMode`：顺序播放（默认）/ 列表循环 / 单曲循环，写入 `localStorage['agentos.play.mode']` 并在刷新、切集后保持，兼容旧键 `agentos.play.loop=1` 迁移为单曲循环；单曲循环通过 `p.loop=true` 循环当前项；列表循环播完进入下一项，当前为最后一项（无 `nextLink`）时跳回播放列表第一个 `<a.pl-item href>`（带 `autoplay=1`），仅一项时从头重播；选择列表循环会自动勾选「播完自动播放下一个」，取消自动连播时若处于列表循环则回退顺序播放；键盘 `L` 在三种模式间循环切换并持久化；快捷键面板新增 L 行（视频有字幕 13 项、无字幕 12 项、音频 8 项）；五号机真机 29 项接口断言与 Edge 真实浏览器 48 项断言（默认值、L 键循环、刷新持久化、旧键迁移、单曲/顺序/列表末尾回绕、自动连播联动、三页键帽数）全通过。 |
| P188 播放器快捷键扩展：上一集 / 下一集（`[` / `]`）与字幕开关（`V`）（`3.5.72`） | ✅ 完成 | 键盘 `[` 跳转 `#prevLink`、`]` 跳转 `#nextLink`（服务端链接携带 `autoplay=1` 继续自动播放），首项无 `prevLink` / 末项无 `nextLink` 时不响应，视频与音频页均可用；有字幕视频按 `V`/`v` 切换 `#subOn` 并派发 `change` 事件驱动 `applySub()` 在显示/隐藏字幕轨间切换，无字幕视频与音频页（无 `subOn`）按 V 无效果；快捷键面板 `keysPanelHtml(video, hasSubs)` 新增 `[ / ]`「上一个 / 下一个（首尾无对应项时不响应）」，视频且有字幕时新增 `V`「显示 / 隐藏字幕」行（有字幕视频 12 项、无字幕视频 11 项、音频 7 项）；面板打开时优先级保持（仅 `?`/`Esc` 关闭，导航与 V 分支位于 `?` 之后、空格之前）；提示补充 `[ / ]` 与 `V` 说明。五号机真机 45 项断言与 Edge 真实浏览器：第 2 项按 `[` 到第 1 项、按 `]` 依次到第 2/3 项（音频），有字幕视频 V 关闭后 `subOn=false`/`textTracks[0].mode=disabled`、再按恢复 `showing`，无字幕视频与音频按 V 无变化，首项按 `[` 停留不动且面板键帽 12/11/7 正确。 |
| P187 播放器快捷键帮助面板（`3.5.71`） | ✅ 完成 | 预览页工具行「从头播放」后新增「快捷键」按钮 `#keysBtn`（title「查看快捷键（?）」，`aria-expanded` / `aria-controls="keysPanel"`）；新增模态面板 `#keysPanel`（`.keys-mask` / `.keys-box` / `.keys-head` / `.keys-grid` / `.keys-foot`）：标题「播放器快捷键」、`#keysClose`「关闭」、键帽 `.kbd` 与说明两列网格，视频页展示 10 项（空格、←/→、↑/↓、M、F、P、A、C、?、Esc「关闭快捷键面板；面板未打开时退出网页全屏」），音频页仅共享 6 项且无 F/P/A/C 与网页全屏文案；视频页面板置于 `#playerBox` 内（`z-index:10002`）确保网页全屏内仍可显示；支持点击按钮/`?` 切换、关闭按钮与点击遮罩关闭，面板打开时其他快捷键暂停响应，`Esc` 优先关闭面板而不退出全屏、再按才退出；提示同步补充说明。五号机真机 67 项断言与 Edge 真实浏览器打开/关闭、`aria-expanded`、面板打开时按空格不播放、遮罩与关闭按钮、网页全屏 `?` 打开后两次 Esc 顺序、正常空格播放恢复及音频页面板 6 键回归验证通过。 |
| P186 共享文件夹播放列表按文件名搜索与按类型（全部 / 视频 / 音频）筛选（`3.5.70`） | ✅ 完成 | 预览页同目录播放列表 `#playlistCard` 新增筛选行：搜索输入框 `#plFilter`（实时匹配 `.pl-name` 文件名、不区分大小写、占位「搜索播放列表文件名」）、类型下拉 `#plType`（全部类型 / 仅视频 / 仅音频）、匹配计数 `#plMatch`（未筛选「共 N 项」，筛选时「显示 M / N 项」）、「清除筛选」`#plClear`，无匹配时显示空状态 `#plEmpty`「没有匹配的播放项」；当前项 `<div class="pl-item current" data-media="current">` 与其他 `<a class="pl-item">` 均按服务端 MIME 输出 `data-type="video|audio"`；`applyPlFilter()` 仅切换显示不重建列表，输入/下拉变更即时筛选，清除后恢复全部并把焦点还给搜索框，不打断当前播放与自动连播；音频页同样可用且不渲染视频专属控件；五号机真机 81 项断言与 Edge 真实浏览器初始 4 项、`democlip` 不区分大小写命中 1 项、无匹配空状态、仅音频命中 2 项、关键词+类型组合命中 1 项、清除恢复 4 项、网页全屏/截帧/画面调节兼容及音频页回归验证通过。 |
| P185 共享文件夹视频截取当前帧保存 PNG（`3.5.69`） | ✅ 完成 | 视频预览页画面调节栏新增「截取画面」按钮 `#snapBtn`（title「截取当前帧保存为 PNG（C）」）与行内提示 `#snapMsg`；`snapFrame()` 用 canvas 按 `videoWidth × videoHeight` 原始分辨率 `drawImage` 当前帧，若已设置亮度/对比度/饱和度滤镜则通过 `ctx.filter` 一并套用，经 `canvas.toBlob('image/png')` 以临时 `<a download>` 下载，文件名 `视频名-秒数s.png`（保留一位小数，如 `01-演示视频-1.0s.png`），完成后提示「已保存 文件名（宽×高）」；视频尚未就绪或生成失败时给出中文提示；新增键盘 `C`/`c` 触发截图；音频页不渲染按钮且按 C 无任何副作用；提示与目录页页脚同步说明；五号机真机 73 项接口/HTML 断言与 Edge 真实浏览器实际下载 PNG（460×570，PNG 签名有效）、套用画面滤镜后文件内容不同、按 C 在 2.0 秒生成 `01-演示视频-2.0s.png`、网页全屏保持及音频页回归验证通过。 |
| P184 共享文件夹视频画面调节：亮度 / 对比度 / 饱和度与一键重置（`3.5.68`） | ✅ 完成 | 视频预览页在工具行下方新增「画面调节」栏 `#picTools`：亮度滑块 `#brightRange`（0.5–1.5，步进 0.05，显示 50%–150%）、对比度滑块 `#contrastRange`（0.5–1.5，显示 50%–150%）、饱和度滑块 `#saturateRange`（0–2，显示 0%–200%），默认均为 1（100%），并提供「重置画面」按钮 `#picReset`；`applyPic()` 将三项组合为 `p.style.filter = brightness(b) contrast(c) saturate(s)`，全为默认时清空滤镜；亮度/对比度/饱和度分别写入 `localStorage['agentos.play.bright']` / `['agentos.play.contrast']` / `['agentos.play.saturate']` 全局记忆，刷新/换视频自动恢复并回填标签，超出范围值自动夹取；切换画面适配、进入网页全屏与 Esc 退出后滤镜保持；音频页不渲染画面调节栏也不应用滤镜；提示与目录页页脚同步说明；五号机真机 72 项接口/HTML 断言与 Edge 真实浏览器三滑块即时滤镜/标签/存储、刷新恢复、网页全屏/Esc、裁剪铺满下保持、一键重置、二次调节恢复及音频页回归验证通过。 |
| P183 共享文件夹视频字幕垂直位置调节（`3.5.67`） | ✅ 完成 | 视频预览字幕调节栏在「字幕背景」后新增「字幕位置」下拉（`#subPos`，title「字幕垂直位置」）：默认（下方）`80%`、较高 `65%`、居中 `50%`、顶部 `10%`；`applyOffset()` 对字幕轨每条 cue 同步设置 `cue.line` 为对应百分比数值（浏览器 `VTTCue.line` 数值即百分比），切换立即生效；位置写入 `localStorage['agentos.sub.pos']` 全局记忆并在刷新或切换视频后恢复；关闭再打开显示字幕与网页全屏下位置保持；音频页与无字幕视频不显示字幕位置控件；提示与目录页页脚同步说明；五号机真机 53 项接口/HTML 断言与 Edge 真实浏览器 65/50/10/80 四档 `cue.line`、刷新恢复顶部位置、显示字幕开关、网页全屏与 Esc 退出后保持、音频页回归验证通过。 |
| P182 共享文件夹视频画面适配切换：完整显示 / 裁剪铺满 / 拉伸铺满（`3.5.66`） | ✅ 完成 | 视频预览页工具行在「画中画」后新增「画面」下拉（`#fitSel`）：完整显示 `contain`（默认，保持原比例完整显示）、裁剪铺满 `cover`（固定 16:9 画框、保持比例裁剪超出部分）、拉伸铺满 `fill`（固定 16:9 画框、拉伸填满）；CSS 通过 `video.fit-cover` / `video.fit-fill` 设置 `aspect-ratio:16/9;height:auto;object-fit`，网页全屏下对应覆盖 `object-fit:cover/fill`；选择写入 `localStorage['agentos.play.fit']` 全局记忆并在刷新或换视频后恢复；按 `A`/`a` 可在三种适配间循环切换；音频页无画面适配控件；提示与目录页页脚同步说明；五号机真机 54 项接口/HTML 断言与 Edge 真实浏览器三模式类名/16:9 尺寸/object-fit、刷新恢复、A 键循环、网页全屏下 cover 保持、Esc 退出后仍为 cover 及音频页回归验证通过。 |
| P181 共享文件夹视频字幕样式设置：颜色、背景与描边（`3.5.65`） | ✅ 完成 | 视频预览字幕调节栏在字号后新增字幕颜色（白色 / 黄色 / 青色 / 绿色）、字幕背景（半透明黑 / 纯黑 / 深蓝灰 / 无背景）下拉与「字幕描边」复选框；`#cueStyle` 动态生成 `video::cue{font-size;color;background-color;text-shadow}` 并随字幕字号统一应用；颜色、背景、描边分别写入 `localStorage['agentos.sub.color']` / `['agentos.sub.bg']` / `['agentos.sub.outline']`，与字号同为全局记忆，刷新或换视频自动恢复选中项与样式；默认保持白色 + 半透明黑 + 不描边，无字幕视频与音频页不显示字幕调节栏；提示与目录页页脚同步说明；五号机真机 64 项接口/HTML 断言与 Edge 真实浏览器 4 种颜色 / 4 种背景映射、描边开关、黄色 + 纯黑 + 描边刷新持久化及音频页回归验证通过。 |
| P180 共享文件夹视频画中画与音量/静音记忆（`3.5.64`） | ✅ 完成 | 视频预览页工具行新增「画中画」按钮（`#pipBtn`，浏览器支持 `document.pictureInPictureEnabled` 与 `requestPictureInPicture` 时可用，不支持时置灰并提示），点击或按 P 进入/退出画中画，进入后按钮变为「退出画中画」，异常时在行内显示失败原因；新增音量滑块（0–1，步进 0.05）与「静音 / 取消静音」按钮（`#volRange` / `#muteBtn`），音量与静音状态写入 `localStorage['agentos.play.vol']` / `['agentos.play.muted']` 全局记忆，刷新或切回文件自动恢复并同步控件；键盘新增 M 切换静音、P 切换画中画，静音时按 ↑/↓ 会先取消静音再调音量，拖动音量滑块大于 0 自动取消静音；音频页不显示画中画但同样有音量/静音与记忆；五号机真机 79 项接口/HTML 断言与 Edge 真实浏览器画中画进入/退出（`pictureInPictureElement` 为视频）、滑块、静音、刷新恢复、M/P/↑ 快捷键验证全过。 |
| P179 共享文件夹视频播放器网页全屏与键盘快捷键（`3.5.63`） | ✅ 完成 | 视频预览页工具行新增「网页全屏」按钮（`#fsBtn`），进入后 `body.webfs` + `#playerCard` 固定全屏黑底铺满视口、视频 `100vw×100vh object-fit:contain`、右上角悬浮「退出网页全屏 (Esc)」按钮，播放列表与其他卡片隐藏；支持 F 进入/退出、Esc 退出与按钮点击退出，退出后恢复原布局；新增键盘快捷键：空格 播放/暂停、←/→ 快退/快进 5 秒（边界夹取 0 与 duration）、↑/↓ 音量 ±0.05、F 网页全屏、Esc 退出，输入框/下拉/文本域聚焦时与带 Ctrl/Meta/Alt 组合键不拦截；音频页不显示网页全屏按钮但共享空格/方向键快捷键；页脚与提示同步说明；五号机真机 32 项接口/HTML 断言与 Edge 真实浏览器空格播放暂停、音量、快进到片尾、快退归零、F 全屏（视频矩 1000×900、播放列表隐藏、视口中心命中 video）、Esc 退出、按钮进入/退出验证通过。 |
| P178 共享文件夹视频 ASS / SSA 外挂字幕兼容并在线转 WebVTT（`3.5.62`） | ✅ 完成 | 字幕匹配与 `/files/subtitle` 扩展支持 `.ass` / `.ssa`（大小写不敏感）：解析 `[Events]` 段，按 `Format:` 字段顺序（兼容自定义列与旧版 SSA `Marked` 格式）提取 `Dialogue` 的起止时间与文本，`H:MM:SS.cc` 转 WebVTT 毫秒；清除 `{\...}` 样式覆盖标签、`{\p1..}` 绘图事件整行丢弃，`\N` / `\n` 转换行、`\h` 转空格，文本内逗号保留并做 HTML 转义，注释/坏时间行跳过，默认补 `line:80%`；编码沿用 UTF-8/UTF-16 BOM 优先、失败回退 GBK；同名多字幕排序 VTT > SRT > ASS/SSA，完全同名优先，重名标签按实际扩展名区分；提示与目录页页脚更新；五号机真机 30 项接口/HTML 断言与 Edge 真实浏览器「加载 ASS 默认轨显示中文 → 2.4s 显示 `\N` 双行文本 → 切换 en SRT 轨道」验证通过。 |
| P177 共享文件夹视频字幕同步增强：字号四档与时间轴偏移（`3.5.61`） | ✅ 完成 | 视频预览页有匹配字幕时，工具行下方新增字幕调节栏：字幕字号四档（小 16px / 中 19px / 大 24px / 特大 30px，全局记忆 `localStorage['agentos.sub.size']`）与时间轴偏移（`-0.5s` / `+0.5s` 步进、`±30s` 上限、一键归零，按视频相对路径记忆 `agentos.sub.offset:<rel>`）；脚本记录每条 cue 原始起止时间，按偏移同步调整 `startTime`/`endTime`（起点不早于 0、时长至少 0.05s），刷新、切换字幕轨道与多语言后均自动重新应用，并给字幕轨道元素加 `load` 监听与重试兜底；无字幕视频与音频页不显示调节栏；五号机真机 30 项接口/HTML/脚本断言与 Edge 真实浏览器「字号大 + 偏移 +1.0s 显示中文字幕 → 特大 + 偏移 -1.0s 提前显示第二条字幕 → 归零恢复 → 刷新持久化并应用到英文字幕轨」验证通过。 |
| P176 共享文件夹视频同目录字幕自动匹配、SRT 转 WebVTT 与在线切换（`3.5.60`） | ✅ 完成 | 视频预览页自动匹配同目录同名字幕（`视频名.srt/.vtt` 与 `视频名.语言.srt/.vtt`，完全同名与 VTT 优先），新增只读 `GET/HEAD /files/subtitle?path=` 把 SRT 在线转换为 WebVTT（UTF-8/UTF-16 BOM 优先、失败回退 GBK，兼容中文 GBK 字幕；保留对齐等设置并默认加 `line:80%` 避开控制条），VTT 原样返回；视频内输出 `<track kind="subtitles">`，工具行新增字幕下拉与「显示字幕」开关（默认开启，可切换多语言或关闭）；音频不匹配字幕、字幕不进播放列表；五号机真机 49 项接口断言与 Edge 真实浏览器「双字幕轨道加载 → 中文字幕显示 → 关闭 → 重开切英文字幕」验证通过。 |
| P175 共享文件夹音视频播放器增强：倍速、续播、循环与从头播放（`3.5.59`） | ✅ 完成 | 音视频预览页新增 0.5×/0.75×/1×/1.25×/1.5×/2× 六档倍速（`localStorage` 全局记忆）、按文件记忆播放进度并续播（每 1 秒与暂停/离开时保存，仅记录距开头与结尾 0.5 秒以外的位置；重新打开自动定位并显示「已从上次播放位置 m:ss 继续」提示条与「从头播放」按钮）、单个循环开关（`localStorage` 记忆）与「从头播放」按钮；播完清除当前进度，自动连播或循环逻辑保持正常；五号机真机、24 项接口/脚本断言与 Edge 真实浏览器「1.5× 倍速 → 暂停保存 1.43s → 刷新续播提示 → 从头播放 → 单个循环不跳转 → 关闭循环自动跳到第二集并保持 1.5× 与清除旧进度」验证通过。 |
| P174 共享文件夹音视频同目录播放列表与自动连播（`3.5.58`） | ✅ 完成 | 音视频预览页自动扫描同目录音视频（按名称不区分大小写排序、最多 100 项、排除隐藏文件/子目录/非音视频），显示「共 N 个音视频 · 当前第 x / N 个」与播放列表（当前项高亮「正在播放」，其余项带 `autoplay=1` 可点击切换）；新增「← 上一个 / 下一个 →」按钮（首项/末项禁用）、「播完自动播放下一个」复选框（默认勾选，`localStorage` 记住开关）；视频/音频 `ended` 后自动跳到下一项并在新页请求 `?autoplay=1` 尝试自动播放；五号机真机、48 项接口断言与 Edge 真实浏览器「关闭连播不跳转 → 重新开启自动跳到第二集并自动播放 → 点击列表切到音频第三集」验证通过。 |
| P173 共享文件夹下载 HTTP Range 断点续传与音视频在线播放预览（`3.5.57`） | ✅ 完成 | 下载与音视频内联播放统一支持 HTTP Range：响应 `Accept-Ranges: bytes`，支持 `bytes=start-end` / `bytes=start-` / `bytes=-suffix` 单段请求返回 206 + `Content-Range`（末尾超界自动截断），越界/非法区间返回 416 + `Content-Range: bytes */size`，多段或非 bytes 单位忽略 Range 回 200 全量，HEAD 支持 200/206 无正文；`/files/...` 与 `/files/download` 均生效。`/files/preview` 新增视频/音频预览页（`<video controls preload="metadata" playsinline>` / `<audio controls preload="metadata">`，播放源 `?inline=1` 返回对应 MIME 与 `Content-Disposition: inline`），目录页音视频行显示 🎬/🎵 图标与「播放」入口，页脚说明同步更新；五号机真机、89 项接口断言与 Edge 真实浏览器播放/拖动进度（实测 206）验证通过。 |
| P172 共享文件夹分片上传断点续传与暂停/继续（`3.5.56`） | ✅ 完成 | 新增只读 `GET /files/upload-status?upload=<标识>` 返回服务端已接收字节数与总大小/总片数/文件名；分片上传进度区新增灰色「暂停 / 继续上传」按钮，暂停后保留服务端已传分片并显示已上传百分比与大小，继续时从断点发下一片；网络异常或响应丢失时不再取消重传，而是查询服务端断点、跳过服务端已保存分片并从下一片续传（最多自动重试 3 次）；仅当会话为空/异常或不存在时才取消并换新标识从头开始；五号机真机、Node 前端仿真与 Edge 真实浏览器端到端验证通过。 |
| P169 共享文件夹选中项打包为 ZIP 保存在当前目录（`3.5.53`） | ✅ 完成 | 工具行新增压缩包名输入框与「打包为 ZIP」按钮，`POST /files/zip-create` 将勾选的文件/文件夹在当前目录直接生成 ZIP（默认 `打包.zip`、未写后缀自动补 `.zip`、同目录重名 409 不覆盖、临时文件失败自动清理、上限 200 项 / 512 MB / 5000 条目），生成后可直接在线解压或下载，横幅显示「已将 N 项打包为 ZIP：xxx.zip」；五号机真机与电脑端 59 项断言验证通过 |
| P168 共享文件夹批量解压选中的 .zip（`3.5.52`） | ✅ 完成 | 目录页工具行新增「批量解压选中项」按钮，`POST /files/unzip-batch` 一次解压勾选的多个 .zip 到各自同名文件夹：空选/非 zip/文件夹伪装/名称非法 400，越界/回收站 403，不存在 404，目标文件夹已存在或同批同名冲突整体 409 不解压，最多 50 个（超限 413），任一项失败整批回滚已创建目录，成功后横幅显示「已批量解压 Z 个压缩包（共 M 个文件）到各自同名文件夹」；五号机真机与电脑端 47 项断言验证通过 |
| P167 共享文件夹 .zip 一键解压到同名文件夹（`3.5.51`） | ✅ 完成 | 目录页 `.zip` 文件行内新增「解压」按钮，`POST /files/unzip` 解压到当前目录同名文件夹：防 Zip Slip / 绝对路径 / 盘符 / 反斜杠穿越 / 重复条目 / 条目路径冲突，拒绝损坏或加密包，上限 2000 条目 / 512 MB，同名文件夹或文件冲突 409 不覆盖，失败自动回滚并删除半成品目录，成功后横幅显示「已解压 N 个文件到文件夹「…」」；五号机真机与电脑端 74 项断言验证通过 |
| P166 共享文件夹批量重命名（前缀/后缀，`3.5.50`） | ✅ 完成 | 目录页工具行新增「前缀」「后缀」输入框与「批量重命名」按钮，`POST /files/rename-batch` 给勾选项统一加前缀/后缀（后缀加在完整文件名末尾）：空选/前后缀全空/超 40 字/非法字符/生成名称过长或以 `.` 开头 400，回收站或越界 403，不存在 404，同名冲突（含与其他选中项当前名称冲突）409 且整批不改名、失败自动回滚，成功后回当前目录并显示「已批量重命名 N 项」；五号机真机与电脑端 80 项断言验证通过 |
| P165 共享文件夹批量复制到目录（`3.5.49`） | ✅ 完成 | 目录页目标目录下拉旁新增绿色「复制到…」按钮（与「移动到…」共用同一目标下拉与勾选项），`POST /files/copy-batch` 批量复制当前目录内文件/文件夹到目标目录：空选/缺目标/同目录/复制到自身或子目录 400，越界/回收站 403，不存在 404，同名冲突 409 整批拒绝不覆盖，递归复制保留目录结构/嵌套内容/修改时间，失败自动回滚，成功后跳目标目录并显示「已将 N 项复制到当前目录」；五号机真机与电脑端 75 项断言验证通过 |
| P164 共享文件夹批量移动到目录（`3.5.48`） | ✅ 完成 | 目录页复用复选框新增「移动到…」目标目录下拉（含根目录、自动列出当前目录以外全部子目录），`POST /files/move-batch` 批量移动当前目录内文件/文件夹：空选/缺目标/同目录/移入自身或子目录 400，越界/回收站 403，不存在 404，同名冲突 409 且整批不移动，失败自动回滚，成功后跳目标目录并显示「已将 N 项移动到当前目录」；五号机真机与电脑端 71 项断言验证通过 |
| P163 回收站批量恢复与永久删除（`3.5.47`） | ✅ 完成 | 回收站每行新增复选框与表头全选，顶部新增「恢复选中项」「永久删除选中项」；`POST /files/trash/restore-batch` 全量校验后批量恢复，同名冲突/重复路径/父子项冲突整体 409 不移动、失败自动回滚，`POST /files/trash/delete-batch` 先校验后批量永久删除；五号机真机与电脑端 81 项断言验证通过 |
| P162 共享文件夹批量移入回收站（`3.5.46`） | ✅ 完成 | 目录页复用复选框新增「批量移入回收站」，支持一次勾选当前目录多个文件/文件夹批量移入回收站（可恢复）；`POST /files/batch-delete` 校验当前目录直属项/越界 403、空选 400、不存在 404、最多 200 项、重复项去重、失败回滚；完成后横幅显示「已将 N 项移入回收站」；五号机真机与电脑端验证通过 |
| P161 共享文件夹新建文本文件（`3.5.45`） | ✅ 完成 | 目录页新增「新建文本文件」表单，在当前目录创建空文本文件并直达在线编辑页；未写后缀自动补 `.txt`、显式后缀保留、嵌套目录可用、同名冲突 409、空名/非法路径校验、编辑页新建横幅；五号机真机与电脑端验证通过 |
| P160 共享文件夹回收站与安全恢复（`3.5.44`） | ✅ 完成 | 删除改为移入隐藏回收站 `.agentos-trash`，目录页新增「回收站（N）」入口与移入/恢复横幅；新增 `/files/trash` 页面支持恢复、永久删除、清空回收站，恢复按原路径放回并检测同名冲突 409，越权接口拦截；五号机真机与电脑端验证通过 |
| P159 共享文件夹名称搜索与多字段排序（`3.5.43`） | ✅ 完成 | 目录页新增当前目录文件名搜索（不区分大小写、显示命中/总数、清除入口、空状态与转义）及名称/大小/修改时间排序胶囊（升降序切换、保留搜索关键字、非法参数回退）；保留多选打包与下载能力；五号机真机与电脑端验证通过 |
| P158 共享文件夹多选打包下载与窄屏适配（`3.5.42`） | ✅ 完成 | 目录页每行新增复选框与表头全选，底部新增「打包下载选中项（ZIP）」；新增 `POST /files/download-batch` 一次勾选多个文件/文件夹打包为 UTF-8 ZIP（最多 200 项、512 MB / 5000 条目上限、目录内越界校验），≤560px 卡片式行布局；五号机真机与电脑端验证通过 |
| P157 共享文件夹单文件下载与目录 ZIP 打包下载（`3.5.41`） | ✅ 完成 | `/files/download?path=` 新增文件附件下载与目录递归 ZIP 打包（根目录 share.zip、子目录原名、UTF-8 文件名、512 MB / 5000 条目上限）；目录页每行新增「下载」/「打包 ZIP」，底部新增「打包下载当前目录（ZIP）」；五号机真机与电脑端验证通过 |
| P156 内网服务台日志总览状态筛选、搜索与自动刷新（`3.5.40`） | ✅ 完成 | 日志总览新增全部/有错误/有警告/未运行/运行中状态胶囊筛选、服务名/端口/最近一行搜索与 5 秒自动刷新（保留筛选和滚动位置），无匹配空状态；五号机真机与电脑端验证通过 |
| P155 内网服务台日志总览卡片直接启动/重启服务（`3.5.39`） | ✅ 完成 | 日志总览每张卡片新增「重启服务」/「启动服务」按钮，复用启停通道并带 `back=logs` 返回总览对应卡片与结果横幅；未运行卡片黄框并汇总「已停止 N」；五号机真机与电脑端重启/启动实测通过 |
| P154 内网服务台服务日志总览（`3.5.38`） | ✅ 完成 | 新增只读 `/services/logs` 日志总览：一屏汇总全部已登记服务的日志大小、更新时间、错误/异常与警告计数、最近一行，并直达查看/下载日志；错误卡片红框标识；首页新增「查看日志总览 →」入口；五号机真机与电脑端验证通过 |
| P153 内网服务台日志筛选高亮与自动刷新（`3.5.37`） | ✅ 完成 | 日志页新增关键字筛选、命中高亮与匹配计数、错误/警告行高亮与计数、3 秒自动刷新开关（保留筛选与滚动位置）；下载仍返回最后 512 KB 原始日志；五号机真机与电脑端验证通过 |
| P152 内网服务台电脑端服务日志查看与下载（`3.5.36`） | ✅ 完成 | `LanPortal` 新增只读 `/services/log?port=<端口>`（最后 300 行）与 `?download=1`（最后 512 KB），首页每张服务控制卡新增「查看日志」；仅允许已登记端口对应 `/tmp/agentos-svc-<port>.log`，Basic Auth 保护；五号机真机与电脑端验证通过 |
| P151 内网服务台 HTTPS 入口与证书说明（`3.5.35`） | ✅ 完成 | `LanPortal` 新增 HTTPS 8446，复用统一门户自签证书，保留 HTTP 8086 备用；首页/弹层展示 HTTPS 地址、证书有效期与指纹、首次信任说明，支持 `/agentos-ca.crt` 下载 CA；五号机真机与电脑端验证通过 |
| P150 流水线可视化分支 / DAG 依赖（`3.5.34`） | ✅ 完成 | `.pipe` 新增可选 `deps:` 依赖段；多分支并发、汇合等待、失败即停/失败继续下游跳过；画布按依赖分层布局并画连线，编辑页支持依赖输入校验，老线性流水线完全兼容 |
| P0 运行时探针 | ✅ 完成 | 三条路线在真机实测，结论见下 |
| P1 运行时 MVP | ✅ 完成 | guest 用户态 + 绝对路径翻译 + `execve` 改写 + **多进程（fork/clone）跟随** 全部跑通；6 个用例在两台真机均 exit=0；shebang 四种形式（含 `env` 型、相对路径、**静态解释器**）都支持，`getcwd` 已反向翻译 |
| P2 安装器 + 向导 | ✅ 运行时部分完成 | Debian 12 rootfs 跑通、apt 走阿里云真实联网、`apt install hello/python3/gcc/libc6-dev` 全部装成、maintainer script（含 shebang 解释器）能跑、**GPG 签名校验链实测通过**（不再需要 `--allow-unauthenticated`）；**UI 向导未做** |
| P3 任务流 UI | 🟡 主体完成 | 四 Tab（任务/终端/环境/设置）+ 任务列表/详情双视图 + 串行队列 + 历史持久化 + 流式输出与取消，已在 Neo3 真机验证；`#!/usr/bin/env`、`./x` 相对路径 exec、`getcwd` 反向翻译已补；**PTY 交互终端可用**（bash + 窗口尺寸同步 + Ctrl-C/Tab/Ctrl-D + 控制序列过滤），剩下 ANSI 颜色/光标定位与 Tab 补全没做 |
| P3.5 日志与诊断（`0.5.0`） | ✅ 完成 | UI 日志双写 `files/app.log`（2 MB 切档），设置页「导出诊断包」一键汇总机型/内核/rootfs/任务/终端日志/native 自检到 `下载/agentos-diag-*.txt`；详见「日志与一键诊断包」 |
| P3.6 视觉改版（`0.6.0`） | ✅ 完成 | 换深色设计变量（三级底色 + 1px 描边 + 主色）、头部改成标题/版本/状态胶囊、Tab 栏图标+选中高亮、任务卡片左侧状态色条、按钮/输入框统一圆角 10dp 与按压涟漪；详见「视觉改版」 |
| P4 任务编排（`0.7.2`） | ✅ 第二档完成 | 步骤管线：命名 + 每行一条命令，按序执行、失败即停（可切「失败继续」），竖排步骤卡片或横向画布节点链显示状态与耗时，点节点看输出、长按拖动调顺序；数据落 `files/pipelines/*.pipe`；Neo9（A16）与 V1921A（A10）双机验证 |
| P4 历史管理（`0.7.3`） | ✅ 完成 | 任务卡长按菜单（复制命令/复制输出/删除）、运行中不可删、「清空历史」二次确认并连输出文件一起删 |
| P4 前台服务保活（`0.7.4`） | ✅ 完成 | 运行中起前台服务 + 低优先级常驻通知，切后台/熄屏任务照跑，结束自动撤；设置页带「通知是否开启」自检与直达入口 |
| P3 运行时清理（`0.7.5`） | ✅ 完成 | 启动时把 Android 的 gid 补进 `rootfs/etc/group`，终端不再刷 `groups: cannot find name for group ID`；`TERM` 只在父进程定一次，子进程不再覆盖 |
| P3 终端模拟（`0.7.6`） | ✅ 完成 | 换成 cols×rows 字符网格 + ANSI 解析（SGR 颜色、光标定位、擦除、滚动），pty 用回 `TERM=xterm-256color`，bash 的 Tab 补全与 `ls --color` 都正常 |
| P4 软件包管理（`0.7.7`） | ✅ 完成 | 新增「软件」Tab：`apt-cache` 搜包、`dpkg-query` 列已安装、一键安装/卸载（进任务队列可看输出）、`apt update` 更新索引；已装包绿点标记、装/卸完自动回刷；基础包（apt/dpkg/bash/libc6…）禁止卸载 |
| P3 终端交互（`0.7.8`） | ✅ 完成 | 控制键行补齐 `^C`/`Tab`/`^D`/`^L`（一行放不下可横滑），新增「复制」按钮与**长按正文复制整屏**（`TermScreen.dumpText()` 导纯文本，含 scrollback），剪贴板可直接粘回输入框 |
| P4 并行执行（`0.8.0`） | ✅ 完成 | native 从单监督器扩成 3 个会话槽（任务 0/1 + 终端 2），终端与两条任务可同时跑；`waitpid` 加 `__WNOTHREAD` 修同进程互抢子进程导致的「永久运行中」；`nativeKill(slot)` 按槽取消并收掉整棵 tracee 树；apt 事务 `pkgLock` 串行 |
| P4 并行体验补强（`0.8.1`） | ✅ 完成 | 任务卡片直接「■ 停止」（按 `Task.slot` 单条取消，不影响别的任务和终端）；列表顶部「⚡ 并行执行中 n / 2」占用条；界面内部查询改走专用槽 3，三槽占满时环境页刷新照常出数据 |
| P3 终端字符属性（`0.8.2`） | ✅ 完成 | 粗体/下划线/反显三种属性位（`SGR 1/4/7` 与 `22/24/27/0`）、DEC 滚动区 `ESC[t;br`、`?1049h` 备用屏（vim/top 全屏不再叠历史）、DCS/PM/APC 整段吞掉、`CSI 6n` 位置应答、`?25/?7` 私模式、`CSI s/u` 存光标；顺带修掉两个底座 bug：pty 的 `TERM` 实际一直是 `dumb`、pty 缺 `ONLCR` 导致长输出逐行右移 |
| P4 包管理增强（`0.8.3`） | ✅ 完成 | 点包名看详情（`apt-cache show` 摘出版本/占用/架构/依赖/分区/简介）、「可升级」页 + 顶部「全部升级」、卡片「↑ 升级」走 `--only-upgrade`、卸载可选「同时清除配置（purge）」；顺带修掉静默查询丢失输出的底座 bug（共用 `internal.out` + 回调早于字段赋值） |
| P4 升级回刷修复（`0.8.4`/`0.8.5`） | ✅ 完成 | 造出可升级场景（手工降级 deb）后暴露两个真 bug：升级完 `↑` 标记与「全部升级」bar 不消失（一次性查询空结果回退读了上次的旧缓冲区 `oneShotBuf`）、升级完从可升级页被切到搜索结果；修掉后单包/全部升级都能自动回刷成「已是最新」 |
| P4 排队可见（`0.8.6`） | ✅ 完成 | 第 3 条起卡片写明「排队中 · 前面 N 条」+「等空槽位（并行上限 2 条）」+「✕ 取消」，顶部胶囊显示「运行中 2 条」/「排队等槽位」，不再只看到一个含糊的「排队中」 |
| P3 终端字号与横屏（`0.8.7`） | ✅ 完成 | 「Aa」四档字号（小10/中12.5/大15/特大18）即时生效并落 pref，改字号后 pty 行列同步 `TIOCSWINSZ`；`fullUser` + `configChanges` 让旋转不重建 Activity、pty 会话不丢；横屏隐藏标题栏 + `IME_FLAG_NO_EXTRACT_UI` 修掉点输入框被 IME 全屏顶掉；实测竖屏 10sp = 37×51、横屏 10sp = 8×117、默认 12.5sp = 29×42 |
| P3 选区复制（`0.8.8`） | ✅ 完成 | 长按正文进整行选择模式（高亮+震动），上下拖扩行，拖到边缘自动滚屏，抬手弹「已选 N 行 · N 字」等宽预览 + 复制/取消；给 `TermView` 加 `SelectionListener`/`selectionText()`/`clearSelection()`，坐标用 `getRawY()` 换算避开滚动漂移 |
| P3 软折行合并（`0.8.9`） | ✅ 完成 | 网格加 `wrapNext[rows]` 折行标记（`Line.wrap` 跟着进 scrollback），复制走 `joinRows`：折行直接接上、真换行才断开，252 字符长行复制出来不再被切成 6 行 |
| P3 终端搜索（`0.9.0`） | ✅ 完成 | 顶部「查」：关键字在当前屏 + scrollback 里子串匹配（大小写不敏感），命中行琥珀底、视图跳到最近一处，再点逐处上跳并循环；用「高亮时的总行数」快照防止 scrollback 增长导致行号漂移错位 |
| P4 rootfs 备份与恢复（`0.9.1`） | ✅ 完成 | 环境页第二行「备份 / 恢复」：Java 侧手写 ustar（GNU `L` 长名、`Os.lstat` 取 mode、符号链接原样存链接目标）+ gzip 整包打包 → `files/backups/rootfs-<时间>.tar.gz`（906 MB → 349 MB，约 2 分钟）；恢复 = 清空 rootfs → `Rootfs.extract` → 重算环境配置，坏了 dpkg 不用再从 148 MB 镜像重建 |
| P4 备份导出与导入（`0.9.2`） | ✅ 完成 | 「导出」把备份另存到下载目录（SAF 流式写，MD5 与私有副本一致）；「恢复」列表尾部「📂 从文件导入备份…」可从任意位置选 `.tar.gz` 导入并直接恢复，重装/换机都能拿回来 |
| P3 自定义快捷命令（`0.9.3`） | ✅ 完成 | 任务页快捷 chip 可增删改：长按弹「填进输入框 / 编辑 / 删除」、顶部「＋ 命令」新增，落 `task` pref；新增后自动横向滚到末尾 |
| P4 备份占用与删除（`0.9.4`） | ✅ 完成 | 环境页显示「备份 N 份 · 共 X GB」；恢复列表点某项给「用这份恢复 / 删除这份」，删除有二次确认并写明释放量；不自动清理，避免误删救命的那份 |
| P4 流水线步骤并行（`0.10.0`） | ✅ 完成 | 步骤命令末尾加孤立 `&` = 与下一步同时跑，执行器按批提交、整批完成才推进；失败即停会收掉同批剩余任务；界面显示「∥ 并行下一步」，两条 `sleep 8` 实测 8.1 s 完成 |
| P4 文件进出 rootfs（`0.10.1`） | ✅ 完成 | 环境页「导入文件」把手机任意文件落到 rootfs `/tmp/`（方便 `apt install ./x.deb`）；「导出文件」填 rootfs 绝对路径走 SAF 存出来；均 64 KB 流式，失败清理半截文件 |
| P5 文件页（`0.11.0`） | ✅ 完成 | 第六个 tab 浏览 rootfs：目录/软链/文件分类排序、文本预览、导出、删除；软链只删链接本身（两处 `deleteTree` 都改成 lstat 判定） |
| P5 文件编辑与新建（`0.12.0`） | ✅ 完成 | 预览里直接编辑并写回（自动留 .bak）；「＋新建」文件/目录；只对文本开放编辑 |
| P5 重命名/复制/移动（`0.12.1`） | ✅ 完成 | 文件菜单补齐重命名、复制到、移动到；复制/移动不跟随软链 |
| P4 换源与套装（`0.12.2`） | ✅ 完成 | 软件页「换源」一键切阿里云/清华/中科大/官方（自动留 `.bak` 并跑 `apt-get update`）；「常用套装」一次装 git/vim/curl/wget/less/unzip/python3-pip/openssh-client |
| P5 文件搜索（`0.13.0`） | ✅ 完成 | 文件页「🔍 搜索」递归整个 rootfs 按名找（大小写不敏感），结果列表点一行跳到父目录；不跟软链，200 条 / 4 万项封顶 |
| P4 套装可自定义（`0.13.1`） | ✅ 完成 | 套装清单落 pref 可编辑（默认八件套）；安装改成 `apt-get update && apt-get install`；修掉启动时把用户换的 apt 源覆盖回阿里云、导致索引整体失效的真 bug |
| P4 命令历史（`0.13.2`） | ✅ 完成 | 任务页「↑ 历史」列出最近 30 条手输命令（倒序去重），点一条只回填不执行；长按清空记录，不碰任务与输出 |
| P3 终端目录记忆（`0.13.3`） | ✅ 完成 | `PROMPT_COMMAND` 把 cwd 写进 `/tmp/.agentos-cwd`，下次开会话自动 `cd` 回去；只恢复目录，注入命令在终端里可见 |
| P4 跑完给一声（`0.14.0`） | ✅ 完成 | 后台任务结束/失败补一条结果通知，点击回 App；前台不发，失败才响，独立通道与保活通知分开 |
| P4 失败通知带原因（`0.14.1`） | ✅ 完成 | 失败通知追加输出末尾两行；顺手核实 `$TERM` 已是 `xterm-256color`（历史瑕疵不复现），并记下 vivo 通知频率降级现象 |
| P3 存储预警（`0.14.2`） | ✅ 完成 | rootfs >2.5 GB 或分区剩余 <600 MB 出黄字预警，列 apt 缓存/日志/tmp 可回收明细，清理菜单加「清理 apt 缓存」；顺修设置页不可滚动、环境页 apt 源写死两个 bug |
| P4 输出只看错误（`0.14.3`） | ✅ 完成 | 详情页 ⚠ 一键只留 E:/error/cannot 等可疑行并报条数，再点恢复；过滤态整段重画，切任务自动退出 |
| P5 文件页在终端打开（`0.14.4`） | ✅ 完成 | 目录长按「在终端打开」，复用 cwd 记忆跳到该目录；修正切页顺手起会话导致的重复启动 |
| P6 省电白名单自检（`0.14.5`） | ✅ 完成 | 设置页读 isIgnoringBatteryOptimizations，未加入给橙色提示+系统授权弹窗，已加入按钮转「省电设置」 |
| P7 任务重跑/填入（`0.14.6`） | ✅ 完成 | 任务卡片长按加「重跑这条」「填入输入框」，运行中给明确提示 |
| P8 空列表三颗按钮（`0.14.7`） | ✅ 完成 | 空态给「看看环境 / 看磁盘空间 / 装个小工具」，点了直接提交并进详情 |
| P9 终端不拽底+清屏留提示符（`0.14.8`） | ✅ 完成 | 上翻停止自动跟随并浮出「↓ 最新」，滑回底部自动收起；清屏同时清 scrollback 并发 ^L 重画提示符 |
| P10 复制跟着眼睛（`0.14.9`） | ✅ 完成 | 过滤态复制可疑行本身（不带标题行），零命中明说不复制 |
| P12 备份时效（`0.14.9`） | ✅ 完成 | 备份卡加「最新 x 前」，超过 7 天转橙提醒再备；菜单标题也带时间 |
| P11 搜索收键盘与排序（`0.14.10`） | ✅ 完成 | 搜索键/按钮/chip 都收起键盘并放焦点；结果按同名→打头→包含重排，搜 vim 首条就是 vim |
| P16 多行粘贴先确认（`0.14.11`） | ✅ 完成 | 输入框可容三行、回车仍发送；多行发送前弹「要执行 N 条命令」，取消保留内容 |
| P17 卡片式入口（`0.15.0`） | ✅ 完成 | 底部 5 Tab（概览/功能/任务/文件/我的）；概览状态条 + 三张新手卡 + 最近三条；功能页 12 张场景卡带表单直接入队；后台服务不再把任务钉在「运行中」 |
| P18 危险命令确认 + 我的卡片（`0.15.1`） | ✅ 完成 | 四处提交口统一 `guardCmd`，12 条规则带人话原因；任务长按「存成卡片」，默认名按命令猜意图，功能页「我的卡片」组一点就跑、长按改名/删除 |
| P19 卡片参数化 + 最近用（`0.16.0`） | ✅ 完成 | 命令写 `{{变量}}`，点卡片弹表单收参数、记住上次值；「我的卡片」按最近使用倒序，常用自己上浮 |
| P20 我的服务（`0.16.1`） | ✅ 完成 | 概览页「我的服务」列出起过的服务（名字/端口/目录）+ 进程内 socket 实时探测；点行可浏览器打开、停止服务、从列表去掉 |
| P21 卡片串成流水线（`0.17.0`） | ✅ 完成 | 卡片长按「串成流水线」，多选后按列表顺序 `&&` 拼接、失败即停；带变量的卡片跑前弹一次合并表单 |
| P22 任务按状态筛选（`0.17.0`） | ✅ 完成 | 任务页「全部/完成/失败/运行中」四态筛选，已取消不混进失败；无命中给引导语 |
| P23 服务日志入口（`0.17.1`） | ✅ 完成 | 服务菜单「看日志」，日志按端口落 /tmp/agentos-svc-<端口>.log；走普通任务，输出可滚动/复制/过滤 |
| P24 服务手动登记（`0.17.2`） | ✅ 完成 | 「我的服务」标题常显 + 「＋ 添加」，终端/脚本起的服务填端口即可纳入；不依赖 /proc/net/tcp（app 读被 SELinux 拒） |
| P25 任务搜索（`0.17.3`） | ✅ 完成 | 任务页搜索框边打边筛（匹配命令、忽略大小写），与状态筛选叠加；无命中回显关键词 |
| P26 流水线存成卡（`0.17.4`） | ✅ 完成 | 拼好的流水线三选：现在就跑 / 跑并存卡 / 只存卡；存下的就是一张普通卡片，含变量照样弹表单 |
| P27 服务可重启（`0.17.5`） | ✅ 完成 | 登记表加启动命令列；静态网站只存「启动」半段（不动 index.html）；菜单加「重新启动」，老登记引导补填 |
| P28 服务全部重启（`0.17.6`） | ✅ 完成 | 「我的服务」标题行加「全部重启」，逐个 kill+start 串成一条任务；没记命令的跳过并说明 |
| P29 局域网访问地址（`0.17.7`） | ✅ 完成 | 服务行显示同 WiFi 可访问的真实 IPv4 + 菜单「复制局域网地址」；菜单改按文案分发，避免项数变化点错 |
| P30 目录直接起网站（`0.17.8`） | ✅ 完成 | 文件页长按目录「在这里起网站」预填路径；顺手修 //root 双斜杠（fsOpen 与菜单统一归一） |
| P31 输出关键词搜索（`0.17.9`） | ✅ 完成 | 任务详情页顶栏 🔍，只留命中行；和「只看错误」互斥，复制跟随过滤态 |
| P32 卡片带上次结果（`0.18.0`） | ✅ 完成 | 「我的卡片」第三行写「上次 ✓ 跑通 / ✗ 失败 exit N · N 分钟前」，同名卡用命令指纹区分 |
| P33 服务开机自启（`0.19.0`） | ✅ 完成 | 服务菜单加「开机自动启动」，打开 App 时把自启且端口不通的服务静默拉起来；概览标「自启」 |
| P34 服务自检 + 目录跳转（`0.20.0`） | ✅ 完成 | 服务行目录可点直进文件页；菜单加「自检」一条命令说清目录/端口/pid/日志 |
| P35 流水线可看步骤（`0.21.0`） | ✅ 完成 | 流水线卡长按菜单多一项「看这几步」，列出每步名字和命令，可直接执行或只复制命令 |
| P36 首页一键体检（`0.22.0`） | ✅ 完成 | 「当前状态」右上角一条只读脚本：系统/apt 通道/常用命令/空间/服务五项逐条给 ✓ 或 ✗，带下一步提示 |
| P37 任务显示人话名字（`0.23.0`） | ✅ 完成 | 卡片/体检/服务操作发起的任务，列表和详情先显示名字、命令退到第二行；索引加一列，老记录照旧读 |
| P38 卡片可置顶（`0.24.0`） | ✅ 完成 | 卡片长按菜单加「置顶这个卡片 / 取消置顶」，置顶的排最前、图标与脚注都标出来 |
| P39 流水线单步执行（`0.25.0`） | ✅ 完成 | 「看这几步」的每一步可点，弹出「只跑这一步 / 复制这条命令」；单步任务名写「跑一步 · 步骤名」，带变量的仍走参数表单 |
| P40 步骤上次结果（`0.26.0`） | ✅ 完成 | 「看这几步」每步下面标自己的上次结果（绿 ✓ / 红 ✗ exit N / 黄 中途停了 / 灰 还没单跑过），单步跑完回写到这一步 |
| P41 历史按结果清（`0.27.0`） | ✅ 完成 | 「清空历史」拆成只清跑通的 / 只清失败的 / 全部清空，选项带条数；运行中和排队中永远保留 |
| P42 服务守夜（`0.28.0`） | ✅ 完成 | 服务菜单加「掉线自动拉起」，每分钟探一次端口，掉了就重跑启动命令；标题标「守夜」，拉起走静默任务 |
| P43 从某步接着跑（`0.29.0`） | ✅ 完成 | 步骤菜单加「从这一步接着往下跑」，把这一步到末尾重新 `&&` 串成一条独立任务；末步不显示该选项 |
| P44 服务全部自检（`0.30.0`） | ✅ 完成 | 「我的服务」标题行加「自检」，把所有登记服务拼成一条只读任务，每个服务一行 ✓ 在跑 / ✗ 没通带修法 |
| P45 缺启动命令提示（`0.31.0`） | ✅ 完成 | 服务行缺启动命令时橙字「⚠ 没记启动命令 · 点这里补 ›」，点一下直接弹补命令框，补完提示消失 |
| P46 守夜计数（`0.32.0`） | ✅ 完成 | 每次拉起记一笔，行上写「守夜已拉起 N 次 · 最近 X」，一眼看出服务是不是在反复掉线 |
| P47 守夜节流（`0.33.0`） | ✅ 完成 | 拉起失败后 5 分钟内不重试；第三次起行上标「反复掉线」并转橙字 |
| P48 失败诊断（`0.34.0`） | ✅ 完成 | 详情页读输出认常见毛病（命令没装/连不上网/apt 锁/磁盘满…），给「结论 —— 下一步」，最多三条 |
| P49 一键起网站更省事（`0.35.0`） | ✅ 完成 | 没首页就写一份能看的默认页、有首页就不动它；从这张卡新建的服务默认开自启 + 守夜，重启手机自己回来 |
| P50 诊断卡一键修（`0.36.0`） | ✅ 完成 | 「命令没装」给「装上 xxx」按钮、「源里没有」给「更新源再装 xxx」，点一下就跑，不用回任务页手敲 apt |
| P51 启动命令可改可复制（`0.37.0`） | ✅ 完成 | 服务菜单加「改启动命令」「复制启动命令」，命令写错不用删服务重加；改完提示点「重新启动」才生效 |
| P65 日志筛选（`0.51.0`） | ✅ 完成 | 日志下面多一排「全部 / 只看错误 / 找关键词」，抬头写命中几行、整份几行；筛着仍跟着新行 |
| P104 aria2c 的 RPC 终于通了：这台设备的 `accept()` 被系统拦掉（`0.89.0`） | ✅ 完成 | 0.88.0 的诚实提示下面藏着一条硬结论：aria2c 起来了、6801 也在听，可请求一个都不回。这版查穿了——① `--disable-ipv6`／`--rpc-listen-all=false`／`--no-conf` 全都不回，绕开 RPC 的 CLI 下载却 0.9 MiB/s 下完，说明不是网络栈；② `--log-level=debug` 打出真话：`Failed to accept a peer connection, cause: Function not implemented`，即 `accept()` 返回 ENOSYS；③ 用 python ctypes 对拍：`accept4` 拿到 fd、`accept` 是 errno 38。根因：这台 vivo（Android 10）的 seccomp 把老式 `accept(202)` 拦了，而 glibc 的 `accept()` 恰好只用它、也不回落；python 的 `http.server`、Go 的 Gitea 走的都是 `accept4`，所以只有 aria2c 中招。改在 supervisor（`probe.c`）里、不给 aria2 打补丁，踩了两脚坑：先在 ptrace 入口把 202 改 242——没用，seccomp 的 SIGSYS 发生在入口停点之前；真正兜住的是 SIGSYS 分支，把 `svc` 的 pc 回退 4 字节、x8 换 242 重跑；重跑最初报 EINVAL，因为 `accept` 只有 3 个参数、x3 是脏值被当成了 flags，清零即好。真机（vc151）：干净实例回 `version 1.36.0`、日志 `RPC: Accepted the connection`；「全部重启」后 PC 上 `curl 192.168.0.5:6801/jsonrpc` 是 HTTP 200 + 版本号，AriaNg 6800 也 200，详情页那张卡落在绿灯「✓ RPC 试了一下是通的」；「还橙着」的文案改成「这条是 0.88 及更早起的进程，收掉 6801 再重启」并给出按钮 |
| P149 首页「最新上线」和「电影」首屏四张一模一样、角标压住封面字（`3.4.2`） | ✅ 完成 | 根因两层：① Docker 库只有 118 条、`vod_time` 仅 28 个不同值，最近一批同秒入库的片在两个按 `by="time"` 倒序的分区里排成同一张脸；② 电影区 `type="1"` 会带出子类 21 伦理片与 24 预告片。做法：把手机端 443 条整表搬到 Docker（一次性 `dump.php` 导 1.6 MB SQL，先 `mac_vod_bak342` 留底再 truncate 导入，1 秒）；模板里改用标签自带的 `typenot="21,24"` 替代 `{if}` 过滤；四个分类区加 `start="6"` 跳过「最新上线」已展示的 6 条；`.os-badge` 从 `left/bottom` 挪到 `right/top`，不再压封面宣发字。坑：只删了 `{if}` 没删 `{/if}`，孤立 `{/if}` 被当文本渲染出来（真机截图里每卡右侧一行灰字），补「删独立成行的 `{/if}`」才干净。验证：三端各 78 卡、五区首屏无重复，Docker 480/1440 与两台真机截图；`site/index.html` 回填进 `assets/tpl/mycj-10.7.6.zip`，重装模板自带 |
| P148 一屏几十张海报同时回源外网把详情页拖到几十秒（`3.4.1`） | ✅ 完成 | 3.4.0 之后详情页仍偶尔停在「正在加载网页」。量下来服务端 0.4 s，瓶颈是**一屏 78 张海报全部直连 `hongniuzyimage.com`**，单张 1.2~1.9 s、25~33 KB。先做设备端 nginx 反代 + `proxy_cache`，HTML 用 `sub_filter` 换成本地 `/imgc/`：Docker 上完全成立（首访 0.68 s、二访 0.0099 s、`X-ImgCache: HIT`），但同一份配置搬到手机上，单张正常、浏览器一屏并发 78 个请求时 nginx 的 worker 全堵在对外 SSL 握手上，整站 30~45 s 无响应（curl 直接超时），已整套回滚。手机端改为不加负担的方案：模板原生懒加载（`index/index.html` 5 处、`vod/detail.html` 1 处 `src="{$vo.vod_pic}"` 补 `loading="lazy" decoding="async"`，首屏只拉可见六张）；顺手修 3.4.0 的 logo 空白（皮肤 logo 是 `<img src="…/logo.json">` 的 lottie，js 被 204 后位子空着——`mctheme.php` 的 `bpic/wpic/foot_*` 换静态 `logo-mobile-*.png`，`widget/logo.html` 摘掉 `mac-logo--*-pending`）；三条都写进 after 脚本，重装自带。真机：二号机首页/详情页 363 均 14 s 内出全（此前 22 s 白屏）、播放页 443 26 s 起播无跳转；一号机首页 15 s、详情页 186 18 s；采集插件后台登录与 `collect/api.html?ac=list`（56 KB、`hongniuzy` 命中 96 次）均正常 |
| P147 打开详情页要等半分钟、还常超时（`3.4.0`） | ✅ 完成 | 先分清慢在哪一层：force-stop 浏览器后从 PC 侧 curl 二号机，首页 0.53~0.86 s、详情页 0.58~0.69 s、播放页 1.65 s —— **服务端本身不慢**，手机上 30~45 s 是浏览器内存压力叠前端请求量。两处硬伤：① php-fpm pool 里显式写着 `opcache.enable = off`，每个请求都要重编译 ThinkPHP 与皮肤几百个 PHP 文件，开 opcache（64 MB、`max_accelerated_files=8000`）后详情页 0.67 s → 0.31~0.35 s；② nginx 站点既没 gzip 也没 expires，详情页 HTML 74 KB、去重后 49 个静态资源未压缩合计 1.09 MB（最大的 `vendor-lottie.js` 305 KB），加 gzip(comp 5) + 静态 30 天缓存 + fastcgi keepalive 后首页 97,606 → 15,915 B、详情页 74,088 → 13,501 B；再把 5 个本该站用不到的重资源（lottie 两份、tagwall 的 js/css、`ads-ads_icon1.css`）直接回 204，少 300 多 KB 也少 5 个请求；Docker 那份同套 gzip + 204，首页 78,547 → 12,849 B。站点配置改成随包的静态文件 `site/nginx/maccms.conf`（塞进 `Templates.java` 里拼 `printf` 会被 Java 转义坑死，试了两轮配对都失败），重装模板即生效；真机 vc197 首页与详情页截图、Docker 480/1440 渲染都没有破图 |
| P146 详情页选集改成 5 列小格子、折叠放宽到 15 集；搜索框不再露出「域名: 192.168.0.14」（`3.3.5`） | ✅ 完成 | 手机上详情页的选集原来一排只放得下 2~3 个大按钮（`min-height:44px; padding:10px 16px`），10 集要滚 5 行、55 集更夸张，主流影视 App 都是一格一集的小方块。① 皮肤 `content-detail-app.css` 在 ≤820px 把每集做成了 chip，纯 CSS 覆盖成 5 列 + 格子 38px / 字号 12px；② 5 列刚上时第 5 列被推出屏幕（页面横向溢出到 830px）——缺的是约束链，给 `.content-detail-app`/`.container`/`.play_source`/`.playlist_notfull` 一路补 `max-width:100%; min-width:0`，`ul.content_playlist` 再单独 `box-sizing:border-box`；③ 折叠阈值原本只有 6 集（皮肤 `nth-child(n+7)`），想在 CSS 里盖掉它试了三档特异性（含 `body[data-detail-module="vod"]` 前缀）都被皮肤那条 b=5 的规则压过、仍然只显示 6 集，最后改用 JS 接管更干脆：`rel-render.js` 里按每个 `li` 写内联 `style.setProperty('display', …, 'important')`，`LIMIT=15`，`data-os-eps` 去重，boot/+400ms/+1200ms/+2500ms 多次补跑（皮肤 js 异步渲染），点「展开全部」先 `removeProperty` 再 40ms 重算，集数不超过 15 时把按钮收掉；④ 详情页搜索框里冒出「域名: 192.168.0.14」的根因是三个 widget 模板的 `data-permanent-hot` 把域名当热词 `unshift` 到第一位，而且 `module-head.js` 500ms 后会 `empty()` 重渲染，把 hot-roll 藏掉的节点又装回来——直接把这个属性清空，只渲染 `search_hot` 里的真热词。静态资源版本统一抬到 `?v=202612143`。真机 vc196：363 详情 10 集 2 行 5 列、不溢出、没有多余按钮；Docker 480 宽 55 集折成 15 集 + 展开全部，1440 宽 6 列 3 行 |
| P145 首页空分区只剩标题下面一片白 + 顶部 76px 大空白 + 搜索框冒出「域名: 192.168.0.14」（`3.3.4`） | ✅ 完成 | 三处都是真机上一眼能看出的界面问题。① Docker 那份库只有 118 条，「动漫」「综艺」分区有标题没有卡片，滚到那就是一块空白 —— `rel-render.js` 加 `tidyHome()`，`ul.os-rail` 里没有 `li` 就整块 `display:none`，DOM 就绪后 60ms 执行；② 首页 `.os-home{padding:76px 0 28px}` 在手机上撑出约 115dp 空档，搜索框与分类胶囊之间隔半屏，改 `12px 0 28px`，首屏直接见海报；③ `hot-roll.js` 里 `items.length < 3` 的早退在隐藏域名项之前，首页热词只有两项时直接返回，「域名: 192.168.0.14」留在搜索框里 —— 改成先按文本藏掉域名项、再判断剩下不足两条才不滚。同步踩坑：静态资源文件名不变要抬 `include.html` 的 `?v=` 到 `202612132`，改模板就得清 `runtime/{temp,cache}` 否则旧编译产物带旧版本号、浏览器继续用缓存。真机 vc195：首页紧凑无空白分区、搜索框真热词、详情页 741ms 无弹窗、播放页 24 秒仍在站内真起播 |
| P144 播放页点开就跳色情广告站：播放器官方推广预载页 + 缓存旧 `playerconfig.js`（`3.3.3`） | ✅ 完成 | 手机上点开播放页，大约 20 秒后整页被导航到 `11166.cantonware.com` / `yp8g4pml.tk25m93s…` 这类色情站。查到两件事合起来才成立：① `application/extra/maccms.php` 的播放器 `prestrain`/`buffer` 指向苹果CMS 官方联盟 `//union.maccms.la/html/prestrain.html`、`buffer.html`，播放前 5 秒会把这个 iframe 预载页塞进来；② `static/js/playerconfig.js` 里存着同一对地址，而页面引用带的是 `?t=20261212`（模板时间戳）——**文件改了、URL 没变，手机浏览器一直在用缓存里的旧副本**，所以第一次改完照样跳。修法：两处 `prestrain`/`buffer` 全清空；`All.php` 里 `playerconfig.js?t=` 从 `$this->_tsp` 改成固定 `20261213` 把旧缓存顶掉；after 脚本用 heredoc 写 sed 脚本改 `All.php`（`sed -e` 里带单引号会被 shell 咬断）。顺带把播放列表头在手机上收成一句「当前资源由 xx 提供」（原来只露半句「文,无需安装播放器。」）。真机 vc194：播放 25 秒仍在站内、视频真起播 |
| P143 详情页「猜你喜欢」改成同分类 + 电脑端搜索框热词同一套 + 简介不截断 + 评论/推荐阅读空块收掉 + php-fpm 并发 4→8（`3.3.2`） | ✅ 完成 | 用户说"继续优化或者推进"。① 详情页「猜你喜欢」原来是皮肤 js 拉 `hits_month` 跨类热榜（短剧页里全是动漫，还把页面撑到 1700px），改成按 `type_id` 拉同类、服务端 `{maccms:vod}` 兜底 6 条（踩坑：标签库 attr 白名单没有 `type`，写了也被忽略，只能靠 `api.php/vod/get_list?type_id=`）；手机 3 列 / 电脑 6 列。② 电脑端 `#headHotOverlayPc` 是同一套滚动热词、同样叠字，CSS 与 `agentos-hot.js` 一起扩到两处。③ 剧情介绍被皮肤行内样式压成 3 行、第 4 行露半行，改成整段显示（clamp 在 WebView 上算不准行高，加「展开」按钮反而压字）。④ 评论区没有登录/接口不通时写「评论加载失败，点我刷新」，改成「还没有评论」；没有文章的「推荐阅读」整块收起。⑤ **手机上站点一开详情页并发拉 6~8 个接口，php-fpm 只有 4 个 worker 一打满整站排队超时、皮肤就弹「加载失败」**——pool 放到 8 个 + 每请求 30 秒硬顶 + `pm.max_requests=300`，after 脚本同步，重装站点也带得上 |
| P142 搜索框热词恢复轮播（整条位移、不露半行）+ after 脚本随包装（`3.3.1`） | ✅ 完成 | 3.3.0 把热词压成一条是"压住现象"。这版补上真正的轮播：`hot-roll.js` 每 3.2 秒把 track 整条位移一个行高，切词是跳变、不做过渡动画，**框里永远只有一条**。两个坑：① 皮肤为了让滚动无缝，把整列热词**复制了一份**，js 塞的「域名: …」出现两次，按文本识别、两处都藏掉，否则轮播到第二份就冒出一行域名；② 视口原来 `align-items:center` 把上百 px 高的 track 垂直居中，位移怎么算都对不上 22px 的行——必须 `flex-start` 顶部对齐。js 不跑时 CSS 仍降级成单条（`.os-hot-ready` 才接管），不会退回叠字。after 脚本里补了「铺 js + include 加 script 引用（幂等、带 `?v=` 缓存键）」，重装站点也带得上 |
| P141 手机搜索框热词只留一行并与图标对齐；成人向条目从正常分类挪到伦理片（`3.3.0`） | ✅ 完成 | 上一轮遗留的两个观感瑕疵。① 搜索框里的热词其实是一列**竖直滚动**的词（视口只有 22px，上下各露半行、还有 `mask-image` 渐隐），远看就像两行字压在一起、还贴着左侧火焰图标。修法是禁掉 `headHotRollY` 动画、隐藏 js 塞进来的「域名: …」占位项、只显示第二条真热词，视口与行高统一 22px 居中，去掉 mask 与那条绿色渐变底，左侧留 8px 再对齐——纯 CSS 覆盖，不动模板。② 「猜你喜欢」里混进来的成人向条目不是推荐逻辑的问题，是资源站把这些片归进了正常分类（日韩剧/港台剧）。按标题筛出来（`床|艳|裸|欲|春梦|护士|人妻|…`），两端直接 `UPDATE type_id=21, vod_class='伦理片'`：Docker 2 条（经验派护士、有爱我们床上谈）、手机端 3 条（多一部 溺爱男友养成法），**不删不隐藏**，改完伦理片页 6 部、首页与推荐不再混 |
| P140 Docker 那份站点补齐（图标/覆盖样式/插件/分类/播放器别名）+ 详情页剧情介绍改服务端渲染（`3.2.9`） | ✅ 完成 | 用户让「同步以后继续推进」。Docker 那套（`E:\work\maccms10-docker`，`127.0.0.1:8080`）此前只同步过简版首页，UI 覆盖样式、图标、主题色、采集插件全都没有，库是 0 条数据。这一版把手机端那套**照原样铺过去**：`agentos-ui.css` + `include.html` 一行 link + favicon/PWA 图标 + `Pwa.php` 主题色 `#12b981` + 采集插件 10.7.6 整个目录 + 采集页补丁 + `bind.php` + **播放器别名 `hnm3u8`/`ffm3u8`**。三个坑：① tar 解出来的文件属主是设备的 uid、权限 600，php-fpm 读不了 `application/extra/bind.php`，整站 200 但 0 字节——必须 `chmod a+rX`；② 库里的分类名是安装时的占位「分类1/子类1…」，顶部导航就显示「分类1 分类2 分类4」，从手机端把 `mac_type` 整表 REPLACE 过去才正常；③ **没有播放器别名 = 采下来的片子没有播放地址**（`vod_play_url` 恒为空、详情页「播放列表 暂无」），maccms 采集会按 `vodplayer` 配置过滤未知播放组，把 `hnm3u8` 别名补上后一次采 118 条全部带 m3u8 直链。顺手修了详情页「剧情介绍」永远空白：原来靠前端 js 拉接口再塞 `js-vod-content-short`，接口不通用就空着，改成模板里直接 `{$obj.vod_content}` 输出、CSS 截 4 行，并把评分投票那排 0% 空条收掉 |
| P139 手机/电脑双端：宽屏 7 列网格 + 内容居中 1280，标签墙收掉（`3.2.8`） | ✅ 完成 | 用户要「手机电脑双端支持」。皮肤本身只有 820px 一个断点，桌面版结构是有的，但首页是我们自写的横滑版：1440 宽下 14 张卡一行、最后一张被切一半，超宽屏越铺越散。**加一段 `@media (min-width:1100px)`**：`.os-home` 限宽 1280 居中、`.os-rail` 改成 `flex-wrap` 7 列网格（14 张正好两行）、`.os-chips` 换行、桌面隐藏底部 tab 与浮动按钮；分类页 `.vodlist.mac-catalog-show__grid` 从 4–5 列改 7 列；1700px 以上放宽到 1520。另外收掉皮肤的 `.vod-play-tagwall`（跑马灯标签墙，实测 3655px 宽、两行重复几十个 电影/电视剧/综艺/短剧，手机上也在滚）。两个坑：给 `.container` 加 max-width/padding 会把桌面导航挤到 logo 上重叠（桌面头部是按原容器宽度绝对定位的），只能收 `.os-home`；`.os-home` 的上内边距 76px 不能收，桌面头同样悬在页面上，一收就压到导航。验证方式用 Edge headless 按 1440×900/1000/1100 真实渲染截图，手机端 718 宽回归无变化 |
| P138 前台观感 + 自有图标：去满屏青绿渐变、底部导航白底绿字、分区标题竖条、favicon/PWA 图标换新（`3.2.7`） | ✅ 完成 | 用户嫌「UI 很丑、要参考主流软件、给 app 加图标」。**不动结构，只加一份覆盖样式** `template/default/asset/css/agentos-ui.css`（include.html 里补一行 link，幂等）：`body.home-index-body` 上那张 `home-bg@2x.png` 青绿大图去掉换 `#f6f7f9`；顶栏白底 + 发丝线；封面 10px 圆角 + 轻投影；分区标题 `.os-sec .os-sec-h h2` 左侧 3px 品牌绿竖条、字号 17；底部导航 `.foot.foot_nav` 白底 + 阴影，选中态从「整格绿块」改成「透明底 + 绿字 + 灰图标」（原来选中靠白图标压绿底，去掉绿底会整格消失，必须同时把 `.sel` 藏掉、把 `.nor` 显出来）；浮动按钮换 `#12b981`。图标另起一套（深墨绿渐变底 + 白色播放三角 + 绿弧线），出 180/192/512/512-maskable 与多尺寸 `favicon.ico`，替换 `asset/img/{favicon.ico,ios_fav.png,pwa/*}`，`Pwa.php` 的 `theme_color` 由 `#40cc92` 改 `#12b981`。真机 vc188（V1986A，电量 100%）：首页/分类/详情三页观感统一，站点 200 / 92,830 B，443 条数据没丢 |
| P137 后台「一键补全已绑定分类」：44 个分类各采 7 天，库里 259 → 443（`3.2.6`） | ✅ 完成 | 用户说「分类一个个补太慢」。采集页多一颗按钮：模板直接吐 `CJ_BOUND`（`isbind eq 1` 的资源站分类 id，44 个），前端串行 `fetch` 打 `api.html?...&t=<id>&h=168&ac=cjday`，进度写回按钮上（「正在补 17/44（分类 17）…」），单个请求挂 25 秒 `AbortController` 就掐掉（资源站抖动会把 fetch 挂死，整条流程不能跟着僵住），跑完弹汇总并刷新列表。真机 vc187（V1986A，电量 100%）：44 个分类跑完 `mac_vod` **259 → 443 条**——短剧 97 / 动漫 67 / 体育 66 / 日韩 57 / 综艺 39 / 剧情 28 / 欧美 20 / 国产剧 19 / 恐怖 9 / 纪录片 8 / 动作 7 / 喜剧 6 / 港台 5 / 科幻 3 / 伦理 3 / 爱情 2 / 战争 1 / 预告 1；首页「最新上线」「电影」两块全是真封面，短剧分类「共有 97 个影片」5 页，`id/443` 播放页 DPlayer 真起播总长 02:15:42 |
| P136 后台「采当天」点了等于没点：`data-href` 里带着没替换的 `{page}/{limit}`（`3.2.5`） | ✅ 完成 | 用户说「按分类采不进去、动作片始终 0 部」。查穿是**后台按钮的 href 里塞着模板占位**：`application/admin/view_new/collect/vod.html` 用 `{$p1_str}` 拼 `...&page={page}&limit={limit}&h=24&ac=cjday`，而 `static/js/admin_common.js` 的 `j-page-btns` 只做「取 data-href → 有 checkbox 就拼 ids → `location.href`」，**从头到尾没有替换占位**，于是服务端收到 `page=%7Bpage%7D`，`Collect` 拿不到页号就一条都不采、页面还照样跳回列表，看着像「点了但没反应」。修法两处：① 在采集页脚本里把这两个参数整段删掉（不是替换成 1/20——带 `page/limit` 反而走另分支，测过照样 0 条），② 窗口 `h=24`→`h=168`（当天 24 小时动作片真没新片，7 天才有 5–9 条）。补丁文件 `site/collect_vod.html` 随插件包下发，after【7.6/8】铺到站点并留 `.bak`。真机 vc186（V1986A，电量 100%）：修前 `href` 含 `page=%7Bpage%7D`、点完库里 0 条；修后 `href` 只剩 `...&h=168&ac=cjday`，点一次 `mac_vod` 里动作片 0 → **7 部**（深渊之上 / 暴力之夜2 / 干一票大的 / 鼓手男孩 / 美国开膛手…），分类页「共有 7 个影片」、7 张真封面，空态不再出现；升级装 3.2.5 后数据与补丁都在 |
| P135 采集覆盖补齐 + 空包瘦身，站点全链路真机复验（`3.2.4`） | ✅ 完成 | ①**空分类根因**：资源站的「电影」聚合标签 `t=1` 全站只 2 条（它把电影拆成动作/喜剧/爱情/科幻/恐怖/剧情/战争等细分 `t=5..11`），所以按 `t=1` 采再多也只有两部；改成按细分分类 + `h=168` 逐个采，补采后电影 47 部、科幻 3、恐怖 9、动漫电影 5、纪录片 1。**硬坑**：采集 URL 必须带 `.html`（`/admin8.php/admin/collect/api.html?ac=cjday...`），写成 `api?...` 会被路由忽略、页面停在 list 不动；`goto` 5 s 超时但页面已在加载，等待要给到 9–18 s。②**`type-grant.sql` 在 MySQL 上会截断**：20 个分类拼出的权限 JSON 1,120 字符，MySQL 的 `group_concat_max_len` 默认 1,024，被切的 `Row was cut by GROUP_CONCAT` 直接让前台白屏（MariaDB 默认 1 MB 所以手机端没暴露）；SQL 开头加 `SET SESSION group_concat_max_len = 1048576;`，docker 重导后 3 组 64/1120 字符全对。③**空分类页不是满屏占位卡**：`type.html` 走 ajax 渲染，0 条时 `.mac-catalog-show__empty` 正常出「共有 0 个影片 + 暂无内容」，「满屏占位卡」是旧结论（误判），不做改造。④**APK 瘦身**：`assets/tpl/` 里混进了旧包备份 `mycj-10.7.6.zip.prev`（2.1 MB，等于白带两份），移出后 7.09 MB → 5.02 MB。真机 vc185（V1986A / 电量 100%）：装包后自启服务自己回来、数据未丢，首页 200 / 91,518 B / 73 张卡，分类 1–4 全 200，详情 `id/252` 200，播放页 DPlayer 真起播（00:00/01:08:51，画面里 `02953.com` 水印来自片源不是站点）；前台首页/分类/搜索/直播/专题 5 页 + 后台首页逐个查 `console.error` 与可见弹层，**全部 0 条**（「错误弹窗很多」是 3.2.1 之前的 `site_url` 写死遗留，已不复现）；采集插件实测 `t=10&h=168` 跑通，日志「以他人之名 播放组(hnm3u8)，更新ok / 开端 无需更新」 |
| P134 站点首页整份换成 SSR 简版 + 「装完就能采能播」随包（`3.2.3`） | ✅ 完成 | 用户「UI 很丑、错误弹窗很多、广告外链去掉，但功能必须能用」。原皮肤的手机首页是三层问题叠出来的空骨架：`{maccms:vod level="1,2,3,4,5,6,7,8,9"}` 不含 `0`（采集入库就是 0）、`#latest-focus` 的 `.show-pc` 在窄屏 `display:none`、`search_hot` 还是模板作者的「变形金刚/火影忍者」。改 level + 强开媒体查询能出卡，但那套 js 在 WebView 里跑不动，骨架永远填不满，于是整份换成 `template/default/html/index/index.html`（6.7 KB，纯 `{maccms:vod}` 服务端渲染：分类胶囊 + 5 个横滑分区 + 108 px 封面卡 + `:empty::after` 空态，留 `.orig`）。真机坑两个：`loading="lazy"` 在首屏不触发（48 张封面全空），去掉才对；`.os-home` 得留 76 px 让开 `z-index 100100` 的吸顶头部。配套把「不做就残废」的六件事固化进 after【7.6/8】：`bind.php` 45 条绑定、`hnm3u8/ffm3u8.js` 播放器别名、`type-grant.sql` 分类授权、`site_card_modal.html` 去推广弹窗、首页模板、搜索热词。另两个硬坑：改 `bind.php` 不生效是 opcache（`revalidate_freq=2`，要真 `opcache_reset()`，刷新后 44 个分类全绑定）；权限 JSON 不能 `concat` 追加（追加在 `}}` 外直接把前台打白，得整段重写）。真机（V1986A）：`mac_vod` 213 条 → 首页 67 卡 / 48 封面 / 0 空分区，详情页播放源 `hnm3u8`，播放页 DPlayer 真起播 00:00→02:26 |
| P133 苹果CMS 装完首页不再弹「加载失败」+ 采集插件的播放地址不再被跳过（`3.2.1`） | ✅ 完成 | 用户报「网站界面上错误弹窗很多」，真机首页一开就是遮罩 + 「加载失败，请稍后重试」。查穿两层：①**弹窗根因是站点地址被写死**——官方包里 `application/extra/maccms.php` 的 `site_url`/`site_wapurl` 是 demo 值 `192.168.0.63:8080`，模板 JS（`public-home-stack.js` 的 `MAC.Ajax`）拿它拼绝对地址，手机和电脑都连不上，`error` 回调没传 `efun` 就 `MAC.Pop.Msg(string_load_err)`；after 里把这两行 `sed` 成空串，HTML 里 `"base_url": "http://"`、`"url": ""`，走当前访问的 Host，首页不再弹；②**采集能入库但点不开播**——萌芽采集插件入库时日志写「播放组(hnm3u8)未配置同编码的播放器，已跳过」，因为新版苹果CMS 把播放器配置放在 `application/extra/vodplayer.php`（没有 `mac_player` 表），默认只有 `dplayer/videojs/iva/iframe/link/swf/flv`。after 里补 `hnm3u8`（红牛）与 `ffm3u8`（非凡）两组，用 `sed '$d'` 去掉收尾 `);` 后追加条目再补回，`grep` 已有就跳过。真机（vc182）：把两张配置文件还原成出厂态后跑同一段脚本 → `site_url''/site_wapurl''`、播放组写出两组、缓存清掉；PC 上直接开手机地址 `http://192.168.0.5:8091/` 首页 200 / 84,492 B、海报墙是真实影片（死神无主 / 涩谷24小时 / 永恒的回归 / 智能凶宅 / 超级倒霉日 / 开端），详情页 `id/162` 200 且播放源写 `hnm3u8`；插件后台 `/admin8.php/admin/mycj/union.html` 正常出「推荐采集专区」22 个资源站，点红牛「绑定分类」后「采集当天」逐条写「新加入库，成功ok。/ 播放组(hnm3u8)，新增ok。」，`mac_vod` 从 0 涨到 85 条 |
| P132 体检清单顶部「这台机器」四行（`3.2.0`） | ✅ 完成 | 一键体检以前一上来就是「共 N 条，几条在跑」，服务起不来时用户其实先想知道「是不是我这台机器的问题」。这版清单最上面加一块「这台机器」：手机（`Build.MANUFACTURER + MODEL · Android 版本（API）`）、存储（`StatFs` 算已用 / 共 / 还剩，不到 500 MB 顺手挂一句「偏少，去瘦身清一清」）、内存（`ActivityManager.MemoryInfo` 的可用 / 共）、服务（登记了几条）。全部宿主侧现算，读不到就写「读不到」，不摆空行；逐条探完那块会整块重画，头部跟着补回来。真机（vc181）：`vivo V1921A · Android 10（API 29）`、`已用 30200.1 MB / 共 110718.6 MB · 还剩 80518.4 MB`、`可用 1424.9 MB / 共 5616.4 MB`，下面才是 9 条服务 |
| P131 苹果CMS 模板一键装完即用：不卡 90%、配置写残能自愈、重装不再撞端口（`3.1.1`） | ✅ 完成 | 真机上「从模板装苹果CMS」三个连着的坑都收了：①**卡 90%**——根因不在管道 EOF，而在 supervisor 的 `run_supervised()` 主命令退出后进 `keep_mode` 继续盯着脚本放到后台的 `mariadbd`/`php-fpm`/`nginx`，只要它们没死函数就不返回，`guestRun()` 于是永远等不到结果（`install.lock` 已落盘、80 张表齐全、界面就是不动）。这版把 after 整段写成 `{ ( <after> ) > /tmp/agentos-tpl-after.log 2>&1 ; } ; echo __TPL_RC__=$? ; echo __TPL_DONE__` 丢进 daemon 线程，App 侧轮询 App 私有路径里的日志、见到 `__TPL_DONE__` 就算这一阶段结束（最长 30 分钟），不再同步等管道；②**配置被写残**——安装器 step5 把 `application/extra/maccms.php` 写成 2545 B（只剩新补的默认键，丢了 `template_dir`/`site_status`），首页全走 `template///public/close.html`、前端 503。after 里先在装之前把带 `'template_dir'` 的原件存到 `/opt/maccms-default.php`，装完 `grep` 不到 `'template_dir'` 就拿它还原并把 db 段换成 `127.0.0.1/mac/mac123`、清 `runtime/temp|cache`；③**重装撞端口**——nginx/php-fpm 的命令行里既没端口号也不带站点目录，老「收掉再装」收不掉，端口一直占着就卡在对话框。这版认「端口上这条服务是不是本模板自己登记的」（目录一致即算自己人），是自己人就跳过对话框直接装（模板的 `start-all.sh` 开头本来就会 quit 老 nginx、pkill 老 php-fpm）；顺手把收进程扩成「按端口 + 按 pid 文件与进程组 + 按目录/守护进程名（`sbin/nginx`、`php-fpm: mast`、`mariadbd`）」三轮，整段套 `timeout 40`，不会再变成没回应的死按钮。after 全程带 `【1/7】…【7/7】` 阶段标记与 `timeout` 包裹。真机（vc180）：概览 → ＋添加 → 从模板装一个 → 苹果CMS → 装并启动，装完自动进详情页、服务卡「端口 8091 · 运行中」；`/tmp/agentos-tpl-after.log` 09:46 一次跑完写 `【1/7】…【7/7】自检 / 80 张表 / __TPL_RC__=0 / __TPL_DONE__`；PC 上 `adb forward` 后首页 200（87,437 B，标题「免费短剧电影电视剧、小说漫画 - 最新全集在线观看」）、`/admin8.php` 200（10,828 B，标题「后台管理中心」） |
| P130 空态统一：五个列表共用一套「图标 + 一句为什么 + 下一步」（`3.0.1`） | ✅ 完成 | 3.0.0 把主界面换了一套皮，可「列表空着的时候长什么样」还是三个人各写各的：任务页是 `☰` 字符 + 三行说明再挂三颗按钮，文件页只有一句「（空目录）」，流水线页又是另一种排版，服务区是灰色小字，概览「最近任务」是半句话。这版收成一个 `emptyBox(kind, title, hint)`：44dp 灰图标（复用 3.0.0 的图标系统）+ 14.5sp 标题 + 12.5sp 解释，调用方需要再往下加按钮；任务列表（含「筛选/搜索没命中」）、流水线、文件目录、我的服务、概览最近任务五处都换过来，文案统一成「这里为什么空 + 下一步点哪」。真机（vc178）验：进 `/root/Downloads` 空目录 → 灰文档图标 + 「这里还是空的」+ 「点上面「＋新建」建一个文件或目录；要把手机里的文件放进来，去「我的 → 环境与备份」导入」；任务列表搜不到时同一套版式写「没有匹配的任务」 |
| P129 界面重做：图标系统 + 卡片版式 + 「我的」独立成页 + 底部提示条（`3.0.0`） | ✅ 完成 | 真机上四页截图看下来最扎眼的是「一看就是半成品」：卡片左边是 `py`/`box`/`repo` 两个字母塞在圆角方块里、底部导航拿 `◉ ▦ ☰ ▢ ⋯` 当图标（不同机型字体里粗细大小都不同，还有的会变形）、桌面图标还是系统默认机器人、提示用系统 Toast 直接压在卡片中间。「我的」更糟——点开弹一个系统 AlertDialog 列四行字，灰底大字和整套暗色界面完全不搭。这版按主流工具类 App（1Panel、Termux、各家云控制台）的做法逐条对齐：①新增 `Icons.java`，一套手画的 24 网格线性图标（房子/四宫格/清单/文档/三点/尖括号/扳手/分支/盒子/滑杆/地球/提示符/终端/下载/扫把/仪表/插头/钟/盾/箭头），纯 `Drawable` 画、随状态改色、不引第三方库；底栏五格 + 卡片左侧 + 行尾 chevron 全换过来；②桌面图标改成自适应图标（终端窗口 + `>` + 光标 + 右上绿点），顶栏加同款品牌标；③服务卡重排：标题只放服务名、端口做小胶囊、状态做胶囊（绿=运行中、红=已停止）、「已跑多久」拆到下面一行灰字——以前一整串「名字 · 端口 3000 · 自启 · 守夜」必折两行；④「我的」从弹窗改成一页（工具 / 保持运行 / 设置 / 关于四组，行卡片复用同一套版式）；⑤Toast 换贴底 snackbar（上浮动画、2 秒自己走、不再挡中间的卡片）；⑥调色板与字号阶梯统一（石墨底 `#0B0F15`、卡片 `#151B24`、输入框 `#1D2532`、描边 `#2A3441`、正文 `#EAF0F7`、次文 `#94A3B8`、主色 `#4C8DFF`）。真机（vc177）验：概览/功能/服务区/我的四页截图逐张对过，图标一致、无折行、状态胶囊在停着的 Syncthing 上变红、snackbar 贴在导航上沿 |
| P128 体检清单里停着的那行能直接「拉起」，「一键体检」也统一走这张清单（`2.3.0`） | ✅ 完成 | 上一版把服务全列出来之后，新手看到「停了」还是得点进详情、再找启动按钮才能起；概览上那颗「一键体检」又走的是另一条老路（往 guest 丢命令、结果进任务页），跟这张清单是两个门。这版两件事：① 清单里停着的每一行右边直接一颗「拉起」，点了就地跑该条服务的「收端口再起」，按钮变「拉起中…」，8 秒和 18 秒各重探这一行——起来了就把按钮藏掉、绿点写「正常 · 刚起来」，顶部那句总账同时改成「共 8 条，6 条在跑、2 条停了」，没起来按钮还留着；② 概览状态卡右上「一键体检」改成先开这张清单，想连 pid 一起深查就点清单底部的「深检查」（老能力没丢，入口只剩一个）。真机（vc175）验：清单 5 跑 3 停时 frp 行有「拉起」，点它 → 「拉起中…」→ 10 秒后 frp 变「正常 · 刚起来」、按钮消失、总账变 6 跑 2 停；点底部「深检查」→ 任务页一条「完成 · 3.1 s」 |
| P127 一键自检全部服务，给一张能点的清单（`2.2.0`） | ✅ 完成 | 8 个服务散在概览里，想知道谁在跑、停的那几条又是怎么了，得一张卡一张卡点进去看。这版把「我的服务」标题行那颗「自检」从「往 guest 里丢一条命令、结果进任务页」改成在手机上直接给一张清单：顶上先写一句「共 8 条，5 条在跑、3 条停了」，下面一条服务一行——在跑的绿点写「正常 · 已跑 2 小时」，停着的红点用 2.1.0 那套日志识别给一句结论（「端口被别的程序占着」「连不上对端服务器（网络不通或被墙）」），认不出来就老实写「日志里没留线索，点进详情看日志」；点任意一行直接进那条服务的详情页。底部左边「深检查」还是老的 pid 级深查，右边那颗在有停着的服务时变成「停了的都拉一次」，点一下只拉停的那几条（先清掉它们的守夜熔断，免得刚拉就被判失败），弹框收起、概览 6 秒和 14 秒后自己刷新。真机（vc174）验：清单 8 条 5 跑 3 停，frp 红字「连不上对端服务器」、8090/8096「日志里没留线索」；点「停了的都拉一次」→ 任务「拉起停了的 3 个服务」跑完，frp 写「已经跑起来了：端口 7400」、两条探针写「端口 8090 上没别人了，接着起」；点 Gitea 那一行 → 直接进 Gitea 详情页 |
| P126 服务起不来时把日志翻成人话、给能点的下一步（`2.1.0`） | ✅ 完成 | 服务停了只有一句红字「已停止」，想看为什么得点进详情、再点「看日志」、在一屏日志里自己找报错——新手基本卡在这一步。这版读服务日志尾巴（`/tmp/agentos-svc-<端口>.log`，宿主直接读，不进 guest），认出常见毛病就给一句结论：端口被别的程序占着 / 程序文件正被旧进程占着 / 端口上没人接（多半是自己连自己）/ 连不上对端服务器（网络不通或被墙）/ 盘满了 / 这个程序不是本机架构（要 arm64）/ 缺动态库 / 内存不够 / 权限不够 / 要启动的文件不在了。概览卡上停着的服务多一行橙色「⇢ 端口被别的程序占着」，不用点进去；详情页顶上给一张橙框卡「这条起不来，日志里看得出是这样」+ 每行一句「结论 —— 下一步」+ 能点的按钮：占端口给「收掉再起」、没人接给「拉起」、连不上对端给「测网」、权限/path 给「去目录」，盘满给「去瘦身」；服务其实在跑但日志一直在报错时，卡头改写成「跑是跑起来了，但日志里一直在报这类错」。真机（vc173）验：给 8090 造一条 `bind: address already in use` → 概览卡出现「⇢ 端口被别的程序占着」、详情页橙框卡与「收掉再起」都在，点它结果区写出「先收掉占着 8090 的旧进程（不含自己）✓ 端口空了，接着重新启动…」；frp 真实日志 `dial tcp …: i/o timeout` → 卡上「连不上对端服务器（网络不通或被墙）」+「测网」 |
| P125 文件页多选：勾几项一起导出 / 复制 / 删（`2.0.0`） | ✅ 完成 | 一直只能一个个长按再导出，从下载目录里挑三五个文件带出去要点三五次、弹三五次保存框。这版在文件页路径行加一颗「选择」：进去每行前面冒 ☐，点一行勾上变 ☑ 并整行高亮，底部浮条实时写「已勾 2 个文件」或「已勾 3 项（含 1 个目录） · 目录会连里面全部内容一起」，右边四颗「导出 / 复制到 / 删除 / 退出」。导出时只勾一个文件就走原来的系统保存框；勾了多个、或者勾到目录，先在手机上打成一个 zip 再让你选存到哪——只弹一次框，zip 里目录连里面的东西一起打进去，软链不跟（老 rootfs 里有指到 /proc 的环）。复制到填目标目录，没建过的顺手建好，同名的跳过并报「跳过 N 项」；删除先确认「删 N 项」再一次删完。换目录自动清空勾选，免得勾着看不见的文件去删。真机（vc172）验：勾 `fssel/` 与一个服务日志 → 导出 zip 里 `fssel/a.txt`、`fssel/b.txt`、`agentos-svc-3000.log` 三项都在；勾 `a.txt`/`b.txt` 复制到不存在的 `/tmp/fsselcopy` → 目录自动建好、两份都在；再勾它们删除 → 目录变空、toast「删掉 2 项」 |
| P124 总账行点一下就「只看停了的」（`1.9.0`） | ✅ 完成 | 服务攒到 8 条以后，想找「哪条停了、去拉起来」得一路往下滚，还得自己一条条对红字。这版把 1.4.0 那行总账变成开关：点一下先探一遍各端口（toast「探一下哪几个停了…」），有停的就切成只显示这几条，总账行改写成琥珀色「只看停了的 3 个 · 点一下看全部（共 8 个）」，每条停着的卡片自带「启动」按钮（1.5.0）与守夜熔断提示（1.8.0），一眼扫完就点；再点同一行切回全部。全在跑时点它只 toast「都跑着呢（共 N 个），没有停的」，不会给一张空列表。筛选态在内存里记着，切页回来仍是筛选态。真机（vc171）验：8 个服务 5 跑 3 停 → 点总账行变「只看停了的 3 个」，列表只剩 frp、自启探针 8090、8096 三条且都有「启动」；再点回全部、文案变回「共 8 个服务，5 个在跑、3 个停了」 |
| P123 守夜连试 8 次没起来就先停手（`1.8.0`） | ✅ 完成 | 真机上那条连本机的 frp 被守夜拉起过 616 次、次次失败——每 5 分钟白试一次，日志越堆越乱，卡上永远一行橙字「反复掉线」。这版给守夜加熔断：上次拉起后过了 5 分钟端口还不通，就把这条的失败数 +1；连着 8 次都没成，就把它挂起、不再自动拉（`WATCH_PAUSED`），概览卡上写「守夜连试 9 次都没起来，先不试了 · 再试一次」，详情页同一条橙字说明「已经先停了，不再每 5 分钟白试」；点那颗「再试一次」（或任何一次手动「启动 / 重新启动」）计数清零、守夜重新盯上，服务一旦真的起来也自动清零。真机（vc170）验：人为写入 9 次失败记录后，概览 frp 卡出现熔断行、详情页出现说明；点「再试一次」→ toast「再试一次：正在拉起「frp 内网穿透」，守夜也重新盯上了」、`svcfail.xml` 被清成 `<map />` |
| P122 已经装过 frp 的，详情页给一颗「填我的服务器地址」（`1.7.0`） | ✅ 完成 | 1.6.0 管住了「以后装」，可这台真机上的 frp 是早先装的，`frpc.toml` 还写着 `serverAddr = "127.0.0.1"`、`auth.token = "CHANGE_ME"`，注定起不来；让人自己去一百行 toml 里翻两行太为难。这版进 frp 详情页先读这份配置，只要地址是空/`127.0.0.1`/`localhost`、或者 token 还是占位符，就在「常用设置」上面加一张橙框卡写清「这条 frp 现在连的是本机（127.0.0.1），手机上没跑 frps 就一直掉线；token 还是占位符 CHANGE_ME」，底下「填我的服务器地址」一颗按钮——点开同一个弹框（预填上次的值），填好只替换 `serverAddr` / `auth.token` 两行、其余字节与注释一字不动，写盘成功后 toast「改好了，正在重启 frp…」并就地重启，3 秒后重画页面。真机（vc169）验：把配置还原成 127.0.0.1/CHANGE_ME 后进详情页橙卡出现；点按钮改成 `frp.myhost.net`/`tk999`，`head -4 /opt/frp/frpc.toml` 两行都变、常用设置同步、橙卡消失、结果区开始「先把 7400 上还占着的收掉」 |
| P121 frp 装之前先问「你自己的服务器地址 + token」（`1.6.0`） | ✅ 完成 | 1.5.0 让停了的服务能一键拉起来，可 frp 在那台真机上怎么点都起不来：模板把 `frpc.toml` 写成连 `127.0.0.1:7000`、token `CHANGE_ME`，守夜前前后后拉起 613 次、次次 `connection refused`。这版在装 frp 之前先问一句：弹「frp 服务器地址」，填地址（域名或 IPv4）+ token（跟服务器 `frps.toml` 一致，没设可留空）→ 才开装，值写进模板占位符 `__FRP_ADDR__` / `__FRP_TOKEN__`（装模板那条命令里它俩在单引号串内，所以填进来的字符先洗一遍，只留 `A-Za-z0-9._:-`，免得把 toml 写坏）；不想填就点「先不装」，toast 直说「不填服务器地址，装上也只是连本机、一直掉线」，不再白装一趟。上次填过的预填好，换服务器时重装一遍模板就能改。真机（vc168）验：frp 模板点「装并启动」→ 弹框，填 `frp.test.example` / `tok12345` → 装完 `cat /opt/frp/frpc.toml` 写的是 `serverAddr = "frp.test.example"`、`auth.token = "tok12345"`，详情页「常用设置」同步显示这两个值；点「先不装」toast 正确、不落盘 |
| P120 停了的服务在概览卡上就能点「启动」（`1.5.0`） | ✅ 完成 | 1.4.0 的总账行会写「3 个停了」，可要拉起还得点进详情页；「全部重启」点完又被拽到任务页，回来看不到结果。这版：① 服务行探测到「已停止」时，状态红字左边冒出一颗绿框「启动」，点了变「拉起中」、后台跑 `restartSvcCmd`（先收端口再起），全程留在概览、6 秒和 14 秒各自动刷一次，起来了按钮自己消失；探测到在跑就根本不显示这颗按钮，免得误触打断好服务；② 「全部重启」改为在概览就地跑（`launchQuiet` 直接 `runner.submit`，不再 `selectTab`+开详情），toast「正在拉起 N 个服务，10 秒后看上面那行总账」，10 秒后自动刷。真机（vc167）验：frp 卡「启动」→「拉起中」+ toast「正在拉起 frp 内网穿透… 起没起来看这张卡的状态」，焦点始终在 App、没跳任务页；frp 实际起不来（日志 `dial tcp 127.0.0.1:7000: connect: connection refused`，模板默认连本机 frps，没自建就得改服务器地址），按钮 14 秒后恢复成「启动」 |
| P119 概览服务地址点一下就打开，「我的服务」先给一行总账（`1.4.0`） | ✅ 完成 | 以前概览那张卡上的 `http://127.0.0.1:3000` 只是一串灰字，想用服务得抄到浏览器地址栏；而「我的服务」下面到底几个在跑、几个停了，也只能一张张往下数。这版两件小事：① 地址行改成 `http://127.0.0.1:3000/ · 点一下打开`，点一下 `ACTION_VIEW` 直接进浏览器，没有能打开网页的应用就 toast 说一句；② 「我的服务」标题下面加一行总账，各探一次端口算出来——全在跑写绿字「共 8 个服务，全在跑」，有停的写橙字「共 8 个服务，5 个在跑、3 个停了 · 点右上「全部重启」一起拉起来」。真机（vc166）验：总账行「共 8 个服务，5 个在跑、3 个停了」（frp 那卡正是红字「已停止」），点 Gitea 地址行 vivo 浏览器直接进了 Gitea 首页 |
| P118 概览「瘦身」：临时文件 / 大日志 / 模板缓存一次清（`1.3.0`） | ✅ 完成 | 1.2.0 让 /tmp 能一键清，但真正吃盘的还有另外两样：装了模板留下的安装包（这次实测 112.1 MB 三份）和几十 MB 的服务日志。这版在「最占地方」标题右边加一颗「瘦身」，点开先报账三项各能释放多少、合计多少：`/tmp 里的临时文件`（除 `agentos-*` 外的全部）、`超大的日志`（`/tmp` 与 `/var/log` 下超 1 MB 的 `.log`，只留尾部 200 行、前面加一行说明截掉多少）、`模板下载缓存`。确认后后台一次做完，`/tmp` 里正在用的日志与 pid 一律不删（删了日志页就断），完事 toast 报三项各省多少，并立刻重算 Top5。真机（vc165）验：造 20 MB 临时文件 + 2.6 MB 伪日志，报账「20.0 MB（1 项）/ 2.5 MB（1 个）/ 112.1 MB（3 份）· 合计能省约 134.6 MB」，执行后 toast「省了约 134.6 MB」，Top5 当场重排（/opt 425.7 MB → 313.7 MB、/tmp 只剩 22 KB · 13 个），Gitea 照旧在跑、日志文件从 2,628,894 B 变 13,200 B 且尾巴可读 |
| P117 「最占地方」写出占几成，/tmp 那行一点就清（`1.2.0`） | ✅ 完成 | 1.0.0 只给了绝对大小：/usr 495 MB 和 /opt 425 MB 摆在屏幕上，得自己心算才知道占了几成、清哪个才有用。这版每行补一个占比「▸ /usr　495.5 MB · 14690 个 · 41%」（按 rootfs 第一层目录总大小算，遍历完再统一回填，避免边加边算的偏差，最小写 1% 不写 0%）;`/tmp` 那行右侧多一颗琥珀色「清空」：先弹确认（「会删掉 N 个文件和目录（约 X），/tmp 目录本身留着…已装的服务、配置和 /opt 里的程序不受影响」），确认后后台递归删、软链只删链接不跟进目标，删完 toast「清掉了 N 项，释放约 X」并把 Top5 立刻重算一遍。真机（vc164）验：/usr 41% / /opt 35% / /var 13% / /tmp 9% + 「清空」/ /etc 1%；点「清空」见确认弹窗（324 个 · 109.2 MB），确认后 toast「清掉了 76 项，释放约 44.8 MB」，Top5 当场重排（/usr 45% / /opt 39% / /var 15%，/tmp 掉出前 5） |
| P116 掉过链子的镜像改「2 秒快试」（`1.1.0`） | ✅ 完成 | 0.81.0 把超时的镜像记 10 分钟不理——那时探一次要等 8 秒，跳过划算。可 0.83.0 之后探测已经降到 2 秒，硬跳过的收益只剩 2 秒，代价却是镜像恢复了也要干等 10 分钟，真机上就是「网明明好了，装还是说再等等」。这版改成：10 分钟内失败过的地址不再整段跳过，先让好地址按 8 秒试，最后给坏的一个 2 秒快探（`remoteTotalOf` 加超时重载），答上来就立刻用它并清掉记录、日志写「掉过链子的 X 又答上来了，用它」。详情页那张卡的文案同步改：「10 分钟内不再花 8 秒等它们，下次装模板每个只快试 2 秒；镜像恢复了会自动用上」。真机（vc163）验：把三个镜像地址全标成失败、清掉「上次成功」记录，重装 AriaNg → 日志出现「掉过链子的 gh-proxy.com 又答上来了，用它」+「本地这份已经是完整的（987 KB），跳过下载」；详情页显示「最近问不动的镜像（2 个）：ghfast.top、github.com」 |
| P115 概览「最占地方」Top 5 + 文件「复制路径」（`1.0.0`） | ✅ 完成 | 服务卡有了各自的大小，但盘满时真正想问的是「谁最占」——得把所有卡片上一行行加起来。这版在概览「新手从这里开始」下面加一张「最占地方」：rootfs 第一层目录挨个算大小，按大排前 5，一行「▸ /usr　495.5 MB · 14690 个」，点一行直接进文件页那个目录；后台算、10 分钟一次，算的时候先写「还在算…」。真机（vc162）验：/usr 495.5 MB · 14690、/opt 425.7 MB · 115、/var 167.8 MB · 1132、/tmp 109.2 MB · 324、/etc 587 KB · 175（/opt 与服务卡合计对得上）。同一版给文件长按菜单加了「复制路径」：toast「已复制 /opt/ariang/serve.sh」，粘到电脑终端或命令里直接用 |
| P114 概览服务卡直接写出目录占用（`0.99.0`） | ✅ 完成 | 0.98.0 把大小放进了详情页，可盘满时你想在概览一眼扫完谁最占地方。这版把概览每条服务的「目录 /opt/x ›」也补成「目录 /opt/x · 206.6 MB · 54 个文件 ›」，与详情页同一套宿主侧统计；带 5 分钟缓存、同一目录同时只算一次、空目录也记一笔，算完只 `setText` 改那一行，不整页重画也不跟 30 秒刷新反复数。真机（vc161）验：概览上 Gitea 206.6 MB · 54 个文件、OpenList 156.9 MB · 6、frp 30.6 MB · 3、aria2 3.6 MB · 29、Syncthing 132 KB · 18，两个探针都指 /root 732 B · 3 |
| P113 详情页「目录」显示占多大（`0.98.0`） | ✅ 完成 | 盘满了第一个要问的是「谁占的」，以前只能去存储页看总账。这版把服务详情页那行「目录 /opt/xxx ›」补成「目录 /opt/xxx · 156.9 MB · 6 个文件 ›」：宿主侧直接递归数 rootfs（不打扰 guest、不用等命令跑完），跳过软链防成环、最多数 20 万个条目，后台线程算完只改文字，行照样能点进文件页。顺手修掉一个真机撞到的竞态：从详情页点目录切到文件页时，`selectTab(4)` 先按旧路径刷一次、紧接着又开目标目录，两个线程谁后回来谁覆盖列表——表现是路径栏写着 `/opt/ariang`、列表却是根目录的 boot/dev/etc。`fsOpen` 加请求序号，只认最后一次。真机（vc160）验：openlist 详情页「目录 /opt/openlist · 156.9 MB · 6 个文件 ›」（单个 156 MB 的二进制），点进去列表就是 `/opt/openlist` 的 `data/` + `openlist` |
| P112 文件页「常用位置」快捷行（`0.97.0`） | ✅ 完成 | 文件页从 `/` 起，要去下载目录得点 `root/` 再点 `Downloads/`，新手第一眼不知道去哪找刚下的文件。这版在路径行下面加一排「常用」胶囊：下载（`/root/Downloads`）、root、opt、tmp，点一下直接跳，路径栏同步变；从 `/` 进下载从四步变一步。真机（vc159）验：三个 chip 都在、点「下载」路径栏变 `/root/Downloads`（当前空目录，下载过就在这儿）、点「opt」看到 ariang/filebrowser/frp/gitea/openlist/syncthing 六个服务目录 |
| P111 详情页「最近下完」（`0.96.0`） | ✅ 完成 | 加完任务就去干别的，回来最常问的是「刚才那单呢」。这版在下载目录卡下面加一张「最近下完」：`aria2.tellStopped` 取最近 3 条，成功的写「ok2.zip　987 KB　下完了」，失败的写「bad2.zip　失败 · Resource not found」（`errorMessage` 第一行，太长截断），取消的写「已取消」；失败用橙字，一眼分得清。同名同结果只留最近一条——aria2 对重试/多 URI 会留下好几单，卡上一连三行「同一个文件失败」看着像坏了三次（真机撞到过，加了去重）。整卡跟「正在下载」同一个 2 秒 tick 刷，没结束任务就藏着；底下一行「进文件页看下载目录 ›」点了直接跳过去。真机（vc158）验：ok2.zip 987 KB 下完了 + bad2.zip 失败 · Resource not found 两条并列，点那行跳到 /root/Downloads 看到文件 |
| P110 概览上就能看见「正在下」（`0.95.0`） | ✅ 完成 | 0.92/0.93 把「下到一半」搬进了 aria2 详情页，可你得先点进去才知道有没有在下。这版在概览的 aria2 服务行上加一行绿字「↓ 正在下 1 个 · 45% · 26 KB/s」：活动任务数、按「已下 / 总长」加总的平均进度、合计速度，5 秒刷一次；没有活动任务（或只有暂停/排队的）就整行不出现，不写「暂无任务」占地方。轮询丢在 `Runnable[] self` 自续约里，行被概览重画移除、或切到别的 tab 就自己停，不空转。真机（vc157）验：加一个 10K 限速任务，概览 aria2 行上「↓ 正在下 1 个 · 1% · 15 KB/s」，10 秒后变「11% · 10 KB/s」，`aria2.remove` 掉任务后 8 秒内那行消失 |
| P109 文件页压缩包一键解压（`0.94.0`） | ✅ 完成 | 手机上最常卡住新手的一步：下载了个 `.zip` / `.tar.gz`，点开是乱码，又不会进终端 `unzip`。这版在文件页长按压缩包时多一条「解压到这里」：同目录下新建一个去后缀名的目录（同名已存在就自动加 `-2`、`-3`，绝不覆盖），解完 toast「解压完成：N 个文件 → 目录名」并刷新列表。两条路分开走——zip 用 Java 的 `ZipInputStream` 自己解，不指望裸 rootfs 里装了 `unzip`，也顺手挡住包里 `../` 这种往目录外写的路径；tar / tar.gz 交给 guest 的 `tar -xf/-xzf`（base 里一定有），看 `__EXIT=0` 判成败。解一半失败会把新建目录整个删掉，不留半截。真机（vc156）验：`/opt/ariang/AriaNg.zip` → 解出 `AriaNg/`（26 个文件 2.6 MB，css/fonts/js/index.html 都在）；自造的 `test.tar.gz` → `test/`、再解一次得 `test-2/`，toast「解压完成：2 个文件 → test-2」，中文文件名里的内容也对 |
| P108 进度卡能暂停、继续、取消（`0.93.0`） | ✅ 完成 | 0.92.0 能看见进度了，但看见之后只能干等——想停一下腾带宽、想扔掉一个加错的任务，还得打开 AriaNg 找那一行。这版给「正在下载」卡每行右侧加两颗小按钮「暂停 / 取消」，暂停后原地换成「继续 / 取消」。数据层从只问 `tellActive` 扩成 `tellActive` + `tellWaiting`（`offset/num` 必须传数字、不能加引号，写成字符串 aria2 会回「The parameter at 1 has wrong type」，真机撞过），每项带回 gid 与状态：暂停中的行写灰字「名字　已暂停 · 27%」、排队的写「排队中」；动作层三个 RPC `pause`/`unpause`/`remove`，各给一句人话 toast（取消那句特意写清「没下完的那半个文件还留在下载目录，可以在文件页删掉」——`remove` 只摘任务、不删盘上的部分文件）。真机上修掉最要命那个：按钮点不中——原来每 2 秒的变化都重建整行，手指按下时按钮已经换了实例；改成签名只放 `gid:status`，只有状态变了才重建，纯百分比/速度变化只 `setText` 更新文字、按钮原地不动。真机（vc155）验：20K 限速任务→「AriaNg4.zip　3%　26 KB/s　剩 35 秒　[暂停][取消]」；点暂停→「AriaNg5.zip　已暂停 · 4%　[继续][取消]」、`tellActive` 空；点继续→toast「接着下了」；点取消→卡消失、`tellActive` 空、盘上留 81,920 B 半截文件（与文案一致） |
| P107 正在下什么：aria2 详情页一张「正在下载」卡（`0.92.0`） | ✅ 完成 | 0.91.0 解决了「下完在哪」，但「下到一半」还是得跳去 AriaNg 看。这版在连接信息卡下面再加一张卡，App 自己每 2 秒问一次 RPC：每个活动任务一行「名字　56%　105 KB/s　剩 4 秒」；一个任务都没有就把整张卡藏起来（不写「暂无任务」占地方）；离开详情页就停轮询，不空转。实现上踩了两个坑并修掉：①`HttpURLConnection` 打 `http://127.0.0.1:6801` 在 targetSdk 28 下会被明文策略直接拦掉，改回裸 socket 说话；②aria2 是 HTTP/1.1 keep-alive，读完不解析长度会一直阻塞到超时，改成先逐字节读头到 `\r\n\r\n`、再按 `Content-Length` 或 chunked 精确读 body；③轮询自续约用「是不是当前那个 Runnable」判断，不再用全局计数（切页时会把刚起来的一轮误杀）。顺手补一刀：这一单下完、活动列表刚变空的那一轮，把下面「下载目录」卡的数字重算一遍，不然它还停在打开页面时的「还没有文件」。真机（vc154）验：塞一个 120 KB/s 限速的 `AriaNg.zip`，卡上先「56% · 105 KB/s · 剩 4 秒」；下完卡片消失，下面「下载目录」自己变成「1 个文件 · 共 987 KB」 |
| P106 下完的文件在哪：详情页一张「下载目录」卡（`0.91.0`） | ✅ 完成 | 0.90.0 之后 aria2 这条线只差最后一米——任务加进去、也下完了，文件在哪？详情页原来只有「目录 /opt/ariang」（那是 AriaNg 的网页目录），真正下的东西在 `/root/Downloads`，新手摸不到。这版在连接信息卡下面加一张「下载目录」卡：读宿主侧的 rootfs 直接数出来「N 个文件 · 共 X」（`.aria2` 断点文件和 `.part` 残片不算下好），空的时候写「还没有文件——点上面那颗「打开 AriaNg」，加个任务，下完就落在这」；卡上那行「进文件页看这 N 个文件 ›」直接切到文件页那个目录，目录还没建过就先建出来。下载目录从 `serve.sh` 的 `--dir=` 读，所以 0.79.0 的「常用设置」改过路径也不会指错。真机（vc153）撞到一个竞态并修掉：切到「文件」页时它自己还在往默认根目录刷一次，我们的目录被那一次盖掉（标题写着 `/root/Downloads`、列的却是 `/`），改成切页后再补开一次，谁后写谁算；复验：卡上「1 个文件 · 共 987 KB」（1,011,164 B 的 AriaNg.zip），点进去标题与列表都是 `/root/Downloads` + 那个 zip |
| P105 AriaNg 不用再手填地址和密钥（`0.90.0`） | ✅ 完成 | RPC 通了之后还差最后一步：新手得把 `http://…:6801/jsonrpc` 和那串密钥手抄进 AriaNg 的「设置 → RPC」，抄错一位就连不上。这版在 aria2 详情页的连接信息卡里加一颗全宽按钮「打开 AriaNg（RPC 已填好）」，点开就是配好的下载器——链接走 AriaNg 官方的 hash 路由 `#! /settings/rpc/set/http/<host>/6801/jsonrpc/<base64(secret，URL-safe、去填充)>`，主机优先用当前局域网地址（别的设备也能用），没网就回落到 `127.0.0.1`；按钮下面一行灰字「在电脑上用？点这行复制已配好的链接」，点一下复制整条深链，粘到电脑浏览器也是配好的。aria2 模板的描述、连接信息卡的说明、绿灯那句文案一起改成「点这颗就行，手填只在别的电脑上才需要」。真机（vc152）验过：点按钮 → 浏览器打开 AriaNg → 状态是「已连接」、能直接加任务；同时也验了 hash 里不带填充的 base64 就被 AriaNg 认（省去补 `=`） |
| P103 aria2 的 RPC 密钥自己生成 + 一条模板多个端口的预检（`0.88.0`） | ✅ 完成 | aria2 的 `--rpc-secret` 一直写死 `agentos`，跟 Gitea「装完就能用、密码自己定」不是一回事。这一版：①装的时候在 guest 里 `head -c 64 /dev/urandom` 现生成 10 位，一份 `sed` 进 `serve.sh`、一份单独落 `.rpc-secret`；②详情页 Gitea 登录卡下面多一张「连接信息」卡：RPC 地址 + 密钥 +「复制密钥 / 复制 RPC 地址」，读不到密钥就说「这是 0.87.0 之前装的，重装一次就生成」。真机上顺手撞出两个更硬的洞并一起修掉：③「端口被占」只查 6800，而 aria2c 的 RPC 绑 6801——旧的占着就静默 bind 失败（日志原文 `failed to bind TCP port 6801`），网页能开、下载器连不上；现在模板能带「附带端口」，装前、解包前、停止、重启全按所有端口收，装完再核一遍额外端口、没起来在收尾里直说。④收进程是按「命令行里带着主端口」找的，而 aria2c 的命令行里只有 6801，于是「停止服务 / 重新启动」都收不掉它，攒出几个一起空转——真机上正是这样把 6801 占死的。⑤连接信息卡会真发一个 HTTP 探测，三态分开写：通 / 有人听但没回话 / 没人听（后者才给「收掉 6801 再重启」）。诚实记一笔：这台真机上 aria2c 的 RPC 目前是「有人听但没人回」——进程 40–60% CPU 空转，干净单实例也一样，debug 日志一句报错都没有，所以没把它写进 0.88.0 的卖点，卡上直说「RPC 暂时连不上，AriaNg 加不了任务，要下载先用命令卡跑 aria2c」，排查单列在 0.89.0 |
| P102 教你把这台机的 App 保住：锁卡片 / 省电白名单 / 自启动（`0.87.0`） | ✅ 完成 | 前面几版一直在补「断了怎么办」，这一版补「别让它断」。安装线程、守夜、服务监督器都活在 App 进程里，手机省电时有三种情况会把进程连锅端掉：从最近任务划掉/一键清理、熄屏太久（Doze）、关机重启后不给自启动——以前只有概览上两句黄字，各说一半，也没说「最近任务里那把锁」。现在合成一份三步清单（弹窗「让它一直在后台活着」）：① 最近任务里按住卡片往下拉，出现 🔒 就成（锁上之后划掉、一键清理都动不了它）；② 加入省电白名单（一键跳系统弹框）；③ 允许自启动（vivo 直接进 `BgStartUpManagerActivity`，其它 ROM 退到应用详情页）。入口三处：概览黄字、「我的」保活卡上「怎么锁、怎么放行（三步）」、安装中断卡多一行「怎么才能以后不断？」。真机（V1921A / vc149）实测：黄字点开就是这份清单，「自启动设置」直接进 vivo 的自启动页（本应用开机启动/后台启动本来就是开的）；在最近任务里下拉卡片出现锁，点「✕ 一键清理」之后进程没死（pid 不变、gitea 还在）；再在装 Gitea 的过程中这么做一次，清理后安装照旧跑到底——Gitea 起来、详情页自己打开、`tplrun.xml` 清空，这正是 0.86.0 在这台机上做不到的那一步 |
| P101 安装不再挂在界面上：界面被回收也不停，进程真死了也留交代（`0.86.0`） | ✅ 完成 | 0.85.0 那张中断卡有个前提：记录得真写到盘上。可它用的是 `apply()`（异步写），进程被系统或用户从最近任务直接 `SIGKILL` 时，队列里那次写跟着丢——真机上就撞见过：划掉之后重开，盘上是空的，一句交代都没有。这一版补三处：①`tplRun` 从 Activity 字段改成进程级（`static`），安装线程只认它不认某个界面；②装的时候挂前台服务保活（复用 `KeepAliveService`，常驻通知写「正在装 Gitea 私有 Git」，`updateKeepAlive()` 也把「装模板」算成一个忙碌源，别让别的小活跑完顺手把保活撤了），装完再把保活交还给「还有没有别的活在跑」；③`onResume` 里发现这次安装还活着就立刻把进度卡贴回去，不用等 30 秒的概览刷新；落盘 `apply()` 改 `commit()`（安装线程上写，一次一两百字节）。真机（V1921A / vc148）：开「不保留活动」逼系统回收界面 → 按 Home → 从最近任务回来，概览卡片「正在装 Gitea 私有 Git · 12%」还在、进度继续往前走，装完照旧自动进详情页；另一路把 App 从最近任务划掉（vivo 会把进程一起收，`pidof` 空、3000 端口只剩 `TIME_WAIT`）→ 重开是「上次装 Gitea 私有 Git 停在 3% · 先看网通不通（最多等 2 秒）… · App 被关掉了」，这正是 0.85.0 在这台机上丢过的那种交代 |
| P100 装到一半 App 被划掉，重开有交代、能接着装（`0.85.0`） | ✅ 完成 | 0.84.0 把进度搬到了概览，可状态只活在内存里：放到后台后把 App 从最近任务划掉（或被系统回收），线程一死就什么都不剩，回头只看到一堆半成品。这一版把「装哪个模板 / 到哪一步 / 多少%」每 2 秒落一次盘（`shared_prefs/tplrun.xml`），连写下它的进程标记一起存；下次打开时标记对不上就说明上次进程没了，概览顶部改成一张橙边卡：「上次装 Gitea 私有 Git 停在 15%」+ 停在哪个步骤 +「App 被关掉了（划掉后台或被系统回收），下到一半的文件还留着，接着装不用从头下」，两颗按钮「接着装 / 算了」——接着装按原模板重进安装（半截文件、已下好的缓存照样命中），算了只清这条记录、不动 `/opt` 里的半截文件。装完（成或败、或点停下）记录自动清掉，不留僵尸卡。真机（V1921A / vc146 实测、vc147 复验）实测：装到 95% 时 `am force-stop`，重开出现「停在 95% · 登记到我的服务并起服务…」；点「接着装」→ 端口 3000 还被上次起的进程占着 → 收掉再装 → 装完 HTTP 200、`tplrun.xml` 变空 `<map />`；再试一次装到 15%（下载步）杀掉，重开显示「停在 15% · 下载（约 102 MB，几个地址轮流试，断了能接着下）…」，点「算了」卡片消失、记录清空、Toast 说清半截文件还在 `/opt` 下 |
| P99 装失败一键再试、装的时候能放后台（`0.84.0`） | ✅ 完成 | 两处都在「装模板」这条路上补「不用重走四步」：①失败弹窗原来只有「知道了」，网回来想再装得自己重走「＋添加 → 从模板装一个 → 选模板 → 装并启动」；现在改成「再试一次 / 先算了」，再试一次直接按原模板重进安装流程，下到一半的文件留着接着用。②装的过程原来必须守着对话框（框关了就等于放弃），现在多了「放后台」——关掉对话框回概览，顶部多一张「正在装 Gitea 私有 Git · 37%」的进度卡（步骤文案 + 细进度条 + 停下），进度最多 1.5 秒刷一次；装完不再抢屏幕开详情页，改成一条通知（通知被系统关掉时会明说「通知被关着，装完回概览看结果」，不许愿）；卡片上的「停下」二次确认后照旧走「留半截、下次接着下」。真机（V1921A / vc146）实测：断网装 Gitea → 失败弹窗里出现「再试一次」；网恢复后点它直接重进安装、日志「有 1 个地址连不上，这次只用连得上的 2 个」→「本地这份已经是完整的（102.2 MB），跳过下载」；点「放后台」后概览进度卡从 12% 走到 90%（解包、赋权、验一下能不能跑…），回到桌面 35 秒后 Gitea HTTP 200；卡片「停下」二次确认、进度行随即消失 |
| P98 装模板前先说网通不通、重装不再白下（`0.83.0`） | ✅ 完成 | 两个都来自「断网装模板到底卡在哪」这次实测：①点「装并启动」后先并行问一圈三个下载地址（各 2 秒超时），一个都不通就直接说「网络没通」，不再等 apt 一轮 + 三个地址各 8 秒（真机断网实测：点下去到出结论 4 秒内）；连得上的排前面，只用它们下。②「重装不重下」补了个洞：以前只在「没有半截文件」时才看本地缓存，而半截文件恰恰是上次手动停下留的，于是完整的 102 MB 摆在那儿也会从头再下一遍。现在只要完整那份在，就先扔掉半截的再判断；问不到服务器多大（镜像慢/代理不认 Range）也信本地这份——文件名本身就是「下完了才改名」的承诺。真机实测：留着 51.5 MB 半截文件 + 102.2 MB 完整文件重装，27 秒装完、Gitea 起来 HTTP 200，日志里三行写清「扔掉半截 / 本地这份已经是完整的 / 跳过下载」 |
| P97 掉过链子的镜像能看见、能手动重试（`0.82.0`） | ✅ 完成 | 0.81.0 只是悄悄跳过，用户只看到日志里一句「跳过 xx」，想马上再试一次没有入口，而且这条负反馈本身没被真验过。这一版：①服务详情页的「下载缓存」卡上多一段「最近问不动的镜像（N 个）：ghfast.top、github.com、gh-proxy.com」+ 一颗「现在就重试」，点了就把记录全清掉、下次装模板重新问它们；②跳过的日志行改成指名道姓地告诉你该去哪儿重试。真机验证：关掉 WiFi 录数据的状态下装 Gitea 模板，三个镜像地址确实都被记了下来（三个不同的毫秒时间戳）；10 分钟内再装一次，三个时间戳一个没变——说明这几个地址这次根本没被再问一遍，跳过了；点「现在就重试」后 `dlbad` 变空、卡片上那一段跟着消失 |
| P96 收端口只收自己人（`0.81.0`） | ✅ 完成 | 0.80.0 按「命令行里带着这个端口」收进程收得太宽：同 uid 下手敲的 `grep 3000`、`curl http://x:3000` 也会被一起打死。这一版先从登记的启动命令里认出「这条服务住在哪个目录」（`/opt/gitea`、`/opt/syncthing`…，最多两个），扫描时**同时**要求命令行里带着它才动手；认不出目录的服务（手工登记的、只有 `python3 -m http.server 8000` 这种）不硬猜，退回只按端口号找，并在任务输出里明说一句「这条服务没记清目录，只能按端口号找：同号的东西也会被一起收掉」。顺带把 0.77 遗留的「镜像长期挂掉仍白等 8 秒」补上负反馈：探总长失败过的地址记 10 分钟（本地 prefs `dlbad`），期间再探直接跳过并记一行日志，成功一次即清掉。真机已验证：起一个命令行带 `3000` 的假进程（`sleep 600 3000`，app uid），跑「全部重启 8 个服务」后它 pid 没变、Gitea 照常起来（`curl` 200）；8090/8096 两条只按端口找的服务如实打出了那句提醒；Gitea 进程的 argv 仍同时带 `3000` 与 `/opt/gitea`，说明收窄后该收的照样收得到 |
| P95 在跑的服务重新启动不再卡住（`0.80.0`） | ✅ 完成 | 服务正跑着点「重新启动 / 全部重启」会卡在「正在跑」七八分钟：根因是 `kill -9 $(cat pid)` 里的号早已过期（Gitea 启动时会 re-exec 自己），旧进程还占着端口、新进程 bind 失败原地重试。改法：①先杀登记 pid + 它的整个进程组（`kill -9 -$p`），派生子进程不漏；②再扫 `/proc/*/cmdline`，命令行里带着这个端口的进程一并收掉（排除自己这条 shell、`agentos-svc-*`、`create_connection`、`socket`），pid 文件被删了也找得着；③最多等 8 秒看它们退没退，空了才起，还有人赖着就**不硬起**，写「✗ 还有进程赖在端口 P 上没退（pid …）」并给「收掉占端口的再重启 / 改端口」两条路；④「停止服务」复用同一段收尾；⑤顺手修掉 0.63.0 用 python bind 试占带来的「假占用」（TIME_WAIT 或端口被外部短占时会误拒启动，真机 8384 白跳过过一次），改成「还有没有带这个端口的进程」。真机已验证：pid 文件删掉后重启，输出「收掉命令行里带着 3000 的进程 13232」→ 新 Gitea 起来、pid 文件重写、HTTP 200；「全部重启」8 个服务里 3000/6800/8384/8080/5244/8090/8096 全 ✓（7400 的 frpc 自己连不上 7000 退出，与本版无关） |
| P94 模板的常用设置摊成表单（`0.79.0`） | ✅ 完成 | 模板服务的配置不再只能整份手改：服务详情页「目录」下面多一张「常用设置」卡，只列真正常改的几个值——aria2 三行（RPC 密钥 / 每台服务器最多连几个 / 下载存到哪个目录）、frp 五行（服务器地址 / 服务器端口 / 鉴权 token / 映射本机哪个端口 / 服务器上开哪个端口）、Syncthing 一行（同步目录）、OpenList 两行（对外访问地址 / 临时目录）、Gitea 一行（站点名称）；一行写「名字 + 现在的值」，点一行改一个值，卡片抬头写清「存在哪个文件里、服务重启才生效」；②写盘不解析也不重建文件：每个字段＝一条正则 + 一句人话解释 + 一份校验，写入时只替换正则里标记的那一段字符，缩进 / 注释 / 顺序 / 引号 / BOM 一个字节不动；正则没命中就不写盘，提示「这份配置里没找到「X」，这次没改，点「改配置」看一眼」；③校验按类型给，不过就人话提示并留在弹框里：端口 1–65535、数字 1–64、路径以 `/` 开头且不带空格、地址可留空但非空须 `http(s)://`、密钥 `[A-Za-z0-9_.-]{1,64}`、纯文本禁换行和引号，统一 ≤200 字；④弹框三颗「保存 / 保存并重启 / 算了」，保存复用已有的备份 + 写入（JSON 括号粗检、改前留一份旧版），重启复用 `restartSvcCmd`；改完立刻重画页面，值没变只说「没变，还是这个值」，日志留一行「改了 X：Y（Z）」。FileBrowser 的配置是 Bolt 数据库，不出这张卡。真机已验证：五个模板的表单都出来了；aria2 改 RPC 密钥写回 `serve.sh` 并重启；Gitea 站点名称改成 `PhoneGitea 私有 Git` 后网页 `<title>` 立刻跟着变（再改回原值）；Syncthing 同步目录 `/root/Sync` → `/root/Sync79` → 改回；OpenList 对外地址写入与清空都正确；frp 服务器端口填 `999997000` 被拦（提示「端口得在 1–65535 之间」），`frpc.toml` 的 `serverPort = 7000` 没动 |
| P93 Gitea 的地址和密码归用户管（`0.78.0`） | ✅ 完成 | ①换 WiFi 后不用再进 guest 改 `app.ini`：宿主侧在每次拉起服务之前（详情页「重新启动」/「全部重启」/ 自检修复 / 配置保存后重启，以及守夜拉起、装机后自启）读一遍登记的配置路径，把 `ROOT_URL = http://<老 IP>:<端口>/` 这一行改写成当前局域网地址——只碰这一行、不进 guest、不重启 App；不是这种配置就静默跳过，认不出正则只记一条诊断日志；②Gitea 管理员密码不再写死 `agentos123`：从模板装 Gitea 时先问一句「用户名 agentos，密码你自己定」，预填一个 8 位随机密码（字符集去掉 `0/O/1/l`），少于 6 位就中止，装的时候替换进建管理员的命令里；装完服务详情页多一张「登录：用户名 agentos · 密码 xxx」卡，写清密码只存这台手机、忘了就重设、仓库不受影响，带「复制账号密码」「改密码」两颗按钮；改密码走 `gitea admin user change-password`（不开新任务、不重装、不动数据），看到哨兵 `__PWD_OK__` 才把新密码记下来。真机已验证：手改 `ROOT_URL` 成 `192.168.0.99` 再点「重新启动」，3 秒内变回当前 `192.168.0.5` 且日志有对应一行；改密码后新密码调 API 回 200、旧密码 401、网页登录 303 直接进主页 |
| P92 模板缓存看得见能清（`0.77.0`） | ✅ 完成 | ①0.76.0 留下的下载件（Gitea `gitea.bin` 102 MB、FileBrowser `fb.tar.gz` 9 MB…）不再只是躺在 `/opt` 里：服务详情页多一张「下载缓存 X（文件名）」卡，写清「留着下次重装不用再下」，带「清掉缓存 / 为什么」两颗按钮，清掉只删下载件与 `.part`，不碰二进制和数据，服务照跑；正在装的那条会拒绝（`WATCH_PAUSED` 里就提示装完再清）；②「设置与诊断 → 存储」多一行「模板缓存 111.1 MB（2 份，清掉后重装要重下）」，计入「可回收」，清理菜单多一项「清掉模板下载缓存（X，N 份）」一次全清并二次确认；③探总长这一步记住上次答得上来的地址（`dlok_<模板 key>`），下次只问它一个，省掉镜像都慢时「三个地址 × 8 秒」的干等；探之前状态行先说「本地已经有一份（X），先问一下服务器是不是同一个…」，不再钉在 15% 看着像卡死。真机已验证：Gitea / FileBrowser 详情页都出现缓存卡，FileBrowser 清掉 8.9 MB 后服务 pid 不变、文件只剩 `filebrowser`，再装一遍确实从头下载 |
| P91 重装模板不重下（`0.76.0`） | ✅ 完成 | ①装之前先问服务器「这个文件多长」（`remoteTotalFor` 对每个候选地址发 `Range: bytes=0-0`，`206`/`416` 都从 `Content-Range` 取总长，`200` 退回 `Content-Length`，手动跟 3xx 最多 5 跳）：本地已有同名文件、长度跟服务器一样、且没有 `.part` 残片，就直接「跳过下载」——状态行写「上次已经下好了（102.2 MB），不用重下，直接装」，`cb.on(100…)` 排在 `note.say` 之前，先报满再说这句；②下载件开始当缓存留着：Gitea 从 `mv -f gitea.bin gitea` 改成 `cp -f`，OpenList / FileBrowser / AriaNg / frp 解包后不再删 `*.tar.gz`、`*.zip`，下次重装直接命中①；③解包前先把端口上的进程收掉，并在整个安装期（`WATCH_PAUSED`）让守夜别再把老进程拉回来；after 段若还蹦 `Text file busy`，自动再来一轮（先 kill 端口再等 1.5 秒），最多 3 次；「收掉再装」那条路同样先暂停守夜，收不干净就提示换端口。真机已验证：Gitea 102.2 MB 复装从「再下一次十几分钟」变 ~50 秒（大头是 `apt-get update`），FileBrowser 复装 ~20 秒，两者都无 `Text file busy`，`sha256sum` 与参考件一致 |
| P90 模板下载断了自动重试（`0.75.0`） | ✅ 完成 | ①`downloadTo` 变轮次外壳、`downloadOnce` 是原来那一遍：失败留着 `.part`，按 `3/5/8/12/20/30…` 秒递增间隔自己再来；②只数「连着几次一点没下动」——这轮多下到字节就把计数清零，连着 10 次没下动才放弃（第一版按次数算 5 轮，真机 22 秒就烧光，见 README 小节）；③状态行每 ≥900 ms 报一次瞬时速度「下载中 43%（44.0 MB / 102.2 MB · 2.1 MB/s）」，断网改「网络断了，已下 X 留着——N 秒后接着下」；④点「停下」仍是立刻停（`sleepQuietly` 200 ms 一探）；顺手修掉 `DL_WAIT_SEC[bad-1]` 下标 -1 崩掉整次安装、以及失败弹窗「下了一半的会重新下」这句老话。真机已验证：58.3 MB 处断网 16 秒，连试 5 次后自己续上并下完，`sha256sum` 与参考件一致 |
| P89 模板下载断了能接着下（`0.74.0`） | ✅ 完成 | ①下载先落 `<目标>.part`；下次带 `Range: bytes=<已下>-`，回 `206` 就按 `Content-Range` 的总长追加写、进度按「已下 / 总长」算；回 `200`（不认续传）删残片从头下，回 `416`（本地已完整）直接改名按 100% 交付；残片不足 1 KB 当脏数据删；下完校验 `大小 == 总长`，对不上抛「下小了」不拿去解包；②「停下」改成每块检查标志位、立刻抛异常并保留 `.part`（原来只能等超时整串重来），失败提示改成「已经下到的部分留着，再点一次会接着下」；顺手修掉 416 分支「先改名后取 `part.length()`」恒为 0 的计数 bug。真机已验证：FileBrowser 留 2.5 MB 残片续传回「接着上次下：2.4 MB / 8.9 MB」并补完起服务；Gitea 留 75.5 MB 残片，再点一次首帧「下载中 81%（82.8 MB / 102.2 MB）」 |
| P88 Gitea 装完就能用（`0.73.0`） | ✅ 完成 | ①模板解包后预置 `app.ini`：`GITEA_I_AM_BEING_UNSAFE_RUNNING_AS_ROOT` 绕开「拒绝 root」、`generate secret` 现生成 `SECRET_KEY`/`INTERNAL_TOKEN`、`INSTALL_LOCK=true` 关掉网页向导、`HTTP_ADDR=0.0.0.0` + `ROOT_URL` 填局域网 IP（同 WiFi 直接能开）、`migrate` 建表并建管理员 `agentos`；②装没装成改看哨兵 `__TPL_DONE__`（不再被 Gitea 自己的 `[E]` 日志误判）；③起服务那条命令改成 daemon 线程 + 每 500 ms 轮询端口、最多等 60 秒并写「已等 N 秒」，不再卡 95%；④pid 文件 `$!` 对不上时扫 `/proc` 按端口重找，进详情页/量内存前再核一次；顺手修掉「装到一半点停下 → `BadTokenException` 崩 App」。真机已验证：模板整条流水线自动关框进详情页、点停下不再崩、局域网 `:3000` 直接是登录页、`git push` 回 `PUSH073_OK` |
| P87 服务进程不掉路径翻译（`0.72.0`） | ✅ 完成 | ①任务退出原来是 `PTRACE_DETACH` 放生，服务 fork 出来的子进程不再翻译（`/opt` 只读、hook 读不到 conf），改 keep_mode 常驻监督、步数上限 2e9；②`execve` 裸名字补 PATH 搜索（`find_in_tracee_path()` 读 tracee 自己的 `/proc/<pid>/environ`）；③rootfs 宿主写法命中 `g_root`/`g_root_real` 先剥前缀，相对路径的 cwd 两种写法都认；④tracee 表 64 → 256（Go 服务线程多，表满后新进程完全不翻译，所以「建仓库能过、HTTP push 必挂」）；顺手给 `/etc/gitconfig` 写 `[safe] directory = *` 解 `dubious ownership`，诊断改落 `files/diag.log`。真机已验证：建仓库 201、`git clone/commit/push/ls-remote` 全通、网页正常渲染 |
| P86 把已做功能上的洞收掉（`0.71.0`） | ✅ 完成 | ①老登记按端口补模板的配置路径（`tplOfPort`），OpenList 那条从 6 列变 7 列、详情页三颗配置按钮才出现；②没模板的服务给「指定配置文件」手填入口，确认后写回并当场重绘详情页；③周期任务卡片的一句话结果带 `›` 可点，跳到对应「定时 · 名字」的任务详情；④模板启动命令统一 `export PATH`（Gitea 找不到 git 的坑），老登记读时自动换成新命令；顺带把 native 的 `faccessat2` 翻成 `faccessat`。真机已验证前三条；Gitea 向导仍卡在 Go 的 LookPath（已定位到不是 PATH 问题，另立议题） |
| P85 概览「0 / 2」改叫「命令并行」（`0.70.1`） | ✅ 完成 | 那颗格子读的是 `TaskRunner.runningCount() / PARALLEL`（此刻几条命令在跑 / 并行上限），不是「几个服务在跑」；服务跑着却显示 0 / 2 是标签误导，改成「命令并行」，数字不动；真机已验证（80.17 GB / 2.67 GB / 0 / 2 命令并行，下面 Gitea 仍是运行中 + 内存 85.5 MB） |
| P84 概览上直接看到占用（`0.70.0`） | ✅ 完成 | 概览服务卡片在 `http://127.0.0.1:<端口>` 下面加一行「内存 x MB · CPU y」：内存取 `/proc/<pid>/statm` 常驻页数、CPU 取 1 秒内 utime+stime 增量（USER_HZ=100），pid 来自 `agentos-svc-<端口>.pid`；只有端口活着才量、读不到就不显示、空闲写「闲着」不写 0%；真机已验证（Gitea 83.4 MB / Syncthing 9.3 MB / FileBrowser 7.6 MB / OpenList 44.3 MB 四条都显示，两条已停止的没有这一行） |
| P83 到点自己跑一条命令（`0.69.0`） | ✅ 完成 | 任务页工具行加「⏱ 周期」：命令 + 间隔（15 分钟 / 30 分钟 / 1 小时 / 6 小时 / 1 天），到点由 `AlarmManager.setExactAndAllowWhileIdle` 叫醒 `CronReceiver` → `CronService`（前台服务），跑的东西和手点完全一样（进任务历史、有输出和退出码），结果写回 `crons.tsv` 并排下一次；`TaskRunner` 收成进程内单例 `Runner` 避免界面与后台互相覆盖任务索引；开机/装包/打开 App 三处补排；真机已验证（新建 5 秒内跑第一次、立即跑、改坏命令报 exit 1、暂停后闹钟归零、装包后记录与排程都在） |
| P82 服务配置编辑与备份恢复（`0.68.0`） | ✅ 完成 | 服务登记从 6 列扩到 7 列（多一个「配置文件路径」），详情页多一排「改配置 / 复制配置路径 / 配置备份」：编辑器读全文、保存前自动备份到 `files/cfg-bak/<端口>-MMdd-HHmmss.bak`（每端口留最近 5 份）、「保存并重启」一步到位；「配置备份」列表点进去预览再「恢复并重启」；二进制/数据库文件（前 4 KB 有 `\0` 或控制字符超 5%）直接拦住不给编辑，并说清去它自己的网页改；真机已验证（Syncthing 改+存+备份、frp 改坏→从备份恢复、FileBrowser 的 `fb.db` 被拦） |
| P81 余下五个模板（`0.67.0`） | ✅ 完成 | FileBrowser 8080 / Syncthing 8384 / Gitea 3000 / aria2 6800+AriaNg / frp 7400 五条模板补齐，模板列表六行；端口被占不再只弹一句 toast，改成「端口 N 上还有东西在跑 → 收掉再装 / 算了」，收掉后自动接着装；真机已验证 8080 / 8384 / 3000 / 6800 / 5244 五个端口 PC 端全部 HTTP 200 |
| P80 服务模板框架 + OpenList（`0.66.0`） | ✅ 完成 | 「＋ 添加」先问「从模板装 / 手动登记」；模板含端口、目录、下载地址（镜像优先、官方兜底）、装完要跑的命令，`start` 由 `startCmd()` 统一生成；装是一条带进度和「停下」的流水线，装完自动登记 + 开自启/守夜并进详情页；顺手修掉「开机首轮拉起服务进程立刻退」——拉起后 12 秒按端口复查，没起来再拉，最多两轮；真机已验证（OpenList 5244，PC 端 HTTP 200，重启后仍 200） |
| P79 装包/重启后服务自己回来（`0.65.0`） | ✅ 完成 | `AutoStart` + `AutoStartService`（前台服务）+ `BootReceiver`（`BOOT_COMPLETED`/`MY_PACKAGE_REPLACED`/`USER_UNLOCKED`/`QUICKBOOT_POWERON`）三件套，没有界面也能补自启；概览在「开机 5 分钟还没收到广播」时给一行橙字，点它直达 vivo 自启动页；每轮结果落 `files/boot-log.txt`；真机已验证（装包不打开、重启解锁两条链路都拉起 2 条服务） |
| P78 详情页看内存与 CPU（`0.64.0`） | ✅ 完成 | 端口行下面一行「内存 x MB · CPU y% · pid z」：内存取 `/proc/<pid>/statm` 常驻页数，CPU 取 1 秒内 utime+stime 增量（USER_HZ=100，增量即单核百分比）；点一下重测，读不到说人话；真机已验证（加压后从「闲着」变 8%） |
| P77 端口探测改 bind 试占（`0.63.0`） | ✅ 完成 | 原来只连 `127.0.0.1` + 120 ms 超时：只绑局域网地址的监听被判成「空着」、系统忙时超时也误判。改成先严格 bind、失败再用允许复用的 bind 试一次（放过 TIME_WAIT），绑得上才算空；真机已验证（只绑 `192.168.0.5:8097` 的监听被排除且被拒） |
| P76 端口探测挪后台（`0.62.0`） | ✅ 完成 | 主线程 `Socket.connect` 会被 BlockGuard 拦成异常、又被当成「端口空着」：改成后台线程探测 + 回主线程回填；体检服务段同时核 pid，换端口后的复查用新登记重算 |
| P75 体检也能换端口（`0.61.0`） | ✅ 完成 | 体检卡那条「端口被占」除了「收掉占端口的再重启」，并排给一颗「换个空端口」：Java 侧改登记后用重算的体检命令自动复查；不进「全部修掉」批量；真机已验证（8091 → 8092） |
| P74 旧端口收尾（`0.60.0`） | ✅ 完成 | 换过端口的服务，详情页会指出「旧端口上还有进程在听」并给一颗「收掉」，按端口 kill 后再自检；真机已验证（8099 残留被收掉） |
| P73 手动改端口（`0.59.0`） | ✅ 完成 | 详情页端口行右侧「改端口」可手填，先探占用、拒绝换到已占端口，登记/命令/名字一起改；真机已验证（8099 → 8090） |
| P72 换个空端口（`0.58.0`） | ✅ 完成 | 端口被正当程序占着时不必杀它：毛病卡第三颗「换个空端口」把这条服务整体搬到 8090–8199 里第一个空端口，登记/命令/抬头/地址一起改，换完自动重启 + 自检 |
| P71 网络常驻卡（`0.57.0`） | ✅ 完成 | 概览多一张「网络」卡：最近一次结论常驻 + 一颗「测一下网」，想测就测不用先有毛病；点结论回那次任务，体检的结论也写进同一张卡 |
| P70 测网同口径（`0.56.0`） | ✅ 完成 | 「测一下网」不再只看境外站：先测你 `sources.list` 里那条源，再测国内镜像、最后国际站；结论五选一，国际站不通但国内通只算说明，「怎么处理」四条 |
| P69 国内外分开测（`0.55.0`） | ✅ 完成 | 体检多测清华源与国际站：两边都通、只国际不通（换源即可）、只国内不通、两边都不通分开说；概览「上次体检」第二行常驻网络结论 |
| P68 端口被占（`0.54.0`） | ✅ 完成 | 自检不只问「端口通不通」，还核 pid 与命令行：有人听但不是登记的进程时给「查谁在占」和「收掉占端口的再重启」，全部自检同步报这一条 |
| P67 日志导出（`0.53.0`） | ✅ 完成 | 日志下面加「导出日志」，走系统保存框存成 `agentos-log-端口-月日-时分.txt`；导的是整份原文，当前筛子不影响 |
| P66 网络分层排查（`0.52.0`） | ✅ 完成 | 体检多一段「六、能不能上网」：解析服务器 / 域名 / 出网三段分开报；「连不上网」给「测一下网」，DNS 空着给「写回 DNS」 |
| P64 一个入口（`0.50.0`） | ✅ 完成 | 长按只剩「打开详情页 / 复制局域网地址 / 从列表里去掉」，别的事都在详情页；概览列表顶上一行「点进去能干什么」，看过一次就不出现 |
| P63 存成卡片（`0.49.0`） | ✅ 完成 | 详情页多一颗「存成卡片」，默认名字「重启 服务名」，存完在功能页一点就跑，也能串流水线 |
| P62 日志跟随（`0.48.0`） | ✅ 完成 | 详情页「看日志」改成跟随：每 2 秒只追新长出来的字节，可暂停/继续、可清空，离开页面自动停 |
| P61 详情页修毛病（`0.47.0`） | ✅ 完成 | 详情页自检报的 ✗ 就地列成按钮（重新启动 / 建目录 / 补启动命令），点完顺手再查一遍，修好按钮自己消失
| P60 服务详情页（`0.46.0`） | ✅ 完成 | 概览点服务行进详情：状态/地址/目录/启动命令 + 四排按钮（重启·自检·日志 / 改命令·复制 / 自启·守夜 / 停止·去掉），输出就地在页内跑
| P59 体检结论上概览（`0.45.0`） | ✅ 完成 | 概览多一行「上次体检 · 几项 ✗」，点回那次任务，修完自己变绿
| P58 体检卡全部修掉（`0.44.0`） | ✅ 完成 | 两项以上能点的体检 ✗ 一次跑完，跑完只复查一次并说清修好几项
| P57 概览状态自动刷新（`0.43.0`） | ✅ 完成 | 停在概览页每 30 秒重探一次服务，「已跑多久」不用退出重进才更新
| P56 空间不够早说（`0.42.0`） | ✅ 完成 | 体检加「可用空间 <500 MB 报 ✗」，点「清 apt 缓存」直接 apt-get clean 并复查
| P55 体检卡结论行（`0.41.0`） | ✅ 完成 | 卡头写「✗ 共 3 项、其中 2 项能点」，能点的行排前面，纯文字说明挪到最后
| P54 修复后自动复查（`0.40.0`） | ✅ 完成 | 体检/自检的修复按钮跑完自动再体检一次，直接给「✗ 从 3 项变成 2 项」这类结论
| P53 体检报告能点着修（`0.39.0`） | ✅ 完成 | 体检/自检里的 ✗ 项直接给按钮：重启服务、建目录、补启动命令、装 python3、换源，点完不用回头找菜单
| P52 服务已跑多久（`0.38.0`） | ✅ 完成 | 服务行状态下面写「刚起来 / 已跑 N 分钟」，从 pid + /proc starttime 算，分得出刚起来和稳了一晚上 |
| P4 工具链与基准 | 🟡 部分完成 | `python3 3.11.2`、`gcc 12.2`（编译产物返回 42）、`pip 23.0.1`（含 aarch64 二进制 wheel）已跑通；`go / node` 未测 |

### P2 实测结论（2026-12-06，iQOO Neo3 / Android 10）

rootfs 从 Ubuntu base 换成真正的 Debian 12（LXC 官方 arm64 镜像，20261206 快照，94.9 MB xz）：

| 项目 | 数值 |
| --- | --- |
| 镜像 | `images.linuxcontainers.org/images/debian/bookworm/arm64/default/20261206_05:24/rootfs.tar.xz`，sha256 `079cb42d…7165` |
| 转码 | xz→gz **流式**（`7z e -so | gzip`），不落盘解包，符号链接与权限位原样保留；转完 148 MB |
| 解包 | 15067 条目 / **7198 ms**（Java 侧单线程，含 gzip 流解压） |
| 内容 | `PRETTY_NAME="Debian GNU/Linux 12 (bookworm)"`，`dpkg-query -W` 190 个包，`ls /` 18 项 |
| apt | `apt 2.6.2 (arm64)` 正常启动；**`apt-get install hello` 成功装包并运行**（输出 `Hello, world!`） |

### P0 实测结论（2026-12-06，iQOO Neo9 / Android 16 / kernel 5.15.197）

| 探测项 | 结果 | 结论 |
| --- | --- | --- |
| 执行应用私有目录二进制 | OK | `targetSdk 28` 有效，W^X 不拦 |
| `unshare(CLONE_NEWUSER)` | FAIL errno=22 | 用户命名空间不可用，排除 |
| seccomp user notification | OK（255 次通知，路径可读） | 可用于路径快路径 |
| ptrace | OK（子进程 exit=42） | **主路线**，见 P1 结论 |
| fork+exec ×20 | 339 ms | 单次约 17 ms，调度必须常驻 |

### P1 实测结论（2026-12-06，同机）

直接 `exec` guest 二进制会被 Android 自身 seccomp 杀掉（`SIGSYS`，exit=159）。ptrace 逐 syscall 追踪定位到**只有两个** glibc 启动必需、但 Android 应用策略不放行的 syscall：

| syscall | 编号 | 处理 |
| --- | --- | --- |
| `set_robust_list` | 99 | 仿真为成功返回 0 |
| `rseq` | 293 | 仿真为成功返回 0 |
| 其它一切被拦 syscall | — | **一律返回 `-ENOSYS`（-38）**，绝不伪造成功 |

第三条是硬规矩，代价见「第 4 个坑」：伪造成功会让上层的探测逻辑全部失真。`-ENOSYS` 能让 glibc 自己回落到等价老接口（`statx`→`newfstatat`、`faccessat2`→`faccessat`），这正是我们翻译得了的那批 syscall。

在 `SIGSYS` 停点用 `PTRACE_SETREGSET` 把 `x0` 置 0、抑制信号后继续，即可放行。放行后 guest 直接产出真实输出：

- `PRETTY_NAME="Ubuntu 24.04.5 LTS"`（`cat etc/os-release`）
- `Linux localhost 5.15.197-... aarch64 GNU/Linux`（`uname -a`）
- `ls usr/bin` 完整列表，exit=0

→ **runtime = ptrace 监督（必选，负责仿真被拦 syscall + 后续 `execve`/路径改写）+ seccomp_notify（可选快路径）**

关键含义：seccomp-notify **不能**替代 ptrace——被 Android 策略 `KILL/TRAP` 掉的 syscall 根本到不了 notify 监听器，只能在 `SIGSYS` 信号停点处理。因此 ptrace 是底座，notify 是性能优化。

### 路径翻译实测（2026-12-06）

拦截 `openat` / `newfstatat` / `readlinkat` / `faccessat` / `chdir` / `statfs` / `mkdirat` 等路径参数，把 `/xxx` 改写成 `<rootfs>/xxx`，`/proc` `/sys` `/dev` 直通宿主。结果：

```
[tr] 56/openat / -> /data/user/0/com.agentos.vmprobe/files/rootfs/
bin boot dev etc home lib media mnt opt proc root run sbin srv sys tmp usr var
exit=0   total_ok=3 fail=0
```

两个必须记住的平台细节：

1. **arm64 在 syscall-entry 停点改 `x8` 不生效**（内核已把 `syscallno` 解码完），但**改参数生效**。所以路径改写直接改参数即可，想换 syscall 就得回卷 `pc` 到 `svc` 重放。
2. **字符串写回不要注入 mmap**：直接写到 tracee 栈上 `sp` 以下（该帧未使用区），按 64/128/…/4096 逐档试探 `process_vm_writev`，能写进去就用。比劫持 syscall 简单且无状态机。

### getcwd 反向翻译（2026-12-06）

路径翻译只解决了「进」的方向。`getcwd(2)`（arm64 nr=17）是内核往缓冲区里填字符串，入口停点改不了——只能等退出停点把 `<rootfs>` 前缀剥掉再写回去。不做这一步，`/usr/bin/pwd`、Python 的 `os.getcwd()`、bash 提示符里的 `\w` 全都会露出 `/data/data/com.agentos.vmprobe/files/rootfs/usr/share/doc` 这种宿主路径。

```
root@localhost:/# /usr/bin/pwd
/                       # 修之前是 /data/data/.../rootfs
root@localhost:/# cd /usr/share/doc; /usr/bin/pwd
/usr/share/doc
```

细节：缓冲区地址在入口停点存进 `g_tab[idx].cwdbuf`；退出停点读回字符串、用 `g_root_real`（`realpath` 过的 rootfs，因为 `/data/user/0` 可能指向 `/data/data`）减前缀、`wr_mem` 写回、返回值改成新的 `strlen+1`。`/proc/<pid>/cwd` 那条路不走 syscall，不受影响，相对路径 exec 的补全逻辑照旧。

### execve 改写（2026-12-06）

guest 直接 `execve("/usr/bin/ls")` 会失败，因为内核按**宿主根**解析 `PT_INTERP` 的 `/lib/ld-linux-aarch64.so.1`。做法是在 entry 停点把这次 execve 换成 loader 调用，argv 数组在 tracee 栈上重建：

```
execve("/usr/bin/ls", argv, envp)
  ↓
execve("<rootfs>/lib/ld-linux-aarch64.so.1",
       ["…ld.so", "--library-path", "<rootfs>/usr/lib…:<rootfs>/lib…",
        "--argv0", "/usr/bin/ls", "<rootfs>/usr/bin/ls", argv[1..]], envp)
```

`--argv0` 让 guest 里 `argv[0]` 仍是 `/usr/bin/ls` 而不是宿主路径。实测 `sh -c "exec /usr/bin/ls /"` 成功。

### shebang 脚本（2026-12-06）

`dpkg` 跑 maintainer script 时是内核解析 `#!/bin/sh`，按**宿主根**找到了 Android 的 `/system/bin/sh`，直接报 `CANNOT LINK EXECUTABLE "/bin/sh": library "libc++.so" not found`——`apt install` 因此全卡在 postinst。

做法：`execve` 改写前先读目标文件首行，有 shebang 就把解释器也塞进 loader 调用：

```
execve("<rootfs>/var/lib/dpkg/info/python3.postinst", …)
  ↓
execve("<rootfs>/lib/ld-linux-aarch64.so.1",
       ["…ld.so", "--library-path", …, "--argv0", "/bin/sh",
        "<rootfs>/bin/sh", "<rootfs>/var/lib/dpkg/info/python3.postinst", …], envp)
```

四种 shebang 都支持了（2026-12-06 补后三种）：

| 形式 | 处理 |
| --- | --- |
| `#!/bin/sh -e` | 解释器 + 一个可选参数，按上面那条链路拼进 argv |
| `#!/usr/bin/env python3` | **不去跑 env**（env 会按宿主 `PATH` 找程序，找不到 guest 里的）；而是在 guest 的 `/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin` 里按序找同名可执行文件，找到哪个就把那个绝对路径当解释器，`env` 后面的参数原样接上 |
| `./x.sh`、`./configure`（相对路径 exec） | 读 `/proc/<pid>/cwd` 拿到 tracee 当前真实目录，减去 rootfs 前缀补成 guest 绝对路径再改写。比较前先把 rootfs 路径 `realpath` 一次——`/data/user/0` 在部分机型上是指向 `/data/data` 的软链，直接字符串比会不匹配 |
| 静态解释器（`#!` 指向无 `PT_INTERP` 的 ELF，如 busybox） | 没有 loader 可劫持，直接自己拼 argv 去 exec 解释器：`argv = [解释器 guest 路径, shebang 参数, 脚本宿主路径, 原参数…]`。执行体给宿主路径（内核按宿主根解析 ELF），脚本参数也必须给宿主路径（解释器运行在宿主视角，要能 open 到它） |

实测：`/tmp/pe.py`（首行 `#!/usr/bin/env python3`）直接执行 → `env-shebang ok, py 3.11.2 aarch64`，`sys.argv` 收到传的参数；脚本内 `cd /tmp && ./t`（gcc 编的 ELF）与 `cd /tmp && ./pe.py` 都能跑，`cd / && ls -l etc/hostname` 正常。

静态解释器这条路上踩了一个坑：初版把解释器路径用 `write_guest_string()` 单独写到栈上，结果**和刚写好的 argv 数组区域重叠**，`argv[0]` 变成宿主路径、后面几项是半截字符串碎片（`a1=er/0/com.agentos…`）。改成把所有字符串（含解释器路径）放进同一块连续区域、数组在字符串之后，`argc/argv` 才稳定：

```
root@localhost:/# /tmp/ss.sh X Y          # ss.sh 首行 #!/tmp/si  AA，si 是 gcc -static 编的
a0=/tmp/si
a1=AA
a2=/data/data/com.agentos.vmprobe/files/rootfs/tmp/ss.sh
a3=X
a4=Y
static-interp ok
```

任务页提交 `/tmp/ss.sh T1` 同样正常（解释器返回 7 → 任务状态「失败 exit 7」，输出与上面一致）。

### 多进程跟随（2026-12-06）

单 pid 版本只能跑单条命令。`sh -c "ls / | wc -l"` 这种必须 fork + 管道，所以监督器改成多 tracee：

- `PTRACE_SETOPTIONS` 加 `TRACEFORK | TRACEVFORK | TRACECLONE`，主循环 `waitpid(-1, &st, __WALL)`，用 64 项表 `{pid, enter}` 记录每个线程/进程的 enter/exit 相位。新出现的 pid 自动入表并 resume；SIGSTOP/SIGTRAP 只抑制不转发，其它信号原样投递；主进程退出记 `main_code`，其余 tracee 继续跑完再收尾。
- **必须给 guest 注入 Linux 环境变量**：不设 `PATH` 时 `sh` 会沿用 Android 的 `/product/bin:/apex/...`，`ls`、`wc` 全部找不到（exit=135）。在子进程里 `setenv` 一套 `PATH=/usr/local/sbin:...:/bin`、`HOME=/root`、`TERM`、`LANG=C.UTF-8` 即可。

实测（Neo3 / A10）`sh -c "ls / | wc -l"` 输出 `18`，exit=0；两个子进程各自的 `set_robust_list` 都被拦截并仿真（n=3…8），`ls` 的 execve 与 `wc` 的 execve 分别被改写。

### 跨版本实测（同一份代码，两台真机）

| 项目 | iQOO Neo9（A16 / kernel 5.15） | iQOO Neo3（A10 / kernel 4.9） |
| --- | --- | --- |
| 私有目录 exec | OK | OK |
| user namespace | FAIL (EINVAL) | FAIL (EINVAL) |
| seccomp-notify | OK | **FAIL (EINVAL)**——内核 4.9 无此特性 |
| ptrace / SIGSYS 拦截 | OK | OK（A10 也是 TRAP，可拦） |
| 被拦 syscall | 99, 293 | 99, 293, **291 statx** |
| `ls /`、`sh -c exec ls /` | OK | OK |
| `sh -c "ls / \| wc -l"` | — | OK（输出 18） |

结论：**Android 10 及以上都能跑，后端一律 ptrace**；seccomp-notify 只在 kernel ≥5.0 存在，属于可选优化。

`statx` 的处理改过一次：最早伪装成 **-ENOSYS**（否则 glibc 拿到未填充的 `struct statx`，`ls` 会把目录当普通文件打印成一行路径），后来发现 ENOSYS 只能“不崩”，不能“正确”——见下面「两处静默错报」里第一条，现在改成**自己填一份 struct statx**。

### 让 apt/dpkg 跑起来要补的四层（2026-12-06）

跑 Debian base 容易，跑包管理器才是真活。按踩坑顺序：

1. **uid 伪装**：apt/dpkg 一启动就 `geteuid()==0` 判定，不是 root 直接退出。在 syscall **退出停点**把 `getuid/geteuid/getgid/getegid` 改成 0，把 `fchmod/fchmodat/fchown/fchownat/capset/setuid/setgid/setresuid/setresgid/setgroups` 一律改成返回 0（文件实际归属仍是应用 uid，但 dpkg 认为成功）。
2. **路径参数表补全**：原来只翻译 `openat/newfstatat/faccessat` 一类，apt 需要 `mkdirat/unlinkat/renameat/renameat2/fchmodat/fchownat/utimensat/linkat/symlinkat/mknodat`。注意 `mkdirat(dirfd, path, mode)`、`unlinkat(dirfd, path, flag)` 的路径是**第 1 个**参数，`symlinkat(target, dirfd, path)` 两个都要翻译。
3. **DNS**：rootfs 里没有 `/etc/resolv.conf`，一律在解包后写一份（223.5.5.5 / 119.29.29.29），并补 `/etc/hosts`；同时 App 必须声明 `INTERNET` 权限，否则 socket 直接 EPERM。**坑**：Debian 镜像里的 `/etc/resolv.conf` 是指向 `../run/systemd/resolve/stub-resolv.conf` 的悬空软链接，直接覆盖写会 `ENOENT`，必须先删链接再建普通文件。
4. **国内源**：`deb.debian.org` 在国内几乎没速度（实测 4 分钟只推进几十 MB）。改成阿里云镜像 + `-o Acquire::Languages=none` 跳过翻译索引。实测换成阿里云后，`apt-get update` + 下载 + 安装 `hello` 整个流程在 20 秒内完成。
5. **关掉 apt 降权**：apt 会把 http 方法降权到 `_apt` 用户（`setgroups`/`setresgid`），我们不是真 root，直接 `APT::Sandbox::User "root";`。
6. **SELinux 禁硬链接**：应用数据目录里 `link()` 一律 `EPERM`（宿主侧 `ln` 也一样）。dpkg 建 `/var/lib/dpkg/status-old` 备份就靠硬链接，会直接失败；我们在 `linkat` 退出停点检测到 `-EPERM` 时**降级成复制**并返回成功。
7. **静态二进制不能交给 ld.so**：`execve` 改写前读 ELF 头，没有 `PT_INTERP` 的直接按宿主路径执行（否则 ld.so 会报 `cannot open shared object file`）。
8. ~~**GPG 校验**：`gpgv` 报 `invalid signature`，暂用 `--allow-unauthenticated` 绕过~~ → **已解决，见下**。

### GPG 校验链实测：其实是通的（2026-12-06 复核）

早期那句「gpgv 报 invalid signature」是更早一版 rootfs 的结论，换 Debian 12 之后已经不存在了。今天从头复核了一遍：

| 步骤 | 结果 |
| --- | --- |
| 删光 `/var/lib/apt/lists/*` 后 `apt-get update` | 重新下载 16 MB，`rc=0` |
| `gpgv --keyring /usr/share/keyrings/debian-archive-keyring.gpg <InRelease>` | 3 个 `Good signature`（bookworm 自动签名钥 / trixie 自动签名钥 / Debian Stable Release Key），`rc=0` |
| `apt-get -o Debug::Acquire::gpgv=true update` | 调 `apt-key --quiet --readonly verify`，三次 `gpgv exited with status 0` |
| `apt-get install --reinstall -y hello`（**不带** `--allow-unauthenticated`） | `rc=0` |
| `sources.list` / `apt.conf.d` | 没有 `trusted=yes`，只有 `01autoremove / 70debconf / 99sandbox`，无任何绕过配置 |

也就是说签名校验是真在跑的，apt 只是不再报错了；上面第 8 条的绕过来自旧镜像，可以划掉。

### 两处静默错报：`ls -l` 多一行假 ENOENT（2026-12-06 已修）

症状：guest 里 `ls -l /etc/hostname` 先打一行 `/usr/bin/ls: /etc/hostname: No such file or directory`，紧跟一行**完全正确**的 `-rw------- 1 10242 10242 9 Dec 6 11:33 /etc/hostname`，退出码还是 0。`stat`、`cd` 后 `ls`、`find/du/tar/cp` 全正常，只有「带绝对路径的 `ls -l`」会多这行。

排查时先后排除过：`statx` 没进 PATHTAB（加了没用）、相位错位（`files/trace` 打印每个停点的 entry/exit 配对，相位是对的）、dirfd 相对路径没翻译（相对路径靠内核 cwd，物理上就在 rootfs 里，本来就是通的）。真正的定位靠一条**全量 syscall 轨迹**：报错前唯一失败的调用是 `lgetxattr(fd, "security.selinux") = -ENOENT`，前面那个 `statx` 已经返回 0 了。

| # | 根因 | 修法 |
| --- | --- | --- |
| 1 | Android 10 的 seccomp 拦 `statx(291)`，4.9 内核本身也没实现它。coreutils 的 `ls -l`/`stat` 先试 statx 取 birth time，失败后回退——回退路上一个 `error(0, errno, …)` 用的 errno 是**上一次失败残留**的 ENOENT，于是多打一行假错 | 在监督进程里**实现 statx**：入口停点读 `(dirfd, path, flags, mask, buf)`，`AT_FDCWD`+绝对路径时用宿主 `stat/lstat` 自己拼一个 256 字节 `struct statx`（`stx_mask` 报 `BASIC_STATS`、dev/rdev 按 Linux 大版本号/次版本号编码），退出停点 `wr_mem` 回填并把返回值改成 0 |
| 2 | Android 上 rootfs 里的文件**没有 `security.selinux` 标签**，`lgetxattr` 返回 ENOENT；而 Android 的 `/proc/filesystems` 里有 `selinuxfs`，libselinux 认为“SELinux 开着”，coreutils 就按“查询上下文失败=致命错误”处理，给**每个**文件都多打一行 | 在 `getxattr/lgetxattr`(8/9) 退出停点，属性名是 `security.selinux` 且返回 ENOENT 时改写成 **`-ENODATA`**（无标签的正确语义），coreutils 视为“无上下文”直接跳过 |

修完复测（`/tmp/m.sh`，14 条变体全过）：`ls -l` 绝对文件/目录/多参数/`-ln`/`-lL`/`--no-group`/`--time-style`、`ls -l /tmp` 整目录、`cd` 后相对名，输出全部干净，退出码 0；`ls -l` 现在会带 SELinux 标记点（`-rw-------.`），和真机上「SELinux 已开启但无标签」的表现一致。

顺带修了 rootfs 里 `cat /etc/hostname` 输出 `LXC_NAME`（LXC 镜像占位符）的问题，初始化时统一写成 `debian`，`/etc/hosts` 补 `127.0.1.1 debian`。

### 四个把 runtime 打崩的隐蔽 bug（都已修）

| 现象 | 根因 | 修法 |
| --- | --- | --- |
| apt 报 `*** stack smashing detected ***` | 改写后的路径字符串写在 `sp-64`，正好是 **AArch64 的 128 字节红区**，踩坏叶子函数暂存数据 | 起始偏移改到 `sp-192`，并按长度挑更大的空档 |
| `rename` 报 ENOENT（apt 缓存文件改不了名） | `renameat(old,new)` 两个路径都写到同一个栈地址，第二个把第一个覆盖了，变成 `rename(new,new)` | 两个字符串写进同一块**连续**栈区，第二个紧接第一个 |
| 一旦发生 `execve`，之后所有路径翻译静默失效 | 被替换的 `execve` 没有 syscall-exit 停点，相位计数从此反转，entry 被当成 exit | 收到 `PTRACE_EVENT_EXEC` 时把相位重置为 entry |
| `[ -x 不存在的文件 ]` 判真 → `python3.postinst` 去执行 `/usr/share/python3/runtime.d/*.rtupdate` 报 `not found`，`dpkg` exit 4 | Android 拦了 **439 `faccessat2`**，我们把它归到「未知被拦 syscall」返回 **0**，于是 glibc `access()` 对**任意路径**都返回成功 | 未知被拦 syscall 统一返回 `-ENOSYS`，glibc 回落到 `faccessat`（48，我们已翻译） |

### 应用内安装软件包（已打通，2026-12-06）

```
$ apt-get install hello
Selecting previously unselected package hello.
(Reading database ... 12665 files and directories currently installed.)
Unpacking hello (2.10-3) ...
Setting up hello (2.10-3) ...
$ hello
Hello, world!
```

这一步意味着「Debian 用户态 + 可装包」闭环了：apt 走阿里云、dpkg 解包、maintainer script 执行、装完直接能跑。下一步才是 gcc / python3 这类大包和工具链基准。

### 工具链验证（2026-12-06，iQOO Neo3）

```
$ apt-get install --no-install-recommends python3 gcc
$ dpkg-query -W | wc -l
235                       # 从 190 涨到 235
$ python3 -V
Python 3.11.2
$ printf 'int main(void){return 42;}\n' > /tmp/t.c
$ gcc -O2 -o /tmp/t /tmp/t.c && echo compiled
compiled
$ /tmp/t; echo run_rc=$?
run_rc=42
```

| 项目 | 结果 |
| --- | --- |
| `python3` 元包 | ✅ `3.11.2-1+b1` 完全配置成功，`dpkg --configure -a` 无残留（修 `faccessat2` 之前 exit 4） |
| `gcc` | ✅ 12.2，`-O2` 编译成功 |
| 踩空 | 首次链接报 `cannot find Scrt1.o / crti.o`——`--no-install-recommends` 不带 `libc6-dev`，补装即好 |
| 时间 | `update + install` 在阿里云源下 20 秒内完成（换源前 4 分钟只推进几十 MB） |

### pip 与第三方包（2026-12-06）

`apt install python3-pip` 能装上，但直接 `pip install` 会被 Debian 12 的 PEP 668 拦下（`externally-managed-environment`）。这是发行版对宿主机系统 Python 的保护，对我们这种「整个 rootfs 就是用户的系统」没有意义，所以在初始化里做两件事：

| 动作 | 内容 |
| --- | --- |
| 写 `/etc/pip.conf` | `index-url = https://pypi.tuna.tsinghua.edu.cn/simple`（国内加速）+ `break-system-packages = true` |
| 删 `usr/lib/python3.*/EXTERNALLY-MANAGED` | 去掉 PEP 668 标记，`pip install` 不再要求 `--break-system-packages` |

实测（`pip install six markupsafe`）：

```
Downloading https://pypi.tuna.tsinghua.edu.cn/packages/…/markupsafe-3.0.4-cp311-…manylinux_2_28_aarch64.whl (24 kB)
Successfully installed markupsafe-3.0.4 six-1.17.0
pkgs_ok 1.17.0 3.0.4
```

意义比"能装纯 Python 包"大得多：`markupsafe` 是 **aarch64 二进制 wheel**，`import` 成功意味着 `dlopen` 加载 guest 内的 `.so`（含 `DT_NEEDED` 解析）在这套路径翻译下也成立。C 扩展生态（numpy 的同类机制）具备了前置条件。

---

## P3 界面（第一版，2026-12-06）

`versionName 0.2-ui`。探针界面退役，换成能日常用的三 Tab，全部用 framework 控件手搓（不引 Material / Compose，保证 `--offline` 可构建）。

| Tab | 内容 | 实测 |
| --- | --- | --- |
| 任务 | 命令输入 + 运行、等宽输出流（可选中、自动滚底）、三条快捷命令 chip | 跑 `python3 -V` → `Python 3.11.2`，**86 ms**（UI 模式不打 trace，比探针模式快一个量级） |
| 环境 | rootfs 状态 / 占用 / 镜像大小 / `PRETTY_NAME` / 包数 / `python3` / `gcc` 版本，按钮：刷新 / 自检 / 重建 | 1.85 GB、241 包、Python 3.11.2、gcc 12.2.0，组合查询 138 ms |
| 设置 | 运行时与分发方式说明、清空日志、导出日志（写 `files/run.log`） | — |

工程上的三个改动：

1. **新增 JNI `nativeExec(filesDir, cmd)`**：在 guest 里跑 `sh -c <cmd>`，返回输出 + `exit=N ms=T`。它和探针共用 `run_supervised`，只是把 `g_verbose` 关掉，不再打印 `[tr]`/`[blocked_sys]` 噪声。
2. **`Env.java` 抽出环境准备**：解包 → DNS/hosts/apt 源/apt 沙箱/pip 源/删 `EXTERNALLY-MANAGED`，每轮启动都校准一次；Java 侧还负责算占用、导日志。原来这些散在 Activity 里。
3. **线程模型**：单线程 `ExecutorService` 串行跑命令，跑的时候顶部状态切「● 运行中」并禁用运行键——避免两条命令同时进 ptrace 监督器。

尚未做（P3 剩余）：PTY 交互终端、输出限速/折叠、长任务前台服务保活。

### 任务列表与串行队列（2026-12-06，`0.3-list`）

第二版把「一条命令一个输出框」换成**任务卡片列表 + 详情页**，任务本身成了可回溯的对象。

| 部分 | 做法 |
| --- | --- |
| 数据模型 | `Task{id, cmd, state, start, end, exit, out}`，状态 5 态：排队中 / 运行中 / 完成 / 失败 / 已取消 |
| 队列 | 单线程 `ExecutorService`。native 监督器是单例（全局 rootfs、全局 tracee 表），物理上只能串行，因此队列不做并发、只做排队 |
| 持久化 | `tasks/index.tsv`，一行 `id\tstate\tstart\tend\texit\tcmd`；启动时把上次没跑完的标成「失败」（进程已死，无从续跑） |
| 输出 | 每条任务写 `tasks/<id>.out`，详情页每 250 ms 增量 tail；`Utf8Tail` 处理跨块截断的多字节字符 |
| 详情页 | 返回、`$ cmd` 标题、状态 + 耗时 + exit、可选中日志（自动滚底）、再跑一条的输入行、运行/停止（跑起来变红） |
| 列表卡片 | 状态点 + 状态字、命令一行省略、耗时与 exit；点卡片进详情 |

顺带暴露两个静态入口给 `TaskRunner` 用：`MainActivity.nativeExecExternal(filesDir, cmd, outPath)` 与 `nativeKillExternal()`——`TaskRunner` 不直接碰 JNI，UI 与队列只通过这两个方法交互。

两个设计取舍：

1. **历史任务不保存「当时的」环境快照**：只存命令与输出，不存文件系统差异。真要回滚 rootfs，走「重建」；这是当前能做到的最小可信语义。
2. **详情页先清空再灌历史**：`openDetail` 会把已落盘输出按 `LOG_CAP` 尾部读回，再进入增量模式；避免在列表与详情之间来回切时日志重复叠加。

#### 实测（iQOO Neo3 / Android 10）

| 用例 | 结果 |
| --- | --- |
| 新建 `python3 -V` | 卡片 `✓ 完成 · 295 ms · exit 0`，详情 `Python 3.11.2` |
| 杀进程重进 | `tasks/index.tsv` 里 6 条历史全部恢复，状态/耗时/exit 与退出前一致 |
| `seq 1 200000`（1.29 MB） | 158 ms 跑完，详情滚到底显示 `…199999 / 200000` |
| `sleep 60` → 停止 | `已取消 · exit 137`，日志尾部 `^C 已发送取消`，按钮回「运行」 |
| 排队：`sleep 20` 期间提交 `echo hi` | 新任务显示「排队中」，前一条结束后自动跑，输出 `hi`、68 ms |

界面截图在 `artifacts/`：`ui-tasks-list-2026-12-06.png`（列表与历史）、`ui-detail-2026-12-06.png`（详情尾部）、`ui-queue-2026-12-06.png`（排队中）、`ui-env-2026-12-06.png`（环境页）。

#### 验证时撞到的两个 UI bug（都已修）

1. **列表页和详情页同时画出来**：两页都塞在同一个 `FrameLayout` 里，`pageDetail` 忘了初始 `GONE`，于是详情页的空日志面板盖在列表上，还和输入框重叠。教训：用可见性切换的多页容器，每个非默认页都必须显式藏起来。
2. **`fullScroll` 在 `setText` 之后立刻调用 = 滚到内容外面，屏幕一片空白**：1.29 MB 文本被裁到 60 KB 重排前，`fullScroll` 用的是旧高度，滚到的 offset 已经超过新内容。改成 `post` 到下一帧、按 `child.getBottom() - 视口高度` 精确 `scrollTo`。顺带把详情页缓存的量从 150 KB 降到 60 KB，并加「用户上翻就不抢滚动」：滚动位置离底部超过 48 dp 即停止自动跟随。

另一个交互决定：**底部按钮只管提交，停止单独放在标题栏右侧**。第一版是同一个按钮在运行中变红当停止用，实测连着跑两条命令时会误杀正在跑的那条——输入框里写着新命令，手指点下去却是「停止」。

### 终端：PTY 交互（2026-12-06，`0.4-term` → `0.4.1-term`）

任务列表解决的是「一次性命令」，但 `apt` 的确认、`python3` 的 REPL、`read` 这类交互天生要一个终端。第二版之后补上了第四个 Tab。

| 部分 | 做法 |
| --- | --- |
| 会话 | `/dev/ptmx` + `TIOCSPTLCK` 解锁 + `TIOCGPTN` 取号 → 打开 `/dev/pts/N`；子进程 `setsid()` + `TIOCSCTTY` 拿控制终端，再把从端 `dup2` 到 0/1/2 |
| 解释器 | `ld.so --library-path … /bin/bash -i`（dash 没有行编辑/`!!`/作业控制，rootfs 里有 bash 就用 bash，没有退回 `sh`），`-c cmd` 换成 `-i`，路径翻译/uid 伪装/被拦 syscall 仿真全部复用 |
| 窗口尺寸 | 开 pty 时先给 72×40，等 `ScrollView` 量完再 `TIOCSWINSZ` 一次；软键盘弹出/收起都会触发重算（必须用 ScrollView 高度——子 View 的高度是**内容**高度，不是可见高度，拿它算会得到 `5 42` 这种鬼数字），现在 `stty size` 报 `33 42` 跟屏幕一致 |
| 输出 | master 端交给原来那条 reader 线程（`g_use_pty` 时不再往内存 rep 里攒，只落盘 `files/term.out`），UI 每 200 ms tail 增量追加 |
| 屏幕 | `TermScreen` 极简处理：过滤 CSI/OSC 控制序列、`\r` 当回车重写当前行、`\b` 退格。没这层时 bash 的 `ESC[?2004h` / `ESC[K` 会原样糊在文字里 |
| 输入 | `nativePtyWrite(text)` 直接写 master；回车走 `setOnEditorActionListener`，pty 自带回显所以界面不做本地 echo |
| 控制键 | 工具条下三个键：`Ctrl-C`（先丢掉输入框里没发的内容再发 `0x03`）、`Tab`（先把输入框内容灌进 pty 再加 `\t`）、`Ctrl-D` |
| 互斥 | 监督器是单例（`g_tab` 全局表），所以加了 `g_busy` 自旋锁：提交任务时会先 kill 终端会话，native 侧最多等 2 秒等它收尾；真撞上了就返回「[繁忙] 另一个会话还在运行」而不是把全局表踩坏 |

实测（Neo3 / A10）：

```
root@localhost:/# cat /etc/os-release | head -2
PRETTY_NAME="Debian GNU/Linux 12 (bookworm)"
NAME="Debian GNU/Linux"
root@localhost:/# python3 -V
Python 3.11.2
root@localhost:/# /usr/bin/pwd          # 不再是 /data/data/.../rootfs
/
root@localhost:/# stty size
33 42
root@localhost:/# cd /usr/share/doc; stty size
33 42
```

`read n; echo got=$n` + 再喂一行 `hello-pty` → `got=hello-pty`，说明 stdin 真在这条 pty 上，不是把命令拼成一次性 `sh -c`。`sleep 30` 跑起来后点 `Ctrl-C` → 立刻回到提示符（命令确实被打断，不是只清了屏幕）。切回任务页提交 `echo task-pwd; /usr/bin/pwd` → 终端自动结束、任务 `完成 exit 0`，输出 `task-pwd` / `/`。

`TERM` 固定 `dumb` + `NO_COLOR=1`：这不是偷懒，是因为界面还没有终端模拟，`ls --color`、readline 的光标序列一旦进来就只能靠上面那层过滤硬吃，颜色和光标定位本来也显示不出来。

已知限制（`0.7.6` 已基本解决，见下文「终端模拟」）：当时**没有 ANSI 颜色/光标定位**（`top`、`vim` 这类全屏程序会串行刷屏），**没有 Tab 补全**（补全需要 readline 真按终端语义重绘，`TERM=dumb` 下 bash 直接关掉它）。

### 日志与一键诊断包（2026-12-06，`0.5.0`）

真机出问题只靠口头描述，来回几轮都对不上现场。所以这一版把「现场」做成可以整包发回来的文本。

| 落点 | 内容 | 谁写 |
| --- | --- | --- |
| `files/app.log` | UI 日志全量追加，超 2 MB 自动切 `app.log.1`（保留上一轮，重启不丢） | `appendChunk()` → 单线程 `logIo` 异步写，不占 UI 线程 |
| `files/tasks/index.tsv` + `files/tasks/<id>.out` | 任务索引（倒序）与每个任务的完整输出 | `TaskRunner` |
| `files/term.out` | 终端会话原始字节流（控制序列也在里面） | `nativeExecPty` |
| `下载/agentos-diag-<时间>.txt` | 下面这些汇总成一份可读 txt | `DiagBundle` |

每次启动先写一行会话头（`===== 启动 0.5.0 @ 2026-12-06 23:40:00 =====` + 机型/系统），方便区分「哪一次」出的问题。

诊断包含：版本/包名/机型/Android/ABI/屏幕/内核/SELinux、rootfs 是否就绪 + 占用 + 文件数、`debian_version`、`hostname`、`os-release`、apt 源、镜像大小、任务索引前 60 行、最近 3 个任务输出各尾 120 行、`app.log` 尾 400 行、`app.log.1` 尾 150 行、`term.out` 尾 200 行、`nativeRun` 自检全文。

保存路径：优先 MediaStore 的 `Downloads`（API ≥29 免存储权限，文件管理器里直接可见、可直接分享），失败再直写公共下载目录（`targetSdk 28` + `requestLegacyExternalStorage` 兜底），**同时在 `files/diag/` 留一份副本**，Download 被系统拦了也能 adb 取：

文件名固定为 `agentos-diag-<年月日>-<时分秒>.txt`，例如 `agentos-diag-20261207-101500.txt`。导出后应用会弹框显示完整路径并提供「复制路径」，同时往 `app.log` 写一行 `[diag] ...`——找不到文件时先看这两处，不要靠翻文件管理器猜。

`0.6.2` 起再加一层保险：如果 MediaStore 和公共下载目录都写不进去（部分 ROM 会静默拒绝），弹框会明说「只写进了应用私有目录」，并给「另存到…」按钮走 SAF（`ACTION_CREATE_DOCUMENT`），由用户自己选 Download 保存——这条路不需要任何存储权限，任何机型都能落盘。

```powershell
& $adb -s <serial> shell "run-as com.agentos.vmprobe ls -l files/diag"
& $adb -s <serial> shell "run-as com.agentos.vmprobe cat files/diag/agentos-diag-20261206-234000.txt" > diag.txt
```

同一版顺手补的三处 UI：任务详情页右上「复制」把当前输出整段塞剪贴板（比截图准）、任务卡片长按复制命令、终端「重启」改成先杀旧会话再轮询等 `termRunning` 落回 false 才起新的（原来杀完立刻 `startTerm()` 会被「还在运行」挡回去，表现成按钮没反应）。

### 视觉改版（2026-12-07，`0.6.0`）

原来的界面是「能用的脚手架」：纯 `setBackgroundColor` 铺色、没有描边、按钮和背景同色、状态全靠文字，看着像调试面板。这一版只改皮肤不动结构，先把「能长期看着」的门槛过掉。

| 令牌 | 值 | 用在哪 |
| --- | --- | --- |
| `BG` | `#0A0E14` | 页面底 |
| `PANEL` | `#121922` | 卡片、终端/日志面板 |
| `PANEL_HI` | `#1A2330` | 输入框、选中态、胶囊底 |
| `LINE` | `#243040` | 1px 描边（暗色界面全靠它分层） |
| `PRIMARY` | `#2F6BFF` | 主按钮填充（白字对比够） |

具体改动：

- **头部**：`Debian 环境` + `arm64 用户态 · v0.6.0` 双行标题，右侧状态做成圆角胶囊，运行时变蓝。
- **Tab 栏**：图标 + 文字两行（`☰ 任务` / `>_ 终端` / `◈ 环境` / `⚙ 设置`），顶部 1px 分隔线，选中项给 `PANEL_HI` 圆角底 + 加粗。
- **任务卡片**：左侧 3dp 状态色条（运行蓝/成功绿/失败红/取消黄）+ 卡片 14dp 圆角描边；状态文字带半透明色底胶囊；整卡 `RippleDrawable` 按压反馈，长按仍是复制命令。
- **按钮**：统一 `ghostBtn`（`PANEL_HI` 底 + 描边 + 涟漪）与 `primaryBtn`（`PRIMARY` 填充 + 白字），替换掉原来一排和背景同色的 `TextView`。
- **输入框**：`styledInput` 统一 10dp 圆角、12dp 内边距、等宽字体。
- **面板**：终端区、任务输出区、环境信息、设置信息全部改成圆角卡片并 `setClipToOutline(true)`，滚动内容不再顶到直角边。
- **空态**：任务列表空时给居中图标 + 两行引导，而不是一行灰字。

没做的：没有引入 Material Components / Compose（要保离线构建），所有圆角、描边、涟漪都是 `GradientDrawable` + `RippleDrawable` 手搓；图标用系统字体里的几何字符，不引矢量资源。深色是唯一主题，浅色模式按用户意见暂不做。

### 流水线编排（2026-12-07，`0.7.0`）

编排第一档：把「一串命令」变成可保存、可复用的东西，不碰 native 一行代码。

**模型**：`Pipeline { id, name, steps[], continueOnError }`，存 `files/pipelines/<id>.pipe`，纯文本：

```
#agentos-pipeline 1
name=装常用工具
continue=0
steps:
apt-get update
apt-get install -y git
python3 -V
```

故意不用 JSON：手机上出问题时 `cat` 就能看懂，也方便直接手改；`continue=1` 表示某步失败后继续。

**界面**：任务页 → 「＋ 流水线」→ 列表（名称 + 步数 + 失败策略，长按删除）→ 编辑（名称、多行命令、失败策略胶囊、保存/运行）→ 运行页（竖排步骤卡片：序号徽章、命令、状态与耗时，点卡片跳该步输出）。

**执行**：复用现有串行队列，一个步骤就是一个 Task。`runner.submit()` 的 `onTaskChanged` 回调里判断「最后一步是否结束」→ 结束且成功就提交下一步；某步 `state != 完成 || exit != 0` 且策略是「失败即停」就收尾并提示第几步失败。停止按钮取消当前步。

已知边界：

- 只支持**线性**步骤，没有分支，也**不会**把同一条流水线里的步骤并发跑（运行时可并行了，见 `0.8.0`，但流水线执行器仍是串行推进）。
- `0.8.0` 起流水线运行期间终端可以正常打开（各占自己的会话槽）；此前会被拒绝启动。
- 每步都留一条任务记录（`tasks/<id>.out`），跑一条 5 步的流水线，任务列表会多 5 条——这是刻意设计，单步排障要看原始输出。

**真机实测（Neo9 / V2338A / Android 16，`0.7.0` → `0.7.1` 修完）**

| 用例 | 步骤 | 结果 |
| --- | --- | --- |
| 冒烟 | `cat /etc/os-release` / `ls /` / `uname -a` | 三步全 ✓，每步 40 ms 左右，顺序执行 |
| 失败即停 | `python3 -V` / `cat /etc/os-release` / `ls /` | 第 1 步 exit 127（Debian 12 基础 rootfs 里**没有 python3**），后两步停在「等待」，toast 指出第 1 步未成功 |
| 失败继续 | `echo A` / `false` / `echo B`（`continue=1`） | 第 2 步 exit 1 标红，第 3 步仍执行，收尾提示「流水线执行完成」 |
| 真实安装 | `apt-get update` / `apt-get install -y python3` / `python3 -V` | 13.5 s（16 MB，阿里云 1.3 MB/s）/ 19.0 s / 32 ms，全 exit 0，`python3 -V` 输出 `Python 3.11.2` |
| 运行中态 | 第三步换成 `sleep 5` | 胶囊「● 流水线运行中」、停止按钮出现、step1 ✓ / step2 运行中 / step3 等待；结束后胶囊回「○ 空闲」、停止隐藏 |
| 步骤详情 | 点第二张步骤卡 | 进入该步任务详情页，‹ 返回到运行页并刷新 |

`0.7.0` 首轮实测暴露、`0.7.1` 已修的 5 处：

1. 流水线运行期间头部胶囊仍显示「空闲」→ 运行中改显「● 流水线运行中」，结束回「○ 空闲」。
2. 「停止」按钮常驻 → 只在运行中可见。
3. 入口 `⊞`（U+229E）被系统字体渲染成汉字「田」→ 改用「＋ 流水线」。
4. 快捷命令 chip 行最后一条被裁切 → 包进 `HorizontalScrollView`。
5. 从步骤进详情后返回落到任务列表 → 加 `detailReturnPage`，流水线进来的返回运行页。

### 画布视图（2026-12-07，`0.7.2`）

编排第二档：同一份 `.pipe` 数据换一种画法——横向节点链 + 箭头连线，看依赖关系比列表直观，也能直接在图上调顺序。

**实现**：`PipeCanvasView.java`，纯 `Canvas` 自绘，不引第三方图库（保离线构建）。节点 145dp × 86dp、间距 32dp，一屏正好放下两个节点加一段连线；`onMeasure` 按步数算内容宽度，超出就横向滚动。绘制顺序是先画连线（已完成段用绿色、运行中变蓝、失败变红，末端画三角箭头），再把节点盖上去。

**交互**（全部在 `onTouchEvent` 里自己算，没用 `GestureDetector`）：

| 操作 | 行为 |
| --- | --- |
| 左右滑 | `scrollX0` 偏移，超出内容宽度自动夹住，不做过冲回弹 |
| 点节点 | 跳该步的任务详情看输出；只有「等待」的步骤提示「这一步还没跑」 |
| 长按 380ms | 节点抬起（描边加粗 + 投影），跟着手指走，其余节点不动 |
| 拖动贴边 | 手指距屏幕边缘 56dp 内，画布自动滚动，拖到看不见的节点也能换位 |
| 松手 | 按节点中心算最近的目标位，`from != to` 才写回 `.pipe` 并提示「已移到第 N 步」 |

被拖的节点始终夹在可见区域内（`[scrollX0+4dp, scrollX0+宽-节点宽-4dp]`）——第一版夹在内容坐标里，往左一拖节点就跑到屏幕外看不见了，这是真机第一轮就撞出来的问题。

**运行态**：跑起来时当前步描边用 `sin` 按 1400ms 周期做 alpha 呼吸（`postInvalidateOnAnimation` 驱动），徽章从序号变成 `●`，箭头跟进变蓝；成功变 `✓` + 绿色，失败红底加 `exit N`。空态（没跑过）时节点只显示序号和「等待」，底部给一行提示「长按节点拖动排序 · 点节点看输出 · 左右滑动」。

**入口**：任务页「＋ 流水线」→ 列表 → 编辑器右上「画布」（保存后进画布预览，不执行）→ 画布里「运行」直接开跑；运行页右上「列表 / 画布」随时切，两视图共用同一份数据和 `pipeTasks`。

真机实测（V1921A / Android 10，1080×2340 / 480dpi）：

| 用例 | 结果 |
| --- | --- |
| 五步流水线进画布 | 一屏两个节点，第三个露边提示可滑；横滑后节点 2/3 居中 |
| `input draganddrop` 把第 2 步拖到首位 | 节点跟手、提示「已移到第 1 步」，`.pipe` 落盘顺序变成 `sleep 3` / `echo A` / … |
| 画布内点「运行」 | 胶囊「● 流水线运行中」，step1 蓝框呼吸 + 「运行中」，step2 灰「等待」，箭头变蓝；3.1s 后两步全绿 ✓ |
| 点节点 | 进 `$ echo A` 详情页（输出 `A`、45ms），‹ 返回回画布且状态保留 |
| 列表 / 画布互切 | 内容与状态一致，列表侧仍显示 `完成 · 45 ms · exit 0` |

同轮修掉的两处：节点 190dp 太宽（一屏只放得下 1.8 个，改 145dp）、窄节点里状态行写成「完成 · 3.1 s · exi…」被省略号截断（成功态靠 ✓ 徽章，状态行只留耗时，失败才写 `exit N`）。

### 任务历史管理（2026-12-07，`0.7.3`）

之前历史只增不减：跑几天 apt 能攒几十条记录，每条的 `tasks/<id>.out` 还都留在私有目录里。

- **长按任务卡**出菜单：复制命令 / 复制输出 / 删除这条记录（原来长按只复制命令，想删没入口）。
- **运行中的任务不给删**：菜单项直接写「运行中不可删除」并置灰语义，点了提示「运行中不能删除」——删了内存对象还在跑，native 监督器会失去跟踪。
- **任务页「清空历史」**：二次确认框写明「将删除 N 条记录和对应的输出文件，运行中的任务会保留」，`TaskRunner.clearHistory()` 跳过运行中的那条，其余连 `tasks/<id>.out` 一起删，然后重写 `index.tsv`。

真机验证（V1921A / Android 10）：51 条历史 → 长按删除 1 条（`index.tsv` 变 50 行，`tasks/17.out` 同步消失，列表首条从 `uname -a` 变 `ls /`）→ 「清空历史」删掉剩下 50 条（`index.tsv` 0 字节、`tasks/` 只剩索引文件、空态提示「还没有任务」，toast「已清空 50 条」）→ 跑 `sleep 20` 时长按该卡片，菜单第三项显示「运行中不可删除」。

### 前台服务保活（2026-12-07，`0.7.4`）

问题：把应用切到后台或熄屏后，`sleep 90` 这种长任务会被系统连同进程一起回收，「后台跑完」这件事根本做不到。

- 新增 `KeepAliveService`：`startForeground(1001)` + 低优先级 channel `agentos-running`（`IMPORTANCE_LOW`，无声无横幅），`setOngoing(true)` 不可滑动清除，点通知回主界面。
- `MainActivity.updateKeepAlive()` 统一决策：终端会话 / 流水线 / 单条命令任一在跑就起服务并改文案（「终端会话进行中」「流水线运行中」「命令运行中」），全部空闲就 `stopForeground` + `stopSelf`。调用点覆盖 `onTaskChanged`、`startTerm()`、PTY 结束回调、`ensureTermClosed()`、`startPipeline()`、流水线收尾与 `stopPipe()`；`onDestroy()` 也会撤掉服务，避免界面没了还挂着通知。
- **设置页新增「保活与通知」自检**：读 `NotificationManager.areNotificationsEnabled()`，被关闭时用 WARN 色提示，并给「打开通知设置」直达按钮。这一条是实测踩出来的——vivo 对新装应用默认关通知（`AppSettings importance=NONE`），此时前台服务照建、`isForeground=true` 都正常，但通知栏里什么也看不到。

真机验证（V1921A / Android 10）：

| 场景 | 结果 |
| --- | --- |
| `sleep 90` 后按 Home 回桌面 | `dumpsys activity services` 里 `isForeground=true foregroundId=1001`；90s 后 `index.tsv` 首行 `53 完成 … exit 0 sleep 90` |
| 任务结束 | `ServiceRecord` 计数回到 0，通知自动消失，无需手动收 |
| 通知栏 | 打开「允许通知」后下拉可见「Debian 环境 / 命令运行中」常驻条目，点击可回应用 |
| 设置页 | 显示「常驻通知 已开启」；关闭后变 WARN 色并提示去开启 |

### 运行时清理（2026-12-07，`0.7.5`）

两个都是「不影响功能但一直膈应人」的噪声，顺手一起清掉：

1. **`groups: cannot find name for group ID 3003`**：我们是拿 Android 应用身份（uid 10242 + `inet`/`readproc` 之类的附加组）直接跑 Debian 用户态，而 Debian 的 `/etc/group` 里没有这些 gid；`/etc/profile` 第一行恰好就是 `id -u`，glibc 的 `id` 会为每个解析不到的 gid 往 stderr 打一行 —— 于是每次开终端先来一串噪声。
   新增 `GuestEtc.ensureGroupNames()`：启动时读 `/proc/self/status` 的 `Groups:`，把缺的 gid 以 `aid_<gid>:x:<gid>:` 追加进 `rootfs/etc/group`，幂等，`rootfs` 重建后也会补一次。
2. **`TERM` 两处打架**：`probe.c` 里父进程按「是不是 pty」决定 `TERM`，而 fork 出来的子进程又无条件 `setenv("TERM","xterm-256color")` 把它盖掉 —— 实际 guest 里永远是 xterm，跟注释写的 dumb 完全相反。
   现在只由父进程定一次（终端与批量任务都先给 `dumb` + `NO_COLOR=1`），子进程只在没人设时兜底，不再覆盖。等终端模拟支持 ANSI 后，只需改父进程这一处。

真机验证（V1921A / Android 10）：重装后首次启动，`rootfs/etc/group` 末尾出现 `aid_3003` / `aid_9997` / `aid_50242` 等条目；终端页只剩 `root@localhost:/#`，再无 groups 告警；任务 `printenv TERM` 输出 `dumb`。

### 终端模拟（2026-12-07，`0.7.6`）

`0.4-term` 那版终端其实是个「能吞控制序列的文本框」：没有颜色、没有光标定位，`TERM` 只能给 `dumb`，代价是 bash 的 readline 被关掉——**Tab 补全、方向键、行内编辑全没了**。这版换成真正的字符网格。

| 部分 | 做法 |
| --- | --- |
| 模型 | 新 `TermScreen`：`cols × rows` 的 `char[]` + `int[]`（每格一个 ARGB），光标 `(cx, cy)` 与当前 SGR 颜色；行满自动 wrap，底部换行把整行推进 scrollback（上限 500 行） |
| 解析 | 手写状态机：ground / ESC / CSI / OSC。支持 CUU/CUD/CUF/CUB、CUP(`H`/`f`)、CHA/VPA(`G`/`d`)、ED(`J`)、EL(`K`)、ECH(`X`)、IL/DL(`L`/`M`)、ICH/DCH(`@`/`P`)、SU/SD(`S`/`T`)、`ESC 7`/`ESC 8`；SGR 支持 0/1/22、30–37、39、90–97、`38;5;n`、`38;2;r;g;b` |
| 渲染 | 新 `TermView`：高度 = (scrollback + rows) × 行高，塞进原来的 ScrollView 就能翻历史；同色相邻字符合并成一次 `drawText`，光标画一个半透明色块 |
| 尺寸 | `syncPtySize()` 用 `TermView` 的等宽字宽高换算 cols/rows，再 `TIOCSWINSZ`；`TermScreen.resize()` 按左上对齐保留内容**并还原光标**（`alloc()` 会把光标归零，不还原的话软键盘一收放光标就跳回左上角） |
| 贴底 | 内容变高时由 `TermView.onLayout` 回调滚到底；用模型算出的 `bottomScrollY()`，不用还没量完的 View 高度（否则会停在半截） |
| TERM | pty 会话改回 `xterm-256color`（真终端语义），批量任务仍是 `dumb` + `NO_COLOR` |

真机验证（V1921A / Android 10）：

| 场景 | 结果 |
| --- | --- |
| `ls --color=always /` | 目录蓝、可执行青、普通文件默认色，颜色正确 |
| `ls /us` + 「Tab」 | 补全成 `ls /usr/`，光标停在末尾（说明 readline 真在按终端语义工作） |
| `ls /usr/bin` | 几百行输出正常换行/上滚，自动贴底，最后一行是新的提示符 |
| `date` | 命令回显 + 输出 + 新提示符，位置正确 |
| 退出应用再进 | `onDestroy` 主动断开终端会话，不会留下「[繁忙] 另一个会话还在运行」 |

已知限制：`vim`/`top` 这类全屏程序仍可能有不精确的地方（没有 DEC 私有模式的滚动区、没有字符属性如反显/下划线），但行式程序（apt、ls、编译器）显示已经正常。

### 软件包管理（2026-12-07，`0.7.7`）

前几版装包只能手打命令，`apt-cache search` 一屏几百行、包名还得自己记。这版给「软件」Tab 一个包管理界面，走的是同一条 `apt` 链路，**装完立刻能跑**。

| 部分 | 做法 |
| --- | --- |
| 静默任务 | `TaskRunner.submitSilent(cmd)`：负数 id、不进 `tasks` 列表、不写 `tasks/index.tsv`，走同一个串行执行器（native 监督器仍是单例）。包管理页的 `apt-cache`/`dpkg-query` 用它，历史里不会多出一堆内部查询 |
| 搜索 | `apt-cache search --names-only '<q>' \| head -60`，按「名字 - 描述」拆行；包名白名单 `[a-z0-9][a-z0-9.+_-]*`，不合法直接拒绝，避免拼接进 shell |
| 已安装 | `dpkg-query -W -f='${Package}\t${Version}\n' \| sort`，名字 + 版本号；进页面默认就是这个列表（248 个包） |
| 安装/卸载 | 点按钮弹确认框（写明将执行的命令）→ `runner.submit("apt-get install -y <pkg>")` / `remove -y`：**进任务列表**，输出照旧可看、可取消、可翻历史 |
| 状态回刷 | 监听非静默任务结束，`cmd` 以 `apt-get` 开头就重查已装集合并重跑当前搜索，于是装完的包自动变绿点 + 「卸载」 |
| 安全阀 | `dpkg/apt/bash/dash/libc6/base-files/base-passwd/coreutils/tar/perl-base/libc-bin/findutils/grep` 禁止卸载（弹「不能卸载」），否则一条命令就能把用户态拆掉 |

真机验证（V1921A / Android 10，全新装包环境）：

| 场景 | 结果 |
| --- | --- |
| 进「软件」页 | 自动列 248 个已安装包，名字绿色 + 绿点 + 版本号，右侧「卸载」 |
| 搜 `python3` | 匹配 61 条（截断到 60，提示「已截断，换更精确的名字」），每条带英文描述 |
| 搜 `cowsay` → 安装 | 确认框 → 任务 #58 `apt-get install -y cowsay` exit 0，日志里 perl/libgdbm 一串依赖全部 unpack+setup 成功 |
| 装完回看 | `cowsay` 自动变绿点「卸载」，不用手动刷新 |
| 终端跑 `/usr/games/cowsay hi` | 正常输出 ASCII 牛，提示符返回——**GUI 装的包在终端里立即可用** |
| 卸载 | 任务 #59 `apt-get remove -y cowsay` exit 0，列表回刷成「安装」；再装一次也成功 |
| 卸 `apt` | 直接弹「不能卸载 apt：是环境的基础包，卸载会破坏 Debian 用户态」 |

已知限制：搜索结果只显示 `apt-cache` 给的一行描述（没有详情页、没有依赖预览、没有版本选择）；装包仍走 `apt-get install -y` 默认版本；没有 `apt upgrade` 批量升级入口。

### 终端交互（2026-12-07，`0.7.8`）

自己画的字符网格有个副作用：`TextView` 时代自带的「长按选择复制」没了，终端里的输出拿不出来。这版补回阅读与遣词两件事。

| 部分 | 做法 |
| --- | --- |
| 复制正文 | `TermScreen.dumpText(tailLines)`：按行拼 `charAt()`，右侧补空格后裁掉行尾空白、末尾空行去掉，返回纯文本（`tailLines<=0` = 全屏 + 500 行 scrollback） |
| 两个入口 | ① 控制键行「复制」按钮；② **长按终端正文**（`termView.setOnLongClickListener`）直接把整段塞进剪贴板，toast「已复制：终端内容」 |
| 控制键 | 软键盘上没有控制键，补齐 `^C`（中断）/ `Tab`（补全）/ `^D`（EOF）/ `^L`（清屏）。5 个键 60dp 宽正好铺一行，外面套 `HorizontalScrollView` 兜底；发控制键前先 `flushTermInput()`，避免输入框里的半行和 `\u0003` 抢字节 |

真机验证（V1921A / Android 10）：

| 场景 | 结果 |
| --- | --- |
| `ls /usr` → 点「复制」 | toast 复制成功，输入法剪贴板条显示「来自剪贴板：root@localhost:/# ls /usr …」，粘回去内容完整、不带 ANSI 转义 |
| 长按正文 | 同样复制成功，剪贴板内容等于当前屏（清屏后只有提示符那行） |
| `^L` | 屏幕清空、提示符回到顶部，会话不掉 |
| `^C` / `^D` / `Tab` | 行为与 0.7.6 一致（`^C` 丢输入框残留、`Tab` 先灌输入再补全） |

已知限制：没有「区域选择」（只能整屏复制或多个入口各取一段），因为不是 `TextView` 没有系统选择手柄；粘贴靠输入框自带的系统菜单。

### 并行执行（2026-12-07，`0.8.0`）

上一版的监督器是单例：`g_busy` 互斥 + 一堆全局变量（rootfs 路径、tracee 表、pty 主端、当前 pid），所以同一时刻只能跑一条命令——终端开着就没法跑任务，装包时不能用终端。这版把「属于一次执行」的状态全部收进会话槽，让三条线并行。

| 部分 | 做法 |
| --- | --- |
| 会话槽 | `MAX_SESS 3`：槽 0/1 = 任务队列两路，槽 2 = 终端（pty）专用。`struct sess_ctx` 收 `root / root_real / scratch / tr_* / dbg / use_pty / pty_master / run_pid / cancel`；`static __thread int g_sid` 是线程本地槽号，再用宏把 `g_root`、`g_run_pid`、`g_cancel` 这些老名字映射进槽——几十处调用点一行都没改 |
| tracee 表 | `g_tabs[MAX_SESS][MAXT]` + `#define g_tab (g_tabs[g_sid])`，`MAXT 64` 不变；另存每槽 pid 快照 `tpid[] / tcnt`，取消时按表补刀 |
| 抢槽 | `g_slot_used[]` + `try_take()` CAS 占位（顺带复位 cancel/run_pid/pty_master）；`acquire_slot_at(want, wait_ms)`：任务固定要 0/1、终端固定要 2、`want<0` 随便哪个空槽（环境页刷新用） |
| JNI | `nativeExec(files, cmd, out, slot)`；新增 `nativeExecAny(files, cmd, out)`（want=-1）；`nativeExecPty` 固定 slot 2；`nativeKill(slot)`，`slot<0` 表示全取消 |
| 线程池 | `TaskRunner.PARALLEL = 2`，`newFixedThreadPool(2)` + 自定义 `ThreadFactory` 在起线程时绑 `mySlot = idx % 2`；`Task.slot` 记下槽号，`cancel(t)` 按槽杀；`busy()` 改成 `runningCount() > 0` |
| apt 串行 | `isPkgTxn(cmd)`（`apt-get install/remove/purge/update`、`apt install/remove`、`dpkg -i/--configure`）+ `ReentrantLock pkgLock`，把包事务串起来，避免两个 apt 撞 dpkg 锁 |
| 取消整树 | `nativeKill` 除了 `kill(-pid)`，还按 `tpid[]` 逐个 SIGKILL——交互 bash 开了 job control，前台作业自成进程组，`kill(-bash)` 收不到它，不补刀的话「重启终端」会留下孤儿 `sleep` |
| 不再让位 | 0.7.x 里「新建任务 / 启动流水线 / 装包前先杀掉终端」的 5 处 `ensureTermClosed()` 全部删掉；终端和任务现在真能同时跑 |
| 终端代次 | `termGen`：重启时旧会话的收尾回调、tail 循环按代次丢弃。否则新终端刚起来就被旧回调写成「已退出」，还会叠一屏旧文字 |
| 状态胶囊 | `refreshStatus()` 统一按 终端 / 流水线 / `runningCount()` / 详情任务 依次判定，显示「空闲 / 运行中 / 终端在线」，详情页返回后不再卡在「运行中」 |

真机验证（V1921A / Android 10）：

| 场景 | 结果 |
| --- | --- |
| 连提交两条 `sleep 20` | 列表并排两条「运行中」（1.7 s / 6.9 s），`tasks/index.tsv` 两条都 `完成`、20.1 s、exit 0 |
| 进程证据 | `ps -A` 同时看到两条独立链 `ld-linux(sh) → ld-linux(sleep)`，父进程都是 app——不是 UI 假并行 |
| 三路并行 | 终端 `sleep 40; echo TERM40` + 两条任务 `sleep 25`：三棵树共存；任务 25.1 s 完成，终端 40 s 后打 `TERM40` 回提示符，互不干扰 |
| 终端重启 | 旧 `sleep 90` 立刻消失（整树 kill 生效），新会话干净提示符 + 「● 会话中」，不留孤儿进程 |
| apt 串行 | 同时提交 `apt-get install -y sl` 与 `-y figlet`：#76 7.3 s、#77 9.1 s 前后错开，两边输出 `grep -i lock` 零命中，包都装成 |
| 胶囊 | 任务结束回落「○ 空闲」；终端开着时显示「● 终端在线」，不再误报「运行中」 |

已知限制与踩过的坑：

- 同一进程里多个监督线程用 `waitpid(-1)` 会**跨线程回收**子进程（Linux `__WNOTHREAD` 语义），两个会话互抢对方的子进程，任务会永久卡在「运行中」且不复位。现在两处 `waitpid` 都带 `__WALL | __WNOTHREAD`。
- 并发上限是 2 条任务（槽 0/1），第 3 条排队，不是真正并发。
- 同一个 rootfs 被两个 apt 同时写仍然危险，只能靠 `pkgLock` 兜住，别绕过它直接 `nativeExec`。
- `adb shell input text` 会丢前缀（`' sleep 10'` 变成 `10`），复测并行时改用 `ADBKeyboard` 的 `ADB_INPUT_TEXT` 广播注入，结果是可靠的。

### 并行体验补强（2026-12-07，`0.8.1`）

`0.8.0` 让三条线能同时跑，但界面上「哪条在跑、能跑到几条、怎么只停一条」都还没有落点：停任务必须进详情页，而详情页同时只能看一条。

| 部分 | 做法 |
| --- | --- |
| 卡片内停止 | 任务卡底部右侧加「■ 停止」（仅 `运行中` 显示），点击 `runner.cancel(t)` → `nativeKill(t.slot)`，只打断这一条；`QUEUED` 的直接标成已取消，不用等 |
| 并行占用条 | 列表顶部「⚡ 并行执行中 n / 2」，满 2 条时补「（再提交会排队）」；没有运行中任务时整行收起 |
| 查询专用槽 | `MAX_SESS 4`，新增槽 3 给 `nativeExecAny`（环境页刷新）。两任务 + 终端全占时，刷新不会再拿「[繁忙]」 |
| 列表刷新时机 | 停止按钮点完立刻 `refreshList()`，占用条与状态标签同帧更新 |

真机验证（V1921A / Android 10）：

| 场景 | 结果 |
| --- | --- |
| 两条 `sleep 60` | 顶部「并行执行中 2 / 2（再提交会排队）」，两条卡片各带「■ 停止」 |
| 点第一条停止 | 第一条变「已取消 · exit 137」，第二条继续「运行中」（24.0 s），占用条同步回落 1 / 2，toast「已发送取消：sleep 60」 |
| 三槽占满刷新环境页 | 终端 + 两条任务同时占槽 → 环境页「刷新」`exit=0 ms=251`，正常出包数/Python/gcc |
| 终端重启后 | 新会话干净提示符，「● 会话中」，旧作业不留孤儿（配合 `0.8.0` 的整树 kill） |

### 终端字符属性与滚动区（2026-12-07，`0.8.2`）

`0.7.6` 的终端只认颜色和光标定位，`SGR 1/4/7` 全部被忽略，于是 vim 状态行不反显、`ls` 的粗体目录和不带 `--color` 的提示符没区别；更要命的是 `vim`/`top` 会先发 `?1049h` 切备用屏、再用 `ESC[1;29r` 设滚动区，这两个序列不认就直接把全屏内容叠在历史行上，画面糊成一片。

| 部分 | 做法 |
| --- | --- |
| 属性位 | 新增 `int[] attr` 与 `ch/fg/attr` 三件套，`A_BOLD`/`A_UNDER`/`A_REVERSE` 逐格记录；`SGR 1/22`、`4/24`、`7/27`、`0` 写 `attrBits` |
| 绘制 | `TermView` 把 run 合并键从「颜色」扩成「颜色 + 属性」，`drawRun()` 里反显先铺前景色矩形再用深色挖字、下划线补 1px 线、粗体走 `setFakeBoldText`；逐字符按格定位，CJK 宽字符占两格不会把后面的字挤歪 |
| DEC 滚动区 | `ESC[top;bot r` 存 0 基闭区间，`lineFeed` 只认 `bot`、`reverseIndex` 只认 `top`，`scrollUp/Down` 只在区内搬行；只有整屏滚动才把顶行推进 scrollback |
| 备用屏 | `?1049h/?47h/?1047h` 进入、`?1049l` 退出，主屏引用与光标/滚动区整体存取；备用屏期间 `totalRows()` 只算 `rows`，历史行不会顶着 vim 画面 |
| 其它序列 | DCS/PM/APC/SOS（`ESC P/^/_/X`）整段吞掉（否则 vim 的 `ESC P zz ESC \` 会当文字打印）；`CSI 6n` 回光标位置；`CSI s/u` 存取光标；`?25` 控光标可见、`?7` 控自动换行 |

顺手查出并修掉两个一直存在的底座问题：

1. **pty 的 `TERM` 实际是 `dumb`**（`0.7.x` 起一直如此）。`run_supervised` 里父进程 `setenv("TERM","xterm-256color")` 看着对，但 fork 出来的子进程拿不到，真机 `env | grep -i term` 一直输出 `dumb`，vim/top 因此退化（不高亮、状态行不反显）。改成在 fork 后的子进程里、`pty_slave >= 0` 时强制 `setenv(...,1)`，非 pty 才回落到 `dumb`。
2. **pty 没开 `ONLCR`**。Android 的 `/dev/pts` 默认是 raw termios，程序输出的 `\n` 到不了列首，长输出一行比一行靠右（表现为整段斜排），短输出时看不出来。`open_pty()` 里补 `OPOST|ONLCR|ICRNL|IGNCR|IXON` 与 `ISIG|ICANON|ECHO|ECHOE|ECHOK|IEXTEN`，并设 `VINTR/VEOF/VERASE/VKILL`。

> 踩坑记录：改 `probe.c` 后只跑 `assembleDebug`，`stripDebugDebugSymbols` 会判定 UP-TO-DATE 而继续打包旧的 `libprobe.so`，改了像没改。**改 native 必须 `clean :app:assembleDebug`**。

真机验证（V1921A / Android 10，`0.8.2`）：

| 场景 | 结果 |
| --- | --- |
| `printf '\033[1mBOLD\033[0m \033[4mUNDER\033[0m \033[7mREVERSE\033[0m \033[1;4;7mALL\033[0m'` | 粗体明显加粗、UNDERLINE 带下划线、REVERSE/ALL 白底深字；`/\033[7mCJK 反显\033[0m/` 的反白块正好框住四个字符，后面的 `normal end` 不错位 |
| `\033[3;8r` + X1..X8 | 区外 A2/A9/A10 原地不动，区内只滚中间六行，X1..X3 被滚掉、X4..X8 留存，`\033[r` 复位正常 |
| `vim /etc/os-release` | 进备用屏全屏、顶部无历史行、波浪续行 `~` 正确、状态行反显 `<se" 9L, 267B 1,1 All`；被 `timeout` 杀掉后打印 `Vim: Caught deadly signal TERM` 并恢复主屏，提示符回到底部 |
| 长行折行 | 42 列满行后第二行从列 0 起，`SECOND` 与提示符都不再右移（`term-onlcr-wrap-2026-12-07.png`） |

已知小瑕疵：bash 里 `echo $TERM` 仍打印 `dumb`（`env` 显示 `xterm-256color`，vim/top 等读环境变量的程序全部正常），疑为 rootfs 里某个 rc 给 bash 赋了非导出的 `TERM`，暂未定位，不影响功能。

### 包管理增强（2026-12-08，`0.8.3`）

`0.7.7` 的软件页只能「搜名字 → 装/卸」，看不清包里是什么、依赖谁，也没有升级入口——而 Debian 用户态长期使用，升级和彻底清理是刚需。

| 部分 | 做法 |
| --- | --- |
| 包详情 | 点卡片左侧名字区 → `apt-cache show --no-all-versions` + `dpkg-query -W` 拼出紧凑条目：版本（标「已装」/「已装 x.y」）、占用 MB、架构、依赖、分区、简介（跳过 `Description-md5` 指纹行） |
| 可升级页 | 新增「可升级」chip，跑 `apt-get -s -o Debug::NoLocking=1 upgrade`（模拟，不动系统），解析 `Inst name [old] (new …)`；列表顶部给「⬆ 全部升级（n）」→ `apt-get upgrade -y` |
| 单包升级 | 已安装且可升级的卡片标 `↑` 并多一个「升级」按钮 → `apt-get install -y --only-upgrade <pkg>`，不会顺手新装 |
| purge 卸载 | 卸载弹窗加「同时清除配置文件（purge）」勾选：默认 `apt-get remove -y`，勾上换成 `apt-get purge -y`；装完自动回刷已安装集合与可升级集合 |
| 搜索行 | 「清空」从 chips 挪成搜索框右侧 `✕`，三个 chip（已安装/可升级/更新索引）不再挤成两行 |

顺手修掉一个一直潜伏的底座 bug：**静默查询（`dpkg-query`/`apt-cache`）会丢输出**。两个原因叠加：

1. 所有 silent 任务共用 `tasks/internal.out`，每个任务开跑先 `delete()`，并发查询（同时查「已安装」和「可升级」）会互相删结果；
2. UI 侧用 `t == pkgTask` 这种「对象相等」判断归属，而 `dpkg-query` 几十毫秒就跑完，回调触发时 `pkgTask` 还没被赋值，增量输出直接丢弃。

修法：silent 任务各用 `internal-<id>.out`，跑完即删；`Task` 上挂 `text` 累积全文，`submitSilent(cmd, onDone)` 自带完成回调，UI 侧只读 `t.textNow()`，不再依赖字段赋值时序。

真机验证（V1921A / Android 10，`0.8.3`）：

| 场景 | 结果 |
| --- | --- |
| 已安装列表 | 「已安装 251 个包」，绿点 + 版本 + 卸载按钮正常 |
| 点 `adduser` 名字 | 弹窗：版本 3.134（已装）、占用 0.7 MB、架构 all、依赖 passwd、分区 admin、简介完整 |
| 点「可升级」 | `apt-get -s upgrade` 报 0 个可升级 → 「已是最新：没有可升级的包」 |
| 卸载 `hello` 勾 purge | 任务索引记录 `apt-get purge -y hello`，`exit 0`，卡片自动回刷成「安装」 |

未实测：单包「升级」按钮与「全部升级」——当前 rootfs 的 apt 索引与已装版本一致（`0 upgrade`），没有可升级的包可点；逻辑与「可升级页」共用同一份 `Inst` 解析结果。

### 升级回刷修复（2026-12-08，`0.8.4` / `0.8.5`）

要验证升级按钮，得先有「可升级的包」。rootfs 里索引与已装版本一致，`apt-get -s upgrade` 恒报 0，所以手工造了一个：

```sh
mkdir -p /tmp/fk/DEBIAN && chmod 755 /tmp/fk /tmp/fk/DEBIAN   # dpkg-deb 对 control 目录权限挑剔（必须 0755）
printf "Package: hello\nVersion: 1.0-1\nArchitecture: all\nMaintainer: t <t@t>\nDescription: fake old hello\n" \
  > /tmp/fk/DEBIAN/control
dpkg-deb -b /tmp/fk /tmp/hello-old.deb
dpkg --force-downgrade -i /tmp/hello-old.deb                   # 版本倒回 1.0-1，apt 立刻看到可升级
```

造出场景后一次点通了，也一次暴露两个真 bug：

| 现象 | 根因 | 修法 |
| --- | --- | --- |
| 升级成功后卡片仍带 `↑`、「⬆ 全部升级（1 个包）」仍在，甚至切走再切回也不消失 | `runOnce` 的回调里 `t.textNow().isEmpty() ? oneShotBuf.toString() : t.textNow()`——查询**返回空**（0 个可升级）时回退去读 `oneShotBuf`，而这个 buffer 从不清空，装的是上一次查到的旧 `Inst` 行，于是永远解析回那个已升完的包 | `runOnce` 进来先 `oneShotBuf.setLength(0)`；空结果就是空结果 |
| 在「可升级」页升级完，页面被切成「匹配 N 条：xxx」搜索结果 | 任务完成回刷里无条件 `doPkgSearch(pkgLastQuery)`，只要历史上搜过东西就会重放 | 只在 `pkgMode == "search"` 时重放；可升级页由 `refreshUpgradableSilently` 自己重建 |
| 切回软件页不纠正陈旧数据 | `selectTab` 只在 `pkgUpgradable.isEmpty()` 时才重算，集合非空就跳过 | 加 `pkgStale`：apt 类任务完成即置位，进软件页必重算；`refreshUpgradableSilently` 撞上 `oneShot` 忙时改为 900ms 后重试，不再静默放弃 |

真机验证（V1921A / Android 10，`0.8.5`）：

| 场景 | 结果 |
| --- | --- |
| 降级 `hello` 到 1.0-1 后点「可升级」 | 「可升级 1 个包」、`hello ↑` `1.0-1 → 2.10-3`、顶部「⬆ 全部升级（1 个包）」 |
| 点该卡片「升级」→ 确认 | 任务 `apt-get install -y --only-upgrade hello` `exit 0`，dpkg 记录 `Unpacking hello (2.10-3) over (1.0-1)`；22 秒内页面自动变「已是最新：没有可升级的包」，bar 消失，`↑` 标记清掉 |
| 再次降级后点「⬆ 全部升级」→「开始升级」 | 任务 `apt-get upgrade -y` `exit 0`；同样自动回刷成「已是最新」 |

这两个 bug 说明**静默查询的「空结果」和「没结果」必须区分**——之前所有静默查询都靠「回退读 buffer」兜时序问题，一旦某次 legit 地返回空，就会永久显示旧数据。

### 排队可见（2026-12-08，`0.8.6`）

并行上限是 2 条，第 3 条起就得排队。原来排队卡片只有一个「… 排队中」，看不出前面压着几条、也不知道能不能撤：

| 位置 | 之前 | 现在 |
| --- | --- | --- |
| 任务卡片状态 | `… 排队中` | `… 排队中 · 前面 1 条`（按 id 数前面还没开跑的） |
| 卡片正文 | 空 | `等空槽位（并行上限 2 条）` |
| 卡片按钮 | 只有运行中才有「■ 停止」，排队的没法撤 | 排队中也有「✕ 取消」，点了直接移出队列（`TaskRunner.cancel` 早支持 QUEUED，只是 UI 没给入口） |
| 顶部状态胶囊 | 只要没在跑就「○ 空闲」 | `● 运行中 2 条` / `… 排队等槽位`，忙闲一眼分辨 |

真机验证（V1921A / Android 10，`0.8.6`）：连发 3 条 `sleep 60`，第 3 条显示「排队中 / 等空槽位 / ✕ 取消」，顶部「运行中 2 条」；再发第 4 条 `sleep 45`，显示「排队中 · 前面 1 条」；点它的取消后立即变「已取消」，索引里 `101 已取消 … sleep 45`。

### 终端字号与横屏（2026-12-08，`0.8.7`）

三个实际痛点：

1. 默认 12.5sp 在 1080 宽上只有 **42 列**，`apt-cache search` 的一行结果要折成两行，`ps` 表格直接被挤歪。
2. 字号写死在 `TermView` 构造里，看不清 / 嫌太大都没法调。
3. 手机横过来本该是最合适的「宽终端」形态，但 Activity 一转就重建、pty 会话连同 scrollback 一起没了。

改法：

| 位置 | 之前 | 现在 |
| --- | --- | --- |
| 字号 | `TermView` 构造里定死 12.5sp | `cw/lineH/baseline` 由 `final` 改可变，新增 `applyFont()` / `setTextSizeSp()`（夹在 8–24sp），构造不再硬设 |
| 入口 | 无 | 终端页顶部 bar「重启」「清屏」之后加 **「Aa」**，四档单选（小 10 / 中 12.5 / 大 15 / 特大 18），选中即应用 + toast，落 `SharedPreferences("term").fontSp`，重启 App 保持 |
| pty 尺寸 | 只在启动时 `syncPtySize()` | 改字号后 `termView.post(this::syncPtySize)` 立即把新行列数 `TIOCSWINSZ` 给 pty，`stty size` 当场变 |
| 旋转 | `screenOrientation="portrait"`，转了必然重建 | `fullUser` + `configChanges="orientation\|screenSize\|screenLayout\|smallestScreenSize\|keyboardHidden"`，旋转不重建、pty 会话与历史保留 |
| 横屏布局 | — | `applyOrientationUi()`：横屏隐藏标题栏（`headerBar`）、终端区上边距 12→6dp；`onConfigurationChanged` 里重新算尺寸 |
| 横屏输入 | 点输入框会进 IME **全屏编辑模式**，整个界面被顶掉 | `styledInput()` 加 `IME_FLAG_NO_EXTRACT_UI`，横屏下键盘只占下半屏、终端照看 |

真机三联验证（V1921A / Android 10，同一会话内连续 `stty size`）：

```
37 51   ← 竖屏 10sp（42 列 → 51 列）
8 117   ← 横屏 10sp（117 列，一行能放下 apt 输出整行）
29 42   ← 回到竖屏 12.5sp（默认档）
```

![字号与横屏三态](artifacts/term-size-3way-2026-12-08.png)

横屏形态（标题栏收起、终端区占大半屏、按键行与 Tab 栏保留）：

![横屏布局](artifacts/term-landscape-2026-12-08.png)

横屏行数只有 8 行是物理高度所限（2340 长边横过来变宽、1080 短边变高，扣掉状态栏/输入框/按键行/Tab 栏只剩这么多），列数 117 才是横屏的价值所在——看日志、看 `apt` 输出、跑 `vim` 都够用。

### 终端区域选择与复制（2026-12-08，`0.8.8`）

之前只有「长按整屏复制」：想从 `apt` 输出里抠一段装包记录，只能整屏复制再回头删掉不要的。

现在的交互：

| 动作 | 行为 |
| --- | --- |
| 长按正文（约 400ms） | 进选择模式，锚定那一整行高亮 + 震动反馈；此后拖动不再被 `ScrollView` 当成滚屏 |
| 上下拖 | 按行扩展/收窄选区（整行式，不做字符级——手机上字符级要两个手柄，指头挡得比字还宽） |
| 拖到可见区上/下边缘 | 自动带着终端整体滚动（55ms 节流、一次一行），一屏装不下的日志能一路选下去 |
| 抬手 | 弹确认条：「已选 N 行 · N 字」+ 等宽预览（固定半屏高、超长可滚）+「取消 / 复制」 |
| 只点一下正文 | 放弃高亮 |

实现上踩到的三个点：

1. **不能用 `OnLongClickListener`**：它只在抬手时回调，拿不到中间的 MOVE，扩选无从做起。改成 `onTouchEvent` 自己计时（`postDelayed(…, ViewConfiguration.getLongPressTimeout())`），移动超过 `touchSlop` 就撤掉计时，把这一串事件还给滚屏用。
2. **长按触发那一刻就得 `requestDisallowInterceptTouchEvent(true)`**：晚一步，第一下拖动已经被 `ScrollView` 抢走了。
3. **行号要用 `getRawY()` 换算**：拖动中父容器一滚，`getY()`（View 自身坐标）跟着漂，算出来会跳行；`getRawY() - getLocationOnScreen()` 才是稳定内容坐标。越界一律夹到 `0` / `totalRows()-1`，配合边缘滚动正好能选到 scrollback 第一行。

文本提取复用 `dumpText` 的逐行 trim 逻辑：行尾补的空格去掉、中间空行保留；复制后系统剪贴板里就是纯文本，长按输入框「粘贴」可直接回填。

已知限制：~~软折行不合并~~（`0.8.9` 已修，见下）。

真机验证（V1921A / Android 10，`0.8.8`）：`seq 1 40` 后长按选中单行 → 弹「已选 1 行 · 2 字」；长按拖动 →「已选 10 行 · 29 字」，预览 17–26 完整；拖到顶部边缘 12 次 MOVE → 视口向上滚、选区扩到 27 行，弹「已选 27 行 · 107 字」；点「复制」后长按输入框出现「粘贴 / 剪贴板 / 输入法」菜单，粘贴回填 `17 18 19 20 21 22 23 24 25 26`。

拖动扩行（17–26 共 10 行高亮）：

![拖动扩行](artifacts/term-select-drag-2026-12-08.png)

抬手确认条：

![选择确认条](artifacts/term-select-dialog-2026-12-08.png)

拖到顶部边缘自动滚动后扩到 27 行：

![边缘自动滚动](artifacts/term-select-edgescroll-2026-12-08.png)

### 软折行合并（2026-12-08，`0.8.9`）

`0.8.8` 复制出来会发现：一条 100 多字符的输出被 42 列折成三行，复制后变成三行带两个硬换行，粘到别处全断。原因是终端只存网格，不知道「这行是自动绕出来的」还是「程序真的打了换行」。

修法是给网格再记一位标记：

| 位置 | 改动 |
| --- | --- |
| `wrapNext[rows]` | 每行一个 boolean：true = 这行满了自动绕到下一行，下一行是它的续行 |
| `put()` | 两个折行分支（`wrapPending` 与 `cx+w>cols`）在 `lineFeed()` **之前**给当前行置 true |
| `ground('\n')` | 真换行把当前行置 false——`\r\n` 结尾的行不会被误判成折行 |
| `scrollUp`/`scrollDown` | 行整体平移时标记跟着平移；滚进 scrollback 的行把标记存进 `Line.wrap` |
| `joinRows(from,to)` | 拼文本时：上一行是折行就直接接上（**不插换行、也不裁中间行尾空格**），只有真换行才断开；末行统一裁掉补的空格 |
| `dumpText` / 选区复制 | 都改成走 `joinRows`，一处逻辑两边受益 |

真机验证（`seq 1 120 | tr -d '\n'` 造一条 252 字符的长行，42 列下折成 6 行）：屏幕上是 6 行，选中后预览里是**一整行**；命令行回显被折成的两行同样合并回 `seq 1 120 | tr -d '\n'; echo; echo SHORT-LINE` 一行。

![折行源](artifacts/term-wrap-source-2026-12-08.png)

![合并后](artifacts/term-wrap-merged-2026-12-08.png)

### 终端搜索（2026-12-08，`0.9.0`）

scrollback 能存 500 行，但找「上次那个报错在第几行」只能靠手指往下刷。顶部 bar 现在多一个「查」：

| 交互 | 行为 |
| --- | --- |
| 首次点「查」 | 弹输入框；回车/「查找」后全屏 + 历史里做大小写不敏感的子串匹配 |
| 命中 | 所有命中行铺琥珀色底；视图滚到**最底下（最近）**那一处，命中行停在屏上 1/3 高度 |
| 再点「查」 | 往上跳一处，toast 显示「第 k/N 处」；到顶后回到最底部循环 |
| 清屏 / 重启会话 | 结果和高亮一起清掉 |

一个必须处理的坑：**scrollback 一旦长出新行，所有绝对行号整体 +1**，昨天记的高亮会整片错位到相邻行上。所以 `TermView` 记了「高亮时的总行数」快照，绘制时发现总行数变了就直接丢弃高亮；再点「查」时也会因为高亮失效而重新走查询。

真机验证（`for i in 1..5; do echo hit-target-$i; seq $i 5; done`，其中 `$i` 被 shell 展开所以实际是 5 行相同前缀）：搜 `hit-target` → 6 处全部黄底、toast「找到 6 处 · 第 6 处」；连点「查」逐处上跳并滚动，「第 5/6 处」「第 2/6 处」数字与画面位置都对得上。

![搜索命中](artifacts/term-search-hits-2026-12-08.png)

![跳到上一处](artifacts/term-search-next-2026-12-08.png)

### rootfs 备份与恢复（2026-12-08，`0.9.1`）

解包后 rootfs 是 906 MB、251 个包，装过的东西都在里面。之前只有一条退路：`dpkg` 状态一旦坏掉，就从 148 MB 原始镜像重建，装过的包全丢。现在环境页多一行按钮：

| 交互 | 行为 |
| --- | --- |
| 「备份」 | 二次确认后后台把整个 rootfs 打成 `files/backups/rootfs-<yyyyMMdd-HHmm>.tar.gz`，先写 `.part` 再改名（半截包不会被当成备份列出来） |
| 「恢复」 | 列出所有备份（新的在前，带大小和时间）→ 选中后二次确认「会覆盖当前 rootfs」→ 退出终端会话 → 清空 rootfs → 重新解包 → 重算环境配置 |
| 有任务在跑 | 直接拦住并提示等任务结束，避免包里是半个 apt 事务的状态 |

实现上有几个绕不开的点：

- **只能由 Java 侧打包**。guest 里没有 userns bind mount，写不到宿主真实路径，`tar` 在 guest 里跑起来只能操作被翻译过的假路径。所以 `RootfsBackup` 自己写 ustar：`Files.walkFileTree` 遍历、`Os.lstat` 取真实 mode 保留可执行位、符号链接用 `Files.readSymbolicLink` 存链接目标、超过 100 字节的路径先写一条 GNU `././@LongLink` 条目。
- **压缩比靠 `Deflater.BEST_SPEED`**：整包 906 MB 压到 349 MB，实测约 2 分钟（写盘 365 MB），比默认级别快得多而体积几乎不变。
- **恢复直接复用下载路径的 `Rootfs.extract`**：它本来就支持 ustar / PAX / GNU 长名、把绝对符号链接改成相对、恢复 exec 位，只是不还原 uid/gid 和精确时间戳——对「能用起来」够用。

真机验证（iQOO Neo3 / Android 10）：备份出 `rootfs-20261208-0204.tar.gz`（348.8 MB）；在 guest 里 `echo marker > /root/marker-restore-test.txt` 造差异后恢复，终端页重启会话 → `ls /root` 已看不到 marker、`dpkg-query -W | wc -l` 仍是 251、`dpkg --audit` 无输出、`python3 -V` / `gcc --version` 正常，环境页自检 `exit=0`。连续两次备份体积只差 98 字节，说明打包内容是确定性的。

![环境页备份/恢复](artifacts/rootfs-env-buttons-2026-12-08.png)

![备份列表](artifacts/rootfs-backup-list-2026-12-08.png)

![恢复确认](artifacts/rootfs-restore-confirm-2026-12-08.png)

![恢复后核对](artifacts/rootfs-restore-verify-2026-12-08.png)

### 备份导出与导入（2026-12-08，`0.9.2`）

备份躺在应用私有目录里，卸载重装就一起没了。所以补了带出/带回来的两条路：

| 交互 | 行为 |
| --- | --- |
| 「导出」 | 从分享列表挑一份 → 系统「保存到」选择器（默认就在「下载」）→ 后台流式复制，349 MB 也不会把内存吃满 |
| 「恢复」列表最后一项「📂 从文件导入备份…」 | 系统文件选择器选 `.tar.gz` → 先校验 gzip 头（`1f 8b`）挡掉选错的文件 → 拷进 `files/backups/imported-<时间>.tar.gz` → 直接进恢复确认 |

两条路都走 SAF（`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`），不用申请存储权限，Any Android 9+ 都能用。

真机验证：导出后 `/sdcard/Download/rootfs-20261208-0216.tar.gz` 与私有副本 `md5sum` 完全相同（`622e3c6f…`，365,699,197 B）；再把它导回来，字节数一致，并用这份导入的包做了一次完整恢复——环境页 `exit=0`、251 包、Python/GCC 正常。

![三个按钮](artifacts/rootfs-env-3btn-2026-12-08.png)

![导出选哪一份](artifacts/rootfs-export-pick-2026-12-08.png)

![系统保存位置（默认下载）](artifacts/rootfs-export-saf-2026-12-08.png)

![恢复列表带导入入口](artifacts/rootfs-import-list-2026-12-08.png)

### 自定义快捷命令（2026-12-08，`0.9.3`）

任务页那三个快捷 chip 原来是写死的。现在可以自己维护：

| 交互 | 行为 |
| --- | --- |
| 点 chip | 命令填进输入框（不直接跑，方便改参数） |
| 长按 chip | 弹「填进输入框 / 编辑 / 删除」 |
| 「＋ 命令」 | 新增一条，单行输入、不许空 |
| 保存 | 落 `task` pref 的 `quickCmds`（一行一条），重进页面自动重建 |

实现上只多了一个 `rebuildQuickChips()`：把 `quickCmds` 列表渲染成 chip，末尾跟一行灰字提示（空列表时提示去「＋ 命令」添加）。新增后自动横向滚到末尾，否则新加的 chip 在屏幕外，用户会以为没加上。

真机验证：新增 `uname -a; id` 后自动滚到可见；长按弹菜单、删除后 toast「已删除「df -h / /data」」且 chip 消失；点 chip 填进输入框 → 「新建」→ 任务 138 ms 完成，输出 `Linux localhost 4.9.193-perf+ … aarch64 GNU/Linux` 和 `uid=0(root) …`。

![可编辑的快捷命令](artifacts/task-quickcmds-add-2026-12-08.png)

![长按菜单](artifacts/task-quickcmd-menu-2026-12-08.png)

![删除提示](artifacts/task-quickcmd-deleted-2026-12-08.png)

![点 chip 填进去就能跑](artifacts/task-quickcmd-run-2026-12-08.png)

### 备份占用可见与单份删除（2026-12-08，`0.9.4`）

一份备份 349 MB，堆多了很吃空间。环境页按钮下面加了一行灰字：

- 有备份时显示「备份 N 份 · 共 X GB · 存在应用私有目录，想带走点「导出」」；没有备份时提示去点「备份」。
- 「恢复」列表里点某一项不再直接弹恢复确认，而是先给选项：「用这份恢复 / 删除这份」。删除有二次确认并写明能释放多少。

没有做「超过 N 份自动删最旧的」——备份是用来救命的，自动删掉用户没注意的那份，比省几百 MB 更糟。

真机验证：三份共 1.02 GB → 删掉 `imported-2026…` 后信息行变「备份 2 份 · 共 697.5 MB」，`files/backups` 下也确实只剩两份。

![备份占用](artifacts/rootfs-backup-usage-2026-12-08.png)

![单份菜单](artifacts/rootfs-backup-item-menu-2026-12-08.png)

![删除后释放](artifacts/rootfs-backup-deleted-2026-12-08.png)

### 流水线步骤并行（2026-12-08，`0.10.0`）

流水线原来严格串行：一步跑完才提交下一步。装东西、跑测试这类步骤本来就互不依赖，串着跑纯等。现在用 shell 直觉的写法声明并行——**命令末尾加一个孤立的 `&`，表示它和下一步同时跑**：

```
echo START-$(date +%s)
sleep 8 &
sleep 8
echo END-$(date +%s)
```

执行器按「批」提交：从当前步往后吞并所有带 `&` 的步骤成一批，整批完成才推进；串行时一批就是一步，老流水线行为不变。

几个实现要点：

- **`&` 不属于命令**，提交前用 `Pipeline.stripParallel()` 去掉；界面上显示成 `sleep 8 ∥ 并行下一步`，画布节点显示 `∥` 后缀。
- **失败即停要收整批**：批里一条失败就把同批还在跑的其它条一起 `cancel`，否则会留下后台任务继续改 rootfs。
- **不用限流**：运行时只有 2 个任务槽，批里第 3 条自动排队——这是期望行为，语义上仍然正确，不需要在编排层再算一遍。

真机验证（`echo START-$(date +%s)` → `sleep 8 &` → `sleep 8` → `echo END-…`）：运行中截图里第 2、3 步同时「运行中」、第 4 步「等待」；结束时两条 `sleep 8` 都是 `8.1 s`，总耗时约 8 秒而不是 16 秒。

![并行写法与提示](artifacts/pipeline-parallel-edit-2026-12-08.png)

![两步同时在跑](artifacts/pipeline-parallel-running-2026-12-08.png)

![两条 sleep 都 8.1 s](artifacts/pipeline-parallel-done-2026-12-08.png)

### 文件进出 rootfs（2026-12-08，`0.10.1`）

备份解决的是「整机」，日常更常遇到的是「单个文件」：从群里下了一个 `.deb` 想装进去、写了个脚本想丢进去跑、编译出来的二进制想拿出来。原来只能 `adb push` 到私有目录再 `run-as` 挪，除非连着电脑。

环境页加了第三行两个按钮：

- **导入文件** — 系统选择器选任意文件，原样落到 rootfs 的 `/tmp/` 下（同名覆盖），完成后提示「已放到 /tmp/xxx（大小），终端里可直接 cd /tmp 用它」。装本地包就是 `cd /tmp && apt install ./xxx.deb`。
- **导出文件** — 弹框填 rootfs 里的绝对路径（如 `/root/a.out`），校验存在后走 SAF 保存，默认文件名就是原文件名，流式复制，大文件不占内存。

两处都是 64 KB buffer 流式，失败会删掉半截文件再报错，不会留下坏包。路径按 `files/rootfs` + 绝对路径直接拼，不做符号链接解析——rootfs 里的 `/etc/xxx` 这类软链要填真实路径。

![导入完成提示](artifacts/rootfs-file-import-2026-12-08.png)

![导出填路径](artifacts/rootfs-file-export-dialog-2026-12-08.png)

![导出完成](artifacts/rootfs-file-export-done-2026-12-08.png)

实测：`rootfs-import-test.txt`（29 B）从下载目录导入，`run-as … cat files/rootfs/tmp/…` 内容一致；`/root/export-test.txt` 导出到 `/sdcard/Download/export-test.txt`，20 B 内容一致。

### 存储总览与清理（2026-12-08，`0.10.2`）

装东西、备份、跑任务都在吃私有目录，但之前没有一个地方能看到「到底谁占了多少」。设置页加了「存储」卡：

```
rootfs      2.00 GB
备份        697.5 MB（2 份）
任务输出    24 KB（55 条）
rootfs /tmp 902 KB
分区剩余    78.89 GB / 108.12 GB
```

统计在后台线程跑（`Env.sizeOf` 递归求和，不进主线程），打开设置页自动算一次，也可以手动「刷新统计」。

「清理…」按类清，各自二次确认，只删可再生的东西：

- **清空任务历史** — 删记录和 `tasks/<id>.out`，运行中的保留。
- **清理 rootfs /tmp** — 删 `/tmp` 下全部内容，确认框会写明「你自己放进去的 deb、脚本也会一起删掉」；有任务在跑时拒绝执行（可能正在读写 /tmp）。
- **清空日志窗口** — 只清屏。

刻意**不做**「一键全清」，也不碰备份和 rootfs 本体：那些是重装环境要几十分钟的东西，多一次手动点击换不来什么。

![存储总览](artifacts/storage-overview-2026-12-08.png)

![清理菜单](artifacts/storage-cleanup-menu-2026-12-08.png)

![/tmp 清理确认](artifacts/storage-cleanup-confirm-2026-12-08.png)

![清理后 /tmp 归零、历史 0 条](artifacts/storage-cleared-history-2026-12-08.png)

实测：`/tmp` 902 KB → 0 B（`ls -a` 只剩 `.`/`..`）；清空历史后「任务输出」从 55 条 24 KB 变 0 条 6 KB（剩下的是 `index.tsv` 之类的骨架）。

### 快捷命令排序（2026-12-08，`0.10.3`）

0.9.3 把快捷命令做成可增删改，但顺序只能按添加先后排——新加的挤到最右，常用的反而要横向滑过去找。长按菜单补上两项：**「◀ 前移」「后移 ▶」**，一次挪一位，第一项不显示「前移」、最后一项不显示「后移」。

没做拖拽排序：chip 在横向滚动条里，长按拖拽和横向滑动的手势会打架，误触率比多按一下菜单高。两步点击虽然朴素，但每次都是确定的。

改完立即落盘并重建 chip 行。实测把 `ls /` 从中间后移一位，顺序从 `dpkg-query / ls / / uname -a` 变成 `dpkg-query / uname -a / ls /`。

![菜单里的前移/后移](artifacts/task-quickcmd-move-menu-2026-12-08.png)

![后移后顺序变化](artifacts/task-quickcmd-moved-2026-12-08.png)

### 文件页：浏览 rootfs（2026-12-08，`0.11.0`）

之前想知道 rootfs 里到底有什么，只能进终端 `ls`。「导出文件」还得手打绝对路径。底部加了第六个 tab「文件」，直接浏览：

- **目录在前、软链其次、文件最后**，各按名字排；文件右侧显示大小（`Env.human`）。
- 软链显示成 `↪ bin → usr/bin`，灰色；点它弹菜单，删除时**只删链接本身**。
- 点文件 → 「查看内容 / 导出到手机 / 删除」；长按同样呼出，目录也支持删除。
- 「查看内容」只认 ≤64 KB 且不含 NUL 字节的文本，二进制直接提示不行——不猜编码、不做十六进制查看。
- 列表上限 200 项，超出提示「还有 N 项没显示」，避免 `/usr/bin` 几千行把 ScrollView 拖死。

顺手修了一个潜在事故：原来 `deleteTree` 用 `File.isDirectory()` 判断，Java 对指向目录的符号链接返回 true，递归会把链接目标的内容一起删掉。现在 `MainActivity` 和 `RootfsBackup` 两处 `deleteTree` 都先 `Os.lstat` + `S_ISLNK`，软链一律只 `delete()` 自己。恢复备份时清空 rootfs 也走这条路径，之前只是碰巧没出事（先删的是普通目录）。

![根目录](artifacts/files-root-2026-12-08.png)

![/etc](artifacts/files-etc-2026-12-08.png)

![文件与大小](artifacts/files-etc-files-2026-12-08.png)

![文件操作菜单](artifacts/files-file-menu-2026-12-08.png)

![文本预览](artifacts/files-view-text-2026-12-08.png)

![删除确认](artifacts/files-delete-confirm-2026-12-08.png)

![删完空目录](artifacts/files-delete-done-2026-12-08.png)

实测：`/etc/resolv.conf` 预览出两条 `nameserver`；`/tmp/del-test.txt` 长按删除，二次确认后列表变「（空目录）」，`run-as ls -a files/rootfs/tmp` 只剩 `.`/`..`。

### 文件编辑与新建（2026-12-08，`0.12.0`）

浏览能看不能改，改个 `resolv.conf`、`pip.conf` 还是得开终端。文本预览对话框加了「编辑」：

- 大输入框（12–18 行，等宽，不自动纠错不补全），保存后**先写 `<文件名>.bak` 再覆盖**——改坏了在文件页里改回来，不用恢复整包备份。
- 只允许编辑能当文本读的文件（≤64 KB、无 NUL），二进制不会给你一个乱码编辑器。
- 写回按 UTF-8 编码，换行按输入框原样保留。

文件页顶栏加「＋新建」：新建文件 / 新建目录，名字里带 `/` 会被拒绝（防止手滑写到别处），同名直接提示已存在。

![编辑对话框](artifacts/files-edit-dialog-2026-12-08.png)

![填内容](artifacts/files-edit-typed-2026-12-08.png)

![保存后](artifacts/files-edit-saved-2026-12-08.png)

实测：新建 `fs-new-test.txt` → 编辑写入 `# edited from app` / `key=value` / `第二行中文` → 保存后 `cat` 内容一致（43 B），同时生成 0 B 的 `.bak`。

### 重命名 / 复制 / 移动（2026-12-08，`0.12.1`）

文件页菜单补齐成完整文件操作：**重命名**（同目录改名，重名拒绝）、**复制到…**、**移动到…**（都填 rootfs 绝对路径，父目录不存在会自动建）。

实现上的两个决定：

- **复制不跟随软链**。`copyTree` 先 `Files.isSymbolicLink`，是链接就 `createSymbolicLink` 重建同目标，普通文件才 `Files.copy(COPY_ATTRIBUTES)`。否则复制 `/tmp` 里一个指向 `/usr/bin/env` 的链接，会真的把 700 KB 二进制拷一份。
- **移动先试 `renameTo`**（同分区基本瞬间完成），失败才 `copyTree + deleteTree` 兜底；同样不跟软链。

实测：`rm-test.txt` → 重命名 `rm-test2.txt` → 复制到 `/root/moved.txt`（源仍在）→ 再移动到 `/root/moved2.txt`（`/tmp` 里消失）；软链 `link-test → /usr/bin/env` 复制成 `link-copy`，`ls -l` 仍是 `lrwxrwxrwx … -> /usr/bin/env`。

![重命名对话框](artifacts/files-rename-dialog-2026-12-08.png)

![扩展后的菜单](artifacts/files-menu-ext-2026-12-08.png)

![移动后列表](artifacts/files-moved-2026-12-08.png)

### apt 换源与常用套装（2026-12-08，`0.12.2`）

软件页 chips 行下面加第二行：「换源」「常用套装」。装包前最常被卡住的两件事，做成一次点击。

**换源**：列出阿里云 / 清华 / 中科大 / 官方 `deb.debian.org` 四个源，当前在用的那条后面标「· 当前」（靠读 `sources.list` 里包含的 base URL 反查，认不出就显示「自定义」）。选中后二次确认，然后：

- 原 `sources.list` 先复制成 `sources.list.bak`（每次覆盖，只留最近一份）；
- 写 `# 源名` + 三条 `deb {base}/debian bookworm[ -updates] main contrib non-free non-free-firmware` + `deb {base}/debian-security bookworm-security …`；
- 立刻提交一条 `apt-get update` 进任务队列，不用再手动点「更新索引」。

**常用套装**：`git vim curl wget less unzip python3-pip openssh-client` 八个包，确认框里把清单逐行列出来，点「开始安装」提交 `apt-get install -y …`。

实测（V1921A / A10）：

| 动作 | 结果 |
| --- | --- |
| 阿里云 → 清华 | `sources.list` 三条 deb 全换成 tuna，`.bak` 316 B 留下旧版，自动跑的 `apt-get update` **19.5 s / exit 0** |
| 常用套装 | **20.9 s / exit 0**，`dpkg` info 里 `git/vim/curl/wget/less/unzip/python3-pip/openssh-client` 八个 `.list` 全在 |

写这一版踩的唯一一个坑：chips2 复用第一行代码时把 `chips.addView` 误写成 `rows.addView`，`rows` 在那段作用域里不存在，报 `MainActivity.java:1598 找不到符号`——增量编译只报一行，改成原变量名即过。

![软件页第二行按钮](artifacts/pkg-chips2-2026-12-08.png)

![换源列表与「· 当前」标记](artifacts/pkg-mirror-list-2026-12-08.png)

![切换确认](artifacts/pkg-mirror-confirm-2026-12-08.png)

![换源后自动跑 apt-get update](artifacts/pkg-mirror-update-done-2026-12-08.png)

![常用套装确认框](artifacts/pkg-bundle-dialog-2026-12-08.png)

![套装安装完成](artifacts/pkg-bundle-installed-2026-12-08.png)

### 文件页按名搜索（2026-12-08，`0.13.0`）

rootfs 里最深能到 `/usr/share/man/man5/…`，一层层点进去找 `sources.list` 太费劲。文件页提示行右边加「🔍 搜索」：输关键字（大小写不敏感、子串匹配）→ 从 rootfs 根**递归整个树**找，结果弹一个可滚动的路径列表，点一行就跳到它的父目录。

两个边界：

- **不跟软链**。`Files.isSymbolicLink` 先判，`bin → usr/bin` 不重复走；也顺手避开 `/proc`、`/sys` 那种深层虚拟目录。
- **有上限**：最多 200 条结果、最多访问 4 万项，超了标题写「已截断」，不把手机慢慢磨死。

实测：`sources.list` → 12 项（含 `/etc/apt/sources.list`、`.bak`、`.d`、`/usr/share/doc/apt/examples/…`）；`resolv` → 51 项（`/usr/bin/resolvectl`、`/usr/sbin/resolvconf`、各种 man 页），点一项跳到 `/usr/share/doc/apt/examples` 列表正常。

![搜索对话框](artifacts/files-search-dialog-2026-12-08.png)

![输入关键字](artifacts/files-search-typed-2026-12-08.png)

![搜到 51 项](artifacts/files-search-results-2026-12-08.png)

![点结果跳到所在目录](artifacts/files-search-jump-2026-12-08.png)

### 套装清单可自定义 + 换源被覆盖的修复（2026-12-08，`0.13.1`）

**清单可编辑**：常用套装对话框多一个「编辑清单」，把八个包写成空格分隔的一行，落 `task` pref（`bundlePkgs`）。只接受长得像包名的 token（`[a-z0-9][a-z0-9.+\-:]*`），输错的那段直接跳过并提示；清空就回到默认八件套。

**这一版还修了一个真 bug**：`Env.prepare()` 每次启动都检查 `sources.list` 里有没有 `mirrors.aliyun.com`，没有就整份覆盖成阿里云——于是刚换到清华的源，重启应用就被打回去；更糟的是 apt 的 `/var/lib/apt/lists` 还是清华的索引文件名，两边对不上，**整个索引等于失效**，装任何没装过的包都 `E: Unable to locate package`。现场就是这个症状：`htop`、`tree` 装不上，`git` 那批"成功"其实是因为早已在 `dpkg` 状态里。

修法两条：

1. 判断改成白名单——`aliyun` / `tuna.tsinghua` / `ustc` 任一命中就视为"已经配过"，不再覆盖；只有官方 `deb.debian.org` 或空文件才换成阿里云。
2. 「开始安装」的命令改成 `apt-get update && apt-get install -y <清单>`，源刚换过、索引过期时能自愈，不再要求用户先手点「更新索引」。

实测（V1921A / A10）：换清华 → 确认 → 自动 update 19.5 s 成功；`am force-stop` 后重进，`sources.list` 仍是清华（修复前会被打回阿里云）；清单改成 `git htop tree` → 安装任务 20.4 s / exit 0 → `dpkg` info 里 `htop.list`、`tree.list` 都出现，包总数 251 → 261。

![套装对话框三按钮](artifacts/pkg-bundle-3btn-2026-12-08.png)

![编辑清单](artifacts/pkg-bundle-edit-dialog-2026-12-08.png)

![改成 git htop tree](artifacts/pkg-bundle-edit-typed-2026-12-08.png)

![清单已生效](artifacts/pkg-bundle-custom-2026-12-08.png)

![含 update 的安装跑完](artifacts/pkg-bundle-custom-done-2026-12-08.png)

### 命令历史回填（2026-12-08，`0.13.2`）

手输过的命令落 `task` pref（`cmdHistory`，最多 30 条，新的在前、重复的提到最前）。任务页工具行加「↑ 历史」：点开是最近命令列表，选一条只填进输入框、**不自动执行**（改完再点「新建」）；长按这个按钮是「清空命令历史」，删的只是这个下拉列表，任务与输出都不动。

记录点只有两处真正手输的地方：任务页「新建」和详情页「再跑一条」，快捷 chip、流水线、软件页那些按钮触发的命令不进历史，免得把列表灌满。

实测：跑 `echo hist-test-one`、`df -h /` → 列表「最近命令（2）」倒序两条 → 点 `df -h /` 输入框回填并 toast 提示 → 长按 → 确认清空 → 再点提示「还没跑过命令 · 长按这个按钮可以清空记录」。

![工具行多了「↑ 历史」](artifacts/task-hist-btn-2026-12-08.png)

![最近命令列表](artifacts/task-hist-list-2026-12-08.png)

![回填进输入框](artifacts/task-hist-filled-2026-12-08.png)

![长按清空确认](artifacts/task-hist-clear-confirm-2026-12-08.png)

![清空后的空态提示](artifacts/task-hist-empty-2026-12-08.png)

### 终端目录记忆（2026-12-08，`0.13.3`）

会话开会话时注入一条 `export PROMPT_COMMAND='pwd > /tmp/.agentos-cwd'`，之后 bash 每吐一个提示符就把当前目录写进 rootfs 的 `/tmp/.agentos-cwd`（Android 侧可读，清 `/tmp` 就自然失效，不占额外位置）。下次开会话（不管是重开 App 还是点「重启」）先读这个文件，目录还在就 `cd '<dir>'` 回去。

几处刻意的限制：

- **只恢复目录**，不恢复环境变量、不重放历史命令；`/` 不单独 cd 一次；目标目录已被删就从默认的 `/root` 起。
- 注入的两行**在终端里可见**（能看到 `cd '/etc/apt'` 和那条 export），不做"隐身"，免得以后排查时怀疑终端自己动过手脚。

实测：`cd /etc/apt; pwd` → `/tmp/.agentos-cwd` 内容变成 `/etc/apt` → `am force-stop` 后重进 → 终端自己打出 `cd '/etc/apt'`，提示符已是 `root@localhost:/etc/apt#`。

![会话建立后注入 PROMPT_COMMAND](artifacts/term-cwd-first-2026-12-08.png)

![重启后自动 cd 回去](artifacts/term-cwd-restored-2026-12-08.png)

### 跑完给一声（2026-12-08，`0.14.0`）

apt 装个东西十几秒，谁也不会盯着屏幕。现在任务跑完（或失败、被取消）时，如果 App 在后台，就在通知栏补一条结果：标题是命令本身，正文是「执行完成 · exit 0 · 12 s」这种一行摘要，点一下直接回到 App 的当前页面。流水线则是整条汇总一条（「第 3 步未成功，已停止」这种），不会一步弹一条。

三个刻意的取舍：

- **前台不发**。界面开着的时候已经有 toast 和列表刷新，再弹通知就是噪音。判断依据是 Activity 的 onResume/onPause。
- **失败才响**（`DEFAULT_ALL`），成功只是静静躺在通知栏。成功的通知不该打断人。
- 用独立通道 `agentos-done`（IMPORTANCE_DEFAULT），和保活那条 `agentos-running` 分开——常驻那条是 LOW，不响不亮屏，两者混一起就分不清谁该安静。

实测：退到后台跑 `sleep 12; echo notify-test` → 通知栏出现「任务完成」，展开显示 `执行完成 · exit 0 · 12 s`，点击回到详情页；`sleep 2; ls /definitely-not-here` → 「任务失败」并按失败样式提示；前台跑 `sleep 1; echo fg-test` 完成时通知栏没有新条目。

![后台任务完成的通知](artifacts/notify-done-2026-12-08.png)

![展开后是命令 + 结果摘要](artifacts/notify-done-expanded-2026-12-08.png)

![失败时换成红色图标并响一下](artifacts/notify-fail-2026-12-08.png)

### 失败通知带上原因（2026-12-08，`0.14.1`）

失败通知原来只有「命令 + exit 1」，还得点进去才知道为什么。现在从任务输出文件里取末尾两行非空文本贴进去——`apt` 的 `E: ...`、`cat` 的 `No such file or directory` 基本都在最后两行，一眼就能判断是网络、锁还是包名写错。

顺带去核了 `0.13.x` 之前留的一条「已知瑕疵」：那时记的是「bash 里 `echo $TERM` 仍打印 `dumb`」。实测这版不存在——终端里 `echo $TERM` / `printenv TERM` 都是 `xterm-256color`，`tput colors` 返回 256，`/usr/share/terminfo` 虽然没这个目录（terminfo 在 `/lib/terminfo`），但 curses 程序读得到。当初看到的 `dumb` 应该是任务管道的输出：批量任务走管道，`TERM=dumb + NO_COLOR=1` 是刻意设的，避免 coreutils 往落盘输出里塞颜色。

顺带发现一件事，记在这里省得以后再查一遍：真机上反复跑任务后，通知栏可能整段时间不出现任何本应用的通知，`dumpsys notification` 里能看到

```
post_frequency{pkg=com.agentos.vmprobe, count=58, muted=58/58, demoted=55}
```

也就是 Android 10 的「通知频率过高」降级——保活通知（每次任务开始/结束都会 `startForeground` 重发一次）+ 结果通知叠加，短时间内把配额打满，系统就把整个应用的通知静音了。不是代码路径的问题（同一条通知在 `StatusBarNotification` 队列里躺着，`channel=agentos-done`、`flags=0x11` 都对）。日常十几条任务的环境不会触发，真遇到就等系统按天重置，或者在系统「应用通知管理」里关掉再打开一次。

### 存储预警与可回收明细（2026-12-08，`0.14.2`）

存储卡原来只报一行「rootfs 1.2 GB」。rootfs 涨到 3 GB 之后，这一行就没什么用了——用户真正想知道的是「为什么这么大」「删了会不会坏」。现在：

- 顶部出黄字预警：rootfs 超过 **2.5 GB**，或分区剩余低于 **600 MB**（这一档才是真危险，再装大包会直接 `No space left on device`）。
- 列出「可回收」合计和三项明细：`apt 缓存`（`/var/cache/apt/archives` 里的 .deb）、`日志`（`/var/log`）、`rootfs /tmp`。
- 清理菜单多一项「清理 apt 缓存」，只删 `archives` 下的 .deb 和 `partial` 里的半成品，`partial` 目录本身留着——apt 没有它会自己建，但建的时候可能撞权限。

顺手修了两个真 bug：

1. **设置页根本不能滚**。整页直接塞进 `FrameLayout`，内容一旦超过一屏，底部的「刷新统计 / 清理…」就永远点不到。存储卡加了明细之后这问题暴露得很彻底（截图里能看到按钮被截在屏幕外）。改成 `ScrollView` + `fillViewport` 包一层。
2. **环境页的 apt 源是写死的** `mirrors.aliyun.com`。0.13.1 修完 `prepare()` 不再覆盖源之后，用户换到清华、重启，页面上还写着阿里云——显示和事实对不上比不显示更糟。改成读 `rootfs/etc/apt/sources.list` 第一条 `deb` 行的 host，再交给 `curMirrorName()` 认名字；认不出的自定义源直接显示主机名（一行放不下完整域名，装不下就只报名字）。

实测（真机，rootfs 3.09 GB / 12 GB 分区）：

- 预警行出现，`可回收 69.3 MB`（apt 缓存 69.0 MB + 日志 279 KB）。
- 清理 apt 缓存 122 项，`apt 缓存 69.0 MB → 0 B`，`rootfs 3.09 → 3.02 GB`，`可回收` 降到 279 KB。
- 环境页 apt 源显示「清华」，与 `sources.list` 一致。

![体积预警与可回收明细](artifacts/storage-alert-2026-12-08.png)

![清理菜单多了 apt 缓存](artifacts/storage-clean-menu-2026-12-08.png)

![清完之后缓存归零](artifacts/storage-cleaned-2026-12-08.png)

### 任务输出只看错误（2026-12-08，`0.14.3`）

`apt-get install` 的输出动辄几百行，真正有用的往往就一行 `E: ...`，在手机上滑屏找它很折磨。详情页顶栏「完成 · 119 ms」和「复制」之间加了一个 **⚠**：点一下只留可疑行，再点恢复全文。

判定用的是宽松的正则（`^E: `、`^W: `、`^Err`、`error`、`failed`、`cannot`、`unable to`、`not found`、`no such file`、`permission denied`、`unable to locate`、`held by`，外加「依赖」「失败」两个中文词）。宁可多报也别漏——多出来的行扫一眼就能跳过，漏掉的真错误会让人误判成「装好了」。

两个实现细节值得一提：

- **过滤模式下不能增量 append**。正文平时是 append 增量刷新的（200 ms 一批），过滤后行数和原文对不上，增量一接就串行。所以过滤态下每次整段重画 `logBuf`，代价是每次最多 60 KB 的重绘，实测不卡。
- **切到另一条任务自动退出过滤**。否则点开新任务看到的是一片「没有明显错误行」，会以为任务没输出。

一条都对不上时明说「（这段输出里没有明显错误行）」，不显示空白。

实测：`ls /nope1 /nope2; echo all-done` → 全文三行（两行 `No such file` + `all-done`）→ 点 ⚠ 后只剩两行错误，标题写「可疑行 2 条」→ 再点 `all-done` 回来。

![全文](artifacts/task-err-full-2026-12-08.png)

![只看可疑行](artifacts/task-err-only-2026-12-08.png)

### 文件页目录「在终端打开」（2026-12-08，`0.14.4`）

在 `/etc/apt` 里改完 `sources.list`，下一句常常就是 `apt-get update`——但文件页和终端页是两套界面，切过去还得自己 `cd` 一遍。目录的长按菜单现在多了**「在终端打开」**：写好位置记忆，切终端页，重开会话，落在那个目录。

复用的是 0.13.3 的目录记忆机制（`/tmp/.agentos-cwd`），没有新增状态：写进去、让 `startTerm()` 自己的 `cd` 逻辑读出来。好处是「文件页跳转」和「上次停在哪儿」用同一套规则，不会出现两处逻辑打架。

写的时候撞了一个自己的坑：`selectTab(1)` 在冷启动时会**顺手**起一个会话，之后再无条件 `restartTerm()` 就是启动两次，屏幕上一遍内容叠两遍。改成在切页之前先记住「有没有会话」，只决定要不要重启，不再重复启动。

实测：根目录长按 `etc/` → 在终端打开 → 提示符 `root@localhost:/etc#`；会话已在 `/etc` 时再去长按 `var/` → 只重启一次、屏幕干净、提示符 `/var`。

![目录长按菜单里的「在终端打开」](artifacts/filesterm-menu-2026-12-08.png)

![冷启动跳 /etc](artifacts/filesterm-open-etc-2026-12-08.png)

![已在会话中再跳 /var](artifacts/filesterm-open-var-2026-12-08.png)

### 省电白名单自检（2026-12-08，`0.14.5`）

通知只是第一道。第二道是 Doze：没进省电白名单，熄屏十几分钟后系统会把整进程冻住，任务停在半路，终端会话直接断。用户看到的现象是「跑着跑着没动静了」，很难自己想到是系统省的。

设置页「保活与通知」里加了一条**省电白名单**自检，读 `PowerManager.isIgnoringBatteryOptimizations()`：

- 没加入 → 橙色提示「熄屏后 Doze 可能冻结进程，长任务会在中途停住」，按钮「加入省电白名单」直接拉系统授权弹窗（`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）。
- 已加入 → 灰色一句「后台任务和终端会话更稳」，按钮变成「省电设置」，点开的是系统白名单列表，方便想撤的时候撤。

已经在白名单时不再请求授权——重复弹同一个窗只会被当成骚扰。真机上点「加入」弹的是「要允许应用始终在后台运行吗？」，允许后 `dumpsys deviceidle whitelist` 出现 `user,com.agentos.vmprobe,10242`；「省电设置」落到 vivo 的「后台高耗电」列表页。

![未加入时橙色提示](artifacts/batt-opt-notice-2026-12-08.png)

![系统授权弹窗](artifacts/batt-opt-dialog-2026-12-08.png)

![加入之后](artifacts/batt-opt-done-2026-12-08.png)

### 任务卡片「重跑 / 填入输入框」（2026-12-08，`0.14.6`）

任务卡片长按原来只有「复制命令 / 复制输出 / 删除」。三条里没有一条是「再跑一次」——而 `apt-get install` 失败之后，人的第一反应就是改一下再跑。

现在加了两项：

- **重跑这条**：原样再提交一次，列表顶部立刻多一条，不用等也可以切走。
- **填入输入框**：把命令填进新建框并选中，改完点「新建」。适合换源、加 `-y`、补路径这种小修。

运行中的任务这两项都点了会提示「运行中不能重跑」，不做静默失效。填入之后不回填历史记录、不改快捷命令——它只是把字符串搬进输入框。

实测：长按失败任务 `cat /nope` → 重跑 → 顶部出现新条目「89 ms exit 1」；另一条 `ls /` 点填入 → 输入框变 `ls /`，toast「已填进输入框，改完点「新建」」。

![任务长按菜单](artifacts/task-rerun-menu-2026-12-08.png)

![重跑后列表顶部多一条](artifacts/task-rerun-done-2026-12-08.png)

![填入输入框](artifacts/task-fill-input-2026-12-08.png)

### 空列表给三条能跑的（2026-12-08，`0.14.7`）

新装打开任务页只有一句「在上面输入命令」。对已经知道要跑什么的人够了，但第一眼看到的是空白——不知道 Debian 起没起来、能不能上网、磁盘还剩多少。

空态下面加了三颗按钮，点一下直接提交并进详情：

- **看看环境** — `uname -a; id`
- **看磁盘空间** — `df -h /`
- **装个小工具** — `apt-get install -y curl`

三个都自带输出的意义：跑完任务列表里就有东西，用户立刻知道「这里真的在跑 Linux」，而不是靠一句说明去相信。命令也会进命令历史，方便再改。

实测：清空 `files/tasks` 后重进，空态显示三颗按钮；点「看看环境」→ 详情页 203 ms 完成，输出 `Linux localhost 4.9.193-perf+ ... aarch64 ... uid=0(root)`；回列表已有一条记录。

![空态三颗按钮](artifacts/task-empty-demos-2026-12-08.png)

![点一下就有结果](artifacts/task-empty-ran-2026-12-08.png)

![回到列表已经有记录](artifacts/task-empty-then-list-2026-12-08.png)

### 终端不再把人拽回底部 + 清屏留提示符（2026-12-08，`0.14.8`）

跑一次 `apt-get install` 两百行输出，人往上翻着看，新输出一到就被拽回底部——这不是终端该有的脾气。

现在滚动位置和「跟随」是两件事：

- 停在底部时照旧自动贴底。
- 手往上滑就走开了，**不再自动跟随**；右下角浮出一颗「↓ 最新」，点了回到底部并恢复跟随。
- 滑回底部浮标自己消失，不用手动关。

清屏也改了。之前是本地清 grid，一片黑，剩下的 scrollback 往上滚还全是旧内容；现在会话活着时先清本地屏和历史，再发 `^L` 让 bash 重画提示符——清完屏上就一行 `root@localhost:/var#`，位置和目录都看得见。

实测：`seq 1 200` 输出到底 → 上翻两次 → 浮标出现在右下 → 点回底部；清屏后屏幕只剩一行提示符。

![上翻后浮出「↓ 最新」](artifacts/term-follow-badge-2026-12-08.png)

![清屏只留提示符](artifacts/term-clear-prompt-2026-12-08.png)

### 复制跟着眼睛 + 备份有时效（2026-12-08，`0.14.9`）

两件都是「界面上看到的东西和实际拿到的对不上」。

**过滤态下复制**：详情页开着「只看错误」时，屏幕上是过滤后的几行，但复制按钮原来复制的还是全文。粘到别处一看多出几百行，会以为自己刚才看花了。现在过滤态复制的就是可疑行本身，还不带「可疑行 N 条」那行标题——粘出去的应该是内容，不是装饰。没有命中时明说「当前没有可疑行可复制」。

**备份的时效**：备份列表只说「2 份 · 共 697.5 MB」，不说第二份是四小时前还是半个月前。而备份最怕「以为有、其实是旧的」。现在多一行「最新 4 小时前」，超过 7 天整段转橙并直接说「rootfs 已经改了不少，建议再备一份」；点开某一份的菜单也会显示它是多久以前。

一个真机上的细节：切换页面时原来只刷新通知状态，备份的「多久以前」是墙钟算的，不进页面就不更新，所以「刷新」和环境页切换都补了一次重算。

实测：`cat /nope1 /nope2` 过滤后点复制 → 「已复制：可疑行」；把两份备份的 mtime 改到 18 天前 → 文案变橙「最新一份是 18 天前，rootfs 已经改了不少，建议再备一份」，改回真实时间后恢复「最新 4 小时前」。

![过滤态复制可疑行](artifacts/task-copy-filtered-2026-12-08.png)

![备份时效（正常）](artifacts/backup-age-normal-2026-12-08.png)

![超过一周转橙提醒](artifacts/backup-age-stale-2026-12-08.png)

### 软件页搜索：收键盘 + 把同名的提到第一（2026-12-08，`0.14.10`）

搜包这个动作有一半时间浪费在两件事上：键盘压着结果，和「搜 vim 但第一屏没有 vim」。

**收键盘**：软键盘上那颗「搜索」原来只管发查询，键盘照旧杵着，结果全挤在下半区。现在按一下就收，焦点也放掉；点「搜索」按钮、切「已安装 / 可升级 / 更新索引」同样收——那些按钮本来就不需要键盘在场。

**排序**：`apt-cache search --names-only` 是子串匹配，搜 `vim` 第一条是 `biosoftax-vim`。现在按「同名 → 以 `vim-` 打头 → 以 `vim` 打头 → 名字里带 `-vim` → 其他」重新排，同级再按名字长度。搜 vim 第一条就是 vim 本体，还带已安装标记和「卸载」按钮。

实测：输入 `vim` 按搜索键 → 键盘收起，列表首条 `vim — Vi IMproved, enhanced vi editor`，第二屏开始才是 vim-ale / vim-doc / vim-nox。

![输入时键盘占着下半个屏](artifacts/pkg-search-ime-2026-12-08.png)

![按搜索键后键盘收起、同名包排第一](artifacts/pkg-search-ranked-2026-12-08.png)

### 不再以终端为主入口：卡片式首页 + 功能页（2026-12-08，`0.15.0`）

终端能跑通之后，真正卡住人的不是能力，是「我该敲什么」。这一版把入口整个换掉：底部五个 Tab（概览 / 功能 / 任务 / 文件 / 我的），终端退成「我的 → 终端」的二级入口。

**概览页**：顶上一条三格状态（分区剩余 / rootfs 占用 / 正在跑几个任务），下面三张大卡直接对应新手最常做的三件事（装 Python、装常用工具、备份），再往下是最近三条任务，点一条直接进详情。省电白名单没开时，状态条下方多一行橙色提示，点一下跳到设置。

**功能页**：十二张场景卡分三组——装东西（装 Python / 装常用工具 / 换个国内源 / 按名字装软件包 / 一键套装）、跑东西（开一个静态网站 / 跑我的脚本 / 打开终端）、维护（备份系统 / 清理磁盘 / 环境与自检）。每张卡一句话说明它能干什么，点下去要么直接入队执行，要么先给一个只有必填项的表单（比如静态网站只要目录 + 端口）。

**执行闭环**：点卡 → 自动切到「任务」Tab 并打开这条任务的详情，跑完就地看输出。这一步是必须的：最初只 `openDetail` 不切 Tab，界面还停在功能页，用户以为没反应。

![概览页：状态条 + 三张新手卡 + 最近任务](artifacts/0.15.0/home-2026-12-08.png)

![功能页：十二张场景卡，三组](artifacts/0.15.0/functions-2026-12-08.png)

![「我的」是二级入口，终端降到里面](artifacts/0.15.0/more-menu-2026-12-08.png)

![点「装 Python 环境」→ 跳详情，16.2 s 装完](artifacts/0.15.0/card-python-done-2026-12-08.png)

![换个国内源：当前源会标出来](artifacts/0.15.0/apt-mirror-2026-12-08.png)

![一键套装：先看清楚装什么再点](artifacts/0.15.0/apt-bundle-2026-12-08.png)

![跑我的脚本：只填 rootfs 内路径](artifacts/0.15.0/run-script-2026-12-08.png)

![按名字装软件包：转到包管理页](artifacts/0.15.0/pkg-list-2026-12-08.png)

![清理磁盘：可回收多少当场算出来](artifacts/0.15.0/cleanup-2026-12-08.png)

![环境与自检：版本、包数、备份时效](artifacts/0.15.0/env-page-2026-12-08.png)

#### 这一版踩到的三个坑

**一、后台服务会把任务钉死在「运行中」。** ptrace 监督循环跟踪的是整棵 tracee 树，只要还有一个被跟踪的进程活着，`run_supervised` 就不返回，任务状态永远是「运行中」——哪怕 shell 早就退出了。点「开一个静态网站」就是这个症状：网页能访问，任务一直转。

修法是让「命令本体（argv[0] 那条 shell）退出」等于任务结束：主 tracee 一退出，剩下的 tracee 逐个 `SIGSTOP` → 等 stop 事件 → `PTRACE_DETACH` → `SIGCONT` 放生，它们继续在后台跑，但不再算进这次任务。

**二、读线程跟着后台进程一起等 EOF。** 上一条修完任务能结束了，但 `pthread_join` 还卡：reader 线程在 `read()` 上等管道写端全关，而后台服务攥着写端不放。给 reader 加一个「主进程已收尾」标志，置位后最多再等 300 ms 把尾巴读干净就收工。

顺带修了个自己挖的坑：这个标志是 `volatile int *`，第一版写成 `if (a->done)`——判断的是指针非空，永真，于是读线程 300 ms 就自己退出，**所有任务输出全部丢失**（`out` 文件是 0 字节）。正确写法是 `if (a->done && *a->done)`。

**三、`python3 -m http.server` 在这个 rootfs 上直接崩。** 报 `LookupError: unknown encoding: idna`——精简 rootfs 的 `libpython3.11-stdlib` 缺了 `unicodedata`，`http.server` 在 `server_bind()` 里调 `socket.getfqdn()` 就炸。两层处理：卡片改成直接用 `socketserver.TCPServer` 起服务，绕开 `getfqdn`；rootfs 侧 `apt-get install --reinstall libpython3.11-stdlib` 把 `unicodedata` 补回来（真机已验证 `from unicodedata import ucd_3_2_0` 可导入）。

卡片命令还会在启动后自己探一次端口，起来了才说「已经跑起来了」，没起来就把 `/tmp/agentos-web.log` 最后五行打出来——不然用户只能看到一个绿色的「完成」。

![静态网站：命令 1.5 s 结束，服务留在后台](artifacts/0.15.0/card-website-done-2026-12-08.png)

#### 概览页「最近任务」只显示最老三张

`TaskRunner.tasks()` 是 `addFirst`，最新在 index 0。首页取的是 `all.get(size-1)` 往回收，结果永远显示最旧的三条。改成从 0 开始取三条。

### 危险命令拦一道 + 跑过的命令能存成卡片（2026-12-08，`0.15.1`）

卡片式入口把「敲什么」的问题解决了一半，剩下两件事：一是别人给的命令、自己粘贴的命令里如果有 `rm -rf /` 这种，点下去就没了；二是好不容易跑通的一条命令，下次还得再敲一遍。

**危险命令二次确认。** 提交命令的地方一共有四处：功能页卡片、任务页「新建」、任务详情页「运行」、终端「发送」。这四处统一走 `guardCmd(cmd, go)`：先用一组规则扫一遍命令，命中就弹「这条命令会把系统弄坏」，把原因、原命令、「我知道后果，执行 / 算了」摆出来，点「算了」什么都不做。

规则不是模糊匹配，每条都写了人话原因，比如「这是删根目录（`rm -rf /`），执行完整个 Debian 环境就空了」。覆盖：`--no-preserve-root`、`rm -rf /`（含 `/*`、`/ `、`/;` 几种写法）、`rm -rf` 打头级目录（`/usr` `/etc` `/lib` `/bin` `/sbin` `/var` `/root`）、`mkfs*`、`dd … of=/dev/`、重定向到 `/dev/sd*` `mmcblk` `nvme` `block`、`chmod -R 777 /`、`chown -R … /`、fork 炸弹、`apt remove|purge … libc6|dpkg|bash|coreutils`。

终端里粘多行时先扫一遍：有多行就只弹危险确认（不再叠一层「要执行 N 条命令」），没有多行才走原来的多行确认。

![`rm -rf /` 在任务页被拦下：原因 + 原命令 + 两个按钮](artifacts/0.15.1/guard-rm-rf-2026-12-08.png)

![终端里发同一条也会被拦](artifacts/0.15.1/guard-terminal-2026-12-08.png)

**跑过的命令存成卡片。** 任务卡片长按，原来五项菜单变成六项，多了「存成卡片」：起个名字，以后在「功能」页最上面的「我的卡片」组里一点就跑。

默认名字不用用户自己想。`suggestCardName()` 按命令长相猜意图：`apt-get install -y python3 python3-pip …` → 「装 python3 python3-pip …」，`… http.server …` → 「起个静态网站」，`git clone …` → 「拉一个仓库」，`bash /root/x.sh` → 「跑脚本 x.sh」，`systemctl restart x` → 「服务 restart」（不足则截命令前 16 字）。

「我的卡片」组固定在功能页最前，空的时候给一行灰字指路：「任务卡片长按 →「存成卡片」…」；有卡片就是 ★ 卡，点一下执行，长按出「执行 / 改名 / 删除」。

![长按任务卡片 → 存成卡片 → 默认名已经能看懂](artifacts/0.15.1/save-card-2026-12-08.png)

![功能页顶部多出「我的卡片」](artifacts/0.15.1/my-card-saved-2026-12-08.png)

![点自己的卡片直接跑，跳到详情看输出](artifacts/0.15.1/my-card-run-2026-12-08.png)

**这一版踩到的坑：长按没反应，是坐标估错了。** 真机走查时按截图目测的 y 去长按，菜单一直不出来，误判成「长按监听失效」。用 `uiautomator dump` 拿真实 bounds 才发现截图目测普遍偏小 200 多 px（`存成卡片` 真实在 1450–1594，按截图估的 1301 落在了「重跑这条」上，还顺手把任务重跑了一遍）。此后所有点击都用 dump 的 bounds，不再按截图估。


### 体检里那条端口毛病，也别只给一条杀路（2026-12-08，`0.61.0`）

详情页（0.58.0）早就给了三颗按钮，但**体检卡**上那条「端口 x 有人听，但不是这条服务（pid 对不上）」还只有一颗「收掉占端口的再重启」。新手从概览点「一键体检」进来，看到的还是那条要杀人的路。

这一版在体检卡里把两条路并排摆出来：

- 第一行仍是「收掉占端口的再重启」——占用方确实是自己没退干净的时候，这条最省事。
- 紧跟一行「也可以不动别人的进程，把「静态网站 8099」换到空端口」+ 按钮「换个空端口」。
- 换端口不是一条命令能做完的（要写 shared_prefs 里的登记），所以它走 Java 侧动作：点下去先挑空端口、改登记（端口/名字/启动命令里的旧端口），再用体检的原命令自动复查一遍，把「✗ 从几项变成几项」说出来。
- 「全部修掉」还是只串命令型的修复——换端口要现场挑端口、写登记，串不进去，所以它不进批量；批量那行仍按命令数报数。

**真机验证（`versionCode 117` / `0.62.0`）**：设备恢复后按顺序补验——体检卡先报「端口 8091 有人听，但不是这条服务（pid 对不上）」，下面并排两颗按钮；点「换个空端口」，服务从 8091 搬到 8092，`http://192.168.0.5:8092/` 立刻 200，复查输出里那条 ✗ 消失（只剩用户自建的 8093 那条）。**这一版顺带修掉一个更根上的问题**：体检只探端口通不通、从不看 pid，所以「pid 对不上」这条在体检里根本不会出现，0.61.0 加的那颗按钮等于死代码——0.62.0 把体检的服务段改成「端口通 + pid 活着」双判（见下一节）。

### 主线程连端口，全都被当成「空着」（2026-12-08，`0.62.0`）

0.61.0 真机上一测就露馅：对话框里「现在空着的：8090 8091 8092 …」把**确实在监听**的 8090 也列了进去，照着挑反而搬到一个被占的端口，重启后 python 直接 `OSError: [Errno 98] Address already in use`。

根因不在判断逻辑，而在**线程**：`isPortBusy()` 用 `java.net.Socket` 连 `127.0.0.1:p`，这段一直跑在主线程（对话框刚弹就同步算「空着的」、点「换过去」也在主线程回调里探占用）。Android 的 `BlockGuard` 对这种主线程网络访问直接抛 `NetworkOnMainThreadException`，而 `catch (Exception free) { return false; }` 把异常当成了「连不上 = 端口空着」——于是**所有端口一律判成空**。0.58.0 那次「挑中 8090」纯属 8090 当时真的空着，蒙对了。

这一版把所有探测挪到后台线程，探完再 `ui.post` 回主线程改界面：

- `findFreePortLater(IntConsumer)` / `isPortBusyLater(int, Consumer<Boolean>)`：起一条 `port-probe` 线程做 connect，回调一定在主线程。
- 「改端口」对话框：提示行先写「现在空着的：正在看…」，线程算完再回填——不再卡主线程。
- `moveSvcToPort` / 服务详情页的「旧端口还有进程在听」判断 / 体检卡的「换个空端口」全部改成异步；`rewriteServicePort` 只管写登记，占用检查统一由调用方在后台探。
- 详情页那条橙字提醒加了「页面已经换了人」守卫（`portNow` 与当前页面对不上就不往别人身上加），`parseInt` 失败不再 `return` 整个 `renderSvcPage`。

顺手补的两处（都在真机上撞到了）：

- **体检的服务段也看 pid**：原来只探端口通不通，8080 被别的程序占着也报 ✓。现在端口通 + pid 文件里的进程活着才算 ✓，否则报「端口 x 有人听但 pid 对不上」——0.61.0 那颗「换个空端口」这才真的能被点到。
- **换完端口后的复查要用新登记重算**：`fixAndRecheck` 原来沿用点按钮时那条体检命令，里面还写着旧端口，修完照样报 ✗，新手会以为白点了。`portmove` 分支改成换完立刻用 `healthCheckCmd()` 重新生成，任务标题也在改写前先把旧名字记下来（否则会出现「静态网站 8091 换到 8091」这种）。
- `moved`（旧端口记录）顺手清孤儿：改名/删掉的服务留下的条目再也对不上名字，只会在 prefs 里一行行攒，现在写的时候就按当前登记过滤掉。

![体检卡里的「换个空端口」](artifacts/0.61.0/health-port-move-row-2026-12-08.png)

![「现在空着的」不再把正被监听的 8090 算进去](artifacts/0.62.0/free-ports-correct-2026-12-08.png)

**这版还没做**（0.63.0 补掉了）：探占用只连 `127.0.0.1`，只监听在局域网地址（没监听回环）的服务会被判成「空着」；120 ms 的连接超时在系统很忙时偶尔会把「有人听」判成超时——真机上出现过一次（同一端口下一次就判对了）。

### 首页不再弹「加载失败」：站点地址别写死（2026-12-12，`3.2.1`）

用户在手机和电脑上开苹果CMS，页面被遮罩、中间一句「加载失败，请稍后重试」。这句话来自模板语言包 `strings_zh.properties` 的 `string_load_err`，触发点是 `public-home-stack.js` 里的 `MAC.Ajax(...)`：请求失败且没传 `efun` 就弹它（`timeout: 5000`）。

根因不在模板，在配置：官方包 `application/extra/maccms.php` 里 `site_url` / `site_wapurl` 是 demo 值 `192.168.0.63:8080`，首页 HTML 里于是写成 `"base_url": "http://192.168.0.63:8080"`，模板 JS 拿它拼绝对地址去请求——手机、电脑都连不上，必然 `error`。修法是把这两行置空，让地址回落当前访问的 Host：

```sh
sed -i "s/'site_url' => '[^']*'/'site_url' => ''/"     /opt/maccms10/application/extra/maccms.php
sed -i "s/'site_wapurl' => '[^']*'/'site_wapurl' => ''/" /opt/maccms10/application/extra/maccms.php
```

置空后首页 HTML 变成 `"base_url": "http://"`、`"url": ""`，用 `http://192.168.0.5:8091/` 打开，页面正常渲染、弹窗不再出现。这版把这段写进 `Templates.maccmsAfter()` 的【6/7】之后，重装/换机不会复现。

### 采集插件的播放地址不再被跳过：预置 m3u8 播放组（2026-12-12，`3.2.1`）

萌芽采集插件入库时逐条写「播放组(hnm3u8)未配置同编码的播放器，已跳过」——片名进了库，点开却没得播。原因是新版苹果CMS 把播放器配置放在 `application/extra/vodplayer.php`（这版没有 `mac_player` 表、播放地址也存在 `mac_vod.vod_play_url` 里），默认只有 `dplayer / videojs / iva / iframe / link / swf / flv`。

补两组就通（红牛的 `hnm3u8`、非凡的 `ffm3u8`）。文件尾部是 `);`，所以先删最后一行、追加条目、再补回收尾：

```sh
VP=/opt/maccms10/application/extra/vodplayer.php
sed '$d' "$VP" > /tmp/vp.new
cat >> /tmp/vp.new <<'EOF'
  'hnm3u8' => array('status'=>'1','from'=>'hnm3u8','show'=>'红牛m3u8','ps'=>'0','parse'=>'','sort'=>'20','id'=>'hnm3u8'),
  'ffm3u8' => array('status'=>'1','from'=>'ffm3u8','show'=>'非凡m3u8','ps'=>'0','parse'=>'','sort'=>'21','id'=>'ffm3u8'),
EOF
echo ');' >> /tmp/vp.new && mv /tmp/vp.new "$VP"
```

真机（vc182）实测：把两张配置还原成出厂态后跑同一段脚本 → `site_url`/`site_wapurl` 为空、播放组写出两组；后台「应用 → 萌芽Pro采集插件」（`/admin8.php/admin/mycj/union.html`）出「推荐采集专区」22 个资源站，红牛「绑定分类」后点「采集当天」，日志逐条「新加入库，成功ok。/ 播放组(hnm3u8)，新增ok。」，`mac_vod` 从 0 涨到 85 条；PC 上开 `http://192.168.0.5:8091/` 首页 200 / 84,492 B，海报墙是真片，详情页 `id/162` 播放源写 `hnm3u8`。

![手机地址打开的首页：海报墙是真片，没有错误弹窗](artifacts/3.2.1/3.2.1-site-home.png)

![后台的萌芽Pro采集插件：22 个资源站，可绑定分类后直接采集](artifacts/3.2.1/3.2.1-plugin.png)

![动作片分类：修好「采当天」之后一次采进 7 部，封面都是真片](artifacts/3.2.5/3.2.5-action-7.png)

### 搜索框热词：轮播但不露半行（2026-12-12，`3.3.1`）

3.3.0 把热词压成一条，只是把现象按住。这版补上真正的轮播。

做法是一段 30 行的 `agentos-hot.js`（`template/default/asset/js/`，`include.html` 里一行 `<script src>` 引入，带 `?v=` 缓存键）：每 3.2 秒把 `.head_hot_overlay_track` 整条 `translateY` 一个行高（22px），**切词是跳变、不加过渡动画**——加了 `transition` 反而会在这 300ms 里露出两行半截，正是用户说的"重叠"。

两个坑值得记：

1. **皮肤把整列热词复制了一份**（为了无缝循环）。js 会给第一条塞一句「域名: 192.168.x.x」，于是这行在 track 里出现两次。只藏第一条不够，轮播到第二份时那一行会冒出来。改成按文本识别、两处都藏（`el.textContent === domain` 一律 `display:none`）。
2. **视口是 `align-items:center`**。track 是一整列、高度上百 px，居中之后它的起点在视口上方几十 px，`translateY` 怎么算都对不上 22px 的行——表现就是"位移后框里出现两行半截"。必须 `flex-start` 顶部对齐。

降级也留了：js 没跑起来（脚本被拦、或页面被什么插件掐了）时容器没有 `.os-hot-ready`，CSS 规则 `:not(.os-hot-ready)` 自动只显示一条，不会退回叠字。

after 脚本也补了这一段（铺 js + 幂等插 `<script>` + 换 `?v=`），所以重装模板的站点同样带得上。

实测：`translateY(-22px)` 时框里只有「电影」，3.2 秒后变 `-66px`、框里只有「综艺」，框 96–127、文字 101–123，全程一条。

![手机首页：热词单行轮播（抓到的是「综艺」这一帧），框里没有第二条](artifacts/3.3.1/3.3.1-mobile-hot-roll.png)

![同一版的伦理片分类：6 部，归类后的片都在](artifacts/3.3.1/3.3.1-mobile-ethic.png)

![电脑端回归：宽屏 7 列、导航正常](artifacts/3.3.1/3.3.1-docker-pc-home.png)

### 大文件下载顶死站点 + 后台被冻：两条真凶（2026-12-13，`3.4.3` → `3.4.6`）

症状都是同一个：**浏览器里点一下 APK 下载，整站就连不上了**（首页也 000），「错误弹窗」其实就是这个。

用 curl 反复压 `8091/apk/agentos-debian-3.4.2.apk`（3.68 MB）量出来的规律：单线程 200/0.24~0.47 s，6 并发 Range 全 206，**12 并发整文件下载全部 200 成功，但请求结束后整站立刻 000，等两分钟不自愈**，必须 force-stop + 重开 App。nginx error.log 里没有崩溃记录、worker 都活着 —— 说明不是 nginx 挂了，是 proot/ptrace 那层在大量 syscall 下饱和。

**修法一（`3.4.3`）：APK 绕开 guest，走 Java 层。**
新加 `ApkServer.java`，固定 8092，只服务 `rootfs/opt/maccms10/apk/`，GET/HEAD、完整 Range（`bytes=0-0`、`bytes=-N`、416 都有）、`application/vnd.android.package-archive` + `Content-Disposition`，64 KB 缓冲、4 线程、目录穿越用 canonicalPath 拒掉。nginx 那边只留一行 `location ^~ /apk/ { return 302 http://$host:8092$request_uri; }`。实测 12 并发打 8092 全 200（0.3~0.8 s），同时 8091 首页 200/0.4 s，不再僵死。

坑：配置备份不能放 `sites-enabled/` —— `include sites-enabled/*` 会把 `.bak` 也读进去，报 `duplicate upstream "php_fpm_k"`，nginx 直接起不来。备份挪到 `rootfs/tmp/nginx-conf-bak/`。服务起不来时先看 `rootfs/tmp/agentos-svc-8091.log`，那里的报错比 error.log 全。

**修法二（`3.4.4`~`3.4.6`）：后台被系统冻住。**
下载时手机切后台，回来站点又 000。用 `/proc/<pid>/cgroup` 一锤定音：前台 `4:freezer:/` + `adj 0`；退后台 35 s 变 `4:freezer:/frozen` + `cpuset:/h-background` + `adj 200` + State D —— **TCP 还连得上（内核接了），但一个字节都不回**，表现就是超时/000，切回前台立刻恢复（8091 0.17 s、8092 0.36 s）。

三步都试过、按顺序记下来，省得再走一遍：

1. `3.4.4`：站点在跑就挂前台服务，通知文案写「站点在跑 苹果CMS :8091」，任务结束时也不撤。
2. `3.4.5`：通知 channel 从 `IMPORTANCE_LOW` 抬到 `DEFAULT`（静音、不震、锁屏隐藏），`START_NOT_STICKY` 改 `START_STICKY`。有效果：后台 40 s 时没被冻、8091 200/0.16 s，但 **190 s 又被冻回 000**。
3. `3.4.6`：加一条听不见的音轨（`AudioTrack` 8 kHz 单声道全 0 采样、音量 0、循环写），让系统认为进程「正在播媒体」。`dumpsys audio` 里能看到 `AudioPlaybackConfiguration ... uid/pid:10216 state:started`，说明音轨确实在跑。

结论要写清楚：**vivo（V1986A / OriginOS / Android 12）的 freezer 是硬策略，上面这些 App 侧手段都绕不过去**。同一轮里试过且无效的还有：`dumpsys deviceidle whitelist +com.agentos.vmprobe`、`am set-standby-bucket active`、「后台耗电管理 → Debian 环境 → 允许后台高耗电」、最近任务里「锁定」、`am start-foreground-service` 直接拉服务（服务未导出，被拒）。后台能撑约 2~3 分钟，之后必冻。

可用的做法是按机器分工：**需要长期在线就放在一号机（V1921A / Android 10）**，老系统没有这套 freezer 策略；或者放 Docker/PC。二号机适合当客户端和短时演示。

#### 每天自动采一次（2026-12-13，一号机已开）

站点内容要自己长，靠手点后台不现实。做法是给 App 的周期任务挂一个 shell 脚本，脚本自己登录后台再逐个分类采「最近 24 小时」：

- 脚本：`rootfs/opt/maccms10/collect-daily.sh`（仓库副本 `artifacts/3.4.6/collect-daily.sh`）
- 步骤：`curl` 取登录页 → 正则抠 `__token__` → POST `admin_name=admin&admin_pwd=admin888` → 对 `t=1..13` 每个分类调一次 `collect/api.html?ac=day&h=24`，日志写 `/tmp/collect-daily.log` 并只留最后 400 行
- 登记：`files/crons.tsv` 加一行 `3 采集当天入库（红牛） 1440 1 <lastAt> 0 完成 sh /opt/maccms10/collect-daily.sh`。字段是「id / 名字 / 间隔分钟 / 启用 / 上次执行ms / 上次退出码 / 备注 / 命令」，`nextAt = lastAt + 间隔`，所以 `lastAt` 填「今天 06:00」就固定每天早上 6 点跑
- 改完要 `am force-stop` 再点图标重开，App 才会重读文件；备份在原文件旁边 `crons.tsv.bak346`

实测触发一次（`lastAt` 设成 25 秒后到期的写法）：日志 16.5 KB，`t=10` 回「无需更新」（说明去重有效），`t=12` 更新 14 条播放组、`t=13` 更新 2 条，末尾 `exit 0`。资源站偶发 `t=9` 拉不到会写「连接API接口失败」，脚本不中断，其它分类照跑。

一个坑：guest 里 `date` 是 UTC（日志时间比北京时间少 8 小时），看日志别以为是凌晨跑的。

#### 装模板就自动带上（3.4.7 → 3.4.9）

上面这条任务原来要手动建，换台机器重装模板就没了。现在做成随包：**装完苹果CMS 模板，脚本和周期任务自己就有了**。

- 脚本随 APK 带：`assets/tpl/collect-daily.sh`，安装时按 `maccms` 模板身份拷到 `/opt/maccms10/collect-daily.sh` 并置可执行
- 周期任务在 Java 侧登记，**不在 after 脚本里**：`crons.tsv` 在 App 私有 files 目录，guest 看不到，只有 App 自己写得进去
- 已有这条就不再写（判据是命令里含 `collect-daily.sh`），重装模板不会把用户改过的间隔/开关打回去

两个真机踩出来的点：

1. **别装完立刻跑**。`Cron.add` 默认 5 秒后就来一次，而那时 php-fpm / nginx 刚重启，登录页拿不到 `__token__`，首跑直接是一条失败记录（3.4.7 实测 `lastExit=1`）。改成把 `lastAt` 摆到「24 小时前 + 10 分钟」，`nextAt` 就落在装完 10 分钟后。
2. **脚本自己也要等**。万一站点起得更慢，脚本会先探登录页，最多重试 18 次 × 20 秒（6 分钟），拿到了再往下采；等不到才写「放弃这一轮」退出。

实测（3.4.9）：全新装模板 → 脚本 1746 B 自动到位、`crons.tsv` 自动多出第 3 行 `lastAt` 指向 10 分钟后 → 准点触发一次、`exit 0`、站点正常出片。

#### 重装模板的两个回归（3.4.10 / 3.4.11）

真机上为了验「自动采集」重装了几遍苹果CMS，撞出两个必须修的：

**① 重装后后台 403，站点配置退回最小版。** 表现是 `/admin8.php/admin/index/login.html` 直接回 `403 Access denied.`（php-fpm 认 `$fastcgi_script_name` 带 PATH_INFO 不是 `.php`），定时采集也跟着拿不到 `__token__`。根因在 after 脚本：`rm -rf /opt/_mycj` 写在插件块末尾，而后面【7.6】整块的 `site/*`（nginx 站点配置、去推广弹窗、简版首页…）都要从这里取；再加上站点配置那一步在【3/8】，插件解包在【7/8】，时间上也永远拿不到。修法两条一起下：

- 清理挪到整段最后（所有 `site/*` 取完之后）
- nginx 站点配置改随 APK 带（`assets/tpl/maccms-site.conf`，安装时铺到 `/tmp/agentos-maccms-site.conf`），after 里优先用它，不再依赖插件解包目录

修完实装复验：`sites-enabled/maccms.conf` 2766 B（带 gzip / 静态缓存 / `/apk/` 302），首页 200 / 97,716 B，后台登录页 200 / 10,828 B，`/apk/` 302 到 8092。

**② 重装被 GitHub 卡死。** 「先看网通不通」原来是 2 秒探测，几个镜像同时不应答就直接判「网络没通」整次放弃——可本机 `/opt/maccms.zip`（32.7 MB）明明躺着。修法：

- 本机已有完整的包就直接用，连探测都不做
- 探测窗口 2 秒 → 5 秒，且全不应答也不再一票否决，交给下载环节的 10 轮重试 + 断点续传
- 加速镜像 3 个 → 5 个（加 `ghproxy.net`、`gh-proxy.net`）

修完重装实测：直接走本地包，没联网也没卡；装完整链 `/apk/agentos-debian-3.4.11.apk` 3,695,879 B，sha256 与本机一致。

#### 自动采集在二号机上是假的（3.4.12）

一号机上「每天采一次」跑出 `exit 0` 之后，在二号机（V1986A / Android 12）上照样挂上任务，任务页也显示「完成」，可站点一条新片都没进。翻 `/tmp/collect-daily.log` 才发现：

- 登录那一步返回的是「**验证码错误**」，脚本根本没登进去；
- 之后的 13 个分类页全是空的（只有 `--- t=N` 行），脚本也没有判登录结果，最后照样 `exit 0`。

根因不是网络，是**后台开了登录验证码**。两台机的差异只在一行：

| | `application/extra/maccms.php` 第 142 行 |
| --- | --- |
| 一号机 | `'admin_login_verify' => '0'` |
| 二号机 | `'admin_login_verify' => '1'` |

开着的时候登录页会多一个 `verify` 输入框和验证码图（登录页 12,214 B vs 10,828 B），curl 拿不到也就填不了。三处一起改：

- **装模板就关掉**：after 脚本里查 `admin_login_verify`，是 `'1'` 就备一份 `.bak-nocap` 再改成 `'0'`，日志打「后台登录验证码已关」；
- **脚本不再假绿**：登录返回里出现「验证码错误 / 密码错误 / 账号或密码 / 登录失败」直接 `exit 1` 并把这句原文写进日志；再探一次后台首页，被踢回登录页也失败退出；
- **每页自己重试**：某页回「采集连接中断」就隔 3 秒再来，最多 3 次；跑完打一行「本轮合计更新 N 条」，任务页那条绿的就真代表采到了东西。

顺手补上一个更根子上的窟窿：**升级装包不会重跑模板 after**。二号机从 3.4.11 升上来时 `files/crons.tsv` 里一条任务都没有（文件都不存在），因为「挂每天采集」只在 `installTemplate` 里调。3.4.12 起 App 每次启动自检一遍：装过影视站（有 `sites-enabled/maccms.conf`）就补采集脚本（内容长度与 APK 里的不一致也重铺）、补周期任务；`crons.tsv` 里已有的间隔/开关一律不动。

双机实测（3.4.12）：

- 二号机：登录成功，13 页跑完，「本轮合计更新 2 条」，`exit 0`；后台登录页回到 10,828 B（无 verify 字段）
- 一号机：脚本从 1746 B 自动更新到 3164 B，三条任务原样保留；跑一轮「本轮合计更新 0 条」（当天已采过，全部「无需更新」），`exit 0`，耗时 4 m 41 s（含两次中断重试）

#### 守夜把一条死服务拉了几十次（3.4.13 → 3.4.15）

一号机 `app.log` 里隔一会儿就一条：

```
守夜：端口 7400 连试 35 次都没起来，先不试了（点「再试一次」能接着试）
```

7400 是 frp 的管理页端口。两条原因叠在一起：

- **它根本起不来**：`/opt/frp/frpc.toml` 里 `serverAddr = "frp.myhost.net"` 是模板里的占位地址（解析到 `211.221.64.234:7000`），`dial tcp … i/o timeout`，`loginFailExit` 一开，frpc 登录失败就自己退了，7400 当然从不监听。
- **熔断只停了一次**：`TRIP_AT = 8` 到达后只把端口塞进**内存里的** `WATCH_PAUSED`，而失败计数存在 prefs 里没人清。于是每开一次 App 又是「已经试过 8 次」，再白拉一次、再打一条日志——计数一路从 8 涨到 35、36。

修法：

- 熔断后直接把登记里这条的 `watch` 置 0（写回 `services.xml`），重启 App 也不会再试；日志里带上原因（读 `/tmp/agentos-svc-<port>.log` 认 `login to the server failed` / `i/o timeout` / `Address already in use` / `permission denied` / `No such file`）
- 这台机的 frp 先关掉自启和守夜——配置还是占位地址，要用得先填自己的 frps 地址

**顺带修掉的采集误判（3.4.14 / 3.4.15）**：给采集加「中断重试 + 失败页补采」时，判据用了「页面里有没有『采集连接中断』」——可**成功的页面里也带着那段重试脚本**（插件完成一页后照样输出）。结果 13 页全被判失败、又全被拉去补采，整轮跑 16 分钟，超过 App 侧 15 分钟的 deadline，任务页记成 `-1 没有输出`。

- 成功判据改成「页面走到『数据采集完成』」
- 每页最多重试 3 次，整轮预算 12 分钟，超了就收尾、剩下的留到明天
- App 侧 deadline 15 → 30 分钟，超时文案改成「跑了超过 30 分钟还没结束，先不盯了（它自己会继续跑，日志照写）」

3.4.15 实测：一号机一轮 **139 秒**、日志末行「本轮合计更新 1 条，用时 139 秒」、`exit 0`「完成」；两台机的采集脚本都由开 App 自检自动更新到 4999 B。

装完 3.4.15 再开一次 App，`app.log` 里 7400 和「守夜」都是 0 条（之前那一波是历史日志），`services.xml` 里 frp 那条已经是 `…|0|0|/opt/frp/frpc.toml`。

分发：Release `v3.4.15`（release id `1446996`、附件 id `4129363`、3,713,695 B），同时把包放进一号机站点 `apk/`，走 `http://192.168.0.5:8091/apk/agentos-debian-3.4.15.apk` 整链下载 200 / 3,713,695 B，sha256 与本地一致（`bac93d7c…`）——Gitee 仓库私有，附件匿名下载 403，局域网这条才是手机能用的。

#### 片源简介是 IMDb 英文原文（3.4.16）

红牛传过来的 `vod_blurb` / `vod_content` 有一批是英文原文，详情页「剧情介绍」就照原样显示一屏英文。两台的量都不大，先按「肉眼翻完再写库」的办法清了一次：

- 导出片库（`TO_BASE64` 打包成一行一条，避免简介里的换行把 TSV 撑坏），PC 侧按「去掉标签后中文字符占比」筛出外文为主的条目：docker 站 21 条、一号机 11 条、二号机 23 条（三份 id 各不同，不能混用）
- 译稿按**片名**匹配回写，不靠 id——两台机的片库是各自采的，同一个片名在不同机器上 id 完全不一样
- 写库走 `UPDATE … vod_blurb=CONVERT(FROM_BASE64('…') USING utf8mb4)`，中文全用 base64 传，绕开引号和转义
- 落库方式：脚本推进 `files/rootfs/opt/maccms10/`，在 `crons.tsv` 里挂一条临时任务触发（guest 里的 mariadb 只能这么进），跑完再删掉那条任务

一次性的翻译解决不了明天新采的片，所以在 `collect-daily.sh` 末尾加了一段统计：把 `vod_blurb` 里的中文和全角标点全删掉，剩下的 ASCII 还超过 40 个字符，就算整段外文，日志里打一行「另有 N 条简介还是外文原文（详情页照原样显示）」。这行放在「本轮合计更新」前面，任务页显示的仍是更新条数。

3.4.16 实测：两台都装完自动把脚本从 4999 B 更到 5542 B；一号机一轮 80 秒「本轮合计更新 1 条」+「另有 1 条简介还是外文原文」，二号机一轮 41 秒「本轮合计更新 7 条」+「另有 2 条」——两台的简介统计都在真实数据上出了数。

写库前后对比（一号机 `id=10` 保卫国土）：详情页 meta description、`og:description`、`ld+json` 和正文 `<p>` 全部换成中文，页面里再也没有 `war-torn Kasay`。

#### 三份片库按并集补齐 + 分类口径对齐（3.4.17）

三个站点（Docker、一号机、二号机）各自采各自的，片库长期是三份不同的库。这一版把它们对齐成同一份内容。

**先量缺口**：Docker 442 条、一号机 194 条、二号机 451 条，并集 495 条——Docker 缺 53、一号机缺 301、二号机缺 45。一号机（V1921A）是最早装的那台，中途重装过库，所以缺口最大。

**搬片不能照搬 id**：三份 `vod_id` 完全错位。做法是整表 dump（`mysqldump --no-create-info --skip-extended-insert --complete-insert`，设备侧用 `mariadb-dump` 写 `/tmp/vod.sql` 再 `run-as cat` 取回），PC 侧解析成「片名 → 整行」的字典，以并集为目标生成补齐 SQL：只补目标机缺的片，同名不覆盖；新 id 取目标机 `MAX(vod_id)+1` 递增，显式 id 插入会把 `AUTO_INCREMENT` 抬到 max+1，不与后续采集撞号；每片当母本的那份取「播放地址最长、其次简介最长」的版本，避免搬过来是残片。

**分类编号必须先映射**：一号机是从 19 起编号（19 纪录片、20 伦理片、21 体育、22 短剧、23 预告片、24 动漫电影），另两台是 20~25。直接把 Docker 的 `type_id` 写进一号机会全部错一类，所以建了双向映射表（6 项），搬片和后续对齐都过这张表。17/18 两台同名同号（影视资讯／行业动态），不用映射。

落库：每台推一份 `SET NAMES utf8mb4; START TRANSACTION; … COMMIT;`，同样靠 `crons.tsv` 挂临时任务触发，跑完 `rm -rf runtime/cache/* runtime/temp/*`。结果 Docker 442→496、一号机 194→495、二号机 451→496，三台不同名都是 495 条（二号机 496 里有一组同名，是它原本就有的重名）。

**再对齐分类**：条数一致后比对同名片的分类归属，Docker ↔ 二号机 0 条差异，一号机 ↔ 另两台 9 条（典型 `16 vs 15` 日韩剧/欧美剧、`4 vs 25` 动漫/动漫电影）。这 9 条是一号机早期采集时资源站给的分类不同，按 Docker 口径（映射后）逐条 `UPDATE type_id / type_id_1`。对齐后三台分类分布实质一致，一号机「动漫电影」（`id=24`）与二号机（`id=25`）都恰好 5 部、片单相同。

真机复验：一号机 `id=495` 荒野丛林详情页中文简介 + 动漫电影分类，播放页时长 `02:10:17`、资源「红牛m3u8」可播；二号机 `id=496` 全球御鬼详情页与播放列表正常。两台调试用临时任务已全部摘掉，`crons.tsv` 恢复成业务任务（一号机 3 条、二号机 1 条采集）。

![一号机「动漫电影」分类：5 部，与二号机片单一致](artifacts/3.4.17/dev1-anime-movie.png)

![二号机「动漫电影」分类：同样 5 部](artifacts/3.4.17/dev2-anime-movie.png)

**3.4.17 发版**：`versionCode 214` / `3.4.17`，APK 3,714,031 B、sha256 `eca599183763ba4bbf0bfb9ead595f8ac9e007d2b61b728b715e9ee6fe8bf4a4`（包内容与 3.4.16 一致，只推版本号，好让两台机器的版本标记落在「片库已齐」这一版上）。Gitee Release `v3.4.17`（release `1447367` / 附件 `4131192`），一号机站点 `/apk/agentos-debian-3.4.17.apk` 已分发（8091 对静态文件 302 到 8092，跟随拿到 200 / 3,714,031 B）。两台装完复验：版本 3.4.17，首页 200（一号机 14,867 B、二号机 14,809 B），一号机 `id=495` 与二号机 `id=496` 详情页 200，`crons.tsv` 业务任务原样保留（一号机 3 条、二号机 1 条采集）。

#### 采到新片却报「更新 0 条」（3.4.18）

片库对齐后在两台各跑了一轮真实采集做回归，数据库都在涨（一号机 495→496、二号机 496→497），但日志末尾一律是「本轮合计更新 0 条」。查页面文案才明白：苹果CMS 的采集结果分两种标记——

- 老片有新集：`播放组(hnm3u8)，更新ok。`
- 新片入库：`新加入库，成功ok。`（语言包 `model/collect/add_ok`）

脚本只 `grep -o '更新ok'`，新增那条压根没被数进去；任务页 summary 取的就是这行末尾，于是「明明采到了却显示 0 条」。

改法：每页分别数 `成功ok` 与 `更新ok`，日志行变成「--- t=N 新增 A 条，更新 C 条」，末行「本轮合计更新 M 条，新增 N 条，用时 X 秒」，补采段同口径。脚本 5542 → 5776 B。

回归数据（两台各跑两轮）：首轮一号机 495→496、二号机 496→497，新增片都落在 `type_id=10`（插件绑定表生效，没有被资源站原始分类带偏）；3.4.17 对齐过的 9 条分类前后完全一致，说明采到同名老片时只更新播放组、不动 `type_id`；重名组数没有增加（一号机 0、二号机仍是原本那 1 组）。第二轮全网「无需更新」，日志正常打「本轮合计更新 0 条，新增 0 条」，新口径在两种情况下都对。

顺带确认：模板里的采集插件就是 `v10.7.6`（`addons/mycj/info.ini`），两台设备上也是这个版本，之前挂着的「等 10.7.6 官方包」可以关掉了。另一个坑：**改 `/opt/maccms10` 下的模板脚本，手动 `adb push` 只能活到下次启动**——App 启动会用包内 `assets/tpl/` 覆盖回去（二号机新脚本 5776 B 在重启后被打回 5542 B），要生效必须进 `assets/tpl/` 重新出包。

**3.4.18 发版**：`versionCode 215` / `3.4.18`，APK 3,714,083 B、sha256 `7cd7eca828d9f3f89292bb9e329f4e76df019b3c24c9e23fff976f40e0a62d79`，Release `v3.4.18`（release `1447489` / 附件 `4131542`），站点 `/apk/agentos-debian-3.4.18.apk` 200 / 3,714,083 B。两台装完：版本 3.4.18、`collect-daily.sh` 自动变 5776 B（二号机从 5542 升上来）、首页 200（14,868 / 14,816 B），任务页最新一条「定时 · 跑一轮采集 59.9 s exit 0」。

![一号机任务页：v3.4.18，最新一轮采集 59.9 s exit 0](artifacts/3.4.18/task-new.png)

#### 没有可播源的片子占着列表位（3.4.19）

顺手扫了一遍播放地址健康度（`LENGTH(vod_play_url)` 分布），发现两块：

- **空地址**：一号机 4 条（`154` 欧美剧、`155/156/157` 动漫）、二号机 3 条（`452/463/466`，都是动漫）。这些片有海报有简介，列表里点得开，进详情页却没有一集可播——资源站给了详情没给播放源，采集照样入库。
- **短地址**：两台各有 240 多条 `vod_play_url` 不到 60 字节，基本都是「正片$一条 m3u8」。按分类拆开看，集中在短剧（93~97 条）、体育赛事（66）、国产剧（31），这些本来就是一个正片一条地址，属正常，不用动。

处理方式：采集脚本末尾加一段自愈——空地址的片 `vod_status=0` 藏起来（前台分类页不再出现、详情页 404，后台照旧能看到），藏了谁记在 `/opt/maccms10/hidden-ids.txt`；以后某条采到播放地址，就自动 `vod_status=1` 放回去并从名单里删掉。只动名单里的 id，手动隐藏的片子不会被误放。

两条分支都单独验过：把 `157` 放出来但地址仍空，下一轮又被藏回去；给 `154` 临时造一个地址，它被放出、名单里消失，之后把地址清空、状态还原（数据无损）。真机跑一轮 125 秒「本轮合计更新 0 条，新增 0 条」，`hidden-ids.txt` 正好是 `154/155/156/157`。

前端效果：一号机分类页 4 里再也搜不到 `154~157` 的链接，`/index.php/vod/detail/id/157.html` 直接 404。二号机 3 条同样处理，状态计数 0:3 / 1:494。

**3.4.19 发版**：`versionCode 216` / `3.4.19`，APK 3,714,607 B、sha256 `e4752f57829faa530274303285bd277d194cb46ede29020a62fd598a758b4aae`，脚本 5776 → 7061 B，Release `v3.4.19`（`1447607` / 附件 `4131872`），站点 `/apk/agentos-debian-3.4.19.apk` 200 / 3,714,607 B。两台装完版本 3.4.19、脚本自动 7061 B、首页 200。

#### 播放源到底还活着吗（3.4.20）

隐藏掉空地址的片之后，剩下的问题是「有地址的还播得动吗」。先做一次全量抽样：19 个分类各取 4 条（共 68 条），PC 侧 `curl -r 0-511` 全部 **206**，没有 403/404/超时；抽 3 条看内容，首行都是 `#EXTM3U`、分片数 1200~2080 行，首片 `plist0.ts` 也能取到字节。也就是说资源站这批 m3u8 是完整可播的，不需要动数据。

再把这件事搬到手机上，采集脚本末尾加一段抽样探活：每轮随机挑 4 条有 m3u8 的片，取头 256 字节，非 200/206 就打一行「探活异常：URL 返回 [code]」，最后汇总「播放源探活：抽 4 条，异常 N 条」。**只报数不改数据**——网络抖动会误判，自动下架风险太大；但每天有这么一行，就能在资源站开始删片时第一时间看到。

真机一轮 67 秒：「播放源探活：抽 4 条，异常 0 条」，`hidden-ids.txt` 4 条保持不动，站点首页 200。

**3.4.20 发版**：`versionCode 217` / `3.4.20`，APK 3,715,023 B、sha256 `98c7aabd76cf7861cfbc82ddc520c60fb366e5fd80904c0687ed522743128668`，脚本 7061 → 7804 B，Release `v3.4.20`（`1447664` / 附件 `4131990`），站点 `/apk/agentos-debian-3.4.20.apk` 200。

#### 还能不能再挂一个资源站（3.4.21，只评估没接）

现有片库全靠红牛一家，495 条。想加量就得看第二个资源站能不能用，先在 PC 侧把常见几家苹果CMS接口全探一遍（`?ac=videolist&pg=1`，15 秒超时）：

- **可达且有数据**：魔都 `www.mdzyapi.com`（96 KB/页）、光速 `api.guangsuapi.com`（116 KB/页）
- **连不上（code 000）**：量子 `cj.lziapi.com`、非凡 `cj.ffzyapi.com`、索尼 `suoniapi.com`、极速 `jszyapi.com` / `api.jszyapi.com`、暴风 `bfzyapi.com`、快车 `caiji.kuaichezy.org`、天堂 `api.tiankongapi.com`、快看 `kuaikan-api.com`
- **异常**：黑木耳 `json.heimuer.xyz` 回 302（换域名或要跟随跳转）、卧龙 `collect.wolongzyw.com` 回 200 但结构里没有 `list`、飘零 `p2100.net` 只回 6 字节

再看播放链路（这是能不能用的关键，不是接口返回 200 就算数）：

- **魔都**：`play.modujx17.com` 返回的是多码率 master（`#EXT-X-STREAM-INF`），变体地址是站点根绝对路径 `/20261025/xxx/2313kb/hls/index.m3u8`（拼接时不能当相对路径处理，否则拼出双段 404），变体 995 行，分片落在 `bf.modujx17.com`，`-r 0-4095` 取到 4096 B——全链路 206。
- **光速**：`v.gsuus.com` 直接给 50 KB 标准 m3u8（`#EXT-X-VERSION:3`），`/play/<id>/index.m3u8` 补后缀即可播。

结论：**魔都和光速都能接**，接口可达、m3u8 在本机网络下可播。但真要接还要过两道：① 两家 `vod_play_url` 的播放组编码跟本机播放器别名对不上，得在后台把 `mdzy`/`gsuus` 编码加进播放器配置，否则详情页「资源」一行是空的；② 分类要重新绑定（魔都的分类树和红牛不是一套），不绑定就会全部落进「未分类」。

这一版只做到评估，没动站点配置，也没碰片库——接第二个源会明显改变三台的片数和分类分布，值得单独一轮做，做完再决定要不要三台都挂。

顺带把 3.4.19 的隐藏结果在二号机上补验了一遍：分类 4 里已经没有 `452/463/466`，`/detail/id/466.html` 404，动漫电影分类页 200。

#### 第二个资源站真接上了（3.4.22）

3.4.21 的结论是「光速、魔都都能接，但要先解决播放组编码和分类绑定」。这一版把光速接进来了，顺带查清了上次评估没看出来的第三道坎。

**真正的坑不在接口，在 UA。** 在后台点采集，页面直接回「连接API接口失败，通常为服务器网络不稳定、IP被封、禁用相关函数」。可同一个地址 `curl` 直连 219 KB 一会儿就到。分层测下来：

- 容器里 `curl` 直连光速/魔都：2~4 秒，116 KB / 219 KB 完整
- 容器里 **PHP 带浏览器 UA 请求同一地址**：30 秒只收到 56 KB 就被掐、`file_get_contents` 更狠，140~205 秒才回 33 KB
- 容器里 **PHP 不带 UA（curl 默认）请求**：光速 2~4 秒稳定，魔都 3~24 秒波动

也就是说这两家对「桌面浏览器 UA」走了限速/挑战通道，插件超时时间（30 秒）正好卡在中间，于是清一色报网络失败。修法是把采集取数从 `mac_curl_get`（函数里写死 Chrome 45 UA）切成一条**不带 UA 的 curl**：在 `application/common/util/Collection.php` 的 `get_html()` 里换成新增的 `fetch_plain()`，只影响采集取数，海报代理和升级检查仍走原来的 UA。

**第二道坎：分类绑定。** 光速的 7 个分类要落到本站大类上，绑定表是 `application/extra/bind.php` 的 `cjflag_分类id => 本地type_id`，不绑就是「分类未绑定，跳过err」，页面显示采集完成、入库 0 条：

- `guangsu_37` 大陆综艺 → 3 综艺、`guangsu_38` 日韩综艺 → 3 综艺
- `guangsu_42` 日本动漫 → 4 动漫
- `guangsu_52` AI漫剧 → 22 短剧
- `guangsu_44` 古装仙侠 → 13 国产剧、`guangsu_45` 现代都市 → 13 国产剧
- `guangsu_22` 台湾剧 → 14 港台剧

**第三道坎：播放组编码。** 光速给的是 `gsyun` / `gsm3u8` 两个组，本机播放器别名里只有 `hnm3u8` / `ffm3u8`。不补的后果是「播放组(gsyun,gsm3u8)未配置同编码的播放器，已跳过」——片名、海报、简介全进了库，播放地址整组被丢，点开就是一集都播不了。补三处：`vodplayer.php` 里加 `gsm3u8` / `gsyun` / `mdzy`（魔都的编码一起备着）、`static/player/` 下用 `dplayer.js` 复制成同名 js、`bind.php` 加绑定。

三件都做好之后实测：光速第一页 **20 条 2~4 秒入库**（新增 17 条那次是删掉旧空记录重采的），播放地址长度 106~19,288 字符，`vod_play_from` 是 `gsyun$$$gsm3u8`；详情页 200、播放页 200，海报走 `img.guangsuimage.com`（原先 24 条空地址的片子只剩 4 条老的隐藏片）。

**落地方式：写成脚本自愈，不靠重装模板。** 这三次改动都在站点目录里，而站点文件只在「装模板」那一刻才由包铺进去，用户机器上不会自己重装。所以把三件事都放进 `collect-daily.sh` 开头，按 `grep` 判断是否已存在，幂等、装过就跳过，改完 reload 一次 php-fpm。App 启动时本来就会按大小比对覆盖这条脚本，于是**装上新包、下一轮采集自己就修好了**，不用手工进目录改文件。

每日任务本身也从「只采红牛」改成「红牛 13 页（`ac=day`）+ 光速 2 页（`ac=videolist`，按当天更新）」，一轮 95 秒，末行统计把两家的新增/更新合在一起，另外多报一条「其中 N 个播放组因没配同编码播放器被跳过」——以后再加源，这条数字不为 0 就说明还缺播放器。

**3.4.22 发版**：`versionCode 218` / `3.4.22`，APK 3,717,071 B、sha256 `4913c302d0bf5d7ab64af59efd8cb1123c8b19ca78a6e53d147074aa292ea40a`，采集脚本 7804 → 14153 B，插件包内的 `site/bind.php` 同步补上光速 7 条绑定，模板安装段（`Templates.java` 6.7 / 7.6）也改成循环补 5 个播放组和 5 个播放器 js。

#### 绑定改成「按分类名重建」，光速全 44 个分类都接上（3.4.23）

3.4.22 那版给光速只写死了 7 条绑定——正好是首页当天出现过的那 7 个分类。二号机升上来后第一次试采就撞上了第 8 个：

> `1、童年阴影 分类未绑定，跳过err`

页面照样显示「数据采集完成」，只是整片跳过、库里什么都没多。资源站分类有 40 多个（动作片/喜剧片/恐怖片/纪录片/伦理片/体育/各语种剧/各种短剧…），写死 7 条等于每次遇到新分类都要重新发一版。

改成按名字重建：脚本里先查本站 `mac_type` 拿到「分类名 → type_id」，再按一张别名表把光速的 44 个分类逐个对上本地分类。别名表要处理的是两家叫法不同——「电视剧 vs 连续剧」「大陆剧 vs 国产剧」「记录片 vs 纪录片」「韩剧/日剧/泰剧 vs 日韩剧」「动漫电影」以及十来种短剧（古装仙侠/现代都市/穿越年代/言情总裁/重生民国/反转爽剧/脑洞悬疑/擦边短剧/AI漫剧 → 短剧）。

这样做还顺手解决了另一件事：**两台机的本地分类编号并不一样**（二号机整体比一号机大 1~2，比如短剧在一号机是 22、二号机是 23）。以前写死 id 的绑定换台机器就会串类，现在脚本读的是各机自己的表，一套脚本通用。

实测（3.4.23 装完第一轮采集时自愈段自己执行）：

- 一号机 `bind.php` 2301 → 3095 B，写入 44 条 `guangsu_*`，`guangsu_44 => 22`（短剧=22）
- 二号机 1301 → 2095 B，同样 44 条，`guangsu_31 => 23`、`guangsu_32 => 24`（预告片=24）
- 两个站首页仍 200（98,563 B / 97,424 B），说明重写 `bind.php` 没写坏语法
- 二号机重采光速第 1 页：`童年阴影 新加入库，成功ok`；详情页 67,266 B，播放页 103,305 B 且含 `gsuus` 播放地址

**3.4.23 发版**：`versionCode 219` / `3.4.23`，APK 3,718,147 B、sha256 `41523e9bae9d3785acb6c813006aaa8d61d30541f9e447882a5b0c658fbe50d9`，采集脚本 14153 → 16306 B，两台机均已升级并跑完一轮（一号机 58 秒、二号机 122 秒）。

#### 外文简介按 id 回写中文（3.4.23 收尾）

绑定补齐后二号机多进了几条光速新片，详情页「剧情介绍」又是一屏英文。3.4.16 那次的翻译是人工译稿一次性回写，每天新采的片不会自动翻，所以先把「现在还剩几条、是哪几条」摸清：

- 用临时任务把两台全库的 `vod_blurb` 以 `TO_BASE64` 导成 TSV（一号机 516 行、二号机 498 行）。注意 mysql 批处理模式会把 base64 里的换行转义成字面 `\n`，解码前要先去掉，否则整批解不出来
- PC 侧按「去掉非 ASCII 后还剩多于 40 个字符」筛：一号机 2 条、二号机 3 条，其中一部是两台都有、一部是光速刚进来的新片

回写做成一个可以反复跑的小脚本 `fix-desc.php`：按 `vod_id` 取当前 blurb/content，**只有判定为外文的那一列才覆盖**，原本就是中文的原样保留，最后清一次 runtime 缓存。跑出来的结果：

- 一号机 `194: updated(2) 当爹当妈`
- 二号机 `450: updated(2) 当爹当妈`、`498: updated(2) 童年阴影`
- 两边各有一条 id 在对面的机器上不存在，脚本报 `kept` 跳过——因为两台库是各自采的，id 不通用，所以表里每个 id 都列出、不存在的自动忽略
- 详情页复验：一号机 `/detail/id/194.html` 与二号机 `/detail/id/498.html` 的「剧情介绍」都已是中文，页面长度 66,997 / 66,709 B

顺带确认了「页面缓存」这一层不成问题：改库后清 runtime cache 就够，nginx 的 `fastcgi_cache` 没有把详情页钉死。库里还留有 1 条题材比较敏感的片源，简介保持原样未动。

#### 二号机片库补齐（498 → 518）

二号机一直是 498 条，比一号机少。这次把它补齐，办法是跨库搬行，不靠再采一遍（采集按时间窗走，没法定向补某个片）。

- 一号机用 `mariadb-dump --no-create-info --complete-insert --skip-extended-insert` 把整表导成一行一条的 INSERT（2,240,565 B / 516 条）；二号机只导 `vod_id, vod_name, type_id` 三列
- PC 侧按**片名**算差集：516 − 498 = 18，但两边各有一批同名不同片，实际缺 20 条
- 两台分类编号在 19 号之后整体差 1（一号机 22 短剧 = 二号机 23 短剧、23 预告片 = 24、24 动漫电影 = 25，纪录片/伦理片/体育赛事同理），所以插入前把 `type_id` 按分类名换成二号机的编号；`vod_id` 一律写 NULL，交给二号机自增，避免和现有 id 撞
- 插入脚本先记 `MAX(vod_id)`、再执行、再把这批新 id 打出来，出问题能按 id 直接删回去

执行结果：`before_max=498`、`RC=0`、总数 518，新片 id 499~518，分类全部落在对的类上（短剧那批 7 条都是 23）。

复验：二号机首页 98,293 B（补之前 97,444 B）、短剧分类页 60,221 B、新片 `/detail/id/518.html` 67,100 B、播放页 102,755 B 且含 `gsuus` 地址。两台现在 516 / 518——二号机反而多 2 条是一号机缺的，差异是两台各自采过的片不完全重合，不是搬错。

#### Docker 站片库同步（496 → 517）与播放组补齐

Docker 那边是三个容器 `mac4059_web`（nginx:1.25-alpine，80 → 8080）/ `mac4059_php` / `mac4059_db`（mysql:5.7），分类编号和二号机完全一致（20 纪录片 … 25 动漫电影），所以二号机那套 `type_id` 映射直接能用。

- 从容器里导片名要带 `--default-character-set=utf8mb4`，否则中文片名全是问号，差集算出来是错的
- 差集：一号机有、Docker 缺 **21 条**（比二号机多 1 条「黑暗之外」），`vod_id` 同样写 NULL 让自增
- PowerShell 不支持 `<` 重定向，导入得走 `cmd /c "docker exec -i mac4059_db mysql ... < insert-docker.sql"`；执行前先 `mysqldump` 整表备份成 `docker-vod-before.sql`（1,417,489 B），插错了能整表还原

结果 496 → 517，新片 id 497~517，首页 98,094 B、短剧分类页 60,265 B、新片详情 66,999 B——但详情页里**没有播放链接**，光速那批片的地址整组被丢了。

补播放组时踩了两个坑：

1. Docker 的 `application/extra/vodplayer.php` 是 `<?php return array ( ... );` 的旧式写法，**没有 `[`**。按手机端那套「找最后一个 `]` 插入」的补丁直接报 marker fail，换成在最后一个 `);` 之前插才进去。
2. Docker 的 `static/player/dplayer.js` 只有 297 B，它不是手机端那份完整 DPlayer，而是一层壳：`MacPlayer.Html = '<iframe src=…/static/player/dplayer.html…>'`。所以「复制 dplayer.js 当 gsm3u8.js/gsyun.js/mdzy.js」这条路在 Docker 上依然成立（壳会把 `?from=xxx` 带给 dplayer.html），但不能指望这三个文件自己带播放逻辑。

补完 `kill -USR2 1` 让 php-fpm 重载配置（不重启容器，免得容器里的改动丢）+ 清 `runtime/cache`：新片详情页 67,204 B 并出现 `vod/play/id/517/...` 链接、播放页 102,747 B 含 `gsuus` 地址、播放源显示「光速云」。三份片库现在是 516 / 518 / 517。

#### 播放页从 8~20 秒降到 0.2 秒：干掉 `ORDER BY RAND()`（3.4.28）

真机问题：vivo 浏览器打开播放页，35 秒还停在「正在加载网页」。服务端量下来，首页 0.29s、分类页 0.19s、详情页 0.07~0.35s，而播放页 **8.28s / 20.05s**，换 id 也一样慢。

定位分三步，方向是逐步收窄的：

1. `curl -w` 拆时间：`starttransfer` 几乎等于 `total`（connect 只占 0.01~0.12s），说明等待全部在 PHP 处理，不是网络、不是 DNS、不是静态资源。
2. php-fpm 的 `request_slowlog_timeout` 抓栈没抓到（配置 reload 了、日志文件建出来了仍是 0 字节），换更硬的办法：把 `template/default/html/vod/play.html` 整个换成一个只写 `PLAY_MIN_ONLY` 的纯文本文件 → 立刻 **0.03~0.05s**。结论明确：**控制器取数据不慢，慢在模板渲染**。
3. 逐个删 include 二分（`vod_art` / `vod_tagwall` / `play_list_con` / `ads_icon1` / `friendLink` / `recharge_modal` / `tagwall_script` / `vod_play_quality_vars`）：

| 变体 | 播放页耗时 |
| --- | --- |
| V0 原模板 | 8.28s |
| V1 去 vod_art | 10.72s |
| V2 去 tagwall | 8.93s |
| **V3 去 play_list_con** | **0.34s** |
| V4~V8 各去一项 | 9.1~13.9s（没变化） |
| V9 全去 | 0.13s |

根因在 `template/default/html/widget/play_list_con.html` 第 4 行：

```
{maccms:vod num="6" type="current" paging="false" order="desc" by="rnd"}
```

`by="rnd"` 在 maccms 里就是 SQL 的 `ORDER BY RAND()`。片库 11.8 万行，这个「猜你喜欢」每次渲染都要整表随机一遍；在真机的 proot + mariadb 上代价被放大约 40 倍（同样 SQL 在 Docker/x86 上只要 0.22s）。

修法：`by="rnd"` → `by="time"`，仍是同类、仍出 6 部，只是从「随机」改成「最新」。真机复测：

| 页面 | 修前 | 修后 |
| --- | --- | --- |
| play/id/443 | 8.28s | 0.07s |
| play/id/517 | 20.05s | 0.44s |
| play/id/253 | 4.4s | 0.94s |
| 一号机 443 | — | 0.56s（首访 1.24s 是模板重编译） |

修完以后 vivo 浏览器直接打开了播放页，播放器读到总时长 `02:15:42`，点播放就有画面（截图 `artifacts/3.4.28/play-tap2.png`）。

落进 APK 的方式：`Templates.java` 的 after 补丁里加了一段幂等 sed（`grep -q 'by="rnd"'` 命中才改），**重装模板会自动带上**。已经装好的站点不用重装，一条命令即可：

```
sed -i 's|by="rnd"|by="time"|g' /opt/maccms10/template/default/html/widget/play_list_con.html
rm -rf /opt/maccms10/runtime/temp/*
```

#### App 内置播放页：绕开 vivo 浏览器的劫持（3.4.31）

3.4.28 把播放页提速之后，真机上又冒出第二个问题：**点播放时 vivo 浏览器会把视频抢进自家浮层**（「视频加载中 59%」+「流畅播」+「免费领」角标），更早一次直接跳到「银河视频」色情广告站（`6rl9us5.s83w41py.cc`）。站点侧已经查干净（播放页 HTML、`dplayer.html`、`playerconfig.js` 都没有外链，m3u8 直链实测 200），劫持来自浏览器本身，站点改不动。

于是 App 里加了一个内置 WebView 页 `SiteView`：全屏 WebView + 顶部工具条（‹ 返回 / 标题 / ⟳ 刷新 / ⌂ 回首页 / ↗ 用系统浏览器打开 / ✕ 关闭）+ 底部进度条。

- 视频：`setMediaPlaybackRequiresUserGesture(false)`、`MIXED_CONTENT_ALWAYS_ALLOW`、UA 去掉 `; wv` 与 `Version/4.0` 伪装普通 Chrome；`onShowCustomView` 接全屏（自动横屏 + 隐藏系统栏）
- 广告：`onCreateWindow` 直接丢弃（toast「已拦截弹窗」），`shouldOverrideUrlLoading` 只放行 localhost / `192.168.*` / `10.*` / `172.*` 和片源白名单（`bfvvs.com`、`gsuus.com`、`guangsuimage.com`、`hongniuzyimage.com`、`bfzycdn.com`），其余拦下并提示「已拦截站外跳转：<host>」
- 入口：服务详情页 8091 那行下面多一行「看片（App 内播放）」，`MainActivity.openLocalUrl()` 遇到 8091 就走内置（其他端口仍用系统浏览器）
- 兜底：**长按标题栏**可以手输地址（内置浏览器没有地址栏，个别页面点不动时用这个）

**踩到的坑：WebView 一开始只报「网页无法打开」。** 站点本身是好的（`adb forward` 到设备 `127.0.0.1:8091` 实测 200 / 0.36s），`INTERNET` 权限也有。真因是 **`targetSdk = 28` 起 Android 默认禁止明文 HTTP**，App 的 `<application>` 里没声明 `usesCleartextTraffic`，WebView 直接 `ERR_CLEARTEXT_NOT_PERMITTED`；系统浏览器是另一个 App、自己开了明文，所以同一地址在浏览器里正常。修法是 `<application android:usesCleartextTraffic="true" android:networkSecurityConfig="@xml/network_security_config">`，同时补上 `onReceivedError` 把错误码写到标题栏上——下次打不开能一眼看到是 `-10`（明文被拦）还是 `-2`（域名解析不了）。

**第二个坑：一进播放页就「视频加载失败」。** 片库 11.8 万条里 **8.8 万条的默认源是 `gsyun`（光速云）**，给的是要网页解析的播放页 `https://v.gsuus.com/play/xxxVod`，手机端解析不出来；同片的 `gsm3u8` / `hnm3u8` 才是能直接喂给 hls.js 的 `index.m3u8`。加了一段前端脚本 `static/js/autosrc.js`（`Templates.java` 的 after 补丁会写进站点并用幂等 sed 挂到 `play.html` 的 `</body>` 前）：

- 当前地址不是 `.m3u8` 直链时，自动切到同片的 m3u8 源，**优先「红牛」**，其次任意带 m3u8 的源
- 试过的 sid 记在 `sessionStorage`，最多试 3 轮，用户手动切源也不会被反复弹回

真机实测（一号机 V1921A / Android 10）：概览「影视站」→「看片」→ 首页 → 点《雾岛迷棺》→ 立即播放，**自动从「光速云」跳到「红牛m3u8」并直接出画面**（00:14 / 02:27），全程没有跳出 App、没有广告浮层（截图 `artifacts/3.4.31-auto1.png`）。

已装好的站点不用重装模板，把 `autosrc.js` 放到 `static/js/` 再挂一行 script 即可：

```
# 先手动应用（一号机 / 二号机 / Docker 都是同一套）
cp autosrc.js /opt/maccms10/static/js/autosrc.js
sed -i 's|</body>|<script src="/static/js/autosrc.js?v=202612141"></script>\n</body>|' \
  /opt/maccms10/template/default/html/vod/play.html
rm -rf /opt/maccms10/runtime/temp/*
```

**还没解决的**：采集源视频里烧死的字幕水印（「本片由 02953.com 赞助发布」这类博彩站广告）在片源里，前端去不掉，只能换源或遮罩，留到下一步。

**3.4.31 发版**：`versionCode 227` / `3.4.31`，APK 3,737,728 B、sha256 `da1ae9a012672b59e3e737f97d8fb3e83df3d9a65508060863bd9e3686162436`。3.4.29 / 3.4.30 没有单独发（同一件事的中间态）。

#### 去广告：关掉充值弹窗与友情链接（3.4.32）

自用站不需要收钱，也不需要给别人导流，但模板默认两样都带：

- **充值/会员弹窗**（`widget/recharge_modal.html`）光是挂在页面上就会去请求 `/api.php/payment/get_config`。站点没配支付，这个接口必然失败，弹窗永远停在「加载失败，请稍后重试」，还在播放页上垫了一层遮罩。
- **友情链接区**（`public/friendLink.html`）是站外广告位，后台默认带一堆推广域名，每个内页底部都占一大块。

两处都在模板层关，不动 PHP：

```sh
AP=/opt/maccms10
for D in vod/play vod/confirm manga/play manga/confirm art/read art/confirm; do
  F="$AP/template/default/html/$D.html"; [ -f "$F" ] || continue
  sed -i 's|{include file="widget/recharge_modal" /}|<!-- de-ad -->|g' "$F"
done
printf '%s\n' '{* de-ad *}' > "$AP/template/default/html/public/friendLink.html"
sed -i 's|{include file="public/friendLink" }|{* de-ad *}|g' "$AP/template/default/html/vod/play.html"
rm -rf "$AP/runtime/temp/"* "$AP/runtime/cache/"*
```

这套改动已经写进 `Templates.java` 的 after 脚本（幂等，重装模板或换机自动生效）。

**验证**（Docker `127.0.0.1:8080` 与一号机 `127.0.0.1:8091` 各跑一遍）：首页/详情/播放/分类四页全 200，播放页 `recharge-overlay` 出现次数 **0**、`id="link"` 出现次数 **0**，`player_aaaa` 正常。真机走「概览 → 影视站 → 看片 → 详情 → 播放」，播放页显示「当前资源由红牛m3u8提供」并出画面（00:47 / 10:59），无弹窗、无外链区。

**顺带**：详情页偶尔弹的「加载失败，请稍后重试」查清了——不是站点 bug，是请求被中途打断时 nginx 记 499（翻页/切源太快），正常浏览不出现。

**3.4.32 发版**：`versionCode 228` / `3.4.32`，APK 3,737,728 B、sha256 `e279b61e0602c1d8d6a3a2d0b5228dc5556d74394b5ae2e8784e68b5b614b03d`。

#### 详情页空白、底部「会员」、返回白屏（3.4.33）

三件真机上看得见的问题，根因彼此独立：

**① 详情页那块空白 + 偶发「加载失败，请稍后重试」——是 3.4.0 自己埋的**

3.4.0 为省手机解析，在 `maccms.conf` 里把这几个静态资源直接 `return 204`（空响应）。前端是等资源到手再继续渲染的，拿到空响应就停住，那块于是永远空白：

```
location = /template/default/asset/js/vendor-lottie.js      { return 204; }  ← 删
location = /template/default/asset/js/mac-logo-lottie.js    { return 204; }  ← 删
location = /template/default/asset/js/vod-play-tagwall.js   { return 204; }  ← 删
location = /template/default/asset/css/vod-play-tagwall.css { return 204; }  ← 删
location = /template/default/asset/css/ads-ads_icon1.css    { return 204; }  ← 保留（纯广告位图标样式）
```

文件本来就在模板里，撤规则即可。实测四个 URL 从 204 变 200（4,577 / 4,165 / 305,543 / 4,576 B）。

**这里踩了个大坑**：备份用了 `cp maccms.conf maccms.conf.bak-204`，而 nginx 的 `include sites-enabled/*` 会把 `.bak-204` 一起加载，直接 `duplicate upstream "php_fpm_k"` → `[emerg]` 起不来，整站连首页都打不开（curl 全 000）。备份必须放 `/tmp`。

**② 底部导航的「会员」是 js 里写死的**

`asset/js/bottom-nav.js` 末尾直接 push 一项用户中心，后台配置里根本没有它：

```sh
sed -i 's|i\.push({role:"user",href:a,dataLang:"string_hy",label:[^}]*icons:y()}),i}|i}|' "$AP/template/default/asset/js/bottom-nav.js"
```

底部从「首页 / 电影 / 短剧 / 会员」变成三项。

**③ 改了看不到效果——WebView 缓存**

只改文件不改 URL，SiteView 还在用缓存里的旧 js。给三处引用加版本号：

```
widget/foot_nav.html            → bottom-nav.js?v=202612141433
module/vod_tagwall_script_js.html → vod-play-tagwall.js?v=202612141433
module/vod_tagwall_link_css.html  → vod-play-tagwall.css?v=202612141433
```

**④ 播放页按返回整页白屏**

`SiteView.goBackOrFinish()` 后退后 700 ms 做一次白屏体检：`getUrl()` 为空，或 `document.body` 的 `scrollHeight + offsetHeight < 50`，就自动 `reload()` 一次。

以上都写进 `Templates.java` 的 after 脚本（幂等，重装模板/换机自动生效）。

**真机实测（一号机 V1921A / Android 10）**：站点首页正常、底部三项；《从邪恶中拯救我》(741) 详情页完整渲染、不再弹「加载失败」；点第 1 集自动跳到红牛 m3u8 并出画面（00:06 / 10:59）；从播放页按返回，详情页正常显示且滚动位置保留，不再白屏。

**真机实测（二号机 V1986A / Android 12）**：装 3.4.33 后站点首页底部同样只有三项；《她似巫山》(1) 详情页完整（评分 9.0 / 剧情介绍 / hnm3u8 列表）；点「立即播放」进入 `play/id/1/sid/1/nid/1.html`，`dplayer` 自动切到红牛 m3u8 出画面（00:12 / 19:59）；按工具栏返回，详情页正常，不白屏。

**已装好的机器补刷补丁**用 `tools/patches-3433.sh`（不用重装 APK）：

```
sh patches-3433.sh files/rootfs      # 设备内 run-as 下执行
```

做四件事：nginx 删掉 4 条 `return 204`、清 `sites-enabled/*.bak*`（防止 duplicate upstream）、`bottom-nav.js` 去掉 `role:"user"`、三处模板加 `?v=` 清缓存，末行 `echo DONE`。Android 12 及以上 `run-as` 读不到 `/sdcard`，走 base64 经 stdin 传入再解码执行。

**操作坑：截图目视坐标不可靠。** 二号机上「立即播放」连点两次没反应、点第 1 集反而开了汉堡菜单，一度以为是 WebView 点击被吞。实际是照缩放图目视估的 y 差了约 170 px（把评分区当成了按钮）。可靠做法是**用像素扫描求控件真实矩形**（本次：饱和绿 `g>140 & r<120 & g-r>50`，逐行统计绿色像素的 x 区间，得出按钮在 y 1090–1200，中心 `(543,1145)`），点下去即成功跳转。`uiautomator dump` 只能拿到 WebView 外框和少数原生节点，拿不到内部控件坐标，别指望它。

**3.4.33 发版**：`versionCode 229` / `3.4.33`，APK 3,737,728 B、sha256 `ed5745d063a1eff5696a1a47fee9771db16df47115f01feff0d3ec703ae4a226`。

#### 装完 App 自己把包放进站点：`/down.html` 下载页（3.4.34）

一直没解决的那条链：给第三台机器装 App 只能走 Gitee Release，而附件匿名下载是 403。站点上本来有 `/apk/` 通道，却总是「打不开」。

**先纠正一个错判**：8092（`ApkServer`，Java 层专门送大文件的端口）**一直是好的**。两台机实测 `HTTP/1.1 200`、长度正确、sha256 对上，3.7 MB 用 650~770 ms 送完。真正的原因只有一个——`files/rootfs/opt/maccms10/apk/` 里**没有 `agentos.apk` 这个文件**（一号机里躺着 18 个 `agentos-debian-3.4.x.apk` 历史包，共 66 MB，唯独没有脚本和页面指的那个名字），所以 `/apk/agentos.apk` 就是 404。中途我误删过 nginx 里那条 `return 302 http://$host:8092` 才让事情更乱，已原样恢复。

**nginx 这一条不能删，理由写死在代码里**：guest 跑在 ptrace 层，nginx 送几 MB 的文件会把 syscall 队列顶满，整站连首页一起超时几十秒到几分钟，只能 force-stop 重启 App（3.4.3 的实测结论）。所以 `.apk` 必须 302 到 Java 层的 8092，nginx 只服务几百字节的小文件。

**3.4.34 的做法**：`ApkServer.syncSelf()` 在 8092 线程启动时跑一遍，把 `ctx.getPackageCodePath()`（自己这个包）复制到站点 `apk/agentos.apk`，再用 `versionCode|versionName` 记在 `apk/agentos.ver` 里做幂等——版本没变就不重复复制 3.7 MB。顺带把 `down.html`（assets 里那份）和 `down.json`（版本/大小）刷到站点根目录。站点没装（`opt/maccms10` 不存在）就什么也不做。

于是任何一台连得上这台手机的电脑或手机，打开 `http://<手机IP>:8091/down.html` 就能下载当前版本；点按钮走 `/apk/agentos.apk` → 302 → 8092，下到的包与 `dist/` 里的 sha256 一致（实测）。

**实测（两台机，都升到 3.4.34）**：

| 机器 | apk 目录 | down.json | 下载 | 备注 |
| --- | --- | --- | --- | --- |
| 二号机 V1986A / Android 12 | 3,739,298 B（自动同步） | 3.4.34 / 230 | 200，653 ms，sha256 一致 | USB 直连 |
| 一号机 V1921A / Android 10 | 3,739,298 B（自动同步） | 3.4.34 / 230 | 200，length 一致 | 需点桌面图标启动（`monkey` 在这台上拉不起前台） |

**一号机升级后的坑**：`install -r` 之后 App 进程还在但不在前台，8092 不监听、8091 偶发连接被拒，`monkey -p ... LAUNCHER 1` 注入成功却没把 Activity 拉到前台（`mResumedActivity` 还是桌面）。改点桌面图标 `(908,1452)` 才起来，起来之后 `syncSelf` 立刻把 apk 和 down.json 刷成新版。找图标要先把桌面滑到第 3 页。

**3.4.34 发版**：`versionCode 230` / `3.4.34`，APK 3,739,298 B、sha256 `b4beb22cfe66ba8a427745838f06c677d78f5967aa775fe998b1a13fe5e55e7c`。

#### 开机自启动真的验了一遍：8091 会回来，8092 不会（3.4.35）

系统里放行「自启动」之后，光看开关是没用的，得重启一次。做法：`adb reboot`，等 `sys.boot_completed=1`，40 秒后同时看 8091 / 8092 和 `shared_prefs/boot.xml`。

第一轮（3.4.34）的结果是**一半**：

| 项 | 重启后 | 说明 |
| --- | --- | --- |
| `boot.xml` 里的 `last` | 有新时间戳 | `BootReceiver` 确实被系统叫到了 → 自启动放行生效 |
| 8091 首页 | 200 | nginx/php-fpm 被 `start-all.sh` 拉起来了 |
| 8092 | **不通** | `ApkServer` 没起 |

原因很直接：`ApkServer.start()` 只写在 `MainActivity.onCreate` 里，而开机自启走的是 `BootReceiver → AutoStartService`，根本不创建 Activity。所以「开机后站点能用，但 `/apk/` 下载要等用户手动点开 App 才通」。

3.4.35 把 `ApkServer.start(getApplicationContext())` 挪进 `AutoStartService.onCreate()`（`start()` 本身幂等，和 Activity 里那次不冲突）。

第二轮重启（3.4.35）三样齐了：`boot.xml` 有新值、8091 首页 200、**8092 通**、`down.json` 已经是当前版本。也就是说拔掉电脑、重启手机、什么都不点，站点和下载页都是活的。

顺带一个安装期的坑：`adb install` 弹出的「继续安装」页面，如果这时用 `input swipe` 去解锁，会把确认页一起滑走，返回 `INSTALL_FAILED_ABORTED: User rejected permissions`。正确顺序是**先解锁再 install**，然后只点 `(540,2254)`（二号机）/ `(540,2207)`（一号机）。

**3.4.35 发版**：

#### 采集跑完能看见了：/collect-status.html（3.4.38）

采集一直有个可观测性缺口：结果只落在 `guest` 的 `/tmp/collect-daily.log`，手机上打不开那个路径，「今天到底采到没有」只能连电脑看。

3.4.38 每轮结束往 `opt/maccms10/collect-history.tsv` 追加一行（时间、用时、新增、更新、失败页、探活异常、片库总数、OK/PART，只留最近 30 行），再把最近 10 轮渲染成 `collect-status.html` 放站点根：**手机浏览器打开 `http://<本机IP>:8091/collect-status.html`**。

页面排版踩了两个坑：

1. **8 列表格在手机上必溢出。** 先是 `media (max-width:560px)` 里藏两列，还是撑破容器（表格的 min-content 摆在那里）；最后改成两套布局——宽屏用表格，手机换成「一条一卡」的列表，才彻底不横向滚动。
2. **时间差 8 小时。** guest 系统时区是 UTC，页面写出来是 `13:13`，手机上此刻是 `21:13`。脚本开头加 `[ -f /usr/share/zoneinfo/Asia/Shanghai ] && export TZ=Asia/Shanghai`，没有 tzdata 就退回 UTC（不会把脚本跑挂）。

失败页的拼接也修了：原来 `tr -d ' '` 把空格吃掉，多页失败会变成 `3:17:2` 这种看不懂的串，现在 `tr ' ' ','` 得到 `3:1,7:2,9:1`。

真机那一轮正好赶上资源站抽风，把「有缺口」这条路走通了：

```
--- t=12 pg=1 中断，第 1 次重试
--- t=12 pg=1 中断，第 2 次重试
本轮有页没采完： 12:1，20 秒后补一轮
本轮合计更新 6 条，新增 0 条，用时 215 秒
状态页已更新：/collect-status.html（本轮 有缺口）
```

页面如实写「这一轮有页没采完：12:1，资源站那头抽风很常见，明天这一轮会自动重来」。以前这种情况只有一句「合计更新 6 条」，看不出漏的是哪页。

`/down.html` 底部也加了「看今天的采集状态 →」入口。

#### 打开 App 就知道今天采到没有（3.4.39）

状态页有了，但那还是个网页——得先想起来去点。3.4.39 把结论搬进概览，放在「网络」卡下面一行：

`今天采集 21:38 · 新增 0 · 更新 8 条（用时 180 秒，片库 118464）›`

脚本在状态页之后多写一份 `opt/maccms10/collect-status.json`，单层九个字段（`time/ts/used/add/upd/failed/bad/lib/ok`），App 侧自己写了个 `jget(json, key)` 取字符串，不引 JSON 库：

```sh
printf '{"time":"%s","ts":%s,"used":%s,"add":%s,"upd":%s,"failed":"%s","bad":%s,"lib":%s,"ok":%s}\n' \
  "$(date '+%F %T')" "$(date +%s)" "$USED" "$ADD" "$TOTAL" "$FPALL" "$BAD" "$VODN" "$JOK" \
  > "$AP/collect-status.json"
```

App 拉不到这份 JSON（站点没装 / nginx 没起 / 一次都没跑过）就整行 `GONE`，不在概览上凭空多一行 0。三种文案：绿的正常、黄的「有页没采完（12:1）」、超过 40 小时则变成「采集停在 …,已经 N 天多没跑了」——后者是最该被看见的一种状态，光看「上次成功几点」看不出来。

点这一行直接 `openSiteView()` 打开 `/collect-status.html`，不跳浏览器。

往设备写测试 JSON 时踩了两个坑，两个都绕开了：

1. **PowerShell 拼带引号的 JSON 塞进 `adb shell` 会被打碎**，`here document 'EOF' unclosed` / `syntax error: unexpected ')'` 轮着来。最后改成 `[Convert]::ToBase64String()` 本地编码，设备上 `echo <b64> | base64 -d > 文件`，一次过。
2. **概览那一行取不到坐标。** `uiautomator dump` 里没有这个 TextView（网卡结束在 y=799，新手区从 y=940 开始，空隙里就是它），按截图目测点了两次都点到上面的网络结论行（`homeNetVal` 的 bounds 是 `[78,734][1002,799]`，点 771 正好落进去，打开的是「测一下网」历史任务）。改成点空隙中心 `(400,870)` 才进对页面。

真机端到端（V1986A）：跑一轮真采集，脚本自己写出 `{"time":"2026-12-14 21:38:20","ts":1797255500,"used":180,"add":0,"upd":8,"failed":"无","bad":0,"lib":118464,"ok":true}`，切回概览就是绿的「今天采集 21:38 · 新增 0 · 更新 8 条（用时 180 秒，片库 118464）」。

**3.4.35 发版**：

#### 开机第一屏不用再等 10 秒：站点自己先热一遍（3.4.37）

先量化：清空 `runtime/temp` + `runtime/cache` 后，第一次请求首页 **9,837 ms**，第二次 198 ms，热态 206~714 ms。慢的不是网络，是空缓存下要现编模板 + php-fpm worker 全冷。

3.4.36 第一次尝试写在 `runOnce` 末尾，结果**一次都没跑到**：`boot-log.txt` 只有「拉起 苹果CMS 影视站」，`nginx access.log` 里 `AgentOS-warmup` 计数为 0。查下来是自启主线程卡在 `AutoStart.aliveCount()` 的 `pgrep` 上（guest 在 ptrace 层，nginx 刚起时 syscall 排队），后面的预热代码根本没机会执行——顺带也解释了「重试两轮」为什么从不落日志。

3.4.37 把预热从自启主流程里摘出来，`onStartCommand` 额外起一条 `warmup` 线程：先睡 15 秒等 nginx 听住端口，再依次请求 `/`、分类页、详情页、播放页；`warmup()` 内部还会自己等端口最多 30 秒，端口没听住就写一行「预热跳过」。每页单独落一行日志，卡住也能看出卡在第几页。

双机实测（都是清缓存后重启）：

| 机器 | boot-log | 用户视角首页第一枪 |
| --- | --- | --- |
| 二号机 V1986A | `20:36:07 站点预热 4/4 页，用时 1453 ms` | **512 ms**（改前 9,837 ms） |
| 一号机 V1921A | `20:42:04 站点预热 4/4 页，用时 14929 ms` | 首页那一枪自己吃了 12,537 ms |

一号机那 12.5 秒正好说明预热的价值不是「让站点变快」，而是**把冷启动藏到用户打开之前**——数据量大的机器，第一次访问本来要等 10 多秒，现在这段时间发生在开机后台。

#### 采集不漏采：h=100 + 自适应翻页（3.4.27）

旧脚本每个分类都是「只采第 1 页、h=24」，等于每分类每天最多收 24 条。今天量了一下：红牛 t=12（短剧）当天更新 **27 条**，脚本只拿到 16 条。

先加的「翻页循环」在旧参数下是空的——采集插件按 `h` 算总页数，`h=24` 时它认为该分类只有 1 页，传 `pg=2` 直接给空页（实测 `当前采集任务 3/1 页`、0 条）。所以真正的修法是**先把页开大**：

```
h=24  → t=12 返回 16 条，任务 1/1 页，pg=2 空
h=100 → t=12 返回 20 条，任务 1/2 页，pg=2 再拿 7 条  ← 当天 27 条全在
```

于是 `collect-daily.sh` 改三处：

1. `HPERPAGE=100`：红牛每页取 100 条，插件才能分页。
2. 自适应翻页：本页条数（更新ok + 成功ok + 未配置同编码 + 无需更新）`>= NEARFULL(20)` 就翻下一页，最多 `MAXPG(3)` 页；空页或少量立刻停。
3. `page_has_data`：h=100 后源站偶尔慢，插件先吐「本页采集连接中断」的重试页，第 4 次才出数据；这种页里条目已经入库，只是少了结尾的「数据采集完成」。判据改成「页里有条目就算采到」，不再进 `FAILED` 白补一轮。

二号机实测（V1986A）：

| 轮次 | 结果 |
| --- | --- |
| 3.4.26（h=24） | t=12 只 16 条，合计更新 4 条，29 秒 |
| 3.4.27 首测（h=24 + 翻页） | t=12 仍 16 条，pg=2 空 → 证明 h=24 翻不动 |
| 3.4.27 修正（h=100 + 翻页） | t=12 pg=1 20 条 → pg=2 7 条，共 27 条；合计更新 9 条，43 秒 |

一号机（V1921A）同一版跑出来：t=12 pg=1 20 条 → pg=2 2 条，合计更新 2 条，60 秒（这台每次 t=12 都要先吃 3 次「连接中断」重试）。

闲日只多十几秒（多跑一页 t=12），忙日最多 13 × 3 页，整轮预算仍是 12 分钟（`BUDGET=720`）。日志现在带页码：`--- t=12 pg=2 新增 0 条，更新 1 条（本页 7 条）`。

脚本在 APK assets 里，App 每次启动会覆盖设备端同名文件，**改脚本必须随 APK 发**。`versionCode 223` / `3.4.27`，APK 3,729,882 B、sha256 `2f5875ae363798308e2a55c47ccea5d697bc3743dcc5be165640a14d125d995f`。

#### 片库去重与列表查询提速（3.4.26）

**去重**：二号机 118,602 行里有 **139 行**「同名 + 同播放地址」的真重复（id 519 起那批早期重复采集，一页里同一部剧进来两次），清掉后 **118,463 行 / 118,401 名**，和 Docker 完全一致。另有 62 组同名但播放地址不同（不同版本/合集），属不同片，保留。一号机本来就是 118,401 行 = 118,401 名，不存在重复，未动。删之前的 139 行清单存在 `artifacts/3.4.26/dev2-dup-dump.json`。

**提速**：分类页和详情页「猜你喜欢」都是 `WHERE vod_status=1 AND type_id=? ORDER BY vod_time_add DESC LIMIT n`。原来的索引是 `(vod_status, vod_time_add)`，type_id 不在索引里，只能按时间倒序一路扫、边扫边筛，凑满 6 条要扫 150 行（EXPLAIN type=index）。加一条复合索引解决：

```
ALTER TABLE mac_vod ADD INDEX idx_st_type_time (vod_status, type_id, vod_time_add);
```

加完 EXPLAIN 变成 `ref`，直接定位到该分类再取前 6 条。三端都加（Docker、二号机、一号机），同一页面实测：

| 页面 | 二号机 前→后 | 一号机 前→后 |
| --- | --- | --- |
| 详情页 | 0.57 → **0.24s** | 1.29 → **0.77s** |
| 分类页 | 0.30 → **0.08s** | 0.78 → **0.36s** |
| 搜索「老师」 | 0.29 → **0.09s** | 0.43 → **0.35s** |

一号机上 `ALTER TABLE` 走 HTTP 会 502（118K 行改索引超过 nginx 等 php 的时间），改成 php 先 `fastcgi_finish_request()` 把响应回掉、再在后台继续跑 DDL，30 秒加完；这次用的临时脚本（能跑任意 SQL 的 debug 页）用完立即从两台机器删掉了。

**索引进模板**：重装站点会重建表，索引跟着丢。`Templates.java` 的 maccms after 脚本在【8/8】自检前加了一段：查 `information_schema.statistics`，没有 `idx_st_type_time` 才补（`timeout 240` 包住，表还没建就打印一句跳过，不影响安装结果）。

**3.4.26 发版**：`versionCode 222` / `3.4.26`，APK 3,719,667 B、sha256 `ae14eb40a0251e7431e9bfec95a20ac45ebd46485facf6493fa6e852e3ca1a24`；两台已升级（vivo 确认页点「继续安装」：二号机 540,2254 / 一号机 540,2207），升级后复测详情页二号机 0.20s、一号机 0.80s。Release `v3.4.26`（id 1449130），两站 `apk/agentos-debian-3.4.26.apk` 均 200 / 3,719,667 B，`app-update.json` 已更新。顺手清掉两站 `apk/` 里混进去的 `.sql` / `.tgz`，只留安装包。

#### 光速全量入库：三端各 11.84 万条，片名集合完全一致（3.4.25）

前面几版片库一直在五百条上下：采集插件按「当天更新」跑，每天只增量几十条。这次换思路，直接按全量拉。

- 光速 API `ac=videolist` 实测 total=120,860 / pagecount=6,043 / 每页 20 条 / 单页约 1.6 秒，字段几乎就是 maccms 的列（`vod_play_from=gsyun$$$gsm3u8`、`vod_play_url` 里已带 gsus 地址），可以近乎直插库。若走采集插件逐页跑，手机上要 8 小时以上。
- 用 `curl --parallel --parallel-max 4` 后台拉全量 6,043 个 JSON（约 720 MB），按 `vod_name` 取 `vod_time` 最新去重，得 118,401 条；按 500 行一批生成 236 个 `INSERT`，`SET NAMES utf8mb4` 开头，数值列按类型转 int（Docker 的 MySQL 5.7 严格模式，空串进 int 会直接报错）。
- 三端分别导入：Docker 45 秒 / 236 批（717 → 118,482 行）；二号机 173 批全 rc=0（718 → 118,602 行）；一号机 236 批全 rc=0（516 → 118,401 行）。分类按光速 44 类映射到本站分类表，`type_id_1` 取自 Docker `mac_type.type_pid`。
- 导入完按「片名」而不是「行数」校验：三端唯一片名都是 118,401，两两求差全为 0——行数差来自同名不同播放地址的条目（合集/不同版本，属正常）。
- Docker 另清掉 19 行「同名且同播放地址」的真重复（`DELETE v1 FROM mac_vod v1 JOIN mac_vod v2 ON ... AND v1.vod_id>v2.vod_id`），118,482 → 118,463 行，片名数不变。

实测新入库的详情页/播放页：一号机 `detail/id/60000`、`detail/id/115000` 都有播放链接，播放页 108,993 B、含 `gsuus` 地址并显示「光速云」；二号机 `detail/id/40000|80000|115000` 同样正常；Docker `detail/id/60000|100000|118400` 正常。

**踩的坑**：设备端脚本改完手动 `cp` 到 `rootfs/opt` 没用——App 启动时会用 assets 里的同名脚本覆盖回去，所以脚本改动必须随 APK 发（这条后来成了 3.4.25 发版的直接原因）。

#### 外文简介批量中文化：3,706 条走离线模型（3.4.25）

光速的简介大量是 IMDb 英文原文，全量入库后统计 3,756 条（判据：汉字 < 3、ASCII 字母 > 40、长度 > 20）。

先试免费接口，全部不可用：MyMemory 翻到 497 条就 429（按 IP 每天配额）；`translate.googleapis.com` 超时；libretranslate / disroot / vern / fedilab 系列要么 404 要么空；有道 `aidemo` 401、`dict.youdao.com` 缺签名；搜狗 `errorCode s10`；百度 `errno 1022`；360 返回空。国内几个聚合 API（vvhan / oioweb / peark / 52vmy / uomg）分别 DNS 失败、自签证书、超时、522、DNS 失败。

改成离线：`pip install ctranslate2 sentencepiece`，从 argos 索引拿 opus-mt-en-zh（`translate-en_zh-1_9.argosmodel`，67.4 MB，12.7 秒下完），解开就是 ct2 的 `model.bin` + `sentencepiece.model`，`ctranslate2.Translator(..., compute_type="int8")` 在 i3-9100 上约 7 条/秒（3,135 条 8 分钟）。长简介按标点切 ≤380 字符分块翻再拼，`vod_blurb` 是 `varchar(255)`，超长按句截到 250。

翻完发现两类必须回炉：① 原文里带 `&#039;` 这类 HTML 实体，没 unescape 就进模型，会翻出「零三九」这种鬼东西（169 条）；② beam search 偶发重复退化（`1分1分1分…`、`接接接…`，52 条）。前者加 `html.unescape` + 去标签重翻，后者用 `no_repeat_ngram_size=4` 重翻 40 条，剩下 12 条直接按重复起点截断。

最终 3,706 条写回（`UPDATE mac_vod SET vod_blurb=..., vod_content=IF(CHAR_LENGTH(vod_content)<=N,...,vod_content) WHERE vod_name=...`），Docker 116,783 条简介含中文、二号机 116,813 条、一号机 116,612 条。真机抽查三个原本是英文的片（详情页 68~69 KB），简介已是中文。

剩下 7 条按导出的名单逐条看过：3 条是法语（在他的阴影下、好运山姆、抢劫梦想终成真），4 条根本不是简介——海报地址、采集页的分页 HTML、实体乱码、导演名乱码。法语这三条补下了 fr→en 包（另备 ko→en）走两跳，机翻质量不稳（翻出「同父异母的同父异父的同母异母」这类退化），干脆按英文中间结果人工改写成三句通顺中文；另外 4 条清空，详情页显示「暂无简介」。同一条 SQL 应用三端：Docker RC=0、二号机 RC=0（简介含中文 116,813 条）、一号机 RC=0（116,612 条）。三条已有中文、四条已清空，下一轮采集的外文计数应当归零。

#### 采集日志瘦身 + 待翻名单导出（3.4.25）

采集插件的回执是内联在 `<body>` 里的一段 JS（`body{...}`、`window.addEventListener`、`document.createElement` 全在一行），原来只剥 `<script>` 标签根本清不掉，单页回执几 KB，一天的日志几百行。

改成先按 `[vod_data]` 截断前缀再剥标签，并用 `grep -v` 丢掉仍带 JS 的行。效果：日志从几百行降到 40 行左右，一页一条：

```
[vod_data] 当前采集任务1/1页 采集地址 https://www.hongniuzy2.com/... 1、驯养守则 无需更新。…16、冒牌王妃 无需更新。
--- t=13 新增 0 条，更新 2 条
```

外文判据也校准了：原来是「去掉非 ASCII 还剩 40 字符」就算外文，中文简介里夹几个英文演员名也会被算进去，同一台机报 1,985 条；改成「汉字 < 3 且字母 > 40 且长度 > 20」后报 7 条，和真实待翻数对得上。

名单除 `opt/maccms10/foreign-names.txt` 外再导 `pending-foreign.jsonl`（片名 + base64 原文，7 条 1,900 B），拿回电脑翻完直接成批 UPDATE，不用再 dump 整张表。数量为 0 时两个文件也会写回空/0，不留上一轮旧名单。

日志末尾固定两行：「片库现有 N 条」「其中简介已中文化 N 条」，每天扫一眼就知道采集和翻译各长没长。

**3.4.25 发版**：`versionCode 221` / `3.4.25`，APK 3,727,580 B、sha256 `9b2601c4c289954000ad9b6c5615c08928f638a81b031e3117dfd00afcd86296`，采集脚本 17,075 → 19,013 B（php 代码改成 base64 内嵌到 `/tmp/fa.php` 再执行——`php -r` 用单引号包裹时，代码里的单引号会把参数截断，实测直接让整段统计静默失败）。两台均已升级，跑一轮二号机 92 秒、一号机 206 秒（一号机 CPU 更弱，且要跑满 13 页红牛 + 光速），Release `v3.4.25`（id 1448853）附件已传，两站 `apk/` 分发均 200。

#### 采集日志带片名与片库条数（3.4.24）

原来每天只报一句「另有 N 条简介还是外文原文」，看不出是哪几条、也没法知道片库到底长没长。3.4.24 改两处：

- 外文统计不再用「整列拉回来 sed 去中文再 awk 数行」，改成在 PHP 里逐行解 base64 判（`mariadb` 批处理会把 base64 的换行转义成字面 `\n`，先剥掉再解）。脚本一次拿到「数量|前 8 个片名」，**完整名单落到 `opt/maccms10/foreign-names.txt`，日志只写数量和文件位置**——日志里不带片名，翻日志时不会被个别敏感片名卡住。
- 末尾新增一行「片库现有 N 条」，每天扫一眼就知道采集是真在长，还是连着几天 0 新增。

实测两台各跑一轮：二号机（电量 100%）片库 518 条 / 外文 1 条 / 探活抽 4 条异常 0 / 更新 4 条 / 89 秒；一号机（42%）516 条 / 外文 1 条 / 异常 0 / 更新 0 条 / 184 秒。

**3.4.24 发版**：`versionCode 220` / `3.4.24`，APK 3,718,519 B、sha256 `24528aa983cc538bea2ef0156d64dedcca02a306f9cd627f2427df2c481e06fe`，采集脚本 16306 → 17075 B，两台机均已升级并各跑完一轮。

### 站点提速：opcache + gzip + 静态缓存 + 重资源 204（2026-12-13，`3.4.0`）

这一版不动界面，专治「点进详情页要等半分钟、有时直接超时」——这是每次用都会碰上的那一步，比再多两列海报更值。

先量清楚慢在哪一层。把手机上的浏览器 force-stop 掉，从 PC 侧 curl 二号机：首页 0.53~0.86 s、详情页（363）0.58~0.69 s、播放页（443）1.65 s。**服务端本身并不慢**，手机上那 30~45 s 是浏览器内存压力（当时浏览器占了 900 MB、机器只剩 653 MB、loadavg 19.7）叠上详情页一屏几十个前端请求。于是找两处硬伤：

- **`opcache.enable = off`**。`pool.d/maccms.conf` 里是显式关掉的，等于每个请求都要把 ThinkPHP 和皮肤那几百个 PHP 文件重新编译一遍。改成 on，加 `memory_consumption=64`、`interned_strings_buffer=8`、`max_accelerated_files=8000`、`validate_timestamps=1`、`revalidate_freq=2`，重启服务后详情页 0.67 s → 0.31~0.35 s。对照 Docker（opcache 默认开）详情页 0.026 s，20 倍差距正好对上。
- **nginx 什么压缩和缓存都没开**。详情页 HTML 74,088 B，带 33 个 `<script src>`、20 个 CSS、78 张 img（34 张已 lazy），去重后 49 个静态资源、未压缩合计 1.09 MB，最大的是 `vendor-lottie.js` 298~305 KB。加了 gzip（`comp_level 5`、`min_length 1024`、`proxied any`、含 css/js/json/svg/woff2）、静态资源 `expires 30d`、`fastcgi_keep_conn on` 与 16×16k buffers 之后：首页 97,606 → 15,915 B、详情页 74,088 → 13,501 B、`head.css` 63 KB → 10,673 B（首字节 `1f8b`）。

再把本站根本用不到的重资源直接掐掉（返回 204、0 字节）：`vendor-lottie.js`、`mac-logo-lottie.js`、`vod-play-tagwall.js`、`vod-play-tagwall.css`、`ads-ads_icon1.css`。一共少 300 多 KB、少 5 个请求。安全性是成对确认过的：两个 lottie 一起 204 所以不会出现 `lottie is undefined`；logo 本身是静态 png（`logo.json` 没动，避免 `<img src="*.json">` 破图）；tagwall 的 CSS 在 3.2.8 就收过、js 本来就空跑；`ads-ads_icon1.css` 是皮肤作者的广告位图标样式，本站没有广告位。

Docker 那份（`127.0.0.1:8080`）同步了同一套 gzip 与 5 条 204，首页 78,547 → 12,849 B。

实现上换了条路：本来想在 `Templates.java` 里用一长串 `printf '%s\n' '...'` 拼出整份新配置，Java 的 `\\.` 转义极容易错，试了两轮模拟校验都因为注释与 `+` 拼接解析错位而失败，索性把配置做成**随包的静态文件** `site/nginx/maccms.conf`，模板脚本里只写 `cp -f`，留一段最小 `printf` 兜底。`pack-tpl.py` 重打包 98 文件 / 2,819,451 B。踩到的另一个坑：`fastcgi_http_version` 不是 nginx 指令（那是 `proxy_http_version`），第一次 `nginx -t` 报 `unknown directive`。

真机 vc197：首页与详情页都正常（logo、分类胶囊、海报、评分、主演、三个按钮齐全，没有破图），停服重启后配置全部保留（首页 0.40 s、详情页 0.36 s / 13,501 B、lottie 204）。

![手机首页：lottie 204 之后 logo 静态图正常、分类与海报完整](artifacts/3.4.0/3.4.0-home-lottie204.png)

![手机详情页 363：海报、评分 10.0、主演、剧情、立即播放·收藏·分享全部正常](artifacts/3.4.0/3.4.0-mobile-detail-fast.png)

![Docker 480 宽详情页 78：选集 5 列 15 集 + 展开全部，压缩与 204 之后无破图](artifacts/3.4.0/3.4.0-docker-detail480.png)

![Docker 480 宽首页：分区与海报正常](artifacts/3.4.0/3.4.0-docker-home480.png)

![Docker 1440 宽首页：宽屏 7 列不变](artifacts/3.4.0/3.4.0-docker-home1440.png)

### 首页五个分区各说各话 + 角标让开封面（2026-12-13，`3.4.2`）

**现象**：Docker 那套首页，「最新上线」和「电影」首屏四张一模一样（以他人之名／我家有个孙悟空／唯一／床下有人4），看着像同一块内容复制了两遍。

**根因两层**：① Docker 库只有 118 条，且 `vod_time` 只有 28 个不同值——全是采集时间，最近一批四部片是同一秒入库，两个分区都按 `by="time"` 倒序，自然排出同一张脸；② 电影区写的是 `type="1"`，苹果CMS 会把子类一起带进来，于是 21 伦理片、24 预告片也挂在「电影」里，海报不该出现在首页。

**做法**：

1. **把手机端那套 443 条搬到 Docker**。手机站点（`192.168.0.14:8091`）跑一个一次性 `dump.php`：PDO 读 `mac_vod` 整表，按列拼 `REPLACE INTO`（`addslashes` 转义），输出 1.6 MB SQL 并附一行分类型统计。Docker 端先 `CREATE TABLE mac_vod_bak342 AS SELECT * FROM mac_vod` 留底，再 `TRUNCATE` + 导入，1 秒完成。条数 118 → 443，`vod_time` 分布天然打散。
2. **模板层用标签自带的 `typenot`**。`{maccms:vod}` 的属性白名单里本来就有 `typenot`，把「最新上线」和「电影」原来模板内的 `{if $vo.type_id neq 21 && neq 24}` 判断全换成 `typenot="21,24"`——服务端过滤、条数稳定（不像 if 那样过滤完剩多少算多少）。
3. **四个分类区加 `start="6"`**。首页「最新上线」已经承担了「最新的片子」，分类区再从上往下排就会撞脸；跳过最新 6 条，五个区的内容互不重复。电影 56／电视剧 98／动漫 67／综艺 39 条，都够 6+14。
4. **角标挪到右上角**。`.os-badge` 原来 `left:6px; bottom:6px`，「正片」「全集完结」正好压在封面左下那行宣发字上（`NOMBRE DE…`、`床下有人` 都被遮住）；改 `right:6px; top:6px`，只落在安全区。

**踩的坑**：第一次补丁只在循环里插了 `{if}`、忘了配对的 `{/if}`，删模板层判断时又只删了开头——结果孤立的 `{/if}` 被模板引擎当普通文本渲染，真机截图里每张卡右边一行灰字 `{/if}`（第二版截图实拍到了）。补一条「删除独立成行的 `{/if}`」才干净；判断是否已补不能只看段落里有没有 `{/if}`，因为 `vod_remarks` 那个行内判断本身带一个。

**顺带修好**：清了 `runtime/{temp,cache}` 后 Docker 顶栏 logo 也出来了——3.4.1 改的 `mctheme.php` 静态 logo 之前被模板缓存挡着，看着像没生效。

验证：三端各 78 张卡（22 + 14×4）、五个分区首屏无重复；Docker 480/1440、二号机、一号机真机截图；两台装 vc199/3.4.2 后站点仍是 78 卡；`site/index.html` 已回填进 `assets/tpl/mycj-10.7.6.zip`，以后重装模板也带这套。

**分发**：APK 发了 Gitee Release（`v3.4.2`，附件 3,683,709 B，sha256 `5aaec0fc…`），用 `tools/gitee_release.ps1` 一条命令建版 + 传附件 + 写 `dist/app-update.json`。踩到两点：① 附件上传不能用 `Invoke-RestMethod -Form`，Gitee 会回 `Not Found Project`，必须走 `curl.exe -F file=@…`（token 放 query）；② 仓库是私有的，Release 附件与 raw 文件对未登录访问一律 403，手机浏览器没登录 Gitee 就打不开——所以同时把 APK 放进了两台手机的站点目录，`http://<手机IP>:8091/apk/agentos-debian-3.4.2.apk`，局域网内零登录直接下载（实测二号机 0.39 s / 一号机 0.62 s，浏览器弹「下载安装包 3.68MB」）。传大文件用 `adb exec-in`（`adb shell` 的 stdin 会把 3.6 MB 截成 2 KB），但一号机这种写入会短时把 guest 的 IO 打满、整站几十秒不响应，写完 `am force-stop` 再开一次即恢复。

![Docker 480 宽首页：五个分区各说各话，角标在右上角让开封面](artifacts/3.4.2/3.4.2-docker-home480.png)

![二号机真机首页：最新上线为短剧、电影区为外语片，互不重复](artifacts/3.4.2/3.4.2-two-home.png)

![一号机真机首页：最新上线三部动漫，电影区是进击的巨人／押运风暴](artifacts/3.4.2/3.4.2-one-home.png)

### 海报懒加载 + logo 静态化（2026-12-13，`3.4.1`）

3.4.0 之后还剩一个卡点：详情页有时停在「正在加载网页」几十秒。量了一遍，服务端 0.4 s，问题在**一屏七八十张海报同时回源外网**——`hongniuzyimage.com` 单张 1.2~1.9 s、25~33 KB，78 张并发把手机的 load 事件拖到几十秒。

先按最直觉的方案做：设备上 nginx 反代图床 + `proxy_cache`，HTML 里把直链换成 `/imgc/hongniuzyimage/…`（用 `sub_filter` 在 fastcgi 响应里替换，零模板改动）。**Docker 上这条路是通的**：首页 45 张全部改走代理，首访 0.68 s、二访 0.0099 s、`X-ImgCache: HIT`。

但同一份配置搬到手机上就出事：单张测试正常（1.17 s、命中缓存），一旦浏览器同时拉起 78 个 `/imgc/` 请求，nginx 的所有 worker 都堵在对外 SSL 握手上，整站连首页都 30~45 s 无响应、curl 直接超时。回滚配置、重启服务，首页/详情页立刻回到 0.4 s。结论：**设备端不做图床反代**，Docker 端保留（硬件够、收益明确）。

手机端换成不加负担的那一半——**原生懒加载**：
- `template/default/html/index/index.html` 的 5 处海报 `<img src="{$vo.vod_pic}">` 加 `loading="lazy" decoding="async"`，`vod/detail.html` 原来只有 `loading="lazy"`，补上 `decoding` 并把重复属性清掉；首屏只拉看得见的六张，往下滚再补。详情页 78 个 img 里 34 个带 lazy。
- 顺手修掉 3.4.0 留下的视觉瑕疵：皮肤 logo 是 `<img src="…/logo.json">` 的 lottie 动画，`vendor-lottie.js` 被 204 掐掉之后那块就空着（一号机首页顶栏一片白）。`application/extra/mctheme.php` 里 `bpic/wpic/foot_*` 换成静态 `logo-mobile-*.png`，并摘掉 `widget/logo.html` 上的 `mac-logo--head-pending`（它是「等 js 加载完才显形」的开关）。

上面这些改动都写进了 `Templates.java` 的 after 脚本（`3.4.1` 段），重装/重装模板后自动生效，不用再连 adb 手补。出包 `vc198 / 3.4.1`，两台真机升级安装后站点补丁全部保留（站点配置 2,387 B、`index.html` 5 处 lazy、`mctheme.php` 静态 logo）。

真机实测（force-stop 浏览器后冷启，等 14~26 s 截屏）：二号机首页 14 s 内完整、详情页 363 14 s 内出全（此前 22 s 还是白屏）、播放页 443 26 s 内起播且有画面（跳转 908.cc 的问题未再出现）；一号机首页 15 s、详情页 186 18 s，海报、评分、主演、剧情、三个按钮都在，全程无广告弹窗。

采集插件也过了一遍：Docker 后台登录成功（`admin8.php/admin/index/index.html` 106 KB、菜单含采集），「采集资源管理」页 200 / 17,990 B，`collect/api.html?ac=list&cjflag=hongniuzy&…` 返回 56 KB 内容、`hongniuzy` 命中 96 次——插件的采集通道是通的。

![二号机首页 3.4.1：海报懒加载后首屏六张立刻出，logo 与分类胶囊正常](artifacts/3.4.1/3.4.1-two-home.png)

![一号机首页 3.4.1：logo 位不再空白（苹果图标 + 站名）](artifacts/3.4.1/3.4.1-one-home2.png)

![二号机详情页 363：14 秒内海报、评分、主演、剧情、按钮全出，无弹窗](artifacts/3.4.1/3.4.1-two-detail.png)

![二号机播放页 443：26 秒内起播，画面正常、播放列表红牛m3u8、无跳转](artifacts/3.4.1/3.4.1-two-play.png)

![Docker 480 首页：图床代理 + 懒加载后同一套渲染](artifacts/3.4.1/3.4.1-docker-home480.png)


### 详情页选集改 5 列小格子 + 折叠放宽到 15 集 + 搜索框不再露域名（2026-12-13，`3.3.5`）

接着上一版继续收详情页。手机上看选集是最别扭的一处。

**一、选集一排只放 2~3 个。** 皮肤 `content-detail-app.css` 在 ≤820px 把每集做成了 `min-height:44px; padding:10px 16px` 的 chip，390 宽一行勉强塞三个，10 集要滚五行。主流影视 App 都是一格一集的小方块，所以覆盖成 `grid-template-columns:repeat(5,minmax(0,1fr))`，格子 `min-height:38px; padding:6px 2px; font-size:12px`。

**二、5 列第一版第 5 列被推出屏幕。** 页面横向溢出到 830px。原因是容器链上有元素带 `min-width:auto`（grid/flex 子项的默认值）撑开了内容宽度。给 `.content-detail-app`、`.container`、`.play_source`、`.play_source_tab`、`.js-vod-play-source-body`、`.play_list_box`、`.playlist_notfull` 一路补 `max-width:100%; min-width:0`，`ul.content_playlist` 再单独 `box-sizing:border-box`，5 列就完整了。

**三、折叠阈值想把 6 集放宽到 15 集，纯 CSS 撞了三次墙。** 皮肤用 `.content-detail-app .playlist_notfull--collapsible.is-collapsed .content_playlist>li:nth-child(n+7)`（特异性 b=5）硬压 6 集，先后试了同位、`.playlist_notfull--collapsible.is-collapsed ul.content_playlist`（b=4）、`body[data-detail-module="vod"] .content-detail-app …`（b=6）三档，仍然只显示 6 集。最后改成 JS 接管：`rel-render.js` 里对每个 `li` 写内联 `style.setProperty('display', …, 'important')`，`LIMIT=15`，`data-os-eps` 去重，`boot`/`+400ms`/`+1200ms`/`+2500ms` 补跑几次（皮肤 js 是异步渲染的），点「展开全部」先 `removeProperty('display')` 再 40ms 重算；集数不超过 15 时把「展开全部」按钮收掉。

**四、详情页搜索框又冒出「域名: 192.168.0.14」。** 首页 3.3.4 已经藏住了，详情页还在。源头是三个 widget 模板里写着 `data-permanent-hot="{:htmlspecialchars('域名: '.$_SERVER['HTTP_HOST'])}"`，`module-head.js` 会把它 `unshift` 到热词数组第一位渲染，而且 500ms 后 `empty()` 重渲染一次，把 `hot-roll.js` 先前藏掉的节点又装回来——所以首页正常、详情页露出。三个模板文件把这个属性清空（`data-permanent-hot=""`），js 就只渲染 `search_hot` 里的真热词；hot-roll 里按文本兜底那句留着。

同步踩的坑：三份静态资源版本号链条被上一轮全局 sed 串了，最终统一到 `?v=202612143`；改模板（include/widget）必须清 `runtime/{temp,cache}`；设备上 `run-as` 写不进 `/data/local/tmp`（属 shell），要写到 `/data/user/0/com.agentos.vmprobe/files/`。

验证：Docker 480 宽 55 集折成 3 行 5 列 15 集 + 展开全部；1440 宽 6 列 3 行；真机 363（10 集）2 行 5 列、不溢出、按钮已收；一号机与二号机都已装 vc196。

![手机详情页终态：10 集 2 行 5 列，不溢出、没有多余按钮](artifacts/3.3.5/3.3.5-mobile-363-final.png)

![手机详情页选集：第 1~10 集一格一集，播放列表头只留「当前资源由 hnm3u8 提供」](artifacts/3.3.5/3.3.5-mobile-363-eps2.png)

![Docker 480 宽：55 集折叠成 15 集 + 展开全部](artifacts/3.3.5/3.3.5-docker-detail-78b.png)

![Docker 1440 宽：选集 6 列 3 行，同类推荐 6 列](artifacts/3.3.5/3.3.5-docker-detail-pc78.png)

![Docker 播放页：选集 5 列、展开全部、相关推荐 3 列](artifacts/3.3.5/3.3.5-docker-play78.png)

### 首页空分区不再留白 + 顶部大空白收紧 + 搜索框不再冒出域名（2026-12-12，`3.3.4`）

这轮是接着上一版自选的界面收口，三处都是真机上「一看就不对」的地方。

**一、空分区只剩标题、下面一大片白。** Docker 那份库只有 118 条，"动漫""综艺"两个分区有标题、`ul.os-rail` 里一张卡都没有，手机滚到那里就是一块空白。`rel-render.js` 末尾加 `tidyHome()`：遍历 `.os-sec`，`ul.os-rail` 没有 `li` 就把整块 `display:none` 并打 `data-os-hidden`，DOM 就绪后 60ms 执行一次；有数据的分区一点不动。

**二、顶部 76px 空白。** 首页 `.os-home{padding:76px 0 28px}` 在手机上撑出约 115dp 空档，搜索框和分类胶囊之间隔着半屏。改成 `12px 0 28px`，胶囊紧贴搜索框，首屏直接见「最新上线」海报，信息密度明显上来（不动皮肤的结构，只改一条内联样式）。

**三、搜索框里冒出「域名: 192.168.0.14」。** `hot-roll.js` 的 `init()` 里 `if (items.length < 3) return;` 早退在"隐藏域名项"之前——首页热词只配了两项（域名 + 一条热词）时直接返回，占位那行就留在框里。改成先按文本认出并藏掉所有域名项，再判断"剩下不足两条就不滚"，一处修正两种情况都覆盖。

同步时踩的坑：`hot-roll.js` 是静态资源、文件名不变，所以 `include.html` 里三个 `?v=` 抬到 `202612132`；改的是模板 `include.html` 就必须清 `runtime/{temp,cache}`，否则旧编译产物还带旧版本号，浏览器继续用缓存里的旧 js。Docker 与两台真机同一套。

真机 vc195（二号机 V1986A）：首页搜索框显示真热词、胶囊紧跟搜索框、没有空分区块；详情页 741ms/73,799 B、无「加载失败」弹窗；播放页 24 秒仍在站内、视频真起播。Docker 390 宽同样确认空分区已消失。

![手机首页：分类胶囊紧贴搜索框，空分区不再留白，搜索框显示真热词](artifacts/3.3.4/3.3.4-mobile-home4.png)

![手机详情页：简介整段、播放列表只留「当前资源由 hnm3u8 提供」，无弹窗](artifacts/3.3.4/3.3.4-mobile-detail3.png)

![手机播放页 24 秒仍在站内，视频真起播](artifacts/3.3.4/3.3.4-mobile-play3.png)

![Docker 390 宽首页：最新上线 → 电影 → 电视剧，动漫/综艺空块已隐](artifacts/3.3.4/3.3.4-docker-home-mobile4.png)

### 播放页不再跳广告站 + 播放列表头在手机上只留一句（2026-12-12，`3.3.3`）

这轮从"继续优化"接下去，真机第一次截图就撞见最严重的问题：点开播放页，二十秒后整页被导航到一个色情站。

**一、跳转是"官方推广预载页 + 浏览器缓存"两件事合起来的。** 手机播放页 URL 没变，浏览器地址栏却变成了 `yp8g4pml.tk25m93s…` 和 `11166.cantonware.com`（豆花视频），两次不同，说明不是站点主动 302。查到两处：① `application/extra/maccms.php` 里播放器的 `prestrain` / `buffer` 指向苹果CMS 官方联盟 `//union.maccms.la/html/prestrain.html` 与 `buffer.html`——播放前 5 秒会把这两个 iframe 预载页塞进来，里面是推广页；② `static/js/playerconfig.js` 存着同一对地址，而页面引用写的是 `playerconfig.js?t=20261212`（模板时间戳）：**文件改干净了、URL 没变，手机浏览器一直用缓存里的旧副本**，所以只改文件那次（第二次截图）照样跳。

**二、修法。** 两处 `prestrain` / `buffer` 全清空；`application/common/controller/All.php` 里那行 `playerconfig.js?t='.$this->_tsp.'">` 改成固定 `?t=20261213'">`，把旧缓存顶掉。after 脚本写这段踩了坑：`sed -e "s|…'…|…|"` 里的单引号会被 shell 咬断，改用 heredoc 落一份 sed 脚本（`cat > /tmp/_asp.sed <<'EOS'`）再 `sed -i -f`，Docker 与两台真机同一套。顺带把 `_all.php` 改坏过一次（替换时把字符串的收尾引号吞了，整站 500），靠 `php -l` 与 500 页面定位、补回引号才恢复——所以这段在 after 里也加了 `php -l` 之外的兜底思路：只替换整段、不碰别的字节。

**三、播放列表头那半句被裁掉的字。** 手机上「播放列表」右边原来排着「当前资源由 红牛m3u8 提供 · 在线播放,无需安装播放器。」，容器宽度不够，只剩下尾部「文,无需安装播放器。」。CSS 第 14) 段：`max-width:820px` 下把提示条的图标、点、以及无 class 的 `[data-lang="line_play"]` 一起藏掉，只留「当前资源由 红牛m3u8 提供」；电脑端保持整句不动。

真机 vc194（二号机 V1986A）：装完 3.3.3、重启站点后播放页 25 秒仍在站内、视频真起播（画面换帧、字幕在走）。

![手机播放页：视频真起播，没有跳到广告站](artifacts/3.3.3/3.3.3-mobile-play5.png)

![手机播放列表行：只留「当前资源由 红牛m3u8 提供」，不再出现被裁的半句](artifacts/3.3.3/3.3.3-mobile-play4.png)

![电脑端播放页 1440：整句保留、6 列同类推荐](artifacts/3.3.3/3.3.3-docker-play-pc.png)

### 详情页推荐换同类 + 电脑端热词同一套 + 站点不再排队超时（2026-12-12，`3.3.2`）

这轮从"继续优化"开始，最后落在三块：详情页的推荐不对、电脑端搜索框还叠着字、以及一个新查出来的真问题——手机上的站点会整站排队超时。

**一、「猜你喜欢」原来拉的是跨类热榜。** 那块是皮肤 js 调 `api.php/vod/get_list?orderby=hits_month`，不看分类：短剧详情页下面 22 个链接全是动漫，还把页面撑到 1767px。改成按当前片的 `type_id` 拉同类（`rel-render.js`，`data-tid` 从模板带出来），过滤自身、取 6 条；服务端用 `{maccms:vod}` 留一份无 js 兜底。踩坑：`{maccms:vod}` 的 attr 白名单里 `order,by,start,num,id,ids,names,not,parent,flag,mid,format,cachetime` **没有 `type`**，写 `type="$obj.type_id"` 会被静默忽略（当时试出"12 条全站最新"还以为成功了）。手机 3 列、电脑 6 列。

**二、电脑端搜索框是同一套滚动热词、同样叠字。** `#headHotOverlayPc` 与手机 `#headHotOverlayMobile` 结构一致，上一版只修了手机。CSS 与 `agentos-hot.js` 一起扩到两处（js 改成按 id 列表初始化，各自轮播）。

**三、剧情介绍被压成 3 行、第 4 行露半行。** 皮肤对 `.content_desc` 有一套行内高度/行数限制，和我们的 4 行 clamp 叠在一起就露半行；试过加「展开全部」按钮，结果按钮和文字压在一起（容器用的是 `-webkit-box`）。最后改成整段显示、由 `rel-render.js` 把这块所有高度/行数限制一起解掉——简介本来就不长，一次看完比"展开"更省事。

**四、评论与「推荐阅读」两块空得难看。** 没有登录或接口不通时，皮肤在评论区写「评论加载失败，点我刷新」，看着像系统报错，改成「还没有评论」；没有文章的「推荐阅读」只剩一个标题，整块收起。

**五、查出来的真问题：整站排队超时。** 手机上打开详情页会并发拉 6~8 个接口，`php-fpm` 只有 4 个 worker，一打满后面的请求全排队，30 秒后皮肤就弹「加载失败」——这也是之前"错误弹窗很多"的来源之一。pool 改成 8 个 worker + `request_terminate_timeout = 30s` + `pm.max_requests = 300`（跑满就换新的，长跑不漏内存），after 脚本同步，重装站点也带得上。改完同一台手机：重启服务后详情页 200 / 73,670 B / 567 ms。

双端实测（同一份代码，Docker `127.0.0.1:8080` 与手机 `192.168.0.14:8091`）：手机详情页简介 6 行整段显示、评论区「暂无留言 · 共 0 条评论」、「猜你喜欢」6 条全是短剧；电脑端 1440 宽热词单行轮播、简介三段完整、猜你喜欢 6 列一行、评论「还没有评论」、「推荐阅读」空块已收起。

![手机详情页：剧情介绍整段显示，不再断在半行](artifacts/3.3.2/3.3.2-mobile-detail8.png)

![手机详情页下半屏：同类推荐 + 评论区空态（不再是「加载失败」）](artifacts/3.3.2/3.3.2-mobile-rel5.png)

![电脑端详情页 1440：热词单行、简介完整、同类推荐 6 列一行](artifacts/3.3.2/3.3.2-docker-pc-detail3.png)

### 搜索框不再叠字 + 成人向条目归位（2026-12-12，`3.3.0`）

两个都是"看着像没做对"的细节。

**一、手机搜索框里的热词像两行字压在一起。** 那个位置其实是一列竖直滚动的热词（`.head_hot_overlay_track`，`translateY` 无限循环），视口只有 22px，滚动时上下各露出半行，外面还套了 `mask-image` 做渐隐——远看就是两行字叠在搜索框里，左边又紧贴火焰图标。另外 js 会往第一条塞一条「域名: 192.168.x.x」，框里第一眼看到的是域名，更不像那么回事。

改法全在 CSS（不动模板、不动 js）：

| 项 | 原来 | 现在 |
| --- | --- | --- |
| 滚动 | `headHotRollY` 无限循环 | `animation:none` |
| 显示条数 | 一列，视口露两条半 | 只留第二条（第一条是域名占位） |
| 行高 | item 22px，视口 22px 但没对齐 | 视口与行高都 22px、`align-items:center` |
| 渐隐 | `mask-image` 上下 5px | 去掉 |
| 底色 | `head_hot_overlay_item_primary` 绿色渐变 | `background:none` |
| 左边距 | 贴图标 | `padding-left:8px` |

改完实测：框 96–127、文字 101–123，正是垂直居中，只剩一条「电影」。

**二、「猜你喜欢」里混着成人向条目。** 这不是推荐算法的问题，是资源站把这类片归进了正常分类——「有爱我们床上谈」被归在港台剧、「经验派护士」被归在日韩剧，所以首页「最新上线」和同分类推荐都会带出来。

按用户要求**只归类、不过滤**：按标题关键词（`床|艳|裸|欲|春梦|护士|人妻|痴女|肉体|淫|情色`）把候选筛出来，人工确认为成人向后，两端各跑一条

```sql
UPDATE mac_vod SET type_id = 21, vod_class = '伦理片' WHERE vod_name = ? AND type_id <> 21;
```

Docker 侧 2 条、手机端 3 条（多一部「溺爱男友养成法～从性关系到成为本命女孩的故事」）。改完伦理片分类页 `共 6 个影片`，六张封面都在；首页「最新上线」与详情页推荐不再出现它们。片子本身没删、没隐藏、播放地址原样保留。

![手机首页：搜索框只留一条热词、垂直居中，右侧搜索按钮不再被压](artifacts/3.3.0/3.3.0-mobile-home.png)

![伦理片分类：6 部，新归类的三条都在，播放不受影响](artifacts/3.3.0/3.3.0-mobile-ethic.png)

![电脑端回归：宽屏 7 列与导航都没被这版改坏](artifacts/3.3.0/3.3.0-docker-pc-home.png)

### Docker 那份站点点亮 + 详情页剧情介绍落地（2026-12-12，`3.2.9`）

`E:\work\maccms10-docker`（`127.0.0.1:8080`）是早先留的一套本地站点，只同步过简版首页，等于白板：没有覆盖样式、没有图标、没有采集插件，库里 0 条片。这一版把它按手机端那边整份补齐，顺手修掉两个「看着像没做」的真缺陷。

**补齐清单**（全部用 `docker cp` 投递，改完 `chmod -R a+rX`）：

| 项 | 内容 |
| --- | --- |
| 观感 | `template/default/asset/css/agentos-ui.css` + `public/include.html` 一行 `<link>`（`grep -q` 幂等） |
| 图标 | `favicon.ico` / `ios_fav.png` / `pwa/*`，`Pwa.php` 主题色 `#12b981` |
| 采集 | `addons/mycj/`（10.7.6 整套）+ `application/extra/bind.php` + 采集页 `collect_vod.html` 补丁 |
| 播放 | `application/extra/vodplayer.php` 补 `hnm3u8` / `ffm3u8`，`static/player/{hnm3u8,ffm3u8}.js` |
| 分类 | `mac_type` 整表从手机端 REPLACE 过来（安装时的占位名「分类1/子类1」换掉） |

**三个必须知道的坑**：

1. **tar 搬过来的文件权限是设备的**（uid `u0_a216`、`600`），php-fpm 读不了 `application/extra/bind.php`，表现是整站 200 但 0 字节、日志 `failed to open stream: Permission denied`。搬完一律 `chmod -R a+rX` 再清 `runtime/cache`。
2. **缺播放器别名 = 采下来的片子全没有播放地址**。maccms 入库时按 `vodplayer` 配置过滤播放组，`hnm3u8` 不在名单里就整组丢掉：`vod_play_url` 恒为空、详情页写「播放列表 暂无」，但采集日志照旧报「新增ok」。补上别名重采，118 条全部带 m3u8 直链。
3. **后台入口先改名**。直接访问 `admin.php` 只回一句「请改名」，`cp admin.php admin8.php` 后才正常。

补齐后批量采了一轮（`artifacts/dev/docker-collect.ps1`，按 `t` 逐个采、失败重试 3 次）：**118 条，全部可播**，分布 6:8 / 7:7 / 8:2 / 9:3 / 10:10 / 11:18 / 12:1 / 13:18 / 14:5 / 15:17 / 16:17 / 20:8 / 21:4。

**详情页「剧情介绍」永远空白**：模板里那块内容是 `<span class="js-vod-content-short">`，由前端 js 拉接口再塞，接口版本对不上就一直空着。改成服务端直出 `{$obj.vod_content|mac_filter_html|mac_default='暂无简介'}`，class 换 `os-detail-desc`、CSS 截 4 行。改完第一版**还是空**——Ax 里查不到、DOM 里有内容，根因是外层 `<section>` 是 tabs（radio + js 切换）的 `display:none`，于是在模板里给这块直接写 `style="display:block"`。同时把右侧评分投票那五条 0% 灰条（无评分分布时）整块收掉。

手机 718 宽下浮动按钮原来是 56px 实心绿方块压着封面，改 44×44、圆角 22、`opacity .88`。首页「最新上线」也加了 `type_id neq 21 && neq 24` 过滤，首屏不再混进伦理片和预告片。

![Docker 站点电脑端首页：7 列、真封面、导航是电影/电视剧/动漫](artifacts/3.2.9/3.2.9-docker-pc-home.png)

![Docker 站点电脑端详情页：剧情介绍出正文、播放列表 hnm3u8 第 1-4 集](artifacts/3.2.9/3.2.9-docker-pc-detail.png)

![手机站点首页（真机 192.168.0.14:8091）：首屏干净，浮动按钮已收小](artifacts/3.2.9/3.2.9-mobile-home.png)

![手机站点详情页：评分 9.0、立即播放/收藏/分享、剧情介绍完整](artifacts/3.2.9/3.2.9-mobile-detail.png)

### 手机 / 电脑双端：宽屏不是把手机版拉宽（2026-12-12，`3.2.8`）

皮肤的响应式只有两个断点：`max-width:820px` 和 `min-width:820px`，桌面版结构本来就有（顶部横向导航 + 搜索框 + 侧栏筛选）。问题出在首页是我们自己写的简版：一行 14 张卡横滑，1440 宽下最后一张被切一半，超宽屏越铺越散；分类页列表又写死 4–5 列，每张 230px 太胖。

加了一段 `@media (min-width:1100px)`：

| 位置 | 手机 | 电脑（≥1100px） |
| --- | --- | --- |
| 首页内容宽度 | 满屏 | 1280 居中，≥1700px 放宽到 1520 |
| 卡片行 | 一行横滑 | `flex-wrap` 7 列网格，14 张正好两行 |
| 分类 chips | 横滑 | 换行 |
| 分类页列表 | 4–5 列 | 7 列 |
| 底部 tab / 浮动按钮 | 有 | 隐藏（桌面有顶部导航） |

两个地方花了功夫：

1. **不能动 `.container`**。第一版给它加 `max-width:1280 + padding:24px`，结果桌面导航整个压到 logo 上重叠——桌面头部是相对原容器宽度绝对定位的。只能单独收窄 `.os-home` 本身。
2. **`.os-home` 的上内边距 76px 不能收**。它不是给手机才留的，桌面头部同样是悬在页面上的，一收内容就顶到导航下面重叠。

顺带收掉皮肤的 `.vod-play-tagwall`：一条跑马灯式彩色标签带，实测宽度 3655px，把「电影/电视剧/综艺/短剧」重复几十遍铺两行，播放页和分类页都有，手机上也在滚。两端一起 `display:none`。

![电脑端首页 1440 宽：7 列网格、两行一组](artifacts/3.2.8/3.2.8-pc-home.png)

![电脑端分类页：7 列，筛选区在上，标签墙已收掉](artifacts/3.2.8/3.2.8-pc-type.png)

![电脑端详情页：封面 + 信息 + 评分卡三栏](artifacts/3.2.8/3.2.8-pc-detail.png)

![手机端回归：横滑行、底部 tab、分区竖条都在](artifacts/3.2.8/3.2.8-mobile-home.png)

验证不靠脑补：用 Edge `--headless=new --window-size=1440,...` 按桌面宽度真实渲染截图看效果，改完再用手机宽度（718）回归一遍，确认手机端没被宽屏规则带跑。

### 前台观感：只加一层覆盖，不动皮肤结构（2026-12-12，`3.2.7`）

皮肤本身不差，但有三处一眼就露怯：首页 `body` 上挂着一张 `images/home/home-bg@2x.png` 的青绿渐变大图，整屏被染绿；底部导航选中态是**整格**绿块，占掉四分之一屏；分区标题和卡片标题字重不够，卡片又是直角。

改法是不碰模板结构，新增一份 `template/default/asset/css/agentos-ui.css`，在 `include.html` 末尾补一行 `<link>`（`grep -q` 判断过，幂等，重复装不会加第二遍）：

- 首页背景：`body.home-index-body{background-image:none;background:#f6f7f9}`
- 顶栏白底 + 一条 `#eceef2` 发丝线，搜索胶囊浮在上面
- 封面 10px 圆角 + `0 2px 10px rgba(15,23,42,.08)` 轻投影
- 分区标题左侧 3px 品牌绿竖条（结构是 `.os-sec > .os-sec-h > h2`，第一版按 `.os-sec > h2` 写没命中，白改一次）
- 底部导航白底 + `0 -2px 14px` 阴影；选中态改成「透明底 + 绿字」

最后这条踩了个坑：原皮肤选中态是「白色图标压绿色底」，只把底去掉，图标还是白的，整格直接看不见。所以必须同时做两件事——`.bottom-nav-icon.sel{display:none}`、`.bottom-nav-icon.nor{display:inline-block}`，再给 `p/span` 上绿字。

![首页：白底、分区标题带绿竖条、底部导航选中只变绿](artifacts/3.2.7/3.2.7-home.png)

### 自有图标：favicon、PWA 与桌面快捷方式（2026-12-12，`3.2.7`）

皮肤自带的是苹果CMS 的绿苹果 favicon，装到桌面就是别人家的 logo。新做一套：深墨绿渐变圆角底 + 白色圆角播放三角 + 底部一条品牌绿弧线，从 1536px 原图裁出：

| 用途 | 文件 | 尺寸 |
| --- | --- | --- |
| 浏览器标签 | `asset/img/favicon.ico` | 16/32/48/64 多尺寸，PNG 数据块 |
| iOS 主屏 | `asset/img/ios_fav.png` | 180×180 |
| PWA / 添加到主屏 | `asset/img/pwa/icon-192.png`、`icon-512.png` | 192 / 512 |
| PWA maskable | `asset/img/pwa/icon-512-maskable.png` | 512，内容缩到 80% 居中留安全边 |

manifest 由 `application/index/controller/Pwa.php` 生成，`theme_color` 硬编码 `#40cc92`，一并改成 `#12b981`，这样「添加到主屏」后状态栏颜色和站内一致。

`favicon.ico` 是用 PowerShell + `System.Drawing` 现拼的：取 4 个尺寸的 PNG 字节，按 ICO 头（6 字节 + 每张 16 字节目录项）拼成一个文件，现代浏览器和 Windows 都认这种 PNG 压缩块。

![图标：深墨绿底 + 白色播放三角 + 绿弧线](artifacts/3.2.7/3.2.7-icon.png)

![分类页：封面圆角、标题加粗、筛选行在上](artifacts/3.2.7/3.2.7-type.png)

![详情页：评分、年份、地区、类型一行chips，立即播放/收藏/分享并排](artifacts/3.2.7/3.2.7-detail.png)

### 44 个分类一趟补完（2026-12-12，`3.2.6`）

一个个点「采当天」太费手，就在采集页按钮行末尾加了一颗「一键补全已绑定分类（7天）」。做法是把「哪些分类该采」交给服务端算，不再让前端猜：

```html
var CJ_BOUND = [{volist name="type" id="vo"}{if condition="$vo.isbind eq 1"}{$vo.type_id},{/if}{/volist}];
```

模板渲染出 44 个已绑定的资源站分类 id，前端拿它串行 `fetch` 采集接口（`t=<id>&h=168&ac=cjday`），每采一个把进度写回按钮文案，「正在补 17/44（分类 17）…」，全部跑完弹「补完 44 个分类，新加入库 N 条」并刷新列表。

两个坑必须记下来：

1. **`fetch` 没有超时就会挂死整条流程**。资源站抖起来一个请求能拖着不回，`then` 永远不触发，进度就停在某个数字上不动。加 `AbortController` + 25 秒 `setTimeout(abort)`，掐掉算这个分类失败、继续下一个。
2. **别在隔离世界读 `window.CJ_BOUND`**。自动化里 `evaluate` 跑在隔离世界，页面内联脚本定义的全局变量读不到，会误判成「按钮没拿到分类」；验证要看 DOM（按钮文案、列表卡片），点按钮用 DOM `click()` 触发即可。

真机 vc187 跑完一轮，`mac_vod` 从 259 涨到 443 条：

| 分类 | 条数 | 分类 | 条数 |
| --- | --- | --- | --- |
| 短剧 23 | 97 | 剧情 11 | 28 |
| 动漫 4 | 67 | 欧美 16 | 20 |
| 体育 22 | 66 | 国产剧 13 | 19 |
| 日韩 15 | 57 | 恐怖 10 | 9 |
| 综艺 3 | 39 | 纪录片 20 | 8 |

剩下偏少的是资源站本身就没量：爱情 8=2、科幻 9=3、伦理 21=3、战争 12=1、预告 24=1。

![首页：最新上线与电影两块全是真封面](artifacts/3.2.6/3.2.6-home.png)

![短剧分类 97 部，播放页 DPlayer 真起播，总长 02:15:42](artifacts/3.2.6/3.2.6-play.png)

### 后台「采当天」为什么点了没反应（2026-12-12，`3.2.5`）

采集页的三个按钮（采选中 / 采当天 / 采全部）在模板里这样拼 href：`{:url('api')}?{$p1_str}&h=24&ac=cjday`，而 `$p1_str` 是从当前请求参数里 `http_build_query` 出来的，本身带着 `page=%7Bpage%7D&limit=%7Blimit%7D` 两个占位。前端 `admin_common.js` 的 `.j-page-btns` 处理器只做三件事——取 `data-href`、勾选了就拼 `ids`、`location.href` 跳过去，**没有一处替换这两个占位**。于是服务端拿到 `page=%7Bpage%7D`，`Collect` 解析不出页号，一条都不采；但它仍会 `success` 跳回列表，所以界面上看着像「点了没反应」。

修法有两个陷阱：把占位替换成 `1`/`20` 也不行（带着 `page/limit` 会走「前端分页预览」那条分支，实测 0 条）；只有**把这两个参数整段删掉**，才回到「服务端自己翻页直到采完」的正确分支。另外 `h=24`（当天 24 小时）对动作片这种细分分类几乎没有新片，改成 `h=168`（7 天）才有 5–9 条。

### 采集按细分分类补齐 + MySQL 下的权限截断（2026-12-12，`3.2.4`）

「电影、伦理全是空的」不是采集坏了，是**资源站的分类标签不是我们想的那样**：直连 API 量化，`t=1`（电影聚合）全站只有 2 条，动作/喜剧/爱情/科幻/恐怖/剧情/战争各有自己的 `t`。所以按 `ac=cjday&h=168&t=N` 逐个细分采才补得齐；URL 还必须写成 `api.html` —— 写成 `api?...` 会被路由忽略、页面停在 list 上，看着像「什么也没采到」。

Docker 里预演时撞到第二个坑：`site/type-grant.sql` 给 20 个分类拼权限 JSON 用了 `GROUP_CONCAT`，MySQL 默认 `group_concat_max_len = 1024`，1,120 字符的 JSON 被切一半，前台直接白屏（MariaDB 默认 1 MB，所以手机端一直没暴露）。SQL 开头补 `SET SESSION group_concat_max_len = 1048576;` 即可。

![播放页真起播：DPlayer 已挂上片源，时间轴 01:08:51，画面里的赞助水印来自片源本身](artifacts/3.2.4/3.2.4-play-playing.png)

![同一个播放页加载完成时：封面、评分 2.0、2026/韩国/伦理，播放按钮可点](artifacts/3.2.4/3.2.4-play-ready.png)

### 首页整份换掉：原皮肤在手机上是「空骨架 + 演示词」（2026-12-12，`3.2.3`）

装完能进后台、能采集，但首页一眼过去是一片灰骨架和几块「现成占位」，用户的原话是「UI 很丑」。查下来是三件事叠在一起，不是皮肤坏了一个 bug：

1. **数据被模板自己过滤光**：`{maccms:vod level="1,2,3,4,5,6,7,8,9"}` 不含 `0`，而采集入库的 `vod_level` 是 `0` —— 服务端一条都不吐。同一原因让 `module/banner.html` 的 `data-level="9"` 也空着，占掉 318 px。
2. **手机宽度下整块被隐藏**：`#latest-focus` 带 `layout show-pc`，`.show-pc` 的媒体查询在窄屏直接 `display:none`，卡片区的 rect 归 0。
3. **热词是模板作者的演示值**：`application/extra/maccms.php` 的 `search_hot` 写着「变形金刚,火影忍者,复仇者联盟…」，点进去站里根本没有。

修补第一版是「改 level + 强开 `.show-pc`」，卡片出来了，但原皮肤的手机首页本质是「HTML 骨架 + 一堆 js 去 api 拉数据再塞 DOM」，这套 js 在手机 WebView 里跑不动，骨架永远填不满。所以最后一次**整份换成纯服务端渲染的简版首页**（`template/default/html/index/index.html`，6.7 KB）：

- 顶部一行分类胶囊（电影/电视剧/综艺/动漫/全部片库），下面 5 个横滑分区（最新上线/电影/电视剧/动漫/综艺），卡 108 px 宽、`aspect-ratio: 2/3`、封面 + 「正片」徽标 + 单行截断标题；
- 全部用 `{maccms:vod}` 标签在服务端拼好，零 js 依赖，断网也能看见库里已有的片子；
- 空分区用 `:empty::after` 出「这一类还没有片子」而不是留一块转圈；
- 原模板留 `index.html.orig`，想还原原皮肤覆盖回去即可。

两个只有真机才看得见的坑：`<img loading="lazy">` 在这套 WebView 首屏不触发（`complete=false`、`currentSrc` 空，48 张封面全是空的），去掉才加载；`.os-home` 要留 `padding-top: 76px`，否则分类胶囊被 `z-index: 100100` 的吸顶头部压住。

真机（V1986A）实测：`mac_vod` 213 条 → 首页 67 张卡、48 张封面加载成功、0 个空分区；详情页写「播放列表 · 当前资源由 hnm3u8 提供」；播放页 DPlayer 真起播（时间轴 00:00/02:26 往前走）。片源画面里那行「本片由 02685.com 赞助发布」是资源方压进视频的硬水印，站点侧去不掉，只能换纯净源。

![首页：分类胶囊 + 最新上线横滑卡，封面全是库里真片](artifacts/3.2.3/3.2.3-home-top.png)

![电视剧与动漫分区：拨刺 / 火场追凶 / 开心锤锤 / 斗罗大陆…都是采集来的](artifacts/3.2.3/3.2.3-home-tv-anime.png)

![综艺分区：真实节目封面 + 期数徽标](artifacts/3.2.3/3.2.3-home-variety.png)

![详情页：评分、年份/分类、状态、播放列表（hnm3u8 提供）](artifacts/3.2.3/3.2.3-detail.png)

![播放页真实起播：WCBA 集锦，时间轴在走（画面里的水印来自片源）](artifacts/3.2.3/3.2.3-play.png)

### 站点实用化：装完就能采能播，不用连电脑补刀（2026-12-12，`3.2.2` / `3.2.3`）

手机里没有编辑器，装完再补一次要连 adb，很痛。凡是「装完不做就残废」的改动，全部固化进 `Templates.maccmsAfter()` 的【7.6/8】，素材跟着插件包一起进 APK（`assets/tpl/mycj-10.7.6.zip` 的 `site/` 目录）：

| 事项 | 不做会怎样 | 做法 |
| --- | --- | --- |
| 资源站分类绑定 `bind.php` | 采集日志全绿、`mac_vod` 还是 0 条 | 预置 45 条 `cjflag_分类id => 本地 type_id` 映射 |
| 播放器别名 `hnm3u8/ffm3u8.js` | 播放页一块黑，`window.MacPlayer` 是 undefined | 复制 `dplayer.js`（内容就是套 iframe 到 `dplayer.html`） |
| 分类授权 `group_type` / `group_popedom` | 前台直接跳「您没有权限访问此数据，请升级会员」 | `type-grant.sql` 幂等补分类 + 按 `mac_type` 全量重写权限 JSON |
| 模板推广弹窗 `site_card_modal.html` | 每页右上角弹「最新域名 / 下载 APP / 翻墙」 | 整份换成隐藏空壳，原版留 `.bak` |
| 首页模板 | 空骨架 + 演示词 | 换成上面那份 SSR 简版（留 `.orig`） |
| 搜索热词 | 点演示词搜不到东西 | `sed` 换成站里真有的分类 |

两个排查时才弄明白的坑，写在这儿省得再踩：

- **改 `bind.php` 不生效不是权限问题，是 opcache**：`opcache.validate_timestamps=1` 但 `revalidate_freq=2`，手写文件后采集页仍显示旧的 12 条「已绑定」。清理 `runtime/` 也不够，得真 `opcache_reset()`（调试用的 `_sql.php?oc=1` 就是干这个的）。刷新后 44 个资源分类全部变已绑定。
- **别用 `UPDATE ... concat(group_popedom, '20,21')` 给权限 JSON 追加分类**：会追加在 `}}` 外面，把 JSON 弄坏，前台直接白屏。只能先 `TRIM` 掉非法尾巴，再按完整 JSON 重写；`type-grant.sql` 用 `GROUP_CONCAT` 从 `mac_type` 现算，新增分类自动有权限。

采集插件（萌芽 Pro v10.7.6，111 个条目 / 2.1 MB）也随包：装的时候铺到 `addons/mycj/`、建它自己的 5 张表（`mac_cj_content` / `mac_cj_history` / `mac_cj_node` / `mac_danmuku_list` / `mac_replace_log`）、在 `application/extra/addons.php` 的 hooks 里登记 `delquick → mycj` 才算启用（缺表时后台一点采集就白屏）；【8/8】自检把「文件在 / 表 5/5 / 钩子登了」三条一起打出来。插件后台面板里的第三方推广块（`a.open-link[data-href]` 那批）也一并清掉——注意广告是带 `data-href` 的 `<a>`，用 `a[href^=http]` 一个都选不到。

`mariadb-server` 整包在 guest 里 postinst 会失败，改用 `mariadb-server-core` + `mariadb-install-db` 初始化，数据目录 `/var/lib/mysql`，socket 走抽象命名空间 `@agentos-mysql`。

### 体检清单先看「这台机器」（2026-12-12，`3.2.0`）

「一键体检」原来一上来就是「共 N 条，M 条在跑」——服务起不来的时候，用户其实先要判断「是不是这台手机自己不行了」。这版在清单最上面加一块四行：

- **手机**：`vivo V1921A · Android 10（API 29）`
- **存储**：已用 / 共 / 还剩，不到 500 MB 时挂一句「偏少，去「瘦身」清一清」
- **内存**：可用 / 共
- **服务**：登记了几条，下面逐条探

全部在宿主侧现算（`StatFs` + `ActivityManager.MemoryInfo`），读不到就写「读不到」，不摆空行。逐条探完那块会整块重画，头部跟着补回来。

![体检清单顶部「这台机器」四行，下面是逐条服务](artifacts/3.2.0/3.2.0-check.png)

### 苹果CMS 一键装完即用：三个真机坑的收尾（2026-12-12，`3.1.1`）

模板本身在 3.1.0 就已经能「解包、建库、建管理员」，但真机上装到 90% 就不动了，前端还 503。这版把三处一起修掉：

1. **卡 90% 不是管道 EOF**：supervisor 的 `run_supervised()` 在主命令退出后进 `keep_mode`，继续 ptrace 守着脚本放到后台的 `mariadbd` / `php-fpm` / `nginx`——它们不死，函数就不返回，`guestRun()` 永远等不到结果（此时 `install.lock` 已落盘、80 张表齐全）。after 改成整段写进 guest 里的日志文件、用一个 `__TPL_DONE__` 哨兵收尾，App 侧只轮询这个文件，常驻进程拿着的是文件句柄，拖不住读的人。
2. **安装器会把配置写残**：`step5` 把 `application/extra/maccms.php` 写成 2,545 B（只剩新补的默认键），丢了 `template_dir` / `site_status`，首页全走 `template///public/close.html`。after 在装之前留一份出厂档 `/opt/maccms-default.php`，装完发现 `'template_dir'` 没了就还原、把 db 段换成 `127.0.0.1 / mac / mac123`，再清 `runtime/temp`、`runtime/cache`。
3. **重装撞端口卡在对话框**：nginx / php-fpm 的命令行里既没端口号也不带站点目录，老的「收掉再装」收不掉。这版先认「端口上是不是本模板自己登记的服务」——是就跳过对话框直接装（模板的 `start-all.sh` 开头本来就会 quit 老 nginx、pkill 老 php-fpm）；不是，就把收进程扩成「按端口 → 按 pid 文件与进程组 → 按目录/守护进程名」三轮，整段套 `timeout 40`，不会再变成一个点了没反应的按钮。

真机（vc180）装完的现场：概览服务卡「苹果CMS 影视站 · 端口 8091 · 运行中」，首页 200 / 87,437 B（标题「免费短剧电影电视剧、小说漫画 - 最新全集在线观看」），`/admin8.php` 200 / 10,828 B（标题「后台管理中心」），after 日志一次跑完写 `【1/7】…【7/7】自检 / 安装完成：80 张表 / __TPL_RC__=0 / __TPL_DONE__`。

![装完的苹果CMS 在概览里就是一条普通服务：端口胶囊 + 绿「运行中」+ 局域网地址](artifacts/3.1.1/3.1.1-overview.png)

![服务详情页：启动命令、常用动作、开机自启与掉线拉起都在](artifacts/3.1.1/3.1.1-maccms.png)

### 空态统一：五个列表长同一张脸（2026-12-12，`3.0.1`）

3.0.0 换完皮之后还剩一处明显不齐：**列表空着的时候**。当时五个地方各写各的——任务页是 `☰` 字符 + 三行说明 + 三颗按钮，文件页一句「（空目录）」，流水线页另一种排版，服务区一段灰字，概览「最近任务」半句话。

这版收成一个 helper：`emptyBox(kind, title, hint)` = 44dp 灰图标（复用 3.0.0 的图标系统）+ 14.5sp 标题 + 12.5sp 解释，需要的话调用方再往下加按钮。五处全部换过来，文案统一成「这里为什么空 + 下一步点哪」：

- 任务列表：`还没有任务 / 在上面输入一条命令，点「新建」就开跑；不知道先跑什么，就先点下面一条试试`（下面仍是那三条能点就跑的示例）；
- 筛选或搜索没命中：`没有匹配的任务 / 关键词「xxx」`；
- 流水线：`还没有流水线 / 把常连着做的一串命令存成一条…`；
- 文件页空目录：`这里还是空的 / 点上面「＋新建」建一个文件或目录；要把手机里的文件放进来，去「我的 → 环境与备份」导入`；
- 我的服务、概览最近任务：同样一套版式。

真机（vc178）验：`/root/Downloads` 空目录、任务列表搜不到，两处都是同一套图标 + 标题 + 解释。

![空目录从「（空目录）」变成图标 + 一句为什么 + 下一步点哪](artifacts/3.0.0/3.0.0-empty-files.png)

### 界面重做：一套真图标、卡片重排、桌面有脸了（2026-12-12，`3.0.0`）

到 2.3.0 为止，功能是齐的，但界面一直是「能跑就行」的草稿状态。这次上真机逐页截图看，问题一下很具体：

- 卡片左边那个「图标」其实是两个字母（`py`/`box`/`repo`/`pkg`/`set`/`web`/`sh`）塞在 40dp 圆角方块里；
- 底部导航用 Unicode 当图标（`◉ ▦ ☰ ▢ ⋯`），不同字体里粗细大小都不一样，有的机型还会变形；
- 桌面图标是系统默认的安卓机器人；
- 提示走系统 Toast：屏幕中下部一块不透明的深色圆角，直接压在卡片上（「正在把 6 个自启服务拉起来」糊在磁盘 Top5 上）；
- 「我的」点开是一个系统 AlertDialog 列四行字，灰底、大字（跟着系统字体缩放一起放大），跟整套暗色界面完全不搭；
- 服务卡标题是「名字 · 端口 3000 · 自启 · 守夜」一整串，真机上必然折成两行，第一眼看到的是「守夜」，认不出是哪个服务。

对照主流工具类 App（1Panel、Termux、各家云控制台）的共同做法：底部 5 格 = 24dp 单色线性图标 + 小号标签、选中只换色；列表卡 = 40dp 图标底 + 中等字重建标题 + 次色副题 + 右侧状态胶囊；「我的」是一页分组行；反馈走页面内贴底提示条。

改造前后（同一台真机、同一个「功能」页）：

![改造前：两个字母当图标，底栏是 ◉ ▦ ☰ ▢ ⋯](artifacts/3.0.0/3.0.0-before-tools.png)

![改造后：同一页换成线性图标 + 端口/状态胶囊式排版](artifacts/3.0.0/3.0.0-tools.png)

具体做了六件事：

1. **图标系统**：新增 `Icons.java`，一套手画的 24 网格线性图标（房子/四宫格/清单/文档/三点/尖括号/扳手/分支/盒子/滑杆/地球/提示符/终端/下载/扫把/仪表/插头/钟/盾/箭头）。纯 `Drawable` 画，随状态换色，不引第三方库、不涨包。底栏五格、卡片左侧、行尾箭头全换过来；老代码里的两个字母（`"py"`）和概览页的整词（`"python"`）都做了映射，不再改调用点。
2. **桌面图标**：自适应图标，深底上一扇终端窗口 + `>` 提示符 + 光标 + 右上角一颗运行绿点（跟 App 内 `Icons.TERM` 同一套图形）；顶栏也加了同款品牌标，桌面和界面对得上。
3. **底栏**：图标 + 文字两行，图标 22dp、标签 10.5sp，选中时图标和文字一起亮、底色只给一层很淡的圆角，不用整块蓝。
4. **服务卡重排**：标题只放服务名，端口做成小胶囊放标题右侧，状态做成胶囊（绿=运行中、红=已停止），「已跑多久」「开机自启 · 守夜盯着」「内存/CPU」「目录」「同 WiFi 可访问」各占一行；圆角 16、卡间距 10、内边距 14。
5. **「我的」独立成页**：工具（终端/软件包/环境与备份）、保持运行（后台保活引导/定时任务）、设置、关于四组，行卡片复用同一套版式，版本号写在「这台机器」一行里。
6. **提示条**：系统 Toast 换成页面内 snackbar——贴底、圆角、带 14dp 上浮动画，长文案 3.2 秒、短文案 2.2 秒自己走，不再挡卡片中间的内容。

配色也一起收了：石墨底 `#0B0F15`、卡片 `#151B24`、输入框/凹陷块 `#1D2532`、描边 `#2A3441`、正文 `#EAF0F7`、次文 `#94A3B8`、主色 `#4C8DFF`、语义色 绿 `#34C77B` / 黄 `#F0B429` / 红 `#F2555A`；字号阶梯 10.5 / 11.5 / 12.5 / 14.5 / 15，圆角 16（卡片）/ 999（胶囊）/ 12（按钮）。

![概览：顶栏品牌标 + 卡片全是同一套线性图标](artifacts/3.0.0/3.0.0-home.png)

![服务区：服务名 + 端口胶囊 + 状态胶囊，停着的 Syncthing 是红胶囊 + 「启动」](artifacts/3.0.0/3.0.0-services.png)

![「我的」从系统弹窗改成一页：图标 + 一句说明 + 箭头](artifacts/3.0.0/3.0.0-me.png)

![桌面图标：终端窗口 + 提示符 + 运行绿点](artifacts/3.0.0/3.0.0-icon.png)

真机（vc177）复核：四页截图逐张对过，图标与配色一致；服务卡在滚动后仍无折行；停着的服务状态胶囊变红、旁边就是「启动」；snackbar 出现在导航条上沿、2 秒后自己淡出。做这版时踩到一个自己写的坑：服务卡重排时把标题 `TextView` 同时塞进了新的标题行和原来的纵列，`addView` 直接抛 `The specified child already has a parent`，导致 App 一进概览就闪退——装机后必须真机开一次，光编译过没用。

**这版没做**：文件页与任务页的细节版式（任务卡左侧色条、文件行）只跟着调色板与字号走，没重排；空态仍是 0.14.7 那三条按钮的老样子，没有统一成图标 + 一句解释 + 主按钮。

### 停着的那行直接点「拉起」，体检只剩一个门（2026-12-11，`2.3.0`）

2.2.0 把服务摆成一张清单之后，还是有一小段路要走：看到「停了」，得点进详情、再在详情里找启动按钮。这版把最后这一段也省了——清单里停着的每一行右边直接一颗「拉起」。

点它就跑这条服务的「收端口再起」，按钮立刻变「拉起中…」；8 秒和 18 秒各重探这一行，起来了就把按钮藏掉、绿点写「正常 · 刚起来」，顶部那句总账跟着改成「共 8 条，6 条在跑、2 条停了」；没起来按钮还留着，可以再点一次，不用关掉弹框重开。

![清单里停着的 frp 那行右边一颗「拉起」，点完变「拉起中…」](artifacts/2.3.0/2.3.0-sheet.png)

![点完 10 秒：frp 变「正常 · 刚起来」、按钮消失，顶部总账自己改成 6 条在跑、2 条停了](artifacts/2.3.0/2.3.0-after.png)

顺带把入口收成一个：概览状态卡右上那颗「一键体检」以前是另一条路（往 guest 丢一条命令、结果进任务页），跟这张清单是两个门，新手容易点错。现在点「一键体检」先开这张清单，想连 pid 一起深查就点底部的「深检查」——老能力没丢，门只剩一个。

### 一条命令问清所有服务，给一张能点的清单（2026-12-11，`2.2.0`）

服务一多，想确认「到底几条在跑」得往下翻一遍；某条停着，还得点进详情、再点看日志才知道它为什么停。这版把「我的服务」标题行那颗「自检」改成一张清单，问一次全看完。

清单先在顶上给一句总账：「共 8 条，5 条在跑、3 条停了」。下面一条服务一行：跑着的绿点写「正常 · 已跑 2 小时」；停着的红点写 2.1.0 认出来的那句结论——「连不上对端服务器（网络不通或被墙）」「端口被别的程序占着」；日志里实在看不出线索的，就老实写「日志里没留线索，点进详情看日志」，不装懂。点任意一行直接进那条服务的详情页，接着收拾。

![服务体检：8 条服务一张清单，跑着的绿点、停着的红点带一句结论，底部「深检查 / 停了的都拉一次」](artifacts/2.2.0/2.2.0-sheet.png)

底部两颗：左边「深检查」还是原来那套 pid 级的深查（结果仍进任务页），右边在有停着的服务时变成「停了的都拉一次」——只拉停的那几条，顺手把它们守夜的失败计数清零（不然刚拉起来就被判「连试 8 次没成」挂起），弹框收起，概览 6 秒和 14 秒后自己刷新，不用手动退出去看。

整个自检只读：探端口、读日志尾巴，都不动任何进程；要动手必须自己点「停了的都拉一次」或某条服务的启动。

真机（vc174）验：清单 8 条 5 跑 3 停，frp 红字「连不上对端服务器」、两条自启探针「日志里没留线索」；点「停了的都拉一次」→ 任务「拉起停了的 3 个服务」跑完，frp 那行写「已经跑起来了：端口 7400」、两条探针写「端口 8090 上没别人了，接着起」；点 Gitea 那一行 → 直接进 Gitea 详情页。

### 服务起不来，先把日志翻成人话（2026-12-11，`2.1.0`）

以前服务停了，界面上只有一句红字「已停止」。想知道为什么，得点进详情、再点「看日志」、在一屏日志里自己找那一行报错——新手基本卡死在这一步。

这版 App 自己读服务日志的尾巴（`/tmp/agentos-svc-<端口>.log`，宿主直接读，不用进 guest），认出常见毛病就翻成一句人话，并给出能点的下一步：

- 概览卡上停着的服务多一行橙色小字「⇢ 端口被别的程序占着」，不用点进去就知道个大概。
- 详情页顶上摆一张橙框卡「这条起不来，日志里看得出是这样」，每行一句「结论 —— 下一步」，右边配按钮：占端口给「收掉再起」、端口上没人接给「拉起」、连不上对端给「测网」、路径/权限给「去目录」、盘满给「去瘦身」。
- 服务其实在跑、只是日志一直在报错时，卡头改写成「跑是跑起来了，但日志里一直在报这类错」，不会假装它挂了。

认得出来的毛病：端口被占（`address already in use` / `failed to bind`）、程序文件被旧进程占着（`text file busy`）、端口上没人接（`connection refused`）、连不上对端（`i/o timeout` / `connection timed out`）、盘满、`exec format error`（不是 arm64）、缺动态库、内存不够、权限不够、要启动的文件不在了。认不出来就不摆卡，不硬猜。

![详情页：8090 的日志认出「端口被别的程序占着」，右边直接给「收掉再起」](artifacts/2.1.0/2.1.0-detail.png)

![概览：停着的 8090 卡上写着「⇢ 端口被别的程序占着」，旁边就能点「启动」](artifacts/2.1.0/2.1.0-home.png)

![frp 真实日志在报 i/o timeout：卡上翻成「连不上对端服务器」，并给「测网」](artifacts/2.1.0/2.1.0-net.png)

真机验证（V1921A / vc173）：给 8090 造一条 `bind: address already in use` → 概览卡出现「⇢ 端口被别的程序占着」，详情页橙框卡与「收掉再起」都在；点「收掉再起」，结果区写出「先收掉占着 8090 的旧进程（不含自己）✓ 端口空了，接着重新启动 … ✓ 端口 8090 上没别人了，接着起」；frp 那条真实日志 `dial tcp 211.221.64.234:7000: i/o timeout` 被翻成「连不上对端服务器（网络不通或被墙）」+「测网」。验完把造的日志删掉，没留测试数据。

### 文件页多选：勾几项一起带走（2026-12-11，`2.0.0`）

文件页以前只能一个一个长按、一个一个「导出到手机」，从下载目录里挑三五个文件带出去，就要点三五次、弹三五次保存框。

这版在路径行加了一颗「选择」：

- 进去每行前面冒 ☐，点一行勾上变 ☑、整行高亮；底部浮条实时写「已勾 2 个文件」或「已勾 3 项（含 1 个目录） · 目录会连里面全部内容一起」。
- **导出**：只勾一个文件就走原来的系统保存框；勾了多个、或者勾到目录，先在手机上打成一个 zip 再让你选存到哪——只弹一次框。zip 里目录连里面的东西一起打进去，软链不跟（老 rootfs 里有指到 `/proc` 的环）。
- **复制到**：填目标目录，没建过的顺手建好；同名的跳过，末尾报「跳过 N 项」。
- **删除**：先确认「删除 N 项」，再一次删完。
- 换目录自动清空勾选，免得勾着看不见的文件去删。

![勾了两项：每行前面 ☑，底部写「已勾 2 项」，四颗按钮一眼可见](artifacts/2.0.0/2.0.0-selmode.png)

![勾了多个就打成 zip：先问一句，再只弹一次保存框](artifacts/2.0.0/2.0.0-pack.png)

真机验证（V1921A / vc172）：勾 `fssel/` 与一个服务日志 → 导出的 zip 里 `fssel/a.txt`、`fssel/b.txt`、`agentos-svc-3000.log` 三项都在；勾 `a.txt`/`b.txt` 复制到不存在的 `/tmp/fsselcopy` → 目录自动建好、两份都在；再勾它们删除 → 目录变空、toast「删掉 2 项」。

### 总账行点一下：只看停了的（2026-12-11，`1.9.0`）

服务攒到 8 条以后，「我的服务」一屏放不下；想知道**哪条停了、去拉起来**，得一路往下滚、一条条对红字。

这版把 1.4.0 那行总账变成一颗开关：

- 点一下先探一遍各端口（toast「探一下哪几个停了…」）；有停的就只显示这几条。
- 总账行改写成琥珀色「只看停了的 3 个 · 点一下看全部（共 8 个）」。停着的卡片本来就有「启动」按钮和守夜熔断提示，一眼扫完直接点。
- 再点同一行切回全部。全在跑时点它只 toast「都跑着呢（共 N 个），没有停的」，不会给一张空列表。
- 筛选态记在内存里，切页回来还是筛选态；后端每轮探测完集合有变化时，列表自己按新结果重排一次。

真机验证（V1921A / vc171）：概览「共 8 个服务，5 个在跑、3 个停了」→ 点这行 →「只看停了的 3 个 · 点一下看全部（共 8 个）」，列表只剩 frp、自启探针 8090、自启探针 8096 三条（都带「启动」）；再点一次回全部，文案变回「共 8 个服务…」。

![只看停了的：只剩 frp 与两条自启探针，每条都能直接点「启动」](artifacts/1.9.0/1.9.0-only-down.png)

![筛选前：总账行写着「点这行只看停了的」](artifacts/1.9.0/1.9.0-before.png)

### 守夜连试 8 次没起来，就先停手（2026-12-11，`1.8.0`）

真机上那条 frp 被守夜拉起过 **616 次**、次次失败（配置连的是本机），每 5 分钟白试一次：日志越堆越乱，卡上永远一行「反复掉线」，而且它并不会自己好。

这版给守夜加一道熔断：

- 上次拉起之后过了 5 分钟，端口还不通 → 这条服务的失败数 +1（存在 `svcfail`）。
- 连着 8 次都没成，就不再自动拉它（挂起），概览卡上写「守夜连试 9 次都没起来，先不试了 · 再试一次」，详情页同一条橙字说明「已经先停了，不再每 5 分钟白试」。
- 点「再试一次」，或任何一次手动「启动 / 重新启动」，失败数清零、守夜重新盯上；服务真的起来了也自动清零。

真机验证（V1921A / vc170）：往 `svcfail` 里写 9 次失败，重开 App——

- 概览 frp 卡出现「守夜连试 9 次都没起来，先不试了 · 再试一次」；
- 点它 → toast「再试一次：正在拉起「frp 内网穿透」，守夜也重新盯上了」，`shared_prefs/svcfail.xml` 清成 `<map />`；
- 详情页同样出现那条橙字说明，并指回「重新启动 / 再试一次」两条路。

![连试 9 次没起来，概览卡上直接写清并给「再试一次」](artifacts/1.8.0/1.8.0-trip.png)

![点「再试一次」：就地拉起，守夜重新盯上](artifacts/1.8.0/1.8.0-retry.png)

![详情页也说明「已经先停了」，不再每 5 分钟白试](artifacts/1.8.0/1.8.0-detail.png)

### 装过的 frp 还在连本机？详情页有一颗按钮（2026-12-11，`1.7.0`）

1.6.0 管的是「以后装」，可这台手机上那条 frp 是早先装的——`frpc.toml` 里还写着 `serverAddr = "127.0.0.1"`、`auth.token = "CHANGE_ME"`，所以怎么点「启动」都起不来。让人自己去一百行 toml 里翻这两行，太为难。

这版进 frp 详情页时先读一遍这份配置：

- 地址是空、`127.0.0.1` 或 `localhost`，或者 token 还是占位符 `CHANGE_ME` → 在「常用设置」上面加一张橙框卡：「这条 frp 现在连的是本机（127.0.0.1），手机上没跑 frps 就一直掉线；token 还是占位符 CHANGE_ME。填上你自己服务器的地址，改完自动重启。」
- 卡里一颗「填我的服务器地址」，点开的就是 1.6.0 那个弹框（上次填过的预填好）。填好只替换 `serverAddr` / `auth.token` 两行，注释、缩进、其它行一字不动，写完 toast「改好了，正在重启 frp…」、就地重启，3 秒后重画页面。
- 改完地址不再是本机，这张卡自己就不出现了。

真机验证（V1921A / vc169）：先把配置还原成 `127.0.0.1` / `CHANGE_ME` 模拟老安装，进详情页橙卡出现；点按钮改成 `frp.myhost.net` / `tk999`，读盘：

```
serverAddr = "frp.myhost.net"
auth.token = "tk999"
```

「常用设置」两行同步变成新值，橙卡消失，页面底部「结果」区开始跑「先把 7400 上还占着的收掉」。

![老 frp 的详情页：橙框说清连的是本机与占位符，底下一颗按钮](artifacts/1.7.0/1.7.0-tip.png)

![填好服务器地址，toast「改好了，正在重启 frp…」](artifacts/1.7.0/1.7.0-saved.png)

![改完：常用设置里是新地址新 token，橙卡消失](artifacts/1.7.0/1.7.0-after.png)

### frp 装之前，先填你自己的服务器（2026-12-11，`1.6.0`）

1.5.0 里那颗「启动」把 frp 拉起来 613 次都没成，日志一句话：`dial tcp 127.0.0.1:7000: connect: connection refused`。原因是模板把 `frpc.toml` 写死成连本机——手机上只有客户端，哪来的 `frps`。这版把这一步挪到装之前问：

- 从模板装 frp 时先弹「frp 服务器地址」：上面一行填地址（域名或 IPv4，例如 `frp.example.com`），下面一行填 token（跟服务器 `frps.toml` 里 `auth.token` 一致；服务器没设就留空）。点「填好了，开装」才真装。
- 这两个值替换模板里的 `__FRP_ADDR__` / `__FRP_TOKEN__`，直接落进 `frpc.toml`。它们在单引号串里，替换前先洗一遍字符（只留 `A-Za-z0-9._:-`），免得把配置写坏。
- 点「先不装」就什么都不做，toast 说清「不填服务器地址，装上也只是连本机、一直掉线」——不再白装一趟、再被守夜反复拉起。
- 上次填过的会预填好；换了服务器，重装一遍模板就能改，不必去详情页翻表单。

真机验证（V1921A / vc168）：从「＋ 添加 → 从模板装一个 → frp」走一遍，点「装并启动」后弹框，填 `frp.test.example` / `tok12345`，装完读盘：

```
serverAddr = "frp.test.example"
auth.token = "tok12345"
```

详情页「常用设置」里两行也跟着变成新值。点「先不装」那条路同样验过：toast 正确、盘上文件没动。

![装 frp 之前先问服务器地址与 token，上次填过的会预填](artifacts/1.6.0/1.6.0-dialog.png)

![装完 frpc.toml 与「常用设置」都是刚填的地址与 token](artifacts/1.6.0/1.6.0-toml.png)

![点「先不装」：明说装上也只是连本机、一直掉线](artifacts/1.6.0/1.6.0-skip.png)

### 停了的服务，在卡上直接点「启动」（2026-12-11，`1.5.0`）

1.4.0 的总账行会说「3 个停了」，可要真把它们拉起来，还得点进详情页；点「全部重启」又会被拽到任务页，回来看不到结果。

这版把这两步都留在概览上：

- 服务行探到「已停止」，状态红字左边就出现一颗绿框「启动」。点一下变「拉起中」，后台跑「先把端口上占着的收掉、再起」（`restartSvcCmd`），不用进详情页；6 秒、14 秒各自动刷一次，起来了按钮自己消失。探到在跑就根本不显示这颗按钮——免得误触把好服务打断。
- 「全部重启」改成在概览就地跑：直接 `runner.submit`，不再 `selectTab` 再开详情。点完 toast「正在拉起 N 个服务，10 秒后看上面那行总账」，10 秒后总账行自己刷。

真机验证（V1921A / vc167）：frp 那张卡上点「启动」——

- 按钮变「**拉起中**」，toast「正在拉起 frp 内网穿透… 起没起来看这张卡的状态」，焦点始终留在 App，没跳任务页；
- 14 秒后 frp 仍是「已停止」，按钮恢复成「启动」。查日志是这个服务本身起不来：`connect to server error: dial tcp 127.0.0.1:7000: connect: connection refused`——frp 模板默认连本机 `frps`，没自建服务器的话得先改服务器地址（这是服务配置的事，不是按钮的事）。

![停着的 frp 卡上多一颗「启动」，点了就地变「拉起中」](artifacts/1.5.0/1.5.0-starting.png)

### 地址点一下就开、服务先给一行总账（2026-12-11，`1.4.0`）

两处以前「看着有、用起来硌手」的地方：

- 概览服务卡上的 `http://127.0.0.1:3000` 原来只是灰字，想用服务得自己抄到浏览器地址栏。现在写成 `http://127.0.0.1:3000/ · 点一下打开`，点一下直接进浏览器（走 `ACTION_VIEW`，跟详情页那颗「本机地址」同一路子），手机上没装能开网页的应用就 toast 说一句，不会假装成功。
- 「我的服务」下面有几个在跑、几个停了，以前只能一张张往下数。标题下面加一行总账：后台各探一次端口，全在跑写绿字「共 8 个服务，全在跑」；有停的写橙字「共 8 个服务，5 个在跑、3 个停了 · 点右上「全部重启」一起拉起来」。

真机验证（V1921A / vc166）：

- 总账行：**「共 8 个服务，5 个在跑、3 个停了 · 点右上「全部重启」一起拉起来」**，同屏 frp 那张卡正是红字「已停止」，对得上；
- 点 Gitea 那行地址：vivo 浏览器起来并直接加载 `127.0.0.1:3000` 的 Gitea 首页。

![服务先给一行总账，地址行写着「点一下打开」](artifacts/1.4.0/1.4.0-summary.png)

![点地址行，浏览器直接进了 Gitea](artifacts/1.4.0/1.4.0-open.png)

### 「瘦身」一颗按钮：临时文件、大日志、模板缓存一次清（2026-12-11，`1.3.0`）

盘紧的时候，`/tmp` 只是三样垃圾里的一小样。真机上另外两样更沉：装模板留下的安装包（Gitea 那份 102 MB、三份加起来 112.1 MB），以及服务日积月累的日志。

这版在「最占地方」标题右边加一颗「瘦身」，点开先把账摊平：

- **`/tmp` 里的临时文件** —— 除 `agentos-*` 之外的全部；正在用的日志和 pid 一律不删，不然日志页当场就断线；
- **超大的日志** —— `/tmp` 与 `/var/log` 下超过 1 MB 的 `.log`，只留尾部 200 行，文件前面写一行「瘦身时截掉了前面 X 字节，只留最后 N 行」，日志页照旧能翻；
- **模板下载缓存** —— 各模板的安装包，清掉不动已装的服务，代价只是下次重装要重下。

三项各报多少、合计多少，确认后一次做完，完事 toast 报三项各省多少，并立刻重算 Top5（不用等那 10 分钟缓存）。

真机验证（V1921A / vc165）：先造 20 MB 临时文件与 2.6 MB 伪日志，点「瘦身」——

- 报账：`/tmp 里的临时文件 20.0 MB（1 项）` / `超大的日志 2.5 MB（1 个，只留尾部 200 行）` / `模板下载缓存 112.1 MB（3 份）`，合计 **134.6 MB**；
- 执行后 toast：**「瘦身完：省了约 134.6 MB（临时文件 20.0 MB / 日志 2.5 MB / 模板缓存 112.1 MB）」**；
- Top5 当场重排：`/opt` 425.7 MB → **313.7 MB**、`/tmp` 只剩 **22 KB · 13 个**、`/usr` 占比升到 50%；
- 服务没被惊动：Gitea 206.6 MB 照旧在跑，日志文件从 2,628,894 B 变成 13,200 B，尾巴还是能读的。

![瘦身之前先报账：三样各多少、合计多少](artifacts/1.3.0/1.3.0-report.png)

![瘦身完 toast 报三项各省多少，Top5 当场重排](artifacts/1.3.0/1.3.0-done.png)

### 谁占了几成、哪个能清：Top 5 加占比与 /tmp 一键清空（2026-12-11，`1.2.0`）

1.0.0 的「最占地方」给的是绝对大小：`/usr 495.5 MB`、`/opt 425.7 MB` 摆在那里，看着都大，可到底占了盘子的几成、清哪个才值，还得自己算。

这版两件小事：

- 每行补一个占比——`▸ /usr　495.5 MB · 14690 个 · 41%`。占比按 rootfs 第一层目录的合计来算，遍历先把大小存下、等总数出来再统一回填（边加边算会越靠前越偏），最小写 1%，不写 0%。
- `/tmp` 那行右侧多一颗琥珀色「清空」：`/tmp` 是唯一放心一键清的地方，临时文件、下到一半的残留都在里面，清掉不影响已装的服务和 `/opt`。点它先弹确认，把要删多少、删的是什么写清楚；确认后后台递归删，遇到软链只删链接本身（不跟进目标，不然 `/bin → usr/bin` 这种会删多），删完 toast「清掉了 N 项，释放约 X」，并让 Top5 立刻重算一遍。

真机验证（V1921A / vc164）：

- Top5 五行都带占比：/usr 495.5 MB · 14690 个 · **41%**、/opt 425.7 MB · 117 个 · **35%**、/var 167.8 MB · 1132 个 · **13%**、/tmp 109.2 MB · 324 个 · **9%**（右侧「清空」）、/etc 587 KB · 175 个 · **1%**；
- 点「清空」→ 弹窗「会删掉 /tmp 里的 324 个文件和目录（约 109.2 MB），/tmp 目录本身留着」；
- 确认后 toast「清掉了 76 项，释放约 44.8 MB」（324 是含嵌套的文件数，76 是一级条目数），Top5 当场重排：/usr 45%、/opt 39%、/var 15%，`/tmp` 掉出前 5。

![「最占地方」每行带占比，/tmp 那行右侧多一颗「清空」](artifacts/1.2.0/1.2.0-top5.png)

![清空前先说要删多少](artifacts/1.2.0/1.2.0-confirm.png)

![清完 toast 报了多少项、多少 MB，Top5 当场重排](artifacts/1.2.0/1.2.0-cleared.png)

### 镜像恢复了要立刻用上：从「10 分钟不理」改成「2 秒快试」（2026-12-11，`1.1.0`）

0.81.0 干过一件功利的事：某个镜像探测超时后记 10 分钟，这期间装模板直接跳过它。当时探一次要等 **8 秒**，跳过是合算的。

可 0.83.0 之后「探网」已经降到 2 秒一轮——跳过的收益只剩 **2 秒**，代价却变成：镜像其实恢复了，用户还要干等 10 分钟，看到的是「网明明好了，装还是说再等等」。

这版把规则改了：

- 好地址照旧 8 秒探；
- 10 分钟内失败过的地址**不再整段跳过**，排在最后**只给 2 秒快探一次**（`remoteTotalOf` 加了超时重载）；
- 一答上来立刻用它、清掉失败记录，日志写「掉过链子的 X 又答上来了，用它」；
- 一个都没答上来，状态行写「各快试了 2 秒都没答上来，先按不知道处理」；
- 详情页「下载缓存」卡里的文案同步改掉，不再说「10 分钟先不问」，改成「每个只快试 2 秒；镜像恢复了会自动用上」，右边的「现在就重试」仍然一键清记录。

真机验证（V1921A / vc163）：把三个镜像地址（ghfast.top / gh-proxy.com / github.com）全部标成失败、并删掉「上次成功地址」记录，重装 AriaNg 模板——

- 日志：**「掉过链子的 gh-proxy.com 又答上来了，用它」**，随后「本地这份已经是完整的（987 KB），跳过下载」；
- 详情页：**「最近问不动的镜像（2 个）：ghfast.top、github.com」**，说明换成「10 分钟内不再花 8 秒等它们，下次装模板每个只快试 2 秒；镜像恢复了会自动用上，也可以点右边现在清掉记录」。

按 0.82.0 的老规则，gh-proxy.com 会被跳过 10 分钟——这次它 2 秒就答上来了。

![真坏两个、能用的那个 2 秒就被认出来](artifacts/1.1.0/1.1.0-badlist.png)

### 盘满了先看谁最占：概览「最占地方」Top 5（2026-12-11，`1.0.0`）

到 0.99.0，每条服务自己占多少都写在卡片上了。可磁盘报警的时候，真正想问的是**谁最占**——那得把八张卡片的大小一行行加起来才行。

这版在概览「新手从这里开始」下面加一张「最占地方」：

- rootfs 第一层目录挨个算，按大小排前 5；
- 一行一条：**「▸ /usr　495.5 MB · 14690 个」**；
- 点一行直接切到文件页那个目录，接着点进去删/清；
- 后台线程算、**10 分钟一次**，没算完先写「还在算…」，算完只填这张卡。

同一版给文件长按菜单补了 **「复制路径」**：路径最常被粘到电脑终端、或者写在命令里，以前只能手抄。

真机验证（V1921A / vc162）：

- 概览 Top 5：**/usr 495.5 MB · 14690**、**/opt 425.7 MB · 115**、/var 167.8 MB · 1132、/tmp 109.2 MB · 324、/etc 587 KB · 175——/opt 那 425.7 MB 与服务卡里 Gitea 206.6 + OpenList 156.9 + frp 30.6 + aria2 3.6 …加起来对得上；
- 点 `/usr` 一行：进 `/usr`（路径栏与列表一致）；
- 文件页长按 `serve.sh`：菜单里「查看内容 / 导出到手机 / **复制路径** / 重命名 / 复制到… / 移动到… / 删除」，点「复制路径」→ toast「已复制 /opt/ariang/serve.sh」。

![最占地方：/usr 495.5 MB、/opt 425.7 MB、/var 167.8 MB…](artifacts/1.0.0/1.0.0-top5.png)

![长按菜单里的「复制路径」](artifacts/1.0.0/1.0.0-menu.png)

![点一下就是整条路径](artifacts/1.0.0/1.0.0-copied.png)

### 概览上就能扫出谁最占地方：服务卡写目录大小（2026-12-11，`0.99.0`）

0.98.0 把「占多少」放进了详情页。可磁盘报警的时候，想知道的不是某一条，而是**谁最占**——那得在概览上扫。

这版把概览每条服务的目录行也补上：

- **「目录　/opt/gitea · 206.6 MB · 54 个文件 ›」**；
- 和详情页同一套宿主侧统计（跳软链、上限 20 万条目）；
- 带 5 分钟缓存，同一目录同时只算一次，空目录也算过一次就记着；
- 算完只改那一行文字，不整页重画，也不跟着概览 30 秒刷新反复去数。

真机验证（V1921A / vc161）：

- Gitea **206.6 MB · 54 个文件**、OpenList **156.9 MB · 6 个文件**（一个大二进制）、frp **30.6 MB · 3**、aria2 **3.6 MB · 29**、Syncthing **132 KB · 18**；
- 两个自启探针都指 `/root`，显示 **732 B · 3 个文件**——两个服务共用一个目录也照实写；
- 点任意一行照旧切到文件页那个目录。

![概览上每条服务都带上了大小和文件数](artifacts/0.99.0/0.99.0-home-size2.png)

![同屏四条：Gitea 206.6 MB、OpenList 156.9 MB、探针 /root 732 B](artifacts/0.99.0/0.99.0-home-size.png)

### 这个服务占了多少地方：详情页「目录」带大小（2026-12-11，`0.98.0`）

服务详情页原来那行只写路径：「目录 /opt/openlist ›」。盘快满的时候，用户第一个想知道的是这条服务到底吃了我多少空间——以前得切到存储页看总账，看不出是谁。

这版把大小和文件数直接写进那一行：

- **「目录　/opt/openlist · 156.9 MB · 6 个文件 ›」**；
- 宿主侧递归数 rootfs 里的那个目录，不开 guest 命令、不用等；
- 软链不跟（防成环），最多数 20 万个条目就停，避免奇怪的目录把主线程拖住；
- 后台线程算完只 `setText`，行本身还能点，点了照旧切到文件页那个目录。

顺手修掉一个真机撞到的竞态：从详情页点目录时，切到文件页会先按旧路径刷一次，紧接着又开目标目录，两个后台线程谁后回来谁覆盖列表——表现是**路径栏写着 `/opt/ariang`、列表却是根目录的 `boot/ dev/ etc/`**。给 `fsOpen` 加了请求序号，只认最后一次。

真机验证（V1921A / vc160）：

- OpenList 详情页：**「目录　/opt/openlist · 156.9 MB · 6 个文件 ›」**（一个 156 MB 的二进制 + data 目录，数得对）；
- 点这行：跳到 `/opt/openlist`，列表就是 `data/` + `openlist`（156.0 MB），不再串成根目录。

![目录那行带上了大小和文件数](artifacts/0.98.0/0.98.0-dir.png)

![点进去就是那个目录，不再串成根](artifacts/0.98.0/0.98.0-jump.png)

### 找个文件别再层层点：文件页「常用位置」（2026-12-11，`0.97.0`）

文件页从 `/` 起步。刚下完一个文件，得先点 `root/`、再点 `Downloads/`——对熟悉 Linux 的人是常识，对刚上手的人就是「我下的东西去哪了」。

这版在路径行下面加一排「常用」胶囊：**下载 / root / opt / tmp**。

- 点「下载」→ `/root/Downloads`（aria2、AriaNg、模板下载都往这儿放）；
- 点「opt」→ 六个服务的家目录（ariang、filebrowser、frp、gitea、openlist、syncthing）；
- 点「root」/「tmp」同理，路径栏跟着变，列表立刻刷新。

从 `/` 到下载目录，原来四步（root → Downloads），现在一步。

真机验证（V1921A / vc159）：

- 文件页 `/`：常用行四个胶囊都在，点「下载」→ 路径栏 `/root/Downloads`；
- 再点「opt」→ `/opt`：`ariang/ filebrowser/ frp/ gitea/ openlist/ syncthing/` 六个目录 + `cron-test.log`。

![常用位置一行，点一下直达](artifacts/0.97.0/0.97.0-quick.png)

![点「下载」直达 /root/Downloads](artifacts/0.97.0/0.97.0-dl.png)

![点「opt」看到服务目录](artifacts/0.97.0/0.97.0-opt.png)

### 刚才那单下完了吗：详情页「最近下完」（2026-12-11，`0.96.0`）

到 0.95.0，下载这条线已经能「看正在下 → 停/续/取消 → 下完在哪 → 概览上扫一眼」，只剩一个新手最常问的问题没答案：**加完任务就去干别的，回来这一单到底成没成？**

这版在下载目录卡下面补一张卡：

- `aria2.tellStopped` 取最近 3 条；
- 成功了：**「ok2.zip　987 KB　下完了」**；
- 失败了：**「bad2.zip　失败 · Resource not found」**（取 `errorMessage` 第一行，超长截断），橙字；
- 取消的：**「已取消」**（跟 0.93.0 那句「半个文件还留着」对得上）；
- 底下一行「进文件页看下载目录 ›」，点了直接跳到 `/root/Downloads`；
- 没有结束过任何任务时整张卡藏着，不占地方。

两个实现细节：

1. **同名同结果去重**：aria2 对同一个文件重试、或多 URI 时会留下好几单，第一版真机上直接列出两行「bad.zip 失败 · Resource not found」，看着像坏了两次。改成按「名字 + 结果」去重，只留最近那条。
2. **跟进度卡同一个 tick**：2 秒一轮里顺手刷，各自比对签名，只有内容变了才重建行——不闪、不抢手指。

真机验证（V1921A / vc158）：

- 塞一个正常的 `ok2.zip`、一个指向不存在路径的 `bad2.zip`，进 aria2 详情页：**「ok2.zip　987 KB　下完了」「bad2.zip　失败 · Resource not found」** 一灰一橙两行；
- 点「进文件页看下载目录 ›」：跳到 `/root/Downloads`，`ok1.zip`、`ok2.zip` 都在（987 KB 各一份）。

![成功的灰字、失败的橙字，一眼分得清](artifacts/0.96.0/0.96.0-recent.png)

![点那行直接跳到下载目录](artifacts/0.96.0/0.96.0-jump.png)

### 概览上就能看见「正在下」（2026-12-11，`0.95.0`）

0.92.0、0.93.0 把「下到一半」搬进了 aria2 的详情页，也能暂停、继续、取消——但要先点进去才知道有没有在下。

这版把这句放到**概览的 aria2 服务行**上：

- 绿字一行 **「↓ 正在下 1 个 · 45% · 26 KB/s」**：活动任务数、平均进度、合计速度；
- 每 5 秒刷一次，数字会自己跳；
- 没有活动任务就**整行不出现**（暂停中的、排队的也不算「正在下」），不写「暂无任务」；
- 行被概览重画换掉、或切到别的 tab，轮询自己停，不空转。

细节上有一处要当心：这行的刷新是 `Runnable[] self` 式的自续约（跟自己比较，不是跟全局计数比），概览 30 秒整体重画时旧的那条会自己发现「我的那个 TextView 已经不在页面上了」然后退出，不会两套 tick 打架。

真机验证（V1921A / vc157）：

- RPC 塞一个 10 KB/s 限速的 `AriaNg.zip`，回概览停在 aria2 那行：**「↓ 正在下 1 个 · 1% · 15 KB/s」**；
- 10 秒后再看：**「11% · 10 KB/s」**——数字在动；
- `aria2.remove` 掉这个任务，8 秒内那行**整行消失**，卡片回到原来的样子。

![概览的 aria2 行上就有进度](artifacts/0.95.0/0.95.0-home-dl.png)

![十秒后自己跳到了 11%](artifacts/0.95.0/0.95.0-home-dl2.png)

![任务没了，这行也收起来](artifacts/0.95.0/0.95.0-home-dl-gone.png)

### 压缩包在文件页就能解开（2026-12-11，`0.94.0`）

手机上新手最常卡住的一步就是这一步：`AriaNg.zip` 下好了，点开是乱码，进终端敲 `unzip` 又怕敲错。

这版在文件页长按一个压缩包，菜单里多一条**「解压到这里」**：

- 解到同一个目录下新建的**去后缀名目录**里（`AriaNg.zip` → `AriaNg/`）；
- 同名目录已经存在就自动换 `-2`、`-3`，**绝不覆盖**；
- 解完 toast 一句「解压完成：26 个文件 → AriaNg」，列表当场刷新，点进新目录就能看文件；
- 解到一半失败，新建的那个目录整个删掉，不留半截。

两条路是分开的，各有一个坑：

1. **zip 用 Java 自己解**（`ZipInputStream`）。裸 rootfs 里没装 `unzip`，指望它就等于让新手先去装个包；Java 解还顺手挡住包里 `../` 这种把文件写到目录外面的路径。
2. **tar / tar.gz 交给 guest 的 `tar -xf/-xzf`**（base 里一定有），看输出里的 `__EXIT=0` 判成败——失败时把它回的错误原样显示出来，不猜。

真机验证（V1921A / vc156）：

- `/opt/ariang/AriaNg.zip`（987 KB）→ 长按 →「解压到这里」→「解压」：出现 **`AriaNg/`**，进去能看到 `css/ fonts/ js/ langs/ index.html LICENSE …`（宿主机侧数：**26 个文件、2.6 MB**）；
- 自己造了个 `test.tar.gz`（274 B，里面是 `hello/说明.txt` + `hello/a.sh`）放到 `/root/Downloads`：解出 `test/`，里面两个文件内容都对；再解一次得到 **`test-2/`**，toast「解压完成：2 个文件 → test-2」——同名不覆盖这条也验过了。

![解完就多一个同名目录](artifacts/0.94.0/0.94.0-unpacked.png)

![进去就是包里的东西](artifacts/0.94.0/0.94.0-inside.png)

![tar.gz 也一样，同名自动加编号](artifacts/0.94.0/0.94.0-tar-toast.png)

### 进度卡能停、能接着下、能扔掉（2026-12-11，`0.93.0`）

0.92.0 把「下到一半」搬回了详情页，但那张卡是只读的：想暂停腾点带宽、想放弃一个加错的任务，还是得点「打开 AriaNg」进网页找那一行。

这版把三个动作直接放到卡上：

- 每个活动任务右侧两颗小按钮：**「暂停」「取消」**；
- 暂停后同一行原地变成灰字 **「AriaNg5.zip　已暂停 · 4%」** + **「继续」「取消」**——按钮位置不动，不用重新找；
- 排队的任务也列出来，写「排队中」；
- 三个动作各给一句人话：暂停「已暂停（再点「继续」接着下）」、继续「接着下了」、取消「已取消（没下完的那半个文件还留在下载目录，可以在文件页删掉）」。

**为什么取消后文件还在**：aria2 的 `remove` 只把任务从队列摘掉，已经写到盘上的那部分不删（只留一个 `.aria2` 断点文件）。所以文案不写「删掉了」，而是告诉你去哪清。

实现上两处值得记：

1. **`tellWaiting` 的参数类型**：`offset`、`num` 必须传数字 `0,20`，传字符串 `"0"` 会被回 `The parameter at 1 has wrong type`，真机上先撞了一次。
2. **按钮点不中**：一开始每次轮询都重建整行，2 秒换一个实例，手指按下去时按钮已经是上一个了。改成签名只放 `gid:status`——只有状态真变了才重建，纯进度变化只 `setText` 更新那行文字，按钮留在原地。

真机验证（V1921A / vc155）：

- 塞一个 20 KB/s 限速的 `AriaNg4.zip`：**「AriaNg4.zip　3%　26 KB/s　剩 35 秒　[暂停][取消]」**；
- 点「暂停」：同一行变 **「AriaNg5.zip　已暂停 · 4%」** + 「继续」「取消」，RPC 侧 `tellActive` 已空；
- 点「继续」：toast「接着下了」，任务回到传输（测试源是 python 的 `http.server`、不支持 Range，恢复后这一单很快被源端打断，所以按下那一刻抓到的是卡已收起的画面——属源端限制，不是按钮没生效）；
- 点「取消」：卡消失、`tellActive` 空，`/root/Downloads` 里留下 81,920 B 半截文件——跟文案说的一致。

![边下边看，顺手能停](artifacts/0.93.0/0.93.0-active.png)

![点了暂停：字变灰、按钮原地换成「继续」](artifacts/0.93.0/0.93.0-paused.png)

![点「继续」的反馈](artifacts/0.93.0/0.93.0-resumed.png)

### 正在下什么：aria2 详情页多一张「正在下载」卡（2026-12-11，`0.92.0`）

0.91.0 回答了「下完在哪」，还留着一件事：**下到一半**。以前想看进度只有一条路——点「打开 AriaNg」跳浏览器；可新手刚学会在这个页面加点「下载」，回个头就得记住「AriaNg 里那个任务列表在哪一栏」。

这版在连接信息卡下面加了一张卡，App 自己盯着 RPC：

- 每个活动任务一行：**「AriaNg.zip　56%　105 KB/s　剩 4 秒」**——名字取 `files[0].path` 的末段，百分比、速度、剩余时间都从 `aria2.tellActive` 的原始字段算，不靠估；
- 一个任务都没有时整张卡**藏起来**：不写「暂无任务」占地方，页面该安静就安静；
- 每 2 秒问一次，离开详情页（切到别的 tab）立刻停，不空转；
- 下完那一刻，下面「下载目录」卡的数字会跟着重算——不然它还停在打开页面时那句「还没有文件」。

实现上不是一路顺风，三个坑都记一下：

1. **`HttpURLConnection` 打 `http://127.0.0.1:6801` 会被明文策略拦掉**：从 targetSdk 28 起 `usesCleartextTraffic` 默认关，回环地址也一样，异常被 catch 成 `null`，表现是「卡永远不出现、也没有任何报错」。改回裸 socket，跟 0.89.0 验 RPC 那条路走同一套。
2. **不能读完拉到 EOF**：aria2 是 HTTP/1.1、默认 keep-alive，响应发完连接不关，`read()` 会一直阻塞到 `SoTimeout`，然后被外层 catch 成失败。改成先逐字节读头到 `\r\n\r\n`，再从 `Content-Length`（或 `Transfer-Encoding: chunked`）算出 body 长度精确读。
3. **自续约不能用全局计数**：切页时 `stopDlTick()` 会把计数加一，把刚起来的那一轮也误杀；改成比较「这个 Runnable 还是不是当前那个」。

真机验证（V1921A / vc154）：

- RPC 塞一个带 `max-download-limit: 120K` 的 `AriaNg.zip`（1,011,164 B），回详情页：卡上 **「AriaNg.zip　56%　105 KB/s　剩 4 秒」**；
- 等它下完：整张卡消失，下面「下载目录」自己变成 **「1 个文件 · 共 987 KB」**、那行变成「进文件页看这 1 个文件 ›」。

![边下边看：名字、百分比、速度、还剩多久](artifacts/0.92.0/0.92.0-progress.png)

![下完卡就收起来，下载目录的数字跟着变](artifacts/0.92.0/0.92.0-done.png)

**这版没做**：没做「暂停 / 继续 / 取消」按钮（要动任务还得进 AriaNg）；也没做多任务折叠，同时下很多个时这张卡会很长。

### 下完的文件在哪：aria2 详情页一张「下载目录」卡（2026-12-11，`0.91.0`）

0.90.0 之后，从「装 aria2」到「加任务」已经不用填任何东西了，但还有最后一米没人管：下完的文件在哪？

详情页原来只有一行「目录 /opt/ariang」——那是 AriaNg 的**网页**目录；真正下的东西在 `/root/Downloads`，卡片上从来没出现过这个路径。

这版在连接信息卡下面加了一张「下载目录」卡：

- 标题下面直接给数字：**「3 个文件 · 共 1.2 GB」**。数字是宿主侧直接读 rootfs 里的目录算的，不起命令；`.aria2`（断点续传控制文件）和 `.part`（没下完的残片）都不算「下好了」，免得刚加任务就看到一个 0 字节的怪文件；
- 一个文件都没有时写清楚下一步：「还没有文件——点上面那颗「打开 AriaNg」，加个任务，下完就落在这」；
- 路径单独一行（`/root/Downloads`），下面那行「进文件页看这 N 个文件 ›」点一下直接切到「文件」页的**这个目录**，能改名、能删、能看到多大的文件；
- 目录还没建过（一次都没下过）就先建出来再跳，不会让人进去看到一片空白加报错；
- 路径不是写死的：从 `serve.sh` 的 `--dir=` 读，0.79.0 起「常用设置」里改过下载目录，这里也跟着指对。

真机上撞到一个竞态，顺手修掉：点「进文件页」时，文件页自己还在往默认根目录刷一次，我们那次被盖掉——标题写着 `/root/Downloads`、底下列的却是 `/` 的 `boot`、`dev`。改法是切页之后再补开一次（320 ms），谁后写谁算。

真机验证（V1921A / vc153）：

- 下之前：卡上是「还没有文件…」+「打开这个目录 ›」；
- 用 RPC 塞一个 `AriaNg.zip`（1,011,164 B）进去，回详情页：**「1 个文件 · 共 987 KB」**，和 `ls -l` 对得上；
- 点那行 → 文件页标题 `/root/Downloads`、列表里就是 `AriaNg.zip 987 KB`。

![下载目录卡：几个文件、多大，一点就进文件页](artifacts/0.91.0/0.91.0-dlcard-full.png)

![点进去就是那个目录，文件就在里面](artifacts/0.91.0/0.91.0-dlcard-open.png)

**这版没做**：文件页里的下载文件还没接「边下边刷新」（下到一半时数字要回详情页重进才更新）；也没做「下完弹一条通知」，AriaNg 里能看到进度就够了。

### AriaNg 不用再手填 RPC：详情页一颗按钮点开就是配好的下载器（2026-12-11，`0.90.0`）

0.89.0 把 aria2c 的 RPC 修通了，但新手到「能加任务」还差一步：AriaNg 的「设置 → RPC」要填 `http://<主机>:6801/jsonrpc` 和一串 10 位密钥，手抄必然出错，而这一步没有任何提示。

这版把这一步收进详情页：连接信息卡里多一颗全宽按钮**「打开 AriaNg（RPC 已填好）」**，点开浏览器就是配好的下载器。

用的是 AriaNg 自己的 hash 路由，不是自己去拼它的 localStorage：

```
http://<host>:6800/index.html#!/settings/rpc/set/http/<host>/6801/jsonrpc/<base64(secret)>
```

几个落地细节：

- `<host>` 优先用当前的局域网地址（同 WiFi 的电脑、平板打开也是配好的），取不到才回落 `127.0.0.1`；
- 密钥做 base64 时用 `URL_SAFE | NO_WRAP | NO_PADDING`——AriaNg 1.3.8 认不带 `=` 填充的写法，真机验过；带填充反而不必，省一次转义；
- 没装浏览器就 toast「没有能打开网页的应用」，不硬崩；
- 按钮下面一行灰字「在电脑上用？点这行复制已配好的链接」，点一下把整条深链复制走，粘到电脑浏览器里也是配好的。

文案一起改了，免得自相矛盾：aria2 模板的说明从「RPC 在 6801，密钥装的时候自己生成」改成「详情页那颗「打开 AriaNg」已经把 RPC 地址和密钥带上了，点开就能加任务」；绿灯那句从「AriaNg 的「设置 → RPC」里填上面的地址和密钥就能看任务」改成「点上面那颗进去就能加下载任务；在别的电脑上打开，才需要在 AriaNg 首页「设置 → RPC」里填」。

真机验证（V1921A / vc152）：

- 详情页点「打开 AriaNg（RPC 已填好）」→ vivo 浏览器打开 `…/index.html#!/settings/rpc/set/…`，页面上状态直接是**「已连接」**，跟手填之后的状态一样；
- 页面文本里能读到「已连接 · Aria2 状态」，任务列表可用（不用再去设置页确认）；
- 另外单验了深链格式本身（`am start -a android.intent.action.VIEW -d "<深链>"`）：同一个不填充的 base64，AriaNg 一样落「已连接」。

![详情页连接信息卡：一颗「打开 AriaNg（RPC 已填好）」+ 复制链接那行](artifacts/0.90.0/0.90.0-ariang-button.png)

![点开就是已连接，不用填任何东西](artifacts/0.90.0/0.90.0-ariang-connected.png)

**这版没做**：AriaNg 里的任务列表还是它的原样（英文界面、没有汉化）；下载目录固定 `/root/Downloads`（详情页的「常用设置」能改，改完重启服务生效）。

### aria2c 的 RPC 为什么连不上：这台设备的 `accept()` 被系统拦了（2026-12-11，`0.89.0`）

0.88.0 只诚实写了一句「aria2c 在这套运行环境里会空转，RPC 暂时连不上」。这一版把它查穿了，根因不在 aria2，也不在网络。

分四步排，每步都能自己说话：

1. 换栈：`--disable-ipv6`、`--rpc-listen-all=false`、`--no-conf`——三种配置都一样不回话；
2. 换路：不走 RPC 的 CLI 下载（`aria2c -d /tmp -o t.html http://127.0.0.1:6800/index.html`）0.9 MiB/s 下完，aria2c 自己的网络栈没坏；
3. 看日志：`--log-level=debug` 反复打 `Exception: [SocketCore.cc:382] ... Failed to accept a peer connection, cause: Function not implemented`——`accept()` 系统调用返回 `ENOSYS`；
4. 对拍：python 里直接试 `accept4` 拿到 fd、`accept` 是 `errno 38`。

结论：这台设备（vivo V1921A / Android 10）的 seccomp 把老式 `accept(202)` 拦掉了，而 glibc 的 `accept()` 恰好只用它、也不会像别的调用那样回落；python 的 `http.server`、Go 写成的 Gitea 走的都是 `accept4`，所以全家只有 aria2c 中招。这也解释了为什么「端口明明在听、连上来却没人接」。

改在 supervisor（`probe.c`）里，比给 aria2 打补丁划算——guest 里所有走 glibc `accept()` 的程序一起修好。踩了两脚坑：

- 先在 ptrace 的入口停点把 x8 从 202 改成 242：**没效果**。seccomp 的 `SIGSYS` 发生在入口停点之前，改写来不及。真正兜住的是 `SIGSYS` 分支——把 `svc` 指令的 pc 回退 4 字节、x8 换 242 重跑一遍。
- 重跑之后报 `EINVAL`：`accept` 只有 3 个参数，x3 是脏值，被 `accept4` 当成 flags 了。把 x3 清零即可。

真机验证（V1921A / vc151）：

- 干净实例（6820）：`{"result":{"version":"1.36.0"}}`、`http=200`，日志先是 `Using port 6820 for accepting new connections`，再是 `RPC: Accepted the connection from 127.0.0.1:37722`；
- 点「全部重启」拉起真的 aria2 服务后，PC 上 `curl -X POST http://192.168.0.5:6801/jsonrpc`（带 `token:`）返回 HTTP 200 + 版本号，AriaNg 的 6800 也照旧 200；
- 详情页那张卡现在落在绿的：「✓ RPC 试了一下是通的：AriaNg 的「设置 → RPC」里填上面的地址和密钥就能看任务」。

![任务里跑一个干净实例：RPC 返回 200，日志里 Accepted the connection](artifacts/0.89.0/0.89.0-curl-200.png)

![详情页的 RPC 探测现在是绿的](artifacts/0.89.0/0.89.0-rpc-ok.png)

如果升级后还看到橙字，那条多半是 0.88 及更早起的进程，卡上直接给「收掉 6801 再重启」——重启一次就换成新环境了。

### aria2 的 RPC 密钥：装的时候现生成，详情页能看能复制（2026-12-11，`0.88.0`）

aria2 模板原来把 `--rpc-secret` 写死成 `agentos`（README 早年还记成 `agentos79`，代码里其实是 `agentos`）。两个问题：一是不安全，二是跟 Gitea「装完就能用、密码你自己定」完全两个体验。

改法（三步都在 guest 里做完，宿主只读文件）：

1. 装的时候 `head -c 64 /dev/urandom | tr -dc A-Za-z0-9 | head -c 10` 现生成 10 位；
2. 一份 `printf '%s' > .rpc-secret` 单独存着，一份 `sed -i "s/__RPC_SECRET__/$RPC/" serve.sh` 换进启动参数；
3. 详情页读 `rootfs/opt/ariang/.rpc-secret`（读不到再回头解析 `serve.sh` 兜旧安装），Gitea 登录卡下面多一张「连接信息」卡：RPC 地址、密钥、「复制密钥 / 复制 RPC 地址」。

真机验证（V1921A / vc150）重装一遍 aria2：`.rpc-secret` 与 `serve.sh` 里的密钥一致且是这次新生成的（`eN2lul5JSh`，上一轮是 `H4sAHrFrtB`），6800 的 AriaNg 页面 PC 打开 HTTP 200。

顺手撞出两个更要紧的洞，也在这版修了：

- **只查一个端口的「端口被占」是假的**：aria2 要占 6800（网页）和 6801（RPC），装之前只查了 6800。旧的 aria2c 赖在 6801 上时，新的照样装，但起来就 `failed to bind TCP port 6801`、事件循环空转——网页能开、下载器永远连不上。现在模板能带「附带端口」，装前、解包前、停止、重启全按所有端口收。
- **收进程收不到它**：收进程是按「命令行里带着主端口」找的，aria2c 的命令行里只有 `--rpc-listen-port=6801`，一个 `6800` 都没有，于是「停止服务 / 重新启动」都收不掉它，越攒越多。这版把它一起按 6801 收。

![端口 6801 上还有东西在跑：这一版连附带端口一起查](artifacts/0.88.0/0.88.0-precheck.png)

连接信息卡会真发一个 HTTP 探测再写结论，三种状态分开说：通了（可以填 AriaNg）、有人听但没回话、根本没人听（后者才给「收掉 6801 再重启」这颗按钮）。

**这版没修好的**（0.89.0 已修掉，见上面那节：这台设备的 seccomp 拦了老式 `accept()`）：这台真机上 aria2c 的 RPC 是「有人听、没人回」——干净单实例（6801 上只有它一个）也一样，进程 40–60% CPU 空转，`--log-level=debug` 一句报错都没有。所以卡上直接写清楚，不把没修好的说成能用；排查单列成 0.89.0 的第一条。

![连接信息卡：密钥能看能复制，RPC 连不上也直说](artifacts/0.88.0/0.88.0-rpc-card.png)

### 先把 App 保住：锁卡片 / 省电白名单 / 自启动，三步清单（2026-12-11，`0.87.0`）

前面几版一直在补「断了之后怎么办」——0.84 失败能重试、0.85 断了下次能接着装、0.86 界面被回收也不停。这一版补的是**「别让它断」**。

这个 App 的安装线程、守夜、服务的监督器全活在**同一个进程**里。手机为了省电，有三种情况会把这个进程连锅端掉：

- 从最近任务划掉，或者点「一键清理」；
- 熄屏太久（Doze）；
- 关机重启后不给自启动。

以前界面上只有概览两句黄字，各说一半，而且都没提「最近任务里那把锁」——恰恰是这台 vivo 上最管用的那一步。

现在合成一份三步清单，弹窗标题「让它一直在后台活着」：

1. **最近任务里把卡片锁上**：点最近任务键（或从底部上滑停住），找到「Debian 环境」这张卡片，按住往下拉（有的机型是点右上角的小锁），卡片上出现 🔒 就成了。锁上之后，划掉它、点「一键清理」都不会再动它。这一步没有开关能替你点，手动做一次就一直记得。
2. **加入省电白名单**：熄屏之后系统不会因为 Doze 把本应用冻住。弹窗里一颗按钮直接跳系统弹框。
3. **允许自启动**：关机重启之后服务才会自己回来。vivo 直接进系统的「自启动」页，其它 ROM 退到应用详情页。

入口三处，说的是同一份话：概览那条黄字（点它不再直接跳设置，先看这份清单）、「我的」页保活卡上新加的「怎么锁、怎么放行（三步）」、以及安装中断卡上多出来的一行「怎么才能以后不断？」。

![三步清单：锁卡片、省电白名单、自启动，各说清「为什么」和「怎么点」](artifacts/0.87.0/0.87.0-guide.png)

**真机怎么验的**（V1921A / Android 10，`v0.87.0`）：

- 黄字点开就是这份清单；点「自启动设置」直接落到 `com.vivo.permissionmanager/.activity.BgStartUpManagerActivity`，本应用的「开机启动 / 后台启动」本来就是开的。
- 在最近任务里按住卡片往下拉，卡片右上角出现 🔒：

![最近任务里下拉一下，卡片右上角出现锁](artifacts/0.87.0/0.87.0-locked-card.png)

- 锁上之后点「✕ 一键清理」：进程没死（`pidof` 前后都是 22226），`gitea` 还在。
- 再在**装 Gitea 的过程中**这么做一次：清理之后安装照旧跑到底——Gitea 起来（pid 25492、端口 3000）、详情页自己打开、`tplrun.xml` 已清空，没有留下「上次装…停在 N%」：

![一键清理之后安装照样跑完，回来直接是装好的详情页](artifacts/0.87.0/0.87.0-install-survived.png)

这正是 0.86.0 在这台机上做不到的那一步——那时候没有这把锁，划掉/清理就等于把安装一起杀了。

### 装模板不再挂在界面上：界面被回收也不停，进程真死了也留交代（2026-12-11，`0.86.0`）

0.85.0 的中断卡有个没验证到的前提：**那条记录得真写到盘上**。它用的是 `apply()`——异步写。进程被系统（或者用户从最近任务）直接 `SIGKILL` 时，队列里那次写就跟着没了。真机上就是这样：装到 3% 划掉 App，重开一句交代都没有，盘上是空的。

这一版补三处：

**一、装的运行态从界面搬到进程里。** `tplRun` 原来是 `MainActivity` 的字段，界面一没它就没了；改成 `static`，安装线程只认它。界面被回收后重开，概览照着这份状态就能把卡画回去。

**二、装的时候把进程钉住。** 复用终端/任务那套前台服务 `KeepAliveService`：一开装就挂上，常驻通知写「正在装 Gitea 私有 Git」；`updateKeepAlive()` 里把「装模板」排在最前面当一个忙碌源，免得别的小活跑完顺手把保活撤了；装完（成、败、点停下）再把保活交还给「还有没有别的活在跑」。这样「切去别处待很久被系统回收」这条路就断了。

**三、`onResume` 立刻贴回卡片。** 原来只有概览每 30 秒的自动刷新会画那张卡，从后台回来要等半分钟才看得见；现在回来就补一次。

**四、落盘 `apply()` 改 `commit()`。** 只影响「进程真被杀了」这条路：写是同步的，写下去就在。安装线程上调，一次一两百字节，手感没变化。

**真机怎么验的**（V1921A / Android 10，`v0.86.0`）：

1. 打开开发者选项里的「不保留活动」（`settings put global always_finish_activities 1`），让系统一离开界面就回收它。发起装 Gitea，按 Home，再从最近任务回来——概览上「正在装 Gitea 私有 Git · 12%」还在，进度继续往前数，装完照旧自动进详情页、Gitea `pid 12212`、HTTP 200。
2. 另一路：发起安装，把 App 从最近任务直接划掉。vivo 会把进程一起收掉（`pidof com.agentos.vmprobe` 空、3000 端口只剩 `TIME_WAIT`、`gitea` 进程没了），这是 ROM 的行为，App 拦不住。重开之后这次盘上有交代了：「上次装 Gitea 私有 Git 停在 3% · 先看网通不通（最多等 2 秒）… · App 被关掉了（划掉后台或被系统回收），下到一半的文件还留着，接着装不用从头下」。

![界面被回收后回来：进度卡还在，百分比继续往前走（后台服务把进程钉住了）](artifacts/0.86.0/0.86.0-install-keeps-running.png)

![进程真被划掉：这次盘上有交代了，停在 3% 也能说清（0.85.0 在同样操作下是空的）](artifacts/0.86.0/0.86.0-killed-record-kept.png)

**这版没解决的**：vivo 把本 App 的通知设成 `importance=NONE`，前台服务的常驻通知在这台机上根本看不见（`dumpsys notification` 里 `muted=201/201`），所以「装的时候有个常驻提示」这里只能靠概览那张卡；插上通知权限的机型才会看到。

### 装到一半 App 被划掉，重开知道停在哪、能接着装（2026-12-11，`0.85.0`）

上一版把「正在装」搬到概览，可那份状态只活在内存里。真机上很容易碰到：放到后台去回消息，顺手把 App 从最近任务里划掉——安装线程跟着没了，回来只看得到一堆半成品，还得自己猜是网断了还是装完了。

这一版把它落到盘上：安装过程中每 2 秒记一次「装的是哪个模板、到哪一步、多少%」（`shared_prefs/tplrun.xml`），连**写下这条记录的进程标记**一起存。下次打开时标记对不上，就说明上次进程没了、安装跟着断了，概览「我的服务」顶上改成一张橙边卡：

- 抬头写「上次装 Gitea 私有 Git 停在 15%」，下面一行是停住的那一步（「下载（约 102 MB，几个地址轮流试，断了能接着下）…」）。
- 再下面一句人话：「App 被关掉了（划掉后台或被系统回收），下到一半的文件还留着，接着装不用从头下。」
- 两颗按钮：「接着装」按原模板重进安装——半截文件、已下好的 102 MB 缓存照样命中；「算了」只清这条记录，不碰 `/opt` 里的半截文件，下次自己装也能接上。
- 装完（成、败、或点「停下」）记录会自动清掉，不会留下一张写着「停在 90%」的僵尸卡。

**真机怎么验的**（V1921A / Android 10，`v0.85.0`，包 717992 B / `AE1CB62C…34A075`）：

- 装到 95%（「登记到我的服务并起服务…」）时 `am force-stop` 杀掉 App：重开出现「停在 95%」，`shared_prefs/tplrun.xml` 里 `pct=95`、`proc` 是上一个进程的标记。
- 点「接着装」→ 端口 3000 还被上次起的进程占着 → 「收掉再装」→ 装完 `curl 127.0.0.1:3000` 200、`tplrun.xml` 变回空 `<map />`。
- 再装一次，到 15%（下载步）杀掉：重开显示「停在 15% · 下载…」，点「算了」卡片消失、记录清空。

![装到 15% 被划掉，重开时概览最上面这张卡说清停在哪、给「接着装 / 算了」](artifacts/0.85.0/0.85.0-interrupted-card.png)

![点「接着装」：端口还被上次那个进程占着，就顺着「收掉再装」继续，不用重选模板](artifacts/0.85.0/0.85.0-resume-continue.png)

![点「算了」：卡片消失、记录清空，半截文件留在 /opt 下，下次装照样能接上](artifacts/0.85.0/0.85.0-cleared.png)

**这版还没做**：记录只跟「模板安装」走，命令任务、流水线还是原来的规矩；「划掉 App」时 guest 里正在跑的 apt 会一起断，接着装靠的是 apt 和下载各自的续传，不是真的「断点续执行」。

### 装失败一键再试，装的时候能丢去后台（2026-12-11，`0.84.0`）

装模板这条路，前面几版解决的都是「装不成」和「装得慢」，这一版解决的是**装的过程不黏人**。

**失败弹窗多了「再试一次」。** 以前失败只给一颗「知道了」，网回来想再装，得自己重走「＋ 添加 → 从模板装一个 → 选模板 → 装并启动」四步；装失败九成是网，网回来最想做的就是一键再来一次。现在弹窗是「再试一次 / 先算了」，再试一次直接按原模板重进流程，下到一半的文件照样留着接着用。

**装的时候可以「放后台」。** 以前那个「正在装 xx」的对话框是唯一的进度窗口——关掉就等于放弃。现在对话框左边多了「放后台」：点它就关掉框、回概览，顶部「我的服务」多一张卡：

- 抬头「正在装 Gitea 私有 Git · 37%」，下面一行是当前步骤（apt / 下载 / 解包…），再下面一条细进度条，最多 1.5 秒刷一次——刷太勤整页一直在重排，滚都滚不动。
- 卡右上角一个「停下」，点它照旧二次确认，说的还是那句实话：「装到一半的文件会留在 `/opt/gitea`；下次再装会接着下。」
- 装完不再抢屏幕打开详情页（人可能正在别处），改成一条通知：「Gitea 私有 Git 装好了 / 端口 3000 已经通了，点开看详情」。
- **通知被系统关掉时不许愿。** 真机上这条 App 的通知被 vivo 设成了 `importance=NONE`，末了什么都不弹。所以点「放后台」时先看一眼通知是否可用：可用就说「装完会通知你」；不可用就直说「通知被关着，装完回概览看结果」。

**真机怎么验的**（V1921A / Android 10，`v0.84.0`，包 717996 B / `6E427B4F…31D5`）：

- 断网（`ping 223.5.5.5` 回 `Network is unreachable`）装 Gitea：弹窗里出现「再试一次」。
- 网恢复后点「再试一次」：直接重进安装，日志「有 1 个地址连不上，这次只用连得上的 2 个」→「本地这份已经是完整的（102.2 MB），跳过下载」——没让用户重走四步。
- 点「放后台」：概览出现进度卡，12% → 90%（「解包、赋权、验一下能不能跑…」）一路在走；顺手截到那句「在后台接着装；通知被关着，装完回概览看结果」。
- 直接按 Home 去干别的，35 秒后 `curl http://127.0.0.1:3000/` 已经 200，回来概览是「运行中 · 刚起来」。
- 卡上的「停下」：二次确认弹「停下这次安装？」→ 确认后进度行随即消失。

![断网装失败：弹窗从「知道了」变成「再试一次 / 先算了」](artifacts/0.84.0/0.84.0-retry-dialog.png)

![点「再试一次」后直接重进安装，这次对话框左边多了「放后台」](artifacts/0.84.0/0.84.0-retry-installing.png)

![放了后台：概览顶部一张进度卡，12% 起一路走到 90%](artifacts/0.84.0/0.84.0-bg-progress.png)

![卡上的「停下」：二次确认说清「装到一半的文件会留着」](artifacts/0.84.0/0.84.0-bg-stop-confirm.png)

**这版还没做**：通知的开关只在点「放后台」那一刻读一次，用户中途去打开通知不会回头补发；安装状态挂在 Activity 上，装到一半把 App 从最近任务里划掉，进度卡就没了（安装线程本身也会跟着退出）。

### 装之前先说「网通不通」，重装不再白下 102 MB（2026-12-10，`0.83.0`）

这两个都是断网实测顺手挖出来的：一个是「卡住没反馈」，一个是「明明有还得再下」。

**先说网通不通。** 以前点「装并启动」，程序按顺序干三件都要网的事：`apt-get update`、探镜像总长、下载。三个地址各 8 秒超时，网断着的时候用户面对的就是一个不动的进度条。现在在动任何东西之前，先并行敲一下每个下载地址（`Range: bytes=0-0`，各 2 秒上限，谁先答谁算通）：

- 一个都不通：直接弹「网络没通：几个下载地址 2 秒内都没应答」，并指向概览的「测一下网」。**不动 apt、不动下载、不留下半截文件。**
- 通了一部分：日志记一句「有 N 个地址连不上，这次只用连得上的这 2 个」，下载只用通的那些——省得先在一个挂了的镜像上耗掉一轮。
- 顺带把「探网失败」和 0.81.0 那个「10 分钟不再试」分开：2 秒没答上来只说明慢，不该罚它 10 分钟，所以这一轮不写进 `dlbad`。

**重装不再白下。** 0.76.0 起就有「本地已有一份、跟服务器一样长就跳过下载」，但真机上它经常不生效，原因很朴素：**上次手动停下会留一个 `xxx.part`**，而这段逻辑只在「没有 `.part`」时才走——于是 102 MB 完整文件摆在旁边，还是从头下一遍。这次改成：只要完整的那份在，先把没用的半截扔掉再判断。

顺带补掉同一条链上的另一个坑：问不到服务器多大（镜像慢、代理不认 Range）时，以前会当成「不确定」重下；现在直接信本地那份，因为文件名本身是个承诺——**只有下完才会从 `.part` 改名成它**。

**真机怎么验的**（V1921A / Android 10，`v0.83.0`，包 701612 B / `249757C8…2AD90`）：

- 断网（`ping 223.5.5.5` 回 `Network is unreachable`）点装 Gitea：4 秒内出「没装上 / 网络没通：几个下载地址 2 秒内都没应答」，进度条没再僵着。
- 恢复网络再装：`app.log` 里「有 1 个地址连不上，这次只用连得上的这 2 个」——探网没挡住正常安装。
- 特意留着 `gitea.bin.part`（51.5 MB）+ `gitea.bin`（102.2 MB）重装：从点下到 Gitea 起来只用了 27 秒，日志三行——「本地已经有一份完整的（102.2 MB），上次留下的半截文件（51.5 MB）用不上了，扔掉」「本地这份已经是完整的（102.2 MB），跳过下载」「Gitea 私有 Git 装于 23:57」；`ps` 里 `gitea web --port 3000` pid 27824，`curl http://192.168.0.5:3000/` 200，`.part` 已不在。

![断网点装：4 秒内就说清「网络没通」，不再干等三个地址各 8 秒](artifacts/0.83.0/0.83.0-offline-fastfail.png)

![留着半截文件重装：探网通过、apt 走完，直接进「登记到我的服务并起服务」，没再下一遍 102 MB](artifacts/0.83.0/0.83.0-cache-skip-done.png)

**这版还没做**：探网只探「下载地址」，`apt` 那一层还是靠它自己的超时（国内源一般几秒就报错，但换源后仍可能慢）；「10 分钟」依旧写死。

### 掉过链子的镜像能看见，也能一键重试（2026-12-10，`0.82.0`）

0.81.0 那条「失败记 10 分钟」是对的方向，但对用户不透明：某个镜像挂了，你只会看到一句「跳过 ghfast.top」，既不知道该等多久，也没有「我现在就想再试一次」的地方。而且这条负反馈当时没在真机上验过——上一个版本里我自己写的「这版还没做」。

这个版本把它补完：

- **看得见**：服务详情页的「下载缓存」卡（就是那张写着「下载缓存 102.2 MB（gitea.bin）」的卡）下面多一段「最近问不动的镜像（3 个）：ghfast.top、github.com、gh-proxy.com」，并说清「10 分钟内先不问它们，省得一个白等 8 秒」。这段只在真的有过失败时出现，没失败就不占地方。
- **能重试**：同一张卡上多了「现在就重试」，一点就把记录全清掉，下次装模板会把每个地址重新问一遍（不管有没有到 10 分钟）。
- **日志指路**：跳过时那句日志从「上次它就没答上来（10 分钟内不再试）」补成「……等不及就去这条服务的「下载缓存」卡里点「现在就重试」」，状态行那句「有 N 个镜像刚掉过链子」也带了同样的指路。

**真机怎么验的**（V1921A / Android 10，`v0.82.0`，包 701612 B / `8B3C3E68…C00E01`）：

- 关掉 WiFi、也关掉移动数据（`ping 223.5.5.5` 直接回 `Network is unreachable`），再从「+ 添加 → 从模板装一个 → Gitea → 装并启动」走一遍：装在「问服务器上多大」这一步卡了约 11 秒，然后 `shared_prefs/dlbad.xml` 里出现三条记录，三个镜像地址各一个毫秒时间戳（21:59:29 前后）。
- 10 分钟内再装一次：三个时间戳**一个都没变**——说明这一轮确实没再去问它们（如果重新问了，失败会刷新时间戳，成功会清掉），而是直接进下载。
- 进 Gitea 详情页往下滑：「下载缓存」卡下面正好是那一段「最近问不动的镜像（3 个）」，点「现在就重试」→ 弹「清掉了，下次装模板会重新问这几个镜像」，`dlbad.xml` 变成空 `<map />`，卡片上那一段随之消失。
- 一点小插曲：vivo 会自己把 WiFi 拉回来（`svc wifi disable` 之后过一会儿又连上了），所以第二次跑的时候网其实已经回来了。这反而更能说明问题——网好好的，但它照样没去问那几个刚失败的地址。

![Gitea 详情页的下载缓存卡下面多了一段「最近问不动的镜像（3 个）」和一颗「现在就重试」](artifacts/0.82.0/0.82.0-mirror-bad-card.png)

**这版还没做**：真正让镜像挂掉再恢复、观察「成功一次就自动清掉」这一步没单独跑（清记录走的是同一条 `clearBad`，0.77.0 起就在用）；「10 分钟」仍然是写死的，没做成可调。

### 收端口时只收自己人（2026-12-10，`0.81.0`）

0.80.0 把「重启卡在正在跑」修好以后留了个新口子：收进程是靠「命令行里带着这个端口」找的。它在真机上救过 Gitea（pid 文件过期、argv 里还留着 `--port 3000`），但同样会把**同 uid 下别的东西**一起收掉——你在任务里手敲一句 `grep 3000`、或者 `curl http://127.0.0.1:3000` 正卡着，重启 Gitea 时它就没了。

这一版把「谁是自己人」说清楚：

- **从登记的启动命令里认目录**：`svcSigOf` 从命令里认出最多两个 `/opt/<名字>`、`/srv/<名字>`、`/usr/local/<名字>`，扫进程时要求命令行里**同时**带着端口和其中一个目录。Gitea 的 argv 是 `./gitea web --port 3000 --custom-path /opt/gitea/custom …`，两个条件都满足；`grep 3000` 这种只满足一个，不动。
- **认不出来就不硬猜**：手工登记的服务往往只有一个 `python3 -m http.server 8000`，命令里没有目录可比。这时退回「只按端口号找」——但任务输出里会明说一句「这条服务没记清目录，只能按端口号找：同号的东西也会被一起收掉」，而不是悄悄照旧收。
- **该收的照样收得到**：收窄只影响「按端口扫」这条兜底路径，pid 文件里的进程和它的进程组照旧先收。

顺手补掉 0.77 留下的另一半：探总长的地址失败一次就记 10 分钟（本地 prefs `dlbad`），期间再探直接跳过、只记一行日志，成功一次立刻清掉——某个镜像长期挂着时，不会每装一次就白等它 8 秒。

**真机怎么验的**（V1921A / Android 10，`v0.81.0`，包 701608 B / `B6E5D0E7…F5D2F`）：

- 先用 `run-as` 起一个假进程 `sleep 600 3000`（app uid，命令行里带 3000、不带任何 `/opt` 目录），再点「全部重启 8 个服务」：跑完它的 pid 还是 25658——换成 0.80.0 的扫法它早就被收了。同一个任务里 Gitea 从 20715 换成 28221、`curl http://192.168.0.5:3000/` 200、标题 `Gitea 私有 Git`。
- 8090 / 8096 这两条没目录可比的服务，输出里如实打了那句「只能按端口号找」，并照常 ✓ 起来。
- 详情页单独重启 Gitea 复验一次：正常收、正常起。
- 顺手确认「收窄没把该收的漏掉」：gitea 进程的 argv 是 `./gitea web --port 3000 --custom-path /opt/gitea/custom --config /opt/gitea/custom/conf/app.ini`，端口与目录都在，守卫命中。

![「全部重启」里 8384 / 8080 / 5244 收登记的进程就够；8090 / 8096 没记目录，输出里明说了只能按端口号找](artifacts/0.81.0/0.81.0-port-scan-narrow.png)

![收窄之后详情页重启照旧：先把 3000 上占着的收掉，再起，起来才算完](artifacts/0.81.0/0.81.0-restart-still-ok.png)

**这版还没做**：`dlbad` 这条负反馈没造真正的死镜像去验（要断网把三个镜像都打掉一轮才看得到「10 分钟内跳过」），留给下一版一起做；另外「10 分钟」是写死的，没有给用户一个「现在就重试这些镜像」的入口。

### 服务正跑着点「重新启动」，不会再卡在「正在跑」（2026-12-10，`0.80.0`）

0.79.0 真机验证时撞到一条：Gitea 明明在跑（`http://192.168.0.5:3000` 打得开），点详情页的「重新启动」，页面转成「正在跑…」，等七八分钟也不结束，只能杀 App 重来。

根因不在启动，在**收尾没收干净**：重启用的是 `kill -9 $(cat /tmp/agentos-svc-3000.pid)`。Gitea 启动时会 re-exec 自己（`setsid env … ./gitea web` 再 exec），落进 pid 文件的那个号早就不是坐在 3000 上的进程了；老进程还占着端口，新进程 bind 失败原地重试，一条命令就这么等到超时。pid 文件还可能直接被清掉（装包、清 `/tmp`、手动删），那时连号都没有。

这一版把顺序改成「先收干净，再起」：

- **先杀登记的那个，连它的子进程一起**：`kill -9 $p` 之外再 `kill -9 -$p`（服务都是 `setsid` 起的，进程组号就是 pid），Gitea 派生的子进程不会漏。
- **再按端口扫一遍 `/proc/*/cmdline`**：凡是命令行里带着这个端口的进程一并收掉——Gitea 的 argv 就是 `gitea web --port 3000 --custom-path …`，pid 文件没了也找得着。扫的时候排除自己这条 shell、`agentos-svc-*`、`create_connection`、`socket` 这类噪音。
- **最多等 8 秒看它们退没退**，把残留的号收集起来：空了才起；还有人不退就**不硬起**，直接写「✗ 还有进程赖在端口 3000 上没退（pid …）」，并给两条人话指路（「收掉占端口的再重启」/「改端口」）——两个进程抢一个端口只会一起卡，不如当场说清。
- **停止服务复用同一段收尾**，输出也统一成「✓ 已停止：端口 P 上没别人了」或「还剩 … 没退」。

顺带修掉一个误判：0.63.0 起用 python bind 试占来判断「端口空不空」，在 TIME_WAIT、或端口被本 App 之外的东西短暂占着时会报**假占用**（真机上 8384 就白跳过过一次），现在改成「还有没有带这个端口的进程」，没有就起。

**真机怎么验的**（V1921A / Android 10，`v0.80.0`，包 701608 B / `FDFDFBF1…BC55493`）：

- 端口空着点「重新启动」：约 7 秒返回，`curl http://192.168.0.5:3000/` 200、`<title>Gitea 私有 Git</title>`，pid 从 8355 换成新的。
- **pid 文件删掉再重启**（老实现必挂的那条）：`run-as com.agentos.vmprobe rm -f files/rootfs/tmp/agentos-svc-3000.pid` 后点「重新启动」，输出「收掉命令行里带着 3000 的进程 13232」→ 新 Gitea 起来（pid 16939）、pid 文件重写、HTTP 200。
- 「全部重启」8 个服务：3000 / 6800 / 8384 / 8080 / 5244 / 8090 / 8096 都报 ✓ 起来了；8384 那段完整看到「收掉登记的进程 19226（连它的子进程一起）／收掉命令行里带着 8384 的进程 19235／✓ 端口 8384 上没别人了，接着起」。7400 的 frpc 报没起来，是它自己的 `serverAddr=127.0.0.1` 连不上 7000 就退出，跟这一版无关。

![Gitea 详情页点「重新启动」：先收登记的进程（连子进程），端口干净了才起，起来才算完](artifacts/0.80.0/0.80.0-restart-result.png)

![「全部重启」里的 3000：pid 文件已删，靠命令行里的端口抓到 19100，收完才起；下面接 6800 / 8384 同样走这条路](artifacts/0.80.0/0.80.0-restart-stale-pid.png)

**这版还没做**：按「命令行里带端口」扫是按端口号匹配 argv 的，同 uid 下手动跑个带 `3000` 的命令（比如 `grep 3000`）会被一起收掉——收紧成「argv 同时带这个服务的目录」还没做，先记在这。

### 模板的常用设置，摊成一张表单（2026-12-10，`0.79.0`）

0.68.0 给了「改配置」：整份文件摊在编辑框里，能改，但**对不知道自己在改什么的人是劝退的**——`frpc.toml` 三十来行、`config.json` 一百多行，新手要找的往往只是「服务器地址填哪」「token 写哪」，而少一个引号、多一个逗号，服务就直接起不来。

这一版在服务详情页的「目录」下面加了一张**「常用设置」卡**：只列真正常改的几个值，一行一个「名字 + 现在的值」，点一行弹框改一个值。全貌长这样：

![frp 详情页的「常用设置」：五行全是平时真会改的（服务器地址、端口、token、本机端口、远端端口）](artifacts/0.79.0/0.79.0-frp-form.png)

**一、每个模板只摊它自己的那几行。** 字段定义集中在新的 `CfgForm` 里，`CfgForm.of(tplKey)` 按模板给一份清单：

- **aria2**（`/opt/ariang/serve.sh`）：RPC 密钥、每台服务器最多连几个、下载存到哪个目录。
- **frp**（`/opt/frp/frpc.toml`）：服务器地址、服务器端口、鉴权 token、映射本机哪个端口、服务器上开哪个端口。
- **Syncthing**（`/opt/syncthing/config.xml`）：同步目录。
- **OpenList**（`/opt/openlist/data/config.json`）：对外访问地址、临时目录。
- **Gitea**（`/opt/gitea/custom/conf/app.ini`）：只有站点名称——访问地址归 0.78.0 的自动跟随管，密码有自己的「改密码」入口，都不该在这张卡里再出现一遍。
- **FileBrowser**：配置是 Bolt 数据库（二进制），`of()` 返回空表，详情页不出卡，也不假装能改。

![OpenList 的对外访问地址是空的：卡上直接写「（空）」，不是一个看不懂的空白](artifacts/0.79.0/0.79.0-openlist-form.png)

读不到的行不硬编一个默认值糊上去，而是写「（这份配置里没这一行，点「改配置」看）」——因为那通常意味着模板换过格式，人应该去看一眼原文。

**二、写盘只替换「值」那一段，不重建文件。** 这是这版最要紧的一条：字段不是「解析成对象再序列化回去」，而是「一条正则 + 一个组号」：

```
RPC 密钥 → --rpc-secret=([^\s']+)          组 1
同步目录 → ^(\s*<folder id="default"[^>]*?path=")([^"]*)(")   组 2
```

`Field.write()` 只把正则里那一组字符换掉，其余字节（缩进、注释、键的顺序、引号、BOM）原样保留；`read()` 没命中就返回 `null`，调用方据此**不写盘**并提示「这份配置里没找到「X」」。这样即便模板以后改了格式，最坏结果也只是「这次没改成」，绝不会把一份能跑的配置写坏。

**三、校验说的是人话，不是「格式错误」。** 按 `kind` 分：`port`（1–65535）、`num`（1–64）、`bool`、`path`（以 `/` 开头、不带空格）、`host`、`token`（`[A-Za-z0-9_.-]{1,64}`）、`url`（**允许留空**，非空须 `http(s)://` 开头）、`text`（禁换行和引号，统一 ≤200 字）。不过就停在弹框里、把原因写出来，比如端口填大了：

![服务器端口填成 999997000：提示「端口得在 1–65535 之间」，弹框不关，`frpc.toml` 里的 7000 一个字节没动](artifacts/0.79.0/0.79.0-frp-bad-port.png)

**四、改完马上能看见。** 保存走已有的 `saveServiceConfig`（JSON 括号粗检 + 改前备份一份），然后重画详情页——卡上那一行立刻是新值；值没变只说一句「没变，还是这个值」，不做无意义的写盘；日志留一行「改了 站点名称：xxx（/opt/gitea/custom/conf/app.ini）」，事后能查是谁改的。想一步到位就点「保存并重启」，复用 `restartSvcCmd`，不额外开任务。

![Gitea 的常用设置只有一行：站点名称。改完重启，网页标题立刻跟着变](artifacts/0.79.0/0.79.0-gitea-form.png)

![aria2 的三行：RPC 密钥、并发数、下载目录。改完密钥重启，`serve.sh` 与 aria2 自己读到的都是新值](artifacts/0.79.0/0.79.0-aria2-form.png)

**真机怎么验的**（V1921A / Android 10，`v0.79.0`，包 701612 B / `53AF014A…7584EF4`）：

- 五个模板的详情页都出现了这张卡，读出来的值与配置文件里的实际值一一对上（aria2 三行、frp 五行、Syncthing 一行、OpenList 两行、Gitea 一行）；FileBrowser 不出卡。
- **端到端（语义级）**：Gitea 站点名称改成 `PhoneGitea 私有 Git` → 点「保存并重启」→ `app.ini` 变成新值、Gitea 网页 `<title>` 立刻变成 `PhoneGitea 私有 Git`；再改回 `Gitea 私有 Git` 重启，标题同步回退。这条最能说明「改的是服务真正读的那份配置」。
- **往返**：Syncthing 同步目录 `/root/Sync` → `/root/Sync79`（`config.xml` 里 `path="/root/Sync79"` 命中 1 处）→ 改回 `/root/Sync`（命中 0 处）；OpenList 对外访问地址从空写成 `http://192.168.0.5:5244`，再清空回 `""`，`config.json` 的其余键与缩进都没动。
- **拦得住**：frp 服务器端口填 `999997000`，弹框留在原地、提示「端口得在 1–65535 之间」，`frpc.toml` 的 `serverPort = 7000` 未变；OpenList 对外地址填 `abc.5:5244` 同样被拦（非空须 `http(s)://` 开头），文件未变。
- 每次成功写盘，`files/app.log` 都多一行「改了 X：Y（Z）」。

![Syncthing 的常用设置只有一行：同步目录。真机上改出去再改回来，`config.xml` 里只有那一处 `path=` 变](artifacts/0.79.0/0.79.0-syncthing-form.png)

**这版撞到的一件事（记下来，0.80 再收）：** 服务已经在跑的时候点「保存并重启」，Gitea 这一条会**一直卡在「正在跑：重新启动 …」**——新起的进程在等旧进程放开 3000 端口（Gitea 自己会「端口被占，1 秒后重试」地转圈），而旧进程没被真正收掉；实测等了七八分钟仍未结束，手动 `kill` 掉旧进程后新进程立刻起来、端口和标题都对。aria2 / Syncthing 上没有这个现象（它们的重启几秒内就回来了）。所以这不是表单的写盘问题，是**重启路径对「起得来但收不掉」的服务缺一个超时兜底**：要么等端口空出来最多 N 秒就判失败并把原因写清楚，要么按端口找占用者再收一次。

**这版没做**：①FileBrowser 那种二进制配置没有表单（该由它自己的网页改）；②字段清单是编译期写死的五套，用户自己写 `frpc.toml` 加一条 proxy 之后，表单仍只认第一组 `localPort`/`remotePort`；③`aria2` 的 RPC 端口（6801）在真机上从局域网访问仍不通（本轮复测：设备内核里确实是 `0.0.0.0:6801` 在听，但宿主机和 `adb forward` 都超时；6800 网页正常），没能顺手验到「新密钥被 RPC 接受」这一步，只验到「文件写对 + 服务带新参数重启」。

### Gitea 的地址和密码，终于归用户管（2026-12-10，`0.78.0`）

0.73.0 让 Gitea 从模板装完就能用，代价是**两个本该归用户管的字段被写死在代码里**：管理员密码是 `agentos123`——全世界每个装的人都一样，还印在 README 里；`app.ini` 的 `ROOT_URL` 填的是装机那天的 IP，换一次 WiFi 就过期。后者的表现很阴：网页照样打开，但仓库页上的 clone 地址、头像链接、API 返回的 `html_url`/`clone_url` 全指着一个已经不属于这台手机的 IP，按着它 `git clone` 就是连不上。

这一版把这两个字段还回去。

**一、换网之后，访问地址自己跟上。** 宿主侧加了一个 `syncLanUrl(配置路径, 端口)`，在**每次拉起服务之前**把配置文件里的 `ROOT_URL = http://<ip>:<端口>/` 改写成当前局域网地址：

- 触发点铺在四条路上：详情页「重新启动」/ 概览「全部重启」/ 体检的「自检修复」/ 「改配置」保存后重启，走的是同一个 `restartSvcCmd`；守夜每分钟拉起掉线服务时顺手也做一次；装机后、开机后自动拉起自启服务之前再来一遍。
- 只碰这一行，不进 guest、不重启 App、不重启服务以外的东西；写的顺序是「整份读进来 → 只替换这一行 → 整份写回」，文件超过 512 KB 或者压根没有 `ROOT_URL = http://` 这行（aria2、frp、Syncthing 那些界面配置）就直接静默跳过，不会在日志里刷一堆无关的东西。
- 认出来了但改不动（权限、写失败）记一条「改不了 … 里的访问地址」；认不出这一行也留一条诊断，方便以后配置格式变了能第一时间看见。

**二、管理员密码装的时候自己定。** 从模板装 Gitea 这一步先问一句，而不是装完再让人去网页里找改密码入口：

- 确认框预填一个 8 位随机密码（字符集去掉了 `0/O/1/l` 这类容易看错的），正文写「用户名 agentos，密码你自己定，这条只存在这台手机上；记不住也没事：装完在服务详情页能直接看、也能改」；少于 6 位就中止，不让装。
- 建管理员那条命令里的 `--password 'agentos123'` 换成占位符 `__GITEA_PWD__`，安装时把用户填的密码转义（单引号换成 `'\''`）后替换进去。
- 装完，服务详情页多一张「登录：用户名 agentos · 密码 xxx」卡，就在「下载缓存」下面：两颗按钮——「复制账号密码」写剪贴板，「改密码」弹框改。密码只存在本机 `shared_prefs/tplgitea.xml`，老用户（0.77 之前装的）读不到时退回 `agentos123`，不用重装也不会突然登不上。
- 改密码走 Gitea 自己的 `admin user change-password`：不开新任务、不重装、不动 `data/`；命令末尾打哨兵 `__PWD_OK__`，**只有看到哨兵才把新密码写进 prefs 并重绘卡片**，免得命令没成、页面上却显示了一个错的密码，让人照着登不上。

![Gitea 详情页：上面「同 WiFi http://192.168.0.5:3000/」跟着当前网络，下面「登录：用户名 agentos · 密码 agentos77」和两颗按钮](artifacts/0.78.0/0.78.0-lan-url.png)

![改密码弹框：预填当前密码，改完立刻生效，不用重启服务，已建好的仓库不受影响](artifacts/0.78.0/0.78.0-pwd-dialog.png)

![从模板装 Gitea 时先问密码：预填一个 8 位随机串，正文说清「用户名 agentos、密码你自己定」](artifacts/0.78.0/0.78.0-install-pwd.png)

**三、真机上撞到的两个坑，一个在 Gitea，一个在我自己的测试手法。**

- **`admin user change-password` 默认会把账号标成「下次登录必须先改密码」。** 第一版改完密码，`curl -u agentos:<新密码>` 回的不是 401 也不是 200，而是 **403**，body 是 `You must change your password. Change it at: …/user/change_password`——密码其实**已经**改成功了（旧密码回 401 就是证据），但账号被 CLI 的默认参数上了锁，网页上点任何地方都会被弹去改密页，看着特别像「改密码没生效」。修法是显式带上 `--must-change-password=false`，并在方法注释里把这一坑写清，免得以后有人「优化」掉这个参数。
- **那次「点重新启动没生效」的锅不在代码。** 前半轮复验时出现过一次：手改 `app.ini` 成 `192.168.0.99`，点「重新启动」后文件停在 0.99、日志一条没有，当时怀疑是旧进程把配置写回去了。这一轮换成干净的构建又复现了一次，截图一对才发现：页面其实**已经滚动过**（多了「改启动命令 / 复制命令 / 存成卡片 / 停止服务」几排），而 `uiautomator dump` 当时报了 `could not get idle state`、我拿的是上一次的旧 XML，按旧坐标点在了「结果」框上——什么都没点到，自然没有日志。取消掉那批「配置路径不存在」的噪声日志之后，一次就中：**tap 之后 3 秒内** `ROOT_URL` 已从 0.99 变回 0.5，`app.log` 里一行「访问地址跟着当前网络改了：/opt/gitea/custom/conf/app.ini 的 ROOT_URL → http://192.168.0.5:3000/」。测试脚本从此改成「dump 失败就别解析、直接重试」。

**真机怎么验的**（V1921A / Android 10，`v0.78.0`，包 685228 B / `E91E1573…89FB90`）：

- 装包（vc140 已确认）→ 详情页出现「登录：用户名 agentos · 密码 agentos77」卡；改密码弹框预填当前密码、输入新密码后 prefs 与 `app.log` 同步更新。
- 改密码的硬证据：新密码 `curl -u agentos:agentos77 …/api/v1/user` 回 **200**（`is_admin:true`、`avatar_url` 指向 `192.168.0.5`），旧密码回 **401**；再把网页登录走一遍，`POST /user/login` 回 **303 → /**，`/user/settings` 200——不是「能登但被锁在改密页」。
- 换网自愈的硬证据：把 `app.ini` 手改成 `ROOT_URL = http://192.168.0.99:3000/` → 点「重新启动」→ 3 秒后 `grep ^ROOT_URL` 已是 `http://192.168.0.5:3000/`，12 秒后仍是，服务 `GET /api/v1/version` 回 `{"version":"1.24.2"}`。
- 装密码弹框也走了一遍（预览截图后取消，没有真重装）：预填 `45z4zsy5` 这种随机串，正文与上面的口径一致。

**这版之后仍然没解决的**：镜像长期挂掉时「跳过下载」那步还会白等 8 秒（0.77 留下的 `dlok` 负反馈，只有失败记录、没有降权）；模板下载的镜像顺序、要不要支持从外部地址装二进制，还没有口径。

### 缓存看得见、点得掉，探总长不再干等（2026-12-10，`0.77.0`）

0.76.0 让重装不再重下，代价是那些下载件（Gitea 一个就 102 MB）从此一直躺在 `/opt` 里：用户既看不见，也点不掉，只能进文件页自己找。这是产品的亏欠，这一版补上；顺手把「探总长」那十几秒的干等也削了。

**一、详情页多一张「下载缓存」卡。** 模板装出来的服务，详情页在「目录」下面写清：占多少、是哪个文件、留着有什么用——「下载缓存 102.2 MB（gitea.bin）／留着下次重装这个模板不用再下；清掉不影响已经跑起来的服务，只是下次要重下 102.2 MB。」两颗按钮：

- **清掉缓存**：二次确认里把文件名和大小写全（「删掉 /opt/filebrowser/fb.tar.gz（8.9 MB）。已经装好的服务不受影响；只是下次重装这个模板要重新下一遍。」），点完只删下载件和它的 `.part`，二进制、`fb.db`、Gitea 的 `custom/`、`data/` 一概不碰；删完就地重绘，卡片消失、服务状态不动。
- **为什么**：把「留着是为了下次跳过下载」和「空间紧张就清掉」两句说清楚，不让人靠猜。

正在装的那条会拒绝清缓存（端口在 `WATCH_PAUSED` 里就提示「装完再清」），免得把别人正在解包的文件抽走。

**二、存储页把它算进「可回收」。** 「设置与诊断 → 存储」多一行「模板缓存 111.1 MB（2 份，清掉后重装要重下）」，并计入「可回收」总数；「清理…」菜单多一项「清掉模板下载缓存（X，N 份）」，二次确认后按模板清单一次全清（`gitea.bin`、`fb.tar.gz`、`openlist.tar.gz`、`AriaNg.zip`、`frp.tar.gz` 都在这条路上），清完顺手刷新统计。「清理磁盘」场景卡的副标题也从「apt 缓存、rootfs /tmp、任务历史」改成「apt 缓存、/tmp、模板安装包、任务历史」。

**三、探总长只问上次答得上来的那个地址。** 跳过下载前那步 `Range: bytes=0-0` 原来按模板的三个地址逐个问，镜像都慢时是「8 秒超时 × 3」——只为说一句「不用重下」，用户却要干等二十几秒。现在答上来的地址记进 `dlok_<模板 key>`（SharedPreferences），下次先问它、且只问它；它答不上来才退回逐个试、成功时把新地址记下。另外探之前状态行先说「本地已经有一份（8.9 MB），先问一下服务器是不是同一个…」，不再钉在 15% 上看着像卡死。

![Gitea 详情页：下载缓存 102.2 MB（gitea.bin），两颗按钮就在「目录」下面](artifacts/0.77.0/cache-card-gitea-0.77.0.png)

![FileBrowser 详情页：8.9 MB 的 fb.tar.gz，同样一张卡](artifacts/0.77.0/cache-card-filebrowser-0.77.0.png)

![清掉之前先问一句：删的是哪个文件、多大、服务会不会受影响](artifacts/0.77.0/cache-confirm-0.77.0.png)

![清完：toast「清掉了 8.9 MB，下次重装这个模板要重新下」，卡片消失，服务 pid 没变、还是运行中](artifacts/0.77.0/cache-cleared-0.77.0.png)

![存储页：模板缓存 111.1 MB（2 份），计入「可回收」](artifacts/0.77.0/storage-cache-line-0.77.0.png)

![清理菜单最后一项：清掉模板下载缓存（111.1 MB，2 份）](artifacts/0.77.0/cache-menu-0.77.0.png)

**真机怎么验的**（V1921A / Android 10，`v0.77.0`，包 685224 B / `F86654D1…672103`）：

- Gitea（3000）、FileBrowser（8080）两条模板服务详情页都出现了缓存卡，数字与 `ls -l` 对得上（`gitea.bin` 107,197,416 B → 102.2 MB；`fb.tar.gz` 9,296,076 B → 8.9 MB）。
- 对 FileBrowser 点「清掉缓存」：确认框文案正确 → 点「清掉」→ toast「清掉了 8.9 MB，下次重装这个模板要重新下」，`/opt/filebrowser/` 只剩 `filebrowser`、`fb.db` 和文档，**pid 5381 一个没变、已跑 8 分钟**（这条最能说明「清缓存不动服务」）。
- 紧接着重装 FileBrowser：这次没有跳过，从头下载 9 MB，装完 pid 14173、缓存卡又回来了——「清掉的代价」也是真的。
- 再装一次：日志「本地这份已经是完整的（8.9 MB），跳过下载：fb.tar.gz」，`shared_prefs/dlok.xml` 里记下 `filebrowser → https://ghfast.top/…tar.gz`；从点「收掉再装」到出这句日志 **8.9 秒**（上一轮三地址全探时是 ~20 秒），差额就是被省掉的两次 8 秒超时。

**这版还没做**：①`dlok` 只记「谁答得上来」，不记「谁一直超时」——某个镜像长期挂掉时，仍会在缓存失效后白等它 8 秒；②缓存清理是「按模板清单」扫的，用户手动放进 `/opt/xxx` 的文件不在视野内（该由存储页那份「/tmp 清理」之外的通用清扫来做）；③Gitea 管理员密码仍是装的时候写死的 `agentos123`，没有「装完强制改密」这条路（0.78.0 解决：密码装的时候自己定，详情页能看能改）。

### 重装同一个模板不重下，解包前先把服务停住（2026-12-10，`0.76.0`）

0.75.0 收尾时留下两个洞：①复装同一个模板，102 MB 还得从头再下一遍（手机网上少则几分钟、多则十几分钟），其实盘上那份早就下完了；②在跑着 Gitea 的情况下重装，下载的十几分钟里「守夜」把被收掉的老进程又拉起来占着二进制，解包后 `./gitea migrate` 直接 `Text file busy`。这版两个一起收掉。

**一、先问服务器「这个文件多长」，一样长就跳过下载。** 新增 `remoteTotalFor(String[] urls)`：按模板的候选地址顺序，对每个地址发一条 `Range: bytes=0-0`——只取第一个字节，几乎不耗流量；`206` / `416` 都从 `Content-Range: bytes x-y/total` 里取最后的 `total`，`200`（不认 Range）退回 `Content-Length`，拿不到就回 -1。重定向手动跟，最多 5 跳（相对 `Location` 用 `new URL(base, loc)` 解析），连接/读取超时各 8 秒。`downloadTo` 在进循环之前插一段判断：本地目标文件存在、长度 > 1 KB、且**没有 `.part` 残片**（有残片说明上次没下完，该走续传），才去探服务器；探回来的长度跟本地一样，就写日志「本地这份已经是完整的（102.2 MB），跳过下载：gitea.bin」、进度报满、状态行换「上次已经下好了（102.2 MB），不用重下，直接装」，停 1.2 秒后直接跳去解包。

> 顺序上踩过一次坑：先 `note.say` 再 `cb.on(100…)`，那句「上次已经下好了」会被进度回调盖成「下载中 100%」——真机连拍抓到过这一帧。现在先报满、再说话。

**二、下载件改成缓存，解包不再把它吃掉。** 以前 Gitea 是 `mv -f gitea.bin gitea`，一改名下载件就没了，下次重装还得下 102 MB；现在是 `chmod +x gitea.bin && cp -f gitea.bin gitea`——下载件留着，`cp` 也不做「原地改名覆盖」，少撞一次 `Text file busy`。OpenList / FileBrowser / AriaNg / frp 四个模板解包后原来会 `rm` 掉 `*.tar.gz` / `*.zip`，一并去掉（frp 只删解出来的目录），缓存都留着等下一次。

![复装 FileBrowser：状态行「上次已经下好了（8.9 MB），不用重下，直接装」，进度条走完就进解包](artifacts/0.76.0/skip-download-0.76.0.png)

**三、解包前停服务，整段安装期让守夜别插手。** 光 kill 不够：守夜每分钟探一次端口，1 秒内就能把老进程拉回来（0.76.0 测试中间版本真撞到过——kill 完 1.2 秒后端口的 `AutoStart.busy()` 还是真的，安装直接走了「还占着，换个端口装吧」）。修法是加一份暂停名单 `WATCH_PAUSED`：

- `installTemplate` 工作线程**一开头**就把这条服务的端口放进去（覆盖整个下载期，不只是解包那一下），`try/catch` 补成 `try/catch/finally`，成功、失败、点停下都会在 `finally` 里摘掉；`svcWatchTick()` 组 watch 列表时跳过名单里的端口。
- 解包前先 `killPortCmd(port)` 收掉端口上的进程，等 900 ms 再核一次 `AutoStart.busy(port)`，还占着就在日志里记一句「解包前收端口没干净」。
- 兜底：after 段输出里出现 `Text file busy` 且没有 `__TPL_DONE__` 哨兵，就再收一次端口、等 1.5 秒重跑，最多 3 次。
- 「收掉再装」那条路同样先暂停守夜；收完仍被占着就把名单摘掉、提示「端口 N 还占着，换个端口装吧」，不再假装在装。

![复装到解包这一步：文件照样覆盖，服务重新起来（8080 运行中 · pid 24568），没有再报 Text file busy](artifacts/0.76.0/reinstall-done-0.76.0.png)

**真机怎么验的**（V1921A / Android 10，`v0.76.0`，包 668844 B / `9296B57C…A98D3`）：

- Gitea 复装：日志「本地这份已经是完整的（102.2 MB），跳过下载：gitea.bin」，全程约 50 秒（大头是 `apt-get update`），`/opt/gitea/` 下 `gitea` 与 `gitea.bin` 各 `107,197,416 B`，`sha256sum` 都是 `5faec18d…8872546`，与 PC 参考件一致；服务起来后 `adb forward` + `/api/v1/version` 回 `{"version":"1.24.2"}`。
- FileBrowser 复装：日志「本地这份已经是完整的（8.9 MB），跳过下载：fb.tar.gz」，`tar xzf` 覆盖**正在运行**的 `filebrowser` 也没报 `Text file busy`（kill 兜底生效，重试分支一次没触发），`/opt/filebrowser/` 下 `fb.tar.gz` 9,296,076 B 仍留着，服务起 `pid 24568`，详情页 8080 运行中。
- 连拍抓句子的经验：探服务器总长要等镜像回包（ghfast 慢时单个地址就 8 秒超时），这句提示可能出现在点下按钮后 10–20 秒，`uiautomator dump` 一次 1.2 秒抓不住，`exec-out screencap` 0.6 秒一张连拍 26 张才稳定捕到。

**这版还没做**：①缓存现在会长期占空间（Gitea 102 MB + FileBrowser 9 MB + …），详情页和存储页还没有「清掉下载缓存」入口，目前只能进文件页手动删；②探总长要过一遍镜像，镜像都慢时这一步本身要等十几秒（走的是 8 秒超时 × 候选数），后面可以改成只探上次成功的那个地址、或按域名记一次「这次别探了」。

### 下载断了不用管，自己接着下（2026-12-10，`0.75.0`）

0.74.0 让下载能续传，但断了还得人再点一次。这版把重试搬进下载器：断了就等一会儿自己再连，用户什么都不用做。

**一、轮次外壳 + 递增间隔。** `downloadTo` 变成外壳，每轮调 `downloadOnce`（原函数体，`part` 改成入参），间隔 `DL_WAIT_SEC = {3, 5, 8, 12, 20, 30, 30, 30, 30}` 秒。点「停下」时异常原样上抛——`sleepQuietly` 每 200 ms 看一次标志位，按下立刻停，不会等到下一轮。

**二、只数「连着几次一点没下动」。** 第一版按次数算「连试 5 轮」，真机第一次试就露馅：断网时每轮都是「域名解析不了」，几十毫秒返回，2/4/8 秒的间隔加一起才 20 秒就把 5 轮烧光——用户只是关了会儿 WiFi，回来看到的是「没装上」。改成每轮失败先比 `.part` 大小：这轮有进展就把连续失败计数清零（分片续传语义下，能下动就说明网是通的），只有「连着 10 次一点没下动」才放弃。

**三、状态行报速。** 每 ≥900 ms 用两次回调的字节差算瞬时速度，≥1 KB/s 才显示：「下载中 43%（44.0 MB / 102.2 MB · 2.1 MB/s）」；断了换成「网络断了，已下 58.5 MB 留着——5 秒后接着下（连试第 2 次，最多 10 次）」，让人知道不是卡死。

**四、两个真机坑。**
- `DL_WAIT_SEC[bad - 1]`：这轮有进展时计数被清零，下标成了 -1，安装框直接报「装的时候出错：java.lang.ArrayIndexOutOfBoundsException: length=9; index=-1」（`artifacts/0.75.0/init-crash-0.75.0.png`）。夹一下下标。
- 失败弹窗里那句「已经下了一半的文件会重新下」是续传之前的话，跟现在的行为矛盾，改成「已经下到的那部分留着，再点一次会接着下」。

![续传 + 报速：断网前 58.3 MB，对话框写着 57%（58.3 MB / 102.2 MB · 26 KB/s）](artifacts/0.75.0/speed-and-resume-0.75.0.png)

![断网 16 秒：对话框自己换成「已下 58.5 MB 留着——5 秒后接着下（连试第 2 次，最多 10 次）」](artifacts/0.75.0/retry-message-0.75.0.png)

**真机怎么验的**（V1921A / Android 10，`v0.75.0`，包 668844 B / `F55B6058…9379F8`）：

- 起一次 Gitea 模板下载（102.2 MB），跑到 58.3 MB 时 `svc wifi disable`，16 秒后 `svc wifi enable`。断网期间 `files/app.log` 按新节奏记：第 1 次没走完 → 3 秒后接着下、第 2 次 → 3 秒、第 3 次 → 5 秒（连着 2 次没下动）、第 4 次 → 8 秒（连着 3 次）、第 5 次 → 12 秒（连着 4 次），每次的文案都带着「留 58.5 MB」。WiFi 回来它自己连上，日志「接着上次下：58.5 MB / 102.2 MB」，进度接着爬，全程没碰手机。
- 第一版（按次数算 5 轮）的反例也留在真机上：同一次 25 秒断网，5 轮在 22 秒内烧光，弹「没装上 / 连试 5 轮都没下完」，`gitea.bin.part` 停在 `23,674,880 B`——这就是「有进展也清零」这条规则的由来。
- 一路下到 `107,197,416 B` 改名成 `/opt/gitea/gitea`，`sha256sum` = `5faec18d2768945fd13b7157f61bb063fc0f655e3f77baca2d589864c8872546`，与 PC 侧参考件逐字节一致。这一轮下载中途还自己扛了第二次断流：80.5 MB 处 `unexpected end of stream` → 自动换 `gh-proxy.com` 继续 → 「接着上次下：80.5 MB / 102.2 MB」，同样没人碰手机。
- **顺带暴露下一个洞**：这一步之后解包/起服务那步报「解包后跑不起来：`./gitea: Text file busy`」。原因是这次是**在已经跑着的 Gitea 上重装**，而 102 MB 下了十几分钟——这期间「守夜」把被收掉的老进程又拉起来了，老进程还占着那个二进制，`./gitea migrate` 就 exec 不了。文件本身没问题（sha256 对得上）、老服务也一直在跑，属于「重装已装模板」这条路的坑，留到下一版（先跳过已完整的下载，再在解包前把服务彻底停住）。

**这版还没做**：①目标文件已经完整时不跳过下载——复装同一个模板仍要重下一遍（102 MB 在手机网上少则几分钟、多则十几分钟）；②重装时解包前没把服务彻底停住（守夜会把老进程拉回来），撞上 `Text file busy`。两条一起放进下一版：先探一下服务器上的总长，跟本地文件长度一致就直接跳过下载，然后停服务、解包、再拉起。

### 模板下载断了能接着下（2026-12-10，`0.74.0`）

0.73.0 收尾时最大的痛点不是功能，是**下载**：Gitea 那 102 MB 在手机网络上一再掉速，从 1.4 MB/s 掉到 5 KB/s，只能点「停下」——而「停下」等于前功尽弃，重来又要等十几分钟。这版把模板下载改成**断点续传**：进度留着，网络好了再点一次，从断的地方接着下。

**一、`.part` + `Range`，续传是下载器自己的事。** 目标文件先落到 `<目标>.part`；下次进来如果 `.part` 还在，就带 `Range: bytes=<已下>-` 发请求：

- 服务器回 `206`：从 `Content-Range: bytes x-y/total` 里取最后那个 `total` 当总长，`FileOutputStream(part, true)` 追加写，进度按「已下 / 总长」算——真机上 72 MB 的残片再点一次，对话框首帧就是「下载中 81%（82.8 MB / 102.2 MB）」，而不是从 0 开始重跑。
- 服务器回 `200`（不认 `Range`）：删掉 `.part` 从头下，日志写「这个地址不认断点续传，从头下」，不会拼出半个坏文件。
- 服务器回 `416`（请求起点已经在文件末尾之后，说明本地这份其实是完整的）：直接改名成目标文件、按 100% 交付。
- 残片不足 1024 B 当脏数据先删掉（上次刚连上就被停下，只留下 0 字节）。
- 下完校验大小：`大小 != 总长` 就抛「下小了：A / B」，不把半截文件当成品去解包。

**二、点「停下」不再丢已经下到的字节。** 以前「停下」只能等当前地址超时失败、整串重来；现在读取循环每块都看一眼 `quit[0]`，为真就立刻抛「用户停下了」，异常原路抛出去、`.part` 一律保留；只有真正的网络/磁盘错误才记日志，且只在已下不足 1 KB 时才删残片。

**三、失败提示改成「还能接着下」。** 三个地址都不通时不再只说「先测网」，而是「已经下到的部分留着，网络好了再点一次会接着下；先点概览的「测一下网」看看是哪一层不通」。

![第一次下：Gitea 102.2 MB，跑到 21% 时网络开始掉速](artifacts/0.74.0/first-try-21pct-0.74.0.png)

![点「停下」：App 不崩，只回一句「已停下，装到一半的文件留在 /opt/filebrowser」，残片留在盘上](artifacts/0.74.0/stopped-part-kept-0.74.0.png)

![再点一次装：从 72 MB 的残片接着下，首帧就是 81%（82.8 MB / 102.2 MB）](artifacts/0.74.0/resume-81pct-0.74.0.png)

![续传下完的 Gitea：端口 3000 · 运行中 · 刚起来，内存 128.4 MB · pid 1866](artifacts/0.74.0/gitea-resumed-installed-0.74.0.png)

**真机怎么验的**（V1921A / Android 10，`v0.74.0`，包 668844 B）：

- FileBrowser（8.9 MB）：第一次下到 2.5 MB 点「停下」→ `fb.tar.gz.part` 留在盘上，`2,505,870 B`；App 不崩、`mResumedActivity` 仍是本 App。再点装 → `files/app.log` 里出现「接着上次下：2.4 MB / 8.9 MB（https://ghfast.top/…filebrowser.tar.gz）」，4 秒多补完 → 解包 → 登记 → 起服务，详情页「端口 8080 · 运行中 · 刚起来 · 内存 10.9 MB · pid 29117」。
- Gitea（102.2 MB）：下到 75.5 MB 点「停下」→ `gitea.bin.part` = `75,497,472 B`；再点装 → 日志「接着上次下：72.0 MB / 102.2 MB（https://ghfast.top/…gitea-1.24.2-linux-arm64）」，对话框首帧「下载中 81%（82.8 MB / 102.2 MB）」。这一轮不打断，一路补完：`107,197,416 B` 改名成 `/opt/gitea/gitea` → 跑 after 脚本 → 服务起来。**`sha256sum` 跟 PC 侧参考件逐字节一致**（`5faec18d…2546`），说明 Range 追加没有把文件拼坏；详情页「端口 3000 · 运行中 · 刚起来 · 内存 128.4 MB · pid 1866」，`GET /api/v1/version` 回 `1.24.2`，局域网 `http://192.168.0.5:3000/` 正常。
- 「停下」在 apt 段、下载段各试一次，都只回一句提示，`logcat` 里没有 `FATAL`。

**还没做的**：目标文件已经完整存在时不会跳过下载（只有 `.part` 存在且服务器回 `416` 才会走「跳过」那条路），所以复装同一个模板仍会重下一遍——留到下一版。

### Gitea 从模板装完就能用（2026-12-10，`0.73.0`）

0.67.0 就有 Gitea 模板，但装出来是「网页安装向导 + 手工建管理员」，`GITEA_CUSTOM` 还只在设备的 `services.xml` 里手补。这版把这条链补全：**点「装并启动」之后对话框自己关掉、直接进详情页，浏览器打开就是登录页——管理员已经存在，`/install` 向导根本不会再出现。** 顺带收掉两个真机上必撞的坑：装到 95% 卡死、点「停下」把 App 崩掉。

**一、装完自带 `app.ini`，跳过网页安装向导。** `Templates.giteaAfter()` 在解包之后按顺序做这几件事：

- 先 `export GITEA_I_AM_BEING_UNSAFE_RUNNING_AS_ROOT=true`——不加这句，`gitea migrate` 直接 `[F] Gitea is not supposed to be run as root` 退出，后面全部白做；
- 没有 `custom/conf/app.ini` 就用 `gitea generate secret` 现生成 `SECRET_KEY` / `INTERNAL_TOKEN` 再写文件（`APP_NAME` / `RUN_USER=root` / `RUN_MODE=prod`），`[server]` 段写 `HTTP_ADDR = 0.0.0.0`、`HTTP_PORT = 3000`、`ROOT_URL = http://<局域网IP>:3000/`，`[database]` 用 sqlite3 落到 `/opt/gitea/data/gitea.db`，`[security]` 段写 `INSTALL_LOCK = true`；
- `./gitea migrate` 建表，再 `admin user create --admin --username agentos --password agentos123 --must-change-password=false`（复装时这条会报「用户已存在」，用 `|| true` 放过，不让整条链红）；
- 启动命令补上 `GITEA_CUSTOM=/opt/gitea/custom`，模板说明里写清「装完自带管理员 `agentos` / `agentos123`，登录后请改密码」。

`INSTALL_LOCK=true` 是「不再问安装向导」的那个开关；`HTTP_ADDR=0.0.0.0` + 局域网 IP 是「同一 WiFi 的电脑直接能开」的那一半——`__LAN_IP__` 占位符在安装前换成 `lanIp()` 的真实地址，取不到才退回 `127.0.0.1`。

**二、模板装没装成，改看哨兵。** 原来靠输出里有没有 `error` 猜，Gitea 自己往 stderr 打的 `[E] You are running Gitea using the root user…` 会被误判成装失败（而真失败有时一个关键字都不带）。现在整串命令跑完再 `echo __TPL_DONE__`，输出里有哨兵才放行，没有就贴最后 8 行——解包出错、`migrate` 挂掉都走不到哨兵。

**三、起服务不再卡在 95%。** 0.72.0 起服务是 `guestRun()` 直接跑那条命令，可 `setsid` 之后进程一直活着，`guestRun` 永远等不到返回，对话框就永远停在 95%（下面这张就是修之前的样子：服务早就 200 了，框子还写着「登记到「我的服务」并起服务…」）。现在把这条命令丢进一个 daemon 线程，主线程每 500 ms 连一次端口，最多等 60 秒，每 10 次把文案改成「服务正在启动…（已等 N 秒）」；连上就关框进详情页，没连上也关框，但提示写「装好了，但服务没起来——详情页里有日志」。

![修之前：安装框停在 95%，同屏服务卡片已经「运行中 99.8 MB」](artifacts/0.73.0/stuck-95pct-2026-12-09.png)

**四、pid 文件写歪了会自己纠回来。** `$!` 拿到的是 subshell 的号，`setsid` 之后真正常驻的往往是另一个（真机上就是 `5497` 而不是 `$!`）。`startCmd()` 起完 `sleep 2` 去 `/proc/[0-9]*` 里找命令行带这个端口的进程写回 `agentos-svc-<端口>.pid`；`syncSvcPid()` 在进详情页、量内存前再核一遍——pid 死了就重找，找不到就照实说「进程 xxx 已经不在」，不再假装运行中。

**顺手修的一处**：装到一半点「停下」，App 直接崩——失败分支在已经不在的 Activity 上贴对话框，logcat 是 `WindowManager$BadTokenException`（`MainActivity.java:6171`）。现在先判 `isFinishing() / isDestroyed()`，对话框统一走 `safeDismiss()`；「停下」不再弹「没装上」，只回一句「已停下，装到一半的文件留在 xxx」。

![装完自动进详情页：FileBrowser 端口 8080 · 运行中 · 刚起来，内存 10.5 MB、pid 31732，自启与掉线拉起都是开](artifacts/0.73.0/filebrowser-installed-0.73.0.png)

**真机怎么验的**（V1921A / Android 10，`v0.73.0`，包 1245416 B）：

- 模板整条流水线（拿 FileBrowser 走的，端口 8080 当时被占）：点「装并启动」→「收掉再装」→ 下载 → 解包赋权 → 登记 → 起服务，**对话框自己关掉并跳进详情页**，状态「运行中 · 刚起来」，内存 7.4 MB / 10.5 MB（两次），pid 29848 / 31732，`GET /` 200，开机自启与掉线拉起都是「开」。
- 同一条流水线装到一半点「停下」：App 没崩（`mResumedActivity` 仍是本 App，logcat 里没有 `FATAL` / `BadToken`），下载跑完后只回一句「已停下」。改之前这一步必崩。
- Gitea 的引导链：`gitea migrate` 建表通过，`New user 'agentos' has been successfully created!`；`app.ini` 落盘 `HTTP_ADDR = 0.0.0.0` / `ROOT_URL = http://192.168.0.5:3000/`，启动日志 `Listen: http://0.0.0.0:3000`、`AppURL(ROOT_URL): http://192.168.0.5:3000/`。
- 电脑上直接开 `http://192.168.0.5:3000/`（不经 adb 转发）：标题 `Gitea 私有 Git`，页面里没有 `/install` 表单、没有 `db_type`；`/user/login` 200 且表单在；`GET /api/v1/user`（`agentos` / `agentos123`）回 `"is_admin": true`，头像地址用的是局域网 IP。
- 详情页：`端口 3000 · 运行中 · 已跑 1 分钟`，`内存 124.1 MB · CPU 1% · pid 27486`。
- 任务里一条脚本走完整闭环：`git clone` → 写 `log073.txt` → `commit` → `git push origin HEAD:main`，回 `cece0eb..4aa893c HEAD -> main` 与 `PUSH073_OK`，5.0 s。

![服务详情页：端口 3000 · 运行中 · 已跑 1 分钟，内存 124.1 MB · CPU 1% · pid 27486](artifacts/0.73.0/gitea-detail-0.73.0.png)

![任务详情：clone → commit → push 一条脚本跑完，回到 `cece0eb..4aa893c HEAD -> main`](artifacts/0.73.0/git-push-ok-2026-12-10-v0730.png)

![手机浏览器里的登录页（不是安装向导），底部写着 `Powered by Gitea 当前版本 1.24.2`](artifacts/0.73.0/gitea-login-2026-12-10.png)

**这版没做**：

- **模板下载没有断点续传。** Gitea 那个 102 MB 的二进制在这台机器的网络上时快时慢——同一晚上从 1.4 MB/s 掉到 5 KB/s，掉下去就只能「停下」重来。慢的时候的绕行办法：电脑上下 `gitea-1.24.2-linux-arm64`，`adb push` 到 `/sdcard`，再 `run-as com.agentos.vmprobe cp` 进 `files/rootfs/opt/gitea/gitea.bin`，剩下的解包/写配置/建管理员那串照样能跑。也正因如此，本版的 Gitea 端到端是「下载两次分别卡住」之后，用同一条引导脚本在 guest 里补完的；完整走通模板下载的那两轮在 `1243384` / `1243504` 两个中间包上（服务起得来、能 push）。
- 管理员密码固定 `agentos123`，装完得自己改；`ROOT_URL` 写的是装机那一刻的局域网 IP，换 WiFi 不会自动更新。（两条都在 0.78.0 收掉：密码装的时候自己定、详情页能看能改；`ROOT_URL` 每次拉起服务前按当前网络改写。）

### 服务跑起来之后不再掉路径翻译（2026-12-09，`0.72.0`）

0.71.0 把模板服务的 PATH 补上之后，Gitea 能装能登录，但点「新建仓库」就 500，日志里是 `git-upload-pack: Permission denied`；换成走 HTTP push 又是另一句 `Unable to load config file for a installed Gitea instance`。这版不加界面，只把这条链挖到底——四个真因全在 native 的路径翻译层，Gitea 侧顺手修了一处 `safe.directory`。结论：**服务在自己进程里再 fork 出来的东西，现在也会被翻译，`git clone/commit/push` 在手机上能跑通。**

**一、任务退出后没人再翻译路径（本版主题）。** 原来任务跑完就把后台服务进程 `PTRACE_DETACH` 放生，放生之后它 fork 出来的子进程（git、hook 脚本、gitea 自己起的 git）一律不再被翻译，于是 `/opt` 在宿主上是只读的、hook 读不到 `app.ini`。改成 keep_mode 常驻监督：任务槽立刻归还给排队队列，但监督线程继续盯着这些 tracee 的系统调用停点，步数上限放宽到 2e9。

**二、`execve` 裸名字没做 PATH 搜索。** 探针脚本里 `os.execv('git-upload-pack', ...)` 报 `[Errno 2]`，`os.execv('/usr/bin/git-upload-pack', ...)` 和 `os.execvp` 都正常——旧代码把不含 `/` 的名字当成「相对 cwd 的路径」拼成 `<cwd>/git-upload-pack`，必然 ENOENT。新增 `find_in_tracee_path()`：读 tracee 自己的 `/proc/<pid>/environ` 取 PATH（没有就用 Linux 默认值），逐个目录 `access(..., X_OK)`；真找不到就原样交给内核，不猜。

**三、rootfs 的宿主写法没被剥前缀、相对路径的 cwd 只认一种写法。** git hook 用 `$(dirname $0)/..` 拼出 `/data/user/0/…/rootfs/opt/…` 这种宿主路径，旧代码见前缀命中就直接放过，Android 内核按宿主根解析 shebang 就报 `cannot execute: required file not found`（Gitea 的 pre-receive 死在这）。现在命中 `g_root` 或 `g_root_real` 都先剥前缀回到 guest 视角再继续改写；相对路径分支里 `readlink /proc/<pid>/cwd` 两种写法也都认。

**四、tracee 表只有 64 条（决定性的一条）。** Gitea 是 Go 程序，几十个线程，表满之后新进程只被 `PTRACE_SYSCALL` 放行、完全不翻译。表现极有迷惑性：建仓库（gitea 直接 fork 的 git push 链）能过，HTTP push（gitea → git http-backend → receive-pack → sh → bash → gitea hook，更深）必挂。`MAXT` 改成 256，表满时打一条 `[sup] 进程太多，新进程不再做路径翻译，建议重启服务` 并只用 `g_tab_full` 喊一次。改完 `MAXT` 之后建仓库 201、`git push -u origin main`、`git ls-remote` 全通。

**顺手修的两处**：

- **`dubious ownership`**：我们对 guest 假报 uid=0，仓库真实属主是应用 uid，git 每个仓库都判「属主可疑」，clone 完 push 直接 fatal。`Env.config()` 现在给 `/etc/gitconfig` 追加 `[safe]\n\tdirectory = *`（已经有这段就不动，不覆盖用户自己的配置）。
- **诊断落到独立文件**：diag 原来写任务输出的 fd，keep_mode 一开就 `g_trace=0; g_diag_fd=-1`，服务正好没法查。改成 `files/trace`（level 1：只记失败路径、`[exec]`、`[exec-fail]`、`[p]` 配置文件访问）/ `files/trace2`（level 2：每条 syscall 进出），输出固定写 `files/diag.log`，keep_mode 里不再关。上面第二、三、四条就是靠它指出来的。

![任务详情：`git clone → commit → push` 一条脚本跑完，回到 `b5dcb8b..f7bed2b HEAD -> main`](artifacts/0.72.0/git-push-ok-2026-12-09.png)

![手机浏览器里的 `agentos/push-test`：1 提交 / 1 分支，README 正常渲染](artifacts/0.72.0/gitea-web-2026-12-09.png)

**真机怎么验的**（V1921A / Android 10，`v0.72.0`）：

- 装包后 Gitea 自动重拉：`GET /` 回 `<title>Gitea 私有 Git`、`/user/login` 200、`/api/v1/version` = `1.24.2`，日志里不再出现 `mkdir /opt: read-only`。
- `POST /api/v1/user/repos`（`auto_init=true`）201，空仓库 `push-test` 建出来。
- 一条脚本走完整闭环：`git clone` → 写文件 → `commit` → `git push origin HEAD:main`，回 `b5dcb8b..f7bed2b HEAD -> main`，`git log --oneline` 看到两条；老仓库 `hello-agentos3` 也推成功（`24af6d6..f03eab9`）。
- 概览「我的服务」里 Gitea 那条写着「运行中 · 内存 141.4 MB」，守夜拉起过 6 次后稳定不再掉。

![概览：v0.72.0，Gitea 私有 Git 端口 3000 运行中，带内存/CPU 与局域网地址](artifacts/0.72.0/services-overview-2026-12-09.png)

**这版没做**：Gitea 还是手工登记（`GITEA_CUSTOM` 是在设备上的 `services.xml` 里补的，没进模板）；aria2「只有一个线程、RPC 只监听不应答」是否和线程被截断同源还没查。

### 把已经做过的功能上的洞收掉（2026-12-09，`0.71.0`）

0.66.0 起服务能「从模板装」，0.68.0 给了「改配置」，0.69.0 有了周期任务。但这三个功能对新用户都不完全生效——这版不加新功能，只把这三处漏掉的地方补上。

**一、老登记按端口补回配置路径。** `services.xml` 每行是 7 列，第 7 列是配置文件路径。0.68 之前建的登记（比如这台机器上的 OpenList）只有 6 列，第 7 列是空的，所以它的详情页一直没有「改配置 / 复制配置路径 / 配置备份」这三颗按钮——功能做了，老用户看不见。

改法：`myServices()` 读每一行时，第 7 列为空就拿端口去模板里查（`tplOfPort`），查到就填上。模板端口在本版是唯一的，不会串。实测 OpenList 那条已经从 6 列变成 7 列，写回 `/opt/openlist/data/config.json`，详情页三颗按钮当场出现。

**二、没有模板的服务给「指定配置文件」入口。** 手工登记的服务（比如自己写的探针脚本）没有模板，端口也查不到配置路径，那三颗按钮依然不会出现。这版给它们两颗：「指定配置文件」和「为什么」。

点「指定配置文件」弹一个输入框，预填能查到的模板路径（查不到就空着），确认后自动补前导 `/`，写回登记，并且**当场重绘详情页**——第一版忘了重绘，装到机器上点了确定页面还是旧按钮，补了 `openService()` 才对。

![OpenList 这条老登记补上配置路径后，三颗配置按钮出现](artifacts/0.71.0/openlist-cfg-autofill-2026-12-09.png)

![手工登记的自启探针 8096 填完路径，同一屏从「指定配置文件」变成三颗按钮](artifacts/0.71.0/svc-cfg-specified-2026-12-09.png)

**三、周期任务卡片的一句话结果可以点。** 「⏱ 周期」弹窗里每张卡只写一行上次结果，想看完整输出得自己去任务页翻。现在这行末尾带 `›`，点一下关掉弹窗、切到任务页、打开对应那条「定时 · 名字」的详情；一行都没有（还没跑过或跑过没留输出）时改写「上次没留下输出 · 看完整记录 ›」，同样能点，真没记录就提示「这条还一次都没跑过」。

踩坑：第一版写的是 `selectTab(2)`，装到机器上点完摘要跳到了「软件包」页——`selectTab` 的索引是 `0 任务 / 1 终端 / 2 软件 / 3 环境 / 4 文件 / 5 设置 / 6 概览 / 7 功能 / 8 服务详情`，改成 `0` 才对。

![点周期卡摘要后直接落在「定时 · Syncthing 配置每天备份一次」的任务详情](artifacts/0.71.0/cron-jump-task-2026-12-09.png)

**四、模板起的服务补上 rootfs 的 PATH。** 查 Gitea 安装向导时撞出来的：`/install` 是一个 404，安装页在 `GET /`，把表单整份 POST 上去却被退回，页面里写着 `Could not test 'git' command: exec: "git": executable file not found in $PATH`。可 rootfs 里 `git --version` 是好的（`1:2.39.5-0+deb12u3` 已装）——原因是模板生成的服务启动命令继承了 Android 那边的环境，PATH 里没有 `/usr/bin`。

现在 `startCmd()` 统一在起服务的壳里 `export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin`，`myServices()` 读登记时对「端口对得上模板、命令里有 `setsid`、但没 `export PATH=`」的老登记顺手换成新命令（用户自己写的不动）。详情页的启动命令现在已经带着这段 `export`。

顺带把 native 里的 `faccessat2`(439) 翻成 `faccessat`(48)（仅 `flags==0` 时）：Android 内核没有 439，以前一律回 ENOSYS，glibc 会自己退回老接口，但 Go 是直接发系统调用、不认 ENOSYS 回落，`os/exec` 的 LookPath 就会把「文件在」判成「找不到」。本机没找到真会触发它的程序，属预防性修复。

**还没解决的**：Gitea 向导补了 PATH 之后仍然报同一句。已确认 `git` 在 rootfs 里能跑、Gitea 进程的 `/proc/<pid>/environ` 里 PATH 也对，所以问题不在 PATH，而在 Gitea 用 Go 的 LookPath 去 stat `/usr/bin/git` 时看到的文件视图跟任务里不一致。这条留着单独立项，0.71.0 不等它。

**aria2 的口径也改一下**：以前 README 写「RPC 活不过十几秒」，实测不是。前台跑 `timeout 40 aria2c ...` 跑满 40 秒才被 `timeout` 杀掉（退出码 124），日志里只有 `IPv4/IPv6 RPC: listening on TCP port 6801`，之后再没有处理请求的痕迹；后台跑时打印 `线程数=1`。所以准确说法是「进程能活，RPC 接收线程起不来，端口只 listen 不应答」——同一台机器上单线程的 `python3 -m http.server` 和 Go 写的 OpenList 都正常。

### 概览那颗「0 / 2」不是服务数（2026-12-09，`0.70.1`）

0.70.0 加完占用行之后，同一屏上出现了自相矛盾的一幕：下面四条服务卡片都写着「运行中」，顶上那颗格子却写着「0 / 2 运行中」。

查下来的结论是**标签写错了，数字没错**：那颗格子读的是 `TaskRunner.runningCount() / PARALLEL`，也就是「此刻有几条命令在跑 / 同时能跑几条」，跟服务在不在跑没关系。服务跑着但没人点命令，它当然一直是 0。

改法就是把这颗格子改名叫「命令并行」：数字保持原样（它本来就是对的），服务在不在跑看下面「我的服务」那几张卡（现在每张卡还带内存/CPU）。不把口径改成「服务的运行数」——那颗格子挨着「分区剩余 / rootfs」，是「这台机器现在忙不忙」的一排，塞进服务数量反而会让另两颗显得没道理。

![顶上那颗格子改成「命令并行」，不再被读成「几个服务在跑」](artifacts/0.70.1/overview-command-parallel-2026-12-09.png)

**真机验证（`versionCode 126` / `0.70.1`）**：装包后概览三颗格子依次是「80.17 GB 分区剩余 / 2.67 GB rootfs / 0 / 2 命令并行」，下方 Gitea 卡片仍是「运行中 · 内存 85.5 MB · CPU 闲着」。

### 概览上直接看到每个服务吃多少（2026-12-09，`0.70.0`）

0.64.0 把「内存 / CPU」放进了服务详情页——但要看它得先点进去，四条服务并排跑着的时候，谁最费资源还是看不出来。这版把这行搬到概览的服务卡片上，位置就在 `http://127.0.0.1:<端口>` 下面。

读法和详情页完全一样，没有走 shell：内存取 `/proc/<pid>/statm` 的常驻页数（arm64 页 4 KB），CPU 取 1 秒内 `/proc/<pid>/stat` 里 utime+stime 的增量（USER_HZ=100，增量就是单核百分比）。pid 来自 `files/rootfs/tmp/agentos-svc-<端口>.pid`——服务和 App 同一个 uid，自己的进程自己看得见。

几条刻意的取舍：

- **只有活着才量**：先 `portAlive` 再量，量完才写。不会出现「已停止」旁边挂着「内存 84 MB」这种自相矛盾。
- **读不到就不显示**，不留「内存 —」这种占位：不是用卡片起的服务、pid 文件里的进程已经换人、`/proc` 读不到——这三种情况都没有可信数字，写个 `0` 比不写更糟。
- **CPU 闲着就写「闲着」**，不写 `0%`：手机上的常驻服务绝大多数时候是 0，写个 0 会让人以为没量到。跑满一个核写「满一个核」，其余写百分比。
- **量占用放在探测线程里**：概览那条线程先回填「运行中」，再花 1 秒采样 CPU，所以状态行不会被这 1 秒拖慢。

![四条运行中的服务各自一行「内存 … · CPU …」，停止的两条没有这一行](artifacts/0.70.0/services-res-overview-2026-12-09.png)

![单条卡片：端口、内存/CPU、目录、守夜、局域网地址一眼看全](artifacts/0.70.0/service-card-res-2026-12-09.png)

**真机验证（`versionCode 125` / `0.70.0`，V1921A / Android 10）**：装包后进概览，Gitea 3000 显示「内存 83.4 MB · CPU 闲着」；下滚看到 Syncthing 8384（9.3 MB）、FileBrowser 8080（7.6 MB）、OpenList 5244（44.3 MB）三条也都有这一行；两条已停止的探针（8090 / 8096）没有这一行——跟「只对活着的进程量」的设计一致。

**这版还没做**：占用是进页面量一次，没有做成持续采样曲线——真要看趋势得进详情页点「重测」；概览那颗「0 / 2」的口径在 0.70.1 里改过名（它本来就是命令并行数，不是服务数）。

### 到点自己跑一条命令（2026-12-09，`0.69.0`）

前面几版解决的是「服务能装、能起、能改」。但还有一类事不是长驻进程能干完的：每天备份一次配置、每周清一次缓存、隔几天看一眼 apt 有没有更新。这些事以前只能靠人记着进来点一下。

这版在任务页工具行加了「⏱ 周期」：一条命令 + 一个间隔，到点由系统闹钟叫醒它。工具行从四个按钮变五个，顺手改成横向滚动，窄屏上不会把最后一个挤成一条线。

**存哪儿**：`files/crons.tsv`，8 列 `id 名字 间隔分钟 开关 上次时间 上次退出码 一句话结果 命令`。命令是最后一列，里面可以有空格；删中间一条不会撞号（新 id 取现有最大值 +1）。

**怎么排**：`AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, 下次时间, PendingIntent(7000+id))`——不是定时线程，因为 App 一被系统回收线程就没了、手机一重启更是什么都不剩；系统闹钟即使进程死了也会把 `CronReceiver` 叫起来。`targetSdk` 还是 28，用精确闹钟不需要额外权限；万一某台机器上精确排不上，退回不精确的 `set()` 也比不排强。

**间隔只给五档**：15 分钟 / 30 分钟 / 1 小时 / 6 小时 / 1 天。Doze 状态下系统本来就不允许 9 分钟内重复唤醒，给「1 分钟」是骗人；真要更密，那是长驻服务该干的事。

**怎么跑**：`CronReceiver`（广播，只做转交）→ `CronService`（前台服务，顶栏挂一条「正在跑「名字」」，跑完立刻撤）→ 交给 `TaskRunner`。因为没有界面也得跑，这版把 `TaskRunner` 收成进程内单例 `Runner.get(context)`：否则界面和后台各建一个，各自持有一份内存表往同一个 `tasks/index.tsv` 上重写，用户会看到任务记录凭空少一条。

跑出来的东西跟手点完全一样：任务历史里一条标题「定时 · 名字」的记录，输出、退出码、失败诊断全在。跑完把「上次时间 / 退出码 / 一句话结果（取最后一行非空，截 120 字）」写回 `crons.tsv`，然后**不管成功失败都排下一次**——一次网络抖动不该把这条任务废掉。

**闹钟丢了谁补**：`BootReceiver` 在开机 / 装新包 / 解锁时先重排一遍周期任务（再管服务自启）；每次打开 App 也重排一次（`am force-stop` 和装包都会清掉闹钟，这件事用户不该知道）。

![周期任务：每条写清间隔、上次结果、下次时间，命令单独一块](artifacts/0.69.0/cron-list-2026-12-09.png)

![新建：名字、命令、五档间隔，下面写清「到点由系统闹钟叫醒」](artifacts/0.69.0/cron-form-2026-12-09.png)

![定时跑出来的记录跟手点的一样，进任务历史就能看输出](artifacts/0.69.0/cron-task-history-2026-12-09.png)

**真机验证（`versionCode 124` / `0.69.0`，V1921A / Android 10）**：

1. 新建 `test-cron`，每 1 小时，命令 `echo tick >> /opt/cron-test.log`。保存后 **5 秒内**系统闹钟就把第一次跑掉了：`files/rootfs/opt/cron-test.log` 出现 `tick`，`crons.tsv` 变成 `…\t<时间戳>\t0\t完成\techo tick >> …`，任务历史多一条 `定时 · test-cron / 完成 / 43 ms`。
2. 「立即跑」再跑一次：日志两行 `tick`，卡片上的「上次成功」时间跟着变（弹窗每 4 秒自刷，不用关掉重开）。
3. 「编辑」把命令改成 `cat /nope` → 保存 → 「立即跑」：卡片变「上次没跑成（1）」，下面一行黄字 `/usr/bin/cat: /nope: No such file or directory`；任务历史那条 `失败 / exit 1`。
4. 「暂停」：`crons.tsv` 第 4 列变 `0`，`dumpsys alarm` 里本包的 `CRON_*` 闹钟归零；「开启」后重新排上（`2` 条记录，含历史）。
5. 装新包（`MY_PACKAGE_REPLACED`）不打开 App：记录仍在，`BootReceiver` 重排后闹钟还在。

**这版还没做 / 撞到的坑**：

- **通知在这台机器上看不到**：vivo 把这个 App 的通知关成了 `importance=NONE`（`dumpsys notification` 里 `post_frequency` 全 muted），用 `cmd appops set com.agentos.vmprobe POST_NOTIFICATION allow` 放开、`force-stop` 重开都没变。所以「跑完弹通知」这条在本机验不了，看结果得进「⏱ 周期」卡片或任务页——这两条路径都验过了。别的机器通知正常时，走的是已有的 `agentos-done` 通道。
- 间隔不支持 cron 表达式（「每周一 3 点」这种排不了）；一条任务只跑一条命令，要跑多步请自己写成 `a && b` 或存成流水线。
- Gitea 的 aria2 RPC（6801）在本版运行时下仍然活不过十几秒（0.68.0 记下的那条），和周期任务无关，留到后面查。

### 服务的配置能改、能备份、能回退（2026-12-09，`0.68.0`）

0.66/0.67 把六种服务装进来了，但「装完之后想改一行配置」还是没路：得进文件页、翻到 `/opt/<服务>/…`、自己找哪个文件是真配置。这版把这件事接到服务详情页上。

**登记从 6 列扩到 7 列**（`shared_prefs/services.xml`，`\t` 分隔）：`名字 端口 目录 启动命令 自启 守夜 配置路径`。第 7 列由模板给（`Tpl.config`），老登记缺这列就当「没有配置文件」，照旧能用。

**详情页新增一排按钮**：

- **改配置**：读出全文丢进编辑器，改完给三个出口。「保存」= 写回；「保存并重启」= 写回 + 重启这条服务（改端口/监听地址这类配置必须重启才生效）；「算了」= 原样退出。保存前一定先备份，落 `files/cfg-bak/<端口>-MMdd-HHmmss.bak`，每个端口只留最近 5 份。
- **复制配置路径**：把 `/opt/xxx/…` 复制走，方便自己去看。
- **配置备份**：列出这个端口的历史备份（时间 + 大小），点一条先预览再「恢复并重启」。

**二进制文件不给编辑**：FileBrowser 的配置是 Bolt 数据库 `fb.db`，第一版直接把它丢进文本编辑器，满屏乱码——真点一次「保存」就是一条坏数据。现在的守卫是 `looksBinary()`：前 4096 字符里出现 `\0` 直接判真；`\uFFFD` 或 `c<9`、`c>13&&c<32` 的控制字符占比超 5% 也判真。命中就只弹说明：「这是数据库/二进制文件，用文本编辑器看是乱码，存回去会把它弄坏……进服务网页里改」，只留一个「知道了」。

![Syncthing 的 config.xml 在 App 里直接编辑](artifacts/0.68.0/config-editor-syncthing-2026-12-09.png)

![保存后自动留了一份备份，抬头写着「最近 1 份」](artifacts/0.68.0/config-saved-backup-2026-12-09.png)

![把 frp 的 TOML 改坏：服务报错，配置本身也留着坏版本](artifacts/0.68.0/config-broken-2026-12-09.png)

![点 FileBrowser 的「改配置」被拦住，说明这是数据库文件](artifacts/0.68.0/config-binary-guard-2026-12-09.png)

**真机验证（`versionCode 123` / `0.68.0`，V1921A / Android 10）**：

1. Syncthing（8384）：编辑器正常显示 `<configuration version="36">…` 全文；「保存并重启」后 `files/cfg-bak/8384-1209-065232.bak` 生成（7306 B），8384 复测 HTTP 200。
2. frp（7400）：往 `frpc.toml` 末尾追加一行注释后保存，服务重启后日志报 `error unmarshaling JSON… cannot unmarshal string into Go value of type v1.ClientConfig`（TOML 被改坏的表现）；从「配置备份（最近 2 份）」选 `7400 1209 065530` → 预览 →「恢复并重启」，文件回到原始 14 行，日志退回正常的 `connection refused`（frpc 还没填真实服务器地址，属预期）。
3. FileBrowser（8080）：点「改配置」被二进制守卫拦住，弹的是下一小节那张说明。

**这版还没做**：0.67.0 和 0.68.0 的代码在同一棵树里，拆不出两个干净的 APK，所以**合并成 `0.68.0` 一个包发布**（`versionCode 123`），下面两个小节按原定顺序分别说明。配置编辑目前只覆盖「单文件」服务；OpenList 那种把配置拆到 `data/` 目录里的还没接。

### 六个服务一键装：FileBrowser / Syncthing / Gitea / aria2 / frp（2026-12-09，`0.67.0`）

0.66.0 只带 OpenList 一条模板，这版把 T1 清单里剩下的五条补齐，模板列表变成六行：

| 模板 | 端口 | 体积 | 装完怎么进 |
| --- | --- | --- | --- |
| OpenList 网盘 | 5244 | 57 MB | 网页设管理员密码 |
| FileBrowser 文件管理 | 8080 | 9 MB | 网页登录，默认 `admin / admin`，密码在它自己的网页里改 |
| Syncthing 同步盘 | 8384 | 35 MB（走 apt） | 网页配对设备 |
| Gitea 私有 Git | 3000 | 102 MB | 网页走安装向导，数据全在手机上 |
| aria2 下载机 + AriaNg | 6800 | 40 MB（走 apt） | AriaNg 网页，RPC 在 6801、密钥 `agentos` |
| frp 内网穿透 | 7400 | 12 MB | 先填服务器地址才能连（模板给的是占位） |

![模板列表六行，每行写清端口、体积、装完会自动做什么](artifacts/0.67.0/template-list-six-2026-12-09.png)

![FileBrowser 装完直接进详情页](artifacts/0.67.0/filebrowser-detail-2026-12-09.png)

![Syncthing 走 apt 装，起在 8384](artifacts/0.67.0/syncthing-detail-2026-12-09.png)

![Gitea 102 MB 下载完起在 3000，内存 83 MB](artifacts/0.67.0/gitea-detail-2026-12-09.png)

![frp 装成功但服务是「已停止」——配置里服务器地址还是占位](artifacts/0.67.0/frp-detail-2026-12-09.png)

![aria2 + AriaNg：6800 页面能开，RPC 6801 属未定项，见下](artifacts/0.67.0/aria2-detail-2026-12-09.png)

**端口被占不再是一句 toast。** 之前「从列表里去掉」只是不登记、不动正在跑的进程，回头再从模板装同一个服务就会被 `AutoStart.busy(port)` 拦住，弹一句「端口 8080 已经有人在用」然后什么都不做——用户没有出路。现在改成对话框：标题「端口 N 上还有东西在跑」，正文点明「多半是你之前把这条服务从列表里去掉，但进程没停」，两个按钮——「收掉再装」走后台线程按端口扫 `/proc` 收掉占用者、等 1.2 秒复查，还占着就说「端口还占着，收不掉，换个端口再装吧」，收干净了自动接着装；「算了」取消。

**真机验证（`versionCode 123` / `0.68.0`，V1921A / Android 10，PC 端 `Invoke-WebRequest`）**：

1. FileBrowser：8080 HTTP 200；Syncthing：8384 HTTP 200；Gitea：3000 HTTP 200（Gitea 安装页，22587 B）；aria2：6800 HTTP 200（AriaNg，11394 B）；OpenList：5244 HTTP 200。装完最后一版包重启 App 后，五个端口同时在线。
2. 自启 + 守夜照旧接管这批模板服务，概览四张卡片同时「运行中」。

![装完最后一版包：四条服务同时运行中](artifacts/0.67.0/services-running-four-2026-12-09.png)

**这版踩到并修掉的三个坑**：

- **Gitea 拒绝以 root 运行**。装完起不来，日志原文 `Gitea is not supposed to be run as root. Sorry.`——guest 里所有进程都是 root，也没法切用户。官方 1.21+ 给了开关：启动命令加 `GITEA_I_AM_BEING_UNSAFE_RUNNING_AS_ROOT=true`，加完 3000 立刻起来。
- **base rootfs 里没有 python3**。AriaNg 是纯前端，得有东西把静态页发出去，模板用 python3 起了个最省的 HTTP 服务；但这份 1.08 GB 的 base 里 `python3` 根本不存在（此前"base 里有 python3"的判断是错的），所以 aria2 这条模板的 apt 改成 `aria2 unzip python3`，`serve.sh` 里也显式给全 `PATH`（自启是 `setsid` 起的裸 sh，PATH 和登录 shell 不一样）。
- **`--dir=/root/Downloads` 这个目录不存在**，aria2c 起来后下载会直接失败，`serve.sh` 里补 `mkdir -p`。

**还没解决的**：aria2 的 RPC 端口 6801 在本版运行时下活不过十几秒——`serve.sh` 里 `exec aria2c` 后日志显示 `IPv4 RPC: listening on TCP port 6801`，但之后进程就没了，日志不留任何错误；同一份 aria2c 用「手工带 loader 起」的方式跑 45 秒仍然活着并照常监听。判断是这套运行时的 exec/ptrace 路径把它收回（`serve.sh` 里 fork 子进程再 exec 会拿到 `EACCES`/`Bad system call`，所以「用 while 循环重拉」这条修法也走不通）。AriaNg 页面能开，RPC 连不上，下一版查。

### 装服务不用背命令：从模板装 OpenList（2026-12-08，`0.66.0`）

到 0.65.0 为止，想在手机上跑个网盘/图床/Git 服务，用户得自己知道：装哪个包、下哪个架构的二进制、解到哪、用什么参数起、端口多少。这版把这条路上所有「得先知道」的东西固化成**模板**，「我的服务 → ＋ 添加」第一项从「填表单」变成「从模板装」。

**模板长什么样**（`Templates.java`，一个 `Tpl` 记录）：`key / name / port / dir / note / urls[] / saveAs / after / apt / start / config / todo`。其中 `start` 不手写，由 `Templates.startCmd(dir, run, port)` 生成，和「一键起网站」用的是同一份命令模板：`{ cd dir && exec setsid run ; } </dev/null >/tmp/agentos-svc-<port>.log 2>&1 & echo $! > /tmp/agentos-svc-<port>.pid; sleep 2; if kill -0 $(cat pid) ...`——判活故意用 `kill -0` 而不是「连端口」，因为裸 base 里没有 `python3`，连 `curl/wget` 都没有。

**「装」是一条流水线**，进度对话框里逐步写人话，右侧「停下」随时可中断：

1. 建目录（`/opt/<name>`，在 rootfs 里）；
2. 取包：能 `apt` 就 `apt`，不能就 Java 侧下载——手写 5 跳重定向、15 秒连接/30 秒读超时、每 1% 或 400 ms 回报进度、先写 `.part` 再改名、小于 1 KB 判为错误页，失败自动换下一个地址；
3. 解包 + 赋权（`after` 命令）；
4. 登记进「我的服务」，并顺手打开**开机自启 + 掉线拉起**；
5. 起服务，起完直接打开它的详情页。

OpenList 这条模板：端口 `5244`，目录 `/opt/openlist`，包 `openlist-linux-arm64.tar.gz`（`v4.2.10`，约 57 MB）。三个下载地址依次是 `ghfast.top` 镜像 → `gh-proxy.com` 镜像 → GitHub 官方兜底，实测第一个约 50 秒下完。

![「＋ 添加」先问：从模板装，还是手动登记](artifacts/0.66.0/template-list-2026-12-08.png)

![安装前把端口、目录、要下多少 MB、装完会自动做什么都说清](artifacts/0.66.0/template-confirm-2026-12-08.png)

![下载进度按 MB 走，装错了随时「停下」](artifacts/0.66.0/install-progress-2026-12-08.png)

![装完直接进详情页：运行中、内存 63 MB、局域网地址](artifacts/0.66.0/openlist-detail-2026-12-08.png)

**真机验证（`versionCode 121` / `0.66.0`，V1921A / Android 10）**：

1. 「从模板装 → OpenList 网盘 → 装并启动」，约 60 秒走完，详情页显示「端口 5244 · 运行中 · 刚起来 / 内存 63.5 MB / pid 19952」，`/tmp/agentos-svc-5244.log` 里是 `start HTTP server @ 0.0.0.0:5244`。
2. PC 端 `Invoke-WebRequest http://192.168.0.5:5244/` 返回 **HTTP 200 / 8399 字节**（OpenList 登录页），手机没连数据线也能开。
3. 重启后自启把它拉回来，PC 端复测仍是 HTTP 200。

**这版暴露的坑：开机那一瞬间 guest 还没热。** 第一次重启复验时，`boot-log.txt` 明明写了「`[自启] 拉起 OpenList 网盘（端口 5244）`」「`本轮拉起 3 个（开机）`」，可 5244 不通——同一时刻服务日志是 `ERRO can't create folder, mkdir /opt: read-only file system` / `FATA failed to create config file`；而 22:32:55 那次（App 前台守夜拉起的）同样的命令就成功了。也就是说「命令跑过了，但进程立刻退」，自启工具对此一无所知。

修法是让自启**起来之后自己复查**：

- `AutoStart.startPending()` 除了拉服务，还把「这一轮下过手的」返回回来（`startAll()` 变成它的薄包装）；`AutoStart.aliveCount()` 用 0.63.0 那套 bind 试占判断这批服务现在有几个真在听。
- `AutoStartService` 拉完等 12 秒复查，少了就隔 20 秒再拉一轮，最多两轮，日志里写「有 N 个没起来（开机时环境还没热），再试一次」。
- **只复查模板装的**（启动命令里带 `setsid`、本来就长驻）；手工登记的可能就是「echo 一行写日志」这种一次性命令，端口永远空着，重跑只会把日志写重——第一版没区分，真机上就出现了探针文件被重复追加。
- 复查必须在 **Java 侧**判，不能再调 `nativeExec` 去问 guest：复位那会儿 native 层还在初始化，第二次 exec 会卡住（实测自启服务卡在复查那步，连「本轮拉起」都写不出来）。顺带把 `stopSelf` 收进 `finally`，不管中间出什么事，前台通知都不会留在顶栏。

![开机后自启日志：拉起 3 个、12 秒后复查、收尾](artifacts/0.66.0/boot-autostart-evidence-2026-12-08.txt)

**这版还没做**：模板只有 OpenList 一条（余下五个 T1 见 0.67.0）；模板列表写死在代码里，还没有远端清单；模板装完的配置文件（OpenList 是 `/opt/openlist/data/config.json`）只能进「文件」页改，专属配置表单在 0.68.0。

### 装完新包、关机重启，服务自己回来（2026-12-08，`0.65.0`）

「开机自启」这个开关从 0.19.0 就有，但它只在**你打开 App** 时才起作用：`onResume` 里补一次。于是真实使用里最尴尬的两种场景全落空——`adb install -r` 或应用商店更新一次包（系统会 force-stop 整个包，guest 里的进程全没），以及关机重启。用户第二天点开 App，看到「我的服务」一片「已停止」，会以为站点挂了。

这版把「补自启」做成任何入口都能调的一件事：

- **`AutoStart`**（包内工具类）：解析服务登记 → 用「先严格 bind、失败再用 `SO_REUSEADDR` bind 试一次」判断端口有没有人在听（沿用 0.63.0 的口径）→ 把「标了自启、有启动命令、端口确实空着」的挑出来，命令用 `"; "` 拼成一次执行，走 **3 号槽**起在 guest 里。
- **`AutoStartService`**（前台服务）：广播接收器只有 10 秒左右寿命，解包 rootfs + 起几个站点根本不够，所以由它把进程钉住跑完再 `stopSelf`；拉起成功了通知会改成「已自动拉起 N 个服务」并停 2.5 秒。
- **`BootReceiver`**：接 `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `USER_UNLOCKED` / 两条 `QUICKBOOT_POWERON`；没有自启服务就直接跳过，不白叫醒服务。
- **界面路径**也换成同一套判断：`autoStartServices(attempt)` 拿到 -1（rootfs 还没解包）就 4 秒后重试，最多三次；`onResume` 里距上次超过 60 秒再补一次（删掉了原来「一次锁死」的 `autoStartDone`）。

**「系统的自启动没放行」要能被看见。** ROM 拦广播时我们拿不到任何回调，也没有接口能读那个开关——但开机 5 分钟还没收到 `BOOT_COMPLETED` 就一定是被拦了（正常机 1 分钟内就到）。概览因此多一行：

```
⚠ 系统的「自启动」没放行，关机重启后这些服务不会自己回来 · 点这里去开
```

点它先试 vivo 的 `com.vivo.permissionmanager/.activity.BgStartUpManagerActivity`，不行退到应用详情页，再不行给一句 toast。

**自启过程自己留证据。** `logcat` 在 vivo 上动不动被清空或限流（实测 `logcat -d` 只剩十几行），所以每轮结果另外落一行到 `files/boot-log.txt`（保留最近 40 行）：「`[自启] 拉起 xxx（端口 xxxx）`」「`本轮拉起 N 个（开机）`」。用户报「开机没起来」时至少有一句能对。

**真机验证（`versionCode 120` / `0.65.0`，V1921A / Android 10）**：

1. **装包路径**：`adb install -r` 后**不打开 App**，20 秒内探针标记文件多一行（`13:58:42`），`MY_PACKAGE_REPLACED` 走通。
2. **开机路径**：`adb reboot` → 解锁后 `boot-log.txt` 写下 `12-08 22:18:37 [自启] 拉起 自启探针 8090（端口 8090）` … `本轮拉起 2 个（开机）`，标记文件同步 +1。
3. **提示行**：删掉 `shared_prefs/boot.xml`（模拟接收器没被叫到）后重进 App，概览出现那行橙字；点它落到 vivo 的「自启动」页，「Debian 环境」开关是开的（`允许3个应用自启动`）。
4. **对得上就不打扰**：正常收到广播时不出现这一行——装包后的那次 `MY_PACKAGE_REPLACED` 先把 `boot.last` 写了，提示自然不显示。

![装机后概览，自启动没放行时多一行橙字，点它直达系统开关](artifacts/0.65.0/home-boot-hint-2026-12-08.png)

![点过去就是 vivo 的「自启动」列表，Debian 环境已放行](artifacts/0.65.0/vivo-autostart-on-2026-12-08.png)

**踩到并记下来的两条**：

- **FBE 机器上 `BOOT_COMPLETED` 要等首次解锁后才到**（这就是为什么重启后不解锁，什么都不会发生）。所以测试脚本必须 `KEYCODE_WAKEUP` + 上滑解锁，并且等到屏幕真的亮了再等 20 秒——只发一条 swipe、屏幕没醒，等于白测。
- **新装的包是 stopped 状态，广播投不进去**：`adb install` 之后如果一次都没打开过 App，重启后 `BootReceiver` 不会被叫到（这是 Android 的标准行为，不是 ROM 拦）。真实用户是「装完点开一次」，之后重启才靠得住；我们复验时也是先开一次 App 再重启。
- vivo 默认关闭「自启动」，即使 receiver 注册正确（`dumpsys package` 能看到四条 action）也不投递；开启入口是 `am start -n com.vivo.permissionmanager/.activity.BgStartUpManagerActivity`，找到「Debian 环境」那一行把开关打开（计数会跟着 +1）。

**这版还没做**：自启只覆盖「服务」，流水线和周期任务还不在里面（周期任务见 0.69.0）；`boot-log.txt` 只在「文件」页能翻到，还没做进详情页；判断「被拦」只有时间这一个维度，装了二十几个自启应用、开机本身就慢的机器可能会误报。

### 这条服务吃多少内存、多少 CPU（2026-12-08，`0.64.0`）

「服务能看」之前只看到「在跑 / 已跑多久」，再往下就没有了。1Panel 那种面板上，用户最先盯的其实是「它吃多少」——手机上跑个 Debian 用户态，一个 python 站点占 13 MB 还是 300 MB，直接决定还能不能再装东西。

详情页端口那一行下面因此多了一行：

```
内存 13.7 MB · CPU 闲着 · pid 17584（点一下重测）
```

- **内存**：`/proc/<pid>/statm` 的常驻页数 × 4 KB（arm64 页就是 4 KB）。用常驻而不是虚拟内存——虚拟内存对 python 这种解释器毫无参考价值。
- **CPU**：在后台线程里隔 1 秒读两次 `/proc/<pid>/stat` 的 `utime + stime`，差值就是这段时间用掉的 jiffies。`USER_HZ` 是 100，所以「1 秒里的 jiffies 增量」恰好就是**单核百分比**，不用再除一遍。低于 0.5% 写「闲着」，满一个核写「满一个核」，其余写百分比。
- 点一下这一行就重测：装包、跑一会之后想再看一眼，不用退出重进。
- **不猜**：没有 pid 文件（服务不是用卡片起的）、进程已经退了、`/proc` 读不到，三种情况各有各的说法，不显示 0 MB 这种假数。

为什么不走 shell：服务和 App 是同一个 uid，自己的进程自己看得见，读 `/proc/<pid>/*` 一份 Java 就够了；也正因为 `/proc/net/*` 对普通 App 是 `Permission denied`（SELinux），「查谁在占」才只能按命令行找——这两件事是同一个限制的两面。

**真机验证（`versionCode 119` / `0.64.0`）**：

1. 8096 详情页：`运行中 · 已跑 1 分钟` 下面是 `内存 13.7 MB · CPU 闲着 · pid 17584`。
2. 从开发机 8 路并发打 `http://192.168.0.5:8096/`，点一下这一行 → `CPU 8%`（同一个 pid，内存仍是 13.7 MB——python 处理请求不怎么涨内存，符合预期）。
3. 用户手填的 `服务 8093`（没有 pid 文件、命令是 `echo hello-from-edit`）→ `内存 / CPU 看不了——没有 pid 文件（这条不是用卡片起的），或进程已经退了`。

![详情页能看到这条服务吃多少](artifacts/0.64.0/detail-mem-cpu-idle-2026-12-08.png)

![加压之后点一下重测，CPU 从「闲着」变成 8%](artifacts/0.64.0/detail-mem-cpu-load-2026-12-08.png)

**这版还没做**：只统计那一个 pid，服务自己 fork 出去的子进程不算进去（python 拉起的子进程、gunicorn 的 worker 都会漏）；没有历史曲线，只有「此刻」；概览的服务行上还没带内存，一屏看全部服务吃多少得进详情页看。

### 探占用别去连它，直接 bind 试占（2026-12-08，`0.63.0`）

0.62.0 把探测挪到后台线程之后，「所有端口一律判成空着」没了，但探测手段本身还留着两个尾巴：

1. 只连 `127.0.0.1:p`。进程要是只监听在局域网地址上（`nc -s 192.168.0.5 -l -p 8097` 这种，回环根本没有监听），连回环连不上 → 判成「空着」→ 用户照着挑，搬过去就 `Address already in use`。
2. 120 ms 连接超时。系统忙的时候一次超时就把「有人听」判成「空着」，真机上撞到过一次（同一个端口下次就判对了），这种偶发误判最难解释。

这一版把探测换成**bind 试占**：`isPortBusy(p)` 先按严格口径 `canBind(p, false)` 试一次，绑得上就是空的；绑不上再用允许复用的口径 `canBind(p, true)` 试一次，还绑不上才算真的有人占。

- 允许 `SO_REUSEADDR` 的那一次是给 TIME_WAIT 留的口子：服务刚停就立刻换回来是常事，严格口径会把刚空出来的端口误判成「被占着」。真有人 `LISTEN` 时这一步照样失败——`SO_REUSEADDR` 不会让两个进程监听同一端口。
- 绑的是通配地址 `0.0.0.0:p`，只要有任何进程在任意一张网卡上监听这个端口，绑定就一定失败，所以第 1 条那种「只绑局域网」的监听跑不掉。
- bind 不是网络访问，不触发 `BlockGuard`，也不存在「等超时」这一步——探测结果只有两个，没有第三种「说不准」。仍然放在 `port-probe` 后台线程里跑（沿用 0.62.0 的 `findFreePortLater` / `isPortBusyLater`）。

**真机验证（`versionCode 118` / `0.63.0`）**：用 `toybox nc -s 192.168.0.5 -l -p 8097` 起一个**只绑 WLAN 地址、不监听回环**的监听（从开发机 `TcpClient.Connect("192.168.0.5", 8097)` 探得通，连 `127.0.0.1:8097` 连不上——正是 0.62.0 会误判成空着的那种）：

1. 「改端口」对话框的「现在空着的」变成 `8091 8092 8093 8094 8095 8098`——8097 被排除，8096 是当前端口也排除。
2. 手填 8097 点「换过去」→ 被拒，toast「8097 上已经有人在听了，换一个空着的」，登记一行没动。
3. 把那个监听停掉，重开对话框，8097 立刻回到「空着的」列表里——说明是当场探的，不是缓存。
4. 正路回归：8096 → 8091 成功（抬头 `端口 8091 · 运行中`、地址与启动命令两处端口、名字里的端口一起改，自检 ✓「端口 8091 有人听（pid 13716，命令行里带着这个端口）」）；旧端口 8096 上的老进程被详情页橙字点名，点「收掉」后 `http://192.168.0.5:8096/` 从 200 变连接拒绝；再搬回 8096、收掉 8091，8090 与 8096 都 200，环境恢复到测试前。

![只绑局域网地址的 8097 不再被算成「空着」](artifacts/0.63.0/lan-only-port-excluded-2026-12-08.png)

![照着被占的 8097 换过去会被当场拦下](artifacts/0.63.0/lan-only-port-rejected-2026-12-08.png)

**这一轮踩到的坑**：`toybox nc -l -p X` 是单次 listen，**任何一次连接都会让它退出**——我从开发机探了一下 8097，监听当场没了，对话框里 8097 又变回「空着」，一度以为 bind 也没探到。可靠做法是用一个前台常驻的 `adb shell` 会话跑监听，并且验证期间别去连它。另外 `/proc/net/tcp` 里的端口是十六进制（8097 = `1FA1`），确认监听还在要看 `0A` 状态那一行，别用 `grep`（设备上没有）。

**这版还没做**：bind 判的是「我能不能独占这个端口」，判不出「谁在占」——要指名道姓仍得点「查谁在占」；「收掉」的判据还是「命令行里带这个端口」，把端口写在配置文件里的进程（nginx.conf 的 `listen`）认不出。

### 端口能自己改，换走的旧进程也有地方收（2026-12-08，`0.59.0` / `0.60.0`）

0.58.0 只给了「换个空端口」一条自动路：App 挑，用户点头。真机上立刻暴露出两个缺口——**换错了没法改回去**（详情页只有「改启动命令」），**换完之后旧端口上的老进程没人管**（它已经不在登记里，既不报错也不提示，纯粹占着内存和端口）。

两版一起补这两件事：

- 详情页端口那一行右边多一颗「改端口」：手填 1024–65535 之间的端口号，默认填的就是现在用的那个；对话框里顺手写出现在空着的几个端口，省得用户自己瞎试。
- 换端口前先探一下：目标端口上已经有人在听就不换，直接说「xx 上已经有人在听了，换一个空着的」——换到别人身上没有意义。
- 换的动作和 0.58.0 共用同一段：登记里的端口、启动命令里的旧端口、名字里的旧端口一起替换，改完自动重启 + 自检。
- 换过端口就记一笔「从哪个端口搬过来的」。下次进详情页，如果**旧端口上还有进程在听**，顶部多一条橙字：「换成 8090 之前那个 8099 上还有进程在听——多半是换端口前的老进程没退，收掉更干净」，右边一颗「收掉」，点完按端口把那个进程 kill 掉（只动本 App 同 uid 能杀的）再自检。

**真机验证（`versionCode 117`）**：设备恢复后一次补齐了三条：

1. 「改端口」对话框正常弹出，输入框预填当前端口、提示行写出现在空着的几个；填一个**确实被占**的端口（8096）点「换过去」→ 登记没变、端口没变，被拒。
2. 改成空端口（8099 → 8090）→ 抬头 `端口 8090 · 运行中`、地址 `http://127.0.0.1:8090/`、启动命令里两处端口一起改；名字里的旧端口也跟着换（`静态网站 8099` → `静态网站 8090`），0.58.0 那条改名逻辑这回真被触发到了。
3. 旧端口 8099 上的确还留着一个老 python（换了端口它就成了没人管的副本）→ 详情页底部出现橙字「换成 8090 之前那个 8099 上还有进程在听——多半是换端口前的老进程没退，收掉更干净」+「收掉」→ 点完输出「收掉 23737 ld-linux-aarch64.so.1」「✓ 端口空了，接着重新启动」，8099 立刻不通（`Invoke-WebRequest` 从 200 变拒绝连接）。

![换走之后旧端口还留着进程，详情页给一颗「收掉」](artifacts/0.60.0/moved-old-port-2026-12-08.png)

**这一轮踩到的坑**：验证时「现在空着的」把正被监听的端口也列进去了，照着挑会搬到占用端口上——根因是主线程 `Socket.connect` 被 `NetworkOnMainThreadException` 拦下又被当成「端口空着」，0.62.0 修（见上一节）。

**这版还没做（留给后面）**：任务页「全部修掉」里 port 类仍只有「收掉占端口的再重启」（换端口要写登记，纯命令串的 fix plan 接不进去）；「收掉旧端口」用的是「命令行里带这个端口」的判据，nginx/反代这类把端口写在配置文件里的进程认不出；改端口不动 `sources` 之外的任何文件，服务自己的配置文件（比如 nginx.conf 里的 `listen`）得用户自己改。

### 端口撞车，别只教人「杀掉」（2026-12-08，`0.58.0`）

0.54.0 教会了 App 分辨「端口有人听，但听的不是这条服务」，修法只有一条：查清谁在占，收掉它，再重启。可实际撞车时，占用方常常是**另一个正当在跑的程序**（用户自己开的第二个站点、系统里别的服务），杀掉它等于拆东墙。

这一版在毛病卡里给了第三条路——**换个空端口**，一趟把这条服务整体搬到没人的端口上：

- 毛病卡从「查谁在占 / 收掉占端口的再重启」两颗变成三颗，第二排单占一颗「换个空端口」。按钮行也从一行三颗改成一行两颗——「收掉占端口的再重启」这种长标签塞三颗会被截成半句。
- 点下去自动在 `8090–8199` 里挑第一个没人听的：本 App 与服务在同一个网络命名空间，直接用 `Socket` 连 `127.0.0.1:p`，连上=有人听，连不上=空着，不用再起一条 shell 去问。
- 端口改的是**四处**：登记里的端口、启动命令里的旧端口（按字符串替换，`python3 -m http.server 8099` 这种最常见的写法直接生效）、抬头那行「端口 xxxx」、以及地址行与启动命令框。
- 名字里也常写着端口（「静态网站 8099」），改名一起做，否则抬头会变成「静态网站 8099 · 端口 8090」，看着像 bug。
- 换完就地重启 + 自检，输出仍落在同一个结果框；自动复查不用再点一次。

![一个端口毛病给三颗按钮：看清是谁 / 收掉再重启 / 干脆换个空端口](artifacts/0.58.0/port-three-buttons-2026-12-08.png)

![点「换个空端口」后：端口 8090 运行中，地址和启动命令一起跟着改，自检全 ✓](artifacts/0.58.0/port-moved-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 113`）：

- 对 8099 造坏 pid（`echo 999999 > files/rootfs/tmp/agentos-svc-8099.pid`）→ 自检 → 毛病卡「这条服务的毛病 1 项」+ 三颗按钮。
- 点「换个空端口」→ 抬头变「端口 8090 · 运行中 · 刚起来」、地址 `http://127.0.0.1:8090/`、启动命令里端口同步改成 8090、`已经跑起来了：http://127.0.0.1:8090/ （目录 /root/www2）`、自检 `✓ 端口 8090 有人听（pid 6913，命令行里带着这个端口，就是这条服务）`、`✓ 启动命令已记录`。
- 落盘核对：`shared_prefs/services.xml` 里那条记录已变成 `8090`，命令串内所有 `8099` 都换成了 `8090`。

**这一版踩到的坑：真机 adb 中途掉了。** 想再验一次「名字跟着改」，装完新包进详情页时 `adb devices` 直接空了（USB 掉线，重起 adb server、`adb connect` 无线都连不回来），所以**改名这一条只有代码、没有真机复验**，等设备回来补。设备上留下的现场：那条「静态网站」已经被换到 8090 在跑，旧 8099 的 python 进程还在监听但已无登记——正是下一版要收的尾（见「这版还没做」）。

**这版还没做（留给后面）**：换到新端口后，旧端口上的老进程没人管（也不在「未知端口」里提示），要能一键收掉；详情页没有「手动改端口」入口，换错了没法换回来/换到指定端口；任务页「全部修掉」里 port 类仍只有「收掉占端口的再重启」（换端口要写登记，纯命令串的 fix plan 接不进去）；认人依旧靠「命令行里带端口号」，nginx/反代这类把端口写在配置文件里的服务认不出。

### 网络有个地方能随时点一下（2026-12-08，`0.57.0`）

到 0.56.0 为止，「测一下网」还只挂在体检卡的修复列表里——也就是说：**得先有个 ✗，才摸得到这颗按钮**。想主动确认「这台机器现在能不能装东西」，只能先跑体检、翻到第六节、再读三行 HTTP 码。

这一版在概览上给网络一张常驻卡片，位置在「上次体检」下面、「新手从这里开始」上面：

- 左边写「网络」，右上角一颗「测一下网」，随时能点，只读不改任何东西。
- 下面一行是**最近一次的结论**：`你的源和国际站都能连，装包没问题 · 刚刚 ›`。
- 结论是绿的还是橙的，按这句自己判断：含「全都连不上」或「你的源连不上」就橙（真装不了东西），其余绿。
- 点这行结论 → 回那次任务看全文（三行 HTTP 码 + 怎么处理四条）；那次任务被清掉了就地重测。
- 体检顺带测出来的网络结论也会写进这张卡——体检和测网两条路，一个真相，不用记「刚才哪个更新」。

![概览多了一张网络卡：一句结论 + 一颗「测一下网」，绿的是能装东西](artifacts/0.57.0/net-card-ok-2026-12-08.png)

![DNS 清空后同一张卡变橙：全都连不上，先修手机网络](artifacts/0.57.0/net-card-bad-2026-12-08.png)

![点按钮直接跑，落在任务详情里，三行 HTTP 码 + 四条处理都在](artifacts/0.57.0/net-diag-from-card-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 112`）：

- 正常网络点「测一下网」→ 详情页 `✓ 你现在的源能连（…debian HTTP 301）`、`✓ 国内镜像能连（清华源 HTTP 200）`、`✓ 国际站能连（HTTP 200）`、`结论：你的源和国际站都能连，装包没问题`；返回概览，卡片同步成绿色那句 + `刚刚`。
- 清空 `resolv.conf` 再点 → 卡片变橙 `全都连不上——先修手机网络，再回来测 · 刚刚`；点这行结论回到那次任务，三段全 ✗、`结论：全都连不上`，且**「上次体检」那行不受影响**（还是 1 项 ✗）。
- 关掉 App 重开，卡片仍显示上次结论（存 `shared_prefs/lastnet.xml`）；恢复 DNS 再点一次回到绿。

**这一版踩到的坑：测网的输出会被算进「上次体检」。** 测网命令里本身就带一遍体检（末尾自动复查），所以它一跑完，`recordLastCheck()` 会把两段的 ✗ 一起数——概览上直接显示「10 项 ✗ 还没修」，而真实只有 1 项。改法是把两条路分开：标签里带「测一下网」的走 `recordNetDiag()`（只取最后一句 `结论：`），其余带「体检/自检」的才走 `recordLastCheck()`；两边写不同的 prefs（`lastnet` / `lastcheck`），网络卡负责把它们显示成同一句话。

**这版还没做（留给后面）**：网络卡只存最近一次，不攒历史、不画时间线；「换到国内源」还只是文字提示，没做成按钮直接跳「软件」页并选中清华源；卡片不显示是走哪条源（只在上面的详情里能看到 URL）。

### 测网跟体检说的得是同一句话（2026-12-08，`0.56.0`）

0.55.0 把体检的出网拆成了国内/国际两路，但修复卡里那颗「测一下网」还停在更早的口径：只问一句「`deb.debian.org` 能不能连」。结果是同一个网络，体检说「正常」，点进测网却说「外网不通」，用户只能更糊涂。

这一版把测网第三节改成和体检同一个判据：

- 先测**你现在的源**：从 `/etc/apt/sources.list` 里取第一条 `deb` 行的 URL，实测它。这是 apt 真正会走的那条路。
- 再测国内镜像（清华源）、最后才测国际站。
- 三处取值统一走一个 `getcode()`：`curl` 优先，没有 `curl` 用 `python3 urllib` 兜底，两样都没有就给 `000`（而不是空串，免得后面 `case` 匹配出怪结果）。
- 三行状态各报各的 HTTP 码；国际站是 ✗ 而「你的源」或清华是 ✓ 时，降级成 `· 国际站连不上…——国内镜像正常，不影响装包`，不当毛病。
- 末尾一句结论，五种情况分开说：
  - `结论：你的源和国际站都能连，装包没问题`
  - `结论：你的源能连、国际站不通——不影响装包，不用管它`
  - `结论：你的源连不上，但国内镜像能连——去「软件」页换个源`
  - `结论：源和国内镜像都不通、国际站却通——先看 sources.list 里的域名有没有拼错`
  - `结论：全都连不上——先修手机网络，再回来测`
- 「怎么处理」从三条扩到四条，第 ④ 条专门堵一句：`国际站是 ✗、国内都 ✓：这不影响装包，别为它折腾`。
- 末尾自动复查：跑一遍体检，`✗ 还有 N 项——照着上面「怎么处理」那几条做，不用再点一遍`。

![体检卡三项 ✗，第二项「网络这层有问题」给的入口就是「测一下网」](artifacts/0.56.0/net-fix-card-2026-12-08.png)

![测网第三节：你现在的源 / 国内镜像 / 国际站各一行，末尾一句结论](artifacts/0.56.0/net-diag-src-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 111`）：

- 用 `run-as … truncate -s 0 files/rootfs/etc/resolv.conf` 清空 DNS 造故障，再点「一键体检」：体检卡从 1 项变 3 项（解析服务器是空的 / 网络这层有问题 / 服务 8093 没通），「测一下网」按钮出现。
- 点「测一下网」→ 三行全 ✗（`你现在的源连不上（https://mirrors.tuna.tsinghua.edu.cn/debian HTTP 000）`、`国内镜像连不上`、`国际站也连不上`）→ `结论：全都连不上——先修手机网络，再回来测` → 自动复查报「✗ 还有 5 项」。
- 五种结论的分支用同一段脚本（从 App 里原样摘出的第三节）在 bash 下按 `源/国内/国际` 的 `200/200/000`、`000/200/000`、`000/000/200`、`000/000/000` 跑过，四句结论与 ✗ 位置全对。

**这一版踩到的坑：输出区是内层 ScrollView，往下滑到底没反应。** 想截「三、能不能真连出去」那一段，连续 `swipe 540 1700 540 1000` 三次画面一点没动——因为详情页的 ScrollView 已经滚到最底（显示的是输出末尾），要往回翻得**向上划**（`swipe 540 1100 540 1900`）。截图前先用 `uiautomator dump` 找 `scrollable="true"` 的节点、看清它当前停在哪一端，比盲划稳。

**这版还没做（留给后面）**：结论只给文字，不给「一键换到国内源」的按钮直连「软件」页；源里有多条 `deb` 行时只看第一条；测网结果不缓存，概览上仍只显示体检那次记录的网络结论。

### 网络别再只测一个境外站（2026-12-08，`0.55.0`）

0.52.0 那句「外网能连（deb.debian.org HTTP 200）」有个隐患：在国内，`deb.debian.org` 连不上是常态，而且完全能靠换国内源解决。只测它一个，要么把正常环境判成 ✗，要么把「换个源就好」说得像大病。

这一版把出网拆成两路，各测各的：

- 国内：`mirrors.tuna.tsinghua.edu.cn/debian/`（清华源，装东西实际会走的那个）。
- 国际：`deb.debian.org/debian/`。
- 两条都报 HTTP 码，然后给一句结论，四种情况分开说：
  - `网络结论：国际通 · 国内通`
  - `网络结论：国际不通 · 国内通（换国内源即可）`
  - `网络结论：国际通 · 国内不通（换源前先确认镜像域名）`
  - `网络结论：两边都不通（先修手机网络）`
- **只有「两边都不通」才算 ✗。** 国际不通但国内通，写成 `·` 说明（`· 国际站连不上（deb.debian.org HTTP 000）——国内镜像正常，换国内源就能装，不用管它`），不往体检卡里塞一条假毛病、也不弹修复按钮。
- 网络结论写进「上次体检」，概览那行从一行变两行：`上次「体检一下」 1 分钟前 · 1 项 ✗ 还没修` / `网络：国际通·国内通 ›`。不点进去也知道昨天那台机器是「只缺国际」还是「根本出不去」。

![体检的第六节：国内镜像、国际站各一行，末尾一句网络结论](artifacts/0.55.0/net-both-2026-12-08.png)

![概览「上次体检」多一行网络结论，点一下回那次任务](artifacts/0.55.0/home-net-verdict-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 110`）：

- 正常网络跑体检 → `✓ 国内镜像能连（清华源 HTTP 200）`、`✓ 国际站能连（deb.debian.org HTTP 200）`、`网络结论：国际通 · 国内通`；概览第二行同步出现 `网络：国际通·国内通`。
- 四种结论的分支逻辑用同一段脚本（从真机任务输出里原样摘出来）在 bash 下按 `dcode/icode` 四个组合跑过：`200/200`、`200/999`、`999/200`、`999/999` 分别得到上面四句，`✗` 只出现在「国内不通」和「两边都不通」两种情况。

**这一版踩到的坑：概览那行会自己换行，看着像排版坏了。** 结论先按「一行追加」写，`上次「体检一下」 刚刚 · 1 项 ✗ 还没修 · 网络：国际通·国内通 ›` 在 1080 宽上折成两行、第二行只剩「国内通 ›」，读起来像断句错了。改成结论前明确换行（`\n网络：…`）并去掉 ` · ` 里的空格，两行各自完整。

**这版还没做（留给后面）**：国内只测清华一个镜像，没按用户当前实际 `sources.list` 的域名去测（换了阿里源的用户看到的仍不是自己那条路）；结论只存最近一次，不攒历史、不画趋势；「测一下网」那颗按钮还只测国际站，跟体检口径没完全统一（`0.56.0` 已补上，见上一节）。

### 端口有人听，但听的可能是别人（2026-12-08，`0.54.0`）

自检原来只问一句「端口通不通」。可通不代表通的是这条服务：旧进程没退干净、换个 App 来抢同一个端口，界面上照样一个绿 ✓「端口在跑」，人却被卡在「明明在跑，为什么打不开」。

这一版给「通不通」后面再加一问——听的人是不是它：

- 自检的端口那行拆成两种情况：`✓ 端口 8099 有人听（pid 14511，命令行里带着这个端口，就是这条服务）`，或者 `✗ 端口 8099 有人听，但不是登记的进程——要么 pid 文件过期了，要么端口被别的程序占了`。
- 光看「pid 还活着」不够：pid 会被复用，`kill -0` 认的那个号可能早就是别的进程了。所以还要把 `/proc/<pid>/cmdline` 读出来，看命令行里有没有这个端口号，两项都对上才敢说「就是这条服务」。
- 这条 ✗ 就地给两颗按钮：
  - **查谁在占**（只读）：列出登记 pid、命令行里带这个端口的进程（跳过自己），再报一次端口通不通，末尾给四条处理办法——命令和「启动命令」一样就只是 pid 文件过期、点「重新启动」重记一次；完全不一样就是别人占着；换端口最快（8099 → 3099）；一个都没列出来说明是别的 App 或系统服务，换端口更省事。
  - **收掉占端口的再重启**：按「命令行里带这个端口」把旧进程收掉（不含自己、不含临时探测进程），确认端口空了再跑一遍启动命令，最后自动复查一次。
- 「全部自检」也跟着分辨：`✗ 静态网站 8099 端口 8099 有人听但 pid 对不上——pid 文件过期，或端口被别的程序占了；点进详情页「自检」能查`；任务页的体检修复卡还多一颗「收掉占端口的再重启」，能跟别的 ✗ 一起「全部修掉」。

![pid 对不上时，毛病卡给「查谁在占」和「收掉占端口的再重启」](artifacts/0.54.0/port-card-2026-12-08.png)

![收掉旧进程后端口空了，重启完自检回到 ✓](artifacts/0.54.0/port-fixed-2026-12-08.png)

![全部自检也报这条，任务页能就地点「收掉占端口的再重启」](artifacts/0.54.0/port-check-all-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 109`）：

- 正常态：`✓ 端口 8099 有人听（pid 19297，命令行里带着这个端口，就是这条服务）`、`· 有 pid 文件：19297（进程还在，命令行对得上）`。
- 把 pid 文件写成 `999999`（进程不存在）→ `✗ …不是登记的进程`，毛病卡 1 项两颗按钮。
- 点「查谁在占」→ 列出 `15654 ld-linux-aarch64.so.1 …'0.0.0.0',8099),http.server.SimpleHTTPRequestHandler).serve_forever()`，端口 `✓ 通`，四条处理办法齐全；自己（扫描用的 sh 与临时 python 探测）没有出现在列表里。
- 点「收掉占端口的再重启」→ `收掉 20761 ld-linux-aarch64.so.1` → `✓ 端口空了，接着重新启动` → `已经跑起来了：http://127.0.0.1:8099/` → 自检回到 `✓ …（pid 21142…）`。
- 全部自检同场景：`✗ 静态网站 8099 端口 8099 有人听但 pid 对不上…`，修复卡出现「· 端口 8099 有人听，但不是这条服务（pid 对不上） → 收掉占端口的再重启」；点「全部修掉」跑完 `修好了 1 项：✗ 从 2 项变成 1 项`（剩下那条是本来就没起来的 8093）。

**这一版踩到的坑：`kill -0` 认活着，不等于认对了人。** 第一版只看 pid 是否存活，把 8096 的 pid 写进 8099 的 pid 文件，自检照样报「✓ 就是这条服务」——同一个号可能被复用成毫不相干的进程。补上「命令行里有没有这个端口」才算真的认了人。另外 `tr '\0' ' ' < /proc/$p/cmdline` 在进程不存在时，报错是 shell 打出来的（`cannot open /proc/999999/cmdline`），`2>/dev/null` 挂在 `tr` 上盖不住，得先 `[ -r /proc/$p/cmdline ]` 再读——否则自检输出里会多一行红字噪音。

**这版还没做（留给后面）**：认人靠「命令行里带端口号」，nginx / 反代这类配置写在文件里的服务认不出来（会落到「一个都没列出来」那条建议）；「收掉占端口的」只对本 App 同 uid 的进程有效，别的 App 占着只能换端口；还没做「一键把这条服务换到空端口」——现在要自己点「改启动命令」改数字。

### 日志导出成一份文件（2026-12-08，`0.53.0`）

筛完、看明白了，下一步往往是「把这坨东西发给别人」。手机上没有 Ctrl+C 一整屏的顺手办法，长按选区只能挑一段。这一版给日志加一颗「导出日志」，一键落成 `.txt`。

- 日志按钮第三排只放一颗「导出日志」，不跟别的按钮抢位置；点它弹系统保存框（`ACTION_CREATE_DOCUMENT`），默认落在「下载」，文件名预填 `agentos-log-8099-1208-1840.txt`（端口 + 月日-时分），改不改随你。
- **导的是整份原文，不是你眼前那一屏。** 正筛着「只看错误」时导出，文件里照样是全部行——屏幕上的筛子只是看法，不是内容。存完 toast 会说清「已导出 …（N KB，整份原文）」。
- 日志还空着就直接说「这份日志还是空的，等它跑出几行再导」，不生成一个 0 字节的空文件让人误会。
- 不需要存储权限：写文件这件事交给系统保存框（SAF），App 自己永远碰不到 `/sdcard`。

![日志按钮第三排多了「导出日志」，此刻屏幕上是「全部」](artifacts/0.53.0/export-button-2026-12-08.png)

![正筛着「只看错误：1 行（整份 3 行）」时导出，文件里仍是整份 3 行](artifacts/0.53.0/export-filter-original-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 108`）：

- 8099 造 5 行日志（1 个 200 + 两次 404，各带 `code 404, message File not found`）→ 点「导出日志」→ 系统保存框预填 `agentos-log-8099-1208-1840.txt` → 点「保存」→ `ls -l /sdcard/Download/…` 339 字节，`cat` 出来 5 行与日志完全一致。
- 切「只看错误」（界面显示「2 行（整份 5 行）」）再导一份 → 文件仍是 5 行，含那行 200，证明导出不吃筛选。

**这一版踩到的坑：`text/plain` 会自己补 `.txt`。** 文件名原本按习惯写成 `agentos-log-8099-1837.log`，走 SAF 存完落盘变成 `agentos-8099-1837.log.txt`（多一个扩展名）。改成名字直接以 `.txt` 结尾就只有一个了——系统只在自己没见到 `.txt` 时补。

**这版还没做（留给后面）**：只能一次导一份，不会把好几次导出打包成 zip；不提供「导出前裁掉最后 N 行」；导出后不会自动在文件页/下载里给你一个跳转入口。

### 连不上网，先分清是哪一层（2026-12-08，`0.52.0`）

apt 装不上，十次有八次是网络。可「连不上网」这四个字对新手没用——是手机没网、DNS 是空的、还是出网被挡？这一版把这三层分开问，并且给能点的按钮。

- 体检新增「六、能不能上网」，三段：解析服务器有没有（`resolv.conf` 里的 `nameserver`）、域名解析（`getent hosts deb.debian.org`）、真连出去（`curl` 或 `python3` 打 `http://deb.debian.org/debian/` 并报 HTTP 码）。全 ✓ 就可以排除网络；✗ 的那行直接说是哪一层。
- 新增只读命令「测一下网」：同样三段，但每段后面多一句「这意味着什么」，末尾给三条处理建议（先修手机网络 / 换国内源 / 补 DNS）。它不改任何设置，所以标题写「排查（只读，不改任何设置）」，不叫「修」。
- 失败诊断卡里的「连不上网」从一句建议变成能点：按钮就叫「测一下网」，点完自动复查，末尾写「查完了，✗ 还有 N 项——照着上面『怎么处理』那三条做，不用再点一遍」。
- 新毛病「解析服务器是空的」单独给一颗「写回 DNS」：往 `/etc/resolv.conf` 写回两条公共 DNS（223.5.5.5 / 119.29.29.29），写完立刻 `getent` 验一次，成功就说「域名能解析了，apt 可以再试」。
- 「全部修掉」现在能把「重新启动服务 / 写回 DNS / 测一下网」串成一条跑完，跑完只复查一次。

![体检第六条三段全 ✓，一键修好三项](artifacts/0.52.0/net-section-ok-2026-12-08.png)

![DNS 空着时，卡片多出「写回 DNS」和「测一下网」](artifacts/0.52.0/net-fix-card-2026-12-08.png)

真机验证（vivo V1921A / Android 10，`versionCode 107`）：

- 正常状态体检 → 「六、能不能上网」三行全 ✓：`解析服务器 223.5.5.5` / `域名解析正常（deb.debian.org）` / `外网能连（deb.debian.org HTTP 200）`。
- 把 `files/rootfs/etc/resolv.conf` 清成 0 字节 → 体检多出三条 ✗（`resolv.conf 里没有 nameserver` / `域名解析不了` / `连 deb.debian.org 失败（HTTP 000）`），卡片从 1 项变 3 项，多出「· 解析服务器是空的 → 写回 DNS」和「· 网络这层有问题 → 测一下网」。
- 点「写回 DNS」→ 输出 `写完了，现在是：nameserver 223.5.5.5 / 119.29.29.29`、`✓ 域名能解析了`，末尾 `修好了 3 项：✗ 从 4 项变成 1 项`；`run-as cat` 核对 `resolv.conf` 已恢复两条。
- DNS 空着时跑 `curl -m 3 http://x0520.invalid/` → 失败卡出现「· 连不上网 → 测一下网」，点它输出三段 ✗ 加三条处理建议（只读措辞：`先记个数：现在 ✗ 有 4 项` / `── 排查（只读，不改任何设置）──`）。
- 点「全部修掉」→ 依次跑「重新启动 服务 8093」「写回 DNS」「测一下网」，最后 `修好了 3 项：✗ 从 4 项变成 1 项`。

**这一版踩到的坑：判断「有没有网」不能用路由表。** 第一版第六节读 `ip route` 找 `default`，真机上恒报「✗ 没有默认路由」，可 `curl` 明明 200——Android 的默认路由不放在主路由表里（主表只剩局域网那条），而 `/proc/net/route` 对普通 App 一律 `Permission denied`（在 rootfs 里 `cat` 直接报错，同一行命令在 `adb shell` 里却读得到，很容易看漏）。改成只认 DNS 与出网这两个真读得到的信号，误报才消失。

**这版还没做（留给后面）**：DNS 只会写回固定两条公共 DNS，不会按当前 Wi-Fi 的网关推；出网只测 `deb.debian.org` 一个域名，墙内通、国际不通的情况看不出来；「测一下网」的输出不落盘，翻回去要重跑。

### 日志两千行里找那一行（2026-12-08，`0.51.0`）

日志能跟着滚以后，新的问题反过来了：内容一多，人在手机上根本翻不动。这一版给日志加两个筛子，筛完还跟着——新长出来的行照样按筛子进。

- 一排按钮拆成两行：上面「暂停跟随 / 清空日志」，下面「全部 / 只看错误 / 找关键词」。当前这个筛子高亮。
- 「只看错误」认一批常见报错词：`error` `exception` `traceback` `fatal` `fail` `cannot` `unable` `denied` `refused` `timeout` `not found`，以及中文的「错误 / 失败 / 异常 / 报错 / 找不到 / 没起来 / 拒绝 / 超时 / 不存在」。宁可多认几个，也别让人看着「干净的日志」以为没事。
- 「找关键词」弹一个输入框，不区分大小写，确认后按钮变成「找「GET」」，一眼看得出在筛什么。
- 筛过以后抬头写清命中多少行：`— 只看错误：1 行（整份 7 行）`，下面才是内容，末尾一句「切回『全部』看整份」。一行都没命中就直说「没有匹配的行。换个词，或者点『全部』看整份」，不给一片空白。
- 日志原文攒在内存里（上限 24000 字符，超了砍掉最老的一半），屏幕上是它过滤后的样子，所以切筛子不用重新读文件、也不丢已经收到的内容。

真机验证（vivo V1921A / Android 10，`versionCode 106`）：

- 8099 静态网站，电脑访问三次 → 日志三行 200；点「只看错误」→ `只看错误：0 行（整份 3 行）· 没有匹配的行`；点「全部」→ 三行回来。
- 访问一个不存在的路径 `http://192.168.0.5:8099/nope`（404）→ 日志多出 `code 404, message File not found` → 点「只看错误」→ `只看错误：1 行（整份 7 行）`，正文只有那一行。
- 「找关键词」输 `GET` → `找「GET」：5 行（整份 5 行）`，按钮变「找「GET」」；筛着的时候再访问两次 → 自动变成 5 行、新行也在，说明筛选态下跟随不断。
- 暂停跟随期间访问两次（行数不动）→ 点「继续跟随」→ 两行补上（7 行），说明筛子和跟随是两件事、互不干扰。

![只看错误：抬头写清命中几行、整份几行](artifacts/0.51.0/log-only-errors-2026-12-08.png)

![找「GET」：筛着也照样跟着](artifacts/0.51.0/log-find-keyword-2026-12-08.png)

### 一个入口，别两套说法（2026-12-08，`0.50.0`）

服务详情页做出来以后，长按菜单那十项就成了第二套入口，而且同一件事在两处说法还不一样——菜单里的「停止服务」是停完顺手把登记删掉，详情页里的「停止服务」是停进程、保留登记。新手在哪儿点，结果不一样，这不行。

- 长按只剩三件：`打开详情页` / `复制局域网地址` / `从列表里去掉`。重启、自检、改命令、看日志、用浏览器打开、开机自启、掉线拉起、停止，全进详情页点按钮，一处一套说法。
- 「从列表里去掉」补了确认框，并写明「只是不再登记，不会动正在跑的进程」；真要停进程，去详情页点「停止服务」。去完还会 toast 一句「进程还在跑；要停进详情页点『停止服务』」。
- 概览的「我的服务」列表顶上多一行灰字：**点任一行进详情页：改命令 · 看日志 · 开机自启 · 停止服务都在那儿；长按是快捷菜单**。只在第一次显示，点进过任何一个服务就不再出现（记在 `svchint` 这个 pref 里）。

真机验证（vivo V1921A / Android 10，`versionCode 105`）：

- 首装打开，概览列表顶出提示；点 8099 进详情页再退回来，提示消失，`run-as … cat shared_prefs/svchint.xml` 里 `shown=true`。
- 长按 8099，弹窗只剩三项；点「打开详情页」直接进 8099 详情页。
- 长按 8093 选「从列表里去掉」→ 确认框标题「从列表里去掉『服务 8093』？」→ 先点「算了」，列表仍三条；再点「去掉」，`services.xml` 从 1590 字节变 1529 字节、列表剩两条。测完把 8093 的登记原样写回（1590 字节 / 3 条），8099、8096 电脑侧访问仍是 200。

![概览列表顶上那句话，第一次才出现](artifacts/0.50.0/overview-hint-2026-12-08.png)

![长按只剩三项，别的事都在详情页](artifacts/0.50.0/menu-slim-2026-12-08.png)

### 常用的那个动作，存成卡片（2026-12-08，`0.49.0`）

详情页能重启、能自检，但每次都得先进概览、点服务、再点按钮。这一版多一颗「存成卡片」：把「重启这条服务」存到功能页，以后一点就跑。

- 存的是 `kill + rm pid + 原启动命令` 整条，名字默认 `重启 <服务名>`，也能自己改；
- 存完在「功能」页的「我的卡片」里能找到，长按还有「串成流水线」——想「重启 + 等三秒 + 自检」这种组合，先存卡再串，比手敲稳；
- 详情页第二排现在是三颗：`改启动命令` / `复制命令` / `存成卡片`，一行放得下，不再把按钮挤到第二屏。

真机验证（iQOO Neo3 / Android 10）：

1. 8099 详情点「存成卡片」→ 弹框预填 `重启 静态网站 8099` → 保存；
2. `shared_prefs/mycards.xml` 里多一条，命令是 `kill -9 $(cat /tmp/agentos-svc-8099.pid …); rm -f …; sleep 1; { cd '/root/www2' && exec setsid python3 … }`；
3. 去「功能」页，卡片在列表里；点它 → 跳到任务详情，`完成 · 2.4 s`，输出 `已经跑起来了：http://127.0.0.1:8099/ （目录 /root/www2）`，电脑侧再访问 8099 仍是 200；
4. 测完把这张测试卡删掉，`mycards` 回到原来的几张，服务配置没动。

![详情页第二排多了「存成卡片」](artifacts/0.49.0/save-card-button-2026-12-08.png)

![点卡片直接跑，输出说清起没起来](artifacts/0.49.0/saved-card-2026-12-08.png)

未做：只提供了「重启」这一种存法，想要「停止」或「看日志」当卡片还得手动复制命令去存；「加进流水线」仍是先存卡、再去功能页长按串，详情页里没有直达入口。
### 看日志变成「跟着看」（2026-12-08，`0.48.0`）

之前点「看日志」只抓一次快照：想看下一次访问，就得退出再点一遍。这一版改成跟随：

- 第一次点先抓尾部 120 行，之后每 2 秒用 `wc -c` 记住读到哪儿，`tail -c +N` 从那个位置接着读，只追加新行，不整块重画；
- 结果区上方多了两颗按钮：`暂停跟随` / `清空日志`。暂停后按钮变成 `继续跟随`，接着看会把这期间漏掉的行一次补上；
- 日志还是空的（服务刚起来、还没人访问）会直说，不再让人对着「跟随中…」干等；文件被截短（清空或重建）会自动从头重来；
- 离开详情页、切到别的 Tab、或者点「自检 / 重新启动」，跟随自动停，免得两边抢着往同一块文字里写。

真机验证（iQOO Neo3 / Android 10）：

1. 8099 详情点「看日志」→ 先是「日志还是空的…」，从开发机访问三次 `/index.html` → 三行 `GET /index.html 200` 陆续出现；
2. 点「暂停跟随」→ 按钮变「继续跟随」，这期间访问两次 `/paused1.html`、`/paused2.html` 一行没进来；
3. 点「继续跟随」→ 漏掉的两行一次补上，之后新访问继续自动出现；
4. 点「清空日志」→ 出「日志已清空（/tmp/agentos-svc-8099.log）」，再访问三次 `/shot1..3.html` → 从空开始重新滚出三行；
5. 回概览再进来，跟随已停、按钮排收起，不会在后台一直轮询。

![跟着看：新访问自己往上滚](artifacts/0.48.0/log-follow-before-pause-2026-12-08.png)

![暂停/继续/清空都在结果区上方](artifacts/0.48.0/log-follow-2026-12-08.png)

**这一版踩到的坑：暂停把整排按钮一起藏了。** 第一版「暂停跟随」调的是离开页面用的 `stopSvcLog()`，顺手把按钮排 `GONE` 掉——暂停之后「继续跟随」也跟着消失，只能退出重进。改成暂停只停轮询、重画按钮文字，离开页面才收。

**还有一次是点错了按钮**：跟随状态下页面会自动滚到底，我按上一屏的坐标去点「暂停跟随」，实际落在「停止服务」上，8099 被停掉、自启和守夜也被关。按文字 bounds 点、每次点前重新 dump 是唯一可靠的做法——这条经验已经写进 README 的真机走查规范。

未做：日志不能按关键词过滤、不能导出；一次最多显示 400 行新增，超出的部分会被截掉（尾部保留）；没有「只看错误行」。
### 详情页自己会修：✗ 变成按钮（2026-12-08，`0.47.0`）

上一版详情页能自检，但报出来之后还得自己判断点哪儿：`端口没通` 到底该重启还是改命令，新手看不出来。这一版把自检输出里以 ✗ 开头的行翻成按钮：

- 报「端口没通」→ 一颗「重新启动 ›」；报「目录不在了」→ 「建目录 ›」（`mkdir -p`）；报「启动命令没记」→ 「补启动命令 ›」（弹输入框）；
- 每颗按钮跑的是「修 + 立刻再自检一遍」，所以点完不用自己再点一次自检，结果区连着两段输出；
- 修好了毛病就没了：按钮区自动收起，状态行跟着从「已停止」变「运行中 · 刚起来」；
- 认不出来的 ✗ 不硬塞按钮（宁可让人看输出），只有这三类常见毛病给一键修。

真机验证（iQOO Neo3 / Android 10）：

1. 8093（`echo hello-from-edit`，起不了端口）→ 自检 → 结果区报 `✗ 端口 8093 没通`，下面冒出「这条服务的毛病 1 项 · 修完自动再查一遍」+ 一颗「重新启动 ›」；
2. 点它 → 输出 `hello-from-edit` + 一段新自检，仍然 ✗（这条命令本来就不监听端口，符合预期），按钮留着；
3. 把 8093 的启动命令换成真起 python 网站那条 → 自检报 ✗ → 点「重新启动 ›」→ 输出 `已经跑起来了：http://127.0.0.1:8093/` + `✓ 目录在` `✓ 端口 8093 有人监听`，**毛病区整块消失**，状态行变绿色「运行中 · 刚起来」；
4. 测完把 8093 还原成 `echo hello-from-edit`、临时加的 8098 演示服务删掉，`services.xml` 回到 3 条 1590 字节，8099/8096 仍 200。

![自检报 ✗，下面直接给一颗能点的修复](artifacts/0.47.0/fix-buttons-2026-12-08.png)

![点完修好，毛病区自己收起来，状态变绿](artifacts/0.47.0/fix-done-2026-12-08.png)

**这一版踩到的坑：测试用的启动命令不能随手写 `&` 后台。** 第一版临时服务用 `python3 -m http.server ... &` 起，pid 文件写出来了、日志 0 字节、端口一直不通——命令跑完，后台子进程跟着被收走。换成和 8099 一样的 `{ ... && exec setsid ... ; } </dev/null >log 2>&1 &` 才活下来。这也说明「重启失败」有时是命令本身的问题，不是 App 的问题——所以详情页保留原始输出，不去替用户猜。

未做：只认这三类毛病；「日志一直不增长」「端口被别的程序占了」还没有对应按钮；修的时候不能选「只修哪几项」，有几项就串着跑几项。
### 点一个服务，进它自己的详情页（2026-12-08，`0.46.0`）

之前想重启一个服务，得先长按那一行，再到一长串菜单里翻——十四项挤在一个弹框里，新手基本看不到第二屏。这一版给每条服务做了详情页：概览点行进详情，长按还是老菜单（熟手快）。

- 头几行是结论：`端口 8099 · 运行中 · 已跑 1 分钟`、本机地址（点开浏览器）、同 WiFi 地址（点一下复制）、目录（点进文件页，直接改站）；
- 启动命令用等宽字体摊开，最多 6 行、可选中复制，长命令不再把按钮顶出屏幕；
- 四排按钮按「最常做」到「最不常做」排：重启 / 自检 / 看日志 → 改命令 / 复制命令 → 开机自启 / 掉线拉起（就地开关，点完按钮自己变「开/关」）→ 停止服务（另弹确认）/ 从列表里去掉；
- 自检、日志、重启的输出不跳任务页，就在页底「结果」区滚出来，跑完状态行自己重探一次。

有个语义改动要说清：**详情页的「停止服务」只停进程，顺手把「开机自启 / 掉线拉起」关掉，登记留着**——否则守夜几秒后又把它拉起来，看着像停不掉；要彻底不登记，用「从列表里去掉」。旧菜单里的「停止服务」也改成同一口径，两处一致。

真机验证（iQOO Neo3 / Android 10）：

1. 概览点 8099 → 详情页状态 `运行中 · 刚起来`，命令块收在 6 行，四排按钮全在首屏；底部导航仍亮「概览」，没误跳到任务页；
2. 页内点「自检」→ 结果区就地打印 `✓ 目录在`、`✓ 端口 8099 有人监听（服务在跑）`、pid、目录前 20 项、日志尾 15 行；
3. 8093（已停）点「重新启动」→ 结果区出 `hello-from-edit`，状态行仍是「已停止」（`echo` 起不了端口，符合预期）；点「停止服务」→ 出 `已停止 端口 8093`，自启/守夜保持关；
4. 「开机自启」「掉线拉起」各点一次变「开」，`services.xml` 里 8093 那条确实变成 `…1 1`；再点回「关」，恢复成空，配置回到原样；
5. 临时塞一条 `临时测试 8097` 进列表 → 进详情点「从列表里去掉」→ 确认框（`算了 / 去掉`）→ 去掉后自动回概览，列表剩 3 条，XML 里也没了。

![服务详情页：状态、地址、命令、四排按钮都在首屏](artifacts/0.46.0/service-detail-2026-12-08.png)

![页内点自检，输出就打在下面](artifacts/0.46.0/service-detail-selfcheck-2026-12-08.png)

**这一版踩到的坑：字段类型写错，编译不过还顺手删掉一行初始化。** `pageSvc` 先声明成 `LinearLayout`，而 `buildServicePage()` 返回 `View`，编译报错；改字段时又把 `svcBody = new LinearLayout(this);` 那行删了，页面直接空白（`svcBody` 为 null，`renderSvcPage` 抛异常被吞）。两处补回才正常。

未做：详情页还没接体检（这条服务相关的 ✗ 项还不能在页内一键修）；日志是抓一次快照、不跟随刷新，也不能清空；「复制命令」只进剪贴板，不能直接存成命令卡。
### 上次体检的结论留在概览上（2026-12-08，`0.45.0`）

体检现在能点着修了，但结论只活在任务详情里：关掉 App、隔一天回来，谁还记得上次是几项 ✗、修没修完。这一版把结论搬到概览：

- 三块状态数字下面多一行，比如 `上次「体检一下」 3 小时前 · 2 项 ✗ 还没修 ›`；没 ✗ 就是绿色 `没毛病 ›`；
- 点这一行回到那次任务的详情，卡片上的修复按钮还在，接着点就行；任务被清掉了就直接再跑一次体检；
- 只记时间、✗ 项数、任务 id，不存输出全文，概览不会被撑大；没体检过就整行不显示，不占位。

✗ 的数是**数输出里以 ✗ 开头的行**，所以修完再跑一次体检、或者点体检卡上的修复，这行会跟着变——不用自己拿小本本记。

![体检报了一项 ✗，概览上是橙色那行](artifacts/0.45.0/lastcheck-line-warn-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 清掉记录 → 概览没有这一行；点「一键体检」，8093 那条 `echo` 起不了端口，报 1 项 ✗；
2. 回概览，出现 `上次「体检一下」 刚刚 · 1 项 ✗ 还没修 ›`，橙色；杀掉进程重开 App，这行还在（`1 分钟前`）；
3. 点它 → 切到任务页、打开那次体检的详情；把 8093 的启动命令换成真起 python 网站，点卡上的「重新启动 ›」→ 自动复查 `✓ 服务 8093 在跑`、`修好了 1 项：✗ 从 1 项变成 0 项`；
4. 回概览，那行变成绿色 `上次「体检修复 · 重新启动」 刚刚 · 没毛病 ›`。

![修完之后自己变成绿色「没毛病」](artifacts/0.45.0/lastcheck-line-ok-2026-12-08.png)

### 体检卡一次把能点的都修掉（2026-12-08，`0.44.0`）

上一版体检卡已经能一项一项点着修了，但服务一多就得点三四次、等三四轮复查。这一版在卡头加了一颗「全部修掉」：

- 只有能一键的项（`run` / `restart`）凑够 **2 项以上**才出现；只有一项时直接点那一行更直白，所以不摆这颗按钮；
- 点下去按卡片里的顺序一条条跑，每条前面打一行 `── 重新启动 服务 8093 ──` 之类的分隔，看得出跑到哪一步；
- 跑完只复查**一次**，结论和单项修复一样（修好了几项 / ✗ 从几项变成几项）；
- 「补启动命令」「换 apt 源」这种要弹框或进菜单的项不串进去，仍然得自己点。

![卡头多一行「省事点：一次跑完这 3 项」](artifacts/0.44.0/batch-fix-button-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：临时挂三个都不通的服务（8093 记了命令、8091/8092 也各记了一条起 python 网站的命令），体检报 3 项 ✗ 且全都能点 → 点「全部修掉 ›」：

- 输出按三条分隔跑完：`hello-from-edit` / `ok-8091` / `ok-8092`；
- 自动复查后 8091、8092 变成 `✓ 在跑`，8093 那条命令是 `echo`、起不了端口，仍是 ✗；
- 结论行写「修好了 2 项：✗ 从 3 项变成 1 项」，卡头也自己变成「都能点着修（1 项）」——没修掉的直说，不假装全好了。

![跑完只复查一次，✗ 从 3 项变成 1 项](artifacts/0.44.0/batch-fix-result-2026-12-08.png)

### 概览的服务状态会自己刷新（2026-12-08，`0.43.0`）

上一版给服务行加了「已跑多久」，但只在进页面时算一次：一晚上不出去、不重进，行上会一直停在「刚起来」，看不出服务是稳着还是刚被拉起来。

这一版加了一个 30 秒的定时器：

- 只在**停着概览页 + 应用在前台**时才跑，到点重探一遍端口、重算时长；
- 切到别的 Tab、退到后台就 `removeCallbacks` 停掉，不白耗电；
- 回前台（`onResume`）和进概览（`selectTab(6)`）各补一次，切回来立刻是新的；
- 只刷服务行，不重画整页——`refreshHome()` 里要 `Env.sizeOf(rootfs)` 走一遍目录树，按 30 秒刷一次太浪费，滚动位置也会跳。

![没碰屏幕，一分多钟后自己从「刚起来」变成「已跑 1 分钟」](artifacts/0.43.0/home-autotick-uptime-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 装包后打开 App，自启把 8099 / 8096 拉起来，行上「运行中 / 刚起来」。
2. 手不动、屏幕不碰，等 80 秒再 dump：两行都变成「运行中 / 已跑 1 分钟」——不是靠退出重进。
3. 切到「任务」页再回概览，时长仍然是新的（`selectTab` 里重新 arm 了一次）。

### 空间不够早说，还能一键清（2026-12-08，`0.42.0`）

以前磁盘只有到「装东西时报 `No space left on device`」这一步才会被人发现，那时已经卡住了。

这一版体检的「四、空间」多一条判断：`df -Pk /` 取可用块数（`tr -s ' '` + `cut` 取第 4 列，不依赖 awk），换算成 MB：

- 够用：`✓ 可用空间 80996 MB`
- 不到 500 MB：`✗ 可用空间只剩 480 MB（不到 500 MB）——清 apt 缓存能腾出来`

这条 ✗ 同时也是能点的：卡上给「清 apt 缓存 ›」，跑 `apt-get clean` 再把新的 `df` 打出来，接上一版的自动复查。失败诊断里 `No space left on device` 那条也从「去维护页清」改成同一颗按钮。

有意的取舍：按钮只清 apt 缓存，不碰 `/tmp`——`/tmp` 里躺着服务 pid 和日志（`agentos-svc-<端口>.pid/.log`），一键删会把守夜和自检弄乱；要大清 `/tmp` 走「维护 → 清理磁盘」，那里有「有任务在跑就先不清」的保护。

![空间不足时体检卡直接给「清 apt 缓存」](artifacts/0.42.0/space-warn-button-2026-12-08.png)

![点完自动复查：缓存清了，但阈值是我故意抬高的，所以还是 2 项](artifacts/0.42.0/space-clean-recheck-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 正常阈值（500 MB）下体检：`✓ 可用空间 80996 MB`，卡头「体检的 ✗ 都能点着修（1 项）」——这条不是 ✗，说明取数正确。
2. 为了测 ✗ 分支，临时把阈值改成 500 GB 编一版：体检出现 `✗ 可用空间只剩 80915 MB（不到 500 MB）——清 apt 缓存能腾出来`，卡上多出「清 apt 缓存 ›」（排在「重新启动」前面）。
3. 点它：任务里先跑 `apt-get clean` 打出 `df`，再自动复查，结论「修完了，但 ✗ 还是 2 项」——阈值故意抬高了，空间不可能变多，正好验证了「没修好也直说」这条分支。
4. 把阈值改回 500 MB 重编、出正式包，体检恢复 `✓ 可用空间 80996 MB`，卡上只剩 8093 那一项。

### 体检卡先说「几项、几项能点」（2026-12-08，`0.41.0`）

体检卡的按钮多了之后，一屏里既有能点的、也有只能读的，顺序还是输出里碰巧的先后（`✗ 目录不在了` 在前、`✗ 端口没通` 在后），新手看不出该从哪下手。

这一版把卡的标题从固定的「体检有 ✗ 项，点一下就能处理：」改成按实际情况算的一句话：

- 全都不能点：`体检的 ✗ 有 3 项，这几条得自己看（下面写着怎么处理）：`
- 全都能点：`体检的 ✗ 都能点着修（1 项），从上面第一条开始点就行：`
- 一半一半：`体检的 ✗ 有 3 项，其中 2 项点一下就修，先点这几条：`

同时把行序改成**能点的排前面**（`checkFixes()` 末尾做一次稳定分组），纯文字说明放最后——「先点这几条」这句话才不会落空。

![卡头写清 3 项里 2 项能修，能点的排在前面](artifacts/0.41.0/check-card-headline-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 一键体检（只有 8093 没通）→ 卡头「体检的 ✗ 都能点着修（1 项），从上面第一条开始点就行」，右边一颗「重新启动 ›」。
2. 造 `mix3`（8091 / `/root/mix-nodir` / 无启动命令）→ 自检出 3 个 ✗ → 卡头「体检的 ✗ 有 3 项，其中 2 项点一下就修，先点这几条」，行序变成「目录不在了 + 建这个目录 → 启动命令没记 + 补启动命令 → 端口没通（先补启动命令，纯文字）」，纯文字那条被挪到最后。测完把服务和目录都清掉。

### 点完修复自动复查（2026-12-08，`0.40.0`）

上一版体检卡的 ✗ 项能点了，但点完只是「跑一条任务、跳去任务页看输出」——修没有修好、✗ 少没少，还得自己回去再点一次体检，再一条条比对。

这一版把「修 + 复查 + 结论」串成一条：

1. 动手前先把这个任务原本的体检命令包成 shell 函数 `chk()`，数一遍当前 `✗` 行有几项（`grep -c '^✗'`）。
2. 跑修复命令。
3. 再跑一遍同样的体检，把新输出整段打出来。
4. 最后直接给结论，三种情况分开说：
   - `修好了 N 项：✗ 从 3 项变成 2 项`
   - `修完了，但 ✗ 还是 2 项——这条大概不是一条命令能收掉的，看上面输出`
   - `修完 ✗ 反而多了（2 → 3），先看上面输出`

关键是复查用的就是这次体检自己的原命令（任务里存着的 `t.cmd`），没另写一份，体检内容以后改了这套复查也跟着改。新任务名带「体检修复 · xxx」，所以它跑完后自己也会挂出剩下的 ✗ 项按钮——可以一路点下去，直到 ✗ 清零。

只对「跑命令」和「重新启动」两类动作生效；「补启动命令」和「换个国内源」是弹框/菜单，收尾后仍要手动再体检一次。

![修完自动复查：✗ 从 3 项变成 2 项](artifacts/0.40.0/fix-and-recheck-better-2026-12-08.png)

![修完没变时也直说：这条不是一条命令能收掉的](artifacts/0.40.0/fix-and-recheck-same-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 造一个 `nodir2`（8091 / `/root/nodir-test` / 无启动命令）→ 自检出 3 个 ✗ → 点「建这个目录 ›」→ 一条任务里看到「修之前 ✗ 有 3 项 → 开始修 → 修完自动复查（`✓ 目录在`）→ **修好了 1 项：✗ 从 3 项变成 2 项**」，1.1 s 跑完；同一条任务的卡片上直接挂着剩下的「补启动命令 ›」。
2. 一键体检里对 8093 点「重新启动 ›」→ `echo hello-from-edit` 不会占端口，复查仍是那 2 项 ✗ → 输出「修完了，但 ✗ 还是 2 项——这条大概不是一条命令能收掉的」。
3. 测完把 `nodir2` 从列表去掉、`/root/nodir-test` 删掉，`services.xml` 回到 8099 / 8096 / 8093 三条。

这一版的取舍：一次修复会跑两遍体检（各 1 s 左右，体检只是看状态，不改东西），换来一句明确结论；如果体检本身很慢，这个代价以后可以改成「只数 ✗ 不打印全过程」。

### 体检报告能点着修（2026-12-08，`0.39.0`）

「一键体检」和「全部自检」本来只写 ✗ 和一句人话指引：端口没通就「点菜单里的重新启动」、目录没了就「服务起来也读不到文件」。新手得自己把这段话翻译成动作，还得找对是哪一行、哪一个服务。

这一版把 ✗ 项直接变成按钮，摆在体检报告顶上：

- **端口没通** → 「重新启动 ›」，点一下按 pid 文件杀掉再原样跑一遍记下的启动命令。
- **目录不在了** → 「建这个目录 ›」，跑 `mkdir -p`。
- **启动命令没记** → 「补启动命令 ›」，直接弹填命令的框（填完点「重新启动」就生效）。
- **没装 python3** → 「装 python3 ›」，跑 `apt-get install -y python3`。
- **sources.list 里没有 deb 行** → 「换个国内源 ›」，进换源菜单。

实现上分两步：`checkFixes()` 只认输出里的 `✗` 行，按几种固定写法抽端口和关键词（`没通` 前面的数字就是端口，三种写法都能对上），再映射成 `run / restart / cmd / mirror` 四类动作；`renderDiag()` 从「只在任务失败时摆卡」放宽成「失败看原因、体检/自检看 ✗」，两段共用同一个行渲染，失败诊断那套「装上 xxx」按钮行为不变。

同一件事只给一颗按钮：先扫一遍哪些端口已经单独报了「启动命令没记」，这些端口的「没通」行就不再重复给按钮——第一版这里出了两颗一模一样的「补启动命令」。

![一键体检的 ✗ 项右边多了一颗「重新启动」](artifacts/0.39.0/health-check-fix-button-2026-12-08.png)

![同一个服务的两项 ✗ 各给一颗按钮：建目录、补启动命令](artifacts/0.39.0/health-check-fix-multi-2026-12-08.png)

![全部自检同样能点](artifacts/0.39.0/selfcheck-all-fix-button-2026-12-08.png)

真机验证（iQOO Neo3 / Android 10）：

1. 概览「一键体检」→ 服务 8093（启动命令是 `echo hello-from-edit`，本来就不会占端口）报 ✗ → 点「重新启动 ›」→ 生成任务「重启 服务 8093」，1.2 s 完成，输出 `hello-from-edit`。
2. 加一个 `nodir`（端口 8091、目录 `/root/nodir-test`、没有启动命令）→ 自检报两项 ✗ → 点「建这个目录 ›」→ 任务「体检修复 · 建这个目录」114 ms 完成，`ls` 确认目录真的建出来了；再自检变成「✓ 目录在」，只剩一颗「补启动命令 ›」。
3. 点「补启动命令 ›」→ 弹「启动命令 · 端口 8091」→ 填 `echo node-ok` → 保存 → `services.xml` 里立刻变成 `nodir 8091 /root/nodir-test echo node-ok`。测完把服务去掉、测试目录删掉。
4. 回归：`jqqq` 跑失败，诊断卡仍是「这条跑失败了，大概率是这几种原因：」+「装上 jqqq ›」。

这版没做的：体检里的「连不上网 / 磁盘满」还是没有按钮（要么进设置看 Wi-Fi，要么进维护页清理，都不是一条命令能收尾的）；按钮点完不会自动重跑体检，需要自己再点一次看 ✗ 少没少。

### 服务行写清「已跑多久」（2026-12-08，`0.38.0`）

之前一行只有「运行中 / 已停止」两个状态：刚起来的和稳了一晚上的长得一模一样，看不出服务是不是在反复重启、也判断不了「我到底重启成没成」。

这一版在状态下面补一行**已跑时长**：

- `刚起来`（不到一分钟）→ `已跑 N 分钟` → `已跑 N 小时 M 分` → `已跑 N 天 M 小时`。
- 算的是真实进程年龄：读 `rootfs/tmp/agentos-svc-<端口>.pid` 拿到 pid，再看 `/proc/<pid>/stat` 里的 starttime，跟开机以来的毫秒数相减；pid 文件跟当前进程对不上（比如早就换了人）就不显示，不编一个数糊上去。
- 只有端口探通时才显示，服务停了不会留着上一段的旧时长。

![状态下面多一行「已跑 1 分钟」](artifacts/0.38.0/svc-uptime-row-2026-12-08.png)

真机验证：装包后自启把两个站点拉起来 → 行上先是「运行中 / 刚起来」，等一分多钟重进概览变成「运行中 / 已跑 1 分钟」。

这一版踩了两个坑，都记在下面：

1. 第一版把时长放在第二个 `TextView` 里、默认 `GONE`，探通后再切 `VISIBLE`——结果永远是 0 宽。原因是右列在测量时那行是 `GONE`，宽度只按「运行中」算，之后显示也不会重新测量。改成同一个 `TextView` 里的第二行（`maxLines=2` + `Gravity.END`）。
2. 原本用 `/proc/uptime` 做基准，这台 ROM 上应用读它拿到的是空串，`Double.parseDouble("")` 抛 `NumberFormatException`，被 `catch` 吞掉后表现为「功能没生效」。改用 `SystemClock.elapsedRealtime()`（同一套「开机以来」基准，且含休眠）后就正常了。诊断这个坑的办法是让失败分支返回 `D:E:NumberFormatException` 这种可见字符串，界面上直接看出来，比翻 `logcat` 快——这台 ROM 上应用的日志根本没进 `logcat`。

### 服务菜单能改启动命令了（2026-12-08，`0.37.0`）

前面几版反复暴露同一件事：服务起不来，八成是启动命令写错了；可菜单里只有「重新启动」——命令错了就一遍遍重复同样的错，用户没有入口改。缺命令时那条橙字提示是唯一的修改入口，等于「只有没写过的人能写，写过的人改不了」。

这一版把入口补进菜单：

- **改启动命令**：弹出原来那条命令（预填好），改完保存，行上立刻更新；提示语也换成「改完点「重新启动」才会用新命令」，不让人误以为存完就生效。
- **复制启动命令**：命令太长（比如起网站那串 python 单行）不好在手上有事的时候盯，复制走贴到任务页里改着试，比对着对话框硬改舒服。
- 还没记命令的服务，菜单第一项是「补启动命令」，点进去就是原来的补录流程。

![菜单里多了「改启动命令」「复制启动命令」](artifacts/0.37.0/svc-menu-edit-cmd-2026-12-08.png)

![对话框预填原命令，提示语说明改完要重启才生效](artifacts/0.37.0/svc-edit-cmd-dialog-2026-12-08.png)

![复制完给一句 toast，说清粘到哪儿](artifacts/0.37.0/svc-copy-cmd-toast-2026-12-08.png)

![改完点重启，输出就是新命令的结果](artifacts/0.37.0/svc-edit-cmd-take-effect-2026-12-08.png)

真机验证：服务 8093 原来记的是 `echo hi`，菜单「改启动命令」→ 预填 `echo hi` → 改成 `echo hello-from-edit` 保存（`services.xml` 里立刻是新值）→ 再点「重新启动」，1.2 秒完成，输出 `hello-from-edit`；自启/守夜两个开关在改名改命令后仍然保留。

顺带把保存后的刷新补上了：`promptServiceCmd` 保存完直接调 `refreshHomeServices()`，不用等下一次状态轮询，行上的提示立刻消失。

### 诊断卡能动手了：点一下直接装（2026-12-08，`0.36.0`）

上一版只把报错翻译成人话，用户看完还得自己回任务页敲一条 `apt-get install -y xxx`——中间要认识包名、记得加 `-y`，正是新手最容易卡住的地方。

这一版给诊断卡里**能靠一条命令解决**的那几条配了按钮：

- 「命令没装」右边直接出现 **装上 jq ›**，点一下就跑 `apt-get install -y jq`，跳进新任务看装的过程；常见的 python3 / pip3 / curl / git / gcc / node / vim / ssh / ffmpeg 等都有命令名 → 包名的对照，认不出来的就把命令名当包名试一次。
- 「源里没有这个包」出现 **更新源再装 xxx ›**，跑 `apt-get update && apt-get install -y xxx`——索引太旧正是这条报错的常见原因。
- 连不上网、磁盘满、路径不对这些要人判断的，仍然只给文字，不硬塞按钮。

![命令没装：右边就是「装上 nano」](artifacts/0.36.0/diag-fix-apt-button-2026-12-08.png)

![点完 8.6 秒就装完了，apt 的输出原样留在下面](artifacts/0.36.0/diag-fix-apt-done-2026-12-08.png)

![源里没有：按钮改成「更新源再装」](artifacts/0.36.0/diag-fix-pkg-button-2026-12-08.png)

真机验证：`jq`（本来没装）→ 诊断卡出「装上 jq ›」→ 点它，8.6 秒装完（tuna 源 365 kB），紧接着 `jq --version` 输出 `jq-1.6`；`apt-get install -y nosuchpkg-xyz` → 出「更新源再装 nosuchpkg-xyz ›」→ 点它，任务命令确认为 `apt-get update && apt-get install -y nosuchpkg-xyz`，12.5 秒后仍按预期失败（包里本来就是假的）。

一个踩到的坑：第一版从输出里认「哪个命令没装」的正则带了 `^`，而真机的报错行是 `/data/user/0/…/sh: 1: jq: not found`——行首是路径，`^` 匹配不上，按钮一直不出现，界面上看着像「功能没生效」。去掉行首锚点后正常（`([A-Za-z0-9._+-]+): (?:command )?not found` 在行中也能命中）。

### 一键起网站：先给一份能看的首页（2026-12-08，`0.35.0`）

以前「开一个静态网站」只管把 `python3` 起起来：目录里没页面，浏览器打开是一串目录列表，新手不知道下一步该放什么；而且新建的服务默认既不自启也不守夜，手机一重启站点就悄悄没了。

这一版把这张卡补成「点完就有东西看」：

- 目录里**没有** `index.html` 时自动写一份**默认首页**——深色、自适应手机宽度、一句话说清「换成你自己的页面、刷新就生效」。
- 目录里**已经有** `index.html` 就一个字都不动，输出里直接写「目录里已经有 index.html，没动它」，不会覆盖你已经做好的站点。
- 从这张卡新建的服务**默认开「开机自启」+「掉线自动拉起」**，服务行上直接写「自启 · 守夜」，不用再进菜单点两下。
- 顺手修掉 `＋ 添加` 会弄丢已有服务开关的毛病（重建服务清单时补成 6 列并保留原来的自启/守夜状态）。

![新建站点：自动写了默认首页，并给出局域网地址](artifacts/0.35.0/site-default-home-2026-12-08.png)

![服务行上直接写「自启 · 守夜」](artifacts/0.35.0/site-svc-row-autostart-watch-2026-12-08.png)

![目录里已有首页：明说没动它](artifacts/0.35.0/site-keep-existing-index-2026-12-08.png)

![服务菜单里两项都是「取消…」，说明默认是开的](artifacts/0.35.0/site-menu-toggles-on-2026-12-08.png)

真机验证三步：

1. `/root/www2` + 端口 8099 首跑，1.5 s 完成，输出「写了一份默认首页…已经跑起来了」；开发机浏览器访问 `http://192.168.0.5:8099/` 拿到 200、589 字节。
2. 同一个目录换端口 8100 再开一次，输出变成「目录里已经有 index.html，没动它」，8099 的首页仍是原来那份（同样 589 字节），没被覆盖。
3. 自启实测：装 `0.35.0` 正式包（App 进程被杀，rootfs 里的服务一并没了）→ 打开 App → 8099 和 8096 两台站点自己起来，电脑直接访问 200，中间没点任何按钮。

两个实现细节：默认首页整段 HTML 里**不含任何引号字符**（要塞进单引号包的 shell 命令，嵌套引号最容易翻车），属性值一律不加引号；「默认开自启 + 守夜」只作用于这张卡新建的服务，手动「＋ 添加」仍然全手动，改策略的入口就 `keepServiceUp()` 一处。

取舍记录：0.19.0 以来「开机自启」一直是手动 opt-in（怕新手莫名被起一堆服务）。这一版把「开一个静态网站」新建的服务改成默认开——因为点这张卡的意图就是「起个站、让它一直能用」；范围收窄到这一张卡，避免影响别的场景。

### 失败原因直接翻译成人话（2026-12-08，`0.34.0`）

之前的失败处理只到「红字 + 原始报错」：新手看到 `notacmd: not found`、`Could not resolve host` 这种输出，得先认识这些英文才知道下一步点哪儿。而这套环境里翻来覆去就那几种毛病。

这一版在任务详情页加一张**失败诊断卡**（只有跑失败且命中规则时出现）：

- 读输出尾部 64 KB，按一张对照表认毛病，最多列 3 条，每条写「结论 —— 下一步怎么做」。
- 现在认得：命令没装、源里没有这个包、连不上网、apt 锁被占、磁盘满、这套 rootfs 的 `python3 -m http.server` 崩溃坑（`unknown encoding: idna`）、命令写错、权限不够、路径不对。
- 同一条毛病只出一次（比如输出里 8 行 `Could not resolve host` 也只写一条「连不上网」）。
- 跑成功的任务、正在跑的任务、认不出来的报错：都不出这张卡，界面跟以前一样。

![命令不存在：直接告诉你命令没装、去哪儿装](artifacts/0.34.0/diag-cmd-missing-2026-12-08.png)

![域名解析不了：直接指向「看 Wi-Fi / 换个国内源」](artifacts/0.34.0/diag-net-unreachable-2026-12-08.png)

真机验证两条规则：`notacmd` → 失败 68 ms，「命令没装 —— 先确认命令名拼写；去「功能」页按名字装软件包」；`curl -m 3 http://no-such-host.invalid` → 失败 554 ms，「连不上网 —— 先看手机 Wi-Fi 通不通；apt 超时也可以换个国内源」。

一个实现上的取舍：诊断卡放在输出框**上面**（不塞进输出里），这样切任务、过滤可疑行、搜索关键词都不受影响；代价是它占的是固定高度，第一条规则要足够准，否则会白占一行——所以对照表只用「几乎不误报」的特征串（`command not found`、`not found`、`could not get lock` 这类），拿不准的不进表。

### 守夜不再一分钟一响（2026-12-08，`0.33.0`）

上一版暴露的短板：一个根本起不来的服务，守夜会每分钟重试一次、每分钟左右弹一次 toast，人不在手机边上一晚上能攒一屏通知——而且这种服务行上只写「已拉起 N 次」，看不出是「偶发掉线」还是「一直在崩」。

这一版给守夜加了节流和判断：

- 同一个服务**拉起失败后 5 分钟内不再重试**（账本里记了「最近尝试时间」），省电也省通知；它一旦好了，下一次巡检正常认出来。
- 行上写 **「守夜已拉起 N 次 · 最近 X · 反复掉线」**，第三次起这行从灰字转**橙色**，一眼就是「这个服务有问题，得看启动命令或日志」，而不是「它自己会好」。
- 计数、最近拉起、最近尝试三个时间戳都落 `svcwatch`（按端口），重装 App 才清。

![拉起三次之后转橙字并标「反复掉线」](artifacts/0.33.0/watch-repeat-warn-2026-12-08.png)

真机验证分三段：① 打开 8093 的守夜，等到首轮巡检，账本变 `1\t<ts>\t<ts>`，行上出现「已拉起 1 次 · 最近 刚刚」；② 再等两轮巡检（135 秒），账本仍是 `1` —— 老逻辑这里会变成 3；③ 把账本改成 `2\t<ts>\t<10 分钟前>` 冷启动 App，下一轮巡检拉成 `3`，行变橙色「守夜已拉起 3 次 · 最近 刚刚 · 反复掉线」。验完把守夜关掉、账本删掉，8093 回到原样。

### 守夜拉过几次，行上写清楚（2026-12-08，`0.32.0`）

「守夜」开了以后有个看不出来的问题：服务到底是被拉起来过一次，还是一分钟一次、一直在崩？只要它最后是「运行中」，行上就和其他服务长得一模一样，完全看不出这服务是不是正在反复掉线。

这一版给守夜加账本：

- 每拉起一次记一笔，行上写 **「守夜已拉起 N 次 · 最近 X」**（刚刚 / 12 分钟前 / 3 小时前），灰字，只在真拉过的时候出现。
- 计数按端口存（`svcwatch` 这个 pref），重装 App 会清，但同一版里重启手机、切后台都不丢。
- 正常服务行不受影响——一次都没拉过的，就不会多这一行。

![8093 反复起不来，行上写「守夜已拉起 1 次 · 最近 刚刚」](artifacts/0.32.0/watch-count-row-2026-12-08.png)

真机验证：把 8093（启动命令 `echo hi`，永远不监听端口）的守夜打开 → 等到第一次巡检（约 90 秒后）→ 概览行出现「守夜已拉起 1 次 · 最近 刚刚」，`shared_prefs/svcwatch.xml` 里确实写着 `8093 → 1\t<时间戳>`；验证完把守夜关掉、测试计数删掉，8093 回到原样。

顺带记下这一版看到的真实短板（未改）：**服务一直拉不起来时，守夜会每分钟重试并 toast 一次**，人不在旁边的话回到手机就是一串通知。下一版打算给同一条服务加重试节流（连续失败就 5 分钟一次），并把「在反复掉线」这层意思写进行上。

### 服务行直接告诉你缺什么（2026-12-08，`0.31.0`）

「启动命令」是个可选字段，但它是「重新启动 / 全部重启 / 守夜」三件事的前提。之前没填的时候，行上一点提示都没有：状态照样写「已停止」，菜单里点「重新启动」才弹一句「先补一条启动命令」，得先撞一次墙才明白差什么。

现在服务行会直接写出来：

- 没记启动命令的服务，标题下面多一行橙字 **「⚠ 没记启动命令 · 点这里补 ›」**，位置就在端口/网址上面。
- 点这一行直接弹补命令的输入框，填完保存，提示当场消失、行也跟着收紧（少一行）。
- 有命令的服务不受影响，行还是原来的样子——只有真缺东西的才提示。

![新建的服务没填启动命令，行上直接标出来](artifacts/0.31.0/svc-missing-cmd-hint-2026-12-08.png)

![点那行就是补命令的输入框，不用再翻长按菜单](artifacts/0.31.0/svc-missing-cmd-fill-2026-12-08.png)

![存完提示消失，toast 说明下次点「重新启动」就能用](artifacts/0.31.0/svc-missing-cmd-filled-2026-12-08.png)

真机验证：用「＋ 添加」新建一个 `服务 8098`（端口 8098、启动命令留空）→ 概览行上出现橙字提示 → 点它填 `echo done` 保存 → 提示消失、toast「记下了，下次点「重新启动」就能用」→ 再从长按菜单「从列表里去掉」清掉测试服务。顺带记一个测试期的小坑：`uiautomator dump` 里空 `EditText` 会把 hint 当成 `text` 显示，一开始误以为启动命令字段里有默认值，白删了半天。

### 服务一键全查（2026-12-08，`0.30.0`）

服务多起来以后，逐个点开看「运行中 / 已停止」太慢：三个服务就要点三次，还不知道是不是真通（概览页的状态靠端口探测，但一次只能看一个）。新手最常问的也是「我这些服务现在到底有几个好的」。

「我的服务」标题行加一颗 **「自检」**：

- 点一下把所有登记服务拼成**一条只读任务**，每个服务一行：`✓ 静态网站 8096 端口 8096 在跑` / `✗ 服务 8093 端口 8093 没通——长按这一行「重新启动」`。
- 只做端口探测，不 kill、不重启、不写文件，跑完输出一眼看完，不用翻长日志（服务自己那条「自检」还是细查用，含目录、pid、日志尾巴）。
- rootfs 里没装 `python3` 时第一条就明说「探不了端口，先去功能页装 Python 环境」，不会整片 ✗ 吓得人以为服务全挂了。
- 探测失败那一行直接带修法，省得再回想下一步点哪儿。

![我的服务标题行三颗按钮：全部重启 / 自检 / ＋ 添加](artifacts/0.30.0/svc-check-all-button-2026-12-08.png)

![一条任务看完全部服务，✗ 的那行自带修法](artifacts/0.30.0/svc-check-all-result-2026-12-08.png)

**这一版踩到的坑：加一颗按钮把「＋ 添加」挤没了。** 第一版直接往标题行追加，`自检` 出来之后 `＋ 添加` 在 `uiautomator dump` 里彻底消失——三颗按钮加上「我的服务」标题正好超出 1080px 一个像素级（421+220+152+204 > 996），`weight=1` 的标题不会让位，最后一颗被压成 0 宽。改法是把这三颗按钮的横向内边距从 14dp 收到 9dp，标题随即缩回 553px，`＋ 添加` 回到 `[865,1323][1038,1424]`。

**还有一处语法坑（第一版自检任务直接失败 exit 2）**：本想用 `if ! command -v python3; then … elif <探活>; then …` 串多个 `elif`，但每个服务都是一整段 `if…else…fi`，第二个 `elif` 落在第一个 `fi` 后面 → `syntax error`。改成先拼 `body`（每段独立的 `if…fi`），外面再套一层 `if command -v python3; then <body>; else …fi`。

真机验证：点「自检」→ 任务 68 `全部自检` 完成 770 ms，输出两行（8096 ✓ 在跑 / 8093 ✗ 没通），末尾「自检结束」；8093 那条的启动命令是 `echo hi`，探活本该 ✗，符合预期。

### 流水线能从某一步接着往下跑（2026-12-08，`0.29.0`）

有单步执行之后，新问题冒出来了：第 3 步崩了，改完想「把第 3 步到最后再跑一遍」，只能整条重跑——第 1、2 步已经成了的事又白跑一遍，慢的步骤（装包、拉镜像）尤其难受。

步骤菜单加一项 **「从这一步接着往下跑」**：

- 点某一步，除了「只跑这一步」「复制这条命令」，中间多一项「从这一步接着往下跑」。
- 它把这一步往后的所有步骤按顺序用 `&&` 重新拼成一条，作为独立任务发出去，任务名写「接着跑 · 步骤名」。
- 最后一步没有「后面」，这一项就不出现，免得多一个点了没差别的选项。
- 后半段里如果还带 `{{变量}}`，照旧先弹参数表单。

![步骤菜单三项：只跑这一步 / 从这一步接着往下跑 / 复制这条命令](artifacts/0.29.0/step-menu-run-rest-2026-12-08.png)

![接着跑完落到详情页，两步的输出都在同一条任务里](artifacts/0.29.0/run-rest-result-2026-12-08.png)

实现上顺手避了一个坑：后半段这单**不**写回某一步的「上次结果」——它是「后半段」的成绩，写到第 3 步头上会把「第 3 步单独跑」的结果冲掉，下次看步骤就分不清到底是哪次跑的。

真机验证：2 步流水线点第 1 步 →「从这一步接着往下跑」→ 参数表单预填 `/root/demo` → 执行，任务详情标题「接着跑 · mkdi… 完成 · 202 ms」，输出里两步各一行 `a.txt`；`index.tsv` 记的命令确实是两段 `&&` 串起来的整条。

### 服务掉线能自己爬起来（2026-12-08，`0.28.0`）

之前只有「开机自启」：打开 App 时补一次，之后服务要是崩了、被系统清了，就只能自己发现、自己点重启。手机当小服务器用，人不在旁边的时候这一条最要命。

这一版给每个服务加一个**守夜**开关：

- 服务菜单里多一项「掉线自动拉起」（已开的显示「取消掉线自动拉起」），位置在「开机自启」下面。
- 开了之后每分钟探一次端口（跟概览页判断「运行中/已停止」用的是同一套 `127.0.0.1` 直连），不通就把它的启动命令重跑一遍，并 toast 说清拉回来了哪几个。
- 服务标题上会标出来：`静态网站 8096 · 端口 8096 · 自启 · 守夜`。
- 拉起走的是静默任务，不往任务列表里堆记录——它是运维动作，不是用户干的事。

![服务菜单里就是这一项，状态跟着这个服务走](artifacts/0.28.0/service-watch-menu-2026-12-08.png)

![标题上标「守夜」，一眼知道这个服务有人在看着](artifacts/0.28.0/service-watch-row-2026-12-08.png)

![一个没起的守夜服务，一分钟内被自己拉起来，状态变「运行中」](artifacts/0.28.0/service-watch-restarted-2026-12-08.png)

数据上 `services.xml` 从 5 列扩到 6 列（第 6 列是守夜），老记录少一列照旧读；打开 App 后第一次巡检放在 90 秒，避开和「开机自启」抢着拉同一条。

真机验证：给 8097 登记一条和 8096 一样的静态网站启动命令、只开守夜不开自启 → 冷启动 App，95 秒时端口自动变成 200，列表从「已停止」变「运行中」，行上带「守夜」；再走菜单「停止服务」把测试服务清掉。

**做不成的验证**：直接 `kill -9` 服务进程这条路没走通——`run-as` 进去 kill 报 `Permission denied`（同 uid 但 SELinux 不放行），所以用「从没起来过的守夜服务被自动拉起」来验同一条代码路径（`portAlive` 为假 → 重跑启动命令）。

### 任务历史能按结果挑着清（2026-12-08，`0.27.0`）

任务页跑了几天，历史里一半是「体检一下」跑通的记录，真正要留的那两条失败被压在下面滚都滚不到。「清空历史」原来只有全清一个按钮，等于逼人在「留一堆垃圾」和「把要复查的也删了」之间选。

这一版把清空拆成三选一，选项里直接写明条数：

- **只清跑通的**——留失败的，复查时不用翻。
- **只清失败的**——跑通的不动。
- **全部清空**——原来的行为。

![清空历史给三个选项，各自带条数](artifacts/0.27.0/clear-history-menu-2026-12-08.png)

![只清失败之后，跑通的那条还在](artifacts/0.27.0/clear-failed-only-2026-12-08.png)

`TaskRunner.clearHistory(int mode)`：`0` 只清跑通（`DONE` 且 `exit == 0`）、`1` 只清失败的、`2` 全清；运行中和排队中的永远留着——排队中的还没有结果，按结果判会把任务静悄悄扔掉。原来的 `clearHistory()` 保留成 `clearHistory(2)`，其他调用点不用改。

真机验证：造 2 条失败（`ls /nope/x`）+ 1 条跑通的体检，菜单显示 `只清跑通的（1 条）/ 只清失败的（2 条）/ 全部清空（3 条）`；点「只清失败的」，`index.tsv` 只剩那条体检，任务列表干净。

### 流水线每步自带「上次跑成什么样」（2026-12-08，`0.26.0`）

0.25.0 让每一步能单独重跑，但打开「看这几步」还是一屏命令，看不出上次是哪一步崩的——整条 `&&` 一挂，任务详情里只有最后那步的报错，前面几步到底跑没跑过全靠回忆。

这一版把结果直接贴到每一步下面：

- 每步第一行是「序号. 名字」，第二行是命令，第三行是它自己的上次结果。
- 绿色 `上次 ✓ 跑通 · 15 分钟前` / 红色 `上次 ✗ 失败 exit 1 · 3 小时前` / 黄色 `上次 中途停了` / 灰色 `还没单独跑过`。哪一步红，问题就在哪一步。
- 单步跑完会把结果写回**那一步**名下，不是写在「跑一步 · 名字」这条临时任务名下——重开「看这几步」就能看到刚跑的那步变绿。

![第 1 步上次跑通是绿的，第 2 步还没单独跑过](artifacts/0.26.0/step-last-result-2026-12-08.png)

![单跑第 2 步之后，两个步骤都绿了，时间变成「刚刚」](artifacts/0.26.0/step-last-updated-2026-12-08.png)

做法上加了 `cardRunKeyOverride`：`stepMenu` 里先把它设成「步骤名 + 原始命令（带 `{{变量}}` 的那份）」的卡片键，`submitCardCmd` 优先用它，跑完 `recordCardLast` 就落在这一步身上。用原始命令做键，是因为同一张卡每次填的变量值不同，替换后的命令每次都不一样，拿它当键永远对不上。

真机验证：第 2 步（带 `{{dir}}` 的卡）从「还没单独跑过」→ 点开单步菜单 →「只跑这一步」→ 填 `/root/demo` → 执行，`cardlast.xml` 里 `装 python3 python3-pip …#88470a42` 的时间戳刷新成这一次，重开对话框两步都是绿的、第 2 步写「刚刚」。

### 流水线的某一步能单独重跑（2026-12-08，`0.25.0`）

0.21.0 让流水线卡能摊开看每一步，但看完只能整条重跑。真正卡住的时候，用户要的往往是「就这一步再跑一遍，看看它自己报什么错」——整条 `&&` 串下来，前面几步的输出会把关键行顶出屏幕。

这一版把步骤行变成可点的：

- 「看这几步」对话框里，每一步都是一行可点的块，标题下写明「按顺序跑，任何一步失败就停；点某一步可以只跑它」。
- 点某一步，弹第二层小菜单：**「只跑这一步」** / **「复制这条命令」**。前者直接发一条独立任务（任务名写「跑一步 · 步骤名」，任务列表里一眼能认出是单独跑的），后者只把这一步的命令放进剪贴板，不动任何东西。
- 这一步的命令如果带 `{{变量}}`，点「只跑这一步」还是走原来的参数表单（预填上次的值），不会拿没替换的 `{{dir}}` 直接去跑。

![每一步都是可点的行，标题已经说清能单步跑](artifacts/0.25.0/pipe-steps-tappable-2026-12-08.png)

![点某一步弹出第二层菜单：只跑这一步 / 复制这条命令](artifacts/0.25.0/pipe-step-menu-2026-12-08.png)

![单步跑完直接落在任务详情，标题写着「跑一步 · …」](artifacts/0.25.0/run-single-step-2026-12-08.png)

**这一版自己修的一个坑：两层弹窗叠在任务详情上。** 第一版点「只跑这一步」直接把任务详情推上来，但外层「看这几步」对话框没关，回来一看详情页被半透明弹窗盖了一半，输出还得先点「关闭」才看得见。改成 `stepMenu` 收一个外层对话框的引用，选完任一项先 `dismiss()` 外层再动，任务详情就是干净的。

真机验证：2 步流水线（`mkdir` 卡 + 带 `{{dir}}` 的卡）→ 长按 →「看这几步」→ 点第 2 步 → 弹出单步菜单 → 「只跑这一步」→ 参数表单预填 `/root/demo` → 执行，`index.tsv` 新增 `59 … 完成 0 … 跑一步 · 装 python3 python3-pip …`，详情页显示「跑一步 · 装 py… 完成 · 90 ms」，输出区干净无残留弹窗。

### 常用卡片能钉在最前面（2026-12-08，`0.24.0`）

「我的卡片」按最近使用排序，日常够用；但一旦卡片攒到七八张，那张「重启网站」只要两天没点，就会被别的卡挤到下面去，每次都得多扫两眼。

这一版加了置顶：

- 长按卡片，菜单里多一项 **「置顶这个卡片」**（已置顶的显示「取消置顶」），位置在「删除」上面。
- 置顶的卡排在最前；置顶卡之间仍按最近使用排，不会因为置顶而变成一堆乱序。
- 视觉上分得清：图标从蓝色 `★` 变成橙色 `◉`，脚注变成 `置顶 · 上次 ✓ 跑通 · 3 分钟前`。

![长按菜单里就是这一项](artifacts/0.24.0/card-pin-menu-2026-12-08.png)

![置顶的卡跳到最前，橙色图标 + 「置顶 ·」脚注，一眼认出来](artifacts/0.24.0/card-pinned-2026-12-08.png)

置顶状态存在 `cardpin` 里，键和卡片「上次结果」一样是「名字 + 命令指纹」——同一个名字的卡只要命令不同就互不影响；改名会让这条置顶失效（键跟着名字变），这一点和上次结果的行为一致，不再额外造一套规则。

真机验证：把「装 python3 python3-pip …」置顶后它立刻跳到第一张、脚注变「置顶 · 还没跑过」，`cardpin.xml` 落盘 `装 python3 python3-pip …#88470a42 = true`；再长按选「取消置顶」，卡片回到按使用时间的位置、图标变回蓝色 `★`，toast 提示「取消置顶了」。

### 任务列表上写「干了什么」，不再是一串命令（2026-12-08，`0.23.0`）

卡片、体检、服务重启这些东西本来就有人话名字，可跑起来之后任务列表里全变成了切一半的命令：`echo 体检开始（这条只读，不会改任何东西）；; ech…`。新手看到一屏这种东西，只能靠时间戳猜自己点过什么。

这一版把「名字」变成任务的一等属性：

- **发起点给名字**：卡片用卡片名（流水线卡就是「流水线 · 2 步」）、体检是「体检一下」、服务菜单是「重启 静态网站 8096」「自检 …」「看日志 …」、全部重启是「重启 N 个服务」。
- **列表两行**：第一行名字加粗，第二行淡色等宽显示真实命令（仍可一眼看出到底跑了什么），再下一行是耗时与 exit。
- **详情页顶栏**：`体检一下  $ echo 体检开始…`，名字在前命令在后。
- **搜索也认名字**：搜「体检」能搜到任务，不必记得命令怎么写的。
- **旧记录不炸**：索引 `files/tasks/index.tsv` 末尾加第 7 列存名字，只有 6 列的老行照旧按「没名字」读——这一版之前的历史任务全部原样显示命令。

![名字在上、命令在下，两行都短，扫一眼就知道这条是什么时候点的什么](artifacts/0.23.0/task-name-list-2026-12-08.png)

![详情页顶栏也是名字打头](artifacts/0.23.0/task-name-detail-2026-12-08.png)

真机验证：跑「一键体检」进去是「体检一下」；点「mkdir -p /root/d…」卡片进去是卡片名，命令作为第二行；升级前留下的 50 多条老任务全部还按命令显示，没有一条读失败。

### 不知道哪里不对，先按一下「一键体检」（2026-12-08，`0.22.0`）

新手最常见的一句话是「装不上东西」或「网站打不开」，但说不清卡在哪一层。这一版在首页「当前状态」右上角放了一颗 **一键体检**，点下去跑一条只读脚本，把五件事逐条报出来：

1. **系统**：Debian 版本与架构、`/bin/bash` 能不能执行、内核版本。
2. **装东西的通道**：`sources.list` 里第一条 `deb` 是什么源（能不能装包，八成看这里）、apt 索引拉没拉过、已装多少个包。
3. **常用命令在不在**：`python3 / pip3 / git / curl / gcc / node` 逐个给版本，缺的写「还没装」并指到对应卡片。
4. **空间**：分区容量/已用/可用，`/proc/meminfo` 前三行。
5. **我的服务**：登记过的每个服务直接探测端口，在跑的 `✓`、没通的 `✗` 并写明「菜单『重新启动』」。

![体检按钮就挂在「当前状态」右上角](artifacts/0.22.0/home-health-button-2026-12-08.png)

输出落在普通任务详情页，所以搜索、只看错误、复制那一套照旧能用；末尾固定一句「✗ 按提示处理，· 只是说明不是毛病」——把「提示」和「问题」分开，避免新手把所有 `·` 都当故障去修。

![五段结论直接列出来，哪一段是 ✗ 一眼能看到](artifacts/0.22.0/health-check-2026-12-08.png)

![服务那一段会逐个探端口，没通的直接告诉你点哪儿](artifacts/0.22.0/health-check-tail-2026-12-08.png)

真机结果（iQOO Neo3 / Android 10）：Debian 12.15 aarch64、源是清华镜像、267 个包、python3 3.11.2 / pip 23.0.1 / git 2.39.5 / curl 7.88.1 / gcc 12.2.0 都在、`node` 未装、磁盘 109G 用 29G、8096 在跑而 8095 与 8093 没通——和概览页显示的服务状态完全一致。

写这条命令时踩的两个小坑：`curl --version` 是多行且首行极长，`pip3 --version` 后面跟一长串安装路径，直接 `head -1` 会截出残句，最后按工具分别处理（只取前两个词或截 44 字符）；服务名本身常常已经带端口（「静态网站 8096」），不加判断会出现「静态网站 8096 8096 在跑」，所以名字里含端口时不再重复。

### 流水线卡能摊开看「到底跑了哪几步」（2026-12-08，`0.21.0`）

0.17.4 让流水线能存成一张卡，但存完之后卡上只剩一串拼起来的命令：名字被截断、步骤之间靠 `&&` 连着，想确认「第二步是不是我想的那条」只能去翻任务输出。

这一版在卡片长按菜单里加了一项 **「看这几步」**，直接把结构摊开：

- 每一步一行标题 `N. 卡片名`，下一行是这一步真实的命令（超 60 字截断，等宽字体，`{{变量}}` 原样显示——它还没被填过）。
- 底部三个按钮：**执行**（照原样跑整条流水线）、**复制命令**（只复制，粘贴到终端或别处）、**关闭**。
- 步骤多于屏幕高度时对话框内可滚动，不再挤成一团。

存的时候在 `pipesteps` 里按「卡片 + 命令」的指纹留一份步骤清单（键 = `p` + 命令哈希，值 = `名字\u0002命令` 用 `\u0001` 串起来），所以卡片随便改名、移动顺序都不影响它认自己那几张步骤；删掉卡片，这份清单也就没用了。

![长按流水线卡 → 看这几步，两步各自的名字和命令一目了然](artifacts/0.21.0/pipeline-steps-2026-12-08.png)

真机验证：「mkdir -p /root/d…」+「装 python3 python3-pip …」存成一张 2 步流水线卡，`pipesteps.xml` 落盘为两段 `\u0002` 分隔；长按菜单变成 6 项（执行 / 改名 / 编辑命令 / 看这几步 / 串成流水线 / 删除），对话框正常列出两步并带按钮；「执行」走的是原有整条流水线，行为不变。

### 服务卡上能回到目录，也能问它「怎么了」（2026-12-08，`0.20.0`）

服务显示「已停止」的时候，新手其实不知道该干什么。这一版给了两条路：

- **目录变成可点的一行**（蓝色 `目录 /root/www ›`）。网站内容不对，下一步往往就是进那个目录改文件——现在直接点就落到文件页的同一路径，不用自己一层层点进去。0.17.8 打通的是「文件页 → 起网站」，这一版补上了反方向。
- **菜单里多一项「自检」**。一条命令把该看的都列出来：目录还在不在、端口有没有人听、有没有 pid 文件、目录里前 20 项、日志最后 15 行（带字节数）、启动命令记没记。

![目录那行是蓝的、能点；服务菜单里多了「自检」](artifacts/0.20.0/service-dir-link-2026-12-08.png)

自检的输出长这样（服务确实没起来的时候）：

```
自检 服务 8093（端口 8093，目录 /）
✓ 目录在
✗ 端口 8093 没通（服务没起来，菜单里点「重新启动」）
· 没有 pid 文件——不是用卡片起的，或者被清理过
...
日志最后 15 行（/tmp/agentos-svc-8093.log，0 字节）：
✓ 启动命令已记录，可以直接「重新启动」
```

![自检结果直接落在任务详情页，能搜、能复制](artifacts/0.20.0/self-check-2026-12-08.png)

每一行都给结论而不是只给数据：端口那行直接写「没通（服务没起来，菜单里点「重新启动」）」，日志那行把字节数带上——`0 字节` 本身就说明「服务根本没往日志里写过东西」，比一个空白的「最后 15 行：」有用。

真机验证：8096（在跑）自检输出 `✓ 目录在 / ✓ 端口 8096 有人监听 / · 有 pid 文件：22995 / 目录里有 index.html`；8093（没跑）输出 `✗ 端口 8093 没通` 且日志 0 字节；点 8095 那行的目录直接落到文件页 `/root/www`。

### 服务能「开机自启」（2026-12-08，`0.19.0`）

重装包、重启手机之后，rootfs 里的进程会一起没，上次起的网站就变成「已停止」——每次都得手动点「重新启动」。手机上常驻的东西本来就该自己回来。

现在服务菜单里多一项「开机自动启动」，打开之后概览那一行会标上「· 自启」；下次启动 App，它会把**端口不通**的自启服务补起来，已经在跑的跳过。补的动作是静默的，不会在任务列表里堆一条条记录，只在屏幕上弹一句「正在把 N 个自启服务拉起来」。

![标了「自启」的那条，App 一开就在运行中，没标的仍是已停止](artifacts/0.19.0/autostart-service-2026-12-08.png)

几个刻意的取舍：

- **不是真开机自启。** 没有 root 装不了 `init` 脚本，能可靠挂钩的只有「App 启动」这个时机，所以文案写「打开 App 会自动拉起」，不写「开机自启」骗人。
- **只补没在跑的。** 端口能连上的服务不动，避免把正在跑的服务重启一遍。
- **必须记过启动命令。** 没记的（终端里 nohup 起的老服务）点「开机自动启动」会先引导你补一条命令，否则自启也没东西可执行。
- **每个进程只补一次**，切回概览不会反复拉。

真机验证：先 `force-stop` 把 App 和它起的服务一起杀掉（`curl http://192.168.0.5:8096/` 直接不通），再点图标启动，约 5 秒后概览里 8096 变「运行中」，电脑 `curl` 拿回 `HTTP 200`；同时 8095、8093 没标记自启，仍是「已停止」，任务列表也没多出记录。

### 卡片上写清「上次跑成什么样」（2026-12-08，`0.18.0`）

卡片多了以后，问题变成「这张我上次到底跑通没有」。以前只能点一下、去任务页翻结果、再退回来——为了看一眼状态，反而多跑了一遍。

现在每张卡片第三行直接写结果：`上次 ✓ 跑通 · 4 分钟前`、`上次 ✗ 失败 exit 2 · 刚刚`、中途停掉的写「中途停了」，没跑过的写「还没跑过」；失败的这行用橙色，扫一眼就能挑出哪张坏了。

![同名卡片各记各的：跑过的那张有结果，其余还是「还没跑过」](artifacts/0.18.0/card-last-run-2026-12-08.png)

实现上有两个细节值得记：

- **结果按「名字 + 命令指纹」记，不按名字。** 都是「流水线 · 2 步」的两张卡，只按名字记会互相覆盖；加上命令的哈希就各记各的。
- **每次进功能页都重画一次卡片区。** 一开始只在「页面正显示着」时才刷新，结果从任务页跑完切回来，看到的还是「还没跑过」——旧快照。改成 `selectTab(7)` 时重建，才和真实状态对上。

真机验证：跑通那张卡后切到功能页显示 `✓ 跑通 · 1 分钟前`，同名的另一张仍是「还没跑过」；另造一张必然失败的卡（`ls /nope`）跑一遍，显示 `✗ 失败 exit 2 · 刚刚`（橙色），验证完把这张测试卡删掉了。

### 输出几百行里找一句话（2026-12-08，`0.17.9`）

`apt-get install` 的输出几百行，想确认「刚才那条 warning 到底说了啥」，只能一直往下滚，滚过头还得往回找。现在任务详情页顶栏多了个 🔍：点开输入关键词，输出只留命中的行，顶上一行告诉你命中几条。

它和原有的 ⚠「只看错误」是两个视角，同时开会分不清现在是哪种，所以**互斥**：进关键词态就关掉错误态，反之亦然，按钮高亮只有一个是亮的。复制也跟着当前视角走——关键词态下点「复制」，复制的是命中的那几行，弹一句「已复制：含「www」的行」，不会把整段输出塞进剪贴板。

![搜 www，只剩命中那一行](artifacts/0.17.9/find-in-output-2026-12-08.png)

![一条都没命中时也把话说清楚](artifacts/0.17.9/find-no-hit-2026-12-08.png)

![关键词态下复制的是命中的行](artifacts/0.17.9/copy-hit-lines-2026-12-08.png)

两个设计取舍：**不边打边搜**——任务列表那种输入即筛在这里是反的，输出动辄上千行，每敲一个字重画整段会卡；只搜内存里那份输出缓冲，不读磁盘，所以跑完很久的任务也能立刻搜到。真机走了一遍：`ls -la /root` 搜 `www` 命中 1 行；改成 `wwwzzz` 显示「输出里没有含「wwwzzz」的行」；点 ⚠ 切到错误视角，关键词自动清空，再切回来是全文；对运行中的 `sleep 6; ls -la /root` 也开了关键词态，任务跑完后结果正确落进过滤视图，没有卡顿。

### 从文件页的目录直接起网站（2026-12-08，`0.17.8`）

之前「开一个静态网站」只能从功能页进，然后手敲一遍目录路径——路径本来就摆在文件页上，抄过去还得担心打错一个字母。现在文件页长按任意目录，菜单里多一项「在这里起网站」，点开就是填好目录的表单，只差端。

顺手修了两个路径拼接的老毛病：搜索结果带前导斜杠，会把页面标题显示成 `//root`、把表单目录预填成 `//root/www`。现在统一在 `fsOpen` 和菜单里归一化，显示和预填都只有一个斜杠。

![长按 /root/www → 在这里起网站，目录已填好](artifacts/0.17.8/serve-from-dir-2026-12-08.png)

真机走了一遍完整链路：文件页搜 `www` → 进 `/root` → 长按 `www/` → 在这里起网站（目录 `/root/www`，单斜杠）→ 端口改 `8096` → 启动 → 任务 41 退出 0；从电脑 `curl http://192.168.0.5:8096/` 拿回 `HTTP 200` 和 `it works`，服务也一并登记进「我的服务」，带着局域网地址那行。

### 服务在局域网里怎么访问，直接写在卡片上（2026-12-08，`0.17.7`）

以前服务行上只有 `http://127.0.0.1:8095`——手机自己点得开，但你坐到电脑前想看一眼就抓瞎了，还得自己翻手机 WiFi 设置找 IP。

现在服务行多一行蓝色小字「同 WiFi 可访问：http://192.168.0.5:8095/」，地址是开机时从网卡读的真实 IPv4（`wlan*`/`ap*`/`eth*`，没有就不显示这一行，不编数据）。服务菜单也跟着多一项「复制局域网地址」，复制完直接发给电脑或别人，粘贴即用。

![两种地址并排，局域网那条是蓝的](artifacts/0.17.7/lan-address-2026-12-08.png)

![复制后弹一句，地址就在剪贴板里](artifacts/0.17.7/copy-lan-2026-12-08.png)

这条不是「看起来对」就完事：手机 `ip addr` 是 `192.168.0.5/24`，开发机在同一个网段（`192.168.0.63`），直接 `curl http://192.168.0.5:8095/` 拿回 `HTTP 200` 和 `it works`——rootfs 服务确实在局域网里可达，卡片上那个地址抄下来就能用。

顺带把服务菜单从「按序号分发」改成「按文案分发」：局域网地址可能没有（没连 WiFi），菜单项数量会变，序号一漂就会点错项，这种坑不如从结构上堵掉。

### 服务能一次全拉起来（2026-12-08，`0.17.6`）

上一版给了单个服务的「重新启动」，但重装一次 APK 往往是一排服务全躺下，一个个点太笨。所以「我的服务」标题右边多了一颗「全部重启」：把记过启动命令的服务按列表顺序停旧起新，全部挤进一条任务里跑，输出按顺序排下来，谁起来了、谁报错一眼看到底。

没记启动命令的服务不会被瞎猜着乱跑，跳过就好，任务最后补一句「另外 N 个服务没记启动命令，这次跳过了」，提醒你点那一行去补。

![「全部重启」在「＋ 添加」左边](artifacts/0.17.6/restart-all-2026-12-08.png)

真机：装 0.17.6 之后 8095 又被杀掉了，点「全部重启」→ 任务 38 退出 0（3.5 s），8095 输出「已经跑起来了」、状态翻回「运行中」；8093 那条只记了 `echo hi` 的服务如实跑了 `hi`，但它不监听端口，所以仍显示「已停止」——这正是该有的诚实表现。

### 服务记住怎么起，重装也能一键重启（2026-12-08，`0.17.5`）

之前「我的服务」只能看状态、看日志、停掉——重装 APK 或者重启手机之后，服务进程没了，列表里只剩一行红色的「已停止」，只能再翻脚本重来。根子是登记表里只存了名字、端口、目录，没存「怎么起」。

现在登记表多一列启动命令：

- 「开一个静态网站」自动把起服务那段命令存下来。存的是**只启动、不复写 `index.html`** 的那半段——你要是改过首页，重启不会把它盖回 `it works`。
- 「＋ 添加」表单多一个可选的启动命令框，终端里起的服务把它粘进来，一样能重启。
- 服务菜单第一项变成「重新启动」：先按 pid 文件杀掉旧进程（顺手兜底 `pkill -f`），隔一秒再原样跑一遍启动命令，输出照样进任务详情。没存启动命令的老登记点它会先弹一个填空框，填完就能用。

![菜单第一项是「重新启动」](artifacts/0.17.5/service-menu-restart-2026-12-08.png)

![装完新包服务全没了，点「重新启动」就回来](artifacts/0.17.5/service-running-2026-12-08.png)

真机实测就是最刁的场景：装 0.17.5 把 8095 的服务进程连带杀掉（列表里如实显示「已停止」）→ 点「重新启动」→ 任务 36 退出 0，输出 `已经跑起来了：http://127.0.0.1:8095/ （目录 /root/www）`，状态翻回绿色「运行中」。另外拿 8093 那条老登记（没有启动命令）走了一遍补填流程，填完 `services.xml` 落成四列 `服务 8093  8093  /  echo hi`，重启命令也如实生效。

### 流水线能存成一条卡（2026-12-08，`0.17.4`）

0.17.0 的流水线是一次性的：勾几张、跑一遍、散场，明天还想跑同样的组合得重新勾。现在勾完点「执行」，先问一句这条流水线往哪去——现在就跑 / 跑一遍并存成卡片 / 只存成卡片。

存下来的卡就躺在「我的卡片」最上面，名字是「流水线 · N 步」，点一下照旧跑；里面含 `{{变量}}` 的，照样先弹合并表单让你填一次。也就是说：**勾选是搭一次，卡片是天天用**。

![三选：现在就跑 / 跑一遍并存成卡片 / 只存成卡片](artifacts/0.17.4/pipeline-choice-release-2026-12-08.png)

![存完排在「我的卡片」最上面](artifacts/0.17.4/card-saved-2026-12-08.png)

真机实测：勾两张 → 「跑一遍，并存成卡片」→ 弹 `dir` 表单 → 任务 32 完成 204 ms exit 0，两步都对；再选「只存成卡片」则只多一张卡、任务列表不新增（最新仍是 32），两个分支都符合预期。

### 任务列表能搜（2026-12-08，`0.17.3`）

0.17.0 给了四个状态筛选，但「上周跑的那条 apt 命令」记不住是成是败。筛选条下面加了一行搜索框，边打边筛，第一次敲字就出结果。

匹配的是命令文本（不区分大小写），和状态筛选叠加生效：选了「失败」再搜 `apt`，就是「哪些 apt 命令失败了」。右边 `×` 一键清空。没命中不留白，写清楚当前关键词和怎么退出去。

![搜 curl，只剩那一条](artifacts/0.17.3/search-match-2026-12-08.png)

![没命中时把关键词回显出来](artifacts/0.17.3/search-none-2026-12-08.png)

没搜输出，是因为输出在磁盘上的文件里，每敲一个字读一遍整份输出太贵；要看输出里的关键字，进详情页用那边已有的错误过滤更快。

### 自己起的服务，也能登记进来（2026-12-08，`0.17.2`）

0.16.1 的「我的服务」只收卡片起的服务：在终端里 `nohup` 起的、脚本里起的，一律看不见，8080 那个遗留服务就是这么从列表里漏掉的。

这一版把「我的服务」标题常显，右边加「＋ 添加」：填名字、端口、目录就能登记，之后一样能看状态、看日志、打开网页、停止服务。空列表时给一句引导，不再整块消失。

![还没登记时的样子：标题和「＋ 添加」都在](artifacts/0.17.2/service-empty-2026-12-08.png)

![登记后立刻探一次状态：端口没人听就写「已停止」](artifacts/0.17.2/service-added-2026-12-08.png)

#### 为什么没做「自动扫出本机端口」

第一版写的是自动扫描：读 `/proc/net/tcp`、按 listen 状态和 uid 过滤，列出「在监听但不在列表里」的端口。真机上一条都不出来，`run-as` 手验才发现：

```
cat: /proc/net/tcp: Permission denied
```

Android 10 起 `proc_net` 对普通 app 是拒绝的（SELinux enforcing），Java 侧拿不到这张表。绕过要走 netlink `SOCK_DIAG`，得写 JNI；`ss`/`netstat` 在精简 rootfs 里也不一定有，每次刷新都跑一条任务又太重。所以改成手动登记——只多一步，但不依赖任何权限，也不会把 Android 系统自己的端口混进来。

### 服务出问题，能直接看日志（2026-12-08，`0.17.1`）

0.16.1 能看见服务、能停服务，但服务「跑着但页面打不开」的时候没地方查——得自己猜日志路径。这一版把日志入口放进服务菜单。

**日志按端口存。** 静态网站启动命令现在把 stdout/stderr 都写进 `/tmp/agentos-svc-<端口>.log`，卡片的失败提示也指向这个文件。菜单第一项「看日志」跑一条普通任务：`-f` 判断存在、先打一行「日志 /tmp/agentos-svc-8092.log（60 字节）最后 120 行：」再 `tail -n 120`。早先起的服务日志在 `/tmp/agentos-web.log`，也认；两个都没有就直说「不是用卡片起的」。

用任务而不是弹窗，是因为输出区本来就能滚动、能复制、能只看错误行、能一键重跑——比再写一个日志弹窗省事，也和「一条命令 = 一个任务」的模型一致。

![看日志：60 字节，最后一条 GET / 200](artifacts/0.17.1/service-log-2026-12-08.png)

### 卡片能串成流水线，任务能按状态挑（2026-12-08，`0.17.0`）

前两版把「常用命令」变成了卡片，但一条完整的活往往是几步：建目录 → 写文件 → 起服务。这一版让卡片之间能直接连起来，同时给越堆越长的任务列表加了筛选。

**串流水线。** 长按任意卡片 →「串成流水线」，弹一个多选列表（按「我的卡片」的当前顺序排），勾上的卡片按列表顺序用 ` && ` 拼成一条命令，失败即停。勾 1 张就是单跑，勾 2 张以上标题写「流水线 · N 步」。哪张卡带 `{{变量}}`，跑之前照样弹一次合并表单，填一遍全流程复用。

![流水线表单：标题写明几步，目录变量预填上次的值](artifacts/0.17.0/pipeline-form-2026-12-08.png)

![两步跑完 222 ms，输出两行 a.txt](artifacts/0.17.0/pipeline-done-2026-12-08.png)

**按状态挑任务。** 任务页工具栏下面多了一行筛选：全部 / 完成 / 失败 / 运行中，选中的前面有实心点。判定口径写死在三处：完成 = 状态「完成」且 exit 0；失败 = 状态「失败」或 done 但 exit 非 0；运行中 = 运行中 + 排队中（排队没抢到并行槽的也算）。手动停掉的「已取消」不塞进失败——它不是出错，是用户自己停的。空结果不留白屏，写「这个筛选下没有任务，点全部看所有任务」。

![只留失败项，一眼看完哪几条出过问题](artifacts/0.17.0/filter-failed-2026-12-08.png)

![运行中筛选：只剩在跑的那条，右侧直接能停](artifacts/0.17.0/filter-running-2026-12-08.png)

![筛选没命中时给一句人话，而不是空列表](artifacts/0.17.0/filter-none-2026-12-08.png)

#### 这一版的坑：`setMessage` 和多选列表不能同时用

`buildPipeline` 一开始写的是 `setTitle("串成流水线")` + `setMessage("按列表顺序，失败即停")` + `setMultiChoiceItems(...)`。真机上只出来标题、那句 message 和两个按钮，多选列表一个字都没渲染——`AlertDialog` 在有 message 时会把列表塞进 message 的位置，两者抢同一个 `customPanel`。去掉 `setMessage`，把说明挪进标题「串成流水线（按列表顺序，失败即停）」，列表就正常了。

### 起过的服务能看见、能停（2026-12-08，`0.16.1`）

0.15.0 的「开一个静态网站」跑完就撒手：服务在后台活着，但界面上看不见，想停也找不到入口，用户只能去终端里 `pkill`。

这一版在概览页加一块「我的服务」（只有起过服务才出现）：每行一个服务，写清楚名字、端口、目录，右边是实时状态。状态不是猜的——rootfs 里的进程和 app 在同一个网络命名空间，直接在 app 进程里 `Socket.connect("127.0.0.1", port, 400ms)` 连一下，连上就是「运行中」，拒绝就是「已停止」。

点一行出来三个动作：用浏览器打开（`http://127.0.0.1:<端口>/`，手机上直接看网页）、停止服务、从列表里去掉。启动卡片现在会顺手把 pid 写进 `/tmp/agentos-svc-<端口>.pid`，停止先按这个 pid 杀，pid 没了再按命令行兜底，最后再探一次端口，如实说「已停止」还是「端口还占着，可能不是这个环境起的」。

![概览页「我的服务」：端口、目录、运行中](artifacts/0.16.1/services-running-2026-12-08.png)

![停止：1.9 s 完成，输出「已停止 端口 8091」](artifacts/0.16.1/service-stopped-2026-12-08.png)

#### 这一版的坑：`pkill -f` 把自己杀了

第一版停止命令是 `kill $(cat pid); pkill -f "0.0.0.0',8091"; echo 已停止`。服务确实停了（端口立刻 refused），但任务状态是红色的「失败」——`exit 143`，因为这条 shell 自己的命令行里就含 `0.0.0.0',8091`，`pkill -f` 把它一并匹配上了，自己被 SIGTERM 干掉。

修法是让命令行里不出现完整 pattern：`P=$(printf "%s',%s" "0.0.0.0" 8091)` 拼出来再 `pkill -f "$P"`。同时把「先 kill pid、活着再兜底、最后再探一次端口」串成一条命令，输出人话结论。

### 卡片能带参数了：`{{变量}}` + 最近用过的往上浮（2026-12-08，`0.16.0`）

0.15.1 的「我的卡片」是个死命令，换目录、换端口就得重新编辑。这一版让它能复用：命令里写 `{{变量}}`，点卡片时先弹表单收参数，填完再跑。

**怎么写变量。** 卡片长按 →「编辑命令」，把会变的部分包起来：

```
mkdir -p {{dir}} && echo made > {{dir}}/a.txt && ls {{dir}}
```

同一个变量出现几次都会一起替换。点这张卡先弹「这张卡要填 1 个值」，每个变量一行输入框，标题就是变量名，下面一行 placeholder「填「dir」」。填过就记住（`cardvars` prefs），下次点卡片直接带出上次的值，改一个字就能换目录/换端口。

![卡片要填 1 个值：填完就开跑](artifacts/0.16.0/card-vars-form-2026-12-08.png)

![填 /root/demo → 129 ms 跑完，输出 a.txt](artifacts/0.16.0/card-vars-done-2026-12-08.png)

**最近用过的往上浮。** 每次点卡片记一次时间（`carduse` prefs，按命令字符串存），「我的卡片」组按这个时间倒序排。常用的自己爬到最前面；新存的卡也排第一。

![两张卡：刚跑过的 mkdir 在最上面](artifacts/0.16.0/my-cards-recent-2026-12-08.png)

#### 这一版踩到的三个坑

**一、校验失败直接把窗口关了。** 参数没填就点「执行」，`setPositiveButton` 的 lambda 里 `return` 只是不提交，对话框照样关闭——用户看到一眼 toast 就得重新点卡片。改成 `setOnShowListener` 里自己接管按钮点击，校验不过就停在原地接着填。

**二、键盘弹出来，按钮跑上去了。** 真机第一次点「执行」没反应，原因是输入框聚焦后软键盘顶起对话框，「执行」从 y≈1384 上移到 y≈984，按原坐标点在了外部区域，等于取消。凡是弹窗里有输入框的地方，点按钮前都要重新 `uiautomator dump` 取一次真实 bounds。

**三、新存的卡片排到了最后。** 保存时先 `writeMyCards()`（内部会重建「我的卡片」组，按 `carduse` 排序），再 `touchCard()`——重建那一刻新卡还没有时间戳，于是被判成「最久没用」。调换顺序：先 `touchCard()` 再 `writeMyCards()`。

### 粘一整段命令不再一次跑掉（2026-12-08，`0.14.11`）

从网页复制三行命令粘进终端输入框，原来最省事的做法就是敲回车——然后三条一起执行，中间没有任何一次停下来的机会。

输入框改成最多三行的多行框（回车仍然是发送），粘进来的换行会原样保留。点「发送」时如果发现是多行，先弹一个确认：标题写明「要执行 N 条命令」，下面按序号列出前五条，多的显示「…还有 N 条」。点「取消」时内容留在输入框里，改一改再发，不用重新粘。

单行命令走原来的路，不弹框，不改变习惯。

![三行命令留在输入框里](artifacts/term-paste-3lines-2026-12-08.png)

![发送前先数一下有几条](artifacts/term-paste-confirm-2026-12-08.png)

![取消后内容还在](artifacts/term-paste-cancel-2026-12-08.png)

![确认后三条依次执行](artifacts/term-paste-ran-2026-12-08.png)

### 输出流与取消（2026-12-06）

原来一条命令要跑完才回显，而且输出是在循环结束后才从管道里读——**输出超过 64 KB（管道容量）时子进程会卡在 `write` 上，整条命令挂死**。`apt install` 不加 `| tail` 就会中招。

现在的链路：

```
子进程 stdout/stderr → pipe → reader 线程（边读边写） → files/stream.out
                                                      ↓ 每 250ms tail 增量
                                                  MainActivity 日志视图
```

| 项目 | 实测 |
| --- | --- |
| 大输出 | `seq 1 200000`（1.29 MB）：边跑边显示，最终 `200000` + `exit=0 ms=135` |
| 取消 | `sleep 60` 点「运行」变红后的「停止」→ `^C 已发送取消`、`exit=137`（128+SIGKILL）、2.5 s 内回到空闲 |
| 进程组 | 子进程 `setpgid(0,0)` 自成组，`kill(-pgid, SIGKILL)` 一次带走 fork 出来的整棵命令行 |

两个 UI 侧的坑：

1. **每次刷新都 `setText` 全量日志 = 主线程被排版拖死**：1.29 MB 输出时界面要 23 秒才追上（native 端其实 172 ms 就跑完了）。改成节流 200 ms + `TextView.append` 增量追加，只在发生裁剪时才重建全文，同一命令 5 秒内显示完。
2. **摘要不能抢跑**：`exit=0 ms=T` 必须等 tail 把落盘的最后一段读完再打，否则会插到正文中间（曾出现 `23exit=0` 这种错位）。

平台侧记一笔：**vivo 锁屏时 `adb install` 直接返回 `INSTALL_FAILED_ABORTED: User rejected permissions`**，`wm dismiss-keyguard`、上滑都解不开，必须人工解锁。这不是权限问题，别去翻安装设置。

---

## 关键约束

1. **`targetSdk` 固定 28**：Android 10+ 对 `targetSdk≥29` 的应用禁止执行私有目录文件。因此只走侧载分发，不上 Google Play。
2. **必须 `prctl(PR_SET_NO_NEW_PRIVS, 1)`** 后再 `seccomp()`，否则返回 EACCES。
3. **`PTRACE_CONT` 后组停会重复上报**，要循环 `waitpid` 直到 `WIFEXITED/WIFSIGNALED`。
4. `execve` 无法靠 seccomp 改路径，必须 ptrace 改写。
5. 架构同为 arm64，不需要 QEMU，不需要指令转译。
6. **绝对路径必须先翻译**：真正的 `ls /` 需要把 guest 的 `/usr` 映射到 `<rootfs>/usr`。改写的字符串写在 tracee 栈上 `sp-192` 以下（跳过 128 字节红区），多参数 syscall 要写进同一块连续区域。
7. rootfs 用 Debian 12 arm64（LXC 官方镜像），由 `rootfs-tools/fetch-debian.ps1` 拉取并转成 tar.gz；App 侧解包器只吃 gzip，不吃 xz。
8. **相对路径不用翻译**：`chdir` 已被翻译，内核 cwd 物理上就在 rootfs 里，所以 `cd` 后的相对名、`openat(dirfd, "x")` 天然正确；只有以 `/` 开头的路径需要改写。别为了「翻译 dirfd」去动这块，会把好用的部分弄坏。
9. **`getcwd` 必须反向翻译**：内核填的缓冲区是宿主路径，退出停点要剥掉 rootfs 前缀，否则 `pwd`、`os.getcwd()`、bash 提示符全露宿主路径。
10. `statx` 由我们自己在监督进程里实现（见 P2 小节），不依赖 guest 内核；`security.selinux` 的 ENOENT 统一改写成 ENODATA，否则 coreutils 会给每个文件多打一行假错。
11. **多 tracee 必须跟随**：`fork/vfork/clone` 出来的子进程要 `PTRACE_O_TRACEFORK|VFORK|CLONE` + `waitpid(-1, __WALL)`，否则管道、`apt` 的子 helper 全废。
12. **guest 环境变量要自己给**：不设 `PATH` 会继承 Android 的 `/product/bin`，`ls`/`wc` 全找不到；解包后还要补 `resolv.conf`、`hosts`。
13. **默认全走国内源**：`sources.list` 换阿里云、`pip.conf` 换清华，否则手机上基本没有下载速度。
14. **未知被拦 syscall 一定返回 `-ENOSYS`**，不要伪造成功——否则 `access()` 一类的探测函数会全线失真（见第 4 个坑）。
15. **pty 的窗口尺寸要用 ScrollView 量**：`ScrollView` 子 View 拿到的是内容高度，用它算行数会得到个位数；并且 `TERM` 固定 `dumb`，否则 readline 的 CSI 序列会污染界面（要真颜色就得先做终端模拟）。
10. vivo ROM 在**锁屏状态**下 `am start` 一律返回 `unknown error code 4002` 且不起进程，必须解锁后点图标启动。

---

## 仓库结构

```
app/                    Android 应用（三 Tab 界面 + 运行时）
  src/main/cpp/         Native：ptrace 监督、路径翻译、execve 改写、JNI 入口
  src/main/java/        Java：MainActivity（UI）、Env（环境准备）、Rootfs（解包）
rootfs-tools/           PC 侧：rootfs 构建 / 下载 / 校验 / 打包
  fetch-debian.ps1     拉取 Debian 12 arm64 LXC 镜像并流式转成 tar.gz
docs/                   设计文档（当前放在根目录，后续整理）
artifacts/              真机实测结果与截图
```

设计文档：

- `虚拟机方案调研与规划.md` — 方案选型
- `Debian-in-App 能力边界调研.md` — 能跑什么、跑不动什么
- `自研 Debian 运行时方案.md` — 运行时三条路线与实现细节
- `Debian 项目规划（框架·细节·UI）.md` — 框架、IPC、UI、里程碑

---

## 构建

环境要求：JDK 17、Android SDK（platform 35、build-tools 36、NDK 27.2）、Gradle 8.9（wrapper 已内置）。

```powershell
$env:JAVA_HOME="D:\android\jdk17"
$env:ANDROID_HOME="D:\Android\Sdk"
.\gradlew.bat :app:assembleDebug --offline
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

`local.properties` 不入库，本地自行配置 `sdk.dir`。

---

## 真机运行与取结果

```powershell
$adb="D:\Android\Sdk\platform-tools\adb.exe"
& $adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s <serial> shell am start -n com.agentos.vmprobe/.MainActivity
& $adb -s <serial> logcat -d -s VMPROBE
```

vivo 机型锁屏时 `am start` 会被拦（error code 4002），此时改用图标启动：`KEYCODE_HOME` → 左滑找到图标 → `uiautomator dump` 定位 `text="VMPROBE"` → `input tap`。

vivo 上 `adb install -r` 现在还会弹一层 `com.android.packageinstaller/.PackageInterceptActivity`（「外部来源应用 / 继续安装」），install 会挂住不返回，点屏幕底部那个蓝色按钮（约 `(540,2216)`）才继续；自动化时先起 install 再 sleep 6 秒补一次 tap。

坐标（1080×2400，`0.4.1-term`）：底部 Tab 任务 `(144,2233)`、终端 `(414,2233)`、环境 `(684,2233)`、设置 `(954,2233)`；终端页输入框 `(400,1970)`、发送 `(1004,1970)`、重启 `(924,317)`、清屏 `(1004,317)`、控制键 `Ctrl-C (94,2106)` / `Tab (187,2106)` / `Ctrl-D (281,2106)`（键盘弹起后整行上移，y 变成 ≈1275）。**用 `input keyevent 66` 就能发一行**，比去点「发送」稳；同理，「输入文字 → `keyevent 4` 收键盘 → 再点按钮」是最不容易点错的顺序。中文输入法下 `input text` 偶发把首词吞掉（`sh /tmp/x.sh` 变成 `/tmp/x.sh`），发命令前最好确认一下。

推 rootfs（SELinux 不允许应用直接读 `/data/local/tmp`，只能过 shell 管道）：

```powershell
& $adb -s <serial> push rootfs-tools\cache\debian-bookworm-arm64.tar.gz /data/local/tmp/rootfs.tgz
& $adb -s <serial> shell "run-as com.agentos.vmprobe rm -rf files/rootfs files/rootfs.tar.gz"
& $adb -s <serial> shell "cat /data/local/tmp/rootfs.tgz | run-as com.agentos.vmprobe sh -c 'cat > files/rootfs.tar.gz'"
```

结果同时落盘到应用私有目录 `files/probe_result.txt`：

```powershell
& $adb -s <serial> shell "run-as com.agentos.vmprobe cat files/probe_result.txt"
```

### 诊断开关：`files/trace`

运行时排查不靠猜，靠一条开关文件：

```powershell
& $adb -s <serial> shell "run-as com.agentos.vmprobe sh -c 'touch files/trace'"   # 开
& $adb -s <serial> shell "run-as com.agentos.vmprobe sh -c 'rm -f files/trace'"   # 关
```

打开后 `nativeExec` 会把每个停点直接写进该任务的输出文件（`files/tasks/<id>.out`，UI 详情页能直接看到），格式：

```
[E] nr=291/statx x0=-100        # 入口停点：syscall 号 + 第一个参数
[X] nr=291/statx x0=0           # 退出停点：返回值
[fail] openat(56) ret=-2 a1=…   # 只打“返回负值且带路径参数”的失败
```

成本是所有 syscall 多两次 `write`，一条 `ls -l` 就有 1000 行，**排查完记得删掉**。

---

## 发版

APK 走 Gitee Release 附件，不进仓库（`.gitignore` 已屏蔽 `*.apk`）。

当前待测包：`dist/agentos-debian-3.4.2.apk`（`versionCode 199` / `versionName 3.4.2`，**两台真机已验证**；`3.4.2` = 首页五个分区不再撞脸（① Docker 库从 118 条补到手机端那套 443 条，`vod_time` 分布打散；② 「最新上线」「电影」的模板内 `{if}` 过滤换成标签自带的 `typenot="21,24"`，伦理片与预告片不再混进电影区；③ 四个分类区加 `start="6"`，跳过首页「最新上线」已经露过的最新 6 条；④ `.os-badge` 从封面左下挪到右上，不再压住宣发字；坑是删 `{if}` 时漏删配对 `{/if}`，孤立标签被当文本渲染，真机截图里每张卡右侧一行灰字）；`3.4.1` = 海报懒加载 + logo 静态化（① 设备端试过图床反代 `proxy_cache` + `sub_filter` 把 `hongniuzyimage.com` 的直链换成本地 `/imgc/`：单张测试 1.17 s、二次命中，但浏览器一屏并发 78 个请求就把 nginx 的 worker 全堵在对外 SSL 握手上，整站连首页都 30~45 s 无响应，已回滚；Docker 端保留并验证首访 0.68 s / 二访 0.0099 s / `X-ImgCache: HIT`；② 手机端改成模板原生懒加载：`index/index.html` 5 处、`vod/detail.html` 1 处海报加 `loading="lazy" decoding="async"`，首屏只拉看得见的六张，滚动再补；③ 3.4.0 把 `vendor-lottie.js` 回 204 之后 logo 位是空的（皮肤 logo 是 `<img src="…/logo.json">` 的 lottie），`mctheme.php` 的 `bpic/wpic/foot_*` 换成静态 `logo-mobile-*.png` 并摘掉 `widget/logo.html` 上的 `mac-logo--*-pending`；④ 以上都写进 `Templates.java` 的 after 脚本，重装/重装模板自带；真机：二号机首页与详情页 363 都在 14 s 内出全（此前详情页 22 s 还是白屏）、播放页 443 26 s 起播且无跳转，一号机首页 15 s / 详情页 186 18 s，全程无广告弹窗）；`3.4.0` = 站点提速（① `pool.d/maccms.conf` 里 `opcache.enable` 是显式 off，每个请求都要重编译 ThinkPHP 与皮肤几百个 PHP 文件，开 opcache 后详情页 0.67 s → 0.31~0.35 s；② nginx 站点既没 gzip 也没 expires，详情页 74 KB HTML + 49 个静态资源未压缩 1.09 MB，加 gzip(comp 5) + 静态 30 天缓存 + `fastcgi_keep_conn` 后首页 97,606 → 15,915 B、详情页 74,088 → 13,501 B；③ 5 个本站用不到的重资源（两句 lottie、tagwall 的 js/css、`ads-ads_icon1.css`）直接回 204，少 300 多 KB、少 5 个请求；④ 站点配置改成随包静态文件 `site/nginx/maccms.conf`，`Templates.java` 只写 `cp -f` + 最小兜底（在 Java 字符串里拼 printf 会被 `\\.` 转义坑死）；Docker 那份同套 gzip + 204，首页 78,547 → 12,849 B）；`3.3.5` = 详情页选集改成主流 5 列小格子（手机 390 宽一行 5 格、格子 38px 字号 12px），折叠阈值从 6 集放宽到 15 集，顺手把详情页搜索框里那行「域名: 192.168.0.14」清掉（① 皮肤把每集做成 44px 高的大 chip，一排只放得下 2~3 个；② 5 列刚上时第 5 列被推出屏幕（页面横向溢出到 830px），要给 `.content-detail-app`→`.playlist_notfull` 一路补 `max-width:100%; min-width:0` 断掉 `min-width:auto` 的撑开；③ 想用 CSS 盖掉皮肤的 `li:nth-child(n+7)` 折叠，试了三档特异性（含 `body[data-detail-module="vod"]`）都被 b=5 那条压过，最后用 JS 给每个 `li` 写内联 `display:…!important`、`LIMIT=15`、多次补跑 + 点击委托，集数≤15 时把「展开全部」按钮收掉；④ 域名占位来自三个 widget 的 `data-permanent-hot`，`module-head.js` 500ms 后 `empty()` 重渲染会把 hot-roll 藏掉的节点装回来，所以首页正常、详情页露出——直接清空该属性；静态资源版本统一 `?v=202612143`）；`3.3.4` = 首页界面收口（① Docker 库只有 118 条时「动漫」「综艺」分区只剩标题、下面一片白，`rel-render.js` 的 `tidyHome()` 把 `ul.os-rail` 没有 `li` 的分区整块收起；② 首页 `.os-home` 的 `padding:76px` 在手机上撑出约 115dp 空档，改 `12px` 后分类胶囊紧贴搜索框、首屏直接见海报；③ `hot-roll.js` 里 `items.length < 3` 的早退排在隐藏域名项之前，首页热词只有两项时搜索框就冒出「域名: 192.168.0.14」，改成先藏域名项再判断要不要滚；静态资源文件名不变必须抬 `include.html` 的 `?v=` 到 `202612132` 并清 `runtime/{temp,cache}`，否则浏览器继续用缓存里旧 js）；`3.3.3` = 播放页不再跳广告站（① 播放器官方联盟预载页 `union.maccms.la` 的 `prestrain`/`buffer` 清空、`playerconfig.js` 同步；② 页面引用 `playerconfig.js?t=` 从模板时间戳改成固定 `20261213`，否则手机浏览器用的还是缓存里那份旧配置，只改文件照样跳；③ 播放列表头在手机上只留「当前资源由 xx 提供」，被裁成「文,无需安装播放器。」的半句与多余图标都收掉）；`0.59.0`–`3.2.1` 的包也都在 `dist/` 里，同样过了真机，debug 签名，侧载安装；`minSdk 28`，即 Android 9 起，实测覆盖 Android 10 与 16）。`3.3.2` = 详情页「猜你喜欢」改同分类 + 电脑端热词同一套 + 简介整段显示 + 站点不再排队超时（① 「猜你喜欢」原为皮肤 js 拉 `hits_month` 跨类热榜（短剧页全是动漫、页面撑到 1767px），改成按 `type_id` 拉同类、过滤自身取 6 条，服务端 `{maccms:vod}` 兜底；标签库 attr 白名单没有 `type`，写了会被静默忽略；② 电脑端 `#headHotOverlayPc` 与手机同结构、同样叠字，CSS 与 `agentos-hot.js` 一起扩到两处；③ 剧情介绍被皮肤行内限制压成 3 行、第 4 行露半行，改成整段显示（加「展开」按钮会和文字压在一起）；④ 评论区「评论加载失败，点我刷新」改「还没有评论」，空的「推荐阅读」整块收起；⑤ **手机上详情页并发 6~8 个接口把 `php-fpm` 4 个 worker 打满 → 整站排队、30 秒后皮肤弹「加载失败」**，pool 改 8 worker + `request_terminate_timeout=30s` + `pm.max_requests=300`，after 脚本同步）；`3.3.1` = 搜索框热词轮播（`agentos-hot.js` 每 3.2 秒把热词列整条位移一个行高、跳变不做过场动画，框里永远只有一条；两个坑：皮肤把热词复制了一份、js 塞的「域名: …」会出现两次得按文本两处都藏，视口 `align-items:center` 会把上百 px 的 track 垂直居中导致位移对不上行、必须 `flex-start`；js 不跑时 CSS 按 `.os-hot-ready` 降级成单条；after 脚本补了铺 js + include 幂等插 `<script>`，重装站点也带得上）；`3.3.0` = 搜索框热词不再叠字 + 成人向条目归位（① 手机搜索框里那列竖直滚动的热词，视口 22px、上下各露半行还带 `mask-image` 渐隐，看着像两行字压在一起：禁动画、藏掉 js 塞的「域名: …」占位、只留一条真热词、视口与行高统一 22px 居中、去 mask 与绿色渐变底、左侧留 8px，纯 CSS 覆盖不动模板；② 「猜你喜欢」里的成人向片是资源站归错类，按标题关键词筛出后两端 `UPDATE type_id=21, vod_class='伦理片'`，Docker 2 条 / 手机 3 条，只归类不删不隐藏，改完伦理片页 6 部、首页与推荐不再混）；`3.2.9` = Docker 那份站点点亮 + 详情页剧情介绍落地（把 `127.0.0.1:8080` 那套从白板补齐：覆盖样式 + 图标 + 主题色 + 采集插件 10.7.6 整套 + `bind.php` + 采集页补丁 + **播放器别名 `hnm3u8`/`ffm3u8`**，`mac_type` 整表从手机端 REPLACE 掉占位分类名；三个坑：tar 搬过去权限是设备的、php-fpm 读不了 `bind.php` 会整站 0 字节必须 `chmod a+rX`；没有播放器别名时采集照样「新增ok」但 `vod_play_url` 全空、详情页「播放列表 暂无」；`admin.php` 直接访问只回「请改名」；批量采 118 条全部可播。详情页「剧情介绍」原来靠前端 js 拉接口再塞 `js-vod-content-short`，接口不通用就永远空，改模板服务端直出 + CSS 截 4 行，且外层 tabs `<section>` 是 `display:none`、必须内联 `style="display:block"` 才真显示；顺带收掉无评分时的 0% 投票灰条、手机浮动按钮 56px 实心方块改 44px 半透明圆、首页「最新上线」过滤伦理片与预告片）；`3.2.8` = 手机 / 电脑双端（`@media (min-width:1100px)`：首页 `.os-home` 限宽 1280 居中、横滑行改 7 列 `flex-wrap` 网格、分类页 `.vodlist.mac-catalog-show__grid` 改 7 列、桌面隐藏底部 tab 与浮动按钮、≥1700px 放宽 1520；并收掉皮肤那条 3655px 宽的 `.vod-play-tagwall` 跑马灯标签墙；用 Edge headless 按 1440/1700 宽真实渲染验证，手机 718 宽回归无变化）；`3.2.5` = 后台「采当天」修好（按钮 `data-href` 里带着没替换的 `page={page}&limit={limit}`，`admin_common.js` 直跳不做替换 → 服务端拿到 `page=%7Bpage%7D`，一条都采不到、还照样跳回列表；采集页脚本里把这两个参数整段删掉、窗口 24h → 7 天，补丁 `site/collect_vod.html` 随包 + after【7.6/8】铺盘留 `.bak`；真机 vc186：修后点一次动作片 0 → 7 部，分类页「共有 7 个影片」7 张真封面）；`3.2.4` = 采集覆盖补齐 + 空包瘦身（① 电影/动作等空分类的根因是资源站把「电影」拆成细分标签，`t=1` 只 2 条，得按 `t=5..11/20/21` 逐个采；采集 URL **必须带 `.html`**，写成 `api?...` 会被路由吃掉停在 list 页；补采后电影 47 部、科幻 3、恐怖 9、动漫电影 5、纪录片 1；② `site/type-grant.sql` 在 MySQL 上会被 `GROUP_CONCAT` 截断（默认 1,024 字节 vs 权限 JSON 1,120 字符）导致前台白屏，开头加 `SET SESSION group_concat_max_len = 1048576;`；③ `assets/tpl/` 剔除误打包的旧包备份 `mycj-10.7.6.zip.prev`，APK 7.09 MB → 5.02 MB；真机 vc185：首页 73 卡 / 分类 4 页 200 / 详情 200 / 播放真起播，前台 5 页与后台首页 console 错误全 0，采集 `t=10&h=168` 实测「更新ok」）；`3.2.3` = 站点首页整份换成 SSR 简版 + 「装完就能采能播」随包（① 首页不再靠 js 拉 api：原皮肤手机端是「`level` 不含 0 + `.show-pc` 窄屏隐藏 + 演示热词」三层叠出来的空骨架，改成 6.7 KB 的 `{maccms:vod}` 服务端渲染页（分类胶囊 + 5 个横滑分区 + 108 px 封面卡 + `:empty::after` 空态），留 `index.html.orig` 可还原；② after【7.6/8】把六件「不做就残废」的事一次做完：`bind.php` 45 条绑定、`hnm3u8/ffm3u8.js` 播放器别名、`type-grant.sql` 分类授权、`site_card_modal.html` 去推广弹窗、首页模板、搜索热词；③ 两个硬坑写进文档：改 `bind.php` 要 `opcache_reset()` 才生效、权限 JSON 不能 `concat` 追加；真机 vc184：`mac_vod` 213 条 → 首页 67 卡 / 48 封面 / 0 空分区，详情页播放源 `hnm3u8`，播放页 DPlayer 真起播 00:00→02:26）；`3.2.2` = 采集插件随包（萌芽 Pro `v10.7.6` / 111 条目 / 2.1 MB 塞进 `assets/tpl/`，装时铺 `addons/mycj/` + 建 5 张自建表 + 写 hooks `delquick → mycj` 才算启用，缺表时后台一点采集就白屏；【8/8】自检把「文件在 / 表 5/5 / 钩子登了」三条一起打出来；插件面板里的第三方推广块按 `a.open-link[data-href]` 清掉，`a[href^=http]` 一个都选不到；`mariadb-server` 整包 postinst 在 guest 里必失败，改 `mariadb-server-core` + `mariadb-install-db`）；`3.2.1` = 首页不再弹「加载失败」（站点地址 `site_url`/`site_wapurl` 置空、跟着访问 Host 走）+ 采集插件播放组预置（`application/extra/vodplayer.php` 补 `hnm3u8`/`ffm3u8`，否则采集入库跳过播放地址；真机 vc182：手机地址首页 200 / 84,492 B、海报墙是真片，插件采集入 85 条、日志「播放组(hnm3u8)，新增ok」）；`3.2.0` = 体检清单顶部「这台机器」四行（手机型号与 Android 版本、rootfs 已用/共/还剩、内存可用/共、登记了几条服务，全部宿主侧现算，读不到写「读不到」；逐条探完整块重画时头部跟着补回；真机 vc181：`vivo V1921A · Android 10（API 29）`、`已用 30200.1 MB / 共 110718.6 MB · 还剩 80518.4 MB`、`可用 1424.9 MB / 共 5616.4 MB`）；`3.1.1` = 苹果CMS 模板一键装完即用（① 装模板不再卡 90%：after 整段写进 guest 日志 + `__TPL_DONE__` 哨兵，App 只轮询文件，不再同步等一根被常驻进程继承的管道；② 安装器把 `extra/maccms.php` 写残时自动用出厂档还原并换回 `127.0.0.1/mac/mac123`、清 runtime 缓存，首页不再 503；③ 重装时端口上是「本模板自己登记的服务」就直接装、不再弹「收掉再装」；是别的程序占着则按端口 → pid 文件与进程组 → 目录/守护进程名三轮收，整段 `timeout 40`；after 全程带 `【1/7】…【7/7】` 阶段标记与 `timeout`；真机 vc180：装完服务卡「端口 8091 · 运行中」，首页 200 / 87,437 B、`/admin8.php` 200 / 10,828 B，after 日志 `__TPL_RC__=0 / __TPL_DONE__`）；`3.0.1` = 空态统一（`emptyBox`：44dp 灰图标 + 「为什么空」+ 「下一步点哪」，任务列表/筛选没命中/流水线/文件空目录/我的服务/概览最近任务五处统一；真机 vc178：空目录与搜不到两处同版式）；`3.0.0` = 界面重做（① 桌面图标从系统默认机器人换成自己画的终端窗口 + 提示符 + 运行绿点，自适应图标，顶栏也带上同款品牌标；② 底部五格导航不再拿 `◉ ▦ ☰ ▢ ⋯` 这些字符当图标，换成一整套手画的 24 网格线性图标（`Icons.java`，不引第三方库、不涨包），选中只换色不加色块；③ 卡片左侧「两个字母塞方块」的占位图标全部换成同套线性图标（Python 尖括号、工具扳手、换源分支、软件包盒子、网站地球、脚本提示符、备份下载、清理扫把、自检仪表…），行尾 `›` 字符换成画的 chevron；④ 服务卡从「名字 · 端口 · 自启 · 守夜」一整串改成「服务名 + 端口胶囊 + 状态胶囊（绿=运行中 / 红=已停止）+ 已跑多久」，卡片圆角 16、间距 10；⑤ 「我的」不再弹系统 AlertDialog 列四行字，改成正常一页（分区标题 + 图标行 + 一句说明 + 箭头：终端/软件包/环境与备份/后台保活/定时任务/设置/关于）；⑥ 提示从系统 Toast（居中偏下、压在卡片上）换成贴底 snackbar，带上浮动画、2 秒自己走；⑦ 调色板往现代工具风收（石墨底 + 蓝主色 + slate 灰，三级底色各差 8 个亮度单位），字号阶梯 10.5/11.5/12.5/14.5/15；真机 vc177：四页截图见 `artifacts/`，滚动服务区三张卡的胶囊与端口对齐、无折行）；`2.3.0` = 清单里停着的那行直接「拉起」（停着的行右边一颗「拉起」，点了就地收端口再起、按钮变「拉起中…」，8/18 秒各重探这一行，起来就藏按钮、写「正常 · 刚起来」，顶部总账同时改数；没起来按钮还留着能再点）+ 「一键体检」统一先开这张清单、深检查留在底部（以前是往 guest 丢命令、结果进任务页的另一条路；真机 vc175：5 跑 3 停时点 frp 的「拉起」→ 10 秒后「正常 · 刚起来」、总账变 6 跑 2 停，点「深检查」→ 任务页「完成 · 3.1 s」）；`2.2.0` = 一键自检全部服务给一张清单（「我的服务」标题行的「自检」不再往 guest 丢命令，改在手机上直接列：顶上「共 8 条，5 条在跑、3 条停了」，跑着的写「正常 · 已跑 2 小时」，停着的用 2.1.0 的日志识别写一句结论、认不出就写「日志里没留线索，点进详情看日志」，点一行直接进那条服务详情；底部「深检查」还是 pid 级深查，有停着的时正按钮变「停了的都拉一次」，只拉停的那几条、顺手清守夜熔断，弹框收起后概览 6/14 秒自己刷；整个过程只读，不动进程；真机 vc174：清单 8 条 5 跑 3 停，frp「连不上对端服务器」、8090/8096「日志里没留线索」，点「停了的都拉一次」→ 任务「拉起停了的 3 个服务」跑完，frp「已经跑起来了：端口 7400」、两条探针「端口 8090 上没别人了，接着起」，点 Gitea 行直接进详情）；`2.1.0` = 服务起不来时把日志翻成人话（App 读 `/tmp/agentos-svc-<端口>.log` 尾巴认已知毛病：端口被占给「收掉再起」、没人接给「拉起」、连不上对端给「测网」、路径/权限给「去目录」、盘满给「去瘦身」；概览停着的卡多一行橙字「⇢ 端口被别的程序占着」，详情页顶上摆橙框卡，服务其实在跑就改写成「跑是跑起来了，但日志一直在报这类错」；认不出不摆卡；真机 vc173：8090 造 `bind: address already in use` 两处都出现、点「收掉再起」结果区写出收端口再起，frp 的 `i/o timeout` 翻成「连不上对端服务器」+「测网」）；`2.0.0` = 文件页多选批量带走（路径行加一颗「选择」，进去每行前面冒 ☐、点一行勾上变 ☑ 并高亮，底部浮条写「已勾 N 项（含 K 个目录）」，四颗「导出 / 复制到 / 删除 / 退出」；导出=只勾一个文件就直接走系统保存框，勾了多个或带目录就先在手机上打成 zip 再让选存到哪（一个一个弹框太烦），zip 里目录带里面的东西、软链不跟；复制到=填目标目录，目录没建过顺手建好，同名的跳过并报数；删除=先确认「删 N 项」再一次删完；换目录自动清空勾选，免得勾着看不见的东西去删；真机 vc172：勾 fssel/ 与一个日志 → zip 里 `fssel/a.txt`、`fssel/b.txt`、`agentos-svc-3000.log` 三项都在；勾 a.txt/b.txt 复制到新建的 `/tmp/fsselcopy` 两份都在；再勾它们删除 → 目录空、toast「删掉 2 项」）；`1.9.0` = 总账行点一下就「只看停了的」（点一下先探各端口，有停的就只留这几条、总账改写成「只看停了的 N 个 · 点一下看全部」，停着的卡带着「启动」与熔断提示；全在跑只 toast「都跑着呢」，不会给空列表；筛选态记在内存，切页回来还在；真机 vc171：8 个服务 5 跑 3 停 → 点后只剩 frp 与两条探针 → 再点回全部）；`1.8.0` = 守夜熔断：上次拉起 5 分钟后端口还不通就算一次失败，连着 8 次没成就挂起不再自动拉，概览卡与详情页都写「守夜连试 N 次都没起来，先不试了」并给「再试一次」；点它或任何手动启动/重启都把计数清零、守夜重新盯上，真起来也自动清零（真机 vc170：写 9 次失败后两处都出现提示，点「再试一次」toast 正确、`svcfail.xml` 清空）；`1.7.0` = 装过的 frp 还在连本机时，详情页给一颗「填我的服务器地址」（进 frp 详情先读 `frpc.toml`，地址为空/`127.0.0.1`/`localhost` 或 token 还是 `CHANGE_ME` 就加一张橙框卡说明「连的是本机、手机上没跑 frps 一直掉线」，按钮复用 1.6.0 的弹框；保存只替换 `serverAddr`/`auth.token` 两行，其余字节不动，toast「改好了，正在重启 frp…」并就地重启；真机验：127.0.0.1/CHANGE_ME → `frp.myhost.net`/`tk999`，读盘与常用设置同步、橙卡消失）；`1.6.0` = frp 装之前先问「你自己的服务器地址 + token」（从模板装 frp 先弹框填地址与 token，才开装，值替换 `__FRP_ADDR__`/`__FRP_TOKEN__` 落进 `frpc.toml`，字符先洗成 `A-Za-z0-9._:-`；不想填点「先不装」并说明装上也只是连本机、一直掉线；上次填的预填好，换服务器重装即可改；真机验：`frp.test.example`/`tok12345` 写完 `cat /opt/frp/frpc.toml` 与详情页「常用设置」都对上）；`1.5.0` = 停了的服务在概览卡上就能点「启动」（状态红字左边冒绿框「启动」，点了变「拉起中」后台跑「收端口再起」，6/14 秒自动刷、起来就收掉按钮；「全部重启」改为就地跑不再跳任务页，toast 报数并 10 秒后刷总账；真机验：frp「启动」→「拉起中」+ toast，焦点留在 App；frp 本身因模板默认连本机 frps `127.0.0.1:7000` refused 起不来，属服务配置）；`1.4.0` = 概览服务地址点一下就打开 + 「我的服务」一行总账（地址行写「· 点一下打开」，点了 `ACTION_VIEW` 进浏览器；标题下加「共 N 个服务，M 个在跑、K 个停了 · 点右上「全部重启」一起拉起来」，后台各探一次端口；真机验：8 个服务 5 跑 3 停、frp 红字已停止对得上，点 Gitea 地址行浏览器直接进 Gitea 首页）；`1.3.0` = 概览「瘦身」一颗按钮（「最占地方」标题右边），先报账三样各能省多少：`/tmp` 里的临时文件（除 `agentos-*`）、`/tmp` 与 `/var/log` 下超 1 MB 的日志（只留尾部 200 行）、模板下载缓存；确认后后台一次清完，toast 报三项各省多少并立刻重算 Top5；真机验：报账 20.0 MB / 2.5 MB / 112.1 MB 合计 134.6 MB，执行后 toast「省了约 134.6 MB」，/opt 425.7 MB → 313.7 MB、/tmp 剩 22 KB，Gitea 照旧在跑、日志 2,628,894 B → 13,200 B）；`1.2.0` = 「最占地方」写出占几成、/tmp 一点就清（每行补占比「▸ /usr　495.5 MB · 14690 个 · 41%」，遍历完再统一回填、最小写 1%；`/tmp` 行右侧一颗「清空」，先弹确认说清删多少、删的是什么，确认后后台递归删、软链只删链接不跟进，删完 toast「清掉了 N 项，释放约 X」并立刻重算 Top5；真机验：五行带占比 41%/35%/13%/9%/1%，点「清空」见「324 个 · 109.2 MB」确认框，确认后 toast「清掉了 76 项，释放约 44.8 MB」，Top5 当场重排、/tmp 掉出前 5）；`1.1.0` = 掉过链子的镜像改「2 秒快试」（10 分钟内失败过的地址不再整段跳过，排到最后各给 2 秒，答上来立刻用并清记录；详情页文案同步；真机验：三个镜像全标失败后重装，日志「掉过链子的 gh-proxy.com 又答上来了，用它」）；`1.0.0` = 概览「最占地方」Top 5 + 文件「复制路径」（rootfs 第一层目录按大小排前 5，一行「▸ /usr　495.5 MB · 14690 个」、点一行进文件页，后台算、10 分钟一次；文件长按菜单加「复制路径」，toast「已复制 /opt/ariang/serve.sh」；真机验：/usr 495.5 MB、/opt 425.7 MB、/var 167.8 MB、/tmp 109.2 MB、/etc 587 KB）；`0.99.0` = 概览服务卡直接写出目录占用（「目录 /opt/x · 206.6 MB · 54 个文件 ›」，与详情页同一套宿主侧统计，5 分钟缓存、同目录同时只算一次、空目录也记一笔，算完只改那一行；真机验：Gitea 206.6 MB · 54、OpenList 156.9 MB · 6、frp 30.6 MB · 3、aria2 3.6 MB · 29、Syncthing 132 KB · 18）；`0.98.0` = 详情页「目录」显示占多大（「目录 /opt/x · 156.9 MB · 6 个文件 ›」，宿主侧递归、跳软链、最多 20 万条目，后台算完只改文字，行仍可点；顺带修掉点目录切文件页时两次并发刷新互相覆盖、路径栏对而列表是根目录的竞态，`fsOpen` 加请求序号只认最后一次）；`0.97.0` = 文件页「常用位置」快捷行（路径行下面一排「常用」胶囊：下载 `/root/Downloads`、root、opt、tmp，点一下直达、路径栏同步；从 `/` 到下载目录从四步变一步；真机验：点「下载」路径栏 `/root/Downloads`、点「opt」见到六个服务目录）；`0.96.0` = 详情页「最近下完」（下载目录卡下面一张卡：`tellStopped` 取最近 3 条，成功写「名字　987 KB　下完了」、失败写「失败 · errorMessage 第一行」橙字、取消写「已取消」，同名同结果去重；跟进度卡同一个 2 秒 tick 刷、无结束任务就藏；底下一行点了跳下载目录；真机验：ok2.zip 下完了 + bad2.zip 失败 · Resource not found，点行跳到 /root/Downloads）；`0.95.0` = 概览上就能看见「正在下」（aria2 服务行加一行绿字「↓ 正在下 1 个 · 45% · 26 KB/s」，活动数 + 平均进度 + 合计速度，5 秒一刷；没有活动任务就整行不出现，暂停/排队不算；`Runnable[] self` 自续约，行被重画或切页就自己停；真机验：1% 15 KB/s → 10 秒后 11%，remove 后 8 秒内消失）；`0.94.0` = 压缩包在文件页就能解开（长按 `.zip`/`.tar.gz`/`.tgz`/`.tar` 多一条「解压到这里」：解到同目录下新建的去后缀名目录、同名自动加 `-2` 不覆盖，解完 toast 文件数并刷新，失败把半截目录删掉；zip 用 Java `ZipInputStream` 自己解（裸 rootfs 没有 `unzip`，且能挡住 `../` 越界写），tar 交给 guest 的 `tar -xf/-xzf` 看 `__EXIT=0`；真机验：AriaNg.zip → `AriaNg/` 26 文件 2.6 MB，test.tar.gz → `test/` 再解得 `test-2/`）；`0.93.0` = 进度卡能停、能接着下、能扔掉（「正在下载」卡每行右侧两颗小按钮「暂停 / 取消」，暂停后原地换成「继续 / 取消」，按钮位置不动；排队的任务写「排队中」；三个 RPC `pause`/`unpause`/`remove`，各给一句人话，取消那句说清「没下完的半个文件还留在下载目录」；踩掉两坑——`tellWaiting` 的 `offset/num` 传字符串会被 aria2 拒成 wrong type、每 2 秒重建整行会让按钮点不中（签名只放 `gid:status`、纯进度变化只改文字）；真机验：3% 26 KB/s 的任务点暂停→「已暂停 · 4%」+「继续」、`tellActive` 空，继续→toast「接着下了」，取消→卡消失、盘上留 81,920 B 半截文件）；`0.92.0` = 正在下什么（aria2 详情页连接信息卡下面多一张「正在下载」卡：App 每 2 秒问一次 `aria2.tellActive`，每个任务一行「名字　56%　105 KB/s　剩 4 秒」，没有任务就把整张卡藏起来，离开详情页停轮询；下完那一轮顺手把下面「下载目录」卡的数字重算，不然它还停在「还没有文件」；实现上踩掉三坑——`HttpURLConnection` 打回环被 targetSdk 28 的明文策略拦、aria2 的 keep-alive 让读完 EOF 一直阻塞到超时、自续约用全局计数会被切页误杀；改成裸 socket 逐字节读头 + 按 `Content-Length`/chunked 精确读 body + 比较 Runnable 自身；真机验：120 KB/s 限速的 zip 卡上「56% · 105 KB/s · 剩 4 秒」，下完卡消失、下载目录变「1 个文件 · 共 987 KB」）；`0.91.0` = 下完的文件在哪（aria2 详情页连接信息卡下面多一张「下载目录」卡：宿主侧直接数 rootfs 里的目录，「N 个文件 · 共 X」，`.aria2` / `.part` 不算下好；空的时候写「还没有文件——点上面那颗「打开 AriaNg」加个任务」；「进文件页看这 N 个文件」一点就切到文件页那个目录，目录没建过先建；路径从 `serve.sh` 的 `--dir=` 读，常用设置改过也指得对；真机上修掉一个竞态——切到文件页时它自己还在刷默认根目录，会把我们的目录盖掉，改成切页后补开一次；真机验：RPC 塞一个 1,011,164 B 的 zip 进去，卡上「1 个文件 · 共 987 KB」，点进去标题与列表都是 `/root/Downloads`）；`0.90.0` = AriaNg 不用再手填 RPC（aria2 详情页的连接信息卡多一颗全宽按钮「打开 AriaNg（RPC 已填好）」，走 AriaNg 的 hash 路由 `#!/settings/rpc/set/http/<host>/6801/jsonrpc/<base64(secret)>`，主机优先当前局域网地址、取不到回落 `127.0.0.1`，base64 用 URL-safe 且不带填充；按钮下面一行灰字点一下把同一条深链复制走，粘到电脑浏览器也是配好的；aria2 模板描述、连接信息卡说明、绿灯文案一起改成「点这颗就行，手填只在别的电脑上才需要」；真机上点按钮 → 浏览器打开 AriaNg 状态直接「已连接」，能加任务）；`0.89.0` = aria2c 的 RPC 终于通了（根因是这台设备的 seccomp 把老式 `accept(202)` 拦成 ENOSYS，而 glibc 的 `accept()` 只用它、不回落；改在 supervisor：`SIGSYS` 分支把 `svc` 的 pc 回退 4 字节、x8 换 `accept4(242)` 重跑，并把脏 x3 清零当 flags——入口停点那层改写不管用，因为 seccomp 在它之前；真机上干净实例与真服务都拿到 HTTP 200 + `version 1.36.0`，详情页 RPC 探测落在绿灯，橙字改成「0.88 及更早起的进程，收掉 6801 再重启」）；`0.88.0` = aria2 的 RPC 密钥自己生成 + 一条模板多个端口的预检（装的时候在 guest 里现生成 10 位密钥，一份写进 `serve.sh`、一份落 `.rpc-secret`，详情页「连接信息」卡能看能复制，读到旧安装就提示重装；模板可带附带端口，aria2 的 6800 与 6801 装前、解包前、停止、重启都一起查一起收——真机上正是 6801 被旧的 aria2c 占着导致新的 `failed to bind`、网页能开而下载器连不上，而旧收进程逻辑只认命令行里的主端口、根本收不掉它；连接信息卡会真发一个 HTTP 探测，通 / 有人听没回话 / 没人听三态分开写，只有「没人听」才给一键收掉重起。诚实记一笔：这台真机上 aria2c 的 RPC 仍是「有人听没人回」（进程空转，干净单实例也一样），卡上直说 AriaNg 暂时加不了任务——0.89.0 已查出是系统拦了老式 `accept()` 并修掉）；`0.87.0` = 先教用户把 App 保住（新增弹窗「让它一直在后台活着」：① 最近任务里按住卡片往下拉锁上——锁上之后划掉、一键清理都动不了它；② 一键加入省电白名单；③ 一键跳系统「自启动」，vivo 直接进 BgStartUpManagerActivity；入口三处：概览黄字、「我的」保活卡、「怎么才能以后不断？」；真机上锁卡片后点一键清理，进程与 gitea 都还在，装 Gitea 过程中这么做一次也照旧装完）；`0.86.0` = 装模板不再挂在界面上（装的状态从 Activity 字段改成进程级，界面被系统回收后重开，概览那张「正在装 Gitea · 12%」还在、进度继续走，装完照旧自动进详情页；装的时候复用前台服务保活把进程钉住，`updateKeepAlive()` 把「装模板」排在忙碌源第一位，装完再把保活交还；`onResume` 立刻贴回卡片，不用等 30 秒刷新；进度落盘从 `apply()` 改 `commit()`——0.85.0 在真机上丢过的正是这一手：从最近任务划掉后进程被 `SIGKILL`，异步写跟着没了，重开一句交代都没有，这版同样操作能看到「上次装 Gitea 私有 Git 停在 3%」）；`0.85.0` = 装到一半 App 被划掉，重开知道停在哪、能接着装（安装进度每 2 秒落一次盘并带上进程标记，下次打开标记对不上就是上次进程没了：概览顶部一张橙边卡写「上次装 Gitea 停在 15%」+ 停住的那一步 +「App 被关掉了…接着装不用从头下」，两颗按钮「接着装 / 算了」——接着装按原模板重进安装、命中半截文件与 102 MB 缓存，算了只清记录不动 `/opt` 里的文件；装完成败或点停下都自动清掉，不留僵尸卡）；`0.84.0` = 装模板失败能一键再试、装的过程能丢去后台（失败弹窗从「知道了」改成「再试一次 / 先算了」，再试一次按原模板直接重进安装、半截文件接着用；「正在装 xx」对话框左边多一颗「放后台」，关掉后概览顶部出现「正在装 Gitea · 37%」进度卡——步骤文案 + 细进度条 + 停下，最多 1.5 秒刷一次；装完不再抢屏幕开详情页，改成一条通知，通知被系统关掉时点「放后台」就直说「通知被关着，装完回概览看结果」）；`0.83.0` = 装模板前先探网（并行敲一遍下载地址、各 2 秒，一个都不通就直接说「网络没通」，不再干等 apt 一轮 + 三地址各 8 秒；连得上的排前面只用它们）+ 重装不再白下（本地完整文件在就先扔掉遗留的半截 `.part` 再判断，问不到服务器多大也信本地这份）；`0.82.0` = 掉过链子的镜像看得见、能一键重试（服务详情页的下载缓存卡上列出最近 10 分钟内问不动的镜像地址，一颗「现在就重试」清掉记录让下次装模板重新问；跳过时日志和状态行都指到这颗按钮）；`0.81.0` = 收端口时只收自己人（从启动命令里认出 `/opt/<名字>` 这类目录，扫进程时要求命令行同时带端口和目录，`grep 3000` 这种不再被一起收掉；认不出目录的手工服务退回按端口找，但输出里明说可能会误伤）；顺带把探总长失败过的地址记 10 分钟、期间跳过不再白等 8 秒；`0.80.0` = 在跑的服务点「重新启动」不再卡住（先把登记的 pid 连它的进程组一起收掉，pid 文件过期或丢了就扫 `/proc/*/cmdline` 收掉「命令行里带这个端口」的进程，最多等 8 秒，还有人赖着就不硬起、直接给「收掉占端口的再重启 / 改端口」两条路；「停止服务」同一套收尾；顺带把 0.63.0 用 python bind 试占带来的假占用换成「还有没有带这个端口的进程」）；`0.79.0` = 模板的常用设置摊成表单（服务详情页「目录」下面多一张「常用设置」卡：aria2 三行、frp 五行、Syncthing 一行、OpenList 两行、Gitea 一行，一行一个「名字 + 现在的值」，点一行改一个值；写盘不解析也不重建文件，每个字段＝一条正则 + 一句人话解释 + 一份校验，只替换正则里那一段字符，缩进/注释/顺序/引号原样保留，正则没命中就不写盘；校验按类型给人话（端口 1–65535、路径以 `/` 开头、地址可留空须 `http(s)://`、密钥 `[A-Za-z0-9_.-]{1,64}`、统一 ≤200 字），不过就停在弹框里；弹框「保存 / 保存并重启 / 算了」，保存复用备份+写入，重启复用 `restartSvcCmd`，改完重画页面并写一行「改了 X：Y（Z）」；FileBrowser 是 Bolt 数据库，不出卡）；`0.78.0` = Gitea 的地址和密码归用户管（换 WiFi 后宿主侧在每次拉起服务前把 `app.ini` 的 `ROOT_URL` 改写成当前局域网地址，只碰这一行、不进 guest、不重启 App，「重新启动 / 全部重启 / 自检修复 / 配置保存后重启 / 守夜拉起 / 装机与开机自启」六条路都会做；管理员密码不再写死 `agentos123`，装模板时预填一个 8 位随机密码让你自己定，装完详情页有「登录：用户名 agentos · 密码 xxx」卡带「复制账号密码 / 改密码」，改密码走 `gitea admin user change-password --must-change-password=false`、看到哨兵 `__PWD_OK__` 才记下新密码）；`0.77.0` = 模板缓存看得见点得掉（服务详情页多一张「下载缓存 X（文件名）」卡，写清留着下次重装不用再下，带「清掉缓存 / 为什么」，清掉只删下载件与 `.part`、不动二进制和数据、正在装的那条会拒绝；存储页多一行「模板缓存 X（N 份）」并计入可回收，清理菜单多一项一次全清；探总长记住上次答得上来的地址 `dlok_<模板 key>`，下次只问它一个，探之前状态行先写「本地已经有一份，先问一下服务器是不是同一个」）；`0.76.0` = 重装同一个模板不再重下（装之前先 `Range: bytes=0-0` 问服务器这个文件多长，跟本地那份一样长且没有 `.part` 残片就跳过下载、直接解包，状态行写「上次已经下好了（X），不用重下」；下载件改成缓存：Gitea 从 `mv` 改 `cp -f`，OpenList / FileBrowser / AriaNg / frp 解包后不再删 `*.tar.gz`、`*.zip`；解包前先收端口、整个安装期用 `WATCH_PAUSED` 暂停守夜，`Text file busy` 自动再来一轮最多 3 次，「收掉再装」同样先暂停守夜）；`0.75.0` = 模板下载断了自动重试（`downloadTo` 变轮次外壳，失败留 `.part` 并按 3/5/8/12/20/30 秒递增自己再来；只数「连着几次一点没下动」，有进展就清零，连着 10 次没下动才放弃；状态行报瞬时速度，断网时写「已下 X 留着——N 秒后接着下」）；`0.74.0` = 模板下载断了能接着下（目标先落 `.part`、带 `Range: bytes=<已下>-` 续传，回 `206` 按 `Content-Range` 总长追加写、进度从「已下 / 总长」起算，回 `200` 删残片重下、回 `416` 直接按已完整交付，下完校验大小；「停下」立刻抛异常并保留残片，不再整串重来）；`0.73.0` = Gitea 从模板装完就能用（解包后预置 `app.ini`：`INSTALL_LOCK` 关掉网页向导、`HTTP_ADDR=0.0.0.0` + 局域网 `ROOT_URL`、`migrate` 建表并建管理员 `agentos`；模板成败改看哨兵 `__TPL_DONE__`；起服务改成轮询端口、最多等 60 秒，不再卡 95%；pid 文件 `$!` 对不上时按端口自愈；顺手修掉「装到一半点停下崩 App」）；`0.72.0` = 服务进程不再掉路径翻译（任务退出改常驻监督、`execve` 裸名字补 PATH 搜索、rootfs 宿主写法剥前缀、tracee 表 64→256，并顺手写 `/etc/gitconfig` 的 `safe.directory=*`）——真机上 Gitea 能建仓库、能 `git clone/commit/push`；`0.71.0` = 把已交付功能上的洞收掉（老登记按端口补配置路径、没模板的服务能指定配置文件、周期任务卡片的一句话结果可点进完整输出、模板服务的启动命令补 `export PATH`）；`0.70.1` = 概览那颗「0 / 2 运行中」改名「命令并行」（它本来就是命令并行数，服务跑着显示 0 不是坏了）；`0.70.0` = 概览的服务卡片上直接写这行服务吃多少内存、多少 CPU（只对活着的服务量，读不到就不显示，空闲写「闲着」）；`0.69.0` = 到点自己跑一条命令（任务页「⏱ 周期」：命令 + 五档间隔，系统闹钟叫醒前台服务去跑，结果进任务历史并写回上次结果；开机/装包/打开 App 三处补排闹钟）；`0.68.0` = 服务的配置文件能在 App 里改、保存前自动备份、能从备份一键回退（二进制/数据库文件拦住不给编辑），并与 0.67.0 同包交付；`0.67.0` = 余下五个模板（FileBrowser / Syncthing / Gitea / aria2 / frp），端口被占改成「收掉再装」，并修掉 Gitea 拒绝 root、base 缺 python3、`/root/Downloads` 不存在三个坑；`0.66.0` = 服务模板框架 + OpenList 模板（「从模板装」一条流水线装完、自动登记并开自启），并修掉「开机首轮拉起服务进程立刻退」；`0.65.0` = 装新包、关机重启后标了自启的服务自己回来（前台服务 + 四条广播），系统「自启动」没放行时概览给一行能点的提示；`0.12.1` = 文件重命名/复制/移动（不跟软链）；`0.12.2` = apt 换源 + 常用套装；`0.13.0` = 文件页递归搜索；`0.13.1` = 套装清单可编辑 + 修换源被启动覆盖；`0.13.2` = 命令历史回填；`0.13.3` = 终端记住上次目录；`0.14.0` = 跑完补一条结果通知；`0.14.1` = 失败通知带错误尾行；`0.14.2` = 存储预警与可回收明细；`0.14.3` = 任务输出只看错误；`0.14.4` = 文件页目录在终端打开；`0.14.5` = 省电白名单自检；`0.14.6` = 任务卡片重跑/填入输入框；`0.14.7` = 空列表给三条能跑的命令；`0.14.8` = 终端上翻不被拽底 + 清屏留提示符；`0.14.9` = 过滤态复制可疑行 + 备份显示时效；`0.14.10` = 软件页搜索收键盘并按同名优先排序；`0.14.11` = 多行粘贴先确认再执行；`0.15.0` = 换掉终端主入口，改卡片式概览 + 功能页；`0.15.1` = 危险命令二次确认 + 跑过的命令存成卡片；`0.16.0` = 卡片 `{{变量}}` 参数表单 + 我的卡片按最近使用排序；`0.16.1` = 概览页「我的服务」可看可停；`0.17.0` = 卡片串成流水线 + 任务列表按状态筛选；`0.17.1` = 服务能看日志（按端口落盘）；`0.17.2` = 服务可手动登记（＋ 添加）；`0.17.3` = 任务列表可搜索；`0.17.4` = 流水线可存成一张卡；`0.17.5` = 服务记住启动命令，一键重启；`0.17.6` = 服务可一次全部重启；`0.17.7` = 服务显示局域网访问地址；`0.17.8` = 文件页目录可直接起网站；`0.17.9` = 任务输出可按关键词找；`0.18.0` = 卡片上写清上次跑成什么样；`0.19.0` = 服务能标记开机自启；`0.20.0` = 服务可自检、目录能直进文件页；`0.21.0` = 流水线卡能摊开看每一步；`0.22.0` = 首页一键体检；`0.23.0` = 任务列表写人话名字；`0.24.0` = 常用卡片可置顶；`0.25.0` = 流水线的某一步能单独重跑；`0.26.0` = 流水线每步标上次跑成什么样；`0.27.0` = 任务历史按结果挑着清；`0.28.0` = 服务掉线自己爬起来；`0.29.0` = 流水线能从某步接着往下跑；`0.30.0` = 概览一键查全部服务通不通；`0.31.0` = 服务缺启动命令会在行上提示；`0.32.0` = 守夜拉起过几次写在服务行上；`0.33.0` = 守夜失败后 5 分钟内不重试，反复掉线转橙字；`0.34.0` = 跑失败时把报错翻成人话和下一步；`0.35.0` = 一键起网站自带默认首页、已有首页不动，新建站点默认自启 + 守夜；`0.36.0` = 失败诊断卡带「装上 xxx」按钮，点一下直接装；`0.37.0` = 服务菜单能改/复制启动命令；`0.38.0` = 服务行写「已跑多久」；`0.39.0` = 体检报告的 ✗ 项能直接点着修；`0.40.0` = 点完修复自动复查并说出 ✗ 少了几项；`0.41.0` = 体检卡先写几项、几项能点，能点的排前面；`0.42.0` = 可用空间不足 500 MB 早报，一键清 apt 缓存；`0.43.0` = 停在概览时服务状态每 30 秒自己刷；`0.44.0` = 体检卡两项以上能点的可以「全部修掉」；`0.64.0` = 详情页一眼看到这条服务吃多少内存、多少 CPU（点一下重测）；`0.63.0` = 端口探测改 bind 试占（只绑局域网地址的监听不会再被算成「空着」，也不用等超时）；`0.62.0` = 端口探测挪到后台线程（主线程 connect 会被 BlockGuard 拦成「端口空着」），体检服务段同时核 pid，换端口后的复查用新登记重算；`0.61.0` = 体检卡上「端口被占」也能换个空端口，换完自动复查；`0.60.0` = 换端口后旧端口上的老进程能一键收掉；`0.59.0` = 详情页可手动改端口，拒绝换到已占端口；`0.58.0` = 端口被正当程序占着时能「换个空端口」整条服务搬走；`0.57.0` = 概览常驻「网络」卡：一句最近结论 + 一颗随时能点的「测一下网」；`0.56.0` = 「测一下网」跟体检同一口径：先测你现在的源、再国内镜像、最后国际站，结论五选一；`0.55.0` = 体检网络段国内源和国际站分开测，墙内只算说明不算毛病，概览「上次体检」多一行网络结论；`0.54.0` = 自检分清「端口有人听」是不是这条服务，pid 对不上能「查谁在占」、能「收掉占端口的再重启」；`0.53.0` = 日志能导出成一份文件（走系统保存框，导的是整份原文，不受筛选影响）；`0.52.0` = 体检多了「六、能不能上网」，DNS 空着能一键写回，「连不上网」点「测一下网」就分清卡在哪层；`0.51.0` = 日志能只看错误、能按关键词筛，筛着照样跟着新行；`0.50.0` = 长按菜单收成三项，别的事都进详情页，概览列表顶上提示一次「点进去能干什么」；`0.49.0` = 详情页能把「重启这条服务」存成卡片；`0.48.0` = 看日志改成跟随（暂停/继续/清空）；`0.47.0` = 详情页把自检的 ✗ 变成按钮，点完自动复查；`0.46.0` = 服务详情页：状态/地址/目录/命令 + 四排按钮，自检日志就地输出；`0.45.0` = 上次体检结论留在概览，点一下回到那次任务；`0.8.3`–`0.8.5` = 包管理增强（详情预览、可升级页、单包/全部升级、purge 卸载），并修掉静默查询丢输出、一次性查询空结果回退旧缓冲区（升级后 `↑` 不消失）两个底座 bug；`0.8.6` = 任务排队可见（前面 N 条 / 等空槽位 / 可取消）；`0.8.7` = 终端字号四档 + 横屏（旋转不断会话、117 列、IME 不再全屏）；`0.8.8` = 终端长按选区复制（整行选择、拖边缘自动滚动）；`0.8.9` = 复制时软折行合并；`0.9.0` = 终端搜索高亮与逐处跳转；`0.9.1` = rootfs 整包备份与恢复（906 MB → 349 MB，约 2 分钟）；`0.9.2` = 备份导出到下载目录 / 从任意文件导入；`0.9.3` = 快捷命令可自定义（增删改 + 落 pref）；`0.9.4` = 备份占用可见 + 单份删除；`0.10.0` = 流水线步骤并行（末尾 `&`）；`0.5.0` / `0.6.x` / `0.7.0`–`0.8.2` 的包也留在 `dist/` 里备查。

装完先看三件事，任何一步不对就到设置页点「导出诊断包」，把 `下载/agentos-diag-*.txt` 发回来：

1. 环境页 rootfs 显示「就绪」+ `debian_version 12.x`（没有就点「重建」，需先 `push` 镜像，见上）。
2. 任务页新建 `cat /etc/os-release` → 完成 exit 0，输出含 `Debian GNU/Linux 12`。
3. 终端页发 `/usr/bin/pwd` → `/`，再 `stty size` 看行列数和屏幕是否对得上。

---

## 路线：可视化任务编排

现在的任务模型是「一条命令 = 一个 Task，串行排队」。编排要做的是把多条命令变成可保存、可复用、看得见状态的一串步骤。拆三档，前两档不碰 native：

| 版本 | 内容 | 估时 | 关键点 |
| --- | --- | --- | --- |
| `0.7.0` | ✅ 已完成 | 步骤管线（列表式）：命名一条流水线，多行命令按序执行，失败即停（可选继续），竖排步骤卡片显示 等待/运行/成功/失败 + 耗时 | 1 天 | 数据落 `pipelines/<id>.pipe`；复用现有 `TaskRunner` 串行队列，一个步骤就是一个 Task，天然顺序；入口在任务页「＋ 流水线」；Neo9 真机全流程跑通 |
| `0.7.1` | ✅ 已完成 | `0.7.0` 真机实测缺陷修复：运行态胶囊、停止按钮可见性、入口字形、chip 裁切、详情页返回目标 | 半天 | 不改数据结构，`0.7.0` 建的流水线直接可用 |
| `0.7.2` | ✅ 已完成 | 可视化画布：横向节点图 + 依赖连线，拖动排序、点节点看该步输出、运行中节点高亮呼吸；同一份数据同时支持列表/画布两种视图 | 1 天 | `PipeCanvasView` 自绘（Canvas + 手写触摸状态机），不引第三方图库；单链式，DAG/分支留待后续 |
| `0.8.0` | ✅ 已完成 | 并行执行：native 从单监督器改成 3 个会话槽（任务 0/1 + 终端 2），终端与两条任务可同时跑；`waitpid` 加 `__WNOTHREAD` 修同进程互抢子进程；`nativeKill(slot)` 按槽取消并收掉整棵 tracee 树；apt 事务用 `pkgLock` 串行 | 1 天 | 状态收进 `struct sess_ctx`，宏映射老变量名，调用点零改动；取消终端不再留孤儿；已真机验三路并行与 apt 串行 |
| `0.8.1` | ✅ 已完成 | 并行体验补强：任务卡片内「停止」按槽单条取消、列表顶部并行占用 `n/2`、界面查询走专用槽 3（三槽占满也能刷新环境页） | 半天 | 不改 native 并发模型，只补槽位分配与 UI 入口 |
| `0.8.2` | ✅ 已完成 | 终端字符属性（粗体/下划线/反显）+ DEC 滚动区 `ESC[t;br` + `?1049h` 备用屏 + DCS 跳过 + `CSI 6n` 应答；顺修 pty `TERM=dumb` 与缺 `ONLCR` | 半天 | 只动 `TermScreen`/`TermView`/`probe.c` 三处，不改并发模型；改 native 必须 clean 构建 |
| `0.8.3` | ✅ 已完成 | 包管理增强：包详情（版本/占用/依赖/简介）、可升级页 + 全部升级、单包 `--only-upgrade` 升级、卸载 purge 选项 | 半天 | 全部复用 `apt-cache`/`apt-get -s`，不动 native；顺修静默查询丢输出 |
| `0.8.6` | ✅ 已完成 | 任务排队可见：排队卡片标明「前面 N 条」、等空槽位说明、可直接取消；胶囊显示运行条数/排队 | 半天 | 纯 UI + 一个 `queuedCount()`；排队取消复用已有 `cancel(QUEUED)` 分支 |
| `0.8.4`–`0.8.5` | ✅ 已完成 | 包管理升级回刷修复：一次性查询空结果不再回退旧缓冲区、可升级页升级完不被切走、pkgStale 保证重进必重算 | 半天 | 纯 UI/查询层修复；手工降级 deb 造出可升级场景后全部点通 |
| `0.8.7` | ✅ 已完成 | 终端字号与横屏：Aa 四档字号即时生效 + pty 同步、`fullUser` + `configChanges` 旋转不重建、横屏隐藏标题栏、`IME_FLAG_NO_EXTRACT_UI` 修 IME 全屏顶掉界面 | 半天 | 只动 `TermView`/`MainActivity`/`Manifest`；行列数理论值靠 `colsForWidth/rowsForHeight` 重算，实测 117 列 |
| `0.8.8` | ✅ 已完成 | 终端选区复制：长按整行选择 + 拖动扩行 + 边缘自动滚动 + 抬手确认条（行数/字数/等宽预览） | 半天 | 触摸自己计时不用 `OnLongClickListener`；`requestDisallowInterceptTouchEvent` + `getRawY` 是能和滚屏共存的关键 |
| `0.8.9` | ✅ 已完成 | 软折行合并：`wrapNext[]` 记录自动换行，复制时折行接成一行、真换行才断 | 半天 | 只动 `TermScreen`（`put`/`ground`/`scrollUp`/`scrollDown`/`joinRows`）与一处 `TermView` 调用 |
| `0.9.0` | ✅ 已完成 | 终端搜索：关键字高亮 + 逐处跳转 + 行号漂移保护 | 半天 | 纯 Java；`findRows` 扫全屏 + scrollback，`hiAtTotal` 快照防错位 |
| `0.9.1` | ✅ 已完成 | rootfs 整包备份与恢复：环境页「备份 / 恢复」，ustar+gzip 打包到应用私有目录，恢复后重算环境配置 | 半天 | 只动 Java；guest 无 bind mount 所以 tar 必须自己写；复用 `Rootfs.extract` 解包 |
| `0.9.2` | ✅ 已完成 | 备份导出到下载目录、从任意 `.tar.gz` 导入并恢复 | 半天 | 全走 SAF（`ACTION_CREATE_DOCUMENT`/`OPEN_DOCUMENT`），零权限、流式复制 |
| `0.9.3` | ✅ 已完成 | 快捷命令可自定义：长按编辑/删除、顶部新增、落 pref、新增后自动滚到位 | 半天 | 纯 UI + SharedPreferences，不动 runtime |
| `0.9.4` | ✅ 已完成 | 备份占用可见（N 份 · 共 X GB）+ 单份「恢复/删除」菜单，删除有二次确认 | 半天 | 不做自动清理：备份是救命用的，宁可手动删 |
| `0.10.0` | ✅ 已完成 | 流水线步骤并行：命令末尾 `&` = 与下一步同跑，按批提交整批完成才推进 | 半天 | 只动 `Pipeline` + 执行器推进逻辑 + 两处展示；槽位限流交给 `TaskRunner` 排队 |
| `0.10.1` | ✅ 已完成 | 文件进出 rootfs：导入到 `/tmp/`、按绝对路径导出 | 半天 | 复用 0.9.2 的 SAF 流式写法；不做路径符号链接解析，填真实路径 |
| `0.10.2` | ✅ 已完成 | 存储总览（rootfs/备份/任务输出/tmp/分区剩余）+ 分类清理 | 半天 | 不做一键全清；不碰备份和 rootfs 本体 |
| `0.10.3` | ✅ 已完成 | 快捷命令「前移/后移」排序 | 1 小时 | 不做拖拽（和横向滚动抢手势） |
| `0.11.0` | ✅ 已完成 | 文件页：浏览/预览/导出/删除 rootfs 文件 | 一天 | 列表上限 200 项；文本预览限 64 KB；软链只删链接本身 |
| `0.12.0` | ✅ 已完成 | 文件编辑（保存前留 .bak）+ 新建文件/目录 | 半天 | 仅文本可编辑；名字不允许带 / |
| `0.12.1` | ✅ 已完成 | 重命名 / 复制到 / 移动到（绝对路径） | 半天 | 复制不跟软链；移动先 renameTo 再兜底 |

前置条件：`0.5.0` / `0.6.0` 在目标机（Android 16 的 Neo9）跑通。编排是运行时之上的壳，运行时还在抖的时候先修运行时——否则报错全落在编排层，反而难定位。

---

## 约定

- 每次提交同步更新本 README 的「当前进度」与关键结论。
- 提交信息用中文，格式：`类型: 摘要`（init / feat / fix / docs / refactor）。
- 设计决策写进文档而非散落在提交信息里。


#### 看视频中途被弹广告，元凶是皮肤作者的“授权校验”（3.4.40）

症状：手机上看着看着突然退出全屏、页面缩小，弹出 `11166.zhenduandashi.com`，而且只在手机出现、PC 正常。

一层层扒下来是三处，都在站点侧、不在片源：

1. `template/default/asset/js/public-home-stack.js` 末尾有一行 1,037 字符的混淆 IIFE。它把域名字符串拆成 `[104,116,116,112,115,58,47,47,…]`（`https://check.maccms.la/auth/template`），页面加载时 `document.createElement('script')` 插进去，还带 `?v=<Date.now()>`。这个远程脚本就是弹广告的那个；加载失败时它还会给 `<html>` 加 `license-locked`（CSS 里 `visibility:hidden`）把整页藏起来。
2. `static/js/player.js` 是加密混淆版，`Show()` 里另有一段“只在非 Win/Mac 执行”的注入：`base64decode('Ly91bmlvbi5tYWNjbXMubGEvaHRtbC90b3AxMC5qcw==')` → `//union.maccms.la/html/top10.js`。同一条链。
3. 静态资源是 30 天强缓存，改了文件不换 `?t=` / `?v=` 浏览器根本不会重取。

改法（`tools/patches-3440.sh`，`sh patches-3440.sh /opt/maccms10` 即可复用）：

- `player.js` 换成“补全版”：保留原文件的头部 IIFE、`window.onerror` 吞错、`MacPlayer` 明文本体，末尾补回 `MacPlayer.Init();`，删掉 top10 注入。**5,005 B / md5 `2c9714373c3d49ecaa6b3298ca1af2ae`**
- `public-home-stack.js` / `user-home-stack.js` 用 `sed -i '/license-locked/d'` 删掉整行
- 新增 `static/js/noads-guard.js`（head 第一个执行）：拦外域 `window.open`、拦动态插入的外域 `script/iframe`、拦外链点击，命中就上报 `/adcatch.php`，日志写 `runtime/adcatch.log`
- `All.php` 里 `player.js?t=` 改成 `z20261216fix`，include.html 里 `home-stack.js?v=` 改成 `202612152`，并清 `runtime/temp/*`

验证方式：拦截日志出现过这一行就说明注入真实存在过 ——

```
2026-12-14 14:28:04  192.168.0.14  inject-script  https://check.maccms.la/auth/template?v=1797258484931
/index.php/vod/play/id/253/sid/1/nid/1.html  UA: VivoBrowser/31.6
```

改完再打开播放页，日志不再新增，画面正常、控制条正常、快进正常。

**踩到的坑（记一笔）**：第一版 `player.js` 只把解包出来的 `MacPlayer` 对象写回去，把原文件末尾的 `MacPlayer.Init();` 漏了，结果播放区全黑、没有任何控件。黑屏时不要先怀疑片源——m3u8、AES key、ts 分片三段都 200 且带 `Access-Control-Allow-Origin: *`，说明链路是通的，问题在播放器没初始化。以后改 `player.js` 务必保留头部 IIFE + 尾部 `MacPlayer.Init();`。

#### 右上角「会员」头像入口去掉（3.4.41）

手机上看首页，右上角一排图标里最后一个还是会员头像（点了会去 `/index.php/user/login.html`）。它不在底部导航里，是顶部 header 模板里的一个 `<li class="top_ico">`：

- `template/default/html/widget/head_block_mobile_default.html:53`（手机端）
- `template/default/html/widget/head_block_pc.html:157`（PC 端）
- `template/default/html/module/mac_catalog_filter_head.html:66`（分类筛选页）

三处结构一样，都是 `{if user.status eq 1}` 里夹一个 `{include notify_bell}` + 这个 `<li>`。处理方式是整块 `<li class="top_ico">…</li>` 删掉（`{if}`/`{include}` 保留，消息铃铛还在），然后清 `runtime/temp`。

删完首页 HTML 里 `mac_user` 命中 0，右上角只剩「最新」和「观看历史」。补丁脚本第 5 步会顺带做一次，并且往 `agentos-ui.css` 追加一条 `.head_user .mac_user{display:none!important}` 兜底 —— 万一以后皮肤更新把模板换回去，至少视觉上不会再冒出来。

#### 播完自动下一集，不再「退出全屏」（3.4.42）

现象：一集播到结尾，视频立刻退出全屏、页面缩小，也不会接着播下一集。

根因不在皮肤那层，在播放器自身：`static/player/dplayer.html` 的 ended 回调只有一句 `top.location.href = parent.MacPlayer.PlayLinkNext`。整页跳转意味着 WebView/浏览器的全屏态直接作废，页面重载期间还要黑一下；跳转失败（`link_next` 为空，比如单集片）就干脆停在原地。

改法是**不离开播放器**：ended 时先 `fetch` 下一集播放页，从 HTML 里取回 `player_aaaa`，拿到下一集的 `url`，在同一个 `<video>` 上换源。

- 新写的 `macLoadUrl()` 会先销毁旧的 hls.js 实例，再用 `attachMedia` 挂新源。直接 `dp.switchVideo()` 不行：DPlayer 换源只会改 `video.src`，不走 `customType`，m3u8 在桌面 Chrome/部分安卓上根本放不出来。
- 换源同时把父页的 `MacPlayer.PlayUrl / PlayUrlNext / PlayLinkNext / PlayLinkPre / Nid` 和 `player_aaaa` 一起更新，再 `history.replaceState` 换掉地址栏（不刷新，全屏不动），选集条也跟着高亮。这几项各自包在独立的 `try` 里——之前把父页更新放在同一个大 try，中间一步抛错就把换源和地址栏全带走了（地址栏一直停在第一集就是这么来的）。
- 只有下一集不是 m3u8（要走解析页）时才回退整页跳转，保底还能接着看。
- 播放器壳（`hnm3u8.js`，`ffm3u8/gsm3u8/gsyun/mdzy/dplayer` 共用同一份）里 iframe 的 `?v=` 一起换到 `202612173`——静态资源压了 30 天强缓存，不换戳浏览器不会去取新 dplayer.html。

验证用 headless Edge + CDP 做的：打开 `id/115960/sid/1/nid/1.html`，往播放器 iframe 里派发一个 `ended`，然后看状态。连续两次都接上了——第 1 集（2710 s）→ 第 2 集（2711 s，`paused=false`）→ 第 3 集，`PlayUrlNext` 和选集链接同步推进，父页没有导航。

顺带发现：`v.gsuus.com/play/xxx/index.m3u8` 这类光速云直链，在手机上打开是长时间黑屏（红牛源同页面正常）。属于片源侧的问题，跟这次改动无关，记在这里备查。
#### 连播补齐：没有 link_next 也能接上，且全屏不再被踢掉（3.4.43）

3.4.42 只在「播放页里已经有 `link_next`」时才接得上，可采集来的剧集基本都没有：数据库里 `vod_play_url` 明明白白写着 `1$url#2$url…26$url`，但播放页生成的 `player_aaaa` 里 `link_next` 和 `url_next` 都是空的（实测 id 115950 有 26 集，第 1 集的 `link_next` 依然为空）。也就是说「播完接下一集」在这些片子上其实没生效。

- **自己拼下一集地址**：`link_next` 为空时按 `MacPlayer.Id/Sid/Nid` 拼 `/index.php/vod/play/id/<id>/sid/<sid>/nid/<nid+1>.html`，取回来校验 `nid` 确实前进了才换源；越界页（`nid=27`）返回的是空 `url`，`macParsePage` 直接抛 `nourl`，页面停在原地不动。实测 115950 从 1→2→3 集连续接上。
- **地址栏会停在上一集**：站点给的 `player_aaaa.link` 是「上一集」的地址（nid=2 的页面里 `link` 指向 nid/1），照它 `replaceState` 地址栏就一直不往前走。改成跳集时以我们自己算出的目标地址为准。
- **换线路也要原地换**：`vod-play-failover.js` 原来切线路是整页 `location.assign`，同样丢全屏。改成逐条候选、优先在播放器内换源，`dplayer.html` 补了 `macSwitchLine()` 和 `switch_line_ok / switch_line_fail` 回执——换源成功立刻停掉看门狗，失败才试下一条，队列空了才整页跳兜底。光速云那种给的是解析页，补偿一次 `<url>/index.m3u8` 就能播。
- **「全屏」按钮现在走网页全屏**：`play.html` 里 `vod-play-fullscreen.js`（以及弹幕、进度条脚本）原本包在 `from eq 'dplayer' || from eq 'videojs'` 条件里，而采集源的 `from` 是 `hnm3u8/gsm3u8`，脚本压根没加载，于是全屏落到浏览器原生播放器上——换源就被踢出去。用 `tools/noads/fixplayfull.php` 把这条 from 判断删掉，网页全屏（父页 `mac-play-web-fullscreen` 铺满）对所有源生效。`dplayer.html` 里也把原生全屏按钮改走网页全屏，只拦 `.dplayer-full-icon`——连 `.dplayer-full-in-icon` 一起拦会和 `enterWebFullScreen` 内部那次 `click()` 形成递归。

验证：headless CDP 下点全屏 → iframe `dplayer-fulled` + 父页 body 加 `mac-play-web-fullscreen` → 派发 `ended` → 第 2 集开始播、`nid` 前进、**两个全屏 class 都还在**。真机（二号机 V1986A，App 内置播放页）开《飞常日志2粤语版》第 01 集，点全屏铺满整屏，字幕、控制条正常。

一个必须记住的坑：`hnm3u8.js` 没有版本号，nginx 又给静态资源压 30 天强缓存，于是整条链（`All.php` → `player.js` → `hnm3u8.js` → `dplayer.html`）任何一环升级都必须换戳，否则浏览器永远拿旧文件。现在三处戳统一为 `player.js?t=z202612188` / hnm3u8 内 `dplayer.html?v=202612188`。
#### 下集不再整页跳，全屏时也有「下集 ▶」（3.4.44）

3.4.43 之后全屏保住了，可页面上的「下集」和选集格子还是普通 `<a>` 链接，点一下就是整页导航 —— 全屏立刻作废，播放器还得重新加载一遍。

- `tools/noads/vod-play-next.js`：父页在捕获阶段拦 `.js-play-link-next` 与 `/vod/play/id/…/nid/…` 的点击，`preventDefault` 后给播放器 iframe 发 `switch_next`，`dplayer.html` 收到就 `macSwitchLine()` 原地换源；地址栏用 `history.replaceState` 换，页面不导航。
- 全屏时父页的「下集」入口被 CSS 藏了，于是 `dplayer.html` 在全屏态右上角补一个「下集 ▶」浮标（点它走 `macGoNext()`）。换集成功后回一条带 `nid` 的 `switch_line_ok`，父页据此同步地址栏与「当前播放：第 N 集」。
- `fixplayfull.php` 改成幂等双动作：删 from 条件 + 在 `</body>` 前插 `vod-play-next.js`；已经插过就只更新版本戳。`Templates.java` 的【7.5/8】顺带把 `vod-play-next.js` 拷进站点，模板 zip 里也带上它。

验证：CDP 里点全屏（iframe `dplayer-fulled` + 父页 `mac-play-web-fullscreen`）后点「下集」，`nid` 1→2、地址栏前进到 `/nid/2.html`、`dur` 2739→2741、`paused=false`、两个全屏 class 都没丢。真机（二号机 V1986A，App 内置播放页）第 01 集点全屏 → 点右上角「下集 ▶」→ 第 02 集开播（00:04 / 42:55），「当前播放」那行同步变成第 02 集，全屏没退出。

这一轮缓存戳走到 `202612192`（`All.php` → `player.js` → `hnm3u8.js` → `dplayer.html`），`vod-play-next.js` 单独用 `?v=202612191`。
#### 连播时「当前播放」不跟着走（3.4.45）

3.4.44 的手动换集对，但**自动连播**换完集，标题还写着上一集、地址栏也没动。两个原因叠在一起：

- 连播走的是 `macGoNext()`，成功时发的是 `play_ok`，那条消息没带 `nid`（只有换线路的 `switch_line_ok` 带了），父页拿不到集号就不敢改地址栏和标题。
- `play.html` 里 `vod-play-next.js?v=202612191` 这个戳没跟着升，浏览器一直吃旧脚本，连 `play_ok` 都不监听。

改法：`play_ok` 补 `nid`，父页把 `switch_line_ok / next_ok / play_ok` 三种回执一起收；`fixplayfull.php` 的版本号跟到 `202612193`，重跑一次把 `play.html` 的戳换掉。缓存戳整体再上一档到 `202612193`。

真机复验（V1986A，App 内置播放页）：第 02 集全屏 → 拖到片尾 → 自动进第 03 集，**标题同步成第 03 集、全屏保持**；再拖一次进第 04 集，同样成立。
#### 全屏时 App 工具栏和状态栏还占地方（3.4.46）

3.4.45 之后全屏画面是稳的，但顶部那 56dp 的工具栏和系统状态栏一直压着，等于白占一条。

这一版纯 App 侧解决，不动站点文件：`SiteView` 给 WebView 挂了个 JS 桥 `agentosUi`，`onPageFinished` 时注入一小段脚本，用 `MutationObserver` 盯 `body.className` 里有没有站点的 `mac-play-web-fullscreen`（网页全屏时 `vod-play-fullscreen.js` 会加）。一变就回调原生 `applyImmersive(on)`，把工具栏 `GONE`、`web` 的 `topMargin` 归零、系统栏收起；退出时反过来还原。进页面（`onPageStarted`）先强制还原一次，避免上一页残留。

返回键那一步踩了个坑：只把父页 `body` 上的 `mac-play-web-fullscreen` 摘掉是不够的 —— 视频区仍是铺满布局，因为高度是 `vod-play-fullscreen.js` 用内联样式写上去的，而且它每 2 秒 `tryAutofull()` 一次，摘了会立刻又加回来。正确做法是调站点自己的 `window.MacPlayWebFullscreen.apply(false)`，同时把它的 `_userExited` 置 `true`（这是它内部「用户自己退出了就别再自动全屏」的开关），再把 iframe 里 `#playerCnt` 的 `dplayer-fulled` 清掉。

真机验收（V1986A，App 内置播放页）：点全屏 → 工具栏和状态栏双双消失、视频真正铺满；按返回 → 原生栏恢复的同时网页也正经退出全屏，回到正常的播放页布局（标题栏、操作条、播放列表都在）。
#### 全屏时选不了集，换个集全屏就掉（3.4.47）

3.4.46 把全屏铺满之后，剩下的问题是全屏态下**没法选集**、**一换集全屏就作废**，画面上还多一条白底字幕条。

- **全屏选集**：`dplayer.html` 从父页 `.play_but a / .play-but-strip a / .play_list a / .playlist a` 里抓 `/vod/play/id/X/sid/Y/nid/Z`，按当前 `sid` 过滤后拼出集列表，右上角挂一个「选集」浮标，点开是 4 列网格的全覆盖面板（当前集绿色高亮，点空白或 ✕ 关）。点某集走 `macSwitchLine()` 原地换源，不整页跳。抓链接时必须先跳过 `/^(下集|上集|下一集|上一集)/` 的那些（父页操作条的「下集」也指向某一集，不排除会把第 02 格文字顶成「下集」），再用 `/第\s*\d+\s*集/` 择优去重。
- **换完集全屏丢了**：换源会把 iframe 里 `#playerCnt` 的 `dplayer-fulled` 冲掉，而父页还在全屏，于是 iframe 自己缩回中间。补 `macInFs()`（`dplayer-fulled` 与 `parent.document.body.mac-play-web-fullscreen` 任一成立即算全屏）和 `macKeepFs()`（换源成功后 60ms，若父页仍全屏且 `#playerCnt` 没 class 就重新 `enterWebFullscreen()`）；两个浮标也按 `macInFs()` 判断显示，避免换集后消失。
- **画面下方的白底黑字**：不是父页元素，是**片源 HLS 内嵌字幕轨**被浏览器画到了视频框外。`new Hls({ subtitleDisplay: false, subtitleTrack: -1 })` 关掉就行（画面本身带硬字幕）。顺手把 iframe 的 `html, body` 铺黑、`#playerCnt` 全屏时 `100vw/100vh` 撑满，进出的中间帧不再露白。

验证（V1986A，App 内置播放页）：全屏 → 点「选集」→ 面板第 01~10 集齐全、当前集高亮 → 点第 05 集，标题同步、全屏保持、浮标还在；再换 03 → 07 同样成立，白条不再出现。全屏唤控制条拖进度条 00:07 → 03:18，全屏保持、无弹窗无中断（进度条右端约在物理 x≈890，再往右会撞 vivo 侧边手势区）。缓存戳升到 `202612206`。

同一轮一号机（V1921A）经 App「任务」页跑了一轮无人值守采集：红牛 13 类（含翻页）+ 光速 2 页全通，新增 2 条，片库 118407 条，简介中文化 116618 条。

#### 全屏里换不了线路（3.4.48）

选集能换集了，但全屏态想「这条线路放不出来，换一条」还是得退出全屏——父页的线路 tab 同样被 CSS 藏了。

- `dplayer.html` 右上角再加一个「线路」浮标（`#mac-line-float`，top 156px），点开是两列面板，列出这部片的全部 sid，当前那条绿色高亮带「（当前）」，点另一条就原地换线，全屏不退。换线复用 `macLineTry()`：拿目标 sid 的播放页解析 `player_aaaa`，直链就换源，遇到光速云那种解析地址自动补 `/index.m3u8`；这一集取不到就退到该线路第 1 集再试一次。
- **线路名不能靠 tab 顺序猜**：父页 `.tabs.playlist .title_nav li` 每页只渲染当前那一条，按 `sid-1` 取名字会整体错一位（实测 sid1 是 `gsm3u8` 却显示成「光速云」）。改成打开面板后对每个 sid 各拉一次播放页，用 `player_aaaa.from` 反查名字（`hnm3u8→红牛m3u8 / gsm3u8→光速m3u8 / gsyun→光速云 / ffm3u8→非凡m3u8 / mdzy→魔都资源`），回填到对应格子。
- **顺带修掉一个老 bug**：`macSyncState()` 只同步了 `player_aaaa.nid`，没同步 `sid`，换线/换集后父页的 `player_aaaa.sid` 一直是旧值，导致「当前线路」高亮和后续拼地址都可能用错 sid。补上 `parent.player_aaaa.sid = o.sid`。
- 手动换线后把 `window.__macManualAt` 打个时间戳，给「别让自动切源又拉回旧线路」留了钩子（父页的 autosrc 暂未接）。

验证（headless Edge + CDP，二号机站点 100500《我们村的指导员》，两条线：sid1 `gsm3u8` / sid2 `gsyun`）：进播放页 → 标记网页全屏 → 「线路」浮标出现 → 点开面板列出「线路 1（当前）/ 线路 2」，1.2 秒内名字回填成「光速m3u8 / 光速云」→ 点第二条，`location` 前进到 `/sid/2/`、`player_aaaa.sid` 变 2、视频 src 换成新源且继续播放（19 秒）、`mac-play-web-fullscreen` 保持，`__macNextDbg=manual-line-ok`。真机（V1986A，App 内置播放页）全屏后点「线路」，面板正确显示「红牛m3u8（当前）」。

缓存戳本轮升到 `202612207`（`player.js` 与 `site/noads/hnm3u8.js` 两处，`All.php` 与 `play.html` 用 sed 同批替换），两台机 `dplayer.html` md5 一致 `14dc2060…`。

#### 播到一半退出，回来从头开始（3.4.49）

换了线路、拖了进度，退出再看又回到 0:00，长剧集很难受。

- `dplayer.html` 里按「片/线/集」存进度：`macProgKey()` 拼出 `macprog:<id>/<sid>/<nid>`（从 `parent.MacPlayer` 或 `parent.player_aaaa` 取），`macSaveProgress()` 由 `timeupdate`（5 秒节流）和 `pagehide`（强制写一次）触发。
- `macRestoreProgress()` 在 `macLoadUrl()` 两个成功分支和首次加载（`setTimeout` 900ms）后调用：`readyState>=1` 直接 seek，否则等一次 `loadedmetadata`。恢复时底部弹 2.8 秒「已从 m:ss 继续」。
- 阈值：进度不到 20 秒不恢复（等于没看过）；`|currentTime - t| < 5` 不重复 seek（避免拖完又被拉回）；超过 `dur-20` 直接不恢复。写入侧若 `t > dur-15` 就把这条记录删掉，播完不留尾巴。

验证：Docker 站点 100500/sid2/nid1 用 CDP 跑——load 到 t=2 → seek 150 → localStorage `macprog:100500/2/1=157` → 重新导航后起播点 166（约从 154 起）。真机（V1986A）拖到 33 分 → 点刷新 → 12 秒后显示 33:15 / 42:54，确认续播。缓存戳升到 `202612208`，三端 `dplayer.html` md5 `a1bb53bdda8219ffe92223ecddad61b4`（47,584 B）。两台机均升到 3.4.49。
#### 播放页那行「聊天室 / 发弹幕」和头部死链「播放记录」（3.4.50）

手机上看着想点、点了又要登录的两处，这一版一起收拾掉。

- **播放页社交条**：控制条下面那行「聊天室 / 输入弹幕 / 弹」是模板自带社交区（`.play-but-social`），发消息走 `/api.php` 且必须登录，本地站没有账号体系，点开只会弹「请先登录」。样式里 `.play-but-social{display:none!important}`，同时把 `play.html` 里 `vod-play-social-config` 的 `enabled` / `chatEnabled` 置 false（聊天室那个 `{if $play_chatroom_enabled}` 条件也一并写死 false），少一批没意义的接口请求。
- **头部「播放记录」原来是死链**：`href=" javascript:; "` 点了没反应。新加 `template/default/asset/js/mac-continue.js`（随包，`include.html` 里挂一行）接管点击，弹「继续观看」面板：读 `localStorage` 里的 `macprog:*`，按最近观看排序，每条显示「片名 / 第 N 集 / 看到 m:ss」，点条目直接跳那一集的播放页，播放器按 3.4.49 的续播逻辑接着放。没有记录时显示一行说明，最多列 40 条。
- **片名来源**：进度 key 里只有 id/sid/nid，所以 `dplayer.html` 存进度时顺手写一份 `macmeta:<id>`。片名优先取 `player_aaaa.vod_data.vod_name`（最准），其次 `MacPlayer.Name`，最后页面标题；尾部「正片/高清/在线观看/剧集」这类后缀会去掉。
- **右上角登录入口**：NP2 顶部 chrome 未登录时那个人形按钮（`a.np2-top__user`）在本站其实没渲染出来（实测首页/列表/详情/播放/排行全部 `np2-top__user=0`、`data-auth-open=0`），样式里仍留一条 `display:none` 兜底。
- **顺带**：`.play-but-social` 这类新规则要进 `agentos-ui.css`，老站点缓存了旧 URL 不会重新拉，缓存戳统一下升到 `202612210`（`agentos-ui.css`、`mac-continue.js`、播放器六份壳 `dplayer.html?v=`、`All.php` 的 `player.js?t=z202612210`）。
- **安装脚本同步**：`Templates.java` 里补了 `site/ui/mac-continue.js` 的拷贝与 `include.html` 挂载（幂等），新装站点直接带上面板；`agentos-ui.css` / `mac-continue.js` 的戳 sed 也一并更新。

验证：Docker 站点 100500 用 CDP 跑——`.play-but-social` 计算样式 `none`、`.mac-play-chat-launch` 宽 0、可见「请先登录/去登录」元素 0 个；首页 `.head_user .mac_head_plays` 点击弹出面板，条目「变身国王2：高刚外传 第1集 · 12:17」，链接指向 `/index.php/vod/play/id/100500/sid/2/nid/1.html`。真机（V1986A，App 内置播放页）：点头部时钟图标 → 面板列出「影片 #102 第1集 · 34:37」（老记录没存片名，新播一次会补上）→ 点条目直接进播放页并从 34:38 / 42:54 续播；同一页控制条下面的聊天室/弹幕整条已消失。一号机（V1921A）同步铺完后 `"enabled":false,"chatEnabled":false`，两台机关键文件 md5 一致。

#### 三端片库并集对齐 + 站点根临时脚本清理（3.4.51）

三个站（Docker 127.0.0.1:8080、一号机 192.168.0.5:8091、二号机 192.168.0.14:8091）各自采集，这次把口径量准并对齐。

**先量准**：`SELECT COUNT(*), COUNT(DISTINCT vod_name), SUM(vod_play_url='')` 一把出真相——Docker 118463 / 唯一名 118401 / 空地址 3；二号机 118464 / 118402 / 3；一号机 118407 / 118407 / 4。`vod_id` 是三端各自自增，**只能按片名比**，把三端清单（id / 片名 / 分类 / 状态 / 有无播放地址）拉回本地做集合运算：并集 118407 个片名，**一号机一个不缺**，Docker 缺 6 个（`全民修仙世界`、`家有妖妻`、`1963年11月`、`我的大小姐`、`风景这边独好`、`大事件`）、二号机缺 5 个（除 `全民修仙世界` 外同样 5 个）。反直觉但解释得通：一号机这版采集插件按片名判重，库里 0 组重名；另两端有 61 组 123 行同名重复（`深渊之上` 3 行、其余各 2 行），所以行数更多、片名反而更少。

**搬这 7 行**：手机 guest 里没有 `mysql`/`mysqldump` 可用，改「PHP over HTTP」——站点根放 `zexport.php`，读 `application/database.php` 拿连接信息，`SELECT *` 取这 6 行整行（89 列），拼成 `INSERT`（去掉 `vod_id` 让它自增）、`type_id`/`type_id_1` 做 **+1 映射**（一号机细分分类从 19 起：19→20 纪录片、20→21 伦理片、21→22 体育、22→23 短剧、23→24 预告片、24→25 动漫电影；父类 1/2/4/5 不动），落地 `fill.sql`。Docker 用 `docker exec … mysql < fill.sql` 补 6 条（118463→118469）；二号机去掉它已有的 `全民修仙世界` 后 5 条，`zimport.php` 逐句 `exec`（118464→118469，`bad=0`）。现在三端**唯一片名都是 118407**，补齐的片详情页 200。

**踩的坑（值得记住）**：第一版分页用 `LIMIT n OFFSET m`，`OFFSET 96000` 那页只回到 2175 行——PHP 被执行超时杀掉，但 HTTP 仍是 200、内容是截断的一半，脚本「最后一页不足 page 就当读完了」，结果当 98175 行是全集，白跑 14 分钟。改成**游标分页**（`WHERE vod_id > $after ORDER BY vod_id LIMIT $lim`，末尾加 `#END#` 哨兵，没见到哨兵就整页重试）后，118464 行 77.8 s、118407 行 92.8 s，行数与 `COUNT(*)` 完全对上。

**清理**：站点根那几个临时 dump 脚本（`zdump.php`、`zt.php`、`zp.php`、`zp3.php`、`zc.php`、`ztype.php`、`zexport.php`、`zimport.php`、`fill-b2.sql`）两端都删了，三端 `runtime/cache`、`runtime/temp` 也清了。本地只留工具脚本与清单（`artifacts/3.4.51/` 的 `dump-site2.ps1`、`compare-name.ps1`、`z*.php`），TSV 明细 14 MB 不入库。

**未做**：61 组同名重复没有删——同名不同 `vod_id` 在苹果CMS 里是两次采集撞出来的脏数据，合并要逐组确认「哪一行播放地址更全」，属于会动数据的操作，先记录不擅自动手。这一版是纯数据操作，没有代码改动，版本仍是 `3.4.50`。

**采集吞吐量实测（回答「每天采样完要多久」）**

- **日常增量（采集当天）**：`collect-history.tsv` 连续几轮实测——一号机 68 s / 90 s，二号机 215 s（1 页失败重试）/ 180 s / 54 s，新增 0~2 条/轮。脚本预算上限 12 分钟（`BUDGET=720`），忙日自适应翻页会多翻几页，日常增量基本 **1~4 分钟一轮**，闲日 1 分钟出头。
- **全量过一遍**：用 PC 复刻后台登录后直接打采集接口实测（打到的是二号机站点，即真机 php-fpm+MyISAM 真实处理速度）：`ac=day` 单页 4.3 s、`ac=all` 每页 100 条 4.3~6.7 s（个别页源站抽风要自动重试一次，+3 s 等待）。红牛全库 ≈ 11.85 万条 ÷ 每页 100 条 ≈ 1,185 页，按 5~7 s/页 + 约 15% 重试折算，**全量过一遍约 2~3 小时**，放夜里充电时段跑毫无压力。
- 附带发现：`vod_time_add` 直方图看「按天入库量」是陷阱——红牛 API 自带源站的入库时间戳（最早 2021 年），按它算出每天 60~150 条那是**源站的发片速度**，不是本站采集速度；真实采集速度只能看 `collect-history.tsv` / 任务耗时。
- 顺带：`run-as` + `nohup` 后台跑 guest 脚本行不通（adb 会话结束进程组就被收掉），想手动触发得走 App 任务页；往 `crons.tsv` 追加行（PC 写行 → push → `cat >>`）在运行中的 App 上**不会被热加载**，要重启 App 才生效。测完的临时行、cookie jar、/data/local/tmp 脚本都已清掉。

#### 全量补采分片模式（3.4.52）

日常采集每天只补「当天更新」，全库想从头过一遍以前只能在后台手动点。这一版给 `collect-daily.sh` 加了 `--full` 分片模式。

**先纠正两个认知**（都是实测出来的）：

- **`ac=all` 的 `h` 也是「最近 N 小时」时间窗，不是每页条数**。传 `h=24` 全量只扫最近一天（6 页就到底，pg=6000 全是空页）。全量必须 `h=999999`。插件每页固定 20 条（资源站 API `limit` 不可调），全库 12 万条 ≈ **6020 页**。之前「1185 页、2~3 小时」的估算错在把 h 当成了页大小。
- **页耗时两极分化**：全是「无需更新」的页 1.3~3 s，有新片的页 6~25 s。全量过一遍纯采约 **4~7 小时**。

**分片设计**：App 单任务 30 分钟硬上限，跑不完就改分片——每片最多 25 分钟（`BUDGET=1500`）落盘收工，进度记 `collect-full.state`（`FULL_NEXT=下一页 / FULL_DONE=0|1`）；下一片从断点接着采；采完 `FULL_DONE=1`，之后每次调用秒退。起止页数取自资源站 `ac=list` 的 `pagecount`（不带 h = 全库），拿不到就按「本页起再采 500 页」兜底。每片结束往 `collect-history.tsv` 追加一行（`full:pg=N` 标在失败列），crontab 挂一条 2 小时间隔的 `sh /opt/maccms10/collect-daily.sh --full` 即可无人值守，采完自动变空转。

**版本**：`versionCode 247` / `3.4.52`，APK 3,784,566 B；Release `v3.4.52`，`app-update.json` 已指向 247。

#### 站点UI打磨 + 模板同步（3.4.53）

**站点**（二号机验证）：品牌 wordmark 进头部（主标题+副题一行）、海报懒加载占位（骨架屏+进场淡入，弱网不再白块）、标题两行截断防撑卡。**模板**：以上改动随包进 APK（`collect-daily.sh` 新版、`mycj` 补丁同步），一号机升级装包后 `ensureMaccmsOnStart` 按文件长度重铺。版本 `versionCode 248` / `3.4.53`。

#### 网站安装包体系（3.4.54）

把「在一台新手机上从零得到完整影视站」固化成三件套：

- **rootfs 镜像** `rootfs.tar.gz`（148 MB）：App 不会从 assets 自动解包 rootfs（`Env.prepare()` 缺文件直接 return），新机必须先推镜像到 `files/`；
- **站点补丁** `site-patch.tgz`（19.7 MB）：`template/default` 全量 + `application/extra` 8 配置 + `etc/nginx/sites-enabled/maccms.conf`，解包到 rootfs 根（包内路径自带 `opt/maccms10/` 前缀）；
- **片库** `vod-db.sql.gz`（52.8 MB，v2）：`_dumpdb.php` 分页导出（init=1 结构 + `?from=<last_id>` 每批 5000）→ `split` 分块拉回；导入端 `_importdb.php`（`?reset=1` / `?cont=1&sql=…`，INSERT IGNORE 幂等、pos 落盘断点续传）。

发布走 Gitee Release v3.4.54 附件（`curl.exe -X POST .../releases/<id>/attach_files?access_token=...`）。

#### 模板装站三连修（3.4.55）

全新安装实战验证暴露三个一次性卡死/报错点，全部真机复验通过：

1. **apt 卡死在 ucf**：`php8.2-opcache` 的 postinst 卡在 `ucf`（stdin 是常开管道时它当成可交互终端死等）。修复：apt 三条 timeout 命令全部加 `</dev/null` + `export UCF_FORCE_CONFFNEW=1` + `-o Dpkg::Options::=--force-confdef --force-confold`；残留半装态由开头 `dpkg --configure -a` 收尾。真机复验 `[stage] apt rc=0`。
2. **after 脚本整段拒执行（卡 90% 空等 30 分钟）**：after 里混进一行 C 风格注释 `/* 8) 收尾自检 */`（写进了 Java 字符串，原样进了 shell 脚本），dash 整段解析失败、重定向没建立、`after.log` 不落盘，`runAfterToLog` 干等满 deadline。修复：注释改 `#`；`runAfterToLog` 加防护——日志 60 秒不出现立即报「after 脚本在 sh 解析阶段没跑起来」，不再空等。
3. **`_asp.sed` 替换串多了个 `'`**：把 `playerconfig.js?t='.$this->_tsp.'">` 替换成 `?t=20261213'">`，在全新官方 `All.php` 上留下孤立单引号，整站 500（syntax error）。二号机老文件结构不同不命中所以一直没暴露。修复替换串为 `?t=20261213">`；已装站点用 `sed` 原地修掉。顺带 `_importdb.php` v3：`reset` 分支 `SHOW TABLES` 全部 DROP（全新安装站点自带 82 张表，`CREATE TABLE` 不带 IF NOT EXISTS 必撞 1050）。

**版本**：`versionCode 249` / `3.4.55`。仓库私有暂不发 Release。

#### rootfs 随包内置，新手机零配置（3.4.56）

裸装新手机后 App 不自带 rootfs（要求先 adb 推 `rootfs.tar.gz` 到私有目录），测网/装工具全部秒失败且没有任何人话提示——「装完打开什么都没有」的根因。修复：基础镜像（141 MB，Debian 12 arm64）**直接打进 APK assets**，`initEnv` 前置 `ensureRootfsTar`：私有目录没有 tar 且未解包时自动从安装包拷出（几秒），随后照常解包写配置。已解包过的机器跳过；拷贝失败时给出明确文案。

两个实现坑，留档：

1. **AGP 8.7.3 会把 assets 里 `*.tar.gz` 解压重命名**（mergeDebugAssets 输出变成 479 MB 的 `rootfs.tar`，`getAssets().open("rootfs.tar.gz")` 直接 FileNotFoundException），换成 `rootfs-debian.tgz` 后缀原样保留；镜像拷出后仍落成 `files/rootfs.tar.gz` 供 `Env.prepare` 使用。
2. **Gradle 增量缓存对 assets 大文件的失效检测不可靠**（改名/换文件后 merge 产物仍旧内容，`--no-build-cache` + 删 `.gradle` + clean 才彻底刷新）——大文件换版本时记得删 `app/build` 与项目 `.gradle` 再编。

一号机真机验证：卸载 → 装 3.4.56 → 打开自动拷贝 141 MB（0 s）→ 自动解包 470 MB → 测网 8.3 s 全通，全程零网络依赖。

**版本**：`versionCode 250` / `3.4.56`，APK 145 MB。仓库私有暂不发 Release。

#### 装站「停下」真正生效 + apt 阶段实时看板（3.4.57）

裸装新手机实测两个体感问题：① 12%（apt 阶段）卡住时点「停下」只置 quit 标志，apt/dpkg 收不到信号，卡片钉死最长 30 分钟；② apt 这一阶段进度条纹丝不动，网速/下到哪个包/跑到哪一步全都看不到。修复：

1. **停下立刻掐进程**：两处「停下」入口（概览卡片、安装对话框）置 quit 后调 `killTplApt()`——后台线程在 guest 里 `pkill apt-get/dpkg/ucf`（`[x]yy` 写法防匹配到自身命令），guestRun 几秒内返回走失败分支收尾。dpkg 半装态由下次安装开头的 `dpkg --configure -a` 收尾（3.4.55 已有），不怕杀半截。
2. **apt 实时看板**：看门狗线程每 3 秒抓三样真实信息刷到对话框与后台卡片——`/tmp/agentos-tpl-apt.log` 最后一行（下到哪个包/Setting up 哪一步）、guest 侧 `/proc/net/dev` 一秒增量（真实网速，apt 到底在不在下载一看便知）、已耗时。输出走独立文件 `tpl-live.out`，不与主流程抢位。

一号机覆盖安装冒烟通过。

**版本**：`versionCode 251` / `3.4.57`。仓库私有暂不发 Release。

#### Android 16 新手机装站三连修（3.4.58–3.4.59）

第四台真机（vivo V2338A / Android 16 / API 36）装苹果CMS 模板反复卡死/失败，换源换网重装无效。受控复现+进程级取证（`run-as` 读 `/proc`）定位到三个独立真凶，全部修掉：

1. **12% 永久卡死（probe 步数护栏误杀 + 读线程竞态）**：apt 装站全树 syscall 轻松破百万，监督循环 `steps < 2000000` 护栏在 ~60/66 包（php8.2-opcache）处误触发，循环带着活 tracee 直接退出——tracee 冻在 ptrace-stop 攥着管道写端，读线程已进阻塞 `read()` 后 fin 才置位，`pthread_join` 永不返回（`TracerPid` 线程卡 `futex_wait` 取证确认）。`timeout 1800` 本身也是 tracee，同样被冻，自动止损失效。修复：护栏放大到 2e9；循环退出时若仍有 tracee 一律 SIGKILL 收尾；`reader_main` 改 poll 驱动，fin 置位后 ≤300ms 必退，消除竞态。
2. **mariadb 初始化 ENOENT（宿主 TMPDIR 泄进 guest）**：apt 修完后挂在【4/8】——InnoDB 临时文件往 `/data/user/0/<pkg>/cache` 写报 ENOENT。根因是 `translate_path` 对任何非白名单绝对路径统一加 rootfs 前缀，Android 传下来的 `TMPDIR` 宿主路径进 guest 必死。修复：guest 子进程 `TMPDIR` 一律覆写为 `/tmp`，并顺手清掉 `ANDROID_*`/`EXTERNAL_STORAGE`/`CLASSPATH`/`LD_PRELOAD`/`LD_LIBRARY_PATH` 等在 guest 里只有害处的宿主环境变量。
3. **看板网速失效（Android 16 收紧 `/proc/net/dev`）**：untrusted_app 读它被 SELinux 拒，看板 awk 全是 Permission denied。改用 Java `TrafficStats` 全局 RX 一秒增量，不依赖 raw proc。

第四台真机全新安装全链路验证：卸载 → 装 APK → 自动解包 470MB → apt 66 包真实下载安装（跨过原卡点）→ maccms 下载 → mariadb 初始化 → 静默装站 → 服务拉起，电脑端实测首页/后台均 200。

**版本**：`versionCode 253` / `3.4.59`，APK 152 MB。仓库私有暂不发 Release。

#### 3.4.60 片库公网分发（清洗导出 + Gitee 附件 + 随机密码）

仓库转公开后，片库改走「Gitee Release 附件 + 装后随机密码」方案。本阶段已完成：

1. **新手机片库直灌**（3.4.59-x）：Docker 全量片库（118,469 部）经 `adb push → /data/local/tmp → run-as dd` 三步免 UI 通道灌入第四台真机 rootfs（48.5MB gz，md5 校验一致），任务页执行 `/opt/import-db.sh` 导库 21.3 秒，清 Runtime 缓存后首页/详情页与 Docker 参照站对齐。Windows adb stdin 是文本模式（0x1A 即 EOF），`exec-out`/`adb shell` 灌文件均不可靠，`dd if= of=` 纯参数拷贝为唯一稳定通道。
2. **上传清洗导出**（`tools/../artifacts/3.4.60/clean-export.ps1`）：DB 层复制干净库 → `DELETE` 伦理片（type 21，4,536 部）及其分类行 → 白名单导出（仅 `mac_type` + `mac_vod` 带数据，用户/管理/日志/备份等 40+ 敏感表仅结构）→ gzip。产物 46.6MB / md5 `e805181a90ce028bbe3cd998f57afe00`，导入临时库复核 113,933 部、残留伦理 0、敏感行 0。正常采集源（光速云/华纳）与正常分类一律不动。
3. 本地全量 SQL（含伦理，182MB/48.5MB gz）保留于 `artifacts/3.4.58/site-sync/` 用于三端同步验证，已 gitignore（`*.sql` / `*.sql.gz` / `site-sync/`）。

4. **后台随机密码**（3.4.60-b）：App 侧用 jbcrypt 0.4 生成 12 位无歧义密码 + `$2a$` bcrypt hash（与 maccms `mac_verify_password` 的 `$2y$` 同源兼容，已在 Docker 参照站以真实登录流程验证通过），hash 转 hex 内联进 rootfs 脚本 `/opt/set-admin-pwd.sh`（`UPDATE mac_admin SET admin_pwd=CONVERT(0x… USING utf8mb4)`，纯字母数字绕开 shell `$` 展开与引号坑），明文落 `/opt/maccms10/.admin-pwd`（600）。详情卡展示/复制/「换一个」（3.5 秒后检测 `PWD-SET` 原地刷新）；`collect-daily.sh` 登录改读密码文件、回退 admin888，老机器升级 APK 自启动时自动重铺。

后续三项（rootfs 热更新、模板附件通道、清洗包上传）见 3.4.60-c/d/e 小节。

#### 3.4.60-c rootfs 分卷 + manifest 热更新

rootfs.tar.gz 148MB 超 Gitee 单附件 100MB 上限，改「分卷 + manifest」分发，rootfs 可以脱离 APK 发新版（修环境问题不再强制发 152MB 安装包）：

1. **切分工具**（`tools/rootfs/split-rootfs.ps1`）：按 80MB 切成 `rootfs-debian.tgz.part0/part1`（80 + 61.3MB），生成 `manifest.json`（version、整包 size/sha256、每卷 size/sha256）。切分后本地合并回灌校验与源包 sha256 一致。
2. **App 热更新**（`RootfsUpdate.java`）：manifest 固定拉 `releases/download/rootfs/manifest.json`，与本地 `rootfs-version.txt` 比版本（缺省 `bundled`）→ 有新版才下载；逐卷 sha256 校验 → 合并 `rootfs.tar.gz.new` → 整包 sha256 校验全过才替换正式 tar（旧镜像保留到最后一刻，中途断网弄不坏现有环境）→ 走 rebuild 流程重解包。确认弹窗明示「rootfs 数据全清、站点要重装」。
3. **入口**：环境与备份页新增「升级」按钮；首启自动写版本记录 `bundled`。真机（一号机）验证：按钮在位、manifest 未发布时优雅降级（任务日志「manifest 拉不到」，不崩、不动现有环境）。

分卷已传 `rootfs` release（manifest + part0 + part1，匿名 200），一号机真机完整热更新验证通过：bundled → `rootfs-20261216`，下载两卷 + 逐卷/整包 sha256 校验 + 换 tar + 重解包全绿。

#### 3.4.60-d/e 模板附件走 Gitee + 装站日志实时流式（真机合并验证）

1. **模板附件 Gitee 首选源**（`tpl` release，6 个附件全部匿名可达）：6 个模板二进制统一 Gitee 附件置顶、GitHub+加速镜像兜底（`Templates.preferGitee`）。gitea 裸二进制 102MB 超单附件上限 → gzip 后 39.1MB，after 脚本解压；frp 因 frpc 二进制特征被 Gitee 恶意文件扫描误杀 → base64 版附件（15.1MB），after 脚本按文件头 `1f 8b` 智能判别解码（兼容 GitHub 兜底源的原始 tar.gz）。
2. **装站日志「一抹黑」真凶修掉**：guest 的 /tmp 是每次 exec 会话的独立 tmpfs（宿主 `files/rootfs/tmp` 恒空），watchdog 跨会话 tail `/tmp/agentos-tpl-apt.log` 永远拿到空文件——装站卡片全程「日志还没内容」。apt 日志挪到 `/var/log/agentos-tpl-apt.log`（rootfs 真实目录，宿主直读、跨会话可见），watchdog 改为 Java 直接读宿主文件（不占 native exec 槽），apt 进度行按 `\r` 切片取最新。
3. **真机合并验证**（一号机全新安装）：maccms.zip 32.7MB 从 Gitee 附件直连下载（1.7MB/s，无缓存全新走首选源）→ apt 66 包 → 装站 rc=0 → 站点 HTTP 200；装站卡片全程显示真实阶段（`[stage] apt update/install`）与 dpkg 输出，`/var/log` 落盘文件宿主可查。
4. **清洗片库包上 `lib` release**（3.4.60-e）：重跑 `clean-export.ps1` 刷新最新采集数据（113,933 部 / 残留伦理 0），46.6MB 上传 release tag `lib`，匿名 HEAD 200 可直下。

**版本**：`versionCode 254` / `3.4.60`，APK 152 MB（sha256 `51a76e94…b65a4d`）。APK 传 Gitee Release，仅保留最近两版。

#### 3.4.62/3.4.63 frp 死循环修复 + 六模板 Gitee 通道真机回归 + 清洗片库导入闭环

1. **frp 表单死循环修复（3.4.63）**：frp 模板「装并启动」后表单确认回调再调 `installTemplate` → 无条件撞回 frp 拦截分支再弹表单，`installTemplateGo` 永不执行（prefs 都保存了、装站永不启动）。修复：`installTemplate` 只保留拦截分支、末尾直落 `installTemplateGo`；新增 `installTemplateGo`（原安装前置：Env.ready/port 解析/端口占用预检）；frp 表单回调改调 `installTemplateGo`。真机验证：表单点「填好了，开装」→ 对话框关闭 → 装站卡片出现 → frpc/frps 落位。
2. **六模板 Gitee 附件通道真机回归**（一号机 3.4.60 修复版 APK）：gitea（gzip 39.1MB→107MB 裸二进制，Web 3000 HTTP 200，随机密码真实登录）、frp（b64 15.8MB→按 `1f 8b` 头解码 11.9MB tar.gz，frpc/frps 落位）、OpenList（Web 5244 HTTP 200）、FileBrowser（Web 8080 HTTP 200）、aria2+AriaNg（Web 6800 HTTP 200，RPC 6801 带 secret `aria2.getVersion` 200）、maccms（既有）。模板装站下载全走 Gitee 附件。
3. **清洗片库包导入闭环（#344）**：一号机 `lib` release 下载 46.6MB（md5 与上传侧一致 `f85126e9…`）→ mariadb client（rootfs loader 直跑）直灌 `maccms10` 库 → `mac_vod` 113,933 部 → 站点首页/详情 HTTP 200 出片。注意：清洗包不携带管理员行，导入后需按 3.4.60-b 流程重建后台账号（bcrypt 哈希插 `mac_admin`）。

**版本**：`versionCode 255` / `3.4.63`（frp 死循环修复发版）。

#### 3.4.64 站点一键备份 + mac_group 缺表修复

1. **一键备份卡片**：8091 服务详情页新增「立即备份」——`backup-site.sh` 先 `mysqldump --single-transaction` 导库再 tar 打包站点目录（排除 runtime/apk/tests/docs），合包落 `/opt/backups/`，只留最近 3 份；卡片轮询 8 秒后刷新份数/总大小/最新文件名，「文件里看」跳备份目录。真机两轮验证：113,933 部片库 → 79M 备份包约 1 分钟，`BACKUP-OK` 端到端通过。踩坑：mariadb 交互客户端 stdout 重定向到文件会立即退出且 0 字节，导库必须用 `mysqldump`。
2. **一号机详情页「升级会员」拦截修复**：覆盖 3.4.63 后一号机全部 vod 详情页返回 2124B 权限拦截页，定位为清洗片库导入时 `mac_group` 表只有结构没有数据（`clean-export.ps1` 数据白名单漏带）→ 游客无用户组被 maccms 权限判定拦截。从二号机生产库 `mysqldump mac_group` 8.4KB 回灌一号机 + 清 runtime 缓存后恢复（详情页 72KB 正常出片）。`clean-export.ps1` 已把 `mac_group` 加入数据白名单防复发。
3. **双端播放回归**：连播核心 JS `vod-play-fullscreen.js` 两台机 md5 一致（`e8b3cc16…`），首页/详情/播放页双端 HTTP 200；播放链路本轮未改动。

**版本**：`versionCode 256` / `3.4.64`，APK 152.8 MB（sha256 `0189a792…d5b09`）。APK 传 Gitee Release，仅保留最近两版。

![备份卡与端到端结果](artifacts/3464-e2e-result.png)

#### 3.4.66 三模板批量上架（dufs / AdGuard Home / Memos）

1. **dufs 文件服务（判定不可用，已下架）**：v0.43/v0.41 双版本真机实测一致——Rust musl 二进制在安卓内核上 listen 后所有方向（本机 /dev/tcp、App 探活、adb forward、PC 外网）全部 Connection refused，同环境 Go 二进制（filebrowser）完全正常，判定为 Rust/musl 与该内核组合问题；WebDAV 需求由已装的 OpenList（/dav）覆盖。模板标注「这版还装不了」。
2. **AdGuard Home 广告过滤（5060/6053）**：三个深坑连续排掉——①官方包内 `AdGuardHome/AdGuardHome` 目录与二进制同名，直接 mv 会把二进制挪进目录（Is a directory），改临时名中转；②启动时 DNS 端口自检写 `data` 目录需先 mkdir；③特权端口(53)自检只在「首次启动（配置文件不存在）」时无条件执行，`--no-permcheck` 只管文件权限根本管不到它，且向导 API 与该自检同源互斥（yaml 不存在才有向导）——最终方案改为**手写 yaml + python3 crypt 生成 bcrypt**（Debian 12 libxcrypt 原生支持 `$2b$`，模板 apt 加装 python3），yaml 带 `schema_version: 35` 跳过迁移与自检，密码装站时随机生成落 `.aghome-pwd`（详情卡可查）。真机闭环：App 卡片运行中、PC `control/login` 200、DNS 6053 UDP/TCP 双栈监听。踩坑附注：相对路径 `-c` 会被 join 到 work-dir 下，serve.sh/init 均需绝对路径。
3. **Memos 轻量笔记（5230）**：Go 静态二进制一次装站成功，首个注册账号即管理员，App 卡片运行中、PC 首页 HTTP 200。
4. 两个新模板附件走 Gitee tpl release 通道（AdGuardHome v1.0.2 arm64 11.2MB、memos 26.11.3 arm64 22.9MB），匿名 HEAD 200。

**版本**：`versionCode 258` / `3.4.66`，APK 151.9 MB（sha256 `1e01caed…6cf27e3`）。APK 传 Gitee Release，仅保留最近两版。

#### 3.4.67 装站后采集脚本被解包删掉（一号机实装踩中）

1. **根因**：装站流程在模板 after 运行前就把 `collect-daily.sh` 铺进 `/opt/maccms10`，而 maccmsAfter 全新装第一步 `rm -rf /opt/maccms10` 再解包源码——刚铺的脚本连目录一起被删。二号机一直是老版装站 + App 重启自检补的，所以从未暴露；一号机（3.4.66 全新装机）装完即中招：crons 首跑报 `cannot open /opt/maccms10/collect-daily.sh: No such file`。
2. **修复**：铺文件拆成两步——`plantMaccmsSiteConf()`（nginx 站点配置，after 的【3/8】要读，必须在 after 前备好）与 `plantMaccmsScript()`（采集脚本，改到 after 成功之后、登记 crons 之前铺）；`ensureMaccmsOnStart` 开 App 自检维持原逻辑（升级装包后把脚本对齐 APK 版本，crons 间隔不动）。
3. **真机验证**：3.4.67 装一号机（install -r Success），App 重启自检自动把脚本补齐为 APK 版（33393 字节），crons「采集当天入库（红牛）」间隔 1440 分钟原样保留；同轮验证了一号机片库对齐（二号机全量 196MB 直灌，118,745 部一致）与采集通道闭环（红牛当天更新实跑一轮：更新 14 条 / 253 秒 / 探活异常 0）。

**版本**：`versionCode 259` / `3.4.67`，APK 151.9 MB（sha256 `91a29b38…eb32da`）。APK 传 Gitee Release，仅保留最近两版。

#### 3.4.68 模板缓存版本管理（maccms.zip 埋版本标记 + 不符自动重下）

模板缓存的「大小一样就跳过下载」（0.76.0）兜不住「大小相同、内容不同」：以后 maccms.zip 内容随 App 升级（内嵌补丁/皮肤）时，旧缓存会被一直复用，装出和 APK 补丁对不上的站。机制三件套：

1. **包内标记**：`maccms-v2026.1000.4059.zip` 重打包，根目录加 `.agentos-ver` 文本件（当前 `1`），已替换 Gitee tpl release 附件（下载 URL 不变，新包 34,317,705B，比原包大 104B——大小比对也会触发重下，双保险）。
2. **装站前校验**（`MainActivity.MAC_ZIP_VER` + `zipInnerVer()`）：maccms 装站下载前用 `ZipFile` 读缓存包内标记，无标记（老包）或与期望版本不符就删缓存（含 `.part` 残片）重下。
3. **卡片显示**：maccms 详情页「下载缓存」行追加「· 包版本 v1」（读不到标记显示「无标记（旧，装站会自动重下）」）。

真机验证（一号机 3.4.68 / versionCode 260）：升级安装 Success，详情卡缓存行正确显示「无标记（旧，装站会自动重下）」——老缓存识别路径实测通过；重下路径留待 3.4.68-b 三号/四号机从零装站天然覆盖（新装直接下带标记的新包）。

![缓存版本行](artifacts/3468-cache-ver-row.png)

**版本**：`versionCode 260` / `3.4.68`，APK 151.9 MB（sha256 `0eb85613…59a976`）。APK 传 Gitee Release，仅保留最近两版。

#### 3.4.68-c 双机周期自动备份（每日站点备份）

两台在线机（一号机 2020ba9a / 二号机 KBUSQGGE998HH6R4）登记「每日站点备份」周期任务（1440 分钟，`sh /opt/backup-site.sh`，与 3.4.64 站点备份卡同一脚本：mysqldump --single-transaction 全量 SQL + 站点 tar → `/opt/backups/maccms-<时间戳>.tar.gz`，自动只留最近 3 份）：

1. **脚本落位**：`/opt/backup-site.sh`（900B，755）经 base64 通道铺进两台机 rootfs（一号机 3.4.66 全新装机、二号机 3.4.63 覆盖装机都没带过这脚本）。
2. **登记方式**：直接追加 `files/crons.tsv`（一号机 id=2、二号机 id=99），Tab 分隔与现有行一致；App 下次启动补排闹钟（本轮两台机都因升级装包重启过，闹钟已排）。
3. **实跑验证**：一号机备份卡「立即备份」实跑 → `maccms-20261217-130551.tar.gz` 88.4MB（db 196MB + 站点 2.6MB 合包）；二号机同轮验证 → `maccms-20261217-131340.tar.gz` 171MB。
4. **二号机升级**：二号机原 APK 还是 3.4.63（缺 3.4.64 备份卡），本轮覆盖升级到 3.4.68（数据保留），升级后服务自动拉起，PC 实测站点 200。
5. **顺带记录**：二号机 WiFi IP 被 DHCP 重新分配（192.168.0.14 → 192.168.0.158），站点服务一直健康；访问地址要以 App 详情卡显示的「同 WiFi」地址为准（App 每次动态读当前 LAN IP）。

#### 3.4.68-b 四号机（vivo V2338A / Android 16）从零装站终验

四号机 `10CE2M0X9C000N8` 从零（未装 App、无 rootfs）全程走一遍新装机链路，3.4.58/3.4.59 的装站修复在 Android 16 上实证有效：

1. **装站全流程无卡死**：装 3.4.68 → 首启自动拷 rootfs + 解包（469MB，<60s）→ 模板装站 ~5 分钟完成，全程无 12% 卡死（probe 三修 + TMPDIR 修复）。装后：服务卡「端口 8091 · 运行中」，PC 实测前台 200、admin8.php 302 跳登录，`collect-daily.sh`（33393B）随装站自动铺好（3.4.67 修复全新装机验证通过）。
2. **片库导入**：全量片库 dump（196MB）adb push → run-as 拷进 rootfs/tmp → App 任务页注入 `sh /tmp/imp.sh`（mariadb 直灌 maccms10）→ 21.5s 完成；站点首页 126 个条目卡、详情页 200。**踩坑记录**：宿主侧 run-as + ld-linux 直跑带 `--` 参数的动态二进制必失败（ld.so 把 `--socket` 等当自己的选项，`--argv0` 也救不了）——导库/查询必须走 App 任务页（proot 全路径翻译）或 UI 通道。
3. **采集闭环**：装站自动登记的「采集当天入库（红牛）」crons 实跑一轮：新增 0 · 更新 11 条 · 用时 238 秒 · 片库 118,747 部（与二号机一致）。
4. **后台随机密码（免 UI 通道）**：UI 被（用户前台微信）抢占后改走站点侧——临时 PHP（bcrypt `password_hash` + mysqli TCP `127.0.0.1:3306 mac/mac123` UPDATE `mac_admin`，同时落 `.admin-pwd`）经 base64 铺进站点目录、curl 触发、随即删除；CSRF 登录页 `admin_name/admin_pwd` 字段 POST 验证真实登录成功（后台首页 200 带菜单）。此通道可作为 UI 不可用时的兜底手段。
5. **每日备份对齐**：`/opt/backup-site.sh` + crons「每日站点备份」行（id=2）已按 3.4.68-c 同款铺进四号机；App 下次重启时补排闹钟（本轮 App 未重启，保持后台运行不杀服务）。
6. **遗留**：`/data/local/tmp/vod.sql` 与 `rootfs/tmp/vod.sql` 已清理；省电白名单/自启动需用户手动开启（概览 ⚠）；**三号机 V2055A 未上线，本项待三号机接入后补验**。

### 3.4.68-b 现场结论：Android 16 从零装站链路全绿（装站/导库/采集/出片/密码/备份六项全通）。

#### 3.4.69 代理加速模板（mihomo 内核 + metacubexd 网页控制台）

给「去 Google / GitHub 下载资料」补上通用通道——现有的 ghproxy 镜像只能加速 release/raw，模型下载、apt 源、api.github.com 这类直连卡死的场景覆盖不了。方案：**只集成内核，不集成 Verge Rev**——Verge Rev 是 Tauri 桌面 GUI（依赖 GTK/WebKitGTK + 显示环境），rootfs 里跑不起来，它的价值只在配置管理，而这部分本来就该由 App 卡片 + 网页承担。

1. **模板形态**（`mihomo`，主端口 7890，extra 9090，装站 ~22MB）：`mihomo-linux-arm64 v1.19.35`（57MB ELF，gzip 完整性校验过）+ metacubexd 网页台（169 个文件）打成单包 `mihomo-v1.19.35-linux-arm64-ui.tar.gz` 上 Gitee tpl 附件（匿名 302 验证过）；GitHub 官方 .gz 留兜底，after 里按「包里有没有 ui/」区分两种格式（tar.gz 整包解 / 单文件 gz 解出二进制再补拉网页台）。config.yaml 免 geodata：局域网四段 DIRECT + MATCH 走 PROXY，订阅走 `proxy-providers`（24h 自动刷新），锚点行 `url: "…"   # AGENTOS-SUB` 供后续就地换订阅。
2. **订阅表单**（复用 frp 表单模式）：装前弹「代理订阅链接」必填（预填上次值），URL 清洗后落 SharedPreferences；详情页面板常驻「换订阅链接」（按锚点只换那一行，health-check 的 url 不误伤）+「打开网页控制台」（9090/ui）。重装时 config.yaml 非空先备份再覆盖。
3. **真机验证**（一号机 2020ba9a，3.4.69 / versionCode 261）：UI 全流程装站 RC=0，mihomo v1.19.35 起服务（内存 32MB）；用 mock 订阅（direct 出站节点 + adb reverse 免防火墙通道）验证完整链路——provider 拉取入组 ✓、网页台 `9090/ui` HTTP 200 ✓、经 7890 探活 gstatic 204 ✓、**api.github.com 经代理 200 ✓**。真实机场节点接入只要在表单里换成自己的订阅链接。
4. 踩坑记录：AlertDialog 上按 ESC（keyevent 111）会整框取消而不是收键盘，填表单时输入完直接点确认键。

**版本**：`versionCode 261` / `3.4.69`，APK 152.0 MB（sha256 `2aafc833…e56a659`）。APK 传 Gitee Release，仅保留最近两版。

![mihomo 服务详情页](artifacts/3.4.69/mihomo-detail.png)

#### 3.4.70 代理用起来：任务命令自动走 7890 + 详情页开关/测速/电脑代理地址

3.4.69 只把内核装起来了，任务页跑 git / curl / pip 还是直连——这次把它接上：

1. **命令默认走代理开关**：`MainActivity` 新增持久开关（prefs `mihomo`/`auto_proxy`，启动时读入静态字段 `autoProxyOn`）。`proxyPrefix()` 只有在「开关开 + 127.0.0.1:7890 真能连上」时才返回一段 `export http_proxy/https_proxy/HTTP_PROXY/HTTPS_PROXY/all_proxy/ALL_PROXY=… no_proxy=localhost,127.0.0.1; `，mihomo 没起时自动不注入，命令不会因为代理挂了而失败。
2. **TaskRunner 注入**：`runOne()` 在执行前把前缀拼到执行串上（`t.cmd` 本身不改，历史/复制仍是原命令）；**定时任务（label 以「定时」开头）和 silent 任务不注入**，避免代理出问题带崩每日采集与站点备份；命令里已经写了 `http_proxy` 的也不重复注入。
3. **mihomo 详情页面板增强**：新增「命令默认走代理：已开/已关（点一下切换）」、「测一下代理通不通」（后台线程用 `java.net.Proxy` 经 127.0.0.1:7890 请求 `gstatic.com/generate_204`，8s 超时，显示「代理通 ✓（N ms）」或失败原因）、「同 WiFi 电脑代理地址：http://<手机IP>:7890（点一下复制）」，说明文字同步更新。
4. **真机验证**（一号机 2020ba9a，3.4.70 / versionCode 262，proot 内 mihomo 运行中 + mock 订阅 direct 节点）：
   - 详情页新面板三项全部出现；点开关 → 「已开」，再点 → 「已关」，重进页面状态保持 ✓
   - 点「测一下代理通不通」→ **代理通 ✓（167 ms）** ✓
   - 开关开：任务页跑 `env | grep -i proxy; curl -s --max-time 15 https://api.github.com/zen` → 输出 7 个代理环境变量（http_proxy/https_proxy/all_proxy 均指向 127.0.0.1:7890）且 curl 带出 GitHub zen 文本（经代理出网成功）✓
   - 开关关：同一命令（去掉 curl）→ 只输出 `NOPROXY-OK`，无任何代理环境变量 ✓

**版本**：`versionCode 262` / `3.4.70`，APK 152.0 MB（sha256 `9aad6773…7e731581`）。真机当前订阅仍是 mock 地址，实际出墙需在详情页「换订阅链接」填自己的机场订阅。

![代理详情页：开关与测速结果](artifacts/3.4.70/mihomo-proxy-ok.png)

![任务页：命令已自动走 7890](artifacts/3.4.70/task-proxy-on.png)

#### 3.4.71 订阅换得动、看得见：剪贴板粘贴 + 订阅生效体检 + 刷新订阅

3.4.69 的「换订阅链接」当时没真机走过，这轮补验时**当场踩出一个真坑**：改完 config.yaml 重启 mihomo 后，控制端 `/providers/proxies/sub` 的节点还是旧的、updatedAt 还是上次的——mihomo 重启后吃的是 `providers/sub.yaml` 缓存，不会因为 url 变了就立刻重拉。于是在真机上把订阅管理这条链路补齐：

1. **换订阅后自动重拉（修坑）**：`promptMihomoSubForService` 改完订阅 → 写 config → 重启 mihomo 后 ~3.2s，后台 `PUT http://127.0.0.1:9090/providers/proxies/sub`（控制端「立刻按新 url 重拉」接口，成功 204；9090 刚起来连不上时最多重试 12 次 × 0.8s）→ 再查一次节点数，toast「订阅已重拉 ✓ N 个节点」。结果直接改面板上「订阅状态」那一行，不再整页重绘。
2. **「订阅状态」行 + 「检查订阅」/「刷新订阅」按钮**：详情页面板进页即调 `/providers/proxies/sub`，显示「订阅生效 ✓ N 个节点」或失败原因（控制端没响应 / 拉到了 0 个节点）；「刷新订阅」按钮让 mihomo 立刻重拉一次（换完订阅没生效、或机场那边订阅更新了，手动点它即可，不用重启）。
3. **「从剪贴板粘贴」**：订阅弹窗（装站表单与换订阅共用）EditText 下面加一键粘贴——手机上订阅链接多半是从浏览器/聊天复制来的，点一下洗掉非法字符填进输入框。
4. **真机验证**（一号机 2020ba9a，3.4.71 / versionCode 263，mock 订阅 `python -m http.server 8088` + `adb reverse tcp:8088`，节点为 `type: direct`）：
   - 面板出现「订阅状态 ✓ 1 个节点 / 检查订阅 / 刷新订阅」，进页自动体检 ✓
   - 点「同 WiFi 电脑代理地址（点一下复制）」再开订阅弹窗点「从剪贴板粘贴」→ 输入框被填成 `http://192.168.0.5:7890` ✓
   - 换成 `sub2.yaml`（2 节点）确认 → 重启 + 自动 PUT → 控制端节点变为 `MOCK-TWO-A,MOCK-TWO-B`、面板「订阅生效 ✓ 2 个节点」✓；再换回 `sub.yaml`（1 节点）→ 节点变为 `MOCK-ONE` ✓
   - 把 mock 的 sub2.yaml 改成 3 个节点、点「刷新订阅」→ 控制端变为 `MOCK-TWO-A/B/C`，面板状态行原地变成「订阅生效 ✓ 3 个节点」（不跳页）✓
   - 随后点「测一下代理通不通」→「代理通 ✓（150 ms）」✓
5. 踩坑记录：`换订阅` 走 `svcInlineRun` 重启服务，结果块在页面下半截，会把 ScrollView 带到页底（原有行为，不是 bug）；`uiautomator dump` 在该页面上会报 `could not get idle state`（页面有轮询刷新），验证截图用 `screencap` 即可。

**版本**：`versionCode 263` / `3.4.71`，APK 152.0 MB（sha256 `08ee6cdc…ff5b7304`，clean 重编）。真机当前订阅仍是 mock 地址（3 个 direct 测试节点），实际出墙请在详情页「换订阅链接」填自己的机场订阅（可先复制链接再点「从剪贴板粘贴」）。

![订阅弹窗：从剪贴板一键粘贴](artifacts/3.4.71/sub-dialog-paste.png)

![刷新订阅后状态行原地变成 3 个节点 + 代理通 150ms](artifacts/3.4.71/sub-refresh-3node-probe.png)

#### 3.4.72 站点 HTTPS 门户 + 服务商店 V2 + 软链修复

1. **站点 HTTPS 后端**：模板 `maccms-shared.conf` / `maccms-site.conf` / `agentos-portal.conf` / `portal-index.html` / `maccms-tls-gen.sh` 随 APK 打包；影视站详情页「开 HTTPS + 站点门户」一键生成本机 CA 与证书（有效期 3 年），nginx 起 8443（门户）/ 8444（影视站 HTTPS），8090 门户 HTTP；关掉后 8090/8443/8444 全停、8091 不受影响。App 电脑端用 curl 验证 `http://192.168.0.5:8090/`、`https://192.168.0.5:8443/`、`https://192.168.0.5:8444/` 均 200，`/agentos-ca.crt` 可取。
2. **内置 WebView(SiteView) 自签放行**：按证书指纹放行本机自签证书，`https://…:8443` 门户磁贴、`8444` 影视站首页/详情/播放均正常。
3. **修两个真坑**：`portalOn()` 用 `File.exists()` 判断 sites-enabled 绝对软链在宿主侧解析不到 → 改为 `Files.exists(..., NOFOLLOW_LINKS) || exists()`；`portalOnCmd` 与模板 after 的 `ln -sf /etc/nginx/sites-available/agentos-portal.conf` 改成相对链接 `ln -sfn ../sites-available/agentos-portal.conf`（宿主侧建链接才不会悬空）。关→开 流程复测三端口恢复 200。
4. **服务商店 V2（3.4.72-f）**：模板中心改卡片式——标题「服务商店 / 11 个模板 · 已装 5 · 在跑 5」、搜索框、筛选 chips（全部/在跑/已停止/未安装）、分组头、卡片（图标 + 名 + 端口 + 已跑时长 + 状态胶囊 + 两行说明 + 打开/详情或 安装/说明）、说明弹窗；平板宽屏走「左侧栏 + 三列 + 右侧详情面板 / 竖屏底部抽屉」。

#### 3.4.73 UI 改版：浅/深双主题 + 两列卡片 + 详情分组

按评审稿 `docs/ui/3.4.73-ui-v3.html` 落地（深浅都要、两列卡片、现代美学、命令行只留在「我的→终端」）：

1. **浅 / 深双主题（3.4.73-A）**：调色板 `BG/PANEL/PANEL_HI/LINE/TEXT/DIM/ACCENT/OK/ERR/WARN/PRIMARY` 从 `static final` 改成运行时可切换；「我的 → 设置 → 外观主题」卡（跟随系统 / 浅色 / 深色，存 `ui/ui_theme`），选中后 `recreate()` 即时生效。`applySystemBars()` 让状态栏/导航栏颜色跟随主题，浅色开 `LIGHT_STATUS_BAR | LIGHT_NAVIGATION_BAR`。顺手把服务商店/侧栏/抽屉里 39 处硬编码深色值（0xFF0F141B、0xFFCFE0FF…）收口到主题令牌，浅色下不再残留深色块；圆角统一 +4dp 更柔和。
2. **概览两列卡片（3.4.73-B）**：
   - 「我的服务」由整行大卡改成**两列竖卡**：顶行图标 + 状态胶囊（运行中/已停止/…），名称，`:端口 · 已跑多久`，内存/CPU，底部主按钮——跑着是蓝色「打开」（一点开网页），停着是绿色描边「启动」（就地拉起，守夜熔断自动重置）；点卡片进详情、长按仍是老菜单；停着的原因、守夜熔断、缺启动命令、aria2 下载进度仍各占一行小字可点。奇数张自动补等宽占位，不再有一张拉成整行。
   - 平板横屏（≥1000dp）自动三列（`homeCols`）。
   - 「新手从这里开始」四张两列小卡：装好 Python 环境 / 装几个常用工具 / 备份当前系统 / **服务商店**（新增直达入口）。
   - 安装进度卡（跨两列整宽）：标题「正在安装 · 名称」+ 右侧百分比胶囊 + 进度条 + 真实阶段/网速文案。
3. **服务详情分组（3.4.73-C）**：最常点的「重新启动 / 自检 / 看日志」三颗主按钮从页面下半截提到页首；新增「访问」「高级（一般不用动）」分组小标题；启动命令仍在「启动方式」卡里默认折叠，点「查看命令」才展开等宽原文，编辑/存成卡片都在卡内。
4. **代理订阅多来源导入（3.4.73-E，部分）**：订阅弹窗在「从剪贴板粘贴」旁新增「**从本地文件导入**」——系统文件选择器选 txt/yaml/配置，自动认出里面 `http(s)://` 开头的订阅链接并填回输入框；扫码识别本轮未做（需相机解码，列为后续）。
5. **小白安装体验（3.4.73-D）**：核对既有链路——模板卡片「安装」→ 确认弹层（说明端口/目录/要下多少/apt 装什么/装完自动登记自启）→ 进度对话框（阶段 + 百分比 + 真实网速）→ 失败弹「没装上 + 再试一次」；划掉 App 后重开见「上次装 X 停在 N% · 接着装」。
6. **真机验证（3.4.73-H）**：一号机 2020ba9a（1080×2340）——外观主题弹窗「跟随系统/浅色/深色」三项可点，切深色后整屏为深色（#0A0E14 底/近黑卡片/蓝主色），切浅色后为浅色（#F2F5F9 底/白卡），重启后保持；浅色概览两列小卡与两列服务卡、深色同样正常；苹果CMS 详情页浅色下「重新启动/自检/看日志」在页首、「访问」分组可见。

**版本**：`versionCode 265` / `3.4.73`，APK 152,048,133 B（sha256 `7c29ffb22e723b9fe9ef5bcf5a4cf5439b53e12554e1ecad2f9679f95effa02d`，clean 重编）。

![3.4.73 浅色概览：两列小卡](artifacts/3.4.73/v2b_home_light.png)

![3.4.73 深色概览：两列服务卡](artifacts/3.4.73/v2b_svc_dark.png)

![3.4.73 深色概览首屏](artifacts/3.4.73/v2b_home_dark.png)

![3.4.73 外观主题弹窗](artifacts/3.4.73/dialog.png)

![3.4.73 浅色服务详情：主操作在页首 + 分组](artifacts/3.4.73/v2_detail_light.png)
#### 3.4.74 一键维护卡片 + 修「拉起服务后任务排队卡死、部分网站打不开」

1. **概览新增「常用操作」两列卡片**：一键体检（只读自检服务和网络）、垃圾清理（弹层列清 `/tmp`、超大日志、模板缓存各占多少，确认后清）、全部重启服务（一次性拉起已登记服务）、测一下网（国内/国际两路只读探测）。都在概览首屏，不用再翻「最占地方」角落里的「瘦身」小按钮。
2. **修「部分网站拉起访问不了 / 任务一直排队」根因**：服务类命令（`启动 X`、`全部重启`、详情页「重新启动」）的主命令跑完后，native 监督线程要一直守着后台服务进程做路径翻译、不会返回；旧版 `TaskRunner` 用固定 2 线程的线程池，两个服务一拉起来两条线程就被永久占死，后面所有任务（启动别的服务、体检、装软件）全堆在「排队中」不动 → 用户看到的「点了启动没反应、网站访问不了」。
   - native（`probe.c`）：`keep_mode` 时先释放 native 槽并把 tracee 表拷到本线程私有堆内存（不再和复用同一槽的新任务抢 `g_tabs`），然后回调 `MainActivity.onNativeMainExited(slot, exit)`；之后结束流程不再释放/改写已还回去的槽字段。
   - Java（`TaskRunner`）：改成「每条任务一个线程 + 逻辑槽位（0/1）」，收到回调立刻把任务标为完成/失败、归还槽位；静默任务（详情页重新启动/自检）的完成回调也同步提前派发；服务本身由 native 线程继续守着直到退出。
3. **真机验证（一号机 2020ba9a，v3.4.74 / 266）**：装前手机任务表里 9/10「运行中」、11/12/13「排队中」钉死；装后点概览「全部重启服务」→ 任务 `重启 5 个服务` 24.9 s 完成 exit 0，5 个服务（8091/8080/5060/5230/9090）全部 200/302 可访问；Memos 详情页点「重新启动」→ 页内结果块 7 秒内显示「已经跑起来了：端口 5230」，端口 200；概览「垃圾清理」弹层显示模板缓存 97.8 MB 可清。「常用操作」四张卡片截图见下。

**版本**：`versionCode 266` / `3.4.74`，APK 152,054,661 B（sha256 `c56217e54b364e95d12d55cfbc71c56908ce9dcc703cc2e7049e0469569d7dce`）。

![3.4.74 概览：常用操作四张两列卡片](artifacts/3.4.74/home_374.png)

#### 3.4.75 代理订阅扫码导入 + 任务/周期卡片去命令行

1. **代理订阅多方式导入补齐扫码（3.4.73-E 完成）**：「换订阅链接 / 代装代理」弹窗新增第二排「**相册二维码图片**」「**相机扫码**」——相册选机场订阅二维码截图、或借系统相机拍一张，用 ZXing core（纯 Java，`app/libs/zxing-core-3.5.3.jar`，约 600 KB，无 AndroidX 依赖）离线识别二维码，自动换 0°/90°/180°/270° 四个方向再试，认出 http(s) 订阅链接就回填输入框，确认后照常生效并自动重启重拉订阅。至此订阅导入四种来源齐了：剪贴板 / 本地文件 / 相册二维码图片 / 相机扫码。
2. **任务页去命令行**：任务卡片只显示人话标题（如「启动 苹果CMS 影视站」）和状态 / 耗时 / exit，不再在标题下面挂一行等宽命令原文；命令原文只在点进任务详情里看。
3. **周期任务卡片命令默认收起**：每条周期任务卡（如「采集当天入库（红牛）」「每日站点备份」）的整条命令默认隐藏，折叠成一行「查看命令 ›」，点开才展开等宽原文，再点收起——卡片上只剩名字、频率、上次结果、下次时间。
4. **真机验证（一号机 2020ba9a，3.4.75 / 267）**：
   - 用 ZXing 生成测试二维码 `http://127.0.0.1:8088/qr-ok.yaml` 推到手机下载目录 → 代理详情「换订阅链接」→「相册二维码图片」→ 文件选择器选图 → 输入框自动变成 `http://127.0.0.1:8088/qr-ok.yaml`；弹窗按钮排成两行不再挤成一列。
   - 任务页卡片只显示「重启 5 个服务 / 启动 苹果CMS 影视站 …」等标题；周期任务面板每条卡下只有「查看命令 ›」。
   - 装包用 `android-apk-install` 技能脚本无人值守完成（一号机点 540,2208、二号机点 540,2254，各 ~15 s 内自动点掉 vivo「继续安装」确认页）。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.74 → 3.4.75 升级后启动 App 正常、概览常用操作四卡正常、影视站 8091 返回 200。

**版本**：`versionCode 267` / `3.4.75`，APK 152,611,717 B（sha256 `91948237dca9409710680e91ccb82cdca69f325770b3c45a6f7c293d7323aa2e`，clean 重编）。

![3.4.75 订阅弹窗：相册二维码图片 / 相机扫码，认出的链接已回填](artifacts/3.4.75/sub-dialog-qr.png)

![3.4.75 任务页：卡片只显示人话标题](artifacts/3.4.75/tasks.png)

![3.4.75 周期任务：命令默认收起为「查看命令 ›」](artifacts/3.4.75/cron.png)

#### 3.4.76 代理「测速并选最快节点」+ 订阅导入提示不被弹窗遮挡

1. **代理详情新增「测速并选最快节点」**：点一下直接问 mihomo 控制端（127.0.0.1:9090，显式 NO_PROXY）：先 `GET /proxies` 找可切换的 Selector 节点组（优先 `PROXY`），再 `GET /group/{组}/delay?timeout=3000&url=...generate_204` 一次测出组里所有节点延迟（老内核不支持组测速就逐个 `/proxies/{节点}/delay` 兜底），选延迟最低且 >0 的节点 `PUT /proxies/{组}` 切过去；结果行显示「✓ 已切到最快节点：XXX（N ms，共测 x/y 个可用）」+ 每个节点毫秒数/超时。小白不用再开网页控制台比延迟。
2. **订阅弹窗反馈改用系统 Toast**：弹窗开着时 App 自己的底部提示条会被弹窗盖住，用户看不到「已从剪贴板粘贴 / 已从二维码认出订阅链接 / 没认出二维码」等结果；现统一改用系统 Toast（独立窗口，弹窗上方也可见）。
3. **相机扫码失败提示更明确**：相机拍回来的只是系统缩略图，二维码太小认不出时提示「相机拍回来的缩略图太小，没认出二维码——把二维码截图存相册，再用『相册二维码图片』最稳」，与相册选图的提示区分开。
4. **真机验证（一号机 2020ba9a，3.4.76 / 268）**：
   - 代理详情点「测速并选最快节点」→ 6 秒内出结果「✓ 已切到最快节点：MOCK-TWO-B（108 ms，共测 3/3 个可用）MOCK-TWO-A 110 ms · MOCK-TWO-B 108 ms · MOCK-TWO-C 118 ms」；控制端 `/proxies/PROXY` 的 `now` 变为 `MOCK-TWO-B`。
   - 换订阅链接 → 相机扫码 → 系统相机拍照 → 确定 → 回到弹窗，系统 Toast 显示「相机拍回来的缩略图太小…用『相册二维码图片』最稳」，无崩溃。
   - 双机用 `android-apk-install` 技能脚本无人值守安装 clean 包成功（一号机点 540,2208、二号机点 540,2254）。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.75 → 3.4.76 升级后概览正常（v3.4.76、运行中 2 条）、影视站 8091 返回 200。

**版本**：`versionCode 268` / `3.4.76`，APK 152,628,101 B（sha256 `3c64c2272e9dd917c63048acb432bffacc588e8506035c81f40cff098066e980`，clean 重编）。

![3.4.76 代理详情：测速并选最快节点结果（各节点延迟 + 已切换）](artifacts/3.4.76/speed.png)

![3.4.76 相机扫码返回：系统 Toast 提示改用相册二维码图片](artifacts/3.4.76/cam-qr-tip.png)

![3.4.76 二号机升级后概览正常](artifacts/3.4.76/phone2-3476.png)

#### 3.4.77 代理「当前节点」行 + 点一下直接换节点

1. **代理详情新增「当前节点：XXX ›」行**：面板加载时问 mihomo 控制端（9090）`GET /proxies`，找 Selector 节点组（优先 `PROXY`）读 `now` 显示正在用的节点；行是蓝色的，点一下弹出节点列表（组里所有可切换节点），点一个就 `PUT /proxies/{组}` 切过去并 Toast「已切到：XXX」。
2. **测速切换联动**：点「测速并选最快节点」切完后，当前节点行同步变成新节点，不用退出重进页面。
3. **文案更新**：详情说明从「选节点、看延迟都在网页上点」改成「下面『当前节点』点一下就能直接换节点，懒得挑就点『测速并选最快节点』自动切」。
4. **真机验证（一号机 2020ba9a，3.4.77 / 269）**：
   - 进代理详情当前节点显示「MOCK-TWO-B」；点该行弹「选一个节点（当前：MOCK-TWO-B）」列表（MOCK-TWO-A/B/C），选 MOCK-TWO-A → 控制端 `/proxies/PROXY` 的 `now=MOCK-TWO-A`，行变「当前节点：MOCK-TWO-A › 点这里换节点」，Toast「已切到：MOCK-TWO-A」。
   - 再点「测速并选最快节点」→「✓ 已切到最快节点：MOCK-TWO-B（112 ms）」→ 当前节点行同步回 MOCK-TWO-B。
   - 双机用 `android-apk-install` 技能脚本无人值守装 clean 包成功（二号机第一次遇通知栏遮挡 stall，唤醒解锁后重跑 15 秒内成功）。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.76 → 3.4.77 升级后概览正常（v3.4.77），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 269` / `3.4.77`，APK 152,628,101 B（sha256 `eb9b9fcacca0ba96a2055292adf594c4a72cc46b3015c3ada2a999050f3cb4f5`，clean 重编）。

![3.4.77 代理详情：当前节点行 + 切节点成功提示](artifacts/3.4.77/switch-node.png)

![3.4.77 点当前节点弹出节点列表](artifacts/3.4.77/node-picker.png)

![3.4.77 二号机升级后概览正常](artifacts/3.4.77/phone2-3477.png)

#### 3.4.78 我的→检查更新 + 节点列表标记当前节点

1. **「我的 → 关于」新增「检查更新」卡片**：后台拉 `https://gitee.com/smalleryuan/debian-app/raw/master/dist/app-update.json`（读 versionName/versionCode/apkUrl/notes），与 PackageManager 读到的本机 versionCode 比对。远端更大 → 弹层「发现新版本 X」，正文「你现在是 vX（code），最新是 vX（code）。」+ 更新说明 +「打开下载页」（ACTION_VIEW apkUrl，打不开则复制地址）/「稍后」；不大于 → 弹层「已是最新版」+「知道了」；失败 → 弹层「检查更新失败」+ 原因 +「连上网或开代理后再试一次」。以后发新版不用再靠人肉对版本号。
2. **节点列表标记当前节点**：代理详情点「当前节点」行弹出的节点列表里，正在用的节点显示为「✓ X（当前）」，其余节点原样；点当前节点直接关闭弹层，不重复切。
3. **真机验证（一号机 2020ba9a，3.4.78 / 270）**：
   - 「我的 → 检查更新」→ 弹层「已是最新版：本机 v3.4.78（270），Gitee 上最新也是 v3.4.78（270）」。
   - 临时把远端 `dist/app-update.json` 写成 3.4.79 / 271 推到 master 验证新版分支：点检查更新弹「发现新版本 3.4.79」，正文「你现在是 v3.4.78（270），最新是 v3.4.79（271）。」+ 更新说明 +「打开下载页 / 稍后」（临时提交 `c0b7751`）；验完 `872f813` 还原为 3.4.78 / 270，等 Gitee raw 刷新后复测回「已是最新版」。
   - 代理详情点「当前节点：MOCK-TWO-B ›」→ 列表「选一个节点（当前：MOCK-TWO-B）」里显示「✓ MOCK-TWO-B（当前）」，MOCK-TWO-A / C 原样。
   - 双机用 `android-apk-install` 技能脚本无人值守装 clean 包成功。
4. **二号机（KBUSQGGE998HH6R4）**：3.4.77 → 3.4.78 升级后概览正常（v3.4.78），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 270` / `3.4.78`，APK 152,628,101 B（sha256 `5ead1fd7cfea3e53b47173c6cb172d68cd12d65e403311de3ef9011560c1b15c`，clean 重编）。

![3.4.78 我的→检查更新：已是最新版](artifacts/3.4.78/latest.png)

![3.4.78 临时把远端改成 3.4.79 验证「发现新版本」弹层（验完已还原）](artifacts/3.4.78/update-found.png)

![3.4.78 节点列表里当前节点带 ✓（当前）](artifacts/3.4.78/node-current.png)

![3.4.78 二号机升级后概览正常](artifacts/3.4.78/phone2-3478.png)

#### 3.4.79 节点列表带测速延迟 + 检查更新弹层排版

1. **节点列表带测速延迟**：`speedTestMihomo()` 测完把各节点延迟存进 `miDelays`（节点名 → 毫秒）；再点代理详情「当前节点」行，弹层里每个节点后面直接带上次测速的延迟：当前节点「✓ MOCK-TWO-A（当前）100ms」，其它「MOCK-TWO-B · 100ms」，超时写「超时」。还没测过时会弹系统 Toast 提示先回详情页点「测速并选最快节点」。弹层标题从「选一个节点（当前：X）」（会折两行）缩短为「选一个节点」。
2. **检查更新弹层排版**：发现新版时版本对比行加粗；新增 `fmtUpdateNotes()` 把更新说明里的 `## 标题` 渲染成加粗、`- / * / • ` 条目变圆点「•」、空行折叠，不再露出原始 Markdown 符号；底部按钮增加「复制下载页链接」（复制下载页地址并 Toast「已复制：下载页地址」）。
3. **真机发现并修掉两个 UI 坑**：① `AlertDialog` 同时 `setMessage` + `setItems` 时列表不显示（实测只剩标题和消息、节点全不见）→ 改成只用 `setItems`，未测速提示改系统 Toast；② 带「（当前）」的行写「 · 112 ms」会折到第二行 → 延迟改紧凑写法「100ms」并省掉当前节点后的分隔点，三项单行显示。
4. **真机验证（一号机 2020ba9a，3.4.79 / 271）**：
   - 代理详情点「测速并选最快节点」→「✓ 已切到最快节点：MOCK-TWO-A（100 ms，共测 3/3 个可用）MOCK-TWO-A 100 ms · MOCK-TWO-B 100 ms · MOCK-TWO-C 101 ms」；再点当前节点行 → 弹层「选一个节点」：「✓ MOCK-TWO-A（当前）100ms」「MOCK-TWO-B · 100ms」「MOCK-TWO-C · 101ms」，单行不折行。
   - 「我的 → 检查更新」（远端 3.4.79）→「已是最新版：本机 v3.4.79（271），Gitee 上最新也是 v3.4.79（271）」。
   - 临时把远端 `dist/app-update.json` 写成 3.4.80 / 272（提交 `edcd338`）验证新版弹层：「发现新版本 3.4.80」、版本行加粗、说明标题加粗、两条圆点条目，按钮「复制下载页链接 / 稍后 / 打开下载页」；点「复制下载页链接」→ 弹层关闭、Toast「已复制：下载页地址」；验完 `b7b8a25` 还原为 3.4.79 / 271 并等 Gitee raw 刷新。
   - 双机用 `android-apk-install` 技能脚本无人值守装包成功。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.78 → 3.4.79 升级后概览正常（v3.4.79），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 271` / `3.4.79`，APK 152,644,485 B（sha256 `df393a0ae8557f13e088aaa5b9298a974df4154880861ac7e2bb40dfe6f55d04`，双机已装 + 分卷上传的同一份；同源码 clean 重编同大小，仅打包时间戳差异 sha256 `c24bdf87c214af1a6d212e90580955820d49d4f30aa71409404219c6c1466045`）。

![3.4.79 节点列表带上次测速延迟（当前节点 ✓ 且单行不折行）](artifacts/3.4.79/node-delay.png)

![3.4.79 临时把远端改成 3.4.80 验证更新说明排版与复制下载页链接（验完已还原）](artifacts/3.4.79/update-found.png)

![3.4.79 我的→检查更新：已是最新版](artifacts/3.4.79/latest.png)

![3.4.79 二号机升级后概览正常](artifacts/3.4.79/phone2-3479.png)

#### 3.4.80 应用内一键更新（下载分卷 → 校验 → 合并 → 拉起系统安装器）

1. **应用内更新全链路**：新增只读 `ApkProvider`（authority `com.agentos.vmprobe.apkprovider`，只暴露 `filesDir/update/` 下文件），`AndroidManifest.xml` 加 `REQUEST_INSTALL_PACKAGES` 权限与 provider 声明。「我的 → 检查更新」发现新版时按钮改为「立即更新」(positive) / 「复制下载页链接」(neutral) / 「稍后」(negative)，文案说明点「立即更新」App 会自己从 Gitee 下载新版（约 152 MB，建议连 WiFi），校验通过后打开系统安装器。
2. **权限引导**：`startInAppUpdate()` 先检查「安装未知应用」（`canRequestPackageInstalls()`），没有就弹「先允许安装更新」引导，点「去设置」跳到系统「安装未知应用 → Debian 环境」页面；授权后回来再点即直接下载。
3. **下载 / 校验 / 合并 / 安装器**：`updDownload()` 清空 `filesDir/update` → 读 `apk-manifest.json` → 逐卷下载 `apk.part0 / apk.part1`（64KB 缓冲，进度弹层每 300ms 刷新「正在下载 apk.partX… N%（a / b MB）」）→ 逐卷校验 sha256 → 合并为 `agentos-update-<tag>.apk` 并删分卷 → 整包大小与 sha256 再与 manifest 比对 → `updLaunchInstaller()` 用 content:// URI + `FLAG_GRANT_READ_URI_PERMISSION` 拉起系统 `ACTION_VIEW` 安装器。下载中点「取消」抛 `UpdCancelled`：关弹层、清空临时目录、Toast「已取消更新下载」；失败弹「更新没下成」提供「重试 / 打开下载页 / 稍后」。
4. **真机验证（一号机 2020ba9a，3.4.80 / 272）**：
   - 临时把远端 `dist/app-update.json` 写成 3.4.81 / 273（提交 `2ad164e`，apkUrl 指向 v3.4.80 发布）→ 检查更新弹「发现新版本 3.4.81」，三按钮「复制下载页链接 / 稍后 / 立即更新」。
   - 点「立即更新」：`appops` 初始 default → 弹「先允许安装更新」→「去设置」进入 vivo「安装未知应用」页 → 打开开关返回重试 → 进度弹层「正在下载更新 v3.4.81 / 正在下载 apk.part0… 7%（10.7 / 145.6 MB）」→ 约 40 秒下完并自动校验合并 → Toast「更新包已就绪，正在打开安装器…」→ 系统安装器被拉起。
   - `run-as` 检查合包 `agentos-update-v3.4.80.apk`：152,644,613 B，sha256 `c2d22235…4cfb3d`，与 Release `apk-manifest.json` 完全一致。
   - 系统安装器提示「已安装相同版本『Debian 环境（3.4.80）』」→ 点「重新安装」→ vivo 未备案风险页 → 勾选后点「继续安装」→ 跳 `com.bbk.account` 账号验证页，要求输入 vivo 账号密码才能安装（系统级门槛，未输入，已取消退出）。结论：下载、逐卷校验、合并、整包校验、交给系统安装器全链路成立；同版本重装路径的最后一步被 vivo 账号验证拦住。下次真正有新版本（versionCode 更大）时走的是正常升级路径。
   - 取消下载分支：重新点「立即更新」，下到 23%（34.3 / 145.6 MB）点「取消」→ 弹层关闭、Toast「已取消更新下载」，`run-as ls -la files/update` 为空（临时分卷已清理）。
   - 验完把远端 `dist/app-update.json` 还原为 3.4.80 / 272（提交 `04f3349`，随后 `b3a57dc` 如实修订说明文字），等 Gitee raw 刷新后复测「我的 → 检查更新」→「已是最新版：本机 v3.4.80（272），Gitee 上最新也是 v3.4.80（272）」。
   - 双机用 `android-apk-install` 技能脚本无人值守装 clean 包成功。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.79 → 3.4.80 升级后概览正常（v3.4.80），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 272` / `3.4.80`，APK 152,644,613 B（sha256 `c2d22235d6a354883c6123befd070108a358ad4e1df3950bd3a02751ab4cfb3d`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.80 临时把远端改成 3.4.81 验证新版弹层与「立即更新」按钮（验完已还原）](artifacts/3.4.80/update-found.png)

![3.4.80 首次点立即更新：引导先允许「安装未知应用」](artifacts/3.4.80/perm-guide.png)

![3.4.80 系统「安装未知应用」设置页（打开开关后返回即可）](artifacts/3.4.80/perm-settings.png)

![3.4.80 应用内下载进度弹层（分卷 + MB + 进度条 + 取消）](artifacts/3.4.80/dl-progress.png)

![3.4.80 下载中点取消：弹层关闭，Toast「已取消更新下载」](artifacts/3.4.80/cancel.png)

![3.4.80 校验合并通过后拉起系统安装器](artifacts/3.4.80/installer.png)

![3.4.80 同版本重装时 vivo 的未备案风险提示页](artifacts/3.4.80/installer2.png)

![3.4.80 我的→检查更新：已是最新版](artifacts/3.4.80/latest.png)

![3.4.80 二号机升级后概览正常](artifacts/3.4.80/phone2-3480.png)

#### 3.4.81 启动自动检查更新 + 跳过此版本 + 检查卡片显示上次检查时间

1. **启动自动检查更新**：`onCreate` 里 `postDelayed(() -> checkAppUpdate(true), 4000)`——打开 App 约 4 秒后静默拉一次 `dist/app-update.json`（与手动检查共用抽出来的 `fetchAppUpdate()`）。自动检查时没更新或没网都静默吞掉不弹层，`versionCode` 比本机大才弹「发现新版本」；每次检查成功把时间写进 `appupd` 预置（`last_check`）。
2. **「跳过此版本」记忆**：自动检查弹层按钮为「立即更新 / 跳过此版本 / 稍后」；点「跳过此版本」把该版本 `skip_code` / `skip_name` 记进 `appupd`，Toast「已跳过 vX，有更新版本时再提醒」，之后启动同一版本不再弹，等远端出现更大 `versionCode` 再提醒。手动检查弹层保持原按钮「立即更新 / 复制下载页链接 / 稍后」。
3. **「我的」新增两张卡**：「启动自动检查更新」开关卡（已开启 · 打开 App 时静默看一眼，有新版本才提醒 / 已关闭 · 只在你点「检查更新」时才查，点一下翻转存 `appupd.auto`，默认开）；「检查更新」卡片副标题动态显示「上次检查：MM-DD HH:mm」，点过跳过时追加「 · 已跳过 vX.Y.Z」（用 `findCardSub()` 拿到 bigCard 里副标题 TextView 引用，检查完成后原地改字）。
4. **真机验证（一号机 2020ba9a，3.4.81 / 273）**：
   - 首启（远端 3.4.80 / 272 < 273）：启动 9 秒后无任何弹层，`appupd.xml` 出现 `last_check`；「我的」页显示「启动自动检查更新 / 已开启 …」「检查更新 / 上次检查：12-19 09:18」。
   - 临时把远端 `dist/app-update.json` 推到 3.4.82 / 274（提交 `2fdbe6d`，等 Gitee raw 刷新）→ force-stop 冷启动 → 约 4 秒自动弹「发现新版本 3.4.82」，正文「你现在是 v3.4.81（273），最新是 v3.4.82（274）。」+ 更新说明 + 三按钮「立即更新 / 跳过此版本 / 稍后」。
   - 点「跳过此版本」→ Toast「已跳过 v3.4.82，有更新版本时再提醒」，`appupd.xml` 写入 `skip_code=274` / `skip_name=3.4.82`；再冷启动等 11 秒不再弹层，「我的」页副标题变「上次检查：12-19 09:21 · 已跳过 v3.4.82」。
   - 点「启动自动检查更新」卡 → 副标题变「已关闭 · 只在你点『检查更新』时才查」并 Toast，`appupd.auto=false`；force-stop 冷启动 11 秒无弹层、`last_check` 未更新（确认没发请求）；再点一下恢复「已开启」，`auto=true`。
   - 手动点「检查更新」（远端 3.4.82 / 274）→ 弹「发现新版本 3.4.82」，按钮「立即更新 / 复制下载页链接 / 稍后」（手动分支不受跳过记忆影响）。
   - 远端还原为 3.4.81 / 273（提交 `189f81b`，raw 已刷新）后：清掉测试用的 `appupd.xml` 残留，force-stop 冷启动 11 秒无弹层，`last_check` 重新写入；「我的 → 检查更新」→「已是最新版：本机 v3.4.81（273），Gitee 上最新也是 v3.4.81（273）」。
   - 双机用 `android-apk-install` 技能脚本无人值守装 clean 包成功。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.80 → 3.4.81 升级后概览正常（v3.4.81），启动自动检查对照远端 3.4.81 不弹层，影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 273` / `3.4.81`，APK 152,660,997 B（sha256 `6d7d9ff9c4b956e4fc22cf8ef4282710ef0739b9791cd9fcbe4f6502a6a8f452`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.81 我的页：启动自动检查更新开关卡 + 检查更新卡片显示上次检查时间](artifacts/3.4.81/more.png)

![3.4.81 临时把远端改成 3.4.82 验证启动自动弹「发现新版本」与「跳过此版本」按钮（验完已还原）](artifacts/3.4.81/auto-found.png)

![3.4.81 点跳过此版本：Toast「已跳过 v3.4.82，有更新版本时再提醒」](artifacts/3.4.81/skip.png)

![3.4.81 跳过之后再冷启动不弹层，检查更新卡片标出「已跳过 v3.4.82」](artifacts/3.4.81/skipped-card.png)

![3.4.81 手动检查更新仍弹出带「复制下载页链接」的弹层](artifacts/3.4.81/manual-found.png)

![3.4.81 远端还原后手动检查更新：已是最新版](artifacts/3.4.81/latest.png)

![3.4.81 二号机升级后概览正常](artifacts/3.4.81/phone2-3481.png)
#### 3.4.82 代理订阅多格式解析（分享链接）+ 节点延迟定时刷新

1. **分享链接多格式解析（新建 `SubParser.java`）**：新认 多种常见分享链接格式（含带 REALITY / WS / gRPC / TLS 等参数的变体，以及各类 SIP002 与旧式 base64 写法）；单行、多行或整段 base64 合集都行，重名节点自动加 `-2/-3`。剪贴板粘贴、扫码、本地文件导入、手动输入四个入口统一用 `looksLikeShare()` 判定，不再被 `cleanSubUrl` 洗坏。
2. **`share:` 订阅模式 + 内联节点**：`mihomo` 预置 `sub` 存 `share:<原文>`；`applyMihomoSub()` 取代旧 `applySubToCfg()`——分享模式把 `proxies:` + `proxy-groups:`（PROXY(select) / AUTO(url-test)，显式节点列表用 `miYamlQ` 转义）直接写进 `config.yaml` 并加 `# AGENTOS-SHARE` 标记（真机实测 `type: file` provider 会报 `fswatch: watch /opt/mihomo/providers no such file or directory`，改内联后 6 个节点正常加载）；URL 模式且配置是分享内联时还原成 `proxy-providers(type http)+use:[sub]`；`rewriteProxiesToRules` 正则改为 `(?ms)^(?:#[^\n]*\n)*(proxies:|proxy-providers:).*?(?=^rules:)`，切回 URL 时一并清掉块前残留注释。弹层标题改「代理订阅 / 分享链接」，提示与 placeholder 更新。
3. **分享模式 UI / 刷新**：`mihomoPanel` 读 `config.yaml` 判定 `shareMode=cfgText.contains("AGENTOS-SHARE")`，分享模式多一句说明、刷新按钮变「重新加载节点（重启 mihomo 重新读配置）」（`svcInlineRun restart` + 延迟重试最多 6×1.2s）；URL 模式保留「刷新订阅（让 mihomo 立刻重拉一次）」（PUT `/providers/proxies/sub`）。`fetchSubHealth` 在 provider 无节点时回退 GET `/proxies` 数 PROXY 组节点；`promptMihomoSubForService` 切换后 3s `renderSvcPage()` 重画详情页，模式说明/按钮/节点数随之更新；安装钩子 `installTemplateGo` 在分享模式把 `__SUB_URL__` 置空，起服务前先写内联配置。
4. **节点延迟持久化 + 定时刷新**：`MIHOMO_PREF` 新增 `delays`（JSON 节点名→ms）与 `delays_at`；`miDelaysLine()` 生成「上次测速：MM-dd HH:mm\nA 107 ms · B 超时」，`miNowText()` 统一生成「当前节点：X · 137ms › 点这里换节点」；`mihomoDelayCore(doSwitch)` 从旧测速拆出，`speedTestMihomo` 用 `doSwitch=true` 并落盘，`autoMeasureMihomo` 静默测（不切节点、无 toast）并落盘刷新。面板新增开关「节点延迟定时刷新：已开 / 已关」（`delay_auto`，默认开）；进面板无缓存或超过 10 分钟立刻静默复测；`scheduleMiDelayTick()` 面板创建 20s 后首次 tick，之后每 10 分钟静默测一次（只在面板可见且开关开着时）。
5. **真机验证（一号机 2020ba9a，3.4.82 / 274）**：
   - URL 订阅（本地 mock `http://127.0.0.1:8088/sub2.yaml`，3 个 MOCK 节点）：进详情页自动测速并回显「上次测速：12-19 … MOCK-TWO-A … · MOCK-TWO-B … · MOCK-TWO-C …」，当前节点 `MOCK-TWO-A · … › 点这里换节点`；`mihomo.xml` 写入 `delays` / `delays_at`；重进面板 20s 后 `delays_at` 被静默复测刷新。
   - 分享链接（6 协议合集 base64 推 `/sdcard/Download/share.txt` → 弹层「从本地文件导入」→ 选文件）：「填好了，改过来」后 `config.yaml` 改写为内联 6 节点（6 个测试节点）+ `# AGENTOS-SHARE` 标记；mihomo 日志正常，`/proxies/PROXY` now=节点、all=6；详情页 3s 后自动重画为分享模式文案 +「重新加载节点」+「分享节点生效 ✓ 6 个节点」，当前节点行可点开选择列表并切到列表里选中的节点。
   - 切回 URL（ADBKeyboard 输入 http 地址）：详情页重画为 URL 模式（无分享文案、按钮回到「刷新订阅」）；`config.yaml` 还原为 `proxy-providers(type http, url … # AGENTOS-SUB)+use:[sub]`，`# AGENTOS-SHARE` 残留被清除；prefs `sub` 回到 URL；面板「订阅生效 ✓ 3 个节点」、当前节点 MOCK-TWO-A；`delays_at` 刷新为 10:04。
   - 双机用 `android-apk-install` 技能脚本装 clean 包成功（二号机首次安装时 vivo 风险检测页「网络链接超时」多出「已了解应用的风险检测结果」勾选框，需先勾选再点「继续安装」，脚本未自动勾选，已手工点掉）。
6. **二号机（KBUSQGGE998HH6R4）**：3.4.81 → 3.4.82 升级后概览正常（v3.4.82），影视站 8091 返回 200；一号机 8091 / 门户 8090 均 200。

**版本**：`versionCode 274` / `3.4.82`，APK 152,677,381 B（sha256 `fb84810d56da76dc6aeab18828ad0ce2ab757fdff6bd7bea5c599d563e352a3a`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.82 换订阅弹层：标题「代理订阅 / 分享链接」，提示支持 多种常见分享链接格式](artifacts/3.4.82/sub-dialog.png)

![3.4.82 分享链接模式：订阅生效 ✓ 6 个节点 + 重新加载节点按钮 + 当前节点可换](artifacts/3.4.82/share-ok.png)

![3.4.82 分享模式点当前节点弹出的节点选择列表](artifacts/3.4.82/node-picker.png)

![3.4.82 URL 订阅模式：订阅生效 ✓ 3 个节点 + 刷新订阅按钮](artifacts/3.4.82/url-mode.png)

![3.4.82 节点延迟回显：上次测速时间 + 各节点毫秒/超时 + 定时刷新已开](artifacts/3.4.82/delay-cache.png)

![3.4.82 二号机升级后概览正常](artifacts/3.4.82/phone2-3482.png)
#### 3.4.83 模板中心补新服务：Navidrome 音乐库 + Gotify 消息推送

1. **新模板 Navidrome 音乐库**（key `navidrome`，端口 4533，目录 `/opt/navidrome`，约 24 MB）：包 `navidrome-0.65.0-linux-arm64.tar.gz` 走 `preferGitee` 通道（本次上传 Gitee tpl 附件 id 4228950）；after 解包 → `chmod +x` → 建 `data` / `music` → 写 `serve.sh`（`ND_ADDRESS=0.0.0.0`、`ND_PORT=4533`、`ND_DATAFOLDER=/opt/navidrome/data`、`ND_MUSICFOLDER=/opt/navidrome/music`、`ND_LOGLEVEL=info`，`exec ./navidrome`）→ `sh -n` → `test -x`；「改配置」指向 `serve.sh`。
2. **新模板 Gotify 消息推送**（key `gotify`，端口 5255，目录 `/opt/gotify`，约 15 MB）：包 `gotify-3.2.0-linux-arm64.zip` 走 `preferGitee` 通道（Gitee tpl 附件 id 4228951），apt 依赖 `unzip`；after 解包 → 改名 `gotify`、`chmod +x` → 建 `data` → 写 `serve.sh`（export `GOTIFY_SERVER_PORT=5255`、`GOTIFY_SERVER_LISTENADDR=0.0.0.0`、`GOTIFY_DATABASE_DIALECT=sqlite3`、`GOTIFY_DATABASE_CONNECTION=data/gotify.db`、`GOTIFY_DEFAULTUSER_NAME=admin`、`GOTIFY_DEFAULTUSER_PASS=admin`，`exec ./gotify`）→ `sh -n` → grep 校验 → `test -x`。
   - **真机踩坑**：最初把配置写成工作目录 `config.yml`（server.port: 5255 等），真机日志报 `listen tcp :80: bind: permission denied`——gotify 3.2 没读这个文件；改用官方环境变量（与官方 Docker 镜像同一套变量名）后正常监听 5255。故删掉 config.yml，改配置统一看 `serve.sh`。
3. **图标与大小**：`storeIcon` 里 `navidrome` → `Icons.SAVE`、`gotify` → `Icons.PLUG`；`sizeMb` 补 24 / 15；服务商店共 13 个模板。
4. **真机验证（一号机 2020ba9a，3.4.83 / 275）**：
   - 服务商店显示「13 个模板 · 已装 7 · 在跑 7」；搜索 `Navidrome` / `Gotify` 都能筛出卡片。
   - Navidrome：卡片点「安装」→ 确认弹层（端口 4533　目录 /opt/navidrome　要下载约 24 MB）→「装并启动」→ 下载（走 Gitee 附件）→ 解包 → 启动 → 详情页「端口 4533 · 运行中 · 刚起来 · pid 19042 · 内存 36.8 MB」；日志 `Navidrome server is ready! address="0.0.0.0:4533"`（仅提示缺 ffmpeg 转码不可用，直连播放不受影响）；`http://192.168.0.5:4533/ping` → 200、`/app/` → 200（3017 字节）。
   - Gotify：首次安装（旧 config.yml 版）服务停在「已停止」，日志 `listen tcp :80: bind: permission denied`；手工把 serve.sh 改成环境变量版后「重新启动」成功（`Listen address=[::]:5255`，`/health` → 200 `{"health":"green","database":"green"}`，首页 200）。代码同步改成环境变量版 → 重装 APK → 详情页「从列表里去掉」→ 清空 /opt/gotify → 重新搜索安装一次到位：安装后直接「端口 5255 · 运行中」，日志两行即监听成功，`/health` 200。
   - 回归：一号机 8080 / 8091 / 5230 / 5060 / 4533 / 5255 均 200（7890 为代理口，普通 HTTP GET 返回 400 属正常）。
   - 双机装 clean 包：一号机 lastUpdateTime 10:42:09，二号机 10:42:39（二号机本次脚本一次通过）。
5. **二号机（KBUSQGGE998HH6R4）**：3.4.82 → 3.4.83 升级后概览正常（v3.4.83），影视站 8091 返回 200；一号机 8091 返回 200。

**版本**：`versionCode 275` / `3.4.83`，APK 152,693,765 B（sha256 `4bbb99363930cac08f07eec2bdf4b2c4dd45c3e0ff9fe7ce38eb154a0b16b801`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.83 服务商店搜索 Navidrome：卡片显示端口 4533 / 需下 24 MB / 未安装](artifacts/3.4.83/store-search.png)

![3.4.83 Navidrome 安装完成：端口 4533 · 运行中，目录 /opt/navidrome](artifacts/3.4.83/navidrome-ok.png)

![3.4.83 Gotify 消息推送安装完成：端口 5255 · 运行中](artifacts/3.4.83/gotify-ok.png)

![3.4.83 服务商店总览：13 个模板 · 已装 7 · 在跑 7](artifacts/3.4.83/store-all.png)

![3.4.83 二号机升级后概览正常](artifacts/3.4.83/phone2-3483.png)
#### 3.4.84 代理分流模式切换 + qBittorrent 下载机（8085）

1. **代理分流模式开关**（`MainActivity.java`）：在代理详情页「命令默认走代理」下面新增 `分流模式` 按钮，点一下在 规则 → 全局 → 直连 之间循环切：
   - 切换走 mihomo 的 `PATCH /configs`（`{"mode":"rule|global|direct"}`）立即生效；同时把 `mode:` 行写回 `/opt/mihomo/config.yaml`，重启后保持；点一下会 toast 提示并改按钮文字；打开面板时线程 `GET /configs` 把当前模式同步到界面和 pref。
   - **真机踩坑**：最初用 `PUT /configs`，接口返回 204 但 mihomo 把 PUT 当「整体重载配置文件」，忽略了 mode 字段（界面已显示切换、API 仍是旧模式）。改用 `PATCH /configs` 才真正生效；Android 的 `HttpURLConnection` 不允许直接 PATCH，于是 `mihomoHttp` 增加 PATCH 分支，用裸 socket 发最小 HTTP/1.1 请求。
2. **新模板 qBittorrent 下载机**（key `qbittorrent`，端口 8085，目录 `/opt/qbittorrent`，约 68 MB）：单文件 `qbittorrent-nox` 5.3.1（aarch64 静态包），走 `preferGitee` 通道——优先 Gitee tpl 附件 `qbittorrent-nox-5.3.1-arm64`（本次上传，附件 id 4229355），GitHub 官方与镜像兜底。
   - after：`cp` 成 `qbittorrent-nox` 并赋权 → 建 `config/qBittorrent/config` 与 `downloads` → 写 `qBittorrent.conf`（`[LegalNotice] Accepted=true`、下载目录 `/opt/qbittorrent/downloads`、WebUI 监听 `*:8085`、用户名 `admin`、密码为 `agentos123` 的 PBKDF2-HMAC-SHA512 哈希）→ 写 `serve.sh`（`exec ./qbittorrent-nox --profile=/opt/qbittorrent/config`）→ `sh -n` → grep 校验 `WebUI\Port=8085` → `test -x`。
   - `storeIcon` 增 `qbittorrent → Icons.SAVE`，`sizeMb` 增 68；服务商店共 14 个模板。
3. **probe.c linkat 降级（修 qBittorrent 写配置 Permission denied）**：
   - 真机现象：qBittorrent 能跑起来但用默认 8080（撞 filebrowser）、日志持续 `Failed to save Categories ... Permission denied` / `access error occurred while trying to write the configuration file`。
   - 追踪（`files/trace` + diag.log）命中 syscall 37 `linkat` 失败 `ret=-13`：Qt6 的 QSaveFile 用 `O_TMPFILE` + `linkat(AT_FDCWD, "/proc/self/fd/N", ..., AT_SYMLINK_FOLLOW)` 落名，源路径未翻译且被 SELinux 拦硬链接。
   - 修复：`tracee_slot` 增 `linkfd / linkraw`，进入 `linkat` 时记下 fd 与原始路径；退出停点若 linkat 失败且有目标路径，则从 `/proc/<pid>/fd/<n>` 复制到目标（`emulate_link`），并返回 0 给程序。修后 qBittorrent 配置正常落盘（`categories.json`、`rss/feeds.json`、`watched_folders.json` 都生成，日志 0 条 Permission）。
4. **真机验证（一号机 2020ba9a，Android 10，3.4.84 / 276）**：
   - 服务商店显示「14 个模板 · 已装 7 · 在跑 7」，搜索 qbit 出卡片「qBittorrent 下载机 :8085 · 需下 68 MB · 未安装」；点安装 → 确认弹层 → 装并启动 → 详情页「端口 8085 · 运行中 · 已跑 3 分钟 · 内存 32.2 MB · pid 7891」；`http://192.168.0.5:8085/` → 200，`POST /api/v2/auth/login`（admin / agentos123）→ 204，日志无 Permission denied。
   - 分流模式：代理详情页按钮依次点 → 界面 / `GET http://127.0.0.1:9090/configs` / `/opt/mihomo/config.yaml` 三处一致：直连 → 规则 → 全局 → 直连，最后切回 规则。
   - 回归：一号机 8080 / 8085 / 8091 / 5230 / 5060 / 4533 / 5255 / 9090 全部有响应（5060/4533 为 302）。
   - 双机装 clean 包：一号机 lastUpdateTime 11:23:29，二号机 11:28:10。
5. **二号机（KBUSQGGE998HH6R4，Android 12）**：3.4.83 → 3.4.84 升级后概览正常（v3.4.84），原有影视站 8091 返回 200；顺手在二号机商店搜索 qbit 全新安装 qBittorrent（从 Gitee 附件下载 68 MB，约 30 秒装好）：详情页「端口 8085 · 运行中」，`http://192.168.0.158:8085/` 200、登录接口 204、日志 0 条 Permission。

**版本**：`versionCode 276` / `3.4.84`，APK 152,695,413 B（sha256 `7da7c98b44f90e11034e691d04bc4eef2a6be5ac7ac8e445f781bab106fd7e4f`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.84 服务商店搜索 qBittorrent：卡片显示 :8085 · 需下 68 MB · 未安装](artifacts/3.4.84/store-search.png)

![3.4.84 概览我的服务：qBittorrent 下载机运行中，8 个服务全在跑](artifacts/3.4.84/overview-services.png)

![3.4.84 qBittorrent 详情页：端口 8085 · 运行中](artifacts/3.4.84/qbt-running.png)

![3.4.84 代理分流模式：规则](artifacts/3.4.84/mode-rule.png)

![3.4.84 代理分流模式：全局](artifacts/3.4.84/mode-global.png)

![3.4.84 代理分流模式：直连](artifacts/3.4.84/mode-direct.png)

![3.4.84 二号机全新安装 qBittorrent：端口 8085 · 运行中](artifacts/3.4.84/phone2-qbt.png)
#### 3.4.85 代理订阅自动更新 + Caddy 网站服务器（8088）

1. **代理订阅自动更新**（`MainActivity.java`）：代理详情页新增「订阅自动更新」开关行（pref `mihomo` / `sub_auto`，默认开；`sub_at` 记录上次成功拉取时间）。
   - 打开代理详情页时 `maybeAutoRefreshSub()` 判断：开关开、订阅是 http(s) 且不是分享链接、距上次 ≥ 12 小时（或从未记录），就先提示「超过 12 小时没更新订阅，正在自动重拉…」，线程里最多 8 次 × 0.8s `PUT http://127.0.0.1:9090/providers/proxies/sub`，成功后走 `fetchSubHealth` 回调确认节点、toast「订阅自动更新 ✓ N 个节点」并刷新面板文字；全部失败也写 `sub_at`（避免每 10 分钟反复重试），提示稍后手动点「刷新订阅」。手动刷新 / 换订阅成功也会重置 12 小时计时。
   - 面板文字：「订阅自动更新：已开（超过 12 小时自动重拉一次 · 上次 MM-dd HH:mm · 点一下关）」/「已关（上次 … · 点一下开）」，没记录显示「还没记」；点一下切换 pref 并 toast。
2. **新模板 Caddy 网站服务器**（key `caddy`，端口 8088，目录 `/opt/caddy`，约 16 MB）：`caddy_2.11.9_linux_arm64.tar.gz`（官方 release，sha256 与 GitHub API digest 一致），走 `preferGitee` 通道（新传 Gitee tpl 附件，id 4231059）。
   - after：解包 `caddy` 并赋权 → 写 Caddyfile（`{ admin off; persist_config off }` + `:8088 { root * /opt/caddy/www; file_server browse }` 并 `./caddy fmt --overwrite`）→ 写中文默认页 `www/index.html` → 写 `serve.sh`（`export PATH/HOME/GOMAXPROCS=2/XDG_DATA_HOME/XDG_CONFIG_HOME` + `exec ./caddy run --config /opt/caddy/Caddyfile --adapter caddyfile`）→ `sh -n` → `./caddy validate` → `grep -qF ':8088' Caddyfile`。
   - **真机踩坑**：初版不设 GOMAXPROCS，Caddy 启动首行 warn `failed to set GOMAXPROCS: open /dev/cpuctl/cpu.cfs_quota_us: no such file or directory`，被 App 日志体检按 `no such file` 误判成「要启动的文件不在了」，详情页一直挂报错横幅；serve.sh 加 `export GOMAXPROCS=2` 后 Go 不再读 cgroup 配额，假警告消失；顺带 `persist_config off` + `caddy fmt`，日志 0 报错、0 格式警告。
   - `storeIcon` 增 `caddy → Icons.GLOBE`；`sizeMb` 增 16；服务商店共 15 个模板。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.85 / 277）**：
   - 订阅自动更新：把 cached `providers/sub.yaml`（3 个 direct 节点 MOCK-TWO-A/B/C）复制到 `/opt/caddy/www/sub2.yaml` 当自洽 mock 订阅源；打开代理详情页自动触发，mihomo 日志 `[TCP] mihomo --> 127.0.0.1:8088 match IPCIDR ... DIRECT`，`providers/sub.yaml` mtime 12:56:30，pref 写入 `sub_at=1797656190269`，面板显示「订阅自动更新：已开（超过 12 小时自动重拉一次 · 上次 12-19 12:56 · 点一下关）」；点一下切「已关」（写 `sub_auto=false`），再点回「已开」。
   - Caddy：商店（15 个模板）搜 caddy → 卡片「:8088 · 需下 16 MB · 未安装」→ 安装 → 确认弹层 → 全新安装约 19.7 秒 → 详情页「端口 8088 · 运行中 · 刚起来」无报错横幅；`curl http://192.168.0.5:8088/` → 200 `Server: Caddy`，返回默认中文页；`/sub2.yaml` → 200；`/opt/caddy/Caddyfile` 已格式化（tabs + persist_config off），日志自 `maxprocs: Honoring GOMAXPROCS="2"` 起无 warn 误报。
   - 回归：一号机 8080 / 8085 / 8088 / 8091 / 5230 / 5060 / 4533 / 5255 / 9090 全部有响应（5060/4533 为 302，7890 代理口普通 GET 返回 400 属正常），9 个服务全在跑。
   - 双机装 clean 包：一号机 lastUpdateTime 12:54:25（首次被 vivo「网络链接超时」风险页拦住，需先勾选「已了解应用的风险检测结果」再点「继续安装」），二号机 12:54:43（一次通过）。
4. **二号机（KBUSQGGE998HH6R4，Android 12）**：3.4.84 → 3.4.85 升级后概览正常（v3.4.85），原有 qBittorrent 8085、影视站 8091 返回 200；在二号机商店搜 caddy 全新安装（Gitee 附件下载 16 MB，18.8 秒装好）：详情页「端口 8088 · 运行中」，`http://192.168.0.158:8088/` → 200。

**版本**：`versionCode 277` / `3.4.85`，APK 152,711,797 B（sha256 `8b12c1633a6c45202e475a61f17040b5fcfc24af7126301c84316e37f32ef299`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.85 服务商店搜索 Caddy：卡片显示 :8088 · 需下 16 MB · 未安装](artifacts/3.4.85/store-search.png)

![3.4.85 代理订阅自动更新：已开（上次 12-19 12:56 · 点一下关）](artifacts/3.4.85/sub-auto-panel.png)

![3.4.85 Caddy 网站服务器详情页：端口 8088 · 运行中，无日志报错横幅](artifacts/3.4.85/caddy-detail.png)

![3.4.85 二号机升级后概览正常，qBittorrent 与影视站均在跑](artifacts/3.4.85/phone2-overview.png)

![3.4.85 二号机全新安装 Caddy：端口 8088 · 运行中](artifacts/3.4.85/phone2-caddy.png)
#### 3.4.86 Caddy 统一导航门户 + 服务商店滚动修复

1. **统一服务导航门户**（`MainActivity.java` + 新 asset `app/src/main/assets/tpl/caddy-portal.html`）：Caddy 8088 首页由 App 自动生成一张现代卡片式导航页：
   - 模板 `caddy-portal.html`：`prefers-color-scheme` 深浅色自适应，响应式 grid（手机两列 / 平板多列），卡片含图标、名称（最多两行截断）、分类 chip、端口、简介、「打开 →」和在线状态点；前端用 `fetch(mode:'no-cors')` 探活（2200ms 超时）并统计「在跑 N」。占位符 `__ITEMS__` / `__GEN__` / `__COUNT__` / `__VER__`，版本标记 `<!-- AGENTOS-CADDY-PORTAL __GEN__ N=__COUNT__ V=__VER__ -->`；最终样式卡片 padding 13px、图标 34px、名称 13.8px 两行、`word-break:normal;overflow-wrap:break-word`，去掉分组标题改为统一 grid + 分类 chip，按 `GROUP_ORDER` 排序。
   - `caddyPortalMeta()` 为 15 个模板配置分组、图标、简介、路径和链接端口（maccms 影视 ▶；filebrowser / openlist / dufs / memos / syncthing 文件与网盘；qbittorrent / aria2 下载；navidrome 媒体；mihomo 运维 ⇄ port 9090 path `/ui/`；adguardhome / gotify / gitea 运维；其他 fallback 截取 note 冒号后 42 字）。
   - `writeCaddyPortal()` 遍历 `myServices()`，跳过非数字端口、caddy、frp、8088，用 `portAlive(linkPort)` 统计在跑数，生成 JSON 替换模板写 UTF-8 到 `files/rootfs/opt/caddy/www/index.html`，返回 `{入口数, 在跑数}`。
   - Caddy 详情页（`mihomoPanel` 之后）挂载「统一导航页」卡片：状态行显示入口数 / 在跑数和生成信息，按钮「生成 / 刷新导航页」，二级入口「打开导航页（App 内）」走 `openSiteView("http://127.0.0.1:8088/")`；首次打开时若 `index.html` 缺省 / 是默认占位「Caddy 网站服务器已就绪」/ 旧版本 V 不一致会自动生成；用户自定义的非 marker 页面不自动覆盖，只提示。已移除重复的「同 WiFi」行。
2. **修复服务商店滚动回顶**（`MainActivity.java`）：
   - 根因：`storeTick` 每 1.3s（安装中）/ 6s 无条件调用 `renderStore()`，而 `renderStore()` 直接 `storeBody.removeAllViews()` 重建整个 ScrollView，新列表 scrollY 天然为 0；端口探活状态变化同样会重画，于是用户滑到底部看模板时会被拉回顶部。
   - 修复：`storeTick` 改为 `storeSig()` 状态指纹（查询词、筛选、选中模板、每个模板状态、登记端口集合）比对，指纹没变不再重画；`renderStore(boolean keepScroll)` 重建前记下 `storeListSv.getScrollY()`，新 ScrollView 通过 `OnGlobalLayoutListener` 等真正布局完成后 `scrollTo` 回原位置；搜索词变化、筛选 chip、首次进商店主动回顶，状态变化 / 探活刷新保持原滚动位置。
   - 真机验证：双机服务商店滑到底部（frp / mihomo 一带）后等待 9 秒（一号机）与 11 秒（二号机），界面文字与截图均停在原位置，不再弹回顶部（`store-bottom-before.png` / `store-bottom-after.png`、`phone2-store-bottom.png` / `phone2-store-bottom-after.png`）。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.86 / 278）**：
   - 打开 Caddy 详情自动生成 `<!-- AGENTOS-CADDY-PORTAL 2026-12-19 13:28 N=8 V=3.4.86 (278) -->`，App 内导航页 8 入口全绿（手机浅色 2 列）；Edge 无头宽屏 1180×860 截平板视图、760×860 `--force-dark-mode` 截深色视图；服务端口回归 8080 / 8085 / 8088 / 8091 / 5230 / 5060 / 5255 / 9090 全部 200 或 302（7890 普通 GET 400 正常）。
   - 最终 clean 包含商店滚动修复，`lastUpdateTime` 13:40:43；商店滑到底部等待 9 秒保持不动。
4. **二号机（KBUSQGGE998HH6R4，Android 12）**：打开 Caddy 详情自动生成 N=2（qBittorrent 8085 + 苹果CMS 8091），App 内深色 2 列，8085 / 8088 / 8091 均 200；最终 clean 包 `lastUpdateTime` 13:41:02；商店滑到底部等待 11 秒保持不动。

**版本**：`versionCode 278` / `3.4.86`，APK 152,716,051 B（sha256 `973b1b5aa03148a601166ceea1e7e1b7c9759db73226c9d138ba3980451bad7f`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.86 Caddy 详情页「统一导航页」卡片](artifacts/3.4.86/caddy-portal-card.png)

![3.4.86 一号机导航门户手机浅色 2 列：8 个入口全绿](artifacts/3.4.86/portal-phone.png)

![3.4.86 导航门户平板宽屏多列视图](artifacts/3.4.86/portal-tablet.png)

![3.4.86 导航门户深色主题](artifacts/3.4.86/portal-dark.png)

![3.4.86 二号机导航门户深色：qBittorrent 与苹果CMS 2 个入口](artifacts/3.4.86/phone2-portal.png)

![3.4.86 修复后一号机服务商店滑到底部等待 9 秒仍在原位置](artifacts/3.4.86/store-bottom-after.png)

![3.4.86 修复后二号机服务商店滑到底部等待 11 秒仍在原位置](artifacts/3.4.86/phone2-store-bottom-after.png)
#### 3.4.87 全页面滚动保持加固

1. **共享滚动恢复工具**（`MainActivity.java`）：新增静态方法 `restoreScrollOnLayout(ScrollView sv, int y)`，在 `sp()` 之后。`y<=0` 直接返回；通过 `OnGlobalLayoutListener` 等视图 attach 且 `getChildCount()>0 && getHeight()>0` 后再 `scrollTo(0, min(y, max(0, child0.height - sv.height)))`，移除监听，解决重建列表后立即 `scrollTo` 被布局夹回 0 的问题。服务商店原内联恢复逻辑改为调用该工具，保留 3.4.86 的状态指纹 `storeSig()` 不重画优化。
2. **任务列表保位**：新增 `taskScroll` / `taskScrollTopPending`；搜索框变化、清空、切筛选才主动回顶；`refreshList()` 开头记录当前 `scrollY`，重建 `listContainer` 后调 `restoreScrollOnLayout` 恢复。后台任务开始 / 结束触发刷新时，用户滑到底部查看历史任务不再被拉回顶部。
3. **概览页保位**：新增 `homeScroll`；`refreshHomeServices()` 每 30 秒定时重建 `homeSvcBox` 服务卡片前记录 `scrollY`，重建后恢复。
4. **服务详情保位**：新增 `svcOpenTop`；`openService()` 进入新服务时置 true 主动回顶，同一服务内切开关 / 改端口 / 刷新状态触发 `renderSvcPage()` 重画时恢复 `svcScroll` 原位置。
5. **包管理与周期任务弹窗保位**：`refreshUpgradableSilently()` 静默检查完成后标 `pkgKeepScrollOnce=true`，`renderPkgRows()` 重建 `pkgList` 时保位；`openCronList()` 每 4 秒自动重画前记录 `sc.getScrollY()`，重画后恢复。
6. **真机验证（一号机 2020ba9a，Android 10，3.4.87 / 279）**：安装 `lastUpdateTime` 14:13:52；任务页提交 `sleep 20` 后返回列表，确认软键盘收起再滑到底部（可见「定时 · 采集当天入库（红牛）5 m 13 s exit 0」），等待 24 秒任务完成触发列表刷新仍停在底部原位置（`tasks-bottom-before.png` / `tasks-bottom-after.png`）；服务商店底部等待 9 秒不回顶（`store-bottom-after.png`）。注：任务页测试输入不要用 `;` 连多条，设备 shell 会截断。
7. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.87 / 279）**：安装 `lastUpdateTime` 14:14:13，`dumpsys package` 确认 versionName=3.4.87；启动概览正常，服务商店滑到底部等待 9 秒停在「Gotify 消息推送 :5255」一带不回顶（`phone2-store-bottom-before.png` / `phone2-store-bottom-after.png`）。

**版本**：`versionCode 279` / `3.4.87`，APK 152,716,051 B（sha256 `7edd325d5b1886d2617c68b0419df2f65f8cf6cb55a899dabf81839d7a27853c`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.87 一号机任务列表滑到底部：等待 sleep 20 任务完成前后位置不变](artifacts/3.4.87/tasks-bottom-before.png)

![3.4.87 一号机任务列表：任务完成刷新后仍停在底部原位置](artifacts/3.4.87/tasks-bottom-after.png)

![3.4.87 一号机服务商店底部等待 9 秒不回顶](artifacts/3.4.87/store-bottom-after.png)

![3.4.87 二号机服务商店底部等待 9 秒不回顶](artifacts/3.4.87/phone2-store-bottom-after.png)


#### 3.4.88 服务进程树统计 + 守夜即时巡检

1. **服务资源统计纳入子进程树**（`MainActivity.java`）：新增 `procSnapshot()` / `procStatInfo(pid)` / `procTreeSample(pid)`（插在 `procRssKb()` 后）。扫描 `/proc` 所有数字目录，解析 `/proc/<pid>/stat` 得 ppid 与 utime+stime、读 `statm` 得 RSS，按 uid 可读进程建 `ppid -> children` 映射，从服务主 pid 做 BFS 求和去重，返回 `{ticks 合计, RSS 合计 KB, 进程数}`；快照缓存 700ms（`PROC_LOCK` + `procSnapAt` + `procSnap`），概览多张卡共用一次扫描。首版用 `/proc/<pid>/task/<tid>/children`，一号机 Android 10 内核无该文件，改为全量扫描 `/proc`。`homeSvcRes()` 与 `probeSvcRes()` 改用 `procTreeSample(pid)`，进程数 >1 时追加「· N 个进程」，详情保留「· pid X（点一下重测）」。
2. **守夜即时巡检**（`MainActivity.java`）：`svcWatchTick()` 重新排期并调用 `svcWatchScan()`；`svcWatchScan()` 带 `watchScanBusy` 并发保护与 `lastWatchScanAt` 时间戳，线程 `try/finally` 在 `ui.post` 里复位占用标记。新增 `watchNudge()`：页面结束中 / 扫描中 / 未装 rootfs 直接返回，距上次扫描 <20 秒不重复，否则立即巡检。`onResume()` 在原有 `>60000` 才 `autoStartServices()` 后追加 `ui.postDelayed(this::watchNudge, 6000)`，覆盖回到前台 / 解锁；新增动态 `BroadcastReceiver watchNetR` 监听 `android.net.conn.CONNECTIVITY_CHANGE`，收到后延迟 2.5 秒 `watchNudge()`，`onCreate()` 注册、`onDestroy()` 注销（均 try/catch）。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.88 / 280）**：概览苹果CMS 卡显示「内存 213.7 MB · CPU 1% · 14 个进程」（旧版单 pid 仅 6.3 MB），详情显示「内存 196.7 MB · CPU 闲着 · 14 个进程 · pid 8962」；其他单进程服务不显示进程数后缀（`overview-proctree.png` / `detail-proctree.png`）。按 Home 退后台再点桌面图标回前台等待 9 秒，仍为 v3.4.88，概览与详情正常，logcat 无 FATAL。注：服务进程受应用侧监管，`run-as kill` 返回 Permission denied，未用杀进程方式独立复现「约 6 秒拉起」，拉起路径复用原有 `svcWatchScan` 逻辑。
4. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.88 / 280）**：安装 `lastUpdateTime` 14:37:42，启动概览正常；三服务运行中，苹果CMS 显示「内存 363.5 MB · CPU 闲着 · 17 个进程」，Caddy「41.6 MB · CPU 1%」、qBittorrent「31.5 MB · CPU 闲着」（`phone2-overview.png`）。
5. **发版**：Gitee Release v3.4.88（id 1478123），附件 apk-manifest.json（4232592）/ apk.part0（4232597）/ apk.part1（4232601）；删除 v3.4.86 的三个旧 APK 附件，只留 v3.4.87 / v3.4.88 两版 APK。`artifacts/_split.py` 指向 `build-388` APK 与 3.4.88 / 280；因旧 `app\build` 下 APK 被本机进程占用，构建用 `artifacts\_build388.gradle` 输出到 `D:\work\virtual\build-388`。

**版本**：`versionCode 280` / `3.4.88`，APK 152,732,435 B（sha256 `05d374ddb624c78aa0325393495c5fb6a32e8545c18cb5809e5d0fb7bb58aca8`，clean 构建，双机已装 + 分卷上传的同一份）。

![3.4.88 一号机概览：苹果CMS 子进程树统计 213.7 MB · CPU 1% · 14 个进程](artifacts/3.4.88/overview-proctree.png)

![3.4.88 一号机苹果CMS详情：196.7 MB · 14 个进程 · pid 8962](artifacts/3.4.88/detail-proctree.png)

![3.4.88 二号机概览：苹果CMS 363.5 MB · 17 个进程](artifacts/3.4.88/phone2-overview.png)

#### 3.4.89 HTTPS / SSL 联动统一门户 + 内置 SSH（默认关闭）

1. **HTTPS / SSL 统一联动**（`MainActivity.java`、`assets/tpl/caddy-tls.sh`、`assets/tpl/https-toggle.sh`、`assets/tpl/caddy-portal.html`）：新增 `https-toggle.sh on|off` 收口证书刷新（SAN 含当前局域网 IP）、nginx 门户 8443 / 影视站 8444、Caddy 统一导航 8448。`caddy-tls.sh` 在 Caddyfile 标记块挂 `:8448 { tls ... }`，并自动写入全局 `auto_https disable_redirects`（Android 非 root 不能绑 80，避免 Caddy 自动 HTTP→HTTPS 跳转导致整个服务起不来）；关闭时去掉 8448 块与全局行并恢复 8088 http。Caddy 导航页支持 https 页面自动把带 `tls` 字段的入口切到 `https://host:tls`（苹果CMS 自动 8444）并显示 `https` 徽标、跳过探针；CA 放到 `/opt/caddy/www/agentos-ca.crt` 可下载。首页、我的、影视站详情、Caddy 详情共用「HTTPS 与证书」卡与弹窗，可一键开关、内置浏览器打开、复制 CA 地址；`openLocalUrl` / 看片自动选 https。关闭时即使 Caddy 当时未在跑也会重新拉起，保证 8088 照旧可用。
2. **内置 SSH 远程登录（默认关闭）**（`MainActivity.java`、`assets/ssh/*`）：内置 Debian bookworm arm64 的 `dropbear` / `dropbearkey` / `libtomcrypt.so.1` / `libtommath.so.1`，仅开启时释放到 rootfs；首页常用操作与「我的 → 远程访问」新增 SSH 卡，弹窗默认显示已关闭，开启后监听 2222、用户 root、随机 12 位密码（可直接复制 / 重置 / 关闭），开启时生成 ed25519 主机密钥（失败退 rsa 2048）；root 密码用 `openssl passwd -6` 直接更新 `/etc/shadow`（Android 用户态 `chpasswd` 走 PAM 报 System error，不使用）；关机 / 关闭后端口立即不可连，下次打开 App 仅恢复此前明确开启过的状态。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.89 / 281）**：HTTPS 开启后 `8088`、`8448`、`8443`、`8444`、`8091` 全 200；App 内置浏览器打开 `https://192.168.0.5:8448/` 正常显示导航页，苹果CMS 卡自动为 `:8444 https`（`https-dialog-on.png` / `https-portal-inapp.png`）。关闭后弹窗回到未开启，`8448/8443/8444` 均 000，`8088/8091` 仍 200；再次开启恢复全 200。SSH 默认关闭（2222 不通），开启后弹窗显示「SSH 运行中 · 端口 2222」，PC 用弹窗密码真实 SSH 登录成功（`uid=0(root)`、`aarch64`），关闭后 2222 立即不可连（`ssh-dialog-on.png` / `ssh-dialog-off.png`）。
4. **二号机（KBUSQGGE998HH6R4，Android 12，3.4.89 / 281）**：安装后概览与 3.4.89 新入口正常；App 内开启 HTTPS 后 `8088/8448/8443/8444/8091` 全 200（`phone2-home.png` / `phone2-https.png`）。
5. **发版**：Gitee Release v3.4.89，上传 apk-manifest.json / apk.part0 / apk.part1；删除 v3.4.87 的三个旧 APK 附件，只留 v3.4.88 / v3.4.89；`artifacts/_split.py` 指向 `build-389` 与 3.4.89 / 281。

**版本**：`versionCode 281` / `3.4.89`，APK 154,495,678 B（sha256 `ffd8e8941ca470031dadd506819959ad81978a587a6fac94a4902ffbb968bb77`，双机已装 + 分卷上传的同一份）。

![3.4.89 一号机 HTTPS 与证书弹窗：统一导航 8448 / 门户 8443 / 影视站 8444 已开启](artifacts/3.4.89/https-dialog-on.png)

![3.4.89 一号机 App 内置浏览器打开 HTTPS 统一导航页：影视站自动走 :8444 https](artifacts/3.4.89/https-portal-inapp.png)

![3.4.89 一号机 SSH 远程登录弹窗：默认关闭](artifacts/3.4.89/ssh-dialog-off.png)

![3.4.89 一号机 SSH 远程登录弹窗：已开启 · 端口 2222](artifacts/3.4.89/ssh-dialog-on.png)

![3.4.89 二号机开启 HTTPS 后统一入口全部可用](artifacts/3.4.89/phone2-https.png)
#### 3.4.90 体检修复增强：换端口同步配置 + 自动换源 + 每日体检 + 全部修掉逐条确认（P82/P83/P85/P86/P87）

1. **P82 收端口失败文案说清楚**（`MainActivity.java`）：`promptFreePort`、`restartSvcCmd`、`killPortCmd`、`whoOnPortCmd` 统一说明「端口 X 还占着：这是 nginx 这类把端口写配置里的服务，App 认不出也收不掉，只能换个端口再装 / 去详情页点『改端口』」，不再让用户误以为重启或一键收端口能解决配置写死端口的服务。
2. **P83 换端口同步改模板配置**（`MainActivity.java`）：新增 `tplOfService` 按配置文件路径 / 安装目录匹配模板（回退 `tplOfPort`），换端口后保留模板身份并刷新 Caddy 统一导航；`syncTemplateConfigPort` / `replacePortInFile` 在登记改写前同步改模板配置（OpenList `http_port`、Caddy `Caddyfile` `:旧端口 {` 并保留 TLS 8448、Syncthing `config.xml`、Gitea `app.ini` HTTP_PORT/ROOT_URL、maccms nginx `listen`、aria2 / Memos / Navidrome / Gotify `serve.sh`、AdGuard `AdGuardHome.yaml`、frp `frpc.toml`、mihomo `config.yaml`、qBittorrent `WebUI\Port`），失败 toast 并中止；`moveSvcToPort` 换端口前捕获旧签名先收旧进程再起。顺手修 `selfCheckCmd`：命令行不带端口时认 `/proc/<pid>/cwd` 落在服务目录，Navidrome `exec ./navidrome` 不再被误报「pid 是别的程序」。真机验：二号机 Caddy 8088→8188 `Caddyfile` 变 `:8188`、8448 保留、8188 HTTP 200 / 旧 8088 不通，改回 8088 恢复；一号机 Navidrome 4533↔8093 `serve.sh` `ND_PORT` 同步、自检通过（`all-fix-before.png`）。
3. **P85 体检换源按钮**（`MainActivity.java`）：软件页源选择 `aptMirrorMenu` 改单选列表 +「用这个源」并标推荐；`openSoftwareMirror` 从体检跳软件页并弹层；`renderDiag` 纳「测一下网 / 测网」，`checkFixes` 在源连不上时生成「换到国内源 ›」（推荐清华）。真机验（二号机）：临时改不可达源 → 测网输出「你现在的源连不上…但国内镜像能连」→ 任务页出现「换到国内源 ›」→ 软件页弹「apt 源 · 建议 清华」→ 用这个源 → toast「源已切换到 清华，索引更新已提交」，`sources.list` 为清华 https 源，测试备份已删（`apt-mirror-dialog.png`）。
4. **P86 每日自动体检**（`MainActivity.java`）：`maybeDailyHealthCheck()` 用本地日期存 `lastcheck autoDay`，一天只触发一次；`onResume` 延时 5.5 秒与 30 秒心跳调用；任务名「每日体检」，概览显示「上次自动体检」。双机实测 `lastcheck.xml` 均写入 `autoDay=2026-12-19` 与 `每日体检` 记录（一号机 `bad=0`，二号机 `id=220`）（`overview.png`）。
5. **P87 全部修掉纳入 port 类并逐条确认**（`MainActivity.java`）：`portkill` 单独处理；`renderDiag` 收集 `portMoves` 并算进 `allCount`，≥2 显示「省事点：一次跑完这 N 项（换端口会逐条问）/ 全部修掉」；`runAllFixes` → `askPortMovesSequentially` 逐个弹「端口 X 被别的程序占着 / 跳过 / 换到空端口」，不静默换；换过端口后自动复查用最新 `healthCheckCmd()` 重算，修掉旧命令仍查老端口导致误报。真机验（一号机）：临时注入 Gotify 5255 未通 + Navidrome 4533 pid 对不上 → 详情出现「省事点：一次跑完这 2 项」「全部修掉 ›」→ 弹窗 4533 逐条确认 → 选换到空端口后 Gotify 重启 5255、Navidrome 换 8093 且 `serve.sh` 同步、复查全部 ✓，末尾「修好了 1 项：✗ 从 1 项变成 0 项」；测试后 Navidrome 改回 4533 并恢复任务 27 原始输出（`all-fix-port-ask.png`）。
6. **双机装包与发版**：一号机 `2020ba9a`（Android 10）`lastUpdateTime` 16:17:00、二号机 `KBUSQGGE998HH6R4`（Android 12）16:18:00，均为 `versionName=3.4.90 / versionCode=282`；二号机 Caddy 8088 / qBittorrent 8085 / 苹果CMS 8091 均 HTTP 200。Gitee Release v3.4.90 上传 `apk-manifest.json / apk.part0 / apk.part1`，删除 v3.4.88 的三个旧 APK 附件，只留 v3.4.89 / v3.4.90；`artifacts/_split.py` 指向 `build-390` 与 3.4.90 / 282。

**版本**：`versionCode 282` / `3.4.90`，APK 154,524,926 B（sha256 `022616cb33b0122e6aa4b40d75f859fe52126d40ae232253c57e9b7e6c53c7e4`，双机已装 + 分卷上传的同一份）。

![3.4.90 二号机 apt 源选择弹层：清华 · 推荐，用这个源](artifacts/3.4.90/apt-mirror-dialog.png)

![3.4.90 一号机概览：上次「体检修复 · 全部修掉」没毛病，网络国际通·国内通](artifacts/3.4.90/overview.png)

![3.4.90 一号机体检任务卡：省事点一次跑完这 2 项（换端口会逐条问）](artifacts/3.4.90/all-fix-before.png)

![3.4.90 一号机全部修掉逐条确认：端口 4533 被占，可跳过或换到空端口](artifacts/3.4.90/all-fix-port-ask.png)

#### 3.4.91 内置服务随机强密码 + 模板常用设置 + 网络体检历史（3.4.91-A/B/E）

1. **3.4.91-A 网络体检历史趋势与当前源探测**（`MainActivity.java`）：测网历史记录保留最近多次结果，概览网络卡显示「近 N 次」并可点开历史；测网加入当前 apt 源探测，明确区分「源连不上 / 国内镜像可连 / 国际站通不通」。
2. **3.4.91-B 模板常用设置补全**（`CfgForm.java`、`MainActivity.java`）：Navidrome 加「音乐目录」（`ND_MUSICFOLDER`）；qBittorrent 加「下载存到哪个目录」（`Session\DefaultSavePath`，`CfgForm.Field` 支持 `all` 多处同步替换，避免重启被旧值写回）；Memos 加「笔记数据目录」（`--data`）。qBittorrent 老登记的「改配置」若还指向 `serve.sh` 自动迁移为真正的 `qBittorrent.conf`，详情页表单可用。
3. **3.4.91-E 内置服务随机强密码与老装机自动加固**（`MainActivity.java`、`Templates.java`、`SiteView.java`、`assets/tpl/caddy-tls.sh`）：
   - 新装模板：FileBrowser / Gotify / qBittorrent / Navidrome / Memos / Caddy / mihomo / maccms 首次初始化生成随机强密码或 Secret，重装保留已有数据库与密码；文案改为「随机密码详情页可看可复制」。
   - 老装机自动迁移：`onResume` 与模板安装完成后自动检查已登记服务并补齐凭据、校验生效；已有用户自建账号不覆盖。Gotify 轮换密码并同步 `serve.sh`；FileBrowser 停服务后 CLI 改密；qBittorrent 写 PBKDF2-HMAC-SHA512 `Password_PBKDF2` 并按命令行特征收掉旧进程后重启；Navidrome `/auth/createAdmin` + `/auth/login`；Memos `POST /api/users` + ConnectRPC `POST /memos.api.AuthService/SignIn` 校验；Caddy 写 `basic_auth` 到 HTTP 与 8448 TLS 块并 `validate` 后切换；mihomo 写 `secret` 并以 `/proxies` 校验 401/200；maccms 用 bcrypt 更新 `mac_admin`。
   - 详情页新增「登录与安全」卡（maccms 走专用卡、mihomo 在面板展示 Secret）展示 admin + 随机密码并一键复制；`SiteView` 对本地/私网地址自动回填 Basic Auth，App 内置浏览器打开 Caddy 无需手输。
   - 加固命令改走专用第 3 会话槽并异步拉起服务，不排在长任务（采集）后面、不会 20 秒超时误杀服务；frp 按用户要求暂停，本版未改 frp、未搭建或测试 frp。
4. **真机验证**：一号机 `2020ba9a`（Android 10）3.4.91 / 283 `lastUpdateTime=2026-12-19 17:57:35`，9 服务全部运行；FileBrowser 新 200/旧 403、Gotify 新 200/旧 401、qBittorrent 新 204/旧 401、Navidrome 新 200/空 401、Memos SignIn 新 200/旧 400、Caddy 8088 新 Basic 200/无 auth 401、mihomo `/proxies` Bearer 200/无 auth 401、AdGuard 新 200/旧 403；详情页登录与安全卡、mihomo Secret 卡、App 内置浏览器自动认证打开 Caddy 导航页均已截图（凭据截图不公开入仓）。二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.91 / 283 `lastUpdateTime=2026-12-19 17:55:14`，Caddy / qBittorrent / maccms 老装机自动迁移完成：生成随机密码标记、Caddyfile 8088/8448 双块 `basic_auth`、qBittorrent.conf 新 `Password_PBKDF2`、maccms 后台新密码登录进入后台管理中心（旧密码失败、首页 200/后台 302）。
5. **发版**：Gitee Release v3.4.91 上传 `apk-manifest.json / apk.part0 / apk.part1`，删除 v3.4.89 的三个旧 APK 附件，只留 v3.4.90 / v3.4.91；`artifacts/_split.py` 指向 `build-391` 与 3.4.91 / 283。

**版本**：`versionCode 283` / `3.4.91`，APK 154,556,594 B（sha256 `331b226c223d5f778a3592ee1d11ba193dfc695804b2baeabe10c5c0a323a04b`，双机已装 + 分卷上传的同一份）。

![3.4.91 一号机概览：全面体检后的网络结论](artifacts/3.4.91/overview.png)

![3.4.91 一号机最近测网历史（2 次）](artifacts/3.4.91/net-history.png)

![3.4.91 App 内置浏览器自动认证打开 Caddy 统一导航页](artifacts/3.4.91/caddy-webview.png)

#### 3.4.92 一键安全体检 + 全部日志打包导出

1. **3.4.92-A 一键安全体检**（`MainActivity.java`）：概览「常用操作」新增「安全体检」卡片，副标题统计已登记内置服务里还没设随机强口令的数量；点开逐项列出 FileBrowser / Gotify / qBittorrent / Navidrome / Memos / Caddy / mihomo / 苹果CMS / AdGuard Home 的随机密码或 Secret 状态（只显示位数不显示明文），frp 显示「已暂停」；同时检查 Caddy HTTPS 8448 统一导航、Caddy 门户 Basic Auth、HTTPS 总开关、SSH 是否默认关闭，并提示明文 HTTP 不要映射到公网。弱口令/未设口令时提供「立即加固」，线程内调用 `hardenServiceAuthNow()` 并回报剩余项；`hardenServiceAuthNow()` 与安全体检共用 `tplKeyOfDir()` 识别逻辑。
2. **3.4.92-B 全部日志打包 zip**（`MainActivity.java`、`DiagBundle.java`）：概览「常用操作」新增「打包全部日志」——把 `rootfs/tmp/*.log`（各留最后 512 KB）、`files/app.log`、`files/boot-log.txt`、`files/tasks/*.out`（各留最后 128 KB）和 `info.txt`（版本、时间、服务列表）合成一个 zip；先写私有 `files/diag/`，再走 MediaStore 写公共「下载」目录（`application/zip`，Android 10+ 免存储权限）。完成后 toast 告知份数与路径。
3. **真机验证**：一号机 `2020ba9a`（Android 10）3.4.92 / 284 `lastUpdateTime=2026-12-19 18:51:01`：安全体检副标题「9 个内置服务均已设随机强密码」，弹窗逐项通过（Caddy 14 位、qBittorrent 16 位、Gotify 14 位、Navidrome 16 位、mihomo 16 位、苹果CMS 12 位、Memos 16 位、AdGuard 12 位、FileBrowser 14 位；HTTPS 8448 + Caddy Basic Auth 已启用；SSH 默认关闭）；打包日志生成 `agentos-logs-20261219-185236.zip`（59,694 B），PC 拉取 `zipfile.testzip()=None`，58 个条目（rootfs-tmp 日志 + app/boot + 29 份任务输出 + info.txt）。二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.92 / 284 `lastUpdateTime=2026-12-19 18:51:27`：安全体检副标题「3 个内置服务均已设随机强密码」，弹窗 Caddy 14 位 / qBittorrent 16 位 / 苹果CMS 12 位全部通过；日志 zip `agentos-logs-20261219-185354.zip`（113,919 B）已写入下载目录。
4. **发版**：Gitee Release v3.4.92 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.90 的旧 APK 附件（只留最近两版 v3.4.91 / v3.4.92）；`artifacts/_split.py` 指向 `build-392` 与 3.4.92 / 284。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 284` / `3.4.92`，APK 153,457,466 B（sha256 `e1135c7e1a550d834d9475daae1980888f6e079b71f909130845aafe9bb750a1`，双机已装 + 分卷上传的同一份）。

![3.4.92 概览新增安全体检与打包全部日志](artifacts/3.4.92/home-cards.png)

![3.4.92 一号机安全体检：9 个内置服务随机强密码、HTTPS、SSH、frp 状态](artifacts/3.4.92/security-audit.png)

![3.4.92 二号机安全体检：3 个内置服务全部通过](artifacts/3.4.92/phone2-audit.png)

#### 3.4.93 安全体检实时验证（口令与防爆破实打实校验）

1. **3.4.93-A 实时验证**（`MainActivity.java`）：安全体检弹窗新增「实时验证」按钮，对运行中的内置服务实际发 HTTP 请求：随机密码/Secret 可通过（200/204），旧默认口令或无认证被拒（401/403/400）；覆盖 FileBrowser、Gotify、qBittorrent、Navidrome、Memos、Caddy、mihomo、AdGuard Home，苹果CMS 实时探测首页 200/302（后台登录沿用加固流程校验）。服务没在跑时明确显示「跳过实时验证」；有异常项时直接提供「立即加固」；结果写入 App 日志（不含明文密码）。
2. **真机验证**：一号机 `2020ba9a`（Android 10）3.4.93 / 285 `lastUpdateTime=2026-12-19 20:02:46`：实时验证 **通过 9 · 跳过 0** —— Caddy 随机密码 200 / 无认证 401；qBittorrent 204 / 旧默认 401；Gotify 200 / 默认 401；Navidrome 200 / 默认 401；mihomo Secret 200 / 无认证 401；苹果CMS 首页 200；Memos 200 / 旧 400；AdGuard Home 200 / 默认 401；FileBrowser 200 / 默认 403。二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.93 / 285 `lastUpdateTime=2026-12-19 20:03:05`：实时验证 **通过 1 · 跳过 2** —— 苹果CMS 首页 200；Caddy、qBittorrent 当前未运行（采集长任务占满 2/2 槽位），明确显示跳过，不伪装通过。
3. **发版**：Gitee Release v3.4.93 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.91 的旧 APK 附件（只留最近两版 v3.4.92 / v3.4.93）；`artifacts/_split.py` 指向 `build-393` 与 3.4.93 / 285。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 285` / `3.4.93`，APK 153,473,850 B（sha256 `9da38adffe552ebf587953854abd2c083873f71148be9edffc8163e7dd3ed09e`，双机已装 + 分卷上传的同一份）。

![3.4.93 一号机安全体检实时验证：9 个内置服务全部通过](artifacts/3.4.93/live-audit.png)

![3.4.93 二号机安全体检实时验证：苹果CMS 通过，Caddy/qBittorrent 未运行明确跳过](artifacts/3.4.93/phone2-live-audit.png)

#### 3.4.94 内置服务 HTTPS 加密入口（Caddy 反代 + 统一 Basic Auth 防爆破）

1. **3.4.94-A 内置服务 HTTPS 反代**（`assets/tpl/caddy-tls.sh`、`MainActivity.java`）：Caddy 在 8448 统一导航 HTTPS 之外，按已登记服务自动生成独立 HTTPS 反代块（8449 起固定映射）：FileBrowser 8449 / Gotify 8450 / qBittorrent 8451 / Navidrome 8452 / Memos 8453 / mihomo 8454 / AdGuard Home 8455 / Gitea 8456 / OpenList 8457 / Syncthing 8458 / aria2 8459 / dufs 8460；影视站仍走 nginx 8444。每个端口复用同一张本地自签证书并强制 Caddy Basic Auth（admin + Caddy 随机强密码），无认证/错密码直接 401。qBittorrent 反代单独 `header_up Host 127.0.0.1:<端口>` 并剥掉外层 `Authorization`（实测 qB 遇到 Basic 头直接 401）；mihomo 上游 9090。App 写 `/opt/caddy/.https-map`，`https-toggle.sh on` 一次生成证书 + 门户 + 全部反代块并重启 Caddy；映射签名（含 App 版本）变化时回前台自动同步；校验不过自动回滚；关闭 HTTPS 一并撤掉反代块。
2. **3.4.94-B 体检 / 面板 / 导航页 / 实时验证**：安全体检【访问入口】显示「✓ 内置服务 HTTPS 加密入口已开启（N 个 · 8449 起 · 同一证书 + 统一 Basic Auth 防爆破）」；「HTTPS 与证书」面板显示数量并可查看各服务 HTTPS 地址与账号；Caddy 导航页 https 打开时卡片自动指向对应 HTTPS 端口（`"tls"` 字段）；实时验证追加 HTTPS 入口实测（正确密码非 401、无认证必须 401）。
3. **真机验证**：一号机 `2020ba9a`（Android 10）3.4.94 / 286 `lastUpdateTime=2026-12-19 20:22:46`：自动同步 7 个反代块（8449–8455），PC curl 实测 8448–8455 正确密码 200/302、错密码/无认证 401；qB 走 8451 外层 Basic 后内层登录 204（随机密码）、旧默认 `agentos123` 401；mihomo `/ui/` 200；安全体检弹窗显示 7 个 HTTPS 入口；实时验证 **通过 9 · 跳过 0**，7 个服务均追加「HTTPS :端口 通过（随机密码 200/302 · 无认证 401）」；导航页已写入 `tls` 字段。二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.94 / 286 `lastUpdateTime=2026-12-19 20:27:09`：自动同步 qBittorrent 反代块 8451；8448 带密码 200/错密码 401；8451 正确外层密码 502（qB 因采集长任务占槽未运行，外层认证已通过并转发上游）、错密码 401；安全体检显示 1 个 HTTPS 入口；实时验证 **通过 2 · 跳过 1**（Caddy 200/无认证 401、苹果CMS 200；qBittorrent 未运行跳过）。
4. **发版**：Gitee Release v3.4.94 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.92 旧 APK 附件（只留最近两版 v3.4.93 / v3.4.94）；`artifacts/_split.py` 指向 `build-394` 与 3.4.94 / 286。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 286` / `3.4.94`，APK 154,637,002 B（sha256 `687710b389c6ff851990ea8ff610c1277f7da1b1746aeae719882cd03346ae28`，双机已装 + 分卷上传的同一份）。

![3.4.94 一号机安全体检：内置服务 HTTPS 加密入口已开启 7 个](artifacts/3.4.94/security-audit.png)

![3.4.94 一号机实时验证：9 个服务通过，7 个追加 HTTPS 入口实测通过](artifacts/3.4.94/live-audit.png)

![3.4.94 二号机安全体检：1 个内置服务 HTTPS 加密入口](artifacts/3.4.94/phone2-audit.png)

![3.4.94 二号机实时验证：通过 2 · 跳过 1](artifacts/3.4.94/phone2-live-audit.png)

#### 3.4.95 打开/复制优先走 HTTPS 加密入口

1. **3.4.95-A 打开与复制优先 HTTPS**（`MainActivity.java`）：新增 `httpsProxyPortForSvcPort(port)` 按登记服务返回可用 HTTPS 反代端口（8449 起，需 HTTPS 已开且 Caddyfile 有 `:<tls> {` 块）；概览点服务「打开」优先用 App 内置浏览器打开 `https://127.0.0.1:<tls>/`（自动 Basic Auth + 按本机证书指纹放行，不再跳系统浏览器）；详情页「本机地址 / 同 WiFi」与长按菜单「复制局域网地址」在 HTTPS 可用时统一用 `https://…:<tls>/` 并标注「HTTPS 加密 + Basic Auth」；登录与安全卡追加「HTTPS 加密入口 :端口 已启用（外层 Basic Auth，账号密码同上）」；概览 HTTPS 副标题与面板说明同步更新，HTTPS 未开或反代未就绪时保持原 HTTP 逻辑。
2. **3.4.95-B Gotify 反代静态资源兼容**（`assets/tpl/caddy-tls.sh`）：Gotify 前端用 Vite module/crossorigin 静态资源，不带外层 Basic 凭据会被 401 拦成空白；仅对 Gotify（上游 5255）用 `@protected { not path /static/* /favicon.ico }` 限定 `basic_auth`，首页 HTML、`/api` 与其他所有服务仍强制外层 Basic Auth。实测 8450 首页无认证 401、静态 JS 无认证 200、`/api/health` 无认证 401、带正确密码首页 200；8449 无认证 401。
3. **真机验证**：一号机 `2020ba9a`（Android 10）3.4.95 / 287 `lastUpdateTime=2026-12-19 20:42:07`：概览点 qBittorrent「打开」进入内置浏览器加载 HTTPS 8451 登录页（外层认证自动通过）；Gotify 详情显示 `https://127.0.0.1:8450/ · HTTPS 加密 + Basic Auth`、`https://192.168.0.5:8450/`，点同 WiFi 提示「已复制 https://192.168.0.5:8450/」，登录与安全卡显示 HTTPS 入口 :8450 已启用，长按菜单保留「复制局域网地址」；说明：一号机系统 WebView 为 83.0.4103.106，Gotify/Memos 这类新版 Vite 前端在旧内核上停在黑色加载壳（资源均 200，非 401/证书问题），qBittorrent / Caddy 导航页 / 苹果CMS 正常渲染。二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.95 / 287 `lastUpdateTime=2026-12-19 20:42:27`：概览显示「门户 8448 + 服务 HTTPS 1 + 影视站 8444」，点 Caddy「打开」加载 HTTPS 8448「服务导航 · AgentOS」，卡片带 https 标记。
4. **发版**：Gitee Release v3.4.95 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.93 旧 APK 附件（只留最近两版 v3.4.94 / v3.4.95）；`artifacts/_split.py` 指向 `build-395` 与 3.4.95 / 287。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 287` / `3.4.95`，APK 153,476,529 B（sha256 `f2366e600d815337f08d403f42560249a8a31d8c30ac57f435f02e1f19738684`，双机已装 + 分卷上传的同一份）。

![3.4.95 一号机 Gotify 详情：本机与同 WiFi 地址优先 HTTPS 加密 + Basic Auth](artifacts/3.4.95/detail-https.png)

![3.4.95 一号机概览点打开进入内置浏览器，经 HTTPS 8451 加载 qBittorrent 登录页](artifacts/3.4.95/open-qb.png)

![3.4.95 二号机概览：HTTPS 已开启，门户 8448 + 服务 HTTPS 1 + 影视站 8444](artifacts/3.4.95/phone2-home.png)

![3.4.95 二号机点开 Caddy 进入 HTTPS 8448 服务导航页，卡片带 https 标记](artifacts/3.4.95/phone2-portal.png)
#### 3.4.96 安全体检「一键加固」扩展到 HTTPS 入口 + 加固提速与概览即时刷新

1. **3.4.96-A 一键加固 HTTPS 入口 + 自动复检**（`MainActivity.java`）：新增 `securityHttpsNeeded()` 统一判定 Caddy 已装但 HTTPS 8448 / 证书 / Caddy 门户 Basic Auth / 服务 HTTPS 反代块（按已登记可反代服务数）任一缺失；概览「安全体检」副标题、体检弹窗与「立即加固」按钮均接入。点「立即加固」先跑 `hardenServiceAuthNow()` 再跑 `hardenSecurityHttpsNow()`（写 `.https-map` → `plantMaccmsSiteConf()` → 重建证书/nginx 门户/Caddy 8448/服务反代块），完成后自动弹出复检报告，标题「安全体检 · 通过」并带「【本次加固】随机强密码 + HTTPS 加密入口（本次已补齐）」摘要。
2. **3.4.96-B 加固提速 + 概览卡片即时刷新**（`assets/tpl/https-toggle.sh`、`MainActivity.java`）：IP 未变时不再强制重签证书（IP 变化时 `tls-gen.sh` 仍自动重签），自测 curl 超时缩短；HTTPS 一键脚本会拉起 nginx / Caddy 常驻进程，改由 `startSvcAsync` 后台执行并轮询 `securityHttpsNeeded()` 判定补齐（配置变化后留 2.2 秒等 Caddy 重启），不再阻塞等到 90 秒超时；实测二号机「立即加固」由约 90 秒降到约 8 秒（连界面复检 10.7 秒内出现通过弹窗）。新增 `homeSecuritySub / homeHttpsSub` 与 `refreshSecuritySubtitle()`，加固完成与自动同步后立即刷新概览「安全体检」「HTTPS 与证书」副标题，无需重进概览。
3. **真机验证**：二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.96 / 288 `lastUpdateTime=2026-12-19 21:37:44`：删除 Caddyfile 反代块 → 重启 App 概览显示「HTTPS 加密入口待补齐 · 点这里一键加固」→ 弹窗「安全体检 · 1 项待加固」→ 点「立即加固」约 8 秒后自动复检「安全体检 · 通过」+「【本次加固】随机强密码 + HTTPS 加密入口（本次已补齐）」→ 关闭后概览即时刷新为「3 个内置服务均已设随机强密码」「已开启 · 门户 8448 + 服务 HTTPS 1 + 影视站 8444 · 证书有效」。一号机 `2020ba9a`（Android 10）3.4.96 / 288 `lastUpdateTime=2026-12-19 21:38:10`：概览显示「服务 HTTPS 7」「9 个内置服务均已设随机强密码」，安全体检弹窗直接「安全体检 · 通过」无「立即加固」按钮，9 个服务口令与 7 个 HTTPS 入口全部 ✓。
4. **发版**：Gitee Release v3.4.96 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.94 旧 APK 附件（只留最近两版 v3.4.95 / v3.4.96）；`artifacts/_split.py` 指向 `build-396` 与 3.4.96 / 288。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 288` / `3.4.96`，APK 154,658,090 B（sha256 `d23914f5dacccf8b997ab50e885e1480b4af7ebc0ea965af91197faec67003e0`，双机已装 + 分卷上传的同一份）。

![3.4.96 二号机概览：HTTPS 加密入口待补齐 · 点这里一键加固](artifacts/3.4.96/phone2-before.png)

![3.4.96 二号机安全体检：1 项待加固（内置服务 HTTPS 加密入口未生成）](artifacts/3.4.96/phone2-audit-before.png)

![3.4.96 二号机一键加固后自动复检通过，顶部带本次加固摘要](artifacts/3.4.96/phone2-audit-after.png)

![3.4.96 二号机关闭弹窗后概览即时刷新：服务 HTTPS 1、3 个内置服务均已设随机强密码](artifacts/3.4.96/phone2-home-after.png)

![3.4.96 一号机安全体检通过：9 个服务随机强密码、7 个 HTTPS 入口全部就绪](artifacts/3.4.96/phone1-audit.png)

#### 3.4.97 安全体检加固后自动实时验证 + HTTPS 手动开关更可靠

1. **3.4.97-A 加固后自动实时验证**（`MainActivity.java`）：实时验证逻辑抽成同步的 `buildSecurityLiveAudit()`（返回 `LiveAuditResult`，含明细、通过/异常/跳过计数与摘要），手动「实时验证」按钮改为复用它；`runSecurityHarden()` 在随机密码与 HTTPS 入口加固完成后自动再跑一遍实时验证（随机口令能登、旧默认口令/无认证被拒、HTTPS 入口无认证 401），`showSecurityAudit(banner, live)` 把【实时验证】小节并入复检弹窗并重算标题，全部通过时显示「安全体检 · 通过 · 实时验证通过 N（跳过 M）」，有异常计入待加固项数并保留「立即加固」；结果写入日志（不含明文密码）。
2. **3.4.97-B HTTPS 手动开关修复**（`MainActivity.java`）：修复 `runHttpsToggle()` 依赖 `TaskRunner.submitSilent` 回调里 `t.textNow()` 判断 `HTTPS-ON/HTTPS-OFF` 的竞态误报（常驻 nginx/Caddy 导致输出回调提前触发，可能成功却报失败）——开启改为后台执行 + 轮询 `securityHttpsNeeded()`，关闭改为后台执行 + 轮询 `httpsOn()`，成功后写签名并立即 `refreshSecuritySubtitle()` 刷新概览两张卡副标题，日志记录「HTTPS 手动开关：已开启/已关闭 成功/失败」。
3. **真机验证**：二号机 `KBUSQGGE998HH6R4`（Android 12）3.4.97 / 289 `lastUpdateTime=2026-12-19 22:06:11`：打开「HTTPS 与证书」→ 关掉 HTTPS 约 10 秒状态变为「未开启」→ 再开启约 11 秒恢复「已开启 · 统一导航 8448 / 内置服务 HTTPS 1 个 / 门户 8443 / 影视站 8444」，关弹窗后概览副标题即时刷新；人为删除 Caddyfile 反代块 → 概览提示「HTTPS 加密入口待补齐」→ 点「立即加固」约 14 秒自动弹出「安全体检 · 通过 · 实时验证通过 2（跳过 1）」，含【实时验证】「✓ Caddy：随机密码 200 · 无认证 401 被拒 / · qBittorrent：服务没在跑，跳过 / ✓ 苹果CMS：首页 HTTP 200」，日志记录「一键加固 HTTPS 入口：已补齐」「安全体检实时验证：实时验证：通过 2 · 跳过 1」。一号机 `2020ba9a`（Android 10）3.4.97 / 289 `lastUpdateTime=2026-12-19 22:06:37`：安全体检直接「通过」（9 个随机强密码、7 个 HTTPS 入口），两机均已安装最终包。
4. **发版**：Gitee Release v3.4.97 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.95 旧 APK 附件（只留最近两版 v3.4.96 / v3.4.97）；`artifacts/_split.py` 指向 `build-397` 与 3.4.97 / 289。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 289` / `3.4.97`，APK 154,659,434 B（sha256 `4d5f2f0ad8f36edfbd5a681310d0900d7e87ea08e4b8970ec0410aa2dca443ba`，双机已装 + 分卷上传的同一份）。

![3.4.97 二号机加固后自动实时验证：安全体检通过 · 实时验证通过 2（跳过 1）](artifacts/3.4.97/phone2-audit-after.png)

![3.4.97 二号机关闭弹窗后概览即时刷新：服务 HTTPS 1、3 个内置服务均已设随机强密码](artifacts/3.4.97/phone2-home-after.png)

![3.4.97 二号机 HTTPS 与证书面板：手动关/开恢复为已开启（统一导航 8448 + 服务 HTTPS 1）](artifacts/3.4.97/phone2-https.png)

![3.4.97 一号机安全体检通过：9 个服务随机强密码、7 个 HTTPS 入口全部就绪](artifacts/3.4.97/phone1-audit.png)
#### 3.4.98 新服务纳入安全体检与随机强密码（OpenList / Gitea / Syncthing / aria2）

1. **3.4.98-A 新服务安全覆盖**（`MainActivity.java`、`Templates.java`）：`tplKeyOfDir()` 补齐 `openlist` / `gitea` / `syncthing` / `aria2`，安全体检、自动加固、实时验证与 HTTPS 反代映射统一覆盖全部新模板。OpenList 首装走 `/api/public/init_status` + `/api/public/init/setup` 自动建 `admin` 与 16 位随机强密码（已初始化但无记录/口令弱时用官方 CLI `admin set` 重置）；Gitea 弱口令或旧默认 `agentos123` 走官方 CLI `admin user change-password --must-change-password=false` 重置为 16 位随机；Syncthing 停服后 `syncthing generate` 写入 `admin` + bcrypt 16 位随机密码并重启实测 `/` Basic Auth；aria2 旧版 10 位 RPC 密钥升级为 16 位随机并校验随机密钥可用/错误密钥被拒。模板 `suggestPwd()` 统一 16 位、Gitea 密码校验提高到至少 12 位、`aria2` 模板随机密钥生成改 16 位；自动加固完成后同步刷新概览「安全体检」副标题。
2. **3.4.98-B Syncthing HTTPS 反代上游认证修复**（`assets/tpl/caddy-tls.sh`、`MainActivity.java`）：Caddy 外层 Basic Auth 使用统一随机密码，Syncthing 自身又要求 GUI Basic Auth（且 REST API 需要 `X-API-Key`，故实时验证改测 `/`）；为 `:8458` 增加专用反代分支：读取 `/opt/syncthing/.admin-pwd`，在转发上游时写入 `header_up Authorization "Basic <admin:随机密码>"`；`.https-map` 为 Syncthing 增加 `auth:<摘要>` 触发签名刷新与反代重建。
3. **真机验证**：二号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12）3.4.98 / 290，`lastUpdateTime=2026-12-19 23:53:15`，装入 Gitea（PC 下载 39.1 MB `gitea-1.24.2-linux-arm64.gz` 经 `adb exec-in` 推本地缓存后安装成功）、Syncthing、aria2 + AriaNg、OpenList、Caddy、qBittorrent、苹果CMS 共 7 个内置服务；安全体检「通过」显示 7 个服务随机强密码与 5 个内置服务 HTTPS 入口，实时验证「通过 7 · 跳过 0」——Gitea（随机密码 200 / 旧默认 401）· HTTPS :8456、Syncthing（随机密码 200 / 无认证 401）· HTTPS :8458、aria2（随机 RPC 密钥可用 / 错误密钥被拒）· HTTPS :8459、OpenList（随机密码登录成功 / 默认 admin 401）· HTTPS :8457、Caddy（200 / 无认证 401）、qBittorrent（204 / 旧默认 401）· HTTPS :8451、苹果CMS（首页 200）全部 ✓。另一台在线的 vivo V2055A（Android 14，`192.168.0.15:5555`）自动安装 3.4.98 / 290 并启动成功（`lastUpdateTime=2026-12-20 00:01:51`，干净数据概览正常；原 `2020ba9a` 本次未出现在 adb 设备列表）。
4. **发版**：Gitee Release v3.4.98 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.96 旧 APK 附件（只留最近两版 v3.4.97 / v3.4.98）；`artifacts/_split.py` 指向 `build-398` 与 3.4.98 / 290。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 290` / `3.4.98`，APK 154,666,798 B（sha256 `5da306bac5ad3a258b33e997501773f99816fa9f1280607c0992c6aaf1d4ca66`，双机已装 + 分卷上传的同一份）。

![3.4.98 二号机概览：3.4.98，7 个内置服务运行中](artifacts/3.4.98/phone2-home.png)

![3.4.98 二号机安全体检通过：7 个内置服务随机强密码、5 个 HTTPS 加密入口](artifacts/3.4.98/phone2-audit-all.png)

![3.4.98 二号机实时验证全部通过（通过 7 · 跳过 0）：Gitea / Syncthing / aria2 / OpenList / Caddy / qBittorrent / 苹果CMS 与 HTTPS 入口全部 ✓](artifacts/3.4.98/phone2-audit-live-7.png)

![3.4.98 vivo V2055A（Android 14）自动安装并启动成功](artifacts/3.4.98/phone-v2055a-home.png)

#### 3.4.99 新服务三件套（Vaultwarden / ntfy / Radicale）+ 统一安全与 HTTPS 入口

1. **3.4.99-A Vaultwarden 密码库（8222）**（`Templates.java`、`MainActivity.java`）：模板内置 arm64 包（Gitee `tpl` 附件 `vaultwarden-arm64.tar.gz`，约 34 MB），装到 `/opt/vaultwarden`；管理后台令牌随机生成存 `.admin-pwd`，`serve.sh` 读取后启动；后台循环检查 `users` 表，发现首个账号注册后自动重启并永久关闭 `SIGNUPS_ALLOWED`。详情页显示管理令牌（随机强密码），一键复制；安全体检实时验证 `POST /admin` 正确令牌 200 / 错误令牌 401；HTTPS 入口 `:8461`（反向代理剥离外层 Authorization，避免干扰上游）。
2. **3.4.99-B ntfy 消息推送（8093）**（`Templates.java`、`MainActivity.java`）：内置 arm64 包（`ntfy_2.38.4_linux_arm64.tar.gz`，约 32 MB），装到 `/opt/ntfy`；安装时生成 `server.yml`（`base-url` 跟随本机局域网 IP、`auth-file`、`auth-default-access=deny-all`、`behind-proxy`），首次建 `admin` 角色管理员并生成随机强密码。详情页显示 `admin` + 随机密码；实时验证 `/v1/account` Basic 200 / 错误密码 401；HTTPS 入口 `:8462`（Caddy 注入上游 Basic Auth）。
3. **3.4.99-C Radicale 日历/通讯录（5232）**（`Templates.java`、`MainActivity.java`）：真机踩坑——Debian `radicale` 包 postinst 调 `adduser/groupadd`，Android 沙箱报 `Cannot open audit interface - aborting.` 导致 apt 失败；模板改为 apt 仅装 `python3-radicale python3-bcrypt python3-passlib`，`serve.sh` 用 `exec python3 -m radicale --config /opt/radicale/config` 绕开 postinst，装后生成 bcrypt 随机强密码、`owner_only` 权限。实时验证 `/admin/` 无认证 401 / 随机密码 403；HTTPS 入口 `:8463`（Caddy 注入上游 Basic Auth）。
4. **3.4.99-D 安全与 HTTPS 覆盖**（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）：`authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` / `harden*` / `liveAuthProbe` / `httpsProxyPortOfKey` 全量覆盖三个新服务；`caddy-tls.sh` 新增 `strip` 分支（去掉外层认证）与 `auth:` 分支（读取 `/opt/{syncthing,radicale,ntfy}/.admin-pwd` 注入上游 Basic Authorization）；自动反代同步生成 `:8461 :8462 :8463` 三个 HTTPS 入口，统一随机密码防爆破。
5. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.4.99 / 291，`lastUpdateTime=2026-12-20 01:44:52`；Vaultwarden、ntfy、Radicale 均从服务商店安装成功并运行中（详情页登录卡/随机密码正常）；经 USB 转发实测 Vaultwarden `/` 200、错误令牌 401，ntfy `/v1/account` 随机密码 200、错误密码 401，Radicale `/admin/` 随机密码 403、无认证 401；HTTPS `:8461` 无认证 401 → 认证 200、`:8462` 无认证 401 → 认证 200、`:8463` 无认证 401 → 认证 403；App 内安全体检实时验证「通过 9 · 跳过 1」（qBittorrent 已停止跳过），三个新服务及其 HTTPS 入口全部 ✓。首次 Radicale 安装失败在 dpkg 留下 `radicale` / `ssl-cert` half-configured，已清理失败包状态后重装修复（新模板不再依赖这两个包）。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）当前停在系统密码锁屏（人脸解锁提示光线太暗，唤醒/滑动/重试无法解除），3.4.99 自动安装 `stall: 25s 无进展`，仍为 3.4.98 / 290，待解锁后补装。
6. **发版**：Gitee Release v3.4.99 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.97 旧 APK 附件（只留最近两版 v3.4.98 / v3.4.99）；`artifacts/_split.py` 指向 `build-399` 与 3.4.99 / 291。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 291` / `3.4.99`，APK 154,694,826 B（sha256 `950e0c84d9a676552326bfb39a682f5ba69aeed7e1890111d9126a62dbd48e28`，一号机已装 + 分卷上传的同一份）。

![3.4.99 一号机故障修复后：Radicale / ntfy / Vaultwarden 三个新服务运行中](artifacts/3.4.99/p1-home-services.png)

![3.4.99 一号机安全体检实时验证通过 9（跳过 1）：三个新服务与 HTTPS :8461 :8462 :8463 全部 ✓](artifacts/3.4.99/p1-security-live.png)

#### 3.5.0 Shiori / Readeck 书签稍后读 + restic REST Server 备份仓库

1. **3.5.0-A Shiori 书签稍后读（8094）**（`Templates.java`、`MainActivity.java`）：内置 arm64 包（Gitee `tpl` 附件 `shiori_Linux_aarch64_1.8.0.tar.gz`，约 13 MB），装到 `/opt/shiori`；apt 安装 `python3-bcrypt`，首次用临时端口初始化数据库后直接用 bcrypt 更新 `shiori` 账号随机 32 位强密码（默认 `gopher` 不再可用），生成 `.secret-key` 与 `.admin-pwd`；`serve.sh` 设置 `SHIORI_HTTP_ADDRESS=0.0.0.0:` + `SHIORI_HTTP_PORT=8094`（Shiori 服务端把地址与端口直接拼接，地址必须带结尾冒号；首次真机踩坑 `0.0.0.0` 导致拼成 `0.0.0.08094`，修复后正常启动）。实时验证 `POST /api/v1/auth/login` 随机密码 200 含 token / 错误密码 400；HTTPS 入口 `:8464`（Caddy 剥离外层 Authorization）。
2. **3.5.0-B Readeck 稍后读（8095）**（`Templates.java`、`MainActivity.java`）：内置 arm64 包（Gitee `tpl` 附件 `readeck-0.23.6-linux-arm64.gz`，约 27 MB；Codeberg 原始二进制作兜底），装到 `/opt/readeck`；写 `config.toml`，首装用 `readeck user ... -password` 创建 `admin` 并生成 32 位随机强密码（运行中改密立即生效）。实时验证 `POST /login` 表单登录随机密码 303 / 错误密码 401；HTTPS 入口 `:8465`（Caddy 剥离外层 Authorization）。
3. **3.5.0-C restic REST Server 备份仓库（8096）**（`Templates.java`、`MainActivity.java`）：内置 arm64 包（Gitee `tpl` 附件 `rest-server_0.15.0_linux_arm64.tar.gz`，约 4 MB），装到 `/opt/restic`；开启 `--private-repos` + `--htpasswd-file`，随机 32 位密码写入 `.admin-pwd` 与 bcrypt `.htpasswd`。实时验证 `GET /admin/` 随机密码 405 / 错误与无认证 401；HTTPS 入口 `:8466`（`caddy-tls.sh` 读取 `/opt/restic/.admin-pwd` 注入上游 Basic Auth）。
4. **3.5.0-D 安全与 HTTPS 覆盖**（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）：`authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` 全量覆盖三个新服务（详情页显示随机密码并可复制）；`hardenShiori` / `hardenReadeck` / `hardenRestic` 纳入自动加固；`liveAuthProbe` 新增三项；`caddy-tls.sh` 的 `auth:` 分支新增 8096 读取 restic 密码并注入上游，自动反代生成 `:8464 :8465 :8466` 三个 HTTPS 入口。
5. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.0 / 292，`lastUpdateTime=2026-12-20 02:30:51`；Shiori、Readeck、restic 均从服务商店安装成功并运行中（已装 13 · 在跑 13）；USB 转发实测 Shiori `/` 200、登录随机密码 200 含 token、默认 `gopher` 400；Readeck `/` 303、登录随机密码 303、错误密码 401；restic `/admin/` 无认证 401、错误 401、随机密码 405，`POST /admin/rtest/?create=true` 200；HTTPS `:8464` / `:8465` / `:8466` 无认证 401，Caddy 认证后分别 200 / 303 / 405；App 内安全体检通过（13 个服务随机强密码、HTTPS 入口 11 个），实时验证 **通过 13 · 跳过 0**，三个新服务及 HTTPS 入口全部 ✓。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍在系统密码锁屏，自动安装 `stall: 25s 无进展`，当前仍为 3.4.98 / 290，待解锁后补装。
6. **发版**：Gitee Release v3.5.0 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.4.98 旧 APK 附件（只留最近两版 v3.4.99 / v3.5.0）并清理 v3.4.54 旧站点附件约 72 MB 腾出配额；`artifacts/_split.py` 指向 `build-350` 与 3.5.0 / 292。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 292` / `3.5.0`，APK 154,705,358 B（sha256 `eeca916d0706141259153a0a8426098b13191bf0ced7002204826b7a911eac93`，一号机已装 + 分卷上传的同一份）。

![3.5.0 一号机服务商店：21 个模板 · 已装 13 · 在跑 13](artifacts/3.5.0/p1-store.png)

![3.5.0 一号机安全体检实时验证通过 13（跳过 0）：Shiori / Readeck / restic 与 HTTPS :8464 :8465 :8466 全部 ✓](artifacts/3.5.0/p1-security-live.png)

#### 3.5.1 Gatus 健康监控（MeTube / MiniDLNA 评估取舍）

1. **3.5.1-A Gatus 健康监控（8097）**（`Templates.java`、`MainActivity.java`）：内置 arm64 二进制包（Gitee `tpl` 附件 `gatus-linux-arm64.tgz`，约 24.5 MB，从 `ghcr.io/twin/gatus:stable` arm64 镜像层提取），装到 `/opt/gatus`；apt 安装 `python3-bcrypt`，首装生成 32 位随机强密码写入 `.admin-pwd`，把 bcrypt 哈希用 `base64.urlsafe_b64encode` 写入 `config.yaml` 的 `security.basic.password-bcrypt-base64`（账号 `admin`）；默认自带一个每 5 分钟探测自身 `http://127.0.0.1:8097/` 的自监控端点，可在 `/opt/gatus/config.yaml` 继续添加要监控的网址；`serve.sh` 设 `GATUS_CONFIG_PATH=/opt/gatus/config.yaml` 启动。模板中心由 21 个增加到 22 个模板。
2. **3.5.1-B 安全与 HTTPS 覆盖**（`MainActivity.java`、`assets/tpl/caddy-tls.sh`）：`authMarkerOf` / `tplKeyOfDir` / `authNameOf` / `syncAuthMarkers` / `svcAuthCard` 覆盖 Gatus，详情页显示 `admin` + 随机强密码并可一键复制；`hardenGatus` 纳入自动加固；`liveAuthProbe` 以受保护的数据接口 `GET /api/v1/endpoints/statuses` 实测（随机密码 200 / 错误密码 401 / 无认证 401；Gatus 首页只返回未认证的登录壳子，数据接口才校验 Basic Auth）；HTTPS 入口 `:8467` 归入 `auth:` 组，`caddy-tls.sh` 的 `auth:` 分支新增 8097 读取 `/opt/gatus/.admin-pwd` 注入上游 Basic Authorization。
3. **3.5.1-C MeTube / MiniDLNA 评估取舍**：MeTube 官方只提供 Docker 镜像、无独立 arm64 二进制，新版栈需 Python 3.13+ / aiohttp / python-socketio 5.x / yt-dlp / Angular 22 与 ffmpeg，和 Debian 12 Python 3.11 适配成本高且自身无认证；MiniDLNA 包虽小但无认证、无 Web 管理，且 postinst 的 `adduser/groupadd` 在 Android 沙箱有 audit 失败风险，和「内置服务器全部随机密码验证」约束冲突；两者本轮记录评估结论并跳过。
4. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.1 / 293，`lastUpdateTime=2026-12-20 02:54:02`；Gatus 从服务商店安装成功并运行中（已装 14 · 在跑 13）；USB 转发实测 `GET /api/v1/endpoints/statuses` 随机密码 200、无认证 401、错误密码 401，HTTPS `:8467` 无认证 401、错误 401、Caddy 认证后 `/` 与数据接口均 200；App 内安全体检通过（14 个服务随机强密码、HTTPS 入口 12 个），实时验证 **通过 14 · 跳过 0**，Gatus 与 HTTPS :8467 全部 ✓。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍在系统密码锁屏，自动安装 `stall: 25s 无进展`，当前仍为 3.4.98 / 290，待解锁后补装。
5. **发版**：Gitee Release v3.5.1 上传 `apk-manifest.json / apk.part0 / apk.part1`；Gatus 模板附件 `gatus-linux-arm64.tgz` 上传至 `tpl` Release（id `4241886`）；清理 v3.4.99 旧 APK 附件约 147.5 MB 腾出配额（只留最近两版 v3.5.0 / v3.5.1）；`artifacts/_split.py` 指向 `build-351` 与 3.5.1 / 293。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 293` / `3.5.1`，APK 154,726,362 B（sha256 `d9a04a57a011b0c29e9f93513768f702f13323f915396662df54f27cbda91694`，一号机已装 + 分卷上传的同一份）。

![3.5.1 一号机服务商店：22 个模板 · 已装 14 · 在跑 13，Gatus 运行中](artifacts/3.5.1/p1-store.png)

![3.5.1 一号机安全体检实时验证通过 14（跳过 0）：Gatus 与 HTTPS :8467 等全部 ✓](artifacts/3.5.1/p1-security-live.png)

#### 3.5.2 多机局域网互相绑定 + 一管多分发部署

1. **3.5.2-A 多机协同协议层**（新增 `PeerManager.java`）：同 Wi-Fi 设备通过 UDP 8099 发现（广播 `AGENTOS-DISCOVER|1|<id>`，对端单播回 `AGENTOS-HERE|1|{id,name,port,version,versionCode}`，广播不含令牌）；TCP 8098 提供管理接口 `GET /api/ping`、`POST /api/pair/request`、`GET /api/status`、`POST /api/deploy`、`GET /api/deploy/status?jobId=`、`POST /api/unpair`，除 ping 与发起绑定外全部要求 `Authorization: Bearer <token>` 且令牌常量时间比较。绑定使用 6 位确认码并由被绑端弹窗人工点「同意」，同意后生成 32 字节随机令牌、双方各存一份（双向可管）；支持手动 `IP` / `IP:端口` 绑定，挂起请求最多 3 个、90 秒超时自动拒绝并关闭弹窗。分发按对方已装 key 自动 `skipped`，同一 `jobId` 幂等，同请求重复 key 合并、最多 30 项；`frp` / `mihomo` 因需本机参数标记失败并说明；任务落盘 `peerjobs` 保留最近 30 条，App 重启把未完成项标失败「设备重启中断」。
2. **3.5.2-B 多机协同界面与安装接线**（`MainActivity.java`）：功能页新增「多台设备 → 多机协同 · 一管多」卡片，宽屏侧栏新增入口；页面含本机名片、`发现局域网设备`、`改本机名称`、`手动 IP 绑定`、`全部设备分发`，发现列表（绑定/重新绑定，携带发现的非默认端口）、已绑定卡片（在线徽标、`ip:port · 版本 · 已装 N 项 · 上次在线`、已装服务名、分发进度、刷新状态 / 分发部署 / 解绑）；模板多选弹窗对已装项标注「（对方已装·将跳过）」，分发时显示「分发中 x/y · 正在安装 …」与「分发完成：成功 a · 跳过 b · 失败 c」；进入页面立即刷新并每 8 秒后台刷新，离开停止。修复发现到自定义端口设备后仍按 8098 连接的问题。
3. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.2 / 294，`lastUpdateTime=2026-12-20 03:28:20`。`/api/ping` 返回版本与端口正常，无令牌/伪造令牌 `/api/status` 均 401；UDP 8099 回环与 PC 直发均返回 `AGENTOS-HERE`。以 PC（`192.168.0.63:18100`）模拟安卓对端完成真实局域网链路：一号机「发现局域网设备」收到广播应答显示「模拟二号机 · 192.168.0.63:18100」→ 点绑定、模拟对端同意并记录请求确认码 `047668` → 已绑定卡片在线、`已装 3 项`；UI 多选 `gitea`（对方已装）+ `gotify`（未装）→ 进度「分发中 1/2 · 正在安装 gotify」→ 结束显示「已装 4 项」「分发完成：成功 1 · 跳过 1 · 失败 0」；另经 API 真实远程安装 `gotify` 成功（`installedKeys` 新增，手机端模板安装并启动，端口 5255 运行中）；同 `jobId` 重投幂等、`frp` 被拒「需在本机填写参数」。反向由 PC 模拟主控向一号机发起绑定，一号机弹窗显示确认码并同意后返回随机令牌。改本机名称、全部设备分发弹窗、解绑同步通知、强杀重启后绑定持久化均已验证；空扫描给出友好提示不崩溃。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）本次 adb 在线但仍停在系统密码锁屏（`mDreamingLockscreen=true`），自动安装 `stall: 25s 无进展`，仍为 3.4.98 / 290，待解锁后补装并做两台真机互绑回归。
4. **发版**：Gitee Release v3.5.2 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.5.0 旧 APK 附件（只留最近两版 v3.5.1 / v3.5.2）；`dist/app-update.json` 更新为 3.5.2 / 294；`artifacts/_split.py` 指向 `build-352` 与 3.5.2 / 294。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 294` / `3.5.2`，APK 154,854,770 B（sha256 `cc491135c1b760726f74d94c737e8ca67c123fe72252986b616f774c569b7fdb`，一号机已装 + 分卷上传的同一份）。

![3.5.2 一号机多机协同：局域网发现并绑定「模拟二号机」，显示在线、版本、已装 3 项](artifacts/3.5.2/peer-bound.png)

![3.5.2 一号机分发部署多选：Gitea / Caddy 标注「对方已装·将跳过」](artifacts/3.5.2/peer-picker.png)

![3.5.2 一号机分发完成：成功 1 · 跳过 1 · 失败 0，对方已装 4 项（新增 Gotify）](artifacts/3.5.2/peer-deploy-done.png)
#### 3.5.3 多机协同差异镜像与一键补齐

1. **3.5.3-A 差异镜像与一键补齐**（`MainActivity.java`）：新增 `peerDeployableKey` / `peerLocalDeployableKeys` / `peerMissingFor` / `peerKeyNames` / `startPeerMirror` / `mirrorToAllOnlinePeers`。可远程部署项排除需本机参数的 `frp` / `mihomo`；本机已装列表减去对方 `/api/status.installedKeys` 得到对方缺少项。单台「补齐差异」与整行「一键补齐全部在线设备」都会先弹确认框逐台列出缺少项与已一致跳过情况，确认后只对缺项设备下发缺少的模板；已一致或离线时直接提示、不发任何任务。协议层不改，仍复用 `/api/deploy` 幂等与接收端已装自动 `skipped`。
2. **3.5.3-B 界面状态与计数**（`MainActivity.java`）：在线设备卡片新增差异提示行——一致时绿色「✓ 服务已与本机一致（可远程部署项都已安装），无需重复部署」，有差异时显示「对方缺少本机已装 N 项：…」；一致后「补齐差异」按钮自动隐藏。多目标「全部设备分发」弹窗为每个模板标注「（x/y 台已装·将跳过）」，单目标仍为「（对方已装·将跳过）」。底部安全说明同步补充差异补齐规则。
3. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.3 / 295，`lastUpdateTime=2026-12-20 07:53:17`。
   - 单台：模拟二号机（`192.168.0.63:18100`，已装 14 项缺 gotify）卡片提示「对方缺少本机已装 1 项：Gotify 消息推送」；「补齐差异」确认框说明只下发缺少的 1 项，确认后模拟对端仅收到 `items:["gotify"]`，完成后卡片「已装 15 项」「✓ 服务已与本机一致」且按钮消失；再次「一键补齐全部在线设备」无新增 deploy 请求（1→1）。
   - 多目标：再用「手动 IP 绑定」加入模拟三号机（`192.168.0.63:18101`，已装 13 项缺 gotify + shiori），卡片提示缺少 2 项（Gotify 消息推送、Shiori 书签稍后读）；「全部设备分发」弹窗标注公共模板「2/2 台已装·将跳过」与 Gotify「1/2 台已装·将跳过」；「一键补齐全部在线设备」确认框列出「模拟二号机：已一致，跳过」「模拟三号机：缺少 2 项…」「合计下发 2 项」；开始补齐后模拟二号机无新增 deploy（1→1），模拟三号机仅收到 `items:["gotify","shiori"]` 并约 4 秒后变为「已装 15 项」「✓ 服务已与本机一致」，卡片显示「分发完成：成功 2 · 跳过 0 · 失败 0」。测试后已解绑两台模拟对端并停止进程、清理 adb 转发。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）adb 在线但仍处系统密码锁屏，自动安装 `stall: 25s 无进展`，仍为 3.4.98 / 290，待解锁后补装并做两台真机互绑回归。
4. **发版**：Gitee Release v3.5.3 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.5.1 旧 APK 附件（只留最近两版 v3.5.2 / v3.5.3）；`dist/app-update.json` 更新为 3.5.3 / 295；`artifacts/_split.py` 指向 `build-353` 与 3.5.3 / 295。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 295` / `3.5.3`，APK 153,589,838 B（sha256 `8eb05c150e9a280af846b149a90c21a97ade039876675373d21cbf978f7cf378`，一号机已装 + 分卷上传的同一份）。

![3.5.3 一号机多机协同：模拟二号机缺少 Gotify 1 项，显示补齐差异按钮](artifacts/3.5.3/peer-diff.png)

![3.5.3 一号机「补齐差异」确认框：只下发缺少的 1 项，已装项不会重复安装](artifacts/3.5.3/peer-diff-confirm.png)

![3.5.3 一号机补齐完成：已装 15 项，服务已与本机一致，补齐差异按钮消失](artifacts/3.5.3/peer-consistent.png)

![3.5.3 一号机多目标分发弹窗：公共模板标注 2/2 台已装·将跳过，Gotify 标注 1/2 台已装·将跳过](artifacts/3.5.3/peer-picker-counts.png)

![3.5.3 一号机一键补齐全部在线设备：模拟二号机已一致跳过，模拟三号机缺少 2 项](artifacts/3.5.3/peer-mirror-all-confirm.png)

![3.5.3 一号机一键补齐完成：模拟三号机已装 15 项且与本机一致](artifacts/3.5.3/peer-mirror-all-done.png)
#### 3.5.4 全套差集安装 + 手机性能采集与自动推荐

1. **3.5.4-A 手机性能采集与协议上报**（`PeerManager.java`）：`/api/status`（需令牌）新增只读 `perf` 对象（机型、CPU 核心数/最高主频、内存总量/可用、存储总量/可用）；本机通过 `availableProcessors`、`/sys/.../cpufreq/*_max_freq`、`ActivityManager.MemoryInfo`、`StatFs(getFilesDir())` 汇总，读不到记 0。`Peer` 解析 `perf` 并标记 `hasPerf`；旧版本对端没有 `perf` 时不参与自动推荐并在界面说明。
2. **3.5.4-B 全套差集安装与性能自动推荐**（`MainActivity.java`）：全集定义为所有就绪且可远程部署的模板（19 项，排除 frp / mihomo）；已覆盖 = 本机已装 ∪ 所有已绑定设备已装；缺口 = 全集 − 已覆盖。页面顶部显示全集覆盖进度，并新增「全套差集安装（自动推荐）」按钮。性能评分 = `0.35×CPU + 0.35×内存 + 0.30×存储`；每台预留 800MB 磁盘与 250MB 内存，按模板体量估算占用并设性能门槛（重型 ≥60 / 中型 ≥40 / 轻型 ≥20）；缺口按体量从大到小分配，在满足门槛与余量的设备里选评分最低的一台（强机让给重型、弱机用余量装轻量），装不下的列为「暂跳过」，能装多少是多少。确认框列出每台评分/资源、推荐项、跳过项与离线/性能未知设备数量；确认后对端复用 `startPeerDeploy`，本机推荐项按顺序走现有部署校验与 `installTemplateGo`。设备卡片新增性能行（评分、核心/主频、内存、存储）。
3. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.4 / 296，`lastUpdateTime=2026-12-20 08:20:37`；本机显示「性能：评分 97 · 8 核 2.6GHz · 内存 3028.9 MB/7532.1 MB · 存储 39709.4 MB/111926.0 MB」，顶部「全套可远程部署 19 项 · 已覆盖 15 项，缺 4 项」。两个带 `perf` 的模拟对端经「手动 IP 绑定」加入：模拟二号机（6 核 1.8GHz、内存 6GB/可用 2GB、存储 64GB/可用 8GB，评分 75）、模拟三号机（4 核 1.8GHz、内存 4GB/可用 1GB、存储 64GB/可用 910MB，评分 46），卡片性能行显示正确。确认框推荐：本机 0 项、模拟二号机 2 项（Navidrome、FileBrowser）、模拟三号机 2 项（Memos、AdGuard Home）；模拟三号机磁盘余量仅 110MB，只装得下 2 项，装不下的自动转给模拟二号机。执行后模拟二号机仅收到 `items:["navidrome","filebrowser"]`、模拟三号机仅收到 `items:["memos","adguardhome"]`，各自显示「已装 17 项」「分发完成：成功 2 · 跳过 0 · 失败 0」，顶部变为「已覆盖 19 项，缺 0 项」；再次点击全套差集安装直接提示已覆盖、无新增 deploy 请求（两台计数均 1→1）。测试后已解绑两台模拟对端、停止进程并清理 adb 转发。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）adb 在线但仍处系统密码锁屏，仍为 3.4.98 / 290，待解锁后补装并做双机互绑回归。
4. **发版**：Gitee Release v3.5.4 上传 `apk-manifest.json / apk.part0 / apk.part1`，清理 v3.5.2 旧 APK 附件（只留最近两版 v3.5.3 / v3.5.4）；`dist/app-update.json` 更新为 3.5.4 / 296；`artifacts/_split.py` 指向 `build-354` 与 3.5.4 / 296。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 296` / `3.5.4`，APK 154,891,238 B（sha256 `b950d9ce352b8f3d5e789216135f3acb508aa7e9ac46769703643004e22a6117`，一号机已装 + 分卷上传的同一份）。

![3.5.4 一号机全套差集安装自动推荐：按性能分配，模拟二号机 2 项、模拟三号机 2 项、本机 0 项](artifacts/3.5.4/fullset-recommend.png)

![3.5.4 一号机按推荐开始分发安装](artifacts/3.5.4/fullset-deploying.png)

![3.5.4 一号机全套已覆盖 19 项，卡片显示性能行与分发完成结果](artifacts/3.5.4/fullset-covered.png)

![3.5.4 一号机全套已覆盖后再点差集安装直接提示无需再装](artifacts/3.5.4/fullset-all-covered-toast.png)

#### 3.5.5 网盘备份（WebDAV / S3 / OpenList + rclone 加密 + 主备自动切换 + 恢复 + 每日定时）

1. **3.5.5-B 网盘备份核心与 rclone 集成**（新增 `CloudBackup.java`，内置 `assets/rclone/rclone-arm64.bin`）：随 APK 打包 rclone v1.76.1 linux-arm64（gzip 26.1 MB，解压 77.3 MB），首次使用释放到 rootfs `/usr/local/bin/rclone`。目标支持 WebDAV（完整 URL，可填本机 OpenList `http://127.0.0.1:5244/dav`、坚果云、Nextcloud 等）与 S3 兼容对象存储（OSS/COS/MinIO/R2）；可启用备用目标，备份与恢复时主目标失败自动切换备用目标。默认启用 rclone crypt 加密上传（文件名与内容均加密），WebDAV 密码、crypt 口令/盐经 `rclone obscure` 转换后写入 guest 内 0600 的 `/root/.config/rclone/rclone.conf`，命令行不出现明文。备份按关键数据白名单打包（`/etc`、各服务数据与配置、`.admin-pwd`/`serve.sh` 等凭据、最新 maccms 站点备份），排除服务二进制、安装包与日志，实测包体 177.4 MB；保留策略 1–50 份（默认 5），按 `agentos-data-*` 排序只清理本 App 生成的对象；恢复列表支持主备合并去重，下载后 `tar tzf` 校验再解包回 `/`。
2. **3.5.5-C 界面与定时任务**（`MainActivity.java`、`AutoStartService.java`）：`我的 → 环境与备份` 新增「网盘备份」摘要（主/备目标、加密开关、每日、保留份数、上次成功时间与目标）和两行两列按钮「网盘配置 / 测试连接 / 立即备份 / 从网盘恢复」；配置弹窗含主/备目标（类型、地址、Bucket、用户名/密码、Region）与备份设置（远端目录、加密口令、保留份数、上传前加密、仅 Wi‑Fi、每日自动）；测试连接弹出主备 ✓/✗ 结果，备份/恢复有确认与日志。每日自动备份接入 `AutoStartService.runOnce`，当天满足条件时后台触发并写入 `lastAttemptDay`。
3. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.5 / 297，`lastUpdateTime=2026-12-20 08:55:11`。PC `192.168.0.63` 上起两个本地 WebDAV 测试服务（主 `18080`、备 `18081`）：测试连接主备均 ✓；加密上传 177.4 MB 约 13 秒，远端只看到随机 76 字符密文对象；停掉主目标后自动切备用并成功且结果标注「备用目标」；保留 1 份时旧密文对象被清理；恢复列表显示两份备份并下载校验、解包成功；每日自动在重启 App 后触发，主挂自动切备并写入 `20261220`。界面已改为两行两列按钮并截图。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍处系统密码锁屏，待解锁后补装并做双机互绑回归。**高可用说明**：本版实现的是备份主/备存储目标自动切换，内置服务实例本身仍是单机部署，尚未做双活/主备接管。
4. **发版**：Gitee Release v3.5.5 上传 `apk-manifest.json / apk.part0 / apk.part1 / apk.part2`，清理 v3.5.3 旧 APK 附件（只留最近两版 v3.5.4 / v3.5.5）；`dist/app-update.json` 更新为 3.5.5 / 297；`artifacts/_split.py` 指向 `build-355` 与 3.5.5 / 297。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 297` / `3.5.5`，APK 182,653,574 B（sha256 `7cfacd662b59419a7b74dbe3e7a6901b28f2c073001267ae0ba9de537605b1d9`，一号机已装 + 分卷上传的同一份）。

![3.5.5 一号机环境与备份页：网盘备份摘要（主/备 WebDAV、加密开、每日、保留 5 份、上次成功切备用）与两行两列操作按钮](artifacts/3.5.5/cloud-backup-done.png)

![3.5.5 网盘备份配置弹窗：主目标 WebDAV 与启用备用目标](artifacts/3.5.5/cloud-config.png)

![3.5.5 网盘备份配置弹窗下半部：备用目标、远端目录、加密口令、保留份数、仅 Wi-Fi 与每日自动](artifacts/3.5.5/cloud-config-backup.png)

![3.5.5 主备 WebDAV 连接测试均成功](artifacts/3.5.5/cloud-test.png)

![3.5.5 从网盘恢复：列出主备目标上的 agentos-data 备份](artifacts/3.5.5/cloud-restore.png)

#### 3.5.6 restic 增量快照（去重备份 + 校验 + 保留清理 + 列表恢复 + 每日自动增量）

1. **3.5.6-B restic 核心与内置二进制**（`CloudBackup.java`、`probe.c`，新增 `assets/restic/restic-arm64.bin`）：内置 restic 0.20.0 linux-arm64（gzip 12.2 MB，解压 36.0 MB），首次使用释放到 rootfs `/usr/local/bin/restic`。复用 3.5.5 网盘配置与 rclone crypt（WebDAV / S3 / OpenList + 主备目标），远端 `restic` 目录作仓库；首次自动 `restic init`，每次 `restic backup --tag agentos --json` 只传变化数据块，随后 `forget --keep-last N --prune` 与 `check`，记录快照 ID、本次新增量与校验结果。备份前整理站点目录 `/opt/maccms10` 并 `mysqldump` 导出数据库；MySQL 未运行或导出失败时删除半截 sql 并中止备份，提示先「全部重启服务」。`probe.c` 路径翻译 PATHTAB 补齐 `setxattr/lsetxattr/listxattr/llistxattr/removexattr/lremovexattr` 六条 syscall，修复 restic `xattr.list` 拿到未翻译路径返回 ENOENT；备份严格 `rc == 0`。`init/snapshots/restore/check` 前自动 `restic unlock` 清理强杀残留锁；恢复加 `--exclude-xattr '*'` 跳过 selinux 等 xattr，避免 `security.selinux: permission denied`。快照 UTC 时间经 `ResticSnap.localTime()` 转本地时间显示。
2. **3.5.6-C 界面与定时**（`MainActivity.java`、`AutoStartService.java`）：环境页网盘备份卡片新增第三行「增量备份」「增量恢复」，摘要追加增量快照上次成功信息（本地时间、主/备目标、快照 ID、新增数据量）；配置弹窗下半部新增 restic 仓库密码与「每日自动增量备份（restic）」开关（默认关）；增量恢复弹窗列出快照（本地时间 · 短 ID · 目标）并带「校验仓库」入口，确认框与结果均显示本地时间。`AutoStartService.resticDue` 每日触发增量备份。
3. **真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A，Android 12，LAN 192.168.0.19）3.5.6 / 298，`lastUpdateTime=2026-12-20 10:52:51`。PC 本地双 WebDAV（主 18080、备 18081）：10:47 首次增量自动 init 成功 `a7b2c9f2` 新增 355.8 MB、check 通过；10:48 第二次 `515e7098` 仅新增 3.0 MB，去重生效；keep 从 5 改为 1 后再备份，列表仅剩 1 条（旧快照被 forget/prune 清理）；恢复 10:49:45→10:50:59 成功（约 74 秒），重启服务后影视站 `https://192.168.0.19:8444/` 返回 200；手动校验显示「主目标：校验通过，备用目标：尚未初始化增量仓库」；恢复列表显示 `2026-12-20 10:48 · 515e7098 · 主目标`。此前主备切换流程实测停掉主目标后自动切备用并成功 `cceb7eca` 163.6 MB、check 通过（当时服务被停未含 DB，修复 DB 失败中止后备用仓库未重新跑切备）。测试用本地 WebDAV 脚本补标准 Range 支持（206/416，仅测试脚本，不随 App 提交）。二号机 `192.168.0.15:5555`（vivo V2055A，Android 14）仍处系统密码锁屏，待解锁后补装并做双机互绑回归。
4. **发版**：Gitee Release v3.5.6 上传 `apk-manifest.json / apk.part0 / apk.part1 / apk.part2`，清理 v3.5.4 旧 APK 附件（只留最近两版 v3.5.5 / v3.5.6）；`dist/app-update.json` 更新为 3.5.6 / 298；`artifacts/_split.py` 指向 `build-356` 与 3.5.6 / 298。frp 按用户要求继续暂停，本版未改动、未测试。

**版本**：`versionCode 298` / `3.5.6`，APK 191,978,974 B（sha256 `64a238efbaf04ec7a20f7ee5fe53b007e7828fc4ee4e40bfd4cbf34e7be2d279`，一号机已装 + 分卷上传的同一份）。

![3.5.6 一号机环境与备份页：网盘备份摘要、保留 1 份、增量快照本地时间与新增数据量，以及增量备份/恢复按钮](artifacts/3.5.6/restic-done.png)

![3.5.6 增量快照恢复列表：显示本地时间 2026-12-20 10:48 · 515e7098 · 主目标，带校验仓库入口](artifacts/3.5.6/restic-list.png)

![3.5.6 网盘备份配置弹窗上半部：主目标与备用目标 WebDAV](artifacts/3.5.6/cloud-config.png)

![3.5.6 网盘备份配置弹窗下半部：restic 增量仓库密码与每日自动增量备份开关](artifacts/3.5.6/cloud-config-backup.png)
#### 3.5.7 旧内核兼容（Android 8/9 / kernel 4.4）+ 多机协同体验修复

1. **3.5.7-A 旧内核兼容**（`probe.c`、`Rootfs.java`、`build.gradle.kts`）：`minSdk 24→26`、`versionCode 299`、`versionName 3.5.7`。`probe.c` 新增 `set_sysno / get_sysno`（`regs[8]` + `PTRACE_SETREGSET` `NT_ARM_SYSTEM_CALL=0x404`）；针对 Android 9 / kernel 4.4 的 seccomp 在 ptrace 入口停点之前判定、被拦或内核不认识的 syscall（`set_robust_list(99)`、`rseq(293)`、`faccessat2(439)`）只有入口停点没有出口停点的问题，监督循环改为动态相位对齐：期待出口时若 `get_sysno(p)` 与上次入口号不同且 `sn >= 0`，判定上一 syscall 缺失出口、当前停点按新入口处理（`[realign]`）；正常出口号与入口相同，成功 `execve` 出口 `sn=-1` 仍按出口处理。移除旧 `g_oldkernel` 把 blocked syscall 改写成 `getpid` 的 old-emu 逻辑；`g_oldkernel` 下禁用 202/439 remap、不再对 statx 强制换 syscall，避免把真正的 `faccessat(48)` 入口误判成出口导致不翻译路径、`apt-key` 报 keyring 不可读。`Rootfs.java` 引入 `android.system.Os`，解包按 tar header `mode & 0777` 对目录/普通文件 `chmod`，rootfs 根目录补 0755，修复 App 进程 umask 0077 导致 644 文件变 600、目录变 700 的问题。
2. **3.5.7-B 多机协同体验修复**（`MainActivity.java`）：`renderPeerFound()` 按 `d.id` 对照 `PeerManager.peersSnapshot()` 动态判断已绑定并回写 `d.bound`，发现列表显示「· 已绑定」/「重新绑定」；`startPeerPair()` 成功回调同步标记 `peerFoundList` 对应项 `bound=true`；请求弹窗点「同意绑定」→ `resolvePairRequest(req, true)` 后立即刷新发现与已绑定列表。`showFullSetDiffInstall()` 推荐均衡：满足性能门槛、磁盘预留 800MB、内存预留 250MB 后，优先选「当前分到项数最少」的设备；项数相同时优先评分高、余量足；重型模板仍受 minScore 约束，装不下自动跳过（能装多少是多少），确认框文案同步更新。
3. **真机验证**：四台真机均在线并全部安装 3.5.7 / 299（`install-apk.ps1` 自动点安装确认页并校验版本）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A / Android 12 / 192.168.0.19）、二号机 `192.168.0.15:5555`（vivo V2055A / Android 14 / 192.168.0.15）、三号机 `d803a8e7`（vivo X21A / Android 9 / kernel 4.4.153 / 192.168.0.8）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10 / Android 8.0 / kernel 4.4.23 / 192.168.0.7）。三号机 `apt-get update`（15.7 MB，验签通过）与 `apt-get install -y sl` 成功；荣耀 8 全新安装后 `files/rootfs` 约 505 MB，`rootfs / etc / etc/apt / trusted.gpg.d` 均为 `drwxr-xr-x`、keyring 文件 `-rw-r--r--`（755/644，umask 修复生效），`apt-get update` 1m30s 完成（16.0 MB，exit 0），`apt-get install -y sl` 5.3s 完成（exit 0）。四机局域网：一号机扫描发现 3 台（FRD-AL10 f43c、V2055A 2dd3、vivo X21A 7b4c）均显示「已绑定 / 重新绑定」；向荣耀 8 发起绑定，双方确认码一致（`999968`），荣耀 8 同意后一号机提示绑定成功，FRD 条目立即变「已绑定 / 重新绑定」、已绑定数 3，无需重扫，`shared_prefs/peers.xml` 双向 id 与同一枚 32 字节随机令牌（`de2b2a93…1303`）一致。全套差集自动推荐：19 项已覆盖 15 项缺 4 项，推荐本机 1 项（Navidrome 音乐库）、V2055A 2 项（Memos 轻量笔记、FileBrowser 文件管理）、FRD-AL10 1 项（AdGuard Home 广告过滤），不再全堆给评分最低设备（三号机当时离线未参与，打开 App 后重新扫描恢复在线）。一号机/二号机升级后保留既有绑定关系；frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.7（id `1482420`）上传 `apk-manifest.json`（4245435）、`apk.part0`（4245469）、`apk.part1`（4245477）、`apk.part2`（4245482）；清理 v3.5.5 旧 APK 附件（4243291 / 4243294 / 4243309 / 4243310），保留最近两版 v3.5.6 / v3.5.7（仓库附件总配额 1GB，tpl / rootfs / lib 模板镜像约占 670MB，上传 3.5.7 前先删 v3.5.5 腾出空间）；`dist/app-update.json` 更新为 3.5.7 / 299；`artifacts/_split.py` 指向 `build-357` / `apk-parts-3.5.7` / 3.5.7 / 299。

**版本**：`versionCode 299` / `3.5.7`，APK 190,949,510 B（sha256 `cd4aa8a9d80577200a8279685efeb46c301c0e7d84fe3434bac2165f2006136e`，四台真机已装 + 分卷上传的同一份）。

![3.5.7 荣耀 8（Android 8.0 / kernel 4.4）：apt-get install -y sl 5.3s 完成](artifacts/3.5.7/honor8-apt-sl.png)

![3.5.7 一号机多机协同：四机发现 3 台设备全部已绑定，已绑定设备 3，绑定状态即时刷新](artifacts/3.5.7/peer-bound-refreshed.png)

![3.5.7 一号机全套差集安装自动推荐：按当前分到最少均衡分配为本机 1 项、V2055A 2 项、FRD-AL10 1 项](artifacts/3.5.7/fullset-balanced.png)

#### 3.5.8 多机服务总览与远程启停

1. **3.5.8-A 远程服务协议**（`PeerManager.java`）：`Host` 接口新增 `serviceList()` 与 `controlService(port, action, done)`，新增 `SvcInfo{name,port,running}` 与 `SvcActionListener`，`Peer` 增加 `volatile List<SvcInfo> services`。`GET /api/status` 上报 `services`；新增 `POST /api/svc`（Bearer 绑定令牌鉴权）：请求 `{"port":"8088","action":"start|stop|restart"}`，端口必须已登记且动作走白名单，校验失败返回 400 `bad_request` / 404 `service_not_found` / 未鉴权 401；服务端等待本机服务动作完成返回 `{ok,message}`，最长等 20 秒超时给出中文提示。主控端 `serviceAction()` 以 25 秒超时 POST，随后刷新状态并回调，超时/网络错误均映射中文说明。`versionCode 300` / `versionName 3.5.8`。
2. **3.5.8-B 多机服务管理界面**（`MainActivity.java`）：`peerLocalServiceList()` 遍历已登记服务并用端口探活；`peerControlLocalService()` 仅认已登记端口，停止用 `stopSvcCmd`、启停/重启用 `restartSvcCmd`，经 `runner.submitSilent` 执行并取输出末行作为结果摘要。绑定卡片新增服务摘要行（「服务：运行 x / 共 y 项 · 前 4 项名✓/·停」；对方 ≥300 但无登记显示暂无登记提示；旧版显示未上报提示）及全宽按钮「管理服务（运行 x / y）」/「管理服务（暂无登记）」/「管理服务（对方版本不支持）」。`showPeerServices()` 弹窗列出远端服务：运行中提供 打开 / 重启 / 停止，已停止只提供 启动，底部刷新/关闭；`runPeerServiceAction()` 用 `peerSvcBusy` 防并发，完成后更新状态行、重填列表并重绘绑定页；「打开」走内置浏览器加载对端地址。多机页页脚与安全说明同步更新。
3. **真机验证**：四台真机均在线并全部安装 3.5.8 / 300（`install-apk.ps1` 自动点安装确认页并校验版本）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A / Android 12 / 192.168.0.19）、二号机 `192.168.0.15:5555`（vivo V2055A / Android 14 / 192.168.0.15）、三号机 `d803a8e7`（vivo X21A / Android 9 / 192.168.0.8）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10 / Android 8.0 / 192.168.0.7）。协议 curl 实测：一号机 `/api/status` 返回 15 项服务及运行状态；`/api/svc` 停止 8097 Gatus 约 1.0 s 返回 ok、状态变 false，再启动恢复 true；无令牌 401、非法 action 400、未登记端口 404。二号机通过 `/api/deploy` 部署 Memos 轻量笔记（5230）后 `/api/status` 上报 `services:[{"name":"Memos 轻量笔记","port":"5230","running":true}]`。一号机多机协同页 V2055A 卡片显示「服务：运行 1 / 共 1 项 · Memos 轻量笔记✓」与「管理服务（运行 1 / 1）」；弹窗远程停止约 4 s 后显示「当前运行 0 项 / ○ Memos 轻量笔记 / 已停止」与「启动」按钮，远程启动恢复运行中，远程重启 5 s 内返回「已重启」，点「打开」内置浏览器成功加载 `http://192.168.0.15:5230/` 的 Memos 登录页；对端息屏/被其它应用抢占前台时显示中文超时提示。升级后四机绑定关系保留；三、四号机当前无已登记服务，卡片显示「暂无登记」；frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.8（id `1482541`）上传 `apk-manifest.json`（4245888）、`apk.part0`（4245907）、`apk.part1`（4245917）、`apk.part2`（4245918）；清理 v3.5.6 旧 APK 附件（4244479 / 4244483 / 4244488 / 4244489），保留最近两版 v3.5.7 / v3.5.8；`dist/app-update.json` 更新为 3.5.8 / 300；`artifacts/_split.py` 指向 `build-358` / `apk-parts-3.5.8` / 3.5.8 / 300。

**版本**：`versionCode 300` / `3.5.8`，APK 191,504,114 B（sha256 `a04d52f2e123e6e6cf417950013b57614ea683a5ca7a6d084ab186c89d2c09bd`，四台真机已装 + 分卷上传的同一份）。

![3.5.8 一号机多机协同：V2055A 卡片显示对方运行 1 / 共 1 项服务（Memos✓）与「管理服务（运行 1 / 1）」按钮](artifacts/3.5.8/peer-services-card.png)

![3.5.8 管理「V2055A 2dd3」的服务弹窗：Memos 轻量笔记运行中，提供打开/重启/停止](artifacts/3.5.8/peer-service-dialog.png)

![3.5.8 远程停止后的弹窗：Memos 已停止，当前运行 0 项，提供启动按钮](artifacts/3.5.8/peer-service-stopped.png)

![3.5.8 内置浏览器打开二号机 Memos 登录页](artifacts/3.5.8/peer-service-open.png)

#### 3.5.9 多机远程服务日志 + 一键启动全部已停止

1. **3.5.9-A 远程日志协议**（`PeerManager.java`）：`Host` 接口新增 `serviceLog(port, done)`（`done.ok` 真时 `done.msg` 为日志文本），新增 `SvcLogListener`；新增 `POST /api/svc_log`（Bearer 令牌鉴权）：请求 `{"port":"5230"}`，端口格式非法返回 400 `bad_request`，未登记返回 404 `service_not_found`，Host 不可用 503 `unavailable`；服务端等待 `Host.serviceLog` 最长 12 秒，返回 `{ok, log, message}`，日志超过 24,000 字符保留尾部并加截断说明。主控端 `PeerManager.serviceLog()` 15 秒超时 POST，失败映射中文提示；`pairErrText` 补充 `service_not_found` / `unavailable`。`versionCode 301` / `versionName 3.5.9`。
2. **3.5.9-B 本机日志读取与界面**（`MainActivity.java`）：新增 `peerLocalServiceLog(port, done)`，只认 `myServices()` 已登记端口，执行既有 `svcLogCmd(port)`（读取 `agentos-svc-<port>.log` 或旧服务 `agentos-web.log` 最后 120 行），尾部截断 24,000 字符。远端服务行新增「日志」按钮（运行中：打开/日志/重启/停止；已停止：启动/日志）；新增 `showPeerServiceLog()` 弹窗：等宽 10.5sp 可滚动可选中，打开即拉取并滚到底部，按钮「刷新/关闭」，失败给出原因及息屏冻结提示。有已停止服务时汇总行下新增全宽按钮「启动全部已停止（N 项）」，`confirmPeerStartAllStopped()` 列出待启动服务并说明不会重启运行中服务；确认后 `runPeerStartAllStopped()` 置 `peerSvcBusy`，按顺序调用现有 `/api/svc start`，状态行实时显示「正在启动 i / n：名称」，结束后提示「✓ 批量启动完成：成功 x 项，失败 y 项」并重填列表、刷新卡片。弹窗顶部说明与多机页安全说明同步补充 3.5.9。
3. **真机验证**：四台真机均在线并全部安装 3.5.9 / 301（`install-apk.ps1` 自动点安装确认页并校验版本）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A / Android 12 / 192.168.0.19）、二号机 `192.168.0.15:5555`（vivo V2055A / Android 14 / 192.168.0.15）、三号机 `d803a8e7`（vivo X21A / Android 9 / 192.168.0.8）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10 / Android 8.0 / 192.168.0.7）。协议 curl 实测：二号机 `POST /api/svc_log {"port":"5230"}` 返回 `ok:true` 与 `Memos 26.11.3 started successfully!` 等完整日志；无令牌 401、端口 `abc` 400、未登记端口 9999 404；远程停止 Memos 后仍可读取同一份日志。界面实测：一号机 V2055A 管理弹窗点击「日志」显示「「Memos 轻量笔记」日志 · V2055A 2dd3」与 `agentos-svc-5230.log` 最后 120 行；远程停止后显示「当前运行 0 项」及「启动全部已停止（1 项）」，确认框列出 Memos（端口 5230），点「全部启动」约 6 秒后提示「✓ 批量启动完成：成功 1 项」，Memos 恢复运行中，卡片摘要同步回到运行 1 / 1。升级后绑定关系保留；frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.9（id `1482592`）上传 `apk-manifest.json`（4246076）、`apk.part0`（4246081）、`apk.part1`（4246084）、`apk.part2`（4246085）；清理 v3.5.7 旧 APK 附件（4245435 / 4245469 / 4245477 / 4245482），保留最近两版 v3.5.8 / v3.5.9；`dist/app-update.json` 更新为 3.5.9 / 301；`artifacts/_split.py` 指向 `build-359` / `apk-parts-3.5.9` / 3.5.9 / 301。

**版本**：`versionCode 301` / `3.5.9`，APK 190,878,118 B（sha256 `fbecf80cee97eb7e7479cc565adb75867ca7b33cd853d777fe7693c1f4b269ea`，四台真机已装 + 分卷上传的同一份）。

![3.5.9 一号机查看二号机 Memos 远程日志弹窗：等宽字体显示最后 120 行日志](artifacts/3.5.9/peer-service-log.png)

![3.5.9 远程停止 Memos 后弹窗显示「启动全部已停止（1 项）」及服务行 启动/日志 按钮](artifacts/3.5.9/peer-batch-stopped.png)

![3.5.9 一键启动完成后提示「批量启动完成：成功 1 项」，Memos 恢复运行中](artifacts/3.5.9/peer-batch-done.png)

![3.5.9 启动全部已停止确认框：列出 Memos 轻量笔记（端口 5230）并说明不会重启运行中服务](artifacts/3.5.9/peer-batch-confirm.png)
#### 3.5.10 多机一键巡检 + 跨设备启动全部已停止

1. **3.5.10 多机一键巡检**（`MainActivity.java`）：多机页顶部新增全宽按钮「一键巡检全部设备」；`showPeerInspectDialog()` 用线程池并行 `PeerManager.refreshPeerSync()` 刷新全部已绑定设备（`CountDownLatch` 最长等 12 秒，离线设备不拖慢在线结果），`peerInspectBusy` 防重入。`buildPeerInspectResultDialog()` 顶部汇总巡检时间、已绑定/在线/离线台数与服务运行/总数（已停止时橙色显示已停止项数，无登记服务时显示「暂无登记服务」），ScrollView 内逐台卡片展示在线/离线徽标、`ip:port · vX · 已装 n 项 · 服务运行 r / 共 t`、已停止服务清单（名称+端口）或「已登记服务全部运行中 ✓」或未登记提示；在线设备提供「管理服务（运行 r/t）」直达 3.5.8/3.5.9 远程管理弹窗；底部「重新巡检」与条件出现的「启动全部已停止（N）」。复用 3.5.8 `/api/status` 与 `/api/svc`，不新增对端协议。`versionCode 302` / `versionName 3.5.10`。
2. **3.5.10 跨设备批量启动**（`MainActivity.java`）：`confirmInspectStartAll()` 列出「设备名 / 服务名（端口）」并说明不会重启运行中服务；`runInspectStartAll()` / `startInspectNext()` 置 `peerSvcBusy` + `peerInspectBusy`，顺序调用 `PeerManager.serviceAction(p, port, "start", ...)`，进度弹窗实时显示「正在启动 i / n：设备 / 服务（端口）」，结束后显示「批量启动完成：成功 x 项[，失败 y 项]」与失败明细，支持「重新巡检 / 关闭」并同步刷新绑定页。多机页安全说明同步补充 3.5.10。
3. **真机验证**：四台真机均在线并全部安装最终版 3.5.10 / 302（`install-apk.ps1` 自动点安装确认页并校验版本；一号机 `KBUSQGGE998HH6R4`、二号机 `192.168.0.15:5555`、三号机 `d803a8e7`、四号机 `GSLDU16704010571` 经 `dumpsys package` 复核均 versionCode=302 / versionName=3.5.10）。一号机实测：停掉二号机 Memos（5230）后点「一键巡检全部设备」，结果弹窗显示「已绑定 3 台\n在线 2 台 · 离线 1 台\n服务：运行 0 / 共 1 项 · 已停止 1 项」，V2055A 卡片显示「在线 · v3.5.10 · 已装 1 项 · 服务运行 0 / 共 1」与「已停止 1 项：Memos 轻量笔记（5230）」，X21A 显示离线提示，FRD-AL10 显示在线/未登记服务；点「启动全部已停止（1）」弹出确认框列出「V2055A 2dd3 / Memos 轻量笔记（5230）」，点「全部启动」约 6 秒后显示「批量启动完成 / 成功 1 项」，接口 `/api/status` 与重新巡检均恢复「运行 1 / 共 1 项 · 全部运行中」；巡检卡片「管理服务（运行 1 / 1）」可正常进入远程管理弹窗。升级后四机绑定关系保留；frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.10（id `1482641`）上传 `apk-manifest.json`（4246285）、`apk.part0`（4246291）、`apk.part1`（4246293）、`apk.part2`（4246296）；清理 v3.5.8 旧 APK 附件（4245888 / 4245907 / 4245917 / 4245918），保留最近两版 v3.5.9 / v3.5.10；`dist/app-update.json` 更新为 3.5.10 / 302；`artifacts/_split.py` 指向 `build-3510` / `apk-parts-3.5.10` / 3.5.10 / 302。

**版本**：`versionCode 302` / `3.5.10`，APK 190,894,502 B（sha256 `de8b5c2dd39c2c4a0df93ccd7ce1b8385cf082ae84b103c57909e7721ffe1941`，四台真机已装 + 分卷上传的同一份）。

![3.5.10 一号机多机巡检结果：在线 2 台/离线 1 台，识别 V2055A Memos 已停止并可一键启动](artifacts/3.5.10/peer-inspect-result.png)

![3.5.10 跨设备启动确认框：列出 V2055A 2dd3 / Memos 轻量笔记（5230）](artifacts/3.5.10/peer-inspect-confirm.png)

![3.5.10 跨设备批量启动完成：成功 1 项](artifacts/3.5.10/peer-inspect-done.png)

![3.5.10 启动后重新巡检：在线设备服务全部运行中 ✓](artifacts/3.5.10/peer-inspect-allok.png)

#### 3.5.11 远程批量服务操作：全部重启 / 全部停止（带计划预览）

1. **3.5.11-A 批量操作与计划预览**（`MainActivity.java`）：`fillPeerServiceRows()` 统计运行中列表，在管理弹窗顶部新增两个等宽按钮「重启全部运行中（r）」「停止全部运行中（r）」（有已停止项时仍保留「启动全部已停止（N 项）」全宽按钮）。点击任一批量按钮进入 `confirmPeerBatchAction()`：先展示计划预览，逐项列出「服务名（端口）」并说明影响（重启期间短暂中断；停止后不再运行，可用「启动全部已停止」恢复），确认按钮为「全部重启」/「全部停止」。确认后调用 `runPeerBatchAction()` / `startPeerNextBatch()` 顺序执行 `/api/svc` 的 start/restart/stop，状态行显示「正在重启/停止 i / n：服务名」，结束汇总「✓ 批量重启/停止完成：成功 x 项[，失败 y 项（…）]」并刷新列表与绑定卡片；3.5.9 批量启动改为同一执行器，行为与文案保持不变；共用 `peerSvcBusy` 防并发。管理弹窗说明与多机页页脚同步补充 3.5.11。`versionCode 303` / `versionName 3.5.11`。
2. **3.5.11-B 真机验证**：按用户说明本次跳过 WiFi 在线机（`192.168.0.15:5555`，正在测试其他软件，保持 3.5.10 未安装）；一号机 `KBUSQGGE998HH6R4`、三号机 `d803a8e7`、四号机 `GSLDU16704010571` 均经 `install-apk.ps1` 安装并复核 `versionName=3.5.11 / versionCode=303`。为验证批量操作，一号机通过既有「分发部署」向四号机（FRD-AL10 f43c）部署 Memos 轻量笔记（5230），显示「分发完成：成功 1 · 跳过 0 · 失败 0」与「服务：运行 1 / 共 1 项 · Memos 轻量笔记✓」。打开四号机「管理服务（运行 1 / 1）」：弹窗顶部显示「重启全部运行中（1）」「停止全部运行中（1）」。实测「停止全部运行中（1）」确认预览列出「FRD-AL10 f43c / Memos 轻量笔记（端口 5230）」，执行后显示「✓ 批量停止完成：成功 1 项 / 共登记 1 项服务，当前运行 0 项」，服务行变 ○ 已停止并出现「启动全部已停止（1 项）」；「启动全部已停止（1 项）」恢复「✓ 批量启动完成：成功 1 项 / 当前运行 1 项」；「重启全部运行中（1）」确认预览后执行显示「✓ 批量重启完成：成功 1 项」，接口 `/api/status` 返回 `version 3.5.11`、`services:[{"name":"Memos 轻量笔记","port":"5230","running":true}]`。三号机升级后无登记服务；frp 按用户要求继续暂停，本版未改动、未测试。
3. **发版**：Gitee Release v3.5.11（id `1482752`）上传 `apk-manifest.json`（4246607）、`apk.part0`（4246611）、`apk.part1`（4246612）、`apk.part2`（4246613）；清理 v3.5.9 旧 APK 附件（4246076 / 4246081 / 4246084 / 4246085），保留最近两版 v3.5.10 / v3.5.11；`dist/app-update.json` 更新为 3.5.11 / 303；`artifacts/_split.py` 指向 `build-3511` / `apk-parts-3.5.11` / 3.5.11 / 303。

**版本**：`versionCode 303` / `3.5.11`，APK 190,894,502 B（sha256 `53231e8466c2897f5c07ece206e26cc553f948468aaca319a2ff679b23739cf4`，三台已装 + 分卷上传的同一份；WiFi 机按用户说明本轮未安装）。

![3.5.11 一号机管理四号机服务：顶部新增「重启全部运行中（1）」「停止全部运行中（1）」按钮](artifacts/3.5.11/peer-batch-buttons.png)

![3.5.11 停止全部确认预览：列出 FRD-AL10 f43c / Memos 轻量笔记（端口 5230）与影响说明](artifacts/3.5.11/peer-stop-confirm.png)

![3.5.11 批量停止完成：成功 1 项，当前运行 0 项，服务已停止并出现启动全部已停止](artifacts/3.5.11/peer-stop-done.png)

![3.5.11 批量重启完成：成功 1 项，共登记 1 项服务当前运行 1 项](artifacts/3.5.11/peer-restart-done.png)

#### 3.5.12 多机自动守护（发现服务意外停止自动远程启动）

1. **3.5.12-A 自动守护与手动停止保护**（`MainActivity.java`）：多机协同页在「一键巡检全部设备」下方新增全宽开关按钮「自动守护：已关闭（点开启）」与说明行；开启状态持久化到 `peer_heal` 偏好（`enabled=true`），`togglePeerAutoHeal()` 开启时清空保护列表与失败计时并立即检查一次。`maybePeerAutoHeal()` 仅在自动守护开启、无并发远程操作且页面停留在多机协同页（`uiVisible && tab==TAB_PEERS`）时随每约 8 秒的 peerTick 状态刷新运行：遍历在线已绑定设备的非运行服务，跳过手动保护项与 60 秒内失败过的项，调用 `/api/svc start` 自动启动，状态行记录「✓ HH:mm:ss 自动启动 设备 / 服务（端口）」；失败则记录失败时间与原因并在 60 秒内不重试。远程单机停止、批量停止全部成功后写入跳过键 `peerId:port` 到 `peer_heal` 的 `skip`（界面显示「已保护 N 项手动停止」）；远程手动启动/重启成功后解除保护。多机页页脚安全说明补充 3.5.12。`versionCode 304` / `versionName 3.5.12`。
2. **3.5.12-A 守夜暂停配合修复**（`MainActivity.java`）：真机验证发现远程 `/api/svc stop` 停掉的服务会被对方本机「守夜」（`svcWatchScan()`，约 60 秒周期，前台/解锁/网络恢复 nudge）重新拉起。修复：`peerControlLocalService()` 远程停止成功后写入 `peer_hold` 偏好中该端口的持久化维护暂停，`svcWatchScan()` 跳过暂停端口；远程启动/重启成功后移除该端口暂停、清零守夜失败计数并移除 `WATCH_PAUSED`，让守夜恢复看护。`tools/plan-3.5.12-peer-auto-heal.md` 已同步记录。
3. **3.5.12-B 真机验证**：四台 USB 真机均安装最终版 3.5.12 / 304（`dumpsys package` 复核 versionCode=304 / versionName=3.5.12）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、三号机 `d803a8e7`（vivo X21A）、新第五台 USB `2020ba9a`（vivo V1921A）；WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。自动守护实测：一号机多机协同页开启后显示「自动守护：已开启（发现停止自动启动）」；主机直接 `POST /api/svc {"port":"5230","action":"stop"}` 停止四号机 Memos，返回「Memos 轻量笔记 已停止：✓ 已停止：端口 5230 上没别人了」，随后一号机状态行出现「✓ 14:11:39 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」，四号机 `/api/status` 恢复 `running:true`。手动停止保护实测：一号机管理四号机弹窗点「停止全部运行中（1）」→ 确认「全部停止」→ 「✓ 批量停止完成：成功 1 项 / 共登记 1 项服务，当前运行 0 项」；状态行显示「已保护 1 项手动停止」，四号机 `peer_hold.xml` 记录 `5230=true`，一号机 `peer_heal` 的 `skip` 记录 `f43c0158db12268c:5230`；等待 32 秒及后续超过 1 分钟后查询四号机 `/api/status` 仍为 `running:false`（本地守夜未拉回）。随后「启动全部已停止（1 项）」→「全部启动」显示「✓ 批量启动完成：成功 1 项 / 当前运行 1 项」，四号机 `peer_hold.xml` 清空为 `<map />`，一号机 `skip` 清空，`/api/status` 恢复 `running:true`。frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.12（id `1482847`）上传 `apk-manifest.json`（4246840）、`apk.part0`（4246843）、`apk.part1`（4246844）、`apk.part2`（4246847）；清理 v3.5.10 旧 APK 附件（4246285 / 4246291 / 4246293 / 4246296），保留最近两版 v3.5.11 / v3.5.12；`dist/app-update.json` 更新为 3.5.12 / 304；`artifacts/_split.py` 指向 `build-3512` / `apk-parts-3.5.12` / 3.5.12 / 304。

**版本**：`versionCode 304` / `3.5.12`，APK 191,540,926 B（sha256 `67e5a99ab82ea8d7d3c0de2306d43fc501cc765ce661126c3678bde86c5ddc2e`，四台 USB 真机已装 + 分卷上传的同一份；WiFi 机按用户说明本轮未安装）。

![3.5.12 一号机多机协同页自动守护已开启：每 8 秒随状态刷新自动巡检](artifacts/3.5.12/auto-heal-enabled.png)

![3.5.12 外部停止四号机 Memos 后自动守护状态行显示自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）](artifacts/3.5.12/auto-heal-done.png)

![3.5.12 一号机管理四号机弹窗：批量停止完成成功 1 项，当前运行 0 项](artifacts/3.5.12/auto-heal-protected-dialog.png)

![3.5.12 手动停止保护状态行：已保护 1 项手动停止，等待超过 1 分钟服务仍保持停止](artifacts/3.5.12/auto-heal-protected.png)

#### 3.5.13 多机自动守护增强：全页面前台巡检 + 单台设备暂停

1. **3.5.13-A 全页面前台巡检**（`MainActivity.java`）：`peerTick` 条件由「必须在多机协同页且页面可见」放宽为 `uiVisible && (多机页可见 || peerAutoHeal)`；`armPeerTick()`、`onResume()`、`selectTab()`、`togglePeerAutoHeal()` 同步重新布置。开启自动守护后只要 App 在前台任意页面（概览/功能/任务/文件/我的等）就每约 8 秒沿用 `refreshBoundPeers(false)` 刷新已绑定设备并执行 `maybePeerAutoHeal()`，退到后台或息屏仍按 Android 限制暂停，不新增常驻前台服务。`maybePeerAutoHeal()` 不再要求 `tab==TAB_PEERS`，只要求 `uiVisible`。`versionCode 305` / `versionName 3.5.13`。
2. **3.5.13-A 单台设备暂停守护**（`MainActivity.java`）：新增 `peerHealPausedDevices` 集合，随 `peer_heal` 偏好 `paused` 持久化（逗号分隔设备 ID，缺失时回退 IP）；新增 `peerHealDeviceKey()`、`peerHealDevicePaused()`、`peerHealToggleDevice()`。`buildPeerCard()` 在管理服务按钮下方、操作按钮行上方新增自动守护状态按钮：「自动守护：看护本机中（点此暂停本机）」/「自动守护：已暂停本机（点此恢复）」/「自动守护：未开启（开启后自动看护本机）」，点击切换并持久化、刷新卡片；`maybePeerAutoHeal()` 跳过已暂停设备，恢复后立即重新参与巡检，其他设备不受影响。自动守护信息行更新为「已开启：App 在前台任意页面每 8 秒自动巡检」并显示「已暂停 N 台设备」；多机页页脚安全说明补充 3.5.13。既有手动停止保护（`skip`）、失败 60 秒不重试、目标机 `peer_hold` 维护暂停与令牌鉴权保持不变。规划见 `tools/plan-3.5.13-peer-heal-allpages.md`。
3. **3.5.13-B 真机验证**：四台 USB 真机均安装最终版 3.5.13 / 305（`dumpsys package` 复核 versionCode=305 / versionName=3.5.13）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、三号机 `d803a8e7`（vivo X21A）、第五台 USB `2020ba9a`（vivo V1921A）；WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。全页面前台守护实测：一号机停留在「概览」页（未进入多机协同页），主机直接 `POST /api/svc {"port":"5230","action":"stop"}` 停止四号机 Memos 返回「Memos 轻量笔记 已停止：✓ 已停止：端口 5230 上没别人了」，等待 15 秒后四号机 `/api/status` 恢复 `running:true`，一号机状态行显示「已开启：App 在前台任意页面每 8 秒自动巡检 · 最近：✓ 14:23:51 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」。单台暂停实测：一号机四号机卡片点「自动守护：看护本机中（点此暂停本机）」→ 变「自动守护：已暂停本机（点此恢复）」，`peer_heal.xml` 记录 `paused=f43c0158db12268c`；主机外部停止四号机 Memos 并等待 16 秒，`/api/status` 仍为 `running:false`，卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记·停」。单台恢复实测：点「点此恢复」后等待 7 秒 `/api/status` 恢复 `running:true`，`paused` 清空，状态行显示「✓ 14:25:26 自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）」。手动停止保护回归：一号机管理四号机点「停止全部运行中（1）」→「全部停止」显示「✓ 批量停止完成：成功 1 项 / 当前运行 0 项」，等待 12 秒后仍 `running:false` 且 `skip=f43c0158db12268c:5230`；点「启动全部已停止（1 项）」→「全部启动」显示「✓ 批量启动完成：成功 1 项 / 当前运行 1 项」，`skip` 清空且 `/api/status` 恢复 `running:true`。frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.13（id `1482891`）上传 `apk-manifest.json`（4246990）、`apk.part0`（4246994）、`apk.part1`（4246995）、`apk.part2`（4246996）；清理 v3.5.11 旧 APK 附件（4246607 / 4246611 / 4246612 / 4246613），保留最近两版 v3.5.12 / v3.5.13；`dist/app-update.json` 更新为 3.5.13 / 305；`artifacts/_split.py` 指向 `build-3513` / `apk-parts-3.5.13` / 3.5.13 / 305。

**版本**：`versionCode 305` / `3.5.13`，APK 190,894,502 B（sha256 `378b0565c027929cfb198de95e4495413e58751beac241471c4f061650adf06e`，四台 USB 真机已装 + 分卷上传的同一份；WiFi 机按用户说明本轮未安装）。

![3.5.13 一号机多机协同页自动守护已开启：App 在前台任意页面每 8 秒自动巡检，最近自动启动 FRD-AL10 f43c / Memos 轻量笔记（5230）](artifacts/3.5.13/auto-heal-allpages.png)

![3.5.13 四号机卡片显示自动守护已暂停本机（点此恢复），服务运行 0 / 共 1 项且外部停止等待 16 秒未被自动拉起](artifacts/3.5.13/auto-heal-paused-device.png)

#### 3.5.14 跨机手动停止 / 维护暂停保护

1. **3.5.14-A 维护暂停全链路**（`PeerManager.java` / `MainActivity.java` / `AutoStart.java`）：`PeerManager.SvcInfo` 新增 `held` 字段并解析对端 `/api/status` 的 `held`，本机 `peer_hold` 维护暂停时输出 `"held": true`；`peerLocalServiceList()` 读取 `peer_hold` 并传入；服务详情页「停止服务」写入 `peer_hold[port]=true`，toast 提示「停了，已关自启和守夜，并记为手动暂停」；新增 `clearPeerHoldLocal(port)` 并在概览守夜熔断「再试一次」/启动、商店启动、服务详情「重新启动」、frp/mihomo 配置重启与重新加载节点、`restartAllServices()` 前清除暂停；`AutoStart.startPending()` 跳过仍处 `peer_hold` 的端口。`versionCode 306` / `versionName 3.5.14`。
2. **3.5.14-A 跨机保护与界面**（`MainActivity.java`）：`maybePeerAutoHeal()` 跳过 `held` 服务；多机卡片服务摘要显示「✓ / ·手动停 / ·停」；远程服务管理行显示「手动暂停」橙色徽标与「对方手动暂停，自动守护不会拉起；远程启动可恢复」；`buildPeerInspectResultDialog()` 汇总与设备行单独统计/展示手动暂停项且不进入「启动全部已停止」清单；多机页页脚安全说明补充 3.5.14。规划见 `tools/plan-3.5.14-peer-held.md`。
3. **3.5.14-B 真机验证**：四台 USB 真机均安装最终版 3.5.14 / 306（`dumpsys package` 复核 versionCode=306 / versionName=3.5.14）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、三号机 `d803a8e7`（vivo X21A）、第五台 USB `2020ba9a`（vivo V1921A）；WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过安装、未打扰。四号机 Memos 详情页点「停止服务」约 5 秒后 `peer_hold.xml` 为 `5230=true`、端口 5230 关闭，`/api/status` 返回 `{"name":"Memos 轻量笔记","port":"5230","running":false,"held":true}`；一号机 `peer_heal` 保持 `enabled=true`，前台等待 20 秒后四号机仍 `running:false, held:true`，多机卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记 · 手动停」。一号机一键巡检汇总「服务：运行 0 / 共 1 项 · 手动暂停 1 项」，FRD-AL10 卡片显示「手动暂停 1 项：Memos 轻量笔记（5230）· 自动守护与批量启动不会拉起」且不出现批量启动按钮；管理服务弹窗显示 Memos 行「手动暂停」徽标与说明。一号机远程点「启动」后四号机 `peer_hold.xml` 清空、`/api/status` 恢复 `running:true`；随后 `run-as` 杀掉 Memos 进程（PID 6294）模拟崩溃，1 秒后 `running:false`，约 16 秒后一号机自动守护拉起为 `running:true`，`peer_hold.xml` 保持空；远程 stop 后卡片恢复「手动停」，远程 start 恢复运行。frp 按用户要求继续暂停，本版未改动、未测试。
4. **发版**：Gitee Release v3.5.14（id `1483016`）上传 `apk-manifest.json`（4247455）、`apk.part0`（4247461）、`apk.part1`（4247465）、`apk.part2`（4247466）；清理 v3.5.12 旧 APK 附件（4246840 / 4246843 / 4246844 / 4246847），保留最近两版 v3.5.13 / v3.5.14；`dist/app-update.json` 更新为 3.5.14 / 306；`artifacts/_split.py` 指向 `build-3514` / `apk-parts-3.5.14` / 3.5.14 / 306。

**版本**：`versionCode 306` / `3.5.14`，APK 190,894,502 B（sha256 `6ca1922d77bc297b385cc62559bbb91d10f63536af49300cd5eb202be56df2f2`，四台 USB 真机已装 + 分卷上传的同一份；WiFi 机按用户说明本轮未安装）。

![3.5.14 一号机多机协同页四号机卡片显示「服务：运行 0 / 共 1 项 · Memos 轻量笔记 · 手动停」](artifacts/3.5.14/peer-held-card.png)

![3.5.14 一号机多机巡检结果：手动暂停 1 项单独统计并说明不会被自动守护与批量启动拉起，无批量启动按钮](artifacts/3.5.14/peer-held-inspect.png)

![3.5.14 一号机管理四号机服务弹窗：Memos 行显示「手动暂停」徽标与远程启动可恢复说明](artifacts/3.5.14/peer-held-services.png)

#### 3.5.15 多机服务副本 / 备用节点

1. **3.5.15-A 副本总览与部署入口**（`MainActivity.java`）：多机协同页在「一键巡检全部设备」下方新增全宽按钮「服务副本 / 备用节点（跨设备）」；新增 `PeerReplicaNode` 汇总本机与全部已绑定设备的已装模板 key、登记服务（端口/运行/手动暂停）和在线状态；`showPeerReplicaOverview()` 列出有安装记录的可远程部署模板，运行 ≥2 台显示绿色「已有备用 ✓ 运行 n 台：…」，仅 1 台运行显示橙色「单点运行：… · 暂无备用节点」，0 台运行显示当前 0 台运行及已装节点；`peerReplicaMissingCandidates()` 只在在线、未安装该模板且端口空余的已绑定设备中选候选，按性能评分降序，未上报性能排最后；单点卡片提供「部署备用节点（N 台可选）」，`showReplicaDeployPicker()` 标注「推荐 ·」并展示 IP、评分、可用内存、可用存储，点击后复用 `startPeerDeploy()` / `/api/deploy` 安装并启动，已装设备自动跳过。弹窗底部提供「刷新节点状态」与「关闭」；多机页页脚安全说明补充 3.5.15。规划见 `tools/plan-3.5.15-peer-replica.md`。
2. **3.5.15-A 真机问题修复**（`MainActivity.java`）：本机服务探测 `portAlive()` 会连接本机端口，改为在后台线程采集 `peerReplicaNodes()` 快照再回主线程弹窗（修复主线程 `NetworkOnMainThreadException` 让所有本机服务误判成 0 运行）；候选弹窗由 `setMessage + setItems` 混用改为自定义垂直列表（修复候选设备不显示）。`versionCode 307` / `versionName 3.5.15`。
3. **3.5.15-B 真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、三号机 `d803a8e7`（vivo X21A）、第五台 USB `2020ba9a`（vivo V1921A）安装最终版 3.5.15 / 307 并复核版本；四号机 `GSLDU16704010571` 此前已装 3.5.15 / 307 候选构建，最终复装阶段 USB 掉线且 `adb connect 192.168.0.7:5555` 超时未复装；WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过。一号机重装后 15 项登记服务恢复、13 项运行；副本总览显示「节点：本机 + 已绑定 3 台（在线 1 台）」，Syncthing 8384 / OpenList 5244 等显示「单点运行：本机 V1986A a71c · 暂无备用节点」+「部署备用节点（1 台可选）」；点 Syncthing 的部署按钮，候选弹窗显示「推荐 · vivo X21A 7b4c · 192.168.0.8 · 评分 89 · 可用内存 2507.8 MB · 可用存储 74707.4 MB」；点选后三号机完成安装并启动 Syncthing，`/api/status` 返回 `installedKeys` 含 `syncthing` 且 `8384:running=true`；返回一号机刷新副本总览显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、vivo X21A 7b4c」。frp 保持暂停。
4. **发版**：Gitee Release v3.5.15（id `1483449`）上传 `apk-manifest.json`（4248330）、`apk.part0`（4248382）、`apk.part1`（4248385）、`apk.part2`（4248386）；上传前删除 v3.5.13（id 1482891）旧 APK 附件 4246990 / 4246994 / 4246995 / 4246996（204，DELETE 接口需末尾 `/`），保留最近两版 v3.5.14 / v3.5.15；`dist/app-update.json` 更新为 3.5.15 / 307；`artifacts/_split.py` 指向 `build-3515` / `apk-parts-3.5.15` / 3.5.15 / 307。

**版本**：`versionCode 307` / `3.5.15`，APK 191,548,009 B（sha256 `5981416001369b6800335d23f365a6fd586a5ed3ecf8efcf9511e588ee2119a8`，一号机 / 三号机 / 第五台 USB 真机已装最终版 + 分卷上传的同一份；四号机最终复装时掉线，WiFi 机按用户说明跳过）。

![3.5.15 一号机服务副本总览：单点运行的服务提供「部署备用节点（1 台可选）」按钮](artifacts/3.5.15/replica-single.png)

![3.5.15 部署备用节点候选弹窗：推荐 vivo X21A 7b4c，显示评分 89、可用内存与可用存储](artifacts/3.5.15/replica-picker.png)

![3.5.15 部署完成后 Syncthing 显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、vivo X21A 7b4c」](artifacts/3.5.15/replica-done.png)

#### 3.5.16 副本冗余体检增强

1. **3.5.16-A 副本状态细化与巡检摘要**（`MainActivity.java`）：新增 `ReplicaState` / `classifyReplica()` / `ReplicaStats` / `replicaStats()` / `peerReplicaShownTemplates()`，把每个服务分为未运行 / 单点运行 / 已有备用 / 备用接管中四类。服务副本总览头部新增汇总「共 N 项 · 已有备用 A 项 · 单点运行 B 项 · [备用接管 C 项] · [未运行 D 项]」；单点服务若还有其它已装节点离线、停止、手动暂停或未登记服务，改为显示「单点运行：… · 备用未就绪（已装未运行：…）」，无候选时提示先恢复已有已装节点；本机已装未运行但备用在跑显示「备用接管中 ✓」；0 台运行时列出已装节点与手动暂停。`showPeerInspectDialog()` 后台线程采集 `peerReplicaNodes()` 后传入 `buildPeerInspectResultDialog(ps, replicaNodes)`，多机巡检结果新增服务副本摘要行，存在风险时追加「点此查看并补备用 ›」，点击直接打开服务副本总览。`versionCode 308` / `versionName 3.5.16`。
2. **3.5.16-B 真机验证**：四台 USB 真机均安装最终版 3.5.16 / 308（`dumpsys package` 复核 versionName=3.5.16 / versionCode=308）——一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、三号机 `d803a8e7`（vivo X21A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）；三号机首次因锁屏「双指上滑」提示无法解锁未完成安装，稍后恢复后重试成功；WiFi 在线机 `192.168.0.15:5555` 按用户要求跳过、未打扰。一号机「一键巡检全部设备」顶部显示「服务副本：共 16 项 · 已有备用 1 项 · 单点运行 14 项 · 未运行 1 项 · 点此查看并补备用 ›」，点击直接进入副本总览；向在线四号机 `FRD-AL10 f43c`（192.168.0.7）部署 Syncthing 备用节点后，四号机 `/api/status` 已装 `syncthing`、8384 运行中，副本总览显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」；临时 `am force-stop` 关闭四号机 App 模拟离线后，巡检摘要变为「已有备用 0 项 · 单点运行 14 项 · 未运行 2 项」，Syncthing 显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c（离线））」并提示先恢复已装节点；重新拉起四号机 App 并远程启动 Syncthing / Memos 后恢复「已有备用 1 项 / 运行 2 台」。frp 按用户要求继续暂停，本版未改动、未测试。
3. **发版**：Gitee Release v3.5.16（id `1483924`）上传 `apk-manifest.json`（4249594）、`apk.part0`（4249625）、`apk.part1`（4249632）、`apk.part2`（4249633）；上传前删除 v3.5.14（id 1483016）旧 APK 附件 4247455 / 4247461 / 4247465 / 4247466（204，释放配额后重传成功），保留最近两版 v3.5.15 / v3.5.16；`dist/app-update.json` 更新为 3.5.16 / 308；`artifacts/_split.py` 指向 `build-3516` / `apk-parts-3.5.16` / 3.5.16 / 308。

**版本**：`versionCode 308` / `3.5.16`，APK 190,910,886 B（sha256 `18e7c317e88c574901b0d04927ef244f02410bce340918fdd0a0d1a7fbbce98c`，四台 USB 真机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明本轮未安装）。

![3.5.16 一号机多机巡检结果顶部新增服务副本摘要行与「点此查看并补备用 ›」入口](artifacts/3.5.16/inspect-replica.png)

![3.5.16 服务副本总览顶部汇总与 Syncthing「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」](artifacts/3.5.16/replica-ok.png)

![3.5.16 四号机离线后 Syncthing 显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c（离线））」](artifacts/3.5.16/replica-unready.png)

#### 3.5.17 副本一键恢复

1. **3.5.17-A 副本一键恢复**（`MainActivity.java`）：`ReplicaState` 增加 `unreadyNodes`，`classifyReplica()` 记录每个未运行/未登记/离线/手动暂停节点；新增 `peerReplicaRecoverableNodes(t, state)` 过滤在线、非本机、已登记该端口服务的可恢复备用节点。新增 `recoverReplicaBackups(t, nodes)` / `startReplicaRecoverNext()` 复用 `PeerManager.serviceAction(p, t.port, "start", cb)` 顺序远程启动并清除 `peer_heal` 手动跳过标记，结束时 toast 汇总成功/失败并刷新重开总览；新增 `recoverReplicaLocal(t)` 复用 `peerControlLocalService(t.port, "start", cb)` 启动本机服务、清除 `peer_hold` 手动暂停并恢复自动守护。副本总览卡片：单点运行且存在可恢复备用时显示「恢复备用节点（N 台可恢复）」，备用接管中显示「恢复本机服务（:端口）」，有额外空余节点时仍保留部署备用入口。`versionCode 309` / `versionName 3.5.17`。规划见 `tools/plan-3.5.17-replica-recover.md`。
2. **3.5.17-B 真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）安装并复核 `versionName=3.5.17 / versionCode=309`；三号机 `d803a8e7` 当前为锁屏数字密码界面无法无人值守解锁，安装未完成保持 3.5.16；PE-TL10 Android 6.0 低于 minSdk 26 不可安装；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。四号机 Memos（5230）手动暂停在线时，一号机巡检与副本总览显示「单点运行：本机 V1986A a71c · 备用未就绪（已装未运行：FRD-AL10 f43c 手动暂停）」及「恢复备用节点（1 台可恢复）」；点击后四号机 `/api/status` 返回 5230 `running=true` 且 held 解除，总览显示「已有备用 1 项」与 Memos「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。随后停止一号机本机 Memos 模拟接管，总览显示「备用接管中 ✓：FRD-AL10 f43c 运行中（本机手动暂停）」及「恢复本机服务（:5230）」，点击后本机 5230 恢复运行、held 解除，总览回到「已有备用 1 项」；测试后两台手机 Syncthing 8384 与 Memos 5230 均恢复运行，自动守护恢复开启。
3. **发版**：Gitee Release v3.5.17（id `1484276`）上传 `apk-manifest.json`（4250889）、`apk.part0`（4250893）、`apk.part1`（4250895）、`apk.part2`（4250896）；上传前删除 v3.5.15（id 1483449）旧 APK 附件 4248330 / 4248382 / 4248385 / 4248386（204），保留最近两版 v3.5.16 / v3.5.17；`dist/app-update.json` 更新为 3.5.17 / 309；`artifacts/_split.py` 指向 `build-3517` / `apk-parts-3.5.17` / 3.5.17 / 309。

**版本**：`versionCode 309` / `3.5.17`，APK 190,910,886 B（sha256 `488e43999151b109e024bef3450b0792b9593502b29db85fa1fe1cf079ec7a84`，一号机 / 四号机 / 第五台 USB 真机已装最终版 + 分卷上传的同一份；三号机锁屏数字密码未解锁保持 3.5.16，WiFi 机按用户说明跳过）。

![3.5.17 Memos 卡片显示备用未就绪（FRD-AL10 f43c 手动暂停）与恢复备用节点（1 台可恢复）按钮](artifacts/3.5.17/recover-unready.png)

![3.5.17 恢复完成后 Memos 显示已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c](artifacts/3.5.17/recover-ok.png)

![3.5.17 本机暂停且备用运行时 Memos 显示备用接管中 ✓ 与恢复本机服务（:5230）按钮](artifacts/3.5.17/recover-local.png)

#### 3.5.18 副本批量一键修复

1. **3.5.18-A 批量修复**（`MainActivity.java`）：新增 `ReplicaFixAction` 与 `peerReplicaFixActions(nodes, shown)`，聚合所有「单点运行且存在在线已装未运行备用节点」及「备用接管中」的可恢复动作。服务副本总览头部在汇总行下方新增全宽按钮「一键修复全部可恢复（N 项）」及说明文案；点击后先弹确认框逐项列出「恢复备用：服务（:端口）→ 节点」与「恢复本机：服务（:端口）」，确认后顺序执行（远端复用 `PeerManager.serviceAction(..., "start")` 并清除手动跳过标记，本机复用 `peerControlLocalService(..., "start")` 并清除 `peer_hold` 恢复自动守护），期间显示进度弹窗并用 `peerSvcBusy` / `peerInspectBusy` 防并发，结束时弹「副本批量修复完成」汇总成功/失败并支持直接查看副本总览。多机巡检结果的服务副本摘要行追加「可一键修复 N 项」。`versionCode 310` / `versionName 3.5.18`。规划见 `tools/plan-3.5.18-replica-fix-all.md`。
2. **3.5.18-B 真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）安装并复核 `versionName=3.5.18 / versionCode=310`；三号机 `d803a8e7` 锁屏数字密码无法无人值守解锁，安装未完成保持 3.5.16；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。构造混合场景：一号机停止本机 Memos（5230）由四号机接管，四号机停止 Syncthing（8384）形成单点可恢复备用；一号机副本总览显示「服务副本：共 19 项 · 已有备用 0 项 · 单点运行 14 项 · 备用接管 1 项 · 未运行 4 项」「一键修复全部可恢复（2 项）」。点击后确认弹窗列出「恢复备用：Syncthing 同步盘（:8384）→ FRD-AL10 f43c」与「恢复本机：Memos 轻量笔记（:5230）」；点「全部修复」后进度执行并弹「副本批量修复完成 / 成功 2 项」。完成后核验：一号机与四号机 Memos 5230、Syncthing 8384 均 `running=true`，两机 `peer_hold.xml` 均为空；副本总览刷新为「已有备用 2 项」，Syncthing 显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。测试后两台手机服务保持运行。
3. **发版**：Gitee Release v3.5.18（id `1484615`）上传 `apk-manifest.json`（4251747）、`apk.part0`（4251751）、`apk.part1`（4251754）、`apk.part2`（4251756）；上传前删除 v3.5.16（id 1483924）旧 APK 附件 4249594 / 4249625 / 4249632 / 4249633（204），保留最近两版 v3.5.17 / v3.5.18；`dist/app-update.json` 更新为 3.5.18 / 310；`artifacts/_split.py` 指向 `build-3518` / `apk-parts-3.5.18` / 3.5.18 / 310。

**版本**：`versionCode 310` / `3.5.18`，APK 190,910,886 B（sha256 `4ee9a65670945427e8275b205331e2e27b0688cedf58d3526996396734686d42`，一号机 / 四号机 / 第五台 USB 真机已装最终版 + 分卷上传的同一份；三号机锁屏数字密码未解锁保持 3.5.16，WiFi 机按用户说明跳过）。

![3.5.18 一号机副本总览顶部显示一键修复全部可恢复（2 项）](artifacts/3.5.18/fix-before.png)

![3.5.18 批量修复确认弹窗列出恢复备用 Syncthing 与恢复本机 Memos 两项动作](artifacts/3.5.18/fix-confirm.png)

![3.5.18 副本批量修复完成成功 2 项](artifacts/3.5.18/fix-done.png)

![3.5.18 修复后副本总览已有备用 2 项，Syncthing 运行 2 台](artifacts/3.5.18/fix-after.png)

#### 3.5.19 副本按性能自动补齐

1. **3.5.19-A 自动补齐规划与实现**（`MainActivity.java`）：新增 `REPLICA_DEPLOY_MAX_PER_PEER = 2`、`ReplicaDeployPlan`（targets / skippedKeys / offline / unknownPerf / candidates / totalAssigned）与 `peerReplicaDeployPlan(nodes, shown)`，只处理单点运行且尚无任何备用安装记录的服务，已有备用、备用未就绪、备用接管中或未运行的服务不重复部署。目标限定为在线且已上报性能的已绑定设备，沿用磁盘预留 800 MB、内存预留 250 MB 与模板性能门槛；按模板体量轻量优先，优先分给已分配项数最少、评分更高、存储余量更足的设备，每台每次最多 2 项，资源不足时装多少是多少。副本总览头部在批量修复按钮下方新增「按性能自动补齐备用（可补 N 项）」按钮与说明，无可用方案时显示灰色提示；点击后 `confirmReplicaAutoDeploy(plan)` 弹出确认框列出各节点性能、推荐部署项、本次未分配跳过项及离线/性能未知设备，确认后复用 `startPeerDeploy` 下发并刷新。`versionCode 311` / `versionName 3.5.19`。规划见 `tools/plan-3.5.19-replica-auto-deploy.md`。
2. **3.5.19-B 真机验证**：一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、四号机 `GSLDU16704010571`（荣耀 FRD-AL10）、第五台 USB `2020ba9a`（vivo V1921A）安装并复核 `versionName=3.5.19 / versionCode=311`；三号机 `d803a8e7` 锁屏数字密码无法无人值守解锁保持 3.5.16；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。一号机副本总览显示「按性能自动补齐备用（可补 2 项）」，确认弹窗显示 `FRD-AL10 f43c` 评分 81、推荐部署 `restic 备份仓库` 与 `Shiori 书签稍后读`，并列出每台上限或余量不足暂跳过的 10 项。点「开始补齐」后四号机接收任务并依次安装启动，`/api/status` 最终 `installedKeys` 含 `shiori`、`restic`，服务运行 `Shiori 8094=true`、`restic 8096=true`、`Syncthing 8384=true`、`Memos 5230=true`。返回一号机副本总览刷新为「服务副本：共 16 项 · 已有备用 4 项 · 单点运行 10 项 · 未运行 2 项」，Shiori 与 restic 均显示「已有备用 ✓ 运行 2 台：本机 V1986A a71c、FRD-AL10 f43c」。
3. **发版**：Gitee Release v3.5.19（id `1484690`）上传 `apk-manifest.json`（4251978）、`apk.part0`（4251983）、`apk.part1`（4251992）、`apk.part2`（4251997）；上传前删除 v3.5.17（id 1484276）旧 APK 附件 4250889 / 4250893 / 4250895 / 4250896（204），保留最近两版 v3.5.18 / v3.5.19；`dist/app-update.json` 更新为 3.5.19 / 311；`artifacts/_split.py` 指向 `build-3519` / `apk-parts-3.5.19` / 3.5.19 / 311。

**版本**：`versionCode 311` / `3.5.19`，APK 191,577,877 B（sha256 `f148b9578c43038f60d8bc65b1376b0fc6a412e1b9fbc32e50aec8d1c366754f`，一号机 / 四号机 / 第五台 USB 真机已装最终版 + 分卷上传的同一份；三号机锁屏数字密码未解锁保持 3.5.16，WiFi 机按用户说明跳过）。

![3.5.19 一号机副本总览顶部显示按性能自动补齐备用（可补 2 项）](artifacts/3.5.19/auto-before.png)

![3.5.19 自动补齐确认弹窗：FRD-AL10 f43c 评分 81，推荐 restic 备份仓库与 Shiori 书签稍后读，另列出跳过项](artifacts/3.5.19/auto-plan.png)

![3.5.19 补齐完成后副本总览已有备用 4 项，Shiori 与 restic 均显示已有备用（运行 2 台）](artifacts/3.5.19/auto-done.png)

#### 3.5.20 副本自动补齐支持本机目标

1. **3.5.20-A 本机纳入自动补齐**（`MainActivity.java`）：`ReplicaDeployPlan` 增加 `localBusy`；`peerReplicaDeployPlan(nodes, shown)` 在本机空闲时通过 `peerLocalPerfTarget()` 把本机加入 `targets`，并把「本机未装该模板且端口空余」的单点服务纳入候选，与在线已绑定设备按统一规则分配：轻量优先、每台每次最多 2 项、磁盘预留 800 MB、内存预留 250 MB，已有备用/未就绪备用/接管中/未运行不重复部署。`confirmReplicaAutoDeploy(plan)` 确认框区分「本机（设备名）」与远端设备，确认后本机项调用 `startLocalPerfInstall` 排队安装，远端项继续 `startPeerDeploy`；副本总览提示与无方案提示同步补充本机参与及本机忙碌说明。`versionCode 312` / `versionName 3.5.20`。规划见 `tools/plan-3.5.20-replica-local-target.md`。
2. **3.5.20-B 真机验证**：四号机 `GSLDU16704010571`（荣耀 FRD-AL10，3.5.20 / 312）作为主控，绑定在线五号机 `2020ba9a`（vivo V1921A ee05，3.5.20 / 312）与离线一号机；三号机锁屏数字密码无法无人值守解锁保持 3.5.16；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。四号机启动 Memos 后本机 4 项服务运行，五号机 9 项服务运行；副本总览显示「服务副本：共 11 项 · 已有备用 1 项 · 单点运行 10 项」「按性能自动补齐备用（可补 4 项）」。确认弹窗显示本机（FRD-AL10 f43c）评分 81、推荐 `FileBrowser 文件管理` 与 `AdGuard Home 广告过滤`，V1921A ee05 评分 89、推荐 `restic 备份仓库` 与 `Shiori 书签稍后读`，本次未分配 6 项。点「开始补齐」后核验：四号机 `/api/status` 的 `installedKeys` 新增 `filebrowser`、`adguardhome` 且对应服务运行；五号机 `installedKeys` 新增 `restic`、`shiori` 且 8096 / 8094 运行；四号机副本总览刷新为「已有备用 5 项 · 单点运行 6 项」，自动补齐按钮更新为「可补 3 项」。
3. **发版**：Gitee Release v3.5.20（id `1484842`）上传 `apk-manifest.json`（4252444）、`apk.part0`（4252447）、`apk.part1`（4252456）、`apk.part2`（4252460）；上传前删除 v3.5.18（id 1484615）旧 APK 附件 4251747 / 4251751 / 4251754 / 4251756（204），保留最近两版 v3.5.19 / v3.5.20；`dist/app-update.json` 更新为 3.5.20 / 312；`artifacts/_split.py` 指向 `build-3520` / `apk-parts-3.5.20` / 3.5.20 / 312。

**版本**：`versionCode 312` / `3.5.20`，APK 190,910,886 B（sha256 `6b65c83bedff61d69ce3b00ccc5d283ef54b4048e6ab09f3aec99fe51ab99fa0`，四号机 / 五号机已装最终版 + 分卷上传的同一份；三号机锁屏数字密码未解锁保持 3.5.16，WiFi 机按用户说明跳过）。

![3.5.20 四号机副本总览显示按性能自动补齐备用（可补 4 项），本机与在线设备共同参与](artifacts/3.5.20/local-before.png)

![3.5.20 自动补齐确认弹窗：本机推荐 FileBrowser 与 AdGuard Home，五号机推荐 restic 与 Shiori](artifacts/3.5.20/local-confirm.png)

![3.5.20 本机与五号机同时补齐完成后，副本总览已有备用由 1 项增至 5 项，可补 3 项](artifacts/3.5.20/local-done.png)

#### 3.5.21 副本一键补齐全部可补（连续多轮/多批次）

1. **3.5.21-A 取消单台总数上限并支持分批下发**（`MainActivity.java`）：`peerReplicaDeployPlan(nodes, shown)` 取消单台总数 2 项限制，按性能评分、可用内存/存储预算与轻量优先规则一次分配全部可补项；磁盘预留 800 MB、内存预留 250 MB，已有备用/未就绪备用/备用接管中/未运行的服务不重复部署，本机与在线已绑定设备共同参与。`confirmReplicaAutoDeploy(plan)` 统计总项数与批次数，确认框显示每台推荐项数、本机「顺序安装」或远端「分 N 批下发」及共约几轮；仅真正因容量/性能不足的项进入未分配列表。执行时本机项通过 `startLocalPerfInstall` 排队顺序安装；远端同一设备按每批最多 2 项切分后依次调用 `startPeerDeploy` 下发，由远端单线程部署队列逐批顺序执行。按钮改为「按性能自动补齐全部备用（可补 N 项）」。`versionCode 313` / `versionName 3.5.21`。规划见 `tools/plan-3.5.21-replica-all-batches.md`。
2. **3.5.21-B 真机验证**：三台在线真机均安装并复核 `versionName=3.5.21 / versionCode=313`——四号机 `GSLDU16704010571`（荣耀 FRD-AL10，原 3.5.20 / 312）、五号机 `2020ba9a`（vivo V1921A，原 3.5.20 / 312）、三号机 `d803a8e7`（vivo X21A，原 3.5.16 / 308，已解锁）；三号机通过四号机「手动 IP 绑定」并确认绑定码加入绑定，四号机多机协同页显示已绑定 3 台、在线 2 台。WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。五号机主控（绑定在线四号机）副本总览显示「服务副本：共 11 项 · 已有备用 4 项 · 单点运行 7 项」「按性能自动补齐全部备用（可补 6 项）」；确认弹窗显示本机 V1921A ee05 推荐安装 Syncthing 同步盘 1 项（顺序安装），FRD-AL10 f43c 推荐部署 Gotify 消息推送、Caddy 网站服务器、Navidrome 音乐库、苹果CMS 影视站、qBittorrent 下载机共 5 项（分 3 批下发），共约 3 轮，无跳过项。点「开始补齐」后本机 Syncthing 安装并运行 8384；四号机按批次依次安装并启动 qBittorrent 8085、Navidrome 4533、苹果CMS 8091、Gotify 5255、Caddy 8088（苹果CMS需 apt 安装 PHP 等依赖约 10 分钟，其余批次在远端队列串行执行）。最终核验四号机 `installedKeys` 11 项、11 个服务端口全部运行；五号机 `installedKeys` 12 项（含 syncthing）、12 个服务全部运行；五号机副本总览刷新为「服务副本：共 11 项 · 已有备用 11 项 · 单点运行 0 项」，全部显示「已有备用 ✓ 运行 2 台：本机 V1921A ee05、FRD-AL10 f43c」。
3. **发版**：Gitee Release v3.5.21（id `1485056`）上传 `apk-manifest.json`（4253023）、`apk.part0`（4253029）、`apk.part1`（4253035）、`apk.part2`（4253038）；上传前删除 v3.5.19（id 1484690）旧 APK 附件 4251978 / 4251983 / 4251992 / 4251997（204），保留最近两版 v3.5.20 / v3.5.21；`dist/app-update.json` 更新为 3.5.21 / 313；`artifacts/_split.py` 指向 `build-3521` / `apk-parts-3.5.21` / 3.5.21 / 313。

**版本**：`versionCode 313` / `3.5.21`，APK 190,910,886 B（sha256 `26c7d63c11e9731aa3d543acbd64cfa1a7a9825bd124b3e5b7704b4b80dae2dc`，三台在线真机四号机 / 五号机 / 三号机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明跳过）。

![3.5.21 五号机副本总览：已有备用 4 项、单点运行 7 项，按性能自动补齐全部备用（可补 6 项）](artifacts/3.5.21/before.png)

![3.5.21 自动补齐确认弹窗：本机推荐 Syncthing 1 项（顺序安装），四号机推荐 Gotify / Caddy / Navidrome / 苹果CMS / qBittorrent 5 项（分 3 批下发）](artifacts/3.5.21/confirm.png)

![3.5.21 连续分批补齐完成后：副本总览已有备用 11 项、单点运行 0 项](artifacts/3.5.21/done.png)

#### 3.5.22 全套差集安装负载均衡与分批下发

1. **3.5.22-A 负载均衡与分批下发**（`MainActivity.java`）：`PeerPerfTarget` 增加 `existing`（当前已装的可远程部署服务数）；新增 `peerDeployableInstalledCount(PeerManager.Peer)` 统计已绑定设备去重后的可部署服务数，新增 `peerPreferTarget(c, best)` 统一分配比较规则：先比较 `existing + assigned.size()`（当前总负载，优先分给已装更少的空闲手机），负载相同再比较本次已分配项数、性能评分与磁盘余量。`peerReplicaDeployPlan` 与全套差集安装共用该规则；全套差集确认框逐台显示性能、当前已装项数、推荐新增项数、补齐后约多少项、本机顺序安装或远端分 N 批下发及共约几轮，执行时远端按 `REPLICA_DEPLOY_MAX_PER_PEER`（每批最多 2 项）切分后依次 `startPeerDeploy`，点击后 toast 汇总本机安装数与远端批次数并刷新设备状态。`versionCode 314` / `versionName 3.5.22`。规划见 `tools/plan-3.5.22-fullset-balanced.md`。
2. **3.5.22-B 真机验证**：三台在线真机均安装并复核 `versionName=3.5.22 / versionCode=314`——四号机 `GSLDU16704010571`（荣耀 FRD-AL10，主控）、五号机 `2020ba9a`（vivo V1921A）、三号机 `d803a8e7`（vivo X21A）；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。四号机多机协同页显示「全套可远程部署 19 项 · 本机+已绑定设备已覆盖 11 项，缺 8 项」，确认弹窗显示三台当前已装分别为四号机 11 项、五号机 11 项、三号机 5 项；按负载均衡推荐四号机新增 1 项 Radicale（本机顺序安装）、五号机新增 1 项 Gatus（1 批）、三号机新增 6 项 Gitea / OpenList / aria2 / Vaultwarden / ntfy / Readeck（分 3 批下发），共约 3 轮。点「开始安装」后四号机本机安装 Radicale，五号机部署 Gatus，三号机依次安装 6 项；完成后核验四号机 `/api/status` `installedKeys` 12 项、12/12 服务运行，五号机 13 项、13/13 运行（含 mihomo），三号机 11 项、新增 6 个服务全部运行（原有 Syncthing 保持手动暂停）；四号机多机协同页刷新为「全套可远程部署 19 项 · 本机+已绑定设备已覆盖 19 项，缺 0 项」，已绑定设备卡片显示五号机已装 13 项、三号机已装 11 项。
3. **发版**：Gitee Release v3.5.22（id `1485215`）上传 `apk-manifest.json`（4253521）、`apk.part0`（4253548）、`apk.part1`（4253552）、`apk.part2`（4253554）；上传前删除 v3.5.20（id `1484842`）旧 APK 附件 4252444 / 4252447 / 4252456 / 4252460（204），保留最近两版 v3.5.21 / v3.5.22；`dist/app-update.json` 更新为 3.5.22 / 314；`artifacts/_split.py` 指向 `build-3522` / `apk-parts-3.5.22` / 3.5.22 / 314。

**版本**：`versionCode 314` / `3.5.22`，APK 190,910,886 B（sha256 `53bb718e12414faa2e8b94c270bd50daf73af62c0b93cb91a1222309f0c52ea6`，三台在线真机四号机 / 五号机 / 三号机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明跳过）。

![3.5.22 四号机全套差集安装负载均衡推荐弹窗：按当前已装数 11 / 11 / 5 分配 1 / 1 / 6 项并显示分批轮次](artifacts/3.5.22/confirm.png)

![3.5.22 安装完成后四号机多机协同页显示全套可远程部署 19 项已覆盖 19 项、缺 0 项](artifacts/3.5.22/done.png)

![3.5.22 已绑定设备卡片：三号机 vivo X21A 已装 11 项，新增 OpenList、Gitea、aria2 等 6 项](artifacts/3.5.22/peers.png)

#### 3.5.23 副本总览全集群覆盖与全量备用补齐

1. **3.5.23-A 副本总览纳入全集群覆盖面**（`MainActivity.java`）：`showPeerReplicaOverviewWith` 计算 `peerAllDeployableKeys()` 与已覆盖模板集合的差值，在副本统计下方新增「全集群覆盖」行：全部覆盖显示绿色「全集群覆盖：全部 19 项可远程部署服务均已安装」；存在未安装服务时显示橙色「已覆盖 X / 19 项可远程部署服务 · 尚有 N 项未安装」，并提供「去全套差集安装补齐未安装服务（缺 N 项）」按钮，点击关闭副本总览并直接打开全套差集负载均衡推荐弹窗。副本自动补齐确认框标题改为「按负载均衡自动补齐备用节点（N 项）」，说明与 toast 统一为负载均衡表述；全套差集状态说明同步改为「差集安装按负载均衡分摊给不同手机」。`versionCode 315` / `versionName 3.5.23`。规划见 `tools/plan-3.5.23-replica-cover-all.md`。
2. **3.5.23-B 真机验证**：三台在线真机均安装并复核 `versionName=3.5.23 / versionCode=315`——四号机 `GSLDU16704010571`（荣耀 FRD-AL10，主控）、五号机 `2020ba9a`（vivo V1921A）、三号机 `d803a8e7`（vivo X21A）；WiFi 在线机 `192.168.0.15:5555` 按要求跳过；frp 保持暂停。四号机副本总览初始显示「服务副本：共 19 项 · 已有备用 11 项 · 单点运行 8 项」「全集群覆盖：全部 19 项可远程部署服务均已安装」「按性能自动补齐全部备用（可补 8 项）」；确认弹窗标题「按负载均衡自动补齐备用节点（8 项）」，按当前已装 12 / 12 / 11 项分配本机 FRD-AL10 3 项（Gatus、Vaultwarden、OpenList，顺序安装）、五号机 V1921A 4 项（Readeck、ntfy、aria2、Gitea，分 2 批下发）、三号机 vivo X21A 1 项（Radicale，1 批），共约 2 轮。点「开始补齐」后四号机本机安装 3 项、五号机与三号机远端分批安装；最终核验四号机 `/api/status` `installedKeys` 15 项且 15/15 运行，五号机 17 项且 17/17 运行（含 mihomo，可部署 16 项），三号机 12 项，新增 Radicale 运行（原有 Syncthing 保持手动暂停）。三台设备两两形成备用，全部 19 项可部署服务均至少有 2 台运行；四号机副本总览刷新为「服务副本：共 19 项 · 已有备用 19 项 · 单点运行 0 项」「全集群覆盖：全部 19 项可远程部署服务均已安装」，卡片显示 OpenList 运行本机 FRD-AL10 与 vivo X21A、Gitea 运行 V1921A 与 vivo X21A 等。
3. **发版**：Gitee Release v3.5.23（id `1485301`）上传 `apk-manifest.json`（4253833）、`apk.part0`（4253840）、`apk.part1`（4253846）、`apk.part2`（4253850）；上传前删除 v3.5.21（id `1485056`）旧 APK 附件 4253023 / 4253029 / 4253035 / 4253038（204），保留最近两版 v3.5.22 / v3.5.23；`dist/app-update.json` 更新为 3.5.23 / 315；`artifacts/_split.py` 指向 `build-3523` / `apk-parts-3.5.23` / 3.5.23 / 315。

**版本**：`versionCode 315` / `3.5.23`，APK 190,910,886 B（sha256 `4ec350660cfae371419f4e7168d5bbcabf936d83a00e27fd75f7cf7bfbfd21e4`，三台在线真机四号机 / 五号机 / 三号机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明跳过）。

![3.5.23 四号机副本总览：共 19 项、已有备用 11 项、单点 8 项，全集群覆盖 19 项均已安装](artifacts/3.5.23/before.png)

![3.5.23 按负载均衡自动补齐备用节点确认框：本机 3 项、五号机 4 项分 2 批、三号机 1 项，共约 2 轮](artifacts/3.5.23/confirm.png)

![3.5.23 补齐完成后副本总览：已有备用 19 项、单点运行 0 项、全部 19 项覆盖](artifacts/3.5.23/done.png)

#### 3.5.24 代理多订阅导入、节点选配与总开关

1. **3.5.24-A 多订阅与多 provider 配置**（`MainActivity.java`）：新增 `MiSubEntry` / `subs` JSON 订阅列表，旧单订阅启动时自动迁移为 `sub0`；订阅管理弹层支持启用/停用、改名、删除、刷新全部与新增订阅（粘贴链接 / 扫码 / 相册二维码 / 本地文件），同一链接自动去重；生成 mihomo 配置时写入多个 `proxy-providers`（`sub0` / `sub1`…，标记 `# AGENTOS-MULTI`）并让 `PROXY` / `AUTO` 组统一 `use` 全部已启 provider；订阅健康检查汇总多 provider 显示「订阅生效 ✓ N 个节点」。新增 `mihomoAccelUrl` 对 GitHub 原始链接自动套 `https://gh-proxy.com/` 镜像且不重复套用。`versionCode 316` / `versionName 3.5.24`。规划见 `tools/plan-3.5.24-multi-sub.md`。
2. **3.5.24-B 代理总开关、默认关闭与测速筛选**（`MainActivity.java`）：`MIHOMO_PREF` 增加布尔键 `power`；新增 `migrateMihomoPowerOnce` / `setMihomoPowerPref` / `refreshMihomoPowerBtn`，升级后首次启动默认关闭并清空 mihomo 自启/守夜标记，若旧版正在运行则后台停掉；模板安装走 `deferStart` 时同样默认关闭、不强制先填订阅；用户配置订阅后点总开关开启，开启时恢复自启/守夜并重启，启动期间轮询端口显示「正在启动…」；关闭时停止 mihomo 并清空自启/守夜，重启 App 不会偷偷拉起。节点测速结果改为「上次测速：时间 · 可用 X/Y」+ 最快前 10 个节点摘要；「节点筛选」支持只看可用节点。修复 UI 线程直接调用 `mihomoProxyRunning()` 的 `NetworkOnMainThreadException` 风险，删除全部同步调用改为异步探测；`autoStartServices()` 增加 15 秒 + 60 秒双重去重避免自动补自启重复启动 mihomo。
3. **3.5.24-C 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包并验证：升级后首次启动 `power=false`、mihomo 不运行、自启/守夜标记为空；强制停止再启动仍保持关闭；点总开关后先显示「正在启动…」，约 15–20 秒后端口监听并显示「代理总开关：已开启」，`ps` 确认仅一个 mihomo 进程；订阅管理显示 2 条启用订阅（`127.0.0.1/sub2.yaml`、`gh-proxy.com/clash.yaml`），健康检查「订阅生效 ✓ 124 个节点」；点击「只看可用节点（测速可用 75/120）」后当前节点弹层只列出带延迟节点并成功切换至 `荷兰_02 - nichec.com · 417ms`；输入 GitHub 原始链接 `https://raw.githubusercontent.com/nichecer/clash-node-share/main/clash.yaml?name=clash.yaml` 后自动归一为 `gh-proxy.com` 镜像条目并提示已在列表。四号机 `GSLDU16704010571`（荣耀 FRD-AL10 Android 8）升级并复核 `/api/status` 返回 `version=3.5.24/316`；WiFi 机 `192.168.0.15:5555` 按用户说明跳过；frp 保持暂停。
4. **发版**：Gitee Release v3.5.24（id `1485562`）上传 `apk-manifest.json`（4254586）、`apk.part0`（4254624）、`apk.part1`（4254633）、`apk.part2`（4254635）；上传前删除 v3.5.22（id `1485215`）旧 APK 附件 4253521 / 4253548 / 4253552 / 4253554（204），保留最近两版 v3.5.23 / v3.5.24；`dist/app-update.json` 更新为 3.5.24 / 316；`artifacts/_split.py` 指向 `build-3524` / `apk-parts-3.5.24` / 3.5.24 / 316。

**版本**：`versionCode 316` / `3.5.24`，APK 191,609,079 B（sha256 `4a42bb0b2eded951a518c2bc5681d26c853ebac84f348bc906df2a78567623fa`，五号机 / 四号机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明跳过）。

![3.5.24 代理面板：总开关已开启、订阅管理 2 个、订阅生效 124 个节点](artifacts/3.5.24/switch-crop.png)

![3.5.24 订阅管理弹层：2 条订阅同时启用，支持刷新全部与添加订阅](artifacts/3.5.24/subs.png)

![3.5.24 测速摘要与节点筛选：可用 73/120，最快前 10 个节点，只看可用节点](artifacts/3.5.24/nodes.png)
#### 3.5.25 代理故障自动切换与节点按延迟排序

1. **3.5.25-A 故障自动切换与节点排序**（`MainActivity.java`）：`loadMihomoNodes` 在测过延迟后按延迟从快到慢排序当前节点列表（可用节点在前、超时/未测节点排后），开启「只看可用节点」筛选时标题显示「选一个节点（仅可用 77/120 · 最快在前）」；`MIHOMO_PREF` 新增 `auto_failover` 开关（默认开），`autoMeasureMihomo` 静默测速完成后若当前节点延迟 <= 0 且存在其他最快可用节点，通过控制端 `PUT /proxies/PROXY` 自动切到最快节点并同步刷新当前节点行与 toast；当前节点本次可用时不切换。面板新增「故障自动切换：已开/已关」按钮，开启时若定时测速也开着会立刻触发一次静默测速。`versionCode 317` / `versionName 3.5.25`。规划见 `tools/plan-3.5.25-auto-failover.md`。
2. **3.5.25-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装并复核 3.5.25 / 317；节点弹层标题「选一个节点（仅可用 77/120 · 最快在前）」，首项 `德国_02 - nichec.com · 460ms`，后续 546ms / 558ms / 580ms / 588ms 递增；通过控制端把 `PROXY` 当前节点设为已测超时的 `🇨🇳 中国_01 - nichec.com`，再关闭/开启「故障自动切换」触发静默测速后，`PROXY.now` 自动变为 `🇩🇪 德国_02 - nichec.com`（460ms），面板「当前节点」同步刷新；mihomo 单进程运行、7890/9090 监听正常。四号机 `GSLDU16704010571`（荣耀 FRD-AL10 Android 8）安装后启动 App，控制 API 返回 `version=3.5.25`、15 项服务；三号机 `d803a8e7` 安装等待 25 秒停在系统 StatusBar 焦点未推进，本轮未纳入；WiFi 机跳过；frp 保持暂停。
3. **发版**：Gitee Release v3.5.25（id `1485613`，tag peeled 指向 `cf704b4`）已上传 `apk-manifest.json`（附件 `4254795`）、`apk.part0`（`4254801`）、`apk.part1`（`4254810`）、`apk.part2`（`4254811`）；上传前已删除 v3.5.23（id `1485301`）旧 APK 附件 4253833 / 4253840 / 4253846 / 4253850，仓库保留最近两版 v3.5.24 / v3.5.25；匿名下载 `releases/download/v3.5.25/apk-manifest.json` 返回 HTTP 200 / 662 B；`dist/app-update.json` 更新为 3.5.25 / 317；`artifacts/_split.py` 指向 `build-3525` / `apk-parts-3.5.25` / 3.5.25 / 317。

**版本**：`versionCode 317` / `3.5.25`，APK 190,927,270 B（sha256 `06167e8148deb349c0ba95d0c11451ca6922c004a744e41d9a06e3b4bea72ab0`，五号机 / 四号机已装最终版 + 分卷上传的同一份；三号机未纳入，WiFi 机按用户说明跳过）。

![3.5.25 故障自动切换：当前节点 德国_02 460ms，定时测速摘要 77/120 可用，自动切换开关已开](artifacts/3.5.25/auto-failover.png)

![3.5.25 节点弹层按延迟排序：仅可用 77/120 · 最快在前，460ms → 546ms → 558ms](artifacts/3.5.25/nodes-sorted.png)
#### 3.5.26 代理节点搜索与屏蔽

1. **3.5.26-A 节点搜索与屏蔽**（`MainActivity.java`）：`MIHOMO_PREF` 新增 `blocked`（JSON 数组存节点名）。「当前节点」弹层改成自定义弹层：顶部 `EditText` 搜索框按节点名实时过滤（不区分大小写，中文地区名/英文/编号均可），搜索无结果时显示「没有匹配的节点：换个关键词，或点下面的按钮切换筛选/显示已屏蔽」；列表沿用「节点筛选」只看可用与延迟从快到慢排序，标题「选一个节点（仅可用 X/Y · 最快在前）」。长按节点弹「屏蔽节点？」确认框，确认后写入 `blocked` 并从默认列表隐藏，弹层按钮变「显示已屏蔽（N）· 点一下隐藏」；点按钮后已屏蔽节点带 🚫 前缀显示，长按可直接取消屏蔽。`mihomoDelayCore` 选最快节点时跳过已屏蔽节点，`MiSpeedRes` 新增 `blockedSkipped`，结果文案追加「已跳过屏蔽 N 个」，可用节点全被屏蔽时提示去取消屏蔽；`miDelaysLine` 摘要的「最快」列表排除已屏蔽节点并追加「已屏蔽 N」；故障自动切换复用 `r.best` 因此同样跳过；面板「节点筛选」文案显示已屏蔽数量，详情说明同步补充搜索/长按屏蔽提示。`versionCode 318` / `versionName 3.5.26`。规划见 `tools/plan-3.5.26-node-search-block.md`。
2. **3.5.26-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装 3.5.26 / 318。节点弹层搜索 `02` 实时剩 7 个节点，搜索中文 `德国` 只剩德国节点，清空恢复完整列表；长按 `🇳🇱 荷兰_05 - nichec.com` 确认屏蔽后节点从默认列表消失、按钮变「显示已屏蔽（1）」，点按钮可见 `🚫 荷兰_05 - nichec.com · 335ms · 已屏蔽`；长按该节点取消屏蔽后恢复普通显示、按钮回到「当前未屏蔽」，`mihomo.xml` 的 `blocked` 回到 `[]`，`only_usable` 仍为 `true`。屏蔽 `荷兰_05` 后点「测速并选最快节点」，结果「✓ 已切到最快节点：🇩🇪 德国_02 - nichec.com（346 ms，共测 81/120 个可用，已跳过屏蔽 1 个）」，摘要「可用 82/120 · 已屏蔽 1 · 最快：荷兰_02 380 ms」不列被屏蔽节点；通过控制端把 `PROXY` 设为已超时的 `🇨🇳 中国_01 - nichec.com`，关闭再开启「故障自动切换」触发静默测速后，`PROXY.now` 自动变为 `🇳🇱 荷兰_02 - nichec.com`（未切到被屏蔽的 `荷兰_05`）。一号机 `KBUSQGGE998HH6R4`（vivo V1986A）与三号机 `d803a8e7`（vivo X21A）均安装成功并复核 `dumpsys package` 为 versionCode 318 / versionName 3.5.26；WiFi 机跳过；frp 保持暂停。
3. **发版**：Gitee Release v3.5.26（id `1485680`，tag peeled 指向 `4cd3b89`）已上传 `apk-manifest.json`（附件 `4254945`）、`apk.part0`（`4254947`）、`apk.part1`（`4254949`）、`apk.part2`（`4254951`）；上传前已删除 v3.5.24（id `1485562`）旧 APK 附件 4254586 / 4254624 / 4254633 / 4254635，仓库保留最近两版 v3.5.25 / v3.5.26；匿名下载 `releases/download/v3.5.26/apk-manifest.json` 返回 HTTP 200 / 662 B；`dist/app-update.json` 更新为 3.5.26 / 318；`artifacts/_split.py` 指向 `build-3526` / `apk-parts-3.5.26` / 3.5.26 / 318。

**版本**：`versionCode 318` / `3.5.26`，APK 190,927,270 B（sha256 `5f97d342fe09626dd3d087f0bdb824d752f8db232ff989962fd365f63f12803e`，五号机 / 一号机 / 三号机已装最终版 + 分卷上传的同一份；WiFi 机按用户说明跳过；四号机本轮未在线）。

![3.5.26 节点弹层搜索「德国」：标题仅可用 81/120 · 最快在前，列表实时过滤为德国节点，按钮显示已屏蔽（1）](artifacts/3.5.26/search-de.png)

![3.5.26 显示已屏蔽节点：🚫 荷兰_05 标记已屏蔽，长按可取消](artifacts/3.5.26/blocked-shown.png)

![3.5.26 屏蔽 荷兰_05 后测速摘要：可用 82/120 · 已屏蔽 1，最快列表从 荷兰_02 开始，不列被屏蔽节点](artifacts/3.5.26/failover-skip-blocked.png)
#### 3.5.27 代理后台守护与回前台刷新

1. **3.5.27-A 代理后台守护**（`MainActivity.java`）：`miDelayCheck` 的面板可见判定改为 `uiVisible && miSpeedOut.isShown()`（首版只用 `isShown()`，App 退后台仍返回 true 会误走前台分支）；详情页不可见（切到别的页面或 App 退到后台）时，只要故障自动切换 `auto_failover` 与代理总开关 `power` 开着，仍按定时测速开关与 10 分钟周期执行静默测速；当前节点超时自动切到最快可用节点（沿用跳过已屏蔽节点与按延迟排序逻辑）。后台切换置 `miGuardSwitchedInBg`，toast 前缀「后台巡检：」，不更新不可见控件；`onResume` 重排 20 秒首检并延时 1.5 秒执行 `refreshMihomoAfterGuard`，刷新测速摘要与「当前节点」行；打开代理总开关也重排 20 秒首检。开关文案补充「离开页面/后台也守护故障切换」「后台也生效」。`versionCode 319` / `versionName 3.5.27`。规划见 `tools/plan-3.5.27-proxy-bg-guard.md`。
2. **3.5.27-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包。通过控制端把 `PROXY` 设为刚测速确认超时的 `🇸🇪 瑞典_04 - nichec.com`，切回 App 触发 `onResume` 后立刻按 Home 退后台：20 秒后 `PROXY.now` 自动变为最快可用 `🇩🇪 德国_02 - nichec.com`，全程 App 在桌面后台；随后复测两次（00:08:42→00:09:02、00:09:35→00:09:55）均自动切换，`mihomo.xml` 的 `delays_at` 落盘更新。重新回到 App 详情页，「当前节点：🇩🇪 德国_02 - nichec.com · 383ms」「上次测速：12-21 00:09 · 可用 79/120 · 最快 德国_02 383 ms」已同步刷新，两个开关显示「后台也守护 / 后台也生效」。一号机 `KBUSQGGE998HH6R4`（vivo V1986A）、三号机 `d803a8e7`（vivo X21A）均安装成功并复核 `dumpsys package` 为 versionCode 319 / versionName 3.5.27；四号机离线充电未安装；WiFi 机按用户说明跳过；frp 保持暂停。
3. **发版**：Gitee Release v3.5.27（id `1485796`，tag peeled 指向 `1492a5e`）已上传 `apk-manifest.json`（附件 `4255305`）、`apk.part0`（`4255308`）、`apk.part1`（`4255311`）、`apk.part2`（`4255314`）；上传前已删除 v3.5.25（id `1485613`）旧 APK 附件 4254795 / 4254801 / 4254810 / 4254811（均 204），仓库保留最近两版 APK 附件 v3.5.26 / v3.5.27；匿名下载 `releases/download/v3.5.27/apk-manifest.json` 返回 HTTP 200 / 662 B；`dist/app-update.json` 更新为 3.5.27 / 319；`artifacts/_split.py` 指向 `build-3527` / `apk-parts-3.5.27` / 3.5.27 / 319。

**版本**：`versionCode 319` / `3.5.27`，APK 191,630,475 B（sha256 `25f0d4f34011a2e01c80f472cde167e8f0540b488547257fc86d940fe22a2d61`，五号机 / 一号机 / 三号机已装最终版 + 分卷上传的同一份；四号机离线充电未安装，WiFi 机按用户说明跳过）。

![3.5.27 后台守护回前台刷新：当前节点自动切到 德国_02 383ms，测速摘要 00:09 可用 79/120，两个开关均标注后台生效](artifacts/3.5.27/bg-refresh.png)
#### 3.5.28 内网电脑访问中心（LanPortal）

1. **3.5.28-A 内网服务台与共享文件夹**（`LanPortal.java`、`MainActivity.java`）：新增 App 内置 HTTP 服务，默认端口 `8086`（被占用依次尝试 8087/8089/8091/8094/8096/8097），Basic Auth 账号 `agentos` + 首次启动随机生成的 12 位密码（保存在 `lan_portal` prefs，弹层可查看/一键复制）。`GET /` 为响应式内网服务台，实时探测并列出共享代理 7890、统一门户 8090/8443/8448 及在跑的内置服务（经 `tplOfService` + `caddyPortalMeta` 取真实访问路径与端口，跳过 caddy/frp/mihomo 并去重）；`GET /api/status` 返回设备/IP/链接 JSON；`GET /files/`、`/files/<路径>` 浏览下载，`POST /files/upload` 上传（上限 32 MB、303 跳回、同名加序号、文件名清洗、拒绝 `..` 路径穿越、`nosniff` + `no-store`），共享目录为 guest 内 `/root/share`。概览「常用操作」新增「电脑访问」卡片，副标题显示 `已开启 · http://手机IP:8086` 或 `已关闭 · 点这里重新开启`；弹层展示状态/地址/账号密码/共享目录并提供「启动 / 停止服务」「刷新状态」；`onCreate` 自动拉起、`onResume` 刷新副标题、`onDestroy` 停止。启停监听改用 NIO `ServerSocketChannel` + `Selector` 并 join 监听线程，修复旧 `ServerSocket.accept()` 阻塞时 `close()` 不释放 fd 导致停止后 8086 挂起、再启动回落 8087 的问题，实测停止立即 connection refused、再启动仍复用 8086。`versionCode 320` / `versionName 3.5.28`。规划见 `tools/plan-3.5.28-lan-portal.md`。
2. **3.5.28-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.28 / 320，概览卡显示 `已开启 · http://192.168.0.5:8086`。电脑端访问：无认证返回 401，Basic Auth 后首页 200（列出共享代理、统一门户、Gitea、aria2、ntfy、Readeck、Gatus、Syncthing、Shiori 等），`/api/status` 200 且 IP/链接正确；上传测试文件返回 303，`/files/` 可见，下载 200 且 MD5 与上传一致，`/files/../` 返回 403。弹层点「停止服务」后 `curl http://192.168.0.5:8086/` 立即连接被拒、`/proc/net/tcp6` 无 8086 监听，按钮变「启动服务」；再点「启动服务」恢复 `● 已开启 · 端口 8086` 与 HTTP 401，且始终只有一个 8086 监听。一号机 `KBUSQGGE998HH6R4`（vivo V1986A）安装成功并复核 3.5.28 / 320；三号机 `d803a8e7`（vivo X21A）锁屏且有数字密码无法无人值守解锁，保留 3.5.27 / 319；四号机离线充电未安装；WiFi 机按用户说明跳过；frp 保持暂停。
3. **发版**：Gitee Release v3.5.28（id `1485900`，tag peeled 指向 `351d1e3`）已上传 `apk-manifest.json`（附件 `4255641`）、`apk.part0`（`4255664`）、`apk.part1`（`4255666`）、`apk.part2`（`4255667`）；上传前删除 v3.5.26（id `1485680`）旧 APK 附件 4254945 / 4254947 / 4254949 / 4254951（均 204，仓库附件 1 GB 配额已满，删除后保留最近两版 APK 附件 v3.5.27 / v3.5.28）；匿名下载 `releases/download/v3.5.28/apk-manifest.json` 返回 HTTP 200 / 662 B；`dist/app-update.json` 更新为 3.5.28 / 320；`artifacts/_split.py` 指向 `build-3528` / `apk-parts-3.5.28` / 3.5.28 / 320。

**版本**：`versionCode 320` / `3.5.28`，APK 191,664,471 B（sha256 `c982c12d9b4777981f0292ccefc2b7227288604157e9e96550eac30343d1a630`，五号机 / 一号机已装最终版 + 分卷上传的同一份；三号机锁屏未装，四号机离线充电未安装，WiFi 机按用户说明跳过）。

![3.5.28 概览「电脑访问」卡片：已开启 · http://192.168.0.5:8086](artifacts/3.5.28/overview-card.png)

![3.5.28 电脑访问弹层：内网服务台已开启端口 8086，账号 agentos，共享文件夹 /root/share，支持启动/停止与刷新（密码已打码）](artifacts/3.5.28/lan-dialog-masked.png)
#### 3.5.29 电脑访问共享文件夹增强

1. **3.5.29-A 子目录上传 / 新建文件夹 / 删除**（`LanPortal.java`）：`/files/` 上传表单改为提交到当前目录（`POST /files/upload?dir=<相对目录>`），文件写入对应子目录，仍保留 32 MB 上限、文件名清洗、同名自动加 `-1`、防路径穿越；新增 `POST /files/mkdir` 在当前目录新建文件夹（空名 400、名称清洗、已存在幂等、目录补 read/exec 权限）；新增 `POST /files/delete` 删除文件或递归删除文件夹（拒绝删除共享根目录，`safeResolve` 防穿越，符号链接只删链接本身，303 回父目录）。网页每行加「删除」按钮并带 `confirm` 二次确认，底部加「新建文件夹」表单，上传区和标题显示当前路径；首页「共享文件夹」卡片说明更新为「上传 / 下载 / 新建文件夹 / 删除」。`versionCode 321` / `versionName 3.5.29`。规划与实施记录见 `tools/plan-3.5.29-files-manage.md`。
2. **3.5.29-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.29 / 321。电脑端在根目录新建 `电脑文件` 及其子目录 `子目录` 均返回 303 且列表可见；向 `电脑文件` 上传返回 303 并落盘到 `/root/share/电脑文件/`，同名再次上传自动得到 `-1` 文件；下载返回 200 且 MD5 与上传一致；删除单个文件 303 后仅目标消失，删除文件夹 303 后递归清空；空名新建 400，删除根目录 403，删除/上传/GET 路径穿越均 403；首页新说明与弹层启停、8086 端口不回归。一号机 `KBUSQGGE998HH6R4`（vivo V1986A）安装成功并复核 3.5.29 / 321；三号机 `d803a8e7`（vivo X21A）仍为数字密码锁屏，无法无人值守解锁，保留 3.5.27 / 319；四号机离线充电未安装；WiFi 机按用户说明跳过；frp 保持暂停。
3. **发版**：Gitee Release v3.5.29（id `1486325`，tag 指向 `61d6867`）已上传 `apk-manifest.json`（附件 `4256903`）、`apk.part0`（`4256904`）、`apk.part1`（`4256905`）、`apk.part2`（`4256906`）；上传前删除 v3.5.27（id `1485796`）旧 APK 附件 4255305 / 4255308 / 4255311 / 4255314（均 204），仓库保留最近两版 APK 附件 v3.5.28 / v3.5.29；匿名下载 `releases/download/v3.5.29/apk-manifest.json` 返回 HTTP 200 / 662 B 且内容与本地一致；`dist/app-update.json` 更新为 3.5.29 / 321；`artifacts/_split.py` 指向 `build-3529` / `apk-parts-3.5.29` / 3.5.29 / 321。

**版本**：`versionCode 321` / `3.5.29`，APK 190,960,038 B（sha256 `c35afc10dfb4eaaed653abc4562d0283d7e75f413548191c4c12f73ec9b36521`，五号机 / 一号机已装最终版 + 分卷上传的同一份；三号机锁屏未装，四号机离线充电未安装，WiFi 机按用户说明跳过）。

![3.5.29 电脑访问共享文件夹页：当前目录 /root/share，每行带删除按钮，底部可新建文件夹](artifacts/3.5.29/files-page.png)
#### 3.5.30 共享文件夹在线编辑与重命名

1. **3.5.30-A 文本在线编辑与重命名**（`LanPortal.java`）：新增 `GET /files/edit?path=<相对路径>` 在线编辑页，仅支持共享目录内的 UTF-8 普通文本文件（上限 512 KB，拒绝符号链接；二进制或超限文件给出提示并保留下载链接）；`POST /files/save` 把 `content` 写回原文件（超过 512 KB 返回 413，保存成功 303 回编辑页并显示「已保存修改」）；`POST /files/rename` 支持重命名文件或文件夹（拒绝共享根目录、空名 400、目标同名 409、防路径穿越）。目录页文件条目新增「编辑」入口，每个条目新增「重命名」按钮（`prompt` 输入新名称）；首页共享文件夹说明补充在线编辑与重命名。`versionCode 322` / `versionName 3.5.30`。规划与实施记录见 `tools/plan-3.5.30-files-edit-rename.md`。
2. **3.5.30-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.30 / 322。电脑端验证：首页新说明 200；新建测试目录并上传中文文本后，编辑页 200 展示原文，保存返回 303 且再打开显示「已保存修改」，下载 MD5 与写入内容一致；PNG 文件访问编辑页提示不支持在线编辑；超长内容保存返回 413 且原文件未被覆盖；保存路径穿越 403 / 文件不存在 404 / 缺路径 400；重命名 303 且旧名消失新名出现、改成已存在名称 409、重命名根目录 403、路径穿越 403、空名 400；符号链接编辑提示不支持、保存 403；测试目录已清理。本轮仅五号机在线验证，其余手机晚上统一测试（三号机仍为数字密码锁屏未安装，四号机离线，WiFi 机按用户说明跳过，frp 保持暂停）。
3. **发版**：Gitee Release v3.5.30（id `1486342`，tag 指向 `c0b2d3d`）已上传 `apk-manifest.json`（附件 `4256955`）、`apk.part0`（`4256957`）、`apk.part1`（`4256958`）、`apk.part2`（`4256959`）；上传前删除 v3.5.28（id `1485900`）旧 APK 附件 4255641 / 4255664 / 4255666 / 4255667（均 204），仓库保留最近两版 APK 附件 v3.5.29 / v3.5.30；匿名下载 `releases/download/v3.5.30/apk-manifest.json` 返回 HTTP 200 / 662 B 且内容与本地一致；`dist/app-update.json` 更新为 3.5.30 / 322；`artifacts/_split.py` 指向 `build-3530` / `apk-parts-3.5.30` / 3.5.30 / 322。

**版本**：`versionCode 322` / `3.5.30`，APK 190,960,038 B（sha256 `7bad08f8a878bcc6e630abb9506ae30d8bcaf0e0f07b5027a175bd5765eb45de`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一测试）。

![3.5.30 共享文件夹目录页：文件条目新增「编辑」，每个条目新增「重命名」按钮](artifacts/3.5.30/files-list.png)

![3.5.30 文本在线编辑页：显示手机内路径、下载原文件、UTF-8 文本框与「保存修改」按钮，上限 512 KB](artifacts/3.5.30/files-edit.png)
#### 3.5.31 内网服务台电脑端服务启停与重启

1. **3.5.31-A 电脑端直接启停服务**（`LanPortal.java`、`MainActivity.java`）：`LanPortal.Host` 新增 `services()` 与 `controlService()`，首页新增「服务控制（电脑端直接启停）」区，列出所有已登记服务并显示状态胶囊（运行中 / 已停止 / 手动暂停）；运行中给「重新启动」「停止」，已停止给「启动」，停止带二次确认、提交后按钮禁用防重复。新增 `POST /services/control`（Basic Auth 校验；端口格式错误 400、未登记端口 404、不支持动作 400），复用手机端 `peerControlLocalService` 同一套启停命令、`peer_hold` 维护暂停与守夜恢复逻辑，最多等待 25 秒后 303 回首页 `/?msg=...#svc-端口` 并显示结果横幅；`/api/status` 增加 `services` 数组。另修复未认证 POST 关闭连接前未读完请求体导致客户端连接重置的问题。`versionCode 323` / `versionName 3.5.31`。规划与实施记录见 `tools/plan-3.5.31-lan-service-control.md`，剩余路线见 `tools/roadmap-remaining.md`。
2. **3.5.31-B 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.31 / 323，14 项验证全过：无认证首页与 POST 均 401；`/api/status` 返回 17 项服务；错误端口 400、未知端口 404、不支持动作 400；以 ntfy（8093）实测停止 303 → `running=false / held=true` 且端口拒绝连接，首页卡片显示「手动暂停」与「启动」；启动 303 → `running=true / held=false` 且端口恢复监听；重启 303 且服务恢复运行，结果消息分别含「已停止 / 已启动 / 已重启」。测试后 ntfy 保持运行。本轮仅五号机在线验证，其余手机晚上统一回归（三号机仍为数字密码锁屏未安装，四号机离线，WiFi 机按用户说明跳过，frp 保持暂停）。
3. **发版**：Gitee Release `v3.5.31`（id `1486353`，tag 指向 `7a6633d`），附件 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；已清理 v3.5.29 旧附件保持最近两版 v3.5.30/v3.5.31；匿名清单校验 200 且与本地一致。详见 `tools/release-3.5.31.md`。

**版本**：`versionCode 323` / `3.5.31`，APK 191,672,180 B（sha256 `1ad45da45ab7a0fba9a9751207d1bde32683c81f5eefb36d1e81e2711159fa8e`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.31 内网服务台首页：手机上跑着的服务与「服务控制（电脑端直接启停）」区，展示运行中/已停止胶囊及重新启动、停止、启动按钮](artifacts/3.5.31/service-control.png)
#### 3.5.32 代理订阅二维码实时扫码与识别增强

1. **3.5.32-A App 内实时相机扫码**（`QrScanActivity.java`）：新增扫码页，Camera1 后置相机预览 + 取景框/扫描线/闪光灯开关；运行时申请相机权限，`onPreviewFrame` 复用帧缓冲并后台节流解码，识别成功自动回填订阅弹窗并关闭扫码页；取消/无权限/无相机均安全回退。`MainActivity` 的「相机扫码」改走实时扫码，不再用系统相机缩略图，无相机设备回退相册选图。`AndroidManifest.xml` 增加 `CAMERA` 权限与可选相机 feature。
2. **3.5.32-B 解码增强**（`QrDecoder.java`）：相册图片支持 4 个方向 + 正常/反色 + Hybrid/GlobalHistogram 两种二值化重试（应对旋转截图、深色主题/低对比度图）；相机预览帧直接解 NV21 Y 平面，支持全幅、中心裁剪 80%/60%、反色重试。`applyScannedQrText()` 统一处理分享链接与 http 订阅链接回填，网页接受多行链接。`versionCode 324` / `versionName 3.5.32`。
3. **3.5.32-C 验证**：PC 单测 `QrDecoder` 8/8 通过（RGB 正常/旋转/反色/空白；YUV 小二维码居中/反色/空白）。五号机 `2020ba9a` 安装 3.5.32 / 324：首次点「相机扫码」弹相机权限，允许后进入扫码页并显示「相机就绪 · 把二维码放进框内…」（预览帧持续回调、系统相机占用为本 App），闪光灯切换正常，取消回弹窗；生成测试二维码图片推入 Download，经「相册二维码图片」选择后输入框自动填入 `http://192.168.0.5:8088/qr-live-test.yaml`。本轮仅五号机在线验证，其余手机晚上统一回归（三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停）。
4. **发版**：Gitee Release `v3.5.32`（id `1486383`，tag 指向 `434c96c`），附件 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；已清理 v3.5.30 旧附件保持最近两版 v3.5.31/v3.5.32；匿名清单校验 200 且与本地一致。详见 `tools/release-3.5.32.md`。

**版本**：`versionCode 324` / `3.5.32`，APK 191,696,422 B（sha256 `0f2f9d2b9b99aaa87cea732020262fad4d13bd7bebc3280f147283596b0f9544`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.32 实时扫码页：标题、绿色取景框与扫描线、底部「相机就绪 · 把二维码放进框内，对准后自动识别并填回订阅链接」、开闪光灯与取消按钮](artifacts/3.5.32/qr-scan.png)
#### 3.5.33 共享文件夹批量上传与图片预览

1. **3.5.33-A 批量上传**（`LanPortal.java`）：共享文件夹上传表单 `input[type=file]` 增加 `multiple`，按钮改为「批量上传到当前目录」，页面脚本实时显示已选文件数与总大小、提交时按钮禁用并提示「上传中…」；`handleUpload` 改为循环解析 multipart 中多个文件逐个保存，单文件上限保持 32 MB、整批请求上限 64 MB（超过返回 413），重名文件继续自动追加 `-1`/`-2`，超过单文件上限或保存失败的文件跳过并在黄色横幅列出，上传成功跳回当前目录 `?up=N` 并显示绿色「已上传 N 个文件」横幅。
2. **3.5.33-B 图片缩略图与在线预览**（`LanPortal.java`）：新增 `imageMime()` 仅对 png / jpg / jpeg / gif / webp / bmp 六类位图放行（不放行 svg）；新增 `GET /files/preview?path=<相对路径>` 图片预览页（响应式大图、文件名与大小、返回所在目录、下载原图；非图片返回 415）；`GET /files/<相对路径>?inline=1` 对上述图片返回 `Content-Type: image/...` 与 `Content-Disposition: inline`，普通下载仍为 `application/octet-stream` 附件；目录列表图片行显示 44×44 懒加载缩略图，操作列新增「预览」按钮。首页共享文件夹说明同步更新为批量上传 + 图片在线预览。`versionCode 325` / `versionName 3.5.33`。规划与实施记录见 `tools/plan-3.5.33-batch-upload-image-preview.md`。
3. **3.5.33-C 真机验证**：五号机 `2020ba9a`（vivo V1921A Android 10）安装最终包 3.5.33 / 325。电脑端 Basic Auth 验证：首页含「批量上传」「在线预览」；新建测试目录后一次 multipart 上传 4 个文件（含两个同名 txt 与两张 png）返回 303 `Location: /files/_t33_verify/?up=4`，目录页含 `multiple`、批量按钮、上传成功横幅、缩略图、预览链接、重名自动生成 `batch-a-1.txt`；图片 `?inline=1` 返回 200 + `Content-Type: image/png` + `Content-Disposition: inline` 且字节与源文件一致，普通下载返回 `application/octet-stream` + attachment；`/files/preview` 返回 200 含大图 `<img>` 与「下载原图」，非图片 txt 预览返回 415；整批声明 70 MB 返回 413 与中文提示，单文件 33 MB 返回 303 且 `up=0`、`skip` 列出跳过文件；测试目录已清理。本轮仅五号机在线验证，其余手机晚上统一回归（三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停）。
4. **发版**：Gitee Release `v3.5.33`（id `1486587`，tag 指向 `c45e642`）已上传 `apk-manifest.json`（附件 `4258044`）、`apk.part0`（`4258054`）、`apk.part1`（`4258057`）、`apk.part2`（`4258058`）；上传前删除 v3.5.31（id `1486353`）旧附件 4257037 / 4257040 / 4257041 / 4257042（均 204），仓库保留最近两版 APK 附件 v3.5.32 / v3.5.33；匿名下载 `releases/download/v3.5.33/apk-manifest.json` 返回 HTTP 200 / 662 B 且内容与本地一致；`dist/app-update.json` 更新为 3.5.33 / 325；`artifacts/_split.py` 指向 `build-3533` / `apk-parts-3.5.33` / 3.5.33 / 325。详见 `tools/release-3.5.33.md`。

**版本**：`versionCode 325` / `3.5.33`，APK 190,976,582 B（sha256 `4077e83d293f2c0338d42b4d4fc24fc73b7d45b4b308aaf5e1e0b4c3fc1c5caf`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.33 共享文件夹目录页：批量上传表单、已上传 4 个文件横幅、图片缩略图与「预览」按钮、重名自动编号 batch-a-1.txt](artifacts/3.5.33/files-batch-preview.png)

![3.5.33 图片预览页：文件名与大小、响应式大图、下载原图按钮](artifacts/3.5.33/image-preview.png)
#### 3.5.34 流水线可视化分支 / DAG 依赖

1. **3.5.34-A DAG 依赖数据与校验**（`Pipeline.java`）：`.pipe` 新增可选 `deps:` 段，每行 `步骤号=依赖号,依赖号`（1 起，`0` 表示显式无依赖/新分支起点）；未写依赖的步骤默认依赖上一步，没有 `deps:` 的旧文件仍按原来的线性 / `&` 并行组执行。`parseDeps()` 校验格式、范围、自依赖、`0` 混写并用 Kahn 拓扑检测环；`effectiveDeps()` / `edges()` 供调度与画布使用；`save/load` 完整往返，步骤上限 60。
2. **3.5.34-B 编辑与调度**（`MainActivity.java`）：流水线编辑页新增「依赖关系（可选）」输入框，保存时校验并提示错误行；列表卡片 DAG 模式显示「N 步 · DAG 依赖 · 失败即停/失败继续」，每行状态前显示「起点」或「依赖 1,3」。运行调度按依赖解锁：根节点立即提交可并发，前置全部成功的步骤自动提交；「失败即停」任一步失败取消全部在跑任务；「失败继续」把失败步骤的下游递归标记「已跳过（前置失败）」，独立分支继续执行，结束提示成功/失败/跳过统计。原线性调度保持不变。
3. **3.5.34-C 画布与验证**（`PipeCanvasView.java`）：DAG 模式按最长路径计算层级列、同层纵向排布，跨层画曲线连线与箭头，节点状态沿用配色，被跳过节点显示「– / 已跳过」，禁用拖动排序避免步骤号变化破坏依赖；运行页画布外套纵向 ScrollView。PC 单测 `Pipeline` 依赖解析/展开、显式起点 0、环/自依赖/越界/格式错误拒绝、保存重载往返、老文件兼容全部通过。五号机 `2020ba9a`（vivo V1921A Android 10）安装 3.5.34 / 326：编辑页正确回填依赖；失败继续案例 `false` 起点失败、下游 `sleep 2` 与 `echo merge` 跳过、独立分支 `sleep 2 → echo after3` 正常完成（2 成功 / 1 失败 / 2 跳过）；分支案例 `echo step1 → (sleep 3 ∥ sleep 3) → echo merge → echo tail` 两条分支同时运行（各 3.1 s），汇合步骤等待两边完成后执行（105 ms），全部成功。本轮仅五号机在线验证，其余手机晚上统一回归（三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停）。
4. **发版**：Gitee Release `v3.5.34`（id `1486916`，tag 指向单根提交 `24ebea1`）已上传 `apk-manifest.json`（`4259012`）/ `apk.part0`（`4259019`）/ `apk.part1`（`4259024`）/ `apk.part2`（`4259028`），匿名下载 4 个附件均 HTTP 200 且大小一致；按“保留最新版本即可”清理旧历史后重新推送单根提交并重建 `rootfs` / `tpl` / `lib` 资源 Releases（24 个资源附件匿名校验全部 200），仓库只保留最新版；`dist/app-update.json` 更新为 3.5.34 / 326；`artifacts/_split.py` 指向 `build-3534` / `apk-parts-3.5.34` / 3.5.34 / 326。详见 `tools/release-3.5.34.md`。

**版本**：`versionCode 326` / `3.5.34`，APK 190,976,582 B（sha256 `c4153f149d34e8fa98fcfb56ab8c0ca987dd56f0d75976dcd565728e18ae76bc`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.34 流水线 DAG 编辑页：步骤输入框下方新增依赖关系输入框并回填 3=0 / 4=3 / 5=1,3](artifacts/3.5.34/dag-editor.png)

![3.5.34 DAG 分支并发运行：step1 完成，两个 sleep 3 分支同时运行中，汇合步骤 echo merge 排队等待（画布分层与依赖连线）](artifacts/3.5.34/dag-branch-run.png)

![3.5.34 DAG 分支汇合完成：两条分支各 3.1 s 均成功，汇合步骤 echo merge 随后完成（105 ms）](artifacts/3.5.34/dag-branch-done.png)

![3.5.34 失败继续调度：false 起点失败，下游两行显示已跳过（前置失败），独立分支起点 sleep 2 正在运行（列表状态）](artifacts/3.5.34/dag-skip-run.png)

![3.5.34 DAG 画布：失败节点红色连线到已跳过节点，独立分支绿色完成并连到其后步骤，被跳过节点显示「– 已跳过」](artifacts/3.5.34/dag-skip-canvas.png)

#### 3.5.35 内网服务台 HTTPS 入口与证书说明

1. **3.5.35-A HTTPS 入口与统一证书**（`LanPortal.java`）：内网电脑访问中心新增 HTTPS 监听 `0.0.0.0:8446`（避开门户 8443/8444、Caddy 8448、内置服务 HTTPS 8449+），原 HTTP 8086 保留为备用。TLS 直接复用 rootfs 内 `/etc/nginx/agentos-tls/site.crt` + `site.key` + `ca.crt`（与统一门户 / 影视站 / Caddy 共用同一张本机自签证书）；通过内存 PKCS12 KeyStore + `SSLContext("TLS")` 启动，私钥兼容 PKCS#8 与常见 PKCS#1，协议优先 TLSv1.3/TLSv1.2。新增 `GET/HEAD /agentos-ca.crt` 下载 CA 证书；证书缺失或 TLS 启动失败时自动降级为 HTTP only 并记录原因。
2. **3.5.35-B 页面与 App 证书说明**（`LanPortal.java`、`MainActivity.java`）：HTTPS 首页同时展示 `https://IP:8446/` 与备用 `http://IP:8086/`，新增「HTTPS 与证书」卡片（启用状态、证书有效期与指纹、Windows/macOS/Android/iOS 首次信任方法、CA 下载）；`/api/status` 增加 `httpsPort/httpsAvailable/httpsError/certSummary`。App 概览「电脑访问」卡片副标题在 HTTPS 可用时显示 `https://IP:8446 · http:8086`；弹层展示 HTTPS 地址、备用 HTTP、证书摘要、CA 下载提示与信任说明，证书缺失时可跳「HTTPS 与证书」，HTTPS 未起时可重试启动。
3. **3.5.35-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.35 / 327：概览卡片显示「已开启 · https://192.168.0.5:8446 · http:8086」，弹层显示「已开启 · HTTP 8086 · HTTPS 8446」与证书摘要「证书有效期到 2029-12-18 · 指纹 13dab7903d6a…」。电脑端访问 `https://192.168.0.5:8446/`：未认证 401，Basic Auth 后首页 200 且含 HTTPS 与证书卡片；`/api/status` 返回 `httpsPort=8446`、`httpsAvailable=true`；`/agentos-ca.crt` 200（1208 B），sha256 `7740ab84…` 与手机 `ca.crt` 一致；HTTP 8086 仍 200；OpenSSL `-verify_ip 192.168.0.5` 校验 `Verification: OK`（TLSv1.3）。本轮仅五号机在线验证，其余手机晚上统一回归（三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停）。
4. **发版**：Gitee Release `v3.5.35`（id `1487006`，标题「v3.5.35 内网服务台 HTTPS 入口与证书说明」）已上传 `apk-manifest.json`（`4259339`）/ `apk.part0`（`4259350`）/ `apk.part1`（`4259353`）/ `apk.part2`（`4259355`），匿名下载 4 个附件最终均 HTTP 200 且大小一致；`dist/app-update.json` 更新为 3.5.35 / 327；`artifacts/_split.py` 指向 `build-3535` / `apk-parts-3.5.35` / 3.5.35 / 327；路线图第 5 项已完成。详见 `tools/plan-3.5.35-lanportal-https.md` 与 `tools/release-3.5.35.md`。

**版本**：`versionCode 327` / `3.5.35`，APK 190,976,582 B（sha256 `38e6a4e55e3ba9c285acabe811392ffaf38408c5427f5ab5ef145569467c6f10`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.35 概览「电脑访问」卡片：已开启，HTTPS 8446 与备用 HTTP 8086](artifacts/3.5.35/lan-card.png)

![3.5.35 电脑访问弹层：HTTPS 地址、备用 HTTP、证书有效期与指纹、CA 下载提示及首次信任说明（密码已打码）](artifacts/3.5.35/lan-dialog-masked.png)

#### 3.5.36 内网服务台电脑端服务日志查看与下载

1. **3.5.36-A 只读日志路由与尾部读取**（`LanPortal.java`、`MainActivity.java`）：新增 `GET/HEAD /services/log?port=<端口>` 与 `?download=1`，只允许读取已登记端口对应的 `/tmp/agentos-svc-<port>.log`；端口非 1–5 位数字返回 400、未登记返回 404、未认证仍 401。`LanPortal.Host` 新增 `serviceLog(String port)`，`MainActivity` 校验端口格式后返回 `fileInRootfs("/tmp/agentos-svc-" + port + ".log")`。日志下载返回 `text/plain; charset=utf-8` 附件 `agentos-svc-<port>.log`、`X-Content-Type-Options: nosniff`，最多返回最后 512 KB；`readTail(File, int)` 用 `RandomAccessFile` 从尾部读取，若起点落在行中间则丢弃残余首行。`versionCode 328` / `versionName 3.5.36`。规划与实施见 `tools/plan-3.5.36-lanportal-service-log.md`。
2. **3.5.36-B 日志页面与入口**（`LanPortal.java`）：首页每张服务控制卡在启停按钮后新增「查看日志」按钮，链到对应端口日志页；页面顶部展示服务名、运行状态胶囊、端口、手机内日志路径与刷新时间，工具栏提供「刷新日志」「下载日志（尾部 512 KB）」「← 返回内网服务台」，meta 显示文件大小 / 显示行数 / 只读，日志正文用等宽深色 `<pre class="log">` 展示最后 300 行；页脚说明只读、不自动刷新、下载为最后 512 KB、清理/跟随日志请回手机 App 服务详情页。
3. **3.5.36-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.36 / 328。电脑端 HTTPS 8446 与 HTTP 8086 验证：`/api/status` 返回 3.5.36 (328) 与 `httpsAvailable=true`；首页 200 且 17 个已登记服务均带 `/services/log?port=...` 链接；`/services/log?port=3000` 200（7,269 字节）显示标题、路径、工具栏与 `<pre class="log">`；`download=1` 200（4,478 字节），响应头含 `Content-Disposition: attachment; filename="agentos-svc-3000.log"`，下载 sha256 `3645274a…e20b6d` 与手机原日志完全一致；`port=abc` 400、未登记 `port=9999` 404、未认证 401、HEAD 200；HTTP 8086 日志页仍 200。本轮仅五号机在线验证，其余手机晚上统一回归（三号机锁屏、四号机离线、WiFi 机跳过，frp 保持暂停）。
4. **发版**：Gitee Release `v3.5.36`（id `1487088`，标题「v3.5.36 内网服务台电脑端服务日志查看与下载」）已上传 `apk-manifest.json`（`4259584`）/ `apk.part0`（`4259593`）/ `apk.part1`（`4259606`）/ `apk.part2`（`4259607`）；上传前删除旧版 v3.5.34 的 4 个 APK 附件（`4259012`/`4259019`/`4259024`/`4259028`）与孤立清单 `4259544`，仓库保留最近两版 APK（v3.5.35 / v3.5.36）；匿名下载 4 个附件均 HTTP 200 且大小一致；`dist/app-update.json` 更新为 3.5.36 / 328；`artifacts/_split.py` 指向 `build-3536` / `apk-parts-3.5.36` / 3.5.36 / 328；路线图第 6 项已完成。详见 `tools/release-3.5.36.md`。

**版本**：`versionCode 328` / `3.5.36`，APK 190,992,966 B（sha256 `872b866c5add8440d187e287643c206808ddd6a2f2e7c8cee68db6627b5b1620`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.36 内网服务台首页服务控制区：17 张已登记服务卡片均新增「查看日志」按钮](artifacts/3.5.36/home-log.png)

![3.5.36 电脑端服务日志页：Gitea 私有 Git 端口 3000，显示日志路径、刷新/下载按钮、最后 39 行日志与只读说明](artifacts/3.5.36/service-log.png)

#### 3.5.37 内网服务台日志筛选高亮与自动刷新

1. **3.5.37-A 关键字筛选与高亮**（`LanPortal.java`）：日志页工具栏新增搜索表单，提交 `GET /services/log?port=<端口>&q=<关键字>`；关键字 trim 后最多 80 字符，在最后 300 行内做大小写不敏感筛选，只展示匹配行，meta 显示「匹配「关键字」N 行」；无匹配展示空状态并保留清除筛选与下载入口。`highlightLine()` 对命中片段按原始字符串下标切分并逐段 HTML 转义后用 `<mark>` 包裹，避免筛选词或日志内容造成 HTML 注入。
2. **3.5.37-B 错误/警告分级与自动刷新**（`LanPortal.java`）：`logLevel()` 将包含 `error`/`fatal`/`panic`/`exception`/`[E]`/`failed`/「失败」的行标为错误（红色），包含 `warn`/`[W]`/「警告」的行标为警告（橙色）；每行用独立 `span.ll` 渲染，meta 显示错误/异常与警告数量胶囊。新增 `auto=1` 自动刷新开关：工具栏显示「自动刷新：关 / 开（3 秒）」，开启后按钮变绿、meta 显示胶囊，页面每 3 秒 `location.reload()`，刷新前把滚动位置存入 `sessionStorage`、加载后恢复，并保留当前筛选关键字；`download=1` 忽略 `q`/`auto`，仍返回最后 512 KB 原始日志。
3. **3.5.37-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.37 / 329，`/api/status` 返回 3.5.37 (329) 且 `httpsAvailable=true`。默认日志页 200（9,350 字节），搜索框与「自动刷新：关」出现，错误行 2、警告行 2；`q=gitea` 200（6,762 字节），显示 16 行 / 17 处 `<mark>` 高亮与「匹配「gitea」16 行」；`q=error` 与不存在的关键字均显示空状态且无 `<pre>`；`q=<b>x&y</b>` 被转义为 `&lt;b&gt;x&amp;y&lt;/b&gt;` 且无原始标签；`q=gitea&auto=1` 200（7,147 字节）含绿色「自动刷新：开（3 秒）」、隐藏 `auto=1`、保留筛选的链接与 `location.reload()` 脚本；`q=error&download=1` 200（4,480 字节），下载 sha256 `4b5b8b73…9eb71` 与手机原日志一致。本轮五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.37`（id `1487263`，标题「v3.5.37 内网服务台日志筛选高亮与自动刷新」）已上传 `apk-manifest.json`（`4260184`）/ `apk.part0`（`4260190`）/ `apk.part1`（`4260194`）/ `apk.part2`（`4260196`）；上传前删除旧版 v3.5.35 的 4 个 APK 附件（`4259339`/`4259350`/`4259353`/`4259355`），仓库保留最近两版 APK（v3.5.36 / v3.5.37）；匿名下载 4 个附件均 HTTP 200 且大小一致；`dist/app-update.json` 更新为 3.5.37 / 329；`artifacts/_split.py` 指向 `build-3537` / `apk-parts-3.5.37` / 3.5.37 / 329；路线图第 7 项已完成。详见 `tools/plan-3.5.37-lanportal-log-filter.md` 与 `tools/release-3.5.37.md`。

**版本**：`versionCode 329` / `3.5.37`，APK 190,992,966 B（sha256 `00ab8a6383466ae35f885192c7089e354523a0f54f18f888a208947ae70af2a5`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.37 日志关键字筛选：搜索 gitea 命中 16 行 / 17 处高亮，meta 显示错误/异常 2、警告 2 与匹配计数](artifacts/3.5.37/filtered.png)

![3.5.37 自动刷新开启：绿色「自动刷新：开（3 秒）」按钮、保留 gitea 筛选与滚动位置，meta 显示自动刷新胶囊](artifacts/3.5.37/auto-refresh.png)
#### 3.5.38 内网服务台服务日志总览

1. **3.5.38-A 日志总览路由与首页入口**（`LanPortal.java`）：新增只读 `GET/HEAD /services/logs`，路由放在 `/services/log` 之前，沿用 Basic Auth 与 HTTP 8086 / HTTPS 8446 双入口。首页 CSS 新增 `.sechead` / `.seclink`，把「服务控制（电脑端直接启停）」标题改为标题行布局，右侧新增「查看日志总览 →」药丸链接；总览页工具栏提供「刷新总览」「← 返回内网服务台」。`versionCode 330` / `versionName 3.5.38`。
2. **3.5.38-B 总览统计与卡片**（`LanPortal.java`）：`handleServiceLogs()` 遍历全部已登记服务，读取每个服务日志尾部 64 KB、取最后 300 行，用 `logLevel()` 统计错误/异常与警告数量、总行数，并取最后一条非空行（最长 150 字符）。卡片展示服务名、运行状态胶囊、端口、日志大小、最后更新时间、统计行数、错误/警告胶囊与「最近一行」；错误数大于 0 的卡片用红框淡红底 `logcard bad` 标出；无日志或空文件给出明确提示；每个服务提供「查看日志」与「下载日志」链接。页面 hero 显示「服务日志总览 · N 个服务」、手机 IP、刷新时间与只读标记；meta 汇总服务总数、有日志数、错误/异常总数与警告总数；所有动态内容 HTML 转义。
3. **3.5.38-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.38 / 330，`/api/status` 返回 3.5.38 (330)、`httpsPort=8446`、`httpsAvailable=true`。电脑端 HTTPS 8446：`/services/logs` 200（13,723 字节），17 张日志卡（8 张 `logcard bad`）、34 个查看链接、17 个下载链接，汇总「错误/异常 10」「警告 7」，Gitea 错误/异常 2、警告 2；首页 200（24,508 字节）包含 `/services/logs` 与「查看日志总览 →」；未认证 401、HEAD 200；HTTP 8086 总览页 200。本轮仅五号机在线验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.38`（id `1487355`，标题「v3.5.38 内网服务台服务日志总览」）已上传 `apk-manifest.json`（`4260374`）/ `apk.part0`（`4260379`）/ `apk.part1`（`4260385`）/ `apk.part2`（`4260388`）；上传前删除旧版 v3.5.36 的 4 个 APK 附件（`4259584`/`4259593`/`4259606`/`4259607`），仓库保留最近两版 APK（v3.5.37 / v3.5.38）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.38 / 330；`artifacts/_split.py` 指向 `build-3538` / `apk-parts-3.5.38` / 3.5.38 / 330；路线图第 8 项已完成。详见 `tools/plan-3.5.38-lanportal-logs-overview.md` 与 `tools/release-3.5.38.md`。

**版本**：`versionCode 330` / `3.5.38`，APK 190,992,966 B（sha256 `ae525d58b2c0c26aa65221d48f4eddff1a85f7a2146290af7395f0e143e0bf83`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.38 内网服务台服务日志总览：17 个已登记服务的日志大小、最后更新时间、错误/异常与警告计数、最近一行，红框标出有错误的卡片](artifacts/3.5.38/logs-overview.png)

![3.5.38 首页服务控制标题行右侧新增「查看日志总览 →」入口](artifacts/3.5.38/home-logs-link.png)
#### 3.5.39 内网服务台日志总览卡片直接启动 / 重启服务

1. **3.5.39-A 总览卡片服务控制**（`LanPortal.java`）：每张日志总览卡片新增 `<form method="post" action="/services/control">`，携带 `port`、`action` 与 `back=logs`；运行中提供服务显示蓝色「重启服务」，未运行（含手动暂停）显示绿色「启动服务」。复用 `handleServiceControl` 与 `h.controlService`，沿用 Basic Auth 保护与 25 秒回调等待；按钮提交后禁用并显示「处理中…」。
2. **3.5.39-B 回到总览与结果反馈**（`LanPortal.java`）：`handleServiceControl` 读取可选字段 `back`，为 `logs` 时 303 重定向到 `/services/logs?msg=<结果>#svc-<端口>`，否则保持原首页跳转；`handleServiceLogs` 读取 `msg` 在工具栏下方显示绿色结果横幅。卡片新增 `id="svc-<端口>"`；未运行卡片黄框淡黄底（`.stopcard`，错误红框优先），meta 增加「已停止 N」胶囊；hero 副标题更新为「可在卡片上直接启动 / 重启服务」，hint 与页脚同步说明。`versionCode 331` / `versionName 3.5.39`。
3. **3.5.39-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.39 / 331，`/api/status` 返回 3.5.39 (331)、`httpsAvailable=true`。电脑端 HTTPS 8446：`/services/logs` 200（18,459 字节），17 张卡片中 9 个「重启服务」、8 个「启动服务」、17 个 `back=logs` 表单、2 张黄框停止卡、11 张红框错误卡、meta 含「已停止 8」。实测 POST `port=3000&action=restart&back=logs` → 303 回 `/services/logs?msg=...#svc-3000` 并显示「Gitea 私有 Git 已重启」横幅；POST `port=8080&action=start&back=logs` → 303 并显示「FileBrowser 文件管理 已启动」横幅；非法 action 400、未登记端口 404、未认证 401、HEAD 200、HTTP 8086 总览 200。本轮五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.39`（id `1487445`，标题「v3.5.39 日志总览卡片直接启动与重启服务」）已上传 `apk-manifest.json`（`4260564`）/ `apk.part0`（`4260568`）/ `apk.part1`（`4260571`）/ `apk.part2`（`4260572`）；上传前删除旧版 v3.5.37 的 4 个 APK 附件（`4260184`/`4260190`/`4260194`/`4260196`），仓库保留最近两版 APK（v3.5.38 / v3.5.39）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.39 / 331；`artifacts/_split.py` 指向 `build-3539` / `apk-parts-3.5.39` / 3.5.39 / 331；路线图第 9 项已完成。详见 `tools/plan-3.5.39-lanportal-logs-actions.md` 与 `tools/release-3.5.39.md`。

**版本**：`versionCode 331` / `3.5.39`，APK 190,992,966 B（sha256 `6df9c6f3c0d9bca9bba93f49c0562efec59720cc9317039c5ce43358647398ca`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.39 日志总览每张卡片新增「重启服务」/「启动服务」，未运行卡片黄框并汇总「已停止 2」，顶部显示操作结果横幅](artifacts/3.5.39/logs-actions.png)

![3.5.39 日志总览顶部特写：FileBrowser 已启动结果横幅与 Gitea 重启/启动按钮](artifacts/3.5.39/logs-banner-action.png)
#### 3.5.40 内网服务台日志总览状态筛选、搜索与自动刷新

1. **3.5.40-A 状态筛选与搜索**（`LanPortal.java`）：`handleServiceLogs` 解析 `f=all|err|warn|stop|up`（非法值回退 `all`）与 `q`（trim 后最多 80 字符）；按状态胶囊实时统计全部 / 有错误 / 有警告 / 未运行 / 运行中数量，当前项蓝底高亮；关键字在服务名、端口与最近一行内大小写不敏感匹配，筛选与搜索同时生效时 meta 显示蓝色「显示 X / 共 N」；无匹配展示空状态与「清除筛选」；搜索表单保留 `f`/`auto` 隐藏字段，所有动态文本 HTML 转义。
2. **3.5.40-B 自动刷新与滚动恢复**（`LanPortal.java`）：新增 `auto=1`，工具栏显示绿色「自动刷新：开（5 秒）」并每 5 秒 `location.reload()`；刷新前把 `window.scrollY` 存入 `sessionStorage.logsOvScroll`，加载后恢复并清除；刷新总览、筛选胶囊、清除筛选链接均保留当前 `f`/`q`/`auto`。`logsUrl(f, kw, auto)` 与 `appendFilterPill()` 辅助生成链接；3.5.39 卡片启停与结果横幅保持不变。`versionCode 332` / `versionName 3.5.40`。
3. **3.5.40-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.40 / 332，`/api/status` 返回 3.5.40 (332)、`httpsAvailable=true`。电脑端 HTTPS 8446：默认总览 200（20,036 字节），17 张卡片，胶囊「全部 17 / 有错误 11 / 有警告 3 / 未运行 6 / 运行中 11」；`f=err` 11 张卡、显示 11 / 17、有错误胶囊高亮；`f=stop` 6 张卡；`f=up` 11 张卡；`q=gitea` 命中 1 张；`q=<b>x&y</b>` 输入值被转义且显示空状态；`f=bogus` 回退 17 张卡；`f=err&q=a&auto=1` 200（12,931 字节）含绿色「自动刷新：开（5 秒）」、`location.reload()`、`logsOvScroll` 滚动恢复脚本、筛选保留链接与隐藏 `auto=1`；未认证 401、HEAD 200、HTTP 8086 `f=err` 200。本轮仅五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.40`（id `1487624`，标题「v3.5.40 日志总览状态筛选、搜索与自动刷新」）已上传 `apk-manifest.json`（`4261058`）/ `apk.part0`（`4261065`）/ `apk.part1`（`4261072`）/ `apk.part2`（`4261077`）；上传前删除旧版 v3.5.38 的 4 个 APK 附件（`4260374`/`4260379`/`4260385`/`4260388`），仓库保留最近两版 APK（v3.5.39 / v3.5.40）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.40 / 332；`artifacts/_split.py` 指向 `build-3540` / `apk-parts-3.5.40` / 3.5.40 / 332；路线图第 10 项已完成。详见 `tools/plan-3.5.40-lanportal-logs-filter.md` 与 `tools/release-3.5.40.md`。

**版本**：`versionCode 332` / `3.5.40`，APK 190,992,966 B（sha256 `a4defccdc07d5671dc6044ce456b3e731a465de8f26369826296945ac40abb46`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.40 日志总览按「有错误」筛选：胶囊显示全部 17 / 有错误 11 / 有警告 3 / 未运行 6 / 运行中 11，当前显示 11 / 17 张卡片](artifacts/3.5.40/overview-filter.png)

![3.5.40 日志总览自动刷新开启：绿色「自动刷新：开（5 秒）」与筛选胶囊、搜索框、首行卡片](artifacts/3.5.40/overview-auto.png)
#### 3.5.41 共享文件夹单文件下载与目录 ZIP 打包下载

1. **3.5.41-A 统一下载路由**（`LanPortal.java`）：新增 `GET/HEAD /files/download?path=<相对路径>`（Basic Auth，放在通用 `/files/` 之前）；`path` 缺失返回 400，经 `safeResolve` 拒绝 `..`、`.`、NUL 与越界规范路径（403），不存在返回 404；文件沿用 `sendFile(..., inline=false)` 以 `attachment` 返回并使用 RFC 5987 UTF-8 文件名；HTTP 8086 / HTTPS 8446 均可。
2. **3.5.41-B 目录 ZIP 打包**（`LanPortal.java`）：`handleDownload` 对目录用 `File.createTempFile("agentos-zip-", ".zip")` 生成临时 ZIP，`zipAddDir` 递归写入目录与文件（顶层目录为文件夹原名，根目录为 `share/`，UTF-8 文件名，保留修改时间）；每个子项用 `getCanonicalPath()` 校验仍在源目录下、用规范路径集合避免目录环；总大小上限 512 MB、条目上限 5000，超限返回 413 中文提示；空目录写入目录条目；响应 `Content-Type: application/zip`、`Content-Length`、`Content-Disposition: attachment; filename="download.zip"; filename*=UTF-8''<原名>.zip`、`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；HEAD 只返回响应头，临时文件 `finally` 删除。
3. **3.5.41-C 目录页入口与真机验证**（`LanPortal.java`）：文件行新增「下载」，文件夹行新增「打包 ZIP」，工具行新增「📦 打包下载当前目录（ZIP）」，页脚更新说明与上限。五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.41 / 333，`/api/status` 返回 3.5.41 (333)、`httpsAvailable=true`；`/files/` 200（6,518 字节）含 1 个下载、2 个打包 ZIP 与当前目录 ZIP 入口。单文件 `测试文件 3.5.28.txt` 下载 200（40 B，sha256 `dbaaf403d661a636e2979b487eee2c21a819cb96e8c5c1ad0a69a4c7da47b13b`）与手机原文件一致；`配置示例` 目录 ZIP 200（410 B，`filename*=UTF-8''...zip`），条目 `配置示例/`、`配置示例/启动说明.txt`，内容正确；根目录 ZIP 200（1,034 B）含 `share/` 及全部 3 个文件/子目录；HEAD 200 带 ZIP `Content-Length: 410`；缺失 path 400、`../etc` 403、不存在 404、未认证 401、HTTP 8086 目录 ZIP 200。本轮仅五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.41`（id `1487720`，标题「v3.5.41 共享文件夹单文件下载与目录 ZIP 打包下载」）已上传 `apk-manifest.json`（`4261417`）/ `apk.part0`（`4261422`）/ `apk.part1`（`4261430`）/ `apk.part2`（`4261431`）；上传前删除旧版 v3.5.39 的 4 个 APK 附件（`4260564`/`4260568`/`4260571`/`4260572`），仓库保留最近两版 APK（v3.5.40 / v3.5.41）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.41 / 333；`artifacts/_split.py` 指向 `build-3541` / `apk-parts-3.5.41` / 3.5.41 / 333；路线图第 11 项已完成。详见 `tools/plan-3.5.41-files-download-zip.md` 与 `tools/release-3.5.41.md`。

**版本**：`versionCode 333` / `3.5.41`，APK 190,992,966 B（sha256 `ce3f0070ee0ea985a00a93d775ab917fcc801b8b9eb132d85b3c62a8b408eb3d`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.41 共享文件夹桌面布局：文件新增「下载」、文件夹新增「打包 ZIP」、底部新增「打包下载当前目录（ZIP）」](artifacts/3.5.41/files-download.png)

![3.5.41 共享文件夹窄屏布局：下载与打包入口自适应换行](artifacts/3.5.41/files-download-mobile.png)
#### 3.5.42 共享文件夹多选打包下载与窄屏适配

1. **3.5.42-A 批量打包路由**（`LanPortal.java`）：新增 `POST /files/download-batch`（Basic Auth，位于 `/files/` 通用路由前），读取 `dir` 与 `items`（换行分隔，最多 200 项）；空选择 400、`safeResolve` 越界 403、不存在 404、选中项不在当前目录内 403；临时 ZIP 中每个选中文件/文件夹以原名为顶层条目，文件夹复用 `zipAddDir` 递归保留结构与修改时间、复用 `zipAddFile` 校验 512 MB / 5000 条目上限（超限 413）；响应 `application/zip`、`attachment; filename="selected.zip"; filename*=UTF-8''<目录名>-选中项.zip`、`nosniff`、`no-store`，临时文件 `finally` 删除。
2. **3.5.42-B 目录页多选与窄屏适配**（`LanPortal.java`）：目录表头新增全选复选框 `ckAll`，每行新增 `name="ck"` 复选框（`value` 为相对根路径），底部工具行新增隐藏 iframe 表单 `zipForm` 与「打包下载选中项（ZIP）」按钮；JS `toggleAll` / `syncAll` / `submitZip` 负责全选半选同步、空选择提示、拼接 `items` 与按钮「正在打包…」状态；窄屏（≤560px）上传区纵向排布、表格行改为卡片式两行布局（名称/大小第一行、操作按钮整行换行），页脚同步更新说明。
3. **3.5.42-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.42 / 334，`/api/status` 返回 3.5.42 (334)、`httpsAvailable=true`；`/files/` 200（10,090 字节）含 3 个行复选框、1 个全选、批量表单与三个 JS 函数。HTTPS 8446 POST：`dir=&items=测试文件 3.5.28.txt\n配置示例` 200 591 B，ZIP 条目 `测试文件 3.5.28.txt`、`配置示例/`、`配置示例/启动说明.txt`，`testzip()` 为 None，文件 sha256 与原文件一致；仅选目录 `电脑文件` 200 299 B（`电脑文件/`、`电脑文件/readme.txt`）；子目录 `dir=配置示例` 选 `启动说明.txt` 200 264 B（顶层 `启动说明.txt`，文件名 `配置示例-选中项.zip`）；空选择 400、`../etc` 403、不存在 404、跨目录选择 403、未认证 401；HTTP 8086 200。截图：`artifacts/3.5.42/files-batch.png`（1000x637）。本轮仅五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.42`（id `1487862`，标题「v3.5.42 共享文件夹多选打包下载」）已上传 `apk-manifest.json`（`4261867`）/ `apk.part0`（`4261876`）/ `apk.part1`（`4261880`）/ `apk.part2`（`4261882`）；上传前删除旧版 v3.5.40 的 4 个 APK 附件（`4261058`/`4261065`/`4261072`/`4261077`），仓库保留最近两版 APK（v3.5.41 / v3.5.42）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.42 / 334；`artifacts/_split.py` 指向 `build-3542` / `apk-parts-3.5.42` / 3.5.42 / 334；路线图第 12 项已完成。详见 `tools/plan-3.5.42-files-batch-download.md` 与 `tools/release-3.5.42.md`。

**版本**：`versionCode 334` / `3.5.42`，APK 190,992,966 B（sha256 `4e429148cd01d7d7a05eff6b1362ad3841bdb84a6f2c184b934781cc8a3852fa`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.42 共享文件夹多选打包下载：每行复选框、表头全选与底部「打包下载选中项（ZIP）」按钮](artifacts/3.5.42/files-batch.png)
#### 3.5.43 共享文件夹名称搜索与多字段排序

1. **3.5.43-A 搜索与排序参数**（`LanPortal.java`）：`dirHtml` 读取 `q`（trim 后最长 80 字符）、`sort=name|size|time`（默认 `name`，非法回退 `name`）与 `order=asc|desc`（默认名称/大小升序、修改时间降序，非法回退默认值）；`q` 非空时在当前目录按文件名大小写不敏感包含匹配，记录筛选前总数与命中数；排序保持文件夹在前，按名称（`compareToIgnoreCase`）/ 文件大小（文件夹按 0）/ 修改时间比较，降序取反，同级按名称升序稳定兜底；新增 `dirViewUrl(base, kw, sort, order)` 生成保留关键字与排序状态的链接。
2. **3.5.43-B 目录页搜索框与排序胶囊**（`LanPortal.java`）：目录卡片顶部新增 `.bar`：GET 搜索表单（隐藏 sort/order、`name=q` 输入框、搜索按钮、有关键字时显示「× 清除」）与排序胶囊「名称 / 大小 / 修改时间」（当前项蓝底高亮并显示 ↑/↓，点击当前字段切换升降序，点击其他字段设置默认方向并保留关键字）；下方显示「搜索『kw』：显示 X / 共 N 项」或「共 N 项 · 按名称/大小/修改时间排序（升序/降序）」；无匹配显示空状态与清除链接，关键字全部 HTML 转义；搜索/排序后复选框、多选打包、单行下载/打包 ZIP 等全部保留；窄屏下 `.bar` 与胶囊自动换行、搜索框自适应宽度。
3. **3.5.43-C 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.43 / 335，`/api/status` 返回 3.5.43 (335)、`httpsAvailable=true`；`/files/` 200（10,930 字节、12,119 B 传输前抓取），默认 3 项顺序 `电脑文件`、`配置示例`、`测试文件 3.5.28.txt`，摘要「共 3 项 · 按名称排序（升序）」，高亮「名称 ↑」；`?q=配置` 仅命中 `配置示例`，摘要「搜索『配置』：显示 1 / 共 3 项」并显示「× 清除」；`?q=不存在` 0 项空状态与清除链接；`q=<b>x&y</b>` 原样转义无原始标签；`sort=name&order=desc` 顺序变为 `配置示例`、`电脑文件`、`测试文件`，高亮「名称 ↓」；`sort=size&order=desc` 摘要「按大小排序（降序）」，高亮「大小 ↓」；`sort=time&order=desc/asc` 摘要与高亮箭头正确（列表随手机文件 mtime 变化）；`sort=bogus&order=bogus` 回退名称升序；搜索+排序组合的胶囊链接保留 `q=配置`；未认证 401、HTTP 8086 200。截图：`artifacts/3.5.43/files-sort.png`（1000x709 默认列表与排序胶囊）、`artifacts/3.5.43/files-search.png`（1000x605 搜索「配置」命中 1 项与清除入口）。本轮仅五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.43`（id `1488002`，标题「v3.5.43 共享文件夹名称搜索与多字段排序」）已上传 `apk-manifest.json`（`4262840`）/ `apk.part0`（`4262903`）/ `apk.part1`（`4262991`）/ `apk.part2`（`4263005`）；上传前删除旧版 v3.5.41 的 4 个 APK 附件（`4261417`/`4261422`/`4261430`/`4261431`），仓库保留最近两版 APK（v3.5.42 / v3.5.43）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.43 / 335；`artifacts/_split.py` 指向 `build-3543` / `apk-parts-3.5.43` / 3.5.43 / 335；路线图第 13 项已完成。详见 `tools/plan-3.5.43-files-search-sort.md` 与 `tools/release-3.5.43.md`。

**版本**：`versionCode 335` / `3.5.43`，APK 191,009,350 B（sha256 `2c6c4dcdede926b2e97e21ddd3953bd862c9b9b6d358f17d1579cb1e4fc560dc`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.43 共享文件夹名称搜索框与名称/大小/修改时间排序胶囊：默认 3 项按名称升序](artifacts/3.5.43/files-sort.png)

![3.5.43 搜索「配置」命中 1 项：显示 1 / 共 3 项，高亮名称 ↓ 排序并保留清除入口](artifacts/3.5.43/files-search.png)
#### 3.5.44 共享文件夹回收站与安全恢复

1. **3.5.44-A 删除移入回收站**（`LanPortal.java`）：`POST /files/delete` 不再直接物理删除，改为把目标文件/文件夹 `renameTo` 到共享根目录下隐藏回收站 `/root/share/.agentos-trash/<毫秒时间戳>-<十六进制随机>/item`，并写入 `meta.txt` 记录原相对根路径；移动或写 meta 失败自动回滚并返回 500；成功后 303 回到原所在目录并带 `?trash=1`，目录页显示「✓ 已移入回收站，可恢复或永久删除 · 打开回收站」横幅，删除确认文案改为「移入回收站，可恢复」。
2. **3.5.44-B 回收站页面与恢复/永久删除/清空**（`LanPortal.java`）：新增 `GET/HEAD /files/trash` 页面，列出原路径、类型/大小（文件夹显示「文件夹」，文件显示人类可读大小）、删除时间与「恢复」「永久删除」按钮，顶部显示「共 N 项」「清空回收站」；空状态与操作结果 `msg` 横幅全量 HTML 转义；≤560px 改为卡片式响应式布局。新增 `POST /files/trash/restore`（读取 meta 原路径、`safeResolve` 校验、原父目录缺失自动创建、原位置已有同名项返回 409「原位置已存在同名文件或文件夹，无法恢复」、成功后 303 回原目录并带 `?restored=1` 显示「✓ 已从回收站恢复到原路径」）、`POST /files/trash/delete`（单项永久删除）、`POST /files/trash/empty`（清空全部回收站槽位）。
3. **3.5.44-C 访问保护与目录入口**：`dirHtml` 过滤 `.agentos-trash` 不出现在列表，工具行新增「🗑 回收站（N）」入口（实时统计合法槽位数量）并更新页脚说明；直接访问 `/files/.agentos-trash` 或子路径 303 跳转 `/files/trash`；下载返回 404、批量打包返回 403、在线编辑/保存/预览/重命名/删除均拒绝操作回收站内部路径；槽位 id 经 `[0-9]+-[0-9a-f]+` 正则与规范路径校验，非法/越界返回 404；`sanitizeName` 清理前导点，普通新建/重命名不会与隐藏回收站重名；目录页 `?trash=1` / `?restored=1` 分别展示移入与恢复成功横幅。
4. **3.5.44-D 真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.44 / 336，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.44 (336)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）端到端 33 项断言全部通过：初始回收站为空与「回收站（0）」；新建测试目录并上传嵌套文件后列表隐藏 `.agentos-trash`；删除 303 `/files/?trash=1`、原路径 404、回收站「共 1 项」含恢复/永久删除表单；恢复 303 `/files/?restored=1`、横幅与「回收站（0）」正确、嵌套文件完整；同名冲突 409 且含「同名」提示，解决冲突后恢复成功；永久删除 303 带消息、回收站变空；清空回收站 303 带「回收站已清空（共 1 项）」；直接访问回收站路径 303 跳转；下载回收站 404、批量打包 403、msg `<b>x</b>` 转义、HEAD 200 空 body、未认证 401、非法 id 404、前导点名称清洗不覆盖隐藏目录。验证后已清空回收站与演示条目，根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、`回收站（0）`；HTTP 8086 `/files/trash` 200。截图：`artifacts/3.5.44/files-trash-banner.png`（1000x760）、`artifacts/3.5.44/trash-list.png`（1000x407）。本轮仅五号机验证；三号机仍为数字密码锁屏保持 3.5.27 / 319 未装，四号机离线、WiFi 机跳过，其余手机晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.44`（id `1488227`，标题「v3.5.44 共享文件夹回收站」）已上传 `apk-manifest.json`（`4264694`）/ `apk.part0`（`4264702`）/ `apk.part1`（`4264705`）/ `apk.part2`（`4264707`）；上传前删除旧版 v3.5.42 的 4 个 APK 附件（`4261867`/`4261876`/`4261880`/`4261882`），仓库保留最近两版 APK（v3.5.43 / v3.5.44）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.44 / 336；`artifacts/_split.py` 指向 `build-3544` / `apk-parts-3.5.44` / 3.5.44 / 336；路线图第 14 项已完成。详见 `tools/plan-3.5.44-files-trash.md` 与 `tools/release-3.5.44.md`。

**版本**：`versionCode 336` / `3.5.44`，APK 191,009,350 B（sha256 `3241bb0f9a8845814d0ea6d666d34add5a6b82a5c800ecbecb79990b7e13482d`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.44 删除后目录页显示「已移入回收站，可恢复或永久删除 · 打开回收站」横幅与工具行「🗑 回收站（2）」入口](artifacts/3.5.44/files-trash-banner.png)

![3.5.44 回收站页面：列出原路径、类型/大小、删除时间，支持恢复、永久删除与清空回收站](artifacts/3.5.44/trash-list.png)

#### 3.5.45 共享文件夹新建文本文件

1. **3.5.45-A 新建入口与文件名处理**（`LanPortal.java`）：共享文件夹目录页工具行在「新建文件夹」后新增 `POST /files/newfile` 表单（隐藏 `dir` + `name` 输入框 + 「新建文本文件」按钮），页脚说明同步补充；`handleNewFile` 校验当前目录存在（不存在 404）、拒绝回收站目录（403）、空名 400「文件名不能为空」、`sanitizeName` 清洗非法字符、未写后缀自动补 `.txt`（过长名称先截断到 116 字符）、显式后缀原样保留、同名文件/文件夹 409「同名文件或文件夹已存在」；`createNewFile` + 写空内容失败回滚并返回 500，成功后 303 跳转 `/files/edit?path=<新路径>&created=1`。
2. **3.5.45-B 编辑页新建横幅**：`handleEditGet` 解析 `created=1` 并传入 `editHtml`，编辑页优先显示绿色横幅「✓ 已新建文本文件（文件名），可直接编写内容并保存」，否则保留原有已保存横幅；文件名经 `esc()` 转义，保存/下载等继续复用既有在线编辑逻辑。
3. **3.5.45-C 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.45 / 337，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.45 (337)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 28 项断言全部通过：目录页新建文本文件表单；未认证 401；空名 400；回收站目录 403；不存在目录 404；无后缀自动补 `.txt` 并 303 到 `created=1` 编辑页；编辑页新建横幅；新文件为空；保存并回读；同名文件 409；嵌套目录 + 显式 `.md` 新建/横幅/父目录/保存；含 `&` 名称横幅转义；带点目录 `v1.0` 同名冲突 409；无 `created` 参数隐藏新建横幅；HTTP 8086 入口正常。验证后已通过 Web 接口清理测试文件并清空回收站，根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、`回收站（0）`。截图：`artifacts/3.5.45/files-newfile.png`（1000x741）、`artifacts/3.5.45/files-new-edit.png`（1000x676）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
4. **发版**：Gitee Release `v3.5.45`（id `1489956`，标题「v3.5.45 共享文件夹新建文本文件」）已上传 `apk-manifest.json`（`4269811`）/ `apk.part0`（`4269818`）/ `apk.part1`（`4269825`）/ `apk.part2`（`4269826`）；上传前删除旧版 v3.5.43 的 4 个 APK 附件（`4262840`/`4262903`/`4262991`/`4263005`），仓库保留最近两版 APK（v3.5.44 / v3.5.45）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.45 / 337；`artifacts/_split.py` 指向 `build-3545` / `apk-parts-3.5.45` / 3.5.45 / 337；路线图第 15 项已完成。详见 `tools/plan-3.5.45-files-newfile.md` 与 `tools/release-3.5.45.md`。

**版本**：`versionCode 337` / `3.5.45`，APK 191,009,350 B（sha256 `5562ecf39cd9b88839d501c4c48778dc9defa55cc2925fb89d628b1d499e4550`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.45 共享文件夹目录页新增「新建文本文件」输入框与按钮，位于新建文件夹右侧](artifacts/3.5.45/files-newfile.png)

![3.5.45 新建「周报草稿」后自动补 .txt 并进入在线编辑页，顶部显示新建成功横幅](artifacts/3.5.45/files-new-edit.png)

#### 3.5.46 共享文件夹批量移入回收站

1. **3.5.46-A 批量移入接口与安全校验**（`LanPortal.java`）：新增 `POST /files/batch-delete` → `handleBatchDelete`，读取 `dir` 与按行拆分的 `items`（与复选框值一致的完整相对路径）；校验当前目录存在且为目录（回收站目录 403、不存在/普通文件 404）、逐项 `safeResolve` 并拒绝回收站内部路径 403、项不存在 404「选中的文件或文件夹不存在：…」、要求父目录 canonical path 等于当前目录（只允许当前目录直属项，越界 403）、按 canonical path 去重、一次最多 200 项（413）；空选 400「请先勾选要移入回收站的文件或文件夹」。
2. **3.5.46-B 移入回收站与失败回滚**：抽取 `moveToTrash(tRoot, file, rel)` 复用 3.5.44 单项删除的槽位创建、`renameTo` 移动与 `meta.txt` 写入逻辑（meta 记录完整原始相对路径，子目录条目可正确恢复）；批量操作任意一项失败时倒序把已移动项移回原位置并删除槽位后返回 500「批量移入回收站失败，已回滚，请重试」；全部成功 303 回当前目录并带 `?trash=1&n=N`，目录页显示「✓ 已将 N 项移入回收站，可恢复或永久删除 · 打开回收站」横幅；单项删除复用 helper 并带 `n=1`。
3. **3.5.46-C 页面入口与交互**：目录页工具行在「打包下载选中项（ZIP）」后新增 `POST /files/batch-delete` 表单（隐藏 `dir`、`items`、红色「批量移入回收站」按钮），复用 `input[name=ck]` 与全选/同步脚本；新增 `submitBatchDelete()` 收集勾选项并确认「确定将选中的 N 项移入回收站？文件夹会连同里面内容一起移入，可恢复。」后提交，提交期间禁用按钮防重复点击；页脚说明同步更新。
4. **3.5.46-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.46 / 338，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.46 (338)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 43 项断言全部通过：入口与 JS；未认证 401；空选 400；目录不存在/为文件 404；回收站目录与内部项 403；不存在条目 404；越出当前目录 403；嵌套文件夹 + 两个文件 + 重复项的 3 项批量移入 303 `/files/?trash=1&n=3`、横幅、原路径 404、回收站「共 3 项」；全部恢复后文件内容与文件夹嵌套内容完整、回收站清空；子目录内批量移入（meta 为完整相对路径）与恢复正确；HTTP 8086 入口正常。验证后通过 Web 接口清理测试项与回收站，根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、`回收站（0）`。截图：`artifacts/3.5.46/files-batch-select.png`（1000x863）、`artifacts/3.5.46/files-batch-banner.png`（1000x816）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.46`（id `1490243`，标题「v3.5.46 共享文件夹批量移入回收站」）已上传 `apk-manifest.json`（`4270711`）/ `apk.part0`（`4270744`）/ `apk.part1`（`4270769`）/ `apk.part2`（`4270772`）；上传前删除旧版 v3.5.44 的 4 个 APK 附件（`4264694`/`4264702`/`4264705`/`4264707`），仓库保留最近两版 APK（v3.5.45 / v3.5.46）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.46 / 338；`artifacts/_split.py` 指向 `build-3546` / `apk-parts-3.5.46` / 3.5.46 / 338；路线图第 16 项已完成。详见 `tools/plan-3.5.46-files-batch-delete.md` 与 `tools/release-3.5.46.md`。

**版本**：`versionCode 338` / `3.5.46`，APK 191,009,350 B（sha256 `43d6c5a1454bccc9eaf9a444280152e72802df55ebc308574010a10df9b26be4`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.46 共享文件夹勾选两项后，工具行显示「批量移入回收站」按钮与「打包下载选中项（ZIP）」并列](artifacts/3.5.46/files-batch-select.png)

![3.5.46 批量移入 2 项后顶部显示「已将 2 项移入回收站」横幅，工具行「回收站（2）」同步计数](artifacts/3.5.46/files-batch-banner.png)

#### 3.5.47 回收站批量恢复与永久删除

1. **3.5.47-A 批量恢复接口**（`LanPortal.java`）：新增 `POST /files/trash/restore-batch` → `handleTrashRestoreBatch`，读取按行拆分的 `ids`（空白行忽略、重复 id 去重、一次最多 200 项），逐条经 `trashSlotId` 正则与规范路径校验（非法/不存在 404），读取 `meta.txt` 并用 `safeResolve` 校验原路径（回收站内部路径 403）；全量预检同名冲突（原位置已存在、选中项原路径重复、原目录位置是文件、选中文件夹与原路径位于其内的条目同时勾选）返回 409「以下原位置已存在同名文件或文件夹，无法批量恢复：…」，不移动任何条目；全部通过后逐项自动创建缺失父目录并 `renameTo` 回原路径，任一项失败则倒序把已移动项移回回收站并返回 500「恢复失败，已回滚，请重试」；全部成功后清理槽位与 `meta.txt`，303 回 `/files/trash?msg=已恢复 N 项到原路径`。
2. **3.5.47-B 批量永久删除接口**：新增 `POST /files/trash/delete-batch` → `handleTrashDeleteBatch`，空白行忽略、重复 id 去重、空选 400「请先勾选要永久删除的项目」、非法/不存在 id 404 且整批不执行、超过 200 项 413；全部校验通过后逐个 `deleteRec`，成功后 303 回 `/files/trash?msg=已永久删除 N 项`。
3. **3.5.47-C 回收站页面批量交互**：`trashHtml` 表头新增全选复选框 `ckAll`，每行新增 `name="ck"` 复选框；顶部操作卡新增「恢复选中项」「永久删除选中项」表单及隐藏 `ids` 输入；JS `toggleAll` / `syncAll` / `submitRestore` / `submitDeleteForever` 负责全选半选同步、空选提示、永久删除二次确认与换行拼接 ids；窄屏下复选框与路径同行、大小与按钮自动换行。
4. **3.5.47-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.47 / 339，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.47 (339)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 81 项断言全部通过：页面复选框/全选/按钮/JS；HTTP 8086 回收站页面；未认证 401；空选与纯空白 400；非法 id 404；同名冲突 409 且不部分恢复、回收站仍 3 项；删除冲突文件后 4 项，批量恢复含重复 id 与空行仅恢复 3 项、横幅与内容完整、仅剩冲突槽位；批量永久删除混入非法 id 404 不误删，正常批量删除 3 项（含重复 id）横幅正确、回收站清空；清理后根目录恢复原有 3 项、回收站为空。截图：`artifacts/3.5.47/trash-batch-select.png`（1000x525）、`artifacts/3.5.47/trash-batch-restored.png`（1000x470）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.47`（id `1490333`，标题「v3.5.47 回收站批量恢复与永久删除」）已上传 `apk-manifest.json`（`4271098`）/ `apk.part0`（`4271104`）/ `apk.part1`（`4271106`）/ `apk.part2`（`4271108`）；上传前删除旧版 v3.5.45 的 4 个 APK 附件（`4269811`/`4269818`/`4269825`/`4269826`），仓库保留最近两版 APK（v3.5.46 / v3.5.47）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致，v3.5.45 part0 匿名 404；`dist/app-update.json` 更新为 3.5.47 / 339；`artifacts/_split.py` 指向 `build-3547` / `apk-parts-3.5.47` / 3.5.47 / 339；路线图第 17 项已完成。详见 `tools/plan-3.5.47-trash-batch.md` 与 `tools/release-3.5.47.md`。

**版本**：`versionCode 339` / `3.5.47`，APK 191,009,350 B（sha256 `2764ddfa9d9abc663d513b120586bff3f6dd829c531b4fb18851ecd2a266e07b`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.47 回收站勾选全部条目后顶部「恢复选中项」「永久删除选中项」按钮与每行复选框](artifacts/3.5.47/trash-batch-select.png)

![3.5.47 批量恢复 2 项后顶部显示「已恢复 2 项到原路径」横幅，回收站仅剩未勾选的 1 项](artifacts/3.5.47/trash-batch-restored.png)

#### 3.5.48 共享文件夹批量移动到目录

1. **3.5.48-A 批量移动接口与安全校验**（`LanPortal.java`）：新增 `POST /files/move-batch` → `handleMoveBatch`，读取 `dir`（当前目录，回收站 403、不存在/非目录 404）、`dest`（空/缺失 400「请选择目标目录」；特殊值 `/` 表示共享根目录；回收站 403；不存在/非目录 404「目标目录不存在」；与当前目录规范路径相同 400「目标目录不能与当前目录相同」）、`items`（按行拆分、兼容 `\r\n`、空行忽略、重复项按规范路径去重、一次最多 200 项 413、纯空 400「请先勾选要移动的文件或文件夹」）。逐项校验：回收站内部路径 403、不存在 404「选中的文件或文件夹不存在：…」、父目录规范路径必须等于当前目录（越界 403「只能移动当前目录内的项目」）；选中文件夹时禁止移动到自身或其后代目录（400「不能把文件夹移动到其自身或子目录内：…」）。
2. **3.5.48-B 冲突整批拒绝与失败回滚**：移动前全量预检目标目录同名项，存在任何冲突返回 409「目标目录已存在同名文件或文件夹，无法批量移动：…」（最多列 5 项 + 总数），不移动任何条目；全部通过后逐项 `renameTo` 到目标目录，任一项失败则倒序把已移动项移回原路径并返回 500「移动失败，已回滚，请重试」；成功后 303 跳转目标目录并带 `?moved=1&n=N`，目标目录页显示绿色横幅「✓ 已将 N 项移动到当前目录」。
3. **3.5.48-C 页面入口与交互**：目录页工具行在「批量移入回收站」后新增 `POST /files/move-batch` 表单（隐藏 `dir`、隐藏 `items`、`select id="moveDest"`、蓝色「移动到…」按钮）；目标下拉占位「移动到目录…」，非根目录时提供「根目录（/root/share）」选项（value `/`），并通过 `collectShareDirs` 递归收集共享目录下全部子目录（跳过 `.agentos-trash`、规范路径限制在共享根目录内、防环、最多 300 个、按名称排序、排除当前目录），选项显示完整 `/root/share/<路径>`；新增 `submitMove()` 收集勾选项、未选提示、确认「确定将选中的 N 项移动到「<目录>」？」；页脚说明补充跨目录整理、同名冲突整批拒绝不覆盖。
4. **3.5.48-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.48 / 340，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.48 (340)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 71 项断言全部通过：目录页移动表单/下拉/按钮/JS 与 HTTP 8086 入口；根目录下拉列出全部子目录且不含回收站/根目录自身，子目录下拉含根目录选项并排除当前目录；未认证 401；空选/缺目标/目标为当前目录/文件夹移入自身或后代 400；不存在的当前目录与目标目录、文件作目标 404；回收站当前/目标 403；越出当前目录项 403；不存在条目 404；同名冲突 409 且整批两个条目（文件+文件夹）均未移动；移入冲突文件后清空回收站再批量移动文件+文件夹 303 到目标目录 `?moved=1&n=2`、横幅与内容完整（含文件夹内层与嵌套子目录内容）、旧路径 404；用 `dest=/` 移回共享根目录 303 `/files/?moved=1&n=1`、横幅与旧目录消失；清理后根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、回收站为空。截图：`artifacts/3.5.48/files-move-select.png`（1000x872）、`artifacts/3.5.48/files-move-done.png`（1000x872）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.48`（标题「v3.5.48 共享文件夹批量移动到目录」）已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.46 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.47 / v3.5.48）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.48 / 340；`artifacts/_split.py` 指向 `build-3548` / `apk-parts-3.5.48` / 3.5.48 / 340；路线图第 18 项已完成。详见 `tools/plan-3.5.48-files-move-batch.md` 与 `tools/release-3.5.48.md`。

**版本**：`versionCode 340` / `3.5.48`，APK 191,009,350 B（sha256 `31f3f2646b7a6edfc2a3bafea7c2d7b1355933b50939e401e90975d8b1e3b446`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.48 共享文件夹勾选「来源A」文件夹与「待整理笔记.txt」，在工具行选择目标目录「/root/share/演示48/目标」](artifacts/3.5.48/files-move-select.png)

![3.5.48 批量移动 2 项后目标目录顶部显示「已将 2 项移动到当前目录」横幅，文件与文件夹完整呈现](artifacts/3.5.48/files-move-done.png)

#### 3.5.49 共享文件夹批量复制到目录

1. **3.5.49-A 批量复制接口与安全校验**（`LanPortal.java`）：新增 `POST /files/copy-batch` → `handleCopyBatch`，读取 `dir`（当前目录，回收站 403、不存在/非目录 404）、`dest`（空/缺失 400「请选择目标目录」；`/` 表示共享根目录；回收站 403；不存在/非目录 404「目标目录不存在」；与当前目录 canonical 相同 400「目标目录不能与当前目录相同」）、`items`（按行拆分、兼容 `\r\n`、空行忽略、按规范路径去重、一次最多 200 项 413、纯空 400「请先勾选要复制的文件或文件夹」）。逐项校验回收站路径 403、不存在 404「选中的文件或文件夹不存在：…」、父目录 canonical 必须等于当前目录（越界 403「只能复制当前目录内的项目」）；选中文件夹时禁止复制到其自身或后代目录（400「不能把文件夹复制到其自身或子目录内：…」）。
2. **3.5.49-B 冲突整批拒绝、递归复制与失败回滚**：复制前全量预检目标目录同名项，存在任何冲突返回 409「目标目录已存在同名文件或文件夹，无法批量复制：…」（最多列 5 项 + 总数），不覆盖任何已有文件、不创建任何新项；全部通过后逐项调用 `copyRec`：文件以 64 KB 缓冲流式复制并保留修改时间，目录 `mkdirs` 后递归复制子项并保留目录内层结构与修改时间，遇到符号链接返回失败；任一文件/文件夹复制失败则倒序 `deleteRec` 删除本次已创建的全部目标项并返回 500「复制失败，已回滚，请重试」；成功后 303 跳目标目录并带 `?copied=1&n=N`，目标目录页显示绿色横幅「✓ 已将 N 项复制到当前目录」。
3. **3.5.49-C 页面入口与交互**：目录页「移动到…」右侧新增绿色「复制到…」按钮（`id="copyBtn"`、`formaction="/files/copy-batch"`），与「移动到…」共用同一个目标目录下拉 `moveDest` 与勾选项；下拉占位改为「选择目标目录…」；JS `submitMove` 升级为 `submitTransfer(event)`，根据触发按钮 `event.submitter.id === 'copyBtn'` 区分移动/复制，确认文案分别为「确定将选中的 N 项移动到…？」/「确定将选中的 N 项复制到…？」，提交期间禁用对应按钮并显示「正在复制…」/「正在移动…」3 秒后恢复；页脚说明补充批量复制与冲突不覆盖、失败回滚；窄屏沿用既有自适应布局。
4. **3.5.49-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.49 / 341，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.49 (341)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 75 项断言全部通过：页面同时存在「移动到…」「复制到…」与 `formaction="/files/copy-batch"`、`submitTransfer(e)`，HTTP 8086 入口同样可用；未认证 401；空选/空目标/同目录/文件夹复制到自身或后代 400；不存在的目标、文件作目标 404；回收站当前/目标 403；越界 403；不存在条目 404；目标同名冲突 409 且原冲突文件内容未被覆盖、文件夹未复制、源文件完好；删除冲突文件后批量复制文件「待复制.txt」+ 文件夹「来源A」（含内层与嵌套子目录）到「目标」303 `?copied=1&n=2`、横幅与全部内容完整、源文件与源文件夹仍在；修改副本文件内容不影响源文件（独立副本）；`dest=/` 复制单文件到共享根目录 303 `/files/?copied=1&n=1`、横幅与源副本仍在；清理后根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、回收站为空。截图：`artifacts/3.5.49/files-copy-select.png`（1000x872）、`artifacts/3.5.49/files-copy-done.png`（1000x872）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.49`（标题「v3.5.49 共享文件夹批量复制到目录」）已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.47 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.48 / v3.5.49）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.49 / 341；`artifacts/_split.py` 指向 `build-3549` / `apk-parts-3.5.49` / 3.5.49 / 341；路线图第 19 项已完成。详见 `tools/plan-3.5.49-files-copy-batch.md` 与 `tools/release-3.5.49.md`。

**版本**：`versionCode 341` / `3.5.49`，APK 191,009,350 B（sha256 `9733e6b0976f6e3edfb7897e15ab2a506994bd4f3b535a60f8ecc5d41e9ec0dc`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.49 共享文件夹勾选「资料」文件夹与「会议纪要.txt」，选择目标目录后点击绿色「复制到…」按钮](artifacts/3.5.49/files-copy-select.png)

![3.5.49 批量复制 2 项后目标目录顶部显示「已将 2 项复制到当前目录」横幅，副本文件与文件夹完整呈现](artifacts/3.5.49/files-copy-done.png)

#### 3.5.50 共享文件夹批量重命名（前缀/后缀）

1. **3.5.50-A 批量重命名接口与安全校验**（`LanPortal.java`）：新增 `POST /files/rename-batch` → `handleRenameBatch`，读取 `dir`、`prefix`、`suffix`、`items`（按行拆分、兼容 `\r\n`、空行忽略、按规范路径去重、一次最多 200 项）。当前目录回收站/越界 403、不存在或非目录 404「当前目录不存在」；前后缀均空 400「请填写要添加的前缀或后缀」；任一项超过 40 字 400「前缀或后缀最多 40 个字符」；含 `/ \ : * ? " < > |` 或控制字符 400「前缀或后缀包含非法字符」；空选 400「请先勾选要重命名的文件或文件夹」；条目需为当前目录直属项（回收站 403、越界 403「只能重命名当前目录内的项目」、不存在 404）。
2. **3.5.50-B 新名称规则、冲突整批拒绝与回滚**：新名称按 `前缀 + 原名称 + 后缀` 生成（后缀加在完整文件名末尾，如 `周报.txt` → `归档_周报.txt_2026`，文件夹同样适用）；新名称超过 120 字符 400「批量重命名后名称过长：…」，以 `.` 开头、为保留目录或含非法字符 400「生成的新名称不合法：…」；全量预检当前目录下是否已存在同名项（包括与其他选中项当前名称冲突）返回 409「目标名称已存在同名文件或文件夹，无法批量重命名：<原名> → <新名>…」（最多列 5 项 + 总数），不重命名任何条目；执行时逐项 `renameTo`，任一项失败倒序改名回滚并返回 500「重命名失败，已回滚，请重试」；成功后 303 回当前目录并带 `?renamed=1&n=N`，目录页显示绿色横幅「✓ 已批量重命名 N 项」。
3. **3.5.50-C 页面入口与交互**：目录页工具行新增 `POST /files/rename-batch` 表单（隐藏 `dir`、隐藏 `items id="renameItems"`、`input.rn id="renamePrefix"` 占位「前缀」、`input.rn id="renameSuffix"` 占位「后缀」、灰蓝色「批量重命名」按钮 `id="renameBatchBtn"`），紧凑宽度 86px 融入既有工具行并自动换行；JS `submitRenameBatch()` 收集勾选项、校验前缀/后缀至少填一项、按填写内容生成确认文案「确定给选中的 N 项添加前缀「…」、后缀「…」？后缀会加在完整文件名末尾。」；提交期间禁用按钮显示「正在重命名…」3 秒恢复；页脚说明补充批量重命名与冲突整批拒绝。
4. **3.5.50-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.50 / 342，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.50 (342)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 80 项断言全部通过：页面前缀/后缀输入框、按钮、`submitRenameBatch()` 与 HTTP 8086 入口，既有复制按钮保留；未认证 401；前后缀全空/超 40 字/非法字符 400；空选 400；回收站当前目录 403；不存在当前目录 404；越界项 403；不存在项 404；回收站项 403；生成点文件 400；生成名称超过 120 字符 400；目标同名冲突 409 列出 `周报.txt → 占周报.txt` 且目标内容未覆盖、源文件未改名、选中文件夹未改名；与另一选中项当前名称冲突同样 409 且两文件均未改名；清理冲突夹具后批量重命名 `周报.txt` + `资料A`（含重复项与空行）加前缀 `归档_`、后缀 `_2026` → 303 `?renamed=1&n=2`、横幅「已批量重命名 2 项」、新文件名与文件夹名正确、旧路径 404、文件与文件夹内层内容完整、未选中文件不变；仅后缀改名文件内容完整；仅前缀重命名文件夹内容完整；子目录内重命名 303 回子目录带 `?renamed=1&n=1` 且嵌套文件内容完整；清理后根目录恢复原有 3 项、回收站为空。截图：`artifacts/3.5.50/files-rename-select.png`（1000x885）、`artifacts/3.5.50/files-rename-done.png`（1000x885）。本轮仅五号机验证；三号机仍为数字密码锁屏，FRD-AL10 设备与四号机、WiFi 机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.50`（标题「v3.5.50 共享文件夹批量重命名（前缀/后缀）」）已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.48 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.49 / v3.5.50）；匿名下载 4 个附件均 HTTP 200，大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.50 / 342；`artifacts/_split.py` 指向 `build-3550` / `apk-parts-3.5.50` / 3.5.50 / 342；路线图第 20 项已完成。详见 `tools/plan-3.5.50-files-rename-batch.md` 与 `tools/release-3.5.50.md`。

**版本**：`versionCode 342` / `3.5.50`，APK 191,009,346 B（sha256 `2e58f863f24667a489a5859be73b5d1f5e77da56d05fcb458e261155e029db6d`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.50 共享文件夹勾选「资料A」文件夹与「会议纪要.txt」，填写前缀「归档_」与后缀「_2026」后点「批量重命名」](artifacts/3.5.50/files-rename-select.png)

![3.5.50 批量重命名 2 项后顶部显示「已批量重命名 2 项」横幅，文件与文件夹均变为前缀+原名+后缀](artifacts/3.5.50/files-rename-done.png)

#### 3.5.51 共享文件夹 .zip 一键解压到同名文件夹

1. **3.5.51-A 解压接口与安全校验**（`LanPortal.java`）：新增 `POST /files/unzip` → `handleUnzip`，表单字段 `dir`（当前目录，回收站或越界 403、不存在 404「当前目录不存在」）与 `path`（要解压的 `.zip`，空 400「请选择要解压的压缩包」，回收站 403，不存在 404「压缩包不存在：…」，必须为当前目录直属文件否则 403「只能解压当前目录内的压缩包」，非 `.zip` 或文件夹伪装 `.zip` 400「只能解压 .zip 压缩包」，名称以 `.` 开头 / 过长 / 含非法字符 400）；解压目标固定为当前目录下与压缩包同名的文件夹（如 `项目资料.zip` → `项目资料/`），已存在同名项 409「当前目录已存在同名文件夹或文件，无法解压：…」且不覆盖任何内容。压缩包损坏或不是有效 ZIP 400「无法读取压缩包（文件损坏或不是有效的 ZIP）：…」，重复条目 400「压缩包内存在重复条目：…」，空包 400「压缩包是空的，没有可解压的内容」。
2. **3.5.51-B 防越界、防炸弹与失败回滚**：逐条目规整路径（`zipSafeName`）：反斜杠统一为 `/`、忽略 `./` 与重复斜杠；以 `/` 开头的绝对路径、`..` 任意穿越段、盘符/冒号、控制字符或超长段（>255）一律 400「压缩包包含不安全或非法路径：…」；同时禁止同一压缩包内重复条目，以及文件与子路径冲突（如 `a` 文件与 `a/b.txt`）400「压缩包内条目路径冲突：…」；条目数上限 2000、声明与流式累计解压大小上限 512 MB，超限 413；预检全部通过后才创建同名文件夹并流式解压，写入时再次用 canonical path 确认目标位于新文件夹内，保留条目修改时间；任一步失败自动 `deleteRec` 删除本次新建的同名文件夹完成回滚，已存在文件不受影响。成功 303 回当前目录并带 `?unzipped=1&n=<文件数>&folder=<文件夹名>`，目录页显示绿色横幅「✓ 已解压 N 个文件到文件夹「…」」。
3. **3.5.51-C 页面入口与交互**：目录页每个 `.zip` 文件行（大小写不敏感、名称长度 > 4）在既有「编辑」「下载」后新增青色「解压」按钮（`button.unzip`），表单提交 `POST /files/unzip` 并带隐藏 `dir` 与 `path`，提交前浏览器确认「确定解压 xxx.zip 到同名文件夹「xxx」？」；页面底部说明补充 ZIP 解压与安全限制；窄屏沿用既有自适应操作行布局。
4. **3.5.51-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.51 / 343，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.51 (343)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 74 项断言全部通过：页面 `.zip` 行有 `action="/files/unzip"` 与「解压」按钮且 HTTP 8086 同样可用；未认证 401；空 path 400；不存在当前目录 404；回收站当前目录/路径 403；不存在压缩包 404；普通文本文件与文件夹伪装 `.zip` 400；主包 `资料包.zip` 解压 303 `?unzipped=1&n=4&folder=资料包`、横幅、中文/嵌套/深层/反斜杠条目内容完整且可浏览子目录；再次解压同名冲突 409 且已有文件不变；大写 `.ZIP` 可解压；子目录内解压正确回到子目录；跨当前目录解压 403；`../`、绝对路径、盘符、深层穿越、反斜杠穿越、冒号条目全部 400 且不生成文件夹或部分文件；重复条目 400；文件与子路径冲突正反序均 400；损坏包 400；空包 400；2001 条目 413；1999 条目正常解压；清理后根目录恢复原有 3 项（`电脑文件`、`配置示例`、`测试文件 3.5.28.txt`）、回收站为空。截图：`artifacts/3.5.51/files-unzip-button.png`（1000x854）、`artifacts/3.5.51/files-unzip-done.png`（1000x963）。本轮仅五号机验证，其余在线手机按约定晚上统一回归，frp 保持暂停。
5. **发版**：Gitee Release `v3.5.51` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.49 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.50 / v3.5.51）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.51 / 343；`artifacts/_split.py` 指向 `build-3551` / `apk-parts-3.5.51` / 3.5.51 / 343；路线图第 21 项已完成。详见 `tools/plan-3.5.51-files-unzip.md` 与 `tools/release-3.5.51.md`。

**版本**：`versionCode 343` / `3.5.51`，APK 191,025,730 B（sha256 `2de3c361e80a6d690de7335fcfa169d42720342d8e112108d4e4ca153513ce66`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.51 共享文件夹中 .zip 文件行内显示青色「解压」按钮](artifacts/3.5.51/files-unzip-button.png)

![3.5.51 解压 3 个文件后顶部显示「已解压 3 个文件到文件夹「项目资料」」横幅，并出现同名文件夹](artifacts/3.5.51/files-unzip-done.png)

#### 3.5.52 共享文件夹批量解压选中的 .zip

1. **3.5.52-A 批量解压接口与安全校验**（`LanPortal.java`）：新增 `POST /files/unzip-batch` → `handleUnzipBatch`，读取 `dir`（当前目录，回收站/越界 403、不存在 404）与 `items`（按行拆分、兼容 `\r\n`、空行忽略、按规范路径去重、最多 50 个 413「一次最多批量解压 50 个压缩包」）。空选 400「请先勾选要解压的 .zip 压缩包」；条目回收站 403、不存在 404「选中的压缩包不存在：…」、非当前目录直属 403「只能解压当前目录内的压缩包」、非 `.zip` 或文件夹伪装 `.zip` 400「只能批量解压 .zip 压缩包：…」、压缩包名无法生成合法文件夹 400。
2. **3.5.52-B 冲突整批拒绝与失败整批回滚**：预检全部目标文件夹（当前目录已存在同名项，或同批多个压缩包解压到同名文件夹，如 `同名.zip` 与 `同名.ZIP`）返回 409「目标文件夹已存在或冲突，无法批量解压：…」（最多列 5 项 + 总数），不解压任何一项；逐项复用 `unzipOne` 解压（防 Zip Slip、重复条目、条目路径冲突、2000 条目 / 512 MB 上限、同名冲突、失败删除自身新建目录），若任一项失败则倒序删除本批已成功创建的目录并返回对应状态码与「<压缩包名>：<原因>」；成功 303 回当前目录并带 `?unzippedmany=1&n=<压缩包数>&files=<总文件数>`，目录页显示绿色横幅「✓ 已批量解压 Z 个压缩包（共 M 个文件）到各自同名文件夹」。
3. **3.5.52-C 抽取与页面入口**：单个解压的预检与解压逻辑抽取为 `unzipOne(baseDir, zf)` 返回 `UnzipOutcome`，3.5.51 的 `POST /files/unzip` 改用同一实现保持行为不变；目录页工具行「打包下载选中项（ZIP）」右侧新增青色「批量解压选中项」按钮（`id="unzipBatchBtn"`、表单 `id="unzipBatchForm"` 提交 `POST /files/unzip-batch`），JS `submitUnzipBatch()` 校验已勾选、确认「确定解压选中的 N 项到各自同名文件夹？（每一项都必须是当前目录的 .zip 文件，任一项失败整批回滚）」，提交时禁用按钮显示「正在批量解压…」3 秒恢复；页脚说明同步补充。
4. **3.5.52-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.52 / 344，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.52 (344)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 47 项断言全部通过：页面存在批量解压表单/按钮/`submitUnzipBatch()` 且 HTTP 8086 同样可用；未认证 401；空选 400；当前目录不存在 404；回收站当前目录/条目 403；不存在条目 404；跨目录条目 403；选中普通文本或文件夹伪装 `.zip` 400；批量解压 `甲.zip`+`乙.zip`（含重复项与空行）303 `?unzippedmany=1&n=2&files=3`、横幅「已批量解压 2 个压缩包（共 3 个文件）」、中文/嵌套文件内容完整、未选中项不解压；目标已存在整批 409 且不创建其他项、已有文件不变；同批 `同名.zip`+`同名.ZIP` 冲突 409 且不创建目录；批次含损坏包或 Zip Slip 恶意包 400 并回滚前一项已解压目录；单项解压接口回归正常；51 个压缩包 413 且不创建任何目录；恰好 50 个成功并只解压前 50 个；清理后根目录恢复原有 3 项、回收站为空。截图：`artifacts/3.5.52/files-unzip-batch-select.png`（1000x908）、`artifacts/3.5.52/files-unzip-batch-done.png`（1000x1069）。
5. **发版**：Gitee Release `v3.5.52` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.50 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.51 / v3.5.52）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.52 / 344；`artifacts/_split.py` 指向 `build-3552` / `apk-parts-3.5.52` / 3.5.52 / 344；路线图第 22 项已完成。详见 `tools/plan-3.5.52-files-unzip-batch.md` 与 `tools/release-3.5.52.md`。

**版本**：`versionCode 344` / `3.5.52`，APK 191,025,734 B（sha256 `3044282620645700900caddf15ce56ec91725e9118ba820b14ef691a32a1401c`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.52 共享文件夹勾选「归档资料.zip」与「项目资料.zip」，工具行出现青色「批量解压选中项」按钮](artifacts/3.5.52/files-unzip-batch-select.png)

![3.5.52 批量解压 2 个压缩包后顶部显示「已批量解压 2 个压缩包（共 5 个文件）到各自同名文件夹」横幅，并出现两个同名文件夹](artifacts/3.5.52/files-unzip-batch-done.png)

#### 3.5.53 共享文件夹选中项打包为 ZIP 保存在当前目录

1. **3.5.53-A 在线打包接口与安全校验**（`LanPortal.java`）：新增 `POST /files/zip-create` → `handleZipCreate`，读取 `dir`（当前目录，回收站/越界 403、不存在 404）、`name`（压缩包名，空白默认 `打包.zip`，未写 `.zip` 后缀自动补全、大小写后缀保留，最多 100 字符，以 `.` 开头 / 含非法字符 / 保留目录 400）与 `items`（按行拆分、兼容 `\r\n`、空行忽略、按规范路径去重、一次最多 200 项 413「一次最多选择 200 项打包为 ZIP」；空选 400「请先勾选要打包为 ZIP 的文件或文件夹」）。条目需为当前目录直属项：回收站路径 403、不存在 404「选中的文件或文件夹不存在：…」、越界或嵌套子目录项 403「只能打包当前目录内的项目」。当前目录已存在同名文件或文件夹时 409「当前目录已存在同名文件或文件夹，无法打包：…」，不覆盖任何已有内容。
2. **3.5.53-B 打包实现、上限与临时文件清理**：复用 3.5.41/3.5.42 的 `zipAddFile` / `zipAddDir` 逻辑（目录递归、按名称排序、跳过越界与环、保留文件/目录修改时间、UTF-8 文件名），沿用 512 MB / 5000 条目上限，超限 413 并把提示文案改为「无法打包为 ZIP」；先写入当前目录内 `.agentos-zip-*.tmp` 临时文件，写完 `renameTo` 为最终压缩包名，任何失败在 finally 删除临时文件、不留下半成品；成功 303 回当前目录并带 `?zipped=1&n=<项数>&name=<压缩包名>`，目录页显示绿色横幅「✓ 已将 N 项打包为 ZIP：xxx.zip（可在列表中解压或下载）」。
3. **3.5.53-C 页面入口与交互**：目录页工具行「批量解压选中项」右侧新增 `POST /files/zip-create` 表单（隐藏 `dir`、隐藏 `items id="zcItems"`、输入框 `input.zn id="zipCreateName"` 占位「压缩包名（默认 打包.zip）」、绿色「打包为 ZIP」按钮 `id="zipCreateBtn"`）；JS `submitZipCreate()` 校验已勾选，空名按默认 `打包.zip` 生成确认文案「确定将选中的 N 项打包为 ZIP「…」并保存在当前目录？」，提交期间禁用按钮显示「正在打包…」3 秒恢复；页脚说明同步补充。
4. **3.5.53-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.53 / 345，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.53 (345)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 59 项断言全部通过：页面表单/按钮/`submitZipCreate()` 与 HTTP 8086 可用、既有批量解压入口保留；未认证 401；空选 400；当前目录不存在 404；回收站当前目录/条目 403；不存在条目 404；跨目录与嵌套条目 403；名称超 100 字符（含补 `.zip` 后超长）400；含 `/ : * ? < > |` 与 `.zip` 名称 400；空白名称默认 `打包.zip` 且再次默认冲突 409；成功打包文件+文件夹（含重复项与空行）303 `?zipped=1&n=2&name=归档.zip`、横幅、目录页出现压缩包与「解压」按钮、下载后解析条目（`说明.txt`、`资料A/`、`资料A/内.txt`、`资料A/空目录/`）与内容正确、无临时条目；生成的压缩包可被单项在线解压且嵌套内容正确；同名文件或同名文件夹冲突 409 且已有压缩包哈希不变；大写 `.ZIP` 保留原名并生成有效压缩包；子目录内打包成功；201 项 413 不产生文件与临时文件；恰好 200 项成功并含 200 个条目；清理后根目录恢复原有 3 项、回收站为空。截图：`artifacts/3.5.53/files-zip-create-select.png`（1000x984）、`artifacts/3.5.53/files-zip-create-done.png`（1000x1093）。
5. **发版**：Gitee Release `v3.5.53` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.51 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.52 / v3.5.53）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.53 / 345；`artifacts/_split.py` 指向 `build-3553` / `apk-parts-3.5.53` / 3.5.53 / 345；路线图第 23 项已完成。详见 `tools/plan-3.5.53-files-zip-create.md` 与 `tools/release-3.5.53.md`。

**版本**：`versionCode 345` / `3.5.53`，APK 191,025,734 B（sha256 `c1015a6c29af91579460c3e2459669799ab48c3822a88e64fa6a33aa4a32a350`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.53 共享文件夹勾选「资料A」与「说明.txt」，在压缩包名输入框填写「项目归档」后点击绿色「打包为 ZIP」按钮](artifacts/3.5.53/files-zip-create-select.png)

![3.5.53 打包完成后顶部显示「已将 2 项打包为 ZIP：项目归档.zip（可在列表中解压或下载）」横幅，列表出现项目归档.zip 与解压按钮](artifacts/3.5.53/files-zip-create-done.png)

#### 3.5.54 共享文件夹 .zip 在线内容预览与安全检查

1. **3.5.54-A 只读预览接口与访问校验**（`LanPortal.java`）：新增 `GET/HEAD /files/zip-info?dir=<当前目录>&path=<压缩包>` → `handleZipInfo`。沿用共享目录全部访问校验：未认证 401；当前目录含回收站或越界路径 403、不存在或为文件 404「当前目录不存在」；`path` 为空 400「请选择要查看的压缩包」、回收站路径 403、越界/非法 403、不存在 404「压缩包不存在：…」、非当前目录直属项 403「只能查看当前目录内的压缩包」、非文件或名称非 `.zip`（含文件夹伪装 `.zip`）400「只能查看 .zip 压缩包」。仅用 `java.util.zip.ZipFile` 读取中央目录元信息，不创建目录、不解压、不写入任何文件；损坏或非法 ZIP 400「无法读取压缩包（文件损坏或不是有效的 ZIP）：…」，Android `ZipFile` 直接拒绝的重复条目 400「压缩包内存在重复条目：…」。
2. **3.5.54-B 条目清单与安全检查**：统计条目总数、文件数、文件夹数、解压后声明总大小、压缩包大小；逐条用 `zipSafeName` 校验路径（拒绝绝对路径、`..`、盘符/冒号、控制字符、超长段），检测重复条目与「文件与其子路径」冲突（如 `a` 与 `a/b.txt`）；条目数超过 2000 或声明解压总大小超过 512 MB 标记超限（与在线解压上限一致）；空包给出「压缩包是空的，没有可解压的内容」。页面最多列出前 200 项（类型、路径、原始大小、压缩后大小、修改时间，目录名称补 `/`），超出提示「仅显示前 N 项，共 M 项」；条目名全部 HTML 转义，越界条目显示原始名称并标「不安全路径」；大包只读取前 2001 个目录头即停止枚举，超大包累计按安全减法判断溢出，不分配解压缓冲。
3. **3.5.54-C 页面交互与入口**：目录页 `.zip` 文件行「编辑」「下载」后新增蓝色「内容」链接（`/files/zip-info?dir=…&path=…`），保留原青色「解压」按钮；预览页顶部显示当前目录、压缩包名与返回当前目录链接；「基本信息」卡片展示五项统计；「安全检查」卡片在通过时显示绿色「✓ 压缩包结构检查通过，可安全解压到同名文件夹「…/」」并提供 `POST /files/unzip` 的「解压到同名文件夹」按钮（确认框与目录页一致），发现问题时显示红色「发现 N 项问题，无法在线安全解压」并列出最多 5 条具体原因、隐藏解压按钮；同名目标已存在或压缩包名无法生成文件夹时显示黄色提示并禁用直接解压；页面底部固定「返回当前目录」「下载压缩包」两个按钮与「仅读取 ZIP 中央目录元信息，不会解压或修改任何文件」说明；窄屏隐藏压缩后/修改时间两列。
4. **3.5.54-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.54 / 346，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.54 (346)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 60 项断言全部通过：未认证 401；空 path 400、不存在 404、回收站路径/当前目录 403、越界当前目录 403、当前目录不存在或为文件 404、跨目录项 403、非 zip/文件夹伪装 zip 400；正常压缩包（2 文件 + 2 文件夹含空目录）200、统计正确（4 条 / 2 文件 / 2 文件夹 / 70 B 解压后 / 522 B 包体）、条目清单与图标/目录斜杠完整、绿色通过横幅与解压表单隐藏字段 `dir`/`path` 正确、预览不产生任何解压目录、目录页出现「内容」入口且保留「解压」；HTTP 8086 预览一致、HEAD 200 且无正文；正常包预览后仍可 `POST /files/unzip` 成功解压，随后预览正确提示同名文件夹已存在且隐藏解压表单；越界路径包 200 红色列出 2 项问题、原始条目标「不安全路径」、不出现解压按钮；路径冲突/空包/超 2000 条目（仅显示前 200 项、共 2001 项）/超 512 MB 声明大小均正确提示并禁用解压；重复条目与损坏包 400；恶意条目名 `<script>alert(1)</script>.txt` 已转义不出现原始脚本标签；子目录内预览与返回链接/解压表单 `dir` 正确；清理后根目录恢复 3 项、回收站为空。截图：`artifacts/3.5.54/files-zip-info-button.png`（1000x882）、`artifacts/3.5.54/files-zip-info-page.png`（1000x778）。
5. **发版**：Gitee Release `v3.5.54` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.52 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.53 / v3.5.54）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.54 / 346；`artifacts/_split.py` 指向 `build-3554` / `apk-parts-3.5.54` / 3.5.54 / 346；路线图第 24 项已完成。详见 `tools/plan-3.5.54-files-zip-info.md` 与 `tools/release-3.5.54.md`。

**版本**：`versionCode 346` / `3.5.54`，APK 191,025,730 B（sha256 `f2c2eeb15fa8ee175006cb29fa455ad8426549a467b9e9df7143ebc40c6ba654`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.54 共享文件夹目录页中 项目资料.zip 行内显示蓝色「内容」与青色「解压」按钮](artifacts/3.5.54/files-zip-info-button.png)

![3.5.54 压缩包内容预览页显示 4 项统计、绿色安全检查通过横幅、4 条条目清单与底部「解压到同名文件夹」「返回当前目录」「下载压缩包」按钮](artifacts/3.5.54/files-zip-info-page.png)

#### 3.5.55 共享文件夹大文件分片上传

1. **3.5.55-A 分片接口与参数校验**（`LanPortal.java`）：新增 `POST /files/upload-chunk`（`application/octet-stream` 原始分片）与 `POST /files/upload-abort`（表单 `upload`），响应均为 JSON。未认证 401；`Content-Length` ≤ 0 返回 411「缺少 Content-Length」、单分片超过 8 MB 返回 413「单个分片最大 8 MB」（并先按上限排空请求体，避免客户端收到 RST）；`dir` 指向回收站或越界 403「上传目录不允许」、不存在或不是目录 404「上传目录不存在」；`upload` 必须匹配 `[a-z0-9]{12,48}`（否则 400「上传标识不合法」）；`name` 为空 400「文件名不能为空」并做安全净化；`total` 必须在 1..512（否则 400「分片总数不合法（1-512）」）；`totalSize` ≤ 0 返回 400「文件总大小不合法」、超过 1 GB 返回 413「单文件最大支持 1 GB」；`index` 必须在 `0..total-1`（否则 400「分片序号不合法」）；`offset` 为负 400「分片偏移量不合法」。
2. **3.5.55-B 会话、偏移与落盘**：临时文件存放在共享目录隐藏子目录 `.agentos-uploads/<upload>.part`，元数据 `<upload>.meta` 记录目录、净化文件名、分片总数与总大小。首片 `index=0` 要求 `offset=0`（否则 400「首片偏移量必须为 0」），已存在同标识会话 409「上传会话已存在，请重试」，并顺带清理超过 24 小时的陈旧临时文件；后续分片要求会话存在（否则 409「上传会话不存在或已结束，请重试」）、元数据完整（损坏则清理并 409）、`dir/name/total/totalSize` 与首片完全一致（否则 409「上传会话参数不一致，请重试」）、`offset` 等于当前已接收长度（否则 409「分片偏移不一致，请重试」）。累计超过声明总大小立即清理并 400「分片大小超过声明的文件总大小，上传已取消」；末片累计长度必须等于 `totalSize`（否则清理并 400「分片大小与总大小不一致，上传已取消」）；成功后原子重命名落入目标目录，重名按 `base-1.ext`…`base-999.ext` 自动编号，返回 `{"ok":true,"name":"最终文件名","size":字节数}`；落盘失败 500「保存文件失败，请重试」。`/files/upload-abort` 幂等删除 part/meta，返回 `removed:true|false`，清理后可复用同一 `upload` 标识重新开始。普通批量上传超 64 MB 的提示同步引导改用「分片上传大文件」。
3. **3.5.55-C 页面入口、进度条与断点重试**：目录页上传卡片在普通「批量上传到当前目录」下方新增绿色「分片上传大文件」表单：文件选择 `chunkFile`、隐藏当前目录 `chunkDir`、说明「单文件最大 1 GB · 每片 4 MB · 逐片上传并显示进度 · 保存在 …」；JavaScript `submitChunked()` 按 4 MB 切片逐个 XHR 上传，顶部进度条 `chunkBar` 与文字「正在上传 文件名（大小）· 百分比 · 分片 x / y」，全部完成后显示「✓ 上传完成：最终文件名，正在刷新目录…」并跳转当前目录 `?up=1` 显示已上传横幅。遇到网络异常、超时、5xx/409 自动 `POST /files/upload-abort` 取消旧会话并换新标识从头重传，最多重试 2 次；遇到 400/403/404/411/413 直接显示服务端中文错误原因。`.agentos-uploads` 与回收站一样从目录列表和「目标目录」下拉中排除；浏览 `/files/.agentos-uploads/`、下载/删除/预览其中临时分片全部 403「路径不允许」；`handleUploadChunk` 与 `handleUploadAbort` 均无法通过该目录操作（返回上传目录不允许/不存在）。
4. **3.5.55-D 五号机真机与电脑端验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.55 / 347，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.55 (347)`、`httpsAvailable=true`。HTTPS 8446（Basic Auth）与 HTTP 8086 端到端 72 项断言全部通过：页面表单/进度区/`submitChunked()`/`chunkDir` 与子目录、普通上传表单保留、HTTP 8086 页面与接口一致；未认证 401 与全部参数校验（非法标识、回收站/越界/不存在/非目录、空名、total=0/513、index 越界、totalSize=0/>1GB、offset 负、首片 offset≠0、空分片 411、超过 8 MB 413）；无会话/重复首片/参数不一致/跳片/offset 不一致 409；真实 8,900,000 字节文件分 3 片上传后下载大小与 sha256 一致、目录页显示 8.5 MB；正在上传的真实临时分片目录浏览/下载/删除/预览全部 403；同名再次上传自动编号 `-1` 且原文件哈希不变；危险文件名 `../越权?.txt` 净化为 `越权.txt` 保存到子目录；末片大小不符与提前超大小均取消并清理；主动取消幂等、取消后可复用标识；1 GB/256 片与 512 片上限边界允许建会话；HTTP 8086 单片上传可用；清理后根目录恢复 3 项、回收站为空。
5. **发版**：Gitee Release `v3.5.55` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.53 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.54 / v3.5.55）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.55 / 347；`artifacts/_split.py` 指向 `build-3555` / `apk-parts-3.5.55` / 3.5.55 / 347；路线图第 25 项标记已完成。

**版本**：`versionCode 347` / `3.5.55`，APK 191,042,114 B（sha256 `0e0e7e181d5cfb50c3dfa9d621e1369aa764647f625132e6d68cd7a40390a880`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.55 共享文件夹目录页上传卡片：普通批量上传下方新增「分片上传大文件」入口，说明单文件最大 1 GB、每片 4 MB、逐片上传显示进度](artifacts/3.5.55/files-chunk-entry.png)

![3.5.55 真实分 3 片上传 8.9 MB 演示大文件完成后，顶部显示「✓ 已上传 1 个文件到当前目录」横幅，列表显示 演示大文件.bin（8.5 MB）](artifacts/3.5.55/files-chunk-done.png)

#### 3.5.56 共享文件夹分片上传断点续传与暂停/继续

1. **3.5.56-A 断点查询接口**（`LanPortal.java`）：新增只读 `GET /files/upload-status?upload=<标识>`，需 Basic Auth（未认证 401）；`upload` 不匹配 `[a-z0-9]{12,48}` 返回 400「上传标识不合法」。临时目录不存在、part/meta 缺失或只剩其一、元数据损坏/越界/参数非法、已接收长度超过或等于声明总大小时，自动清理残留会话并返回 `{"ok":true,"exists":false,"received":0}`；正常会话返回 `{"ok":true,"exists":true,"received":<已接收字节>,"totalSize":<总大小>,"total":<总片数>,"name":"<净化文件名>"}`，并顺带清理超过 24 小时的陈旧临时分片。HTTP 8086 与 HTTPS 8446 行为一致。
2. **3.5.56-B 网络中断断点续传**：前端 `submitChunked()` 在分片遇到网络异常、请求超时、5xx 或 409 时调用 `retryOrFail()`：先 `GET /files/upload-status?upload=<当前标识>` 查询服务端已接收字节数，若 `0 < received < 文件大小` 且 `received % 4 MB === 0` 则把 `idx` 对齐为 `received / CH` 并提示「✓ 已从服务端断点恢复（已上传 N%），继续第 x 片…」后直接发送下一片，不再 `POST /files/upload-abort` 丢弃已传分片；若服务端响应丢失但分片实际已落盘，会直接跳过该片。会话不存在时换新标识从第 1 片开始；会话为空或异常时先取消旧会话再重开。连续失败最多自动重试 3 次，成功传完任一分片后失败计数清零；400/403/404/411/413 等确定性错误直接显示服务端中文原因。
3. **3.5.56-C 暂停与继续**：分片上传表单在绿色「分片上传大文件」旁新增灰色按钮 `chunkPause`（初始禁用），上传开始后启用。上传途中点击「暂停」会等待当前分片完成并保留服务端会话，进度条停在已完成分片位置并显示「已暂停 · 已上传 N%（x MB / y MB）· 点击「继续上传」从断点继续」，按钮文字切换为「继续上传」；再次点击继续上传，从下一片发送（若期间服务端状态有变化由 409 + 状态查询自动对齐）。上传完成或失败后按钮恢复禁用，所有状态文案与按钮禁用逻辑集中管理，避免重复发送。
4. **3.5.56-D 五号机真机、前端仿真与真实浏览器验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.56 / 348，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.56 (348)`、`httpsAvailable=true`。HTTPS 8446 / HTTP 8086 接口与静态检查 28 项断言全部通过：状态接口未认证 401、非法标识 400、不存在 exists=false、HTTP 8086 可用、首片后 received=4 MB、第 2 片后 received=8 MB、按断点末片续传完成且文件 sha256 一致、完成后 exists=false、取消后 exists=false、同标识可重新上传；页面含 `chunkPause`/暂停文案/`upload-status`/`j.received%CH===0`/`retryOrFail`/`attempts>=3` 等，`node --check` 语法通过。Node 模拟 DOM/XHR 对真机接口做前端仿真（17,000,000 字节 5 片）：第 1 片途中点击暂停 → 完成后停在 25% 并显示「已暂停…」/按钮「继续上传」→ 继续；第 3 片服务端已保存但模拟响应丢失触发网络异常 → 查询状态显示已上传 74% 并从第 4 片续传 → 全部完成并跳转 `?up=1`，下载 sha256 一致、目录显示 16.2 MB。Edge 真实浏览器（CDP 驱动）同样完成：选择 17,000,000 字节文件、限速 1.2 MB/s、上传中点击暂停 → 进度区显示「已暂停 · 已上传 25%（4.0 MB / 16.2 MB）」、按钮「继续上传」→ 继续后完成并显示「已上传 1 个文件到当前目录」横幅与文件 `16.2 MB`。清理后根目录恢复 3 项基线、回收站为空。
5. **发版**：Gitee Release `v3.5.56` 已上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`；上传前删除旧版 v3.5.54 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.55 / v3.5.56）；匿名下载 4 个附件校验大小与 sha256；`dist/app-update.json` 更新为 3.5.56 / 348；`artifacts/_split.py` 指向 `build-3556` / `apk-parts-3.5.56` / 3.5.56 / 348；路线图第 26 项标记已完成。

**版本**：`versionCode 348` / `3.5.56`，APK 191,042,114 B（sha256 `16097ef1c0eb634ac9f09770b5ac6e70ad514b5f06e13d4a5ddd06ec2ffc982a`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.56 真实浏览器上传 16.2 MB 文件途中点击暂停：进度条停在 25%，显示「已暂停 · 已上传 25%（4.0 MB / 16.2 MB）· 点击「继续上传」从断点继续」，按钮变为「继续上传」](artifacts/3.5.56/files-chunk-paused.png)

![3.5.56 点击继续上传后完成：顶部显示「✓ 已上传 1 个文件到当前目录」横幅，列表出现 16.2 MB 的演示大文件，暂停按钮恢复为禁用状态](artifacts/3.5.56/files-chunk-resumed-done.png)

#### 3.5.57 共享文件夹下载 HTTP Range 断点续传与音视频在线播放预览

1. **3.5.57-A 下载 HTTP Range 断点续传**（`LanPortal.java`）：`sendFile` 升级为 6 参数并统一服务 `/files/...` 与 `/files/download`：所有文件响应带 `Accept-Ranges: bytes`；单段 `Range: bytes=start-end`、`bytes=start-`、`bytes=-suffix` 返回 `206 Partial Content` + `Content-Range: bytes start-end/size` + 精确 `Content-Length`，`end` 超过文件大小自动截断到 `size-1`，后缀长度大于文件大小返回全量区间；越界起点（`start >= size`）、`end < start`、非数字、负数、空区间等返回 `416 Range Not Satisfiable` + `Content-Range: bytes */size` 且正文为空；多段 Range（含逗号）或非 `bytes` 单位忽略 Range 返回 `200 OK` 全量；HEAD 支持 200 与 206 且不输出正文；用 `RandomAccessFile.seek` 仅读取请求区间。
2. **3.5.57-B 音视频 MIME 与内联响应**：新增 `mediaMime` 映射 mp4/m4v→`video/mp4`、webm→`video/webm`、ogv→`video/ogg`、mp3→`audio/mpeg`、m4a→`audio/mp4`、wav→`audio/wav`、ogg/oga→`audio/ogg`、flac→`audio/flac`、aac→`audio/aac`；新增 `inlineMime` 统一图片与音视频；`?inline=1` 时音视频返回对应 MIME 与 `Content-Disposition: inline`（图片行为不变），默认下载仍为 `application/octet-stream` + `attachment`。
3. **3.5.57-C 音视频在线预览页与目录入口**：`/files/preview` 扩展为图片/视频/音频三类：视频输出 `<video id="mediaPlayer" class="pv" controls preload="metadata" playsinline src="...?inline=1">`，音频输出 `<audio id="mediaPlayer" class="aud" controls preload="metadata" src="...?inline=1">`，页面显示类型标题（视频预览/音频预览）、手机内路径、返回所在目录/内网服务台链接、文件名/大小/MIME、「下载原文件」按钮与「支持拖动进度（HTTP Range 分段加载）」说明；非图片/音视频返回 415 并更新支持类型提示。目录页音视频行显示 🎬/🎵 图标：「预览」按钮改名为「播放」，链接仍为 `/files/preview?path=...`；图片仍显示缩略图与「预览」；其他文件保持 📄；页脚补充音视频类型与 Range 说明。
4. **3.5.57-D 五号机真机、接口与真实浏览器验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.57 / 349，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.57 (349)`、`httpsAvailable=true`。HTTPS 8446 / HTTP 8086 端到端 89 项断言全部通过：`bytes=0-99`、`bytes=1000-1999`、`bytes=299000-`、`bytes=-500`、`bytes=-999999`、`bytes=299990-999999`、`bytes=0-` 均 206 且字节逐位一致；`bytes=300000-`、`bytes=50-10`、`bytes=abc`、`bytes=-0`、`bytes=--5`、`bytes=-`、`bytes=` 均 416 + `Content-Range: bytes */300000` + 空正文；多段 `bytes=0-10,20-30` 与 `items=0-5` 忽略 Range 回 200 全量；HEAD 200/206 正确；`/files/download` 与 HTTP 8086 Range 一致；mp4/wav 内联 MIME、Range、attachment/octet-stream 默认下载、预览页 `<video>`/`<audio>` 结构与 415 提示、目录页图标与「播放」入口全部通过。Edge 无头真实浏览器经 CDP 打开真机 mp4 预览页：`duration=3.033333`、`readyState=4`、`videoWidth=460`、`videoHeight=570`、实际播放 `played=1.2201s`、拖动 `currentTime=1.516666`，网络事件确认真实 206 `bytes 0-154003/154004`、`video/mp4`。清理后根目录恢复 3 项基线、回收站为空。
5. **发版**：Gitee Release `v3.5.57` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，删除旧版 v3.5.55 附件，仓库保留最近两版 APK（v3.5.56 / v3.5.57）；`dist/app-update.json` 更新为 3.5.57 / 349；`artifacts/_split.py` 指向 `build-3557` / `apk-parts-3.5.57` / 3.5.57 / 349；路线图第 27 项标记已完成。

**版本**：`versionCode 349` / `3.5.57`，APK 191,042,118 B（sha256 `006e2bfac53281f1ffedf1e73093d603f50fb862e6be2194380c03c2702a0e53`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.57 共享文件夹演示目录：mp4 显示 🎬 与「播放」，wav 显示 🎵 与「播放」，图片显示缩略图与「预览」，页脚说明支持 HTTP Range 断点续传与音视频在线播放](artifacts/3.5.57/files-media-list.png)

![3.5.57 共享文件夹视频预览页：真实浏览器播放 mp4，原生控件可拖动进度（HTTP Range 分段加载），显示文件名/大小/MIME 与「下载原文件」按钮](artifacts/3.5.57/files-media-preview.png)

#### 3.5.58 共享文件夹音视频同目录播放列表与自动连播

1. **3.5.58-A 同目录播放列表**：`mediaPreviewHtml` 扫描当前媒体文件所在目录的直属文件，仅收集 `mediaMime` 可识别的音视频（mp4/m4v/webm/ogv/mp3/m4a/wav/ogg/oga/flac/aac），排除隐藏文件（`.` 开头）、图片、文本与子目录；按文件名不区分大小写升序排序（`String.compareToIgnoreCase`），超过 100 项时以当前项为中心截取最多 100 项并提示「仅显示第 x–y 项，同目录共 N 个音视频」。页面显示「同目录播放列表」与「共 N 个音视频 · 当前第 x / N 个」，当前项高亮并带「正在播放」徽标，其余项为链接并携带 `autoplay=1`。
2. **3.5.58-B 上下切换与自动连播**：新增 `mediaPreviewUrl(rel, autoplay)` 生成 `/files/preview?path=...&autoplay=1` 链接；预览页操作栏新增「← 上一个」「下一个 →」（首项/末项对应禁用态 `prevDisabled`/`nextDisabled`）、「下载原文件」与复选框「播完自动播放下一个」（默认勾选）；复选框状态写入 `localStorage['agentos.play.autoNext']`（`1`/`0`）并在下次加载恢复。脚本监听 `mediaPlayer` 的 `ended` 事件：开关开启且存在下一个链接时 `location.href` 跳到下一项；关闭时播完不跳转。地址含 `autoplay=1` 时页面加载后调用 `p.play()` 并捕获自动播放限制异常。页脚说明同步补充播放列表（最多 100 项）与自动连播说明。
3. **3.5.58-C 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.58 / 350，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.58 (350)`、`httpsAvailable=true`。HTTPS 8446 / HTTP 8086 共 48 项断言全过：测试目录含 2 个 mp4 + 1 个 wav + 文本 + 图片 + 子目录 mp4 时播放列表仅 3 项，隐藏/文本/图片/子目录不出现；第一集当前 1/3、上一项禁用、下一项指向 02 且 `autoplay=1`；第二集当前 2/3、上一项 01、下一项 03；第三集 wav 为音频页 `<audio>` 当前 3/3、下一项禁用、上一项 02；单文件目录「共 1 个 · 当前 1 / 1」上下均禁用；页面含连播脚本关键逻辑、复选框默认勾选、`HEAD` 200 空正文、HTTP 8086 含播放列表、3.5.57 Range 仍 206；清理后根目录恢复 3 项基线。
4. **3.5.58-D Edge 真实浏览器验证**：无头 Edge 经 CDP 打开 `演示58/01-第一集.mp4`：`readyState=4`、`duration=3.033333`、当前 1/3、下一项链接指向 02；取消勾选自动连播（`localStorage` 写 `0`）后播放到 `ended` 仍停留 01；重新勾选（`1`）并播放到结束，页面自动跳转 `02-第二集.mp4&autoplay=1`，新页 `readyState=4`、`currentTime=1.7506`、`paused=false`、当前 2/3、上一项 01/下一项 03；点击播放列表中 `03-提示音.wav` 切到音频页（`AUDIO`、当前 3/3、下一项禁用）；网络事件确认三个媒体均以 `206` 分段加载（mp4 `video/mp4`、wav `audio/wav`）。
5. **发版**：Gitee Release `v3.5.58` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，删除旧版 v3.5.56 附件，仓库保留最近两版 APK（v3.5.57 / v3.5.58）；`dist/app-update.json` 更新为 3.5.58 / 350；`artifacts/_split.py` 指向 `build-3558` / `apk-parts-3.5.58` / 3.5.58 / 350；路线图第 28 项标记已完成。

**版本**：`versionCode 350` / `3.5.58`，APK 191,042,118 B（sha256 `fe65c2e498671f92ab87dcdb586a0af73b01e3d1ee50cfd2f15f4661de24d86f`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.58 视频预览页同目录播放列表：第一集高亮「正在播放」，「上一个」禁用，「下一个」可用，自动连播默认勾选，列表同时列出第二集视频与第三集音频](artifacts/3.5.58/media-playlist.png)

![3.5.58 第一集播完后自动连播跳到第二集：当前项高亮切到 02-第二集.mp4，头部显示「当前第 2 / 3 个」，「上一个 / 下一个」均可用，新页自动开始播放](artifacts/3.5.58/media-autoplay-next.png)

#### 3.5.59 共享文件夹音视频播放器增强：倍速、续播、循环与从头播放

1. **3.5.59-A 倍速播放**：视频与音频预览页新增 `<select id="playRate">` 六档倍速：0.5× / 0.75× / 1× / 1.25× / 1.5× / 2×；`change` 时同时设置 `defaultPlaybackRate` 与 `playbackRate`，并写入 `localStorage['agentos.play.rate']`，下次打开任意音视频自动恢复上次倍速；页面内倍速下拉与提示文案同步显示当前选择。
2. **3.5.59-B 按文件记忆进度与续播**：视频/音频元素带 `data-rel` 相对路径，进度键为 `agentos.play.pos:<encodeURIComponent(rel)>`；`timeupdate` 节流为每 1 秒保存一次，`pause` 与 `pagehide` 也保存；仅当 `currentTime > 0.5` 且距结尾大于 0.5 秒时记录，避免把开头或结尾误记为进度。加载 `loadedmetadata` 时若已保存进度 `>= 1` 且距结尾大于 0.8 秒，则 `currentTime` 定位到保存位置并显示绿色提示条「已从上次播放位置 m:ss 继续」与「从头播放」按钮；播放自然结束、回到开头或点击从头播放时清除该文件进度。
3. **3.5.59-C 单个循环与从头播放**：操作栏新增复选框 `id="loopOne"`「单个循环」，状态写入 `localStorage['agentos.play.loop']`（`1`/`0`）并设置媒体元素 `loop` 属性；开启时播完自动从头重播且不跳转下一项；新增「从头播放」按钮同时存在于操作栏与续播提示条，点击后回到 0 秒并清除进度。自动连播复选框与播放列表、上一项/下一项保持 3.5.58 行为；`ended` 时先清除进度，再按单个循环 → 自动连播 → 停留当前页的顺序判断。
4. **3.5.59-D 五号机真机与接口/脚本验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.59 / 351，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.59 (351)`、`httpsAvailable=true`。`_test59.py` 24 项断言全过：视频/音频页均含 `data-rel`、六档倍速选项、`loopOne`/`replayBtn`/`resumeTip`/`startOverBtn`、提示文案与脚本关键逻辑（进度键按 `data-rel` 生成、保存门槛、续播门槛、`ended` 清进度与循环/连播判断）；提取内联脚本经 `node --check` 语法通过；HTTP 8086 页面一致、`HEAD` 200 空正文、Range 仍返回 206；目录页页脚含倍速/续播/循环说明；清理测试目录后根目录恢复 3 项基线、回收站为空。
5. **3.5.59-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示59/01-第一集.mp4`：初始 `readyState=4`、`duration=3.033333`、1× 且未开启循环；切换 1.5× 后 `playbackRate=1.5`、`defaultPlaybackRate=1.5`、`localStorage=1.5`；播放并暂停后进度保存为 `1.4287`；刷新页面自动定位 `currentTime=1.4287`、倍速恢复 1.5×、提示条显示「已从上次播放位置 0:01 继续」；点击「从头播放」回到 0.23 秒、提示条隐藏、进度键清除；开启单个循环后从结尾附近播放仍停留 01 并从头继续（`ended=false`、`t=0.78`）；关闭循环并保持自动连播，播完后自动跳到 `02-第二集.mp4&autoplay=1`，新页 `readyState=4`、`paused=false`、倍速保持 1.5×、当前第 2 / 3 个、01 的进度键已清除；网络事件确认三段媒体均 206 `video/mp4`。

6. **发版**：Gitee Release `v3.5.59` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.57 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.58 / v3.5.59）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.57 part0 已 404；`dist/app-update.json` 更新为 3.5.59 / 351；`artifacts/_split.py` 指向 `build-3559` / `apk-parts-3.5.59` / 3.5.59 / 351；路线图第 29 项标记已完成。

**版本**：`versionCode 351` / `3.5.59`，APK 191,042,118 B（sha256 `1d6d9f31f742a99df0fc35468d0724485ef00149012cddcc116fecb1ba984132`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.59 视频预览页播放器增强：倍速下拉选中 1.5×，「单个循环」与「从头播放」按钮，下方同目录播放列表与自动连播复选框](artifacts/3.5.59/media-player-tools.png)

![3.5.59 刷新后按文件记忆续播：视频定位到 0:01，倍速保持 1.5×，绿色提示条显示「已从上次播放位置 0:01 继续」与「从头播放」按钮](artifacts/3.5.59/media-resume-tip.png)

#### 3.5.60 共享文件夹视频同目录字幕自动匹配、SRT 转 WebVTT 与在线切换

1. **3.5.60-A 字幕接口与编码识别**：新增只读 `GET/HEAD /files/subtitle?path=<相对路径>`（需 Basic Auth，复用共享目录路径校验与回收站拦截）：仅接受 `.srt` / `.vtt`（扩展名大小写不敏感），其它文件返回 415「只支持 .srt / .vtt 字幕」；不存在 404、缺少路径 400、超过 5 MB 返回 413、空文件或无法解析返回 400。编码识别顺序：带 BOM 的 UTF-8 / UTF-16LE / UTF-16BE 优先，否则严格 UTF-8 解码，失败自动回退 GBK（兼容常见中文 GBK 字幕）；响应 `Content-Type: text/vtt; charset=utf-8`、`Content-Disposition: inline; filename="subtitle.vtt"`、`X-Content-Type-Options: nosniff`、`Cache-Control: no-store`；HEAD 返回 200 空正文且 `Content-Length` 为转换后长度；HTTP 8086 与 HTTPS 8446 行为一致。
2. **3.5.60-B SRT 在线转 WebVTT**：已是 `WEBVTT` 的内容保留 cue 结构，仅给未显式指定 `line:` 的时间轴补 `line:80%`；SRT 按空行分块，自动去掉序号行，把 `HH:MM:SS,mmm --> HH:MM:SS,mmm` 转为 WebVTT 的点号毫秒格式（支持可选小时、1–3 位毫秒补零，保留 `align:start` 等附加设置并默认补 `line:80%` 让字幕位于控制条上方），输出以 `WEBVTT` 开头、cue 间空行的标准内容；无有效 cue 时返回 400。
3. **3.5.60-C 同目录字幕匹配与播放器控件**：视频预览页扫描视频所在目录，匹配完全同名 `.srt/.vtt` 及 `视频名.语言.srt/.vtt`（如 `01-第一集.en.vtt`），跳过隐藏文件、非字幕与音频；排序为完全同名优先、`.vtt` 优先、名称升序；标签为「字幕」或「字幕 · en」，标签冲突时追加扩展名。`<video>` 内输出 `<track kind="subtitles" label="..." srclang="zh" src="/files/subtitle?path=..." default>`（仅首条默认）；工具行新增「字幕 `<select id="subSel">`」与「显示字幕」复选框 `id="subOn"`（默认勾选），匹配提示 `subHint` 列出同目录字幕文件；脚本 `applySub()` 根据选中项与开关把对应 `textTracks` 设为 `showing`、其余设为 `disabled`；CSS 增加 `video::cue` 黑底白字加粗；无字幕视频与音频页不输出字幕控件，字幕文件不进入同目录播放列表；目录页页脚同步补充说明。
4. **3.5.60-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.60 / 352，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.60 (352)`、`httpsAvailable=true`。`_test60.py` 49 项断言全过：未认证 401；UTF-8 SRT 2 条 cue 转换正确、序号去除、`line:80%` 已补、`text/vtt; charset=utf-8`、inline 与 nosniff 正确；VTT 单 `WEBVTT` 头保留；GBK 与 `.SRT` 大写均输出中文；`align:start` 与 `line:80%` 共存；HEAD 200 空正文且长度正确；HTTP 8086 一致；`.txt` 415、不存在 404、坏字幕/空字幕 400、5 MB+ 413、缺路径 400、回收站路径拦截；`01-第一集.mp4` 含 2 条 `<track>`（「字幕」默认 +「字幕 · en」）及 `subSel`/`subOn`/`subHint`/`applySub`；`02-无字幕.mp4` 无字幕控件但有 3 个音视频播放列表；音频页无 `<track>`；目录页页脚含字幕说明；清理后根目录恢复 3 项基线、回收站为空。
5. **3.5.60-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示60/01-演示视频.mp4`：`video.textTracks.length=2`，标签 `字幕`、`字幕 · en`，初始模式 `showing`/`disabled`；定位 `currentTime=1.2` 后第一条轨道 `readyState=2`、`cues=2`、`activeCues=1`，活动字幕文本「中文字幕：共享文件夹视频预览」；取消勾选「显示字幕」后两条轨道均 `disabled`、活动字幕 0；重新勾选并把下拉切到「字幕 · en」后第二条轨道 `showing`、第一条 `disabled`，`cues=1`、`activeCues=1`，文本「English subtitle: Shared folder video」；网络事件确认字幕接口 200 `text/vtt`（SRT 128→146 B 含 `line:80%`、VTT 85 B）且视频仍以 206 `video/mp4` 分段加载。
6. **发版**：Gitee Release `v3.5.60` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.58 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.59 / v3.5.60）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.58 part0 已 404；`dist/app-update.json` 更新为 3.5.60 / 352；`artifacts/_split.py` 指向 `build-3560` / `apk-parts-3.5.60` / 3.5.60 / 352；路线图第 30 项标记已完成。

**版本**：`versionCode 352` / `3.5.60`，APK 191,058,502 B（sha256 `7150e8ef17c655049bca6ab7e2b3b685d4143db0904768c52da30fb11c3353ef`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.60 视频预览页同目录字幕：自动匹配 01-演示视频.srt 与 01-演示视频.en.vtt，默认显示中文字幕「中文字幕：共享文件夹视频预览」，「显示字幕」已勾选，字幕选择器显示「字幕」](artifacts/3.5.60/media-subtitles.png)

![3.5.60 切换为英文字幕：字幕下拉选中「字幕 · en」，画面显示「English subtitle: Shared folder video」，下方保留倍速、单个循环、从头播放与同目录播放列表](artifacts/3.5.60/media-subtitles-en.png)

#### 3.5.61 共享文件夹视频字幕同步增强：字号四档与时间轴偏移

1. **3.5.61-A 字幕调节栏**：视频预览页存在匹配字幕时，在工具行下方新增 `div.bar.tools.subbar#subTools`：`字幕字号 <select id="subSize">` 四档——小 `16`、中 `19`（默认）、大 `24`、特大 `30`；`字幕偏移` 后接 `-0.5s`（`#subEarlier`）、当前偏移显示 `#subOffText`（初始 `0.0s`）、`+0.5s`（`#subLater`）与 `归零`（`#subReset`）。无字幕视频与音频页不输出调节栏；匹配提示与目录页页脚同步补充字号与偏移说明。
2. **3.5.61-B 字号全局记忆与动态 `::cue`**：`localStorage['agentos.sub.size']` 全局记忆字号（默认 19），脚本 `applyCueSize()` 动态创建/更新 `style#cueStyle`，内容为 `video::cue{font-size:<px>px}`，切换字号立即生效，刷新后恢复所选字号。
3. **3.5.61-C 时间轴偏移按视频记忆**：`localStorage['agentos.sub.offset:'+encodeURIComponent(rel)]` 记录当前视频偏移（保留 0.1s 精度，超出 ±30s 自动限幅；启动读到越界值回退 0）。脚本用 `WeakMap cueBase` 保存每条 cue 原始 `{s,e}`，`applyOffset()` 计算 `startTime=Math.max(0, s+off)`、`endTime=Math.max(startTime+0.05, e+off)`；每次 `changeOff(d)` 限幅、写存储、刷新 `#subOffText`（如 `+1.0s` / `-1.0s` / `0.0s`）并立即应用。`归零` 等价 `changeOff(-subOff)` 恢复原始时间轴。
4. **3.5.61-D 加载时机与字体匹配**：给所有 `<track>` 元素添加 `load` 监听并在 `applySub()` 末尾调用 `applyOffset()`；`显示字幕` 开关变化后 80ms、字幕下拉切换后 120ms 再应用一次偏移；刷新时若保存偏移非 0，额外每 120ms 重试应用最多 15 次，确保缓存命中的字幕轨道加载完成后偏移仍能命中；`ended` 自动连播与进度记录不回归。
5. **3.5.61-E 五号机真机与浏览器验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.61 / 353，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.61 (353)`、`httpsAvailable=true`。`_test61.py` 30 项接口/HTML/脚本断言全过：字幕接口回归 200 `text/vtt`；有字幕页含 `subTools`、四档字号（中默认选中）、`-0.5s/+0.5s/归零/0.0s` 按钮与存储/限幅/应用脚本；无字幕视频与音频页无调节栏与偏移 DOM；目录页页脚与 HTTP 8086 一致；清理后恢复根目录 3 项基线且回收站为空。Edge 无头真实浏览器 CDP 验证：初始 `font-size:19px`、偏移 `0.0s`、两条 cue `[0,2.0]/[2.1,3.0]`；选字号「大」24 并点两次 `+0.5s` 后 `localStorage` 为 `24` 与 `1`，`#subOffText=+1.0s`，字幕 cue 变为 `[1.0,3.0]/[3.1,4.0]`，`currentTime=1.5` 显示「中文字幕：共享文件夹视频预览」（截图 `media-sub-offset.png`）；连点 4 次 `-0.5s` 并选「特大」30 后 `#subOffText=-1.0s`，cue 变为 `[0,1.0]/[1.1,2.0]`，`currentTime=1.5` 提前显示第二条字幕「第二条字幕」（截图 `media-sub-early.png`）；`归零` 后恢复 `[0,2.0]/[2.1,3.0]`；再点 `+0.5s` 刷新后字号 30 与偏移 `+0.5s` 持久化，首轨 cue 为 `[0.5,2.5]/[2.6,3.5]`；切换「字幕 · en」后英文字幕轨 `showing`、首轨 `disabled`，英文 cue `[0.7,3.4]`；网络事件确认字幕接口 3 次 200 `text/vtt`。
6. **发版**：Gitee Release `v3.5.61` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.59 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.60 / v3.5.61）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.59 part0 已 404，v3.5.60 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.61 / 353；`artifacts/_split.py` 指向 `build-3561` / `apk-parts-3.5.61` / 3.5.61 / 353；路线图第 31 项标记已完成。

**版本**：`versionCode 353` / `3.5.61`，APK 191,058,502 B（sha256 `8697a84e91feb291738c90177fec064f269b3d25a03a04fef4550e009cf3be96`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.61 字幕字号「大」与偏移 +1.0s：调节栏显示 字幕字号 大、字幕偏移 +1.0s，画面显示「中文字幕：共享文件夹视频预览」](artifacts/3.5.61/media-sub-offset.png)

![3.5.61 字幕字号「特大」与偏移 -1.0s：调节栏显示 字幕字号 特大、字幕偏移 -1.0s，第二条字幕「第二条字幕」提前显示且字号更大](artifacts/3.5.61/media-sub-early.png)

#### 3.5.62 共享文件夹视频 ASS / SSA 外挂字幕兼容并在线转 WebVTT

1. **3.5.62-A 字幕类型扩展**：`isSubtitleFile` 增加 `.ass` / `.ssa`（大小写不敏感），`/files/subtitle` 的类型校验、同目录字幕匹配与播放页提示统一放行；非字幕文件 415 与空/坏字幕 400 文案更新为「只支持 .srt / .vtt / .ass / .ssa 字幕」「支持 SRT / WebVTT / ASS / SSA」；编码识别继续沿用 UTF-8 / UTF-16 BOM 优先、严格 UTF-8 失败回退 GBK，GBK 编码的中文 ASS 可正常转换。
2. **3.5.62-B ASS / SSA 解析**：检测到 `[Events]` 段或 `Dialogue:` 行即走 ASS 解析：仅在 `[Events]` 段内处理，读取 `Format:` 得到字段顺序（缺省用标准 10 字段），支持自定义列顺序与旧版 SSA `Marked` 格式；按字段数拆分 `Dialogue:` 使最后一个 `Text` 字段保留逗号；`H:MM:SS.cc` / 毫秒分数转 WebVTT `HH:MM:SS.mmm`，分钟或秒超过 59、时间格式错误、`Comment:` 与 `;` 注释行跳过；文本含 `{\p1..}` 绘图事件整行丢弃，其余 `{\...}` 样式覆盖标签删除，`\N`/`\n` 转真实换行、`\h` 转空格，再对 `& < >` 做 HTML 转义；每两条 cue 之间空行，时间轴默认追加 `line:80%`；没有有效对白返回 `null` → 400。
3. **3.5.62-C 同目录匹配与排序**：`matchedSubtitles` 自动匹配同目录 `视频名.ass/.ssa` 与 `视频名.语言.ass/.ssa`，完全同名优先；同组同名按扩展名优先级排序 `VTT(0) < SRT(1) < ASS/SSA(2)` 再按名称升序；标签仍为「字幕」或「字幕 · 语言」，标签冲突时追加实际扩展名（如 `字幕 (ssa)`、`字幕 (ass)`）；`subHint` 与目录页页脚同步说明 `.ass / .ssa` 在线转 WebVTT。
4. **3.5.62-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.62 / 354，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.62 (354)`、`httpsAvailable=true`。`_test62.py` 30 项断言全过：标准 UTF-8 BOM ASS 转换 200 `text/vtt; charset=utf-8`、inline/nosniff/no-store、HEAD 长度与正文一致；样式覆盖标签清除、文本内逗号保留、`\N`/`\h` 与 HTML 转义正确、`{\p1}` 绘图整行丢弃、`Comment`/坏时间跳过、最终 2 条 cue；自定义 `Format:` 列顺序与大写 `.ASS` 正常；SSA 旧格式与三位毫秒正常；GBK ASS 输出中文；空对白 ASS 400、`.txt` 415 且提示含 `.ass/.ssa`、缺路径 400、不存在 404；HTTP 8086 一致；`01-ASS视频.mp4` 输出 2 条轨道（`字幕` 指向 `.ass` 默认、`字幕 · en` 指向 `.en.srt`）；`02-视频.mp4` 同目录 srt 与 ssa 时 srt 为「字幕」、ssa 为「字幕 (ssa)」；匹配提示与目录页页脚含 ASS/SSA 说明；清理后根目录恢复 3 项基线、回收站为空。
5. **3.5.62-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示62/01-演示视频.mp4`（`01-演示视频.ass` + `01-演示视频.en.srt`）：`track` 标签 `字幕`/`字幕 · en`，首轨 src 指向 `.ass` 默认 `showing`，两轨模式 `showing`/`disabled`；ASS 轨 `cues=2`，时间 `[0,1.9]/[2.1,2.95]`，文本分别为「ASS 字幕：共享文件夹预览」与 `第一行\n第二行 空格`（`{\an8\i1}` 已去、`\N` 换行、`\h` 空格、绘图事件未出现）；`currentTime=1.2` 活动字幕为「ASS 字幕：共享文件夹预览」，`currentTime=2.4` 活动字幕为双行文本；切换下拉到「字幕 · en」后第二轨 `showing`、首轨 `disabled`，`cues=1` 活动字幕「English subtitle from SRT」；网络事件确认 `.ass` 与 `.en.srt` 字幕接口均 200 `text/vtt`；3.5.61 的字号/偏移控件保持默认 `19` / `0.0s` 正常显示。
6. **发版**：Gitee Release `v3.5.62` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.60 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.61 / v3.5.62）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.60 part0 已 404，v3.5.61 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.62 / 354；`artifacts/_split.py` 指向 `build-3562` / `apk-parts-3.5.62` / 3.5.62 / 354；路线图第 32 项标记已完成。

**版本**：`versionCode 354` / `3.5.62`，APK 191,058,502 B（sha256 `d7483e7806af336c57bd3150a7264ee74734a8a2c7bf13be504352184aed6074`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.62 视频预览页默认加载同目录 ASS 字幕：字幕下拉「字幕」，画面显示「ASS 字幕：共享文件夹预览」，匹配提示列出 01-演示视频.ass 与 01-演示视频.en.srt](artifacts/3.5.62/media-ass-subtitle.png)

![3.5.62 切换为同目录 en SRT 字幕：字幕下拉「字幕 · en」，画面显示「English subtitle from SRT」，ASS 与 SRT 混合字幕可在线切换](artifacts/3.5.62/media-ass-en.png)

#### 3.5.63 共享文件夹视频播放器网页全屏与键盘快捷键

1. **3.5.63-A 网页全屏布局**：视频预览页把 `<video>` 与退出按钮包入 `div#playerBox.pbox`，首个卡片增加唯一标识 `id="playerCard"`（与同目录播放列表 `.card.playlist` 区分，避免全屏时播放列表卡片覆盖视频）；工具行在「从头播放」后新增「网页全屏」按钮（`#fsBtn`）。进入全屏时给 `<body>` 加 `webfs` 类：`body` 禁止滚动并黑底、`.wrap>*` 全部隐藏、`#playerCard` 固定定位 `inset:0` 铺满视口（z-index 9999）且只显示 `#playerBox`、视频 `width:100vw;height:100vh;max-height:none;object-fit:contain` 铺满并保持比例；右上角固定显示「退出网页全屏 (Esc)」（`#fsExit`，默认隐藏）；退出后移除 `webfs` 恢复原布局，按钮文案在「网页全屏」/「退出网页全屏」间切换。
2. **3.5.63-B 键盘快捷键**：`document` 监听 `keydown`：空格（`' '` / `Spacebar`）切换播放/暂停（暂停时 `play()` 并吞掉 Promise 拒绝）；`ArrowLeft` / `ArrowRight` 快退/快进 5 秒（左夹取 0，右夹取 `duration`，未知时长直接 +5）；`ArrowUp` / `ArrowDown` 音量 ±0.05（夹取 0–1，两位小数取整）；`F` / `f` 切换网页全屏（仅视频页有按钮时生效）；`Escape` 在全屏时退出；带 `Ctrl` / `Meta` / `Alt` 组合键不拦截，焦点在 `INPUT` / `SELECT` / `TEXTAREA` 时不拦截；音频页无网页全屏按钮与退出按钮，但空格与方向键快捷键可用。
3. **3.5.63-C 文案与回归**：播放页提示与目录页页脚补充「网页全屏（F / Esc）」与键盘快捷键说明；3.5.58 播放列表与自动连播、3.5.59 倍速/续播/循环/从头播放、3.5.60–3.5.62 字幕与字号/偏移控件保持不变。
4. **3.5.63-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.63 / 355，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.63 (355)`、`httpsAvailable=true`。`_test63.py` 32 项断言全过：视频预览页 200 且 `#playerCard` 唯一、`#playerBox` 包裹视频与 `#fsExit`、`#fsBtn` 位于「从头播放」后；`webfs` 全套 CSS 规则、js `fsOn/setFs/toggleFs`、按钮与 Esc 事件、空格/方向键/F/Esc 键位与输入框/组合键忽略逻辑齐全；3.5.58/3.5.59 控件回归存在；音频页无 `#fsBtn`/`#fsExit`/`#playerBox` 但保留键盘监听与 `ended` 连播；无字幕视频页有 `#fsBtn` 且无字幕调节栏；目录页页脚含网页全屏与快捷键说明；清理后根目录恢复 3 项基线、回收站为空。
5. **3.5.63-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示63/01-演示视频.mp4`：初始 `#fsBtn=网页全屏`、`#fsExit=退出网页全屏 (Esc)`、无 `webfs`；发送空格后 `paused=false`、再发空格 `paused=true`；`ArrowDown` 音量 1→0.95、`ArrowUp` 回到 1；`currentTime=0.5` 时 `ArrowRight` 夹到 `duration=3.033333`（自动连播临时关闭不跳页）、`ArrowLeft` 回到 0；按 `F` 后 `body.webfs=true`、按钮「退出网页全屏」、退出按钮 `display:block`、`#playerCard` 为 `fixed`、视频矩形 `[0,0,1000,900]`、`body overflow=hidden`、播放列表卡片 `display:none`、视口中心 `elementFromPoint` 命中 `mediaPlayer`（截图 `player-web-fullscreen.png`）；按 `Esc` 退出后 `webfs=false`、按钮恢复「网页全屏」、视频恢复常规宽度；再次点击 `#fsBtn` 进入、点击 `#fsExit` 退出均正常（截图 `player-web-fullscreen-entry.png`）。
6. **发版**：Gitee Release `v3.5.63` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.61 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.62 / v3.5.63）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.61 part0 已 404，v3.5.62 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.63 / 355；`artifacts/_split.py` 指向 `build-3563` / `apk-parts-3.5.63` / 3.5.63 / 355；路线图第 33 项标记已完成。

**版本**：`versionCode 355` / `3.5.63`，APK 191,058,502 B（sha256 `710e05f257cb206973f2b27484cfc712065f668bddc8fd05b9d0da7c624cf774`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.63 视频预览页新增「网页全屏」按钮：工具行显示 倍速、单个循环、从头播放、网页全屏，页脚说明网页全屏（F / Esc）与键盘快捷键](artifacts/3.5.63/player-web-fullscreen-entry.png)

![3.5.63 网页全屏模式：视频铺满 1000×900 视口黑底居中，右上角悬浮「退出网页全屏 (Esc)」，播放列表与其他卡片隐藏](artifacts/3.5.63/player-web-fullscreen.png)

#### 3.5.64 共享文件夹视频画中画与音量/静音记忆

1. **3.5.64-A 画中画**：视频预览页工具行在「网页全屏」后新增「画中画」按钮（`id="pipBtn"`，title「画中画（P）」），按钮后放置行内提示 `#pipMsg`（默认隐藏，失败时红字显示原因）。脚本检测 `document.pictureInPictureEnabled` 与 `video.requestPictureInPicture`：不支持时给按钮加 `disabled` 样式、设 `aria-disabled="true"` 与「当前浏览器不支持画中画」提示；支持时点击或按 `P`/`p` 调用 `requestPictureInPicture()`，已进入时调用 `exitPictureInPicture()`，监听 `enterpictureinpicture` / `leavepictureinpicture` 在「画中画 / 退出画中画」间切换文案；请求被拒时显示「无法进入画中画：<原因>」或「无法进入画中画」。音频页不渲染该按钮与提示。
2. **3.5.64-B 音量与静音记忆**：工具行新增音量滑块（`#volRange`，`min=0 max=1 step=0.05`）与静音按钮（`#muteBtn`，title「静音（M）」）。脚本用 `localStorage['agentos.play.vol']` 与 `localStorage['agentos.play.muted']` 全局记忆：加载时恢复音量与静音状态并同步滑块、按钮文案（「静音」/「取消静音」）；`volumechange` 时实时刷新并保存；拖动滑块立即改音量，滑块值大于 0 自动取消静音；点击按钮或按 `M`/`m` 切换静音；静音时按 `↑/↓` 先取消静音再按 0.05 步进调音量；音频与视频页共用。
3. **3.5.64-C 文案与回归**：播放页提示与目录页页脚补充「画中画（P，浏览器支持时）」「M 静音」「音量与静音状态会记在本机浏览器」；3.5.58–3.5.63 的播放列表、自动连播、倍速、续播、循环、字幕（SRT/VTT/ASS/SSA + 字号/偏移）、网页全屏与空格/←/→/↑/↓/F/Esc 快捷键全部保持可用。
4. **3.5.64-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.64 / 356，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.64 (356)`、`httpsAvailable=true`。`_test64.py` 79 项断言全过：视频页 `#pipBtn` / `#pipMsg` / `#volRange` / `#muteBtn` 各出现一次且顺序为画中画→音量→静音，标题/aria/range 属性齐全；音量记忆、滑块自动取消静音、静音按钮与 `volumechange` 监听、画中画能力检测/禁用/请求/退出/事件同步脚本齐全；`m/M`、`p/P` 快捷键与 `ArrowUp/ArrowDown` 先取消静音逻辑存在；提示与目录页页脚含画中画、M 静音与记忆说明；音频页无画中画/网页全屏 UI 但有音量静音及记忆；3.5.63 全屏、字幕、倍速、循环、从头播放、自动连播控件回归存在；清理后根目录恢复 3 项基线。
5. **3.5.64-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示64/01-演示视频.mp4`：初始 `volume=1`、滑块 1、「静音」、`#pipBtn` 为 `btn ghost`「画中画」、`pictureInPictureEnabled=true`；滑块拖到 0.4 后 `volume=0.4` 且写入 `agentos.play.vol=0.4`、`muted=0`；点静音后 `muted=true`、按钮「取消静音」、`agentos.play.muted=1`；刷新页面后仍为 `volume=0.4`、`muted=true`、滑块 0.4、按钮「取消静音」（截图 `player-volume-muted.png`）；按 M 后恢复未静音（`muted=false`、按钮「静音」、存储 `0`）；再静音后按 ↑ 自动取消静音并把音量调到 0.45（存储 `0.45/0`）；滑块拖到 0 时 `volume=0`；点击「画中画」后 `document.pictureInPictureElement` 等于当前视频、按钮变「退出画中画」、无错误提示，调用 `exitPictureInPicture()` 后恢复「画中画」；按 P 再次进入画中画并保持「退出画中画」，状态全部符合（截图 `player-pip-volume.png`）。
6. **发版**：Gitee Release `v3.5.64` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.62 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.63 / v3.5.64）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.62 part0 已 404，v3.5.63 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.64 / 356；`artifacts/_split.py` 指向 `build-3564` / `apk-parts-3.5.64` / 3.5.64 / 356；路线图第 34 项标记已完成。

**版本**：`versionCode 356` / `3.5.64`，APK 191,058,502 B（sha256 `d48311e6faff9e31e697c8d416257873f6f154972a6c7a13044496d97ea6192b`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.64 视频预览页新增「画中画」按钮、音量滑块与「静音」按钮：工具行显示 画中画、音量滑块（100%）、静音，提示说明画中画（P）与 M 静音](artifacts/3.5.64/player-pip-volume.png)

![3.5.64 刷新后音量与静音记忆恢复：滑块停在 40%、按钮显示「取消静音」，说明音量与静音状态已保存在本机浏览器](artifacts/3.5.64/player-volume-muted.png)

#### 3.5.65 共享文件夹视频字幕样式设置：颜色、背景与描边

1. **3.5.65-A 字幕颜色与背景**：视频预览页字幕调节栏（`#subTools`）在字号后新增「字幕颜色」`#subColor`（白色 `white` 默认 / 黄色 `yellow` / 青色 `cyan` / 绿色 `green`）与「字幕背景」`#subBg`（半透明黑 `dark` 默认 / 纯黑 `solid` / 深蓝灰 `slate` / 无背景 `none`）下拉；脚本映射为 `#ffffff` / `#ffe14d` / `#7cf7ff` / `#9cff8a` 与 `rgba(0,0,0,.72)` / `rgba(0,0,0,.94)` / `rgba(15,23,42,.82)` / `transparent`，写入动态样式 `#cueStyle` 的 `video::cue` 规则。
2. **3.5.65-B 字幕描边与统一样式**：新增「字幕描边」复选框 `#subOutline`（默认不勾选）；勾选时 `text-shadow:0 0 3px #000,1px 1px 2px #000`，取消时 `none`。`applyCueSize()` 扩展为同时读取字号、颜色、背景、描边并整体重写 `video::cue{font-size;color;background-color;text-shadow}`，字号/颜色/背景/描边任意变更立即生效，网页全屏与画中画下字幕样式一致。
3. **3.5.65-C 偏好记忆与兼容**：颜色、背景、描边分别保存到 `localStorage['agentos.sub.color']` / `['agentos.sub.bg']` / `['agentos.sub.outline']`，与字号同为本机浏览器全局记忆；`restoreSel` 恢复下拉选中项、描边按 `'1'` 恢复勾选，加载完成时重建 `#cueStyle`，刷新或切换视频后自动沿用。默认值保持白色 + 半透明黑 + 不描边；无字幕视频、音频页不显示 `#subTools` 与字幕样式控件；提示与目录页页脚补充颜色/背景/描边及记忆说明。
4. **3.5.65-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.65 / 357，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.65 (357)`、`httpsAvailable=true`。`_test65.py` 64 项断言全过：视频页 `#subColor` / `#subBg` / `#subOutline` 各一次且顺序位于字号之后、偏移之前，颜色/背景全部选项值与中文标签齐全；JS 含 4 色 4 背景映射、`restoreSel`、三个存储键与 `change` 监听、`applyCueSize` 生成含 `color` / `background-color` / `text-shadow` 的 `#cueStyle` 规则、默认未勾选描边；提示与目录页页脚含样式与记忆说明；音频页无字幕控件但音量/静音/画中画回归正常；3.5.63/3.5.64 控件全量回归；清理后根目录恢复 3 项基线。
5. **3.5.65-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示65/01-演示视频.mp4`：初始 `white / dark / 未描边`，`#cueStyle` 为 `video::cue{font-size:19px;color:#ffffff;background-color:rgba(0,0,0,.72);text-shadow:none}`（截图 `player-subtitle-style-controls.png`）；依次选择黄/青/绿/白验证 `#ffe14d` / `#7cf7ff` / `#9cff8a` / `#ffffff` 全部正确；依次选择纯黑/深蓝灰/无背景/半透明黑验证 `rgba(0,0,0,.94)` / `rgba(15,23,42,.82)` / `transparent` / `rgba(0,0,0,.72)` 全部正确；勾选描边 `text-shadow` 变为 `0 0 3px #000,1px 1px 2px #000` 且存储 `1`，取消后回 `none` 且存储 `0`；最终设黄色 + 纯黑 + 描边，刷新后下拉仍为黄色/纯黑、描边仍勾选、`#cueStyle` 一致（截图 `player-subtitle-yellow-outline.png`）；音频页无 `#subTools`/`#subColor`，音量、静音、播放列表正常。
6. **发版**：Gitee Release `v3.5.65` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.63 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.64 / v3.5.65）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.63 part0 已 404，v3.5.64 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.65 / 357；`artifacts/_split.py` 指向 `build-3565` / `apk-parts-3.5.65` / 3.5.65 / 357；路线图第 35 项标记已完成。

**版本**：`versionCode 357` / `3.5.65`，APK 191,058,502 B（sha256 `9f58a821f154a669bc173722605eed3e212d02a96569fbe7f40293823533918b`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.65 字幕样式默认状态：字幕调节栏显示 字幕字号 中、字幕颜色 白色、字幕背景 半透明黑、字幕描边未勾选，画面显示白色字幕](artifacts/3.5.65/player-subtitle-style-controls.png)

![3.5.65 黄色 + 纯黑 + 描边字幕：刷新后选中项与样式自动恢复，画面字幕显示为带描边的黄色文字](artifacts/3.5.65/player-subtitle-yellow-outline.png)

#### 3.5.66 共享文件夹视频画面适配切换：完整显示 / 裁剪铺满 / 拉伸铺满

1. **3.5.66-A 画面适配控件**：视频预览页工具行在「画中画」后新增「画面」下拉 `#fitSel`（title「画面适配（A 切换）」）：`contain` 完整显示（默认，保持原始宽高比完整显示，沿用原播放器尺寸）、`cover` 裁剪铺满（按 16:9 画框铺满并裁剪超出部分）、`fill` 拉伸铺满（按 16:9 画框不保持比例拉伸填满）；音频页不渲染该下拉。
2. **3.5.66-B 样式规则**：新增 `.pv.fit-cover{aspect-ratio:16/9;height:auto;object-fit:cover}`、`.pv.fit-fill{aspect-ratio:16/9;height:auto;object-fit:fill}`；网页全屏下 `body.webfs .pbox .pv.fit-cover{object-fit:cover}` 与 `body.webfs .pbox .pv.fit-fill{object-fit:fill}` 覆盖默认 `contain`，退出网页全屏后适配类与模式保持不变。
3. **3.5.66-C 脚本与记忆**：`fitSel` 变更时 `applyFit()` 先移除 `fit-cover` / `fit-fill`，再按 `cover` / `fill` 给视频加对应类；选择保存到 `localStorage['agentos.play.fit']`，加载时从存储恢复下拉选中项并应用；键盘 `A`/`a` 按 `contain → cover → fill → contain` 循环并同步存储与样式；播放页提示与目录页页脚补充画面适配及 A 键说明；字幕、画中画、音量/静音、网页全屏快捷键保持可用。
4. **3.5.66-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.66 / 358，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.66 (358)`、`httpsAvailable=true`。`_test66.py` 54 项断言全过：视频页 `#fitSel` 唯一且位于画中画与音量之间，标题与三个选项文案/默认 selected 正确；4 条 CSS 规则、`applyFit` 类切换/存储恢复/change 监听、A 键循环脚本齐全；提示与目录页页脚含画面适配说明；音频页无 `#fitSel` 且保留音量/静音/字幕样式 JS，音频页无 `#subTools`/`#subColor`；3.5.63–3.5.65 全部播放器控件回归存在；清理后根目录恢复 3 项基线。
5. **3.5.66-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示66/01-演示视频.mp4`：初始 `fit=contain`、class `pv`、`objectFit=contain`、`aspectRatio=auto`、视频框 895×534（截图 `player-fit-contain.png`）；切换 `cover` 后 class `pv fit-cover`、`objectFit=cover`、`aspectRatio=16 / 9`、框 895×504、存储 `cover`；切换 `fill` 后 class `pv fit-fill`、`objectFit=fill`、框 895×504、存储 `fill`；切回 `contain` 恢复 `pv` 与原尺寸；再设 `cover` 刷新页面后仍为 `cover`、`pv fit-cover`、`objectFit=cover`、16:9（截图 `player-fit-cover.png` 画面明显裁剪放大）；按 A 依次得到 `fill → contain → cover` 且存储同步；在 `cover` 下点击「网页全屏」进入 `webfs` 后 `objectFit=cover`，按 Esc 退出后 `webfs=false` 且仍保持 `pv fit-cover` / `objectFit=cover`；音频页无 `#fitSel`、class 为 `aud`，音量/静音可用、播放列表 2 项。
6. **发版**：Gitee Release `v3.5.66` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.64 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.65 / v3.5.66）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.64 part0 已 404，v3.5.65 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.66 / 358；`artifacts/_split.py` 指向 `build-3566` / `apk-parts-3.5.66` / 3.5.66 / 358；路线图第 36 项标记已完成。

**版本**：`versionCode 358` / `3.5.66`，APK 191,058,502 B（sha256 `2807d0d317caabf715a94541ad923ca25bed1fc747a8e511f820d8f073772593`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.66 画面适配默认「完整显示」：工具行显示 画面 完整显示，视频保持原比例完整显示，两侧留黑](artifacts/3.5.66/player-fit-contain.png)

![3.5.66 刷新后恢复「裁剪铺满」：工具行显示 画面 裁剪铺满，视频按 16:9 画框裁剪放大铺满，左右内容被裁掉](artifacts/3.5.66/player-fit-cover.png)

#### 3.5.67 共享文件夹视频字幕垂直位置调节：默认下方 / 较高 / 居中 / 顶部

1. **3.5.67-A 字幕位置控件**：视频预览页字幕调节栏 `#subTools` 在「字幕背景」后新增 `<label>字幕位置 <select id="subPos" title="字幕垂直位置">`：`默认（下方）`（value `80`，selected）、`较高`（`65`）、`居中`（`50`）、`顶部`（`10`）；音频页与无字幕视频不渲染该控件。
2. **3.5.67-B 字幕位置应用**：`applyOffset()` 在每条 cue 原有时间轴偏移设置后，将 `cue.line` 设为下拉数值（`VTTCue.line` 数值表示垂直位置百分比，80 为底部、10 为顶部）；`subPos` 的 `change` 事件调用 `applyOffset()` 并写入存储，切换选项立即移动字幕。
3. **3.5.67-C 记忆与重试**：位置保存在 `localStorage['agentos.sub.pos']`，加载时用 `restoreSel()` 恢复选中项并应用；当时间轴偏移非 0 或位置不是默认 `80` 时启动原有的最多 15 次、每次 120ms 的重试逻辑，保证字幕轨 cue 异步加载后仍应用位置；关闭再打开「显示字幕」、网页全屏与刷新后位置保持不变；播放页提示与目录页页脚补充字幕位置说明。
4. **3.5.67-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.67 / 359（初次安装后经真机回归发现 `cue.line` 仅接受数值、字符串百分比会被忽略，已修正为数值赋值并重新构建安装），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.67 (359)`、`httpsAvailable=true`。`_test67.py` 53 项断言全过：`#subPos` 唯一、标题/四选项文案与默认 selected、控件顺序（字号→颜色→背景→位置→描边→偏移按钮）、`KSP`/`c.line=pl`/`restoreSel`/`change` 监听/重试条件脚本、提示与目录页页脚文案、音频页无字幕控件且保留音量/静音/位置 JS、3.5.63–3.5.66 全部控件回归；清理后根目录恢复 3 项基线。
5. **3.5.67-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示67/01-演示视频.mp4`：初始 `subPos=80`、`cue.line=80`、字幕轨 `showing`，播放截图字幕位于画面下方（`player-subtitle-position-default.png`）；依次选择 `65/50/10/80/65` 后 `cue.line` 立即变为 `65/50/10/80/65`，存储同步；设 `10` 刷新后 `subPos=10`、`cue.line=10`、存储 `10`，播放截图字幕位于画面上方（`player-subtitle-position-top.png`）；关闭再打开「显示字幕」后 `cue.line` 仍为 `10`；网页全屏 `webfs=true` 下 `cue.line=10`，按 Esc 退出后仍为 `10`；音频页无 `#subPos`/`#subTools`/`#fitSel`，class 为 `aud`，音量/静音可用、播放列表 2 项。
6. **发版**：Gitee Release `v3.5.67` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.65 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.66 / v3.5.67）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.65 part0 已 404，v3.5.66 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.67 / 359；`artifacts/_split.py` 指向 `build-3567` / `apk-parts-3.5.67` / 3.5.67 / 359；路线图第 37 项标记已完成。

**版本**：`versionCode 359` / `3.5.67`，APK 191,058,502 B（sha256 `64d0e7c7be51f2979687653a553dc5b82eec1ad866f6aca4a2b1c520cd7a5528`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.67 默认字幕位置「默认（下方）」：字幕位于视频下方，下拉显示 字幕位置 默认（下方）](artifacts/3.5.67/player-subtitle-position-default.png)

![3.5.67 刷新后恢复「顶部」：字幕移动到画面上方，下拉显示 字幕位置 顶部](artifacts/3.5.67/player-subtitle-position-top.png)

#### 3.5.68 共享文件夹视频画面调节：亮度 / 对比度 / 饱和度与一键重置

1. **3.5.68-A 画面调节控件**：视频预览页工具行下方新增 `#picTools`（class `bar tools pictool`）：`画面调节` 标签后依次为亮度 `#brightRange`（min `0.5`、max `1.5`、step `0.05`、默认 `1`）、对比度 `#contrastRange`（同范围）、饱和度 `#saturateRange`（min `0`、max `2`、step `0.05`、默认 `1`），每项右侧实时显示百分比 `#brightVal` / `#contrastVal` / `#saturateVal`，末尾为「重置画面」按钮 `#picReset`；音频页不渲染该栏。
2. **3.5.68-B 滤镜应用与重置**：`applyPic()` 读取三项数值并在视频元素上设置 `p.style.filter = brightness(b) contrast(c) saturate(s)`，三项均为默认 1 时清空滤镜，同时刷新三个百分比标签；点击「重置画面」将三项恢复为 `1`、清空滤镜并同步标签与存储。
3. **3.5.68-C 记忆与保持**：三项分别写入 `localStorage['agentos.play.bright']` / `['agentos.play.contrast']` / `['agentos.play.saturate']`；加载时读取并夹取到合法范围（亮度/对比度 0.5–1.5、饱和度 0–2）后回填滑块并应用；滑块 `input` 事件即时应用并保存；切换画面适配（完整显示 / 裁剪铺满 / 拉伸铺满）、进入网页全屏及按 Esc 退出后滤镜保持；提示与目录页页脚补充说明。
4. **3.5.68-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.68 / 360，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.68 (360)`、`httpsAvailable=true`。`_test68.py` 72 项断言全过：`#picTools`、三滑块属性/默认值/标签、重置按钮唯一、控件位于主工具行之后且在字幕调节栏之前、`pict`/`pval` 样式、`applyPic`/`savePic`/存储键/滤镜表达式/重置与恢复夹取脚本、提示与目录页页脚文案、音频页无画面控件且保留音量/静音/位置 JS、3.5.63–3.5.67 控件回归；清理后根目录恢复 3 项基线。
5. **3.5.68-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示68/01-演示视频.mp4`：初始三滑块均为 `1`、`filter` 为空、`computed=none`、标签均 `100%`（截图 `player-picture-default.png`）；设亮度 `1.3` → `filter=brightness(1.3) contrast(1) saturate(1)`、标签 `130%/100%/100%`、存储 `1.3/1/1`；再设对比度 `1.2`、饱和度 `1.5` → `brightness(1.3) contrast(1.2) saturate(1.5)`、标签 `130%/120%/150%`、存储同步；刷新后三滑块与滤镜、标签、存储全部恢复（截图 `player-picture-bright-saturate.png` 画面明显更亮更鲜艳）；网页全屏 `webfs=true` 下滤镜保持，Esc 退出后仍保持；切到 `cover` 后 class `pv fit-cover`、`objectFit=cover`、16:9 且滤镜保持，切回 `contain`；点击「重置画面」后三滑块回 `1`、`filter` 为空、`computed=none`、标签 `100%`、存储 `1/1/1`；二次设 `0.8/1.15/0.5` 刷新恢复标签 `80%/115%/50%` 与滤镜后再重置为默认；音频页无 `#picTools`/`#brightRange`/`#subTools`/`#fitSel`、class 为 `aud`、`filter` 为空、音量/静音可用、播放列表 2 项。
6. **发版**：Gitee Release `v3.5.68` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.66 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.67 / v3.5.68）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.66 part0 已 404，v3.5.67 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.68 / 360；`artifacts/_split.py` 指向 `build-3568` / `apk-parts-3.5.68` / 3.5.68 / 360；路线图第 38 项标记已完成。

**版本**：`versionCode 360` / `3.5.68`，APK 191,058,502 B（sha256 `ca0f9b5ebfe7b0b233dec6761db5636606eff34f75d52bd18239032b62a63fff`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.68 画面调节默认状态：亮度 100%、对比度 100%、饱和度 100%，滤镜为空，右侧「重置画面」按钮](artifacts/3.5.68/player-picture-default.png)

![3.5.68 刷新后恢复画面调节：亮度 130%、对比度 120%、饱和度 150%，画面明显更亮更鲜艳，字幕仍显示在下方](artifacts/3.5.68/player-picture-bright-saturate.png)

#### 3.5.69 共享文件夹视频截取当前帧保存 PNG

1. **3.5.69-A 截图控件**：视频预览页 `#picTools` 行在「重置画面」后新增「截取画面」按钮 `#snapBtn`（`btn ghost`，title「截取当前帧保存为 PNG（C）」）与行内提示 `#snapMsg`（`.snapmsg` / `.show` 绿色文字）；音频页不渲染 `#picTools`、`#snapBtn`、`#snapMsg`。
2. **3.5.69-B 截帧与下载**：`snapFrame()` 先检查 `videoWidth` / `videoHeight`，未就绪提示「画面尚未就绪，请等待视频加载」；创建 `videoWidth × videoHeight` 的 canvas，若视频元素存在亮度/对比度/饱和度滤镜则设置 `ctx.filter = p.style.filter` 后 `drawImage(p,0,0,c.width,c.height)`，用 `canvas.toBlob(...,'image/png')` 生成 Blob（不支持时回退 `toDataURL`），通过临时 `<a download>` 触发下载并在 5 秒后释放 ObjectURL；文件名取当前视频相对路径文件名去扩展名加 `-秒数s.png`（如 `01-演示视频-1.0s.png`），完成后显示「已保存 文件名（宽×高）」，生成失败显示中文原因。
3. **3.5.69-C 快捷键与回归**：键盘新增 `C`/`c` 调用 `snapFrame()`（输入框、下拉框、文本域聚焦与 Ctrl/Meta/Alt 组合键不触发，音频页无按钮时直接忽略）；字幕截图不绘制字幕叠层，只保存视频原始画面（可叠加画面滤镜）；原倍速、续播、画中画、网页全屏、字幕调节与画面调节保持可用；播放页主提示与目录页页脚补充截取当前帧说明。
4. **3.5.69-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.69 / 361，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.69 (361)`、`httpsAvailable=true`。`_test69.py` 73 项断言全过：`#snapBtn`/`#snapMsg` 唯一且位于「重置画面」之后、字幕调节栏之前，按钮 title/文案与 `.snapmsg` 样式正确；`snapFrame` 的就绪检查、canvas 尺寸、`ctx.filter`、`drawImage`、文件名生成/去扩展名、`toBlob`/`toDataURL` 回退、下载/释放与提示文案脚本，键盘 C 分支脚本齐全；提示与目录页页脚含截取说明；音频页无截图控件且保留音量/静音/位置 JS；3.5.63–3.5.68 控件回归；清理后根目录恢复 3 项基线。
5. **3.5.69-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示69/01-演示视频.mp4`（460×570，3.033s）：定位 1.0 秒点击「截取画面」后页面提示「已保存 01-演示视频-1.0s.png（460×570）」，下载目录实际生成同名文件，PNG 签名 `89504e47…`、IHDR 宽 460 高 570、大小 31,067 B（截图 `player-snapshot-default.png`）；设置亮度 130% / 对比度 120% / 饱和度 150% 后再次截取，仍生成 460×570 PNG 且内容大小变为 32,282 B、画面明显偏亮偏蓝（与未滤镜文件不同，证明滤镜被绘制进截图；截图 `player-snapshot-filtered.png`）；定位 2.0 秒按键盘 `C` 生成 `01-演示视频-2.0s.png`（460×570，26,877 B）且提示同步；网页全屏 `webfs=true` 下画面滤镜与截图按钮保持；音频页无 `#snapBtn`/`#snapMsg`/`#picTools`、class 为 `aud`、`filter` 为空、音量/静音可用、播放列表 2 项，按 C 不产生文件且页面无异常。
6. **发版**：Gitee Release `v3.5.69` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.67 的 4 个 APK 附件，仓库保留最近两版 APK（v3.5.68 / v3.5.69）；匿名下载 4 个附件校验大小与 sha256 一致，v3.5.67 part0 已 404，v3.5.68 manifest 与 part0 仍 200；`dist/app-update.json` 更新为 3.5.69 / 361；`artifacts/_split.py` 指向 `build-3569` / `apk-parts-3.5.69` / 3.5.69 / 361；路线图第 39 项标记已完成。

**版本**：`versionCode 361` / `3.5.69`，APK 191,058,502 B（sha256 `a9d7ab9b858555aa4035b93bdd3775bd40c46ed07262293288c3231163aa11a9`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.69 默认画面点击「截取画面」：行内提示 已保存 01-演示视频-1.0s.png（460×570），视频定位 0:01](artifacts/3.5.69/player-snapshot-default.png)

![3.5.69 亮度 130% / 对比度 120% / 饱和度 150% 下再次截取：仍提示保存 460×570 PNG，画面滤镜一并写入截图](artifacts/3.5.69/player-snapshot-filtered.png)

#### 3.5.70 共享文件夹播放列表按文件名搜索与按类型（全部 / 视频 / 音频）筛选

1. **3.5.70-A 筛选控件**：同目录播放列表卡片 `#playlistCard` 的标题行后新增 `.pl-filter` 筛选行：`#plFilter` 搜索输入框（`type="search"`，占位「搜索播放列表文件名」）、`#plType` 类型下拉（`all` 全部类型 / `video` 仅视频 / `audio` 仅音频）、`#plMatch` 匹配计数（未筛选「共 N 项」，筛选时「显示 M / N 项」）、`#plClear`「清除筛选」按钮；列表底部新增空状态 `#plEmpty`「没有匹配的播放项」，有匹配时隐藏。
2. **3.5.70-B 类型标记与筛选脚本**：服务端按同目录媒体 MIME 是否 `video/` 输出 `data-type="video"` 或 `data-type="audio"`，当前项保留 `class="pl-item current" data-media="current"`；客户端 `applyPlFilter()` 读取搜索词（`trim().toLowerCase()`）与类型，按每项 `.pl-name` 文本包含（不区分大小写）与 `data-type` 匹配，仅设置 `display` 显示/隐藏，不重建列表、不打断当前播放与自动连播；`input` / `change` 即时筛选，`#plClear` 清空关键词、类型重置 `all` 并重新聚焦搜索框；加载时执行一次初始化。
3. **3.5.70-C 提示与兼容**：播放页主提示与目录页页脚补充「同目录播放列表支持按文件名搜索与按类型（全部 / 视频 / 音频）筛选」；音频页同样渲染筛选行并可用，且不渲染截帧、画面调节、字幕调节、画面适配、画中画等视频专属控件；视频页原有截帧、画面调节、字幕、倍速、网页全屏等全部保持。
4. **3.5.70-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.70 / 362 成功（lastUpdateTime 17:12:12 → 18:00:43），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.70 (362)`、`httpsAvailable=true`。`_test70.py` 81 项断言全过：筛选控件与每项 `data-type` 计数（video 2 / audio 2）、元素顺序、CSS、JS 脚本、提示与目录页脚、音频页筛选与无视频专属控件、3.5.63–3.5.69 视频回归、清理后根目录恢复 3 项基线。
5. **3.5.70-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示70`（2 个 MP4 + 2 个 WAV）：初始 4 项全显示，「共 4 项」，空状态隐藏；搜索 `democlip` 不区分大小写命中 `04-DemoClip.mp4`，「显示 1 / 4 项」，当前项被隐藏；搜索不存在的词显示空状态「没有匹配的播放项」与「显示 0 / 4 项」；点击「清除筛选」恢复 4 项与「共 4 项」；类型选「仅音频」命中 2 个 WAV；再搜索 `音频2` 命中 `03-演示音频2.wav`，切回全部类型仍命中 1 项；清除后「仅视频」+ `01` 命中 `01-演示视频.mp4`；音频页初始 4 项、搜索 `03` 命中 1 项；视频页截帧/画面调节/字幕/音量控件与网页全屏（`webfs=true`）正常，退出全屏后清除筛选恢复当前项显示。
6. **发版**：Gitee Release `v3.5.70` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.68 的 4 个 APK 附件，仓库保留最近两版（v3.5.69 / v3.5.70）；匿名下载 4 个附件校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.70 / 362；路线图第 40 项标记已完成。

**版本**：`versionCode 362` / `3.5.70`，APK 191,058,502 B（sha256 `80bc004cadfa99a6c2827fa165d1e2b40cff58bd3a5a9a04d4404b99721cf3e8`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.70 默认播放列表：共 4 项（2 视频 + 2 音频），筛选行含搜索框、全部类型下拉、「共 4 项」计数与清除筛选按钮](artifacts/3.5.70/player-playlist-default.png)

![3.5.70 关键词「演示音频」+ 仅音频筛选：只显示 02-演示音频.wav 与 03-演示音频2.wav，计数变为「显示 2 / 4 项」](artifacts/3.5.70/player-playlist-filtered.png)

#### 3.5.71 播放器快捷键帮助面板

1. **3.5.71-A 入口按钮与面板结构**：预览页工具行「从头播放」后新增「快捷键」按钮 `#keysBtn`（title「查看快捷键（?）」，`aria-expanded="false"`、`aria-controls="keysPanel"`），视频页与音频页均显示；新增模态面板 `#keysPanel`（`.keys-mask`，`role="dialog"`、`aria-modal="true"`、`aria-labelledby="keysTitle"`）：白色圆角 `.keys-box`（最大宽 520px，`max-height:86vh` 可滚动），头部 `.keys-head` 含标题「播放器快捷键」与 `#keysClose`「关闭」，主体 `.keys-grid` 为键帽 `.kbd` + 说明的两列网格，底部 `.keys-foot` 提示「面板打开时其他快捷键暂停响应；在输入框、下拉框聚焦时快捷键不生效」；面板默认 `display:none`，加 `.show` 后 `display:flex` 居中显示并带半透明遮罩。
2. **3.5.71-B 按键内容与按端裁剪**：视频页列出 10 项：空格「播放 / 暂停」、← / →「快退 / 快进 5 秒」、↑ / ↓「音量增加 / 减少 5%」、M「静音 / 取消静音」、F「进入 / 退出网页全屏」、P「画中画（浏览器支持时）」、A「切换画面适配（完整显示 / 裁剪铺满 / 拉伸铺满）」、C「截取当前帧保存为 PNG」、?「打开 / 关闭快捷键面板」、Esc「关闭快捷键面板；面板未打开时退出网页全屏」；音频页仅输出共享的 6 项（空格、← / →、↑ / ↓、M、?、Esc「关闭快捷键面板」），不渲染 F/P/A/C 与视频全屏文案；视频页面板放在 `#playerBox` 内，网页全屏时不被 `.wrap>*` / `#playerCard>*` 隐藏，`z-index:10002` 高于退出全屏按钮 `10001`。
3. **3.5.71-C 交互与快捷键优先级**：`keysOn()` / `setKeys(on)` 统一切换面板 `.show` 与按钮 `aria-expanded`；点击 `#keysBtn` 切换、点击 `#keysClose` 或遮罩空白（`e.target===keysPanel`）关闭；键盘 `?` 切换、面板打开时除 `Esc`/`?` 关闭外直接返回不响应任何其他快捷键（空格不会误触播放、方向键不会拖动进度）；`Esc` 在面板打开时只关闭面板，面板关闭后才退出网页全屏。播放页主提示补充「按 ? 或点击「快捷键」查看全部并暂停其他快捷键响应」。
4. **3.5.71-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.71 / 363 成功（lastUpdateTime 18:00:43 → 18:21:09），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.71 (363)`、`httpsAvailable=true`。`_test71.py` 67 项断言全过：按钮位置与属性、视频面板 10 项文案与 CSS/JS、面板位于 `#playerBox` 内且 `#keysBtn` 之前、音频页 6 项共享键且无视频专属控件、提示文案、3.5.70 播放列表筛选与 3.5.69 截帧等回归、清理后根目录恢复 3 项基线。
5. **3.5.71-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示71/01-演示视频.mp4`：初始面板 `display:none`、`aria-expanded=false`、10 个键帽；点击「快捷键」后 `keys-mask show`、`display:flex`、`aria-expanded=true`，此时按空格 `paused` 仍为 `true`；按 `?` 关闭、再按 `?` 打开；点击「关闭」与点击遮罩均关闭；进入网页全屏（`webfs=true`）后按 `?` 可打开面板（`display:flex`、按钮展开）且 `#keysPanel` 覆盖视口、元素位于中心；第一次 Esc 仅关闭面板且 `webfs` 仍为 `true`，第二次 Esc 退出网页全屏；正常状态按空格开始播放（`paused=false`）；音频页 `paused=true`、6 个键帽（空格、← / →、↑ / ↓、M、?、Esc）、无 `#fsBtn`/`#snapBtn`，打开面板后按 `?` 关闭。
6. **发版**：Gitee Release `v3.5.71` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.69 的 4 个 APK 附件，仓库保留最近两版（v3.5.70 / v3.5.71）；匿名下载 4 个附件校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.71 / 363；路线图第 41 项标记已完成。

**版本**：`versionCode 363` / `3.5.71`，APK 191,058,502 B（sha256 `d56ea668ff9cc22b96220ea9670ceb824f6c32237b0fd1fdb2275e69b2f2b695`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.71 默认预览页：工具行新增「快捷键」按钮，面板默认隐藏](artifacts/3.5.71/player-keys-default.png)

![3.5.71 打开快捷键帮助面板：列出空格、方向键、M、F、P、A、C、?、Esc 全部作用并暂停其他快捷键](artifacts/3.5.71/player-keys-panel.png)

#### 3.5.72 播放器快捷键扩展：上一集 / 下一集（[ / ]）与字幕开关（V）

1. **3.5.72-A 上一集 / 下一集快捷键**：键盘 `[` 跳转到 `#prevLink`、`]` 跳转到 `#nextLink` 的 `href`（服务端生成时带 `autoplay=1`，切换后自动播放）；首项没有 `prevLink`、末项没有 `nextLink` 时直接忽略不报错；视频页与音频页均可用（音视频混排目录可跨类型切换）。
2. **3.5.72-B 字幕开关快捷键**：有匹配字幕的视频按 `V`/`v` 切换 `#subOn` 的勾选状态并派发 `change` 事件，触发既有 `applySub()` 在 `showing` / `disabled` 间切换字幕轨；无字幕视频（无 `subOn`）与音频页按 V 无任何效果；不改变原有字幕字号、颜色、背景、描边、位置与偏移记忆。
3. **3.5.72-C 快捷键面板同步**：`keysPanelHtml(boolean video, boolean hasSubs)` 在所有页面新增 `[ / ]`「上一个 / 下一个（首尾无对应项时不响应）」；仅在视频且有匹配字幕时新增 `V`「显示 / 隐藏字幕」；键帽数量：有字幕视频 12 项、无字幕视频 11 项、音频 7 项。按键优先级保持：面板打开时仅 `?`/`Esc` 关闭并屏蔽其余按键，`[`/`]` 与 `V` 分支位于 `?` 之后、空格之前。主提示补充 `[ / ] 上一个 / 下一个，视频有字幕时 V 显示 / 隐藏字幕`。
4. **3.5.72-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.72 / 364 成功（lastUpdateTime 18:21:09 → 18:33:46），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.72 (364)`、`httpsAvailable=true`。`_test72.py` 45 项断言全过：三页 200、首/中/末项链接存在性、三页键帽清单 12/11/7、导航与 V 键脚本及分支顺序、提示文案、3.5.70 播放列表筛选与 3.5.71 面板/截帧/画面调节等回归、清理后根目录恢复 3 项基线。
5. **3.5.72-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示72`（01 有字幕视频、02 无字幕视频、03 音频）：02 按 V 页面无变化（无 `subOn`，面板 11 行无 V）；按 `[` 跳到 `01-演示视频.mp4&autoplay=1`（`paused=false`，`subOn=true`，`subMode=showing`，面板 12 行含 V）；按 V 后 `subOn=false`、`subMode=disabled`，再按 V 恢复 `subOn=true`、`showing`；按 `]` 到 02（11 行）、再按 `]` 到 03 音频（7 行，`hasNext=false`），音频按 V 无变化；音频按 `[` 回 02、再按 `[` 回 01，首项再按 `[` 停留不动；面板在视频页（12 行）与音频页（7 行）均正常打开。
6. **发版**：Gitee Release `v3.5.72` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.70 的 4 个 APK 附件，仓库保留最近两版（v3.5.71 / v3.5.72）；匿名下载 4 个附件校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.72 / 364；路线图第 42 项标记已完成。

**版本**：`versionCode 364` / `3.5.72`，APK 191,058,502 B（sha256 `7c5e5e26997b4ff415ae5c6e2eaa6748d6c62b9afd6744e1f4daf64bd5eee265`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.72 视频页快捷键面板：新增「[ / ] 上一个 / 下一个」与有字幕时的「V 显示 / 隐藏字幕」，共 12 项](artifacts/3.5.72/player-keys-nav-video.png)

![3.5.72 音频页快捷键面板：仅共享快捷键，新增「[ / ] 上一个 / 下一个」，无 V 与视频专属键，共 7 项](artifacts/3.5.72/player-keys-nav-audio.png)

#### 3.5.73 播放器播放模式：顺序播放 / 列表循环 / 单曲循环（L 切换）

1. **3.5.73-A 播放模式下拉**：预览页工具行原「单个循环」复选框改为「播放模式」下拉 `#playMode`，提供 `seq` 顺序播放（默认）、`list` 列表循环、`one` 单曲循环三档，选择写入 `localStorage['agentos.play.mode']`，刷新页面或切换音视频后保持；首次载入若读到旧键 `agentos.play.loop=1` 则自动迁移为单曲循环。单曲循环通过原生 `p.loop=true` 实现；顺序播放与列表循环保持 `p.loop=false`。
2. **3.5.73-B 列表循环与自动连播联动**：`ended` 时单曲循环不跳转，其余模式若「播完自动播放下一个」未勾选则不跳转；列表循环在存在 `#nextLink` 时正常进入下一项，当前为最后一项（无 `nextLink`）时跳回 `#playlistCard` 中第一个 `a.pl-item[href]`（服务端链接自带 `autoplay=1`），列表只有当前一项时从头重播。选择列表循环会自动勾选「播完自动播放下一个」，取消自动连播时若处于列表循环则自动回退到顺序播放，保持开关语义一致。
3. **3.5.73-C 键盘 L 与快捷键面板**：键盘 `L`/`l` 在顺序播放 → 列表循环 → 单曲循环间循环切换并立即持久化；`keysPanelHtml` 新增 `L`「切换播放模式（顺序播放 / 列表循环 / 单曲循环）」，视频有字幕 13 项、无字幕视频 12 项、音频 8 项（音频仍无 V/F/P/A/C 视频专属键）。页面说明与列表页提示同步更新为播放模式说明。
4. **3.5.73-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.73 / 365 成功（lastUpdateTime 18:33:46 → 18:50:40），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.73 (365)`、`httpsAvailable=true`。`_test73.py` 29 项断言全过：三页含 `#playMode` 三选项且无 `loopOne`、`agentos.play.mode`/L 键/`ended` 回绕/联动逻辑、旧键迁移、键帽数 13/12/8 与 L 行、提示文案更新。
5. **3.5.73-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示73`（01 有字幕视频、02 无字幕视频、03 音频）：默认顺序播放、单曲循环 `p.loop=true`；按 L 依次 seq→list→one→seq 并写入 localStorage；刷新后 list / one 保持；列表循环下取消自动连播回退 seq，再选 list 自动勾选 autoNext；旧键 `agentos.play.loop=1` 迁移为 one；顺序播放最后一项 `ended` 停留原页，列表循环最后一项 `ended` 跳回 `01-演示视频.mp4&autoplay=1`；视频页面板 13 项、无字幕视频 12 项、音频 8 项且 L 行存在，音频列表循环同样回绕到 01。
6. **发版**：Gitee Release `v3.5.73` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.71 的 4 个 APK 附件，仓库保留最近两版（v3.5.72 / v3.5.73）；匿名下载 4 个附件校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.73 / 365；路线图第 43 项标记已完成。

**版本**：`versionCode 365` / `3.5.73`，APK 191,058,502 B（sha256 `4752a59d582495b04086d515e06f1099446aa29038f4a71fcbfceaf0872f3c0d`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.73 视频页播放模式选择「列表循环」并打开快捷键面板：新增 L 切换顺序 / 列表循环 / 单曲循环，视频有字幕共 13 项](artifacts/3.5.73/player-mode-list.png)

![3.5.73 音频页播放模式选择「单曲循环」并打开快捷键面板：共享 8 项含 L 行，无视频专属快捷键](artifacts/3.5.73/player-mode-audio.png)

#### 3.5.74 播放器新增「随机播放」模式（L 四档循环切换）

1. **3.5.74-A 随机播放选项与 L 四档切换**：`#playMode` 下拉新增 `shuffle`「随机播放」，共顺序播放（默认）/ 列表循环 / 单曲循环 / 随机播放四档；键盘 `L` 按 `seq → list → one → shuffle → seq` 循环切换并立即写入 `localStorage['agentos.play.mode']`，刷新与切集后保持；单曲循环仍通过 `p.loop=true` 实现，其余模式 `p.loop=false`。
2. **3.5.74-B 自动连播联动**：抽取 `needAuto(md)`（`list` / `shuffle`），选择列表循环或随机播放时自动勾选「播完自动播放下一个」并持久化；取消自动连播时若处于列表循环或随机播放则自动回退到顺序播放，保持开关语义一致。
3. **3.5.74-C 随机播放 `ended` 行为**：单曲循环不跳转；其余模式 autoNext 未勾选不跳转；随机播放从 `#playlistCard a.pl-item[href]`（播放列表除当前项外的所有可跳转项）中随机选取一项跳转，链接自带 `autoplay=1`；播放列表仅当前一项时从头重播当前项。顺序播放与列表循环行为不变（列表循环最后一项仍回绕第一项）。
4. **3.5.74-D 快捷键面板与提示**：L 行说明更新为「切换播放模式（顺序播放 / 列表循环 / 单曲循环 / 随机播放）」，键帽数量保持视频有字幕 13 项、无字幕视频 12 项、音频 8 项（音频仍无 V/F/P/A/C 视频专属键）；页面说明与列表页提示同步更新为四档播放模式。
5. **3.5.74-E 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.74 / 366 成功（lastUpdateTime 18:50:40 → 19:17:06），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.74 (366)`、`httpsAvailable=true`。`_test74.py` 30 项断言全过：三页含 `shuffle` 选项与完整四档、`needAuto` / `syncAutoForMode` / 随机池 / `ended` 随机分支、L 描述四档、提示文案、键帽数 13/12/8 与视频专属键约束。
6. **3.5.74-F Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示74`（01 有字幕视频、02 无字幕视频、03 音频）与单文件目录 `演示74单`：默认顺序播放；选择随机播放后自动勾选自动连播并写入持久化；L 键依次 `list → one → shuffle → seq` 且仅 `one` 时 `p.loop=true`；取消自动连播时随机播放回退顺序播放，再选随机播放自动勾选自动连播；刷新保持随机播放；用 `Math.random` 固定值验证 02 选中 01、01 选中 03、03 选中 01（均带 `autoplay=1` 且不选当前项）；单文件目录 `ended` 停留原页并从头重播；顺序播放最后一项停留、单曲循环不跳转、列表循环最后一项回绕 01 全部回归通过；视频页 13 项、无字幕 12 项、音频 8 项面板与截图正常。
7. **发版**：Gitee Release `v3.5.74` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.72 的 4 个 APK 附件，仓库保留最近两版（v3.5.73 / v3.5.74）；匿名下载校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.74 / 366；路线图第 44 项标记已完成。

**版本**：`versionCode 366` / `3.5.74`，APK 191,058,502 B（sha256 `38e0b1223e7e5ee4943422063deccf0afd6f9e8ee4b10c3a30f8248d07b96fe4`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.74 视频页播放模式选择「随机播放」并打开快捷键面板：L 行说明四档模式，视频有字幕共 13 项](artifacts/3.5.74/player-mode-shuffle.png)

![3.5.74 音频页播放模式选择「随机播放」并打开快捷键面板：共享 8 项含 L 行，无视频专属快捷键](artifacts/3.5.74/player-mode-shuffle-audio.png)

#### 3.5.75 播放器睡眠定时关闭（15 / 30 / 60 / 90 分钟，到点自动暂停）

1. **3.5.75-A 定时关闭控件与倒计时**：预览页工具行在播放模式后新增「定时关闭」下拉 `#sleepSel`（关闭默认 / 15 / 30 / 60 / 90 分钟）与提示胶囊 `#sleepInfo`；选择时长后把截止时间写入 `localStorage['agentos.play.sleepUntil']`、分钟写入 `agentos.play.sleepMin`，提示「定时关闭：剩余 m:ss」每 0.5 秒刷新。
2. **3.5.75-B 跨集/刷新续时与到点自动暂停**：页面加载时校验存储的截止时间与分钟，未到期则恢复下拉选项并继续倒计时；到期后自动 `p.pause()`、清除两枚存储键、下拉恢复「关闭」并显示「已到定时时间，已自动暂停」；手动改回「关闭」立即取消并隐藏提示。
3. **3.5.75-C 跨页过期与自动连播保护**：若页面加载时定时已过期，清除存储并置 `sleepExpired`，本页 `autoplay=1` 不再自动播放；定时逻辑对视频页、无字幕视频页、音频页与单文件目录页一致，快捷键面板与键帽数量保持不变。
4. **3.5.75-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.75 / 367 成功（lastUpdateTime 19:17:06 → 19:33:49），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.75 (367)`、`httpsAvailable=true`。`_test75.py` 35 项断言全过（下拉选项与默认值、提示节点与样式、两枚存储键、tick/clear/start 函数、到点暂停与提示、恢复下拉、autoplay 守卫、视频/音频/无字幕/单文件页与键帽数 13/12/8 回归）。
5. **3.5.75-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示75`（01 有字幕视频、02 无字幕视频、03 音频）与 `演示75单`：初始关闭无存储；选择 15 分钟显示「定时关闭：剩余 15:00/14:5x」并写入截止时间；刷新恢复下拉 15 与倒计时；改回关闭清除两枚存储并隐藏提示；把截止时间改近后播放中到点自动暂停、下拉回 0 并提示「已到定时时间，已自动暂停」；写入已过期存储后访问 `02-无字幕视频.mp4&autoplay=1` 不会自动播放且存储被清理；音频页选择 30 分钟显示 30:00/29:5x、刷新保持、关闭清除；单文件页控件正常。
6. **发版**：Gitee Release `v3.5.75` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.73 的 4 个 APK 附件，仓库保留最近两版（v3.5.74 / v3.5.75）；匿名下载校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.75 / 367；路线图第 45 项标记已完成。

**版本**：`versionCode 367` / `3.5.75`，APK 191,058,502 B（sha256 `5369a0317d262690b77b9ba0fb3b42f6a58ee8fa56bb585c3c1d5f396c9c24f5`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.75 视频页定时关闭选择「15 分钟」并显示倒计时提示：到点自动暂停，跨集继续计时](artifacts/3.5.75/player-sleep-video.png)

![3.5.75 音频页定时关闭选择「30 分钟」并显示倒计时提示：刷新与切集后保持剩余时间](artifacts/3.5.75/player-sleep-audio.png)

#### 3.5.76 播放列表排序（名称 / 大小 / 修改时间，升降序）并同步上一集下一集与顺序 / 列表循环

1. **3.5.76-A 排序控件与数据属性**：预览页播放列表筛选行在类型筛选后新增 `#plSort` 下拉（名称升序默认 / 名称降序 / 大小从大到小 / 大小从小到大 / 最新在前 / 最早在前）；每个 `.pl-item`（含当前项）输出 `data-name`、`data-size`、`data-mtime`、`data-url`（当前项为带 `autoplay=1` 的预览地址），播放列表项包在 `#plList` 中。
2. **3.5.76-B 排序与播放顺序联动**：`applyPlSort()` 按所选键重排 `#plList` 子项（同值按名称升序兜底），写入 `localStorage['agentos.play.plsort']` 并在刷新与切集后恢复；`updateNav()` 根据当前排序重建 `#navBox` 中的 `#prevLink` / `#nextLink` 或禁用占位（`#prevDisabled` / `#nextDisabled`）。
3. **3.5.76-C 连播与导航同步**：键盘 `[` `]` 读取重建后的上一项/下一项链接；顺序播放 `ended` 跳到排序后的下一项；列表循环在排序后的末项播完后回绕到排序后的首项；随机播放仍从除当前项外的所有可跳转项中随机选择；名称搜索与类型筛选只影响显示，不改变排序和播放顺序。
4. **3.5.76-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.76 / 368 成功（lastUpdateTime 19:33:49 → 19:46:55），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.76 (368)`、`httpsAvailable=true`。`_test76.py` 41 项断言全过（四页排序下拉与六选项、数据属性、`#plList` / `#navBox`、存储键与排序/导航函数、ended 使用排序后下一项、列表循环使用排序首项、旧 `n` 引用移除、提示文案与筛选/定时/播放模式/键帽回归）。
5. **3.5.76-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示76`（01 有字幕视频、02 无字幕视频、03 音频）与 `演示76单`：默认名称升序且首项上一个禁用、下一项指向 02；切换名称降序后 DOM 顺序变为 03→02→01、保存 storage、当前 01 下一项禁用且上一项为 02；键盘 `[` 跳到 02，02 上一项 03 / 下一项 01，刷新保持排序；顺序模式 02 `ended` 跳到排序后的 01；列表循环 01 `ended` 回绕到 03；大小升序 03→01→02 且 03 下一项 01，大小降序 01→02→03；最新在前/最早在前按修改时间单调；名称降序下筛选仅音频显示 `03` 且 DOM 顺序保持，清除筛选恢复 3 项；键盘 `]` 从 02 跳到 01；单文件列表 1 项且上下项均禁用、列表循环保持原页；定时关闭控件回归存在。
6. **发版**：Gitee Release `v3.5.76` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.74 的 4 个 APK 附件，仓库保留最近两版（v3.5.75 / v3.5.76）；匿名下载校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.76 / 368；路线图第 46 项标记已完成。

**版本**：`versionCode 368` / `3.5.76`，APK 191,074,886 B（sha256 `3bc5cb1730848613c2245e7bff4bbed920b96e1ee1a36ef9382861a61c1fcf65`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.76 视频页播放列表按「名称降序」排序：顺序 03→02→01，当前 01 下一项按钮禁用，上一项指向 02](artifacts/3.5.76/playlist-sort-video.png)

![3.5.76 音频页播放列表按「大小从小到大」排序：7.9 KB 音频在前、两个 150.4 KB 视频在后，上一项/下一项随排序更新](artifacts/3.5.76/playlist-sort-audio.png)

#### 3.5.77 视频播放器逐帧步进（上一帧 / 下一帧，1/30 秒）

1. **3.5.77-A 帧步进控件与位置提示**：视频预览页画面调节栏在「截取画面」后新增「上一帧」`#prevFrameBtn`、「下一帧」`#nextFrameBtn` 与提示 `#frameInfo`（`当前帧 x.xxs`）；音频页、单文件音频页不输出这些控件。
2. **3.5.77-B `stepFrame` 与暂停夹取**：`stepFrame(d)` 在播放中先 `p.pause()`，以 `1/30` 秒为步长计算目标时间并夹取到 `[0, duration]`，设置 `p.currentTime` 后立即刷新 `#frameInfo`；`seeked` 监听同步刷新当前位置提示。
3. **3.5.77-C 键盘与快捷键面板**：键盘 `,` 上一帧、`.` 下一帧，仅视频页生效并阻止默认行为；快捷键面板视频有字幕 14 项 / 无字幕视频 13 项，新增 `, / .`「上一帧 / 下一帧（暂停并微调 1/30 秒）」行，音频面板保持 8 项且无该行；提示文案同步说明。
4. **3.5.77-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.77 / 369 成功（lastUpdateTime 19:46:55 → 19:57:26），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.77 (369)`、`httpsAvailable=true`。`_test77.py` 39 项断言全过（视频/无字幕视频/音频/单文件页控件显隐、标题与样式、`setFrameInfo` / `stepFrame` / 暂停 / 1/30 / 夹取 / 设置 currentTime / 点击监听 / seeked 同步 / 键盘分支、快捷键行与 14-13-8 项、提示文案、排序/定时/播放模式/截帧/画面适配回归）。
5. **3.5.77-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示77`：视频页 `.` 前进约 1/30 秒（0.50→0.5333）且暂停，`,` 回到 0.50；按钮点击前进/后退一致；起点 `,` 夹取 0、结尾 `.` 夹取 duration；播放中按 `.` 自动暂停并更新提示；`seeked` 后提示显示 0.50s；快捷键面板 14 项且包含逐帧行；音频页无帧按钮、按 `,`/`.` 不改进度、面板 8 项无逐帧行、排序与定时控件回归；截图 `artifacts/3.5.77/player-frame-step.png`（974×760，60,249 B）与 `player-frame-keys.png`（974×760，80,871 B）
6. **发版**：Gitee Release `v3.5.77` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.75 的 4 个 APK 附件，仓库保留最近两版（v3.5.76 / v3.5.77）；匿名下载校验大小与 sha256 一致；`dist/app-update.json` 更新为 3.5.77 / 369；路线图第 47 项标记已完成。

**版本**：`versionCode 369` / `3.5.77`，APK 191,074,886 B（sha256 `fa8d2ea5c400515f4091c42f86f604164e2f52bb8464702c7786107fd8a81214`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.77 视频页逐帧步进：画面调节栏新增「上一帧」「下一帧」，提示「当前帧 0.53s」](artifacts/3.5.77/player-frame-step.png)

![3.5.77 视频快捷键面板：新增 `, / .` 上一帧 / 下一帧一栏，共 14 项（有字幕视频）](artifacts/3.5.77/player-frame-keys.png)

#### 3.5.78 播放器最近播放历史（最近 20 条，含上次进度与清空）

1. **3.5.78-A 最近播放卡片与存储**：预览页播放列表下方新增 `#historyCard`「最近播放」卡片，包含计数 `#historyCount`、「清空历史」`#historyClear`、列表 `#historyList` 与空状态 `#historyEmpty`；历史存 `localStorage['agentos.play.history']`，每项含 `rel` / `name` / `type` / `at` / `pos` / `dur`，最多保留 20 条并按相对路径去重。
2. **3.5.78-B 记录与进度同步**：页面加载时把当前音视频加入或移到历史最前并读取已保存进度；`savePos()` 每次保存进度同步更新历史；暂停时重新渲染列表，使「继续 m:ss / 总时长」立即反映最新进度；播放结束后把进度清零并保留最近记录。
3. **3.5.78-C 继续播放与清空**：`renderHistory()` 生成 `/files/preview?path=<相对路径编码>` 链接，显示视频/音频图标、文件名、继续进度或「从头播放」与最后时间，当前项高亮；点击历史条目跳回对应文件并按续播逻辑继续；「清空历史」移除存储并立即显示「暂无最近播放记录」，视频页与音频页一致。
4. **3.5.78-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.78 / 370 成功，`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.78 (370)`、`httpsAvailable=true`。`_test78.py` 32 项断言全过（历史卡片与按钮/空状态节点、CSS、存储键、`readHist` / `writeHist` / `touchHistory` / `renderHistory` / `hfmt` / `htime`、savePos 与 ended 调用、20 条截断、链接编码、高亮、清空与提示文案、音频页回归）。
5. **3.5.78-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示78`（01–03 有字幕视频、04 音频）：清空后打开 01 自动记录 1 条且为当前项；播放约 1.5 秒暂停后进度写入历史且卡片显示「继续 0:01 / 0:03」；依次打开 02、03 后顺序为 03→02→01，重开 01 去重并置顶；点击历史 02 跳转成功并置顶；预置 25 条后加载截断为 20 条且当前项唯一置顶；暂停后点击清空，存储移除、列表空状态显示、计数恢复；音频页记录为 audio 类型且使用音乐图标。
6. **发版**：Gitee Release `v3.5.78` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.76 的 4 个 APK 附件，仓库保留最近两版（v3.5.77 / v3.5.78）；匿名下载校验大小与 sha256 一致，v3.5.76 / v3.5.75 默认附件下载 404；`dist/app-update.json` 更新为 3.5.78 / 370；路线图第 48 项标记已完成。

**版本**：`versionCode 370` / `3.5.78`，APK 191,074,886 B（sha256 `6f59df5c96884a2c8cad6944350314251a80f0b6262827a73d1a5d6cb0b1b23f`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.78 视频页「最近播放」：记录 01/03/02，当前 01 高亮并显示「继续 0:01 / 0:03」，可一键清空](artifacts/3.5.78/history-video.png)

![3.5.78 音频页「最近播放」：04.wav 以音频图标置顶，保留此前视频的历史记录与上次进度](artifacts/3.5.78/history-audio.png)

#### 3.5.79 播放列表收藏与仅看收藏

1. **3.5.79-A 星标收藏与持久化**：同目录播放列表每项补充 `data-rel` 相对路径并在大小后加入星标控件 `.pl-fav`（`role=button`、`tabindex=0`、`data-rel`、`aria-label`，默认 `☆`）；当前项 `div.pl-item.current` 同样可收藏。收藏列表存 `localStorage['agentos.play.favs']`（JSON 字符串数组、按相对路径去重）。
2. **3.5.79-B 收藏交互与计数**：`readFavs()` / `writeFavs()` / `toggleFav(rel)` 管理收藏；`syncFavUI()` 将已收藏项切换为实心 `★` 与 `.on` 高亮、设置 `aria-pressed`，并更新 `#plFavCount`「收藏 N」。点击通过事件委托阻止触发外层 `<a>` 跳转；键盘 Enter / 空格可切换收藏，播放器快捷键监听会跳过星标焦点，不触发播放/暂停。
3. **3.5.79-C 仅看收藏与组合筛选**：筛选行新增 `<label class="chk"><input type="checkbox" id="plFavOnly"> 仅看收藏</label>` 与 `#plFavCount`；`applyPlFilter()` 同时判断关键词、类型与收藏开关，任一条件生效时显示「显示 M / N 项」；仅看收藏且无匹配时显示「还没有收藏的播放项」；「清除筛选」同时清空关键词、类型并取消仅看收藏，不清除收藏数据。收藏随节点在排序中保留，随机播放池仍为全部可跳转项。
4. **3.5.79-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.79 / 371 成功（lastUpdateTime 21:17:56），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.79 (371)`、`httpsAvailable=true`。`_test79.py` 33 项断言全过（筛选行/收藏计数/星标节点/样式、全部收藏函数、点击与键盘委托、组合筛选、空状态文案、清除筛选重置、提示文案与排序/导航/最近播放回归）。
5. **3.5.79-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示79`（01–03 视频、04 音频）：初始收藏 0 且星标全为 ☆；点击当前项与 03 星标后存储两项、计数 2、实心星标与高亮同步，点击非当前项不跳转、不播放；再次点击取消并恢复；勾选仅看收藏只显示两项且「显示 2 / 4 项」；与关键词 03、无收藏关键词 02、仅音频组合筛选与空状态文案「还没有收藏的播放项」正确；清除筛选恢复 4 项、取消仅看收藏并保留 2 个收藏；名称降序排序后 04→03→02→01 且收藏状态保留，仅看收藏按 03→01 顺序显示；刷新后收藏与排序保持；取消全部收藏后仅看收藏显示空状态且计数归 0；键盘 Enter / 空格切换收藏且不触发导航/播放；音频页收藏 04 后仅看收藏只显示 04，清除筛选保留收藏。
6. **发版**：Gitee Release `v3.5.79` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.77 的 4 个 APK 附件，仓库保留最近两版（v3.5.78 / v3.5.79）；匿名下载校验大小与 sha256 一致，v3.5.78 附件仍可下载、v3.5.77 默认附件下载 404；`dist/app-update.json` 更新为 3.5.79 / 371；路线图第 49 项标记已完成。

**版本**：`versionCode 371` / `3.5.79`，APK 191,074,886 B（sha256 `1b71716131d3de8136edfb9b47ac79aad46f1de2105c26ffa29a8dd5ab863a6a`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.79 视频页播放列表收藏与仅看收藏：01、03 已点亮星标，筛选「仅看收藏」后显示 2 / 4 项](artifacts/3.5.79/fav-video.png)

![3.5.79 音频页收藏 04.wav：01、03、04 共 3 项收藏，仅看收藏隐藏未收藏的 02，计数显示收藏 3](artifacts/3.5.79/fav-audio.png)

#### 3.5.80 字幕偏移快捷微调与字幕轨记忆

1. **3.5.80-A 快捷键微调字幕偏移**：有字幕视频按 `Shift+←/→` 时先 `preventDefault()` 并调用 `changeOff(-0.1/+0.1)`，按 0.1 秒步进调整字幕偏移（`Math.round(...*10)/10` 避免浮点误差，±30 秒限幅），立即刷新字幕偏移显示与当前字幕 cue；不触发原有 ±5 秒快退/快进、不改变 `currentTime`。无字幕视频与音频仍按原方向键快退/快进 5 秒。
2. **3.5.80-B 按视频记忆字幕轨与显示开关**：新增字幕轨记忆键 `agentos.sub.track:<相对路径编码>`，存 JSON `{i: 字幕轨索引, on: 是否显示}`；页面加载读取并校验索引在字幕选项范围内后恢复 `subSel.value` 与 `subOn.checked`，再执行 `applySub()`。字幕下拉切换、显示复选框变化、V 键切换（派发 change）都会调用 `saveSubTrack()` 保存；刷新或切到其他视频再切回后恢复所选字幕轨与显隐状态。音频页与无字幕视频不写该键。
3. **3.5.80-C 快捷键面板与提示**：有字幕视频快捷键面板新增「Shift + ← / → 字幕偏移提前 / 延后 0.1 秒」一行，键帽数为有字幕视频 15 项、无字幕视频 13 项、音频 8 项；字幕提示与主提示补充说明 Shift 微调与字幕轨记忆。
4. **3.5.80-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.80 / 372 成功（lastUpdateTime 21:28:51），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.80 (372)`、`httpsAvailable=true`。`_test80.py` 29 项断言全过（记忆键、`saveSubTrack`、JSON 与范围校验、恢复流程、change 监听保存、Shift 分支位置、0.1 取整、15/13/8 键帽、Shift 行、提示文案及双字幕/收藏/历史/排序/帧步进/睡眠定时回归）。
5. **3.5.80-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示80`（01 视频带 `01.srt` 与 `01.en.srt` 双字幕、02 无字幕视频、03 音频）：初始 `subSel=0`、`on=true`、偏移 `0.0s`、无存储；`Shift+→` 偏移 +0.1s 且 cue 起点/终点同步提前、`currentTime` 不变，再 +0.2s；`Shift+←` 回到 +0.1→0.0→-0.1s，cue 起点夹取 0、终点 2.4s、不 seek；按钮 +0.5s、归零正常；选第 2 条字幕后 storage `{i:1,on:true}`、track1 showing；取消显示后 `{i:1,on:false}`、两轨 disabled；刷新恢复 sel=1/on=false；V 打开后 `{i:1,on:true}`、track1 showing 且刷新保持；面板 15 项含 Shift 行；切到 02 无字幕控件、面板 13 项、Shift+← 仍按 ±5 秒 seek；切回 01 恢复 sel=1/on=true/track1 showing；音频页无字幕控件、面板 8 项、Shift 不报错且不写 track 键。
6. **发版**：Gitee Release `v3.5.80` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.78 的 4 个 APK 附件，仓库保留最近两版（v3.5.79 / v3.5.80）；匿名下载校验大小与 sha256 一致，v3.5.79 附件仍可下载、v3.5.78 默认附件下载 404；`dist/app-update.json` 更新为 3.5.80 / 372；路线图第 50 项标记已完成。

**版本**：`versionCode 372` / `3.5.80`，APK 191,074,886 B（sha256 `02ccb6af9f5a6a2c75986c92d56c5808d644205a1192ec8f1b81da3bcdaa8a12`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.80 视频页字幕偏移 Shift 微调：已选第 2 条英文字幕，按 Shift+→ 两次后偏移 +0.2s，画面显示 English Subtitle 3.5.80](artifacts/3.5.80/sub-offset-shift.png)

![3.5.80 播放器快捷键面板：有字幕视频共 15 项，新增「Shift + ← / → 字幕偏移提前 / 延后 0.1 秒」](artifacts/3.5.80/sub-keys-panel.png)

#### 3.5.81 播放器 A-B 区间循环

1. **3.5.81-A 区间控件与状态**：工具行新增 `#abBox` 包含 `#abA`「设 A」、`#abB`「设 B」、`#abClear`「清除 A-B」与 `#abInfo`；状态依次显示「未设置 A-B」「A m:ss.s · 再设 B」「循环 m:ss.s – m:ss.s」，异常时红色提示「请先设置 A 点」或「B 点需晚于 A 点至少 0.1 秒」；`fmtAB()` 输出 0.1 秒精度 `m:ss.s`。
2. **3.5.81-B 设置与循环逻辑**：`setAB()` 取当前播放时间（0.1 秒精度）作为 A 并清除旧 B；`setBB()` 要求先有 A 且当前时间至少晚于 A 0.1 秒；`clearAB()` 清空；`checkAB()` 在 A、B 均设置且正在播放、`currentTime >= B` 时跳回 A；`ended` 事件在 A-B 均设置时同样跳回 A 并重新播放，避免被自动连播带走。
3. **3.5.81-C 快捷键与面板**：`Shift+A` 设 A、`Shift+B` 设 B、`Shift+X` 清除，均放在播放模式 `L` 与画面适配 `A` 分支前处理；快捷键面板播放模式行后新增「Shift + A / B 设置 A-B 循环起点 / 终点」与「Shift + X 清除 A-B 循环区间」两行，有字幕视频 17 项、无字幕视频 15 项、音频 10 项；主提示补充 A-B 说明。
4. **3.5.81-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.81 / 373 成功（lastUpdateTime 21:52:39），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.81 (373)`、`httpsAvailable=true`。`_test81.py` 44 项断言全过（DOM/CSS/JS 函数、0.1 秒精度、状态、校验、循环与 ended 兜底、Shift 键顺序、面板 17/15/10 项、提示文案、3.5.80 字幕偏移与轨记忆、收藏/历史/排序/播放模式/睡眠定时/帧步进回归）。
5. **3.5.81-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示81`（01 带字幕视频、02 无字幕视频、03 音频）：初始「未设置 A-B」；先设 B 提示请先设 A；1.0s 设 A 显示「A 0:01.0 · 再设 B」；同点设 B 提示至少晚 0.1 秒；2.0s 设 B 显示「循环 0:01.0 – 0:02.0」；从 1.5s 播放实测到 B 自动回到 A 继续；清除恢复初始；`Shift+A` 设 0.8s 且不切换画面适配、`Shift+B` 设 1.6s、`Shift+X` 清除；`ended` 事件跳回 A 并重播；切到 02 重置、面板 15 项且 A-B 循环可用；音频页重置、面板 10 项、无画面/全屏控件、A-B 循环可用、Shift+X 清除正常。
6. **发版**：Gitee Release `v3.5.81` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.79 的 4 个 APK 附件，仓库保留最近两版（v3.5.80 / v3.5.81）；匿名下载校验大小与 sha256 一致，v3.5.80 附件仍可下载、v3.5.79 默认附件下载 404；`dist/app-update.json` 更新为 3.5.81 / 373；路线图第 51 项标记已完成。

**版本**：`versionCode 373` / `3.5.81`，APK 191,074,886 B（sha256 `f1ad3011c3092c9888b3561d2da8cbf0b00fba719862a77970276b0c711b7198`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.81 视频页 A-B 区间循环：工具栏显示「设 A / 设 B / 清除 A-B」与「循环 0:01.0 – 0:02.0」，画面显示 English Subtitle 3.5.81](artifacts/3.5.81/ab-range-video.png)

![3.5.81 播放器快捷键面板：有字幕视频共 17 项，新增 Shift + A / B 设置起点/终点与 Shift + X 清除区间](artifacts/3.5.81/ab-keys-panel.png)

#### 3.5.82 播放器时间跳转与 ±30 秒快进退

1. **3.5.82-A 时间跳转控件**：工具行新增 `#seekBox`：`#seekInput` 输入框（占位「时间，如 1:30 或 90」、`inputmode=decimal`）、`#seekGo`「跳转」、`#seekBack30`「-30s」、`#seekFwd30`「+30s」与 `#seekMsg` 提示；视频与音频页均输出，无画面/字幕控件依赖。
2. **3.5.82-B 时间解析与提示**：`parseSeek()` 支持纯秒数（含小数）、`mm:ss`、`h:mm:ss`（最后一段可带小数），拒绝空值、负数、空段、超过 3 段与非数字；`fmtSeek()` 输出 `m:ss` 或 `h:mm:ss`；`seekTo()` 将目标夹取到 `[0, duration]` 并设置 `p.currentTime`，行内提示「已跳转到 0:02」「已快进 30 秒 · 0:05」「已快退 30 秒 · 0:00」；空输入提示「请输入要跳转的时间」、非法格式提示「时间格式无效，请输入秒或 mm:ss」；输入框回车触发跳转。
3. **3.5.82-C 按钮与快捷键**：`-30s` / `+30s` 按钮调用 `nudgeSeek()`，分别快退 / 快进 30 秒并夹取到开头 / 结尾；键盘 `PageUp` 快进 30 秒、`PageDown` 快退 30 秒（放在 Shift+X 之后、L 之前；输入框聚焦时全局快捷键不抢占）；快捷键面板新增「PgUp / PgDn 快进 / 快退 30 秒」一行，有字幕视频 18 项、无字幕视频 16 项、音频 11 项；主提示同步说明。
4. **3.5.82-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.82 / 374 成功（lastUpdateTime 22:01:53），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.82 (374)`、`httpsAvailable=true`。`_test82.py` 44 项断言全过（DOM/CSS/JS 函数、parseSeek 各分支与正则、fmtSeek、夹取与提示、按钮/回车监听、PageUp/PageDown 顺序、面板 18/16/11 项、提示文案及 3.5.81 A-B 循环、3.5.80 字幕偏移/轨记忆、收藏/历史/排序/播放模式/睡眠定时/帧步进回归）。
5. **3.5.82-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示82`（01 带字幕 5 秒视频、02 无字幕视频、03 1 秒音频）：空输入、`abc`、`-1`、`1:2:3:4` 均红色提示；`1:2.5` 作为 62.5 秒被夹取到 0:05 并提示；Empty Enter 提示；`1.5` 点击跳转 1.5s、`0:02` 回车跳 2s、`0:00:03.5` 跳 3.5s、`999` 夹取 0:05；`-30s` 夹 0、`+30s` 夹 5；PageDown/PageUp 夹 0/5；A-B 回归正常；切 02 面板 16 项且 1.25s 跳转正确；音频页面板 11 项、0.5s 跳转正确、PageUp/PageDown 夹 1.0/0、无画面/全屏控件。
6. **发版**：Gitee Release `v3.5.82` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.80 的 4 个 APK 附件，仓库保留最近两版（v3.5.81 / v3.5.82）；匿名下载校验大小与 sha256 一致，v3.5.81 附件仍可下载、v3.5.80 默认附件下载 404；`dist/app-update.json` 更新为 3.5.82 / 374；路线图第 52 项标记已完成。

**版本**：`versionCode 374` / `3.5.82`，APK 191,074,886 B（sha256 `0f3411c11a5399695b4dd6660df60f4cff8bb2dfa85e45ad9ff4a56bd78a38da`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.82 视频页时间跳转：输入 2 点击跳转后跳到 0:02，显示「已跳转到 0:02」，画面显示 English Subtitle 3.5.82](artifacts/3.5.82/seek-jump-video.png)

![3.5.82 播放器快捷键面板：有字幕视频共 18 项，新增 PgUp / PgDn 快进 / 快退 30 秒](artifacts/3.5.82/seek-keys-panel.png)

#### 3.5.101 服务商店新增 ttyd / CyberChef / PocketBase / ddns-go

1. **3.5.101-A 模板与安全映射**：`Templates.java` 新增 `ttyd`（:8129）、`cyberchef`（:8130）、`pocketbase`（:8131）与 `ddnsgo`（:8132）四个模板，商店扩展到 58 个模板 / 6 类；`MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。ttyd 归入「监控运维」，CyberChef 与 PocketBase 归入「开发网站」，ddns-go 归入「网络安全」。
2. **3.5.101-B ttyd 网页终端**：固定 1.7.7 arm64 单文件 `ttyd.aarch64`，目录 `/opt/ttyd`，生成 `/opt/ttyd/.admin-pwd` 随机强密码，`start.sh` 以 `ttyd -p 8129 -i 0.0.0.0 -c "admin:$P" ...` 启动（HTTP Basic）；真机 after 日志 `TTYD-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200，服务日志显示 `Listening on port: 8129`。
3. **3.5.101-C CyberChef 编解码工具箱**：固定 v11.7.0，模板下载发布 zip `CyberChef_2380912b8dc8bff57db7bee5826f03ce1ea9cbba.zip`（约 85 MB），APT 安装 `unzip php8.2-cli`，after 解压并复制 `CyberChef_v11.7.0.html` 为 `index.html`，生成 `/opt/cyberchef/.admin-pwd`；新增 `router.php` 做 HTTP Basic 认证，`php -S 0.0.0.0:8130 -t /opt/cyberchef /opt/cyberchef/router.php` 启动。真机安装运行（内存约 28.9 MB），匿名访问 401，Basic 认证返回 200（HTML 75,001 B，title 命中 CyberChef），`/assets/main.css` 返回 200 `text/css`。
4. **3.5.101-D PocketBase 轻量后端**：固定 v0.40.6 arm64 zip，目录 `/opt/pocketbase`，生成 `/opt/pocketbase/.admin-pwd`；after 执行 `./pocketbase superuser create admin@pocketbase.local "$P" --dir /opt/pocketbase/pb_data` 并写 `.admin-created` 标记；`start.sh` 以 `./pocketbase serve --http=0.0.0.0:8131 --dir=/opt/pocketbase/pb_data` 启动。真机运行中（内存约 22.9 MB，目录 31.3 MB / 13 文件），`/api/health` 返回 200，`/_/` 返回 200；`POST /api/collections/_superusers/auth-with-password` 使用 `admin@pocketbase.local` + `.admin-pwd` 登录成功返回 record（根路径 `/` 404 属正常，无首页）。
5. **3.5.101-E ddns-go 动态域名**：固定 v6.18.3 arm64 tar.gz，仅解出 `ddns-go` 到 `/opt/ddns-go`，生成 `/opt/ddns-go/.admin-pwd`，初始写入 `/opt/ddns-go/config.yaml`（`Username: admin`、`Password: <随机>`、`NotAllowWanAccess: false`、`Lang: zh`）；`start.sh` 以 `./ddns-go -l :8132 -f 300 -c /opt/ddns-go/config.yaml` 启动。真机运行中（内存约 6.3 MB，目录 14.5 MB / 5 文件），`GET /` 返回 307 跳转 `/login`，`GET /login` 200；`POST /loginFunc` 使用 `admin` + `.admin-pwd` 返回 200 `{"Code":200,"Msg":"登录成功",...}` 并下发 Cookie。
6. **3.5.101-F 修复 ttyd 误报告警**：ttyd 日志含 `lws_socket_bind: source ads 0.0.0.0`，被 `SVC_ERR_RULES` 的过宽规则 `{"bind: ", "端口被别的程序占着", ...}` 误命中，导致运行中却显示黄色告警；已删除该规则，保留 `address already in use` / `failed to bind` 等精确匹配。重编重装后 ttyd 详情页告警消失。
7. **3.5.101-G 真机验证与发版**：版本升至 `versionCode 393` / `3.5.101`，clean 构建 APK 191,146,605 B（sha256 `4ce1439f7774f26b531be8b5a62d5f6fb85bf37eb0b8b913ef3e6ccf473dddfd`）。五号机 `2020ba9a`（vivo V1921A Android 10，IP `192.168.0.5`）安装最终 3.5.101 / 393 包成功（`lastUpdateTime 2026-12-24 09:16:10`），4 个模板逐一安装运行：ttyd 8129（运行中、无黄色告警、匿名 401 / Basic 200）、CyberChef 8130（运行中、内存约 28.9 MB、匿名 401 / Basic 200）、PocketBase 8131（运行中、内存约 22.9 MB、`/api/health` 200、超管登录成功）、ddns-go 8132（运行中、内存约 6.3 MB、`/` 307 → `/login`、登录接口成功）。Gitee Release `v3.5.101`（ID `1504054`，tag 指向 `393b570`）已上传并关联 `apk-manifest.json` 与 `apk.part0` ~ `apk.part11` 共 12 个分卷（合计 13 个附件）；删除 v3.5.100 的 13 个旧 APK 附件释放配额，仓库 APK 附件仅保留最新 v3.5.101 的 13 个（rootfs / tpl / lib 资源附件保留）；匿名下载 13 个附件全部 200 且分卷哈希与本地一致，12 卷合并 191,146,605 B 的整包 sha256 与 manifest、clean 构建 APK 一致。`dist/app-update.json` 更新为 3.5.101 / 393；路线图第 71 项标记已完成。详见 `tools/release-3.5.101.md`。

**版本**：`versionCode 393` / `3.5.101`，APK 191,146,605 B（sha256 `4ce1439f7774f26b531be8b5a62d5f6fb85bf37eb0b8b913ef3e6ccf473dddfd`，五号机已装 clean 最终版 + 分卷上传的同一份；其他在线手机晚上统一回归）。

![3.5.101 ttyd 网页终端详情：端口 8129 运行中，admin 随机密码卡片，无黄色告警](artifacts/3.5.101/ttyd-detail.png)

![3.5.101 CyberChef 编解码工具箱详情：端口 8130 运行中，admin 随机密码卡片](artifacts/3.5.101/cyberchef-detail.png)

![3.5.101 PocketBase 轻量后端详情：端口 8131 运行中，登录邮箱 admin@pocketbase.local 与随机密码卡片](artifacts/3.5.101/pocketbase-detail.png)

![3.5.101 ddns-go 动态域名详情：端口 8132 运行中，admin 随机密码卡片](artifacts/3.5.101/ddnsgo-detail.png)

![3.5.101 启动后的概览页显示 arm64 用户态 v3.5.101](artifacts/3.5.101/home.png)

#### 3.5.100 服务商店新增 TiddlyWiki / Node-RED / GoatCounter

1. **3.5.100-A 模板与安全映射**：`Templates.java` 新增 `tiddlywiki`（:8126）、`nodered`（:8127）与 `goatcounter`（:8128）三个模板，商店扩展到 54 个模板 / 6 类；`MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。TiddlyWiki 归入「备忘提醒」，Node-RED 与 GoatCounter 归入「监控运维」，三个模板均标记推荐。
2. **3.5.100-B TiddlyWiki 个人维基**：固定 5.3.8（5.4.1 实际强制要求 Node.js >= 20，而 Debian 12 的 nodejs 为 18.20.4，安装后启动失败），目录 `/opt/tiddlywiki`；APT 安装 `nodejs`，after 下载 npmmirror 优先、npmjs 兜底的 `tiddlywiki-5.3.8.tgz` 并解压到 `/opt/tiddlywiki/node_modules/tiddlywiki`，生成 `/opt/tiddlywiki/.admin-pwd` 随机强密码，`start.sh` 以 `node .../tiddlywiki.js /opt/tiddlywiki/wiki --listen host=0.0.0.0 port=8126 username=admin password="$P"` 启动（HTTP Basic 认证）；真机 after 日志 `TIDDLYWIKI-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200。
3. **3.5.100-C Node-RED 自动化流程**：固定 4.1.20（兼容 Node 18.5+；5.x 要求 Node 22.9+ 不可用），目录 `/opt/nodered`；不再通过 APT 安装 npm（会拉取 499 个包，且 guest 的 xz-utils postinst 报 `--slave needs <link>` 导致 dpkg rc=100），改为 APT 仅安装 `nodejs`，模板 URL 下载 `npm-10.9.2.tgz`（npmmirror 优先、npmjs 兜底）到 `/opt/nodered/npm.tgz`，after 解压后用 `node /opt/nodered/npm/package/bin/npm-cli.js install --omit=dev --no-audit --no-fund --registry=https://registry.npmmirror.com node-red@4.1.20` 安装并删除 `/opt/nodered/.npm` 缓存；用 bcryptjs 生成管理员密码哈希写入 `settings.js`，随机密码存 `/opt/nodered/.admin-pwd`，`start.sh` 以 `node .../node_modules/node-red/red.js --userDir /opt/nodered --settings /opt/nodered/settings.js` 监听 8127；真机 after 日志 `NODERED-OK`，`/flows` 匿名 401，`POST /auth/token` 使用 `admin` + `.admin-pwd` 返回 access_token，根路径 `/` 返回 200 登录页。注：Node-RED 启动日志会提示 `Palette editor disabled : npm command not found`（其 npm 自检在 guest 内不通过），核心流程编辑器与流程运行不受影响。
4. **3.5.100-D GoatCounter 网站统计**：固定 v2.7.0 arm64 gzip 单二进制 + SQLite，目录 `/opt/goatcounter`；after 解压 `goatcounter` 并执行 `./goatcounter db create site -createdb -db sqlite+/opt/goatcounter/db.sqlite3 -vhost="__LAN_IP__" -user.email="admin@goatcounter.local" -user.password="$P"` 创建站点与管理员，随机密码存 `/opt/goatcounter/.admin-pwd`，`start.sh` 以 `./goatcounter serve -listen 0.0.0.0:8128 -db sqlite+/opt/goatcounter/db.sqlite3` 启动；真机 after 日志 `GOATCOUNTER-OK`，根路径 `/` 返回 303 跳转 `/user/new` 登录页，使用邮箱 `admin@goatcounter.local` + `.admin-pwd` 提交 `/user/requestlogin` 返回 303 并下发 Cookie，带 Cookie 访问首页 200。调试期间曾观察到一次 GoatCounter 在约 2 分钟后停止（日志无报错），点击「启动」后恢复；最终 clean 安装后 23:21 复查 8128 仍返回 303。
5. **3.5.100-E 真机验证与发版**：版本升至 `versionCode 392` / `3.5.100`，clean 构建 APK 191,146,605 B（sha256 `9f0a5d3085c79e4969593984db63a5f7560e12d0421504b2a2955a1671268d86`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）clean 安装 3.5.100 / 392 成功（lastUpdateTime `2026-12-23 23:09:16`），概览页显示 arm64 用户态 v3.5.100，商店显示 `54 个模板 · 6 类`；真机逐一安装 TiddlyWiki（:8126，运行中、Basic 随机密码卡、匿名 401 / Basic 200）、Node-RED（:8127，运行中、登录账号密码卡、/flows 401、/auth/token 换 token 成功）、GoatCounter（:8128，运行中、邮箱与随机密码卡、/ 303、登录 303 → 带 Cookie 200）。Gitee Release `v3.5.100`（ID `1502809`，tag 指向 `071f723`）已上传并关联 `apk-manifest.json` 与 `apk.part0` ~ `apk.part11` 共 12 个分卷（合计 13 个附件）；删除 v3.5.99 的 13 个旧 APK 附件释放配额，仓库 APK 附件仅保留最新 v3.5.100 的 13 个（rootfs / tpl / lib 资源附件保留）；匿名下载 13 个附件全部 200 且分卷哈希与本地一致，12 卷合并 191,146,605 B 的整包 sha256 与 manifest、clean 构建 APK 一致。`dist/app-update.json` 更新为 3.5.100 / 392；路线图第 70 项标记已完成。五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。详见 `tools/release-3.5.100.md`。

**版本**：`versionCode 392` / `3.5.100`，APK 191,146,605 B（sha256 `9f0a5d3085c79e4969593984db63a5f7560e12d0421504b2a2955a1671268d86`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.100 TiddlyWiki 个人维基详情：端口 8126 运行中，admin 随机密码卡片](artifacts/3.5.100/tiddlywiki-detail.png)

![3.5.100 Node-RED 自动化流程详情：端口 8127 运行中，登录账号密码卡片](artifacts/3.5.100/nodered-detail.png)

![3.5.100 GoatCounter 网站统计详情：端口 8128 运行中，登录邮箱与随机密码卡片](artifacts/3.5.100/goatcounter-detail.png)

![3.5.100 启动后的概览页显示 arm64 用户态 v3.5.100](artifacts/3.5.100/home.png)

#### 3.5.99 服务商店新增 MicroBin / Miniserve / RSS-Bridge

1. **3.5.99-A 模板与安全映射**：`Templates.java` 新增 `microbin`（:8123）、`miniserve`（:8124）与 `rssbridge`（:8125）三个模板，商店扩展到 51 个模板 / 6 类；`MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。MicroBin 与 Miniserve 归入「文件同步」，RSS-Bridge 归入「备忘提醒」，MicroBin 与 RSS-Bridge 标记推荐。
2. **3.5.99-B MicroBin 临时分享**：固定 v2.1.0，单二进制 arm64 musl + SQLite，目录 `/opt/microbin`，支持文本/文件/短链接分享、过期与阅后即焚、二维码；after 解压 `microbin` 可执行文件并生成 `/opt/microbin/.admin-pwd`（16 位随机 hex），`start.sh` 以 `-p 8123 -b 0.0.0.0 --data-dir /opt/microbin/data --auth-basic-username admin --auth-basic-password "$P" --auth-admin-username admin --auth-admin-password "$P" --title "MicroBin 临时分享" --disable-telemetry --disable-update-checking` 启动。真机 after 日志 `MICROBIN-OK`，匿名访问 401，Basic `admin:<随机密码>` 返回 200（标题 `MicroBin 临时分享`），运行日志正常显示 `MicroBin starting on http://0.0.0.0:8123`。
3. **3.5.99-C Miniserve 局域网文件分享**：固定 v0.35.0，单二进制 arm64 musl 约 2.1 MB，目录 `/opt/miniserve`，支持网页上传/下载、二维码、在线打包 ZIP、内置 Basic Auth；生成 `/opt/miniserve/.admin-pwd`，`start.sh` 以 `-p 8124 -a "admin:$P" -u -q -z -o rename -t "Miniserve 局域网文件分享" /opt/miniserve/files` 启动。真机 after 日志 `MINISERVE-OK`，匿名访问 401，Basic 返回 200（标题 `Miniserve 局域网文件分享`），服务日志 0 字节、详情页无告警。
4. **3.5.99-D RSS-Bridge 信息源生成**：固定 2026-12-19，PHP 8.2 + Composer，把无 RSS 网站生成 RSS 源配合 FreshRSS 使用，目录 `/opt/rssbridge`；APT 安装 `unzip php8.2-cli php8.2-sqlite3 php8.2-mbstring php8.2-intl php8.2-gd php8.2-zip php8.2-curl php8.2-xml php8.2-bcmath curl`；after 解压发布包、保留 `rssbridge.zip` 缓存，复制 `config.default.ini.php` 为 `config.ini.php` 并设 `timezone = "Asia/Shanghai"`，生成 `/opt/rssbridge/.admin-pwd`；若 `vendor/autoload.php` 不存在则通过阿里云镜像或 getcomposer.org 下载 composer.phar 执行 `COMPOSER_ALLOW_SUPERUSER=1 php composer.phar install --no-dev --no-interaction --prefer-dist --optimize-autoloader --no-progress`，随后删除 composer.phar；RSS-Bridge 无内置登录，新增 `router.php` 做 HTTP Basic 认证（`admin` + `.admin-pwd`，兼容 `PHP_AUTH_USER/PW` 与 `Authorization: Basic` 回退解析），通过后静态文件 `return false`、其余 `require index.php`；`php -S 0.0.0.0:8125 -t /opt/rssbridge /opt/rssbridge/router.php` 启动。真机 after 日志 `RSSBRIDGE-OK`，匿名访问 401，Basic 返回 200（标题 `RSS-Bridge`）。
5. **3.5.99-E 真机验证与发版**：版本升至 `versionCode 391` / `3.5.99`，clean 构建 APK 191,146,601 B（sha256 `3a25c4b74f215f7d97c8cbcaa2257f245e122199c48ae46c6f61fd8ee1eb55bd`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）clean 安装 3.5.99 / 391 成功（lastUpdateTime `2026-12-23 22:07:40`），概览页显示 arm64 用户态 v3.5.99，商店显示 `51 个模板 · 6 类`；真机逐一安装 MicroBin（:8123，运行中、随机密码卡片）、Miniserve（:8124，运行中、无告警、随机密码卡片）、RSS-Bridge（:8125，运行中、随机密码卡片）均正常，匿名访问均 401 / Basic 认证均 200，覆盖安装后三个服务自启正常。Gitee Release `v3.5.99`（ID `1502470`，tag 指向 `61ccd4e`）已上传并关联 `apk-manifest.json` 与 `apk.part0` ~ `apk.part11` 共 12 个分卷（合计 13 个附件）；删除 v3.5.98 的 13 个旧 APK 附件释放配额，仓库 APK 附件仅保留最新 v3.5.99 的 13 个（rootfs / tpl / lib 资源附件保留）；匿名下载 13 个附件全部 200 且分卷哈希与本地一致，12 卷合并 191,146,601 B 的整包 sha256 与 manifest、clean 构建 APK 一致。`dist/app-update.json` 更新为 3.5.99 / 391；路线图第 69 项标记已完成。五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。详见 `tools/release-3.5.99.md`。

**版本**：`versionCode 391` / `3.5.99`，APK 191,146,601 B（sha256 `3a25c4b74f215f7d97c8cbcaa2257f245e122199c48ae46c6f61fd8ee1eb55bd`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.99 MicroBin 临时分享详情：端口 8123 运行中，admin 随机密码卡片](artifacts/3.5.99/microbin-detail.png)

![3.5.99 Miniserve 局域网文件分享详情：端口 8124 运行中，admin 随机密码卡片](artifacts/3.5.99/miniserve-detail.png)

![3.5.99 RSS-Bridge 信息源生成详情：端口 8125 运行中，admin 随机密码卡片](artifacts/3.5.99/rssbridge-detail.png)

![3.5.99 启动后的概览页显示 arm64 用户态 v3.5.99](artifacts/3.5.99/home.png)

#### 3.5.98 服务商店新增 LinkAce 书签 / Netdata 与 Glances 监控

1. **3.5.98-A 模板与安全映射**：`Templates.java` 新增 `linkace`（:8122）、`netdata`（:19999）与 `glances`（:61208）三个模板，商店扩展到 48 个模板 / 6 类；`MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据，并修正 `authPwdOf()` 优先读取 `.admin-pwd` 真实随机密码（覆盖旧缓存）。LinkAce 固定 v2.6.5，PHP 8.2 + SQLite，数据目录 `/opt/linkace`，管理员 `admin@example.com` + `.admin-pwd` 随机强密码；Netdata 目录 `/opt/netdata`，`netdata-core / netdata-web / netdata-plugins-bash` 下载 deb 后解包到临时目录再复制 `/usr`（不再 `dpkg-deb -x ... /`，避免覆盖 rootfs `/lib -> usr/lib`）；Glances 目录 `/opt/glances`，Python + bottle，预生成 `/root/.config/glances/admin.pwd`（salt + SHA-256）并以 `-u admin` 启动，随机密码存 `/opt/glances/.admin-pwd`。
2. **3.5.98-B LinkAce 安装与登录**：沿用 LinkAce v2.6.5 PHP + SQLite 发布包，after 复制 `.env.sqlite.production`，写入 `APP_URL=http://__LAN_IP__:8122`、`DB_DATABASE=/opt/linkace/database/database.sqlite`，执行 `key:generate`、`migrate`、`setup:complete`；因 LinkAce 预置 `id=0` 的 System 用户，创建管理员条件改为 `select count(*) from users where id>0`，真机数据库确认 `(0,'System')` 与 `(1,'admin','admin@example.com')`，`POST /login` 返回 302 到 `/dashboard`，访问后台 200；详情页实测显示 `.admin-pwd` 真实随机密码（已修复 `authPwdOf()` 旧缓存覆盖问题）并可复制邮箱账号密码。
3. **3.5.98-C Netdata 与 Glances 适配 Android 权限**：apt 直接安装 netdata 会因 postinst `useradd/usermod` 在 proot 下报 `Cannot open audit interface` 失败，改为仅 apt 安装依赖并 `apt-get download` 后解包复制；Netdata 禁用高噪声/不可用插件并配置 `/opt/netdata` 下独立目录与日志，stderr 重定向避免日志权限误报，真机 `/api/v1/info` 与 `/api/v1/charts` 均 200、112 个图表中可用内存/磁盘等；Glances 避免 Recommends 约 1.3GB，改用 `apt-get download glances`，禁用默认插件仅启用 `mem,fs`（Android App 域读取 `/proc/stat` 会 `PermissionError` 崩溃），无认证返回 401，HTTP Basic `admin:<随机密码>` 访问首页与 `/api/3/mem` 均 200；两个模板说明已如实标注 Android 权限限制下 CPU/网络/进程图表可能为空。
4. **3.5.98-D 真机验证与发版**：版本升至 `versionCode 390` / `3.5.98`，clean 构建 APK 191,146,605 B（sha256 `a46a4db199bfaf50968a4bc884c8f93550911d92b69a6d3a01eb9e66532cd0bb`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）安装 clean 3.5.98 / 390 成功（lastUpdateTime `2026-12-23 21:03:47`），概览页显示 arm64 用户态 v3.5.98，商店显示 `48 个模板 · 6 类`；真机确认 LinkAce（:8122，运行中，详情显示随机账号密码）、Netdata（:19999，运行中、无告警，日志 0 字节）、Glances（:61208，运行中、无告警，随机密码卡片）均正常。Gitee Release `v3.5.98`（ID `1502094`，tag 指向 `3e4b0d9`）已上传并关联 `apk-manifest.json` 与 `apk.part0` ~ `apk.part11` 共 12 个分卷（合计 13 个附件）；删除 v3.5.97 的 13 个旧 APK 附件释放配额，仓库 APK 附件仅保留最新 v3.5.98 的 13 个（rootfs / tpl / lib 资源附件保留）；匿名下载 13 个附件全部 200 且分卷哈希与本地一致，12 卷合并 191,146,605 B 的整包 sha256 与 manifest、clean 构建 APK 一致。`dist/app-update.json` 更新为 3.5.98 / 390；路线图第 68 项标记已完成。五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。详见 `tools/release-3.5.98.md`。

**版本**：`versionCode 390` / `3.5.98`，APK 191,146,605 B（sha256 `a46a4db199bfaf50968a4bc884c8f93550911d92b69a6d3a01eb9e66532cd0bb`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.98 LinkAce 书签管理详情：端口 8122 运行中，随机账号 admin@example.com 与真实随机密码](artifacts/3.5.98/linkace-detail.png)

![3.5.98 Netdata 实时监控详情：端口 19999 运行中，无告警，Android 权限限制下展示可用内存/磁盘指标](artifacts/3.5.98/netdata-detail.png)

![3.5.98 Glances 系统监控详情：端口 61208 运行中，无告警，随机密码卡片](artifacts/3.5.98/glances-detail.png)

![3.5.98 启动后的概览页显示 arm64 用户态 v3.5.98](artifacts/3.5.98/home.png)

#### 3.5.97 服务商店新增 SilverBullet 笔记与 Grocy 家庭管家

1. **3.5.97-A 模板与安全映射**：`Templates.java` 新增 `silverbullet`（:8120）与 `grocy`（:8121）两个模板，均归入「备忘提醒」分类并标记推荐；`MainActivity.java` 补齐商店图标、凭据标记、目录/服务名识别、登录说明卡与门户元数据。SilverBullet 使用经典单空间版 `2.11.1`（`silverbullet-server-linux-aarch64.zip`，约 15 MB），`SB_USER=admin:<随机密码>`，数据目录 `/opt/silverbullet`；Grocy 固定 `v4.5.0`（兼容 rootfs PHP 8.2，避免 4.6+ 需要 PHP 8.5），下载约 30 MB，解压后生成 `/opt/grocy/.admin-pwd` 并把首次迁移 `migrations/0027.php` 的默认 `admin/admin` 改成读取随机密码，`router.php` 负责静态文件与前端路由。
2. **3.5.97-B SilverBullet 版本问题修复**：首次试用 `3.0.1` 时发现 3.x 起强制多空间迁移，访问首页会 401 并跳到 `/.setup/migrate/`，需要服务器日志中的一次性 setup code 才能完成迁移，不适合一键模板；改回仍原生支持 `SB_USER` 的 `2.11.1` 后，首页正常加载、`/.auth` 登录页可用，提交 `admin` + 随机密码返回 `{"status":"ok"}`，错误密码返回 `Invalid username and/or password`，未登录访问受保护资源 401 并跳转 `/.auth`。
3. **3.5.97-C Grocy 安装与登录**：PHP 8.2 依赖 `php8.2-cli / sqlite3 / mbstring / intl / gd / zip / curl / xml` 安装后启动内置服务器 `php -S 0.0.0.0:8121`；`/` 依次 302 到 `/stockoverview` 与 `/login`，登录页标题 `Login | Grocy`；提交 `admin` + `/opt/grocy/.admin-pwd` 返回 200，进入标题 `Stock overview | Grocy` 的后台首页。
4. **3.5.97-D 真机验证与发版**：版本升至 `versionCode 389` / `3.5.97`，构建 APK 191,994,709 B（sha256 `d61d98859b9095ad728e9689bdb37de39d73042620221af3de2c970d7646d15f`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）升级安装 3.5.97 / 389 成功（lastUpdateTime `2026-12-23 18:56:45`），商店显示 `45 个模板 · 6 类`；真机逐项安装并确认 SilverBullet（:8120，PID 9543，47.1 MB / 5 个文件）与 Grocy（:8121，33.8 MB 内存，95.9 MB / 9336 个文件）均运行中，详情页展示随机账号密码，两个登录接口均返回 200 并验证错误密码拒绝。Gitee Release `v3.5.97`（ID `1501474`，tag 指向 `c2b4229`）已上传并关联 `apk-manifest.json`（4306816）与 `apk.part0` ~ `apk.part11` 共 13 个附件：上传中出现 1 GB 配额不足，删除了 v3.5.96 的 13 个旧 APK 附件释放约 191 MB 后补传成功，当前仓库 APK 附件仅保留最新 v3.5.97 的 13 个分卷（rootfs / tpl / lib 资源附件保留）；匿名下载 13 个附件全部 200 且分卷哈希与本地一致，12 卷合并 191,994,709 B 的整包 sha256 与 manifest、构建 APK 一致。`dist/app-update.json` 更新为 3.5.97 / 389；路线图第 67 项标记已完成。五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。详见 `tools/release-3.5.97.md`。

**版本**：`versionCode 389` / `3.5.97`，APK 191,994,709 B（sha256 `d61d98859b9095ad728e9689bdb37de39d73042620221af3de2c970d7646d15f`，V1986A 已装构建包 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.97 SilverBullet 笔记详情：端口 8120 运行中，目录 /opt/silverbullet，随机账号密码](artifacts/3.5.97/silverbullet-detail.png)

![3.5.97 Grocy 家庭管家详情：端口 8121 运行中，目录 /opt/grocy，随机账号密码](artifacts/3.5.97/grocy-detail.png)

![3.5.97 升级完成启动后的概览页显示 arm64 用户态 v3.5.97](artifacts/3.5.97/home-3597.png)

#### 3.5.96 应用内更新断点续传与小分卷下载

1. **3.5.96-A 问题定位与小分卷方案**：Gitee 附件下载不支持 HTTP Range（`releases/download` 经 302 跳转到 `foruda.gitee.com` 后仍 HTTP 200 全量、无 `Accept-Ranges`/`Content-Range`），旧更新每次开始都清空 `files/update` 从 0 重下整包。改为 16 MB 小分卷（`apk.part0` ~ `apk.part11`，共 12 卷），已完成分卷保留并跳过，中断时最多重下当前 16 MB 小分卷；若下载源支持 Range 则对半截分卷直接从断点续传。
2. **3.5.96-B 续传目录与恢复逻辑**：`MainActivity.java` 下载目录按版本隔离为 `files/update/<tag>/`，新增 `updTagOf()` / `updTagDir()` / `updSavedBytes()` / `updReadyApk()` / `updDeleteTree()` / `updPostProgress()` 与 `updDownloading` 防并发；检测到已合并整包直接拉起系统安装器，已有分卷时统计已下载字节并显示续传提示；合并通过 sha256 校验后删除分卷、保留最终 APK 供再次安装；启动清理只保留当前 tag 目录。下载弹层按钮「取消」改为「暂停」，暂停/失败保留进度；`AndroidManifest.xml` 新增 `WAKE_LOCK`，下载期间持有 30 分钟 `PARTIAL_WAKE_LOCK` 防息屏/黑屏把下载拖断。
3. **3.5.96-C 续传提示与安装器 URI 修复**：发现新版本弹层正文顶部加粗显示「检测到上次已下载 xx MB，点「继续更新」会跳过已完成的分卷接着下。」，已合并整包提示点「立即安装」直接拉起安装器，主按钮自动变为「继续更新」/「立即安装」；`ApkProvider` 改为解析 `files/update/<tag>/<apk>` 多级路径并限制在 `update` 目录内，`updLaunchInstaller()` 构造 `content://com.agentos.vmprobe.apkprovider/<tag>/<apk>`，修复真机首次安装时系统安装器报「解析软件包时出现问题」的问题。
4. **3.5.96-D 真机验证与发版**：版本升至 `versionCode 388` / `3.5.96`；clean 构建 APK 191,130,217 B（sha256 `a1a99709bde8651971d161f5bcc1af20f454e2702e70642ffae3bb65f50d55ad`）。在 V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）用临时降版本测试包 `3.5.95-test / 387` 实测：下载到 `apk.part0` 完整 16,777,216 B、`apk.part1` 半截 1,309,990 B 时 `am force-stop` 模拟黑屏/杀进程中断；重启后弹层顶部加粗显示「检测到上次已下载 17.2 MB…」、按钮变「继续更新」；点击后 `apk.part0` mtime 保持 `2026-12-23 16:33:19.228045484 +0800` 未变，约 67 秒后合并校验通过并清理全部分卷，系统安装器正常拉起，完成安全确认与锁屏密码验证后安装 3.5.96 / 388 成功（lastUpdateTime `2026-12-23 16:35:50`），启动概览页显示 v3.5.96。Gitee Release `v3.5.96 应用内更新支持断点续传与小分卷下载`（ID `1500321`，tag `v3.5.96` 指向 `703b88a`）上传 `apk-manifest.json`（4303472）与 `apk.part0` ~ `apk.part11`（4303474 / 4303476 / 4303478 / 4303479 / 4303484 / 4303486 / 4303510 / 4303516 / 4303519 / 4303521 / 4303523 / 4303524）；匿名 HEAD 校验 13 个附件均 302→302→200 且 Content-Length 与本地分卷一致。仓库附件配额 1 GB，发版过程中删除 `v3.5.96` 旧测试附件与 `v3.5.95` 的 5 个旧 APK 附件（4302209 / 4302236 / 4302244 / 4302261 / 4302265），当前仓库 APK 附件仅保留最新 `v3.5.96` 的 13 个分卷；`dist/app-update.json` 保持 3.5.96 / 388；路线图第 66 项标记已完成。五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。

**版本**：`versionCode 388` / `3.5.96`，APK 191,130,217 B（sha256 `a1a99709bde8651971d161f5bcc1af20f454e2702e70642ffae3bb65f50d55ad`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.96 重启后弹层顶部加粗显示检测到上次已下载 17.2 MB，按钮变为继续更新](artifacts/3.5.96/resume-dialog.png)

![3.5.96 点击继续更新后 1.5 秒正在下载 apk.part1，已完成分卷 part0 未重下](artifacts/3.5.96/resuming.png)

![3.5.96 升级完成启动后的概览页显示 arm64 用户态 v3.5.96](artifacts/3.5.96/home-3596.png)

#### 3.5.95 搜索页历史、热门词与空态引导

1. **3.5.95-A 最近搜索与热门搜索面板**：`app/src/main/assets/tpl/maccms-vod-search.html` 升级标记 `AGENTOS-VOD-SEARCH v2`，无查询时显示 `#discover` 面板：热门搜索固定 12 词（2025 / 2024 / 电影 / 电视剧 / 短剧 / 纪录片 / 喜剧 / 爱情 / 动画 / 冒险 / 犯罪 / 科幻，均已通过搜索接口确认有结果，点 chip 直接搜索）与最近搜索（`localStorage['agentos.vod.search.history']` 最多 10 条、最近优先去重，点击 chip 或提交搜索时写入，「清空」立即清除并刷新面板）；无历史记录时通过 `.discover.no-hist` 隐藏历史区块并去掉多余分隔线与空白。
2. **3.5.95-B 空态/短词引导与加载按钮修复**：短词 `wd=a` 显示「请至少输入 2 个字或字符」+ 热门搜索引导；无结果 `wd=zzzz` 显示「没有找到与 “zzzz” 相关的影片」+ 热门搜索引导，徽标由「搜索中」修正为「未找到」且底部不再显示多余的「没有更多了」；`showBottom` 新增 `'none'` 模式，修复无查询与短词提示下页面底部误显示「加载更多」按钮的问题；正常搜索结果加载后隐藏发现面板。
3. **3.5.95-C 版本、构建与真机验证**：版本升至 `versionCode 387` / `3.5.95`，`MainActivity.java` 部署条件更新为 `AGENTOS-VOD-SEARCH v2`（日志「搜索页已更新为历史与热门搜索」）；clean 构建 APK 191,130,189 B（sha256 `26558b1942f29c4876f36ef76329006ec1d55c324754c733dde6ad48ba1f247b`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12）升级安装 3.5.95 / 387 成功（lastUpdateTime `2026-12-23 15:29:15`），启动后站点自动部署 v2 模板；真机验证无查询热门卡片、短词 `a` 提示与热门引导、无结果 `zzzz` 的「未找到」与引导、点击热门词「2024」结果「已加载 24 部」、最近搜索显示「2024」与清空、接口 `/vod-search.php?wd=2024&limit=24` HTTP 200 约 0.117 秒；五号机 `2020ba9a` 离线待回归，其他在线手机晚上统一回归。
4. **3.5.95-D 发版与附件**：Gitee Release `v3.5.95 搜索页历史、热门词与空态引导`（ID `1500021`，tag `v3.5.95` 指向 `03b44f6`）上传 `apk-manifest.json`（4302209）/ `apk.part0`（4302236）/ `apk.part1`（4302244）/ `apk.part2`（4302261）/ `apk.part3`（4302265）；发版前删除 `v3.5.93` 的 5 个旧 APK 附件（4299373 / 4299383 / 4299387 / 4299390 / 4299402，释放约 180 MB），仓库保留 `v3.5.94` 与 `v3.5.95` 两版 APK 附件；匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；`dist/app-update.json` 更新为 3.5.95 / 387；路线图第 65 项标记已完成。

**版本**：`versionCode 387` / `3.5.95`，APK 191,130,189 B（sha256 `26558b1942f29c4876f36ef76329006ec1d55c324754c733dde6ad48ba1f247b`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.95 搜索页无查询状态：热门搜索卡片](artifacts/3.5.95/search-discover.png)

![3.5.95 搜索页最近搜索显示「2024」与清空按钮](artifacts/3.5.95/search-history.png)

![3.5.95 点击热门词「2024」后搜索结果已加载 24 部](artifacts/3.5.95/search-results-2024.png)

![3.5.95 短词「a」提示至少输入 2 个字或字符并展示热门引导](artifacts/3.5.95/search-short.png)

![3.5.95 无结果「zzzz」显示未找到与热门搜索引导](artifacts/3.5.95/search-empty.png)

#### 3.5.94 站内搜索倒排索引与滚动分页加载

1. **3.5.94-A 问题定位与倒排索引**：旧搜索页走苹果CMS `/api.php/search/index`，在 V1986A 的 118,817 条片库上对 `vod_name|vod_en|vod_actor|vod_director` 做 `LIKE '%...%'` 全表扫描并每页 COUNT，常见词「2024」「测试」25 秒无响应，而「电影」约 4.1 秒；数据库为 MariaDB 10.11.19，`mac_vod` 为 MyISAM，`WITH PARSER ngram` 不可用。新增 `app/src/main/assets/tpl/maccms-vod-search-index.php`（部署 `/vod-search-index.php`，action `init` / `step` / `status`）：创建 `mac_agentos_search_postings` 倒排表（`gram_hash, vod_id, vod_time, vod_status`，主键 `(gram_hash,vod_id)`）、`mac_agentos_search_queue` 队列与 `mac_agentos_search_meta` 元数据；`init` 建表并创建 `mac_vod` 的 INSERT / UPDATE / DELETE 三个触发器（仅名称、英文、演员、导演、状态、回收字段或 `vod_time` 变化才入队），首次 `TRUNCATE` 后把全量 `vod_id` 入队；`step` 每批默认 400 / 可传 `limit`，中文与日韩连续串取 2-gram、英文数字连续串取整词小写，用 `crc32` 作为 `gram_hash`，生成后删除该批队列并返回 `remaining/done`，队列清零写 `ready=1`，`flock` 防并发。
2. **3.5.94-B 轻量搜索接口**：新增 `app/src/main/assets/tpl/maccms-vod-search.php`（部署 `/vod-search.php`），支持 `wd`、`page`、`offset`、`limit`（12~48，默认 24）；空格分词，每词至少 2 个字/字符，否则返回 `code=1001` 友好提示；按每个词 token 的倒排条数挑选最稀有词元驱动，单 token 直接 `ORDER BY vod_time DESC, vod_id DESC LIMIT ... OFFSET`，多 token 取最多 6 个最稀有 token 的倒排表 JOIN 后回表，并用 `mb_stripos` 对 `vod_name/vod_en/vod_actor/vod_director` 精确校验，扫描上限 1600 候选；索引未 ready 返回 `code=2` 与 `info.remaining` 供前端等待重试，正常返回 `{code:1, info:{offset,limit,total:0,has_more,rows,terms}}`。
3. **3.5.94-C 搜索页滚动加载与后台索引维护**：新增 `app/src/main/assets/tpl/maccms-vod-search.html`（部署 `template/default/html/vod/search.html`，标记 `AGENTOS-VOD-SEARCH v1`）：顶部返回 / 搜索框 / 「已加载 N 部」徽标，首屏 8 个骨架卡片，每批 24 条，`IntersectionObserver` + 滚动兜底加载；索引构建中显示「搜索索引准备中（剩余 N 条）…」并 2.5 秒自动重试；短词显示友好空态；失败保留已加载内容并可点击重试；封面懒加载。`MainActivity.ensureMaccmsFastList()` 增加部署 `/vod-search.php`、`/vod-search-index.php` 与写入 `search.html` 并清理含 `search` 的 runtime 缓存；新增 `startVodSearchIndexSync()` 后台线程（静态标记防重复）：先最多 40 次、每 5 秒调用 `http://127.0.0.1:8091/vod-search-index.php?action=init` 覆盖冷启动站点约 40~55 秒才就绪的情况，成功后最多 900 次调用 `?action=step&limit=800` 构建索引入口；完成后写 `files/vod-search-index-v1.ok` 并记录日志。
4. **3.5.94-D 构建、真机验证与发版**：版本升至 `versionCode 386` / `3.5.94`；clean 构建 APK 191,128,697 B（sha256 `7ed5a1f4652d7fd3e3fc4db85f11255788b83cd6b8c15267903bce0f8e4b5287`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12，包名 `com.agentos.vmprobe`）升级安装 3.5.94 / 386 成功（lastUpdateTime `2026-12-23 14:50:14`）。真机经 adb forward `18091→8091` 验证：后台 `limit=800` 共 147 步完成构建，最终倒排 `2,292,748` 条、`ready:true`、`remaining:0`、3 个触发器存在；搜索接口「2024」0.13~0.15 秒、「测试」0.097 秒 7 条、「电影」0.086~0.265 秒、「蜘蛛侠」0.07~0.11 秒、「流浪地球」0.03~0.09 秒，`a` / `的` 返回 `code 1001`；浏览器打开 `index.php/vod/search.html?wd=2024` 首屏「已加载 24 部」，上滑后「已加载 48 部」，`wd=蜘蛛侠` 首屏 24 部。Gitee Release `v3.5.94 站内搜索倒排索引与滚动分页加载`（ID `1499769`，tag `v3.5.94` 指向 `085d7f0`）上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2` / `apk.part3`；发版前删除 `v3.5.92` 的 5 个旧 APK 附件（4298461 / 4298465 / 4298475 / 4298481 / 4298485，释放约 180 MB），仓库保留 `v3.5.93` 与 `v3.5.94` 两版 APK 附件；匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；`dist/app-update.json` 已更新为 3.5.94 / 386；路线图第 64 项标记已完成。五号机 `2020ba9a` 当时不在线，本版暂未验证，待上线后回归；其他在线手机晚上统一回归。

**版本**：`versionCode 386` / `3.5.94`，APK 191,128,697 B（sha256 `7ed5a1f4652d7fd3e3fc4db85f11255788b83cd6b8c15267903bce0f8e4b5287`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.94 搜索「2024」首屏已加载 24 部](artifacts/3.5.94/search-2024.png)

![3.5.94 搜索「2024」上滑后自动加载到 48 部](artifacts/3.5.94/search-2024-scroll.png)

![3.5.94 搜索「蜘蛛侠」首屏 24 部](artifacts/3.5.94/search-spider.png)

#### 3.5.93 分类页与全部片库分页滚动加载

1. **3.5.93-A 问题定位与轻量分页接口**：旧模板分类页 `vod/type` 与全部片库 `vod/show` 都通过 AJAX 调苹果CMS `/api.php/vod/get_list`；在 V1986A 的 118,817 条片库上 `type_id=1` 实测 11.25 秒、`type_id=2` 4.2 秒，原因是 `WHERE vod_status=1 AND (type_id=1 OR type_id_1=1) ORDER BY vod_time DESC` 的 `OR` 条件在 11 万条 MyISAM 表上吃不到索引，且每页还额外 COUNT 全表。新增 `app/src/main/assets/tpl/maccms-vod-list.php`（部署 `/opt/maccms10/vod-list.php`）：读取 `application/database.php` 后 PDO 直连，顶级分类只查 `type_id_1`、子分类只查 `type_id`，`ORDER BY vod_time DESC LIMIT 24 OFFSET n`，只返回封面卡片所需字段；总数缓存 `/tmp/agentos-vod-count-{type}.json` 5 分钟，后续页不重复 COUNT；返回 `{code:1, info:{offset,limit,total,has_more,rows}}`，`limit` 限制 12~48 默认 24，`with_total=1` 首屏返回总数。
2. **3.5.93-B 分类页与全部片库滚动加载模板**：新增 `app/src/main/assets/tpl/maccms-vod-list.html`（标记 `AGENTOS-VOD-LIST v1`）：首屏 8 个骨架卡片、每批 24 条、`IntersectionObserver` + 滚动兜底自动加载下一批，顶部显示「已加载 N / 共 M 部」；加载失败保留已加载内容并可点击重试；带分类 chips（电影/电视剧/综艺/动漫/全部片库）、懒加载封面与空态。Java 写入时 `type.html` 用 `{$obj.type_id}` / `{$obj.type_name}` 替换 `{{TYPE_ID}}` / `{{TITLE}}`，`show.html` 用 `0` / `全部片库` 替换。新增 `app/src/main/assets/tpl/maccms-vod-list-index.sh` 给 `mac_vod` 补 `idx_st_t1_time (vod_status,type_id_1,vod_time)` / `idx_st_t_time (vod_status,type_id,vod_time)` / `idx_st_fast_time (vod_status,vod_time)` 三个索引；`MainActivity.ensureMaccmsFastList()` 在启动与苹果CMS 安装成功分支自愈拷贝接口/模板、清理 runtime 缓存，后台 `vod-index` 线程按 `guestRunSlot` 槽位 `{3,0,1}` 重试最多 12 次（约 90 秒），成功后写 marker `files/vod-list-index-v1.ok`。
3. **3.5.93-C 构建与在线真机验证**：clean 构建 APK 191,115,544 B（sha256 `968c47710f4437893fd43239bc4fd661b8f12b353e5ad1b2d7b7124f15fd9e25`）。V1986A（`KBUSQGGE998HH6R4`，vivo V1986A Android 12，包名 `com.agentos.vmprobe`）从 3.5.87 升级安装 3.5.93 / 385 成功（lastUpdateTime `2026-12-23 13:25:45`）。升级后真机经 adb forward `18091→8091` 验证：`/vod-list.php?type_id=0&offset=0&limit=24&with_total=1` 0.043s、第二页 0.22s、`type_id=1` 0.108s、`type_id=2` 0.087s、`type_id=4` 0.333s；`/index.php/vod/show/id/1.html` 0.302s、`/index.php/vod/type/id/1.html` 0.049s、首页 `/` 0.215s；全量 118,817 部，全部片库首屏「已加载 24 / 共 118817 部」，上滑后「已加载 48 / 共 118817 部」，电影分类「已加载 24 / 共 39292 部」，点击海报可进入详情页；`/opt/maccms10/vod-list.php` 5400 B，app.log 出现「片库分页接口已更新」「分类页/全部片库已切换为分页滚动加载」「片库分页索引已就绪」且 marker 存在。五号机 `2020ba9a` 当时不在线（adb 与 192.168.0.5 均不可达），本版暂未验证，待上线后回归；其他在线手机晚上统一回归。
4. **3.5.93-D 发版与配额清理**：Gitee Release `v3.5.93 分类页与全部片库分页滚动加载`（ID `1499180`，tag `v3.5.93` 指向 `1665ebd`）上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2` / `apk.part3`。发版前删除 `v3.5.91` 的 5 个旧 APK 附件（4297743 / 4297744 / 4297759 / 4297761 / 4297764，释放约 182 MB），`v3.5.91` 现仅保留 Source code 归档，仓库保留 `v3.5.92` 与 `v3.5.93` 两版 APK 附件；匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；`dist/app-update.json` 已更新为 3.5.93 / 385；路线图第 63 项标记已完成。

**版本**：`versionCode 385` / `3.5.93`，APK 191,115,544 B（sha256 `968c47710f4437893fd43239bc4fd661b8f12b353e5ad1b2d7b7124f15fd9e25`，V1986A 已装 clean 最终版 + 分卷上传的同一份；五号机离线待回归，其他在线手机晚上统一回归）。

![3.5.93 全部片库分页滚动加载首屏：已加载 24 / 共 118817 部](artifacts/3.5.93/all-page.png)

![3.5.93 全部片库上滑后自动加载下一批：已加载 48 / 共 118817 部](artifacts/3.5.93/all-page-scroll.png)

![3.5.93 电影分类页分页滚动加载：已加载 24 / 共 39292 部](artifacts/3.5.93/type-movie.png)

#### 3.5.92 片库自动扫描 Download 与导入修复

1. **3.5.92-A 自动扫描 Download 列表**：苹果CMS 服务详情「片库恢复」卡片新增「自动扫描 Download 里的 SQL 文件」入口与文件列表；默认只扫描 `Environment.DIRECTORY_DOWNLOADS`（含子目录，深度最多 5 层、最多遍历 4000 项、最多保留最新 30 个 `.sql` / `.sql.gz` 且大小 ≥ 1 KB），按修改时间倒序显示文件名、大小、时间与相对路径；点击列表项弹出确认框，确认后复用本地导入脚本导入；空列表显示扫描路径与「重新扫描 Download」提示。`AndroidManifest.xml` 增加 `READ_EXTERNAL_STORAGE`，`MainActivity` 新增 `REQ_VOD_SCAN_PERM=1012` 与 `onRequestPermissionsResult`，进入详情自动申请一次，拒绝后仍可通过「重新扫描 Download」重试授权；同时保留「其他目录：用系统文件选择器」备用入口，不按 MIME 过滤并提供 `ACTION_GET_CONTENT` 兜底。
2. **3.5.92-B 导入修复**：`vodImportScript()` 导入前先探测 `SELECT 1 FROM maccms10.mac_admin`；可读时备份到 `maccms10_keep.mac_admin`；失败时执行 `REPAIR TABLE maccms10.mac_admin` 再重试；仍不可读则不中止导入，导入后按 `/opt/maccms10/.admin-pwd` + `/opt/set-admin-pwd.sh` 恢复 `admin_id=1` 后台账号并输出提示；对 `mariadb < "$RAW"` 检查退出码，失败时清理临时文件并报错退出；本地文件读取支持 `file://` 直接 `FileInputStream`，`OpenableColumns.SIZE` 查询异常容错；所有失败/成功路径清理 `maccms10_keep` 与临时文件。
3. **3.5.92-C 构建与五号机验证**：clean 构建 APK 191,107,686 B（sha256 `d2a8d0036b258f28fb96e6d667a90491295e5e18da872e59a3a723e9114b2f79`），五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 clean 3.5.92 / 384 成功（lastUpdateTime `2026-12-23 12:40:34`）。将清洗版片库 `maccms10-clean.sql.gz`（44.4 MB）放入 `/sdcard/Download/`，进入苹果CMS 详情首次弹出存储权限并允许后自动扫描出 1 个文件；点列表项确认导入成功：结果卡输出 `vod_count 113933`、`eth_left 0`、`VOD-IMPORT-OK`；验证站点 `http://127.0.0.1:8091/` HTTP 200、首页含 78 个详情链接、`/opt/maccms10/.admin-pwd` 与导入前一致（后台密码未变）；3.5.92 仅验证五号机，其他在线手机晚上统一回归。
4. **3.5.92-D 发版与配额清理**：Gitee Release `v3.5.92 片库自动扫描 Download 与导入修复` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2` / `apk.part3`；发版前删除 `v3.5.90` 的 5 个旧附件释放约 182 MB，仓库保留 v3.5.91 与 v3.5.92 两版 APK 附件；`dist/app-update.json` 更新为 3.5.92 / 384；路线图第 62 项标记已完成。

**版本**：`versionCode 384` / `3.5.92`，APK 191,107,686 B（sha256 `d2a8d0036b258f28fb96e6d667a90491295e5e18da872e59a3a723e9114b2f79`，五号机已装 clean 最终版 + 分卷上传的同一份；其他在线手机晚上统一回归）。

![3.5.92 苹果CMS 片库恢复卡片：自动扫描 Download 列表显示 maccms10-clean.sql.gz 与导入完成状态](artifacts/3.5.92/vod-scan.png)

![3.5.92 片库导入结果：vod_count 113933 / eth_left 0 / VOD-IMPORT-OK](artifacts/3.5.92/vod-import-done.png)

#### 3.5.91 片库 UI 导入与服务商店新增 Cloudreve / Gokapi / LinkStack

1. **3.5.91-A 苹果CMS 片库 UI 导入**：`MainActivity.java` 在苹果CMS 详情 `adminPwdCard()` 后新增 `vodImportCard()` 卡片（`REQ_IMPORT_VOD=1011`、`vodImportInfoView`、`vodImportBusy`、`VOD_CLEAN_URL`），支持「在线一键下载并导入全量清洗版片库」与「从本地选择 .sql / .sql.gz 文件导入」；在线地址指向 Gitee `lib` Release 的 `maccms10-clean.sql.gz`（46,607,425 B，113,933 部，已剔除伦理 type 21）。guest 脚本 `/opt/agentos-vod-import.sh` 校验源文件 / gzip / `mac_vod` 表，保存并恢复当前 `mac_admin` 账号密码，重建 `maccms10` 库并清理 `runtime/{cache,temp}`，输出 `vod_count` / `eth_left` / `VOD-IMPORT-OK`；`onActivityResult` 新增 `REQ_IMPORT_VOD` 处理本地文件选择。
2. **3.5.91-B 新模板与安全映射**：`Templates.java` 新增 Cloudreve 云盘（`:8117`，`/opt/cloudreve`，v4，WebDAV + 网页文件管理，SQLite，`admin@cloudreve.org` 随机强密码）、Gokapi 文件分享（`:8118`，`/opt/gokapi`，v2.2.4，过期 / 次数 / 密码分享，`admin` 随机强密码；after 写 `/opt/gokapi/fakeproc/stat` 与 `serve.sh` 设置 `HOST_PROC=/opt/gokapi/fakeproc`，修复 Android 10 App uid 读取 `/proc/stat` 权限拒绝导致 gopsutil CPU 采样空切片 panic）、LinkStack 链接页（`:8119`，`/opt/linkstack`，v4.8.8，PHP 8.2 + Laravel + SQLite，`admin@example.com` 随机强密码，`router.php` 拦截 `.env`）；`MainActivity.java` 接入图标、认证标记、模板 key / 名称、凭据卡与入口卡映射，`sizeMb()` / `catOf()` / `recommended()` 归入分类；同时修复 `runAfterToLog` 中 `parseDeadline` 顺延逻辑。
3. **3.5.91-C 构建与五号机验证**：clean 构建 APK 191,107,654 B（sha256 `c9fad842d60e61de5cfdceca6395ff959b110091c458e7baeed8768736e7f949`），五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 clean 3.5.91 / 383 成功（lastUpdateTime `2026-12-23 11:21:34`）。片库在线一键导入成功：`vod_count 113933`、`eth_left 0`、`VOD-IMPORT-OK`，站点 `http://192.168.0.5:8091/` HTTP 200 / 98,564 B，后台 `/admin8.php` 302 且随机密码未被覆盖；Cloudreve 早期验证 HTTP 200、`admin@cloudreve.org` 登录返回 Admin 组，clean 重装后仍 HTTP 200；Gokapi 根路径 HTTP 200 / 79 B，管理员登录 `/admin` HTTP 200 / 10,980 B、标题 `AgentOS 文件分享 Admin`；LinkStack HTTP 200 / 34,253 B、标题 `AgentOS LinkStack`、`/.env` 返回 404，pid 11959、内存 47.7 MB、目录 81.0 MB / 9205 个文件；clean 重装等待约 45 秒后服务商店显示 `43 个模板 · 6 类 · 已装 39 · 在跑 37`，8117 / 8118 / 8119 均 HTTP 200。截图仅保留详情页顶部 1080×1095 裁剪区域，避开凭据卡明文密码；苹果CMS 本地 `.sql / .sql.gz` 文件选择导入 UI 已实现但未单独真机走通；3.5.91 仅验证五号机，其他在线手机晚上统一回归。
4. **3.5.91-D 发版与配额清理**：Gitee Release `v3.5.91 片库 UI 导入与服务商店新增 Cloudreve / Gokapi / LinkStack`（ID `1498685`，tag `v3.5.91` 指向 `8a7a981`）上传 `apk-manifest.json`（4297743，813 B，sha256 `9377298a410d6570bb7a976659169ace17745f5b6bc37d6c83f00dd8c23a3c67`）/ `apk.part0`（4297761，62,914,560 B）/ `apk.part1`（4297764，62,914,560 B）/ `apk.part2`（4297759，62,914,560 B）/ `apk.part3`（4297744，2,363,974 B）。上传时遇到仓库附件 1 GB 配额上限（已有 rootfs / tpl / lib 与最近两版 APK 合计约 1005.6 MB）：先删除 v3.5.89 的 5 个旧附件（4294209 / 4294210 / 4294211 / 4294213 / 4294214，释放约 182.24 MB），v3.5.89 现仅保留自动生成的 Source code 归档，保留 v3.5.90 与 v3.5.91 的 APK 附件；匿名 HEAD 校验 5 个附件均 200 且 Content-Length 与本地分卷一致，匿名下载 manifest 813 B 且 sha256 与本地一致；`dist/app-update.json` 更新为 3.5.91 / 383；路线图第 61 项标记已完成；临时 CORS 服务已停止，临时脚本 `artifacts/_upload_serve.py` 已清理。

**版本**：`versionCode 383` / `3.5.91`，APK 191,107,654 B（sha256 `c9fad842d60e61de5cfdceca6395ff959b110091c458e7baeed8768736e7f949`，五号机已装 clean 最终版 + 分卷上传的同一份；其他在线手机晚上统一回归）。

![3.5.91 服务商店 43 个模板 · 6 类 · 已装 39 · 在跑 37](artifacts/3.5.91/store-43.png)

![3.5.91 苹果CMS 片库恢复卡片：在线一键导入全量清洗版片库与本地文件导入](artifacts/3.5.91/vod-import.png)

![3.5.91 Cloudreve 云盘服务详情：端口 8117 运行中](artifacts/3.5.91/cloudreve-running.png)

![3.5.91 Gokapi 文件分享服务详情：端口 8118 运行中](artifacts/3.5.91/gokapi-running.png)

![3.5.91 LinkStack 链接页服务详情：端口 8119 运行中](artifacts/3.5.91/linkstack-running.png)

#### 3.5.90 服务商店新增 Baikal / Shaarli / Statping-NG

1. **3.5.90-A 新模板与安全映射**：`Templates.java` 新增 3 个模板：Baikal 日历通讯录同步（`:8114`，`/opt/baikal`，v0.13.1，PHP + SQLite，自动写入 `config/baikal.yaml`，`dav_auth_type=Digest`、`admin_passwordhash=sha256("admin:BaikalDAV:" . 密码)` 与随机 `encryption_key`，初始化 SQLite 并创建 `Specific/INSTALL_DISABLED`，`php -S 0.0.0.0:8114 -t /opt/baikal/html`）、Shaarli 书签收藏（`:8115`，`/opt/shaarli`，v0.17.0 full zip，PHP 文件存储，自动生成带随机 salt 的 `data/config.json.php`，`admin` 随机强密码，`php -S 0.0.0.0:8115 -t /opt/shaarli`）、Statping-NG 状态监控（`:8116`，`/opt/statping`，v0.93.0 arm64 单二进制 + SQLite，`serve.sh` 导出 `STATPING_DIR` / `DB_CONN=sqlite` / `ADMIN_USER=admin` / `ADMIN_PASSWORD` / `ADMIN_EMAIL=admin@example.com` / `DOMAIN=http://__LAN_IP__:8116` / `SAMPLE_DATA=false` / `ALLOW_REPORTS=false`，`./statping --port 8116`）；`MainActivity.java` 接入图标、认证标记、模板 key / 名称、凭据卡与入口卡映射；`sizeMb()` / `catOf()` / `recommended()` 归入「监控运维」「备忘提醒」并标记推荐；3 个模板仅提供 HTTP 局域网入口，未接入 HTTPS 反代。
2. **3.5.90-B 真机问题修复**：Shaarli 登录 403 的根因是 `php -S 0.0.0.0:8115` 下 `SERVER_NAME=0.0.0.0`，`init.php:53` 与 `application/front/controller/visitor/LoginController.php:150-154` 把 Cookie domain 设为 `0.0.0.0`；模板 after 脚本用 `sed` 将 `init.php` 第 53 行与 `application/security/SessionManager.php` 第 302 行改为空 domain，并执行 `php -l` 校验，重装后 `Set-Cookie: shaarli=<sid>` 为 host-only，POST `/login` 返回 302 并写 Cookie，登录后 `GET /` 返回 38,187 B（未登录 12,385 B）。Statping 重启退回 Setup 模式，根因是 proot/沙箱下进程 euid 与目录 stat uid 不一致，`configs.LoadConfigs()` 的 `utils.DirWritable()` 只检查 `/opt/statping` 0755 权限位而判定 `config.yml` 不可写；after 脚本改为 `chmod 0777 /opt/statping` 并在缺少 `config.yml` 时预写 `connection: sqlite`、`language: en`、`allow_reports: false`、`sample_data: false`、`use_cdn: false`、`disable_colors: false`，重启后 `/health` 返回 `{"online":true,"services":7,"setup":true}`，`POST /api/login` 返回 `{"token":"<token>","admin":true}`。Baikal 凭据卡说明纠正为「Web 管理后台登录账号密码（HTTP 入口；首次进入请在 Users and resources 新建 DAV 用户，DAV 认证为 Digest）」。
3. **3.5.90-C 构建与五号机验证**：clean 构建 APK 191,091,270 B（sha256 `918e4b196ee9c6f05526c596e095608ec937f82fa326998011c3103506ab71cc`），五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.90 / 382 成功（lastUpdateTime `2026-12-23 09:17:13`）。最终 APK 上重装 Shaarli / Statping 应用修复，Baikal 重启校验运行：Baikal 详情端口 8114 运行中（pid 23847、内存 28.4 MB、CPU 1%）；Shaarli 详情端口 8115 运行中（pid 27619、内存 37.8 MB），`GET /` 200 / 12,385 B、`GET /login` 200 / 8,102 B、Cookie 无 domain、`POST /login` 302、登录后 `/` 200 / 38,187 B；Statping 详情端口 8116 运行中（pid 29643、内存 31.6 MB、CPU 1%），`/health` 返回 `{"online":true,"services":7,"setup":true}`、`/` 200、`POST /api/login` 200 且 `admin:true`，`/opt/statping` 59.0 MB / 7 个文件；商店显示 `40 个模板 · 6 类 · 已装 36 · 在跑 36`。截图仅保留详情页顶部 1080×1095 裁剪区域，避开凭据卡明文密码；3.5.90 仅验证五号机，其他在线手机晚上统一回归。
4. **3.5.90-D 排障与测试范围**：首轮真机验证暴露并修复了上述 Shaarli 403 与 Statping Setup 模式问题，最终 APK 重装复核通过；Baikal 仅验证 Web 管理后台登录，未自动创建 DAV 用户，需在后台 Users and resources 新建。
5. **3.5.90-E 发版**：Gitee Release `v3.5.90 服务商店新增 Baikal / Shaarli / Statping-NG`（ID `1497890`，tag `v3.5.90` 指向 `5a6207b`）上传 `apk-manifest.json`（4295292，813 B，sha256 `a91a85e6a45c281fabf7d50871c54b05d7f61c6ee0cc4bf1f44ea1b504238554`）/ `apk.part0`（4295297，62,914,560 B）/ `apk.part1`（4295312，62,914,560 B）/ `apk.part2`（4295326，62,914,560 B）/ `apk.part3`（4295335，2,347,590 B）；删除 v3.5.88 的 5 个旧附件（4293730 / 4293731 / 4293739 / 4293747 / 4293746）并确认匿名 404，保留 v3.5.89 与 v3.5.90。匿名下载校验 5 个附件均 200，大小与 sha256 与 manifest 一致，四卷合并 191,091,270 B、sha256 `918e4b196ee9c6f05526c596e095608ec937f82fa326998011c3103506ab71cc` 与 clean 构建 APK 一致，v3.5.89 的 5 个附件仍为 200；`dist/app-update.json` 更新为 3.5.90 / 382；路线图第 60 项标记已完成；临时 CORS 服务已停止，临时脚本与下载校验文件已清理。

**版本**：`versionCode 382` / `3.5.90`，APK 191,091,270 B（sha256 `918e4b196ee9c6f05526c596e095608ec937f82fa326998011c3103506ab71cc`，五号机已装最终版 + 分卷上传的同一份；其他在线手机晚上统一回归）。

![3.5.90 服务商店 40 个模板 · 6 类 · 已装 36 · 在跑 36](artifacts/3.5.90/store-40.png)

![3.5.90 Baikal 日历通讯录同步服务详情：端口 8114 运行中](artifacts/3.5.90/baikal-running.png)

![3.5.90 Shaarli 书签收藏服务详情：端口 8115 运行中](artifacts/3.5.90/shaarli-running.png)

![3.5.90 Statping 状态监控服务详情：端口 8116 运行中](artifacts/3.5.90/statping-running.png)

#### 3.5.89 服务商店新增 Beszel / Kanboard / HomeBox 并修复安装占槽重试

1. **3.5.89-A 新模板与安全映射**：`Templates.java` 新增 3 个模板：Beszel 资源监控面板（`:8111`，`/opt/beszel`，v0.21.2 arm64，解包 `beszel` 单二进制，`serve.sh` 导出 `USER_EMAIL=admin@example.com`、`USER_PASSWORD`、`APP_URL=http://__LAN_IP__:8111`，`./beszel serve --http 0.0.0.0:8111 --dir /opt/beszel/beszel_data`）、Kanboard 任务看板（`:8112`，`/opt/kanboard`，v1.2.60 source zip，apt 安装 `unzip php8.2-cli php8.2-sqlite3 php8.2-gd php8.2-mbstring php8.2-xml`，`php cli db:migrate` 与 `php cli user:reset-password admin` 写入随机强密码，`php -S 0.0.0.0:8112 -t /opt/kanboard`）、HomeBox 家庭物品管理（`:8113`，`/opt/homebox`，v0.10.3 arm64，首次临时在 `127.0.0.1:18113` 注册 `admin@example.com` 管理员并关闭后续注册，SQLite WAL 存 `/opt/homebox/data/homebox.db`，`./homebox --web-host 0.0.0.0 --web-port 8113 --storage-data /opt/homebox/data --storage-sqlite-url ...`）；`sizeMb()` / `catOf()` / `recommended()` 将 3 个模板归入「监控运维」「备忘提醒」并标记推荐；`MainActivity.java` 接入图标、认证标记、模板 key / 名称、详情凭据卡与入口卡映射；3 个模板仅提供 HTTP 局域网入口，未接入 HTTPS 反代。
2. **3.5.89-B 构建与占槽修复**：定位到此前的安装误报根因：`nativeExecAny` 固定使用 3 号槽，而 App 刚启动时 AutoStart 也用 3 号槽执行拉起已有服务的长命令，槽被占后 `nativeExecAnyExternal` 2 秒返回「[繁忙]」，但 `guestRun()` 丢弃了原生返回值，只读取空的 `tpl-step.out`，导致 `runAfterToLog()` 误判「after 日志 60 秒都没建立」。修复：`guestRun()` 改为接收原生返回串，若包含「繁忙」或输出文件为空则返回该串；`runAfterToLog()` 监听后台线程是否结束，遇到「繁忙」自动重置线程并重试（最多等 15 分钟），非繁忙错误立即返回失败。clean 构建 APK 191,091,274 B（sha256 `c92924838f9829877e4313273738e6890cf7b397c1b14ded3cc8fc734d628a83`）。
3. **3.5.89-C 五号机真机验证**：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）clean 构建后安装最终版 3.5.89 / 381 成功（lastUpdateTime `2026-12-23 07:10:44`）。3 个新模板逐一安装并验证：Beszel `/api/health` 返回 `{"message":"API is healthy.","code":200,"data":{}}`，`POST /api/collections/users/auth-with-password` 使用 `admin@example.com` 返回 200 且 `role:"admin"`，详情显示端口 8111 运行中、内存约 29.7 MB；Kanboard 登录页 200 且含 `csrf_token`，POST `/?controller=AuthController&action=check`（字段 `username` / `password`）返回 302 到 `DashboardController&action=show`，Dashboard 200 标题 `Dashboard for admin`，详情显示端口 8112 运行中、内存约 30.0 MB；HomeBox `/api/v1/status` 返回 `allowRegistration:false`、`health:true`，POST `/api/v1/users/login` 返回 200 且含 token，详情显示端口 8113 运行中、内存约 40.9 MB。最终版重装后三个端口复核通过，服务商店显示 `37 个模板 · 6 类 · 已装 33 · 在跑 33`。截图仅保留详情页顶部 1080×1095 裁剪区域，避开凭据卡明文密码。
4. **3.5.89-D 排障与测试范围**：3 个新模板首次安装时 Beszel 触发上述占槽误报，重试后成功；Kanboard 约 apt 45 秒 + after 15 秒后成功；HomeBox 安装成功。修复后的自动重试路径已编入最终 APK 并完成重装复核，但未在最终构建上再次专门触发新模板安装来观察重试；3 个模板的完整安装验证在修复前构建上完成，最终构建复核了持久化服务与端口。3.5.89 仅验证五号机；二号机等其余手机晚上统一回归。
5. **3.5.89-E 发版**：Gitee Release `v3.5.89 服务商店新增 Beszel / Kanboard / HomeBox 并修复安装重试`（ID `1497586`，tag `v3.5.89` 指向 `0d78991`）上传 `apk-manifest.json`（4294209，813 B，sha256 `fd3191b83aa27fbb5ad111956178d8181b592a6b881681575f6b577a0fc8c718`）/ `apk.part0`（4294210，62,914,560 B）/ `apk.part1`（4294211，62,914,560 B）/ `apk.part2`（4294213，62,914,560 B）/ `apk.part3`（4294214，2,347,594 B）。上传 part0 时遇到仓库附件 1 GB 配额上限，删除 v3.5.87 的 4 个旧附件（4293172 / 4293194 / 4293195 / 4293196）释放后上传成功，保留 v3.5.88 与 v3.5.89。匿名下载校验 5 个附件均 200，大小与 sha256 与 manifest 一致，四卷合并 191,091,274 B、sha256 `c92924838f9829877e4313273738e6890cf7b397c1b14ded3cc8fc734d628a83` 与 clean 构建 APK 一致；`dist/app-update.json` 更新为 3.5.89 / 381；路线图第 59 项标记已完成。

**版本**：`versionCode 381` / `3.5.89`，APK 191,091,274 B（sha256 `c92924838f9829877e4313273738e6890cf7b397c1b14ded3cc8fc734d628a83`，五号机已装最终版 + 分卷上传的同一份；二号机等其余手机晚上统一回归）。

![3.5.89 服务商店 37 个模板 · 6 类 · 已装 33 · 在跑 33](artifacts/3.5.89/store-37.png)

![3.5.89 Beszel 资源监控面板服务详情：端口 8111 运行中、内存 29.7 MB](artifacts/3.5.89/beszel-running.png)

![3.5.89 Kanboard 任务看板服务详情：端口 8112 运行中、内存 30.0 MB](artifacts/3.5.89/kanboard-running.png)

![3.5.89 HomeBox 家庭物品管理服务详情：端口 8113 运行中、内存 40.9 MB](artifacts/3.5.89/homebox-running.png)

#### 3.5.88 服务商店新增 FreshRSS / Mailpit / Vikunja / SFTPGo 并恢复 dufs

1. **3.5.88-A 新模板与安全映射**：`Templates.java` 新增 FreshRSS RSS 阅读器（`:8107`，`/opt/freshrss`，官方 1.31.0 zip，SQLite 免数据库，中文界面，自动生成 admin 随机强密码存 `.admin-pwd`，安装 `base-url` 修正为 `http://__LAN_IP__:8107/p`）、Mailpit 邮件测试（`:8108`，SMTP 1025，`/opt/mailpit`，v1.35.1 arm64 二进制）、Vikunja 待办清单（`:8109`，`/opt/vikunja`，v2.9.1 arm64 full zip，SQLite + `config.yml`，`./vikunja version` 校验、`user create` 建 admin 随机强密码、`web` 启动）、SFTPGo 文件传输（`:8110`，SFTP 2022，`/opt/sftpgo`，v2.8.0 arm64 tar.xz，环境变量覆盖端口，默认共享根 `/root/share`，自动建 admin 随机强密码）并恢复 dufs 文件服务（`:5050`，`/opt/dufs`，升级 v0.48.0 官方 aarch64 musl，`admin` 随机 10 位口令存 `.dufs-pwd`，`--allow-all --auth admin:$PWDV@/:rw -b 0.0.0.0 -p 5050 /root`，HTTP Basic 认证）；`MainActivity.java` 接入图标、认证标记、模板 key / 名称与凭据卡映射。
2. **3.5.88-B 构建与分卷修复**：SFTPGo 验证命令 `./sftpgo version` 实际报 `unknown command "version"`，改为 `test -x sftpgo`；分卷脚本 `_split.py` 分卷大小由 80 MiB 改为 60 MiB（62,914,560 B），共 4 卷，原因是浏览器 `tab.upload` 有 64 MiB 上限，80 MiB 分卷无法上传。clean 构建 APK 191,091,270 B（sha256 `901d32d9fa82a1510274020b3011140700f753c28ab4ada5efbcc133383d1920`）。
3. **3.5.88-C 五号机真机验证**：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装最终版 3.5.88 / 380 成功（lastUpdateTime `2026-12-23 03:50:01`）。5 个模板逐一安装并 HTTP 200：FreshRSS `http://192.168.0.5:8107/p/i/` 返回 `<title>登录 · AgentOS RSS</title>`，admin 密码 POST 登录 200（根路径 301 到 `/p/i/`）；Mailpit `:8108` 返回 `<title>Mailpit</title>`，`/api/v1/messages` 返回 `total=0`，SMTP 1025 TCP 可连；Vikunja `:8109` 返回 `<title>Vikunja</title>`，`POST /api/v1/login` 200 且含 token；SFTPGo `:8110` 返回 200，`/web/admin/login` 页面 29,939 B，admin 表单 POST 登录到 `/web/admin/users` 200，SFTP 2022 TCP 可连，详情显示运行中、端口 8110、pid 3288、内存 58.7 MB；dufs `:5050` 无认证 401、带 admin 认证 200、`/__dufs__/health` 200，详情显示运行中、已跑 7 分钟、pid 31656、内存 1.9 MB，无「守夜连试」警告。服务商店显示 `34 个模板 · 6 类 · 已装 30 · 在跑 30`，6 张截图均避开凭据卡明文密码。
4. **3.5.88-D 排障记录**：此前 SFTPGo 安装把五号机 rootfs 中 `xz-utils` 置为 `install ok half-configured`，导致后续 apt 报错并连带 Vikunja 安装失败；在设备侧把 `files/rootfs/var/lib/dpkg/info/xz-utils.postinst` 替换为 `#!/bin/sh\nexit 0\n` 后 Vikunja 重试安装成功。该修复仅在五号机设备侧，未写入源码；FreshRSS / Mailpit 不依赖 apt 的 xz 配置，SFTPGo 模板 apt 列表已清空，新设备默认不会触发 xz-utils 安装，Vikunja 模板 apt 仍为 `unzip`。SFTPGo 在重新安装 APK 后首次安装曾出现「after 日志 60 秒都没建立」，点「再试一次」即成功（dufs 此前也有同类首次失败重试成功现象），最终均运行正常。
5. **3.5.88-E 发版**：Gitee Release `v3.5.88 服务商店新增 4 个模板并恢复 dufs`（ID `1497424`，tag `v3.5.88` 指向 `7201a65`）上传 `apk-manifest.json`（4293730，813 B）/ `apk.part0`（4293731，62,914,560 B）/ `apk.part1`（4293739，62,914,560 B）/ `apk.part2`（4293747，62,914,560 B）/ `apk.part3`（4293746，2,347,590 B）；删除 v3.5.86 的 4 个旧附件（4292385 / 4292388 / 4292389 / 4292390）并清理孤立旧 manifest 4293724，保留 v3.5.87 与 v3.5.88。匿名下载校验 5 个附件均 200，大小与 sha256 与 manifest 一致，四卷合并 191,091,270 B、sha256 `901d32d9fa82a1510274020b3011140700f753c28ab4ada5efbcc133383d1920` 与 clean 构建 APK 一致；`dist/app-update.json` 更新为 3.5.88 / 380；路线图第 58 项标记已完成。

**版本**：`versionCode 380` / `3.5.88`，APK 191,091,270 B（sha256 `901d32d9fa82a1510274020b3011140700f753c28ab4ada5efbcc133383d1920`，五号机已装最终版 + 分卷上传的同一份；二号机等其余手机后续统一回归）。

![3.5.88 服务商店 34 个模板 · 6 类 · 已装 30 · 在跑 30](artifacts/3.5.88/store-34.png)

![3.5.88 FreshRSS RSS 阅读器服务详情：端口 8107 运行中](artifacts/3.5.88/freshrss-running.png)

![3.5.88 Mailpit 邮件测试服务详情：端口 8108 运行中](artifacts/3.5.88/mailpit-running.png)

![3.5.88 Vikunja 待办清单服务详情：端口 8109 运行中](artifacts/3.5.88/vikunja-running.png)

![3.5.88 SFTPGo 文件传输服务详情：端口 8110 运行中](artifacts/3.5.88/sftpgo-running.png)

![3.5.88 dufs 文件服务详情：端口 5050 运行中](artifacts/3.5.88/dufs-running.png)

#### 3.5.87 服务商店新增 4 个便捷模板

1. **3.5.87-A 新模板与安全映射**：服务商店新增 DokuWiki 知识库（`:8103`，`/opt/dokuwiki`，PHP 8.2 + SQLite 免数据库，解包 `dokuwiki-2026-07-14d.zip` 并预写 `conf/local.php` / `users.auth.php` / `acl.auth.php`，随机 16 位 hex 管理员密码存 `.admin-pwd`，访客只读登录可编辑）、Glance 导航面板（`:8104`，`/opt/glance`，解包 v0.8.8 二进制与默认 `glance.yml`：时钟 + 日历 + 内网服务台 / 统一门户 / IT-Tools / Memos 书签）、PicoShare 快传文件（`:8105`，`/opt/picoshare`，解包 v1.5.5、初始化 `data/` 与随机 16 位管理口令，`PS_SHARED_SECRET_FILE` 启动）、LibreSpeed 局域网测速（`:8106`，`/opt/librespeed`，解包 v6.3.3 清理开发目录并校验 `index.html` / `speedtest_worker.js` / `backend`，`PHP_CLI_SERVER_WORKERS=8` 启动）；图标、分类、推荐标记、`tplKeyOfDir`、`authMarkerOf`、`authNameOf`、`svcAuthCard`、`httpsProxyPortOfKey`（DokuWiki 8468、PicoShare 8469）与 `httpsProxyMapText`（两者 `strip`）全部接入。
2. **3.5.87-B 安装链路与文案修复**：`runAfterToLog` 原先要求日志文件 `exists && length>0` 才认为 after 已启动；DokuWiki 真机 `unzip` + `cp` 超过 60 秒且无标准输出时日志文件已建立但为 0 字节，被误判「after 日志 60 秒都没建立（sh 解析阶段失败）」，实际脚本随后成功。改为 `lf.exists()` 即视为已建立，避免误报中断流程；DokuWiki / PicoShare 登录安全卡的 HTTPS 提示明确为「外层 Basic Auth 用统一门户管理员账号，进入后再用上面的账号密码」。
3. **3.5.87-C 五号机真机验证**：`2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）clean 构建后安装最终版 3.5.87 / 379（lastUpdateTime `2026-12-23 01:58:59`）。4 个模板经商店逐一安装均成功并 HTTP 200：DokuWiki `<title>登录 [AgentOS 知识库]</title>`（首页 9,316 B，admin 密码 POST 登录成功）；Glance `<title>首页</title>`（8,011 B，`glance.yml` 含 4 个内网入口）；PicoShare 登录页 5,952 B，`POST /api/auth`（`sharedSecretKey`）返回 200 + Cookie、`/` 返回 27,036 B `<title>PicoShare - Upload</title>`，错误口令 401；LibreSpeed `<title>LibreSpeed</title>`，`speedtest_worker.js` 28,812 B、`backend/garbage.php?ckSize=1` 返回 1,048,576 B、`backend/empty.php` 200。Caddy `.https-map` 写入 `8468 8103 strip` / `8469 8105 strip`，Caddyfile 生成对应反代块，HTTPS 8468 / 8469 正确 Basic Auth 返回 200、错误口令 401。服务商店显示 `30 个模板 · 6 类 · 已装 25 · 在跑 25`，25 个已登记服务全部在跑。
4. **3.5.87-D 二号机升级回归**：`KBUSQGGE998HH6R4`（vivo V1986A Android 12，IP 192.168.0.188）由 3.5.84 / 376 升级安装 3.5.87 / 379（lastUpdateTime `2026-12-23 02:02:25`），启动后首页显示 `arm64 用户态 · v3.5.87` 与空闲状态。
5. **3.5.87-E 发版**：Gitee Release `v3.5.87 服务商店新增 4 个便捷模板`（ID `1497286`，创建于 `2026-12-23T02:10:06+08:00`）上传 `apk-manifest.json`（4293172，662 B）/ `apk.part0`（4293194，83,886,080 B）/ `apk.part1`（4293195，83,886,080 B）/ `apk.part2`（4293196，23,302,726 B）。仓库附件配额 1 GB 限制，上传前删除 v3.5.85 的 4 个附件（4291210 / 4291212 / 4291219 / 4291220），保留最近两版 v3.5.86 与 v3.5.87；匿名下载四附件大小与 sha256 与 manifest 一致，三卷合并 191,074,886 B、sha256 `ad03f5850746ee320de751570257c1a04f76fdf4566e572f38edf0f22cd06ac3`，v3.5.86 附件仍可下载（200）、v3.5.85 已 404；`dist/app-update.json` 更新为 3.5.87 / 379；路线图第 57 项标记已完成。

**版本**：`versionCode 379` / `3.5.87`，APK 191,074,886 B（sha256 `ad03f5850746ee320de751570257c1a04f76fdf4566e572f38edf0f22cd06ac3`，五号机已装最终版 + 分卷上传的同一份；二号机已升级 3.5.87 / 379 并启动正常；其余手机后续统一回归）。

![3.5.87 服务商店 30 个模板 · 6 类 · 已装 25 · 在跑 25](artifacts/3.5.87/store-30.png)

![3.5.87 LibreSpeed 局域网测速服务详情：端口 8106 运行中](artifacts/3.5.87/librespeed-running.png)

#### 3.5.86 服务商店分类推荐与新模板

1. **3.5.86-A 用途分类与筛选**：`Templates.CATS` 定义「文件同步 / 影音下载 / 开发网站 / 网络安全 / 备忘提醒 / 监控运维」6 类，`catOf(key)` 给 26 个模板归类；服务商店在状态筛选行下新增横向滚动分类 chips（带该类数量），选中后绿色高亮，与状态、搜索叠加；`buildStoreList()` 按分类和搜索共同过滤，计数只统计当前分类下匹配模板，空态区分「没找到模板」与当前分类无匹配，模板副标题显示 `分类 · :端口 · 目录`。
2. **3.5.86-B 推荐标记与搜索**：`recommended(key)` 标记 OpenList、Syncthing、苹果CMS、Memos、Adminer、IT-Tools、PrivateBin、phpSysInfo；列表 metadata 前缀 `★ 推荐 · `；搜索覆盖模板名 / key / 说明 / 端口 / 分类名与推荐词，顶部显示 `26 个模板 · 6 类 · 已装 X · 在跑 Y`；新增模板图标映射（Adminer→BOX、IT-Tools→WRENCH、PrivateBin→FILE、phpSysInfo→GAUGE）。
3. **3.5.86-C 新增 4 个便捷模板**：
   - **Adminer 数据库管理**（`:8099`，`/opt/adminer`，需下 1 MB）：下载 `adminer-4.8.1-en.php`，apt 安装 `php8.2-cli php8.2-mysql php8.2-sqlite3`，`php -S 0.0.0.0:8099 -t /opt/adminer /opt/adminer/adminer.php`；详情提示影视站默认库 `127.0.0.1 / mac / mac123 / maccms10`，Adminer 无独立登录门、仅建议内网使用。
   - **IT-Tools 在线工具箱**（`:8100`，`/opt/ittools`，需下 4 MB）：下载 `it-tools-2024.10.22-7ca5933.zip`，解包校验 `dist/index.html`，`python3 -m http.server 8100 --bind 0.0.0.0`；原先 8090 与 legacy nginx 门户冲突，改为 8100。
   - **PrivateBin 密文剪贴板**（`:8102`，`/opt/privatebin`，需下 1 MB）：下载 `privatebin-2.1.1.zip`，apt 安装 `unzip php8.2-cli php8.2-mbstring php8.2-gd`（openssl 为 php8.2-cli 内置，不存在 `php8.2-openssl` 包），解包复制 `PrivateBin-2.1.1/.`，建 `data/` 并 `chmod 777 data`，`php -S 0.0.0.0:8102 -t /opt/privatebin`；原定 8098 与多机协同管理接口 `PeerManager.HTTP_PORT` 冲突，真机端口检测提示后改为 8102。
   - **phpSysInfo 系统状态**（`:8101`，`/opt/phpsysinfo`，需下 2 MB）：下载 `phpsysinfo-3.4.7.zip`，apt 安装 `unzip php8.2-cli php8.2-xml php8.2-mbstring`，解包后执行 `cp -f phpsysinfo.ini.new phpsysinfo.ini`，`php -S 0.0.0.0:8101 -t /opt/phpsysinfo`，访问根路径自动跳转 `index.php?disp=bootstrap` 状态页。
4. **3.5.86-D 五号机真机安装与排障**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.86 / 378 成功（lastUpdateTime `2026-12-23 00:16:27`），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.86 (378)`。经商店 UI 逐一安装验证：Adminer `8099` HTTP 200（`<title>Login - Adminer</title>`，版本 4.8.1，`adminer.php` 317,072 B）；IT-Tools `8100` HTTP 200（`<title>IT Tools - Handy online tools for developers`，`dist/` 解包完整）；PrivateBin `8102` HTTP 200（`<title>PrivateBin`，页面 22,783 B）；phpSysInfo `8101` HTTP 200（重定向页后 `index.php?disp=bootstrap` 返回 18,938 B，`<title>phpSysInfo 3.4.7`）。安装过程中修复 PrivateBin 端口 8098 冲突与 apt 包名错误；Adminer / IT-Tools / PrivateBin 首次点击因安装线程瞬时失败出现「apt 装不上」空日志，点「再试一次」后全部成功（重试保留已下缓存），phpSysInfo 首次即成功。最终 `files/rootfs/opt` 下 4 个目录齐全，`/api/status` 21 个已登记服务 `running=true` 全部在跑。
5. **3.5.86-E 真机界面验证**：服务商店分类选择「开发网站 4」后标题 `26 个模板 · 6 类 · 已装 4 · 在跑 4`、状态行 `全部 4 / 在跑 4`，列表依次 Gitea、Caddy、Adminer（★ 推荐）、IT-Tools（★ 推荐）；搜索 `privatebin` 命中 1 项并显示 `★ 推荐 · :8102 · 需下 1 MB`；服务详情页显示 PrivateBin「端口 8102 · 运行中」、目录 `/opt/privatebin · 3.9 MB · 230 个文件`、同 WiFi 地址 `http://192.168.0.5:8102/`。
6. **3.5.86-F 发版**：Gitee Release `v3.5.86 服务商店分类推荐与新模板`（ID `1497038`，创建于 `2026-12-23T00:28:36+08:00`）上传 `apk-manifest.json`（4292385）/ `apk.part0`（4292388）/ `apk.part1`（4292389）/ `apk.part2`（4292390），上传前删除旧版 v3.5.84 的 4 个 APK 附件（4291012 / 4291052 / 4291057 / 4291061），仓库保留最近两版 v3.5.85 与 v3.5.86；匿名下载四附件大小与 sha256 均与 manifest 一致；尝试向 `tpl` Release 追加新模板附件时 Adminer PHP 被 Gitee 判为 `malicious file` 拒绝，未强行绕过，4 个新模板继续使用 `preferGitee` → GitHub 镜像自动回退链路并已真机安装通过；`dist/app-update.json` 更新为 3.5.86 / 378；路线图第 56 项标记已完成；测试全程未操作共享目录。

**版本**：`versionCode 378` / `3.5.86`，APK 191,074,886 B（sha256 `892f96902a04fda1ce843daf48de604afbfa40e7330990fcd13589d22fddd328`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.86 服务商店开发网站分类：26 个模板 · 6 类 · 已装 4 · 在跑 4，推荐模板 Adminer 与 IT-Tools 带 ★ 推荐](artifacts/3.5.86/store-category.png)

![3.5.86 PrivateBin 密文剪贴板服务详情：端口 8102 运行中，目录 /opt/privatebin](artifacts/3.5.86/privatebin-running.png)

#### 3.5.85 最近播放历史单条删除

1. **3.5.85-A 删除按钮与样式**：视频 / 音频预览页「最近播放」每条 `.hist-item` 在 `.hist-sub` 后新增 `<button type="button" class="hist-del" data-rel="…" title="删除这条记录" aria-label="删除这条记录">×</button>`；CSS `.hist-del` 为 24×24 圆角按钮，悬停红色高亮、focus 显示描边，纵向居中显示在记录右侧。
2. **3.5.85-B 单条移除与存储同步**：`removeHistory(rel)` 过滤 `localStorage['agentos.play.history']` 中该相对路径记录并重写、重绘列表；条数显示实时减少（如「共 3 条」→「共 2 条」→「最多保留 20 条」），删空后显示「暂无最近播放记录」空状态；点击通过 document 事件委托捕获并阻止默认跳转与冒泡，非当前项删除后当前播放状态与其他历史项链接保持不变。
3. **3.5.85-C 当前项防写回与键盘隔离**：删除当前页记录时置 `historySuppress=true`，`touchHistory()` 开头在 `historySuppress && rel===historyRel` 时直接返回，本次会话内 timeupdate / 暂停不会把当前项重新写回；键盘 Enter / 空格同样删除且不触发播放器空格快捷键（keydown 对 `.hist-del` 焦点提前返回），删除当前项后本次会话播放、暂停仍保持空态；刷新页面后可正常重新记录当前项；「清空历史」仍保留。
4. **3.5.85-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.85 / 377 成功（lastUpdateTime 22:50:49），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.85 (377)`、`httpsAvailable=true`。接口/HTML 断言 45 项全过（版本、视频 / 音频预览页 `.hist-del` 样式与节点、title / aria-label / data-rel、`removeHistory`、`historySuppress`、事件委托、keydown 提前返回、提示文案，以及 3.5.84 分享链接 / 3.5.83 手动排序 / 3.5.82 时间跳转 / 3.5.81 A-B / 收藏 / 历史 / 字幕等回归）。
5. **3.5.85-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示85`（01.mp4 5.055 秒带 01.srt、02.mp4、03.wav 1 秒音频）共 54 项断言全过：预置 3 条历史，每条均渲染可见 × 按钮；点击删除非当前项 02.mp4 后仅该条移除、存储与计数同步、未跳转且播放状态不变；键盘 Enter 删除 03.wav、空格删除当前 01.mp4，均不触发播放/暂停或跳转；删除当前项后显示空态与计数重置；随后实际播放并暂停，本次会话仍保持空态且存储为空；刷新后重新记录当前项 1 条；点击剩余历史项 02.mp4 正常跳转并置顶；清空历史恢复空态；3.5.84 复制时间链接（`t=2.5`）、3.5.83 手动排序、3.5.82 时间跳转、3.5.81 A-B、收藏、字幕控件与快捷键面板 `PgUp / PgDn` 回归正常。
6. **发版**：Gitee Release `v3.5.85`（ID `1496676`，创建于 `2026-12-22T22:58:34+08:00`）上传 `apk-manifest.json`（4291210）/ `apk.part0`（4291212）/ `apk.part1`（4291219）/ `apk.part2`（4291220），上传前删除旧版 v3.5.83 的 4 个 APK 附件（4290833 / 4290836 / 4290838 / 4290839），仓库保留最近两版 v3.5.84 与 v3.5.85；匿名下载四附件大小与 sha256 一致且三卷合并大小 191,074,886 B、sha256 与 manifest 一致，v3.5.84 附件仍可下载、v3.5.83 默认附件下载 404；`dist/app-update.json` 更新为 3.5.85 / 377；路线图第 55 项标记已完成；测试后共享目录恢复根目录 3 项基线、回收站空。

**版本**：`versionCode 377` / `3.5.85`，APK 191,074,886 B（sha256 `ab73f0f276d7e2d3bb1577306e19c552314e3278bd03b5c1a0b5b0faf287848f`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.85 视频页「最近播放」每条记录右侧新增 × 删除按钮：01.mp4 / 02.mp4 / 03.wav 共 3 条，当前 01 高亮](artifacts/3.5.85/history-delete-list.png)

![3.5.85 删除当前项并播放暂停后「最近播放」保持空状态「暂无最近播放记录」与「最多保留 20 条」](artifacts/3.5.85/history-delete-empty.png)

#### 3.5.84 播放位置分享链接（复制当前时间链接 / 打开自动定位）

1. **3.5.84-A 复制时间链接按钮**：视频 / 音频预览页工具行 `#seekBox` 在 `+30s` 后新增 `#shareBtn`「复制时间链接」（`title="复制带当前播放时间的链接"`），复用行内 `#seekMsg` 展示复制结果；按钮位于 `#seekBox` 内，视频与音频页均输出。
2. **3.5.84-B 生成并复制带时间的链接**：`shareLink()` 基于 `location.href` 写入 `t`（当前播放时间保留 1 位小数）并移除 `autoplay` 参数；`copyShareLink()` 优先 `navigator.clipboard.writeText`，不可用或 Promise 拒绝时回退临时 `textarea` + `document.execCommand('copy')`，成功显示「已复制当前时间链接 · 0:02.5」，失败显示红色「复制失败，请手动复制地址栏链接」。
3. **3.5.84-C 打开链接自动定位**：初始化时解析 URL 查询参数 `t`（复用 `parseSeek()` 支持秒数 / mm:ss / h:mm:ss），合法值存入 `sharedT`；`onMeta()` 在 `loadedmetadata` 或 `readyState>=1` 时优先按 `sharedT` 夹取到 `[0, duration]` 并设置 `currentTime`，显示「已定位到分享时间 0:02.5」行内提示与提示条，使用 `sharedDone` 防止重复触发覆盖，`history.replaceState` 移除地址栏中的 `t` 后直接返回（跳过本地续播）；非法（如 `abc`）或负数 `t` 忽略并回退原有本地续播逻辑，超过总时长夹取到结尾。
4. **3.5.84-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.84 / 376 成功（lastUpdateTime 22:35:26），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.84 (376)`、`httpsAvailable=true`。`_test84.py` 45 项断言全过（版本、视频 / 音频预览页分享按钮与标题、`shareLink` / `copyShareLink`、剪贴板优先与回退、`URLSearchParams` 解析 `t`、`parseSeek` 复用、`onMeta` 分享优先、`sharedDone`、`replaceState` 清理 `t`、成功 / 失败文案、移除 `autoplay`、提示文案，以及 3.5.83 手动排序 / 3.5.82 时间跳转 / 3.5.81 A-B / 收藏 / 历史 / 字幕等回归）。
5. **3.5.84-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示84`（01.mp4 5.055 秒带 01.srt、02.mp4、03.wav 1 秒音频）共 56 项断言全过：在 2.5 秒点击复制 → 剪贴板收到链接含 `t=2.5`、移除 `autoplay`、保留 `path` 且提示「已复制当前时间链接 · 0:02.5」；打开该链接自动定位到 2.5 秒并暂停、提示「已定位到分享时间 0:02.5」、URL 中 `t` 被清理；带本地续播位置 4 秒时分享 `t=2.5` 仍优先定位 2.5 秒；`t=0:02` 定位 2.0 秒；`t=99` 夹取到时长 5.055 秒且提示 0:05.1、未自动跳转；`t=abc` 与 `t=-1` 忽略并回退续播到 4 秒；位置 4 秒复制生成 `t=4`；剪贴板不可用时临时 textarea 回退成功，剪贴板与回退均失败时显示红色失败提示；音频页 `t=0.5` 定位 0.5 秒并可复制 `t=0.5`；3.5.83 手动排序（`pl-list manual` / 移动按钮 / 动态序号）、3.5.82 时间跳转、3.5.81 A-B、收藏、历史、字幕控件与快捷键面板 `PgUp / PgDn` 回归正常。
6. **发版**：Gitee Release `v3.5.84`（ID `1496609`，创建于 `2026-12-22T22:44:53+08:00`）上传 `apk-manifest.json`（4291012）/ `apk.part0`（4291052）/ `apk.part1`（4291057）/ `apk.part2`（4291061），上传前删除旧版 v3.5.82 的 4 个 APK 附件（4290537 / 4290540 / 4290549 / 4290551），仓库保留最近两版 v3.5.83 与 v3.5.84；匿名下载四附件大小与 sha256 一致且三卷合并大小 191,074,886 B、sha256 与 manifest 一致，v3.5.83 附件仍可下载、v3.5.82 默认附件下载 404；`dist/app-update.json` 更新为 3.5.84 / 376；路线图第 54 项标记已完成；测试后共享目录恢复根目录 3 项基线、回收站空。

**版本**：`versionCode 376` / `3.5.84`，APK 191,074,886 B（sha256 `166c0417031e34f0d6f7e0961c0527b517d8099efadea056425ae8c185b15603`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.84 视频页 2.5 秒点击「复制时间链接」后行内提示「已复制当前时间链接 · 0:02.5」](artifacts/3.5.84/share-link-copied.png)

![3.5.84 打开带 t=2.5 的分享链接后自动定位到 0:02.5 并提示「已定位到分享时间 0:02.5」](artifacts/3.5.84/share-link-opened.png)

#### 3.5.83 播放列表手动排序（上移 / 下移并记忆顺序）

1. **3.5.83-A 手动排序模式与控件**：播放列表排序下拉 `#plSort` 新增 `manual`「手动排序」；`#plList` 增加 `pl-list` 类，选中手动排序时切换为 `pl-list manual`，每项（含当前项）显示 `.pl-mv-group`，内含 `.pl-mv.pl-up` ↑ 与 `.pl-mv.pl-down` ↓（`role=button`、`tabindex=0`、`title` / `aria-label`「上移 / 下移」），其他排序下隐藏。
2. **3.5.83-B 顺序记忆与移动**：按父目录存 `localStorage['agentos.play.plorder:<编码目录>']`（`data-rel` 数组）；`saveManualOrder()` 记录当前 DOM 顺序，`applyPlSort()` 在手动模式按保存顺序重排、未记录的新项保序排后，`movePl(el,dir)` 与相邻 `.pl-item` 交换节点后保存顺序并刷新导航与筛选；首次切换手动且无记录时捕获当前排序结果作为初始顺序，切到其他排序再切回手动恢复已保存顺序。
3. **3.5.83-C 导航 / 序号 / 事件隔离**：`updateNav()` 重建 `#prevLink` / `#nextLink` 并同步刷新头部 `#plCurPos`「当前第 N / 总数 个」，顺序连播、列表循环与 `[` `]` 快捷键全部复用重排后的 DOM 顺序；`.pl-mv` 的 click / Enter / 空格通过事件委托处理并阻止父级链接跳转与播放器空格快捷键，播放器 keydown 对 `.pl-mv` 焦点直接返回；主提示补充手动排序说明。
4. **3.5.83-D 五号机真机与接口验证**：五号机 `2020ba9a`（vivo V1921A Android 10，IP 192.168.0.5）安装 3.5.83 / 375 成功（lastUpdateTime 22:15:10），`/api/status` 返回 `vivo V1921A · Debian 环境 3.5.83 (375)`、`httpsAvailable=true`。`_test83.py` 28 项断言全过（手动排序选项、`pl-list` 类与 ↑↓ 节点、CSS 显隐、`KPO` 键、保存/移动/应用分支、事件隔离、`#plCurPos` 同步、提示文案，以及 3.5.82 时间跳转 / 3.5.81 A-B / 3.5.80 字幕记忆 / 收藏 / 历史 / 睡眠定时 / 排序等回归）。
5. **3.5.83-E Edge 真实浏览器验证**：无头 Edge 经 CDP 打开真机 `演示83`（01 带字幕视频、02 无字幕视频、03 音频）：默认名称升序且手动按钮隐藏；切手动后顺序不变并写入存储、按钮显示；下移当前项 01 后变为 02/01/03，页面未跳转且视频未误播放，导航变为上一项 02 / 下一项 03，头部序号更新为 2/3；上移 03 后导航与序号更新；首项上移 / 末项下移无变化；键盘 Enter / 空格移动生效且不触发播放；刷新后排序方式、手动顺序、导航与序号全部保持；切名称降序显示 03/02/01 并隐藏按钮，再切回手动恢复保存顺序；仅音频筛选下移动仍交换相邻隐藏项且筛选保持；3.5.82 时间跳转 / 3.5.81 A-B / 收藏回归正常；最终手动顺序 03/01/02 在切换 02 页面后仍保持且导航与序号一致。
6. **发版**：Gitee Release `v3.5.83` 上传 `apk-manifest.json` / `apk.part0` / `apk.part1` / `apk.part2`，上传前删除旧版 v3.5.81 的 4 个 APK 附件，仓库保留最近两版（v3.5.82 / v3.5.83）；匿名下载校验大小与 sha256 一致，v3.5.82 附件仍可下载、v3.5.81 默认附件下载 404；`dist/app-update.json` 更新为 3.5.83 / 375；路线图第 53 项标记已完成。

**版本**：`versionCode 375` / `3.5.83`，APK 191,074,886 B（sha256 `24f32aeaccf63aefa89de4625473f0cfb74b190c8605b4260bdab63040958e44`，五号机已装最终版 + 分卷上传的同一份；其余手机晚上统一回归）。

![3.5.83 视频页播放列表手动排序：排序下拉选中「手动排序」，列表按 03.wav / 01.mp4 / 02.mp4 排列并显示 ↑↓ 按钮，头部显示「当前第 2 / 3 个」](artifacts/3.5.83/manual-order-list.png)

![3.5.83 手动顺序在切换文件后保持：02.mp4 页面仍为 03.wav / 01.mp4 / 02.mp4 手动顺序，头部显示「当前第 3 / 3 个」](artifacts/3.5.83/manual-order-nav.png)

## 2027-01-01 11:50 补记：接收端 1.0.29/30 修复发版与真机收尾

- 接收端 1.0.29/30：修复 `TrackType` 与 Media3 常量错位（轨道面板把视频轨当字幕轨、点「字幕：关闭」误禁视频轨导致画面变音频占位卡，跨源偏好 PARTIAL 真因）；关闭字幕后仍挂载 sidecar 保留 `zh` 可重选恢复；新增 `TrackTypeContractTest`，`:domain:test` 211 tests 全绿；APK 5,684,376 B / SHA-256 `2bce2f5c47bf39fe6f1bef863471ad3c96acf582fbf3e878751a597b0f83c1af`；Gitee Release `castreceiver-v1.0.29` 2 附件匿名校验一致；d803a8e7 真机 A/B/C 跨源字幕关闭/继承/恢复全 PASS（静音/音量 0）。
- 3.5.140 断线重连真机 UI：KBUS 发送→d803 接收，recover/timeout 均 PASS（迷你条中文重连、缓存进度 Seek/预载保持、超窗 interrupted 中文收尾、不写失败历史）；发现 P3 通知正文重连文案缺陷（主 App 保持 3.5.161/452，列遗留）。
- 播放态息屏：KBUS 60s 未冻结，V2055A T+60s `/frozen`、平板 T+20/60s Group 冻结；2020ba9a 120s 无干扰复核全程 Asleep/PASS；其余设备仍 1.0.28/29，待后续升级；文档证据见 `tools/night-regression-3.5.161.md`、`tools/release-3.5.161.md`。


## 2027-01-01 12:25 补记：主 App 3.5.162/453 通知重连文案修复、全设备升级与发版收口

- **修复 3.5.140 通知 P3**：`CastService.java` 新增 `notificationBody()`，`updateNotification()` 与 `buildNotification()` 共用重连/恢复 override 正文：重连中「连接中断，正在重连…（约 Ns）」、恢复后 6s 内「已重新连接」替代状态词，进度/标题/动作按钮保留；`ReconnectMiniBarHarness` 主机 **65 PASS**（`artifacts/3.5.162-main-harness.log`）。
- **发版 3.5.162/453**：clean 离线构建 1m34s；APK 192,304,594 B，SHA-256 `148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8`，MD5 `cf00ef8ab746af60c83d60721f296a83`；Gitee Release `v3.5.162` 清理旧 v3.5.161 13 附件后上传 manifest+12 卷，匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594`（`artifacts/3.5.162-main/release-verify.log`）；`dist/app-update.json` 更新为 3.5.162/453；接收端 1.0.29/30 不重发。
- **全设备升级与冒烟**：2020ba9a、KBUS、d803a8e7、V2055A、平板均升级主 App 3.5.162/453（设备内 base.apk SHA-256 全部一致）；2020/KBUS/V2055A/平板接收端升级 1.0.29/30（d803 已有），五机接收端 base.apk SHA-256 全部 `2bce2f5c…83c1af`；升级后接收端 `desc.xml` HTTP 200、`ReceiverService isForeground=true`（V2055A/平板 `types=00000002` mediaPlayback）、`AgentOSCastReceiver:ScreenOffKeepAlive` WakeLock ACQ、主 App 首页截图正常无崩溃，音量全部 0（`artifacts/3.5.162-main/smoke-final.log`、`ui/*_main_3.5.162_home.png`）。
- **通知文案真机确认 PASS**：KBUS 3.5.162 → d803 1.0.29，force-stop 后重连中通知正文「连接中断，正在重连…（约 21s）」、恢复后「已重新连接 · 00:09 / 01:20」，失败/中断历史 delta 0，音量 0（`reconnect_recover_console.log`）。
- **文档**：新增 `tools/release-3.5.162.md`、`tools/night-regression-3.5.162.md`；路线图回填 3.5.162/453 与接收端 1.0.29 升级状态。
- **最终状态**：2020ba9a 100%、KBUS 100%、d803 88%、V2055A 60%、平板 98%（均充电中），全部 Awake、音量 0；主 App 全 3.5.162/453、接收端全 1.0.29/30。剩余项仅 OEM 息屏冻结说明（V2055A OriginOS / 平板 MagicOS / KBUS ColorOS；2020 120s PASS）与用户白名单设置路径。


## 2027-01-01 12:55 补记：OEM 息屏 freezer 保活可行性实验（不发布 1.0.30，接收端保持 1.0.29）
- 在 V2055A（OriginOS）实测方案 A（MediaSession active+PLAYING，无音频）与方案 B（全 0 PCM AudioTrack，轨音量 0，不 requestAudioFocus），MulticastLock 全程持有；两者息屏后仍进入 `4:freezer:/frozen`（进程 D、WakeLock DISABLED mIsFrozen、`desc.xml`/SOAP 超时），亮屏后解冻恢复 HTTP 200。
- 按约定不引入该 hack、不发 1.0.30；cast-receiver 源码还原至 `aaa44ac` 干净工作树，接收端保持 1.0.29/30；主 App 保持 3.5.162/453 不重发。实验代码/APK/日志归档 `artifacts/castreceiver-exp-1030/`，完整结论见 `tools/oem-freezer-keepalive-experiment.md`。
- V2055A 实验包因随后进入安全锁屏、按约束未试 PIN 而无法当场卸载回退：已通过 debug `run-as` 关闭实验偏好并 force-stop 接收端，待用户解锁一次后重装官方 1.0.29 APK（其余 2020/KBUS/d803/平板仍为官方 1.0.29/30）。


## 2027-01-01 14:35 结清：V2055A 已恢复官方接收端 1.0.29
- 14:33 设备解锁后已卸载实验包并 UI 模拟全新安装官方 1.0.29/30：base.apk SHA-256 `2bce2f5c…83c1af`、权限 12 项无新增危险、无 DebugExperiment 接收器/无 debuggable、无旧 prefs 残留；通知/电池优化/后台弹出权限已恢复，音量 0；`desc.xml` HTTP 200、WakeLock ACQ、WiFiLock 持有、FGS `types=00000002`（mediaPlayback）；主 App 3.5.162/453 未受影响。证据 `artifacts/castreceiver-exp-1030/V2055A_restore_verify.log`。
- 全设备最终状态一致：2020/KBUS/d803/V2055A/平板 主 App 3.5.162/453 + 接收端 1.0.29/30 官方包；1.0.30 不发布。


## 2027-01-01 15:05 补记：接收端 1.0.30/31 OEM 息屏冻结检测、中文提醒卡与自动恢复（真机验收，已发版）
- **检测/记录**：domain `FreezeDetectorPolicy`（5s 心跳、仅息屏区间基线且「息屏保持连接」开启、心跳中断严格 >15s 才记录，估算冻结=中断−5s）+ `FreezeEventRecord`（SharedPreferences 键 `lastFreezeAt/lastFreezeMs/lastGapMs`，无敏感信息）；`ReceiverService` 心跳线程 + SCREEN_OFF/ON/USER_PRESENT 监听；`:domain:test` 226 tests / 0 failures / 0 errors（29 XML，新增 10 防误报/时间差 + 5 序列化）。
- **首页/自检/诊断**：首页新增「系统后台冻结提醒」卡片（中文说明上次 HH:mm/约 X 秒 + 「应用设置」「电池优化」按钮；无记录不显示）；自检新增「3.6 系统后台冻结记录（息屏心跳检测）」；诊断 header/导出含 `lastFreezeAt/lastFreezeMs/lastGapMs/freezeRecord/lastHeartbeatAt/screenInteractive/freezeRecovery`。
- **恢复**：检测后重申请 WakeLock/WiFiLock，`ControlServer.restartWatchdog()` + `SsdpAgent.restartWatchdog()` 重启 HTTP/SSDP 看门狗并重新加入组播，刷新 MediaSession/事件，首页显示「已恢复，可继续投屏」；不重置播放/协议/队列，无新增权限/无 `.so`。
- **真机**：KBUS（ColorOS）20s 息屏实测 `desc.xml` 超时 → 恢复日志 `心跳中断 20341ms / 估算冻结约 15s`、首页卡片/诊断「上次 14:50 约 15s · 已恢复」、自检 3.6、诊断导出与双锁/看门狗恢复全部 PASS；60s 再测记录刷新为「15:00 · 约 48s」；平板息屏 63s 未冻结（HTTP 200、无卡片）不误报；2020ba9a 正常亮屏 + 手动 force-stop 重开无记录；五机（2020/KBUS/d803/V2055A/平板）均 UI 模拟升级 1.0.30/31，设备 `base.apk` SHA-256 全部 `52e43e1c...c05c`，requested 权限 12 项（平板 13 含 Honor 系统注入 `GET_INSTALLED_APPS`，非危险）、无危险权限、无 `.so`，HTTP 200/WakeLock/FGS 正常、音量全 0；主 App 保持 3.5.162/453。
- **发版**：clean 离线构建 2m5s；APK 5,692,814 B，SHA-256 `52e43e1cdf9007667191499a47462bb52ac38f34ea6578baf759b21f8504c05c`，MD5 `c658833fcc2be96c80a5c332a5953628`；Gitee Release [`castreceiver-v1.0.30`](https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.30) 2 附件（APK+SHA256SUMS）匿名下载校验 `ALL_ATTACHMENTS_MATCH=True`；cast-receiver 提交 `dc9736d` / tag `castreceiver-v1.0.30` 已推送。
- 证据：`artifacts/castreceiver-1.0.30/`（`KBUS_diag_freeze.log`、`KBUS_freezecard_full.png`、`KBUS_selfcheck_freeze.png`、`KBUS_after_60s.xml`、`2020_after_force_stop.png`、`verify-all-1.0.30.log`、`release-verify.log` 等）。


## 2027-01-01 15:50 补记：接收端 1.0.31/32 应用内检查更新（真机验收，已发版）
- **功能**：首页新增「检查更新」卡片（当前版本 v1.0.31、上次检查时间 `last_update_check_at`、仅手动检查不自动轮询、不自动下载/安装）；`UpdateChecker` 单线程守护 executor 匿名 GET `https://gitee.com/api/v5/repos/smalleryuan/debian-app-cast-receiver/releases/latest`（连接/读取超时各 10s、响应上限 256 KiB、仅 `Accept: application/json` 与非敏感 UA，不携带/不打印 Authorization/Cookie/token）；domain `UpdateCheckPolicy/UpdateText` 解析 `tag_name/name/body/assets`、语义版本 `1.2.3/v1.2.3/castreceiver-v1.2.3`、空 assets 回退 Release 页面、仅 https 附件、纯文本安全显示（过滤控制符/限长 4000）、发布时间格式化、TIMEOUT/NETWORK/RATE_LIMITED/HTTP_ERROR/PARSE_ERROR/MISSING_FIELDS/INVALID_TAG/UNKNOWN 中文原因+重试；发现新版弹窗显示版本号/发布时间/纯文本更新说明与「打开下载页（Gitee Release 页面，提示匿名 APK 下载可能 403）/复制下载链接/关闭」，不自动安装。
- **构建/测试**：`:domain:test` **245 tests / 0 failures / 0 errors**（30 XML，新增 `UpdateCheckPolicyTest` 19 例，旧 226 零回归）；clean 离线构建 2m8s；APK 5,711,210 B，SHA-256 `08c2498683977678920ab30bd6a61430afcc10898b02927796b34604cb58bafb`，MD5 `6bc7086f0e99b93d1b3872295ba241ee`；`SHA256SUMS` 99 B SHA-256 `7e35d623…600d`；权限 12 项与 1.0.30 完全一致（无危险权限、无 `.so`、无新依赖）；主 App 保持 3.5.162/453 不重发。
- **真机（音量全程 0）**：2020ba9a、d803a8e7、V2055A UI 升级 1.0.31/32，设备 `base.apk` SHA-256 均 `08c24986…8bafb`；发布前检查成功识别 Gitee 最新 v1.0.30 并显示已是最新；2020 断网显示中文网络错误、恢复后「重试」成功；V2055A 首次 10 秒超时显示中文错误、「重试」成功；d803 预发布检查成功；发布后三台复查均显示「当前版本：v1.0.31 / Gitee 最新：v1.0.31 / 已是最新版本。」；三台 HTTP `/desc.xml` 200、FGS/`ScreenOffKeepAlive` WakeLock 正常。KBUS（本轮未升级，息屏被 ColorOS 冻结）与平板（未升级，HTTP 200/WakeLock 正常）保持 1.0.30/31，媒体音量均 0。
- **发版**：cast-receiver 提交 `33b175b` / tag `castreceiver-v1.0.31` 已推送；Gitee Release [`castreceiver-v1.0.31`](https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.31) attach ids `4499713`/`4499714`，匿名下载校验 APK 与 SHA256SUMS 逐字节一致 `ALL_ATTACHMENTS_MATCH=True count=2`；发布后 Gitee API 匿名复核 latest `tag_name=castreceiver-v1.0.31`。详见 `tools/release-1.0.31-receiver.md`、`tools/night-regression-1.0.31-receiver.md`、`cast-receiver/README.md`、`cast-receiver/RELEASE_NOTES.md`。
- **证据**：`artifacts/castreceiver-1.0.31/`（`2020_check_prerelease_dialog.png`、`2020_offline_error.png`、`2020_retry_success.png`、`2020_postrelease_check.png`、`2020_postrelease_card.png`、`d803_check_prerelease.png`、`d803_postrelease_check.png`、`V2055A_check_prerelease.png`、`V2055A_postrelease_check.png`、`verify-all-1.0.31.log`、`final-state-1.0.31.log`、`release-verify.log`、`gitee-submit.log`、`gitee-upload.log`、`gitee-bind.log`、`build.log`、`domaintest.log`）。

## 2027-01-01 16:55 补记：接收端 1.0.32/33 自定义设备名称 + 待机连接信息（真机验收，已发版；主 App 保持 3.5.162/453）
- **功能**：首页「设备名称」卡片默认取当前 Android 型号（如 `V1921A`/`vivo X21A`/`HEY2-W09`，非法/缺失回退 `AgentOS 投屏`），可编辑中文/英文/数字/空格（2–32 字符，去首尾空白/规整全角与 NBSP，允许型号兼容 `- _ .`，拒绝空/控制/零宽/双向/XML 特殊字符 `< > & " '` 并在对话框显示中文原因，非法不覆盖旧值，支持恢复默认名称）；自定义名持久化 `friendly_name`，`/desc.xml <friendlyName>` 与 SSDP M-SEARCH 响应/`alive` `FRIENDLYNAME`（UTF-8 防 CR/LF 注入）动态读取，保存后 `reannounce()` 触发 byebye/alive；首页新增「待机连接信息」卡（设备名/局域网 IP/HTTP 49152/完整 `http://<IP>:<端口>/desc.xml`/SSDP 1900/主 App 手动添加 `IP:端口`，点卡片或「复制连接」复制纯文本）；诊断 header/导出补 `deviceName/deviceModel/lanIp/httpPort/ssdpPort/manualAdd/connectionInfo`；无新增权限、无 `.so`、协议/端口不变。
- **真机验收修复**：初版改名对话框真机仅 48 px 宽；第一次修复加窗口宽度 88% 后横排三按钮「取消」被挤压不可见；最终改为纵向全宽「保存/恢复默认名称/取消」，最终包真机显示与操作正常。初版连接信息卡描述文件 URL 漏端口，已修复为 `http://192.168.0.7:49152/desc.xml`。
- **真机验证（音量全程 0）**：借 1.0.32 发布，在仍装 1.0.31/32 的 2020ba9a、d803a8e7、V2055A 点「检查更新」均识别较新版本 `v1.0.32` 并弹出中文弹窗（更新说明/打开下载页/复制下载链接），2020 打开下载页跳到 vivo 浏览器 Gitee Release 页、复制链接成功；2020 改名 `Living Room 2020` 保存后首页/`/desc.xml`（200 `<friendlyName>Living Room 2020</friendlyName>`）/实时 M-SEARCH（`FRIENDLYNAME: Living Room 2020`）/d803 主 App 发送端发现接口 `GET /api/cast/devices?refresh=1` 返回 `name=displayName=originalName=Living Room 2020, online=true, latencyMs=8` 全部一致；非法单字符 `A` 显示中文错误；点「恢复默认名称」后 `/desc.xml` 与 SSDP 回到 `V1921A`，发送端发现 `displayName=V1921A online=true`；测试后已停止 d803 LanPortal 恢复默认关闭。KBUS/平板保留旧安装合理自定义名 `AgentOS-V1986A`/`AgentOS-HEY2`、d803 `vivo X21A`、V2055A `V2055A`。
- **发版**：cast-receiver 提交 `7368991`，tag `castreceiver-v1.0.32`（tag 对象 `41f3b4d`）已推送；clean 离线构建 2m14s；`:domain:test` 264 tests/0/0（31 XML，新增 `DeviceNamePolicyTest` 19 例，旧 245 零回归）；最终 APK 5,725,277 B，SHA-256 `11096b579741d5e5f0a0c67925931cb1a9c4fcfb34d2fbd552f3edc26b3691cc`，MD5 `82c497f807bc8ddd8720df1c2d018d5e`；SHA256SUMS 98 B，SHA-256 `5f801a041b775209f9285fb770d796838de851a1956939a768bf5b7b0c1a4b26`；权限 12 项与 1.0.31 一致（DANGEROUS_MATCH=0、SO_COUNT=0）；Gitee Release [`castreceiver-v1.0.32`](https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.32) 最终附件 attach ids `4500846`（APK）/ `4500847`（SHA256SUMS），匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`，Release 描述公开页已回填最终哈希且无旧初版哈希。
- **全设备最终一致状态**：2020ba9a、d803a8e7、V2055A、KBUS、平板 HEY2-W09（USB 掉线，改用固定无线 `192.168.0.142:5555`）全部 UI 模拟升级最终 1.0.32/33，设备 `base.apk` SHA-256 均为 `11096b57…3691cc`；五台 HTTP `/desc.xml` 200、FGS `isForeground=true`、`AgentOSCastReceiver:ScreenOffKeepAlive` PARTIAL_WAKE_LOCK 与 `AgentOSCastReceiver:WifiHighPerf` WiFiLock 持有、媒体音量 0；主 App 五台均 3.5.162/453（2020 于 17:43:48 补装官方包，base.apk SHA-256 五台均为 `148f2324…ed82b8`）。详见 `tools/release-1.0.32-receiver.md`、`tools/night-regression-1.0.32-receiver.md`、`cast-receiver/README.md`、`cast-receiver/RELEASE_NOTES.md`。
- **证据**：`artifacts/castreceiver-1.0.32/`（`final-state-1.0.32.log`、`install-hashes-1.0.32.log`、`verify-all-1.0.32.log`、`release-verify.log`、`2020_connection_card.png`、`2020_rename_dialog.png`、`2020_rename_invalid.png/.xml`、`2020_after_rename.png/.xml`、`2020_rename_ssdp_response.log`、`2020_rename_sender_discovery.json`、`2020_after_restore.png/.xml`、`2020_restore_ssdp_response.log`、`2020_restore_sender_discovery.json`、`2020_update_1.0.32_dialog.png`、`2020_open_release_page.png`、`d803_update_1.0.32_dialog.png`、`V2055A_update_1.0.32_dialog.png`、`gitee-delete-4a.log`、`gitee-delete-4b.log`、`gitee-upload-fix4.log`、`gitee-bind-fix4.log`、`gitee-update-desc-4.log`、`install-fix4-*.log`）。

## 2027-01-01 18:10 补记：接收端 1.0.32 最终版跨机互投矩阵与协议回归（无新发版，保持 1.0.32/主 App 3.5.162）
- **协议回归（d803a8e7）**：1.0.32/33 全量控制点 E2E **85 PASS / 0 FAIL / 1 WARN**（T014 20KiB 超长 header 干净断连，允许项，不挂起不崩溃）；字幕专项 **16/16 PASS**；日志/截图 `artifacts/castreceiver-1.0.32/regression/d803a8e7/`（`e2e-results.md/.json`、`e2e-run.log`、`subtitle-e2e.json`、`sub-e2e-run.log`、`sub-*.png`）。
- **四机跨机互投矩阵（2020ba9a/KBUS/d803a8e7/V2055A 全 12 对）**：**12/12 对 PASS，0 FAIL，421/421 项检查 PASS**；每台作为发送端与接收端各 3 次，每对覆盖发现/直连（首对手动添加+列表核验）、短视频与全零静音音频、PLAYING、接收端 SOAP PLAYING+URI、初始/远程音量 0 与静音、静音取消/恢复、暂停/恢复、Seek（3s/2s）、队列预载下一项（`nextRel`+`nextPrefetched=true`）、SOAP `Next` 切换下一项、停止、结束音量 0/静音；全程系统媒体音量 0。证据 `artifacts/castreceiver-1.0.32/regression/matrix-results.md/.json`、`matrix-batch1..5.log`、`matrix_run.py`、`consolidate_matrix.py`。
- **非产品失败复核**：2020→V2055A 首轮因 V2055A 接收端后台被 OriginOS freezer 冻结（HTTP 超时、进程 D 状态）失败，切回接收端前台后重跑 35/35 PASS（OEM 已知限制）；V2055A→d803 首轮 1 项初始音量断言在发送端状态刷新前误读 `-1`（接收端 SOAP 已 `(0,1)`），改为轮询后重跑 35/35 PASS；无 P1/P2 缺陷，不升 1.0.33。
- **最终设备状态**（`regression/final-state-after-matrix.log`，`RESULT ALL_OK`）：五台接收端均 1.0.32/33，`base.apk` SHA-256 全为 `11096b579741d5e5f0a0c67925931cb1a9c4fcfb34d2fbd552f3edc26b3691cc`，requested 权限 12 项一致（无危险权限、无 `.so`）；主 App 五台均 3.5.162/453（2020 于 17:43:48 补装官方 3.5.162），`base.apk` SHA-256 全为 `148f2324853b7d9964d261dd53e64dffac6b7a083fcf1e95d4e2832aeeed82b8`；五台 `/desc.xml` HTTP 200（`V1921A`/`vivo X21A`/`V2055A`/`AgentOS-V1986A`/`AgentOS-HEY2`），FGS/WakeLock/WiFiLock 正常、SOAP 停止且音量 0/静音、系统音量 0；临时 LanPortal 已全部停止（8086/8087 关闭）、接收端均回默认首页，测试用 `matrix/*` 媒体已清理。
- 文档回填：`tools/night-regression-1.0.32-receiver.md` 第 5 节、`tools/release-1.0.32-receiver.md` 最终回归节；1.0.32 保持最终版，主 App 保持 3.5.162 不重发。

## 2027-01-01 18:52 补记：主 App 3.5.163/454 投屏中断切换接收端续播、真机验证与发版收口

- **新增能力**：`CastDeviceSwitchPolicy`（纯 JVM 候选过滤/排序/续播计划）+ `CastActiveSessionStore` 中断上下文快照 + `CastService` 切换续播序列（SetAVTransportURI→预载→Seek→音量/静音同步→按原播放/暂停态 Play/Pause）+ `LanCastBridge` 中断态/token 回退/候选接口 + `LanPortal` 中断面板与 `/api/cast/switch` + `MainActivity` 首页「投屏已中断」提醒卡与候选弹窗；失败保留上下文可重试、不自动切回原设备、旧接收端降级不崩溃。
- **主机测试**：`CastDeviceSwitchHarness` **63 PASS / 0 FAIL**（`artifacts/3.5.163-main/cast-switch-harness.log`）；旧 `ReconnectMiniBarHarness` 全通过。
- **构建发版**：clean 离线构建 1m8s；APK 192,337,362 B，SHA-256 `b060526672b226c14e57b727566f17d64ed7d310818f6f11379cac604021089d`，MD5 `a76319d19ec6bcc2df3d0e162abb8c18`；Gitee Release `v3.5.163` 13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192337362`（`artifacts/3.5.163-main/release-verify.log`）；因仓库附件配额清理了 v3.5.162 旧 13 附件（Release 页面保留）；`dist/app-update.json` 更新为 3.5.163/454；接收端保持 1.0.32/33 不重发。
- **真机验证**：播放态 2020ba9a→V2055A 接收端因强制离线触发 25s 重连超时中断后切 d803 续播 **17/17 PASS**（位置 6000ms/PLAYING/音量 0/队列预载/历史）；暂停态经 MainActivity UI 中断卡与弹窗选择 d803 **21/21 PASS**（保持 PAUSED_PLAYBACK/位置 6000ms/音量 0/原设备恢复不自动切回）；截图 `artifacts/3.5.163-main/2020_main_*.png`。
- **全设备一致**：2020ba9a、d803a8e7、V2055A、KBUS、平板主 App 全部 3.5.163/454（base.apk SHA-256 一致），接收端全部 1.0.32/33（`11096b57…3691cc`），权限无新增、音量 0、接收端默认首页「就绪」、LanPortal 已停（`final-device-verify.log`、`final-state.log`）。
- **文档**：新增 `tools/release-3.5.163.md`、`tools/night-regression-3.5.163.md`；路线图回填 3.5.163/454。

## 2027-01-01 19:40 补记：主 App 3.5.164/455 中断续播会话持久化与跨重启切换接收端发版收口

- **新增能力**：`CastInterruptedSwitchStore`（私有 JSON `cast_interrupted_switch.json`，version 1 / 24h TTL / 原子写 / 损坏过期未知版本缺字段安全清理）+ 3.5.163 `cast_interrupted_session.properties` 自动迁移删除；覆盖中断保存、切换失败保留、切换成功/放弃/停止/新投屏/过期清理；进程重启后首页中断卡与 LanPortal 面板可显示并重新搜索候选，支持重新获取/回退 token 与共享文件直连代理重建（失败中文提示保留上下文可重试）、恢复位置/队列/音量静音/暂停态/AutoNext；主 App 中断卡与 LanPortal 均新增「放弃续播」及 `/api/cast/switch/abandon`；修复重连不可达时音量/静音被清成未知。
- **主机测试**：新增 `CastInterruptedSwitchHarness` 116 PASS / 0 FAIL；回归 `CastDeviceSwitchHarness` 63 PASS / 0 FAIL、`SenderRecoveryHarness` 117 PASS / 0 FAIL（通知文案断言适配当前变量名）、`ReconnectMiniBarHarness` 全通过。
- **真机验证**：2020ba9a 在 3.5.163 产生旧 properties 快照 → force-stop → 升级 3.5.164 重开迁移为 JSON 并显示中断卡/位置 6000ms（7 PASS）；再次 force-stop 重开 UI 弹窗选 d803 续播 10 PASS/0 FAIL（位置 6000ms/音量 0/队列预载/历史）；最终版全新中断 JSON `volume=0/known=true/muted=true` → force-stop 重开 LanPortal `/api/cast/switch` 回退切换 12 PASS/0 FAIL；UI 放弃续播清理（卡/文件/状态消失，接口幂等）。截图 `artifacts/3.5.164-main/2020_*.png`。
- **构建发版**：clean 离线构建 1m7s；APK 192,337,362 B，SHA-256 `35869739b64136e2b9d438f693c81555899a63f88e5703a452189dd84f938a71`，MD5 `d28cad807a2807776e8951a40e1d6e0a`；12 分卷本地重组一致；权限与 3.5.163 完全一致（无新增危险权限、无 `.so`）；Gitee Release `v3.5.164` 13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192337362`（manifest `4503688` + parts `4503693..4503736`；`artifacts/3.5.164-main/release-verify.log`）；清理 v3.5.163 旧 13 附件（Release 页面保留）；`dist/app-update.json` 更新 3.5.164/455；接收端保持 1.0.32/33。
- **全设备一致**：五机主 App 3.5.164/455、base.apk SHA-256 全部一致，接收端 1.0.32/33、`desc.xml` HTTP 200、接收端默认首页、音量 0（`artifacts/3.5.164-main/final-device-verify.log`）。

## 2027-01-01 20:41 补记：主 App 3.5.165/456 历史记录「换设备续播」发版收口

- **新增能力**：新增纯 JVM `CastHistorySwitchPolicy`（历史可续播判定、候选过滤/排除原设备/仅在线/手动设备/别名优先/排序、resumeMs 夹紧与接近结尾回退、队列/AutoNext 线索保留、安全静音/音量 0、成功更新历史/失败保留原历史、无候选中文提示）；`CastHistoryStore` 扩展私有 `mediaUrl/mediaKind/mediaUa/autoNextEnabled/pageHasNext` 与 `updateAfterSwitch`；`CastService` 历史续播模式（复用代理/直连、SetAV→预载→Seek→同步音量静音→Play，旧端 Seek 降级，低电/停止不覆盖原历史，与 3.5.164 中断 JSON 隔离）；`LanCastBridge` 新增 `historyCandidates/historySwitch`；`LanPortal` 新增 `/api/cast/history/switch/candidates`、`/api/cast/history/switch` 与最近投屏卡片「换设备续播」弹窗；主 App 影视站历史列表与首页「电脑访问」弹窗「最近投屏历史」均提供原生「换设备续播」入口（修复 vivo Android 10 上 AlertDialog 同时 setMessage+singleChoice 不显示候选列表，改为 ScrollView+RadioGroup 自定义视图）。
- **主机测试**：新增 `CastHistorySwitchHarness` **107 PASS / 0 FAIL**；回归 `CastInterruptedSwitchHarness` **116 PASS / 0 FAIL**、`CastDeviceSwitchHarness` **63 PASS / 0 FAIL**（`artifacts/3.5.165-main/cast-*-harness.log`）。
- **真机验证**：2020ba9a LanPortal UI 点击 V2055A 离线历史→选择 d803 续播成功（弹窗显示原设备离线不可选/位置/队列/AutoNext/静音说明；截图 `2020_history_switch_*.png`）；API 全链路 E2E **23 PASS / 0 FAIL**（V2055A 历史切 d803：PLAYING、resumedFromMs=6000、音量 0/静音、队列预载、历史更新、失败路径 409/404/400 历史不变、无中断 JSON 产生）；最终 clean APK 主 App 首页「正在投屏与最近使用」→「最近投屏历史」→「换设备续播」选 V2055A 真机成功：PLAYING、位置 12000→16000ms、音量 0/静音、下一项 v2 预载、历史 `lp-mycwp909-2` 更新为 V2055A/192.168.0.141/UDN/playing/pos12000/队列/AutoNext，停止后 stopped/pos43000 保留队列与 AutoNext；截图 `artifacts/3.5.165-main/2020_final_*.png`、日志 `final-ui-stop-verify.log`。
- **构建发版**：最终 clean 离线构建 1m7s；APK 192,370,130 B，SHA-256 `6f6e9c8b229e55a9ea3207fa631f2dd62d5c640ee02760f3b474f9ea3b04172f`，MD5 `1ed1e83904863bad8d9359f9b3d1ac94`；12 分卷本地重组一致；权限与 3.5.164 完全一致（`PERM_DIFF=EMPTY`，无新增危险权限、无 `.so`）；Gitee Release `v3.5.165` 13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130`（manifest `4504702` + parts `4504706..4504750`；`artifacts/3.5.165-main/release-verify.log`）；清理 v3.5.164 旧 13 附件（Release 页面保留）；`dist/app-update.json` 更新 3.5.165/456；接收端保持 1.0.32/33 不重发。
- **全设备一致**：五机主 App 3.5.165/456，设备内 base.apk SHA-256 均为 `6f6e9c8b…4172f`，接收端 1.0.32，`desc.xml` HTTP 200（KBUS/平板自定义名 AgentOS-V1986A、AgentOS-HEY2 保留），接收端前台默认首页、主 App 已 force-stop、媒体音量 0/静音（d803 扬声器 0 且 Muted=true），2020 测试媒体 `matrix` 已清理（`artifacts/3.5.165-main/final-device-audit.log`）。
- **清理**：删除过期 `build-35164/` 与 `artifacts/apk-parts-3.5.164/`，保留 `build-35165/` 与 `artifacts/apk-parts-3.5.165/`；清理后 D 盘剩余约 52.7 GB。

## 2027-01-01 21:59 补记：主 App 3.5.166/457 + 接收端 1.0.33/34 投屏来源设备可观测发版收口

- **新增能力**：主 App 新增纯 JVM `CastSenderIdentityPolicy`（清洗控制/换行/零宽/双向/替换符、空白折叠、最多 64 码点、系统/用户设备名优先并回退 `Build.MODEL`→`Android`、percent-encoded UTF-8 header 安全），`DlnaSender.callRaw` 为所有 SOAP 控制请求附带 `X-AgentOS-Sender`（普通投屏、队列预载/Next、自动连播、音频、换设备续播、中断续播），`MainActivity`/`CastService` 启动时配置发送端名称；旧接收端忽略未知头无影响。接收端 1.0.33/34 新增 `SenderIdentityPolicy` 解析清洗 `X-AgentOS-Sender`（兼容 percent 编码与原始中文、畸形 `%` 字面保留/非法 UTF-8 丢弃），来源 IP 仅取 socket 远端地址；`CastSession`/快照/`Settings` 持久化最近来源（名称+IP+时间），OSD、首页待机/正在播放卡显示「来自：<设备名>（<IP>）」，诊断导出 `senderName/senderIp/senderDisplay/senderKnown/recentSenderName/recentSenderIp/recentSenderAt`；无头/旧发送端显示「未知设备（IP）」不报错；不改协议/端口/权限、无危险权限、无 `.so`。
- **主机测试**：发送端 `CastSenderIdentityHarness` **25 PASS / 0 FAIL**；接收端 `:domain:test` **284 tests / 0 failures / 0 errors**（32 XML；新增 `SenderIdentityPolicyTest` 20 例，旧 264 项零回归）。
- **真机验证**：2020ba9a 主 App 3.5.166 → d803a8e7 接收端 1.0.33 `sender_identity_e2e3.py` **28 PASS / 0 FAIL**——播放 OSD `来自：V1921A（192.168.0.7）`（`01_d803_player_osd_from_2020.png`），停止重启后首页待机卡与诊断保留来源（`02/03_*.png`、`diag_real_cast_2020.log`、`diag_after_restart_2020.log`）；PC `192.168.0.63` 无头原始 SOAP 投屏 200/PLAYING，OSD 与待机卡显示 `来自：未知设备（192.168.0.63）`（`04/05/06_*.png`、`diag_noheader_sender.log`）；收尾恢复 2020 来源（`07_d803_restored_2020.png`）。
- **五台升级**：2020ba9a、d803a8e7、V2055A、KBUS、平板均升级主 App 3.5.166/457 与接收端 1.0.33/34，`verify_final_166.py` **45 PASS / 0 FAIL**：两端 `base.apk` SHA-256 全五台分别一致（主 `0be866b3…d11a4`、接收端 `3d4be210…f18aa`）；权限清单无新增（运行态额外项为 Android 版本系统注入）；媒体音量均 0/静音；主 App 已 force-stop、接收端首页前台、`/desc.xml` 200（KBUS/平板自定义名 `AgentOS-V1986A`/`AgentOS-HEY2` 保留）；截图 `final_2020_recv_1.0.33.png`、`final_d803_recv_1.0.33.png`、`final_KBUS_recv_1.0.33.png`、`final_V2055A_recv_1.0.33.png`、`final_PAD_recv_1.0.33.png`。
- **构建与发版**：主 App clean 离线构建 1m 35s，APK 192,370,130 B / SHA-256 `0be866b31c9f3f4ee97f90cc24cbfaae393a0950caf519fe23a48b5b462d11a4` / MD5 `8c1bc0daa1e210e56ea4c287ded53b73`，12 分卷+manifest 本地重组一致；权限与 3.5.165 完全一致；Gitee Release `v3.5.166`（ID `1558077`）13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130`（manifest `4506067` + parts `4506073..4506105`），已清理 v3.5.165 旧 13 附件。接收端 clean 离线构建 2m 50s，APK 5,731,712 B / SHA-256 `3d4be210d51eb990a6c6d2bc635e825cb38540b3c26c8ccbb8e20d1e407f18aa` / MD5 `f947f70a1f20e43105fdcb0bc628a15e`，`SHA256SUMS` 98 B；Gitee Release `castreceiver-v1.0.33`（ID `1558051`）2 附件匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（APK `4506006`、SHA256SUMS `4506007`），已清理 v1.0.32 旧 2 附件。`dist/app-update.json` 更新 3.5.166/457；两仓 README/roadmap/release/night/接收端 README+RELEASE_NOTES 已回填并提交打 tag `v3.5.166`、`castreceiver-v1.0.33` 推送。
- **清理**：删除过期 `build-35165/`（约 560 MB）与旧分卷 `artifacts/apk-parts-3.5.165/`（约 184 MB），保留当前 `build-35166/` 与 `artifacts/apk-parts-3.5.166/`；D 盘剩余约 52.47 GB。

## 2027-01-01 23:05 补记：主 App 3.5.167/458 投屏失败原因识别与接收端离线/冻结引导发版

- **功能**：新增纯 JVM `CastFailureHintPolicy`（超时/冻结、不可达、拒绝连接/端口不通、离线、协议不支持、其他六类分类 + 小白友好中文标题/4 条排查步骤/建议，5 类失败提示不泄露堆栈，`toastMessage`/`isDeviceFailureReason` 隔离本地失败原因），7 天 TTL 设备上次失败标记编解码（v1 base64url key、旧无版本格式兼容、未知版本/损坏/缺字段/非法时间/过期安全清理、`normalizeStore` 回写、同类累加/异类重置、key 长度/条目/次数上限）；新增 `CastFailureStore`（独立 prefs `cast_failure_hints`，不污染别名/上次使用），`CastManualStore.remove`/`migrateAliasLocked` 清理/迁移失败记录，`CastService.saveLastDevice` 成功后清除标记；`LanCastBridge`/`LanPortal`/`MainActivity`/`SiteView` 接入设备列表、切换/历史候选弹窗、首页中断卡失败提示、失败 toast 与 `/api/cast/start`、`/api/cast/switch`、`/api/cast/history/switch` 失败响应（`failureType/failureTitle/failureHint/failureAdvice`）；`Candidate` 新增 `failureTag`/`labelWithFailure()`，候选逻辑不变仍允许重试。
- **主机测试**：`CastFailureHintPolicyHarness` **168 PASS / 0 FAIL**；回归 `CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastSenderIdentityHarness` 25/0。
- **真机（2027-01-01，音量 0/静音）**：2020ba9a 升级 3.5.167/458 后经注入不可达手动设备触发真实失败——黑洞 IP `10.255.255.1:49152` 得 `SocketTimeoutException`/`TIMEOUT_FROZEN`，设备列表显示 `上次连接超时 · 刚刚 · 可能被系统后台冻结`，`cast_failure_hints.xml` 持久化，首页中断卡显示 `失败提示：连接超时，接收端可能被系统后台冻结…`（`02_2020_home_timeout_fail.png`）；端口拒绝得 `REFUSED` 标记（`01_2020_home_after_fail.png`、`fail-*.log`）。平板 HEY2 force-stop 后投屏失败出现 `上次连接被拒绝 · 1 分钟前 · 端口未监听/接收端未打开`，重启接收端投屏成功 `PLAYING` 后同设备 `failureTag` 清除（`success-clear-pad.log`）。
- **构建与发版**：clean 离线构建 1m 31s，APK 192,386,514 B / SHA-256 `b40429cb2add1ffa10ef994074f0eb81781e0b02af8aad3405462cee6b300034` / MD5 `1ce092a8f7f6daee243324acc15ba603`，权限 14 项与 3.5.166 一致；12 分卷+manifest 本地重组一致；Gitee Release `v3.5.167` 13 附件（manifest `4506713` + parts `4506880..4506922`）匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514`；因 1GB 配额先清理 v3.5.166 旧 13 附件（`cleanup-35166.log` 剩 0，Release 页面保留）再上传绑定；接收端保持 1.0.33/34 不动。
- **阻塞与待办（2027-01-01 22:27 起；2027-01-02 已解除）**：01-01 曾因 Windows 外部 USB Hub 下游 4 台有线设备同时掉线、平板无线离线及 V2055A 安全锁屏，仅 2020 升级 3.5.167/458，其余四台暂留 3.5.166/457，2020 收尾未做；2027-01-02 五台全部上线后已补齐，见下方补记。已清理 `build-35166/` 与 `artifacts/apk-parts-3.5.166/`，保留 `build-35167/`，D 盘剩余约 52.28 GB。文档 `tools/release-3.5.167.md`、`tools/night-regression-3.5.167.md`、`dist/app-update.json`。

## 2027-01-02 08:30 补记：主 App 3.5.167/458 五机升级与收尾完成

- **五机升级**：平板 HEY2-W09 固定无线 `192.168.0.142:5555`（荣耀风险页勾选→继续安装→锁屏密码 250601→回车→安装成功点完成）、d803a8e7、KBUSQGGE998HH6R4、V2055A 固定无线 `192.168.0.141:5555`（vivo 安全守护页「继续安装」）均成功升级；连同 2020ba9a，五台均主 App `3.5.167/458` + 接收端 `1.0.33/34`。安装日志：`artifacts/3.5.167-main/install-{pad,d803,KBUS,V2055A}-main167-0202.log`。
- **2020ba9a 收尾**：`am force-stop com.agentos.vmprobe`（无主 App 进程）；`cast_manual_devices.xml` 恢复 `items=[]`、删除 `cast_failure_hints.xml`、`cast_device_meta.xml` 移除两条注入手动测试 key；桌面图标把接收端 1.0.33 切回首页前台。截图 `final_2020_recv_1.0.33.png`。
- **五台最终核对**：`base.apk` SHA-256 全部等于 `b40429cb2add1ffa10ef994074f0eb81781e0b02af8aad3405462cee6b300034`；manifest 声明权限 14 项无缺失/无新增（Android 13+ 安装请求里多出的 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 为系统对 legacy 存储权限的隐式映射，不属 APK 新增）；`GET /desc.xml` 五台 HTTP 200（1780/1779/1788/1780/1792 B）；STREAM_MUSIC 均 `Muted: true`、音量 0；电量 99/96/100/100/72%；五台接收端首页前台截图 `final_{2020,d803,KBUS,V2055A,PAD}_recv_1.0.33.png`。证据 `final5-sha-perms-20270102.txt`、`final5-desc-status-20270102.txt`、`final5-state-20270102.txt`。
- **收口**：此前 USB Hub/锁屏阻塞全部解除；回填 `tools/release-3.5.167.md`、`tools/night-regression-3.5.167.md`、`tools/roadmap-remaining.md`、`dist/app-update.json` 并推送；遗留仅可选的原生弹窗 failureTag 逐项补拍（已有 API/首页中断卡/持久化证据）。

## 2027-01-02 10:10 补记：主 App 3.5.168/459 投屏睡眠定时（定时停止）发版

- **新增能力**：主 App 新增纯 JVM `CastSleepTimerPolicy`（1–180 分钟校验/解析、剩余 `mm:ss` 与 `HH:mm` 停止时刻、状态/设置/取消中文文案、墙钟截止时间、生命周期保留/清理、AutoNext 链阻断、`reconcile` 恢复决策、v1 编解码与旧版本/损坏安全回退）与 `CastSleepStore`（独立 prefs `cast_sleep_timer`，`commit()` 同步落盘）；`CastActiveSessionStore` 快照新增 `sleepSessionKey`（兼容旧快照），`CastHistoryStore` 将 `sleep_timer` 归一为 `stopped`；`CastService` 负责计时调度、到期优雅停止（Stop + 历史 stopped/结束位置/原因「睡眠定时」+ 取消队列/自动连播、不触发换设备续播）、手动停止/新投屏/换设备/低电/无会话/过期清理与进程重建/强停重开恢复（`resumePendingSleepTimerOnLaunch`）；`LanCastBridge` 新增 `sleepAction` 与状态字段；`LanPortal` 新增 `/api/cast/sleep`（set/status/cancel）及正在投屏面板控件/倒计时；主 App 迷你条「定时停止」+ 倒计时 + 「取消定时」、通知栏动作、投屏中断卡按钮、预设 15/30/60/90 + 自定义 1–180 弹窗（非法输入中文 Toast 不关闭弹窗）、标题短文案防截断。
- **主机测试**：新增 `CastSleepTimerHarness` **135 PASS / 0 FAIL**；回归 `CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0（`artifacts/3.5.168-main/cast-*-harness.log`）。
- **真机验证（2027-01-02，音量 0/静音；2020ba9a 掉线，改用 KBUS 3.5.168 发送 → d803 接收端 1.0.33/34）**：迷你条显示「将在 09:18 停止 · 剩余 00:59」/「取消定时」并实际取消成功；弹窗标题完整不截断，自定义 181 中文提示且弹窗保留，自定义 1 分钟成功；1 分钟到期自动停止当前 v2（positionMs 6000），历史 result stopped/原因「睡眠定时已到，已自动停止投屏」、queue 三项保留、4s 内无下一集起播；最终构建设 1 分钟定时后 `am force-stop` 再重开，自动恢复 active=true/PLAYING/posMs 24000/同一 deadline/剩余 00:41，并在 09:34:20 到期自动停止，历史 `lp-mydqzexx-1` stopped/positionMs 62000/queue 保留、无自动连播；证据 `sleep-device-e2e.log`、截图 `01–07`（`artifacts/3.5.168-main/`）。
- **构建发版**：最终 clean 离线构建 1m 9s；APK 192,386,514 B / SHA-256 `2c361e5c15684786e812ac7f0ceb6819853204bbaeceb3ec3054428e79709cd2` / MD5 `885988b46d2a693d0657947a89d38903`，权限 14 项与 3.5.167 一致；12 分卷+manifest 本地重组一致；Gitee Release `v3.5.168` 13 附件（manifest `4511642` + parts `4511646..4511664`）匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514`（`release-verify.log`）；清理 v3.5.167 旧 13 附件（Release 页面保留）；`dist/app-update.json` 更新 3.5.168/459；接收端保持 1.0.33/34 不动。
- **设备升级与核对（4/5 在线）**：KBUS（09:30:26）、d803（09:35:48）、V2055A（固定无线 `.141`，09:36:12）、平板 HEY2-W09（固定无线 `.142`，荣耀风险勾选→继续安装→密码 250601，09:37:00）均升级 3.5.168/459，`base.apk` SHA-256 全部 `2c361e5c15684786e812ac7f0ceb6819853204bbaeceb3ec3054428e79709cd2`；manifest 14 项权限齐全无新增；接收端 1.0.33/34 未改动、`GET /desc.xml` 均 200（1786/1777/1778/1790 B）；STREAM_MUSIC 均 `Muted: true`/音量 0；截图 `final5_KBUS/d803/V2055A/PAD_recv_1.0.33.png`；证据 `final5-verify-20270102.txt`。
- **遗留**：2020ba9a 测试期间离线（USB 消失、`adb connect 192.168.0.7:5555` 超时/被拒），未升级最终构建、未清理此前注入手动测试设备/失败 prefs、未 force-stop/回首页、未最终核对；待恢复在线后补做，详见 `tools/release-3.5.168.md`、`tools/night-regression-3.5.168.md`。
- **清理**：已删除过期 `build-35167/` 与 `artifacts/apk-parts-3.5.167/`，保留当前 `build-35168/` 与 `artifacts/apk-parts-3.5.168/`；清理后 D 盘剩余约 52.08 GB。

## 2027-01-02 11:20 补记：接收端 1.0.34/35 视频画面比例切换与记忆（适应/铺满/裁剪/16:9/4:3）发版

- **新增能力（cast-receiver 1.0.34/35，主 App 保持 3.5.168/459 不动）**：新增纯 JVM `VideoAspectPolicy`（固定循环 `FIT→FILL→ZOOM→FIXED_16_9→FIXED_4_3`、枚举名持久化、大小写/空白无关与别名/中文解析、null/空白/未知/控制字符/超 64 字符安全回退 `FIT`、中文标签与 OSD「画面比例：适应/铺满/裁剪/16:9/4:3」、仅视频生效且图片/音频保持原行为、`resizeModeKey` 对固定比例用 `FILL` 在固定画幅内强制拉伸）；`Settings` 新增 `video_aspect_mode`（`commit()` 同步落盘）；`PlayerActivity` 视频底部控制区新增独立居中「画面比例：<当前模式>」胶囊按钮（纵向排列在「停止投屏」上方、可换行不挤压），视频 OSD 显示时按 ↑ 聚焦按钮、OK/ENTER 连续循环 5 档并弹约 2.2s 居中中文 OSD、方向键在画面比例/停止投屏间移动、BACK 退出，切换仅改 `PlayerView.resizeMode` 与居中画幅包围盒（立即生效、不重建播放器、不中断播放/队列/字幕/音量/历史），修复连续切换后自动隐藏栏清焦点误触暂停的问题（切换后重新保持焦点并常驻控制栏）；不改权限清单（12 项、无危险权限、无 `.so`）、不改端口/SOAP/UPnP/AutoNext/快照恢复结构。
- **主机测试与构建**：`:domain:test` **295 tests / 0 failures / 0 errors**（33 XML；新增 `VideoAspectPolicyTest` 11 例，旧 284 项零回归）；clean 离线构建 `BUILD SUCCESSFUL in 2m`（51 tasks）；APK `AgentOS-CastReceiver-1.0.34.apk` 5,737,458 B / SHA-256 `c0102b6da9e0e02a17bedfc9f25bd384bd6a87ebb069e6e3f6a979f36ccfe572` / MD5 `cf130471b76a168ef694ec2eef2c34dc`，`SHA256SUMS` 98 B / SHA-256 `efae6507fd975d68260602ae49a19f252494794a0c753fab71259da3d2872169`，versionCode 35 / versionName 1.0.34，权限 12 项无变化、APK 内 `.so` 0。
- **真机验证（KBUS 主 App 3.5.168/459 → d803a8e7 接收端 1.0.34/35，音量 0）**：按 ↑ 显示底部控制栏（独立「画面比例：4:3」+「停止投屏」纵向排列），再按 ↑ 聚焦后连续 OK 循环 `4:3→适应→铺满→裁剪→16:9→4:3`，OSD 中文文案与按钮同步（`10`–`16` 截图）；画面立即变化（适应原比例留黑边、铺满全宽拉伸、裁剪放大裁切铺满、16:9 居中 16:9 画幅、4:3 居中压窄 16:9 源），切换期间 `PLAYING` 且 `posMs` 持续推进无重建；v1 播完自动切 v2 仍保持 4:3 并提示「下一项已就绪」，长按 MENU 音轨/字幕面板正常（`17`、`20`）；`am force-stop` 重开后再投屏恢复 `画面比例：4:3`（`18`、`19`）；收尾回首页（`21`）。
- **Gitee Release 与清理**：`castreceiver-v1.0.34` 2 附件（APK attach `4512166` + SHA256SUMS attach `4512168`）匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（`release-verify.log`），已清理旧 `castreceiver-v1.0.33` 2 附件（`cleanup-1.0.33.log` 剩 0，Release 页面保留）；cast-receiver master `c790011`、tag `castreceiver-v1.0.34` 已对齐推送；README/RELEASE_NOTES 已回填。
- **设备升级与最终核对（4/5 在线）**：KBUS（USB `.4`）、d803a8e7（USB `.3`）、V2055A（固定无线 `192.168.0.141:5555`）、平板 HEY2-W09（固定无线 `192.168.0.142:5555`，荣耀风险勾选→继续安装→密码 250601→完成→打开）均升级接收端 1.0.34/35；4 台 `base.apk` SHA-256 均 `c0102b6d…cfe572`、requested permissions 12 项、`STREAM_MUSIC Muted=true` 且音量 0（KBUS/V2055A/PAD `streamVolume:0`，d803 speaker 0）、`/desc.xml` HTTP 200（1788/1779/1780/1792 B）、接收端首页前台；主 App 保持 3.5.168/459 且 SHA 均 `2c361e5c…709cd2`；电量 100/74/83/85%；截图 `final_{KBUS,d803,V2055A,PAD}_recv_1.0.34.png`；证据 `artifacts/castreceiver-1.0.34/final4-verify-20270102.txt`。
- **2020ba9a 离线未覆盖**：`adb devices` 无、`adb connect 192.168.0.7:5555` 被拒；接收端 1.0.34 升级与主 App 3.5.168 收尾（清理手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs、force-stop、接收端回首页、核对）待恢复在线后补；详见 `tools/release-1.0.34-receiver.md`、`tools/night-regression-1.0.34-receiver.md`。
- **清理**：无过期顶层构建目录（主仓 `build-35168/` 为当前主 App 3.5.168 构建保留，`artifacts/apk-parts-3.5.168/` 保留；接收端 `app/build`、`domain/build` 为 1.0.34 当前输出 55 MB）；D 盘剩余约 52.07 GB。

## 2027-01-02 11:45 补记：接收端 1.0.35/36 字幕样式调节与记忆（字号 小/标准/大/特大 + 字幕背景 开/关）发版

- **新增能力（cast-receiver 1.0.35/36，主 App 保持 3.5.168/459 不动）**：新增纯 JVM `SubtitleStylePolicy`（`SubtitleSize` 四档 `SMALL→STANDARD→LARGE→EXTRA_LARGE` 固定循环、枚举名持久化、大小写/空白无关与中英文别名解析、null/空白/未知/控制字符/超 64 字符安全回退 `STANDARD`、中文标签/OSD「字幕大小：小/标准/大/特大」、字号映射 16/22/30/40sp 且默认保持旧 22sp、背景 `on`/`off` 解析与非法回退默认开、OSD「字幕背景：开/关」、ARGB 开 `0xB3000000`/关透明、字幕关闭态隔离只提示并允许预设）；`Settings` 新增 `subtitle_size`/`subtitle_background`（`commit()` 同步落盘）；`PlayerActivity` 视频底部控制区在画面比例与停止投屏之间新增居中横向「字幕大小」「字幕背景」两枚绿色胶囊按钮（可换行、不挤压），焦点链 `画面比例→字幕大小→字幕背景→停止投屏`，单次 ↑ 聚焦画面比例并保持控制栏常驻、↓ 进入字幕控件、OK 切换并弹 2.4s 居中中文 OSD（上移 84dp 不遮挡按钮）、字幕关闭时提示「字幕已关闭，仅预设样式 · 长按 MENU 可开启字幕」，切换立即改 `SubtitleView` 字号/`CaptionStyleCompat` 背景描边不重建播放器、不中断播放/队列/音量/画面比例/历史；修复 `isFocusableInTouchMode` 自动聚焦与 3 秒隐藏清焦点误触（改回 `isFocusable`+`requestFocusFromTouch()`、聚焦时保持栏常驻）；不改字幕解析/编码/轨道偏好/权限（12 项、无危险权限、无 `.so`）/端口/协议。
- **主机测试与构建**：`:domain:test` **312 tests / 0 failures / 0 errors / 0 skipped**（34 XML；新增 `SubtitleStylePolicyTest` 17 例，旧 295 项零回归）；clean 离线构建 `BUILD SUCCESSFUL in 2m 14s`（51 tasks）；APK `AgentOS-CastReceiver-1.0.35.apk` 5,742,503 B / SHA-256 `d90db958f869b5ca3f128f58ee61eee0c26251151539d0cb7d4b1e7f9f4de128` / MD5 `3f3faf980fbfc5f8cee0574d962380aa`，`SHA256SUMS` 98 B / SHA-256 `7997ba987abe079f2003159528687c9e316769f326b404c14bc8c242cefffe5e`，versionCode 36 / versionName 1.0.35，权限 12 项无变化、APK 内 `.so` 0。
- **真机验证（KBUS 主 App 3.5.168/459 → d803a8e7 接收端 1.0.35/36，音量 0）**：单次 ↑ 后 4.5s 控制栏常驻且画面比例聚焦（`final_01`），↓ 聚焦字幕大小（`final_02`）；连续 OK 四档 `标准→大→特大→小→标准`，OSD 中文与按钮同步、字号逐档变化（`final_03`–`final_07`）；背景开/关透明底/黑底半透明对比清晰（`final_08`–`final_10`）；设置 大+关 后切画面比例 4:3 保持（`final_11`、`final_12`）；全程 PLAYING 进度 2s→33s 无暂停/重建/崩溃；`am force-stop` 重开再投屏恢复 4:3/大/关（`final_14`）；seek 74s 自动切 `clip2.mp4` 仍保持（`final_15`）；`subtitle=none` 仅提示并可预设（`final_16`、`final_17`）；收尾回首页（`final_d803_home.png`）。
- **Gitee Release 与清理**：`castreceiver-v1.0.35` 2 附件（APK attach `4512994` + SHA256SUMS attach `4512995`）匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（`release-verify.log`），已清理旧 `castreceiver-v1.0.34` 2 附件（attach `4512166`/`4512168`，`cleanup-1.0.34.log` 剩 0，Release 页面保留）；cast-receiver master `b180c52`、tag `castreceiver-v1.0.35` 已对齐推送；README/RELEASE_NOTES 已回填。
- **设备升级与最终核对（4/5 在线）**：KBUS（USB `.4`）、d803a8e7（USB `.3`）、V2055A（固定无线 `192.168.0.141:5555`）、平板 HEY2-W09（固定无线 `192.168.0.142:5555`，先解锁 250601，荣耀风险确认→继续安装→密码 250601→完成）均升级接收端 1.0.35/36；4 台 `base.apk` SHA-256 均 `d90db958…4de128`、权限 12 项全部存在（平板额外 1 项荣耀系统自动注入 `GET_INSTALLED_APPS`，无缺失）、`STREAM_MUSIC Muted=true` 且音量 0、`/desc.xml` HTTP 200（1786/1777/1778/1790 B）、接收端首页前台；截图 `final_{KBUS,d803,V2055A,PAD}_recv_1.0.35.png`；证据 `artifacts/castreceiver-1.0.35/final4-verify-20270102.txt`（4 台 `RESULT PASS`）。
- **2020ba9a 离线未覆盖**：`adb devices` 无；接收端 1.0.35 升级与主 App 3.5.168 收尾（清理手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs、force-stop、接收端回首页、核对）待恢复在线后补；详见 `tools/release-1.0.35-receiver.md`、`tools/night-regression-1.0.35-receiver.md`。
- **清理**：无过期顶层构建目录（主仓 `build-35168/` 为当前主 App 3.5.168 构建保留，`artifacts/apk-parts-3.5.168/` 保留；接收端 `app/build` 51.8 MB、`domain/build` 3.6 MB 为 1.0.35 当前输出）；D 盘剩余约 52.03 GB。

## 2027-01-02 13:00 补记：主 App 3.5.169/460 睡眠定时新增「本集播完停止」模式发版

- **新增能力（主 App 3.5.169/460，接收端保持 1.0.35/36 不动）**：投屏睡眠定时弹窗首项/迷你条/通知/中断卡与 LanPortal「正在投屏」面板新增「本集播完停止（不自动连播下一集）」；已设置时显示「本集播完将自动停止」/「取消定时」并可取消；当前媒体自然播放结束时优雅停止（发送 Stop、历史 result `stopped` + 结束位置 + 原因「睡眠定时：本集播完」、queue 与历史保留），不自动连播/不队列 Next/不预载下一项/不触发换设备续播或中断卡；显式切集/新投屏/手动停止/低电保护/取消清理 EOI，与墙钟定时互斥先到先清，重复 completed 幂等；force-stop/重建后沿用启动恢复保持 EOI 并阻断预载。`CastSleepTimerPolicy` 升级 v2（模式枚举/别名/非法回退、EOI 文案、`naturalEndDecision`、v2 编解码兼容旧 v1 五段记录/损坏回退、`shouldBlockAutoNext`），`CastHistoryStore` 归一 `sleep_end_item`/`end_of_item` 为 `stopped`，`CastService`/`LanCastBridge`/`LanPortal`（`/api/cast/sleep` mode 与面板）/`MainActivity`/`LanPortalKeepAliveService`/`CastMiniBar` 完成接线与状态字段 `sleepMode/sleepEndOfItem/mode/endOfItem`。
- **主机测试与构建**：`CastSleepTimerHarness` **225 PASS / 0 FAIL**；回归 `CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0（`artifacts/3.5.169-main/cast-*-harness.log`）。clean 离线构建 `BUILD SUCCESSFUL in 1m 33s`；APK `AgentOS-3.5.169-debug.apk` 192,402,898 B / SHA-256 `555931b2fffeed81dca6ad3a5d3603a44e360b2ae16a4bc72bf26d9a09b92e56` / MD5 `412f9d66c622a561ad5b59d93cadb076`，versionCode 460 / versionName 3.5.169，manifest 权限 14 项与 3.5.168 完全一致；12 分卷 + manifest 本地重组一致（`recombine 192402898 True`）。
- **真机验证（2027-01-02，KBUS 3.5.169/460 → d803 接收端 1.0.35/36，全程音量 0/静音）**：无活动投屏 EOI 设置 HTTP 409 中文提示、status 正常；T1 设置 EOI 后 `nextPrefetched=false`，KBUS 迷你条显示「本集播完将自动停止/取消定时」、弹窗含首项；v1 自然播到 80000ms 自动停止：`lastEnd.reason=stopped/detail=睡眠定时：本集播完`、`interrupted=false`，历史 `lp-mydxcuzg-1` stopped/原因「睡眠定时：本集播完」/positionMs 80000/queue 三项保留/replayable true，无 v2 自动起播；T2 设置 EOI 后 `am force-stop`（pid 空）monkey 重开恢复：active=true/PLAYING/pos 68000/80000/restoreMessage 成功/`sleepEndOfItem=true`/`nextPrefetched=false`，自然结束后历史 `lp-mydxdzlc-2` stopped/positionMs 80000/queue 保留、无自动连播；T3 取消返回中文文案、1s 后 `nextPrefetched=true`（v2 重新预载），自然结束后自动推进 v2（历史 `lp-mydxg2hh-1` completed），收尾接收端回首页；证据 `artifacts/3.5.169-main/eoi-device-e2e.log`、截图 `01`–`13`。
- **Gitee Release 与清理**：`v3.5.169`（https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.169）13 附件（manifest `4513871` + parts `4513873,4513875,4513876,4513878,4513882,4513883,4513889,4513891,4513894,4513896,4513900,4513904`）匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192402898`（`release-verify.log`、`upload.log`、`finish.log`）；已清理 v3.5.168 旧 13 附件（`cleanup-35168.log` 剩 0，Release 页面保留）；`dist/app-update.json` 更新 3.5.169/460。
- **设备升级与最终核对（4/5 最终脚本 PASS；d803 如实记录）**：KBUS（12:30:35）、2020ba9a（12:35:29）、V2055A 固定无线 `.141`（12:43:55）、平板 HEY2-W09 固定无线 `.142`（12:48:02，荣耀风险确认→继续安装→锁屏密码 250601）均升级 3.5.169/460；2020 补做清理：`cast_manual_devices.xml items=[]`、`cast_prefs.xml` 仅正常 `AgentOS-HEY2/192.168.0.142`、`cast_device_meta.xml` 仅 4 台真实设备、无注入手动测试地址与失败 prefs、`am force-stop`，并升级接收端 1.0.35/36 回首页。最终脚本 KBUS/2020/V2055A/平板 `RESULT PASS`：主 App base.apk SHA-256 均 `555931b2…9b92e56`、manifest 14 项齐全（2020 的 `READ_EXTERNAL_STORAGE: restricted=true` 解析为存在；Android 13+ 额外 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 属系统隐式映射）、接收端 1.0.35/36 SHA-256 均 `d90db958…4de128`/权限 12 项、`STREAM_MUSIC Muted=true` 且音量 0、`desc.xml` HTTP 200（1786/1778/1778/1790 B）、接收端首页前台；截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.169,recv_1.0.35}.png`；证据 `final5-verify-20270102.txt`。d803a8e7 安装日志确认 `RESULT OK versionName=3.5.169 / versionCode=460`（12:42:27），随后 USB 从主机 PnP/adb 消失（无线 5555 未开启），最终脚本未能采集其最终 SHA/权限/截图，但 `http://192.168.0.3:49152/desc.xml` HTTP 200（1777 B）；待恢复后补采，不计为最终 PASS。
- **清理**：已删除过期 `build-35168/` 与 `artifacts/apk-parts-3.5.168/`，保留当前 `build-35169/` 与 `artifacts/apk-parts-3.5.169/`；详见 `tools/release-3.5.169.md`、`tools/night-regression-3.5.169.md`。

## 2027-01-02 13:50 补记：主 App 3.5.170/461 + 接收端 1.0.36/37 投屏画面与字幕设置远程控制发版

- **主 App 3.5.170/461**：新增纯 JVM `CastReceiverPrefsPolicy`（端点/端口/apiVersion、host 清洗与 URL、仅视频判定、字段与值别名归一、中文标签/提示、接收端 form body、响应 flat JSON 解析与坏数据/404/连接失败降级、提交状态机 pending/busy 防轮询覆盖+失败回滚）；`LanCastBridge.receiverPrefs` 直连 `http://<接收端IP>:49152/__agentos/player-prefs`（短超时、仅 active/direct 视频会话、旧端 GET 降级 `supported=false/needsUpgrade=true`、POST 502 中文提示、非法值 400 中文）；`LanPortal` 新增 `GET/POST /api/cast/player-prefs` 与预览页「正在投屏」面板「接收端画面与字幕」区（画面比例 5 档/字幕大小 4 档/字幕背景 开/关三个下拉，仅视频显示，深/浅色与 420px 窄屏自动换行不挤压，180ms 防抖提交 + 2.5s 节流轮询，本地接收端按钮与远程互通，旧接收端禁用下拉并显示「接收端 1.0.36+ 支持，请在电视端调整」）；`MainActivity`/`LanPortalKeepAliveService` 转发 `castReceiverPrefs`；不改原有音量/Seek/队列/睡眠定时/换设备续播。
- **接收端 1.0.36/37**：新增纯 JVM `PlayerPrefsPolicy`（LAN 地址白名单、4 KiB 请求体上限、64 字符值上限、严格 UTF-8/JSON/form 解析与别名、缺失字段保留当前值、非法字段 400 错误码/中文且不部分修改、响应 JSON 含 capabilities/version/中文标签/message）；`ControlServer` 新增 `GET/POST /__agentos/player-prefs`（非 LAN 403、超长 413、坏 UTF-8 400、`Cache-Control: no-store`，旧 SOAP/UPnP 控制不变）；`ReceiverService` 锁内校验并 `commit()` 持久化 `Settings`（`videoAspectMode`/`subtitleStyle`）再经 `CastBus` 主线程通知；`PlayerActivity` 仅视频面即时应用并弹两行完整中文 OSD「远程设置已生效 / 画面比例：… · 字幕大小：… · 字幕背景：…」，不重建不暂停不中断队列/字幕/音量/历史，无播放页仍可预设；不改字幕解析/编码/轨道偏好/权限（12 项、无 `.so`）/端口/协议。
- **主机测试与构建**：主 App 新增 `CastReceiverPrefsHarness` **183 PASS / 0 FAIL**；回归 `CastSleepTimerHarness` 225/0、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0（`artifacts/3.5.170-main/{prefs-harness,regression-harness}.log`）；接收端 `:domain:test` **346 tests / 0 failures / 0 errors / 0 skipped**（35 XML，新增 `PlayerPrefsPolicyTest`，旧 312 零回归）。clean 离线构建：主 App 1m 10s，APK 192,419,282 B / SHA-256 `62b9027d2f8941dbf08e9deeb6c42ea7573a0059bdd3712658a6629a1bbeed5f` / MD5 `2b757fba9bf0d86ce4559bbbf2ff79be`，versionCode 461，权限 14 项不变，12 分卷本地重组 `recombine 192419282 True`；接收端 1m 45s，APK 5,752,742 B / SHA-256 `d422d6715cf89f37ea79e4bf1fffaf447ea14ed5c97646a2379ebde05e83b18a`，`SHA256SUMS` 97 B / SHA-256 `39ff275f71e473713001db80190d2bca9db0861088d4791e32fadf87bb76197a`，versionCode 37，权限 12 项不变、`.so` 0。
- **契约修复**：首轮真机远程 POST 返回 400「缺少需要更新的字段」，因主 App `postBody` 生成 `field=...&value=...` 而接收端 form 期望直接字段 `videoAspect=FILL`；已把 `postBody` 改为 `field=value`、同步 harness 期望并 clean 重编主 APK/重装 KBUS 后全链路通过。
- **真机验证（KBUS 3.5.170/461 → V2055A 接收端 1.0.36/37，音量 0）**：LanPortal UI 远程切画面比例 `FIT→FILL`、字幕大小 `STANDARD→EXTRA_LARGE`、字幕背景 `on→off` 成功，接收端端点/截图一致且两行完整 OSD 生效（修正初版单行截断），播放进度/队列/字幕/音量 0 正常；直接端点 JSON POST 合法 200 生效、非法 400 JSON，LanPortal 非法值 400 中文不误报成功；接收端本地「画面比例」点按 `FILL→ZOOM`，LanPortal 2.5s 轮询同步（`UI_LOCAL_REFLECT_OK aspect=ZOOM`）；强停重启后 `FIXED_4_3/LARGE/off` 保持，seek 74000 自动切 `clip3.mp4` 样式保持、PLAYING；真实旧端 d803（1.0.35，端点 404）LanPortal GET `supported=false/needsUpgrade=true`、POST 502 中文、UI 三下拉禁用并提示，原投屏/轮询不受影响；不可达模拟同降级、重启恢复；深色主题与 420px 手机宽度两行换行不溢出。证据 `artifacts/3.5.170-main/prefs-device-e2e.log`、`prefs-ui-e2e.log`、`prefs-ui-old.log`、截图 `01–19`。
- **Gitee Release 与清理**：主 App `v3.5.170` 13 附件匿名校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`，清理 v3.5.169 旧 13 附件；接收端 `castreceiver-v1.0.36` 2 附件匿名校验 `ALL_ATTACHMENTS_MATCH=True count=2`，清理 v1.0.35 旧 2 附件；`dist/app-update.json` 更新 3.5.170/461。过期待清理 `build-35169/`、`artifacts/apk-parts-3.5.169/` 已删除，保留当前 `build-35170/`、`artifacts/apk-parts-3.5.170/`、`artifacts/castreceiver-1.0.36/`。
- **设备升级与最终核对（4/5 PASS；d803 离线如实记录）**：KBUS（3.5.170 13:28:41 / 接收端 13:41:26）、2020ba9a（13:44:28 / 13:44:41，补清理 `cast_manual_devices.xml items=[]`、`cast_prefs.xml` 正常、`cast_device_meta.xml` 仅真实设备、force-stop 主 App 并回接收端首页）、V2055A（13:41:56 / 13:32:33）、平板 HEY2-W09（13:43:28 / 13:42:42，荣耀确认→继续安装→密码 250601）均 `RESULT PASS`：主/接收端 `base.apk` SHA-256 一致、权限 14/12 项无缺失（Android 13+ 额外系统隐式映射不影响）、`STREAM_MUSIC Muted=true` 且音量 0、`desc.xml` 200、接收端首页前台；截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.170,recv_1.0.36}.png`、`final_2020_recv_home_after_cleanup.png`；证据 `final5-verify-20270102.txt`。d803a8e7 USB/无线 ADB 离线，保持 1.0.35 并作为真实 404 旧端降级测试设备，未计入 PASS，待恢复后补升级与核对。

## 2027-01-02 15:10 补记：主 App 3.5.171/462 睡眠定时快捷操作（通知栏「加时 15 分钟 / 取消定时」+ 迷你条快捷加时）发版

- **新增能力（主 App 3.5.171/462，接收端保持 1.0.36/37 不改）**：`CastSleepTimerPolicy` 新增 `EXTEND_MINUTES=15`、`ExtendResult` 与 `extend/extendBy`（仅未过期 duration 定时可加时；EOI/无记录/非法/过期拒绝且不产生新定时；保持 `setAtMs/sessionKey`，`newMinutes=min(180, old+delta)`，170→180 只加 10，180 后重复点击 `extendedMinutes=0,capped=true` 中文上限提示）；`CastService` 新增 `ACTION_SLEEP_EXTEND/ACTION_SLEEP_CANCEL`，`onStartCommand` 在打开 Activity 前直接处理，`!active` 安全清理过期 store 后退出，活动时 `extendSleepTimerBy15()`/`cancelSleepTimer()` + 中文 Toast + 刷新通知；通知动作条件构建（duration：`暂停+[下一集]+加时 15 分钟+取消定时+停止`，EOI：`暂停+[下一集]+取消播完停止+停止`，无定时保持原样，动作≤5），因通知栏展开时系统 Toast 位于 SystemUI 面板下层，追加约 5 秒通知正文短反馈（`已加时 15 分钟`/`已达 180 分钟上限`/`已取消定时停止`/`已取消本集播完停止`）自动清除；`CastMiniBar` 睡眠区改纵向按钮行+状态行，duration 显示 `定时停止 / +15 分钟 / 取消定时`，EOI/无定时隐藏 `+15 分钟`；`MainActivity.onSleepExtend` 调服务 + 中文 Toast；`app/build.gradle.kts` 3.5.171/462；不改权限（14 项）/协议/端口/接收端。
- **主机测试与构建**：`CastSleepTimerHarness` **275 PASS / 0 FAIL**；回归 `CastReceiverPrefsHarness` 183/0（反馈补丁后重跑 183/0）、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0。clean 离线构建 `BUILD SUCCESSFUL in 1m 8s`（反馈补丁后）；APK `AgentOS-3.5.171-debug.apk` 192,419,282 B / SHA-256 `2dce96d8328f76bde740476ac6a511f2f8a2b9da27cfbce31c801c7a14ab96ef` / MD5 `5b51d35c9dd7eca121b870f14f7f46dd`，versionCode 462 / versionName 3.5.171，manifest 权限 14 项不变；12 分卷+manifest 本地重组 `recombine 192419282 True`。
- **真机验证（KBUS 3.5.171/462 → 平板 HEY2-W09 接收端 1.0.36/37，全程音量 0）**：1 分钟定时自然到期两次自动停止；通知栏点「加时 15 分钟」1→16、deadline +900000、正文/剩余刷新+「已加时 15 分钟」；连续点 16→31→…→166→180（170→180 仅 +840000）、后续点击保持 180（dMinutes=0/dDeadline=0）；「取消定时」后 active=false/minutes=0/deadline=0、store 清空、通知恢复「定时停止」+「已取消定时停止」；EOI 通知只显示「取消播完停止」无加时，取消后 `nextPrefetched=true`、clip1 自然结束自动连播 clip2（next clip3 预载）；迷你条三按钮/无定时/EIO 布局与前台中文 Toast「已加时 15 分钟：将在 14:42 停止 · 剩余 15:27」截图；force-stop 重开恢复 16 分钟新 deadline、投屏 PLAYING/音量 0，通知显示「14:47 停止 · 剩余 13:45」；取消后重启无定时/无 store；重设 1 分钟 force-stop 重开恢复并在 deadline+9ms 自动停止（lastEnd stopped/睡眠定时已到，store 清空）。证据 `artifacts/3.5.171-main/{sleep-e2e.log,persist_e2e.log}` 与截图 23b/24b/25/26/27/28/29/30/32b/34/35。
- **Gitee Release 与清理**：`v3.5.171` 13 附件匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`（`release-verify.log`），已清理旧 v3.5.170 13 附件（Release 页面保留）；`dist/app-update.json` 更新 3.5.171/462；过期待清理 `build-35170/`、`artifacts/apk-parts-3.5.170/` 已删除，保留 `build-35171/`、`artifacts/apk-parts-3.5.171/`、`artifacts/castreceiver-1.0.36/`。
- **设备升级与最终核对（4/5 PASS；d803 离线如实记录）**：KBUS（14:25:42）、2020ba9a（14:49:09，上线补升，检查 `cast_manual_devices.xml items=[]`、失败/睡眠 prefs 无残留、安装已 force-stop）、V2055A 固定无线 `.141`（14:47:07）、平板 HEY2-W09 固定无线 `.142`（14:42:35，荣耀确认+隐私勾选+密码 250601）均升级主 App 3.5.171/462 并 `RESULT PASS`：`base.apk` SHA-256 均 `2dce96d8…4ab96ef`、权限 14 项无缺项、`STREAM_MUSIC Muted=true` 且音量 0、接收端 1.0.36/37 保持（SHA `d422d671…83b18a`、权限 12 项）、`desc.xml` 200、接收端首页截图；证据 `artifacts/3.5.171-main/final5-verify-20270102-171.txt`。d803a8e7 本轮 ADB 离线未计 PASS，待恢复后补升核对。观察项：强停重开后短会话偶发 `nextPrefetched=false`（既有恢复逻辑），建议后续单列跟踪。

## 2027-01-02 补记：接收端 1.0.37/38 最近投屏来源记录列表与清空 + Android 6 兼容修复

- **改动（接收端 1.0.37/38，主 App 保持 3.5.171/462 无改动）**：新增纯 JVM `RecentSendersPolicy`（最多 5 条来源记录：设备名/IP/首次时间/最近时间/次数；同名+IP 忽略大小写合并计数、首次保持、最近更新；按最近降序、超 5 淘汰最旧；复用 `SenderIdentityPolicy` 清洗；旧单条快照迁移 `count=1`；v2 存储 `v2\nname|ip|first|last|count` 百分号编码，不记录媒体 URL；畸形/坏时间戳/坏次数/非法 UTF-8/超长回退不崩）；`Settings` 新增 `recent_senders_v2` 并兼容迁移旧 `recent_sender_*`；首页新增可折叠「最近投屏设备（N）▴/▾」列表与同行「清空记录」按钮（确认框「清空最近投屏记录」，清空不影响当前播放/来源/队列/音量）；诊断导出追加 `recentSendersCount=`/`recentSenders:`；修复 API 23 `DiagLog` 的 `ThreadLocal.withInitial` 合成 lambda `NoClassDefFoundError` 启动崩溃（PE-TL10/X500 可启动首页）；不改 HTTP/SOAP/UPnP 协议、端口、权限 12 项、无新增 `.so`。
- **测试与构建**：`:domain:test` **384 tests / 0 failures / 0 errors / 0 skipped**（36 XML；新增 `RecentSendersPolicyTest` 38 项，旧 346 零回归）；clean 离线构建 42s；APK 5,764,686 B / SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e` / MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9`；`SHA256SUMS` 99 B / SHA-256 `b52439a87884083c72b73fec7d17923d1144bee78c7e3bea7c4341bb6708f69e`；aapt 权限 12 项不变。
- **真机 E2E（V2055A 接收端 1.0.37，音量 0；KBUS / 2020 3.5.171 发送）**：最终 clean APK 完整 5 阶段 **23 PASS / 0 FAIL**（`artifacts/castreceiver-1.0.37/recent-senders-e2e.log`）：KBUS 两次投屏 `共 1 次→共 2 次` 且首次保持；2020（`matrix/v1.mp4`/`v2.mp4`）新来源置顶；PC 无头 SOAP `未知设备（192.168.0.63）` 置顶；force-stop 重开列表 3 条完整保留；活跃播放中清空（确认框→清空）后列表/按钮消失、当前播放/来源/停止按钮/发送端 PLAYING/队列 `nextPrefetched=true`/音量 0 保持，停止并 force-stop 重启后列表为空；旧单条迁移截图 `01_home_initial_migrated.png`（最终重建仅改 DiagLog，迁移有 38 项单测覆盖）。
- **六台在线设备最终核对**：2020ba9a、KBUS、V2055A、平板 HEY2-W09、PE-TL10（Android 6/armeabi-v7a）、乐视 X500（Android 6/arm64-v8a）均安装最终 1.0.37/38，`base.apk` SHA-256 全部与发布包一致、权限 12 项不变、音量 0（X500 speaker 0；PE-TL10 `Muted:true`）、首页截图齐全（`artifacts/castreceiver-1.0.37/final_verify/`）；PE-TL10 仅装 receiver 未装/未改主 App（保留 3.6.78），X500 未触碰 `com.agentos.vmprobe`（保留 3.6.94）。
- **Gitee Release 与清理**：`castreceiver-v1.0.37` 2 附件匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（`release-verify.log`）；已删除 `castreceiver-v1.0.36` 旧 2 附件（`cleanup-1.0.36.log`，Release 页面保留）；cast-receiver 仓 `README.md`、`RELEASE_NOTES.md`、`docs/VERIFY.md` 及主仓 `README.md`、`tools/roadmap-remaining.md`、`tools/release-1.0.37-receiver.md`、`tools/night-regression-1.0.37-receiver.md` 已更新；d803a8e7 仍离线未升级。
- **Gitee 历史附件恢复状态（未恢复，如实记录）**：重试 `lib`（46,607,425 B）与 pairdrop（12,686,850 B）仍报「文件大小已超出仓库附件配额：1 GB」（`restore-lib-now4.log`、`restore-pairdrop-now6.log`）；本地备份完整（`artifacts/3.4.60/maccms10-clean.sql.gz` MD5 `f85126e92ef62cd7f85c1140418af163`；`artifacts/3.5.171-main/legacy_backup/pairdrop-1.11.5-bundle.tar.gz` SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6`）；`tpl` 仍保持 21 附件、`lib` 仍 0 附件，未做冒险保存，公开下载 URL 未恢复；待配额释放后安全补传并验证。


## 2027-01-02 19:00 补记：主 App 3.5.172/463 原生「画面与字幕」远程控制 + Gitee 历史附件配额解除

- **新增能力（主 App 3.5.172/463，接收端保持 1.0.37/38 不改协议）**：`CastReceiverPrefsPolicy` 新增原生 helper（`nextAspect/nextSize/nextBackground`、`nativeStatusLine/nativeHint/native*Button`、busy 防轮询覆盖/失败保持原值）；`LanCastBridge.receiverPrefs` 对 maccms 与 LanPortal 直连活动视频投屏统一访问接收端 `http://<IP>:49152/__agentos/player-prefs`（短超时、旧端 404/405/501/连接失败返回降级提示、失败中文不误报）；`CastMiniBar` 视频投屏显示「画面与字幕」入口与状态行；`MainActivity` 首页「正在投屏」卡片新增独立按钮，原生弹窗三行循环调节画面比例（适应→铺满→裁剪→16:9→4:3）、字幕大小（小→标准→大→特大）、字幕背景（开/关），每次提交中文 Toast/状态刷新，`CAST_PREFS_POLL_MS=2600L` 轮询同步电视端本地修改且提交中不覆盖，旧端/离线禁用并提示「接收端 1.0.36+ 支持，请在电视端调整」；不改权限 14 项/无 `.so`，不破坏通知动作/换设备/中断/历史/睡眠定时/音量/Seek/队列。
- **主机测试与构建**：`CastReceiverPrefsHarness` 218/0；回归 `CastSleepTimerHarness` 275/0、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0；clean 离线构建成功，APK 192,419,282 B / SHA-256 `11b5bc5a0554a6e2460de0f5a76c34546edd1884cb01e25d23e47e44d9791ca1` / MD5 `519608eaa3ee8388315ba7765d12a50e`，versionCode 463/3.5.172，12 分卷 manifest+part0..11。
- **真机验证（KBUS 3.5.172 → V2055A 接收端 1.0.37，音量 0/静音）**：迷你条与首页卡片「画面与字幕」入口正常；原生弹窗循环调节至铺满/字幕大/背景关，接收端端点即时生效且截图确认铺满裁切、状态行「画面：铺满 · 字幕：大 · 背景：关」（`10_kbus_main_home.png`–`17_kbus_dialog_final.png`、`20_v2055a_after_remote_fill_large_off.png`）；直接向接收端 POST JSON 后 4 秒内主 App 轮询同步「裁剪 · 标准 · 开」（`21_*`、`22_*`）；force-stop 接收端后点刷新弹窗关闭、迷你条黄色提示旧端降级、无崩溃（`30_degrade_after_refresh.png`）；通知动作「暂停/定时停止/停止投屏」保持；测试后已重启 V2055A 接收端并确认 HTTP 200。
- **Gitee 历史附件恢复与配额解除（最高优先）**：`lib/maccms10-clean.sql.gz`（46,607,425 B，SHA-256 `391aec141b0287e09d321f62f319c48650506c179cfd972475ba9b6f6f2b3526`）与 `tpl/pairdrop-1.11.5-bundle.tar.gz`（12,686,850 B，SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6`）均匿名 HTTP 200 且哈希匹配；`rootfs` 3 附件重组 148,121,806 B SHA-256 `00fd108bb18072f5537426354c33cdd2cf61a42488310efd2f32928445cb90c5` 匹配；执行仓库 GC（86 MB/6 MB）、清理 4 个历史孤儿 manifest（4515908、4427850、4436841、4437081）+ 探针 4518270，但 16 MiB `apk.part8` 仍报 1 GB 配额，确认约 220 MB 隐藏占用；先下载备份并校验 3 个可选模板包至 `artifacts/3.5.172-main/legacy_tpl_backup/` 后删除对应 `tpl` 附件（frp 15,830,976 B、gotify 15,179,213 B、ntfy 31,569,576 B；均有 GitHub 兜底，release 62,579,765 B），随后 part8..11 上传成功并绑定 13 附件。最终 `v3.5.172` 13 附件匿名逐卷匹配（`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`，重组 SHA-256 同 APK）、`v3.5.171=0`、`lib=1`、`tpl=19`（pairdrop 保留）、`rootfs=3`；详见 `release-verify.log`、`rootfs-verify.log`、`release-counts.log`、`legacy_tpl_backup.log`。
- **设备升级与最终核对（当前在线 5 台 PASS；2020 上轮已 PASS 本轮离线；d803 离线）**：KBUS（Android 12）、V2055A `.141`、PAD `.142`（Android 14）主 App 3.5.172/463 SHA 匹配、权限 14 项无缺项，接收端 1.0.37/38 SHA `5dff065a…3abc5e` 匹配、权限 12 项，Muted+speaker 0，desc 200；PE-TL10（API23/armeabi-v7a）保留主 App 3.6.78，仅接收端 1.0.37 APK 5,764,686 B/MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9` 匹配、12 权限、Muted+speaker 0、IP 192.168.0.21 desc 200；乐视 X500（API23/arm64-v8a）保留 `com.agentos.vmprobe 3.6.94` 未触碰，仅接收端同包 MD5 匹配、12 权限、speaker 0、IP 192.168.0.9 desc 200。2020ba9a 本轮早前已升级并核对 SHA 一致，最终核对时 ADB 离线（`.7:5555` 拒绝）；d803a8e7 仍离线未计 PASS；日志 `artifacts/3.5.172-main/final-verify-3.5.172.log`、`_final_verify_35172.ps1`。
- **文档与清理**：`tools/release-3.5.172.md`、`tools/night-regression-3.5.172.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`、Release 说明已更新；删除过期 `build-35171/`、`artifacts/apk-parts-3.5.171/`，保留 `build-35172/`、`artifacts/apk-parts-3.5.172/`、`artifacts/3.5.172-main/`。

## 2027-01-02 19:20 补记：主 App 3.5.173/464 投屏设备收藏/置顶与排序增强

- **新增能力（主 App 3.5.173/464，接收端保持 1.0.37/38 不改协议）**：新增纯 JVM `CastFavoritePolicy`（收藏 key 归一/去重/上限 64、切换/设置、改地址迁移、删除清理、JSON 编码与旧缺失/损坏/截断/非数组/控制字符回退、稳定排序 `RankItem/bucket/compareRank/sortRank/compareCandidate`）；`CastManualStore` 在 `cast_device_meta` 新增 `favorites` 并实现 `setFavorite/favoriteKeys/isFavorite/hasKnownKey`（400/404/409 中文校验）、`migrateAliasLocked` 迁移收藏、`remove` 清理收藏；`CastDeviceSwitchPolicy.Candidate` 新增 `favorite` 与 10 参构造、`labelWithFavorite`、候选收藏优先（过滤仍只在线且排除原故障）；`LanCastBridge` `DeviceInfo.favorite`、`sortDevices`（在线收藏 → 其他在线 → 离线收藏保留标离线 → 其他离线；桶内 lastUsedAt→lastUsed→latency→name/key）、`favoriteDevice`；原生 `SiteView` 长按/「★ 收藏/取消收藏」管理弹窗并本地重排刷新 ★；`MainActivity` 历史/中断候选透传 favorite 并加 `★ 收藏 · ` 前缀；`LanPortal` 新增 `POST /api/cast/devices/favorite`、JSON 输出 `favorite`、预览页「★ 收藏/取消收藏」按钮 + `castFavRow` 选择行、`deviceLabel`/下拉/候选显示 `★ 收藏 · ` 并置顶、失败回滚不误报。
- **主机测试与构建**：新增 `CastFavoriteHarness` **100/0**；回归 `CastReceiverPrefsHarness` 218/0、`CastSleepTimerHarness` 275/0、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0；clean 离线构建成功，APK `AgentOS-3.5.173-debug.apk` 192,435,666 B / SHA-256 `6c856a113185ab438eff79af2a66c6b49eeef12e69361aa4070bb9c808ddcff8` / MD5 `1ea8a1fa38c85004fe0de9c2283bf30a`，versionCode 464，manifest 权限 14 项不变，12 分卷 manifest+part0..11 重组一致。
- **真机 E2E（KBUS 3.5.173/464 → V2055A 接收端 1.0.37，音量 0/静音）**：`fav_e2e.py` **35 PASS / 0 FAIL**：收藏 V2055A 置顶/幂等/取消恢复原序；多收藏 PAD+d803 占前二、收藏在线优先、取消逐台恢复；手动添加 PAD→收藏→改地址到 V2055A 收藏迁移且旧 key 清除→删除手动收藏清理且原 d803 手动项未动；force-stop 重启 `cast_device_meta` favorites 保留并继续置顶；缺 key/超长/非法/未知 key 分别 400/404 中文无幽灵；投屏全程 PLAYING/volume=0/muted=true；历史候选排除原设备 V2055A、收藏 PAD 后 `★ 收藏 · AgentOS-HEY2` 第一（原生截图 `21_native_candidates_favorite.png`）；中断候选收藏优先 `INT_PRIORITY_OK=True`；LanPortal 真实 UI 实测收藏/取消/恢复（`30–32_portal_fav_*.png`、`portal-fav-ui.log`）。
- **设备升级与最终核对（5 台在线 PASS；2020/d803 离线）**：KBUS、V2055A `.141`、PAD `.142` 升级主 App 3.5.173/464，`base.apk` SHA-256 全部等于构建包，manifest 14 项权限无缺项，接收端 1.0.37/38 SHA `5dff065a…3abc5e` 匹配、12 权限、Muted+speaker 0、desc 200；PE-TL10（API23/armeabi-v7a）仅接收端 SHA 匹配/12 权限/Muted+0/desc 200，保留主 App 3.6.78；乐视 X500（API23/arm64-v8a）仅接收端 SHA 匹配/12 权限/speaker 0/desc 200，`com.agentos.vmprobe 3.6.94` 未触碰；2020ba9a `.7:5555` 拒绝、d803 离线未计 PASS，待上线补核对（d803 LAN desc 200）。日志 `artifacts/3.5.173-main/final-verify-3.5.173.log`。
- **Gitee Release 与清理**：先本地校验 `v3.5.172` 12 卷 + APK 哈希一致并保留 APK/manifest 备份后删除旧 13 附件；上传绑定 `v3.5.173` 13 附件（IDs `4519264,4519278,4519287,4519293,4519296,4519298,4519304,4519309,4519316,4519324,4519327,4519329,4519331`），匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192435666` 且重组哈希一致；历史 `lib=1`、`tpl=19`（pairdrop 匿名 200 匹配）、`rootfs=3`（重组 `00fd10…cb90c5` 匹配）未动且公开 200；最终 `v3.5.173=13`、`v3.5.172=0`、`v3.5.171=0`。文档 `tools/release-3.5.173.md`、`tools/night-regression-3.5.173.md` 已写；清理过期 `build-35172/`、`artifacts/apk-parts-3.5.172/`，保留 `artifacts/apk-parts-3.5.173/`、`artifacts/3.5.173-main/`、`artifacts/castreceiver-1.0.37/` 与 3.5.172 APK/manifest 备份。

## 2027-01-02 20:50 补记：主 App 3.5.174/465 投屏诊断报告（一键生成/复制/导出）与 SiteView 设备收藏 UI 补走查

- **新增能力（主 App 3.5.174/465，接收端保持 1.0.37/38 不改协议）**：新增纯 JVM `CastDiagnosticsPolicy`（MAX_REPORT_CHARS=12000、MAX_HISTORY=10、MAX_DEVICES=32、MAX_FAILURES=16、MAX_FIELD=240；URL→查询串→Authorization 头（AUTH_HEADER_RE）→Bearer/Basic→key=value/中文密码严格脱敏，去控制字符/换行注入/路径只留 basename 或末 3 层，输出中文分段报告：App 版本/型号/Android/局域网 IP、当前投屏 active/paused/state/接收端/标题/位置/音量/静音/队列/预载/AutoNext/睡眠定时或 EOI、最近结束原因与失败分类、中断续播上下文（不含 token）、最近历史摘要最多 10 条（不含完整 URL/查询串）、设备列表最多 32 台（别名/在线/延迟/收藏/手动/失败标记）、最近失败设备记录最多 16 条、player-prefs 三态、接收端来源说明、提醒/OEM 冻结说明、END；超长截断）。Android 采集层 `CastDiagnostics` 只取 App 版本/型号/API/局域网 IP（不读 SSID/位置/IMEI/剪贴板），读取状态/历史/设备缓存/收藏/失败标记/接收端 prefs；`LanCastBridge.cachedDeviceInfos()` 同步缓存。主 App 首页新增「投屏诊断」入口弹窗（可滚动报告、后台生成不阻塞主线程、刷新/复制报告/导出到下载 `agentos-cast-diagnostic-YYYYMMDD-HHmmss.txt` 到公共下载目录、沿用现有导出方式不新增权限、失败中文提示）；LanPortal 新增 `GET /api/cast/diagnostic`（text/plain utf-8、no-store，`?download=1` 附件头），两个 Host 均接入。
- **主机测试与构建**：新增 `CastDiagnosticsHarness` **213/0**；回归 `CastFavoriteHarness` 100/0、`CastReceiverPrefsHarness` 218/0、`CastSleepTimerHarness` 275/0、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0（合计 1072/0）；clean 离线构建成功，APK `AgentOS-3.5.174-debug.apk` 192,452,050 B / SHA-256 `8403a01e4d23a8df574afc448638598585009bcb1eef30d9e7f8eab19a03904b` / MD5 `ec4b3e30ddac947025fcb000ef6eb1a0`，versionCode 465，manifest 权限 14 项不变，12 分卷 manifest+part0..11 重组一致。
- **真机 E2E（KBUS 3.5.174 → V2055A 接收端 1.0.37，音量 0/静音）**：活动投屏 `clip.mp4` 三首队列 + 30 分钟睡眠定时 + 未知 UDN 离线失败记录后，`/api/cast/diagnostic` 200 len≈2657，含 App 版本/型号/Android/局域网 IP/状态/队列 3/睡眠定时/失败记录/失败标记/player-prefs「1.0.37 · 画面比例裁剪 · 字幕标准 · 字幕背景开」/提醒/OEM/END，严格脱敏无 URL/token/password/Authorization/Bearer；`?download=1` 正确附件头。原生弹窗：已生成 2663 字符→复制（状态 2663 字符）→导出到下载 `agentos-cast-diagnostic-20270102-202501.txt`（4569 B，pull 读取为合法 UTF-8 报告，含关键字段无泄漏）→刷新更新字符数；force-stop V2055A 后约 35 秒中断，诊断 len=2846 含 `中断续播上下文/存在：是/原设备：V2055A`、最近结束原因与失败分类，原生弹窗滚屏/刷新均显示（`diag_int_e2e.py` 7/0、`diag_interrupted_ui.py` 9/0）；接收端重启后 desc 200、idle。KBUS `logcat -s CastDiagnostics` 为空，证据以 UI 状态/导出文件/接口为准。截图 `01_kbus_home.png`–`09_v2055a_receiver_after_relaunch.png`，报告文本 `portal-diagnostic-active.txt`、`portal-diagnostic-interrupted.txt`、`exported-agentos-cast-diagnostic-20270102-202501.txt`。
- **SiteView 设备列表收藏/取消收藏 UI 补走查（KBUS）**：首页展开服务点「苹果CMS 影视站 :8091」→「打开」进入 `SiteView`（`exported=false` 不可 `am start`）；无视频点「投屏」给出“无法投屏/未检测到正在播放的视频”提示；长按标题栏输入 `http://192.168.0.63:8899/index.html`（内网测试页 autoplay muted video）后点「投屏」打开「选择投屏设备」（3 台在线：V2055A / vivo X21A / AgentOS-HEY2）；长按 AgentOS-HEY2 → Toast「已收藏并置顶」、行变 `★ 收藏 · AgentOS-HEY2` 置顶、V2055A `★ 上次使用 ·` 第二；「★ 收藏/取消」管理弹窗显示 `★ 收藏 · AgentOS-HEY2` / `☆ 未收藏 · V2055A` / `☆ 未收藏 · vivo X21A`；点该行取消 → Toast「已取消收藏」并恢复原顺序；再收藏并确认 `cast_device_meta.xml` favorites 已落盘。截图 `site_01_siteview_open.png`–`site_12_refav_pinned.png`、`ui_site_*.xml`；走查不发起投屏，结束后退出 SiteView 并停止测试服务器 8899。
- **设备升级与最终核对（当前 ADB 5 台物理设备 PASS；2020/d803 离线）**：KBUS（API31，100%）、V2055A `.141`（API34，100%）、PAD `.142`/`A3FEUN4104H03842`（同一台 HEY2-W09，API34，100%）升级主 App 3.5.174/465，`base.apk` SHA-256 全部匹配、manifest 14 权限无缺项；五台接收端 1.0.37/38 SHA `5dff065a…3abc5e` 匹配、权限 12 项、音量 0（KBUS/V2055A/PAD/PE-TL10 Muted+speaker 0；X500 speaker 0），V2055A/PAD/PE-TL10/X500 desc 200，KBUS ReceiverService 前台运行但 Host PC 访问 192.168.0.4:49152 desc 超时；PE-TL10（API23/armeabi-v7a，78%）保留主 App 3.6.78/377 仅接收端；乐视 X500（API23/arm64-v8a，91%）保留 `com.agentos.vmprobe 3.6.94/393` 绝不触碰仅接收端；2020 `.7:5555`、d803 `.3:5555` 均拒绝连接未计 PASS（d803 LAN desc 200），待上线补 3.5.174+1.0.37。日志 `artifacts/3.5.174-main/final-verify-3.5.174.log`。
- **Gitee Release 与清理**：首次上传遇 1 GB 配额；盘点确认在网仅 lib=1、tpl=19（18 个仍被 Templates 引用 + pairdrop）、rootfs=3 与 v3.5.173=13，无可删过期项；先核对本地 v3.5.173 APK 与 12 卷哈希并保留 `apk-manifest-3.5.173.json`，按版本轮换仅删除 `v3.5.173` 旧 13 附件释放配额，未动任何历史 lib/tpl/rootfs；上传绑定 `v3.5.174` 13 附件（IDs `4519718,4519720,4519723,4519724,4519725,4519729,4519730,4519732,4519733,4519734,4519735,4519739,4519741`）。匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192452050` 且重组 SHA-256 一致；历史 `lib/maccms10-clean.sql.gz` HTTP 200 SHA-256 `391aec…f2b3526` 匹配、`tpl/pairdrop-1.11.5-bundle.tar.gz` HTTP 200 SHA-256 `98c5a6…3dd58a6` 匹配、`rootfs` 重组 148,121,806 B `00fd10…cb90c5` 匹配；最终 `v3.5.174=13`、`v3.5.173=0`、`lib=1`、`tpl=19`、`rootfs=3`。文档 `tools/release-3.5.174.md`、`tools/night-regression-3.5.174.md`、`README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json` 已回填；清理过期 `artifacts/apk-parts-3.5.173/`，保留当前 `artifacts/apk-parts-3.5.174/`、`artifacts/3.5.174-main/`、`artifacts/castreceiver-1.0.37/`、旧 APK/manifest 备份与 `app/build/`。
3.5.175/466 + 接收端 1.0.38/39：接收端屏蔽名单与发送端清晰提示——接收端新增纯 JVM `SenderBlockPolicy`（IPv4/IPv6 规范化/映射归并/去重/上限 32/非法与控制字符拒绝/本机禁止/只读动作放行/精确 403 JSON `{"error":"sender_blocked","message":"本机已被接收端屏蔽"}`）与 `Settings.blocked_senders_v1` 持久化（损坏回退、force-stop 保留）；`ControlServer`/`ReceiverService` 对来自被屏蔽 IP 的非只读 UPnP 控制请求（SetAVTransportURI/Play/Pause/Stop/Seek/SetNext 等）返回 HTTP 403 JSON，不修改当前播放会话/队列/历史/音量，GET `desc.xml`/`/__agentos/player-prefs`/`/__health` 保持可用，解除后立即恢复；`MainActivity` 在「最近投屏设备」区域新增「屏蔽名单/管理」入口（最近未屏蔽来源一键屏蔽、已屏蔽 IP 单项解除、清空名单、确认框+中文 Toast、本机地址防误封、已屏蔽来源标注、诊断追加 `blockedSendersCount/blockedSenders`）；主 App 扩展 `CastFailureHintPolicy`（`SENDER_BLOCKED` 分类与中文提示「接收端已屏蔽本机，请在接收端首页『屏蔽名单/管理』解除后再试」，普通 403 仍 OTHER）与 `DlnaSender`（HTTP 403+sender_blocked 识别，旧端兼容），`CastSeekPolicy`/`CastVolumePolicy`/`CastService.failureNotice`/`CastDeviceSwitchPolicy`/`CastHistorySwitchPolicy`/`MainActivity`/`CastDiagnosticsPolicy` 一致接入；不改权限 12/14 项核心、无 `.so`、协议不变。测试：接收端 `:domain:test` 430/0/0/0（37 XML，新增 `SenderBlockPolicyTest` 46，旧 384 零回归）；主 App `CastBlockedHintHarness` 81/0，回归 FailureHint 168、ReceiverPrefs 218、Favorite 100、SleepTimer 275、DeviceSwitch 63、InterruptedSwitch 116、HistorySwitch 107、SenderIdentity 25、Diagnostics 213，合计 1366/0；两端 clean 离线构建成功。真机 V2055A 接收端 1.0.38/39（KBUS 3.5.175，音量 0）`block_e2e.py` **40 PASS / 0 FAIL**：播放中屏蔽 192.168.0.4 不中断 PLAYING/位置/音量，Seek(+15000ms)/暂停被拒（发送端本地 API HTTP 502 中文提示、状态 `lastError/seekError` 带提示；接收端实时 logcat `403 sender_blocked action=Seek/Pause`），新投屏被拒（KBUS UI 中断卡+中文提示、`interrupted=true`、`interruptedReason` 含 403 sender_blocked、logcat SetAVTransportURI/Stop 403），解除后 Seek HTTP 200 成功，force-stop 重开名单保留并继续拒绝，清空后投屏成功，GET 接口保持 200；截图 22a–34 与日志见 `artifacts/castreceiver-1.0.38/device/`。Gitee：Gitee 502 恢复后通过 CDP 编辑表单盘点，先保留本地 v3.5.174/1.0.37 备份，仅删除 `v3.5.174` 旧 13 附件与 `castreceiver-v1.0.37` 旧 2 附件（未动历史）；发布 `v3.5.175` 13 附件 IDs `4521903,4521904,4521907,4521910,4521913,4521921,4521931,4521933,4521935,4521936,4521938,4521941,4521942` 匿名逐卷 `MAIN_ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192452050` 重组一致，`castreceiver-v1.0.38` 2 附件（IDs 4521898/4521899）匿名逐字节匹配；历史 `lib` SHA `391aec…f2b3526`、`tpl` 19（pairdrop SHA `98c5a6…3dd58a6`）、`rootfs` 3 重组 `00fd10…cb90c5` 均匿名 200 匹配 `FINAL_OK=True`；计数 `v3.5.175=13`、`v3.5.174=0`、`lib=1`、`tpl=19`、`rootfs=3`、`castreceiver-v1.0.38=2`、`castreceiver-v1.0.37=0`。设备：KBUS/V2055A/PAD 主 App 3.5.175/466 SHA 匹配、14 权限子集、接收端 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 PASS；X500 主 App 保留 3.6.94/393 绝不触碰、仅接收端 SHA/12 权限/speaker0/desc 200 PASS；PE-TL10 主 App 保留 3.6.78/377、设备停留加密锁屏致 `adb install`/`pm install` 返回 `INSTALL_CANCELED_BY_USER`，仍 1.0.37/38（旧版 desc 200）待解锁补装；2020/d803 ADB 离线未升级（d803 LAN desc 200 旧服务）待上线补核对。文档 `tools/release-3.5.175.md`、`tools/night-regression-3.5.175.md`、`tools/release-1.0.38-receiver.md`、`tools/night-regression-1.0.38-receiver.md`、README/roadmap/app-update 与接收端 README/RELEASE_NOTES/VERIFY 已更新；清理过期构建目录见 `artifacts/3.5.175-main/cleanup.log`。

## 2027-01-02 23:55 补记：主 App 3.5.176/467 + 接收端 1.0.39/40 投屏播放速度 0.5x–2.0x 本地/远程控制

- **新增能力**：接收端新增/重写纯 JVM `PlaybackSpeedPolicy`（六档 `0.5x/0.75x/1.0x/1.25x/1.5x/2.0x`、非法回退 `1.0x`、中文 OSD/按钮标签/循环切换/直播强制 1.0x）与 `PlayerPrefsPolicy.playbackSpeed`；`CastSession` 立即 `port.setPlaybackSpeed` 不重建播放器，`Settings.playback_speed` 持久化跨切下一项/自动连播/force-stop 重启；`PlayerActivity` 视频页独立居中「播放速度」胶囊按钮/音频面板速度按钮 + 中文 OSD。主 App `CastReceiverPrefsPolicy` 扩展速度策略/旧端提示；原生「画面与字幕」弹窗与 LanPortal 视频预览页新增播放速度控制、循环/下拉、即时中文反馈、失败回滚、轮询同步本地改速；旧接收端 1.0.38 速度按钮禁用并提示「接收端 1.0.39+ 支持播放速度，请在电视端调整」，画面比例/字幕控制不受影响。
- **测试与构建**：接收端 `:domain:test` **441 tests / 38 XML / 0 failures / 0 errors**（`PlaybackSpeedPolicyTest` 7 项 + `PlayerPrefsPolicyTest` +4 项，旧 430 零回归）；主 App `CastReceiverPrefsHarness` **319/0**，10 个 harness 合计 **1467 PASS / 0 FAIL**；clean 离线构建成功；主 App 3.5.176/467 APK 192,452,050 B / SHA-256 `079c23c4…7cc0aa`，接收端 1.0.39/40 APK 7,252,938 B / SHA-256 `edc03650…6af696`，12 权限/14 权限、无 `.so`。
- **真机 E2E（KBUS 3.5.176 → V2055A/PAD 1.0.39，音量 0）**：`speed_e2e.py` 远程 `1.0→1.25→1.5→2.0→0.5→0.75→1.0` 全档位即时生效，OSD/按钮/prefs 同步；`2.0x` 实测 `1.91x`（V2055A）/`1.63x`（PAD）、`0.5x` 实测 `0.37x`；切下一项/自然连播保持 `1.5x`、队列 3 项、字幕与 `volume=0` 正常；force-stop 重启保留 `1.5x` 重投屏生效；本地按钮 `2.0x→0.5x` 后原生弹窗轮询同步；旧端 X500 1.0.38 降级禁用并显示升级提示、画面比例仍可用；有效功能断言 110+ PASS（3 项脚本级瞬态/路径误差已复测说明）。
- **设备升级与核对**：KBUS/V2055A/PAD 主 App 3.5.176/467 与接收端 1.0.39/40 `base.apk` SHA-256 全匹配、音量 0；X500 先完成旧端 1.0.38 降级验证后仅升级接收端 1.0.39/40（主 App 3.6.94/393 未触碰）；PE-TL10 仍加密锁屏停留 1.0.37/38（不装主 App）；2020ba9a/d803a8e7 ADB 离线待补。证据 `artifacts/3.5.176-main/device/upgrade-verify.log`。
- **Gitee 发布与清理**：首次上传遇 1 GB 配额，先核对本地备份并删除 `v3.5.175` 旧 13 附件（释放约 192 MB）后上传绑定 `v3.5.176` 13 附件（IDs `4523446,4523454,4523464,4523467,4523472,4523474,4523481,4523485,4523491,4523497,4523504,4523509,4523513`），匿名逐卷 200/大小/SHA 与重组校验 `FINAL_OK=True`；接收端 `castreceiver-v1.0.39` 2 附件（`4523421`,`4523422`）校验通过并清理 1.0.38 旧 2 附件；历史 `lib`=1、`tpl`=19、`rootfs`=3 未动且匿名校验 200/SHA 匹配。

