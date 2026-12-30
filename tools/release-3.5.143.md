# Release 3.5.143 — LanPortal 再投续播提示修复 + 四台物理机集中回归

> 版本：主 App **3.5.143 / versionCode 434**（接收端仍为 **1.0.14 / vc15**，本版未改接收端）。
> 日期：2026-12-30。真机回归完整结果见 `tools/night-regression-3.5.143.md`。

## 改动

- 修复 P2：LanPortal 历史「再投 / 接着看」toast 始终不显示「已从 mm:ss 继续」。
  - 根因：`/api/cast/start` 立即响应中的 `startMsApplied` 来自异步 Seek 落地前的快照，续播请求时恒为 `false`（`resumedFromMs` 已正确）；LanPortal replay JS 却用 `sj.resumedFromMs>0 && sj.startMsApplied` 作为显示条件。
  - 修复：`app/src/main/java/com/agentos/vmprobe/LanPortal.java` replay JS 条件改为 `sj.resumedFromMs>0 && !sj.startMsIgnored`；状态 JSON 的 `startMsApplied` 继续如实反映 Seek 最终落地（轮询后变 `true`），不提前谎报。
- 版本号：`app/build.gradle.kts` versionCode 433→434，versionName 3.5.142→3.5.143。
- 未改 3.5.142 的 `CastResumePolicy`/Seek 重试/历史/回退本地/3.5.141 后台续投/3.5.140 断线重连/3.5.139 导航保活/3.5.138 预载队列/字幕链路。

## 构建与产物（clean 离线）

- 命令：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35143.gradle --console=plain --no-daemon`
- 日志：`artifacts/3.5.143-main/clean-build.log`（`BUILD SUCCESSFUL in 1m 42s`，39 actionable，`:app:compileDebugJavaWithJavac` 实际执行）。
- APK：`build-35143/app/outputs/apk/debug/app-debug.apk`
  - 大小 **192,161,084 B**
  - SHA-256 `17c5bbaa2a73957b29885141d17300025a5488fe388ded4c2d2c061a4f2db74b`
  - MD5 `9b9f48f42b80c167bc63f99def994124`
  - aapt 复核：`com.agentos.vmprobe` versionCode **434** / versionName **3.5.143**
- 分卷：`artifacts/apk-parts-3.5.143/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 / 16 MiB），本地重组 `parts=12 recombine=192161084 True`（`artifacts/3.5.143-main/split.log`）。

## 真机验证摘要（2026-12-30 19:15~20:55，四台在线物理机）

- **安装/哈希**：2020ba9a、平板 A3FEUN4104H03842、d803a8e7、V2055A（`192.168.0.141:5555`）均通过 UI 自动化安装 3.5.143/434；`dumpsys package` 复核版本，`pm path` 后 `sha256sum base.apk` 四机均为 `17c5bbaa…db74b` 与 clean 包一致；接收端 1.0.14/vc15 四机版本/哈希均为 `0978af73…14ef8`。
- **3.5.143 复测**：四机 LanPortal 页面均已下发新 JS 条件、无旧条件；4 组轮转投屏续播/历史再投立即响应 `resumedFromMs=15000/16000`、`startMsIgnored=false`，3 秒后状态 `startMsApplied=true`、接收端位置 16~17s（`artifacts/3.5.143-real/resume-recheck.txt`，22 PASS / 2 FAIL；2 FAIL 因 V2055A 接收端 D 状态，重启后单对重测 PASS）。
- **主机回归**：`ResumeHarness` 47 项全 PASS（`artifacts/3.5.143-integration/hostmatch/hostmatch.log`）。
- **接收端 1.0.14**：四机 86 项控制点 E2E 均 86 PASS / 0 FAIL / 0 WARN（V2055A 首次 D 状态重启后通过）；d803 字幕专项 16 PASS。
- **跨机矩阵**：185 项 165 PASS / 20 FAIL；污染对、图片、续播、替换失败逐项复测/归类见夜间清单；发现并记录 vivo 后台弹出界面限制与 V2055A 接收端 D 状态稳定性问题。
- **未完成项**（如实保留）：2020 真实 maccms 后台自动下一集、2020/平板/d803 3.5.139/140 真机 UI、d803 接收端 SetNext/GENA/网络恢复/诊断导出闭环、平板队列 maccms 终态、V2055A D 状态根因等，详见 `tools/night-regression-3.5.143.md`。

## 发布

- Commit/Tag：`3.5.143: fix LanPortal replay toast condition for resume (startMsApplied async) + real-device regression results`（commit `0b7a062`）；annotated tag `v3.5.143` 已推送。
- `dist/app-update.json`：434 / 3.5.143，apkUrl `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.143`。
- Gitee Release `v3.5.143` 已发布（2026-12-30 20:55）：13 个附件已校验（`apk-manifest.json` + `apk.part0`~`apk.part11`，下载链接 13 个），目标 commit `0b7a062`；为释放 1GB 配额已清理旧 `v3.5.142` 附件（13→0，仅保留 3.5.143 与 3.5.141 两版附件）；日志 `artifacts/3.5.143-real/gitee-submit.log`、`gitee-upload*.log`、`gitee-bind.log`、`gitee-cleanup-35142.log`、`gitee-update-ref.log`。

## 已知局限

- `/api/cast/start` 立即响应的 `startMsApplied` 在异步 Seek 落地前仍可能为 `false`（设计口径：随后状态轮询变 `true`）；调用方应以 `resumedFromMs/startMsIgnored` 判断是否受理续播，以状态轮询的 `startMsApplied` 判断最终落地。
- V2055A 接收端在持续快速投屏后偶发进入 D 状态，需 force-stop 重启接收端恢复；未定位根因。
- vivo（2020/d803）后台投屏时需允许「后台弹出界面/显示在其他应用上层」或先打开接收端 App，否则画面不自动前台、图片停在 TRANSITIONING。
