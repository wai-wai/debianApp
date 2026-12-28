# 夜间真机回归清单（合并 3.5.124 + 3.5.125）

> 适用时间：2026-12-29 晚上物理手机/平板上线后。
> 当前状态：3.5.124 与 3.5.125 已完成软件闭环（clean 构建、AVD 验证、分卷、Gitee Release），**3.5.124 + 3.5.125 的真机安装与回归均尚未执行**，晚上按本清单一次补测并如实回填；不得用 AVD 结果代替真机。

## 0. 物料与设备
- 最新 APK：3.5.125 `versionCode=416`，`D:\work\virtual\build-35125\app\outputs\apk\debug\app-debug.apk`，`192,045,189 B`，SHA-256 `ab35553100efc45409dcc1ab675e87c0314ead6e8a0d7f8b305ec73ceb0ab6b2`；分卷 `artifacts\apk-parts-3.5.125\`。
- 上版 APK（如需单测 3.5.124）：`D:\work\virtual\build-35124\app\outputs\apk\debug\app-debug.apk`，`192,028,805 B`，SHA-256 `272dcf3664252b5d139c0486d510de589e97878774f269c5442cbab51880a5f9`。
- 接收端 1.0.4：`artifacts\castreceiver-1.0.4\AgentOS-CastReceiver-1.0.4.apk`，`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，包名 `com.agentos.castreceiver`。
- 测试媒体：`artifacts\3.5.121-real\media\`（ep1~ep3.mp4、pic1.jpg、anim.gif、tone1/tone2.mp3）。
- 夜间手机状态记录（会变化，开测前以 `adb devices` 为准）：
  - `2020ba9a` vivo V1921A（1080x2340，密码 891212，LanPortal 8090/实际端口 8089，pwd `bBS2Ep8Ewv9f`）
  - `KBUSQGGE998HH6R4` vivo V1986A（Android 12/SDK31，IP 192.168.0.145，LanPortal 8086，Basic `agentos:ATwwKEzdVyaJ`）
  - `A3FEUN4104H03842` 荣耀 HEY2-W09 平板（Android 14/SDK34，IP 192.168.0.83，解锁/安装密码 **250601**，LanPortal 8086，Basic `agentos:64G8QarM6F8p`，已装接收端 1.0.4）
  - `d803a8e7` vivo X21A（Android 9/SDK28，IP 192.168.0.143，密码 900318）
  - `95897164690050H`（此前离线；上线则一并装 3.5.125 并补测）
- 真机安装注意：
  - vivo `adb install` 停在「外部来源应用」确认页：必须 `uiautomator dump` 找「继续安装」真实坐标点击；`am start` 报 4002 时点桌面图标启动。
  - 荣耀 HEY2：安装器有「未经荣耀安全审核」风险确认 CheckBox +「继续安装」，随后锁屏密码框模拟输入 `250601`，再点「安装/继续/完成」。
  - 每次安装后核对 `dumpsys package com.agentos.vmprobe | grep -E 'versionCode|versionName'` 与拉取 `base.apk` 的 SHA-256 是否与 clean APK 一致。

## 1. 四机/平板 UI 模拟安装校验（3.5.124 + 3.5.125）
- [ ] 四机+平板安装 3.5.125（vc416/3.5.125）：`adb install -r` + UI 模拟确认页/密码（见上）；核对版本与 `base.apk` 哈希一致。
- [ ] 如设备允许/需要，单独安装 3.5.124（vc415/3.5.124）做安装校验并记录；否则注明 3.5.124 由 3.5.125 覆盖验证，仅记录 3.5.124 AVD 证据。
- [ ] `2020ba9a` / `KBUSQGGE998HH6R4` / `d803a8e7` 启动 App、LanPortal 首页 200、投屏面板可见；`A3FEUN4104H03842` 服务商店渲染无 ANR、接收端 1.0.4 在线；`958...` 若上线补测。
- [ ] 记录每台安装前后版本、哈希、截图/日志到 `artifacts/night-3.5.125/<serial>/`。

## 2. 3.5.124 真机待补：SSDP 多设备发现回归
- [ ] 在同一 Wi-Fi 下启动 PC `PC-Mock-DMR`（`artifacts\cast111-test\mock_dmr.py 49170`，`CAST_LAN_IP=192.168.0.63`）与至少一台在线真机接收端 1.0.4（建议 A3FEUN + KBUS/2020ba9a，`am start` 点桌面图标启动接收端）。
- [ ] 在 3.5.125 真机 App 上，通过 SiteView 投屏弹层与 LanPortal `/api/cast/devices?refresh=1` 各连续刷新 5~8 次：
  - 每次同时返回 `PC-Mock-DMR` 与至少一台真机 `AgentOS 投屏`（多设备一次收集，不早停）；记录每次耗时与 `logcat -s DlnaSender:D` 的 `ssdp reply` / `ssdp scan done ... windowMs=1500`。
  - 对比旧 3.5.122 行为（仅 1 台）确认 3.5.124 修复在真机生效。
- [ ] 真机直连投屏：选择真机接收端投 `reg/night/ep1.mp4`、`pic1.jpg`，验证起播/暂停/继续/Seek/停止；再投 `ep1→ep2` 观察自动连播（若配置 dplayer 站点）。
- [ ] maccms 回归：打开已装 maccms 站点首页/详情/播放页，确认无会员中心误跳（3.5.121 自愈回归）、dplayer 捕获投屏可用。

## 3. 3.5.125 真机待补：投屏设备手动添加 / 按 IP 直连
### 3.1 准备（PC 侧）
- [ ] 设备与手机同一局域网；记录 PC 局域网 IP（例 `192.168.0.63`）。
- [ ] 启动**非默认端口且 SSDP 不可达**的 Mock DMR：
  - 建议把 `artifacts\3.5.125-real\mock_dmr_manual.py` 复制/改端口为 `49255` 或沿用 `49155`（该副本已禁用 SSDP 线程，UDN `uuid:mock-dmr-manual-49155`、名称 `PC-Mock-DMR-Manual`）；
  - `set CAST_LAN_IP=192.168.0.63`（如用 49255，同时改脚本内 UDN 中的端口标识避免与 49155 混淆）；
  - 运行 `python mock_dmr_manual.py 49155`（或 `49255`）；确认 `http://192.168.0.63:<port>/desc.xml` 本机可访问。
  - 可另起一个非 DLNA HTTP 服务（如 `python -m http.server 8099`）用于错误提示验证。
