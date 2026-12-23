# Release 3.5.94 · 站内搜索倒排索引与滚动分页加载

- 日期：2026-12-23
- 版本：`versionName 3.5.94` / `versionCode 386`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.94`（ID `1499769`，tag `v3.5.94` 指向 `085d7f0`）
- APK：191,128,697 B，sha256 `7ed5a1f4652d7fd3e3fc4db85f11255788b83cd6b8c15267903bce0f8e4b5287`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），升级安装 3.5.94 / 386，lastUpdateTime `2026-12-23 14:50:14`

## 变更

1. 旧搜索页走苹果CMS `/api.php/search/index`，在 11 万条片库上对 `vod_name|vod_en|vod_actor|vod_director` 做 `LIKE '%...%'` 全表扫描并每页 COUNT，常见词「2024」「测试」25 秒无响应，「电影」约 4.1 秒；数据库 MariaDB 10.11.19，`mac_vod` 为 MyISAM，`WITH PARSER ngram` 不可用。本轮改为自建倒排索引。
2. 新增 `app/src/main/assets/tpl/maccms-vod-search-index.php`（部署 `/vod-search-index.php`，action `init` / `step` / `status`）：创建 `mac_agentos_search_postings(gram_hash, vod_id, vod_time, vod_status)`、`mac_agentos_search_queue`、`mac_agentos_search_meta`；`init` 建表并创建 `mac_vod` 三个触发器（INSERT / UPDATE 仅在名称、英文、演员、导演、状态、回收字段或 `vod_time` 变化时入队 / DELETE），首次把全量 `vod_id` 入队；`step` 每批默认 400 / 可传 `limit`，中文与日韩连续串取 2-gram、英文数字连续串取整词小写，`crc32` 作为 `gram_hash`，处理完删除对应队列，队列清零写 `ready=1`，`flock` 防并发。
3. 新增 `app/src/main/assets/tpl/maccms-vod-search.php`（部署 `/vod-search.php`）：`wd` 空格分词，每词至少 2 个字/字符，否则返回 `code=1001`；按倒排条数选最稀有词元驱动，单 token 直接按 `vod_time DESC, vod_id DESC LIMIT ... OFFSET`，多 token 最多 6 个最稀有 token 倒排表 JOIN 后回表，再用 `mb_stripos` 对名称/英文/演员/导演精确校验，扫描上限 1600 候选；索引未 ready 返回 `code=2` 与 `info.remaining`；正常返回 `{code:1, info:{offset,limit,total:0,has_more,rows,terms}}`。
4. 新增 `app/src/main/assets/tpl/maccms-vod-search.html`（部署 `template/default/html/vod/search.html`，标记 `AGENTOS-VOD-SEARCH v1`）：顶部返回 / 搜索框 / 「已加载 N 部」徽标，首屏 8 个骨架卡片，每批 24 条，`IntersectionObserver` + 滚动兜底加载；索引构建中显示「搜索索引准备中（剩余 N 条）…」并 2.5 秒自动重试；短词空态、失败保留已加载内容可重试、封面懒加载。
5. `MainActivity.ensureMaccmsFastList()` 增加部署 `/vod-search.php`、`/vod-search-index.php` 与写入 `search.html`，并清理含 `search` 的 runtime 缓存；新增 `startVodSearchIndexSync()` 后台线程（静态标记防重复）：先最多 40 次、每 5 秒调用 `http://127.0.0.1:8091/vod-search-index.php?action=init`（覆盖冷启动站点约 40~55 秒才就绪），成功后最多 900 次调用 `?action=step&limit=800` 构建索引；完成后写 `files/vod-search-index-v1.ok` 并记录日志。

## 真机验证

- V1986A 从 3.5.93 升级安装 3.5.94 / 386 成功，站点 `127.0.0.1:8091` 经 adb forward `18091` 访问。
- 后台构建：`init` 约 10.5 秒完成 118,817 条入队；`limit=800` 共 147 步约 7 分钟完成；最终 postings `2,292,748` 条，`status` 返回 `initialized:true, ready:true, remaining:0`，3 个触发器存在。
- 搜索接口耗时：`2024` 0.13~0.15 秒（首屏 24 条，offset 24 可继续翻页）；`测试` 0.097 秒 7 条；`电影` 0.086~0.265 秒 24 条；`蜘蛛侠` 0.07~0.11 秒 24 条；`流浪地球` 0.03~0.09 秒 5 条；`a`、`的` 返回 `code 1001`「请至少输入 2 个字或字符」；旧 API 下 `2024`/`测试` 25 秒超时。
- 触发器测试：临时脚本把 `vod_id 89313` 的 `vod_time` +1 再 -1，确认 queue 从 0 变 1 且 `queue_has_id=1`，测试后已还原并删除临时脚本。
- 真机 UI：系统浏览器打开 `http://127.0.0.1:8091/index.php/vod/search.html?wd=2024` 首屏显示「已加载 24 部」，上滑后「已加载 48 部」；`wd=蜘蛛侠` 首屏 24 部；搜索页样式正常。
- 五号机 `2020ba9a` 当时不在线，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4301455，813 B，sha256 `b049f0801cff2d1b6c7dc4de07f0237921b4357f4677862bbf2628b9cd1fbdac`
- `apk.part0`：4301484，62,914,560 B，sha256 `608acb31ff7c35a442d2863cdd1141649128393ea0a2749d62fc6bd0b80c64f9`
- `apk.part1`：4301492，62,914,560 B，sha256 `8730374d590d6d15faa9aea9c5ce8db19f3436b9da61e849647a692ed894fe09`
- `apk.part2`：4301504，62,914,560 B，sha256 `fbe4a27eb2a5763bbf7d60011c32b2de5561440c5a9f24ac7b6f4e7b011ac12e`
- `apk.part3`：4301507，2,385,017 B，sha256 `8145a5aacbbf042b428f79013731f44e8867870b9eb79bcf67317e30ef9d6994`

发版前删除 `v3.5.92` 的 5 个旧 APK 附件（4298461 / 4298465 / 4298475 / 4298481 / 4298485，释放约 180 MB），`v3.5.92` 现仅保留 Source code 归档，仓库保留 `v3.5.93` 与 `v3.5.94` 两版 APK 附件。匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；临时 CORS 上传服务已停止并清理临时脚本。

## 截图

- `artifacts/3.5.94/search-2024.png`：搜索「2024」首屏「已加载 24 部」
- `artifacts/3.5.94/search-2024-scroll.png`：上滑后「已加载 48 部」
- `artifacts/3.5.94/search-spider.png`：搜索「蜘蛛侠」首屏 24 部