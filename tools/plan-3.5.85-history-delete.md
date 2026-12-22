# 3.5.85 最近播放历史单条删除

## 目标
底部「最近播放」卡片每条记录右侧新增「×」删除按钮，可单独移除一条记录，不跳转预览页、不触发播放器快捷键；删除当前正在播放文件的记录后，本次页面会话内不再自动写回，直到重新打开页面；清空历史仍保留。

## 实现
- CSS 新增 `.hist-del`（24×24 圆角按钮、悬停红色高亮、focus 描边），追加在历史项最右侧，位于 `.hist-sub` 后。
- `renderHistory()` 为每条 `.hist-item` 追加 `<button type="button" class="hist-del" data-rel="…" title="删除这条记录" aria-label="删除这条记录">×</button>`；点击或键盘 Enter / 空格通过 document 事件委托调用 `removeHistory(rel)` 并阻止跳转与冒泡。
- `removeHistory()` 过滤 `localStorage['agentos.play.history']` 中对应相对路径并重写、重绘列表，条数与空态 `historyEmpty` 同步更新；若删除的是当前页记录则置 `historySuppress=true`，`touchHistory()` 在本次会话内跳过写回，避免 timeupdate / 暂停时重新出现。
- 播放器 keydown 对 `.hist-del` 焦点提前返回，避免空格触发播放/暂停；主提示更新为「可继续播放、单条删除或清空」。

## 验证
- 五号机 `2020ba9a` 安装 3.5.85 / 377 成功（lastUpdateTime `2026-12-22 22:50:49`），`/api/status` 返回 `3.5.85 (377)`。
- 接口/HTML 断言：45/45 通过（视频 / 音频预览页 `.hist-del` 样式、按钮节点生成与 title / aria-label / data-rel、`removeHistory`、`historySuppress`、事件委托、keydown 提前返回、提示文案，以及 3.5.84 分享链接 / 3.5.83 手动排序 / 3.5.82 时间跳转 / 3.5.81 A-B / 收藏 / 历史 / 字幕等回归）。
- Edge 真实浏览器断言：54/54 通过：预置 3 条历史，每条均有可见 × 按钮；点击删除非当前项 02.mp4 后仅该条移除、存储与计数同步、未跳转且播放状态不变；键盘 Enter 删除 03.wav、空格删除当前 01.mp4，均不触发播放/暂停或跳转；删除当前项后空态与计数重置；播放并暂停后本次会话不写回；刷新后重新记录当前项；点击剩余历史项正常跳转；清空历史正常；分享链接（复制 `t=2.5`）、手动排序、时间跳转、A-B、收藏、字幕、快捷键面板 `PgUp / PgDn` 回归正常。
- 截图：`artifacts/3.5.85/history-delete-list.png`、`artifacts/3.5.85/history-delete-empty.png`；测试后共享目录恢复根目录 3 项基线、回收站空。