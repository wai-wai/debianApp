# v3.5.174 / 465 发布记录：投屏诊断报告（一键生成/复制/导出）与 SiteView 设备收藏 UI 补走查

日期：2027-01-02。主 App `3.5.174/465`；接收端保持 `1.0.37/38` 不改（无协议/端口改动）。全程媒体音量 0/静音。

## 1. 产物

| 项目 | 值 |
| --- | --- |
| APK | `AgentOS-3.5.174-debug.apk`，192,452,050 B |
| versionName / versionCode | `3.5.174` / `465`，minSdk 26 / targetSdk 28 |
| SHA-256 | `8403a01e4d23a8df574afc448638598585009bcb1eef30d9e7f8eab19a03904b` |
| MD5 | `ec4b3e30ddac947025fcb000ef6eb1a0` |
| manifest 权限 | 14 项，与 3.5.173 完全一致；无新增权限、无 `.so` |
| 分卷 | `artifacts/apk-parts-3.5.174/`：`apk-manifest.json` + `apk.part0`…`apk.part11`（12 卷，16 MiB/卷，末卷 7,902,674 B） |
| 构建 | `gradlew.bat --offline clean :app:assembleDebug` 成功（`artifacts/3.5.174-main/clean-build.log`） |
| Release | Gitee `v3.5.174`，13 附件，IDs `4519718,4519720,4519723,4519724,4519725,4519729,4519730,4519732,4519733,4519734,4519735,4519739,4519741` |

## 2. 功能实现

- **新增纯 JVM `CastDiagnosticsPolicy`（严格脱敏中文报告）**：
  - 常量：`MAX_REPORT_CHARS=12000`、`MAX_HISTORY=10`、`MAX_DEVICES=32`、`MAX_FAILURES=16`、`MAX_FIELD=240`；超长报告尾部附“报告过长已截断，原始 N 字符”，输入长度硬上限 8000 字符。
  - 脱敏顺序：任意 scheme URL 整体替换 `[URL已脱敏]` → `?...` 查询串替换 `?[查询串已脱敏]` → `Authorization` 头替换 `Authorization: ***`（新增 `AUTH_HEADER_RE`）→ `Bearer/Basic` 凭证 → `token/password/passwd/pwd/pass/secret/auth/cookie/sid/sessionid/session/apikey/api_key/signature/sig/key` 的 `=`/`:`/`：` 赋值与中文 `密码/口令/令牌/密钥` 赋值均替换 `***`；去 CR/LF/TAB/控制字符/Unicode 行分隔符/bidi 格式符并折叠空格，换行安全。
  - 路径：去 `?`/`#`，绝对路径/`~`/`..`/含冒号/`content`/`file` 前缀只保留 basename，相对路径最多末 3 层；上限 80/120。
  - 报告分段：头部（时间/App 版本/设备型号/Android/局域网 IP/脱敏说明）、`当前投屏状态`（active/paused/state/状态说明/接收端/标题/播放位置/音量/静音/队列数/下一项预载/AutoNext/睡眠定时或 EOI 剩余/最近错误摘要）、`最近结束原因与失败分类`（复用 `CastFailureHintPolicy`，标注 OEM 后台冻结可能性）、`中断续播上下文`（存在/时间/原设备/标题/位置/暂停状态/原因分类，不含 token/URL）、`最近投屏历史摘要（最多 10 条）`（时间/类型/设备/结果/位置/相对路径，不含完整 URL/查询串）、`投屏设备列表`（别名/原名/在线/延迟/收藏/手动/上次使用/失败标记/IP，最多 32 台）、`最近失败设备记录`（按时间降序最多 16 条，次数夹 1..999，非法时间显示未知）、`接收端画面与字幕设置（player-prefs，1.0.36+）` 三态、`最近投屏来源记录`（接收端 1.0.37 未开放 HTTP 只读接口时给出中文说明，不输出媒体 URL）、`提醒与已知 OEM 后台冻结说明`、`===== END =====`。
