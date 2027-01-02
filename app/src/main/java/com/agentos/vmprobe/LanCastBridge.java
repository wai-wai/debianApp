package com.agentos.vmprobe;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 3.5.118：LanPortal 共享文件投屏桥接。
 *
 * <p>把内网服务台的「预览页投屏」接到 {@link CastService} / {@link DlnaSender}：
 * 设备发现走 SSDP（短缓存），启动时只接受服务端缓存的设备 UDN 与共享目录内文件，
 * 由 LanPortal 的只读随机 token 端点向电视提供直连 URL（不套 CastMediaProxy）。
 */
public final class LanCastBridge {

    private static final String TAG = "LanCastBridge";
    static final String PAGE_URL = "lanportal://cast";
    private static final long DEVICE_CACHE_MS = 15000L;
    private static final long DISCOVER_WAIT_MS = 5000L;
    private static final long TOKEN_TTL_MS = 6L * 60 * 60 * 1000;
    private static final long START_GRACE_MS = 20000L;
    /** 3.5.120：最近一次投屏结束记录的保留时长（便于页面区分自然播完/停止/失败/低电）。 */
    private static final long LAST_END_TTL_MS = 30000L;
    /** 3.5.126：连通性探测短 TTL 缓存，避免每次 1.5s SSDP 刷新都重复探测。 */
    private static final long PROBE_TTL_MS = 10000L;
    private static final int PROBE_CONNECT_MS = 800;
    /** 3.5.134：外挂字幕最大 2 MiB；状态查询短缓存 1200ms。 */
    private static final long SUBTITLE_MAX_BYTES = 2L * 1024 * 1024;
    private static final long SUBTITLE_STATUS_CACHE_MS = 1200L;
    private static final Set<String> SUBTITLE_EXTS =
            java.util.Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList("srt", "vtt", "ass", "ssa")));
    private static final SecureRandom RNG = new SecureRandom();

    private static final Object LOCK = new Object();
    private static final Object PROBE_LOCK = new Object();
    private static final Map<String, ProbeState> probeCache = new HashMap<>();
    private static List<DeviceInfo> cache = new ArrayList<>();
    private static Map<String, DlnaSender.Device> cacheDevices = new LinkedHashMap<>();
    private static long cacheAt;
    private static Active active;
    private static LastEnd lastEnd;
    /** 3.5.163：最近一次中断会话（保留旧 Active/token 以提供续播源，不视为当前正在投屏）。 */
    private static InterruptedState interrupted;
    private static boolean listenerRegistered;
    /** 3.5.138：应用上下文（后台同步线程记录历史用），与会话生命周期无关。 */
    private static Context appCtx;
    private static Thread syncThread;
    private static final Object SYNC_LOCK = new Object();
    /** 3.5.150：预载下发串行队列，保证旧 SetNext 不会晚于新覆盖请求到达接收端。 */
    private static final ExecutorService PREFETCH_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "dlna-next-prefetch");
        t.setDaemon(true);
        return t;
    });

    private static final class ProbeState {
        final boolean online;
        final int latencyMs;
        final long at;

        ProbeState(boolean online, int latencyMs, long at) {
            this.online = online;
            this.latencyMs = latencyMs;
            this.at = at;
        }
    }

    private LanCastBridge() {
    }

    public static final class DeviceInfo {
        public String name = "";
        public String ip = "";
        public String udn = "";
        public String model = "";
        /** 3.5.125：来自手动添加/持久化的设备。 */
        public boolean manual;
        /** 3.5.126：别名、原名与展示名（只增字段，不改旧字段语义）。 */
        public String originalName = "";
        public String alias = "";
        public String displayName = "";
        public String addr = "";
        public String location = "";
        /** 3.5.126：连通性/延迟/最近使用元数据。 */
        public boolean online;
        public int latencyMs = -1;
        public boolean lastUsed;
        public long lastUsedAt;
        /** 3.5.167：设备上次失败标记（如「上次连接超时 · 2 分钟前 · 可能被系统后台冻结」），无/过期为空。 */
        public String failureTag = "";
        /** 3.5.173：收藏（置顶）标记。 */
        public boolean favorite;
    }

    public static final class StartResult {
        public boolean ok;
        public int httpStatus = 200;
        public String error = "";
        public String token = "";
        public String url = "";
        public String filename = "";
        public String mime = "";
        public String kind = "";
        public String deviceName = "";
        public String deviceIp = "";
        public String udn = "";
        public long startMs;
        public boolean imageHint;
        /** 3.5.142：起始进度被忽略/修正标记与中文提示。 */
        public boolean startMsIgnored;
        public String startMsNote = "";
        /** 3.5.142：起始进度是否已在接收端落地 / 续播起始进度。 */
        public boolean startMsApplied;
        public long resumedFromMs;
        /** 3.5.120：当前投屏项路径与播放列表下标（-1 表示未知）。 */
        public String path = "";
        public int playlistIndex = -1;
        /** 3.5.134：外挂字幕回显（mode=auto/none/file；state 初始 loading/none）。 */
        public String subtitleMode = "none";
        public String subtitleName = "";
        public String subtitleState = "none";
        public String subtitleError = "";
        public boolean subtitleSupported = true;
    }

    /** 3.5.134：同目录候选字幕（供 LanPortal 投屏面板下拉）。 */
    public static final class SubtitleOption {
        public final String rel;
        public final String name;
        public final String mime;

        SubtitleOption(String rel, String name, String mime) {
            this.rel = rel;
            this.name = name;
            this.mime = mime;
        }
    }

    /** 3.5.134：字幕解析结果（error 非空表示 400 中文原因）。 */
    private static final class SubtitlePick {
        String mode = "none";
        File file;
        String name = "";
        String mime = "";
        String error;
    }

    public static final class TokenMedia {
        final File file;
        final String filename;
        final String mime;
        final String token;
        final long expiresAt;

        TokenMedia(File file, String filename, String mime, String token, long expiresAt) {
            this.file = file;
            this.filename = filename;
            this.mime = mime;
            this.token = token;
            this.expiresAt = expiresAt;
        }
    }

    private static final class Active {
        final TokenMedia media;
        final String url;
        final long startedAt;
        final String path;
        final String kind;
        String udn;
        int playlistIndex;
        // 3.5.138：完整播放列表快照（文件/相对路径/MIME 平行列表，可为空），用于接收端自动推进后继续预载再下一项。
        final List<File> playlistFiles;
        final List<String> playlistRels;
        final List<String> playlistMimes;
        final Map<String, Long> queueDurations = new HashMap<>();
        int queueRevision = 1;
        String manualNextRel = "";
        int prefetchGen = 0;
        String mode;
        final String histId;
        final String lanIp;
        final int portalPort;
        // 3.5.134：当前会话登记的唯一外挂字幕（可为 null）。
        final String subtitleMode;
        final File subtitleFile;
        final String subtitleName;
        final String subtitleMime;
        final String subtitleLang;
        final String subtitleToken;
        String subtitleState;
        String subtitleError;
        boolean subtitleSupported;
        long subtitleCheckedAt;
        // 3.5.137：预载下一集（标准 SetNextAVTransportURI）登记的第二路 token 媒体与字幕（可为 null）。
        TokenMedia nextMedia;
        String nextUrl = "";
        String nextRel = "";
        String nextTitle = "";
        File nextSubtitleFile;
        String nextSubtitleName = "";
        String nextSubtitleMime = "";
        String nextSubtitleToken = "";
        String nextSubtitleUrl = "";
        // 3.5.138：预载下发结果与接收端能力；lastPromotedUri 防止重复推进/重复历史。
        boolean prefetchOk;
        boolean nextSupported = true;
        String lastPromotedUri = "";
        /** 3.5.165：由投屏历史换设备续播发起，销毁/结束时不得清理 3.5.164 中断上下文。 */
        boolean historySwitch;
        /** 3.5.169：本集播完停止模式——不向接收端预载下一项并清除已预载 Next，仅当前项自然结束后停止。 */
        boolean sleepEndOfItem;

        Active(TokenMedia media, String url, long startedAt, String path, String kind, String udn, int playlistIndex,
               String subtitleMode, File subtitleFile, String subtitleName, String subtitleMime,
               String subtitleLang, String subtitleToken,
               List<File> playlistFiles, List<String> playlistRels, List<String> playlistMimes,
               String mode, String histId, String lanIp, int portalPort) {
            this.media = media;
            this.url = url;
            this.startedAt = startedAt;
            this.path = path == null ? "" : path;
            this.kind = kind == null ? "" : kind;
            this.udn = udn == null ? "" : udn;
            this.playlistIndex = playlistIndex;
            this.playlistFiles = playlistFiles == null ? new ArrayList<File>() : new ArrayList<>(playlistFiles);
            this.playlistRels = playlistRels == null ? new ArrayList<String>() : new ArrayList<>(playlistRels);
            this.playlistMimes = playlistMimes == null ? new ArrayList<String>() : new ArrayList<>(playlistMimes);
            this.mode = mode == null ? "seq" : mode;
            this.histId = histId == null ? "" : histId;
            this.lanIp = lanIp == null ? "" : lanIp;
            this.portalPort = portalPort;
            this.subtitleMode = subtitleMode == null ? "none" : subtitleMode;
            this.subtitleFile = subtitleFile;
            this.subtitleName = subtitleName == null ? "" : subtitleName;
            this.subtitleMime = subtitleMime == null ? "" : subtitleMime;
            this.subtitleLang = subtitleLang == null || subtitleLang.isEmpty() ? "zh-CN" : subtitleLang;
            this.subtitleToken = subtitleToken == null ? "" : subtitleToken;
            this.subtitleState = "none";
            this.subtitleError = "";
            this.subtitleSupported = true;
            this.subtitleCheckedAt = 0;
        }
    }

    /** 3.5.120：最近一次投屏结束记录。 */
    private static final class LastEnd {
        final String reason;
        final long at;
        final String title;
        final String path;
        final String detail;
        final String advice;

        LastEnd(String reason, long at, String title, String path) {
            this(reason, at, title, path, "", "");
        }

        LastEnd(String reason, long at, String title, String path, String detail, String advice) {
            this.reason = reason;
            this.at = at;
            this.title = title == null ? "" : title;
            this.path = path == null ? "" : path;
            this.detail = detail == null ? "" : detail;
            this.advice = advice == null ? "" : advice;
        }
    }

    /** 3.5.163：中断会话快照（保留 Active/令牌供续播，并记录中断时的位置/时长/播放态/音量）。 */
    private static final class InterruptedState {
        final Active active;
        final long at;
        final long posMs;
        final long durMs;
        final boolean paused;
        final int volume;
        final boolean volumeKnown;
        final boolean muted;
        final String reason;
        final String deviceName;
        final String deviceIp;
        final DlnaSender.Device oldDevice;

        InterruptedState(Active a, CastService.EndInfo end, String devName, String devIp, DlnaSender.Device oldDev) {
            this.active = a;
            this.at = end == null || end.at <= 0 ? System.currentTimeMillis() : end.at;
            this.posMs = end == null ? 0L : Math.max(0L, end.posMs);
            this.durMs = end == null ? 0L : Math.max(0L, end.durMs);
            this.paused = end != null && end.paused;
            this.volume = end == null ? -1 : end.volume;
            this.volumeKnown = end != null && end.volumeKnown;
            this.muted = end != null && end.muted;
            this.reason = end == null ? "" : safeStr(end.reason);
            this.deviceName = devName == null ? "" : devName;
            this.deviceIp = devIp == null ? "" : devIp;
            this.oldDevice = oldDev;
        }
    }

    static List<DeviceInfo> discover(Context ctx, boolean refresh) {
        return discover(ctx, refresh, false);
    }

    /** 3.5.174：只读最近一次设备发现结果（供诊断报告使用，不触发 SSDP/阻塞 probe）。 */
    static List<DeviceInfo> cachedDeviceInfos() {
        synchronized (LOCK) {
            return new ArrayList<>(cache);
        }
    }

    /** 3.5.126：refresh 为 false 时可命中 15s 设备缓存；forceProbe 为 true 时忽略 10s 连通性缓存。 */
    static List<DeviceInfo> discover(Context ctx, boolean refresh, boolean forceProbe) {
        long now = System.currentTimeMillis();
        synchronized (LOCK) {
            if (!refresh && !forceProbe && !cache.isEmpty() && now - cacheAt < DEVICE_CACHE_MS) {
                return new ArrayList<>(cache);
            }
        }
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<List<DlnaSender.Device>> foundRef = new AtomicReference<>();
        DlnaSender.discover(ctx, (devices, error) -> {
            foundRef.set(devices == null ? new ArrayList<>() : new ArrayList<>(devices));
            latch.countDown();
        });
        try {
            latch.await(DISCOVER_WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        List<DlnaSender.Device> found = foundRef.get();
        if (found == null) found = new ArrayList<>();
        // 3.5.125：SSDP + 手动直连合并去重；3.5.126：别名/上次设备/连通性检测与排序
        found = prepareDevices(ctx, found, forceProbe);
        List<DeviceInfo> infos = new ArrayList<>();
        Map<String, DlnaSender.Device> map = new LinkedHashMap<>();
        for (DlnaSender.Device d : found) {
            if (d == null || d.avControlUrl == null || d.avControlUrl.isEmpty()) continue;
            String udn = d.udn == null ? "" : d.udn;
            if (udn.isEmpty()) udn = d.location == null ? "" : d.location;
            if (udn.isEmpty()) continue;
            DeviceInfo info = toInfo(ctx, d);
            infos.add(info);
            map.put(udn, d);
            if (d.udn != null && !d.udn.isEmpty()) map.put(d.udn, d);
        }
        if (infos.isEmpty()) {
            // 3.5.120：AVD/后台场景 SSDP 可能瞬时失败（send IOException / 无应答）；
            // 空结果不覆盖已有缓存，避免正在自动连播时按上次设备启动被误判为“设备不在列表”。
            synchronized (LOCK) {
                if (!cache.isEmpty()) {
                    cacheAt = System.currentTimeMillis();
                    return new ArrayList<>(cache);
                }
            }
        }
        synchronized (LOCK) {
            cache = infos;
            cacheDevices = map;
            cacheAt = System.currentTimeMillis();
        }
        return new ArrayList<>(infos);
    }

    /** 3.5.125：SiteView 投屏设备弹层使用，返回 SSDP + 手动直连合并后的完整设备列表。 */
    static void discoverDevices(Context ctx, DlnaSender.DiscoveryCallback cb) {
        discoverDevices(ctx, false, cb);
    }

    static void discoverDevices(Context ctx, boolean forceProbe, DlnaSender.DiscoveryCallback cb) {
        DlnaSender.discover(ctx, (devices, error) -> {
            List<DlnaSender.Device> merged = prepareDevices(ctx, devices, forceProbe);
            try {
                cb.onDone(merged, error);
            } catch (Throwable ignored) {
            }
        });
    }

    /** 3.5.126：合并手动/自动设备、注入上次设备快照、并发短超时探测连通性并稳定排序。 */
    static List<DlnaSender.Device> prepareDevices(Context ctx, List<DlnaSender.Device> discovered,
                                                  boolean forceProbe) {
        List<DlnaSender.Device> merged = CastManualStore.merge(ctx, discovered);
        probeDevices(merged, forceProbe);
        sortDevices(ctx, merged);
        return merged;
    }

    private static void probeDevices(List<DlnaSender.Device> list, boolean forceProbe) {
        if (list == null || list.isEmpty()) return;
        long now = System.currentTimeMillis();
        List<DlnaSender.Device> need = new ArrayList<>();
        for (DlnaSender.Device d : list) {
            if (d == null) continue;
            String key = CastManualStore.keyOf(d);
            if (key.isEmpty()) continue;
            ProbeState cached;
            synchronized (PROBE_LOCK) {
                cached = probeCache.get(key);
            }
            if (!forceProbe && cached != null && now - cached.at < PROBE_TTL_MS) {
                d.online = cached.online;
                d.latencyMs = cached.latencyMs;
            } else {
                need.add(d);
            }
        }
        if (need.isEmpty()) return;
        final long probeAt = System.currentTimeMillis();
        final CountDownLatch latch = new CountDownLatch(need.size());
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(8, need.size()), r -> {
            Thread t = new Thread(r, "cast-probe");
            t.setDaemon(true);
            return t;
        });
        for (DlnaSender.Device d : need) {
            pool.execute(() -> {
                try {
                    long t0 = System.nanoTime();
                    boolean ok = probeTcp(d);
                    int ms = ok ? Math.max(1, (int) Math.round((System.nanoTime() - t0) / 1_000_000.0)) : -1;
                    String key = CastManualStore.keyOf(d);
                    if (!key.isEmpty()) {
                        synchronized (PROBE_LOCK) {
                            probeCache.put(key, new ProbeState(ok, ms, probeAt));
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        try {
            latch.await(1200, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        pool.shutdownNow();
        for (DlnaSender.Device d : need) {
            String key = CastManualStore.keyOf(d);
            ProbeState st = null;
            synchronized (PROBE_LOCK) {
                ProbeState p = probeCache.get(key);
                if (p != null && p.at >= probeAt) st = p;
            }
            if (st != null) {
                d.online = st.online;
                d.latencyMs = st.latencyMs;
            } else {
                d.online = false;
                d.latencyMs = -1;
            }
        }
    }

    /** 轻量 TCP 连通性探测（800ms 连接超时，并发执行不阻塞 UI；结果短 TTL 缓存）。 */
    private static boolean probeTcp(DlnaSender.Device d) {
        if (d == null) return false;
        String host = "";
        int port = -1;
        String url = d.location != null && !d.location.isEmpty() ? d.location : d.avControlUrl;
        if (url != null && !url.isEmpty()) {
            try {
                URL u = new URL(url);
                host = u.getHost() == null ? "" : u.getHost();
                port = u.getPort();
                if (port <= 0) port = "https".equalsIgnoreCase(u.getProtocol()) ? 443 : 80;
            } catch (Throwable ignored) {
            }
        }
        if (host.isEmpty() && d.ip != null) host = d.ip;
        if (host.isEmpty() || port <= 0) return false;
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), PROBE_CONNECT_MS);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** 3.5.173：主 App 设备弹层收藏切换后无需重新 SSDP，按同一稳定策略立即重排当前列表。 */
    static void resortDevices(Context ctx, List<DlnaSender.Device> list) {
        sortDevices(ctx, list);
    }

    private static void sortDevices(Context ctx, List<DlnaSender.Device> list) {
        if (list == null || list.size() < 2) return;
        final List<String> favs = CastManualStore.favoriteKeys(ctx);
        Collections.sort(list, (a, b) -> {
            if (a == null || b == null) return a == null ? (b == null ? 0 : 1) : -1;
            String na = a.alias == null || a.alias.isEmpty() ? a.displayName() : a.alias;
            String nb = b.alias == null || b.alias.isEmpty() ? b.displayName() : b.alias;
            CastFavoritePolicy.RankItem ra = new CastFavoritePolicy.RankItem(
                    CastManualStore.keyOf(a), na, a.online,
                    CastFavoritePolicy.contains(favs, CastManualStore.keyOf(a)),
                    a.lastUsed, a.lastUsedAt, a.latencyMs);
            CastFavoritePolicy.RankItem rb = new CastFavoritePolicy.RankItem(
                    CastManualStore.keyOf(b), nb, b.online,
                    CastFavoritePolicy.contains(favs, CastManualStore.keyOf(b)),
                    b.lastUsed, b.lastUsedAt, b.latencyMs);
            return CastFavoritePolicy.compareRank(ra, rb);
        });
    }

    private static void clearProbeCache() {
        synchronized (PROBE_LOCK) {
            probeCache.clear();
        }
    }

    private static void invalidateDeviceCache() {
        synchronized (LOCK) {
            cacheAt = 0;
        }
        clearProbeCache();
    }

    static final class ManualResult {
        public boolean ok;
        public int httpStatus = 200;
        public boolean duplicate;
        public boolean updated;
        public String error = "";
        public String message = "";
        public DeviceInfo device;
    }

    static final class RenameResult {
        public boolean ok;
        public int httpStatus = 200;
        public boolean cleared;
        public boolean unchanged;
        public String error = "";
        public String message = "";
        public String key = "";
        public String alias = "";
    }

    /** 3.5.173：收藏切换结果（供原生 UI 与 LanPortal 共用）。 */
    static final class FavoriteResult {
        public boolean ok;
        public int httpStatus = 200;
        public boolean favorite;
        public boolean changed;
        public String error = "";
        public String message = "";
        public String key = "";
    }

    private static DeviceInfo toInfo(Context ctx, DlnaSender.Device d) {
        if (d == null) return null;
        DeviceInfo info = new DeviceInfo();
        String orig = d.displayName();
        String alias = d.alias != null && !d.alias.isEmpty() ? d.alias : CastManualStore.aliasOfDevice(ctx, d);
        info.name = orig;
        info.originalName = orig;
        info.alias = alias == null ? "" : alias;
        info.displayName = info.alias.isEmpty() ? orig : info.alias;
        info.ip = d.ip == null ? "" : d.ip;
        String udn = d.udn == null ? "" : d.udn;
        if (udn.isEmpty()) udn = d.location == null ? "" : d.location;
        info.udn = udn;
        info.model = d.modelName == null ? "" : d.modelName;
        info.manual = d.manual || CastManualStore.isManual(ctx, d);
        info.addr = CastManualStore.deviceAddressText(d);
        info.location = d.location == null ? "" : d.location;
        info.online = d.online;
        info.latencyMs = d.latencyMs;
        info.lastUsed = d.lastUsed;
        info.lastUsedAt = d.lastUsedAt;
        try {
            info.favorite = CastManualStore.isFavorite(ctx, d);
        } catch (Throwable ignored) {
            info.favorite = false;
        }
        try {
            info.failureTag = CastFailureStore.tagForDevice(ctx, d, System.currentTimeMillis());
        } catch (Throwable ignored) {
            info.failureTag = "";
        }
        return info;
    }

    /** 3.5.125：手动添加 IP / IP:端口 的投屏设备（主动探测 desc.xml 并持久化）。 */
    static ManualResult addManualDevice(Context ctx, String input) {
        ManualResult r = new ManualResult();
        CastManualStore.AddResult ar = CastManualStore.add(ctx, input);
        if (!ar.ok) {
            r.ok = false;
            r.httpStatus = ar.httpStatus;
            r.error = ar.error == null ? "添加设备失败" : ar.error;
            return r;
        }
        invalidateDeviceCache();
        r.ok = true;
        r.duplicate = ar.duplicate;
        ar.device.online = true;
        r.device = toInfo(ctx, ar.device);
        r.message = ar.duplicate ? "设备已存在，已更新" : "已添加设备";
        Log.i(TAG, "manual add ok name=" + (r.device == null ? "" : r.device.name)
                + " duplicate=" + r.duplicate);
        return r;
    }

    /** 3.5.126：编辑手动设备 IP/端口，探测成功才替换，失败保留旧记录并返回中文错误。 */
    static ManualResult updateManualDevice(Context ctx, String udn, String input) {
        ManualResult r = new ManualResult();
        CastManualStore.AddResult ar = CastManualStore.update(ctx, udn, input);
        if (!ar.ok) {
            r.ok = false;
            r.httpStatus = ar.httpStatus;
            r.error = ar.error == null ? "更新设备地址失败" : ar.error;
            return r;
        }
        invalidateDeviceCache();
        r.ok = true;
        r.updated = ar.updated;
        r.duplicate = false;
        ar.device.online = true;
        r.device = toInfo(ctx, ar.device);
        r.message = "已更新设备地址";
        Log.i(TAG, "manual update ok udn=" + udn + " new=" + (r.device == null ? "" : r.device.udn));
        return r;
    }

    /** 3.5.126：设置/清空设备别名（自动/手动统一按 UDN 优先 key 持久化）。 */
    static RenameResult renameDevice(Context ctx, String udn, String alias) {
        RenameResult r = new RenameResult();
        CastManualStore.RenameResult sr = CastManualStore.rename(ctx, udn, alias);
        if (!sr.ok) {
            r.ok = false;
            r.httpStatus = sr.httpStatus;
            r.error = sr.error == null ? "设置别名失败" : sr.error;
            return r;
        }
        synchronized (LOCK) {
            cacheAt = 0;
        }
        r.ok = true;
        r.key = sr.key;
        r.alias = sr.alias;
        r.cleared = sr.cleared;
        r.unchanged = sr.unchanged;
        r.message = sr.message;
        Log.i(TAG, "rename ok key=" + sr.key + " aliasLen=" + (sr.alias == null ? 0 : sr.alias.length()));
        return r;
    }

    /** 3.5.173：收藏/取消收藏/切换（desiredRaw=1 收藏、0 取消、空=切换）；未知/非法 key 中文错误不崩溃。 */
    static FavoriteResult favoriteDevice(Context ctx, String udn, String desiredRaw) {
        FavoriteResult r = new FavoriteResult();
        if (ctx == null) {
            r.httpStatus = 500;
            r.error = "应用上下文不可用";
            return r;
        }
        String raw = udn == null ? "" : udn.trim();
        if (raw.isEmpty()) {
            r.httpStatus = 400;
            r.error = "缺少要收藏的设备标识（UDN）";
            return r;
        }
        if (raw.length() > CastFavoritePolicy.MAX_KEY_LEN) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        String key = CastFavoritePolicy.normalizeKey(raw);
        if (key.isEmpty()) {
            r.httpStatus = 400;
            r.error = "设备标识不合法";
            return r;
        }
        Boolean desired = null;
        String d = desiredRaw == null ? "" : desiredRaw.trim().toLowerCase(Locale.ROOT);
        if (!d.isEmpty()) {
            if ("1".equals(d) || "true".equals(d) || "on".equals(d) || "yes".equals(d) || "fav".equals(d)) desired = Boolean.TRUE;
            else if ("0".equals(d) || "false".equals(d) || "off".equals(d) || "no".equals(d) || "unfav".equals(d)) desired = Boolean.FALSE;
            else {
                r.httpStatus = 400;
                r.error = "收藏状态参数不合法，请使用 favorite=1 或 0";
                return r;
            }
        }
        // 解析当前设备：优先手动/上次/已收藏 key；其次使用已缓存设备列表（不主动重新 SSDP，超时短）。
        boolean known = CastManualStore.hasKnownKey(ctx, key);
        boolean currentFav = CastManualStore.isFavoriteKey(ctx, key);
        String canonical = key;
        try {
            List<DeviceInfo> infos = discover(ctx, false, false);
            if (infos != null) {
                for (DeviceInfo i : infos) {
                    if (i == null) continue;
                    boolean match = key.equalsIgnoreCase(safeStr(i.udn))
                            || (!safeStr(i.location).isEmpty() && key.equals(safeStr(i.location)))
                            || (!safeStr(i.addr).isEmpty() && key.equals(safeStr(i.addr)));
                    if (match) {
                        known = true;
                        currentFav = i.favorite;
                        if (!safeStr(i.udn).isEmpty()) canonical = safeStr(i.udn);
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (!known) {
            r.httpStatus = 404;
            r.error = "未找到该投屏设备，可能已离线或被删除，请刷新设备列表后重试";
            return r;
        }
        boolean target = desired != null ? desired : !currentFav;
        CastManualStore.FavoriteResult sr = CastManualStore.setFavorite(ctx, canonical, target);
        r.ok = sr.ok;
        r.httpStatus = sr.httpStatus;
        r.favorite = sr.favorite;
        r.changed = sr.changed;
        r.key = sr.key;
        r.error = sr.error == null ? "" : sr.error;
        r.message = sr.message == null ? "" : sr.message;
        if (r.ok) {
            synchronized (LOCK) {
                cacheAt = 0;
            }
            if (r.message.isEmpty()) r.message = target ? "已收藏并置顶" : "已取消收藏";
        }
        Log.i(TAG, "favorite device key=" + safeStr(r.key) + " favorite=" + r.favorite + " changed=" + r.changed + " ok=" + r.ok);
        return r;
    }

    /** 3.5.125：删除手动添加的设备（按 UDN/location/控制地址匹配）。 */
    static boolean removeManualDevice(Context ctx, String key) {
        boolean removed = CastManualStore.remove(ctx, key);
        if (removed) {
            invalidateDeviceCache();
        }
        return removed;
    }

    static StartResult startCast(Context ctx, File file, String rel, String mime, String kind,
                                 long startMs, String udn, String lanIp, int portalPort, int playlistIndex,
                                 String subtitleRaw, File nextFile, String nextRel,
                                 String nextMimeArg, String nextKindArg,
                                 List<File> playlistFiles, List<String> playlistRels,
                                 List<String> playlistMimes, String mode) {
        return startCast(ctx, file, rel, mime, kind, startMs, udn, lanIp, portalPort, playlistIndex,
                subtitleRaw, nextFile, nextRel, nextMimeArg, nextKindArg,
                playlistFiles, playlistRels, playlistMimes, mode, null);
    }

    /** 3.5.163：带中断续播计划（暂停态/音量/静音/历史线索）的投屏启动；plan=null 与旧行为一致。 */
    static StartResult startCast(Context ctx, File file, String rel, String mime, String kind,
                                 long startMs, String udn, String lanIp, int portalPort, int playlistIndex,
                                 String subtitleRaw, File nextFile, String nextRel,
                                 String nextMimeArg, String nextKindArg,
                                 List<File> playlistFiles, List<String> playlistRels,
                                 List<String> playlistMimes, String mode,
                                 CastDeviceSwitchPolicy.Plan resumePlan) {
        StartResult r = new StartResult();
        r.filename = file == null ? "" : file.getName();
        r.mime = mime == null ? "" : mime;
        r.kind = kind == null ? "" : kind;
        r.imageHint = "image".equals(r.kind);
        r.path = rel == null ? "" : rel;
        r.playlistIndex = playlistIndex < 0 ? -1 : playlistIndex;
        // 3.5.142：校验/夹取起始进度（负数忽略、超上限夹取、图片强制 0），非法值不抛错、给中文提示。
        CastResumePolicy.StartSpec spec = CastResumePolicy.normalizeStartMs(startMs, r.kind);
        r.startMs = spec.startMs;
        r.startMsIgnored = spec.ignored;
        r.startMsNote = spec.note;
        final String histId = resumePlan != null && !safeStr(resumePlan.histId).isEmpty()
                ? resumePlan.histId : CastHistoryStore.newId("lp");
        final boolean preserveHistoryOnFail = resumePlan != null && resumePlan.fromHistory;
        final long histStartAt = System.currentTimeMillis();
        if (ctx == null || file == null || !file.isFile() || mime == null || mime.isEmpty()
                || kind == null || kind.isEmpty() || udn == null || udn.isEmpty()) {
            r.httpStatus = 400;
            r.error = "投屏参数不完整";
            return r;
        }
        // 3.5.134：解析外挂字幕（图片/音频强制 none；非法/越界/超限返回 400 中文原因）。
        SubtitlePick pick = resolveSubtitle(file, rel, r.kind, subtitleRaw);
        if (pick.error != null) {
            r.httpStatus = 400;
            r.error = pick.error;
            r.subtitleMode = "none";
            if (!preserveHistoryOnFail) recordLanFail(ctx, histId, r, "", "", udn, histStartAt, "failed", r.error);
            return r;
        }
        if (PowerGuard.castBlockedByPower(ctx)) {
            r.httpStatus = 409;
            r.error = "低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试";
            if (!preserveHistoryOnFail) recordLanFail(ctx, histId, r, "", "", udn, histStartAt, "low_battery", r.error);
            return r;
        }
        CastService.Snapshot cur = CastService.currentSnapshot();
        if (cur != null && cur.active) {
            r.httpStatus = 409;
            r.error = "已有投屏会话进行中，请先停止当前投屏";
            if (!preserveHistoryOnFail) recordLanFail(ctx, histId, r, "", "", udn, histStartAt, "failed", r.error);
            return r;
        }
        String ip = lanIp == null ? "" : lanIp.trim();
        if (ip.isEmpty() || "手机IP".equals(ip)) ip = DlnaSender.pickLanIp();
        if (ip == null || ip.isEmpty() || portalPort <= 0) {
            r.httpStatus = 503;
            r.error = "未找到手机局域网地址或内网服务台未启动";
            if (!preserveHistoryOnFail) recordLanFail(ctx, histId, r, "", "", udn, histStartAt, "failed", r.error);
            return r;
        }
        DlnaSender.Device dev;
        synchronized (LOCK) {
            dev = cacheDevices.get(udn);
        }
        if (dev == null) {
            // 缓存过期或被清理：重新扫描一次（仍只使用服务端发现的设备）
            discover(ctx, true);
            synchronized (LOCK) {
                dev = cacheDevices.get(udn);
            }
        }
        if (dev == null) {
            // 3.5.125：手动直连设备即使缓存尚未刷新，也允许直接按 UDN/location 找到
            for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                if (m != null && deviceMatchesKey(m, udn)) {
                    dev = m;
                    break;
                }
            }
        }
        if (dev == null) {
            r.httpStatus = 404;
            r.error = "投屏设备不在当前搜索列表中，请重新搜索后再试";
            try { CastFailureStore.recordFailureKeys(ctx, java.util.Collections.singletonList(udn), r.error); } catch (Throwable ignored) {}
            if (!preserveHistoryOnFail) recordLanFail(ctx, histId, r, "", "", udn, histStartAt, "failed", r.error);
            return r;
        }
        String token = randomHex(16);
        String url = "http://" + ip + ":" + portalPort + "/castmedia/" + token + "/" + urlEncPath(r.filename);
        long expiresAt = System.currentTimeMillis() + TOKEN_TTL_MS;
        TokenMedia tm = new TokenMedia(file, r.filename, r.mime, token, expiresAt);
        String subToken = "";
        String subUrl = "";
        if (pick.file != null) {
            subToken = randomHex(16);
            subUrl = "http://" + ip + ":" + portalPort + "/castmedia/" + token + "/subtitle/"
                    + subToken + "/" + urlEncPath(pick.name);
        }
        // 3.5.138：规整播放列表快照（文件/相对路径/MIME 平行列表；长度对齐，非法项剔除）。
        List<File> plFiles = playlistFiles == null ? new ArrayList<File>() : new ArrayList<>(playlistFiles);
        List<String> plRels = playlistRels == null ? new ArrayList<String>() : new ArrayList<>(playlistRels);
        List<String> plMimes = playlistMimes == null ? new ArrayList<String>() : new ArrayList<>(playlistMimes);
        int plN = Math.min(Math.min(plFiles.size(), plRels.size()), plMimes.size());
        while (plFiles.size() > plN) plFiles.remove(plFiles.size() - 1);
        while (plRels.size() > plN) plRels.remove(plRels.size() - 1);
        while (plMimes.size() > plN) plMimes.remove(plMimes.size() - 1);
        String playMode = mode == null ? "seq" : mode.trim().toLowerCase(Locale.ROOT);
        if (!"seq".equals(playMode) && !"list".equals(playMode) && !"one".equals(playMode) && !"shuffle".equals(playMode)) {
            playMode = "seq";
        }
        // 3.5.138：播放列表可定位时，下一项按顺序/单曲/随机/列表循环策略计算，覆盖页面附带的 nextRel。
        if (plN > 0 && r.playlistIndex >= 0 && r.playlistIndex < plN) {
            int ni = CastQueuePolicy.nextIndexFor(plRels, r.playlistIndex, playMode, "");
            if (ni >= 0) {
                nextFile = plFiles.get(ni);
                nextRel = plRels.get(ni);
                nextMimeArg = plMimes.get(ni);
                nextKindArg = nextMimeArg == null ? "" : (nextMimeArg.startsWith("image/") ? "image"
                        : (nextMimeArg.startsWith("audio/") ? "audio" : "video"));
            }
        }
        // 3.5.137：解析预载下一集（第二路 token 媒体；字幕按 auto 同口径自动匹配，失败不阻断主投屏）。
        String nextUrl = "";
        TokenMedia nextTm = null;
        String nextSubToken = "";
        String nextSubUrl = "";
        File nextSubFile = null;
        String nextSubName = "";
        String nextSubMime = "";
        String nextKind = "";
        String nextMime = "";
        String nextFilename = "";
        boolean hasNext = nextFile != null && nextFile.isFile() && nextRel != null && !nextRel.trim().isEmpty();
        SubtitlePick nextPick = null;
        if (hasNext) {
            nextKind = nextKindArg;
            nextMime = nextMimeArg;
            nextFilename = nextFile.getName();
            nextPick = resolveSubtitle(nextFile, nextRel, nextKind, "auto");
            if (nextPick.error == null) {
                String nextToken = randomHex(16);
                nextUrl = "http://" + ip + ":" + portalPort + "/castmedia/" + nextToken + "/" + urlEncPath(nextFilename);
                nextTm = new TokenMedia(nextFile, nextFilename, nextMime, nextToken, expiresAt);
                if (nextPick.file != null) {
                    nextSubToken = randomHex(16);
                    nextSubUrl = "http://" + ip + ":" + portalPort + "/castmedia/" + nextToken + "/subtitle/"
                            + nextSubToken + "/" + urlEncPath(nextPick.name);
                    nextSubFile = nextPick.file;
                    nextSubName = nextPick.name;
                    nextSubMime = nextPick.mime;
                }
            } else {
                nextPick = null;
            }
        }
        synchronized (LOCK) {
            active = new Active(tm, url, System.currentTimeMillis(), rel, r.kind, udn, r.playlistIndex,
                    pick.mode, pick.file, pick.name, pick.mime, "zh-CN", subToken,
                    plFiles, plRels, plMimes, playMode, histId, ip, portalPort);
            active.historySwitch = resumePlan != null && resumePlan.fromHistory;
            active.subtitleState = pick.file != null ? "loading" : "none";
            if (nextTm != null) {
                active.nextMedia = nextTm;
                active.nextUrl = nextUrl;
                active.nextRel = nextRel == null ? "" : nextRel;
                active.nextTitle = nextFilename;
                active.nextSubtitleFile = nextSubFile;
                active.nextSubtitleName = nextSubName;
                active.nextSubtitleMime = nextSubMime;
                active.nextSubtitleToken = nextSubToken;
                active.nextSubtitleUrl = nextSubUrl;
            }
            lastEnd = null;
            if (resumePlan == null) interrupted = null;
        }
        appCtx = ctx;
        ensureEndListener();
        ensureSyncThread();
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = url;
        info.kind = r.kind;
        info.title = r.filename;
        info.pageUrl = PAGE_URL;
        info.currentMs = r.startMs;
        info.durationMs = 0;
        info.subtitleUrl = subUrl;
        info.subtitleName = pick.name;
        info.subtitleMime = pick.mime;
        info.subtitleLang = "zh-CN";
        info.subtitleEncoding = "auto";
        boolean started;
        if (resumePlan != null) {
            started = CastService.startCastDirectWithResume(ctx, info, dev, r.mime, PAGE_URL, r.filename,
                    "lanportal", r.path, histId, r.kind, playMode, plRels, r.playlistIndex, resumePlan);
        } else {
            started = CastService.startCastDirect(ctx, info, dev, r.mime, PAGE_URL, r.filename,
                    "lanportal", r.path, histId, r.kind, playMode, plRels, r.playlistIndex);
        }
        if (!started) {
            String err = PowerGuard.castBlockedByPower(ctx)
                    ? "低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试"
                    : "启动投屏失败，请稍后重试";
            synchronized (LOCK) {
                active = null;
                lastEnd = new LastEnd("failed", System.currentTimeMillis(), r.filename, r.path,
                        err, CastFailureHintPolicy.advice(err));
                // 3.5.163：续播失败时保留中断上下文，供用户重试/改选其他设备。
                if (resumePlan == null) interrupted = null;
            }
            r.httpStatus = 409;
            r.error = err;
            if (!preserveHistoryOnFail) {
                recordLanFail(ctx, histId, r, CastManualStore.viewName(ctx, dev),
                        dev.ip == null ? "" : dev.ip, udn, histStartAt,
                        PowerGuard.castBlockedByPower(ctx) ? "low_battery" : "failed", err);
            }
            return r;
        }
        r.ok = true;
        r.token = token;
        r.url = url;
        r.udn = udn;
        r.subtitleMode = pick.mode;
        r.subtitleName = pick.name;
        r.subtitleState = pick.file != null ? "loading" : "none";
        r.subtitleError = "";
        r.subtitleSupported = true;
        r.deviceName = CastManualStore.viewName(ctx, dev);
        r.deviceIp = dev.ip == null ? "" : dev.ip;
        // 3.5.142：回填续播起始进度与落地状态（落地状态随后由状态轮询刷新）。
        CastService.Snapshot csSnap = CastService.currentSnapshot();
        if (csSnap != null) {
            r.resumedFromMs = csSnap.resumedFromMs > 0 ? csSnap.resumedFromMs : r.startMs;
            r.startMsApplied = csSnap.startMsApplied;
        } else {
            r.resumedFromMs = r.startMs;
            r.startMsApplied = false;
        }
        try {
            CastManualStore.markUsed(ctx, dev);
        } catch (Throwable ignored) {
        }
        // 3.5.137：主投屏投递成功后，尽力向接收端预载下一集（标准 SetNextAVTransportURI）。
        // 旧接收端不支持该动作（SOAP 401/500/fault/超时/异常）一律静默降级，不影响当前投屏与 LanPortal 响应。
        if (nextTm != null && resumePlan == null) {
            firePrefetch(dev);
        }
        synchronized (LOCK) {
            cacheAt = 0;
        }
        Log.i(TAG, "lan cast start rel=" + rel + " file=" + r.filename + " kind=" + r.kind
                + " mime=" + r.mime + " udn=" + udn + " startMs=" + r.startMs
                + (nextTm != null ? " next=" + nextFilename : ""));
        return r;
    }

    /** 3.5.129：LanPortal 投屏未进入 CastService 就失败（低电/设备离线/已有会话等）时记录一条历史。 */
    private static void recordLanFail(Context ctx, String id, StartResult r, String deviceName,
                                      String deviceIp, String udn, long startAt,
                                      String result, String reason) {
        try {
            if (ctx == null || r == null) return;
            long now = System.currentTimeMillis();
            CastHistoryStore.Entry e = CastHistoryStore.makeEntry(id, "lanportal", r.filename, r.path,
                    "", deviceName, deviceIp, udn, startAt, now, result, reason, 0, 0);
            e.kind = r.kind;
            e.playlistIndex = r.playlistIndex;
            CastHistoryStore.recordAsync(ctx, e);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 3.5.138：按播放模式计算下一项下标。
     * seq：+1，末尾 -1；one：当前项；list：末尾回到首项；shuffle：n>1 时下一位（确定性可预测，避开当前项）；
     * 列表为空 / 下标越界返回 -1。
     */
    static int nextIndex(List<String> rels, int idx, String mode) {
        return CastQueuePolicy.nextIndexFor(rels, idx, mode, "");
    }

    /** 3.5.150：带手动下一项覆盖的下一项下标（one 模式手动置下一项后播到该项即恢复单曲循环）。 */
    static int nextIndex(List<String> rels, int idx, String mode, String manualNextRel) {
        return CastQueuePolicy.nextIndexFor(rels, idx, mode, manualNextRel);
    }

    /** 比对两个 token URL 是否指向同一媒体（精确相等优先；退化到 /castmedia/<token>/ 段匹配）。 */
    private static boolean sameTokenUrl(String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        String ta = tokenSegment(a);
        String tb = tokenSegment(b);
        return !ta.isEmpty() && ta.equals(tb);
    }

    private static String tokenSegment(String url) {
        if (url == null) return "";
        int i = url.indexOf("/castmedia/");
        if (i < 0) return "";
        String rest = url.substring(i + "/castmedia/".length());
        int s1 = rest.indexOf('/');
        return s1 > 0 ? rest.substring(0, s1) : rest;
    }

    /** 后台守护线程：轮询接收端 TrackURI，检测从预载下一项的自动推进并同步本地状态/继续预载。 */
    private static void ensureSyncThread() {
        synchronized (SYNC_LOCK) {
            if (syncThread != null && syncThread.isAlive()) return;
            syncThread = new Thread(() -> {
                while (true) {
                    try {
                        Thread.sleep(1600);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    try {
                        syncOnce();
                    } catch (Throwable t) {
                        Log.w(TAG, "cast-next sync skipped: " + t.getClass().getSimpleName());
                    }
                }
            }, "cast-next-sync");
            syncThread.setDaemon(true);
            syncThread.start();
        }
    }

    private static void syncOnce() {
        final Active a;
        final DlnaSender.Device dev;
        synchronized (LOCK) {
            a = active;
            if (a == null) return;
            dev = cacheDevices.get(a.udn);
        }
        if (dev == null) return;
        DlnaSender.TransportStatus st;
        try {
            st = DlnaSender.status(dev);
        } catch (Throwable t) {
            return;
        }
        if (st == null || !st.ok) return;
        String uri = st.currentUri;
        if (uri == null || uri.isEmpty()) return;
        synchronized (LOCK) {
            if (active != a) return;
            if (a.lastPromotedUri.equals(uri)) return;
            if (!sameTokenUrl(uri, a.nextUrl)) return;
            // 3.5.169：本集播完模式禁止自动推进；若接收端仍推进到下一项，兜底停止并按 EOI 收尾。
            if (a.sleepEndOfItem) {
                a.lastPromotedUri = uri;
                a.prefetchGen++;
                a.prefetchOk = false;
                Log.i(TAG, "sleep end_of_item blocked auto-advance uri=" + safeStr(a.nextRel));
                Thread stop = new Thread(() -> {
                    try { DlnaSender.stop(dev); } catch (Throwable ignored) {}
                    CastService.notifySleepEndOfItemReceiverAdvanced();
                }, "cast-eoi-stop");
                stop.setDaemon(true);
                stop.start();
                return;
            }
            promoteToNextLocked(a, uri);
        }
    }

    /** 接收端已推进到预载下一项：提升为当前项、记录上一项已完成、按策略登记再下一项并预载。调用方持 LOCK。 */
    private static void promoteToNextLocked(Active a, String uri) {
        // 3.5.169：本集播完模式绝不提升下一项/写 completed/预载再下一项。
        if (a != null && a.sleepEndOfItem) {
            Log.i(TAG, "promote blocked: sleep end_of_item active");
            return;
        }
        if (a == null) return;
        final long now = System.currentTimeMillis();
        final int newIdx = a.playlistIndex >= 0 && a.playlistIndex + 1 < a.playlistRels.size()
                ? a.playlistIndex + 1 : -1;
        // 2) 预载项提升为当前项（字幕字段同步提升，媒体类型按预载 MIME 重新判定）。
        TokenMedia cur = a.nextMedia;
        String curUrl = a.nextUrl;
        String curRel = a.nextRel;
        File curSub = a.nextSubtitleFile;
        String curSubName = a.nextSubtitleName;
        String curSubMime = a.nextSubtitleMime;
        String curSubToken = a.nextSubtitleToken;
        String curSubUrl = a.nextSubtitleUrl;
        String curMime = cur == null ? "" : (cur.mime == null ? "" : cur.mime);
        String curKind = curMime.startsWith("audio/") ? "audio" : (curMime.startsWith("image/") ? "image" : "video");
        if (curMime.isEmpty()) curKind = a.kind;
        // 3) 按策略计算再下一项（手动下一项覆盖已在推进到该项后消费，恢复 one 单曲循环等模式语义）。
        String afterMode = a.mode;
        String afterManual = "";
        File afterFile = null;
        String afterRel = "";
        String afterMime = "";
        String afterKind = "";
        if (newIdx >= 0 && newIdx < a.playlistRels.size()) {
            int ni = CastQueuePolicy.nextIndexFor(a.playlistRels, newIdx, afterMode, afterManual);
            if (ni >= 0 && ni < a.playlistFiles.size() && ni < a.playlistMimes.size()) {
                afterFile = a.playlistFiles.get(ni);
                afterRel = a.playlistRels.get(ni);
                afterMime = a.playlistMimes.get(ni);
                afterKind = afterMime.startsWith("image/") ? "image"
                        : (afterMime.startsWith("audio/") ? "audio" : "video");
            }
        }
        Active na = new Active(cur, curUrl, now, curRel, curKind, a.udn, newIdx,
                curSub == null ? "none" : "auto", curSub, curSubName, curSubMime, "zh-CN", curSubToken,
                a.playlistFiles, a.playlistRels, a.playlistMimes, a.mode, "", a.lanIp, a.portalPort);
        na.subtitleState = curSub != null ? "loading" : "none";
        na.lastPromotedUri = uri;
        na.queueRevision = a.queueRevision + 1;
        na.queueDurations.putAll(a.queueDurations);
        if (cur != null && cur.mime != null) {
            // 当前项提升后沿用预载时已知的元信息（时长在后续状态轮询中补齐）。
        }
        if (afterFile != null && afterFile.isFile() && !afterRel.isEmpty()) {
            long expiresAt = now + TOKEN_TTL_MS;
            String afterToken = randomHex(16);
            String afterUrl = "http://" + a.lanIp + ":" + a.portalPort + "/castmedia/" + afterToken
                    + "/" + urlEncPath(afterFile.getName());
            TokenMedia afterTm = new TokenMedia(afterFile, afterFile.getName(), afterMime, afterToken, expiresAt);
            SubtitlePick afterPick = resolveSubtitle(afterFile, afterRel, afterKind, "auto");
            String afterSubToken = "";
            String afterSubUrl = "";
            File afterSubFile = null;
            String afterSubName = "";
            String afterSubMime = "";
            if (afterPick.error == null && afterPick.file != null) {
                afterSubToken = randomHex(16);
                afterSubUrl = "http://" + a.lanIp + ":" + a.portalPort + "/castmedia/" + afterToken
                        + "/subtitle/" + afterSubToken + "/" + urlEncPath(afterPick.name);
                afterSubFile = afterPick.file;
                afterSubName = afterPick.name;
                afterSubMime = afterPick.mime;
            }
            na.nextMedia = afterTm;
            na.nextUrl = afterUrl;
            na.nextRel = afterRel;
            na.nextTitle = afterFile.getName();
            na.nextSubtitleFile = afterSubFile;
            na.nextSubtitleName = afterSubName;
            na.nextSubtitleMime = afterSubMime;
            na.nextSubtitleToken = afterSubToken;
            na.nextSubtitleUrl = afterSubUrl;
        }
        active = na;
        // 3.5.147：旧项 completed + 结束进度/队列元数据由 CastService 落盘并轮换历史会话；服务不在时回退本地记录。
        boolean rotated = CastService.notifyPlaylistPromoted(na.media.filename, curRel, curMime, curKind,
                a.mode, a.playlistRels, newIdx);
        if (!rotated) recordItemHistory(a, "completed", "已播完，队列自动推进至下一项", true);
        // 4) 后台预载再下一项（若有）。
        DlnaSender.Device dev = cacheDevices.get(a.udn);
        if (dev != null && na.nextMedia != null) {
            final Active snap = na;
            Thread pf = new Thread(() -> firePrefetch(dev, snap));
            pf.setDaemon(true);
            pf.start();
        }
        Log.i(TAG, "cast auto-advanced to rel=" + curRel + " idx=" + newIdx
                + (na.nextMedia != null ? " next=" + na.nextTitle : " (no next)"));
    }

    /** 记录一条 LanPortal 会话历史（推进/失败收尾共用）；3.5.147 补齐媒体类型/队列/进度以便音频续播。 */
    private static void recordItemHistory(Active a, String result, String reason) {
        recordItemHistory(a, result, reason, "completed".equals(result));
    }

    private static void recordItemHistory(Active a, String result, String reason, boolean completedEnd) {
        try {
            Context ctx = appCtx;
            if (ctx == null || a == null) return;
            CastService.Snapshot sn = CastService.currentSnapshot();
            long dur = sn == null ? 0 : Math.max(0, sn.durMs);
            long pos = sn == null ? 0 : Math.max(0, sn.posMs);
            if (completedEnd && dur > 0) pos = dur;
            if ("failed".equals(result) && sn != null && dur == 0) { pos = 0; }
            String id = CastHistoryStore.newId("lp");
            CastHistoryStore.Entry e = CastHistoryStore.makeEntry(id, "lanportal", a.media.filename, a.path,
                    PAGE_URL, "", "", a.udn, a.startedAt, System.currentTimeMillis(),
                    result, reason, pos, dur);
            e.kind = a.kind;
            e.playMode = a.mode;
            e.playlistIndex = a.playlistIndex;
            e.queue = new ArrayList<>(a.playlistRels == null ? new ArrayList<String>() : a.playlistRels);
            CastHistoryStore.recordAsync(ctx, e);
        } catch (Throwable ignored) {
        }
    }

    /** 尽力向接收端预载当前 Active 登记的下一项；结果写回 Active，失败静默降级。 */
    private static void firePrefetch(DlnaSender.Device dev) {
        final Active a;
        synchronized (LOCK) {
            a = active;
        }
        firePrefetch(dev, a);
    }

    private static void firePrefetch(final DlnaSender.Device dev, final Active a) {
        if (dev == null || a == null) return;
        final int gen;
        final String prefetchUrl;
        final String prefetchMime;
        final String prefetchTitle;
        final String prefetchSubUrl;
        final String prefetchSubName;
        final String prefetchSubMime;
        final boolean blockNext;
        final boolean hasNext;
        synchronized (LOCK) {
            gen = a.prefetchGen;
            blockNext = a.sleepEndOfItem;
            prefetchUrl = a.nextUrl == null ? "" : a.nextUrl;
            prefetchMime = a.nextMedia == null ? "" : (a.nextMedia.mime == null ? "" : a.nextMedia.mime);
            prefetchTitle = a.nextMedia == null ? ""
                    : (a.nextTitle.isEmpty() ? a.nextMedia.filename : a.nextTitle);
            prefetchSubUrl = a.nextSubtitleUrl == null ? "" : a.nextSubtitleUrl;
            prefetchSubName = a.nextSubtitleName == null ? "" : a.nextSubtitleName;
            prefetchSubMime = a.nextSubtitleMime == null ? "" : a.nextSubtitleMime;
            hasNext = !blockNext && a.nextMedia != null && !prefetchUrl.isEmpty();
        }
        try {
            PREFETCH_EXEC.execute(() -> {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
                synchronized (LOCK) {
                    if (active != a || a.prefetchGen != gen) return;
                }
                try {
                    DlnaSender.Result pr;
                    if (blockNext) {
                        // 3.5.169：本集播完模式清除接收端已预载的 NextURI，防止自然结束时静默切集。
                        pr = DlnaSender.clearNextAVTransportURI(dev);
                    } else if (hasNext) {
                        String didl = DlnaSender.buildDidlForNext(prefetchTitle, prefetchUrl, prefetchMime,
                                prefetchSubUrl, prefetchSubName, prefetchSubMime, "zh-CN", "auto");
                        pr = DlnaSender.setNextAVTransportURI(dev, prefetchUrl, didl);
                    } else {
                        // 3.5.150：编辑后没有下一项时清空接收端旧预载；旧接收端不支持则静默降级。
                        pr = DlnaSender.clearNextAVTransportURI(dev);
                    }
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            if (hasNext) {
                                a.prefetchOk = pr.ok;
                                a.nextSupported = pr.ok || !pr.isFault();
                            } else {
                                a.prefetchOk = false;
                                a.nextSupported = pr.ok || !pr.isFault();
                            }
                        }
                    }
                    Log.i(TAG, "preload next uri "
                            + (blockNext ? "blocked(eoi) clear ok=" : (hasNext ? "ok=" : "clear ok=")) + pr.ok
                            + (pr.ok ? "" : " err=" + pr.error));
                } catch (Throwable t) {
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            a.prefetchOk = false;
                            a.nextSupported = false;
                        }
                    }
                    Log.w(TAG, "preload next uri skipped: " + t.getClass().getSimpleName());
                }
            });
        } catch (Throwable t) {
            synchronized (LOCK) {
                if (active == a && a.prefetchGen == gen) {
                    a.prefetchOk = false;
                }
            }
        }
    }

    /**
     * 3.5.169：切换「本集播完停止」对接收端预载的屏蔽状态。
     * enabled=true：标记 Active.sleepEndOfItem 并异步清除接收端已预载 NextURI（取消旧预载任务代数）；
     * enabled=false：取消屏蔽并立即重新预载队列下一项，恢复接收端自动连播；无活动会话返回 false。
     */
    static boolean applySleepEndOfItemMode(Context ctx, boolean enabled) {
        final Active a;
        DlnaSender.Device dev = null;
        synchronized (LOCK) {
            a = active;
            if (a == null) return false;
            a.sleepEndOfItem = enabled;
            a.prefetchGen++;
            a.prefetchOk = false;
            dev = cacheDevices.get(a.udn);
        }
        if (dev == null) dev = CastService.currentReplayDevice();
        try {
            if (dev != null) {
                firePrefetch(dev, a);
            } else {
                Log.i(TAG, "sleep end_of_item bridge mode no cached device, primary=" + enabled);
            }
        } catch (Throwable t) {
            Log.w(TAG, "sleep end_of_item bridge apply failed: " + t.getClass().getSimpleName());
            return false;
        }
        Log.i(TAG, "sleep end_of_item bridge mode=" + (enabled ? "on" : "off") + " rel=" + safeStr(a.nextRel));
        return true;
    }

    private static boolean deviceMatchesKey(DlnaSender.Device d, String key) {
        if (d == null || key == null) return false;
        String k = key.trim();
        if (k.isEmpty()) return false;
        if (d.udn != null && k.equalsIgnoreCase(d.udn)) return true;
        if (d.location != null && k.equals(d.location)) return true;
        if (d.avControlUrl != null && k.equals(d.avControlUrl)) return true;
        return k.equalsIgnoreCase(CastManualStore.keyOf(d));
    }

    /** 3.5.153：直连会话进程重建结果（供 CastService 更新恢复 URL/判断是否需重下）。 */
    public static final class DirectRestoreResult {
        public boolean ok;
        public String error = "";
        public String url = "";
        public String token = "";
        public String filename = "";
        public boolean urlChanged;
        public boolean nextReady;
        public String nextRel = "";
        public String nextTitle = "";
    }

    /** 3.5.153：本地文件代理兜底时解析到的字幕文件。 */
    public static final class LocalSubtitle {
        public File file;
        public String name = "";
        public String mime = "";
    }

    static File shareFileForRel(Context ctx, String rel) {
        if (ctx == null || rel == null) return null;
        String clean = rel.trim().replace('\\', '/');
        while (clean.startsWith("/")) clean = clean.substring(1);
        if (clean.isEmpty() || clean.contains("..")) return null;
        try {
            File root = new File(ctx.getFilesDir(), "rootfs/root/share");
            File f = new File(root, clean);
            String rp = root.getCanonicalPath();
            String fp = f.getCanonicalPath();
            if (!fp.startsWith(rp + File.separator)) return null;
            return f.isFile() ? f : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static String mediaMimeForName(String name) {
        String low = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (low.endsWith(".mp4") || low.endsWith(".m4v")) return "video/mp4";
        if (low.endsWith(".mkv")) return "video/x-matroska";
        if (low.endsWith(".webm")) return "video/webm";
        if (low.endsWith(".mov")) return "video/quicktime";
        if (low.endsWith(".ts")) return "video/mp2t";
        if (low.endsWith(".flv")) return "video/x-flv";
        if (low.endsWith(".avi")) return "video/x-msvideo";
        if (low.endsWith(".mp3")) return "audio/mpeg";
        if (low.endsWith(".aac")) return "audio/aac";
        if (low.endsWith(".m4a")) return "audio/mp4";
        if (low.endsWith(".flac")) return "audio/flac";
        if (low.endsWith(".wav")) return "audio/wav";
        if (low.endsWith(".ogg")) return "audio/ogg";
        if (low.endsWith(".jpg") || low.endsWith(".jpeg")) return "image/jpeg";
        if (low.endsWith(".png")) return "image/png";
        if (low.endsWith(".webp")) return "image/webp";
        if (low.endsWith(".gif")) return "image/gif";
        return "application/octet-stream";
    }

    static String mediaKindFor(String mime, String name) {
        String m = mime == null ? "" : mime.toLowerCase(Locale.ROOT);
        if (m.startsWith("audio/") || AudioResumePolicy.isAudio("", name == null ? "" : name)) return "audio";
        if (m.startsWith("image/")) return "image";
        String low = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (low.endsWith(".mp3") || low.endsWith(".aac") || low.endsWith(".m4a") || low.endsWith(".flac")
                || low.endsWith(".wav") || low.endsWith(".ogg")) return "audio";
        if (low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png") || low.endsWith(".webp")
                || low.endsWith(".gif")) return "image";
        return "video";
    }

    static LocalSubtitle resolveLocalSubtitle(File video, String rel, String kind) {
        LocalSubtitle out = new LocalSubtitle();
        if (video == null) return out;
        try {
            SubtitlePick p = resolveSubtitle(video, rel == null ? video.getName() : rel,
                    kind == null || kind.isEmpty() ? "video" : kind, "auto");
            if (p != null && p.file != null && p.file.isFile()) {
                out.file = p.file;
                out.name = p.name == null ? p.file.getName() : p.name;
                out.mime = p.mime == null ? subtitleMimeFor(out.name) : p.mime;
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /**
     * 3.5.153：进程重建后按快照重建 LanPortal 直连 active（当前 token + 播放列表 + Next 第二路 token + 字幕），
     * 复用旧 token 尽量保持 URL 稳定；文件缺失/路径越界返回 ok=false 由 CastService 决定降级。
     */
    static DirectRestoreResult restoreDirectSession(Context ctx, CastActiveSessionStore.Snapshot snap,
                                                    String lanIp, int portalPort) {
        DirectRestoreResult res = new DirectRestoreResult();
        if (ctx == null || snap == null) { res.error = "快照为空"; return res; }
        if (lanIp == null || lanIp.isEmpty() || portalPort <= 0) {
            res.error = "内网服务台端口不可用";
            return res;
        }
        if (!PAGE_URL.equals(safeStr(snap.pageUrl))) {
            res.error = "非内网页直连会话";
            return res;
        }
        String histRel = safeStr(snap.histPath).replace('\\', '/').trim();
        while (histRel.startsWith("/")) histRel = histRel.substring(1);
        File cur = shareFileForRel(ctx, histRel);
        if (cur == null) {
            res.error = "共享文件不存在";
            return res;
        }
        String curMime = snap.directMime == null || snap.directMime.trim().isEmpty()
                ? mediaMimeForName(cur.getName()) : snap.directMime.trim();
        String kind = snap.histKind == null || snap.histKind.trim().isEmpty()
                ? mediaKindFor(curMime, cur.getName()) : snap.histKind.trim();

        List<File> pFiles = new ArrayList<>();
        List<String> pRels = new ArrayList<>();
        List<String> pMimes = new ArrayList<>();
        if (snap.histQueue != null) {
            for (String one : snap.histQueue) {
                String q = safeStr(one).replace('\\', '/').trim();
                while (q.startsWith("/")) q = q.substring(1);
                File f = shareFileForRel(ctx, q);
                if (f == null) continue;
                pFiles.add(f);
                pRels.add(q);
                pMimes.add(mediaMimeForName(f.getName()));
            }
        }
        int idx = -1;
        for (int i = 0; i < pFiles.size(); i++) {
            if (pFiles.get(i).getAbsolutePath().equals(cur.getAbsolutePath())) { idx = i; break; }
        }
        if (idx < 0) {
            pFiles.add(cur);
            pRels.add(histRel);
            pMimes.add(curMime);
            idx = pFiles.size() - 1;
        }

        String oldUrl = safeStr(snap.sourceUrl);
        String token = "";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("/castmedia/([A-Za-z0-9_-]{8,128})/").matcher(oldUrl);
        if (m.find()) token = m.group(1);
        if (token.isEmpty()) token = randomHex(12);
        long expiresAt = System.currentTimeMillis() + TOKEN_TTL_MS;
        TokenMedia curMedia = new TokenMedia(cur, cur.getName(), curMime, token, expiresAt);
        String url = "http://" + lanIp + ":" + portalPort + "/castmedia/" + token + "/"
                + urlEncPath(cur.getName());

        SubtitlePick pick = resolveSubtitle(cur, histRel, kind, "auto");
        boolean hasSub = pick != null && pick.file != null && pick.file.isFile() && !"none".equals(pick.mode);
        String subToken = hasSub ? randomHex(10) : "";
        String subUrl = hasSub ? ("http://" + lanIp + ":" + portalPort + "/subtitle/" + subToken + "/"
                + urlEncPath(pick.name)) : "";

        Active a = new Active(curMedia, url, System.currentTimeMillis(), cur.getAbsolutePath(), kind,
                safeStr(snap.deviceUdn), idx,
                hasSub ? pick.mode : "none", hasSub ? pick.file : null,
                hasSub ? pick.name : "", hasSub ? pick.mime : "", "zh-CN", subToken,
                pFiles, pRels, pMimes,
                snap.histPlayMode == null ? "seq" : snap.histPlayMode,
                safeStr(snap.histId), lanIp, portalPort);
        a.subtitleState = hasSub ? "loading" : "none";
        // 3.5.169：进程重建时若持久化记录为本集播完停止，恢复 Active 即带屏蔽标记并禁止后续预载重放。
        try {
            if (CastSleepTimerPolicy.isEndOfItem(CastSleepStore.load(ctx))) {
                a.sleepEndOfItem = true;
            }
        } catch (Throwable ignored) {
        }

        // 恢复 Next 预载 token（优先使用快照推导的 nextRel；不存在则不发 clearNext）。
        String nextRel = snap.nextRel == null ? "" : snap.nextRel.replace('\\', '/').trim();
        while (nextRel.startsWith("/")) nextRel = nextRel.substring(1);
        String nextTitle = safeStr(snap.nextTitle);
        if (!nextRel.isEmpty()) {
            File nf = shareFileForRel(ctx, nextRel);
            if (nf != null && (!nf.getAbsolutePath().equals(cur.getAbsolutePath()))) {
                String nMime = mediaMimeForName(nf.getName());
                String nTok = randomHex(10);
                String nUrl = "http://" + lanIp + ":" + portalPort + "/castmedia/" + nTok + "/"
                        + urlEncPath(nf.getName());
                String nKind = mediaKindFor(nMime, nf.getName());
                SubtitlePick np = resolveSubtitle(nf, nextRel, nKind, "auto");
                boolean hasNSub = np != null && np.file != null && np.file.isFile() && !"none".equals(np.mode);
                String nSubTok = hasNSub ? randomHex(10) : "";
                a.nextMedia = new TokenMedia(nf, nf.getName(), nMime, nTok, expiresAt);
                a.nextUrl = nUrl;
                a.nextRel = nextRel;
                a.nextTitle = nextTitle.isEmpty() ? nf.getName() : nextTitle;
                if (hasNSub) {
                    a.nextSubtitleFile = np.file;
                    a.nextSubtitleName = np.name;
                    a.nextSubtitleMime = np.mime;
                    a.nextSubtitleToken = nSubTok;
                    a.nextSubtitleUrl = "http://" + lanIp + ":" + portalPort + "/subtitle/" + nSubTok + "/"
                            + urlEncPath(np.name);
                }
                res.nextReady = true;
                res.nextRel = nextRel;
                res.nextTitle = a.nextTitle;
            }
        }
        synchronized (LOCK) {
            active = a;
            lastEnd = null;
            appCtx = ctx.getApplicationContext();
        }
        // 3.5.153：只重建 active/内容索引，不在这里注册结束监听（不视为 bridge 已附着）；
        // 等面板/状态查询真正触发 ensureEndListener() 后再重放待执行的 Next 预载。
        res.ok = true;
        res.url = url;
        res.token = token;
        res.filename = cur.getName();
        res.urlChanged = !url.equals(oldUrl);
        Log.i(TAG, "restore direct active ok urlChanged=" + res.urlChanged + " next=" + res.nextReady
                + " rel=" + histRel);
        return res;
    }

    static void ensureEndListener() {
        synchronized (LOCK) {
            if (listenerRegistered) return;
            listenerRegistered = true;
        }
        CastService.addListener(new CastService.Listener() {
            @Override public void onCastState(CastService.Snapshot snapshot) {
                // 3.5.163：新会话已成功起播后清理旧的中断上下文（旧 token/Active 不再需要）。
                // 3.5.165：历史换设备续播会话与中断上下文独立，不在此清理。
                if (snapshot != null && snapshot.active && interrupted != null && active != null
                        && interrupted.active != active && !active.historySwitch) {
                    synchronized (LOCK) {
                        if (active != null && interrupted != null && interrupted.active != active
                                && !active.historySwitch) {
                            interrupted = null;
                        }
                    }
                }
            }

            @Override public void onCastEnded(CastService.EndInfo end) {
                String rawKind = end == null ? "" : end.kind;
                boolean preserveInterrupted = end != null && end.preserveInterrupted;
                synchronized (LOCK) {
                    String reason = endReason(end == null ? "" : end.kind);
                    Active cur = active;
                    if (cur != null && cur.historySwitch) preserveInterrupted = true;
                    if (cur != null) {
                        DlnaSender.Device oldDev = cacheDevices.get(cur.udn);
                        String devName = oldDev != null ? oldDev.displayName() : cur.udn;
                        String devIp = oldDev != null && oldDev.ip != null ? oldDev.ip : "";
                        String detail = end == null ? "" : safeStr(end.reason);
                        boolean failKind = "interrupted".equals(rawKind) || "start_failed".equals(rawKind)
                                || "switch_failed".equals(rawKind) || "history_switch_failed".equals(rawKind);
                        String advice = failKind && !detail.isEmpty() ? CastFailureHintPolicy.advice(detail) : "";
                        lastEnd = new LastEnd(reason, end == null || end.at <= 0 ? System.currentTimeMillis() : end.at,
                                cur.media.filename, cur.path, detail, advice);
                        if ("interrupted".equals(rawKind)) {
                            if (preserveInterrupted) {
                                // 3.5.165：历史续播会话中断不改写 3.5.164 中断上下文。
                            } else {
                                interrupted = new InterruptedState(cur, end, devName, devIp, oldDev);
                            }
                        } else if (!preserveInterrupted && !"switch_failed".equals(rawKind)) {
                            interrupted = null;
                        }
                    } else if (!preserveInterrupted && !"switch_failed".equals(rawKind)) {
                        interrupted = null;
                    }
                    active = null;
                }
            }

            /**
             * 3.5.151：接收端会话丢失重下过程中，紧随 SetAVTransportURI 之后同步重新预载下一项。
             * 取消排队中的旧预载代数，保证旧任务不会覆盖本次重下结果；旧接收端不支持时静默降级。
             */
            @Override public boolean onCastSessionReloaded(DlnaSender.Device dev) {
                Active a;
                File nf = null;
                String nrel = "";
                String nmime = "";
                String nurl = "";
                String ntitle = "";
                String nsubUrl = "";
                String nsubName = "";
                String nsubMime = "";
                int gen;
                boolean blockNext = false;
                synchronized (LOCK) {
                    a = active;
                    if (a == null) return false;
                    if (dev == null) dev = cacheDevices.get(a.udn);
                    if (dev == null) return false;
                    blockNext = a.sleepEndOfItem;
                    nf = a.nextMedia == null ? null : a.nextMedia.file;
                    nrel = a.nextRel == null ? "" : a.nextRel;
                    nmime = a.nextMedia == null ? "" : safeStr(a.nextMedia.mime);
                    nurl = a.nextUrl == null ? "" : a.nextUrl;
                    ntitle = a.nextMedia == null ? "" : (a.nextTitle.isEmpty() ? a.nextMedia.filename : a.nextTitle);
                    nsubUrl = a.nextSubtitleUrl == null ? "" : a.nextSubtitleUrl;
                    nsubName = a.nextSubtitleName == null ? "" : a.nextSubtitleName;
                    nsubMime = a.nextSubtitleMime == null ? "" : a.nextSubtitleMime;
                    a.prefetchGen++;
                    gen = a.prefetchGen;
                }
                try {
                    DlnaSender.Result pr;
                    if (blockNext) {
                        // 3.5.169：重下恢复时本集播完模式仍清除 Next 预载。
                        pr = DlnaSender.clearNextAVTransportURI(dev);
                    } else if (nf != null && nf.isFile() && !nurl.isEmpty()) {
                        String didl = DlnaSender.buildDidlForNext(ntitle, nurl, nmime, nsubUrl, nsubName, nsubMime,
                                "zh-CN", "auto");
                        pr = DlnaSender.setNextAVTransportURI(dev, nurl, didl);
                    } else {
                        pr = DlnaSender.clearNextAVTransportURI(dev);
                    }
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            a.prefetchOk = pr.ok && nf != null && !blockNext;
                            a.nextSupported = pr.ok || !pr.isFault();
                        }
                    }
                    Log.i(TAG, "reload preload next " + (blockNext ? "(blocked eoi) " : "") + "ok=" + pr.ok
                            + " rel=" + nrel + (pr.ok ? "" : " err=" + pr.error));
                    return pr.ok || !pr.isFault();
                } catch (Throwable t) {
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            a.prefetchOk = false;
                            a.nextSupported = false;
                        }
                    }
                    Log.w(TAG, "reload preload next skipped: " + t.getClass().getSimpleName());
                    return false;
                }
            }

            /**
             * 3.5.153：恢复期间 bridge 未及时附着，CastService 暂存的 Next 预载请求在附着后自动重放。
             * 只按当前 active（已按快照/最新队列重建）下发；不匹配或文件缺失时不发 clearNext，避免误清空。
             */
            @Override public boolean onRestorePrefetchReplay(CastRestorePrefetchQueue.Request req) {
                Active a;
                DlnaSender.Device dev = null;
                File nf = null;
                String nrel = "";
                String nmime = "";
                String nurl = "";
                String ntitle = "";
                String nsubUrl = "";
                String nsubName = "";
                String nsubMime = "";
                int gen;
                synchronized (LOCK) {
                    a = active;
                    if (a == null || req == null) return false;
                    dev = cacheDevices.get(a.udn);
                }
                if (dev == null) dev = CastService.currentReplayDevice();
                if (dev == null) return false;
                synchronized (LOCK) {
                    if (active != a) return false;
                    if (a.sleepEndOfItem) {
                        // 3.5.169：本集播完模式不重放 Next 预载（接收端已由 applySleepEndOfItemMode 清理）。
                        a.prefetchGen++;
                        Log.i(TAG, "restore prefetch replay skipped: sleep end_of_item rel=" + safeStr(a.nextRel));
                        return true;
                    }
                    nrel = a.nextRel == null ? "" : a.nextRel;
                    if (!req.nextRel.isEmpty() && !req.nextRel.equals(nrel)) {
                        Log.i(TAG, "restore prefetch stale rel=" + req.nextRel + " current=" + nrel);
                        return false;
                    }
                    nf = a.nextMedia == null ? null : a.nextMedia.file;
                    nmime = a.nextMedia == null ? "" : safeStr(a.nextMedia.mime);
                    nurl = a.nextUrl == null ? "" : a.nextUrl;
                    ntitle = a.nextMedia == null ? "" : (a.nextTitle.isEmpty() ? a.nextMedia.filename : a.nextTitle);
                    nsubUrl = a.nextSubtitleUrl == null ? "" : a.nextSubtitleUrl;
                    nsubName = a.nextSubtitleName == null ? "" : a.nextSubtitleName;
                    nsubMime = a.nextSubtitleMime == null ? "" : a.nextSubtitleMime;
                    a.prefetchGen++;
                    gen = a.prefetchGen;
                }
                if (nf == null || !nf.isFile() || nurl.isEmpty()) {
                    // 队列已无下一项或已失效：不向接收端发 clearNext（保持已有预载），消费掉待重放请求即可。
                    Log.i(TAG, "restore prefetch skipped (no next) rel=" + nrel);
                    return true;
                }
                try {
                    String didl = DlnaSender.buildDidlForNext(ntitle, nurl, nmime, nsubUrl, nsubName, nsubMime,
                            "zh-CN", "auto");
                    DlnaSender.Result pr = DlnaSender.setNextAVTransportURI(dev, nurl, didl);
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            a.prefetchOk = pr.ok;
                            a.nextSupported = pr.ok || !pr.isFault();
                        }
                    }
                    Log.i(TAG, "restore prefetch replay ok=" + pr.ok + " rel=" + nrel
                            + (pr.ok ? "" : " err=" + pr.error));
                    return pr.ok || !pr.isFault();
                } catch (Throwable t) {
                    synchronized (LOCK) {
                        if (active == a && a.prefetchGen == gen) {
                            a.prefetchOk = false;
                            a.nextSupported = false;
                        }
                    }
                    Log.w(TAG, "restore prefetch replay skipped: " + t.getClass().getSimpleName());
                    return false;
                }
            }

            @Override public void onCastNotice(String message) {
            }

            @Override public void onAutoNextRequested(int gen) {
            }

            @Override public void onNextRequested() {
            }

            /** 3.5.140：断线重连成功后重新下发预载下一项（SetNextAVTransportURI）。 */
            @Override public void onCastReconnected() {
                Active a;
                DlnaSender.Device dev;
                synchronized (LOCK) {
                    a = active;
                    dev = a == null ? null : cacheDevices.get(a.udn);
                }
                if (dev != null && a != null && a.nextMedia != null) {
                    final Active snap = a;
                    Thread pf = new Thread(() -> firePrefetch(dev, snap));
                    pf.setDaemon(true);
                    pf.start();
                }
            }
        });
        // 3.5.153：bridge 真正附着（面板/状态查询/新投屏）后启动同步线程并尝试重放恢复期暂存的 Next 预载。
        ensureSyncThread();
        try { CastService.replayPendingRestorePrefetch(); } catch (Throwable ignored) {}
    }

    /** 把 CastService 的结束类别归一为 /api/cast/status.lastEnd.reason 口径。 */
    private static String endReason(String kind) {
        if ("completed".equals(kind)) return "completed";
        if ("low_battery".equals(kind)) return "low_battery";
        if ("interrupted".equals(kind)) return "interrupted";
        if ("start_failed".equals(kind)) return "failed";
        return "stopped";
    }

    static boolean stopCast(Context ctx) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] stopped = {false};
        final String endedUdn;
        synchronized (LOCK) {
            endedUdn = active == null ? "" : active.udn;
        }
        Handler main = new Handler(Looper.getMainLooper());
        Runnable r = () -> {
            try {
                CastService s = CastService.peek();
                if (s != null) stopped[0] = s.stopForBridge("内网共享文件投屏已停止，回到本地预览");
            } catch (Throwable ignored) {
            } finally {
                latch.countDown();
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else {
            main.post(r);
            try {
                latch.await(2000, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        // 3.5.137：停止投屏后尽力清空接收端的下一集预载（空 NextURI），best-effort，失败静默。
        if (!endedUdn.isEmpty()) {
            Thread cl = new Thread(() -> {
                try {
                    DlnaSender.Device dev;
                    synchronized (LOCK) {
                        dev = cacheDevices.get(endedUdn);
                    }
                    if (dev != null) {
                        DlnaSender.Result cr = DlnaSender.clearNextAVTransportURI(dev);
                        Log.i(TAG, "clear next uri ok=" + cr.ok + (cr.ok ? "" : " err=" + cr.error));
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "clear next uri skipped: " + t.getClass().getSimpleName());
                }
            }, "dlna-next-clear");
            cl.setDaemon(true);
            cl.start();
        }
        synchronized (LOCK) {
            active = null;
            // 3.5.163：显式停止同时丢弃中断续播上下文与旧 token。
            interrupted = null;
        }
        try { CastService.clearInterruptedSnapshot(ctx, "lanportal_stop"); } catch (Throwable ignored) {}
        Log.i(TAG, "lan cast stop stopped=" + stopped[0]);
        return stopped[0];
    }

    private static TokenMedia tokenMediaFor(Active a, String token, String filename) {
        if (a == null || token == null || filename == null) return null;
        TokenMedia media = a.media;
        if (media != null && media.token.equals(token)) {
            return media.filename.equals(filename) ? media : null;
        }
        media = a.nextMedia;
        if (media != null && media.token.equals(token)) {
            return media.filename.equals(filename) ? media : null;
        }
        return null;
    }

    /** 当前内网共享文件投屏的 token 是否仍有效（当前媒体 + 3.5.137 预载下一集第二路 token，不暴露目录）。 */
    static TokenMedia lookupToken(String token, String filename) {
        if (token == null || filename == null) return null;
        Active a;
        boolean isInterrupted = false;
        synchronized (LOCK) {
            a = active;
            if (tokenMediaFor(a, token, filename) == null) {
                Active ia = interrupted == null ? null : interrupted.active;
                if (tokenMediaFor(ia, token, filename) != null) {
                    a = ia;
                    isInterrupted = true;
                } else {
                    a = null;
                }
            }
        }
        if (a == null) return null;
        TokenMedia media = tokenMediaFor(a, token, filename);
        if (media == null) return null;
        long now = System.currentTimeMillis();
        if (now > media.expiresAt) {
            if (!isInterrupted) clearIfSame(a);
            return null;
        }
        if (isInterrupted) {
            // 3.5.163：中断上下文保留期间旧 token 继续提供原共享文件，供切换其他接收端续播。
            long freshAt = interruptedAtMs();
            return CastDeviceSwitchPolicy.contextFresh(freshAt, now) ? media : null;
        }
        CastService.Snapshot s = CastService.currentSnapshot();
        if (s != null && s.active) {
            if (!s.direct || !PAGE_URL.equals(s.pageUrl)) {
                clearIfSame(a);
                return null;
            }
            return media;
        }
        // 刚启动时 Service 可能还没完成 onCreate/onStartCommand，留短暂启动宽限；
        // 若已有标题/页面信息且 active=false，说明会话已结束，不能继续放行 token。
        if (now - a.startedAt <= START_GRACE_MS
                && (s == null || s.title == null || s.title.isEmpty())) return media;
        clearIfSame(a);
        return null;
    }

    private static long interruptedAtMs() {
        synchronized (LOCK) {
            return interrupted == null ? 0L : interrupted.at;
        }
    }

    /** 3.5.134：字幕 token 端点校验：仅返回当前会话登记的唯一字幕文件，三 token/文件名/扩展名/active/过期全匹配。3.5.137 兼顾预载下一集字幕。 */
    static TokenMedia lookupSubtitleToken(String mediaToken, String subToken, String filename) {
        if (subToken == null || filename == null) return null;
        Active a;
        boolean isInterrupted = false;
        synchronized (LOCK) {
            a = active;
            if (subtitleTokenMatch(a, mediaToken, subToken, filename) == null) {
                Active ia = interrupted == null ? null : interrupted.active;
                if (subtitleTokenMatch(ia, mediaToken, subToken, filename) != null) {
                    a = ia;
                    isInterrupted = true;
                } else {
                    a = null;
                }
            }
        }
        if (a == null) return null;
        TokenMedia result = subtitleTokenMatch(a, mediaToken, subToken, filename);
        if (result == null) return null;
        long now = System.currentTimeMillis();
        if (now > result.expiresAt) {
            if (!isInterrupted) clearIfSame(a);
            return null;
        }
        if (isInterrupted) {
            long freshAt = interruptedAtMs();
            return CastDeviceSwitchPolicy.contextFresh(freshAt, now) ? result : null;
        }
        CastService.Snapshot s = CastService.currentSnapshot();
        if (s != null && s.active) {
            if (!s.direct || !PAGE_URL.equals(s.pageUrl)) {
                clearIfSame(a);
                return null;
            }
            return result;
        }
        if (now - a.startedAt <= START_GRACE_MS
                && (s == null || s.title == null || s.title.isEmpty())) {
            return result;
        }
        clearIfSame(a);
        return null;
    }

    private static TokenMedia subtitleTokenMatch(Active a, String mediaToken, String subToken, String filename) {
        if (a == null) return null;
        boolean isNext = a.nextSubtitleFile != null && !a.nextSubtitleToken.isEmpty()
                && a.nextSubtitleToken.equals(subToken);
        File subFile;
        String subName;
        String subMime;
        if (isNext) {
            if (a.nextMedia == null || !a.nextMedia.token.equals(mediaToken)) return null;
            if (!a.nextSubtitleName.equals(filename)) return null;
            subFile = a.nextSubtitleFile;
            subName = a.nextSubtitleName;
            subMime = a.nextSubtitleMime;
        } else {
            if (a.subtitleFile == null) return null;
            if (a.subtitleToken.isEmpty() || !a.subtitleToken.equals(subToken)) return null;
            if (!a.media.token.equals(mediaToken)) return null;
            if (!a.subtitleName.equals(filename)) return null;
            subFile = a.subtitleFile;
            subName = a.subtitleName;
            subMime = a.subtitleMime;
        }
        return new TokenMedia(subFile, subName, subMime, subToken, a.media.expiresAt);
    }

    /** 3.5.134：投屏面板可选的同目录字幕候选（与 §4 排序一致）。 */
    static List<SubtitleOption> subtitleCandidates(File video, String videoRel) {
        List<SubtitleOption> out = new ArrayList<>();
        List<File> files = matchSubtitleFiles(video);
        String dir = videoRel == null ? "" : videoRel;
        int slash = dir.lastIndexOf('/');
        String dirRel = slash >= 0 ? dir.substring(0, slash) : "";
        for (File s : files) {
            String rel = dirRel.isEmpty() ? s.getName() : dirRel + "/" + s.getName();
            out.add(new SubtitleOption(rel, s.getName(), subtitleMimeFor(s.getName())));
        }
        return out;
    }

    private static SubtitlePick resolveSubtitle(File video, String videoRel, String kind, String raw) {
        SubtitlePick p = new SubtitlePick();
        if (!"video".equals(kind)) {
            p.mode = "none";
            return p;
        }
        String mode = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (mode.isEmpty() || "auto".equals(mode)) {
            p.mode = "auto";
            List<File> c = matchSubtitleFiles(video);
            if (!c.isEmpty()) {
                p.file = c.get(0);
                p.name = c.get(0).getName();
                p.mime = subtitleMimeFor(p.name);
            }
            return p;
        }
        if ("none".equals(mode)) {
            p.mode = "none";
            return p;
        }
        p.mode = "file";
        if (raw.contains("..") || raw.startsWith("/") || raw.startsWith("\\")) {
            p.error = "字幕文件路径不允许";
            return p;
        }
        // 面板候选 rel 可能带同目录前缀（dir/name.srt），只保留文件名做扩展名与同目录校验。
        String baseName = raw;
        int slashIdx = Math.max(raw.lastIndexOf('/'), raw.lastIndexOf('\\'));
        if (slashIdx >= 0) baseName = raw.substring(slashIdx + 1);
        if (!SUBTITLE_EXTS.contains(extOf(baseName))) {
            p.error = "不支持的字幕格式（仅支持 SRT/VTT/ASS/SSA）";
            return p;
        }
        File parent = video == null ? null : video.getParentFile();
        if (parent == null) {
            p.error = "字幕文件必须与视频在同一目录";
            return p;
        }
        File sub = new File(parent, baseName);
        try {
            String pc = parent.getCanonicalPath();
            String sc = sub.getCanonicalPath();
            if (!sc.startsWith(pc + File.separator)) {
                p.error = "字幕文件必须与视频在同一目录";
                return p;
            }
        } catch (Throwable e) {
            p.error = "字幕文件路径不允许";
            return p;
        }
        if (!sub.isFile()) {
            p.error = "字幕文件不存在：" + raw;
            return p;
        }
        if (sub.length() > SUBTITLE_MAX_BYTES) {
            p.error = "字幕文件超过 2 MiB，已跳过";
            return p;
        }
        p.file = sub;
        p.name = sub.getName();
        p.mime = subtitleMimeFor(p.name);
        return p;
    }

/** 3.5.136：同目录字幕匹配（大小写不敏感；支持语言/同集后缀与 ep01/e01/01/S01E01/第01集 等价）。 */
    static List<File> matchSubtitleFiles(File video) {
        List<File> res = new ArrayList<>();
        if (video == null) return res;
        File parent = video.getParentFile();
        if (parent == null) return res;
        final String videoStem = stripSubExt(video.getName()).toLowerCase(Locale.ROOT);
        final EpisodeName vEp = parseEpisodeStem(videoStem);
        File[] arr = parent.listFiles();
        if (arr == null) return res;
        for (File s : arr) {
            if (!s.isFile() || s.getName().startsWith(".")) continue;
            if (!SUBTITLE_EXTS.contains(extOf(s.getName()))) continue;
            if (s.length() > SUBTITLE_MAX_BYTES) continue;
            String subStem = stripSubExt(s.getName()).toLowerCase(Locale.ROOT);
            if (subtitleMatches(videoStem, vEp, subStem)) res.add(s);
        }
        Collections.sort(res, new Comparator<File>() {
            @Override public int compare(File a, File b2) {
                String sa = stripSubExt(a.getName()).toLowerCase(Locale.ROOT);
                String sb = stripSubExt(b2.getName()).toLowerCase(Locale.ROOT);
                int ga = subtitleGroup(videoStem, vEp, sa);
                int gb = subtitleGroup(videoStem, vEp, sb);
                if (ga != gb) return Integer.compare(ga, gb);
                // 同组内「同名（原名+标签）」优先于「ep01/e01/01 等价集号」候选
                boolean da = subtitleDirect(videoStem, sa);
                boolean db = subtitleDirect(videoStem, sb);
                if (da != db) return da ? -1 : 1;
                int ea = extOrder(a.getName());
                int eb = extOrder(b2.getName());
                if (ea != eb) return Integer.compare(ea, eb);
                return a.getName().toLowerCase(Locale.ROOT).compareTo(b2.getName().toLowerCase(Locale.ROOT));
            }
        });
        return res;
    }

    private static final class EpisodeName {
        final String series;
        final int ep; // -1 表示无剧集编号
        final String tail; // 剧集编号后的剩余标签
        EpisodeName(String series, int ep, String tail) {
            this.series = series == null ? "" : series;
            this.ep = ep;
            this.tail = tail == null ? "" : tail;
        }
    }

    private static final Pattern P_S_E = Pattern.compile(
            "(?:^|[._\\-\\s])s(\\d{1,2})[._\\-\\s]*e(\\d{1,3})(?=$|[._\\-\\s])", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CN_EP = Pattern.compile("第\\s*0*(\\d{1,4})\\s*[集话話]");
    private static final Pattern P_EP = Pattern.compile(
            "(?:^|[._\\-\\s])(?:ep|e)[._\\-\\s]*0*(\\d{1,4})(?=$|[._\\-\\s])", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_BARE = Pattern.compile(
            "(?:^|[._\\-\\s])0*(\\d{1,3})(?=$|[._\\-\\s])");

    /** 解析「剧集系列 + 集号 + 尾部标签」，支持 S01E01、EP01、E01、第01集 及独立数字集号。 */
    private static EpisodeName parseEpisodeStem(String stem) {
        String raw = stem == null ? "" : stem.toLowerCase(Locale.ROOT).trim();
        Matcher m = P_S_E.matcher(raw);
        if (m.find()) {
            int ep = parseIntSafe(m.group(2));
            return new EpisodeName(normSeries(raw.substring(0, m.start())), ep, trimTail(raw.substring(m.end())));
        }
        m = P_CN_EP.matcher(raw);
        if (m.find()) {
            int ep = parseIntSafe(m.group(1));
            return new EpisodeName(normSeries(raw.substring(0, m.start())), ep, trimTail(raw.substring(m.end())));
        }
        m = P_EP.matcher(raw);
        if (m.find()) {
            int ep = parseIntSafe(m.group(1));
            return new EpisodeName(normSeries(raw.substring(0, m.start())), ep, trimTail(raw.substring(m.end())));
        }
        Matcher bm = P_BARE.matcher(raw);
        int lastStart = -1, lastEnd = -1, lastVal = -1;
        while (bm.find()) {
            lastStart = bm.start();
            lastEnd = bm.end();
            lastVal = parseIntSafe(bm.group(1));
        }
        if (lastStart >= 0) {
            return new EpisodeName(normSeries(raw.substring(0, lastStart)), lastVal, trimTail(raw.substring(lastEnd)));
        }
        return new EpisodeName(raw, -1, "");
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Throwable e) {
            return -1;
        }
    }

    private static String trimTail(String s) {
        return s == null ? "" : s.replaceAll("^[._\\-\\s]+|[._\\-\\s]+$", "");
    }

    private static String normSeries(String s) {
        return trimTail(s).replaceAll("[._\\-\\s]+", ".");
    }

    private static int sepLen(String subStem, String videoStem) {
        if (subStem == null || videoStem == null || !subStem.startsWith(videoStem)) return 0;
        if (subStem.length() == videoStem.length()) return 0;
        char c = subStem.charAt(videoStem.length());
        return (c == '.' || c == '_' || c == '-' || Character.isWhitespace(c)) ? 1 : -1;
    }

    private static boolean subtitleDirect(String videoStem, String subStem) {
        if (subStem == null || videoStem == null) return false;
        return subStem.equals(videoStem) || sepLen(subStem, videoStem) == 1;
    }

    private static boolean subtitleMatches(String videoStem, EpisodeName vEp, String subStem) {
        // 1) 与视频原名完全一致，或原名 + 分隔符 + 标签（语言/编码/任意单后缀，兼容 1.0.7 既有行为）
        if (subStem.equals(videoStem)) return true;
        int sl = sepLen(subStem, videoStem);
        if (sl == 1) {
            String tail = subStem.substring(videoStem.length() + 1);
            if (isTagTail(tail)) return true;
        }
        // 2) 剧集编号等价：show.ep01.mp4 可匹配 show.e01.zh.srt / show.01.chs.srt / show.s01e01.*，不同集拒绝
        if (vEp != null && vEp.ep >= 0) {
            EpisodeName sEp = parseEpisodeStem(subStem);
            if (sEp.ep >= 0 && sEp.ep == vEp.ep && normSeries(vEp.series).equals(normSeries(sEp.series))) {
                return isTagTail(sEp.tail);
            }
        }
        return false;
    }

    private static boolean isTagTail(String tail) {
        if (tail == null || tail.isEmpty()) return true;
        String t = trimTail(tail);
        if (t.isEmpty() || t.contains("/") || t.contains("\\") || t.length() > 64) return false;
        String[] parts = t.split("[._\\s]+");
        if (parts.length <= 1) return t.length() <= 24;
        for (String p : parts) {
            if (!isKnownTailToken(p)) return false;
        }
        return true;
    }

    private static boolean isKnownTailToken(String p) {
        if (p == null || p.isEmpty()) return false;
        if (isZhTail(p)) return true;
        if (LANG_TAGS.contains(p)) return true;
        if (p.matches("[a-z]{2,3}")) return true; // en/fr/de/es/ja/ko 等两三位语言码
        if (p.matches("(?:480p|720p|1080p|2160p|4k|web|web-dl|webrip|bluray|brrip|hdtv|x264|x265|hevc|aac|hdr|10bit|proper|repack)")) return true;
        return false;
    }

    private static boolean isZhTail(String tail) {
        if (tail == null) return false;
        String t = trimTail(tail).toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return false;
        String first = t.split("[._\\s]+")[0];
        if (isZhTag(first)) return true;
        return t.contains("中文") || t.contains("简体") || t.contains("繁体");
    }

    private static boolean isZhTag(String tag) {
        if (tag == null) return false;
        String t = tag.toLowerCase(Locale.ROOT);
        if (ZH_TAGS_SET.contains(t)) return true;
        return t.startsWith("zh-") || t.startsWith("zh_") || t.startsWith("chinese");
    }

    private static int subtitleGroup(String videoStem, EpisodeName vEp, String subStem) {
        String tail = "";
        if (subStem.equals(videoStem)) return 1; // 无 tag 同名（中文/同名列第二优先，位于中文语言之后）
        int sl = sepLen(subStem, videoStem);
        if (sl == 1) {
            tail = subStem.substring(videoStem.length() + 1);
        } else if (vEp != null && vEp.ep >= 0) {
            EpisodeName sEp = parseEpisodeStem(subStem);
            if (sEp.ep >= 0 && sEp.ep == vEp.ep && normSeries(vEp.series).equals(normSeries(sEp.series))) {
                tail = sEp.tail;
            }
        }
        if (isZhTail(tail)) return 0; // 中文语言优先
        if (trimTail(tail).isEmpty()) return 1; // 同名无 tag
        return 2; // 其他语言/标签
    }

    private static final Set<String> ZH_TAGS_SET = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "zh", "zh-cn", "zh-hans", "zh-hant", "zh-tw", "zh-hk", "zh-sg", "zho", "chi", "chs", "cht",
            "cn", "sc", "tc", "gb", "big5", "chinese", "中文", "简体", "繁体", "简", "繁")));
    private static final Set<String> LANG_TAGS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "en", "eng", "english", "ja", "jpn", "jp", "ko", "kor", "fr", "fra", "fre", "de", "deu", "ger",
            "es", "spa", "ru", "rus", "pt", "por", "it", "ita", "ar", "ara", "th", "tha", "vi", "vie",
            "default", "sdh", "forced", "cc", "comment", "comments", "full", "sub", "subs")));

    private static int extOrder(String name) {
        String e = extOf(name);
        if ("srt".equals(e)) return 0;
        if ("vtt".equals(e)) return 1;
        if ("ass".equals(e)) return 2;
        return 3; // ssa
    }

    private static String extOf(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    private static String stripSubExt(String name) {
        int i = name == null ? -1 : name.lastIndexOf('.');
        return i < 0 ? (name == null ? "" : name) : name.substring(0, i);
    }

    static String subtitleMimeFor(String name) {
        String e = extOf(name);
        if ("srt".equals(e)) return "application/x-subrip";
        if ("vtt".equals(e)) return "text/vtt";
        if ("ass".equals(e) || "ssa".equals(e)) return "text/x-ssa";
        return "";
    }

    private static void clearIfSame(Active a) {
        synchronized (LOCK) {
            if (active == a) active = null;
        }
    }

    private static boolean ownedActive() {
        CastService.Snapshot s = CastService.currentSnapshot();
        return s != null && s.active && s.direct && PAGE_URL.equals(s.pageUrl);
    }

    static String statusJson(Context ctx) {
        // 3.5.153：面板/状态查询即视为 bridge 附着入口，保证待重放预载与结束监听可用。
        ensureEndListener();
        Active a;
        synchronized (LOCK) {
            a = active;
        }
        CastService.Snapshot s = CastService.currentSnapshot();
        long now = System.currentTimeMillis();
        if (a != null) {
            boolean withinGrace = now - a.startedAt <= START_GRACE_MS;
            // 仅“新 Service 已创建但尚未处理 start Intent”（无标题）时才按启动宽限算存活；
            // 已结束的会话（有标题、active=false）必须立即清掉，避免失败后 20s 内仍显示 owned/tokenValid。
            boolean preStart = s == null || (!s.active && (s.title == null || s.title.isEmpty()));
            boolean alive = (s != null && s.active && s.direct && PAGE_URL.equals(s.pageUrl))
                    || (preStart && withinGrace);
            if (now > a.media.expiresAt) {
                clearIfSame(a);
                a = null;
            } else if (!alive) {
                // 3.5.120：若 CastService 已置 active=false 但 onCastEnded 回调尚未落到 lastEnd，
                // 不能在这里提前清 active，否则回调拿不到当前项，会偶发丢失 completed/stopped 等结束原因。
                boolean endCallbackPending = s != null && !s.active
                        && s.title != null && !s.title.isEmpty() && lastEnd == null;
                if (!endCallbackPending) {
                    clearIfSame(a);
                    a = null;
                }
            }
        }
        boolean owned = s != null && s.active && s.direct && PAGE_URL.equals(s.pageUrl);
        if (!owned && a != null && (s == null || !s.active)
                && (s == null || s.title == null || s.title.isEmpty())) {
            // 启动宽限内 Service 还没起来：视为 owned 的过渡态
            if (now - a.startedAt <= START_GRACE_MS) owned = true;
        }
        // 3.5.134：字幕状态短缓存查询（≤800ms 超时，非阻塞；旧接收端降级 unknown）。
        if (a != null) {
            if (a.subtitleFile != null) {
                if (now - a.subtitleCheckedAt > SUBTITLE_STATUS_CACHE_MS) {
                    a.subtitleCheckedAt = now;
                    DlnaSender.Device dev;
                    synchronized (LOCK) {
                        dev = cacheDevices.get(a.udn);
                    }
                    DlnaSender.SubtitleStatus ss = dev == null ? null : DlnaSender.subtitleStatus(dev);
                    if (ss == null) {
                        a.subtitleSupported = false;
                        a.subtitleState = "unknown";
                        a.subtitleError = "";
                    } else {
                        a.subtitleSupported = true;
                        a.subtitleState = ss.state;
                        a.subtitleError = ss.error;
                    }
                }
            } else {
                // 无字幕文件：保留原始 mode（auto 无候选时仍标 auto），状态 none / supported true。
                a.subtitleState = "none";
                a.subtitleSupported = true;
                a.subtitleError = "";
            }
        }
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"ok\":true");
        sb.append(",\"active\":").append(s != null && s.active);
        sb.append(",\"owned\":").append(owned);
        sb.append(",\"direct\":").append(s != null && s.direct);
        sb.append(",\"device\":\"").append(js(s == null ? "" : s.deviceName)).append("\"");
        sb.append(",\"deviceIp\":\"").append(js(s == null ? "" : s.deviceIp)).append("\"");
        sb.append(",\"state\":\"").append(js(s == null ? "" : s.state)).append("\"");
        sb.append(",\"stateText\":\"").append(js(s == null ? "" : stateText(s.state))).append("\"");
        sb.append(",\"title\":\"").append(js(s == null ? "" : s.title)).append("\"");
        sb.append(",\"posMs\":").append(s == null ? 0 : Math.max(0, s.posMs));
        sb.append(",\"durMs\":").append(s == null ? 0 : Math.max(0, s.durMs));
        sb.append(",\"lastError\":\"").append(js(s == null ? "" : s.lastError)).append("\"");
        // 3.5.152：进程重建恢复上次投屏状态 + 上次恢复结果（成功源/进度/耗时或失败中文原因）。
        sb.append(",\"restoring\":").append(s != null && s.restoring);
        sb.append(",\"restoreResult\":\"").append(js(CastService.restoreResult())).append("\"");
        sb.append(",\"restoreMessage\":\"").append(js(CastService.restoreMessage())).append("\"");
        sb.append(",\"restoreSource\":\"").append(js(CastService.restoreSource())).append("\"");
        sb.append(",\"restoreElapsedMs\":").append(CastService.restoreElapsedMs());
        sb.append(",\"restoringPrefetch\":").append(s != null && s.restoringPrefetch);
        sb.append(",\"restorePrefetchPending\":").append(CastService.hasPendingRestorePrefetch());
        // 3.5.140：断线重连状态回显。
        sb.append(",\"reconnecting\":").append(s != null && s.reconnecting);
        sb.append(",\"retryCount\":").append(s == null ? 0 : s.retryCount);
        sb.append(",\"reconnectRemainMs\":").append(s == null ? 0 : s.reconnectRemainMs);
        // 3.5.141：下一集线索 / 后台续投状态回显。
        sb.append(",\"nextPageUrl\":\"").append(js(s == null ? "" : s.nextPageUrl)).append("\"");
        sb.append(",\"backgroundNext\":").append(s != null && s.backgroundNext);
        // 3.5.154：maccms 后台连续自动连播（多集链）状态与中文提示。
        sb.append(",\"chainActive\":").append(s != null && s.chainActive);
        sb.append(",\"chainSession\":").append(s != null && s.chainSession);
        sb.append(",\"chainStopped\":").append(s != null && s.chainStopped);
        sb.append(",\"chainCount\":").append(s == null ? 0 : s.chainCount);
        sb.append(",\"chainMessage\":\"").append(js(s == null ? "" : s.chainMessage)).append("\"");
        sb.append(",\"chainNextTitle\":\"").append(js(s == null ? "" : s.chainNextTitle)).append("\"");
        sb.append(",\"chainNextEpisode\":\"").append(js(s == null ? "" : s.chainNextEpisode)).append("\"");
        sb.append(",\"chainNextPageUrl\":\"").append(js(s == null ? "" : s.chainNextPageUrl)).append("\"");
        // 3.5.168/3.5.169：睡眠定时（仅当前活动会话；时长模式剩余时间随每次状态刷新实时计算，本集播完模式无倒计时）。
        boolean sleepEndItem = s != null && s.active && s.sleepTimerActive
                && (s.sleepEndOfItem || CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(s.sleepMode));
        boolean sleepDur = s != null && s.active && s.sleepTimerActive && !sleepEndItem && s.sleepDeadlineMs > 0;
        boolean sleepActive = sleepEndItem || sleepDur;
        long sleepRemain = sleepDur ? CastSleepTimerPolicy.remainingMs(s.sleepDeadlineMs, now) : 0L;
        sb.append(",\"sleepTimerActive\":").append(sleepActive)
                .append(",\"sleepMode\":\"").append(js(sleepEndItem ? CastSleepTimerPolicy.MODE_END_OF_ITEM
                        : (sleepDur ? CastSleepTimerPolicy.MODE_DURATION : ""))).append("\"")
                .append(",\"sleepEndOfItem\":").append(sleepEndItem)
                .append(",\"sleepMinutes\":").append(sleepDur ? s.sleepMinutes : 0)
                .append(",\"sleepDeadlineMs\":").append(sleepDur ? s.sleepDeadlineMs : 0L)
                .append(",\"sleepRemainMs\":").append(sleepRemain)
                .append(",\"sleepStopAt\":\"").append(js(sleepDur ? CastSleepTimerPolicy.formatStopTime(s.sleepDeadlineMs) : "")).append("\"")
                .append(",\"sleepRemaining\":\"").append(js(sleepDur ? CastSleepTimerPolicy.formatRemaining(sleepRemain) : "")).append("\"")
                .append(",\"sleepStatusText\":\"").append(js(sleepEndItem ? CastSleepTimerPolicy.END_OF_ITEM_STATUS
                        : (sleepDur ? CastSleepTimerPolicy.statusText(s.sleepDeadlineMs, now) : ""))).append("\"");
        // 3.5.142：断点续播起始进度 / 落地状态 / 修正提示。
        sb.append(",\"resumedFromMs\":").append(s == null ? 0 : Math.max(0, s.resumedFromMs));
        sb.append(",\"startMsApplied\":").append(s != null && s.startMsApplied);
        sb.append(",\"startMsIgnored\":").append(s != null && s.startMsIgnored);
        sb.append(",\"startMsNote\":\"").append(js(s == null ? "" : s.startMsNote)).append("\"");
        sb.append(",\"tokenValid\":").append(a != null);
        // 3.5.119：完整控制面板所需状态
        String mime = s == null ? "" : (s.mime == null ? "" : s.mime);
        boolean image = mime.toLowerCase(Locale.ROOT).startsWith("image/");
        sb.append(",\"deviceName\":\"").append(js(s == null ? "" : s.deviceName)).append("\"");
        sb.append(",\"paused\":").append(s != null && "PAUSED_PLAYBACK".equalsIgnoreCase(s.state));
        sb.append(",\"playing\":").append(s != null && "PLAYING".equalsIgnoreCase(s.state));
        sb.append(",\"positionMs\":").append(s == null ? 0 : Math.max(0, s.posMs));
        sb.append(",\"durationMs\":").append(s == null ? 0 : Math.max(0, s.durMs));
        sb.append(",\"canSeek\":").append(owned && s != null && s.canSeek);
        sb.append(",\"canPause\":").append(owned && s != null && s.canPause);
        sb.append(",\"canVolume\":").append(owned && s != null && s.canVolume);
        sb.append(",\"volume\":").append(s == null ? -1 : s.volume);
        sb.append(",\"volumeKnown\":").append(s != null && s.volumeKnown);
        sb.append(",\"muted\":").append(s != null && s.muted);
        sb.append(",\"volumeError\":\"").append(js(s == null ? "" : s.volumeError)).append("\"");
        sb.append(",\"seekPending\":").append(s != null && s.seekPending);
        sb.append(",\"seekPendingTargetMs\":").append(s == null ? -1 : s.seekPendingTargetMs);
        sb.append(",\"seekError\":\"").append(js(s == null ? "" : s.seekError)).append("\"");
        sb.append(",\"mime\":\"").append(js(mime)).append("\"");
        sb.append(",\"image\":").append(image);
        // 3.5.120：当前投屏项 path/playlistIndex（便于刷新后恢复）与最近结束记录
        String curPath = "";
        int curIndex = -1;
        String curKind = "";
        String curUdn = "";
        if (a != null && (owned || (s != null && s.active && s.direct && PAGE_URL.equals(s.pageUrl)))) {
            curPath = a.path;
            curIndex = a.playlistIndex;
            curKind = a.kind;
            curUdn = a.udn;
        }
        sb.append(",\"path\":\"").append(js(curPath)).append("\"");
        sb.append(",\"playlistIndex\":").append(curIndex);
        sb.append(",\"currentKind\":\"").append(js(curKind)).append("\"");
        sb.append(",\"udn\":\"").append(js(curUdn)).append("\"");
        // 3.5.134：外挂字幕状态回显（不返回字幕 URL/token）。
        String subMode = a == null ? "none" : a.subtitleMode;
        String subName = a == null ? "" : a.subtitleName;
        String subState = a == null ? "none" : a.subtitleState;
        String subErr = a == null ? "" : a.subtitleError;
        boolean subSup = a == null || a.subtitleSupported;
        sb.append(",\"subtitleMode\":\"").append(js(subMode)).append("\"")
                .append(",\"subtitleName\":\"").append(js(subName)).append("\"")
                .append(",\"subtitleState\":\"").append(js(subState)).append("\"")
                .append(",\"subtitleError\":\"").append(js(subErr)).append("\"")
                .append(",\"subtitleSupported\":").append(subSup);
        // 3.5.138：下一项预载状态回显（标题/相对路径/是否已预载/接收端是否支持预载；不返回 token/URL）。
        String nextTitle = a == null ? "" : a.nextTitle;
        String nextRelOut = a == null ? "" : a.nextRel;
        boolean nextPrefetched = a != null && a.nextMedia != null && a.prefetchOk;
        boolean nextSupported = a == null || a.nextSupported;
        String playModeOut = a == null ? "seq" : a.mode;
        sb.append(",\"nextTitle\":\"").append(js(nextTitle)).append("\"")
                .append(",\"nextRel\":\"").append(js(nextRelOut)).append("\"")
                .append(",\"nextPrefetched\":").append(nextPrefetched)
                .append(",\"nextSupported\":").append(nextSupported)
                .append(",\"mode\":\"").append(js(playModeOut)).append("\"");
        // 3.5.150：完整播放队列快照（当前项/下一项/已预载标记、序号/标题/时长、编辑版本号）。
        String queueJson = "[]";
        int queueRev = 0;
        String queueMode = playModeOut;
        synchronized (LOCK) {
            if (a != null) {
                if (s != null && s.active && s.durMs > 0 && a.playlistIndex >= 0
                        && a.playlistIndex < a.playlistRels.size()) {
                    String curRel = safeStr(a.playlistRels.get(a.playlistIndex));
                    if (!curRel.isEmpty()) a.queueDurations.put(curRel, s.durMs);
                }
                queueJson = queueJsonLocked(a);
                queueRev = a.queueRevision;
                queueMode = a.mode;
            }
        }
        sb.append(",\"queueRevision\":").append(queueRev)
                .append(",\"queueMode\":\"").append(js(queueMode)).append("\"")
                .append(",\"queue\":").append(queueJson);
        LastEnd le;
        synchronized (LOCK) {
            le = lastEnd;
            if (le != null && now - le.at > LAST_END_TTL_MS) {
                lastEnd = null;
                le = null;
            }
        }
        // 3.5.163：中断续播上下文（只读快照，不含 token/URL/敏感头）；无候选时由前端显示中文提示。
        boolean canShowInterrupted = !owned && (s == null || !s.active);
        CastActiveSessionStore.Snapshot ic = canShowInterrupted ? CastService.loadInterruptedSnapshot(ctx) : null;
        InterruptedState ist = null;
        if (canShowInterrupted) {
            synchronized (LOCK) { ist = interrupted; }
        }
        boolean interruptedNow = canShowInterrupted && (ic != null || ist != null);
        String intTitle = ic != null ? safeStr(ic.title) : (ist != null ? safeStr(ist.active.media.filename) : "");
        String intDevice = ic != null ? safeStr(ic.deviceName) : (ist != null ? ist.deviceName : "");
        String intDeviceIp = ic != null ? safeStr(ic.deviceIp) : (ist != null ? ist.deviceIp : "");
        String intUdn = ic != null ? safeStr(ic.deviceUdn) : (ist != null ? safeStr(ist.active.udn) : "");
        long intPos = ic != null ? Math.max(0L, ic.posMs) : (ist != null ? ist.posMs : 0L);
        long intDur = ic != null ? Math.max(0L, ic.durMs) : (ist != null ? ist.durMs : 0L);
        boolean intPaused = ic != null
                ? ("PAUSED_PLAYBACK".equalsIgnoreCase(safeStr(ic.rememberedState))
                    || (safeStr(ic.rememberedState).isEmpty() && "PAUSED_PLAYBACK".equalsIgnoreCase(safeStr(ic.state))))
                : (ist != null && ist.paused);
        long intAt = ic != null ? ic.interruptedAtMs : (ist != null ? ist.at : 0L);
        int intQueue = ic != null && ic.histQueue != null ? ic.histQueue.size() : 0;
        String intReason = ic != null ? safeStr(ic.interruptReason) : (ist != null ? ist.reason : "");
        String intAdvice = intReason.isEmpty() ? "" : CastFailureHintPolicy.advice(intReason);
        sb.append(",\"interrupted\":").append(interruptedNow);
        sb.append(",\"interruptedTitle\":\"").append(js(intTitle)).append("\"");
        sb.append(",\"interruptedDevice\":\"").append(js(intDevice)).append("\"");
        sb.append(",\"interruptedDeviceIp\":\"").append(js(intDeviceIp)).append("\"");
        sb.append(",\"interruptedUdn\":\"").append(js(intUdn)).append("\"");
        sb.append(",\"interruptedPosMs\":").append(intPos);
        sb.append(",\"interruptedDurMs\":").append(intDur);
        sb.append(",\"interruptedPaused\":").append(intPaused);
        sb.append(",\"interruptedAt\":").append(intAt);
        sb.append(",\"interruptedQueueLength\":").append(intQueue);
        sb.append(",\"interruptedReason\":\"").append(js(intReason)).append("\"");
        sb.append(",\"interruptedAdvice\":\"").append(js(intAdvice)).append("\"");
        sb.append(",\"lastEnd\":");
        if (le == null || owned) {
            sb.append("null");
        } else {
            sb.append("{\"reason\":\"").append(js(le.reason))
                    .append("\",\"at\":").append(le.at)
                    .append(",\"title\":\"").append(js(le.title))
                    .append("\",\"path\":\"").append(js(le.path))
                    .append("\",\"detail\":\"").append(js(le.detail))
                    .append("\",\"advice\":\"").append(js(le.advice)).append("\"}");
        }
        sb.append("}");
        return sb.toString();
    }

    /** 3.5.163：切换接收端续播结果（LanPortal / MainActivity 统一中文提示）。 */
    static final class SwitchResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        String message = "";
        String deviceName = "";
        String deviceIp = "";
        String udn = "";
        boolean paused;
        boolean hasContext;
    }

    static boolean hasInterruptedLanCast() {
        synchronized (LOCK) { return interrupted != null; }
    }

    /** 3.5.164：当前是否仍有已恢复/在用的直连 active（用于区分进程重启恢复与内存已有上下文）。 */
    static boolean hasActiveLanCast() {
        synchronized (LOCK) { return active != null; }
    }

    /** 3.5.164：用户手动放弃续播或显式停止后清理内存中断态，避免旧提示残留。 */
    static void onInterruptedAbandoned(Context ctx) {
        synchronized (LOCK) {
            interrupted = null;
            if (active == null && lastEnd != null && lastEnd.reason != null
                    && lastEnd.reason.equals(endReason("interrupted"))) {
                lastEnd = null;
            }
        }
    }

    /** 3.5.164：进程重启恢复后把 active 目标重定向到用户选择的接收端，供预载/自动连播/历史使用。 */
    static void retargetActive(DlnaSender.Device target) {
        if (target == null) return;
        String key = safeStr(target.udn);
        if (key.isEmpty()) return;
        synchronized (LOCK) {
            if (active != null) active.udn = key;
        }
    }

    /** 3.5.164：进程重启恢复直连后重新附着结束监听与后台同步线程（预载/AutoNext 线索继续生效）。 */
    static void ensureDirectRuntime(Context ctx) {
        if (ctx != null) appCtx = ctx.getApplicationContext();
        try { ensureEndListener(); } catch (Throwable ignored) {}
        try { ensureSyncThread(); } catch (Throwable ignored) {}
    }

    /** 3.5.163：解析切换目标接收端控制信息（缓存/重新扫描/手动设备；供 MainActivity/服务通用）。 */
    static DlnaSender.Device resolveDeviceForResume(Context ctx, String udn) {
        if (ctx == null || udn == null || udn.trim().isEmpty()) return null;
        String key = udn.trim();
        DlnaSender.Device d;
        synchronized (LOCK) { d = cacheDevices.get(key); }
        if (d == null) {
            try { discover(ctx, true, true); } catch (Throwable ignored) {}
            synchronized (LOCK) { d = cacheDevices.get(key); }
        }
        if (d == null) {
            try {
                for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                    if (m != null && deviceMatchesKey(m, key)) { d = m; break; }
                }
            } catch (Throwable ignored) {}
        }
        return d;
    }

    /** 3.5.163：在线且非原故障设备的 DLNA 候选（手动/别名设备同池参与过滤与排序）。 */
    static List<CastDeviceSwitchPolicy.Candidate> switchCandidates(Context ctx) {
        List<CastDeviceSwitchPolicy.Candidate> out = new ArrayList<>();
        if (ctx == null) return out;
        CastActiveSessionStore.Snapshot snap = CastService.loadInterruptedSnapshot(ctx);
        InterruptedState ist = null;
        synchronized (LOCK) { ist = interrupted; }
        String failedUdn = snap != null ? safeStr(snap.deviceUdn) : (ist != null ? safeStr(ist.active.udn) : "");
        String failedIp = snap != null ? safeStr(snap.deviceIp) : (ist != null ? ist.deviceIp : "");
        List<DeviceInfo> infos;
        try { infos = discover(ctx, true, true); } catch (Throwable t) { infos = new ArrayList<>(); }
        if (infos != null) {
            for (DeviceInfo i : infos) {
                if (i == null) continue;
                String name = safeStr(i.displayName);
                if (name.isEmpty()) name = safeStr(i.name);
                if (name.isEmpty()) name = safeStr(i.originalName);
                out.add(new CastDeviceSwitchPolicy.Candidate(safeStr(i.udn), name, safeStr(i.ip),
                        i.online, i.manual, i.lastUsed, i.lastUsedAt, i.latencyMs, safeStr(i.failureTag), i.favorite));
            }
        }
        return CastDeviceSwitchPolicy.rankCandidates(out, failedUdn, failedIp);
    }

    /** 3.5.163：将中断的共享文件投屏切换到用户明确选择的新接收端续播（旧端 best-effort 停止；失败保留上下文）。 */
    static SwitchResult switchInterrupted(Context ctx, String targetUdn) {
        SwitchResult res = new SwitchResult();
        if (ctx == null || targetUdn == null || targetUdn.trim().isEmpty()) {
            res.httpStatus = 400;
            res.error = "缺少目标接收端";
            return res;
        }
        InterruptedState st;
        synchronized (LOCK) { st = interrupted; }
        CastActiveSessionStore.Snapshot snap = CastService.loadInterruptedSnapshot(ctx);
        res.hasContext = st != null || snap != null;
        if (st == null) {
            if (snap == null) {
                res.httpStatus = 409;
                res.error = "没有可续播的中断投屏会话";
                return res;
            }
            // 3.5.164：主 App 进程重启后内存上下文丢失，按私有 JSON 快照校验并让 CastService 重建代理/token。
            CastService.Snapshot cur = CastService.currentSnapshot();
            Active curActive;
            synchronized (LOCK) { curActive = active; }
            if ((cur != null && cur.active) || curActive != null) {
                res.httpStatus = 409;
                res.error = "已有投屏会话进行中，请先停止当前投屏";
                return res;
            }
            long nowRestart = System.currentTimeMillis();
            long atRestart = snap.interruptedAtMs > 0 ? snap.interruptedAtMs : snap.savedAtMs;
            if (!CastDeviceSwitchPolicy.contextFresh(atRestart, nowRestart)) {
                CastService.clearInterruptedSnapshot(ctx, "expired");
                res.hasContext = false;
                res.httpStatus = 409;
                res.error = "中断会话已过期，请重新投屏";
                return res;
            }
            List<DeviceInfo> infosR;
            try { infosR = discover(ctx, true, true); } catch (Throwable t) { infosR = new ArrayList<>(); }
            DeviceInfo tiR = null;
            if (infosR != null) {
                for (DeviceInfo i : infosR) {
                    if (i != null && targetUdn.trim().equals(i.udn)) { tiR = i; break; }
                }
            }
            if (tiR == null) {
                res.httpStatus = 404;
                res.error = "目标接收端不在当前搜索列表中，请重新搜索后再试";
                return res;
            }
            if (!tiR.online) {
                res.httpStatus = 409;
                res.error = "目标接收端当前离线，请重新选择";
                return res;
            }
            if (CastDeviceSwitchPolicy.isSameDevice(tiR.udn, tiR.ip, snap.deviceUdn, snap.deviceIp)) {
                res.httpStatus = 409;
                res.error = "请选择其他在线的投屏接收端，不能切换到原设备";
                return res;
            }
            DlnaSender.Device targetR;
            synchronized (LOCK) { targetR = cacheDevices.get(tiR.udn); }
            if (targetR == null) {
                for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                    if (m != null && deviceMatchesKey(m, tiR.udn)) { targetR = m; break; }
                }
            }
            if (targetR == null) {
                res.httpStatus = 404;
                res.error = "未找到目标接收端的控制信息，请重新搜索后再试";
                return res;
            }
            boolean startedR = false;
            try { startedR = CastService.startSwitchResume(ctx, targetR); } catch (Throwable ignored) {}
            if (!startedR) {
                res.httpStatus = 503;
                res.error = "无法启动续播（可能处于低电保护或系统限制），原中断会话已保留，请稍后重试";
                return res;
            }
            String nameR = targetR.displayName();
            if (nameR == null || nameR.trim().isEmpty()) nameR = "新接收端";
            String stR = safeStr(snap.rememberedState).trim().isEmpty() ? safeStr(snap.state) : safeStr(snap.rememberedState);
            res.ok = true;
            res.hasContext = true;
            res.deviceName = nameR;
            res.deviceIp = safeStr(targetR.ip);
            res.udn = safeStr(targetR.udn);
            res.paused = CastDeviceSwitchPolicy.targetPaused(stR);
            res.message = "正在切换到 " + nameR + (res.paused ? " 并保持暂停…" : " 继续播放…");
            Log.i(TAG, "switch interrupted (process-restart snapshot) -> " + nameR + " paused=" + res.paused);
            return res;
        }
        Active old = st.active;
        if (old == null || old.media == null) {
            res.httpStatus = 409;
            res.error = "中断会话缺少媒体信息，无法续播";
            return res;
        }
        long now = System.currentTimeMillis();
        if (now > old.media.expiresAt) {
            res.httpStatus = 409;
            res.error = "原投屏媒体令牌已过期，请重新投屏后再切换";
            return res;
        }
        if (!CastDeviceSwitchPolicy.contextFresh(st.at, now)) {
            res.httpStatus = 409;
            res.error = "中断会话已过期，请重新投屏";
            return res;
        }
        CastService.Snapshot cur = CastService.currentSnapshot();
        Active curActive;
        synchronized (LOCK) { curActive = active; }
        if ((cur != null && cur.active) || curActive != null) {
            res.httpStatus = 409;
            res.error = "已有投屏会话进行中，请先停止当前投屏";
            return res;
        }
        List<DeviceInfo> infos;
        try { infos = discover(ctx, true, true); } catch (Throwable t) { infos = new ArrayList<>(); }
        DeviceInfo ti = null;
        if (infos != null) {
            for (DeviceInfo i : infos) {
                if (i != null && targetUdn.trim().equals(i.udn)) { ti = i; break; }
            }
        }
        if (ti == null) {
            res.httpStatus = 404;
            res.error = "目标接收端不在当前搜索列表中，请重新搜索后再试";
            return res;
        }
        if (!ti.online) {
            res.httpStatus = 409;
            res.error = "目标接收端当前离线，请重新选择";
            try { CastFailureStore.recordFailure(ctx, ti, res.error); } catch (Throwable ignored) {}
            return res;
        }
        String oldUdn = old.udn;
        String oldIp = st.deviceIp;
        if (snap != null) {
            if (!safeStr(snap.deviceUdn).isEmpty()) oldUdn = snap.deviceUdn;
            if (!safeStr(snap.deviceIp).isEmpty()) oldIp = snap.deviceIp;
        }
        if (CastDeviceSwitchPolicy.isSameDevice(ti.udn, ti.ip, oldUdn, oldIp)) {
            res.httpStatus = 409;
            res.error = "请选择其他在线的投屏接收端，不能切换到原设备";
            return res;
        }
        DlnaSender.Device target;
        synchronized (LOCK) { target = cacheDevices.get(ti.udn); }
        if (target == null) {
            for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                if (m != null && deviceMatchesKey(m, ti.udn)) { target = m; break; }
            }
        }
        if (target == null) {
            res.httpStatus = 404;
            res.error = "未找到目标接收端的控制信息，请重新搜索后再试";
            return res;
        }
        File curFile = old.media.file != null && old.media.file.isFile()
                ? old.media.file : shareFileForRel(ctx, old.path);
        if (curFile == null || !curFile.isFile()) {
            res.httpStatus = 409;
            res.error = "原共享文件已不存在，无法续播";
            return res;
        }
        int idx = old.playlistIndex;
        List<File> plFiles = new ArrayList<>(old.playlistFiles == null ? new ArrayList<>() : old.playlistFiles);
        List<String> plRels = new ArrayList<>(old.playlistRels == null ? new ArrayList<>() : old.playlistRels);
        List<String> plMimes = new ArrayList<>(old.playlistMimes == null ? new ArrayList<>() : old.playlistMimes);
        if (plFiles.isEmpty() || plRels.isEmpty() || plMimes.isEmpty() || idx < 0 || idx >= plFiles.size()) {
            plFiles = new ArrayList<>(); plRels = new ArrayList<>(); plMimes = new ArrayList<>();
            String mm = safeStr(old.media.mime);
            if (mm.isEmpty()) mm = "audio".equals(old.kind) ? "audio/mpeg" : ("image".equals(old.kind) ? "image/jpeg" : "video/mp4");
            plFiles.add(curFile); plRels.add(safeStr(old.path)); plMimes.add(mm);
            idx = 0;
        } else {
            // 当前项以原 token 对应的文件/路径为准，避免编辑队列后下标错位。
            plFiles.set(idx, curFile);
            plRels.set(idx, safeStr(old.path));
            String mm = safeStr(old.media.mime);
            if (!mm.isEmpty()) plMimes.set(idx, mm);
        }
        String subRaw = safeStr(old.subtitleMode);
        if ("file".equals(subRaw)) subRaw = safeStr(old.subtitleName);
        else if (!"auto".equals(subRaw)) subRaw = "none";
        String mime = safeStr(old.media.mime);
        if (mime.isEmpty()) mime = plMimes.get(idx).isEmpty() ? "video/mp4" : plMimes.get(idx);
        String kind = old.kind == null || old.kind.isEmpty() ? CastQueuePolicy.kindOf(mime, old.path) : old.kind;
        if (kind == null || kind.isEmpty()) kind = "video";
        String lanIp = DlnaSender.pickLanIp();
        int portalPort = LanPortal.port();
        if (lanIp == null || lanIp.isEmpty() || portalPort <= 0) {
            res.httpStatus = 503;
            res.error = "未找到手机局域网地址或内网服务台未启动";
            return res;
        }
        CastDeviceSwitchPolicy.Plan plan = new CastDeviceSwitchPolicy.Plan();
        plan.title = safeStr(old.media.filename);
        plan.pageUrl = PAGE_URL;
        plan.sourceUrl = "";
        plan.direct = true;
        plan.directMime = mime;
        plan.histSource = "lanportal";
        plan.histPath = safeStr(old.path);
        plan.histId = ""; // 新建历史条目，保留原中断历史记录
        plan.histTitle = safeStr(old.media.filename);
        plan.histPageUrl = PAGE_URL;
        plan.histDeviceName = st.deviceName;
        plan.histDeviceIp = st.deviceIp;
        plan.histKind = kind;
        plan.histPlayMode = CastHistoryStore.normalizePlayMode(old.mode);
        plan.histPlaylistIndex = idx;
        plan.histQueue = new ArrayList<>(plRels);
        plan.posMs = CastDeviceSwitchPolicy.clampPosition(st.posMs, st.durMs);
        plan.durMs = st.durMs;
        plan.paused = st.paused;
        plan.volume = st.volume;
        plan.volumeKnown = st.volumeKnown;
        plan.muted = st.muted;
        plan.nextRel = safeStr(old.nextRel);
        plan.nextTitle = safeStr(old.nextTitle);
        plan.queueLength = plRels.size();
        StartResult r = startCast(ctx, curFile, old.path, mime, kind, plan.posMs, target.udn,
                lanIp, portalPort, idx, subRaw, null, "", "", "", plFiles, plRels, plMimes, plan.histPlayMode, plan);
        if (!r.ok) {
            res.httpStatus = r.httpStatus;
            res.error = r.error;
            return res;
        }
        // 旧接收端 best-effort 停止：独立线程，冻结/离线超时不影响新接收端起播。
        final DlnaSender.Device oldDev = st.oldDevice != null ? st.oldDevice
                : cacheDevices.get(oldUdn);
        Thread stopOld = new Thread(() -> {
            try { if (oldDev != null) DlnaSender.stop(oldDev); } catch (Throwable ignored) {}
        }, "cast-switch-stop-old-lan");
        stopOld.setDaemon(true);
        stopOld.start();
        res.ok = true;
        res.deviceName = target.displayName();
        res.deviceIp = safeStr(target.ip);
        res.udn = target.udn;
        res.paused = plan.paused;
        res.message = "正在切换到 " + (res.deviceName.isEmpty() ? "新接收端" : res.deviceName)
                + (plan.paused ? " 并保持暂停…" : " 继续播放…");
        Log.i(TAG, "switch interrupted lan cast -> " + res.deviceName + " pos=" + plan.posMs
                + " paused=" + plan.paused + " queue=" + plRels.size());
        return res;
    }

    /** 3.5.165：历史「换设备续播」候选/切换结果。 */
    static final class HistoryCandidatesResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        boolean hasHistory;
        boolean eligible;
        boolean switchable;
        String ineligibleReason = "";
        String historyId = "";
        String title = "";
        String source = "";
        String path = "";
        String originalName = "";
        String originalIp = "";
        String originalUdn = "";
        boolean originalOnline;
        boolean originalOffline;
        String originalNote = "";
        String message = "";
        long resumeMs;
        long durationMs;
        boolean resumeAdjusted;
        String resumeNote = "";
        int queueLength;
        boolean autoNextEnabled;
        boolean pageHasNext;
        String nextRel = "";
        boolean direct;
        String kind = "";
        List<CastDeviceSwitchPolicy.Candidate> candidates = new ArrayList<>();

        boolean hasCandidates() {
            return candidates != null && !candidates.isEmpty();
        }
    }

    static final class HistorySwitchResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        String message = "";
        String historyId = "";
        String deviceName = "";
        String deviceIp = "";
        String udn = "";
        long resumeMs;
        long durationMs;
        boolean resumeAdjusted;
        String resumeNote = "";
        int queueLength;
        String nextRel = "";
        boolean direct;
    }

    private static File historyShareFile(Context ctx, File shareDir, String rel) {
        File f = shareFileForRel(ctx, rel);
        if (f != null && f.isFile()) return f;
        if (shareDir != null && CastHistoryStore.existsInShare(shareDir, rel)) {
            File s = new File(shareDir, rel.replace('\\', '/').trim());
            if (s.isFile()) return s;
        }
        return null;
    }

    private static String normHistRel(String rel) {
        String s = safeStr(rel).replace('\\', '/').trim();
        while (s.startsWith("/")) s = s.substring(1);
        return s;
    }

    private static List<CastDeviceSwitchPolicy.Candidate> historyDeviceCandidates(Context ctx) {
        List<CastDeviceSwitchPolicy.Candidate> out = new ArrayList<>();
        List<DeviceInfo> infos;
        try { infos = discover(ctx, true, true); } catch (Throwable t) { infos = new ArrayList<>(); }
        if (infos != null) {
            for (DeviceInfo i : infos) {
                if (i == null) continue;
                String name = safeStr(i.displayName);
                if (name.isEmpty()) name = safeStr(i.name);
                if (name.isEmpty()) name = safeStr(i.originalName);
                out.add(new CastDeviceSwitchPolicy.Candidate(safeStr(i.udn), name, safeStr(i.ip),
                        i.online, i.manual, i.lastUsed, i.lastUsedAt, i.latencyMs, safeStr(i.failureTag), i.favorite));
            }
        }
        return out;
    }

    /** 3.5.165：历史记录「换设备续播」候选查询（仅在线、排除原设备、别名优先、手动设备同池）。 */
    static HistoryCandidatesResult historyCandidates(Context ctx, File shareDir, String historyId) {
        HistoryCandidatesResult res = new HistoryCandidatesResult();
        if (ctx == null || historyId == null || historyId.trim().isEmpty()) {
            res.httpStatus = 400;
            res.error = "缺少历史记录 id";
            return res;
        }
        CastHistoryStore.Entry e;
        try { e = CastHistoryStore.getSync(ctx, historyId); } catch (Throwable t) { e = null; }
        if (e == null) {
            res.httpStatus = 404;
            res.error = "投屏历史记录不存在或已删除";
            return res;
        }
        boolean exists = false;
        File cur = null;
        if ("lanportal".equals(e.source)) {
            cur = historyShareFile(ctx, shareDir, e.path);
            exists = cur != null && cur.isFile();
        } else {
            exists = CastHistorySwitchPolicy.isHttpUrl(e.mediaUrl);
        }
        CastHistorySwitchPolicy.HistoryItem item = CastHistoryStore.switchItem(e, exists);
        CastHistorySwitchPolicy.ResumePlan plan = CastHistorySwitchPolicy.plan(item, exists,
                CastService.isAutoNextEnabled(ctx));
        res.ok = true;
        res.hasHistory = true;
        res.eligible = plan.eligible;
        res.switchable = plan.eligible;
        res.ineligibleReason = plan.ineligibleReason;
        res.historyId = safeStr(e.id);
        res.title = plan.label();
        res.source = plan.source;
        res.path = safeStr(e.path);
        res.originalName = CastHistorySwitchPolicy.originalLabel(e.deviceName, e.udn, e.deviceIp);
        res.originalIp = safeStr(e.deviceIp);
        res.originalUdn = safeStr(e.udn);
        res.resumeMs = plan.resumeMs;
        res.durationMs = plan.durMs;
        res.resumeAdjusted = plan.resumeAdjusted;
        res.resumeNote = plan.resumeNote;
        res.queueLength = plan.queue.size();
        res.autoNextEnabled = plan.autoNextEnabled;
        res.pageHasNext = plan.pageHasNext;
        res.nextRel = plan.nextRel;
        res.direct = plan.direct;
        res.kind = plan.kind;
        List<CastDeviceSwitchPolicy.Candidate> all = historyDeviceCandidates(ctx);
        CastHistorySwitchPolicy.CandidateResult cr = CastHistorySwitchPolicy.candidates(
                all, e.udn, e.deviceIp, e.deviceName);
        res.candidates = cr.candidates;
        res.originalOnline = cr.originalOnline;
        res.originalOffline = cr.originalOffline;
        res.originalNote = cr.originalNote;
        if (!plan.eligible) {
            res.message = plan.ineligibleReason;
        } else if (!cr.hasCandidates()) {
            res.message = CastHistorySwitchPolicy.noCandidatesMessage(cr);
        } else {
            res.message = "";
        }
        Log.i(TAG, "history candidates id=" + safeStr(historyId).length() + " eligible=" + plan.eligible
                + " candidates=" + res.candidates.size() + " resumeMs=" + plan.resumeMs
                + " originalOffline=" + cr.originalOffline);
        return res;
    }

    /** 3.5.165：按历史记录向用户明确选择的新接收端续播（共享文件直连 / 影视站代理）。 */
    static HistorySwitchResult historySwitch(Context ctx, File shareDir, String historyId, String targetUdn) {
        HistorySwitchResult res = new HistorySwitchResult();
        if (ctx == null || historyId == null || historyId.trim().isEmpty()) {
            res.httpStatus = 400;
            res.error = "缺少历史记录 id";
            return res;
        }
        if (targetUdn == null || targetUdn.trim().isEmpty()) {
            res.httpStatus = 400;
            res.error = "请先选择要切换到的接收端";
            return res;
        }
        CastHistoryStore.Entry e;
        try { e = CastHistoryStore.getSync(ctx, historyId); } catch (Throwable t) { e = null; }
        if (e == null) {
            res.httpStatus = 404;
            res.error = "投屏历史记录不存在或已删除";
            return res;
        }
        boolean exists = true;
        File curFile = null;
        if ("lanportal".equals(e.source)) {
            curFile = historyShareFile(ctx, shareDir, e.path);
            exists = curFile != null && curFile.isFile();
        } else {
            exists = CastHistorySwitchPolicy.isHttpUrl(e.mediaUrl);
        }
        CastHistorySwitchPolicy.HistoryItem item = CastHistoryStore.switchItem(e, exists);
        CastHistorySwitchPolicy.ResumePlan plan = CastHistorySwitchPolicy.plan(item, exists,
                CastService.isAutoNextEnabled(ctx));
        if (!plan.eligible) {
            res.httpStatus = 409;
            res.error = plan.ineligibleReason.isEmpty() ? "该历史记录不可换设备续播" : plan.ineligibleReason;
            return res;
        }
        try {
            if (PowerGuard.castBlockedByPower(ctx)) {
                res.httpStatus = 409;
                res.error = "低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试";
                return res;
            }
        } catch (Throwable ignored) {
        }
        CastService.Snapshot activeSnap = CastService.currentSnapshot();
        Active curActive;
        synchronized (LOCK) { curActive = active; }
        if ((activeSnap != null && activeSnap.active) || curActive != null) {
            res.httpStatus = 409;
            res.error = "已有投屏会话进行中，请先停止当前投屏";
            return res;
        }
        List<DeviceInfo> infos;
        try { infos = discover(ctx, true, true); } catch (Throwable t) { infos = new ArrayList<>(); }
        DeviceInfo ti = null;
        if (infos != null) {
            for (DeviceInfo i : infos) {
                if (i != null && targetUdn.trim().equals(safeStr(i.udn))) { ti = i; break; }
            }
        }
        if (ti == null) {
            res.httpStatus = 404;
            res.error = "目标接收端不在当前搜索列表中，请重新搜索后再试";
            return res;
        }
        if (!ti.online) {
            res.httpStatus = 409;
            res.error = "目标接收端当前离线，请重新选择";
            try { CastFailureStore.recordFailure(ctx, ti, res.error); } catch (Throwable ignored) {}
            return res;
        }
        boolean sameOrig = CastDeviceSwitchPolicy.isSameDevice(ti.udn, ti.ip, e.udn, e.deviceIp);
        if (!sameOrig && safeStr(e.udn).trim().isEmpty() && safeStr(e.deviceIp).trim().isEmpty()
                && !safeStr(e.deviceName).trim().isEmpty()
                && safeStr(e.deviceName).trim().equalsIgnoreCase(safeStr(ti.displayName).trim())) {
            sameOrig = true;
        }
        if (sameOrig) {
            res.httpStatus = 409;
            res.error = "请选择其他在线的投屏接收端，不能选择原设备";
            return res;
        }
        DlnaSender.Device target;
        synchronized (LOCK) { target = cacheDevices.get(ti.udn); }
        if (target == null) {
            for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                if (m != null && deviceMatchesKey(m, ti.udn)) { target = m; break; }
            }
        }
        if (target == null) {
            res.httpStatus = 404;
            res.error = "未找到目标接收端的控制信息，请重新搜索后再试";
            return res;
        }
        String deviceLabel = safeStr(ti.displayName).trim();
        if (deviceLabel.isEmpty()) deviceLabel = target.displayName();
        if (deviceLabel == null || deviceLabel.trim().isEmpty()) deviceLabel = "新接收端";
        Log.i(TAG, "history switch begin source=" + plan.source + " idLen=" + safeStr(e.id).length()
                + " dest=" + deviceLabel + " resumeMs=" + plan.resumeMs + " queue=" + plan.queue.size());

        if (plan.direct) {
            if (curFile == null || !curFile.isFile()) {
                res.httpStatus = 409;
                res.error = "共享文件已不存在（可能已被删除或移动），无法换设备续播";
                return res;
            }
            String lanIp = DlnaSender.pickLanIp();
            int portalPort = LanPortal.port();
            if (lanIp == null || lanIp.isEmpty() || portalPort <= 0) {
                res.httpStatus = 503;
                res.error = "未找到手机局域网地址或内网服务台未启动";
                return res;
            }
            String curRel = normHistRel(e.path);
            String curMime = mediaMimeForName(curFile.getName());
            String kind = plan.kind;
            List<File> plFiles = new ArrayList<>();
            List<String> plRels = new ArrayList<>();
            List<String> plMimes = new ArrayList<>();
            for (String q : plan.queue) {
                String rel = normHistRel(q);
                if (rel.isEmpty() || plFiles.size() >= CastHistorySwitchPolicy.MAX_QUEUE) continue;
                File f = historyShareFile(ctx, shareDir, rel);
                if (f == null || !f.isFile()) continue;
                plFiles.add(f);
                plRels.add(rel);
                plMimes.add(mediaMimeForName(f.getName()));
            }
            int idx = plRels.indexOf(curRel);
            if (idx < 0) {
                plFiles.add(0, curFile);
                plRels.add(0, curRel);
                plMimes.add(0, curMime);
                idx = 0;
                while (plFiles.size() > CastHistorySwitchPolicy.MAX_QUEUE) {
                    plFiles.remove(plFiles.size() - 1);
                    plRels.remove(plRels.size() - 1);
                    plMimes.remove(plMimes.size() - 1);
                }
            } else {
                plFiles.set(idx, curFile);
                plMimes.set(idx, curMime);
            }
            CastDeviceSwitchPolicy.Plan rp = new CastDeviceSwitchPolicy.Plan();
            rp.title = plan.title.isEmpty() ? curFile.getName() : plan.title;
            rp.pageUrl = PAGE_URL;
            rp.sourceUrl = "";
            rp.direct = true;
            rp.directMime = curMime;
            rp.histSource = "lanportal";
            rp.histPath = curRel;
            rp.histId = safeStr(e.id);
            rp.histTitle = rp.title;
            rp.histPageUrl = PAGE_URL;
            rp.histKind = kind;
            rp.histPlayMode = plan.playMode;
            rp.histPlaylistIndex = idx;
            rp.histQueue = new ArrayList<>(plRels);
            rp.posMs = plan.resumeMs;
            rp.durMs = plan.durMs;
            rp.paused = false;
            rp.volume = plan.volume;
            rp.volumeKnown = plan.volumeKnown;
            rp.muted = plan.muted;
            rp.nextRel = plan.nextRel;
            rp.nextTitle = plan.nextTitle;
            rp.queueLength = plRels.size();
            rp.hasNextClue = !plan.nextRel.isEmpty();
            rp.autoNextEnabled = plan.autoNextEnabled;
            rp.pageHasNext = plan.pageHasNext;
            rp.fromHistory = true;
            StartResult r = startCast(ctx, curFile, curRel, curMime, kind, plan.resumeMs, target.udn,
                    lanIp, portalPort, idx, "auto", null, "", "", "", plFiles, plRels, plMimes,
                    plan.playMode, rp);
            if (!r.ok) {
                res.httpStatus = r.httpStatus;
                res.error = r.error == null || r.error.trim().isEmpty()
                        ? "启动历史续播失败，原历史记录已保留，请稍后重试" : r.error;
                return res;
            }
            // 原接收端 best-effort 停止（离线/冻结忽略，不阻断新接收端起播）。
            final DlnaSender.Device oldDev;
            DlnaSender.Device tmp = null;
            synchronized (LOCK) { tmp = cacheDevices.get(safeStr(e.udn)); }
            if (tmp == null) {
                for (DlnaSender.Device m : CastManualStore.list(ctx)) {
                    if (m != null && deviceMatchesKey(m, safeStr(e.udn))) { tmp = m; break; }
                }
            }
            oldDev = tmp;
            if (oldDev != null && !oldDev.udn.equals(target.udn)) {
                Thread stopOld = new Thread(() -> {
                    try { DlnaSender.stop(oldDev); } catch (Throwable ignored) {}
                }, "cast-history-stop-old");
                stopOld.setDaemon(true);
                stopOld.start();
            }
            res.ok = true;
            res.historyId = safeStr(e.id);
            res.deviceName = deviceLabel;
            res.deviceIp = safeStr(target.ip);
            res.udn = safeStr(target.udn);
            res.resumeMs = plan.resumeMs;
            res.durationMs = plan.durMs;
            res.resumeAdjusted = plan.resumeAdjusted;
            res.resumeNote = plan.resumeNote;
            res.queueLength = plRels.size();
            res.nextRel = plan.nextRel;
            res.direct = true;
            res.message = "正在切换到 " + deviceLabel + " 续播…";
            Log.i(TAG, "history switch lanportal ok dest=" + deviceLabel + " idx=" + idx
                    + " queue=" + plRels.size() + " resumeMs=" + plan.resumeMs);
            return res;
        }

        // 影视站/代理历史：按保存的媒体源地址重新建立代理会话并走续播序列。
        String mediaKind = plan.mediaKind;
        if (mediaKind.isEmpty()) mediaKind = CastMediaProxy.kindForUrl(plan.mediaUrl);
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = plan.mediaUrl;
        info.kind = mediaKind;
        info.title = plan.title;
        info.pageUrl = plan.pageUrl;
        info.currentMs = plan.resumeMs;
        info.durationMs = plan.durMs;
        CastDeviceSwitchPolicy.Plan rp = new CastDeviceSwitchPolicy.Plan();
        rp.title = plan.title;
        rp.pageUrl = plan.pageUrl;
        rp.sourceUrl = plan.mediaUrl;
        rp.direct = false;
        rp.directMime = "";
        rp.histSource = plan.source.isEmpty() ? "maccms" : plan.source;
        rp.histPath = "";
        rp.histId = safeStr(e.id);
        rp.histTitle = plan.title;
        rp.histPageUrl = plan.pageUrl;
        rp.histKind = plan.kind;
        rp.histPlayMode = plan.playMode;
        rp.histPlaylistIndex = plan.playlistIndex;
        rp.histQueue = new ArrayList<>(plan.queue);
        rp.posMs = plan.resumeMs;
        rp.durMs = plan.durMs;
        rp.paused = false;
        rp.volume = plan.volume;
        rp.volumeKnown = plan.volumeKnown;
        rp.muted = plan.muted;
        rp.nextRel = plan.nextRel;
        rp.nextTitle = plan.nextTitle;
        rp.queueLength = plan.queue.size();
        rp.hasNextClue = plan.pageHasNext || !plan.nextRel.isEmpty();
        rp.autoNextEnabled = plan.autoNextEnabled;
        rp.pageHasNext = plan.pageHasNext;
        rp.fromHistory = true;
        boolean started;
        try {
            started = CastService.startCastProxyWithResume(ctx, info, target, plan.mediaUa, plan.pageUrl,
                    plan.title, rp.histSource, "", safeStr(e.id), plan.kind, plan.playMode,
                    plan.queue, plan.playlistIndex, rp);
        } catch (Throwable t) {
            started = false;
        }
        if (!started) {
            res.httpStatus = 409;
            res.error = PowerGuard.castBlockedByPower(ctx)
                    ? "低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试"
                    : "启动历史续播失败，原历史记录已保留，请稍后重试";
            return res;
        }
        res.ok = true;
        res.historyId = safeStr(e.id);
        res.deviceName = deviceLabel;
        res.deviceIp = safeStr(target.ip);
        res.udn = safeStr(target.udn);
        res.resumeMs = plan.resumeMs;
        res.durationMs = plan.durMs;
        res.resumeAdjusted = plan.resumeAdjusted;
        res.resumeNote = plan.resumeNote;
        res.queueLength = plan.queue.size();
        res.nextRel = plan.nextRel;
        res.direct = false;
        res.message = "正在切换到 " + deviceLabel + " 续播…";
        Log.i(TAG, "history switch proxy ok dest=" + deviceLabel + " resumeMs=" + plan.resumeMs
                + " kind=" + mediaKind);
        return res;
    }

    private static String safeStr(String v) {
        return v == null ? "" : v;
    }

    /** 调用方持 LOCK：生成完整播放队列 JSON（不暴露 token/URL）。 */
    private static String queueJsonLocked(Active a) {
        if (a == null || a.playlistRels == null || a.playlistRels.isEmpty()) return "[]";
        int n = a.playlistRels.size();
        int cur = a.playlistIndex;
        int ni = CastQueuePolicy.nextIndexFor(a.playlistRels, cur, a.mode, a.manualNextRel);
        boolean prefetched = a.nextMedia != null && a.prefetchOk;
        StringBuilder q = new StringBuilder(256);
        q.append('[');
        for (int i = 0; i < n; i++) {
            if (i > 0) q.append(',');
            String rel = safeStr(a.playlistRels.get(i));
            String mime = i < a.playlistMimes.size() ? safeStr(a.playlistMimes.get(i)) : "";
            String title = "";
            if (i < a.playlistFiles.size() && a.playlistFiles.get(i) != null) {
                title = a.playlistFiles.get(i).getName();
            }
            if (title.isEmpty()) title = CastQueuePolicy.baseName(rel);
            String kind = CastQueuePolicy.kindOf(mime, rel);
            long dur = 0;
            Long known = a.queueDurations.get(rel);
            if (known != null) dur = Math.max(0L, known);
            boolean isCur = i == cur;
            boolean isNext = i == ni && ni >= 0;
            q.append("{\"index\":").append(i)
                    .append(",\"rel\":\"").append(js(rel)).append("\"")
                    .append(",\"title\":\"").append(js(title)).append("\"")
                    .append(",\"mime\":\"").append(js(mime)).append("\"")
                    .append(",\"kind\":\"").append(js(kind)).append("\"")
                    .append(",\"durationMs\":").append(dur)
                    .append(",\"current\":").append(isCur)
                    .append(",\"next\":").append(isNext)
                    .append(",\"prefetched\":").append(isNext && prefetched)
                    .append("}");
        }
        q.append(']');
        return q.toString();
    }

    /** 3.5.150：队列编辑结果（由 LanPortal /api/cast/queue 映射 JSON）。 */
    static final class QueueEditResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        String message = "";
        String action = "";
        boolean needsRestart;
        boolean needsStop;
        boolean nextChanged;
        int index = -1;
        String startRel = "";
        int startIndex = -1;
        String mode = "";
        String playlistText = "";
        String playlistJson = "[]";
        int queueRevision;
        String statusJson = "";
    }

    private static CastQueuePolicy.State stateOfLocked(Active a) {
        CastQueuePolicy.State st = new CastQueuePolicy.State();
        st.mode = CastQueuePolicy.normalizeMode(a.mode);
        st.current = a.playlistIndex;
        st.manualNextRel = safeStr(a.manualNextRel);
        int n = Math.min(a.playlistRels.size(), Math.min(a.playlistFiles.size(), a.playlistMimes.size()));
        for (int i = 0; i < n; i++) {
            String rel = safeStr(a.playlistRels.get(i));
            String mime = safeStr(a.playlistMimes.get(i));
            File f = a.playlistFiles.get(i);
            String title = f != null ? f.getName() : CastQueuePolicy.baseName(rel);
            Long d = a.queueDurations.get(rel);
            st.items.add(new CastQueuePolicy.Item(rel, title, mime, CastQueuePolicy.kindOf(mime, rel),
                    d == null ? 0L : d));
        }
        return CastQueuePolicy.normalized(st);
    }

    /** 写回 Active 的队列快照、重算下一项、作废旧 token 并重新登记预载 token；调用方持 LOCK。 */
    private static void applyQueueStateLocked(Active a, CastQueuePolicy.State st, Context ctx) {
        List<File> files = new ArrayList<>();
        List<String> rels = new ArrayList<>();
        List<String> mimes = new ArrayList<>();
        for (CastQueuePolicy.Item it : st.items) {
            String rel = safeStr(it.rel);
            File f = null;
            int old = a.playlistRels.indexOf(rel);
            if (old >= 0 && old < a.playlistFiles.size()) f = a.playlistFiles.get(old);
            if (f == null || !f.isFile()) {
                // 相对路径无法在此安全解析时保留旧 File 或跳过；当前队列最初由 LanPortal 校验过存在性。
                if (old < 0) continue;
            }
            files.add(f);
            rels.add(rel);
            mimes.add(safeStr(it.mime));
            if (it.durationMs > 0) a.queueDurations.put(rel, it.durationMs);
        }
        a.playlistFiles.clear();
        a.playlistFiles.addAll(files);
        a.playlistRels.clear();
        a.playlistRels.addAll(rels);
        a.playlistMimes.clear();
        a.playlistMimes.addAll(mimes);
        a.mode = CastQueuePolicy.normalizeMode(st.mode);
        a.playlistIndex = st.current >= 0 && st.current < rels.size() ? st.current : -1;
        a.manualNextRel = safeStr(st.manualNextRel);
        a.queueRevision++;
        // 作废旧预载 token，防止旧 URL 继续有效。
        a.nextMedia = null;
        a.nextUrl = "";
        a.nextRel = "";
        a.nextTitle = "";
        a.nextSubtitleFile = null;
        a.nextSubtitleName = "";
        a.nextSubtitleMime = "";
        a.nextSubtitleToken = "";
        a.nextSubtitleUrl = "";
        a.prefetchOk = false;
        a.prefetchGen++;
        // 重新登记下一项 token（复用现有预载 token 机制，不重复登记当前 token）。
        int ni = CastQueuePolicy.nextIndexFor(a.playlistRels, a.playlistIndex, a.mode, a.manualNextRel);
        if (ni >= 0 && ni < a.playlistRels.size() && ni < a.playlistFiles.size() && ni < a.playlistMimes.size()) {
            File nf = a.playlistFiles.get(ni);
            String nrel = safeStr(a.playlistRels.get(ni));
            String nmime = safeStr(a.playlistMimes.get(ni));
            if (nf != null && nf.isFile() && !nrel.isEmpty()) {
                long expiresAt = System.currentTimeMillis() + TOKEN_TTL_MS;
                String token = randomHex(16);
                String url = "http://" + a.lanIp + ":" + a.portalPort + "/castmedia/" + token
                        + "/" + urlEncPath(nf.getName());
                TokenMedia tm = new TokenMedia(nf, nf.getName(), nmime, token, expiresAt);
                String nkind = CastQueuePolicy.kindOf(nmime, nrel);
                SubtitlePick pick = resolveSubtitle(nf, nrel, nkind, "auto");
                a.nextMedia = tm;
                a.nextUrl = url;
                a.nextRel = nrel;
                a.nextTitle = nf.getName();
                if (pick.error == null && pick.file != null) {
                    String subTok = randomHex(16);
                    a.nextSubtitleToken = subTok;
                    a.nextSubtitleUrl = "http://" + a.lanIp + ":" + a.portalPort + "/castmedia/" + token
                            + "/subtitle/" + subTok + "/" + urlEncPath(pick.name);
                    a.nextSubtitleFile = pick.file;
                    a.nextSubtitleName = pick.name;
                    a.nextSubtitleMime = pick.mime;
                }
            }
        }
        if (ctx != null) {
            final ArrayList<String> q = new ArrayList<>(a.playlistRels);
            CastService.notifyQueueEdited(a.mode, q, a.playlistIndex);
        }
    }

    /**
     * 3.5.150：编辑当前投屏播放队列。
     * 支持 move_up / move_down / remove / play_next(set_next) / play / play_now / mode。
     * - 非当前项移动/移除/置为下一项/切换模式：立即写回会话队列，重算下一项并 best-effort 覆盖预载；
     * - 立即播放/移除当前项：返回 needsRestart/startRel/playlist，由调用方停旧会话并按现有 /api/cast/start 流程开新会话；
     * - 队列移空：返回 needsStop，调用方停止并中文提示。
     */
    static QueueEditResult editQueue(Context ctx, String actionRaw, int index, int revision, String modeArg) {
        QueueEditResult r = new QueueEditResult();
        String action = safeStr(actionRaw).trim().toLowerCase(Locale.ROOT);
        if ("set_next".equals(action) || "next".equals(action)) action = "play_next";
        if ("play_now".equals(action) || "play".equals(action)) action = "play";
        r.action = action;
        if (!"move_up".equals(action) && !"move_down".equals(action) && !"remove".equals(action)
                && !"play_next".equals(action) && !"play".equals(action) && !"mode".equals(action)) {
            r.httpStatus = 400;
            r.error = "不支持的队列操作，仅支持上移/下移/移除/下一项/立即播放/切换模式";
            return r;
        }
        Active a;
        DlnaSender.Device dev;
        synchronized (LOCK) {
            a = active;
            if (a == null) {
                r.httpStatus = 409;
                r.error = "当前没有进行中的投屏播放队列";
                return r;
            }
            if (revision > 0 && revision != a.queueRevision) {
                r.httpStatus = 409;
                r.error = "队列已被其他操作更新，请刷新队列后重试";
                return r;
            }
            dev = cacheDevices.get(a.udn);
            CastQueuePolicy.State st = stateOfLocked(a);
            CastQueuePolicy.Result pr;
            if ("mode".equals(action)) {
                pr = CastQueuePolicy.setMode(st, modeArg);
            } else if ("move_up".equals(action)) {
                pr = CastQueuePolicy.moveUp(st, index);
            } else if ("move_down".equals(action)) {
                pr = CastQueuePolicy.moveDown(st, index);
            } else if ("remove".equals(action)) {
                pr = CastQueuePolicy.remove(st, index);
            } else if ("play_next".equals(action)) {
                pr = CastQueuePolicy.playNext(st, index);
            } else {
                pr = CastQueuePolicy.playNow(st, index);
            }
            if (pr == null || !pr.ok) {
                r.httpStatus = 409;
                r.error = pr == null || pr.error.isEmpty() ? "队列操作失败，请刷新后重试" : pr.error;
                return r;
            }
            r.action = action;
            r.message = pr.message;
            r.needsRestart = pr.needsRestart;
            r.needsStop = pr.needsStop;
            r.nextChanged = pr.nextChanged;
            r.index = pr.index;
            if (pr.state.items.isEmpty()) {
                // 空队列：写回会话队列（历史记录保留），由调用方停止会话；best-effort 清空接收端预载。
                applyQueueStateLocked(a, pr.state, ctx);
                if (dev != null) firePrefetch(dev, a);
                r.startIndex = -1;
                r.startRel = "";
                r.mode = a.mode;
                r.playlistText = "";
                r.queueRevision = a.queueRevision;
                r.playlistJson = queueJsonLocked(a);
                r.index = -1;
                r.ok = true;
                return r;
            }
            CastQueuePolicy.State after = pr.state;
            // 先保存文件引用再重排（applyQueueStateLocked 会按 rel 查找旧文件）。
            applyQueueStateLocked(a, after, ctx);
            r.mode = a.mode;
            r.startIndex = a.playlistIndex;
            r.startRel = a.playlistIndex >= 0 && a.playlistIndex < a.playlistRels.size()
                    ? a.playlistRels.get(a.playlistIndex) : "";
            r.playlistText = joinLines(a.playlistRels);
            r.queueRevision = a.queueRevision;
            r.playlistJson = queueJsonLocked(a);
            r.startIndex = a.playlistIndex;
            // 3.5.150：任何会改变下一项的编辑都 best-effort 覆盖/清空接收端旧预载。
            if (dev != null) firePrefetch(dev, a);
            if (pr.needsRestart) {
                r.ok = true;
                r.statusJson = "";
                return r;
            }
            r.ok = true;
            r.statusJson = "";
        }
        if (r.ok && !r.needsRestart) {
            try {
                r.statusJson = statusJson(ctx);
            } catch (Throwable ignored) {
                r.statusJson = "";
            }
        }
        Log.i(TAG, "queue edit action=" + action + " idx=" + index + " ok=" + r.ok
                + " restart=" + r.needsRestart + " stop=" + r.needsStop + " rev=" + r.queueRevision);
        return r;
    }

    private static String joinLines(List<String> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append('\n');
                sb.append(safeStr(list.get(i)));
            }
        }
        return sb.toString();
    }

    /** 3.5.119：LanPortal 投屏控制（仅当前 LanPortal 直连共享文件会话）。 */
    static final class ControlResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        String message = "";
        String action = "";
    }

    static ControlResult control(Context ctx, String action, boolean hasPos, long posMs,
                                 int volumeSet, int volumeDelta, int muteTarget) {
        ControlResult r = new ControlResult();
        r.action = action == null ? "" : action;
        CastService.Snapshot s = CastService.currentSnapshot();
        if (s == null || !s.active) {
            r.httpStatus = 409;
            r.error = "当前没有进行中的投屏会话";
            return r;
        }
        if (!s.direct || !PAGE_URL.equals(s.pageUrl)) {
            r.httpStatus = 409;
            r.error = "当前投屏会话不属于内网共享文件投屏，无法控制";
            return r;
        }
        CastService svc = CastService.peek();
        if (svc == null) {
            r.httpStatus = 409;
            r.error = "投屏服务未就绪，请稍后重试";
            return r;
        }
        CastService.ControlOutcome out = svc.controlForBridge(action, hasPos, posMs, volumeSet, volumeDelta, muteTarget);
        if (out == null || !out.ok) {
            r.ok = false;
            r.error = out == null || out.error == null || out.error.isEmpty() ? "控制失败，请稍后重试" : out.error;
            boolean conflict = r.error.contains("不属于") || r.error.contains("没有进行中")
                    || r.error.contains("已结束") || r.error.contains("图片投屏不支持")
                    || r.error.contains("缺少进度") || r.error.contains("不支持的控制动作");
            r.httpStatus = conflict ? 409 : 502;
        } else {
            r.ok = true;
            r.message = out.message == null ? "" : out.message;
        }
        Log.i(TAG, "lan cast control action=" + r.action + " ok=" + r.ok + " err=" + r.error);
        return r;
    }

    /** 3.5.168：睡眠定时设置/查询/取消结果（LanPortal /api/cast/sleep 统一响应）。 */
    static final class SleepResult {
        boolean ok;
        int httpStatus = 200;
        String error = "";
        String message = "";
        boolean active;
        int minutes;
        long deadlineMs;
        long remainMs;
        String stopAt = "";
        String remaining = "";
        String statusText = "";
        boolean hadTimer;
        /** 3.5.169：duration / end_of_item；endOfItem 表示本集播完模式（无截止时间与剩余时长）。 */
        String mode = CastSleepTimerPolicy.MODE_DURATION;
        boolean endOfItem;
    }

    static SleepResult sleepAction(Context ctx, String action, String minutesRaw) {
        return sleepAction(ctx, action, minutesRaw, "");
    }

    static SleepResult sleepAction(Context ctx, String action, String minutesRaw, String modeRaw) {
        ensureEndListener();
        SleepResult r = new SleepResult();
        String act = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if (act.isEmpty()) act = "status";
        String reqMode = modeRaw == null ? "" : modeRaw.trim().toLowerCase(Locale.ROOT);
        if (("end_of_item".equals(act) || "end-of-item".equals(act) || "eoi".equals(act)
                || "set_end_of_item".equals(act)) && reqMode.isEmpty()) {
            reqMode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
            act = "set";
        }
        boolean wantEndOfItem = CastSleepTimerPolicy.isEndOfItemMode(reqMode);
        try {
            if ("set".equals(act)) {
                CastService svc = CastService.peek();
                CastService.Snapshot s0 = CastService.currentSnapshot();
                if (svc == null || s0 == null || !s0.active) {
                    r.httpStatus = 409;
                    r.error = CastSleepTimerPolicy.NO_ACTIVE_MESSAGE;
                    fillSleepFields(r);
                    return r;
                }
                if (wantEndOfItem) {
                    CastService.SleepOutcome o = svc.setSleepTimerEndOfItemForBridge();
                    if (o == null || !o.ok) {
                        r.ok = false;
                        r.error = o == null || o.error == null || o.error.isEmpty()
                                ? "设置本集播完停止失败，请稍后重试" : o.error;
                        r.httpStatus = r.error.contains("没有进行中") ? 409 : 500;
                        fillSleepFields(r);
                        return r;
                    }
                    r.ok = true;
                    r.message = o.message == null ? "" : o.message;
                    r.hadTimer = true;
                    r.mode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
                    r.endOfItem = true;
                    fillSleepFields(r);
                    if (r.message == null || r.message.isEmpty()) r.message = CastSleepTimerPolicy.END_OF_ITEM_SET_MESSAGE;
                    return r;
                }
                CastSleepTimerPolicy.ParseResult pr = CastSleepTimerPolicy.parseMinutes(minutesRaw);
                if (!pr.ok) {
                    r.httpStatus = 400;
                    r.error = pr.error;
                    fillSleepFields(r);
                    return r;
                }
                CastService.SleepOutcome o = svc.setSleepTimerForBridge(pr.minutes);
                if (o == null || !o.ok) {
                    r.ok = false;
                    r.error = o == null || o.error == null || o.error.isEmpty()
                            ? "设置定时停止失败，请稍后重试" : o.error;
                    r.httpStatus = r.error.contains("没有进行中") ? 409 : 500;
                    fillSleepFields(r);
                    return r;
                }
                r.ok = true;
                r.message = o.message == null ? "" : o.message;
                r.hadTimer = true;
                r.mode = CastSleepTimerPolicy.MODE_DURATION;
                r.endOfItem = false;
            } else if ("cancel".equals(act) || "clear".equals(act) || "off".equals(act) || "disable".equals(act)) {
                CastService svc = CastService.peek();
                if (svc != null) {
                    CastService.SleepOutcome o = svc.cancelSleepTimerForBridge();
                    if (o == null || !o.ok) {
                        r.ok = false;
                        r.error = o == null || o.error == null || o.error.isEmpty()
                                ? "取消定时停止失败，请稍后重试" : o.error;
                        r.httpStatus = 500;
                        fillSleepFields(r);
                        return r;
                    }
                    r.ok = true;
                    r.hadTimer = o.hadTimer;
                    r.message = o.message == null || o.message.isEmpty()
                            ? CastSleepTimerPolicy.cancelMessage(o.hadTimer) : o.message;
                } else {
                    CastSleepTimerPolicy.Timer old = null;
                    try { old = CastSleepStore.load(ctx); } catch (Throwable ignored) {}
                    boolean had = old != null;
                    try { CastSleepStore.clear(ctx); } catch (Throwable ignored) {}
                    r.ok = true;
                    r.hadTimer = had;
                    r.message = CastSleepTimerPolicy.cancelMessageFor(old, had);
                }
            } else if ("status".equals(act) || "get".equals(act) || "query".equals(act)) {
                r.ok = true;
            } else {
                r.httpStatus = 400;
                r.error = "不支持的定时操作，仅支持 set/status/cancel";
                fillSleepFields(r);
                return r;
            }
        } catch (Throwable e) {
            r.ok = false;
            r.httpStatus = 500;
            r.error = "定时停止操作失败，请稍后重试";
            Log.w(TAG, "sleep action error: " + e.getClass().getSimpleName());
        }
        fillSleepFields(r);
        if (r.ok && (r.message == null || r.message.isEmpty()) && r.active) r.message = r.statusText;
        Log.i(TAG, "lan cast sleep action=" + act + " ok=" + r.ok + " active=" + r.active
                + " minutes=" + r.minutes + " remainMs=" + r.remainMs + " err=" + r.error);
        return r;
    }

    private static void fillSleepFields(SleepResult r) {
        if (r == null) return;
        CastService.Snapshot s = CastService.currentSnapshot();
        long now = System.currentTimeMillis();
        boolean eoi = s != null && s.active && s.sleepTimerActive
                && (s.sleepEndOfItem || CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(s.sleepMode));
        if (eoi) {
            r.active = true;
            r.mode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
            r.endOfItem = true;
            r.minutes = 0;
            r.deadlineMs = 0;
            r.remainMs = 0;
            r.stopAt = "";
            r.remaining = "";
            r.statusText = CastSleepTimerPolicy.END_OF_ITEM_STATUS;
        } else if (s != null && s.active && s.sleepTimerActive && s.sleepDeadlineMs > 0) {
            long remain = CastSleepTimerPolicy.remainingMs(s.sleepDeadlineMs, now);
            r.active = true;
            r.mode = CastSleepTimerPolicy.MODE_DURATION;
            r.endOfItem = false;
            r.minutes = s.sleepMinutes;
            r.deadlineMs = s.sleepDeadlineMs;
            r.remainMs = remain;
            r.stopAt = CastSleepTimerPolicy.formatStopTime(s.sleepDeadlineMs);
            r.remaining = CastSleepTimerPolicy.formatRemaining(remain);
            r.statusText = CastSleepTimerPolicy.statusText(s.sleepDeadlineMs, now);
        } else {
            r.active = false;
            r.mode = CastSleepTimerPolicy.MODE_DURATION;
            r.endOfItem = false;
            r.minutes = 0;
            r.deadlineMs = 0;
            r.remainMs = 0;
            r.stopAt = "";
            r.remaining = "";
            r.statusText = "";
        }
    }

    static String devicesJson(List<DeviceInfo> list) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"ok\":true,\"devices\":[");
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                DeviceInfo d = list.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"name\":\"").append(js(d.name)).append("\",\"ip\":\"").append(js(d.ip))
                        .append("\",\"udn\":\"").append(js(d.udn)).append("\",\"model\":\"")
                        .append(js(d.model)).append("\",\"manual\":").append(d.manual)
                        .append(",\"originalName\":\"").append(js(d.originalName)).append("\"")
                        .append(",\"alias\":\"").append(js(d.alias)).append("\"")
                        .append(",\"displayName\":\"").append(js(d.displayName)).append("\"")
                        .append(",\"addr\":\"").append(js(d.addr)).append("\"")
                        .append(",\"location\":\"").append(js(d.location)).append("\"")
                        .append(",\"online\":").append(d.online)
                        .append(",\"latencyMs\":").append(d.latencyMs)
                        .append(",\"lastUsed\":").append(d.lastUsed)
                        .append(",\"lastUsedAt\":").append(d.lastUsedAt)
                        .append(",\"favorite\":").append(d.favorite)
                        .append(",\"failureTag\":\"").append(js(d.failureTag)).append("\"}");
            }
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String stateText(String state) {
        String up = state == null ? "" : state.toUpperCase(Locale.ROOT);
        if ("PLAYING".equals(up)) return "正在播放";
        if ("PAUSED_PLAYBACK".equals(up)) return "已暂停";
        if ("TRANSITIONING".equals(up)) return "缓冲中…";
        if ("STOPPED".equals(up)) return "已停止";
        if ("NO_MEDIA_PRESENT".equals(up)) return "无媒体";
        return "已连接";
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RNG.nextBytes(b);
        StringBuilder sb = new StringBuilder(bytes * 2);
        for (byte x : b) sb.append(String.format(Locale.US, "%02x", x & 0xff));
        return sb.toString();
    }

    private static String urlEncPath(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (Throwable e) {
            return "";
        }
    }

    private static String js(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format(Locale.US, "\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 3.5.170: receiver picture/subtitle presets returned from the vendor LAN endpoint. */
    static final class ReceiverPrefsResult {
        boolean ok;
        int httpStatus = 200;
        boolean supported;
        boolean needsUpgrade;
        String version = "";
        String error = "";
        String message = "";
        String videoAspect = "FIT";
        String videoAspectLabel = "适应";
        String subtitleSize = "STANDARD";
        String subtitleSizeLabel = "标准";
        boolean subtitleBackground = true;
        String subtitleBackgroundLabel = "开";
        boolean speedSupported;
        boolean speedNeedsUpgrade;
        String playbackSpeed = "1.0x";
        String playbackSpeedLabel = "1.0x";
    }

    private static void copyState(ReceiverPrefsResult r, CastReceiverPrefsPolicy.State st) {
        r.version = st.version == null ? "" : st.version;
        r.videoAspect = st.videoAspect == null ? "FIT" : st.videoAspect;
        r.videoAspectLabel = st.videoAspectLabel == null ? CastReceiverPrefsPolicy.aspectLabel(r.videoAspect) : st.videoAspectLabel;
        r.subtitleSize = st.subtitleSize == null ? "STANDARD" : st.subtitleSize;
        r.subtitleSizeLabel = st.subtitleSizeLabel == null ? CastReceiverPrefsPolicy.sizeLabel(r.subtitleSize) : st.subtitleSizeLabel;
        r.subtitleBackground = st.subtitleBackground;
        r.subtitleBackgroundLabel = st.subtitleBackgroundLabel == null
                ? CastReceiverPrefsPolicy.backgroundLabel(st.subtitleBackground) : st.subtitleBackgroundLabel;
        r.speedSupported = st.speedSupported;
        r.speedNeedsUpgrade = st.speedNeedsUpgrade;
        r.playbackSpeed = CastReceiverPrefsPolicy.speedLabel(st.playbackSpeed);
        r.playbackSpeedLabel = r.playbackSpeed;
    }

    private static String receiverHostLocked(CastService.Snapshot s, Active a) {
        String host = s == null ? "" : CastReceiverPrefsPolicy.sanitizeHost(s.deviceIp);
        DlnaSender.Device dev = null;
        if (a != null) {
            synchronized (LOCK) {
                dev = cacheDevices.get(a.udn);
            }
        }
        if (host.isEmpty() && dev != null) host = CastReceiverPrefsPolicy.sanitizeHost(dev.ip);
        if (host.isEmpty() && dev != null) {
            String loc = dev.location != null && !dev.location.isEmpty() ? dev.location : dev.avControlUrl;
            if (loc != null && !loc.isEmpty()) {
                try {
                    host = CastReceiverPrefsPolicy.sanitizeHost(new URL(loc).getHost());
                } catch (Throwable ignored) {
                    host = "";
                }
            }
        }
        return host;
    }

    /** 3.5.170: proxy LanPortal GET/POST to `http://<receiver IP>:49152/__agentos/player-prefs`. */
    static ReceiverPrefsResult receiverPrefs(Context ctx, String action, String fieldRaw, String valueRaw) {
        ReceiverPrefsResult r = new ReceiverPrefsResult();
        String act = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if (act.isEmpty()) act = "get";
        boolean isPost = "set".equals(act) || "post".equals(act) || "update".equals(act);
        if (!isPost && !"get".equals(act) && !"status".equals(act)) {
            r.httpStatus = 400;
            r.error = "不支持的接收端设置操作，仅支持 get/set";
            return r;
        }
        CastService.Snapshot s = CastService.currentSnapshot();
        Active a;
        synchronized (LOCK) {
            a = active;
        }
        // 3.5.172：原生迷你条/投屏卡片对所有活动视频投屏开放（含 maccms 与 LanPortal 直连），
        // 只要快照有接收端 IP 即可；音频/图片/无会话保持拒绝。
        if (s == null || !s.active
                || !CastReceiverPrefsPolicy.isVideoCast(true, s.mime, a == null ? "" : a.kind)) {
            r.httpStatus = 409;
            r.error = CastReceiverPrefsPolicy.NO_VIDEO_SESSION;
            return r;
        }
        String host = receiverHostLocked(s, a);
        String url = CastReceiverPrefsPolicy.buildUrl(host);
        if (url.isEmpty()) {
            r.httpStatus = 502;
            if (isPost) {
                r.needsUpgrade = true;
                r.error = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
            } else {
                r.ok = true;
                r.needsUpgrade = true;
                r.message = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
            }
            return r;
        }
        String field = "";
        String postBody = "";
        if (isPost) {
            field = CastReceiverPrefsPolicy.normalizeField(fieldRaw);
            if (field.isEmpty()) {
                r.httpStatus = 400;
                r.error = "不支持的设置项，仅支持 videoAspect / subtitleSize / subtitleBackground / playbackSpeed";
                return r;
            }
            postBody = CastReceiverPrefsPolicy.postBody(field, valueRaw);
            if (postBody == null || postBody.isEmpty()) {
                r.httpStatus = 400;
                if (CastReceiverPrefsPolicy.FIELD_ASPECT.equals(field)) {
                    r.error = "画面比例值不合法，请重新选择";
                } else if (CastReceiverPrefsPolicy.FIELD_SIZE.equals(field)) {
                    r.error = "字幕大小值不合法，请重新选择";
                } else if (CastReceiverPrefsPolicy.FIELD_SPEED.equals(field)) {
                    r.error = "播放速度值不合法，请重新选择";
                } else {
                    r.error = "字幕背景值不合法，请重新选择";
                }
                return r;
            }
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(1200);
            conn.setReadTimeout(1600);
            conn.setUseCaches(false);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Connection", "close");
            conn.setRequestProperty("Accept", "application/json");
            if (isPost) {
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                byte[] data = postBody.getBytes("UTF-8");
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
                conn.setFixedLengthStreamingMode(data.length);
                OutputStream os = conn.getOutputStream();
                try {
                    os.write(data);
                    os.flush();
                } finally {
                    try { os.close(); } catch (Throwable ignored) {}
                }
            } else {
                conn.setRequestMethod("GET");
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = readLimited(is, 16384);
            if (code == 404 || code == 405 || code == 501) {
                if (isPost) {
                    r.ok = false;
                    r.httpStatus = 502;
                    r.needsUpgrade = true;
                    r.error = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
                } else {
                    r.ok = true;
                    r.supported = false;
                    r.needsUpgrade = true;
                    r.message = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
                }
                Log.i(TAG, "receiver prefs endpoint unsupported http=" + code + " host=" + host);
                return r;
            }
            if (code == 200) {
                CastReceiverPrefsPolicy.State st = CastReceiverPrefsPolicy.parseStateJson(body);
                if (st.supported) {
                    r.ok = true;
                    r.supported = true;
                    r.needsUpgrade = false;
                    r.httpStatus = 200;
                    r.speedSupported = st.speedSupported;
                    r.speedNeedsUpgrade = st.speedNeedsUpgrade;
                    copyState(r, st);
                    if (isPost && CastReceiverPrefsPolicy.FIELD_SPEED.equals(field) && !st.speedSupported) {
                        // 3.5.176: old receiver ignored the unknown speed field; keep base
                        // capability, report a speed-only upgrade hint and do not change state.
                        r.ok = false;
                        r.supported = true;
                        r.speedSupported = false;
                        r.speedNeedsUpgrade = true;
                        r.needsUpgrade = false;
                        r.httpStatus = 502;
                        r.error = CastReceiverPrefsPolicy.OLD_SPEED_HINT;
                        Log.i(TAG, "receiver prefs speed unsupported action=" + act + " host=" + host);
                        return r;
                    }
                    if (isPost) {
                        r.message = st.message != null && !st.message.isEmpty()
                                ? st.message : CastReceiverPrefsPolicy.messageFor(field, st);
                    }
                    Log.i(TAG, "receiver prefs ok action=" + act + " host=" + host
                            + " aspect=" + r.videoAspect + " size=" + r.subtitleSize + " bg=" + r.subtitleBackground + " speed=" + r.playbackSpeed + " speedSupported=" + r.speedSupported);
                    return r;
                }
                if (isPost) {
                    r.ok = false;
                    r.httpStatus = st.needsUpgrade ? 502 : 502;
                    r.needsUpgrade = st.needsUpgrade;
                    r.error = st.needsUpgrade ? CastReceiverPrefsPolicy.OLD_RECEIVER_HINT
                            : (st.error.isEmpty() ? CastReceiverPrefsPolicy.BAD_RESPONSE : st.error);
                } else if (st.needsUpgrade) {
                    r.ok = true;
                    r.supported = false;
                    r.needsUpgrade = true;
                    r.message = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
                } else {
                    r.ok = false;
                    r.supported = false;
                    r.httpStatus = 502;
                    r.error = st.error.isEmpty() ? CastReceiverPrefsPolicy.BAD_RESPONSE : st.error;
                }
                return r;
            }
            if (isPost) {
                CastReceiverPrefsPolicy.State est = CastReceiverPrefsPolicy.parseStateJson(body);
                if (CastReceiverPrefsPolicy.FIELD_SPEED.equals(field)) {
                    // Old 1.0.38 returns 400 no-fields for unknown playbackSpeed: show speed hint.
                    r.ok = false;
                    r.supported = true;
                    r.speedSupported = false;
                    r.speedNeedsUpgrade = true;
                    r.needsUpgrade = false;
                    r.httpStatus = 502;
                    r.error = CastReceiverPrefsPolicy.OLD_SPEED_HINT;
                } else {
                    r.ok = false;
                    r.httpStatus = code == 400 ? 400 : 502;
                    r.error = est.error != null && !est.error.isEmpty() ? est.error
                            : ("接收端拒绝设置请求（HTTP " + code + "）");
                }
            } else {
                r.ok = false;
                r.httpStatus = 502;
                r.error = "读取接收端画面与字幕设置失败（HTTP " + code + "）";
            }
        } catch (Throwable e) {
            Log.i(TAG, "receiver prefs network failure action=" + act + " host=" + host + " err=" + e.getClass().getSimpleName());
            if (isPost) {
                r.ok = false;
                r.httpStatus = 502;
                if (CastReceiverPrefsPolicy.FIELD_SPEED.equals(field)) {
                    // 3.5.176: speed submit failure degrades to a clear speed hint without
                    // disabling the already-confirmed aspect/subtitle controls; poll resyncs.
                    r.supported = true;
                    r.speedSupported = false;
                    r.speedNeedsUpgrade = true;
                    r.needsUpgrade = false;
                    r.error = CastReceiverPrefsPolicy.OLD_SPEED_HINT;
                } else {
                    r.needsUpgrade = true;
                    r.error = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
                }
            } else {
                r.ok = true;
                r.supported = false;
                r.needsUpgrade = true;
                r.message = CastReceiverPrefsPolicy.OLD_RECEIVER_HINT;
            }
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
        return r;
    }

    private static String readLimited(InputStream is, int max) throws java.io.IOException {
        if (is == null) return "";
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) > 0) {
                if (bos.size() + n > max) throw new java.io.IOException("too large");
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            try { is.close(); } catch (Throwable ignored) {}
        }
    }
}