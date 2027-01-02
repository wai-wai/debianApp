package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.5.163：投屏中断后「切换接收端续播」纯 JVM 策略。
 *
 * <p>负责候选接收端过滤/去重/排序（只保留在线且非原故障设备）、中断会话上下文到续播计划的规范化
 * （位置/音量/静音/播放或暂停态/队列与自动连播线索）、中文提示文案以及失败回退/不自动切回约定。
 * 不依赖 Android Framework，供 CastService/LanCastBridge/MainActivity 与主机 harness 共用。
 */
public final class CastDeviceSwitchPolicy {

    private CastDeviceSwitchPolicy() {
    }

    /** 中断上下文保留时长（与 CastActiveSessionStore 快照 TTL 一致）。 */
    public static final long CONTEXT_TTL_MS = CastActiveSessionStore.TTL_MS;
    /** 与主 App 现有断线重连窗口保持一致：超窗后才算真正中断。 */
    public static final long RECONNECT_WINDOW_MS = 25_000L;

    /** 轻量候选设备（不含 URL/控制地址，便于单测与 JSON 返回）。 */
    public static final class Candidate {
        public String udn = "";
        public String name = "";
        public String ip = "";
        public boolean online;
        public boolean manual;
        public boolean lastUsed;
        public long lastUsedAt;
        public int latencyMs = -1;
        /** 3.5.167：设备上次失败标记（如「上次连接超时 · 2 分钟前 · 可能被系统后台冻结」），仅展示不参与过滤/自动排除。 */
        public String failureTag = "";
        /** 3.5.173：收藏设备在候选过滤后优先排序（仍必须在线且非原故障设备）。 */
        public boolean favorite;

        public Candidate() {
        }

        public Candidate(String udn, String name, String ip, boolean online, boolean manual,
                         boolean lastUsed, long lastUsedAt, int latencyMs) {
            this(udn, name, ip, online, manual, lastUsed, lastUsedAt, latencyMs, "", false);
        }

        public Candidate(String udn, String name, String ip, boolean online, boolean manual,
                         boolean lastUsed, long lastUsedAt, int latencyMs, String failureTag) {
            this(udn, name, ip, online, manual, lastUsed, lastUsedAt, latencyMs, failureTag, false);
        }

        public Candidate(String udn, String name, String ip, boolean online, boolean manual,
                         boolean lastUsed, long lastUsedAt, int latencyMs, String failureTag, boolean favorite) {
            this.udn = udn == null ? "" : udn.trim();
            this.name = name == null ? "" : name.trim();
            this.ip = ip == null ? "" : ip.trim();
            this.online = online;
            this.manual = manual;
            this.lastUsed = lastUsed;
            this.lastUsedAt = Math.max(0L, lastUsedAt);
            this.latencyMs = latencyMs;
            this.failureTag = failureTag == null ? "" : failureTag.trim();
            this.favorite = favorite;
        }

        public String label() {
            if (!name.isEmpty()) return name;
            if (!ip.isEmpty()) return ip;
            return udn;
        }

        /** 候选列表展示用：名称 + 上次失败标记（无标记时与 label() 相同，候选仍允许重试）。 */
        public String labelWithFailure() {
            return failureTag.isEmpty() ? label() : label() + " · " + failureTag;
        }

        /** 3.5.173：候选/历史换设备 UI 展示文案（收藏优先并带 ★ 标记）。 */
        public String labelWithFavorite() {
            String base = CastFavoritePolicy.starPrefix(favorite) + label();
            return failureTag.isEmpty() ? base : base + " · " + failureTag;
        }
    }

    /** 中断上下文归一化后的续播计划（不包含任何 token/敏感头；敏感字段仅由快照/服务内部保留）。 */
    public static final class Plan {
        public String title = "";
        public String pageUrl = "";
        public String sourceUrl = "";
        public String directMime = "";
        public String histSource = "";
        public String histPath = "";
        public String histId = "";
        public String histTitle = "";
        public String histPageUrl = "";
        public String histDeviceName = "";
        public String histDeviceIp = "";
        public String histUdn = "";
        public String histKind = "";
        public String histPlayMode = "seq";
        public int histPlaylistIndex = -1;
        public List<String> histQueue = new ArrayList<>();
        public long posMs;
        public long durMs;
        public boolean paused;
        public int volume = -1;
        public boolean volumeKnown;
        public boolean volumeUnsupported;
        public boolean muted;
        public boolean direct;
        public String nextRel = "";
        public String nextTitle = "";
        public int queueLength;
        public boolean hasNextClue;
        /** 3.5.164：AutoNext 开关与页面下一集线索（中断持久化续播）。 */
        public boolean autoNextEnabled = true;
        public boolean pageHasNext;
        /** 3.5.165：本次续播来自投屏历史「换设备续播」，与 3.5.164 中断上下文相互独立。 */
        public boolean fromHistory;

