package com.agentos.vmprobe;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * 3.5.111：轻量 DLNA/UPnP 数字媒体控制点（DMC）。
 *
 * <p>纯 Java 自写，不引入 jUPnP / GSY（避免 AndroidX 大迁移）：
 * SSDP 发现 MediaRenderer:1 → 解析 device.xml 服务列表 → SOAP 调
 * AVTransport:1（SetAVTransportURI/Play/Pause/Seek/Stop/GetTransportInfo/GetPositionInfo）
 * 与 RenderingControl:1（音量/静音尽力而为）。
 *
 * <p>日志只记动作、状态与错误码，不打印带会话令牌的代理 URL，也不打印 Cookie/Referer。
 */
public final class DlnaSender {

    private static final String TAG = "DlnaSender";
    private static final String SSDP_ADDR = "239.255.255.250";
    private static final int SSDP_PORT = 1900;
    private static final String ST_DMR = "urn:schemas-upnp-org:device:MediaRenderer:1";
    private static final int SOAP_TIMEOUT_MS = 5000;
    /* 3.5.124：SSDP 发现固定收集窗口。UPnP 的 MX:1 允许设备在 0~1000ms 随机延迟后
     * 才应答，另加冗余副本约 200ms；3.5.121 的「首个应答即早停」会让立即应答的
     * 设备（如 PC-Mock-DMR）把后续慢应答设备全部截掉。改为窗口内收全所有应答。 */
    private static final long SSDP_COLLECT_WINDOW_MS = 1500L;
    private static final long SSDP_RETRY_AFTER_MS = 500L;

    private DlnaSender() {
    }

    static final class Device {
        String friendlyName = "";
        String ip = "";
        String location = "";
        String udn = "";
        String manufacturer = "";
        String modelName = "";
        String deviceType = "";
        String avControlUrl = "";
        String avServiceType = "";
        String avScpdUrl = "";
        /** 3.5.112：AVTransport GENA 事件订阅地址（eventSubURL，可为空） */
        String avEventUrl = "";
        String rcControlUrl = "";
        String rcServiceType = "";
        String rcScpdUrl = "";
        String rcEventUrl = "";
        /** 3.5.125：手动按 IP/端口添加并持久化的设备。 */
        boolean manual = false;
        /** 3.5.126：设备别名（自动/手动设备均可设置）。 */
        String alias = "";
        /** 3.5.126：连通性检测与最近使用元数据。 */
        boolean online = true;
        int latencyMs = -1;
        boolean lastUsed = false;
        long lastUsedAt = 0L;
        /** 从 SCPD 解析出的动作表（best-effort；部分老设备 SCPD 拉取会失败，不阻断控制） */
        final Set<String> avActions = new LinkedHashSet<>();
        final Set<String> rcActions = new LinkedHashSet<>();

        String key() {
            if (!udn.isEmpty()) return udn;
            return location;
        }

        String displayName() {
            if (!friendlyName.isEmpty()) return friendlyName;
            if (!modelName.isEmpty()) return modelName;
            return ip;
        }

        boolean hasRenderingControl() {
            return !rcControlUrl.isEmpty() && !rcServiceType.isEmpty();
        }
    }

    static final class Result {
        boolean ok;
        int httpStatus;
        String body = "";
        String error = "";

        static Result fail(String msg) {
            Result r = new Result();
            r.ok = false;
            r.error = msg == null ? "未知错误" : msg;
            return r;
        }

        boolean isFault() {
            return body != null && (body.contains("<UPnPError") || body.contains(":UPnPError"));
        }
    }

    static final class CastOutcome {
        boolean ok;
        boolean seekOk;
        String error = "";
    }

    interface DiscoveryCallback {
        void onDone(List<Device> devices, String error);
    }

    interface ResultCallback {
        void onResult(Result r);
    }

    interface CastCallback {
        void onDone(CastOutcome outcome);
    }

    // ------------------------------------------------------------------
    // 媒体信息与设备状态
    // ------------------------------------------------------------------

    static final class MediaInfo {
        String url = "";
        String kind = "";       // hls / mp4
        String source = "";     // 捕获来源
        String title = "";
        String pageUrl = "";
        long currentMs;
        long durationMs;
        boolean paused;
        String subtitleUrl = "";
        String subtitleName = "";
        String subtitleMime = "";
        String subtitleLang = "zh-CN";
        String subtitleEncoding = "auto";
        List<String> candidates = new ArrayList<>();
    }

    /** 3.5.134：接收端字幕状态（§3）；supported=false 表示旧接收端/查询失败，状态按 unknown 兜底。 */
    static final class SubtitleStatus {
        final String name;
        final String state;
        final String error;
        final boolean supported;

        SubtitleStatus(String name, String state, String error, boolean supported) {
            this.name = name == null ? "" : name;
            this.state = state == null || state.isEmpty() ? "unknown" : state;
            this.error = error == null ? "" : error;
            this.supported = supported;
        }
    }

    static final class TransportStatus {
        boolean ok;
        String error = "";
        String state = "";
        long positionMs;
        long durationMs;
        String currentUri = "";
        /** 3.5.151：重连探测时 GetMediaInfo 的 CurrentURI / 成功标记。 */
        String mediaUri = "";
        boolean mediaOk;
        boolean positionOk;
        /** 3.5.116：STOPPED/NO_MEDIA_PRESENT 且位置已接近时长（自然播完） */
        boolean ended;
    }

    /** 3.5.116：进度是否已到片尾附近（容差给 GENA/轮询与片尾之间的空档留余量）。 */
    static boolean nearEnd(long posMs, long durMs) {
        if (durMs <= 0) return false;
        long p = Math.max(0, posMs);
        long tol = Math.min(durMs, Math.max(2000L, durMs / 10));
        return p >= durMs - tol;
    }

    // ------------------------------------------------------------------
    // SSDP 发现
    // ------------------------------------------------------------------

    private static String msearchPacket() {
        return "M-SEARCH * HTTP/1.1\r\n"
                + "HOST: 239.255.255.250:1900\r\n"
                + "MAN: \"ssdp:discover\"\r\n"
                + "MX: 1\r\n"
                + "ST: " + ST_DMR + "\r\n"
                + "\r\n";
    }

    private static final class LocalIf {
        final NetworkInterface nif;
        final InetAddress addr;

        LocalIf(NetworkInterface nif, InetAddress addr) {
            this.nif = nif;
            this.addr = addr;
        }
    }

    private static int ifScore(String name) {
        if (name == null) return 0;
        String n = name.toLowerCase(Locale.US);
        if (n.startsWith("wlan") || n.contains("wifi")) return 50;
        if (n.startsWith("ap") || n.contains("softap") || n.contains("swlan")) return 40;
        if (n.startsWith("eth") || n.startsWith("en") || n.startsWith("rndis")) return 30;
        if (n.contains("tun") || n.contains("ppp") || n.contains("docker") || n.contains("veth")) return 1;
        return 10;
    }

