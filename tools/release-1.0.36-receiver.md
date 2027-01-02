# 接收端 1.0.36 / 37：画面/字幕设置局域网远程端点与持久化

日期：2027-01-02。主 App 配套 `3.5.170 / 461`；接收端 `1.0.36 / 37`（不改权限/协议/端口/UPnP 控制点、无 `.so`）。

## 1. 代码改动（cast-receiver）

- **新增纯 JVM `domain/.../cast/PlayerPrefsPolicy.kt`**：
  - `PlayerPrefs(videoAspect, subtitleSize, subtitleBackground)`；常量 `API_PATH=/__agentos/player-prefs`、`API_VERSION=1`、`MAX_BODY_BYTES=4096`、`MAX_VALUE_CHARS=64`、`CAPABILITIES=[videoAspect,subtitleSize,subtitleBackground]`。
  - `encodeResponse(prefs, versionName)` 输出 `ok/version/apiVersion/capabilities/videoAspect/videoAspectLabel/subtitleSize/subtitleSizeLabel/subtitleBackground/subtitleBackgroundLabel/subtitleBackgroundValue`；`errorJson(msg)`。
  - `parseUpdate(contentType, bodyBytes, current)`：严格 UTF-8（非法 400 `ERROR_BAD_UTF8`）、超长 413 `ERROR_BODY_TOO_LARGE`、支持 JSON 与 `application/x-www-form-urlencoded`（空/`text/plain` 自动识别 `{`）、其他 Content-Type 400；内置 flat JSON 解析（仅 string/bool，拒绝数字/嵌套/坏转义）；字段别名归一（`videoAspect/aspect/ratio/pictureAspect`、`subtitleSize/size/subtitleScale`、`subtitleBackground/subtitleBg/background/bg`，大小写与 `-`/`_` 无关）；缺字段保留 current、至少一个识别字段；非法值 `ERROR_BAD_ASPECT/ERROR_BAD_SIZE/ERROR_BAD_BACKGROUND`，字段类型错误 `ERROR_FIELD_TYPE`；校验失败不部分修改。
  - 严格解析函数 `parseAspectStrict`（FIT/FILL/ZOOM/FIXED_16_9/FIXED_4_3 及中文别名）、`parseSizeStrict`（SMALL/STANDARD/LARGE/EXTRA_LARGE 及中文别名）、`parseBackgroundStrict`（on/off/true/false/1/0/开/关）；`fromRaw` 使用 `VideoAspectPolicy.parseStored`/`SubtitleStylePolicy` 安全回退。
  - `isLanAddress(host)`：IPv4 `127/8,10/8,172.16-31,192.168/16,169.254/16`、IPv6 `::1,fe80,fc/fd`、`::ffff:` 映射与 `%zone` 允许；公网/非法/带端口字符串拒绝。
- **新增测试 `PlayerPrefsPolicyTest.kt`**：默认值、回退、严格解析、JSON/form 合法/非法/边界、缺字段、413、非 UTF-8、坏百分号、LAN 白名单/黑名单、中文错误常量；`:domain:test` **346/0/0/0**（35 XML，旧 312 项零回归）。
- **`ControlServer.kt`**：构造器/`startWithFallback` 新增可选 `playerPrefsGet`、`playerPrefsPost`；`serve()` 对 POST 在读 body 前按 Content-Length 与 `MAX_BODY_BYTES` 返回 413 JSON；`readBody` 改为 `readBodyBytes`，旧 SOAP 仍按 `String(bytes, UTF_8)`；`dispatch` 优先匹配端点，新增 GET/HEAD 与 POST 处理、`Json` 响应头（`application/json; charset=utf-8`）、`Cache-Control: no-store`、非 LAN 403 `FORBIDDEN`、异常/空 500 JSON。
- **`ReceiverService.kt`**：新增 `playerPrefsLock` 与 `receiverVersionName()`（`packageManager.getPackageInfo(packageName,0).versionName`，兼容未生成 BuildConfig）；传入两个回调；`currentPlayerPrefsLocked()` 读 Settings；`postPlayerPrefs` 锁内 `parseUpdate` → 成功则 `settings.setVideoAspectMode(...)`/`setSubtitleStyle(...)`（`commit()`）→ `CastBus.dispatchPlayerPrefs(res.prefs)` → 200 JSON 并在末尾加中文 message「已更新画面比例：… / 设置未变化」；失败返回对应 HTTP 状态与 `errorJson`；无播放页也可保存预设。
- **`CastBus.kt`**：`@Volatile playerPrefsListener` + 主线程 Handler，`dispatchPlayerPrefs(prefs)` 跨线程 post。
- **`PlayerActivity.kt`**：onCreate 加载偏好后注册 `CastBus.playerPrefsListener = { applyRemotePlayerPrefs(it) }`，onDestroy 清空；`applyRemotePlayerPrefs` 更新字段，仅 `VideoAspectPolicy.appliesTo(videoSurfaceKind())`（视频面）才 `applyVideoAspectMode(false,false)`/`applySubtitleStyle(false,false)` 并显示两行中文 OSD「远程设置已生效 / 画面比例：… · 字幕大小：… · 字幕背景：…」（2.4s，上移 84dp），不重建播放器、不持久化（服务已写）、不影响图片/音频；本地按钮/OSD 与远程互通。
- **`app/build.gradle.kts`**：`versionCode=37`、`versionName="1.0.36"`。
- 未改字幕解析/编码/外挂加载/失败隔离/轨道偏好、UPnP 控制/端口/SSDP、快照/恢复结构、权限清单（12 项）；无危险权限、无 `.so`。

## 2. 主机测试与构建

