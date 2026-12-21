# 3.4.31 — App 内置播放页，绕开系统浏览器的劫持

## 这版解决什么

装完 3.4.28 之后播放页已经快了（8~20 秒 → 0.2 秒），但真机上点播放会遇到另一件事：

- **vivo 浏览器把视频抢进自家浮层**：底部弹「视频加载中 59%」+「流畅播 / 免费领」角标，播放器被盖住；
- 更早一次直接整页跳到某个色情广告站（`6rl9us5.s83w41py.cc`）。

站点侧已经查干净了：播放页 HTML、`static/player/dplayer.html`、`static/js/playerconfig.js` 都没有外链，`m3u8` 直链实测 `200 / application/vnd.apple.mpegurl`。劫持来自浏览器本身，站点改不动 —— 所以在 App 里做一个内置 WebView 播放页。

## 做了什么

**1. 内置 WebView 页 `SiteView`**（纯代码 UI，无 XML）

- 顶部工具条：‹ 返回 / 标题 / ⟳ 刷新 / ⌂ 回首页 / ↗ 用系统浏览器打开 / ✕ 关闭，底部 2dp 进度条
- 视频：`setMediaPlaybackRequiresUserGesture(false)`、`MIXED_CONTENT_ALWAYS_ALLOW`、UA 去掉 `; wv` 与 `Version/4.0` 伪装普通 Chrome；`onShowCustomView` 接全屏（自动横屏 + 隐藏系统栏）
- 广告：`onCreateWindow` 直接丢弃（toast「已拦截弹窗」）；`shouldOverrideUrlLoading` 只放行 localhost / `192.168.*` / `10.*` / `172.*` 与片源白名单，其余拦下并提示「已拦截站外跳转：<host>」
- 入口：服务详情页 8091 那行下面多一行「看片（App 内播放）」
- 兜底：**长按标题栏**可手输地址

**2. 修「网页无法打开」**（3.4.30）

`targetSdk = 28` 起 Android 默认禁止明文 HTTP，App 没声明 `usesCleartextTraffic`，WebView 直接 `ERR_CLEARTEXT_NOT_PERMITTED`。加上 `usesCleartextTraffic="true"` + `network_security_config.xml`，并把 `onReceivedError` 的错误码写到标题栏，下次打不开能一眼看出原因。

**3. 修「一进播放页就视频加载失败」**（3.4.31）

片库 11.8 万条里 8.8 万条的默认源是 `gsyun`（光速云），给的是要网页解析的播放页 `https://v.gsuus.com/play/xxxVod`，手机端解析不出来。新增 `static/js/autosrc.js`（随模板补丁安装）：当前地址不是 `.m3u8` 直链时自动切到同片的 m3u8 源，**优先红牛**，试过的 sid 记在 `sessionStorage`，最多 3 轮。

## 真机实测（一号机 vivo V1921A / Android 10）

| 步骤 | 结果 |
| --- | --- |
| 概览「苹果CMS 影视站」→「看片（App 内播放）」 | 站内首页完整渲染，海报、分区都正常 |
| 点《雾岛迷棺》→「立即播放」 | 自动从「光速云」跳到「红牛m3u8」，**直接出画面**（00:14 / 02:27） |
| 全程 | 没有跳出 App、没有浏览器浮层、没有广告站跳转 |

截图：`artifacts/3.4.31-site.png`（站内首页）、`artifacts/3.4.31-auto1.png`（自动跳源后播放）。

## 升级

```bash
adb install -r agentos-debian-3.4.31.apk
```

已装好的站点不用重装模板，手动应用一次前端补丁即可（一号机 / 二号机 / Docker 同一套）：

```bash
cp autosrc.js /opt/maccms10/static/js/autosrc.js
sed -i 's|</body>|<script src="/static/js/autosrc.js?v=202612141"></script>\n</body>|' \
  /opt/maccms10/template/default/html/vod/play.html
rm -rf /opt/maccms10/runtime/temp/*
```

## 还没解决

采集源视频里**烧死的字幕水印**（「本片由 02953.com 赞助发布」这类博彩广告）在片源里，前端去不掉，得换源或加遮挡，留到下一步。

## 校验

- 包大小 3,737,728 B
- sha256 `da1ae9a012672b59e3e737f97d8fb3e83df3d9a65508060863bd9e3686162436`
- `versionCode 227` / `versionName 3.4.31`