- **Android 采集层 `CastDiagnostics`**：仅采集 App 版本/设备型号/Android API/局域网 IP（遍历 NetworkInterface 取 site-local IPv4，不读 SSID/定位/IMEI/剪贴板）；读取 `LanCastBridge.statusJson`、`CastService.isAutoNextEnabled`、`CastHistoryStore`、`LanCastBridge.cachedDeviceInfos()`/`discover`、`CastManualStore.isFavoriteKey`、`CastFailureStore.snapshot/tagForInfo`、`LanCastBridge.receiverPrefs`。`LanCastBridge` 新增 `cachedDeviceInfos()`（同步返回缓存副本，不触发 SSDP）。
- **主 App 首页入口与弹窗**：首页新增「投屏诊断」卡片行（“生成脱敏报告 · 复制 / 导出到下载（不含 token 与完整 URL）”）；弹窗标题“投屏诊断报告（脱敏）”，内含可滚动等宽文本框（屏高 50% 夹 220–430dp）、按钮行「刷新 / 复制报告 / 导出到下载」、底部状态行与关闭按钮；后台线程生成，不阻塞主线程；复制后状态行与 Toast 显示字符数；导出复用项目 `DiagBundle.saveDownloads` 写入公共下载目录 `agentos-cast-diagnostic-YYYYMMDD-HHmmss.txt`（沿用现有导出方式，不新增权限），失败中文提示；空/旧/损坏状态安全降级。
- **LanPortal**：新增 `GET /api/cast/diagnostic`（`text/plain; charset=utf-8`，`Cache-Control: no-store`；`?download=1` 加 `Content-Disposition: attachment; filename=<报告文件名>`）；Host 提供 `castDiagnostic()` 钩子，MainActivity 与 LanPortalKeepAliveService 均接入 `CastDiagnostics.generate`；上下文为空时返回降级中文报告。
- **SiteView 设备收藏 UI 补走查**：沿用 3.5.173 原生设备弹窗长按/「★ 收藏/取消收藏」管理入口，完成真机走查（见第 4 节）。
- **兼容性**：通知动作（暂停/下一项/定时加时取消/停止）、画面与字幕、音量/Seek/队列/换设备/中断/历史/睡眠定时/失败提示路径均未改语义；接收端无改动。

## 3. 主机测试

