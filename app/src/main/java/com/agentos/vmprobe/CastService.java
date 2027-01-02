package com.agentos.vmprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.net.wifi.WifiManager;
import android.widget.Toast;
import android.webkit.CookieManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 3.5.114：投屏会话前台服务。
 *
 * <p>把 DLNA 投屏的媒体代理、GENA/轮询、失败检测和远端 Stop 从 {@link SiteView}
 * 的 Activity 生命周期解耦出来。投屏期间即使按 Home、切后台或息屏，本服务仍保持
 * 前台通知并继续代理拉流；Activity 只负责 UI 镜像与本地播放器控制。
 */
public class CastService extends Service {

    private static final String TAG = "CastService";
    static final String ACTION_START = "com.agentos.vmprobe.action.CAST_START";
    static final String ACTION_STOP = "com.agentos.vmprobe.action.CAST_STOP";
    /** 3.5.117：通知栏暂停/继续、下一集 */
    static final String ACTION_TOGGLE_PAUSE = "com.agentos.vmprobe.action.CAST_TOGGLE_PAUSE";
    static final String ACTION_NEXT = "com.agentos.vmprobe.action.CAST_NEXT";
    /** 3.5.163：投屏中断后按已保留的中断会话上下文切换到新接收端续播。 */
    static final String ACTION_SWITCH_RESUME = "com.agentos.vmprobe.action.CAST_SWITCH_RESUME";
    /** 3.5.168：通知栏「定时停止」入口拉起的弹窗 extra（由 MainActivity 处理）。 */
    public static final String EXTRA_SHOW_SLEEP_DIALOG = "show_cast_sleep_dialog";
    /** 3.5.171：通知栏快捷动作（直接由 Service 处理，不打开 App）：墙钟定时 +15 分钟 / 取消定时。 */
    static final String ACTION_SLEEP_EXTEND = "com.agentos.vmprobe.action.CAST_SLEEP_EXTEND";
    static final String ACTION_SLEEP_CANCEL = "com.agentos.vmprobe.action.CAST_SLEEP_CANCEL";

    private static final String CHANNEL_ID = "agentos-cast";
    private static final int NOTIFY_ID = 1002;
    private static final String CAST_PREF = "cast_prefs";

    private static final String EXTRA_URL = "url";
    private static final String EXTRA_KIND = "kind";
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_PAGE_URL = "page_url";
    private static final String EXTRA_SUB_URL = "sub_url";
    private static final String EXTRA_SUB_NAME = "sub_name";
    private static final String EXTRA_SUB_MIME = "sub_mime";
    private static final String EXTRA_SUB_LANG = "sub_lang";
    private static final String EXTRA_UA = "ua";
    private static final String EXTRA_POS = "pos";
    private static final String EXTRA_DUR = "dur";
    private static final String EXTRA_DEV_NAME = "dev_name";
    private static final String EXTRA_DEV_IP = "dev_ip";
    private static final String EXTRA_DEV_LOCATION = "dev_location";
    private static final String EXTRA_DEV_UDN = "dev_udn";
    private static final String EXTRA_DEV_AV_CTRL = "dev_av_ctrl";
    private static final String EXTRA_DEV_AV_TYPE = "dev_av_type";
    private static final String EXTRA_DEV_AV_EVENT = "dev_av_event";
    private static final String EXTRA_DEV_RC_CTRL = "dev_rc_ctrl";
    private static final String EXTRA_DEV_RC_TYPE = "dev_rc_type";
    private static final String EXTRA_DEV_RC_EVENT = "dev_rc_event";
    /** 3.5.118：LanPortal 共享文件直连 URL 模式（TV 直拉 token 端点，不套 CastMediaProxy） */
    private static final String EXTRA_DIRECT = "direct";
    private static final String EXTRA_MIME = "mime";
    /** 3.5.129：投屏历史来源/共享相对路径/会话 ID（由 LanCastBridge 或 SiteView 传入） */
    private static final String EXTRA_HIST_SOURCE = "hist_source";
    private static final String EXTRA_HIST_PATH = "hist_path";
    private static final String EXTRA_HIST_ID = "hist_id";
    /** 3.5.147：音频投屏历史元数据（媒体类型/播放模式/队列/队列下标）。 */
    private static final String EXTRA_HIST_KIND = "hist_kind";
    private static final String EXTRA_HIST_MODE = "hist_mode";
    private static final String EXTRA_HIST_QUEUE = "hist_queue";
    private static final String EXTRA_HIST_INDEX = "hist_index";
    /** 3.5.163：直接投屏续播选项（由 LanCastBridge 透传，普通新投屏不带这些 extra）。 */
    private static final String EXTRA_SWITCH_RESUME = "switch_resume";
    private static final String EXTRA_SWITCH_PAUSED = "switch_paused";
    private static final String EXTRA_SWITCH_VOLUME = "switch_volume";
    private static final String EXTRA_SWITCH_VOLUME_KNOWN = "switch_volume_known";
    private static final String EXTRA_SWITCH_MUTED = "switch_muted";
    /** 3.5.165：历史记录换设备续播（独立于 3.5.164 中断上下文，不清空/不覆盖中断快照）。 */
    private static final String EXTRA_SWITCH_HISTORY = "switch_history";
    private static final String EXTRA_SWITCH_PAGE_HAS_NEXT = "switch_page_has_next";

    private static final Object LISTENER_LOCK = new Object();
    private static final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private static volatile CastService instance;
    private static volatile EndInfo pendingEnd;
    private static volatile String lastDiag = "";
    /** 3.5.116：Activity 暂时不在监听时，待它恢复后补发一次自动连播请求 */
    private static volatile int pendingAutoNextGen = 0;
    /** 3.5.117：通知栏「下一集」在 Activity 暂时不在监听时挂起，恢复后补发 */
    private static volatile boolean pendingManualNext = false;

    static final String PREF_NAME = "cast_prefs";
    static final String PREF_AUTO_NEXT = "autoNext";

    /** 3.5.140：断线自动恢复 —— 重连窗口（毫秒）、首次退避、退避上限。 */
    static final long RECONNECT_WINDOW_MS = 25_000L;
    static final long RECONNECT_BASE_MS = 1_000L;
    static final long RECONNECT_MAX_MS = 8_000L;

    /** 3.5.152：主 App 进程被杀后活跃投屏会话恢复 —— 恢复窗口/退避与私有快照文件名。 */
    static final long RESTORE_WINDOW_MS = CastActiveSessionStore.RESTORE_WINDOW_MS;
    static final long RESTORE_BASE_MS = CastActiveSessionStore.RESTORE_BASE_MS;
    static final long RESTORE_MAX_MS = CastActiveSessionStore.RESTORE_MAX_MS;
    static final String ACTIVE_STORE_NAME = "cast_active_session.json";
    /** 3.5.163：中断会话上下文（复用 CastActiveSessionStore 序列化格式，独立文件，不触发 START_STICKY 自动恢复）。 */
    static final String INTERRUPTED_STORE_NAME = CastInterruptedSwitchStore.FILE_NAME;
    /** 3.5.163 旧 properties 快照文件名（3.5.164 读取时自动迁移并清理）。 */
    static final String LEGACY_INTERRUPTED_STORE_NAME = "cast_interrupted_session.properties";

    /** 3.5.152：最近一次恢复结果（进程内保留，供诊断/投屏面板显示；不包含任何敏感头）。 */
    private static volatile String lastRestoreResult = "none"; // none / ok / failed
    private static volatile String lastRestoreMessage = "";
    private static volatile String lastRestoreSource = "";
    private static volatile long lastRestoreElapsedMs = 0L;
    private static volatile long lastRestoreAt = 0L;

    /** 3.5.116：播完自动连播下一集，默认开启。 */
    static boolean isAutoNextEnabled(Context c) {
        if (c == null) return true;
        try {
            return c.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .getBoolean(PREF_AUTO_NEXT, true);
        } catch (Throwable ignored) {
            return true;
        }
    }

    static void setAutoNextEnabled(Context c, boolean on) {
        if (c == null) return;
        try {
            c.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit().putBoolean(PREF_AUTO_NEXT, on).apply();
        } catch (Throwable ignored) {
        }
        // 3.5.154：用户关闭自动连播立即取消后台解析链（正在播放的当前集保留，按 completed 收尾）。
        if (!on) {
            CastService s = instance;
            if (s != null) {
                try { s.onAutoNextDisabledByUser(); } catch (Throwable ignored) {}
            }
        }
    }

    static int consumePendingAutoNext() {
        int g = pendingAutoNextGen;
        pendingAutoNextGen = 0;
        return g;
    }

    /** 3.5.117：消费通知栏「下一集」挂起请求。 */
    static boolean consumePendingManualNext() {
        boolean p = pendingManualNext;
        pendingManualNext = false;
        return p;
    }

    public interface Listener {
        void onCastState(Snapshot snapshot);
        void onCastEnded(EndInfo end);
        void onCastNotice(String message);
        /** 3.5.116：接收端自然播完，请求页面播放器换到下一集；成功后调用 autoNextReady，失败调用 autoNextFailed。 */
        void onAutoNextRequested(int gen);
        /** 3.5.117：通知栏「下一集」，由 Activity 复用现有手动下一集链路调用 __agentosGoNext()。 */
        void onNextRequested();
        /**
         * 3.5.159：只有持有可执行页面 JS 的页面监听器（SiteView）才声明支持页面自动连播。
         * 主界面迷你条等被动监听器注册后不应阻止 CastService 走「无 WebView 页面」的纯 HTTP 后台续投。
         */
        default boolean handlesAutoNext() { return false; }
        /** 3.5.140：断线重连成功后回调（用于 LanCastBridge 重新下发预载等）。 */
        default void onCastReconnected() {}
        /**
         * 3.5.151：接收端会话丢失重下时，在 SetAVTransportURI 之后同步重新下发 SetNextAVTransportURI 预载。
         * 返回 true 表示已下发（成功或已优雅降级）；无预载/不支持返回 false。默认无附着方返回 false。
         */
        default boolean onCastSessionReloaded(DlnaSender.Device device) {
            return false;
        }
        /**
         * 3.5.153：恢复期 LanCastBridge 未附着时暂存的 Next 预载请求，在 bridge/UI 附着后重放。
         * 返回 true 表示已处理（下发成功或已优雅降级/无下一项）；未附着或瞬时失败返回 false 保留待重放。
         */
        default boolean onRestorePrefetchReplay(CastRestorePrefetchQueue.Request req) {
            return false;
        }
    }

    public static final class Snapshot {
        public boolean active;
        public String deviceName = "";
        public String deviceIp = "";
        public int proxyPort;
        public String state = "";
        public String eventsHint = "";
        public String title = "";
        public String sourceUrl = "";
        public String pageUrl = "";
        public String sessionId = "";
        public String lastError = "";
        public long posMs;
        public long durMs;
        public long updatedAt;
        public boolean muted;
        /** 3.5.116：当前会话由自动连播下一集触发 / 正在等待下一集 */
        public boolean autoNextActive;
        /** 3.5.117：页面播放器报告有下一集且可切换（用于通知栏「下一集」按钮显隐与面板状态） */
        public boolean hasNext;
        /** 3.5.118：LanPortal 共享文件直连模式（不走媒体代理、无自动连播/下一集） */
        public boolean direct;
        public String mime = "";
        /** 3.5.119：LanPortal 面板状态（音量 -1 表示未知） */
        public int volume = -1;
        public boolean volumeKnown;
        /** 3.5.148：远程音量错误/降级中文提示（旧接收端、离线等），不影响播放主链路。 */
        public String volumeError = "";
        /** 3.5.149：远程进度 pending / 错误中文提示（不中断播放）；seekError 为空表示正常。 */
        public boolean seekPending;
        public long seekPendingTargetMs = -1;
        public String seekError = "";
        public boolean canSeek;
        public boolean canPause;
        public boolean canVolume;
        /** 3.5.140：当前处于断线重连中（代理/会话/通知/进度/预载保持，未结束会话）。 */
        public boolean reconnecting;
        public int retryCount;
        public long reconnectWindowMs;
        public long reconnectRemainMs;
        /** 3.5.141：会话携带的下一集线索页面 URL（后台续投用）。 */
        public String nextPageUrl = "";
        /** 3.5.141：后台正在抓取/续投下一集。 */
        public boolean backgroundNext;
        /** 3.5.142：断点续播起始进度（已落地时）；0 表示从头播放。 */
        public long resumedFromMs;
        /** 3.5.142：起始进度是否已成功 Seek 到接收端。 */
        public boolean startMsApplied;
        /** 3.5.142：传入起始进度被忽略/修正。 */
        public boolean startMsIgnored;
        /** 3.5.142：起始进度修正/忽略的中文提示。 */
        public String startMsNote = "";
        /** 3.5.152：进程重建后正在恢复上次投屏（通知/迷你条显示中文恢复提示）。 */
        public boolean restoring;
        /** 3.5.152：最近一次恢复结果 none/ok/failed、来源摘要、中文说明与耗时。 */
        public String restoreResult = "none";
        public String restoreMessage = "";
        public String restoreSource = "";
        public long restoreElapsedMs;
        /** 3.5.153：恢复期 Next 预载待 bridge 附着后重放（面板/迷你条显示「正在恢复预载」）。 */
        public boolean restoringPrefetch;
        public String restorePrefetchMessage = "";
        /** 3.5.154：maccms 后台连续自动连播（多集链）状态与中文提示。 */
        public boolean chainActive;
        public boolean chainSession;
        public boolean chainStopped;
        public int chainCount;
        public String chainMessage = "";
        public String chainNextTitle = "";
        public String chainNextEpisode = "";
        public String chainNextPageUrl = "";
        /** 3.5.168：投屏睡眠定时（仅当前活动会话，墙钟倒计时；空 deadline 表示未设置）。 */
        public boolean sleepTimerActive;
        public long sleepDeadlineMs;
        public int sleepMinutes;
        public long sleepRemainMs;
        public String sleepStatusText = "";
        public String sleepSessionKey = "";
        /** 3.5.169：睡眠定时模式 duration/end_of_item；本集播完模式无截止时间，仅等待自然结束。 */
        public String sleepMode = "";
        public boolean sleepEndOfItem;
    }

    /** 3.5.119：LanPortal 同步控制结果。 */
    static final class ControlOutcome {
        boolean ok;
        String error = "";
        String message = "";
    }

    /** 3.5.168：睡眠定时设置/取消结果。 */
    static final class SleepOutcome {
        boolean ok;
        String error = "";
        String message = "";
        boolean hadTimer;
        /** 3.5.169：设置/取消结果携带的模式（duration / end_of_item）。 */
        String mode = CastSleepTimerPolicy.MODE_DURATION;
        boolean endOfItem;
    }

    public static final class EndInfo {
        public final String kind;
        public final String reason;
        public final long posMs;
        public final String deviceName;
        public final String deviceIp;
        public final long at;
        /** 3.5.163：中断时保留的续播线索（时长/暂停态/音量/静音），供切换接收端续播使用。 */
        public long durMs;
        public boolean paused;
        public int volume = -1;
        public boolean volumeKnown;
        public boolean muted;
        /** 3.5.165：历史换设备续播会话结束，不得清理/覆盖 3.5.164 中断上下文。 */
        public boolean preserveInterrupted;

        EndInfo(String kind, String reason, long posMs, String deviceName, String deviceIp) {
            this.kind = kind == null ? "" : kind;
            this.reason = reason == null ? "" : reason;
            this.posMs = Math.max(0, posMs);
            this.deviceName = deviceName == null ? "" : deviceName;
            this.deviceIp = deviceIp == null ? "" : deviceIp;
            this.at = System.currentTimeMillis();
        }
    }

