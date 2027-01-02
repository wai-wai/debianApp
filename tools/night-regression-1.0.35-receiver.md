# 夜间回归记录：接收端 1.0.35/36（字幕样式调节与记忆）

日期：2027-01-02。主 App 保持 `3.5.168/459`（不改不重发）；接收端 `1.0.35/36`。全程媒体音量 0 / 静音。

## 1. 构建与单测

| 项目 | 结果 | 证据 |
|---|---|---|
| `:domain:test` | 312 tests / 0 failures / 0 errors / 0 skipped（34 XML；新增 `SubtitleStylePolicyTest` 17 例，旧 295 项零回归） | `artifacts/castreceiver-1.0.35/domain-test.log`、`receiver-build.log` |
| clean 离线构建 | `gradlew.bat --offline clean :domain:test :app:assembleRelease --no-daemon` → BUILD SUCCESSFUL in 2m 14s，51 tasks（31 executed / 19 from cache / 1 up-to-date） | `artifacts/castreceiver-1.0.35/receiver-build.log` |
| APK | `AgentOS-CastReceiver-1.0.35.apk` 5,742,503 B，SHA-256 `d90db958f869b5ca3f128f58ee61eee0c26251151539d0cb7d4b1e7f9f4de128`，MD5 `3f3faf980fbfc5f8cee0574d962380aa`，versionCode 36 / versionName 1.0.35 | `artifacts/castreceiver-1.0.35/AgentOS-CastReceiver-1.0.35.apk`、`badging.txt` |
| SHA256SUMS | 98 B（LF），SHA-256 `7997ba987abe079f2003159528687c9e316769f326b404c14bc8c242cefffe5e`，内容 `<APK SHA-256>  AgentOS-CastReceiver-1.0.35.apk` | `artifacts/castreceiver-1.0.35/SHA256SUMS` |
| 权限/.so | aapt 12 项（11 个 android.permission + 1 动态接收权限），无危险权限；APK 内 `.so` 0 | `permissions.txt`、`badging.txt` |
| 版本清单 | `app/build.gradle.kts` versionCode 36 / versionName 1.0.35；未改 Manifest 权限/端口/协议 | 源码 |

## 2. Gitee Release 与仓库

| 项目 | 结果 | 证据 |
|---|---|---|
| Release `castreceiver-v1.0.35` | 已创建，标题「AgentOS 投屏 1.0.35：字幕样式调节与记忆（字号 小/标准/大/特大 + 字幕背景开关）」 | `release-submit.log`、`finish.log` |
| 附件 | APK attach `4512994`（5,742,503 B）+ SHA256SUMS attach `4512995`（98 B） | `upload.log` |
| 匿名逐字节校验 | APK HTTP 200 / 5,742,503 B / sha `d90db958…4de128` match=True；SUMS HTTP 200 / 98 B / sha `7997ba98…fe5e` match=True；`ALL_ATTACHMENTS_MATCH=True count=2` | `release-verify.log` |
| 旧附件清理 | v1.0.34 旧 2 附件（4512166/4512168）删除均 200，`left 0`（Release 页面/源码保留） | `cleanup-1.0.34.log` |
| cast-receiver git | master `b180c52`；tag `castreceiver-v1.0.35` 对齐 `b180c52` 已推送；README/RELEASE_NOTES 已回填 | `git log/ls-remote` |
| 主仓文档 | `tools/release-1.0.35-receiver.md`、`tools/night-regression-1.0.35-receiver.md`、`README.md`、`tools/roadmap-remaining.md` | 本轮提交 |

## 3. 真机功能验证（KBUS 3.5.168/459 → d803 接收端 1.0.35/36，音量 0）

