package com.agentos.vmprobe;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 3.5.142：LanPortal 视频投屏「断点续播」纯 JVM 策略（无 Android 依赖，主机 harness 可直接复用）。
 *
 * <p>集中处理：起始进度合法性校验与夹取、有效续播进度判定、按媒体时长夹取、可读时长格式化。
 * 生产代码与测试共用同一套阈值，避免主机侧镜像漂移。
 */
public final class CastResumePolicy {

    private CastResumePolicy() {
    }

    /** 有效续播进度下限：短于 5s 不视为可续播（从头播即可）。 */
    public static final long MIN_RESUME_MS = 5_000L;
    /** 可续播的媒体最小时长：短于 60s 不做断点续播。 */
    public static final long MIN_DURATION_MS = 60_000L;
    /** 进度占比上限：超过时长 90% 视为接近播完，不再续播。 */
    public static final double MAX_RATIO = 0.9;
    /** 起始进度绝对上限：24h（媒体时长未知时兜底夹取）。 */
    public static final long MAX_START_MS = 24L * 3600 * 1000;
    /** 等待接收端媒体就绪的最长时间（Seek 前轮询）。 */
    public static final long SEEK_READY_TIMEOUT_MS = 2_500L;
    /** 起始进度 Seek 最大重试次数（短退避）。 */
    public static final int SEEK_MAX_RETRIES = 3;
    /** 3.5.147：表单传入非数字起始进度的内部哨兵值（由 normalizeStartMs 转为中文非法提示）。 */
    public static final long INVALID_START_MS = Long.MIN_VALUE;

    /** 归一化后的起始进度规格。 */
    public static final class StartSpec {
        /** 实际下发的起始进度（已夹取到非负 / 上限内）。 */
        public final long startMs;
        /** 传入值被修正/忽略（负数、超上限等）时为 true。 */
        public final boolean ignored;
        /** 中文提示文案（无修正时为空串）。 */
        public final String note;

        StartSpec(long startMs, boolean ignored, String note) {
            this.startMs = Math.max(0, startMs);
            this.ignored = ignored;
            this.note = note == null ? "" : note;
        }
    }

    /**
     * 判定一条历史进度是否值得断点续播：非图片、进度 ≥5s、时长 >60s、未到 90% 末尾、未播完。
     */
    public static boolean isResumeable(String kind, long positionMs, long durationMs) {
        if ("image".equals(kind == null ? "" : kind.trim())) return false;
        if (positionMs < MIN_RESUME_MS) return false;
        if (durationMs <= 0) return false;
        if (durationMs < MIN_DURATION_MS) return false;
        if (positionMs >= durationMs) return false;
        return positionMs <= (long) (durationMs * MAX_RATIO);
    }

    /**
     * 校验/夹取起始进度：负数忽略为 0；超 24h 上限按上限夹取；图片强制 0。
     * 非法值不抛错，返回 {@link StartSpec} 携带中文提示，兼容旧调用（不传 startMs 视为 0）。
     */
    public static StartSpec normalizeStartMs(long raw, String kind) {
        if ("image".equals(kind == null ? "" : kind.trim())) {
            return new StartSpec(0, false, "");
        }
        if (raw == INVALID_START_MS) {
            return new StartSpec(0, true, "起始进度格式无效，已忽略，从头播放");
        }
        if (raw < 0) {
            return new StartSpec(0, true, "起始进度为负数，已忽略，从头播放");
        }
        if (raw > MAX_START_MS) {
            return new StartSpec(MAX_START_MS, true,
                    "起始进度超出上限，已按 " + formatHms(MAX_START_MS) + " 处理");
        }
        return new StartSpec(raw, false, "");
    }

    /** 3.5.147：解析表单 startMs 文本为原始值；非数字返回 INVALID_START_MS，交给 normalizeStartMs 生成中文提示。 */
    public static long parseStartText(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return 0L;
        try {
            return Long.parseLong(s);
        } catch (Throwable e) {
            return INVALID_START_MS;
        }
    }

    /** 按媒体时长夹取起始进度（时长未知时保持非负原值）；预留 1s 缓冲避免落在末尾。 */
    public static long clampToDuration(long startMs, long durationMs) {
        long s = Math.max(0, startMs);
        if (durationMs <= 0) return s;
        long max = Math.max(0, durationMs - 1_000L);
        return Math.min(s, max);
    }

    /** mm:ss（或 h:mm:ss）格式化，供面板/历史卡片展示。 */
    public static String formatHms(long ms) {
        long t = Math.max(0, ms);
        long h = TimeUnit.MILLISECONDS.toHours(t);
        long m = TimeUnit.MILLISECONDS.toMinutes(t) % 60;
        long s = TimeUnit.MILLISECONDS.toSeconds(t) % 60;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
}
