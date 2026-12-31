# 3.5.159 夜间回归记录（2026-12-31 晚 – 2027-01-01 凌晨）

## 本轮已完成
- **2020ba9a 深浅色 UI 截图补充**：设置页「外观主题」（`ui_theme`，跟随系统/浅色/深色）实测切换正常；深色：`artifacts/3.5.155-real/ui/V2020_158_dark_home.png`、`V2020_158_dark_me.png`、`V2020_158_dark_store.png`、`V2020_158_dark_more_sheet.png`、`V2020_158_dark_service_detail.png`、`V2020_158_dark_settings.png`、`V2020_158_dark_cast_panel.png`；浅色：`V2020_158_light_home.png`、`V2020_158_me_light.png`、`V2020_158_light_store.png`、`V2020_158_light_more_sheet.png`、`V2020_158_light_service_detail.png`；测后已切回浅色，音量保持 0。
- **2020ba9a 真机 maccms 离页后纯 HTTP 连续后台自动连播（主 App 3.5.159/450，本轮最大未实证项已通过）**：
  - 测试拓扑：2020ba9a 发送端 → KBUS（`AgentOS-V1986A`，`192.168.0.4:49152`，接收端 1.0.27/28）接收端；双端媒体音量 0/静音；剧集《驯养守则》EP2 `nid/2.html` → EP3 `nid/3.html` → EP4 `nid/4.html`；投屏后点 X 退出 SiteView 并 `dumpsys activity` 确认 SiteView 已销毁、MainActivity resumed（主界面迷你条显示投屏状态）。
  - EP2→EP3：Seek 到 `00:26:16` 触发自然播完，T+012 接收端 URI 从 `/c/4d9d7af27e66a2d7/...`（DUR 0:26:25）切为 `/c/ef28c421fdb98211/...`（PLAYING，DUR 0:25:20=EP3）；日志 `artifacts/3.5.158-real/auto-next-pure-http-ep2-ep3.log`。EP3 迷你条「正在投屏 · AgentOS-V1986A · 驯养守则 第3集」「后台自动连播中 · 下一集 第4集/驯养守则」，截图 `V2020_159_pure_chain_ep3_minibar.png`；active session `title=驯养守则 第3集`、`pageUrl nid/3.html`、`histId mm-mybrryy46-2`、`state=PLAYING`。
  - EP3→EP4：Seek 到 `00:25:10`，T+014 STOPPED→T+016 PLAYING 新 URI `/c/b76f94c4083c95a3/...`（DUR 0:24:12=EP4）；日志 `artifacts/3.5.158-real/auto-next-watch-ep3-ep4.log`。EP4 迷你条「正在投屏 · AgentOS-V1986A · 驯养守则 第4集」「后台自动连播中 · 下一集 第5集/驯养守则」，截图 `V2020_159_pure_chain_ep4_minibar.png`；session `pageUrl nid/4.html`、`histId mm-mybrzo24-3`、`title 驯养守则 第4集`。
  - 点迷你条「停止」(936,407)：接收端停止、后台连播链取消；历史 XML（`artifacts/3.5.159-main/cast_history_after_stop.xml`，解析脚本 `parse_hist.py`）三条独立新记录：`mm-mybrzo24-3` EP4 `stopped`「已停止投屏，回到本地播放」pos 50000/dur 1452000；`mm-mybryy46-2` EP3 `completed`「上一集已播完，后台续投下一集」1520000/1520000；`mm-mybrya71-1` EP2 `completed` 1585000/1585000，页面分别为 nid/4、nid/3、nid/2。历史中另有旧失败测试残留条目（如 `mm-mybrrl6n-2`），非本轮代码产生。
  - 通知/LanPortal：2020 上 App 通知被用户关闭（`dumpsys notification` importance=NONE、`moreNotificationsEnabled=false`），未改用户设置，通知栏截图 `V2020_158e2e_notification_ep4.png` 无投屏通知；LanPortal 前端（`LanPortal.java:6163`）读取同一 `snapshot.chainMessage`，未单独截页面。
