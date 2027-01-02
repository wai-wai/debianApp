# 3.5.173 / 464 夜间真机回归：投屏设备收藏/置顶与排序增强

日期：2027-01-02。主 App `3.5.173/464`；接收端保持 `1.0.37/38` 不改。全程媒体音量 0/静音（KBUS 投屏音量 0/静音；V2055A/PAD/PE/X500 speaker 0）。

## 1. 主机测试与构建

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `CastFavoriteHarness`（新增纯 JVM） | **100 PASS / 0 FAIL** | `artifacts/3.5.173-main/CastFavoriteHarness.log`、`CastFavoriteHarness-compile.log` |
| 回归 `CastReceiverPrefsHarness` | 218 / 0 | `artifacts/3.5.173-main/CastReceiverPrefsHarness.log` |
| 回归 `CastSleepTimerHarness` | 275 / 0 | 同上 |
| 回归 `CastDeviceSwitchHarness` | 63 / 0 | 同上 |
| 回归 `CastInterruptedSwitchHarness` | 116 / 0 | 同上 |
| 回归 `CastHistorySwitchHarness` | 107 / 0 | 同上 |
| 回归 `CastFailureHintPolicyHarness` | 168 / 0 | 同上 |
| 回归 `CastSenderIdentityHarness` | 25 / 0 | 同上 |
| clean 离线构建 | 成功（`main-build.log`） | `artifacts/3.5.173-main/AgentOS-3.5.173-debug.apk` |
| APK | 192,435,666 B；SHA-256 `6c856a113185ab438eff79af2a66c6b49eeef12e69361aa4070bb9c808ddcff8`；MD5 `1ea8a1fa38c85004fe0de9c2283bf30a`；464/3.5.173；manifest 14 权限不变 | APK、manifest |
| 12 分卷 | `artifacts/apk-parts-3.5.173/` manifest + part0..11；重组 `192435666 True` | `split.log`、manifest |
| Gitee `v3.5.173` 13 附件 | 匿名逐卷 HTTP 200 / size / sha256 全匹配；下载重组 SHA-256 = `6c856a11…cff8` | `release-verify.log` |
| Gitee 历史资源 | `lib=1`（46,607,425 B SHA-256 `391aec…f2b3526` 匿名 200）；`tpl=19`（pairdrop 12,686,850 B `98c5a6…3dd58a6` 匿名 200）；`rootfs=3`（重组 148,121,806 B `00fd10…cb90c5` 匹配） | `release-verify.log`、`rootfs-verify.log`、`release-counts.log` |
| 旧附件清理 | 删除 `v3.5.172` 13 附件（先本地校验 12 卷 + APK 哈希一致）；`v3.5.172=0`、`v3.5.171=0` | `delete-old-35172.log`、`release-counts.log` |
| 接收端 | 保持 1.0.37/38：APK 5,764,686 B，SHA-256 `5dff065ae27ec352ffd36cc02d8935774968bab533fd38c19f981bd7703abc5e`；MD5 `96ba1c7e9cc497a1a750bb00a5ddffe9`；12 权限不变 | `artifacts/castreceiver-1.0.37/`（未重编） |

