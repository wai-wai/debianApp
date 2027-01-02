# 接收端 1.0.35 / 36：字幕样式调节与记忆（字号 小 / 标准 / 大 / 特大 + 字幕背景 开 / 关）

日期：2027-01-02。主 App 保持 `3.5.168 / 459`（不改不重发，无协议必改）；接收端 `com.agentos.castreceiver` `1.0.35 / 36`。全程测试媒体音量 0 / 静音。

## 1. 代码改动（cast-receiver）

- **新增纯 JVM `domain/.../cast/SubtitleStylePolicy.kt`**
  - `SubtitleSize`：`SMALL`（小）→ `STANDARD`（标准）→ `LARGE`（大）→ `EXTRA_LARGE`（特大）固定循环；`cycleOrder()` 返回拷贝；`next(current)` 对 null/非法值从 `STANDARD` 开始并安全回绕。
  - `SubtitleStyle(size, backgroundEnabled)` 数据类，构造防御拷贝；`parseSizeStored` 大小写/空白无关，支持英文别名与中文（`小`/`小号`、`标准`/`默认`、`大`/`大号`、`特大`/`超大`/`XL` 等），null/空白/未知/控制字符/超 64 字符安全回退 `STANDARD`；`storageSizeValue` 存枚举名。
  - 中文标签：`小` / `标准` / `大` / `特大`；`sizeOsdLabel` / `sizeButtonLabel` = `字幕大小：<标签>`；字号映射 `sizeSp`：16sp / 22sp（保持旧版默认 22sp）/ 30sp / 40sp。
  - 背景持久化 `on`/`off`；`parseBackgroundStored` 支持 ON/TRUE/1/YES/开/开启 与 OFF/FALSE/0/NO/关/关闭（大小写/空白无关），非法回退默认 `ON`；`backgroundLabel` 开/关；`backgroundOsdLabel` = `字幕背景：开/关`；`backgroundArgb` 开=`0xB3000000`（黑底半透明）、关=`0`（透明）。
  - `parseStoredStyle`、`cycleSize`、`toggleBackground`、`cueVisible`、`presetHint`、`isSubtitlesOff`：字幕关闭态仅提示「字幕已关闭，仅预设样式 · 长按 MENU 可开启字幕」，不强行显示字幕，仍可预设字号/背景。
