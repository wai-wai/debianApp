# Release 3.5.112 · 投屏 GENA 事件订阅与 dplayer 播放器实例暴露

## 基本信息

- 版本：`versionName 3.5.112` / `versionCode 403`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.112`（Release ID `1517994`，发布名 `v3.5.112 投屏 GENA 事件订阅与 dplayer 实例暴露`；tag 指向代码提交 `6c9b20c`）
- 构建：clean 离线构建 `app-debug.apk`，`191,941,359 B`，SHA-256 `18e6c1c6a6a86784fca81d9c54f1932dad694bdf2a2bafc9ef1a96a91d38eeec`（arm64-v8a，包名 `com.agentos.vmprobe`）
- 构建命令：`JAVA_HOME=D:\android\jdk17`、`ANDROID_HOME=D:\android\sdk`，`.\gradlew.bat -I artifacts\_build35112.gradle clean assembleDebug --offline`（`BUILD SUCCESSFUL in 1m 47s`，日志 `artifacts\_build35112_clean.log`）
- 分卷：`artifacts/apk-parts-3.5.112/`（16 MiB/卷，`apk.part0` ~ `apk.part11` + `apk-manifest.json`；末卷 `7,391,983 B`）
- 附件：本次上传 12 分卷 + `apk-manifest.json`，共 13 附件 `191,943,391 B`；匿名下载逐卷 SHA-256 及拼接全量 SHA-256（`18e6c1c6…eeec`）全部校验通过（`artifacts/_verify_35112.py`，日志 `artifacts/_verify_35112.log`，`all_ok True`）。
- 配额处理：发版前删除 v3.5.111 的 13 个旧分卷附件（`apk.part0` ~ `apk.part11` + `apk-manifest.json`，原附件 id `4360811`–`4360824`；3.5.111 Release 说明、标题、tag 与源码归档保留未改）。旧包本地完整备份在 `artifacts/apk-parts-3.5.111/` 与 `build-35111/app/outputs/apk/debug/app-debug.apk`（191,933,507 B，SHA-256 `b0cdf83accc9e4ff3893735c67791fc6b42ceec37d1de17754af32aa5dfd7134`）。辅助仓 `debian-app-cast-receiver` 的 `castreceiver-v1.0.0`（Release ID `1515318`）未改动。
- 代码提交：`6c9b20c feat(3.5.112): dplayer 实例暴露兜底与 DLNA GENA 事件订阅`（5 文件，+594 / -3）；本文档与 README/roadmap/app-update 回填随后提交。

## 变更内容

### 1）`tools/noads/dplayer.html`：暴露播放器 / HLS 实例与当前媒体 URL

- 在 `var hlsInstances = [];` 后新增 `var agentosMediaUrl`、`agentosExpose()`、`window.__agentosGetMedia`。
- `agentosExpose()` 把以下对象挂到 `window` 并同步一份到同源 `parent`：
  - `window.__agentosDp`（`dp` 存在时）
  - `window.__agentosHls` / `window.hlsInstances`
  - `window.__agentosHlsUrl`
  - `window.__agentosMediaUrl`
- `window.__agentosGetMedia()` 返回 `{url, mediaUrl, hlsUrl, currentTime, duration, paused, readyState, source}`；优先取 HLS 实例 HTTP URL，其次 `agentosMediaUrl`、`dp.options.video.url`，跳过 `blob:`。
- 调用 `agentosExpose()` 的时机：初始定义后、`dp = new DPlayer(dpOpts)` 并绑定速度/清晰度记忆后、`dp.on('quality_start')`（同步更新 `agentosMediaUrl`）、`quality_end`、`destroy`、`attachHlsJs()` 末尾、`macAttachHlsUrl()` 末尾、`macLoadUrl()` 设置/清空 URL 后。
- 关键修复：hls.js `attachMedia` 会把 `video.src` 改为 `blob:`；改为在 `attachMedia` 前捕获 `srcUrl = String(video.src || '')`，`hls.__agentosUrl` 只保存非 blob 的 HTTP URL，`agentosMediaUrl` 也只在非 blob 时更新；`macLoadUrl` 切到 MP4 时清空本页与 parent 的 `__agentosHlsUrl`。
- 同步与模板：
  - `dist/maccms10-linux/maccms10/static/player/dplayer.html` 已与 `tools/noads/dplayer.html` 同步（52,236 B，SHA-256 `64ba2414b57ea6d738918d095c5f64a7aa8e905079b78af836ef584d817d0d75`）。
  - `app/src/main/assets/tpl/mycj-10.7.6.zip` 内 `site/noads/dplayer.html` 已更新为同一版本（`artifacts/_upd_zip_35112.py`；107 条目保留、testzip 通过；旧包备份 `artifacts/_mycj-10.7.6-35111.zip.bak`）。已从 clean APK 的 `assets/tpl/mycj-10.7.6.zip` 复核内嵌 `site/noads/dplayer.html` 为 52,236 B、SHA-256 一致。
  - **注意**：已安装的 maccms 站点不会自动替换 `static/player/dplayer.html`；新装/重装模板生效，存量站点需从模板包复制同步该文件（未同步时 App 侧仍保留原有捕获链路）。

### 2）`SiteView.java`：捕获兜底与 GENA 事件接入

- `CAST_HOOK_JS` 的 `visit(w, depth)` 新增读取 `w.__agentosMediaUrl`（优先级 11）与 `w.__agentosGetMedia()`（`url`/`mediaUrl` 优先级 11，`hlsUrl` 优先级 10）；若尚未取到进度，则用返回的 `currentTime`/`duration`/`paused` 填充。原有 `MacPlayer.PlayUrl`、`player_aaaa.url`、DPlayer、`hlsInstances`/`Hls.prototype.loadSource`、`<video>.currentSrc`、fetch/XHR 优先级保持不变。
- 新增字段 `DlnaSender.EventSubscription castEvents`；`startCasting` 成功回调与 `switchCastTo` 成功回调在 `startPolling(gen)` 前调用 `attachCastEvents(dev, gen)`；`cleanupCastSession` 与 `switchCastTo` 开头调用 `stopCastEvents()`。
- 新增 `attachCastEvents`、`stopCastEvents`、`onTransportEvent`：把 GENA 状态映射到 `castState`、`castPosMs`、`castDurMs`，处理 `PLAYING` / `PAUSED_PLAYBACK` / `TRANSITIONING` 与 `STOPPED` / `NO_MEDIA_PRESENT`（保留 `castSeenActive || elapsed > 12000` 防起播瞬间误判）；日志格式 `SiteView: GENA event state=... pos=... dur=...`；原 1.5 秒轮询完整保留作为兜底。

### 3）`DlnaSender.java`：AVTransport GENA 订阅 / 续订 / 退订

- `Device` 新增 `avEventUrl`、`rcEventUrl`，`fetchDescription` 解析 `<eventSubURL>` 并 resolve 为绝对地址。
- 新增 `EventListener { onEvent(TransportStatus) }`、`EventSubscription`、`subscribeEvents(lanIp, Device, EventListener)`、`parseLastChange()`、`eventVal()`（解析 `<Tag val="..."/>` 属性，也回退到文本节点）、`parseTimeoutSeconds()`、`bindCallbackSocket()`、`randomHex()`。
- 内嵌回调 HTTP 服务：`ServerSocket` 绑定 `0.0.0.0`，端口池 `8180,8181,8182,8183`，全占则 `new ServerSocket(0)`；回调 URL `http://<lanIp>:<port>/agentos-dlna/<16hex token>/notify`；只接受 `NOTIFY` 且路径含正确 token，其它返回 403/405；读取 `Content-Length`（上限 512 KB）后回 200，解析 `LastChange` 的 `TransportState`、`RelativeTimePosition`、`CurrentTrackDuration`、`CurrentMediaDuration`、`CurrentTrackURI`、`AVTransportURI`。
- 订阅请求：Android `HttpURLConnection.setRequestMethod("SUBSCRIBE")` 会抛 `ProtocolException`，改用原生 `Socket` 实现 `rawHttpRequest` 发送 `SUBSCRIBE` / `UNSUBSCRIBE`（HTTP/1.1，`HOST`、`USER-AGENT`、`CONNECTION: close`、`CONTENT-LENGTH: 0`，订阅带 `CALLBACK: <...>`、`NT: upnp:event`、`TIMEOUT: Second-1800`；续订/退订带 `SID` 与 `TIMEOUT`），解析状态行与响应头。
- 续订与退订：按服务端返回的 `TIMEOUT` 的 1/2 续订（`Math.max(1500, Math.min(timeoutMs/2, 300000))`）；连续 3 次失败记录 `GENA unavailable after retries, keep polling fallback` 并退出订阅线程；`stop()` 关闭回调 server、中断线程，并用 daemon 线程在存在 `SID` 时发 `UNSUBSCRIBE`。
- 日志不打印完整回调 URL / 令牌内容：仅记录 `GENA callback listening on :port`、`GENA subscribe/renew ok timeout=Ns`、`GENA unsubscribe HTTP code`、失败 HTTP 码或异常类名。

