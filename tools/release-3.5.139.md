# Release 说明 — 主 App 3.5.139（versionCode 430）

> 本轮按用户指示：只做软件/构建/主机侧验证，**未操作任何真机/adb/模拟器**；Gitee Release/网页附件由主控发布，本轮未操作网页、未清理附件。真机项见 `tools/night-regression-3.5.139.md`。

## 1. 本版目标

投屏一旦开始，离开播放页/返回/切 Tab/进其他服务详情/SiteView finish/页面跳转都不得停止投屏、关代理、清通知/轮询/GENA/历史/会话；仅显式停止、低电保护、自然播完/失败收尾、新投屏替换旧会话才结束。WebView 销毁安全，页面销毁后自动连播走「已播完，离开播放页未自动连播」收尾。

## 2. 实现改动（主仓 `smalleryuan/debian-app`）

- `app/build.gradle.kts`：`versionCode 430` / `versionName 3.5.139`。
- `SiteView.java`：
  - `goBackOrFinish()`：移除停服务调用，改为先 `clearCastLocalUi()` 解绑本地 UI，再走 WebView 后退/finish；加 `web==null` 防护。
  - `onPageStarted`：删除主框架离开当前播放页即 `stopCastForNavigation()` 的整段分支；导航离开不动会话，自动连播换源仍由 `onPageFinished` 捕获新媒体后切换。
  - `onDestroy()`：删除 `if (isFinishing()) stopCastForNavigation()`；只 `removeListener(castListener)`、解绑本地 UI、销毁 WebView；`web==null` 防护。
  - `stopCastForNavigation()`：方法体退化为仅 `clearCastLocalUi()`，不再触碰 CastService/代理/通知（package-private，保留兼容）。
  - `handleCastEnded()`：新增 `page_gone` 分支，`resumeLocalAt(posMs)` 并 toast「已播完，离开播放页未自动连播」。
- `CastService.java`：
  - `handleNaturalEnd()`：在 directMode / 自动连播未开启收尾之后、进入自动连播之前，新增 `listeners.isEmpty()` 分支 → `endSession("page_gone","已播完，离开播放页未自动连播")`；页面仍在（监听器非空）继续自动下一集。
  - 新投屏替换旧会话复用既有单会话路径（`startCastInternal` active 时先 `recordHistoryOnce("stopped","被新的投屏会话替换")`，再 cancelPolling/stopEvents/拆旧代理/gen++，不重复 endSession、不重复历史），本轮未补新替换逻辑。
- `CastHistoryStore.java`：`normalizeResult()` 将 `page_gone` 归入 `completed`（播完不算失败/已停止）。
- 未改动：LanPortal 直连与预载队列、LanCastBridge 3.5.138 预载接线、图片轮播、maccms 其余代理路径、接收端仓库。

## 3. 主机侧验证（JVM harness，无真机）

- `artifacts/3.5.139-integration/hostmatch/NavSurvivalHarness.java`：**41 项检查全 PASS**（`hostmatch.log`）。覆盖：起播后切 Tab/销毁不 endSession；代理/通知/轮询/GENA/历史存活；新投屏替换旧会话单会话且旧会话只记 stopped 一次；显式停止 manual；低电 low_battery；页面在自动连播等待不结束；页面销毁 page_gone/completed；直连 completed；空监听器派发不崩溃不误失败；快照进度/标题/会话重建回填；本地起播暂停不双声；源码静态断言（导航路径不停 CastService、onDestroy 不在 finishing 停服务、onPageStarted 不停 CastService、显式停止仍走 `stopForUser`、CastService 有 page_gone 分支与 `listeners.isEmpty()` 判据、历史口径映射 page_gone→completed、预载接线未被改动）。
- 回归：3.5.138 `NextPrefetchLoopHarness` 58 项、3.5.137 `NextPrefetchHarness` 31 项重跑 exit 0，既有预载/连播口径无回退。

## 4. 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35139.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.139-main/clean-build.log`，`BUILD SUCCESSFUL`。
- APK：`D:\work\virtual\build-35139\app\outputs\apk\debug\app-debug.apk`
  - 大小：**192,144,696 B**
  - SHA-256：`952f9ac04e7db680677773e696edc6456a66a66370af774248bc59c62cfd7b36`
  - MD5：`6eec4ecc978c901e0c2143c2a22beff5`
  - aapt 复核：versionCode **430** / versionName **3.5.139**。
- 分卷：`artifacts/apk-parts-3.5.139/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192144696 True`（`artifacts/3.5.139-main/split.log`）。

## 5. 覆盖与未覆盖

- 覆盖：导航离开保活（切 Tab/返回/进其他详情/finish/跳转）、会话存活与代理/通知/轮询/GENA/历史不被清、单会话替换、显式停止/低电/自然播完/失败收尾、WebView 销毁安全、快照重建回填、本地 video 不双声、页面销毁 page_gone 收尾、页面在继续自动连播、LanPortal 队列不受影响、旧预载/连播回归。
- 未覆盖（如实标注）：真机/AVD 安装运行；通知点回重建重连的真机闭环；页面销毁后自动连播收尾的真机表现；本地 video 不双声真机观察；接收端 1.0.11 可选自定义状态动作闭环（主 App 不强依赖，缺失静默降级）。上述列入夜间清单。

## 6. 发版

- Gitee Release `v3.5.139` 待主控发布：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.139 ；本轮未上传附件、未做旧版本附件清理。
- [ ] 回填 `dist/app-update.json`（本版已预填 3.5.139/430/apkUrl/notes）、README/roadmap 本版行。
- [ ] commit + annotated tag `v3.5.139` + push master 与 tag。
