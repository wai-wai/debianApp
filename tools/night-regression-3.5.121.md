# 3.5.121 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111~3.5.121 积累的主 App 真机回归，重点验收 3.5.121 两条主线：① maccms 影视站去会员入口/会员页面幂等自愈（`MaccmsSiteGuard` + `assets/tpl/maccms-site-guard.{js,css,sql,sh}`；启动/安装/片库导入/打开站点/手动修复五条触发；`mac_group` 用户组与分类授权补齐；nginx 会员路由 302 回首页；前端守卫脚本兜底）；② A3FEUN SSDP 发现超时修复（低分虚拟网卡过滤、单网卡两轮早停、`DISCOVER_WAIT_MS` 3000→5000）。并保留 3.5.120 播放列表投屏连播、3.5.119 完整遥控面板、3.5.118 共享文件投屏与图片、3.5.117 通知栏控制/低电保护、3.5.116 自动连播、3.5.115 DASH/字幕、3.5.114 前台服务回归。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.121.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）~3.5.120（411）、3.5.121（412）。本版安装 `build-35121/app/outputs/apk/debug/app-debug.apk`（`192,028,805 B`，SHA-256 `9f6be15cafb8e123a7973fa99f77878959e84e4236baae2ca5de363a9b5e2bb0`）。
- 五号机在 3.5.111~3.5.120 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.121 夜间回归）」。
- 3.5.121 maccms 自愈三条路径（站点打开自动修复、服务详情手动修复、App 启动自愈）已在真机确认详情页 200 正常；本清单第 2 节为上线后复核与补充逐页结果，其余投屏/服务项沿用既有清单，不提前勾选。
- 接收端 1.0.4（沿用 3.5.120，本轮无改动）：`artifacts/castreceiver-1.0.4/AgentOS-CastReceiver-1.0.4.apk`（`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，versionName 1.0.4 / versionCode 5）。
- 准备 PC 侧源站/ Mock DMR 沿用 `artifacts/cast111-test` 与 `tools/night-regression-3.5.120.md` 第 0 节；PC 防火墙/同网段、手机代理 `:8170`/回调 `:8180` 互通确认同 3.5.120。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.121\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.121.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35121/app/outputs/apk/debug/app-debug.apk` 成功（如为 Android 10 出现外部来源确认页，按既有流程自动点掉；不要等待人工点击）。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.121`、`versionCode=412`；`dumpsys package com.agentos.vmprobe | Select-String FOREGROUND_SERVICE_MEDIA_PLAYBACK` 命中；APK manifest CastService `foregroundServiceType=0x00000002`（mediaPlayback）。
- [ ] `dumpsys package com.agentos.castreceiver` 显示 `versionName=1.0.4`、`versionCode=5`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.xml`、`logcat-01-startup.txt`、`dumpsys-services-01.txt`、`dumpsys-notification-01.txt`、`dumpsys-power-01.txt`、`dumpsys-wifi-01.txt`。
- [ ] logcat 出现 `MaccmsSiteGuard` / `site-guard` 启动自愈记录；maccms 服务详情页出现「站点守卫」卡片与状态摘要。

## 2. 3.5.121 核心：maccms 去会员入口/会员页面幂等自愈（真机复核）

- 前置：主 App 3.5.121 / 412 安装启动；maccms 服务（8091）已装并导入片库。守卫日志在 `rootfs/var/log/agentos-site-guard.log`。
- [ ] **故障注入复现**：在 rootfs 内 `DELETE`/清空 `mac_group` 并清 PHP 模板缓存，WebView/浏览器打开任意详情页 → 复现跳到 `/index.php/user/index`（会员中心）或「请升级会员/没有权限访问此数据」。保存 `logcat-guard-before.txt`、`site-before.png`。
- [ ] **路径① 站点打开自动修复**：回到 SiteView 重新打开影视站（触发 `heal("startup"/站点打开)`），清缓存重载后详情页/分类页 200 正常，无会员中心跳转；页面无会员/充值/邀请入口与弹窗；`mac_group` 已补齐（group_id 1/2/3 存在），分类授权 `UPDATE` 生效。保存 `site-after-autoguard.png`、`logcat-guard-auto.txt`。
- [ ] **路径② 服务详情手动修复**：maccms 服务详情「站点守卫」卡片点「修复网站」（`heal("manual")`），提示修复完成，回首页后详情页 200 正常；`agentos-site-guard.css/js` 已注入模板并带版本戳。保存 `site-after-manual.png`、`logcat-guard-manual.txt`。
- [ ] **路径③ App 启动自愈**：强杀重启 App，`heal("startup")` + 后台重试 `startup-retry*` 跑完后详情页 200 正常；重复一次确认幂等（第二次不重复写文件、无报错）。保存 `logcat-guard-startup.txt`。
- [ ] **nginx 会员路由**：直接访问 `/index.php/user/index`、`/user/...` → 302 回首页 `/`；换皮肤/重装模板后 `maccms-shared.conf` 内嵌规则仍生效。
- [ ] **前端守卫兜底**：人为缓存回退或换皮肤后，残留会员入口/弹窗在渲染时被 `agentos-site-guard.js` 清掉；`bottom-nav.js` 无「会员」tab。
- [ ] **幂等与备份**：`.bak-agentos-guard` 备份存在；重复执行守卫不改写内容相同的文件；`type-grant.sql` 的 `INSERT mac_group` 不重复插入冲突。
- [ ] **回归**：片库导入（在线全量 / Download 本地 SQL）前后 `heal("vod-import-pre"/"vod-import")` 正常；导入后详情页仍 200；后台随机密码不变。