| Harness | 结果 | 日志 |
| --- | --- | --- |
| `CastDiagnosticsHarness`（新增，纯 JVM 单元 + 接线检查） | **213 PASS / 0 FAIL** | `artifacts/3.5.174-main/CastDiagnosticsHarness.log` |
| 回归 `CastFavoriteHarness` | 100 / 0 | `CastFavoriteHarness.log` |
| 回归 `CastReceiverPrefsHarness` | 218 / 0 | `CastReceiverPrefsHarness.log` |
| 回归 `CastSleepTimerHarness` | 275 / 0 | `CastSleepTimerHarness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 / 0 | `CastDeviceSwitchHarness.log` |
| 回归 `CastInterruptedSwitchHarness` | 116 / 0 | `CastInterruptedSwitchHarness.log` |
| 回归 `CastHistorySwitchHarness` | 107 / 0 | `CastHistorySwitchHarness.log` |
| 回归 `CastFailureHintPolicyHarness` | 168 / 0 | `CastFailureHintPolicyHarness.log` |
| 回归 `CastSenderIdentityHarness` | 25 / 0 | `CastSenderIdentityHarness.log` |

覆盖：duration/time/filename/labels、脱敏（token/password/Bearer/Authorization/URL/查询串/中文密码）、换行/控制符清洗、路径脱敏、空/未投屏报告、活动时长定时/暂停/EOI、lastEnd 分类脱敏、中断上下文、12 条历史截 10、35 台设备截 32、20 条失败截 16 排序/次数夹取、非法时间未知、prefs 三态、recentSenders 截 8、超大输入触发 12000 截断与 END、稳定输出、源码接线检查（policy 无 `import android.`、collector 不读 SSID/IMEI/deviceId/LocationManager、Manifest 14 权限计数）。8 个旧 harness 回归合计 **1072 PASS / 0 FAIL**。

## 4. 真机 E2E（KBUS 3.5.174/465 发送 → V2055A 接收端 1.0.37/38，音量 0/静音）

- **LanPortal 接口**：制造未知 UDN (`uuid:no-such-device-35174`) 投屏失败，记录失败分类 `OFFLINE`（设备离线/不在局域网，4 次）。活动投屏 `clip.mp4` 三首队列、设置 30 分钟睡眠定时、音量 0+静音后：`/api/cast/status` 为 `active=true / PLAYING`；`/api/cast/diagnostic` HTTP 200、len≈2657（20:16:57 快照 `portal-diagnostic-active.txt`），包含 App 版本 `3.5.174 (465)`、设备型号 `vivo V1986A`、Android `12 (API 31)`、局域网 IP `192.168.0.4`、运行状态/接收端 V2055A（192.168.0.141）/标题 clip.mp4/位置 00:02 / 01:20/音量 0 / 100/静音是/队列 3 项/下一项预载是/AutoNext 开启/睡眠定时、最近失败记录、设备列表（含失败标记）、player-prefs「接收端 1.0.37 · 画面比例：裁剪 · 字幕大小：标准 · 字幕背景：开」、最近来源说明、提醒/OEM 说明与 END。严格脱敏检查通过：无 `http(s)://`、`token=`、`password=`、`Authorization`、Basic 凭据或 `?path=` 等泄漏。`?download=1` 返回 `Content-Disposition: attachment; filename="agentos-cast-diagnostic-YYYYMMDD-HHmmss.txt"` 与 `text/plain; charset=utf-8`，内容同正常报告前缀（`portal-diagnostic-active.txt`、`portal-diagnostic-interrupted.txt`）。
- **原生 UI（坐标自动化，活动投屏期间 app 每秒刷状态，`uiautomator dump` 偶发无法 idle，故以截图/状态行/导出文件为证据）**：
  - 点击首页「投屏诊断」打开弹窗：标题“投屏诊断报告（脱敏）”，状态“已生成（2663 字符）· 仅本机生成，不上传”；截图 `02_kbus_diag_dialog_active.png`。
  - 「复制报告」→ 状态“已复制到剪贴板（2663 字符）”（`03_kbus_diag_copied.png`）。
  - 「导出到下载」→ 状态“已导出：下载/agentos-cast-diagnostic-20270102-202501.txt（…，2663 字符）”（`04_kbus_diag_exported.png`）；pull 文件 4569 B 保存为 `exported-agentos-cast-diagnostic-20270102-202501.txt`，读取为合法 UTF-8 中文报告，含上述关键字段且无 token/URL 泄漏。
  - 「刷新」重新生成并更新字符数（`05_kbus_diag_refreshed.png`，20:27:33 时 2612 字符）。
  - 说明：本轮 KBUS 上 `logcat -d -s CastDiagnostics` 为空，UI 反馈与导出文件已作为功能证据；未把 Logcat 计为 PASS。
