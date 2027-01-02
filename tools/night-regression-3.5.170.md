# 3.5.170 / 461 夜间真机回归：投屏画面与字幕设置远程控制（+ 接收端 1.0.36）

日期：2027-01-02。主 App 3.5.170/461；接收端 1.0.36/37。全程媒体音量 0/静音。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 新增 `CastReceiverPrefsHarness` | **183 PASS / 0 FAIL** | `artifacts/3.5.170-main/prefs-harness.log` |
| 回归 `CastSleepTimerHarness` | 225 PASS / 0 FAIL | `regression-harness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 PASS / 0 FAIL | 同上 |
| 回归 `CastInterruptedSwitchHarness` | 116 PASS / 0 FAIL | 同上 |
| 回归 `CastHistorySwitchHarness` | 107 PASS / 0 FAIL | 同上 |
| 回归 `CastFailureHintPolicyHarness` | 168 PASS / 0 FAIL | 同上 |
| 回归 `CastSenderIdentityHarness` | 25 PASS / 0 FAIL | 同上 |
| 接收端 `:domain:test` | **346 tests / 0 failures / 0 errors / 0 skipped**（35 XML） | `artifacts/castreceiver-1.0.36/receiver-build.log` |
| 主 App clean 离线构建 | BUILD SUCCESSFUL in 1m 10s | `artifacts/3.5.170-main/main-build.log` |
| 接收端 clean 离线构建 | BUILD SUCCESSFUL in 1m 45s | `artifacts/castreceiver-1.0.36/receiver-build.log` |
| 主 App APK | 192,419,282 B / SHA-256 `62b9027d…1bbeed5f` / MD5 `2b757fba…ff79be`；versionCode 461 / 3.5.170；权限 14 项不变 | `AgentOS-3.5.170-debug.apk`、`badging` |
| 接收端 APK | 5,752,742 B / SHA-256 `d422d671…83b18a`；versionCode 37 / 1.0.36；权限 12 项不变、`.so` 0 | `artifacts/castreceiver-1.0.36/AgentOS-CastReceiver-1.0.36.apk`、`permissions.txt` |
| 12 分卷本地重组 | 一致（`recombine 192419282 True`） | `artifacts/apk-parts-3.5.170/`、`split.log` |
| Gitee Release 校验 | 主 `v3.5.170` 13 附件逐卷 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`；接收端 `castreceiver-v1.0.36` 2 附件匿名校验 `ALL_ATTACHMENTS_MATCH=True count=2` | 各目录 `release-verify.log` |

