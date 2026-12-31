package com.agentos.vmprobe;

import java.util.Iterator;
import java.util.LinkedHashSet;

/**
 * 3.5.154：maccms 离开播放页后的连续后台自动连播（多集链）纯 JVM 策略。
 *
 * <p>负责集间状态推进、防循环（重复页面 URL/直链）、最大连续自动集数上限、连续失败/终止原因、
 * 下一集提示文案与历史/提示中文；生产 {@code CastService} 与主机 harness 共用同一套判断，避免镜像漂移。
 */
public final class CastNextChainPolicy {

    private CastNextChainPolicy() {}

    /** 最大连续自动连播集数（不含最初手动投屏的当前集）。达到后停止并中文提示。 */
    public static final int MAX_CONSECUTIVE_AUTO_EPISODES = 50;
    /** 已访问页面/直链去重集合上限，避免超长链无限增长。 */
    public static final int MAX_TRACKED_URLS = 200;
    /** 单集解析硬超时（毫秒）。 */
    public static final long RESOLVE_TIMEOUT_MS = 10_000L;

    /** 链路运行态（由 CastService 主线程持有；纯数据便于单测/harness）。 */
    public static final class State {
        public int maxConsecutive = MAX_CONSECUTIVE_AUTO_EPISODES;
        /** 已成功自动切换的集数（EP2 起算）。 */
        public int consecutiveCount;
        /** 连续失败计数（成功后清零）。 */
        public int failureCount;
        public final LinkedHashSet<String> visitedPages = new LinkedHashSet<>();
        public final LinkedHashSet<String> visitedMedia = new LinkedHashSet<>();
        /** 一旦通过后台解析切到过新集，标记本会话处于后台连播链。 */
        public boolean chainSession;
        /** 仍有后续 clue 可继续自动连播（或正在解析下一集）。 */
        public boolean chainActive;
        /** 链路已停止（失败/上限/重复/取消/最后一集）。 */
        public boolean chainStopped;
        /** 展示文案：「后台自动连播中 · 下一集 第 N 集/标题」或「后台自动连播已停止：原因」。 */
        public String message = "";
        public String lastStopReason = "";
        /** 下一集完整线索。 */
        public String nextPageUrl = "";
        public String nextReferer = "";
        public String nextUa = "";
        public String nextCookie = "";
        public String nextTitle = "";
        public String nextEpisode = "";

        public String currentTitle = "";
        public String currentEpisode = "";
        public String currentPageUrl = "";
        public String currentMediaUrl = "";
    }

    public static final class Check {
        public final boolean allowed;
        public final String reason;
        Check(boolean allowed, String reason) {
            this.allowed = allowed;
            this.reason = reason == null ? "" : reason;
        }
    }

    public static State reset() {
        return new State();
    }

    public static void reset(State s, int maxConsecutive) {
        if (s == null) return;
        s.maxConsecutive = maxConsecutive > 0 ? maxConsecutive : MAX_CONSECUTIVE_AUTO_EPISODES;
        s.consecutiveCount = 0;
        s.failureCount = 0;
        s.visitedPages.clear();
        s.visitedMedia.clear();
        s.chainSession = false;
        s.chainActive = false;
        s.chainStopped = false;
        s.message = "";
        s.lastStopReason = "";
        s.nextPageUrl = "";
        s.nextReferer = "";
        s.nextUa = "";
        s.nextCookie = "";
        s.nextTitle = "";
        s.nextEpisode = "";
        s.currentTitle = "";
        s.currentEpisode = "";
        s.currentPageUrl = "";
        s.currentMediaUrl = "";
    }

    /** 启动一次后台连播链：记录当前集为已访问种子，防止下一集又回到当前集。 */
    public static void start(State s, String currentPageUrl, String currentMediaUrl) {
        if (s == null) return;
        reset(s, s.maxConsecutive);
        remember(s, currentPageUrl, currentMediaUrl);
        s.chainSession = true;
        s.chainActive = true;
        s.chainStopped = false;
        s.message = "后台自动连播中 · 正在解析下一集…";
    }

