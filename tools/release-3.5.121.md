# debian-app 3.5.121（versionCode 412）

## 本版重点：maccms 影视站去会员入口/会员页面幂等自愈 + A3FEUN SSDP 发现超时修复

### 1. 主 App 代码

#### 1.1 maccms 站点守卫（`MaccmsSiteGuard`）

- 新增 `MaccmsSiteGuard.java` 与资产 `assets/tpl/maccms-site-guard.{js,css,sql,sh}`：直接读写 rootfs `/opt/maccms10` 下模板与脚本，文件写入全部幂等（内容相同不写），修改前保留 `.bak-agentos-guard` 备份；覆盖 `template/*` 各套皮肤以及 `static / static_new` 下可能存在的 `bottom-nav.js`。
- 真机复现根因：片库导入脚本 `DROP DATABASE maccms10` 整库重建后只保留 `mac_admin`，`mac_group` 为空；`mycj` 模板 `type-grant.sql` 只有 `UPDATE`、没有 `INSERT`，游客用户组不存在 → maccms `check_user_popedom()` 拒绝所有详情/分类页并自动跳到 `/index.php/user/index`（会员中心），页面表现为「请升级会员 / 没有权限访问此数据」。
- 自愈入口（均为幂等重跑）：
  - `MainActivity`：App 启动 `heal("startup")` + 后台重试 `startup-retry*`；maccms 安装完成 `heal("install")`；片库导入前 `heal("vod-import-pre")`、导入后 `heal("vod-import")`；服务详情「站点守卫」卡片手动「修复网站」`heal("manual")`。
  - `SiteView`：打开影视站 `heal("startup" 等触发源)`，清缓存后重载/回首页；工具栏「修复网站」`heal("siteview-toolbar")` 并回首页。
  - 脚本 `maccms-site-guard.sh` 等待 DB/nginx 就绪后执行，启动后后台重试；`agentos-site-guard.sql` 幂等补齐 `mac_group` 用户组（group_id 1/2/3）与分类授权；`mycj` 模板 zip 的 `type-grant.sql` 补 `INSERT mac_group`。
- 模板/缓存处理：
  - 去掉分享邀请面板（invite-vip-note / VIP 限时特惠）、消息中心铃铛、充值/升级弹窗、权限升级闸门的 include 与渲染残留。
  - `bottom-nav.js` 中生成「会员」tab 的 push 被移除，CSS/JS 兜底隐藏。
  - 注入 `agentos-site-guard.css` 与 `agentos-site-guard.js`（带版本戳 `?v=2026122802`）；前端守卫脚本作为最后一道保险，换皮肤/重装/缓存回退时仍兜底清掉会员入口与弹窗。
  - 清 PHP 模板/模型缓存，避免旧会员入口 HTML 继续命中缓存。
- nginx 路由：`maccms-shared.conf` 模板源内嵌 `location ~* ^/(index\.php/)?user(/|$) { return 302 /; }`，会员/登录/充值/邀请页统一回首页；规则放在共享模板源（https-toggle on / 模板重装会从本文件重新拷贝覆盖），不在活性配置里只改一处。
- 修复 include 路径占位符；`MainActivity` 服务详情新增站点守卫卡片（状态摘要 `maccmsSiteGuardText` + 手动「修复网站」按钮）。

#### 1.2 SSDP 发现超时修复（A3FEUN 真机）

- `DlnaSender.java`：
  - 网卡过滤：优先只在真正连局的网卡（Wi-Fi/热点/以太网，`ifScore(li.nif.getName()) >= 30`）发 SSDP，`rmnet/dummy/tun` 等低分虚拟网卡进 fallback；真机（A3FEUN）上这些接口原先各等满 3×650ms，整轮扫描拖到 5.7s，`LanCastBridge` 3s 就返回空列表。
  - 早停：单网卡最多两轮（首轮 550ms、次轮 500ms），首轮拿到任何应答就不再补发，整体扫描控制在 ~1.1s 内。
- `LanCastBridge.java`：`DISCOVER_WAIT_MS` 3000→5000ms，给慢速真机留出发现窗口。
- 接收端本轮无改动，沿用 `castreceiver-v1.0.4`（Release 1531110）。

### 2. 验证（真机故障复现 + 三条自愈路径恢复）

- 故障复现：真机删除 `mac_group` + 清缓存后打开详情页，复现「请升级会员 / 跳到会员中心」。
- 自愈恢复（三条路径均恢复详情页 200 正常）：
  1. 站点打开自动修复：`SiteView` 触发守卫，清缓存重载后详情页正常。
  2. 服务详情「修复网站」手动修复：`MainActivity` 卡片按钮 → `heal("manual")`，详情页正常。
  3. App 启动自愈：重启 App 后 `heal("startup")` + 后台重试，详情页正常。
