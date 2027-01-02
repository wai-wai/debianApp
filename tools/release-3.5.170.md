# 3.5.170 / 461 发布说明：投屏画面与字幕设置远程控制（主 App + 接收端 1.0.36）

日期：2027-01-02。主 App `3.5.170 / 461`；配套接收端 `1.0.36 / 37`。

## 一、包信息

- 主 App `com.agentos.vmprobe`，versionName `3.5.170` / versionCode `461`，minSdk 26 / targetSdk 28。
- `AgentOS-3.5.170-debug.apk`：**192,419,282 B**，SHA-256 `62b9027d2f8941dbf08e9deeb6c42ea7573a0059bdd3712658a6629a1bbeed5f`，MD5 `2b757fba9bf0d86ce4559bbbf2ff79be`。
- 12 分卷（16 MiB/卷）+ `apk-manifest.json`，本地重组 `recombine 192419282 True`；`artifacts/apk-parts-3.5.170/`、`artifacts/3.5.170-main/upload-files.json`。
- clean 离线构建：`gradlew.bat --offline --no-daemon --init-script artifacts/_build35170.gradle clean :app:assembleDebug`，**BUILD SUCCESSFUL in 1m 10s**（`artifacts/3.5.170-main/main-build.log`）。
- 权限与 3.5.169 一致：aapt manifest 14 项 uses-permission（无新增危险权限、无 `.so`）。
- 接收端 `1.0.36 / 37`：`AgentOS-CastReceiver-1.0.36.apk` **5,752,742 B**，SHA-256 `d422d6715cf89f37ea79e4bf1fffaf447ea14ed5c97646a2379ebde05e83b18a`，`SHA256SUMS` 97 B / SHA-256 `39ff275f71e473713001db80190d2bca9db0861088d4791e32fadf87bb76197a`，clean 离线构建 **BUILD SUCCESSFUL in 1m 45s**，`:domain:test` **346 tests / 0 failures / 0 errors / 0 skipped**（35 XML）；权限保持 12 项（11 android.permission + 1 动态接收权限），无 `.so`。

## 二、主 App 改动

1. **策略 `CastReceiverPrefsPolicy`（纯 JVM）**：端点常量（`/__agentos/player-prefs`、端口 49152、apiVersion 1、旧端提示「接收端 1.0.36+ 支持，请在电视端调整」）、host 清洗与 URL 构造、`isVideoCast` 仅视频判定、字段/值归一化与别名（`aspect/videoAspect`、`size/subtitleSize`、`bg/subtitleBackground` 等）、中文标签（适应/铺满/裁剪/16:9/4:3；小/标准/大/特大；开/关）、`postBody` 生成接收端 form（`videoAspect=FILL` 等）、中文成功/失败消息、响应 JSON flat 解析（坏 JSON/超长/缺字段安全回退，`apiVersion<1` 或 capabilities 缺项/404/连接失败降级为 `needsUpgrade=true`）、提交状态机 `SelectionState`（`onSelect`/`beginSubmit`/`onSubmitSuccess`/`onSubmitFailure` 回滚/`mergePolled` 在 pending/busy 时不覆盖本地值）。
2. **`LanCastBridge.receiverPrefs`**：仅当前 `active && direct` 的视频会话可用，否则 409 `NO_VIDEO_SESSION`；优先 `deviceIp`、其次缓存/网关 location host；直连 `http://host:49152/__agentos/player-prefs`（connect 1200ms / read 1600ms），支持 get/set；接收端 404/405/501/连接异常时 GET 降级 `ok=true,supported=false,needsUpgrade=true`、POST 返回 502 + 中文旧端提示；非法参数本地 400 中文；成功返回完整字段与中文 message；不改变原有音量/Seek/队列/睡眠定时/换设备续播逻辑。
3. **`LanPortal` 路由与面板**：
   - Host 新增 `castReceiverPrefs(action, field, value)`（`MainActivity`、`LanPortalKeepAliveService` 已转发）。
   - 新增 `GET/POST /api/cast/player-prefs` → `handleCastPlayerPrefs`：GET 用 query、POST 用 form；失败返回中文 JSON；成功（含降级）返回 `ok/supported/needsUpgrade/version/videoAspect(+Label)/subtitleSize(+Label)/subtitleBackground(+Label)/message`。
   - 视频预览页「正在投屏」面板新增 `castPrefsBox`「接收端画面与字幕」区域（仅视频显示）：三个原生下拉（画面比例 5 档、字幕大小 4 档、字幕背景 开/关），深/浅色主题、桌面与手机宽度均 `flex-wrap` 自适应不挤压；`prefsIsVideo` 隐藏图片/音频；180ms 防抖提交、pending/sending 期间轮询不覆盖、失败回滚已确认值并中文 toast 不误报成功；2.5s 节流轮询与本地按钮互通，新投屏/换设备/换标题重置重探测；旧接收端禁用下拉并显示中文降级提示；状态版本/提示显示「接收端 1.0.36 · 可远程调节」。

