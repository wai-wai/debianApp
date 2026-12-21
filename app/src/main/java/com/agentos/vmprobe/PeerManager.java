package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.content.pm.PackageInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 3.5.2：多机协同（局域网互相绑定 + 一管多分发部署）。
 *
 * <p>每台手机在局域网里跑一个很小的管理接口（TCP 8098）和一个 UDP 发现应答（8099）。
 * 绑定流程：主控端广播发现同网段设备 → 主控端生成 6 位确认码并向对方 /api/pair/request
 * 发起请求 → 对方屏幕弹窗显示同一个确认码，用户点「同意」后双方各自保存同一枚随机
 * 256 位令牌（只保存在这两台设备上）。之后双方用 Authorization: Bearer 令牌互调接口，
 * 所以绑定是双向的：任何一台都能当主控端，也都能被管理。
 *
 * <p>分发部署：主控端向已绑定设备 POST /api/deploy（带 jobId + 模板 key 列表）。设备收到
 * 后先对比本机已装模板目录/端口，已装的直接标 skipped——这就是「避免重复」的第一道；
 * jobId 幂等落盘，重复投递同一个任务不会重复安装（第二道）。真正安装复用现有的模板安装
 * 流程，结果通过 /api/deploy/status 轮询回来。
 */
final class PeerManager {

    static final int HTTP_PORT = 8098;
    static final int UDP_PORT = 8099;
    private static final String PREF = "peers";
    private static final String JOB_PREF = "peerjobs";
    private static final String DISCOVER = "AGENTOS-DISCOVER|1|";
    private static final String HERE = "AGENTOS-HERE|1|";

    private PeerManager() {
    }

    // ---------------- 对外数据结构与回调 ----------------

    interface Host {
        /** 本机已经装过的模板 key（用于避免重复部署） */
        List<String> installedKeys();

        /** 在当前设备上安装某个模板；完成后回调 done（主线程/任意线程都行） */
        void installTemplate(String key, InstallDone done);

        /** 收到局域网绑定请求（后台线程回调，UI 侧自己 post 到主线程弹确认框） */
        void onPairRequest(PairRequest req);

        /** 绑定请求已结束（同意/拒绝/超时都会回调），UI 侧用来关掉悬挂的确认框 */
        void onPairRequestClosed(PairRequest req);

        /** 3.5.8：本机登记的服务及运行状态（/api/status 上报给已绑定设备） */
        List<SvcInfo> serviceList();

        /** 3.5.8：执行远程服务动作（start/stop/restart），只允许已登记端口；完成后回调 done */
        void controlService(String port, String action, InstallDone done);

        /** 3.5.9：读取已登记服务的日志尾部；done.ok 真时 done.msg 为日志文本 */
        void serviceLog(String port, InstallDone done);
    }

    interface SvcActionListener {
        void done(boolean ok, String msg);
    }

    interface SvcLogListener {
        void done(boolean ok, String log, String msg);
    }

    /** 3.5.8：一条登记服务的运行态快照（端口用字符串，和 services 表保持一致） */
    static final class SvcInfo {
        final String name;
        final String port;
        final boolean running;
        /* 3.5.14：对端本机手动停止 / 维护暂停（peer_hold），自动守护与跨设备启动全部不应拉起 */
        final boolean held;

        SvcInfo(String name, String port, boolean running, boolean held) {
            this.name = name == null ? "服务" : name;
            this.port = port == null ? "" : port;
            this.running = running;
            this.held = held;
        }
    }

    interface InstallDone {
        void done(boolean ok, String msg);
    }

    interface PairCallback {
        void done(Peer peer, String err);
    }

    interface DeployListener {
        /**
         * @param job   服务端返回的任务快照（jobId/state/items），出错时为 null
         * @param error 错误文案，正常时为 null
         */
        void onUpdate(String jobId, JSONObject job, String error);
    }

    static final class Peer {
        volatile String id;
        volatile String name;
        volatile String ip;
        volatile int port = HTTP_PORT;
        volatile String token;
        volatile long lastSeen;
        volatile boolean online;
        volatile String version = "";
        volatile int versionCode;
        volatile List<String> installed = new ArrayList<>();
        /* 3.5.4：对端上报的性能信息；旧版本没有 perf 字段时 hasPerf=false */
        volatile boolean hasPerf;
        volatile String model = "";
        volatile int cpuCores;
        volatile long cpuMaxKHz;
        volatile long memTotal, memAvail, diskTotal, diskAvail;
        /* 3.5.8：对端登记的服务与运行态；旧版本没有 services 字段时为空列表 */
        volatile List<SvcInfo> services = new ArrayList<>();

        Peer() {
        }

        Peer(String id, String name, String ip, int port, String token) {
            this.id = id;
            this.name = name;
            this.ip = ip;
            this.port = port;
            this.token = token;
        }

        String urlBase() {
            return "http://" + ip + ":" + port;
        }
    }

    static final class Discovered {
        String id;
        String name;
        String ip;
        int port = HTTP_PORT;
        String version = "";
        int versionCode;
        boolean bound;
    }

    static final class PairRequest {
        String fromId;
        String fromName;
        String remoteIp;
        String code;
        PendingPair pending;
    }

    static final class DeployItem {
        volatile String key;
        volatile String name;
        volatile String state; // pending / skipped / running / ok / failed
        volatile String msg;
    }

    static final class DeployJob {
        volatile String jobId;
        volatile String sourceId;
        volatile String sourceName;
        volatile String state; // queued / running / done / failed
        volatile long createdAt;
        volatile List<DeployItem> items = new ArrayList<>();
    }

    private static final class PendingPair {
        final CountDownLatch latch = new CountDownLatch(1);
        volatile boolean resolved;
        volatile boolean allow;
        volatile String token;
    }

    // ---------------- 全局状态 ----------------

    private static final Object LOCK = new Object();
    private static final Object SCAN_LOCK = new Object();
    private static Context app;
    private static volatile Host host;
    private static volatile boolean started;
    private static final SecureRandom RND = new SecureRandom();

    private static String localId = "";
    private static String localName = "";
    private static final List<Peer> peers = new ArrayList<>();
    private static final Map<String, PendingPair> pending = new ConcurrentHashMap<>();
    private static final Map<String, DeployJob> jobs = new ConcurrentHashMap<>();
    private static final ExecutorService POOL = Executors.newCachedThreadPool();
    private static final ExecutorService DEPLOY_EXEC = Executors.newSingleThreadExecutor();

