package com.agentos.vmprobe;

import android.content.Context;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.ServerSocket;

/**
 * 自启服务：开机、装新包、App 回到前台时，把标了「自启」但没在跑的服务拉起来。
 *
 * <p>为什么要有这一层：服务是 App 起在 rootfs 里的进程，Android 装包会 force-stop 整个包、
 * 把同 uid 的进程一起 kill 掉，重启手机更是全没。以前只有「打开 App 后 2.5 秒补一次」，
 * 用户装个新版回来看到一片「已停止」，以为站点挂了。这里把「补自启」做成一个任何入口都能调的静态方法，
 * 由接收器和界面共用同一套判断，避免两处逻辑各写一遍。
 */
final class AutoStart {

    interface Log {
        void line(String s);
    }

    /** 一条服务登记，字段与 `shared_prefs/services.xml` 的 `list` 一一对应 */
    static final class Svc {
        String name = "";
        String port = "";
        String dir = "/";
        String cmd = "";
        boolean auto;
        boolean watch;
    }

    private AutoStart() {
    }

    static java.util.List<Svc> services(Context c) {
        java.util.List<Svc> out = new java.util.ArrayList<>();
        String raw = c.getSharedPreferences("services", Context.MODE_PRIVATE).getString("list", "");
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            Svc s = new Svc();
            s.name = f[0];
            s.port = f[1];
            s.dir = f.length > 2 && !f[2].isEmpty() ? f[2] : "/";
            s.cmd = f.length > 3 ? f[3] : "";
            s.auto = f.length > 4 && "1".equals(f[4]);
            s.watch = f.length > 5 && "1".equals(f[5]);
            out.add(s);
        }
        return out;
    }

    /** 端口有没有人在听：先严格 bind，失败再用允许复用的 bind 试一次（同 0.63.0 的口径） */
    static boolean busy(int p) {
        return !canBind(p, false) && !canBind(p, true);
    }

    private static boolean canBind(int p, boolean reuse) {
        ServerSocket ss = null;
        try {
            ss = new ServerSocket();
            ss.setReuseAddress(reuse);
            ss.bind(new InetSocketAddress(p));
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (ss != null) {
                try {
                    ss.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** 有几个「自启 + 有启动命令」的服务：没有就不必叫醒服务了 */
    static int autoCount(Context c) {
        int n = 0;
        for (Svc s : services(c)) {
            if (s.auto && !s.cmd.isEmpty()) n++;
        }
        return n;
    }

    /**
     * 把「自启但没在跑」的服务拉起来。
     *
     * @return 真正拉起的条数；rootfs 还没解包返回 -1（调用方该过一会儿再试）
     */
    static int startAll(Context c, Log log) {
        java.util.List<Svc> started = startPending(c, log);
        return started == null ? -1 : started.size();
    }

    /**
     * 同 {@link #startAll}，但把这一轮真正下过手的服务返回回来，方便调用方过一会儿复查。
     *
     * @return null 表示 rootfs 还没解包；空列表表示没有需要拉起的
     */
    static java.util.List<Svc> startPending(Context c, Log log) {
        /* 3.5.108：低电保护中暂停补自启，避免关机/解锁/装新包路径把低电停掉的服务又拉起来 */
        if (PowerGuard.active(c)) {
            if (log != null) log.line("[自启] 低电保护中，暂停补自启（充电或电量恢复后一键恢复）");
            return new java.util.ArrayList<>();
        }
        File files = c.getFilesDir();
        if (!Env.ready(files)) {
            if (log != null) log.line("[自启] rootfs 还没解包，先不拉服务");
            return null;
        }
        java.util.List<Svc> need = new java.util.ArrayList<>();
        android.content.SharedPreferences hold = c.getSharedPreferences("peer_hold", Context.MODE_PRIVATE);
        for (Svc s : services(c)) {
            if (!s.auto || s.cmd.isEmpty()) continue;
            /* 3.5.14：维护暂停（本机手动停止 / 远程停止）中的端口，App 重启后也不自动拉起 */
            if (hold.getBoolean(s.port.trim(), false)) continue;
            int p;
            try {
                p = Integer.parseInt(s.port.trim());
            } catch (Exception bad) {
                continue;
            }
            if (p <= 0 || busy(p)) continue;
            need.add(s);
        }
        if (need.isEmpty()) return need;

        StringBuilder sb = new StringBuilder();
        for (Svc s : need) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(s.cmd);
            if (log != null) log.line("[自启] 拉起 " + s.name + "（端口 " + s.port + "）");
        }
        try {
            /* 走「随手查」的槽 3：开机时没人占，但用户从桌面点进来时可能正在跑任务/终端 */
            MainActivity.nativeExecAnyExternal(files.getAbsolutePath(), sb.toString(), null);
        } catch (Throwable t) {
            if (log != null) log.line("[自启] 拉起失败：" + t);
            return new java.util.ArrayList<>();
        }
        return need;
    }

    /**
     * 复查这一批「到底有几个起来了」：只看端口有没有人在听。
     *
     * <p>只看模板装的（启动命令里带 setsid，本来就是长驻服务）；手工登记的可能是「echo 一行写日志」这种一次性命令，
     * 端口永远空着，一律当它好了，免得开机时被重跑一遍、日志写重。
     *
     * <p>这里必须在 Java 侧判，不能再调 nativeExec 去问 guest：复位那会儿 native 层还在初始化，
     * 第二次 exec 会卡住（实测自启服务卡在复查那步、连「本轮拉起」都写不出来）。
     */
    static int aliveCount(java.util.List<Svc> list) {
        if (list == null) return 0;
        int up = 0;
        for (Svc s : list) {
            if (!s.cmd.contains("setsid")) {
                up++;
                continue;
            }
            int p;
            try {
                p = Integer.parseInt(s.port.trim());
            } catch (Exception bad) {
                up++;
                continue;
            }
            if (p > 0 && busy(p)) up++;
        }
        return up;
    }
}