## 3. 3.5.121 核心：SSDP 发现超时修复（真机复核）

- [ ] **网卡过滤**：logcat 见 SSDP 只绑定 Wi-Fi/热点/以太网接口，`rmnet/dummy/tun` 等低分虚拟网卡不发组播；单网卡两轮（首轮 550ms）拿到应答即早停。
- [ ] **发现耗时/设备**：投屏设备列表打开后 5s 内列出局域网 TV/盒子（含「AgentOS 投屏」名称/IP）；对比 3.5.120 不再出现 3s 空列表；`LanCastBridge.DISCOVER_WAIT_MS=5000` 窗口内完成。保存 `logcat-ssdp.txt`、`cast-devices.png`。
- [ ] **回归投屏**：选真实接收端 1.0.4 起播 MP4/HLS 正常，暂停/继续/Seek/停止链路通过；切换设备与上次设备记忆正常。

## 4. 3.5.120 核心：LanPortal 共享文件夹音视频播放列表投屏连播（五号机待补验）

- 前置：主 App 3.5.121 / 412；`PORT=8086`；共享目录放同目录 3 集短媒体 `plt/ep1.mp4`、`plt/ep2.mp4`、`plt/ep3.mp4`（6s 或更短 MP4/MP3），保留 80s `demo-video.mp4`、20s `demo-audio20.wav`、`bad.jpg`。真实接收端 1.0.4 保持前台。
- [ ] **状态字段与 lastEnd**：投 `plt/ep1.mp4` 中 `GET /api/cast/status` 返回 `path/playlistIndex/currentKind/udn/lastEnd`；自然播完后 `lastEnd.reason=completed`；再次 start 后 `lastEnd=null`；手动停止/低电/中断/失败分别核对 `reason` 与 `title/path`。
- [ ] **顺序 ep1→ep2→ep3 与末集停止**、**列表循环 ep3→ep1**、**单曲循环重复当前项**、**随机不重复卡死**、**自动连播关闭播完即止**、**手动停止/低电/中断/失败不误触发**、**刷新恢复后继续**：逐项按 3.5.120 清单第 2 节验收，保存对应截图与 `logcat-playlist-*.txt`。
- [ ] **3.5.119 控制面板回归**：暂停/继续、Seek 30000、音量/静音、刷新恢复、切换设备保 `playlistIndex`、停止回退本地。

## 5. 既有版本回归（沿用 3.5.120 清单）

- [ ] **3.5.119**：`/api/cast/control` pause/resume/toggle/seek/volume/mute；`/api/cast/status` 全字段；预览页进度/暂停/音量/静音/切换设备/刷新恢复；图片页仅状态/停止/切换；接收端 1.0.4 GIF 动画与图片拟合切换；maccms 会话 control/stop 409 与 token 访问控制回归。
- [ ] **3.5.118**：共享文件夹视频/音频/图片一键投屏；token HEAD/Range/206、错 token/换文件/穿越拒绝；maccms 互斥 409；直连低电停止与禁止新建；手机/电脑双端 UI。
- [ ] **3.5.117**：通知栏暂停/继续/下一集/停止、点击通知回 SiteView、低电停止投屏释放锁、低电禁止新建、恢复后手动重投；`MainActivity.triggerLowBattery` 真机路径。
- [ ] **3.5.116**：MP4/HLS 三集自动连播到末集提示；开关关闭 completed；手动停止/远端提前停止不触发；hang 超时/nofn 兜底。
- [ ] **3.5.115**：DASH 代理 + 字幕/音轨；BaseURL/SegmentList mock；标准 MKV；接收端停止。
- [ ] **3.5.114**：FGS mediaPlayback；Home/息屏存活；通知/面板/退出清理；诊断与复制。
- [ ] **3.5.113**：maccms dplayer 同步、上次设备、HLS/MP4 投屏、失败回退、GENA 兜底、FLV。

