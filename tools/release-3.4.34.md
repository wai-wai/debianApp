## 3.4.34 — 装完就自带下载页，站点也能给自己发新包

### 为什么改

站点上一直有个 `/apk/` 通道，但打开是 404；给第三台手机装 App 只能走 Gitee Release，而附件匿名下载返回 403。这次查清了：8092 那个 Java 层的 `ApkServer` 一直是好的（两台机 `200`、3.7 MB、650~770 ms），坏的只是**站点 `apk/` 目录里没有 `agentos.apk` 这个文件**——一号机里躺着 18 个 `agentos-debian-3.4.x.apk` 历史包共 66 MB，唯独没有脚本指的那个名字。

### 改了什么

- `ApkServer.syncSelf()`：8092 线程启动时，把自己这个 APK 复制到站点 `apk/agentos.apk`，用 `versionCode|versionName` 记在 `apk/agentos.ver` 里做幂等（版本没变不重复复制 3.7 MB）。
- 同时把 `down.html`（`assets/apk/down.html`）与 `down.json`（版本/大小）刷到站点根目录。
- 站点没装（`opt/maccms10` 不存在）就什么也不做，不占地方。
- 新增 `tools/apk-index.html`（下载页源）、`tools/apk-version.json`、`tools/dev-apk-dist.sh`（手动补）、`tools/dev-apk-nginx.sh`（恢复 nginx 302）、`tools/patch-apk-mime.sh`（Docker 侧加 apk MIME）。

### 注意：nginx 里这条 302 不能删

```
location ^~ /apk/ { return 302 http://$host:8092$request_uri; }
```

guest 在 ptrace 层里，nginx 送几 MB 的文件会把 syscall 队列顶满，整站连首页一起超时几十秒到几分钟，只能 force-stop 重启 App。`.apk` 必须交给 Java 层 8092，nginx 只送几百字节的小文件。本轮排查时误删过这条，已原样恢复。

### 实测

| 机器 | 站点 apk 目录 | down.json | 下载 |
| --- | --- | --- | --- |
| 二号机 V1986A / Android 12 | 3,739,298 B（自动同步） | 3.4.34 / 230 | 200，653 ms，sha256 与 dist 一致 |
| 一号机 V1921A / Android 10 | 3,739,298 B（自动同步） | 3.4.34 / 230 | 200，长度一致 |

一号机用 `install -r` 升级后 App 不在前台（`monkey ... LAUNCHER` 注入成功但 `mResumedActivity` 仍是桌面），8092 不监听；点桌面图标 `(908,1452)` 启动后 `syncSelf` 立刻把 apk 与 down.json 刷成新版。

### 怎么用

1. 手机起好站点，记下 `http://<手机IP>:8091/down.html`。
2. 另一台手机或电脑打开这个地址，点「下载安装包」。
3. 装完打开 → 起服务 → 得到自己的站点；它又会把包放进自己的 `apk/`，一台传一台。

### 升级方式

- 覆盖安装本 APK 即可，站点无需重装；打开 App 后 `apk/`、`down.html`、`down.json` 自动就位。
- 老站点想手动补一次：`sh tools/dev-apk-dist.sh files/rootfs`（在设备 `run-as` 下执行）。

### 校验

- `versionCode 230` / `3.4.34`
- APK 3,739,298 B
- sha256 `b4beb22cfe66ba8a427745838f06c677d78f5967aa775fe998b1a13fe5e55e7c`