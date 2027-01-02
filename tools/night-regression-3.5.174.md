# 3.5.174 / 465 夜间真机回归：投屏诊断报告（一键生成/复制/导出）与 SiteView 设备收藏 UI 补走查

日期：2027-01-02。主 App `3.5.174/465`；接收端保持 `1.0.37/38` 不改。全程媒体音量 0/静音（KBUS 投屏音量 0/静音；V2055A/PAD/PE-TL10 speaker 0；X500 speaker 0）。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `CastDiagnosticsHarness`（新增纯 JVM） | **213 PASS / 0 FAIL** | `artifacts/3.5.174-main/CastDiagnosticsHarness.log`、`CastDiagnosticsHarness-compile.log` |
| 回归 `CastFavoriteHarness` | 100 / 0 | `artifacts/3.5.174-main/CastFavoriteHarness.log` |
| 回归 `CastReceiverPrefsHarness` | 218 / 0 | 同上 |
| 回归 `CastSleepTimerHarness` | 275 / 0 | 同上 |
| 回归 `CastDeviceSwitchHarness` | 63 / 0 | 同上 |
| 回归 `CastInterruptedSwitchHarness` | 116 / 0 | 同上 |
| 回归 `CastHistorySwitchHarness` | 107 / 0 | 同上 |
| 回归 `CastFailureHintPolicyHarness` | 168 / 0 | 同上 |
| 回归 `CastSenderIdentityHarness` | 25 / 0 | 同上（8 个旧 harness 合计 1072/0） |
| clean 离线构建 | 成功（`clean-build.log`、`compile.log`） | `artifacts/3.5.174-main/AgentOS-3.5.174-debug.apk` |
| APK | 192,452,050 B；SHA-256 `8403a01e4d23a8df574afc448638598585009bcb1eef30d9e7f8eab19a03904b`；MD5 `ec4b3e30ddac947025fcb000ef6eb1a0`；465/3.5.174；minSdk 26/targetSdk 28；manifest 14 权限不变 | APK、aapt 输出 |
| 12 分卷 | `artifacts/apk-parts-3.5.174/` manifest + part0..11；本地重组一致（末卷 7,902,674 B） | `_split_35174.py`、manifest |
| Gitee `v3.5.174` 13 附件 | 匿名逐卷 HTTP 200 / size / sha256 全匹配；下载重组 SHA-256 = `8403a01e…03904b` | `release-verify.log` |
| Gitee 历史资源 | `lib=1`（46,607,425 B SHA-256 `391aec…f2b3526` 匿名 200）；`tpl=19`（pairdrop 12,686,850 B `98c5a6…3dd58a6` 匿名 200）；`rootfs=3`（重组 148,121,806 B `00fd10…cb90c5` 匹配） | `release-verify.log`、`rootfs-verify.log`、`release-counts.log` |
| 旧附件清理 | 首次上传遇 1 GB 配额，核对本地旧版备份后仅删除 `v3.5.173` 13 附件；`v3.5.173=0`、`lib=1`/`tpl=19`/`rootfs=3` 未动 | `delete_old_35173.log`、`release-counts.log` |
| 接收端 | 保持 1.0.37/38：APK 5,764,686 B，SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e`；12 权限不变 | `artifacts/castreceiver-1.0.37/`（未重编） |

## 2. 真机 E2E（KBUS 3.5.174/465 → V2055A 接收端 1.0.37/38，音量 0）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 活动投屏 | `clip/clip2/clip3` 队列投 V2055A，30 分钟睡眠定时，`active=true / PLAYING / volume=0 / muted=true / nextPrefetched=true`；最近失败记录含未知 UDN 离线 4 次 | `portal-diagnostic-active.txt` |
| LanPortal `/api/cast/diagnostic` | HTTP 200，len≈2657（20:16:57），`text/plain; charset=utf-8`、`Cache-Control: no-store`；含 App 版本/型号/Android/局域网 IP/当前投屏状态/接收端/标题/位置/音量/静音/队列/下一项预载/AutoNext/睡眠定时/失败分类/设备列表/失败标记/player-prefs/最近来源说明/提醒/OEM/END；严格脱敏通过（无 http(s) URL、token=、password=、Authorization、Bearer 等） | `portal-diagnostic-active.txt`、`diag-e2e.log` |
| `?download=1` | `Content-Disposition: attachment; filename="agentos-cast-diagnostic-YYYYMMDD-HHmmss.txt"` + `text/plain; charset=utf-8`，内容同报告前缀 | `diag-e2e.log` |
| 原生入口/弹窗 | 首页「投屏诊断」→ 弹窗标题“投屏诊断报告（脱敏）”，状态“已生成（2663 字符）· 仅本机生成，不上传” | `01_kbus_home.png`、`02_kbus_diag_dialog_active.png` |
| 复制报告 | 状态变“已复制到剪贴板（2663 字符）” | `03_kbus_diag_copied.png` |
| 导出到下载 | 状态“已导出：下载/agentos-cast-diagnostic-20270102-202501.txt（…，2663 字符）”；设备文件 4569 B 已 pull，读取为合法 UTF-8 中文报告、含关键字段、无泄漏 | `04_kbus_diag_exported.png`、`exported-agentos-cast-diagnostic-20270102-202501.txt` |
| 刷新 | 重新生成并更新字符数（20:27:33 2612 字符） | `05_kbus_diag_refreshed.png` |
| 中断上下文 | 恢复播放后 force-stop V2055A，约 35 秒检测 `设备无响应（ConnectException）` → interrupted=true/active=false，快照 `clip.mp4 / V2055A / pos 3000 / reason 投屏连接中断，已停止`；门户诊断 len=2846 含 `存在：是`、`原设备：V2055A（192.168.0.141）`、最近结束原因、失败分类/记录；原生弹窗滚屏/刷新均显示该段 | `portal-diagnostic-interrupted.txt`、`06_kbus_diag_dialog_interrupted.png`、`07_kbus_diag_dialog_interrupted_scrolled1.png`、`07b_kbus_diag_dialog_interrupted_scrolled2.png`、`07c_kbus_diag_dialog_interrupted_refreshed.png` |
| 中断自动化 | `diag_int_e2e.py` 7 PASS / 0 FAIL；`diag_interrupted_ui.py` 9 PASS / 0 FAIL | `diag-int-e2e-summary.log`、`diag-interrupted-ui-summary.log` |
| 接收端恢复 | V2055A 重启后 `desc.xml` 200、1.0.37/38、最终 idle active=false | `09_v2055a_receiver_after_relaunch.png` |

说明：KBUS 上 `logcat -d -s CastDiagnostics` 为空，未把 Logcat 计为 PASS；功能证据为原生状态行/导出文件与门户接口。活动投屏时 KBUS 每秒刷状态，`uiautomator dump` 偶发 `ERROR: could not get idle state`，故活动态 UI 以坐标操作+截图为准；中断空闲后 dump 正常，`diag_interrupted_ui.py` 全绿。

## 3. SiteView 设备列表收藏/取消收藏 UI 补走查（KBUS 3.5.174）

| 步骤 | 结果 | 证据 |
| --- | --- | --- |
| 进入 SiteView | 首页展开服务列表点「苹果CMS 影视站 :8091」→「打开」成功进入 `SiteView` 并加载 maccms 首页（`exported=false` 不能 `am start`） | `site_01_siteview_open.png` |
| 无视频点投屏 | 弹出中文提示“无法投屏 / 未在当前页面检测到正在播放的视频”+「继续本地播放」，无崩溃 | `site_02_after_cast_btn.png`、`ui_site_dialog.xml` |
| 打开内网测试页 | 长按标题栏打开「打开地址」，输入 `http://192.168.0.63:8899/index.html` 并点「打开」；需先按返回隐藏输入法再点实际 bounds（软键盘会把弹窗上移），加载后 video 播放（muted autoplay） | `site_05_testpage_video.png`、`_http8899.err`（GET /index.html、/clip.mp4 200） |
| 打开设备弹窗 | 点顶栏「投屏」捕获视频 →「选择投屏设备」发现 3 台在线：`★ 上次使用 · V2055A` → `【手动】vivo X21A` → `AgentOS-HEY2` | `site_06_device_dialog.png`、`ui_site_device_dialog.xml` |
| 长按收藏 | 长按 `AgentOS-HEY2` 行：Toast「已收藏并置顶」，行变 `★ 收藏 · AgentOS-HEY2` 并置顶，V2055A `★ 上次使用 ·` 第二，vivo X21A 第三 | `site_07_fav_hey2_toast.png`、`site_08_fav_hey2_pinned.png`、`ui_site_device_fav.xml` |
| 收藏管理弹窗 | 点「★ 收藏/取消」→「收藏/取消收藏（★ 收藏置顶）」：`★ 收藏 · AgentOS-HEY2 · 192.168.0.142`、`☆ 未收藏 · V2055A · 192.168.0.141`、`☆ 未收藏 · vivo X21A · 192.168.0.3` | `site_09_fav_manage_dialog.png`、`ui_site_fav_manage.xml` |
| 管理弹窗取消 | 点 `AgentOS-HEY2` 行：Toast「已取消收藏」，关闭管理弹窗后列表恢复原顺序 V2055A → vivo X21A → AgentOS-HEY2（无 ★） | `site_11_unfav_list.png`、`ui_site_device_fav.xml` |
| 再收藏与落盘 | 再长按 `AgentOS-HEY2` 置顶；`cast_device_meta.xml` 中 `favorites=["uuid:d142b6e3-c4e2-3c09-8064-71176b369645"]` 已持久化；退出 SiteView 并停止测试服务器 | `site_12_refav_pinned.png`、`cast_device_meta.xml` |

