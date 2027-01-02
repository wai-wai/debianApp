package com.agentos.vmprobe;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

/**
 * 3.5.168：投屏睡眠定时（定时停止）纯 JVM 策略；3.5.169：新增「本集播完停止」模式。
 *
 * <p>时长模式按墙钟计时：保存的是绝对截止时间戳，暂停/缓冲/重连不延长也不缩短；仅对当前活动投屏会话生效，
 * 通过与 {@code sessionKey} 绑定的持久化记录在进程重启后恢复，避免旧定时误停后续新投屏。
 * 本集播完模式没有墙钟截止时间，只在当前媒体自然播放结束时触发一次，且不与自动连播/队列/换设备续播叠加。
 * 所有中文提示、格式化和存储编解码均无 Android 依赖，可直接在 JVM 单测/harness 中验证。
 */
public final class CastSleepTimerPolicy {

    private CastSleepTimerPolicy() {
    }

    /** 3.5.168 v1：duration 计时记录；3.5.169 v2：带 mode 的记录（兼容读取 v1）。 */
    public static final int VERSION = 2;
    public static final int LEGACY_VERSION = 1;
    public static final int MIN_MINUTES = 1;
    public static final int MAX_MINUTES = 180;
    public static final int[] PRESET_MINUTES = {15, 30, 60, 90};
    public static final long MINUTE_MS = 60_000L;
    public static final long MAX_DEADLINE_HORIZON_MS = 24L * 60L * 60L * 1000L;
    public static final String KIND = "sleep_timer";
    /** 3.5.169：本集播完停止的结束类别（历史归一为 stopped，不触发中断快照）。 */
    public static final String KIND_END_OF_ITEM = "sleep_end_item";
    public static final String STOP_REASON = "睡眠定时已到，已自动停止投屏";
    public static final String END_OF_ITEM_STOP_REASON = "睡眠定时：本集播完";
    public static final String CHAIN_CANCEL_REASON = "睡眠定时已到，队列与自动连播已取消";
    public static final String END_OF_ITEM_CHAIN_CANCEL_REASON = "睡眠定时：本集播完，后续自动连播与队列已取消";
    public static final String NO_ACTIVE_MESSAGE = "当前没有进行中的投屏，无法设置定时停止";
    public static final String MODE_DURATION = "duration";
    public static final String MODE_END_OF_ITEM = "end_of_item";
    public static final String END_OF_ITEM_STATUS = "本集播完将自动停止";
    public static final String END_OF_ITEM_SET_MESSAGE = "已设置本集播完停止：本集播完将自动停止，不会自动连播下一集";
    public static final String END_OF_ITEM_CANCEL_MESSAGE = "已取消本集播完停止，自动连播保持原有设置";
    public static final String ACTION_NONE = "none";
    public static final String ACTION_ARM = "arm";
    public static final String ACTION_CLEAR = "clear";
    public static final String ACTION_STOP = "stop";
    public static final String NATURAL_END_NONE = "none";
    public static final String NATURAL_END_STOP = "end_of_item";
    /** 3.5.171：通知栏/迷你条快捷加时固定步长与结果文案。 */
    public static final int EXTEND_MINUTES = 15;
    public static final String EXTEND_OK = "ok";
    public static final String EXTEND_NO_TIMER = "no_timer";
    public static final String EXTEND_END_OF_ITEM = "end_of_item";
    public static final String EXTEND_EXPIRED = "expired";
    public static final String EXTEND_INVALID = "invalid";
    public static final String EXTEND_NO_TIMER_MESSAGE = "当前没有设置定时停止，无法加时";
    public static final String EXTEND_END_OF_ITEM_MESSAGE = "本集播完停止不支持加时，请取消后再设置定时";
    public static final String EXTEND_EXPIRED_MESSAGE = "定时已到期，无法加时";
    public static final String EXTEND_AT_LIMIT_MESSAGE = "定时已达 180 分钟上限，无法继续加时";

    /** 持久化/内存中的睡眠定时（mode=duration 用 deadline/minutes；mode=end_of_item 仅需 sessionKey/setAtMs）。 */
    public static final class Timer {
        public int version = VERSION;
        public String sessionKey = "";
        public String mode = MODE_DURATION;
        public long deadlineMs;
        public int minutes;
        public long setAtMs;