- **中断续播上下文**：播放入口恢复后 force-stop V2055A 接收端，约 35 秒 CastService 检测到 `设备无响应（ConnectException）` → `interrupted=true, active=false`，快照 `interruptedTitle=clip.mp4, interruptedDevice=V2055A, interruptedPosMs=3000/5000, reason=投屏连接中断，已停止`。门户诊断 len=2846，含 `中断续播上下文 / 存在：是 / 原设备：V2055A（192.168.0.141）`、`最近结束原因与失败分类`、`最近失败设备记录`（`portal-diagnostic-interrupted.txt`）。重新打开原生弹窗并滚屏，XML/截图确认 `存在：是`、`原设备：V2055A`、原因 interrupted、历史含已中断（`06_kbus_diag_dialog_interrupted.png`、`07_kbus_diag_dialog_interrupted_scrolled1.png`、`07b_kbus_diag_dialog_interrupted_scrolled2.png`）；中断状态点「刷新」仍保持中断上下文（`07c_kbus_diag_dialog_interrupted_refreshed.png`）。`diag_interrupted_ui.py` **9 PASS / 0 FAIL**（`diag-interrupted-ui-summary.log`），`diag_int_e2e.py` **7 PASS / 0 FAIL**（`diag-int-e2e-summary.log`）。测试后已 `monkey` 重启 V2055A 接收端（`desc.xml` HTTP 200、1.0.37/versionCode 38、finish 截图 `09_v2055a_receiver_after_relaunch.png`）。
- **SiteView 设备收藏 UI 走查（KBUS 真机）**：
  - 入口：从主界面展开服务列表点「苹果CMS 影视站 :8091」→「打开」进入 `SiteView`（`exported=false`，不能 `am start`），加载 maccms 影视站首页（`site_01_siteview_open.png`）；无播放视频时点顶栏「投屏」弹出中文提示“无法投屏 / 未在当前页面检测到正在播放的视频”+“继续本地播放”（`site_02_after_cast_btn.png`），符合无视频降级预期。
  - 长按标题栏「影视站」打开「打开地址」输入 `http://192.168.0.63:8899/index.html`（内网测试页，含 autoplay muted 视频）→ 加载成功（`site_05_testpage_video.png`，测试用 Python http.server 8899 已停止）。
  - 点顶栏「投屏」捕获视频打开「选择投屏设备」：发现 3 台在线设备，初始顺序 `★ 上次使用 · V2055A` → `【手动】vivo X21A` → `AgentOS-HEY2`（`site_06_device_dialog.png` / `ui_site_device_dialog.xml`）。
  - 长按 `AgentOS-HEY2` 行：Toast「已收藏并置顶」，列表立即重排 `★ 收藏 · AgentOS-HEY2` 第一、`★ 上次使用 · V2055A` 第二、`【手动】vivo X21A` 第三（`site_07_fav_hey2_toast.png`、`site_08_fav_hey2_pinned.png` / `ui_site_device_fav.xml`）。
  - 点「★ 收藏/取消」打开管理弹窗「收藏/取消收藏（★ 收藏置顶）」：`★ 收藏 · AgentOS-HEY2 · 192.168.0.142`、`☆ 未收藏 · V2055A · 192.168.0.141`、`☆ 未收藏 · vivo X21A · 192.168.0.3`（`site_09_fav_manage_dialog.png` / `ui_site_fav_manage.xml`）。
  - 点击 `AgentOS-HEY2` 行取消收藏：Toast「已取消收藏」，弹窗关闭回到设备列表并恢复原顺序 V2055A → vivo X21A → AgentOS-HEY2（`site_11_unfav_list.png` / `ui_site_device_fav.xml`）。
  - 再长按 `AgentOS-HEY2` 重新收藏并确认置顶（`site_12_refav_pinned.png`）；`run-as com.agentos.vmprobe cat shared_prefs/cast_device_meta.xml` 显示 `favorites=["uuid:d142b6e3-c4e2-3c09-8064-71176b369645"]` 已落盘，与 3.5.173 持久化兼容。收藏操作不触发投屏，接收端音量/播放状态不受影响；走查结束已退出 SiteView 回桌面并停止测试服务器。

## 5. 设备升级与最终核对（当前 ADB 5 台物理设备在线；2020/d803 离线）

证据：`artifacts/3.5.174-main/final-verify-3.5.174.log`。`adb devices` 共 6 条 transport，其中 `A3FEUN4104H03842` 与 `192.168.0.142:5555` 均为同一台 HEY2-W09（serialno 相同，USB+无线），不重复计数。

| 设备 | OS/API/ABI | 电量 | 主 App | 接收端 1.0.37/38 | 结果 |
| --- | --- | --- | --- | --- | --- |
| KBUS（V1986A） | Android 12 / API31 / arm64-v8a | 100% | 3.5.174/465 SHA `8403a01e…03904b` 匹配、manifest 14 权限无缺项 | SHA `5dff065a…3abc5e` 匹配、12 权限、Muted+speaker0 | PASS（主 App 已升级；ReceiverService 前台运行；Host PC 访问 192.168.0.4:49152 desc 本轮超时，未计为失败项） |
| V2055A | Android 14 / API34 / arm64-v8a | 100% | 3.5.174/465 SHA 匹配、权限无缺项 | SHA 匹配、12 权限、Muted+speaker0 | PASS；desc 200 |
| PAD HEY2-W09 | Android 14 / API34 / arm64-v8a | 100% | 3.5.174/465 SHA 匹配、权限无缺项 | SHA 匹配、12 权限、Muted+speaker0 | PASS；desc 200 |
| PE-TL10 | Android 6 / API23 / armeabi-v7a | 78% | 保留既有 3.6.78/377（不装主 App，未覆盖） | SHA 匹配、12 权限、Muted+speaker0 | PASS（仅接收端）；IP 192.168.0.21 desc 200 |
| 乐视 X500 | Android 6 / API23 / arm64-v8a | 91% | 保留既有 `com.agentos.vmprobe 3.6.94/393`（绝不触碰） | SHA 匹配、12 权限、speaker0（静音流已 0） | PASS（仅接收端）；IP 192.168.0.9 desc 200 |
| 2020ba9a | — | — | `192.168.0.7:5555` 拒绝连接 | — | ADB 离线未计 PASS；待上线补 3.5.174 + 1.0.37 核对 |
| d803a8e7 | — | — | `192.168.0.3:5555` 拒绝连接 | — | ADB 离线未计 PASS；LAN `192.168.0.3:49152/desc.xml` HTTP 200，待恢复后补 3.5.174 + 1.0.37 核对 |

