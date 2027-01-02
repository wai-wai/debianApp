# 夜间回归记录：接收端 1.0.34/35（视频画面比例切换与记忆）

日期：2027-01-02。主 App 保持 `3.5.168/459`（不改不重发）；接收端 `1.0.34/35`。全程媒体音量 0 / 静音。

## 1. 构建与单测

| 项目 | 结果 | 证据 |
|---|---|---|
| `:domain:test` | 295 tests / 0 failures / 0 errors（33 XML；新增 `VideoAspectPolicyTest` 11 例，旧 284 项零回归） | `artifacts/castreceiver-1.0.34/receiver-build.log`、`:domain:test` 44s 单独日志 `domain-test.log` |
| clean 离线构建 | `gradlew.bat --offline clean :domain:test :app:assembleRelease --no-daemon` → BUILD SUCCESSFUL in 2m，51 tasks | `artifacts/castreceiver-1.0.34/receiver-build.log` |
| APK | `AgentOS-CastReceiver-1.0.34.apk` 5,737,458 B，SHA-256 `c0102b6da9e0e02a17bedfc9f25bd384bd6a87ebb069e6e3f6a979f36ccfe572`，MD5 `cf130471b76a168ef694ec2eef2c34dc`，versionCode 35 / versionName 1.0.34 | `artifacts/castreceiver-1.0.34/AgentOS-CastReceiver-1.0.34.apk`、`badging.txt` |
| SHA256SUMS | 98 B，SHA-256 `efae6507fd975d68260602ae49a19f252494794a0c753fab71259da3d2872169` | `artifacts/castreceiver-1.0.34/SHA256SUMS` |
| 权限/.so | aapt 12 项（11 个 android.permission + 1 动态接收权限），无危险权限；APK 内 `.so` 0 | `permissions.txt`、`badging.txt` |
| 版本清单 | `app/build.gradle.kts` versionCode 35 / versionName 1.0.34；未改 Manifest 权限/端口/协议 | 源码 |

## 2. Gitee Release 与仓库

| 项目 | 结果 | 证据 |
|---|---|---|
| Release `castreceiver-v1.0.34` | 已创建，标题「AgentOS 投屏 1.0.34：视频画面比例切换与记忆（适应/铺满/裁剪/16:9/4:3）」 | `release-submit.log`、`finish.log` |
| 附件 | APK attach `4512166` + SHA256SUMS attach `4512168` | `upload.log` |
| 匿名逐字节校验 | APK HTTP 200 / 5,737,458 B / sha `c0102b6d…cfe572` match=True；SUMS HTTP 200 / 98 B / sha `efae6507…872169` match=True；`ALL_ATTACHMENTS_MATCH=True count=2` | `release-verify.log` |
| 旧附件清理 | v1.0.33 旧 2 附件删除成功，left 0（Release 页面/源码保留） | `cleanup-1.0.33.log` |
| cast-receiver git | master `c790011`；tag `castreceiver-v1.0.34` 对齐 `c790011` 已强制推送；README/RELEASE_NOTES 已回填 | `git log/ls-remote` |
| 主仓文档 | `tools/release-1.0.34-receiver.md`、`tools/night-regression-1.0.34-receiver.md`、`README.md`、`tools/roadmap-remaining.md` | 本轮提交 |

## 3. 真机功能验证（KBUS 3.5.168/459 → d803 接收端 1.0.34/35，音量 0）

| 步骤 | 预期/结果 | 结论 | 证据 |
|---|---|---|---|
| 投屏 v1（80s，队列 v1/v2/v3） | d803 接收端播放，OSD 底部独立「画面比例：4:3」+「停止投屏」纵向排列不挤压 | PASS | `10_d803_osdbars_first.png` |
| D-pad 聚焦 | 按 ↑ 聚焦蓝色高亮按钮；↑/↓ 等焦点键不误触其它控件 | PASS | `11_d803_focus_43.png` |
| 连续循环切换 | 连续 OK：`4:3 → 适应 → 铺满 → 裁剪 → 16:9 → 4:3`，OSD 显示 `画面比例：适应/铺满/裁剪/16:9/4:3` 并 2.2s 淡出，按钮文字同步；焦点保持不变成暂停 | PASS | `12_d803_fit_osd.png`、`13_d803_fill_osd.png`、`14_d803_zoom_osd.png`、`15_d803_169_osd.png`、`16_d803_43_osd.png` |
| 画面变化/不重建 | 适应=原比例留黑；铺满=全宽拉伸；裁剪=放大裁切铺满；16:9=16:9 画幅（对 16:9 源与适应等效）；4:3=居中 4:3 压窄。切换期间 `PLAYING`、`posMs=32000` 持续前进 | PASS | 上述截图 + `sleep_e2e.py status` |
| 队列/自动连播/字幕 | v1 播完自动切 v2，仍保持 4:3 并提示「下一项已就绪」；长按 MENU 打开音轨/字幕面板显示 `und`/`字幕：关闭`；播放/历史/诊断/来源显示正常 | PASS | `17_d803_after_next.png`、`20_d803_track_panel.png` |
| 重启持久化 | stop → `am force-stop com.agentos.castreceiver` → 启动首页 → 重新投屏 v1，恢复 `画面比例：4:3` 无崩溃 | PASS | `18_d803_home_after_restart.png`、`19_d803_after_restart_43_osd.png` |
| 收尾 | stop 后 d803 回接收端首页 | PASS | `21_d803_home_final.png` |

