# Release 3.5.93 · 分类页与全部片库分页滚动加载

- 日期：2026-12-23
- 版本：`versionName 3.5.93` / `versionCode 385`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.93`（ID `1499180`，tag `v3.5.93` 指向 `1665ebd`）
- APK：191,115,544 B，sha256 `968c47710f4437893fd43239bc4fd661b8f12b353e5ad1b2d7b7124f15fd9e25`
- 在线验证机：V1986A `KBUSQGGE998HH6R4`（vivo V1986A Android 12，包名 `com.agentos.vmprobe`），升级安装 3.5.93 / 385，lastUpdateTime `2026-12-23 13:25:45`

## 变更

1. 旧分类页 `vod/type` 与全部片库 `vod/show` 走苹果CMS `/api.php/vod/get_list`，11 万条片库上 `OR` 条件吃不到索引且每页 COUNT 全表，真机单次约 11 秒导致超时/加载错误。
2. 新增轻量分页接口 `/vod-list.php`（`app/src/main/assets/tpl/maccms-vod-list.php`）：顶级分类只查 `type_id_1`、子分类只查 `type_id`，`ORDER BY vod_time DESC LIMIT 24 OFFSET n`，只返回封面卡片字段；总数缓存 `/tmp/agentos-vod-count-{type}.json` 5 分钟，后续页不重复 COUNT；返回 `{code:1, info:{offset,limit,total,has_more,rows}}`。
3. 新增自包含模板 `maccms-vod-list.html`（`AGENTOS-VOD-LIST v1`）：分类页与全部片库首屏 8 个骨架卡片、每批 24 条、`IntersectionObserver` + 滚动兜底自动加载下一批，顶部显示「已加载 N / 共 M 部」；失败保留已加载内容并可点击重试；带分类 chips、懒加载封面与空态。
4. 新增 `maccms-vod-list-index.sh` 给 `mac_vod` 补 `(vod_status,type_id_1,vod_time)` / `(vod_status,type_id,vod_time)` / `(vod_status,vod_time)` 三个索引；`MainActivity.ensureMaccmsFastList()` 在启动与苹果CMS 安装成功分支自愈写入接口/模板并清理 runtime 缓存，后台 `vod-index` 线程按槽位 `{3,0,1}` 重试最多 12 次（约 90 秒），成功后写 marker `files/vod-list-index-v1.ok`。

## 真机验证

- V1986A 从 3.5.87 升级安装 3.5.93 / 385 成功，站点 `127.0.0.1:8091` 经 adb forward `18091` 访问。
- 接口耗时：`/vod-list.php?type_id=0&offset=0&limit=24&with_total=1` 0.043s；`type_id=0 offset=24` 0.22s；`type_id=1` 0.108s；`type_id=2` 0.087s；`type_id=4` 0.333s；`/index.php/vod/show/id/1.html` 0.302s；`/index.php/vod/type/id/1.html` 0.049s；首页 `/` 0.215s。
- UI：全量 118,817 部；全部片库首屏显示「已加载 24 / 共 118817 部」，上滑后显示「已加载 48 / 共 118817 部」；电影分类显示「已加载 24 / 共 39292 部」；点击海报卡片可进入详情页。
- 设备内 `/opt/maccms10/vod-list.php` 5400 B；app.log 有「片库分页接口已更新」「分类页/全部片库已切换为分页滚动加载」「片库分页索引已就绪（分类/全部片库走索引）」；marker 文件存在。
- 五号机 `2020ba9a` 当时不在 adb devices / `192.168.0.5` 不可达，本版未在五号机验证；其他在线手机晚上统一回归。

## 分卷与上传

- `apk-manifest.json`：4299373，813 B，sha256 `d9764743ecd643e3e0f4db46a6eb192b589c7f214a3433237a779dbc0fa0a32c`
- `apk.part0`：4299383，62,914,560 B，sha256 `b5d7d48304fcc20e1ddc54215a15f3ca57e7e65f26eba3ea976341bdee73f89c`
- `apk.part1`：4299387，62,914,560 B，sha256 `8730374d590d6d15faa9aea9c5ce8db19f3436b9da61e849647a692ed894fe09`
- `apk.part2`：4299390，62,914,560 B，sha256 `2da5f9a0f0bf3913b80de46f2c40ff971cd6985d87653f488c097bbd1c15e85e`
- `apk.part3`：4299402，2,371,864 B，sha256 `347ea7c9ec7924d4edf1393659affd6bfffda8ec78816b3c4201251ddb887091`

发版前删除 `v3.5.91` 的 5 个旧 APK 附件（4297743 / 4297744 / 4297759 / 4297761 / 4297764，释放约 182 MB），`v3.5.91` 现仅保留 Source code 归档；仓库保留 `v3.5.92` 与 `v3.5.93` 两版 APK 附件。匿名 HEAD 校验 5 个附件均 HTTP 200 且 Content-Length 与本地分卷一致；临时 CORS 上传服务已停止并清理临时脚本。

## 截图

- `artifacts/3.5.93/all-page.png`：全部片库首屏「已加载 24 / 共 118817 部」
- `artifacts/3.5.93/all-page-scroll.png`：上滑后「已加载 48 / 共 118817 部」
- `artifacts/3.5.93/type-movie.png`：电影分类页「已加载 24 / 共 39292 部」