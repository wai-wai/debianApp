# Release 说明 — 主 App 3.5.141（versionCode 432）

> 本轮按用户指示：只做软件/构建/主机侧验证，**未操作任何真机/adb/模拟器**；Gitee Release/网页附件由主控发布，本轮未操作网页、未清理附件、未碰 9333/_edge-gitee、未改 cast-receiver 仓库。真机项见 `tools/night-regression-3.5.141.md`。

## 1. 本版目标

maccms 播放页把下一集线索随投屏会话交给 CastService 持久保存；页面已销毁（无法调用页面 JS）时，CastService 后台纯 HTTP 抓取下一集页面并解析直链，续投到同一接收端；解析页/超时/无直链按 `completed` 中文收尾，不误报失败、不循环。

## 2. 实现改动（主仓 `smalleryuan/debian-app`）

- `app/build.gradle.kts`：`versionCode 432` / `versionName 3.5.141`。
- `CastNextResolver.java`（新增，纯 JVM、无 Android 依赖）：解析/归一化/直链判定下沉到本类，主机 harness 与 App 复用同一套逻辑避免镜像漂移。
  - `resolveRelative(base, ref)`：相对地址归一化；`isCastableDirect(url)`：扩展名门控 m3u8/m3u/mp4/flv/mkv/mpd/dash，拒绝 `.php`、`/player/`、`/parse/`、`javascript:`；`sameEpisode(a,b)`：去 hash 后判同集循环；`stripHash(url)`。
  - `parse(html, baseUrl, currentUrl)` → `Result{mediaUrl, nextPageUrl, reason}`；reason 取值 `parser-only / no-direct / no-next / invalid`；解析 `player_aaaa` / `MacPlayer` / 通用 hls·mp4 配置。
- `SiteView.java`：`attachCastNextClue()` 在起播成功后 `postDelayed(900ms)` 跑一段 JS，从 `MacPlayer.PlayLinkNext` / `player_aaaa.link_next` 取下一集线索；缺省用 `/play/id/([0-9]+)/sid/([0-9]+)/nid/([0-9]+)` 正则生成 nid+1 相对链接；连同 Referer/UA 交 `CastService.attachNextClue()`。
- `CastService.java`：
  - 会话线索字段 `nextClueUrl/nextClueReferer/nextClueUa`；`attachNextClue()` / `clearNextClue()` / `cancelBackgroundNext()`；后台续投状态 `backgroundNextActive/backgroundNextGen/backgroundNextRunnable`；常量 `BACKGROUND_FETCH_TIMEOUT_MS = 10_000L`。
  - `handleNaturalEnd()`：`listeners.isEmpty()`（页面已销毁）且自动连播开启、非直连模式、有线索时进入 `startBackgroundNext()`；保留代理/通知存活、状态 `TRANSITIONING`，不立即 page_gone。
  - `fetchNextPage(url, ua, referer)`：后台 exec 线程，`HttpURLConnection` 10s 超时，携带 UA/Referer/CookieManager cookie；`onBackgroundNextFetched()` 交 resolver 判定。
  - 拿到直链：`continueBackgroundMedia()` 上一集记一条 `completed:上一集已播完，后台续投下一集`，为新一集重置历史口径，经 `CastMediaProxy.createSession` + `DlnaSender.cast` 续投同一接收端，成功后 `attachEvents/startPolling`，单会话不双声。
  - 解析页/无直链/超时/同集循环/非法 URL：`finishBackgroundNext()` 以 `completed` + 中文「离开播放页，下一集需页面解析，未能自动连播」收尾；最后一集/无线索保持 3.5.139 `page_gone` 口径。
  - `endSession()` 先 `clearReconnect()` 再 `cancelBackgroundNext()`，收尾块内 `clearNextClue()`；显式停止/低电/新投屏在后台解析中立即抢占取消未决后台任务。
  - Snapshot 新增 `nextPageUrl`、`backgroundNext`。
