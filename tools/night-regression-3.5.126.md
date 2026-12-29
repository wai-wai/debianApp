# 夜间真机回归清单（3.5.126）

> 适用时间：2026-12-29 晚上物理手机/平板上线后。
> 当前状态：3.5.126 已完成软件闭环（clean 构建、AVD + PC Mock DMR 验证、无头 Edge LanPortal UI、SiteView 真页 UI、分卷、Gitee Release），**3.5.126 真机安装与回归尚未执行**，晚上按本清单补测并如实回填；不得用 AVD 结果代替真机。

## 0. 物料与设备
- 最新 APK：3.5.126 `versionCode=417`，`D:\work\virtual\build-35126\app\outputs\apk\debug\app-debug.apk`，`192,061,573 B`，SHA-256 `9f0d208318e55622d370eeefe65c46d0a064c010f68c57294a46f326568cb572`；分卷 `artifacts\apk-parts-3.5.126\`。
- 接收端 1.0.4：`artifacts\castreceiver-1.0.4\AgentOS-CastReceiver-1.0.4.apk`，`6,937,789 B`，SHA-256 `9cb3d9307224a0603996472758a445f1b5c56d43933caf51b8616d09d0e9a479`，包名 `com.agentos.castreceiver`。
- 测试媒体：`artifacts\3.5.121-real\media\`（ep1~ep3.mp4、pic1.jpg、anim.gif、tone1/tone2.mp3）。
- PC Mock DMR：`artifacts\3.5.125-real\mock_dmr_manual.py`（参数端口，UDN `uuid:mock-dmr-manual-49155`、名称 `PC-Mock-DMR-Manual`，禁用 SSDP）与 `artifacts\cast111-test\mock_dmr.py`（SSDP 开启，49170）。
- 夜间手机状态记录（会变化，开测前以 `adb devices` 为准）：
  - `2020ba9a` vivo V1921A（1080x2340，密码 891212，LanPortal 8090/实际端口 8089，pwd `bBS2Ep8Ewv9f`）
  - `KBUSQGGE998HH6R4` vivo V1986A（Android 12/SDK31，IP 192.168.0.145，LanPortal 8086，Basic `agentos:ATwwKEzdVyaJ`）
  - `A3FEUN4104H03842` 荣耀 HEY2-W09 平板（Android 14/SDK34，IP 192.168.0.83，解锁/安装密码 **250601**，LanPortal 8086，Basic `agentos:64G8QarM6F8p`，已装接收端 1.0.4）
  - `d803a8e7` vivo X21A（Android 9/SDK28，IP 192.168.0.143，密码 900318）
  - `95897164690050H`（此前离线；上线则一并安装补测）
- 真机安装注意：vivo「外部来源应用」确认页需 `uiautomator dump` 取「继续安装」真实坐标点击，`am start` 报 4002 时点桌面图标启动；荣耀 HEY2 安装器风险确认 CheckBox +「继续安装」+ 锁屏密码 `250601`；每次安装后核对 `versionCode/versionName` 与 `base.apk` SHA-256 与 clean APK 一致。

## 1. 四机/平板安装校验（3.5.126）
- [ ] `adb install -r` + UI 模拟确认页/密码，安装 3.5.126（vc417）；核对版本与 `base.apk` 哈希一致。
- [ ] App 启动、LanPortal 首页 200、投屏面板可见；记录日志/截图到 `artifacts/night-3.5.126/<serial>/`。

## 2. 3.5.126 设备管理真机验证
### 2.1 环境准备
- [ ] PC 启动 `mock_dmr_manual.py 49155`（SSDP 关闭）与第二个端口 `49156`（如需验证改端口）；另起 `mock_dmr.py 49170`（SSDP 开启）；真机启动接收端 1.0.4。
- [ ] 手机与 PC 同一 Wi-Fi，浏览器能访问 `http://<PC_IP>:49155/desc.xml`。

### 2.2 别名
- [ ] SiteView 投屏弹层/ LanPortal 预览页对自动设备与手动设备「设置别名」（含中文 `客厅电视`、前后空白归一、32 字符上限、换行/控制字符拒绝提示）。
- [ ] 列表优先显示「别名（原名）」，清空别名恢复原名；重启 App 后别名保留；SiteView 与 LanPortal 同步显示。
- [ ] API `POST /api/cast/devices/rename` 断言中文错误与 `cleared:true`/`已保存别名`。

### 2.3 手动设备编辑 IP/端口
- [ ] 编辑到可用端口（如 49155→49156）成功并保留别名；旧地址失效、探测定向正确。
- [ ] 非法端口 49199/不可达/空/含空格 → 中文错误、保留旧记录与别名；取消不改动。
- [ ] API `POST /api/cast/devices/update` 断言成功与 400/404 中文错误。

### 2.4 连通性、延迟、排序与上次设备
- [ ] 离线设备显示「离线」且不可投屏（中文提示）；在线设备显示「在线 · xx ms」；「检测连通性」按钮生效。
- [ ] 列表按「上次使用优先 → 在线优先 → 延迟低优先 → 名称」排序；探测短 TTL 缓存，刷新不明显变慢。
- [ ] 投屏成功后该设备置顶/`lastUsed` 更新；重启 App 后上次设备置顶并标记在线/离线，不自动起播。
- [ ] 删除手动设备/添加去重/添加后 SSDP 开启与关闭两种环境均正常。

## 3. 回归
- [ ] 投屏开始/暂停/继续/Seek/停止、图片轮播、视频连播、maccms 首页/详情/播放页正常；通知栏/低电保护快速回归。
- [ ] SSDP 自动发现 8/8 与手动设备共存；去重无重复项。

## 4. 结果回填（如实）
- [ ] 逐项 PASS/FAIL/跳过原因与证据路径写入本文件；不把 AVD 结果写成真机通过。
- [ ] 回填 `README.md`（P242）、`tools/roadmap-remaining.md`、`tools/release-3.5.126.md`、`dist/app-update.json` 真机状态。
- [ ] 失败项附 logcat/截图/API 响应/串号/版本，并新建修复任务；清理临时 `adb forward` 与 Mock 进程。