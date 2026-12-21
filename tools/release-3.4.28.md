## 3.4.28：播放页从 8~20 秒降到 0.2 秒

### 问题

真机上打开播放页，浏览器停在「正在加载网页」三十多秒不动。服务端量下来，首页 0.29s、分类页 0.19s、详情页 0.07~0.35s，只有播放页是 **8.28s / 20.05s**，换个影片 id 一样慢。

### 根因

`template/default/html/widget/play_list_con.html` 里「猜你喜欢」用的是：

```
{maccms:vod num="6" type="current" paging="false" order="desc" by="rnd"}
```

`by="rnd"` 落到 SQL 就是 `ORDER BY RAND()`。片库 11.8 万行，播放页每次渲染都要整表随机一遍；在真机的 proot + mariadb 上代价被放大到 8~20 秒（同一条 SQL 在 Docker/x86 上只要 0.22s）。

### 定位方法

1. `curl -w` 拆时间：`starttransfer ≈ total`，确认卡在 PHP 而不是网络。
2. 把 `play.html` 换成纯文本 → 0.03s，确认慢在模板渲染而不是控制器。
3. 逐个删 include 二分，只有去掉 `play_list_con` 后回落到 0.34s。

### 改法

`by="rnd"` → `by="time"`：仍是同类、仍出 6 部，从「随机」改成「最新」。

| 页面 | 修前 | 修后 |
| --- | --- | --- |
| play/id/443 | 8.28s | 0.07s |
| play/id/517 | 20.05s | 0.44s |
| play/id/253 | 4.40s | 0.94s |
| 一号机 443 | — | 0.56s（首访 1.24s 是模板重编译） |

修完 vivo 浏览器直接打开了播放页，播放器读到总时长 `02:15:42`，点播放就有画面。

### 升级说明

- 重装/新装模板：`Templates.java` 的 after 补丁里加了幂等 sed（`grep -q 'by="rnd"'` 命中才改），自动生效。
- 已经在跑的站点：不用重装，执行

```
sed -i 's|by="rnd"|by="time"|g' /opt/maccms10/template/default/html/widget/play_list_con.html
rm -rf /opt/maccms10/runtime/temp/*
```

两条即可（第二条清模板编译缓存，让改动立刻生效）。
