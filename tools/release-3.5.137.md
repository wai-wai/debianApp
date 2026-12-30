# 3.5.137 发版说明 — 投屏播放列表「下一集预载」发送端能力（标准 UPnP AVTransport `SetNextAVTransportURI`）

- 日期：2026-12-30
- 版本：主 App `versionCode 428 / versionName 3.5.137`（无接收端发版，本次未改动 `cast-receiver` 仓库）
- 平台：Android 8+ / arm64（主线，minSdk 26 / targetSdk 28）
- 验证节奏：**按用户指示，本轮只做软件/构建/主机侧验证，不等待、不操作真机**；不执行 Gitee Release/网页上传/附件操作（由主控统一发布）。本版全部真机项汇总到 `tools/night-regression-3.5.137.md`，并累积引用 `tools/night-regression-3.5.136.md` 的历史待补项。

## 本版重点

### 主 App 3.5.137（versionCode 428）
- **标准 AVTransport 下一集预载**：`DlnaSender` 新增标准 AVTransport:1 动作 `SetNextAVTransportURI`（`InstanceID=0`、`NextURI`、`NextURIMetaData`），以及空 `NextURI`/空 `NextURIMetaData` 的清空辅助方法。
- **LanPortal 共享文件夹播放列表投屏路径**：`/api/cast/start` 新增可选 `nextRel`（下一项相对路径）。主投屏成功后，`LanCastBridge` 在后台守护线程尽力向当前投屏设备预载下一集：
  - 第二路独立 token 媒体（与当前项同一套 `/castmedia/<token>/<name>` 可达 URL，直连/代理口径一致）；下一集字幕按既有 `auto` 口径自动匹配并登记独立字幕 token。
  - `NextURIMetaData` DIDL 复用当前项口径，携带标题、`res` 路径与 `agentos:subtitle` 字幕字段。
  - 停止投屏 best-effort 发送空 `NextURI` 清空预载；切换设备先清空旧会话预载，新会话按新下一项重新预载。
  - 旧接收端不支持该动作（SOAP 401/500/fault/超时/异常）一律后台静默降级，**不影响当前投屏结果与 LanPortal 响应**；发送失败不阻断主流程。
  - `lookupToken` / `lookupSubtitleToken` 同时校验当前媒体与预载下一集第二路 token；`nextRel` 路径穿越、上传目录、回收站、非法路径按当前项同口径拦截，解析失败不预载、不阻断主投屏。
- **覆盖范围**：LanPortal 共享文件夹视频播放列表投屏（主播放 + 切设备流程附带下一项）。
- **未覆盖/局限**：音频队列自动连播、图片轮播、maccms `SiteView` 代理路径未下发 `SetNextAVTransportURI`，沿用既有自动连播/换集链路；预载依赖接收端支持标准 `SetNextAVTransportURI`，旧接收端静默降级为无预载；预载第二路 token 与当前会话同 TTL 回收。
- 实现位置：`app/build.gradle.kts`、`app/src/main/java/com/agentos/vmprobe/DlnaSender.java`、`LanCastBridge.java`、`LanPortal.java`、`MainActivity.java`。

## 构建与产物

### 主 App 3.5.137（clean 离线构建）
- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35137.gradle --console=plain --no-daemon`，`BUILD SUCCESSFUL`（2m34s，日志 `artifacts/3.5.137-main/clean-build.log`）。
- APK：`build-35137/app/outputs/apk/debug/app-debug.apk`，**192,144,700 B**，SHA-256 `138250fbc56a2586f18eee4d01279d125454dc51b442f3054b394e6e0c9d3ff0`，MD5 `aab83b92bc13ec99b14150a3e97d810c`；aapt 复核 versionCode **428** / versionName **3.5.137**，minSdk 26 / targetSdk 28。
- 分卷：`artifacts/apk-parts-3.5.137/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷），本地重组 `recombine 192144700 True`（`artifacts/3.5.137-main/split.log`）。

## 验证（本版实际执行，本机无真机）
- **Host JVM harness**：`artifacts/3.5.137-integration/hostmatch/NextPrefetchHarness.java` **31/31 PASS**（`artifacts/3.5.137-integration/hostmatch/hostmatch.log`）：
  - 有下一项 → NextURI 为可达 token URL，DIDL 含标题/`res` 路径/`agentos:subtitle` 字幕 URL 与文件名；SOAP 参数 `InstanceID=0` / `NextURI` / `NextURIMetaData` 正确。
  - 最后一项（`nextRel` 空）/ 空列表 / 下一项文件不存在或为空 → 不发送（NONE），发送器无调用记录。
  - SOAP fault 与异常 → 捕获后静默降级，主投屏结果保持成功不受影响。
  - 停止投屏 → 发送空 `NextURI` / 空 `NextURIMetaData`；切换设备 → 先清空旧会话，再按新下一项重新预载。
  - 源码静态接线断言：`DlnaSender` 定义 `SetNextAVTransportURI`/清空方法与 `NextURI`/`NextURIMetaData`；`LanCastBridge` 登记第二路 token 并调用预载/停止清空；`LanPortal` 接收 `nextRel`；token 校验保留当前+预载媒体。
- **未完成（如实标注）**：未在真机/AVD 上安装本版 APK；未对真实接收端观测 `SetNextAVTransportURI` 实际下发与下一集就绪行为；音频队列/图片轮播/SiteView 代理路径未接入预载；夜间真机闭环项见下节。

## 发版
- Gitee Release `v3.5.137`（id `1543150`）：https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.137 ；13 附件（manifest `4448146` + parts `4448147/4448148/4448149/4448154/4448156/4448158/4448161/4448168/4448172/4448174/4448175/4448177`），匿名逐卷与整包重组校验 `total 192144700 full_sha_ok True all_ok True`（`artifacts/3.5.137-real/release-verify.log`）；已清理 `v3.5.136` 旧 13 附件（`artifacts/3.5.137-real/cleanup-35136.log`，left 0）。
- 接收端 1.0.10 Gitee Release `castreceiver-v1.0.10`（id `1543135`，commit `636b481`，attach id `4448085`）：https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.10 ；匿名下载 5,601,757 B / SHA-256 `9626c781…c55393` 逐字节一致。
- Git：代码 commit `ceb020287201a559013db162e56a15c4f3443b0d`，annotated tag `v3.5.137`（master 与 tag 推送到 origin）。
- 主控发布时需上传 `apk-manifest.json` + `apk.part0`~`apk.part11` 并匿名逐卷/整包重组校验，复核 SHA-256 `138250fb…c9d3ff0`。

## 待办（夜间统一清单）
- 详见 `tools/night-regression-3.5.137.md`：设备上线后补装主 App 3.5.137（428），验证 LanPortal 共享文件夹视频播放列表预载下一集的真实接收端行为、旧接收端静默降级、停止/切设备清空与第二路 token 拉流；并累积回归 3.5.136 夜间清单遗留项。