    private static List<LocalIf> localIpv4s() {
        List<LocalIf> out = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> all = NetworkInterface.getNetworkInterfaces();
            if (all == null) return out;
            while (all.hasMoreElements()) {
                NetworkInterface nif = all.nextElement();
                try {
                    if (!nif.isUp() || nif.isLoopback()) continue;
                    Enumeration<InetAddress> addrs = nif.getInetAddresses();
                    while (addrs != null && addrs.hasMoreElements()) {
                        InetAddress a = addrs.nextElement();
                        if (!(a instanceof Inet4Address)) continue;
                        if (a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress()) continue;
                        String host = a.getHostAddress();
                        if (host == null || host.startsWith("169.254.")) continue;
                        out.add(new LocalIf(nif, a));
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        Collections.sort(out, (x, y) -> ifScore(y.nif.getName()) - ifScore(x.nif.getName()));
        return out;
    }

    static String pickLanIp() {
        List<LocalIf> list = localIpv4s();
        for (LocalIf li : list) {
            if (li.addr.isSiteLocalAddress()) return li.addr.getHostAddress();
        }
        return list.isEmpty() ? "" : list.get(0).addr.getHostAddress();
    }

    private static Map<String, String> parseSsdp(byte[] data, int len) {
        Map<String, String> h = new HashMap<>();
        String s = new String(data, 0, len, java.nio.charset.StandardCharsets.ISO_8859_1);
        String[] lines = s.split("\r\n|\n");
        for (int i = 1; i < lines.length; i++) {
            int c = lines[i].indexOf(':');
            if (c <= 0) continue;
            String k = lines[i].substring(0, c).trim().toLowerCase(Locale.US);
            String v = lines[i].substring(c + 1).trim();
            if (!k.isEmpty()) h.put(k, v);
        }
        return h;
    }

    /** 后台线程执行 SSDP 扫描；回调也在后台线程，调用方自行切主线程。 */
    static void discover(final Context ctx, final DiscoveryCallback cb) {
        Thread t = new Thread(() -> {
            List<Device> found = new ArrayList<>();
            String err = "";
            WifiManager.MulticastLock lock = null;
            try {
                if (ctx != null) {
                    try {
                        WifiManager wm = (WifiManager) ctx.getApplicationContext()
                                .getSystemService(Context.WIFI_SERVICE);
                        if (wm != null) {
                            lock = wm.createMulticastLock("agentos-cast-ssdp");
                            lock.setReferenceCounted(false);
                            lock.acquire();
                        }
                    } catch (Throwable ignored) {
                    }
                }
                List<LocalIf> locals = localIpv4s();
                List<LocalIf> targets = new ArrayList<>();
                List<LocalIf> fallback = new ArrayList<>();
                Set<String> seenIp = new LinkedHashSet<>();
                for (LocalIf li : locals) {
                    String ip = li.addr.getHostAddress();
                    if (ip == null || !seenIp.add(ip)) continue;
                    /* 3.5.121：优先只在真正连局的网卡（Wi-Fi/热点/以太网）发 SSDP。
                     * 真机（A3FEUN）上 rmnet/dummy/tun 等接口也各等满 3×650ms，
                     * 整个扫描拖到 5.7s，LanCastBridge 3s 就返回空列表。 */
                    if (li.nif != null && ifScore(li.nif.getName()) >= 30) {
                        if (targets.size() < 2) targets.add(li);
                    } else if (fallback.size() < 4) {
                        fallback.add(li);
                    }
                }
                if (targets.isEmpty()) targets.addAll(fallback);
                if (targets.isEmpty()) {
                    // 兜底：没有可枚举的网卡（部分 ROM 限制）时用默认路由发一次
                    try (MulticastSocket ms = new MulticastSocket(0)) {
                        targets.add(new LocalIf(null, InetAddress.getByName("0.0.0.0")));
                        scanOne(ms, null, found, 1200);
                    } catch (Throwable e) {
                        err = "未找到局域网地址，请先连接 Wi-Fi";
                    }
                } else {
                    List<String> locations = new ArrayList<>();
                    Set<String> seenLoc = new LinkedHashSet<>();
                    for (LocalIf li : targets) {
                        MulticastSocket ms = null;
                        try {
                            ms = new MulticastSocket(new InetSocketAddress(li.addr, 0));
                            try {
                                if (li.nif != null) ms.setNetworkInterface(li.nif);
                            } catch (Throwable ignored) {
                            }
                            try {
                                ms.setTimeToLive(4);
                            } catch (Throwable ignored) {
                            }
                            ms.setSoTimeout(250);
                            scanOne(ms, li.addr, null, 0, locations, seenLoc);
                        } catch (Throwable e) {
                            Log.w(TAG, "ssdp socket failed on " + li.addr.getHostAddress() + ": "
                                    + e.getClass().getSimpleName());
                        } finally {
                            if (ms != null) {
                                try {
                                    ms.close();
                                } catch (Throwable ignored) {
                                }
                            }
                        }
                    }
                    if (locations.isEmpty()) {
                        // 再试一次仅发不绑特定地址的组播，兼容部分把 IP_MULTICAST_IF 设成虚拟网卡的 ROM
                        try (MulticastSocket ms = new MulticastSocket(0)) {
                            try {
                                ms.setTimeToLive(4);
                            } catch (Throwable ignored) {
                            }
                            ms.setSoTimeout(250);
                            scanOne(ms, null, null, 0, locations, seenLoc);
                        } catch (Throwable ignored) {
                        }
                    }
                    for (String loc : locations) {
                        if (found.size() >= 24) break;
                        for (int attempt = 0; attempt < 2; attempt++) {
                            try {
                                List<Device> ds = fetchDescription(loc);
                                for (Device d : ds) {
                                    boolean dup = false;
                                    for (Device x : found) {
                                        if (x.key().equals(d.key()) || x.location.equals(d.location)) {
                                            dup = true;
                                            break;
                                        }
                                    }
                                    if (!dup) found.add(d);
                                }
                                break;
                            } catch (Throwable e) {
                                Log.w(TAG, "desc failed " + safeHost(loc) + " attempt=" + (attempt + 1)
                                        + ": " + e.getClass().getSimpleName());
                                if (attempt == 0) {
                                    try {
                                        Thread.sleep(150);
                                    } catch (InterruptedException ie) {
                                        Thread.currentThread().interrupt();
                                        break;
                                    }
                                }
                            }
                        }
                    }
                    if (found.isEmpty() && err.isEmpty()) err = "";
                }
            } catch (Throwable e) {
                err = "搜索失败：" + e.getClass().getSimpleName();
            } finally {
                if (lock != null) {
                    try {
                        lock.release();
                    } catch (Throwable ignored) {
                    }
                }
            }
            Collections.sort(found, (a, b) -> a.displayName().compareToIgnoreCase(b.displayName()));
            Log.i(TAG, "discover done: " + found.size() + " device(s)");
            try {
                cb.onDone(found, err);
            } catch (Throwable ignored) {
            }
        }, "dlna-discover");
        t.setDaemon(true);
        t.start();
    }

    private static void scanOne(MulticastSocket ms, InetAddress local, List<Device> unused, int collectMs)
            throws Exception {
        // 简化重载：仅用于无接口的兜底场景，结果直接丢弃（上层会再走 locations 路径）
        scanOne(ms, local, null, collectMs, new ArrayList<>(), new LinkedHashSet<>());
    }

    private static void scanOne(MulticastSocket ms, InetAddress local, List<Device> unused,
                                int collectMs, List<String> locations, Set<String> seenLoc) {
        try {
            byte[] req = msearchPacket().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            DatagramPacket out = new DatagramPacket(req, req.length,
                    InetAddress.getByName(SSDP_ADDR), SSDP_PORT);
            int before = locations.size();
            long startAt = System.currentTimeMillis();
            long windowMs = collectMs > 0
                    ? Math.max((long) collectMs, SSDP_COLLECT_WINDOW_MS)
                    : SSDP_COLLECT_WINDOW_MS;
            long deadline = startAt + windowMs;
            byte[] buf = new byte[2048];
            int sentCount = 0;
            int replyCount = 0;
            while (true) {
                long now = System.currentTimeMillis();
                if (now >= deadline) break;
                /* 首次立即发；500ms 后补发一次（容忍丢包，同时给首轮应答留足 MX:1 的
                 * 1000ms + 200ms 冗余到达时间）。收到任何应答都不再提前结束窗口。 */
                if (sentCount == 0 || (sentCount == 1 && now - startAt >= SSDP_RETRY_AFTER_MS)) {
                    try {
                        ms.send(out);
                        sentCount++;
                    } catch (Throwable e) {
                        Log.w(TAG, "ssdp send failed: " + e.getClass().getSimpleName());
                        if (sentCount == 0) return;
                        sentCount++;
                    }
                }
                long remain = deadline - System.currentTimeMillis();
                if (remain <= 0) break;
                DatagramPacket in = new DatagramPacket(buf, buf.length);
                try {
                    ms.receive(in);
                } catch (SocketTimeoutException te) {
                    // 静默到 250ms 只是当前没有更多包，继续等窗口结束，不能提前返回
                    continue;
                } catch (Throwable e) {
                    break;
                }
                replyCount++;
                Map<String, String> h = parseSsdp(in.getData(), in.getLength());
                String loc = h.get("location");
                if (loc == null || loc.isEmpty()) continue;
                String usn = h.get("usn");
                if (usn == null) usn = "";
                // 只收 MediaRenderer 相关或通用应答；真正过滤交给 device.xml
                String st = h.get("st");
                if (st != null && !st.isEmpty()
                        && !st.contains("MediaRenderer") && !st.contains("upnp:rootdevice")
                        && !st.contains("UPnP/1.0") && !st.contains("basic:1") && !st.contains("device")) {
                    continue;
                }
                String key = loc + "|" + usn;
                if (seenLoc.add(key)) {
                    locations.add(loc);
                    Log.d(TAG, "ssdp reply from " + in.getAddress().getHostAddress()
                            + ":" + in.getPort() + " loc=" + loc);
                }
            }
            Log.i(TAG, "ssdp scan done on " + (local == null ? "default" : local.getHostAddress())
                    + ": sent=" + sentCount + " replies=" + replyCount
                    + " newLocations=" + (locations.size() - before) + " windowMs=" + windowMs);
        } catch (Throwable e) {
            Log.w(TAG, "ssdp scan failed: " + e.getClass().getSimpleName());
        }
    }

    private static String safeHost(String url) {
        try {
            return new URL(url).getHost();
        } catch (Throwable e) {
            return "";
        }
    }

    static List<Device> fetchDescription(String location) throws Exception {
        return fetchDescription(location, 2500, 3000);
    }

    /** 3.5.125：手动添加设备探测时使用较短超时，避免无效端口等待过久。 */
    static List<Device> fetchDescription(String location, int connectTimeoutMs, int readTimeoutMs)
            throws Exception {
        List<Device> out = new ArrayList<>();
        URL locUrl = new URL(location);
        HttpURLConnection conn = (HttpURLConnection) locUrl.openConnection();
        conn.setConnectTimeout(connectTimeoutMs);
        conn.setReadTimeout(readTimeoutMs);
        conn.setRequestProperty("Accept", "text/xml, application/xml, */*");
        conn.setRequestProperty("User-Agent", "AgentOS-DLNA/1.0 UPnP/1.0");
        conn.setRequestProperty("Connection", "close");
        try {
            if (conn.getResponseCode() / 100 != 2) return out;
            byte[] data = readAll(conn.getInputStream(), 512 * 1024);
            String xml = new String(data, java.nio.charset.StandardCharsets.UTF_8);
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(false);
            try {
                f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            } catch (Throwable ignored) {
            }
            Document doc = f.newDocumentBuilder()
                    .parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
            Element docRoot = doc.getDocumentElement();
            List<Element> devices = elementsByLocalName(docRoot, "device");
            for (int i = 0; i < devices.size(); i++) {
                Element el = devices.get(i);
                String dtype = childText(el, "deviceType");
                String friendly = childText(el, "friendlyName");
                String model = childText(el, "modelName");
                String manu = childText(el, "manufacturer");
                String udn = childText(el, "UDN");
                Device d = new Device();
                d.deviceType = dtype;
                d.friendlyName = friendly;
                d.modelName = model;
                d.manufacturer = manu;
                d.udn = udn;
                d.location = location;
                d.ip = locUrl.getHost();
                List<Element> svcs = elementsByLocalName(el, "service");
                for (int j = 0; j < svcs.size(); j++) {
                    Element se = svcs.get(j);
                    String st = childText(se, "serviceType");
                    String ctl = childText(se, "controlURL");
                    String scpd = childText(se, "SCPDURL");
                    String evt = childText(se, "eventSubURL");
                    if (st.contains(":service:AVTransport:") && !ctl.isEmpty()) {
                        d.avServiceType = st;
                        d.avControlUrl = resolve(locUrl, ctl);
                        d.avScpdUrl = resolve(locUrl, scpd);
                        d.avEventUrl = resolve(locUrl, evt);
                    } else if (st.contains(":service:RenderingControl:") && !ctl.isEmpty()) {
                        d.rcServiceType = st;
                        d.rcControlUrl = resolve(locUrl, ctl);
                        d.rcScpdUrl = resolve(locUrl, scpd);
                        d.rcEventUrl = resolve(locUrl, evt);
                    }
                }
                if (d.avControlUrl != null && !d.avControlUrl.isEmpty()) {
                    // 解析 SCPD 动作表（device.xml 已给出 controlURL；SCPD 用于确认动作能力）
                    parseScpdActions(d.avScpdUrl, d.avActions);
                    if (!d.rcScpdUrl.isEmpty()) parseScpdActions(d.rcScpdUrl, d.rcActions);
                    out.add(d);
                }
            }
        } finally {
            conn.disconnect();
        }
        return out;
    }

    private static final Pattern SCPD_ACTION = Pattern.compile(
            "<action(?:\\s[^>]*)?>\\s*<name>\\s*([^<]+?)\\s*</name>");

    private static void parseScpdActions(String scpdUrl, Set<String> out) {
        if (scpdUrl == null || scpdUrl.isEmpty()) return;
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(scpdUrl).openConnection();
            conn.setConnectTimeout(1200);
            conn.setReadTimeout(1500);
            conn.setRequestProperty("User-Agent", "AgentOS-DLNA/1.0 UPnP/1.0");
            conn.setRequestProperty("Connection", "close");
            if (conn.getResponseCode() / 100 != 2) return;
            String xml = new String(readAll(conn.getInputStream(), 512 * 1024),
                    java.nio.charset.StandardCharsets.UTF_8);
            Matcher m = SCPD_ACTION.matcher(xml);
            while (m.find()) {
                String name = m.group(1).trim();
                if (!name.isEmpty()) out.add(name);
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String resolve(URL base, String rel) {
        if (rel == null || rel.isEmpty()) return "";
        try {
            return new URL(base, rel).toExternalForm();
        } catch (Throwable e) {
            return "";
        }
    }

    /** 3.5.113：按本地名匹配元素，忽略命名空间前缀与大小写（部分电视会发 upnp:device / DEVICE）。 */
    private static List<Element> elementsByLocalName(Element root, String localName) {
        List<Element> out = new ArrayList<>();
        if (root == null || localName == null || localName.isEmpty()) return out;
        NodeList all = root.getElementsByTagName("*");
        if (all == null) return out;
        for (int i = 0; i < all.getLength(); i++) {
            Node n = all.item(i);
            if (!(n instanceof Element)) continue;
            String name = n.getNodeName();
            if (name == null) continue;
            int c = name.indexOf(':');
            if (c >= 0) name = name.substring(c + 1);
            if (localName.equalsIgnoreCase(name)) out.add((Element) n);
        }
        return out;
    }

    private static String childText(Element parent, String tag) {
        if (parent == null) return "";
        NodeList nl = parent.getElementsByTagName(tag);
        if (nl != null && nl.getLength() > 0) {
            String s = nl.item(0).getTextContent();
            return s == null ? "" : s.trim();
        }
        List<Element> alt = elementsByLocalName(parent, tag);
        if (alt.isEmpty()) return "";
        String s = alt.get(0).getTextContent();
        return s == null ? "" : s.trim();
    }

    private static byte[] readAll(InputStream in, int max) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            if (bo.size() + n > max) break;
            bo.write(buf, 0, n);
        }
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------
    // SOAP 调用
    // ------------------------------------------------------------------

    private static String escXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static String unescXml(String s) {
        if (s == null) return "";
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }

    static Result callRaw(String controlUrl, String serviceType, String action,
                          LinkedHashMap<String, String> args) {
        return callRaw(controlUrl, serviceType, action, args, SOAP_TIMEOUT_MS);
    }

    /**
     * 3.5.148：构造 UPnP SOAP 请求信封（纯字符串，供 RenderingControl/AVTransport 复用与主机 harness 验证）。
     */
    public static String buildSoapEnvelope(String serviceType, String action, LinkedHashMap<String, String> args) {
        StringBuilder body = new StringBuilder(512);
        body.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                .append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" ")
                .append("s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
                .append("<s:Body><u:").append(action).append(" xmlns:u=\"")
                .append(escXml(serviceType)).append("\">");
        if (args != null) {
            for (Map.Entry<String, String> e : args.entrySet()) {
                body.append("<").append(e.getKey()).append(">")
                        .append(escXml(e.getValue()))
                        .append("</").append(e.getKey()).append(">");
            }
        }
        body.append("</u:").append(action).append("></s:Body></s:Envelope>");
        return body.toString();
    }

    /** 3.5.148：getVolume 的 RenderingControl 响应当前音量（-1 未知）。 */
    static int currentVolume(Result r) {
        return r == null || !r.ok ? -1 : CastVolumePolicy.parseCurrentVolume(r.body);
    }

    /** 3.5.148：getMute 的 RenderingControl 响应静音状态（-1 未知）。 */
    static int currentMute(Result r) {
        return r == null || !r.ok ? -1 : CastVolumePolicy.parseCurrentMute(r.body);
    }

    /** 3.5.154：自动连播/后台解析切集的非标准 SOAP 请求头（仅发送端带标记的 SetAVTransportURI 使用）。 */
    public static final String HEADER_AUTO_NEXT = "X-AgentOS-AutoNext";
    public static final String HEADER_AUTO_NEXT_VALUE = "1";

    /** 3.5.166: optional sender identity header, safe-cleaned and percent-encoded UTF-8. */
    private static volatile String localSenderName = null;

    /**
     * 3.5.166: resolves the current Android device/user name (Settings.Global
     * `device_name`, falling back to Build.MODEL) and stores its sanitized form.
     * Called from MainActivity and CastService onCreate; pure policy owns cleaning.
     */
    public static void configureSenderName(Context context) {
        String systemName = null;
        try {
            if (context != null) {
                systemName = android.provider.Settings.Global.getString(
                        context.getContentResolver(), "device_name");
            }
        } catch (Throwable ignored) {
        }
        String model = null;
        try {
            model = android.os.Build.MODEL;
        } catch (Throwable ignored) {
        }
        localSenderName = CastSenderIdentityPolicy.resolve(systemName, model);
    }

    /** Test/override hook: null or blank clears the header (old behavior). */
    public static void setLocalSenderName(String rawName) {
        localSenderName = CastSenderIdentityPolicy.sanitizeName(rawName);
    }

    public static String localSenderName() {
        return localSenderName;
    }

    /** Header value for the current sender, or null when no name is configured. */
    public static String senderHeaderValue() {
        return CastSenderIdentityPolicy.encodeHeaderValue(localSenderName);
    }

    static Result callRaw(String controlUrl, String serviceType, String action,
                          LinkedHashMap<String, String> args, int timeoutMs) {
        return callRaw(controlUrl, serviceType, action, args, timeoutMs, null);
    }

    static Result callRaw(String controlUrl, String serviceType, String action,
                          LinkedHashMap<String, String> args, int timeoutMs,
                          Map<String, String> extraHeaders) {
        Result r = new Result();
        if (controlUrl == null || controlUrl.isEmpty()) return Result.fail("设备缺少服务控制地址");
        HttpURLConnection conn = null;
        try {
            String body = buildSoapEnvelope(serviceType, action, args);
            byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);

            URL u = new URL(controlUrl);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
            conn.setRequestProperty("SOAPACTION", "\"" + serviceType + "#" + action + "\"");
            conn.setRequestProperty("Connection", "close");
            // 3.5.154：自动连播标记等附加请求头（不改变 SOAP 信封与标准客户端兼容性）。
            // 3.5.166：所有控制请求统一附带安全清洗后的来源设备头，覆盖普通投屏、队列预载、
            // 自动连播、音频、换设备/中断续播；旧接收端忽略未知头无影响。
            LinkedHashMap<String, String> mergedHeaders = new LinkedHashMap<>();
            String senderHeader = senderHeaderValue();
            if (senderHeader != null && !senderHeader.isEmpty()) {
                mergedHeaders.put(CastSenderIdentityPolicy.HEADER, senderHeader);
            }
            if (extraHeaders != null) {
                for (Map.Entry<String, String> h : extraHeaders.entrySet()) {
                    if (h.getKey() != null && h.getValue() != null) {
                        mergedHeaders.put(h.getKey(), h.getValue());
                    }
                }
            }
            for (Map.Entry<String, String> h : mergedHeaders.entrySet()) {
                conn.setRequestProperty(h.getKey(), h.getValue());
            }
            conn.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            int code = conn.getResponseCode();
            r.httpStatus = code;
            InputStream in = null;
            try {
                in = code / 100 == 2 ? conn.getInputStream() : conn.getErrorStream();
            } catch (Throwable ignored) {
            }
            if (in != null) {
                r.body = new String(readAll(in, 512 * 1024), java.nio.charset.StandardCharsets.UTF_8);
            }
            r.ok = code / 100 == 2 && !r.isFault();
            if (!r.ok) {
                if (code == 403 && isSenderBlockedBody(r.body)) {
                    // 3.5.175: 接收端 1.0.38+ 屏蔽名单明确 403，保留可分类标记与中文文案，便于上层统一提示。
                    r.error = "HTTP 403 sender_blocked 本机已被接收端屏蔽";
                } else {
                    String ec = tag(r.body, "errorCode");
                    String ed = tag(r.body, "errorDescription");
                    r.error = "HTTP " + code + (ec.isEmpty() ? "" : " / " + ec)
                            + (ed.isEmpty() ? "" : " " + ed);
                }
            }
        } catch (Throwable e) {
            r.ok = false;
            r.error = e.getClass().getSimpleName();
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
        return r;
    }

    /** 3.5.175: 判断 403 响应体是否为接收端屏蔽名单的标准 sender_blocked 负载。 */
    public static boolean isSenderBlockedBody(String body) {
        if (body == null) return false;
        String s = body.toLowerCase(java.util.Locale.ROOT);
        return s.contains("sender_blocked") || s.contains("本机已被接收端屏蔽") || s.contains("已屏蔽本机");
    }

    private static Result callAv(Device d, String action, String... kv) {
        LinkedHashMap<String, String> args = new LinkedHashMap<>();
        args.put("InstanceID", "0");
        if (kv != null) {
            for (int i = 0; i + 1 < kv.length; i += 2) args.put(kv[i], kv[i + 1]);
        }
        return callRaw(d.avControlUrl, d.avServiceType, action, args);
    }

    /** 3.5.154：带自动连播标记（X-AgentOS-AutoNext: 1）的 AVTransport 调用，仅自动连播切集使用。 */
    private static Result callAvAuto(Device d, String action, String... kv) {
        LinkedHashMap<String, String> args = new LinkedHashMap<>();
        args.put("InstanceID", "0");
        if (kv != null) {
            for (int i = 0; i + 1 < kv.length; i += 2) args.put(kv[i], kv[i + 1]);
        }
        Map<String, String> headers = Collections.singletonMap(HEADER_AUTO_NEXT, HEADER_AUTO_NEXT_VALUE);
        return callRaw(d.avControlUrl, d.avServiceType, action, args, SOAP_TIMEOUT_MS, headers);
    }

    private static Result callRc(Device d, String action, String... kv) {
        if (!d.hasRenderingControl()) return Result.fail("设备不支持音量控制");
        LinkedHashMap<String, String> args = new LinkedHashMap<>();
        args.put("InstanceID", "0");
        args.put("Channel", "Master");
        if (kv != null) {
            for (int i = 0; i + 1 < kv.length; i += 2) args.put(kv[i], kv[i + 1]);
        }
        return callRaw(d.rcControlUrl, d.rcServiceType, action, args);
    }

    static Result play(Device d) {
        return callAv(d, "Play", "Speed", "1");
    }

    static Result pause(Device d) {
        return callAv(d, "Pause");
    }

    static Result stop(Device d) {
        return callAv(d, "Stop");
    }

    static Result seek(Device d, long ms) {
        if (ms < 0) ms = 0;
        return callAv(d, "Seek", "Unit", "REL_TIME", "Target", CastSeekPolicy.formatHms(ms));
    }

    static Result getTransportInfo(Device d) {
        return callAv(d, "GetTransportInfo");
    }

    static Result getPositionInfo(Device d) {
        return callAv(d, "GetPositionInfo");
    }

    /** 3.5.149：AVTransport:1 GetMediaInfo（时长兜底来源）。 */
    static Result getMediaInfo(Device d) {
        return callAv(d, "GetMediaInfo");
    }

    static Result getVolume(Device d) {
        return callRc(d, "GetVolume");
    }

    static Result setVolume(Device d, int v) {
        if (v < 0) v = 0;
        if (v > 100) v = 100;
        return callRc(d, "SetVolume", "DesiredVolume", String.valueOf(v));
    }

    static Result getMute(Device d) {
        return callRc(d, "GetMute");
    }

    /**
     * 3.5.137：标准 AVTransport:1 动作 {@code SetNextAVTransportURI}，向接收端预载下一集。
     * 旧接收端不支持该动作（SOAP 401/500/fault/超时/异常）时由调用方静默降级，不影响当前投屏。
     * 空 NextURI / 空 NextURIMetaData 用于清空预载。
     */
    static Result setNextAVTransportURI(Device d, String nextUri, String nextMetadata) {
        if (d == null || d.avControlUrl == null || d.avControlUrl.isEmpty()) {
            return Result.fail("设备缺少服务控制地址");
        }
        String uri = nextUri == null ? "" : nextUri;
        String meta = nextMetadata == null ? "" : nextMetadata;
        return callAv(d, "SetNextAVTransportURI", "NextURI", uri, "NextURIMetaData", meta);
    }

    /** 3.5.137：清空接收端的下一项预载（空 NextURI / 空 NextURIMetaData），best-effort。 */
    static Result clearNextAVTransportURI(Device d) {
        return setNextAVTransportURI(d, "", "");
    }

    /** 3.5.151：仅下发当前项 SetAVTransportURI（携带完整 DIDL/字幕元数据），供接收端会话丢失后重下复用。 */
    static Result setCurrentAVTransportURI(Device d, MediaInfo info) {
        if (d == null || d.avControlUrl == null || d.avControlUrl.isEmpty()) {
            return Result.fail("设备缺少服务控制地址");
        }
        if (info == null || info.url == null || info.url.isEmpty()) {
            return Result.fail("缺少当前媒体地址");
        }
        String lang = info.subtitleLang == null || info.subtitleLang.isEmpty() ? "zh-CN" : info.subtitleLang;
        String enc = info.subtitleEncoding == null || info.subtitleEncoding.isEmpty() ? "auto" : info.subtitleEncoding;
        String metadata = buildDidl(info.title, info.url, info.kind,
                info.subtitleUrl, info.subtitleName, info.subtitleMime, lang, enc);
        return callAv(d, "SetAVTransportURI", "CurrentURI", info.url, "CurrentURIMetaData", metadata);
    }

    /** 3.5.151：重连阶段显式核对 GetTransportInfo + GetPositionInfo + GetMediaInfo。 */
    static TransportStatus probeSession(Device d) {
        TransportStatus st = new TransportStatus();
        Result ti = getTransportInfo(d);
        if (!ti.ok) {
            st.error = ti.error;
            return st;
        }
        st.ok = true;
        st.state = tag(ti.body, "CurrentTransportState").toUpperCase(Locale.US);
        Result pi = getPositionInfo(d);
        String trackUri = "";
        if (pi.ok) {
            st.positionOk = true;
            long pos = CastSeekPolicy.parsePositionMs(pi.body);
            long dur = CastSeekPolicy.parsePositionDurationMs(pi.body);
            st.positionMs = Math.max(0, pos);
            st.durationMs = Math.max(0, dur);
            trackUri = tag(pi.body, "TrackURI");
        } else {
            st.error = pi.error;
        }
        Result mi = getMediaInfo(d);
        if (mi.ok) {
            st.mediaOk = true;
            st.mediaUri = tag(mi.body, "CurrentURI");
            long md = CastSeekPolicy.parseMediaDurationMs(mi.body);
            if (st.durationMs <= 0 && md > 0) st.durationMs = md;
        }
        st.currentUri = !trackUri.isEmpty() ? trackUri : st.mediaUri;
        if ("STOPPED".equals(st.state) || "NO_MEDIA_PRESENT".equals(st.state)) {
            st.ended = nearEnd(st.positionMs, st.durationMs);
        }
        return st;
    }

    /** 3.5.137：供桥接层复用的 DIDL 构造（预载下一项元数据，字段与当前项口径一致）。 */
    static String buildDidlForNext(String title, String url, String mime, String subtitleUrl,
                                   String subtitleName, String subtitleMime, String lang, String encoding) {
        return buildDidl(title, url, mime, subtitleUrl, subtitleName, subtitleMime, lang, encoding);
    }

    static Result setMute(Device d, boolean mute) {
        return callRc(d, "SetMute", "DesiredMute", mute ? "1" : "0");
    }

    static TransportStatus status(Device d) {
        TransportStatus st = new TransportStatus();
        Result ti = getTransportInfo(d);
        if (!ti.ok) {
            st.error = ti.error;
            return st;
        }
        st.ok = true;
        st.state = tag(ti.body, "CurrentTransportState").toUpperCase(Locale.US);
        Result pi = getPositionInfo(d);
        if (pi.ok) {
            st.positionOk = true;
            long pos = CastSeekPolicy.parsePositionMs(pi.body);
            long dur = CastSeekPolicy.parsePositionDurationMs(pi.body);
            st.positionMs = Math.max(0, pos);
            st.durationMs = Math.max(0, dur);
            st.currentUri = tag(pi.body, "TrackURI");
        } else {
            st.error = pi.error;
        }
        // 3.5.149：GetPositionInfo 未带时长时回退 GetMediaInfo 的 CurrentMediaDuration。
        if (st.durationMs <= 0) {
            try {
                Result mi = getMediaInfo(d);
                if (mi.ok) {
                    long md = CastSeekPolicy.parseMediaDurationMs(mi.body);
                    if (md > 0) st.durationMs = md;
                    if (st.currentUri.isEmpty()) st.currentUri = tag(mi.body, "CurrentURI");
                }
            } catch (Throwable ignored) {
            }
        }
        if ("STOPPED".equals(st.state) || "NO_MEDIA_PRESENT".equals(st.state)) {
            st.ended = nearEnd(st.positionMs, st.durationMs);
        }
        return st;
    }

    /**
     * 投递代理 URL：SetAVTransportURI → Play → Seek（起始进度 > 1.5s 时，失败再重试一次）。
     */
    static void cast(final Device d, final String proxyUrl, final String title,
                     final String mime, final long startMs, final CastCallback cb) {
        cast(d, proxyUrl, title, mime, startMs, "", "", "", "zh-CN", "auto", cb);
    }

    /** 3.5.134：携带字幕信息（DIDL agentos:subtitle）的投递入口；字幕字段为空时与旧行为一致。 */
    static void cast(final Device d, final MediaInfo info, final long startMs, final CastCallback cb) {
        cast(d, info, startMs, false, cb);
    }

    /** 3.5.154：autoNext=true 时 SetAVTransportURI 携带 X-AgentOS-AutoNext: 1，接收端保留历史与偏好。 */
    static void cast(final Device d, final MediaInfo info, final long startMs,
                     final boolean autoNext, final CastCallback cb) {
        String subUrl = info == null ? "" : info.subtitleUrl;
        String subName = info == null ? "" : info.subtitleName;
        String subMime = info == null ? "" : info.subtitleMime;
        String subLang = info == null || info.subtitleLang == null || info.subtitleLang.isEmpty() ? "zh-CN" : info.subtitleLang;
        String subEnc = info == null || info.subtitleEncoding == null || info.subtitleEncoding.isEmpty() ? "auto" : info.subtitleEncoding;
        cast(d, info == null ? "" : info.url, info == null ? "" : info.title,
                info == null ? "" : info.kind, startMs, subUrl, subName, subMime, subLang, subEnc, autoNext, cb);
    }

    private static void cast(final Device d, final String proxyUrl, final String title,
                             final String mime, final long startMs, final String subUrl,
                             final String subName, final String subMime, final String subLang,
                             final String subEnc, final CastCallback cb) {
        cast(d, proxyUrl, title, mime, startMs, subUrl, subName, subMime, subLang, subEnc, false, cb);
    }

    private static void cast(final Device d, final String proxyUrl, final String title,
                             final String mime, final long startMs, final String subUrl,
                             final String subName, final String subMime, final String subLang,
                             final String subEnc, final boolean autoNext, final CastCallback cb) {
        Thread t = new Thread(() -> {
            CastOutcome out = new CastOutcome();
            try {
                String metadata = buildDidl(title, proxyUrl, mime, subUrl, subName, subMime, subLang, subEnc);
                Result set = autoNext
                        ? callAvAuto(d, "SetAVTransportURI",
                                "CurrentURI", proxyUrl, "CurrentURIMetaData", metadata)
                        : callAv(d, "SetAVTransportURI",
                                "CurrentURI", proxyUrl, "CurrentURIMetaData", metadata);
                if (!set.ok) {
                    out.error = "SetAVTransportURI 失败：" + set.error;
                    return;
                }
                Result play = play(d);
                if (!play.ok) {
                    out.error = "Play 失败：" + play.error;
                    return;
                }
                out.ok = true;
                if (startMs > 1500) {
                    // 3.5.142：等待接收端进入 PLAYING/已暂停（媒体就绪）再 Seek；失败按短退避有限重试，
                    // 仍失败不阻断投屏，降级从头播放。
                    waitTransportReady(d);
                    out.seekOk = seekWithRetry(d, startMs);
                } else {
                    out.seekOk = true;
                }
                Log.i(TAG, "cast ok to " + d.ip + " seekOk=" + out.seekOk);
            } catch (Throwable e) {
                out.ok = false;
                out.error = e.getClass().getSimpleName();
            } finally {
                try {
                    cb.onDone(out);
                } catch (Throwable ignored) {
                }
            }
        }, "dlna-cast");
        t.setDaemon(true);
        t.start();
    }

    /** 3.5.142：等待接收端进入 PLAYING/已暂停（媒体就绪），超时即放行（不再阻塞起播）。 */
    private static void waitTransportReady(Device d) {
        long deadline = System.currentTimeMillis() + CastResumePolicy.SEEK_READY_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            try {
                TransportStatus st = status(d);
                String u = st.state == null ? "" : st.state.toUpperCase(Locale.US);
                if ("PLAYING".equals(u) || "PAUSED_PLAYBACK".equals(u)) return;
            } catch (Throwable ignored) {
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** 3.5.142：起始进度 Seek 短退避有限重试；全部失败返回 false（降级从头，不阻断投屏）。 */
    static boolean seekWithRetry(Device d, long ms) {
        long[] backoff = {300, 700, 1200};
        for (int i = 0; i < CastResumePolicy.SEEK_MAX_RETRIES; i++) {
            Result sk = seek(d, ms);
            if (sk.ok) return true;
            if (i < backoff.length) {
                try {
                    Thread.sleep(backoff[i]);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * 3.5.134：查询接收端字幕状态（§3 可选动作 GetAgentOSSubtitleStatus）。
     * 短超时 ≤800ms；旧接收端 401/402/500/fault/超时/异常一律返回 {@code null}（不抛错、不中断投屏）。
     */
    static SubtitleStatus subtitleStatus(Device d) {
        if (d == null || d.avControlUrl == null || d.avControlUrl.isEmpty()) return null;
        LinkedHashMap<String, String> args = new LinkedHashMap<>();
        args.put("InstanceID", "0");
        Result r;
        try {
            r = callRaw(d.avControlUrl, d.avServiceType, "GetAgentOSSubtitleStatus", args, 800);
        } catch (Throwable t) {
            return null;
        }
        if (r == null || !r.ok) return null;
        String name = tag(r.body, "SubtitleName");
        String state = tag(r.body, "SubtitleState");
        String error = tag(r.body, "SubtitleError");
        String s = state == null ? "" : state.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) s = "unknown";
        return new SubtitleStatus(name, s, error, true);
    }

    private static String buildDidl(String title, String url, String mime) {
        return buildDidl(title, url, mime, null);
    }

    private static String buildDidl(String title, String url, String mime, String subtitleUrl) {
        return buildDidl(title, url, mime, subtitleUrl, "", "", "zh-CN", "auto");
    }

    /**
     * 3.5.134：构造 DIDL-Lite；仅视频且带字幕时追加 {@code agentos:subtitle} 扩展元素。
     * 无字幕（图片/音频/未选字幕）时元数据与 1.0.6 完全一致，不声明 agentos 命名空间。
     */
    private static String buildDidl(String title, String url, String mime, String subtitleUrl,
                                    String subtitleName, String subtitleMime, String lang, String encoding) {
        String t = (title == null || title.trim().isEmpty()) ? "AgentOS 投屏" : title.trim();
        if (t.length() > 120) t = t.substring(0, 120);
        String m = (mime == null || mime.isEmpty()) ? "application/vnd.apple.mpegurl" : mime;
        String lm = m.toLowerCase(java.util.Locale.ROOT);
        boolean video = !lm.startsWith("image/") && !lm.startsWith("audio/");
        String cls = lm.startsWith("image/") ? "object.item.imageItem.photo"
                : (lm.startsWith("audio/") ? "object.item.audioItem.musicTrack" : "object.item.videoItem");
        boolean hasSub = video && subtitleUrl != null && !subtitleUrl.isEmpty();
        String nsSub = hasSub ? " xmlns:agentos=\"https://agentos.local/ns/dlna-subtitle/1/\"" : "";
        StringBuilder sb = new StringBuilder(512);
        sb.append("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" ")
                .append("xmlns:dc=\"http://purl.org/dc/elements/1.1/\" ")
                .append("xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"")
                .append(nsSub).append(">")
                .append("<item id=\"0\" parentID=\"-1\" restricted=\"1\">")
                .append("<dc:title>").append(escXml(t)).append("</dc:title>")
                .append("<upnp:class>").append(cls).append("</upnp:class>")
                .append("<res protocolInfo=\"http-get:*:").append(escXml(m)).append(":*\">")
                .append(escXml(url)).append("</res>");
        if (hasSub) {
            String name = subtitleName == null ? "" : subtitleName.trim();
            if (name.length() > 120) name = name.substring(0, 120);
            String mimeSub = subtitleMime == null ? "" : subtitleMime;
            String langSub = lang == null || lang.isEmpty() ? "zh-CN" : lang;
            String encSub = encoding == null || encoding.isEmpty() ? "auto" : encoding;
            sb.append("<agentos:subtitle url=\"").append(escXml(subtitleUrl))
                    .append("\" type=\"").append(escXml(mimeSub))
                    .append("\" name=\"").append(escXml(name))
                    .append("\" lang=\"").append(escXml(langSub))
                    .append("\" encoding=\"").append(escXml(encSub))
                    .append("\"/>");
        }
        sb.append("</item></DIDL-Lite>");
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // 3.5.112 GENA 事件订阅（AVTransport:1）
    // ------------------------------------------------------------------

    interface EventListener {
        void onEvent(TransportStatus status);
        /** 订阅多次失败后回退 1.5s 轮询时回调（可选），不影响投屏主流程。 */
        default void onFallback(String reason) {
        }
    }

    /**
     * 一次投屏会话的 GENA 订阅句柄：内嵌轻量回调 HTTP 服务（仅接受带随机 token 路径的 NOTIFY），
     * 负责 SUBSCRIBE / 到期续订 / 退订；失败时静默放弃，主流程继续用 1.5s 轮询兜底。
     */
    static final class EventSubscription {
        private static final int[] CALLBACK_PORTS = {8180, 8181, 8182, 8183};
        private final Device device;
        private final EventListener listener;
        private final ServerSocket server;
        private final String callbackUrl;
        private final String token;
        private final int port;
        private final Object lock = new Object();
        private volatile boolean stopped;
        private volatile boolean started;
        private volatile String sid = "";
        private volatile long timeoutMs = 1800000L;
        private Thread acceptThread;
        private Thread workerThread;

        private EventSubscription(Device device, EventListener listener, ServerSocket server,
                                  String callbackUrl, String token, int port) {
            this.device = device;
            this.listener = listener;
            this.server = server;
            this.callbackUrl = callbackUrl;
            this.token = token;
            this.port = port;
        }

        int port() {
            return port;
        }

        boolean isSubscribed() {
            String s = sid;
            return s != null && !s.isEmpty();
        }

        void start() {
            synchronized (lock) {
                if (started || stopped) return;
                started = true;
            }
            acceptThread = new Thread(this::acceptLoop, "dlna-gena-cb");
            acceptThread.setDaemon(true);
            acceptThread.start();
            workerThread = new Thread(this::subscribeLoop, "dlna-gena-sub");
            workerThread.setDaemon(true);
            workerThread.start();
        }

        void stop() {
            synchronized (lock) {
                if (stopped) return;
                stopped = true;
            }
            final String oldSid = sid;
            sid = "";
            try {
                server.close();
            } catch (Throwable ignored) {
            }
            if (workerThread != null) workerThread.interrupt();
            if (acceptThread != null) acceptThread.interrupt();
            if (oldSid != null && !oldSid.isEmpty()
                    && device.avEventUrl != null && !device.avEventUrl.isEmpty()) {
                Thread t = new Thread(() -> unsubscribe(device.avEventUrl, oldSid), "dlna-gena-unsub");
                t.setDaemon(true);
                t.start();
            }
        }

        private void subscribeLoop() {
            int fails = 0;
            while (!stopped) {
                boolean fresh = sid.isEmpty();
                boolean ok = doSubscribe(fresh);
                if (stopped) break;
                if (ok) {
                    fails = 0;
                    long sleep = Math.max(1500L, Math.min(timeoutMs / 2L, 300000L));
                    try {
                        Thread.sleep(sleep);
                    } catch (InterruptedException ie) {
                        break;
                    }
                    continue;
                }
                fails++;
                if (fails >= 3) {
                    Log.i(TAG, "GENA unavailable after retries, keep polling fallback");
                    try {
                        listener.onFallback("event subscription failed");
                    } catch (Throwable ignored) {
                    }
                    break;
                }
                try {
                    Thread.sleep(Math.min(10000L, 2500L * fails));
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }

        private boolean doSubscribe(boolean fresh) {
            try {
                String curSid = sid;
                boolean useFresh = fresh || curSid.isEmpty();
                LinkedHashMap<String, String> hdrs = new LinkedHashMap<>();
                if (useFresh) {
                    hdrs.put("CALLBACK", "<" + callbackUrl + ">");
                    hdrs.put("NT", "upnp:event");
                    hdrs.put("TIMEOUT", "Second-1800");
                } else {
                    hdrs.put("SID", curSid);
                    hdrs.put("TIMEOUT", "Second-1800");
                }
                RawHttpResp resp = rawHttpRequest("SUBSCRIBE", device.avEventUrl, hdrs);
                int code = resp.code;
                if (code / 100 == 2) {
                    String ns = resp.headers.get("sid");
                    if (useFresh && ns != null && !ns.trim().isEmpty()) {
                        sid = ns.trim();
                    }
                    long sec = parseTimeoutSeconds(resp.headers.get("timeout"));
                    if (sec > 0) timeoutMs = sec * 1000L;
                    Log.i(TAG, "GENA " + (useFresh ? "subscribe" : "renew") + " ok timeout="
                            + (timeoutMs / 1000L) + "s");
                    return !sid.isEmpty();
                }
                Log.w(TAG, "GENA " + (useFresh ? "subscribe" : "renew") + " failed HTTP " + code);
                if (!useFresh && (code == 412 || code == 404 || code == 405)) {
                    sid = "";
                }
                return false;
            } catch (Throwable e) {
                Log.w(TAG, "GENA " + (fresh ? "subscribe" : "renew") + " error: "
                        + e.getClass().getSimpleName());
                return false;
            }
        }

        private void unsubscribe(String eventUrl, String oldSid) {
            try {
                LinkedHashMap<String, String> hdrs = new LinkedHashMap<>();
                hdrs.put("SID", oldSid);
                RawHttpResp resp = rawHttpRequest("UNSUBSCRIBE", eventUrl, hdrs);
                Log.i(TAG, "GENA unsubscribe HTTP " + resp.code);
            } catch (Throwable e) {
                Log.w(TAG, "GENA unsubscribe error: " + e.getClass().getSimpleName());
            }
        }

        private void acceptLoop() {
            while (!stopped) {
                Socket sock = null;
                try {
                    sock = server.accept();
                    handleCallback(sock);
                } catch (Throwable e) {
                    if (!stopped) {
                        Log.w(TAG, "GENA callback accept error: " + e.getClass().getSimpleName());
                    }
                } finally {
                    if (sock != null) {
                        try {
                            sock.close();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }

        private void handleCallback(Socket sock) {
            try {
                sock.setSoTimeout(2000);
                BufferedInputStream in = new BufferedInputStream(sock.getInputStream());
                ByteArrayOutputStream hb = new ByteArrayOutputStream();
                int state = 0;
                int b;
                while ((b = in.read()) != -1 && hb.size() < 16384) {
                    hb.write(b);
                    if (b == '\r' && (state == 0 || state == 2)) state++;
                    else if (b == '\n' && (state == 1 || state == 3)) state++;
                    else state = (b == '\r') ? 1 : 0;
                    if (state == 4) break;
                }
                String head = new String(hb.toByteArray(), java.nio.charset.StandardCharsets.ISO_8859_1);
                String[] lines = head.split("\r\n|\n");
                if (lines.length == 0) {
                    respond(sock, 400, "Bad Request");
                    return;
                }
                String[] first = lines[0].trim().split("\\s+");
                String method = first.length > 0 ? first[0].toUpperCase(Locale.US) : "";
                String path = first.length > 1 ? first[1] : "";
                if (!"NOTIFY".equals(method)) {
                    respond(sock, 405, "Method Not Allowed");
                    return;
                }
                if (!path.contains("/agentos-dlna/" + token + "/notify")) {
                    respond(sock, 403, "Forbidden");
                    return;
                }
                Map<String, String> headers = new HashMap<>();
                for (int i = 1; i < lines.length; i++) {
                    int c = lines[i].indexOf(':');
                    if (c <= 0) continue;
                    headers.put(lines[i].substring(0, c).trim().toLowerCase(Locale.US),
                            lines[i].substring(c + 1).trim());
                }
                int len = 0;
                try {
                    len = Integer.parseInt(headers.getOrDefault("content-length", "0"));
                } catch (Throwable ignored) {
                }
                if (len < 0 || len > 512 * 1024) {
                    respond(sock, 413, "Payload Too Large");
                    return;
                }
                byte[] body = new byte[len];
                int off = 0;
                while (off < len) {
                    int n = in.read(body, off, len - off);
                    if (n <= 0) break;
                    off += n;
                }
                respond(sock, 200, "OK");
                if (off <= 0) return;
                String xml = new String(body, 0, off, java.nio.charset.StandardCharsets.UTF_8);
                TransportStatus st = parseLastChange(xml);
                if (st != null) {
                    try {
                        listener.onEvent(st);
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable e) {
                Log.w(TAG, "GENA notify parse error: " + e.getClass().getSimpleName());
            }
        }

        private void respond(Socket sock, int code, String reason) {
            try {
                OutputStream os = sock.getOutputStream();
                String resp = "HTTP/1.1 " + code + " " + reason + "\r\n"
                        + "Content-Length: 0\r\nConnection: close\r\n\r\n";
                os.write(resp.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
                os.flush();
            } catch (Throwable ignored) {
            }
        }
    }

    private static final class RawHttpResp {
        int code;
        final Map<String, String> headers = new HashMap<>();
    }

    /**
     * 原生 Socket 发 SUBSCRIBE / UNSUBSCRIBE：Android HttpURLConnection 拒绝非标准 HTTP 方法。
     * 只解析响应状态行与响应头，不读取正文（GENA 订阅响应无正文）。
     */
    private static RawHttpResp rawHttpRequest(String method, String urlStr,
                                              Map<String, String> headers) throws Exception {
        URL u = new URL(urlStr);
        if (!"http".equalsIgnoreCase(u.getProtocol())) throw new java.io.IOException("unsupported scheme");
        String host = u.getHost();
        int port = u.getPort() > 0 ? u.getPort() : 80;
        String path = u.getFile();
        if (path == null || path.isEmpty()) path = "/";
        StringBuilder req = new StringBuilder(256);
        req.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
        req.append("HOST: ").append(host).append(':').append(port).append("\r\n");
        req.append("USER-AGENT: AgentOS-DLNA/1.0 UPnP/1.0\r\n");
        req.append("CONNECTION: close\r\n");
        req.append("CONTENT-LENGTH: 0\r\n");
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                req.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
            }
        }
        req.append("\r\n");
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress(host, port), 3000);
            sock.setSoTimeout(3000);
            OutputStream os = sock.getOutputStream();
            os.write(req.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
            os.flush();
            BufferedInputStream in = new BufferedInputStream(sock.getInputStream());
            ByteArrayOutputStream hb = new ByteArrayOutputStream();
            int state = 0;
            int b;
            while ((b = in.read()) != -1 && hb.size() < 16384) {
                hb.write(b);
                if (b == '\r' && (state == 0 || state == 2)) state++;
                else if (b == '\n' && (state == 1 || state == 3)) state++;
                else state = (b == '\r') ? 1 : 0;
                if (state == 4) break;
            }
            String head = new String(hb.toByteArray(), java.nio.charset.StandardCharsets.ISO_8859_1);
            String[] lines = head.split("\r\n|\n");
            RawHttpResp r = new RawHttpResp();
            if (lines.length == 0) throw new java.io.IOException("empty response");
            String[] first = lines[0].trim().split("\\s+");
            if (first.length >= 2) {
                try {
                    r.code = Integer.parseInt(first[1]);
                } catch (Throwable ignored) {
                }
            }
            for (int i = 1; i < lines.length; i++) {
                int c = lines[i].indexOf(':');
                if (c <= 0) continue;
                r.headers.put(lines[i].substring(0, c).trim().toLowerCase(Locale.US),
                        lines[i].substring(c + 1).trim());
            }
            return r;
        }
    }

    private static long parseTimeoutSeconds(String h) {
        if (h == null) return 0;
        Matcher m = Pattern.compile("Second-(\\d+)", Pattern.CASE_INSENSITIVE).matcher(h.trim());
        if (m.find()) {
            try {
                return Math.max(0, Long.parseLong(m.group(1)));
            } catch (Throwable ignored) {
            }
        }
        return 0;
    }

    private static ServerSocket bindCallbackSocket() {
        for (int p : EventSubscription.CALLBACK_PORTS) {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress("0.0.0.0", p));
                return s;
            } catch (Throwable ignored) {
            }
        }
        try {
            return new ServerSocket(0);
        } catch (Throwable e) {
            Log.w(TAG, "GENA callback bind failed: " + e.getClass().getSimpleName());
            return null;
        }
    }

    private static String randomHex(int bytes) {
        byte[] buf = new byte[bytes];
        new SecureRandom().nextBytes(buf);
        StringBuilder sb = new StringBuilder(bytes * 2);
        for (byte x : buf) sb.append(String.format(Locale.US, "%02x", x & 0xff));
        return sb.toString();
    }

    /**
     * 为指定接收端建立 AVTransport GENA 事件订阅；设备没有 eventSubURL 或回调端口不可用时返回 null。
     * 回调在后台线程触发，调用方需自行切主线程。
     */
    static EventSubscription subscribeEvents(String lanIp, Device d, EventListener listener) {
        if (d == null || listener == null) return null;
        if (d.avEventUrl == null || d.avEventUrl.isEmpty()) {
            Log.i(TAG, "GENA skipped: no eventSubURL, polling fallback");
            return null;
        }
        if (lanIp == null || lanIp.isEmpty()) lanIp = pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) return null;
        ServerSocket ss = bindCallbackSocket();
        if (ss == null) return null;
        String token = randomHex(8);
        String cb = "http://" + lanIp + ":" + ss.getLocalPort() + "/agentos-dlna/" + token + "/notify";
        EventSubscription sub = new EventSubscription(d, listener, ss, cb, token, ss.getLocalPort());
        Log.i(TAG, "GENA callback listening on :" + ss.getLocalPort());
        sub.start();
        return sub;
    }

    private static String eventVal(String xml, String name) {
        if (xml == null || xml.isEmpty() || name == null || name.isEmpty()) return "";
        // 3.5.113：兼容命名空间前缀（upnp:val）、大小写、单双引号；不写 val 时回退元素文本
        Pattern p = Pattern.compile("<(?:[A-Za-z0-9_.-]+:)?" + Pattern.quote(name)
                + "\\b[^>]*?(?:[A-Za-z0-9_.-]+:)?val\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        if (m.find()) {
            String v = m.group(1) != null ? m.group(1) : m.group(2);
            return unescXml(v == null ? "" : v.trim());
        }
        String t = tag(xml, name);
        return t == null ? "" : t.trim();
    }

    private static String normTransportState(String raw) {
        String s = raw == null ? "" : raw.trim().toUpperCase(Locale.US).replace('-', '_').replace(' ', '_');
        if ("PLAY".equals(s) || "PLAYING".equals(s)) return "PLAYING";
        if ("PAUSE".equals(s) || "PAUSED".equals(s) || "PAUSED_PLAYBACK".equals(s)) return "PAUSED_PLAYBACK";
        if ("STOP".equals(s) || "STOPPED".equals(s)) return "STOPPED";
        if ("TRANSITION".equals(s) || "TRANSITIONING".equals(s) || "BUFFERING".equals(s)) return "TRANSITIONING";
        if ("NO_MEDIA".equals(s) || "NO_MEDIA_PRESENT".equals(s)) return "NO_MEDIA_PRESENT";
        return s;
    }

    static TransportStatus parseLastChange(String body) {
        if (body == null || body.isEmpty()) return null;
        String lc = tag(body, "LastChange");
        if (lc.isEmpty()) lc = body;
        for (int i = 0; i < 3 && (lc.contains("&lt;") || lc.contains("&quot;") || lc.contains("&amp;lt;")); i++) {
            lc = unescXml(lc);
        }
        String state = firstNonEmpty(eventVal(lc, "TransportState"), eventVal(lc, "CurrentTransportState"));
        if (state.isEmpty()) return null;
        TransportStatus st = new TransportStatus();
        st.ok = true;
        st.state = normTransportState(state);
        String rel = firstNonEmpty(eventVal(lc, "RelativeTimePosition"),
                eventVal(lc, "CurrentTrackPosition"), eventVal(lc, "RelativeTime"));
        if (!rel.isEmpty()) {
            st.positionOk = true;
            st.positionMs = Math.max(0, parseTimeMs(rel));
        }
        String dur = firstNonEmpty(eventVal(lc, "CurrentTrackDuration"),
                eventVal(lc, "CurrentMediaDuration"), eventVal(lc, "Duration"));
        if (!dur.isEmpty()) st.durationMs = Math.max(0, parseTimeMs(dur));
        st.currentUri = firstNonEmpty(eventVal(lc, "CurrentTrackURI"), eventVal(lc, "AVTransportURI"));
        if ("STOPPED".equals(st.state) || "NO_MEDIA_PRESENT".equals(st.state)) {
            st.ended = nearEnd(st.positionMs, st.durationMs);
        }
        return st;
    }

    // ------------------------------------------------------------------
    // 解析辅助
    // ------------------------------------------------------------------

    private static String firstNonEmpty(String... arr) {
        for (String s : arr) if (s != null && !s.isEmpty()) return s;
        return "";
    }

    static String tag(String xml, String name) {
        if (xml == null || xml.isEmpty() || name == null || name.isEmpty()) return "";
        Pattern p = Pattern.compile("<(?:[A-Za-z0-9_.-]+:)?" + Pattern.quote(name)
                + "(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[A-Za-z0-9_.-]+:)?" + Pattern.quote(name) + ">",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        if (!m.find()) return "";
        String v = m.group(1);
        // 去掉可能的内层 CDATA
        if (v.startsWith("<![CDATA[") && v.endsWith("]]>")) v = v.substring(9, v.length() - 3);
        return unescXml(v.trim());
    }

    static String formatHms(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000L;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
    }

    static long parseTimeMs(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.isEmpty() || s.startsWith("-")) return 0;
        String[] p = s.split(":");
        try {
            if (p.length == 3) {
                return (Long.parseLong(p[0].trim()) * 3600L
                        + Long.parseLong(p[1].trim()) * 60L
                        + Math.round(Double.parseDouble(p[2].trim()))) * 1000L;
            }
            if (p.length == 2) {
                return (Long.parseLong(p[0].trim()) * 60L
                        + Math.round(Double.parseDouble(p[1].trim()))) * 1000L;
            }
            return Math.round(Double.parseDouble(s) * 1000L);
        } catch (Throwable e) {
            return 0;
        }
    }
}