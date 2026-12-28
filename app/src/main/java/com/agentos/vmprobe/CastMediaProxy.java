package com.agentos.vmprobe;

import android.util.Log;
import android.webkit.CookieManager;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;

/**
 * 3.5.111：手机局域网媒体代理（只服务已登记投屏会话）。
 *
 * <p>职责：在 App Java 层监听 0.0.0.0 的专用端口（8170-8177 中取第一个未占用端口），
 * 把 WebView 捕获到的原始 m3u8/mp4 通过 {@code /c/<sid>/<token>/r/<rid>/<name>} 暴露给电视。
 * 只有会话创建/重写 playlist 时登记过的 URL 才能回源，请求端不能传任意 URL（非开放代理）。
 *
 * <p>凭证（Cookie / Referer / UA）只保存在手机会话内存里并在回源时携带，不写进对外 URL，
 * 不转发给电视，日志只记会话短号和状态码。
 */
final class CastMediaProxy {

    private static final String TAG = "CastProxy";

    /** 避开主 App / 门户 / LanPortal / PeerManager / 内置模板已用端口（8086-8099 等）。 */
    private static final int[] PORT_POOL = {8170, 8171, 8172, 8173, 8174, 8175, 8176, 8177};
    private static final int MAX_HEAD = 32 * 1024;
    private static final long IDLE_TIMEOUT_MS = 5 * 60_000L;
    private static final long MAX_LIFETIME_MS = 6 * 3600_000L;
    private static final int MAX_PLAYLIST_BYTES = 8 * 1024 * 1024;
    private static final int MAX_SUBTITLE_BYTES = 4 * 1024 * 1024;
    private static final Pattern URI_ATTR = Pattern.compile("URI=\"([^\"]*)\"");

    private static final SecureRandom RNG = new SecureRandom();
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    interface Listener {
        void onProxyFailure(String sessionId, String reason);
    }

    static final class SessionInfo {
        String sessionId = "";
        String url = "";
        String kind = "";
        String mime = "";
        String title = "";
        String lanIp = "";
        String referer = "";
        String userAgent = "";
    }

    private static final class Session {
        final String id;
        final String token;
        final String sourceUrl;
        final String kind;
        final String title;
        final String referer;
        final String userAgent;
        final String cookie;
        final String baseUrl;
        final long createdAt;
        final Map<String, String> resources = new ConcurrentHashMap<>();
        final Map<String, DashMpdRewriter.UrlTemplate> templates = new ConcurrentHashMap<>();
        final Map<String, String> bases = new ConcurrentHashMap<>();
        volatile String mainRid = "";
        final AtomicLong lastAccess = new AtomicLong();
        final AtomicLong bytesOut = new AtomicLong();
        final AtomicBoolean closed = new AtomicBoolean(false);
        final AtomicBoolean failureNotified = new AtomicBoolean(false);
        final AtomicReference<String> lastFailure = new AtomicReference<>("");
        final AtomicLong failureCount = new AtomicLong();

        Session(String id, String token, String sourceUrl, String kind, String title,
                String referer, String userAgent, String cookie, String baseUrl) {
            this.id = id;
            this.token = token;
            this.sourceUrl = sourceUrl;
            this.kind = kind;
            this.title = title;
            this.referer = referer;
            this.userAgent = userAgent;
            this.cookie = cookie;
            this.baseUrl = baseUrl;
            this.createdAt = System.currentTimeMillis();
            this.lastAccess.set(this.createdAt);
        }

        String shortId() {
            return id.length() > 6 ? id.substring(0, 6) : id;
        }
    }

    private static final class Origin {
        HttpURLConnection conn;
        int code;
        String finalUrl = "";
        String contentType = "";
        String contentLength = "";
        String contentRange = "";
        String acceptRanges = "";
        String contentEncoding = "";
        InputStream stream;
    }

    private final Object lock = new Object();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private volatile ServerSocket server;
    private volatile boolean running;
    private volatile int port;
    private volatile Listener listener;
    private ExecutorService workers;
    private ScheduledExecutorService cleaner;

    int port() {
        return port;
    }

    boolean isRunning() {
        return running && server != null && !server.isClosed();
    }

    int activeSessions() {
        return sessions.size();
    }

    void setListener(Listener l) {
        listener = l;
    }

