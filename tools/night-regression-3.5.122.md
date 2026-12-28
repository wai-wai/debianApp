# 3.5.122 夜间真机回归清单（五号机 `2020ba9a`）

> 目的：五号机上线后一次跑完 3.5.111~3.5.122 积累的主 App 真机回归，重点验收 3.5.122 主线：LanPortal 共享文件夹图片多选幻灯片/轮播投屏（目录页「图片轮播投屏」按钮选图跳 `/files/preview?path=首张&slide=路径\n路径`；预览页同目录/勾选集合 png/jpg/jpeg/gif/webp/bmp 最多 60 张、3/5/8/10/15 秒间隔、上一张/暂停/继续/下一张；复用 `/api/cast/start` `/api/cast/stop` 与既有 `/api/cast/*`；GIF 原动画适配；暂停切图不恢复自动播放）。并复核 3.5.121 maccms 自愈、SSDP 发现，保留 3.5.120 播放列表连播、3.5.119 遥控面板、3.5.118 共享文件投屏、3.5.117 通知栏/低电、3.5.116 自动连播、3.5.115 DASH/字幕、3.5.114 前台服务回归。
> 设备离线时不要空等；上线后先执行 `tools/night-regression-3.5.122.ps1` 做安装/启动/采集，再按本清单逐项验收并回填 release 文档与 roadmap。

## 0. 前置与保留标注