## 验证

### clean 构建静态核验

- `aapt dump badging`：`package: name='com.agentos.vmprobe' versionCode='403' versionName='3.5.112'`；`sdkVersion:'26'`、`targetSdkVersion:'28'`；仅 `arm64-v8a`。
- APK 内嵌 `assets/tpl/mycj-10.7.6.zip` 的 `site/noads/dplayer.html`：52,236 B，SHA-256 `64ba2414b57ea6d738918d095c5f64a7aa8e905079b78af836ef584d817d0d75`，与 `tools/noads/dplayer.html` 一致；zip 条目 107 个。

### 模拟器 + PC 模拟 DMR（GENA）

- 环境：AVD `agentos35`（`emulator-5554`，Android 15 x86_64，wlan0 `10.0.2.16`）；主 APK 仅 arm64，使用同源码测试壳 `artifacts/cast111-test/emu-app`（包名 `com.agentos.vmprobe.testcast`，只测试、不入库/不发版）。`mock_dmr.py` 扩展 GENA：`SUBSCRIBE` 新建/续订、`UNSUBSCRIBE`、`LastChange` NOTIFY、每订阅 SEQ、初始 NOTIFY，`CAST_GENA_TIMEOUT=25`，`CAST_CALLBACK_REWRITE='10.0.2.16:8180=127.0.0.1:18180'`，`CAST_FETCH_REWRITE='10.0.2.16:8170=127.0.0.1:18170'`。
- 结果（`artifacts/3.5.112/dmr.log`、`emu-gena-02-playing.png`、`emu-gena-03-paused.png`）：
  1. 投 `PC-Mock-DMR`：`GENA SUBSCRIBE new sid=uuid:mock-sub-1 cb=http://10.0.2.16:8180/agentos-dlna/.../notify timeout=25`；mock 发出 `GENA NOTIFY state=PLAYING pos=1.0 seq=1 -> HTTP 200`；发送端 `GENA event state=PLAYING pos=1000 dur=80000`、`GENA subscribe ok timeout=25s`。
  2. 续订：`GENA SUBSCRIBE renew sid=uuid:mock-sub-1 timeout=25` 多次成功（约每 12.5 秒）。
  3. 暂停/继续：`STATE Pause -> PAUSED_PLAYBACK pos=37.2` → `GENA NOTIFY state=PAUSED_PLAYBACK seq=2 -> 200` → UI「已暂停」/按钮「继续」/`00:37 / 01:20`；继续 `PLAYING seq=3`。
  4. Seek：SeekBar 点 75% → `STATE Seek unit=REL_TIME target=0:01:02` → `NOTIFY state=PLAYING pos=62.0 seq=4 -> 200` → `SiteView: GENA event state=PLAYING pos=62000 dur=80000`。
  5. 停止：先 `GENA UNSUBSCRIBE sid=uuid:mock-sub-1 existed=True` → `GENA unsubscribe HTTP 200`，随后 `STATE Stop -> STOPPED`，面板隐藏。

