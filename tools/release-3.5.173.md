# v3.5.173 / 464 发布记录：投屏设备收藏/置顶与排序增强

日期：2027-01-02。主 App `3.5.173/464`；接收端保持 `1.0.37/38` 不改（无协议/端口改动）。全程媒体音量 0/静音。

## 1. 产物

| 项目 | 值 |
| --- | --- |
| APK | `AgentOS-3.5.173-debug.apk`，192,435,666 B |
| versionName / versionCode | `3.5.173` / `464`，minSdk 26 / targetSdk 28 |
| SHA-256 | `6c856a113185ab438eff79af2a66c6b49eeef12e69361aa4070bb9c808ddcff8` |
| MD5 | `1ea8a1fa38c85004fe0de9c2283bf30a` |
| manifest 权限 | 14 项，与 3.5.172 完全一致；无新增权限、无 `.so` |
| 分卷 | `artifacts/apk-parts-3.5.173/`：`apk-manifest.json` + `apk.part0`…`apk.part11`（12 卷，16 MiB/卷，末卷 7,886,290 B） |
| 构建 | `gradlew.bat --offline clean :app:assembleDebug` 成功（`artifacts/3.5.173-main/main-build.log`） |
| Release | Gitee `v3.5.173`，13 附件，IDs `4519264,4519278,4519287,4519293,4519296,4519298,4519304,4519309,4519316,4519324,4519327,4519329,4519331` |

## 2. 功能实现

- **新增纯 JVM `CastFavoritePolicy`**：`MAX_FAVORITES=64`、`MAX_KEY_LEN=600`；`starPrefix/toggleMessage`；`normalizeKey/sameKey/contains/indexOf/sanitize/toggle/setFavorite/migrate/removeKey(s)`；`encode/decode`（JSON 数组，旧缺失/空/损坏/截断/非数组/控制字符/超长安全回退，兼容换行分隔旧格式并拒绝 `null/true/false/undefined` 垃圾）；`RankItem/bucket/compareRank/sortRank/compareCandidate/sortDescription`。
- **`CastManualStore`**：`cast_device_meta` 新增 `favorites`；`remove` 删除手动设备清理收藏；`setFavorite(ctx, rawKey, desired)` 处理空/超长/控制字符 400、未知 key 不进收藏、上限 64 返回 409 中文、幂等返回 changed/message；`migrateAliasLocked` 在手动设备地址变更/重复添加时同步 `CastFavoritePolicy.migrate`；与 aliases/last_used/last_key/last_at/last_device 完全兼容。
- **`CastDeviceSwitchPolicy`**：`Candidate` 新增 `favorite` 字段及 10 参构造（旧 8/9 参构造保持兼容，默认 false）；`labelWithFavorite()`；`rankCandidates` 使用 `compareCandidate`（收藏优先 → lastUsedAt → lastUsed → 延迟 → label）；`eligible` 仍只允许在线且排除原故障设备。
- **`LanCastBridge`**：`DeviceInfo.favorite` 注入；`sortDevices` 使用 `CastFavoritePolicy.RankItem/compareRank`（桶：在线收藏 → 其他在线 → 离线收藏 → 其他离线；桶内 lastUsedAt desc → lastUsed → latency → name/key，大小写无关）；`favoriteDevice(ctx, udn, desiredRaw)` 支持空=切换、`1/0/true/false/on/off/yes/no/fav/unfav`，校验空/超长/控制字符，未知设备 404 中文；成功后失效缓存并重排；`switchCandidates`/`historyDeviceCandidates` 透传 favorite；`devicesJson` 输出 `favorite`。
- **原生 UI**：`SiteView` 设备列表长按切换收藏，设备弹窗新增「★ 收藏/取消收藏」与选择管理弹窗；成功中文 Toast 并本地 `resortDevices` 刷新行（不重新 SSDP）；行文本 `★ 收藏 · ` 前缀，离线设备保留显示并标「离线」；`MainActivity` 中断/历史续播候选透传 favorite 并加 `★ 收藏 · ` 标签。
- **LanPortal**：`POST /api/cast/devices/favorite`（form `udn/key` + `favorite` 可空=切换），旧数据/非法值/长度安全回退中文错误；`devices`、`switch candidates`、`history candidates` JSON 输出 `favorite`；预览页新增「★ 收藏/取消收藏」按钮与 `castFavRow` 选择行（`castFavSel/castFavOn/castFavOff/castFavCancel`、`fillFavSel`、`doFavorite`）；`deviceLabel` 与下拉选项显示 `★ 收藏 · ` 前缀并置顶，失败不误报，取消恢复原顺序。
- **兼容性**：通知动作、睡眠定时、画面与字幕、音量/Seek/队列/换设备/中断/历史/上一项/失败提示路径均未改语义；接收端无改动。