权限说明：APK manifest 14 项无缺项；Android 12+ dumpsys 会由系统隐式附加 `ACCESS_MEDIA_LOCATION`、API34 附加 `READ_MEDIA_AUDIO/VIDEO/IMAGES/VISUAL_USER_SELECTED`，不属于 manifest 新增权限（与上一版一致）。接收端 12 项含 `USE_FULL_SCREEN_INTENT` 与 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

## 6. Gitee Release、配额与清理

- 首次上传 `v3.5.174` part0 报「文件大小已超出仓库附件配额：1 GB」；枚举所有 Release 附件确认当前只存在 `lib=1`、`tpl=19`（其中 18 个仍被 `Templates.java` 引用、pairdrop 为历史在用）、`rootfs=3`、`v3.5.173=13`，无其他可删过期资源。通过 CDP 核对本地 `v3.5.173` APK 与 12 分卷 SHA/大小全部匹配并复制 manifest 为 `apk-manifest-3.5.173.json` 后，按版本轮换仅删除 `v3.5.173` 旧 13 附件（`delete_old_35173.log` 13/13），配额释放后重试上传成功；未删除任何 `tpl`/`rootfs`/`lib`。
- 新建 Release `v3.5.174`，分三批上传并绑定 13 附件 IDs（见第 1 节，`bind13.log`）。匿名逐卷校验 `release-verify.log`：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192452050`，13 个附件 HTTP 200、size/SHA-256 匹配；下载字节重组 SHA-256 = `8403a01e4d23a8df574afc448638598585009bcb1eef30d9e7f8eab19a03904b` 与 APK 一致；`rootfs` 3 附件重组 148,121,806 B SHA-256 `00fd108bb18072f5537426354c33cdd2cf61a42488310efd2f32928445cb90c5` 匹配（`rootfs-verify.log`）。
- 历史资源保护：`lib/maccms10-clean.sql.gz` HTTP 200、46,607,425 B、SHA-256 `391aec141b0287e09d321f62f319c48650506c179cfd972475ba9b6f6f2b3526` 匹配；`tpl/pairdrop-1.11.5-bundle.tar.gz` HTTP 200、12,686,850 B、SHA-256 `98c5a6efd3ebcb9c261adaaf0e82a3aff23ff3ea991f8de187e0eff803dd58a6` 匹配。
- 最终计数（`release-counts.log`）：`v3.5.174=13`、`v3.5.173=0`、`lib=1`、`tpl=19`、`rootfs=3`。
- 本地备份保留：`artifacts/3.5.173-main/AgentOS-3.5.173-debug.apk` 与 `apk-manifest-3.5.173.json`；历史 `lib`/pairdrop/其余 18 个在引用 tpl 未动。
- 清理：删除过期 `artifacts/apk-parts-3.5.173/`（旧 APK + manifest 备份仍保留于 `artifacts/3.5.173-main/`）；保留当前 `artifacts/apk-parts-3.5.174/`、`artifacts/3.5.174-main/`、`artifacts/castreceiver-1.0.37/`、`app/build/`。测试用 Python http.server 8899 已停止，V2055A 接收端已重启回首页，KBUS 退出测试页。

## 7. 提交

- 主仓 `master` 已提交并推送（功能/文档初始提交 `b61ddb7`；文档/notes 最终提交见远端 HEAD），tag `v3.5.174` 已更新到最终文档提交并推送。
- cast-receiver 仓未改动，HEAD `4f50c05`、tag `castreceiver-v1.0.37` 保持。
- Gitee Release `v3.5.174` 说明已回填最终附件验证、真机 E2E、SiteView 走查与设备核对结果。
