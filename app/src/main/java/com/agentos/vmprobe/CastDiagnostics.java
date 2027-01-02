package com.agentos.vmprobe;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.5.174：主 App 投屏诊断数据的 Android 采集层。
 *
 * <p>只读取白名单字段并交给纯 JVM {@link CastDiagnosticsPolicy} 生成脱敏报告；不读取 SSID、定位、
 * IMEI 或剪贴板；采集与接收端查询应始终在后台线程调用（由界面/LanPortal 线程自行保证）。
 */
final class CastDiagnostics {

    private CastDiagnostics() {
    }

    static final String RECENT_SENDERS_NOTE =
            "接收端 1.0.37/38 未开放最近来源 HTTP 读取接口（保持无协议改动），请在接收端首页查看「最近投屏设备」。";

    static String generate(Context ctx) {
        return CastDiagnosticsPolicy.build(collect(ctx));
    }

    static CastDiagnosticsPolicy.Input collect(Context ctx) {
        CastDiagnosticsPolicy.Input in = new CastDiagnosticsPolicy.Input();
        if (ctx == null) return in;
        Context app = ctx.getApplicationContext() == null ? ctx : ctx.getApplicationContext();
        long now = System.currentTimeMillis();
        in.nowMs = now;
        try {
            PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            in.appVersion = pi.versionName == null ? "" : pi.versionName;
            in.appVersionCode = String.valueOf(pi.versionCode);
        } catch (Throwable ignored) {
        }
        String man = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        in.deviceModel = (man + " " + model).trim();
        in.androidVersion = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE;
        in.androidApi = Build.VERSION.SDK_INT;
        in.lanIp = lanIp();

        JSONObject s = null;
        try {
            String sj = LanCastBridge.statusJson(app);
            if (sj != null && !sj.trim().isEmpty()) s = new JSONObject(sj);
        } catch (Throwable ignored) {
            s = null;
        }
        if (s != null) fillStatus(app, in, s, now);
        else fillInterruptedFallback(app, in);

        // 中断续播上下文（状态 JSON 未给出时回退直接读持久化快照）。
        if (!in.interrupted.present) fillInterruptedFallback(app, in);

        // 历史摘要：最多取 10 条；损坏/空历史返回空列表安全降级。
        try {
            List<CastHistoryStore.Entry> entries = CastHistoryStore.listSync(app, CastDiagnosticsPolicy.MAX_HISTORY);
            if (entries != null) {
                for (CastHistoryStore.Entry e : entries) {
                    if (e == null) continue;
                    CastDiagnosticsPolicy.HistoryItem h = new CastDiagnosticsPolicy.HistoryItem();
                    h.atMs = e.startAt > 0 ? e.startAt : e.endAt;
                    h.kind = e.kind == null ? "" : e.kind;
                    h.result = e.result == null ? "" : e.result;
                    String dn = e.deviceName == null ? "" : e.deviceName.trim();
                    String dip = e.deviceIp == null ? "" : e.deviceIp.trim();
                    h.device = !dn.isEmpty() ? (dip.isEmpty() ? dn : dn + "（" + dip + "）") : dip;
                    h.title = e.title == null ? "" : e.title;
                    h.path = e.path == null ? "" : e.path;
                    h.posMs = e.positionMs;
                    h.durMs = e.mediaDurationMs;
                    in.history.add(h);
                }
            }
        } catch (Throwable ignored) {
        }

        // 设备列表：优先复用 15s 缓存；缓存为空时才在后台触发一次发现（含手动/别名/在线/延迟/收藏/失败标记）。
        List<LanCastBridge.DeviceInfo> infos = null;
        try {
            infos = LanCastBridge.cachedDeviceInfos();
            if (infos == null || infos.isEmpty()) infos = LanCastBridge.discover(app, false, false);
        } catch (Throwable ignored) {
            infos = null;
        }
        Map<String, String> keyNames = new HashMap<>();
        if (infos != null) {
            for (LanCastBridge.DeviceInfo i : infos) {
                if (i == null) continue;
                CastDiagnosticsPolicy.DeviceItem d = new CastDiagnosticsPolicy.DeviceItem();
                String disp = i.displayName == null ? "" : i.displayName.trim();
                String nm = i.name == null ? "" : i.name.trim();
                d.name = !nm.isEmpty() ? nm : disp;
                d.alias = i.alias == null ? "" : i.alias.trim();
                d.ip = i.ip == null ? "" : i.ip.trim();
                d.online = i.online;
                d.latencyMs = i.latencyMs;
                d.manual = i.manual;
                d.lastUsed = i.lastUsed;
                d.lastUsedAt = i.lastUsedAt;
                boolean fav = i.favorite;
                if (!fav) {
                    try {
                        fav = CastManualStore.isFavoriteKey(app, i.udn);
                    } catch (Throwable ignored) {
                    }
                }
                d.favorite = fav;
                String tag = i.failureTag == null ? "" : i.failureTag.trim();
                if (tag.isEmpty()) {
                    try {
                        tag = CastFailureStore.tagForInfo(app, i, now);
                    } catch (Throwable ignored) {
                    }
                }
                d.failureTag = tag == null ? "" : tag;
                in.devices.add(d);
                String label = d.alias.isEmpty() ? d.name : d.alias;
                if (label.isEmpty()) label = d.ip;
                if (!label.isEmpty()) {
                    for (String k : new String[]{i.udn, i.location, i.addr, i.ip}) {
                        if (k != null && !k.trim().isEmpty()) {
                            keyNames.put(k.trim().toLowerCase(Locale.ROOT), label);
                        }
                    }
                }
            }
        }

        // 最近失败设备记录（7 天内，已过期/损坏由存储层安全降级）。
        try {
            Map<String, CastFailureHintPolicy.FailureRecord> map = CastFailureStore.snapshot(app, now);
            if (map != null) {
                for (Map.Entry<String, CastFailureHintPolicy.FailureRecord> en : map.entrySet()) {
                    CastFailureHintPolicy.FailureRecord r = en.getValue();
                    if (r == null) continue;
                    CastDiagnosticsPolicy.FailureItem f = new CastDiagnosticsPolicy.FailureItem();
                    String key = en.getKey() == null ? "" : en.getKey();
                    String named = keyNames.get(key.toLowerCase(Locale.ROOT));
                    f.device = named == null || named.isEmpty() ? key : named;
                    f.type = r.type == null ? "" : r.type;
                    f.atMs = r.atMs;
                    f.count = Math.max(1, r.count);
                    in.failures.add(f);
                }
            }
        } catch (Throwable ignored) {
        }

        // 接收端 player-prefs：可达时读取；无活动视频/旧端/离线分别以中文降级。
        try {
            LanCastBridge.ReceiverPrefsResult pr = LanCastBridge.receiverPrefs(app, "get", "", "");
            if (pr == null) {
                in.prefs.state = "unavailable";
                in.prefs.text = "桥接未就绪，未读取接收端设置";
            } else if (pr.ok && pr.supported) {
                in.prefs.state = "ok";
                String ver = pr.version == null || pr.version.trim().isEmpty() ? "版本未知" : pr.version.trim();
                in.prefs.text = "接收端 " + ver
                        + " · 画面比例：" + (pr.videoAspectLabel == null ? "" : pr.videoAspectLabel)
                        + " · 字幕大小：" + (pr.subtitleSizeLabel == null ? "" : pr.subtitleSizeLabel)
                        + " · 字幕背景：" + (pr.subtitleBackgroundLabel == null ? "" : pr.subtitleBackgroundLabel);
            } else if (pr.ok && pr.needsUpgrade) {
                in.prefs.state = "unsupported";
                in.prefs.text = pr.message == null || pr.message.trim().isEmpty()
                        ? CastReceiverPrefsPolicy.OLD_RECEIVER_HINT : pr.message.trim();
            } else {
                in.prefs.state = "unavailable";
                String err = pr.error == null ? "" : pr.error.trim();
                if (err.isEmpty()) err = pr.message == null ? "" : pr.message.trim();
                in.prefs.text = err.isEmpty() ? "当前无活动视频投屏或接收端不可达" : err;
            }
        } catch (Throwable t) {
            in.prefs.state = "unavailable";
            in.prefs.text = "读取接收端设置失败，请稍后重试";
        }

        in.recentSendersNote = RECENT_SENDERS_NOTE;
        return in;
    }

