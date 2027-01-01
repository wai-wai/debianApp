# v3.5.160（versionCode 451）凭据分开复制：账号/密码独立复制 + 复制全部提示 + LanPortal 网页同步

## v3.5.160（versionCode 451）凭据分开复制：账号/密码独立复制 + 复制全部 + LanPortal 网页同步

### 背景与根因
- 手机上「账号 + 密码」组合文本粘贴到单行登录框时会被输入框 `maxlength`/单行限制截断（不是剪贴板截断）：组合文本带标签/换行或超过单行长度，只粘进前面一部分，整段不可用。
- 排查：maccms 后台登录页 `admin_name`/`admin_pwd` 为 `maxlength="20"`，随机管理员密码 12 位、账号 admin 5 位，纯值粘贴不会被截断；组合文本（含「账号: …\n密码: …」）会超长/换行，故必须分开复制。

### 主 App 改动
- 新增纯 JVM 工具 `CredentialCopy`：`cleanValue` 去掉首尾空白、换行、制表符、零宽字符、NBSP/全角空格与控制字符；`combined` 生成稳定组合格式 `账号: xxx\n密码: yyy`；`copyAllToast` 明确「仅用于记事/分享，登录时请分开复制粘贴」。
- `MainActivity` 统一凭据卡：每个账号/密码（及推流密钥、RPC 密钥、控制台 Secret 等）独立一行，各自有「复制账号」「复制密码」按钮，只复制纯值（不带标签/换行/多余空格），toast「账号已复制」「密码已复制」；密码行保留「显示/隐藏」切换。
- 保留「复制全部」按钮（组合文本），toast「已复制全部（含账号和密码，仅用于记事/分享，登录时请分开复制粘贴）」，下方常驻中文提示说明整段粘进单行框会被截断。
- 覆盖范围：服务详情凭据卡 `svcAuthCard`（所有内置服务账号密码、Owncast 推流密钥、单项管理令牌/API Key/访问口令/公钥）、Gitea 管理员卡、maccms 后台管理员卡（重置密码后刷新凭据）、LanPortal App 弹窗、SSH 远程登录弹窗、mihomo 控制台 Secret、aria2 RPC 密钥。
- 清理：删除旧 toast 中明文打印 Gitea 密码的写法；剪贴板不自动清理，保持 Android 13+ 粘贴兼容。

### LanPortal 网页端改动
- 首页新增「内网服务台登录凭据（Basic Auth）」卡片：账号行「复制账号」、密码行「显示/隐藏 + 复制密码」、另有「复制全部」和中文提示。
- JS `copyCred` 优先 `navigator.clipboard.writeText`，失败或 HTTP 局域网/旧浏览器自动回退隐藏 textarea + `document.execCommand('copy')`；复制纯值无换行，按钮反馈「账号已复制」「密码已复制」「已复制全部」。
- CSS 手机宽度自动换行，按钮不截断；支持深色模式。

### 主机 harness
- `artifacts/3.5.160-integration/hostmatch/CredentialCopyHarness.java`：凭据纯值清洗、纯值校验、组合格式、文案/提示共 27/27 PASS。
- `artifacts/3.5.160-integration/hostmatch/extract_lanportal_js.py`：从 `LanPortal.java` 提取实际生成的 JS，检查关键逻辑并通过 `node --check`（7/7 + node check PASS）。

### 真机验证（2020ba9a，Android 10，3.5.160/451，音量 0）
- 安装：`adb install -r`，确认页点继续安装，versionName=3.5.160，lastUpdateTime 2027-01-01 01:10:20。
- 服务详情 → 苹果CMS 后台凭据卡：账号行「admin / 复制账号」、密码行「xPPyd2USJQGH / 隐藏 / 复制密码」，下方「复制全部」与中文提示，截图 `artifacts/3.5.155-real/ui/V2020_160_admin_cred_full.png`。
- 复制账号 → 粘贴到 maccms 后台登录页 `admin_name` 输入框：完整显示 `admin`，截图 `V2020_160_login_acct_pasted.png`。
- 复制密码 → 粘贴到登录页输入框验证内容为纯值 `xPPyd2USJQGH`（与 `.admin-pwd` 一致，无标签/换行/多余字符），12 个密码点完整；与账号 admin 登录后进入「超级控制台」后台，截图 `V2020_160_login_both_pasted.png`、`V2020_160_login_success.png`。
- 复制全部：toast「已复制全部（含账号和密码，仅用于记事/分享，登录时请分开复制粘贴）」，截图 `V2020_160_toast_copyall.png`。
- 密码显示/隐藏切换正常，截图 `V2020_160_pwd_masked.png`。

