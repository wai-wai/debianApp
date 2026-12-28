# 3.5.116 · 投屏中远端播完自动连播下一集

## 新增与修复

- **页面侧：`tools/noads/dplayer.html`（`agentos-dplayer:3.5.116`）**
  - 暴露 `window.__agentosGoNext = function(){ return macGoNext(true); }` 与 `window.__agentosNextState = function(){ return macNextState(); }`（并尝试同步 `window.parent`）；`macNextState()` 返回 `{hasNext, nextLink, nid, busy, dbg, ready}`。
  - `macGoNext(auto)` 支持 `auto` 参数并细化回调：`busy` → `next_fail busy`；无 `nextLink` 或 `nid2 <= curNid` → `next_fail nonext`；异常返回具体错误原因；`auto` 且非直放地址返回 `notdirect` 不整页跳转；成功 `postMessage({source:'mac-player', type:'play_ok', autoNext:true, nid:...})` 并置 `__macNextDbg='next-ok'`。
  - 新增 `macPostNextFail(reason)` 发送 `{source:'mac-player', type:'next_fail', reason, autoNext:true}`；`window.__agentosGetMedia` / `__agentosDp` / `__agentosHls` 等既有接口保留。
  - 同步到 `dist/maccms10-linux/maccms10/static/player/dplayer.html` 与 APK 内置模板 `app/src/main/assets/tpl/mycj-10.7.6.zip`（`site/noads/dplayer.html`），文件 54,303 B，SHA-256 `65f778e2a11a3a1ac567e3c83dd71bd5a02f59e44f3fbd71ab9e0a3002a00d0c`。
  - 老站点自动同步：`DplayerSync.java` 动态读取模板版本标记与 SHA-256，无需硬编码；AVD 上 `DplayerSyncTest` 14/14 PASS（识别模板 3.5.116 / 54,303 B / 哈希 `65f778e2...`，可更新、首次同步、备份、幂等、回滚、回滚后再同步、只读失败保护、缺失自动新建、持久日志）。

- **主 App 侧：识别自然播完并自动连播下一集**
  - `DlnaSender.java`：`TransportStatus` 增加 `ended`，新增 `nearEnd(posMs, durMs)`（`dur<=0` 返回 false，容差 `min(dur, max(2000, dur/10))`，`pos >= dur - tol`）；`status()` 与 `parseLastChange()` 在 `STOPPED` / `NO_MEDIA_PRESENT` 时计算 `ended`。
  - `CastService.java`：
    - 偏好持久化 `cast_prefs`：`PREF_AUTO_NEXT="autoNext"`，默认开启；`isAutoNextEnabled()` / `setAutoNextEnabled()`。
    - 自然播完判定 `looksLikeNaturalEnd`：仅前一状态为 `PLAYING`；优先使用远端状态 `ended`（位置接近时长或 GENA `LastChange` 显示结束）；真实接收端 GENA `STOPPED` 常上报 `pos=0 dur=0`，此时使用会话缓存的 `posMs / durMs` 兜底。手动 Stop（先置停止态/非 PLAYING 路径）、失败回退、换集不会进入自然播完分支。
    - 开关关闭：`endSession("completed", "播放结束，已停止投屏，回到本地播放")`，不注入脚本、不重试。
    - 开关开启：`handleNaturalEnd()` 递增 `gen`，停止旧代理会话，状态切到 `TRANSITIONING`，异步 `DlnaSender.stop(dev)`，通过 `Listener.onAutoNextRequested(gen)` 通知页面请求下一集，并设 12s 兜底超时；记录 `natural end detected gen=... autoNext=true pos=... dur=...`、`auto-next requested gen=...`。
    - 下一集就绪：`switchMedia(info, autoNext=true)` 沿用现有媒体捕获/`checkMediaChanged` 逻辑新建代理会话并投递下一集，日志 `auto-next media ready` / `switchMedia ... autoNext=true`。
    - 失败与结束：`autoNextFailed(reason)` → `endSession("auto_next_end", reason)`，停止投屏并回退本地；`onDestroy` / 手动停止 / 换设备 / 再次起播均清理自动连播状态与超时。
  - `SiteView.java`：
    - 投屏面板新增「播完自动连播下一集」CheckBox（读取并写入 `CastService.isAutoNextEnabled`，`cast prefs` 持久化，日志 `cast auto-next pref=`）与可选「下一集」按钮（无下一集/过渡中禁用）。
    - 面板/状态在过渡时显示「正在自动连播下一集…」，播放中状态追加「· 自动连播下一集」。
    - `CAST_HOOK_JS` 的 `mac-player` 消息负载增加 `reason / autoNext` 字段；`handlePlayerMessage` 处理 `next_fail`（按 `nonext` / `busy` / `notdirect` / 其他生成中文原因并 `failAutoNext`）与 `play_ok`（自动请求在途时 500ms 后调用 `checkMediaChanged(true, reqGen)`）。
    - `invokePlayerGoNext(manual)` 递归遍历 iframe 查找 `__agentosGoNext`；找到不到返回 `nofn`。自动请求 7s 超时后调用 `queryNextStateAndFail` 查询 `__agentosNextState`：`!hasNext` 或 `dbg` 含 `nonext` 提示最后一集/无下一集，`busy` 提示切换中，否则按超时提示；不会无限重试或卡住。
    - 结束处理新增 `completed`（本轮自然播完，开关关闭时停止投屏回退本地）与 `auto_next_end`（最后一集/无下一集/不支持/超时，提示并停止投屏回退本地）。