- **`Settings.kt`**：SharedPreferences `receiver` 新增 `KEY_SUBTITLE_SIZE="subtitle_size"`、`KEY_SUBTITLE_BACKGROUND="subtitle_background"`、`subtitleStyle()`、`setSubtitleStyle(style)`（`commit()` 同步落盘）；保留 `video_aspect_mode` 等旧键与旧数据。
- **`PlayerActivity.kt`**
  - `onCreate` 在 `createPlayerView` 前加载 `Settings(this).subtitleStyle()`；`setContentView`、`swapPlayerViewIfNeeded`、`applyTransportState` 视频分支调用 `applySubtitleStyle()`。
  - `applySubtitleStyleToView`：`SubtitleView.setApplyEmbeddedFontSizes(false)`、`setFixedTextSize(SP, sizeSp)`、`CaptionStyleCompat(Color.WHITE, backgroundArgb, Color.TRANSPARENT, EDGE_TYPE_OUTLINE, Color.BLACK, Typeface.DEFAULT_BOLD)`、`view.setStyle(...)`，整 View 背景透明；仅修改当前字幕样式，不重建播放器、不重新 prepare。
  - `subtitlesOffNow()` 用 `session.listTracks().any { type == TEXT && selected }` 判断字幕是否关闭；`applySubtitleStyle(showOsd, persist, osdText)` 更新按钮文案、写入持久化、居中 OSD 主文案当前中文标签/开关、副文案「按 OK 切换 · ↑↓ 选择控制项」或字幕关闭时「字幕已关闭，仅预设样式 · 长按 MENU 可开启字幕」，`translationY = -dp(84)` 上移避免遮挡底部按钮，时长 2400ms；字幕关闭时仅提示/预设，不把 `subtitleView` 置 VISIBLE。
  - `buildBottomBar` 在 `aspectRow` 与 `stopRow` 之间新增居中横向 `subtitleStyleRow`：「字幕大小：<当前>」「字幕背景：<开/关>」两枚胶囊按钮（绿色 `#4034D399`/`#8034D399`，聚焦 `#5934D399`/`#FF34D399`，15sp bold，`maxLines=2` 可换行，padding 18/10dp，文案完整不挤压）；`refreshProgressUi` 随视频面显示/隐藏并刷新文案。
  - 焦点链：`aspectButton → subtitleSizeButton → subtitleBgButton → stopButton`，上下左右循环、UP 从首项退出、OK 触发对应动作、BACK 退出；`bottomControlButtons()` 固定 4 项；所有 `requestFocus()` 改为 `requestFocusFromTouch()`。
  - 修复真机焦点丢失/3 秒自动隐藏误触：`isFocusableInTouchMode=true` 会致 OSD 出现即自动聚焦，已改回仅 `isFocusable=true` + `requestFocusFromTouch()`；焦点监听 `onBottomControlFocusGained()` 取消耗时，`hideBars` Runnable 内若 `isBottomControlFocused()` 则 `showOsdBars(persistent=true)` 不隐藏；`onKeyDown` 视频面单次 UP 直接 `focusAspectControl()` 使控制栏常驻并聚焦画面比例，之后 ↓ 进入字幕大小/背景/停止投屏；从 aspect 按 UP 退出隐藏栏。
  - `showCenterMessage` 新增可选 `translationY` 参数，`showBufferingMessage` 重置为 0。
- **新增 `res/drawable/ic_osd_subtitle.xml`**（白线字幕矢量图标）。
- **版本**：`app/build.gradle.kts` → `versionCode = 36`、`versionName = "1.0.35"`。
- 未改字幕解析/编码/外挂加载/失败隔离/轨道偏好逻辑；未改权限清单、端口、SOAP/UPnP/AutoNext/快照恢复结构；无危险权限、无 `.so`。

## 2. 主机测试与构建

- `:domain:test` 最终 **312 tests / 0 failures / 0 errors / 0 skipped**（34 XML；新增 `SubtitleStylePolicyTest` 17 例：循环顺序/回绕、防御拷贝、null 起点、别名/中文、非法/超长回退、中文文案/字号映射、背景解析与 ARGB、默认/组合解析、字幕关闭隔离；旧 295 项零回归）。
- clean 离线构建：`gradlew.bat --offline clean :domain:test :app:assembleRelease --no-daemon` → **BUILD SUCCESSFUL in 2m 14s**（51 actionable tasks：31 executed / 19 from cache / 1 up-to-date；`artifacts/castreceiver-1.0.35/receiver-build.log`）。
- 发布产物（`artifacts/castreceiver-1.0.35/`）：
  - `AgentOS-CastReceiver-1.0.35.apk`：**5,742,503 B**，SHA-256 `d90db958f869b5ca3f128f58ee61eee0c26251151539d0cb7d4b1e7f9f4de128`，MD5 `3f3faf980fbfc5f8cee0574d962380aa`；aapt `versionCode='36' versionName='1.0.35'`，minSdk 21 / targetSdk 28。
  - `SHA256SUMS`：98 B（LF），SHA-256 `7997ba987abe079f2003159528687c9e316769f326b404c14bc8c242cefffe5e`，内容 `<APK SHA-256>  AgentOS-CastReceiver-1.0.35.apk`。
  - 权限：aapt 12 项（11 个 `android.permission` + 1 个包级动态接收权限），与 1.0.34 完全一致；APK 内 `.so` 数量 0（`permissions.txt`、`badging.txt`）。

## 3. Gitee Release `castreceiver-v1.0.35`

