# 夜间真机回归结果 — 3.5.144（vivo 后台弹出引导 + 低电自动恢复/队列恢复 + 接收端 1.0.15）

> 执行时间：2026-12-30 21:00 ~ 22:35（UTC+8），在线物理机：2020ba9a（V1921A / `192.168.0.7:5555`）、平板 `A3FEUN4104H03842`（HEY2-W09 / `192.168.0.142`）、d803a8e7（X21A / `192.168.0.3`）、V2055A（`192.168.0.141:5555`）、X500 `ZSSWOR59U8TCSKNF`（仅装接收端，未动 vmprobe）。
> 测试期间媒体音量压 0/静音（V2055A `input keyevent 164` Muted=true；其余 `settings put system volume_music 0` / `media volume --stream 3 --set 0`），结束后保持静音/0；2020 `dumpsys battery reset` 已恢复。
> 历史累积清单见 `tools/night-regression-3.5.143.md`、`3.5.142.md`、`3.5.141.md`、`3.5.140.md`、`3.5.139.md`、`3.5.138.md` 及更早 3.5.132/3.5.133。

## 0. 安装与版本/哈希核对

| 设备 | 主 App 3.5.144 / 435 | 主 App base.apk SHA-256 | 接收端 1.0.15 / vc16 |
| --- | --- | --- | --- |
| 2020ba9a | ✅ 安装成功，`versionCode=435` `versionName=3.5.144` | `45c20771f915b2fd7a7c2aaec5b1d2d189711e5e526a3ecb9751a3d73c3eb6ff` 一致 | ✅ `md5sum base.apk` `5a0903af8ad378ddd3ad0afb36603137` |
| 平板 A3FEUN4104H03842 | ✅ 安装成功（密码 250601 / 安装确认页自动点 + 手工补充），435/3.5.144 | 同上一致 | ✅ 同上 |
| d803a8e7 | ✅ 安装成功（891212），435/3.5.144 | 同上一致 | ✅ 同上 |
| V2055A `192.168.0.141:5555` | ✅ 安装成功（891212），435/3.5.144 | 同上一致 | ✅ 同上 |
| X500 `ZSSWOR59U8TCSKNF` | — 未动主 App（守约束） | — | ✅ 安装成功（仅 md5sum 可用），同上一致 |

- 主 clean APK `build-35144/app/outputs/apk/debug/app-debug.apk`：**192,161,084 B**，SHA-256 `45c20771…3eb6ff`，MD5 `114cb8c3…a726d`，aapt 435/3.5.144；分卷 `artifacts/apk-parts-3.5.144/` 12 卷 + manifest 重组一致（`artifacts/3.5.144-main/split.log`）。
- 接收端最终 APK `artifacts/castreceiver-1.0.15/AgentOS-CastReceiver-1.0.15.apk`：**7,140,940 B**，SHA-256 `9C42AD4324C7BC65DA40C02CFC351F1DADDD1EE4C67CDB811987597DED200636`，MD5 `5A0903AF8AD378DDD3AD0AFB36603137`（build8 最终；build4~7 为迭代中间包，均已被替换）。
- 安装日志：`artifacts/3.5.144-real/install/`（`main-*.log`、`final-*.log`、`recv-reinstall-notif4.log`、`install_recv_final.ps1`）。

## 1. vivo 后台弹出界面权限引导（接收端 1.0.15 + 主 App LanPortal 提示）

- d803（Android 9 vivo）：接收端首页顶部「⚠ 后台弹出界面未授权（点此去授权）」卡 + 说明；`去授权`→ 中文三选项对话框（后台弹出/上层显示、全屏通知、应用详情）；点第一项打开 `com.android.settings/.Settings$AppDrawOverlaySettingsActivity`「显示在其他应用的上层 / AgentOS 投屏」，Switch `enabled="false"`（vivo ROM 限制普通用户开启）；返回后卡片仍保留（未授权不误报）。证据 `artifacts/3.5.144-real/perm/d803a8e7-ui3.xml`、`d803a8e7-guide.png`、`d803-dialog.xml/.png`、`d803-settings.xml/.png`、`d803-after-back.xml`。
- 2020（Android 10 vivo）：首页同样显示未授权卡 + 说明；`perm/2020-ui2.xml`、`2020-guide.png`、`2020-home.xml`（桌面第二页 AgentOS 投屏 `(662,1722)`，`am start` 4002）。
- 平板 / V2055A（Android 14）：全屏通知已允许；最终 1.0.15 按 `!canDrawOverlays` 仍显示「后台弹出界面未授权」卡（说明解锁态 FSI 限制）；V2055A 允许「忽略电池优化」后电池卡消失、诊断行显示 `全屏通知=已允许 · 电池优化=已忽略（后台高耗电已允许） · 通知=已允许`。证据 `perm/V2055A-final-ui.xml`、`V2055A-battery-guide.png`、`V2055A-batt-dialog.xml/.png`、`V2055A-batt-system.xml/.png`、`V2055A-batt-allowed2.xml/.png`、`perm/A3FEUN4104H03842-ui2.xml`。
- 主 App LanPortal：三台 LanPortal `/files/preview?path=demo-video.mp4` HTML 含 `castVivoTip`、`function isVivoDevice`、「台 vivo 接收端」诊断文案（`perm/page-2020.html`、`page-tablet.html`、`page-V2055A.html`）；建议浏览器实际点击 vivo 提示条留待补测。
- **FSI 自动前台未成功（限制）**：V2055A 在允许高耗电 + 通知已允许后，把接收端退后台（vmprobe 前台）从 2020 投 `demo-video.mp4`：API ok、2.5/5/7.5s `正在播放`、SOAP 200 `RelTime 0:00:06`、停止 `stopped:true`；但 `dumpsys window mCurrentFocus` 始终 `com.agentos.vmprobe/.MainActivity`；改为独立高优先级频道/通知 ID 重新发布后仍不自动拉起 `PlayerActivity`（`perm/V2055A-fsi-autosurface.png`、`V2055A-bg-allowed.png`）。判定 vivo 解锁态后台启动/FSI 被拦截，已通过首页引导卡说明「先打开 AgentOS 投屏或尝试允许后台弹出界面」。

