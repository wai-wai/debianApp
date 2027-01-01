# v3.5.161（versionCode 452）热修复：LanPortal 页面脚本初始化中断导致投屏面板/队列/停止恢复本地失效

## 根因与修复
- 3.5.160 在 KBUS 真机做浏览器回归时发现 LanPortal 文件预览页内联脚本在加载阶段抛 `ReferenceError: s is not defined`，`投屏` 按钮无响应，所有投屏/队列/停止回本地事件未绑定。
- 根因：`LanPortal.java` 拼装脚本时 `renderQueue(s);` 被放到 `screenState(s)` 函数闭合 `}` 外（脚本顶层执行），加载即异常中断后续 `btnOpen.addEventListener` 等绑定。
- 修复：将 `renderQueue(s);` 移入 `screenState(s)` 函数体内、删除顶层调用；`versionCode=452`、`versionName=3.5.161`；接收端 1.0.27 无改动不发版。

## 真机验证
- **KBUS（V1986A，Android 12）**：3.5.161 安装 Success，versionName=3.5.161/452，lastUpdateTime `2027-01-01 07:49:55`，base.apk SHA-256 `a9c6304…c7f8f` 与发布包一致；媒体音量 0，接收端 1.0.27 保持。
- **真实浏览器回归（KBUS LanPortal → V2055A 接收端，静音 WAV，V2055A 音量 0/Muted=true）**：
  - 页面加载无 JS 异常；点击「投屏」设备发现成功（1 台 `AgentOS 投屏 · 192.168.0.141`）。
  - 本地播放到约 7.775s 起投：接收端 `PLAYING`、`resumedFromMs=7775`、`path=audtest/a1.wav`、`muted=true`、`volume=0`；页面显示「已从 00:07 接着听」，本地暂停。
  - 点击停止：页面提示「已停止投屏，本地预览已恢复」，本地音频 `currentTime≈15.37s` 继续播放，接收端 `active=false`。证据 `artifacts/3.5.161-main/kbus-local-resume-browser.log`。
- **KBUS LanPortal API 32/32 PASS**：`startMs=8000` 生效；音频 4 项队列预载；上移/下移、置为下一项/立即播放（`play_next`/`set_next`/`play`）重排与预载覆盖；移除后预载更新；`play` 触发 `needsRestart` 后按目标索引重启；清空队列预载清除且最后一项 `needsStop`；历史 `resumeable=true`、`resumeMs>0`、文案含「上次听到」「接着听」，按历史 `resumeMs` 重新播放位置继续。证据 `artifacts/3.5.161-main/kbus-audio-queue-e2e.log`。
- **KBUS 3.5.161 截图**：`KBUS_161_home.png`、`KBUS_161_lanportal_dialog_cred.png`、`KBUS_161_toast_copy_account.png`、`KBUS_161_toast_copy_password.png`、`KBUS_161_casting_overview.png`、`V2055A_161_receiver_osd_audio.png`（均在 `artifacts/3.5.155-real/ui/`）。
- **平板（3.5.160/451，横屏，音量 0）**：
  - 安装队列杀进程恢复/重试：备份原 `shared_prefs/tpltasks_v1.xml` 后注入轻量模板 `gotify` 为 `queued`；启动后进入 `running 3%`；此时 `am force-stop` 杀进程，并删除文件锁；重启 App 队列文件自动标记 `failed/interrupted`，商店卡片显示「已中断 · 可重试」（截图 `PAD_160_queue_interrupted_retry.png`）；点「重试」后重新安装并最终 `done`（`PAD_160_queue_retrying.png`、`PAD_160_queue_after_retry.png`）；队列 5 条均为 done（原 `filebrowser/dufs/phpsysinfo/maccms` 保留，新增 `gotify`），商店稳定无异常，未破坏已装 maccms 数据。恢复后 XML `artifacts/3.5.161-main/pad_tpltasks_after_retry.xml`，原始备份 `artifacts/3.5.160-main/pad_tpltasks_backup.xml`。
  - 宽屏浅/深色补图：`PAD_160_home_land.png`、`PAD_160_openlist_detail_light.png`（服务详情凭据卡账号/密码独立复制按钮）、`PAD_160_more_sheet_light.png`、`PAD_160_settings_light.png`、`PAD_160_settings_dark.png`、`PAD_160_home_dark.png`、`PAD_160_more_sheet_dark.png`、`PAD_160_cast_panel_dark.png`（投屏面板含 LanPortal 凭据卡独立复制按钮）、`PAD_160_me_dark.png`、`PAD_160_func_dark.png`。