- [ ] 手机与 PC 双向连通：手机浏览器/App 应能访问 `http://<PC_IP>:<port>/desc.xml`。

### 3.2 SiteView 投屏设备弹层（真机）
- [ ] 打开 maccms 播放页 → 工具栏「投屏」→ 弹层底部可见「＋ 手动添加设备」「删除手动设备」按钮。
- [ ] 非法输入：空、含空格、端口 `99999` → 中文错误（400 同款提示），弹窗不关闭、可修正重试。
- [ ] 非 DLNA/不可达：输入 `PC_IP:8099` → 中文「未在该地址发现 DLNA 投屏设备…」；输入未监听端口 → 中文「连接超时/无法连接…」。
- [ ] 手动添加：输入 `PC_IP:49155`（或 `49255`）→ 探测成功后弹层关闭并刷新，列表出现 `【手动】PC-Mock-DMR-Manual` + `手动直连`，`manual` 标记正确；仅填 PC IP 时默认端口探测（15152/49155 等）命中 49155 原设备并去重更新。
- [ ] 直连投屏：选中手动设备投 `ep1.mp4`（或 `pic1.jpg`）→ 起播；暂停/继续/Seek/停止；记录状态与失败回退。
- [ ] 与 SSDP 自动设备统一展示：同时存在 SSDP 真机接收端与手动设备，列表均可见、可选中、可投屏；同一设备同时被 SSDP 发现与手动添加时只出现一次。
- [ ] 上次设备记忆：手动设备投屏成功后退出再进弹层/重开 App，手动设备仍保留且置顶/可选；手动设备离线时仍能提示并保留记录，可删除。
- [ ] 删除：点「删除手动设备」→ 选择 `PC-Mock-DMR-Manual` 确认 → 列表移除；再次打开弹层/重启 App 不再出现；重复删除不崩溃并给中文提示。
- [ ] 重启 App 保留：force-stop/重新启动后，SiteView 弹层仍显示手动设备，可直接投屏控制（无需重新添加）。