- 真机逐页回归（`2020ba9a` SiteView + HTTP）：首页底部仅「首页/电影/短剧」无会员 tab、无通知铃铛/用户入口；详情「天才厨人」正常、点「分享」无邀请/VIP 面板；点「立即播放」进入播放页无升级/充值/会员中心；分类、搜索页无会员残留；直接访问 `/index.php/user/index.html`、`/user/index`、`/index.php/user/notify.html`、`/index.php/user/plays.html` 均 302 回首页。
- 四机并行安装（界面模拟点击「继续安装/完成」）：`2020ba9a`、`KBUSQGGE998HH6R4`、`A3FEUN4104H03842`、`d803a8e7` 均显示 `versionCode=412 / versionName=3.5.121`，设备 `/data/app/.../base.apk` SHA-256 与本包一致。
- SSDP 实测（最终 clean 包）：`A3FEUN` `/api/cast/devices?refresh=1` 由旧版约 3.4s 返回空恢复为 **1.38s** 返回设备（`AgentOS-V1921A`、`PC-Mock-DMR`）；`2020ba9a` 0.87s、`KBUS` 1.81s（3 台）、`d803` 0.77s 均正常返回设备列表。
- 其余在线设备：四机 LanPortal 均可访问（2020ba9a/d803 端口 8087，KBUS/A3FEUN 8086）；KBUS 安装的 maccms 启动自愈 `changed=14 ok=true DB-OK/NGINX-OK`，直接访问 `/index.php/user/index.html`、`/user/index` 均 302；d803 未安装 maccms（不适用）；A3FEUN 已完成四机安装与 SSDP 实测，后续深度回归期间离线。完整投屏/服务清单见 `tools/night-regression-3.5.121.md`（未执行项如实保留待补）。

### 3. 构建与发版（已完成）

- clean 构建产物：`build-35121/app/outputs/apk/debug/app-debug.apk`，`versionCode=412 / versionName=3.5.121`，`192,028,805 B`，SHA-256 `9f6be15cafb8e123a7973fa99f77878959e84e4236baae2ca5de363a9b5e2bb0`。
- 分卷：`artifacts/apk-parts-3.5.121/`（12 卷 16MB + 尾部 7,479,429 B + `apk-manifest.json`）；分卷脚本 `artifacts/_split_35121.py`，本地重组校验 `recombine 192028805 True`；匿名下载校验脚本 `artifacts/_verify_35121.py`（上传 Release 后跑）。
- 分卷清单（`apk-manifest.json`）：

| 卷 | 大小（B） | SHA-256 |
| --- | --- | --- |
| apk.part0 | 16,777,216 | `06ffc2927a8b89f77b2b4016332c53a63b49605a47e82eef67374b60bb3b97d7` |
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
| apk.part11 | 7,479,429 | `a6c166425e253b8b68d08ce62f17d638a89153662e22c8480440685482d78991` |

- **Gitee Release 已完成**：Release id `1533236` / tag `v3.5.121`（`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.121`），附件 13 个：`apk-manifest.json` + `apk.part0`~`apk.part11`；已运行 `artifacts/_verify_35121.py` 匿名逐卷 SHA-256 与整包重组校验通过（`all_ok True`，total 192,028,805 B）；按配额已清理 `v3.5.120` 旧 13 个 APK 分卷附件（Release 说明/tag 保留，本地备份 `artifacts/apk-parts-3.5.120/`），当前仓库 APK 附件仅保留 `v3.5.121`。
- `dist/app-update.json` 已回填到 412 / 3.5.121（`apkUrl` 指向 `releases/tag/v3.5.121`）；源码、分卷与文档已 `commit` / `tag v3.5.121` / `push`。

### 4. 限制与待办

- 守卫自愈依赖 rootfs 文件可读写；换皮肤/重装模板后再次打开站点会自动重新铺一次。
- SSDP 在部分 ROM 上仍可能受多网卡/组播限制，已保留兜底默认路由发一次；真机发现设备数量/耗时待夜间回归复核。
- 五号机 `2020ba9a` 3.5.111~3.5.121 真机回归仍待设备上线，按 `tools/night-regression-3.5.121.md/.ps1` 补测；本版 maccms 自愈三条路径已在真机确认，其余投屏/服务项沿用既有清单。
- 文档回填：`README.md`、`tools/roadmap-remaining.md`、`dist/app-update.json`、`tools/night-regression-3.5.121.md/.ps1`、本文件。
