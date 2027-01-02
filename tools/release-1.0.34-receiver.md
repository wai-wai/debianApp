# 接收端 1.0.34 / 35：视频画面比例切换与记忆（适配 / 铺满 / 裁剪 / 16:9 / 4:3）

日期：2027-01-02。主 App 保持 `3.5.168 / 459`（不改不重发，无协议必改）；接收端 `com.agentos.castreceiver` `1.0.34 / 35`。全程测试媒体音量 0 / 静音。

## 1. 代码改动（cast-receiver）

- **新增纯 JVM `domain/.../cast/VideoAspectPolicy.kt`**
  - `VideoAspectMode`：`FIT`（适应）→ `FILL`（铺满）→ `ZOOM`（裁剪）→ `FIXED_16_9`（16:9）→ `FIXED_4_3`（4:3）；`cycleOrder()` 返回拷贝；`next(current)` 对 null/非法值从 `FIT` 开始；`nextStored(raw)` = `next(parseStored(raw))`。
  - 持久化：`storageValue` 存枚举名；`parseStored` 做 trim + uppercase，支持 `FIT_CENTER`/`适应`/`适应屏幕`、`STRETCH`/`铺满`、`CROP`/`裁剪`/`裁切铺满`、`16_9`/`16:9`/`16/9`/`169`/`16比9`、`4_3`/`4:3`/`4/3`/`43`/`4比3` 别名；null / 空白 / 未知 / 控制字符 / 超 64 字符安全回退 `FIT`。
  - 中文标签：`label` 适应/铺满/裁剪/16:9/4:3；`osdLabel` / `buttonLabel` = `画面比例：${label}`；`VideoSurfaceKind` 仅 `VIDEO` 生效，`effectiveMode` 对 `IMAGE`/`AUDIO` 返回 null；`resizeModeKey` FIT/FILL/ZOOM 映射自身，`FIXED_16_9`/`FIXED_4_3` 在固定画幅内用 `FILL` 强制拉伸；`fixedAspectRatio` 16:9=16f/9f、4:3=4f/3f、其余 null。
- **`Settings.kt`**：`video_aspect_mode`（prefs `receiver`）读写，`setVideoAspectMode` 用同步 `commit()` 保证强杀前落盘；非法/缺省回退 `FIT`。
- **`PlayerActivity.kt`**
  - 视频播放底部控制区新增独立居中 `aspectRow` + `aspectButton`（`画面比例：<当前模式>` 蓝底胶囊、15sp bold、`maxLines=2` 可换行、`focusable/clickable`，位于 `stopRow` 上方纵向排列；手机/平板窄屏不挤压既有控件）。
  - D-pad：视频 OSD 显示时按 ↑ 聚焦画面比例按钮（`showOsdBars(persistent=true)`、移除自动隐藏）；OK/ENTER 调用 `cycleVideoAspect()` 循环并弹 2.2s 居中 OSD（`ic_osd_aspect` 图标 + `画面比例：<模式>` + `按 OK 切换 · ↑ 可聚焦画面比例按钮`）；↑/↓/←/→ 在画面比例/停止投屏间移动，BACK 清除焦点并隐藏 OSD；聚焦/切换期间控制栏保持可见，连续 OK 不会回落成暂停/播放（真机发现并修复：原 `showCenterMessage` 后 3s 自动隐藏会清焦点，已改为切换后重新保持焦点与常驻栏）。
  - 立即生效：`applyVideoAspectMode` 仅设置 `PlayerView.resizeMode`（`AspectRatioFrameLayout.RESIZE_MODE_FIT/FILL/ZOOM`）并调用 `applyPlayerAspectBounds()` 调整固定比例居中画幅；不重建播放器、不重新 prepare、不中断播放/队列/字幕/音量/历史；图片/音频分支完全保持原行为（图片 OK 仍切换 `toggleImageFit()`，音频面板不变）。
  - `swapPlayerViewIfNeeded`、`applyTransportState`（视频且非 image/audio）、`onCreate`、`rootLayout` 布局变化后重新应用当前比例；`showOsdBars`/`hideOsdBarsAnimated` 清理焦点避免隐藏栏后按键落到暂停。
- **新增 `res/drawable/ic_osd_aspect.xml`**（画幅矢量图标）。
- **版本**：`app/build.gradle.kts` → `versionCode = 35`、`versionName = "1.0.34"`。
- 未改权限清单、端口、SOAP/UPnP/AutoNext/快照恢复结构；无危险权限、无 `.so`。

