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

