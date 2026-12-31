# 3.5.148（vc 439）发布说明

> 构建：clean 离线 debug APK；配套接收端 **1.0.19（vc 20）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`5fb663b3e0a8a6a94d4b7ef94a459a10268f59b7ab0a5d8876a2ef0d85f8319a`，大小 `192,196,205` 字节；分卷 13 附件（`apk-manifest.json` + `apk.part0..11`）。
> 说明：本轮 `adb devices` 仍全部离线，按约定只做纯软件推进、主机 harness/单测与 clean 构建；真机项全部保留夜间清单，不虚报真机通过。

## 一、发送端远程音量/静音闭环（3.5.148 / 439）

1. **`DlnaSender` RenderingControl SOAP**：核对并补强 `GetVolume / SetVolume / GetMute / SetMute` 调用（`InstanceID=0`、`Channel=Master`、`DesiredVolume 0..100`、`DesiredMute 1/0`）；抽取公共 `buildSoapEnvelope(serviceType, action, args)`（XML 转义、主机 harness 可直接验证四种请求构造）；新增 `currentVolume/currentMute` 响应解析助手。仅访问接收端 RenderingControl，不读取发送端本机媒体音量。
2. **新增纯 JVM `CastVolumePolicy`**：0~100 夹取、`parseVolumeText`（非法/缺失哨兵）、`parseCurrentVolume/parseCurrentMute`（支持命名空间与布尔文本）、`parseBoolText`、`stepVolume/atEdge`、`shouldSync`（5 秒轮询节流）、`shouldApplySync`（旧轮询响应不覆盖刚发起的用户设置）、`isOldReceiverError/isOfflineError/classifyError`（旧接收端/离线中文分类）、`statusLabel`（音量/静音/读取中/错误文案）。
3. **`CastService` 同步与状态清理**：
   - 新投屏 `resetVolumeState()` 后异步 `refreshVolumeAsync` 读取接收端真实 `GetVolume + GetMute`；轮询周期按 5 秒节流同步；断线重连恢复后重新读取；切换新设备重置并读取当前值；停止/结束会话清理全部音量/静音/错误状态。
   - `SetVolume/SetMute` 成功后以接收端为准同步；**静音状态独立保留**，调音量不再强制本地取消静音（避免与接收端独立静音语义冲突），取消静音恢复原音量。
   - 轮询失败、旧接收端（SOAP 401/500/501/701/Invalid Action 等）或离线仅设置 `volumeError`/降级标记并中文提示，不调用 `fail`、不暂停/不中断播放主链路；旧设备 `canVolume=false` 并显示中文降级提示。
   - 快照新增 `volumeError`，`LanCastBridge.statusJson` 输出 `volumeError` 供面板/迷你条展示。
   - 发送端本机 `adjustVolume(±5)` / `toggleMute()` 同样走分类中文错误与状态同步，供 `CastMiniBar` 快捷操作。
4. **LanPortal 投屏控制面板与 `/api/cast/volume`**：
   - 新增 `GET/POST /api/cast/volume`：`action=get|set|mute`；`set` 参数支持 `volume/value`，超出 0~100 自动夹取；`get` 读取接收端当前真实音量/静音；`mute` 支持 `muted/mute`（1/0、true/false、on/off、yes/no）。非法动作/格式/静音参数返回 400 中文提示；离线/旧接收端透传分类中文错误与 HTTP 状态；成功返回 `message + status`。
   - 投屏控制面板新增「电视音量」滑条（0~100）、减/加按钮、静音/取消静音按钮与中文状态显示（`音量 N%` / `已静音 · 音量 N%` / 旧版接收端、离线、读取中等降级文案）；滑条拖动期间不被轮询回写，松手调用 `/api/cast/volume set`；加减先 `get` 真实值再 `set`，0/100 边界中文提示；静音走 `/api/cast/volume mute`；旧接口 `/api/cast/control` 仍保留兼容。
   - 图片投屏继续隐藏音量区，服务端图片会话拒绝远程音量/静音并返回中文提示。
5. **`CastMiniBar` 快捷操作**：新增「音量− / 静音（取消静音） / 音量+」按钮（图片投屏隐藏），回调接 `CastService.adjustVolume` / `toggleMute`；第二行状态同步显示接收端音量/静音/错误中文。
6. **主机 harness**：新增 `artifacts/3.5.148-integration/hostmatch/CastVolumeHarness.java`，**114/114 PASS**（`cast-volume.log`）：请求构造（Get/SetVolume、Get/SetMute、边界 0/100、XML 转义）、响应解析（命名空间/越界/非法/静音布尔）、0~100 夹取/步进边界、静音独立保留与取消恢复、轮询节流与旧响应防覆盖、旧接收端/离线中文降级与恢复、停止/新投屏状态清理，以及 `DlnaSender/CastService/LanPortal/CastMiniBar/MainActivity/LanCastBridge` 源码接线断言。旧 `AudioResumeHarness` 回归 **75/75 PASS**；LanPortal 生成的两段 JS（`recent.js`/`castui.js`）`node --check` 均通过。

