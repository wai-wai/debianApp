# debian-app 3.5.123（versionCode 414）

## 本版重点：修复平板（A3FEUN4104H03842 / HEY2-W09）进入服务商店「无响应」ANR

### 1. 现场取证（重启/清理前保留）

- 证据目录：`artifacts/anr-3.5.122-20261228/`（`dropbox_data_app_anr.txt`、`dropbox_data_app_anr_after_repro.txt`、`lastanr.txt`、`lastanr_after_repro.txt`、`lastanr_2334_full.txt`、`activity_top_full.txt`、`ps.txt`、`logcat_all.txt`、`window_activity_top.txt`、`activity_anrinfo.txt`、`screen.png`、`after-anr-2334.png`、`unlock2.png`、`launch35122-2332.png`、`app.log`）。
- 23:27 初始截图全黑，`dumpsys window` 显示 `mState=OFF`、NotificationShade 覆盖锁屏，确认当时不是当前 ANR 现场；用 `svc power stayon true`、`input keyevent 224` 唤醒并解锁后继续取证。
- 旧 `data_app_anr`（21:11:27，`com.agentos.vmprobe` 3.5.120）：`Input dispatching timed out` 5s；主线程长时间卡在 `TextView.makeSingleLayout / BoringLayout / TextLayoutHelper$Builder.setText` → 多层 `LinearLayout.measureVertical / measureHorizontal` / `ScrollView` 测量，约 14.6s user CPU、RSS 200MB。
- 3.5.122 上复现：23:33 进入「服务商店」即卡顿 15s+；23:34:14 产生新 ANR：
  `Input dispatching timed out (108ed16 com.agentos.vmprobe/com.agentos.vmprobe.MainActivity ... Waited 5000ms for MotionEvent ... 23:34:14.274)`；
  主线程堆栈同样停在 `Paint.nGetRunAdvanceSaveMeasuredData / TextLine.measureRun / BoringLayout.isBoring / TextView.onMeasure` + 多层 `LinearLayout.forceUniformWidth / measureVertical / measureHorizontal`；当时 vmprobe 主线程 100% CPU、整机 CPU 约 22%。
- 根因：3.5.120/3.5.122 的「服务商店」用垂直 `ScrollView` 一次性同步构建全部 77 个模板卡片，每张卡片由多层带权 `LinearLayout` 嵌套并在主线程完成文本/布局测量，进入页面即长时间阻塞主线程，触发 Input dispatching timeout ANR。与应用内投屏/CastService、系统安装器无关。

### 2. 修复

- 仅改 `app/src/main/java/com/agentos/vmprobe/MainActivity.java`：
  - `storeListSv`（ScrollView）替换为 `storeListLv`（`android.widget.ListView`）；
  - `renderStore` 保存/恢复 ListView `firstVisiblePosition` 与首行 top；
  - `buildStoreList` 改为 `BaseAdapter` 行模型 `StoreRow`（kind 0 分组标题 / 1 卡片行 / 2 空状态），只构建屏幕可见行，滚动复用；卡片仍使用 `buildStoreCard`/`storeCardLp`，双列行两卡等宽；
  - 搜索/筛选/宽屏右侧详情面板逻辑保持不变。
- `app/build.gradle.kts`：versionCode 414 / versionName 3.5.123；构建脚本 `artifacts/_build35123.gradle` 指向 `build-35123`。

### 3. 构建与安装校验

- clean 构建日志：`artifacts/3.5.123-real/build-35123-clean.log`；产物 `build-35123/app/outputs/apk/debug/app-debug.apk`，`192,028,805 B`，SHA-256 `0ac98c75ed608577b7c9be3bcdb035e39ae3dd51b8d06e54b0300fb352257e64`。
- 四机 UI 模拟点击安装最终包：`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`（荣耀风险确认 CheckBox + 密码页输入 `250601`）、`d803a8e7` 全部 `versionCode=414 / versionName=3.5.123`，设备 `base.apk` SHA-256 均为 `0ac98c75ed608577b7c9be3bcdb035e39ae3dd51b8d06e54b0300fb352257e64`；安装日志 `artifacts/3.5.123-real/install/`。`95897164690050H` 本轮仍离线未参与。
- A3FEUN clean 3.5.123 复测：冷启动 `Displayed +4s250ms`；点击「服务商店」1.2s 内完成渲染（截图 `artifacts/3.5.123-real/tablet-35123-store.png` / `store-08123.png`），滚动、卡片点击、确认安装弹窗、右侧详情面板正常；`dumpsys activity lastanr` 仍为 23:34:14 旧记录，无新 ANR。

### 4. 随版真机回归补齐

