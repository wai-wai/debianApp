# 3.4.84 发版说明

- 版本：versionCode 276 / versionName 3.4.84
- APK：app-debug.apk，152,695,413 B，sha256 7da7c98b44f90e11034e691d04bc4eef2a6be5ac7ac8e445f781bab106fd7e4f（clean 构建，双机已装 + 分卷上传的同一份）
- 分卷（chunk 83886080）：artifacts/apk-parts-3.4.84/apk.part0（83886080 B，sha256 4aadf2d87f38a3ed83de13c9d0631f6d299f479476bad650dd5e8ed392ea3459）、apk.part1（68809333 B，sha256 21f1c12413689ae1d98cf96a12dcf22809756ea567d76594f92d8e9ad82bf28f）、apk-manifest.json

## 变更

1. **代理分流模式开关**（`MainActivity.java`）：代理详情页「命令默认走代理」下面新增 `分流模式` 按钮，点一下在 规则 → 全局 → 直连 之间循环切：
   - `mihomoHttp` 新增 PATCH 分支（裸 socket 发 HTTP/1.1 请求，因为 Android `HttpURLConnection` 不允许直接 PATCH）；点击时 `PATCH http://127.0.0.1:9090/configs` 传 `{"mode":"rule|global|direct"}` 立即生效 → 写 pref → 把 `mode:` 行写回 `/opt/mihomo/config.yaml`（重启保持）→ 改按钮文字并 toast；打开面板时线程 `GET /configs` 同步当前模式到 pref 和按钮。
   - 踩坑：最初用 `PUT /configs`，接口返回 204 但 mihomo 把 PUT 当成整体重载配置、忽略 mode 字段（界面显示已切、实际没变）。实测 `PUT` 会重新读 config.yaml 里的 mode，`PATCH` 才是改模式的正确方法。
2. **新模板 qBittorrent 下载机**（key `qbittorrent`，端口 8085，目录 `/opt/qbittorrent`，约 68 MB）：
   - 包：`qbittorrent-nox-5.3.1-arm64`（官方 userdocs/qbittorrent-nox-static release-5.3.1_v2.1.3 aarch64 单文件），走 `preferGitee` 通道——优先 Gitee tpl 附件（本次新上传，附件 id 4229355），GitHub 官方与镜像兜底。
   - after：`cp qbittorrent.pkg qbittorrent-nox` + `chmod +x` → 建 `config/qBittorrent/config` 与 `downloads` → 写 `config/qBittorrent/config/qBittorrent.conf`（`[LegalNotice] Accepted=true`、下载目录 `/opt/qbittorrent/downloads`、`WebUI\Address=*`、`WebUI\Port=8085`、`WebUI\Username=admin`、`WebUI\Password_PBKDF2` 为 agentos123 的 PBKDF2-HMAC-SHA512 哈希）→ 写 `serve.sh`（`exec ./qbittorrent-nox --profile=/opt/qbittorrent/config`）→ `sh -n` → grep 校验 `WebUI\Port=8085` → `test -x`。
   - 图标：`storeIcon` 里 `qbittorrent` → `Icons.SAVE`；`sizeMb` 补 68；模板数 13 → 14。
3. **probe.c linkat 降级**：
   - `tracee_slot` 末尾加 `int linkfd; char linkraw[160];`；`handle_entry` 对 syscall 37（linkat）记下 `regs[0]` 与 `regs[1]` 原始路径；退出停点 linkat 失败且有目标路径时——两个路径都有则直接 `emulate_link(pa1, pa2)`；源路径为空或 `/proc/self/fd/N` 则从 `/proc/<pid>/fd/<n>` 复制到目标并返回 0。
   - 原因：Qt6 QSaveFile 用 `O_TMPFILE` + `linkat(AT_FDCWD, "/proc/self/fd/N", dst, AT_SYMLINK_FOLLOW)` 落名，沙箱里被 SELinux 拦硬链接（EACCES），qBittorrent 写配置全报 Permission denied。
4. **真机验证（一号机 2020ba9a，Android 10，3.4.84 / 276）**：
   - 服务商店显示「14 个模板 · 已装 7 · 在跑 7」，搜 qbit 出卡片「qBittorrent 下载机 :8085 · 需下 68 MB · 未安装」→ 安装 → 确认弹层 → 装并启动 → 详情页「端口 8085 · 运行中 · 已跑 3 分钟 · 内存 32.2 MB · pid 7891」；`http://192.168.0.5:8085/` → 200，`POST /api/v2/auth/login`（admin / agentos123）→ 204，日志 0 条 Permission denied，`categories.json` / `rss/feeds.json` / `watched_folders.json` 均正常生成。
   - 分流模式：点按钮循环 → 界面 / `GET http://127.0.0.1:9090/configs` / `/opt/mihomo/config.yaml` 三处一致（直连 → 规则 → 全局 → 直连），最后停在 规则。
   - 回归：一号机 8080 / 8085 / 8091 / 5230 / 5060 / 4533 / 5255 / 9090 均有响应（5060、4533 为 302）。
   - 双机装 clean 包：一号机 lastUpdateTime 11:23:29，二号机 11:28:10。
5. **二号机（KBUSQGGE998HH6R4，Android 12）**：3.4.83 → 3.4.84 升级后概览正常（v3.4.84），影视站 8091 返回 200；在二号机商店搜 qbit 全新安装 qBittorrent（走 Gitee 附件下载 68 MB，约 30 秒装好）：详情页「端口 8085 · 运行中」，`http://192.168.0.158:8085/` 200、登录接口 204、日志 0 条 Permission denied。

## Gitee

- tpl 发布（id 1464196）新增附件：qbittorrent-nox-5.3.1-arm64（4229355）。
- 新建 Release v3.4.84（id 1477330），上传 apk.part0 / apk.part1 / apk-manifest.json（附件 id 4230008 / 4230012 / 4230013）。
- 删除 v3.4.82（id 1476936）的 APK 附件（4228790 / 4228791 / 4228792），保持只留最近两版 APK：v3.4.83 与 v3.4.84。
- `dist/app-update.json` 现为 3.4.84 / 276（apkUrl 指向 v3.4.84 发布页）。