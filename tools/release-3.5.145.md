# 3.5.145（vc 436）发布说明

> 构建：clean debug APK；配套接收端 **1.0.16（vc 17）**，独立仓 `smalleryuan/debian-app-cast-receiver`。
> 主包 SHA-256：`933a1d81c464d8dfdc6c514798ae06089555d62d5b43dab570f4446c64322f93`，大小 `192,179,785` 字节；分卷 13 附件（`manifest` + `part0..11`）。

## 一、P1 修复：maccms 搜索索引表健康与 `/index.php/ajax/data` 500 真根因

1. **索引表自愈与体检**
   - `maccms-vod-search-index.php` 三张搜索索引表（`mac_agentos_search_*`）由 MyISAM 改为 InnoDB（v2），避免 MyISAM 崩溃后索引不可用。
   - `maccms-site-guard-check.sh` 新增 `CHECK TABLE`，输出 `SITE-GUARD-CHECK-TABLES good=.. bad=.. missing=.. badnames=.. engines=..`；`MaccmsSiteGuard` 体检新增「索引表健康」项。
   - `maccms-site-guard.sh` 对 crashed/bad 索引表先 `REPAIR TABLE`；仍失败时**仅**安全 DROP/重建三张 `mac_agentos_search_*` 表（保留原始片库与配置，不动 `mac_vod` / 配置表），打印 `SITE-GUARD-TABLE-REBUILD 1`；`MaccmsSiteGuard.heal` 解析标记并后台调度 `scheduleSearchReindex`（init/step 分步重建索引，中文修复记录写入体检/日志），做到重建后不复发且不误删业务数据。
   - 本地 MariaDB 替身 fixture（`artifacts/3.5.145-integration/table-fixture/run-fixture.sh`）覆盖 all-ok / crashed / missing / repair / rebuild / post-rebuild 共 **11/11 PASS**；旧 `Fix35144Harness` 在 3.5.145 classes 上 **39/39 PASS**。

2. **真机定位到的直接根因：`application/common.php` 的 `date()` 类型错误**
   - V2055A（192.168.0.141）真机复现：`/` 返回 200，但 `/index.php/ajax/data?mid=1&limit=2` 返回 500。打开 `app_debug` 抓到堆栈为 ThinkPHP `System Error 类型错误: date(): Argument #2 ($timestamp) must be of type ?int, string given`，位置 `application/common.php:3871` `mac_url()`（`mac_url_vod_detail()` ← `Ajax.php:69`：`Ajax::data()` 已把 `vod_time` 格式化为字符串）。
   - 主 App 新增修复资产 `app/src/main/assets/tpl/maccms-fix-ajax-date.php`：幂等修补 `common.php` 9 组 `date('Y|m|d', $info['{vod,manga,art}_time'])`（`is_numeric` 判定后 `(int)`，否则 `(int)strtotime(...)`）及 `Ajax.php` 两处，输出 `AJAX-DATE-FIX:UPDATED:N` / `OK` / `NOMATCH` / `NOFILE` / `WRITEFAIL`。
   - `maccms-site-guard.sh` 用主 App 运行时 PHP CLI 执行该资产，成功时输出 `SITE-GUARD-AJAX-DATE-FIXED`；`MaccmsSiteGuard.heal` 计入变更并在体检给出中文记录。
   - **V2055A 真机验证（手工应用同类 patch 并重载 php-fpm 后）**：
     - `/index.php/ajax/data?mid=1&limit=2` → **200**（34206 B，JSON `code:1, total:118763, pagecount:11877`）
     - `/` → 200 / 84341 B
     - `/index.php/vod/search.html?wd=test` → 200 / 16844 B
     - `/admin.php` → 200 / 102 B
     - `app_debug` 已恢复 `false` 并再次确认 ajax 200。
   - 证据：`artifacts/3.5.145-real/V2055A-Ajax-before.php`、`V2055A-Ajax-fixed.php`、`V2055A-common-before.php`、`V2055A-common-fixed.php`、`V2055A-config.bak.php`。
   - 说明：现场手工 patch 与主 App 资产逻辑一致；主包内自动执行路径由本地 fixture + 代码走查覆盖，**2020ba9a 真机自动 heal 链路因设备离线待上线补测**。

## 二、接收端 1.0.16（vc 17）

