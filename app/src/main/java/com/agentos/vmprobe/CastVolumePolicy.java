package com.agentos.vmprobe;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.148：发送端远程音量/静音纯 JVM 策略。
 *
 * <p>统一 RenderingControl 取值解析、0~100 夹取、静音解析、轮询节流、旧接收端/离线中文错误分类，
 * 以及面板状态文案；不依赖 Android，便于主机 harness 覆盖。
 */
public final class CastVolumePolicy {
    private CastVolumePolicy() {}

    public static final int MIN = 0;
    public static final int MAX = 100;
    public static final int STEP = 5;
    public static final int INVALID = Integer.MIN_VALUE;
    /** 轮询同步接收端真实音量的最小间隔（毫秒）。 */
    public static final long SYNC_INTERVAL_MS = 5000L;

    public static int clamp(int v) {
        return Math.max(MIN, Math.min(MAX, v));
    }

    /** 解析 /api/cast/volume 的 volume 文本；缺失或非整数返回 {@link #INVALID}。 */
    public static int parseVolumeText(String s) {
        if (s == null) return INVALID;
        String t = s.trim();
        if (t.isEmpty()) return INVALID;
        if (!t.matches("[+-]?\\d{1,9}")) return INVALID;
        try {
            return Integer.parseInt(t);
        } catch (Throwable e) {
            return INVALID;
        }
    }

    /** 解析 SetVolume/getVolume 响应中的 CurrentVolume；非法或缺失返回 -1。 */
    public static int parseCurrentVolume(String xml) {
        String v = tag(xml, "CurrentVolume");
        if (v.isEmpty()) return -1;
        try {
            int n = Integer.parseInt(v.trim());
            return n < 0 ? -1 : clamp(n);
        } catch (Throwable e) {
            return -1;
        }
    }

    /** 解析布尔文本（1/0、true/false、on/off、yes/no）；非法返回 -1。 */
    public static int parseBoolText(String s) {
        if (s == null) return -1;
        String v = s.trim().toLowerCase(Locale.ROOT);
        if ("1".equals(v) || "true".equals(v) || "on".equals(v) || "yes".equals(v)) return 1;
        if ("0".equals(v) || "false".equals(v) || "off".equals(v) || "no".equals(v)) return 0;
        return -1;
    }

    /** 解析 GetMute 响应中的 CurrentMute；缺失/非法返回 -1。 */
    public static int parseCurrentMute(String xml) {
        String v = tag(xml, "CurrentMute");
        if (v.isEmpty()) return -1;
        int b = parseBoolText(v);
        if (b >= 0) return b;
        try {
            return Integer.parseInt(v.trim()) != 0 ? 1 : 0;
        } catch (Throwable e) {
            return -1;
        }
    }

    /** 相对步进并夹取到 0~100（到达边界时返回值不变）。 */
    public static int stepVolume(int cur, int delta) {
        int base = cur < 0 ? 0 : clamp(cur);
        return clamp(base + delta);
    }

    /** 是否到达本次步进的目标边界（用于中文边界提示）。 */
    public static boolean atEdge(int cur, int delta) {
        int base = cur < 0 ? 0 : clamp(cur);
        return stepVolume(base, delta) == base;
    }

    /** 轮询同步节流：首次立即读，之后至少间隔 {@link #SYNC_INTERVAL_MS}。 */
    public static boolean shouldSync(long lastSyncAt, long now) {
        return lastSyncAt <= 0 || now - lastSyncAt >= SYNC_INTERVAL_MS;
    }

    /** 避免较早发起的轮询响应覆盖之后用户刚设置的音量/静音。 */
    public static boolean shouldApplySync(long syncStartedAt, long lastOpAt) {
        return syncStartedAt >= lastOpAt;
    }

    /** 是否为旧接收端/不支持 RenderingControl 动作的 SOAP 失败。 */
    public static boolean isOldReceiverError(String raw) {
        if (raw == null) return false;
        String r = raw.toLowerCase(Locale.ROOT);
        return r.contains("401") || r.contains("500") || r.contains("501") || r.contains("701")
                || r.contains("invalid action") || r.contains("not implemented")
                || r.contains("not supported") || r.contains("不支持") || r.contains("upnp")
                || r.contains("设备不支持音量控制");
    }

    /** 是否为离线/超时/不可达类连接失败。 */
    public static boolean isOfflineError(String raw) {
        if (raw == null) return false;
        String r = raw.toLowerCase(Locale.ROOT);
        return r.contains("timeout") || r.contains("timed out") || r.contains("connect")
                || r.contains("refused") || r.contains("unreachable") || r.contains("unknownhost")
                || r.contains("sockettimeout") || r.contains("socket") || r.contains("eof")
                || r.contains("no route") || r.contains("离线") || r.contains("超时");
    }

    /**
     * 将底层 SOAP/网络错误转成用户可读中文，并区分旧接收端与离线两种情况。
     */
    public static String classifyError(String raw, boolean hasRenderingControl) {
        if (!hasRenderingControl) {
            return "该设备不支持远程音量控制（未提供 RenderingControl 服务）";
        }
        String r = raw == null ? "" : raw.trim();
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(CastFailureHintPolicy.classifyReason(r))) {
            return CastFailureHintPolicy.title(r);
        }
        if (isOldReceiverError(r)) {
            return "该设备为旧版接收端，不支持远程音量/静音（请升级到 1.0.18+）";
        }
        if (isOfflineError(r)) {
            return "接收端离线或无法连接，请检查设备网络后重试";
        }
        if (r.isEmpty()) return "远程音量操作失败，请稍后重试";
        return "远程音量操作失败：" + r;
    }

    /** 面板音量文案：错误优先；否则显示静音/音量状态。 */
    public static String statusLabel(int volume, boolean known, boolean muted,
                                     boolean canVolume, String volumeError) {
        if (volumeError != null && !volumeError.trim().isEmpty()) return volumeError.trim();
        if (!canVolume) return "该设备不支持远程音量控制";
        if (muted) {
            return known && volume >= 0 ? ("已静音 · 音量 " + clamp(volume) + "%") : "已静音";
        }
        if (known && volume >= 0) return "音量 " + clamp(volume) + "%";
        return "正在读取电视音量…";
    }

    /** 纯 JVM 响应标签提取（支持命名空间前缀）。 */
    static String tag(String xml, String name) {
        if (xml == null || xml.isEmpty() || name == null || name.isEmpty()) return "";
        try {
            Pattern p = Pattern.compile("(?is)<(?:[A-Za-z0-9_.-]+:)?"
                    + Pattern.quote(name) + "(?:\\s[^>]*)?>(.*?)</(?:[A-Za-z0-9_.-]+:)?"
                    + Pattern.quote(name) + "\\s*>");
            Matcher m = p.matcher(xml);
            if (!m.find()) return "";
            String v = m.group(1);
            if (v == null) return "";
            v = v.replaceAll("(?is)<[^>]+>", "").trim();
            return v.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                    .replace("&apos;", "'").replace("&amp;", "&").trim();
        } catch (Throwable e) {
            return "";
        }
    }
}