| 步骤 | 预期/结果 | 结论 | 证据 |
|---|---|---|---|
| 投屏 `casttest/clip.mp4`（队列 clip/clip2/clip3，subtitle=auto，外挂 `clip.zh-1.srt` 0–79s） | 播放成功、字幕加载 ready，底部控制区在画面比例/停止投屏之间出现「字幕大小」「字幕背景」两按钮，不挤压 | PASS | `subtitle-device-e2e.log` |
| 单次 ↑ 与焦点保持 | 单次 UP 后 4.5s 控制栏仍常驻且画面比例聚焦；↓ 聚焦字幕大小；未误触暂停/倍速 | PASS | `final_01_focus_aspect_after4s.png`、`final_02_focus_size.png` |
| 四档字号循环 | 连续 OK：`标准→大→特大→小→标准`，OSD 中文 `字幕大小：标准/大/特大/小` 与按钮同步；字号逐档明显变化；OSD 上移不遮挡按钮 | PASS | `final_03`–`final_07` |
| 背景开/关 | OK 切换：`字幕背景：关` 透明底、`字幕背景：开` 黑底半透明；按钮同步 关/开 | PASS | `final_08_focus_bg.png`、`final_09_bg_off_osd.png`、`final_10_bg_on_osd.png` |
| 组合/播放不中断/画面比例回归 | 设置 大+关 后切画面比例到 4:3，样式保持；全程 `PLAYING`、`posMs` 2s→33s 持续前进，无重建/崩溃 | PASS | `final_11`、`final_12` + 日志 |
| force-stop 重启持久化 | `am force-stop` 后从桌面重新启动接收端并投屏，恢复画面比例 4:3、字幕大小 大、字幕背景 关 | PASS | `final_14_after_restart_style_persisted.png` |
| 自动下一项 | seek 到 74s 后自动切 `clip2.mp4`（queue index 1，subtitleName clip2.zh.srt，volume 0，PLAYING），样式仍 4:3/大/关 | PASS | `final_15_next_item_style_preserved.png` |
| 字幕关闭态 | `subtitle=none` 时 OSD 提示「字幕已关闭，仅预设样式 · 长按 MENU 可开启字幕」，无字幕文本，可预设四档/背景；恢复 标准/开 | PASS | `final_16_subtitle_off_preset_hint.png`、`final_17_restored_default_standard_on.png` |
| 收尾 | `/api/cast/stop` stopped:true、lastEnd.reason=stopped；d803 回接收端首页，Muted true/音量 0 | PASS | `final_d803_home.png` |

说明：调试过程中修复了 1.0.35 引入的真机焦点问题：`isFocusableInTouchMode=true` 导致 OSD 出现自动聚焦及 3s 自动隐藏清焦点/误触；最终改为仅 `isFocusable=true` + `requestFocusFromTouch()`，焦点在控制栏时保持栏常驻，视频面单次 UP 直接聚焦画面比例。旧调试截图保留作追溯，最终验收以 `final_01`–`final_17` 为准。

## 4. 设备升级与最终核对（4/5 在线）

| 设备 | 结果 | 证据 |
|---|---|---|
| KBUSQGGE998HH6R4（USB，192.168.0.4） | 接收端升 1.0.35/36（11:36:14），SHA `d90db958…4de128`，权限 12 项匹配，Muted true/`streamVolume:0`，`desc.xml` 200/1786 B，首页前台；电量 100% | `install-KBUS-final.log`、`final_KBUS_recv_1.0.35.png` |
| d803a8e7（USB，192.168.0.3） | 接收端 1.0.35/36（11:29:40），SHA 一致，权限 12 项，Muted true/speaker 0，`desc.xml` 200/1777 B，首页前台；电量 56% | `install-d803-final.log`、`final_d803_recv_1.0.35.png` |
| V2055A（无线 192.168.0.141:5555） | 接收端 1.0.35/36（11:36:34），SHA 一致，权限 12 项，Muted true/`streamVolume:0`，`desc.xml` 200/1778 B，首页前台；电量 88% | `install-V2055A-final.log`、`final_V2055A_recv_1.0.35.png` |
| 平板 HEY2-W09（无线 192.168.0.142:5555） | 接收端 1.0.35/36（11:39:12，先解锁 250601→风险确认→继续安装→密码 250601→完成），SHA 一致，权限 12 项全部存在 + 荣耀系统注入 `GET_INSTALLED_APPS`（无缺失），Muted true/`streamVolume:0`，`desc.xml` 200/1790 B，首页前台；电量 94% | `install-PAD-final.log`、`final_PAD_recv_1.0.35.png` |
| 2020ba9a | 离线（`adb devices` 无）；接收端未升级 1.0.35，主 App 3.5.168 收尾（清理手动测试设备/失败 prefs/force-stop/接收端首页/核对）待补 | `final4-verify-20270102.txt` |

汇总证据：`artifacts/castreceiver-1.0.35/final4-verify-20270102.txt`（4 台均 `RESULT PASS`：focus=True sha=True perms=True muted=True vol0=True desc=True png>20KB）。

## 5. 清理与遗留

- 构建产物保留：`cast-receiver/app/build/outputs/apk/release/app-release.apk` 已复制到 `artifacts/castreceiver-1.0.35/`；接收端 `app/build`（51.8 MB）、`domain/build`（3.6 MB）为当前 1.0.35 输出。主仓无过期顶层 `build-*`/`apk-parts-*`，保留当前 `build-35168/`（约 560 MB）与 `artifacts/apk-parts-3.5.168/`（约 184 MB）；D 盘剩余约 52.03 GB。
- 2020ba9a 恢复在线后待办：①升级接收端 1.0.35/36 并核对 SHA、权限、音量 0、`/desc.xml` 200、首页截图；②确认主 App 最终 3.5.168/459，清理注入的手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs，force-stop 主 App，接收端回首页；③补五机最终核对与文档回填。
- 已知限制：字幕样式仅作用于接收端本机渲染字幕；字幕关闭时仅预设样式并提示开启方式；2020ba9a 离线未覆盖测试与升级，待恢复后补测。
