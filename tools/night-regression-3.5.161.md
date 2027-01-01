# 3.5.161 夜间回归记录（2027-01-01 早晨）

## 本轮新增 P1 修复：LanPortal 页面脚本初始化中断（3.5.161/452）
- 发现：KBUS 3.5.160 用真实浏览器（主机 Edge headless + CDP 经代理访问 KBUS LanPortal）打开 `audtest/a1.wav` 音频预览页，页面加载抛 `ReferenceError: s is not defined`，`投屏` 点击无响应。根因 `LanPortal.java` 中 `renderQueue(s);` 在 `screenState(s)` 闭合 `}` 之外顶层执行，中断后续事件绑定。
- 修复：移入 `screenState(s)` 内部、删除顶层调用；版本 3.5.161/452（仅主 App，接收端不改）。
- 验证：KBUS UI 模拟安装 3.5.161（lastUpdateTime 2027-01-01 07:49:55，base.apk SHA-256 `a9c6304…c7f8f`）；真实浏览器页面无异常，发现 V2055A 接收端，本地 7.775s 起投（`resumedFromMs=7775`、`muted=true`、`volume=0`，页面「已从 00:07 接着听」），停止后本地音频从 15.37s 继续播放并提示「已停止投屏，本地预览已恢复」。证据 `artifacts/3.5.161-main/kbus-local-resume-browser.log`。
- 主机/接口：KBUS LanPortal API 32/32 PASS（`startMs=8000`、预载、队列上移/下移/移除/立即播放/置为下一项/预载覆盖/清空、历史「上次听到 · 接着听」与按 `resumeMs` 续播），`artifacts/3.5.161-main/kbus-audio-queue-e2e.log`。
- 构建发版：clean 452/3.5.161 `192,304,594 B` SHA-256 `a9c63047…c84c7f8f`；Gitee Release v3.5.161 13 附件逐卷校验通过，旧 v3.5.160 附件清理；README/roadmap/app-update/release/night 已回填。详见 `tools/release-3.5.161.md`。

## 平板（3.5.160/451，横屏，媒体音量 0）
- 安装队列杀进程/重启恢复与重试 PASS：备份并注入排队轻量模板 `gotify`，启动后运行到 3%；`am force-stop` 杀进程后重启 App，任务被恢复为 `failed/interrupted`，商店卡片「已中断 · 可重试」；点重试重新安装并 `done`。队列 5 条（原 filebrowser/dufs/phpsysinfo/maccms + 新增 gotify）均保留，maccms 未被破坏，商店稳定。截图 `PAD_160_queue_interrupted_retry.png`、`PAD_160_queue_retrying.png`、`PAD_160_queue_after_retry.png`；XML `artifacts/3.5.161-main/pad_tpltasks_after_retry.xml`。
- 宽屏浅/深色补图：`PAD_160_home_land.png`、`PAD_160_openlist_detail_light.png`（服务详情凭据分开复制按钮）、`PAD_160_more_sheet_light.png`、`PAD_160_settings_light.png`、`PAD_160_settings_dark.png`、`PAD_160_home_dark.png`、`PAD_160_more_sheet_dark.png`、`PAD_160_cast_panel_dark.png`、`PAD_160_me_dark.png`、`PAD_160_func_dark.png`。

## KBUS（3.5.160 → 3.5.161，接收端 1.0.27 无改动）
- 已升级 3.5.161/452 并核对哈希；媒体音量 0。LanPortal 音频网页端投屏到 V2055A 接收端成功；本机接收端进程在之前长时间运行后 HTTP 无响应（`State: D`），force-stop 重启短暂恢复后切回主 App 再次无响应，作为观察项记录（主 App 投屏面板/队列/续播验证改用 V2055A 作为接收端；接收端 1.0.27 86 项/字幕/API 历史证据在 3.5.158 轮通过）。
- 凭据分开复制（LanPortal 弹窗）与投屏迷你条截图：`KBUS_161_lanportal_dialog_cred.png`、`KBUS_161_toast_copy_account.png`、`KBUS_161_toast_copy_password.png`、`KBUS_161_casting_overview.png`。

## V2055A（3.5.160/451，接收端 1.0.27，音量 0）
- 作为 KBUS 音频接收端：`PLAYING` 音频 `a1.wav`，`muted=true/volume=0`，OSD 截图 `V2055A_161_receiver_osd_audio.png`。
- 后台/休眠冻结：HOME 后台 3s/13s `desc.xml` 仍 200；息屏后 `mWakefulness=Asleep`，5s/20s `desc.xml` 000（`ReceiverService isForeground=true`）。按用户要求不强行唤醒，列为遗留；引导卡本轮未复测。
- 2020ba9a 保持 3.5.160（凭据分开复制登录已通过），平板/V2055A/2020 未升级 3.5.161；d803a8e7 低电离线未碰。