## 2. 主机测试与构建

- `:domain:test` 最终 **295 tests / 0 failures / 0 errors**（33 XML；新增 `VideoAspectPolicyTest` 11 例：循环顺序/回绕、null、canonical round-trip、大小写/空白、别名/中文、null/空白/未知/损坏/超长回退 FIT、`nextStored`、中文 label/OSD、视频独占隔离、固定比例、resizeModeKey 含固定比例拉伸；旧 284 项零回归）。
- clean 离线构建：`gradlew.bat --offline clean :domain:test :app:assembleRelease --no-daemon` → **BUILD SUCCESSFUL in 2m**（51 actionable tasks：32 executed / 18 from cache / 1 up-to-date；`artifacts/castreceiver-1.0.34/receiver-build.log`）。
- 发布产物（`artifacts/castreceiver-1.0.34/`）：
  - `AgentOS-CastReceiver-1.0.34.apk`：**5,737,458 B**，SHA-256 `c0102b6da9e0e02a17bedfc9f25bd384bd6a87ebb069e6e3f6a979f36ccfe572`，MD5 `cf130471b76a168ef694ec2eef2c34dc`；aapt `versionCode='35' versionName='1.0.34'`。
  - `SHA256SUMS`：98 B（LF），SHA-256 `efae6507fd975d68260602ae49a19f252494794a0c753fab71259da3d2872169`，内容 `<APK SHA-256>  AgentOS-CastReceiver-1.0.34.apk`。
  - 权限：aapt 12 项（11 个 `android.permission` + 1 个包级动态接收权限），与 1.0.33 完全一致；APK 内 `.so` 数量 0（`permissions.txt`、`badging.txt`）。

## 3. Gitee Release `castreceiver-v1.0.34`

- 发布页：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.34
- 标题：`AgentOS 投屏 1.0.34：视频画面比例切换与记忆（适应/铺满/裁剪/16:9/4:3）`
- 2 个附件：APK attach `4512166`（5,737,458 B）+ `SHA256SUMS` attach `4512168`（98 B）；`release-submit.log`、`upload.log`、`finish.log`。
- 匿名逐字节校验（`release-verify.log`）：APK HTTP 200 size 5,737,458 sha `c0102b6d…cfe572` match=True；SHA256SUMS HTTP 200 size 98 sha `efae6507…872169` match=True；`ALL_ATTACHMENTS_MATCH=True count=2`。
- 已清理旧 `castreceiver-v1.0.33` 2 个附件（`cleanup-1.0.33.log`：`left 0`，Release 页面与源码保留）。
- 仓库：cast-receiver master 提交 `c790011`（`1.0.34: video aspect switching and persistence (FIT/FILL/ZOOM/16:9/4:3) + docs`），tag `castreceiver-v1.0.34` 已强制对齐 `c790011` 并推送（Gitee 自动创建的旧 tag 指向已修正）；README/RELEASE_NOTES 已更新 1.0.34 段。

## 4. 真机验证（KBUS 主 App 3.5.168/459 发送 → d803a8e7 接收端 1.0.34/35，音量 0）

- 投屏源：KBUS LanPortal `/api/cast/start` 播放 `v1.mp4`（80s，队列 v1/v2/v3），d803 横屏 2280x1080。
- **D-pad 与 OSD**：按 ↑ 显示底部控制栏，独立「画面比例：4:3」按钮与「停止投屏」纵向排列，不挤压；再按 ↑ 聚焦按钮（蓝色高亮）；连续 OK 依次 `4:3 → 适应 → 铺满 → 裁剪 → 16:9 → 4:3`，OSD 中文文案 `画面比例：适应` / `画面比例：铺满` / `画面比例：裁剪` / `画面比例：16:9` / `画面比例：4:3` 与按钮文案同步（`10_d803_osdbars_first.png`、`11_d803_focus_43.png`、`12_d803_fit_osd.png`、`13_d803_fill_osd.png`、`14_d803_zoom_osd.png`、`15_d803_169_osd.png`、`16_d803_43_osd.png`）。
- **画面变化（立即生效不重建）**：适应=原比例居中留黑边；铺满=拉伸至全屏；裁剪=放大裁切铺满；16:9=16:9 居中画幅内拉伸（2280x1080 上对 16:9 源与适应等效）；4:3=4:3 居中画幅内强制压窄（16:9 源明显变窄并左右留黑）。切换期间主 App 状态 `PLAYING`、`posMs` 32000 持续前进，未暂停/重建/中断。
- **队列/下一项/字幕**：v1 播完自动切 v2，切换后仍保持 4:3 并显示「下一项已就绪」（`17_d803_after_next.png`）；长按 MENU 打开音轨/字幕面板，显示音轨 `und` 与 `字幕：关闭`（`20_d803_track_panel.png`），原有播放/字幕/下一项/历史/诊断/来源显示正常。
- **重启持久化**：`sleep_e2e.py stop` → `am force-stop com.agentos.castreceiver` → 桌面/安装完成页「打开」启动接收端首页（`18_d803_home_after_restart.png`）→ 重新投屏 v1，按钮/OSD 恢复 `画面比例：4:3`（`19_d803_after_restart_43_osd.png`），未重设、未崩溃。
- 测试后 `sleep_e2e.py stop` 返回首页（`21_d803_home_final.png`）。