- **V2055A（主 App 3.5.160/451，接收端 1.0.27，音量 0）**：从 KBUS 投音频作为真实接收端，`PlayerActivity` 前台 OSD 截图 `V2055A_161_receiver_osd_audio.png`，`desc.xml` 200、接收端 `muted=true/volume=0`；按 HOME 退后台 3s/13s `desc.xml` 仍 200；按电源息屏后 `mWakefulness=Asleep`，5s/20s `desc.xml` 000（`ReceiverService isForeground=true` 但息屏后网络/进程不可达），按用户要求不强行唤醒，已列为遗留（息屏/锁屏期间不可发现，需评估加 WakeLock/WifiLock 或系统白名单）。
- **2020ba9a**：保持 3.5.160/451（此前已验证凭据分开复制登录 maccms 成功），本轮未升级 3.5.161；**d803a8e7**：低电离线未操作。

## 构建与发版
- clean 离线构建 `artifacts/_build35161.gradle`：BUILD SUCCESSFUL in 2m 3s（日志 `artifacts/3.5.161-main/build.log`）。
- APK `artifacts/3.5.161-main/AgentOS-3.5.161-debug.apk`：192,304,594 B；SHA-256 `a9c63047668bd437cebf2d57bfd3b962b5e4cc61287992bf235ba459584c7f8f`；MD5 `4aea205780f1d599df83f62e586dfbb5`；aapt 452/3.5.161。
- 分卷 `artifacts/apk-parts-3.5.161/`（apk-manifest.json + apk.part0..11，16MiB/卷）；Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.161`：清理旧 v3.5.160 的 13 个附件（剩 0）；上传并绑定 v3.5.161 13 个附件（manifest + part0..11，ID：`4494538,4494541,4494542,4494543,4494544,4494545,4494546,4494547,4494548,4494553,4494554,4494555,4494556`），匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=a9c63047...84c7f8f`（日志 `artifacts/3.5.161-main/release-verify.log`）。
- `dist/app-update.json` 更新为 3.5.161/452；README P277、`tools/roadmap-remaining.md` 133 已回填。

## 遗留
- 3.5.161 仅 KBUS 真机验证/升级；2020ba9a、平板、V2055A 仍为 3.5.160，待升级 3.5.161 复验。
- V2055A 息屏后接收端网络不可达（需进一步评估 WakeLock/WifiLock/电池白名单）；V2055A 引导卡（后台高耗电/忽略电池优化/后台弹出界面）本轮未复测，设备已息屏不唤醒。
- d803a8e7 低电离线未操作。

---

## 后续补记（2027-01-01 09:xx）：接收端 1.0.28/29 与 3.5.161 全机升级