- 发布页：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.35
- 标题：`AgentOS 投屏 1.0.35：字幕样式调节与记忆（字号 小/标准/大/特大 + 字幕背景开关）`
- 2 个附件：APK attach `4512994`（5,742,503 B）+ `SHA256SUMS` attach `4512995`（98 B）；`release-submit.log`、`upload.log`、`finish.log`。
- 匿名逐字节校验（`release-verify.log`）：APK HTTP 200 size 5,742,503 sha `d90db958…4de128` match=True；SHA256SUMS HTTP 200 size 98 sha `7997ba98…fe5e` match=True；`ALL_ATTACHMENTS_MATCH=True count=2`。
- 已清理旧 `castreceiver-v1.0.34` 2 个附件（`cleanup-1.0.34.log`：attach `4512166`、`4512168` 删除均 200，`left 0`，Release 页面与源码保留）。
- 仓库：cast-receiver master 提交 `b180c52`（`1.0.35: subtitle style controls (4 sizes + background) and persistence + docs`），tag `castreceiver-v1.0.35` 已强制对齐 `b180c52` 并推送；README/RELEASE_NOTES 已更新 1.0.35 段。

## 4. 真机验证（KBUS 主 App 3.5.168/459 发送 → d803a8e7 接收端 1.0.35/36，音量 0）

- **投屏源**：KBUS LanPortal `/api/cast/start` 播放 `casttest/clip.mp4`（队列 clip/clip2/clip3，`subtitle=auto`，外挂 `clip.zh-1.srt` 0–79s 四句覆盖全程，`subtitleState=ready`）。
- **D-pad 与焦点**：单次 ↑ 后 4.5s 控制栏仍常驻且「画面比例」聚焦（`final_01_focus_aspect_after4s.png`）；↓ 聚焦「字幕大小」（`final_02_focus_size.png`）；底部新增两个字幕胶囊按钮与画面比例/停止投屏纵向排列不挤压。
- **四档字号**：连续 OK 循环 `标准 → 大 → 特大 → 小 → 标准`，OSD 中文 `字幕大小：标准/大/特大/小` 与按钮同步（`final_03`–`final_07`）；`final_04/05/07` 可见字幕字号逐档变化；`final_03` 确认 OSD 上移不再遮挡按钮。
- **背景开关**：聚焦背景按钮 OK 切换，`final_09_bg_off_osd.png` 显示「字幕背景：关」且无黑底（透明），`final_10_bg_on_osd.png` 显示「字幕背景：开」且黑底半透明；按钮同步「关/开」。
- **组合与其它控件回归**：设置「大 + 关」（`final_11_persist_large_bg_off.png`）后经 ↑+OK×3 将画面比例切到 4:3（`final_12_aspect_43_before_restart.png`），字幕样式保持；全程 `state=PLAYING`、`posMs` 递增（2s→33s），无暂停/重建/崩溃；原有画面比例、停止投屏、音量 0、下一项逻辑正常。
- **重启持久化**：`am force-stop com.agentos.castreceiver`（`pidof` 无进程）→ 从桌面第 2 页启动「AgentOS 投屏」→ 重新投屏成功，`final_14_after_restart_style_persisted.png` 显示画面比例 4:3 / 字幕大小 大 / 字幕背景 关，字幕大字透明底，证明 1.0.35 样式与 1.0.34 画面比例均保持。
- **下一项**：`/api/cast/seek targetMs=74000` 后 9s 自动切换到 `clip2.mp4`（queue index 1，`subtitleName=clip2.zh.srt`，`volume=0`，PLAYING），`final_15_next_item_style_preserved.png` 仍为 4:3/大/关且大字幕正常。
- **字幕关闭态**：`subtitle=none` 投屏后按字号，`final_16_subtitle_off_preset_hint.png` 显示 OSD「字幕大小：特大」+「字幕已关闭，仅预设样式 · 长按 MENU 可开启字幕」，画面无字幕文本，按钮仍可预设；再切到 小/标准、背景开，`final_17_restored_default_standard_on.png` 显示恢复 标准/开 且仍无字幕。
- **收尾**：`/api/cast/stop` 返回 `stopped:true`，`lastEnd.reason=stopped`；d803 前台接收端首页（`final_d803_home.png`），`STREAM_MUSIC Muted:true` / 音量 0。