说明：本走查只验证收藏/取消/排序/管理弹窗/持久化，不在 SiteView 发起实际投屏，未改变接收端状态；测试页视频 muted 播放，未打扰环境。

## 4. 设备升级与最终核对（当前 ADB 5 台物理设备在线；2020/d803 离线）

证据：`artifacts/3.5.174-main/final-verify-3.5.174.log`。`adb devices` 6 条 transport 中 `A3FEUN4104H03842` 与 `192.168.0.142:5555` 经 `getprop ro.serialno` 确认为同一台 HEY2-W09（USB+无线），不重复计数；`adb connect 192.168.0.7:5555`、`192.168.0.3:5555` 均被拒绝。

| 设备 | 主 App 3.5.174/465 | 接收端 1.0.37/38 | 最终核对 |
| --- | --- | --- | --- |
| KBUS（Android 12 API31，100%） | SHA `8403a01e…03904b` 匹配、main 权限 14 项无缺项 | SHA `5dff065a…3abc5e` 匹配、12 权限、Muted+speaker 0 | PASS；ReceiverService 前台运行；Host PC 访问 192.168.0.4:49152 desc 超时（未计失败项） |
| V2055A（Android 14 API34，100%） | SHA 匹配、权限无缺项 | SHA 匹配、12 权限、Muted+speaker 0 | PASS；desc 200 |
| PAD HEY2-W09（Android 14 API34，100%） | SHA 匹配、权限无缺项 | SHA 匹配、12 权限、Muted+speaker 0 | PASS；desc 200 |
| PE-TL10（API23/armeabi-v7a，78%） | 保留 3.6.78/377 未覆盖（API23 不装主 App） | SHA 匹配（pull 计算）、12 权限、Muted+speaker 0 | PASS（仅接收端）；IP 192.168.0.21 desc 200 |
| 乐视 X500（API23/arm64-v8a，91%） | 保留既有 `com.agentos.vmprobe 3.6.94/393`，绝不触碰 | SHA 匹配（pull 计算）、12 权限、speaker 0 | PASS（仅接收端）；IP 192.168.0.9 desc 200 |
| 2020ba9a（`.7:5555` 拒绝） | 离线 | 离线 | 本轮未计 PASS；待上线补 3.5.174 + 1.0.37 核对 |
| d803a8e7（`.3:5555` 拒绝） | 离线 | 离线 ADB（LAN desc 200） | 本轮未计 PASS；待恢复后补 3.5.174 + 1.0.37 核对 |

权限说明：APK manifest 14 项与 3.5.173 完全一致；Android 12/14 的 `dumpsys package` requested 会由系统隐式映射追加 `ACCESS_MEDIA_LOCATION`、`READ_MEDIA_AUDIO/VIDEO/IMAGES/VISUAL_USER_SELECTED`，不属于 manifest 新增（历史版本同样存在）。