        public Timer copy() {
            Timer t = new Timer();
            t.version = version;
            t.sessionKey = sessionKey == null ? "" : sessionKey;
            t.mode = normalizeMode(mode);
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

    /** 3.5.171：快捷加时结果（只对活动墙钟时长生效；EOI/无定时/已到期明确拒绝，不产生幽灵定时）。 */
    public static final class ExtendResult {
        public boolean ok;
        public String reason = EXTEND_NO_TIMER;
        public Timer timer;
        public int extendedMinutes;
        public boolean capped;
        public String message = "";
    }

    public static int[] presets() {
        return PRESET_MINUTES.clone();
    }

    public static boolean isValidMinutes(int minutes) {
        return minutes >= MIN_MINUTES && minutes <= MAX_MINUTES;
    }

    /** 模式归一化：兼容 end_of_item / end-of-item / endofitem / end / item_end / eoi；其余/非法回退 duration。 */
    public static String normalizeMode(String raw) {
        String m = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if ("end_of_item".equals(m) || "end-of-item".equals(m) || "endofitem".equals(m)
                || "end".equals(m) || "item_end".equals(m) || "end_item".equals(m)
                || "eoi".equals(m) || "this_end".equals(m) || "endafter".equals(m)) {
            return MODE_END_OF_ITEM;
        }
        return MODE_DURATION;
    }

    public static boolean isValidMode(String raw) {
        String m = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return m.isEmpty() || "duration".equals(m) || "minutes".equals(m) || "timer".equals(m)
                || "end_of_item".equals(m) || "end-of-item".equals(m) || "endofitem".equals(m)
                || "end".equals(m) || "item_end".equals(m) || "end_item".equals(m)
                || "eoi".equals(m) || "this_end".equals(m) || "endafter".equals(m);
    }

    public static boolean isEndOfItemMode(String raw) {
        return MODE_END_OF_ITEM.equals(normalizeMode(raw));
    }

    public static boolean isEndOfItem(Timer t) {
        return t != null && MODE_END_OF_ITEM.equals(normalizeMode(t.mode));
    }

    public static boolean isDuration(Timer t) {
        return t != null && !isEndOfItem(t) && t.deadlineMs > 0;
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

    /** 本集播完模式没有倒计时，剩余时长恒为 0（与时长模式隔离）。 */
    public static long remainingFor(Timer t, long nowMs) {
        if (isEndOfItem(t)) return 0L;
        return t == null ? 0L : remainingMs(t.deadlineMs, nowMs);
    }

    public static boolean isExpired(Timer t, long nowMs) {
        if (t == null) return false;
        if (isEndOfItem(t)) return false;
        return t.deadlineMs > 0 && nowMs >= t.deadlineMs;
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

    /** 时长模式核心展示文案：将在 HH:mm 停止 · 剩余 mm:ss。 */
    public static String statusText(long deadlineMs, long nowMs) {
        if (deadlineMs <= 0) return "";
        return "将在 " + formatStopTime(deadlineMs) + " 停止 · 剩余 "
                + formatRemaining(remainingMs(deadlineMs, nowMs));
    }

    /** 按模式生成展示文案：本集播完模式固定「本集播完将自动停止」，时长模式沿用倒计时。 */
    public static String statusTextForMode(String mode, long deadlineMs, long nowMs) {
        if (isEndOfItemMode(mode)) return END_OF_ITEM_STATUS;
        return statusText(deadlineMs, nowMs);
    }

    public static String statusText(Timer t, long nowMs) {
        if (t == null) return "";
        if (isEndOfItem(t)) return END_OF_ITEM_STATUS;
        if (t.deadlineMs <= 0) return "";
        return statusText(t.deadlineMs, nowMs);
    }

    public static String formatMinutesLabel(int minutes) {
        return minutes + " 分钟";
    }

    public static String setMessage(Timer t, long nowMs) {
        if (t == null) return "";
        if (isEndOfItem(t)) return END_OF_ITEM_SET_MESSAGE;
        return "已设置 " + t.minutes + " 分钟定时停止：" + statusText(t, nowMs);
    }

    public static String cancelMessage(boolean hadTimer) {
        return hadTimer ? "已取消定时停止" : "当前没有设置定时停止";
    }

    public static String cancelMessageFor(Timer t, boolean hadTimer) {
        if (!hadTimer) return "当前没有设置定时停止";
        if (isEndOfItem(t)) return END_OF_ITEM_CANCEL_MESSAGE;
        return "已取消定时停止";
    }

    /** 创建墙钟时长定时（1–180 分钟）。 */
    public static Timer createTimer(String sessionKey, int minutes, long nowMs) {
        ParseResult pr = validateMinutes(minutes);
        if (!pr.ok) return null;
        String key = sessionKey == null ? "" : sessionKey.trim();
        if (key.isEmpty() || nowMs <= 0) return null;
        Timer t = new Timer();
        t.version = VERSION;
        t.sessionKey = key;
        t.mode = MODE_DURATION;
        t.minutes = minutes;
        t.setAtMs = nowMs;
        t.deadlineMs = nowMs + minutes * MINUTE_MS;
        return t;
    }

    /** 3.5.169：创建「本集播完停止」模式（无墙钟截止时间，只在当前媒体自然结束时触发一次）。 */
    public static Timer createEndOfItemTimer(String sessionKey, long nowMs) {
        String key = sessionKey == null ? "" : sessionKey.trim();
        if (key.isEmpty() || nowMs <= 0) return null;
        Timer t = new Timer();
        t.version = VERSION;
        t.sessionKey = key;
        t.mode = MODE_END_OF_ITEM;
        t.deadlineMs = 0L;
        t.minutes = 0;
        t.setAtMs = nowMs;
        return t;
    }

    /**
     * 3.5.171：在当前截止时间上 +15 分钟，并夹紧到总时长 180 分钟上限。
     *
     * <p>规则：仅对未过期的墙钟时长模式生效；保持同一会话标识与原始 setAtMs，新的
     * {@code deadlineMs = setAtMs + newMinutes * MINUTE_MS}，因此每次加时都让截止时间后移实际加时分钟数，
     * 多次点击累计不超过 180 分钟；EOI（本集播完）、无记录、已过期或非法记录一律拒绝并返回中文原因，
     * 绝不创建/复活定时记录。已达到 180 分钟时返回 ok=true、extendedMinutes=0、capped=true，服务层只提示不修改状态。
     */
    public static ExtendResult extend(Timer t, long nowMs) {
        return extendBy(t, nowMs, EXTEND_MINUTES);
    }

    public static ExtendResult extendBy(Timer t, long nowMs, int deltaMinutes) {
        ExtendResult r = new ExtendResult();
        if (t == null) {
            r.reason = EXTEND_NO_TIMER;
            r.message = EXTEND_NO_TIMER_MESSAGE;
            return r;
        }
        if (isEndOfItem(t)) {
            r.reason = EXTEND_END_OF_ITEM;
            r.message = EXTEND_END_OF_ITEM_MESSAGE;
            return r;
        }
        if (t.deadlineMs <= 0 || t.minutes <= 0 || t.setAtMs <= 0 || t.deadlineMs - t.setAtMs != t.minutes * MINUTE_MS) {
            r.reason = EXTEND_INVALID;
            r.message = "定时记录异常，无法加时";
            return r;
        }
        if (nowMs >= t.deadlineMs) {
            r.reason = EXTEND_EXPIRED;
            r.message = EXTEND_EXPIRED_MESSAGE;
            return r;
        }
        if (deltaMinutes <= 0) {
            r.reason = EXTEND_INVALID;
            r.message = "加时分钟数必须大于 0";
            return r;
        }
        int oldMinutes = t.minutes;
        if (oldMinutes >= MAX_MINUTES) {
            r.ok = true;
            r.reason = EXTEND_OK;
            r.timer = t.copy();
            r.extendedMinutes = 0;
            r.capped = true;
            r.message = EXTEND_AT_LIMIT_MESSAGE;
            return r;
        }
        long room = MAX_MINUTES - oldMinutes;
        int added = (int) Math.min((long) deltaMinutes, room);
        int newMinutes = oldMinutes + added;
        Timer nt = new Timer();
        nt.version = VERSION;
        nt.sessionKey = t.sessionKey == null ? "" : t.sessionKey;
        nt.mode = MODE_DURATION;
        nt.minutes = newMinutes;
        nt.setAtMs = t.setAtMs;
        nt.deadlineMs = nt.setAtMs + newMinutes * MINUTE_MS;
        r.ok = true;
        r.reason = EXTEND_OK;
        r.timer = nt;
        r.extendedMinutes = added;
        r.capped = added < deltaMinutes;
        if (added <= 0) {
            r.message = EXTEND_AT_LIMIT_MESSAGE;
        } else if (r.capped) {
            r.message = "已加时 " + added + " 分钟并达到 180 分钟上限：" + statusText(nt, nowMs);
        } else {
            r.message = "已加时 " + added + " 分钟：" + statusText(nt, nowMs);
        }
        return r;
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

    /** 到期/本集播完结束不触发自动连播/队列后续链；只有非睡眠定时结束才允许自动链继续。 */
    public static boolean shouldBlockAutoNext(String endKind) {
        String k = endKind == null ? "" : endKind.trim().toLowerCase(Locale.ROOT);
        return KIND.equals(k) || KIND_END_OF_ITEM.equals(k) || "sleep_end_item".equals(k)
                || "sleep_item_end".equals(k) || "end_of_item".equals(k)
                || "sleep".equals(k) || "sleep_stop".equals(k);
    }

    public static String chainCancelReason() {
        return CHAIN_CANCEL_REASON;
    }

    public static String chainCancelReason(String endKind) {
        String k = endKind == null ? "" : endKind.trim().toLowerCase(Locale.ROOT);
        if (KIND_END_OF_ITEM.equals(k) || "sleep_item_end".equals(k) || "end_of_item".equals(k)) {
            return END_OF_ITEM_CHAIN_CANCEL_REASON;
        }
        return CHAIN_CANCEL_REASON;
    }

    public static boolean isForSession(Timer t, String activeSessionKey) {
        if (t == null || activeSessionKey == null) return false;
        String k = activeSessionKey.trim();
        if (k.isEmpty() || !k.equals(t.sessionKey)) return false;
        return isEndOfItem(t) || t.deadlineMs > 0;
    }

    /**
     * 3.5.169：当前媒体自然播放结束时是否由「本集播完停止」接管。
     * 仅在活动会话 + 同会话记录 + 未记录历史（非重复 completed 事件）时触发一次；不匹配/重复一律 none。
     */
    public static String naturalEndDecision(Timer runtime, String activeSessionKey, boolean active,
                                            boolean historyAlreadyRecorded, boolean duplicateEvent) {
        if (!active || historyAlreadyRecorded || duplicateEvent) return NATURAL_END_NONE;
        if (!isEndOfItem(runtime)) return NATURAL_END_NONE;
        if (!isForSession(runtime, activeSessionKey)) return NATURAL_END_NONE;
        return NATURAL_END_STOP;
    }

    /**
     * 进程重建/无会话清理的统一决策：
     * - 无记录：none
     * - 无活动会话/会话标识不同：clear（静默清理，不误停新投屏）
     * - 本集播完模式且同会话活动：arm（不因墙钟过期停止）
     * - 时长模式同会话且已过期：stop（立即优雅停止当前会话）
     * - 时长模式同会话未过期：arm（恢复计时）
     */
    public static Recovery reconcile(Timer persisted, String activeSessionKey, boolean active, long nowMs) {
        Recovery r = new Recovery();
        if (persisted == null) return r;
        if (!active || !isForSession(persisted, activeSessionKey)) {
            r.action = ACTION_CLEAR;
            r.message = "已清理过期或不属于当前会话的定时停止";
            return r;
        }
        if (isEndOfItem(persisted)) {
            r.action = ACTION_ARM;
            r.timer = persisted;
            r.message = END_OF_ITEM_STATUS;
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

    /**
     * 持久化编码：
     * - v2|base64url(sessionKey)|duration|deadlineMs|minutes|setAtMs
     * - v2|base64url(sessionKey)|end_of_item|0|0|setAtMs
     * 读取时兼容 v1 旧记录（v1|base64url(sessionKey)|deadlineMs|minutes|setAtMs，视为 duration）。
     */
    public static String encode(Timer t) {
        if (t == null) return "";
        try {
            if (t.version != VERSION && t.version != LEGACY_VERSION) return "";
            String key = t.sessionKey == null ? "" : t.sessionKey;
            if (key.isEmpty() || key.length() > 160) return "";
            long setAt = t.setAtMs;
            if (setAt <= 0) return "";
            String b64 = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(key.getBytes(StandardCharsets.UTF_8));
            if (isEndOfItem(t)) {
                if (t.deadlineMs != 0L || t.minutes != 0) return "";
                return "v" + VERSION + "|" + b64 + "|" + MODE_END_OF_ITEM + "|0|0|" + setAt;
            }
            ParseResult pr = validateMinutes(t.minutes);
            if (!pr.ok) return "";
            if (t.deadlineMs <= setAt) return "";
            long dur = t.deadlineMs - setAt;
            if (dur != t.minutes * MINUTE_MS) return "";
            if (dur > MAX_DEADLINE_HORIZON_MS) return "";
            return "v" + VERSION + "|" + b64 + "|" + MODE_DURATION + "|" + t.deadlineMs + "|" + t.minutes + "|" + setAt;
        } catch (Throwable e) {
            return "";
        }
    }

    /** 解码持久化记录；旧 v1 duration 记录兼容升级为 v2 Timer；未知版本/字段缺失/损坏/异常值一律安全返回 null。 */
    public static Timer decode(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 512) return null;
        try {
            String[] p = s.split("\\|", -1);
            if (p.length == 5 && ("v" + LEGACY_VERSION).equals(p[0])) {
                return decodeV1(p);
            }
            if (p.length != 6 || !("v" + VERSION).equals(p[0])) return null;
            if (p[1].isEmpty()) return null;
            String key = decodeKey(p[1]);
            if (key == null) return null;
            String modeRaw = p[2] == null ? "" : p[2].trim().toLowerCase(Locale.ROOT);
            if (!MODE_DURATION.equals(modeRaw) && !MODE_END_OF_ITEM.equals(modeRaw)) return null;
            long deadline = Long.parseLong(p[3]);
            int minutes = Integer.parseInt(p[4]);
            long setAt = Long.parseLong(p[5]);
            if (setAt <= 0) return null;
            Timer t = new Timer();
            t.version = VERSION;
            t.sessionKey = key;
            t.mode = modeRaw;
            t.setAtMs = setAt;
            if (MODE_END_OF_ITEM.equals(modeRaw)) {
                if (deadline != 0L || minutes != 0) return null;
                t.deadlineMs = 0L;
                t.minutes = 0;
                return t;
            }
            ParseResult pr = validateMinutes(minutes);
            if (!pr.ok) return null;
            if (deadline <= setAt) return null;
            long dur = deadline - setAt;
            if (dur != minutes * MINUTE_MS) return null;
            if (dur > MAX_DEADLINE_HORIZON_MS) return null;
            t.deadlineMs = deadline;
            t.minutes = minutes;
            return t;
        } catch (Throwable e) {
            return null;
        }
    }

    private static Timer decodeV1(String[] p) {
        if (p == null || p.length != 5 || p[1].isEmpty()) return null;
        String key = decodeKey(p[1]);
        if (key == null) return null;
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
        t.mode = MODE_DURATION;
        t.deadlineMs = deadline;
        t.minutes = minutes;
        t.setAtMs = setAt;
        return t;
    }

    private static String decodeKey(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        try {
            byte[] kb = Base64.getUrlDecoder().decode(b64);
            String key = new String(kb, StandardCharsets.UTF_8);
            if (key.isEmpty() || key.length() > 160) return null;
            for (int i = 0; i < key.length(); i++) {
                if (key.charAt(i) < 0x20) return null;
            }
            return key;
        } catch (Throwable e) {
            return null;
        }
    }
}