## 3. 主机测试

| Harness | 结果 | 日志 |
| --- | --- | --- |
| `CastFavoriteHarness`（新增，纯 JVM 单元 + 接线检查） | **100 PASS / 0 FAIL** | `artifacts/3.5.173-main/CastFavoriteHarness.log` |
| 回归 `CastReceiverPrefsHarness` | 218 / 0 | `CastReceiverPrefsHarness.log` |
| 回归 `CastSleepTimerHarness` | 275 / 0 | `CastSleepTimerHarness.log` |
| 回归 `CastDeviceSwitchHarness` | 63 / 0 | `CastDeviceSwitchHarness.log` |
| 回归 `CastInterruptedSwitchHarness` | 116 / 0 | `CastInterruptedSwitchHarness.log` |
| 回归 `CastHistorySwitchHarness` | 107 / 0 | `CastHistorySwitchHarness.log` |
| 回归 `CastFailureHintPolicyHarness` | 168 / 0 | `CastFailureHintPolicyHarness.log` |
| 回归 `CastSenderIdentityHarness` | 25 / 0 | `CastSenderIdentityHarness.log` |

## 4. 真机 E2E（KBUS 3.5.173/464 发送 → V2055A 接收端 1.0.37，音量 0/静音）

- **API/E2E**：`artifacts/3.5.173-main/fav-e2e-run2.log` **35 PASS / 0 FAIL**：
  - 投屏活动（PLAYING，volume=0，muted=true）下初始 3 台接收端（V2055A / PAD / d803）。
  - 校验：缺 udn 400、超长 601 400、非法 flag 400、未知 key 404 中文。
  - 单收藏：V2055A 置顶 favorite=true；重复点幂等 `changed=false` 中文「已在收藏」；取消收藏恢复原始顺序（最后使用排序）。
  - 多收藏：PAD + d803 同时收藏占据前二（收藏在线优先），最近使用的非收藏 V2055A 排第三；取消 PAD 后 d803 仍第一；全部取消恢复原顺序。
  - 手动设备：添加 PAD→收藏→更新地址为 V2055A（`/api/cast/devices/update`）→收藏迁移为新 UDN、旧 PAD key 清除→删除手动 V2055A→收藏清理、已发现 V2055A 仍在线 unfavorite、原 d803 手动项未受影响。
  - 持久化：force-stop 重启后 `cast_device_meta.xml` 中 `favorites` JSON 保留，PAD/d803 仍置顶。
  - Portal 预览 HTML 包含全部收藏 UI/标签/提示文案。
- **历史/中断候选**：
  - 历史候选（`/api/cast/history/switch/candidates?id=lp-mye9kror-4`）：先 d803 后 PAD，原设备 V2055A 被排除；收藏 PAD 后 PAD 第一且 favorite=true；取消恢复原序（`fav-candidates.log` `RESULT ok_base=True ok_fav=True ok_restore=True`）。
  - 中断候选（`/api/cast/switch/candidates`）：收藏 PAD 后排第一，`INT_PRIORITY_OK=True`（`fav-candidates.log`）。
- **原生 UI 截图**：`20_history_dialog.png`（最近投屏历史）、`21_native_candidates_favorite.png`（换设备续播候选弹窗：`★ 收藏 · AgentOS-HEY2（192.168.0.142） · 14 ms` 排第一，`vivo X21A` 第二，原设备 V2055A 已排除）。
- **LanPortal 真实 UI（浏览器）**：`30_portal_fav_row_options.png`（收藏行下拉第一项 `★ 收藏 · AgentOS-HEY2 · 在线 · 7 ms · 192.168.0.142`，后跟 vivo X21A、V2055A）；`31_portal_fav_after_ui_unfav.png`（点取消收藏后 vivo X21A 第一、V2055A 第二、AgentOS-HEY2 无 ★ 排最后）；`32_portal_fav_after_ui_refav.png`（点 ★ 收藏后恢复置顶）；`portal-fav-ui.log`。
- **最终播放/接收端**：`final-cast-cleanup.log`、`final_cast_status.json`：V2055A 投屏 `active=true / state=PLAYING / volume=0 / muted=true / nextPrefetched=true`，`desc.xml` HTTP 200。
- 说明：本轮未重新安装/重编接收端；接收端 1.0.37/38 APK 5,764,686 B、SHA-256 `5dff065a…3abc5e` 与上一版一致。

## 5. 设备升级与最终核对（5 台在线；2020/d803 离线）

证据：`artifacts/3.5.173-main/final-verify-3.5.173.log`。