### 3.3 LanPortal 预览页（真机浏览器）
- [ ] 手机浏览器打开 LanPortal 预览页（`/files/preview?path=...`），在投屏面板可见「＋ 手动添加设备」「删除手动设备」。
- [ ] 手动添加 `PC_IP:49155/49255`：设备选项显示 `PC-Mock-DMR-Manual（PC_IP） · 手动` 且默认选中；错误分支中文提示与 SiteView 一致。
- [ ] 页面点击「开始投屏」→ 起播；暂停/继续/Seek/停止/音量/静音/切换设备正常；`/api/cast/devices` JSON `manual` 字段正确；刷新页面/重开 App 后设备仍在（`localStorage agentos.cast.lastUdn` 记住上次设备）。
- [ ] 点「删除手动设备」→ 选择→「确认删除」→ 列表刷新；随后 SSDP 自动发现设备仍能正常刷新与投屏（不退化）。
- [ ] 真机多设备：PC-Mock-DMR 手动设备 + 真机接收端 1.0.4（SSDP）同列表，选择手动设备投屏/切回自动设备/停止均成功。

### 3.4 错误与边界
- [ ] 输入 `http://PC_IP:端口/desc.xml` 全 URL 可添加；`https://` 探测失败中文提示；含用户名密码/空格/非法主机名均被拒并中文说明。
- [ ] 输入不存在主机/超时端口：确认最长探测时间可接受（未填端口最多 9 个候选 × 650ms 连接 + 1200ms 读取），界面不 ANR（SiteView 后台线程、LanPortal 不阻塞主线程）。
- [ ] 手动设备数量达到上限（24）提示；重复添加已存在设备幂等更新不重复；去重后列表无重复项。
- [ ] 手机锁屏/后台再回来，手动设备仍保留；删除手动设备后重启仍不存在。

## 4. 回归验证（3.5.124 + 3.5.125）
- [ ] 视频自动连播/列表循环/图片轮播（3.5.120/3.5.122 真机回归项，若站点/接收端可用）。
- [ ] 投屏通知栏暂停/继续/停止、低电保护（3.5.117 真机补验）。
- [ ] 服务商店不 ANR（3.5.123 已在真机通过，可快速回归）。
- [ ] SSDP 自动发现 8/8（PC-Mock-DMR + 真机接收端）与手动设备共存；记录 `logcat -s DlnaSender:D` 与 API JSON。
- [ ] LanPortal 图片/视频预览基础功能回归。

## 5. 结果回填（如实）
- [ ] 逐项把 PASS/FAIL/跳过原因与证据路径写入本文件对应小节，不把 AVD 结果写成真机通过。
- [ ] 回填 `README.md`（P240/P241 行）、`tools/roadmap-remaining.md`（3.5.124/3.5.125 行）、`tools/release-3.5.124.md`、`tools/release-3.5.125.md`、`dist/app-update.json` 的真机状态说明。
- [ ] 失败项附 `adb logcat`、截图、API 响应、设备串号与版本号，并新建修复任务。
- [ ] 清理临时 `adb forward`、PC Mock 进程与测试目录（可选保留共享测试目录）。