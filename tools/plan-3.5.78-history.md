# 3.5.78 最近播放历史（最近 20 条，含上次进度与清空）

## 目标
共享文件夹音视频预览页底部新增「最近播放」卡片，自动记录最近播放/打开的音视频及上次进度，最多保留 20 条，支持点击继续播放与一键清空。

## 实现
- 预览页在播放列表后输出 `#historyCard`：标题「最近播放」、`#historyCount` 计数、`#historyClear`「清空历史」按钮、`#historyList` 列表容器与 `#historyEmpty` 空状态。
- 历史存 `localStorage['agentos.play.history']`，条目字段 `rel` / `name` / `type` / `at` / `pos` / `dur`；`touchHistory()` 把当前项移到最前（相对路径去重）并截断到 20 条；页面加载、`savePos()` 节流保存进度与 `ended` 时都会更新。
- `renderHistory()` 用 DOM API 构建 `<a.hist-item href="/files/preview?path=...">`，显示图标、文件名、`继续 m:ss / 总时长` 或「从头播放」及最后时间；当前项高亮；空列表显示「暂无最近播放记录」。
- 点击「清空历史」移除 `agentos.play.history` 并立即重绘空状态；音频/视频/无字幕/单文件页面一致；保留现有播放进度续播、排序、定时关闭与快捷键能力。

## 验证
- 五号机真机安装 3.5.78/370，`/api/status` 返回新版本。
- 接口/HTML 断言覆盖历史卡片与按钮/空状态节点、CSS、存储键、`readHist`/`writeHist`/`touchHistory`/`renderHistory` 函数、savePos 与 ended 调用、DOM 链接编码、清空逻辑与提示文案。
- Edge 真实浏览器：清空历史后访问 `演示78` 01 自动记录；切到 02、03 后历史顺序 03→02→01 且去重、条数≤20；播放 01 到约 1.5s 暂停后历史记录 `pos≈1.5` 且卡片显示「继续 0:01」；点击历史跳转到对应文件并保持记录；清空历史后列表为空且 storage 移除；重新打开某文件后只新增该条；音频页可用。