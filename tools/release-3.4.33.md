## 3.4.33：详情页那层空白补回来、底部去掉「会员」、返回不再白屏

### 为什么改

三件事都来自真机上实际看到的问题：

1. **详情页/播放页那块空白 + 偶发「加载失败，请稍后重试」**。3.4.0 为了少让手机下载重资源，在 nginx 层把这几个静态资源直接 `return 204` 掐掉了（空响应）。但前端逻辑是等这些资源到手再继续渲染，拿到空响应就停在那儿，页面看起来就是一块空白。
2. **底部导航最后一项是「会员」**。这一项不是后台配置出来的，是 `bottom-nav.js` 里硬编码 push 进去的。站点既没开支付也没开登录，点进去只有升级/充值页。
3. **从播放页按返回，详情页整页白屏**。WebView 后退时直接把上一页从 bfcache 交出来，真机上只剩标题栏，必须手动点刷新才恢复。

### 改了什么

**① 放开 4 条 204，只留纯广告样式那一条**

```
location = /template/default/asset/js/vendor-lottie.js      已删
location = /template/default/asset/js/mac-logo-lottie.js    已删
location = /template/default/asset/js/vod-play-tagwall.js   已删
location = /template/default/asset/css/vod-play-tagwall.css 已删
location = /template/default/asset/css/ads-ads_icon1.css    保留（皮肤作者的广告位图标样式）
```

实测这 4 个 URL 从 204 变 200（tagwall.js 4,577 B、tagwall.css 4,165 B、vendor-lottie.js 305,543 B、mac-logo-lottie.js 4,576 B），详情页不再空白，也不再弹「加载失败」。

顺手排掉一个坑：**nginx 配置备份不能放在 `sites-enabled/` 下**。备份文件 `maccms.conf.bak-204` 会被 `include sites-enabled/*` 一起加载，直接 `duplicate upstream "php_fpm_k"` → `[emerg]` 起不来，整站连首页都打不开。备份统一放 `/tmp`。

**② 底部导航去掉「会员」**

改 `asset/js/bottom-nav.js`，删掉硬编码的那一段：

```js
i.push({role:"user",href:a,dataLang:"string_hy",label:"会员",icons:y()}),i}
→
i}
```

底部从「首页 / 电影 / 短剧 / 会员」变成「首页 / 电影 / 短剧」。

**③ 后退白屏补一次自愈**

`SiteView.goBackOrFinish()` 后退后 700ms 做一次白屏体检：拿不到 URL，或者 `document.body` 高度合计 < 50，就自动 `reload()` 一次。

**④ 资源加版本号，避开 WebView 老缓存**

只改文件不改 URL，SiteView 还会用缓存里的旧 js —— 这正是「改了会员 tab 但手机上看还是四项」的原因。所以：

- `widget/foot_nav.html` → `bottom-nav.js?v=202612141433`
- `module/vod_tagwall_script_js.html` → `vod-play-tagwall.js?v=202612141433`
- `module/vod_tagwall_link_css.html` → `vod-play-tagwall.css?v=202612141433`

以上四条都写进了 `Templates.java` 的 after 脚本（幂等，换机/重装模板自动生效）。

### 实测（一号机 V1921A，Android 10）

| 项目 | 结果 |
| --- | --- |
| 4 个资源状态码 | 204 → 200，大小与 Docker 一致 |
| 站点首页 | 正常，底部三项：首页 / 电影 / 短剧 |
| 详情页（从邪恶中拯救我 741） | 完整渲染，无空白块，无「加载失败」弹窗 |
| 播放页 | 自动跳到红牛 m3u8，00:06 / 10:59 出画面 |
| 从播放页按返回 | 详情页正常显示，滚动位置保留，不再白屏 |
| Docker 端 | 同款改动已同步，模板层一致 |

### 升级

直接覆盖安装即可，`versionCode` 229，站点目录与数据库不动。若站点是重装过的，安装模板时会自动应用上述补丁。

### 校验

```
agentos-debian-3.4.33.apk  3,737,728 B
sha256 ed5745d063a1eff5696a1a47fee9771db16df47115f01feff0d3ec703ae4a226
```