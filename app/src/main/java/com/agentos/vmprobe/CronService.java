package com.agentos.vmprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 真正执行一条周期任务：跑命令 → 结果写进任务历史 → 记一笔「上次跑成什么样」→ 排下一次。
 *
 * <p>跑的方式和用户手点的任务完全一样（同一个 {@link TaskRunner}、同一套 native 槽位），
 * 所以输出、退出码、失败诊断都能在「任务」页里按原样看到——用户不需要为「定时」再学一套东西。
 *
 * <p>为什么用前台服务：一条 `apt-get update` 能跑几分钟，普通后台服务随时会被系统掐掉；
 * 常驻通知上只写「正在跑 <名字>」，跑完立刻撤掉。
 */
public class CronService extends Service {

    private static final String TAG = "AgentOS-Cron";
    private static final String CHANNEL = "agentos-cron";
    private static final int NOTIFY_ID = 1003;

    static void start(Context c, int id) {
        start(c, id, false);
    }

    /** 用户点「立即跑」：暂停中的那条也照跑，不然点了没反应会以为是坏的 */
    static void startNow(Context c, int id) {
        start(c, id, true);
    }

    static void start(Context c, int id, boolean force) {
        Intent i = new Intent(c, CronService.class).putExtra("id", id).putExtra("force", force);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            Log.w(TAG, "起不来周期任务服务: " + t);
            /* 起不来也要把下一次排上，否则这条任务从此就哑了 */
            Cron.afterRun(c, id, -1, "服务起不来：" + t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final int id = intent != null ? intent.getIntExtra("id", 0) : 0;
        final boolean force = intent != null && intent.getBooleanExtra("force", false);
        Cron.Item it = id > 0 ? Cron.find(this, id) : null;
        if (it == null || (!it.on && !force)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFY_ID, build("正在跑「" + it.name + "」", true));
        final Cron.Item item = it;
        new Thread(() -> runOnce(item), "cron-run").start();
        return START_NOT_STICKY;
    }

    private void runOnce(Cron.Item item) {
        int exit = -1;
        String note = "";
        try {
            File files = getFilesDir();
            if (!Env.ready(files)) {
                note = "rootfs 还没解包，这次跳过";
                exit = -2;
            } else {
                TaskRunner.Task t = Runner.get(this).submit(item.cmd, "定时 · " + item.name);
                /* 3.4.15：15 分钟不太够——采集一轮 13 个分类、碰上资源站抽风要重试和补采，
                   真机上跑到了 16 分钟，于是被这里判成 -1「没有输出」，任务页红一条但其实它还在采。
                   放宽到 30 分钟，超时也要说清楚，别让人以为是脚本坏了。 */
                long deadline = System.currentTimeMillis() + 30 * 60 * 1000L;
                while (System.currentTimeMillis() < deadline) {
                    if (!TaskRunner.RUNNING.equals(t.state) && !TaskRunner.QUEUED.equals(t.state)) break;
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException ignored) {
                    }
                }
                exit = t.exit;
                note = summaryOf(t);
                if (exit == -1 && note.isEmpty()) note = "跑了超过 30 分钟还没结束，先不盯了（它自己会继续跑，日志照写）";
            }
        } catch (Throwable e) {
            Log.w(TAG, "周期任务执行异常: " + e);
            note = "执行异常：" + e;
        }

        Cron.afterRun(this, item.id, exit, note);
        boolean fail = exit != 0;
        Notifier.done(this, "定时 · " + item.name + (fail ? " 没跑成" : " 跑完了"),
                (fail ? "退出码 " + exit + "：" : "") + note, fail);
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        stopSelf();
    }

    /** 取一句话结论：有输出就取最后一行非空，没有就按退出码说人话 */
    private String summaryOf(TaskRunner.Task t) {
        String last = "";
        try {
            if (t.out != null && t.out.isFile()) {
                String all = new String(Files.readAllBytes(t.out.toPath()), StandardCharsets.UTF_8);
                for (String line : all.split("\n")) {
                    String s = line.trim();
                    if (!s.isEmpty()) last = s;
                }
            }
        } catch (Throwable ignored) {
        }
        if (!last.isEmpty()) return last.length() > 120 ? last.substring(0, 120) + "…" : last;
        return t.exit == 0 ? "完成" : "没有输出";
    }

    private Notification build(String text, boolean ongoing) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "周期任务",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.setDescription("到点跑一条命令时，这里显示它在跑什么");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setContentTitle("Debian 环境 · 周期任务")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setOngoing(ongoing)
                .setShowWhen(false)
                .setContentIntent(pi)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}