## 5. 设备升级与最终核对（4/5 在线）

| 设备 | adb / IP | 接收端 | `base.apk` SHA-256 | 权限 | 音量 | `/desc.xml` | 主 App | 最终截图 |
|---|---|---|---|---|---|---|---|---|
| KBUSQGGE998HH6R4 | USB / 192.168.0.4 | 1.0.34/35 | `c0102b6d…cfe572` 一致 | 12 项 | Muted true / 0 | 200 / 1788 B | 3.5.168/459 `2c361e5c…709cd2` | `final_KBUS_recv_1.0.34.png` |
| d803a8e7 | USB / 192.168.0.3 | 1.0.34/35 | `c0102b6d…cfe572` 一致 | 12 项 | Muted true / speaker 0 | 200 / 1779 B | 3.5.168/459 同上 | `final_d803_recv_1.0.34.png` |
| V2055A | 无线 `192.168.0.141:5555` | 1.0.34/35 | `c0102b6d…cfe572` 一致 | 12 项 | Muted true / 0 | 200 / 1780 B | 3.5.168/459 同上 | `final_V2055A_recv_1.0.34.png` |
| 平板 HEY2-W09 | 无线 `192.168.0.142:5555` | 1.0.34/35 | `c0102b6d…cfe572` 一致 | 12 项 | Muted true / 0 | 200 / 1792 B | 3.5.168/459 同上 | `final_PAD_recv_1.0.34.png` |
| 2020ba9a | 离线（`adb devices` 无；`adb connect 192.168.0.7:5555` 被拒） | 未升级（仍 1.0.33/34） | 未核对 | 未核对 | 未核对 | 未核对 | 3.5.168 收尾待补 | `artifacts/3.5.167-main/final_2020_recv_1.0.33.png`（历史） |

- 证据：`artifacts/castreceiver-1.0.34/final4-verify-20270102.txt`（SHA、versionCode/Name、requested permissions 12、STREAM_MUSIC、电量、`desc.xml`、前台）、`final_*_recv_1.0.34.png`、安装日志 `install-{KBUS,d803,V2055A,PAD}-final.log`（平板荣耀风险确认→继续安装→密码 250601→完成；vivo 安全守护页「继续安装」；d803 安装完成页「打开」启动）。
- 4 台电量：KBUS 100%、d803 74%、V2055A 83%、平板 85%；接收端均在 MainActivity 首页前台。
- 2020ba9a 离线：接收端 1.0.34 升级/（主 App 3.5.168 最终升级、清理手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs、force-stop、接收端回首页、核对）均待恢复在线后补做；本轮未反复尝试 V2055A 锁屏密码。

## 6. 已知限制与后续

- 固定比例 16:9 / 4:3 采用居中画幅 + 画幅内拉伸：2280x1080 超宽屏上 16:9 对 16:9 源与适应画面等效；4:3 对 16:9 源强制压窄（预期比例覆盖）。后续如需「4:3 保比例加黑边」可单独调整 `resizeModeKey` 为 FIT。
- 真实源仅有 16:9 视频（v1/v2）；4:3 源下 16:9 拉伸差异未单独截图，但策略单测覆盖固定比例映射与坐标计算。
- 2020ba9a 恢复在线后：升级接收端 1.0.34/35 + 主 App 3.5.168 收尾并补最终五机核对/截图。
