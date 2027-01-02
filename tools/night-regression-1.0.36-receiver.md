# 夜间回归记录：接收端 1.0.36/37（画面/字幕设置局域网远程端点）

日期：2027-01-02。主 App 配套 `3.5.170 / 461`；接收端 `1.0.36 / 37`。全程媒体音量 0 / 静音。

## 1. 构建与单测

| 项目 | 结果 | 证据 |
|---|---|---|
| `:domain:test` | **346 tests / 0 failures / 0 errors / 0 skipped**（35 XML；新增 `PlayerPrefsPolicyTest`，旧 312 项零回归） | `artifacts/castreceiver-1.0.36/receiver-build.log` |
| clean 离线构建 | `gradlew.bat --offline --no-daemon clean :app:assembleRelease :domain:test` → BUILD SUCCESSFUL in 1m 45s | 同上 |
| APK | `AgentOS-CastReceiver-1.0.36.apk` 5,752,742 B，SHA-256 `d422d6715cf89f37ea79e4bf1fffaf447ea14ed5c97646a2379ebde05e83b18a`，versionCode 37 / 1.0.36，minSdk 21 / targetSdk 28 | `artifacts/castreceiver-1.0.36/` |
| SHA256SUMS | 97 B（LF），SHA-256 `39ff275f71e473713001db80190d2bca9db0861088d4791e32fadf87bb76197a`，内容 `<APK SHA-256>  AgentOS-CastReceiver-1.0.36.apk` | `SHA256SUMS` |
| 权限/.so | 12 项与 1.0.35 一致；`.so` 0 | `permissions.txt` |

## 2. Gitee Release 与仓库

| 项目 | 结果 | 证据 |
|---|---|---|
| Release `castreceiver-v1.0.36` | 已创建（标题「AgentOS 投屏 1.0.36：接收端画面/字幕设置局域网远程端点」） | `release-submit.log` |
| 附件 | APK + SHA256SUMS 共 2 个 | `upload.log`、`finish.log` |
| 匿名逐字节校验 | `ALL_ATTACHMENTS_MATCH=True count=2` | `release-verify.log` |
| 旧附件清理 | `castreceiver-v1.0.35` 旧 2 附件已删除（Release 页面保留） | `cleanup-1.0.35.log` |
| cast-receiver git | master 提交并推送；tag `castreceiver-v1.0.36` 对齐 | `git log/ls-remote` |
| 主仓文档 | `tools/release-1.0.36-receiver.md`、`tools/night-regression-1.0.36-receiver.md`、`tools/release-3.5.170.md`、`tools/night-regression-3.5.170.md`、`README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json` | 本轮提交 |

## 3. 真机功能验证

| 步骤 | 结果 | 证据 |
| --- | --- | --- |
| `GET /__agentos/player-prefs` | HTTP 200 JSON：version 1.0.36、apiVersion 1、capabilities 3 项、canonical 值 + 中文标签 + `message` | `prefs-device-e2e.log` T1_RECV_INITIAL |
| 远程切换 3 项 | 画面比例 FIT→FILL、字幕大小 STANDARD→EXTRA_LARGE、字幕背景 on→off；端点即时返回、OSD/画面立即生效、播放进度递增 | `prefs-ui-e2e.log`、`15`/`16` 截图 |
| 直接 JSON/form POST | 合法 JSON 200 生效；非法值 400 JSON 中文；LanPortal 代理非法 400；不崩溃/不部分修改 | `prefs-device-e2e.log` T1_DIRECT_* |
| 本地按钮互通 | 本地画面比例 FILL→ZOOM，LanPortal 2.5s 轮询刷新一致 | `prefs-ui-e2e.log`、`18` 截图 |
| force-stop 持久化 | 设 4:3/大/关后强停重启，直接端点与重新投屏均保持；下一项 clip3 保持样式 | `P_*` 日志、`10`–`12` 截图 |
| 旧接收端降级 | d803 1.0.35 端点 404：LanPortal GET 降级/POST 502 中文；UI 控件禁用并显示「接收端 1.0.36+ 支持，请在电视端调整」 | `OLD_D803_*`、`prefs-ui-old.log`、`19` 截图 |
| 无播放页预设/图片音频隔离/权限 | 纯 JVM 策略与源码接线测试覆盖（无播放页保存、图片/音频不触发、`isLanAddress` 403/413/400 等） | `CastReceiverPrefsHarness`、`PlayerPrefsPolicyTest` |
| 收尾 | `/api/cast/stop`、接收端回首页，音量 0/Muted | `final5-verify-20270102.txt` |

## 4. 设备升级与最终核对

| 设备 | 结果 |
| --- | --- |
| KBUSQGGE998HH6R4 | 1.0.36/37（13:41:26），SHA 一致、权限 12 项、Muted+0、desc 200、首页截图；**PASS** |
| 2020ba9a | 1.0.36/37（13:44:41），SHA/权限/音量/desc/首页核对 **PASS**；补清理+force-stop 主 App+接收端回首页 |
| V2055A（`.141:5555`） | 1.0.36/37（13:32:33），SHA/权限/音量/desc/首页核对 **PASS** |
| 平板 HEY2-W09（`.142:5555`） | 1.0.36/37（13:42:42，荣耀风险确认→继续安装→密码 250601），SHA/权限/音量/desc/首页核对 **PASS** |
| d803a8e7 | 离线，仍 1.0.35（旧端 404 降级实测）；未计入 PASS，待补升级与核对 |

- 证据：`artifacts/3.5.170-main/final5-verify-20270102.txt`、`final5_{KBUS,2020,V2055A,PAD}_recv_1.0.36.png`、`final_2020_recv_home_after_cleanup.png`。

## 5. 清理与遗留

- 当前保留 `cast-receiver/app/build`（1.0.36 当前输出）；主仓过期 `build-35169/`、`artifacts/apk-parts-3.5.169/` 已删除，保留 `build-35170/`、`artifacts/apk-parts-3.5.170/`、`artifacts/castreceiver-1.0.36/`。
- 遗留：d803a8e7 恢复 ADB 后补升级主 App 3.5.170/461 + 接收端 1.0.36/37 并补最终核对。