## 验证

- **环境**：AVD `agentos35`（Android 15 x86_64，`emulator-5554`，IP `10.0.2.15`）+ 真实 `AgentOS 投屏` 接收端 1.0.2；PC 源站 `origin_server.py`（`192.168.0.63:8766`）；测试壳 `com.agentos.vmprobe.testcast`（3.5.116-emu，同源码，仅测试不入库）。新增 3 集各 3s 短媒体（MP4 `ep1.mp4`~`ep3.mp4` 与 HLS `ep1.m3u8`~`ep3.m3u8` + `hls1_000.ts`~`hls3_000.ts`）及 mock 页面 `/mock-auto-mp4.html?ep=N`、`/mock-auto-hls.html?ep=N`、`/mock-auto-frame.html`（iframe 播放器，模拟 dplayer 暴露 `__agentosGoNext` / `__agentosNextState`，正常 350ms 换集、250ms 后 `play_ok {nid, autoNext:true}`；最后一集立即 `next_fail nonext`；`&mode=hang` 时不回消息且状态查询 `hasNext:false` 用于超时兜底）。`mock_dmr.py` 增加 `/debug/finish`、`/debug/stop`、`/debug/reset` 钩子。证据目录 `artifacts/cast116-test/`。
- **MP4 三集全链路自动连播（真实接收端 1.0.2）**：`/mock-auto-mp4.html?ep=1` 投屏 → ep1 `natural end detected gen=1 autoNext=true pos=3000 dur=3000` → `auto-next requested gen=2` → `SiteView: auto-next request gen=2 casting=true` → `auto-next media ready gen=2` → `switchMedia gen=3 ... autoNext=true` → 接收端 `SetAVTransportURI/Play` ep2；ep2 同链条 gen=3→gen=4→gen=5 投递 ep3；ep3 播完 `auto-next requested gen=6` → 立即 `auto-next failed: 当前已是最后一集或没有下一集，已停止投屏并回到本地播放` → `session end kind=auto_next_end gen=7 pos=3000`。页面停留 ep3 并显示 `next_fail nonext` 与对话框「投屏已结束 / 当前已是最后一集或没有下一集，已停止投屏并回到本地播放 / 已切回本地播放。」；源站日志捕获 ep1、ep2、ep3 请求。日志 `artifacts/cast116-test/logcat-mp4-auto-run1.txt`，截图 `06-after25s.png`。
- **HLS 三集全链路自动连播（真实接收端 1.0.2）**：`/mock-auto-hls.html?ep=1` 投屏 → ep1→ep2→ep3 自动连播，第三集 `next_fail nonext` 停止并回退本地；面板状态「正在播放 · 自动连播下一集 · 手机代理 :8170 · 实时事件」、`00:01 / 00:03`、CheckBox「播完自动连播下一集」默认勾选、「下一集」按钮存在、iframe 第 2 集、页面 `MSG {"source":"mac-player","type":"play_ok","nid":"2","autoNext":true}`。日志 `logcat-hls-auto-run1.txt`，截图 `07-hls-auto-next-ui.png`、`08-hls-end.png`。
- **开关默认开与持久化**：无 `cast_prefs` 时 CheckBox 默认勾选；切换后 `cast_prefs.xml` 写入 `<boolean name="autoNext" value="false" />` / `value="true"`，日志 `SiteView: cast auto-next pref=false/true`。截图 `10-panel-autonext-off.png`、`12-panel-autonext-on.png`。
- **开关关闭时自然播完**：`/mock-auto-mp4.html?ep=1` 关闭勾选 → `natural end detected gen=1 autoNext=false pos=3000 dur=3000` → `session end kind=completed gen=2 pos=3000 reason=播放结束，已停止投屏，回到本地播放`；无 `auto-next requested`，页面停留 ep1、无结束对话框。日志 `logcat-toggle-off-run.txt`，截图 `11-toggle-off-ended.png`。
- **手动停止不触发自动连播**：长片 `/mock-play-mp4.html` 投屏中点面板「停止」，开关开/关两种状态均只出现 `session end kind=manual ... reason=已停止投屏，回到本地播放`，无 auto-next，返回本地播放就绪（时长 80s）。
- **远端提前停止（非自然结束）**：长片投屏中通过 SOAP `Stop` 停止接收端 → `GENA event state=STOPPED pos=0 dur=0` → `cast session failed: 接收端已停止播放` → `session end kind=interrupted gen=2 pos=11000 reason=接收端已停止播放`，无 auto-next；UI 显示「投屏中断 / 接收端已停止播放 / 已自动切回本地播放，保留进度 00:11。」。日志 `logcat-remote-early-stop.txt`，截图 `14-remote-early-stop.png`。
- **无下一集 / 不支持自动连播兜底**：DASH `/mock-play-dash.html` 11s 自然播完、MKV `/mock-play-mkv.html` 12s 自然播完触发自动请求，页面无 `__agentosGoNext` → `auto-next failed: 当前页面播放器不支持自动连播（nofn），已停止投屏并回到本地播放` → `session end kind=auto_next_end`，不重试、不卡住。
- **`__agentosGoNext` 无回调超时兜底**：`/mock-auto-mp4.html?ep=1&mode=hang`：ep1 自然结束 `auto-next request gen=2` 后脚本不回消息，约 7s 后 `auto-next failed: 当前已是最后一集或没有下一集，已停止投屏并回到本地播放` → `session end kind=auto_next_end`，对话框给出最后一集提示。日志 `logcat-hang-timeout.txt`，截图 `13-hang-timeout-end.png`。
- **格式回归（真实接收端 1.0.2）**：MP4 长片 `PLAYING dur=80000` 手动停止；HLS 短源自动连播正常；DASH `/mock-play-dash.html` → `DashMediaSource`、`PLAYING dur=11000` → 11s 自然结束 `STOPPED`（`logcat-reg-dash.txt`）；FLV `/mock-play-flv.html` → `ProgressiveMediaSource`、`PLAYING dur=80000`、手动停止 `kind=manual`（`logcat-reg-flv.txt`）；MKV `/mock-play-mkv.html` → `ProgressiveMediaSource`、`PLAYING dur=12000`、12s 自然结束 `STOPPED` 后 `nofn` 自动连播失败回退（`logcat-reg-mkv.txt`）。
- **clean 构建**：`versionCode 407` / `versionName 3.5.116`，`build-35116/app/outputs/apk/debug/app-debug.apk` `191,974,607 B`，SHA-256 `cfc139b54b82bbe12427197cb79d7ee794a15134ed5155bf66b9bf1cab0c455d`（arm64-v8a，包名 `com.agentos.vmprobe`，minSdk 26 / targetSdk 28），日志 `artifacts/cast116-test/build-clean-35116.log`；分卷 `artifacts/apk-parts-3.5.116/`（12 卷 + `apk-manifest.json`，recombine True）。
- **发布**：主仓 commit/tag `v3.5.116` 已推送；Gitee Release https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.116 上传 12 卷 + `apk-manifest.json`，匿名逐卷校验（`artifacts/_verify_35116.py`，日志 `_verify_35116.log`）12 卷签名/大小一致、重组哈希与完整 APK 一致，`all_ok True`；按配额清理 v3.5.115 旧 13 个 APK 附件（保留 `v3.5.115.zip`、`v3.5.115.tar.gz` 与本地备份）。
- **文档**：README、`tools/roadmap-remaining.md`、`tools/casting-research.md`、`dist/app-update.json`、`tools/release-3.5.116.md` 已回填；新增 `tools/night-regression-3.5.116.md` / `.ps1`（覆盖 3.5.116 自动连播与既有投屏回归）。