### 模拟器 + 真实 `AgentOS 投屏` 1.0.0 接收端

- 接收端驻留模拟器并上报 `10.0.2.15`；发送端设备弹层同时发现 `AgentOS 投屏 (192.168.0.186)` 与 `AgentOS 投屏 (10.0.2.15)` 两台真实 MediaRenderer（另有 PC mock 时再叠加）。
- 投 `AgentOS 投屏 (10.0.2.15)` 实测（`artifacts/3.5.112/emulator-logcat-gena.txt`、`emu-gena-04-receiver-playing.png`）：
  - 接收端 `CastReceiverHttp: SUBSCRIBE /evt/avt -> 200 ... callback=http://10.0.2.16:8180/agentos-dlna/9ab4f0503399947d/notify ip=10.0.2.15`；发送端 `GENA subscribe ok timeout=1800s`。
  - 事件：`SiteView: GENA event state=TRANSITIONING pos=0 dur=0` → 约 3 秒后 `CastReceiverService: transport state: PLAYING` → `SiteView: GENA event state=PLAYING pos=0 dur=80000`；UI「投屏到 AgentOS 投屏（10.0.2.15）· 正在播放 · 手机代理 :8170」「00:03 / 01:20」。
  - 暂停：接收端 `transport state: PAUSED_PLAYBACK` → `GENA event state=PAUSED_PLAYBACK pos=0 dur=80000`；UI「已暂停」「继续」「00:06 / 01:20」。
  - 停止：接收端 `CastReceiverHttp: UNSUBSCRIBE /evt/avt -> 200 unsubscribe sid=uuid:... ok=true`；发送端 `GENA unsubscribe HTTP 200`；随后接收端 `STOPPED`。