- **接收端 1.0.28（versionCode 29）已发版**：clean 离线 `clean :domain:test :app:assembleRelease --offline --no-build-cache --console=plain --no-daemon` BUILD SUCCESSFUL（3m36s），`:domain:test` **210 / 0 / 0**；APK `AgentOS-CastReceiver-1.0.28.apk` **5,684,230 B**，SHA-256 `11df01542cabc93f12086abeddedd349d019a03c91c26db8617f7c7b1a15757c`，MD5 `a4f9acf56e24c0480ddfccc7748aa635`，`aapt` versionCode 29/1.0.28，新增仅 normal `WAKE_LOCK`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`（服务 `foregroundServiceType="mediaPlayback"`），无新增危险权限、无 `.so`。
- **改动**：默认开启可关闭「息屏保持连接」CPU `PARTIAL_WAKE_LOCK` + `WIFI_MODE_FULL_HIGH_PERF` Wi‑Fi 锁（服务销毁/停止/关闭开关释放；亮屏解锁广播+health tick 强制重收敛修复 ROM 冻结释放 WakeLock 后 `isHeld` 仍 true）；HTTP 看门狗 10s 真实 `GET /__health`（阈值 2、冷却 30s 自动 `requestRebind()` 不中断播放）与 SSDP 15s socket 健康检查；`DiagLog`/`SessionSnapshotStore` 主线程阻塞清理；首页/自检/诊断中文状态、电源状态与 vivo 引导（不虚报）。根因实证旧版 HTTP 无响应为系统 freezer cgroup（`4:freezer:/frozen`、线程 D/wchan=0），非磁盘 IO/主线程 fsync/锁泄漏。
- **真机验收**：
  - 接收端 V2055A（`192.168.0.141:5555`，Android 14，媒体音量 0/SetMute 1）与 KBUS（V1986A，Android 12，媒体音量 0）均 UI 模拟安装并核对 `base.apk` SHA-256 与发布包一致（V2055A lastUpdateTime `09:19:47`、KBUS `09:18:06`）。
  - V2055A：启动后 WakeLock ACQ、WifiLock type=4、FGS `types=00000002`、`/desc.xml` 200 0.064s；息屏 T+1s/5s 200（0.055s/0.185s），**T+20s/60s cgroup `/frozen`、`DISABLED ... mIsFrozen`、HTTP 000**（OriginOS 系统冻结限制）；唤醒 +3s cgroup `/`、WakeLock 重 ACQ、HTTP 200 0.043s；锁屏亮屏态 SOAP `SetMute`/`SetVolume 0`/`GetVolume`/`GetTransportInfo` 200（`CurrentVolume=0`、`NO_MEDIA_PRESENT`）。
  - KBUS：启动后 cgroup `/`、WakeLock ACQ、HTTP 200 0.040s；息屏 T+2s 200，T+10/22s `/frozen`/000；唤醒 +3s（锁屏态）WakeLock 重新 ACQ（09:19:23.165）、cgroup `/`、HTTP 200 0.046s；最终包 100 次 HTTP/SOAP `ok=100 fail=0 max_roundtrip_s=0.080`；force-stop 后无残留锁，重启 PID 8504 锁重持有、HTTP 200 0.056s。截图 `artifacts/3.5.155-real/ui/KBUS_128_final_home_keepalive.png`。
  - 限制如实：V2055A OriginOS 息屏 20s/60s 仍冻结、KBUS ColorOS 约 10s 冻结；需用户手动在系统设置允许后台高耗电/自启动；亮屏后可自动恢复。
- **主 App 全机 3.5.161/452**：2020ba9a UI 安装 3.5.161（lastUpdateTime `09:30:25`，media volume 0）并核对 `base.apk` SHA-256 `a9c63047668bd437cebf2d57bfd3b962b5e4cc61287992bf235ba459584c7f8f`；平板 A3FEUN4104H03842、V2055A、KBUS 均已核对 3.5.161/452 且 `base.apk` 哈希一致；`dist/app-update.json` 保持 3.5.161/452；d803a8e7 低电未碰。
- **接收端仓库/发布**：`cast-receiver` commit `6b127b1`（功能）+ `751b768`/`c4dd78d`（文档），tag `castreceiver-v1.0.28`（annotated tag 对象 `9368021` -> `c4dd78d`）已 push master 与 tag；Gitee Release `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.28` 已创建，2 附件 `AgentOS-CastReceiver-1.0.28.apk`（attach 4495055）与 `SHA256SUMS`（attach 4495056），匿名逐字节校验 `ALL_ATTACHMENTS_MATCH=True count=2`（`artifacts/castreceiver-1.0.28/release-verify.log`）。
- **遗留**：V2055A 息屏可达性仍受 OriginOS 冻结限制（1.0.28 已尽力申请锁/前台类型并诚实提示，需用户手动开后台高耗电/自启动后复测）；V2055A 测试中尝试解锁 PIN 891212 触发系统「请稍后再试」后未再强行重试，测试结束时保持媒体音量 0 并锁屏/可息屏；KBUS 后台长时冻结同样受 ColorOS 限制（亮屏自动恢复已验证）；d803a8e7 低电离线未操作；2020/平板当时仍为接收端 1.0.27（09:59 已补齐升级至 1.0.28，见下节）。

### 09:59 补记：2020ba9a / 平板接收端 1.0.28 覆盖、跨机验证与 V2055A 截图

- **覆盖安装与哈希/权限（2020ba9a、A3FEUN4104H03842）**：UI 模拟安装接收端 1.0.28（2020 lastUpdateTime `2027-01-01 09:44:13`，平板 `09:48:02`，平板经荣耀风险确认页勾选 + 密码 `250601` 安装成功）；两机 `pm path` 拉取 `base.apk` SHA-256 均为 `11df01542cabc93f12086abeddedd349d019a03c91c26db8617f7c7b1a15757c`（与发布包一致）；versionName 1.0.28/versionCode 29；权限清单 12 项仅新增 normal `WAKE_LOCK`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`，无危险权限、无 `.so`；主 App 保持 3.5.161/452（2020 `09:30:25`、平板 `09:00:21`，`base.apk` SHA-256 `a9c63047668bd437cebf2d57bfd3b962b5e4cc61287992bf235ba459584c7f8f`）。
- **启动/锁状态**：2020（Android 10）启动后 `PARTIAL_WAKE_LOCK 'AgentOSCastReceiver:ScreenOffKeepAlive' ACQ`、`WifiLock AgentOSCastReceiver:WifiHighPerf type=3`、`ReceiverService isForeground=true`、`/desc.xml` 200（0.033–0.044s）；平板（Android 14）同样 WakeLock ACQ、WifiLock `type=4`、`isForeground=true types=00000002`（mediaPlayback）、`/desc.xml` 200（0.106–0.148s）。截图 `artifacts/3.5.155-real/ui/2020_128_final_home_keepalive.png`、`PAD_128_final_home_keepalive.png` 显示「息屏保持连接：已开启 · CPU部分唤醒锁=持有 · 高性能Wi-Fi锁=持有 · HTTP看门狗：正常 · 连续失败=0 · SSDP看门狗：正常 · 连续失败=0」。
- **全量控制点 E2E（86 项）**：2020 与平板均用固定 target + 本机媒体 URL 跑完整控制点矩阵（含 G. 完整投屏周期），结果均 **86 PASS / 0 FAIL / 0 WARN**（`artifacts/1.0.28-receiver/2020_e2e86_full.log`、`PAD_e2e86_full.log`；报告 `2020-e2e86/`、`PAD-e2e86/`）。全程设备媒体音量保持 0/静音，测试后 UPnP Volume 归 0、Mute=1。
- **force-stop 与重启恢复**：2020 `am force-stop` 后无活动 WakeLock/WifiLock、HTTP 000（2.28s），重启 PID 20288 锁/ Wi‑Fi 锁/FGS 重新持有、HTTP 200 0.053s；平板 force-stop 后活动 `mLock` 消失（仅保留历史 ACQ/REL 记录，末条 REL 09:55:51.595）、无 WifiLock、HTTP 000，重启 PID 4216 锁/SD 类型 FGS/mediaPlayback 重新持有、HTTP 200 0.148s。日志 `2020_128_force_stop_restart.log`、`PAD_128_force_stop_restart.log`。
- **2020/平板息屏可达性（与 vivo OriginOS / ColorOS 对比）**：
  - 2020ba9a（Android 10）：息屏后 T+2s/10s/22s `mWakefulness=Asleep`，WakeLock 与 Wi‑Fi 锁保持、FGS true，内核 cgroup 无 freezer 项，`/desc.xml` 分别 200（0.043s/0.117s/0.055s）；T+22s WakeLock 显示 `ACQ=-1s394ms` 说明 health tick 重新收敛/申请；亮屏 +3s HTTP 200 0.040s。
  - 平板（Android 14，MagicOS）：息屏 T+2s/10s/22s `mWakefulness=Asleep`，`mLock ... ACQ`、WifiLock type=4、FGS mediaPlayback，`freezer:/`（未冻结），HTTP 200（0.053s/0.085s/0.131s）；亮屏 +3s HTTP 200 0.062s。
  - 日志 `2020_128_screenoff_on.log`、`PAD_128_screenoff_on.log`。结论：两机在本次息屏 22s 窗口内均未被系统冻结，1.0.28 的 CPU/Wi‑Fi 锁与 health tick 重收敛有效；vivo V2055A 的冻结为 OriginOS 特性，非此两机问题。
