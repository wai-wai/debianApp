package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.151：发送端断线重连“接收端会话丢失”判定与恢复计划（纯 JVM）。
 *
 * <p>仅依据接收端 GetTransportInfo / GetPositionInfo / GetMediaInfo 的探测结果做判定：
 * - NO_MEDIA_PRESENT（接收端进程重启）、CurrentURI 为空或与当前代理会话不一致、进度明显回退 → 需要重新下发；
 * - 同 URI 且进度接近（接收端已自行恢复/继续播放）→ 只同步，不重下、不重复起播；
 * - 网络不可达由调用方按原有退避处理，不进入本策略误判为会话丢失。
 */
public final class CastSessionRecoveryPolicy {

    public static final String INTACT = "intact";
    public static final String RELOAD_NO_MEDIA = "reload_no_media";
    public static final String RELOAD_URI_EMPTY = "reload_uri_empty";
    public static final String RELOAD_URI_MISMATCH = "reload_uri_mismatch";
    public static final String RELOAD_POSITION_LOST = "reload_position_lost";

    /** 缓存进度至少超过该值才判断“明显丢失”，避免刚起播 0~10s 的正常抖动误判。 */
    public static final long POSITION_LOST_MIN_EXPECTED_MS = 10_000L;
    /** 明显回退阈值：接收端位置落后缓存位置超过 max(8s, min(30s, cached/5)) 视为丢失。 */
    public static final long POSITION_LOST_MIN_TOLERANCE_MS = 8_000L;
    public static final long POSITION_LOST_MAX_TOLERANCE_MS = 30_000L;
    public static final long POSITION_CLOSE_TOLERANCE_MS = 5_000L;
    /** 接收端会话快照新鲜窗口（与接收端 1.0.22 保持一致，用于文档/策略查询）。 */
    public static final long SNAPSHOT_FRESH_MS = 24L * 3600L * 1000L;

    private CastSessionRecoveryPolicy() {
    }

    static String safe(String s) {
        return s == null ? "" : s;
    }