- **本轮发现并修复的 P1/P2（均进入 3.5.159/450，代码提交 `fae8ac0`）**：
  1. 迷你条字号巨大、按钮裁切（P1 UI）：`CastMiniBar` 把 `sp(13)` 像素值传给 `setTextSize(float)` 导致二次乘 scaledDensity；改用 `TypedValue.COMPLEX_UNIT_SP`（13/12/11 sp）。修复后截图 `V2020_159_minibar_fixed.png`，旧 bug 对照 `V2020_158e2e_main_minibar2.png`。
  2. 连续自动连播历史单条覆盖/错记：`continueBackgroundMedia` 只写 completed 未轮换 `histId/histPageUrl/histStartAt`；改为每集写上一集 completed 后轮换（含 `histTitle/histKind/lastProgressSave*`）。
  3. 页已销毁仍走页面自动连播分支（12s 后「获取下一集超时」）：`CastService.Listener` 增加 `default handlesAutoNext()`，SiteView override true，`handleNaturalEnd` 改 `!hasPageAutoNextListener()`，`requestAutoNext` 只发给 `handlesAutoNext()` 的监听。
  4. 本机自签 HTTPS 抓下一页失败（「解析下一集失败（网络异常）」）：`fetchNextPage` 仅对 `127.0.0.1/localhost/::1` 使用 Trust-all + HostnameVerifier，外站保持默认校验。
  5. maccms `player_aaaa` JSON 转义未解码（`https:\/\/`、`\u9a6f...`）导致坏源地址 origin 404 和标题乱码：`CastNextResolver.firstQuoted` 返回前 `unescapeJson()` 解码 `\/`、`\"`、`\\`、`\uXXXX`。
- **clean 构建与产物**：`gradlew.bat --no-daemon -I artifacts/_build35159.gradle clean assembleDebug` BUILD SUCCESSFUL；`artifacts/3.5.159-main/AgentOS-3.5.159-debug.apk` 192,304,594 B，SHA-256 `8a8165b2b5a25603abee760ecff673fd78eb1a66d2a006084f81aaa6a0ec6ecf`，MD5 `0ca5679ba6d0029badb680e133fb48d0`，aapt versionCode 450 / versionName 3.5.159；分卷 `artifacts/apk-parts-3.5.159/`（manifest + part0..11，16MiB/卷，`artifacts/_split_35159.py` 本地重组校验 True）。
- **2020 安装 3.5.159**：`adb -s 2020ba9a install -r`，确认页点 (540,2207)「继续安装」，`Success`，lastUpdateTime 2027-01-01 00:23:50；版本 3.5.159。
- **主机 harness 动态版本修复与复跑**：`artifacts/3.5.156-integration/hostmatch/` 的 CastQueueHarness/CastSeekHarness/SenderRecoveryHarness/SessionRecoveryHarness/UiDesignHarness 改为从 `app/build.gradle.kts` 读取 versionCode/versionName 动态断言；日志 `artifacts/3.5.159-integration/hostmatch/`：CastQueueHarness 95/95、CastSeekHarness 106/0、SenderRecoveryHarness 117/0、SessionRecoveryHarness 107/0、UiDesignHarness 66/0、BackgroundNextHarness 全 PASS、BackgroundNextChainHarness 116/0、AudioResumeHarness 75/0、CastVolumeHarness 114/0。
- **Gitee Release**：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.159`；已清 v3.5.158 旧 13 附件（剩余 0），上传 manifest + part0..11 共 13 个附件并绑定到发布描述。13 个附件 ID：`4492096,4492097,4492098,4492101,4492103,4492106,4492109,4492111,4492114,4492115,4492119,4492127,4492130`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=8a8165b2...ec6ecf`（日志 `artifacts/3.5.159-main/release-verify.log`）。
- **文档**：新增 `tools/release-3.5.159.md`、`tools/night-regression-3.5.159.md`，更新 `dist/app-update.json`（3.5.159/450）、README P275、`tools/roadmap-remaining.md` 第 131 行。

## 本轮未完成 / 下轮待办
- **平板**（HONOR HEY2-W09，`192.168.0.142:5555`，87–90% 充电中）：仍为 3.5.158；待升级 3.5.159 并验证安装队列杀进程恢复/重试/重放（用安全注入或新轻量模板，不破坏已装 maccms）、商店稳定无闪烁、宽屏浅/深色补充截图（服务详情/菜单 Sheet/迷你条/守卫面板）到 `artifacts/3.5.155-real/ui/`。
- **KBUSQGGE998HH6R4（V1986A）**：主 App 仍为 3.5.158（接收端 1.0.27/28 已跑 86 项 E2E + 字幕 16/16 + API 20 项）；待升级 3.5.159，主 App 侧音频续播/队列编辑实机项未补。
- **V2055A（`192.168.0.141:5555`）**：100% 电量但已息屏/NotificationShade、无 PDF 前台焦点但未解锁，仍为 3.5.145，未升级不打断。
- **d803a8e7**：21% 电量（充电中、Asleep，按用户要求暂停唤醒），本轮开始后 adb 已掉线，未操作；待电量 ≥50% 再继续。
- 2020 `pm path` + `sha256sum` 已复核 base.apk SHA-256 与发布包一致；2020 通知栏投屏文案因用户关闭通知未截图；LanPortal 页面未单独截图。