## 剩余项与限制

- 五号机 `2020ba9a` 构建与验证时仍离线；3.5.111~3.5.116 主 App 真机回归未执行，夜间清单见 `tools/night-regression-3.5.116.md` / `.ps1`，release/roadmap 的「五号机待补测」标注如实保留。
- 本轮自然播完 E2E 在 AVD（x86_64 软件解码）配合 AVD 内真实 `AgentOS 投屏` 1.0.2 接收端完成；AVD 内 PC 侧 mock DMR 的 SSDP 未被发现，mock DMR 的 `/debug/finish` 钩子未在本轮 E2E 中使用。真实接收端 GENA `STOPPED` 上报 `pos=0 dur=0`，自然播完由会话缓存 `posMs/durMs` 兜底判定，已在日志中验证。
- 自动连播依赖播放页暴露 `window.__agentosGoNext()`：已装 maccms 站点需通过 `DplayerSync` 将 `dplayer.html` 同步到 `agentos-dplayer:3.5.116`（或页面播放器自行暴露同名接口）；未暴露时自动连播会以 `nofn` 提示并停止投屏回退本地，不会重试。
- `macGoNext` 对非直放地址（需要解析页面才能取得下一集）在 `auto` 模式下返回 `notdirect` 不整页跳转，自动连播会提示并以 `auto_next_end` 回退本地。
- 面板「下一集」按钮已提供（无下一集/过渡中禁用），本轮 E2E 聚焦自动连播链路，未单独作为已验证项宣称手动按钮换集。
- 通用电视/盒子对 GENA、RenderingControl 与 DASH/字幕支持不一，自动连播自然结束判定以接收端正确上报 `PLAYING`→`STOPPED`/`NO_MEDIA_PRESENT` 或 GENA `LastChange` 为前提；五号机/其它真机回归待补。

