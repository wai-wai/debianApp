package com.agentos.vmprobe;

import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

/** 3.5.130：轻量 UI 线程慢渲染日志。超过 300ms 记一条 Logcat（tag AgentOSPerf），便于 AVD/真机回归。 */
final class PagePerf {
    static final String TAG = "AgentOSPerf";
    static final long SLOW_MS = 300;

    private PagePerf() {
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
            Log.i(TAG, "slow-render page=" + page + " ms=" + ms + " views=" + countViews(root));
        }
    }
}