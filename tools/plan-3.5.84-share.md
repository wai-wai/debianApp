# 3.5.84 播放位置分享链接（复制当前时间链接 / 打开自动定位）

## 目标
在视频与音频预览页提供「复制时间链接」按钮：复制带当前播放时间 `t=<秒>` 的预览链接；打开该链接后自动定位到对应播放时间并提示，优先级高于本地续播记录，定位后清理地址栏中的 `t` 参数，避免刷新时重复覆盖。

## 实现
- `#seekBox` 在 `+30s` 后新增 `#shareBtn`「复制时间链接」（title「复制带当前播放时间的链接」），复用行内 `#seekMsg` 提示，视频/音频页均输出。
- `shareLink()` 基于 `location.href` 写入 `t`（当前时间保留 1 位小数）并移除 `autoplay` 参数；`copyShareLink()` 优先 `navigator.clipboard.writeText`，失败或不可用时回退临时 textarea + `document.execCommand('copy')`，成功提示「已复制当前时间链接 · m:ss.s」，失败给出红色提示。
- 初始化时解析 URL 查询参数 `t`，复用 `parseSeek()` 支持秒数 / mm:ss / h:mm:ss；合法值写入 `sharedT`，在 `onMeta()` 中优先 `loadedmetadata` 或 readyState>=1 时夹取到 `[0, duration]` 并设置 `p.currentTime`，显示「已定位到分享时间 m:ss.s」提示条与行内提示，同时写入 `sharedDone` 防重复触发，`history.replaceState` 移除 `t`，并跳过本地续播逻辑；非法/负数/空 `t` 忽略并回退原有续播行为。
- 主提示补充复制时间链接与打开自动定位说明；不改快捷键面板项数。

## 验证
- 五号机 `2020ba9a` 安装 3.5.84 / 376，`/api/status` 返回 3.5.84 (376)。
- 接口/HTML 断言覆盖分享按钮与标题、shareLink / copyShareLink、clipboard 与回退、查询参数解析、onMeta 优先与 sharedDone、replaceState 清理 `t`、提示文案，以及 3.5.83 手动排序、3.5.82 时间跳转、3.5.81 A-B、3.5.80 字幕记忆、收藏/历史回归。
- Edge 真实浏览器验证：在 2.5s 点击复制 → 拦截 clipboard 得到链接含 `t=2.5` 且移除 autoplay、提示正确；打开该链接自动定位 2.5s 并提示「已定位到分享时间」，URL 中 `t` 被清理；`t=0:02` 与 `t=99` 夹取到 0:02/0:05；`t=abc` 忽略并回退续播；`t=-1` 忽略；音频页复制与定位；手动排序、时间跳转、A-B 等回归。