## 三、配套接收端 1.0.36 改动（详见 `tools/release-1.0.36-receiver.md`）

- 新增纯 JVM `PlayerPrefsPolicy`：LAN 地址白名单（IPv4 私有/环回/link-local、IPv6 `::1/fe80/fc/fd/::ffff:`，拒绝公网/畸形/带端口），`MAX_BODY_BYTES=4096`、`MAX_VALUE_CHARS=64`，GET 响应 JSON（capabilities/apiVersion/version/labels/message），POST 严格 UTF-8 解码（坏 UTF-8 400 `ERROR_BAD_UTF8`）、JSON/form（含别名）、缺失字段保留当前值、至少一字段、非法值 400 中文/错误码且不部分修改、字段类型错误 400、超长 413。
- `ControlServer` 新增 GET/POST 端点（读 body 前检查 Content-Length 413、403 非 LAN JSON、500 异常 JSON、`Cache-Control: no-store`），旧 SOAP/UPnP 行为保持；`ReceiverService` 锁内校验并持久化 Settings（`videoAspectMode`/`subtitleStyle`，commit）再通过 `CastBus.dispatchPlayerPrefs` 主线程通知；无播放页仍可保存预设；`PlayerActivity.applyRemotePlayerPrefs` 仅视频面立即应用（不重建/不暂停/不中断队列字幕音量历史），显示两行完整中文 OSD「远程设置已生效 / 画面比例：铺满 · 字幕大小：特大 · 字幕背景：关」；图片/音频不误改；本地按钮/OSD 与远程状态互通。

## 四、主机测试

- 主 App 新增 `CastReceiverPrefsHarness`：**183 PASS / 0 FAIL**（`artifacts/3.5.170-main/prefs-harness.log`）。
- 回归全绿（`artifacts/3.5.170-main/regression-harness.log`）：`CastSleepTimerHarness` 225/0、`CastDeviceSwitchHarness` 63/0、`CastInterruptedSwitchHarness` 116/0、`CastHistorySwitchHarness` 107/0、`CastFailureHintPolicyHarness` 168/0、`CastSenderIdentityHarness` 25/0。
- 接收端 `:domain:test` **346/0/0/0**（35 XML；新增 `PlayerPrefsPolicyTest`，旧 312 项零回归）；`receiver-1036` 曾先跑通过后最终 clean 构建复跑通过。

## 五、Gitee Release 与附件

