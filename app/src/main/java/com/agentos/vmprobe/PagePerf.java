package com.agentos.vmprobe;

import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

/** 3.5.130：轻量 UI 线程慢渲染日志。超过 300ms 记一条 Logcat（tag AgentOSPerf），便于 AVD/真机回归。 */
final class PagePerf {
    static final String TAG = "AgentOSPerf";
    static final long SLOW_MS = 300;
    private static volatile java.io.File perfFile;

    private PagePerf() {
    }

    /** 3.5.132：部分厂商（vivo 等 user 版本）会屏蔽第三方应用 logcat，同时落一份到应用私有文件便于抓实测 */
    static void bindFile(java.io.File f) {
        perfFile = f;
    }

    static void log(String msg) {
        Log.i(TAG, msg);
        java.io.File f = perfFile;
        if (f == null) return;
        try {
            String line = new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US)
                    .format(new java.util.Date()) + " " + msg + "\n";
            try (java.io.FileOutputStream fo = new java.io.FileOutputStream(f, true)) {
                fo.write(line.getBytes("UTF-8"));
            }
            if (f.length() > 256 * 1024) {
                // keep the tail bounded: only rewrite when it gets large
                java.util.List<String> lines = java.nio.file.Files.readAllLines(f.toPath(), java.nio.charset.StandardCharsets.UTF_8);
                int from = Math.max(0, lines.size() - 1500);
                StringBuilder sb = new StringBuilder();
                for (int i = from; i < lines.size(); i++) sb.append(lines.get(i)).append('\n');
                java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    static long now() {
        return SystemClock.elapsedRealtime();
    }

    static int countViews(View v) {
        if (v == null) return 0;
        int n = 1;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countViews(g.getChildAt(i));
        }
        return n;
    }

    static void logIfSlow(String page, long startMs, View root) {
        long ms = SystemClock.elapsedRealtime() - startMs;
        if (ms >= SLOW_MS) {
            log("slow-render page=" + page + " ms=" + ms + " views=" + countViews(root));
        }
    }
}