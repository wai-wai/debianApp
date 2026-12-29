# debian-app 3.5.124（versionCode 415）

## 本版重点：修复 3.5.121 引入的 SSDP 发现早停回归

### 1. 问题

- `DlnaSender.discover` 的 `scanOne` 在首轮 550ms 内收到任一 M-SEARCH 应答后就提前结束扫描，且 `SocketTimeoutException` 直接跳出收包循环。
- 当同一局域网内存在立即应答设备（如测试用 `PC-Mock-DMR`）时，扫描在首个应答后即结束，漏掉按 UPnP `MX:1` 随机延迟 0~1000ms 才应答的真实接收端（如 `AgentOS 投屏`）。
- 3.5.122 旧包在 AVD（`emulator-5554`，LanPortal 8086，`PC-Mock-DMR` + `AgentOS 投屏 1.0.4` 同时在线）上 `GET /api/cast/devices?refresh=1` 仅返回 `PC-Mock-DMR`，同机 `AgentOS 投屏` 被漏掉，问题可稳定观察。

### 2. 修复（`DlnaSender.java`）

- 新增 `SSDP_COLLECT_WINDOW_MS = 1500`、`SSDP_RETRY_AFTER_MS = 500`。
- `scanOne` 改为固定收集窗口：
  - 进入扫描立即发首个 M-SEARCH，500ms 后补发一次（容忍丢包）；
  - 窗口内持续 `receive`，`SocketTimeoutException` 只表示当前 250ms 无新包，继续等到窗口结束；
  - 收到任何应答都不提前结束，直到 1500ms 截止才返回全部 `LOCATION`；
  - 保留原虚拟网卡过滤/降级与两轮逻辑，目标局域网接口单次扫描约 1.5s，整体发现仍 < 3s。
- 每条 SSDP 应答打印 `ssdp reply from <ip>:<port> loc=<location>`，每网卡结束打印 `ssdp scan done on ...: sent=2 replies=... newLocations=... windowMs=1500`，便于真机/测试排查。
- 设备描述拉取 `fetchDescription` 增加一次 150ms 重试，避免瞬时 `ProtocolException` 导致已收到的设备在 desc 解析阶段丢失（日志 `desc failed ... attempt=1/2`）。
- `app/build.gradle.kts`：versionCode 415 / versionName 3.5.124；构建脚本 `artifacts/_build35124.gradle` 指向 `build-35124`。

### 3. 验证（AVD 多设备，真机待晚上补）

- AVD `emulator-5554`（Android 15）同时运行 `PC-Mock-DMR`（`192.168.0.63:49170`）和 `AgentOS 投屏 1.0.4`（`10.0.2.15:49152`）。
- 3.5.124 连续 8 次 `GET /api/cast/devices?refresh=1` **8/8 同时返回两台设备**（`PC-Mock-DMR` + `AgentOS 投屏`），耗时 1686~2775ms。
- logcat 多次看到接收端应答晚于 mock 180~890ms 仍被完整收集；如 `22:59:46.212` mock → `22:59:47.055` receiver（843ms 后），`22:59:47.866` scan 结束，返回 2 台。
- 证据：`artifacts/3.5.124-real/ssdp-fix-evidence.md`、`artifacts/3.5.124-real/ssdp-multidevice-emulator.log`。
- 真机多设备发现（PC-Mock-DMR + V1986A/X21A 等真机 1.0.4）、三台手机 + 平板 UI 安装校验与投屏/轮播/连播/maccms 回归，因本轮物理设备离线，统一列入 `tools/night-regression-3.5.124.md` 晚上补测，不提前声称通过。

### 4. 构建与分卷

- clean 离线构建日志：`artifacts/3.5.124-real/build-35124-clean.log`；产物 `build-35124/app/outputs/apk/debug/app-debug.apk`，`192,028,805 B`，SHA-256 `272dcf3664252b5d139c0486d510de589e97878774f269c5442cbab51880a5f9`。
- 分卷：`artifacts/apk-parts-3.5.124/`（`apk-manifest.json` + `apk.part0`~`apk.part11`，12 卷 16MB + 尾部 7,479,429 B）；分卷脚本 `artifacts/_split_35124.py`，本地重组校验 `recombine 192028805 True`。
- 校验脚本 `artifacts/_verify_35124.py`（匿名逐卷 SHA-256 + 整包重组）。

| 卷 | 大小（B） | SHA-256 |
| --- | --- | --- |
| apk.part0 | 16,777,216 | `264d80719654015cc3d4e11f02b545f7a343dc35c1e5c4e103c2f10972698cb7` |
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
| apk.part11 | 7,479,429 | `4669c756387c182b561d1f72ee3ac9b6655c9519615ff344e8365783d49d72ea` |

### 5. 发版（已完成）

- **Gitee Release 已完成**：Release id `1534570` / tag `v3.5.124`（`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.124`），13 个附件（`apk-manifest.json` + `apk.part0`~`apk.part11`）已上传；`_verify_35124.py` 匿名逐卷 SHA-256 与整包重组校验通过（`all_ok True`，total 192,028,805 B）；发版时已清理 `v3.5.123` 旧 13 个 APK 分卷附件（Release 说明/tag 与本地备份保留）。**3.5.125 发版后已清理 v3.5.124 的 13 个旧 APK 分卷附件**（Release 说明/tag 保留，本地备份 `artifacts/apk-parts-3.5.124/`、`build-35124/` 保留）。
- 已同步回填 `dist/app-update.json`、`README.md`、`tools/roadmap-remaining.md`、`tools/night-regression-3.5.124.md`，代码+文档 commit/tag/push（`a678b6d` + 文档收尾提交）；3.5.125 发版后真机待补项统一切到合并清单 `tools/night-regression-3.5.125.md`。

### 6. 真机待补（晚上统一执行）

- 见 `tools/night-regression-3.5.124.md`：四机 UI 模拟安装校验、真机多设备同时发现（PC-Mock-DMR + V1986A/X21A/HEY2）、投屏起播/暂停/停止、图片轮播、视频连播、maccms 会员页回归；`95897164690050H` 上线后补装。