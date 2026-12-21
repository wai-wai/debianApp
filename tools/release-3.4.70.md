## 3.4.70 · 代理用起来：任务命令自动走 7890

- 代理加速（Clash 内核）详情页新增「命令默认走代理」开关：开了之后任务页跑的 git / curl / pip 自动注入 http_proxy / https_proxy / all_proxy = 127.0.0.1:7890；mihomo 没跑或开关关着时不注入，定时采集与站点备份不注入。
- 详情页新增「测一下代理通不通」（经 7890 探 gstatic 204，显示「代理通 ✓（N ms）」或失败原因）、「同 WiFi 电脑代理地址：http://<手机IP>:7890（点一下复制）」。
- 真机验证：开关切换与状态保持、代理通 ✓ 167 ms、开开关任务 curl api.github.com 经代理返回 zen、关开关无代理环境变量。

APK 152MB 分两卷发布，下载 apk.part0+apk.part1 后合并（copy /b apk.part0+apk.part1 out.apk），sha256 见 apk-manifest.json。versionCode 262。