## 2. 真机 E2E（KBUS 3.5.173/464 → V2055A 接收端 1.0.37，音量 0）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 投屏准备 | `clip/clip2/clip3` 队列投 V2055A；`active=true / PLAYING / volume=0 / muted=true / nextPrefetched=true` | `final-cast-cleanup.log`、`final_cast_status.json` |
| 无效请求 | 缺 udn 400、超长 601 400、非法 favorite 400、未知 key 404 中文，无崩溃/无幽灵收藏 | `fav-e2e.log` |
| 单收藏与排序 | 收藏 V2055A 后 `devices[0]` favorite=true；重复收藏幂等 `changed=false` 中文；取消后恢复原顺序 | `fav-e2e.log`（35 PASS / 0 FAIL） |
| 多收藏 | PAD + d803 同时收藏占前二，最近使用的非收藏 V2055A 排第三；取消 PAD 后 d803 仍第一；全取消恢复 base 顺序 | `fav-e2e.log`、`fav-e2e-run2.log` |
| 手动改地址迁移 | 手动添加 PAD→收藏 PAD→`/api/cast/devices/update` 改地址为 V2055A→收藏迁移到 V2055A UDN、旧 PAD key 清除 | `fav-e2e.log`（`AFTER_MIGRATE`） |
| 删除手动清理收藏 | 删除手动 V2055A→收藏清除、已发现 V2055A 仍在线 unfavorite、原 d803 手动项未受影响、无幽灵 key | `fav-e2e.log`（`AFTER_REMOVE`） |
| force-stop 重启保留 | `cast_device_meta.xml` favorites JSON 保留；强停重开 Portal 可达、PAD/d803 仍置顶；之后清理收藏 | `fav-e2e.log`（`META_BEFORE_RESTART`、`AFTER_RESTART`） |
| HTTP 首页/预览 | 未修改 `/api/cast/devices` 既有字段语义，新增 `favorite`；预览页收藏 UI/JS 全部存在 | `fav-e2e.log`、`portal_preview.html` |
| 历史候选优先收藏 | 原设备 V2055A 被排除；收藏 PAD 后 `★ 收藏 · AgentOS-HEY2` 第一且 favorite=true；取消恢复原序 | `fav-candidates.log`、`21_native_candidates_favorite.png` |
| 中断候选优先收藏 | 收藏 PAD 后排第一 `INT_PRIORITY_OK=True` | `fav-int-candidates-run.log` |
| 原生候选 UI | 最近历史→换设备续播弹窗：`★ 收藏 · AgentOS-HEY2（192.168.0.142）· 14 ms` 第一、vivo X21A 第二，V2055A 排除 | `20_history_dialog.png`、`21_native_candidates_favorite.png`、`cand_dialog_ui.xml` |
| LanPortal 真实 UI | 浏览器点「★ 收藏/取消收藏」：下拉首项 `★ 收藏 · AgentOS-HEY2 · 在线 · 7 ms`；UI 点取消收藏后 vivo X21A 第一、V2055A 第二、HEY2 最后且无 ★；再点收藏恢复置顶 | `30_portal_fav_row_options.png`、`31_portal_fav_after_ui_unfav.png`、`32_portal_fav_after_ui_refav.png`、`portal-fav-ui.log` |
| 接收端播放 | V2055A `desc.xml` 200、状态 PLAYING、音量 0/静音；测试后未重编接收端 | `final-verify-3.5.173.log`、`final_cast_status.json` |

说明：原生设备列表 `SiteView` 收藏入口在代码/编译与 `CastFavoriteHarness` 接线检查覆盖；真机直接可走通的同源原生候选弹窗与 LanPortal 预览页均已截图，宿主页与同一套策略/Bridge 共用排序/收藏后端。`SiteView` 需从内置 WebView 播放页投屏按钮进入，本轮未进入 maccms 页面；列为后续 UI 走查增强项。

## 3. 设备升级与最终核对（5 台在线 PASS；2020/d803 离线）

证据：`artifacts/3.5.173-main/final-verify-3.5.173.log`、`final-verify-run.log`。

| 设备 | 主 App 3.5.173/464 | 接收端 1.0.37/38 | 最终核对 |
| --- | --- | --- | --- |
| KBUS（Android 12 API31） | SHA `6c856a11…cff8` 匹配 | SHA `5dff065a…3abc5e` 匹配 | PASS：manifest 14 权限无缺项；recv 12 权限、Muted+speaker 0；主界面截图 `10_kbus_main_home.png` |
| V2055A（Android 14 API34） | SHA 匹配 | SHA 匹配 | PASS：main/recv 权限、Muted+speaker 0、desc 200；截图 `final5_V2055A_main_3.5.173.png` |
| PAD HEY2-W09（Android 14 API34） | SHA 匹配 | SHA 匹配 | PASS：main/recv 权限、Muted+speaker 0、desc 200 |
| PE-TL10（API23/armeabi-v7a，83%） | 保留 3.6.78 未覆盖 | SHA 匹配（pull 计算） | PASS（仅接收端）：12 权限、Muted+speaker 0、IP 192.168.0.21 desc 200 |
| 乐视 X500（API23/arm64-v8a，96%） | 保留 `com.agentos.vmprobe 3.6.94` 未触碰 | SHA 匹配（pull 计算） | PASS（仅接收端）：12 权限、speaker 0、IP 192.168.0.9 desc 200 |
| 2020ba9a（`.7:5555` 拒绝） | 离线 | 离线 | 本轮未计 PASS；上轮 3.5.172 已核对；待上线补装 3.5.173 |
| d803a8e7 | 离线（`192.168.0.3:5555` 拒绝） | 离线 ADB（LAN desc 200） | 本轮未计 PASS；待恢复后补 3.5.173 + 1.0.37 核对 |

权限说明：APK manifest 14 项与 3.5.172 完全一致；Android 12/14 的 `dumpsys package` requested 会由系统隐式映射追加 `ACCESS_MEDIA_LOCATION`、`READ_MEDIA_*`，不属于 manifest 新增（历史版本同样存在）。