## 发布记录

- 代码提交：`fe8b73b`（`feat(cast): 3.5.116 投屏远端自然播完自动连播下一集（dplayer __agentosGoNext + CastService 自然结束识别 + 面板开关）`）
- Tag：`v3.5.116`（annotated）
- Gitee Release：ID `1529663`，https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.116
- 附件（15）：`v3.5.116.zip`、`v3.5.116.tar.gz`（源码归档）+ `apk-manifest.json`（id 4404548）+ `apk.part0`~`apk.part11`（id 4404549/4404551/4404554/4404564/4404567/4404571/4404572/4404575/4404578/4404580/4404584/4404585）
- 匿名逐卷校验：`artifacts/_verify_35116.log`，12 卷大小与 SHA-256 全部 `True`，重组总大小 191,974,607 B、完整 SHA-256 `cfc139b54b82bbe12427197cb79d7ee794a15134ed5155bf66b9bf1cab0c455d` 一致，`all_ok True`
- 旧附件清理：Gitee 仓库 1 GB 附件配额触发（上传 `apk.part0` 报「文件大小已超出仓库附件配额：1 GB」），已通过编辑页删除 v3.5.115 的 13 个 APK 附件（id 4403508/4403518/4403523/4403524/4403530/4403534/4403535/4403537/4403539/4403543/4403544/4403546/4403551），v3.5.115 仅保留 `v3.5.115.zip`、`v3.5.115.tar.gz`，本地备份 `artifacts/apk-parts-3.5.115/` 保留
- 分卷：`artifacts/apk-parts-3.5.116/`（12 卷 + `apk-manifest.json`，recombine True）；下载校验副本 `artifacts/apk-parts-3.5.116-dl/`
