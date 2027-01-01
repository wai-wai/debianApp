# 夜间回归记录：主 App 3.5.165/456（历史记录「换设备续播」）

日期：2027-01-01（Asia/Shanghai）
范围：主 App 3.5.165/456；接收端保持 1.0.32/33，不改协议/权限，不重发。全程媒体音量 0/静音。

## 1) 主机测试（纯 JVM）
- `CastHistorySwitchHarness` 新增：107 PASS / 0 FAIL（`artifacts/3.5.165-main/cast-history-switch-harness.log`）。
- 回归 `CastInterruptedSwitchHarness`：116 PASS / 0 FAIL（`cast-interrupted-switch-harness.log`）。
- 回归 `CastDeviceSwitchHarness`：63 PASS / 0 FAIL（`cast-switch-harness.log`）。

## 2) 构建/权限/分卷
- clean 离线构建：`gradlew.bat --offline --init-script artifacts/_build35165.gradle clean :app:assembleDebug --no-daemon` → BUILD SUCCESSFUL in 1m 7s（`artifacts/3.5.165-main/build.log`）。
- 最终 APK：192,370,130 B；SHA-256 `6f6e9c8b229e55a9ea3207fa631f2dd62d5c640ee02760f3b474f9ea3b04172f`；MD5 `1ed1e83904863bad8d9359f9b3d1ac94`；versionCode 456 / versionName 3.5.165，minSdk 26 / targetSdk 28。
- 权限：`aapt dump permissions` 与 3.5.164 完全一致（`PERM_DIFF=EMPTY`；14 项 uses-permission，无新增危险权限，无 `.so`）。
- 分卷：`artifacts/apk-parts-3.5.165/` manifest + part0..11（末卷 7,820,754 B），本地重组 SHA-256 一致，12 分卷。

## 3) 真机回归（2020ba9a 为主，2020/d803/V2055A/KBUS/平板在线）
### 3.1 LanPortal UI 真点击：原 V2055A 历史（离线原设备）切 d803
- 2020 历史 `lp-mycwtwf1-1`（v1.mp4，pos 6000/dur 80000，队列 v1/v2，interrupted）；强制 `am force-stop com.agentos.castreceiver` 停掉 V2055A 模拟离线，候选接口返回 `originalOffline=true / originalNote="原设备 V2055A 当前离线，不可选"`，候选 3 个其他在线接收端（`candidates-v2055a-offline.json`）。
- Edge headless CDP 打开 LanPortal 页面实际点击该行「换设备续播」：弹窗显示原设备离线不可选、续播位置 0:06、队列共 2 项下一项 matrix/v2.mp4、自动连播开启、静音/音量 0 说明；选择 vivo X21A 点击「开始续播」成功。截图 `2020_history_switch_modal.png`、`2020_history_switch_after_click.png`、`2020_lanportal_history_switched.png`（`ui-history-switch.log`、`ui-history-modal.json`、`ui-history-after.json`）。
- 随后恢复 V2055A 在线，`desc.xml` HTTP 200。

### 3.2 全链路 API E2E（最终证据 23 PASS / 0 FAIL）
- `history_switch_e2e.py` 对 V2055A 历史 `lp-mycwp909-2` 切到 d803：PLAYING、`resumedFromMs=6000/startMsApplied=true`、位置前进、`volume=0/volumeKnown=true/muted=true`、队列 v1/v2、`nextRel=matrix/v2.mp4/nextPrefetched=true`、SOAP d803 PLAYING/URI v1.mp4/RelTime 约 12s/volume 0/mute 1；历史更新为 vivo X21A / 192.168.0.3 / UDN `uuid:de82f99a-0136-3a5d-8876-ce5c7723fdb0` / playing / pos6000；另一条 V2055A 历史保持不变；2020 私有目录未产生 `files/cast_interrupted*`（与 3.5.164 中断上下文隔离）。
- 失败路径：目标为原设备返回 409「…不能选择原设备」、目标不存在 404、缺 udn 400，历史均严格不变；停止后 active=false，同条历史保留队列/AutoNext 且状态 stopped（`history-switch-e2e.log/json`）。
- 说明：首次离线测试 22 PASS/1 FAIL，仅因测试期望离线原设备返回 409 而实际正确返回 404「目标接收端不在当前搜索列表」；日志保留为 `history-switch-e2e-first-run.log/json`。

