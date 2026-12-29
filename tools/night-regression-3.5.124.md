# 3.5.124 夜间真机回归清单（手机/平板恢复后统一补测）

> 本版为 SSDP 发现早停修复；AVD 多设备 8/8 已过（`artifacts/3.5.124-real/ssdp-fix-evidence.md`），以下真机项待晚上手机上线后补测并如实回填。
> **3.5.125 发版后**：3.5.124 + 3.5.125 两版真机待补项已合并到 `tools/night-regression-3.5.125.md`（预检脚本 `tools/night-regression-3.5.125.ps1`），晚上优先按合并清单一次性执行并回填；本文件保留为 3.5.124 专项参考。

## 0. 设备与安装包

- `2020ba9a`（V1921A，锁屏/安装密码 891212）、`KBUSQGGE998HH6R4`（V1986A）、`A3FEUN4104H03842`（HEY2-W09，安装/锁屏 250601）、`d803a8e7`（X21A，900318）；`95897164690050H` 上线后补装。
- 3.5.124 APK：`build-35124/app/outputs/apk/debug/app-debug.apk`（`192,028,805 B`，SHA-256 `272dcf3664252b5d139c0486d510de589e97878774f269c5442cbab51880a5f9`）。
- 接收端 1.0.4：`artifacts/castreceiver-1.0.4/AgentOS-CastReceiver-1.0.4.apk`（`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`）。

## 1. 安装校验

- [ ] UI 模拟点击安装到 `2020ba9a`（继续安装）、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`（荣耀风险 CheckBox + 密码 250601）、`d803a8e7`，核对 `versionCode=415 / versionName=3.5.124`；设备 `base.apk` SHA-256 均等于 `272dcf…`。
- [ ] 四机/在线机启动 `com.agentos.castreceiver` 1.0.4 并确认接收端首页「就绪」。

## 2. 3.5.124 SSDP 多设备发现

- [ ] 保持 PC `mock_dmr.py`（`PC-Mock-DMR`，`192.168.0.63`）运行；`2020ba9a` LanPortal（以 `shared_prefs/lan_portal.xml` 实际 port 为准，上轮为 8089）调用 `GET /api/cast/devices?refresh=1`，确认**一次返回** `PC-Mock-DMR` + 多台真机（2020ba9a 自身、KBUS、d803；A3FEUN 上线则含 HEY2），并记录耗时（预期 ~1.5-3s）。
- [ ] 连续刷新 5 次以上，确认不漏设备、不退化；保存 logcat `DlnaSender` 的 `ssdp reply` / `ssdp scan done` 日志。
- [ ] 如部分 ROM 多网卡导致耗时过长，记录设备名与耗时，确认 `LanCastBridge` 5s 窗口内返回。

## 3. 投屏关键路径回归

- [ ] `2020ba9a` → 真机接收端（KBUS/A3FEUN 任一在线）投 `pic1.jpg`，确认 `PLAYING` 且接收端全屏展示。
- [ ] 视频 `ep1.mp4` 起播 → 暂停 → 继续 → Seek → 停止，状态与接收端画面同步；停止后 `lastEnd.reason=stopped`。
- [ ] 3.5.122 图片多图轮播真机：`pic1.jpg` + `anim.gif` 3s 间隔自动切换、暂停/上一张/下一张、停止。
- [ ] 3.5.120 视频列表自动连播真机：`ep1.mp4` 自然播完 `completed` → 自动切 `ep2.mp4` 并 `PLAYING`。
- [ ] KBUS maccms 首页 200/89938B `title=影视站`、`/user/index` 302；2020ba9a 会员页回归正常。

## 4. 3.5.125 夜间补测（如已发版，合并执行；另见 `tools/night-regression-3.5.125.md`）

- [ ] 3.5.125 四机/平板安装校验、手动添加设备（非默认端口 mock 49255 等）、删除/持久化/重启保留、直连投屏控制、SSDP 自动发现回归。

## 5. 收尾

- [ ] 测试后清理测试共享目录/通知/投屏会话/adb forward；不操作 X500。
- [ ] 结果如实回填到 `tools/release-3.5.124.md` / `tools/roadmap-remaining.md` / 每晚回归记录；失败项保留日志与截图，不得以 AVD 结果代替真机结论。