## 2. V2055A 接收端 D 状态根因与缓解

- **根因证据**：`ps -A -o PID,STAT,NAME` 显示 `D com.agentos.castreceiver`，但 `/proc/<pid>/cgroup` 为 `4:freezer:/frozen`（`/sys/fs/cgroup/freezer`），`dumpsys activity processes` 显示 FGS 且冻结标记滞后。**D 并非磁盘 IO/日志 fsync/Media3/SharedPreferences 写盘，而是 vivo 系统 freezer cgroup 冻结后台进程**。约退后台 1 分钟后冻结，冻结后 49152/SOAP 全超时、LanPortal 状态卡 `TRANSITIONING/已连接`。证据 `artifacts/3.5.144-real/V2055A-dstate/proc.txt`、`cgroup.txt`、`recv155-probe.txt`、`V2055A-stress-detail.txt`、`V2055A-receiver-log-tail.txt`。
- **1.0.15 缓解**：`DiagLog` 异步有界轮转文件 sink（无 fsync）、健康日志、首页「后台可能被系统冻结（点此允许后台高耗电）」引导卡 → 跳系统 `RequestIgnoreBatteryOptimization` 对话框「允许」→ `dumpsys deviceidle whitelist` 出现 `user,com.agentos.castreceiver,10362`；卡消失。白名单后后台投屏复测 cgroup `/`、`S`、SOAP 200、播放/停止成功（见 §1）。白名单前 12 次快速压力 0/12（冻结态）。
- 未做：白名单后 86 项全量 E2E 与完整快速压力回归；若仍偶发冻结，需进一步 vivo 自启动/后台高耗电/锁屏清理白名单项。

## 3. 低电恢复 Bug（主 App 3.5.144，2020 真机闭环）

- 触发：`dumpsys battery set level 35; unplug; set status 3`（21:59:51）→ `lowbatt.log`「触发低电保护：电量 35% 低于阈值 40%（未充电）」+「停止前运行中的服务（30 个）」→ 22:01:26「低电保护执行完成：停止前运行 30 个服务，已停止 28 个，仍在线 2 个（Gatus/Syncthing）」；`8091` 变 `000`、`mariadbd/nginx/php-fpm` 无进程。`lowbatt.xml active=true`。
- 滞回：设 42% + AC 充电 + status 2，18s 后 `active=true`、无自动恢复日志（低于恢复线 45%）。
- 自动恢复：设 46% 充电 → 日志「电量恢复（当前 46%，充电中（AC 电源）），满足恢复线 45%，自动恢复服务」；UI 显示「正在恢复服务…」；22:05:37「低电保护已解除：恢复 28 个服务（已起来 28 个）；跳过：Gatus 健康监控(已在运行)、Syncthing 同步盘(已在运行)」；`active=false`；`8091 /` 200、`/index.php/vod/type/id/1.html` 200/10846 B（`VOD-LIST`，片库标题）；`mariadbd`（PID 18829，cwd `/var/lib/mysql`）、`nginx`、`php-fpm` 全套存活。证据 `artifacts/3.5.144-real/lowbatt/lowbatt.log`、`lowbatt.xml`。
- 注意：`index.php/ajax/data?mid=1&limit=2` 返回 500/System Error；mariadb 日志 `maccms10.mac_agentos_search_meta is marked as crashed and should be repaired`（历史数据表崩溃，非本版引入，未修，记为遗留）。
- 主机：`Fix35144Harness` 39/39 PASS（`artifacts/3.5.144-integration/hostmatch/hostmatch-rerun.log`）。

## 4. 平板安装队列重启恢复（3.5.144 真机）

