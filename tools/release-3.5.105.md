# Release 3.5.105 · 服务商店新增 Shlink / Calibre-Web / SearXNG

## 基本信息

- 版本：`versionName 3.5.105` / `versionCode 397`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.105`（Release ID `1509133`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`；自动源码包 2 个）
- 构建：`v3.5.105`，clean 离线构建，`app-debug.apk` 191,865,949 B，SHA-256 `9928439fa48d640834d5552f7602e4982eecc9577fb3a0a4b96b2623b73d384b`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），最终 clean 包安装 3.5.105 / 397，lastUpdateTime `2026-12-24 23:30:12`

## 本次改动

1. **服务商店扩展到 71 个模板 / 6 类**：在 go2rtc 之后新增 3 个模板，均为推荐模板，`sizeMb` 分别为 10 / 12 / 7 MB；补齐 `catOf()`（Shlink 与 SearXNG →「开发网站」，Calibre-Web →「备忘提醒」）、商店图标、凭据文件 / 目录 / 名称识别、`adminPathOf()`（Calibre-Web `/admin/view`）、统一门户元数据。三个模板均使用 App 内嵌种子包，不依赖外网首装：`app/src/main/assets/tpl/shlink-web-client.zip`（552,177 → 最终 530,742 B）、`calibre-web-seed.zip`（175,940 B，含宿主预构建的 `flask_principal` / `iso_639` 两个 wheel）、`searxng-seed.zip`（2,860 B，含 `settings.yml`、`auth_wrapper.py`、`start.sh`）。
2. **Shlink 短链接（`:8143`，`/opt/shlink`）**：上游 `shlink4.3.1_php8.2_dist.zip`（v4.3.1，PHP 8.2 内置服务器 + SQLite），`start.sh` 以 `php -S 0.0.0.0:8143 -t public router.php` 启动；`router.php` 负责 `/web/` 下静态 SPA（含 history fallback、MIME、缓存头）、`/` 302 → `/web/`、屏蔽 `vendor/config/module/data/bin/webclient` 及点文件。安装时生成 16hex API Key 写入 `/opt/shlink/.admin-pwd`，并在 `db:migrate` 前用资产内 `patch_sqlite.py` 把 `Version20241105094747.php` 的 `CONCAT(...)` 改成 `||`（设备 SQLite 3.40 不支持 CONCAT），迁移、代理生成与 `api-key:initial` 均幂等可重跑。网页客户端内置 `shlink-web-client v4.2.0`：官方 4.4.1+ 改用 Tailwind CSS v4（`@layer/oklch/color-mix/CSS nesting`），在五号机系统 WebView 83 中整页无样式；回退到 4.2.0（纯 CSS、无 ES2021 逻辑赋值语法），并在宿主构建资产时完成：`<base href="/web/">`、资源路径去前导 `/`、`basename:"/web/"`、禁 service worker、manifest `start_url/scope` 改 `/web/`、删除 `service-worker.js`、追加 `polyfill.js`（`replaceAll` / `findLast` / `findLastIndex` / `Object.hasOwn` / `structuredClone` / `crypto.randomUUID`，其中 `crypto.randomUUID` 在 Chrome 92 才有，缺失会导致「Create server」触发错误边界）。
3. **Calibre-Web 电子书库（`:8144`，`/opt/calibre-web`）**：上游官方 arm64 `.deb`（0.6.28）内嵌 Python 3.13 需 `GLIBC_2.38`（设备 bookworm 仅 2.36）不可用，改走源码 `calibre-web-0.6.28.tar.gz`：`python3 -m venv venv` → 升级 pip/setuptools/wheel → `pip install --only-binary=:all: --find-links /opt/calibre-web -r requirements.txt -i 清华源`，apt 依赖 `python3 python3-venv python3-pip libmagic1`；为规避设备 pip 编译 sdist（Flask-Principal、iso-639）在 setuptools 84 下的 `Permission denied`，宿主预构建纯 Python wheel 放入种子包离线安装。`start.sh` 设 `HOME=/root CALIBRE_PORT=8144 CALIBRE_DBPATH=/opt/calibre-web/data CACHE_DIRECTORY=/opt/calibre-web/cache TMPDIR=/opt/calibre-web/.tmp` 后 `cd calibre-web-0.6.28 && exec venv/bin/python cps.py -p /opt/calibre-web/data/app.db`；安装时创建空书库与 `admin` 随机强密码（`Cw` + token_hex(8) + `!a`，20 位），不安装 calibre 转换工具 / Wand 抓封面等重依赖，详情页后台管理入口 `/admin/view`。
4. **SearXNG 元搜索（`:8145`，`/opt/searxng`）**：固定滚动发布 commit `83df62b08fba75f8bc54de31e44a105291cbd125` 源码（6.68 MB 压缩包），venv + pip 纯 wheel 安装（36 包 cp311/aarch64 均有 wheel，无需 build-essential），执行 `version_frozen.py` 落盘；`settings.yml` 仅最小覆盖（`use_default_settings: true`、内部 `127.0.0.1:18145`、`limiter: false`、移除 ahmia/torch 引擎）；零额外第三方依赖的 `auth_wrapper.py` WSGI 包装提供 HTTP Basic（`admin` + `.admin-pwd`，realm `SearXNG`），对外端口 8145；`start.sh` 导出 `SEARXNG_SETTINGS_PATH/SRC_DIR/BIND_ADDRESS=0.0.0.0/PORT=8145` 后 `exec`。
5. **App 接线**：`MainActivity` / `SiteView` 补 Shlink / Calibre-Web / SearXNG 图标、`authMarkerOf`、`tplKeyOfDir`、`authNameOf`、凭据卡、`caddyPortalMeta`、`openLocalUrl`（8143–8145 走内置 `SiteView`）；SearXNG Basic 凭据在加载前 `web.setHttpAuthUsernamePassword` 预注册 `127.0.0.1` / `localhost` 并保留 `:8145` / realm `searxng` 兜底回填 `.admin-pwd`，App 内打开无需手输密码。
6. **版本与构建**：`app/build.gradle.kts` 升至 `versionCode 397` / `versionName "3.5.105"`；`artifacts/_split.py` 指向 `build-35105`，生成 3.5.105 分卷与 `apk-manifest.json`。

