package com.agentos.vmprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.IBinder;

/**
 * 前台服务保活：任务/终端/流水线在跑的时候挂一个常驻通知，退到后台不被系统回收。
 *
 * <p>为什么要这个：native 监督器是<b>进程内</b>状态，App 进程一被回收，正在跑的 apt 就断了，
 * 用户回来只看到一条「中断」。Android 8 以后后台进程优先级低，必须靠前台服务把进程钉住。
 *
 * <p>targetSdk 28，所以不需要 POST_NOTIFICATIONS 运行时权限，也不用在 Android 14 上声明
 * foregroundServiceType（那条从 targetSdk 34 起才强制）。
 */
public class KeepAliveService extends Service {

    private static final String CHANNEL = "agentos-fg";
    private static final int NOTIFY_ID = 1001;
    private static final String EXTRA_TEXT = "text";

    /** 已经在跑就不用重复 start，避免每次任务状态变化都重启服务 */
    private static String currentText;

    /* 3.4.6：静音音轨。vivo 的冻结策略不只认「前台服务 + DEFAULT 通知」，实测 150 s 后
       照样进 freezer:/frozen（8091 连得上但一个字不回）。但只要进程里有一条处于
       playing 状态的 AudioTrack，系统就把它算作「正在播媒体」的应用，不再被冻。
       这里写全 0 采样，音量置 0，用户完全听不到。 */
    private AudioTrack silent;
    private volatile boolean silentRunning;

    static void start(Context c, String text) {
        if (text == null) text = "后台任务运行中";
        if (text.equals(currentText)) return;
        currentText = text;
        Intent i = new Intent(c, KeepAliveService.class).putExtra(EXTRA_TEXT, text);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
            // 少数 ROM 拒绝后台启动前台服务，保活失败不影响任务本身
            currentText = null;
        }
    }

    static void stop(Context c) {
        currentText = null;
        try {
            c.stopService(new Intent(c, KeepAliveService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String text = intent != null ? intent.getStringExtra(EXTRA_TEXT) : null;
        if (text == null) text = "后台任务运行中";
        startForeground(NOTIFY_ID, build(text));
        startSilentTrack();
        /* 3.4.5：STICKY，被系统回收后让系统自己把服务拉回来；原来是 NOT_STICKY 就再也不回来了 */
        return START_STICKY;
    }

    /** 起一条听不见的音轨，只为了让系统认为这个进程「正在播媒体」而不进 freezer */
    private void startSilentTrack() {
        if (silentRunning) return;
        try {
            final int sr = 8000;
            int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            final int buf = Math.max(min > 0 ? min : 4096, sr); // 约 1 s 缓冲
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(buf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            t.setVolume(0f);
            t.play();
            silent = t;
            silentRunning = true;
            final byte[] zeros = new byte[Math.max(1024, buf / 4)];
            new Thread(() -> {
                while (silentRunning) {
                    try {
                        silent.write(zeros, 0, zeros.length);
                    } catch (Throwable e) {
                        break;
                    }
                    try {
                        Thread.sleep(120);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }, "agentos-silent").start();
        } catch (Throwable ignored) {
            silentRunning = false;
        }
    }

    private void stopSilentTrack() {
        silentRunning = false;
        try {
            if (silent != null) {
                silent.pause();
                silent.flush();
                silent.release();
            }
        } catch (Throwable ignored) {
        }
        silent = null;
    }

    @Override
    public void onDestroy() {
        stopSilentTrack();
        super.onDestroy();
    }

    private Notification build(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            /* 3.4.5：IMPORTANCE_LOW 的通知在 vivo 上会被当成「可以冻的」，实测进程照样进 freezer:/frozen
               （8091 连得上但一个字不回）。抬到 DEFAULT + 静音，状态栏留图标，系统才认这是真前台。 */
            NotificationChannel ch = new NotificationChannel(CHANNEL, "站点/任务运行中",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            ch.setDescription("命令、终端会话、流水线或站点服务运行时的常驻提示");
            nm.createNotificationChannel(ch);
        }

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setContentTitle("Debian 环境")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(pi)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}