- **真实旧数据迁移**：安装 435 前 `tpltasks_v1.xml` 保留 4 条：`filebrowser/openlist/syncthing done`，`maccms running pct=4`（上次进程死亡残留）；启动后 `maccms` 自动迁移为 `failed/pct=4/text=已中断 · 可重试/interrupted=true/error=上次 App 被关闭/进程中断，安装停在 4%…`；服务商店「安装任务 · 4 项」明确显示「已中断 · 可重试」「重试」和原因，其余 3 项已完成折叠。证据 `tablet-queue/prefs-before-inject.xml` 与 `tablet-store.xml`。
- **受控队列恢复注入**：force-stop 后写入 `filebrowser done + dufs queued + phpsysinfo queued + maccms running 4%`，启动后：
  - 首启迁移 maccms → 已中断可重试；queued 标「排队中（上次进程中断，待自动继续）」；
  - `files/app.log` 写「安装队列恢复：上次进程留下 2 个排队任务，自动重建执行器并串行继续」；
  - 队列自动串行执行：dufs →「已完成，服务已启动」（实际安装并登记服务），随后 phpsysinfo 开始 apt 安装（UI「安装中 12% · apt 进行中 · 已跑 1 分 17…」；「同一时刻只装 1 个 · 安装中 1 · 已完成 2 · 失败 1」）；商店列表稳定、不丢任务。证据 `tablet-queue/parse.py`、`prefs-injected2*.xml`、`prefs-track-0..5.xml`、`prefs-ui.xml`、`tablet-queue-recovery.png`。
- 未等待 phpsysinfo 最终完成（apt 下载/安装耗时），未做帧率级闪烁量化；作为遗留保留其最终状态检查。

## 5. 其它累积清单（本轮完成/未完成）

### 已完成或已有证据
- 2020：低电自动恢复闭环（§3）；权限未授权引导卡（§1）。
- 平板：队列迁移/自动续跑（§4）；权限未授权卡（§1）。
- d803：接收端 1.0.15 未授权引导卡、中文对话框、系统设置跳转与返回（§1）。
- V2055A：D 状态根因定位、白名单后后台投屏播放/SOAP 200/停止成功（§2、§1）；最终 1.0.15 权限卡/电池卡/通知卡状态；LanPortal vivo 提示 HTML 下发。

### 尚未在本轮完成（如实保留）
- 接收端 1.0.15 最终哈希（MD5 `5a0903af…`）后的五机 86 项 E2E、字幕专项 16 项、Big5/轨道面板真实按键/跨源偏好、SetNextAVTransportURI 队列连播/OSD/GENA/网络恢复与重试/待处理 Seek/诊断导出。
- 主 App 2020：3.5.141 maccms 离开播放页后台自动下一集（直链/解析页/无下一集）、3.5.139 切 Tab 保活、3.5.140 迷你条/浅色主题/断线重连、3.5.142 历史续播/回本地续接真机 UI。
- 平板：3.5.139/140 真机 UI、1.0.15 协议与字幕/轨道面板。
- d803：主 App 3.5.142/3.5.141/3.5.139/140 真机回归；接收端高级项（见上）。
- V2055A：白名单后 86 项全量/快速压力回归；LanPortal 8086/8446 与 HTTPS 复核；跨机互投矩阵。
- 2020/平板/d803/V2055A 四机跨机互投矩阵（视频/音频/图片/字幕/连播/续播/离开页面保活/新投屏替换/停止）。
- 2020 真实 maccms 自动下一集、X500 接收端 1.0.15 86 项/字幕/按键偏好（仅安装哈希已核）。
- maccms `mac_agentos_search_meta` 表 crashed 历史遗留修复。

## 6. 证据索引

- `artifacts/3.5.144-main/clean-build.log`、`split.log`、`artifacts/apk-parts-3.5.144/`
- `artifacts/castreceiver-1.0.15/build8.log`、`domain-test.log`、`AgentOS-CastReceiver-1.0.15.apk`
- `artifacts/3.5.144-integration/hostmatch/Fix35144Harness.java`、`hostmatch-rerun.log`
- `artifacts/3.5.144-real/install/`（`main-*.log`、`recv-reinstall-notif4.log`、`install_recv_final.ps1`）
- `artifacts/3.5.144-real/perm/`（`d803*`、`2020*`、`V2055A-*`、`A3FEUN4104H03842-*`、`page-*.html`）
- `artifacts/3.5.144-real/V2055A-dstate/`（`proc.txt`、`cgroup.txt`、`recv155-probe.txt`、`V2055A-stress-detail.txt`、`V2055A-receiver-log-tail.txt`）
- `artifacts/3.5.144-real/lowbatt/`（`lowbatt.log`、`lowbatt.xml`）
- `artifacts/3.5.144-real/tablet-queue/`（`prefs-before-inject.xml`、`prefs-injected2*.xml`、`prefs-track-*.xml`、`prefs-ui.xml`、`parse.py`、`tablet-queue-recovery.png`、`tablet-func.xml`、`tablet-store.xml`）
