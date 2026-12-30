package com.agentos.vmprobe;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.108 电量监控与低电量保护。
 *
 * <p>只负责「读电量 + 持久化低电保护状态/日志」，具体停哪些服务、怎么拉起由 MainActivity 按既有
 * stopSvcCmd / restartSvcCmd 执行。状态落盘在 lowbatt 偏好里，重启 App 或系统杀进程后依然生效，
 * 防止守夜/自启/多机自动守护在电量恢复前把已停服务误拉起。
 */
final class PowerGuard {

    static final String PREF = "lowbatt";
    static final int DEFAULT_THRESHOLD = 20;
    /** 阈值可选档位（百分比），默认 20 */
    static final int[] THRESHOLDS = {10, 15, 20, 30, 40, 50};
    private static final String LOG_FILE = "lowbatt.log";
    private static final long LOG_CAP = 512L * 1024L;

    static final class Info {
        int level = -1;
        boolean charging;
        boolean present = true;
        boolean plugged;
        String plugText = "未知";
    }

    private PowerGuard() {
    }

    /**
     * 同时读 BatteryManager（电量属性/充电状态）和 ACTION_BATTERY_CHANGED 粘性广播（plugged/status/scale）。
     * 任一来源缺失用另一来源兜底；都读不到时 level=-1（界面显示「未知」，不会误触发）。
     */
    static Info read(Context c) {
        Info out = new Info();
        Intent sticky = null;
        try {
            sticky = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        } catch (Throwable ignored) {
        }
        int rawLevel = -1, scale = -1, status = -1, plugged = 0;
        if (sticky != null) {
            try {
                rawLevel = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                out.present = sticky.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
            } catch (Throwable ignored) {
            }
        }
        int pct = -1;
        if (rawLevel >= 0 && scale > 0) pct = Math.round(rawLevel * 100f / scale);
        int cap = -1;
        boolean bmCharging = false;
        try {
            BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                bmCharging = bm.isCharging();
            }
        } catch (Throwable ignored) {
        }
        /* 真机实测（vivo V1921A / Android 10）：adb dumpsys battery set level 后粘性广播立刻更新，
           BatteryManager.BATTERY_PROPERTY_CAPACITY 仍可能是旧值；所以优先用广播的 level/scale，
           广播读不到时才回落到 BatteryManager 属性。充电状态同理，有广播 status 时以广播为准。 */
        if (pct < 0 && cap >= 0 && cap <= 100) pct = cap;
        out.level = pct;
        out.plugged = plugged != 0;
        if (status >= 0) {
            out.charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL
                    || plugged != 0;
        } else {
            out.charging = bmCharging || plugged != 0;
        }
        if (plugged == BatteryManager.BATTERY_PLUGGED_AC) out.plugText = "AC 电源";
        else if (plugged == BatteryManager.BATTERY_PLUGGED_USB) out.plugText = "USB";
        else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) out.plugText = "无线充电";
        else out.plugText = out.charging ? "已接通电源" : "电池供电";
        return out;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static int threshold(Context c) {
        int t = sp(c).getInt("threshold", DEFAULT_THRESHOLD);
        return t >= 1 && t <= 100 ? t : DEFAULT_THRESHOLD;
    }

    static void setThreshold(Context c, int t) {
        if (t < 1 || t > 100) t = DEFAULT_THRESHOLD;
        sp(c).edit().putInt("threshold", t).apply();
    }

    static boolean active(Context c) {
        return sp(c).getBoolean("active", false);
    }

    static long at(Context c) {
        return sp(c).getLong("at", 0L);
    }

    static int levelAtStop(Context c) {
        return sp(c).getInt("level", -1);
    }

    static int thresholdAtStop(Context c) {
        return sp(c).getInt("threshold_at", DEFAULT_THRESHOLD);
    }

    static int countAtStop(Context c) {
        return sp(c).getInt("count", 0);
    }

    static String reason(Context c) {
        String s = sp(c).getString("reason", "");
        return s == null ? "" : s;
    }

    static long restoredAt(Context c) {
        return sp(c).getLong("restored_at", 0L);
    }

    static long lastAt(Context c) {
        return sp(c).getLong("last_at", 0L);
    }

    static int lastLevel(Context c) {
        return sp(c).getInt("last_level", -1);
    }

    static int lastCount(Context c) {
        return sp(c).getInt("last_count", 0);
    }

    static String lastReason(Context c) {
        String s = sp(c).getString("last_reason", "");
        return s == null ? "" : s;
    }

    static long lastRestoredAt(Context c) {
        return sp(c).getLong("last_restored_at", 0L);
    }

    static String lastList(Context c) {
        String s = sp(c).getString("last_list", "");
        return s == null ? "" : s;
    }

    /** 当前低电保护停掉的服务：每项 {name, port}；不在保护中返回空表 */
    static List<String[]> stoppedList(Context c) {
        List<String[]> out = new ArrayList<>();
        if (!active(c)) return out;
        return parseList(sp(c).getString("stopped", ""));
    }

    static List<String[]> parseList(String raw) {
        List<String[]> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String ln : raw.split("\n")) {
            if (ln.isEmpty()) continue;
            String[] f = ln.split("\t", -1);
            if (f.length < 2 || f[1].isEmpty()) continue;
            out.add(new String[]{f[0], f[1]});
        }
        return out;
    }

    static List<String[]> lastStoppedList(Context c) {
        return parseList(lastList(c));
    }

    static boolean isProtectedPort(Context c, String port) {
        if (port == null || port.isEmpty() || !active(c)) return false;
        for (String[] s : stoppedList(c)) {
            if (port.equals(s[1])) return true;
        }
        return false;
    }

    /**
     * 3.5.117：投屏是否应被低电保护拦截。
     * 低电保护中且仍低于阈值/未充电 → 禁止新建投屏；当前电量已低于阈值且未充电 → 也先拦截。
     * 充电或电量恢复到阈值后不再拦截（低电保护不会自动恢复投屏，但允许用户手动重新投屏）。
     */
    static boolean castBlockedByPower(Context c) {
        if (c == null) return false;
        Info info = read(c);
        boolean recovered = LowBatteryPolicy.restoreReady(info.charging, info.level, info.present, threshold(c));
        if (active(c)) return !recovered;
        return info.present && info.level >= 0 && !info.charging && info.level < threshold(c);
    }

    /**
     * 进入低电保护：持久化原因、触发时电量/阈值与「停止前正在运行的服务列表」。
     * 必须在真正发停止命令之前调用——这样守夜/自启/多机守护下一轮扫描就会立刻看到保护状态并让路。
     */
    static void markActive(Context c, int level, int threshold, String reason, List<String[]> stopped) {
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        StringBuilder names = new StringBuilder();
        for (String[] s : stopped) {
            if (sb.length() > 0) sb.append("\n");
            String nm = s[0] == null ? "" : s[0].replace('\t', ' ').replace('\n', ' ');
            sb.append(nm).append('\t').append(s[1]);
            if (names.length() > 0) names.append("、");
            names.append(s[0]).append("(:").append(s[1]).append(")");
        }
        String list = sb.toString();
        sp(c).edit()
                .putBoolean("active", true)
                .putLong("at", now)
                .putInt("level", level)
                .putInt("threshold_at", threshold)
                .putInt("count", stopped.size())
                .putString("reason", reason)
                .putString("stopped", list)
                .putLong("last_at", now)
                .putInt("last_level", level)
                .putInt("last_count", stopped.size())
                .putString("last_reason", reason)
                .putString("last_list", list)
                .putLong("last_restored_at", 0L)
                .apply();
        appendLog(c, "触发低电保护：" + reason);
        appendLog(c, "停止前运行中的服务（" + stopped.size() + " 个）："
                + (names.length() == 0 ? "（无）" : names.toString()));
    }

    static void markRestored(Context c, String note) {
        long now = System.currentTimeMillis();
        sp(c).edit()
                .putBoolean("active", false)
                .putLong("restored_at", now)
                .putLong("last_restored_at", now)
                .remove("stopped")
                .apply();
        appendLog(c, "低电保护已解除" + (note == null || note.isEmpty() ? "" : "：" + note));
    }

    static void appendLog(Context c, String msg) {
        try {
            File f = new File(c.getFilesDir(), LOG_FILE);
            if (f.length() > LOG_CAP) {
                byte[] tail = new byte[(int) Math.min(f.length(), 256 * 1024)];
                try (FileInputStream in = new FileInputStream(f)) {
                    long skip = f.length() - tail.length;
                    long got = 0;
                    while (got < skip) {
                        long n = in.skip(skip - got);
                        if (n <= 0) break;
                        got += n;
                    }
                    int off = 0;
                    while (off < tail.length) {
                        int n = in.read(tail, off, tail.length - off);
                        if (n <= 0) break;
                        off += n;
                    }
                }
                try (FileOutputStream out = new FileOutputStream(f, false)) {
                    out.write(tail);
                }
            }
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
            String line = "[" + ts + "] " + msg + "\n";
            try (FileOutputStream out = new FileOutputStream(f, true)) {
                out.write(line.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    static String readLog(Context c, int maxLines) {
        File f = new File(c.getFilesDir(), LOG_FILE);
        if (!f.isFile()) return "";
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Throwable e) {
            return "";
        }
        String all = sb.toString();
        if (maxLines <= 0) return all;
        String[] ls = all.split("\n");
        int from = Math.max(0, ls.length - maxLines);
        StringBuilder out = new StringBuilder();
        for (int i = from; i < ls.length; i++) out.append(ls[i]).append('\n');
        return out.toString();
    }
}