说明：修复了首轮真机发现的问题——`cycleVideoAspect` 后 3s 自动隐藏栏清焦点会让下一次 OK 回落成暂停；最终构建在切换后重新保持按钮焦点并常驻 OSD 栏，连续 OK 稳定循环 5 档。修复前旧截图（`01*`–`07*`）保留作调试记录，最终验收以 `10*`–`21*` 为准。

## 4. 设备升级与最终核对（4/5 在线）

| 设备 | 结果 | 证据 |
|---|---|---|
| KBUSQGGE998HH6R4（USB，192.168.0.4） | 接收端升 1.0.34/35，SHA `c0102b6d…cfe572`，权限 12 项，Muted true/0，`desc.xml` 200/1788 B，首页前台；主 App 3.5.168/459 SHA `2c361e5c…709cd2`；电量 100% | `install-KBUS-final.log`、`final_KBUS_recv_1.0.34.png` |
| d803a8e7（USB，192.168.0.3） | 接收端 1.0.34/35，SHA 一致，权限 12 项，Muted true/speaker 0，`desc.xml` 200/1779 B，首页前台；主 App 3.5.168/459 一致；电量 74% | `install-d803-final.log`、`final_d803_recv_1.0.34.png` |
| V2055A（无线 192.168.0.141:5555） | 接收端 1.0.34/35，SHA 一致，权限 12 项，Muted true/0，`desc.xml` 200/1780 B，首页前台；主 App 3.5.168/459 一致；电量 83% | `install-V2055A-final.log`、`final_V2055A_recv_1.0.34.png` |
| 平板 HEY2-W09（无线 192.168.0.142:5555） | 接收端 1.0.34/35（荣耀风险勾选→继续安装→密码 250601→完成→打开），SHA 一致，权限 12 项，Muted true/0，`desc.xml` 200/1792 B，首页前台；主 App 3.5.168/459 一致；电量 85% | `install-PAD-final.log`、`final_PAD_recv_1.0.34.png` |
| 2020ba9a | 离线（`adb devices` 无，`adb connect 192.168.0.7:5555` 被拒）；接收端未升级 1.0.34，主 App 3.5.168 收尾（清理手动测试设备/失败 prefs/force-stop/接收端首页/核对）待补 | `final4-verify-20270102.txt` |

汇总证据：`artifacts/castreceiver-1.0.34/final4-verify-20270102.txt`（4 台接收端 SHA/版本/权限 12/音量 0/desc.xml 200/前台/电量 + 主 App SHA 匹配 + 2020 离线记录）。

## 5. 清理与遗留

- 构建产物保留：`cast-receiver/app/build/outputs/apk/release/app-release.apk`（已复制到 artifacts）；临时旧截图保留在 artifacts 便于追溯；接收端构建目录 `cast-receiver/app/build`、`domain/build` 为当前版本输出，未删除（D 盘空间充足）。主仓 3.5.168 的 `build-35168/` 与 `artifacts/apk-parts-3.5.168/` 仍保留。
- 2020ba9a 恢复在线后待办：①升级接收端 1.0.34/35 并核对 SHA、权限 12、音量 0、`/desc.xml` 200、首页截图；②升级/确认主 App 最终 3.5.168/459，清理注入的手动测试设备 `10.255.255.1:49152`/`192.168.0.254:49152` 与失败 prefs，force-stop 主 App，接收端回首页；③补五机最终核对与文档回填。
- 已知限制：2280x1080 宽屏上 16:9 固定画幅对 16:9 源与适应等效；4:3 源下 16:9 拉伸差异未单独截图（策略单测覆盖）。
