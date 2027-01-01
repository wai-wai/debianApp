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
- **遗留**：V2055A 息屏可达性仍受 OriginOS 冻结限制（1.0.28 已尽力申请锁/前台类型并诚实提示，需用户手动开后台高耗电/自启动后复测）；V2055A 测试中尝试解锁 PIN 891212 触发系统「请稍后再试」后未再强行重试，测试结束时保持媒体音量 0 并锁屏/可息屏；KBUS 后台长时冻结同样受 ColorOS 限制（亮屏自动恢复已验证）；d803a8e7 低电离线未操作；2020/平板仍为接收端 1.0.27（本轮按要求只升 V2055A/KBUS 接收端）。

