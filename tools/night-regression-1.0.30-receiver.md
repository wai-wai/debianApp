# 接收端 1.0.30/31 真机回归记录（2027-01-01）

环境：五台设备在线（USB：2020ba9a、KBUS、d803a8e7、平板 A3FEUN4104H03842；无线：V2055A 192.168.0.141:5555），媒体音量全程 0/静音；主 App 保持 3.5.162/453。

## 功能验证

1. **KBUS（ColorOS）20s 息屏冻结 PASS**：14:50:16 息屏，T+22s（14:50:38）`desc.xml` HTTP ERR；恢复日志：`检测到系统息屏冻结：心跳中断 20341ms（估算冻结约 15s，来源=heartbeat_tick）`；`HTTP 看门狗已重启`、`SSDP 看门狗已重启并重新加入组播`、`冻结恢复完成：已恢复，可继续投屏 · 冻结约 15s / 心跳中断 20341ms · keepAlive=已开启 · CPU部分唤醒锁=持有 · 高性能Wi-Fi锁=持有 · session=NO_MEDIA_PRESENT · httpWatchdog=正常 · ssdpWatchdog=正常`。首页诊断行「上次冻结：14:50 · 约 15s · 已恢复，可继续投屏」；首页「系统后台冻结提醒」卡片显示「检测到系统在息屏后冻结了接收端（上次 14:50，约 15 秒），请在系统设置允许后台高耗电/自启动/忽略电池优化。 恢复状态：已恢复，可继续投屏。」+「应用设置」「电池优化」按钮；自检 3.6 行显示「上次 14:50，约 15 秒，心跳中断 20 秒」；诊断导出 `lastFreezeAt=1798786238722`、`lastFreezeMs=15341`、`lastGapMs=20341`、`freezeRecovery=已恢复，可继续投屏`。证据：`artifacts/castreceiver-1.0.30/KBUS_diag_freeze.log`、`KBUS_freezecard_full.png`、`KBUS_selfcheck_freeze.png`、`KBUS_selfcheck.xml`、`KBUS_after_20s.png`。
2. **KBUS 60s 息屏再测 PASS**：14:59:40 息屏 → 15:00:44 唤醒，首页记录刷新「上次冻结：15:00 · 约 48s · 已恢复，可继续投屏」，HTTP 200、音量 0；`KBUS_after_60s.xml`。
3. **平板 HEY2-W09（MagicOS）未冻结不误报 PASS**：1.0.30/31；息屏 63s 期间 cgroup 为 `freezer:/`、T+25s/T+63s `desc.xml` 均 HTTP 200，无冻结卡片/记录；`PAD_after_20s.xml`、`verify-all-1.0.30.log`。
4. **2020ba9a 正常亮屏 + 手动 force-stop 不误报 PASS**：亮屏使用 10s+ 及 `am force-stop` 后桌面图标重启，`HAS_CARD=False`、`上次冻结` 行不存在，HTTP 200、音量 0；`2020_after_force_stop.png`、`2020_after_fs.xml`。
5. **KBUS 手动 force-stop 保留既有记录不新增 PASS**：force-stop 重开后仍显示「上次冻结：14:50 · 约 15s」，HTTP 200，音量 0；`KBUS_after_force_stop.xml`。
6. **V2055A（OriginOS）**：升级 1.0.30/31 并核对哈希/权限，HTTP 200、WakeLock ACQ、WiFiLock 持有、FGS `types=00000002`；未在本轮重复息屏（避免触发未知 PIN 锁屏），音量 0。
7. **d803a8e7**：升级 1.0.30/31，HTTP 200、WakeLock ACQ、FGS 前台；音量 0。

## 全设备最终状态（verify-all-1.0.30.log）

| 设备 | 接收端 | base.apk SHA-256 | requested 权限 | 危险权限 | HTTP | WakeLock | FGS | 媒体音量 | 电池/状态 |
|---|---|---|---|---|---|---|---|---|---|
| 2020ba9a | 1.0.30/31 | 52e43e1c…c05c | 12 | 0 | 200 | ACQ | true | 0 | 100% Awake |
| KBUS | 1.0.30/31 | 52e43e1c…c05c | 12 | 0 | 200 | ACQ | true | 0 | 100% Awake |
| d803a8e7 | 1.0.30/31 | 52e43e1c…c05c | 12 | 0 | 200 | ACQ | true | 0 | 84% Awake |
| V2055A | 1.0.30/31 | 52e43e1c…c05c | 12 | 0 | 200 | ACQ | true (types=00000002) | 0 | 100% Awake |
| 平板 | 1.0.30/31 | 52e43e1c…c05c | 13* | 0 | 200 | ACQ | true (types=00000002) | 0 | 97% Awake |

\* 平板系统额外注入 `com.android.permission.GET_INSTALLED_APPS`（非本 APK 声明、非危险），APK aapt 声明 12 项与 1.0.29 一致。主 App 全为 3.5.162/453 未改动。

## 剩余 / 说明

- OEM 息屏 freezer 冻结（KBUS/V2055A/平板等）属系统限制，冻结期间进程无法运行，HTTP/SOAP 仍会超时；本版已提供检测、首页中文提醒与一键设置入口，用户需在系统设置允许后台高耗电/自启动/忽略电池优化。
- 无 P1/P2 遗留；无新增权限、无 `.so`、未引入静音外放/音频焦点 hack。