        public String targetState() {
            return paused ? "PAUSED_PLAYBACK" : "PLAYING";
        }
    }

    /** 是否与故障/原设备相同：UDN 优先，其次 IP；避免把原设备再次列为续播目标。 */
    public static boolean isSameDevice(String udn, String ip, String failedUdn, String failedIp) {
        String u = safe(udn).trim();
        String i = safe(ip).trim();
        String fu = safe(failedUdn).trim();
        String fi = safe(failedIp).trim();
        if (!fu.isEmpty() && !u.isEmpty() && fu.equalsIgnoreCase(u)) return true;
        if (!fi.isEmpty() && !i.isEmpty() && fi.equals(i)) return true;
        return false;
    }

    public static boolean eligible(Candidate c, String failedUdn, String failedIp) {
        if (c == null || !c.online) return false;
        String u = safe(c.udn).trim();
        String ip = safe(c.ip).trim();
        String name = safe(c.name).trim();
        if (u.isEmpty() && ip.isEmpty() && name.isEmpty()) return false;
        return !isSameDevice(u, ip, failedUdn, failedIp);
    }

    /** 仅过滤：在线且非原故障设备；去重（同 UDN 或同 IP 保留信息更完整的一项）。 */
    public static List<Candidate> filterCandidates(List<Candidate> all, String failedUdn, String failedIp) {
        List<Candidate> out = new ArrayList<>();
        if (all == null) return out;
        Map<String, Candidate> seen = new LinkedHashMap<>();
        for (Candidate c : all) {
            if (!eligible(c, failedUdn, failedIp)) continue;
            String key = !safe(c.udn).trim().isEmpty()
                    ? "u:" + safe(c.udn).trim().toLowerCase(Locale.ROOT)
                    : "i:" + safe(c.ip).trim();
            Candidate prev = seen.get(key);
            if (prev == null) {
                seen.put(key, c);
            } else if (betterInfo(c, prev)) {
                seen.put(key, c);
            }
        }
        out.addAll(seen.values());
        return out;
    }

    private static boolean betterInfo(Candidate a, Candidate b) {
        if (a == null) return false;
        if (b == null) return true;
        if (a.favorite != b.favorite) return a.favorite;
        if (a.name.length() != b.name.length()) return a.name.length() > b.name.length();
        if (a.latencyMs != b.latencyMs) return a.latencyMs > 0 && (b.latencyMs <= 0 || a.latencyMs < b.latencyMs);
        return a.lastUsedAt > b.lastUsedAt;
    }

    /**
     * 续播候选排序：3.5.173 收藏优先 → 最近使用时间倒序 → 上次使用标记 → 延迟小优先（未知延迟排后）→ 名称；
     * 仅在线且非原故障设备可进入候选，收藏离线/原故障设备仍被过滤，保证无候选/失败提示语义不变。
     */
    public static List<Candidate> rankCandidates(List<Candidate> all, String failedUdn, String failedIp) {
        List<Candidate> out = filterCandidates(all, failedUdn, failedIp);
        Collections.sort(out, new Comparator<Candidate>() {
            @Override public int compare(Candidate a, Candidate b) {
                return CastFavoritePolicy.compareCandidate(
                        a.favorite, a.lastUsedAt, a.lastUsed, a.latencyMs, a.label(),
                        b.favorite, b.lastUsedAt, b.lastUsed, b.latencyMs, b.label());
            }
        });
        return out;
    }

    public static boolean targetPaused(String rememberedState) {
        String st = safe(rememberedState).trim();
        if ("PAUSED_PLAYBACK".equalsIgnoreCase(st)) return true;
        if ("PLAYING".equalsIgnoreCase(st)) return false;
        return false;
    }

    public static String targetState(boolean paused) {
        return paused ? "PAUSED_PLAYBACK" : "PLAYING";
    }

    public static long clampPosition(long posMs, long durMs) {
        long p = Math.max(0L, posMs);
        if (durMs > 0L && p > durMs) return durMs;
        return p;
    }

    public static int clampVolume(int volume) {
        int v = volume;
        if (v < 0) return 0;
        if (v > 100) return 100;
        return v;
    }

