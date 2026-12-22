# 3.5.74 播放器新增「随机播放」模式（L 四档循环切换）

## 背景
3.5.73 已提供顺序播放 / 列表循环 / 单曲循环三档播放模式，缺随机播放；本版在播放模式下拉中新增第四档「随机播放」。

## 目标
1. `#playMode` 下拉增加 `value="shuffle"`「随机播放」；`L` 键循环顺序改为 seq → list → one → shuffle → seq，写入 `localStorage['agentos.play.mode']`，刷新/切集保持。
2. 随机播放与自动连播联动：选择随机播放自动勾选「播完自动播放下一个」；取消自动连播时若处于随机播放则回退顺序播放（与列表循环一致）。
3. `ended` 行为：单曲循环不跳转；其余模式 autoNext 未勾选不跳转；随机播放从 `#playlistCard a.pl-item[href]`（播放列表除当前项外的所有项）中随机选一个跳转（链接自带 `autoplay=1`），仅当前一项时从头重播；顺序与列表循环行为保持不变。
4. 快捷键面板 L 行说明更新为「切换播放模式（顺序播放 / 列表循环 / 单曲循环 / 随机播放）」，视频有字幕 13 项、无字幕视频 12 项、音频 8 项不变；页面/列表提示同步更新。
5. 五号机 2020ba9a 安装验证、Python 接口断言、Edge 真实浏览器随机跳转与联动/持久化验证、截图两张、Gitee Release 发布（保留 v3.5.73 / v3.5.74）。

## 验收
- 真机 `/api/status` 返回 `vivo V1921A · Debian 环境 3.5.74 (366)`。
- 接口断言：三页含 shuffle 选项、L 描述四档、`needAuto` 逻辑、`shuffle` 随机池与 ended 分支、键帽数 13/12/8 不变。
- Edge：L 四档循环并持久化；shuffle 自动勾选 autoNext；取消 autoNext 回退 seq；在 3 项列表中间项和最后一项触发 ended 均跳转到播放列表中另一项且带 `autoplay=1`；仅一项时 ended 停留并重播；刷新保持 shuffle；旧单曲/列表循环回归。
- 截图：`artifacts/3.5.74/player-mode-shuffle.png`（视频页随机播放 + 快捷键面板 L 行四档）与 `player-mode-shuffle-audio.png`（音频页随机播放 + 8 项面板）。