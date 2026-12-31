package com.agentos.vmprobe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * 开机 / 装新包 / 解锁时补自启。
 *
 * <p>为什么需要：Android 装包会 force-stop 整个包，同 uid 的站点进程全被 kill；
 * 重启手机更是全部清空。以前只有「打开 App 才补」，用户装完新版回来看到一片「已停止」。
 */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "AgentOS-Boot";

    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent != null ? intent.getAction() : null;
        if (a == null) return;
        boolean hit = Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || "android.intent.action.USER_UNLOCKED".equals(a)
                || "android.intent.action.QUICKBOOT_POWERON".equals(a)
                || "com.htc.intent.action.QUICKBOOT_POWERON".equals(a);
        if (!hit) return;
        /* 闹钟在重启后一定会丢：先把周期任务重排一遍，再管服务。
           这两件事互不依赖，周期任务也不该因为「没配自启服务」就跟着跳过 */
        try {
            Cron.scheduleAll(c);
        } catch (Throwable t) {
            Log.w(TAG, "重排周期任务失败: " + t);
        }
        /* 3.5.146：内网服务台按用户持久化开关恢复（开机/装新包/解锁），不强制默认开启；
           即使没有标自启的 guest 服务也要单独恢复 LanPortal 与前台保活守护。 */
        try {
            boolean lpOn = LanPortalKeepAliveService.isEnabled(c);
            int lpPort = LanPortalKeepAliveService.prefs(c).getInt("port", 8086);
            if (LanPortalPolicy.shouldRun(lpOn, PowerGuard.active(c), lpPort)) {
                Log.i(TAG, a + "：恢复内网服务台守护");
                LanPortalKeepAliveService.start(c);
            }
        } catch (Throwable t) {
            Log.w(TAG, "恢复内网服务台失败: " + t);
        }
        if (AutoStart.autoCount(c) <= 0) {
            Log.i(TAG, a + "：没有标了自启的服务，跳过");
            return;
        }
        /* 3.5.108：低电保护中不补自启，等用户充电/恢复后一键恢复 */
        if (PowerGuard.active(c)) {
            Log.i(TAG, a + "：低电保护中，跳过补自启");
            return;
        }
        Log.i(TAG, a + "：去补自启");
        /* 记一笔「这一轮开机我们被叫到过」，概览靠它判断系统的自启动开关到底有没有放行 */
        c.getSharedPreferences("boot", Context.MODE_PRIVATE).edit()
                .putLong("last", System.currentTimeMillis()).apply();
        AutoStartService.start(c, whyOf(a));
    }

    private static String whyOf(String action) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) return "开机";
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return "装了新版本";
        if ("android.intent.action.USER_UNLOCKED".equals(action)) return "解锁";
        return "开机";
    }
}