- **「运行自检」卡片（首页/设置）**：汇总并逐项中文显示 `后台弹出 / 上层显示`、`电池优化白名单`、`通知权限`、`前台服务 / 播放器状态 / 会话`、`当前 IP`、`SSDP 状态`；每项附中文说明，可一键跳系统设置/厂商设置。
- **诊断导出增强**：导出文件包含权限状态（`canDrawOverlays`/`notificationsEnabled`/`ignoringBatteryOptimizations`）、`playerVisible`、会话状态、前台服务 Playback/FileSink 状态、当前 IP/SSDP、**播放错误历史**（`errorHistory`）等；1.0.15 已建的目录 `Android/data/com.agentos.castreceiver/files/diag/` 保持兼容。
- **保留 1.0.15 能力**：后台弹出权限未授权首页显著中文引导卡、三选项中文跳转对话框、全屏 Intent 恢复、异步有界日志轮转；新增 vivo/国产 ROM 后台冻结中文说明与「先打开 AgentOS 投屏」提示。
- **真机自检验证**：
  - d803（已授权）：首页摘要 `后台弹出✓ · 保活✓ · 通知✓ · 前台✓ · IP 192.168.0.3 · SSDP ✓`；自检 5 项；导出 `cast-receiver-diag-20261230-224741.log`，含 `canDrawOverlays=true`、`ignoringBatteryOptimizations=true`、`session=NO_MEDIA_PRESENT`、`fileSink=on queued=0`、`lastError=-`、`errorHistory:-`。
  - 平板 A3FEUN（未授权）：首页显示「⚠ 后台弹出界面未授权（点此去授权）」「⚠ 后台可能被系统冻结」；自检摘要 `后台弹出✗ · 保活✗ · 通知✓ · 前台✓ · IP 192.168.0.142 · SSDP ✓`；8 行完整对话框；点第 1 项→中文三选项→打开系统上层显示页；直接返回未授权时首页卡与 `后台弹出✗` 保留，**不误报**。
  - 未完成/环境限制：平板 Honors `SYSTEM_ALERT_WINDOW` 不能通过 `adb appops` 改为 allow，**未拍得「平板授权后后台投屏自动显示」**；V2055A 首页仍显示未授权引导卡（自检卡位于折叠/滚动区，未单独点开导出）。

## 三、真机回归结果（3.5.145 / 接收端 1.0.16，测试期间媒体音量 0/静音）

### 1. 安装与哈希
- 接收端 1.0.16 已装 4 台在线设备：**d803a8e7、V2055A(192.168.0.141:5555)、平板 A3FEUN4104H03842、X500(ZSSWOR59U8TCSKNF 仅装接收端，未动 vmprobe)**；均 `versionCode=17 / versionName=1.0.16`。
  - 宿主 APK：`artifacts/castreceiver-1.0.16/AgentOS-CastReceiver-1.0.16.apk`，7,042,796 B，SHA-256 `B957DFB8426302D807B9BF53B02AE9D1E5F8B1DF67C630F146B100693EAB2AE3`，MD5 `6352C4B8A981D6F1B568633180C62C99`；前三台 `base.apk` sha256 与宿主一致，X500 无 sha256sum 仅 md5 一致。
- 主 App 3.5.145/436：已装平板、d803、V2055A；平板荣耀安装确认页手工点 checkbox（[241,2051][1358,2142] 中点 800,2096）→ 继续安装（800,2334）→ 完成（800,2470）。**首轮 3.5.145 构建不含 ajax-date fix；最终 clean 重建（192,179,785 B / SHA-256 `933a1d81…4322f93`）已重装 d803 与 V2055A（vivo 确认页点「继续安装」），两台 `base.apk` SHA-256 均与宿主一致；平板在重建后掉线待重装，2020 离线。**

### 2. 接收端 E2E / 字幕 / 队列 / 面板
- 控制点 E2E 86 项：**X500 86P/0F/0W、d803 86P/0F/0W、V2055A 86P/0F/0W**（`artifacts/3.5.145-real/X500-e2e`、`d803-e2e`、`V2055A-e2e`）。
- 字幕专项 16 项：**X500 16/16、d803 16/16、V2055A 16/16 matched**（`X500-sub`、`d803-sub`、`V2055A-sub`）。
- 队列/OSD/待处理 Seek（`queue_probe.py`）：d803 与 V2055A 均 **11/11 PASS**：`SetAVTransportURI` 200→PLAYING、`SetNextAVTransportURI` 200、`GetMediaInfo NextURI` 回显 B、`GetAgentOSNextStatus` 200、`Next` 200 后继续 PLAYING 且 CurrentURI 为 B、`Seek REL_TIME 0:00:12` 紧邻 Play 立即下发最终 `RelTime 0:00:14`；d803 截图 `d803-queue/queue-osd.png` 目视「下一项已就绪 QueueB Next」OSD 且静音。
- 轨道面板/跨源偏好（`panel_probe.py`）：**V2055A、X500** 证据正常（`音轨 / 字幕`、`● und`、`字幕：关闭`、`● track 0`、A/B/C source 恢复）；**d803 面板按键项未通过**：`d803-panel2` 抓到焦点为主 App 首页（`A-panel-open` 未见面板），属于设备焦点/拉起异常，记录为遗留并保留夜间清单。

