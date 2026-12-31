package com.agentos.vmprobe;

import java.util.Locale;

/**
 * 3.5.147：音频投屏断点续播/周期进度纯 JVM 策略（无 Android 依赖，主机 AudioResumeHarness 可直接测试）。
 *
 * <p>统一音频识别、续播文案与 toast 字段判定、音频进度周期落盘节流、队列推进规则和回本地时的
 * seek 位置夹取，生产代码与测试共用同一套实现，避免主机侧镜像漂移。
 */
public final class AudioResumePolicy {

    private AudioResumePolicy() {
    }

    /** 音频投屏期间周期保存进度的最小间隔。 */
    public static final long PROGRESS_INTERVAL_MS = 5_000L;
    /** 进度至少前进该幅度才再写一次（暂停/缓冲不刷盘）。 */
    public static final long PROGRESS_MIN_DELTA_MS = 2_000L;
    /** 本地恢复时距离末尾小于该值视为已播完，从头开始本地播放。 */
    public static final long LOCAL_RESTORE_TAIL_MS = 300L;

    public static boolean isAudio(String kind, String mime) {
        String k = kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT);
        String m = mime == null ? "" : mime.trim().toLowerCase(Locale.ROOT);
        return "audio".equals(k) || m.startsWith("audio/");
    }

    /** 续播按钮文案：音频「接着听」，视频/其他「接着看」。 */
    public static String resumeActionLabel(String kind) {
        return "audio".equals(kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT)) ? "接着听" : "接着看";
    }

    /**
     * 是否到周期保存音频进度的时间点：首次到达间隔立即写；之后需满足间隔且进度前进 ≥2s。
     * 传入位置为负或时长未知/无效时不写（避免把 0 进度覆盖到已有历史）。
     */
    public static boolean shouldPersistProgress(long lastSavedAt, long now, long lastSavedPos, long posMs,
                                                long durMs) {
        if (posMs <= 0) return false;
        if (durMs <= 0) return false;
        if (lastSavedAt > 0 && now - lastSavedAt < PROGRESS_INTERVAL_MS) return false;
        if (lastSavedAt <= 0) return true;
        if (Math.abs(posMs - lastSavedPos) >= PROGRESS_MIN_DELTA_MS) return true;
        return false;
    }

    /** 音频队列推进：与 LanCastBridge.nextIndex 完全同口径（seq/list/one/shuffle）。 */
    public static int nextQueueIndex(int count, int idx, String mode) {
        if (count <= 0) return -1;
        if (idx < 0 || idx >= count) return -1;
        String m = mode == null ? "" : mode.trim().toLowerCase(Locale.ROOT);
        if ("one".equals(m)) return idx;
        if ("list".equals(m)) return (idx + 1) % count;
        if ("shuffle".equals(m)) return count > 1 ? (idx + 1) % count : idx;
        return idx + 1 < count ? idx + 1 : -1;
    }

    /**
     * 回本地时本地 audio/video 元素的 seek 目标（毫秒）：远端位置 ≤0 则 0；未知本地时长按远端位置；
     * 落在本地末尾 300ms 内视为播完回到 0，避免恢复后立即再次 ended。
     */
    public static long localRestoreSeekMs(long remotePosMs, long localDurationMs) {
        long p = Math.max(0, remotePosMs);
        if (p <= 0) return 0;
        if (localDurationMs > 0 && p >= localDurationMs - LOCAL_RESTORE_TAIL_MS) return 0;
        return p;
    }

    /**
     * 续播 toast 文案（按服务端返回字段判定：resumedFromMs>0 且未被忽略才算续播成功；
     * 被忽略时显示 startMsNote 中文原因）。
     */
    public static String resumeToastSuffix(long resumedFromMs, boolean startMsIgnored, String startMsNote,
                                           String kind) {
        String out = "";
        if (resumedFromMs > 0 && !startMsIgnored) {
            out = " · 已从 " + CastResumePolicy.formatHms(resumedFromMs)
                    + ("audio".equals(kind) ? " 接着听" : " 继续");
        }
        String note = startMsNote == null ? "" : startMsNote.trim();
        if (startMsIgnored && !note.isEmpty()) out += " · " + note;
        return out;
    }

    /** 历史卡片音频续播说明文案。 */
    public static String historyResumeLine(String kind, long resumeMs) {
        if (isAudio(kind, "")) {
            return "上次听到 " + CastResumePolicy.formatHms(resumeMs) + " · 接着听 / 从头播放";
        }
        return "上次看到 " + CastResumePolicy.formatHms(resumeMs);
    }
}
