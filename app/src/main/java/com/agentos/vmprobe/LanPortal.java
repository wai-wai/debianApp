package com.agentos.vmprobe;

import android.content.Context;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;

/**
 * 3.5.28 内网电脑访问中心：手机自己当一台小服务器，同 WiFi 的电脑用浏览器打开
 * {@code http://手机IP:8086/}，就能看到当前在跑的服务入口、共享代理和共享文件夹。
 *
 * <p>3.5.35：新增 HTTPS 入口（8446，复用统一门户 / 影视站 / Caddy 的本机自签证书），
 * 电脑可走加密访问，并在首页提供证书指纹、到期时间、CA 下载与信任说明。
 *
 * <p>只跑在 Java 层（普通 socket），不依赖 guest 进程；Basic Auth 保护（账号 agentos +
 * App 里随机生成的密码）；共享文件夹固定为 {@code rootfs/root/share}（guest 内 /root/share），
 * 支持浏览、下载、浏览器表单上传（multipart，单文件上限 32 MB）。
 */
public final class LanPortal {

    public interface ServiceAction {
        void done(boolean ok, String message);
    }

    public interface Host {
        String password();
        String deviceName();
        String ip();
        /** 每项 {标题, 地址, 说明}，由 App 每次请求实时探测生成 */
        List<String[]> links();
        /** 3.5.31：每项 {名称, 端口, 运行中(1/0), 手动暂停(1/0)}，用于电脑端直接启停服务 */
        List<String[]> services();
        void controlService(String port, String action, ServiceAction done);
        File shareDir();
        /** 3.5.36：登记服务的日志文件（rootfs 内 /tmp/agentos-svc-<端口>.log），供电脑端查看/下载 */
        File serviceLog(String port);
        /** 3.5.35：统一 HTTPS 自签证书（rootfs 内 /etc/nginx/agentos-tls/） */
        File certFile();
        File keyFile();
        File caFile();
        /** 证书一句话摘要（到期 + 指纹前 6 字节） */
        String certSummary();
        /** 3.5.118：LanPortal 共享文件投屏（由 App 桥接 CastService / DlnaSender 实现） */
        List<LanCastBridge.DeviceInfo> castDevices(boolean refresh, boolean probe);
        /** 3.5.125：手动添加 / 删除按 IP 直连的投屏设备 */
        LanCastBridge.ManualResult castAddDevice(String addr);
        boolean castRemoveDevice(String udn);
        /** 3.5.126：编辑手动设备地址 / 设置（清空）设备别名 */
        LanCastBridge.ManualResult castUpdateDevice(String udn, String addr);
        LanCastBridge.RenameResult castRenameDevice(String udn, String alias);
        /** 3.5.173：收藏/取消收藏投屏设备（★ 收藏置顶；旧宿主默认返回 null 由调用方降级）。 */
        default LanCastBridge.FavoriteResult castFavoriteDevice(String udn, String favorite) { return null; }
        LanCastBridge.StartResult castStart(File file, String rel, String mime, String kind,
                                            long startMs, String udn, String lanIp, int portalPort,
                                            int playlistIndex, String subtitle,
                                            File nextFile, String nextRel, String nextMime, String nextKind,
                                            java.util.List<File> playlistFiles, java.util.List<String> playlistRels,
                                            java.util.List<String> playlistMimes, String mode);
        String castStatusJson();
        /** 3.5.174：投屏诊断报告纯文本（脱敏；旧宿主返回 null 时由门户回退到统一采集器）。 */
        default String castDiagnostic() { return null; }
        boolean castStop();
        /** 3.5.119：投影控制（仅当前 LanPortal 直连共享文件会话） */
        LanCastBridge.ControlResult castControl(String action, boolean hasPos, long posMs,
                                                int volumeSet, int volumeDelta, int muteTarget);
        /** 3.5.129：投屏历史（同源读写；JSON 含最近条目与文件是否存在） */
        String castHistoryJson(int limit);
        boolean castHistoryDelete(String id);
        boolean castHistoryClear();
        /** 3.5.168：投屏睡眠定时（set/status/cancel，仅当前活动会话；墙钟倒计时）。 */
        default LanCastBridge.SleepResult castSleep(String action, String minutes) { return null; }
        /** 3.5.169：带模式参数（mode=duration/end_of_item）；未实现时回退旧 2 参数实现保持兼容。 */
        default LanCastBridge.SleepResult castSleep(String action, String minutes, String mode) {
            return castSleep(action, minutes);
        }
        /** 3.5.170：接收端画面比例/字幕大小/字幕背景远程设置（经桥接调用接收端厂商端点）。 */
        default LanCastBridge.ReceiverPrefsResult castReceiverPrefs(String action, String field, String value) {
            return null;
        }
        /** 3.5.150：当前投屏播放队列编辑（上移/下移/移除/置为下一项/立即播放/切换模式） */
        default LanCastBridge.QueueEditResult castQueueEdit(String action, int index, int revision, String mode) {
            return null;
        }
        /** 3.5.146：maccms 网站守卫状态/操作/导出（LanPortal API 与首页卡片） */
        default String maccmsGuardStatus() { return "{\"ok\":false,\"error\":\"当前宿主未接入网站守卫\"}"; }
        default String maccmsGuardAction(String action) { return "{\"ok\":false,\"message\":\"当前宿主未接入网站守卫\"}"; }
        default String maccmsGuardExport() { return ""; }
    }

    private static final int[] PORTS = {8086, 8087, 8089, 8091, 8094, 8096, 8097};
    /** 3.5.35：内网服务台 HTTPS 入口（避开门户 8443/8444、Caddy 8448、内置服务 8449+） */
    private static final int HTTPS_PORT = 8446;
    private static final int MAX_HEADER = 32 * 1024;
    private static final int MAX_UPLOAD = 32 * 1024 * 1024;
    /** 3.5.33：一次批量上传总大小上限（单个文件仍限 32 MB） */
    private static final int MAX_BATCH_UPLOAD = 64 * 1024 * 1024;
    /** 3.5.55：大文件分片上传（单文件最大 1 GB，每片最大 8 MB，最多 512 片） */
    private static final int MAX_CHUNK_SIZE = 8 * 1024 * 1024;
    private static final int MAX_CHUNK_COUNT = 512;
    private static final long MAX_CHUNK_UPLOAD = 1024L * 1024 * 1024;
    private static final String UPLOAD_DIR = ".agentos-uploads";
    private static final int MAX_TEXT = 512 * 1024;
    private static final int MAX_FORM = 2 * 1024 * 1024;
    /** 3.5.36：电脑端查看/下载服务日志的尾部大小与页面最多显示行数 */
    private static final int MAX_LOG_BYTES = 512 * 1024;
    private static final int MAX_LOG_LINES = 300;
    private static final ExecutorService POOL = Executors.newCachedThreadPool();

    private static volatile boolean running;
    private static volatile int port;
    private static volatile Host host;
    /** 3.5.163：LanPortal 运行上下文（用于 API 直接桥接 CastService/LanCastBridge 续播，不依赖宿主 Activities）。 */
    private static volatile Context appCtx;
    private static volatile ServerSocketChannel server;
    private static volatile Selector selector;
    private static volatile Thread loopThread;
    private static volatile String lastError = "";
    private static volatile boolean httpsRunning;
    private static volatile int httpsPort;
    private static volatile SSLServerSocket httpsServer;
    private static volatile Thread httpsLoopThread;
    private static volatile String httpsError = "";

    private LanPortal() {
    }

    static synchronized int start(Context ctx, Host h, int preferPort) {
        if (running && port > 0 && h != null && preferPort == port) {
            host = h;
            if (!httpsRunning) startHttps(h);
            return port;
        }
        stop();
        if (h == null) return 0;
        host = h;
        appCtx = ctx.getApplicationContext();
        lastError = "";
        List<Integer> order = new ArrayList<>();
        if (preferPort > 0) order.add(preferPort);
        for (int p : PORTS) if (!order.contains(p)) order.add(p);
        for (int p : order) {
            ServerSocketChannel ch = null;
            Selector sel = null;
            try {
                ch = ServerSocketChannel.open();
                ch.configureBlocking(false);
                ch.socket().setReuseAddress(true);
                ch.bind(new InetSocketAddress("0.0.0.0", p), 16);
                sel = Selector.open();
                ch.register(sel, SelectionKey.OP_ACCEPT);
                final ServerSocketChannel cur = ch;
                final Selector curSel = sel;
                server = ch;
                selector = sel;
                port = p;
                running = true;
                Thread t = new Thread(() -> {
                    try {
                        loop(cur, curSel);
                    } finally {
                        try { cur.close(); } catch (Throwable ignored) {}
                        try { curSel.close(); } catch (Throwable ignored) {}
                    }
                }, "lan-portal");
                t.setDaemon(true);
                loopThread = t;
                t.start();
                startHttps(h);
                return p;
            } catch (Throwable e) {
                lastError = e.getClass().getSimpleName();
                try {
                    if (ch != null) ch.close();
                } catch (Throwable ignored) {
                }
                try {
                    if (sel != null) sel.close();
                } catch (Throwable ignored) {
                }
            }
        }
        running = false;
        port = 0;
        server = null;
        selector = null;
        return 0;
    }

    static synchronized void stop() {
        running = false;
        httpsRunning = false;
        ServerSocketChannel ch = server;
        Selector sel = selector;
        server = null;
        selector = null;
        port = 0;
        if (sel != null) {
            try { sel.wakeup(); } catch (Throwable ignored) {}
        }
        if (ch != null) {
            try { ch.close(); } catch (Throwable ignored) {}
        }
        if (sel != null) {
            try { sel.close(); } catch (Throwable ignored) {}
        }
        SSLServerSocket ss = httpsServer;
        httpsServer = null;
        httpsPort = 0;
        httpsError = "";
        if (ss != null) {
            try { ss.close(); } catch (Throwable ignored) {}
        }
        Thread t = loopThread;
        loopThread = null;
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(900);
            } catch (InterruptedException ignored) {
            }
        }
        Thread ht = httpsLoopThread;
        httpsLoopThread = null;
        if (ht != null && ht != Thread.currentThread()) {
            try {
                ht.join(900);
            } catch (InterruptedException ignored) {
            }
        }
    }

    static boolean isRunning() {
        return running;
    }

    static int port() {
        return running ? port : 0;
    }

    /** 3.5.35：HTTPS 入口端口（未启动返回 0） */
    static int httpsPort() {
        return httpsRunning ? httpsPort : 0;
    }

    static String httpsError() {
        return httpsError == null ? "" : httpsError;
    }

    static String lastError() {
        return lastError == null ? "" : lastError;
    }

    /** 3.5.35：用本机统一自签证书启动 TLS 监听；HTTP 与 HTTPS 共用同一套请求处理与 Basic Auth */
    private static void startHttps(Host h) {
        httpsRunning = false;
        httpsPort = 0;
        httpsError = "";
        try {
            File crt = h.certFile();
            File key = h.keyFile();
            if (crt == null || !crt.isFile() || key == null || !key.isFile()) {
                httpsError = "证书缺失";
                return;
            }
            SSLContext ssl = buildSslContext(crt, key);
            SSLServerSocket ss = (SSLServerSocket) ssl.getServerSocketFactory().createServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress("0.0.0.0", HTTPS_PORT), 16);
            try {
                ss.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
            } catch (Throwable ignored) {
                // 老系统只支持 TLSv1.2 时保持默认协议集合
                try { ss.setEnabledProtocols(new String[]{"TLSv1.2", "TLSv1.1"}); } catch (Throwable ignored2) {}
            }
            httpsServer = ss;
            httpsPort = HTTPS_PORT;
            httpsRunning = true;
            Thread t = new Thread(() -> httpsLoop(ss), "lan-portal-https");
            t.setDaemon(true);
            httpsLoopThread = t;
            t.start();
        } catch (Throwable e) {
            httpsRunning = false;
            httpsPort = 0;
            httpsError = e.getClass().getSimpleName();
            try { if (httpsServer != null) httpsServer.close(); } catch (Throwable ignored) {}
            httpsServer = null;
        }
    }

    private static void httpsLoop(SSLServerSocket ss) {
        while (httpsRunning && httpsServer == ss) {
            try {
                final Socket s = ss.accept();
                final Host h = host;
                if (h == null) {
                    try { s.close(); } catch (Throwable ignored) {}
                    continue;
                }
                POOL.execute(() -> serve(s, h, true));
            } catch (Throwable e) {
                if (!httpsRunning || httpsServer != ss) break;
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            }
        }
    }

    private static SSLContext buildSslContext(File crtFile, File keyFile) throws Exception {
        X509Certificate cert;
        try (InputStream in = new FileInputStream(crtFile)) {
            cert = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
        PrivateKey key = loadPrivateKey(keyFile);
        char[] pass = "agentos-lanportal".toCharArray();
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setKeyEntry("lanportal", key, pass, new java.security.cert.Certificate[]{cert});
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, pass);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        return ctx;
    }

    /** 读取 PEM 私钥（兼容 PKCS#8 与 OpenSSL 常见的 PKCS#1 RSA PRIVATE KEY） */
    private static PrivateKey loadPrivateKey(File f) throws Exception {
        byte[] raw = readAllBytes(f);
        String pem = new String(raw, StandardCharsets.US_ASCII);
        boolean pkcs1 = pem.contains("BEGIN RSA PRIVATE KEY");
        StringBuilder b64 = new StringBuilder();
        for (String line : pem.split("\\r?\\n")) {
            String t = line.trim();
            if (t.startsWith("-----")) continue;
            b64.append(t);
        }
        byte[] der = Base64.decode(b64.toString(), Base64.DEFAULT);
        if (pkcs1) der = wrapPkcs1ToPkcs8(der);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static byte[] wrapPkcs1ToPkcs8(byte[] pkcs1) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream(pkcs1.length + 32);
        body.write(new byte[]{0x02, 0x01, 0x00});
        // SEQUENCE { OID 1.2.840.113549.1.1.1, NULL }
        body.write(new byte[]{0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86,
                (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00});
        body.write(0x04);
        writeDerLen(body, pkcs1.length);
        body.write(pkcs1);
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.size() + 8);
        out.write(0x30);
        writeDerLen(out, body.size());
        out.write(body.toByteArray());
        return out.toByteArray();
    }

    private static void writeDerLen(OutputStream out, int len) throws IOException {
        if (len < 128) {
            out.write(len);
        } else if (len < 256) {
            out.write(0x81);
            out.write(len);
        } else {
            out.write(0x82);
            out.write((len >> 8) & 0xff);
            out.write(len & 0xff);
        }
    }

    private static byte[] readAllBytes(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    private static void loop(ServerSocketChannel ch, Selector sel) {
        while (running && server == ch) {
            try {
                sel.select(400);
                Iterator<SelectionKey> it = sel.selectedKeys().iterator();
                while (it.hasNext()) {
                    SelectionKey k = it.next();
                    it.remove();
                    if (!k.isValid() || !k.isAcceptable()) continue;
                    SocketChannel sc;
                    while ((sc = ch.accept()) != null) {
                        final Socket s = sc.socket();
                        final Host h = host;
                        if (h == null) {
                            try { s.close(); } catch (Throwable ignored) {}
                            continue;
                        }
                        POOL.execute(() -> serve(s, h, false));
                    }
                }
            } catch (Throwable e) {
                if (!running || server != ch) break;
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            }
        }
    }

    private static void serve(Socket s, Host h, boolean tls) {
        try {
            s.setSoTimeout(20000);
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();
            byte[] headBytes = readHeadBytes(in);
            if (headBytes == null || headBytes.length == 0) return;
            String head = new String(headBytes, StandardCharsets.ISO_8859_1);
            String[] lines = head.split("\r\n");
            if (lines.length == 0) return;
            String[] req = lines[0].split(" ");
            if (req.length < 2) return;
            String method = req[0].toUpperCase(Locale.ROOT);
            String target = req[1];
            int q = target.indexOf('?');
            String query = q >= 0 ? target.substring(q + 1) : "";
            if (q >= 0) target = target.substring(0, q);
            String path;
            try {
                path = URLDecoder.decode(target.replace("+", "%2B"), "UTF-8");
            } catch (Throwable e) {
                path = target;
            }
            Map<String, String> hd = new LinkedHashMap<>();
            for (int i = 1; i < lines.length; i++) {
                int c = lines[i].indexOf(':');
                if (c <= 0) continue;
                hd.put(lines[i].substring(0, c).trim().toLowerCase(Locale.ROOT),
                        lines[i].substring(c + 1).trim());
            }

            /* 3.5.118：只读随机 token 媒体端点（免 Basic，仅局域网 + 有效 token + 当前投屏文件） */
            if (path.startsWith("/castmedia/")) {
                handleCastMedia(out, s, method, path, hd);
                return;
            }

            if (!authorized(hd.get("authorization"), h.password())) {
                drainBody(in, hd);
                send(out, 401, "Unauthorized", "text/html; charset=utf-8",
                        ("<!doctype html><meta charset=\"utf-8\"><title>需要登录</title>"
                                + "<body style=\"font-family:system-ui;padding:32px;background:#f5f6f8\">"
                                + "<h2>AgentOS 内网服务台</h2><p>需要账号密码：账号 <b>agentos</b>，"
                                + "密码在手机 App「概览 → 电脑访问」里查看。</p></body>").getBytes(StandardCharsets.UTF_8),
                        "WWW-Authenticate: Basic realm=\"AgentOS LAN Portal\", charset=\"UTF-8\"\r\n");
                return;
            }

            if ("GET".equals(method) && "/api/status".equals(path)) {
                sendJson(out, statusJson(h));
                return;
            }
            /* 3.5.146：maccms 网站守卫状态 / 一键修复 / 重建搜索索引 / 导出体检日志 */
            if ("GET".equals(method) && "/api/maccms/guard".equals(path)) {
                sendJson(out, h.maccmsGuardStatus());
                return;
            }
            if ("GET".equals(method) && "/api/maccms/guard/export".equals(path)) {
                String rep = h.maccmsGuardExport();
                if (rep == null || rep.trim().isEmpty()) rep = "暂无 maccms 网站守卫体检日志";
                send(out, 200, "OK", "text/plain; charset=utf-8",
                        rep.getBytes(StandardCharsets.UTF_8),
                        "Content-Disposition: attachment; filename=\"agentos-site-guard-report.txt\"\r\n");
                return;
            }
            if ("POST".equals(method) && "/api/maccms/guard/action".equals(path)) {
                Map<String, String> fm = readForm(in, hd);
                String act = fm.get("action");
                if (act == null || act.trim().isEmpty()) act = "status";
                sendJson(out, h.maccmsGuardAction(act));
                return;
            }
            /* 3.5.118：LanPortal 共享文件投屏 API（全部需 Basic 鉴权） */
            if ("GET".equals(method) && "/api/cast/devices".equals(path)) {
                handleCastDevices(out, h, query);
                return;
            }
            if ("POST".equals(method) && "/api/cast/devices/add".equals(path)) {
                handleCastDeviceAdd(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/devices/remove".equals(path)) {
                handleCastDeviceRemove(in, out, h, hd);
                return;
            }
            /* 3.5.126：设备别名设置/清空与手动设备地址编辑 */
            if ("POST".equals(method) && "/api/cast/devices/rename".equals(path)) {
                handleCastDeviceRename(in, out, h, hd);
                return;
            }
            /* 3.5.173：收藏/取消收藏（★ 收藏置顶；旧数据/非法 key 安全回退） */
            if ("POST".equals(method) && "/api/cast/devices/favorite".equals(path)) {
                handleCastDeviceFavorite(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/devices/update".equals(path)) {
                handleCastDeviceUpdate(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/start".equals(path)) {
                handleCastStart(in, out, h, hd);
                return;
            }
            /* 3.5.163：投屏中断后续播——候选在线且非原故障设备、按用户选择切换 */
            if ("GET".equals(method) && "/api/cast/switch/candidates".equals(path)) {
                handleCastSwitchCandidates(out);
                return;
            }
            if ("POST".equals(method) && "/api/cast/switch".equals(path)) {
                handleCastSwitch(in, out, hd);
                return;
            }
            /* 3.5.164：用户手动放弃中断续播，清理持久化上下文，避免旧中断卡残留 */
            if ("POST".equals(method) && "/api/cast/switch/abandon".equals(path)) {
                handleCastSwitchAbandon(out);
                return;
            }
            if ("GET".equals(method) && "/api/cast/status".equals(path)) {
                handleCastStatus(out, h);
                return;
            }
            /* 3.5.174：投屏诊断报告（脱敏纯文本；?download=1 以附件下载） */
            if ("GET".equals(method) && "/api/cast/diagnostic".equals(path)) {
                handleCastDiagnostic(out, h, query);
                return;
            }
            if ("POST".equals(method) && "/api/cast/stop".equals(path)) {
                handleCastStop(in, out, h, hd);
                return;
            }
            /* 3.5.168：投屏睡眠定时（GET/POST：action=set&minutes=15|30|60|90|1~180 / status / cancel） */
            if (("GET".equals(method) || "POST".equals(method)) && "/api/cast/sleep".equals(path)) {
                handleCastSleep(method, query, in, out, h, hd);
                return;
            }
            /* 3.5.170：接收端画面/字幕设置远程控制（GET 查询能力/状态；POST field+value 更新） */
            if (("GET".equals(method) || "POST".equals(method)) && "/api/cast/player-prefs".equals(path)) {
                handleCastPlayerPrefs(method, query, in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/control".equals(path)) {
                handleCastControl(in, out, h, hd);
                return;
            }
            /* 3.5.148：接收端远程音量/静音独立 API（get/set/mute；set 0~100 夹取；非法中文提示） */
            if (("GET".equals(method) || "POST".equals(method)) && "/api/cast/volume".equals(path)) {
                handleCastVolume(method, query, in, out, h, hd);
                return;
            }
            /* 3.5.149：远程进度/快进快退 API（targetMs 或 offsetMs，0~duration 夹取；中文错误/降级） */
            if (("GET".equals(method) || "POST".equals(method)) && "/api/cast/seek".equals(path)) {
                handleCastSeek(method, query, in, out, h, hd);
                return;
            }
            /* 3.5.150：投屏播放队列可视化管理 API（GET 状态含队列；POST 编辑并重算下一项/覆盖预载） */
            if (("GET".equals(method) || "POST".equals(method)) && "/api/cast/queue".equals(path)) {
                handleCastQueue(method, query, in, out, h, hd);
                return;
            }
            /* 3.5.129：投屏历史记录（同源持久化，Basic 鉴权） */
            if ("GET".equals(method) && "/api/cast/history".equals(path)) {
                handleCastHistory(out, h, query);
                return;
            }
            /* 3.5.165：投屏历史「换设备续播」——候选在线接收端（排除原设备）与按历史续播 */
            if ("GET".equals(method) && "/api/cast/history/switch/candidates".equals(path)) {
                handleCastHistorySwitchCandidates(out, h, query);
                return;
            }
            if ("POST".equals(method) && "/api/cast/history/switch".equals(path)) {
                handleCastHistorySwitch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/history/delete".equals(path)) {
                handleCastHistoryDelete(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/api/cast/history/clear".equals(path)) {
                handleCastHistoryClear(in, out, h, hd);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method))
                    && ("/".equals(path) || "/index.html".equals(path))) {
                String flash = parseUrlEncoded(query).get("msg");
                byte[] page = pageHtml(h, flash, tls).getBytes(StandardCharsets.UTF_8);
                send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/agentos-ca.crt".equals(path)) {
                File ca = h.caFile();
                if (ca == null || !ca.isFile()) {
                    sendText(out, 404, "Not Found", "CA 证书还没生成，请先在手机「HTTPS 与证书」开启一次");
                    return;
                }
                byte[] certBytes = readAllBytes(ca);
                send(out, 200, "OK", "application/x-x509-ca-cert",
                        "HEAD".equals(method) ? new byte[0] : certBytes,
                        "Content-Disposition: attachment; filename=\"agentos-ca.crt\"\r\n");
                return;
            }
            if ("POST".equals(method) && "/services/control".equals(path)) {
                handleServiceControl(in, out, h, hd);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/services/logs".equals(path)) {
                handleServiceLogs(out, h, method, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/services/log".equals(path)) {
                handleServiceLog(out, h, method, query);
                return;
            }
            if ("GET".equals(method) && "/files/edit".equals(path)) {
                handleEditGet(out, h, method, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/files/subtitle".equals(path)) {
                handleSubtitle(out, h, method, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/files/preview".equals(path)) {
                handlePreview(out, h, method, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/files/download".equals(path)) {
                handleDownload(out, h, method, query, hd);
                return;
            }
            if ("POST".equals(method) && "/files/download-batch".equals(path)) {
                handleDownloadBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/batch-delete".equals(path)) {
                handleBatchDelete(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/move-batch".equals(path)) {
                handleMoveBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/copy-batch".equals(path)) {
                handleCopyBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/rename-batch".equals(path)) {
                handleRenameBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/unzip".equals(path)) {
                handleUnzip(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/unzip-batch".equals(path)) {
                handleUnzipBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/zip-create".equals(path)) {
                handleZipCreate(in, out, h, hd);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/files/zip-info".equals(path)) {
                handleZipInfo(out, h, method, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method)) && "/files/trash".equals(path)) {
                handleTrashPage(out, h, method, query);
                return;
            }
            if ("POST".equals(method) && "/files/trash/restore".equals(path)) {
                handleTrashRestore(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/trash/restore-batch".equals(path)) {
                handleTrashRestoreBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/trash/delete".equals(path)) {
                handleTrashDeleteForever(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/trash/delete-batch".equals(path)) {
                handleTrashDeleteBatch(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/trash/empty".equals(path)) {
                handleTrashEmpty(in, out, h, hd);
                return;
            }
            if ("GET".equals(method) && "/files/upload-status".equals(path)) {
                handleUploadStatus(out, h, query);
                return;
            }
            if (("GET".equals(method) || "HEAD".equals(method))
                    && ("/files".equals(path) || path.startsWith("/files/"))) {
                handleFiles(out, h, method, path, query, hd);
                return;
            }
            if ("POST".equals(method) && "/files/upload".equals(path)) {
                handleUpload(in, out, h, hd, query);
                return;
            }
            if ("POST".equals(method) && "/files/upload-chunk".equals(path)) {
                handleUploadChunk(in, out, h, hd, query);
                return;
            }
            if ("POST".equals(method) && "/files/upload-abort".equals(path)) {
                handleUploadAbort(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/mkdir".equals(path)) {
                handleMkdir(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/newfile".equals(path)) {
                handleNewFile(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/delete".equals(path)) {
                handleDelete(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/save".equals(path)) {
                handleSave(in, out, h, hd);
                return;
            }
            if ("POST".equals(method) && "/files/rename".equals(path)) {
                handleRename(in, out, h, hd);
                return;
            }
            sendText(out, 404, "Not Found", "没有这个页面");
        } catch (Throwable ignored) {
        } finally {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    private static void drainBody(InputStream in, Map<String, String> hd) {
        try {
            long len = Long.parseLong(hd.getOrDefault("content-length", "0"));
            if (len <= 0 || len > MAX_FORM) return;
            byte[] buf = new byte[8192];
            long left = len;
            while (left > 0) {
                int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                if (n < 0) break;
                left -= n;
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean authorized(String header, String pwd) {
        if (header == null || pwd == null || pwd.isEmpty()) return false;
        if (!header.regionMatches(true, 0, "Basic ", 0, 6)) return false;
        try {
            String dec = new String(Base64.decode(header.substring(6).trim(), Base64.DEFAULT),
                    StandardCharsets.UTF_8);
            return dec.equals("agentos:" + pwd);
        } catch (Throwable e) {
            return false;
        }
    }

    private static byte[] readHeadBytes(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(256);
        int state = 0;
        while (bo.size() < MAX_HEADER) {
            int c = in.read();
            if (c < 0) return bo.size() == 0 ? null : bo.toByteArray();
            bo.write(c);
            if (c == '\r') {
                if (state == 0) state = 1;
                else if (state == 2) state = 3;
            } else if (c == '\n') {
                if (state == 1) state = 2;
                else if (state == 3) {
                    byte[] all = bo.toByteArray();
                    return java.util.Arrays.copyOf(all, all.length - 4);
                }
            } else {
                state = 0;
            }
        }
        return null;
    }

    // ---------------- 首页 / 状态 JSON ----------------

    /**
     * 3.5.160：内网服务台首页登录凭据卡——账号、密码各自独立「复制账号」「复制密码」（纯值），
     * 另保留「复制全部」（组合文本，含标签与换行，仅用于记事/分享）。
     * navigator.clipboard.writeText 在 HTTP 局域网/旧手机浏览器不可用或失败时回退 textarea + execCommand('copy')。
     */
    private static String portalCredCardHtml(Host h) {
        String acct = "agentos";
        String pwd = CredentialCopy.cleanValue(safe(h.password(), ""));
        if (pwd.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<style>")
                .append(".cred-card{background:#fff;border:1px solid #d7e2f5;border-radius:14px;padding:14px 15px;margin-top:14px;box-shadow:0 2px 10px rgba(20,35,70,.04);display:flex;flex-direction:column;gap:9px}")
                .append(".cred-title{font-weight:700;font-size:14.5px;color:#1b2330}")
                .append(".cred-row{display:flex;align-items:center;gap:8px;flex-wrap:wrap;min-width:0}")
                .append(".cred-lab{flex:0 0 44px;color:#657086;font-size:12.5px}")
                .append(".cred-val{flex:1 1 110px;min-width:0;font-family:ui-monospace,Consolas,monospace;font-size:13px;color:#1b2330;background:#f5f7fb;border:1px solid #e6ebf4;border-radius:8px;padding:6px 8px;word-break:break-all}")
                .append(".cred-acts{display:flex;gap:6px;flex-wrap:wrap}")
                .append(".cred-btn{min-height:36px;border:1px solid #cfd9ea;border-radius:9px;background:#fff;color:#2456d6;padding:7px 11px;font-size:12.5px;font-weight:600;white-space:nowrap;cursor:pointer}")
                .append(".cred-btn.main{background:#2456d6;border-color:#2456d6;color:#fff}")
                .append(".cred-btn:active{opacity:.75}")
                .append(".cred-hint{color:#657086;font-size:11.5px;line-height:1.55}")
                .append(".cred-msg{min-height:18px;color:#16733c;font-size:12.5px;line-height:1.5;word-break:break-all}")
                .append(".cred-msg.err{color:#b53535}")
                .append("@media (max-width:430px){.cred-row{align-items:flex-start}.cred-acts{width:100%;margin-left:52px}.cred-btn{flex:1 1 auto;text-align:center}}")
                .append("@media (prefers-color-scheme:dark){.cred-card{background:#131a24;border-color:#263140}.cred-title,.cred-val{color:#e5edf8}.cred-val{background:#0d131c;border-color:#263140}.cred-lab,.cred-hint{color:#95a3b8}.cred-btn{background:#182231;border-color:#334155;color:#9db8ff}.cred-btn.main{background:#2f6bff;border-color:#2f6bff;color:#fff}}")
                .append("</style>");
        sb.append("<div class=\"cred-card\" id=\"credCard\"><div class=\"cred-title\">内网服务台登录凭据（Basic Auth）</div>")
                .append("<div class=\"cred-row\"><span class=\"cred-lab\">账号</span><span class=\"cred-val\" id=\"credAcct\">").append(esc(acct)).append("</span>")
                .append("<div class=\"cred-acts\"><button type=\"button\" class=\"cred-btn main\" id=\"credCopyAcct\">复制账号</button></div></div>")
                .append("<div class=\"cred-row\"><span class=\"cred-lab\">密码</span><span class=\"cred-val\" id=\"credPwd\">••••••••</span>")
                .append("<div class=\"cred-acts\"><button type=\"button\" class=\"cred-btn\" id=\"credTogglePwd\">显示</button>")
                .append("<button type=\"button\" class=\"cred-btn main\" id=\"credCopyPwd\">复制密码</button></div></div>")
                .append("<div class=\"cred-row\"><div class=\"cred-acts\"><button type=\"button\" class=\"cred-btn\" id=\"credCopyAll\">复制全部</button></div></div>")
                .append("<div class=\"cred-hint\">登录时请分别点「复制账号」「复制密码」，粘贴到对应输入框；「复制全部」含账号和密码（带标签与换行），仅用于记事/分享，整段粘进单行登录框会被截断。</div>")
                .append("<div class=\"cred-msg\" id=\"credMsg\"></div></div>");
        sb.append("<script>(function(){")
                .append("var acct='").append(jsStr(acct)).append("',pwd='").append(jsStr(pwd)).append("';")
                .append("var msgEl=document.getElementById('credMsg'),pwdEl=document.getElementById('credPwd'),tg=document.getElementById('credTogglePwd'),shown=false;")
                .append("function credMsg(m,err){if(!msgEl)return;msgEl.textContent=m||'';msgEl.className='cred-msg'+(err?' err':'');}")
                .append("function credFallback(text,msg){try{var ta=document.createElement('textarea');ta.value=text;ta.setAttribute('readonly','');ta.style.position='fixed';ta.style.left='-9999px';ta.style.top='0';ta.style.opacity='0';document.body.appendChild(ta);ta.focus();ta.select();ta.setSelectionRange(0,text.length);var ok=document.execCommand('copy');document.body.removeChild(ta);credMsg(ok?msg:'复制失败，请长按选择复制',!ok);}catch(e){credMsg('复制失败，请长按选择复制',true);}}")
                .append("function copyCred(text,msg){if(navigator.clipboard&&navigator.clipboard.writeText){try{var pr=navigator.clipboard.writeText(text);if(pr&&pr.then){pr.then(function(){credMsg(msg);}).catch(function(){credFallback(text,msg);});return;}credMsg(msg);return;}catch(e){}}credFallback(text,msg);}")
                .append("var bA=document.getElementById('credCopyAcct'),bP=document.getElementById('credCopyPwd'),bAll=document.getElementById('credCopyAll');")
                .append("if(bA)bA.onclick=function(){copyCred(acct,'账号已复制');};")
                .append("if(bP)bP.onclick=function(){copyCred(pwd,'密码已复制');};")
                .append("if(bAll)bAll.onclick=function(){var all='账号: '+acct+'\\n密码: '+pwd;copyCredFallback(all);};")
                .append("function copyCredFallback(all){if(navigator.clipboard&&navigator.clipboard.writeText){try{var pr=navigator.clipboard.writeText(all);if(pr&&pr.then){pr.then(function(){credMsg('已复制全部（含账号和密码，仅用于记事/分享，登录时请分开复制粘贴）');}).catch(function(){credFallback(all,'已复制全部（含账号和密码，登录时请分开复制粘贴）');});return;}credMsg('已复制全部（含账号和密码，登录时请分开复制粘贴）');return;}catch(e){}}credFallback(all,'已复制全部（含账号和密码，登录时请分开复制粘贴）');}")
                .append("if(tg)tg.onclick=function(){shown=!shown;if(pwdEl)pwdEl.textContent=shown?pwd:'••••••••';tg.textContent=shown?'隐藏':'显示';};")
                .append("})();</script>");
        return sb.toString();
    }

    private static String pageHtml(Host h, String flash, boolean tls) {
        String ip = safe(h.ip(), "手机IP");
        String dev = esc(safe(h.deviceName(), "Android 手机"));
        String p = String.valueOf(port);
        int hp = httpsPort();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>Debian 环境 · 内网服务台</title><style>")
                .append("*{box-sizing:border-box}body{margin:0;background:#f3f5f9;color:#1b2330;")
                .append("font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:960px;margin:0 auto;padding:26px 18px 40px}")
                .append(".hero{background:linear-gradient(135deg,#2456d6,#5b3fd6);color:#fff;border-radius:18px;padding:24px 24px 20px;box-shadow:0 10px 30px rgba(36,86,214,.18)}")
                .append(".hero h1{margin:0 0 6px;font-size:24px}.hero p{margin:4px 0;opacity:.92;font-size:14px}")
                .append(".addr{display:inline-block;margin-top:12px;background:rgba(255,255,255,.16);border:1px solid rgba(255,255,255,.35);border-radius:10px;padding:8px 12px;font-family:ui-monospace,Consolas,monospace;font-size:15px;word-break:break-all}")
                .append(".addr+.addr{margin-top:6px}")
                .append(".pill{display:inline-block;border-radius:999px;padding:2px 8px;font-size:11.5px;font-weight:600;vertical-align:middle;margin-left:6px}")
                .append("h2{font-size:16px;margin:26px 0 12px}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:12px}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:14px 15px;display:flex;flex-direction:column;gap:6px;box-shadow:0 2px 10px rgba(20,35,70,.04)}")
                .append(".card .t{font-weight:700;font-size:15px}.card .s{color:#657086;font-size:12.5px;line-height:1.5;word-break:break-all}")
                .append(".card .u{font-family:ui-monospace,Consolas,monospace;color:#355cd0;font-size:12.5px;word-break:break-all}")
                .append(".card .go{margin-top:6px;display:inline-block;text-align:center;background:#2456d6;color:#fff;text-decoration:none;border-radius:9px;padding:8px 10px;font-size:13px}")
                .append(".filecard{border-color:#bfe3cc;background:#f7fdf9}.filecard .go{background:#19934f}")
                .append(".certcard{border-color:#b9d7ff;background:#f7fbff}.certcard .go{background:#2456d6}")
                .append(".empty{background:#fff;border:1px dashed #cfd7e6;border-radius:14px;padding:18px;color:#657086;font-size:13px}")
                .append(".flash{background:#e9f8ef;border:1px solid #bfe3cc;color:#166534;border-radius:12px;padding:11px 14px;margin-top:14px;font-size:14px;line-height:1.5}")
                .append(".flash.warn{background:#fff8e6;border-color:#f1d58a;color:#7a5600}")
                .append(".pill.on{background:#e7f7ed;color:#16733c}.pill.off{background:#fdeaea;color:#b53535}.pill.hold{background:#fff4df;color:#9a6200}")
                .append(".acts{display:flex;gap:8px;flex-wrap:wrap;margin-top:8px}.acts form{margin:0}")
                .append(".sechead{display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;margin:26px 0 12px}.sechead h2{margin:0}")
                .append(".seclink{font-size:12.5px;color:#2456d6;text-decoration:none;background:#fff;border:1px solid #d5dcea;border-radius:999px;padding:5px 11px;font-weight:600}")
                .append("button.sb,.acts a.sb{border:0;border-radius:9px;padding:7px 12px;font-size:12.5px;cursor:pointer;color:#fff;text-decoration:none;display:inline-block}")
                .append("button.sb.start{background:#19934f}button.sb.restart{background:#2456d6}button.sb.stop{background:#d64545}a.sb.log{background:#657086}")
                .append(".foot{margin-top:26px;color:#8791a5;font-size:12px;line-height:1.7}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<div class=\"hero\"><h1>Debian 环境 · 内网服务台</h1>")
                .append("<p>").append(dev).append(" · 手机 IP ").append(esc(ip)).append(" · ").append(now).append("</p>")
                .append("<p>运行状态：<span class=\"pill on\">运行中</span> · HTTP 端口 ").append(p)
                .append(" · HTTPS 端口 ").append(hp > 0 ? hp : "未启用").append("</p>")
                .append("<p>当前连接：").append(tls ? "HTTPS 已加密" : "HTTP（可改用 HTTPS）")
                .append(" · Basic Auth 保护（账号 agentos）；仅同一局域网可用。</p>");
        if (hp > 0) {
            sb.append("<div class=\"addr\">HTTPS 电脑访问地址：https://").append(esc(ip)).append(":").append(hp).append("/</div>")
                    .append("<div class=\"addr\">HTTP 备用地址：http://").append(esc(ip)).append(":").append(p).append("/</div>");
        } else {
            sb.append("<div class=\"addr\">电脑访问地址：http://").append(esc(ip)).append(":").append(p).append("/</div>");
        }
        sb.append("</div>");
        // 3.5.160：凭据分开复制（账号/密码纯值）+ 复制全部；兼容 HTTP 局域网与手机宽度
        sb.append(portalCredCardHtml(h));
        if (flash != null && !flash.trim().isEmpty()) {
            String f = flash.trim();
            boolean warn = f.contains("失败") || f.contains("不支持") || f.contains("没有") || f.contains("不允许");
            sb.append("<div class=\"flash").append(warn ? " warn" : "").append("\">").append(esc(f)).append("</div>");
        }

        sb.append("<h2>文件互传</h2><div class=\"grid\"><div class=\"card filecard\">")
                .append("<div class=\"t\">共享文件夹</div>")
                .append("<div class=\"s\">电脑浏览器直接批量上传 / 下载 / 新建文件夹 / 重命名 / 删除，文本文件可在线编辑保存，图片可在线预览；手机内路径 <b>/root/share</b>（单个文件上限 32 MB，批量整批上限 64 MB）。</div>")
                .append("<a class=\"go\" href=\"/files/\">打开共享文件夹</a></div></div>");
        // 3.5.129：最近投屏卡片（同源持久化历史；lanportal 项可一键再投）
        sb.append(recentCastWidgetHtml());

        /* 3.5.146：maccms 网站守卫状态/一键修复/重建搜索索引/导出体检日志 */
        sb.append("<h2>maccms 网站守卫</h2><div class=\"card\"><div class=\"t\">网站守卫体检 <span class=\"pill\" id=\"mgPill\">读取中</span></div>")
                .append("<div class=\"s\" id=\"mgSum\">正在读取体检状态…</div>")
                .append("<div class=\"acts\"><button type=\"button\" class=\"sb restart\" id=\"mgHeal\">一键修复</button>")
                .append("<button type=\"button\" class=\"sb start\" id=\"mgRe\">重建搜索索引</button>")
                .append("<a class=\"sb log\" href=\"/api/maccms/guard/export\">导出体检日志</a></div>")
                .append("<div class=\"s\" id=\"mgMsg\" style=\"margin-top:8px\"></div></div>")
                .append("<script>(function(){var pill=document.getElementById('mgPill'),sum=document.getElementById('mgSum'),msg=document.getElementById('mgMsg');")
                .append("function esc(s){return String(s==null?'':s).replace(/[&<>]/g,function(c){return c==='&'?'&amp;':c==='<'?'&lt;':'&gt;';});}")
                .append("function render(j){if(!j||!j.ok){pill.textContent='未就绪';pill.className='pill off';sum.textContent='体检失败：'+(j&&j.error||'未知错误');return;}")
                .append("pill.textContent=(j.failCount>0?'发现 '+j.failCount+' 项异常':(j.skipCount>0?'部分待运行态':'全部通过'));")
                .append("pill.className='pill '+(j.failCount>0?'off':(j.skipCount>0?'hold':'on'));")
                .append("var t='状态：'+esc(j.state)+' · '+esc(j.summary)+' · 共 '+j.total+' 项体检（正常 '+j.okCount+' / 异常 '+j.failCount+' / 跳过 '+j.skipCount+'）';")
                .append("for(var i=0;i<(j.checks||[]).length;i++){var c=j.checks[i];t+='\\n'+(c.skip?'○':(c.ok?'✓':'✗'))+' '+esc(c.name)+'：'+esc(c.detail);}sum.textContent=t;}")
                .append("function load(){fetch('/api/maccms/guard',{cache:'no-store'}).then(function(r){return r.json()}).then(render).catch(function(e){render({ok:false,error:'无法读取：'+e});});}")
                .append("function act(a,btn){btn.disabled=true;msg.textContent=a==='reindex'?'正在重建搜索索引…':'正在执行一键修复…';")
                .append("fetch('/api/maccms/guard/action',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'action='+encodeURIComponent(a)})")
                .append(".then(function(r){return r.json()}).then(function(j){btn.disabled=false;msg.textContent=(j.ok?'✓ ':'⚠ ')+esc(j.message||'完成')+(j.elapsedMs!=null?'（耗时 '+j.elapsedMs+' ms）':'');if(j.status){render(j.status);}else{load();}})")
                .append(".catch(function(e){btn.disabled=false;msg.textContent='操作失败：'+e;});}")
                .append("var hb=document.getElementById('mgHeal'),rb=document.getElementById('mgRe');hb.onclick=function(){act('heal',hb)};rb.onclick=function(){act('reindex',rb)};load();})();</script>");

        sb.append("<h2>HTTPS 与证书</h2>");
        if (hp > 0) {
            String certSum = safe(h.certSummary(), "");
            sb.append("<div class=\"card certcard\"><div class=\"t\">HTTPS 入口已启用<span class=\"pill on\">加密</span></div>")
                    .append("<div class=\"s\">https://").append(esc(ip)).append(":").append(hp)
                    .append("/ · 与统一门户 8443 / 影视站 8444 / Caddy 8448 共用同一张本机自签证书。</div>");
            if (!certSum.isEmpty()) {
                sb.append("<div class=\"s\">").append(esc(certSum)).append("</div>");
            }
            sb.append("<div class=\"s\">首次打开 HTTPS 浏览器会提示「不安全」：点「高级 → 继续访问」即可；想彻底不再提示，下载 CA 证书并安装信任（Windows 双击安装到「受信任的根证书颁发机构」；macOS 钥匙串 → 始终信任；Android 设置 → 安全 → 加密与凭据 → 安装证书；iOS 安装描述文件后在 设置 → 通用 → 关于本机 → 证书信任设置 开启完全信任）。</div>")
                    .append("<div class=\"acts\"><a class=\"go\" href=\"/agentos-ca.crt\">下载 CA 证书（agentos-ca.crt）</a></div></div>");
        } else {
            sb.append("<div class=\"card certcard\"><div class=\"t\">HTTPS 未启动<span class=\"pill off\">未加密</span></div>")
                    .append("<div class=\"s\">")
                    .append(esc(safe(LanPortal.httpsError(), "证书未就绪")))
                    .append("。请在手机 App「概览 → 电脑访问」或「HTTPS 与证书」里开启自签证书后刷新本页；HTTP 入口仍可继续使用。</div></div>");
        }

        List<String[]> links = h.links();
        sb.append("<h2>手机上跑着的服务</h2>");
        if (links == null || links.isEmpty()) {
            sb.append("<div class=\"empty\">现在还没有在跑的服务。回到手机 App 启动服务后，刷新本页就能看到。</div>");
        } else {
            sb.append("<div class=\"grid\">");
            for (String[] l : links) {
                if (l == null || l.length < 2) continue;
                sb.append("<div class=\"card\"><div class=\"t\">").append(esc(l[0])).append("</div>");
                if (l.length > 2 && l[2] != null && !l[2].isEmpty()) {
                    sb.append("<div class=\"s\">").append(esc(l[2])).append("</div>");
                }
                sb.append("<div class=\"u\">").append(esc(l[1])).append("</div>")
                        .append("<a class=\"go\" href=\"").append(attr(l[1])).append("\" target=\"_blank\" rel=\"noopener\">打开服务</a></div>");
            }
            sb.append("</div>");
        }
        List<String[]> svcs = h.services();
        sb.append("<div class=\"sechead\"><h2>服务控制（电脑端直接启停）</h2><a class=\"seclink\" href=\"/services/logs\">查看日志总览 →</a></div>");
        if (svcs == null || svcs.isEmpty()) {
            sb.append("<div class=\"empty\">还没有登记服务。回到手机 App 安装模板或登记服务后，这里就会出现启停按钮。</div>");
        } else {
            sb.append("<div class=\"grid\">");
            for (String[] s : svcs) {
                if (s == null || s.length < 3) continue;
                String name = safe(s[0], "服务");
                String sp = safe(s[1], "");
                if (sp.isEmpty()) continue;
                boolean up = "1".equals(s[2]);
                boolean held = s.length > 3 && "1".equals(s[3]);
                String pill = up ? "运行中" : (held ? "手动暂停" : "已停止");
                String pillCls = up ? "on" : (held ? "hold" : "off");
                sb.append("<div class=\"card\" id=\"svc-").append(esc(sp)).append("\"><div class=\"t\">")
                        .append(esc(name)).append("<span class=\"pill ").append(pillCls).append("\">")
                        .append(pill).append("</span></div><div class=\"s\">端口 ").append(esc(sp)).append(" · ")
                        .append(up ? "端口正在监听" : (held ? "已手动暂停，守夜不会拉起" : "端口未监听"))
                        .append("</div><div class=\"acts\">");
                if (up) {
                    sb.append("<form method=\"post\" action=\"/services/control\" onsubmit=\"return svcSubmit(this, '')\">")
                            .append("<input type=\"hidden\" name=\"port\" value=\"").append(attr(sp)).append("\">")
                            .append("<input type=\"hidden\" name=\"action\" value=\"restart\">")
                            .append("<button class=\"sb restart\" type=\"submit\">重新启动</button></form>")
                            .append("<form method=\"post\" action=\"/services/control\" onsubmit=\"return svcSubmit(this, '确定停止 ")
                            .append(esc(jsStr(name))).append(" ？停止后守夜不会自动拉起，需要手动再启动。')\">")
                            .append("<input type=\"hidden\" name=\"port\" value=\"").append(attr(sp)).append("\">")
                            .append("<input type=\"hidden\" name=\"action\" value=\"stop\">")
                            .append("<button class=\"sb stop\" type=\"submit\">停止</button></form>");
                } else {
                    sb.append("<form method=\"post\" action=\"/services/control\" onsubmit=\"return svcSubmit(this, '')\">")
                            .append("<input type=\"hidden\" name=\"port\" value=\"").append(attr(sp)).append("\">")
                            .append("<input type=\"hidden\" name=\"action\" value=\"start\">")
                            .append("<button class=\"sb start\" type=\"submit\">启动</button></form>");
                }
                sb.append("<a class=\"sb log\" href=\"/services/log?port=").append(attr(urlEnc(sp))).append("\">查看日志</a>");
                sb.append("</div></div>");
            }
            sb.append("</div>");
        }
        sb.append("<div class=\"foot\">服务列表每次刷新实时探测（只列本机 127.0.0.1 在监听的端口）。<br>")
                .append("下方可直接启动 / 停止 / 重启手机上已登记的服务；电脑操作与手机 App 使用同一套启停逻辑。")
                .append("每张服务卡片可点「查看日志」看最后 300 行或下载日志尾部（512 KB），支持关键字筛选、错误/警告高亮与自动刷新；")
                .append("如服务本身有登录密码，请在手机 App 对应服务详情页查看；共享代理地址填到电脑系统代理或浏览器代理。</div>")
                .append("<script>function svcSubmit(f,ask){if(ask&&!confirm(ask))return false;var b=f.querySelector('button');if(b){b.disabled=true;b.textContent='处理中…';}return true;}</script>")
                .append("</div></body></html>");
        return sb.toString();
    }

    /** 3.5.129：「最近投屏」卡片（首页/共享预览页共用，数据来自服务端 /api/cast/history，支持再投/删除/清空）。 */
    private static String recentCastWidgetHtml() {
        StringBuilder sb = new StringBuilder(16384);
        sb.append("<style>")
                .append(".rc-card{background:#fff;border:1px solid #e3e8f2;border-radius:18px;padding:16px 17px;margin-top:14px;box-shadow:0 8px 24px rgba(20,35,70,.08)}")
                .append(".rc-head{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.rc-head b{font-size:15.5px}.rc-meta{color:#657086;font-size:12.5px;flex:1 1 auto}")
                .append(".rc-btn{display:inline-flex;align-items:center;justify-content:center;min-height:36px;background:#2456d6;color:#fff;border:0;border-radius:11px;padding:7px 13px;font-size:12.5px;font-weight:600;cursor:pointer;text-decoration:none}")
                .append(".rc-btn.gray{background:#5b6478}.rc-btn.danger{background:#d64545}.rc-btn[disabled]{opacity:.55;cursor:default}")
                .append(".rc-row{border-top:1px solid #eef2f8;padding:12px 0 4px;display:flex;flex-direction:column;gap:6px}")
                .append(".rc-row:first-child{border-top:0}.rc-title{font-size:14px;font-weight:700;word-break:break-all;display:flex;align-items:center;gap:6px;flex-wrap:wrap}")
                .append(".rc-badge{border-radius:999px;padding:1px 8px;font-size:11.5px;font-weight:600}")
                .append(".rc-badge.completed{background:#e7f7ed;color:#16733c}.rc-badge.stopped{background:#eef2f8;color:#475569}.rc-badge.playing{background:#e0ecff;color:#1d4ed8}.rc-badge.failed{background:#fdeaea;color:#b53535}.rc-badge.interrupted{background:#fff4df;color:#9a6200}.rc-badge.low_battery{background:#fff4df;color:#9a6200}")
                .append(".rc-sub{color:#657086;font-size:12.5px;line-height:1.55;word-break:break-all}.rc-reason{color:#b53535;font-size:12px;line-height:1.5;word-break:break-all}")
                .append(".rc-acts{display:flex;gap:7px;flex-wrap:wrap;margin-top:4px}.rc-empty{display:none;color:#8791a5;font-size:13px;padding:10px 0}.rc-empty.show{display:block}")
                .append(".rc-msg{margin-top:8px;font-size:13px;color:#2456d6;line-height:1.55;min-height:0;word-break:break-all}.rc-msg.err{color:#c62828}")
                .append(".rc-del{background:transparent;color:#8791a5;border:1px solid #d9e1ef;border-radius:10px;padding:6px 11px;font-size:12px;min-height:36px;cursor:pointer}")
                .append(".rc-modal{position:fixed;inset:0;background:rgba(15,23,42,.55);display:none;align-items:center;justify-content:center;z-index:9999;padding:16px}.rc-modal.show{display:flex}")
                .append(".rc-modal-box{background:#fff;color:#1f2937;border-radius:18px;max-width:430px;width:100%;max-height:82vh;overflow:auto;padding:18px;box-shadow:0 18px 48px rgba(0,0,0,.28)}")
                .append(".rc-modal-box h3{margin:0 0 8px;font-size:16px;word-break:break-all}.rc-modal-note{font-size:13px;color:#657086;line-height:1.6;margin:6px 0;white-space:pre-line;word-break:break-all}")
                .append(".rc-modal-sel{width:100%;min-height:42px;border:1px solid #cfd8e8;border-radius:11px;padding:8px;font-size:13.5px;margin:10px 0;background:#fff;color:#1f2937}")
                .append(".rc-modal-acts{display:flex;gap:8px;justify-content:flex-end;flex-wrap:wrap;margin-top:12px}")
                .append("@media (prefers-color-scheme:dark){.rc-card{background:#131a24;border-color:#263140;box-shadow:0 8px 24px rgba(0,0,0,.35)}.rc-row{border-color:#263140}.rc-sub,.rc-meta,.rc-empty{color:#95a3b8}.rc-btn.gray{background:#334155}.rc-del{color:#95a3b8;border-color:#334155}.rc-badge.stopped{background:#334155;color:#cbd5e1}.rc-badge.playing{background:#1e3a8a;color:#bfdbfe}.rc-modal-box{background:#131a24;color:#e2e8f0}.rc-modal-note{color:#95a3b8}.rc-modal-sel{background:#0f172a;color:#e2e8f0;border-color:#334155}}")
                .append("</style>");
        sb.append("<div class=\"rc-card\" id=\"recentCastCard\" data-limit=\"30\">")
                .append("<div class=\"rc-head\"><b>最近投屏</b><span class=\"rc-meta\" id=\"recentCastMeta\">最多保留 30 条</span><button type=\"button\" class=\"rc-btn gray\" id=\"recentCastClear\">清空记录</button></div>")
                .append("<div id=\"recentCastList\"></div>")
                .append("<div class=\"rc-empty\" id=\"recentCastEmpty\">暂无投屏记录</div>")
                .append("<div class=\"rc-msg\" id=\"recentCastMsg\"></div></div>")
                .append("<div class=\"rc-modal\" id=\"rcSwitchModal\"><div class=\"rc-modal-box\">")
                .append("<h3 id=\"rcSwitchTitle\">换设备续播</h3>")
                .append("<div class=\"rc-modal-note\" id=\"rcSwitchInfo\"></div>")
                .append("<select class=\"rc-modal-sel\" id=\"rcSwitchSel\"></select>")
                .append("<div class=\"rc-modal-note\" id=\"rcSwitchNote\"></div>")
                .append("<div class=\"rc-modal-acts\"><button type=\"button\" class=\"rc-btn gray\" id=\"rcSwitchCancel\">取消</button>")
                .append("<button type=\"button\" class=\"rc-btn\" id=\"rcSwitchGo\">开始续播</button></div>")
                .append("</div></div>");
        sb.append("<script>(function(){")
                .append("var listEl=document.getElementById('recentCastList'),emptyEl=document.getElementById('recentCastEmpty'),metaEl=document.getElementById('recentCastMeta'),clearEl=document.getElementById('recentCastClear'),msgEl=document.getElementById('recentCastMsg');if(!listEl)return;")
                .append("var rows=[],busy=false;function el(tag,cls,txt){var e=document.createElement(tag);if(cls)e.className=cls;if(txt!=null)e.textContent=txt;return e;}function show(m,err){if(!msgEl)return;msgEl.textContent=m||'';msgEl.className='rc-msg'+(err?' err':'');}")
                .append("function fmtTime(ms){try{var d=new Date(ms),z=function(n){return n<10?'0'+n:''+n;};return (d.getMonth()+1)+'-'+z(d.getDate())+' '+z(d.getHours())+':'+z(d.getMinutes());}catch(e){return '';}}")
                .append("function fmtDur(ms){ms=Math.max(0,Math.floor(ms||0));var s=Math.floor(ms/1000),h=Math.floor(s/3600),m=Math.floor((s%3600)/60),ss=s%60;return (h?h+':':'')+m+':'+(ss<10?'0'+ss:''+ss);}")
                .append("function badge(res,label){var cls='rc-badge '+String(res||'stopped');return el('span',cls,label||'已停止');}")
                .append("function render(data){rows=(data&&data.items)||[];listEl.innerHTML='';if(metaEl)metaEl.textContent=(rows.length?('共 '+(data.total||rows.length)+' 条 · '):'')+'最多保留 30 条';if(emptyEl)emptyEl.className=rows.length?'rc-empty':'rc-empty show';if(clearEl)clearEl.disabled=!rows.length;")
                .append("for(var i=0;i<rows.length;i++){(function(it){var row=el('div','rc-row');row.setAttribute('data-id',it.id||'');row.setAttribute('data-source',it.source||'');row.setAttribute('data-result',it.result||'');")
                .append("var tl=el('div','rc-title');tl.appendChild(el('span','',''+(it.title||it.path||'未命名内容')));tl.appendChild(badge(it.result,it.resultLabel));row.appendChild(tl);")
                .append("var sub=el('div','rc-sub');sub.textContent=(it.sourceLabel||'其他')+' · '+((it.deviceName||'未知设备'))+(it.deviceIp?'（'+it.deviceIp+'）':'')+' · '+(it.startAt?fmtTime(it.startAt):'时间未知')+' · 时长 '+fmtDur(it.durationMs)+(it.path?' · '+it.path:'');row.appendChild(sub);")
                .append("var res=Number(it.resumeMs||0);var isA=(it.kind==='audio'||it.isAudio);if(it.resumeable&&res>0){var rs=el('div','rc-sub',(it.resumeText||((isA?'上次听到 ':'上次看到 ')+fmtDur(res)+(isA?' · 接着听 / 从头播放':''))));row.appendChild(rs);}")
                .append("if(it.reason&&it.result!=='completed'&&it.result!=='stopped'){row.appendChild(el('div','rc-reason','原因：'+it.reason));}")
                .append("if(it.pageUrl){var pu=el('div','rc-sub','页面：'+it.pageUrl);row.appendChild(pu);}")
                .append("var acts=el('div','rc-acts');")
                .append("if(it.source==='lanportal'&&it.path){var res=Number(it.resumeMs||0);var isA=(it.kind==='audio'||it.isAudio);var canResume=it.resumeable&&res>0&&it.exists;if(!it.exists){var miss=el('span','rc-sub','文件已删除');acts.appendChild(miss);}if(canResume){var rb=el('button','rc-btn',isA?'接着听':'接着看');rb.type='button';rb.onclick=function(){replay(it,false);};acts.appendChild(rb);var ob=el('button','rc-btn gray','从头播放');ob.type='button';ob.onclick=function(){replay(it,true);};acts.appendChild(ob);}else{var rb2=el('button','rc-btn'+(it.exists?'':' gray'),'再投');rb2.type='button';rb2.onclick=function(){replay(it,true);};acts.appendChild(rb2);}}")
                .append("if(it.source==='maccms'&&it.pageUrl&&/^https?:\\/\\//i.test(it.pageUrl)){var a=el('a','rc-btn gray','打开页面');a.href=it.pageUrl;a.target='_blank';a.rel='noopener';acts.appendChild(a);}")
                .append("if(it.switchable){var swb=el('button','rc-btn gray','换设备续播');swb.type='button';swb.onclick=function(){openSwitch(it);};acts.appendChild(swb);}")
                .append("var db=el('button','rc-del','删除');db.type='button';db.setAttribute('data-del',it.id||'');db.onclick=function(){del(it);};acts.appendChild(db);row.appendChild(acts);listEl.appendChild(row);})(rows[i]);}}")
                .append("async function load(){try{var r=await fetch('/api/cast/history?limit=30',{cache:'no-store'});var j=await r.json();if(!j||!j.ok){show((j&&j.error)||'读取投屏历史失败',true);return;}render(j);}catch(e){show('无法连接内网服务台，读取投屏历史失败',true);}}")
                .append("async function replay(it,fromStart){if(busy)return;if(!it||!it.path){show('缺少共享文件路径，无法再投',true);return;}if(!it.exists){show('共享文件已不存在（可能已被删除或移动），无法再投：'+(it.path||''),true);return;}busy=true;show('正在检查共享文件和投屏设备…');try{var dr=await fetch('/api/cast/devices?refresh=1&probe=1',{cache:'no-store'});var dj=await dr.json();if(!dj||!dj.ok){busy=false;show((dj&&dj.error)||'读取投屏设备失败，无法再投',true);return;}var ds=dj.devices||[],dev=null;for(var i=0;i<ds.length;i++){if(it.udn&&ds[i].udn===it.udn){dev=ds[i];break;}}if(!dev&&it.deviceName){for(var k=0;k<ds.length;k++){if(ds[k].displayName===it.deviceName||ds[k].name===it.deviceName||ds[k].alias===it.deviceName){dev=ds[k];break;}}}if(!dev){busy=false;show('未找到上次投屏设备「'+(it.deviceName||'未知设备')+'」，请确认设备已开机并与手机在同一 Wi-Fi，或重新搜索设备后再试。',true);return;}if(dev.online===false){busy=false;show('上次投屏设备「'+(dev.displayName||dev.name||it.deviceName||'未知设备')+'」当前离线，请检查电视/接收端电源和网络后再试。',true);return;}var res=Number(it.resumeMs||0);var resumeMs=(fromStart||!it.resumeable||res<=0)?0:res;var isA=(it.kind==='audio'||it.isAudio);var body='path='+encodeURIComponent(it.path)+'&udn='+encodeURIComponent(dev.udn)+'&startMs='+encodeURIComponent(String(resumeMs))+'&playlistIndex=';var q=(isA&&Array.isArray(it.queue))?it.queue:[];var qi=q.indexOf(it.path);if(q.length&&qi>=0){var md=it.playMode||'seq';var nr='';if(q.length>1){if(md==='one')nr=it.path;else if(md==='seq'||md==='list')nr=q[(qi+1)%q.length];else nr=q[Math.floor(Math.random()*q.length)];if(nr===it.path)nr='';}body+=encodeURIComponent(String(qi))+'&playlist='+encodeURIComponent(q.join('\\n'))+'&mode='+encodeURIComponent(md)+'&nextRel='+encodeURIComponent(nr);}else{body+='-1';}body+='&subtitle='+encodeURIComponent(subSelVal());var sr=await fetch('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});var sj=await sr.json();busy=false;if(!sj||!sj.ok){show(((sj&&sj.error)||'重新投屏失败，请稍后重试')+(sj&&sj.failureAdvice?('。'+sj.failureAdvice):''),true);return;}var resumeTxt=(sj.resumedFromMs>0&&!sj.startMsIgnored)?(' · 已从 '+fmtDur(sj.resumedFromMs)+(isA?' 接着听':' 继续')):'';if(sj.startMsIgnored&&sj.startMsNote)resumeTxt+=' · '+sj.startMsNote;show('已重新投屏到 '+(sj.device||'电视')+(sj.deviceIp?'（'+sj.deviceIp+'）':'')+' · '+(sj.filename||it.title||it.path)+resumeTxt);}catch(e){busy=false;show('无法连接内网服务台，重新投屏失败',true);}}")
                .append("var swModal=document.getElementById('rcSwitchModal'),swTitle=document.getElementById('rcSwitchTitle'),swInfo=document.getElementById('rcSwitchInfo'),swSel=document.getElementById('rcSwitchSel'),swNote=document.getElementById('rcSwitchNote'),swGo=document.getElementById('rcSwitchGo'),swCancel=document.getElementById('rcSwitchCancel');var swCurrent=null,swCand=[],swBusy=false;")
                .append("function closeSwitch(){if(swBusy)return;if(swModal)swModal.classList.remove('show');swCurrent=null;swCand=[];}")
                .append("function openSwitch(it){if(!it||!it.id)return;swCurrent=it;swCand=[];swBusy=false;swTitle.textContent='换设备续播 · '+(it.title||it.path||'未命名内容');swInfo.textContent='正在搜索其他在线的投屏接收端…';swNote.textContent='';swSel.innerHTML='';swSel.style.display='none';swGo.style.display='none';swGo.disabled=true;swModal.classList.add('show');loadSwitch();}")
                .append("async function loadSwitch(){if(!swCurrent)return;var cur=swCurrent;swNote.textContent='正在搜索…';swGo.style.display='none';swGo.disabled=true;swSel.style.display='none';try{var r=await fetch('/api/cast/history/switch/candidates?id='+encodeURIComponent(cur.id),{cache:'no-store'});var j=await r.json();if(!swCurrent||swCurrent!==cur)return;if(!j||!j.ok){swNote.textContent=(j&&j.error)||'读取在线接收端失败，请稍后重试';return;}swCand=j.candidates||[];if(!j.eligible){swInfo.textContent='历史：'+(j.title||cur.title||'');swNote.textContent=j.ineligibleReason||'该历史记录不可换设备续播';return;}var lines=[];lines.push('原设备：'+(j.originalNote||j.originalName||'未知设备'));var rr=Number(j.resumeMs||0);if(rr>0){lines.push('续播位置：'+fmtDur(rr));}else{lines.push('续播位置：从头播放'+(j.resumeNote?('（'+j.resumeNote+'）'):''));}if(Number(j.queueLength||0)>1){lines.push('播放队列：共 '+j.queueLength+' 项'+(j.nextRel?('，下一项 '+j.nextRel):''));}lines.push('自动连播：'+(j.autoNextEnabled?'开启':'关闭'));lines.push('切换后将以静音 / 音量 0 起播，避免突然出声');swInfo.textContent=lines.join('\\n');if(!swCand.length){swNote.textContent=j.message||'当前没有其他在线的 DLNA 接收端，请检查设备电源和 Wi-Fi 后再试';return;}swSel.innerHTML='';for(var i=0;i<swCand.length;i++){var c=swCand[i]||{};var o=document.createElement('option');o.value=c.udn||'';o.textContent=(c.favorite?'★ 收藏 · ':'')+(c.name||c.ip||c.udn||'未知设备')+(c.ip?('（'+c.ip+'）'):'')+(c.manual?' · 手动':'')+(c.latencyMs>0?' · '+c.latencyMs+' ms':'')+(c.failureTag?' · '+c.failureTag:'');swSel.appendChild(o);}swSel.style.display='block';swGo.style.display='inline-flex';swGo.disabled=false;swNote.textContent='请选择一个在线接收端开始续播';}catch(e){swNote.textContent='无法连接内网服务台，读取在线接收端失败，请稍后重试';}}")
                .append("async function startSwitch(){if(swBusy||!swCurrent)return;var udn=swSel.value;if(!udn){swNote.textContent='请先选择要切换到的接收端';return;}var sel=swSel.options[swSel.selectedIndex];var nm=sel?sel.textContent.split('（')[0]:'新接收端';swBusy=true;swGo.disabled=true;swNote.textContent='正在切换到 '+nm+' 续播…';try{var r=await fetch('/api/cast/history/switch',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'id='+encodeURIComponent(swCurrent.id)+'&udn='+encodeURIComponent(udn)});var j=await r.json();if(!j||!j.ok){swBusy=false;swGo.disabled=false;swNote.textContent=((j&&j.error)||'历史续播失败，原历史记录已保留，请稍后重试')+(j&&j.failureAdvice?('\\n'+j.failureAdvice):'');return;}var msg=j.message||('正在切换到 '+nm+' 续播…');swBusy=false;swModal.classList.remove('show');swCurrent=null;show(msg);setTimeout(load,1200);setTimeout(load,2600);}catch(e){swBusy=false;swGo.disabled=false;swNote.textContent='无法连接内网服务台，历史续播失败，原历史记录已保留';}}")
                .append("if(swCancel)swCancel.onclick=closeSwitch;if(swGo)swGo.onclick=startSwitch;if(swModal)swModal.addEventListener('click',function(e){if(e.target===swModal)closeSwitch();});")
                .append("async function del(it){if(!it||!it.id)return;try{var r=await fetch('/api/cast/history/delete',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'id='+encodeURIComponent(it.id)});var j=await r.json();if(!j||!j.ok){show((j&&j.error)||'删除投屏历史失败',true);return;}show('已删除 1 条投屏记录');await load();}catch(e){show('无法连接内网服务台，删除投屏历史失败',true);}}")
                .append("if(clearEl)clearEl.onclick=async function(){if(!rows.length){show('暂无投屏记录');return;}if(!confirm('确定清空全部投屏历史记录？'))return;try{var r=await fetch('/api/cast/history/clear',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});var j=await r.json();if(!j||!j.ok){show((j&&j.error)||'清空投屏历史失败',true);return;}show('已清空全部投屏历史');await load();}catch(e){show('无法连接内网服务台，清空投屏历史失败',true);}};")
                .append("window.agentosCastHistory={load:load,rows:function(){return rows;}};load();setInterval(function(){if(!busy&&!document.hidden)load();},10000);")
                .append("})();</script>");
        return sb.toString();
    }

    private static String statusJson(Host h) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("device", safe(h.deviceName(), ""));
            o.put("ip", safe(h.ip(), ""));
            o.put("port", port);
            o.put("httpsPort", httpsPort());
            o.put("httpsAvailable", httpsPort() > 0);
            o.put("httpsError", safe(httpsError(), ""));
            o.put("certSummary", safe(h.certSummary(), ""));
            o.put("sharePath", "/root/share");
            org.json.JSONArray arr = new org.json.JSONArray();
            List<String[]> links = h.links();
            if (links != null) {
                for (String[] l : links) {
                    if (l == null || l.length < 2) continue;
                    org.json.JSONObject x = new org.json.JSONObject();
                    x.put("title", l[0]);
                    x.put("url", l[1]);
                    if (l.length > 2) x.put("note", l[2] == null ? "" : l[2]);
                    arr.put(x);
                }
            }
            o.put("links", arr);
            org.json.JSONArray sarr = new org.json.JSONArray();
            List<String[]> svcs = h.services();
            if (svcs != null) {
                for (String[] s : svcs) {
                    if (s == null || s.length < 3) continue;
                    org.json.JSONObject x = new org.json.JSONObject();
                    x.put("name", safe(s[0], ""));
                    x.put("port", safe(s[1], ""));
                    x.put("running", "1".equals(s[2]));
                    x.put("held", s.length > 3 && "1".equals(s[3]));
                    sarr.put(x);
                }
            }
            o.put("services", sarr);
            return o.toString();
        } catch (Throwable e) {
            return "{\"error\":\"json\"}";
        }
    }

    private static void sendJson(OutputStream out, String json) throws IOException {
        send(out, 200, "OK", "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8), "");
    }

    private static void handleServiceControl(InputStream in, OutputStream out, Host h,
                                             Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String sp = form.get("port");
        String action = form.get("action");
        sp = sp == null ? "" : sp.trim();
        action = action == null ? "" : action.trim();
        if (sp.isEmpty() || !sp.matches("[0-9]{1,5}")) {
            sendText(out, 400, "Bad Request", "端口参数不对");
            return;
        }
        if (!"start".equals(action) && !"stop".equals(action) && !"restart".equals(action)) {
            sendText(out, 400, "Bad Request", "不支持的动作：" + action);
            return;
        }
        boolean known = false;
        List<String[]> svcs = h.services();
        if (svcs != null) {
            for (String[] s : svcs) {
                if (s != null && s.length >= 2 && sp.equals(s[1])) {
                    known = true;
                    break;
                }
            }
        }
        if (!known) {
            sendText(out, 404, "Not Found", "手机上没有登记端口 " + sp + " 的服务");
            return;
        }
        final String actName = "start".equals(action) ? "启动" : ("stop".equals(action) ? "停止" : "重启");
        final CountDownLatch latch = new CountDownLatch(1);
        final String[] res = new String[2];
        boolean got = false;
        try {
            h.controlService(sp, action, (ok, msg) -> {
                res[0] = ok ? "1" : "0";
                res[1] = msg == null ? "" : msg;
                latch.countDown();
            });
            got = latch.await(25, TimeUnit.SECONDS);
        } catch (Throwable e) {
            got = false;
        }
        String msg;
        if (!got) {
            msg = "已提交" + actName + "请求，请稍后刷新查看状态";
        } else {
            msg = res[1] == null ? "" : res[1].trim();
            if (msg.isEmpty()) msg = "1".equals(res[0]) ? ("已" + actName) : (actName + "失败");
        }
        String back = form.get("back");
        if (back != null && "logs".equals(back.trim())) {
            sendRedirect(out, "/services/logs?msg=" + urlEnc(msg) + "#svc-" + sp);
        } else {
            sendRedirect(out, "/?msg=" + urlEnc(msg) + "#svc-" + sp);
        }
    }

    /** 3.5.38：全部已登记服务的日志总览（大小、更新时间、错误/警告统计、最近一行）；3.5.39 卡片直接启停；3.5.40 状态筛选、搜索与自动刷新 */
    private static void handleServiceLogs(OutputStream out, Host h, String method, String query) throws IOException {
        Map<String, String> q = parseUrlEncoded(query);
        String flash = q.get("msg");
        String f = q.get("f");
        f = f == null ? "all" : f.trim();
        if (!"err".equals(f) && !"warn".equals(f) && !"stop".equals(f) && !"up".equals(f)) f = "all";
        String kw = q.get("q");
        kw = kw == null ? "" : kw.trim();
        if (kw.length() > 80) kw = kw.substring(0, 80);
        boolean auto = "1".equals(q.get("auto"));
        String kwLower = kw.toLowerCase(Locale.ROOT);
        List<String[]> svcs = h.services();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
        String ip = safe(h.ip(), "手机IP");
        int total = 0, withLog = 0, errTotal = 0, warnTotal = 0, offTotal = 0;
        int errSvc = 0, warnSvc = 0, stopSvc = 0, upSvc = 0, shown = 0;
        StringBuilder cards = new StringBuilder();
        if (svcs != null) {
            for (String[] s : svcs) {
                if (s == null || s.length < 3) continue;
                String name = safe(s[0], "服务");
                String sp = safe(s[1], "");
                if (sp.isEmpty()) continue;
                total++;
                boolean up = "1".equals(s[2]);
                boolean held = s.length > 3 && "1".equals(s[3]);
                String pill = up ? "运行中" : (held ? "手动暂停" : "已停止");
                String pillCls = up ? "on" : (held ? "hold" : "off");
                File log = h.serviceLog(sp);
                boolean exists = log != null && log.isFile();
                long size = exists ? log.length() : 0;
                long mtime = exists ? log.lastModified() : 0;
                int err = 0, warn = 0, lineCount = 0;
                String lastLine = "";
                if (exists && size > 0) {
                    byte[] raw = readTail(log, 64 * 1024);
                    String t = new String(raw, StandardCharsets.UTF_8);
                    if (!t.isEmpty()) {
                        String[] all = t.split("\n", -1);
                        int start = Math.max(0, all.length - MAX_LOG_LINES);
                        for (int i = start; i < all.length; i++) {
                            String ln = all[i];
                            if (ln.endsWith("\r")) ln = ln.substring(0, ln.length() - 1);
                            lineCount++;
                            int lv = logLevel(ln);
                            if (lv == 2) err++;
                            else if (lv == 1) warn++;
                            if (!ln.trim().isEmpty()) lastLine = ln;
                        }
                    }
                }
                if (exists) withLog++;
                errTotal += err;
                warnTotal += warn;
                if (!up && !held) offTotal++;
                if (err > 0) errSvc++;
                if (warn > 0) warnSvc++;
                if (!up) stopSvc++; else upSvc++;
                boolean match;
                if ("err".equals(f)) match = err > 0;
                else if ("warn".equals(f)) match = warn > 0;
                else if ("stop".equals(f)) match = !up;
                else if ("up".equals(f)) match = up;
                else match = true;
                if (match && !kwLower.isEmpty()) {
                    match = name.toLowerCase(Locale.ROOT).contains(kwLower)
                            || sp.toLowerCase(Locale.ROOT).contains(kwLower)
                            || lastLine.toLowerCase(Locale.ROOT).contains(kwLower);
                }
                if (!match) continue;
                shown++;
                String cardCls = err > 0 ? "logcard bad" : ((!up && !held) ? "logcard stopcard" : "logcard");
                cards.append("<div class=\"card ").append(cardCls).append("\" id=\"svc-").append(esc(sp)).append("\"><div class=\"t\">")
                        .append(esc(name)).append("<span class=\"pill ").append(pillCls).append("\">").append(pill).append("</span>")
                        .append("<span class=\"port\">端口 ").append(esc(sp)).append("</span></div>");
                if (exists) {
                    String mt = mtime > 0 ? new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(mtime)) : "未知";
                    cards.append("<div class=\"s\">日志 ").append(esc(humanSize(size))).append(" · 更新于 ").append(mt)
                            .append(" · 统计尾部 ").append(lineCount).append(" 行</div>");
                    if (size == 0) cards.append("<div class=\"s\">日志文件为空，服务启动后可能还没有输出。</div>");
                } else {
                    cards.append("<div class=\"s\">暂无日志文件（服务可能从未启动过）</div>");
                }
                if (err > 0 || warn > 0) {
                    cards.append("<div class=\"s\">");
                    if (err > 0) cards.append("<span class=\"cnt err\">错误/异常 ").append(err).append("</span>");
                    if (warn > 0) cards.append("<span class=\"cnt warn\">警告 ").append(warn).append("</span>");
                    cards.append("</div>");
                }
                if (!lastLine.isEmpty()) {
                    String show = lastLine.length() > 150 ? lastLine.substring(0, 150) + "…" : lastLine;
                    cards.append("<div class=\"last\">最近一行：<code>").append(esc(show)).append("</code></div>");
                }
                cards.append("<div class=\"acts\"><a class=\"btn primary\" href=\"").append(attr(logUrl(sp, "", false, false))).append("\">查看日志</a>");
                if (exists) cards.append("<a class=\"btn\" href=\"").append(attr(logUrl(sp, "", false, true))).append("\">下载日志</a>");
                cards.append("<form class=\"inline\" method=\"post\" action=\"/services/control\" onsubmit=\"return svcSubmit(this, '')\">")
                        .append("<input type=\"hidden\" name=\"port\" value=\"").append(attr(sp)).append("\">")
                        .append("<input type=\"hidden\" name=\"back\" value=\"logs\">")
                        .append("<input type=\"hidden\" name=\"action\" value=\"").append(up ? "restart" : "start").append("\">")
                        .append("<button class=\"btn ").append(up ? "restart" : "start").append("\" type=\"submit\">")
                        .append(up ? "重启服务" : "启动服务").append("</button></form>");
                cards.append("</div></div>");
            }
        }
        StringBuilder sb = new StringBuilder(16384);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>服务日志总览 · Debian 环境</title><style>")
                .append("*{box-sizing:border-box}body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:960px;margin:0 auto;padding:26px 18px 40px}")
                .append(".hero{background:linear-gradient(135deg,#2456d6,#5b3fd6);color:#fff;border-radius:18px;padding:22px 24px;box-shadow:0 10px 30px rgba(36,86,214,.18)}")
                .append(".hero h1{margin:0 0 6px;font-size:22px}.hero p{margin:4px 0;opacity:.92;font-size:13.5px;word-break:break-all}")
                .append(".pill{display:inline-block;border-radius:999px;padding:2px 8px;font-size:11.5px;font-weight:600;vertical-align:middle;margin-left:6px}")
                .append(".pill.on{background:#e7f7ed;color:#16733c}.pill.off{background:#fdeaea;color:#b53535}.pill.hold{background:#fff4df;color:#9a6200}")
                .append(".hero .pill.on{background:rgba(255,255,255,.2);color:#fff}")
                .append(".toolbar{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin:16px 0 8px}")
                .append(".btn{display:inline-block;border-radius:9px;padding:8px 13px;font-size:13px;text-decoration:none;background:#fff;color:#1b2330;border:1px solid #d5dcea;font-family:inherit;cursor:pointer}")
                .append(".btn.primary{background:#2456d6;color:#fff;border-color:#2456d6}.btn.restart{background:#2456d6;color:#fff;border-color:#2456d6}.btn.start{background:#19934f;color:#fff;border-color:#19934f}.btn.ghost{background:transparent}.btn.on{background:#e7f7ed;color:#16733c;border-color:#9ed9b5;font-weight:600}")
                .append("form.inline{display:inline;margin:0}")
                .append(".banner{background:#e9f8ef;border:1px solid #bfe3cc;color:#166534;border-radius:12px;padding:11px 14px;margin:10px 0 4px;font-size:13.5px;line-height:1.5;word-break:break-all}")
                .append(".meta{color:#657086;font-size:12.5px;margin:8px 0}")
                .append(".cnt{display:inline-block;border-radius:999px;padding:1px 7px;font-size:11.5px;font-weight:600;margin-left:4px}")
                .append(".cnt.err{background:#fdeaea;color:#b53535}.cnt.warn{background:#fff4df;color:#9a6200}.cnt.off{background:#fdeaea;color:#b53535}.cnt.match{background:#e8efff;color:#2456d6}")
                .append(".filters{display:flex;gap:7px;flex-wrap:wrap;align-items:center;margin:10px 0 6px}")
                .append(".fpill{display:inline-block;border-radius:999px;padding:6px 11px;font-size:12.5px;text-decoration:none;background:#fff;color:#1b2330;border:1px solid #d5dcea}")
                .append(".fpill.on{background:#2456d6;color:#fff;border-color:#2456d6;font-weight:600}")
                .append(".search{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin:6px 0 2px}")
                .append(".search input[type=text]{border:1px solid #d5dcea;border-radius:9px;padding:8px 10px;font-size:13px;min-width:240px;background:#fff;color:#1b2330}")
                .append(".hint{margin-top:4px;color:#8791a5;font-size:12px;line-height:1.6}")
                .append(".grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(300px,1fr));gap:12px;margin-top:14px}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:14px 15px;display:flex;flex-direction:column;gap:7px;box-shadow:0 2px 10px rgba(20,35,70,.04)}")
                .append(".card.bad{border-color:#f0b4b4;background:#fffafa}.card.stopcard{border-color:#f1d58a;background:#fffdf5}")
                .append(".card .t{font-weight:700;font-size:15px}.port{font-size:12px;color:#657086;font-weight:500;margin-left:6px}")
                .append(".card .s{color:#657086;font-size:12.5px;line-height:1.5;word-break:break-all}")
                .append(".last{font-size:12px;color:#657086;background:#f7f8fc;border-radius:8px;padding:6px 8px;line-height:1.5;word-break:break-all}")
                .append(".last code{font-family:ui-monospace,Consolas,\"SFMono-Regular\",monospace;color:#1b2330;font-size:11.5px}")
                .append(".acts{display:flex;gap:8px;flex-wrap:wrap;margin-top:2px}")
                .append(".empty{background:#fff;border:1px dashed #cfd7e6;border-radius:14px;padding:18px;color:#657086;font-size:13px;line-height:1.7}")
                .append(".foot{margin-top:18px;color:#8791a5;font-size:12px;line-height:1.7}")
                .append("</style></head><body><div class=\"wrap\"><div class=\"hero\"><h1>服务日志总览<span class=\"pill on\">")
                .append(total).append(" 个服务</span></h1><p>手机 IP ").append(esc(ip)).append(" · 刷新于 ").append(now)
                .append(" · 可筛选 / 搜索 / 自动刷新，卡片上直接启动或重启服务</p></div>");
        sb.append("<div class=\"toolbar\"><a class=\"btn primary\" href=\"").append(attr(logsUrl(f, kw, auto))).append("\">刷新总览</a>")
                .append("<a class=\"btn").append(auto ? " on" : "").append("\" href=\"")
                .append(attr(logsUrl(f, kw, !auto))).append("\">").append(auto ? "自动刷新：开（5 秒）" : "自动刷新：关").append("</a>")
                .append("<a class=\"btn ghost\" href=\"/\">← 返回内网服务台</a></div>");
        if (flash != null && !flash.trim().isEmpty()) {
            sb.append("<div class=\"banner\">✓ ").append(esc(flash.trim())).append("</div>");
        }
        sb.append("<div class=\"meta\">共 ").append(total).append(" 个已登记服务 · ").append(withLog)
                .append(" 个已有日志文件<span class=\"cnt err\">错误/异常 ").append(errTotal).append("</span>")
                .append("<span class=\"cnt warn\">警告 ").append(warnTotal).append("</span>")
                .append(offTotal > 0 ? "<span class=\"cnt off\">已停止 " + offTotal + "</span>" : "");
        if (!"all".equals(f) || !kw.isEmpty()) sb.append("<span class=\"cnt match\">显示 ").append(shown).append(" / ").append(total).append("</span>");
        sb.append("</div>");
        sb.append("<div class=\"filters\">");
        appendFilterPill(sb, "all", "全部", total, f, kw, auto);
        appendFilterPill(sb, "err", "有错误", errSvc, f, kw, auto);
        appendFilterPill(sb, "warn", "有警告", warnSvc, f, kw, auto);
        appendFilterPill(sb, "stop", "未运行", stopSvc, f, kw, auto);
        appendFilterPill(sb, "up", "运行中", upSvc, f, kw, auto);
        sb.append("</div><form class=\"search\" method=\"get\" action=\"/services/logs\"><input type=\"hidden\" name=\"f\" value=\"")
                .append(attr(f)).append("\">");
        if (auto) sb.append("<input type=\"hidden\" name=\"auto\" value=\"1\">");
        sb.append("<input type=\"text\" name=\"q\" value=\"").append(attr(kw))
                .append("\" placeholder=\"搜索服务名 / 端口 / 最近一行\" maxlength=\"80\"><button class=\"btn\" type=\"submit\">搜索</button></form>");
        if (!"all".equals(f) || !kw.isEmpty()) {
            sb.append("<div class=\"toolbar\" style=\"margin-top:6px\"><a class=\"btn ghost\" href=\"")
                    .append(attr(logsUrl("all", "", auto))).append("\">清除筛选</a></div>");
        }
        sb.append("<div class=\"meta\" style=\"margin-top:4px\">").append(auto ? "自动刷新已开启：每 5 秒刷新一次并保留筛选与滚动位置。" : "当前筛选：")
                .append("每个服务统计日志最后 64 KB 内的最后 ").append(MAX_LOG_LINES).append(" 行；红旗有错误，黄框未运行。</div>");
        if (total == 0) {
            sb.append("<div class=\"empty\" style=\"margin-top:14px\">还没有登记服务。回到手机 App 安装模板或登记服务后，这里会汇总每个服务的日志状态。</div>");
        } else if (shown == 0) {
            sb.append("<div class=\"empty\" style=\"margin-top:14px\">没有符合当前筛选条件的服务。可点上方「清除筛选」查看全部 ").append(total).append(" 个服务。</div>");
        } else {
            sb.append("<div class=\"grid\">").append(cards).append("</div>");
        }
        sb.append("<div class=\"foot\">")
                .append(auto ? "自动刷新每 5 秒刷新一次，点击「自动刷新」可关闭；" : "日志统计不会自动刷新，点「刷新总览」或开启「自动刷新」取最新状态；")
                .append("可在卡片上直接启动 / 重启服务，完整启停控制在内网服务台首页。清理或跟随日志请在手机 App 的服务详情页操作。</div>")
                .append("<script>function svcSubmit(f,ask){if(ask&&!confirm(ask))return false;var b=f.querySelector('button');if(b){b.disabled=true;b.textContent='处理中…';}return true;}")
                .append(auto ? "setTimeout(function(){try{sessionStorage.setItem('logsOvScroll',String(window.scrollY));}catch(e){}location.reload();},5000);" : "")
                .append("try{var y=sessionStorage.getItem('logsOvScroll');if(y){sessionStorage.removeItem('logsOvScroll');window.scrollTo(0,parseInt(y)||0);}}catch(e){}")
                .append("</script></div></body></html>");
        byte[] page = sb.toString().getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    /** 3.5.36：电脑端查看 / 下载登记服务的日志尾部（只读，Basic Auth 保护） */
    private static void handleServiceLog(OutputStream out, Host h, String method, String query) throws IOException {
        Map<String, String> q = parseUrlEncoded(query);
        String sp = q.get("port");
        sp = sp == null ? "" : sp.trim();
        if (sp.isEmpty() || !sp.matches("[0-9]{1,5}")) {
            sendText(out, 400, "Bad Request", "端口参数不对");
            return;
        }
        String name = "";
        boolean up = false;
        boolean held = false;
        boolean known = false;
        List<String[]> svcs = h.services();
        if (svcs != null) {
            for (String[] s : svcs) {
                if (s != null && s.length >= 3 && sp.equals(s[1])) {
                    known = true;
                    name = safe(s[0], "服务");
                    up = "1".equals(s[2]);
                    held = s.length > 3 && "1".equals(s[3]);
                    break;
                }
            }
        }
        if (!known) {
            sendText(out, 404, "Not Found", "手机上没有登记端口 " + sp + " 的服务");
            return;
        }
        java.io.File log = h.serviceLog(sp);
        boolean exists = log != null && log.isFile();
        byte[] raw = exists ? readTail(log, MAX_LOG_BYTES) : new byte[0];
        if ("1".equals(q.get("download"))) {
            String fn = "agentos-svc-" + sp + ".log";
            send(out, 200, "OK", "text/plain; charset=utf-8",
                    "HEAD".equals(method) ? new byte[0] : raw,
                    "Content-Disposition: attachment; filename=\"" + fn + "\"\r\n"
                            + "X-Content-Type-Options: nosniff\r\n");
            return;
        }
        String text = raw.length == 0 ? "" : new String(raw, StandardCharsets.UTF_8);
        String kw = q.get("q");
        kw = kw == null ? "" : kw.trim();
        if (kw.length() > 80) kw = kw.substring(0, 80);
        boolean auto = "1".equals(q.get("auto"));
        String pill = up ? "运行中" : (held ? "手动暂停" : "已停止");
        String pillCls = up ? "on" : (held ? "hold" : "off");
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
        String shownPath = "/tmp/agentos-svc-" + sp + ".log";
        StringBuilder sb = new StringBuilder(12288);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>服务日志 · ").append(esc(name)).append(" · Debian 环境</title><style>")
                .append("*{box-sizing:border-box}body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:960px;margin:0 auto;padding:26px 18px 40px}")
                .append(".hero{background:linear-gradient(135deg,#2456d6,#5b3fd6);color:#fff;border-radius:18px;padding:22px 24px;box-shadow:0 10px 30px rgba(36,86,214,.18)}")
                .append(".hero h1{margin:0 0 6px;font-size:22px}.hero p{margin:4px 0;opacity:.92;font-size:13.5px;word-break:break-all}")
                .append(".pill{display:inline-block;border-radius:999px;padding:2px 8px;font-size:11.5px;font-weight:600;vertical-align:middle;margin-left:6px}")
                .append(".pill.on{background:#e7f7ed;color:#16733c}.pill.off{background:#fdeaea;color:#b53535}.pill.hold{background:#fff4df;color:#9a6200}")
                .append(".hero .pill.on{background:rgba(255,255,255,.2);color:#fff}.hero .pill.off{background:rgba(255,80,80,.35);color:#fff}.hero .pill.hold{background:rgba(255,200,80,.35);color:#fff}")
                .append(".toolbar{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin:16px 0 10px}")
                .append(".btn{display:inline-block;border-radius:9px;padding:8px 13px;font-size:13px;text-decoration:none;background:#fff;color:#1b2330;border:1px solid #d5dcea}")
                .append(".btn.primary{background:#2456d6;color:#fff;border-color:#2456d6}.btn.ghost{background:transparent}")
                .append(".btn.on{background:#e7f7ed;color:#16733c;border-color:#9ed9b5;font-weight:600}")
                .append(".search{display:flex;gap:6px;flex-wrap:wrap;align-items:center}")
                .append(".search input[type=text]{border:1px solid #d5dcea;border-radius:9px;padding:8px 10px;font-size:13px;min-width:200px;background:#fff;color:#1b2330}")
                .append(".meta{color:#657086;font-size:12.5px;margin:8px 0}")
                .append(".cnt{display:inline-block;border-radius:999px;padding:1px 7px;font-size:11.5px;font-weight:600;margin-left:4px}")
                .append(".cnt.err{background:#fdeaea;color:#b53535}.cnt.warn{background:#fff4df;color:#9a6200}.cnt.match{background:#e8efff;color:#2456d6}")
                .append(".empty{background:#fff;border:1px dashed #cfd7e6;border-radius:14px;padding:18px;color:#657086;font-size:13px;line-height:1.7}")
                .append(".log{background:#0f172a;color:#dbe4f3;padding:14px 16px;border-radius:14px;overflow:auto;white-space:pre-wrap;word-break:break-all;font:12.5px/1.6 ui-monospace,Consolas,\"SFMono-Regular\",monospace;max-height:70vh;margin:8px 0 0}")
                .append(".log .ll{display:block;min-height:1.6em}.log .ll.e{color:#ff9b9b}.log .ll.w{color:#f6c177}")
                .append(".log mark{background:#fde047;color:#111;border-radius:3px;padding:0 2px}")
                .append(".foot{margin-top:18px;color:#8791a5;font-size:12px;line-height:1.7}")
                .append("</style></head><body><div class=\"wrap\"><div class=\"hero\"><h1>服务日志 · ")
                .append(esc(name)).append("<span class=\"pill ").append(pillCls).append("\">").append(pill).append("</span></h1>")
                .append("<p>端口 ").append(esc(sp)).append(" · 手机内日志路径 ").append(esc(shownPath))
                .append(" · 刷新于 ").append(now).append("</p></div>");
        sb.append("<div class=\"toolbar\"><a class=\"btn primary\" href=\"").append(attr(logUrl(sp, kw, auto, false)))
                .append("\">刷新日志</a><a class=\"btn").append(auto ? " on" : "").append("\" href=\"")
                .append(attr(logUrl(sp, kw, !auto, false))).append("\">")
                .append(auto ? "自动刷新：开（3 秒）" : "自动刷新：关").append("</a>")
                .append("<a class=\"btn\" href=\"").append(attr(logUrl(sp, "", false, true)))
                .append("\">下载日志（尾部 512 KB）</a><a class=\"btn ghost\" href=\"/\">← 返回内网服务台</a>")
                .append("<form class=\"search\" method=\"get\" action=\"/services/log\"><input type=\"hidden\" name=\"port\" value=\"")
                .append(attr(sp)).append("\">");
        if (auto) sb.append("<input type=\"hidden\" name=\"auto\" value=\"1\">");
        sb.append("<input type=\"text\" name=\"q\" value=\"").append(attr(kw))
                .append("\" placeholder=\"筛选关键字（如 error）\" maxlength=\"80\"><button class=\"btn\" type=\"submit\">筛选</button></form>");
        if (!kw.isEmpty()) {
            sb.append("<a class=\"btn ghost\" href=\"").append(attr(logUrl(sp, "", auto, false))).append("\">清除筛选</a>");
        }
        sb.append("</div>");
        if (!exists) {
            sb.append("<div class=\"empty\">还没有日志文件 ").append(esc(shownPath))
                    .append("。<br>这个服务可能从未启动过；在手机上启动后再点「刷新日志」。</div>");
        } else if (text.isEmpty()) {
            sb.append("<div class=\"empty\">日志还是空的（服务刚启动还没输出，或日志被清空）。<br>稍后点「刷新日志」，或回手机 App 服务详情页看跟随日志。</div>");
        } else {
            String[] all = text.split("\n", -1);
            int startLine = Math.max(0, all.length - MAX_LOG_LINES);
            int totalShown = all.length - startLine;
            String kwL = kw.toLowerCase(Locale.ROOT);
            int errCount = 0, warnCount = 0, matchCount = 0;
            StringBuilder linesHtml = new StringBuilder();
            for (int i = startLine; i < all.length; i++) {
                String ln = all[i];
                if (ln.endsWith("\r")) ln = ln.substring(0, ln.length() - 1);
                int lv = logLevel(ln);
                if (lv == 2) errCount++;
                else if (lv == 1) warnCount++;
                if (!kw.isEmpty() && !ln.toLowerCase(Locale.ROOT).contains(kwL)) continue;
                matchCount++;
                linesHtml.append("<span class=\"ll").append(lv == 2 ? " e" : (lv == 1 ? " w" : "")).append("\">")
                        .append(ln.isEmpty() ? "&nbsp;" : highlightLine(ln, kw)).append("</span>");
            }
            sb.append("<div class=\"meta\">日志文件 ").append(esc(humanSize(log.length())))
                    .append(" · 显示尾部 ").append(totalShown).append(" 行 · 只读");
            if (errCount > 0) sb.append("<span class=\"cnt err\">错误/异常 ").append(errCount).append("</span>");
            if (warnCount > 0) sb.append("<span class=\"cnt warn\">警告 ").append(warnCount).append("</span>");
            if (!kw.isEmpty()) sb.append("<span class=\"cnt match\">匹配「").append(esc(kw)).append("」").append(matchCount).append(" 行</span>");
            if (auto) sb.append("<span class=\"cnt match\">自动刷新 3 秒</span>");
            sb.append("</div>");
            if (!kw.isEmpty() && matchCount == 0) {
                sb.append("<div class=\"empty\">最后 ").append(totalShown).append(" 行里没有包含「").append(esc(kw))
                        .append("」的日志。<br>可以换个关键字，或点「清除筛选」查看全部；下载日志可拿完整尾部 512 KB。</div>");
            } else {
                sb.append("<pre class=\"log\">").append(linesHtml).append("</pre>");
            }
        }
        sb.append("<div class=\"foot\">电脑端只读展示服务日志尾部；可输入关键字筛选并高亮错误/警告行，开启「自动刷新」后每 3 秒更新并保留筛选与滚动位置。")
                .append("下载得到的是最后 512 KB 原始日志。清理或跟随日志请在手机 App 的服务详情页操作。</div>")
                .append("</div>");
        if (auto) {
            sb.append("<script>(function(){try{var y=sessionStorage.getItem('agentosLogScroll');if(y){window.scrollTo(0,parseInt(y)||0);}}catch(e){}")
                    .append("setTimeout(function(){try{sessionStorage.setItem('agentosLogScroll',String(window.scrollY));}catch(e){}location.reload();},3000);})();</script>");
        }
        sb.append("</body></html>");
        byte[] page = sb.toString().getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    private static String logUrl(String sp, String kw, boolean auto, boolean download) {
        StringBuilder u = new StringBuilder("/services/log?port=").append(urlEnc(sp));
        if (download) {
            u.append("&download=1");
        } else {
            if (kw != null && !kw.isEmpty()) u.append("&q=").append(urlEnc(kw));
            if (auto) u.append("&auto=1");
        }
        return u.toString();
    }

    /** 3.5.40：日志总览筛选 / 搜索 / 自动刷新链接 */
    private static String logsUrl(String f, String kw, boolean auto) {
        StringBuilder u = new StringBuilder("/services/logs");
        boolean first = true;
        if (f != null && !f.isEmpty() && !"all".equals(f)) {
            u.append("?f=").append(urlEnc(f));
            first = false;
        }
        if (kw != null && !kw.isEmpty()) {
            u.append(first ? "?" : "&").append("q=").append(urlEnc(kw));
            first = false;
        }
        if (auto) u.append(first ? "?" : "&").append("auto=1");
        return u.toString();
    }

    private static void appendFilterPill(StringBuilder sb, String key, String label, int count,
                                         String cur, String kw, boolean auto) {
        sb.append("<a class=\"fpill").append(key.equals(cur) ? " on" : "").append("\" href=\"")
                .append(attr(logsUrl(key, kw, auto))).append("\">").append(esc(label)).append(" ").append(count).append("</a>");
    }

    private static int logLevel(String line) {
        String l = line.toLowerCase(Locale.ROOT);
        if (l.contains("error") || l.contains("fatal") || l.contains("panic") || l.contains("exception")
                || l.contains("[e]") || l.contains("failed") || l.contains("失败")) return 2;
        if (l.contains("warn") || l.contains("[w]") || l.contains("警告")) return 1;
        return 0;
    }

    private static String highlightLine(String line, String kw) {
        if (kw == null || kw.isEmpty()) return esc(line);
        StringBuilder r = new StringBuilder(line.length() + 32);
        int n = line.length(), k = kw.length(), from = 0, i = 0;
        while (i <= n - k) {
            if (line.regionMatches(true, i, kw, 0, k)) {
                r.append(esc(line.substring(from, i))).append("<mark>")
                        .append(esc(line.substring(i, i + k))).append("</mark>");
                i += k;
                from = i;
            } else {
                i++;
            }
        }
        r.append(esc(line.substring(from)));
        return r.toString();
    }

    private static byte[] readTail(java.io.File f, int max) {
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            if (len <= 0) return new byte[0];
            long start = Math.max(0, len - max);
            raf.seek(start);
            byte[] buf = new byte[(int) (len - start)];
            raf.readFully(buf);
            if (start > 0) {
                int i = 0;
                while (i < buf.length && buf[i] != '\n') i++;
                if (i < buf.length) {
                    byte[] cut = new byte[buf.length - i - 1];
                    System.arraycopy(buf, i + 1, cut, 0, cut.length);
                    return cut;
                }
            }
            return buf;
        } catch (Throwable e) {
            return new byte[0];
        }
    }

    // ---------------- 共享文件夹 ----------------

    private static java.io.File shareRoot(Host h) {
        java.io.File d = h.shareDir();
        if (d != null && !d.isDirectory()) {
            try { d.mkdirs(); } catch (Throwable ignored) {}
        }
        return d;
    }

    private static void handleFiles(OutputStream out, Host h, String method, String path, String query, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        String rel = "";
        if (path.length() > "/files/".length()) {
            rel = path.substring("/files/".length());
        } else if ("/files".equals(path)) {
            sendRedirect(out, "/files/");
            return;
        }
        String cRel = cleanRel(rel);
        if (cRel.equals(UPLOAD_DIR) || cRel.startsWith(UPLOAD_DIR + "/")) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (isTrashRel(rel)) {
            sendRedirect(out, "/files/trash");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (f.isDirectory()) {
            if (!path.endsWith("/")) {
                sendRedirect(out, path + "/");
                return;
            }
            byte[] page = dirHtml(root, f, rel, query).getBytes(StandardCharsets.UTF_8);
            send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
            return;
        }
        if (!f.isFile()) {
            sendText(out, 404, "Not Found", "没有这个文件");
            return;
        }
        boolean inline = "1".equals(parseUrlEncoded(query).get("inline"));
        sendFile(out, method, f, rel, inline, hd == null ? null : hd.get("range"));
    }

    /** 3.5.41：共享文件夹单文件下载与目录 ZIP 打包下载（单次上限 512 MB / 5000 条目） */
    private static final long MAX_ZIP_BYTES = 512L * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 5000;

    private static class ZipLimitException extends Exception {
        ZipLimitException(String msg) { super(msg); }
    }

    private static void handleDownload(OutputStream out, Host h, String method, String query, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        if (q.get("path") == null) {
            sendText(out, 400, "Bad Request", "缺少 path 参数");
            return;
        }
        String rel = cleanRel(q.get("path"));
        if (isTrashRel(rel)) {
            if (rel.equals(UPLOAD_DIR) || rel.startsWith(UPLOAD_DIR + "/")) {
                sendText(out, 403, "Forbidden", "路径不允许");
            } else {
                sendText(out, 404, "Not Found", "文件或文件夹不存在");
            }
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists()) {
            sendText(out, 404, "Not Found", "文件或文件夹不存在");
            return;
        }
        if (f.isFile()) {
            sendFile(out, method, f, rel, false, hd == null ? null : hd.get("range"));
            return;
        }
        if (!f.isDirectory()) {
            sendText(out, 404, "Not Found", "不能下载这个路径");
            return;
        }
        java.io.File tmp = null;
        try {
            tmp = java.io.File.createTempFile("agentos-zip-", ".zip");
            String baseCanon = f.getCanonicalPath();
            int[] counts = new int[1];
            long[] total = new long[1];
            java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(
                    new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp)), StandardCharsets.UTF_8);
            try {
                String top = rel.isEmpty() ? "share" : f.getName();
                zipAddDir(zos, f, top, baseCanon, counts, total, new java.util.HashSet<String>());
                zos.finish();
            } finally {
                zos.close();
            }
        } catch (ZipLimitException e) {
            if (tmp != null) tmp.delete();
            sendText(out, 413, "Payload Too Large", e.getMessage());
            return;
        } catch (Throwable e) {
            if (tmp != null) tmp.delete();
            sendText(out, 500, "Internal Error", "打包下载失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            return;
        }
        try {
            String zipName = (rel.isEmpty() ? "share" : f.getName()) + ".zip";
            long size = tmp.length();
            StringBuilder rh = new StringBuilder(256);
            rh.append("HTTP/1.1 200 OK\r\n");
            rh.append("Content-Type: application/zip\r\n");
            rh.append("Content-Length: ").append(size).append("\r\n");
            rh.append("Content-Disposition: attachment; filename=\"download.zip\"; filename*=UTF-8''")
                    .append(urlEnc(zipName)).append("\r\n");
            rh.append("X-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");
            out.write(rh.toString().getBytes(StandardCharsets.ISO_8859_1));
            if ("HEAD".equals(method)) {
                out.flush();
                return;
            }
            try (InputStream in = new java.io.FileInputStream(tmp)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            }
        } finally {
            tmp.delete();
        }
    }

    /** 3.5.42：勾选当前目录多个文件 / 文件夹，一次打包为 ZIP 下载 */
    private static void handleDownloadBatch(InputStream in, OutputStream out, Host h,
                                           Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要打包下载的文件或文件夹");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        List<java.io.File> picked = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line);
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            if (!canon.equals(baseCanon) && !canon.startsWith(baseCanon + java.io.File.separator)) {
                sendText(out, 403, "Forbidden", "路径不在当前目录内");
                return;
            }
            if (seen.add(canon)) {
                picked.add(f);
                if (picked.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项打包下载");
                    return;
                }
            }
        }
        if (picked.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要打包下载的文件或文件夹");
            return;
        }
        java.io.File tmp = null;
        try {
            tmp = java.io.File.createTempFile("agentos-zip-", ".zip");
            int[] counts = new int[1];
            long[] total = new long[1];
            java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(
                    new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp)), StandardCharsets.UTF_8);
            try {
                for (java.io.File f : picked) {
                    if (f.isDirectory()) {
                        zipAddDir(zos, f, f.getName(), baseCanon, counts, total, new java.util.HashSet<String>());
                    } else if (f.isFile()) {
                        zipAddFile(zos, f, f.getName(), counts, total);
                    }
                }
                zos.finish();
            } finally {
                zos.close();
            }
        } catch (ZipLimitException e) {
            if (tmp != null) tmp.delete();
            sendText(out, 413, "Payload Too Large", e.getMessage());
            return;
        } catch (Throwable e) {
            if (tmp != null) tmp.delete();
            sendText(out, 500, "Internal Error", "打包下载失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            return;
        }
        try {
            String zipName = (dirRel.isEmpty() ? "share" : baseDir.getName()) + "-选中项.zip";
            long size = tmp.length();
            StringBuilder resp = new StringBuilder(256);
            resp.append("HTTP/1.1 200 OK\r\n");
            resp.append("Content-Type: application/zip\r\n");
            resp.append("Content-Length: ").append(size).append("\r\n");
            resp.append("Content-Disposition: attachment; filename=\"selected.zip\"; filename*=UTF-8''")
                    .append(urlEnc(zipName)).append("\r\n");
            resp.append("X-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");
            out.write(resp.toString().getBytes(StandardCharsets.ISO_8859_1));
            try (InputStream fin = new java.io.FileInputStream(tmp)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = fin.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            }
        } finally {
            tmp.delete();
        }
    }

    /** 3.5.53：勾选当前目录多个文件 / 文件夹，在当前目录打包为 ZIP 保存（可继续解压或下载） */
    private static void handleZipCreate(InputStream in, OutputStream out, Host h,
                                        Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String rawName = form.get("name") == null ? "" : form.get("name").trim();
        if (rawName.isEmpty()) rawName = "打包.zip";
        if (rawName.length() > 100) {
            sendText(out, 400, "Bad Request", "压缩包名称过长（最多 100 个字符）");
            return;
        }
        String archiveName = rawName;
        if (!archiveName.toLowerCase(Locale.ROOT).endsWith(".zip")) archiveName += ".zip";
        if (archiveName.length() > 100) {
            sendText(out, 400, "Bad Request", "压缩包名称过长（最多 100 个字符）");
            return;
        }
        if (archiveName.startsWith(".") || TRASH_DIR.equals(archiveName) || !validAffix(archiveName)
                || archiveName.length() <= 4) {
            sendText(out, 400, "Bad Request", "压缩包名称包含非法字符或不合法");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要打包为 ZIP 的文件或文件夹");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        List<java.io.File> picked = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能打包当前目录内的项目");
                return;
            }
            if (seen.add(canon)) {
                picked.add(f);
                if (picked.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项打包为 ZIP");
                    return;
                }
            }
        }
        if (picked.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要打包为 ZIP 的文件或文件夹");
            return;
        }
        java.io.File target = new java.io.File(baseDir, archiveName);
        if (target.exists()) {
            sendText(out, 409, "Conflict", "当前目录已存在同名文件或文件夹，无法打包：" + archiveName);
            return;
        }
        java.io.File tmp = null;
        boolean ok = false;
        try {
            tmp = java.io.File.createTempFile(".agentos-zip-", ".tmp", baseDir);
            int[] counts = new int[1];
            long[] total = new long[1];
            java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(
                    new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp)), StandardCharsets.UTF_8);
            try {
                for (java.io.File f : picked) {
                    if (f.isDirectory()) {
                        zipAddDir(zos, f, f.getName(), baseCanon, counts, total, new java.util.HashSet<String>());
                    } else if (f.isFile()) {
                        zipAddFile(zos, f, f.getName(), counts, total);
                    }
                }
                zos.finish();
            } finally {
                zos.close();
            }
            if (!tmp.renameTo(target)) {
                sendText(out, 500, "Internal Error", "打包失败：无法保存压缩包，请重试");
                return;
            }
            ok = true;
        } catch (ZipLimitException e) {
            String m = e.getMessage() == null ? "选中内容超过打包上限" : e.getMessage().replace("打包下载", "打包为 ZIP");
            sendText(out, 413, "Payload Too Large", m);
            return;
        } catch (Throwable e) {
            sendText(out, 500, "Internal Error", "打包失败，请重试");
            return;
        } finally {
            if (!ok && tmp != null && tmp.exists()) tmp.delete();
        }
        sendRedirect(out, dirUrl(dirRel) + "?zipped=1&n=" + picked.size() + "&name=" + urlEnc(archiveName));
    }

    /** 3.5.46：勾选当前目录多个文件 / 文件夹，一次批量移入回收站（可恢复） */
    private static void handleBatchDelete(InputStream in, OutputStream out, Host h,
                                          Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要移入回收站的文件或文件夹");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        List<java.io.File> targets = new ArrayList<>();
        List<String> rels = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能批量操作当前目录内的项目");
                return;
            }
            if (seen.add(canon)) {
                targets.add(f);
                rels.add(item);
                if (targets.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项批量移入回收站");
                    return;
                }
            }
        }
        if (targets.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要移入回收站的文件或文件夹");
            return;
        }
        java.io.File tRoot = trashRoot(root);
        if (!tRoot.isDirectory() && !tRoot.mkdirs()) {
            sendText(out, 500, "Internal Error", "无法创建回收站");
            return;
        }
        List<java.io.File> slots = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            java.io.File slot = moveToTrash(tRoot, targets.get(i), rels.get(i));
            if (slot == null) {
                for (int j = slots.size() - 1; j >= 0; j--) {
                    java.io.File movedItem = new java.io.File(slots.get(j), "item");
                    movedItem.renameTo(targets.get(j));
                    deleteRec(slots.get(j));
                }
                sendText(out, 500, "Internal Error", "批量移入回收站失败，已回滚，请重试");
                return;
            }
            slots.add(slot);
        }
        sendRedirect(out, dirUrl(dirRel) + "?trash=1&n=" + slots.size());
    }

    /** 3.5.48：勾选当前目录多个条目批量移动到目标目录（同名冲突整体拒绝，失败自动回滚） */
    private static void handleMoveBatch(InputStream in, OutputStream out, Host h,
                                        Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String rawDest = form.get("dest");
        if (rawDest == null || rawDest.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请选择目标目录");
            return;
        }
        String destRel = "/".equals(rawDest.trim()) ? "" : cleanRel(rawDest);
        if (isTrashRel(destRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File destDir = safeResolve(root, destRel);
        if (destDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!destDir.isDirectory()) {
            sendText(out, 404, "Not Found", "目标目录不存在");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        String destCanon = destDir.getCanonicalPath();
        if (destCanon.equals(baseCanon)) {
            sendText(out, 400, "Bad Request", "目标目录不能与当前目录相同");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要移动的文件或文件夹");
            return;
        }
        List<java.io.File> targets = new ArrayList<>();
        List<String> rels = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        List<String> conflicts = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能移动当前目录内的项目");
                return;
            }
            if (seen.add(canon)) {
                if (f.isDirectory()) {
                    String fc = canon + java.io.File.separator;
                    if (destCanon.equals(canon) || destCanon.startsWith(fc)) {
                        sendText(out, 400, "Bad Request", "不能把文件夹移动到其自身或子目录内：" + item);
                        return;
                    }
                }
                java.io.File to = new java.io.File(destDir, f.getName());
                if (to.exists()) conflicts.add(item);
                targets.add(f);
                rels.add(item);
                if (targets.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项移动");
                    return;
                }
            }
        }
        if (targets.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要移动的文件或文件夹");
            return;
        }
        if (!conflicts.isEmpty()) {
            StringBuilder c = new StringBuilder();
            int max = Math.min(conflicts.size(), 5);
            for (int i = 0; i < max; i++) {
                if (i > 0) c.append("、");
                c.append(conflicts.get(i));
            }
            if (conflicts.size() > max) c.append(" 等 ").append(conflicts.size()).append(" 项");
            sendText(out, 409, "Conflict", "目标目录已存在同名文件或文件夹，无法批量移动：" + c);
            return;
        }
        List<java.io.File> movedTo = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            java.io.File f = targets.get(i);
            java.io.File to = new java.io.File(destDir, f.getName());
            if (!f.renameTo(to)) {
                for (int j = movedTo.size() - 1; j >= 0; j--) {
                    movedTo.get(j).renameTo(targets.get(j));
                }
                sendText(out, 500, "Internal Error", "移动失败，已回滚，请重试");
                return;
            }
            movedTo.add(to);
        }
        sendRedirect(out, dirUrl(destRel) + "?moved=1&n=" + targets.size());
    }

    /** 3.5.49：勾选当前目录多个条目批量复制到目标目录（同名冲突整体拒绝，失败自动回滚） */
    private static void handleCopyBatch(InputStream in, OutputStream out, Host h,
                                        Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String rawDest = form.get("dest");
        if (rawDest == null || rawDest.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请选择目标目录");
            return;
        }
        String destRel = "/".equals(rawDest.trim()) ? "" : cleanRel(rawDest);
        if (isTrashRel(destRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File destDir = safeResolve(root, destRel);
        if (destDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!destDir.isDirectory()) {
            sendText(out, 404, "Not Found", "目标目录不存在");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        String destCanon = destDir.getCanonicalPath();
        if (destCanon.equals(baseCanon)) {
            sendText(out, 400, "Bad Request", "目标目录不能与当前目录相同");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要复制的文件或文件夹");
            return;
        }
        List<java.io.File> targets = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        List<String> conflicts = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能复制当前目录内的项目");
                return;
            }
            if (seen.add(canon)) {
                if (f.isDirectory()) {
                    String fc = canon + java.io.File.separator;
                    if (destCanon.equals(canon) || destCanon.startsWith(fc)) {
                        sendText(out, 400, "Bad Request", "不能把文件夹复制到其自身或子目录内：" + item);
                        return;
                    }
                }
                java.io.File to = new java.io.File(destDir, f.getName());
                if (to.exists()) conflicts.add(item);
                targets.add(f);
                if (targets.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项复制");
                    return;
                }
            }
        }
        if (targets.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要复制的文件或文件夹");
            return;
        }
        if (!conflicts.isEmpty()) {
            StringBuilder c = new StringBuilder();
            int max = Math.min(conflicts.size(), 5);
            for (int i = 0; i < max; i++) {
                if (i > 0) c.append("、");
                c.append(conflicts.get(i));
            }
            if (conflicts.size() > max) c.append(" 等 ").append(conflicts.size()).append(" 项");
            sendText(out, 409, "Conflict", "目标目录已存在同名文件或文件夹，无法批量复制：" + c);
            return;
        }
        List<java.io.File> created = new ArrayList<>();
        for (java.io.File f : targets) {
            java.io.File to = new java.io.File(destDir, f.getName());
            created.add(to);
            if (!copyRec(f, to)) {
                for (int j = created.size() - 1; j >= 0; j--) {
                    deleteRec(created.get(j));
                }
                sendText(out, 500, "Internal Error", "复制失败，已回滚，请重试");
                return;
            }
        }
        sendRedirect(out, dirUrl(destRel) + "?copied=1&n=" + targets.size());
    }

    /** 3.5.50：勾选当前目录多个条目批量添加前缀/后缀（先全量校验，冲突整批拒绝，失败回滚） */
    private static void handleRenameBatch(InputStream in, OutputStream out, Host h,
                                          Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String prefix = form.get("prefix") == null ? "" : form.get("prefix").trim();
        String suffix = form.get("suffix") == null ? "" : form.get("suffix").trim();
        if (prefix.isEmpty() && suffix.isEmpty()) {
            sendText(out, 400, "Bad Request", "请填写要添加的前缀或后缀");
            return;
        }
        if (prefix.length() > 40 || suffix.length() > 40) {
            sendText(out, 400, "Bad Request", "前缀或后缀最多 40 个字符");
            return;
        }
        if (!validAffix(prefix) || !validAffix(suffix)) {
            sendText(out, 400, "Bad Request", "前缀或后缀包含非法字符");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要重命名的文件或文件夹");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        List<java.io.File> targets = new ArrayList<>();
        List<java.io.File> dests = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        List<String> conflicts = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的文件或文件夹不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能重命名当前目录内的项目");
                return;
            }
            if (seen.add(canon)) {
                String newName = prefix + f.getName() + suffix;
                if (newName.length() > 120) {
                    sendText(out, 400, "Bad Request", "批量重命名后名称过长：" + item);
                    return;
                }
                if (newName.startsWith(".") || TRASH_DIR.equals(newName) || !validAffix(newName)) {
                    sendText(out, 400, "Bad Request", "生成的新名称不合法：" + item);
                    return;
                }
                java.io.File dst = safeResolve(baseDir, newName);
                if (dst == null) {
                    sendText(out, 400, "Bad Request", "生成的新名称不合法：" + item);
                    return;
                }
                if (dst.exists()) conflicts.add(f.getName() + " → " + newName);
                targets.add(f);
                dests.add(dst);
                if (targets.size() > 200) {
                    sendText(out, 413, "Payload Too Large", "一次最多选择 200 项重命名");
                    return;
                }
            }
        }
        if (targets.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要重命名的文件或文件夹");
            return;
        }
        if (!conflicts.isEmpty()) {
            StringBuilder c = new StringBuilder();
            int max = Math.min(conflicts.size(), 5);
            for (int i = 0; i < max; i++) {
                if (i > 0) c.append("、");
                c.append(conflicts.get(i));
            }
            if (conflicts.size() > max) c.append(" 等 ").append(conflicts.size()).append(" 项");
            sendText(out, 409, "Conflict", "目标名称已存在同名文件或文件夹，无法批量重命名：" + c);
            return;
        }
        List<java.io.File> done = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            if (!targets.get(i).renameTo(dests.get(i))) {
                for (int j = done.size() - 1; j >= 0; j--) {
                    done.get(j).renameTo(targets.get(j));
                }
                sendText(out, 500, "Internal Error", "重命名失败，已回滚，请重试");
                return;
            }
            done.add(dests.get(i));
        }
        sendRedirect(out, dirUrl(dirRel) + "?renamed=1&n=" + targets.size());
    }

/** 3.5.51：勾选当前目录 .zip 文件解压到同名文件夹（防越界、防炸弹、同名冲突拒绝、失败回滚） */
    private static final int MAX_UNZIP_ENTRIES = 2000;
    private static final long MAX_UNZIP_BYTES = 512L * 1024 * 1024;

    private static class UnzipOutcome {
        final boolean ok;
        final int code;
        final String msg;
        final int fileCount;
        final String folder;

        UnzipOutcome(boolean ok, int code, String msg, int fileCount, String folder) {
            this.ok = ok; this.code = code; this.msg = msg; this.fileCount = fileCount; this.folder = folder;
        }
    }

    private static String httpStatusText(int code) {
        if (code == 400) return "Bad Request";
        if (code == 403) return "Forbidden";
        if (code == 404) return "Not Found";
        if (code == 409) return "Conflict";
        if (code == 413) return "Payload Too Large";
        return "Internal Error";
    }

    private static void handleUnzip(InputStream in, OutputStream out, Host h,
                                    Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 64 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String item = cleanRel(form.get("path"));
        if (item.isEmpty()) {
            sendText(out, 400, "Bad Request", "请选择要解压的压缩包");
            return;
        }
        if (isTrashRel(item)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File zf = safeResolve(root, item);
        if (zf == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!zf.exists()) {
            sendText(out, 404, "Not Found", "压缩包不存在：" + item);
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        java.io.File par = zf.getParentFile();
        String parCanon = par == null ? "" : par.getCanonicalPath();
        if (!parCanon.equals(baseCanon)) {
            sendText(out, 403, "Forbidden", "只能解压当前目录内的压缩包");
            return;
        }
        if (!zf.isFile()) {
            sendText(out, 400, "Bad Request", "只能解压 .zip 压缩包");
            return;
        }
        String zipName = zf.getName();
        if (zipName.length() <= 4 || !zipName.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            sendText(out, 400, "Bad Request", "只能解压 .zip 压缩包");
            return;
        }
        String baseName = zipName.substring(0, zipName.length() - 4);
        if (baseName.isEmpty() || baseName.startsWith(".") || TRASH_DIR.equals(baseName)
                || !validAffix(baseName) || baseName.length() > 120) {
            sendText(out, 400, "Bad Request", "压缩包名称不合法，无法生成解压文件夹");
            return;
        }
        UnzipOutcome r = unzipOne(baseDir, zf);
        if (!r.ok) {
            sendText(out, r.code, httpStatusText(r.code), r.msg);
            return;
        }
        sendRedirect(out, dirUrl(dirRel) + "?unzipped=1&n=" + r.fileCount + "&folder=" + urlEnc(r.folder));
    }

    /** 3.5.52：批量解压当前目录勾选的多个 .zip，先预检冲突，任一失败回滚本批已创建目录 */
    private static void handleUnzipBatch(InputStream in, OutputStream out, Host h,
                                         Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String raw = form.get("items");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要解压的 .zip 压缩包");
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        List<java.io.File> zips = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        java.util.HashSet<String> targetNames = new java.util.HashSet<>();
        List<String> conflicts = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String item = cleanRel(line.replace("\r", "").trim());
            if (item.isEmpty()) continue;
            if (isTrashRel(item)) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            java.io.File f = safeResolve(root, item);
            if (f == null) {
                sendText(out, 403, "Forbidden", "路径不允许");
                return;
            }
            if (!f.exists()) {
                sendText(out, 404, "Not Found", "选中的压缩包不存在：" + item);
                return;
            }
            String canon = f.getCanonicalPath();
            java.io.File par = f.getParentFile();
            String parCanon = par == null ? "" : par.getCanonicalPath();
            if (!parCanon.equals(baseCanon)) {
                sendText(out, 403, "Forbidden", "只能解压当前目录内的压缩包");
                return;
            }
            String name = f.getName();
            if (!f.isFile() || name.length() <= 4 || !name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                sendText(out, 400, "Bad Request", "只能批量解压 .zip 压缩包：" + item);
                return;
            }
            if (!seen.add(canon)) continue;
            if (zips.size() >= 50) {
                sendText(out, 413, "Payload Too Large", "一次最多批量解压 50 个压缩包");
                return;
            }
            String baseName = name.substring(0, name.length() - 4);
            if (baseName.isEmpty() || baseName.startsWith(".") || TRASH_DIR.equals(baseName)
                    || !validAffix(baseName) || baseName.length() > 120) {
                sendText(out, 400, "Bad Request", "压缩包名称不合法，无法生成解压文件夹：" + name);
                return;
            }
            if (!targetNames.add(baseName)) conflicts.add(name + " → " + baseName + "/（与其他选中压缩包同名）");
            if (new java.io.File(baseDir, baseName).exists()) conflicts.add(name + " → " + baseName + "/");
            zips.add(f);
        }
        if (zips.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要解压的 .zip 压缩包");
            return;
        }
        if (!conflicts.isEmpty()) {
            StringBuilder c = new StringBuilder();
            int max = Math.min(conflicts.size(), 5);
            for (int i = 0; i < max; i++) {
                if (i > 0) c.append("、");
                c.append(conflicts.get(i));
            }
            if (conflicts.size() > max) c.append(" 等 ").append(conflicts.size()).append(" 项");
            sendText(out, 409, "Conflict", "目标文件夹已存在或冲突，无法批量解压：" + c);
            return;
        }
        List<java.io.File> created = new ArrayList<>();
        int totalFiles = 0;
        for (java.io.File zf : zips) {
            UnzipOutcome r = unzipOne(baseDir, zf);
            if (!r.ok) {
                for (int j = created.size() - 1; j >= 0; j--) deleteRec(created.get(j));
                sendText(out, r.code, httpStatusText(r.code), zf.getName() + "：" + r.msg);
                return;
            }
            created.add(new java.io.File(baseDir, r.folder));
            totalFiles += r.fileCount;
        }
        sendRedirect(out, dirUrl(dirRel) + "?unzippedmany=1&n=" + zips.size() + "&files=" + totalFiles);
    }

    /** 3.5.54：在线查看当前目录 .zip 的内容清单（只读中央目录元信息，不写入文件；同步展示解压前安全检查结果） */
    private static void handleZipInfo(OutputStream out, Host h, String method, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String dirRel = cleanRel(q.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File baseDir = safeResolve(root, dirRel);
        if (baseDir == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!baseDir.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String item = cleanRel(q.get("path"));
        if (item.isEmpty()) {
            sendText(out, 400, "Bad Request", "请选择要查看的压缩包");
            return;
        }
        if (isTrashRel(item)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File zf = safeResolve(root, item);
        if (zf == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!zf.exists()) {
            sendText(out, 404, "Not Found", "压缩包不存在：" + item);
            return;
        }
        String baseCanon = baseDir.getCanonicalPath();
        java.io.File par = zf.getParentFile();
        String parCanon = par == null ? "" : par.getCanonicalPath();
        if (!parCanon.equals(baseCanon)) {
            sendText(out, 403, "Forbidden", "只能查看当前目录内的压缩包");
            return;
        }
        String zipName = zf.getName();
        if (!zf.isFile() || zipName.length() <= 4 || !zipName.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            sendText(out, 400, "Bad Request", "只能查看 .zip 压缩包");
            return;
        }
        java.util.zip.ZipFile zip;
        try {
            zip = new java.util.zip.ZipFile(zf);
        } catch (IOException e) {
            String em = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            if (em.contains("duplicate")) {
                sendText(out, 400, "Bad Request", "压缩包内存在重复条目：" + zipName);
            } else {
                sendText(out, 400, "Bad Request", "无法读取压缩包（文件损坏或不是有效的 ZIP）：" + zipName);
            }
            return;
        }
        List<String[]> rows = new ArrayList<>();
        LinkedHashMap<String, Boolean> entries = new LinkedHashMap<>();
        List<String> issues = new ArrayList<>();
        int issueCount = 0;
        int totalEntries = 0, fileCount = 0, dirCount = 0, shown = 0;
        long declared = 0;
        boolean tooMany = false, tooLarge = false;
        try {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                if (++totalEntries > MAX_UNZIP_ENTRIES) {
                    tooMany = true;
                    totalEntries = MAX_UNZIP_ENTRIES + 1;
                    break;
                }
                java.util.zip.ZipEntry ze = en.nextElement();
                String rawName = ze.getName();
                boolean isDir = ze.isDirectory() || (rawName != null && (rawName.endsWith("/") || rawName.endsWith("\\")));
                String norm = zipSafeName(rawName);
                boolean unsafe = norm == null;
                long sz = ze.getSize();
                long cs = ze.getCompressedSize();
                long t = ze.getTime();
                if (shown < 200) {
                    rows.add(new String[]{rawName == null ? "" : rawName, norm == null ? "" : norm, isDir ? "1" : "0",
                            String.valueOf(sz), String.valueOf(cs), String.valueOf(t), unsafe ? "1" : "0"});
                    shown++;
                }
                if (unsafe) {
                    issueCount++;
                    if (issues.size() < 5) issues.add("包含不安全或非法路径：" + rawName);
                    continue;
                }
                if (norm.isEmpty()) {
                    if (isDir) continue;
                    issueCount++;
                    if (issues.size() < 5) issues.add("包含无效条目：" + rawName);
                    continue;
                }
                if (entries.containsKey(norm)) {
                    issueCount++;
                    if (issues.size() < 5) issues.add("存在重复条目：" + norm);
                    continue;
                }
                entries.put(norm, isDir);
                if (isDir) dirCount++; else fileCount++;
                if (sz > 0) {
                    if (declared > MAX_UNZIP_BYTES - sz) {
                        tooLarge = true;
                    } else {
                        declared += sz;
                    }
                }
            }
            if (!tooMany && !tooLarge) {
                for (String k : entries.keySet()) {
                    int slash = k.lastIndexOf('/');
                    while (slash > 0) {
                        String anc = k.substring(0, slash);
                        Boolean ancDir = entries.get(anc);
                        if (ancDir != null && !ancDir) {
                            issueCount++;
                            if (issues.size() < 5) issues.add("条目路径冲突：" + k);
                            break;
                        }
                        slash = anc.lastIndexOf('/');
                    }
                }
                if (totalEntries == 0) {
                    issueCount++;
                    if (issues.size() < 5) issues.add("压缩包是空的，没有可解压的内容");
                }
            }
        } finally {
            try { zip.close(); } catch (Throwable ignored) {}
        }
        if (tooMany) {
            issueCount++;
            if (issues.size() < 5) issues.add("条目超过 " + MAX_UNZIP_ENTRIES + " 个，超出在线解压上限");
        }
        if (tooLarge) {
            issueCount++;
            if (issues.size() < 5) issues.add("解压后总大小超过 512 MB，超出在线解压上限");
        }
        String baseName = zipName.substring(0, zipName.length() - 4);
        boolean validBase = !baseName.isEmpty() && !baseName.startsWith(".") && !TRASH_DIR.equals(baseName)
                && validAffix(baseName) && baseName.length() <= 120;
        boolean targetExists = validBase && new java.io.File(baseDir, baseName).exists();
        boolean canUnzip = issueCount == 0 && !tooMany && !tooLarge && validBase && !targetExists;
        String where = dirRel.isEmpty() ? "/root/share" : "/root/share/" + dirRel;
        String backUrl = dirUrl(dirRel);
        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>压缩包内容预览 · Debian 环境</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:920px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append("h1{font-size:24px;margin:0 0 6px}h2{font-size:16px;margin:0 0 10px}.muted{color:#657086;font-size:13px;line-height:1.6}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append(".stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px;margin-top:14px}")
                .append(".stat{background:#f7f9fd;border:1px solid #e8edf6;border-radius:10px;padding:10px 12px;font-size:12.5px;color:#657086}")
                .append(".stat b{display:block;font-size:18px;color:#1b2330;margin-top:3px;word-break:break-all}")
                .append(".banner{background:#eaf8ef;border:1px solid #b6e3c6;color:#166b37;border-radius:10px;padding:10px 12px;margin:10px 0;font-size:13.5px;line-height:1.6}")
                .append(".banner.warn{background:#fff7e6;border-color:#f3d39a;color:#8a5a00}.banner.bad{background:#fdeeee;border-color:#f2b8b8;color:#9c2626}")
                .append(".banner ul{margin:6px 0 0;padding-left:18px}")
                .append("table{width:100%;border-collapse:collapse}td,th{padding:8px 6px;border-bottom:1px solid #eef1f7;font-size:13px;text-align:left;vertical-align:middle}")
                .append("th{font-size:12px;color:#8791a5;font-weight:600}td.nm{word-break:break-all}td.num{text-align:right;color:#657086;white-space:nowrap;font-size:12.5px}")
                .append(".badge{display:inline-block;background:#fdeeee;color:#9c2626;border-radius:6px;padding:1px 6px;font-size:11.5px;margin-left:6px}")
                .append(".btn{display:inline-block;border:0;border-radius:9px;padding:10px 16px;font-size:14px;font-weight:600;cursor:pointer;background:#0f7b8a;color:#fff}")
                .append(".btn.sec{background:#eef3ff;color:#2456d6;font-weight:500}.actions{display:flex;flex-wrap:wrap;gap:10px;align-items:center}")
                .append("@media(max-width:560px){th.opt,td.opt{display:none}.wrap{padding:16px 12px 32px}}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>压缩包内容预览</h1><div class=\"muted\">当前目录 ").append(esc(where))
                .append(" · 压缩包 <b>").append(esc(zipName)).append("</b> · <a href=\"").append(attr(backUrl)).append("\">← 返回当前目录</a></div>");
        sb.append("<div class=\"card\"><h2>基本信息</h2><div class=\"stats\">")
                .append("<div class=\"stat\">条目总数<b>").append(totalEntries).append("</b></div>")
                .append("<div class=\"stat\">文件<b>").append(fileCount).append("</b></div>")
                .append("<div class=\"stat\">文件夹<b>").append(dirCount).append("</b></div>")
                .append("<div class=\"stat\">解压后总大小<b>").append(tooLarge ? "&gt; 512 MB" : esc(humanSize(declared))).append("</b></div>")
                .append("<div class=\"stat\">压缩包大小<b>").append(esc(humanSize(zf.length()))).append("</b></div>")
                .append("</div></div>");
        sb.append("<div class=\"card\"><h2>安全检查</h2>");
        if (issueCount > 0) {
            sb.append("<div class=\"banner bad\"><b>发现 ").append(issueCount).append(" 项问题，无法在线安全解压：</b><ul>");
            for (String s : issues) sb.append("<li>").append(esc(s)).append("</li>");
            sb.append("</ul></div>");
        } else if (canUnzip) {
            sb.append("<div class=\"banner\">✓ 压缩包结构检查通过，可安全解压到同名文件夹「").append(esc(baseName)).append("/」</div>");
        } else if (!validBase) {
            sb.append("<div class=\"banner warn\">压缩包名称不合法，无法生成解压文件夹，但仍可查看内容或下载。</div>");
        } else if (targetExists) {
            sb.append("<div class=\"banner warn\">当前目录已存在同名文件夹或文件「").append(esc(baseName)).append("」，解压前请先重命名或移走。</div>");
        } else if (totalEntries > 0) {
            sb.append("<div class=\"banner\">✓ 未发现越界路径、重复条目或路径冲突</div>");
        }
        sb.append("</div>");
        sb.append("<div class=\"card\"><h2>条目清单").append(totalEntries > 0 ? "（共 " + totalEntries + " 项" + (totalEntries > shown ? "，显示前 " + shown + " 项" : "") + "）" : "").append("</h2>");
        if (rows.isEmpty()) {
            sb.append("<div class=\"muted\">压缩包内没有条目。</div>");
        } else {
            sb.append("<table><tr><th>类型</th><th>路径</th><th class=\"num\">原始大小</th><th class=\"num opt\">压缩后</th><th class=\"num opt\">修改时间</th></tr>");
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
            for (String[] r : rows) {
                boolean dir = "1".equals(r[2]);
                boolean unsafe = "1".equals(r[6]);
                String showName = unsafe ? r[0] : (r[1].isEmpty() ? r[0] : r[1]);
                if (dir && !showName.endsWith("/")) showName = showName + "/";
                long sz = 0, cs = 0, t = 0;
                try { sz = Long.parseLong(r[3]); } catch (Throwable ignored) {}
                try { cs = Long.parseLong(r[4]); } catch (Throwable ignored) {}
                try { t = Long.parseLong(r[5]); } catch (Throwable ignored) {}
                sb.append("<tr><td>").append(dir ? "📁 文件夹" : "📄 文件").append("</td><td class=\"nm\">").append(esc(showName));
                if (unsafe) sb.append("<span class=\"badge\">不安全路径</span>");
                sb.append("</td><td class=\"num\">").append(dir ? "—" : (sz >= 0 ? esc(humanSize(sz)) : "—"))
                        .append("</td><td class=\"num opt\">").append(dir ? "—" : (cs >= 0 ? esc(humanSize(cs)) : "—"))
                        .append("</td><td class=\"num opt\">").append(t > 0 ? esc(fmt.format(new Date(t))) : "—").append("</td></tr>");
            }
            sb.append("</table>");
            if (totalEntries > shown) sb.append("<div class=\"muted\" style=\"margin-top:8px\">仅显示前 ").append(shown).append(" 项，共 ").append(totalEntries).append(" 项。</div>");
        }
        sb.append("</div>");
        sb.append("<div class=\"card\"><div class=\"actions\">");
        if (canUnzip) {
            sb.append("<form class=\"inline\" id=\"zipInfoUnzipForm\" method=\"post\" action=\"/files/unzip\" onsubmit=\"return confirm('确定解压 ").append(esc(jsStr(zipName)))
                    .append(" 到同名文件夹「").append(esc(jsStr(baseName))).append("」？')\">")
                    .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(dirRel)).append("\">")
                    .append("<input type=\"hidden\" name=\"path\" value=\"").append(attr(item)).append("\">")
                    .append("<button class=\"btn\" type=\"submit\">解压到同名文件夹</button></form>");
        } else if (issueCount == 0 && validBase && targetExists) {
            sb.append("<span class=\"muted\">同名文件夹或文件「").append(esc(baseName)).append("」已存在，无法直接解压。</span>");
        }
        sb.append("<a class=\"btn sec\" href=\"").append(attr(backUrl)).append("\">返回当前目录</a>")
                .append("<a class=\"btn sec\" href=\"/files/download?path=").append(attr(urlEnc(item))).append("\">下载压缩包</a>")
                .append("</div><div class=\"muted\" style=\"margin-top:12px\">仅读取 ZIP 中央目录元信息，不会解压或修改任何文件。在线解压上限 2000 个条目 / 512 MB；越界路径、重复条目、路径冲突或超限等问题会在此提示并禁止解压。</div></div>");
        sb.append("</div></body></html>");
        byte[] page = sb.toString().getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    /** 3.5.51/3.5.52：解压单个已校验的 zip 到 baseDir/同名文件夹；失败删除新建文件夹并返回错误 */
    private static UnzipOutcome unzipOne(java.io.File baseDir, java.io.File zf) {
        String zipName = zf.getName();
        String baseName = zipName.substring(0, zipName.length() - 4);
        java.io.File target = new java.io.File(baseDir, baseName);
        if (target.exists()) {
            return new UnzipOutcome(false, 409, "当前目录已存在同名文件夹或文件，无法解压：" + baseName, 0, baseName);
        }
        java.util.zip.ZipFile zip;
        try {
            zip = new java.util.zip.ZipFile(zf);
        } catch (IOException e) {
            String em = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            if (em.contains("duplicate")) {
                return new UnzipOutcome(false, 400, "压缩包内存在重复条目：" + zipName, 0, baseName);
            }
            return new UnzipOutcome(false, 400, "无法读取压缩包（文件损坏或不是有效的 ZIP）：" + zipName, 0, baseName);
        }
        int fileCount = 0;
        boolean ok = false;
        String failMsg = null;
        int failCode = 500;
        try {
            LinkedHashMap<String, Boolean> entries = new LinkedHashMap<>();
            int totalEntries = 0;
            long declared = 0;
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                java.util.zip.ZipEntry ze = en.nextElement();
                if (++totalEntries > MAX_UNZIP_ENTRIES) {
                    return new UnzipOutcome(false, 413, "压缩包条目超过 " + MAX_UNZIP_ENTRIES + " 个，无法解压", 0, baseName);
                }
                String rawName = ze.getName();
                boolean isDir = ze.isDirectory() || (rawName != null && (rawName.endsWith("/") || rawName.endsWith("\\")));
                String norm = zipSafeName(rawName);
                if (norm == null) {
                    return new UnzipOutcome(false, 400, "压缩包包含不安全或非法路径：" + rawName, 0, baseName);
                }
                if (norm.isEmpty()) {
                    if (isDir) continue;
                    return new UnzipOutcome(false, 400, "压缩包包含无效条目：" + rawName, 0, baseName);
                }
                if (entries.containsKey(norm)) {
                    return new UnzipOutcome(false, 400, "压缩包内存在重复条目：" + norm, 0, baseName);
                }
                entries.put(norm, isDir);
                if (ze.getSize() > 0) {
                    declared += ze.getSize();
                    if (declared > MAX_UNZIP_BYTES) {
                        return new UnzipOutcome(false, 413, "解压后总大小超过 512 MB，无法解压", 0, baseName);
                    }
                }
            }
            if (entries.isEmpty()) {
                return new UnzipOutcome(false, 400, "压缩包是空的，没有可解压的内容", 0, baseName);
            }
            for (String k : entries.keySet()) {
                int slash = k.lastIndexOf('/');
                while (slash > 0) {
                    String anc = k.substring(0, slash);
                    Boolean ancDir = entries.get(anc);
                    if (ancDir != null && !ancDir) {
                        return new UnzipOutcome(false, 400, "压缩包内条目路径冲突：" + k, 0, baseName);
                    }
                    slash = anc.lastIndexOf('/');
                }
            }
            String targetCanon = target.getCanonicalPath();
            if (!target.mkdirs()) {
                failMsg = "无法创建解压文件夹：" + baseName;
            } else {
                long total = 0;
                en = zip.entries();
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry ze = en.nextElement();
                    String rawName = ze.getName();
                    boolean isDir = ze.isDirectory() || (rawName != null && (rawName.endsWith("/") || rawName.endsWith("\\")));
                    String norm = zipSafeName(rawName);
                    if (norm == null || norm.isEmpty()) {
                        if (isDir) continue;
                        throw new IOException("bad entry");
                    }
                    java.io.File dest = new java.io.File(target, norm);
                    String dc = dest.getCanonicalPath();
                    if (!dc.equals(targetCanon) && !dc.startsWith(targetCanon + java.io.File.separator)) {
                        throw new IOException("unsafe path");
                    }
                    if (isDir) {
                        if (!dest.isDirectory() && !dest.mkdirs()) throw new IOException("mkdir failed");
                        continue;
                    }
                    java.io.File parent = dest.getParentFile();
                    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("mkdir failed");
                    if (dest.exists()) throw new IOException("target exists");
                    byte[] buf = new byte[8192];
                    try (InputStream zin = zip.getInputStream(ze); OutputStream fos = new java.io.FileOutputStream(dest)) {
                        int n;
                        while ((n = zin.read(buf)) > 0) {
                            total += n;
                            if (total > MAX_UNZIP_BYTES) {
                                failCode = 413;
                                throw new ZipLimitException("解压后总大小超过 512 MB，无法解压");
                            }
                            fos.write(buf, 0, n);
                        }
                    }
                    if (ze.getTime() > 0) dest.setLastModified(ze.getTime());
                    fileCount++;
                }
                ok = true;
            }
        } catch (ZipLimitException e) {
            failMsg = e.getMessage();
            failCode = 413;
        } catch (Exception e) {
            failMsg = "解压失败，已回滚，请检查压缩包是否损坏或加密";
            failCode = 500;
        } finally {
            try { zip.close(); } catch (IOException ignored) {}
        }
        if (!ok) {
            deleteRec(target);
            return new UnzipOutcome(false, failCode, failMsg == null ? "解压失败，已回滚" : failMsg, 0, baseName);
        }
        return new UnzipOutcome(true, 0, "", fileCount, baseName);
    }

    /** 3.5.51：规整压缩包条目路径；含绝对路径 / .. / 盘符 / 控制字符时返回 null 拒绝 */
    private static String zipSafeName(String raw) {
        if (raw == null) return null;
        if (raw.indexOf('\0') >= 0) return null;
        String s = raw.replace('\\', '/');
        if (s.startsWith("/")) return null;
        StringBuilder b = new StringBuilder();
        for (String seg : s.split("/")) {
            if (seg.isEmpty() || ".".equals(seg)) continue;
            if ("..".equals(seg)) return null;
            if (seg.length() > 255) return null;
            for (int i = 0; i < seg.length(); i++) {
                char c = seg.charAt(i);
                if (c < 0x20 || c == 0x7f) return null;
            }
            if (seg.indexOf(':') >= 0) return null;
            if (b.length() > 0) b.append('/');
            b.append(seg);
        }
        return b.toString();
    }

    private static boolean validAffix(String s) {
        if (s == null || s.isEmpty()) return true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7f) return false;
            if (c == '/' || c == '\\' || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|') return false;
        }
        return true;
    }

    /** 3.5.49：递归复制文件/文件夹，保留目录结构与修改时间；失败返回 false 供调用方回滚 */
    private static boolean copyRec(java.io.File from, java.io.File to) {
        try {
            if (java.nio.file.Files.isSymbolicLink(from.toPath())) return false;
            if (from.isDirectory()) {
                if (!to.isDirectory() && !to.mkdirs()) return false;
                java.io.File[] kids = from.listFiles();
                if (kids != null) {
                    for (java.io.File k : kids) {
                        if (!copyRec(k, new java.io.File(to, k.getName()))) return false;
                    }
                }
                to.setLastModified(from.lastModified());
                return true;
            }
            java.io.File par = to.getParentFile();
            if (par != null && !par.exists() && !par.mkdirs()) return false;
            try (java.io.InputStream fis = new java.io.FileInputStream(from);
                 java.io.OutputStream fos = new java.io.FileOutputStream(to)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
            }
            to.setLastModified(from.lastModified());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 3.5.44/3.5.46：把单个文件或文件夹移入回收站槽位，失败返回 null */
    private static java.io.File moveToTrash(java.io.File tRoot, java.io.File f, String rel) {
        java.io.File slot;
        long now = System.currentTimeMillis();
        do {
            slot = new java.io.File(tRoot, now + "-" + Long.toHexString(System.nanoTime() & 0xffffffffL));
        } while (slot.exists());
        if (!slot.mkdirs()) return null;
        java.io.File moved = new java.io.File(slot, "item");
        if (!f.renameTo(moved)) {
            slot.delete();
            return null;
        }
        try {
            java.nio.file.Files.write(new java.io.File(slot, "meta.txt").toPath(), rel.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable e) {
            moved.renameTo(f);
            slot.delete();
            return null;
        }
        return slot;
    }

    private static void zipAddFile(java.util.zip.ZipOutputStream zos, java.io.File f, String entryName,
                                   int[] counts, long[] total) throws IOException, ZipLimitException {
        long sz = f.length();
        total[0] += sz;
        if (total[0] > MAX_ZIP_BYTES) throw new ZipLimitException("选中内容总大小超过 512 MB，无法打包下载");
        if (++counts[0] > MAX_ZIP_ENTRIES) throw new ZipLimitException("打包条目超过 " + MAX_ZIP_ENTRIES + " 个，无法打包下载");
        java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry(entryName);
        ze.setTime(f.lastModified());
        zos.putNextEntry(ze);
        try (InputStream fin = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fin.read(buf)) > 0) zos.write(buf, 0, n);
        }
        zos.closeEntry();
    }

    private static void zipAddDir(java.util.zip.ZipOutputStream zos, java.io.File dir, String prefix,
                                  String baseCanon, int[] counts, long[] total,
                                  java.util.HashSet<String> visited) throws IOException, ZipLimitException {
        String dirCanon = dir.getCanonicalPath();
        if (!dirCanon.equals(baseCanon) && !dirCanon.startsWith(baseCanon + java.io.File.separator)) return;
        if (!visited.add(dirCanon)) return;
        if (++counts[0] > MAX_ZIP_ENTRIES) throw new ZipLimitException("目录条目超过 " + MAX_ZIP_ENTRIES + " 个，无法打包下载");
        java.util.zip.ZipEntry de = new java.util.zip.ZipEntry(prefix + "/");
        de.setTime(dir.lastModified());
        zos.putNextEntry(de);
        zos.closeEntry();
        java.io.File[] kids = dir.listFiles();
        if (kids == null) return;
        List<java.io.File> sorted = new ArrayList<>();
        for (java.io.File k : kids) sorted.add(k);
        Collections.sort(sorted, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (java.io.File k : sorted) {
            String kanon = k.getCanonicalPath();
            if (!kanon.startsWith(baseCanon + java.io.File.separator)) continue;
            if (k.isDirectory()) {
                zipAddDir(zos, k, prefix + "/" + k.getName(), baseCanon, counts, total, visited);
            } else if (k.isFile()) {
                zipAddFile(zos, k, prefix + "/" + k.getName(), counts, total);
            }
        }
    }

    // ---------------- 3.5.118 LanPortal 共享文件投屏 ----------------

    private static String castStatusText(int code) {
        switch (code) {
            case 400: return "Bad Request";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 405: return "Method Not Allowed";
            case 409: return "Conflict";
            case 415: return "Unsupported Media Type";
            case 502: return "Bad Gateway";
            case 503: return "Service Unavailable";
            default: return code >= 500 ? "Internal Server Error" : "OK";
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String castErr(int code, String msg) {
        return "{\"ok\":false,\"error\":\"" + jsStr(msg == null ? "投屏失败" : msg).replace("\"", "\\\"") + "\"}";
    }

    /** 3.5.167：投屏/切换失败额外附带中文原因标题、排查建议与分类（不泄露堆栈）。 */
    private static String castFailureErr(int code, String msg) {
        String m = msg == null || msg.trim().isEmpty() ? "投屏失败" : msg;
        CastFailureHintPolicy.Hint h = CastFailureHintPolicy.hintFor(m);
        return "{\"ok\":false,\"error\":\"" + jsStr(m).replace("\"", "\\\"")
                + "\",\"failureType\":\"" + h.type
                + "\",\"failureTitle\":\"" + jsStr(h.title).replace("\"", "\\\"")
                + "\",\"failureHint\":\"" + jsStr(h.advice).replace("\"", "\\\"")
                + "\",\"failureAdvice\":\"" + jsStr(h.advice).replace("\"", "\\\"") + "\"}";
    }

    private static void handleCastDevices(OutputStream out, Host h, String query) throws IOException {
        Map<String, String> q = parseUrlEncoded(query);
        boolean refresh = "1".equals(q.get("refresh")) || "true".equalsIgnoreCase(q.get("refresh"));
        boolean probe = "1".equals(q.get("probe")) || "true".equalsIgnoreCase(q.get("probe"));
        List<LanCastBridge.DeviceInfo> list;
        try {
            list = h.castDevices(refresh, probe);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "搜索投屏设备失败，请稍后重试"));
            return;
        }
        sendJson(out, 200, "OK", LanCastBridge.devicesJson(list));
    }

    private static String castDeviceJson(LanCastBridge.DeviceInfo d) {
        if (d == null) return "null";
        return "{\"name\":\"" + jsStr(d.name == null ? "" : d.name)
                + "\",\"ip\":\"" + jsStr(d.ip == null ? "" : d.ip)
                + "\",\"udn\":\"" + jsStr(d.udn == null ? "" : d.udn)
                + "\",\"model\":\"" + jsStr(d.model == null ? "" : d.model)
                + "\",\"manual\":" + d.manual
                + ",\"originalName\":\"" + jsStr(d.originalName == null ? "" : d.originalName)
                + "\",\"alias\":\"" + jsStr(d.alias == null ? "" : d.alias)
                + "\",\"displayName\":\"" + jsStr(d.displayName == null ? "" : d.displayName)
                + "\",\"addr\":\"" + jsStr(d.addr == null ? "" : d.addr)
                + "\",\"location\":\"" + jsStr(d.location == null ? "" : d.location)
                + "\",\"online\":" + d.online
                + ",\"latencyMs\":" + d.latencyMs
                + ",\"lastUsed\":" + d.lastUsed
                + ",\"lastUsedAt\":" + d.lastUsedAt
                + ",\"favorite\":" + d.favorite
                + ",\"failureTag\":\"" + jsStr(d.failureTag == null ? "" : d.failureTag).replace("\"", "\\\"") + "\"}";
    }

    /** 3.5.173：收藏/取消收藏（form: udn/key + favorite=1|0；favorite 缺省时切换）。 */
    private static void handleCastDeviceFavorite(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String udn = form.get("udn");
        if (udn == null) udn = form.get("key");
        udn = udn == null ? "" : udn.trim();
        if (udn.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少要收藏的设备标识（UDN）"));
            return;
        }
        if (udn.length() > CastFavoritePolicy.MAX_KEY_LEN) {
            sendJson(out, 400, "Bad Request", castErr(400, "设备标识不合法"));
            return;
        }
        String favorite = form.get("favorite");
        if (favorite == null) favorite = form.get("fav");
        final String fv = favorite == null ? "" : favorite.trim();
        if (!fv.isEmpty() && !"1".equals(fv) && !"0".equals(fv) && !"true".equalsIgnoreCase(fv)
                && !"false".equalsIgnoreCase(fv) && !"on".equalsIgnoreCase(fv)
                && !"off".equalsIgnoreCase(fv)) {
            sendJson(out, 400, "Bad Request", castErr(400, "收藏状态参数不合法，请使用 favorite=1 或 0"));
            return;
        }
        LanCastBridge.FavoriteResult r;
        try {
            r = h.castFavoriteDevice(udn, fv);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "收藏操作失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "收藏操作失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = (r.httpStatus >= 400 && r.httpStatus < 600) ? r.httpStatus : 400;
            sendJson(out, code, castStatusText(code),
                    castErr(code, r.error == null || r.error.isEmpty() ? "收藏操作失败" : r.error));
            return;
        }
        String body = "{\"ok\":true,\"favorite\":" + r.favorite
                + ",\"changed\":" + r.changed
                + ",\"key\":\"" + jsStr(r.key == null ? "" : r.key)
                + "\",\"message\":\"" + jsStr(r.message == null ? "" : r.message) + "\"}";
        sendJson(out, 200, "OK", body);
    }

    /** 3.5.125：手动添加投屏设备（IP 或 IP:端口），探测 desc.xml 后持久化。 */
    private static void handleCastDeviceAdd(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String addr = form.get("addr");
        if (addr == null) addr = form.get("host");
        if (addr == null) addr = form.get("ip");
        if (addr == null) addr = form.get("input");
        addr = addr == null ? "" : addr.trim();
        if (addr.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "请输入设备 IP 或 IP:端口（如 192.168.1.20:49155）"));
            return;
        }
        if (addr.length() > 300) {
            sendJson(out, 400, "Bad Request", castErr(400, "地址过长，请输入 IP 或 IP:端口"));
            return;
        }
        LanCastBridge.ManualResult r;
        try {
            r = h.castAddDevice(addr);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "添加投屏设备失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "添加投屏设备失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = (r.httpStatus >= 400 && r.httpStatus < 600) ? r.httpStatus : 400;
            sendJson(out, code, castStatusText(code),
                    castErr(code, r.error == null || r.error.isEmpty() ? "添加投屏设备失败" : r.error));
            return;
        }
        String body = "{\"ok\":true,\"duplicate\":" + r.duplicate
                + ",\"message\":\"" + jsStr(r.message == null ? "已添加设备" : r.message)
                + "\",\"device\":" + castDeviceJson(r.device) + "}";
        sendJson(out, 200, "OK", body);
    }

    /** 3.5.125：删除手动添加的投屏设备。 */
    private static void handleCastDeviceRemove(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String udn = form.get("udn");
        if (udn == null) udn = form.get("location");
        if (udn == null) udn = form.get("addr");
        udn = udn == null ? "" : udn.trim();
        if (udn.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少要删除的手动设备标识（UDN）"));
            return;
        }
        if (udn.length() > 600) {
            sendJson(out, 400, "Bad Request", castErr(400, "设备标识不合法"));
            return;
        }
        boolean removed;
        try {
            removed = h.castRemoveDevice(udn);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "删除手动设备失败，请稍后重试"));
            return;
        }
        if (!removed) {
            sendJson(out, 404, "Not Found", castErr(404, "未找到该手动设备，可能已被删除"));
            return;
        }
        sendJson(out, 200, "OK", "{\"ok\":true,\"message\":\"已删除手动设备\"}");
    }

    /** 3.5.126：设置/清空投屏设备别名（form: udn, alias；空 alias=清除）。 */
    private static void handleCastDeviceRename(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String udn = form.get("udn");
        if (udn == null) udn = form.get("key");
        udn = udn == null ? "" : udn.trim();
        if (udn.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少要设置别名的设备标识（UDN）"));
            return;
        }
        if (udn.length() > 600) {
            sendJson(out, 400, "Bad Request", castErr(400, "设备标识不合法"));
            return;
        }
        String alias = form.get("alias");
        if (alias == null) alias = "";
        if (alias.length() > 200) {
            sendJson(out, 400, "Bad Request", castErr(400, "别名最多 32 个字符，请缩短后再试"));
            return;
        }
        LanCastBridge.RenameResult r;
        try {
            r = h.castRenameDevice(udn, alias);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "设置设备别名失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "设置设备别名失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = (r.httpStatus >= 400 && r.httpStatus < 600) ? r.httpStatus : 400;
            sendJson(out, code, castStatusText(code),
                    castErr(code, r.error == null || r.error.isEmpty() ? "设置设备别名失败" : r.error));
            return;
        }
        String body = "{\"ok\":true,\"key\":\"" + jsStr(r.key == null ? "" : r.key)
                + "\",\"alias\":\"" + jsStr(r.alias == null ? "" : r.alias)
                + "\",\"cleared\":" + r.cleared
                + ",\"unchanged\":" + r.unchanged
                + ",\"message\":\"" + jsStr(r.message == null ? "已保存别名" : r.message) + "\"}";
        sendJson(out, 200, "OK", body);
    }

    /** 3.5.126：编辑手动设备 IP/端口（form: udn, addr），探测成功才替换。 */
    private static void handleCastDeviceUpdate(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String udn = form.get("udn");
        if (udn == null) udn = form.get("key");
        udn = udn == null ? "" : udn.trim();
        if (udn.isEmpty()) {
            sendJson(out, 404, "Not Found", castErr(404, "未找到该手动设备，可能已被删除"));
            return;
        }
        if (udn.length() > 600) {
            sendJson(out, 400, "Bad Request", castErr(400, "设备标识不合法"));
            return;
        }
        String addr = form.get("addr");
        if (addr == null) addr = form.get("host");
        if (addr == null) addr = form.get("ip");
        if (addr == null) addr = form.get("input");
        addr = addr == null ? "" : addr.trim();
        if (addr.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "请输入设备 IP 或 IP:端口（如 192.168.1.20:49155）"));
            return;
        }
        if (addr.length() > 300) {
            sendJson(out, 400, "Bad Request", castErr(400, "地址过长，请输入 IP 或 IP:端口"));
            return;
        }
        LanCastBridge.ManualResult r;
        try {
            r = h.castUpdateDevice(udn, addr);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "更新投屏设备地址失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "更新投屏设备地址失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = (r.httpStatus >= 400 && r.httpStatus < 600) ? r.httpStatus : 400;
            sendJson(out, code, castStatusText(code),
                    castErr(code, r.error == null || r.error.isEmpty() ? "更新投屏设备地址失败" : r.error));
            return;
        }
        String body = "{\"ok\":true,\"updated\":true,\"message\":\""
                + jsStr(r.message == null ? "已更新设备地址" : r.message)
                + "\",\"device\":" + castDeviceJson(r.device) + "}";
        sendJson(out, 200, "OK", body);
    }

    /** 3.5.163：返回当前在线且非原故障设备的续播候选（按最近使用/延迟排序；手动/别名设备参与）。 */
    private static void handleCastSwitchCandidates(OutputStream out) throws IOException {
        Context ctx = appCtx;
        List<CastDeviceSwitchPolicy.Candidate> list = LanCastBridge.switchCandidates(ctx);
        boolean hasContext = ctx != null && CastService.hasInterruptedContext(ctx);
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":true,\"hasContext\":").append(hasContext)
                .append(",\"count\":").append(list.size())
                .append(",\"candidates\":[");
        for (int i = 0; i < list.size(); i++) {
            CastDeviceSwitchPolicy.Candidate c = list.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"udn\":\"").append(jsStr(c.udn))
                    .append("\",\"name\":\"").append(jsStr(c.label()))
                    .append("\",\"ip\":\"").append(jsStr(c.ip))
                    .append("\",\"online\":").append(c.online)
                    .append(",\"manual\":").append(c.manual)
                    .append(",\"latencyMs\":").append(c.latencyMs)
                    .append(",\"lastUsedAt\":").append(c.lastUsedAt)
                    .append(",\"favorite\":").append(c.favorite)
                    .append(",\"failureTag\":\"").append(jsStr(c.failureTag).replace("\"", "\\\"")).append("\"}");
        }
        sb.append("],\"message\":\"")
                .append(jsStr(list.isEmpty() ? CastDeviceSwitchPolicy.noCandidatesMessage() : ""))
                .append("\"}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.163：用户明确选择新接收端后切换续播（best-effort 停旧端；失败中文原因，不自动重试/不自动切回）。 */
    private static void handleCastSwitch(InputStream in, OutputStream out, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String udn = trim(form.get("udn"));
        if (udn.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少目标接收端 udn"));
            return;
        }
        Context ctx = appCtx;
        if (ctx == null) {
            sendJson(out, 503, "Service Unavailable", castErr(503, "内网服务台上下文不可用，请回到手机重试"));
            return;
        }
        LanCastBridge.SwitchResult r = LanCastBridge.switchInterrupted(ctx, udn);
        if (r == null || !r.ok) {
            int code = r == null ? 500 : (r.httpStatus <= 0 ? 500 : r.httpStatus);
            String msg = r == null || r.error == null || r.error.isEmpty()
                    ? "切换接收端失败，请稍后重试" : r.error;
            String reason = code == 400 ? "Bad Request" : (code == 404 ? "Not Found"
                    : (code == 409 ? "Conflict" : (code == 503 ? "Service Unavailable" : "Internal Server Error")));
            sendJson(out, code, reason, castFailureErr(code, msg));
            return;
        }
        StringBuilder sb = new StringBuilder(200);
        sb.append("{\"ok\":true,\"message\":\"").append(jsStr(r.message))
                .append("\",\"deviceName\":\"").append(jsStr(r.deviceName))
                .append("\",\"deviceIp\":\"").append(jsStr(r.deviceIp))
                .append("\",\"udn\":\"").append(jsStr(r.udn))
                .append("\",\"paused\":").append(r.paused).append('}');
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.164：手动放弃续播（清理 JSON/旧 properties 与内存中断态）。 */
    private static void handleCastSwitchAbandon(OutputStream out) throws IOException {
        Context ctx = appCtx;
        if (ctx == null) {
            sendJson(out, 503, "Service Unavailable", castErr(503, "内网服务台上下文不可用，请回到手机重试"));
            return;
        }
        boolean had = CastService.abandonInterruptedContext(ctx);
        String msg = had ? "已放弃续播，中断会话已清除" : "当前没有中断会话";
        sendJson(out, 200, "OK", "{\"ok\":true,\"hadContext\":" + had
                + ",\"cleared\":" + had + ",\"message\":\"" + jsStr(msg) + "\"}");
    }

    private static void handleCastStart(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String rawPath = form.get("path");
        String udn = form.get("udn");
        String raw = rawPath == null ? "" : rawPath.trim();
        if (raw.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少共享文件路径"));
            return;
        }
        if (raw.indexOf('\0') >= 0 || raw.indexOf('\\') >= 0 || raw.startsWith("/")
                || raw.contains("../") || raw.equals("..") || raw.endsWith("/..") || raw.contains("/./")) {
            sendJson(out, 403, "Forbidden", castErr(403, "路径不允许"));
            return;
        }
        String rel = cleanRel(raw);
        if (rel.isEmpty() || isTrashRel(rel) || rel.equals(UPLOAD_DIR) || rel.startsWith(UPLOAD_DIR + "/")
                || rel.startsWith(TRASH_DIR + "/") || rel.equals(TRASH_DIR)) {
            sendJson(out, 403, "Forbidden", castErr(403, "路径不允许"));
            return;
        }
        File root = shareRoot(h);
        if (root == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "共享目录不可用"));
            return;
        }
        File f = safeResolve(root, rel);
        if (f == null) {
            sendJson(out, 403, "Forbidden", castErr(403, "路径不允许"));
            return;
        }
        try {
            if (java.nio.file.Files.isSymbolicLink(f.toPath())) {
                sendJson(out, 403, "Forbidden", castErr(403, "不允许投屏符号链接文件"));
                return;
            }
            String rc = root.getCanonicalPath();
            String fc = f.getCanonicalPath();
            if (!fc.startsWith(rc + File.separator)) {
                sendJson(out, 403, "Forbidden", castErr(403, "路径不允许"));
                return;
            }
        } catch (Throwable e) {
            sendJson(out, 403, "Forbidden", castErr(403, "路径不允许"));
            return;
        }
        if (!f.exists() || !f.isFile()) {
            sendJson(out, 404, "Not Found", castErr(404, "共享文件不存在"));
            return;
        }
        String mime = imageMime(f.getName());
        if (mime == null) mime = mediaMime(f.getName());
        if (mime == null) {
            sendJson(out, 415, "Unsupported Media Type",
                    castErr(415, "不支持投屏该格式，仅支持常见视频/音频/图片（MP4/WebM/MP3/M4A/FLAC/JPG/PNG/WebP/GIF/BMP）"));
            return;
        }
        String kind = mime.startsWith("image/") ? "image" : (mime.startsWith("audio/") ? "audio" : "video");
        long startMs = 0;
        String sm = form.get("startMs");
        if (sm == null) sm = form.get("start");
        if (sm != null && !sm.trim().isEmpty()) {
            // 3.5.147：非法文本交由 CastResumePolicy 转成中文提示；负数/超上限也由统一策略处理。
            startMs = CastResumePolicy.parseStartText(sm);
        }
        // 3.5.142：负数/超上限/图片的夹取与中文提示由 LanCastBridge 统一策略处理；图片强制 0，音频保留 startMs。
        if ("image".equals(kind)) startMs = 0;
        int playlistIndex = -1;
        String pi = form.get("playlistIndex");
        if (pi == null) pi = form.get("index");
        if (pi != null && !pi.trim().isEmpty()) {
            try {
                playlistIndex = Integer.parseInt(pi.trim());
            } catch (Throwable e) {
                playlistIndex = -1;
            }
            if (playlistIndex < 0 || playlistIndex > 100000) playlistIndex = -1;
        }
        String udnClean = udn == null ? "" : udn.trim();
        if (udnClean.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "请先选择投屏设备"));
            return;
        }
        if (udnClean.length() > 512) {
            sendJson(out, 400, "Bad Request", castErr(400, "投屏设备标识不合法"));
            return;
        }
        String subtitle = form.get("subtitle");
        // 3.5.138：播放列表快照（换行分隔的相对路径），用于接收端自动推进后继续预载再下一项；非法/不存在项跳过。
        java.util.List<File> plFiles = new java.util.ArrayList<>();
        java.util.List<String> plRels = new java.util.ArrayList<>();
        java.util.List<String> plMimes = new java.util.ArrayList<>();
        String playMode = form.get("mode");
        if (playMode == null || playMode.trim().isEmpty()) playMode = "seq";
        playMode = playMode.trim().toLowerCase(java.util.Locale.ROOT);
        if (!"seq".equals(playMode) && !"list".equals(playMode) && !"one".equals(playMode) && !"shuffle".equals(playMode)) {
            playMode = "seq";
        }
        String plRaw = form.get("playlist");
        if (plRaw != null && !plRaw.trim().isEmpty()) {
            String[] plParts = plRaw.split("\\r?\\n");
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String part : plParts) {
                String pr = cleanRel(part == null ? "" : part.trim());
                if (pr.isEmpty() || !seen.add(pr)) continue;
                File pf = resolveCastPlaylistRel(root, pr);
                if (pf == null) continue;
                String pm = imageMime(pf.getName());
                if (pm == null) pm = mediaMime(pf.getName());
                if (pm == null) continue;
                plFiles.add(pf);
                plRels.add(pr);
                plMimes.add(pm);
                if (plFiles.size() >= 100) break;
            }
        }
        // 3.5.137：可选预载下一集（同目录播放列表下一项）；路径校验与当前项同口径，非法/不存在则不预载（不阻断主投屏）。
        File nextFile = null;
        String nextRel = "";
        String nextMime = "";
        String nextKind = "";
        String nr = form.get("nextRel");
        if (nr != null && !nr.trim().isEmpty()) {
            String nRel = cleanRel(nr.trim());
            File nf = resolveCastPlaylistRel(root, nRel);
            if (nf != null) {
                String nm = imageMime(nf.getName());
                if (nm == null) nm = mediaMime(nf.getName());
                if (nm != null) {
                    nextFile = nf;
                    nextRel = nRel;
                    nextMime = nm;
                    nextKind = nm.startsWith("image/") ? "image" : (nm.startsWith("audio/") ? "audio" : "video");
                }
            }
        }
        LanCastBridge.StartResult r;
        try {
            r = h.castStart(f, rel, mime, kind, startMs, udnClean, h.ip(), port(), playlistIndex, subtitle,
                    nextFile, nextRel, nextMime, nextKind, plFiles, plRels, plMimes, playMode);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "启动投屏失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "启动投屏失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus > 0 ? r.httpStatus : 409;
            sendJson(out, code, castStatusText(code), castFailureErr(code, r.error));
            return;
        }
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"ok\":true")
                .append(",\"device\":\"").append(jsStr(r.deviceName)).append("\"")
                .append(",\"deviceIp\":\"").append(jsStr(r.deviceIp)).append("\"")
                .append(",\"udn\":\"").append(jsStr(r.udn)).append("\"")
                .append(",\"kind\":\"").append(jsStr(r.kind)).append("\"")
                .append(",\"mime\":\"").append(jsStr(r.mime)).append("\"")
                .append(",\"filename\":\"").append(jsStr(r.filename)).append("\"")
                .append(",\"startMs\":").append(r.startMs)
                .append(",\"startMsIgnored\":").append(r.startMsIgnored)
                .append(",\"startMsNote\":\"").append(jsStr(r.startMsNote)).append("\"")
                .append(",\"resumedFromMs\":").append(r.resumedFromMs)
                .append(",\"startMsApplied\":").append(r.startMsApplied)
                .append(",\"imageHint\":").append(r.imageHint)
                .append(",\"path\":\"").append(jsStr(r.path)).append("\"")
                .append(",\"playlistIndex\":").append(r.playlistIndex)
                .append(",\"subtitleMode\":\"").append(jsStr(r.subtitleMode)).append("\"")
                .append(",\"subtitleName\":\"").append(jsStr(r.subtitleName)).append("\"")
                .append(",\"subtitleState\":\"").append(jsStr(r.subtitleState)).append("\"")
                .append(",\"subtitleError\":\"").append(jsStr(r.subtitleError)).append("\"")
                .append(",\"subtitleSupported\":").append(r.subtitleSupported)
                .append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    private static void handleCastStatus(OutputStream out, Host h) throws IOException {
        String st;
        try {
            st = h.castStatusJson();
        } catch (Throwable e) {
            st = null;
        }
        if (st == null || st.isEmpty()) st = "{\"ok\":true,\"active\":false,\"owned\":false}";
        sendJson(out, 200, "OK", st);
    }

    /** 3.5.174：返回与主 App 相同格式的脱敏投屏诊断文本；?download=1 时作为 txt 附件下载。 */
    private static void handleCastDiagnostic(OutputStream out, Host h, String query) throws IOException {
        String text = null;
        try {
            if (h != null) text = h.castDiagnostic();
        } catch (Throwable ignored) {
            text = null;
        }
        if (text == null || text.trim().isEmpty()) {
            try {
                Context ctx = appCtx;
                if (ctx != null) text = CastDiagnostics.generate(ctx);
            } catch (Throwable ignored) {
                text = null;
            }
        }
        if (text == null || text.trim().isEmpty()) {
            text = "===== AgentOS 投屏诊断报告 =====\n投屏诊断报告暂不可用：应用上下文未就绪，请回到手机重试。\n===== END =====\n";
        }
        String extra = "";
        try {
            Map<String, String> q = parseUrlEncoded(query);
            if ("1".equals(trim(q.get("download")))) {
                extra = "Content-Disposition: attachment; filename=\""
                        + CastDiagnosticsPolicy.reportFileName(System.currentTimeMillis()) + "\"\r\n";
            }
        } catch (Throwable ignored) {
        }
        send(out, 200, "OK", "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8), extra);
    }

    /** 3.5.165：历史记录换设备续播候选（在线、排除原设备、别名优先，原设备离线给出中文不可选提示）。 */
    private static void handleCastHistorySwitchCandidates(OutputStream out, Host h, String query) throws IOException {
        Map<String, String> q = parseUrlEncoded(query);
        String id = trim(q.get("id"));
        if (id.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少历史记录 id"));
            return;
        }
        Context ctx = appCtx;
        if (ctx == null) {
            sendJson(out, 503, "Service Unavailable", castErr(503, "内网服务台上下文不可用，请回到手机重试"));
            return;
        }
        LanCastBridge.HistoryCandidatesResult r;
        try {
            r = LanCastBridge.historyCandidates(ctx, h == null ? null : h.shareDir(), id);
        } catch (Throwable e) {
            r = null;
        }
        if (r == null || !r.ok) {
            int code = r == null ? 500 : (r.httpStatus <= 0 ? 500 : r.httpStatus);
            String msg = r == null || r.error == null || r.error.isEmpty()
                    ? "读取可切换接收端失败，请稍后重试" : r.error;
            sendJson(out, code, code == 404 ? "Not Found" : (code == 400 ? "Bad Request" : "Internal Server Error"),
                    castErr(code, msg));
            return;
        }
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"ok\":true,\"id\":\"").append(jsStr(r.historyId))
                .append("\",\"title\":\"").append(jsStr(r.title))
                .append("\",\"source\":\"").append(jsStr(r.source))
                .append("\",\"path\":\"").append(jsStr(r.path))
                .append("\",\"eligible\":").append(r.eligible)
                .append(",\"switchable\":").append(r.switchable)
                .append(",\"ineligibleReason\":\"").append(jsStr(r.ineligibleReason))
                .append("\",\"kind\":\"").append(jsStr(r.kind))
                .append("\",\"direct\":").append(r.direct)
                .append(",\"resumeMs\":").append(r.resumeMs)
                .append(",\"durationMs\":").append(r.durationMs)
                .append(",\"resumeAdjusted\":").append(r.resumeAdjusted)
                .append(",\"resumeNote\":\"").append(jsStr(r.resumeNote))
                .append("\",\"queueLength\":").append(r.queueLength)
                .append(",\"autoNextEnabled\":").append(r.autoNextEnabled)
                .append(",\"pageHasNext\":").append(r.pageHasNext)
                .append(",\"nextRel\":\"").append(jsStr(r.nextRel))
                .append("\",\"originalName\":\"").append(jsStr(r.originalName))
                .append("\",\"originalIp\":\"").append(jsStr(r.originalIp))
                .append("\",\"originalUdn\":\"").append(jsStr(r.originalUdn))
                .append("\",\"originalOnline\":").append(r.originalOnline)
                .append(",\"originalOffline\":").append(r.originalOffline)
                .append(",\"originalNote\":\"").append(jsStr(r.originalNote))
                .append("\",\"message\":\"").append(jsStr(r.message))
                .append("\",\"count\":").append(r.candidates == null ? 0 : r.candidates.size())
                .append(",\"candidates\":[");
        if (r.candidates != null) {
            for (int i = 0; i < r.candidates.size(); i++) {
                CastDeviceSwitchPolicy.Candidate c = r.candidates.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"udn\":\"").append(jsStr(c.udn))
                        .append("\",\"name\":\"").append(jsStr(c.label()))
                        .append("\",\"ip\":\"").append(jsStr(c.ip))
                        .append("\",\"online\":").append(c.online)
                        .append(",\"manual\":").append(c.manual)
                        .append(",\"latencyMs\":").append(c.latencyMs)
                        .append(",\"lastUsedAt\":").append(c.lastUsedAt)
                        .append(",\"favorite\":").append(c.favorite)
                        .append(",\"failureTag\":\"").append(jsStr(c.failureTag).replace("\"", "\\\"")).append("\"}");
            }
        }
        sb.append("]}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.165：按历史记录向用户明确选择的新接收端续播（共享文件/影视站；失败保留原历史）。 */
    private static void handleCastHistorySwitch(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String id = trim(form.get("id"));
        String udn = trim(form.get("udn"));
        if (id.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少历史记录 id"));
            return;
        }
        if (udn.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "请先选择要切换到的接收端"));
            return;
        }
        Context ctx = appCtx;
        if (ctx == null) {
            sendJson(out, 503, "Service Unavailable", castErr(503, "内网服务台上下文不可用，请回到手机重试"));
            return;
        }
        LanCastBridge.HistorySwitchResult r;
        try {
            r = LanCastBridge.historySwitch(ctx, h == null ? null : h.shareDir(), id, udn);
        } catch (Throwable e) {
            r = null;
        }
        if (r == null || !r.ok) {
            int code = r == null ? 500 : (r.httpStatus <= 0 ? 500 : r.httpStatus);
            String msg = r == null || r.error == null || r.error.isEmpty()
                    ? "历史续播失败，原历史记录已保留，请稍后重试" : r.error;
            String reason = code == 400 ? "Bad Request" : (code == 404 ? "Not Found"
                    : (code == 409 ? "Conflict" : (code == 503 ? "Service Unavailable" : "Internal Server Error")));
            sendJson(out, code, reason, castFailureErr(code, msg));
            return;
        }
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":true,\"message\":\"").append(jsStr(r.message))
                .append("\",\"id\":\"").append(jsStr(r.historyId))
                .append("\",\"deviceName\":\"").append(jsStr(r.deviceName))
                .append("\",\"deviceIp\":\"").append(jsStr(r.deviceIp))
                .append("\",\"udn\":\"").append(jsStr(r.udn))
                .append("\",\"resumeMs\":").append(r.resumeMs)
                .append(",\"durationMs\":").append(r.durationMs)
                .append(",\"resumeAdjusted\":").append(r.resumeAdjusted)
                .append(",\"resumeNote\":\"").append(jsStr(r.resumeNote))
                .append("\",\"queueLength\":").append(r.queueLength)
                .append(",\"nextRel\":\"").append(jsStr(r.nextRel))
                .append("\",\"direct\":").append(r.direct).append('}');
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.129：GET /api/cast/history?limit=N（最多 30 条，最近优先）。 */
    private static void handleCastHistory(OutputStream out, Host h, String query) throws IOException {
        Map<String, String> q = parseUrlEncoded(query);
        int limit = CastHistoryStore.MAX_ITEMS;
        String ls = q.get("limit");
        if (ls != null && !ls.trim().isEmpty()) {
            try {
                limit = Integer.parseInt(ls.trim());
            } catch (Throwable ignored) {
                limit = CastHistoryStore.MAX_ITEMS;
            }
        }
        if (limit <= 0) limit = CastHistoryStore.MAX_ITEMS;
        if (limit > CastHistoryStore.MAX_ITEMS) limit = CastHistoryStore.MAX_ITEMS;
        String json;
        try {
            json = h.castHistoryJson(limit);
        } catch (Throwable e) {
            json = null;
        }
        if (json == null || json.trim().isEmpty() || !json.trim().startsWith("{")) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "读取投屏历史失败，请稍后重试"));
            return;
        }
        sendJson(out, 200, "OK", json);
    }

    private static void handleCastHistoryDelete(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String id = trim(form.get("id"));
        if (id.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少要删除的历史记录 id"));
            return;
        }
        if (id.length() > 160) {
            sendJson(out, 400, "Bad Request", castErr(400, "历史记录 id 不合法"));
            return;
        }
        boolean removed;
        try {
            removed = h.castHistoryDelete(id);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "删除投屏历史失败，请稍后重试"));
            return;
        }
        if (!removed) {
            sendJson(out, 404, "Not Found", castErr(404, "投屏历史记录不存在或已删除"));
            return;
        }
        sendJson(out, 200, "OK", "{\"ok\":true,\"removed\":true,\"id\":\"" + jsStr(id) + "\"}");
    }

    private static void handleCastHistoryClear(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        drainBody(in, hd);
        boolean cleared;
        try {
            cleared = h.castHistoryClear();
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "清空投屏历史失败，请稍后重试"));
            return;
        }
        if (!cleared) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "清空投屏历史失败，请稍后重试"));
            return;
        }
        sendJson(out, 200, "OK", "{\"ok\":true,\"cleared\":true}");
    }

    private static void handleCastStop(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        drainBody(in, hd);
        boolean stopped;
        try {
            stopped = h.castStop();
        } catch (Throwable e) {
            stopped = false;
        }
        String st;
        try {
            st = h.castStatusJson();
        } catch (Throwable e) {
            st = "";
        }
        boolean otherActive = !stopped && st != null
                && st.contains("\"active\":true") && st.contains("\"owned\":false");
        if (otherActive) {
            sendJson(out, 409, "Conflict", castErr(409, "当前投屏不是内网共享文件会话，未停止"));
            return;
        }
        sendJson(out, 200, "OK", "{\"ok\":true,\"stopped\":" + stopped + "}");
    }

    /** 3.5.168：投屏睡眠定时 API——仅当前活动投屏可设置；按墙钟计时，支持预设/自定义 1~180 分钟/查询/取消。 */
    private static void handleCastSleep(String method, String query, InputStream in, OutputStream out,
                                        Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = "GET".equals(method) ? parseUrlEncoded(query) : readForm(in, hd);
        String action = trim(form.get("action")).toLowerCase(Locale.ROOT);
        String minutes = trim(form.get("minutes"));
        String mode = trim(form.get("mode"));
        if (action.isEmpty()) action = minutes.isEmpty() ? "status" : "set";
        if ("end_of_item".equals(action) || "end-of-item".equals(action) || "eoi".equals(action)
                || "set_end_of_item".equals(action)) {
            if (mode.isEmpty()) mode = "end_of_item";
            action = "set";
        }
        if (!"set".equals(action) && !"status".equals(action) && !"cancel".equals(action)) {
            sendJson(out, 400, "Bad Request", castErr(400, "不支持的定时操作，仅支持 set/status/cancel"));
            return;
        }
        LanCastBridge.SleepResult r;
        try {
            r = h == null ? null : h.castSleep(action, minutes, mode);
        } catch (Throwable e) {
            r = null;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "定时停止服务未就绪，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int status = r.httpStatus >= 400 ? r.httpStatus : 409;
            String err = trim(r.error);
            if (err.isEmpty()) err = "设置定时停止失败，请稍后重试";
            sendJson(out, status, status == 400 ? "Bad Request" : (status == 409 ? "Conflict" : "Internal Server Error"),
                    castErr(status, err));
            return;
        }
        StringBuilder sb = new StringBuilder(320);
        sb.append("{\"ok\":true")
                .append(",\"active\":").append(r.active)
                .append(",\"mode\":\"").append(jsStr(r.mode == null ? CastSleepTimerPolicy.MODE_DURATION : r.mode)).append("\"")
                .append(",\"endOfItem\":").append(r.endOfItem)
                .append(",\"minutes\":").append(r.minutes)
                .append(",\"deadlineMs\":").append(r.deadlineMs)
                .append(",\"remainMs\":").append(r.remainMs)
                .append(",\"stopAt\":\"").append(jsStr(r.stopAt == null ? "" : r.stopAt)).append("\"")
                .append(",\"remaining\":\"").append(jsStr(r.remaining == null ? "" : r.remaining)).append("\"")
                .append(",\"statusText\":\"").append(jsStr(r.statusText == null ? "" : r.statusText)).append("\"")
                .append(",\"message\":\"").append(jsStr(r.message == null ? "" : r.message)).append("\"")
                .append(",\"hadTimer\":").append(r.hadTimer)
                .append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.170: receiver picture/subtitle presets proxy (GET degrade-safe, POST Chinese errors). */
    private static void handleCastPlayerPrefs(String method, String query, InputStream in, OutputStream out,
                                              Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = "GET".equals(method) ? parseUrlEncoded(query) : readForm(in, hd);
        String action = trim(form.get("action")).toLowerCase(Locale.ROOT);
        if ("GET".equals(method)) {
            if (action.isEmpty()) action = "get";
        } else if (action.isEmpty()) {
            action = "set";
        }
        String field = trim(form.get("field"));
        String value = trim(form.get("value"));
        LanCastBridge.ReceiverPrefsResult r;
        try {
            r = h == null ? null : h.castReceiverPrefs(action, field, value);
        } catch (Throwable e) {
            r = null;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "接收端画面与字幕设置服务未就绪，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus >= 400 ? r.httpStatus : 502;
            String err = trim(r.error);
            if (err.isEmpty()) err = "接收端画面与字幕设置失败，请稍后重试";
            sendJson(out, code, castStatusText(code), castErr(code, err));
            return;
        }
        StringBuilder sb = new StringBuilder(384);
        sb.append("{\"ok\":true")
                .append(",\"supported\":").append(r.supported)
                .append(",\"needsUpgrade\":").append(r.needsUpgrade)
                .append(",\"version\":\"").append(jsStr(r.version == null ? "" : r.version)).append("\"")
                .append(",\"videoAspect\":\"").append(jsStr(r.videoAspect == null ? "FIT" : r.videoAspect)).append("\"")
                .append(",\"videoAspectLabel\":\"").append(jsStr(r.videoAspectLabel == null ? "适应" : r.videoAspectLabel)).append("\"")
                .append(",\"subtitleSize\":\"").append(jsStr(r.subtitleSize == null ? "STANDARD" : r.subtitleSize)).append("\"")
                .append(",\"subtitleSizeLabel\":\"").append(jsStr(r.subtitleSizeLabel == null ? "标准" : r.subtitleSizeLabel)).append("\"")
                .append(",\"subtitleBackground\":").append(r.subtitleBackground)
                .append(",\"subtitleBackgroundLabel\":\"").append(jsStr(r.subtitleBackgroundLabel == null ? "开" : r.subtitleBackgroundLabel)).append("\"")
                .append(",\"speedSupported\":").append(r.speedSupported)
                .append(",\"speedNeedsUpgrade\":").append(r.speedNeedsUpgrade)
                .append(",\"playbackSpeed\":\"").append(jsStr(r.playbackSpeed == null ? "1.0x" : r.playbackSpeed)).append("\"")
                .append(",\"playbackSpeedLabel\":\"").append(jsStr(r.playbackSpeedLabel == null ? "1.0x" : r.playbackSpeedLabel)).append("\"")
                .append(",\"message\":\"").append(jsStr(r.message == null ? "" : r.message)).append("\"")
                .append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /** 3.5.119：LanPortal 投屏遥控（pause/resume/toggle/seek/volume/mute）。 */
    private static void handleCastControl(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = readForm(in, hd);
        String action = trim(form.get("action")).toLowerCase(java.util.Locale.ROOT);
        if (!"pause".equals(action) && !"resume".equals(action) && !"toggle".equals(action)
                && !"seek".equals(action) && !"volume".equals(action) && !"mute".equals(action)) {
            sendJson(out, 400, "Bad Request",
                    castErr(400, "不支持的控制动作，仅支持 pause/resume/toggle/seek/volume/mute"));
            return;
        }
        boolean hasPos = false;
        long posMs = 0;
        if ("seek".equals(action)) {
            String pm = form.get("posMs");
            if (pm == null) pm = form.get("positionMs");
            pm = trim(pm);
            if (pm.isEmpty()) {
                sendJson(out, 400, "Bad Request", castErr(400, "缺少进度参数 posMs"));
                return;
            }
            try {
                posMs = Long.parseLong(pm);
            } catch (Throwable e) {
                sendJson(out, 400, "Bad Request", castErr(400, "进度参数不合法"));
                return;
            }
            if (posMs < 0) {
                sendJson(out, 400, "Bad Request", castErr(400, "进度参数不合法"));
                return;
            }
            posMs = Math.min(posMs, 24L * 3600 * 1000);
            hasPos = true;
        }
        int volumeSet = -1;
        int volumeDelta = 0;
        if ("volume".equals(action)) {
            String vs = form.get("volume");
            if (vs == null) vs = form.get("value");
            if (vs != null && !trim(vs).isEmpty()) {
                try {
                    volumeSet = Integer.parseInt(trim(vs));
                } catch (Throwable e) {
                    sendJson(out, 400, "Bad Request", castErr(400, "音量值应为 0~100 的整数"));
                    return;
                }
                if (volumeSet < 0 || volumeSet > 100) {
                    sendJson(out, 400, "Bad Request", castErr(400, "音量值应为 0~100 的整数"));
                    return;
                }
            }
            String ds = form.get("delta");
            if (ds == null) ds = form.get("step");
            if (ds != null && !trim(ds).isEmpty()) {
                try {
                    volumeDelta = Integer.parseInt(trim(ds));
                } catch (Throwable e) {
                    sendJson(out, 400, "Bad Request", castErr(400, "音量步进参数不合法"));
                    return;
                }
                if (volumeDelta < -100 || volumeDelta > 100) {
                    sendJson(out, 400, "Bad Request", castErr(400, "音量步进参数不合法"));
                    return;
                }
            }
        }
        int muteTarget = -1;
        if ("mute".equals(action)) {
            String ms = form.get("muted");
            if (ms == null) ms = form.get("mute");
            if (ms != null && !trim(ms).isEmpty()) {
                String v = trim(ms).toLowerCase(java.util.Locale.ROOT);
                if ("1".equals(v) || "true".equals(v) || "on".equals(v) || "yes".equals(v)) muteTarget = 1;
                else if ("0".equals(v) || "false".equals(v) || "off".equals(v) || "no".equals(v)) muteTarget = 0;
                else {
                    sendJson(out, 400, "Bad Request", castErr(400, "静音参数不合法"));
                    return;
                }
            }
        }
        LanCastBridge.ControlResult r;
        try {
            r = h.castControl(action, hasPos, posMs, volumeSet, volumeDelta, muteTarget);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "投屏控制失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "投屏控制失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus > 0 ? r.httpStatus : 409;
            sendJson(out, code, castStatusText(code), castErr(code, r.error));
            return;
        }
        String st;
        try {
            st = h.castStatusJson();
        } catch (Throwable e) {
            st = null;
        }
        if (st == null || st.isEmpty() || !st.trim().startsWith("{")) st = "{\"ok\":true,\"active\":false,\"owned\":false}";
        StringBuilder sb = new StringBuilder(768);
        sb.append("{\"ok\":true,\"action\":\"").append(jsStr(action))
                .append("\",\"message\":\"").append(jsStr(r.message == null ? "" : r.message))
                .append("\",\"status\":").append(st).append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /**
     * 3.5.148：接收端远程音量/静音 API。
     * GET /api/cast/volume?action=get|set&volume=40 或 POST form action=get|set|mute + volume / muted。
     * set 超出 0~100 自动夹取；非法参数 400 中文；离线/旧接收端返回 CastService 分类后的中文错误。
     */
    private static void handleCastVolume(String method, String query, InputStream in, OutputStream out,
                                         Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = "GET".equals(method) ? parseUrlEncoded(query) : readForm(in, hd);
        String action = trim(form.get("action")).toLowerCase(Locale.ROOT);
        if (action.isEmpty()) action = "get";
        if (!"get".equals(action) && !"set".equals(action) && !"mute".equals(action)) {
            sendJson(out, 400, "Bad Request",
                    castErr(400, "不支持远程音量动作，仅支持 get/set/mute"));
            return;
        }
        String hostAction = "mute".equals(action) ? "mute" : "volume";
        int volumeSet = -1;
        int volumeDelta = 0;
        int muteTarget = -1;
        if ("set".equals(action)) {
            String vs = form.get("volume");
            if (vs == null || trim(vs).isEmpty()) vs = form.get("value");
            int parsed = CastVolumePolicy.parseVolumeText(vs);
            if (parsed == CastVolumePolicy.INVALID) {
                sendJson(out, 400, "Bad Request",
                        castErr(400, "音量值格式不正确，请输入 0~100 的整数"));
                return;
            }
            volumeSet = CastVolumePolicy.clamp(parsed);
        } else if ("mute".equals(action)) {
            String ms = form.get("muted");
            if (ms == null) ms = form.get("mute");
            if (ms == null || trim(ms).isEmpty()) {
                sendJson(out, 400, "Bad Request",
                        castErr(400, "缺少静音参数 muted（1/0 或 true/false）"));
                return;
            }
            int mt = CastVolumePolicy.parseBoolText(ms);
            if (mt < 0) {
                sendJson(out, 400, "Bad Request",
                        castErr(400, "静音参数不合法，应为 1/0 或 true/false"));
                return;
            }
            muteTarget = mt;
        }
        LanCastBridge.ControlResult r;
        try {
            r = h.castControl(hostAction, false, 0, volumeSet, volumeDelta, muteTarget);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "远程音量操作失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "远程音量操作失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus > 0 ? r.httpStatus : 409;
            sendJson(out, code, castStatusText(code), castErr(code, r.error));
            return;
        }
        String st;
        try {
            st = h.castStatusJson();
        } catch (Throwable e) {
            st = null;
        }
        if (st == null || st.isEmpty() || !st.trim().startsWith("{")) {
            st = "{\"ok\":true,\"active\":false,\"owned\":false,\"volume\":-1,\"muted\":false}";
        }
        StringBuilder sb = new StringBuilder(768);
        sb.append("{\"ok\":true,\"action\":\"").append(jsStr(action))
                .append("\",\"message\":\"").append(jsStr(r.message == null ? "" : r.message))
                .append("\",\"status\":").append(st).append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /**
     * 3.5.149：发送端远程进度/快进快退 API。
     * GET/POST /api/cast/seek?targetMs=123000 或 offsetMs=-30000|+10000（也支持 posMs 等价 targetMs）。
     * 目标夹取到 0~duration；非法参数 400 中文；离线/旧接收端 502 中文；图片/未知时长 409 中文。
     */
    private static void handleCastSeek(String method, String query, InputStream in, OutputStream out,
                                       Host h, Map<String, String> hd) throws IOException {
        Map<String, String> form = "GET".equals(method) ? parseUrlEncoded(query) : readForm(in, hd);
        String targetRaw = form.get("targetMs");
        if (targetRaw == null || trim(targetRaw).isEmpty()) targetRaw = form.get("posMs");
        String offsetRaw = form.get("offsetMs");
        boolean hasTarget = targetRaw != null && !trim(targetRaw).isEmpty();
        boolean hasOffset = offsetRaw != null && !trim(offsetRaw).isEmpty();
        if (!hasTarget && !hasOffset) {
            sendJson(out, 400, "Bad Request",
                    castErr(400, "缺少进度参数（targetMs 或 offsetMs）"));
            return;
        }
        long targetArg = 0;
        long offsetArg = 0;
        if (hasTarget) {
            Long p = parseLongStrict(targetRaw);
            if (p == null) {
                sendJson(out, 400, "Bad Request",
                        castErr(400, "进度参数格式不正确，targetMs 需为毫秒整数"));
                return;
            }
            targetArg = p;
        }
        if (hasOffset) {
            Long p = parseLongStrict(offsetRaw);
            if (p == null) {
                sendJson(out, 400, "Bad Request",
                        castErr(400, "进度参数格式不正确，offsetMs 需为毫秒整数（如 -30000 或 10000）"));
                return;
            }
            offsetArg = p;
        }
        String st;
        try {
            st = h.castStatusJson();
        } catch (Throwable e) {
            st = null;
        }
        if (st == null || st.isEmpty() || !st.trim().startsWith("{")) {
            sendJson(out, 409, "Conflict", castErr(409, "当前未投屏，无法调整进度"));
            return;
        }
        boolean active = jsonBoolField(st, "active");
        boolean owned = jsonBoolField(st, "owned");
        boolean image = jsonBoolField(st, "image");
        boolean reconnecting = jsonBoolField(st, "reconnecting");
        long durMs = Math.max(0, jsonLongField(st, "durMs", 0));
        long posMs = Math.max(0, jsonLongField(st, "posMs", 0));
        if (!active || !owned) {
            sendJson(out, 409, "Conflict", castErr(409, "当前未投屏，无法调整进度"));
            return;
        }
        if (image) {
            sendJson(out, 409, "Conflict",
                    castErr(409, CastSeekPolicy.classifyError("", true)));
            return;
        }
        if (reconnecting) {
            sendJson(out, 409, "Conflict", castErr(409, "设备重连中，请稍后再调整进度"));
            return;
        }
        if (durMs <= 0) {
            sendJson(out, 409, "Conflict", castErr(409, "未知总时长，暂不支持调整进度"));
            return;
        }
        String mode = hasTarget ? "target" : "offset";
        long target = hasTarget
                ? CastSeekPolicy.clampTarget(targetArg, durMs)
                : CastSeekPolicy.stepTarget(posMs, offsetArg, durMs);
        LanCastBridge.ControlResult r;
        try {
            r = h.castControl("seek", true, target, -1, 0, -1);
        } catch (Throwable e) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "远程进度调整失败，请稍后重试"));
            return;
        }
        if (r == null) {
            sendJson(out, 500, "Internal Server Error", castErr(500, "远程进度调整失败，请稍后重试"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus > 0 ? r.httpStatus : 409;
            String err = r.error == null ? "" : r.error;
            if (code == 409 && (CastSeekPolicy.isOfflineError(err) || CastSeekPolicy.isUnsupportedError(err)
                    || err.contains("离线") || err.contains("旧版接收端"))) {
                code = 502;
            }
            sendJson(out, code, castStatusText(code), castErr(code, err));
            return;
        }
        String st2;
        try {
            st2 = h.castStatusJson();
        } catch (Throwable e) {
            st2 = st;
        }
        StringBuilder sb = new StringBuilder(768);
        sb.append("{\"ok\":true,\"action\":\"seek\",\"mode\":\"").append(mode)
                .append("\",\"targetMs\":").append(target)
                .append(",\"durationMs\":").append(durMs)
                .append(",\"message\":\"").append(jsStr(r.message == null ? "" : r.message))
                .append("\",\"status\":").append(st2 == null || st2.isEmpty() ? st : st2).append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    /**
     * 3.5.150：投屏播放队列管理 API。
     * GET /api/cast/queue：返回当前状态（含 queue/queueRevision/queueMode）。
     * POST form action=move_up|move_down|remove|play_next|play|mode & index=&revision=&mode=
     * 非重启编辑返回更新后的 status；立即播放/移除当前项返回 needsRestart 与 startRel/playlist/startIndex，
     * 由页面调用既有 /api/cast/stop + /api/cast/start 流程切换到选中项；队列空返回 needsStop。
     */
    private static void handleCastQueue(String method, String query, InputStream in, OutputStream out,
                                        Host h, Map<String, String> hd) throws IOException {
        if ("GET".equals(method)) {
            handleCastStatus(out, h);
            return;
        }
        Map<String, String> form = readForm(in, hd);
        String action = trim(form.get("action")).toLowerCase(Locale.ROOT);
        if (action.isEmpty()) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少队列操作 action"));
            return;
        }
        if (!"move_up".equals(action) && !"move_down".equals(action) && !"remove".equals(action)
                && !"play_next".equals(action) && !"set_next".equals(action)
                && !"play".equals(action) && !"play_now".equals(action) && !"mode".equals(action)) {
            sendJson(out, 400, "Bad Request",
                    castErr(400, "不支持的队列操作，仅支持 move_up/move_down/remove/play_next/play/mode"));
            return;
        }
        int index = -1;
        String idxRaw = form.get("index");
        if (idxRaw == null) idxRaw = form.get("idx");
        if (!"mode".equals(action)) {
            if (idxRaw == null || trim(idxRaw).isEmpty()) {
                sendJson(out, 400, "Bad Request", castErr(400, "缺少队列下标 index"));
                return;
            }
            try {
                index = Integer.parseInt(trim(idxRaw));
            } catch (Throwable e) {
                sendJson(out, 400, "Bad Request", castErr(400, "队列下标格式不正确，应为整数"));
                return;
            }
        } else if (idxRaw != null && !trim(idxRaw).isEmpty()) {
            try { index = Integer.parseInt(trim(idxRaw)); } catch (Throwable ignored) { index = -1; }
        }
        int revision = 0;
        String revRaw = form.get("revision");
        if (revRaw != null && !trim(revRaw).isEmpty()) {
            try {
                revision = Integer.parseInt(trim(revRaw));
            } catch (Throwable e) {
                sendJson(out, 400, "Bad Request", castErr(400, "队列版本号 revision 格式不正确"));
                return;
            }
            if (revision < 0) revision = 0;
        }
        String mode = form.get("mode");
        if ("mode".equals(action) && (mode == null || trim(mode).isEmpty())) {
            sendJson(out, 400, "Bad Request", castErr(400, "缺少播放模式 mode（seq/list/one/shuffle）"));
            return;
        }
        LanCastBridge.QueueEditResult r;
        try {
            r = h.castQueueEdit(action, index, revision, mode);
        } catch (Throwable e) {
            r = null;
        }
        if (r == null) {
            sendJson(out, 501, "Not Implemented", castErr(501, "当前宿主未接入播放队列管理"));
            return;
        }
        if (!r.ok) {
            int code = r.httpStatus >= 400 && r.httpStatus < 600 ? r.httpStatus : 409;
            sendJson(out, code, castStatusText(code),
                    castErr(code, r.error == null || r.error.isEmpty() ? "队列操作失败，请刷新后重试" : r.error));
            return;
        }
        String st = r.statusJson;
        if (st == null || st.isEmpty() || !st.trim().startsWith("{")) {
            try {
                st = h.castStatusJson();
            } catch (Throwable e) {
                st = null;
            }
        }
        if (st == null || st.isEmpty() || !st.trim().startsWith("{")) {
            st = "{\"ok\":true,\"active\":false,\"owned\":false,\"queue\":[]}";
        }
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\"ok\":true,\"action\":\"").append(jsStr(r.action))
                .append("\",\"message\":\"").append(jsStr(r.message == null ? "" : r.message))
                .append("\",\"needsRestart\":").append(r.needsRestart)
                .append(",\"needsStop\":").append(r.needsStop)
                .append(",\"nextChanged\":").append(r.nextChanged)
                .append(",\"queueRevision\":").append(r.queueRevision)
                .append(",\"index\":").append(r.index)
                .append(",\"startRel\":\"").append(jsStr(r.startRel == null ? "" : r.startRel)).append("\"")
                .append(",\"startIndex\":").append(r.startIndex)
                .append(",\"mode\":\"").append(jsStr(r.mode == null ? "" : r.mode)).append("\"")
                .append(",\"playlist\":\"").append(jsStr(r.playlistText == null ? "" : r.playlistText)).append("\"")
                .append(",\"status\":").append(st).append("}");
        sendJson(out, 200, "OK", sb.toString());
    }

    private static Long parseLongStrict(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        try {
            return Long.parseLong(t);
        } catch (Throwable e) {
            return null;
        }
    }

    private static long jsonLongField(String json, String key, long def) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+)").matcher(json);
            if (m.find()) return Long.parseLong(m.group(1));
        } catch (Throwable ignored) {
        }
        return def;
    }

    private static boolean jsonBoolField(String json, String key) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(true|false)").matcher(json);
            if (m.find()) return "true".equals(m.group(1));
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isLanClient(InetAddress a) {
        if (a == null) return false;
        if (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress()) return true;
        byte[] b = a.getAddress();
        if (b == null) return false;
        if (b.length == 16) {
            boolean mapped = true;
            for (int i = 0; i < 10; i++) if (b[i] != 0) { mapped = false; break; }
            if (mapped && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff) {
                int b0 = b[12] & 0xff;
                return b0 == 10 || b0 == 127
                        || (b0 == 172 && (b[13] & 0xff) >= 16 && (b[13] & 0xff) <= 31)
                        || (b0 == 192 && (b[14] & 0xff) == 168)
                        || (b0 == 169 && (b[14] & 0xff) == 254);
            }
        }
        return false;
    }

    private static void handleCastMedia(OutputStream out, Socket s, String method, String path,
                                        Map<String, String> hd) throws IOException {
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            sendText(out, 405, "Method Not Allowed", "只支持 GET/HEAD");
            return;
        }
        if (!isLanClient(s.getInetAddress())) {
            sendText(out, 403, "Forbidden", "仅允许局域网访问投屏媒体");
            return;
        }
        String rest = path.substring("/castmedia/".length());
        // 3.5.134：字幕端点 /castmedia/<mediaToken>/subtitle/<subToken>/<filename>
        String subPrefix = "/subtitle/";
        int subIdx = rest.indexOf(subPrefix);
        if (subIdx > 0) {
            String mediaToken = rest.substring(0, subIdx);
            String subRest = rest.substring(subIdx + subPrefix.length());
            int ss = subRest.indexOf('/');
            if (ss <= 0 || ss >= subRest.length() - 1) {
                sendText(out, 404, "Not Found", "字幕文件不存在或已失效");
                return;
            }
            String subToken = subRest.substring(0, ss);
            String filename = subRest.substring(ss + 1);
            if (filename.indexOf('/') >= 0 || filename.indexOf('\\') >= 0 || filename.contains("..")
                    || mediaToken.length() < 16 || mediaToken.length() > 128
                    || subToken.length() < 16 || subToken.length() > 128) {
                sendText(out, 403, "Forbidden", "字幕访问被拒绝");
                return;
            }
            LanCastBridge.TokenMedia tm = LanCastBridge.lookupSubtitleToken(mediaToken, subToken, filename);
            if (tm == null || tm.file == null || !tm.file.isFile()) {
                sendText(out, 404, "Not Found", "字幕文件不存在或已失效");
                return;
            }
            // 契约 §2：字幕按 application/octet-stream 返回（不带 charset，避免误标 GBK 文件）。
            sendFile(out, method, tm.file, tm.filename, false, hd == null ? null : hd.get("range"));
            return;
        }
        int slash = rest.indexOf('/');
        if (slash <= 0 || slash >= rest.length() - 1) {
            sendText(out, 404, "Not Found", "投屏媒体不存在或已失效");
            return;
        }
        String token = rest.substring(0, slash);
        String filename = rest.substring(slash + 1);
        if (filename.indexOf('/') >= 0 || filename.indexOf('\\') >= 0 || filename.contains("..")
                || token.length() < 16 || token.length() > 128) {
            sendText(out, 403, "Forbidden", "投屏媒体访问被拒绝");
            return;
        }
        LanCastBridge.TokenMedia tm = LanCastBridge.lookupToken(token, filename);
        if (tm == null || tm.file == null || !tm.file.isFile()) {
            sendText(out, 404, "Not Found", "投屏媒体不存在或已失效");
            return;
        }
        sendFile(out, method, tm.file, tm.filename, true, hd == null ? null : hd.get("range"));
    }

    private static java.io.File safeResolve(java.io.File root, String rel) {
        try {
            String r = rel == null ? "" : rel;
            while (r.startsWith("/")) r = r.substring(1);
            if (r.indexOf('\0') >= 0) return null;
            String[] segs = r.split("/");
            for (String seg : segs) {
                if (seg.equals("..") || seg.equals(".")) return null;
            }
            java.io.File f = r.isEmpty() ? root : new java.io.File(root, r);
            String rc = root.getCanonicalPath();
            String fc = f.getCanonicalPath();
            if (!fc.equals(rc) && !fc.startsWith(rc + java.io.File.separator)) return null;
            return f;
        } catch (Throwable e) {
            return null;
        }
    }

    private static void collectShareDirs(java.io.File root, java.io.File dir, String rel,
                                         List<String> out, java.util.HashSet<String> visited) {
        if (out.size() >= 300) return;
        try {
            String rc = root.getCanonicalPath();
            String dc = dir.getCanonicalPath();
            if (!dc.equals(rc) && !dc.startsWith(rc + java.io.File.separator)) return;
            if (!visited.add(dc)) return;
            java.io.File[] kids = dir.listFiles();
            if (kids == null) return;
            List<java.io.File> ds = new ArrayList<>();
            for (java.io.File k : kids) {
                if (k.isDirectory() && !TRASH_DIR.equals(k.getName()) && !UPLOAD_DIR.equals(k.getName())) ds.add(k);
            }
            Collections.sort(ds, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (java.io.File k : ds) {
                if (out.size() >= 300) return;
                String nr = rel.isEmpty() ? k.getName() : rel + "/" + k.getName();
                out.add(nr);
                collectShareDirs(root, k, nr, out, visited);
            }
        } catch (Throwable ignored) {}
    }

    private static String urlEnc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (Throwable e) {
            return s == null ? "" : s;
        }
    }

    private static String encodePath(String rel) {
        StringBuilder sb = new StringBuilder();
        for (String seg : rel.split("/")) {
            if (seg.isEmpty()) continue;
            sb.append('/').append(urlEnc(seg));
        }
        return sb.toString();
    }

    private static String dirHtml(java.io.File root, java.io.File dir, String rel, String query) {
        String cleanRel = cleanRel(rel);
        String base = "/files/" + (cleanRel.isEmpty() ? "" : encodePath(cleanRel).substring(1) + "/");
        String where = cleanRel.isEmpty() ? "/root/share" : "/root/share/" + cleanRel;
        String uploadAction = "/files/upload" + (cleanRel.isEmpty() ? "" : "?dir=" + urlEnc(cleanRel));
        Map<String, String> q = parseUrlEncoded(query);
        String uploaded = q.get("up");
        String skipped = q.get("skip");
        String kw = q.get("q") == null ? "" : q.get("q").trim();
        if (kw.length() > 80) kw = kw.substring(0, 80);
        String sort = q.get("sort") == null ? "name" : q.get("sort");
        if (!"name".equals(sort) && !"size".equals(sort) && !"time".equals(sort)) sort = "name";
        String order = q.get("order") == null ? "" : q.get("order");
        if (!"asc".equals(order) && !"desc".equals(order)) order = "time".equals(sort) ? "desc" : "asc";
        StringBuilder sb = new StringBuilder(3072);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>共享文件夹 · Debian 环境</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:880px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append("table{width:100%;border-collapse:collapse}td{padding:10px 6px;border-bottom:1px solid #eef1f7;font-size:14px}")
                .append("td.sz{text-align:right;color:#657086;white-space:nowrap;font-size:12.5px}")
                .append("td.act{text-align:right;white-space:nowrap;width:1%}")
                .append("td.ck{width:1%;padding-right:2px;text-align:center}td.ck input{width:16px;height:16px;vertical-align:middle}")
                .append("tr.hdr td{font-size:12px;color:#8791a5;font-weight:600;padding-top:4px;padding-bottom:6px}")
                .append("button.zip{background:#19934f;padding:8px 12px;font-size:13px}")
                .append(".chunkbar{height:10px;background:#e8eef9;border-radius:999px;overflow:hidden;max-width:560px}.chunkbar>div{height:100%;width:0;background:#2456d6;transition:width .2s}.chunkup{width:100%;margin-top:10px;padding-top:10px;border-top:1px dashed #d9e2f0}")
                .append(".bar{display:flex;flex-wrap:wrap;gap:8px;align-items:center;justify-content:space-between;margin-bottom:8px}")
                .append(".pills{display:flex;gap:6px;flex-wrap:wrap;align-items:center}.pill{display:inline-block;background:#eef3ff;color:#2456d6;border-radius:999px;padding:6px 11px;font-size:12.5px}.pill.on{background:#2456d6;color:#fff}")
                .append(".bar input[type=text]{width:170px}.bar button.dir{padding:8px 12px}")
                .append(".card{overflow-x:auto}")
                .append(".up{background:#f7fdf9;border-color:#bfe3cc;display:flex;gap:10px;flex-wrap:wrap;align-items:center}")
                .append(".tools{display:flex;gap:10px;flex-wrap:wrap;align-items:center;justify-content:space-between;margin-top:10px;padding-top:10px;border-top:1px dashed #e0e6f0}")
                .append("form.inline{display:inline-flex;gap:6px;align-items:center;margin:0}")
                .append("input[type=file]{font-size:13px}input[type=text]{padding:8px 10px;border:1px solid #d5dcea;border-radius:9px;font-size:13px;width:150px;outline:none}")
                .append("select{padding:8px 8px;border:1px solid #d5dcea;border-radius:9px;font-size:13px;background:#fff;max-width:220px;outline:none}")
                .append("button{background:#19934f;color:#fff;border:0;border-radius:9px;padding:9px 16px;font-size:14px;cursor:pointer}")
                .append("button.dir{background:#2456d6;padding:8px 12px;font-size:13px}button.move{background:#2456d6;padding:8px 12px;font-size:13px}button.copy{background:#19934f;padding:8px 12px;font-size:13px}button.renameb{background:#657086;padding:8px 12px;font-size:13px}button.unzipb{background:#0f7b8a;padding:8px 12px;font-size:13px}button.zipc{background:#19934f;padding:8px 12px;font-size:13px}input[type=text].zn{width:168px;padding:7px 8px}input[type=text].rn{width:86px;padding:7px 8px}button.danger{background:#d64545;padding:6px 10px;font-size:12.5px}button.batchdel{background:#d64545;padding:8px 12px;font-size:13px}")
                .append("button.rename{background:#657086;padding:6px 10px;font-size:12.5px;margin-right:6px}button.unzip{background:#0f7b8a;padding:6px 10px;font-size:12.5px;margin-right:6px}.mini{display:inline-block;background:#eef3ff;color:#2456d6;border-radius:8px;padding:6px 10px;font-size:12.5px;margin-right:6px}")
                .append(".thumb{width:44px;height:44px;object-fit:cover;border-radius:8px;border:1px solid #e3e8f2;vertical-align:middle;margin-right:8px;background:#fff}")
                .append(".banner{background:#e9f8ef;border:1px solid #bfe3cc;color:#166534;border-radius:12px;padding:11px 14px;margin-top:12px;font-size:14px;line-height:1.5}")
                .append(".banner.warn{background:#fff8e6;border-color:#f1d58a;color:#7a5600}")
                .append(".muted{color:#657086;font-size:12.5px;line-height:1.6}h1{font-size:20px;margin:0 0 4px}")
                .append("@media(max-width:560px){html,body{overflow-x:hidden}.wrap{padding:14px 8px 28px;box-sizing:border-box;width:100%}.card{padding:10px}")
                .append("@media(max-width:560px){.up{display:block}.up form{width:100%!important;flex-wrap:wrap!important;gap:8px!important;box-sizing:border-box}.up form button{width:100%;box-sizing:border-box}.up form input[type=file]{max-width:100%}.up form span{display:block;flex-basis:100%}}")
                .append("@media(max-width:560px){table,tbody{display:block}tr{display:flex;flex-wrap:wrap;align-items:center;border-bottom:1px solid #eef1f7;padding:7px 0}td{display:block;border:0;padding:3px 4px;font-size:13px}tr.hdr td:nth-child(3),tr.hdr td:nth-child(4){display:none}td.ck{flex:0 0 24px}td:nth-child(2){flex:1;min-width:0;word-break:break-word}td.sz{flex:0 0 auto;text-align:right;padding-left:8px}td.act{flex:0 0 100%;text-align:left;padding-left:28px;white-space:normal}.act .mini,.act button{font-size:11.5px;padding:5px 8px;margin-right:4px;margin-top:3px}.act form.inline{margin-right:4px;margin-top:3px}input[type=text]{width:118px;max-width:48%;box-sizing:border-box}button.zip{padding:7px 10px;font-size:12px}.tools{gap:8px}.tools select{max-width:100%}.muted{word-break:break-word}}")
                .append("@media(max-width:560px){.bar{align-items:stretch;gap:8px}.bar form.inline{width:100%;flex-wrap:wrap;gap:6px}.bar input[type=text]{flex:1;width:auto;max-width:none;min-width:0}.pills{width:100%}.pill{padding:6px 10px;font-size:12px}.bar button.dir{padding:7px 12px;font-size:12.5px}}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>共享文件夹</h1><div class=\"muted\">手机内路径 ").append(esc(where))
                .append(" · <a href=\"/\">← 返回内网服务台</a></div>");
        if (uploaded != null && uploaded.matches("[0-9]+") && !"0".equals(uploaded)) {
            sb.append("<div class=\"banner\">✓ 已上传 ").append(esc(uploaded)).append(" 个文件到当前目录</div>");
        }
        if (skipped != null && !skipped.trim().isEmpty()) {
            sb.append("<div class=\"banner warn\">以下文件未上传：").append(esc(skipped.trim())).append("</div>");
        }
        if ("1".equals(q.get("trash"))) {
            String tn = q.get("n");
            if (tn != null && tn.matches("[0-9]+") && tn.length() <= 3 && Integer.parseInt(tn) >= 1 && Integer.parseInt(tn) <= 200) {
                sb.append("<div class=\"banner\">✓ 已将 ").append(tn).append(" 项移入回收站，可恢复或永久删除 · <a href=\"/files/trash\">打开回收站</a></div>");
            } else {
                sb.append("<div class=\"banner\">✓ 已移入回收站，可恢复或永久删除 · <a href=\"/files/trash\">打开回收站</a></div>");
            }
        }
        if ("1".equals(q.get("restored"))) {
            sb.append("<div class=\"banner\">✓ 已从回收站恢复到原路径</div>");
        }
        if ("1".equals(q.get("moved"))) {
            String mn = q.get("n");
            if (mn != null && mn.matches("[0-9]+") && mn.length() <= 3 && Integer.parseInt(mn) >= 1 && Integer.parseInt(mn) <= 200) {
                sb.append("<div class=\"banner\">✓ 已将 ").append(mn).append(" 项移动到当前目录</div>");
            }
        }
        if ("1".equals(q.get("copied"))) {
            String cn = q.get("n");
            if (cn != null && cn.matches("[0-9]+") && cn.length() <= 3 && Integer.parseInt(cn) >= 1 && Integer.parseInt(cn) <= 200) {
                sb.append("<div class=\"banner\">✓ 已将 ").append(cn).append(" 项复制到当前目录</div>");
            }
        }
        if ("1".equals(q.get("renamed"))) {
            String rn = q.get("n");
            if (rn != null && rn.matches("[0-9]+") && rn.length() <= 3 && Integer.parseInt(rn) >= 1 && Integer.parseInt(rn) <= 200) {
                sb.append("<div class=\"banner\">✓ 已批量重命名 ").append(rn).append(" 项</div>");
            }
        }
        if ("1".equals(q.get("unzipped"))) {
            String un = q.get("n");
            String uf = q.get("folder") == null ? "" : q.get("folder").trim();
            if (uf.length() > 120) uf = uf.substring(0, 120);
            String nLabel = (un != null && un.matches("[0-9]+") && un.length() <= 4 && Integer.parseInt(un) <= MAX_UNZIP_ENTRIES) ? un : "0";
            sb.append("<div class=\"banner\">✓ 已解压 ").append(nLabel).append(" 个文件到文件夹「").append(esc(uf)).append("」</div>");
        }
        if ("1".equals(q.get("unzippedmany"))) {
            String uz = q.get("n");
            String ufiles = q.get("files");
            if (uz != null && uz.matches("[0-9]+") && uz.length() <= 3 && Integer.parseInt(uz) >= 1 && Integer.parseInt(uz) <= 50) {
                String fl = (ufiles != null && ufiles.matches("[0-9]+") && ufiles.length() <= 7) ? ufiles : "0";
                sb.append("<div class=\"banner\">✓ 已批量解压 ").append(uz).append(" 个压缩包（共 ").append(fl).append(" 个文件）到各自同名文件夹</div>");
            }
        }
        if ("1".equals(q.get("zipped"))) {
            String zn = q.get("name") == null ? "" : q.get("name").trim();
            if (zn.length() > 120) zn = zn.substring(0, 120);
            String znCount = q.get("n");
            String cnt = (znCount != null && znCount.matches("[0-9]+") && znCount.length() <= 3 && Integer.parseInt(znCount) <= 200) ? znCount : "0";
            sb.append("<div class=\"banner\">✓ 已将 ").append(cnt).append(" 项打包为 ZIP：").append(esc(zn)).append("（可在列表中解压或下载）</div>");
        }
        sb.append("<div class=\"card up\"><form id=\"upForm\" method=\"post\" action=\"").append(attr(uploadAction))
                .append("\" enctype=\"multipart/form-data\" style=\"display:flex;gap:10px;flex-wrap:wrap;align-items:center;width:100%\"")
                .append(" onsubmit=\"var b=this.querySelector('button');if(b){b.disabled=true;b.textContent='上传中…';}return true;\">")
                .append("<input type=\"file\" id=\"upFile\" name=\"file\" multiple required onchange=\"upInfo()\"> <button type=\"submit\">批量上传到当前目录</button>")
                .append("<span id=\"pickInfo\" class=\"muted\">可一次选多个文件 · 单文件上限 32 MB · 整批上限 64 MB · 保存在 ").append(esc(where)).append("</span></form>")
                .append("<div class=\"chunkup\"><form id=\"chunkForm\" onsubmit=\"return submitChunked(event)\" style=\"display:flex;gap:10px;flex-wrap:wrap;align-items:center\">")
                .append("<input type=\"hidden\" id=\"chunkDir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"file\" id=\"chunkFile\" aria-label=\"选择大文件\" required> <button class=\"zip\" id=\"chunkBtn\" type=\"submit\">分片上传大文件</button> <button class=\"zip\" id=\"chunkPause\" type=\"button\" disabled style=\"background:#64748b\">暂停</button>")
                .append("<span class=\"muted\">单文件最大 1 GB · 每片 4 MB · 逐片上传并显示进度 · 保存在 ").append(esc(where)).append("</span></form>")
                .append("<div id=\"chunkProgWrap\" style=\"display:none;margin-top:8px\"><div class=\"chunkbar\"><div id=\"chunkBar\"></div></div><div id=\"chunkMsg\" class=\"muted\" style=\"margin-top:6px\"></div></div></div></div>");
        sb.append("<div class=\"card\"><div class=\"muted\" style=\"margin-bottom:8px\">当前目录：").append(esc(where)).append("</div>");
        // 3.5.43：当前目录名称搜索 + 按名称 / 大小 / 修改时间排序
        sb.append("<div class=\"bar\"><form class=\"inline\" method=\"get\" action=\"").append(attr(base)).append("\">")
                .append("<input type=\"hidden\" name=\"sort\" value=\"").append(attr(sort)).append("\">")
                .append("<input type=\"hidden\" name=\"order\" value=\"").append(attr(order)).append("\">")
                .append("<input type=\"text\" name=\"q\" value=\"").append(attr(kw)).append("\" placeholder=\"搜索当前目录文件名\" maxlength=\"80\">")
                .append("<button class=\"dir\" type=\"submit\">搜索</button>");
        if (!kw.isEmpty()) {
            sb.append("<a class=\"mini\" href=\"").append(attr(dirViewUrl(base, "", sort, order))).append("\">× 清除</a>");
        }
        sb.append("</form><div class=\"pills\">");
        String[][] sortOpts = {{"name", "名称"}, {"size", "大小"}, {"time", "修改时间"}};
        for (String[] opt : sortOpts) {
            String sk = opt[0];
            String arrow = sk.equals(sort) ? ("asc".equals(order) ? " ↑" : " ↓") : "";
            String nextOrder = sk.equals(sort) ? ("asc".equals(order) ? "desc" : "asc") : ("time".equals(sk) ? "desc" : "asc");
            sb.append("<a class=\"pill").append(sk.equals(sort) ? " on" : "").append("\" href=\"")
                    .append(attr(dirViewUrl(base, kw, sk, nextOrder))).append("\">").append(opt[1]).append(arrow).append("</a>");
        }
        sb.append("</div></div><table>");
        if (!cleanRel.isEmpty()) {
            int slash = cleanRel.lastIndexOf('/');
            String parent = slash > 0 ? cleanRel.substring(0, slash) : "";
            sb.append("<tr><td class=\"ck\"></td><td colspan=\"3\"><a href=\"/files/")
                    .append(parent.isEmpty() ? "" : encodePath(parent).substring(1) + "/")
                    .append("\">📁 .. 上一级</a></td></tr>");
        }
        java.io.File[] kids = dir.listFiles();
        List<java.io.File> all = new ArrayList<>();
        if (kids != null) for (java.io.File k : kids) {
            if (TRASH_DIR.equals(k.getName()) || UPLOAD_DIR.equals(k.getName())) continue;
            all.add(k);
        }
        int totalCount = all.size();
        if (!kw.isEmpty()) {
            String lkw = kw.toLowerCase(java.util.Locale.ROOT);
            List<java.io.File> matched = new ArrayList<>();
            for (java.io.File k : all) {
                if (k.getName().toLowerCase(java.util.Locale.ROOT).contains(lkw)) matched.add(k);
            }
            all = matched;
        }
        final String sortKey = sort;
        final boolean desc = "desc".equals(order);
        Collections.sort(all, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
            int c;
            if ("size".equals(sortKey)) {
                c = Long.compare(a.isDirectory() ? 0L : a.length(), b.isDirectory() ? 0L : b.length());
            } else if ("time".equals(sortKey)) {
                c = Long.compare(a.lastModified(), b.lastModified());
            } else {
                c = a.getName().compareToIgnoreCase(b.getName());
            }
            if (desc) c = -c;
            if (c == 0) c = a.getName().compareToIgnoreCase(b.getName());
            return c;
        });
        if (!kw.isEmpty()) {
            sb.append("<div class=\"muted\" style=\"margin-bottom:6px\">搜索「").append(esc(kw)).append("」：显示 ")
                    .append(all.size()).append(" / 共 ").append(totalCount).append(" 项</div>");
        } else {
            String sortName = "size".equals(sort) ? "大小" : ("time".equals(sort) ? "修改时间" : "名称");
            sb.append("<div class=\"muted\" style=\"margin-bottom:6px\">共 ").append(totalCount).append(" 项 · 按").append(sortName)
                    .append("排序（").append("asc".equals(order) ? "升序" : "降序").append("）</div>");
        }
        sb.append("<tr class=\"hdr\"><td class=\"ck\"><input type=\"checkbox\" id=\"ckAll\" onclick=\"toggleAll(this)\" title=\"全选当前目录\"></td>")
                .append("<td>名称</td><td class=\"sz\">大小</td><td class=\"act\">操作</td></tr>");
        if (all.isEmpty()) {
            if (totalCount == 0) {
                sb.append("<tr><td colspan=\"4\" class=\"muted\">这个目录还是空的，上面选个文件传到手机，或在下方新建文件夹。</td></tr>");
            } else {
                sb.append("<tr><td colspan=\"4\" class=\"muted\">没有匹配「").append(esc(kw)).append("」的文件或文件夹 · <a href=\"")
                        .append(attr(dirViewUrl(base, "", sort, order))).append("\">清除搜索</a></td></tr>");
            }
        } else {
            for (java.io.File k : all) {
                String name = k.getName();
                String url = base + urlEnc(name);
                if (k.isDirectory()) url += "/";
                String itemRel = cleanRel.isEmpty() ? name : cleanRel + "/" + name;
                boolean img = !k.isDirectory() && imageMime(name) != null;
                boolean media = !k.isDirectory() && mediaMime(name) != null;
                sb.append("<tr><td class=\"ck\"><input type=\"checkbox\" name=\"ck\" value=\"").append(attr(itemRel)).append("\" onclick=\"syncAll()\" title=\"选择 ").append(attr(name)).append("\"></td><td>");
                if (img) {
                    String imgUrl = base + urlEnc(name) + "?inline=1";
                    sb.append("<img class=\"thumb\" loading=\"lazy\" src=\"").append(attr(imgUrl)).append("\" alt=\"\">");
                }
                sb.append(k.isDirectory() ? "📁 " : (img ? "" : (media ? (mediaMime(name).startsWith("video/") ? "🎬 " : "🎵 ") : "📄 ")))
                        .append("<a href=\"").append(attr(url)).append("\">").append(esc(name))
                        .append(k.isDirectory() ? "/" : "").append("</a></td><td class=\"sz\">")
                        .append(k.isDirectory() ? "文件夹" : humanSize(k.length())).append("</td><td class=\"act\">");
                if (img || media) {
                    sb.append("<a class=\"mini\" href=\"/files/preview?path=").append(attr(urlEnc(itemRel))).append("\">").append(img ? "预览" : "播放").append("</a>");
                }
                if (!k.isDirectory()) {
                    sb.append("<a class=\"mini\" href=\"/files/edit?path=").append(attr(urlEnc(itemRel))).append("\">编辑</a>");
                    sb.append("<a class=\"mini\" href=\"/files/download?path=").append(attr(urlEnc(itemRel))).append("\">下载</a>");
                    if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".zip") && name.length() > 4) {
                        String folderName = name.substring(0, name.length() - 4);
                        sb.append("<a class=\"mini\" href=\"/files/zip-info?dir=").append(attr(urlEnc(cleanRel)))
                                .append("&amp;path=").append(attr(urlEnc(itemRel))).append("\">内容</a>");
                        sb.append("<form class=\"inline\" method=\"post\" action=\"/files/unzip\" onsubmit=\"return confirm('确定解压 ")
                                .append(esc(jsStr(name))).append(" 到同名文件夹「").append(esc(jsStr(folderName))).append("」？')\">")
                                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                                .append("<input type=\"hidden\" name=\"path\" value=\"").append(attr(itemRel)).append("\">")
                                .append("<button class=\"unzip\" type=\"submit\">解压</button></form>");
                    }
                } else {
                    sb.append("<a class=\"mini\" href=\"/files/download?path=").append(attr(urlEnc(itemRel))).append("\">打包 ZIP</a>");
                }
                sb.append("<form class=\"inline\" method=\"post\" action=\"/files/rename\" data-old=\"").append(attr(name))
                        .append("\" onsubmit=\"var n=prompt('重命名', this.dataset.old); if(n===null) return false; n=n.trim(); if(!n){alert('名称不能为空');return false;} this.elements['name'].value=n; return true;\">")
                        .append("<input type=\"hidden\" name=\"path\" value=\"").append(attr(itemRel)).append("\">")
                        .append("<input type=\"hidden\" name=\"name\" value=\"\">")
                        .append("<button class=\"rename\" type=\"submit\">重命名</button></form>")
                        .append("<form class=\"inline\" method=\"post\" action=\"/files/delete\" onsubmit=\"return confirm('确定删除 ")
                        .append(esc(jsStr(name))).append(" ？").append(k.isDirectory() ? "文件夹会连同里面内容一起移入回收站，可恢复。" : "将移入回收站，可恢复。").append("')\">")
                        .append("<input type=\"hidden\" name=\"path\" value=\"").append(attr(itemRel)).append("\">")
                        .append("<button class=\"danger\" type=\"submit\">删除</button></form></td></tr>");
            }
        }
        int trashN = trashSlots(trashRoot(root)).size();
        sb.append("</table>")
                .append("<div class=\"tools\"><form class=\"inline\" id=\"zipForm\" method=\"post\" action=\"/files/download-batch\" target=\"zipFrame\" onsubmit=\"return submitZip()\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"zipItems\" value=\"\">")
                .append("<button class=\"zip\" id=\"zipBtn\" type=\"submit\">打包下载选中项（ZIP）</button></form>")
                .append("<button class=\"zip\" id=\"slideBtn\" type=\"button\" onclick=\"startSlides()\">图片轮播投屏</button>")
                .append("<button class=\"zip\" id=\"queueSlideAdd\" type=\"button\" onclick=\"addQueue('slide')\">加入轮播清单</button>")
                .append("<button class=\"zip\" id=\"queueSlideStart\" type=\"button\" onclick=\"startSlideQueue()\">开始轮播清单</button>")
                .append("<button class=\"zip\" id=\"queueAudioAdd\" type=\"button\" onclick=\"addQueue('audio')\">加入音频队列</button>")
                .append("<button class=\"zip\" id=\"queueClear\" type=\"button\" onclick=\"clearQueues()\">清空跨目录队列</button>")
                .append("<span class=\"muted\" id=\"queueInfo\"></span>")
                .append("<form class=\"inline\" id=\"unzipBatchForm\" method=\"post\" action=\"/files/unzip-batch\" onsubmit=\"return submitUnzipBatch()\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"unzipItems\" value=\"\">")
                .append("<button class=\"unzipb\" id=\"unzipBatchBtn\" type=\"submit\">批量解压选中项</button></form>")
                .append("<form class=\"inline\" id=\"zipCreateForm\" method=\"post\" action=\"/files/zip-create\" onsubmit=\"return submitZipCreate()\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"zcItems\" value=\"\">")
                .append("<input type=\"text\" class=\"zn\" name=\"name\" id=\"zipCreateName\" placeholder=\"压缩包名（默认 打包.zip）\" maxlength=\"100\" aria-label=\"压缩包名称\">")
                .append("<button class=\"zipc\" id=\"zipCreateBtn\" type=\"submit\">打包为 ZIP</button></form>")
                .append("<form class=\"inline\" id=\"delForm\" method=\"post\" action=\"/files/batch-delete\" onsubmit=\"return submitBatchDelete()\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"delItems\" value=\"\">")
                .append("<button class=\"batchdel\" id=\"delBtn\" type=\"submit\">批量移入回收站</button></form>");
        sb.append("<form class=\"inline\" id=\"moveForm\" method=\"post\" action=\"/files/move-batch\" onsubmit=\"return submitTransfer(event)\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"moveItems\" value=\"\">")
                .append("<select name=\"dest\" id=\"moveDest\" aria-label=\"目标目录\"><option value=\"\" disabled selected>选择目标目录…</option>");
        if (!cleanRel.isEmpty()) {
            sb.append("<option value=\"/\">根目录（/root/share）</option>");
        }
        List<String> moveTargets = new ArrayList<>();
        collectShareDirs(root, root, "", moveTargets, new java.util.HashSet<>());
        Collections.sort(moveTargets, String.CASE_INSENSITIVE_ORDER);
        int shownTargets = 0;
        for (String t : moveTargets) {
            if (t.equals(cleanRel)) continue;
            sb.append("<option value=\"").append(attr(t)).append("\">/root/share/").append(esc(t)).append("</option>");
            if (++shownTargets >= 300) break;
        }
        sb.append("</select><button class=\"move\" id=\"moveBtn\" type=\"submit\">移动到…</button><button class=\"copy\" id=\"copyBtn\" type=\"submit\" formaction=\"/files/copy-batch\">复制到…</button></form>")
                .append("<form class=\"inline\" id=\"renameBatchForm\" method=\"post\" action=\"/files/rename-batch\" onsubmit=\"return submitRenameBatch()\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"hidden\" name=\"items\" id=\"renameItems\" value=\"\">")
                .append("<input type=\"text\" class=\"rn\" name=\"prefix\" id=\"renamePrefix\" placeholder=\"前缀\" maxlength=\"40\" aria-label=\"批量重命名前缀\">")
                .append("<input type=\"text\" class=\"rn\" name=\"suffix\" id=\"renameSuffix\" placeholder=\"后缀\" maxlength=\"40\" aria-label=\"批量重命名后缀\">")
                .append("<button class=\"renameb\" id=\"renameBatchBtn\" type=\"submit\">批量重命名</button></form>")
                .append("<a class=\"mini\" href=\"/files/download?path=").append(attr(urlEnc(cleanRel)))
                .append("\">📦 打包下载当前目录（ZIP）</a>")
                .append("<form class=\"inline\" method=\"post\" action=\"/files/mkdir\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"text\" name=\"name\" placeholder=\"新文件夹名\" maxlength=\"80\" required>")
                .append("<button class=\"dir\" type=\"submit\">新建文件夹</button></form>")
                .append("<form class=\"inline\" method=\"post\" action=\"/files/newfile\">")
                .append("<input type=\"hidden\" name=\"dir\" value=\"").append(attr(cleanRel)).append("\">")
                .append("<input type=\"text\" name=\"name\" placeholder=\"新文件名\" maxlength=\"80\" required>")
                .append("<button class=\"dir\" type=\"submit\">新建文本文件</button></form>")
                .append("<a class=\"mini\" href=\"/files/trash\">🗑 回收站（").append(trashN).append("）</a>")
                .append("<span class=\"muted\">删除会先移入回收站，可恢复或永久删除</span></div></div>")
                .append("<div class=\"muted\" style=\"margin-top:14px\">上传区支持普通批量上传（单文件 32 MB / 整批 64 MB）与「分片上传大文件」（每片 4 MB、单文件最大 1 GB，显示进度，网络异常自动重试）；按名称 / 大小 / 修改时间升序或降序排序；删除的文件 / 文件夹会先移入回收站，可随时恢复或永久删除；可新建文本文件（未写后缀自动补 .txt）并直接进入在线编辑；支持一次选择多个文件批量上传；可勾选多个文件 / 文件夹后点「打包下载选中项（ZIP）」一次下载，也可点「批量移入回收站」一次移入回收站（可恢复），或勾选后选择目标目录点「移动到…」跨目录整理文件 / 文件夹，或点「复制到…」在目标目录生成副本（两种操作的目标同名冲突都会整批拒绝、不会覆盖，复制失败自动回滚）；也可填写前缀/后缀后点「批量重命名」给选中项统一加前缀或后缀（后缀加在完整文件名末尾，同名冲突整批拒绝）；.zip 文件行内会显示「内容」与「解压」，「内容」可先在线查看压缩包条目清单与安全检查结果（只读元信息、不解压），「解压」可解压到当前目录下的同名文件夹（防越界路径、同名冲突 409 不覆盖、失败自动回滚，上限 2000 个条目 / 512 MB），也可勾选多个 .zip 文件后点「批量解压选中项」一次解压到各自同名文件夹（任一项失败整批回滚，最多 50 个）；也可勾选多个文件 / 文件夹、填写压缩包名后点「打包为 ZIP」在当前目录直接生成 ZIP 文件（默认名称 打包.zip，未写后缀自动补 .zip，同名冲突 409 不覆盖，上限 512 MB / 5000 个条目）；也可点单行「下载」/「打包 ZIP」或「打包下载当前目录」整体压缩（单次上限 512 MB / 5000 个条目，最多选 200 项）；图片（png / jpg / jpeg / gif / webp / bmp）会显示缩略图并可点「预览」看大图，音视频（mp4 / m4v / webm / ogv / mp3 / m4a / wav / ogg / flac / aac）可点「播放」在线预览并拖动进度；下载与音视频播放支持 HTTP Range 断点续传 / 分段加载（206 Partial Content），音视频预览页会列出同目录音视频（最多 100 项），可点「上一个 / 下一个」或在播放列表切换，勾选「播完自动播放下一个」后当前视频播完会自动连播下一项；播放器支持 0.5×–2× 倍速（记住选择）、按文件记忆播放进度并续播并显示「已从上次播放位置 … 继续」、播放模式（顺序播放 / 列表循环 / 单曲循环 / 随机播放）与从头播放；视频预览会自动匹配同目录同名 .srt / .vtt / .ass / .ssa 字幕（也支持「视频名.语言.srt」多字幕），在线转为 WebVTT，可在播放器下方切换或勾选关闭「显示字幕」，并可调字幕字号（小/中/大/特大）、颜色、背景、描边、垂直位置（默认下方 / 较高 / 居中 / 顶部）与时间轴偏移（±0.5 秒步进、最长 ±30 秒、一键归零，字号/颜色/背景/描边/位置记在本机浏览器，偏移按当前视频记忆）；视频播放页还支持网页全屏（点击「网页全屏」或按 F，Esc 退出）、画中画（P，浏览器支持时）、画面适配切换（完整显示 / 裁剪铺满 / 拉伸铺满，按 A 循环切换并记在本机浏览器）、画面亮度/对比度/饱和度调节（重置画面恢复默认，记在本机浏览器）、截取当前帧（点击「截取画面」或按 C，保存原始分辨率 PNG 并套用画面滤镜）与键盘快捷键：空格 播放/暂停、←/→ 快退/快进 5 秒、↑/↓ 音量、M 静音，音量与静音状态会记在本机浏览器；同目录播放列表支持按文件名搜索、按类型（全部 / 视频 / 音频）筛选与排序（名称 / 大小 / 修改时间，升降序，排序同时作用于上一个 / 下一个与顺序、列表循环播放）；上传/下载/编辑/管理都需要手机 App 里显示的账号 agentos 与随机密码；文本文件可在线编辑，保存直接覆盖原文件。</div>")
                .append("<iframe name=\"zipFrame\" style=\"display:none\"></iframe>")
                .append("<script>function upInfo(){var i=document.getElementById('upFile');var f=i&&i.files?i.files:[];var s=0;for(var k=0;k<f.length;k++)s+=f[k].size;var el=document.getElementById('pickInfo');if(!el)return;if(!f.length){el.textContent='可一次选多个文件 · 单文件上限 32 MB · 整批上限 64 MB';return;}el.textContent='已选 '+f.length+' 个文件 · '+(s>=1048576?(s/1048576).toFixed(1)+' MB':(s/1024).toFixed(0)+' KB');}")
                .append("function toggleAll(c){var a=document.querySelectorAll('input[name=ck]');for(var i=0;i<a.length;i++)a[i].checked=c.checked;}")
                .append("function syncAll(){var a=document.querySelectorAll('input[name=ck]');var all=document.getElementById('ckAll');if(!all)return;var n=0;for(var i=0;i<a.length;i++)if(a[i].checked)n++;all.checked=a.length>0&&n===a.length;all.indeterminate=n>0&&n<a.length;}")
                .append("function startSlides(){var a=document.querySelectorAll('input[name=ck]:checked');var imgs=[];var rx=/\\.(png|jpe?g|gif|webp|bmp)$/i;for(var i=0;i<a.length;i++){var v=a[i].value||'';if(rx.test(v))imgs.push(v);}if(!imgs.length){alert('请先勾选至少一张图片（png / jpg / jpeg / gif / webp / bmp）');return;}if(imgs.length>60)imgs=imgs.slice(0,60);location.href='/files/preview?path='+encodeURIComponent(imgs[0])+'&slide='+encodeURIComponent(imgs.join('\\n'));}")
                .append("var K_SLIDE_Q='agentos.cast.slideQueue',K_AUDIO_Q='agentos.cast.audioQueue';function readQ(k){try{var a=JSON.parse(localStorage.getItem(k)||'[]');return Array.isArray(a)?a.filter(function(x){return typeof x==='string'&&x;}):[];}catch(e){return [];}}function writeQ(k,a){try{localStorage.setItem(k,JSON.stringify((a||[]).slice(0,100)));}catch(e){}}function updateQueueUI(){var el=document.getElementById('queueInfo');if(el)el.textContent='轮播清单 '+readQ(K_SLIDE_Q).length+' 张 · 音频队列 '+readQ(K_AUDIO_Q).length+' 首（跨目录保存）';}function addQueue(kind){var a=document.querySelectorAll('input[name=ck]:checked');var rx=kind==='slide'?/\\.(png|jpe?g|gif|webp|bmp)$/i:/\\.(mp3|m4a|wav|ogg|flac|aac)$/i;var key=kind==='slide'?K_SLIDE_Q:K_AUDIO_Q;var arr=readQ(key),added=0;for(var i=0;i<a.length;i++){var v=a[i].value||'';if(rx.test(v)&&arr.indexOf(v)<0){arr.push(v);added++;}}arr=arr.slice(0,kind==='slide'?60:100);writeQ(key,arr);updateQueueUI();alert(added?('已加入 '+added+' 项，'+(kind==='slide'?'轮播清单':'音频队列')+'现有 '+arr.length+' 项；可切换目录继续添加'):(arr.length?('所选项已在队列中，当前共 '+arr.length+' 项'):'请先勾选符合类型的文件'));}function startSlideQueue(){var arr=readQ(K_SLIDE_Q);if(!arr.length){alert('轮播清单为空：请先勾选图片后点「加入轮播清单」，可跨目录多次添加');return;}location.href='/files/preview?path='+encodeURIComponent(arr[0])+'&slide='+encodeURIComponent(arr.join('\\n'));}function clearQueues(){if(!confirm('确定清空跨目录轮播清单与音频队列？'))return;writeQ(K_SLIDE_Q,[]);writeQ(K_AUDIO_Q,[]);updateQueueUI();}updateQueueUI();")
                .append("function submitZip(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要打包下载的文件或文件夹');return false;}var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);document.getElementById('zipItems').value=vals.join('\\n');var b=document.getElementById('zipBtn');if(b){b.disabled=true;b.textContent='正在打包…';setTimeout(function(){b.disabled=false;b.textContent='打包下载选中项（ZIP）';},3000);}return true;}")
                .append("function submitBatchDelete(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要移入回收站的文件或文件夹');return false;}if(!confirm('确定将选中的 '+a.length+' 项移入回收站？文件夹会连同里面内容一起移入，可恢复。'))return false;var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);document.getElementById('delItems').value=vals.join('\\n');var b=document.getElementById('delBtn');if(b){b.disabled=true;b.textContent='正在移入回收站…';setTimeout(function(){b.disabled=false;b.textContent='批量移入回收站';},3000);}return true;}")
                .append("function submitTransfer(e){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要移动或复制的文件或文件夹');return false;}var s=document.getElementById('moveDest');if(!s||!s.value){alert('请选择目标目录');return false;}var isCopy=e&&e.submitter&&e.submitter.id==='copyBtn';var verb=isCopy?'复制':'移动';var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);if(!confirm('确定将选中的 '+a.length+' 项'+verb+'到「'+s.options[s.selectedIndex].text+'」？'))return false;document.getElementById('moveItems').value=vals.join('\\n');var b=e&&e.submitter?e.submitter:document.getElementById('moveBtn');if(b){var orig=b.textContent;b.disabled=true;b.textContent=isCopy?'正在复制…':'正在移动…';setTimeout(function(){b.disabled=false;b.textContent=orig;},3000);}return true;}function submitRenameBatch(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要重命名的文件或文件夹');return false;}var p=document.getElementById('renamePrefix');var s=document.getElementById('renameSuffix');var pv=p?p.value.trim():'';var sv=s?s.value.trim():'';if(!pv&&!sv){alert('请填写要添加的前缀或后缀');return false;}var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);var desc='';if(pv)desc+='前缀「'+pv+'」';if(sv)desc+=(desc?'、':'')+'后缀「'+sv+'」';if(!confirm('确定给选中的 '+a.length+' 项添加'+desc+'？后缀会加在完整文件名末尾。'))return false;document.getElementById('renameItems').value=vals.join('\\n');var b=document.getElementById('renameBatchBtn');if(b){b.disabled=true;b.textContent='正在重命名…';setTimeout(function(){b.disabled=false;b.textContent='批量重命名';},3000);}return true;}function submitUnzipBatch(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要解压的 .zip 压缩包');return false;}var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);if(!confirm('确定解压选中的 '+a.length+' 项到各自同名文件夹？（每一项都必须是当前目录的 .zip 文件，任一项失败整批回滚）'))return false;document.getElementById('unzipItems').value=vals.join('\\n');var b=document.getElementById('unzipBatchBtn');if(b){b.disabled=true;b.textContent='正在批量解压…';setTimeout(function(){b.disabled=false;b.textContent='批量解压选中项';},3000);}return true;}function submitZipCreate(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要打包为 ZIP 的文件或文件夹');return false;}var ni=document.getElementById('zipCreateName');var nv=ni?ni.value.trim():'';if(!nv)nv='打包.zip';var vals=[];for(var i=0;i<a.length;i++)vals.push(a[i].value);if(!confirm('确定将选中的 '+a.length+' 项打包为 ZIP「'+nv+'」并保存在当前目录？'))return false;document.getElementById('zcItems').value=vals.join('\\n');var b=document.getElementById('zipCreateBtn');if(b){b.disabled=true;b.textContent='正在打包…';setTimeout(function(){b.disabled=false;b.textContent='打包为 ZIP';},3000);}return true;}</script>")
                .append("<script>function submitChunked(e){e.preventDefault();var inp=document.getElementById('chunkFile');if(!inp||!inp.files||!inp.files.length){alert('请选择要分片上传的大文件');return false;}var f=inp.files[0];if(f.size<=0){alert('不能上传空文件');return false;}if(f.size>1073741824){alert('单文件最大支持 1 GB');return false;}var dirEl=document.getElementById('chunkDir');var dir=dirEl?dirEl.value:'';var btn=document.getElementById('chunkBtn');var pauseBtn=document.getElementById('chunkPause');var wrap=document.getElementById('chunkProgWrap');var bar=document.getElementById('chunkBar');var msg=document.getElementById('chunkMsg');var CH=4*1024*1024;var total=Math.ceil(f.size/CH);var uid='';var idx=0;var attempts=0;var paused=false;var running=false;var inFlight=false;var xhr=null;btn.disabled=true;btn.textContent='上传中…';if(pauseBtn){pauseBtn.disabled=false;pauseBtn.textContent='暂停';}wrap.style.display='block';bar.style.width='0%';")
                .append("function sizeText(n){return n>=1048576?(n/1048576).toFixed(1)+' MB':Math.ceil(n/1024)+' KB';}")
                .append("function newId(){var s=(Date.now().toString(36)+Math.random().toString(36).slice(2)+Math.random().toString(36).slice(2)).toLowerCase().replace(/[^a-z0-9]/g,'');while(s.length<12)s+='0';return s.slice(0,32);}")
                .append("function fail(t){running=false;inFlight=false;xhr=null;msg.textContent='上传失败：'+t;btn.disabled=false;btn.textContent='分片上传大文件';if(pauseBtn){pauseBtn.disabled=true;pauseBtn.textContent='暂停';}}")
                .append("function progress(i,loaded){var done=Math.min(f.size,i*CH+loaded);var pct=Math.max(0,Math.min(100,Math.round(done*100/f.size)));bar.style.width=pct+'%';msg.textContent='正在上传 '+f.name+'（'+sizeText(f.size)+'）· '+pct+'% · 分片 '+(i+1)+' / '+total;}")
                .append("function showPaused(){var done=Math.min(f.size,idx*CH);var pct=Math.round(done*100/f.size);bar.style.width=pct+'%';msg.textContent='已暂停 · 已上传 '+pct+'%（'+sizeText(done)+' / '+sizeText(f.size)+'）· 点击「继续上传」从断点继续';}")
                .append("function abortSession(id,cb){try{var x=new XMLHttpRequest();x.open('POST','/files/upload-abort');x.setRequestHeader('Content-Type','application/x-www-form-urlencoded');x.timeout=10000;x.onload=x.onerror=x.ontimeout=function(){cb();};x.send('upload='+encodeURIComponent(id));}catch(err){cb();}}")
                .append("function retryOrFail(reason){if(!running)return;if(paused){showPaused();return;}if(attempts>=3){fail(reason+'（已重试 3 次）');return;}attempts++;msg.textContent='分片中断（'+reason+'），正在查询服务端已接收分片…';setTimeout(function(){if(!running)return;if(paused){showPaused();return;}var sx=new XMLHttpRequest();sx.open('GET','/files/upload-status?upload='+encodeURIComponent(uid));sx.timeout=15000;sx.onload=function(){if(!running)return;if(paused){showPaused();return;}var j=null;try{j=JSON.parse(sx.responseText);}catch(err){}if(sx.status===200&&j&&j.ok){if(j.exists&&j.received>0&&j.received<f.size&&j.received%CH===0){var ni=Math.floor(j.received/CH);if(ni!==idx){idx=ni;}msg.textContent='✓ 已从服务端断点恢复（已上传 '+Math.round(j.received*100/f.size)+'%），继续第 '+(idx+1)+' 片…';setTimeout(function(){if(running&&!paused)send();},300);return;}if(j.exists){abortSession(uid,function(){if(!running)return;if(paused){showPaused();return;}uid=newId();idx=0;msg.textContent='服务端会话异常，已重新开始分片上传…';setTimeout(function(){if(running&&!paused)send();},300);});return;}uid=newId();idx=0;msg.textContent='服务端未保存断点，重新从第 1 片开始…';setTimeout(function(){if(running&&!paused)send();},300);return;}retryOrFail('状态查询失败');};sx.onerror=sx.ontimeout=function(){retryOrFail('断点查询超时');};sx.send();},500);}")
                .append("function send(){if(!running)return;if(paused){showPaused();return;}if(idx>=total){bar.style.width='100%';msg.textContent='✓ 上传完成：'+f.name+'，正在刷新目录…';running=false;if(pauseBtn)pauseBtn.disabled=true;setTimeout(function(){location.href=location.pathname+'?up=1';},500);return;}var start=idx*CH;var end=Math.min(f.size,start+CH);var blob=f.slice(start,end);progress(idx,0);inFlight=true;xhr=new XMLHttpRequest();xhr.open('POST','/files/upload-chunk?dir='+encodeURIComponent(dir)+'&upload='+uid+'&index='+idx+'&total='+total+'&offset='+start+'&totalSize='+f.size+'&name='+encodeURIComponent(f.name));xhr.setRequestHeader('Content-Type','application/octet-stream');xhr.timeout=120000;xhr.upload.onprogress=function(ev){if(ev.lengthComputable&&!paused)progress(idx,ev.loaded);};xhr.onload=function(){var x=xhr;xhr=null;inFlight=false;var j=null;try{j=JSON.parse(x.responseText);}catch(err){}if(x.status===200&&j&&j.ok){attempts=0;idx++;if(idx>=total){bar.style.width='100%';msg.textContent='✓ 上传完成：'+(j.name?j.name:f.name)+'，正在刷新目录…';running=false;if(pauseBtn)pauseBtn.disabled=true;setTimeout(function(){location.href=location.pathname+'?up=1';},500);return;}if(paused){showPaused();return;}send();}else{var em=j&&j.error?j.error:('HTTP '+x.status);if(x.status===400||x.status===403||x.status===404||x.status===411||x.status===413){fail(em);}else{retryOrFail(em);}}};xhr.onerror=function(){xhr=null;inFlight=false;if(paused){showPaused();}else{retryOrFail('网络异常');}};xhr.ontimeout=function(){xhr=null;inFlight=false;if(paused){showPaused();}else{retryOrFail('请求超时');}};xhr.onabort=function(){xhr=null;inFlight=false;if(paused)showPaused();};xhr.send(blob);}")
                .append("if(pauseBtn){pauseBtn.onclick=function(){if(!running)return;if(!paused){paused=true;pauseBtn.textContent='继续上传';if(inFlight){msg.textContent='正在完成当前分片后暂停…';}else{showPaused();}}else{paused=false;pauseBtn.textContent='暂停';attempts=0;if(!inFlight){if(idx>=total){send();}else{msg.textContent='继续上传中…';send();}}}}}")
                .append("running=true;uid=newId();idx=0;send();return false;}</script>")
                .append("</div></body></html>");
        return sb.toString();
    }

    private static String cleanRel(String rel) {
        String r = rel == null ? "" : rel.trim();
        while (r.startsWith("/")) r = r.substring(1);
        while (r.endsWith("/")) r = r.substring(0, r.length() - 1);
        return r;
    }

    /** 3.5.138：投屏播放列表/下一项相对路径校验与解析；非法、越界、不存在或非媒体文件返回 null（不阻断主投屏）。 */
    private static File resolveCastPlaylistRel(File root, String rel) {
        if (root == null || rel == null) return null;
        String nRel = cleanRel(rel);
        boolean ok = !nRel.isEmpty() && !isTrashRel(nRel) && !nRel.equals(UPLOAD_DIR)
                && !nRel.startsWith(UPLOAD_DIR + "/") && !nRel.startsWith(TRASH_DIR + "/")
                && !nRel.equals(TRASH_DIR) && nRel.indexOf('\\') < 0 && !nRel.startsWith("/")
                && !nRel.contains("../") && !nRel.contains("/./");
        if (!ok) return null;
        File nf = safeResolve(root, nRel);
        if (nf == null || !nf.isFile()) return null;
        try {
            if (java.nio.file.Files.isSymbolicLink(nf.toPath())) return null;
            String rc = root.getCanonicalPath();
            String fc = nf.getCanonicalPath();
            if (!fc.startsWith(rc + File.separator)) return null;
        } catch (Throwable e) {
            return null;
        }
        return nf;
    }

    private static String dirUrl(String rel) {
        String c = cleanRel(rel);
        return "/files/" + (c.isEmpty() ? "" : encodePath(c).substring(1) + "/");
    }

    /** 3.5.43：目录页搜索 / 排序链接（保留关键字与排序状态） */
    private static String dirViewUrl(String base, String kw, String sort, String order) {
        StringBuilder u = new StringBuilder(base).append("?sort=").append(urlEnc(sort)).append("&order=").append(urlEnc(order));
        if (kw != null && !kw.isEmpty()) u.append("&q=").append(urlEnc(kw));
        return u.toString();
    }

    private static String jsStr(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'").replace("\r", "").replace("\n", " ");
    }

    private static Map<String, String> parseUrlEncoded(String body) {
        Map<String, String> m = new LinkedHashMap<>();
        if (body == null || body.isEmpty()) return m;
        for (String kv : body.split("&")) {
            if (kv.isEmpty()) continue;
            int eq = kv.indexOf('=');
            String k = eq >= 0 ? kv.substring(0, eq) : kv;
            String v = eq >= 0 ? kv.substring(eq + 1) : "";
            try {
                k = URLDecoder.decode(k, "UTF-8");
                v = URLDecoder.decode(v, "UTF-8");
            } catch (Throwable ignored) {}
            m.put(k, v);
        }
        return m;
    }

    private static Map<String, String> readForm(InputStream in, Map<String, String> hd) throws IOException {
        return readForm(in, hd, 16384);
    }

    private static Map<String, String> readForm(InputStream in, Map<String, String> hd, int max) throws IOException {
        long len;
        try {
            len = Long.parseLong(hd.getOrDefault("content-length", "-1"));
        } catch (Throwable e) {
            len = -1;
        }
        if (len <= 0 || len > max) return new LinkedHashMap<>();
        byte[] b = new byte[(int) len];
        int got = 0;
        while (got < b.length) {
            int n = in.read(b, got, b.length - got);
            if (n < 0) break;
            got += n;
        }
        return parseUrlEncoded(new String(b, 0, got, StandardCharsets.UTF_8));
    }

    private static void handleMkdir(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        String dirRel = cleanRel(form.get("dir"));
        java.io.File parent = safeResolve(root, dirRel);
        if (parent == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!parent.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String raw = form.get("name");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "文件夹名不能为空");
            return;
        }
        String name = sanitizeName(raw);
        if (TRASH_DIR.equals(name)) {
            sendText(out, 403, "Forbidden", "该名称为系统保留目录");
            return;
        }
        java.io.File dst = safeResolve(parent, name);
        if (dst == null) {
            sendText(out, 403, "Forbidden", "文件夹名不允许");
            return;
        }
        if (!dst.exists()) {
            if (!dst.mkdirs()) {
                sendText(out, 500, "Internal Error", "创建文件夹失败");
                return;
            }
        }
        dst.setReadable(true, false);
        dst.setExecutable(true, false);
        sendRedirect(out, dirUrl(dirRel));
    }

    /** 3.5.45：在共享文件夹当前目录新建文本文件并直接进入在线编辑（未写后缀自动补 .txt） */
    private static void handleNewFile(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        String dirRel = cleanRel(form.get("dir"));
        if (isTrashRel(dirRel)) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File parent = safeResolve(root, dirRel);
        if (parent == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!parent.isDirectory()) {
            sendText(out, 404, "Not Found", "当前目录不存在");
            return;
        }
        String raw = form.get("name");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "文件名不能为空");
            return;
        }
        String name = sanitizeName(raw);
        if (name.isEmpty()) {
            sendText(out, 400, "Bad Request", "文件名不合法");
            return;
        }
        if (!name.contains(".")) {
            if (name.length() > 116) name = name.substring(0, 116);
            name = name + ".txt";
        }
        if (TRASH_DIR.equals(name)) {
            sendText(out, 403, "Forbidden", "该名称为系统保留目录");
            return;
        }
        java.io.File dst = safeResolve(parent, name);
        if (dst == null) {
            sendText(out, 403, "Forbidden", "文件名不允许");
            return;
        }
        if (dst.exists()) {
            sendText(out, 409, "Conflict", "同名文件或文件夹已存在");
            return;
        }
        boolean created = false;
        try {
            created = dst.createNewFile();
            if (created) {
                try (OutputStream fo = new java.io.FileOutputStream(dst)) {
                    fo.write(new byte[0]);
                }
            }
        } catch (Throwable e) {
            if (created) dst.delete();
            sendText(out, 500, "Internal Error", "新建文件失败，请重试");
            return;
        }
        if (!created) {
            sendText(out, 409, "Conflict", "同名文件或文件夹已存在");
            return;
        }
        dst.setReadable(true, false);
        String newRel = dirRel.isEmpty() ? name : dirRel + "/" + name;
        sendRedirect(out, "/files/edit?path=" + urlEnc(newRel) + "&created=1");
    }

    private static void handleDelete(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        String rel = cleanRel(form.get("path"));
        if (rel.isEmpty()) {
            sendText(out, 403, "Forbidden", "不能删除共享根目录");
            return;
        }
        if (isTrashRel(rel)) {
            sendText(out, 403, "Forbidden", "不能通过删除接口操作回收站");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists()) {
            sendText(out, 404, "Not Found", "文件不存在");
            return;
        }
        // 3.5.44：删除改为移入共享根目录下的隐藏回收站，可恢复或永久删除
        java.io.File tRoot = trashRoot(root);
        if (!tRoot.isDirectory() && !tRoot.mkdirs()) {
            sendText(out, 500, "Internal Error", "无法创建回收站");
            return;
        }
        if (moveToTrash(tRoot, f, rel) == null) {
            sendText(out, 500, "Internal Error", "移入回收站失败，请重试");
            return;
        }
        int slash = rel.lastIndexOf('/');
        sendRedirect(out, dirUrl(slash > 0 ? rel.substring(0, slash) : "") + "?trash=1&n=1");
    }

    /** 3.5.44：共享文件夹回收站（删除移入、恢复、永久删除、清空） */
    private static final String TRASH_DIR = ".agentos-trash";

    private static boolean isTrashRel(String rel) {
        String c = cleanRel(rel);
        return c.equals(TRASH_DIR) || c.startsWith(TRASH_DIR + "/")
                || c.equals(UPLOAD_DIR) || c.startsWith(UPLOAD_DIR + "/");
    }

    private static java.io.File trashRoot(java.io.File shareRoot) {
        return new java.io.File(shareRoot, TRASH_DIR);
    }

    private static java.util.List<java.io.File> trashSlots(java.io.File tRoot) {
        java.util.List<java.io.File> slots = new ArrayList<>();
        java.io.File[] kids = tRoot.listFiles();
        if (kids != null) {
            for (java.io.File k : kids) {
                if (k.isDirectory() && k.getName().matches("[0-9]+-[0-9a-f]+")
                        && new java.io.File(k, "item").exists() && new java.io.File(k, "meta.txt").isFile()) {
                    slots.add(k);
                }
            }
        }
        slots.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return slots;
    }

    private static String trashMeta(java.io.File slot) {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(new java.io.File(slot, "meta.txt").toPath());
            return cleanRel(new String(b, StandardCharsets.UTF_8));
        } catch (Throwable e) {
            return "";
        }
    }

    private static String trashSlotId(String raw) {
        if (raw == null) return null;
        String id = raw.trim();
        return id.matches("[0-9]+-[0-9a-f]+") ? id : null;
    }

    private static void handleTrashPage(OutputStream out, Host h, String method, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        byte[] page = trashHtml(root, query).getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    private static String trashHtml(java.io.File root, String query) {
        Map<String, String> q = parseUrlEncoded(query);
        String msg = q.get("msg") == null ? "" : q.get("msg").trim();
        if (msg.length() > 200) msg = msg.substring(0, 200);
        java.io.File tRoot = trashRoot(root);
        java.util.List<java.io.File> slots = trashSlots(tRoot);
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.CHINA);
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>回收站 · 共享文件夹</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:880px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append("table{width:100%;border-collapse:collapse}td{padding:10px 6px;border-bottom:1px solid #eef1f7;font-size:14px;vertical-align:middle}")
                .append("td.sz{text-align:right;color:#657086;white-space:nowrap;font-size:12.5px}td.act{text-align:right;white-space:nowrap;width:1%}")
                .append("td.ck{width:1%;padding-right:2px;text-align:center}td.ck input{width:16px;height:16px;vertical-align:middle}")
                .append("tr.hdr td{font-size:12px;color:#8791a5;font-weight:600;padding-top:4px;padding-bottom:6px}")
                .append(".banner{background:#e9f8ef;border:1px solid #bfe3cc;color:#166534;border-radius:12px;padding:11px 14px;margin-top:12px;font-size:14px;line-height:1.5}")
                .append(".muted{color:#657086;font-size:12.5px;line-height:1.6}h1{font-size:20px;margin:0 0 4px}")
                .append("form.inline{display:inline-flex;gap:6px;align-items:center;margin:0}")
                .append("button{background:#19934f;color:#fff;border:0;border-radius:9px;padding:8px 12px;font-size:13px;cursor:pointer}")
                .append("button.gray{background:#657086}button.danger{background:#d64545}.mini{display:inline-block;background:#eef3ff;color:#2456d6;border-radius:8px;padding:7px 11px;font-size:12.5px}")
                .append(".top{display:flex;gap:10px;flex-wrap:wrap;align-items:center;justify-content:space-between}")
                .append(".batchbar{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-top:12px;padding-top:10px;border-top:1px dashed #e0e6f0}")
                .append("@media(max-width:560px){.wrap{padding:14px 8px 28px}.card{padding:10px}tr{display:flex;flex-wrap:wrap;align-items:center;border-bottom:1px solid #eef1f7;padding:8px 0}td{display:block;border:0;padding:3px 4px;font-size:13px}tr.hdr{display:none}td.ck{flex:0 0 24px}td.path{flex:1;min-width:0;font-weight:600;word-break:break-word}td.sz{text-align:left;padding-left:4px}td.act{width:auto;text-align:left;padding-left:4px;margin-left:auto}button{padding:6px 9px;font-size:12px}.mini{padding:6px 9px;font-size:12px}}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>🗑 回收站</h1><div class=\"muted\">删除的文件和文件夹会先移到这里，可随时恢复或永久删除 · 手机内路径 /root/share/")
                .append(esc(TRASH_DIR)).append(" · <a href=\"/files/\">← 返回共享文件夹</a></div>");
        if (!msg.isEmpty()) {
            sb.append("<div class=\"banner\">").append(esc(msg)).append("</div>");
        }
        if (slots.isEmpty()) {
            sb.append("<div class=\"card\"><div class=\"muted\">回收站是空的。在共享文件夹里点击「删除」后，文件会先进入这里，不会立即丢失。</div></div>");
        } else {
            sb.append("<div class=\"card\"><div class=\"top\"><div><b>共 ").append(slots.size())
                    .append(" 项</b><div class=\"muted\">恢复会把文件放回原路径；若原位置已有同名项会拒绝恢复，请先处理冲突。可勾选下方条目批量恢复或永久删除（最多 200 项）。</div></div>")
                    .append("<form class=\"inline\" method=\"post\" action=\"/files/trash/empty\" onsubmit=\"return confirm('确定永久删除回收站里的全部 ").append(slots.size()).append(" 项？此操作不可恢复。')\">")
                    .append("<button class=\"danger\" type=\"submit\">清空回收站</button></form></div>")
                    .append("<div class=\"batchbar\">")
                    .append("<form class=\"inline\" id=\"restoreForm\" method=\"post\" action=\"/files/trash/restore-batch\" onsubmit=\"return submitRestore()\">")
                    .append("<input type=\"hidden\" name=\"ids\" id=\"restoreIds\" value=\"\">")
                    .append("<button type=\"submit\">恢复选中项</button></form>")
                    .append("<form class=\"inline\" id=\"delBatchForm\" method=\"post\" action=\"/files/trash/delete-batch\" onsubmit=\"return submitDeleteForever()\">")
                    .append("<input type=\"hidden\" name=\"ids\" id=\"delBatchIds\" value=\"\">")
                    .append("<button class=\"danger\" type=\"submit\">永久删除选中项</button></form>")
                    .append("<span class=\"muted\">勾选下方条目后批量操作；批量恢复遇到任何同名冲突会整体拒绝，不会移动任何条目。</span></div></div>");
            sb.append("<div class=\"card\"><table><tr class=\"hdr\"><td class=\"ck\"><input type=\"checkbox\" id=\"ckAll\" onclick=\"toggleAll(this)\" title=\"全选回收站条目\"></td><td>原路径</td><td class=\"sz\">类型 / 大小</td><td class=\"sz\">删除时间</td><td class=\"act\">操作</td></tr>");
            for (java.io.File slot : slots) {
                String rel = trashMeta(slot);
                if (rel.isEmpty()) rel = "（原路径丢失）";
                java.io.File item = new java.io.File(slot, "item");
                String sizeLabel = item.isDirectory() ? "文件夹" : humanSize(item.length());
                sb.append("<tr><td class=\"ck\"><input type=\"checkbox\" name=\"ck\" value=\"").append(attr(slot.getName())).append("\" onclick=\"syncAll()\" title=\"选择 ").append(attr(rel)).append("\"></td><td class=\"path\">📄 ").append(esc(rel)).append("</td><td class=\"sz\">").append(sizeLabel)
                        .append("</td><td class=\"sz\">").append(fmt.format(new java.util.Date(slot.lastModified()))).append("</td><td class=\"act\">")
                        .append("<form class=\"inline\" method=\"post\" action=\"/files/trash/restore\">")
                        .append("<input type=\"hidden\" name=\"id\" value=\"").append(attr(slot.getName())).append("\">")
                        .append("<button type=\"submit\">恢复</button></form> ")
                        .append("<form class=\"inline\" method=\"post\" action=\"/files/trash/delete\" onsubmit=\"return confirm('确定永久删除 ")
                        .append(esc(jsStr(rel))).append(" ？删除后不可恢复。')\">")
                        .append("<input type=\"hidden\" name=\"id\" value=\"").append(attr(slot.getName())).append("\">")
                        .append("<button class=\"danger\" type=\"submit\">永久删除</button></form></td></tr>");
            }
            sb.append("</table></div>")
                    .append("<script>function toggleAll(c){var a=document.querySelectorAll('input[name=ck]');for(var i=0;i<a.length;i++)a[i].checked=c.checked;}")
                    .append("function syncAll(){var a=document.querySelectorAll('input[name=ck]');var all=document.getElementById('ckAll');if(!all)return;var n=0;for(var i=0;i<a.length;i++)if(a[i].checked)n++;all.checked=a.length>0&&n===a.length;all.indeterminate=n>0&&n<a.length;}")
                    .append("function submitRestore(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要恢复的项目');return false;}var v=[];for(var i=0;i<a.length;i++)v.push(a[i].value);document.getElementById('restoreIds').value=v.join('\\n');return true;}")
                    .append("function submitDeleteForever(){var a=document.querySelectorAll('input[name=ck]:checked');if(!a.length){alert('请先勾选要永久删除的项目');return false;}if(!confirm('确定永久删除选中的 '+a.length+' 项？此操作不可恢复。'))return false;var v=[];for(var i=0;i<a.length;i++)v.push(a[i].value);document.getElementById('delBatchIds').value=v.join('\\n');return true;}</script>");
        }
        sb.append("<div class=\"muted\" style=\"margin-top:14px\">删除会先把文件 / 文件夹移动到 <code>").append(esc(TRASH_DIR))
                .append("</code> 回收站目录；恢复时按原相对路径放回，原目录不存在会自动创建；永久删除或清空回收站不可恢复。</div>")
                .append("</div></body></html>");
        return sb.toString();
    }

    private static java.io.File trashSlotFor(java.io.File root, String rawId) throws IOException {
        String id = trashSlotId(rawId);
        if (id == null) return null;
        java.io.File tRoot = trashRoot(root);
        java.io.File slot = new java.io.File(tRoot, id);
        String tc = tRoot.getCanonicalPath() + java.io.File.separator;
        String sc = slot.getCanonicalPath();
        if (!sc.startsWith(tc) || !slot.isDirectory()) return null;
        return slot;
    }

    private static void handleTrashRestore(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        java.io.File slot = trashSlotFor(root, form.get("id"));
        if (slot == null) {
            sendText(out, 404, "Not Found", "回收站条目不存在");
            return;
        }
        String rel = trashMeta(slot);
        java.io.File item = new java.io.File(slot, "item");
        if (rel.isEmpty() || !item.exists()) {
            sendText(out, 404, "Not Found", "回收站条目已损坏或文件已丢失");
            return;
        }
        java.io.File dst = safeResolve(root, rel);
        if (dst == null || rel.isEmpty()) {
            sendText(out, 403, "Forbidden", "原路径不允许恢复");
            return;
        }
        if (dst.exists()) {
            sendText(out, 409, "Conflict", "原位置已存在同名文件或文件夹，无法恢复：" + rel);
            return;
        }
        java.io.File parent = dst.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            sendText(out, 500, "Internal Error", "无法创建原目录");
            return;
        }
        if (!item.renameTo(dst)) {
            sendText(out, 500, "Internal Error", "恢复失败，请重试");
            return;
        }
        new java.io.File(slot, "meta.txt").delete();
        slot.delete();
        int slash = rel.lastIndexOf('/');
        sendRedirect(out, dirUrl(slash > 0 ? rel.substring(0, slash) : "") + "?restored=1");
    }

    /** 3.5.47：批量恢复回收站条目，遇到任何冲突整体拒绝；移动失败自动回滚 */
    private static void handleTrashRestoreBatch(InputStream in, OutputStream out, Host h,
                                                Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String raw = form.get("ids");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要恢复的项目");
            return;
        }
        List<java.io.File> slots = new ArrayList<>();
        List<String> rels = new ArrayList<>();
        List<java.io.File> items = new ArrayList<>();
        List<java.io.File> dsts = new ArrayList<>();
        java.util.HashSet<String> seenIds = new java.util.HashSet<>();
        java.util.HashSet<String> seenDst = new java.util.HashSet<>();
        List<String> conflicts = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String clean = line.replace("\r", "").trim();
            if (clean.isEmpty()) continue;
            String id = trashSlotId(clean);
            if (id == null) {
                sendText(out, 404, "Not Found", "回收站条目不存在");
                return;
            }
            if (!seenIds.add(id)) continue;
            java.io.File slot = trashSlotFor(root, id);
            if (slot == null) {
                sendText(out, 404, "Not Found", "回收站条目不存在");
                return;
            }
            if (slots.size() >= 200) {
                sendText(out, 413, "Payload Too Large", "一次最多选择 200 项批量恢复");
                return;
            }
            String rel = trashMeta(slot);
            java.io.File item = new java.io.File(slot, "item");
            if (rel.isEmpty() || !item.exists()) {
                sendText(out, 404, "Not Found", "回收站条目已损坏或文件已丢失");
                return;
            }
            if (isTrashRel(rel)) {
                sendText(out, 403, "Forbidden", "原路径不允许恢复：" + rel);
                return;
            }
            java.io.File dst = safeResolve(root, rel);
            if (dst == null) {
                sendText(out, 403, "Forbidden", "原路径不允许恢复：" + rel);
                return;
            }
            if (dst.exists()) {
                conflicts.add(rel);
            } else {
                String dc = dst.getCanonicalPath();
                if (!seenDst.add(dc)) conflicts.add(rel + "（与选中项原路径重复）");
                java.io.File parent = dst.getParentFile();
                if (parent != null && parent.exists() && !parent.isDirectory()) {
                    conflicts.add(rel + "（原目录位置是文件）");
                }
            }
            slots.add(slot);
            rels.add(rel);
            items.add(item);
            dsts.add(dst);
        }
        if (slots.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要恢复的项目");
            return;
        }
        for (int i = 0; i < dsts.size(); i++) {
            String ai = dsts.get(i).getCanonicalPath() + java.io.File.separator;
            for (int j = 0; j < dsts.size(); j++) {
                if (i == j) continue;
                if (dsts.get(j).getCanonicalPath().startsWith(ai)) {
                    String c = rels.get(j) + "（原路径位于选中文件夹内，请单独恢复）";
                    if (!conflicts.contains(c)) conflicts.add(c);
                }
            }
        }
        if (!conflicts.isEmpty()) {
            StringBuilder c = new StringBuilder();
            int max = Math.min(conflicts.size(), 5);
            for (int i = 0; i < max; i++) {
                if (i > 0) c.append("、");
                c.append(conflicts.get(i));
            }
            if (conflicts.size() > max) c.append(" 等 ").append(conflicts.size()).append(" 项");
            sendText(out, 409, "Conflict", "以下原位置已存在同名文件或文件夹，无法批量恢复：" + c);
            return;
        }
        List<java.io.File> movedDst = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            java.io.File dst = dsts.get(i);
            java.io.File item = items.get(i);
            java.io.File parent = dst.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                rollbackRestore(movedDst, items);
                sendText(out, 500, "Internal Error", "无法创建原目录，已回滚");
                return;
            }
            if (!item.renameTo(dst)) {
                rollbackRestore(movedDst, items);
                sendText(out, 500, "Internal Error", "恢复失败，已回滚，请重试");
                return;
            }
            movedDst.add(dst);
        }
        for (java.io.File slot : slots) {
            new java.io.File(slot, "meta.txt").delete();
            slot.delete();
        }
        sendRedirect(out, "/files/trash?msg=" + urlEnc("已恢复 " + slots.size() + " 项到原路径"));
    }

    private static void rollbackRestore(List<java.io.File> movedDst, List<java.io.File> items) {
        for (int j = movedDst.size() - 1; j >= 0; j--) {
            movedDst.get(j).renameTo(items.get(j));
        }
    }

    /** 3.5.47：批量永久删除回收站条目 */
    private static void handleTrashDeleteBatch(InputStream in, OutputStream out, Host h,
                                               Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 256 * 1024);
        String raw = form.get("ids");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要永久删除的项目");
            return;
        }
        java.util.List<java.io.File> slots = new ArrayList<>();
        java.util.HashSet<String> seenIds = new java.util.HashSet<>();
        for (String line : raw.split("\n")) {
            String clean = line.replace("\r", "").trim();
            if (clean.isEmpty()) continue;
            String id = trashSlotId(clean);
            if (id == null) {
                sendText(out, 404, "Not Found", "回收站条目不存在");
                return;
            }
            if (!seenIds.add(id)) continue;
            java.io.File slot = trashSlotFor(root, id);
            if (slot == null) {
                sendText(out, 404, "Not Found", "回收站条目不存在");
                return;
            }
            slots.add(slot);
            if (slots.size() > 200) {
                sendText(out, 413, "Payload Too Large", "一次最多选择 200 项永久删除");
                return;
            }
        }
        if (slots.isEmpty()) {
            sendText(out, 400, "Bad Request", "请先勾选要永久删除的项目");
            return;
        }
        for (java.io.File slot : slots) {
            if (!deleteRec(slot)) {
                sendText(out, 500, "Internal Error", "永久删除失败，请重试");
                return;
            }
        }
        sendRedirect(out, "/files/trash?msg=" + urlEnc("已永久删除 " + slots.size() + " 项"));
    }

    private static void handleTrashDeleteForever(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        java.io.File slot = trashSlotFor(root, form.get("id"));
        if (slot == null) {
            sendText(out, 404, "Not Found", "回收站条目不存在");
            return;
        }
        if (!deleteRec(slot)) {
            sendText(out, 500, "Internal Error", "永久删除失败，请重试");
            return;
        }
        sendRedirect(out, "/files/trash?msg=" + urlEnc("已永久删除 1 项"));
    }

    private static void handleTrashEmpty(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        readForm(in, hd);
        java.util.List<java.io.File> slots = trashSlots(trashRoot(root));
        for (java.io.File slot : slots) {
            if (!deleteRec(slot)) {
                sendText(out, 500, "Internal Error", "清空回收站失败，请重试");
                return;
            }
        }
        sendRedirect(out, "/files/trash?msg=" + urlEnc("回收站已清空（共 " + slots.size() + " 项）"));
    }

    private static void handleEditGet(OutputStream out, Host h, String method, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String rel = cleanRel(q.get("path"));
        if (rel.isEmpty() || isTrashRel(rel)) {
            sendText(out, 400, "Bad Request", "缺少文件路径");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists() || !f.isFile()) {
            sendText(out, 404, "Not Found", "文件不存在");
            return;
        }
        boolean saved = "1".equals(q.get("saved"));
        boolean created = "1".equals(q.get("created"));
        byte[] page = editHtml(f, rel, saved, created).getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    private static String editHtml(java.io.File f, String rel, boolean saved, boolean created) {
        String parentRel = "";
        int slash = rel.lastIndexOf('/');
        if (slash > 0) parentRel = rel.substring(0, slash);
        String fileUrl = "/files/" + encodePath(rel).substring(1);
        boolean symlink = false;
        try {
            symlink = java.nio.file.Files.isSymbolicLink(f.toPath());
        } catch (Throwable ignored) {}
        String text = null;
        String notice = "";
        if (symlink) {
            notice = "符号链接文件不支持在线编辑，请下载后修改。";
        } else if (f.length() > MAX_TEXT) {
            notice = "文件超过 512 KB，暂不支持在线编辑，请下载后修改。";
        } else {
            byte[] raw = null;
            try (InputStream in = new java.io.FileInputStream(f)) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while (bo.size() <= MAX_TEXT + 1 && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
                raw = bo.toByteArray();
            } catch (Throwable ignored) {}
            if (raw == null || raw.length > MAX_TEXT) {
                notice = "文件超过 512 KB，暂不支持在线编辑，请下载后修改。";
            } else {
                boolean binary = false;
                for (byte b : raw) {
                    if (b == 0) { binary = true; break; }
                }
                if (binary) {
                    notice = "看起来是二进制文件（图片 / 压缩包等），不支持在线编辑，请下载后修改。";
                } else {
                    try {
                        CharsetDecoder dec = StandardCharsets.UTF_8.newDecoder()
                                .onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT);
                        text = dec.decode(ByteBuffer.wrap(raw)).toString();
                    } catch (Throwable e) {
                        notice = "文件不是 UTF-8 文本，不能在线编辑，请下载后修改。";
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder(3072);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>编辑 ").append(esc(f.getName())).append(" · Debian 环境</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:880px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append(".muted{color:#657086;font-size:12.5px;line-height:1.6}h1{font-size:20px;margin:0 0 4px}")
                .append("textarea{width:100%;min-height:420px;padding:12px;border:1px solid #d5dcea;border-radius:10px;font-family:ui-monospace,Consolas,monospace;font-size:13.5px;line-height:1.6;resize:vertical;outline:none;box-sizing:border-box}")
                .append(".row{display:flex;gap:12px;align-items:center;margin-top:12px;flex-wrap:wrap}")
                .append("button{background:#19934f;color:#fff;border:0;border-radius:9px;padding:10px 20px;font-size:14px;cursor:pointer}")
                .append(".banner{background:#e9f8ef;border:1px solid #bfe3cc;color:#166534;border-radius:10px;padding:10px 12px;margin-top:12px;font-size:14px}")
                .append(".notice{background:#fff8e6;border:1px solid #f1d58a;color:#7a5600;border-radius:10px;padding:12px;font-size:14px;line-height:1.7}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>编辑文本文件</h1><div class=\"muted\">手机内路径 /root/share/").append(esc(rel))
                .append(" · <a href=\"").append(attr(dirUrl(parentRel))).append("\">← 返回所在目录</a>")
                .append(" · <a href=\"").append(attr(fileUrl)).append("\">下载原文件</a></div>");
        if (created) {
            sb.append("<div class=\"banner\">✓ 已新建文本文件（").append(esc(f.getName())).append("），可直接编写内容并保存</div>");
        } else if (saved) {
            sb.append("<div class=\"banner\">✓ 已保存修改（").append(esc(f.getName())).append("）</div>");
        }
        sb.append("<div class=\"card\">");
        if (text == null) {
            sb.append("<div class=\"notice\">").append(esc(notice)).append("</div>");
        } else {
            sb.append("<form method=\"post\" action=\"/files/save\" onsubmit=\"return confirm('保存并覆盖手机上的原文件？')\">")
                    .append("<input type=\"hidden\" name=\"path\" value=\"").append(attr(rel)).append("\">")
                    .append("<textarea name=\"content\" spellcheck=\"false\">").append(esc(text)).append("</textarea>")
                    .append("<div class=\"row\"><button type=\"submit\">保存修改</button>")
                    .append("<span class=\"muted\">大小 ").append(humanSize(f.length()))
                    .append(" · UTF-8 文本 · 上限 512 KB · 保存会直接覆盖手机上原文件</span></div></form>");
        }
        sb.append("</div></div></body></html>");
        return sb.toString();
    }

    private static void handleSave(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        long len;
        try {
            len = Long.parseLong(hd.getOrDefault("content-length", "-1"));
        } catch (Throwable e) {
            len = -1;
        }
        if (len <= 0) {
            sendText(out, 411, "Length Required", "缺少 Content-Length");
            return;
        }
        if (len > MAX_FORM) {
            sendText(out, 413, "Payload Too Large", "文本太大，最多 512 KB");
            return;
        }
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, MAX_FORM);
        String rel = cleanRel(form.get("path"));
        if (rel.isEmpty() || isTrashRel(rel)) {
            sendText(out, 400, "Bad Request", "缺少文件路径");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        boolean symlink = false;
        try {
            symlink = java.nio.file.Files.isSymbolicLink(f.toPath());
        } catch (Throwable ignored) {}
        if (symlink) {
            sendText(out, 403, "Forbidden", "符号链接文件不允许在线编辑");
            return;
        }
        if (!f.exists() || !f.isFile()) {
            sendText(out, 404, "Not Found", "文件不存在");
            return;
        }
        String content = form.get("content");
        if (content == null) content = "";
        byte[] data = content.getBytes(StandardCharsets.UTF_8);
        if (data.length > MAX_TEXT) {
            sendText(out, 413, "Payload Too Large", "文本太大，最多 512 KB");
            return;
        }
        try (OutputStream fo = new java.io.FileOutputStream(f)) {
            fo.write(data);
        } catch (Throwable e) {
            sendText(out, 500, "Internal Error", "保存失败，请重试");
            return;
        }
        f.setReadable(true, false);
        sendRedirect(out, "/files/edit?path=" + urlEnc(rel) + "&saved=1");
    }

    private static void handleRename(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd);
        String rel = cleanRel(form.get("path"));
        if (rel.isEmpty() || isTrashRel(rel)) {
            sendText(out, 403, "Forbidden", "不能重命名共享根目录或回收站");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists()) {
            sendText(out, 404, "Not Found", "文件不存在");
            return;
        }
        String raw = form.get("name");
        if (raw == null || raw.trim().isEmpty()) {
            sendText(out, 400, "Bad Request", "新名称不能为空");
            return;
        }
        String name = sanitizeName(raw);
        if (TRASH_DIR.equals(name)) {
            sendText(out, 403, "Forbidden", "该名称为系统保留目录");
            return;
        }
        int slash = rel.lastIndexOf('/');
        String parentRel = slash > 0 ? rel.substring(0, slash) : "";
        if (name.equals(f.getName())) {
            sendRedirect(out, dirUrl(parentRel));
            return;
        }
        java.io.File parent = safeResolve(root, parentRel);
        if (parent == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        java.io.File dst = safeResolve(parent, name);
        if (dst == null) {
            sendText(out, 403, "Forbidden", "新名称不允许");
            return;
        }
        if (dst.exists()) {
            sendText(out, 409, "Conflict", "同名文件或文件夹已存在");
            return;
        }
        if (!f.renameTo(dst)) {
            sendText(out, 500, "Internal Error", "重命名失败，请重试");
            return;
        }
        sendRedirect(out, dirUrl(parentRel));
    }

    private static boolean deleteRec(java.io.File f) {
        if (f.isDirectory()) {
            java.io.File[] kids = f.listFiles();
            if (kids != null) {
                for (java.io.File k : kids) {
                    if (!deleteRec(k)) return false;
                }
            }
        }
        return f.delete();
    }

    /** 3.5.33：只对常见位图给图片 MIME；svg 等可含脚本的格式不放行内联预览 */
    private static String imageMime(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ROOT);
        int dot = s.lastIndexOf('.');
        if (dot < 0) return null;
        String ext = s.substring(dot + 1);
        switch (ext) {
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "bmp": return "image/bmp";
            default: return null;
        }
    }

    /** 3.5.57：常见浏览器可直接播放的音视频 MIME（仅用于内联播放，不改变下载附件行为） */
    private static String mediaMime(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ROOT);
        int dot = s.lastIndexOf('.');
        if (dot < 0) return null;
        String ext = s.substring(dot + 1);
        switch (ext) {
            case "mp4": case "m4v": return "video/mp4";
            case "webm": return "video/webm";
            case "ogv": return "video/ogg";
            case "mp3": return "audio/mpeg";
            case "m4a": return "audio/mp4";
            case "wav": return "audio/wav";
            case "ogg": case "oga": return "audio/ogg";
            case "flac": return "audio/flac";
            case "aac": return "audio/aac";
            default: return null;
        }
    }

    private static String inlineMime(String name) {
        String m = imageMime(name);
        return m != null ? m : mediaMime(name);
    }

    /** 3.5.62：同目录字幕（.srt / .vtt / .ass / .ssa），用于视频 <track> 自动匹配 */
    private static boolean isSubtitleFile(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return s.endsWith(".srt") || s.endsWith(".vtt") || s.endsWith(".ass") || s.endsWith(".ssa");
    }

    private static String stripExt(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /** 3.5.60：只读字幕接口，把 SRT 转为 WebVTT（VTT 原样返回），供浏览器原生 <track> 加载 */
    private static void handleSubtitle(OutputStream out, Host h, String method, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String rel = cleanRel(q.get("path"));
        if (rel.isEmpty() || isTrashRel(rel)) {
            sendText(out, 400, "Bad Request", "缺少字幕路径");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists() || !f.isFile()) {
            sendText(out, 404, "Not Found", "字幕文件不存在");
            return;
        }
        if (!isSubtitleFile(f.getName())) {
            sendText(out, 415, "Unsupported Media Type", "只支持 .srt / .vtt / .ass / .ssa 字幕");
            return;
        }
        if (f.length() > 5L * 1024 * 1024) {
            sendText(out, 413, "Payload Too Large", "字幕文件最大 5 MB");
            return;
        }
        byte[] raw = new byte[(int) f.length()];
        int got = 0;
        try (FileInputStream fis = new FileInputStream(f)) {
            while (got < raw.length) {
                int n = fis.read(raw, got, raw.length - got);
                if (n < 0) break;
                got += n;
            }
        }
        String vtt = subtitleToVtt(decodeSubtitle(raw, got));
        if (vtt == null) {
            sendText(out, 400, "Bad Request", "字幕内容为空或无法解析（支持 SRT / WebVTT / ASS / SSA）");
            return;
        }
        byte[] body = vtt.getBytes(StandardCharsets.UTF_8);
        StringBuilder hh = new StringBuilder(256);
        hh.append("HTTP/1.1 200 OK\r\nContent-Type: text/vtt; charset=utf-8\r\n")
                .append("Content-Length: ").append(body.length).append("\r\n")
                .append("Content-Disposition: inline; filename=\"subtitle.vtt\"\r\n")
                .append("X-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");
        out.write(hh.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (!"HEAD".equals(method)) out.write(body);
        out.flush();
    }

    /** 3.5.60：字幕编码识别：UTF-8（含 BOM）优先，失败回退 GBK；支持 UTF-16 BOM */
    private static String decodeSubtitle(byte[] raw, int len) {
        if (len >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB && (raw[2] & 0xFF) == 0xBF) {
            return new String(raw, 3, len - 3, StandardCharsets.UTF_8);
        }
        if (len >= 2 && (raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xFE) {
            return new String(raw, 2, len - 2, StandardCharsets.UTF_16LE);
        }
        if (len >= 2 && (raw[0] & 0xFF) == 0xFE && (raw[1] & 0xFF) == 0xFF) {
            return new String(raw, 2, len - 2, StandardCharsets.UTF_16BE);
        }
        try {
            CharsetDecoder dec = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return dec.decode(ByteBuffer.wrap(raw, 0, len)).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            return new String(raw, 0, len, java.nio.charset.Charset.forName("GBK"));
        }
    }

    private static String subtitlePadMs(String frac) {
        if (frac.length() == 1) return frac + "00";
        if (frac.length() == 2) return frac + "0";
        return frac;
    }

    /** 3.5.60：SRT 时间戳转 WebVTT；已是 WEBVTT 则原样返回；没有有效字幕返回 null */
    private static String subtitleToVtt(String raw) {
        if (raw == null) return null;
        String content = raw;
        if (!content.isEmpty() && content.charAt(0) == '\uFEFF') content = content.substring(1);
        content = content.replace("\r\n", "\n").replace('\r', '\n');
        int lead = 0;
        while (lead < content.length() && (content.charAt(lead) == ' ' || content.charAt(lead) == '\t' || content.charAt(lead) == '\n')) lead++;
        content = content.substring(lead);
        if (content.startsWith("WEBVTT")) {
            StringBuilder lifted = new StringBuilder(content.length() + 64);
            String[] vls = content.split("\n", -1);
            for (int vi = 0; vi < vls.length; vi++) {
                String vl = vls[vi];
                if (vl.contains("-->") && !vl.contains("line:")) vl = vl.replaceAll("\\s+$", "") + " line:80%";
                lifted.append(vl);
                if (vi < vls.length - 1) lifted.append("\n");
            }
            String out = lifted.toString();
            if (!out.endsWith("\n")) out = out + "\n";
            return out.length() > 7 ? out : null;
        }
        if (content.trim().isEmpty()) return null;
        if (Pattern.compile("(?im)^\\s*(\\[events\\]\\s*$|dialogue\\s*:)").matcher(content).find()) return assToVtt(content);
        String[] lines = content.split("\n", -1);
        List<String> cues = new ArrayList<>();
        int i = 0;
        Pattern timingRe = Pattern.compile("^(?:(\\d{1,3}):)?(\\d{1,2}):(\\d{1,2})[,.](\\d{1,3})\\s*-->\\s*(?:(\\d{1,3}):)?(\\d{1,2}):(\\d{1,2})[,.](\\d{1,3})(.*)$");
        while (i < lines.length) {
            while (i < lines.length && lines[i].trim().isEmpty()) i++;
            if (i >= lines.length) break;
            int start = i;
            while (i < lines.length && !lines[i].trim().isEmpty()) i++;
            int end = i;
            int timing = -1;
            for (int k = start; k < Math.min(end, start + 3); k++) {
                if (lines[k].contains("-->")) { timing = k; break; }
            }
            if (timing < 0) continue;
            Matcher m = timingRe.matcher(lines[timing].trim());
            if (!m.matches()) continue;
            try {
                int h1 = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
                int m1 = Integer.parseInt(m.group(2)), s1 = Integer.parseInt(m.group(3));
                int h2 = m.group(5) == null ? 0 : Integer.parseInt(m.group(5));
                int m2 = Integer.parseInt(m.group(6)), s2 = Integer.parseInt(m.group(7));
                if (m1 > 59 || s1 > 59 || m2 > 59 || s2 > 59) continue;
                String rest = m.group(9) == null ? "" : m.group(9).replaceAll("\\s+$", "");
                if (!rest.contains("line:")) rest = " line:80%" + rest;
                StringBuilder cue = new StringBuilder();
                cue.append(String.format(Locale.ROOT, "%02d:%02d:%02d.%s --> %02d:%02d:%02d.%s",
                        h1, m1, s1, subtitlePadMs(m.group(4)), h2, m2, s2, subtitlePadMs(m.group(8)))).append(rest);
                for (int k = timing + 1; k < end; k++) cue.append("\n").append(lines[k]);
                cues.add(cue.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        if (cues.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("WEBVTT\n\n");
        for (int c = 0; c < cues.size(); c++) {
            if (c > 0) sb.append("\n\n");
            sb.append(cues.get(c));
        }
        sb.append("\n");
        return sb.toString();
    }

    /** 3.5.62：ASS / SSA [Events] 的 Dialogue 行转 WebVTT；格式优先取 Format 字段顺序，兼容自定义列与文本内逗号 */
    private static String assToVtt(String content) {
        boolean inEvents = false;
        List<String> fmts = null;
        List<String> cues = new ArrayList<>();
        String[] lines = content.split("\n", -1);
        for (String rawLine : lines) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = line.equalsIgnoreCase("[Events]");
                continue;
            }
            if (!inEvents || line.isEmpty() || line.startsWith(";")) continue;
            if (line.regionMatches(true, 0, "Format:", 0, 7)) {
                fmts = new ArrayList<>();
                for (String f : line.substring(7).split(",")) fmts.add(f.trim().toLowerCase(Locale.ROOT));
                continue;
            }
            if (!line.regionMatches(true, 0, "Dialogue:", 0, 9)) continue;
            if (fmts == null) fmts = java.util.Arrays.asList("layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text");
            int si = fmts.indexOf("start"), ei = fmts.indexOf("end"), ti = fmts.indexOf("text");
            if (si < 0 || ei < 0 || ti < 0) continue;
            String[] fields = splitAssFields(line.substring(9).trim(), fmts.size());
            if (fields.length <= Math.max(si, Math.max(ei, ti))) continue;
            String st = assTime(fields[si]), en = assTime(fields[ei]);
            if (st == null || en == null) continue;
            String text = assText(fields[ti]);
            if (text.isEmpty()) continue;
            StringBuilder cue = new StringBuilder();
            cue.append(st).append(" --> ").append(en).append(" line:80%");
            for (String tl : text.split("\n", -1)) cue.append("\n").append(tl);
            cues.add(cue.toString());
        }
        if (cues.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("WEBVTT\n\n");
        for (int c = 0; c < cues.size(); c++) {
            if (c > 0) sb.append("\n\n");
            sb.append(cues.get(c));
        }
        sb.append("\n");
        return sb.toString();
    }

    /** 按逗号拆分 ASS 事件字段，最多拆成 n 个字段（Text 为最后一个字段，保留其中逗号） */
    private static String[] splitAssFields(String s, int n) {
        List<String> out = new ArrayList<>();
        int start = 0;
        for (int k = 0; k < n - 1; k++) {
            int idx = s.indexOf(',', start);
            if (idx < 0) break;
            out.add(s.substring(start, idx));
            start = idx + 1;
        }
        if (start <= s.length() && out.size() < n) out.add(s.substring(start));
        while (out.size() < n) out.add("");
        return out.toArray(new String[0]);
    }

    /** ASS 时间 H:MM:SS.cc（或毫秒）转 WebVTT 的 HH:MM:SS.mmm */
    private static String assTime(String t) {
        if (t == null) return null;
        Matcher m = Pattern.compile("^(\\d{1,3}):(\\d{1,2}):(\\d{1,2})[.,](\\d{1,3})$").matcher(t.trim());
        if (!m.matches()) return null;
        try {
            int h = Integer.parseInt(m.group(1)), mi = Integer.parseInt(m.group(2)), se = Integer.parseInt(m.group(3));
            if (mi > 59 || se > 59) return null;
            String frac = m.group(4);
            if (frac.length() == 1) frac = frac + "00";
            else if (frac.length() == 2) frac = frac + "0";
            return String.format(Locale.ROOT, "%02d:%02d:%02d.%s", h, mi, se, frac);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 清理 ASS 文本：丢弃绘图事件，去 {\...} 样式覆盖标签，\N/\n 转换行、\h 转空格，HTML 转义后供 WebVTT cue 显示 */
    private static String assText(String raw) {
        if (raw == null) return "";
        if (Pattern.compile("\\{[^}]*\\\\p[1-9]").matcher(raw).find()) return "";
        String s = raw.replaceAll("\\{[^}]*\\}", "");
        s = s.replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ");
        s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        s = s.trim();
        while (s.contains("\n\n\n")) s = s.replace("\n\n\n", "\n\n");
        return s;
    }

    /** 3.5.62：按视频文件名匹配同目录字幕：同名 .srt/.vtt/.ass/.ssa 或 同名前缀.语言.*；vtt 与完全同名优先 */
    private static List<java.io.File> matchedSubtitles(java.io.File video) {
        // 3.5.136：浏览器 <track> 与投屏面板复用同一套大小写不敏感/语言后缀/剧集编号匹配与排序。
        return LanCastBridge.matchSubtitleFiles(video);
    }

    /** 3.5.62：同名字幕优先级 VTT < SRT < ASS/SSA */
    private static int subtitleRank(String lowerName) {
        if (lowerName.endsWith(".vtt")) return 0;
        if (lowerName.endsWith(".srt")) return 1;
        return 2;
    }

    private static String subtitleLabel(String videoName, java.io.File sub, List<String> used) {
        String base = stripExt(videoName).toLowerCase(Locale.ROOT);
        String stem = stripExt(sub.getName());
        String lowerStem = stem.toLowerCase(Locale.ROOT);
        String suffix = "";
        if (lowerStem.equals(base)) {
            suffix = "";
        } else if (lowerStem.startsWith(base) && lowerStem.length() > base.length()
                && lowerStem.charAt(base.length()) == '.') {
            suffix = stem.substring(base.length() + 1);
        } else {
            // 3.5.136：ep01/e01/01 等价集号候选显示实际文件名，避免截取出错标签
            suffix = sub.getName();
        }
        String label = suffix.isEmpty() ? "字幕" : "字幕 · " + suffix;
        if (used.contains(label)) {
            String n = sub.getName().toLowerCase(Locale.ROOT);
            String ext = n.substring(n.lastIndexOf('.') + 1);
            label = label + " (" + ext + ")";
        }
        used.add(label);
        return label;
    }

    private static void handlePreview(OutputStream out, Host h, String method, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String rel = cleanRel(q.get("path"));
        if (rel.isEmpty() || isTrashRel(rel)) {
            sendText(out, 400, "Bad Request", "缺少文件路径");
            return;
        }
        java.io.File f = safeResolve(root, rel);
        if (f == null) {
            sendText(out, 403, "Forbidden", "路径不允许");
            return;
        }
        if (!f.exists() || !f.isFile()) {
            sendText(out, 404, "Not Found", "文件不存在");
            return;
        }
        String mime = imageMime(f.getName());
        String media = mediaMime(f.getName());
        if (mime == null && media == null) {
            sendText(out, 415, "Unsupported Media Type", "只支持预览 png / jpg / jpeg / gif / webp / bmp 图片与 mp4 / webm / ogv / mp3 / m4a / wav / ogg / flac / aac 音视频");
            return;
        }
        byte[] page = (mime != null ? previewHtml(f, rel) : mediaPreviewHtml(f, rel, media)).getBytes(StandardCharsets.UTF_8);
        send(out, 200, "OK", "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : page, "");
    }

    /** 3.5.58：同目录音视频预览列表链接（自动连播 / 切换时带 autoplay=1） */
    private static String mediaPreviewUrl(String rel, boolean autoplay) {
        String u = "/files/preview?path=" + urlEnc(rel);
        return autoplay ? u + "&autoplay=1" : u;
    }

    /** 3.5.57：视频 / 音频预览页，播放源走 ?inline=1 并支持 HTTP Range 拖动进度；3.5.58 增加同目录播放列表与自动连播 */
    private static String mediaPreviewHtml(java.io.File f, String rel, String mime) {
        String parentRel = "";
        int slash = rel.lastIndexOf('/');
        if (slash > 0) parentRel = rel.substring(0, slash);
        String fileUrl = "/files/" + encodePath(rel).substring(1);
        String mediaUrl = fileUrl + "?inline=1";
        boolean video = mime != null && mime.startsWith("video/");
        String kind = video ? "视频" : "音频";
        int maxList = 100;
        List<java.io.File> media = new ArrayList<>();
        java.io.File parent = f.getParentFile();
        if (parent != null) {
            java.io.File[] arr = parent.listFiles();
            if (arr != null) {
                for (java.io.File s : arr) {
                    if (s.isFile() && !s.getName().startsWith(".") && mediaMime(s.getName()) != null) media.add(s);
                }
            }
        }
        Collections.sort(media, new java.util.Comparator<java.io.File>() {
            @Override public int compare(java.io.File a, java.io.File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        int total = media.size();
        int curIdx = -1;
        for (int i = 0; i < total; i++) {
            if (media.get(i).getName().equals(f.getName())) { curIdx = i; break; }
        }
        int from = 0;
        if (total > maxList) {
            from = Math.max(0, curIdx - maxList / 2);
            from = Math.min(from, total - maxList);
        }
        int to = Math.min(total, from + maxList);
        String prevHref = null, nextHref = null;
        if (curIdx > 0) prevHref = mediaPreviewUrl(parentRel.isEmpty() ? media.get(curIdx - 1).getName() : parentRel + "/" + media.get(curIdx - 1).getName(), true);
        if (curIdx >= 0 && curIdx + 1 < total) nextHref = mediaPreviewUrl(parentRel.isEmpty() ? media.get(curIdx + 1).getName() : parentRel + "/" + media.get(curIdx + 1).getName(), true);
        List<java.io.File> subs = video ? matchedSubtitles(f) : new ArrayList<java.io.File>();
        List<String> subLabels = new ArrayList<>();
        List<String> subUsed = new ArrayList<>();
        for (java.io.File sf : subs) subLabels.add(subtitleLabel(f.getName(), sf, subUsed));
        // 3.5.134：投屏面板外挂字幕候选（服务端按契约 §4 排序，≤2MiB）。
        List<LanCastBridge.SubtitleOption> castSubs = video ? LanCastBridge.subtitleCandidates(f, rel)
                : new ArrayList<LanCastBridge.SubtitleOption>();
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>").append(kind).append("预览 ").append(esc(f.getName())).append(" · Debian 环境</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:960px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append(".muted{color:#657086;font-size:12.5px;line-height:1.6}h1{font-size:20px;margin:0 0 4px;word-break:break-all}")
                .append(".pv{display:block;width:100%;max-height:70vh;margin:0 auto;border-radius:10px;background:#0f172a;border:1px solid #e3e8f2}")
                .append("video::cue{background:rgba(0,0,0,.72);color:#fff;font-size:19px;font-weight:600}")
                .append(".aud{display:block;width:100%;margin:4px 0;background:#f7f9fc;border:1px solid #e3e8f2;border-radius:10px;padding:8px;box-sizing:border-box}")
                .append(".bar{display:flex;gap:10px;flex-wrap:wrap;align-items:center;margin-top:12px}")
                .append(".btn{display:inline-block;background:#2456d6;color:#fff;border:0;border-radius:9px;padding:8px 14px;font-size:13.5px;cursor:pointer;font-family:inherit;line-height:1.4}")
                .append(".btn.ghost{background:#eef3ff;color:#2456d6;border:1px solid #cfdcff}")
                .append(".btn.disabled{background:#e8ecf3;color:#98a2b3;border:1px solid #e8ecf3;pointer-events:none;cursor:default}")
                .append(".chk{display:inline-flex;align-items:center;gap:6px;font-size:13px;color:#344054;margin-left:auto;white-space:nowrap}")
                .append("select{font:inherit;border:1px solid #cfd8e6;border-radius:8px;padding:6px 8px;background:#fff;color:#1b2330}")
                .append(".tools{margin-top:10px}.tools .chk{margin-left:0}.sep{width:1px;height:20px;background:#e3e8f2;display:inline-block}")
                .append(".subbar{margin-top:8px;padding-top:8px;border-top:1px dashed #e3e8f2}.obtn{background:#fff;border:1px solid #cfd8e6;border-radius:7px;padding:4px 9px;font-size:12.5px;cursor:pointer;font-family:inherit;color:#1b2330}#subOffText{min-width:52px;text-align:center;font-size:13px;color:#2456d6;font-weight:700;display:inline-block}")
                .append(".tip{display:none;align-items:center;gap:8px;flex-wrap:wrap;background:#eefbf3;border:1px solid #b7ebc9;color:#146c3a;border-radius:9px;padding:7px 10px;font-size:12.5px;margin-top:10px}")
                .append(".tip.show{display:flex}.tip button{background:#fff;border:1px solid #9eddb5;color:#146c3a;border-radius:7px;padding:4px 9px;font-size:12px;cursor:pointer;font-family:inherit}")
                .append(".hint{font-size:12px;color:#657086;line-height:1.6;margin-top:8px}")
                .append(".playlist{padding:12px 14px}")
                .append(".pl-head{display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:center;margin-bottom:8px;font-size:14px}")
                .append(".pl-filter{display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin:0 0 8px;font-size:12.5px}")
                .append(".pl-filter input[type=search]{flex:1 1 220px;min-width:0;border:1px solid #d5dcea;border-radius:8px;padding:6px 9px;font-size:12.5px;font-family:inherit}")
                .append(".pl-filter select{border:1px solid #d5dcea;border-radius:8px;padding:5px 8px;font-size:12.5px;font-family:inherit}")
                .append(".pl-filter .muted{color:#657086}.pl-empty{display:none;font-size:12.5px;color:#657086;padding:10px;text-align:center}.pl-empty.show{display:block}")
                .append(".pl-item{display:flex;align-items:center;gap:8px;padding:8px 10px;border-radius:9px;color:#1b2330;border:1px solid transparent;margin-top:5px;font-size:13.5px}")
                .append(".pl-item:hover{background:#f5f8ff;border-color:#dbe5ff}")
                .append(".pl-item.current{background:#edf3ff;border-color:#b9ceff;font-weight:600}")
                .append(".pl-ico{flex:0 0 auto}.pl-name{flex:1 1 auto;word-break:break-all}")
                .append(".pl-size{flex:0 0 auto;color:#657086;font-size:12px;font-weight:400}")
                .append(".pl-badge{background:#2456d6;color:#fff;font-size:11px;border-radius:999px;padding:2px 7px;font-weight:400;flex:0 0 auto}")
                .append(".pl-more{font-size:12px;color:#657086;margin-top:8px}.pl-fav{flex:0 0 auto;width:26px;height:26px;border-radius:8px;display:inline-flex;align-items:center;justify-content:center;cursor:pointer;color:#8a94a6;font-size:17px;line-height:1;user-select:none;background:#f5f7fb;border:1px solid #e1e6f0}.pl-fav:hover{background:#fff5d9;border-color:#f3d284;color:#d99500}.pl-fav.on{color:#e09a00;background:#fff5d9;border-color:#f3d284}.pl-fav:focus{outline:2px solid #7aa7ff;outline-offset:1px}.pl-list.manual .pl-mv-group{display:inline-flex}.pl-mv-group{display:none;gap:3px;flex:0 0 auto}.pl-mv{width:24px;height:24px;border-radius:7px;border:1px solid #d5dcea;background:#f5f7fb;color:#475569;display:inline-flex;align-items:center;justify-content:center;cursor:pointer;font-size:13px;line-height:1;user-select:none}.pl-mv:hover{background:#eef4ff;border-color:#b9ceff;color:#2456d6}.pl-mv:focus{outline:2px solid #7aa7ff;outline-offset:1px}.hist-item{display:flex;align-items:center;gap:8px;padding:8px 10px;border-radius:9px;color:#1b2330;border:1px solid transparent;margin-top:5px;font-size:13.5px}.hist-item:hover{background:#f5f8ff;border-color:#dbe5ff}.hist-item.current{background:#edf3ff;border-color:#b9ceff;font-weight:600}.hist-name{flex:1 1 auto;word-break:break-all}.hist-sub{flex:0 0 auto;color:#657086;font-size:12px;font-weight:400}.hist-del{flex:0 0 auto;width:24px;height:24px;border-radius:7px;border:1px solid #e1e6f0;background:#f5f7fb;color:#8a94a6;font-size:16px;line-height:1;display:inline-flex;align-items:center;justify-content:center;cursor:pointer;padding:0}.hist-del:hover{background:#fee9e7;border-color:#f2b8b2;color:#c0392b}.hist-del:focus{outline:2px solid #7aa7ff;outline-offset:1px}")
                .append(".pbox{position:relative}.fsExit{display:none}.vol{width:96px;vertical-align:middle}.pict{width:86px;vertical-align:middle}.pval{display:inline-block;min-width:38px;text-align:right;font-size:12px;color:#475569}.snapmsg{display:none;font-size:12px;color:#146c3a;margin-left:4px}.snapmsg.show{display:inline}.pipmsg{display:none;font-size:12px;color:#b42318}.pipmsg.show{display:inline}.sleepinfo{display:none;font-size:12px;color:#9a4a06;background:#fff7e6;border:1px solid #f5d08a;border-radius:7px;padding:3px 8px;white-space:nowrap}.sleepinfo.show{display:inline}.frameinfo{font-size:12px;color:#2456d6;font-weight:600;margin-left:2px}.abbox{display:inline-flex;align-items:center;gap:6px;flex-wrap:wrap}.abinfo{font-size:12px;color:#657086;white-space:nowrap}.abinfo.on{color:#2456d6;background:#eef4ff;border:1px solid #bfd2ff;border-radius:7px;padding:2px 7px;font-weight:600}.abinfo.warn{color:#b42318;font-weight:600}.seekbox{display:inline-flex;align-items:center;gap:6px;flex-wrap:wrap}.seekinput{width:142px;padding:5px 8px;border:1px solid #cfd8e6;border-radius:7px;font-size:12.5px;font-family:inherit;color:#1b2330}.seekmsg{display:none;font-size:12px;color:#146c3a;font-weight:600}.seekmsg.show{display:inline}.seekmsg.warn{display:inline;color:#b42318}")
                .append(".keys-mask{display:none;position:fixed;inset:0;z-index:10002;background:rgba(15,23,42,.62);align-items:center;justify-content:center;padding:16px}.keys-mask.show{display:flex}")
                .append(".keys-box{background:#fff;color:#1b2330;border-radius:14px;box-shadow:0 24px 60px rgba(15,23,42,.35);padding:16px 18px;width:100%;max-width:520px;max-height:86vh;overflow:auto}.keys-head{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:10px;font-size:15px}")
                .append(".keys-grid{display:grid;grid-template-columns:auto 1fr;gap:8px 12px;align-items:center;font-size:13px;line-height:1.5}.keys-grid .kbd{justify-self:start;display:inline-block;background:#eef2f8;border:1px solid #d5dcea;border-radius:6px;padding:2px 8px;font-family:ui-monospace,Consolas,monospace;font-size:12px;color:#1b2330;white-space:nowrap}.keys-foot{margin-top:12px;font-size:12px;color:#657086}")
                .append("body.webfs{overflow:hidden;background:#000}body.webfs .wrap{max-width:none;padding:0}body.webfs .wrap>*{display:none}")
                .append("body.webfs .wrap>#playerCard{display:flex;position:fixed;inset:0;z-index:9999;margin:0;padding:0;border:0;border-radius:0;background:#000;align-items:center;justify-content:center}")
                .append("body.webfs #playerCard>*{display:none!important}body.webfs #playerCard>#playerBox{display:flex!important;width:100%;height:100%;align-items:center;justify-content:center}")
                .append("body.webfs .pbox .pv{width:100vw;height:100vh;max-height:none;object-fit:contain;border-radius:0;border:0}")
                .append(".pv.fit-cover{aspect-ratio:16/9;height:auto;object-fit:cover}.pv.fit-fill{aspect-ratio:16/9;height:auto;object-fit:fill}")
                .append("body.webfs .pbox .pv.fit-cover{object-fit:cover}body.webfs .pbox .pv.fit-fill{object-fit:fill}")
                .append("body.webfs .fsExit{display:block;position:fixed;top:14px;right:16px;z-index:10001;background:rgba(15,23,42,.78);color:#fff;border:1px solid rgba(255,255,255,.35);border-radius:8px;padding:7px 12px;font-size:13px;cursor:pointer;font-family:inherit}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>").append(kind).append("预览</h1><div class=\"muted\">手机内路径 /root/share/").append(esc(rel))
                .append(" · <a href=\"").append(attr(dirUrl(parentRel))).append("\">← 返回所在目录</a>")
                .append(" · <a href=\"/\">内网服务台</a></div>")
                .append("<div class=\"card\" id=\"playerCard\"><div class=\"muted\" style=\"margin-bottom:10px\">")
                .append(esc(f.getName())).append(" · ").append(humanSize(f.length())).append(" · ").append(esc(mime)).append("</div>");
        if (video) {
            sb.append("<div id=\"playerBox\" class=\"pbox\"><video id=\"mediaPlayer\" class=\"pv\" controls preload=\"metadata\" playsinline data-rel=\"").append(attr(rel)).append("\" src=\"").append(attr(mediaUrl)).append("\">");
            for (int i = 0; i < subs.size(); i++) {
                java.io.File sf = subs.get(i);
                String sRel = parentRel.isEmpty() ? sf.getName() : parentRel + "/" + sf.getName();
                sb.append("<track kind=\"subtitles\" label=\"").append(attr(subLabels.get(i))).append("\" srclang=\"zh\" src=\"/files/subtitle?path=")
                        .append(attr(urlEnc(sRel))).append("\"").append(i == 0 ? " default" : "").append(">");
            }
            sb.append("</video><button type=\"button\" class=\"fsExit\" id=\"fsExit\">退出网页全屏 (Esc)</button>").append(keysPanelHtml(true, !subs.isEmpty())).append("</div>");
        } else {
            sb.append("<audio id=\"mediaPlayer\" class=\"aud\" controls preload=\"metadata\" data-rel=\"").append(attr(rel)).append("\" src=\"").append(attr(mediaUrl)).append("\"></audio>").append(keysPanelHtml(false, false));
        }
        sb.append("<div class=\"bar\"><span id=\"navBox\">");
        if (prevHref != null) sb.append("<a class=\"btn ghost\" id=\"prevLink\" href=\"").append(attr(prevHref)).append("\">← 上一个</a>");
        else sb.append("<span class=\"btn ghost disabled\" id=\"prevDisabled\">← 上一个</span>");
        if (nextHref != null) sb.append("<a class=\"btn\" id=\"nextLink\" href=\"").append(attr(nextHref)).append("\">下一个 →</a>");
        else sb.append("<span class=\"btn disabled\" id=\"nextDisabled\">下一个 →</span>");
        sb.append("</span><a class=\"btn ghost\" href=\"").append(attr(fileUrl)).append("\">下载原文件</a>")
                .append("<label class=\"chk\"><input type=\"checkbox\" id=\"autoNext\" checked> 播完自动播放下一个</label></div>")
                .append("<div class=\"bar tools\"><label>倍速 <select id=\"playRate\">")
                .append("<option value=\"0.5\">0.5×</option><option value=\"0.75\">0.75×</option><option value=\"1\" selected>1×</option>")
                .append("<option value=\"1.25\">1.25×</option><option value=\"1.5\">1.5×</option><option value=\"2\">2×</option></select></label>")
                .append("<label>播放模式 <select id=\"playMode\" title=\"播放模式（L 切换）\"><option value=\"seq\" selected>顺序播放</option><option value=\"list\">列表循环</option><option value=\"one\">单曲循环</option><option value=\"shuffle\">随机播放</option></select></label>")
                .append("<label>定时关闭 <select id=\"sleepSel\" title=\"定时关闭（到点自动暂停）\"><option value=\"0\" selected>关闭</option><option value=\"15\">15 分钟</option><option value=\"30\">30 分钟</option><option value=\"60\">60 分钟</option><option value=\"90\">90 分钟</option></select></label><span id=\"sleepInfo\" class=\"sleepinfo\"></span>")
                .append("<span id=\"abBox\" class=\"abbox\"><button type=\"button\" class=\"obtn\" id=\"abA\" title=\"设置 A-B 循环起点（Shift+A）\">设 A</button><button type=\"button\" class=\"obtn\" id=\"abB\" title=\"设置 A-B 循环终点（Shift+B）\">设 B</button><button type=\"button\" class=\"obtn\" id=\"abClear\" title=\"清除 A-B 循环（Shift+X）\">清除 A-B</button><span id=\"abInfo\" class=\"abinfo\">未设置 A-B</span></span>")
                .append("<span id=\"seekBox\" class=\"seekbox\"><input type=\"text\" id=\"seekInput\" class=\"seekinput\" placeholder=\"时间，如 1:30 或 90\" inputmode=\"decimal\" aria-label=\"跳转到指定时间\"><button type=\"button\" class=\"obtn\" id=\"seekGo\" title=\"跳转到输入的时间\">跳转</button><button type=\"button\" class=\"obtn\" id=\"seekBack30\" title=\"快退 30 秒（PageDown）\">-30s</button><button type=\"button\" class=\"obtn\" id=\"seekFwd30\" title=\"快进 30 秒（PageUp）\">+30s</button><button type=\"button\" class=\"obtn\" id=\"shareBtn\" title=\"复制带当前播放时间的链接\">复制时间链接</button><span id=\"seekMsg\" class=\"seekmsg\"></span></span>")
                .append("<button type=\"button\" class=\"btn ghost\" id=\"replayBtn\">从头播放</button>")
                .append("<button type=\"button\" class=\"btn ghost\" id=\"keysBtn\" title=\"查看快捷键（?）\" aria-expanded=\"false\" aria-controls=\"keysPanel\">快捷键</button>");
        if (video) sb.append("<button type=\"button\" class=\"btn ghost\" id=\"fsBtn\" title=\"网页全屏（F），Esc 退出\">网页全屏</button>");
        if (video) sb.append("<button type=\"button\" class=\"btn ghost\" id=\"pipBtn\" title=\"画中画（P）\">画中画</button><span class=\"pipmsg\" id=\"pipMsg\"></span>")
                .append("<label>画面 <select id=\"fitSel\" title=\"画面适配（A 切换）\"><option value=\"contain\" selected>完整显示</option><option value=\"cover\">裁剪铺满</option><option value=\"fill\">拉伸铺满</option></select></label>");
        sb.append("<span class=\"sep\"></span><label class=\"chk\">音量 <input type=\"range\" id=\"volRange\" class=\"vol\" min=\"0\" max=\"1\" step=\"0.05\" value=\"1\" aria-label=\"音量\"></label>")
                .append("<button type=\"button\" class=\"btn ghost\" id=\"muteBtn\" title=\"静音（M）\">静音</button>");
        if (!subs.isEmpty()) {
            sb.append("<span class=\"sep\"></span><label>字幕 <select id=\"subSel\">");
            for (int i = 0; i < subLabels.size(); i++) {
                sb.append("<option value=\"").append(i).append("\">").append(esc(subLabels.get(i))).append("</option>");
            }
            sb.append("</select></label><label class=\"chk\"><input type=\"checkbox\" id=\"subOn\" checked> 显示字幕</label>");
        }
        sb.append("</div>");
        if (video) {
            sb.append("<div class=\"bar tools pictool\" id=\"picTools\"><span class=\"muted\">画面调节</span>")
                    .append("<label>亮度 <input type=\"range\" id=\"brightRange\" class=\"pict\" min=\"0.5\" max=\"1.5\" step=\"0.05\" value=\"1\" aria-label=\"亮度\"><span class=\"pval\" id=\"brightVal\">100%</span></label>")
                    .append("<label>对比度 <input type=\"range\" id=\"contrastRange\" class=\"pict\" min=\"0.5\" max=\"1.5\" step=\"0.05\" value=\"1\" aria-label=\"对比度\"><span class=\"pval\" id=\"contrastVal\">100%</span></label>")
                    .append("<label>饱和度 <input type=\"range\" id=\"saturateRange\" class=\"pict\" min=\"0\" max=\"2\" step=\"0.05\" value=\"1\" aria-label=\"饱和度\"><span class=\"pval\" id=\"saturateVal\">100%</span></label>")
                    .append("<button type=\"button\" class=\"obtn\" id=\"picReset\">重置画面</button><button type=\"button\" class=\"btn ghost\" id=\"snapBtn\" title=\"截取当前帧保存为 PNG（C）\">截取画面</button><span class=\"snapmsg\" id=\"snapMsg\"></span><button type=\"button\" class=\"obtn\" id=\"prevFrameBtn\" title=\"上一帧（,）\">上一帧</button><button type=\"button\" class=\"obtn\" id=\"nextFrameBtn\" title=\"下一帧（.）\">下一帧</button><span id=\"frameInfo\" class=\"frameinfo\"></span></div>");
        }
        if (!subs.isEmpty()) {
            sb.append("<div class=\"bar tools subbar\" id=\"subTools\"><label>字幕字号 <select id=\"subSize\">")
                    .append("<option value=\"16\">小</option><option value=\"19\" selected>中</option><option value=\"24\">大</option><option value=\"30\">特大</option></select></label>")
                    .append("<label>字幕颜色 <select id=\"subColor\"><option value=\"white\" selected>白色</option><option value=\"yellow\">黄色</option><option value=\"cyan\">青色</option><option value=\"green\">绿色</option></select></label>")
                    .append("<label>字幕背景 <select id=\"subBg\"><option value=\"dark\" selected>半透明黑</option><option value=\"solid\">纯黑</option><option value=\"slate\">深蓝灰</option><option value=\"none\">无背景</option></select></label>")
                    .append("<label>字幕位置 <select id=\"subPos\" title=\"字幕垂直位置\"><option value=\"80\" selected>默认（下方）</option><option value=\"65\">较高</option><option value=\"50\">居中</option><option value=\"10\">顶部</option></select></label>")
                    .append("<label class=\"chk\"><input type=\"checkbox\" id=\"subOutline\"> 字幕描边</label>")
                    .append("<span class=\"muted\">字幕偏移</span><button type=\"button\" class=\"obtn\" id=\"subEarlier\">-0.5s</button>")
                    .append("<span id=\"subOffText\">0.0s</span><button type=\"button\" class=\"obtn\" id=\"subLater\">+0.5s</button>")
                    .append("<button type=\"button\" class=\"obtn\" id=\"subReset\">归零</button></div>");
        }
        sb.append("<div class=\"tip\" id=\"resumeTip\"><span id=\"resumeText\"></span><button type=\"button\" id=\"startOverBtn\">从头播放</button></div>");
        if (!subs.isEmpty()) {
            sb.append("<div class=\"hint\" id=\"subHint\">已匹配同目录字幕：");
            for (int i = 0; i < subs.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(esc(subs.get(i).getName()));
            }
            sb.append("（.srt / .vtt 自动转为 WebVTT，.ass / .ssa 在线提取对白转 WebVTT；默认显示首条，可切换或取消勾选关闭；字号、颜色、背景、描边与位置会记在本机浏览器，所选字幕轨、显示开关与时间轴偏移按当前视频记忆，Shift+←/→ 可 0.1 秒微调偏移）</div>");
        }
        sb.append("<div class=\"hint\">浏览器内直接播放，支持拖动进度（HTTP Range 分段加载）；播完默认自动切到同目录下一个音视频，可取消勾选关闭；支持 0.5×–2× 倍速、按文件记忆播放进度并续播、播放模式（顺序播放 / 列表循环 / 单曲循环 / 随机播放）、定时关闭（15 / 30 / 60 / 90 分钟，到点自动暂停，跨集继续计时）与从头播放（支持 A-B 区间循环：设 A / 设 B / 清除 A-B，Shift+A 设起点、Shift+B 设终点、Shift+X 清除，循环在区间内跳回 A 点；支持输入时间跳转与 ±30 秒快进退，PageUp / PageDown 快进 / 快退 30 秒，并可点击「复制时间链接」复制带当前播放时间的链接，打开后自动定位到该时间）；视频会自动匹配同目录同名 .srt / .vtt / .ass / .ssa 字幕（在线转为 WebVTT，可切换或关闭字幕，并支持字幕字号四档、颜色/背景/描边、垂直位置与 ±0.5 秒偏移按钮（Shift+←/→ 每次 0.1 秒微调，按视频记住所选字幕轨与显示开关））；视频支持网页全屏（F / Esc）、画中画（P，浏览器支持时）、画面适配（完整显示 / 裁剪铺满 / 拉伸铺满，A 切换并记住选择）、画面亮度/对比度/饱和度调节（重置画面恢复默认，记在本机浏览器）、截取当前帧（点击「截取画面」或按 C，保存原始分辨率 PNG 并套用画面滤镜）与键盘快捷键（空格 播放/暂停、←/→ 快退/快进 5 秒、↑/↓ 音量、M 静音，L 切换播放模式，[ / ] 上一个 / 下一个，视频按 , / . 上一帧 / 下一帧（暂停并微调 1/30 秒），视频有字幕时 V 显示 / 隐藏字幕，按 ? 或点击「快捷键」查看全部并暂停其他快捷键响应）；音量与静音状态会记在本机浏览器；同目录播放列表支持按文件名搜索、按类型（全部 / 视频 / 音频）筛选、星标收藏与「仅看收藏」筛选并可按名称 / 大小 / 修改时间升降序排序，或选择「手动排序」用每项 ↑ / ↓ 调整顺序并记住（排序同时作用于上一个 / 下一个与顺序、列表循环播放）；底部「最近播放」记录最近 20 条（含上次进度），可继续播放、单条删除或清空；切换与连播不经过第三方服务。</div></div>");
        sb.append("<div class=\"card playlist\" id=\"playlistCard\"><div class=\"pl-head\"><b>同目录播放列表</b><span id=\"plCurPos\" class=\"muted\">共 ").append(total)
                .append(" 个音视频 · 当前第 ").append(curIdx >= 0 ? (curIdx + 1) : 1).append(" / ").append(total >= 1 ? total : 1)
                .append(" 个</span></div><div class=\"pl-filter\"><input type=\"search\" id=\"plFilter\" placeholder=\"搜索播放列表文件名\" aria-label=\"搜索播放列表文件名\"><select id=\"plType\" title=\"按类型筛选\" aria-label=\"按类型筛选\"><option value=\"all\" selected>全部类型</option><option value=\"video\">仅视频</option><option value=\"audio\">仅音频</option></select><select id=\"plSort\" title=\"播放列表排序\" aria-label=\"播放列表排序\"><option value=\"name-asc\" selected>名称升序</option><option value=\"name-desc\">名称降序</option><option value=\"size-desc\">大小从大到小</option><option value=\"size-asc\">大小从小到大</option><option value=\"time-desc\">最新在前</option><option value=\"time-asc\">最早在前</option><option value=\"manual\">手动排序</option></select><span id=\"plMatch\" class=\"muted\">共 ").append(total).append(" 项</span><span id=\"plFavCount\" class=\"muted\">收藏 0</span><label class=\"chk\"><input type=\"checkbox\" id=\"plFavOnly\"> 仅看收藏</label><button type=\"button\" class=\"obtn\" id=\"plClear\">清除筛选</button></div><div class=\"pl-empty\" id=\"plEmpty\">没有匹配的播放项</div><div id=\"plList\" class=\"pl-list\">");
        for (int i = from; i < to; i++) {
            java.io.File s = media.get(i);
            String sm = mediaMime(s.getName());
            boolean isVideo = sm != null && sm.startsWith("video/");
            String icon = isVideo ? "🎬" : "🎵";
            String dtype = isVideo ? "video" : "audio";
            String itemRel = parentRel.isEmpty() ? s.getName() : parentRel + "/" + s.getName();
            if (i == curIdx) {
                sb.append("<div class=\"pl-item current\" data-media=\"current\" data-rel=\"").append(attr(itemRel)).append("\" data-type=\"").append(dtype).append("\" data-name=\"").append(attr(s.getName().toLowerCase())).append("\" data-size=\"").append(s.length()).append("\" data-mtime=\"").append(s.lastModified()).append("\" data-url=\"").append(attr(mediaPreviewUrl(rel, true))).append("\"><span class=\"pl-ico\">").append(icon)
                        .append("</span><span class=\"pl-name\">").append(esc(s.getName()))
                        .append("</span><span class=\"pl-size\">").append(humanSize(s.length()))
                        .append("</span><span class=\"pl-fav\" role=\"button\" tabindex=\"0\" data-rel=\"").append(attr(itemRel)).append("\" title=\"收藏 / 取消收藏\" aria-label=\"收藏 / 取消收藏\">☆</span><span class=\"pl-mv-group\"><span class=\"pl-mv pl-up\" role=\"button\" tabindex=\"0\" data-dir=\"-1\" title=\"上移\" aria-label=\"上移\">↑</span><span class=\"pl-mv pl-down\" role=\"button\" tabindex=\"0\" data-dir=\"1\" title=\"下移\" aria-label=\"下移\">↓</span></span><span class=\"pl-badge\">正在播放</span></div>");
            } else {
                String href = mediaPreviewUrl(itemRel, true);
                sb.append("<a class=\"pl-item\" data-type=\"").append(dtype).append("\" data-rel=\"").append(attr(itemRel)).append("\" data-name=\"").append(attr(s.getName().toLowerCase())).append("\" data-size=\"").append(s.length()).append("\" data-mtime=\"").append(s.lastModified()).append("\" data-url=\"").append(attr(href)).append("\" href=\"").append(attr(href)).append("\"><span class=\"pl-ico\">").append(icon)
                        .append("</span><span class=\"pl-name\">").append(esc(s.getName()))
                        .append("</span><span class=\"pl-size\">").append(humanSize(s.length())).append("</span><span class=\"pl-fav\" role=\"button\" tabindex=\"0\" data-rel=\"").append(attr(itemRel)).append("\" title=\"收藏 / 取消收藏\" aria-label=\"收藏 / 取消收藏\">☆</span><span class=\"pl-mv-group\"><span class=\"pl-mv pl-up\" role=\"button\" tabindex=\"0\" data-dir=\"-1\" title=\"上移\" aria-label=\"上移\">↑</span><span class=\"pl-mv pl-down\" role=\"button\" tabindex=\"0\" data-dir=\"1\" title=\"下移\" aria-label=\"下移\">↓</span></span></a>");
            }
        }
        sb.append("</div>");
        if (total > maxList) {
            sb.append("<div class=\"pl-more\">仅显示第 ").append(from + 1).append("–").append(to).append(" 项，同目录共 ").append(total).append(" 个音视频</div>");
        }
        sb.append("</div>");
        sb.append("<div class=\"card\" id=\"historyCard\"><div class=\"pl-head\"><b>最近播放</b><span class=\"muted\" id=\"historyCount\">最多保留 20 条</span><button type=\"button\" class=\"obtn\" id=\"historyClear\">清空历史</button></div><div id=\"historyList\"></div><div class=\"pl-empty\" id=\"historyEmpty\">暂无最近播放记录</div></div>");
        sb.append(castUiHtml(rel, false, null, !video, video, castSubs));
        sb.append(recentCastWidgetHtml());
        sb.append("</div>")
                .append("<script>(function(){var p=document.getElementById('mediaPlayer'),a=document.getElementById('autoNext');")
                .append("var rate=document.getElementById('playRate'),modeSel=document.getElementById('playMode'),replay=document.getElementById('replayBtn'),tip=document.getElementById('resumeTip'),tipText=document.getElementById('resumeText'),over=document.getElementById('startOverBtn');")
                .append("var subSel=document.getElementById('subSel'),subOn=document.getElementById('subOn');var vol=document.getElementById('volRange'),muteBtn=document.getElementById('muteBtn');")
                .append("if(!p)return;var K='agentos.play.autoNext',KR='agentos.play.rate',KL='agentos.play.loop',KMODE='agentos.play.mode';var rel=p.getAttribute('data-rel')||'';var KP='agentos.play.pos:'+encodeURIComponent(rel);")
                .append("function get(k){try{return localStorage.getItem(k);}catch(e){return null;}}function set(k,v){try{localStorage.setItem(k,v);}catch(e){}}function del(k){try{localStorage.removeItem(k);}catch(e){}}")
                .append("function applyMode(){if(!modeSel)return;var md=modeSel.value||'seq';p.loop=(md==='one');}function needAuto(md){return md==='list'||md==='shuffle';}function syncAutoForMode(){if(modeSel&&needAuto(modeSel.value)&&a&&!a.checked){a.checked=true;set(K,'1');}}if(a){if(get(K)==='0')a.checked=false;a.addEventListener('change',function(){if(!a.checked&&modeSel&&needAuto(modeSel.value)){modeSel.value='seq';applyMode();set(KMODE,'seq');}set(K,a.checked?'1':'0');});}")
                .append("if(modeSel){var sm=get(KMODE);if(!sm&&get(KL)==='1')sm='one';if(sm==='seq'||sm==='list'||sm==='one'||sm==='shuffle')modeSel.value=sm;syncAutoForMode();applyMode();modeSel.addEventListener('change',function(){syncAutoForMode();applyMode();set(KMODE,modeSel.value);});}function cycleMode(){if(!modeSel)return;var mo=['seq','list','one','shuffle'];modeSel.value=mo[(mo.indexOf(modeSel.value)+1)%mo.length];syncAutoForMode();applyMode();set(KMODE,modeSel.value);}")
                .append("var sleepSel=document.getElementById('sleepSel'),sleepInfo=document.getElementById('sleepInfo'),KSLEEP='agentos.play.sleepUntil',KSMIN='agentos.play.sleepMin',sleepTimer=null,sleepExpired=false;function setSleepInfo(t,on){if(!sleepInfo)return;sleepInfo.textContent=t||'';sleepInfo.className=on?'sleepinfo show':'sleepinfo';}function fmtSleep(ms){var s=Math.max(0,Math.ceil(ms/1000)),m=Math.floor(s/60);s=s%60;return m+':'+(s<10?'0':'')+s;}function clearSleep(msg){if(sleepTimer){clearInterval(sleepTimer);sleepTimer=null;}del(KSLEEP);del(KSMIN);if(sleepSel)sleepSel.value='0';sleepExpired=!!msg;setSleepInfo(msg||'',!!msg);}function tickSleep(){var until=parseInt(get(KSLEEP)||'0',10)||0;if(!until)return;var left=until-Date.now();if(left<=0){clearSleep('已到定时时间，已自动暂停');try{p.pause();}catch(e){}return;}setSleepInfo('定时关闭：剩余 '+fmtSleep(left),true);}function startSleepTick(){if(sleepTimer){clearInterval(sleepTimer);sleepTimer=null;}tickSleep();if(parseInt(get(KSLEEP)||'0',10)){sleepTimer=setInterval(tickSleep,500);}}if(sleepSel){var su=parseInt(get(KSLEEP)||'0',10)||0,smn=get(KSMIN)||'0';if(su>Date.now()&&smn!=='0'){var ok=false;for(var si=0;si<sleepSel.options.length;si++){if(sleepSel.options[si].value===smn){ok=true;break;}}sleepSel.value=ok?smn:'0';if(!ok){del(KSLEEP);del(KSMIN);}}else if(su||get(KSMIN)){if(su&&su<=Date.now())sleepExpired=true;del(KSLEEP);del(KSMIN);}startSleepTick();sleepSel.addEventListener('change',function(){var mv=sleepSel.value||'0';sleepExpired=false;if(mv==='0'){clearSleep('');return;}var mm=parseInt(mv,10);if(!(mm>0)){clearSleep('');return;}set(KSLEEP,String(Date.now()+mm*60000));set(KSMIN,mv);startSleepTick();});}")
                .append("var abAbtn=document.getElementById('abA'),abBbtn=document.getElementById('abB'),abClearbtn=document.getElementById('abClear'),abInfo=document.getElementById('abInfo'),abA=null,abB=null;function fmtAB(t){var v=Math.max(0,Math.round((t||0)*10)/10),m=Math.floor(v/60),ss=v-m*60;return m+':'+(ss<10?'0':'')+ss.toFixed(1);}function showAB(warn){if(!abInfo)return;if(warn){abInfo.textContent=warn;abInfo.className='abinfo warn';return;}if(abA!=null&&abB!=null){abInfo.textContent='循环 '+fmtAB(abA)+' – '+fmtAB(abB);abInfo.className='abinfo on';}else if(abA!=null){abInfo.textContent='A '+fmtAB(abA)+' · 再设 B';abInfo.className='abinfo on';}else{abInfo.textContent='未设置 A-B';abInfo.className='abinfo';}}function setAB(){abA=Math.max(0,Math.round((p.currentTime||0)*10)/10);abB=null;showAB();}function setBB(){var t=Math.max(0,Math.round((p.currentTime||0)*10)/10);if(abA==null){showAB('请先设置 A 点');return;}if(t<=abA+0.1){showAB('B 点需晚于 A 点至少 0.1 秒');return;}abB=t;showAB();}function clearAB(){abA=null;abB=null;showAB();}function checkAB(){if(abA!=null&&abB!=null&&!p.paused&&p.currentTime>=abB){try{p.currentTime=abA;}catch(e){}}}if(abAbtn)abAbtn.addEventListener('click',setAB);if(abBbtn)abBbtn.addEventListener('click',setBB);if(abClearbtn)abClearbtn.addEventListener('click',clearAB);p.addEventListener('timeupdate',checkAB);")
                .append("var seekInput=document.getElementById('seekInput'),seekGo=document.getElementById('seekGo'),seekBack30=document.getElementById('seekBack30'),seekFwd30=document.getElementById('seekFwd30'),seekMsg=document.getElementById('seekMsg');function fmtSeek(t){t=Math.max(0,Math.floor(t||0));var h=Math.floor(t/3600),m=Math.floor((t%3600)/60),ss=t%60;return (h?h+':'+(m<10?'0':'')+m:m)+':'+(ss<10?'0':'')+ss;}function setSeekMsg(t,warn){if(!seekMsg)return;seekMsg.textContent=t||'';seekMsg.className=warn?'seekmsg warn':(t?'seekmsg show':'seekmsg');}function parseSeek(v){v=(v||'').trim();if(!v||/^-/.test(v))return NaN;var parts=v.split(':');if(parts.length>3)return NaN;var tot=0;for(var i=0;i<parts.length;i++){var x=parts[i].trim();if(x===''||!/^\\d+(\\.\\d+)?$/.test(x))return NaN;if(i<parts.length-1&&x.indexOf('.')>=0)return NaN;tot=tot*60+parseFloat(x);}return tot;}function seekTo(t,msg){if(!isFinite(t))return;var mx=isFinite(p.duration)?p.duration:Number.MAX_VALUE;t=Math.max(0,Math.min(mx,t));try{p.currentTime=t;}catch(e){return;}setSeekMsg(msg||('已跳转到 '+fmtSeek(t)),false);}function seekInputGo(){var v=seekInput?seekInput.value:'';if(!(v||'').trim()){setSeekMsg('请输入要跳转的时间',true);return;}var t=parseSeek(v);if(!isFinite(t)){setSeekMsg('时间格式无效，请输入秒或 mm:ss',true);return;}seekTo(t);}function nudgeSeek(d){var t=(p.currentTime||0)+d;var mx=isFinite(p.duration)?p.duration:Number.MAX_VALUE;var nt=Math.max(0,Math.min(mx,t));seekTo(t,(d>0?'已快进 30 秒 · ':'已快退 30 秒 · ')+fmtSeek(nt));}if(seekGo)seekGo.addEventListener('click',seekInputGo);if(seekInput)seekInput.addEventListener('keydown',function(e){if(e.key==='Enter'){e.preventDefault();seekInputGo();}});if(seekBack30)seekBack30.addEventListener('click',function(){nudgeSeek(-30);});if(seekFwd30)seekFwd30.addEventListener('click',function(){nudgeSeek(30);});")
                .append("var shareBtn=document.getElementById('shareBtn'),sharedT=null,sharedDone=false;try{var qsT=new URLSearchParams(location.search);if(qsT.has('t')){var qt=parseSeek(qsT.get('t'));if(isFinite(qt))sharedT=qt;}}catch(e){}function fmtShare(t){t=Math.max(0,Math.round((t||0)*10)/10);var m=Math.floor(t/60),ss=t-m*60;return m+':'+(ss<10?'0':'')+ss.toFixed(1);}function shareLink(){var t=Math.max(0,p.currentTime||0);var u;try{u=new URL(location.href);}catch(e){return '';}u.searchParams.set('t',String(Math.round(t*10)/10));u.searchParams.delete('autoplay');return u.href;}function copyShareLink(){var link=shareLink();if(!link){setSeekMsg('复制失败，无法生成链接',true);return;}var t=Math.max(0,p.currentTime||0);function ok(){setSeekMsg('已复制当前时间链接 · '+fmtShare(t),false);}function bad(){setSeekMsg('复制失败，请手动复制地址栏链接',true);}function fallback(){try{var ta=document.createElement('textarea');ta.value=link;ta.setAttribute('readonly','');ta.style.position='fixed';ta.style.opacity='0';document.body.appendChild(ta);ta.select();var done=document.execCommand('copy');ta.remove();if(done)ok();else bad();}catch(e){bad();}}if(navigator.clipboard&&navigator.clipboard.writeText){try{var pr=navigator.clipboard.writeText(link);if(pr&&pr.then)pr.then(ok).catch(fallback);else ok();}catch(e){fallback();}}else fallback();}if(shareBtn)shareBtn.addEventListener('click',copyShareLink);")
                .append("function applyRate(){var r=parseFloat(rate.value)||1;p.defaultPlaybackRate=r;p.playbackRate=r;}")
                .append("if(rate){var sr=get(KR);if(sr){for(var i=0;i<rate.options.length;i++){if(rate.options[i].value===sr){rate.value=sr;break;}}}applyRate();rate.addEventListener('change',function(){applyRate();set(KR,rate.value);});}")
                .append("var fitSel=document.getElementById('fitSel'),KF='agentos.play.fit';function applyFit(){if(!fitSel)return;var v=fitSel.value||'contain';p.classList.remove('fit-cover','fit-fill');if(v==='cover')p.classList.add('fit-cover');else if(v==='fill')p.classList.add('fit-fill');}if(fitSel){var sfit=get(KF);if(sfit){for(var fi=0;fi<fitSel.options.length;fi++){if(fitSel.options[fi].value===sfit){fitSel.value=sfit;break;}}}applyFit();fitSel.addEventListener('change',function(){applyFit();set(KF,fitSel.value);});}var prevFrameBtn=document.getElementById('prevFrameBtn'),nextFrameBtn=document.getElementById('nextFrameBtn'),frameInfo=document.getElementById('frameInfo');function setFrameInfo(t){if(frameInfo)frameInfo.textContent='当前帧 '+(Math.round((t||0)*100)/100).toFixed(2)+'s';}function stepFrame(d){if(!fitSel)return;if(!p.paused){try{p.pause();}catch(e){}}var t=p.currentTime||0,st=1/30,mx=isFinite(p.duration)?p.duration:Number.MAX_VALUE,nt=Math.max(0,Math.min(mx,t+d*st));try{p.currentTime=nt;}catch(e){}setFrameInfo(nt);}if(prevFrameBtn)prevFrameBtn.addEventListener('click',function(){stepFrame(-1);});if(nextFrameBtn)nextFrameBtn.addEventListener('click',function(){stepFrame(1);});p.addEventListener('seeked',function(){if(fitSel&&frameInfo)setFrameInfo(p.currentTime);});")
                .append("var bright=document.getElementById('brightRange'),contrast=document.getElementById('contrastRange'),saturate=document.getElementById('saturateRange'),picReset=document.getElementById('picReset'),brightVal=document.getElementById('brightVal'),contrastVal=document.getElementById('contrastVal'),saturateVal=document.getElementById('saturateVal'),KB='agentos.play.bright',KC='agentos.play.contrast',KSA='agentos.play.saturate';function pPic(v){return Math.round(v*100)+'%';}function applyPic(){if(!bright||!contrast||!saturate)return;var b=parseFloat(bright.value),c=parseFloat(contrast.value),s=parseFloat(saturate.value);if(!isFinite(b))b=1;if(!isFinite(c))c=1;if(!isFinite(s))s=1;var f=(Math.abs(b-1)<0.001&&Math.abs(c-1)<0.001&&Math.abs(s-1)<0.001)?'':'brightness('+b+') contrast('+c+') saturate('+s+')';p.style.filter=f;if(brightVal)brightVal.textContent=pPic(b);if(contrastVal)contrastVal.textContent=pPic(c);if(saturateVal)saturateVal.textContent=pPic(s);}function savePic(){if(bright)set(KB,bright.value);if(contrast)set(KC,contrast.value);if(saturate)set(KSA,saturate.value);}if(bright&&contrast&&saturate){var vb=parseFloat(get(KB)||'');if(isFinite(vb))bright.value=String(Math.max(0.5,Math.min(1.5,vb)));var vc=parseFloat(get(KC)||'');if(isFinite(vc))contrast.value=String(Math.max(0.5,Math.min(1.5,vc)));var vsa=parseFloat(get(KSA)||'');if(isFinite(vsa))saturate.value=String(Math.max(0,Math.min(2,vsa)));applyPic();bright.addEventListener('input',function(){applyPic();savePic();});contrast.addEventListener('input',function(){applyPic();savePic();});saturate.addEventListener('input',function(){applyPic();savePic();});if(picReset)picReset.addEventListener('click',function(){bright.value='1';contrast.value='1';saturate.value='1';applyPic();savePic();});}")
                .append("var snapBtn=document.getElementById('snapBtn'),snapMsg=document.getElementById('snapMsg');function setSnapMsg(t){if(!snapMsg)return;snapMsg.textContent=t||'';snapMsg.className=t?'snapmsg show':'snapmsg';}function snapFrame(){if(!snapBtn)return;if(!p.videoWidth||!p.videoHeight){setSnapMsg('画面尚未就绪，请等待视频加载');return;}var c=document.createElement('canvas');c.width=p.videoWidth;c.height=p.videoHeight;var g=c.getContext('2d');try{if(p.style.filter&&p.style.filter!=='none')g.filter=p.style.filter;}catch(e){}try{g.drawImage(p,0,0,c.width,c.height);}catch(e){setSnapMsg('截取失败：'+((e&&e.message)||'画布不可用'));return;}var nm=(rel.split('/').pop().replace(/\\.[^.]+$/,'')||'video')+'-'+(Math.floor((p.currentTime||0)*10)/10).toFixed(1)+'s.png';function done(u,revoke){var a=document.createElement('a');a.href=u;a.download=nm;document.body.appendChild(a);a.click();a.remove();if(revoke)setTimeout(function(){URL.revokeObjectURL(u);},5000);setSnapMsg('已保存 '+nm+'（'+c.width+'×'+c.height+'）');}if(c.toBlob){c.toBlob(function(b){if(!b){setSnapMsg('截取失败：无法生成 PNG');return;}done(URL.createObjectURL(b),true);},'image/png');}else{done(c.toDataURL('image/png'),false);}}if(snapBtn)snapBtn.addEventListener('click',snapFrame);")
                .append("var KV='agentos.play.vol',KM='agentos.play.muted';function applyVolUI(){if(vol)vol.value=String(Math.round(p.volume*100)/100);if(muteBtn)muteBtn.textContent=p.muted?'取消静音':'静音';}function saveVol(){set(KV,String(Math.round(p.volume*100)/100));set(KM,p.muted?'1':'0');}(function(){var sv=parseFloat(get(KV)||'');if(isFinite(sv)){sv=Math.max(0,Math.min(1,sv));p.volume=sv;}if(get(KM)==='1')p.muted=true;applyVolUI();p.addEventListener('volumechange',function(){applyVolUI();saveVol();});})();")
                .append("if(vol)vol.addEventListener('input',function(){var v=parseFloat(vol.value);if(!isFinite(v))v=1;v=Math.max(0,Math.min(1,v));p.volume=v;if(v>0&&p.muted)p.muted=false;});function toggleMute(){p.muted=!p.muted;}if(muteBtn)muteBtn.addEventListener('click',toggleMute);")
                .append("var KS='agentos.sub.size',KO='agentos.sub.offset:'+encodeURIComponent(rel),KT='agentos.sub.track:'+encodeURIComponent(rel);var subOff=parseFloat(get(KO)||'0')||0;if(subOff<-30||subOff>30)subOff=0;")
                .append("var subSize=document.getElementById('subSize'),subColor=document.getElementById('subColor'),subBg=document.getElementById('subBg'),subPos=document.getElementById('subPos'),subOutline=document.getElementById('subOutline'),subEarlier=document.getElementById('subEarlier'),subLater=document.getElementById('subLater'),subReset=document.getElementById('subReset'),subOffText=document.getElementById('subOffText');var cueBase=(typeof WeakMap!=='undefined')?new WeakMap():null;var KSC='agentos.sub.color',KSB='agentos.sub.bg',KSP='agentos.sub.pos',KSO='agentos.sub.outline',SUBC={white:'#ffffff',yellow:'#ffe14d',cyan:'#7cf7ff',green:'#9cff8a'},SUBB={dark:'rgba(0,0,0,.72)',solid:'rgba(0,0,0,.94)',slate:'rgba(15,23,42,.82)',none:'transparent'};")
                .append("function fmtOff(v){return (v>0?'+':'')+v.toFixed(1)+'s';}function showOff(){if(subOffText)subOffText.textContent=fmtOff(subOff);}")
                .append("function applyOffset(){var tt=p.textTracks;if(!tt||!cueBase)return;for(var i=0;i<tt.length;i++){var cues=tt[i].cues;if(!cues)continue;for(var j=0;j<cues.length;j++){var c=cues[j];var b=cueBase.get(c);if(!b){b={s:c.startTime,e:c.endTime};cueBase.set(c,b);}var ns=Math.max(0,b.s+subOff);var ne=Math.max(ns+0.05,b.e+subOff);try{c.startTime=ns;c.endTime=ne;}catch(e){}if(subPos){var pl=parseFloat(subPos.value);if(isFinite(pl)){try{c.line=pl;}catch(e){}}}}}}")
                .append("function applyCueSize(){var px=19;if(subSize){px=parseInt(subSize.value,10)||19;}var col=SUBC[subColor?subColor.value:'white']||SUBC.white;var bg=SUBB[subBg?subBg.value:'dark']||SUBB.dark;var sh=(subOutline&&subOutline.checked)?'0 0 3px #000,1px 1px 2px #000':'none';var st=document.getElementById('cueStyle');if(!st){st=document.createElement('style');st.id='cueStyle';document.head.appendChild(st);}st.textContent='video::cue{font-size:'+px+'px;color:'+col+';background-color:'+bg+';text-shadow:'+sh+'}';}")
                .append("function restoreSel(el,key){if(!el)return;var v=get(key);if(v){for(var i=0;i<el.options.length;i++){if(el.options[i].value===v){el.value=v;break;}}}}")
                .append("if(subSize){restoreSel(subSize,KS);subSize.addEventListener('change',function(){applyCueSize();set(KS,subSize.value);});}")
                .append("if(subColor){restoreSel(subColor,KSC);subColor.addEventListener('change',function(){applyCueSize();set(KSC,subColor.value);});}")
                .append("if(subBg){restoreSel(subBg,KSB);subBg.addEventListener('change',function(){applyCueSize();set(KSB,subBg.value);});}")
                .append("if(subPos){restoreSel(subPos,KSP);subPos.addEventListener('change',function(){applyOffset();set(KSP,subPos.value);});}")
                .append("if(subOutline){if(get(KSO)==='1')subOutline.checked=true;subOutline.addEventListener('change',function(){applyCueSize();set(KSO,subOutline.checked?'1':'0');});}")
                .append("if(subSize)applyCueSize();")
                .append("function changeOff(d){var v=Math.round((subOff+d)*10)/10;if(v<-30)v=-30;if(v>30)v=30;subOff=v;set(KO,String(subOff));showOff();applyOffset();}")
                .append("if(subEarlier)subEarlier.addEventListener('click',function(){changeOff(-0.5);});if(subLater)subLater.addEventListener('click',function(){changeOff(0.5);});if(subReset)subReset.addEventListener('click',function(){changeOff(-subOff);});showOff();")
                .append("function applySub(){var tt=p.textTracks;if(!tt||!subSel||!subOn)return;var want=subOn.checked?(parseInt(subSel.value,10)||0):-1;for(var i=0;i<tt.length;i++){tt[i].mode=(i===want)?'showing':'disabled';}applyOffset();}")
                .append("var savedTrack=null;try{savedTrack=JSON.parse(get(KT)||'null');}catch(e){}if(subSel&&subOn){if(savedTrack&&typeof savedTrack==='object'){if(typeof savedTrack.i==='number'&&savedTrack.i>=0&&savedTrack.i<subSel.options.length)subSel.value=String(savedTrack.i);if(typeof savedTrack.on==='boolean')subOn.checked=savedTrack.on;}var saveSubTrack=function(){set(KT,JSON.stringify({i:parseInt(subSel.value,10)||0,on:!!subOn.checked}));};var trks=document.querySelectorAll('track');for(var ti=0;ti<trks.length;ti++){trks[ti].addEventListener('load',applyOffset);}applySub();subOn.addEventListener('change',function(){saveSubTrack();applySub();setTimeout(applyOffset,80);});subSel.addEventListener('change',function(){saveSubTrack();applySub();setTimeout(applyOffset,120);});if(subOff!==0||(subPos&&subPos.value!=='80')){var rt=0;var wf=function(){applyOffset();if(rt++<15)setTimeout(wf,120);};setTimeout(wf,50);}}")
                .append("function fmt(t){t=Math.max(0,Math.floor(t||0));var m=Math.floor(t/60),s=t%60;return m+':'+(s<10?'0':'')+s;}")
                .append("var fsBtn=document.getElementById('fsBtn'),fsExit=document.getElementById('fsExit');function fsOn(){return document.body.classList.contains('webfs');}function setFs(on){if(!fsBtn)return;if(on){document.body.classList.add('webfs');fsBtn.textContent='退出网页全屏';try{window.scrollTo(0,0);}catch(e){}}else{document.body.classList.remove('webfs');fsBtn.textContent='网页全屏';}}function toggleFs(){setFs(!fsOn());}")
                .append("if(fsBtn)fsBtn.addEventListener('click',toggleFs);if(fsExit)fsExit.addEventListener('click',function(){setFs(false);});")
                .append("var pipBtn=document.getElementById('pipBtn'),pipMsg=document.getElementById('pipMsg');function pipOn(){return document.pictureInPictureElement===p;}function setPipMsg(t){if(!pipMsg)return;if(t){pipMsg.textContent=t;pipMsg.className='pipmsg show';}else{pipMsg.textContent='';pipMsg.className='pipmsg';}}")
                .append("if(pipBtn){if(!document.pictureInPictureEnabled||typeof p.requestPictureInPicture!=='function'){pipBtn.className='btn ghost disabled';pipBtn.title='当前浏览器不支持画中画';pipBtn.setAttribute('aria-disabled','true');}else{var syncPip=function(){pipBtn.textContent=pipOn()?'退出画中画':'画中画';};var togglePip=function(){setPipMsg('');if(pipOn()){document.exitPictureInPicture().then(syncPip).catch(function(){syncPip();});return;}try{var r=p.requestPictureInPicture();if(r&&r.then){r.then(syncPip).catch(function(e){setPipMsg('无法进入画中画：'+(e&&e.message?e.message:'浏览器限制'));});}else{syncPip();}}catch(e){setPipMsg('无法进入画中画');}};pipBtn.addEventListener('click',togglePip);p.addEventListener('enterpictureinpicture',syncPip);p.addEventListener('leavepictureinpicture',syncPip);}}")
                .append("var keysBtn=document.getElementById('keysBtn'),keysPanel=document.getElementById('keysPanel'),keysClose=document.getElementById('keysClose');function keysOn(){return !!(keysPanel&&keysPanel.className.indexOf('show')>=0);}function setKeys(on){if(!keysPanel)return;keysPanel.className=on?'keys-mask show':'keys-mask';if(keysBtn)keysBtn.setAttribute('aria-expanded',on?'true':'false');}if(keysBtn)keysBtn.addEventListener('click',function(){setKeys(!keysOn());});if(keysClose)keysClose.addEventListener('click',function(){setKeys(false);});if(keysPanel)keysPanel.addEventListener('click',function(e){if(e.target===keysPanel)setKeys(false);});")
                .append("document.addEventListener('keydown',function(e){var tf=e.target;if(tf&&tf.classList&&(tf.classList.contains('pl-fav')||tf.classList.contains('pl-mv')||tf.classList.contains('hist-del')))return;if(e.ctrlKey||e.metaKey||e.altKey)return;var tg=e.target&&e.target.tagName;if(tg==='INPUT'||tg==='SELECT'||tg==='TEXTAREA')return;var k=e.key;if(keysOn()){if(k==='Escape'||k==='?'){e.preventDefault();setKeys(false);}return;}if(k==='?'){if(keysPanel){e.preventDefault();setKeys(true);}return;}if(e.shiftKey&&(k==='a'||k==='A')){e.preventDefault();setAB();return;}if(e.shiftKey&&(k==='b'||k==='B')){e.preventDefault();setBB();return;}if(e.shiftKey&&(k==='x'||k==='X')){e.preventDefault();clearAB();return;}if(k==='PageUp'){e.preventDefault();nudgeSeek(30);return;}if(k==='PageDown'){e.preventDefault();nudgeSeek(-30);return;}if((k==='l'||k==='L')&&modeSel){e.preventDefault();cycleMode();return;}if(k==='['||k===']'){var nav=k==='['?document.getElementById('prevLink'):document.getElementById('nextLink');if(nav){e.preventDefault();location.href=nav.getAttribute('href');}return;}if((k==='v'||k==='V')&&subOn){e.preventDefault();subOn.checked=!subOn.checked;subOn.dispatchEvent(new Event('change'));return;}if(e.shiftKey&&(k==='ArrowLeft'||k==='ArrowRight')&&subOffText&&subSel){e.preventDefault();changeOff(k==='ArrowLeft'?-0.1:0.1);return;}if(k===' '||k==='Spacebar'){e.preventDefault();if(p.paused){var pr=p.play();if(pr&&pr.catch)pr.catch(function(){});}else p.pause();}else if(k==='ArrowLeft'){e.preventDefault();p.currentTime=Math.max(0,p.currentTime-5);}else if(k==='ArrowRight'){e.preventDefault();p.currentTime=isFinite(p.duration)?Math.min(p.duration,p.currentTime+5):p.currentTime+5;}else if(k==='ArrowUp'){e.preventDefault();if(p.muted)p.muted=false;p.volume=Math.min(1,Math.round((p.volume+0.05)*100)/100);}else if(k==='ArrowDown'){e.preventDefault();if(p.muted)p.muted=false;p.volume=Math.max(0,Math.round((p.volume-0.05)*100)/100);}else if(k==='m'||k==='M'){if(muteBtn){e.preventDefault();toggleMute();}}else if(k==='p'||k==='P'){if(pipBtn&&pipBtn.className.indexOf('disabled')<0){e.preventDefault();pipBtn.click();}}else if(k==='a'||k==='A'){if(fitSel){e.preventDefault();var fo=['contain','cover','fill'];fitSel.value=fo[(fo.indexOf(fitSel.value)+1)%fo.length];applyFit();set(KF,fitSel.value);}}else if(k==='c'||k==='C'){if(snapBtn){e.preventDefault();snapFrame();}}else if(k===','||k==='.'){if(fitSel){e.preventDefault();stepFrame(k===','?-1:1);}}else if(k==='f'||k==='F'){if(fsBtn){e.preventDefault();toggleFs();}}else if(k==='Escape'){if(fsOn()){e.preventDefault();setFs(false);}}});")
                .append("function savePos(){if(p.ended)return;var t=p.currentTime;if(t>0.5&&isFinite(p.duration)&&t<p.duration-0.5)set(KP,String(t));touchHistory(t,isFinite(p.duration)?p.duration:0,true);}")
                .append("var lastSave=0;p.addEventListener('timeupdate',function(){var now=Date.now();if(now-lastSave>=1000){lastSave=now;savePos();}});p.addEventListener('pause',function(){savePos();renderHistory();});p.addEventListener('pagehide',savePos);")
                .append("function clearPos(){del(KP);if(tip)tip.className='tip';}")
                .append("function onMeta(){if(sharedT!=null){var mx=isFinite(p.duration)?p.duration:Number.MAX_VALUE;var st=Math.max(0,Math.min(mx,sharedT));try{p.currentTime=st;}catch(e){}setSeekMsg('已定位到分享时间 '+fmtShare(st),false);if(tip&&tipText){tipText.textContent='已定位到分享时间 '+fmtShare(st);tip.className='tip show';}sharedT=null;sharedDone=true;try{var cu=new URL(location.href);cu.searchParams.delete('t');history.replaceState(null,'',cu.href);}catch(e){}return;}if(sharedDone)return;var sv=parseFloat(get(KP)||'0')||0;if(sv>=1&&isFinite(p.duration)&&sv<p.duration-0.8){p.currentTime=sv;if(tip&&tipText){tipText.textContent='已从上次播放位置 '+fmt(sv)+' 继续';tip.className='tip show';}}}")
                .append("if(p.readyState>=1)onMeta();else p.addEventListener('loadedmetadata',onMeta);")
                .append("function startOver(){clearPos();try{p.currentTime=0;}catch(e){}var pr=p.play();if(pr&&pr.catch)pr.catch(function(){});}if(replay)replay.addEventListener('click',startOver);if(over)over.addEventListener('click',startOver);")
                .append("p.addEventListener('ended',function(){if(abA!=null&&abB!=null){try{p.currentTime=abA;}catch(e){}var ra=p.play();if(ra&&ra.catch)ra.catch(function(){});return;}clearPos();touchHistory(0,isFinite(p.duration)?p.duration:0);var md=modeSel?modeSel.value:'seq';if(md==='one')return;if(a&&!a.checked)return;if(md==='shuffle'){var pool=document.querySelectorAll('#playlistCard a.pl-item[href]');if(pool.length){var pick=pool[Math.floor(Math.random()*pool.length)];location.href=pick.getAttribute('href');return;}try{p.currentTime=0;var pr=p.play();if(pr&&pr.catch)pr.catch(function(){});}catch(e){}return;}var nx=navHref(1);if(nx){location.href=nx;return;}if(md==='list'){var arr=plOrder(),first=arr.length?arr[0]:null;if(first&&first.getAttribute('data-media')!=='current'&&first.getAttribute('data-url')){location.href=first.getAttribute('data-url');return;}try{p.currentTime=0;var pr=p.play();if(pr&&pr.catch)pr.catch(function(){});}catch(e){}}});")
                .append("var KFAV='agentos.play.favs';function readFavs(){try{var a=JSON.parse(get(KFAV)||'[]');if(!Array.isArray(a))return [];var o=[];for(var i=0;i<a.length;i++){if(typeof a[i]==='string'&&o.indexOf(a[i])<0)o.push(a[i]);}return o;}catch(e){return [];}}function writeFavs(a){try{set(KFAV,JSON.stringify(a));}catch(e){}}function syncFavUI(){var favs=readFavs(),els=document.querySelectorAll('#playlistCard .pl-fav'),cnt=0;for(var i=0;i<els.length;i++){var el=els[i],r=el.getAttribute('data-rel')||'',on=favs.indexOf(r)>=0;el.className='pl-fav'+(on?' on':'');el.textContent=on?'★':'☆';el.setAttribute('aria-pressed',on?'true':'false');if(on)cnt++;}var fc=document.getElementById('plFavCount');if(fc)fc.textContent='收藏 '+cnt;}function toggleFav(r){if(!r)return;var favs=readFavs(),ix=favs.indexOf(r);if(ix>=0)favs.splice(ix,1);else favs.push(r);writeFavs(favs);syncFavUI();applyPlFilter();}document.addEventListener('click',function(e){var el=e.target&&e.target.closest?e.target.closest('.pl-fav'):null;if(!el)return;e.preventDefault();e.stopPropagation();toggleFav(el.getAttribute('data-rel')||'');});document.addEventListener('keydown',function(e){var el=e.target;if(el&&el.classList&&el.classList.contains('pl-fav')&&(e.key==='Enter'||e.key===' ')){e.preventDefault();e.stopImmediatePropagation();toggleFav(el.getAttribute('data-rel')||'');}});syncFavUI();")
                .append("var plFilter=document.getElementById('plFilter'),plType=document.getElementById('plType'),plClear=document.getElementById('plClear'),plMatch=document.getElementById('plMatch'),plEmpty=document.getElementById('plEmpty'),plFavOnly=document.getElementById('plFavOnly');var plItems=document.querySelectorAll('#playlistCard .pl-item');function applyPlFilter(){var q=plFilter?(plFilter.value||'').trim().toLowerCase():'';var ty=plType?plType.value:'all';var favOnly=!!(plFavOnly&&plFavOnly.checked);var favs=readFavs();var shown=0;for(var i=0;i<plItems.length;i++){var it=plItems[i];var ne=it.querySelector('.pl-name');var nm=((ne?ne.textContent:it.textContent)||'').toLowerCase();var dt=it.getAttribute('data-type')||'';var rl=it.getAttribute('data-rel')||'';var hit=(!q||nm.indexOf(q)>=0)&&(ty==='all'||dt===ty)&&(!favOnly||favs.indexOf(rl)>=0);it.style.display=hit?'':'none';if(hit)shown++;}var active=!!q||ty!=='all'||favOnly;if(plMatch)plMatch.textContent=active?('显示 '+shown+' / '+plItems.length+' 项'):('共 '+plItems.length+' 项');if(plEmpty){plEmpty.textContent=(favOnly&&shown===0)?'还没有收藏的播放项':'没有匹配的播放项';plEmpty.className=(shown===0&&plItems.length>0)?'pl-empty show':'pl-empty';}}if(plFilter)plFilter.addEventListener('input',applyPlFilter);if(plType)plType.addEventListener('change',applyPlFilter);if(plFavOnly)plFavOnly.addEventListener('change',applyPlFilter);if(plClear)plClear.addEventListener('click',function(){if(plFilter)plFilter.value='';if(plType)plType.value='all';if(plFavOnly)plFavOnly.checked=false;applyPlFilter();if(plFilter)plFilter.focus();});if(plFilter||plType||plFavOnly)applyPlFilter();")
                .append("var plSort=document.getElementById('plSort'),KPS='agentos.play.plsort',plList=document.getElementById('plList'),plDir=rel.indexOf('/')>=0?rel.substring(0,rel.lastIndexOf('/')):'',KPO='agentos.play.plorder:'+encodeURIComponent(plDir);function plOrder(){return plList?plList.querySelectorAll('.pl-item'):[];}function curPlIndex(){var arr=plOrder();for(var i=0;i<arr.length;i++){if(arr[i].getAttribute('data-media')==='current')return i;}return -1;}function navHref(dir){var arr=plOrder(),i=curPlIndex(),j=i+dir;if(i<0||j<0||j>=arr.length)return '';return arr[j].getAttribute('data-url')||'';}function updateNav(){var cp=document.getElementById('plCurPos');if(cp){var parr=plOrder(),pi=curPlIndex();cp.textContent='共 '+parr.length+' 个音视频 · 当前第 '+(pi>=0?(pi+1):1)+' / '+(parr.length>=1?parr.length:1)+' 个';}var box=document.getElementById('navBox');if(!box)return;box.innerHTML='';var a=navHref(-1);if(a){var l=document.createElement('a');l.className='btn ghost';l.id='prevLink';l.href=a;l.textContent='← 上一个';box.appendChild(l);}else{var s=document.createElement('span');s.className='btn ghost disabled';s.id='prevDisabled';s.textContent='← 上一个';box.appendChild(s);}var b=navHref(1);if(b){var l2=document.createElement('a');l2.className='btn';l2.id='nextLink';l2.href=b;l2.textContent='下一个 →';box.appendChild(l2);}else{var s2=document.createElement('span');s2.className='btn disabled';s2.id='nextDisabled';s2.textContent='下一个 →';box.appendChild(s2);}}function applyPlSort(){if(!plList||!plSort)return;var key=plSort.value||'name-asc';var arr=Array.prototype.slice.call(plList.querySelectorAll('.pl-item'));var order=[];try{order=JSON.parse(get(KPO)||'[]');}catch(e){}if(!Array.isArray(order))order=[];if(key==='manual'){arr.sort(function(a,b){var ai=order.indexOf(a.getAttribute('data-rel')||''),bi=order.indexOf(b.getAttribute('data-rel')||'');if(ai<0)ai=99999;if(bi<0)bi=99999;return ai-bi;});}else{arr.sort(function(a,b){var an=a.getAttribute('data-name')||'',bn=b.getAttribute('data-name')||'';var as=parseInt(a.getAttribute('data-size')||'0',10)||0,bs=parseInt(b.getAttribute('data-size')||'0',10)||0;var at=parseInt(a.getAttribute('data-mtime')||'0',10)||0,bt=parseInt(b.getAttribute('data-mtime')||'0',10)||0;if(key==='name-desc')return bn.localeCompare(an,'zh-CN');if(key==='size-desc')return (bs-as)||an.localeCompare(bn,'zh-CN');if(key==='size-asc')return (as-bs)||an.localeCompare(bn,'zh-CN');if(key==='time-desc')return (bt-at)||an.localeCompare(bn,'zh-CN');if(key==='time-asc')return (at-bt)||an.localeCompare(bn,'zh-CN');return an.localeCompare(bn,'zh-CN');});}for(var i=0;i<arr.length;i++)plList.appendChild(arr[i]);plList.className='pl-list'+(key==='manual'?' manual':'');}if(plSort){var ps=get(KPS);if(ps){for(var pi=0;pi<plSort.options.length;pi++){if(plSort.options[pi].value===ps){plSort.value=ps;break;}}}applyPlSort();updateNav();plSort.addEventListener('change',function(){if(plSort.value==='manual'&&!get(KPO))saveManualOrder();applyPlSort();updateNav();applyPlFilter();set(KPS,plSort.value);if(plSort.value==='manual')saveManualOrder();});}")
                .append("function saveManualOrder(){var arr=plOrder(),ids=[];for(var i=0;i<arr.length;i++)ids.push(arr[i].getAttribute('data-rel')||'');set(KPO,JSON.stringify(ids));}function movePl(el,dir){if(!plList||!el)return;var arr=Array.prototype.slice.call(plOrder());var i=arr.indexOf(el),j=i+dir;if(i<0||j<0||j>=arr.length)return;if(dir<0)plList.insertBefore(el,arr[j]);else plList.insertBefore(arr[j],el);saveManualOrder();updateNav();applyPlFilter();}document.addEventListener('click',function(e){var el=e.target&&e.target.closest?e.target.closest('.pl-mv'):null;if(!el)return;e.preventDefault();e.stopPropagation();movePl(el.closest('.pl-item'),el.getAttribute('data-dir')==='-1'?-1:1);});document.addEventListener('keydown',function(e){var el=e.target;if(el&&el.classList&&el.classList.contains('pl-mv')&&(e.key==='Enter'||e.key===' ')){e.preventDefault();e.stopImmediatePropagation();movePl(el.closest('.pl-item'),el.getAttribute('data-dir')==='-1'?-1:1);}});")
                .append("var KH='agentos.play.history',historyRel=rel,historyName=(rel.split('/').pop()||rel),historyType=(document.getElementById('fitSel')?'video':'audio');var historyList=document.getElementById('historyList'),historyEmpty=document.getElementById('historyEmpty'),historyClear=document.getElementById('historyClear'),historyCount=document.getElementById('historyCount'),historySuppress=false;function readHist(){try{var a=JSON.parse(get(KH)||'[]');if(!Array.isArray(a))return [];return a.filter(function(x){return x&&x.rel;}).slice(0,20);}catch(e){return [];}}function writeHist(a){try{set(KH,JSON.stringify((a||[]).slice(0,20)));}catch(e){}}function hfmt(t){t=Math.max(0,Math.floor(t||0));var m=Math.floor(t/60),s=t%60;return m+':'+(s<10?'0':'')+s;}function htime(at){try{var d=new Date(at),z=function(n){return n<10?'0'+n:''+n;};return (d.getMonth()+1)+'-'+z(d.getDate())+' '+z(d.getHours())+':'+z(d.getMinutes());}catch(e){return '';}}function renderHistory(){if(!historyList)return;var arr=readHist();historyList.innerHTML='';if(historyCount)historyCount.textContent=arr.length?('共 '+arr.length+' 条 · 最多保留 20 条'):'最多保留 20 条';if(historyEmpty)historyEmpty.className=arr.length?'pl-empty':'pl-empty show';for(var i=0;i<arr.length;i++){var h=arr[i],a=document.createElement('a');a.className='hist-item'+(h.rel===rel?' current':'');a.href='/files/preview?path='+encodeURIComponent(h.rel);var ic=document.createElement('span');ic.className='pl-ico';ic.textContent=h.type==='video'?'🎬':'🎵';a.appendChild(ic);var nm=document.createElement('span');nm.className='hist-name';nm.textContent=h.name||h.rel;a.appendChild(nm);var sub=document.createElement('span');sub.className='hist-sub';sub.textContent=(h.pos>0.5?('继续 '+hfmt(h.pos)+(h.dur>0?' / '+hfmt(h.dur):'')):'从头播放')+' · '+(h.at?htime(h.at):'');a.appendChild(sub);var del=document.createElement('button');del.type='button';del.className='hist-del';del.setAttribute('data-rel',h.rel);del.title='删除这条记录';del.setAttribute('aria-label','删除这条记录');del.textContent='×';a.appendChild(del);historyList.appendChild(a);}}function touchHistory(pos,dur,noRender){if(historySuppress&&rel===historyRel)return;var arr=readHist(),old=null;for(var i=0;i<arr.length;i++){if(arr[i].rel===rel){old=arr[i];arr.splice(i,1);break;}}var pv=pos;if(pv===undefined)pv=parseFloat(get(KP)||'0')||0;var dv=dur;if(dv===undefined)dv=isFinite(p.duration)?p.duration:((old&&old.dur)||0);arr.unshift({rel:rel,name:historyName,type:historyType,at:Date.now(),pos:Math.max(0,pv||0),dur:dv||0});writeHist(arr);if(!noRender)renderHistory();}function removeHistory(target){if(!target)return;var arr=readHist(),out=[];for(var i=0;i<arr.length;i++){if(arr[i].rel!==target)out.push(arr[i]);}writeHist(out);if(target===historyRel)historySuppress=true;renderHistory();}if(historyClear)historyClear.addEventListener('click',function(){try{localStorage.removeItem(KH);}catch(e){}renderHistory();});document.addEventListener('click',function(e){var el=e.target&&e.target.closest?e.target.closest('.hist-del'):null;if(!el)return;e.preventDefault();e.stopPropagation();removeHistory(el.getAttribute('data-rel')||'');});document.addEventListener('keydown',function(e){var el=e.target;if(el&&el.classList&&el.classList.contains('hist-del')&&(e.key==='Enter'||e.key===' ')){e.preventDefault();e.stopImmediatePropagation();removeHistory(el.getAttribute('data-rel')||'');}});touchHistory();renderHistory();")
                .append("if(!sleepExpired){try{if(new URLSearchParams(location.search).get('autoplay')==='1'){var r=p.play();if(r&&r.catch)r.catch(function(){});}}catch(e){}}})();</script>")
                .append("</body></html>");
        return sb.toString();
    }

    private static String keysPanelHtml(boolean video, boolean hasSubs) {
        StringBuilder k = new StringBuilder();
        k.append("<div class=\"keys-mask\" id=\"keysPanel\" role=\"dialog\" aria-modal=\"true\" aria-labelledby=\"keysTitle\"><div class=\"keys-box\"><div class=\"keys-head\"><b id=\"keysTitle\">播放器快捷键</b><button type=\"button\" class=\"obtn\" id=\"keysClose\">关闭</button></div><div class=\"keys-grid\">");
        k.append("<span class=\"kbd\">空格</span><span>播放 / 暂停</span>");
        k.append("<span class=\"kbd\">← / →</span><span>快退 / 快进 5 秒</span>");
        k.append("<span class=\"kbd\">↑ / ↓</span><span>音量增加 / 减少 5%</span>");
        k.append("<span class=\"kbd\">M</span><span>静音 / 取消静音</span>");
        k.append("<span class=\"kbd\">[ / ]</span><span>上一个 / 下一个（首尾无对应项时不响应）</span>");
        k.append("<span class=\"kbd\">L</span><span>切换播放模式（顺序播放 / 列表循环 / 单曲循环 / 随机播放）</span>");
        k.append("<span class=\"kbd\">Shift + A / B</span><span>设置 A-B 循环起点 / 终点</span>");
        k.append("<span class=\"kbd\">Shift + X</span><span>清除 A-B 循环区间</span>");
        k.append("<span class=\"kbd\">PgUp / PgDn</span><span>快进 / 快退 30 秒</span>");
        if (video) {
            k.append("<span class=\"kbd\">F</span><span>进入 / 退出网页全屏</span>");
            k.append("<span class=\"kbd\">P</span><span>画中画（浏览器支持时）</span>");
            k.append("<span class=\"kbd\">A</span><span>切换画面适配（完整显示 / 裁剪铺满 / 拉伸铺满）</span>");
            k.append("<span class=\"kbd\">C</span><span>截取当前帧保存为 PNG</span>");
            k.append("<span class=\"kbd\">, / .</span><span>上一帧 / 下一帧（暂停并微调 1/30 秒）</span>");
            if (hasSubs) {
                k.append("<span class=\"kbd\">V</span><span>显示 / 隐藏字幕</span>");
                k.append("<span class=\"kbd\">Shift + ← / →</span><span>字幕偏移提前 / 延后 0.1 秒</span>");
            }
        }
        k.append("<span class=\"kbd\">?</span><span>打开 / 关闭快捷键面板</span>");
        k.append("<span class=\"kbd\">Esc</span><span>").append(video ? "关闭快捷键面板；面板未打开时退出网页全屏" : "关闭快捷键面板").append("</span>");
        k.append("</div><div class=\"keys-foot\">面板打开时其他快捷键暂停响应；在输入框、下拉框聚焦时快捷键不生效。</div></div></div>");
        return k.toString();
    }

    private static String previewHtml(java.io.File f, String rel) {
        String parentRel = "";
        int slash = rel.lastIndexOf('/');
        if (slash > 0) parentRel = rel.substring(0, slash);
        String fileUrl = "/files/" + encodePath(rel).substring(1);
        String imgUrl = fileUrl + "?inline=1";
        java.util.List<String> slideRels = new java.util.ArrayList<>();
        java.io.File parentDir = f.getParentFile();
        if (parentDir != null) {
            java.io.File[] siblings = parentDir.listFiles();
            if (siblings != null) {
                java.util.Arrays.sort(siblings, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getName(), b.getName()));
                String pfx = parentRel.isEmpty() ? "" : parentRel + "/";
                for (java.io.File s : siblings) {
                    if (s.isFile() && imageMime(s.getName()) != null) {
                        slideRels.add(pfx + s.getName());
                        if (slideRels.size() >= 60) break;
                    }
                }
            }
        }
        if (!slideRels.contains(rel)) slideRels.add(0, rel);
        StringBuilder sb = new StringBuilder(2048);
        sb.append("<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>预览 ").append(esc(f.getName())).append(" · Debian 环境</title><style>")
                .append("body{margin:0;background:#f3f5f9;color:#1b2330;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif}")
                .append(".wrap{max-width:960px;margin:0 auto;padding:24px 16px 40px}a{color:#2456d6;text-decoration:none}")
                .append(".card{background:#fff;border:1px solid #e3e8f2;border-radius:14px;padding:16px;margin-top:14px}")
                .append(".muted{color:#657086;font-size:12.5px;line-height:1.6}h1{font-size:20px;margin:0 0 4px;word-break:break-all}")
                .append(".pv{display:block;max-width:100%;height:auto;margin:0 auto;border-radius:10px;background:#f7f9fc;border:1px solid #e3e8f2}")
                .append(".bar{display:flex;gap:10px;flex-wrap:wrap;align-items:center;margin-top:12px}")
                .append(".btn{display:inline-block;background:#2456d6;color:#fff;border-radius:9px;padding:8px 14px;font-size:13.5px}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>图片预览</h1><div class=\"muted\">手机内路径 /root/share/").append(esc(rel))
                .append(" · <a href=\"").append(attr(dirUrl(parentRel))).append("\">← 返回所在目录</a>")
                .append(" · <a href=\"/\">内网服务台</a></div>")
                .append("<div class=\"card\"><div class=\"muted\" style=\"margin-bottom:10px\">")
                .append(esc(f.getName())).append(" · ").append(humanSize(f.length())).append("</div>")
                .append("<img class=\"pv\" src=\"").append(attr(imgUrl)).append("\" alt=\"").append(attr(f.getName())).append("\">")
                .append("<div class=\"bar\"><a class=\"btn\" href=\"").append(attr(fileUrl)).append("\">下载原图</a>")
                .append("<span class=\"muted\">浏览器直接显示原图，不经过第三方服务</span></div></div>")
                .append(castUiHtml(rel, true, slideRels, false, false,
                        new ArrayList<LanCastBridge.SubtitleOption>()))
                .append(recentCastWidgetHtml())
                .append("</div></body></html>");
        return sb.toString();
    }

    /** 3.5.120：共享文件夹音视频/图片预览页「投屏到电视」完整遥控面板 + 播放列表投屏自动连播（复用同目录列表/自动连播勾选/播放模式）；3.5.122：图片多选轮播投屏。 */
    private static String castUiHtml(String rel, boolean image, java.util.List<String> slideRels, boolean audio,
                                     boolean video, java.util.List<LanCastBridge.SubtitleOption> castSubs) {
        StringBuilder sb = new StringBuilder(16384);
        sb.append("<style>.castcard{background:#fff;border:1px solid #e3e8f2;border-radius:18px;padding:18px;margin-top:14px;box-shadow:0 8px 24px rgba(20,35,70,.08)}")
                .append(".castcard .pl-head{display:flex;flex-wrap:wrap;align-items:baseline;gap:4px 8px}.castcard .pl-head .muted{color:#657086;font-size:12.5px}")
                .append(".castcard .castrow{display:flex;gap:9px;flex-wrap:wrap;align-items:center;margin-top:10px}")
                .append(".castcard button{background:#2456d6;color:#fff;border:0;border-radius:12px;min-height:38px;padding:9px 16px;font-size:13.5px;font-weight:600;cursor:pointer}")
                .append(".castcard button.gray{background:#5b6478}.castcard button[disabled]{opacity:.55;cursor:default}")
                .append(".castcard select{border:1px solid #c9d2e3;border-radius:12px;min-height:38px;padding:8px 11px;font-size:13.5px;max-width:100%;background:#fff;color:#1b2330}")
                .append(".castcard input.castinput{border:1px solid #c9d2e3;border-radius:12px;min-height:38px;padding:8px 11px;font-size:13.5px;flex:1 1 180px;min-width:150px;background:#fff;color:#1b2330}")
                .append(".castcard .castmsg{margin-top:8px;font-size:13px;color:#2456d6;line-height:1.6;min-height:18px}")
                .append(".castcard .castmsg.err{color:#c62828}.castcard .caststate{margin-top:10px;font-size:13.5px;color:#0f172a;background:#eef4ff;border-radius:12px;padding:10px 13px;line-height:1.6;display:none}")
                .append(".castcard .castctl{margin-top:11px;border-top:1px solid #e3e8f2;padding-top:9px}")
                .append(".castcard .castseek{flex:1 1 170px;min-width:130px;accent-color:#2456d6}.castcard .casttime,.castcard .castvol,.castcard .castlbl{font-size:12.5px;color:#475569;font-variant-numeric:tabular-nums}")
                .append(".castcard .cimgtip{margin-top:6px;font-size:12.5px;color:#8a5a00;background:#fff8e6;border-radius:8px;padding:7px 10px;display:none}")
                .append(".castcard .castqlist{list-style:none;margin:9px 0 0;padding:0;max-height:280px;overflow:auto;border:1px solid #e3e8f2;border-radius:14px}")
                .append(".castcard .castqitem{display:flex;flex-wrap:wrap;gap:5px 7px;align-items:center;padding:7px 9px;border-bottom:1px solid #eef2f8;font-size:12.5px;color:#1f2937}")
                .append(".castcard .castqitem:last-child{border-bottom:0}.castcard .castqitem.current{background:#eaf1ff;font-weight:600}.castcard .castqitem.next{box-shadow:inset 3px 0 0 #2456d6}")
                .append(".castcard .castqno{min-width:20px;color:#64748b;font-variant-numeric:tabular-nums}.castcard .castqtitle{flex:1 1 120px;min-width:90px;word-break:break-all}.castcard .castqmeta{font-size:11.5px;color:#475569;white-space:nowrap}")
                .append(".castcard .castqbadge{font-size:11px;background:#2456d6;color:#fff;border-radius:999px;padding:1px 7px}.castcard .castqbadge.nextb{background:#0f766e}.castcard .castqbadge.pre{background:#7c3aed}")
                .append(".castcard .castqbtns{display:flex;gap:4px;flex-wrap:wrap}.castcard .castqbtns button{padding:4px 8px;font-size:11.5px;border-radius:7px}")
                .append("@media (prefers-color-scheme:dark){.castcard{background:#131a24;border-color:#263140;box-shadow:0 8px 24px rgba(0,0,0,.35)}.castcard select{background:#0f151e;color:#e5e7eb;border-color:#374151}.castcard input.castinput{background:#0f151e;color:#e5e7eb;border-color:#374151}.castcard .caststate{background:#172554;color:#e5e7eb}.castcard .castmsg{color:#93c5fd}.castcard .castmsg.err{color:#fca5a5}.castcard .casttime,.castcard .castvol,.castcard .castlbl{color:#9ca3af}.castcard .castctl{border-color:#2c374b}.castcard .castqlist{border-color:#2c374b}.castcard .castqitem{color:#e5e7eb;border-color:#2c374b}.castcard .castqitem.current{background:#1e3a8a}.castcard .castqno,.castcard .castqmeta{color:#9ca3af}}</style>");
        sb.append("<div class=\"card castcard\" id=\"castCard\" data-rel=\"").append(attr(rel))
                .append("\" data-image=\"").append(image ? "1" : "0").append("\" data-audio=\"").append(audio ? "1" : "0").append("\">")
                .append("<div class=\"pl-head\"><b>📺 投屏到电视</b><span class=\"muted\">DLNA 局域网直连 · 不经过第三方服务</span></div>")
                .append("<div class=\"castrow\" id=\"castPickRow\"><button type=\"button\" id=\"castOpen\">投屏到电视</button>")
                .append("<select id=\"castDev\" style=\"display:none\" aria-label=\"选择投屏设备\"></select>")
                .append("<button type=\"button\" id=\"castStart\" style=\"display:none\">开始投屏</button></div>")
                .append("<div class=\"cimgtip\" id=\"castVivoTip\">检测到 vivo 手机接收端：若接收端在后台，投屏画面可能不自动显示（视频只出声/图片停在缓冲）。请先在接收端首页允许「后台弹出界面 / 显示在其他应用上层」或「全屏通知」，或投屏前先打开 AgentOS 投屏。</div>")
                .append("<div class=\"castrow\" id=\"castManualRow\"><button type=\"button\" class=\"gray\" id=\"castAddManual\">＋ 手动添加设备</button><button type=\"button\" class=\"gray\" id=\"castRenameBtn\">设置别名</button><button type=\"button\" class=\"gray\" id=\"castFavBtn\">★ 收藏/取消收藏</button><button type=\"button\" class=\"gray\" id=\"castEditManualBtn\">编辑手动设备</button><button type=\"button\" class=\"gray\" id=\"castDelManual\">删除手动设备</button><button type=\"button\" class=\"gray\" id=\"castProbeBtn\">检测连通性</button><span class=\"castlbl\">找不到电视？可按 IP / IP:端口直连</span></div>")
                .append("<div class=\"castrow\" id=\"castManualForm\" style=\"display:none\"><input type=\"text\" id=\"castManualAddr\" class=\"castinput\" placeholder=\"例如 192.168.1.20 或 192.168.1.20:49155\" aria-label=\"投屏设备 IP 或 IP:端口\"><button type=\"button\" id=\"castManualGo\">探测并添加</button><button type=\"button\" class=\"gray\" id=\"castManualCancel\">取消</button></div>")
                .append("<div class=\"castrow\" id=\"castRenameRow\" style=\"display:none\"><span class=\"castlbl\">选择设备设置别名：</span><select id=\"castRenameSel\" aria-label=\"选择要设置别名的设备\"></select><input type=\"text\" id=\"castRenameInput\" class=\"castinput\" maxlength=\"32\" placeholder=\"输入别名（如 客厅电视），留空恢复原名\" aria-label=\"设备别名\"><button type=\"button\" id=\"castRenameGo\">保存别名</button><button type=\"button\" class=\"gray\" id=\"castRenameCancel\">取消</button></div>")
                .append("<div class=\"castrow\" id=\"castFavRow\" style=\"display:none\"><span class=\"castlbl\">选择设备收藏/取消：</span><select id=\"castFavSel\" aria-label=\"选择要收藏或取消收藏的设备\"></select><button type=\"button\" id=\"castFavOn\">★ 收藏</button><button type=\"button\" class=\"gray\" id=\"castFavOff\">取消收藏</button><button type=\"button\" class=\"gray\" id=\"castFavCancel\">取消</button></div>")
                .append("<div class=\"castrow\" id=\"castEditRow\" style=\"display:none\"><span class=\"castlbl\">编辑手动设备地址：</span><select id=\"castEditSel\" aria-label=\"选择要编辑的手动设备\"></select><input type=\"text\" id=\"castEditAddr\" class=\"castinput\" placeholder=\"例如 192.168.1.20:49155\" aria-label=\"新的设备 IP 或 IP:端口\"><button type=\"button\" id=\"castEditGo\">保存地址</button><button type=\"button\" class=\"gray\" id=\"castEditCancel\">取消</button></div>")
                .append("<div class=\"castrow\" id=\"castDelRow\" style=\"display:none\"><span class=\"castlbl\">选择要删除的手动设备：</span><select id=\"castDelSel\" aria-label=\"要删除的手动设备\"></select><button type=\"button\" id=\"castDelGo\">确认删除</button><button type=\"button\" class=\"gray\" id=\"castDelCancel\">取消</button></div>");
        if (image && slideRels != null && !slideRels.isEmpty()) {
            sb.append("<div class=\"castrow\" id=\"castSlideRow\"><span class=\"castlbl\">图片轮播</span><select id=\"castSlideSel\" multiple size=\"4\" aria-label=\"选择轮播图片\" style=\"min-width:190px\">");
            for (String sr : slideRels) {
                int sl = sr.lastIndexOf('/');
                String sn = sl >= 0 ? sr.substring(sl + 1) : sr;
                sb.append("<option value=\"").append(attr(sr)).append("\"").append(sr.equals(rel) ? " selected" : "").append(">").append(esc(sn)).append("</option>");
            }
            sb.append("</select><select id=\"castSlideSec\" aria-label=\"轮播间隔\"><option value=\"3\">3 秒/张</option><option value=\"5\" selected>5 秒/张</option><option value=\"8\">8 秒/张</option><option value=\"10\">10 秒/张</option><option value=\"15\">15 秒/张</option></select><select id=\"castSlideOrder\" aria-label=\"轮播顺序\"><option value=\"seq\" selected>顺序轮播</option><option value=\"rev\">倒序轮播</option><option value=\"rand\">随机轮播</option></select><span class=\"castlbl\">可多选同目录图片，或在文件夹页跨目录加入「轮播清单」；间隔/顺序/暂停状态会记住</span></div>");
        }
        if (audio) {
            sb.append("<div class=\"castrow\" id=\"castQueueRow\"><span class=\"castlbl\">音频队列</span><span id=\"castQueueInfo\" class=\"castlbl\"></span><button type=\"button\" id=\"castQueuePlay\">投屏音频队列</button><button type=\"button\" class=\"gray\" id=\"castQueueClear\">清空队列</button></div>");
        }
        if (video) {
            String autoLabel = castSubs.isEmpty() ? "自动匹配同名（未找到）"
                    : "自动匹配同名（" + castSubs.get(0).name + "）";
            sb.append("<div class=\"castrow\" id=\"castSubRow\"><span class=\"castlbl\">外挂字幕</span>")
                    .append("<select id=\"castSubSel\" aria-label=\"选择外挂字幕\">")
                    .append("<option value=\"auto\" selected>").append(esc(autoLabel)).append("</option>")
                    .append("<option value=\"none\">无字幕</option>");
            for (LanCastBridge.SubtitleOption so : castSubs) {
                sb.append("<option value=\"").append(attr(so.rel)).append("\">")
                        .append(esc(so.name)).append("</option>");
            }
            sb.append("</select><span id=\"castSubState\" class=\"castlbl\"></span></div>");
        }
        sb.append("<div id=\"castMsg\" class=\"castmsg\"></div>")
                .append("<div id=\"castState\" class=\"caststate\"></div>")
                .append("<div id=\"castInterrupted\" class=\"caststate\" style=\"display:none;border:1px solid #f59e0b;background:#fff8e6\">")
                .append("<div id=\"castIntText\"></div>")
                .append("<div class=\"castrow\" id=\"castIntRow\" style=\"display:none\"><span class=\"castlbl\">切换到：</span><select id=\"castIntSel\" aria-label=\"选择续播接收端\"></select><button type=\"button\" id=\"castIntGo\">切换设备续播</button><button type=\"button\" class=\"gray\" id=\"castIntRefresh\">刷新候选</button></div>")
                .append("<div class=\"castrow\"><button type=\"button\" class=\"gray\" id=\"castIntAbandon\">放弃续播</button><span class=\"castlbl\">放弃后清除中断上下文，原历史记录保留</span></div>")
                .append("<div id=\"castIntHint\" class=\"castlbl\" style=\"margin-top:6px\"></div></div>")
                .append("<div id=\"castCtl\" class=\"castctl\" style=\"display:none\">")
                .append("<div class=\"castrow\" id=\"castProgRow\" style=\"display:none\"><input type=\"range\" id=\"castSeek\" class=\"castseek\" min=\"0\" max=\"0\" step=\"500\" value=\"0\" aria-label=\"投屏进度\"><span id=\"castTime\" class=\"casttime\">00:00 / 00:00</span></div>")
                .append("<div class=\"castrow\" id=\"castSkipRow\" style=\"display:none\"><button type=\"button\" class=\"gray\" id=\"castBack30\" aria-label=\"快退30秒\">−30秒</button><button type=\"button\" class=\"gray\" id=\"castBack10\" aria-label=\"快退10秒\">−10秒</button><button type=\"button\" class=\"gray\" id=\"castFwd10\" aria-label=\"快进10秒\">+10秒</button><button type=\"button\" class=\"gray\" id=\"castFwd30\" aria-label=\"快进30秒\">+30秒</button><span id=\"castSeekInfo\" class=\"castvol\"></span></div>")
                .append("<div class=\"castrow\" id=\"castQHead\" style=\"display:none\"><span class=\"castlbl\">播放队列</span><select id=\"castQMode\" aria-label=\"播放模式\"><option value=\"seq\">顺序播放</option><option value=\"list\">列表循环</option><option value=\"one\">单曲循环</option><option value=\"shuffle\">随机播放</option></select><button type=\"button\" class=\"gray\" id=\"castQRefresh\">刷新队列</button><span id=\"castQInfo\" class=\"castlbl\"></span></div>")
                .append("<ul id=\"castQList\" class=\"castqlist\" style=\"display:none\" aria-label=\"播放队列\"></ul>")
                .append("<div class=\"castrow\" id=\"castBtns\"><button type=\"button\" id=\"castPause\" style=\"display:none\">暂停</button>")
                .append("<button type=\"button\" class=\"gray\" id=\"castStop\">停止投屏</button></div>")
                .append("<div class=\"castrow\" id=\"castVolRow\" style=\"display:none\"><span class=\"castlbl\">电视音量</span><button type=\"button\" class=\"gray\" id=\"castVolDown\" aria-label=\"降低电视音量\">−</button><input type=\"range\" id=\"castVolRange\" class=\"castseek\" style=\"max-width:220px\" min=\"0\" max=\"100\" step=\"1\" value=\"0\" aria-label=\"接收端音量\"><button type=\"button\" class=\"gray\" id=\"castVolUp\" aria-label=\"提高电视音量\">＋</button><button type=\"button\" id=\"castMute\">静音</button><span id=\"castVol\" class=\"castvol\"></span></div>")
                .append("<div class=\"castrow\" id=\"castSleepRow\"><span class=\"castlbl\">定时停止</span><select id=\"castSleepSel\" aria-label=\"睡眠定时时长\"><option value=\"0\">关闭定时</option><option value=\"end_of_item\">本集播完停止</option><option value=\"15\">15 分钟</option><option value=\"30\">30 分钟</option><option value=\"60\">60 分钟</option><option value=\"90\">90 分钟</option><option value=\"-1\">自定义…</option></select><input type=\"number\" id=\"castSleepCustom\" min=\"1\" max=\"180\" step=\"1\" inputmode=\"numeric\" placeholder=\"1-180 分钟\" style=\"display:none;max-width:105px\" aria-label=\"自定义定时分钟\"><button type=\"button\" class=\"gray\" id=\"castSleepSet\" style=\"display:none\">设定</button><button type=\"button\" class=\"gray\" id=\"castSleepCancel\" style=\"display:none\">取消定时</button><span id=\"castSleepInfo\" class=\"castlbl\" style=\"color:#9a4a06;font-weight:600\"></span></div>")
                .append("<div id=\"castPrefsBox\" style=\"display:none;flex-direction:column;align-items:stretch;gap:6px\"><div class=\"castrow\" style=\"margin:0;flex-wrap:wrap;gap:6px 8px\"><span class=\"castlbl\" style=\"font-weight:600\">接收端画面与字幕</span><select id=\"castPrefsAspect\" aria-label=\"接收端画面比例\"><option value=\"FIT\">画面比例：适应</option><option value=\"FILL\">画面比例：铺满</option><option value=\"ZOOM\">画面比例：裁剪</option><option value=\"FIXED_16_9\">画面比例：16:9</option><option value=\"FIXED_4_3\">画面比例：4:3</option></select><select id=\"castPrefsSize\" aria-label=\"接收端字幕大小\"><option value=\"SMALL\">字幕大小：小</option><option value=\"STANDARD\">字幕大小：标准</option><option value=\"LARGE\">字幕大小：大</option><option value=\"EXTRA_LARGE\">字幕大小：特大</option></select><select id=\"castPrefsBg\" aria-label=\"接收端字幕背景\"><option value=\"on\">字幕背景：开</option><option value=\"off\">字幕背景：关</option></select><select id=\"castPrefsSpeed\" aria-label=\"接收端播放速度\"><option value=\"0.5x\">播放速度：0.5x</option><option value=\"0.75x\">播放速度：0.75x</option><option value=\"1.0x\">播放速度：1.0x</option><option value=\"1.25x\">播放速度：1.25x</option><option value=\"1.5x\">播放速度：1.5x</option><option value=\"2.0x\">播放速度：2.0x</option></select></div><div id=\"castPrefsInfo\" class=\"castlbl\"></div></div>")
                .append("<div class=\"castrow\" id=\"castSlideCtl\" style=\"display:none\"><button type=\"button\" id=\"castSlidePrev\">上一张</button><button type=\"button\" id=\"castSlidePause\">暂停轮播</button><button type=\"button\" id=\"castSlideNext\">下一张</button><span id=\"castSlideInfo\" class=\"castlbl\"></span></div>")
                .append("<div class=\"castrow\" id=\"castSwitchRow\"><span class=\"castlbl\">切换设备续播：</span><select id=\"castSwitchDev\" aria-label=\"切换投屏设备\"></select><button type=\"button\" id=\"castSwitchGo\">切换续播</button></div>")
                .append("</div>")
                .append("<div class=\"cimgtip\" id=\"castImgTip\">图片投屏需电视端安装 <b>AgentOS 投屏 1.0.6+</b>，或支持图片（JPEG/PNG/WebP/GIF/BMP）的 DLNA 设备；GIF 动画完整显示、字幕与 DASH 兼容需 <b>1.0.6+</b>，旧版 GIF 可能只显示首帧。</div>")
                .append("</div>");
        sb.append("<script>(function(){var card=document.getElementById('castCard');if(!card)return;")
                .append("var rel=card.getAttribute('data-rel')||'',isImage=card.getAttribute('data-image')==='1',isAudio=card.getAttribute('data-audio')==='1';")
                .append("var btnOpen=document.getElementById('castOpen'),devSel=document.getElementById('castDev'),btnStart=document.getElementById('castStart'),msg=document.getElementById('castMsg'),stateBox=document.getElementById('castState'),ctl=document.getElementById('castCtl'),imgTip=document.getElementById('castImgTip'),vivoTip=document.getElementById('castVivoTip'),progRow=document.getElementById('castProgRow'),seek=document.getElementById('castSeek'),timeLabel=document.getElementById('castTime'),btnPause=document.getElementById('castPause'),btnStop=document.getElementById('castStop'),btnVolDown=document.getElementById('castVolDown'),btnMute=document.getElementById('castMute'),btnVolUp=document.getElementById('castVolUp'),volLabel=document.getElementById('castVol'),volRow=document.getElementById('castVolRow'),volRange=document.getElementById('castVolRange'),switchSel=document.getElementById('castSwitchDev'),switchGo=document.getElementById('castSwitchGo'),btnAddManual=document.getElementById('castAddManual'),btnDelManual=document.getElementById('castDelManual'),manualForm=document.getElementById('castManualForm'),manualAddr=document.getElementById('castManualAddr'),manualGo=document.getElementById('castManualGo'),manualCancel=document.getElementById('castManualCancel'),delRow=document.getElementById('castDelRow'),delSel=document.getElementById('castDelSel'),delGo=document.getElementById('castDelGo'),delCancel=document.getElementById('castDelCancel'),renameBtn=document.getElementById('castRenameBtn'),editManualBtn=document.getElementById('castEditManualBtn'),probeBtn=document.getElementById('castProbeBtn'),favBtn=document.getElementById('castFavBtn'),favRow=document.getElementById('castFavRow'),favSel=document.getElementById('castFavSel'),favOn=document.getElementById('castFavOn'),favOff=document.getElementById('castFavOff'),favCancel=document.getElementById('castFavCancel'),renameRow=document.getElementById('castRenameRow'),renameSel=document.getElementById('castRenameSel'),renameInput=document.getElementById('castRenameInput'),renameGo=document.getElementById('castRenameGo'),renameCancel=document.getElementById('castRenameCancel'),editRow=document.getElementById('castEditRow'),editSel=document.getElementById('castEditSel'),editAddr=document.getElementById('castEditAddr'),editGo=document.getElementById('castEditGo'),editCancel=document.getElementById('castEditCancel');")
                .append("var intBox=document.getElementById('castInterrupted'),intText=document.getElementById('castIntText'),intRow=document.getElementById('castIntRow'),intSel=document.getElementById('castIntSel'),intGo=document.getElementById('castIntGo'),intRefresh=document.getElementById('castIntRefresh'),intHint=document.getElementById('castIntHint'),intAbandon=document.getElementById('castIntAbandon'),intKey='',intCand=[],intBusy=false;")
                .append("var sleepSel=document.getElementById('castSleepSel'),sleepCustom=document.getElementById('castSleepCustom'),sleepSet=document.getElementById('castSleepSet'),sleepCancel=document.getElementById('castSleepCancel'),sleepInfo=document.getElementById('castSleepInfo'),sleepBusy=false,sleepCustomOpen=false;")
                .append("var prefsBox=document.getElementById('castPrefsBox'),prefsAspect=document.getElementById('castPrefsAspect'),prefsSize=document.getElementById('castPrefsSize'),prefsBg=document.getElementById('castPrefsBg'),prefsSpeed=document.getElementById('castPrefsSpeed'),prefsInfo=document.getElementById('castPrefsInfo'),prefsKey='',prefsSupported=null,prefsConfirmed=null,prefsPendingField='',prefsPendingValue='',prefsSendingField='',prefsTimer=null,prefsBusy=false,prefsSeq=0,prefsFetching=false,prefsFetchAt=0,prefsLastServer=null;")
                .append("function prefsIsVideo(s){if(!s||!s.active||s.image)return false;var k=String(s.currentKind||'').toLowerCase(),m=String(s.mime||'').toLowerCase();if(k==='image'||k==='audio'||m.indexOf('audio/')===0)return false;return k==='video'||m.indexOf('video/')===0;}")
                .append("function prefsKeyOf(s){return String(s.udn||'')+'|'+String(s.deviceIp||'')+'|'+String(s.title||'')+'|'+String(s.playlistIndex==null?'':s.playlistIndex);}")
                .append("function prefsSetDisabled(d){if(prefsAspect)prefsAspect.disabled=d;if(prefsSize)prefsSize.disabled=d;if(prefsBg)prefsBg.disabled=d;if(prefsSpeed)prefsSpeed.disabled=d;}function prefsSetSpeedDisabled(d){if(prefsSpeed)prefsSpeed.disabled=d;}")
                .append("function prefsApplySelects(){if(!prefsConfirmed)return;if(prefsAspect&&prefsPendingField!=='videoAspect'&&prefsSendingField!=='videoAspect')prefsAspect.value=prefsConfirmed.videoAspect;if(prefsSize&&prefsPendingField!=='subtitleSize'&&prefsSendingField!=='subtitleSize')prefsSize.value=prefsConfirmed.subtitleSize;if(prefsBg&&prefsPendingField!=='subtitleBackground'&&prefsSendingField!=='subtitleBackground')prefsBg.value=prefsConfirmed.subtitleBackground?'on':'off';if(prefsSpeed&&prefsPendingField!=='playbackSpeed'&&prefsSendingField!=='playbackSpeed')prefsSpeed.value=prefsConfirmed.playbackSpeed||'1.0x';}")
                .append("function prefsHide(){if(!prefsBox)return;prefsBox.style.display='none';prefsKey='';prefsSupported=null;prefsConfirmed=null;prefsLastServer=null;prefsPendingField='';prefsPendingValue='';prefsSendingField='';prefsBusy=false;prefsSeq++;if(prefsTimer){clearTimeout(prefsTimer);prefsTimer=null;}if(prefsInfo)prefsInfo.textContent='';prefsSetDisabled(true);}")
                .append("function renderPrefs(s){if(!prefsBox)return;if(!prefsIsVideo(s)){if(prefsKey||prefsBox.style.display!=='none')prefsHide();return;}prefsBox.style.display='flex';var key=prefsKeyOf(s);if(key!==prefsKey){prefsKey=key;prefsSupported=null;prefsConfirmed=null;prefsLastServer=null;prefsPendingField='';prefsPendingValue='';prefsSendingField='';prefsBusy=false;if(prefsTimer){clearTimeout(prefsTimer);prefsTimer=null;}prefsSeq++;prefsFetchAt=0;prefsSetDisabled(true);if(prefsInfo)prefsInfo.textContent='正在读取接收端设置…';prefsFetch(s,true);return;}if(prefsBusy||prefsPendingField)return;var now=Date.now();if(prefsSupported===false){if(!prefsFetching&&now-prefsFetchAt>6000)prefsFetch(s,false);return;}if(!prefsFetching&&now-prefsFetchAt>2500)prefsFetch(s,false);}")
                .append("async function prefsFetch(s,force){if(prefsFetching)return;if(!force&&(prefsBusy||prefsPendingField))return;var reqKey=prefsKey;prefsFetching=true;prefsFetchAt=Date.now();try{var j=await api('/api/cast/player-prefs');if(reqKey!==prefsKey)return;if(!j||j.ok===false){if(prefsSupported!==true){prefsSupported=false;prefsSetDisabled(true);if(prefsInfo)prefsInfo.textContent=(j&&j.error)||'读取接收端设置失败';}return;}if(j.supported){prefsSupported=true;prefsLastServer=j;prefsConfirmed={videoAspect:j.videoAspect||'FIT',subtitleSize:j.subtitleSize||'STANDARD',subtitleBackground:!!j.subtitleBackground,playbackSpeed:j.playbackSpeed||'1.0x'};prefsSetDisabled(false);prefsSetSpeedDisabled(!j.speedSupported);prefsApplySelects();if(!prefsBusy&&!prefsPendingField&&prefsInfo)prefsInfo.textContent='接收端 '+(j.version||'1.0.36')+(j.speedSupported?' · 可远程调节画面、字幕与播放速度':' · 画面与字幕可远程调节；接收端 1.0.39+ 支持播放速度，请在电视端调整');}else{prefsSupported=false;prefsLastServer=j;prefsSetDisabled(true);if(prefsInfo)prefsInfo.textContent=j.message||j.error||'接收端 1.0.36+ 支持，请在电视端调整';}}catch(e){if(prefsSupported!==true){prefsSupported=false;prefsSetDisabled(true);if(prefsInfo)prefsInfo.textContent='接收端 1.0.36+ 支持，请在电视端调整';}}finally{prefsFetching=false;}}")
                .append("function onPrefsChange(field,value){if(!prefsSupported)return;prefsPendingField=field;prefsPendingValue=value;prefsSeq++;if(prefsTimer){clearTimeout(prefsTimer);prefsTimer=null;}if(prefsInfo)prefsInfo.textContent='正在应用…';prefsTimer=setTimeout(function(){prefsTimer=null;if(prefsPendingField)prefsDrain();},180);}")
                .append("async function prefsDrain(){if(prefsBusy)return;if(!prefsPendingField)return;prefsBusy=true;var key=prefsKey,field=prefsPendingField,value=prefsPendingValue,seq=prefsSeq;prefsPendingField='';prefsPendingValue='';prefsSendingField=field;if(prefsInfo)prefsInfo.textContent='正在应用…';try{var j=await api('/api/cast/player-prefs',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'field='+encodeURIComponent(field)+'&value='+encodeURIComponent(value)});if(key!==prefsKey)return;prefsSendingField='';if(j&&j.ok&&j.supported){prefsSupported=true;prefsLastServer=j;prefsConfirmed={videoAspect:j.videoAspect||'FIT',subtitleSize:j.subtitleSize||'STANDARD',subtitleBackground:!!j.subtitleBackground,playbackSpeed:j.playbackSpeed||'1.0x'};prefsSetDisabled(false);prefsSetSpeedDisabled(!j.speedSupported);prefsApplySelects();if(!prefsPendingField&&prefsInfo)prefsInfo.textContent=j.message||'已更新接收端设置';if(seq===prefsSeq)show(j.message||'已更新接收端设置');}else{if(j&&(j.needsUpgrade||j.supported===false)){prefsSupported=false;prefsLastServer=j;prefsSetDisabled(true);var hm=(j&&(j.error||j.message))||'接收端 1.0.36+ 支持，请在电视端调整';if(prefsInfo)prefsInfo.textContent=hm;if(seq===prefsSeq)show(hm,true);}else{if(j&&j.speedNeedsUpgrade)prefsSetSpeedDisabled(true);var err=(j&&j.error)||'设置失败，已恢复原值';prefsApplySelects();if(prefsInfo)prefsInfo.textContent=err;if(seq===prefsSeq)show(err,true);}}}catch(e){prefsSendingField='';prefsApplySelects();var em2='无法连接接收端设置服务，已恢复原值';if(prefsInfo)prefsInfo.textContent=em2;if(seq===prefsSeq)show('无法连接内网服务台，设置失败，已恢复原值',true);}finally{prefsBusy=false;prefsSendingField='';if(prefsPendingField){prefsDrain();}}}")
                .append("if(prefsAspect)prefsAspect.addEventListener('change',function(){onPrefsChange('videoAspect',prefsAspect.value);});if(prefsSize)prefsSize.addEventListener('change',function(){onPrefsChange('subtitleSize',prefsSize.value);});if(prefsBg)prefsBg.addEventListener('change',function(){onPrefsChange('subtitleBackground',prefsBg.value);});if(prefsSpeed)prefsSpeed.addEventListener('change',function(){onPrefsChange('playbackSpeed',prefsSpeed.value);});")
                .append("var btnBack30=document.getElementById('castBack30'),btnBack10=document.getElementById('castBack10'),btnFwd10=document.getElementById('castFwd10'),btnFwd30=document.getElementById('castFwd30'),seekInfo=document.getElementById('castSeekInfo'),skipRow=document.getElementById('castSkipRow');")
                .append("var skipBusy=false;")
                .append("var qHead=document.getElementById('castQHead'),qList=document.getElementById('castQList'),qMode=document.getElementById('castQMode'),qRefresh=document.getElementById('castQRefresh'),qInfo=document.getElementById('castQInfo'),queueData=[],queueRev=0,queueBusy=false;")
                .append("function queueModeName(m){return m==='list'?'列表循环':(m==='one'?'单曲循环':(m==='shuffle'?'随机播放':'顺序播放'));}")
                .append("function renderQueue(s){if(!qHead||!qList)return;if(isImage||!s||!Array.isArray(s.queue)||!s.queue.length){qHead.style.display='none';qList.style.display='none';qList.innerHTML='';queueData=[];return;}queueData=s.queue;queueRev=Number(s.queueRevision||0);qHead.style.display='flex';qList.style.display='block';var curIdx=-1;for(var i=0;i<s.queue.length;i++){if(s.queue[i]&&s.queue[i].current)curIdx=i;}if(qInfo)qInfo.textContent='共 '+s.queue.length+' 项 · 当前第 '+(curIdx>=0?(curIdx+1):'-')+' 项 · '+queueModeName(s.queueMode);if(qMode&&!queueBusy)qMode.value=s.queueMode||'seq';qList.innerHTML='';for(var k=0;k<s.queue.length;k++){var it=s.queue[k]||{};var li=document.createElement('li');li.className='castqitem'+(it.current?' current':'')+(it.next?' next':'');var no=document.createElement('span');no.className='castqno';no.textContent=(k+1)+'.';li.appendChild(no);var ti=document.createElement('span');ti.className='castqtitle';ti.textContent=it.title||it.rel||('第 '+(k+1)+' 项');ti.title=it.rel||'';li.appendChild(ti);var dm=Number(it.durationMs||0);var mt=document.createElement('span');mt.className='castqmeta';mt.textContent=(dm>0?fmt(dm):'--:--')+' · '+(it.kind==='audio'?'音频':(it.kind==='video'?'视频':'媒体'));li.appendChild(mt);if(it.current){var bc=document.createElement('span');bc.className='castqbadge';bc.textContent='当前';li.appendChild(bc);}if(it.next){var bn=document.createElement('span');bn.className='castqbadge nextb';bn.textContent='下一项';li.appendChild(bn);}if(it.prefetched){var bp=document.createElement('span');bp.className='castqbadge pre';bp.textContent='已预载';li.appendChild(bp);}var btns=document.createElement('span');btns.className='castqbtns';function mkBtn(txt,act,ix,dis){var b=document.createElement('button');b.type='button';b.className='gray';b.textContent=txt;b.disabled=!!dis||queueBusy;(function(a,j){b.addEventListener('click',function(){queueEdit(a,j);});})(act,k);btns.appendChild(b);}mkBtn('立即播放','play',k,it.current);mkBtn('下一项','play_next',k,it.current);mkBtn('上移','move_up',k,k<=0);mkBtn('下移','move_down',k,k>=s.queue.length-1);mkBtn('移除','remove',k,false);li.appendChild(btns);qList.appendChild(li);}}")
                .append("async function queueEdit(action,index){if(queueBusy)return;queueBusy=true;var body='action='+encodeURIComponent(action)+'&index='+encodeURIComponent(String(index))+'&revision='+encodeURIComponent(String(queueRev));if(action==='mode')body+='&mode='+encodeURIComponent(qMode?qMode.value:'seq');try{var j=await api('/api/cast/queue',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});if(!j||!j.ok){show((j&&j.error)||'队列操作失败，请刷新后重试',true);setTimeout(pollStatus,250);return;}if(j.needsStop){try{await api('/api/cast/stop',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});}catch(e){}resetPanel();restoreLocal();show(j.message||'播放队列已空，已停止投屏');return;}if(j.needsRestart){var stopOk=true;try{var sr=await api('/api/cast/stop',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});stopOk=!!(sr&&sr.ok);}catch(e){stopOk=false;}if(!stopOk){show('停止旧投屏失败，无法切换队列项，请稍后重试',true);setTimeout(pollStatus,250);return;}var rel=j.startRel||'',udn=currentUdn()||lastUdn();if(!udn){try{var jd=await api('/api/cast/devices?refresh=1');if(jd&&jd.ok){devices=jd.devices||[];fillSwitch();udn=currentUdn()||lastUdn();}}catch(e){}}if(!rel||j.startIndex<0||!udn){resetPanel();restoreLocal();show('队列项切换失败：缺少目标文件或投屏设备',true);return;}var qmd=j.mode||castMode(),qpl=j.playlist||'',qarr=qpl?qpl.split('\\n'):[],qnr=nextRelFor(qarr,j.startIndex,qmd);var qbody='path='+encodeURIComponent(rel)+'&udn='+encodeURIComponent(udn)+'&startMs=0&playlistIndex='+encodeURIComponent(String(j.startIndex))+'&playlist='+encodeURIComponent(qpl)+'&mode='+encodeURIComponent(qmd)+'&nextRel='+encodeURIComponent(qnr)+(isImage?'':'&subtitle='+encodeURIComponent(subSelVal()));var sr2=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:qbody});if(!sr2||!sr2.ok){resetPanel();restoreLocal();show((sr2&&sr2.error)||'队列项切换失败',true);setTimeout(pollStatus,300);return;}saveUdn(udn);activeOwned=true;lastStatus=null;switchLoaded=false;autoNextBusy=false;handledEndAt=0;aqRunning=isAudio;if(isAudio){aqPaths=qarr;aqIdx=j.startIndex;aqUdn=udn;writeAQ(qarr);updateAQ();}ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在切换到队列第 '+(j.startIndex+1)+' 项 · '+(sr2.device||'电视')+(sr2.deviceIp?'（'+sr2.deviceIp+'）':'')+' · '+(sr2.filename||rel);progRow.style.display=isImage?'none':'flex';if(!poll)poll=setInterval(pollStatus,1500);setTimeout(pollStatus,500);show(j.message||'已切换到队列项');return;}if(j.status&&j.status.ok&&j.status.owned){screenState(j.status);}if(j.message)show(j.message);if(!j.status||!j.status.ok){setTimeout(pollStatus,150);}}catch(e){show('无法连接内网服务台，队列操作失败',true);setTimeout(pollStatus,250);}finally{queueBusy=false;}}")
                .append("if(qMode)qMode.addEventListener('change',function(){if(!activeOwned||queueBusy){return;}queueEdit('mode',-1);});if(qRefresh)qRefresh.addEventListener('click',function(){queueBusy=false;pollStatus();show('已刷新播放队列');});")
                .append("var subSel=document.getElementById('castSubSel'),subState=document.getElementById('castSubState');")
                .append("function subSelVal(){if(isImage||isAudio)return 'none';return subSel?(subSel.value||'auto'):'auto';}")
                .append("function renderSub(s){if(!subState)return;if(!s){subState.textContent='';return;}var nm=s.subtitleName||'';var st=s.subtitleState||'none';var map={none:'无字幕',loading:'加载中',ready:'已加载',failed:'加载失败',unknown:'状态未知'};var label=map[st]||st;var txt=nm?(nm+' · '+label):((st==='failed'?'字幕':'')+label);if(st==='none'&&!nm&&(s.subtitleMode||'')==='auto'){txt='自动匹配未找到字幕（可手动选择或无字幕）';}if(st==='failed'){txt=txt+(s.subtitleError?('：'+s.subtitleError):'（未返回失败原因）');}if(st==='unknown'&&s.subtitleSupported===false){txt='状态未知（接收端不支持字幕状态，请升级到 1.0.7+）';}subState.textContent=txt;}")
                .append("if(isImage&&imgTip)imgTip.style.display='block';")
                .append("var slideSel=document.getElementById('castSlideSel'),slideSecSel=document.getElementById('castSlideSec'),slideOrderSel=document.getElementById('castSlideOrder'),slideCtl=document.getElementById('castSlideCtl'),btnSlidePrev=document.getElementById('castSlidePrev'),btnSlidePause=document.getElementById('castSlidePause'),btnSlideNext=document.getElementById('castSlideNext'),slideInfo=document.getElementById('castSlideInfo'),qInfo=document.getElementById('castQueueInfo'),qPlay=document.getElementById('castQueuePlay'),qClear=document.getElementById('castQueueClear');")
                .append("var K_SLIDE='agentos.cast.slide.cfg',K_SLIDE_PAUSE='agentos.cast.slide.paused',slideOrder='seq',slideHadQuery=false;")
                .append("var slidePaths=[],slideIdx=0,slideTimer=null,slideSec=5000,slidePaused=false,slideRunning=false,slideUdn='',slideBusy=false;")
                .append("(function(){try{var qp=new URLSearchParams(location.search);var sv=qp.get('slide')||'';if(!isImage||!slideSel)return;if(sv){var want=sv.split('\\n').filter(function(x){return x;});if(want.length){slidePaths=want.slice(0,60);slideHadQuery=true;slideIdx=Math.max(0,slidePaths.indexOf(rel));for(var i=0;i<slideSel.options.length;i++){slideSel.options[i].selected=slidePaths.indexOf(slideSel.options[i].value)>=0;}show('已载入跨目录轮播清单 '+slidePaths.length+' 张；选择设备并点击「开始投屏」即可轮播');}}slideSel.addEventListener('change',function(){slideHadQuery=false;});var cfg={};try{cfg=JSON.parse(localStorage.getItem(K_SLIDE)||'{}')||{};}catch(e){}if(slideSecSel){if(cfg.sec){for(var j=0;j<slideSecSel.options.length;j++){if(parseInt(slideSecSel.options[j].value,10)===parseInt(cfg.sec,10))slideSecSel.value=slideSecSel.options[j].value;}}slideSec=(parseInt(slideSecSel.value,10)||5)*1000;slideSecSel.addEventListener('change',function(){slideSec=(parseInt(slideSecSel.value,10)||5)*1000;saveSlideCfg();if(slideRunning&&!slidePaused)scheduleSlide();updateSlideUI();});}if(slideOrderSel){if(cfg.order==='rev'||cfg.order==='rand'||cfg.order==='seq')slideOrderSel.value=cfg.order;slideOrder=slideOrderSel.value||'seq';slideOrderSel.addEventListener('change',function(){slideOrder=slideOrderSel.value||'seq';saveSlideCfg();applySlideOrder();if(slideRunning&&!slidePaused)scheduleSlide();updateSlideUI();});}try{slidePaused=localStorage.getItem(K_SLIDE_PAUSE)==='1';}catch(e){}}catch(e){}})();")
                .append("function activePath(){return (isImage&&slidePaths.length&&slideIdx>=0&&slideIdx<slidePaths.length)?slidePaths[slideIdx]:rel;}")
                .append("function saveSlideCfg(){try{localStorage.setItem(K_SLIDE,JSON.stringify({sec:Math.round(slideSec/1000),order:slideOrder}));}catch(e){}}")
                .append("function saveSlidePaused(){try{localStorage.setItem(K_SLIDE_PAUSE,slidePaused?'1':'0');}catch(e){}}")
                .append("function applySlideOrder(){if(!slidePaths.length)return;var cur=slidePaths[slideIdx];if(slideOrder==='rev')slidePaths.reverse();else if(slideOrder==='rand'){for(var i=slidePaths.length-1;i>0;i--){var j=Math.floor(Math.random()*(i+1));var t=slidePaths[i];slidePaths[i]=slidePaths[j];slidePaths[j]=t;}}var ni=slidePaths.indexOf(cur);slideIdx=ni>=0?ni:0;}")
                .append("var K_AUDIO_Q='agentos.cast.audioQueue',aqPaths=[],aqRunning=false,aqIdx=-1,aqUdn='';")
                .append("function readAQ(){try{var a=JSON.parse(localStorage.getItem(K_AUDIO_Q)||'[]');return Array.isArray(a)?a.filter(function(x){return typeof x==='string'&&x;}):[];}catch(e){return [];}}")
                .append("function writeAQ(a){try{localStorage.setItem(K_AUDIO_Q,JSON.stringify((a||[]).slice(0,100)));}catch(e){}}")
                .append("function updateAQ(){aqPaths=readAQ();if(qInfo)qInfo.textContent=aqPaths.length?('共 '+aqPaths.length+' 首 · 跨目录持久队列'):'空（在文件夹页勾选音频后点「加入音频队列」）';if(qPlay)qPlay.disabled=!aqPaths.length;if(qClear)qClear.disabled=!aqPaths.length;}")
                .append("function aqNext(cur,md){if(md==='one')return cur;if(md==='shuffle'&&aqPaths.length>1){var j;do{j=Math.floor(Math.random()*aqPaths.length);}while(j===cur);return j;}if(md==='list')return aqPaths.length?(cur+1)%aqPaths.length:-1;return cur+1<aqPaths.length?cur+1:-1;}")
                .append("async function startAqAt(i,udn,optStartMs){if(i<0||i>=aqPaths.length){aqRunning=false;resetPanel();show('音频队列播放结束');return false;}if(!udn){try{var jd=await api('/api/cast/devices?refresh=1');if(jd&&jd.ok){devices=jd.devices||[];fillSwitch();udn=currentUdn()||lastUdn();}}catch(e){}}if(!udn){show('未找到可用的投屏设备，请先搜索或手动添加投屏设备',true);return false;}var sMs=0;if(typeof optStartMs==='number'&&isFinite(optStartMs)&&optStartMs>0){sMs=Math.max(0,Math.round(optStartMs));}else if(aqPaths[i]===rel&&localP&&isFinite(localP.currentTime)&&localP.currentTime>0){sMs=Math.round(localP.currentTime*1000);}aqRunning=true;aqIdx=i;aqUdn=udn;try{var qmd=castMode();var qnr=nextRelFor(aqPaths,i,qmd);var qbody='path='+encodeURIComponent(aqPaths[i])+'&udn='+encodeURIComponent(udn)+'&startMs='+encodeURIComponent(String(sMs))+'&playlistIndex='+encodeURIComponent(String(i))+'&playlist='+encodeURIComponent(aqPaths.join('\\n'))+'&mode='+encodeURIComponent(qmd)+'&nextRel='+encodeURIComponent(qnr)+'&subtitle=none';var j=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:qbody});if(!j||!j.ok){aqRunning=false;show('音频队列投屏失败：'+((j&&j.error)||'未知错误')+(j&&j.failureAdvice?('。'+j.failureAdvice):''),true);return false;}saveUdn(udn);if(localP){if(!localP.paused)localWasPlaying=true;try{localP.pause()}catch(e){}}activeOwned=true;lastStatus=null;switchLoaded=false;autoNextBusy=false;handledEndAt=0;var rt=(j.resumedFromMs>0&&!j.startMsIgnored)?(' · 已从 '+fmt(j.resumedFromMs)+' 接着听'):'';if(j.startMsIgnored&&j.startMsNote)rt+=' · '+j.startMsNote;ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在投屏音频队列 '+(i+1)+' / '+aqPaths.length+' · '+(j.device||'电视')+(j.deviceIp?'（'+j.deviceIp+'）':'')+' · '+aqPaths[i].split('/').pop()+rt;progRow.style.display='flex';btnPause.style.display='flex';btnVolDown.style.display='flex';btnMute.style.display='flex';btnVolUp.style.display='flex';if(!poll)poll=setInterval(pollStatus,1500);setTimeout(pollStatus,600);updateAQ();show('已投屏音频队列第 '+(i+1)+' / '+aqPaths.length+' 首：'+aqPaths[i].split('/').pop()+rt);return true;}catch(e){aqRunning=false;show('无法连接内网服务台，音频队列投屏失败',true);return false;}}")
                .append("if(qPlay)qPlay.addEventListener('click',async function(){updateAQ();if(!aqPaths.length){show('音频队列为空：请先在文件夹页勾选音频加入队列',true);return;}if(activeOwned){show('已有投屏进行中，请先停止再启动音频队列',true);return;}var udn=devSel.value||lastUdn();var st=aqPaths.indexOf(rel);if(st<0)st=0;qPlay.disabled=true;show('正在启动音频队列…');await startAqAt(st,udn);qPlay.disabled=false;});")
                .append("if(qClear)qClear.addEventListener('click',function(){writeAQ([]);aqRunning=false;aqIdx=-1;updateAQ();show('已清空音频投屏队列');});")
                .append("updateAQ();")
                .append("function clearSlideTimer(){if(slideTimer){clearTimeout(slideTimer);slideTimer=null;}}")
                .append("function updateSlideUI(){if(!isImage||!slideCtl)return;slideCtl.style.display=(slideRunning&&slidePaths.length>1)?'flex':'none';if(btnSlidePause)btnSlidePause.textContent=slidePaused?'继续轮播':'暂停轮播';var ord=slideOrder==='rev'?'倒序':(slideOrder==='rand'?'随机':'顺序');if(slideInfo)slideInfo.textContent=(slideRunning&&slidePaths.length>1)?('第 '+(slideIdx+1)+' / '+slidePaths.length+' 张 · 每 '+Math.round(slideSec/1000)+' 秒 · '+ord+(slidePaused?' · 已暂停':'')):'';}")
                .append("function scheduleSlide(){clearSlideTimer();if(!slideRunning||slidePaused||slidePaths.length<2||slideBusy)return;slideTimer=setTimeout(function(){slideTimer=null;if(slideRunning&&!slidePaused)slideStep(1);},slideSec);}")
                .append("async function slideStep(delta){if(slideBusy||!slidePaths.length)return;var n=slidePaths.length;var ni=((slideIdx+delta)%n+n)%n;clearSlideTimer();slideBusy=true;try{try{await api('/api/cast/stop',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});}catch(e){}var udn=slideUdn||currentUdn()||lastUdn();var j=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'path='+encodeURIComponent(slidePaths[ni])+'&udn='+encodeURIComponent(udn)+'&startMs=0&playlistIndex='+encodeURIComponent(String(ni))+'&subtitle=none'});if(!j||!j.ok){show(failText(j,'切换轮播图片失败'),true);slideRunning=false;slideBusy=false;updateSlideUI();return;}slideIdx=ni;slideUdn=udn;activeOwned=true;lastStatus=null;activeOwned=true;ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在轮播到 '+(j.device||'电视')+(j.deviceIp?'（'+j.deviceIp+'）':'')+' · '+slidePaths[ni].split('/').pop();progRow.style.display='none';updateSlideUI();}catch(e){show('切换轮播图片失败',true);slideRunning=false;}slideBusy=false;scheduleSlide();}")
                .append("var poll=null,activeOwned=false,lastStatus=null,devices=[],switchLoaded=false,switching=false,volBusy=false,volHold=false,localWasPlaying=false,autoNextBusy=false,handledEndAt=0,autoStartDone=false,endWaitSince=0,lastRestorePos=0,lastRestorePath='';")
                .append("var seekHold=false,seekTimer=null,seekResetTimer=null,pendingSeek=null,seekBusy=false;")
                .append("var localP=document.getElementById('mediaPlayer');")
                .append("function show(t,bad){msg.textContent=t||'';msg.className='castmsg'+(bad?' err':'');}")
                .append("function failText(j,fb){var s=(j&&j.error)||fb||'操作失败';if(j&&j.failureAdvice)s+='\\n'+j.failureAdvice;return s;}")
                .append("function fmt(ms){ms=Math.max(0,Math.round(ms||0));var s=Math.floor(ms/1000),m=Math.floor(s/60),sec=s%60;return (m<10?'0':'')+m+':'+(sec<10?'0':'')+sec;}")
                .append("function lastUdn(){try{return localStorage.getItem('agentos.cast.lastUdn')||''}catch(e){return ''}}")
                .append("function saveUdn(u){try{localStorage.setItem('agentos.cast.lastUdn',u||'')}catch(e){}}")
                .append("async function api(path,opt){var r=await fetch(path,Object.assign({credentials:'same-origin',cache:'no-store'},opt||{}));var txt=await r.text();var j;try{j=JSON.parse(txt)}catch(e){j={ok:false,error:'服务返回异常'}}if(!r.ok&&j.ok!==false){j.ok=false;j.error='请求失败（'+r.status+'）'}return j;}")
                .append("function pauseLocal(){if(localP){try{if(!localP.paused){localWasPlaying=true;localP.pause()}}catch(e){}}}")
                .append("function restoreLocal(){if(switching||activeOwned)return;var rp=lastRestorePos;if(!(rp>0)&&lastStatus)rp=Number(lastStatus.positionMs||lastStatus.posMs||0);var rpath=lastRestorePath;lastRestorePos=0;lastRestorePath='';if(isAudio&&rpath&&rpath!==rel&&localP){var u='/files/preview?path='+encodeURIComponent(rpath);if(rp>0)u+='&t='+(Math.max(0,Math.round(rp/100))/10);if(localWasPlaying)u+='&autoplay=1';localWasPlaying=false;try{location.href=u;}catch(e){}return;}if(localP){try{var seekMs=rp>0?rp:0;var ld=isFinite(localP.duration)&&localP.duration>0?localP.duration*1000:0;if(seekMs>0&&ld>0&&seekMs>=ld-300)seekMs=0;if(seekMs>0){localP.currentTime=Math.max(0,seekMs/1000);}else if(rp>0){localP.currentTime=0;}}catch(e){}}if(localWasPlaying&&localP){localWasPlaying=false;try{var pr=localP.play();if(pr&&pr.catch)pr.catch(function(){})}catch(e){}}else{localWasPlaying=false;}}")
                .append("function sameDevice(s,d){return !!(s&&d&&(s.deviceName||s.device||'')===(d.name||'')&&(s.deviceIp||'')===(d.ip||''));}")
                .append("function currentUdn(){if(lastStatus&&lastStatus.udn&&lastStatus.owned)return lastStatus.udn;for(var i=0;i<devices.length;i++){if(sameDevice(lastStatus,devices[i]))return devices[i].udn||''}return '';}")
                .append("function plItems(){return document.querySelectorAll('#plList .pl-item');}")
                .append("function plCurIdx(){var arr=plItems();for(var i=0;i<arr.length;i++){if(arr[i].getAttribute('data-media')==='current')return i;}return -1;}")
                .append("function plRels(){var out=[];var it=plItems();for(var i=0;i<it.length;i++){var r=it[i].getAttribute('data-rel')||'';if(r)out.push(r);}return out;}")
                .append("function nextRelFor(rels,cur,md){if(!rels||!rels.length)return '';var n=rels.length;if(cur<0||cur>=n)return '';if(md==='one')return rels[cur];if(md==='list')return rels[(cur+1)%n];if(md==='shuffle')return n>1?rels[(cur+1)%n]:rels[cur];return cur+1<n?rels[cur+1]:'';}")
                .append("function castMode(){var m=document.getElementById('playMode');return m?m.value:'seq';}")
                .append("function autoNextOn(){var c=document.getElementById('autoNext');return !c||c.checked;}")
                .append("function castEndText(r){if(r==='completed')return '投屏播放结束';if(r==='low_battery')return '低电量已停止投屏';if(r==='interrupted')return '投屏中断';if(r==='failed')return '投屏失败';if(r==='stopped')return '已停止投屏';return '投屏已结束';}")
                .append("function deviceLabel(d){var orig=d.originalName||d.name||'未知设备';var alias=(d.alias||'').trim();var base=alias?(alias===orig?alias:alias+'（'+orig+'）'):orig;var extra='';if(d.lastUsed)extra+=' · ★ 上次使用';extra+=' · '+(d.online?('在线 · '+(d.latencyMs>0?d.latencyMs+' ms':'已连接')):'离线');if(d.manual)extra+=' · 手动';if(d.ip)extra+=' · '+d.ip;if(d.failureTag)extra+=' · '+d.failureTag;return (d.favorite?'★ 收藏 · ':'')+base+extra;}")
                .append("function renderMainOptions(prefer){var want=prefer||devSel.value||lastUdn();devSel.innerHTML='';devices.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=deviceLabel(d);if(d.udn===want)o.selected=true;devSel.appendChild(o)});if(devices.length){devSel.style.display='inline-block';btnStart.style.display='inline-block';}else{devSel.style.display='none';btnStart.style.display='none';}updateVivoTip();}")
                .append("function isVivoDevice(d){if(!d)return false;var t=[d.model,d.name,d.displayName,d.originalName,d.alias].join(' ').toLowerCase();return t.indexOf('vivo')>=0;}")
                .append("function updateVivoTip(){if(!vivoTip)return;var d=null;for(var i=0;i<devices.length;i++){if(devices[i].udn===devSel.value){d=devices[i];break}}vivoTip.style.display=isVivoDevice(d)?'block':'none';}")
                .append("if(devSel)devSel.addEventListener('change',updateVivoTip);")
                .append("function fillSwitch(){if(!switchSel)return;switchSel.innerHTML='';switchGo.disabled=true;if(!devices.length)return;var cur=currentUdn(),pref=lastUdn(),chosen='';devices.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=deviceLabel(d)+(sameDevice(lastStatus,d)?'（当前）':'');switchSel.appendChild(o);if(!chosen&&d.udn!==cur&&d.udn===pref)chosen=d.udn;});if(!chosen){for(var i=0;i<devices.length;i++){if(devices[i].udn!==cur){chosen=devices[i].udn;break;}}}if(chosen)switchSel.value=chosen;else if(devices.length)switchSel.value=devices[0].udn;switchGo.disabled=!switchSel.value||switchSel.value===cur;}")
                .append("async function reloadDeviceList(preferUdn,forceProbe){try{var r=await api('/api/cast/devices?refresh=1'+(forceProbe?'&probe=1':''));if(!r.ok)return null;devices=r.devices||[];renderMainOptions(preferUdn);fillSwitch();return r;}catch(e){return null;}}")
                .append("async function loadSwitchDevices(refresh){try{var j=await api('/api/cast/devices'+(refresh?'?refresh=1':''));if(!j.ok)return;devices=j.devices||[];fillSwitch();}catch(e){}}")
                .append("function resetPanel(){if(lastStatus){var _rp=Number(lastStatus.positionMs||lastStatus.posMs||0);if(_rp>0){lastRestorePos=_rp;lastRestorePath=lastStatus.path||'';}}activeOwned=false;lastStatus=null;endWaitSince=0;switching=false;switchLoaded=false;volBusy=false;volHold=false;seekHold=false;pendingSeek=null;seekBusy=false;skipBusy=false;if(sleepInfo){sleepInfo.textContent='';}if(sleepCancel)sleepCancel.style.display='none';if(sleepSet)sleepSet.style.display='none';if(sleepCustom)sleepCustom.style.display='none';if(sleepSel&&!sleepBusy)sleepSel.value='0';sleepBusy=false;sleepCustomOpen=false;prefsHide();if(seekTimer){clearTimeout(seekTimer);seekTimer=null}if(seekResetTimer){clearTimeout(seekResetTimer);seekResetTimer=null}if(poll){clearInterval(poll);poll=null}ctl.style.display='none';stateBox.style.display='none';stateBox.textContent='';if(intBox){intBox.style.display='none';intKey='';}progRow.style.display='none';if(skipRow)skipRow.style.display='none';if(seekInfo)seekInfo.textContent='';btnPause.style.display='none';btnVolDown.style.display='none';btnMute.style.display='none';btnVolUp.style.display='none';if(volRow)volRow.style.display='none';if(volRange)volRange.disabled=true;volLabel.textContent='';if(subState)subState.textContent='';btnPause.disabled=false;btnStop.disabled=false;switchGo.disabled=false;clearSlideTimer();slideRunning=false;slidePaused=false;slideBusy=false;aqRunning=false;queueBusy=false;queueData=[];if(qHead)qHead.style.display='none';if(qList){qList.style.display='none';qList.innerHTML='';}if(qInfo)qInfo.textContent='';updateSlideUI();}")
                .append("function screenState(s){if(!s||!s.ok||switching)return;renderSleep(s);renderPrefs(s);if(s.restoring){ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在恢复上次投屏…'+(s.restoringPrefetch?' · 正在恢复预载':'')+'…';return;}if(s.interrupted&&!s.active){if(activeOwned){activeOwned=false;restoreLocal();}showInterrupted(s);return;}if(s.owned||s.active){if(intBox&&intBox.style.display!=='none'){intBox.style.display='none';intKey='';}}if(!s.owned){if(s.active){var was=activeOwned;activeOwned=false;lastStatus=s;ctl.style.display='none';stateBox.style.display='block';stateBox.textContent='当前有其他投屏会话进行中（'+(s.device||'')+' · '+(s.stateText||'')+'），请先在手机投屏面板或通知栏停止后再试';if(poll){clearInterval(poll);poll=null}switchLoaded=false;if(was)restoreLocal();return;}if(activeOwned&&!s.active&&!s.lastEnd){if(!endWaitSince)endWaitSince=Date.now();if(Date.now()-endWaitSince<5000)return;endWaitSince=0;}if(activeOwned&&s.lastEnd){if(s.lastEnd.path&&s.lastEnd.path!==rel&&!(isAudio&&aqRunning))return;handleCastEnd(s);return;}var was2=activeOwned;resetPanel();if(was2)restoreLocal();return;}")
                .append("if(!activeOwned){activeOwned=true;endWaitSince=0;pauseLocal();seekHold=false;pendingSeek=null;seekBusy=false;skipBusy=false;}lastStatus=s;ctl.style.display='block';stateBox.style.display='block';")
                .append("var pos=Number(s.positionMs||s.posMs||0),dur=Number(s.durationMs||s.durMs||0);var p=dur>0?(' · '+fmt(pos)+' / '+fmt(dur)):(pos>0?(' · '+fmt(pos)):'');var rm=Number(s.resumedFromMs||0);if(rm>0&&s.startMsApplied){p+=' · 已从 '+fmt(rm)+(isAudio?' 接着听':' 续播');}if(s.startMsNote){p+=' · '+s.startMsNote;}var vh='';for(var vi=0;vi<devices.length;vi++){if(isVivoDevice(devices[vi])&&((s.deviceName&&devices[vi].name===s.deviceName)||(s.udn&&devices[vi].udn===s.udn)||devices[vi].udn===devSel.value)){vh=' · 若 vivo 接收端在后台不显示画面，请在接收端允许「后台弹出界面 / 全屏通知」或先打开 AgentOS 投屏';break;}}stateBox.textContent='正在投屏到 '+(s.deviceName||s.device||'电视')+(s.deviceIp?'（'+s.deviceIp+'）':'')+' · '+(s.stateText||s.state||'')+p+vh;var nx='';if(s.nextTitle){var ntag=s.nextPrefetched?'已预载':(s.nextSupported?'未预载':'旧接收端不支持预载');nx=' · 下一项：'+s.nextTitle+'（'+ntag+'）';}stateBox.textContent+=nx;if(s.restoringPrefetch){stateBox.textContent+=' · 正在恢复预载';}if(s.restoreMessage){stateBox.textContent+=' · '+s.restoreMessage;}if(s.chainMessage){stateBox.textContent+=' · '+s.chainMessage;}renderSub(s);")
                .append("if(isImage){progRow.style.display='none';if(skipRow)skipRow.style.display='none';if(seekInfo)seekInfo.textContent='图片投屏不支持进度调整';btnPause.style.display='none';btnVolDown.style.display='none';btnMute.style.display='none';btnVolUp.style.display='none';if(volRow)volRow.style.display='none';volLabel.textContent='';}")
                .append("else{progRow.style.display='flex';if(skipRow)skipRow.style.display='flex';var canSeek=!!s.canSeek&&dur>0;seek.disabled=!canSeek;if(btnBack30)btnBack30.disabled=!canSeek;if(btnBack10)btnBack10.disabled=!canSeek;if(btnFwd10)btnFwd10.disabled=!canSeek;if(btnFwd30)btnFwd30.disabled=!canSeek;if(dur>0)seek.max=String(Math.round(dur));if(!seekHold&&!seekBusy&&!skipBusy&&pendingSeek==null&&dur>0){seek.value=String(Math.max(0,Math.min(Math.round(dur),Math.round((s.seekPending&&Number(s.seekPendingTargetMs)>=0)?Number(s.seekPendingTargetMs):pos))))}timeLabel.textContent=fmt(seekHold?Number(seek.value):((s.seekPending&&Number(s.seekPendingTargetMs)>=0)?Number(s.seekPendingTargetMs):pos))+' / '+fmt(dur);var stxt='';if(s.seekError)stxt=String(s.seekError);else if(seekHold)stxt='松开后跳转到 '+fmt(Number(seek.value));else if(s.seekPending&&Number(s.seekPendingTargetMs)>=0)stxt='已跳转到 '+fmt(Number(s.seekPendingTargetMs))+'，等待接收端确认…';else if(!canSeek)stxt=(dur>0?'当前不可调整进度':'未知总时长，暂不可拖动进度');else stxt='可拖动进度条或快退/快进';if(seekInfo)seekInfo.textContent=stxt;btnPause.style.display=s.canPause?'inline-block':'none';btnPause.textContent=s.paused?'继续':'暂停';var canVol=!!s.canVolume;if(volRow)volRow.style.display='flex';btnVolDown.style.display='inline-block';btnMute.style.display='inline-block';btnVolUp.style.display='inline-block';btnVolDown.disabled=!canVol;btnMute.disabled=!canVol;btnVolUp.disabled=!canVol;var vv=(s.volumeKnown&&Number(s.volume)>=0)?Number(s.volume):0;if(volRange){volRange.disabled=!canVol;if(!volHold)volRange.value=String(vv);}btnMute.textContent=s.muted?'取消静音':'静音';var vt='';if(s.volumeError)vt=String(s.volumeError);else if(!canVol)vt='该设备不支持远程音量控制';else if(s.muted)vt=(s.volumeKnown&&Number(s.volume)>=0)?('已静音 · 音量 '+Number(s.volume)+'%'):'已静音';else if(s.volumeKnown&&Number(s.volume)>=0)vt='音量 '+Number(s.volume)+'%';else vt='正在读取电视音量…';volLabel.textContent=vt;}")
                .append("if(!switchLoaded){switchLoaded=true;if(devices.length)fillSwitch();loadSwitchDevices(true)}if(!poll)poll=setInterval(pollStatus,1500);renderQueue(s);}")
                .append("async function handleCastEnd(s){var le=s.lastEnd||null;if(!le){var was0=activeOwned;resetPanel();if(was0)restoreLocal();return;}var key=String(le.at||0)+'|'+(le.path||'');if(handledEndAt===key||autoNextBusy)return;handledEndAt=key;if(Number(s.posMs||0)>0)lastStatus=s;var was=activeOwned,rs=le.reason||'stopped';if(rs!=='completed'){resetPanel();if(was)restoreLocal();var em=castEndText(rs);if(le.detail&&(rs!=='stopped'||le.advice||String(le.detail).indexOf('睡眠')>=0))em+='：'+le.detail;if(le.advice)em+='。'+le.advice;show(em,rs==='low_battery'||rs==='interrupted'||rs==='failed'||!!le.advice);return;}if(isAudio&&aqRunning&&autoNextOn()){var qmd=castMode(),qni=aqNext(aqIdx,qmd),qudn=aqUdn||currentUdn()||lastUdn();if(qni<0){aqRunning=false;resetPanel();if(was)restoreLocal();show('音频队列播放结束');return;}autoNextBusy=true;resetPanel();autoNextBusy=false;show('本首音频播放结束，正在连播队列下一首…');await startAqAt(qni,qudn);return;}if(!le.path||le.path!==rel||isImage||!autoNextOn()){resetPanel();if(was)restoreLocal();show('投屏播放结束');return;}autoNextBusy=true;try{var udn=currentUdn()||lastUdn();if(!udn){try{var jd=await api('/api/cast/devices?refresh=1');if(jd&&jd.ok){devices=jd.devices||[];fillSwitch();udn=currentUdn()||lastUdn();}}catch(e){}}if(!udn){resetPanel();autoNextBusy=false;show('投屏播放结束');return;}var md=castMode(),arr=plItems(),cur=plCurIdx(),target=null;if(md==='one'){if(cur>=0)target=arr[cur];}else if(md==='shuffle'){var pool=[];for(var i=0;i<arr.length;i++){if(i!==cur)pool.push(arr[i]);}if(pool.length)target=pool[Math.floor(Math.random()*pool.length)];else if(cur>=0)target=arr[cur];}else if(md==='list'){if(arr.length){var ni=cur>=0?((cur+1)%arr.length):0;target=arr[ni];}}else{if(cur>=0&&cur+1<arr.length)target=arr[cur+1];}if(!target){resetPanel();autoNextBusy=false;show('投屏播放结束');return;}var tr=target.getAttribute('data-rel')||'';var url=target.getAttribute('data-url')||target.getAttribute('href')||'';if(!tr||!url){resetPanel();autoNextBusy=false;show(md==='seq'?'投屏播放结束':'没有下一项可连播');return;}try{var uu=new URL(url,location.href);uu.searchParams.delete('autoplay');uu.searchParams.set('castAuto','1');uu.searchParams.set('castUdn',udn);url=uu.pathname+uu.search+uu.hash;}catch(e){}resetPanel();show('本集投屏播放结束，正在自动连播下一项…');location.href=url;}catch(e){resetPanel();autoNextBusy=false;show('自动连播失败，请手动重试',true);}}")
                .append("var intLoadSeq=0;")
                .append("function showInterrupted(s){if(!intBox)return;lastStatus=s;ctl.style.display='none';stateBox.style.display='none';intBox.style.display='block';var title=s.interruptedTitle||'当前投屏',dev=s.interruptedDevice||'原接收端',pos=Number(s.interruptedPosMs||0),dur=Number(s.interruptedDurMs||0);var txt='⚠️ 投屏已中断：'+title+' · 原接收端 '+dev+(pos>0?(' · 停在 '+fmt(pos)+(dur>0?(' / '+fmt(dur)):'')):'')+(s.interruptedPaused?' · 暂停态':'')+'。可选择下方其他在线接收端继续播放（不会自动切回原设备）。';if(s.interruptedAdvice)txt+='\\n'+s.interruptedAdvice;intText.textContent=txt;var key=String(s.interruptedAt||0)+'|'+dev+'|'+String(pos);if(key!==intKey){intKey=key;loadSwitchCandidates(s,false);}if(!poll)poll=setInterval(pollStatus,1500);}")
                .append("async function loadSwitchCandidates(s,force){if(intBusy)return;intBusy=true;intGo.disabled=true;intHint.textContent='正在搜索其他在线的投屏接收端…';try{var j=await api('/api/cast/switch/candidates');if(!j||!j.ok){intRow.style.display='none';intHint.textContent=(j&&j.error)||'获取在线接收端失败，请稍后重试';intBusy=false;return;}intCand=j.candidates||[];intSel.innerHTML='';for(var i=0;i<intCand.length;i++){var c=intCand[i]||{};var o=document.createElement('option');o.value=c.udn||'';o.textContent=(c.favorite?'★ 收藏 · ':'')+(c.name||c.ip||c.udn||'未知设备')+(c.ip?('（'+c.ip+'）'):'')+(c.manual?' · 手动':'')+(c.latencyMs>0?' · '+c.latencyMs+' ms':'')+(c.failureTag?' · '+c.failureTag:'');intSel.appendChild(o);}if(!intCand.length){intRow.style.display='none';intHint.textContent=j.message||'当前没有其他在线的 DLNA 接收端，请检查设备电源和 Wi-Fi 后再试';}else{intRow.style.display='flex';intGo.disabled=false;intHint.textContent='请选择一个在线接收端续播（仅列出在线且非原故障设备）';}}catch(e){intRow.style.display='none';intHint.textContent='无法连接内网服务台，读取候选接收端失败，请稍后重试';}intBusy=false;}")
                .append("if(intRefresh)intRefresh.addEventListener('click',function(){if(intBusy||!lastStatus)return;loadSwitchCandidates(lastStatus,true);});")
                .append("if(intAbandon)intAbandon.addEventListener('click',async function(){if(intBusy)return;intBusy=true;intAbandon.disabled=true;try{var j=await api('/api/cast/switch/abandon',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});if(!j||!j.ok){intBusy=false;intAbandon.disabled=false;show((j&&j.error)||'放弃续播失败，请稍后重试',true);return;}switching=false;intBox.style.display='none';intKey='';activeOwned=false;lastStatus=null;handledEndAt=0;intBusy=false;intAbandon.disabled=false;resetPanel();restoreLocal();show(j.message||'已放弃续播，中断会话已清除');}catch(e){intBusy=false;intAbandon.disabled=false;show('无法连接内网服务台，放弃续播失败，请稍后重试',true);}});")
                .append("if(intGo)intGo.addEventListener('click',async function(){if(intBusy)return;var udn=intSel.value;if(!udn){show('请先选择要切换到的接收端',true);return;}var sel=intSel.options[intSel.selectedIndex];var nm=sel?sel.textContent.split('（')[0]:'新接收端';intBusy=true;switching=true;intGo.disabled=true;intRefresh.disabled=true;show('正在切换到 '+nm+' 继续播放…');try{var j=await api('/api/cast/switch',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'udn='+encodeURIComponent(udn)});if(!j||!j.ok){switching=false;intBusy=false;intGo.disabled=false;intRefresh.disabled=false;show(failText(j,'切换接收端失败，请稍后重试'),true);loadSwitchCandidates(lastStatus,true);return;}intBox.style.display='none';intKey='';switching=false;intBusy=false;intGo.disabled=false;intRefresh.disabled=false;lastStatus=null;handledEndAt=0;activeOwned=true;saveUdn(udn);show(j.message||'正在切换接收端续播…');if(!poll)poll=setInterval(pollStatus,1500);setTimeout(pollStatus,400);setTimeout(pollStatus,1200);}catch(e){switching=false;intBusy=false;intGo.disabled=false;intRefresh.disabled=false;show('无法连接内网服务台，切换接收端失败，请稍后重试',true);}});")                .append("async function pollStatus(){if(switching||slideBusy)return;try{var j=await api('/api/cast/status');if(j&&j.ok)screenState(j)}catch(e){}}")
                .append("async function control(action,params,okText){var body='action='+encodeURIComponent(action)+(params?('&'+params):'');try{var j=await api('/api/cast/control',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});if(!j.ok){show(j.error||'投屏控制失败',true);setTimeout(pollStatus,300);return null}if(okText)show(okText);else if(j.message)show(j.message);if(j.status)screenState(j.status);return j;}catch(e){show('无法连接内网服务台，投屏控制失败',true);return null;}}")
                .append("function seekPreview(v){var dur=lastStatus?Number(lastStatus.durationMs||lastStatus.durMs||0):Number(seek.max||0);timeLabel.textContent=fmt(v)+' / '+fmt(dur);if(seekInfo)seekInfo.textContent='松开后跳转到 '+fmt(v);}")
                .append("async function flushSeek(){if(seekBusy||skipBusy||pendingSeek==null)return;var v=pendingSeek;pendingSeek=null;seekBusy=true;try{var j=await api('/api/cast/seek',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'targetMs='+encodeURIComponent(String(v))});if(!j||!j.ok){show((j&&j.error)||'调整进度失败',true);setTimeout(pollStatus,300);}else{if(j.message)show(j.message);if(j.status)screenState(j.status);}}catch(e){show('无法连接内网服务台，调整进度失败',true);}finally{seekBusy=false;if(pendingSeek!=null)setTimeout(flushSeek,120);}}")
                .append("async function skipSeek(deltaMs){if(skipBusy||seekBusy||pendingSeek!=null)return;if(!lastStatus||!lastStatus.canSeek)return;skipBusy=true;try{var j=await api('/api/cast/seek',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'offsetMs='+encodeURIComponent(String(deltaMs))});if(!j||!j.ok){show((j&&j.error)||'调整进度失败',true);setTimeout(pollStatus,300);}else{if(j.message)show(j.message);if(j.status)screenState(j.status);}}catch(e){show('无法连接内网服务台，调整进度失败',true);}finally{skipBusy=false;}}")
                .append("function queueSeek(v,immediate){pendingSeek=Math.max(0,Math.round(Number(v)||0));var mx=Math.max(0,Math.round(Number(seek.max)||0));if(mx>0&&pendingSeek>mx)pendingSeek=mx;if(seekTimer){clearTimeout(seekTimer);seekTimer=null}if(immediate){flushSeek()}else{seekTimer=setTimeout(function(){seekTimer=null;flushSeek()},300)}}")
                .append("btnOpen.addEventListener('click',async function(){btnOpen.disabled=true;show('正在搜索局域网投屏设备…');try{var j=await api('/api/cast/devices?refresh=1');btnOpen.disabled=false;if(!j.ok){show(j.error||'搜索投屏设备失败',true);return}var ds=j.devices||[];devices=ds;fillRenameSel();fillEditSel();fillSwitch();if(!ds.length){devSel.style.display='none';btnStart.style.display='none';show('未发现投屏设备，请确认电视/盒子与手机在同一 Wi-Fi 并已开启投屏接收端；也可点「＋ 手动添加设备」输入 IP 直连',true);return}renderMainOptions('');show('已发现 '+ds.length+' 个设备，选择后点击「开始投屏」'+(isImage?'；图片投屏需 AgentOS 投屏 1.0.6+ 或支持图片的 DLNA 设备':''));}catch(e){btnOpen.disabled=false;show('无法连接内网服务台，请确认手机与电脑在同一局域网',true)}});")
                .append("btnAddManual.addEventListener('click',function(){delRow.style.display='none';manualForm.style.display='flex';show('');manualAddr.focus();});")
                .append("manualCancel.addEventListener('click',function(){manualForm.style.display='none';manualAddr.value='';});")
                .append("function fillRenameSel(prefer){if(!renameSel)return;var want=prefer||renameSel.value||devSel.value||lastUdn();renameSel.innerHTML='';devices.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=(d.favorite?'★ 收藏 · ':'')+(d.originalName||d.name||'未知设备')+(d.ip?' · '+d.ip:'')+(d.manual?' · 手动':'');if(d.udn===want)o.selected=true;renameSel.appendChild(o);});if(want){var ok=false;for(var i=0;i<devices.length;i++){if(devices[i].udn===want){ok=true;break}}if(ok)renameSel.value=want;}syncRenameInput();}")
                .append("function syncRenameInput(){if(!renameSel||!renameInput)return;var udn=renameSel.value,d=null;for(var i=0;i<devices.length;i++){if(devices[i].udn===udn){d=devices[i];break}}renameInput.value=d?(d.alias||''):'';}")
                .append("function fillEditSel(prefer){if(!editSel)return;var ms=devices.filter(function(d){return !!d.manual});var want=prefer||editSel.value;editSel.innerHTML='';ms.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=(d.originalName||d.name||'未知设备')+' · '+(d.addr||d.ip||'');if(d.udn===want)o.selected=true;editSel.appendChild(o);});if(want){for(var i=0;i<ms.length;i++){if(ms[i].udn===want){editSel.value=want;break;}}}syncEditAddr();return ms.length;}")
                .append("function syncEditAddr(){if(!editSel||!editAddr)return;var udn=editSel.value,d=null;for(var i=0;i<devices.length;i++){if(devices[i].udn===udn){d=devices[i];break}}editAddr.value=d?(d.addr||d.ip||''):'';}")
                .append("renameBtn.addEventListener('click',async function(){manualForm.style.display='none';delRow.style.display='none';editRow.style.display='none';show('');try{var j=await api('/api/cast/devices?refresh=1');if(!j.ok){show(j.error||'读取投屏设备失败',true);return}devices=j.devices||[];if(!devices.length){show('未发现投屏设备，可先点「＋ 手动添加设备」输入 IP 直连',true);return}fillRenameSel(devSel.value||lastUdn());renameRow.style.display='flex';renameInput.focus();}catch(e){show('无法连接内网服务台，读取设备失败',true)}});")
                .append("renameSel.addEventListener('change',syncRenameInput);")
                .append("renameCancel.addEventListener('click',function(){renameRow.style.display='none';});")
                .append("function fillFavSel(prefer){if(!favSel)return;var want=prefer||favSel.value||devSel.value||lastUdn();favSel.innerHTML='';devices.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=deviceLabel(d);if(d.udn===want)o.selected=true;favSel.appendChild(o);});if(want){var ok=false;for(var i=0;i<devices.length;i++){if(devices[i].udn===want){ok=true;break}}if(ok)favSel.value=want;}}")
                .append("favBtn.addEventListener('click',async function(){manualForm.style.display='none';delRow.style.display='none';editRow.style.display='none';renameRow.style.display='none';show('');try{var j=await api('/api/cast/devices?refresh=1');if(!j.ok){show(j.error||'读取投屏设备失败',true);return}devices=j.devices||[];if(!devices.length){show('未发现投屏设备，可先点「＋ 手动添加设备」输入 IP 直连',true);return}fillFavSel(devSel.value||lastUdn());favRow.style.display='flex';show('选择设备后点「★ 收藏」置顶，或「取消收藏」恢复原顺序');}catch(e){show('无法连接内网服务台，读取设备失败',true)}});")
                .append("favCancel.addEventListener('click',function(){favRow.style.display='none';show('');});")
                .append("async function doFavorite(flag){var udn=favSel?favSel.value:'';if(!udn){show('请选择要收藏或取消收藏的设备',true);return}favOn.disabled=true;favOff.disabled=true;show(flag?'正在收藏并置顶…':'正在取消收藏…');try{var j=await api('/api/cast/devices/favorite',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'udn='+encodeURIComponent(udn)+'&favorite='+(flag?'1':'0')});if(!j.ok){show(j.error||'收藏操作失败，请稍后重试',true);return}show(j.message||(flag?'已收藏并置顶':'已取消收藏'));await reloadDeviceList(udn,true);fillFavSel(udn);favRow.style.display='flex';}catch(e){show('无法连接内网服务台，收藏操作失败',true);}finally{favOn.disabled=false;favOff.disabled=false;}}")
                .append("favOn.addEventListener('click',function(){doFavorite(true);});")
                .append("favOff.addEventListener('click',function(){doFavorite(false);});")
                .append("renameGo.addEventListener('click',async function(){var udn=renameSel.value;if(!udn){show('请选择要设置别名的设备',true);return}var alias=(renameInput.value||'').trim();renameGo.disabled=true;show('正在保存设备别名…');try{var j=await api('/api/cast/devices/rename',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'udn='+encodeURIComponent(udn)+'&alias='+encodeURIComponent(alias)});renameGo.disabled=false;if(!j.ok){show(j.error||'设置设备别名失败',true);renameInput.focus();return}show(j.message||'已保存别名');renameRow.style.display='none';await reloadDeviceList(udn,true);}catch(e){renameGo.disabled=false;show('无法连接内网服务台，保存别名失败',true)}});")
                .append("editManualBtn.addEventListener('click',async function(){manualForm.style.display='none';delRow.style.display='none';renameRow.style.display='none';show('');try{var j=await api('/api/cast/devices?refresh=1');if(!j.ok){show(j.error||'读取投屏设备失败',true);return}devices=j.devices||[];if(!fillEditSel(devSel.value)){editRow.style.display='none';show('没有手动添加的设备，请先点「＋ 手动添加设备」',true);return}editRow.style.display='flex';editAddr.focus();}catch(e){show('无法连接内网服务台，读取设备失败',true)}});")
                .append("editSel.addEventListener('change',syncEditAddr);")
                .append("editCancel.addEventListener('click',function(){editRow.style.display='none';});")
                .append("editGo.addEventListener('click',async function(){var udn=editSel.value;if(!udn){show('请选择要编辑的手动设备',true);return}var addr=(editAddr.value||'').trim();if(!addr){show('请输入新的设备 IP 或 IP:端口（如 192.168.1.20:49155）',true);editAddr.focus();return}editGo.disabled=true;show('正在探测新地址并更新手动设备…');try{var j=await api('/api/cast/devices/update',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'udn='+encodeURIComponent(udn)+'&addr='+encodeURIComponent(addr)});editGo.disabled=false;if(!j.ok){show(j.error||'更新设备地址失败，已保留原地址',true);editAddr.focus();return}var target=(j.device&&j.device.udn)||udn;show(j.message||'已更新设备地址');editRow.style.display='none';await reloadDeviceList(target,true);}catch(e){editGo.disabled=false;show('无法连接内网服务台，更新设备地址失败',true)}});")
                .append("probeBtn.addEventListener('click',async function(){probeBtn.disabled=true;show('正在检测投屏设备连通性…');try{var j=await api('/api/cast/devices?refresh=1&probe=1');probeBtn.disabled=false;if(!j.ok){show(j.error||'检测投屏设备失败',true);return}devices=j.devices||[];fillRenameSel();fillEditSel();renderMainOptions(devSel.value||lastUdn());fillSwitch();var on=0,off=0,vivoN=0;devices.forEach(function(d){if(d.online)on++;else off++;if(isVivoDevice(d))vivoN++;});show(devices.length?('检测完成：'+on+' 个在线，'+off+' 个离线；列表已按收藏(在线优先)/上次使用/在线/延迟排序'+(vivoN?('；诊断：发现 '+vivoN+' 台 vivo 接收端，若后台收投屏不显示画面，请先允许「后台弹出界面 / 显示在其他应用上层」或「全屏通知」，或打开 AgentOS 投屏'):'')):'未发现投屏设备',!devices.length);}catch(e){probeBtn.disabled=false;show('无法连接内网服务台，检测连通性失败',true)}});")
                .append("manualGo.addEventListener('click',async function(){var addr=(manualAddr.value||'').trim();if(!addr){show('请输入设备 IP 或 IP:端口（如 192.168.1.20:49155）',true);manualAddr.focus();return}manualGo.disabled=true;btnAddManual.disabled=true;show('正在探测 '+addr+' 的 DLNA 设备描述…');try{var j=await api('/api/cast/devices/add',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'addr='+encodeURIComponent(addr)});manualGo.disabled=false;btnAddManual.disabled=false;if(!j.ok){show(j.error||'添加设备失败',true);manualAddr.focus();return}show(j.message||'已添加设备');manualForm.style.display='none';manualAddr.value='';var target=(j.device&&j.device.udn)||lastUdn();await reloadDeviceList(target);if(!activeOwned){devSel.style.display='inline-block';btnStart.style.display='inline-block';}}catch(e){manualGo.disabled=false;btnAddManual.disabled=false;show('无法连接内网服务台，添加设备失败',true)}});")
                .append("btnDelManual.addEventListener('click',async function(){manualForm.style.display='none';show('');try{var j=await api('/api/cast/devices?refresh=1');if(!j.ok){show(j.error||'读取投屏设备失败',true);return}var ms=(j.devices||[]).filter(function(d){return !!d.manual});if(!ms.length){delRow.style.display='none';show('没有手动添加的设备',true);return}devices=j.devices||[];delSel.innerHTML='';ms.forEach(function(d){var o=document.createElement('option');o.value=d.udn;o.textContent=deviceLabel(d);delSel.appendChild(o)});delRow.style.display='flex';}catch(e){show('无法连接内网服务台，读取设备失败',true)}});")
                .append("delCancel.addEventListener('click',function(){delRow.style.display='none';});")
                .append("delGo.addEventListener('click',async function(){var udn=delSel.value;if(!udn){show('请选择要删除的手动设备',true);return}delGo.disabled=true;show('正在删除手动设备…');try{var j=await api('/api/cast/devices/remove',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'udn='+encodeURIComponent(udn)});delGo.disabled=false;if(!j.ok){show(j.error||'删除手动设备失败',true);return}show(j.message||'已删除手动设备');delRow.style.display='none';await reloadDeviceList(lastUdn());}catch(e){delGo.disabled=false;show('无法连接内网服务台，删除设备失败',true)}});")
                .append("btnStart.addEventListener('click',async function(){var udn=devSel.value;if(!udn){show('请先选择投屏设备',true);return}if(activeOwned){show('已有共享文件投屏进行中，请先停止',true);return}btnStart.disabled=true;show('正在启动投屏…');if(isImage){if(!slideHadQuery||!slidePaths.length){slidePaths=[];if(slideSel){for(var si=0;si<slideSel.options.length;si++){if(slideSel.options[si].selected)slidePaths.push(slideSel.options[si].value);}}if(!slidePaths.length)slidePaths=[rel];}var cur0=slidePaths[slideIdx]||slidePaths[0];slideIdx=Math.max(0,slidePaths.indexOf(cur0));slideSec=slideSecSel?((parseInt(slideSecSel.value,10)||5)*1000):5000;slideOrder=slideOrderSel?(slideOrderSel.value||'seq'):'seq';applySlideOrder();try{slidePaused=localStorage.getItem(K_SLIDE_PAUSE)==='1';}catch(e){slidePaused=false;}saveSlideCfg();}else{aqRunning=false;}var startMs=0;localWasPlaying=false;if(!isImage&&localP){if(isFinite(localP.currentTime)&&localP.currentTime>0)startMs=Math.round(localP.currentTime*1000);localWasPlaying=!localP.paused&&localP.currentTime>0;}try{var startRel=isImage?slidePaths[slideIdx]:rel;var md=castMode();var plArr=isImage?slidePaths:(isAudio?aqPaths:plRels());var plIdx=isImage?slideIdx:(isAudio?aqIdx:plCurIdx());var nr=nextRelFor(plArr,plIdx,md);var plStr=plArr.join('\\n');var body='path='+encodeURIComponent(startRel)+'&udn='+encodeURIComponent(udn)+'&startMs='+encodeURIComponent(String(startMs))+'&playlistIndex='+encodeURIComponent(String(plIdx))+'&nextRel='+encodeURIComponent(nr)+(isImage?'':'&playlist='+encodeURIComponent(plStr)+'&mode='+encodeURIComponent(md))+'&subtitle='+encodeURIComponent(subSelVal());var j=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});btnStart.disabled=false;if(!j.ok){localWasPlaying=false;if(isImage){slideRunning=false;updateSlideUI();}show(failText(j,'启动投屏失败'),true);return}saveUdn(udn);if(!isImage&&localP){try{if(!localP.paused)localWasPlaying=true;localP.pause()}catch(e){}}activeOwned=true;lastStatus=null;switchLoaded=false;autoNextBusy=false;handledEndAt=0;var rt=(j.resumedFromMs>0&&!j.startMsIgnored)?(' · 已从 '+fmt(j.resumedFromMs)+(isAudio?' 接着听':' 继续')):'';if(j.startMsIgnored&&j.startMsNote)rt+=' · '+j.startMsNote;if(isImage){slideUdn=udn;slideRunning=true;updateSlideUI();scheduleSlide();}show((isImage?(slidePaths.length>1?('已开始轮播 '+slidePaths.length+' 张图片；每 '+Math.round(slideSec/1000)+' 秒自动切换'+(slidePaused?'（已按上次状态暂停，点「继续轮播」开始）':'')):'已开始投屏图片；若电视黑屏或提示不支持，请升级接收端到 AgentOS 投屏 1.0.6+'):(isAudio&&aqPaths.length?'已开始投屏音频；可在上方点击「投屏音频队列」按队列连播':'已开始投屏，本地预览已暂停'))+rt);ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在投屏到 '+(j.device||'电视')+(j.deviceIp?'（'+j.deviceIp+'）':'')+' · 正在连接…'+rt;progRow.style.display=isImage?'none':'flex';if(!poll)poll=setInterval(pollStatus,1500);setTimeout(pollStatus,600)}catch(e){btnStart.disabled=false;localWasPlaying=false;if(isImage){slideRunning=false;updateSlideUI();}show('无法连接内网服务台，请确认手机与电脑在同一局域网',true)}});")
                .append("function renderSleep(s){if(!sleepInfo)return;var act=!!(s&&s.active&&s.sleepTimerActive);if(act){var eoi=!!(s.sleepEndOfItem||s.sleepMode==='end_of_item');if(eoi){sleepInfo.textContent=s.sleepStatusText||'本集播完将自动停止';sleepCancel.textContent='取消本集播完停止';sleepCancel.style.display='inline-block';if(!sleepBusy&&!sleepCustomOpen&&sleepSel.value!=='end_of_item'){sleepSel.value='end_of_item';sleepCustom.style.display='none';sleepSet.style.display='none';}}else{sleepCancel.textContent='取消定时';sleepInfo.textContent=s.sleepStatusText||('将在 '+(s.sleepStopAt||'')+' 停止 · 剩余 '+(s.sleepRemaining||'00:00'));sleepCancel.style.display='inline-block';var m=Number(s.sleepMinutes||0);if(!sleepBusy&&!sleepCustomOpen&&m>0&&m!==Number(sleepSel.value)){var has=false;for(var i=0;i<sleepSel.options.length;i++){if(Number(sleepSel.options[i].value)===m){has=true;break;}}sleepSel.value=has?String(m):'-1';if(!has){sleepCustom.value=String(m);sleepCustom.style.display='inline-block';sleepSet.style.display='inline-block';}else{sleepCustom.style.display='none';sleepSet.style.display='none';}}}}else{sleepInfo.textContent='';sleepCancel.textContent='取消定时';sleepCancel.style.display='none';if(!sleepBusy&&!sleepCustomOpen){sleepCustom.style.display='none';sleepSet.style.display='none';sleepSel.value='0';}}}")
                .append("async function castSleepCall(action,minutes,mode){if(sleepBusy)return;sleepBusy=true;var body='action='+encodeURIComponent(action)+(minutes!==null&&minutes!==undefined?('&minutes='+encodeURIComponent(String(minutes))):'')+(mode?('&mode='+encodeURIComponent(String(mode))):'');try{var j=await api('/api/cast/sleep',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});sleepBusy=false;if(!j||!j.ok){show((j&&j.error)||'定时停止操作失败，请稍后重试',true);renderSleep(lastStatus||{});return;}show(j.message||(j.active?'已设置定时停止':'已取消定时停止'));renderSleep(j);if(typeof pollStatus==='function')pollStatus();}catch(e){sleepBusy=false;show('无法连接内网服务台，定时停止操作失败',true);renderSleep(lastStatus||{});}}")
                .append("function applySleepSelect(){if(!sleepSel)return;var v=sleepSel.value;if(v==='0'){sleepCustomOpen=false;castSleepCall('cancel',null,'');return;}if(v==='end_of_item'){sleepCustomOpen=false;sleepCustom.style.display='none';sleepSet.style.display='none';castSleepCall('set',null,'end_of_item');return;}if(v==='-1'){sleepCustomOpen=true;sleepCustom.style.display='inline-block';sleepSet.style.display='inline-block';sleepCustom.focus();return;}sleepCustomOpen=false;sleepCustom.style.display='none';sleepSet.style.display='none';castSleepCall('set',v,'duration');}")
                .append("async function submitSleepCustom(){var raw=String(sleepCustom.value||'').trim();if(raw===''){show('请输入定时分钟数（1–180 分钟）',true);return;}if(!/^[0-9]+$/.test(raw)){show('定时分钟请输入数字（1–180 分钟）',true);return;}if(raw.length>4||Number(raw)<1||Number(raw)>180){show('定时分钟数需在 1–180 分钟之间',true);return;}var n=Number(raw);sleepCustomOpen=false;sleepCustom.style.display='none';sleepSet.style.display='none';await castSleepCall('set',n);}")
                .append("if(sleepSel)sleepSel.addEventListener('change',applySleepSelect);if(sleepSet)sleepSet.addEventListener('click',submitSleepCustom);if(sleepCancel)sleepCancel.addEventListener('click',function(){sleepCustomOpen=false;castSleepCall('cancel',null);});if(sleepCustom)sleepCustom.addEventListener('keydown',function(ev){if(ev.key==='Enter'){ev.preventDefault();submitSleepCustom();}});")
                .append("btnStop.addEventListener('click',async function(){if(btnStop.disabled)return;btnStop.disabled=true;show('正在停止投屏…');try{try{var pre=await api('/api/cast/status');if(pre&&pre.ok&&pre.active){lastStatus=pre;}}catch(e){}var j=await api('/api/cast/stop',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});if(j.ok){resetPanel();restoreLocal();show('已停止投屏，本地预览已恢复')}else{show(j.error||'停止投屏失败',true);setTimeout(pollStatus,300)}}catch(e){show('无法连接内网服务台，停止失败',true)}btnStop.disabled=false;});")
                .append("btnPause.addEventListener('click',async function(){if(!lastStatus||btnPause.disabled)return;var doPause=!lastStatus.paused;btnPause.disabled=true;show(doPause?'正在暂停投屏…':'正在继续投屏…');await control(doPause?'pause':'resume','',doPause?'已暂停电视播放':'已继续电视播放');btnPause.disabled=false;});")
                .append("if(seek){seek.addEventListener('input',function(){if(seek.disabled)return;seekHold=true;seekPreview(Number(seek.value));queueSeek(seek.value,false)});seek.addEventListener('change',function(){if(seek.disabled)return;seekHold=true;seekPreview(Number(seek.value));queueSeek(seek.value,true);if(seekResetTimer)clearTimeout(seekResetTimer);seekResetTimer=setTimeout(function(){seekHold=false;seekResetTimer=null;pollStatus()},900)});}")
                .append("if(btnBack30)btnBack30.addEventListener('click',function(){skipSeek(-30000);});if(btnBack10)btnBack10.addEventListener('click',function(){skipSeek(-10000);});if(btnFwd10)btnFwd10.addEventListener('click',function(){skipSeek(10000);});if(btnFwd30)btnFwd30.addEventListener('click',function(){skipSeek(30000);});")
                .append("async function castVolume(action,params,okText){var body='action='+encodeURIComponent(action)+(params?('&'+params):'');try{var j=await api('/api/cast/volume',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});if(!j.ok){show(j.error||'远程音量操作失败',true);setTimeout(pollStatus,300);return null}if(okText)show(okText);else if(j.message)show(j.message);if(j.status)screenState(j.status);return j;}catch(e){show('无法连接内网服务台，远程音量操作失败',true);return null;}}")
                .append("async function adjustVol(d){if(volBusy)return;volBusy=true;try{var g=await api('/api/cast/volume?action=get');if(!g||!g.ok){show((g&&g.error)||'读取电视音量失败',true);setTimeout(pollStatus,300);return;}var st=g.status||lastStatus||{};if(st.volumeError||st.canVolume===false){show(st.volumeError||'该设备不支持远程音量控制',true);return;}var cur=(st.volumeKnown&&Number(st.volume)>=0)?Number(st.volume):-1;if(cur<0){show('读取电视音量失败：设备未返回当前音量，无法加减',true);return;}var nv=Math.max(0,Math.min(100,cur+d));if(nv===cur){show(d<0?'已是最低音量（0）':'已是最高音量（100）');return;}var r=await castVolume('set','volume='+encodeURIComponent(String(nv)),'电视音量 '+nv);if(r&&r.status)screenState(r.status);}finally{volBusy=false;}}")
                .append("btnVolDown.addEventListener('click',function(){if(btnVolDown.disabled)return;adjustVol(-5);});")
                .append("btnVolUp.addEventListener('click',function(){if(btnVolUp.disabled)return;adjustVol(5);});")
                .append("btnMute.addEventListener('click',function(){if(btnMute.disabled)return;if(volBusy)return;volBusy=true;var to=(lastStatus&&lastStatus.muted)?'0':'1';castVolume('mute','muted='+to,to==='1'?'已静音电视':'已取消电视静音').then(function(j){if(j&&j.status)screenState(j.status);volBusy=false;}).catch(function(){volBusy=false;});});")
                .append("if(volRange){volRange.addEventListener('input',function(){if(volRange.disabled)return;volHold=true;volLabel.textContent='音量 '+volRange.value+'%';});volRange.addEventListener('change',function(){if(volRange.disabled)return;var nv=Math.max(0,Math.min(100,parseInt(volRange.value,10)||0));volHold=true;volLabel.textContent='音量 '+nv+'%';if(volBusy){volHold=false;return;}volBusy=true;castVolume('set','volume='+encodeURIComponent(String(nv)),'电视音量 '+nv).then(function(j){if(j&&j.status)screenState(j.status);}).catch(function(){}).then(function(){volBusy=false;volHold=false;setTimeout(pollStatus,250);});});}")
                .append("switchSel.addEventListener('change',function(){switchGo.disabled=!switchSel.value||switchSel.value===currentUdn();});")
                .append("switchGo.addEventListener('click',async function(){if(switching)return;var udn=switchSel.value;if(!udn){show('请选择要切换到的设备',true);return}if(udn===currentUdn()){show('当前已投屏到该设备',true);return}var prev=lastStatus||{};var pos=(!isImage&&(prev.posMs>0||prev.positionMs>0))?Math.round(prev.posMs||prev.positionMs||0):0;var target=null;for(var i=0;i<devices.length;i++){if(devices[i].udn===udn){target=devices[i];break}}switching=true;switchGo.disabled=true;btnStop.disabled=true;btnPause.disabled=true;show('正在切换到 '+(target&&target.name?target.name:'新设备')+'…');try{var j1=await api('/api/cast/stop',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:''});if(!j1.ok){switching=false;switchGo.disabled=false;btnStop.disabled=false;btnPause.disabled=false;show(j1.error||'停止当前投屏失败',true);pollStatus();return}var md2=castMode();var plArr2=isImage?slidePaths:(isAudio?aqPaths:plRels());var plIdx2=isImage?slideIdx:(isAudio?aqIdx:plCurIdx());var nr=nextRelFor(plArr2,plIdx2,md2);var body='path='+encodeURIComponent(activePath())+'&udn='+encodeURIComponent(udn)+'&startMs='+encodeURIComponent(String(pos))+'&playlistIndex='+encodeURIComponent(String(plIdx2))+'&nextRel='+encodeURIComponent(nr)+(isImage?'':'&playlist='+encodeURIComponent(plArr2.join('\\n'))+'&mode='+encodeURIComponent(md2))+'&subtitle='+encodeURIComponent(subSelVal());var j2=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});if(!j2.ok){switching=false;btnStop.disabled=false;btnPause.disabled=false;activeOwned=false;show(failText(j2,'切换设备失败'),true);restoreLocal();pollStatus();return}saveUdn(udn);activeOwned=true;switching=false;switchLoaded=false;btnStop.disabled=false;btnPause.disabled=false;show('已切换到 '+(j2.device||'新设备')+(isImage?'':'，从 '+fmt(pos)+' 继续播放'));if(!poll)poll=setInterval(pollStatus,1500);pollStatus();}catch(e){switching=false;btnStop.disabled=false;btnPause.disabled=false;show('无法连接内网服务台，切换设备失败',true);pollStatus()}});")
                .append("if(btnSlidePrev)btnSlidePrev.addEventListener('click',function(){if(!slideRunning||slidePaths.length<2||slideBusy)return;slideStep(-1);});")
                .append("if(btnSlideNext)btnSlideNext.addEventListener('click',function(){if(!slideRunning||slidePaths.length<2||slideBusy)return;slideStep(1);});")
                .append("if(btnSlidePause)btnSlidePause.addEventListener('click',function(){if(!slideRunning||slidePaths.length<2)return;slidePaused=!slidePaused;saveSlidePaused();if(slidePaused)clearSlideTimer();updateSlideUI();show(slidePaused?'已暂停图片轮播':'已继续图片轮播');if(!slidePaused)scheduleSlide();});")
                .append("if(localP){localP.addEventListener('play',function(){if(activeOwned){try{localP.pause()}catch(e){}show('投屏中已暂停本地视频；停止投屏后可继续本地播放',true)}});}")
                .append("document.addEventListener('keydown',function(ev){if(!activeOwned)return;var t=ev.target;if(t&&(t.tagName==='INPUT'||t.tagName==='SELECT'||t.tagName==='TEXTAREA'||t.tagName==='BUTTON'))return;var k=ev.key;if(k===' '||k==='k'||k==='K'){ev.preventDefault();ev.stopImmediatePropagation();if(!isImage&&btnPause&&btnPause.style.display!=='none')btnPause.click();}else if(k==='ArrowLeft'||k==='ArrowRight'||k==='j'||k==='J'||k==='l'||k==='L'){ev.preventDefault();ev.stopImmediatePropagation();}},true);")
                .append("var qAuto=false,qUdn='';try{var qp=new URLSearchParams(location.search);qAuto=qp.get('castAuto')==='1';qUdn=qp.get('castUdn')||'';}catch(e){}")
                .append("function cleanAutoParams(){try{var u=new URL(location.href);u.searchParams.delete('castAuto');u.searchParams.delete('castUdn');history.replaceState(null,'',u.pathname+u.search+u.hash);}catch(e){}}")
                .append("async function autoStartIfNeeded(){if(!qAuto||!qUdn||isImage||autoStartDone)return;autoStartDone=true;try{var st=await api('/api/cast/status');if(st&&st.ok&&(st.owned||st.active)){cleanAutoParams();screenState(st);return;}show('正在自动连播下一项…');var idx=plCurIdx();var subNext=subSelVal();if(subNext!=='auto'&&subNext!=='none')subNext='none';var body='path='+encodeURIComponent(rel)+'&udn='+encodeURIComponent(qUdn)+'&startMs=0&playlistIndex='+encodeURIComponent(String(idx))+'&subtitle='+encodeURIComponent(subNext);var j=await api('/api/cast/start',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body});cleanAutoParams();if(!j.ok){autoStartDone=false;show(failText(j,'自动连播启动失败'),true);return;}saveUdn(qUdn);if(!isImage&&localP){try{localP.pause()}catch(e){}}activeOwned=true;lastStatus=null;switchLoaded=false;autoNextBusy=false;show('已自动连播下一项：'+(j.filename||rel));ctl.style.display='block';stateBox.style.display='block';stateBox.textContent='正在投屏到 '+(j.device||'电视')+(j.deviceIp?'（'+j.deviceIp+'）':'')+' · 正在连接…';progRow.style.display=isImage?'none':'flex';if(!poll)poll=setInterval(pollStatus,1500);setTimeout(pollStatus,600);}catch(e){autoStartDone=false;cleanAutoParams();show('自动连播启动失败，请手动重试',true);}}")
                .append("if(qAuto&&qUdn&&!isImage){autoStartIfNeeded();}else{pollStatus();}})();</script>");
        return sb.toString();
    }

    private static void sendFile(OutputStream out, String method, java.io.File f, String rel, boolean inline, String rangeHdr) throws IOException {
        long size = f.length();
        String name = f.getName();
        String enc = urlEnc(name);
        String mime = inline ? inlineMime(name) : null;
        boolean showInline = mime != null;
        boolean partial = false, unsatisfiable = false;
        long start = 0, end = size - 1;
        String range = rangeHdr == null ? "" : rangeHdr.trim();
        if (!range.isEmpty() && range.toLowerCase(Locale.ROOT).startsWith("bytes=")) {
            if (size <= 0) {
                unsatisfiable = true;
            } else {
                String spec = range.substring(6).trim();
                if (!spec.contains(",")) {
                    int dash = spec.indexOf('-');
                    if (dash < 0) {
                        unsatisfiable = true;
                    } else {
                        String a = spec.substring(0, dash).trim();
                        String b = spec.substring(dash + 1).trim();
                        try {
                            if (a.isEmpty()) {
                                if (b.isEmpty()) {
                                    unsatisfiable = true;
                                } else {
                                    long suffix = Long.parseLong(b);
                                    if (suffix <= 0) {
                                        unsatisfiable = true;
                                    } else {
                                        start = Math.max(0, size - suffix);
                                        end = size - 1;
                                        partial = true;
                                    }
                                }
                            } else {
                                start = Long.parseLong(a);
                                end = b.isEmpty() ? size - 1 : Long.parseLong(b);
                                if (start < 0 || start >= size || end < start) {
                                    unsatisfiable = true;
                                } else {
                                    if (end >= size) end = size - 1;
                                    partial = true;
                                }
                            }
                        } catch (NumberFormatException e) {
                            unsatisfiable = true;
                        }
                    }
                }
            }
        }
        if (unsatisfiable) {
            String h416 = "HTTP/1.1 416 Range Not Satisfiable\r\nAccept-Ranges: bytes\r\nContent-Range: bytes */" + size
                    + "\r\nContent-Length: 0\r\nX-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n";
            out.write(h416.getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            return;
        }
        long len = partial ? (end - start + 1) : size;
        StringBuilder h = new StringBuilder(288);
        h.append(partial ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n");
        h.append("Content-Type: ").append(showInline ? mime : "application/octet-stream").append("\r\n");
        h.append("Content-Length: ").append(len).append("\r\n");
        h.append("Accept-Ranges: bytes\r\n");
        if (partial) {
            h.append("Content-Range: bytes ").append(start).append("-").append(end).append("/").append(size).append("\r\n");
        }
        h.append("Content-Disposition: ").append(showInline ? "inline" : "attachment")
                .append("; filename=\"download\"; filename*=UTF-8''").append(enc).append("\r\n");
        h.append("X-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");
        out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
        if ("HEAD".equals(method)) {
            out.flush();
            return;
        }
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            raf.seek(start);
            byte[] buf = new byte[64 * 1024];
            long left = len;
            while (left > 0) {
                int n = raf.read(buf, 0, (int) Math.min(buf.length, left));
                if (n <= 0) break;
                out.write(buf, 0, n);
                left -= n;
            }
            out.flush();
        }
    }

    /** 3.5.33：多文件 multipart 批量上传；单文件限 32 MB，整批限 64 MB，重名自动加序号 */
    /** 3.5.55：大文件分片上传，单片最大 8 MB，单文件最大 1 GB（最多 512 片），校验偏移/会话后顺序追加，末片落盘自动编号 */
    private static void handleUploadChunk(InputStream in, OutputStream out, Host h,
                                          Map<String, String> hd, String query) throws IOException {
        long contentLen;
        try {
            contentLen = Long.parseLong(hd.getOrDefault("content-length", "-1"));
        } catch (Throwable e) {
            contentLen = -1;
        }
        if (contentLen <= 0) {
            sendJsonError(out, 411, "Length Required", "缺少 Content-Length");
            return;
        }
        if (contentLen > MAX_CHUNK_SIZE) {
            // 先按上限排空请求体，避免服务端提前响应关闭连接触发客户端 RST
            if (contentLen <= 16L * 1024 * 1024) {
                byte[] junk = new byte[65536];
                long left = contentLen;
                while (left > 0) {
                    int n = in.read(junk, 0, (int) Math.min(junk.length, left));
                    if (n < 0) break;
                    left -= n;
                }
            }
            sendJsonError(out, 413, "Payload Too Large", "单个分片最大 8 MB");
            return;
        }
        byte[] chunk = new byte[(int) contentLen];
        int got = 0;
        while (got < chunk.length) {
            int n = in.read(chunk, got, chunk.length - got);
            if (n < 0) break;
            got += n;
        }
        if (got != chunk.length) {
            sendJsonError(out, 400, "Bad Request", "分片上传中断");
            return;
        }
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendJsonError(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String dirRel = cleanRel(q.get("dir"));
        if (isTrashRel(dirRel)) {
            sendJsonError(out, 403, "Forbidden", "上传目录不允许");
            return;
        }
        java.io.File targetDir = safeResolve(root, dirRel);
        if (targetDir == null) {
            sendJsonError(out, 403, "Forbidden", "上传目录不允许");
            return;
        }
        if (!targetDir.isDirectory()) {
            sendJsonError(out, 404, "Not Found", "上传目录不存在");
            return;
        }
        String uid = q.get("upload") == null ? "" : q.get("upload").trim();
        if (!uid.matches("[a-z0-9]{12,48}")) {
            sendJsonError(out, 400, "Bad Request", "上传标识不合法");
            return;
        }
        String rawName = q.get("name");
        if (rawName == null || rawName.trim().isEmpty()) {
            sendJsonError(out, 400, "Bad Request", "文件名不能为空");
            return;
        }
        String cleanName = sanitizeName(rawName);
        long totalL = parseLongParam(q.get("total"));
        long indexL = parseLongParam(q.get("index"));
        long offsetL = parseLongParam(q.get("offset"));
        long totalSizeL = parseLongParam(q.get("totalSize"));
        if (totalL < 1 || totalL > MAX_CHUNK_COUNT) {
            sendJsonError(out, 400, "Bad Request", "分片总数不合法（1-" + MAX_CHUNK_COUNT + "）");
            return;
        }
        if (totalSizeL <= 0) {
            sendJsonError(out, 400, "Bad Request", "文件总大小不合法");
            return;
        }
        if (totalSizeL > MAX_CHUNK_UPLOAD) {
            sendJsonError(out, 413, "Payload Too Large", "单文件最大支持 1 GB");
            return;
        }
        if (indexL < 0 || indexL >= totalL) {
            sendJsonError(out, 400, "Bad Request", "分片序号不合法");
            return;
        }
        if (offsetL < 0) {
            sendJsonError(out, 400, "Bad Request", "分片偏移量不合法");
            return;
        }
        int total = (int) totalL;
        int index = (int) indexL;
        long offset = offsetL;
        long totalSize = totalSizeL;
        java.io.File upRoot = new java.io.File(root, UPLOAD_DIR);
        if (!upRoot.isDirectory() && !upRoot.mkdirs()) {
            sendJsonError(out, 500, "Internal Error", "无法创建分片临时目录");
            return;
        }
        java.io.File part = new java.io.File(upRoot, uid + ".part");
        java.io.File meta = new java.io.File(upRoot, uid + ".meta");
        if (index == 0) {
            pruneStaleUploads(upRoot);
            if (offset != 0) {
                sendJsonError(out, 400, "Bad Request", "首片偏移量必须为 0");
                return;
            }
            if (part.exists() || meta.exists()) {
                sendJsonError(out, 409, "Conflict", "上传会话已存在，请重试");
                return;
            }
            try {
                String encodedDir = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(dirRel.getBytes(StandardCharsets.UTF_8));
                String metaText = encodedDir + "\n" + cleanName + "\n" + total + "\n" + totalSize + "\n";
                try (java.io.FileOutputStream mo = new java.io.FileOutputStream(meta)) {
                    mo.write(metaText.getBytes(StandardCharsets.UTF_8));
                }
                if (!part.createNewFile()) throw new IOException("create part failed");
            } catch (Throwable t) {
                part.delete(); meta.delete();
                sendJsonError(out, 500, "Internal Error", "无法创建上传会话");
                return;
            }
        } else {
            if (!meta.isFile() || !part.isFile()) {
                sendJsonError(out, 409, "Conflict", "上传会话不存在或已结束，请重试");
                return;
            }
            String metaDir = null;
            String[] lines;
            try {
                lines = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8).split("\n", -1);
                if (lines.length >= 4) metaDir = new String(java.util.Base64.getUrlDecoder().decode(lines[0]), StandardCharsets.UTF_8);
            } catch (Throwable t) {
                deleteUploadSession(part, meta);
                sendJsonError(out, 409, "Conflict", "上传会话已损坏，请重试");
                return;
            }
            boolean same = lines != null && lines.length >= 4 && dirRel.equals(metaDir) && cleanName.equals(lines[1])
                    && String.valueOf(total).equals(lines[2]) && String.valueOf(totalSize).equals(lines[3]);
            if (!same) {
                sendJsonError(out, 409, "Conflict", "上传会话参数不一致，请重试");
                return;
            }
            if (offset != part.length()) {
                sendJsonError(out, 409, "Conflict", "分片偏移不一致，请重试");
                return;
            }
        }
        try (java.io.FileOutputStream fo = new java.io.FileOutputStream(part, true)) {
            fo.write(chunk);
        } catch (Throwable t) {
            if (index == 0) deleteUploadSession(part, meta);
            sendJsonError(out, 500, "Internal Error", "保存分片失败，请重试");
            return;
        }
        long nowLen = part.length();
        if (nowLen > totalSize) {
            deleteUploadSession(part, meta);
            sendJsonError(out, 400, "Bad Request", "分片大小超过声明的文件总大小，上传已取消");
            return;
        }
        if (index < total - 1) {
            sendJson(out, 200, "OK", "{\"ok\":true,\"received\":" + nowLen + ",\"next\":" + (index + 1) + "}");
            return;
        }
        if (nowLen != totalSize) {
            deleteUploadSession(part, meta);
            sendJsonError(out, 400, "Bad Request", "分片大小与总大小不一致，上传已取消");
            return;
        }
        java.io.File td = safeResolve(root, dirRel);
        if (td == null || !td.isDirectory()) {
            deleteUploadSession(part, meta);
            sendJsonError(out, 404, "Not Found", "上传目录不存在");
            return;
        }
        java.io.File dst = new java.io.File(td, cleanName);
        if (dst.exists()) {
            String base = cleanName;
            String ext = "";
            int dot = cleanName.lastIndexOf('.');
            if (dot > 0) { base = cleanName.substring(0, dot); ext = cleanName.substring(dot); }
            for (int i = 1; i < 1000; i++) {
                dst = new java.io.File(td, base + "-" + i + ext);
                if (!dst.exists()) break;
            }
        }
        if (!part.renameTo(dst)) {
            deleteUploadSession(part, meta);
            sendJsonError(out, 500, "Internal Error", "保存文件失败，请重试");
            return;
        }
        dst.setReadable(true, false);
        meta.delete();
        sendJson(out, 200, "OK", "{\"ok\":true,\"name\":\"" + jsonEsc(dst.getName()) + "\",\"size\":" + dst.length() + "}");
    }

    /** 3.5.55：取消分片上传并清理临时分片/元数据（幂等） */
    private static void handleUploadAbort(InputStream in, OutputStream out, Host h, Map<String, String> hd) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendJsonError(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> form = readForm(in, hd, 64 * 1024);
        String uid = form.get("upload") == null ? "" : form.get("upload").trim();
        if (!uid.matches("[a-z0-9]{12,48}")) {
            sendJsonError(out, 400, "Bad Request", "上传标识不合法");
            return;
        }
        java.io.File upRoot = new java.io.File(root, UPLOAD_DIR);
        java.io.File part = new java.io.File(upRoot, uid + ".part");
        java.io.File meta = new java.io.File(upRoot, uid + ".meta");
        boolean removed = part.delete() | meta.delete();
        sendJson(out, 200, "OK", "{\"ok\":true,\"removed\":" + removed + "}");
    }

    /** 3.5.56：查询分片上传会话断点（只读，返回服务端已接收字节数） */
    private static void handleUploadStatus(OutputStream out, Host h, String query) throws IOException {
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendJsonError(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        Map<String, String> q = parseUrlEncoded(query);
        String uid = q.get("upload") == null ? "" : q.get("upload").trim();
        if (!uid.matches("[a-z0-9]{12,48}")) {
            sendJsonError(out, 400, "Bad Request", "上传标识不合法");
            return;
        }
        java.io.File upRoot = new java.io.File(root, UPLOAD_DIR);
        java.io.File part = new java.io.File(upRoot, uid + ".part");
        java.io.File meta = new java.io.File(upRoot, uid + ".meta");
        if (!upRoot.isDirectory()) {
            sendJson(out, 200, "OK", "{\"ok\":true,\"exists\":false,\"received\":0}");
            return;
        }
        pruneStaleUploads(upRoot);
        if (!part.isFile() || !meta.isFile()) {
            if (part.exists() || meta.exists()) deleteUploadSession(part, meta);
            sendJson(out, 200, "OK", "{\"ok\":true,\"exists\":false,\"received\":0}");
            return;
        }
        try {
            String[] lines = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8).split("\n", -1);
            if (lines.length < 4) throw new IOException("meta");
            String metaDir = new String(java.util.Base64.getUrlDecoder().decode(lines[0]), StandardCharsets.UTF_8);
            java.io.File dirF = safeResolve(root, metaDir);
            if (dirF == null || !dirF.isDirectory()) throw new IOException("dir");
            String metaName = lines[1];
            int metaTotal = Integer.parseInt(lines[2]);
            long metaSize = Long.parseLong(lines[3]);
            if (metaName == null || metaName.isEmpty() || metaTotal < 1 || metaTotal > MAX_CHUNK_COUNT
                    || metaSize <= 0 || metaSize > MAX_CHUNK_UPLOAD) throw new IOException("meta");
            long received = part.length();
            if (received > metaSize || received == metaSize) throw new IOException("size");
            sendJson(out, 200, "OK", "{\"ok\":true,\"exists\":true,\"received\":" + received
                    + ",\"totalSize\":" + metaSize + ",\"total\":" + metaTotal
                    + ",\"name\":\"" + jsonEsc(metaName) + "\"}");
        } catch (Throwable t) {
            deleteUploadSession(part, meta);
            sendJson(out, 200, "OK", "{\"ok\":true,\"exists\":false,\"received\":0}");
        }
    }

    private static void pruneStaleUploads(java.io.File upRoot) {
        try {
            java.io.File[] kids = upRoot.listFiles();
            if (kids == null) return;
            long cutoff = System.currentTimeMillis() - 24L * 3600 * 1000;
            for (java.io.File k : kids) {
                if (k.isFile() && k.lastModified() > 0 && k.lastModified() < cutoff) k.delete();
            }
        } catch (Throwable ignored) {}
    }

    private static void deleteUploadSession(java.io.File part, java.io.File meta) {
        try { part.delete(); } catch (Throwable ignored) {}
        try { meta.delete(); } catch (Throwable ignored) {}
    }

    private static long parseLongParam(String s) {
        try {
            if (s == null || s.trim().isEmpty()) return -1;
            return Long.parseLong(s.trim());
        } catch (Throwable e) {
            return -1;
        }
    }

    private static void handleUpload(InputStream in, OutputStream out, Host h, Map<String, String> hd, String query) throws IOException {
        long len;
        try {
            len = Long.parseLong(hd.getOrDefault("content-length", "-1"));
        } catch (Throwable e) {
            len = -1;
        }
        if (len <= 0) {
            sendText(out, 411, "Length Required", "缺少 Content-Length");
            return;
        }
        if (len > MAX_BATCH_UPLOAD) {
            sendText(out, 413, "Payload Too Large", "一次批量上传总大小最大 64 MB，单个文件最大 32 MB；更大的文件请使用上传区的「分片上传大文件」（单文件最大 1 GB）");
            return;
        }
        String ct = hd.getOrDefault("content-type", "");
        String boundary = null;
        Matcher bm = Pattern.compile("boundary=\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE).matcher(ct);
        if (bm.find()) boundary = bm.group(1);
        if (boundary == null || boundary.isEmpty()) {
            sendText(out, 400, "Bad Request", "需要 multipart/form-data 上传");
            return;
        }
        byte[] body = new byte[(int) len];
        int got = 0;
        while (got < body.length) {
            int n = in.read(body, got, body.length - got);
            if (n < 0) break;
            got += n;
        }
        if (got != body.length) {
            sendText(out, 400, "Bad Request", "上传中断");
            return;
        }
        java.io.File root = shareRoot(h);
        if (root == null) {
            sendText(out, 500, "Internal Error", "共享目录不可用");
            return;
        }
        String dirRel = cleanRel(parseUrlEncoded(query).get("dir"));
        java.io.File targetDir = safeResolve(root, dirRel);
        if (targetDir == null) {
            sendText(out, 403, "Forbidden", "上传目录不允许");
            return;
        }
        if (!targetDir.isDirectory()) {
            sendText(out, 404, "Not Found", "上传目录不存在");
            return;
        }
        byte[] delim = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        byte[] sep = ("\r\n--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        byte[] headEndMark = "\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
        List<String> saved = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        int pos = indexOf(body, delim, 0);
        if (pos < 0) {
            sendText(out, 400, "Bad Request", "multipart 格式不对");
            return;
        }
        boolean sawPart = false;
        while (pos >= 0) {
            int p = pos + delim.length;
            if (p + 1 < body.length && body[p] == '-' && body[p + 1] == '-') break;
            if (p + 1 < body.length && body[p] == '\r' && body[p + 1] == '\n') p += 2;
            else if (p < body.length && body[p] == '\n') p += 1;
            int hdrEnd = indexOf(body, headEndMark, p);
            if (hdrEnd < 0 || hdrEnd - p > 8192) {
                if (saved.isEmpty() && skipped.isEmpty()) {
                    sendText(out, 400, "Bad Request", "multipart 头不完整");
                    return;
                }
                break;
            }
            String ph = new String(body, p, hdrEnd - p, StandardCharsets.UTF_8);
            String name = null;
            Matcher fm = Pattern.compile("filename=\"([^\"]*)\"").matcher(ph);
            if (fm.find()) name = fm.group(1);
            if (name == null || name.isEmpty()) {
                Matcher fm2 = Pattern.compile("filename\\*=UTF-8''([^\\r\\n;]+)", Pattern.CASE_INSENSITIVE).matcher(ph);
                if (fm2.find()) {
                    try { name = URLDecoder.decode(fm2.group(1), "UTF-8"); } catch (Throwable ignored) {}
                }
            }
            int dataStart = hdrEnd + 4;
            int next = indexOf(body, sep, dataStart);
            int dataEnd = next >= 0 ? next : body.length;
            if (name != null && !name.isEmpty()) {
                sawPart = true;
                if (dataEnd - dataStart > MAX_UPLOAD) {
                    skipped.add(name + "（超过 32 MB）");
                } else {
                    String clean = sanitizeName(name);
                    java.io.File dst = new java.io.File(targetDir, clean);
                    if (dst.exists()) {
                        String base = clean;
                        String ext = "";
                        int dot = clean.lastIndexOf('.');
                        if (dot > 0) { base = clean.substring(0, dot); ext = clean.substring(dot); }
                        for (int i = 1; i < 1000; i++) {
                            dst = new java.io.File(targetDir, base + "-" + i + ext);
                            if (!dst.exists()) break;
                        }
                    }
                    try (OutputStream fo = new java.io.FileOutputStream(dst)) {
                        fo.write(body, dataStart, dataEnd - dataStart);
                        dst.setReadable(true, false);
                        saved.add(dst.getName());
                    } catch (Throwable t) {
                        skipped.add(name + "（保存失败）");
                    }
                }
            }
            if (next < 0) break;
            pos = next + 2;
        }
        if (!sawPart) {
            sendText(out, 400, "Bad Request", "没找到上传的文件");
            return;
        }
        if (saved.isEmpty() && skipped.isEmpty()) {
            sendText(out, 400, "Bad Request", "没找到上传的文件");
            return;
        }
        String loc = dirUrl(dirRel) + "?up=" + saved.size();
        if (!skipped.isEmpty()) {
            loc += "&skip=" + urlEnc(String.join("、", skipped));
        }
        sendRedirect(out, loc);
    }

    private static String sanitizeName(String raw) {
        String s = raw == null ? "" : raw;
        int slash = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (slash >= 0) s = s.substring(slash + 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && sb.length() < 120; i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7f) continue;
            if (c == '/' || c == '\\' || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|') continue;
            sb.append(c);
        }
        String out = sb.toString().trim();
        while (out.startsWith(".")) out = out.substring(1);
        if (out.isEmpty()) out = "upload.bin";
        if (out.length() > 120) out = out.substring(0, 120);
        return out;
    }

    private static int indexOf(byte[] hay, byte[] needle, int from) {
        if (needle.length == 0 || hay == null) return -1;
        outer:
        for (int i = Math.max(0, from); i <= hay.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }

    // ---------------- 响应工具 ----------------

    private static void send(OutputStream out, int code, String status, String contentType,
                             byte[] body, String extraHeaders) throws IOException {
        StringBuilder h = new StringBuilder(256);
        h.append("HTTP/1.1 ").append(code).append(' ').append(status).append("\r\n");
        h.append("Content-Type: ").append(contentType).append("\r\n");
        h.append("Content-Length: ").append(body == null ? 0 : body.length).append("\r\n");
        h.append("X-Content-Type-Options: nosniff\r\n");
        h.append("Cache-Control: no-store\r\n");
        if (extraHeaders != null) h.append(extraHeaders);
        h.append("Connection: close\r\n\r\n");
        out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (body != null && body.length > 0) out.write(body);
        out.flush();
    }

    private static void sendText(OutputStream out, int code, String status, String msg) throws IOException {
        String html = "<!doctype html><meta charset=\"utf-8\"><body style=\"font-family:system-ui;padding:28px;background:#f5f6f8\">"
                + "<h2>" + esc(status) + "</h2><p>" + esc(msg) + "</p><p><a href=\"/\">返回内网服务台</a></p></body>";
        send(out, code, status, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8), "");
    }

    private static void sendJson(OutputStream out, int code, String status, String json) throws IOException {
        send(out, code, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8), "");
    }

    private static void sendJsonError(OutputStream out, int code, String status, String msg) throws IOException {
        sendJson(out, code, status, "{\"ok\":false,\"error\":\"" + jsonEsc(msg) + "\"}");
    }

    private static String jsonEsc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.toString();
    }

    private static void sendRedirect(OutputStream out, String location) throws IOException {
        send(out, 303, "See Other", "text/html; charset=utf-8", new byte[0],
                "Location: " + location + "\r\n");
    }

    private static String humanSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", n / 1024.0);
        if (n < 1024L * 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", n / 1024.0 / 1024.0);
        return String.format(Locale.ROOT, "%.2f GB", n / 1024.0 / 1024.0 / 1024.0);
    }

    private static String safe(String s, String dft) {
        return s == null || s.isEmpty() ? dft : s;
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String attr(String s) {
        return esc(s);
    }
}