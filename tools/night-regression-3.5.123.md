# 3.5.123 夜间/真机回归清单

> 目的：记录 3.5.123 平板服务商店 ANR 修复的真机回归结果，并保留 3.5.111~3.5.122 尚未补齐的五号机真机项。
> 设备在线后先执行 `tools/night-regression-3.5.123.ps1`（安装/启动/采集），再按本清单补测并回填 release/roadmap。

## 0. 前置

- 设备：`2020ba9a`（vivo V1921A，锁屏 891212）、`KBUSQGGE998HH6R4`（V1986A）、`A3FEUN4104H03842`（HEY2-W09，安装/锁屏密码 250601）、`d803a8e7`（X21A，900318）。`95897164690050H` 本轮离线。
- 本版 APK：`build-35123/app/outputs/apk/debug/app-debug.apk`（`192,028,805 B`，SHA-256 `0ac98c75ed608577b7c9be3bcdb035e39ae3dd51b8d06e54b0300fb352257e64`）。
- 接收端 1.0.4：`artifacts/castreceiver-1.0.4/AgentOS-CastReceiver-1.0.4.apk`（`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`）。

## 1. 已通过（2026-12-28，3.5.123 实测）

- [x] 四机 UI 模拟安装：`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`、`d803a8e7` 均 `versionCode=414 / versionName=3.5.123`，设备 `base.apk` SHA-256 均为 `0ac98c75…`；日志 `artifacts/3.5.123-real/install/`。
- [x] 平板 ANR 回归（A3FEUN）：clean 3.5.123 冷启动 `Displayed +4s250ms`；服务商店 1.2s 内完整渲染，滚动/点卡/确认安装弹窗/右侧详情面板正常；`dumpsys activity lastanr` 仍为 23:34:14 旧记录，无新 ANR；截图 `artifacts/3.5.123-real/tablet-35123-store.png`、`store-08123.png`。
- [x] 取证归档：`artifacts/anr-3.5.122-20261228/`（旧 21:11 ANR、3.5.122 23:34:14 复现 ANR、主线程 `TextView/BoringLayout/LinearLayout.measure` 堆栈、截图/XML/ps/logcat/window）。
- [x] KBUS maccms：3.5.123 上 `127.0.0.1:9000` 与 `0.0.0.0:8091` 监听，首页 HTTP 200 / 89938 B / `title=影视站`，`/user/index` 302；证据 `artifacts/3.5.123-real/kbus-maccms-home.html`。
- [x] 2020ba9a LanPortal：实际端口 `8089`（`shared_prefs/lan_portal.xml`），Basic `agentos:bBS2Ep8Ewv9f` 返回 200 / 47183 B / 0.86s，不再超时；旧 8087 无监听。
- [x] A3FEUN 接收端全链路（2020ba9a → AgentOS-HEY2 1.0.4）：`pic1.jpg`、`anim.gif`、`ep1.mp4`/`ep2.mp4` 均投屏成功，`PlayerActivity` 全屏播放；截图 `artifacts/3.5.123-real/cast-A3FEUN-pic1.png`、`cast-A3FEUN-anim.png`、`cast-A3FEUN-video.png`。
- [x] 3.5.122 图片多图轮播真机：无头 Edge CDP 9445 真页，`reg35123/pic1.jpg` + `reg35123/anim.gif`、3 秒间隔；自动切换 `pic1.jpg→anim.gif`；暂停后下一张/上一张正常并保持暂停；停止 `lastEnd.reason=stopped`；日志 `slideshow-real-35123.log`，截图 `ss-real-*.png`。
- [x] 3.5.120 视频列表自动连播真机：`ep1.mp4` 自然播完 `completed`，页面自动跳转 `ep2.mp4?castAuto=1` 并自动投屏 `PLAYING`；日志 `autonext-real-35123.log`，截图 `autonext-real-ep1-page.png`、`autonext-real-ep2-page.png`。
- [x] 测试环境 SSDP 说明：PC `mock_dmr.py` 立即应答时 `DlnaSender.discover` 会早停只返回 `PC-Mock-DMR`；停止 mock 后正常发现 `AgentOS-HEY2 / V1986A / X21A`。已列后续优化项。

## 2. 仍待补（不提前勾选）

- [ ] `95897164690050H` 上线后补装 3.5.123，校验 `versionCode=414 / versionName=3.5.123` 与 `base.apk` SHA-256。
- [ ] 五号机/其余真机按需补 3.5.111~3.5.121 其余清单项（MainActivity 真机低电/Host 路径与通知权限允许/拒绝、通知栏控制与低电停投屏、真实 maccms 播放页投屏/自动连播/字幕/音轨、DASH/MKV/FLV 回归、音量兼容性等）。
- [ ] `DlnaSender.discover` 多设备「首个应答早停」漏设备问题后续改为固定窗口收集全部应答后统一解析。
- [ ] 测试后清理测试共享目录/通知/投屏会话/adb forward；不操作 X500。