    private static void fillStatus(Context app, CastDiagnosticsPolicy.Input in, JSONObject s, long now) {
        CastDiagnosticsPolicy.Status st = in.status;
        st.active = s.optBoolean("active", false);
        st.paused = s.optBoolean("paused", false);
        st.state = s.optString("state", "");
        st.stateLabel = s.optString("stateText", "");
        st.deviceName = s.optString("device", "");
        st.deviceIp = s.optString("deviceIp", "");
        st.title = s.optString("title", "");
        st.posMs = s.optLong("posMs", 0L);
        st.durMs = s.optLong("durMs", 0L);
        st.volume = s.optInt("volume", -1);
        st.volumeKnown = s.optBoolean("volumeKnown", false);
        st.muted = s.optBoolean("muted", false);
        JSONArray q = s.optJSONArray("queue");
        st.queueCount = q == null ? 0 : q.length();
        st.nextPrefetched = s.optBoolean("nextPrefetched", false);
        st.nextTitle = s.optString("nextTitle", "");
        st.nextRel = s.optString("nextRel", "");
        try {
            st.autoNextActive = CastService.isAutoNextEnabled(app);
        } catch (Throwable ignored) {
        }
        st.sleepActive = s.optBoolean("sleepTimerActive", false);
        st.sleepEndOfItem = s.optBoolean("sleepEndOfItem", false);
        st.sleepMode = s.optString("sleepMode", "");
        st.sleepStatusText = s.optString("sleepStatusText", "");
        st.sleepRemainMs = s.optLong("sleepRemainMs", 0L);
        st.sleepDeadlineMs = s.optLong("sleepDeadlineMs", 0L);
        st.sleepMinutes = s.optInt("sleepMinutes", 0);
        st.lastError = s.optString("lastError", "");

        JSONObject le = s.optJSONObject("lastEnd");
        if (le != null) {
            in.lastEnd.present = true;
            in.lastEnd.reason = le.optString("reason", "");
            in.lastEnd.atMs = le.optLong("at", 0L);
            in.lastEnd.title = le.optString("title", "");
            in.lastEnd.path = le.optString("path", "");
        }
        if (s.optBoolean("interrupted", false)) {
            CastDiagnosticsPolicy.Interrupted ic = in.interrupted;
            ic.present = true;
            ic.title = s.optString("interruptedTitle", "");
            ic.deviceName = s.optString("interruptedDevice", "");
            ic.deviceIp = s.optString("interruptedDeviceIp", "");
            ic.posMs = s.optLong("interruptedPosMs", 0L);
            ic.durMs = s.optLong("interruptedDurMs", 0L);
            ic.atMs = s.optLong("interruptedAt", 0L);
            ic.paused = s.optBoolean("interruptedPaused", false);
            ic.reason = s.optString("interruptedReason", "");
        }
    }