    static String upper(String s) {
        return safe(s).trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 从代理/投递 URL 中提取会话身份：
     * - CastMediaProxy：/c/&lt;sessionId&gt;/&lt;token&gt;/...
     * - 旧/直连代理：/castmedia/&lt;token&gt;/...
     * 同 UDN 换 IP（或 host 变化）时路径身份一致仍识别为同一代理会话。
     */
    public static String sessionIdentity(String uri) {
        String u = safe(uri).trim();
        if (u.isEmpty()) return "";
        int qi = u.indexOf('?');
        if (qi >= 0) u = u.substring(0, qi);
        int hi = u.indexOf('#');
        if (hi >= 0) u = u.substring(0, hi);
        String[] parts = u.split("/", -1);
        for (int i = 0; i + 2 < parts.length; i++) {
            if ("c".equals(parts[i]) && !parts[i + 1].isEmpty() && !parts[i + 2].isEmpty()) {
                return "c/" + parts[i + 1] + "/" + parts[i + 2];
            }
            if ("castmedia".equals(parts[i]) && !parts[i + 1].isEmpty()) {
                return "castmedia/" + parts[i + 1];
            }
        }
        return "";
    }

    /** CurrentURI 与当前代理 URL 是否属于同一会话；空 CurrentURI 不算匹配。 */
    public static boolean uriMatchesSession(String receiverUri, String expectedUri) {
        String actual = safe(receiverUri).trim();
        String expected = safe(expectedUri).trim();
        if (actual.isEmpty()) return false;
        if (expected.isEmpty()) return false;
        if (actual.equalsIgnoreCase(expected)) return true;
        String ia = sessionIdentity(actual);
        String ie = sessionIdentity(expected);
        if (!ie.isEmpty()) {
            if (ie.equals(ia)) return true;
            // host/端口变化但路径仍带同一身份（同 UDN 换 IP）。
            return actual.contains(ie + "/") || actual.endsWith(ie);
        }
        // 无已知身份时退化为路径比较（忽略 host/端口）。
        return pathOf(actual).equals(pathOf(expected));
    }

    static String pathOf(String uri) {
        String u = safe(uri).trim();
        int scheme = u.indexOf("://");
        if (scheme >= 0) {
            int slash = u.indexOf('/', scheme + 3);
            u = slash >= 0 ? u.substring(slash) : "/";
        }
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        return u;
    }

    /** 进度明显丢失：接收端上报的位置落后缓存进度超过容忍阈值（或缓存进度 >10s 而接收端为 0）。 */
    public static boolean positionClearlyLost(long cachedPosMs, long receiverPosMs, boolean receiverPosOk,
                                              long durationMs) {
        if (!receiverPosOk) return false;
        long cached = Math.max(0L, cachedPosMs);
        long actual = Math.max(0L, receiverPosMs);
        long dur = Math.max(0L, durationMs);
        if (cached < POSITION_LOST_MIN_EXPECTED_MS) return false;
        if (dur > 0 && cached >= dur - 2000L) return false; // 已接近片尾，0 可能是自然结束
        long tol = Math.max(POSITION_LOST_MIN_TOLERANCE_MS, Math.min(POSITION_LOST_MAX_TOLERANCE_MS, cached / 5L));
        return actual < cached - tol;
    }

    /** 接收端位置与缓存进度接近（±5s），可只同步不重下。 */
    public static boolean positionClose(long cachedPosMs, long receiverPosMs, boolean receiverPosOk) {
        if (!receiverPosOk) return false;
        return Math.abs(Math.max(0L, receiverPosMs) - Math.max(0L, cachedPosMs)) <= POSITION_CLOSE_TOLERANCE_MS;
    }

    /**
     * 会话状态判定：
     * 1) 接收端重启无媒体 → RELOAD_NO_MEDIA；
     * 2) 期望代理 URL 存在且 CurrentURI 为空 → RELOAD_URI_EMPTY；
     * 3) CurrentURI 与代理会话不一致 → RELOAD_URI_MISMATCH；
     * 4) 位置明显丢失 → RELOAD_POSITION_LOST；
     * 5) 其它（同 URI 且位置接近/未明显丢失）→ INTACT。
     */
    public static String classify(String receiverState, String receiverUri, String expectedUri,
                                  long cachedPosMs, long receiverPosMs, boolean receiverPosOk,
                                  long durationMs) {
        String state = upper(receiverState);
        if ("NO_MEDIA_PRESENT".equals(state) || "NO_MEDIA".equals(state)) return RELOAD_NO_MEDIA;
        String expected = safe(expectedUri).trim();
        String actual = safe(receiverUri).trim();
        if (!expected.isEmpty()) {
            if (actual.isEmpty()) return RELOAD_URI_EMPTY;
            if (!uriMatchesSession(actual, expected)) return RELOAD_URI_MISMATCH;
        }
        if (positionClearlyLost(cachedPosMs, receiverPosMs, receiverPosOk, durationMs)) return RELOAD_POSITION_LOST;
        return INTACT;
    }

    /** 3.5.152：进程重建恢复决策——代理端口/token 变化导致新 URL 时，即使旧接收端仍在旧 URL 上播放也要强制重下。 */
    public static String forRestore(String receiverState, String receiverUri, String expectedUri,
                                    long cachedPos, long receiverPos, boolean posOk, long durationMs,
                                    boolean proxyUrlChanged) {
        String d = classify(receiverState, receiverUri, expectedUri, cachedPos, receiverPos, posOk, durationMs);
        if (proxyUrlChanged && INTACT.equals(d)) return RELOAD_URI_MISMATCH;
        return d;
    }

    public static boolean shouldReload(String decision) {
        return decision != null && decision.startsWith("reload_");
    }

    /** 中文判定/诊断说明。 */
    public static String chineseReason(String decision) {
        if (RELOAD_NO_MEDIA.equals(decision)) return "接收端重启后无媒体（NO_MEDIA_PRESENT），正在重新下发当前会话";
        if (RELOAD_URI_EMPTY.equals(decision)) return "接收端会话丢失（CurrentURI 为空），正在重新下发当前会话";
        if (RELOAD_URI_MISMATCH.equals(decision)) return "接收端会话丢失（当前 URI 与代理会话不一致），正在重新下发当前会话";
        if (RELOAD_POSITION_LOST.equals(decision)) return "接收端会话丢失（播放位置明显回退），正在重新下发当前会话";
        return "接收端会话仍在，仅同步状态";
    }

    /** 仅同步场景：采用接收端上报位置（避免把仍在推进的接收端 seek 回旧位置）。 */
    public static long syncPosition(long cachedPosMs, long receiverPosMs, boolean receiverPosOk) {
        if (receiverPosOk) return Math.max(0L, receiverPosMs);
        return Math.max(0L, cachedPosMs);
    }

    public static boolean rememberedPaused(String rememberedState) {
        return "PAUSED_PLAYBACK".equals(upper(rememberedState)) || "PAUSED".equals(upper(rememberedState));
    }

    public static boolean targetPaused(String rememberedState) {
        return rememberedPaused(rememberedState);
    }

    public static String targetState(String rememberedState) {
        return rememberedPaused(rememberedState) ? "PAUSED_PLAYBACK" : "PLAYING";
    }

    /** 仅同步场景是否需要补发 Play（接收端已处于目标 PLAYING 时不重复起播）。 */
    public static boolean needSendPlay(String receiverState, String rememberedState) {
        if (targetPaused(rememberedState)) return false;
        String rs = upper(receiverState);
        return !"PLAYING".equals(rs);
    }

    /** 仅同步场景是否需要补发 Pause（接收端已处于目标 PAUSED 时不重复下发）。 */
    public static boolean needSendPause(String receiverState, String rememberedState) {
        if (!targetPaused(rememberedState)) return false;
        String rs = upper(receiverState);
        return !"PAUSED_PLAYBACK".equals(rs) && !"PAUSED".equals(rs);
    }

    /** 仅同步场景是否需要 Seek：接收端位置不接近缓存位置，且位置上报有效。 */
    public static boolean needSeekForSync(long cachedPosMs, long receiverPosMs, boolean receiverPosOk) {
        if (cachedPosMs <= 0) return false;
        if (!receiverPosOk) return true;
        return !positionClose(cachedPosMs, receiverPosMs, true);
    }

    /** 重新下发顺序（与 CastService 实际执行顺序一致；用于 harness 与文档校验）。 */
    public static List<String> reloadSteps() {
        return new ArrayList<>(Arrays.asList(
                "SetAVTransportURI",
                "SetNextAVTransportURI",
                "Seek",
                "SetVolume",
                "SetMute",
                "PlayOrPause"));
    }
}
