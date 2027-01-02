package com.agentos.vmprobe;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.149：发送端远程进度/快进快退纯 JVM 策略。
 *
 * <p>统一目标时间 0~duration 夹取、毫秒 ↔ HH:MM:SS、±10s/±30s 步进边界、
 * 拖动中抑制轮询回写、pending 目标防止旧轮询覆盖、落点确认与超时、失败回滚与中文错误分类。
 */
public final class CastSeekPolicy {
    private CastSeekPolicy() {}

    public static final long MIN_MS = 0L;
    public static final long STEP_SMALL_MS = 10_000L;
    public static final long STEP_LARGE_MS = 30_000L;
    /** Seek 后轮询位置与目标差值在该容差内视为已确认落点。 */
    public static final long LAND_TOLERANCE_MS = 3_000L;
    /** 等待接收端确认落点的最长时间；超时后释放 pending，按接收端实际位置显示。 */
    public static final long PENDING_TIMEOUT_MS = 6_000L;
    public static final long INVALID = Long.MIN_VALUE;

    public static long clampTarget(long target, long durationMs) {
        if (target < MIN_MS) target = MIN_MS;
        if (durationMs > 0 && target > durationMs) target = durationMs;
        return target;
    }

    public static long stepTarget(long currentMs, long deltaMs, long durationMs) {
        long base = currentMs < 0 ? 0 : currentMs;
        return clampTarget(base + deltaMs, durationMs);
    }

    /** 毫秒 → HH:MM:SS（向下取整秒，负数按 0）。 */
    public static String formatHms(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000L;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
    }