- `:domain:test` **346 tests / 0 failures / 0 errors / 0 skipped**（35 XML）。
- clean 离线构建 `gradlew.bat --offline --no-daemon clean :app:assembleRelease :domain:test` → **BUILD SUCCESSFUL in 1m 45s**（`artifacts/castreceiver-1.0.36/receiver-build.log`）。
- 产物：`AgentOS-CastReceiver-1.0.36.apk` **5,752,742 B**，SHA-256 `d422d6715cf89f37ea79e4bf1fffaf447ea14ed5c97646a2379ebde05e83b18a`；`SHA256SUMS` 97 B / SHA-256 `39ff275f71e473713001db80190d2bca9db0861088d4791e32fadf87bb76197a`；aapt versionCode 37 / versionName 1.0.36，minSdk 21 / targetSdk 28；权限 12 项与 1.0.35 完全一致；APK `.so` 数量 0。

## 3. Gitee Release `castreceiver-v1.0.36`

- 发布页：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.36
- 标题：`AgentOS 投屏 1.0.36：接收端画面/字幕设置局域网远程端点`
- 2 个附件：APK + `SHA256SUMS`（attach ID 见 `artifacts/castreceiver-1.0.36/upload.log`、`release-submit.log`）。
- 匿名逐字节校验（`release-verify.log`）：APK/SHA256SUMS HTTP 200、size/sha 均匹配，`ALL_ATTACHMENTS_MATCH=True count=2`。
- 已清理旧 `castreceiver-v1.0.35` 旧 2 附件（Release 页面与源码保留）。
- 仓库：cast-receiver master 提交（见 git log），tag `castreceiver-v1.0.36` 对齐推送；README/RELEASE_NOTES 已回填。

## 4. 真机验证（KBUS 主 App 3.5.170/461 → V2055A 接收端 1.0.36/37，音量 0）

- 投屏 `casttest/clip.mp4`（队列 clip/clip2/clip3，`subtitle=auto`，外挂字幕 ready）。
- LanPortal UI 远程切换画面比例 `FIT→FILL`、字幕大小 `STANDARD→EXTRA_LARGE`、字幕背景 `on→off`，接收端 `GET /__agentos/player-prefs` 同步返回 200 且值正确；接收端截图确认画面立即变化与两行完整 OSD「远程设置已生效 / 画面比例：铺满 · 字幕大小：特大 · 字幕背景：关」；播放 `posMs` 递增、队列/字幕/音量 0 正常。
- 直接端点 JSON POST `{"videoAspect":"ZOOM","subtitleSize":"SMALL","subtitleBackground":true}` 200 并即时应用；非法 `NOT_A_MODE` 返回 400 JSON 中文/错误码且不崩溃/不部分修改；LanPortal 代理非法值 400 中文不误报成功。
- 本地「画面比例」点按 FILL→ZOOM（裁剪），LanPortal 2.5s 轮询与直接端点均刷新一致。
- `am force-stop com.agentos.castreceiver`（pid 空）→ monkey 重开：直接端点与重新投屏后的 LanPortal 保持 `FIXED_4_3/LARGE/off`（4:3/大/关），seek 74000 自动切换 `clip3.mp4`（index 1）后样式保持、播放正常。
- 旧接收端 d803（1.0.35，端点 404）LanPortal GET 降级 `supported=false/needsUpgrade=true` + 中文提示、POST 502 + 提示；UI 下拉禁用并显示「接收端 1.0.36+ 支持，请在电视端调整」，原有投屏/轮询不受影响。
- 证据：`artifacts/3.5.170-main/prefs-device-e2e.log`、`prefs-ui-e2e.log`、`prefs-ui-old.log`、截图 `01`–`19`。

## 5. 设备升级与最终核对

| 设备 | 接收端 1.0.36/37 | SHA-256 / 权限 | 音量 / desc.xml | 最终截图 |
| --- | --- | --- | --- | --- |
| KBUS | 13:41:26 | `d422d671…83b18a` 一致；12 项 | Muted true + 0；200 | `final5_KBUS_recv_1.0.36.png` |
| 2020ba9a | 13:44:41 | 一致；12 项 | Muted true + 0；200 | `final5_2020_recv_1.0.36.png`、`final_2020_recv_home_after_cleanup.png` |
| V2055A | 13:32:33 | 一致；12 项 | Muted true + 0；200 | `final5_V2055A_recv_1.0.36.png` |
| 平板 HEY2-W09 | 13:42:42 | 一致；12 项（无缺失；荣耀系统注入 `GET_INSTALLED_APPS` 非 APK 权限） | Muted true + 0；200 | `final5_PAD_recv_1.0.36.png` |
| d803a8e7 | 离线，未升级（旧 1.0.35 作 404 降级实测） | 未核对 | desc 200（旧端） | 无最终截图（如实记录） |

- 最终核对脚本 `artifacts/3.5.170-main/_final_verify_35170.ps1`，日志 `final5-verify-20270102.txt`：4 台 `RESULT PASS`（接收端 SHA/权限 12/音量 0/desc 200/首页前台），d803 `CHECK_FAIL (offline)`。
- 2020ba9a 上线后补做：主 App 3.5.170/461 与接收端 1.0.36/37 升级、清理检查 `cast_manual_devices.xml items=[]`、`cast_prefs.xml` 正常、`cast_device_meta.xml` 仅真实设备、force-stop 主 App、接收端从桌面图标回首页；最终接收端首页截图留存。

## 6. 已知限制/遗留

- d803a8e7 待恢复 USB/无线 ADB 后补升级 1.0.36/37 并补采最终核对。
- 端点仅对局域网地址开放；仅修改画面比例/字幕大小/字幕背景，不改播放器其它能力；无播放页时可预设，起播沿用。