### dplayer 实例暴露兜底（模拟器真实 dplayer 页）

- `origin_server.py` 新增 `/real-dplayer.html`、`/dplayer-real-frame.html`（读取最新 `tools/noads/dplayer.html` 并把 `/static/player/dplayer/` 替换为 `/static-dplayer/`）、`/static-dplayer/*` 静态路由；parent 页 2.5 秒后清空 `MacPlayer.PlayUrl` 与 `player_aaaa.url` 模拟首帧缺失，6 秒后底部 `#tip` 输出 DBG JSON。
- 结果（`artifacts/3.5.112/emu-dp-05-refresh.png`、`emu-dp-06-casting.png`）：
  - 刷新后 DBG 显示 `pm/fm = http://192.168.0.63:8766/origin/cast-test.m3u8`，`fg.url/mediaUrl/hlsUrl` 均为 HTTP m3u8，`fdp:true`，`scan.url=http://192.168.0.63:8766/origin/cast-test.m3u8`，`source=page.__agentosMediaUrl`；候选首位 `{url: ...cast-test.m3u8, source:'page.__agentosMediaUrl', pri:11}`；另含 `DPlayer.options.video.url` 与 `blob:...`。确认 blob 修复后不再把 `blob:` 写入 `__agentosMediaUrl`。
  - 在 `MacPlayer.PlayUrl` 已清空的该页点「投屏」成功弹出设备列表；选 `PC-Mock-DMR` 后 `dmr.log` 记录 `SetAVTransportURI uri=http://10.0.2.16:8170/c/6ff5.../cast-test.m3u8`、`GENA SUBSCRIBE new sid=uuid:mock-sub-2`、`GENA NOTIFY state=PLAYING`；面板显示「投屏到 PC-Mock-DMR（192.168.0.63）· 正在播放 · 手机代理 :8170」。

### 失败回退

- 源站 500（`mock-play-bad.html`）仍弹「投屏中断 / 拉流失败（origin HTTP 500）已自动切回本地播放，保留进度 00:00。」；GENA 已发起 `SUBSCRIBE new`，因代理失败发生很快、SID 尚未返回就清理，未发出 `UNSUBSCRIBE`，回调连接关闭（mock DMR 报 `Remote end closed connection without response`，预期，非崩溃）。

### 乐视 X500（`ZSSWOR59U8TCSKNF`，Android 6.0 arm64）第二真实接收端