    /** 毫秒 → MM:SS（≥1 小时用 H:MM:SS，供 UI 中文状态）。 */
    public static String formatShort(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000L;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    /**
     * 解析 UPnP 时间文本：HH:MM:SS(.fff)、MM:SS(.fff)、纯秒数；负数/空/非法返回 INVALID。
     */
    public static long parseTimeMs(String s) {
        if (s == null) return INVALID;
        String t = s.trim();
        if (t.isEmpty() || t.startsWith("-")) return INVALID;
        String[] p = t.split(":");
        try {
            if (p.length == 3) {
                long h = Long.parseLong(p[0].trim());
                long m = Long.parseLong(p[1].trim());
                double sec = Double.parseDouble(p[2].trim());
                if (h < 0 || m < 0 || m >= 60 || sec < 0 || sec >= 60) return INVALID;
                return (h * 3600L + m * 60L) * 1000L + Math.round(sec * 1000.0);
            }
            if (p.length == 2) {
                long m = Long.parseLong(p[0].trim());
                double sec = Double.parseDouble(p[1].trim());
                if (m < 0 || sec < 0 || sec >= 60) return INVALID;
                return m * 60_000L + Math.round(sec * 1000.0);
            }
            double sec = Double.parseDouble(t);
            if (sec < 0) return INVALID;
            return Math.round(sec * 1000.0);
        } catch (Throwable e) {
            return INVALID;
        }
    }

    /** 解析 GetPositionInfo：RelTime 优先、缺省 AbsTime/TrackPosition。缺失返回 0。 */
    public static long parsePositionMs(String xml) {
        String v = firstTag(xml, "RelTime", "AbsTime", "TrackPosition", "RelativeTimePosition");
        long ms = parseTimeMs(v);
        return ms == INVALID ? 0 : ms;
    }

    /** 解析 GetPositionInfo 的 TrackDuration / CurrentMediaDuration。 */
    public static long parsePositionDurationMs(String xml) {
        String v = firstTag(xml, "TrackDuration", "CurrentMediaDuration", "MediaDuration");
        long ms = parseTimeMs(v);
        return ms == INVALID ? 0 : ms;
    }

    /** 解析 GetMediaInfo 的 CurrentMediaDuration / MediaDuration / TrackDuration。 */
    public static long parseMediaDurationMs(String xml) {
        String v = firstTag(xml, "CurrentMediaDuration", "MediaDuration", "TrackDuration");
        long ms = parseTimeMs(v);
        return ms == INVALID ? 0 : ms;
    }

    public static boolean canSeek(boolean active, boolean directImage, long durationMs) {
        return active && !directImage && durationMs > 0;
    }

    /** 拖动中抑制轮询回写。 */
    public static boolean shouldHoldPositionForDrag(boolean dragging) {
        return dragging;
    }

    public static boolean isLandingConfirmed(long reportedPosMs, long pendingTargetMs) {
        return Math.abs(reportedPosMs - pendingTargetMs) <= LAND_TOLERANCE_MS;
    }

    /**
     * pending 期间是否抑制本次轮询位置回写：
     * - 无 pending：不抑制；
     * - 轮询发起时间早于 pending 开始（旧响应）：抑制；
     * - 已落入目标容差：不抑制（确认落点）；
     * - 未落点且未超时：抑制；超时后不再抑制（调用方释放 pending）。
     */
    public static boolean shouldSuppressPoll(boolean hasPending, long pendingSinceAt, long pendingTargetMs,
                                             long pollStartedAt, long reportedPosMs, long now,
                                             long timeoutMs) {
        if (!hasPending) return false;
        if (pollStartedAt < pendingSinceAt) return true;
        if (isLandingConfirmed(reportedPosMs, pendingTargetMs)) return false;
        return now < pendingSinceAt + timeoutMs;
    }

    public static boolean isPendingExpired(long pendingSinceAt, long now, long timeoutMs) {
        return pendingSinceAt > 0 && now >= pendingSinceAt + timeoutMs;
    }

    /** 成功时显示目标（等待确认），失败回滚到旧位置。 */
    public static long displayedPosition(boolean requestOk, long oldPosMs, long pendingTargetMs) {
        return requestOk ? Math.max(0, pendingTargetMs) : Math.max(0, oldPosMs);
    }

    public static boolean isUnsupportedError(String raw) {
        return CastVolumePolicy.isOldReceiverError(raw);
    }

    public static boolean isOfflineError(String raw) {
        return CastVolumePolicy.isOfflineError(raw);
    }

    /** 远程进度错误中文分类：图片/旧接收端/离线/其他。 */
    public static String classifyError(String raw, boolean image) {
        if (image) return "图片投屏不支持调整进度（仅视频/音频可拖动进度）";
        String r = raw == null ? "" : raw.trim();
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(CastFailureHintPolicy.classifyReason(r))) {
            return CastFailureHintPolicy.title(r);
        }
        if (isUnsupportedError(r)) {
            return "该设备为旧版接收端，不支持远程进度调整（请升级到 1.0.20+）";
        }
        if (isOfflineError(r)) return "接收端离线或无法连接，请检查设备网络后重试";
        if (r.isEmpty()) return "远程进度调整失败，请稍后重试";
        return "远程进度调整失败：" + r;
    }

    /** 控制面板/迷你条中文状态（错误优先，其次 pending/拖动/未知时长）。 */
    public static String statusText(long posMs, long durMs, boolean pending, long pendingTargetMs,
                                    boolean dragging, String error, boolean image) {
        if (error != null && !error.trim().isEmpty()) return error.trim();
        if (image) return "图片投屏不支持进度调整";
        if (dragging) return "松开后跳转到 " + formatShort(clampTarget(pendingTargetMs, durMs));
        if (pending && pendingTargetMs >= 0) {
            return "已跳转到 " + formatShort(clampTarget(pendingTargetMs, durMs)) + "，等待接收端确认…";
        }
        if (durMs <= 0) return "未知时长，暂不可拖动进度";
        if (posMs < 0) posMs = 0;
        return "进度 " + formatShort(posMs) + " / " + formatShort(durMs);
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

    static String firstTag(String xml, String... names) {
        if (names == null) return "";
        for (String n : names) {
            String v = tag(xml, n);
            if (!v.isEmpty()) return v;
        }
        return "";
    }
}
