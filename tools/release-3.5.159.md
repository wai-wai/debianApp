# v3.5.159（versionCode 450）主 App 热修复：离页纯 HTTP 后台连播、连续连播历史轮换与迷你条字号

# AgentOS 3.5.159 / 450 热修复说明

## 真机实测修复（2020ba9a → KBUS 接收端 1.0.27/28）

1. **离开播放页（WebView 已销毁）后纯 HTTP 后台自动连播失效（P1）**
   - 根因一：`CastService.handleNaturalEnd()` 用 `listeners.isEmpty()` 判断页面是否还在，主界面迷你条也注册了监听器（被动状态监听），导致 WebView 已销毁仍走页面 JS 分支，报「获取下一集超时，已停止投屏并回到本地播放」。
   - 根因二：`CastService.fetchNextPage()` 用默认 `HttpURLConnection` 抓本机 `https://127.0.0.1:8444` 页面，自签证书握手失败，报「解析下一集失败（网络异常）」。
   - 根因三：maccms v10 `player_aaaa` 是 JSON，`url` / `link_next` / `vod_name` 含 `\/` 与 Unicode 转义；`CastNextResolver` 未解码，导致源地址带反斜杠，拉流 `origin HTTP 404`、标题显示乱码。
   - 修复：监听器新增 `handlesAutoNext()` 能力声明（仅 SiteView 页面监听器为 true）；后台纯 HTTP 抓本机回环 HTTPS 时放行自签证书（外部站点保持默认校验）；新增 `CastNextResolver.unescapeJson()` 解码 `\/`、`\"`、`\\`、Unicode 转义。

2. **后台连续自动连播时每集历史记录互相覆盖、收尾错记成最初一集（P2）**
   - 修复：`CastService.continueBackgroundMedia()` 在上一集写入 `completed` 后轮换 `histId / histPageUrl / histStartAt / histTitle`；真机得到 EP2 completed（nid2）、EP3 completed（nid3）、EP4 stopped（nid4）三条独立记录。

3. **投放中主界面迷你条文字被双重放大、按钮裁切（P1 UI）**
   - 根因：`CastMiniBar` 把像素值传给 `setTextSize(float)`（方法按 sp 再乘 density），字号约放大 3 倍。
   - 修复：统一改为 `setTextSize(TypedValue.COMPLEX_UNIT_SP, 13/12/11)`，迷你条恢复紧凑布局，并正确显示「后台自动连播中 · 下一集 第4集/驯养守则」。

## 真机验收（2020ba9a，音量 0 / 静音；KBUS 接收端 1.0.27）
- 离开播放页：从 maccms 第2集投屏到 KBUS，关闭 SiteView 回到主界面（确认 SiteView 已销毁、无 WebView 页面），主界面迷你条保持投屏。
- 纯 HTTP 链：EP2 播完 → EP3（新代理会话，时长 0:25:20）→ EP3 播完 → EP4（新代理会话，时长 0:24:12）；全程无 WebView 页面、无页面 JS 参与。
- 迷你条：EP3 显示「正在投屏 · AgentOS-V1986A · 驯养守则 第3集」「后台自动连播中 · 下一集 第4集/驯养守则」；EP4 显示「第4集 / 下一集 第5集」。
- 历史：EP2 completed（position=duration=1585000ms）、EP3 completed（1520000/1520000）、EP4 stopped（点「停止」后，reason=已停止投屏，回到本地播放）；三个独立 id/页面。证据：`artifacts/3.5.159-main/cast_history_after_stop.xml`、`cast_history_after_ep4.xml`、`artifacts/3.5.158-real/auto-next-pure-http-ep2-ep3.log`、`auto-next-watch-ep3-ep4.log`、`artifacts/3.5.155-real/ui/V2020_159_pure_chain_ep3_minibar.png`、`V2020_159_pure_chain_ep4_minibar.png`、`V2020_159_minibar_fixed.png`。
- 停止：点迷你条「停止」后接收端停止、后台链取消、历史以 stopped 落一条。

## 构建与校验
- versionCode 450 / versionName 3.5.159；APK 192,304,594 B；SHA-256 `8a8165b2b5a25603abee760ecff673fd78eb1a66d2a006084f81aaa6a0ec6ecf`；MD5 `0ca5679ba6d0029badb680e133fb48d0`。
- 主机 harness（3.5.159 源码）：BackgroundNext 全 PASS、BackgroundNextChain 116/0、AudioResume 75/0、CastQueue 95/95、CastSeek 106/0、CastVolume 114/0、SessionRecovery 107/0、SenderRecovery 117/0、UiDesign 66/0；测试源码已把写死旧版本号断言改为动态读取当前 build.gradle 版本（只改测试，不参与 APK）。
- 接收端 1.0.27 / 28 无改动，不另发版。

## 主机 harness 动态版本修复与复跑
- `artifacts/3.5.156-integration/hostmatch/` 下 5 个 harness（CastQueueHarness、CastSeekHarness、SenderRecoveryHarness、SessionRecoveryHarness、UiDesignHarness）把写死的 `3.5.156/446` 版本断言改为从当前 `app/build.gradle.kts` 读取 `versionCode/versionName` 动态断言（只改测试源码，不进 APK）。
- 复跑（日志 `artifacts/3.5.159-integration/hostmatch/`）：CastQueueHarness 95/95 PASS、CastSeekHarness 106/0、SenderRecoveryHarness 117/0、SessionRecoveryHarness 107/0、UiDesignHarness 66/0、BackgroundNextHarness 全 PASS、BackgroundNextChainHarness 116/0、AudioResumeHarness 75/0、CastVolumeHarness 114/0。

## Gitee Release 与提交
- 代码提交 `fae8ac0`（5 files，+98/-16）已 push `master`。
- Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.159`：已清理旧 v3.5.158 的 13 个 APK 附件（剩余 0），上传 v3.5.159 manifest + `apk.part0..11` 共 13 个附件并绑定发布描述，匿名逐卷校验一致。13 个附件 ID：`4492096,4492097,4492098,4492101,4492103,4492106,4492109,4492111,4492114,4492115,4492119,4492127,4492130`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=8a8165b2...ec6ecf`（日志 `artifacts/3.5.159-main/release-verify.log`）。
- `dist/app-update.json` 更新为 3.5.159 / 450；README P275、`tools/roadmap-remaining.md` 回填。

## 未完成 / 遗留
- 平板、KBUS 仍为 3.5.158，尚未升级到 3.5.159；平板安装队列杀进程恢复/重试与宽屏浅/深色补图未在本轮完成。
- V2055A 已息屏（无 PDF 前台焦点）且未解锁，仍为 3.5.145，未升级；d803a8e7 21% 电量保持息屏不唤醒（当前 adb 不在线）。
- 2020 上 App 通知被用户关闭（importance=NONE），通知栏投屏文案未截图；LanPortal 页面未单独截图（与迷你条共用同一 `snapshot.chainMessage`）。
- 已复核 2020 base.apk SHA-256 = `8a8165b2b5a25603abee760ecff673fd78eb1a66d2a006084f81aaa6a0ec6ecf`，与发布包一致（versionName 3.5.159，lastUpdateTime 2027-01-01 00:23:50）。
