# 3.4.86 发版说明

- 版本：versionCode 278 / versionName 3.4.86
- APK：app-debug.apk，152,716,051 B，sha256 973b1b5aa03148a601166ceea1e7e1b7c9759db73226c9d138ba3980451bad7f（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.86/apk.part0（83886080 B，sha256 07ce2cbb32059859f9ae748a413b8f240c59d641e365972cd61d3e3f90d502ef）、apk.part1（68829971 B，sha256 ace96dae3c70730170e3687bf2b7c298f236a8b5aee21f3c2a5d7523a834f618）、apk-manifest.json

## 变更

1. **统一服务导航门户**（`MainActivity.java` + 新 asset `app/src/main/assets/tpl/caddy-portal.html`）：
   - 模板 `caddy-portal.html`：现代卡片式导航页，`prefers-color-scheme` 深浅色自适应，响应式 grid（手机两列 / 平板多列）；卡片含图标、名称（2 行截断）、分类 chip、端口、简介、「打开 →」、在线状态点；前端 `fetch(mode:'no-cors')` 探活（2200ms 超时）并统计「在跑 N」。占位符 `__ITEMS__` / `__GEN__` / `__COUNT__` / `__VER__`，marker `<!-- AGENTOS-CADDY-PORTAL __GEN__ N=__COUNT__ V=__VER__ -->`。最终样式卡片 padding 13px、图标 34px、名称 13.8px 两行、`word-break:normal;overflow-wrap:break-word`；去掉分组标题，改为统一 grid + 分类 chip，按 `GROUP_ORDER` 排序。
   - `MainActivity.java` 新增 `CADDY_PORTAL_MARK`、`caddyPortalFile()`（`files/rootfs/opt/caddy/www/index.html`）、`readAssetText()`、`portalJsonStr()`、`caddyPortalMeta()`（模板 → 分组 / 图标 / 简介 / 路径 / 链接端口：maccms 影视 ▶；filebrowser / openlist / dufs / memos / syncthing 文件与网盘；qbittorrent / aria2 下载；navidrome 媒体；mihomo 运维 ⇄ port 9090 path `/ui/`；adguardhome / gotify / gitea 运维；其他 fallback 截取 note 冒号后 42 字）、`writeCaddyPortal()`（遍历 `myServices()`，跳过非数字端口、caddy、frp、8088；用 `portAlive(linkPort)` 统计在跑数；生成 JSON 替换模板写 UTF-8；返回 `{入口数, 在跑数}`，-1 模板读不到 / -2 写盘失败）、`caddyPortalInfo()`（解析 marker 到 `-->` 之间内容）、`caddyPortalCard()`（卡片「统一导航页」：状态行、按钮「生成 / 刷新导航页」、`ghostLine("打开导航页（App 内）", () -> openSiteView("http://127.0.0.1:8088/"))`、说明 hint；首次打开若 `index.html` 缺省 / 是默认占位「Caddy 网站服务器已就绪」/ 旧版本 V 不一致自动生成；用户自定义的非 marker 页面不自动覆盖，只提示；已移除重复的「同 WiFi」行）。
   - 详情页挂载点：`mihomoPanel` 之后 `if (formTpl != null && "caddy".equals(formTpl.key)) svcBody.addView(caddyPortalCard());`。
2. **修复服务商店滚动回顶**（`MainActivity.java`）：
   - 根因：`storeTick` 每 1.3s（安装中）/ 6s 无条件调用 `renderStore()`，而 `renderStore()` 直接 `storeBody.removeAllViews()` 重建整个 ScrollView，新列表 scrollY 自然为 0；端口探活状态变化同样会重画，于是用户滑到底部看模板时被拉回顶部。
   - 修复：`storeTick` 改为 `storeSig()` 状态指纹（查询词、筛选、选中模板、每个模板的状态、登记端口集合）比对，指纹没变不再重画；`renderStore(boolean keepScroll)` 重建前记下 `storeListSv.getScrollY()`，新 ScrollView 通过 `OnGlobalLayoutListener` 等真正布局完成后 `scrollTo` 回原位置；搜索词变化 / 筛选 chip / 首次进商店主动回顶，状态变化 / 探活刷新保持原滚动位置。新增字段 `storeListSv`、`storeLastSig`。
3. **真机验证（一号机 2020ba9a，Android 10，3.4.86 / 278）**：
   - 打开 Caddy 详情自动生成 `<!-- AGENTOS-CADDY-PORTAL 2026-12-19 13:28 N=8 V=3.4.86 (278) -->`，App 内导航页 8 入口全绿（手机浅色 2 列）；Edge 无头宽屏 1180×860 截平板视图、760×860 `--force-dark-mode` 截深色视图；服务端口回归 8080 / 8085 / 8088 / 8091 / 5230 / 5060 / 5255 / 9090 全部 200 或 302（7890 普通 GET 400 正常）。
   - 最终 clean 包含商店滚动修复，`lastUpdateTime` 13:40:43；服务商店滑到底部等待 9 秒保持不动。
4. **二号机（KBUSQGGE998HH6R4，Android 12）**：打开 Caddy 详情自动生成 N=2（qBittorrent 8085 + 苹果CMS 8091），App 内深色 2 列，8085 / 8088 / 8091 均 200；最终 clean 包 `lastUpdateTime` 13:41:02；服务商店滑到底部等待 11 秒保持不动。

## Gitee

- 新建 Release v3.4.86（id 1477887），上传 apk-manifest.json / apk.part0 / apk.part1。
- 删除 v3.4.84（id 1477330）的 APK 附件（4230008 / 4230012 / 4230013），保持只留最近两版 APK：v3.4.85 与 v3.4.86。
- `dist/app-update.json` 现为 3.4.86 / 278（apkUrl 指向 v3.4.86 发布页）。