package com.agentos.vmprobe;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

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
import java.net.SocketTimeoutException;
import java.net.URL;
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
final class DlnaSender {

    private static final String TAG = "DlnaSender";
    private static final String SSDP_ADDR = "239.255.255.250";
    private static final int SSDP_PORT = 1900;
    private static final String ST_DMR = "urn:schemas-upnp-org:device:MediaRenderer:1";
    private static final int SOAP_TIMEOUT_MS = 5000;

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
        String rcControlUrl = "";
        String rcServiceType = "";
        String rcScpdUrl = "";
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
        List<String> candidates = new ArrayList<>();
    }

    static final class TransportStatus {
        boolean ok;
        String error = "";
        String state = "";
        long positionMs;
        long durationMs;
        String currentUri = "";
        boolean positionOk;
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
                Set<String> seenIp = new LinkedHashSet<>();
                for (LocalIf li : locals) {
                    String ip = li.addr.getHostAddress();
                    if (ip != null && seenIp.add(ip) && targets.size() < 4) targets.add(li);
                }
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
                        } catch (Throwable e) {
                            Log.w(TAG, "desc failed " + safeHost(loc) + ": " + e.getClass().getSimpleName());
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
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    ms.send(out);
                } catch (Throwable e) {
                    Log.w(TAG, "ssdp send failed: " + e.getClass().getSimpleName());
                    return;
                }
                long deadline = System.currentTimeMillis() + (collectMs > 0 ? collectMs : 650);
                byte[] buf = new byte[2048];
                while (System.currentTimeMillis() < deadline) {
                    DatagramPacket in = new DatagramPacket(buf, buf.length);
                    try {
                        ms.receive(in);
                    } catch (SocketTimeoutException te) {
                        break;
                    } catch (Throwable e) {
                        break;
                    }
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
                        if (collectMs > 0) break;
                    }
                }
            }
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

    private static List<Device> fetchDescription(String location) throws Exception {
        List<Device> out = new ArrayList<>();
        URL locUrl = new URL(location);
        HttpURLConnection conn = (HttpURLConnection) locUrl.openConnection();
        conn.setConnectTimeout(2500);
        conn.setReadTimeout(3000);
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
            NodeList devices = doc.getElementsByTagName("device");
            for (int i = 0; i < devices.getLength(); i++) {
                Node n = devices.item(i);
                if (!(n instanceof Element)) continue;
                Element el = (Element) n;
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
                NodeList svcs = el.getElementsByTagName("service");
                for (int j = 0; j < svcs.getLength(); j++) {
                    Node sn = svcs.item(j);
                    if (!(sn instanceof Element)) continue;
                    Element se = (Element) sn;
                    String st = childText(se, "serviceType");
                    String ctl = childText(se, "controlURL");
                    String scpd = childText(se, "SCPDURL");
                    if (st.contains(":service:AVTransport:") && !ctl.isEmpty()) {
                        d.avServiceType = st;
                        d.avControlUrl = resolve(locUrl, ctl);
                        d.avScpdUrl = resolve(locUrl, scpd);
                    } else if (st.contains(":service:RenderingControl:") && !ctl.isEmpty()) {
                        d.rcServiceType = st;
                        d.rcControlUrl = resolve(locUrl, ctl);
                        d.rcScpdUrl = resolve(locUrl, scpd);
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

    private static String childText(Element parent, String tag) {
        NodeList nl = parent.getElementsByTagName(tag);
        if (nl == null || nl.getLength() == 0) return "";
        String s = nl.item(0).getTextContent();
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
        Result r = new Result();
        if (controlUrl == null || controlUrl.isEmpty()) return Result.fail("设备缺少服务控制地址");
        HttpURLConnection conn = null;
        try {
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
            byte[] bytes = body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);

            URL u = new URL(controlUrl);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(SOAP_TIMEOUT_MS);
            conn.setReadTimeout(SOAP_TIMEOUT_MS);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
            conn.setRequestProperty("SOAPACTION", "\"" + serviceType + "#" + action + "\"");
            conn.setRequestProperty("Connection", "close");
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
                String ec = tag(r.body, "errorCode");
                String ed = tag(r.body, "errorDescription");
                r.error = "HTTP " + code + (ec.isEmpty() ? "" : " / " + ec)
                        + (ed.isEmpty() ? "" : " " + ed);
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

    private static Result callAv(Device d, String action, String... kv) {
        LinkedHashMap<String, String> args = new LinkedHashMap<>();
        args.put("InstanceID", "0");
        if (kv != null) {
            for (int i = 0; i + 1 < kv.length; i += 2) args.put(kv[i], kv[i + 1]);
        }
        return callRaw(d.avControlUrl, d.avServiceType, action, args);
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
        return callAv(d, "Seek", "Unit", "REL_TIME", "Target", formatHms(ms));
    }

    static Result getTransportInfo(Device d) {
        return callAv(d, "GetTransportInfo");
    }

    static Result getPositionInfo(Device d) {
        return callAv(d, "GetPositionInfo");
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
            long pos = parseTimeMs(firstNonEmpty(tag(pi.body, "RelTime"), tag(pi.body, "AbsTime"),
                    tag(pi.body, "TrackPosition"), tag(pi.body, "RelativeTimePosition")));
            long dur = parseTimeMs(firstNonEmpty(tag(pi.body, "TrackDuration"),
                    tag(pi.body, "CurrentMediaDuration")));
            st.positionMs = Math.max(0, pos);
            st.durationMs = Math.max(0, dur);
            st.currentUri = tag(pi.body, "TrackURI");
        } else {
            st.error = pi.error;
        }
        return st;
    }

    /**
     * 投递代理 URL：SetAVTransportURI → Play → Seek（起始进度 > 1.5s 时，失败再重试一次）。
     */
    static void cast(final Device d, final String proxyUrl, final String title,
                     final String mime, final long startMs, final CastCallback cb) {
        Thread t = new Thread(() -> {
            CastOutcome out = new CastOutcome();
            try {
                String metadata = buildDidl(title, proxyUrl, mime);
                Result set = callAv(d, "SetAVTransportURI",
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
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException ignored) {
                    }
                    Result sk = seek(d, startMs);
                    if (!sk.ok) {
                        try {
                            Thread.sleep(700);
                        } catch (InterruptedException ignored) {
                        }
                        sk = seek(d, startMs);
                    }
                    out.seekOk = sk.ok;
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

    private static String buildDidl(String title, String url, String mime) {
        String t = (title == null || title.trim().isEmpty()) ? "AgentOS 投屏" : title.trim();
        if (t.length() > 120) t = t.substring(0, 120);
        String m = (mime == null || mime.isEmpty()) ? "application/vnd.apple.mpegurl" : mime;
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" "
                + "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">"
                + "<item id=\"0\" parentID=\"-1\" restricted=\"1\">"
                + "<dc:title>" + escXml(t) + "</dc:title>"
                + "<upnp:class>object.item.videoItem</upnp:class>"
                + "<res protocolInfo=\"http-get:*:" + escXml(m) + ":*\">"
                + escXml(url) + "</res>"
                + "</item></DIDL-Lite>";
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
                + "(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[A-Za-z0-9_.-]+:)?" + Pattern.quote(name) + ">");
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