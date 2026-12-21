## 3.4.35 — 开机自启补上 8092：站点和下载页一起回来

### 为什么改

系统「自启动」放行之后我做了真实重启验证，结果是**一半**：

| 项 | 3.4.34 重启后 | 说明 |
| --- | --- | --- |
| `shared_prefs/boot.xml` 的 `last` | 有新时间戳 | `BootReceiver` 被系统叫到了，自启动确实放行了 |
| 8091 首页 | 200 | nginx / php-fpm 被 `start-all.sh` 拉起来了 |
| 8092 | **不通** | `ApkServer` 没起 |

原因：`ApkServer.start()` 只写在 `MainActivity.onCreate` 里，而开机自启走的是 `BootReceiver → AutoStartService`，全程不创建 Activity。所以「开机后站点能用，但 `/apk/` 下载要等手动点开 App」。

### 改了什么

- `AutoStartService.onCreate()` 里补一次 `ApkServer.start(getApplicationContext())`（`start()` 幂等，和 Activity 那次不冲突）。

### 实测（二号机 V1986A / Android 12）

重启后**什么都不点**，等 40 秒：

- `boot.xml` 的 `last` 更新 → 收到开机广播
- `8091` 首页 `200`、92,787 字节
- `8092` 通
- `/down.json` 已是 `3.4.35 / 231`

一号机（V1921A / Android 10）升级后同样：`8091`、`8092` 都在，`/apk/agentos.apk` 下到 3,739,298 字节。

### 安装期的坑

`adb install` 弹出「继续安装」时，如果用 `input swipe` 去解锁，会把确认页一起滑走，返回 `INSTALL_FAILED_ABORTED: User rejected permissions`。正确顺序：**先解锁屏幕，再 `adb install`**，然后只点确认按钮——二号机 `(540,2254)`、一号机 `(540,2207)`。

### 升级

覆盖安装即可，站点无需重装。

### 校验

- `versionCode 231` / `3.4.35`
- APK 3,739,298 B
- sha256 `aae40765c0049c55ed2677ca2e94e19ebd771ffd04de6f06731c63db2ab1638a`