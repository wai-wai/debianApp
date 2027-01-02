package com.agentos.vmprobe;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

/**
 * 3.5.168：投屏睡眠定时（定时停止）纯 JVM 策略。
 *
 * <p>按墙钟计时：保存的是绝对截止时间戳，暂停/缓冲/重连不延长也不缩短；仅对当前活动投屏会话生效，
 * 通过与 {@code sessionKey} 绑定的持久化记录在进程重启后恢复，避免旧定时误停后续新投屏。
 * 所有中文提示、格式化和存储编解码均无 Android 依赖，可直接在 JVM 单测/harness 中验证。
 */
public final class CastSleepTimerPolicy {

    private CastSleepTimerPolicy() {
    }

    public static final int VERSION = 1;
    public static final int MIN_MINUTES = 1;
    public static final int MAX_MINUTES = 180;
    public static final int[] PRESET_MINUTES = {15, 30, 60, 90};
    public static final long MINUTE_MS = 60_000L;
    public static final long MAX_DEADLINE_HORIZON_MS = 24L * 60L * 60L * 1000L;
    public static final String KIND = "sleep_timer";
    public static final String STOP_REASON = "睡眠定时已到，已自动停止投屏";
    public static final String CHAIN_CANCEL_REASON = "睡眠定时已到，队列与自动连播已取消";
    public static final String NO_ACTIVE_MESSAGE = "当前没有进行中的投屏，无法设置定时停止";
    public static final String ACTION_NONE = "none";
    public static final String ACTION_ARM = "arm";
    public static final String ACTION_CLEAR = "clear";
    public static final String ACTION_STOP = "stop";

    /** 持久化/内存中的睡眠定时。 */
    public static final class Timer {
        public int version = VERSION;
        public String sessionKey = "";
        public long deadlineMs;
        public int minutes;
        public long setAtMs;

        public Timer copy() {
            Timer t = new Timer();
            t.version = version;
            t.sessionKey = sessionKey == null ? "" : sessionKey;
            t.deadlineMs = deadlineMs;
            t.minutes = minutes;
            t.setAtMs = setAtMs;
            return t;
        }
    }

    /** 自定义/预设分钟数校验结果。 */
    public static final class ParseResult {
        public boolean ok;
        public int minutes;
        public String error = "";
    }

    /** 进程恢复/会话核对结果：none / arm / clear / stop。 */
    public static final class Recovery {
        public String action = ACTION_NONE;
        public Timer timer;
        public String message = "";
    }

    public static int[] presets() {
        return PRESET_MINUTES.clone();
    }

    public static boolean isValidMinutes(int minutes) {
        return minutes >= MIN_MINUTES && minutes <= MAX_MINUTES;
    }

    public static ParseResult validateMinutes(int minutes) {
        ParseResult r = new ParseResult();
        if (minutes == 0) {
            r.error = "定时分钟数不能为 0，请输入 1–180 分钟";
            return r;
        }
        if (minutes < 0) {
            r.error = "定时分钟数不能为负数，请输入 1–180 分钟";
            return r;
        }
        if (minutes < MIN_MINUTES) {
            r.error = "定时分钟数至少为 1 分钟";
            return r;
        }
        if (minutes > MAX_MINUTES) {
            r.error = "定时分钟数不能超过 180 分钟";
            return r;
        }
        r.ok = true;
        r.minutes = minutes;
        return r;
    }