    /** 从 CastActiveSessionStore 快照构造续播计划；不修改传入快照。 */
    public static Plan planFromSnapshot(CastActiveSessionStore.Snapshot s) {
        Plan p = new Plan();
        if (s == null) return p;
        p.title = safe(s.title);
        p.pageUrl = safe(s.pageUrl);
        p.sourceUrl = safe(s.sourceUrl);
        p.directMime = safe(s.directMime);
        p.histSource = safe(s.histSource);
        p.histPath = safe(s.histPath);
        p.histId = safe(s.histId);
        p.histTitle = safe(s.histTitle);
        p.histPageUrl = safe(s.histPageUrl);
        p.histDeviceName = safe(s.histDeviceName);
        p.histDeviceIp = safe(s.histDeviceIp);
        p.histUdn = safe(s.histUdn);
        p.histKind = safe(s.histKind);
        p.histPlayMode = normalizePlayMode(s.histPlayMode);
        p.histPlaylistIndex = s.histPlaylistIndex;
        p.histQueue = new ArrayList<>();
        if (s.histQueue != null) {
            for (String q : s.histQueue) {
                String one = safe(q).trim();
                if (!one.isEmpty() && p.histQueue.size() < 100) p.histQueue.add(one);
            }
        }
        p.durMs = Math.max(0L, s.durMs);
        p.posMs = clampPosition(s.posMs, p.durMs);
        String st = safe(s.rememberedState).trim();
        if (st.isEmpty()) st = safe(s.state);
        p.paused = targetPaused(st);
        boolean known = s.volumeKnown && !s.volumeUnsupported && s.volume >= 0;
        p.volumeKnown = known;
        p.volumeUnsupported = s.volumeUnsupported;
        p.volume = known ? clampVolume(s.volume) : -1;
        p.muted = s.muted;
        p.direct = s.direct;
        p.nextRel = safe(s.nextRel);
        p.nextTitle = safe(s.nextTitle);
        p.queueLength = p.histQueue.size();
        p.hasNextClue = !p.nextRel.isEmpty() || (p.histPlaylistIndex >= 0 && !p.histQueue.isEmpty());
        p.autoNextEnabled = s.autoNextEnabled;
        p.pageHasNext = s.pageHasNext;
        return p;
    }

    public static String successMessage(String deviceName, boolean paused, boolean seekDegraded) {
        String n = safe(deviceName).trim();
        if (n.isEmpty()) n = "新接收端";
        String base = "已切换到 " + n + (paused ? " 并保持暂停" : " 继续播放");
        if (seekDegraded) base += "（起始进度未能同步）";
        return base;
    }

    public static String noCandidatesMessage() {
        return "当前没有其他在线的 DLNA 接收端，请检查设备电源和 Wi-Fi 后再试";
    }

    public static String failureMessage(String deviceName, String reason) {
        String n = safe(deviceName).trim();
        String r = safe(reason).trim();
        if (r.isEmpty()) r = "接收端未响应";
        String base = "切换到 " + (n.isEmpty() ? "新接收端" : n) + " 失败：" + r + "；原中断会话已保留，可重试";
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(CastFailureHintPolicy.classifyReason(r))) {
            return base + "。" + CastFailureHintPolicy.BLOCKED_MESSAGE;
        }
        return base;
    }

    /** 切换失败必须保留原中断上下文，便于用户重试或选择其他设备。 */
    public static boolean shouldKeepContextOnFailure() {
        return true;
    }

    /** 原故障设备恢复后不自动切回，必须由用户再次选择。 */
    public static boolean shouldSwitchBackOnOldRecover() {
        return false;
    }

    /** 绝不自动偷偷切换接收端，必须由用户明确选择目标。 */
    public static boolean shouldAutoSelectWithoutUser() {
        return false;
    }

    public static boolean contextFresh(long savedAtMs, long nowMs) {
        if (savedAtMs <= 0L) return false;
        long age = nowMs - savedAtMs;
        return age >= -60_000L && age <= CONTEXT_TTL_MS;
    }

    /** 续播是否必须按原暂停态保持暂停（暂停态不得自动播放）。 */
    public static boolean shouldAutoPlay(Plan plan) {
        return plan != null && !plan.paused;
    }

    public static String normalizePlayMode(String mode) {
        String m = safe(mode).trim().toLowerCase(Locale.ROOT);
        if ("list".equals(m) || "one".equals(m) || "shuffle".equals(m) || "seq".equals(m)) return m;
        return "seq";
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }
}