### 3. 主 App / 续播 / 队列
- 平板服务商店「安装任务 · 4 项」：phpSysInfo、dufs 已完成；苹果CMS 由「已中断 · 可重试」点重试后进入「安装中 3%」，汇总安装中 1/已完成 3、未安装 71；**未等完最终结果**，`artifacts/3.5.145-real/tablet-store.png` 为过程证据。
- LanPortal 续播（`resume_recheck_3dev.py`）：d803 page-js PASS；d803→V2055A 的 immediate/landed/history/replay-immediate/replay-landed **6 项 PASS**（`resumedFromMs=15000`、`pos=15000`）；平板 8086 超时、V2055A 8086 连接被拒导致 tablet/V2055A page-js 及涉及两机的 source 4 项 FAIL（服务未起来，非续播代码失败）；d803 8087 `/` 正常。
- **未完成**：3.5.139 切 Tab 保活、3.5.140 迷你条/断线重连、3.5.142 回本地续接的 WebView UI 项；四机跨机互投矩阵；接收端网络重试/断网恢复与错误历史非空导出；d803 其余面板按键；Big5 清晰帧。

### 4. 设备在线情况
- 本阶段在线：`ZSSWOR59U8TCSKNF`（X500）、`d803a8e7`、`192.168.0.141:5555`（V2055A）。
- 平板 `A3FEUN4104H03842` 在构建后段掉线；`2020ba9a`（192.168.0.7 / USB）离线；按约定不空等，上线后补装最终包并补测 maccms 表修复/ajxt 200、3.5.141 后台自动下一集、3.5.139/140 项。

## 四、产物与校验

- 主 App APK：`artifacts/3.5.145-main/AgentOS-3.5.145-debug.apk`（`D:\work\virtual\build-35145\app\outputs\apk\debug\app-debug.apk` 副本），`192,179,785` B，SHA-256 `933a1d81c464d8dfdc6c514798ae06089555d62d5b43dab570f4446c64322f93`，`aapt` 436/3.5.145。
- 分卷：`artifacts/3.5.145-main/release/` 下 `AgentOS-3.5.145-debug.manifest.json` + `part0..11`，逐卷 SHA-256 见 `SHA256SUMS.txt`，已逐卷回读拼接校验与整包一致。
- 接收端 APK：`artifacts/castreceiver-1.0.16/AgentOS-CastReceiver-1.0.16.apk`，7,042,796 B，SHA-256 `B957DFB8426302D807B9BF53B02AE9D1E5F8B1DF67C630F146B100693EAB2AE3`。
- 发布：主仓 `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.145`（13 附件）；接收端 `https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.16`（APK + `SHA256SUMS.txt`）。

## 五、遗留夜间清单（不顺延完成不谎报）
1. 2020ba9a 上线：装 3.5.145/436 + 接收端 1.0.16；maccms 索引表 CHECK/REPAIR/安全重建与 `SITE-GUARD-AJAX-DATE-FIXED` 自动链路真机实测、体检报告「索引表健康」截图；ajax 200；3.5.141 后台自动下一集；3.5.139/140/142。
2. 平板上线：最终 3.5.145/436 重装；安装队列 4 模板完整跑完与商店不闪烁多次采样；授权后后台投屏实拍（需系统设置手工打开）。
3. d803：面板按键/焦点拉起问题复测（需确保仅接收端在前台）；断网重试/待处理 Seek 网络重连场景；Big5 帧；错误历史非空诊断。
4. 平板/V2055A：LanPortal 8086/8446 拉起后补 resume_recheck 全项。
5. 主 App 3.5.139 切 Tab 保活、3.5.140 迷你条/重连、3.5.142 回本地续接 WebView UI；四机跨机矩阵（视频/音频/图片/字幕/连播/续播/离开页面保活/新投屏替换/停止）。