    /** 记录已访问地址（有界去重）。 */
    public static void remember(State s, String pageUrl, String mediaUrl) {
        if (s == null) return;
        addBounded(s.visitedPages, CastNextResolver.stripHash(safe(pageUrl)).trim());
        addBounded(s.visitedMedia, CastNextResolver.stripHash(safe(mediaUrl)).trim());
    }

    private static void addBounded(LinkedHashSet<String> set, String url) {
        if (url == null || url.isEmpty()) return;
        if (set.contains(url)) return;
        set.add(url);
        while (set.size() > MAX_TRACKED_URLS) {
            Iterator<String> it = set.iterator();
            if (!it.hasNext()) break;
            it.next();
            it.remove();
        }
    }

    private static boolean containsSame(LinkedHashSet<String> set, String url) {
        String u = CastNextResolver.stripHash(safe(url)).trim();
        if (u.isEmpty()) return false;
        for (String one : set) {
            if (CastNextResolver.sameEpisode(one, u)) return true;
        }
        return false;
    }

    /** 判断下一集候选是否可继续：重复页面/直链或达到最大连续集数时停止并给出中文原因。 */
    public static Check checkCandidate(State s, String pageUrl, String mediaUrl) {
        if (s == null) return new Check(true, "");
        int max = s.maxConsecutive > 0 ? s.maxConsecutive : MAX_CONSECUTIVE_AUTO_EPISODES;
        if (s.consecutiveCount >= max) {
            return new Check(false, "已连续自动连播 " + max + " 集，达到上限，已停止");
        }
        if (containsSame(s.visitedPages, pageUrl)) {
            return new Check(false, "下一集页面重复，已停止自动连播（防循环）");
        }
        if (containsSame(s.visitedMedia, mediaUrl)) {
            return new Check(false, "下一集直链重复，已停止自动连播（防循环）");
        }
        if (s.failureCount >= 1 && s.lastStopReason != null && !s.lastStopReason.isEmpty()) {
            return new Check(false, s.lastStopReason);
        }
        return new Check(true, "");
    }

    /** 成功切换到新一集：加入已访问集合并推进计数。 */
    public static void recordSuccess(State s, String pageUrl, String mediaUrl,
                                     String title, String episode) {
        if (s == null) return;
        remember(s, pageUrl, mediaUrl);
        s.consecutiveCount++;
        s.failureCount = 0;
        s.chainSession = true;
        s.chainActive = true;
        s.chainStopped = false;
        s.currentPageUrl = safe(pageUrl);
        s.currentMediaUrl = safe(mediaUrl);
        s.currentTitle = safe(title);
        s.currentEpisode = safe(episode);
    }

    /** 挂载再下一集线索；无下一集时以「已是最后一集」停止链路（当前集继续播放）。 */
    public static void applyNextClue(State s, CastNextResolver.NextClue clue) {
        if (s == null) return;
        if (clue == null || !clue.hasPage()) {
            clearNextClue(s);
            s.chainActive = false;
            s.chainStopped = true;
            s.lastStopReason = "已是最后一集";
            s.message = stopMessage("已是最后一集");
            return;
        }
        s.nextPageUrl = safe(clue.pageUrl);
        s.nextReferer = safe(clue.referer);
        s.nextUa = safe(clue.ua);
        s.nextCookie = safe(clue.cookie);
        s.nextTitle = safe(clue.title);
        s.nextEpisode = safe(clue.episode);
        s.chainActive = true;
        s.chainStopped = false;
        s.lastStopReason = "";
        s.message = activeMessage(s);
    }

    public static void clearNextClue(State s) {
        if (s == null) return;
        s.nextPageUrl = "";
        s.nextReferer = "";
        s.nextUa = "";
        s.nextCookie = "";
        s.nextTitle = "";
        s.nextEpisode = "";
    }

    /** 解析下一集进行中（清理旧下一集提示但保留链会话）。 */
    public static void markResolving(State s) {
        if (s == null) return;
        clearNextClue(s);
        s.chainActive = true;
        s.chainStopped = false;
        s.message = "后台自动连播中 · 正在解析下一集…";
    }

