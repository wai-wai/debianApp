# 夜间真机回归清单（3.5.127）

> 适用时间：2026-12-29 晚上物理手机/平板上线后。
> 当前状态：3.5.127 已完成软件闭环（AVD 3.5.127 + PC Mock DMR + origin 测试页 14/14 PASS、clean 构建、分卷、Gitee Release），**3.5.127 真机安装与回归尚未执行**；晚上按本清单补测并如实回填，不得用 AVD 结果代替真机。

## 0. 物料与设备
- 最新 APK：3.5.127 `versionCode=418`，`D:\work\virtual\build-35127\app\outputs\apk\debug\app-debug.apk`，`192,077,957 B`，SHA-256 `cf83500060bee4f7b8aeb15aa8c1e194a31a8541fe4336a7a5eeabad7b76c1ec`；分卷 `artifacts\apk-parts-3.5.127\`。
- 接收端 1.0.4：`artifacts\castreceiver-1.0.4\AgentOS-CastReceiver-1.0.4.apk`，`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，包名 `com.agentos.castreceiver`。
- 测试媒体：`artifacts\3.5.121-real\media\`（ep1~ep3.mp4、pic1.jpg、anim.gif、tone1/tone2.mp3）。
- 测试页（PC 192.168.0.63:8766）：`/page127/fallback-ep1.html`（无 `__agentosGoNext` → 下一页 DASH）、`/page127/fallback-click-ep1.html`（SPA 按钮原地换集）、`/page127/parser-only.html`（解析源无直链）、`/page127/no-media.html`、`/page127/parser-wrap.html`（解析地址包裹 m3u8）；测试前启动 `artifacts\cast111-test\origin_server.py 8766` 与 `artifacts\3.5.125-real\mock_dmr_manual.py 49155`（`CAST_LAN_IP=192.168.0.63`、`CAST_FETCH_REWRITE=10.0.2.15:8170=127.0.0.1:8170`、`CAST_CALLBACK_REWRITE=10.0.2.15:8180=127.0.0.1:8180`，真机场景可去掉 rewrite）。
- 夜间手机状态记录（以 `adb devices` 为准）：
  - `2020ba9a` vivo V1921A（1080x2340，密码 891212，LanPortal 8090/实际端口 8089，pwd `bBS2Ep8Ewv9f`）
  - `KBUSQGGE998HH6R4` vivo V1986A（Android 12/SDK31，IP 192.168.0.145，LanPortal 8086，Basic `agentos:ATwwKEzdVyaJ`）
  - `A3FEUN4104H03842` 荣耀 HEY2-W09 平板（Android 14/SDK34，IP 192.168.0.83，解锁/安装密码 **250601**，LanPortal 8086，Basic `agentos:64G8QarM6F8p`，已装接收端 1.0.4）
  - `d803a8e7` vivo X21A（Android 9/SDK28，IP 192.168.0.143，密码 900318）
  - `95897164690050H`（此前离线；上线则一并安装补测）
- 真机安装注意：vivo「外部来源应用」确认页需 `uiautomator dump` 取「继续安装」真实坐标点击，`am start` 报 4002 时点桌面图标启动；荣耀 HEY2 安装器风险确认 CheckBox +「继续安装」+ 锁屏密码 `250601`；每次安装后核对 `versionCode/versionName` 与 `base.apk` SHA-256 与 clean APK 一致。

## 1. 四机/平板安装校验（3.5.127）
- [ ] `adb install -r` + UI 模拟确认页/密码，安装 3.5.127（vc418）；核对版本与 `base.apk` 哈希一致。
- [ ] App 启动、LanPortal 首页 200、SiteView 打开正常；证据记录到 `artifacts/night-3.5.127/<serial>/`。

## 2. 3.5.127 播放页/投屏兜底真机验证（重点 maccms 真实站点）
### 2.1 自动下一集兜底
- [ ] 非标准/自定义播放器页面（无 `__agentosGoNext`）投屏自然播完：自动跳转下一集页面并捕获新媒体继续投屏；UI 显示新标题/`投屏中`；日志含 `auto-next __agentosGoNext unavailable`、`auto-next fallback navigate`、`auto-next fallback captured new media`。
- [ ] DASH `.mpd`（dplayer `notdirect` 或非标准页）：自动下一集成功切换为 DASH 投屏。
- [ ] FLV/MKV 下一集页面：自动兜底切换成功（走同一捕获/切换路径）。
- [ ] 仅有「下一集」按钮的 SPA 页面：自动点击后捕获新媒体并切换，无重复投屏/中断。
- [ ] 最后一集/无下一集入口/下一页外域/兜底超时：中文提示后停止投屏并回到本地播放，无状态残留。
- [ ] 真机失败项记录 logcat `SiteView`/`CastService` 与页面 URL/DOM 特征。

### 2.2 无法捕获媒体 URL 友好提示与解析源兼容
- [ ] 解析源无直链页：弹窗包含「检测到解析/跳转地址…尚未解析出可直接投屏的媒体流」与切换 HLS/MP4 建议。
- [ ] 无媒体页：弹窗包含「未在当前页面检测到正在播放的视频…等待 2~3 秒」。
- [ ] `blob:/MSE` 播放页或扩展不支持页：对应中文提示准确。
- [ ] 常见解析源包裹直链（`?url=`/`?v=` 编码 m3u8/mp4）：自动解包后设备选择/投屏成功。
- [ ] 合规提醒：只测试自建/授权源，不记录/不传播违规片源信息。

## 3. 回归
- [ ] 标准 dplayer maccms 页（`__agentosGoNext` 直接换源）自动下一集不回归；手动「下一集」按钮可用。
- [ ] 投屏开始/暂停/继续/Seek/停止、图片轮播、视频连播、通知栏、低电保护快速回归；3.5.126 设备别名/编辑/检测/排序快速抽查。
- [ ] maccms 首页/详情/播放页会员清理不回归。

## 4. 结果回填（如实）
- [ ] 逐项 PASS/FAIL/跳过原因与证据路径写入本文件；不把 AVD 结果写成真机通过。
- [ ] 回填 `README.md`（P243）、`tools/roadmap-remaining.md`、`tools/release-3.5.127.md`、`dist/app-update.json` 真机状态。
- [ ] 失败项附 logcat/截图/串号/版本并新建修复任务；清理临时 `adb forward` 与 Mock 进程。