## 二、接收端 1.0.19（vc 20）DLNA MediaRenderer 标准化与音量同步

- **RenderingControl 音量/静音标准化**：核对补全 `GetVolume / SetVolume / GetMute / SetMute / GetVolumeDBRange` 路由与回显；`SetVolume` 只作用于播放器自身软件音量（`PlayerPort.setPlayerVolume` → ExoPlayer `volume` 0..1），**不触碰系统铃声音量/媒体音量**；AudioAttributes 明确 `USAGE_MEDIA + CONTENT_TYPE_MUSIC`；静音为独立状态（有效输出 0、存储音量不变），取消静音恢复原音量；0/100 边界与越界夹取正确；会话锁内线程安全。
- **GENA LastChange 音量/静音事件节流**：新增 `LastChangeCoalescer`（300ms 合并窗口），快速连续变化合并推送最新值，相同状态去重不消耗 GENA SEQ；订阅初始事件由当前会话状态生成，与 `GetVolume/GetMute` 查询一致；静音变化同样推送；断线/无订阅不影响会话状态。
- **标准动作/SCPD 补齐**：核对补齐 `GetCurrentTransportActions`、ConnectionManager `GetProtocolInfo/GetCurrentConnectionIDs/GetCurrentConnectionInfo`；`SelectPreset`、`GetVolumeDBRange` 与 SCPD 对齐移出 UNSUPPORTED；`SetVolumeDB/GetVolumeDB` 保持 602；修复 AVTransport SCPD 末尾 `A_ARG_TYPE_NextUri` 并补齐 `A_ARG_TYPE_NextURIMetaData`；动作名/SOAP 返回/既有 E2E 协议保持兼容。
- **音量来源诊断**：记录最近音量/静音来源（远端 SOAP vs 本机按键）与当前值/有效输出/静音开关，沿用有界异步轮转文件 sink，不高频写盘、不阻塞主线程；播放页拦截音量键以 LOCAL 来源 ±10 步进并显示既有 OSD，不改变系统媒体音量。
- **单测**：新增 `CastSessionVolumeTest` 5 例、`LastChangeCoalescerTest` 5 例，扩充 `SoapRouterTest` 8 例；`:domain:test --offline` **124 tests / 0 failures / 0 errors**（既有 106 例无回归）；`:app:assembleDebug --offline` BUILD SUCCESSFUL；aapt 复核 `com.agentos.castreceiver` versionCode **20** / versionName **1.0.19**，权限清单与 1.0.18 一致（无新增危险权限）。

## 三、主机验证与产物

- 主 App clean 离线构建：`gradlew.bat clean :app:assembleDebug --offline --init-script artifacts/_build35148.gradle --console=plain --no-daemon`，日志 `artifacts/3.5.148-main/clean-build.log`（BUILD SUCCESSFUL，exit 0）。
  - APK：`artifacts/3.5.148-main/AgentOS-3.5.148-debug.apk`，**192,196,205 B**，SHA-256 `5fb663b3e0a8a6a94d4b7ef94a459a10268f59b7ab0a5d8876a2ef0d85f8319a`，MD5 `B1FD4475B2585F2661AAA037400DAB0A`，aapt 复核 `com.agentos.vmprobe` versionCode **439** / versionName **3.5.148**。
  - 分卷：`artifacts/apk-parts-3.5.148/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,196,205 B` 且 SHA-256 与整包一致，见 `split.log`。
- 接收端 1.0.19：`:domain:test --offline` 124/0，`:app:assembleDebug --offline` 全绿；APK `artifacts/castreceiver-1.0.19/AgentOS-CastReceiver-1.0.19.apk`，**7,063,932 B**，SHA-256 `f7003ad7a98bf103fc5f8c1d1b8fddac2dfae629adc25e4eb06c19407ca03c7e`，MD5 `A239ECF56E373E110DD05CC0CE5111BC`，aapt 复核 `com.agentos.castreceiver` 20 / 1.0.19。
- 发布校验：主仓 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.148` 13 附件（manifest `4475551` + parts `4475560/4475565/4475570/4475580/4475589/4475602/4475607/4475610/4475611/4475615/4475621/4475629`）匿名逐卷下载 SHA-256 全一致，`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192196205 manifest_sha256=5fb663b3…5f8319a`；旧 `v3.5.147` 13 附件已清理 `left 0`；接收端 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.19` 附件 `4475426`/`4475429` 匿名下载 APK SHA-256 `f7003ad7…a03c7e` 一致。

## 四、未完成真机项（保留夜间清单，不谎报）

本轮设备仍全部离线，未执行任何 adb 安装、播放或协议回归。主 App 远程音量/静音真机项（LanPortal 滑条/加减/静音与当前接收端音量、`/api/cast/volume`、CastMiniBar 快捷操作、轮询同步/断线重连重读/新投屏读取、旧接收端与离线中文降级、停止/新投屏清理）、接收端 1.0.19 音量落点/静音独立保留/GENA 节流/本机音量键/诊断，以及 3.5.147 与更早遗留项全部保留在 `tools/night-regression-3.5.148.md`。
