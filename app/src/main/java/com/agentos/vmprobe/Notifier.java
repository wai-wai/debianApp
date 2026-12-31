package com.agentos.vmprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * 一次性结果通知：命令跑完 / 失败、流水线跑完时弹一条，点一下回到 App。
 *
 * <p>和 {@link KeepAliveService} 的常驻通知分开用两条通道：常驻那条是 LOW（不响不亮屏），
 * 这条是 DEFAULT，允许响一下——用户把 App 扔后台去干别的，跑完得能被告知一声。
 * 界面在前台时不发，界面里已经有 toast 和列表刷新，再弹通知就是噪音。
 */
final class Notifier {

    private static final String CHANNEL = "agentos-done";
    private static final int BASE_ID = 2001;
    private static int nextId = BASE_ID;

    private Notifier() {
    }

    static void done(Context c, String title, String text, boolean fail) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || !nm.areNotificationsEnabled()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "运行结果",
                        NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("命令、流水线跑完或失败时提示一下");
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(c, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);
            b.setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setSubText("AgentOS")
                    .setColor(fail ? 0xFFE5484D : 0xFF3468F5)
                    .setColorized(false)
                    .setSmallIcon(R.drawable.ic_stat_agentos)
                    .setAutoCancel(true)
                    .setCategory(fail ? Notification.CATEGORY_ERROR : Notification.CATEGORY_STATUS)
                    .setContentIntent(pi);
            if (fail) b.setDefaults(Notification.DEFAULT_ALL);

            // id 轮转，避免后一条把前一条盖掉；滚过一圈就复用，不会无限堆
            int id = nextId++;
            if (nextId > BASE_ID + 16) nextId = BASE_ID;
            nm.notify(id, b.build());
        } catch (Throwable ignored) {
            // 通知失败不影响任务结果
        }
    }
}