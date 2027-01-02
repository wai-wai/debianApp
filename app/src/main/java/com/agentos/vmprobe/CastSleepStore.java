package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 3.5.168：投屏睡眠定时持久化（SharedPreferences，独立于别名/失败提示/中断续播上下文）。
 *
 * <p>仅保存单条记录：会话标识 + 绝对截止时间戳 + 分钟数 + 设置时间 + 版本。损坏/未知版本/空值
 * 读取时自动清理并返回 null；使用 commit 同步落盘，确保设置后立即强杀进程也能恢复。
 */
final class CastSleepStore {

    private CastSleepStore() {
    }

    static final String PREFS = "cast_sleep_timer";
    static final String KEY_TIMER = "timer";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static CastSleepTimerPolicy.Timer load(Context ctx) {
        if (ctx == null) return null;
        try {
            SharedPreferences sp = prefs(ctx);
            String raw = sp.getString(KEY_TIMER, "");
            if (raw == null || raw.trim().isEmpty()) return null;
            CastSleepTimerPolicy.Timer t = CastSleepTimerPolicy.decode(raw);
            if (t == null) {
                // 损坏/旧版本记录安全清理，避免幽灵定时。
                try { sp.edit().remove(KEY_TIMER).commit(); } catch (Throwable ignored) {}
                return null;
            }
            return t;
        } catch (Throwable e) {
            return null;
        }
    }

    static boolean save(Context ctx, CastSleepTimerPolicy.Timer t) {
        if (ctx == null || t == null) return false;
        String raw = CastSleepTimerPolicy.encode(t);
        if (raw.isEmpty()) return false;
        try {
            return prefs(ctx).edit().putString(KEY_TIMER, raw).commit();
        } catch (Throwable e) {
            return false;
        }
    }

    static boolean has(Context ctx) {
        if (ctx == null) return false;
        try {
            String raw = prefs(ctx).getString(KEY_TIMER, "");
            return raw != null && !raw.trim().isEmpty();
        } catch (Throwable e) {
            return false;
        }
    }

    static void clear(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences sp = prefs(ctx);
            if (sp.contains(KEY_TIMER)) sp.edit().remove(KEY_TIMER).commit();
        } catch (Throwable ignored) {
        }
    }
}