    public static ParseResult parseMinutes(String raw) {
        ParseResult r = new ParseResult();
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            r.error = "请输入定时分钟数（1–180）";
            return r;
        }
        if (s.length() > 8) {
            r.error = "数字过长，请输入 1–180 分钟";
            return r;
        }
        boolean negative = s.startsWith("-");
        String digits = negative ? s.substring(1) : s;
        if (digits.isEmpty()) {
            r.error = "请输入数字分钟数（1–180 分钟）";
            return r;
        }
        for (int i = 0; i < digits.length(); i++) {
            char ch = digits.charAt(i);
            if (ch < '0' || ch > '9') {
                r.error = "请输入数字分钟数（1–180 分钟）";
                return r;
            }
        }
        long v;
        try {
            v = Long.parseLong(negative ? "-" + digits : digits);
        } catch (Throwable e) {
            r.error = "数字过长，请输入 1–180 分钟";
            return r;
        }
        if (v < 0) {
            r.error = "定时分钟数不能为负数，请输入 1–180 分钟";
            return r;
        }
        if (v == 0) {
            r.error = "定时分钟数不能为 0，请输入 1–180 分钟";
            return r;
        }
        if (v > MAX_MINUTES) {
            r.error = "定时分钟数不能超过 180 分钟";
            return r;
        }
        if (v < MIN_MINUTES) {
            r.error = "定时分钟数至少为 1 分钟";
            return r;
        }
        r.ok = true;
        r.minutes = (int) v;
        return r;
    }

    /** 用“定时时长”换取“距到期剩余时长”（毫秒，小于 0 按 0）。 */
    public static long remainingMs(long deadlineMs, long nowMs) {
        if (deadlineMs <= 0) return 0L;
        long d = deadlineMs - nowMs;
        return d > 0 ? d : 0L;
    }

    public static boolean isExpired(Timer t, long nowMs) {
        return t != null && t.deadlineMs > 0 && nowMs >= t.deadlineMs;
    }

    /** 剩余时间格式化为 mm:ss（分钟可大于 59，如 180:00）。 */
    public static String formatRemaining(long ms) {
        long totalSec = (Math.max(0L, ms) + 999L) / 1000L;
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        return String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    /** 截止时间格式化为本地墙钟 HH:mm。 */
    public static String formatStopTime(long deadlineMs) {
        return formatStopTime(deadlineMs, ZoneId.systemDefault());
    }

    public static String formatStopTime(long deadlineMs, ZoneId zone) {
        try {
            ZoneId z = zone == null ? ZoneId.systemDefault() : zone;
            return DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
                    .format(Instant.ofEpochMilli(deadlineMs).atZone(z));
        } catch (Throwable e) {
            return "--:--";
        }
    }

    /** 核心展示文案：将在 HH:mm 停止 · 剩余 mm:ss。 */
    public static String statusText(long deadlineMs, long nowMs) {
        if (deadlineMs <= 0) return "";
        return "将在 " + formatStopTime(deadlineMs) + " 停止 · 剩余 "
                + formatRemaining(remainingMs(deadlineMs, nowMs));
    }

    public static String statusText(Timer t, long nowMs) {
        if (t == null || t.deadlineMs <= 0) return "";
        return statusText(t.deadlineMs, nowMs);
    }

    public static String formatMinutesLabel(int minutes) {
        return minutes + " 分钟";
    }

    public static String setMessage(Timer t, long nowMs) {
        if (t == null) return "";
        return "已设置 " + t.minutes + " 分钟定时停止：" + statusText(t, nowMs);
    }

    public static String cancelMessage(boolean hadTimer) {
        return hadTimer ? "已取消定时停止" : "当前没有设置定时停止";
    }

    public static Timer createTimer(String sessionKey, int minutes, long nowMs) {
        ParseResult pr = validateMinutes(minutes);
        if (!pr.ok) return null;
        String key = sessionKey == null ? "" : sessionKey.trim();
        if (key.isEmpty() || nowMs <= 0) return null;
        Timer t = new Timer();
        t.version = VERSION;
        t.sessionKey = key;
        t.minutes = minutes;
        t.setAtMs = nowMs;
        t.deadlineMs = nowMs + minutes * MINUTE_MS;
        return t;
    }

    public static String newSessionKey() {
        return "sk_" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 暂停/缓冲/重连/Seek 等播放状态变化不改变墙钟截止时间：直接返回原截止时间。
     * 仅用于策略层明确表达“暂停不计时调整”，服务层不会在 pause/buffer 时重算 deadline。
     */
    public static long deadlineAfterPlaybackStateChange(long deadlineMs, String playbackState) {
        return deadlineMs;
    }

    /**
     * 生命周期动作：仅播放状态变化保留；手动停止/通知停止/新投屏/低电/中断/自然结束/无会话/过期等清理。
     */
    public static String lifecycleAction(String event) {
        String e = event == null ? "" : event.trim().toLowerCase(Locale.ROOT);
        if ("pause".equals(e) || "resume".equals(e) || "paused".equals(e) || "playing".equals(e)
                || "buffering".equals(e) || "reconnecting".equals(e) || "reconnect".equals(e)
                || "seek".equals(e) || "volume".equals(e) || "progress_tick".equals(e)) {
            return "keep";
        }
        return "clear";
    }

    /** 到期结束不触发自动连播/队列后续链；只有非睡眠定时结束才允许自动链继续。 */
    public static boolean shouldBlockAutoNext(String endKind) {
        return KIND.equalsIgnoreCase(endKind == null ? "" : endKind.trim());
    }

    public static String chainCancelReason() {
        return CHAIN_CANCEL_REASON;
    }

    public static boolean isForSession(Timer t, String activeSessionKey) {
        return t != null && t.deadlineMs > 0 && activeSessionKey != null
                && !activeSessionKey.trim().isEmpty()
                && activeSessionKey.trim().equals(t.sessionKey);
    }

    /**
     * 进程重建/无会话清理的统一决策：
     * - 无记录：none
     * - 无活动会话/会话标识不同：clear（静默清理，不误停新投屏）
     * - 同会话且已过期：stop（立即优雅停止当前会话）
     * - 同会话未过期：arm（恢复计时）
     */
    public static Recovery reconcile(Timer persisted, String activeSessionKey, boolean active, long nowMs) {
        Recovery r = new Recovery();
        if (persisted == null) return r;
        if (!active || !isForSession(persisted, activeSessionKey)) {
            r.action = ACTION_CLEAR;
            r.message = "已清理过期或不属于当前会话的定时停止";
            return r;
        }
        if (isExpired(persisted, nowMs)) {
            r.action = ACTION_STOP;
            r.timer = persisted;
            r.message = STOP_REASON;
            return r;
        }
        r.action = ACTION_ARM;
        r.timer = persisted;
        r.message = statusText(persisted, nowMs);
        return r;
    }

    /** 持久化编码：v1|base64url(sessionKey)|deadlineMs|minutes|setAtMs。 */
    public static String encode(Timer t) {
        if (t == null) return "";
        try {
            if (t.version != VERSION) return "";
            ParseResult pr = validateMinutes(t.minutes);
            if (!pr.ok) return "";
            String key = t.sessionKey == null ? "" : t.sessionKey;
            if (key.isEmpty() || key.length() > 160) return "";
            if (t.setAtMs <= 0 || t.deadlineMs <= t.setAtMs) return "";
            long dur = t.deadlineMs - t.setAtMs;
            if (dur != t.minutes * MINUTE_MS) return "";
            if (dur > MAX_DEADLINE_HORIZON_MS) return "";
            String b64 = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(key.getBytes(StandardCharsets.UTF_8));
            return "v" + VERSION + "|" + b64 + "|" + t.deadlineMs + "|" + t.minutes + "|" + t.setAtMs;
        } catch (Throwable e) {
            return "";
        }
    }

    /** 解码持久化记录；旧版本、非 v1、字段缺失、损坏/异常值一律安全返回 null。 */
    public static Timer decode(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 512) return null;
        try {
            String[] p = s.split("\\|", -1);
            if (p.length != 5) return null;
            if (!("v" + VERSION).equals(p[0])) return null;
            if (p[1].isEmpty()) return null;
            byte[] kb;
            try {
                kb = Base64.getUrlDecoder().decode(p[1]);
            } catch (Throwable e) {
                return null;
            }
            String key = new String(kb, StandardCharsets.UTF_8);
            if (key.isEmpty() || key.length() > 160) return null;
            for (int i = 0; i < key.length(); i++) {
                if (key.charAt(i) < 0x20) return null;
            }
            long deadline = Long.parseLong(p[2]);
            int minutes = Integer.parseInt(p[3]);
            long setAt = Long.parseLong(p[4]);
            ParseResult pr = validateMinutes(minutes);
            if (!pr.ok) return null;
            if (setAt <= 0 || deadline <= setAt) return null;
            long dur = deadline - setAt;
            if (dur != minutes * MINUTE_MS) return null;
            if (dur > MAX_DEADLINE_HORIZON_MS) return null;
            Timer t = new Timer();
            t.version = VERSION;
            t.sessionKey = key;
            t.deadlineMs = deadline;
            t.minutes = minutes;
            t.setAtMs = setAt;
            return t;
        } catch (Throwable e) {
            return null;
        }
    }
}