### 3.3 最终 clean 构建 + 主 App 首页原生 UI 实测
- 首轮最终验证发现主 App 首页「最近投屏历史」→「换设备续播」候选弹窗在 vivo Android 10 上仅显示 message 不显示单选列表（`setMessage` + `setSingleChoiceItems` 组合）；已改为 ScrollView + RadioGroup 自定义视图并重新 clean 构建（最终 APK SHA-256 `6f6e9c8b…4172f`）。
- 最终 APK 安装到 2020 后实测：桌面主 App 图标 → 首页「正在投屏与最近使用」→ 电脑访问弹窗「最近投屏历史」→ 第一条可续播历史「换设备续播」：弹窗显示历史 v1.mp4、原设备 vivo X21A 已排除、续播位置 0:12、队列共 2 项下一项 matrix/v2.mp4、自动连播开启、静音/音量 0；候选列表可见 `V2055A（192.168.0.141） · 13 ms`、`V1921A（192.168.0.7） · 9 ms`，选择 V2055A 点击「开始续播」成功：状态 `PLAYING`、位置 12000→16000ms、`resumedFromMs=12000/startMsApplied=true`、`volume=0/volumeKnown=true/muted=true`、`nextPrefetched=true`、`nextRel=matrix/v2.mp4`；历史 `lp-mycwp909-2` 更新为 V2055A / 192.168.0.141 / UDN `uuid:c5a4760b-11ff-3508-835b-0e56e9ca92b8` / playing / pos12000 / queue 2 项 / AutoNext true。停止后 active=false，历史 stopped / pos43000 / 队列与 AutoNext 保留（`final-ui-stop-verify.log`、`status-final-after-ui-switch.json`、`history-final-after-ui-switch.json`）。
- 截图：`2020_final_home.png`、`2020_final_history_list.png`、`2020_final_candidates.png`、`2020_final_switch_started.png`、`2020_final_switch_after.png`、`2020_final_state.png`、`2020_final_state_d803.png`。

## 4) 五机升级与最终一致状态（`final-device-audit.log`）
| 设备 | 主 App | base.apk SHA-256 | 接收端 | desc.xml friendlyName | 媒体音量 | 前台/首页 |
| --- | --- | --- | --- | --- | --- | --- |
| 2020ba9a (.7) | 3.5.165/456 | 6f6e9c8b…4172f | 1.0.32 | 200 V1921A | 0 | 接收端首页（主 App 已 force-stop） |
| d803a8e7 (.3) | 3.5.165/456 | 同上 | 1.0.32 | 200 vivo X21A | 0（扬声器 0，Muted=true） | 接收端首页 |
| KBUS (.4) | 3.5.165/456 | 同上 | 1.0.32 | 200 AgentOS-V1986A（自定义名保留） | 0 | 接收端首页 |
| V2055A (.141) | 3.5.165/456 | 同上 | 1.0.32 | 200 V2055A | 0 | 接收端首页 |
| 平板 HEY2-W09 (.142) | 3.5.165/456 | 同上 | 1.0.32 | 200 AgentOS-HEY2（自定义名保留） | 0 | 接收端首页 |

- 五机安装后设备内 `base.apk` 均拉取核对 SHA-256 与本地最终 APK 一致（192,370,130 B）；权限与 3.5.164 一致。
- 已清理 2020 测试共享目录 `files/rootfs/root/share/matrix` 与 `/data/local/tmp/matrix`；五机主 App 已 force-stop，接收端前台默认首页；音量全部 0。
- 测试过程中设备电量 2020 100% / d803 70% / KBUS 100% / V2055A 100% / 平板 76%，无低电停测。

## 5) 剩余项/说明
1. Gitee Release `v3.5.165` 13 附件匿名逐卷校验通过：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192370130 manifest_sha256=6f6e9c8b…4172f`（manifest `4504702` + parts `4504706..4504750`）；已清理 v3.5.164 旧 13 附件（Release 页面保留）。
2. 修复：主 App 首页历史换设备续播候选弹窗在 vivo Android 10 上不显示单选列表（改为自定义 ScrollView+RadioGroup）；最终 APK 已真机验证。
3. 接收端保持 1.0.32/33 不重发；无协议改动；KBUS/平板自定义名保持不变。
4. 发版后按约定清理过期 `build-35164/` 与 `artifacts/apk-parts-3.5.164/`，保留当前 `build-35165/` 与 `artifacts/apk-parts-3.5.165/`。
