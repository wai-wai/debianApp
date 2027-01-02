package com.agentos.vmprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.IBinder;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 3.5.146：LanPortal 内网服务台保活守护。
 * 用户启用后以前台服务保持进程存活；开机 / 更新 / App 被回收后自动重建 HTTP 8086 + HTTPS 8446。
 * 缺省关闭（不强制默认开启），用户关闭开关时同步停止服务。
 */
public class LanPortalKeepAliveService extends Service {
    static final String PREF = "lan_portal";
    private static final String CHANNEL = "agentos-lanportal";
    private static final int NOTIFY_ID = 1002;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c) {
        return prefs(c).getBoolean("enabled", LanPortalPolicy.defaultEnabled());
    }

    static void start(Context c) {
        if (c == null || !isEnabled(c) || PowerGuard.active(c)) return;
        try {
            Intent i = new Intent(c, LanPortalKeepAliveService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    static void stop(Context c) {
        if (c == null) return;
        try {
            c.stopService(new Intent(c, LanPortalKeepAliveService.class));
        } catch (Throwable ignored) {
        }
    }

    private String deviceName() {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String md = Build.MODEL == null ? "" : Build.MODEL;
        String ver = "";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            ver = pi.versionName == null ? "" : pi.versionName;
        } catch (Throwable ignored) {
        }
        return (m + " " + md + " · Debian 环境 " + ver).trim();
    }

    private String password() {
        SharedPreferences sp = prefs(this);
        String p = sp.getString("pwd", "");
        if (p == null || p.length() < 8) {
            p = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            sp.edit().putString("pwd", p).apply();
        }
        return p;
    }

    private static boolean portOpen(int p) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", p), 350);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private List<String[]> services() {
        List<String[]> out = new ArrayList<>();
        try {
            String raw = getSharedPreferences("services", Context.MODE_PRIVATE).getString("list", "");
            if (raw == null || raw.isEmpty()) return out;
            SharedPreferences hold = getSharedPreferences("peer_hold", Context.MODE_PRIVATE);
            for (String line : raw.split("\n")) {
                if (line.isEmpty()) continue;
                String[] f = line.split("\t", -1);
                if (f.length < 2) continue;
                int p;
                try {
                    p = Integer.parseInt(f[1].trim());
                } catch (Throwable e) {
                    continue;
                }
                if (p <= 0) continue;
                out.add(new String[]{f[0] == null || f[0].isEmpty() ? ("服务 " + p) : f[0], String.valueOf(p),
                        portOpen(p) ? "1" : "0", hold.getBoolean(String.valueOf(p), false) ? "1" : "0"});
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private List<String[]> links() {
        List<String[]> out = new ArrayList<>();
        String ip = MainActivity.lanIp();
        if (ip == null || ip.isEmpty()) return out;
        if (portOpen(7890)) out.add(new String[]{"共享代理（mihomo）", "http://" + ip + ":7890", "电脑系统代理 / 浏览器代理"});
        if (portOpen(8090)) out.add(new String[]{"统一门户（HTTP）", "http://" + ip + ":8090/", "nginx 统一门户"});
        if (portOpen(8443)) out.add(new String[]{"统一门户（HTTPS）", "https://" + ip + ":8443/", "自签证书"});
        if (portOpen(8448)) out.add(new String[]{"Caddy 统一导航", "https://" + ip + ":8448/", "HTTPS 导航页"});
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (String p : new String[]{"7890", "8090", "8443", "8448"}) seen.add(p);
        for (String[] s : services()) {
            if (s.length >= 3 && "1".equals(s[2]) && !seen.contains(s[1])) {
                seen.add(s[1]);
                out.add(new String[]{s[0], "http://" + ip + ":" + s[1] + "/", "已登记服务（开机恢复）"});
            }
        }
        return out;
    }

    private final class BootstrapHost implements LanPortal.Host {
        @Override public String password() { return LanPortalKeepAliveService.this.password(); }
        @Override public String deviceName() { return LanPortalKeepAliveService.this.deviceName(); }
        @Override public String ip() { return MainActivity.lanIp(); }
        @Override public List<String[]> links() { return LanPortalKeepAliveService.this.links(); }
        @Override public List<String[]> services() { return LanPortalKeepAliveService.this.services(); }
        @Override public void controlService(String port, String action, LanPortal.ServiceAction done) {
            if (done != null) done.done(false, "后台守护模式暂不支持启停，请打开 App 操作");
        }
        @Override public File shareDir() {
            File d = new File(getFilesDir(), "rootfs/root/share");
            if (!d.isDirectory()) d.mkdirs();
            return d;
        }
        @Override public File serviceLog(String port) {
            if (port == null || !port.matches("[0-9]{1,5}")) return null;
            return new File(getFilesDir(), "rootfs/tmp/agentos-svc-" + port + ".log");
        }
        @Override public File certFile() { return new File(getFilesDir(), "rootfs/etc/nginx/agentos-tls/site.crt"); }
        @Override public File keyFile() { return new File(getFilesDir(), "rootfs/etc/nginx/agentos-tls/site.key"); }
        @Override public File caFile() { return new File(getFilesDir(), "rootfs/etc/nginx/agentos-tls/ca.crt"); }
        @Override public String certSummary() { return certFile().isFile() ? "自签证书已就绪" : "证书未就绪"; }
        @Override public List<LanCastBridge.DeviceInfo> castDevices(boolean refresh, boolean probe) {
            return LanCastBridge.discover(LanPortalKeepAliveService.this, refresh, probe);
        }
        @Override public LanCastBridge.ManualResult castAddDevice(String addr) {
            return LanCastBridge.addManualDevice(LanPortalKeepAliveService.this, addr);
        }
        @Override public boolean castRemoveDevice(String udn) {
            return LanCastBridge.removeManualDevice(LanPortalKeepAliveService.this, udn);
        }
        @Override public LanCastBridge.ManualResult castUpdateDevice(String udn, String addr) {
            return LanCastBridge.updateManualDevice(LanPortalKeepAliveService.this, udn, addr);
        }
        @Override public LanCastBridge.RenameResult castRenameDevice(String udn, String alias) {
            return LanCastBridge.renameDevice(LanPortalKeepAliveService.this, udn, alias);
        }
        @Override public LanCastBridge.FavoriteResult castFavoriteDevice(String udn, String favorite) {
            return LanCastBridge.favoriteDevice(LanPortalKeepAliveService.this, udn, favorite);
        }
        @Override public LanCastBridge.StartResult castStart(File file, String rel, String mime, String kind,
                long startMs, String udn, String lanIp, int portalPort, int playlistIndex, String subtitle,
                File nextFile, String nextRel, String nextMime, String nextKind,
                List<File> playlistFiles, List<String> playlistRels, List<String> playlistMimes, String mode) {
            return LanCastBridge.startCast(LanPortalKeepAliveService.this, file, rel, mime, kind,
                    startMs, udn, lanIp, portalPort, playlistIndex, subtitle,
                    nextFile, nextRel, nextMime, nextKind, playlistFiles, playlistRels, playlistMimes, mode);
        }
        @Override public String castStatusJson() { return LanCastBridge.statusJson(LanPortalKeepAliveService.this); }
        @Override public String castDiagnostic() { return CastDiagnostics.generate(LanPortalKeepAliveService.this); }
        @Override public boolean castStop() { return LanCastBridge.stopCast(LanPortalKeepAliveService.this); }
        @Override public LanCastBridge.SleepResult castSleep(String action, String minutes) {
            return LanCastBridge.sleepAction(LanPortalKeepAliveService.this, action, minutes);
        }
        @Override public LanCastBridge.SleepResult castSleep(String action, String minutes, String mode) {
            return LanCastBridge.sleepAction(LanPortalKeepAliveService.this, action, minutes, mode);
        }
        @Override public LanCastBridge.ReceiverPrefsResult castReceiverPrefs(String action, String field, String value) {
            return LanCastBridge.receiverPrefs(LanPortalKeepAliveService.this, action, field, value);
        }
        @Override public LanCastBridge.ControlResult castControl(String action, boolean hasPos, long posMs,
                int volumeSet, int volumeDelta, int muteTarget) {
            return LanCastBridge.control(LanPortalKeepAliveService.this, action, hasPos, posMs, volumeSet, volumeDelta, muteTarget);
        }
        @Override public String castHistoryJson(int limit) {
            return CastHistoryStore.json(LanPortalKeepAliveService.this, limit,
                    new File(getFilesDir(), "rootfs/root/share"));
        }
        @Override public boolean castHistoryDelete(String id) { return CastHistoryStore.delete(LanPortalKeepAliveService.this, id); }
        @Override public LanCastBridge.QueueEditResult castQueueEdit(String action, int index, int revision, String mode) {
            return LanCastBridge.editQueue(LanPortalKeepAliveService.this, action, index, revision, mode);
        }
        @Override public boolean castHistoryClear() { return CastHistoryStore.clear(LanPortalKeepAliveService.this); }
        @Override public String maccmsGuardStatus() {
            return MaccmsSiteGuard.statusJson(MaccmsSiteGuard.inspectAuto(LanPortalKeepAliveService.this));
        }
        @Override public String maccmsGuardAction(String action) {
            return MaccmsSiteGuard.actionJson(LanPortalKeepAliveService.this, action);
        }
        @Override public String maccmsGuardExport() {
            return MaccmsSiteGuard.exportReport(LanPortalKeepAliveService.this, MaccmsSiteGuard.inspectAuto(LanPortalKeepAliveService.this));
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        channel();
    }

    private void channel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "内网服务台守护",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            ch.setDescription("保持电脑访问中心（HTTP 8086 / HTTPS 8446）在后台运行");
            nm.createNotificationChannel(ch);
        }
    }

    private void notifyStatus(String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification n = b.setContentTitle("Debian 环境 · 内网服务台")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setOngoing(true).setShowWhen(false).setContentIntent(pi).build();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForeground(NOTIFY_ID, n);
        else {
            startForeground(NOTIFY_ID, n);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(NOTIFY_ID, n);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!isEnabled(this) || PowerGuard.active(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        int prefer = prefs(this).getInt("port", 8086);
        notifyStatus("正在恢复内网服务台…");
        int port = LanPortal.port();
        if (port <= 0) {
            port = LanPortal.start(this, new BootstrapHost(), prefer);
            if (port > 0) prefs(this).edit().putInt("port", port).apply();
        }
        if (port <= 0) {
            notifyStatus("启动失败：" + (LanPortal.lastError() == null || LanPortal.lastError().isEmpty() ? "端口不可用" : LanPortal.lastError()));
            stopSelf();
            return START_NOT_STICKY;
        }
        notifyStatus(LanPortalPolicy.keepAliveText(port, LanPortal.httpsPort()));
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