- **跨机验证 KBUS（发送）→ 2020（接收）**：通过 KBUS LanPortal `/api/cast/start` 推送 3 项视频队列 `casttest/v1..v3.mp4`（`mode=seq`，`nextRel=casttest/v2.mp4`），全程 KBUS 与 2020 媒体音量 0、接收端 UPnP Volume=0/Mute=1；结果 **26 PASS / 0 FAIL**（`KBUS_to_2020_128_cast_e2e.log`）：起播 `PLAYING`、`posMs=3000`/SOAP `RelTime=0:00:04`、队列 3 项、`nextPrefetched=true`、接收端 SOAP `PLAYING`；LanPortal 远程 pause→`PAUSED_PLAYBACK`/resume→`PLAYING`/seek 3000/volume 0/mute 切换两次（始终 volume=0，切回 muted=true）；中途 Stop→`active=false`、SOAP `STOPPED`，历史保存 `positionMs=4000`；`startMs=4000` 续播响应 `resumedFromMs=4000`、播放位置 ≥4000、SOAP `PLAYING`；最终 Stop→`STOPPED` 且 UPnP 0/静音。测试文件临时放在 KBUS 共享目录 `casttest/`，未改动其他共享文件。
- **V2055A（1.0.28/29，媒体音量 0）**：09:59 检查时设备处于亮屏已解锁态（未再尝试 PIN，未由本轮唤醒）；首页显示「后台弹出=已允许 · 电池优化=已忽略（后台高耗电已允许） · 通知=已允许」「息屏保持连接：已开启 · CPU部分唤醒锁=持有 · 高性能Wi-Fi锁=持有 · HTTP/SSDP 看门狗正常」，补截图 `artifacts/3.5.155-real/ui/V2055A_128_final_home_keepalive.png`、`V2055A_128_final_keepalive_card.png`；KBUS→V2055A 静音投屏 `v1.mp4`（UPnP Volume=0/Mute=1、Android volume=0，系统状态栏静音、OSD 音量条为空）截图 `V2055A_128_final_osd.png`，SOAP `PLAYING`→Stop 后 `STOPPED`，日志 `V2055A_128_final_osd_cast.log`；结束后保持音量 0/静音并息屏。未对放行权限后的息屏 20/60s 冻结重新做长时复测（按不打扰要求仅补截图/OSD）。
- **最终版本/设备状态**：2020ba9a 主 App 3.5.161/452、接收端 1.0.28/29、100% 充电、音量 0；平板 A3FEUN4104H03842 主 App 3.5.161/452、接收端 1.0.28/29、49% 充电中、音量 0；KBUS 主 App 3.5.161/452、接收端 1.0.28/29、100%、音量 0；V2055A 主 App 3.5.161/452、接收端 1.0.28/29、92% 充电中、音量 0/静音、息屏；d803a8e7 ADB 不在线，继续未碰。

