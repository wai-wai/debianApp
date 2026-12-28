# debian-app 3.5.122（versionCode 413）

## 本版重点：LanPortal 共享文件夹图片多选幻灯片/轮播投屏

### 1. 主 App 代码（仅改 `LanPortal.java`，接收端无改动）

#### 1.1 图片轮播投屏（目录页 + 预览页）

- 目录页新增「图片轮播投屏」按钮：勾选多张图片后跳转 `/files/preview?path=<首张>&slide=<路径\n路径>`，路径列表用换行分隔；图片类型限定 `png / jpg / jpeg / gif / webp / bmp`，多选最多 **60 张**（超出截断前 60）。
- 预览页新增图片轮播设置与控件：
  - 同目录/勾选集合内图片多选，轮播间隔可选 **3 / 5 / 8 / 10 / 15 秒/张**；
  - 上一张 / 暂停轮播 / 继续轮播 / 下一张 控件；
  - 复用现有 `/api/cast/start`、`/api/cast/stop` 与既有 `/api/cast/*` 接口，与原单图投屏、视频播放列表投屏/自动连播逻辑完全兼容；
  - GIF 保留原动画适配；暂停轮播时切图不恢复自动播放，切完保持暂停态。
- 视频播放列表投屏/自动连播（3.5.120）逻辑保持不变；接收端沿用 `castreceiver-v1.0.4`，本轮未改。
- 实现位置：`LanPortal.java` 目录页 `startSlides()` 选图拼路由、预览页轮播状态机（`slideCtl / slideInfo / pauseBtn`、`playlistIndex` 轮播序号），图片仍走 `kind=image` 与既有图片 mime 判定。

### 2. 验证（AVD 无头浏览器 + 真机 LanPortal API + 四机安装校验）

#### 2.1 AVD 幻灯片轮播实测（emulator-5554，3.5.122，无头 Edge CDP 9444 真页）

- 证据日志：`artifacts/3.5.121-real/slideshow-35122-test.log`；页面快照 `artifacts/3.5.121-real/_emul-dir-35122.html`、`_emul-preview-35122.html`。
- 目录/预览页均含新控件；自动发现「AgentOS 投屏（10.0.2.15）」；2 张图片（`pic1.jpg`、`anim.gif`）每 **3 秒**自动切换：`pic1.jpg` → `anim.gif`；暂停轮播后下一张/上一张均复用 API 切图并保持暂停；停止后 `status inactive / lastEnd.reason=stopped`。
- 状态字段：轮播中 `currentKind=image`、`mime=image/jpeg|image/gif`、`playlistIndex` 指向轮播序号；`lastEnd=null` 直至停止。

#### 2.2 真机 LanPortal API 实测（发送端 `KBUSQGGE998HH6R4` → 接收端 `d803a8e7` 1.0.4）

- 证据日志：`artifacts/3.5.121-real/regression-cast-real.txt`；图片截图：`artifacts/3.5.121-real/d803-cast-pic1.png`。
- 视频：`ep1.mp4` 自然播完 `lastEnd.reason=completed`；`ep2.mp4` 暂停（`PAUSED_PLAYBACK`）→ 继续（`PLAYING`）→ `seek posMs=3000`（状态 `3000/6000`）→ 音量 5 → 静音 → 停止（`lastEnd.reason=stopped`）。
- 图片：`pic1.jpg`（`kind=image`、`mime=image/jpeg`）与 `anim.gif`（`mime=image/gif`）均投屏成功，`state=PLAYING`。
- 设备发现：`/api/cast/devices?refresh=1` 四设备发现成功（`AgentOS-HEY2 / V1986A / X21A / PC-Mock-DMR`）。

#### 2.3 四机界面模拟安装最终包校验

- `2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`（荣耀密码页输入 `250601` 后自动提交）、`d803a8e7` 均安装最终包，`versionCode=413 / versionName=3.5.122`，设备 `base.apk` SHA-256 均等于本包 `bcad7ad5…`；安装输出目录 `artifacts/3.5.122-real/install/`。
- 新设备 `95897164690050H` 本轮离线，未参与安装与回归。