## 6. 证据落盘与收尾

- [ ] `artifacts/night-3.5.121/` 包含：`01-startup.png`、`site-*.png`、`cast-devices.png`、`ui-*.xml`、`logcat-*.txt`、`dumpsys-*.txt`、`device-info.txt`。
- [ ] 回填 `tools/release-3.5.111.md`~`tools/release-3.5.121.md`、`README.md`、`tools/roadmap-remaining.md`：把五号机待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 不改动已发布 tag `v3.5.116`~`v3.5.120` 与对应代码提交。

## 7. 本轮执行记录（2026-12-28）

- 已通过：
  - 四机 UI 模拟点击安装最终 clean 包（412 / 3.5.121，SHA-256 `9f6be15c…`）：`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`、`d803a8e7` 均 `versionName=3.5.121 / versionCode=412`，设备 `base.apk` hash 与本包一致。
  - maccms 自愈（`2020ba9a`）：删 `mac_group` + 清缓存复现「请升级会员」→ 站点打开自动修复 / 服务详情「修复网站」/ App 启动自愈三条路径均恢复详情页 54246B（`DB-OK | NGINX-OK`，groups=3）；`/index.php/user/index.html`、`/user/index`、`/index.php/user/notify.html`、`/index.php/user/plays.html` 全部 302 回首页；SiteView 首页/详情/分享/播放与 HTTP 首页/分类/搜索页无会员入口、无邀请/VIP/充值弹窗。
  - KBUS 已装 maccms：启动自愈 `changed=14 ok=true DB-OK | NGINX-OK`，`/index.php/user/index.html`、`/user/index` 302 回首页（根路径当前返回空 body 200，属该机站点数据现状，未在本轮修复范围）。d803 未安装 maccms（不适用）；A3FEUN 后续离线。
  - SSDP：`A3FEUN` `/api/cast/devices?refresh=1` **1.38s** 返回设备（旧版 ~3.4s 空列表）；`2020ba9a` 0.87s、`KBUS` 1.81s（3 台）、`d803` 0.77s 均正常。
  - LanPortal 四机均 HTTP 200：`2020ba9a` 192.168.0.142:8087（密码同前）、`KBUS` 192.168.0.145:8086、`A3FEUN` 192.168.0.83:8086、`d803` 192.168.0.143:8087。
- 未完成（保持待补，不冒充通过）：投屏发送端→接收端视频起播/暂停/Seek/停止全链路（A3FEUN 接收端在重启 App 前离线，且接收端应用需重新启动）、3.5.120 播放列表自动连播真机回归、3.5.119 遥控面板/图片投屏真机回归、3.5.117 低电保护真机路径、3.5.118 token 访问控制回归、LanPortal 各页面功能全量点击回归。
- 证据：`artifacts/3.5.121-real/`（安装输出、日志、截图）与 `artifacts/apk-parts-3.5.121/`（分卷/ manifest）、`artifacts/_verify-35121.log`（Gitee 匿名校验 all_ok=True）。

## 附：常用采集命令

```powershell
$adb = 'D:\android\sdk\platform-tools\adb.exe'; $dev = '2020ba9a'
& $adb -s $dev shell dumpsys package com.agentos.vmprobe | Select-String 'versionName=|versionCode='
& $adb -s $dev shell run-as com.agentos.vmprobe cat rootfs/var/log/agentos-site-guard.log
& $adb -s $dev shell dumpsys activity services com.agentos.vmprobe | Select-String 'CastService|isForeground|foregroundId'
& $adb -s $dev shell 'cat /proc/net/tcp' | Select-String 'EA1F'
& $adb -s $dev shell screencap -p /sdcard/s.png; & $adb -s $dev pull /sdcard/s.png .\shot.png
& $adb -s $dev logcat -d -v time | Select-String 'CastService|CastProxy|DlnaSender|SiteView|MaccmsSiteGuard|site-guard|LanCastBridge|LanPortal|castmedia'
```