### 10:22~10:45 收尾补记：d803 双端升级与全量回归、V2055A 放行后复测、长时息屏复核

- **本轮无代码改动、无新发版**：主 App 最新仍 `3.5.161/452`（`artifacts/3.5.161-main/AgentOS-3.5.161-debug.apk`，192,304,594 B，SHA-256 `a9c63047668bd437cebf2d57bfd3b962b5e4cc61287992bf235ba459584c7f8f`，Gitee Release `v3.5.161` 13 附件已校验，`dist/app-update.json` 仍 3.5.161/452）；接收端最新仍 `1.0.28/29`（`artifacts/castreceiver-1.0.28/AgentOS-CastReceiver-1.0.28.apk`，5,684,230 B，SHA-256 `11df01542cabc93f12086abeddedd349d019a03c91c26db8617f7c7b1a15757c`，Gitee Release `castreceiver-v1.0.28` 2 附件匿名逐字节校验通过）。未上传/未删除任何 Release 附件。
- **d803a8e7 升级与核对**：恢复上线后 UI 模拟安装（`artifacts/1.0.28-receiver/install_d803.ps1`，300s 超时、识别 vivo 确认页；标准 `install-apk.ps1` 的 25s stall 对 192MB 主 App 过短曾提前报失败）成功：主 App `lastUpdateTime=2027-01-01 10:24:44`、versionName/Code `3.5.161/452`、`base.apk` SHA-256 与发布包一致（`d803_installed_main.apk`）；接收端 `lastUpdateTime=10:25:03`、versionName/Code `1.0.28/29`、`base.apk` SHA-256 与发布包一致（`d803_installed_receiver.apk`）；接收端权限 12 项，仅新增 normal `WAKE_LOCK`/`FOREGROUND_SERVICE_MEDIA_PLAYBACK`，无危险权限、无 `.so`。安装后启动：PID 12400、WakeLock ACQ、WiFiLock type=3、FGS true、`/desc.xml` HTTP 200。
- **d803 接收端回归**：全量控制点 E2E **86 PASS/0 FAIL/0 WARN**（`d803_e2e86_full.log`、`d803-e2e86/`）；字幕 **16/16**（`d803_subtitle16.log`、`d803-sub/`）；轨道面板探针留存 `d803_panel.log`、`d803-panel/`（6 步截图+JSON）；播放中 `uiautomator dump` 失败读旧主 App XML，`panel-evidence.json` 行内容不作为依据；重跑截图 `panel-03-focus-down.png` 与 `diag-03-down.png` 明确焦点下移到「字幕：关闭」，焦点移动 PASS；跨源 A/B/C 截图二次运行 B 源一度显示音频卡片，跨源偏好判定 **PARTIAL 待后续复核**（1.0.28 未改播放/轨道代码，86 项与字幕 16 项全过）。
- **d803 主 App 3.5.161 UI 截图**：`artifacts/3.5.155-real/ui/D803_161_home_light.png`、`home_dark.png`、`store_light.png`、`store_dark.png`、`detail_top_light.png`、`cred_light.png`、`cred_dark.png`、`me_dark.png`、`more_sheet_dark.png`、`toast_copy_account.png`、`toast_copy_password.png`、`artifacts/1.0.28-receiver/d803_final_home_light.png`；凭据卡展示账号行「复制账号」、密码行「复制密码/显示」独立按钮 +「复制全部」+ 中文提示「含账号和密码，登录时请分开复制粘贴」。截图后恢复浅色首页，媒体音量 0。
- **V2055A 权限放行后真实息屏复测（1.0.28/29，音量 0，不试 PIN）**：10:22:56 已亮屏解锁，`deviceidle whitelist` 含 `user,com.agentos.castreceiver,10362`/`user,com.agentos.vmprobe,10359`，`SYSTEM_ALERT_WINDOW=allow`，`RUN_IN_BACKGROUND/RUN_ANY_IN_BACKGROUND=allow`；息屏前 PID 11612、WakeLock `ScreenOffKeepAlive` ACQ、WiFiLock type=4、FGS `types=00000002`、`freezer:/`。10:23:01 息屏后 T+2s HTTP/SOAP 200；T+20s/T+60s HTTP `desc.xml`/SOAP 全超时，cgroup `4:freezer:/frozen`、`mIsFrozen`、`State D`、WakeLock 被释放；唤醒 +3s 解冻、WakeLock 重 ACQ、HTTP/SOAP 200。结论：OriginOS 系统冻结，权限全放行仍不可解除，不虚报；设置路径：设置→电池→后台高耗电/忽略电池优化、设置→应用与权限→权限管理→自启动/悬浮窗/后台弹出界面、最近任务卡片锁定。日志 `V2055A_128_after_perms_screenoff_20_60s.log`、`V2055A_real_console.log`。
- **长时息屏复核（60/120s）**：2020ba9a 两次 T0–30s Asleep + HTTP/SOAP 200，T+45/60s 变 Awake（无 freezer，HTTP/SOAP 一直 200），未取得连续 120s Asleep → **PARTIAL**；KBUS T0 200，T+15~120s `/frozen` 超时、WakeLock 空、WifiLock/FGS 保持，唤醒 +3s 恢复 200 → **FAIL（系统冻结）**；平板长测 `freezer:/Group_2598270797`、WakeLock Force Released、T0–120s HTTP/SOAP 全超时、唤醒 +3s 仍冻结 → **FAIL（系统冻结）**，09:56 的 22s 窗口 PASS 保留。日志 `2020_128_long_screenoff_120s.log`、`KBUS_128_long_screenoff_120s.log`、`PAD_128_long_screenoff_120s.log`。
- **旧证据复核引用**：3.5.139/140 迷你条与切页保活引用 `tools/night-regression-3.5.159.md`、`artifacts/3.5.155-real/ui/V2020_159_pure_chain_ep4_minibar.png`；3.5.142 回本地续播引用 `artifacts/3.5.161-main/kbus-local-resume-browser.log`；KBUS LanPortal 32/32/凭据分开复制/OSD 引用 `artifacts/3.5.155-real/ui/KBUS_161_*.png`、`kbus-audio-queue-e2e.log`。3.5.140 断线重连真机 UI 未补，仅历史 harness 56/56，列为遗留。
- **最终设备状态（10:45 实测）**：2020ba9a 3.5.161/452 + 1.0.28/29、100% 充电、Awake、音量 0；KBUS 3.5.161/452 + 1.0.28/29、100%、Asleep、音量 0；d803a8e7 3.5.161/452 + 1.0.28/29、95% 充电、Awake、浅色首页、音量 0；V2055A `192.168.0.141:5555` 3.5.161/452 + 1.0.28/29、83% 充电、Awake、音量 0/静音；平板 `192.168.0.142:5555` 3.5.161/452 + 1.0.28/29、64% 充电、Asleep、音量 0。所有主 App 哈希 `a9c63047…c84c7f8f`、接收端哈希 `11df0154…15757c`。
- **收尾**：停止主机测试服务 18081（PID 21980）/18765（PID 25248、24372），端口已关闭；文档更新 README P279、`tools/night-regression-3.5.161.md`、`tools/release-3.5.161.md`、`tools/roadmap-remaining.md`（行 132 过期待办已改为完成/引用、行 133/134 补记）。