## 2. 真机 E2E（KBUS 3.5.170/461 → V2055A 接收端 1.0.36/37，音量 0）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 投屏准备 | `casttest/clip.mp4`（queue clip/clip2/clip3，`subtitle=auto`，外挂字幕 `clip.zh-1.srt` ready），active/direct/PLAYING，volume 0 | `prefs-device-e2e.log` T1_* |
| LanPortal UI 远程切换 | 画面比例 FIT→FILL、字幕大小 STANDARD→EXTRA_LARGE、字幕背景 on→off；toast 中文；接收端直接端点 200 同步；播放 posMs 递增、队列/字幕保持 | `prefs-ui-e2e.log`、`15_lanportal_ui_remote.png` |
| 接收端 OSD/画面变化 | 远程设置后 OSD「远程设置已生效 / 画面比例：铺满 · 字幕大小：特大 · 字幕背景：关」完整显示，画面比例/字幕样式立即生效不重建不暂停 | `16_recv_ui_remote_osd.png`、`02`–`05_recv_*.png` |
| 直接端点合法/非法 | JSON POST 合法 200 并生效；非法 `NOT_A_MODE` 400 JSON；代理非法值 400 中文不误报成功 | `prefs-device-e2e.log` T1_DIRECT_INVALID/T1_INVALID_VALUE |
| 本地按钮 → LanPortal 一致 | 接收端本地「画面比例」点按 FILL→ZOOM，LanPortal 2.5s 轮询刷新 `ZOOM`（`UI_LOCAL_REFLECT_OK`） | `prefs-ui-e2e.log`、`18_lanportal_ui_local_reflected.png` |
| force-stop 重启保持 | 设 4:3/大/关后停止→force-stop 接收端（pid 空）→monkey 重开：直接端点与重新投屏 LanPortal 均保持 4:3/大/关 | `prefs-device-e2e.log` P_*、`10`/`11_recv_restart_*.png` |
| 下一项保持 | 重新投屏后 seek 74000 自动切换到 clip3（index 1），4:3/大/关保持、PLAYING、音量 0 | `P_NEXT_ADVANCED=True`、`12_recv_next_item_style_kept.png` |
| 旧接收端 404 降级 | 真实 d803（1.0.35）端点 404：LanPortal GET `ok=true,supported=false,needsUpgrade=true` + 提示；POST 502 + 提示；UI 三个下拉禁用并显示「接收端 1.0.36+ 支持，请在电视端调整」，原投屏/轮询正常 | `prefs-device-e2e.log` OLD_D803_*、`prefs-ui-old.log`、`19_lanportal_ui_old_404_degrade.png` |
| 接收端不可达降级/恢复 | force-stop V2055A 接收端后 GET 降级/ POST 502 中文提示；重开后 GET 恢复 supported=true | `prefs-device-e2e.log` D_* |
| 深/浅色 + 手机布局 | 深色截图正常；420px 宽度三个下拉自动换行两行无横向溢出（box/clientW=scrollW=350） | `18b_lanportal_ui_dark.png`、`18c_lanportal_ui_mobile.png` |

说明：接收端 OSD 初版单行「远程设置：画面比例…」在真机被截断，已改为两行主+副文案（主「远程设置已生效」，副完整三字段）并重新 clean 构建/安装/复测；本地 D-pad 测试改为稳定点按按钮坐标（1236,606）避免焦点记忆影响，实际本地点按与 LanPortal 轮询互通验证通过。

## 3. 设备升级与最终核对

| 设备 | 主 App 3.5.170/461 | 接收端 1.0.36/37 | 最终核对 |
| --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 13:28:41 | 13:41:26 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| 2020ba9a | 13:44:28 | 13:44:41 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图；补清理+force-stop 主 App+接收端回首页截图 |
| V2055A（`.141:5555`） | 13:41:56 | 13:32:33 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| 平板 HEY2-W09（`.142:5555`） | 13:43:28 | 13:42:42 | **PASS**：SHA 一致、权限 14/12 项、Muted+0、desc 200、首页截图 |
| d803a8e7 | 离线（`device not found`） | 1.0.35（旧端 404 降级实测设备） | 未计入 PASS，如实记录待补 |

- 证据：`artifacts/3.5.170-main/final5-verify-20270102.txt`、`final5-run.log`、`_final_verify_35170.ps1`；截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.170,recv_1.0.36}.png` 与 `final_2020_recv_home_after_cleanup.png`。
- 统一门户验证：LanPortal `/api/cast/player-prefs` GET/POST 与 UI 下拉均按 `https://192.168.0.4:8446` Basic 鉴权访问正常；旧接收端 d803 404 与 V2055A 拒绝连接均返回中文降级提示，未影响原有投屏控制。
- 清理：`build-35169/`、`artifacts/apk-parts-3.5.169/` 已删除；保留 `build-35170/`、`artifacts/apk-parts-3.5.170/` 与 `artifacts/castreceiver-1.0.36/`。

## 4. 遗留

1. d803a8e7 待 USB 或无线 ADB 恢复后补升级主 App 3.5.170/461 与接收端 1.0.36/37，并补采 SHA/权限/首页截图。
2. 接收端 1.0.36 未修改字幕解析/编码/轨道偏好、UPnP 协议/端口/权限；远程控制仅在局域网端点开放，公网/非 LAN 403。