    // ---------------- 生命周期 ----------------

    static void start(Context ctx, Host h) {
        synchronized (LOCK) {
            app = ctx.getApplicationContext();
            host = h;
            if (started) return;
            started = true;
            loadPrefsLocked();
            startHttp();
            startUdpResponder();
        }
    }

    private static void loadPrefsLocked() {
        try {
            SharedPreferences p = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            localId = p.getString("id", "");
            if (localId == null || localId.isEmpty()) {
                localId = randomHex(8);
                p.edit().putString("id", localId).apply();
            }
            localName = p.getString("name", "");
            if (localName == null || localName.isEmpty()) {
                String model = Build.MODEL == null ? "Android" : Build.MODEL;
                localName = model + " " + localId.substring(0, Math.min(4, localId.length()));
                p.edit().putString("name", localName).apply();
            }
            peers.clear();
            String js = p.getString("peers", "");
            if (js != null && !js.isEmpty()) {
                JSONArray arr = new JSONArray(js);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Peer x = new Peer(o.optString("id"), o.optString("name"),
                            o.optString("ip"), o.optInt("port", HTTP_PORT), o.optString("token"));
                    if (x.id == null || x.id.isEmpty() || x.token == null || x.token.isEmpty()) continue;
                    x.lastSeen = o.optLong("lastSeen", 0L);
                    peers.add(x);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            SharedPreferences p = app.getSharedPreferences(JOB_PREF, Context.MODE_PRIVATE);
            String js = p.getString("jobs", "");
            jobs.clear();
            if (js != null && !js.isEmpty()) {
                JSONArray arr = new JSONArray(js);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    DeployJob j = jobFromJson(o);
                    if (j == null) continue;
                    if ("queued".equals(j.state) || "running".equals(j.state)) {
                        j.state = "failed";
                        for (DeployItem it : j.items) {
                            if ("pending".equals(it.state) || "running".equals(it.state)) {
                                it.state = "failed";
                                it.msg = "设备重启中断";
                            }
                        }
                    }
                    jobs.put(j.jobId, j);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static String localId() {
        synchronized (LOCK) {
            return localId;
        }
    }

    static String localName() {
        synchronized (LOCK) {
            return localName;
        }
    }

    static void setLocalName(String name) {
        if (name == null) return;
        String n = name.trim();
        if (n.isEmpty()) return;
        if (n.length() > 32) n = n.substring(0, 32);
        synchronized (LOCK) {
            localName = n;
            if (app != null) {
                app.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                        .putString("name", n).apply();
            }
        }
    }

    private static String versionName() {
        try {
            return String.valueOf(app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName);
        } catch (Throwable e) {
            return "";
        }
    }

    private static int versionCode() {
        try {
            PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            return pi.versionCode;
        } catch (Throwable e) {
            return 0;
        }
    }

    // ---------------- 绑定列表 ----------------

    static List<Peer> peersSnapshot() {
        synchronized (LOCK) {
            return new ArrayList<>(peers);
        }
    }

    private static Peer findPeerByIdLocked(String id) {
        for (Peer p : peers) if (p.id != null && p.id.equals(id)) return p;
        return null;
    }

    private static Peer findPeerByTokenLocked(String token) {
        if (token == null || token.isEmpty()) return null;
        for (Peer p : peers) if (tokenEq(p.token, token)) return p;
        return null;
    }

    private static void savePeersLocked() {
        try {
            if (app == null) return;
            JSONArray arr = new JSONArray();
            for (Peer p : peers) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("ip", p.ip);
                o.put("port", p.port);
                o.put("token", p.token);
                o.put("lastSeen", p.lastSeen);
                arr.put(o);
            }
            app.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString("peers", arr.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    static void unpair(Peer p) {
        if (p == null) return;
        final String token = p.token;
        final String base = p.urlBase();
        synchronized (LOCK) {
            peers.remove(p);
            savePeersLocked();
        }
        POOL.execute(() -> {
            try {
                httpJson("POST", base + "/api/unpair", token, new JSONObject(), 4000);
            } catch (Throwable ignored) {
            }
        });
    }

    // ---------------- 局域网发现 ----------------

    private static JSONObject publicInfo() {
        JSONObject o = new JSONObject();
        try {
            o.put("app", "agentos");
            o.put("id", localId());
            o.put("name", localName());
            o.put("port", HTTP_PORT);
            o.put("version", versionName());
            o.put("versionCode", versionCode());
        } catch (Throwable ignored) {
        }
        return o;
    }

    // ---------------- 3.5.4 设备性能采集（仅 /api/status 需要令牌时返回） ----------------

    private static long readCpuMaxKHz() {
        long best = 0;
        for (String fn : new String[]{"cpuinfo_max_freq", "scaling_max_freq"}) {
            for (int i = 0; i < 16; i++) {
                try {
                    java.io.File f = new java.io.File("/sys/devices/system/cpu/cpu" + i
                            + "/cpufreq/" + fn);
                    if (!f.isFile() || !f.canRead()) continue;
                    java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(f));
                    try {
                        String line = br.readLine();
                        if (line != null && !line.trim().isEmpty()) {
                            long v = Long.parseLong(line.trim());
                            if (v > best) best = v;
                        }
                    } finally {
                        try { br.close(); } catch (Throwable ignored) {
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            if (best > 0) break;
        }
        return best;
    }

    /**
     * 本机性能快照：CPU 核心/主频、内存总量/可用、存储总量/可用。
     * 全部只读，读不到的项记 0（界面会写「未知」），不抛异常。
     */
    static JSONObject localPerf() {
        JSONObject o = new JSONObject();
        try {
            String mk = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
            String md = Build.MODEL == null ? "" : Build.MODEL;
            o.put("model", (mk + " " + md).trim());
            o.put("cores", Runtime.getRuntime().availableProcessors());
            o.put("cpuMaxKHz", readCpuMaxKHz());
            long mt = 0, ma = 0;
            try {
                android.app.ActivityManager am = app == null ? null
                        : (android.app.ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) {
                    android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    mt = mi.totalMem;
                    ma = mi.availMem;
                }
            } catch (Throwable ignored) {
            }
            o.put("memTotal", mt);
            o.put("memAvail", ma);
            long dt = 0, da = 0;
            try {
                if (app != null) {
                    android.os.StatFs st = new android.os.StatFs(app.getFilesDir().getAbsolutePath());
                    dt = st.getTotalBytes();
                    da = st.getAvailableBytes();
                }
            } catch (Throwable ignored) {
            }
            o.put("diskTotal", dt);
            o.put("diskAvail", da);
        } catch (Throwable ignored) {
        }
        return o;
    }

    private static void startUdpResponder() {
        Thread t = new Thread(() -> {
            DatagramSocket sock = null;
            while (true) {
                try {
                    if (sock == null) {
                        sock = new DatagramSocket(null);
                        sock.setReuseAddress(true);
                        sock.bind(new InetSocketAddress(UDP_PORT));
                        sock.setSoTimeout(2500);
                    }
                    byte[] buf = new byte[1024];
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    try {
                        sock.receive(p);
                    } catch (SocketTimeoutException te) {
                        continue;
                    }
                    String s = new String(p.getData(), p.getOffset(), p.getLength(), "UTF-8");
                    if (!s.startsWith(DISCOVER)) continue;
                    String fromId = s.substring(DISCOVER.length()).trim();
                    if (fromId.equals(localId())) continue;
                    byte[] out = (HERE + publicInfo().toString()).getBytes("UTF-8");
                    DatagramPacket resp = new DatagramPacket(out, out.length, p.getAddress(), p.getPort());
                    sock.send(resp);
                } catch (Throwable e) {
                    try {
                        if (sock != null) sock.close();
                    } catch (Throwable ignored) {
                    }
                    sock = null;
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException ignored) {
                    }
                }
            }
        }, "peer-udp");
        t.setDaemon(true);
        t.start();
    }

    /**
     * 广播发现同一局域网里的其他设备。阻塞约 timeoutMs，返回按设备 ID 去重后的列表。
     */
    static List<Discovered> scan(int timeoutMs) {
        synchronized (SCAN_LOCK) {
            final LinkedHashSet<String> targets = new LinkedHashSet<>();
            targets.add("255.255.255.255");
            try {
                Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
                while (ifs != null && ifs.hasMoreElements()) {
                    NetworkInterface ni = ifs.nextElement();
                    try {
                        if (!ni.isUp() || ni.isLoopback()) continue;
                        for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                            InetAddress b = ia.getBroadcast();
                            if (b != null) targets.add(b.getHostAddress());
                        }
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
            Map<String, Discovered> found = new ConcurrentHashMap<>();
            DatagramSocket sock = null;
            try {
                sock = new DatagramSocket();
                sock.setBroadcast(true);
                byte[] msg = (DISCOVER + localId()).getBytes("UTF-8");
                for (String t : targets) {
                    try {
                        sock.send(new DatagramPacket(msg, msg.length, InetAddress.getByName(t), UDP_PORT));
                    } catch (Throwable ignored) {
                    }
                }
                sock.setSoTimeout(220);
                long deadline = System.currentTimeMillis() + Math.max(600, timeoutMs);
                byte[] buf = new byte[2048];
                while (System.currentTimeMillis() < deadline) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    try {
                        sock.receive(p);
                    } catch (SocketTimeoutException te) {
                        continue;
                    }
                    String s = new String(p.getData(), p.getOffset(), p.getLength(), "UTF-8");
                    if (!s.startsWith(HERE)) continue;
                    JSONObject o = new JSONObject(s.substring(HERE.length()));
                    String id = o.optString("id", "");
                    if (id.isEmpty() || id.equals(localId())) continue;
                    Discovered d = new Discovered();
                    d.id = id;
                    d.name = o.optString("name", id);
                    d.ip = p.getAddress().getHostAddress();
                    d.port = o.optInt("port", HTTP_PORT);
                    d.version = o.optString("version", "");
                    d.versionCode = o.optInt("versionCode", 0);
                    found.put(id, d);
                }
            } catch (Throwable ignored) {
            } finally {
                try {
                    if (sock != null) sock.close();
                } catch (Throwable ignored) {
                }
            }
            List<Discovered> out = new ArrayList<>(found.values());
            synchronized (LOCK) {
                for (Discovered d : out) d.bound = findPeerByIdLocked(d.id) != null;
            }
            Collections.sort(out, (a, b) -> String.valueOf(a.name).compareToIgnoreCase(String.valueOf(b.name)));
            return out;
        }
    }

    // ---------------- 绑定握手 ----------------

    private static String pairErrText(String code) {
        switch (code) {
            case "rejected": return "对方拒绝了绑定";
            case "timeout": return "对方超时未确认";
            case "busy": return "对方正在处理其他绑定请求，稍后再试";
            case "bad_request": return "请求参数不对";
            case "unauthorized": return "令牌无效，请重新绑定";
            case "service_not_found": return "对方没有登记这个端口";
            case "unavailable": return "对方暂时不可用";
            default: return code == null || code.isEmpty() ? "未知错误" : code;
        }
    }

    /**
     * 主控端发起绑定：生成 6 位确认码并异步请求对方，返回确认码供主控端显示。
     * 结果在 cb 里返回（后台线程；UI 侧自己 post）。
     */
    static String pairWith(final String ipOrHostPort, final PairCallback cb) {
        final String code = String.format(Locale.ROOT, "%06d", RND.nextInt(1000000));
        final String fromId = localId();
        final String fromName = localName();
        String h = ipOrHostPort == null ? "" : ipOrHostPort.trim();
        int targetPort = HTTP_PORT;
        int c = h.lastIndexOf(':');
        if (c > 0 && h.indexOf(':') == c) {
            try {
                targetPort = Integer.parseInt(h.substring(c + 1).trim());
                h = h.substring(0, c).trim();
            } catch (Throwable ignored) {
            }
        }
        final String host = h;
        final int portFinal = targetPort;
        POOL.execute(() -> {
            try {
                JSONObject req = new JSONObject();
                req.put("fromId", fromId);
                req.put("fromName", fromName);
                req.put("code", code);
                JSONObject r = httpJson("POST", "http://" + host + ":" + portFinal + "/api/pair/request",
                        null, req, 95000);
                if (r.optBoolean("ok", false)) {
                    Peer p = new Peer(r.optString("id"), r.optString("name"), host,
                            portFinal, r.optString("token"));
                    p.lastSeen = System.currentTimeMillis();
                    p.online = true;
                    p.version = r.optString("version", "");
                    p.versionCode = r.optInt("versionCode", 0);
                    synchronized (LOCK) {
                        Peer old = findPeerByIdLocked(p.id);
                        if (old != null) peers.remove(old);
                        peers.add(p);
                        savePeersLocked();
                    }
                    cb.done(p, null);
                } else {
                    cb.done(null, pairErrText(r.optString("error", "failed")));
                }
            } catch (Throwable e) {
                cb.done(null, "连不上对方（" + ipOrHostPort + "）：" + shortErr(e));
            }
        });
        return code;
    }

    /** 对方设备的确认弹窗点了「同意 / 拒绝」后由 UI 调用，唤醒挂起的绑定请求 */
    static void resolvePairRequest(PairRequest req, boolean allow) {
        if (req == null || req.pending == null) return;
        PendingPair pp = req.pending;
        synchronized (LOCK) {
            if (pp.resolved) return;
            /* 请求已经超时/被清理：晚到的「同意」不能再偷偷写一条对方没拿到令牌的绑定记录 */
            if (req.fromId == null || !pending.containsKey(req.fromId)) return;
            pp.allow = allow;
            if (allow) {
                String tok = randomHex(32);
                Peer ex = findPeerByIdLocked(req.fromId);
                if (ex != null) {
                    ex.name = req.fromName;
                    ex.ip = req.remoteIp;
                    ex.port = HTTP_PORT;
                    ex.token = tok;
                    ex.lastSeen = System.currentTimeMillis();
                    ex.online = true;
                } else {
                    Peer p = new Peer(req.fromId, req.fromName, req.remoteIp, HTTP_PORT, tok);
                    p.lastSeen = System.currentTimeMillis();
                    p.online = true;
                    peers.add(p);
                }
                savePeersLocked();
                pp.token = tok;
            }
            pp.resolved = true;
            pp.latch.countDown();
        }
    }

    // ---------------- 状态刷新与分发部署（主控端） ----------------

    static boolean refreshPeerSync(Peer p) {
        if (p == null) return false;
        try {
            JSONObject r = httpJson("GET", p.urlBase() + "/api/status", p.token, null, 4500);
            if (!r.optBoolean("ok", false)) {
                p.online = false;
                if ("unauthorized".equals(r.optString("error"))) {
                    p.version = "令牌失效（请重新绑定）";
                }
                return false;
            }
            p.online = true;
            p.lastSeen = System.currentTimeMillis();
            p.name = r.optString("name", p.name);
            p.version = r.optString("version", p.version);
            p.versionCode = r.optInt("versionCode", p.versionCode);
            List<String> ks = new ArrayList<>();
            JSONArray arr = r.optJSONArray("installedKeys");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                String k = arr.optString(i, "");
                if (!k.isEmpty()) ks.add(k);
            }
            p.installed = ks;
            /* 3.5.8：解析对端登记的服务与运行态；旧版本无 services 字段时为空列表 */
            List<SvcInfo> svcs = new ArrayList<>();
            JSONArray sarr = r.optJSONArray("services");
            if (sarr != null) {
                for (int i = 0; i < sarr.length(); i++) {
                    JSONObject o = sarr.optJSONObject(i);
                    if (o == null) continue;
                    String sp = o.optString("port", "");
                    if (sp.isEmpty() || sp.length() > 5) continue;
                    boolean digits = true;
                    for (int j = 0; j < sp.length(); j++) if (!Character.isDigit(sp.charAt(j))) digits = false;
                    if (!digits) continue;
                    svcs.add(new SvcInfo(o.optString("name", "服务"), sp, o.optBoolean("running", false), o.optBoolean("held", false)));
                }
            }
            p.services = svcs;
            /* 3.5.4：解析对端性能；没有 perf 对象说明对方是旧版本，hasPerf 置 false */
            JSONObject pf = r.optJSONObject("perf");
            if (pf != null) {
                p.hasPerf = true;
                p.model = pf.optString("model", "");
                p.cpuCores = pf.optInt("cores", 0);
                p.cpuMaxKHz = pf.optLong("cpuMaxKHz", 0);
                p.memTotal = pf.optLong("memTotal", 0);
                p.memAvail = pf.optLong("memAvail", 0);
                p.diskTotal = pf.optLong("diskTotal", 0);
                p.diskAvail = pf.optLong("diskAvail", 0);
            } else {
                p.hasPerf = false;
            }
            return true;
        } catch (Throwable e) {
            p.online = false;
            return false;
        }
    }

    /** 3.5.8：主控端远程控制对端服务；执行后刷新一次对端状态（含最新服务运行态） */
    static void serviceAction(final Peer p, final String port, final String action, final SvcActionListener l) {
        if (p == null || port == null || action == null) return;
        final String base = p.urlBase();
        final String token = p.token;
        POOL.execute(() -> {
            boolean ok = false;
            String msg = "";
            try {
                JSONObject req = new JSONObject();
                req.put("port", port);
                req.put("action", action);
                JSONObject r = httpJson("POST", base + "/api/svc", token, req, 25000);
                ok = r.optBoolean("ok", false);
                msg = r.optString("message", "");
                if (msg.isEmpty()) {
                    String err = r.optString("error", "");
                    msg = "timeout".equals(err) ? "对方处理超时，请稍后刷新状态"
                            : pairErrText(err);
                }
            } catch (Throwable e) {
                boolean to = e instanceof java.net.SocketTimeoutException
                        || (e.getMessage() != null && e.getMessage().toLowerCase(Locale.ROOT).contains("timeout"));
                msg = to ? "对方超过 25 秒没有响应（可能息屏被系统冻结，点亮对方屏幕并保持 App 打开后重试）"
                        : "控制失败：" + shortErr(e);
            }
            try {
                refreshPeerSync(p);
            } catch (Throwable ignored) {
            }
            if (l != null) l.done(ok, msg);
        });
    }

    /** 3.5.9：主控端读取对端某个已登记服务的日志尾部（只读，不发动作） */
    static void serviceLog(final Peer p, final String port, final SvcLogListener l) {
        if (p == null || port == null) return;
        final String base = p.urlBase();
        final String token = p.token;
        POOL.execute(() -> {
            boolean ok = false;
            String log = "";
            String msg = "";
            try {
                JSONObject req = new JSONObject();
                req.put("port", port);
                JSONObject r = httpJson("POST", base + "/api/svc_log", token, req, 15000);
                ok = r.optBoolean("ok", false);
                log = r.optString("log", "");
                msg = r.optString("message", "");
                if (!ok && msg.isEmpty()) {
                    String err = r.optString("error", "");
                    msg = "timeout".equals(err) ? "对方读取日志超时，请稍后重试" : pairErrText(err);
                }
            } catch (Throwable e) {
                boolean to = e instanceof java.net.SocketTimeoutException
                        || (e.getMessage() != null && e.getMessage().toLowerCase(Locale.ROOT).contains("timeout"));
                msg = to ? "对方超过 15 秒没有返回日志（可能息屏被系统冻结，点亮对方屏幕并保持 App 打开后重试）"
                        : "读取日志失败：" + shortErr(e);
            }
            if (l != null) l.done(ok, log, msg);
        });
    }

    static void deployTo(final Peer p, final List<String> keys, final DeployListener l) {
        if (p == null || keys == null || keys.isEmpty()) return;
        final String jobId = "j" + System.currentTimeMillis() + randomHex(4);
        final String token = p.token;
        final String base = p.urlBase();
        POOL.execute(() -> {
            String last = "";
            try {
                JSONObject req = new JSONObject();
                req.put("jobId", jobId);
                JSONArray arr = new JSONArray();
                for (String k : keys) arr.put(k);
                req.put("items", arr);
                JSONObject send = httpJson("POST", base + "/api/deploy", token, req, 8000);
                if (!send.optBoolean("ok", false)) {
                    l.onUpdate(jobId, null, pairErrText(send.optString("error", "发送失败")));
                    return;
                }
                long deadline = System.currentTimeMillis() + 45L * 60 * 1000;
                while (true) {
                    JSONObject r = httpJson("GET", base + "/api/deploy/status?jobId="
                            + URLEncoder.encode(jobId, "UTF-8"), token, null, 6000);
                    if (!r.optBoolean("ok", false)) {
                        l.onUpdate(jobId, null, pairErrText(r.optString("error", "查询失败")));
                        return;
                    }
                    JSONObject job = r.optJSONObject("job");
                    if (job == null) {
                        l.onUpdate(jobId, null, "对方没有返回任务状态");
                        return;
                    }
                    String js = job.toString();
                    if (!js.equals(last)) {
                        last = js;
                        l.onUpdate(jobId, job, null);
                    }
                    String st = job.optString("state", "");
                    if ("done".equals(st) || "failed".equals(st)) return;
                    if (System.currentTimeMillis() > deadline) {
                        l.onUpdate(jobId, null, "等待对方执行超时（45 分钟）");
                        return;
                    }
                    Thread.sleep(1200);
                }
            } catch (Throwable e) {
                l.onUpdate(jobId, null, "分发失败：" + shortErr(e));
            }
        });
    }

    // ---------------- 服务端：HTTP ----------------

    private static void startHttp() {
        Thread t = new Thread(() -> {
            ServerSocket ss = null;
            while (true) {
                try {
                    if (ss == null) {
                        ss = new ServerSocket();
                        ss.setReuseAddress(true);
                        ss.bind(new InetSocketAddress(HTTP_PORT), 16);
                    }
                    final Socket s = ss.accept();
                    POOL.execute(() -> handleHttp(s));
                } catch (Throwable e) {
                    try {
                        if (ss != null) ss.close();
                    } catch (Throwable ignored) {
                    }
                    ss = null;
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException ignored) {
                    }
                }
            }
        }, "peer-http-server");
        t.setDaemon(true);
        t.start();
    }

    private static void handleHttp(Socket s) {
        try {
            s.setSoTimeout(20000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            String head = readHead(in);
            if (head == null || head.isEmpty()) return;
            String[] lines = head.split("\r?\n");
            if (lines.length == 0) return;
            String[] req = lines[0].split(" ");
            if (req.length < 2) return;
            String method = req[0].toUpperCase(Locale.ROOT);
            String target = req[1];
            Map<String, String> headers = new java.util.HashMap<>();
            for (int i = 1; i < lines.length; i++) {
                int c = lines[i].indexOf(':');
                if (c <= 0) continue;
                headers.put(lines[i].substring(0, c).trim().toLowerCase(Locale.ROOT),
                        lines[i].substring(c + 1).trim());
            }
            int cl = 0;
            try {
                cl = Integer.parseInt(headers.getOrDefault("content-length", "0"));
            } catch (Throwable ignored) {
            }
            if (cl < 0 || cl > 262144) {
                sendJson(out, 413, err("too_large"));
                return;
            }
            byte[] body = new byte[cl];
            int got = 0;
            while (got < cl) {
                int n = in.read(body, got, cl - got);
                if (n < 0) break;
                got += n;
            }
            String path = target;
            String query = "";
            int qi = target.indexOf('?');
            if (qi >= 0) {
                path = target.substring(0, qi);
                query = target.substring(qi + 1);
            }
            String bodyStr = new String(body, 0, got, "UTF-8");
            String auth = headers.get("authorization");

            if ("/api/ping".equals(path) && "GET".equals(method)) {
                JSONObject r = publicInfo();
                r.put("ok", true);
                sendJson(out, 200, r);
                return;
            }

            if ("/api/pair/request".equals(path) && "POST".equals(method)) {
                handlePairRequest(out, s, bodyStr);
                return;
            }

            // 以下全部需要配对令牌
            Peer caller;
            String tok = auth == null ? "" : auth.trim();
            if (tok.regionMatches(true, 0, "Bearer ", 0, 7)) tok = tok.substring(7).trim();
            synchronized (LOCK) {
                caller = findPeerByTokenLocked(tok);
            }
            if (caller == null) {
                sendJson(out, 401, err("unauthorized"));
                return;
            }

            if ("/api/status".equals(path) && "GET".equals(method)) {
                JSONObject r = publicInfo();
                r.put("ok", true);
                JSONArray arr = new JSONArray();
                Host h = host;
                if (h != null) {
                    try {
                        List<String> ks = h.installedKeys();
                        if (ks != null) for (String k : ks) arr.put(k);
                    } catch (Throwable ignored) {
                    }
                }
                r.put("installedKeys", arr);
                /* 3.5.8：上报本机登记的服务及实时运行态（已绑定设备可看可远程启停） */
                JSONArray sva = new JSONArray();
                Host hs = host;
                if (hs != null) {
                    try {
                        List<SvcInfo> sl = hs.serviceList();
                        if (sl != null) for (SvcInfo si : sl) {
                            JSONObject o = new JSONObject();
                            o.put("name", si.name);
                            o.put("port", si.port);
                            o.put("running", si.running);
                            if (si.held) o.put("held", true);
                            sva.put(o);
                        }
                    } catch (Throwable ignored) {
                    }
                }
                r.put("services", sva);
                try {
                    r.put("perf", localPerf());
                } catch (Throwable ignored) {
                }
                sendJson(out, 200, r);
                return;
            }

            if ("/api/svc".equals(path) && "POST".equals(method)) {
                JSONObject svcReq;
                try {
                    svcReq = new JSONObject(bodyStr);
                } catch (Throwable e) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                final String sPort = svcReq.optString("port", "");
                final String sAction = svcReq.optString("action", "");
                boolean portOk = !sPort.isEmpty() && sPort.length() <= 5;
                if (portOk) for (int i = 0; i < sPort.length(); i++) if (!Character.isDigit(sPort.charAt(i))) portOk = false;
                if (!portOk || !("start".equals(sAction) || "stop".equals(sAction) || "restart".equals(sAction))) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                Host sh = host;
                if (sh == null) {
                    sendJson(out, 503, err("unavailable"));
                    return;
                }
                boolean known = false;
                try {
                    List<SvcInfo> cur = sh.serviceList();
                    if (cur != null) for (SvcInfo si : cur) if (sPort.equals(si.port)) { known = true; break; }
                } catch (Throwable ignored) {
                }
                if (!known) {
                    sendJson(out, 404, err("service_not_found"));
                    return;
                }
                final CountDownLatch latch = new CountDownLatch(1);
                final java.util.concurrent.atomic.AtomicBoolean actOk = new java.util.concurrent.atomic.AtomicBoolean(false);
                final java.util.concurrent.atomic.AtomicReference<String> actMsg = new java.util.concurrent.atomic.AtomicReference<>("");
                try {
                    sh.controlService(sPort, sAction, (ok, msg) -> {
                        actOk.set(ok);
                        actMsg.set(msg == null ? "" : msg);
                        latch.countDown();
                    });
                } catch (Throwable e) {
                    actMsg.set("对方执行失败：" + shortErr(e));
                    latch.countDown();
                }
                boolean done = latch.await(20, TimeUnit.SECONDS);
                JSONObject sr = new JSONObject();
                sr.put("ok", done && actOk.get());
                sr.put("message", done ? actMsg.get() : "执行超时（20 秒内未完成，稍后刷新看状态）");
                sendJson(out, 200, sr);
                return;
            }

            if ("/api/svc_log".equals(path) && "POST".equals(method)) {
                JSONObject logReq;
                try {
                    logReq = new JSONObject(bodyStr);
                } catch (Throwable e) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                final String lPort = logReq.optString("port", "");
                boolean portOk = !lPort.isEmpty() && lPort.length() <= 5;
                if (portOk) for (int i = 0; i < lPort.length(); i++) if (!Character.isDigit(lPort.charAt(i))) portOk = false;
                if (!portOk) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                Host lh = host;
                if (lh == null) {
                    sendJson(out, 503, err("unavailable"));
                    return;
                }
                boolean lKnown = false;
                try {
                    List<SvcInfo> cur = lh.serviceList();
                    if (cur != null) for (SvcInfo si : cur) if (lPort.equals(si.port)) { lKnown = true; break; }
                } catch (Throwable ignored) {
                }
                if (!lKnown) {
                    sendJson(out, 404, err("service_not_found"));
                    return;
                }
                final CountDownLatch lLatch = new CountDownLatch(1);
                final java.util.concurrent.atomic.AtomicBoolean lOk = new java.util.concurrent.atomic.AtomicBoolean(false);
                final java.util.concurrent.atomic.AtomicReference<String> lText = new java.util.concurrent.atomic.AtomicReference<>("");
                try {
                    lh.serviceLog(lPort, (ok, text) -> {
                        lOk.set(ok);
                        lText.set(text == null ? "" : text);
                        lLatch.countDown();
                    });
                } catch (Throwable e) {
                    lText.set("读取日志失败：" + shortErr(e));
                    lLatch.countDown();
                }
                boolean lDone = lLatch.await(12, TimeUnit.SECONDS);
                String logText = lDone && lOk.get() ? lText.get() : "";
                if (logText.length() > 24000) {
                    logText = "…（日志过长，仅显示最后 24000 字符）\n" + logText.substring(logText.length() - 24000);
                }
                JSONObject lr = new JSONObject();
                lr.put("ok", lDone && lOk.get());
                lr.put("log", logText);
                lr.put("message", !lDone ? "读取日志超时（12 秒内未完成）" : (lOk.get() ? "" : lText.get()));
                sendJson(out, 200, lr);
                return;
            }

            if ("/api/deploy".equals(path) && "POST".equals(method)) {
                JSONObject deployReq;
                try {
                    deployReq = new JSONObject(bodyStr);
                } catch (Throwable e) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                String jobId = deployReq.optString("jobId", "");
                if (!jobId.matches("[A-Za-z0-9_-]{6,64}")) {
                    sendJson(out, 400, err("bad_request"));
                    return;
                }
                DeployJob existing = jobs.get(jobId);
                if (existing != null) {
                    if (!existing.sourceId.equals(caller.id)) {
                        sendJson(out, 409, err("job_conflict"));
                        return;
                    }
                    sendJson(out, 200, jobResponse(existing));
                    return;
                }
                DeployJob job = buildDeployJob(jobId, caller, deployReq.optJSONArray("items"));
                jobs.put(jobId, job);
                saveJobs();
                boolean hasPending = false;
                for (DeployItem it : job.items) if ("pending".equals(it.state)) hasPending = true;
                if (!hasPending) {
                    boolean anyFail = false;
                    for (DeployItem it : job.items) if ("failed".equals(it.state)) anyFail = true;
                    job.state = anyFail ? "failed" : "done";
                    saveJobs();
                } else {
                    job.state = "queued";
                    saveJobs();
                    DEPLOY_EXEC.execute(() -> runDeployJob(job));
                }
                sendJson(out, 200, jobResponse(job));
                return;
            }

            if ("/api/deploy/status".equals(path) && "GET".equals(method)) {
                String jobId = queryParam(query, "jobId");
                DeployJob job = jobId == null ? null : jobs.get(jobId);
                if (job == null) {
                    sendJson(out, 404, err("not_found"));
                    return;
                }
                sendJson(out, 200, jobResponse(job));
                return;
            }

            if ("/api/unpair".equals(path) && "POST".equals(method)) {
                synchronized (LOCK) {
                    peers.remove(caller);
                    savePeersLocked();
                }
                sendJson(out, 200, okJson());
                return;
            }

            sendJson(out, 404, err("not_found"));
        } catch (Throwable ignored) {
        } finally {
            try {
                s.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void handlePairRequest(OutputStream out, Socket s, String bodyStr) throws IOException {
        JSONObject req;
        try {
            req = new JSONObject(bodyStr);
        } catch (Throwable e) {
            sendJson(out, 400, err("bad_request"));
            return;
        }
        final String fromId = req.optString("fromId", "");
        final String fromName = req.optString("fromName", "");
        final String code = req.optString("code", "");
        if (fromId.isEmpty() || fromId.length() > 64 || fromName.isEmpty() || fromName.length() > 64
                || !code.matches("\\d{6}") || fromId.equals(localId())) {
            sendJson(out, 400, err("bad_request"));
            return;
        }
        if (pending.size() >= 3) {
            sendJson(out, 429, err("busy"));
            return;
        }
        PendingPair pp = new PendingPair();
        if (pending.putIfAbsent(fromId, pp) != null) {
            sendJson(out, 429, err("busy"));
            return;
        }
        PairRequest pr = new PairRequest();
        pr.fromId = fromId;
        pr.fromName = fromName;
        pr.remoteIp = stripV6(s.getInetAddress().getHostAddress());
        pr.code = code;
        pr.pending = pp;
        try {
            Host h = host;
            if (h != null) {
                try {
                    h.onPairRequest(pr);
                } catch (Throwable ignored) {
                }
            }
            boolean done = pp.latch.await(90, TimeUnit.SECONDS);
            if (!done) {
                pp.resolved = true;
                sendJson(out, 408, err("timeout"));
            } else if (!pp.allow) {
                sendJson(out, 403, err("rejected"));
            } else {
                JSONObject r = publicInfo();
                try {
                    r.put("ok", true);
                    r.put("token", pp.token);
                } catch (Throwable ignored) {
                }
                sendJson(out, 200, r);
            }
        } catch (InterruptedException ie) {
            pp.resolved = true;
            try {
                sendJson(out, 500, err("interrupted"));
            } catch (Throwable ignored) {
            }
        } finally {
            pending.remove(fromId, pp);
            Host h2 = host;
            if (h2 != null) {
                try {
                    h2.onPairRequestClosed(pr);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String stripV6(String ip) {
        if (ip == null) return "";
        if (ip.startsWith("::ffff:")) return ip.substring(7);
        return ip;
    }

    private static DeployJob buildDeployJob(String jobId, Peer caller, JSONArray itemsArr) {
        DeployJob job = new DeployJob();
        job.jobId = jobId;
        job.sourceId = caller.id;
        job.sourceName = caller.name;
        job.state = "queued";
        job.createdAt = System.currentTimeMillis();
        Set<String> seen = new LinkedHashSet<>();
        Host h = host;
        List<String> installed = null;
        if (h != null) {
            try {
                installed = h.installedKeys();
            } catch (Throwable ignored) {
            }
        }
        if (installed == null) installed = new ArrayList<>();
        if (itemsArr != null) {
            for (int i = 0; i < itemsArr.length() && job.items.size() < 30; i++) {
                String key = itemsArr.optString(i, "");
                if (key.isEmpty() || !seen.add(key)) continue;
                DeployItem it = new DeployItem();
                it.key = key;
                Templates.Tpl t = Templates.byKey(key);
                it.name = t == null ? key : t.name;
                if (t == null) {
                    it.state = "failed";
                    it.msg = "未知模板：" + key;
                } else if (!t.ready()) {
                    it.state = "failed";
                    it.msg = "该模板暂不可装：" + (t.todo == null ? "" : t.todo);
                } else if ("frp".equals(key) || "mihomo".equals(key)) {
                    it.state = "failed";
                    it.msg = "需在本机填写参数，不能远程部署";
                } else if (installed.contains(key)) {
                    it.state = "skipped";
                    it.msg = "本机已安装，跳过重复安装";
                } else {
                    it.state = "pending";
                    it.msg = "";
                }
                job.items.add(it);
            }
        }
        return job;
    }

    private static void runDeployJob(DeployJob job) {
        job.state = "running";
        saveJobs();
        for (DeployItem it : job.items) {
            if (!"pending".equals(it.state)) continue;
            it.state = "running";
            it.msg = "正在安装…";
            saveJobs();
            final boolean[] ok = {false};
            final String[] msg = {""};
            Host h = host;
            if (h == null) {
                it.state = "failed";
                it.msg = "本机界面未就绪";
                continue;
            }
            CountDownLatch latch = new CountDownLatch(1);
            try {
                h.installTemplate(it.key, (success, m) -> {
                    ok[0] = success;
                    msg[0] = m == null ? "" : m;
                    latch.countDown();
                });
            } catch (Throwable e) {
                it.state = "failed";
                it.msg = "发起安装失败：" + shortErr(e);
                saveJobs();
                continue;
            }
            try {
                boolean finished = latch.await(30, TimeUnit.MINUTES);
                if (!finished) {
                    it.state = "failed";
                    it.msg = "安装超时（30 分钟）";
                } else {
                    it.state = ok[0] ? "ok" : "failed";
                    it.msg = msg[0];
                }
            } catch (InterruptedException e) {
                it.state = "failed";
                it.msg = "被中断";
            }
            saveJobs();
        }
        boolean anyFail = false;
        for (DeployItem it : job.items) if ("failed".equals(it.state)) anyFail = true;
        job.state = anyFail ? "failed" : "done";
        saveJobs();
    }

    private static JSONObject jobResponse(DeployJob job) throws Exception {
        JSONObject r = okJson();
        r.put("job", jobToJson(job));
        return r;
    }

    private static JSONObject jobToJson(DeployJob job) throws Exception {
        JSONObject o = new JSONObject();
        o.put("jobId", job.jobId);
        o.put("sourceName", job.sourceName);
        o.put("state", job.state);
        o.put("createdAt", job.createdAt);
        JSONArray arr = new JSONArray();
        for (DeployItem it : job.items) {
            JSONObject x = new JSONObject();
            x.put("key", it.key);
            x.put("name", it.name);
            x.put("state", it.state);
            x.put("msg", it.msg == null ? "" : it.msg);
            arr.put(x);
        }
        o.put("items", arr);
        return o;
    }

    private static DeployJob jobFromJson(JSONObject o) {
        try {
            if (o == null) return null;
            DeployJob j = new DeployJob();
            j.jobId = o.optString("jobId", "");
            if (j.jobId.isEmpty()) return null;
            j.sourceId = o.optString("sourceId", "");
            j.sourceName = o.optString("sourceName", "");
            j.state = o.optString("state", "done");
            j.createdAt = o.optLong("createdAt", 0L);
            JSONArray arr = o.optJSONArray("items");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject x = arr.optJSONObject(i);
                    if (x == null) continue;
                    DeployItem it = new DeployItem();
                    it.key = x.optString("key", "");
                    it.name = x.optString("name", it.key);
                    it.state = x.optString("state", "failed");
                    it.msg = x.optString("msg", "");
                    j.items.add(it);
                }
            }
            return j;
        } catch (Throwable e) {
            return null;
        }
    }

    private static void saveJobs() {
        try {
            if (app == null) return;
            List<DeployJob> all = new ArrayList<>(jobs.values());
            Collections.sort(all, (a, b) -> Long.compare(b.createdAt, a.createdAt));
            JSONArray arr = new JSONArray();
            for (int i = 0; i < all.size() && i < 30; i++) {
                DeployJob j = all.get(i);
                JSONObject o = jobToJson(j);
                o.put("sourceId", j.sourceId);
                arr.put(o);
            }
            app.getSharedPreferences(JOB_PREF, Context.MODE_PRIVATE).edit()
                    .putString("jobs", arr.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 客户端 HTTP 小工具 ----------------

    private static JSONObject httpJson(String method, String urlStr, String token,
                                       JSONObject body, int readTimeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            c.setConnectTimeout(3500);
            c.setReadTimeout(readTimeoutMs);
            c.setRequestMethod(method);
            c.setRequestProperty("Accept", "application/json");
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] b = body.toString().getBytes("UTF-8");
                c.setFixedLengthStreamingMode(b.length);
                try (OutputStream os = c.getOutputStream()) {
                    os.write(b);
                }
            }
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String s = "";
            if (is != null) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                is.close();
                s = new String(bo.toByteArray(), "UTF-8");
            }
            JSONObject j;
            try {
                j = new JSONObject(s);
            } catch (Throwable e) {
                throw new IOException("HTTP " + code + " 响应不对");
            }
            if (code < 200 || code >= 300) {
                if (!j.has("error")) j.put("error", "HTTP " + code);
                j.put("ok", false);
            }
            return j;
        } finally {
            try {
                c.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        int c;
        int state = 0;
        while (bo.size() < 16384) {
            c = in.read();
            if (c < 0) return bo.size() == 0 ? null : new String(bo.toByteArray(), "US-ASCII");
            bo.write(c);
            if (c == '\r') {
                if (state == 0) state = 1;
                else if (state == 2) state = 3;
            } else if (c == '\n') {
                if (state == 1) state = 2;
                else if (state == 3) return new String(bo.toByteArray(), "US-ASCII");
                else state = 0;
            } else {
                state = 0;
            }
        }
        return new String(bo.toByteArray(), "US-ASCII");
    }

    private static void sendJson(OutputStream out, int code, JSONObject obj) throws IOException {
        byte[] body = obj.toString().getBytes("UTF-8");
        String reason;
        switch (code) {
            case 200: reason = "OK"; break;
            case 400: reason = "Bad Request"; break;
            case 401: reason = "Unauthorized"; break;
            case 403: reason = "Forbidden"; break;
            case 404: reason = "Not Found"; break;
            case 408: reason = "Request Timeout"; break;
            case 409: reason = "Conflict"; break;
            case 413: reason = "Payload Too Large"; break;
            case 429: reason = "Too Many Requests"; break;
            default: reason = "Error"; break;
        }
        String h = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(h.getBytes("US-ASCII"));
        out.write(body);
        out.flush();
    }

    private static JSONObject err(String code) {
        JSONObject o = new JSONObject();
        try {
            o.put("ok", false);
            o.put("error", code);
        } catch (Throwable ignored) {
        }
        return o;
    }

    private static JSONObject okJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("ok", true);
        } catch (Throwable ignored) {
        }
        return o;
    }

    private static String queryParam(String query, String name) {
        if (query == null || query.isEmpty()) return null;
        for (String kv : query.split("&")) {
            int eq = kv.indexOf('=');
            String k = eq >= 0 ? kv.substring(0, eq) : kv;
            String v = eq >= 0 ? kv.substring(eq + 1) : "";
            if (!name.equals(k)) continue;
            try {
                return URLDecoder.decode(v, "UTF-8");
            } catch (Throwable e) {
                return v;
            }
        }
        return null;
    }

    private static String shortErr(Throwable e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        if (m.length() > 80) m = m.substring(0, 80);
        if (m.isEmpty()) m = e == null ? "未知错误" : e.getClass().getSimpleName();
        return m;
    }

    private static boolean tokenEq(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int d = 0;
        for (int i = 0; i < a.length(); i++) d |= a.charAt(i) ^ b.charAt(i);
        return d == 0;
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[Math.max(1, bytes)];
        RND.nextBytes(b);
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.ROOT, "%02x", x & 0xFF));
        return sb.toString();
    }
}