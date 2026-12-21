# 3.4.85 发版说明

- 版本：versionCode 277 / versionName 3.4.85
- APK：app-debug.apk，152,711,797 B，sha256 8b12c1633a6c45202e475a61f17040b5fcfc24af7126301c84316e37f32ef299（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.85/apk.part0（83886080 B，sha256 1c836321906d9360cd6da740bdc91635641a03287b247a04702d4afbe3528cc8）、apk.part1（68825717 B，sha256 107f31a1fca5ee27dec44772545f9debfe122686bb7758f31dad6e661abf7bd4）、apk-manifest.json

## 变更

1. **代理订阅自动更新**（`MainActivity.java`）：
   - pref `mihomo` 新增 `sub_auto`（默认开）与 `sub_at`（上次成功拉取时间 ms）。`maybeAutoRefreshSub()`：面板可见、开关开、订阅是 http(s) 且非分享链接、距上次 ≥ 12 小时（或从未记录）时，先提示「超过 12 小时没更新订阅，正在自动重拉…」，线程里最多 8 次 × 0.8s `PUT http://127.0.0.1:9090/providers/proxies/sub`，成功走 `fetchSubHealth` 回调确认节点并 toast「订阅自动更新 ✓ N 个节点」、写 `sub_at`、刷新面板文字；全失败也写 `sub_at` 避免每 10 分钟反复重试，并提示手动刷新。
   - `refreshSubAndReport` 成功分支也写 `sub_at`；`miDelayCheck.run()` 在测速后顺带调 `maybeAutoRefreshSub()`。
   - 面板新增「订阅自动更新：已开（超过 12 小时自动重拉一次 · 上次 MM-dd HH:mm · 点一下关）/ 已关（上次 … · 点一下开）」开关行，打开面板时若到点会自动触发一次。
2. **新模板 Caddy 网站服务器**（key `caddy`，端口 8088，目录 `/opt/caddy`，约 16 MB）：
   - 包：`caddy_2.11.9_linux_arm64.tar.gz`（GitHub 官方 release，sha256 `5e377cff994fc9362a6fcf695c53f226cfca3a3ef85bd3a3687cf252d6310165`，已传 Gitee tpl 附件 id 4231059），走 `preferGitee` 通道。
   - after：解包 `caddy` 并赋权 → 写 Caddyfile（`{ admin off; persist_config off }` + `:8088 { root * /opt/caddy/www; file_server browse }` 并 `./caddy fmt --overwrite`）→ 写中文默认页 `www/index.html` → 写 `serve.sh`（`export PATH/HOME/GOMAXPROCS=2/XDG_DATA_HOME/XDG_CONFIG_HOME` + `exec ./caddy run --config /opt/caddy/Caddyfile --adapter caddyfile`）→ `sh -n` → `./caddy validate` → `grep -qF ':8088' Caddyfile`。
   - **真机踩坑**：初版 serve.sh 不设 GOMAXPROCS，Caddy 启动首行 warn `failed to set GOMAXPROCS: open /dev/cpuctl/cpu.cfs_quota_us: no such file or directory`，被 App 日志体检按 `no such file` 误判成「要启动的文件不在了」，详情页一直显示报错横幅；serve.sh 加 `export GOMAXPROCS=2` 后 Go 不再读 cgroup 配额，假警告消失；顺带加 `persist_config off` 并 `caddy fmt`，日志 0 报错、0 格式警告。
   - `storeIcon` 增 `caddy → Icons.GLOBE`；`sizeMb` 增 16；服务商店共 15 个模板。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.85 / 277）**：
   - 订阅自动更新：把 cached `providers/sub.yaml`（3 个 direct 节点 MOCK-TWO-A/B/C）复制到 `/opt/caddy/www/sub2.yaml` 作自洽 mock 订阅源；打开代理详情页自动触发，mihomo 日志 `[TCP] mihomo --> 127.0.0.1:8088 match IPCIDR ... DIRECT`，`providers/sub.yaml` mtime 12:56:30，pref 写入 `sub_at=1797656190269`，面板显示「订阅自动更新：已开（超过 12 小时自动重拉一次 · 上次 12-19 12:56 · 点一下关）」；点一下切「已关」写 `sub_auto=false`，再点回「已开」。
   - Caddy：商店（15 个模板）搜 caddy → 卡片「:8088 · 需下 16 MB · 未安装」→ 安装 → 确认弹层 → 全新安装约 19.7 秒 → 详情页「端口 8088 · 运行中 · 刚起来」无报错横幅；`curl http://192.168.0.5:8088/` → 200 `Server: Caddy`，返回默认中文页；`/sub2.yaml` → 200；`/opt/caddy/Caddyfile` 已格式化（tabs + persist_config off），日志自 `maxprocs: Honoring GOMAXPROCS="2"` 起无 warn 误报。
   - 回归：一号机 8080 / 8085 / 8088 / 8091 / 5230 / 5060 / 4533 / 5255 / 9090 全部有响应（5060/4533 为 302，7890 代理口普通 GET 返回 400 属正常），9 个服务全在跑。
   - 双机装 clean 包：一号机 lastUpdateTime 12:54:25，二号机 12:54:43（期间一号机 vivo 又弹风险检测页，需先勾选「已了解应用的风险检测结果」再点「继续安装」，脚本第二次直接通过）。
4. **二号机（KBUSQGGE998HH6R4，Android 12）**：3.4.84 → 3.4.85 升级后概览正常（v3.4.85），原有 qBittorrent 8085、影视站 8091 返回 200；在二号机商店搜 caddy 全新安装（走 Gitee 附件下载 16 MB，18.8 秒装好）：详情页「端口 8088 · 运行中」，`http://192.168.0.158:8088/` → 200。

## Gitee

- tpl 发布（id 1464196）新增附件：caddy_2.11.9_linux_arm64.tar.gz（4231059）。
- 新建 Release v3.4.85（id 1477702），上传 apk-manifest.json / apk.part0 / apk.part1（附件 id 4231391 / 4231396 / 4231400）。
- 删除 v3.4.83（id 1477105）的 APK 附件（4229256 / 4229259 / 4229260），保持只留最近两版 APK：v3.4.84 与 v3.4.85。
- `dist/app-update.json` 现为 3.4.85 / 277（apkUrl 指向 v3.4.85 发布页）。