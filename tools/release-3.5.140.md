# Release 说明 — 主 App 3.5.140（versionCode 431）

> 本轮按用户指示：只做软件/构建/主机侧验证，**未操作任何真机/adb/模拟器**；Gitee Release/网页附件由主控发布，本轮未操作网页、未清理附件。真机项见 `tools/night-regression-3.5.140.md`。

## 1. 本版目标

全局迷你投屏控制条：有活动会话时在主界面显示紧凑浮条（设备名/标题/状态进度 + 暂停继续/下一集/停止/打开控制），随快照实时刷新、结束即隐藏。断线/接收端重启自动恢复：控制超时/拒连/短暂离线进入退避重连，保留会话与进度，恢复后回补状态/进度/GENA/预载；超窗才 interrupted 收尾。

## 2. 实现改动（主仓 `smalleryuan/debian-app`）

- `app/build.gradle.kts`：`versionCode 431` / `versionName 3.5.140`。
- `CastMiniBar.java`（新增）：横向紧凑浮条，标题列（设备 · 标题）+ 状态/进度列；暂停/继续、下一集、停止、打开四个按钮；`apply(Snapshot)` 按快照控制可见性、文案、按钮可用态与下一集显隐；重连中显示「连接中断，正在重连…（约 Xs）」。
- `MainActivity.java`：新增 `miniBar` 字段与 `buildCastMiniBar()` 回调接线（暂停→`togglePause`、下一集→`requestManualNext`、停止→`stopForUser`、打开→按快照 `pageUrl` 回 SiteView）；`castMiniListener` 在 onCreate 订阅、onDestroy 摘除，`onCastState/onCastEnded` 主线程刷新迷你条；初始按当前快照同步。
- `CastService.java`：
  - 新增重连状态机：`reconnecting/retryCount/reconnectStartedAt/reconnectRunnable/rememberedState`，常量 `RECONNECT_WINDOW_MS=25000`、`RECONNECT_BASE_MS=1000`、`RECONNECT_MAX_MS=8000`。
  - 轮询连续不可达（`pollFailures>=3`）由 `fail(...)` 改为 `enterReconnect(...)`：保持 active、代理/会话/通知/进度/预载/字幕，不写失败历史、不切本地；`attemptReconnect` 异步探活，可达走 `recoverFromReconnect`（重订 GENA、按缓存进度 Seek、回 PLAYING/PAUSED、通知刷新），不可达按指数退避重试，超窗 `endSession("interrupted","投屏连接中断，已停止")`。
  - `endSession` 先 `clearReconnect()` 取消未决重试；显式停止/低电/通知停止均经此路径，重试中立即生效。
  - Snapshot 增加 `reconnecting/retryCount/reconnectWindowMs/reconnectRemainMs`；通知栏重连期间显示重连提示并豁免节流；新增包内 `requestManualNext()` 供迷你条复用通知栏下一集链路。
- `LanCastBridge.java`：状态 JSON 增加 `reconnecting/retryCount/reconnectRemainMs`；新增 `onCastReconnected()` 回调，重连成功后用当前 UDN 缓存设备重新下发 SetNext 预载。
- `CastHistoryStore.java`：`normalizeResult` 已支持 `interrupted`（本版未改口径，仅在 harness 静态断言锁定）。
- 未改动：3.5.139 导航保活/page_gone 收尾、3.5.138 预载队列与自动推进同步、字幕链路、图片轮播、接收端仓库。

## 3. 主机侧验证（JVM harness，无真机）

- `artifacts/3.5.140-integration/hostmatch/ReconnectMiniBarHarness.java`：**56 项检查全 PASS**（`hostmatch.log`）。覆盖：正常控制；超时/拒连进重连不立即失败；退避 1s/2s/4s/8s 封顶；恢复后 GENA 重订/进度 Seek/预载恢复/通知恢复；同 UDN 换 IP 地址更新；超窗 interrupted 中文提示与历史口径；显式停止/低电重试中优先取消；离开页面保活/单会话替换/page_gone 收尾回归；迷你条可见性/文案/按钮/进度/隐藏/打开控制；源码静态接线断言（窗口常量、enterReconnect/recoverFromReconnect/clearReconnect、轮询失败路由、endSession 取消重试、快照字段、通知重连文案、LanPortal JSON 字段与 onCastReconnected、历史 interrupted 映射、MiniBar apply/隐藏、MainActivity 订阅/初始同步/摘除监听）。
- 回归：3.5.139 `NavSurvivalHarness`、3.5.138 `NextPrefetchLoopHarness`、3.5.137 `NextPrefetchHarness` 重跑 exit 0，既有口径无回退。

## 4. 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35140.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.140-main/clean-build.log`，`BUILD SUCCESSFUL`。
- APK：`D:\work\virtual\build-35140\app\outputs\apk\debug\app-debug.apk`
  - 大小：**192,161,084 B**
  - SHA-256：`13e6e121561fa634d2b86f53cef806fd7cc590f9ca6d512ea565a09ab3a7950a`
  - MD5：`63da1498baad86d72c280897e93c0603`
  - aapt 复核：versionCode **431** / versionName **3.5.140**。
- 分卷：`artifacts/apk-parts-3.5.140/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192161084 True`（`artifacts/3.5.140-main/split.log`）。

## 5. 覆盖与未覆盖

- 覆盖：重连状态机与退避/窗口、恢复回补（事件/进度/状态/预载/通知）、停止/低电抢占、interrupted 历史口径、迷你条可见性与交互、LanPortal 状态回显、旧保活/预载/字幕回归。
- 未覆盖（如实标注）：真机/AVD 安装运行；真实接收端重启后自动恢复闭环；同 UDN 换 IP 真机 SSDP 重发现；迷你条在平板/浅色主题与不同字号下的真机观感；通知点回重建重连真机表现；接收端 1.0.12 可选新动作（主 App 不强依赖，缺失静默降级）。列入夜间清单。

## 6. 发版

- Gitee Release `v3.5.140` 待主控发布：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.140 ；本轮未上传附件、未做旧版本附件清理。
- [ ] 回填 `dist/app-update.json`（本版已预填 3.5.140/431/apkUrl/notes）、README/roadmap 本版行。
- [ ] commit + annotated tag `v3.5.140` + push master 与 tag。

- Gitee Release `v3.5.140`（id `1543769`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.140 ；13 附件（manifest `4450175` + parts `4450187/4450190/4450201/4450203/4450207/4450209/4450212/4450215/4450221/4450222/4450232/4450238`）；匿名逐卷/整包重组校验 `total 192161084 full_sha_ok True all_ok True`（`artifacts/3.5.140-real/release-verify.log`）；旧 `v3.5.139` 13 附件已清理 left 0（`artifacts/3.5.140-real/cleanup-35139.log`）。
- 接收端 1.0.12 Gitee Release `castreceiver-v1.0.12`（id `1543709`，commit `95868cf`，attach id `4449959`）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.12 ；匿名无 cookie 下载 5,605,345 B / SHA-256 `e6ae4ae5…df70f9` 逐字节一致。
