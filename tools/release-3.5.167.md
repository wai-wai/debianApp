# 3.5.167 / 458 发布记录：投屏失败原因识别与接收端离线/冻结引导（含设备上次失败标记）

日期：2027-01-01（初始），2027-01-02 补记五机收尾完成。接收端保持 1.0.33 / 34（无协议、权限、代码改动）。

## 一、功能与实现

- 新增纯 JVM `CastFailureHintPolicy`：`TIMEOUT_FROZEN`/`UNREACHABLE`/`REFUSED`/`OFFLINE`/`PROTOCOL_UNSUPPORTED`/`OTHER` 六类；分类优先级：协议不支持 → 离线 → 超时/冻结 → 拒绝连接 → 网络不可达 → 其他；输出中文标题、4 条排查步骤、`advice` 整段文案与 `toastMessage`/`looksLikeFailure`/`isDeviceFailureReason`/相对时间/7 天 TTL/`failureTag`/`displayTagForDevice`。
- 新增 `CastFailureStore`（SharedPreferences `cast_failure_hints`/`entries`，不污染 `CastManualStore` 别名/上次使用），编解码 v1 `base64url(key)|TYPE|atMs|count`，旧无版本格式兼容、未知版本/损坏/缺字段/非法时间/过期安全清理、`normalizeStore` 回写；同类型累加次数、不同类型重置 1，`MAX_KEY_LEN=600`、`MAX_ENTRIES=64`、`MAX_COUNT=999`。
- `CastManualStore.remove` 清理对应失败记录；`migrateAliasLocked` 迁移手动设备改地址后的失败记录；`CastService.saveLastDevice` 在起播/切换/历史续播/恢复成功后清除设备失败标记。
- `LanCastBridge`：`DeviceInfo.failureTag`、候选 `failureTag`、`devicesJson` 带 `failureTag`；`LastEnd.detail/advice`；`statusJson.interruptedAdvice`；`startCast`/`switchInterrupted`/`historySwitch` 失败记录并生成中文引导。
- `CastService`：`failStart`、`endSession`（`interrupted/start_failed`）、`abortSwitchResume` 对真实设备失败记录；`saveLastDevice` 清除；本地原因（低电/代理/局域网/共享文件/历史/token/存储等）不记设备失败。
- `LanPortal`：`castFailureErr` 响应带 `failureType/failureTitle/failureHint/failureAdvice`；`/api/cast/start`、`/api/cast/switch`、`/api/cast/history/switch` 接入；设备列表/切换候选/历史候选/中断面板/toast/历史弹窗展示 `failureTag` 与中文建议。
- 主 App `MainActivity`/`SiteView`：首页「投屏已中断」卡追加「失败提示：…」；切换/历史候选弹窗显示 `failureTag`；设备行追加上次失败标记；失败 toast 追加建议；保留原「切换设备续播/放弃续播/历史换设备续播」入口。
- `Candidate` 新增 `failureTag` 与 9 参构造、`labelWithFailure()`，候选过滤/排序逻辑不变（失败设备仍可重试）。

## 二、构建与包

- versionName `3.5.167` / versionCode `458`，minSdk 26 / targetSdk 28。
- clean 离线构建 `gradlew.bat --offline --init-script artifacts/_build35167.gradle clean :app:assembleDebug --no-daemon --console=plain`：**BUILD SUCCESSFUL in 1m 31s**（`artifacts/3.5.167-main/build.log`）。
- APK `artifacts/3.5.167-main/AgentOS-3.5.167-debug.apk`：**192,386,514 B**，SHA-256 `b40429cb2add1ffa10ef994074f0eb81781e0b02af8aad3405462cee6b300034`，MD5 `1ce092a8f7f6daee243324acc15ba603`。
- 分卷：`artifacts/apk-parts-3.5.167/`（manifest 4,343 B + `apk.part0`..`apk.part11`，16 MiB/卷，末卷 7,837,138 B），`_split_35167.py` 本地重组 SHA-256 一致（`split.log`）。
- 权限：aapt 14 项与 3.5.166 完全一致（`PERM_DIFF=EMPTY`，`badging.txt`/`permissions.txt`）。

## 三、主机测试

- 新增 `CastFailureHintPolicyHarness`：**168 PASS / 0 FAIL**（`cast-failure-hint-harness.log`）：六类分类/优先级、中文标题与步骤/不泄露堆栈、toast/设备失败原因过滤、相对时间/7 天 TTL 边界、标记格式/次数上限、key 归一化/查找/累加/清除/迁移/prune、v1 编解码 round-trip（中文/`|` key/排序）、旧格式兼容、未知版本/损坏/非法时间/过期/非法 base64 安全降级、`normalizeStore` 清洗、`Candidate.labelWithFailure`。
- 回归：`CastDeviceSwitchHarness` 63 PASS/0 FAIL、`CastInterruptedSwitchHarness` 116 PASS/0 FAIL、`CastHistorySwitchHarness` 107 PASS/0 FAIL、`CastSenderIdentityHarness` 25 PASS/0 FAIL（`cast-switch-harness.log`、`cast-interrupted-switch-harness.log`、`cast-history-switch-harness.log`、`cast-sender-identity-harness.log`）。