- 主 App：`v3.5.170`（https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.170），附件 manifest + 12 分卷共 13 个；匿名逐卷校验 `artifacts/3.5.170-main/release-verify.log`（`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192419282`）；旧 `v3.5.169` 13 附件已清理（Release 页面保留）。
- 接收端：`castreceiver-v1.0.36`（https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.36），2 附件 APK+SHA256SUMS；匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`；旧 `castreceiver-v1.0.35` 2 附件已清理。
- 具体 attach ID 见各目录 `upload.log`、`release-submit.log`、`release-verify.log`、`cleanup-*.log`。

## 六、真机验证（2027-01-02，KBUS 3.5.170/461 → V2055A 接收端 1.0.36/37，音量 0）

- **投屏与远程设置**：`casttest/clip.mp4`（队列 clip/clip2/clip3、`subtitle=auto`，外挂 `clip.zh-1.srt`，`subtitleState=ready`）；LanPortal UI 下拉远程切换画面比例 `FIT→FILL`（铺满）、字幕大小 `STANDARD→EXTRA_LARGE`（特大）、字幕背景 `on→off`（关），接收端截图显示画面比例/字幕字号/背景立即变化与两行完整中文 OSD（`artifacts/3.5.170-main/15_lanportal_ui_remote.png`、`16_recv_ui_remote_osd.png`、`02_recv_fill_osd.png` 等），播放进度持续、`volume=0`、队列/字幕正常；中文 toast「已更新画面比例：铺满」「已更新字幕大小：特大」「已更新字幕背景：关」。
- **直接端点**：`GET/POST /__agentos/player-prefs` 正常，JSON POST `{"videoAspect":"ZOOM","subtitleSize":"SMALL","subtitleBackground":true}` 200 并即时应用；非法 `NOT_A_MODE` 400 JSON；LanPortal 代理非法值 400 中文不误报成功。
- **本地按钮互通**：接收端本地「画面比例」按钮点按从 `FILL→ZOOM`（裁剪），LanPortal UI 2.5s 轮询刷新一致（`UI_LOCAL_REFLECT_OK aspect=ZOOM`，`18_lanportal_ui_local_reflected.png`）；receivr UI 控制栏/焦点顺序保持正常。
- **force-stop 重启持久化**：远程设 `FIXED_4_3/LARGE/off`（4:3/大/关）→停止投屏→`am force-stop com.agentos.castreceiver`（pid 空）→monkey 重开，直接端点与重新投屏后的 LanPortal 均保持 `FIXED_4_3/LARGE/off`（`prefs-device-e2e.log` P_*）；重新投屏播放（`clip2.mp4`）正常、seek 74000 后自动推进 `clip3.mp4`（queue index 1，`P_NEXT_ADVANCED=True`），`12_recv_next_item_style_kept.png` 显示 4:3/大/关保持。
- **旧接收端降级**：真实 d803a8e7（接收端 1.0.35，`/__agentos/player-prefs` HTTP 404）投屏中 LanPortal GET 返回 `ok=true,supported=false,needsUpgrade=true,message=接收端 1.0.36+ 支持，请在电视端调整`，POST 返回 HTTP 502 中文提示；LanPortal UI 禁用三个下拉并显示同样提示（`19_lanportal_ui_old_404_degrade.png`，`OLD_UI_DEGRADE_OK true`），原有状态轮询/播放/队列不受影响。
- **模拟不可达**：force-stop 接收端后 GET 降级、POST 502 中文提示；monkey 重开后 GET 恢复 `supported=true`。
- **深浅色与手机布局**：`18b_lanportal_ui_dark.png` 深色主题正常；420px 手机宽度下三个下拉自动换行两行（`MOBILE_LAYOUT` box width 350 = clientW/scrollW，无溢出），`18c_lanportal_ui_mobile.png`。
- 证据：`artifacts/3.5.170-main/prefs-device-e2e.log`、`prefs-ui-e2e.log`、`prefs-ui-old.log`、截图 `01`–`19`；接收端截图与直接端点输出见同目录。

## 七、设备升级与最终核对

| 设备 | 主 App 3.5.170/461 | 接收端 1.0.36/37 | 最终核对 |
| --- | --- | --- | --- |
| KBUSQGGE998HH6R4 | 已升级（13:28:41） | 已升级（13:41:26） | **PASS**：main/recv SHA 与预期一致、权限 14/12 项无缺失、Muted+0、desc 200、首页截图 |
| 2020ba9a | 已升级（13:44:28） | 已升级（13:44:41） | **PASS**：SHA 一致、权限 14/12 项无缺失、Muted+0、desc 200、首页截图；补清理确认 `cast_manual_devices.xml items=[]`、`cast_prefs.xml` 仅正常 `AgentOS-HEY2/192.168.0.142`、`cast_device_meta.xml` 仅 4 台真实设备；已 force-stop 主 App 并从桌面图标回接收端首页（`final_2020_recv_home_after_cleanup.png`） |
| V2055A（固定无线 `.141`） | 已升级（13:41:56） | 已升级（13:32:33） | **PASS**：SHA 一致、权限 14/12 项无缺失、Muted+0、desc 200、首页截图 |
| 平板 HEY2-W09（固定无线 `.142`） | 已升级（13:43:28） | 已升级（13:42:42） | **PASS**：SHA 一致、权限 14/12 项无缺失、Muted+0、desc 200、首页截图 |
| d803a8e7 | 本轮 USB/无线 ADB 离线 | 仍 1.0.35（HTTP 49152 可用，作为真实旧端 404 降级测试设备） | 未计入 PASS；如实记录，待恢复 ADB 后补升 |

- 最终核对脚本 `artifacts/3.5.170-main/_final_verify_35170.ps1`，日志 `final5-verify-20270102.txt`；4 台 `RESULT PASS`，d803 `CHECK_FAIL (offline)`。系统在 Android 13+ 额外列出的 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 为平台隐式映射，APK manifest 权限仍为 14 项。截图 `final5_{KBUS,2020,V2055A,PAD}_{main_3.5.170,recv_1.0.36}.png`。
- 清理：删除过期 `build-35169/`、`artifacts/apk-parts-3.5.169/`（当前保留 `build-35170/`、`artifacts/apk-parts-3.5.170/`；接收端 `cast-receiver/app/build` 为 1.0.36 当前输出）。
