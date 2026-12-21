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

/**
 * 没有界面的时候补自启：开机、装新包、解锁之后由 {@link BootReceiver} 叫起来，
 * 在后台把「自启」服务拉一遍，然后自己退场。
 *
 * <p>为什么用前台服务：广播接收器只有 10 秒左右寿命，解包 rootfs、起两个站点都不够；
 * 前台服务能把进程钉住，跑完再 stopSelf。任务本身由 native 槽 3 执行，跟 App 界面无关。
 */
public class AutoStartService extends Service {

    private static final String TAG = "AgentOS-AutoStart";
    private static final String CHANNEL = "agentos-autostart";
    private static final int NOTIFY_ID = 1002;
    private static final String EXTRA_WHY = "why";

    private static boolean running;

    static void start(Context c, String why) {
        if (running) return;
        Intent i = new Intent(c, AutoStartService.class).putExtra(EXTRA_WHY, why);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            Log.w(TAG, "起不来前台服务: " + t);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        /* 3.4.35：ApkServer 原来只在 MainActivity.onCreate 里起，于是「开机自动把站点拉起来」
           这条路上 8091 有了、8092 没有——站点的 /apk/ 下载要等用户手动点开 App 才通。
           这里补一次，跟着自启服务一起起来；start() 是幂等的。 */
        try {
            ApkServer.start(getApplicationContext());
        } catch (Throwable t) {
            Log.w(TAG, "8092 提前起服务失败: " + t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final String why = intent != null && intent.getStringExtra(EXTRA_WHY) != null
                ? intent.getStringExtra(EXTRA_WHY) : "手动";
        startForeground(NOTIFY_ID, build("正在把自启服务拉起来（" + why + "）", true));
        new Thread(() -> {
            try {
                runOnce(why);
            } catch (Throwable t) {
                Log.w(TAG, "自启收尾异常: " + t);
                log("自启收尾异常: " + t);
            } finally {
                /* 不管中间出什么事，前台通知都得收掉，不然用户顶栏一直挂着「正在拉起」 */
                stopForeground(true);
                stopSelf();
            }
        }, "autostart").start();
        /* 3.4.37：预热单独一条线程，跟自启主流程彻底解耦。
           3.4.36 把它写在 runOnce 末尾，结果实测一次都没跑到——回头查是自启主线程卡在
           aliveCount 的 pgrep 上（ptrace 层排队），预热根本没机会执行。
           现在先睡 15 秒等 nginx 听住端口，再自己去打页面；warmup 内部还会再等 30 秒。 */
        new Thread(() -> {
            try {
                Thread.sleep(15000);
            } catch (InterruptedException ignored) {
            }
            warmup();
            log("预热线程结束");
        }, "warmup").start();
        return START_NOT_STICKY;
    }

    private void runOnce(String why) {
        int n = -1;
        java.util.List<AutoStart.Svc> started = null;
        try {
            started = AutoStart.startPending(this, s -> {
                Log.i(TAG, s);
                log(s);
            });
            n = started == null ? -1 : started.size();
        } catch (Throwable t) {
            Log.w(TAG, "补自启失败: " + t);
            log("补自启失败: " + t);
        }
        /* 开机那一两分钟里 guest 目录偶尔还是只读的（实测 OpenList 第一次跑挂在 mkdir /opt: read-only），
           命令「跑过」但进程立刻退了。所以起来之后复查端口，没听住的隔一会儿再拉一遍，最多两轮
           （只会重试模板装的；手工登记的不重跑，见 AutoStart.aliveCount） */
        for (int round = 0; round < 2 && started != null && !started.isEmpty(); round++) {
            try {
                Thread.sleep(round == 0 ? 12000 : 20000);
            } catch (InterruptedException ignored) {
            }
            int up = AutoStart.aliveCount(started);
            if (up >= started.size()) break;
            log("有 " + (started.size() - up) + " 个没起来（开机时环境还没热），再试一次");
            try {
                java.util.List<AutoStart.Svc> again = AutoStart.startPending(this, s -> {
                    Log.i(TAG, s);
                    log(s);
                });
                if (again != null) {
                    n += again.size();
                    started = again;
                }
            } catch (Throwable t) {
                log("重试失败: " + t);
            }
        }
        /* 预热已挪到 onStartCommand 的独立线程（3.4.37），这里不再调用 */
        log("本轮拉起 " + n + " 个（" + why + "）");
        /* 3.5.5：每日网盘备份到点检查；后台由前台服务保着跑，失败只写日志不打扰 */
        try {
            if (CloudBackup.due(this)) {
                CloudBackup.markAttemptDay(this);
                CloudBackup.Settings s = CloudBackup.load(this);
                CloudBackup.writeLog(this, "每日自动备份开始（" + why + "）");
                CloudBackup.BackupResult br = CloudBackup.backupData(this, s, line -> {
                    Log.i(TAG, line);
                    log(line);
                });
                log("每日网盘备份：" + br.message);
            }
        } catch (Throwable t) {
            Log.w(TAG, "每日网盘备份异常: " + t);
            CloudBackup.writeLog(this, "每日自动备份异常：" + t.getMessage());
        }
        /* 3.5.6：每日 restic 增量备份（独立开关，默认关） */
        try {
            if (CloudBackup.resticDue(this)) {
                CloudBackup.markResticAttemptDay(this);
                CloudBackup.Settings s = CloudBackup.load(this);
                CloudBackup.writeLog(this, "每日自动增量备份开始（" + why + "）");
                CloudBackup.BackupResult br = CloudBackup.resticBackup(this, s, line -> {
                    Log.i(TAG, line);
                    log(line);
                });
                log("每日增量备份：" + br.message);
            }
        } catch (Throwable t) {
            Log.w(TAG, "每日增量备份异常: " + t);
            CloudBackup.writeLog(this, "每日自动增量备份异常：" + t.getMessage());
        }
        if (n > 0) {
            // 停一会儿再退，让用户看得见「已经拉起来了」，而不是通知闪一下就没了
            notify(build("已自动拉起 " + n + " 个服务", false));
            try {
                Thread.sleep(2500);
            } catch (InterruptedException ignored) {
            }
        }
    }

    /**
     * 站点预热：等服务端口听住后，依次请求首页 / 分类页 / 详情页 / 播放页。
     *
     * <p>只针对内置站点的默认端口 8091；端口没听住（没装站点或改了端口）就跳过，
     * 不报错、不影响别的服务。
     */
    private void warmup() {
        final int port = 8091;
        long deadline = System.currentTimeMillis() + 30000;
        boolean up = false;
        while (System.currentTimeMillis() < deadline) {
            try (java.net.Socket s = new java.net.Socket()) {
                s.connect(new java.net.InetSocketAddress("127.0.0.1", port), 1500);
                up = true;
                break;
            } catch (Throwable ignored) {
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ignored) {
                return;
            }
        }
        if (!up) {
            log("预热跳过：端口 " + port + " 还没听住");
            return;
        }
        String[] pages = {
                "/",
                "/index.php/vod/type/id/1.html",
                "/index.php/vod/detail/id/1.html",
                "/index.php/vod/play/id/1/sid/1/nid/1.html",
        };
        long t0 = System.currentTimeMillis();
        int ok = 0;
        for (String p : pages) {
            java.net.HttpURLConnection c = null;
            int code = -1;
            long t1 = System.currentTimeMillis();
            try {
                c = (java.net.HttpURLConnection) new java.net.URL(
                        "http://127.0.0.1:" + port + p).openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(40000);
                c.setRequestProperty("User-Agent", "AgentOS-warmup");
                code = c.getResponseCode();
                java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    byte[] b = new byte[8192];
                    while (in.read(b) > 0) {
                        /* 读完丢掉，只要缓存被填上 */
                    }
                    in.close();
                }
                if (code >= 200 && code < 400) ok++;
            } catch (Throwable ignored) {
            } finally {
                if (c != null) {
                    try {
                        c.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }
            log("预热 " + p + " → " + code + "，" + (System.currentTimeMillis() - t1) + " ms");
        }
        log("站点预热 " + ok + "/" + pages.length + " 页，用时 " + (System.currentTimeMillis() - t0) + " ms");
    }

    /**
     * 把这一轮的结果落一行到 files/boot-log.txt（保留最近 40 行）。
     *
     * <p>为什么不用 logcat：vivo 上 logcat 动不动就被清空或限流，用户报「开机没起来」时
     * 我们连一句证据都没有。写文件还能让用户在「文件」页自己看到。
     */
    private void log(String s) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "boot-log.txt");
            java.util.List<String> lines = new java.util.ArrayList<>();
            if (f.exists()) {
                try (java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"))) {
                    String l;
                    while ((l = r.readLine()) != null) lines.add(l);
                }
            }
            lines.add(new java.text.SimpleDateFormat("MM-dd HH:mm:ss").format(new java.util.Date()) + " " + s);
            while (lines.size() > 40) lines.remove(0);
            try (java.io.OutputStreamWriter w = new java.io.OutputStreamWriter(
                    new java.io.FileOutputStream(f), "UTF-8")) {
                for (String l : lines) w.write(l + "\n");
            }
        } catch (Throwable ignored) {
        }
    }

    private void notify(Notification n) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(NOTIFY_ID, n);
        } catch (Throwable ignored) {
        }
    }

    private Notification build(String text, boolean ongoing) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "自启服务",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.setDescription("开机或装完新版本后，自动把标了自启的服务拉起来");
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
                .setOngoing(ongoing)
                .setShowWhen(false)
                .setContentIntent(pi)
                .build();
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}