## 遗留未完成项
- 2020ba9a、平板、V2055A 升级 3.5.161/452 并复验 LanPortal 页面投屏；2020ba9a 连续自动连播已在 3.5.159 轮通过，3.5.161 无相关改动。
- V2055A 息屏/锁屏后接收端网络不可达需评估 WakeLock/WifiLock/电池白名单；V2055A 引导卡（后台高耗电/忽略电池优化/后台弹出界面）待补。
- KBUS 本机接收端后台长时间运行后 HTTP 无响应（D 状态）待确认是否与旧会话/网络回调有关；86 项 E2E 最新日志沿用 `artifacts/3.5.158-real/receiver-kbus/`。
- 平板当前未升级 3.5.161；d803a8e7 低电离线未操作。

---

## 后续补记（2027-01-01 09:xx）：接收端 1.0.28/29 与 3.5.161 全机收尾

- **接收端 1.0.28/29 发版与真机验收**：clean 离线构建成功，`:domain:test` 210/0/0；APK `5,684,230 B` SHA-256 `11df0154…15757c`，仅新增 normal `WAKE_LOCK`/`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、无危险权限、无 `.so`；Gitee Release `castreceiver-v1.0.28` 2 附件匿名逐字节校验通过。KBUS 与 V2055A UI 模拟安装并核对 `base.apk` 哈希（V2055A 09:19:47、KBUS 09:18:06）。
- **V2055A（3.5.161/452，接收端 1.0.28，媒体音量 0/SetMute 1）**：启动后 `WakeLock ACQ`、`WifiLock type=4`、mediaPlayback FGS、`/desc.xml` 200；息屏 T+1s/5s 200，**T+20s/60s cgroup `/frozen`、`mIsFrozen`、HTTP 000**（OriginOS 冻结限制无法由应用绕过）；唤醒 +3s cgroup `/`、WakeLock 重新 ACQ、HTTP 200 0.043s；锁屏亮屏态 SOAP `SetMute`/`SetVolume 0`/`GetVolume`/`GetTransportInfo` 200（`CurrentVolume=0`、`NO_MEDIA_PRESENT`）。测试中尝试锁屏 PIN 891212 多次触发系统「请稍后再试」，随后不再重试；最终媒体音量 0，保持静音/可息屏。证据 `artifacts/1.0.28-receiver/V2055A_128_final_screenoff_http.log`、`V2055A_128_final_locked_soap.log`。
- **KBUS（3.5.161/452，接收端 1.0.28，媒体音量 0）**：启动及 force-stop 重启后 cgroup `/`、WakeLock ACQ、Wi‑Fi 锁重持有、HTTP 200（0.040s/0.056s）；息屏 T+2s HTTP 200 0.034s，T+10/22s `/frozen`/000；唤醒 +3s（锁屏态）WakeLock 重新 ACQ（09:19:23.165）、cgroup `/`、HTTP 200 0.046s；最终包 100 次 HTTP/SOAP `100/100 max 0.080s`。截图 `KBUS_128_final_home_keepalive.png` 显示息屏保持连接已开启/双锁持有/HTTP 看门狗正常/SSDP 看门狗正常。证据 `artifacts/1.0.28-receiver/KBUS_128_final_screenoff_on.log`、`KBUS_128_final_soap100.log`、`KBUS_128_final_force_stop_restart.log`。
- **根因/清理复核**：旧版 D 状态实证为系统 freezer（`4:freezer:/frozen`、线程 State D/wchan=0、`isForeground=true`、standby bucket=5），非磁盘 IO/主线程 fsync/锁/连接泄漏；1.0.28 完成 `DiagLog` ThreadLocal/后台 mkdirs/异步导出、`SessionSnapshotStore.save()` 编码写盘移出主线程、HTTP/SSDP 看门狗。
- **主 App 全机 3.5.161/452**：2020ba9a UI 安装 3.5.161（lastUpdateTime `09:30:25`，media volume 0，base.apk SHA-256 `a9c63047…c84c7f8f` 与发布包一致）；平板 A3FEUN4104H03842、V2055A、KBUS 均核对 3.5.161/452 且 base.apk 哈希一致；`dist/app-update.json` 保持 3.5.161/452；d803a8e7 低电离线未碰。接收端仓库 commit `6b127b1`/`751b768`/`c4dd78d`、tag `castreceiver-v1.0.28` 已 push；接收端 Release 2 附件匿名校验通过。
- **剩余遗留**：V2055A 息屏 20s/60s 仍被 OriginOS freezer 冻结（需用户在系统设置允许后台高耗电/自启动后复测）；KBUS 息屏约 10s 同样被 ColorOS 冻结（亮屏自动恢复已验证，长时后台策略仍受 OEM 限制）；V2055A 锁屏 PIN 解锁因多次尝试触发系统冷却，未继续尝试；2020/平板接收端仍为 1.0.27（本轮未要求）；d803 低电离线未操作。

### 09:59 补记：2020ba9a / 平板接收端 1.0.28 全量 E2E、息屏不冻结、KBUS→2020 跨机与 V2055A 截图

- **2020ba9a / 平板升级接收端 1.0.28/29**：2020 UI 安装 `09:44:13`，平板 UI 安装（荣耀风险确认勾选 + 密码 `250601`）`09:48:02`；两机 `base.apk` SHA-256 均 `11df0154…15757c`，versionName 1.0.28/versionCode 29；权限清单 12 项仅新增 normal `WAKE_LOCK`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`，无危险权限、无 `.so`；主 App 均保持 3.5.161/452（`a9c6304…c7f8f`，2020 `09:30:25`、平板 `09:00:21`）。
- **启动状态与 E2E**：2020 启动后 WakeLock ACQ、WifiLock type=3、FGS true、HTTP 200 0.033–0.044s（Android 10 旧平台 dumpsys 不打印 FGS types，manifest 已声明 mediaPlayback）；平板 WakeLock ACQ、WifiLock type=4、FGS `types=00000002`、HTTP 200 0.106–0.148s。两机完整控制点 E2E（含完整投屏周期）均 **86 PASS / 0 FAIL / 0 WARN**（`artifacts/1.0.28-receiver/2020_e2e86_full.log`、`PAD_e2e86_full.log`、`2020-e2e86/`、`PAD-e2e86/`）。截图 `artifacts/3.5.155-real/ui/2020_128_final_home_keepalive.png`、`PAD_128_final_home_keepalive.png`。
- **force-stop / 重启恢复**：2020 停止后无活动锁、无 WifiLock、HTTP 000（2.28s），重启 PID 20288 后 WakeLock/WifiLock/FGS 与 HTTP 200（0.053s）恢复；平板停止后活动 `mLock` 消失、无 WifiLock、HTTP 000，重启 PID 4216 后锁/WifiLock/mediaPlayback FGS 与 HTTP 200（0.148s）恢复。日志 `2020_128_force_stop_restart.log`、`PAD_128_force_stop_restart.log`。
- **息屏启动器可达性/冻结检查**：2020 息屏 T+2/10/22s 均 `mWakefulness=Asleep`、锁与 Wi‑Fi 锁保持、无 freezer cgroup、HTTP 200（0.043/0.117/0.055s），T+22s 锁显示 `ACQ=-1s394ms`（health tick 重收敛），唤醒 +3s HTTP 200 0.040s；平板息屏 T+2/10/22s `freezer:/` 未冻结、锁与 Wi‑Fi 锁/FGS 保持、HTTP 200（0.053/0.085/0.131s），唤醒 +3s HTTP 200 0.062s。日志 `2020_128_screenoff_on.log`、`PAD_128_screenoff_on.log`。
- **KBUS→2020 跨机投屏**：26 PASS / 0 FAIL（`KBUS_to_2020_128_cast_e2e.log`）；3 项队列 + next 预载 `nextPrefetched=true`；起播 `PLAYING` / `posMs=3000` / SOAP `RelTime=0:00:04`；远程 pause→`PAUSED_PLAYBACK`、resume、seek 3000、volume 0、mute 切换两次仍 volume 0；Stop→inactive/`STOPPED` 历史 `positionMs=4000`；`startMs=4000` 续播 `resumedFromMs=4000` 且位置 ≥4000；最终 Stop `STOPPED`，全程 KBUS/2020 媒体音量 0、接收端 UPnP Volume 0/Mute 1。
- **V2055A（接收端 1.0.28，音量 0）**：09:59 已处于解锁可用状态且后台弹出/高耗电/通知/电池优化均已允许，补 `V2055A_128_final_home_keepalive.png`、`V2055A_128_final_keepalive_card.png`（显示息屏保持连接已开启、双锁持有、两个看门狗正常）与 `V2055A_128_final_osd.png`（KBUS→V2055A 静音投屏 `v1.mp4`，OSD 显示发送端 192.168.0.4、已静音、音量条空、停止投屏；PLAYING→STOPPED，UPnP Volume 0/Mute 1，Android volume 0）；结束后息屏保持音量 0。日志 `V2055A_128_final_osd_cast.log`。未再重测放行权限后的息屏 20/60s 长时冻结，留作后续可选复测。
- **最终版本/电量/音量**：2020ba9a 主 App 3.5.161/452 + 接收端 1.0.28/29，100% 充电，音量 0；平板 A3FEUN4104H03842 主 App 3.5.161/452 + 接收端 1.0.28/29，49% 充电中，音量 0；KBUS 主 App 3.5.161/452 + 接收端 1.0.28/29，100%，音量 0；V2055A 主 App 3.5.161/452 + 接收端 1.0.28/29，92% 充电中，音量 0/静音，息屏；d803a8e7 离线，未碰未升级。

