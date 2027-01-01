package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 3.5.167：按设备 key 持久化「上次投屏失败」标记（类型 + 时间 + 次数）。
 *
 * <p>独立 SharedPreferences 文件，不修改 CastManualStore 的 items/别名/上次使用数据，旧数据自然兼容；
 * 记录 key 使用 UDN/location/控制地址任一命中，手动设备改地址时迁移，投屏成功后清除，7 天过期不显示。
 * 文案分类与编解码全部委托纯 JVM {@link CastFailureHintPolicy}；IO/损坏异常静默降级，不影响投屏。
 */
public final class CastFailureStore {

    private CastFailureStore() {
    }

    private static final String PREF = "cast_failure_hints";
    private static final String KEY = "entries";
    private static final Object LOCK = new Object();

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static Map<String, CastFailureHintPolicy.FailureRecord> loadLocked(Context ctx, long now) {
        SharedPreferences p = sp(ctx);
        String raw = "";
        try {
            raw = p.getString(KEY, "");
        } catch (Throwable ignored) {
        }
        Map<String, CastFailureHintPolicy.FailureRecord> map =
                CastFailureHintPolicy.decodeStore(raw, now);
        try {
            String clean = CastFailureHintPolicy.encodeStore(map);
            if (raw != null && !raw.isEmpty() && !clean.equals(raw)) {
                p.edit().putString(KEY, clean).apply();
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private static void saveLocked(Context ctx, Map<String, CastFailureHintPolicy.FailureRecord> map) {
        try {
            String json = CastFailureHintPolicy.encodeStore(map);
            sp(ctx).edit().putString(KEY, json).apply();
        } catch (Throwable ignored) {
        }
    }

    static List<String> keysOf(DlnaSender.Device d) {
        return CastManualStore.deviceKeys(d);
    }

    static List<String> keysOf(LanCastBridge.DeviceInfo i) {
        List<String> keys = new ArrayList<>();
        if (i == null) return keys;
        for (String k : new String[]{i.udn, i.location, i.ip}) {
            String s = k == null ? "" : k.trim();
            if (!s.isEmpty() && !keys.contains(s)) keys.add(s);
        }
        return keys;
    }

    /** 记录一次设备连接失败；reason 任意异常/错误文本，由策略安全归类并持久化。 */
    static void recordFailure(Context ctx, DlnaSender.Device d, String reason) {
        if (ctx == null || d == null) return;
        recordFailureKeys(ctx, keysOf(d), reason);
    }

    static void recordFailure(Context ctx, LanCastBridge.DeviceInfo info, String reason) {
        if (ctx == null || info == null) return;
        recordFailureKeys(ctx, keysOf(info), reason);
    }

    static void recordFailureKeys(Context ctx, List<String> keys, String reason) {
        if (ctx == null) return;
        List<String> ks = CastFailureHintPolicy.normalizeKeys(keys);
        if (ks.isEmpty()) return;
        synchronized (LOCK) {
            try {
                long now = System.currentTimeMillis();
                Map<String, CastFailureHintPolicy.FailureRecord> map = loadLocked(ctx, now);
                CastFailureHintPolicy.recordFailure(map, ks, reason, now);
                saveLocked(ctx, map);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 投屏成功（含切换/历史续播成功）后清除设备失败标记。 */
    static void clearForDevice(Context ctx, DlnaSender.Device d) {
        if (ctx == null || d == null) return;
        clearForKeys(ctx, keysOf(d));
    }

    static void clearForKeys(Context ctx, List<String> keys) {
        if (ctx == null) return;
        List<String> ks = CastFailureHintPolicy.normalizeKeys(keys);
        if (ks.isEmpty()) return;
        synchronized (LOCK) {
            try {
                long now = System.currentTimeMillis();
                Map<String, CastFailureHintPolicy.FailureRecord> map = loadLocked(ctx, now);
                int before = map.size();
                CastFailureHintPolicy.clearForDevice(map, ks);
                if (map.size() != before) saveLocked(ctx, map);
            } catch (Throwable ignored) {
            }
        }
    }

    static void migrateDevice(Context ctx, DlnaSender.Device oldD, DlnaSender.Device newD) {
        if (ctx == null || oldD == null || newD == null) return;
        List<String> oldKeys = keysOf(oldD);
        List<String> newKeys = keysOf(newD);
        if (oldKeys.isEmpty() || newKeys.isEmpty()) return;
        synchronized (LOCK) {
            try {
                long now = System.currentTimeMillis();
                Map<String, CastFailureHintPolicy.FailureRecord> map = loadLocked(ctx, now);
                String before = CastFailureHintPolicy.encodeStore(map);
                CastFailureHintPolicy.migrateKeys(map, oldKeys, newKeys, now);
                if (!before.equals(CastFailureHintPolicy.encodeStore(map))) saveLocked(ctx, map);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 设备列表/候选旁的一行中文标记；无记录/过期/异常返回空串。 */
    static String tagForDevice(Context ctx, DlnaSender.Device d, long now) {
        if (ctx == null || d == null) return "";
        return tagForKeys(ctx, keysOf(d), now);
    }

    static String tagForInfo(Context ctx, LanCastBridge.DeviceInfo info, long now) {
        if (ctx == null || info == null) return "";
        return tagForKeys(ctx, keysOf(info), now);
    }

    static String tagForKeys(Context ctx, List<String> keys, long now) {
        if (ctx == null) return "";
        try {
            synchronized (LOCK) {
                Map<String, CastFailureHintPolicy.FailureRecord> map = loadLocked(ctx, now);
                return CastFailureHintPolicy.displayTagForDevice(map, keys, now);
            }
        } catch (Throwable ignored) {
            return "";
        }
    }

    static CastFailureHintPolicy.FailureRecord recordForDevice(Context ctx, DlnaSender.Device d, long now) {
        if (ctx == null || d == null) return null;
        try {
            synchronized (LOCK) {
                Map<String, CastFailureHintPolicy.FailureRecord> map = loadLocked(ctx, now);
                return CastFailureHintPolicy.findForDevice(map, keysOf(d), now);
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 诊断/测试用：读取所有未过期记录。 */
    static Map<String, CastFailureHintPolicy.FailureRecord> snapshot(Context ctx, long now) {
        try {
            synchronized (LOCK) {
                return loadLocked(ctx, now);
            }
        } catch (Throwable ignored) {
            return new java.util.LinkedHashMap<>();
        }
    }
}