- 在不改动原有 `com.agentos.vmprobe` 的前提下，`adb install -r` 安装 `artifacts/cast110-receiver/AgentOS-CastReceiver-1.0.0.apk` 成功：`com.agentos.castreceiver versionName=1.0.0 lastUpdateTime=2026-12-26 14:28:16`；启动后界面显示就绪、`局域网地址: 192.168.0.186:49152`、「投屏服务 局域网监听中·已开启」（`x500-receiver-home.png`）。
- PC 控制点 `artifacts/cast110-test/e2e_control_point_lan.py http://192.168.0.63:8765/cast-test.mp4`：发现 `192.168.0.186:49152`、`friendlyName='AgentOS 投屏'`、3 服务、AVT SCPD 82 actions；`SetAVTransportURI/Play -> 200`；`GetPositionInfo` `RelTime=0:00:02 TrackDuration=0:01:20`；`Seek 0:01:00 -> RelTime=0:01:01`；Pause → `PAUSED_PLAYBACK`；Resume → `PLAYING`；Stop → `STOPPED`；未知动作 `HTTP 500 (errorCode=401)`；输出 **E2E PASS**（`x500-e2e.log`）。
- `cast_play.py` 播放同一 MP4，X500 收到 200/200 并显示彩条测试画面（`x500-receiver-playing.png`）；模拟器发送端 SSDP 也可发现 `192.168.0.186` 第二接收端。
- 边界：X500 与模拟器发送端不在同一可达网段（模拟器 slirp IP `10.0.2.16` 无法被 X500 回连），因此 X500 仅做 PC 控制点 LAN 接收端验证，未做模拟器→X500 的真实媒体拉流。测试后已将 X500 `screen_off_timeout` 恢复 60000 ms 并回到桌面，未修改原有 App 配置。

### 五号机 `2020ba9a`

- 截至构建时仍离线：`adb devices -l` 仅见 `ZSSWOR59U8TCSKNF` 与 `emulator-5554`；`adb -s 2020ba9a get-state` 返回 `device '2020ba9a' not found`；`192.168.0.5:5555` TCP 连接失败。
- 因此 3.5.111 主 App（402）与 3.5.112 主 App（403）在五号机上的 maccms 实际播放页真机回归（安装 → 投屏 → 设备选择 → HLS/MP4 起播 → 暂停/继续/Seek/停止 → 失败回退本地保留进度 → 退出清理、截图/日志）**尚未执行**，待设备上线后补测并回填「五号机已验证」。

## 剩余项

- 五号机 `2020ba9a` 上线后补做上述 3.5.111/3.5.112 主 App 真机回归并回填 release/roadmap。
- 已安装 maccms 站点的 `static/player/dplayer.html` 不会自动更新；需新装/重装模板或手工从 `mycj-10.7.6.zip` 同步 `site/noads/dplayer.html` 才能使用 `__agentosDp/__agentosHls/__agentosGetMedia` 兜底（App 侧原有捕获链路仍可用）。
- 真实电视/盒子厂商的 GENA 方言、RenderingControl、字幕兼容待现场验证；GENA 不可用时自动回退 1.5 秒轮询。
- 仅支持 HLS m3u8 / MP4；FLV/MKV/DASH 等明确提示不支持。

## 产物

- `D:\work\virtual\build-35112\app\outputs\apk\debug\app-debug.apk`
- `D:\work\virtual\artifacts\apk-parts-3.5.112\`（`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- `D:\work\virtual\artifacts\3.5.112\`（`emu-gena-02-playing.png`、`emu-gena-03-paused.png`、`emu-gena-04-receiver-playing.png`、`emu-dp-05-refresh.png`、`emu-dp-06-casting.png`、`x500-receiver-home.png`、`x500-receiver-playing.png`、`x500-e2e.log`、`dmr.log`、`emulator-logcat-gena.txt`）
- `D:\work\virtual\artifacts\cast111-test\`（源站、模拟 DMR、测试壳工程与构建产物）
- Gitee Release `v3.5.112`（Release ID `1517994`）已上传并匿名校验通过（见「基本信息」）