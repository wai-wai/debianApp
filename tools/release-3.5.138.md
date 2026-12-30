# Release 说明 — 主 App 3.5.138（versionCode 429）

> 本轮按用户指示：只做软件/构建/主机侧验证，**未操作任何真机/adb/模拟器**；Gitee Release/网页附件由主控发布，本轮未操作网页、未清理附件。真机项见 `tools/night-regression-3.5.138.md`。

## 1. 本版目标

投屏预载队列闭环：接收端自然播完自动推进后，发送端按 `CurrentURI` 检测并同步当前项/高亮/`playlistIndex`/状态，避免重复启动、重复历史或漏检，并继续预载再下一项；预载策略扩展到 LanPortal 音频播放列表；面板与状态 API 展示「下一项：标题（已预载/旧接收端不支持预载）」。

## 2. 实现改动（主仓 `smalleryuan/debian-app`）

- `app/build.gradle.kts`：`versionCode 429` / `versionName 3.5.138`。
- `LanCastBridge.java`：
  - 会话登记播放列表快照（`playlistFiles/playlistRels/playlistMimes`，≤100 项）与播放模式（seq/list/one/shuffle）。
  - 后台守护线程轮询接收端 `TrackURI(CurrentURI)`，命中预载下一项 token URL 即自动推进：预载项提升为当前项、同步索引/标题/路径/字幕；上一项记 `completed` 历史（新 id + `lastPromotedUri` 去重）；按策略计算再下一项并登记第二路 token 继续预载。
  - 策略：顺序 +1、末项不预载；单曲=当前；列表循环末项回首；随机 n>1 可预测后继且避开当前；末集清空；停止/切设备清空并重预载。
  - 状态回显 `nextTitle/nextRel/nextPrefetched/nextSupported/mode`；旧端 fault/超时/异常静默降级。
- `LanPortal.java`：`/api/cast/start` 接收可选 `playlist`（换行分隔相对路径）与 `mode`，路径穿越/上传/回收站/非法口径拦截；预览页主播放/切设备/音频队列附带播放列表与模式；面板渲染「下一项：标题（已预载/旧接收端不支持预载）」。
- `MainActivity.java`：Host 委托透传播放列表平行列表。
- 未改动：图片轮播、maccms `SiteView` 代理路径、接收端仓库。

## 3. 主机侧验证（JVM harness，无真机）

- `artifacts/3.5.138-integration/hostmatch/NextPrefetchLoopHarness.java`：**58/58 PASS**（`hostmatch.log`）。覆盖：顺序推进/历史唯一/继续预载/快速两项不漏检/单曲不提升/列表回绕/随机合法/末集不发送/停止清空/切设备重载/旧端降级/错误超时隔离/音频类与无字幕/3.5.137 DIDL 与空列表回归/源码接线静态断言。
- 回归：`artifacts/3.5.137-integration/hostmatch/NextPrefetchHarness.java` **31/31 PASS**，既有预载口径未回退。

## 4. 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35138.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.138-main/clean-build.log`，`BUILD SUCCESSFUL`。
- APK：`D:\work\virtual\build-35138\app\outputs\apk\debug\app-debug.apk`
  - 大小：**192,144,700 B**
  - SHA-256：`da26a1786ad5d2127dc6869d0cc40a31535297a0096116e8d4441e8b829d03ac`
  - MD5：`309bc6ca961d0bfbc71439d6b4de1fa2`
  - aapt 复核：versionCode **429** / versionName **3.5.138**，minSdk 26 / targetSdk 28。
- 分卷：`artifacts/apk-parts-3.5.138/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192144700 True`（`artifacts/3.5.138-main/split.log`）。

## 5. 覆盖与未覆盖

- 覆盖：LanPortal 视频/音频队列投屏、自动推进同步、快速推进不漏检、末集清空、停止/切设备清空重载、旧端降级、错误/超时隔离、策略预测、状态 API/页面文案、3.5.137 回归。
- 未覆盖（如实标注）：真机/AVD 安装运行；真实接收端自动推进闭环与音频队列连播；接收端 1.0.11 可选自定义状态动作闭环；上述列入夜间清单。

## 6. 发版

- Gitee Release `v3.5.138`（id `1543323`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.138 ；13 附件（manifest `4448645` + parts `4448648/4448651/4448653/4448664/4448666/4448667/4448669/4448672/4448673/4448674/4448675/4448677`）；匿名逐卷/整包重组校验 `total 192144700 full_sha_ok True all_ok True`（`artifacts/3.5.138-real/release-verify.log`）；旧 `v3.5.137` 13 附件已清理 left 0（`artifacts/3.5.138-real/cleanup-35137.log`）。
- 接收端 1.0.11 Gitee Release `castreceiver-v1.0.11`（id `1543305`，commit `27bba1a`，attach id `4448579`）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.11 ；匿名额下载 5,603,075 B / SHA-256 `06942fff…ccc4df` 逐字节一致。
- [ ] 回填 `dist/app-update.json`（本版已预填 3.5.138/429/apkUrl/notes）、README/roadmap 本版行。
- [ ] commit + annotated tag `v3.5.138` + push master 与 tag（本轮已由主仓流程完成本地提交与推送）。
