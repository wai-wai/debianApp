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