    /**
     * 绑定 0.0.0.0 的专用端口；按 PORT_POOL 顺序探测占用，成功返回端口，全部占用抛 IOException。
     */
    synchronized int start() throws IOException {
        if (running && server != null && !server.isClosed()) return port;
        stopInternal(false);
        IOException last = null;
        for (int p : PORT_POOL) {
            ServerSocket ss = null;
            try {
                ss = new ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new InetSocketAddress("0.0.0.0", p), 32);
                server = ss;
                port = p;
                running = true;
                workers = new ThreadPoolExecutor(2, 24, 20, TimeUnit.SECONDS,
                        new LinkedBlockingQueue<>(64),
                        r -> {
                            Thread t = new Thread(r, "cast-proxy");
                            t.setDaemon(true);
                            return t;
                        });
                cleaner = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "cast-proxy-clean");
                    t.setDaemon(true);
                    return t;
                });
                cleaner.scheduleWithFixedDelay(this::cleanupIdle, 20, 20, TimeUnit.SECONDS);
                final ServerSocket listen = ss;
                Thread accept = new Thread(() -> acceptLoop(listen), "cast-proxy-accept");
                accept.setDaemon(true);
                accept.start();
                Log.i(TAG, "proxy listening on 0.0.0.0:" + p);
                return p;
            } catch (IOException e) {
                last = e;
                if (ss != null) {
                    try {
                        ss.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        port = 0;
        running = false;
        throw last != null ? last : new IOException("no free cast proxy port");
    }

    synchronized void stop() {
        stopInternal(true);
    }

    private void stopInternal(boolean log) {
        running = false;
        ServerSocket ss = server;
        server = null;
        if (ss != null) {
            try {
                ss.close();
            } catch (Throwable ignored) {
            }
        }
        if (cleaner != null) {
            cleaner.shutdownNow();
            cleaner = null;
        }
        if (workers != null) {
            workers.shutdownNow();
            workers = null;
        }
        for (Session s : sessions.values()) closeSession(s);
        sessions.clear();
        if (log) Log.i(TAG, "proxy stopped");
        port = 0;
    }

    private void acceptLoop(ServerSocket ss) {
        while (running && !ss.isClosed()) {
            Socket sock = null;
            try {
                sock = ss.accept();
                final Socket client = sock;
                ExecutorService ex = workers;
                if (ex == null) {
                    closeQuiet(client);
                    continue;
                }
                try {
                    ex.execute(() -> serve(client));
                } catch (RejectedExecutionException ree) {
                    Log.w(TAG, "proxy worker pool busy; dropping connection");
                    closeQuiet(client);
                }
            } catch (Throwable e) {
                if (running) Log.w(TAG, "accept: " + e.getClass().getSimpleName());
                closeQuiet(sock);
            }
        }
    }

    // ------------------------------------------------------------------
    // 会话与资源登记
    // ------------------------------------------------------------------

    SessionInfo createSession(DlnaSender.MediaInfo info, String lanIp, String userAgent, String referer)
            throws IOException {
        if (info == null || info.url == null || info.url.isEmpty()) throw new IOException("没有媒体地址");
        if (!isHttpUrl(info.url)) throw new IOException("不支持的媒体地址");
        String kind = info.kind != null && !info.kind.isEmpty() ? info.kind : kindForUrl(info.url);
        if (kind.isEmpty()) throw new IOException("仅支持 m3u8 / mpd / mp4 / flv / mkv");
        if (lanIp == null || lanIp.isEmpty()) throw new IOException("没有可用的局域网地址");
        int p = port;
        if (!running || p <= 0) throw new IOException("代理未启动");
        String sid = randomHex(8);
        String token = randomToken(16);
        String ref = (referer == null || referer.isEmpty()) ? originOf(info.url) : referer;
        String ua = (userAgent == null || userAgent.isEmpty()) ? "Mozilla/5.0" : userAgent;
        String cookie = captureCookie(info.url);
        String base = "http://" + lanIp + ":" + p;
        Session s = new Session(sid, token, info.url, kind, info.title == null ? "" : info.title,
                ref, ua, cookie, base);
        s.lastAccess.set(System.currentTimeMillis());
        String rid = ridFor(s, info.url);
        s.mainRid = rid;
        String url = proxyUrl(s, info.url, extForKind(kind));
        s.resources.putIfAbsent(rid, info.url);
        sessions.put(sid, s);
        SessionInfo out = new SessionInfo();
        out.sessionId = sid;
        out.url = url;
        out.kind = kind;
        out.mime = mimeForKind(kind);
        out.title = s.title;
        out.lanIp = lanIp;
        out.referer = ref;
        out.userAgent = ua;
        Log.i(TAG, "session " + s.shortId() + " created kind=" + kind + " resources=1");
        return out;
    }

    void touchSession(String sid) {
        if (sid == null) return;
        Session s = sessions.get(sid);
        if (s != null) s.lastAccess.set(System.currentTimeMillis());
    }

    void stopSession(String sid) {
        if (sid == null) return;
        Session s = sessions.remove(sid);
        if (s != null) {
            closeSession(s);
            Log.i(TAG, "session " + s.shortId() + " closed resources=" + s.resources.size()
                    + " bytesOut=" + s.bytesOut.get());
        }
    }

    private void closeSession(Session s) {
        s.closed.set(true);
        s.resources.clear();
    }

    private void cleanupIdle() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Session> e : sessions.entrySet()) {
            Session s = e.getValue();
            long idle = now - s.lastAccess.get();
            boolean expired = idle > IDLE_TIMEOUT_MS || (now - s.createdAt) > MAX_LIFETIME_MS;
            if (expired) {
                if (sessions.remove(e.getKey(), s)) {
                    closeSession(s);
                    Log.i(TAG, "session " + s.shortId() + " expired idleMs=" + idle);
                }
            }
        }
    }

    private String ridFor(Session s, String url) {
        String digest = sha256Hex(s.token + "\n" + url);
        String rid = digest.substring(0, 20);
        s.resources.putIfAbsent(rid, url);
        return rid;
    }

    private String proxyUrl(Session s, String url, String fallbackExt) {
        if (url == null || !isHttpUrl(url)) return null;
        String rid = ridFor(s, url);
        String name = safeName(url, fallbackExt);
        return s.baseUrl + "/c/" + s.id + "/" + s.token + "/r/" + rid + "/" + name;
    }

    /** 注册含 $...$ 占位符的 DASH 模板；实际请求由 /t/<rid>/<已替换后缀> 匹配后回填上游。 */
    private String proxyTemplateUrl(Session s, String absTemplate) {
        if (absTemplate == null || !isHttpUrl(absTemplate)) return null;
        DashMpdRewriter.UrlTemplate tpl = DashMpdRewriter.UrlTemplate.compile(absTemplate);
        if (tpl == null) return null;
        String rid = sha256Hex(s.token + "\ntpl\n" + tpl.absoluteTemplate).substring(0, 20);
        s.templates.putIfAbsent(rid, tpl);
        return s.baseUrl + "/c/" + s.id + "/" + s.token + "/t/" + rid + "/" + tpl.requestSuffixTemplate;
    }

    /** 注册 MPD BaseURL（目录或单文件），后续相对引用经 /b/<rid>/<relative> 在同源内解析。 */
    private String proxyBaseUrl(Session s, String absBase) {
        if (absBase == null || !isHttpUrl(absBase)) return null;
        String url = absBase;
        int hash = url.indexOf('#');
        if (hash >= 0) url = url.substring(0, hash);
        String rid = sha256Hex(s.token + "\nbase\n" + url).substring(0, 20);
        s.bases.putIfAbsent(rid, url);
        return s.baseUrl + "/c/" + s.id + "/" + s.token + "/b/" + rid + "/";
    }

    private String resolveTemplateRequest(Session s, DashMpdRewriter.UrlTemplate tpl, String suffix) {
        String rendered = tpl.render(suffix);
        if (rendered == null || !isHttpUrl(rendered)) return null;
        try {
            new URL(rendered);
        } catch (Throwable e) {
            return null;
        }
        if (!DashMpdRewriter.originOf(rendered).equalsIgnoreCase(
                DashMpdRewriter.originOf(tpl.absoluteTemplate))) return null;
        if (hasDotDotSegment(rendered)) return null;
        if (!isAllowedTarget(s, rendered)) return null;
        return rendered;
    }

    private String resolveBaseRequest(Session s, String base, String suffix) {
        if (base == null || suffix == null || !isHttpUrl(base)) return null;
        String rest = suffix;
        String query = "";
        int q = rest.indexOf('?');
        if (q >= 0) {
            query = rest.substring(q);
            rest = rest.substring(0, q);
        }
        if (rest.startsWith("/") || rest.contains("\\") || rest.contains("://")) return null;
        if (!rest.isEmpty()) {
            for (String seg : rest.split("/", -1)) {
                if ("..".equals(seg) || ".".equals(seg)) return null;
            }
        }
        String finalUrl;
        if (rest.isEmpty()) {
            finalUrl = base + query;
        } else {
            String baseNoQuery = base;
            int bq = baseNoQuery.indexOf('?');
            if (bq >= 0) baseNoQuery = baseNoQuery.substring(0, bq);
            String dir = baseNoQuery.endsWith("/") ? baseNoQuery
                    : baseNoQuery.substring(0, baseNoQuery.lastIndexOf('/') + 1);
            finalUrl = dir + rest + query;
        }
        if (!isHttpUrl(finalUrl)) return null;
        try {
            new URL(finalUrl);
        } catch (Throwable e) {
            return null;
        }
        if (!DashMpdRewriter.originOf(finalUrl).equalsIgnoreCase(DashMpdRewriter.originOf(base))) return null;
        if (hasDotDotSegment(finalUrl)) return null;
        if (!isAllowedTarget(s, finalUrl)) return null;
        return finalUrl;
    }

    private static boolean hasDotDotSegment(String url) {
        try {
            String path = new URL(url).getPath();
            if (path == null) return false;
            for (String seg : path.split("/")) {
                if ("..".equals(seg)) return true;
            }
            return false;
        } catch (Throwable e) {
            return true;
        }
    }

    private static String safeName(String url, String fallbackExt) {
        String path = "";
        try {
            path = new URL(url).getPath();
        } catch (Throwable ignored) {
        }
        String base = path;
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        try {
            base = URLDecoder.decode(base, "UTF-8");
        } catch (Throwable ignored) {
        }
        String ext = "";
        int dot = base.lastIndexOf('.');
        if (dot > 0 && dot < base.length() - 1) {
            String e = base.substring(dot + 1);
            if (e.matches("[A-Za-z0-9]{1,6}")) ext = "." + e.toLowerCase(Locale.US);
        }
        String stem = dot > 0 ? base.substring(0, dot) : base;
        stem = stem.replaceAll("[^A-Za-z0-9._-]+", "_");
        if (stem.isEmpty()) stem = "media";
        if (stem.length() > 48) stem = stem.substring(0, 48);
        if (ext.isEmpty() && fallbackExt != null && !fallbackExt.isEmpty()) ext = fallbackExt;
        return stem + ext;
    }

    private static String extForKind(String kind) {
        if ("hls".equals(kind)) return ".m3u8";
        if ("dash".equals(kind)) return ".mpd";
        if ("mp4".equals(kind)) return ".mp4";
        if ("flv".equals(kind)) return ".flv";
        if ("mkv".equals(kind)) return ".mkv";
        return ".mp4";
    }

    private static String fallbackExtFor(String url) {
        return extForKind(kindForUrl(url));
    }

    // ------------------------------------------------------------------
    // HTTP 服务
    // ------------------------------------------------------------------

    private void serve(Socket sock) {
        try {
            sock.setSoTimeout(15000);
            BufferedInputStream in = new BufferedInputStream(sock.getInputStream(), 16 * 1024);
            BufferedOutputStream out = new BufferedOutputStream(sock.getOutputStream(), 32 * 1024);
            String head = readHead(in);
            if (head == null) {
                sendError(out, 400, "Bad Request");
                return;
            }
            String[] lines = head.split("\r\n");
            if (lines.length == 0) {
                sendError(out, 400, "Bad Request");
                return;
            }
            String[] rl = lines[0].split(" ");
            if (rl.length < 2) {
                sendError(out, 400, "Bad Request");
                return;
            }
            String method = rl[0].toUpperCase(Locale.US);
            String rawTarget = rl[1];
            Map<String, String> headers = new LinkedHashMap<>();
            for (int i = 1; i < lines.length; i++) {
                int c = lines[i].indexOf(':');
                if (c > 0) {
                    headers.put(lines[i].substring(0, c).trim().toLowerCase(Locale.US),
                            lines[i].substring(c + 1).trim());
                }
            }
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                sendError(out, 405, "Method Not Allowed");
                return;
            }
            // 只接受 origin-form 路径，拒绝 absolute-form（代理转发特征）
            if (!rawTarget.startsWith("/")) {
                sendError(out, 400, "Bad Request");
                return;
            }
            String rawQuery = "";
            String path = rawTarget;
            int q = rawTarget.indexOf('?');
            if (q >= 0) {
                path = rawTarget.substring(0, q);
                rawQuery = rawTarget.substring(q + 1);
            }
            String[] parts = path.split("/", -1);
            if (parts.length < 7 || !"c".equals(parts[1])
                    || !("r".equals(parts[4]) || "t".equals(parts[4]) || "b".equals(parts[4]))) {
                sendError(out, 403, "Forbidden");
                return;
            }
            String sid = parts[2];
            String tok = parts[3];
            String route = parts[4];
            String rid = parts[5];
            Session s = sessions.get(sid);
            if (s == null || s.closed.get() || !tokenEquals(tok, s.token)) {
                sendError(out, 403, "Forbidden");
                return;
            }
            String target;
            boolean isMain = false;
            String routePrefix = "/c/" + sid + "/" + tok + "/" + route + "/" + rid + "/";
            if ("r".equals(route)) {
                if (parts.length != 7) {
                    sendError(out, 403, "Forbidden");
                    return;
                }
                target = s.resources.get(rid);
                isMain = rid.equals(s.mainRid);
                if (target == null) {
                    sendError(out, 404, "Not Found");
                    return;
                }
            } else {
                String rest = path.startsWith(routePrefix) ? path.substring(routePrefix.length()) : "";
                String suffix = rest + (rawQuery.isEmpty() ? "" : "?" + rawQuery);
                if ("t".equals(route)) {
                    DashMpdRewriter.UrlTemplate tpl = s.templates.get(rid);
                    if (tpl == null) {
                        sendError(out, 404, "Not Found");
                        return;
                    }
                    target = resolveTemplateRequest(s, tpl, suffix);
                } else {
                    String base = s.bases.get(rid);
                    if (base == null) {
                        sendError(out, 404, "Not Found");
                        return;
                    }
                    target = resolveBaseRequest(s, base, suffix);
                }
                if (target == null) {
                    sendError(out, 403, "Forbidden");
                    return;
                }
            }
            long now = System.currentTimeMillis();
            s.lastAccess.set(now);
            String range = headers.get("range");
            if (range != null && !range.toLowerCase(Locale.US).startsWith("bytes=")) range = null;
            boolean headOnly = "HEAD".equals(method);
            serveResource(s, target, isMain, range, headOnly, out);
        } catch (Throwable e) {
            Log.w(TAG, "serve error: " + e.getClass().getSimpleName());
        } finally {
            closeQuiet(sock);
        }
    }

    private void serveResource(Session s, String target, boolean isMain, String range,
                               boolean headOnly, OutputStream out) {
        Origin o = null;
        try {
            o = openOrigin(s, target, range);
            if (o == null) {
                notifyFailure(s, isMain, "upstream unreachable");
                sendError(out, 502, "Bad Gateway");
                return;
            }
            if (o.code == 416) {
                StringBuilder h = new StringBuilder();
                h.append("HTTP/1.1 416 Range Not Satisfiable\r\n");
                h.append("Content-Length: 0\r\nConnection: close\r\n");
                if (!o.contentRange.isEmpty()) h.append("Content-Range: ").append(o.contentRange).append("\r\n");
                if (!o.acceptRanges.isEmpty()) h.append("Accept-Ranges: ").append(o.acceptRanges).append("\r\n");
                h.append("\r\n");
                out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
                return;
            }
            if (o.code / 100 != 2) {
                notifyFailure(s, isMain, "origin HTTP " + o.code);
                sendError(out, 502, "Bad Gateway");
                return;
            }
            String ct = lower(o.contentType);
            // 3.5.115：DASH MPD 重写（基于最终响应 URL 解析 BaseURL/模板/静态分片/字幕等 URI）
            boolean dashHint = isDashUrl(target) || isDashUrl(o.finalUrl) || ct.contains("dash+xml");
            if (dashHint) {
                byte[] raw = readLimited(o.stream, MAX_PLAYLIST_BYTES);
                byte[] plain = maybeGunzip(raw, o.contentEncoding);
                String text = new String(plain, StandardCharsets.UTF_8);
                if (text.startsWith("\uFEFF")) text = text.substring(1);
                if (text.contains("<MPD")) {
                    DashMpdRewriter.Result rr = DashMpdRewriter.rewrite(text, o.finalUrl,
                            new DashMpdRewriter.Handler() {
                                @Override
                                public String staticRef(String absoluteUrl) {
                                    return proxyUrl(s, absoluteUrl, fallbackExtFor(absoluteUrl));
                                }

                                @Override
                                public String templateRef(String absoluteTemplate) {
                                    return proxyTemplateUrl(s, absoluteTemplate);
                                }

                                @Override
                                public String baseRef(String absoluteBase) {
                                    return proxyBaseUrl(s, absoluteBase);
                                }

                                @Override
                                public boolean allowed(String absoluteUrl) {
                                    return isAllowedTarget(s, absoluteUrl);
                                }
                            });
                    byte[] body = rr.text.getBytes(StandardCharsets.UTF_8);
                    s.bytesOut.addAndGet(body.length);
                    sendFixed(out, 200, "OK", "application/dash+xml; charset=utf-8",
                            body, headOnly, true, "", "");
                    Log.i(TAG, "session " + s.shortId() + " mpd ok bytes=" + body.length
                            + " refs=" + rr.refs + " templates=" + s.templates.size()
                            + " bases=" + s.bases.size());
                    return;
                }
                // 扩展名/类型像 MPD 但正文不是 XML，按原字节透传
                sendFixed(out, 200, "OK", ct.isEmpty() ? "application/dash+xml" : o.contentType,
                        plain, headOnly, false, "", "");
                s.bytesOut.addAndGet(plain.length);
                return;
            }
            boolean playlistHint = isPlaylistUrl(target) || isPlaylistUrl(o.finalUrl) || ct.contains("mpegurl");
            if (playlistHint) {
                byte[] raw = readLimited(o.stream, MAX_PLAYLIST_BYTES);
                byte[] plain = maybeGunzip(raw, o.contentEncoding);
                String text = new String(plain, StandardCharsets.UTF_8);
                if (text.startsWith("\uFEFF")) text = text.substring(1);
                if (text.contains("#EXTM3U")) {
                    String rewritten = rewritePlaylist(s, text, o.finalUrl);
                    byte[] body = rewritten.getBytes(StandardCharsets.UTF_8);
                    s.bytesOut.addAndGet(body.length);
                    StringBuilder h = new StringBuilder();
                    h.append("HTTP/1.1 200 OK\r\n");
                    h.append("Content-Type: application/vnd.apple.mpegurl; charset=utf-8\r\n");
                    h.append("Content-Length: ").append(body.length).append("\r\n");
                    h.append("Cache-Control: no-store, max-age=0\r\n");
                    h.append("Connection: close\r\n\r\n");
                    out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
                    if (!headOnly) out.write(body);
                    out.flush();
                    Log.i(TAG, "session " + s.shortId() + " playlist ok bytes=" + body.length);
                    return;
                }
                // 扩展名像 playlist 但正文不是，按原字节透传
                sendFixed(out, 200, "OK", ct.isEmpty() ? "application/octet-stream" : o.contentType,
                        plain, headOnly, false, "", "");
                s.bytesOut.addAndGet(plain.length);
                return;
            }
            if (looksSubtitle(target, ct)) {
                byte[] raw = readLimited(o.stream, MAX_SUBTITLE_BYTES);
                byte[] plain = maybeGunzip(raw, o.contentEncoding);
                boolean srt = target.toLowerCase(Locale.US).contains(".srt")
                        || ct.contains("subrip") || !new String(plain, StandardCharsets.UTF_8).trim().startsWith("WEBVTT");
                byte[] body = srt ? srtToVtt(plain) : plain;
                sendFixed(out, 200, "OK", "text/vtt; charset=utf-8", body, headOnly, true, "", "");
                s.bytesOut.addAndGet(body.length);
                return;
            }
            // 二进制媒体/分片/密钥：透传状态码与 Range 相关头
            int status = o.code == 206 ? 206 : 200;
            String reason = status == 206 ? "Partial Content" : "OK";
            Map<String, String> extra = new LinkedHashMap<>();
            String outCt = o.contentType;
            if (outCt.isEmpty()) outCt = guessMime(target);
            extra.put("Content-Type", outCt);
            long clen = -1;
            try {
                if (!o.contentLength.isEmpty()) clen = Long.parseLong(o.contentLength.trim());
            } catch (Throwable ignored) {
            }
            if (clen >= 0) {
                extra.put("Content-Length", String.valueOf(clen));
            } else {
                extra.put("Connection", "close");
            }
            if (status == 206 && !o.contentRange.isEmpty()) extra.put("Content-Range", o.contentRange);
            if (!o.acceptRanges.isEmpty()) {
                extra.put("Accept-Ranges", o.acceptRanges);
            } else if (range != null && status == 200) {
                // 源站明确忽略了 Range：如实告知，别让播放器误以为支持 206
                extra.put("Accept-Ranges", "none");
            }
            if (status == 206 && !extra.containsKey("Content-Range")) {
                // 206 却缺 Content-Range 的源：当 200 透传，避免播放器按错误区间解析
                status = 200;
                reason = "OK";
                extra.remove("Accept-Ranges");
                if (range != null) extra.put("Accept-Ranges", "none");
            }
            StringBuilder h = new StringBuilder();
            h.append("HTTP/1.1 ").append(status).append(" ").append(reason).append("\r\n");
            for (Map.Entry<String, String> e : extra.entrySet()) {
                h.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
            }
            h.append("Cache-Control: no-store\r\n");
            h.append("Connection: close\r\n\r\n");
            try {
                out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
            } catch (java.io.IOException we) {
                Log.i(TAG, "resource: client closed before body session=" + s.shortId());
                return;
            }
            if (!headOnly) {
                byte[] buf = new byte[32 * 1024];
                int n;
                InputStream is = o.stream;
                while (is != null && (n = is.read(buf)) > 0) {
                    try {
                        out.write(buf, 0, n);
                    } catch (java.io.IOException we) {
                        // 接收端探测/Seek 时会主动关闭 Range 连接（如 MKV 读 cues），
                        // 这是正常的客户端行为，不能当成拉流失败而停掉整个代理会话。
                        Log.i(TAG, "resource: client closed early session=" + s.shortId()
                                + " after=" + s.bytesOut.get());
                        return;
                    }
                    s.bytesOut.addAndGet(n);
                }
            }
            out.flush();
        } catch (Throwable e) {
            if (e instanceof java.net.SocketException || e instanceof java.io.InterruptedIOException) {
                Log.i(TAG, "resource: client closed session=" + s.shortId() + " (" + e.getClass().getSimpleName() + ")");
                return;
            }
            if (e instanceof java.net.ProtocolException) {
                // MKV 等随机读片源会并发/连续发起多个 Range 请求；个别连接在客户端读取完就关闭时
                // 上游 HTTP 栈可能抛 ProtocolException，不应据此判定整条投屏拉流失败。
                Log.i(TAG, "resource: protocol glitch ignored session=" + s.shortId() + " (" + e.getMessage() + ")", e);
                return;
            }
            Log.w(TAG, "resource: " + e.getClass().getSimpleName() + " session=" + s.shortId());
            notifyFailure(s, isMain, e.getClass().getSimpleName());
            try {
                sendError(out, 502, "Bad Gateway");
            } catch (Throwable ignored) {
            }
        } finally {
            if (o != null && o.conn != null) {
                try {
                    o.conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void sendFixed(OutputStream out, int code, String reason, String ct, byte[] body,
                           boolean headOnly, boolean noStore, String extraHeader, String extraVal) {
        try {
            StringBuilder h = new StringBuilder();
            h.append("HTTP/1.1 ").append(code).append(" ").append(reason).append("\r\n");
            h.append("Content-Type: ").append(ct).append("\r\n");
            h.append("Content-Length: ").append(body.length).append("\r\n");
            if (extraHeader != null && !extraHeader.isEmpty()) {
                h.append(extraHeader).append(": ").append(extraVal).append("\r\n");
            }
            if (noStore) h.append("Cache-Control: no-store\r\n");
            h.append("Connection: close\r\n\r\n");
            out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
            if (!headOnly) out.write(body);
            out.flush();
        } catch (Throwable ignored) {
        }
    }

    private void sendError(OutputStream out, int code, String reason) {
        try {
            byte[] b = (code + " " + reason).getBytes(StandardCharsets.UTF_8);
            StringBuilder h = new StringBuilder();
            h.append("HTTP/1.1 ").append(code).append(" ").append(reason).append("\r\n");
            h.append("Content-Type: text/plain; charset=utf-8\r\n");
            h.append("Content-Length: ").append(b.length).append("\r\n");
            h.append("Cache-Control: no-store\r\nConnection: close\r\n\r\n");
            out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
            out.write(b);
            out.flush();
        } catch (Throwable ignored) {
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(512);
        int state = 0;
        int b;
        while ((b = in.read()) >= 0) {
            bo.write(b);
            if (bo.size() > MAX_HEAD) return null;
            if ((state == 0 || state == 2) && b == '\r') state++;
            else if ((state == 1 || state == 3) && b == '\n') state++;
            else if (b == '\r') state = 1;
            else state = 0;
            if (state == 4) return bo.toString("ISO-8859-1");
        }
        return null;
    }

    // ------------------------------------------------------------------
    // 回源与 playlist 重写
    // ------------------------------------------------------------------

    private Origin openOrigin(Session s, String url, String range) throws IOException {
        String cur = url;
        int redirects = 0;
        while (redirects < 5) {
            if (!isAllowedTarget(s, cur)) throw new IOException("target not allowed");
            HttpURLConnection conn = (HttpURLConnection) new URL(cur).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("GET");
            conn.setUseCaches(false);
            String ua = s.userAgent;
            conn.setRequestProperty("User-Agent", ua);
            if (!s.referer.isEmpty()) {
                conn.setRequestProperty("Referer", s.referer);
                String orig = originOf(s.referer);
                if (!orig.isEmpty()) conn.setRequestProperty("Origin", orig);
            }
            String cookie = cookieFor(s, cur);
            if (!cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
            if (range != null) conn.setRequestProperty("Range", range);
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Accept-Encoding", "identity");
            // 不主动要求 Connection: close：部分 Android 版本 OkHttp 在服务端按请求关闭连接、
            // 响应体接近 1MB 时可能抛 ProtocolException: unexpected end of stream；按 Content-Length 读完即可。
            trustLocalTlsIfNeeded(conn, cur);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new IOException("redirect without location");
                cur = new URL(new URL(cur), loc).toExternalForm();
                redirects++;
                continue;
            }
            Origin o = new Origin();
            o.conn = conn;
            o.code = code;
            o.finalUrl = cur;
            o.contentType = nvl(conn.getContentType());
            o.contentLength = nvl(conn.getHeaderField("Content-Length"));
            o.contentRange = nvl(conn.getHeaderField("Content-Range"));
            o.acceptRanges = nvl(conn.getHeaderField("Accept-Ranges"));
            o.contentEncoding = nvl(conn.getContentEncoding());
            if (code / 100 == 2) {
                o.stream = conn.getInputStream();
            } else {
                try {
                    o.stream = conn.getErrorStream();
                } catch (Throwable ignored) {
                }
            }
            return o;
        }
        throw new IOException("too many redirects");
    }

    private boolean isAllowedTarget(Session s, String url) {
        if (!isHttpUrl(url)) return false;
        String host = hostOf(url);
        if (host.isEmpty()) return false;
        if (isLocalHost(host)) {
            // 本地页面（maccms 回环站点）允许回源到本机；公网播放源不允许被 playlist 引回本机服务
            return isLocalHost(hostOf(s.sourceUrl));
        }
        return true;
    }

    private String rewritePlaylist(Session s, String text, String baseUrl) {
        StringBuilder sb = new StringBuilder(text.length() + 1024);
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean cr = line.endsWith("\r");
            if (cr) line = line.substring(0, line.length() - 1);
            String outLine;
            if (line.startsWith("#")) {
                outLine = rewriteUriAttrs(s, line, baseUrl);
            } else if (!line.trim().isEmpty()) {
                String u = rewriteRef(s, line.trim(), baseUrl, "");
                outLine = u != null ? u : line;
            } else {
                outLine = line;
            }
            sb.append(outLine);
            if (cr) sb.append('\r');
            if (i < lines.length - 1) sb.append('\n');
        }
        return sb.toString();
    }

    private String rewriteUriAttrs(Session s, String line, String baseUrl) {
        if (!line.contains("URI=\"")) return line;
        Matcher m = URI_ATTR.matcher(line);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String ref = m.group(1);
            String fallback = "";
            if (line.startsWith("#EXT-X-MEDIA") && line.contains("TYPE=SUBTITLES")) fallback = ".m3u8";
            String u = rewriteRef(s, ref, baseUrl, fallback);
            String rep = u == null ? ref : u;
            m.appendReplacement(sb, Matcher.quoteReplacement("URI=\"" + rep + "\""));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String rewriteRef(Session s, String ref, String baseUrl, String fallbackExt) {
        if (ref == null) return null;
        ref = ref.trim();
        if (ref.isEmpty()) return null;
        String low = ref.toLowerCase(Locale.US);
        if (low.startsWith("data:") || low.startsWith("skd:") || low.startsWith("file:")
                || low.startsWith("blob:") || low.startsWith("javascript:")) {
            return null;
        }
        try {
            URL u = new URL(new URL(baseUrl), ref);
            String proto = u.getProtocol().toLowerCase(Locale.US);
            if (!"http".equals(proto) && !"https".equals(proto)) return null;
            String abs = u.toExternalForm();
            int hash = abs.indexOf('#');
            if (hash >= 0) abs = abs.substring(0, hash);
            if (!isAllowedTarget(s, abs)) return null;
            return proxyUrl(s, abs, fallbackExt);
        } catch (Throwable e) {
            return null;
        }
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.US);
    }

    private static boolean isDashUrl(String url) {
        if (url == null) return false;
        String low = url.toLowerCase(Locale.US);
        int q = low.indexOf('?');
        if (q >= 0) low = low.substring(0, q);
        int h = low.indexOf('#');
        if (h >= 0) low = low.substring(0, h);
        return low.endsWith(".mpd");
    }

    private static boolean isPlaylistUrl(String url) {
        if (url == null) return false;
        String low = url.toLowerCase(Locale.US);
        int q = low.indexOf('?');
        if (q >= 0) low = low.substring(0, q);
        return low.endsWith(".m3u8") || low.endsWith(".m3u");
    }

    private static boolean looksSubtitle(String target, String ct) {
        String low = target.toLowerCase(Locale.US);
        int q = low.indexOf('?');
        if (q >= 0) low = low.substring(0, q);
        return low.endsWith(".vtt") || low.endsWith(".srt")
                || ct.contains("text/vtt") || ct.contains("subrip") || ct.contains("x-subtitle");
    }

    private static byte[] srtToVtt(byte[] raw) {
        String s = new String(raw, StandardCharsets.UTF_8);
        if (s.startsWith("\uFEFF")) s = s.substring(1);
        s = s.replace("\r\n", "\n").replace('\r', '\n');
        // SRT 的 HH:MM:SS,mmm --> HH:MM:SS,mmm 转成 WebVTT
        s = s.replaceAll("(?m)^(\\d{1,2}:\\d{2}:\\d{2}),(\\d{3})\\s*-->\\s*(\\d{1,2}:\\d{2}:\\d{2}),(\\d{3})(.*)$",
                "$1.$2 --> $3.$4$5");
        if (!s.trim().startsWith("WEBVTT")) {
            s = "WEBVTT\n\n" + s;
        }
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] maybeGunzip(byte[] raw, String encoding) {
        if (encoding == null || !encoding.toLowerCase(Locale.US).contains("gzip")) return raw;
        try (GZIPInputStream gz = new GZIPInputStream(new java.io.ByteArrayInputStream(raw))) {
            return readLimited(gz, MAX_PLAYLIST_BYTES);
        } catch (Throwable e) {
            return raw;
        }
    }

    private static byte[] readLimited(InputStream in, int max) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) {
            if (bo.size() + n > max) {
                bo.write(buf, 0, Math.max(0, max - bo.size()));
                break;
            }
            bo.write(buf, 0, n);
        }
        return bo.toByteArray();
    }

    private static String guessMime(String url) {
        String low = url.toLowerCase(Locale.US);
        int q = low.indexOf('?');
        if (q >= 0) low = low.substring(0, q);
        if (low.endsWith(".ts")) return "video/mp2t";
        if (low.endsWith(".mp4") || low.endsWith(".m4v")) return "video/mp4";
        if (low.endsWith(".flv")) return "video/x-flv";
        if (low.endsWith(".mkv")) return "video/x-matroska";
        if (low.endsWith(".m4s")) return "video/iso.segment";
        if (low.endsWith(".vtt")) return "text/vtt; charset=utf-8";
        if (low.endsWith(".ttml")) return "application/ttml+xml";
        if (low.endsWith(".aac")) return "audio/aac";
        if (low.endsWith(".mp3")) return "audio/mpeg";
        if (low.endsWith(".mpd")) return "application/dash+xml";
        if (low.endsWith(".m3u8") || low.endsWith(".m3u")) return "application/vnd.apple.mpegurl";
        return "application/octet-stream";
    }

    private void notifyFailure(Session s, boolean isMain, String reason) {
        s.lastFailure.set(reason == null ? "" : reason);
        long cnt = s.failureCount.incrementAndGet();
        if (!isMain && cnt < 2) return;
        if (!s.failureNotified.compareAndSet(false, true)) return;
        Log.w(TAG, "session " + s.shortId() + " failure: " + reason);
        Listener l = listener;
        if (l != null) {
            try {
                l.onProxyFailure(s.id, reason);
            } catch (Throwable ignored) {
            }
        }
    }

    // ------------------------------------------------------------------
    // Cookie / TLS / 网络辅助
    // ------------------------------------------------------------------

    private static String captureCookie(String url) {
        try {
            String c = CookieManager.getInstance().getCookie(url);
            return c == null ? "" : c;
        } catch (Throwable e) {
            return "";
        }
    }

    private String cookieFor(Session s, String url) {
        String c = captureCookie(url);
        if ((c == null || c.isEmpty()) && sameHost(url, s.sourceUrl)) c = s.cookie;
        return c == null ? "" : c;
    }

    private static boolean sameHost(String a, String b) {
        String ha = hostOf(a);
        String hb = hostOf(b);
        return !ha.isEmpty() && ha.equalsIgnoreCase(hb);
    }

    private static void trustLocalTlsIfNeeded(HttpURLConnection conn, String url) {
        if (!(conn instanceof HttpsURLConnection)) return;
        String host = hostOf(url);
        if (!isLocalHost(host) && !isPrivateIpv4(host)) return;
        try {
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }}, new SecureRandom());
            HttpsURLConnection hc = (HttpsURLConnection) conn;
            hc.setSSLSocketFactory(ctx.getSocketFactory());
            hc.setHostnameVerifier(new HostnameVerifier() {
                @Override
                public boolean verify(String hostname, SSLSession session) {
                    return true;
                }
            });
        } catch (Throwable ignored) {
        }
    }

    static String kindForUrl(String url) {
        if (url == null) return "";
        String low = url.toLowerCase(Locale.US);
        int q = low.indexOf('?');
        if (q >= 0) low = low.substring(0, q);
        int h = low.indexOf('#');
        if (h >= 0) low = low.substring(0, h);
        if (low.endsWith(".m3u8") || low.endsWith(".m3u") || low.contains("/index.m3u8")) return "hls";
        if (low.endsWith(".mpd")) return "dash";
        if (low.endsWith(".mp4") || low.endsWith(".m4v")) return "mp4";
        if (low.endsWith(".flv")) return "flv";
        if (low.endsWith(".mkv")) return "mkv";
        return "";
    }

    static String mimeForKind(String kind) {
        if ("dash".equals(kind)) return "application/dash+xml";
        if ("mp4".equals(kind)) return "video/mp4";
        if ("flv".equals(kind)) return "video/x-flv";
        if ("mkv".equals(kind)) return "video/x-matroska";
        return "application/vnd.apple.mpegurl";
    }

    private static boolean isHttpUrl(String url) {
        if (url == null) return false;
        String low = url.trim().toLowerCase(Locale.US);
        return low.startsWith("http://") || low.startsWith("https://");
    }

    private static String hostOf(String url) {
        try {
            String h = new URL(url).getHost();
            return h == null ? "" : h.toLowerCase(Locale.US);
        } catch (Throwable e) {
            return "";
        }
    }

    private static String originOf(String url) {
        try {
            URL u = new URL(url);
            int p = u.getPort();
            return u.getProtocol() + "://" + u.getHost() + (p > 0 ? ":" + p : "");
        } catch (Throwable e) {
            return "";
        }
    }

    private static boolean isLocalHost(String host) {
        if (host == null) return false;
        host = host.toLowerCase(Locale.US);
        return host.equals("localhost") || host.equals("127.0.0.1") || host.equals("0.0.0.0")
                || host.equals("::1") || host.endsWith(".local");
    }

    private static boolean isPrivateIpv4(String host) {
        if (host == null) return false;
        return host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")
                || host.startsWith("127.");
    }

    private static boolean tokenEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RNG.nextBytes(b);
        char[] c = new char[bytes * 2];
        for (int i = 0; i < bytes; i++) {
            int v = b[i] & 0xff;
            c[i * 2] = HEX[v >>> 4];
            c[i * 2 + 1] = HEX[v & 0x0f];
        }
        return new String(c);
    }

    private static String randomToken(int bytes) {
        byte[] b = new byte[bytes];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String sha256Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            char[] c = new char[d.length * 2];
            for (int i = 0; i < d.length; i++) {
                int v = d[i] & 0xff;
                c[i * 2] = HEX[v >>> 4];
                c[i * 2 + 1] = HEX[v & 0x0f];
            }
            return new String(c);
        } catch (Throwable e) {
            return randomHex(16);
        }
    }

    private static void closeQuiet(Socket s) {
        if (s == null) return;
        try {
            s.close();
        } catch (Throwable ignored) {
        }
    }
}