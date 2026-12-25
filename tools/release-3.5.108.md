# Release 3.5.108 · 电量监控与低电自动停服，充电或电量恢复后一键找回服务

## 基本信息

- 版本：`versionName 3.5.108` / `versionCode 400`
- Gitee Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.108`（Release ID `__RELEASE_ID__`，13 个附件：`apk.part0` ~ `apk.part11` + `apk-manifest.json`）
- 构建：clean 离线构建 `app-debug.apk`，191,884,155 B，SHA-256 `991a2057f74d8dbf0a392ff911980b9f4fcb5c46abd180131ddcac159803090`
- 在线验证机：五号机 `2020ba9a`（vivo V1921A，Android 10，IP `192.168.0.5`），clean 包安装 3.5.108 / 400，lastUpdateTime `2026-12-25 10:45:02`

## 实现内容

### 1. 电量与充电状态读取 / 展示
- 新增 `PowerGuard.java`：注册 `ACTION_BATTERY_CHANGED` 动态广播，同时读取粘性广播 `EXTRA_LEVEL/EXTRA_SCALE/EXTRA_STATUS/EXTRA_PLUGGED/EXTRA_PRESENT` 与 `BatteryManager`（`getIntProperty(BATTERY_PROPERTY_CAPACITY)`、`isCharging()`）。
- 真机实测（vivo V1921A / Android 10）：`adb shell dumpsys battery set level 19` 后粘性广播立即更新，而 `BatteryManager.BATTERY_PROPERTY_CAPACITY` 仍返回旧值 100；因此电量优先取广播 `level/scale`，广播缺失时回落 `BatteryManager` 属性；充电状态有广播 `status/plugged` 时以广播为准（`CHARGING`/`FULL`/已插电），缺失时用 `BatteryManager.isCharging()`。
- 概览新增「电量与低电保护」卡片（标题右侧「调整阈值」）：大字显示 `电量 19% · 未充电（电池供电）` 或 `电量 50% · 充电中（USB）`，颜色随状态变化（充电中绿、低于阈值/保护中橙）；下方显示阈值与保护状态、停止前服务列表、一键恢复按钮、上次低电记录与「查看低电日志」。
- 服务详情页顶部新增电量行：`电量 19% · 未充电（电池供电） · 低电阈值 20% · 低电保护中 ⚠ · 点此调整`；保护中再显示低电保护卡（提示当前服务是否被低电停止、一键恢复与查看日志）。

### 2. 可配置低电阈值
- 默认 20%，档位：10% / 15% / 20% / 30% / 40% / 50%，选中后写入 `lowbatt` 偏好 `threshold` 并立即重新判定电量（若低于新阈值且未充电会马上触发保护）。
- 真机验证：设置 30% 后概览/服务页立刻更新为 30%，再改回 20% 成功。

### 3. 低于阈值自动停服
- 触发条件：`present && level >= 0 && !charging && level < threshold`（严格低于阈值，等于阈值不触发）。
- 触发流程：先在后台线程探测 `myServices()` 中所有登记服务的端口，快照「当前正在运行」的列表；回到主线程再次读取电量/充电态（防止探测期间已插电误停）；调用 `PowerGuard.markActive()` 把 `active=true`、`reason`、`at`、`level`、`threshold_at`、`count`、`stopped`（名称+端口）、`last_list` 写入 `lowbatt` 偏好，并写 `files/lowbatt.log`（含停止前服务列表）；随后按既有 `stopSvcCmd(port, sig)` 拼成一条命令一次性收掉。
- 只停登记的运行中服务进程，不触碰未登记的 SSH/系统能力；不修改服务的自启/守夜标记，也不写 `peer_hold`，保持手动停止逻辑原样。
- 执行完成后在后台复探端口，记录仍在线的服务；App 日志、`files/lowbatt.log`、系统通知与 toast 均记录结果。

### 4. 暂停自动守护，防止误拉起
- `active` 持久化在 `lowbatt` 偏好中，重启 App 后仍生效：
  - 守夜 `svcWatchScan()` 顶部与提交启动前双重判断 `lowBattBusy || PowerGuard.active(this)`；
  - 补自启 `autoStartServices()` / `AutoStart.startPending()` / `BootReceiver` 判断 `PowerGuard.active()`；
  - 多机自动守护 `maybePeerAutoHeal()` 暂停并在按钮文案显示「低电保护中已暂停自动守护」；
  - `peerLocalServiceList()` 对低电停掉的服务上报 `held=true`，其他手机的自动守护不会拉起；`peerControlLocalService()` 拒绝远程 start/restart；
  - 后台安全加固 `maybeHardenServiceAuth()`、`ensureSvcRunning()`、`startSvcAsync()`、HTTPS 反代自动同步 `maybeSyncCaddyHttpsProxy()` 全部拦截（真机实测自动安全加固会调用 `ensureSvcRunning` 把 Gatus 重新拉起，已修复并在日志记录「低电保护中：已拦截后台自动拉起服务（自动安全加固）」）。
  - 「全部重启服务」在保护中阻止并提示先充电/一键恢复。
- 恢复后（`restoreLowBatteryServices()` 完成）自动 `postDelayed` 重新触发 `maybeHardenServiceAuth()` 与 `maybeSyncCaddyHttpsProxy()`，并恢复守夜/自启/多机自动守护。

### 5. 充电或电量恢复后一键恢复
- `lowBatteryRestoreReady()`：`charging || level >= threshold` 时按钮启用；否则显示 `充电或电量≥20%后可恢复（当前 19%）` 且禁用。
- 点击「一键恢复服务（N 个）」：后台按 `stopped` 列表逐项处理——`peer_hold=true`（低电期间被用户手动停止）跳过；不在登记或无启动命令跳过；已在线跳过；其余用既有 `restartSvcCmd(svc)` 重启并复探端口。
- 完成后 `PowerGuard.markRestored()` 写 `restored_at` / `last_restored_at`、清 `active` 与 `stopped`，记录 `低电保护已解除：恢复 N 个服务（已起来 M 个）…`，保留 `last_list` 供查询；概览改为显示「上次低电保护：MM-dd HH:mm（电量 19%，停止 4 个）· 已于 MM-dd HH:mm 恢复」。
- 没有可恢复项时也会解除保护并记录跳过原因，不会静默丢服务。

## 五号机 2020ba9a 真机验证

测试准备：备份原 56 项 `services.xml` 到 `artifacts/_services_backup_2020ba9a_35108.xml`；测试期间把 dufs(:5050)、Memos(:5230)、FileBrowser(:8080) 置为自启+守夜以拉起对照，Gatus(:8097) 由启动时自动安全加固拉起，共 4 个运行中登记服务。

1. **阈值不触发/触发**：`dumpsys battery` 模拟未充电；20% 时 `lowbatt.xml` 不存在、服务保持运行；降到 19% 后触发，`lowbatt.xml` 写入 `active=true`、`count=4`、停止前列表（dufs 5050、Gatus 8097、Memos 5230、FileBrowser 8080）；10 秒内 4 个端口全部关闭。
2. **日志**：`files/lowbatt.log` 记录触发时间、原因「电量 19% 低于阈值 20%（未充电）」、停止前 4 个服务与执行结果；`app.log` 同步记录低电保护与执行完成。
3. **守护不拉起**：等待 90 秒以上覆盖守夜 60 秒扫描；`app.log` 出现「低电保护中：已拦截后台自动拉起服务（自动安全加固）」，4 个端口保持关闭。
4. **重启 App 持久化**：`am force-stop` 后重新启动 App，开启后 `autoStartServices` 与自动安全加固（延时 12 秒）均未拉起任何服务；再等待 80 秒覆盖守夜首轮 90 秒调度，4 个端口仍关闭。
5. **手动停止保护兼容**：低电期间在 dufs 详情页点「停止服务」，`peer_hold.xml` 写入 `5050=true`、服务自启/守夜被手动关闭；把电量恢复到 50%（此时恢复按钮可用）并设置 USB 充电，点「一键恢复服务（4 个）」：恢复 Gatus / Memos / FileBrowser 3 个，跳过 dufs（手动停止保护），`lowbatt.xml` 变为 `active=false` 且 `restored_at` 有值，`lowbatt.log` 记录跳过原因。
6. **clean 构建最终复验**：最终 clean 3.5.108 / 400 包安装后再次触发 19% 停 4 个，强杀重启后仍不拉起；电量设 60% 点「一键恢复服务（4 个）」，日志记录「恢复 4 个服务（已起来 4 个）」，dufs / Gatus / Memos / FileBrowser 四个端口全部重新监听（Gatus 启动稍慢，等待后 8097 恢复）。
7. **收尾**：`dumpsys battery reset` 恢复真实电量/充电状态；恢复原 56 项 `services.xml` 并逐字节校验一致；清理测试用 `lowbatt.xml` / `lowbatt.log` / `peer_hold.xml`；五号机已安装最终 3.5.108 / 400 包。

## 截图与日志（`artifacts/3.5.108/`）
- `01-overview-normal.png`：概览电量与低电保护卡（100% 充电中）
- `06-threshold-dialog.png`：阈值选择弹窗（默认 20%，10/15/20/30/40/50 档）
- `02-overview-lowbatt.png`：19% 低电保护中（已停 4 个服务、停止前列表、恢复按钮禁用）
- `07-service-lowbatt.png`：服务详情页电量行 + 低电保护卡（当前服务被低电停止提示）
- `03-overview-lowbatt-after-restart.png`：强杀重启 App 后仍显示低电保护中
- `04-overview-recovery-ready.png`：电量恢复到 60% 后可点「一键恢复服务（4 个）」
- `05-overview-restored.png`：恢复完成后概览保留上次低电保护记录
- `lowbatt.log`、`app-tail.log`：真机日志节选

## 备注
- 本版未改动模板下载源与 Gitee `tpl` 附件；APK 13 个附件上传至 `v3.5.108` Release。
- 旧附件清理：发版前删除 `v3.5.107` 的 13 个 APK 附件（Release 页面保留源码包），保持仓库 1 GB 附件配额余量。