    private static void fillInterruptedFallback(Context app, CastDiagnosticsPolicy.Input in) {
        if (in.interrupted.present) return;
        try {
            CastActiveSessionStore.Snapshot ic = CastService.loadInterruptedSnapshot(app);
            if (ic == null) return;
            in.interrupted.present = true;
            in.interrupted.title = ic.title == null ? "" : ic.title;
            in.interrupted.deviceName = ic.deviceName == null ? "" : ic.deviceName;
            in.interrupted.deviceIp = ic.deviceIp == null ? "" : ic.deviceIp;
            in.interrupted.posMs = ic.posMs;
            in.interrupted.durMs = ic.durMs;
            in.interrupted.atMs = ic.interruptedAtMs;
            in.interrupted.paused = "PAUSED_PLAYBACK".equalsIgnoreCase(ic.rememberedState == null ? "" : ic.rememberedState)
                    || (ic.rememberedState == null || ic.rememberedState.isEmpty())
                    && "PAUSED_PLAYBACK".equalsIgnoreCase(ic.state == null ? "" : ic.state);
            in.interrupted.reason = ic.interruptReason == null ? "" : ic.interruptReason;
        } catch (Throwable ignored) {
        }
    }

    /** 仅取本机局域网 IPv4 地址，不读取 SSID/定位/IMEI/设备识别码。 */
    static String lanIp() {
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            List<String> fallback = new ArrayList<>();
            while (ifs != null && ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (ni == null || ni.isLoopback() || !ni.isUp()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs != null && addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (!(a instanceof Inet4Address)) continue;
                    if (a.isLoopbackAddress() || a.isLinkLocalAddress()) continue;
                    String ip = a.getHostAddress();
                    if (ip == null || ip.trim().isEmpty()) continue;
                    if (a.isSiteLocalAddress()) return ip.trim();
                    fallback.add(ip.trim());
                }
            }
            if (!fallback.isEmpty()) return fallback.get(0);
        } catch (Throwable ignored) {
        }
        return "";
    }
}