## 四、真机验证（2027-01-01 初始，2027-01-02 五机收尾完成，静音/音量 0）

- **2020ba9a → 不可达手动设备真实失败**：经 `run-as` 注入 `10.255.255.1:49152`、`192.168.0.254:49152` 手动设备，LanPortal `/api/cast/start` 触发：
  - 黑洞 IP：`SocketTimeoutException` → `interrupted`，`detail=接收端投递失败：SetAVTransportURI 失败：SocketTimeoutException`，`advice=连接超时，接收端可能被系统后台冻结。建议：…4）仍失败可点「切换设备续播」改用其他在线设备。`（`fail-timeout-response.log`）。
  - 设备列表 `超时测试设备` 出现 `failureTag=上次连接超时 · 刚刚 · 可能被系统后台冻结`（`fail-timeout-devices.log`）；`shared_prefs/cast_failure_hints.xml` 持久化 `TIMEOUT_FROZEN`（`_2020_failure_prefs_timeout.xml`）；首页「投屏已中断」卡显示 `失败提示：连接超时，接收端可能被系统后台冻结…`（截图 `02_2020_home_timeout_fail.png`/`.xml`）。
  - 端口拒绝场景分类 `REFUSED`，设备列表 `上次连接被拒绝 · 刚刚 · 端口未监听/接收端未打开`（`fail-devices-after.log`、`fail-start-response.json`、`01_2020_home_after_fail.png`）。
- **成功后清除标记**：平板 HEY2 接收端被 `am force-stop` 后投屏失败 `ConnectException`，设备列表出现 `上次连接被拒绝 · 1 分钟前 · 端口未监听/接收端未打开`（`fail-pad-offline.log`、`fail-pad-after-relaunch-devices.log`）；重启平板接收端并投屏成功 `PLAYING`，`failureTag` 变为空、失败记录清除（`success-clear-pad.log`）；已置音量 0/静音并停止投屏。
- **五台最终统一升级**：2027-01-01 22:27 曾因 Windows 外部 USB Hub 下游 4 台有线设备同时消失、平板无线离线、V2055A 安全锁屏阻塞其余四台升级；2027-01-02 08:15 五台全部恢复在线并完成升级/收尾，详见文末「六、2027-01-02 补记」。

## 五、Gitee Release 与清理