| 设备 | OS/API/ABI | 电量 | 主 App | 接收端 1.0.37/38 | 结果 |
| --- | --- | --- | --- | --- | --- |
| KBUS（V1986A） | Android 12 / API31 / arm64-v8a | 100% | 3.5.173/464 SHA `6c856a11…cff8` 匹配 | SHA `5dff065a…3abc5e` 匹配、12 权限、Muted+speaker0 | PASS（desc 因未启动接收端超时，未计缺失） |
| V2055A | Android 14 / API34 / arm64-v8a | 58% | 3.5.173/464 SHA 匹配 | SHA 匹配、12 权限、Muted+speaker0 | PASS；desc 200；截图 `final5_V2055A_main_3.5.173.png` |
| PAD HEY2-W09 | Android 14 / API34 / arm64-v8a | 100% | 3.5.173/464 SHA 匹配 | SHA 匹配、12 权限、Muted+speaker0 | PASS；desc 200 |
| PE-TL10 | Android 6 / API23 / armeabi-v7a | 83% | 保留 3.6.78（未覆盖） | SHA 匹配、12 权限、Muted+speaker0 | PASS（仅接收端）；desc 200 |
| 乐视 X500 | Android 6 / API23 / arm64-v8a | 96% | 保留 `com.agentos.vmprobe 3.6.94`（未触碰） | SHA 匹配、12 权限、speaker0 | PASS（仅接收端）；desc 200 |
| 2020ba9a | — | — | `192.168.0.7:5555` 拒绝 | — | 离线未计 PASS；上轮 3.5.172 已核对，待上线补 3.5.173 |
| d803a8e7 | — | — | USB/无线离线 | LAN `192.168.0.3:49152/desc.xml` 200 | 离线未计 PASS，待恢复后补 3.5.173+1.0.37 核对 |

权限说明：APK manifest 14 项无缺项；Android 12+ dumpsys 会由系统隐式附加 `ACCESS_MEDIA_LOCATION`、API34 附加 `READ_MEDIA_*` 拆分项（与上一版相同），不属于 manifest 新增权限。接收端 12 项含 `USE_FULL_SCREEN_INTENT` 与 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

## 6. Gitee Release、配额与清理

- 旧 `v3.5.172` 13 附件删除前，先本地校验 `artifacts/apk-parts-3.5.172/` 的 12 卷 size/sha256 与 APK SHA-256 `11b5bc5a…d9791ca1` 全部一致（备份保留）；随后仅删除 v3.5.172 的 13 个附件（`delete-old-35172.log`，释放约 192.4 MB）。
- 上传 `v3.5.173` 13 附件成功（`upload-0-10.log`、`upload-10-13.log`），绑定并保存（`bind13.log`）；未动 `lib`/`tpl`/`rootfs`。
- 匿名逐卷校验（`release-verify.log`）：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192435666`，下载重组 SHA-256 与 APK 完全一致；历史 `lib/maccms10-clean.sql.gz` HTTP 200 46,607,425 B SHA-256 `391aec…f2b3526` 匹配；`tpl/pairdrop-1.11.5-bundle.tar.gz` HTTP 200 12,686,850 B SHA-256 `98c5a6…3dd58a6` 匹配；`rootfs` 3 附件 HTTP 200 重组 148,121,806 B `00fd10…cb90c5` 匹配（`rootfs-verify.log`）。
- 最终计数（`release-counts.log`）：`v3.5.173=13`、`v3.5.172=0`、`v3.5.171=0`、`lib=1`、`tpl=19`、`rootfs=3`。
- 本地备份保留：`artifacts/3.5.172-main/AgentOS-3.5.172-debug.apk` 与 `artifacts/apk-parts-3.5.172/`；历史 `lib`/pairdrop/legacy_tpl_backup 未动。
- 清理：已删除过期 `build-35172/`、`artifacts/apk-parts-3.5.172/`；旧版 APK 与 manifest 备份保留于 `artifacts/3.5.172-main/AgentOS-3.5.172-debug.apk`、`apk-manifest-3.5.172.json`；保留当前 `app/build`、`artifacts/apk-parts-3.5.173/`、`artifacts/3.5.173-main/`、`artifacts/castreceiver-1.0.37/`。

## 7. 提交

- 主仓 `master` 已提交并推送（功能初始提交 `83ed5cf`；文档/notes 最终提交见远端 HEAD），tag `v3.5.173` 已更新到最终文档提交并推送。
- cast-receiver 仓未改动，HEAD `4f50c05`、tag `castreceiver-v1.0.37` 保持。
- Gitee Release `v3.5.173` 说明已回填最终附件验证与设备核对结果。