### 构建与发版
- clean 离线构建 `gradlew.bat --no-daemon -I artifacts/_build35160.gradle clean assembleDebug` BUILD SUCCESSFUL。
- APK `artifacts/3.5.160-main/AgentOS-3.5.160-debug.apk`，192,304,594 B，SHA-256 `ad7bf18e77639bdd8176ff45f1659bdda050be7d346aed18890eb81605a7bf3a`，MD5 `bbb762ad853a9ce48e9c6145f45203d1`，versionCode 451 / versionName 3.5.160。
- 分卷 `artifacts/apk-parts-3.5.160/`（manifest + part0..11，16 MiB/卷）。
- Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.160`；清理 v3.5.159 旧附件（剩余 0），上传 13 个附件并绑定发布描述，匿名逐卷校验一致。13 个附件 ID：`4492570,4492572,4492573,4492575,4492576,4492577,4492580,4492583,4492585,4492588,4492590,4492591,4492595`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=ad7bf18e...a7bf3a`（日志 `artifacts/3.5.160-main/release-verify.log`）。

## 检查结论（登录输入框）
- maccms 后台登录页 `application/admin/view_new/index/login.html`：`admin_name` maxlength=20、`admin_pwd` maxlength=20；随机管理员密码 12 位、账号 admin 5 位，独立复制纯值粘贴不会被截断，无需修改模板。组合文本含标签/换行且长度超过 20，会被单行框截断，因此 3.5.160 提供独立复制按钮并明示「复制全部仅用于记事/分享」。
- 主 App 内置 WebView 无自建登录表单；LanPortal 为浏览器原生 Basic Auth，无 maxlength；第三方服务登录页不受 App 控制，但纯值（账号/16 位内密码）不超常见限制。
- 真机验证：复制密码粘贴后输入框为完整 12 位 `xPPyd2USJQGH`（与 `.admin-pwd` 一致），配合账号 admin 成功登录 maccms 后台「超级控制台」。

## 主机 harness
- `CredentialCopyHarness` 27/27 PASS（日志 `artifacts/3.5.160-integration/hostmatch/CredentialCopyHarness.log`）。
- `extract_lanportal_js.py` 7/7 + `node --check` PASS（日志 `artifacts/3.5.160-integration/hostmatch/lanportal_js_check.log`，提取 JS `lanportal_cred_js.js`）。

## 真机截图
- `artifacts/3.5.155-real/ui/V2020_160_admin_cred_full.png`（账号/密码独立复制 + 复制全部 + 中文提示）
- `V2020_160_login_acct_pasted.png`、`V2020_160_login_both_pasted.png`、`V2020_160_login_success.png`（登录成功）
- `V2020_160_toast_copyall.png`、`V2020_160_toast_pwd_copied.png`、`V2020_160_pwd_masked.png`

## 发版记录
- 代码提交 `9814736` 已 push `master`。
- Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.160`。
- 已清理旧 v3.5.159 的 13 个附件（剩余 0）；v3.5.160 manifest + `apk.part0..11` 共 13 个附件上传并绑定发布描述（校验见上）。
- `dist/app-update.json` 更新为 3.5.160/451；README P276、`tools/roadmap-remaining.md` 132 回填。

## 未完成 / 遗留
- 平板（3.5.159）安装队列恢复/重试与宽屏浅/深色补图仍未完成；KBUS 主 App 仍为 3.5.158，主 App 侧音频续播/队列编辑未补；V2055A 已升级到 3.5.159 + 接收端 1.0.27（核心 API 21/21、静音验证）但 3.5.160 未装；d803 低电离线未操作。
- 2020 已安装 3.5.160；平板/KBUS 尚未升级 3.5.160（可下轮继续）。

## 后续（2027-01-01 早晨）
- 3.5.160 真机回归发现 LanPortal 页面内联脚本顶层 `renderQueue(s);` 抛 `ReferenceError: s is not defined`，导致网页投屏面板/队列/停止恢复本地事件未绑定；已在 3.5.161/452 移入 `screenState(s)` 修复并发布，详见 `tools/release-3.5.161.md`。