    /** 失败/无直链/超时/上限/重复终止：记录并返回带统一前缀的中文原因。 */
    public static String recordFailure(State s, String reason) {
        String r = safe(reason);
        if (r.isEmpty()) r = "下一集解析失败";
        r = stripStopPrefix(r);
        if (s != null) {
            s.failureCount++;
            s.chainActive = false;
            s.chainStopped = true;
            s.lastStopReason = r;
            s.message = stopMessage(r);
        }
        return stopMessage(r);
    }

    /** 显式取消（Stop/低电/新投屏/用户关自动连播）：清理线索与活跃标记，保留停止文案。 */
    public static String cancel(State s, String reason) {
        String r = safe(reason);
        if (r.isEmpty()) r = "已取消";
        r = stripStopPrefix(r);
        if (s != null) {
            clearNextClue(s);
            s.chainActive = false;
            s.chainStopped = true;
            s.lastStopReason = r;
            s.message = stopMessage(r);
        }
        return stopMessage(r);
    }

    public static String stopMessage(String reason) {
        String r = stripStopPrefix(safe(reason));
        if (r.isEmpty()) r = "已停止";
        return "后台自动连播已停止：" + r;
    }

    private static String stripStopPrefix(String reason) {
        String r = safe(reason);
        String prefix = "后台自动连播已停止：";
        while (r.startsWith(prefix)) r = r.substring(prefix.length());
        return r;
    }

    /** 当前链路展示文案：活跃时优先构造「后台自动连播中 · 下一集 …」，停止/解析中返回状态文案。 */
    public static String activeMessage(State s) {
        if (s == null) return "";
        if (!s.chainActive) {
            if (s.message != null && !s.message.isEmpty()) return s.message;
            return s.chainStopped ? stopMessage(s.lastStopReason) : "";
        }
        if (s.nextPageUrl == null || s.nextPageUrl.isEmpty()) {
            return "后台自动连播中 · 正在解析下一集…";
        }
        return "后台自动连播中 · " + nextHint(s.nextEpisode, s.nextTitle);
    }

    /** 「下一集 第 N 集/标题」文案；字段缺失时优雅降级。 */
    public static String nextHint(String episode, String title) {
        String e = safe(episode).trim();
        String t = safe(title).trim();
        if (!e.isEmpty() && !t.isEmpty()) return "下一集 " + e + "/" + t;
        if (!e.isEmpty()) return "下一集 " + e;
        if (!t.isEmpty()) return "下一集 " + t;
        return "下一集";
    }

    /** 新的当前集标题：清理并合并标题/集数，不重复拼接已有「第N集」。 */
    public static String composeEpisodeTitle(String title, String episode, String fallback) {
        String t = safe(title).trim();
        String e = safe(episode).trim();
        String f = safe(fallback).trim();
        if (t.isEmpty() && e.isEmpty()) return f.isEmpty() ? "AgentOS 投屏" : f;
        if (e.isEmpty()) return t;
        if (t.isEmpty()) return e;
        if (t.contains(e) || t.contains("第") && t.contains("集")) return t;
        return t + " " + e;
    }

    /** 将解析失败分类转为中文原因（供 completed 收尾/通知展示）。 */
    public static String classifyParseFailure(String reason) {
        String r = safe(reason);
        if ("no-next".equals(r)) return "已是最后一集或没有下一集";
        if ("parser-only".equals(r)) return "下一集需页面解析，未能自动连播";
        if ("no-direct".equals(r)) return "未找到可播放直链";
        return "未找到可播放直链";
    }

    public static String classifyFetchFailure(String error) {
        String e = safe(error).toLowerCase(java.util.Locale.US);
        if (e.contains("timeout") || e.contains("timed out")) return "解析下一集超时（10 秒），未能自动连播";
        if (e.isEmpty()) return "解析下一集失败，未能自动连播";
        return "解析下一集失败（网络异常），未能自动连播";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
