# v3.5.154（versionCode 445）主 App + 接收端 1.0.25（vc26）

设备本轮仍离线，以下为纯软件/主机验证结果；真机安装、播放与协议回归项已写入 `tools/night-regression-3.5.154.md`，未虚报真机通过。

## 主 App 3.5.154 / 445

### maccms 离开播放页后连续后台自动下一集（多集链）
- `CastNextResolver` 扩展：`Result` 新增当前集 `title`/`episode` 与 `NextClue`（再下一集页面 URL / Referer / UA / Cookie / 标题 / 集数）；`parse(html, base, current, ua, referer, cookie)` 产出当前集可直接播放直链与再下一集完整线索，旧三参数 `parse` 兼容。
- 新增纯 JVM `CastNextChainPolicy`：多集链状态推进、下一集候选校验（重复页面 URL / 重复直链去重，忽略 hash/大小写/末尾斜杠）、最大连续自动集数 **50** 集上限、失败/超时/无直链/解析页中文终止、显式取消（Stop/低电/新投屏/用户关闭自动连播）及 UI 文案（「后台自动连播中 · 下一集 第 N 集/标题」「后台自动连播已停止：原因」）。
- `CastService`：EP2 起自动挂载后续 clue；EP2 自然播完继续 EP3/EP4…无需重新打开 WebView（即使 Activity 重新附着，链内会话仍走后台纯 HTTP 解析）；每集写 `completed` 历史、同步标题/集数/进度；解析硬超时 10 秒；失败/无直链/超时/上限/重复均按 `completed` 中文提示并停止；旧集代理 token 在切新集前 `stopSession` 失效并重建会话。
- 通知 / 迷你条 / LanPortal 控制面板显示后台连播状态与停止原因；诊断追加「后台连播」「已连续自动连播 N 集」「下一集线索」。
- `DlnaSender`：自动连播/后台解析切集下发 `SetAVTransportURI` 时携带非标准 SOAP 请求头 `X-AgentOS-AutoNext: 1`（不影响标准 SOAP 信封与第三方客户端）；普通投屏/恢复重下仍不带该标记。

### 验证
- 新增 `BackgroundNextChainHarness`：**116/116 PASS**（连续 5 集链式推进、clue 传递、去重、50 集上限、超时/解析页/无直链分类、Stop/低电/新投屏/关闭自动连播取消、历史与 UI 文案、token 清理、AutoNext 请求头与源码接线）。
- 回归：`BackgroundNextHarness` 52 PASS；`SenderRecoveryHarness` **117/117**；`SessionRecoveryHarness` **107/107**；`CastQueueHarness` **95/95**；`AudioResumeHarness` **75/0**；`CastVolumeHarness` **114/0**；`CastSeekHarness` **106/0**；`RestoreBoundaryHarness` **62/62**。
- LanPortal 导出 JS（`recent.js` / `castui.js`）`node --check` 均 exit 0。
- 主 App clean 离线构建：`gradlew.bat -I artifacts/_build35154.gradle clean :app:assembleDebug --offline --console=plain --no-daemon`，**BUILD SUCCESSFUL**。
  - APK：`artifacts/3.5.154-main/AgentOS-3.5.154-debug.apk`，**192,261,741 B**，SHA-256 `309db395d252dbe88cd3267d0642ad39cf17b510814c220112e0a7f5f015ed8a`，MD5 `B95D086122B01AE3A0884BD25868601A`；aapt 复核 `com.agentos.vmprobe` versionCode **445** / versionName **3.5.154**，minSdk 26 / targetSdk 28 / compileSdk 35，native-code arm64-v8a。
  - 分卷：`artifacts/apk-parts-3.5.154/`（manifest + `apk.part0..11`，12 卷 / 16MiB），重组 `192,261,741 B` 且 SHA-256 与整包一致。

## 接收端 1.0.25 / vc26

- 新增 `AutoNextPolicy`：识别 `X-AgentOS-AutoNext`（大小写不敏感，`1/true/yes/on` 视为标记）；带标记 `SetAVTransportURI` 将旧当前项压入有界历史栈（上限 10），保留历史、队列/Next 预载及音量静音/用户音轨字幕偏好，不清空历史，OSD/通知「自动连播：新标题」，更新标题/进度；无标记请求仍按既有约定开启新投屏并清空队列/历史；`SetNext` 覆盖/清除、Previous/Next、错误码、快照恢复与 1.0.24 恢复交接不回归。
- 首页/自检/诊断记录「自动连播接管：<标题>，历史 N 项」。
- `:domain:test --offline`：**195 tests / 0 failures / 0 errors**（新增 13 例，旧 182 无回归）；`:app:clean :app:assembleDebug --offline` BUILD SUCCESSFUL。
- APK `artifacts/castreceiver-1.0.25/AgentOS-CastReceiver-1.0.25.apk`：**7,088,437 B**，SHA-256 `3122a2df5ec5a792a1ef661472502c536f32c714945c9b94708de3a221142b59`，MD5 `7e658ac34da3c1ebd9bb7933adbb133b`；包名 `com.agentos.castreceiver` 26 / 1.0.25，权限与 1.0.24 完全一致无新增危险权限、无 `.so`。

## 发布与未完成真机项

- 发布校验：
  - 主仓 https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.154 共 13 附件（`apk-manifest.json` ID `4482735`，`apk.part0..11` ID `4482738/4482743/4482746/4482750/4482759/4482766/4482773/4482777/4482781/4482785/4482788/4482797`）已完成匿名逐卷下载校验：`ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192261741 manifest_sha256=309db395d252dbe88cd3267d0642ad39cf17b510814c220112e0a7f5f015ed8a`，见 `artifacts/3.5.154-main/release-verify.log`；旧 `v3.5.153` 13 附件已清理 `left 0`（`artifacts/3.5.154-main/cleanup-35153.log`）。
  - 接收端 https://gitee.com/smalleryuan/debian-app-cast-receiver/releases/tag/castreceiver-v1.0.25 附件 ID `4482772`（APK）与 `4482774`（`SHA256SUMS.txt`）匿名下载校验：APK `7,088,437 B`、SHA-256 `3122a2df5ec5a792a1ef661472502c536f32c714945c9b94708de3a221142b59`、`match=True`，见 `artifacts/castreceiver-1.0.25/release-verify.log`。
- 本轮设备离线，未做 adb 安装/真机播放/协议回归；待真机项见 `tools/night-regression-3.5.154.md`（连续后台自动连播多集链、接收端 AutoNext 历史/OSD/偏好保留等）。