- `LanCastBridge.java`：状态 JSON 新增 `nextPageUrl`、`backgroundNext`（紧跟 `reconnectRemainMs` 之后）。
- 未改动：3.5.140 断线重连/迷你条、3.5.139 导航保活/page_gone、3.5.138 预载队列与自动推进同步、字幕链路、图片轮播、接收端仓库。

## 3. 主机侧验证（JVM harness，无真机）

- `artifacts/3.5.141-integration/hostmatch/BackgroundNextHarness.java`：**52 项检查全 PASS**（`hostmatch.log`，末行 `ALL BACKGROUND-NEXT HARNESS PASS`）。覆盖：
  - fixture 解析判定：标准 m3u8 直链、相对地址归一化、解析页（reason=parser-only）、纯 HTML 无媒体、同集循环拒绝（reason=no-next）、`javascript:`/空引用/`.php` 拒绝、m3u8 可投、hash 忽略。
  - 后台续投：页面销毁+线索进入后台抓取、服务/代理/通知存活、抓取期间不写结束历史、续投完成、新集合同一会话继续、上一集记 completed、当前会话切到新集。
  - 收尾：解析页/超时按 completed 中文收尾、会话正常拆解；无线索保留 page_gone；显式停止/低电在后台在飞时优先取消、不产生多余结束；页面监听器存活走原 JS 路径不触发后台；新投屏单会话替换、旧会话只记 stopped 一次。
  - 静态接线断言：resolver 直链门控/相对解析/parse、CastService `attachNextClue`、`handleNaturalEnd` 调 `startBackgroundNext`、后台抓取方法与 10s 超时常量、中文兜底文案、`endSession` 取消后台、续投方法、快照线索/后台字段、LanPortal JSON 线索与后台字段、SiteView 线索提取与交接。
- 回归（exit 0）：3.5.140 `ReconnectMiniBarHarness` 56 项、3.5.139 `NavSurvivalHarness` 41 项、3.5.138 `NextPrefetchLoopHarness` 58 项、3.5.137 `NextPrefetchHarness` 31 项，既有口径无回退。

## 4. 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35141.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.141-main/clean-build.log`，`BUILD SUCCESSFUL`。
- APK：`D:\work\virtual\build-35141\app\outputs\apk\debug\app-debug.apk`
  - 大小：**192,161,080 B**
  - SHA-256：`0bba297ee60464b9036a9f0883a5a2f5dc4842dfdb79595ae3ddda41ef985f6a`
  - MD5：`469798b95e620d887c6270f30be50de2`
  - aapt 复核：versionCode **432** / versionName **3.5.141**，包名 `com.agentos.vmprobe`。
- 分卷：`artifacts/apk-parts-3.5.141/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷，16MiB/卷），本地重组 `recombine 192161080 True`（`artifacts/3.5.141-main/split.log`）。

## 5. 覆盖与未覆盖

- 覆盖：线索采集与持久化、后台抓取/超时/归一化/直链判定、续投单会话与历史口径、解析失败中文 completed 收尾、停止/低电/新投屏抢占、页面存活原路径、既有保活/预载/字幕/重连回归、LanPortal 状态回显、静态接线。
- 未覆盖（如实标注）：真机/AVD 安装运行；真实 maccms 后台续投闭环；解析源下一集真机抓取与续播；Cookie 过期/反爬页面真机表现；平板/浅色主题后台续投真机观感；接收端 1.0.12 可选新动作主 App 不强依赖、缺失静默降级；随机预载后继口径差沿用 3.5.138 遗留。列入夜间清单。

## 6. 发版

- Gitee Release `v3.5.141` 待主控发布：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.141 ；本轮未上传附件、未做旧版本附件清理。
- 已回填 `dist/app-update.json`（3.5.141/432/apkUrl/notes）、README P257、roadmap 113、本 release 文档与 `tools/night-regression-3.5.141.md`。
- commit + annotated tag `v3.5.141` + push master 与 tag；harness/integration/build 产物 gitignored 不入库。