- 设备：五号机 `2020ba9a`（`192.168.0.5:5555`）。`adb devices -l` 确认在线后再开始。
- 待验版本：3.5.111（402）~3.5.121（412）、3.5.122（413）。本版安装 `build-35122/app/outputs/apk/debug/app-debug.apk`（`192,028,805 B`，SHA-256 `bcad7ad5bc1e05732febb57470c419b2b2dc74a84ffbf0475a5779698fb2fa90`）。
- 五号机在 3.5.111~3.5.121 发版时离线，对应 release/roadmap 中「五号机待补测」标注**保持原样，不得提前改为已验证**；只有本轮真机通过后才回填「五号机已验证（3.5.122 夜间回归）」。
- 3.5.122 图片轮播 AVD 无头浏览器已实测（`artifacts/3.5.121-real/slideshow-35122-test.log`），真机轮播全链路待补；本清单第 2 节为上线后真机复核，其余投屏/服务项沿用既有清单，不提前勾选。
- 接收端 1.0.4（沿用 3.5.120，本轮无改动）：`artifacts/castreceiver-1.0.4/AgentOS-CastReceiver-1.0.4.apk`（`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，versionName 1.0.4 / versionCode 5）。
- 准备 PC 侧源站 / Mock DMR 沿用 `artifacts/cast111-test` 与 `tools/night-regression-3.5.121.md` 第 0 节；PC 防火墙/同网段、手机代理 `:8170`/回调 `:8180` 互通确认同前。
- 证据目录：`D:\work\virtual\artifacts\night-3.5.122\`（脚本自动创建；以下截图均存此目录）。

## 1. 安装与启动自检（脚本自动完成）

```powershell
powershell -ExecutionPolicy Bypass -File D:\work\virtual\tools\night-regression-3.5.122.ps1
```

- [ ] `adb -s 2020ba9a install -r build-35122/app/outputs/apk/debug/app-debug.apk` 成功（如为 Android 10 出现外部来源确认页，按既有流程自动点掉；不要等待人工点击）。
- [ ] `dumpsys package com.agentos.vmprobe` 显示 `versionName=3.5.122`、`versionCode=413`；`dumpsys package com.agentos.vmprobe | Select-String FOREGROUND_SERVICE_MEDIA_PLAYBACK` 命中；APK manifest CastService `foregroundServiceType=0x00000002`（mediaPlayback）。
- [ ] `dumpsys package com.agentos.castreceiver` 显示 `versionName=1.0.4`、`versionCode=5`。
- [ ] 启动主 App 后等 8 秒，截图 `01-startup.png`，保存 `ui-01-startup.xml`、`logcat-01-startup.txt`、`dumpsys-services-01.txt`、`dumpsys-notification-01.txt`、`dumpsys-power-01.txt`、`dumpsys-wifi-01.txt`。
- [ ] logcat 出现 `MaccmsSiteGuard` / `site-guard` 启动自愈记录；maccms 服务详情页出现「站点守卫」卡片与状态摘要。

## 2. 3.5.122 核心：LanPortal 图片多选轮播投屏（真机复核）

- 前置：主 App 3.5.122 / 413；LanPortal `PORT=8086/8087`；共享目录放 2 张以上图片 `slide/pic1.jpg`、`slide/anim.gif`（含 GIF），同目录无其它大图干扰；真实接收端 1.0.4 保持前台。
- [ ] **目录页选图**：勾选多张图片后点「图片轮播投屏」，跳转 `/files/preview?path=<首张>&slide=<路径\n路径>`；类型限定 `png/jpg/jpeg/gif/webp/bmp`，超过 60 张截断前 60。保存 `slide-dir.png`、`slide-preview.png`。
- [ ] **间隔与控件**：预览页可选 3/5/8/10/15 秒/张；上一张 / 暂停轮播 / 继续轮播 / 下一张 控件可用；轮播中 `currentKind=image`、`mime=image/jpeg|image/gif`、`playlistIndex` 指向轮播序号。
- [ ] **自动切换**：选定间隔后自动按序切图，GIF 保留原动画；`/api/cast/status` 反映当前图片与轮播序号；停止后 `lastEnd.reason=stopped`。
- [ ] **暂停/切图保持暂停**：暂停轮播后点下一张/上一张切图，切完保持暂停态，不恢复自动播放；继续轮播后才按间隔自动切。
- [ ] **接口兼容**：轮播起播/切图/停止走既有 `/api/cast/start`、`/api/cast/stop`；与单图投屏、视频播放列表投屏/自动连播互不干扰；视频列表自动连播逻辑回归不变。
- [ ] **真机证据**：保存 `logcat-slide.txt`、`slide-after-next.png`、`slide-after-prev.png`、`slide-after-stop.png`；记录实际间隔、张数、接收端名称/IP。

## 3. 3.5.121 复核：maccms 自愈 + SSDP（沿用既有清单）

- [ ] **maccms 自愈复核**：删 `mac_group` + 清缓存复现会员跳转 → 站点打开自动修复 / 服务详情手动修复 / App 启动自愈三条路径恢复详情页 200；`/user/index` 等 302 回首页；`.bak-agentos-guard` 备份与幂等生效。
- [ ] **SSDP 复核**：`/api/cast/devices?refresh=1` 5s 内列出局域网 TV/盒子；低分虚拟网卡不发组播；`DISCOVER_WAIT_MS=5000` 窗口内完成；记录耗时与设备列表。
- [ ] **KBUS maccms 根路径空 body 200**：本轮结论为该机 php-fpm 未运行（服务运行态问题，非 App/守卫代码）；服务商店重启 maccms/PHP 后复测根路径与详情页 200。

## 4. 3.5.120 核心：LanPortal 音视频播放列表投屏连播（五号机待补验）

- 前置：主 App 3.5.122 / 413；共享目录放同目录 3 集短媒体 `plt/ep1.mp4`、`plt/ep2.mp4`、`plt/ep3.mp4`（6s 或更短 MP4/MP3），保留 80s `demo-video.mp4`、20s `demo-audio20.wav`、`bad.jpg`。真实接收端 1.0.4 保持前台。
- [ ] **状态字段与 lastEnd**：投 `plt/ep1.mp4` 中 `GET /api/cast/status` 返回 `path/playlistIndex/currentKind/udn/lastEnd`；自然播完后 `lastEnd.reason=completed`；再次 start 后 `lastEnd=null`；手动停止/低电/中断/失败分别核对 `reason` 与 `title/path`。
- [ ] **顺序 ep1→ep2→ep3 与末集停止**、**列表循环 ep3→ep1**、**单曲循环重复当前项**、**随机不重复卡死**、**自动连播关闭播完即止**、**手动停止/低电/中断/失败不误触发**、**刷新恢复后继续**：逐项按 3.5.120 清单第 2 节验收，保存对应截图与 `logcat-playlist-*.txt`。
- [ ] **3.5.119 控制面板回归**：暂停/继续、Seek 30000、音量/静音、刷新恢复、切换设备保 `playlistIndex`、停止回退本地。

## 5. 既有版本回归（沿用 3.5.121 清单）

- [ ] **3.5.119**：`/api/cast/control` pause/resume/toggle/seek/volume/mute；`/api/cast/status` 全字段；预览页进度/暂停/音量/静音/切换设备/刷新恢复；图片页仅状态/停止/切换；接收端 1.0.4 GIF 动画与图片拟合切换；maccms 会话 control/stop 409 与 token 访问控制回归。
- [ ] **3.5.118**：共享文件夹视频/音频/图片一键投屏；token HEAD/Range/206、错 token/换文件/穿越拒绝；maccms 互斥 409；直连低电停止与禁止新建；手机/电脑双端 UI。
- [ ] **3.5.117**：通知栏暂停/继续/下一集/停止、点击通知回 SiteView、低电停止投屏释放锁、低电禁止新建、恢复后手动重投；`MainActivity.triggerLowBattery` 真机路径。
- [ ] **3.5.116**：MP4/HLS 三集自动连播到末集提示；开关关闭 completed；手动停止/远端提前停止不触发；hang 超时/nofn 兜底。
- [ ] **3.5.115**：DASH 代理 + 字幕/音轨；BaseURL/SegmentList mock；标准 MKV；接收端停止。
- [ ] **3.5.114**：FGS mediaPlayback；Home/息屏存活；通知/面板/退出清理；诊断与复制。
- [ ] **3.5.113**：maccms dplayer 同步、上次设备、HLS/MP4 投屏、失败回退、GENA 兜底、FLV。

## 6. 证据落盘与收尾

- [ ] `artifacts/night-3.5.122/` 包含：`01-startup.png`、`slide-*.png`、`cast-devices.png`、`ui-*.xml`、`logcat-*.txt`、`dumpsys-*.txt`、`device-info.txt`。
- [ ] 回填 `tools/release-3.5.111.md`~`tools/release-3.5.122.md`、`README.md`、`tools/roadmap-remaining.md`：把五号机待补测改为实际结果；如失败，如实记录失败项与日志路径，不伪造通过。
- [ ] 不改动已发布 tag `v3.5.116`~`v3.5.121` 与对应代码提交。

## 7. 本轮执行记录（2026-12-28）

- 已通过（AVD + 真机 API + 四机安装校验）：
  - AVD `emulator-5554`（3.5.122，无头 Edge CDP 9444 真页）：目录/预览页含新控件；自动发现 AgentOS 投屏；`pic1.jpg`→`anim.gif` 每 3 秒自动切换；暂停→下一张→上一张复用 API 切图并保持暂停；停止后 `inactive/lastEnd stopped`。日志 `artifacts/3.5.121-real/slideshow-35122-test.log`。
  - 真机 `KBUSQGGE998HH6R4` → `d803a8e7`（1.0.4）LanPortal API：`ep1` 自然播完 `lastEnd completed`；`ep2` 暂停/继续/seek 3000（状态 3000/6000）/音量 5/静音/停止（`lastEnd stopped`）；`pic1.jpg`（image/jpeg）与 `anim.gif`（image/gif）投屏成功；`/api/cast/devices?refresh=1` 四设备发现（AgentOS-HEY2/V1986A/X21A/PC-Mock-DMR）。日志 `artifacts/3.5.121-real/regression-cast-real.txt`，截图 `artifacts/3.5.121-real/d803-cast-pic1.png`。
  - 四机界面模拟安装最终包校验通过：`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`（荣耀密码页输入 `250601` 后自动提交）、`d803a8e7` 均 `versionCode=413 / versionName=3.5.122`，设备 `base.apk` SHA-256 均等于 `bcad7ad5…`。安装输出 `artifacts/3.5.122-real/install/`。
  - 3.5.121 回归补齐：四机安装/版本/哈希、KBUS→d803 投屏控制/图片/GIF/自然完成、SSDP 四设备发现（A3FEUN 1.38s 等）通过。
- 未完成（保持待补，不冒充通过）：
  - `95897164690050H` 本轮离线未参与；A3FEUN 接收端仅确认应用存在，未做发送端全链路；投屏列表自动连播仅 AVD 回归（3.5.120 已有 AVD 证据），真机未补。
  - 图片轮播真机全链路（多图自动切、暂停/切图保持暂停、上一张/下一张）待五号机/真机补验；视频列表自动连播真机未补。
  - KBUS maccms 根路径空 body 200：php-fpm 未运行，重启 maccms/PHP 服务后复测。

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