## 11:50 补记：接收端 1.0.29/30 P1/P2 修复发版 + 3.5.140 重连真机闭环 + 2020 120s PASS

- **接收端 1.0.29（versionCode 30）发布**：修复 `TrackType` 与 Media3 常量错位（AUDIO=1/VIDEO=2/TEXT=3）、字幕关闭仍挂载 sidecar 可恢复、关闭行 `●` 标记；新增 `TrackTypeContractTest`；`:domain:test` **211 tests 全绿**；clean 离线 `:app:assembleRelease` BUILD SUCCESSFUL（1m 58s）。包 `artifacts/castreceiver-1.0.29/AgentOS-CastReceiver-1.0.29.apk`，5,684,376 B，SHA-256 `2bce2f5c47bf39fe6f1bef863471ad3c96acf582fbf3e878751a597b0f83c1af`，MD5 `0437e379c6c6d48a2ea6b0452a9469ae`；权限 12 项同 1.0.28（无危险权限/无 `.so`）。Gitee Release `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.29`（2 附件匿名校验 200/SHA-256 一致）；cast-receiver commit `aaa44ac`、tag `castreceiver-v1.0.29` 已 push。
- **d803a8e7 1.0.29 真机**：UI 模拟安装 versionName/Code 1.0.29/30，base.apk SHA-256 与发布包一致；pm clear 后 A/B/C 三源跨源字幕关闭/继承/恢复全 PASS（静音/音量 0）：关闭字幕不再丢视频、B 源继承 off 且面板保留 `zh` 可重选恢复、C 源继承 on；证据 `artifacts/1.0.28-receiver/d803-panel/stable-*.png`、`artifacts/castreceiver-1.0.29/`（含修复前缺陷对照）。
- **3.5.140 重连 UI 真机**：KBUS 发送→d803 接收：recover 轮 PASS（迷你条中文重连文案、进度 00:08/预载保持、历史无失败、恢复 PLAYING）；timeout 轮 PASS（lastEnd interrupted、历史 reason `投屏连接中断，已停止` / `resultLabel=已中断`、resumeMs 8000、failed delta 0）。发现 P3：通知正文重连期间仍显示旧「已连接…」文案（迷你条正确，主 App 未改、列为遗留）。证据 `artifacts/3.5.140-recheck/`、`artifacts/1.0.28-receiver/reconnect_ui_test.py`。
- **播放态息屏与 2020 120s**：V2055A 播放态 T+20s 可达、T+60s `/frozen` 超时；平板 T+20/60s Group 冻结；KBUS 播放态 60s 未冻结（空闲 T+15s 即冻结），区分空闲/播放态；2020ba9a 无干扰 120s 全程 Asleep、HTTP/SOAP 200 PASS（旧 Awake 未复现，备份 `.prev.log`）。日志 `artifacts/1.0.28-receiver/*_128_playback_screenoff.log`、`2020_128_long_screenoff_120s.log`。
- **最终状态**：2020/KBUS/平板/V2055A 接收端仍 1.0.28/29，d803 为 1.0.29/30；主 App 全部 3.5.161/452（SHA-256 `a9c63047…c84c7f8f`）；音量均 0/静音；主机 18081/18765 已停。剩余：他机升级 1.0.29、3.5.140 通知 P3 文案、OEM 息屏冻结说明。


## 2027-01-01 12:25 后续收口：3.5.162/453 已发布并修复 3.5.140 通知 P3
- 新增 `tools/release-3.5.162.md`、`tools/night-regression-3.5.162.md`；主 App 全设备升 3.5.162/453、接收端全设备升 1.0.29/30；KBUS→d803 通知正文真机确认 PASS（重连中文 + 已重新连接）；详情见 3.5.162 文档与 `artifacts/3.5.162-main/`。