#### 2.4 KBUS maccms 根路径空 body 200 排查结论（非 App/守卫代码问题）

- 现象：KBUS 上 maccms 根路径返回空 body 200；排查为该机 **php-fpm 未运行**（`127.0.0.1:9000` 无监听、无 php-fpm 进程），nginx 与 mariadb 正常，守卫 302 规则生效（`/user/index` 302）。
- 结论：属该机 maccms PHP-FPM 服务未拉起的服务运行态问题，本轮**未改代码**；后续需在服务商店重启 maccms/PHP 服务后复测根路径与详情页。

#### 2.5 3.5.121 回归补齐（随本轮四机一并复核）

- 四机安装/版本/哈希、KBUS→d803 投屏控制/图片/GIF/自然完成、SSDP 四设备发现（A3FEUN 1.38s 等）通过。
- 未补项：`958` 离线；A3FEUN 接收端仅确认应用存在，未做发送端全链路；投屏列表自动连播仅 AVD 回归（3.5.120 已有 AVD 证据），真机未补。

### 3. 构建与发版（已完成）

- clean 构建产物：`build-35122/app/outputs/apk/debug/app-debug.apk`，`versionCode=413 / versionName=3.5.122`，`192,028,805 B`，SHA-256 `bcad7ad5bc1e05732febb57470c419b2b2dc74a84ffbf0475a5779698fb2fa90`；clean 日志 `artifacts/3.5.122-real/build-35122-clean.log`（BUILD SUCCESSFUL in 32s）。
- 分卷：`artifacts/apk-parts-3.5.122/`（12 卷 16MB + 尾部 7,479,429 B + `apk-manifest.json`）；分卷脚本 `artifacts/_split_35122.py`，本地重组校验 `recombine 192028805 True`；匿名下载校验脚本 `artifacts/_verify_35122.py`（上传 Release 后跑）。
- 分卷清单（`apk-manifest.json`）：

| 卷 | 大小（B） | SHA-256 |
| --- | --- | --- |
| apk.part0 | 16,777,216 | `58ce1578bff20a9bb7691716c1cbc6c9a764719af1c36c61b011301fe4bf397e` |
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
| apk.part11 | 7,479,429 | `1a70001a63126d0b725df87366db1c0890afb46fb20bd779ea0d8984ac42c008` |

- **Gitee Release 已完成**：Release id `1533531` / tag `v3.5.122`（`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.122`），附件 13 个：`apk-manifest.json` + `apk.part0`~`apk.part11`；`artifacts/_verify_35122.py` 匿名逐卷 SHA-256 与整包重组校验通过（`all_ok True`，total 192,028,805 B）；已清理 `v3.5.121` 旧 13 个 APK 分卷附件（Release 说明/tag 保留，本地 `artifacts/apk-parts-3.5.121/` 备份保留）。
- `dist/app-update.json` 已回填到 413 / 3.5.122（`apkUrl` 指向 `releases/tag/v3.5.122`）；源码、分卷与文档已 `commit` / `tag v3.5.122` / `push`。

### 4. 限制与待办

- 图片轮播最多 60 张/轮播；轮播间隔档位 3/5/8/10/15 秒；GIF 在接收端按既有图片投屏链路适配原动画。
- 真机图片轮播全链路（多图自动切、暂停/切图保持暂停、上一张/下一张）目前 AVD 已验证，真机轮播场景待补；视频列表自动连播真机未补。
- `95897164690050H` 离线；A3FEUN 接收端未做发送端全链路；KBUS maccms 需重启 PHP-FPM 后复测根路径。
- 五号机 `2020ba9a` 3.5.111~3.5.122 其余真机回归待设备上线，按 `tools/night-regression-3.5.122.md/.ps1` 补测。
- 文档回填：`README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`、`tools/night-regression-3.5.122.md/.ps1`、本文件。