## 真机验证（五号机 `2020ba9a`，3.5.105 / 397）

- 模板安装：Shlink、Calibre-Web、SearXNG 三个模板在真机逐一安装成功并分别输出 `SHLINK-OK` / `CALIBREWEB-OK` / `SEARXNG-OK` 且 `__TPL_RC__=0`；Shlink 另做「停止服务 → 从列表里去掉 → 重新安装/装并启动」幂等重装验证（`db:create` / `db:migrate` / 代理生成 / `api-key:initial` 重复执行均成功）；最终 clean 包安装后三个服务仍可经商店「启动」拉起。
- Shlink：`/rest/health` 200；`/` 302 → `/web/`；`/web/` 200（JS `text/javascript`、CSS `text/css`），`/web/polyfill.js` 200；无 API Key 请求 `/rest/v3/short-urls` 401；带 `.admin-pwd` 中 Key 创建短链返回 `4LFLw`，`GET /4LFLw` 302 → `https://example.com/agentos-shlink-test`；详情页凭据卡显示 API Key；App 内置 WebView 打开 `127.0.0.1:8143` 渲染 v4.2.0 欢迎页，在表单内填写名称 `local`、服务器 `http://127.0.0.1:8143` 与 API Key 后进入 Overview 面板（VISITS 1 / ORPHAN VISITS 5 / SHORT URLS 1 / TAGS 1，含 Create a short URL 表单）。RSS 约 31.1 MB，目录 `/opt/shlink` 约 38.8 MB。
- Calibre-Web：匿名 `/` 302 → `/login?next=%2F`；`/login` 200 且 `<title>Calibre-Web | Login</title>`；携带 `csrf_token` 的登录脚本成功后 `/` 200 `Calibre-Web | Books`、`/admin/view` 200 `Calibre-Web | Admin page`；错误密码 401。冷启动约 40 s，RSS 约 89.7 MB，目录约 191.6 MB，详情页显示后台管理入口 `/admin/view`。
- SearXNG：匿名 `/` 401 且带 `WWW-Authenticate: Basic realm="SearXNG"`；错误密码 401；`admin` + `.admin-pwd` 正确后 200 且 `<title>SearXNG</title>`；HTML 搜索 200（约 27.8 KB）、JSON 搜索 200（268 B，schema 完整）；`engines=github` 返回 30 条真实结果（设备网络国际引擎连接受限，google/bing/ddg 超时，baidu 解析错误，属网络环境限制）；App 内置 WebView 打开 `127.0.0.1:8145` 无 Basic 弹窗直接渲染 SearXNG 首页（凭据自动回填成功）；RSS 约 53.8 MB，目录约 171.2 MB。
- 最终 clean 构建（23:30:12 安装）后重新打开 App 复核：`8143 /rest/health` 200、`8143 /web/` 200、`8144 /login` 200、`8145 /` 401（匿名 Basic 挑战），三服务正常。

## 附件与校验

- 本次附件：`apk.part0` ~ `apk.part11` 共 12 个分卷（每卷 16 MB，末卷 7,316,573 B）+ `apk-manifest.json`（含各分卷大小与 SHA-256、合并后 APK 总 SHA-256）。
- 上传前删除 `v3.5.104` 的 13 个旧 APK 附件释放仓库 1 GB 附件配额（旧版本仅保留源码包），仓库仅保留最新 `v3.5.105` 的 13 个 APK 附件；上传后从公开下载链接逐卷回读校验 12 个分卷与清单，大小与 SHA-256 全部一致，合并 SHA-256 与 APK 一致。
- 合并后 APK：191,865,949 B，SHA-256 `9928439fa48d640834d5552f7602e4982eecc9577fb3a0a4b96b2623b73d384b`。

## 截图

- `artifacts/3.5.105/shlink-detail.png`：Shlink 详情页，端口 8143 运行中，API Key 凭据卡
- `artifacts/3.5.105/shlink-web-welcome.png`：App 内置 WebView 中 shlink-web-client v4.2.0 欢迎页
- `artifacts/3.5.105/shlink-web.png`：App 内置 WebView 中添加本机服务器后进入 Shlink Overview 统计面板
- `artifacts/3.5.105/calibreweb-detail.png`：Calibre-Web 详情页，端口 8144、`admin` 随机密码卡与 `/admin/view` 管理入口
- `artifacts/3.5.105/searxng-detail.png`：SearXNG 详情页，端口 8145、`admin` Basic 凭据卡
- `artifacts/3.5.105/searxng-web.png`：App 内置 WebView 自动回填 Basic 凭据后直接渲染的 SearXNG 搜索页

## 备注

- 本版只改动主线模板、内置浏览器 Basic 自动认证与版本 / 发布材料，未改动荣耀 6 / 乐视 X500 独立任务。
- 已知限制：Shlink 未设置 `DEFAULT_DOMAIN`，API 返回的 `shortUrl` 展示为 `http:/<code>`（短链跳转与访问统计不受影响）；Calibre-Web 源码版不含 calibre 转换工具，Wand 抓封面降级；SearXNG 在设备当前网络下仅 `github` 引擎稳定出数。