    // ---- service-owned session state (main thread) ----
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CastMediaProxy proxy = new CastMediaProxy();
    private final ExecutorService exec = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "cast-service");
        t.setDaemon(true);
        return t;
    });

    private volatile boolean active;
    private boolean stopping;
    private int gen;
    private DlnaSender.Device device;
    private CastMediaProxy.SessionInfo session;
    private DlnaSender.MediaInfo currentInfo;
    /** 3.5.118：LanPortal 共享文件直连模式 */
    private boolean directMode;
    private String directMime = "";
    private String sourceUrl = "";
    private String pageUrl = "";
    private String title = "";
    private String userAgent = "";
    private long posMs;
    private long durMs;
    private long startWall;
    private String state = "";
    private boolean seenActive;
    private boolean muted;
    private int volume = -1;
    private boolean volumeKnown;
    /** 3.5.148：远程音量同步/错误状态（仅来自接收端 RenderingControl，不读取本机媒体音量）。 */
    private boolean volumeUnsupported;
    private String volumeError = "";
    private long lastVolumeSyncAt;
    private long volumeOpAt;
    /** 3.5.149：远程 Seek pending 状态（旧轮询防覆盖、落点确认、失败回滚）。 */
    private boolean seekPending;
    private long seekPendingTarget = -1;
    private long seekPendingSince;
    private int seekReqCounter;
    private long seekOldPos;
    private String seekError = "";
    /** 3.5.119：Seek 成功后短暂锁定进度，避免接收端异步生效期间轮询回跳旧位置 */
    private long posGuardUntil = 0;
    private long posGuardMs = 0;
    private int pollFailures;
    private Runnable pollRunnable;
    private DlnaSender.EventSubscription events;
    private String eventsHint = "";
    private boolean fallbackNoticeShown;
    private long eventsLastAt;
    private String lastError = "";
    /** 3.5.140/3.5.162：断线重连中/刚恢复时的通知 override 时间戳（恢复后短暂显示「已重新连接」）。 */
    private long reconnectedAtMs;
    private long lastNotifAt;
    private String lastNotifTitle = "";
    private String lastNotifText = "";
    private String lastNotifState = "";
    private boolean lastNotifCanNext;
    /** 3.5.117：页面播放器是否有下一集（由 SiteView 查询 __agentosNextState 同步） */
    private boolean pageHasNext;
    // 3.5.116：自然播完自动连播下一集
    private boolean autoNextWaiting;
    private boolean autoNextActive;
    private int autoNextRequestGen;
    private Runnable autoNextTimeoutRunnable;

    // retained for diagnostics after session ends
    private String lastDeviceName = "";
    private String lastDeviceIp = "";
    private int lastProxyPort;
    private String lastState = "";
    private String lastEventsHint = "";
    private String lastTitle = "";
    private String lastSessionId = "";
    private String lastEndReason = "";
    // 3.5.129：当前会话的投屏历史元数据（只在内存中，结束时统一异步落盘一次）
    private String histSource = "";
    private String histPath = "";
    private String histId = "";
    private String histTitle = "";
    private String histPageUrl = "";
    private String histDeviceName = "";
    private String histDeviceIp = "";
    private String histUdn = "";
    private long histStartAt;
    private boolean historyRecorded;
    /** 3.5.147：历史媒体类型/播放模式/队列/当前项下标（音频周期进度与队列推进共用）。 */
    private String histKind = "";
    private String histPlayMode = "seq";
    private ArrayList<String> histQueue = new ArrayList<>();
    private int histPlaylistIndex = -1;
    private long lastProgressSaveAt;
    private long lastProgressSavePos;

    // 3.5.142：断点续播起始进度（快照/面板回显用；失败降级从头，不阻断投屏）。
    private long startPosMs;
    private long resumedFromMs;
    private boolean startMsApplied;
    private boolean startMsIgnored;
    private String startMsNote = "";

    // 3.5.140：断线自动恢复状态机（main 线程口径）。
    private volatile boolean reconnecting;
    private int retryCount;
    private long reconnectStartedAt;
    private Runnable reconnectRunnable;
    /** 3.5.163：切换接收端续播状态（main 线程口径；每次新投屏/切换前重置）。 */
    private boolean switchResumeMode;
    private boolean switchResumePaused;
    private int switchResumeVolume = -1;
    private boolean switchResumeVolumeKnown;
    private boolean switchResumeMuted;
    /** 3.5.165：本次会话由历史记录「换设备续播」发起，不触碰 3.5.164 中断上下文。 */
    private boolean historySwitchMode;
    /** 断线前的播放状态，恢复后据此回到 PLAYING/PAUSED_PLAYBACK。 */
    private String rememberedState = "PLAYING";
    /** 3.5.151：最近一次会话恢复诊断信息（重下/仅同步）与重下失败标记。 */
    private String lastRecoveryInfo = "";
    private boolean sessionReloadFailed;
    /** 3.5.168：睡眠定时运行态（墙钟截止时间戳 + 会话标识 + 1s 刷新回调）。 */
    private String sleepSessionKey = "";
    private long sleepDeadlineMs = 0L;
    private int sleepMinutes = 0;
    /** 3.5.169：空=未设置；duration=墙钟定时；end_of_item=本集播完停止。 */
    private String sleepMode = "";
    private Runnable sleepTickRunnable = null;
    /** 3.5.171：通知栏快捷动作的短暂正文反馈（通知栏展开时 Toast 位于 SystemUI 下层，正文反馈确保中文可见）。 */
    private String sleepActionFeedback = "";
    private long sleepActionFeedbackAtMs = 0L;
    private Runnable sleepActionFeedbackClear = null;

    // 3.5.152：进程被杀后的活跃会话恢复状态机（main 线程口径）与节流持久化。
    private volatile boolean restoring;
    private String restoreTrigger = "";
    private long restoreStartedAt;
    private int restoreAttempt;
    private boolean restoreInFlight;
    private boolean restoreProxyUrlChanged;
    private Runnable restoreRunnable;
    private boolean restoreAttemptedThisProcess;
    /** 3.5.153：恢复期 Next 预载待重放队列（bridge 未附着时保留，附着后按代次/会话键校验重放）。 */
    private static final CastRestorePrefetchQueue restorePrefetchQueue = new CastRestorePrefetchQueue();
    private static final long RESTORE_PREFETCH_MAX_AGE_MS = 120_000L;
    private static volatile boolean restorePrefetchPending;
    private static volatile String restorePrefetchMessage = "";
    private boolean lastReloadNextSent;
    private long restorePortalWaitStartedAt;
    private boolean restorePortalStartRequested;
    private boolean restoreDirectFallback;
    private String restoreExtraNotice = "";
    private final CastActiveSessionStore.Throttle activeStoreThrottle = new CastActiveSessionStore.Throttle();
    private final ExecutorService activeStoreExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "cast-active-store");
        t.setDaemon(true);
        return t;
    });

    // 3.5.141：后台自动续投下一集（页面已销毁、无法调用页面 JS 时由 CastService 纯 HTTP 抓取解析）。
    // 3.5.154：扩展为连续多集链（EP2/EP3/EP4…），带防循环/上限/超时/失败终止和完整下一集线索。
    private static final long BACKGROUND_FETCH_TIMEOUT_MS = 10_000L;
    static final String BACKGROUND_NEXT_PARSER_REASON = "离开播放页，下一集需页面解析，未能自动连播";
    private String nextClueUrl = "";
    private String nextClueReferer = "";
    private String nextClueUa = "";
    private String nextClueCookie = "";
    private volatile boolean backgroundNextActive;
    private int backgroundNextGen;
    private Runnable backgroundNextRunnable;
    private final CastNextChainPolicy.State chain = new CastNextChainPolicy.State();

    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;
    /** 3.5.117：投屏期间监听电池变化，低电时立即停止投屏（即使 Activity 不在前台/未收到广播） */
    private BroadcastReceiver batteryLowReceiver;

    // ------------------------------------------------------------------
    // Static API used by SiteView
    // ------------------------------------------------------------------

    static boolean startCast(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                             String ua, String page, String pageTitle) {
        return startCast(ctx, info, dev, ua, page, pageTitle,
                CastHistoryStore.sourceFromPage(page), "", CastHistoryStore.newId("mm"));
    }

    /** 3.5.129：带投屏历史元数据的站点投屏启动。 */
    static boolean startCast(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                             String ua, String page, String pageTitle,
                             String histSource, String histPath, String histId) {
        return startCastInternal(ctx, info, dev, ua, page, pageTitle, false, "",
                histSource, histPath, histId);
    }

    /** 3.5.118：LanPortal 共享文件直连 URL 模式启动（不套 CastMediaProxy，TV 直拉 token 端点）。 */
    static boolean startCastDirect(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                   String mime, String page, String pageTitle) {
        return startCastDirect(ctx, info, dev, mime, page, pageTitle,
                "lanportal", "", CastHistoryStore.newId("lp"));
    }

    /** 3.5.129：带投屏历史元数据的共享文件直连启动。 */
    static boolean startCastDirect(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                   String mime, String page, String pageTitle,
                                   String histSource, String histPath, String histId) {
        return startCastDirect(ctx, info, dev, mime, page, pageTitle, histSource, histPath, histId,
                "", "seq", null, -1);
    }

    /** 3.5.147：音频投屏带媒体类型/队列/播放模式的历史元数据启动。 */
    static boolean startCastDirect(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                   String mime, String page, String pageTitle,
                                   String histSource, String histPath, String histId,
                                   String histKind, String histMode, List<String> histQueue, int histIndex) {
        return startCastInternal(ctx, info, dev, "", page, pageTitle, true, mime,
                histSource, histPath, histId, histKind, histMode, histQueue, histIndex);
    }

    private static boolean startCastInternal(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                             String ua, String page, String pageTitle,
                                             boolean direct, String mime,
                                             String histSource, String histPath, String histId) {
        return startCastInternal(ctx, info, dev, ua, page, pageTitle, direct, mime,
                histSource, histPath, histId, "", "seq", null, -1);
    }

    private static boolean startCastInternal(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                             String ua, String page, String pageTitle,
                                             boolean direct, String mime,
                                             String histSource, String histPath, String histId,
                                             String histKind, String histMode, List<String> histQueue,
                                             int histIndex) {
        if (ctx == null || info == null || dev == null || info.url == null || info.url.isEmpty()) {
            return false;
        }
        // 3.5.117：低电保护期间禁止新建投屏（充电/电量恢复后允许用户手动重新投屏）
        if (PowerGuard.castBlockedByPower(ctx)) {
            Log.i(TAG, "startCast blocked: low battery protection");
            return false;
        }
        Intent i = new Intent(ctx, CastService.class).setAction(ACTION_START);
        i.putExtra(EXTRA_URL, info.url);
        i.putExtra(EXTRA_DIRECT, direct);
        i.putExtra(EXTRA_MIME, mime == null ? "" : mime);
        i.putExtra(EXTRA_HIST_SOURCE, histSource == null ? "" : histSource);
        i.putExtra(EXTRA_HIST_PATH, histPath == null ? "" : histPath);
        i.putExtra(EXTRA_HIST_ID, histId == null ? "" : histId);
        String hk = histKind == null ? "" : histKind.trim();
        if (hk.isEmpty()) {
            hk = AudioResumePolicy.isAudio(info.kind, direct ? mime : "") ? "audio"
                    : ("image".equals(info.kind) ? "image" : "video");
        }
        i.putExtra(EXTRA_HIST_KIND, hk);
        i.putExtra(EXTRA_HIST_MODE, CastHistoryStore.normalizePlayMode(histMode));
        i.putExtra(EXTRA_HIST_INDEX, histIndex);
        if (histQueue != null) {
            ArrayList<String> q = new ArrayList<>();
            for (String one : histQueue) {
                String s = one == null ? "" : one.trim();
                if (!s.isEmpty() && q.size() < 100) q.add(s);
            }
            i.putStringArrayListExtra(EXTRA_HIST_QUEUE, q);
        }
        i.putExtra(EXTRA_KIND, info.kind == null ? "" : info.kind);
        i.putExtra(EXTRA_SUB_URL, info.subtitleUrl == null ? "" : info.subtitleUrl);
        i.putExtra(EXTRA_SUB_NAME, info.subtitleName == null ? "" : info.subtitleName);
        i.putExtra(EXTRA_SUB_MIME, info.subtitleMime == null ? "" : info.subtitleMime);
        i.putExtra(EXTRA_SUB_LANG, info.subtitleLang == null || info.subtitleLang.isEmpty() ? "zh-CN" : info.subtitleLang);
        String t = info.title;
        if (t == null || t.trim().isEmpty()) t = pageTitle == null ? "" : pageTitle;
        i.putExtra(EXTRA_TITLE, t);
        String pg = page != null && !page.isEmpty() ? page : (info.pageUrl == null ? "" : info.pageUrl);
        i.putExtra(EXTRA_PAGE_URL, pg);
        i.putExtra(EXTRA_UA, ua == null ? "" : ua);
        i.putExtra(EXTRA_POS, info.currentMs);
        i.putExtra(EXTRA_DUR, info.durationMs);
        i.putExtra(EXTRA_DEV_NAME, dev.friendlyName == null ? "" : dev.friendlyName);
        i.putExtra(EXTRA_DEV_IP, dev.ip == null ? "" : dev.ip);
        i.putExtra(EXTRA_DEV_LOCATION, dev.location == null ? "" : dev.location);
        i.putExtra(EXTRA_DEV_UDN, dev.udn == null ? "" : dev.udn);
        i.putExtra(EXTRA_DEV_AV_CTRL, dev.avControlUrl == null ? "" : dev.avControlUrl);
        i.putExtra(EXTRA_DEV_AV_TYPE, dev.avServiceType == null ? "" : dev.avServiceType);
        i.putExtra(EXTRA_DEV_AV_EVENT, dev.avEventUrl == null ? "" : dev.avEventUrl);
        i.putExtra(EXTRA_DEV_RC_CTRL, dev.rcControlUrl == null ? "" : dev.rcControlUrl);
        i.putExtra(EXTRA_DEV_RC_TYPE, dev.rcServiceType == null ? "" : dev.rcServiceType);
        i.putExtra(EXTRA_DEV_RC_EVENT, dev.rcEventUrl == null ? "" : dev.rcEventUrl);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "startCast failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * 3.5.163：直接投屏（LanPortal 共享文件）从旧会话切换到新接收端续播。
     * 复用既有 ACTION_START 投递链路，额外携带暂停态/音量/静音与「不立即清理中断上下文」标记；
     * 实际 SetAVTransportURI→预载→Seek→音量静音→Play/Pause 序列在 beginSession 中走 switchResume 分支。
     */
    static boolean startCastDirectWithResume(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                             String mime, String page, String pageTitle,
                                             String histSource, String histPath, String histId,
                                             String histKind, String histMode, List<String> histQueue, int histIndex,
                                             CastDeviceSwitchPolicy.Plan plan) {
        if (ctx == null || info == null || dev == null || plan == null) return false;
        if (info.url == null || info.url.isEmpty()) return false;
        if (PowerGuard.castBlockedByPower(ctx)) {
            Log.i(TAG, "startCastDirectWithResume blocked: low battery protection");
            return false;
        }
        boolean paused = plan.paused;
        int volume = plan.volumeKnown ? CastDeviceSwitchPolicy.clampVolume(plan.volume) : -1;
        boolean muted = plan.muted;
        Intent i = new Intent(ctx, CastService.class).setAction(ACTION_START);
        i.putExtra(EXTRA_URL, info.url == null ? "" : info.url);
        i.putExtra(EXTRA_DIRECT, true);
        i.putExtra(EXTRA_MIME, mime == null ? "" : mime);
        i.putExtra(EXTRA_HIST_SOURCE, histSource == null ? "" : histSource);
        i.putExtra(EXTRA_HIST_PATH, histPath == null ? "" : histPath);
        i.putExtra(EXTRA_HIST_ID, histId == null ? "" : histId);
        String hk = histKind == null ? "" : histKind.trim();
        if (hk.isEmpty()) hk = AudioResumePolicy.isAudio(info.kind, mime) ? "audio" : ("image".equals(info.kind) ? "image" : "video");
        i.putExtra(EXTRA_HIST_KIND, hk);
        i.putExtra(EXTRA_HIST_MODE, CastHistoryStore.normalizePlayMode(histMode));
        i.putExtra(EXTRA_HIST_INDEX, histIndex);
        if (histQueue != null) {
            ArrayList<String> q = new ArrayList<>();
            for (String one : histQueue) {
                String s = one == null ? "" : one.trim();
                if (!s.isEmpty() && q.size() < 100) q.add(s);
            }
            i.putStringArrayListExtra(EXTRA_HIST_QUEUE, q);
        }
        i.putExtra(EXTRA_KIND, info.kind == null ? "" : info.kind);
        i.putExtra(EXTRA_SUB_URL, info.subtitleUrl == null ? "" : info.subtitleUrl);
        i.putExtra(EXTRA_SUB_NAME, info.subtitleName == null ? "" : info.subtitleName);
        i.putExtra(EXTRA_SUB_MIME, info.subtitleMime == null ? "" : info.subtitleMime);
        i.putExtra(EXTRA_SUB_LANG, info.subtitleLang == null || info.subtitleLang.isEmpty() ? "zh-CN" : info.subtitleLang);
        String t = info.title;
        if (t == null || t.trim().isEmpty()) t = pageTitle == null ? "" : pageTitle;
        i.putExtra(EXTRA_TITLE, t);
        String pg = page != null && !page.isEmpty() ? page : (info.pageUrl == null ? "" : info.pageUrl);
        i.putExtra(EXTRA_PAGE_URL, pg);
        i.putExtra(EXTRA_UA, "");
        i.putExtra(EXTRA_POS, info.currentMs);
        i.putExtra(EXTRA_DUR, info.durationMs);
        putDeviceExtras(i, dev);
        i.putExtra(EXTRA_SWITCH_RESUME, true);
        i.putExtra(EXTRA_SWITCH_PAUSED, paused);
        i.putExtra(EXTRA_SWITCH_VOLUME, volume);
        i.putExtra(EXTRA_SWITCH_VOLUME_KNOWN, plan.volumeKnown);
        i.putExtra(EXTRA_SWITCH_MUTED, muted);
        i.putExtra(EXTRA_SWITCH_HISTORY, plan.fromHistory);
        i.putExtra(EXTRA_SWITCH_PAGE_HAS_NEXT, plan.pageHasNext);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "startCastDirectWithResume failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** 3.5.165：影视站（代理）历史记录换设备续播——按历史媒体源重建代理会话并走 SetAV→Seek→音量→Play。 */
    static boolean startCastProxyWithResume(Context ctx, DlnaSender.MediaInfo info, DlnaSender.Device dev,
                                            String ua, String page, String pageTitle,
                                            String histSource, String histPath, String histId,
                                            String histKind, String histMode, List<String> histQueue, int histIndex,
                                            CastDeviceSwitchPolicy.Plan plan) {
        if (ctx == null || info == null || dev == null || plan == null) return false;
        if (info.url == null || info.url.isEmpty()) return false;
        if (PowerGuard.castBlockedByPower(ctx)) {
            Log.i(TAG, "startCastProxyWithResume blocked: low battery protection");
            return false;
        }
        Intent i = new Intent(ctx, CastService.class).setAction(ACTION_START);
        i.putExtra(EXTRA_URL, info.url);
        i.putExtra(EXTRA_DIRECT, false);
        i.putExtra(EXTRA_MIME, "");
        i.putExtra(EXTRA_HIST_SOURCE, histSource == null ? "" : histSource);
        i.putExtra(EXTRA_HIST_PATH, histPath == null ? "" : histPath);
        i.putExtra(EXTRA_HIST_ID, histId == null ? "" : histId);
        String hk = histKind == null ? "" : histKind.trim();
        if (hk.isEmpty()) hk = AudioResumePolicy.isAudio(info.kind, "") ? "audio" : "video";
        i.putExtra(EXTRA_HIST_KIND, hk);
        i.putExtra(EXTRA_HIST_MODE, CastHistoryStore.normalizePlayMode(histMode));
        i.putExtra(EXTRA_HIST_INDEX, histIndex);
        if (histQueue != null) {
            ArrayList<String> q = new ArrayList<>();
            for (String one : histQueue) {
                String s = one == null ? "" : one.trim();
                if (!s.isEmpty() && q.size() < 100) q.add(s);
            }
            i.putStringArrayListExtra(EXTRA_HIST_QUEUE, q);
        }
        i.putExtra(EXTRA_KIND, info.kind == null ? "" : info.kind);
        i.putExtra(EXTRA_SUB_URL, info.subtitleUrl == null ? "" : info.subtitleUrl);
        i.putExtra(EXTRA_SUB_NAME, info.subtitleName == null ? "" : info.subtitleName);
        i.putExtra(EXTRA_SUB_MIME, info.subtitleMime == null ? "" : info.subtitleMime);
        i.putExtra(EXTRA_SUB_LANG, info.subtitleLang == null || info.subtitleLang.isEmpty() ? "zh-CN" : info.subtitleLang);
        String t = info.title;
        if (t == null || t.trim().isEmpty()) t = pageTitle == null ? "" : pageTitle;
        i.putExtra(EXTRA_TITLE, t);
        String pg = page != null && !page.isEmpty() ? page : (info.pageUrl == null ? "" : info.pageUrl);
        i.putExtra(EXTRA_PAGE_URL, pg);
        i.putExtra(EXTRA_UA, ua == null ? "" : ua);
        i.putExtra(EXTRA_POS, info.currentMs);
        i.putExtra(EXTRA_DUR, info.durationMs);
        putDeviceExtras(i, dev);
        i.putExtra(EXTRA_SWITCH_RESUME, true);
        i.putExtra(EXTRA_SWITCH_PAUSED, false);
        i.putExtra(EXTRA_SWITCH_VOLUME, plan.volumeKnown ? CastDeviceSwitchPolicy.clampVolume(plan.volume) : -1);
        i.putExtra(EXTRA_SWITCH_VOLUME_KNOWN, plan.volumeKnown);
        i.putExtra(EXTRA_SWITCH_MUTED, plan.muted);
        i.putExtra(EXTRA_SWITCH_HISTORY, true);
        i.putExtra(EXTRA_SWITCH_PAGE_HAS_NEXT, plan.pageHasNext);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "startCastProxyWithResume failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** 3.5.163：代理投屏中断后，从私有中断上下文启动服务并在指定新接收端续播。 */
    static boolean startSwitchResume(Context ctx, DlnaSender.Device target) {
        if (ctx == null || target == null) return false;
        try {
            if (PowerGuard.castBlockedByPower(ctx)) return false;
            CastActiveSessionStore.Snapshot snap = loadInterruptedSnapshot(ctx);
            if (snap == null) return false;
            Intent i = new Intent(ctx, CastService.class).setAction(ACTION_SWITCH_RESUME);
            putDeviceExtras(i, target);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "startSwitchResume failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private static void putDeviceExtras(Intent i, DlnaSender.Device dev) {
        if (i == null || dev == null) return;
        i.putExtra(EXTRA_DEV_NAME, dev.friendlyName == null ? "" : dev.friendlyName);
        i.putExtra(EXTRA_DEV_IP, dev.ip == null ? "" : dev.ip);
        i.putExtra(EXTRA_DEV_LOCATION, dev.location == null ? "" : dev.location);
        i.putExtra(EXTRA_DEV_UDN, dev.udn == null ? "" : dev.udn);
        i.putExtra(EXTRA_DEV_AV_CTRL, dev.avControlUrl == null ? "" : dev.avControlUrl);
        i.putExtra(EXTRA_DEV_AV_TYPE, dev.avServiceType == null ? "" : dev.avServiceType);
        i.putExtra(EXTRA_DEV_AV_EVENT, dev.avEventUrl == null ? "" : dev.avEventUrl);
        i.putExtra(EXTRA_DEV_RC_CTRL, dev.rcControlUrl == null ? "" : dev.rcControlUrl);
        i.putExtra(EXTRA_DEV_RC_TYPE, dev.rcServiceType == null ? "" : dev.rcServiceType);
        i.putExtra(EXTRA_DEV_RC_EVENT, dev.rcEventUrl == null ? "" : dev.rcEventUrl);
    }

    /** 3.5.164：读取仍新鲜的中断上下文 JSON；旧 3.5.163 properties 自动迁移并清理；损坏/过期/IO 异常安全返回 null。 */
    static CastActiveSessionStore.Snapshot loadInterruptedSnapshot(Context ctx) {
        if (ctx == null) return null;
        try {
            File json = new File(ctx.getFilesDir(), INTERRUPTED_STORE_NAME);
            File legacy = new File(ctx.getFilesDir(), LEGACY_INTERRUPTED_STORE_NAME);
            CastInterruptedSwitchStore.LoadResult r = CastInterruptedSwitchStore.loadFreshWithLegacy(
                    json, legacy, System.currentTimeMillis());
            if (r != null && r.snapshot != null) {
                if (CastInterruptedSwitchStore.STATUS_MIGRATED.equals(r.status)) {
                    Log.i(TAG, "interrupted session context migrated legacy->json");
                }
                return r.snapshot;
            }
            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean hasInterruptedContext(Context ctx) {
        return loadInterruptedSnapshot(ctx) != null;
    }

    /** 3.5.164：统一清理持久化中断会话（JSON + 旧 properties）及内存中断态。 */
    static void clearInterruptedSnapshot(Context ctx, String reason) {
        if (ctx == null) return;
        try {
            File json = new File(ctx.getFilesDir(), INTERRUPTED_STORE_NAME);
            File legacy = new File(ctx.getFilesDir(), LEGACY_INTERRUPTED_STORE_NAME);
            boolean any = CastInterruptedSwitchStore.clear(json);
            any = CastInterruptedSwitchStore.clear(legacy) || any;
            Log.i(TAG, "interrupted session context cleared reason=" + safe(reason) + " hadFile=" + any);
        } catch (Throwable ignored) {
        }
        try { LanCastBridge.onInterruptedAbandoned(ctx); } catch (Throwable ignored) {}
    }

    /** 3.5.164：用户手动放弃续播——清理持久化 JSON/旧文件与内存态，返回之前是否存在中断会话。 */
    static boolean abandonInterruptedContext(Context ctx) {
        if (ctx == null) return false;
        boolean had = false;
        try { had = loadInterruptedSnapshot(ctx) != null; } catch (Throwable ignored) {}
        try { if (LanCastBridge.hasInterruptedLanCast()) had = true; } catch (Throwable ignored) {}
        clearInterruptedSnapshot(ctx, "abandon");
        try {
            CastService s = instance;
            if (s != null) s.notifyNotice("已放弃续播，中断会话已清除");
        } catch (Throwable ignored) {}
        return had;
    }

    static void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    static void removeListener(Listener l) {
        if (l != null) listeners.remove(l);
    }

    static CastService peek() {
        return instance;
    }

    static boolean isCasting() {
        CastService s = instance;
        return s != null && s.active;
    }

    /**
     * 3.5.168：App 被强行停止或进程重建后重新打开时，如服务不在但仍有待执行的睡眠定时，
     * 主动拉起服务走空 intent 恢复链路（按持久化快照与截止时间恢复/清理）。
     */
    static void resumePendingSleepTimerOnLaunch(Context ctx) {
        if (ctx == null) return;
        try {
            if (instance != null) return;
            if (!CastSleepStore.has(ctx)) return;
            Intent i = new Intent(ctx, CastService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
            Log.i(TAG, "sleep timer pending on launch, requesting restore");
        } catch (Throwable ignored) {
        }
    }

    /** 3.5.117：低电保护触发时立即停止投屏会话；返回是否确实停止了投屏。 */
    static boolean stopForLowBattery(Context ctx, String reason) {
        CastService s = instance;
        if (s == null) return false;
        return s.stopForLowBattery(reason);
    }

    /** 3.5.118：LanPortal 桥接停止当前内网共享文件投屏（只停止直连模式会话，不误停播放页投屏）。 */
    boolean stopForBridge(String reason) {
        if (!active || !directMode) return false;
        Log.i(TAG, "lanportal cast stop requested: " + safe(reason));
        endSession("manual", safe(reason));
        return true;
    }

    /** 3.5.117：页面下一集可用性变化时刷新面板快照与通知（SiteView 调用）。 */
    void setPageNextAvailable(boolean hasNext) {
        if (pageHasNext == hasNext) return;
        pageHasNext = hasNext;
        Log.i(TAG, "page next available=" + hasNext);
        notifyState();
        updateNotification(true);
    }

    /**
     * 3.5.141：SiteView 把解析出的下一集线索（页面 URL / Referer / UA）随会话交给 CastService 持久保存，
     * 供页面已销毁、无法调用页面 JS 时后台纯 HTTP 续投使用。
     */
    void attachNextClue(String pageUrl, String referer, String ua) {
        if (pageUrl == null || pageUrl.trim().isEmpty()) return;
        nextClueUrl = pageUrl.trim();
        nextClueReferer = referer == null ? "" : referer;
        nextClueUa = ua == null ? "" : ua;
        nextClueCookie = "";
        Log.i(TAG, "next episode clue attached: " + nextClueUrl);
        notifyState();
    }

    private boolean hasNextClue() {
        return nextClueUrl != null && !nextClueUrl.isEmpty();
    }

    static Snapshot currentSnapshot() {
        CastService s = instance;
        if (s == null) return null;
        return s.snapshotInternal();
    }

    static String restoreResult() { return lastRestoreResult == null ? "none" : lastRestoreResult; }
    static String restoreMessage() { return lastRestoreMessage == null ? "" : lastRestoreMessage; }
    static String restoreSource() { return lastRestoreSource == null ? "" : lastRestoreSource; }
    static long restoreElapsedMs() { return lastRestoreElapsedMs; }
    static long restoreAt() { return lastRestoreAt; }

    static EndInfo consumePendingEnd() {
        synchronized (LISTENER_LOCK) {
            EndInfo e = pendingEnd;
            pendingEnd = null;
            return e;
        }
    }

    static String diagnosticText() {
        CastService s = instance;
        if (s != null) {
            String d = s.buildDiagInternal();
            if (d != null && !d.isEmpty()) return d;
        }
        String d = lastDiag;
        return d == null || d.isEmpty() ? "当前没有投屏会话。" : d;
    }

    private static void clearPendingEnd() {
        synchronized (LISTENER_LOCK) {
            pendingEnd = null;
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            DlnaSender.configureSenderName(this);
        } catch (Throwable ignored) {
        }
        ensureChannel();
        try {
            batteryLowReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (!active) return;
                    try {
                        if (PowerGuard.castBlockedByPower(CastService.this)) {
                            Log.i(TAG, "low-battery broadcast detected during casting");
                            main.post(() -> stopForLowBattery("低电量已停止投屏，已回到本地播放"));
                        }
                    } catch (Throwable ignored) {
                    }
                }
            };
            registerReceiver(batteryLowReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        } catch (Throwable e) {
            Log.w(TAG, "battery receiver register failed: " + e.getClass().getSimpleName());
        }
        proxy.setListener((sid, reason) -> main.post(() -> {
            if (active && session != null && sid != null && sid.equals(session.sessionId)) {
                fail("拉流失败（" + (reason == null ? "代理异常" : reason) + "）");
            }
        }));
        Log.i(TAG, "service create");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) {
            // 3.5.152：START_STICKY 进程重建 / 空 intent —— 尝试恢复上次活跃投屏；显式 Stop/自然结束后快照已清空，不会恢复。
            // 3.5.168：若是通过 startForegroundService 主动请求恢复，先进入前台避免 5 秒 FGS 超时。
            promoteForeground(buildNotification());
            if (!active && !restoring) {
                if (tryRestoreActiveSession("sticky_null")) return START_STICKY;
                clearStaleSleepStoreIfInactive();
                stopForegroundAndSelf();
                return START_NOT_STICKY;
            }
            return START_STICKY;
        }
        String action = intent.getAction();
        if (ACTION_STOP.equals(action)) {
            Log.i(TAG, "notification stop requested");
            if (active) endSession("notification", "投屏已在通知栏停止，回到本地播放");
            else stopForegroundAndSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_TOGGLE_PAUSE.equals(action)) {
            Log.i(TAG, "notification pause/resume requested state=" + upper(state));
            if (active) togglePause();
            else stopForegroundAndSelf();
            return active ? START_STICKY : START_NOT_STICKY;
        }
        if (ACTION_NEXT.equals(action)) {
            Log.i(TAG, "notification next requested");
            handleNotificationNext();
            return active ? START_STICKY : START_NOT_STICKY;
        }
        if (ACTION_SLEEP_EXTEND.equals(action)) {
            Log.i(TAG, "notification sleep extend +15 requested");
            if (!active) {
                clearStaleSleepStoreIfInactive();
                stopForegroundAndSelf();
                return START_NOT_STICKY;
            }
            SleepOutcome out = extendSleepTimerBy15();
            String msg = out.ok ? out.message : out.error;
            Log.i(TAG, "notification sleep extend ok=" + out.ok + " msg=" + safe(msg));
            notifyNotice(msg);
            showActionToast(msg);
            try { updateNotification(true); } catch (Throwable ignored) {}
            return START_STICKY;
        }
        if (ACTION_SLEEP_CANCEL.equals(action)) {
            Log.i(TAG, "notification sleep cancel requested");
            if (!active) {
                clearStaleSleepStoreIfInactive();
                stopForegroundAndSelf();
                return START_NOT_STICKY;
            }
            SleepOutcome out = cancelSleepTimer();
            String msg = out.ok ? out.message : out.error;
            Log.i(TAG, "notification sleep cancel ok=" + out.ok + " had=" + out.hadTimer + " msg=" + safe(msg));
            notifyNotice(msg);
            showActionToast(msg);
            return START_STICKY;
        }
        if (ACTION_START.equals(action)) {
            handleStart(intent, startId);
            return active || restoring ? START_STICKY : START_NOT_STICKY;
        }
        if (ACTION_SWITCH_RESUME.equals(action)) {
            handleSwitchResume(intent);
            return active ? START_STICKY : START_NOT_STICKY;
        }
        return active || restoring ? START_STICKY : START_NOT_STICKY;
    }

    /** 3.5.117：通知栏「下一集」——复用现有 SiteView 手动下一集链路（__agentosGoNext）。 */
    private void handleNotificationNext() {
        if (!active) {
            stopForegroundAndSelf();
            return;
        }
        if (directMode) {
            Log.i(TAG, "notification next ignored: direct lanportal mode");
            notifyNotice("共享文件投屏不支持下一集");
            return;
        }
        if (!canNextAction()) {
            Log.i(TAG, "notification next ignored: unavailable pageHasNext=" + pageHasNext
                    + " state=" + upper(state) + " autoNextWaiting=" + autoNextWaiting);
            notifyNotice("当前没有下一集或正在切换");
            updateNotification(true);
            return;
        }
        boolean delivered = false;
        for (Listener l : new ArrayList<>(listeners)) {
            try {
                l.onNextRequested();
                delivered = true;
            } catch (Throwable ignored) {
            }
        }
        if (!delivered) {
            pendingManualNext = true;
            Log.i(TAG, "manual next queued (no listener)");
        }
    }

    private boolean canNextAction() {
        String up = upper(state);
        return active && device != null && !directMode && pageHasNext && !autoNextWaiting
                && !up.isEmpty() && !"TRANSITIONING".equals(up);
    }

    private void handleStart(Intent intent, int startId) {
        // Promote to foreground before any validation/diagnostics so Android O+
        // never sees a startForegroundService() that skipped startForeground().
        promoteForeground(buildNotification());
        // 3.5.163：普通新投屏清理旧中断上下文；直接投屏续播保留到新会话真正起播成功后再清理。
        switchResumeMode = intent.getBooleanExtra(EXTRA_SWITCH_RESUME, false);
        switchResumePaused = intent.getBooleanExtra(EXTRA_SWITCH_PAUSED, false);
        switchResumeVolumeKnown = intent.getBooleanExtra(EXTRA_SWITCH_VOLUME_KNOWN, false);
        switchResumeVolume = intent.getIntExtra(EXTRA_SWITCH_VOLUME, -1);
        switchResumeMuted = intent.getBooleanExtra(EXTRA_SWITCH_MUTED, false);
        historySwitchMode = switchResumeMode && intent.getBooleanExtra(EXTRA_SWITCH_HISTORY, false);
        boolean switchPageHasNext = switchResumeMode && intent.getBooleanExtra(EXTRA_SWITCH_PAGE_HAS_NEXT, false);
        if (!switchResumeMode) {
            clearInterruptedSnapshot(this, "new_cast");
        }
        // 3.5.152：新投屏立即作废旧活跃快照并取消未完成的恢复，避免旧会话被恢复或覆盖新会话。
        // 3.5.153：同时作废旧代次的待重放 Next 预载，防止恢复期旧任务覆盖新投屏。
        restorePrefetchQueue.cancelAll();
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        restoreDirectFallback = false;
        restorePortalWaitStartedAt = 0;
        restorePortalStartRequested = false;
        restoreExtraNotice = "";
        if (restoring) {
            restoring = false;
            restoreInFlight = false;
            cancelRestoreRunnable();
        }
        enqueueClearActiveSnapshot("new_cast");
        // 3.5.168：新投屏清理旧睡眠定时并生成新会话标识，旧定时不会误停新投屏。
        clearSleepTimer("new_cast");
        sleepSessionKey = CastSleepTimerPolicy.newSessionKey();
        // 3.5.154：新投屏立即取消旧的后台自动连播解析链并作废旧代次。
        resetChainForNewSession();
        activeStoreThrottle.reset();
        DlnaSender.Device dev = deviceFromIntent(intent);
        String url = safe(intent.getStringExtra(EXTRA_URL));
        String kind = safe(intent.getStringExtra(EXTRA_KIND));
        String t = safe(intent.getStringExtra(EXTRA_TITLE));
        String pg = safe(intent.getStringExtra(EXTRA_PAGE_URL));
        String subUrl = safe(intent.getStringExtra(EXTRA_SUB_URL));
        String subName = safe(intent.getStringExtra(EXTRA_SUB_NAME));
        String subMime = safe(intent.getStringExtra(EXTRA_SUB_MIME));
        String subLang = safe(intent.getStringExtra(EXTRA_SUB_LANG));
        String ua = safe(intent.getStringExtra(EXTRA_UA));
        boolean wantDirect = intent.getBooleanExtra(EXTRA_DIRECT, false);
        String wantMime = safe(intent.getStringExtra(EXTRA_MIME));
        String hSource = safe(intent.getStringExtra(EXTRA_HIST_SOURCE));
        String hPath = safe(intent.getStringExtra(EXTRA_HIST_PATH));
        String hId = safe(intent.getStringExtra(EXTRA_HIST_ID));
        if (hSource.isEmpty()) hSource = wantDirect ? "lanportal" : CastHistoryStore.sourceFromPage(pg);
        if (hId.isEmpty()) hId = CastHistoryStore.newId("lanportal".equals(hSource) ? "lp" : "mm");
        histSource = hSource;
        histPath = hPath;
        histId = hId;
        histKind = safe(intent.getStringExtra(EXTRA_HIST_KIND));
        if (histKind.isEmpty()) {
            histKind = AudioResumePolicy.isAudio(kind, wantDirect ? wantMime : "") ? "audio"
                    : ("image".equals(kind) ? "image" : "video");
        }
        histPlayMode = CastHistoryStore.normalizePlayMode(intent.getStringExtra(EXTRA_HIST_MODE));
        histPlaylistIndex = intent.getIntExtra(EXTRA_HIST_INDEX, -1);
        ArrayList<String> hq = intent.getStringArrayListExtra(EXTRA_HIST_QUEUE);
        histQueue = new ArrayList<>();
        if (hq != null) {
            for (String one : hq) {
                String q = safe(one).trim();
                if (!q.isEmpty() && histQueue.size() < 100) histQueue.add(q);
            }
        }
        lastProgressSaveAt = 0;
        lastProgressSavePos = 0;
        histTitle = t;
        histPageUrl = pg;
        histDeviceName = dev == null ? "" : dev.displayName();
        histDeviceIp = dev == null ? "" : safe(dev.ip);
        histUdn = dev == null ? "" : safe(dev.udn);
        histStartAt = System.currentTimeMillis();
        historyRecorded = false;
        clearNextClue();
        if (PowerGuard.castBlockedByPower(this)) {
            Log.i(TAG, "start blocked: low battery protection");
            if (historySwitchMode) {
                // 3.5.165：低电禁止新建；历史换设备续播失败不得覆盖/污染原历史记录。
                failStart("低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试");
                return;
            }
            historyRecorded = true; // 低电禁止新建：直接记录 low_battery，避免 failStart 重复写入
            CastHistoryStore.Entry lowEntry = CastHistoryStore.makeEntry(histId, histSource, histTitle,
                    histPath, pg, histDeviceName, histDeviceIp, histUdn, histStartAt,
                    System.currentTimeMillis(), "low_battery",
                    "低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试", 0, 0);
            lowEntry.kind = histKind;
            CastHistoryStore.recordAsync(this, lowEntry);
            failStart("低电保护中，已禁止新建投屏，请先充电或等电量恢复后再试");
            return;
        }
        if (wantDirect && (wantMime.isEmpty() || !wantDirect)) {
            // keep empty mime rejected below; direct mode requires a known content type
        }
        if (wantDirect && wantMime.isEmpty()) {
            failStart("投屏参数不完整");
            return;
        }
        directMode = wantDirect;
        directMime = wantDirect ? wantMime : "";
        long startPos = Math.max(0, intent.getLongExtra(EXTRA_POS, 0));
        long startDur = Math.max(0, intent.getLongExtra(EXTRA_DUR, 0));
        if (url.isEmpty() || dev == null) {
            failStart("投屏参数不完整");
            return;
        }
        if (active) {
            // A fresh start while an old session is still alive: record the old
            // session once as stopped, then tear it down without a UI end notice.
            recordHistoryOnce("stopped", "被新的投屏会话替换");
            final DlnaSender.Device oldDev = device;
            cancelPolling();
            stopEvents();
            gen++;
            if (session != null) {
                try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
            }
            try { proxy.stop(); } catch (Throwable ignored) {}
            active = false;
            if (oldDev != null) {
                try { exec.execute(() -> { try { DlnaSender.stop(oldDev); } catch (Throwable ignored) {} }); }
                catch (Throwable ignored) {}
            }
            historyRecorded = false;
        }
        // Set enough state to render the correct notification before any network I/O.
        device = dev;
        currentInfo = new DlnaSender.MediaInfo();
        currentInfo.url = url;
        currentInfo.kind = kind;
        currentInfo.title = t;
        currentInfo.pageUrl = pg;
        currentInfo.subtitleUrl = subUrl;
        currentInfo.subtitleName = subName;
        currentInfo.subtitleMime = subMime;
        currentInfo.subtitleLang = subLang.isEmpty() ? "zh-CN" : subLang;
        currentInfo.subtitleEncoding = "auto";
        currentInfo.currentMs = startPos;
        currentInfo.durationMs = startDur;
        startPosMs = startPos;
        resumedFromMs = 0;
        startMsApplied = false;
        startMsIgnored = false;
        startMsNote = "";
        sourceUrl = url;
        pageUrl = pg;
        title = t;
        userAgent = ua;
        posMs = startPos;
        durMs = startDur;
        state = "TRANSITIONING";
        resetVolumeState();
        resetSeekState();
        posGuardUntil = 0;
        posGuardMs = 0;
        eventsHint = "";
        lastError = "";
        stopping = false;
        autoNextWaiting = false;
        autoNextActive = false;
        cancelAutoNextTimeout();
        pendingAutoNextGen = 0;
        pendingManualNext = false;
        pageHasNext = switchPageHasNext;
        lastNotifState = "";
        lastNotifCanNext = false;
        active = true;
        promoteForeground(buildNotification());
        acquireLocks();
        beginSession(dev, currentInfo, ua, pg);
    }

    /** 3.5.117：Android 14+ FGS 类型合规（manifest 声明 mediaPlayback）。 */
    private void promoteForeground(Notification n) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFY_ID, n);
            }
        } catch (Throwable e) {
            Log.w(TAG, "startForeground failed: " + e.getClass().getSimpleName());
            try {
                startForeground(NOTIFY_ID, n);
            } catch (Throwable ignored) {
            }
        }
    }

    private void beginSession(DlnaSender.Device dev, DlnaSender.MediaInfo info,
                              String ua, String pg) {
        if (directMode) {
            clearPendingEnd();
            final int g = ++gen;
            session = null;
            startWall = System.currentTimeMillis();
            seenActive = false;
            pollFailures = 0;
            fallbackNoticeShown = false;
            eventsLastAt = 0;
            lastError = "";
            lastEndReason = "";
            lastRecoveryInfo = "";
            state = "TRANSITIONING";
            Log.i(TAG, "session start direct gen=" + g + " device=" + dev.displayName()
                    + " mime=" + directMime + " source=lanportal");
            notifyState();
            updateNotification(true);
            maybeSaveActiveSnapshot(true);
            final DlnaSender.Device d = dev;
            final String castTitle = title;
            final long castStart = info.currentMs;
            final String castMime = directMime;
            final boolean resuming = switchResumeMode;
            final boolean paused = switchResumePaused;
            final int sVol = switchResumeVolume;
            final boolean sVolKnown = switchResumeVolumeKnown;
            final boolean sMuted = switchResumeMuted;
            final DlnaSender.MediaInfo castInfo = info;
            try {
                if (resuming) {
                    exec.execute(() -> {
                        SwitchOutcome out = performSwitchCastSequence(d, castInfo, castStart, paused,
                                sVol, sVolKnown, sMuted);
                        main.post(() -> onSwitchResumeOutcome(g, d, out));
                    });
                } else {
                    exec.execute(() -> DlnaSender.cast(d, info, castStart,
                            out -> main.post(() -> onCastStarted(g, d, out, "直连"))));
                }
            } catch (Throwable e) {
                if (resuming) abortSwitchResume(g, d, "投递任务启动失败：" + safe(e.getMessage()));
                else fail("投递任务启动失败：" + safe(e.getMessage()));
            }
            return;
        }
        String lanIp = DlnaSender.pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) {
            failStart("未找到手机局域网地址，请先连接 Wi-Fi。");
            return;
        }
        try {
            proxy.start();
        } catch (Throwable e) {
            failStart("手机媒体代理端口（8170-8177）均不可用。");
            return;
        }
        CastMediaProxy.SessionInfo sess;
        try {
            sess = proxy.createSession(info, lanIp, ua, pg);
        } catch (Throwable e) {
            try { proxy.stop(); } catch (Throwable ignored) {}
            failStart("准备投屏会话失败：" + safe(e.getMessage()));
            return;
        }
        clearPendingEnd();
        final int g = ++gen;
        session = sess;
        startWall = System.currentTimeMillis();
        seenActive = false;
        pollFailures = 0;
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        lastError = "";
        lastEndReason = "";
        state = "TRANSITIONING";
        Log.i(TAG, "session start gen=" + g + " device=" + dev.displayName() + " proxyPort=" + proxy.port());
        notifyState();
        updateNotification(true);
        maybeSaveActiveSnapshot(true);

        final DlnaSender.Device d = dev;
        final CastMediaProxy.SessionInfo ss = sess;
        final String castTitle = title;
        final long castStart = info.currentMs;
        final DlnaSender.MediaInfo proxyInfo = proxyCastInfo(ss, castTitle);
        final boolean resuming = switchResumeMode;
        final boolean paused = switchResumePaused;
        final int sVol = switchResumeVolume;
        final boolean sVolKnown = switchResumeVolumeKnown;
        final boolean sMuted = switchResumeMuted;
        try {
            if (resuming) {
                exec.execute(() -> {
                    SwitchOutcome out = performSwitchCastSequence(d, proxyInfo, castStart, paused,
                            sVol, sVolKnown, sMuted);
                    main.post(() -> onSwitchResumeOutcome(g, d, out));
                });
            } else {
                exec.execute(() -> DlnaSender.cast(d, proxyInfo, castStart,
                        out -> main.post(() -> onCastStarted(g, d, out, "代理"))));
            }
        } catch (Throwable e) {
            if (resuming) abortSwitchResume(g, d, "投递任务启动失败：" + safe(e.getMessage()));
            else fail("投递任务启动失败：" + safe(e.getMessage()));
        }
    }

    /** 3.5.135：代理路径投递时同时携带字幕代理 URL / 名称 / MIME / 语言。 */
    private static DlnaSender.MediaInfo proxyCastInfo(CastMediaProxy.SessionInfo sess, String title) {
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = sess.url;
        info.kind = sess.mime;
        info.title = title == null ? "" : title;
        info.subtitleUrl = sess.subtitleUrl == null ? "" : sess.subtitleUrl;
        info.subtitleName = sess.subtitleName == null ? "" : sess.subtitleName;
        info.subtitleMime = sess.subtitleMime == null ? "" : sess.subtitleMime;
        info.subtitleLang = sess.subtitleLang == null || sess.subtitleLang.isEmpty()
                ? "zh-CN" : sess.subtitleLang;
        info.subtitleEncoding = "auto";
        return info;
    }

    private void onCastStarted(int g, DlnaSender.Device d, DlnaSender.CastOutcome out, String label) {
        if (g != gen || !active) return;
        if (!out.ok) {
            fail("接收端投递失败：" + (out.error == null ? "接收端未响应" : out.error));
            return;
        }
        state = "PLAYING";
        startWall = System.currentTimeMillis();
        seenActive = true;
        lastError = "";
        // 3.5.142：记录起始进度 Seek 是否落地（≤1.5s 视为无需 Seek，记为已应用）。
        startMsApplied = out.seekOk || startPosMs <= 1_500L;
        resumedFromMs = startMsApplied ? startPosMs : 0;
        saveLastDevice(d);
        updateNotification(true);
        notifyState();
        if (!out.seekOk) {
            notifyNotice(directMode ? "已投屏，但起始进度未能同步，已从头播放" : "已投屏，但起始进度未能同步，已从头播放");
        }
        attachEvents(g);
        startPolling(g);
        refreshVolumeAsync(g, d);
    }

    private DlnaSender.Device deviceFromIntent(Intent intent) {
        DlnaSender.Device d = new DlnaSender.Device();
        d.friendlyName = safe(intent.getStringExtra(EXTRA_DEV_NAME));
        d.ip = safe(intent.getStringExtra(EXTRA_DEV_IP));
        d.location = safe(intent.getStringExtra(EXTRA_DEV_LOCATION));
        d.udn = safe(intent.getStringExtra(EXTRA_DEV_UDN));
        d.avControlUrl = safe(intent.getStringExtra(EXTRA_DEV_AV_CTRL));
        d.avServiceType = safe(intent.getStringExtra(EXTRA_DEV_AV_TYPE));
        d.avEventUrl = safe(intent.getStringExtra(EXTRA_DEV_AV_EVENT));
        d.rcControlUrl = safe(intent.getStringExtra(EXTRA_DEV_RC_CTRL));
        d.rcServiceType = safe(intent.getStringExtra(EXTRA_DEV_RC_TYPE));
        d.rcEventUrl = safe(intent.getStringExtra(EXTRA_DEV_RC_EVENT));
        return (d.ip.isEmpty() && d.friendlyName.isEmpty() && d.avControlUrl.isEmpty()) ? null : d;
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "service destroy active=" + active);
        cancelPolling();
        stopEvents();
        cancelAutoNextTimeout();
        cancelBackgroundNext();
        cancelRestoreRunnable();
        // 3.5.168：进程终止只取消内存回调，保留持久化截止时间供重启恢复/过期清理。
        resetSleepRuntime();
        try { activeStoreExec.shutdownNow(); } catch (Throwable ignored) {}
        autoNextWaiting = false;
        autoNextActive = false;
        pendingAutoNextGen = 0;
        pendingManualNext = false;
        pageHasNext = false;
        try { proxy.stop(); } catch (Throwable ignored) {}
        try {
            if (batteryLowReceiver != null) unregisterReceiver(batteryLowReceiver);
        } catch (Throwable ignored) {
        }
        batteryLowReceiver = null;
        stopForegroundAndCancel();
        releaseLocks();
        exec.shutdownNow();
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ------------------------------------------------------------------
    // Session state / failure
    // ------------------------------------------------------------------

    private void failStart(String reason) {
        String r = safe(reason);
        clearSleepTimer("start_failed");
        boolean lowPower = false;
        try { lowPower = PowerGuard.castBlockedByPower(this); } catch (Throwable ignored) {}
        final boolean fromHistory = historySwitchMode;
        if (!fromHistory) {
            recordHistoryOnce(lowPower ? "low_battery" : "failed", r);
        }
        try {
            if (!lowPower && device != null && CastFailureHintPolicy.isDeviceFailureReason(r)) {
                CastFailureStore.recordFailure(this, device, r);
            }
        } catch (Throwable ignored) {
        }
        lastError = r;
        lastEndReason = "投屏失败：" + r;
        lastDeviceName = device != null ? device.displayName() : lastDeviceName;
        lastDeviceIp = device != null ? device.ip : lastDeviceIp;
        lastProxyPort = proxy.port();
        lastState = "";
        lastEventsHint = "";
        lastTitle = title;
        lastSessionId = "";
        updateDiag();
        EndInfo end = new EndInfo("start_failed", r, posMs, lastDeviceName, lastDeviceIp);
        end.preserveInterrupted = fromHistory;
        deliverEnd(end);
        active = false;
        directMode = false;
        directMime = "";
        pageHasNext = false;
        pendingManualNext = false;
        historySwitchMode = false;
        stopForegroundAndSelf();
        finishTeardownIfInactive();
    }

    /**
     * 3.5.140：进入断线重连。保留当前代理/会话/通知/进度缓存/预载/字幕状态，不结束会话、不写失败历史、
     * 不切回本地；按指数退避在窗口内尝试恢复。
     */
    private void enterReconnect(String reason, int g) {
        if (!active || reconnecting) return;
        reconnecting = true;
        retryCount = 0;
        reconnectedAtMs = 0;
        reconnectStartedAt = System.currentTimeMillis();
        rememberedState = state == null || state.isEmpty() ? "PLAYING" : state;
        lastError = safe(reason);
        state = "RECONNECTING";
        Log.i(TAG, "enter reconnect gen=" + g + " reason=" + lastError + " pos=" + posMs);
        notifyState();
        updateNotification(true);
        scheduleReconnect(RECONNECT_BASE_MS, g);
    }

    private void scheduleReconnect(long delayMs, int g) {
        clearReconnectRunnable();
        final int gg = g;
        reconnectRunnable = new Runnable() {
            @Override public void run() {
                if (!active || reconnectRunnable == null || gg != gen) return;
                attemptReconnect(gg);
            }
        };
        main.postDelayed(reconnectRunnable, delayMs);
    }

    /** 3.5.151：当前代理投递 URL（用于会话丢失比对；直连模式为当前 URL）。 */
    private String expectedCastUri() {
        if (!directMode && session != null && session.url != null) return session.url;
        if (currentInfo != null && currentInfo.url != null) return currentInfo.url;
        return "";
    }

    /** 3.5.151：构造重下所需的当前项 MediaInfo（代理 URL+字幕元数据；直连模式为当前源）。 */
    private DlnaSender.MediaInfo reloadMediaInfo() {
        if (!directMode && session != null) {
            return proxyCastInfo(session, title);
        }
        if (currentInfo == null) return null;
        DlnaSender.MediaInfo c = new DlnaSender.MediaInfo();
        c.url = currentInfo.url;
        c.kind = currentInfo.kind;
        c.title = title == null || title.isEmpty() ? currentInfo.title : title;
        c.subtitleUrl = currentInfo.subtitleUrl;
        c.subtitleName = currentInfo.subtitleName;
        c.subtitleMime = currentInfo.subtitleMime;
        c.subtitleLang = currentInfo.subtitleLang;
        c.subtitleEncoding = currentInfo.subtitleEncoding;
        return c;
    }

    /** 3.5.140：异步探活接收端；3.5.151 探测三接口判定会话丢失并按需重下，不可达/重下失败按退避重试，超窗中断。 */
    private void attemptReconnect(final int g) {
        if (!active || !reconnecting || g != gen) return;
        final DlnaSender.Device d = device;
        if (d == null) {
            endSession("interrupted", "投屏连接中断，已停止");
            return;
        }
        final String expectedUri = expectedCastUri();
        final DlnaSender.MediaInfo reloadInfo = reloadMediaInfo();
        final long cachedPos = posMs;
        final long cachedDur = durMs;
        final boolean paused = CastSessionRecoveryPolicy.targetPaused(rememberedState);
        final int vol = volume;
        final boolean volKnown = volumeKnown && !volumeUnsupported;
        final boolean mute = muted;
        try {
            exec.execute(() -> {
                DlnaSender.TransportStatus probed;
                try {
                    probed = DlnaSender.probeSession(d);
                } catch (Throwable t) {
                    probed = null;
                }
                final DlnaSender.TransportStatus st = probed;
                if (st == null || !st.ok) {
                    main.post(() -> onReconnectAttemptFailed(g));
                    return;
                }
                final String decision = CastSessionRecoveryPolicy.classify(st.state, st.currentUri, expectedUri,
                        cachedPos, st.positionMs, st.positionOk, st.durationMs > 0 ? st.durationMs : cachedDur);
                Log.i(TAG, "reconnect probe decision=" + decision + " state=" + st.state
                        + " uriMatched=" + CastSessionRecoveryPolicy.uriMatchesSession(st.currentUri, expectedUri)
                        + " pos=" + st.positionMs + " cachedPos=" + cachedPos);
                if (!CastSessionRecoveryPolicy.shouldReload(decision)) {
                    main.post(() -> {
                        if (!active || g != gen || !reconnecting) return;
                        recoverFromReconnect(g, st, decision);
                    });
                    return;
                }
                // 接收端进程重启/会话丢失：保留代理会话/预载/字幕/进度，按固定顺序重新下发。
                final String reason = CastSessionRecoveryPolicy.chineseReason(decision);
                Log.i(TAG, "reconnect session lost decision=" + decision + " reason=" + reason);
                boolean ok = performSessionReload(d, reloadInfo, cachedPos, paused, vol, volKnown, mute, decision);
                main.post(() -> {
                    if (!active || g != gen || !reconnecting) return;
                    if (ok) {
                        recoverAfterSessionReload(g, d, decision, reason);
                    } else {
                        sessionReloadFailed = true;
                        lastRecoveryInfo = "重新下发失败：" + reason;
                        onReconnectAttemptFailed(g);
                    }
                });
            });
        } catch (Throwable e) {
            // 线程派发失败：直接按窗口口径在主线程稍后再试一次。
            scheduleReconnect(RECONNECT_BASE_MS, g);
        }
    }

    /** 重连单次尝试失败：计数、超窗中文 interrupted 收尾，否则指数退避再试。 */
    private void onReconnectAttemptFailed(final int g) {
        if (!active || g != gen || !reconnecting) return;
        retryCount++;
        long elapsed = System.currentTimeMillis() - reconnectStartedAt;
        if (elapsed >= RECONNECT_WINDOW_MS) {
            endSession("interrupted", sessionReloadFailed
                    ? "接收端会话丢失且重新下发失败，投屏已中断" : "投屏连接中断，已停止");
            return;
        }
        long delay = Math.min(RECONNECT_MAX_MS, RECONNECT_BASE_MS << Math.min(retryCount, 6));
        Log.i(TAG, "reconnect retry=" + retryCount + " elapsed=" + elapsed + " next=" + delay
                + " reloadFailed=" + sessionReloadFailed);
        notifyState();
        updateNotification(false);
        scheduleReconnect(delay, g);
    }

    /**
     * 3.5.151：接收端会话丢失重下序列（后台线程）：
     * SetAVTransportURI(当前代理 URL/元数据) → SetNextAVTransportURI(重新预载) → 缓存进度 Seek →
     * 恢复音量/静音 → 回补 PLAYING/PAUSED_PLAYBACK；任一步关键动作失败返回 false 交给外层退避重试。
     */
    private boolean performSessionReload(final DlnaSender.Device d, final DlnaSender.MediaInfo info,
                                         final long targetPos, final boolean paused,
                                         final int vol, final boolean volKnown, final boolean mute,
                                         final String decision) {
        if (d == null || info == null || info.url == null || info.url.isEmpty()) {
            Log.w(TAG, "session reload skipped: missing device or current media info");
            return false;
        }
        lastReloadNextSent = false;
        try {
            // 1) 当前项：重新下发代理 URL + 完整 DIDL（含字幕元数据）。
            DlnaSender.Result set = DlnaSender.setCurrentAVTransportURI(d, info);
            if (set == null || !set.ok) {
                Log.w(TAG, "session reload SetAVTransportURI failed: " + (set == null ? "null" : safe(set.error)));
                return false;
            }
            // 2) 预载：同步重新下发 SetNextAVTransportURI（旧接收端不支持则静默降级）。
            boolean nextSent = false;
            for (Listener l : new ArrayList<>(listeners)) {
                try {
                    if (l.onCastSessionReloaded(d)) nextSent = true;
                } catch (Throwable ignored) {
                }
            }
            // 3) 缓存进度 Seek（接收端 1.0.22 缓冲/TRANSITIONING 期间由 PendingSeek 落点）。
            if (targetPos > 0) {
                boolean seekOk = DlnaSender.seekWithRetry(d, targetPos);
                if (!seekOk) {
                    Log.w(TAG, "session reload Seek failed pos=" + targetPos);
                    return false;
                }
            }
            // 4) 恢复音量/静音（仅在已知且接收端支持时；失败不阻断主恢复链路）。
            if (volKnown) {
                try {
                    DlnaSender.Result sv = DlnaSender.setVolume(d, CastVolumePolicy.clamp(vol));
                    DlnaSender.Result sm = DlnaSender.setMute(d, mute);
                    Log.i(TAG, "session reload volume restor vol=" + CastVolumePolicy.clamp(vol)
                            + " mute=" + mute + " ok=" + (sv != null && sv.ok) + "/" + (sm != null && sm.ok));
                } catch (Throwable ignored) {
                }
            }
            // 5) 回补播放/暂停状态；暂停目标在部分接收端需先 Play 进入可暂停态。
            DlnaSender.Result pr = paused ? DlnaSender.pause(d) : DlnaSender.play(d);
            if (pr == null || !pr.ok) {
                if (paused) {
                    try {
                        DlnaSender.play(d);
                        Thread.sleep(250);
                        pr = DlnaSender.pause(d);
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (pr == null || !pr.ok) {
                Log.w(TAG, "session reload Play/Pause failed: " + (pr == null ? "null" : safe(pr.error)));
                return false;
            }
            lastReloadNextSent = nextSent;
            Log.i(TAG, "session reload ok decision=" + decision + " pos=" + targetPos + " paused=" + paused
                    + " volRestored=" + volKnown + " nextSent=" + nextSent);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "session reload exception: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** 重下成功后的收尾：状态回补、订阅 GENA、轮询与音量同步，不再重复下发当前项/不重复起播。 */
    private void recoverAfterSessionReload(final int g, final DlnaSender.Device d,
                                           final String decision, final String reason) {
        if (!active || g != gen) return;
        clearReconnectRunnable();
        reconnecting = false;
        retryCount = 0;
        sessionReloadFailed = false;
        lastError = "";
        state = CastSessionRecoveryPolicy.targetState(rememberedState);
        posMs = Math.max(0L, posMs);
        reconnectedAtMs = System.currentTimeMillis();
        lastRecoveryInfo = reason + "（已恢复至 " + fmtTime(posMs) + "，状态 " + stateLabel(state) + "）";
        Log.i(TAG, "reconnect recovered via reload gen=" + g + " decision=" + decision
                + " state=" + state + " pos=" + posMs);
        attachEvents(g);
        startPolling(g);
        if (d != null) refreshVolumeAsync(g, d);
        notifyNotice(reason + "，已恢复播放");
        notifyState();
        updateNotification(true);
        updateDiag();
    }

    /**
     * 3.5.140/3.5.151：重连成功（接收端会话仍在）。
     * 若同 URI 且位置接近，仅同步状态/位置、不重下当前项、不重复起播；按目标状态只补发必要的 Seek/Play/Pause。
     */
    private void recoverFromReconnect(final int g) {
        recoverFromReconnect(g, null, CastSessionRecoveryPolicy.INTACT);
    }

    private void recoverFromReconnect(final int g, final DlnaSender.TransportStatus st, final String decision) {
        if (!active || g != gen) return;
        final DlnaSender.Device d = device;
        final boolean useSt = st != null && st.ok;
        final boolean paused = CastSessionRecoveryPolicy.targetPaused(rememberedState);
        final String target = CastSessionRecoveryPolicy.targetState(rememberedState);
        final long cachedPos = posMs;
        if (useSt) {
            posMs = CastSessionRecoveryPolicy.syncPosition(cachedPos, st.positionMs, st.positionOk);
        }
        final boolean needSeek = useSt
                ? CastSessionRecoveryPolicy.needSeekForSync(cachedPos, st.positionMs, st.positionOk)
                : cachedPos > 0;
        final boolean needPlay = useSt
                ? CastSessionRecoveryPolicy.needSendPlay(st.state, rememberedState)
                : !paused;
        final boolean needPause = useSt && CastSessionRecoveryPolicy.needSendPause(st.state, rememberedState);
        Log.i(TAG, "reconnect recovered gen=" + g + " decision=" + decision
                + (useSt ? " receiverState=" + st.state + " receiverPos=" + st.positionMs : "")
                + " pos=" + posMs + " remembered=" + rememberedState
                + " needSeek=" + needSeek + " needPlay=" + needPlay + " needPause=" + needPause);
        clearReconnectRunnable();
        reconnecting = false;
        retryCount = 0;
        sessionReloadFailed = false;
        lastError = "";
        lastRecoveryInfo = useSt
                ? ("接收端会话仍在（" + safe(st.state) + "），仅同步位置 " + fmtTime(posMs))
                : "重连成功";
        // 先重订事件，再按需补齐进度/播放状态（同 URI 且位置接近时不重下、不重复起播）。
        attachEvents(g);
        startPolling(g);
        // 通知 LanCastBridge 等附着方重新下发预载（SetNextAVTransportURI），不重下当前项。
        for (Listener l : new ArrayList<>(listeners)) {
            try { l.onCastReconnected(); } catch (Throwable ignored) {}
        }
        // 3.5.148：断线重连恢复后重新读取接收端真实音量/静音。
        if (d != null) refreshVolumeAsync(g, d);

        final boolean noCommands = !needSeek && !needPlay && !needPause;
        if (d == null || noCommands) {
            state = useSt && "PAUSED_PLAYBACK".equals(upper(st.state)) && paused ? "PAUSED_PLAYBACK" : target;
            reconnectedAtMs = System.currentTimeMillis();
            notifyNotice("投屏已重新连接，已同步播放状态");
            notifyState();
            updateNotification(true);
            updateDiag();
            return;
        }
        try {
            exec.execute(() -> {
                if (needSeek && posMs > 0) {
                    try { DlnaSender.seekWithRetry(d, posMs); } catch (Throwable ignored) {}
                }
                if (needPause) {
                    try { DlnaSender.pause(d); } catch (Throwable ignored) {}
                } else if (needPlay) {
                    try { DlnaSender.play(d); } catch (Throwable ignored) {}
                }
                main.post(() -> {
                    if (!active || g != gen) return;
                    state = target;
                    reconnectedAtMs = System.currentTimeMillis();
                    notifyState();
                    updateNotification(true);
                    updateDiag();
                });
            });
        } catch (Throwable t) {
            state = target;
            reconnectedAtMs = System.currentTimeMillis();
            notifyState();
            updateNotification(true);
            updateDiag();
        }
    }

    private void clearReconnectRunnable() {
        if (reconnectRunnable != null) {
            main.removeCallbacks(reconnectRunnable);
            reconnectRunnable = null;
        }
    }

    private void clearReconnect() {
        clearReconnectRunnable();
        reconnecting = false;
        retryCount = 0;
        reconnectStartedAt = 0;
        reconnectedAtMs = 0;
    }

    private long reconnectRemainSeconds() {
        if (!reconnecting) return 0;
        long remain = RECONNECT_WINDOW_MS - (System.currentTimeMillis() - reconnectStartedAt);
        return Math.max(0, remain / 1000);
    }

    private void fail(String reason) {
        String r = safe(reason);
        lastError = r;
        Log.w(TAG, "cast session failed: " + r);
        endSession("interrupted", r);
    }

    /** Called by UI for an unrecoverable capture/switch error. */
    void failFromUi(String reason) {
        fail(reason);
    }

    private void endSession(String kind, String reason) {
        // 3.5.168：任何会话收尾（手动停止/通知停止/低电/中断/自然结束/睡眠定时到期等）都清理内存与持久化定时。
        clearSleepTimer("end_" + safe(kind));
        // 3.5.163：连接中断时在清理字段/关闭代理前保存中断会话上下文，供用户切换其他接收端续播。
        // 3.5.165：历史「换设备续播」会话与 3.5.164 中断上下文相互独立，不保存也不清理中断快照。
        final boolean fromHistoryEnd = historySwitchMode;
        if (!historySwitchMode) {
            String interruptedLifecycle = CastInterruptedSwitchStore.lifecycleAction(kind);
            if ("save".equals(interruptedLifecycle)) {
                saveInterruptedSnapshot(reason);
            } else if ("clear".equals(interruptedLifecycle)) {
                clearInterruptedSnapshot(this, "end_" + safe(kind));
            }
        }
        // 3.5.152：显式停止/自然结束/失败/低电/导航等任何会话收尾都清理活跃快照，避免重启后恢复已结束会话。
        // 3.5.153：显式 Stop 同时取消待重放 Next 预载并作废旧代次；不改动 LanPortal 持久化启用状态。
        restorePrefetchQueue.cancelAll();
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        enqueueClearActiveSnapshot("end_" + safe(kind));
        activeStoreThrottle.reset();
        if (restoring) {
            restoring = false;
            restoreInFlight = false;
            cancelRestoreRunnable();
        }
        // 3.5.140：结束会话前取消未决的重连重试，避免窗口过后误收尾。
        clearReconnect();
        // 3.5.141：结束会话前取消后台续投，显式停止/低电/新投屏优先立即生效。
        // 3.5.154：若链路尚未记录终止原因（显式 Stop/低电等），同时将后台连播链标记为已取消。
        boolean chainWasActive = backgroundNextActive || chain.chainActive;
        cancelBackgroundNext();
        if (chainWasActive && !chain.chainStopped) {
            CastNextChainPolicy.cancel(chain, kindReasonForChain(kind));
        }
        if (!active && session == null && device == null) {
            if (!"navigation".equals(kind)) {
                // Still make sure the foreground notification goes away.
            }
            stopForegroundAndSelf();
            return;
        }
        final int g = ++gen;
        cancelPolling();
        stopEvents();
        final DlnaSender.Device dev = device;
        final CastMediaProxy.SessionInfo sess = session;
        final long lastPos = Math.max(0, posMs);
        final long endDur = Math.max(0L, durMs);
        final boolean endPaused = isPausedIntent();
        final int endVol = volume;
        final boolean endVolKnown = volumeKnown && !volumeUnsupported && volume >= 0;
        final boolean endMuted = muted;
        final String devName = dev != null ? dev.displayName() : lastDeviceName;
        final String devIp = dev != null ? dev.ip : lastDeviceIp;
        final String r = safe(reason);
        // 3.5.129：结束/失败/低电/中断统一写入投屏历史（每个会话只写一次，后台落盘）
        recordHistoryOnce(CastHistoryStore.resultFromKind(kind), r);
        try {
            if (dev != null && ("interrupted".equals(kind) || "start_failed".equals(kind))) {
                String fr = (lastError != null && !lastError.trim().isEmpty()) ? lastError : r;
                if (CastFailureHintPolicy.isDeviceFailureReason(fr)) {
                    CastFailureStore.recordFailure(this, dev, fr);
                }
            }
        } catch (Throwable ignored) {
        }
        historySwitchMode = false;

        lastDeviceName = devName;
        lastDeviceIp = devIp;
        lastProxyPort = proxy.port();
        lastState = state;
        lastEventsHint = eventsHint;
        lastTitle = title;
        lastSessionId = sess != null ? sess.sessionId : "";
        lastEndReason = r;
        if (("interrupted".equals(kind) || "start_failed".equals(kind))
                && !r.isEmpty() && (lastError == null || lastError.isEmpty())) {
            lastError = r;
        }
        updateDiag();

        active = false;
        stopping = true;
        device = null;
        session = null;
        directMode = false;
        directMime = "";
        state = "";
        eventsHint = "";
        resetVolumeState();
        resetSeekState();
        autoNextWaiting = false;
        autoNextActive = false;
        autoNextRequestGen = 0;
        pendingAutoNextGen = 0;
        pendingManualNext = false;
        pageHasNext = false;
        clearNextClue();
        lastNotifState = "";
        lastNotifCanNext = false;
        cancelAutoNextTimeout();
        if (sess != null) {
            try { proxy.stopSession(sess.sessionId); } catch (Throwable ignored) {}
        }
        try { proxy.stop(); } catch (Throwable ignored) {}
        Log.i(TAG, "session end kind=" + kind + " gen=" + g + " pos=" + lastPos + " reason=" + r);

        /* 3.5.117：结束即移除通知并释放 WakeLock/WifiLock（低电保护要求立即释放，不等待远端 Stop 异步收尾） */
        stopForegroundAndCancel();
        releaseLocks();
        EndInfo end = new EndInfo(kind, r, lastPos, devName, devIp);
        end.durMs = endDur;
        end.paused = endPaused;
        end.volume = endVol;
        end.volumeKnown = endVolKnown;
        end.muted = endMuted;
        end.preserveInterrupted = fromHistoryEnd;
        deliverEnd(end);

        // Stop the remote renderer asynchronously, then stop ourselves. The proxy
        // is already closed synchronously so the port is released immediately.
        Runnable stopRemote = () -> {
            if (dev != null) {
                try { DlnaSender.stop(dev); } catch (Throwable ignored) {}
            }
            main.post(this::finishTeardownIfInactive);
        };
        try {
            exec.execute(stopRemote);
        } catch (Throwable e) {
            try {
                Thread t = new Thread(stopRemote, "cast-stop-remote");
                t.setDaemon(true);
                t.start();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 3.5.129：每个会话最多写一条历史；内存组装后交给后台单线程 commit，不阻塞主线程。 */
    private void recordHistoryOnce(String result, String reason) {
        recordHistoryOnceAt(result, reason, posMs, durMs);
    }

    private void recordHistoryOnceAt(String result, String reason, long atPosMs, long atDurMs) {
        if (historyRecorded) return;
        historyRecorded = true;
        try {
            long now = System.currentTimeMillis();
            CastHistoryStore.Entry e = buildHistoryEntry(result, reason, atPosMs, atDurMs, now);
            CastHistoryStore.recordAsync(this, e);
        } catch (Throwable e) {
            Log.w(TAG, "record cast history failed: " + e.getClass().getSimpleName());
        }
    }

    /** 3.5.147：统一组装历史条目（携带媒体类型/播放模式/音频队列/当前下标）。 */
    private CastHistoryStore.Entry buildHistoryEntry(String result, String reason, long atPosMs, long atDurMs, long now) {
        long st = histStartAt > 0 ? histStartAt : now;
        DlnaSender.Device d = device;
        String dn = d != null ? d.displayName() : histDeviceName;
        String dip = d != null && d.ip != null && !d.ip.isEmpty() ? d.ip : histDeviceIp;
        String dudn = d != null && d.udn != null && !d.udn.isEmpty() ? d.udn : histUdn;
        String t = histTitle.isEmpty() ? title : histTitle;
        String src = histSource == null || histSource.isEmpty()
                ? CastHistoryStore.sourceFromPage(histPageUrl) : histSource;
        String pg = histPageUrl == null || histPageUrl.isEmpty() ? pageUrl : histPageUrl;
        String pth = "lanportal".equals(src) ? histPath : "";
        CastHistoryStore.Entry e = CastHistoryStore.makeEntry(histId, src, t, pth, pg,
                dn, dip, dudn, st, now, result, safe(reason), atPosMs, atDurMs);
        e.kind = histKind == null || histKind.isEmpty()
                ? CastHistoryStore.normalizeKind("", pth) : histKind;
        e.playMode = CastHistoryStore.normalizePlayMode(histPlayMode);
        e.playlistIndex = histPlaylistIndex;
        e.queue = new ArrayList<>(histQueue == null ? new ArrayList<String>() : histQueue);
        if (!"lanportal".equals(src)) {
            e.mediaUrl = safe(sourceUrl);
            e.mediaKind = currentInfo == null ? "" : safe(currentInfo.kind);
            e.mediaUa = safe(userAgent);
        }
        e.autoNextEnabled = isAutoNextEnabled(this);
        e.pageHasNext = pageHasNext;
        return e;
    }

    /** 3.5.147：音频投屏期间按节流周期保存进度到 CastHistoryStore（同 histId 原地更新，不增加重复条目）。 */
    private void saveAudioProgressIfDue() {
        if (!active || historyRecorded) return;
        if (!AudioResumePolicy.isAudio(histKind, directMode ? directMime : "")) return;
        long now = System.currentTimeMillis();
        if (!AudioResumePolicy.shouldPersistProgress(lastProgressSaveAt, now, lastProgressSavePos, posMs, durMs)) {
            return;
        }
        lastProgressSaveAt = now;
        lastProgressSavePos = posMs;
        try {
            CastHistoryStore.Entry e = buildHistoryEntry("playing", "", posMs, durMs, now);
            CastHistoryStore.recordAsync(this, e);
        } catch (Throwable e) {
            Log.w(TAG, "save audio progress failed: " + e.getClass().getSimpleName());
        }
    }

    /**
     * 3.5.147：接收端预载队列自动推进到下一项。旧项按 completed + 结束位置落盘，随后把当前历史会话
     * 轮换到新项（新 histId/新进度/队列下标+1），保证后续周期进度与最终收尾不会写错条目。
     */
    void onPlaylistPromoted(String nextTitle, String nextPath, String nextMime, String nextKind,
                            String mode, List<String> queue, int nextIndex) {
        if (!active) return;
        long endDur = durMs;
        long endPos = endDur > 0 ? endDur : posMs;
        recordHistoryOnceAt("completed", "已播完，队列自动推进至下一项", endPos, endDur);
        String nt = safe(nextTitle);
        if (!nt.isEmpty()) {
            histTitle = nt;
            title = nt;
        }
        histPath = safe(nextPath);
        histKind = safe(nextKind).isEmpty() ? CastHistoryStore.normalizeKind("", histPath) : nextKind;
        histPlayMode = CastHistoryStore.normalizePlayMode(mode);
        histPlaylistIndex = nextIndex;
        histQueue = new ArrayList<>();
        if (queue != null) {
            for (String one : queue) {
                String q = safe(one).trim();
                if (!q.isEmpty() && histQueue.size() < 100) histQueue.add(q);
            }
        }
        histId = CastHistoryStore.newId("lanportal".equals(histSource) ? "lp" : "mm");
        histStartAt = System.currentTimeMillis();
        histPageUrl = pageUrl;
        historyRecorded = false;
        lastProgressSaveAt = 0;
        lastProgressSavePos = 0;
        if (directMode && nextMime != null && !nextMime.isEmpty()) directMime = nextMime;
        posMs = 0;
        durMs = 0;
        startPosMs = 0;
        resumedFromMs = 0;
        startMsApplied = false;
        startMsIgnored = false;
        startMsNote = "";
        notifyState();
        updateNotification(false);
    }

    /** 3.5.150：队列编辑后同步当前历史会话的播放模式/队列快照/当前下标（已完成项由历史条目保留）。 */
    void onQueueEdited(String mode, List<String> queue, int index) {
        if (!active) return;
        // 3.5.153：附着期间队列被再次编辑：立即作废旧代次待重放预载，由 bridge 的最新队列/预载接管。
        if (restorePrefetchPending) {
            restorePrefetchQueue.cancelAll();
            restorePrefetchPending = false;
            restorePrefetchMessage = "";
        }
        histPlayMode = CastHistoryStore.normalizePlayMode(mode);
        histPlaylistIndex = index;
        histQueue = new ArrayList<>();
        if (queue != null) {
            for (String one : queue) {
                String q = safe(one).trim();
                if (!q.isEmpty() && histQueue.size() < 100) histQueue.add(q);
            }
        }
        if (!historyRecorded) {
            try {
                long now = System.currentTimeMillis();
                CastHistoryStore.Entry e = buildHistoryEntry("playing", "队列内容已更新", posMs, durMs, now);
                CastHistoryStore.recordAsync(this, e);
            } catch (Throwable ignored) {
            }
        }
        notifyState();
    }

    /** 由 LanCastBridge 调用：队列编辑写回主线程历史会话；服务不在时返回 false。 */
    static boolean notifyQueueEdited(String mode, List<String> queue, int index) {
        final CastService s = instance;
        if (s == null || !s.active) return false;
        final ArrayList<String> q = queue == null ? new ArrayList<String>() : new ArrayList<>(queue);
        s.main.post(() -> s.onQueueEdited(mode, q, index));
        return true;
    }

    /**
     * 3.5.169：本集播完模式下接收端仍意外推进到下一项（例如清预载失败/旧接收端）时的兜底：
     * 立即停止接收端并按「本集播完」优雅收尾（历史 stopped + 原因），不轮换历史、不记录 completed。
     */
    static void notifySleepEndOfItemReceiverAdvanced() {
        final CastService s = instance;
        if (s == null) return;
        s.main.post(() -> {
            if (!s.active || !s.isSleepEndOfItemRuntime()) return;
            Log.i(TAG, "sleep end_of_item fallback: receiver advanced unexpectedly gen=" + s.gen);
            s.endSession(CastSleepTimerPolicy.KIND_END_OF_ITEM, CastSleepTimerPolicy.END_OF_ITEM_STOP_REASON);
        });
    }

    /** 由 LanCastBridge 调用：把预载推进通知投递到主线程；服务实例不存在时返回 false 供调用方回退记录。 */
    static boolean notifyPlaylistPromoted(String nextTitle, String nextPath, String nextMime, String nextKind,
                                          String mode, List<String> queue, int nextIndex) {
        final CastService s = instance;
        if (s == null || !s.active) return false;
        final ArrayList<String> q = queue == null ? new ArrayList<String>() : new ArrayList<>(queue);
        s.main.post(() -> s.onPlaylistPromoted(nextTitle, nextPath, nextMime, nextKind, mode, q, nextIndex));
        return true;
    }

    private void finishTeardownIfInactive() {
        if (active) return;
        stopping = false;
        releaseLocks();
        try { stopSelf(); } catch (Throwable ignored) {}
    }

    private void stopForegroundAndSelf() {
        stopForegroundAndCancel();
        stopSelf();
        releaseLocks();
    }

    /** 3.5.117：停止前台并显式取消通知（停止/失败/完成/退出/低电均走这里）。 */
    private void stopForegroundAndCancel() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable e) {
            try { stopForeground(true); } catch (Throwable ignored) {}
        }
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIFY_ID);
        } catch (Throwable ignored) {
        }
    }

    /** 3.5.117：低电保护立即停止投屏并回到本地播放。 */
    boolean stopForLowBattery(String reason) {
        if (!active) {
            // 3.5.168：低电保护也清理可能残留的定时停止记录。
            resetSleepRuntime();
            try { CastSleepStore.clear(this); } catch (Throwable ignored) {}
            return false;
        }
        if (Looper.myLooper() != Looper.getMainLooper()) {
            final String r = reason;
            main.post(() -> stopForLowBattery(r));
            return true;
        }
        String msg = safe(reason);
        if (msg.isEmpty()) msg = "低电量已停止投屏，已回到本地播放";
        Log.i(TAG, "low-battery stop requested: " + msg);
        endSession("low_battery", msg);
        return true;
    }

    // ------------------------------------------------------------------
    // 3.5.168：投屏睡眠定时（仅当前活动投屏，墙钟截止时间戳 + 会话标识）
    // ------------------------------------------------------------------

    private void resetSleepRuntime() {
        if (sleepTickRunnable != null) {
            try { main.removeCallbacks(sleepTickRunnable); } catch (Throwable ignored) {}
            sleepTickRunnable = null;
        }
        sleepDeadlineMs = 0L;
        sleepMinutes = 0;
        sleepMode = "";
        sleepActionFeedback = "";
        sleepActionFeedbackAtMs = 0L;
        if (sleepActionFeedbackClear != null) {
            try { main.removeCallbacks(sleepActionFeedbackClear); } catch (Throwable ignored) {}
        }
    }

    /** 3.5.171：设置通知正文短暂反馈（5 秒后自动清除并刷新通知，不改变定时状态/持久化）。 */
    private void setSleepActionFeedback(String feedback) {
        sleepActionFeedback = feedback == null ? "" : feedback;
        sleepActionFeedbackAtMs = System.currentTimeMillis();
        if (sleepActionFeedbackClear != null) {
            try { main.removeCallbacks(sleepActionFeedbackClear); } catch (Throwable ignored) {}
        }
        if (sleepActionFeedback.isEmpty()) return;
        sleepActionFeedbackClear = () -> {
            sleepActionFeedback = "";
            sleepActionFeedbackAtMs = 0L;
            try { updateNotification(true); } catch (Throwable ignored) {}
        };
        try { main.postDelayed(sleepActionFeedbackClear, 5000L); } catch (Throwable ignored) {}
    }

    private void clearSleepTimer(String reason) {
        boolean hadRuntime = sleepDeadlineMs > 0L || CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
        resetSleepRuntime();
        boolean hadStore = false;
        try { hadStore = CastSleepStore.has(this); } catch (Throwable ignored) {}
        try { CastSleepStore.clear(this); } catch (Throwable ignored) {}
        if (hadRuntime || hadStore) Log.i(TAG, "sleep timer cleared: " + safe(reason));
    }

    /** 无活动会话时静默清理持久化记录，不影响后续新投屏。 */
    private void clearStaleSleepStoreIfInactive() {
        if (active || restoring) return;
        resetSleepRuntime();
        try { CastSleepStore.clear(this); } catch (Throwable ignored) {}
    }

    /** 当前睡眠定时运行态（供策略判断；本集播完模式无 deadline 也有效）。 */
    private CastSleepTimerPolicy.Timer runtimeSleepTimer() {
        boolean eoi = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
        if (!eoi && sleepDeadlineMs <= 0) return null;
        CastSleepTimerPolicy.Timer t = new CastSleepTimerPolicy.Timer();
        t.version = CastSleepTimerPolicy.VERSION;
        t.sessionKey = safe(sleepSessionKey);
        t.mode = eoi ? CastSleepTimerPolicy.MODE_END_OF_ITEM : CastSleepTimerPolicy.MODE_DURATION;
        t.deadlineMs = eoi ? 0L : sleepDeadlineMs;
        t.minutes = eoi ? 0 : sleepMinutes;
        t.setAtMs = 0L;
        return t;
    }

    /** 3.5.169：当前是否处于「本集播完停止」模式（供恢复预载/桥接屏蔽使用）。 */
    boolean isSleepEndOfItemRuntime() {
        return CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
    }

    static boolean isSleepEndOfItemRuntimeStatic() {
        CastService s = instance;
        return s != null && s.isSleepEndOfItemRuntime();
    }

    /**
     * 3.5.169：通知 LanCastBridge 屏蔽/恢复接收端 Next 预载。屏蔽时清除已预载的 NextURI
     * （接收端 1.0.21+ 支持空 NextURI），取消时重新预载下一项恢复自动连播。
     */
    boolean applySleepEndItemModeToBridge(boolean enabled) {
        try {
            return LanCastBridge.applySleepEndOfItemMode(this, enabled);
        } catch (Throwable e) {
            Log.w(TAG, "apply sleep end-of-item bridge mode failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private void armSleepTimer(CastSleepTimerPolicy.Timer t, boolean restored) {
        resetSleepRuntime();
        if (t == null) return;
        if (CastSleepTimerPolicy.isEndOfItem(t)) {
            sleepMode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
            sleepDeadlineMs = 0L;
            sleepMinutes = 0;
            Log.i(TAG, "sleep timer armed mode=end_of_item session=" + safe(t.sessionKey) + " restored=" + restored);
            return;
        }
        if (t.deadlineMs <= 0) return;
        sleepMode = CastSleepTimerPolicy.MODE_DURATION;
        sleepDeadlineMs = t.deadlineMs;
        sleepMinutes = t.minutes;
        scheduleSleepTick();
        Log.i(TAG, "sleep timer armed mode=duration minutes=" + t.minutes + " deadline=" + t.deadlineMs
                + " remainMs=" + CastSleepTimerPolicy.remainingMs(t.deadlineMs, System.currentTimeMillis())
                + " restored=" + restored);
    }

    private void scheduleSleepTick() {
        if (sleepTickRunnable != null) {
            try { main.removeCallbacks(sleepTickRunnable); } catch (Throwable ignored) {}
            sleepTickRunnable = null;
        }
        if (sleepDeadlineMs <= 0) return;
        sleepTickRunnable = new Runnable() {
            @Override public void run() {
                sleepTickRunnable = null;
                if (sleepDeadlineMs <= 0) return;
                if (!active) {
                    clearSleepTimer("tick_no_session");
                    return;
                }
                long now = System.currentTimeMillis();
                if (now >= sleepDeadlineMs) {
                    onSleepTimerExpired();
                    return;
                }
                try { updateNotification(false); } catch (Throwable ignored) {}
                try { notifyState(); } catch (Throwable ignored) {}
                scheduleSleepTick();
            }
        };
        long delay = Math.max(100L, Math.min(1000L, sleepDeadlineMs - System.currentTimeMillis()));
        try { main.postDelayed(sleepTickRunnable, delay); } catch (Throwable ignored) {}
    }

    private void onSleepTimerExpired() {
        if (sleepDeadlineMs <= 0) return;
        if (!CastSleepTimerPolicy.MODE_DURATION.equals(sleepMode)) {
            resetSleepRuntime();
            return;
        }
        if (!active || device == null) {
            clearSleepTimer("expired_no_session");
            return;
        }
        long deadline = sleepDeadlineMs;
        Log.i(TAG, "sleep timer expired deadline=" + deadline + " gen=" + gen);
        // 到期自动优雅停止：发送 Stop、写历史 stopped + 结束位置 + 原因「睡眠定时」、取消队列/自动连播链，且不触发中断换设备。
        endSession(CastSleepTimerPolicy.KIND, CastSleepTimerPolicy.STOP_REASON);
    }

    /** 设置墙钟睡眠定时（主线程调用；仅当前活动投屏生效，按墙钟计时）。会覆盖旧的本集播完模式并恢复预载。 */
    SleepOutcome setSleepTimer(int minutes) {
        final SleepOutcome out = new SleepOutcome();
        if (!active || device == null) {
            out.error = CastSleepTimerPolicy.NO_ACTIVE_MESSAGE;
            return out;
        }
        CastSleepTimerPolicy.ParseResult pr = CastSleepTimerPolicy.validateMinutes(minutes);
        if (!pr.ok) {
            out.error = pr.error;
            return out;
        }
        if (sleepSessionKey == null || sleepSessionKey.trim().isEmpty()) {
            sleepSessionKey = CastSleepTimerPolicy.newSessionKey();
        }
        long now = System.currentTimeMillis();
        CastSleepTimerPolicy.Timer t = CastSleepTimerPolicy.createTimer(sleepSessionKey, pr.minutes, now);
        if (t == null) {
            out.error = "定时参数不合法，请输入 1–180 分钟";
            return out;
        }
        boolean wasEndOfItem = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
        boolean saved;
        try { saved = CastSleepStore.save(this, t); } catch (Throwable e) { saved = false; }
        if (!saved) {
            out.error = "保存定时停止设置失败，请稍后重试";
            return out;
        }
        armSleepTimer(t, false);
        if (wasEndOfItem) applySleepEndItemModeToBridge(false);
        out.ok = true;
        out.hadTimer = true;
        out.mode = CastSleepTimerPolicy.MODE_DURATION;
        out.endOfItem = false;
        out.message = CastSleepTimerPolicy.setMessage(t, now);
        try { notifyState(); } catch (Throwable ignored) {}
        try { updateNotification(true); } catch (Throwable ignored) {}
        Log.i(TAG, "sleep timer set mode=duration minutes=" + pr.minutes + " deadline=" + t.deadlineMs);
        return out;
    }

    /**
     * 3.5.169：设置「本集播完停止」模式（主线程；仅当前活动投屏生效）。
     * 覆盖旧墙钟定时；立即清除接收端已预载的下一项，阻止队列/自动连播在自然结束时静默切集。
     */
    SleepOutcome setSleepTimerEndOfItem() {
        final SleepOutcome out = new SleepOutcome();
        if (!active || device == null) {
            out.error = CastSleepTimerPolicy.NO_ACTIVE_MESSAGE;
            return out;
        }
        if (sleepSessionKey == null || sleepSessionKey.trim().isEmpty()) {
            sleepSessionKey = CastSleepTimerPolicy.newSessionKey();
        }
        long now = System.currentTimeMillis();
        CastSleepTimerPolicy.Timer t = CastSleepTimerPolicy.createEndOfItemTimer(sleepSessionKey, now);
        if (t == null) {
            out.error = "设置为本集播完停止失败，请稍后重试";
            return out;
        }
        boolean saved;
        try { saved = CastSleepStore.save(this, t); } catch (Throwable e) { saved = false; }
        if (!saved) {
            out.error = "保存定时停止设置失败，请稍后重试";
            return out;
        }
        armSleepTimer(t, false);
        boolean bridgeApplied = applySleepEndItemModeToBridge(true);
        if (!bridgeApplied) {
            final DlnaSender.Device dev = device;
            try {
                exec.execute(() -> {
                    try { DlnaSender.clearNextAVTransportURI(dev); } catch (Throwable ignored) {}
                });
            } catch (Throwable ignored) {}
        }
        out.ok = true;
        out.hadTimer = true;
        out.mode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
        out.endOfItem = true;
        out.message = CastSleepTimerPolicy.setMessage(t, now);
        try { notifyState(); } catch (Throwable ignored) {}
        try { updateNotification(true); } catch (Throwable ignored) {}
        Log.i(TAG, "sleep timer set mode=end_of_item bridgeApplied=" + bridgeApplied + " gen=" + gen);
        return out;
    }

    /** 取消睡眠定时（主线程调用）。本集播完模式取消后恢复接收端 Next 预载，保持原有自动连播能力。 */
    SleepOutcome cancelSleepTimer() {
        final SleepOutcome out = new SleepOutcome();
        boolean wasEndOfItem = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
        boolean had = wasEndOfItem || sleepDeadlineMs > 0L;
        CastSleepTimerPolicy.Timer persisted = null;
        try { persisted = CastSleepStore.load(this); } catch (Throwable ignored) {}
        if (!had && persisted != null) had = true;
        if (CastSleepTimerPolicy.isEndOfItem(persisted)) wasEndOfItem = true;
        clearSleepTimer("user_cancel");
        if (wasEndOfItem) applySleepEndItemModeToBridge(false);
        out.ok = true;
        out.hadTimer = had;
        out.endOfItem = false;
        out.mode = CastSleepTimerPolicy.MODE_DURATION;
        if (!had) out.message = CastSleepTimerPolicy.cancelMessage(false);
        else if (wasEndOfItem) out.message = CastSleepTimerPolicy.END_OF_ITEM_CANCEL_MESSAGE;
        else out.message = CastSleepTimerPolicy.cancelMessage(true);
        if (had && active) {
            setSleepActionFeedback(wasEndOfItem ? "已取消本集播完停止" : "已取消定时停止");
        }
        if (active) {
            try { notifyState(); } catch (Throwable ignored) {}
            try { updateNotification(true); } catch (Throwable ignored) {}
        }
        Log.i(TAG, "sleep timer cancel had=" + had + " wasEndOfItem=" + wasEndOfItem);
        return out;
    }

    /**
     * 3.5.171：通知栏/迷你条快捷「加时 15 分钟」（主线程调用）。
     * 当前截止时间 +15 分钟并夹紧总时长 180 分钟；仅活动墙钟时长有效，EOI/无定时/已过期/非法记录返回中文错误，
     * 不修改运行态也不写入持久化，避免产生幽灵定时。成功立即更新内存运行态、持久化记录、通知与状态监听。
     */
    SleepOutcome extendSleepTimerBy15() {
        final SleepOutcome out = new SleepOutcome();
        if (!active || device == null) {
            out.error = CastSleepTimerPolicy.NO_ACTIVE_MESSAGE;
            return out;
        }
        CastSleepTimerPolicy.Timer cur = currentStoredOrRuntimeSleepTimer();
        long now = System.currentTimeMillis();
        CastSleepTimerPolicy.ExtendResult er = CastSleepTimerPolicy.extend(cur, now);
        if (er == null || !er.ok) {
            out.error = er == null ? "定时记录异常，无法加时" : safe(er.message);
            out.mode = safe(sleepMode).isEmpty() ? CastSleepTimerPolicy.MODE_DURATION : safe(sleepMode);
            out.endOfItem = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
            Log.i(TAG, "sleep timer extend rejected reason=" + (er == null ? "null" : safe(er.reason)));
            return out;
        }
        if (er.extendedMinutes > 0) {
            boolean saved;
            try { saved = CastSleepStore.save(this, er.timer); } catch (Throwable e) { saved = false; }
            if (!saved) {
                out.error = "保存定时停止设置失败，请稍后重试";
                return out;
            }
            armSleepTimer(er.timer, false);
            Log.i(TAG, "sleep timer extended +" + er.extendedMinutes + "min minutes=" + er.timer.minutes
                    + " deadline=" + er.timer.deadlineMs + " capped=" + er.capped + " gen=" + gen);
        } else {
            Log.i(TAG, "sleep timer extend at 180min limit, no state change gen=" + gen);
        }
        out.ok = true;
        out.hadTimer = true;
        out.mode = CastSleepTimerPolicy.MODE_DURATION;
        out.endOfItem = false;
        out.message = safe(er.message);
        setSleepActionFeedback(er.extendedMinutes > 0
                ? "已加时 " + er.extendedMinutes + " 分钟" : "已达 180 分钟上限");
        try { notifyState(); } catch (Throwable ignored) {}
        try { updateNotification(true); } catch (Throwable ignored) {}
        return out;
    }

    /** 3.5.171：优先读取与当前会话匹配的持久化墙钟记录；缺失时由运行态安全重建，绝不使用过期/其它会话记录。 */
    private CastSleepTimerPolicy.Timer currentStoredOrRuntimeSleepTimer() {
        CastSleepTimerPolicy.Timer persisted = null;
        try { persisted = CastSleepStore.load(this); } catch (Throwable ignored) {}
        if (persisted != null && CastSleepTimerPolicy.isForSession(persisted, sleepSessionKey)) {
            if (CastSleepTimerPolicy.isEndOfItem(persisted)
                    && CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode)) {
                return persisted;
            }
            if (CastSleepTimerPolicy.isDuration(persisted) && sleepDeadlineMs > 0) {
                return persisted;
            }
        }
        if (CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode)) {
            CastSleepTimerPolicy.Timer eoi = CastSleepTimerPolicy.createEndOfItemTimer(
                    safe(sleepSessionKey), System.currentTimeMillis());
            if (eoi != null) return eoi;
        }
        if (sleepDeadlineMs > 0 && sleepMinutes > 0) {
            long setAt = sleepDeadlineMs - sleepMinutes * CastSleepTimerPolicy.MINUTE_MS;
            if (setAt > 0) {
                CastSleepTimerPolicy.Timer rt = new CastSleepTimerPolicy.Timer();
                rt.version = CastSleepTimerPolicy.VERSION;
                rt.sessionKey = safe(sleepSessionKey);
                rt.mode = CastSleepTimerPolicy.MODE_DURATION;
                rt.deadlineMs = sleepDeadlineMs;
                rt.minutes = sleepMinutes;
                rt.setAtMs = setAt;
                return rt;
            }
        }
        return null;
    }

    /** LanPortal HTTP 线程安全调用：切主线程执行设置并等待完成。 */
    SleepOutcome setSleepTimerForBridge(final int minutes) {
        if (Looper.myLooper() == Looper.getMainLooper()) return setSleepTimer(minutes);
        final SleepOutcome out = new SleepOutcome();
        final CountDownLatch latch = new CountDownLatch(1);
        Runnable r = () -> {
            SleepOutcome o = setSleepTimer(minutes);
            out.ok = o.ok; out.error = o.error; out.message = o.message; out.hadTimer = o.hadTimer;
            out.mode = o.mode; out.endOfItem = o.endOfItem;
            latch.countDown();
        };
        try {
            if (!main.post(r)) { out.error = "投屏服务未就绪，请稍后重试"; return out; }
            if (!latch.await(2500, TimeUnit.MILLISECONDS)) out.error = "设置定时停止超时，请稍后重试";
        } catch (Throwable e) {
            out.error = "设置定时停止失败，请稍后重试";
        }
        return out;
    }

    /** 3.5.169：LanPortal HTTP 线程安全调用设置「本集播完停止」。 */
    SleepOutcome setSleepTimerEndOfItemForBridge() {
        if (Looper.myLooper() == Looper.getMainLooper()) return setSleepTimerEndOfItem();
        final SleepOutcome out = new SleepOutcome();
        final CountDownLatch latch = new CountDownLatch(1);
        Runnable r = () -> {
            SleepOutcome o = setSleepTimerEndOfItem();
            out.ok = o.ok; out.error = o.error; out.message = o.message; out.hadTimer = o.hadTimer;
            out.mode = o.mode; out.endOfItem = o.endOfItem;
            latch.countDown();
        };
        try {
            if (!main.post(r)) { out.error = "投屏服务未就绪，请稍后重试"; return out; }
            if (!latch.await(2500, TimeUnit.MILLISECONDS)) out.error = "设置本集播完停止超时，请稍后重试";
        } catch (Throwable e) {
            out.error = "设置本集播完停止失败，请稍后重试";
        }
        return out;
    }

    /** LanPortal HTTP 线程安全调用：切主线程执行取消并等待完成。 */
    SleepOutcome cancelSleepTimerForBridge() {
        if (Looper.myLooper() == Looper.getMainLooper()) return cancelSleepTimer();
        final SleepOutcome out = new SleepOutcome();
        final CountDownLatch latch = new CountDownLatch(1);
        Runnable r = () -> {
            SleepOutcome o = cancelSleepTimer();
            out.ok = o.ok; out.error = o.error; out.message = o.message; out.hadTimer = o.hadTimer;
            out.mode = o.mode; out.endOfItem = o.endOfItem;
            latch.countDown();
        };
        try {
            if (!main.post(r)) { out.error = "投屏服务未就绪，请稍后重试"; return out; }
            if (!latch.await(2500, TimeUnit.MILLISECONDS)) out.error = "取消定时停止超时，请稍后重试";
        } catch (Throwable e) {
            out.error = "取消定时停止失败，请稍后重试";
        }
        return out;
    }

    /**
     * 进程重建/恢复会话时核对持久化定时：同会话未过期恢复计时；已过期立即停止；
     * 无会话/会话不匹配/损坏静默清理。返回 true 表示已在此处结束会话（调用方不要再继续恢复流程）。
     */
    private boolean restoreSleepTimerState(long now) {
        CastSleepTimerPolicy.Timer persisted = null;
        try { persisted = CastSleepStore.load(this); } catch (Throwable ignored) {}
        CastSleepTimerPolicy.Recovery rec = CastSleepTimerPolicy.reconcile(persisted, sleepSessionKey, active, now);
        if (CastSleepTimerPolicy.ACTION_STOP.equals(rec.action)) {
            resetSleepRuntime();
            Log.i(TAG, "sleep timer expired during restore, stopping session immediately");
            endSession("sleep_timer", CastSleepTimerPolicy.STOP_REASON);
            return true;
        }
        if (CastSleepTimerPolicy.ACTION_ARM.equals(rec.action)) {
            armSleepTimer(rec.timer, true);
        } else {
            resetSleepRuntime();
            if (persisted != null) {
                try { CastSleepStore.clear(this); } catch (Throwable ignored) {}
                Log.i(TAG, "sleep timer stale cleared during restore: " + safe(rec.message));
            }
        }
        return false;
    }

    private void deliverEnd(EndInfo end) {
        if (listeners.isEmpty()) {
            synchronized (LISTENER_LOCK) {
                pendingEnd = end;
            }
            return;
        }
        for (Listener l : new ArrayList<>(listeners)) {
            try { l.onCastEnded(end); } catch (Throwable ignored) {}
        }
    }

    private void notifyState() {
        CastService.Snapshot s = snapshotInternal();
        if (s != null && !s.active) s = null;
        for (Listener l : new ArrayList<>(listeners)) {
            try { l.onCastState(s); } catch (Throwable ignored) {}
        }
        // 3.5.152：进度 5s / 状态签名变化节流落盘活跃会话（恢复中不覆盖原快照）。
        try { maybeSaveActiveSnapshot(false); } catch (Throwable ignored) {}
    }

    private void notifyNotice(String msg) {
        if (msg == null || msg.isEmpty()) return;
        for (Listener l : new ArrayList<>(listeners)) {
            try { l.onCastNotice(msg); } catch (Throwable ignored) {}
        }
    }

    /** 3.5.171：通知栏快捷动作的中文 Toast（Service 可后台直接调用，不依赖 Activity 打开）。 */
    private void showActionToast(String msg) {
        if (msg == null || msg.isEmpty()) return;
        try { Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
    }

    // ------------------------------------------------------------------
    // 3.5.116：自然播完自动连播下一集
    // ------------------------------------------------------------------

    private void cancelAutoNextTimeout() {
        if (autoNextTimeoutRunnable != null) {
            main.removeCallbacks(autoNextTimeoutRunnable);
            autoNextTimeoutRunnable = null;
        }
    }

    private void scheduleAutoNextTimeout(final int g) {
        cancelAutoNextTimeout();
        autoNextTimeoutRunnable = () -> {
            if (active && gen == g && autoNextWaiting) {
                Log.i(TAG, "auto-next timeout gen=" + g);
                autoNextFailed("获取下一集超时，已停止投屏并回到本地播放");
            }
        };
        main.postDelayed(autoNextTimeoutRunnable, 12000);
    }

    /** 3.5.159：是否存在能执行页面 JS 自动换集的监听器（迷你条等被动监听器不算）。 */
    private boolean hasPageAutoNextListener() {
        for (Listener l : new ArrayList<>(listeners)) {
            try {
                if (l.handlesAutoNext()) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private void requestAutoNext(final int g) {
        boolean delivered = false;
        for (Listener l : new ArrayList<>(listeners)) {
            try {
                if (!l.handlesAutoNext()) continue;
                l.onAutoNextRequested(g);
                delivered = true;
            } catch (Throwable ignored) {
            }
        }
        if (!delivered) {
            pendingAutoNextGen = g;
            Log.i(TAG, "auto-next queued gen=" + g + " (no page listener)");
        }
    }

    /** 页面播放器换源成功并捕获到新片源，由 SiteView 调用继续投递下一集。 */
    void autoNextReady(final DlnaSender.MediaInfo info) {
        if (!active || !autoNextWaiting || gen != autoNextRequestGen) return;
        autoNextWaiting = false;
        cancelAutoNextTimeout();
        Log.i(TAG, "auto-next media ready gen=" + gen + " title=" + (info == null ? "" : info.title));
        switchMedia(info, true);
    }

    /** 页面无下一集/换源失败/超时，由 SiteView 或服务超时调用；停止投屏并回退本地。 */
    void autoNextFailed(String reason) {
        if (!active || !autoNextWaiting) return;
        autoNextWaiting = false;
        cancelAutoNextTimeout();
        String r = safe(reason);
        if (r.isEmpty()) r = "已到最后一集或没有下一集，已停止投屏并回到本地播放";
        Log.i(TAG, "auto-next failed gen=" + gen + " reason=" + r);
        endSession("auto_next_end", r);
    }

    private boolean looksLikeNaturalEnd(DlnaSender.TransportStatus st, String prevUp) {
        if (!"PLAYING".equals(prevUp)) return false;
        long p = posMs;
        long d = durMs;
        if (st != null) {
            if (st.positionOk) p = Math.max(p, st.positionMs);
            if (st.durationMs > 0) d = st.durationMs;
            if (st.ended) {
                if (d > 0) { durMs = d; posMs = d; }
                return true;
            }
        }
        if (DlnaSender.nearEnd(p, d)) {
            durMs = d;
            posMs = d;
            return true;
        }
        return false;
    }

    private void handleNaturalEnd() {
        if (!active) return;
        // 3.5.169：本集播完停止优先于 directMode/自动连播/队列/页面自动连播/后台连播链：仅自然结束触发一次。
        String eoiDecision = CastSleepTimerPolicy.naturalEndDecision(
                runtimeSleepTimer(), sleepSessionKey, active, historyRecorded, false);
        if (CastSleepTimerPolicy.NATURAL_END_STOP.equals(eoiDecision)) {
            Log.i(TAG, "sleep timer end_of_item triggered gen=" + gen + " pos=" + posMs + " dur=" + durMs
                    + " historyRecorded=" + historyRecorded + " direct=" + directMode);
            endSession(CastSleepTimerPolicy.KIND_END_OF_ITEM, CastSleepTimerPolicy.END_OF_ITEM_STOP_REASON);
            return;
        }
        boolean enabled = isAutoNextEnabled(this);
        Log.i(TAG, "natural end detected gen=" + gen + " autoNext=" + enabled + " pos=" + posMs + " dur=" + durMs
                + " direct=" + directMode);
        if (directMode) {
            endSession("completed", "播放结束，已停止投屏，回到本地播放");
            return;
        }
        if (!enabled || device == null) {
            endSession("completed", "播放结束，已停止投屏，回到本地播放");
            return;
        }
        // 3.5.154：已在后台连播链中的会话始终由 CastService 纯 HTTP 续投下一集，
        // 即使 Activity/WebView 重新附着也不回退到旧页面 JS（旧页面还停留在最初一集）。
        if (chain.chainSession && hasNextClue()) {
            startBackgroundNext();
            return;
        }
        // 3.5.139：页面已销毁（无页面 JS 监听器附着）无法调用 __agentosGoNext；3.5.141：若会话已携带下一集线索，
        // 由 CastService 后台纯 HTTP 抓取解析并续投到同一接收端；没有线索/不可续投时按 page_gone 收尾。
        // 3.5.159：主界面的迷你条也是监听器但不会执行页面 JS，必须按 handlesAutoNext() 判断，
        // 否则离开播放页后仍误走页面超时分支（真机 EP2 播完报「获取下一集超时」）。
        if (!hasPageAutoNextListener()) {
            if (enabled && !directMode && hasNextClue()) {
                startBackgroundNext();
                return;
            }
            // 3.5.154：后台连播链自然走到最后一集：以 completed 中文收尾并保留链路停止原因。
            if (chain.chainSession) {
                String reason = CastNextChainPolicy.stopMessage("已是最后一集，播放结束");
                CastNextChainPolicy.cancel(chain, "已是最后一集，播放结束");
                endSession("completed", reason);
                return;
            }
            endSession("page_gone", "已播完，离开播放页未自动连播");
            return;
        }
        final int g = ++gen;
        autoNextRequestGen = g;
        autoNextWaiting = true;
        autoNextActive = true;
        cancelPolling();
        stopEvents();
        if (session != null) {
            try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
        }
        session = null;
        final DlnaSender.Device dev = device;
        state = "TRANSITIONING";
        eventsHint = "";
        lastError = "";
        if (durMs > 0) posMs = durMs;
        if (dev != null) {
            try {
                exec.execute(() -> {
                    try { DlnaSender.stop(dev); } catch (Throwable ignored) {}
                });
            } catch (Throwable ignored) {
            }
        }
        Log.i(TAG, "auto-next requested gen=" + g + " title=" + title);
        notifyNotice("正在自动连播下一集…");
        notifyState();
        updateNotification(true);
        requestAutoNext(g);
        scheduleAutoNextTimeout(g);
    }

    // ------------------------------------------------------------------
    // 3.5.141：后台自动续投下一集（页面已销毁、无法调用页面 JS 时的纯 HTTP 路径）
    // ------------------------------------------------------------------

    private void clearNextClue() {
        nextClueUrl = "";
        nextClueReferer = "";
        nextClueUa = "";
        nextClueCookie = "";
        if (chain != null) CastNextChainPolicy.clearNextClue(chain);
    }

    private void cancelBackgroundNextTimer() {
        if (backgroundNextRunnable != null) {
            try { main.removeCallbacks(backgroundNextRunnable); } catch (Throwable ignored) {}
            backgroundNextRunnable = null;
        }
    }

    private void cancelBackgroundNext() {
        backgroundNextActive = false;
        backgroundNextGen = 0;
        cancelBackgroundNextTimer();
    }

    private void resetChainForNewSession() {
        cancelBackgroundNext();
        CastNextChainPolicy.reset(chain, CastNextChainPolicy.MAX_CONSECUTIVE_AUTO_EPISODES);
    }

    private static String kindReasonForChain(String kind) {
        if ("low_battery".equals(kind)) return "低电保护已取消后台自动连播";
        if ("manual".equals(kind)) return "用户已停止投屏";
        if ("notification".equals(kind)) return "通知栏已停止投屏";
        if ("navigation".equals(kind)) return "已离开播放页";
        if ("interrupted".equals(kind)) return "投屏中断";
        if ("sleep_timer".equals(kind)) return CastSleepTimerPolicy.CHAIN_CANCEL_REASON;
        if (CastSleepTimerPolicy.KIND_END_OF_ITEM.equals(kind)) {
            return CastSleepTimerPolicy.END_OF_ITEM_CHAIN_CANCEL_REASON;
        }
        return "投屏已结束";
    }

    /** 3.5.154：用户关闭「播完自动连播下一集」时立即取消后台解析链。 */
    private void onAutoNextDisabledByUser() {
        if (!active) {
            cancelBackgroundNext();
            if (chain.chainActive) CastNextChainPolicy.cancel(chain, "用户已关闭自动连播");
            return;
        }
        boolean resolving = backgroundNextActive;
        if (resolving) {
            // 正在后台解析/切换：立即取消并 completed 收尾。
            backgroundNextActive = false;
            backgroundNextGen = 0;
            cancelBackgroundNextTimer();
            autoNextWaiting = false;
            autoNextActive = false;
            String msg = CastNextChainPolicy.cancel(chain, "用户已关闭自动连播");
            notifyNotice(msg);
            endSession("completed", msg);
            return;
        }
        if (chain.chainActive) {
            String msg = CastNextChainPolicy.cancel(chain, "用户已关闭自动连播");
            clearNextClue();
            notifyNotice(msg);
            notifyState();
            updateNotification(true);
        }
    }

    private void startBackgroundNext() {
        final int g = ++gen;
        backgroundNextGen = g;
        backgroundNextActive = true;
        autoNextWaiting = true;
        autoNextActive = true;
        cancelPolling();
        stopEvents();
        if (session != null) {
            try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
        }
        session = null;
        state = "TRANSITIONING";
        eventsHint = "";
        lastError = "";
        if (durMs > 0) posMs = durMs;
        if (!chain.chainSession) {
            CastNextChainPolicy.start(chain, pageUrl, sourceUrl);
        } else {
            CastNextChainPolicy.markResolving(chain);
        }
        notifyNotice(chain.message);
        notifyState();
        updateNotification(true);
        final String clue = nextClueUrl;
        final String ref = nextClueReferer;
        final String ua = nextClueUa;
        final String cookie = nextClueCookie;
        final String current = sourceUrl;
        final String pageBase = pageUrl;
        cancelBackgroundNextTimer();
        final int timeoutGen = g;
        backgroundNextRunnable = () -> {
            if (active && gen == timeoutGen && backgroundNextGen == timeoutGen && backgroundNextActive) {
                Log.i(TAG, "background next timeout gen=" + timeoutGen);
                backgroundNextActive = false;
                backgroundNextGen = 0;
                backgroundNextRunnable = null;
                finishBackgroundNext("解析下一集超时（10 秒），未能自动连播");
            }
        };
        main.postDelayed(backgroundNextRunnable, CastNextChainPolicy.RESOLVE_TIMEOUT_MS);
        exec.execute(() -> {
            String body = "";
            String nextAbs = "";
            String err = "";
            String effCookie = cookie == null ? "" : cookie;
            try {
                nextAbs = CastNextResolver.resolveRelative(pageBase, clue);
                if (nextAbs.isEmpty() || CastNextResolver.sameEpisode(nextAbs, current)) {
                    err = "no-next";
                } else {
                    if (effCookie.isEmpty()) {
                        try {
                            String c = CookieManager.getInstance().getCookie(nextAbs);
                            if (c != null) effCookie = c;
                        } catch (Throwable ignored) {}
                    }
                    body = fetchNextPage(nextAbs, ua, ref, effCookie);
                }
            } catch (Throwable t) {
                err = t.getClass().getSimpleName() + ": " + t.getMessage();
            }
            final String fBody = body, fNext = nextAbs, fErr = err, fCookie = effCookie;
            main.post(() -> onBackgroundNextFetched(g, fBody, fNext, fErr, ua, ref, fCookie));
        });
    }

    private void onBackgroundNextFetched(int g, String body, String nextAbs, String err,
                                         String ua, String ref, String cookie) {
        if (!active || g != backgroundNextGen || !backgroundNextActive) return;
        cancelBackgroundNextTimer();
        if (err != null && !err.isEmpty()) {
            String detail = "no-next".equals(err)
                    ? "已是最后一集或没有下一集"
                    : CastNextChainPolicy.classifyFetchFailure(err);
            finishBackgroundNext(detail);
            return;
        }
        CastNextResolver.Result res = CastNextResolver.parse(body, nextAbs, sourceUrl, ua, ref, cookie);
        if (!res.isOk()) {
            String detail = CastNextChainPolicy.classifyParseFailure(res.reason);
            if ("parser-only".equals(res.reason) || "no-next".equals(res.reason)) {
                detail = BACKGROUND_NEXT_PARSER_REASON;
            }
            finishBackgroundNext(detail);
            return;
        }
        CastNextChainPolicy.Check chk = CastNextChainPolicy.checkCandidate(chain, nextAbs, res.mediaUrl);
        if (!chk.allowed) {
            finishBackgroundNext(chk.reason);
            return;
        }
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = res.mediaUrl;
        // 3.5.154：当前集页面是被抓取的 nextAbs（不是再下一集页面），再下一集线索单独挂载。
        info.pageUrl = nextAbs;
        String oldTitle = title == null ? "" : title;
        info.title = CastNextChainPolicy.composeEpisodeTitle(res.title, res.episode, oldTitle);
        continueBackgroundMedia(g, info, res);
    }

    private void finishBackgroundNext(String reason) {
        cancelBackgroundNextTimer();
        backgroundNextActive = false;
        backgroundNextGen = 0;
        autoNextWaiting = false;
        autoNextActive = false;
        String stopReason = CastNextChainPolicy.recordFailure(chain, reason);
        notifyNotice(stopReason);
        Log.i(TAG, "background next stopped: " + stopReason);
        endSession("completed", stopReason);
    }

    private void continueBackgroundMedia(int g, DlnaSender.MediaInfo info, CastNextResolver.Result parsed) {
        if (!active || device == null || info == null || info.url == null || info.url.isEmpty()) {
            finishBackgroundNext("离开播放页，下一集需页面解析，未能自动连播");
            return;
        }
        // 上一集正常记 completed；为新一集重置历史口径，新一集结束时再落一条。
        recordHistoryOnce("completed", "上一集已播完，后台续投下一集");
        historyRecorded = false;
        final String pgCopy = info.pageUrl == null || info.pageUrl.isEmpty() ? pageUrl : info.pageUrl;
        // 3.5.159：后台连续自动连播每集轮换历史会话 id/页面/起始时间，避免 completed 记录互相覆盖、
        // 以及收尾时把整条链错记成最初一集（真机 EP2→EP3→EP4 复测发现）。
        histId = CastHistoryStore.newId("lanportal".equals(histSource) ? "lp" : "mm");
        histPageUrl = pgCopy;
        histStartAt = System.currentTimeMillis();
        histTitle = info.title;
        histKind = "video";
        lastProgressSaveAt = 0;
        lastProgressSavePos = 0;
        final String uaCopy = userAgent;
        currentInfo = info;
        sourceUrl = info.url;
        title = info.title == null || info.title.trim().isEmpty() ? title : info.title;
        pageUrl = pgCopy;
        autoNextWaiting = false;
        autoNextActive = true;
        backgroundNextActive = false;
        backgroundNextGen = 0;
        cancelBackgroundNextTimer();
        cancelAutoNextTimeout();
        cancelPolling();
        stopEvents();
        // 3.5.154：旧集代理 token 立即失效，新集重建会话，避免旧 token/会话泄漏或串流。
        if (session != null) {
            try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
        }
        session = null;
        posMs = 0;
        durMs = Math.max(0, info.durationMs);
        state = "TRANSITIONING";
        pageHasNext = false;
        seenActive = false;
        pollFailures = 0;
        eventsHint = "";
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        startWall = System.currentTimeMillis();
        lastError = "";
        // 3.5.154：记录本集成功切换，并挂载再下一集完整线索（URL/Referer/UA/Cookie/标题/集数）。
        CastNextChainPolicy.recordSuccess(chain, pgCopy, info.url,
                parsed == null ? "" : parsed.title, parsed == null ? "" : parsed.episode);
        CastNextChainPolicy.applyNextClue(chain, parsed == null ? null : parsed.nextClue);
        if (parsed != null && parsed.nextClue != null && parsed.nextClue.hasPage()) {
            nextClueUrl = parsed.nextClue.pageUrl;
            nextClueReferer = parsed.nextClue.referer;
            nextClueUa = parsed.nextClue.ua;
            nextClueCookie = parsed.nextClue.cookie;
        } else {
            nextClueUrl = "";
            nextClueReferer = "";
            nextClueUa = "";
            nextClueCookie = "";
        }
        final DlnaSender.Device dev = device;
        CastMediaProxy.SessionInfo newSess;
        try {
            String lanIp = DlnaSender.pickLanIp();
            if (proxy.port() <= 0) proxy.start();
            newSess = proxy.createSession(info, lanIp, uaCopy, pgCopy);
        } catch (Throwable e) {
            finishBackgroundNext("创建媒体代理失败，未能自动连播下一集");
            return;
        }
        session = newSess;
        Log.i(TAG, "background next continue gen=" + g + " title=" + title
                + " chainCount=" + chain.consecutiveCount + " clue=" + nextClueUrl);
        notifyState();
        updateNotification(true);
        final String castTitle = title;
        final DlnaSender.MediaInfo proxyInfo = proxyCastInfo(newSess, castTitle);
        try {
            exec.execute(() -> {
                try { DlnaSender.stop(dev); } catch (Throwable ignored) {}
                main.post(() -> {
                    if (g != gen || !active) return;
                    // 3.5.154：自动连播切集携带 X-AgentOS-AutoNext: 1，接收端保留历史/音量静音/音轨字幕偏好。
                    DlnaSender.cast(dev, proxyInfo, 0, true, out -> main.post(() -> {
                        if (g != gen || !active) return;
                        if (!out.ok) {
                            finishBackgroundNext("接收端投递失败，未能自动连播下一集");
                            return;
                        }
                        state = "PLAYING";
                        startWall = System.currentTimeMillis();
                        seenActive = true;
                        lastError = "";
                        saveLastDevice(dev);
                        updateNotification(true);
                        notifyState();
                        attachEvents(g);
                        startPolling(g);
                    }));
                });
            });
        } catch (Throwable e) {
            finishBackgroundNext("后台续投异常，未能自动连播下一集");
        }
    }

    private String fetchNextPage(String url, String ua, String referer) throws IOException {
        return fetchNextPage(url, ua, referer, "");
    }

    private String fetchNextPage(String url, String ua, String referer, String cookie) throws IOException {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL u = new java.net.URL(url);
            conn = (java.net.HttpURLConnection) u.openConnection();
            conn.setConnectTimeout((int) BACKGROUND_FETCH_TIMEOUT_MS);
            conn.setReadTimeout((int) BACKGROUND_FETCH_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            // 3.5.159：maccms 本机站点启用 HTTPS（自签 CA，127.0.0.1:8444）时，WebView 能打开但
            // HttpURLConnection 默认校验证书会握手失败，导致离开播放页后台纯 HTTP 解析报网络异常。
            // 仅对本机回环 HTTPS 放行自签证书，外部站点保持系统默认校验。
            if (conn instanceof javax.net.ssl.HttpsURLConnection) {
                String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
                boolean loopback = "127.0.0.1".equals(host) || "localhost".equals(host)
                        || "::1".equals(host) || "[::1]".equals(host);
                if (loopback) {
                    try {
                        javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLS");
                        sc.init(null, new javax.net.ssl.TrustManager[]{new javax.net.ssl.X509TrustManager() {
                            @Override public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                                return new java.security.cert.X509Certificate[0];
                            }
                            @Override public void checkClientTrusted(java.security.cert.X509Certificate[] c, String a) {}
                            @Override public void checkServerTrusted(java.security.cert.X509Certificate[] c, String a) {}
                        }}, new java.security.SecureRandom());
                        javax.net.ssl.HttpsURLConnection hc = (javax.net.ssl.HttpsURLConnection) conn;
                        hc.setSSLSocketFactory(sc.getSocketFactory());
                        hc.setHostnameVerifier((h, session) -> true);
                    } catch (Throwable ignored) {}
                }
            }
            if (ua != null && !ua.isEmpty()) conn.setRequestProperty("User-Agent", ua);
            if (referer != null && !referer.isEmpty()) conn.setRequestProperty("Referer", referer);
            try {
                String ck = cookie == null ? "" : cookie;
                if (ck.isEmpty()) {
                    String c = CookieManager.getInstance().getCookie(url);
                    if (c != null) ck = c;
                }
                if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
            } catch (Throwable ignored) {}
            int code = conn.getResponseCode();
            if (code < 200 || code >= 400) throw new IOException("HTTP " + code);
            InputStream in = code >= 300 ? conn.getErrorStream() : conn.getInputStream();
            if (in == null) throw new IOException("无响应内容");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString(StandardCharsets.UTF_8.name());
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    // ------------------------------------------------------------------
    // Controls (main thread entry points)
    // ------------------------------------------------------------------

    void togglePause() {
        if (!active || device == null) return;
        final int g = gen;
        final DlnaSender.Device d = device;
        final boolean doPause = !"PAUSED_PLAYBACK".equals(upper(state));
        try {
            exec.execute(() -> {
                DlnaSender.Result r = doPause ? DlnaSender.pause(d) : DlnaSender.play(d);
                main.post(() -> {
                    if (!active || g != gen) return;
                    if (r.ok) {
                        state = doPause ? "PAUSED_PLAYBACK" : "PLAYING";
                        seenActive = true;
                        lastError = "";
                        notifyState();
                        updateNotification(true);
                    } else {
                        String msg = failureNotice((doPause ? "暂停失败：" : "继续失败：") + safe(r.error));
                        lastError = msg;
                        notifyNotice(msg);
                        notifyState();
                    }
                });
            });
        } catch (Throwable ignored) {
        }
    }

    /** 3.5.175：屏蔽类失败统一输出完整中文引导，其他失败保持原有文案。 */
    private static String failureNotice(String msg) {
        if (CastFailureHintPolicy.TYPE_BLOCKED.equals(CastFailureHintPolicy.classifyReason(msg))) {
            return CastFailureHintPolicy.title(msg);
        }
        return msg;
    }

    /** 3.5.140：全局迷你控制条「下一集」复用现有通知栏下一集链路。 */
    void requestManualNext() {
        handleNotificationNext();
    }

    /** 3.5.149：mark pending seek（主线程调用），返回请求代数用于丢弃过期响应。 */
    private int beginSeekState(long target) {
        seekOldPos = Math.max(0, posMs);
        seekReqCounter++;
        seekPending = true;
        seekPendingTarget = target;
        seekPendingSince = System.currentTimeMillis();
        seekError = "";
        posGuardUntil = 0;
        posGuardMs = 0;
        posMs = target;
        return seekReqCounter;
    }

    private void failSeekState(int reqId, long oldPos, String rawErr, boolean image) {
        seekPending = false;
        seekPendingTarget = -1;
        seekPendingSince = 0;
        posGuardUntil = 0;
        posGuardMs = 0;
        posMs = Math.max(0, oldPos);
        seekError = CastSeekPolicy.classifyError(rawErr, image);
    }

    void seekTo(long ms) {
        if (!active || device == null) return;
        if (directImageMode()) {
            seekError = CastSeekPolicy.classifyError("", true);
            notifyNotice(seekError);
            notifyState();
            return;
        }
        if (durMs <= 0) {
            seekError = "未知总时长，暂不支持调整进度";
            notifyState();
            return;
        }
        final int g = gen;
        final DlnaSender.Device d = device;
        final long target = CastSeekPolicy.clampTarget(ms, durMs);
        final long oldPos = Math.max(0, posMs);
        final int reqId = beginSeekState(target);
        try {
            exec.execute(() -> {
                DlnaSender.Result r;
                try { r = DlnaSender.seek(d, target); }
                catch (Throwable e) { r = DlnaSender.Result.fail(e.getMessage()); }
                final DlnaSender.Result fr = r;
                main.post(() -> {
                    if (!active || g != gen || reqId != seekReqCounter) return;
                    if (fr != null && fr.ok) {
                        seekError = "";
                        posMs = target;
                        notifyState();
                        updateNotification(true);
                    } else {
                        String raw = fr == null ? "" : safe(fr.error);
                        failSeekState(reqId, oldPos, raw, false);
                        String msg = seekError + "，已回到原位置";
                        notifyNotice(msg);
                        notifyState();
                    }
                });
            });
        } catch (Throwable e) {
            failSeekState(reqId, oldPos, safe(e.getMessage()), false);
            notifyState();
        }
    }

    void adjustVolume(final int delta) {
        if (!active || device == null) return;
        final int g = gen;
        final DlnaSender.Device d = device;
        final int localCur = volumeKnown ? volume : -1;
        volumeOpAt = System.currentTimeMillis();
        try {
            exec.execute(() -> {
                if (d.rcControlUrl == null || d.rcControlUrl.isEmpty()) {
                    final String ce = CastVolumePolicy.classifyError("", false);
                    main.post(() -> {
                        if (!active || g != gen) return;
                        volumeError = ce;
                        volumeUnsupported = true;
                        notifyState();
                        notifyNotice(ce);
                    });
                    return;
                }
                DlnaSender.Result gv;
                try { gv = DlnaSender.getVolume(d); } catch (Throwable e) { gv = DlnaSender.Result.fail(e.getMessage()); }
                if (!gv.ok) {
                    final String ce = CastVolumePolicy.classifyError(safe(gv.error), true);
                    final boolean old = CastVolumePolicy.isOldReceiverError(safe(gv.error));
                    main.post(() -> {
                        if (!active || g != gen) return;
                        volumeError = ce;
                        if (old) volumeUnsupported = true;
                        notifyState();
                        notifyNotice(ce);
                    });
                    return;
                }
                int cur = parseCurrentVolume(gv.body);
                if (cur < 0 && localCur >= 0) cur = localCur;
                if (cur < 0) {
                    final String why = "读取电视音量失败：设备未返回当前音量，无法加减";
                    main.post(() -> {
                        if (!active || g != gen) return;
                        volumeError = why;
                        notifyState();
                        notifyNotice(why);
                    });
                    return;
                }
                int target = CastVolumePolicy.stepVolume(cur, delta);
                if (target == cur) {
                    final String edge = delta < 0 ? "已是最低音量（0）" : "已是最高音量（100）";
                    main.post(() -> {
                        if (!active || g != gen) return;
                        volumeError = "";
                        notifyState();
                        notifyNotice(edge);
                    });
                    return;
                }
                DlnaSender.Result sv;
                try { sv = DlnaSender.setVolume(d, target); } catch (Throwable e) { sv = DlnaSender.Result.fail(e.getMessage()); }
                int muteAfter = -1;
                if (sv.ok) {
                    try {
                        DlnaSender.Result gm = DlnaSender.getMute(d);
                        if (gm != null && gm.ok) muteAfter = CastVolumePolicy.parseCurrentMute(gm.body);
                    } catch (Throwable ignored) {
                    }
                }
                final int tv = target;
                final int fm = muteAfter;
                final DlnaSender.Result fsv = sv;
                main.post(() -> {
                    if (!active || g != gen) return;
                    if (fsv.ok) {
                        volume = tv;
                        volumeKnown = true;
                        volumeError = "";
                        volumeUnsupported = false;
                        lastVolumeSyncAt = System.currentTimeMillis();
                        if (fm >= 0) muted = fm == 1;
                        notifyState();
                        notifyNotice("电视音量 " + tv);
                    } else {
                        String msg = CastVolumePolicy.classifyError(safe(fsv.error), true);
                        volumeError = msg;
                        if (CastVolumePolicy.isOldReceiverError(safe(fsv.error))) volumeUnsupported = true;
                        notifyNotice(msg);
                        notifyState();
                    }
                });
            });
        } catch (Throwable ignored) {
        }
    }

    void toggleMute() {
        if (!active || device == null) return;
        final int g = gen;
        final DlnaSender.Device d = device;
        final boolean target = !muted;
        volumeOpAt = System.currentTimeMillis();
        try {
            exec.execute(() -> {
                if (d.rcControlUrl == null || d.rcControlUrl.isEmpty()) {
                    final String ce = CastVolumePolicy.classifyError("", false);
                    main.post(() -> {
                        if (!active || g != gen) return;
                        volumeError = ce;
                        volumeUnsupported = true;
                        notifyState();
                        notifyNotice(ce);
                    });
                    return;
                }
                DlnaSender.Result r;
                try { r = DlnaSender.setMute(d, target); } catch (Throwable e) { r = DlnaSender.Result.fail(e.getMessage()); }
                final DlnaSender.Result fr = r;
                main.post(() -> {
                    if (!active || g != gen) return;
                    if (fr.ok) {
                        muted = target;
                        volumeError = "";
                        volumeUnsupported = false;
                        lastVolumeSyncAt = System.currentTimeMillis();
                        notifyState();
                        updateNotification(true);
                        notifyNotice(muted ? "已静音" : "已取消静音");
                    } else {
                        String msg = CastVolumePolicy.classifyError(safe(fr.error), true);
                        volumeError = msg;
                        if (CastVolumePolicy.isOldReceiverError(safe(fr.error))) volumeUnsupported = true;
                        notifyNotice(msg);
                        notifyState();
                    }
                });
            });
        } catch (Throwable ignored) {
        }
    }

    /** 3.5.119：LanPortal 同步控制（pause/resume/toggle/seek/volume/mute），仅直连共享文件会话。 */
    ControlOutcome controlForBridge(final String action, final boolean hasPos, final long posArg,
                                    final int volumeSet, final int volumeDelta, final int muteTarget) {
        final ControlOutcome out = new ControlOutcome();
        final CountDownLatch latch = new CountDownLatch(1);
        Runnable dispatch = () -> {
            if (!active || device == null || !directMode || !LanCastBridge.PAGE_URL.equals(pageUrl)) {
                out.error = "当前投屏会话不属于内网共享文件投屏，无法控制";
                latch.countDown();
                return;
            }
            final int g = gen;
            final DlnaSender.Device d = device;
            final boolean isImage = directImageMode();
            final String act = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
            if ("pause".equals(act) || "resume".equals(act) || "toggle".equals(act)) {
                if (isImage) { out.error = "图片投屏不支持暂停/继续"; latch.countDown(); return; }
                final boolean doPause = "pause".equals(act)
                        || ("toggle".equals(act) && !"PAUSED_PLAYBACK".equals(upper(state)));
                try {
                    exec.execute(() -> {
                        DlnaSender.Result r;
                        try { r = doPause ? DlnaSender.pause(d) : DlnaSender.play(d); }
                        catch (Throwable e) { r = DlnaSender.Result.fail(e.getMessage()); }
                        final DlnaSender.Result fr = r;
                        main.post(() -> {
                            try {
                                if (!active || gen != g) { out.error = "投屏会话已结束"; return; }
                                if (fr.ok) {
                                    state = doPause ? "PAUSED_PLAYBACK" : "PLAYING";
                                    seenActive = true;
                                    lastError = "";
                                    notifyState();
                                    updateNotification(true);
                                    out.ok = true;
                                    out.message = doPause ? "已暂停" : "继续播放";
                                } else {
                                    String msg = failureNotice((doPause ? "暂停失败：" : "继续失败：") + safe(fr.error));
                                    lastError = msg;
                                    notifyNotice(msg);
                                    notifyState();
                                    out.error = msg;
                                }
                            } finally { latch.countDown(); }
                        });
                    });
                } catch (Throwable e) {
                    out.error = failureNotice((doPause ? "暂停失败：" : "继续失败：") + safe(e.getMessage()));
                    latch.countDown();
                }
                return;
            }
            if ("seek".equals(act)) {
                if (isImage) { out.error = CastSeekPolicy.classifyError("", true); latch.countDown(); return; }
                if (!hasPos) { out.error = "缺少进度参数 posMs"; latch.countDown(); return; }
                if (durMs <= 0) { out.error = "未知总时长，暂不支持调整进度"; latch.countDown(); return; }
                final long target = CastSeekPolicy.clampTarget(posArg, durMs);
                final long oldPos = Math.max(0, posMs);
                final int reqId = beginSeekState(target);
                try {
                    exec.execute(() -> {
                        DlnaSender.Result r;
                        try { r = DlnaSender.seek(d, target); }
                        catch (Throwable e) { r = DlnaSender.Result.fail(e.getMessage()); }
                        final DlnaSender.Result fr = r;
                        main.post(() -> {
                            try {
                                if (!active || gen != g) { out.error = "投屏会话已结束"; return; }
                                if (reqId != seekReqCounter) { out.error = "进度调整已被新的操作取代"; return; }
                                if (fr != null && fr.ok) {
                                    seekError = "";
                                    posMs = target;
                                    notifyState();
                                    updateNotification(true);
                                    out.ok = true;
                                    out.message = "已跳转到 " + CastSeekPolicy.formatShort(target) + "，等待接收端确认…";
                                } else {
                                    String raw = fr == null ? "" : safe(fr.error);
                                    failSeekState(reqId, oldPos, raw, false);
                                    String msg = seekError + "，已回到原位置";
                                    notifyNotice(msg);
                                    notifyState();
                                    out.error = msg;
                                }
                            } finally { latch.countDown(); }
                        });
                    });
                } catch (Throwable e) {
                    failSeekState(reqId, oldPos, safe(e.getMessage()), false);
                    out.error = seekError + "，已回到原位置";
                    notifyState();
                    latch.countDown();
                }
                return;
            }
            if ("volume".equals(act)) {
                if (isImage) { out.error = "图片投屏不支持远程音量控制"; latch.countDown(); return; }
                if (d.rcControlUrl == null || d.rcControlUrl.isEmpty()) {
                    out.error = CastVolumePolicy.classifyError("", false);
                    latch.countDown();
                    return;
                }
                volumeOpAt = System.currentTimeMillis();
                try {
                    exec.execute(() -> {
                        int targetVol = -1;
                        DlnaSender.Result r;
                        String okMsg;
                        int muteAfter = -1;
                        final int localCur = volumeKnown ? volume : -1;
                        try {
                            if (volumeSet >= 0) {
                                targetVol = CastVolumePolicy.clamp(volumeSet);
                                r = DlnaSender.setVolume(d, targetVol);
                                okMsg = "电视音量 " + targetVol;
                                if (r != null && r.ok) {
                                    try {
                                        DlnaSender.Result gm = DlnaSender.getMute(d);
                                        if (gm != null && gm.ok) muteAfter = CastVolumePolicy.parseCurrentMute(gm.body);
                                    } catch (Throwable ignored) {
                                    }
                                }
                            } else {
                                DlnaSender.Result gv = DlnaSender.getVolume(d);
                                if (!gv.ok) {
                                    r = gv;
                                    okMsg = CastVolumePolicy.classifyError(safe(gv.error), true);
                                } else {
                                    int cur = parseCurrentVolume(gv.body);
                                    if (cur < 0 && localCur >= 0) cur = localCur;
                                    if (cur < 0) {
                                        r = DlnaSender.Result.fail("读取电视音量失败：设备未返回当前音量");
                                        okMsg = "读取电视音量失败：设备未返回当前音量";
                                    } else if (volumeDelta != 0) {
                                        targetVol = CastVolumePolicy.stepVolume(cur, volumeDelta);
                                        if (targetVol == cur) {
                                            /* 3.5.133：已到最低/最高边界，不再发冗余请求，避免越界与卡死 */
                                            r = new DlnaSender.Result();
                                            r.ok = true;
                                            okMsg = volumeDelta < 0 ? "已是最低音量（0）" : "已是最高音量（100）";
                                        } else {
                                            r = DlnaSender.setVolume(d, targetVol);
                                            okMsg = "电视音量 " + targetVol;
                                        }
                                    } else {
                                        r = gv;
                                        targetVol = cur;
                                        try {
                                            DlnaSender.Result gm = DlnaSender.getMute(d);
                                            if (gm != null && gm.ok) muteAfter = CastVolumePolicy.parseCurrentMute(gm.body);
                                        } catch (Throwable ignored) {
                                        }
                                        okMsg = "当前电视音量 " + cur;
                                    }
                                }
                            }
                        } catch (Throwable e) {
                            r = DlnaSender.Result.fail(e.getMessage());
                            okMsg = CastVolumePolicy.classifyError(safe(e.getMessage()), true);
                        }
                        final DlnaSender.Result fr = r;
                        final int fv = targetVol;
                        final int fm = muteAfter;
                        final String fmMsg = okMsg;
                        main.post(() -> {
                            try {
                                if (!active || gen != g) { out.error = "投屏会话已结束"; return; }
                                if (fr != null && fr.ok) {
                                    if (fv >= 0) {
                                        volume = fv;
                                        volumeKnown = true;
                                    }
                                    if (fm >= 0) muted = fm == 1;
                                    volumeError = "";
                                    volumeUnsupported = false;
                                    lastVolumeSyncAt = System.currentTimeMillis();
                                    notifyState();
                                    out.ok = true;
                                    out.message = fmMsg;
                                } else {
                                    String raw = fr == null ? "" : safe(fr.error);
                                    String msg = CastVolumePolicy.classifyError(raw, true);
                                    volumeError = msg;
                                    if (CastVolumePolicy.isOldReceiverError(raw)) volumeUnsupported = true;
                                    if (fv < 0 && fmMsg != null && !fmMsg.isEmpty()) msg = fmMsg;
                                    notifyNotice(msg);
                                    notifyState();
                                    out.error = msg;
                                }
                            } finally { latch.countDown(); }
                        });
                    });
                } catch (Throwable e) {
                    out.error = CastVolumePolicy.classifyError(safe(e.getMessage()), true);
                    latch.countDown();
                }
                return;
            }
            if ("mute".equals(act)) {
                if (isImage) { out.error = "图片投屏不支持静音控制"; latch.countDown(); return; }
                if (d.rcControlUrl == null || d.rcControlUrl.isEmpty()) {
                    out.error = CastVolumePolicy.classifyError("", false);
                    latch.countDown();
                    return;
                }
                final boolean target = muteTarget >= 0 ? muteTarget == 1 : !muted;
                volumeOpAt = System.currentTimeMillis();
                try {
                    exec.execute(() -> {
                        DlnaSender.Result r;
                        try { r = DlnaSender.setMute(d, target); }
                        catch (Throwable e) { r = DlnaSender.Result.fail(e.getMessage()); }
                        final DlnaSender.Result fr = r;
                        main.post(() -> {
                            try {
                                if (!active || gen != g) { out.error = "投屏会话已结束"; return; }
                                if (fr != null && fr.ok) {
                                    muted = target;
                                    volumeError = "";
                                    volumeUnsupported = false;
                                    lastVolumeSyncAt = System.currentTimeMillis();
                                    notifyState();
                                    updateNotification(true);
                                    out.ok = true;
                                    out.message = target ? "已静音" : "已取消静音";
                                } else {
                                    String raw = fr == null ? "" : safe(fr.error);
                                    String msg = CastVolumePolicy.classifyError(raw, true);
                                    volumeError = msg;
                                    if (CastVolumePolicy.isOldReceiverError(raw)) volumeUnsupported = true;
                                    notifyNotice(msg);
                                    notifyState();
                                    out.error = msg;
                                }
                            } finally { latch.countDown(); }
                        });
                    });
                } catch (Throwable e) {
                    out.error = CastVolumePolicy.classifyError(safe(e.getMessage()), true);
                    latch.countDown();
                }
                return;
            }
            out.error = "不支持的控制动作：" + act;
            latch.countDown();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            // HTTP 请求在线程池执行；万一主线程调用，避免阻塞主线程等待自身结果
            dispatch.run();
            if (!out.ok && out.error.isEmpty()) out.error = "控制请求超时，请稍后重试";
            return out;
        }
        main.post(dispatch);
        boolean done;
        try {
            done = latch.await(15000, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            done = false;
        }
        if (!done) {
            out.ok = false;
            out.error = "控制请求超时，请稍后重试";
        } else if (!out.ok && (out.error == null || out.error.isEmpty())) {
            out.error = "控制失败，请稍后重试";
        }
        return out;
    }

    private static int parseCurrentVolume(String body) {
        return CastVolumePolicy.parseCurrentVolume(body);
    }

    private void resetSeekState() {
        seekPending = false;
        seekPendingTarget = -1;
        seekPendingSince = 0;
        seekReqCounter++;
        seekOldPos = 0;
        seekError = "";
        posGuardUntil = 0;
        posGuardMs = 0;
    }

    private void resetVolumeState() {
        muted = false;
        volume = -1;
        volumeKnown = false;
        volumeUnsupported = false;
        volumeError = "";
        lastVolumeSyncAt = 0;
        volumeOpAt = 0;
    }

    private boolean directImageMode() {
        return directMode && directMime != null
                && directMime.toLowerCase(Locale.ROOT).startsWith("image/");
    }

    /**
     * 3.5.148：从接收端 RenderingControl 读取真实音量/静音（仅 SOAP，不读取本机媒体音量）。
     * 用于新投屏、断线重连恢复、轮询周期同步；失败仅记录中文降级提示，不影响播放主链路。
     */
    private void refreshVolumeAsync(final int g, final DlnaSender.Device d) {
        if (d == null) return;
        final boolean hasRc = d.rcControlUrl != null && !d.rcControlUrl.isEmpty();
        if (!hasRc) {
            volumeUnsupported = true;
            volumeKnown = false;
            volume = -1;
            volumeError = CastVolumePolicy.classifyError("", false);
            notifyState();
            return;
        }
        final long startedAt = System.currentTimeMillis();
        lastVolumeSyncAt = startedAt;
        try {
            exec.execute(() -> {
                DlnaSender.Result gv;
                try { gv = DlnaSender.getVolume(d); } catch (Throwable e) { gv = DlnaSender.Result.fail(e.getMessage()); }
                final int fv = (gv != null && gv.ok) ? CastVolumePolicy.parseCurrentVolume(gv.body) : -1;
                int mv = -1;
                if (gv != null && gv.ok) {
                    try {
                        DlnaSender.Result gm = DlnaSender.getMute(d);
                        if (gm != null && gm.ok) mv = CastVolumePolicy.parseCurrentMute(gm.body);
                    } catch (Throwable ignored) {
                    }
                }
                final int fm = mv;
                final boolean ok = gv != null && gv.ok && fv >= 0;
                final String rawErr = gv == null ? "" : (gv.ok ? "" : safe(gv.error));
                main.post(() -> {
                    if (!active || gen != g) return;
                    if (!CastVolumePolicy.shouldApplySync(startedAt, volumeOpAt)) return;
                    boolean changed = false;
                    if (ok) {
                        if (!volumeKnown || volume != fv) changed = true;
                        volume = fv;
                        volumeKnown = true;
                        volumeUnsupported = false;
                        if (!(volumeError == null || volumeError.isEmpty())) {
                            volumeError = "";
                            changed = true;
                        }
                        if (fm >= 0) {
                            boolean nm = fm == 1;
                            if (muted != nm) {
                                muted = nm;
                                changed = true;
                            }
                        }
                        if (changed) notifyState();
                    } else {
                        String ce = CastVolumePolicy.classifyError(rawErr, true);
                        boolean old = CastVolumePolicy.isOldReceiverError(rawErr);
                        // 3.5.164：接收端短暂不可达/超时不代表原音量状态失效；保留最后一次已知音量/静音，
                        // 供断线重连与中断续播把真实音量同步到新接收端（若从未读到则仍为未知 -1）。
                        if (!ce.equals(volumeError) || volumeUnsupported != old) {
                            volumeError = ce;
                            volumeUnsupported = old;
                            changed = true;
                        }
                        if (changed) notifyState();
                    }
                });
            });
        } catch (Throwable ignored) {
        }
    }

    void switchDevice(final DlnaSender.Device newDev) {
        if (!active || device == null || newDev == null) return;
        if (directMode) {
            notifyNotice("共享文件投屏不支持在面板切换设备，请在预览页重新投屏");
            return;
        }
        if (sameDevice(device, newDev)) {
            notifyNotice("当前已投屏到该设备");
            return;
        }
        final DlnaSender.Device oldDev = device;
        final DlnaSender.MediaInfo info = newInfoForSwitch(sourceUrl, currentInfo == null ? "" : currentInfo.kind,
                title, pageUrl, posMs, durMs);
        final String uaCopy = userAgent;
        final String pgCopy = pageUrl;
        final long startPos = Math.max(0, posMs);
        final int g = ++gen;
        cancelPolling();
        stopEvents();
        if (session != null) {
            try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
        }
        device = newDev;
        session = null;
        state = "TRANSITIONING";
        resetVolumeState();
        resetSeekState();
        autoNextWaiting = false;
        autoNextActive = false;
        autoNextRequestGen = 0;
        pendingAutoNextGen = 0;
        cancelAutoNextTimeout();
        seenActive = false;
        pollFailures = 0;
        eventsHint = "";
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        startWall = System.currentTimeMillis();
        lastError = "";
        CastMediaProxy.SessionInfo newSess;
        try {
            String lanIp = DlnaSender.pickLanIp();
            if (proxy.port() <= 0) proxy.start();
            newSess = proxy.createSession(info, lanIp, uaCopy, pgCopy);
        } catch (Throwable e) {
            fail("切换设备失败：" + safe(e.getMessage()));
            return;
        }
        session = newSess;
        Log.i(TAG, "switchDevice gen=" + g + " -> " + newDev.displayName());
        notifyState();
        updateNotification(true);
        final DlnaSender.MediaInfo proxyInfo = proxyCastInfo(newSess, title);
        try {
            exec.execute(() -> {
                try { DlnaSender.stop(oldDev); } catch (Throwable ignored) {}
                main.post(() -> {
                    if (g != gen || !active) return;
                    DlnaSender.cast(newDev, proxyInfo, startPos, out -> main.post(() -> {
                        if (g != gen || !active) return;
                        if (!out.ok) {
                            fail("接收端投递失败：" + (out.error == null ? "接收端未响应" : out.error));
                            return;
                        }
                        state = "PLAYING";
                        startWall = System.currentTimeMillis();
                        seenActive = true;
                        lastError = "";
                        saveLastDevice(newDev);
                        updateNotification(true);
                        notifyState();
                        if (!out.seekOk) notifyNotice("已切到新设备，但起始进度未能同步");
                        attachEvents(g);
                        startPolling(g);
                        refreshVolumeAsync(g, newDev);
                    }));
                });
            });
        } catch (Throwable e) {
            fail("切换设备失败：" + safe(e.getMessage()));
        }
    }

    void switchMedia(final DlnaSender.MediaInfo info) {
        switchMedia(info, false);
    }

    private void switchMedia(final DlnaSender.MediaInfo info, final boolean autoNext) {
        if (!active || device == null || info == null || info.url == null || info.url.isEmpty()) {
            if (autoNext && autoNextWaiting) {
                autoNextFailed("获取下一集失败：片源信息为空，已停止投屏并回到本地播放");
            }
            return;
        }
        if (directMode) {
            Log.i(TAG, "switchMedia ignored in direct lanportal mode autoNext=" + autoNext);
            if (autoNext && autoNextWaiting) {
                autoNextFailed("共享文件投屏不支持自动连播，已停止投屏");
            }
            return;
        }
        final DlnaSender.Device dev = device;
        final String uaCopy = userAgent;
        String pg = pageUrl;
        if (info.pageUrl != null && !info.pageUrl.isEmpty()) pg = info.pageUrl;
        final String pgCopy = pg;
        autoNextWaiting = false;
        cancelAutoNextTimeout();
        autoNextActive = autoNext;
        currentInfo = info;
        sourceUrl = info.url;
        title = info.title == null || info.title.trim().isEmpty()
                ? (title == null ? "AgentOS 投屏" : title) : info.title;
        pageUrl = pgCopy;
        final int g = ++gen;
        cancelPolling();
        stopEvents();
        if (session != null) {
            try { proxy.stopSession(session.sessionId); } catch (Throwable ignored) {}
        }
        session = null;
        posMs = 0;
        durMs = Math.max(0, info.durationMs);
        state = "TRANSITIONING";
        // 3.5.117：新一集页面下一集可用性由 SiteView 重新查询后再显示通知栏「下一集」
        pageHasNext = false;
        seenActive = false;
        pollFailures = 0;
        eventsHint = "";
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        startWall = System.currentTimeMillis();
        lastError = "";
        CastMediaProxy.SessionInfo newSess;
        try {
            String lanIp = DlnaSender.pickLanIp();
            if (proxy.port() <= 0) proxy.start();
            newSess = proxy.createSession(info, lanIp, uaCopy, pgCopy);
        } catch (Throwable e) {
            fail("切换剧集失败：" + safe(e.getMessage()));
            return;
        }
        session = newSess;
        Log.i(TAG, "switchMedia gen=" + g + " title=" + title + (autoNext ? " autoNext=true" : ""));
        notifyState();
        updateNotification(true);
        final String castTitle = title;
        final DlnaSender.MediaInfo proxyInfo = proxyCastInfo(newSess, castTitle);
        try {
            exec.execute(() -> {
                try { DlnaSender.stop(dev); } catch (Throwable ignored) {}
                main.post(() -> {
                    if (g != gen || !active) return;
                    DlnaSender.cast(dev, proxyInfo, 0, autoNext, out -> main.post(() -> {
                        if (g != gen || !active) return;
                        if (!out.ok) {
                            fail("接收端投递失败：" + (out.error == null ? "接收端未响应" : out.error));
                            return;
                        }
                        state = "PLAYING";
                        startWall = System.currentTimeMillis();
                        seenActive = true;
                        lastError = "";
                        saveLastDevice(dev);
                        updateNotification(true);
                        notifyState();
                        attachEvents(g);
                        startPolling(g);
                    }));
                });
            });
        } catch (Throwable e) {
            fail("切换剧集失败：" + safe(e.getMessage()));
        }
    }

    void stopForUser() {
        if (!active) return;
        endSession("manual", "已停止投屏，回到本地播放");
    }

    void stopForNavigation() {
        if (!active) return;
        endSession("navigation", "离开播放页");
    }

    void requestStopFromNotification() {
        if (!active) {
            stopForegroundAndSelf();
            return;
        }
        endSession("notification", "投屏已在通知栏停止，回到本地播放");
    }

    // ------------------------------------------------------------------
    // GENA / polling
    // ------------------------------------------------------------------

    private void attachEvents(final int g) {
        stopEvents();
        eventsHint = "1.5s 轮询";
        eventsLastAt = 0;
        final DlnaSender.Device d = device;
        if (d == null || d.avEventUrl == null || d.avEventUrl.isEmpty()) {
            Log.i(TAG, "cast GENA skipped: no eventSubURL, using 1.5s polling");
            if (!fallbackNoticeShown) {
                fallbackNoticeShown = true;
                notifyNotice("该设备不支持事件订阅，使用 1.5 秒轮询");
            }
            notifyState();
            updateNotification(true);
            return;
        }
        String lanIp = session != null && session.lanIp != null && !session.lanIp.isEmpty()
                ? session.lanIp : DlnaSender.pickLanIp();
        try {
            events = DlnaSender.subscribeEvents(lanIp, d, new DlnaSender.EventListener() {
                @Override
                public void onEvent(DlnaSender.TransportStatus st) {
                    main.post(() -> {
                        if (!active || g != gen) return;
                        onTransportEvent(st, g);
                    });
                }

                @Override
                public void onFallback(String reason) {
                    main.post(() -> {
                        if (!active || g != gen) return;
                        onEventsFallback(reason, g);
                    });
                }
            });
            if (events != null) {
                eventsHint = "实时事件";
                eventsLastAt = System.currentTimeMillis();
                Log.i(TAG, "cast GENA attached, polling fallback kept");
            } else {
                eventsHint = "1.5s 轮询";
                Log.i(TAG, "cast GENA unavailable, polling fallback");
                if (!fallbackNoticeShown) {
                    fallbackNoticeShown = true;
                    notifyNotice("事件订阅不可用，已使用 1.5 秒轮询");
                }
            }
        } catch (Throwable e) {
            events = null;
            eventsHint = "1.5s 轮询";
            Log.w(TAG, "cast GENA subscribe failed: " + e.getClass().getSimpleName());
            if (!fallbackNoticeShown) {
                fallbackNoticeShown = true;
                notifyNotice("事件订阅不可用，已自动回落 1.5 秒轮询");
            }
        }
        notifyState();
        updateNotification(true);
    }

    private void stopEvents() {
        DlnaSender.EventSubscription old = events;
        events = null;
        if (old != null) {
            try { old.stop(); } catch (Throwable ignored) {}
        }
    }

    private void onEventsFallback(String reason, int g) {
        if (!active || g != gen) return;
        stopEvents();
        eventsHint = "1.5s 轮询";
        Log.i(TAG, "cast GENA fallback -> 1.5s polling (" + safe(reason) + ")");
        if (!fallbackNoticeShown) {
            fallbackNoticeShown = true;
            notifyNotice("事件订阅不可用，已自动回落 1.5 秒轮询");
        }
        notifyState();
        updateNotification(true);
    }

    private void startPolling(final int g) {
        cancelPolling();
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                if (!active || g != gen) return;
                final DlnaSender.Device d = device;
                final CastMediaProxy.SessionInfo sess = session;
                if (d == null) return;
                if (sess != null) {
                    try { proxy.touchSession(sess.sessionId); } catch (Throwable ignored) {}
                }
                // 3.5.148：轮询周期同步接收端真实音量/静音（仅 RenderingControl，不读本机媒体音量）。
                if (d.rcControlUrl != null && !d.rcControlUrl.isEmpty()
                        && !directImageMode() && !reconnecting
                        && CastVolumePolicy.shouldSync(lastVolumeSyncAt, System.currentTimeMillis())) {
                    refreshVolumeAsync(g, d);
                }
                try {
                    exec.execute(() -> {
                        long pollStartedAt = System.currentTimeMillis();
                        DlnaSender.TransportStatus st = DlnaSender.status(d);
                        main.post(() -> {
                            if (!active || g != gen) return;
                            onPollResult(st, g, pollStartedAt);
                        });
                    });
                } catch (Throwable ignored) {
                }
                main.postDelayed(this, 1500);
            }
        };
        main.postDelayed(pollRunnable, 1200);
    }

    private void cancelPolling() {
        if (pollRunnable != null) {
            main.removeCallbacks(pollRunnable);
            pollRunnable = null;
        }
    }

    /**
     * 3.5.149：统一应用接收端位置/时长回写。
     * Seek pending 期间抑制旧轮询响应；目标容差内确认落点；超时释放 pending 并按实际位置显示。
     */
    private void applyRemotePosition(DlnaSender.TransportStatus st, long pollStartedAt) {
        if (st == null || !st.positionOk) return;
        long now = System.currentTimeMillis();
        long reportedPos = Math.max(0, st.positionMs);
        if (st.durationMs > 0) durMs = st.durationMs;
        if (seekPending) {
            boolean suppress = CastSeekPolicy.shouldSuppressPoll(true, seekPendingSince, seekPendingTarget,
                    pollStartedAt, reportedPos, now, CastSeekPolicy.PENDING_TIMEOUT_MS);
            if (suppress) return;
            if (CastSeekPolicy.isLandingConfirmed(reportedPos, seekPendingTarget)) {
                seekPending = false;
                seekPendingTarget = -1;
                seekPendingSince = 0;
                seekError = "";
                posGuardUntil = 0;
                posGuardMs = 0;
                posMs = reportedPos;
            } else {
                seekPending = false;
                seekPendingTarget = -1;
                seekPendingSince = 0;
                posGuardUntil = 0;
                posGuardMs = 0;
                posMs = reportedPos;
                seekError = "接收端未确认到达目标进度，已按实际位置显示";
                notifyNotice(seekError);
            }
            return;
        }
        if (now < posGuardUntil) posMs = posGuardMs;
        else posMs = reportedPos;
    }

    private void onPollResult(DlnaSender.TransportStatus st, int g, long pollStartedAt) {
        if (!active || g != gen) return;
        // 3.5.117：低电保护兜底——即使 Activity 侧未及时收到电池广播，轮询也立即停投屏
        if (PowerGuard.castBlockedByPower(this)) {
            Log.i(TAG, "low-battery guard detected during polling");
            stopForLowBattery("低电量已停止投屏，已回到本地播放");
            return;
        }
        // 3.5.151：重连期间轮询探活成功也走 session probe 判定（会话丢失重下/仍在仅同步），不跳过。
        if (reconnecting) {
            if (st != null && st.ok) {
                clearReconnectRunnable();
                attemptReconnect(g);
            }
            return;
        }
        if (session != null) {
            try { proxy.touchSession(session.sessionId); } catch (Throwable ignored) {}
        }
        if (st == null || !st.ok) {
            pollFailures++;
            if (pollFailures >= 3) {
                // 3.5.140：连续不可达进入断线重连，不立即失败回退本地；会话/代理/通知/进度/预载保持。
                enterReconnect("设备无响应（" + (st == null ? "超时" : safe(st.error)) + "）", g);
            }
            return;
        }
        pollFailures = 0;
        String prev = upper(state);
        String up = upper(st.state);
        if (events != null && events.isSubscribed() && "实时事件".equals(eventsHint)
                && eventsLastAt > 0 && System.currentTimeMillis() - eventsLastAt > 15000
                && !up.isEmpty() && !up.equals(prev)) {
            onEventsFallback("events silent >15s, polling recovered state=" + up, g);
        }
        if ("PLAYING".equals(up) || "PAUSED_PLAYBACK".equals(up) || "TRANSITIONING".equals(up)) {
            state = up;
            if (!"TRANSITIONING".equals(up)) seenActive = true;
        } else if ("STOPPED".equals(up) || "NO_MEDIA_PRESENT".equals(up)) {
            long elapsed = System.currentTimeMillis() - startWall;
            if (seenActive || elapsed > 12000) {
                if (looksLikeNaturalEnd(st, prev)) {
                    handleNaturalEnd();
                    return;
                }
                if (st.positionOk) posMs = Math.max(0, st.positionMs);
                fail("接收端已停止播放");
                return;
            }
            state = up;
        } else {
            state = up;
        }
        if (st.positionOk) applyRemotePosition(st, pollStartedAt);
        saveAudioProgressIfDue();
        notifyState();
        updateNotification(false);
    }

    private void onTransportEvent(DlnaSender.TransportStatus st, int g) {
        if (!active || g != gen || st == null || !st.ok) return;
        if (PowerGuard.castBlockedByPower(this)) {
            Log.i(TAG, "low-battery guard detected during event");
            stopForLowBattery("低电量已停止投屏，已回到本地播放");
            return;
        }
        String prev = upper(state);
        String up = upper(st.state);
        if (up.isEmpty()) return;
        if (session != null) {
            try { proxy.touchSession(session.sessionId); } catch (Throwable ignored) {}
        }
        eventsLastAt = System.currentTimeMillis();
        if ("1.5s 轮询".equals(eventsHint) && events != null && events.isSubscribed()) {
            eventsHint = "实时事件";
        }
        pollFailures = 0;
        Log.i(TAG, "GENA event state=" + up + " pos=" + st.positionMs + " dur=" + st.durationMs);
        if ("PLAYING".equals(up) || "PAUSED_PLAYBACK".equals(up) || "TRANSITIONING".equals(up)) {
            state = up;
            if (!"TRANSITIONING".equals(up)) seenActive = true;
        } else if ("STOPPED".equals(up) || "NO_MEDIA_PRESENT".equals(up)) {
            long elapsed = System.currentTimeMillis() - startWall;
            if (seenActive || elapsed > 12000) {
                if (looksLikeNaturalEnd(st, prev)) {
                    handleNaturalEnd();
                    return;
                }
                if (st.positionOk) posMs = Math.max(0, st.positionMs);
                if (st.durationMs > 0) durMs = st.durationMs;
                fail("接收端已停止播放");
                return;
            }
            state = up;
        } else {
            state = up;
        }
        if (st.positionOk) applyRemotePosition(st, System.currentTimeMillis());
        else if (st.durationMs > 0) durMs = st.durationMs;
        saveAudioProgressIfDue();
        notifyState();
        updateNotification(false);
    }

    // ------------------------------------------------------------------
    // Snapshot / diagnostics / prefs
    // ------------------------------------------------------------------

    // ------------------------------------------------------------------
    // 3.5.152：活跃投屏会话持久化与进程重建恢复
    // ------------------------------------------------------------------

    private File activeStoreFile() {
        return new File(getFilesDir(), ACTIVE_STORE_NAME);
    }

    private CastActiveSessionStore.Snapshot buildActiveSessionSnapshot() {
        CastActiveSessionStore.Snapshot o = new CastActiveSessionStore.Snapshot();
        o.savedAtMs = System.currentTimeMillis();
        DlnaSender.Device d = device;
        if (d != null) {
            o.deviceUdn = safe(d.udn);
            o.deviceName = d.displayName();
            o.deviceIp = safe(d.ip);
            o.deviceLocation = safe(d.location);
            o.avControlUrl = safe(d.avControlUrl);
            o.avServiceType = safe(d.avServiceType);
            o.avEventUrl = safe(d.avEventUrl);
            o.rcControlUrl = safe(d.rcControlUrl);
            o.rcServiceType = safe(d.rcServiceType);
            o.rcEventUrl = safe(d.rcEventUrl);
        }
        o.direct = directMode;
        o.directMime = safe(directMime);
        DlnaSender.MediaInfo ci = currentInfo;
        o.sourceUrl = directMode ? safe(ci != null ? ci.url : sourceUrl) : safe(sourceUrl);
        if (o.sourceUrl.isEmpty() && ci != null) o.sourceUrl = safe(ci.url);
        o.kind = ci != null ? safe(ci.kind) : "";
        o.title = safe(title);
        o.pageUrl = safe(pageUrl);
        o.userAgent = safe(userAgent);
        o.referer = session != null ? safe(session.referer) : safe(pageUrl);
        o.cookie = session != null ? safe(session.cookie) : "";
        if (ci != null) {
            o.subtitleUrl = safe(ci.subtitleUrl);
            o.subtitleName = safe(ci.subtitleName);
            o.subtitleMime = safe(ci.subtitleMime);
            o.subtitleLang = ci.subtitleLang == null || ci.subtitleLang.isEmpty() ? "zh-CN" : ci.subtitleLang;
            o.subtitleEncoding = ci.subtitleEncoding == null || ci.subtitleEncoding.isEmpty() ? "auto" : ci.subtitleEncoding;
        }
        if (!directMode && session != null) {
            o.proxySessionId = safe(session.sessionId);
            o.proxyToken = safe(session.token);
            o.proxyUrl = safe(session.url);
            o.proxyLanIp = safe(session.lanIp);
            o.proxyPort = proxy.port();
        }
        o.histId = safe(histId);
        o.histSource = safe(histSource);
        o.histPath = safe(histPath);
        o.histTitle = safe(histTitle);
        o.histPageUrl = safe(histPageUrl);
        o.histDeviceName = safe(histDeviceName);
        o.histDeviceIp = safe(histDeviceIp);
        o.histUdn = safe(histUdn);
        o.histKind = safe(histKind);
        o.histPlayMode = CastHistoryStore.normalizePlayMode(histPlayMode);
        o.histPlaylistIndex = histPlaylistIndex;
        o.histStartAt = histStartAt;
        o.histQueue = new ArrayList<>();
        if (histQueue != null) {
            for (String one : histQueue) {
                String q = safe(one).trim();
                if (!q.isEmpty() && o.histQueue.size() < 100) o.histQueue.add(q);
            }
        }
        o.posMs = Math.max(0L, posMs);
        o.durMs = Math.max(0L, durMs);
        o.state = safe(state);
        o.rememberedState = isPausedIntent() ? "PAUSED_PLAYBACK" : "PLAYING";
        o.volume = volume;
        o.volumeKnown = volumeKnown;
        o.volumeUnsupported = volumeUnsupported;
        o.muted = muted;
        o.seenActive = seenActive;
        o.sleepSessionKey = safe(sleepSessionKey);
        o.autoNextEnabled = isAutoNextEnabled(this);
        o.pageHasNext = pageHasNext;
        o.computeNextHint();
        return o;
    }

    /** 节流持久化活跃会话（进度 5s / 状态签名变化 300ms 最小间隔；恢复中不覆盖原快照）。 */
    private void maybeSaveActiveSnapshot(boolean force) {
        if (!active || restoring || stopping || device == null || currentInfo == null) return;
        if (!directMode && session == null) return;
        if (safe(currentInfo.url).isEmpty() && safe(sourceUrl).isEmpty()) return;
        long now = System.currentTimeMillis();
        String sig = safe(state) + "|" + (device == null ? "" : safe(device.ip)) + "|" + safe(title)
                + "|" + volume + "|" + volumeKnown + "|" + muted + "|" + safe(histPlayMode)
                + "|" + histPlaylistIndex + "|" + (histQueue == null ? 0 : histQueue.hashCode())
                + "|" + (directMode ? "d" : (session == null ? "" : session.sessionId + ":" + proxy.port()));
        if (!activeStoreThrottle.shouldSave(now, posMs, sig, force)) return;
        activeStoreThrottle.markSaved(now, posMs, sig);
        final CastActiveSessionStore.Snapshot o = buildActiveSessionSnapshot();
        final File f = activeStoreFile();
        try {
            activeStoreExec.execute(() -> {
                try { CastActiveSessionStore.save(f, o); } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {
        }
    }

    /** 通过单线程存储队列清理活跃快照，并短等落盘完成，保证显式 Stop/新投屏/失败后不会被较早的保存覆盖。 */
    private void enqueueClearActiveSnapshot(String reason) {
        final File f = activeStoreFile();
        try {
            java.util.concurrent.Future<?> fut = activeStoreExec.submit(() -> {
                try { CastActiveSessionStore.clear(f); } catch (Throwable ignored) {}
            });
            try { fut.get(500, TimeUnit.MILLISECONDS); } catch (Throwable ignored) {}
        } catch (Throwable e) {
            try { CastActiveSessionStore.clear(f); } catch (Throwable ignored) {}
        }
        Log.i(TAG, "active session snapshot cleared reason=" + safe(reason));
    }

    /** 3.5.163：当前会话按“播放/暂停意图”判断，重连中 state=RECONNECTING 时以 rememberedState 为准。 */
    private boolean isPausedIntent() {
        String rs = safe(rememberedState).trim();
        if (!rs.isEmpty()) return "PAUSED_PLAYBACK".equalsIgnoreCase(rs);
        return "PAUSED_PLAYBACK".equalsIgnoreCase(safe(state).trim());
    }

    /** 3.5.164：中断前同步写入独立中断 JSON（原子替换 + 清旧 properties；不写日志敏感信息）。 */
    private void saveInterruptedSnapshot(String reason) {
        try {
            CastActiveSessionStore.Snapshot o = buildActiveSessionSnapshot();
            String src = safe(o.sourceUrl);
            if (src.isEmpty() && o.histPath.isEmpty()) return;
            long now = System.currentTimeMillis();
            o.savedAtMs = now;
            o.interruptedAtMs = now;
            o.rememberedState = isPausedIntent() ? "PAUSED_PLAYBACK" : "PLAYING";
            o.state = o.rememberedState;
            o.interruptReason = safe(reason);
            o.autoNextEnabled = isAutoNextEnabled(this);
            o.pageHasNext = pageHasNext;
            File dir = getFilesDir();
            File json = new File(dir, INTERRUPTED_STORE_NAME);
            File legacy = new File(dir, LEGACY_INTERRUPTED_STORE_NAME);
            CastInterruptedSwitchStore.applyLifecycle(json, legacy, "interrupted", o, now);
            Log.i(TAG, "interrupted session context saved title=" + safe(o.title).length()
                    + " pos=" + o.posMs + " paused=" + "PAUSED_PLAYBACK".equals(o.rememberedState)
                    + " queue=" + (o.histQueue == null ? 0 : o.histQueue.size())
                    + " autoNext=" + o.autoNextEnabled + " pageNext=" + o.pageHasNext);
        } catch (Throwable t) {
            Log.w(TAG, "save interrupted context failed: " + t.getClass().getSimpleName());
        }
    }

    /** 3.5.163：切换续播单次投递结果。 */
    private static final class SwitchOutcome {
        boolean ok;
        boolean seekOk = true;
        boolean preloadAttempted;
        boolean preloadOk;
        boolean volumeSynced;
        String error = "";
    }

    /**
     * 3.5.163：切换接收端续播序列（后台线程，直接/代理共用）：
     * SetAVTransportURI → 预载下一项 SetNextAVTransportURI（旧端不支持静默降级）→ Seek 原位置（失败降级从头，
     * 不阻断）→ 同步音量/静音（失败不阻断）→ 按中断前播放/暂停态 Play/Pause。
     */
    private SwitchOutcome performSwitchCastSequence(final DlnaSender.Device d, final DlnaSender.MediaInfo info,
                                                    final long targetPos, final boolean paused,
                                                    final int vol, final boolean volKnown, final boolean muted) {
        SwitchOutcome out = new SwitchOutcome();
        if (d == null || info == null || info.url == null || info.url.isEmpty()) {
            out.error = "缺少目标接收端或媒体地址";
            return out;
        }
        try {
            DlnaSender.Result set = DlnaSender.setCurrentAVTransportURI(d, info);
            if (set == null || !set.ok) {
                out.error = "SetAVTransportURI 失败：" + (set == null ? "null" : safe(set.error));
                return out;
            }
            // 1) 预载队列下一项：复用既有 prefetch 监听（旧接收端不支持时返回 false/忽略，不阻断）。
            boolean anyListener = false;
            for (Listener l : new ArrayList<>(listeners)) {
                anyListener = true;
                try {
                    boolean ok = l.onCastSessionReloaded(d);
                    if (ok) out.preloadOk = true;
                } catch (Throwable ignored) {
                }
            }
            out.preloadAttempted = anyListener;
            // 2) Seek 到中断前位置；旧接收端不支持时按既有降级从头播放，不阻断切换。
            if (targetPos > 0) {
                boolean seekOk = false;
                try { seekOk = DlnaSender.seekWithRetry(d, targetPos); } catch (Throwable ignored) {}
                out.seekOk = seekOk;
                if (!seekOk) Log.w(TAG, "switch resume Seek degraded pos=" + targetPos);
            }
            // 3) 同步音量/静音（仅当原会话已知音量且非不支持；失败不阻断）。
            if (volKnown) {
                try {
                    DlnaSender.Result sv = DlnaSender.setVolume(d, CastVolumePolicy.clamp(vol));
                    DlnaSender.Result sm = DlnaSender.setMute(d, muted);
                    out.volumeSynced = sv != null && sv.ok;
                    Log.i(TAG, "switch resume volume vol=" + CastVolumePolicy.clamp(vol)
                            + " mute=" + muted + " ok=" + out.volumeSynced
                            + "/" + (sm != null && sm.ok));
                } catch (Throwable ignored) {
                }
            }
            // 4) 按中断前播放/暂停态起播；暂停目标失败时沿用既有 Play→短等→Pause 兼容降级。
            DlnaSender.Result pr;
            if (paused) {
                pr = DlnaSender.pause(d);
                if (pr == null || !pr.ok) {
                    try {
                        DlnaSender.play(d);
                        Thread.sleep(250);
                        pr = DlnaSender.pause(d);
                    } catch (Throwable ignored) {
                    }
                }
            } else {
                pr = DlnaSender.play(d);
            }
            if (pr == null || !pr.ok) {
                out.error = (paused ? "Pause" : "Play") + " 失败：" + (pr == null ? "null" : safe(pr.error));
                return out;
            }
            out.ok = true;
            Log.i(TAG, "switch resume sequence ok pos=" + targetPos + " paused=" + paused
                    + " seekOk=" + out.seekOk + " volSynced=" + out.volumeSynced
                    + " preload=" + out.preloadOk);
            return out;
        } catch (Throwable t) {
            out.error = t.getClass().getSimpleName();
            return out;
        }
    }

    /** 3.5.163：切换续播投递完成（main 线程）——成功收尾/失败保留中断上下文。 */
    private void onSwitchResumeOutcome(final int g, final DlnaSender.Device d, final SwitchOutcome out) {
        if (!active || g != gen || !switchResumeMode) return;
        if (out == null || !out.ok) {
            abortSwitchResume(g, d, out == null ? "接收端未响应" : out.error);
            return;
        }
        final boolean fromHistory = historySwitchMode;
        final boolean paused = switchResumePaused;
        state = paused ? "PAUSED_PLAYBACK" : "PLAYING";
        startWall = System.currentTimeMillis();
        seenActive = true;
        lastError = "";
        startMsApplied = out.seekOk;
        resumedFromMs = out.seekOk ? posMs : 0;
        startMsIgnored = !out.seekOk;
        startMsNote = out.seekOk ? "" : CastHistorySwitchPolicy.seekDegradeNote();
        if (d != null) {
            histDeviceName = d.displayName();
            histDeviceIp = safe(d.ip);
            histUdn = safe(d.udn);
            saveLastDevice(d);
        }
        switchResumeMode = false;
        historySwitchMode = false;
        if (!fromHistory) {
            clearInterruptedSnapshot(this, "switch_ok");
        } else {
            // 3.5.165：历史续播成功——立即把该历史记录的目标设备/UDN 与进度更新为新接收端；
            // 不触碰 3.5.164 中断上下文；失败路径不会调用本方法，原历史严格保留。
            try {
                CastHistoryStore.updateAfterSwitchAsync(this, histId, histDeviceName, histDeviceIp, histUdn,
                        out.seekOk ? posMs : 0L, System.currentTimeMillis());
            } catch (Throwable ignored) {
            }
        }
        String msg = fromHistory
                ? CastHistorySwitchPolicy.successMessage(d == null ? "" : d.displayName(), !out.seekOk)
                : CastDeviceSwitchPolicy.successMessage(d == null ? "" : d.displayName(), paused, !out.seekOk);
        Log.i(TAG, "switch resume ok gen=" + g + " pos=" + posMs + " paused=" + paused
                + " seekOk=" + out.seekOk + " queue=" + (histQueue == null ? 0 : histQueue.size())
                + " history=" + fromHistory);
        if (d != null) refreshVolumeAsync(g, d);
        attachEvents(g);
        startPolling(g);
        maybeSaveActiveSnapshot(true);
        notifyNotice(msg);
        notifyState();
        updateNotification(true);
        updateDiag();
    }

    /** 3.5.163：切换失败回退——保留中断会话上下文供重试；清理新会话状态但不覆盖原中断快照。 */
    private void abortSwitchResume(final int g, final DlnaSender.Device d, final String reason) {
        if (g != gen) return;
        clearSleepTimer("switch_failed");
        final String devName = d != null ? d.displayName() : lastDeviceName;
        final String devIp = d != null ? safe(d.ip) : lastDeviceIp;
        final long failPos = Math.max(0L, posMs);
        final long failDur = Math.max(0L, durMs);
        cancelPolling();
        stopEvents();
        clearReconnect();
        final CastMediaProxy.SessionInfo sess = session;
        if (sess != null) {
            try { proxy.stopSession(sess.sessionId); } catch (Throwable ignored) {}
        }
        try { proxy.stop(); } catch (Throwable ignored) {}
        active = false;
        stopping = true;
        switchResumeMode = false;
        final boolean fromHistory = historySwitchMode;
        historySwitchMode = false;
        device = null;
        session = null;
        directMode = false;
        directMime = "";
        state = "";
        eventsHint = "";
        resetVolumeState();
        resetSeekState();
        autoNextWaiting = false;
        autoNextActive = false;
        cancelAutoNextTimeout();
        clearNextClue();
        lastError = safe(reason);
        try {
            if (d != null && CastFailureHintPolicy.isDeviceFailureReason(reason)) {
                CastFailureStore.recordFailure(this, d, reason);
            }
        } catch (Throwable ignored) {
        }
        enqueueClearActiveSnapshot("switch_failed");
        notifyNotice(fromHistory
                ? CastHistorySwitchPolicy.failureMessage(devName, reason)
                : CastDeviceSwitchPolicy.failureMessage(devName, reason));
        EndInfo end = new EndInfo(fromHistory ? "history_switch_failed" : "switch_failed",
                safe(reason), failPos, devName, devIp);
        end.preserveInterrupted = fromHistory;
        deliverEnd(end);
        stopForegroundAndCancel();
        releaseLocks();
        stopForegroundAndSelf();
        Log.w(TAG, "switch resume failed gen=" + g + " reason=" + safe(reason)
                + " history=" + fromHistory + " contextKept=" + !fromHistory);
    }

    /** 3.5.163：代理投屏中断后，读取中断快照并在新接收端按续播序列恢复。 */
    private void handleSwitchResume(Intent intent) {
        promoteForeground(buildNotification());
        // 3.5.168：切换接收端续播视为新会话，清理旧睡眠定时并换新会话标识。
        clearSleepTimer("switch_resume");
        sleepSessionKey = CastSleepTimerPolicy.newSessionKey();
        restorePrefetchQueue.cancelAll();
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        restoreDirectFallback = false;
        restorePortalWaitStartedAt = 0;
        restorePortalStartRequested = false;
        restoreExtraNotice = "";
        if (restoring) {
            restoring = false;
            restoreInFlight = false;
            cancelRestoreRunnable();
        }
        clearReconnect();
        cancelBackgroundNext();
        enqueueClearActiveSnapshot("switch_resume");
        activeStoreThrottle.reset();
        final DlnaSender.Device target = deviceFromIntent(intent);
        final CastActiveSessionStore.Snapshot snap = loadInterruptedSnapshot(this);
        if (target == null || snap == null) {
            notifyNotice("原中断会话已过期或不存在，请重新投屏");
            stopForegroundAndSelf();
            return;
        }
        if (CastDeviceSwitchPolicy.isSameDevice(target.udn, target.ip, snap.deviceUdn, snap.deviceIp)) {
            notifyNotice("请选择其他在线的投屏接收端，不能切换到原设备");
            stopForegroundAndSelf();
            return;
        }
        CastDeviceSwitchPolicy.Plan plan = CastDeviceSwitchPolicy.planFromSnapshot(snap);
        if (safe(plan.sourceUrl).isEmpty()) {
            notifyNotice(CastDeviceSwitchPolicy.failureMessage(target.displayName(), "中断会话缺少媒体源地址"));
            stopForegroundAndSelf();
            return;
        }
        final long now = System.currentTimeMillis();
        device = target;
        directMode = plan.direct;
        directMime = plan.directMime;
        title = plan.title;
        pageUrl = plan.pageUrl;
        userAgent = safe(snap.userAgent);
        sourceUrl = plan.sourceUrl;
        currentInfo = restoreMediaInfoFromSnapshot(snap);
        histId = CastHistoryStore.newId("lanportal".equals(plan.histSource) ? "lp" : "mm");
        histSource = plan.histSource;
        histPath = plan.histPath;
        histTitle = plan.histTitle.isEmpty() ? title : plan.histTitle;
        histPageUrl = plan.histPageUrl.isEmpty() ? pageUrl : plan.histPageUrl;
        histDeviceName = target.displayName();
        histDeviceIp = safe(target.ip);
        histUdn = safe(target.udn);
        histKind = plan.histKind;
        histPlayMode = CastHistoryStore.normalizePlayMode(plan.histPlayMode);
        histPlaylistIndex = plan.histPlaylistIndex;
        histQueue = new ArrayList<>(plan.histQueue);
        histStartAt = now;
        historyRecorded = false;
        lastProgressSaveAt = 0;
        lastProgressSavePos = 0;
        posMs = plan.posMs;
        durMs = plan.durMs;
        startPosMs = posMs;
        resumedFromMs = 0;
        startMsApplied = false;
        startMsIgnored = false;
        startMsNote = "";
        rememberedState = plan.targetState();
        state = "TRANSITIONING";
        volume = plan.volumeKnown ? plan.volume : -1;
        volumeKnown = plan.volumeKnown;
        volumeUnsupported = plan.volumeUnsupported;
        muted = plan.muted;
        volumeError = "";
        resetSeekState();
        posGuardUntil = 0;
        posGuardMs = 0;
        eventsHint = "";
        lastError = "";
        lastEndReason = "";
        lastNotifState = "";
        lastNotifCanNext = false;
        autoNextWaiting = false;
        autoNextActive = false;
        pendingAutoNextGen = 0;
        pendingManualNext = false;
        pageHasNext = plan.pageHasNext;
        cancelAutoNextTimeout();
        stopping = false;
        seenActive = false;
        pollFailures = 0;
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        switchResumeMode = true;
        switchResumePaused = plan.paused;
        switchResumeVolume = plan.volume;
        switchResumeVolumeKnown = plan.volumeKnown;
        switchResumeMuted = plan.muted;
        active = true;
        final int g = ++gen;
        DlnaSender.MediaInfo castInfo;
        if (!directMode) {
            String lanIp = DlnaSender.pickLanIp();
            if (lanIp == null || lanIp.isEmpty()) {
                abortSwitchResume(g, target, "未找到手机局域网地址，请先连接 Wi-Fi");
                return;
            }
            try {
                proxy.start(snap.proxyPort);
                CastMediaProxy.SessionInfo sess = proxy.createSessionRestored(currentInfo, lanIp,
                        snap.userAgent, snap.referer, snap.proxySessionId, snap.proxyToken, snap.cookie);
                session = sess;
                castInfo = proxyCastInfo(sess, title);
            } catch (Throwable e) {
                abortSwitchResume(g, target, "准备续播代理会话失败：" + safe(e.getMessage()));
                return;
            }
        } else {
            session = null;
            // 3.5.164：进程重建后 LanCastBridge 内存上下文可能丢失，从 JSON 快照重建共享文件直连代理/token；
            // 重建失败时给出中文原因并保留中断上下文可重试，绝不静默用失效旧地址继续。
            boolean bridgeHasInMemory = false;
            try { bridgeHasInMemory = LanCastBridge.hasInterruptedLanCast() || LanCastBridge.hasActiveLanCast(); } catch (Throwable ignored) {}
            if (!bridgeHasInMemory) {
                String ip = DlnaSender.pickLanIp();
                int p = LanPortal.port();
                if (ip == null || ip.isEmpty()) {
                    abortSwitchResume(g, target, "原共享文件投屏代理需重建，但未找到手机局域网地址，请连接 Wi-Fi 后重试");
                    return;
                }
                if (p <= 0) {
                    abortSwitchResume(g, target, "原共享文件投屏代理需重建，但内网服务台未启动，请回到主 App 打开内网服务台后重试");
                    return;
                }
                try {
                    LanCastBridge.DirectRestoreResult rr = LanCastBridge.restoreDirectSession(this, snap, ip, p);
                    if (rr == null || !rr.ok || rr.url == null || rr.url.isEmpty()) {
                        String why = rr == null || rr.error == null || rr.error.trim().isEmpty()
                                ? "共享文件或服务台状态不可用" : rr.error.trim();
                        abortSwitchResume(g, target, "原共享文件投屏代理重建失败：" + why + "，请打开内网服务台后重试");
                        return;
                    }
                    currentInfo.url = rr.url;
                    sourceUrl = rr.url;
                    Log.i(TAG, "switch resume direct token rebuilt from snapshot");
                } catch (Throwable e) {
                    abortSwitchResume(g, target, "原共享文件投屏代理重建失败：" + safe(e.getMessage()) + "，请稍后重试");
                    return;
                }
            }
            // 目标接收端指向本次选择的新设备（原故障设备信息只保留在诊断/历史中）。
            try { LanCastBridge.retargetActive(target); } catch (Throwable ignored) {}
            try { LanCastBridge.ensureDirectRuntime(this); } catch (Throwable ignored) {}
            castInfo = currentInfo;
        }
        acquireLocks();
        promoteForeground(buildNotification());
        maybeSaveActiveSnapshot(true);
        notifyState();
        updateNotification(true);
        Log.i(TAG, "switch resume begin gen=" + g + " -> " + target.displayName() + " pos=" + posMs
                + " paused=" + plan.paused + " direct=" + directMode
                + " volKnown=" + plan.volumeKnown + " muted=" + plan.muted
                + " queue=" + histQueue.size());
        final DlnaSender.Device oldDev = restoreDeviceFromSnapshot(snap);
        final DlnaSender.MediaInfo finalCastInfo = castInfo;
        try {
            exec.execute(() -> {
                // 旧接收端 best-effort 停止（独立线程，不阻塞新接收端起播；冻结/离线失败忽略）。
                Thread stopOld = new Thread(() -> {
                    try { if (oldDev != null) DlnaSender.stop(oldDev); } catch (Throwable ignored) {}
                }, "cast-switch-stop-old");
                stopOld.setDaemon(true);
                stopOld.start();
                SwitchOutcome out = performSwitchCastSequence(target, finalCastInfo, posMs,
                        switchResumePaused, switchResumeVolume, switchResumeVolumeKnown, switchResumeMuted);
                main.post(() -> onSwitchResumeOutcome(g, target, out));
            });
        } catch (Throwable e) {
            abortSwitchResume(g, target, "续播任务启动失败：" + safe(e.getMessage()));
        }
    }

    private DlnaSender.Device restoreDeviceFromSnapshot(CastActiveSessionStore.Snapshot s) {
        DlnaSender.Device d = new DlnaSender.Device();
        d.friendlyName = safe(s.deviceName);
        d.ip = safe(s.deviceIp);
        d.location = safe(s.deviceLocation);
        d.udn = safe(s.deviceUdn);
        d.avControlUrl = safe(s.avControlUrl);
        d.avServiceType = safe(s.avServiceType);
        d.avEventUrl = safe(s.avEventUrl);
        d.rcControlUrl = safe(s.rcControlUrl);
        d.rcServiceType = safe(s.rcServiceType);
        d.rcEventUrl = safe(s.rcEventUrl);
        return d;
    }

    private DlnaSender.MediaInfo restoreMediaInfoFromSnapshot(CastActiveSessionStore.Snapshot s) {
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = safe(s.sourceUrl);
        info.kind = safe(s.kind);
        info.title = safe(s.title);
        info.pageUrl = safe(s.pageUrl);
        info.subtitleUrl = safe(s.subtitleUrl);
        info.subtitleName = safe(s.subtitleName);
        info.subtitleMime = safe(s.subtitleMime);
        info.subtitleLang = safe(s.subtitleLang).isEmpty() ? "zh-CN" : s.subtitleLang;
        info.subtitleEncoding = safe(s.subtitleEncoding).isEmpty() ? "auto" : s.subtitleEncoding;
        info.currentMs = Math.max(0L, s.posMs);
        info.durationMs = Math.max(0L, s.durMs);
        return info;
    }

    private static String normalizeRestoreRememberedState(String st) {
        return "PAUSED_PLAYBACK".equals(upper(st)) ? "PAUSED_PLAYBACK" : "PLAYING";
    }

    private String restoreSourceLabel() {
        String k = safe(histKind);
        if (k.isEmpty() && currentInfo != null) k = AudioResumePolicy.isAudio(currentInfo.kind, directMime) ? "audio" : safe(currentInfo.kind);
        String kl = "audio".equalsIgnoreCase(k) ? "音频" : ("image".equalsIgnoreCase(k) ? "图片" : "视频");
        String t = safe(title).isEmpty() ? "未命名投屏" : title;
        return kl + " · " + t;
    }

    private static String formatElapsed(long ms) {
        long v = Math.max(0L, ms);
        if (v < 1000L) return v + "ms";
        return String.format(Locale.US, "%.1fs", v / 1000.0);
    }

    private void cancelRestoreRunnable() {
        if (restoreRunnable != null) {
            main.removeCallbacks(restoreRunnable);
            restoreRunnable = null;
        }
    }

    /** START_STICKY/空 intent 入口：读取 24h 内新鲜私有快照并自动恢复；返回是否进入恢复流程。 */
    private boolean tryRestoreActiveSession(String trigger) {
        if (active || restoring || restoreAttemptedThisProcess) return restoring;
        File f = activeStoreFile();
        long now = System.currentTimeMillis();
        CastActiveSessionStore.Snapshot snap = CastActiveSessionStore.load(f);
        if (snap == null) {
            clearStaleSleepStoreIfInactive();
            if (f.exists() && f.length() > 0) {
                CastActiveSessionStore.clear(f);
                lastRestoreResult = "failed";
                lastRestoreSource = "";
                lastRestoreElapsedMs = 0;
                lastRestoreAt = now;
                lastRestoreMessage = "上次投屏恢复失败：会话快照损坏，已丢弃";
                Log.w(TAG, "restore skipped: snapshot corrupt");
            }
            return false;
        }
        long age = snap.ageMs(now);
        if (!snap.isFresh(now)) {
            CastActiveSessionStore.clear(f);
            clearStaleSleepStoreIfInactive();
            lastRestoreResult = "failed";
            lastRestoreSource = snap.redactedSummary();
            lastRestoreElapsedMs = 0;
            lastRestoreAt = now;
            lastRestoreMessage = "上次投屏恢复失败：快照已过期（超过24小时），已清理";
            Log.i(TAG, "restore skipped: snapshot expired ageMs=" + age);
            return false;
        }
        String invalid = CastActiveSessionStore.validateForRestore(snap);
        if (!invalid.isEmpty()) {
            CastActiveSessionStore.clear(f);
            clearStaleSleepStoreIfInactive();
            lastRestoreResult = "failed";
            lastRestoreSource = snap.redactedSummary();
            lastRestoreElapsedMs = 0;
            lastRestoreAt = now;
            lastRestoreMessage = "上次投屏恢复失败：" + invalid + "，已丢弃";
            Log.w(TAG, "restore skipped: invalid snapshot reason=" + invalid);
            return false;
        }
        restoreAttemptedThisProcess = true;
        restoreTrigger = safe(trigger);
        restoreStartedAt = now;
        restoreAttempt = 0;
        restoreInFlight = false;
        restoreProxyUrlChanged = false;
        restoreDirectFallback = false;
        restorePortalWaitStartedAt = 0;
        restorePortalStartRequested = false;
        restoreExtraNotice = "";
        lastReloadNextSent = false;
        restorePrefetchQueue.cancelAll();
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        restoring = true;
        clearPendingEnd();
        cancelPolling();
        stopEvents();
        cancelAutoNextTimeout();
        clearReconnect();
        cancelBackgroundNext();
        // 回填会话字段（先用快照设备信息渲染“正在恢复”通知/迷你条）。
        device = restoreDeviceFromSnapshot(snap);
        currentInfo = restoreMediaInfoFromSnapshot(snap);
        sourceUrl = safe(snap.sourceUrl);
        directMode = snap.direct;
        directMime = safe(snap.directMime);
        title = safe(snap.title);
        pageUrl = safe(snap.pageUrl);
        userAgent = safe(snap.userAgent);
        histId = safe(snap.histId).isEmpty() ? CastHistoryStore.newId("recovery") : snap.histId;
        histSource = safe(snap.histSource);
        histPath = safe(snap.histPath);
        histTitle = safe(snap.histTitle).isEmpty() ? title : snap.histTitle;
        histPageUrl = safe(snap.histPageUrl);
        histDeviceName = safe(snap.histDeviceName);
        histDeviceIp = safe(snap.histDeviceIp);
        histUdn = safe(snap.histUdn);
        histKind = safe(snap.histKind);
        histPlayMode = CastHistoryStore.normalizePlayMode(snap.histPlayMode);
        histPlaylistIndex = snap.histPlaylistIndex;
        histQueue = new ArrayList<>();
        if (snap.histQueue != null) {
            for (String q : snap.histQueue) {
                String one = safe(q).trim();
                if (!one.isEmpty() && histQueue.size() < 100) histQueue.add(one);
            }
        }
        histStartAt = snap.histStartAt > 0 ? snap.histStartAt : now;
        // 3.5.168：恢复睡眠定时绑定的会话标识（旧 3.5.167 及更早快照无此字段则生成新标识，旧定时自然失配清理）。
        sleepSessionKey = safe(snap.sleepSessionKey).isEmpty()
                ? CastSleepTimerPolicy.newSessionKey() : safe(snap.sleepSessionKey);
        historyRecorded = false;
        lastProgressSaveAt = 0;
        lastProgressSavePos = 0;
        posMs = Math.max(0L, snap.posMs);
        durMs = Math.max(0L, snap.durMs);
        startPosMs = posMs;
        resumedFromMs = 0;
        startMsApplied = false;
        startMsIgnored = false;
        startMsNote = "";
        rememberedState = normalizeRestoreRememberedState(snap.state);
        state = "TRANSITIONING";
        volume = snap.volume;
        volumeKnown = snap.volumeKnown;
        volumeUnsupported = snap.volumeUnsupported;
        muted = snap.muted;
        volumeError = "";
        resetSeekState();
        posGuardUntil = 0;
        posGuardMs = 0;
        eventsHint = "";
        lastError = "";
        lastEndReason = "";
        lastRecoveryInfo = "";
        lastNotifState = "";
        lastNotifCanNext = false;
        stopping = false;
        active = true;
        startWall = now;
        seenActive = snap.seenActive;
        pollFailures = 0;
        fallbackNoticeShown = false;
        eventsLastAt = 0;
        restoreInFlight = true;
        // 3.5.168：恢复前核对持久化睡眠定时——未过期继续计时；已过期立即结束会话并写 stopped 历史；无会话/不匹配静默清理。
        if (restoreSleepTimerState(now)) {
            restoreInFlight = false;
            return true;
        }
        final int g = ++gen;
        acquireLocks();
        notifyState();
        updateNotification(true);
        Log.i(TAG, "restore begin trigger=" + restoreTrigger + " ageMs=" + age + " direct=" + snap.direct
                + " posMs=" + posMs + " durMs=" + durMs + " state=" + snap.state);
        if (!prepareRestoreSession(g, snap)) {
            restoreInFlight = false;
            return true;
        }
        try {
            exec.execute(() -> performRestoreProbe(g, snap));
        } catch (Throwable e) {
            restoreInFlight = false;
            onRestoreProbeFailed(g, snap, "恢复任务启动失败");
        }
        return true;
    }

    /** 重建 CastMediaProxy 会话：优先复用原端口/sessionId/token；端口变化生成新 URL（后续强制重下）。 */
    private boolean prepareRestoreSession(final int g, CastActiveSessionStore.Snapshot snap) {
        if (snap.direct) {
            return prepareDirectRestore(g, snap);
        }
        if (session != null && proxy.isRunning()) return true;
        String lanIp = DlnaSender.pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) {
            onRestoreProbeFailed(g, snap, "未找到手机局域网地址，请先连接 Wi-Fi");
            return false;
        }
        try {
            proxy.start(snap.proxyPort);
        } catch (Throwable e) {
            onRestoreProbeFailed(g, snap, "手机媒体代理端口均不可用");
            return false;
        }
        try {
            DlnaSender.MediaInfo info = restoreMediaInfoFromSnapshot(snap);
            CastMediaProxy.SessionInfo sess = proxy.createSessionRestored(info, lanIp, snap.userAgent,
                    snap.referer, snap.proxySessionId, snap.proxyToken, snap.cookie);
            session = sess;
            restoreProxyUrlChanged = safe(snap.proxyUrl).isEmpty() || !sess.url.equals(snap.proxyUrl);
            Log.i(TAG, "restore proxy ready port=" + proxy.port() + " urlChanged=" + restoreProxyUrlChanged
                    + " reusedSession=" + safe(snap.proxySessionId).equals(sess.sessionId));
            return true;
        } catch (Throwable e) {
            failRestore("准备恢复投屏会话失败：" + safe(e.getMessage()));
            return false;
        }
    }

    /**
     * 3.5.153：LanPortal 直连会话进程重建恢复。
     * 按持久化启用状态自动拉起 LanPortal/重建 active/token；低电保护、未启用、令牌失败或超时未就绪时
     * 自动降级到 CastMediaProxy 本地文件新 URL（保留进度/预载/字幕/音量，由 3.5.152 重下状态机重下）。
     */
    private boolean prepareDirectRestore(final int g, CastActiveSessionStore.Snapshot snap) {
        if (restoreDirectFallback && session != null && proxy.isRunning()) return true;
        if (restorePortalWaitStartedAt == 0) restorePortalWaitStartedAt = System.currentTimeMillis();
        session = null;
        final Context ctx = getApplicationContext();
        final boolean enabled = LanPortalKeepAliveService.isEnabled(ctx);
        final boolean lowBattery = PowerGuard.active(ctx);
        final File file = LanCastBridge.shareFileForRel(ctx, safe(snap.histPath));
        final boolean fileExists = file != null && file.isFile();
        final long waitElapsed = System.currentTimeMillis() - restorePortalWaitStartedAt;
        int portalPort = LanPortal.port();
        boolean ready = portalPort > 0;
        boolean tokenRestored = false;
        String tokenError = "";

        if (ready && enabled && !lowBattery && fileExists) {
            String lanIp = DlnaSender.pickLanIp();
            if (lanIp == null || lanIp.isEmpty()) {
                onRestoreProbeFailed(g, snap, "未找到手机局域网地址，请先连接 Wi-Fi");
                return false;
            }
            try {
                LanCastBridge.DirectRestoreResult rr = LanCastBridge.restoreDirectSession(ctx, snap, lanIp, portalPort);
                if (rr != null && rr.ok) {
                    tokenRestored = true;
                    DlnaSender.MediaInfo ri = restoreMediaInfoFromSnapshot(snap);
                    ri.url = rr.url;
                    currentInfo = ri;
                    directMode = true;
                    directMime = safe(snap.directMime);
                    sourceUrl = rr.url;
                    restoreProxyUrlChanged = rr.urlChanged || !safe(snap.sourceUrl).equals(rr.url);
                    Log.i(TAG, "restore direct ready port=" + portalPort + " urlChanged=" + restoreProxyUrlChanged
                            + " nextReady=" + (rr != null && rr.nextReady) + " reusedToken=" + safe(rr.token));
                    return true;
                }
                tokenError = rr == null ? "恢复结果为空" : safe(rr.error);
            } catch (Throwable t) {
                tokenError = safe(t.getMessage());
            }
            Log.w(TAG, "restore direct active failed: " + tokenError);
        }

        // 按持久化启用状态拉起 LanPortal（KeepAlive 内部同样检查 isEnabled 与 PowerGuard；单次请求避免重复起服务实例/泄漏端口）。
        if (enabled && !lowBattery && !ready && fileExists && !restorePortalStartRequested) {
            restorePortalStartRequested = true;
            try {
                LanPortalKeepAliveService.start(ctx);
            } catch (Throwable t) {
                Log.w(TAG, "restore portal start failed: " + safe(t.getMessage()));
            }
        }

        LanPortalRecoveryPolicy.Plan plan = LanPortalRecoveryPolicy.decide(true, enabled, lowBattery,
                ready, tokenRestored, fileExists, waitElapsed);
        if (plan.isDirect()) {
            // 理论上已在上面返回；保底再尝试一次 active 重建。
            return true;
        }
        if (plan.isWait()) {
            onRestoreProbeFailed(g, snap, plan.reason);
            return false;
        }
        if (plan.isFallback()) {
            String reason = plan.reason;
            if (ready && !tokenRestored && !tokenError.isEmpty() && plan.reason.contains("令牌")) {
                reason = "内网服务台媒体令牌恢复失败（" + tokenError + "），已切换媒体代理恢复";
            }
            return fallbackDirectToProxy(g, snap, reason);
        }
        failRestore(plan.reason);
        return false;
    }

    /** 直连恢复改走 CastMediaProxy 本地文件新 URL（不依赖 LanPortal 端口/token）。 */
    private boolean fallbackDirectToProxy(final int g, CastActiveSessionStore.Snapshot snap, final String reason) {
        final Context ctx = getApplicationContext();
        File file = LanCastBridge.shareFileForRel(ctx, safe(snap.histPath));
        if (file == null || !file.isFile()) {
            failRestore("共享文件不存在，无法恢复直连投屏");
            return false;
        }
        String lanIp = DlnaSender.pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) {
            onRestoreProbeFailed(g, snap, "未找到手机局域网地址，请先连接 Wi-Fi");
            return false;
        }
        try {
            proxy.start(snap.proxyPort);
        } catch (Throwable e) {
            onRestoreProbeFailed(g, snap, "手机媒体代理端口均不可用");
            return false;
        }
        try {
            DlnaSender.MediaInfo info = restoreMediaInfoFromSnapshot(snap);
            info.url = file.toURI().toString();
            String mime = safe(snap.directMime).isEmpty() ? LanCastBridge.mediaMimeForName(file.getName()) : snap.directMime;
            String kind = safe(snap.histKind).isEmpty() ? LanCastBridge.mediaKindFor(mime, file.getName()) : snap.histKind;
            info.kind = kind;
            if (safe(info.title).isEmpty()) info.title = safe(snap.histTitle).isEmpty() ? file.getName() : snap.histTitle;
            // 字幕：旧 portal token URL 已失效，按同目录自动重新解析本地字幕文件；无候选则不下发失效字幕地址。
            LanCastBridge.LocalSubtitle sub = LanCastBridge.resolveLocalSubtitle(file, safe(snap.histPath), kind);
            if (sub.file != null) {
                info.subtitleUrl = sub.file.toURI().toString();
                info.subtitleName = sub.name;
                info.subtitleMime = sub.mime;
                info.subtitleLang = "zh-CN";
                info.subtitleEncoding = "auto";
            } else {
                info.subtitleUrl = "";
                info.subtitleName = "";
                info.subtitleMime = "";
            }
            CastMediaProxy.SessionInfo sess = proxy.createSessionRestored(info, lanIp, snap.userAgent,
                    snap.referer, snap.proxySessionId, snap.proxyToken, snap.cookie);
            session = sess;
            directMode = false;
            directMime = "";
            sourceUrl = sess.url;
            currentInfo = restoreMediaInfoFromSnapshot(snap);
            currentInfo.url = sess.url;
            currentInfo.kind = kind;
            currentInfo.subtitleUrl = sess.subtitleUrl;
            currentInfo.subtitleName = sess.subtitleName;
            currentInfo.subtitleMime = sess.subtitleMime;
            restoreDirectFallback = true;
            restoreProxyUrlChanged = true;
            restoreExtraNotice = reason;
            Log.i(TAG, "restore direct fallback proxy port=" + proxy.port() + " reason=" + reason
                    + " subtitle=" + (sess.subtitleUrl == null || sess.subtitleUrl.isEmpty() ? "none" : "yes"));
            notifyState();
            updateNotification(false);
            updateDiag();
            return true;
        } catch (Throwable e) {
            failRestore("准备媒体代理恢复失败：" + safe(e.getMessage()));
            return false;
        }
    }

    private DlnaSender.TransportStatus probeSessionSafe(DlnaSender.Device d) {
        if (d == null) return null;
        try { return DlnaSender.probeSession(d); } catch (Throwable e) { return null; }
    }

    /** 同 UDN 换 IP：SSDP 发现匹配 UDN 的接收端（最多 4s）。 */
    private DlnaSender.Device discoverDeviceByUdn(String udn) {
        if (udn == null || udn.isEmpty()) return null;
        final java.util.concurrent.atomic.AtomicReference<DlnaSender.Device> found =
                new java.util.concurrent.atomic.AtomicReference<>(null);
        final CountDownLatch latch = new CountDownLatch(1);
        try {
            DlnaSender.discover(getApplicationContext(), (devices, error) -> {
                try {
                    if (devices != null) {
                        for (DlnaSender.Device x : devices) {
                            if (x != null && udn.equalsIgnoreCase(safe(x.udn))) {
                                found.set(x);
                                break;
                            }
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
            latch.await(4000L, TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) {
        }
        return found.get();
    }

    /** 后台恢复探测：先探测缓存地址，失败则 SSDP 按 UDN 找新 IP；匹配只同步，不匹配/空/换端口重下。 */
    private void performRestoreProbe(final int g, final CastActiveSessionStore.Snapshot snap) {
        if (!active || g != gen || !restoring) return;
        DlnaSender.Device candidate = device;
        DlnaSender.TransportStatus st = probeSessionSafe(candidate);
        DlnaSender.Device resolved = candidate;
        if (st == null || !st.ok) {
            DlnaSender.Device discovered = discoverDeviceByUdn(safe(snap.deviceUdn));
            if (discovered != null) {
                DlnaSender.TransportStatus st2 = probeSessionSafe(discovered);
                if (st2 != null && st2.ok) {
                    resolved = discovered;
                    st = st2;
                }
            }
        }
        if (st == null || !st.ok) {
            final String err = st == null ? "未找到上次投屏设备" : ("无法连接上次投屏设备：" + safe(st.error));
            main.post(() -> onRestoreProbeFailed(g, snap, err));
            return;
        }
        final DlnaSender.Device rd = resolved;
        final DlnaSender.TransportStatus fst = st;
        String expected = !directMode && session != null ? safe(session.url) : currentInfo != null ? safe(currentInfo.url) : safe(sourceUrl);
        final String decision = CastSessionRecoveryPolicy.forRestore(fst.state, fst.currentUri, expected,
                snap.posMs, fst.positionMs, fst.positionOk, fst.durationMs > 0 ? fst.durationMs : snap.durMs,
                restoreProxyUrlChanged);
        Log.i(TAG, "restore probe decision=" + decision + " state=" + fst.state + " portChanged=" + restoreProxyUrlChanged);
        if (CastSessionRecoveryPolicy.shouldReload(decision)) {
            final String reason = CastSessionRecoveryPolicy.chineseReason(decision);
            DlnaSender.MediaInfo reloadInfo;
            if (!directMode && session != null) {
                reloadInfo = proxyCastInfo(session, title);
            } else if (directMode && currentInfo != null) {
                // 3.5.153：直连恢复后 currentInfo 已更新为新端口/新 token URL（或代理降级后的新 URL）。
                reloadInfo = currentInfo;
            } else {
                reloadInfo = restoreMediaInfoFromSnapshot(snap);
            }
            boolean paused = CastSessionRecoveryPolicy.targetPaused(rememberedState);
            boolean volKnown = volumeKnown && !volumeUnsupported;
            boolean ok = performSessionReload(rd, reloadInfo, snap.posMs, paused, volume, volKnown, muted, decision);
            if (!ok) {
                main.post(() -> onRestoreProbeFailed(g, snap, "重新下发上次投屏失败"));
                return;
            }
            final boolean nextAlreadySent = lastReloadNextSent;
            main.post(() -> {
                if (!active || g != gen || !restoring) return;
                // 3.5.153：恢复重下时若 LanCastBridge 尚未附着/监听未收到，暂存 Next 预载待附着后重放。
                if (directMode && !nextAlreadySent) maybeEnqueueRestorePrefetch(snap, rd);
                finishRestoreSuccess(g, rd, true, decision, reason, snap.posMs);
            });
            return;
        }
        // 接收端会话仍在：只同步进度/音量/状态；避免重复起播。
        long finalPos = CastSessionRecoveryPolicy.syncPosition(snap.posMs, fst.positionMs, fst.positionOk);
        boolean needSeek = CastSessionRecoveryPolicy.needSeekForSync(snap.posMs, fst.positionMs, fst.positionOk);
        boolean needPlay = CastSessionRecoveryPolicy.needSendPlay(fst.state, rememberedState);
        boolean needPause = CastSessionRecoveryPolicy.needSendPause(fst.state, rememberedState);
        try {
            if (needSeek && finalPos > 0 && !DlnaSender.seekWithRetry(rd, finalPos)) {
                main.post(() -> onRestoreProbeFailed(g, snap, "同步上次播放进度失败"));
                return;
            }
            if (needPause) {
                DlnaSender.Result r = DlnaSender.pause(rd);
                if (r == null || !r.ok) {
                    main.post(() -> onRestoreProbeFailed(g, snap, "恢复暂停状态失败"));
                    return;
                }
            } else if (needPlay) {
                DlnaSender.Result r = DlnaSender.play(rd);
                if (r == null || !r.ok) {
                    main.post(() -> onRestoreProbeFailed(g, snap, "恢复播放状态失败"));
                    return;
                }
            }
        } catch (Throwable e) {
            main.post(() -> onRestoreProbeFailed(g, snap, "同步上次投屏状态失败"));
            return;
        }
        final long syncedPos = finalPos;
        main.post(() -> finishRestoreSuccess(g, rd, false, decision, "接收端会话仍在", syncedPos));
    }

    private void onRestoreProbeFailed(final int g, final CastActiveSessionStore.Snapshot snap, final String reason) {
        if (!active || g != gen || !restoring) return;
        restoreInFlight = false;
        restoreAttempt++;
        long elapsed = System.currentTimeMillis() - restoreStartedAt;
        Log.i(TAG, "restore attempt failed n=" + restoreAttempt + " elapsed=" + elapsed + " reason=" + safe(reason));
        if (CastActiveSessionStore.restoreWindowExpired(elapsed)) {
            failRestore(reason);
            return;
        }
        long delay = CastActiveSessionStore.restoreRetryDelayMs(restoreAttempt);
        cancelRestoreRunnable();
        restoreRunnable = () -> {
            restoreRunnable = null;
            if (!active || g != gen || !restoring) return;
            if (restoreInFlight) return;
            restoreInFlight = true;
            if (!prepareRestoreSession(g, snap)) {
                restoreInFlight = false;
                return;
            }
            try {
                exec.execute(() -> performRestoreProbe(g, snap));
            } catch (Throwable e) {
                restoreInFlight = false;
                onRestoreProbeFailed(g, snap, "恢复任务启动失败");
            }
        };
        main.postDelayed(restoreRunnable, delay);
        updateNotification(false);
    }

    private void failRestore(String reason) {
        if (!active && !restoring) return;
        long elapsed = Math.max(0L, System.currentTimeMillis() - restoreStartedAt);
        String why = safe(reason).isEmpty() ? "接收端不可达" : reason;
        restoring = false;
        restoreInFlight = false;
        cancelRestoreRunnable();
        restorePrefetchQueue.cancelAll();
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        lastRestoreResult = "failed";
        lastRestoreSource = restoreSourceLabel();
        lastRestoreElapsedMs = elapsed;
        lastRestoreAt = System.currentTimeMillis();
        lastRestoreMessage = "上次投屏恢复失败：" + why + "（耗时 " + formatElapsed(elapsed) + "）";
        Log.w(TAG, "restore failed reason=" + why + " elapsed=" + elapsed);
        notifyNotice(lastRestoreMessage);
        endSession("interrupted", lastRestoreMessage);
    }

    private void finishRestoreSuccess(final int g, final DlnaSender.Device d, final boolean reloaded,
                                      final String decision, final String reason, final long finalPos) {
        if (!active || g != gen || !restoring) return;
        restoring = false;
        restoreInFlight = false;
        cancelRestoreRunnable();
        if (d != null) device = d;
        posMs = Math.max(0L, finalPos);
        state = CastSessionRecoveryPolicy.targetState(rememberedState);
        lastError = "";
        lastRecoveryInfo = reloaded
                ? (reason + "（已恢复至 " + fmtTime(posMs) + "，状态 " + stateLabel(state) + "）")
                : ("接收端会话仍在（" + safe(reason) + "），仅同步位置 " + fmtTime(posMs));
        long elapsed = Math.max(0L, System.currentTimeMillis() - restoreStartedAt);
        String label = restoreSourceLabel();
        lastRestoreResult = "ok";
        lastRestoreSource = label;
        lastRestoreElapsedMs = elapsed;
        lastRestoreAt = System.currentTimeMillis();
        lastRestoreMessage = "上次投屏恢复成功：" + label + " · 进度 " + fmtTime(posMs)
                + " · 耗时 " + formatElapsed(elapsed) + (reloaded ? " · 已重新下发" : " · 已同步会话");
        if (!safe(restoreExtraNotice).isEmpty()) {
            lastRestoreMessage += " · " + restoreExtraNotice;
            lastRecoveryInfo = lastRecoveryInfo + "（" + restoreExtraNotice + "）";
        }
        Log.i(TAG, "restore success gen=" + g + " reloaded=" + reloaded + " decision=" + decision
                + " pos=" + posMs + " elapsed=" + elapsed
                + (safe(restoreExtraNotice).isEmpty() ? "" : " fallback=" + restoreExtraNotice)
                + (restorePrefetchPending ? " prefetchPending=true" : ""));
        attachEvents(g);
        startPolling(g);
        if (d != null) refreshVolumeAsync(g, d);
        // 3.5.169：进程重建后若仍为「本集播完停止」，恢复后立即清除接收端可能残留的 Next 预载并保持屏蔽。
        if (isSleepEndOfItemRuntime()) {
            boolean applied = applySleepEndItemModeToBridge(true);
            Log.i(TAG, "restore sleep end_of_item armed bridgeApplied=" + applied + " gen=" + g);
        }
        notifyNotice("已恢复上次投屏 · " + (title.isEmpty() ? label : title));
        notifyState();
        updateNotification(true);
        updateDiag();
        maybeSaveActiveSnapshot(true);
    }

    /** 3.5.153：当前会话键（设备 + 直连/代理 + 当前 URL + 队列索引/内容），用于重放预载时防旧任务覆盖。 */
    private String restoreSessionKey() {
        DlnaSender.Device d = device;
        String curUrl = directMode
                ? (currentInfo != null ? safe(currentInfo.url) : safe(sourceUrl))
                : (session != null ? safe(session.url) : safe(sourceUrl));
        return safe(d == null ? "" : d.udn) + "|" + (directMode ? "d" : "p") + "|" + curUrl
                + "|" + histPlaylistIndex + "|" + (histQueue == null ? 0 : histQueue.hashCode());
    }

    private static String restorePortalPortOf(String url) {
        if (url == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^https?://[^/:]+:(\\d+)/").matcher(url.trim());
        return m.find() ? m.group(1) : "";
    }

    private static String restoreHostOf(String url) {
        try { return new java.net.URL(url).getHost(); } catch (Throwable e) { return ""; }
    }

    /** 恢复重下成功后，若 bridge 未附着（未同步下发 Next），把当前会话与 Next 预载暂存待执行队列。 */
    void maybeEnqueueRestorePrefetch(CastActiveSessionStore.Snapshot snap, DlnaSender.Device d) {
        if (!active || !directMode || snap == null || d == null) return;
        // 3.5.169：本集播完模式恢复期间不得重新预载下一项，否则接收端自然结束会直接切集。
        if (isSleepEndOfItemRuntime()) {
            restorePrefetchQueue.cancelAll();
            restorePrefetchPending = false;
            restorePrefetchMessage = "";
            Log.i(TAG, "restore prefetch skipped: sleep end_of_item active gen=" + gen);
            return;
        }
        String nextRel = safe(snap.nextRel).replace('\\', '/').trim();
        while (nextRel.startsWith("/")) nextRel = nextRel.substring(1);
        if (nextRel.isEmpty()) return;
        String curRel = safe(snap.histPath).replace('\\', '/').trim();
        while (curRel.startsWith("/")) curRel = curRel.substring(1);
        if (nextRel.equals(curRel)) return;
        File nf = LanCastBridge.shareFileForRel(getApplicationContext(), nextRel);
        if (nf == null || !nf.isFile()) return;
        String curUrl = currentInfo != null ? safe(currentInfo.url) : safe(sourceUrl);
        int port = 0;
        try { port = Integer.parseInt(restorePortalPortOf(curUrl)); } catch (Throwable ignored) {}
        restorePrefetchQueue.enqueue(gen, restoreSessionKey(), safe(d.udn), nextRel, safe(snap.nextTitle),
                safe(snap.nextUrl), safe(snap.nextKind), true, restoreHostOf(curUrl), port, curUrl,
                System.currentTimeMillis());
        restorePrefetchPending = true;
        restorePrefetchMessage = "正在恢复预载";
        Log.i(TAG, "restore prefetch queued gen=" + gen + " nextRel=" + nextRel + " waiting bridge attach");
    }

    static boolean hasPendingRestorePrefetch() {
        return restorePrefetchPending && !restorePrefetchQueue.isEmpty();
    }

    static DlnaSender.Device currentReplayDevice() {
        CastService s = instance;
        if (s == null || !s.active) return null;
        return s.device;
    }

    /**
     * 3.5.153：由 LanCastBridge 附着/状态查询触发，重放恢复期暂存的 Next 预载。
     * 代次/会话键/UDN 任一不匹配即作废旧任务；bridge 未处理或瞬时网络失败时保留待重放（不清 Next）。
     */
    static boolean replayPendingRestorePrefetch() {
        CastRestorePrefetchQueue.Request req = restorePrefetchQueue.peek();
        if (req == null) return false;
        CastService s = instance;
        if (s == null) return false;
        return s.replayPendingRestorePrefetchInternal(req);
    }

    private boolean replayPendingRestorePrefetchInternal(CastRestorePrefetchQueue.Request req) {
        if (!active || req.gen != gen || device == null || !directMode || isSleepEndOfItemRuntime()) {
            if (isSleepEndOfItemRuntime()) Log.i(TAG, "restore prefetch replay skipped: sleep end_of_item active");
            restorePrefetchQueue.cancelAll();
            restorePrefetchPending = false;
            restorePrefetchMessage = "";
            notifyState();
            updateNotification(false);
            updateDiag();
            return false;
        }
        long now = System.currentTimeMillis();
        String key = restoreSessionKey();
        String udn = safe(device.udn);
        if (!restorePrefetchQueue.replayable(req, gen, key, udn, now, RESTORE_PREFETCH_MAX_AGE_MS)) {
            // 代次/会话/队列入队后已变化：旧任务作废，避免覆盖新投屏/编辑后的队列。
            restorePrefetchQueue.invalidate(req);
            restorePrefetchPending = false;
            restorePrefetchMessage = "";
            Log.i(TAG, "restore prefetch canceled (stale gen/session) gen=" + gen + " reqGen=" + req.gen);
            notifyState();
            updateNotification(false);
            updateDiag();
            return false;
        }
        boolean handled = false;
        for (Listener l : new ArrayList<>(listeners)) {
            try {
                if (l.onRestorePrefetchReplay(req)) { handled = true; break; }
            } catch (Throwable ignored) {
            }
        }
        if (!handled) {
            Log.i(TAG, "restore prefetch waiting bridge attach gen=" + gen + " rel=" + req.nextRel);
            return false;
        }
        restorePrefetchQueue.takeIfReplayable(req, gen, key, udn, now, RESTORE_PREFETCH_MAX_AGE_MS);
        restorePrefetchPending = false;
        restorePrefetchMessage = "";
        Log.i(TAG, "restore prefetch replayed gen=" + gen + " rel=" + req.nextRel);
        notifyState();
        updateNotification(false);
        updateDiag();
        return true;
    }

    private Snapshot snapshotInternal() {
        Snapshot s = new Snapshot();
        s.active = active && device != null;
        DlnaSender.Device d = device;
        if (d != null) {
            s.deviceName = d.displayName();
            s.deviceIp = d.ip == null ? "" : d.ip;
        }
        s.proxyPort = active ? proxy.port() : 0;
        s.state = state == null ? "" : state;
        s.eventsHint = eventsHint == null ? "" : eventsHint;
        s.title = title == null ? "" : title;
        s.sourceUrl = sourceUrl == null ? "" : sourceUrl;
        s.pageUrl = pageUrl == null ? "" : pageUrl;
        s.sessionId = session != null ? session.sessionId : "";
        s.lastError = lastError == null ? "" : lastError;
        s.posMs = Math.max(0, posMs);
        s.durMs = Math.max(0, durMs);
        s.updatedAt = System.currentTimeMillis();
        s.muted = muted;
        s.autoNextActive = autoNextActive;
        s.hasNext = pageHasNext && canNextAction();
        s.direct = directMode;
        s.mime = directMode ? directMime : "";
        // 3.5.168/3.5.169：睡眠定时状态（通知/迷你条/LanPortal 轮询共用；时长模式剩余按墙钟实时计算，本集播完模式无截止时间）。
        long sleepNow = s.updatedAt;
        if (CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode)) {
            s.sleepTimerActive = true;
            s.sleepEndOfItem = true;
            s.sleepMode = CastSleepTimerPolicy.MODE_END_OF_ITEM;
            s.sleepDeadlineMs = 0L;
            s.sleepMinutes = 0;
            s.sleepRemainMs = 0L;
            s.sleepStatusText = CastSleepTimerPolicy.END_OF_ITEM_STATUS;
        } else if (sleepDeadlineMs > 0) {
            s.sleepTimerActive = true;
            s.sleepEndOfItem = false;
            s.sleepMode = CastSleepTimerPolicy.MODE_DURATION;
            s.sleepDeadlineMs = sleepDeadlineMs;
            s.sleepMinutes = sleepMinutes;
            s.sleepRemainMs = CastSleepTimerPolicy.remainingMs(sleepDeadlineMs, sleepNow);
            s.sleepStatusText = CastSleepTimerPolicy.statusText(sleepDeadlineMs, sleepNow);
        }
        s.sleepSessionKey = safe(sleepSessionKey);
        s.volume = directImageMode() ? -1 : volume;
        s.volumeKnown = !directImageMode() && volumeKnown;
        s.volumeError = directImageMode() ? "" : (volumeError == null ? "" : volumeError);
        s.seekPending = seekPending && !directImageMode();
        s.seekPendingTargetMs = s.seekPending ? seekPendingTarget : -1;
        s.seekError = directImageMode() ? "" : (seekError == null ? "" : seekError);
        s.canSeek = CastSeekPolicy.canSeek(active && device != null, directImageMode(), durMs);
        s.canPause = active && device != null && !directImageMode();
        s.canVolume = active && device != null && !directImageMode()
                && device.rcControlUrl != null && !device.rcControlUrl.isEmpty()
                && !volumeUnsupported;
        // 3.5.140：断线重连状态回显。
        s.reconnecting = reconnecting;
        s.retryCount = retryCount;
        s.reconnectWindowMs = RECONNECT_WINDOW_MS;
        if (reconnecting) {
            long elapsed = System.currentTimeMillis() - reconnectStartedAt;
            s.reconnectRemainMs = Math.max(0, RECONNECT_WINDOW_MS - elapsed);
        } else {
            s.reconnectRemainMs = 0;
        }
        s.nextPageUrl = nextClueUrl == null ? "" : nextClueUrl;
        s.backgroundNext = backgroundNextActive;
        // 3.5.154：后台连续自动连播（多集链）状态与中文提示。
        s.chainActive = chain.chainActive;
        s.chainSession = chain.chainSession;
        s.chainStopped = chain.chainStopped;
        s.chainCount = chain.consecutiveCount;
        s.chainMessage = chain.message == null ? "" : chain.message;
        s.chainNextTitle = chain.nextTitle == null ? "" : chain.nextTitle;
        s.chainNextEpisode = chain.nextEpisode == null ? "" : chain.nextEpisode;
        s.chainNextPageUrl = chain.nextPageUrl == null ? "" : chain.nextPageUrl;
        s.resumedFromMs = Math.max(0, resumedFromMs);
        s.startMsApplied = startMsApplied;
        s.startMsIgnored = startMsIgnored;
        s.startMsNote = startMsNote == null ? "" : startMsNote;
        // 3.5.152：进程重建恢复状态/结果回显（面板/迷你条/诊断）。
        s.restoring = restoring;
        s.restoreResult = lastRestoreResult == null ? "none" : lastRestoreResult;
        s.restoreMessage = lastRestoreMessage == null ? "" : lastRestoreMessage;
        s.restoreSource = lastRestoreSource == null ? "" : lastRestoreSource;
        s.restoreElapsedMs = lastRestoreElapsedMs;
        s.restoringPrefetch = restorePrefetchPending && !restorePrefetchQueue.isEmpty();
        s.restorePrefetchMessage = s.restoringPrefetch ? "正在恢复预载" : "";
        if (s.active) {
            lastDeviceName = s.deviceName;
            lastDeviceIp = s.deviceIp;
            lastProxyPort = s.proxyPort;
            lastState = s.state;
            lastEventsHint = s.eventsHint;
            lastTitle = s.title;
            lastSessionId = s.sessionId;
        }
        return s;
    }

    private String buildDiagInternal() {
        if (active) {
            Snapshot s = snapshotInternal();
            return formatDiag(s.active ? "投屏中" : "未投屏", s.deviceName, s.deviceIp, s.proxyPort,
                    s.state, s.eventsHint, s.title, s.sessionId, lastError, lastEndReason);
        }
        if (lastDeviceName.isEmpty() && lastDeviceIp.isEmpty() && lastEndReason.isEmpty() && lastError.isEmpty()) {
            String old = lastDiag;
            return old == null || old.isEmpty() ? "当前没有投屏会话。" : old;
        }
        return formatDiag("未投屏", lastDeviceName, lastDeviceIp, lastProxyPort,
                lastState, lastEventsHint, lastTitle, lastSessionId, lastError, lastEndReason);
    }

    private String formatDiag(String status, String devName, String devIp, int port,
                              String st, String hint, String t, String sid, String err, String endReason) {
        StringBuilder sb = new StringBuilder();
        sb.append("投屏诊断（3.5.120）\n");
        sb.append("状态：").append(status);
        if (st != null && !st.isEmpty()) sb.append(" · ").append(stateLabel(st));
        sb.append("\n设备：").append(devName == null || devName.isEmpty() ? "无" : devName);
        if (devIp != null && !devIp.isEmpty()) sb.append("（").append(devIp).append("）");
        sb.append("\n手机代理端口：").append(port > 0 ? String.valueOf(port) : (directMode ? "直连 URL（内网共享文件）" : "未开启"));
        if (sid != null && !sid.isEmpty()) sb.append("\n会话 ID：").append(sid);
        sb.append("\n控制方式：").append(hint == null || hint.isEmpty() ? "未连接" : hint);
        if (t != null && !t.isEmpty()) sb.append("\n片名：").append(t);
        sb.append("\n最近一次错误：").append(err == null || err.isEmpty() ? "无" : err);
        if (endReason != null && !endReason.isEmpty()) sb.append("\n最近结束原因：").append(endReason);
        if (lastRecoveryInfo != null && !lastRecoveryInfo.isEmpty()) sb.append("\n会话恢复：").append(lastRecoveryInfo);
        if (lastRestoreMessage != null && !lastRestoreMessage.isEmpty()) sb.append("\n上次恢复：").append(lastRestoreMessage);
        if (restorePrefetchPending && !restorePrefetchQueue.isEmpty()) {
            CastRestorePrefetchQueue.Request r = restorePrefetchQueue.peek();
            sb.append("\n恢复预载：正在恢复预载（待 Bridge 附着后重放")
                    .append(r == null ? "" : " " + safe(r.nextRel)).append("）");
        }
        if (chain != null) {
            if (chain.message != null && !chain.message.isEmpty()) {
                sb.append("\n后台连播：").append(chain.message);
            }
            if (chain.consecutiveCount > 0) {
                sb.append("\n已连续自动连播：").append(chain.consecutiveCount).append(" 集");
            }
            if (chain.nextPageUrl != null && !chain.nextPageUrl.isEmpty()) {
                sb.append("\n下一集线索：").append(chain.nextPageUrl);
            }
        }
        return sb.toString();
    }

    private void updateDiag() {
        DlnaSender.Device d = device;
        String dn = d != null ? d.displayName() : lastDeviceName;
        String di = d != null ? d.ip : lastDeviceIp;
        int port = active ? proxy.port() : lastProxyPort;
        String st = active ? state : lastState;
        String hint = active ? eventsHint : lastEventsHint;
        String t = active ? title : lastTitle;
        String sid = active && session != null ? session.sessionId : lastSessionId;
        String dText = formatDiag(active ? "投屏中" : "未投屏", dn, di, port, st, hint, t, sid,
                lastError, lastEndReason);
        lastDiag = dText;
    }

    private void saveLastDevice(DlnaSender.Device d) {
        if (d == null) return;
        try { CastFailureStore.clearForDevice(this, d); } catch (Throwable ignored) {}
        try {
            SharedPreferences sp = getSharedPreferences(CAST_PREF, MODE_PRIVATE);
            sp.edit()
                    .putString("lastUdn", d.udn == null ? "" : d.udn)
                    .putString("lastIp", d.ip == null ? "" : d.ip)
                    .putString("lastName", d.displayName())
                    .putLong("lastAt", System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
        }
        updateDiag();
    }

    private DlnaSender.MediaInfo newInfoForSwitch(String url, String kind, String title,
                                                  String pg, long pos, long dur) {
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = url == null ? "" : url;
        info.kind = kind == null ? "" : kind;
        info.title = title == null ? "" : title;
        info.pageUrl = pg == null ? "" : pg;
        info.currentMs = Math.max(0, pos);
        info.durationMs = Math.max(0, dur);
        // 3.5.134：切换设备（同一视频）保留当前字幕选择；新一集由上层 MediaInfo 重新携带。
        if (currentInfo != null) {
            info.subtitleUrl = currentInfo.subtitleUrl;
            info.subtitleName = currentInfo.subtitleName;
            info.subtitleMime = currentInfo.subtitleMime;
            info.subtitleLang = currentInfo.subtitleLang;
            info.subtitleEncoding = currentInfo.subtitleEncoding;
        }
        return info;
    }

    private static boolean sameDevice(DlnaSender.Device a, DlnaSender.Device b) {
        if (a == null || b == null) return false;
        if (a.udn != null && !a.udn.isEmpty() && b.udn != null && !b.udn.isEmpty()) {
            return a.udn.equalsIgnoreCase(b.udn);
        }
        return a.ip != null && a.ip.equals(b.ip) && a.displayName().equals(b.displayName());
    }

    // ------------------------------------------------------------------
    // Notification
    // ------------------------------------------------------------------

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "投屏到设备",
                NotificationManager.IMPORTANCE_DEFAULT);
        ch.setShowBadge(false);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        ch.setDescription("正在投屏到电视/盒子时保持会话运行");
        nm.createNotificationChannel(ch);
    }

    /**
     * 3.5.162：通知正文唯一来源（updateNotification 与 buildNotification 共用，避免 3.5.140 的
     * buildNotification 丢掉重连 override 文案）。重连中显示「连接中断，正在重连…（约 Ns）」；
     * 恢复后 6s 内以「已重新连接」替代状态词，进度/代理/自动连播信息保留；标题保持「正在投屏到 <设备>」。
     */
    private String notificationBody() {
        long sleepNow = System.currentTimeMillis();
        String sleepTextNow = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode)
                ? CastSleepTimerPolicy.END_OF_ITEM_STATUS
                : (sleepDeadlineMs > 0 ? CastSleepTimerPolicy.statusText(sleepDeadlineMs, sleepNow) : "");
        String sleepSuffix = sleepTextNow.isEmpty() ? "" : " · " + sleepTextNow;
        String sleepFeedbackNow = "";
        if (sleepActionFeedback != null && !sleepActionFeedback.isEmpty()) {
            long fbAge = sleepNow - sleepActionFeedbackAtMs;
            if (fbAge >= 0L && fbAge <= 5500L) sleepFeedbackNow = " · " + sleepActionFeedback;
        }
        if (restoring) return "正在恢复上次投屏…" + sleepSuffix + sleepFeedbackNow;
        if (reconnecting) {
            long remain = reconnectRemainSeconds();
            return "连接中断，正在重连…" + (remain > 0 ? "（约 " + remain + "s）" : "") + sleepSuffix + sleepFeedbackNow;
        }
        StringBuilder sb = new StringBuilder();
        long now = System.currentTimeMillis();
        boolean justReconnected = reconnectedAtMs > 0 && now >= reconnectedAtMs && now - reconnectedAtMs <= 6_000L;
        sb.append(justReconnected ? "已重新连接" : stateLabel(state));
        if (durMs > 0) {
            sb.append(" · ").append(fmtTime(posMs)).append(" / ").append(fmtTime(durMs));
        } else if (posMs > 0) {
            sb.append(" · ").append(fmtTime(posMs));
        }
        if (CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode)) {
            sb.append(" · ").append(CastSleepTimerPolicy.END_OF_ITEM_STATUS);
        } else if (sleepDeadlineMs > 0) {
            sb.append(" · ").append(CastSleepTimerPolicy.statusText(sleepDeadlineMs, now));
        }
        sb.append(sleepFeedbackNow);
        int port = proxy.port();
        if (port > 0) sb.append(" · 代理 :").append(port);
        if (chain != null && chain.message != null && !chain.message.isEmpty()) {
            sb.append(" · ").append(chain.message);
        }
        return sb.toString();
    }

    private void updateNotification(boolean force) {
        if (!active) return;
        long now = System.currentTimeMillis();
        String devName = device != null ? device.displayName() : "设备";
        String t = restoring ? "正在恢复上次投屏…" : "正在投屏到 " + devName;
        String text = notificationBody();
        String stateKey = restoring ? "RESTORING" : upper(state);
        boolean canNext = canNextAction();
        // 3.5.140：断线重连期间通知栏显示重连提示，不显示本地进度。
        if (reconnecting && !restoring) {
            long remain = reconnectRemainSeconds();
            text = "连接中断，正在重连…" + (remain > 0 ? "（约 " + remain + "s）" : "");
        }
        // 3.5.117：状态/进度/下一集按钮可见性变化必须同步刷新，不受 1.5s 节流阻挡
        boolean structural = !stateKey.equals(lastNotifState) || canNext != lastNotifCanNext || reconnecting || restoring;
        if (!force && !structural && t.equals(lastNotifTitle) && text.equals(lastNotifText)) {
            return;
        }
        lastNotifAt = now;
        lastNotifTitle = t;
        lastNotifText = text;
        lastNotifState = stateKey;
        lastNotifCanNext = canNext;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFY_ID, buildNotification());
            updateDiag();
        } catch (Throwable ignored) {
        }
    }

    private Notification buildNotification() {
        ensureChannel();
        String devName = device != null ? device.displayName() : "设备";
        String text = notificationBody();

        /* 点击通知回到 App：播放页投屏回 SiteView；LanPortal 共享文件投屏回 App 主界面 */
        Intent open;
        if (directMode) {
            open = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (open == null) open = new Intent(this, SiteView.class);
        } else {
            open = new Intent(this, SiteView.class);
            open.setAction(Intent.ACTION_VIEW);
            String pg = pageUrl == null || pageUrl.isEmpty() ? "http://127.0.0.1:8091/" : pageUrl;
            try { open.setData(Uri.parse(pg)); } catch (Throwable ignored) {}
        }
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        boolean paused = "PAUSED_PLAYBACK".equals(upper(state));

        // 3.5.117：通知栏控制：暂停/继续（随状态切换文案与图标）、下一集（有下一集且可切换时显示）、停止投屏
        Intent pause = new Intent(this, CastService.class).setAction(ACTION_TOGGLE_PAUSE);
        PendingIntent pausePi = PendingIntent.getService(this, 2, pause, piFlags);
        Notification.Action pauseAction = new Notification.Action.Builder(
                Icon.createWithResource(this, paused ? R.drawable.ic_ui_play : R.drawable.ic_ui_pause),
                paused ? "继续" : "暂停", pausePi).build();

        Intent next = new Intent(this, CastService.class).setAction(ACTION_NEXT);
        PendingIntent nextPi = PendingIntent.getService(this, 3, next, piFlags);
        Notification.Action nextAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_next), "下一集", nextPi).build();

        Intent stop = new Intent(this, CastService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop, piFlags);
        Notification.Action stopAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_stop), "停止投屏", stopPi).build();

        // 3.5.168：通知栏「定时停止」入口——打开 MainActivity 的定时停止弹窗（预设/自定义/取消）。
        Intent sleepIntent = new Intent(this, MainActivity.class);
        sleepIntent.setAction(Intent.ACTION_VIEW);
        sleepIntent.putExtra(EXTRA_SHOW_SLEEP_DIALOG, true);
        sleepIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent sleepPi = PendingIntent.getActivity(this, 4, sleepIntent, piFlags);
        Notification.Action sleepAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_clock), "定时停止", sleepPi).build();

        // 3.5.171：通知栏快捷动作——墙钟定时「加时 15 分钟」「取消定时」；EOI 显示「取消播完停止」。
        Intent sleepExtend = new Intent(this, CastService.class).setAction(ACTION_SLEEP_EXTEND);
        PendingIntent sleepExtendPi = PendingIntent.getService(this, 5, sleepExtend, piFlags);
        Notification.Action sleepExtendAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_add), "加时 15 分钟", sleepExtendPi).build();
        Intent sleepCancel = new Intent(this, CastService.class).setAction(ACTION_SLEEP_CANCEL);
        PendingIntent sleepCancelPi = PendingIntent.getService(this, 6, sleepCancel, piFlags);
        Notification.Action sleepCancelAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_close), "取消定时", sleepCancelPi).build();
        Notification.Action sleepEoiCancelAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_ui_close), "取消播完停止", sleepCancelPi).build();
        boolean sleepEoi = CastSleepTimerPolicy.MODE_END_OF_ITEM.equals(sleepMode);
        boolean sleepDuration = sleepDeadlineMs > 0;

        String nTitle = restoring ? "正在恢复上次投屏…" : "正在投屏到 " + devName;
        if (restoring) {
            Notification.Builder rb = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this));
            return rb.setContentTitle(nTitle)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setSubText("AgentOS 投屏")
                    .setColor(0xFF3468F5)
                    .setColorized(false)
                    .setSmallIcon(R.drawable.ic_stat_agentos)
                    .setOngoing(true)
                    .setShowWhen(false)
                    .setOnlyAlertOnce(true)
                    .setContentIntent(contentPi)
                    .setCategory(Notification.CATEGORY_TRANSPORT)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .build();
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setContentTitle(nTitle)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setSubText("AgentOS 投屏")
                .setColor(0xFF3468F5)
                .setColorized(false)
                .setSmallIcon(R.drawable.ic_stat_agentos)
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPi)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        b.addAction(pauseAction);
        if (canNextAction()) b.addAction(nextAction);
        if (sleepDuration) {
            b.addAction(sleepExtendAction);
            b.addAction(sleepCancelAction);
        } else if (sleepEoi) {
            b.addAction(sleepEoiCancelAction);
        } else {
            b.addAction(sleepAction);
        }
        b.addAction(stopAction);
        return b.build();
    }

    private static String stateLabel(String st) {
        String up = upper(st);
        if ("PLAYING".equals(up)) return "正在播放";
        if ("PAUSED_PLAYBACK".equals(up)) return "已暂停";
        if ("TRANSITIONING".equals(up)) return "缓冲中…";
        if ("STOPPED".equals(up)) return "已停止";
        if ("NO_MEDIA_PRESENT".equals(up)) return "无媒体";
        return "已连接";
    }

    // ------------------------------------------------------------------
    // Locks / helpers
    // ------------------------------------------------------------------

    private void acquireLocks() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                if (wakeLock == null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "agentos:cast");
                    wakeLock.setReferenceCounted(false);
                }
                if (!wakeLock.isHeld()) wakeLock.acquire();
            }
        } catch (Throwable ignored) {
        }
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) {
                if (wifiLock == null) {
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL, "agentos:cast");
                    wifiLock.setReferenceCounted(false);
                }
                if (!wifiLock.isHeld()) wifiLock.acquire();
            }
        } catch (Throwable ignored) {
        }
    }

    private void releaseLocks() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Throwable ignored) {
        }
        try {
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (Throwable ignored) {
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String upper(String s) {
        return s == null ? "" : s.toUpperCase(Locale.US);
    }

    private static String fmtTime(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
}