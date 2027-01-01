# 3.5.160 夜间回归记录（2027-01-01 凌晨）

## 本轮核心：凭据分开复制（3.5.160/451）
- 用户反馈：手机把「账号+密码」组合文本粘贴到登录框会被输入框截断（不是剪贴板截断）。已改造所有生成凭据展示：
  - 主 App：新增 `CredentialCopy` 纯值清洗/组合工具；`MainActivity` 统一凭据块（服务详情凭据卡、Gitea 管理员卡、maccms 后台管理员卡、LanPortal App 弹窗、SSH 弹窗、mihomo Secret、aria2 RPC 密钥）：账号行「复制账号」、密码行「隐藏/显示 + 复制密码」各自独立，只复制纯值；保留「复制全部」并显示中文提示（含标签与换行，仅用于记事/分享，登录请分开复制粘贴）。
  - LanPortal 网页：首页凭据卡账号/密码独立按钮 + 复制全部，`navigator.clipboard.writeText` 失败/HTTP 回退隐藏 textarea + `execCommand('copy')`，手机宽度 CSS 换行不挤压。
  - 输入框检查：maccms 后台登录页账号/密码 `maxlength=20`，随机密码 12 位纯值完整不截断；无需改模板。
- 主机 harness：
  - `CredentialCopyHarness`：27/27 PASS（`artifacts/3.5.160-integration/hostmatch/CredentialCopyHarness.log`）。
  - `extract_lanportal_js.py`：7/7 + `node --check` PASS（`lanportal_js_check.log`）。
- 构建：clean 离线 `gradlew.bat --no-daemon -I artifacts/_build35160.gradle clean assembleDebug` BUILD SUCCESSFUL；APK `artifacts/3.5.160-main/AgentOS-3.5.160-debug.apk` 192,304,594 B，SHA-256 `ad7bf18e77639bdd8176ff45f1659bdda050be7d346aed18890eb81605a7bf3a`，MD5 `bbb762ad853a9ce48e9c6145f45203d1`，versionCode 451/versionName 3.5.160；分卷 `artifacts/apk-parts-3.5.160/`（manifest + part0..11，recombine True）。
- 真机验证（2020ba9a，Android 10，音量 0）：
  - 安装 Success，versionName 3.5.160，lastUpdateTime 2027-01-01 01:10:20（首次因锁屏安装被拒 INSTALL_FAILED_ABORTED，解锁后重试成功）。
  - 服务详情→苹果CMS 后管凭据卡：账号行 `admin` +「复制账号」；密码行 `xPPyd2USJQGH` +「隐藏」+「复制密码」；「复制全部」+中文提示，截图 `artifacts/3.5.155-real/ui/V2020_160_admin_cred_full.png`。
  - 复制账号→粘贴 maccms 后台登录 `admin_name`：完整 `admin`（`V2020_160_login_acct_pasted.png`）。
  - 复制密码→粘贴到输入框核对内容为纯值 `xPPyd2USJQGH`（与设备 `.admin-pwd` 一致，12 位无标签/换行），12 个密码点完整；与账号 admin 登录成功进入后台「超级控制台」（`V2020_160_login_both_pasted.png`、`V2020_160_login_success.png`）。
  - 复制全部 toast「已复制全部（含账号和密码，仅用于记事/分享，登录时请分开复制粘贴）」（`V2020_160_toast_copyall.png`）。
  - 密码显示/隐藏切换：隐藏显示 `••••••••` +「显示」按钮，再点恢复（`V2020_160_pwd_masked.png`）。
- 发版：Gitee Release `https://gitee.com/smalleryuan/debian-app/releases/tag/v3.5.160`；已清 v3.5.159 旧 13 附件（剩 0），上传 13 附件并匿名逐卷校验（结果见 `tools/release-3.5.160.md`）；13 个附件 ID：`4492570,4492572,4492573,4492575,4492576,4492577,4492580,4492583,4492585,4492588,4492590,4492591,4492595`；匿名逐卷校验 `ALL_ATTACHMENTS_MATCH=True count=13 total_part_bytes=192304594 manifest_sha256=ad7bf18e...a7bf3a`（日志 `artifacts/3.5.160-main/release-verify.log`）。docs 提交后 tag `v3.5.160` 指向 docs 提交并强推；app-update/README P276/roadmap 132 已回填。

## 同一时段其他设备进展（3.5.159/接收端 1.0.27 补测）
- **平板 `A3FEUN4104H03842`**：已升级 3.5.159/450 并核对 SHA-256 与发布包一致；应用打开显示商店队列 4 个已完成任务稳定；宽屏横屏补图进行中（`PAD_159_home_land.png`），安装队列杀进程恢复/重试与完整宽屏浅/深色补图仍未完成。
- **V2055A `192.168.0.141:5555`**：用户解锁后先设媒体音量 0 + 静音（`STREAM_MUSIC volume=0 Muted=true`），已安装主 App 3.5.159/450（SHA-256 与发布包一致）与接收端 1.0.27（base.apk SHA-256 与构建一致）；接收端核心 API E2E 21/21 PASS（含远程 SetVolume 0/SetMute、播放/暂停/Seek/队列/状态探测），截图 `V2055A_159_receiver_home.png`、`V2055A_159_receiver_osd.png`；测试结束已 Stop + Mute + 音量 0。遗留：后台冻结/休眠冻结与 3.5.160 升级未做。
- **KBUS（V1986A）**：仍为 3.5.158，未升级 3.5.160；主 App 音频续播/队列编辑待补（接收端 1.0.27 已有 86 项 E2E/字幕/API 证据）。
- **d803a8e7**：21% 电量离线，按用户要求未唤醒未操作。

## 遗留未完成项
- 平板 3.5.159/3.5.160 安装队列杀进程/重启恢复/重试与宽屏浅/深色服务详情/菜单 Sheet/迷你条/守卫面板截图。
- KBUS 升级 3.5.160 与主 App 侧音频续播/队列编辑实机补测；V2055A 3.5.160 升级与接收端后台/休眠冻结验证。
- 2020/其它在线机尚未升级 3.5.160 的仅 2020 已装；平板/KBUS/V2055A 待升级。

## 3.5.161 补充（2027-01-01 早晨）
- 平板/KBUS/V2055A 均已升级并核对 3.5.160/451 base.apk SHA-256；平板队列杀进程恢复/重试与宽屏补图 PASS，KBUS 音频续播/队列/凭据分开复制完成（发现 LanPortal 页面 JS P1 并热修 3.5.161）；V2055A 后台可用但息屏后接收端不可达列为遗留。完整记录见 `tools/night-regression-3.5.161.md` 与 `tools/release-3.5.161.md`。