## 5. 设备升级与最终核对（4/5 在线）

| 设备 | adb / IP | 接收端 | `base.apk` SHA-256 | 权限 | 音量 | `/desc.xml` | 最终截图 |
|---|---|---|---|---|---|---|---|
| KBUSQGGE998HH6R4 | USB / 192.168.0.4 | 1.0.35/36 | `d90db958…4de128` 一致 | 12 项匹配 | Muted true / `streamVolume:0` | 200 / 1786 B | `final_KBUS_recv_1.0.35.png` |
| d803a8e7 | USB / 192.168.0.3 | 1.0.35/36 | `d90db958…4de128` 一致 | 12 项匹配 | Muted true / speaker 0 | 200 / 1777 B | `final_d803_recv_1.0.35.png` |
| V2055A | 无线 `192.168.0.141:5555` | 1.0.35/36 | `d90db958…4de128` 一致 | 12 项匹配 | Muted true / `streamVolume:0` | 200 / 1778 B | `final_V2055A_recv_1.0.35.png` |
| 平板 HEY2-W09 | 无线 `192.168.0.142:5555` | 1.0.35/36 | `d90db958…4de128` 一致 | 12 项全部存在 + 荣耀系统注入 `GET_INSTALLED_APPS`（共 13，无缺失） | Muted true / `streamVolume:0` | 200 / 1790 B | `final_PAD_recv_1.0.35.png` |
| 2020ba9a | 离线（`adb devices` 无） | 未升级（仍 1.0.33/34） | 未核对 | 未核对 | 未核对 | 未核对 | 历史 `artifacts/3.5.167-main/final_2020_recv_1.0.33.png` |

- 证据：`artifacts/castreceiver-1.0.35/final4-verify-20270102.txt`（4 台全部 `RESULT PASS`：focus、SHA、versionCode/Name、权限、STREAM_MUSIC、`desc.xml`、截图字节数）、`_final_verify_recv1035.ps1`、`final_*_recv_1.0.35.png`、安装日志 `install-{KBUS,V2055A,PAD}-final.log`（d803 最终包安装记录见 11:29 前 `install-d803-final.log`）。
- 平板安装流程：先 `KEYCODE_WAKEUP`+上滑+数字键盘坐标点击 PIN `250601` 解锁，再 `_install_ui32.ps1` 自动勾选荣耀风险确认→继续安装→输入密码 `250601`→完成；只使用固定无线 `192.168.0.142:5555`，未用 offline 的 USB 序列号 `A3FEUN4104H03842`。
- 4 台首页前台均为 `com.agentos.castreceiver/.app.MainActivity`，最终截图显示「AgentOS 投屏」首页；APK `versionName=1.0.35 / versionCode=36`。
- 2020ba9a 离线：接收端 1.0.35 升级/核对与继承的主 App 3.5.168 收尾（清理手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs、force-stop、接收端回首页）均待恢复在线后补做；本轮未反复尝试 V2055A 锁屏密码。

## 6. 已知限制与后续

- 字幕样式仅作用于接收端本机渲染的内嵌/外挂字幕；不改字幕解析、编码、下载、失败隔离与跨源轨道偏好逻辑。
- 字幕关闭时按钮仅预设样式并提示如何开启字幕，不会自动打开字幕轨。
- 接收端 1.0.35 仅在 4 台在线设备完成真机验证与升级；2020ba9a 更新恢复在线后需补升级 1.0.35/36 + 主 App 3.5.168 清理收尾 + 五机最终核对/截图。
- d803 测试收尾后持久化画面比例为 4:3、字幕样式恢复 标准/开；不影响新装用户默认（无偏好回退 适应/标准/开）。