- Release：`https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.167`，标题 `v3.5.167 投屏失败原因识别与接收端离线/冻结引导（含设备上次失败标记）发版`。
- 13 附件：manifest `4506713` + parts `4506880,4506883,4506888,4506899,4506902,4506907,4506908,4506911,4506913,4506914,4506919,4506922`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192386514 manifest_sha256=b40429cb2add1ffa10ef994074f0eb81781e0b02af8aad3405462cee6b300034`（`release-verify.log`、`upload.log`、`finish.log`）。
- 因 Gitee 仓库附件 1 GB 配额（rootfs/tpl/lib 大附件占多数），上传新分卷前清理 v3.5.166 旧 13 个 APK 附件（`cleanup-35166.log` 剩 0），保留 Release 页面与本地 `artifacts/3.5.166-main/AgentOS-3.5.166-debug.apk`。
- 清理 `build-35166/` 与 `artifacts/apk-parts-3.5.166/`，保留 `build-35167/`、`artifacts/apk-parts-3.5.167/`；清理后 D 盘剩余约 52.28 GB。

## 六、2027-01-02 补记：五机升级与收尾完成（解除 01-01 阻塞）

- **连接恢复**：2027-01-02 08:15 起 `2020ba9a`（USB）、`d803a8e7`（USB）、`KBUSQGGE998HH6R4`（USB）、V2055A 固定无线 `192.168.0.141:5555`、平板固定无线 `192.168.0.142:5555`（USB `A3FEUN4104H03842` 显示 offline，全程只用无线 `-s 192.168.0.142:5555`，未并发操作同一台）五台均 `adb device` 在线。2020 先前已升级 3.5.167/458；本次补齐 d803、KBUS、V2055A、平板四台升级。
- **平板 HEY2 升级（荣耀风险确认 + 锁屏密码）**：08:19 通过 UI 自动化走完 `PackageInstallerActivity`（`继续`）→ 荣耀风险页勾选「已了解此应用未经荣耀应用市场检测，可能存在风险。」→ `继续安装` → `UnifiedAuthenticationDialogActivity` 输入锁屏密码 `250601` 并回车；08:19:16 `lastUpdateTime` 更新，`versionName=3.5.167 / versionCode=458`（`install-pad-main167-0202.log`，`_pad_chk.xml`）。安装成功后点「完成」关闭安装器。
- **d803 / KBUS / V2055A 升级**：三台均为 vivo `PackageInterceptActivity` 安全守护页点「继续安装」后安装成功——d803 08:20:23、KBUS 08:21:34、V2055A 08:22:19，均 `3.5.167/458`（`install-d803-main167-0202.log`、`install-KBUS-main167-0202.log`、`install-V2055A-main167-0202.log`）。
- **2020ba9a 收尾**：
  - `am force-stop com.agentos.vmprobe`，确认 `pidof` 无输出（主 App 已停止）。
  - `run-as` 恢复 `shared_prefs/cast_manual_devices.xml` 为 `items=[]`（测试前备份 `_2020_manual_prefs_before.txt` 即空列表结构）；删除 `shared_prefs/cast_failure_hints.xml`；`cast_device_meta.xml` 的 `last_used` 移除 `manual:192.168.0.254:49152`、`manual:10.255.255.1:49152` 两个测试 key，保留真实接收端 UDN 记录（`_2020_manual_clean.xml`、`_2020_meta_clean.xml`）。
  - 通过桌面第 2 页「AgentOS 投屏」图标（tap 170,1722）将接收端 1.0.33 切回前台首页（`mCurrentFocus` 为 `com.agentos.castreceiver/.app.MainActivity`，`am start` 仍报 4002 故用桌面图标）。
- **五台最终核对（静音/媒体音量 0，接收端 1.0.33 未改动）**：

| 设备 | 地址 | 主 App | `base.apk` SHA-256 | 声明权限 | 接收端 | `desc.xml` | 音量/静音 | 电量 | 最终前台与截图 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a | 192.168.0.7 | 3.5.167/458 | `b40429cb…300034` 一致 | 14 项声明全在（安装请求 15 项含系统隐式 `ACCESS_MEDIA_LOCATION`） | 1.0.33 | 200 / 1780 B | 0 / Muted true | 99% | 接收端首页 `final_2020_recv_1.0.33.png` |
| d803a8e7 | 192.168.0.3 | 3.5.167/458 | `b40429cb…300034` 一致 | 14 项声明全在，无额外 | 1.0.33 | 200 / 1779 B | 0 / Muted true | 96% | 接收端首页 `final_d803_recv_1.0.33.png` |
| KBUSQGGE998HH6R4 | 192.168.0.4 | 3.5.167/458 | `b40429cb…300034` 一致 | 14 项声明全在（+系统隐式 `ACCESS_MEDIA_LOCATION`） | 1.0.33 | 200 / 1788 B | 0 / Muted true | 100% | 接收端首页 `final_KBUS_recv_1.0.33.png` |
| V2055A | 192.168.0.141 | 3.5.167/458 | `b40429cb…300034` 一致 | 14 项声明全在（Android 14 系统另拆分/隐式 `READ_MEDIA_*`、`ACCESS_MEDIA_LOCATION`） | 1.0.33 | 200 / 1780 B | 0 / Muted true | 100% | 接收端首页 `final_V2055A_recv_1.0.33.png` |
| 平板 HEY2-W09 | 192.168.0.142 | 3.5.167/458 | `b40429cb…300034` 一致 | 14 项声明全在（Android 15 系统另拆分/隐式 `READ_MEDIA_*`、`ACCESS_MEDIA_LOCATION`、`GET_INSTALLED_APPS`） | 1.0.33 | 200 / 1792 B | 0 / Muted true | 72% | 接收端首页 `final_PAD_recv_1.0.33.png` |

  - 说明：5 台 `dumpsys package` 的 `requested permissions` 均完整包含 APK manifest 的 14 项声明，无缺失；较新 Android 版本额外列出的 `ACCESS_MEDIA_LOCATION`/`READ_MEDIA_*`/`GET_INSTALLED_APPS` 为系统对 targetSdk 28 legacy 存储权限的自动映射/隐式权限，非 App 新增危险权限。APK 清单仍为 14 项，与 3.5.166 aapt 对比 `PERM_DIFF=EMPTY`。
  - 证据：`artifacts/3.5.167-main/final5-sha-perms-20270102.txt`、`final5-desc-status-20270102.txt`、`final5-state-20270102.txt`、`final_*_recv_1.0.33.png`、`final5-desc-*.xml`。
- **遗留**：01-01 的 USB Hub 掉线/安全锁屏阻塞已全部解除；可选补充「设备列表/切换弹窗/历史弹窗原生 UI 失败标记逐项截图」仍未专门补拍（已具备 API 设备列表、首页中断卡与持久化证据），不影响发版与功能验收。