- **KBUS maccms 根路径复测**：KBUS 当前 3.5.123，`127.0.0.1:9000` 与 `0.0.0.0:8091` 均在监听；`curl http://192.168.0.145:8091/` 返回 HTTP 200 / 89938 B / `text/html; charset=utf-8`，`title=影视站`，`/user/index` 返回 302；证据 `artifacts/3.5.123-real/kbus-maccms-home.html`。说明 PHP-FPM 已由应用/系统自动拉起或已恢复，无需 App 代码改动。
- **2020ba9a LanPortal 超时复查**：实际端口为 `8089`（`shared_prefs/lan_portal.xml` `port=8089`、`pwd=bBS2Ep8Ewv9f`、`enabled=true`；旧假设 8087 无监听），卸载/重装后以实际 pref 端口为准；`curl -u agentos:bBS2Ep8Ewv9f http://192.168.0.142:8089/` 返回 200 / 47183 B / 0.86s，不再超时，无代码缺陷证据。
- **A3FEUN 接收端全链路（发送端 2020ba9a LanPortal 8089 → AgentOS-HEY2 1.0.4）**：`pic1.jpg`、`anim.gif`、`ep1.mp4`/`ep2.mp4` 全部 `PLAYING`；截图 `cast-A3FEUN-pic1.png`、`cast-A3FEUN-anim.png`、`cast-A3FEUN-video.png`（`PlayerActivity` 全屏 00:02/00:06）。
- **3.5.122 图片多图轮播真机（无头 Edge CDP 9445 真页）**：`reg35123/pic1.jpg` + `reg35123/anim.gif` 2 张、3 秒间隔；`pic1.jpg`→`anim.gif` 自动切换；暂停轮播后下一张/上一张正常切换并保持暂停；停止后 `lastEnd.reason=stopped`。日志 `artifacts/3.5.123-real/slideshow-real-35123.log`，截图 `ss-real-*.png`。
- **3.5.120 视频列表自动连播真机**：同目录 `ep1.mp4`、`ep2.mp4`，`ep1` 自然播完 `lastEnd.reason=completed`；预览页自动跳转 `ep2.mp4`（`castAuto=1`）并自动开始投屏，状态 `PLAYING`；日志 `artifacts/3.5.123-real/autonext-real-35123.log`，截图 `autonext-real-ep1-page.png`、`autonext-real-ep2-page.png`。
- 测试环境说明：PC 侧 `mock_dmr.py` 立即应答 `M-SEARCH` 时，`DlnaSender.discover` 3.5.121 引入的「拿到首个应答即早停」会提前结束扫描，导致只看到 `PC-Mock-DMR`；临时停止 mock 后正常发现 `AgentOS-HEY2 / V1986A / X21A`。该发现早停属后续版本待优化项（不阻塞本版 ANR 修复与单接收端投屏验证）。

### 5. 构建与发版（已完成）

- 分卷：`artifacts/apk-parts-3.5.123/`（12 卷 16MB + 尾部 7,479,429 B + `apk-manifest.json`）；分卷脚本 `artifacts/_split_35123.py`，本地重组校验 `recombine 192028805 True`；匿名下载校验脚本 `artifacts/_verify_35123.py`（上传 Release 后跑）。
- 分卷清单（`apk-manifest.json`）：

| 卷 | 大小（B） | SHA-256 |
| --- | --- | --- |
| apk.part0 | 16,777,216 | `c9cfc4632d5adac796010a1ba0600fac2fa2a1d275d7d7eaa539f42f00965f51` |
| apk.part1 | 16,777,216 | `55132e8b69d5a8f94f0af6c57d0f30183e77a8e7224ad98aaf740b75e12d7706` |
| apk.part2 | 16,777,216 | `decd7ad6277adbc36dd320256ec24341a50e017ba198c44d7971b11b114e7930` |
| apk.part3 | 16,777,216 | `6d429257419733f641a574b2e3effc22af5ac18a7561428803ed1fdfbbb8fb72` |
| apk.part4 | 16,777,216 | `3b1a20bb12db1f2530b624047ff46249a4a79d4bde084999d4eb9f0127dbc6ff` |
| apk.part5 | 16,777,216 | `9c0cede8561a8ef8be6bcd4ce5ae1f9b5bcb8c8e58d04f12bcfe0e98eb6d4685` |
| apk.part6 | 16,777,216 | `6053eac590edd840303a62071e63a53b099c07e3c9814419d2cb233c796ccf7a` |
| apk.part7 | 16,777,216 | `75c43277c95cc6ff5fad68ef574b41670651440b6ee61349c07c8361979ac8f4` |
| apk.part8 | 16,777,216 | `10fa4baadbf8e4411f0d505d57c320e1168313df445696d78edde2f8a7608586` |
| apk.part9 | 16,777,216 | `25bc8d35ca8ef326cf64066a284470fba5b379715d3578da862d8081f11388d2` |
| apk.part10 | 16,777,216 | `fcdb74a2ff176715e281932fec836d5841f7ee0f3eacb39576605ed2653749ed` |
| apk.part11 | 7,479,429 | `255c1165e5eab5a98c420dc0edd221b472a5d43412771d541d22f1940e557a8e` |

- **Gitee Release 已完成**：Release id `1533771` / tag `v3.5.123`（`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.123`），附件 13 个：`apk-manifest.json` + `apk.part0`~`apk.part11`；`artifacts/_verify_35123.py` 匿名逐卷 SHA-256 与整包重组校验通过（`all_ok True`，total 192,028,805 B）；已清理 `v3.5.122` 旧 13 个 APK 分卷附件（Release 说明/tag 保留，本地 `artifacts/apk-parts-3.5.122/` 备份保留）。
- `dist/app-update.json`、`README.md`、`tools/roadmap-remaining.md`、`tools/night-regression-3.5.123.md` 同步回填；代码提交 `7b9b951`（文档回填后随本文件再次提交）/ tag `v3.5.123` / push 已推送。

### 6. 限制与待办

- `95897164690050H` 本轮离线，未安装/未参与回归，上线后可补装 3.5.123。
- `DlnaSender.discover` 多设备场景下「首个应答早停」会漏掉应答较慢的接收端（本轮测试因 PC Mock DMR 立即应答暴露）；可后续改为固定扫描完整窗口/收集全部应答后统一过滤。
- 其余 3.5.111~3.5.121 积累的五号机真机回归项按 `tools/night-regression-3.5.123.md` 保留待补；A3FEUN 服务商店 ANR 修复已真机回归。