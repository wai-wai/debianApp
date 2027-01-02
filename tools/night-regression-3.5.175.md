# 夜间回归 — 3.5.175/466 + 接收端 1.0.38/39（2027-01-02）

## 范围

- 主 App 3.5.175/466：识别接收端 HTTP 403 `sender_blocked`，新增失败分类与中文提示「接收端已屏蔽本机，请在接收端首页『屏蔽名单/管理』解除后再试」，覆盖 Seek/暂停/新投屏/中断/历史/换设备/诊断。
- 接收端 1.0.38/39：纯 JVM `SenderBlockPolicy` + 持久化屏蔽名单（IPv4/IPv6 规范化、去重、上限 32、单项解除/清空、损坏回退）＋首页「屏蔽名单/管理」入口＋媒体控制 403 拦截；GET/desc/health/player-prefs 保持可用。
- 不改权限 12 项 / 无 `.so` / 协议端口不变；测试音量 0。

## 回归结果

| 项 | 结果 | 证据 |
| --- | --- | --- |
| 接收端 `:domain:test` | **430 / 0 / 0 / 0**（37 XML；新增 SenderBlockPolicyTest 46，旧 384 零回归） | `artifacts/castreceiver-1.0.38/domain-test-2.log` |
| 接收端 clean 构建 | SUCCESS；APK 5,783,932 B SHA-256 `f9f87c7bc351c08b314d9c0d5c0c684eddb4d3123841456adb96ae3b92521dc8` | `artifacts/castreceiver-1.0.38/receiver-build.log` |
| 接收端真机 E2E | **40 PASS / 0 FAIL** | `artifacts/castreceiver-1.0.38/device/block-e2e.log` |
| 主 App CastBlockedHintHarness | **81 PASS / 0 FAIL** | `artifacts/3.5.175-main/CastBlockedHintHarness.log` |
| 主 App 回归 9 harness | **1366 PASS / 0 FAIL**（FailureHint 168、ReceiverPrefs 218、Favorite 100、SleepTimer 275、DeviceSwitch 63、InterruptedSwitch 116、HistorySwitch 107、SenderIdentity 25、Diagnostics 213） | `artifacts/3.5.175-main/*Harness.log` |
| 主 App clean 构建 | SUCCESS；APK 192,452,050 B SHA-256 `142b3c9c29e45f4ea5caf22806ea606f079645076e5a59a79913e37e94d12e87` | `artifacts/3.5.175-main/clean-build.log` |
| 分卷 | 12 卷 + manifest（13 文件）；重组校验 True | `artifacts/apk-parts-3.5.175/` |
| Gitee 主 App Release | 13 附件匿名逐字节 HTTP 200 + 哈希全匹配；重组 SHA 一致；旧 v3.5.174=0 | `artifacts/3.5.175-main/release-verify.log` |
| Gitee 接收端 Release | 2 附件匿名逐字节 HTTP 200 + 哈希匹配；旧 castreceiver-v1.0.37=0 | 同上 |
| 历史资源保护 | lib 1（SHA `391aec…f2b3526`）、tpl 19（pairdrop SHA `98c5a6…3dd58a6`）、rootfs 3（重组 `00fd10…cb90c5`）全部匿名 200 匹配 | 同上；`FINAL_OK=True` |
| 最终计数 | v3.5.175=13、v3.5.174=0、lib=1、tpl=19、rootfs=3、recv 1.0.38=2、recv 1.0.37=0 | `artifacts/3.5.175-main/release-counts.log` |

## 真机流程（V2055A 接收端 1.0.38/39 + KBUS 主 App 3.5.175/466）

1. 播放 `clip.mp4`（`volume=0`）时进入接收端首页「屏蔽名单/管理」→ 屏蔽最近来源 V1986A（192.168.0.4）；弹窗标记已屏蔽并显示清空按钮。
2. 当前播放不中断：`PLAYING`、位置 0→45000ms；Seek(+15000ms) 与暂停返回本地 HTTP 502 中文屏蔽提示，状态 `lastError/seekError` 带提示；接收端 logcat `403 sender_blocked action=Seek/Pause`。
3. 新投屏：主 App UI 显示「投屏已中断：clip2.mp4」+ 完整屏蔽提示；`interrupted=true`，`interruptedReason` 含 `HTTP 403 sender_blocked 本机已被接收端屏蔽`；接收端未创建新会话；logcat 记录 SetAVTransportURI/Stop 403。
4. 解除后主页恢复可屏蔽候选；Seek 立即 200 成功；播放继续。
5. force-stop 接收端重开：名单保留（已屏蔽 192.168.0.4）；新投屏仍被拒并显示中文提示。
6. 清空名单后新投屏成功；清理结束待机首页截图 `34_v2055a_final_home.png`。

## 设备核对（5 台物理在线）

- KBUS：主 App 3.5.175/466 SHA 匹配，14 权限子集 PASS；接收端 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 → PASS。
- V2055A：主 App 3.5.175/466 SHA 匹配、14 权限子集 PASS；接收端 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 → PASS。
- PAD（HEY2-W09）：主 App 3.5.175/466 SHA 匹配、14 权限子集 PASS；接收端 1.0.38/39 SHA 匹配、12 权限、Muted+0、desc 200 → PASS。
- X500：主 App 保留 3.6.94/393 未触碰；接收端 1.0.38/39 SHA 匹配、12 权限、speaker0、desc 200 → PASS（仅接收端）。
- PE-TL10：主 App 保留 3.6.78/377 未装；接收端仍 1.0.37/38（加密锁屏，adb/pm install 返回 `INSTALL_CANCELED_BY_USER`，待解锁后补装 1.0.38）；旧版 desc 200 → 待补。
- 2020/d803：ADB 离线未升级；d803 LAN `192.168.0.3:49152/desc.xml` 200 → 待上线补核对。

## 备注

- `/api/cast/start` 为乐观异步受理：上游 403 通过 `interrupted`/`interruptedReason`/UI 中断卡与日志呈现；`/api/cast/seek` 与 `/api/cast/play` 同步控制失败返回本地 HTTP 502 + 中文 error。
- 接收端 1.0.38 首页自动化需要在播放时用 `FLAG_ACTIVITY_CLEAR_TOP (0x04000000)` 将 MainActivity 置前并重新应用竖屏锁，避免 Back 触发停止；已固化到 `block_e2e.py`。
- V2055A/PAD 后台一段时间后接收端 HTTP 曾短暂无响应，拉起接收端前台后 desc 200 恢复；最终核对全部在线接收端 desc 200。
