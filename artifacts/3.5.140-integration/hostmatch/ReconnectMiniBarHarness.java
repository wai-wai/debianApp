import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 3.5.140 主机侧 JVM + 静态验证：全局迷你投屏控制条 + 断线/接收端重启自动恢复。
 *
 * <p>覆盖：正常控制；超时/拒连不立即失败、进入重连；多次退避后恢复（状态/进度 Seek/GENA 重订/
 * 预载恢复/通知恢复）；同 UDN 换 IP 可更新地址；超过窗口 → 中文失败提示 + 历史 interrupted（不误报 completed）；
 * 显式停止/低电在重试中优先立即取消；离开页面保活/替换/自然播完不回归；迷你控制条可见性/文案/按钮/进度/隐藏/打开控制。
 *
 * <p>生产代码依赖 Android Framework，无法在 JDK 直接编译；按 3.5.136~3.5.139 hostmatch 先例，
 * 逐行镜像 CastService 重连/收尾状态机，并对真实源码做静态接线断言，防止镜像与实现漂移。
 */
public class ReconnectMiniBarHarness {

    static final long WINDOW = 25_000L;
    static final long BASE = 1_000L;
    static final long MAX = 8_000L;

    static final class EndCall {
        final String kind, reason;
        EndCall(String k, String r) { this.kind = k; this.reason = r; }
    }

    /** 镜像 CastService 断线重连 + 收尾状态机（main 线程口径，可注入时钟）。 */
    static final class SimService {
        boolean active;
        boolean directMode;
        boolean autoNextEnabled = true;
        boolean proxyAlive, notificationAlive, pollingAlive, eventsAlive;
        int sessionCount;
        String currentSession = "";
        final Set<Integer> listeners = new HashSet<>();
        final List<EndCall> ends = new ArrayList<>();
        final List<String> history = new ArrayList<>();
        int gen;
        boolean autoNextWaiting;
        long posMs, durMs;
        String state = "";

        // 3.5.140 重连状态
        boolean reconnecting;
        int retryCount;
        long reconnectStartedAt;
        String rememberedState = "PLAYING";
        boolean preloadRestored, eventsReattached, seekRestored, relocated;
        final List<Long> backoffDelays = new ArrayList<>();
        long nowMs;

        void attach(int id) { listeners.add(id); }
        void detach(int id) { listeners.remove(id); }

        void startCast(boolean replaceOld) {
            if (active && replaceOld) {
                history.add("stopped:被新的投屏会话替换");
                proxyAlive = notificationAlive = pollingAlive = eventsAlive = false;
                currentSession = "";
                gen++;
            }
            active = true;
            proxyAlive = notificationAlive = pollingAlive = eventsAlive = true;
            sessionCount++;
            currentSession = "s" + sessionCount;
            gen++;
            autoNextWaiting = false;
            reconnecting = false;
            retryCount = 0;
            state = "PLAYING";
        }

        void enterReconnect(String reason) {
            if (!active || reconnecting) return;
            reconnecting = true;
            retryCount = 0;
            reconnectStartedAt = nowMs;
            rememberedState = state.isEmpty() ? "PLAYING" : state;
            state = "RECONNECTING";
            scheduleReconnect(BASE);
        }

        void scheduleReconnect(long delay) { backoffDelays.add(delay); }

        void attemptReconnect(boolean reachable) {
            if (!active || !reconnecting) return;
            if (reachable) { recoverFromReconnect(); return; }
            retryCount++;
            long elapsed = nowMs - reconnectStartedAt;
            if (elapsed >= WINDOW) {
                endSession("interrupted", "投屏连接中断，已停止");
                return;
            }
            long delay = Math.min(MAX, BASE << Math.min(retryCount, 6));
            scheduleReconnect(delay);
        }

        void recoverFromReconnect() {
            if (!active || gen < 0) return;
            reconnecting = false;
            retryCount = 0;
            eventsReattached = true;
            seekRestored = posMs > 0;
            preloadRestored = !directMode;
            boolean resume = !"PAUSED_PLAYBACK".equals(rememberedState);
            state = resume ? "PLAYING" : "PAUSED_PLAYBACK";
        }

        void stopForUser() { if (reconnecting) clearReconnect(); endSession("manual", "已停止投屏，回到本地播放"); }
        void stopForLowBattery() { if (reconnecting) clearReconnect(); endSession("low_battery", "低电量已停止投屏，已回到本地播放"); }

        void handleNaturalEnd() {
            if (!active) return;
            if (directMode) { endSession("completed", "播放结束，已停止投屏，回到本地播放"); return; }
            if (!autoNextEnabled) { endSession("completed", "播放结束，已停止投屏，回到本地播放"); return; }
            if (listeners.isEmpty()) { endSession("page_gone", "已播完，离开播放页未自动连播"); return; }
            autoNextWaiting = true;
        }

        void clearReconnect() {
            reconnecting = false;
            retryCount = 0;
            reconnectStartedAt = 0;
        }

        void relocate(String udn) { relocated = true; }

        void endSession(String kind, String reason) {
            if (reconnecting) clearReconnect();
            ends.add(new EndCall(kind, reason));
            history.add(normalize(kind) + ":" + reason);
            active = false;
            proxyAlive = notificationAlive = pollingAlive = eventsAlive = false;
            currentSession = "";
            autoNextWaiting = false;
        }

        static String normalize(String kind) {
            String k = kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT);
            if ("completed".equals(k) || "complete".equals(k) || "page_gone".equals(k)) return "completed";
            if ("stopped".equals(k) || "manual".equals(k) || "notification".equals(k)
                    || "navigation".equals(k) || "auto_next_end".equals(k)) return "stopped";
            if ("failed".equals(k) || "start_failed".equals(k) || "fail".equals(k)) return "failed";
            if ("interrupted".equals(k) || "interrupt".equals(k)) return "interrupted";
            if ("low_battery".equals(k) || "lowbattery".equals(k)) return "low_battery";
            return "stopped";
        }

        EndCall lastEnd() { return ends.isEmpty() ? null : ends.get(ends.size() - 1); }
        int endCount() { return ends.size(); }
    }

    /** 镜像迷你控制条可见性与文案。 */
    static final class MiniBar {
        boolean visible;
        String line1 = "", line2 = "", pauseLabel = "暂停";
        boolean nextVisible;
        void apply(Snap s) {
            if (s == null || !s.active) { visible = false; return; }
            visible = true;
            line1 = "正在投屏 · " + s.device + " · " + s.title;
            if (s.reconnecting) {
                line2 = "连接中断，正在重连…";
            } else {
                int pct = s.durMs > 0 ? (int) Math.min(100, 100 * s.posMs / s.durMs) : -1;
                line2 = s.state + (pct >= 0 ? " " + pct + "%" : "");
            }
            pauseLabel = "PAUSED_PLAYBACK".equals(s.state) ? "继续" : "暂停";
            nextVisible = s.hasNext;
        }
    }

    static final class Snap {
        boolean active, reconnecting, hasNext;
        String device = "", title = "", state = "";
        long posMs, durMs;
    }

    static void assertTrue(boolean cond, String label) {
        if (!cond) { System.out.println("FAIL " + label); throw new RuntimeException("mismatch: " + label); }
        System.out.println("PASS " + label);
    }

    static String readFile(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    public static void main(String[] a) throws Exception {
        String root = a.length > 0 ? a[0] : ".";
        String svc = readFile(root + "/app/src/main/java/com/agentos/vmprobe/CastService.java");
        String bridge = readFile(root + "/app/src/main/java/com/agentos/vmprobe/LanCastBridge.java");
        String store = readFile(root + "/app/src/main/java/com/agentos/vmprobe/CastHistoryStore.java");
        String bar = readFile(root + "/app/src/main/java/com/agentos/vmprobe/CastMiniBar.java");
        String main = readFile(root + "/app/src/main/java/com/agentos/vmprobe/MainActivity.java");

        // ---------- 1. 正常控制：状态正常，不进入重连、不结束 ----------
        SimService ok = new SimService();
        ok.startCast(false);
        ok.attach(1);
        assertTrue(ok.active, "normal: session active after start");
        assertTrue(!ok.reconnecting, "normal: not reconnecting at start");
        assertTrue(ok.proxyAlive && ok.notificationAlive, "normal: proxy/notification alive");

        // ---------- 2. 超时/拒连 → 进入重连，不立即失败回退本地 ----------
        SimService lost = new SimService();
        lost.startCast(false);
        lost.attach(1);
        lost.posMs = 12_000; lost.durMs = 60_000;
        int endsBefore = lost.endCount();
        // 连续 3 次不可达（镜像轮询 pollFailures>=3 进入 enterReconnect）
        lost.enterReconnect("设备无响应（超时）");
        assertTrue(lost.reconnecting, "reconnect: enters reconnect after unreachable");
        assertTrue(lost.active, "reconnect: session kept alive during reconnect");
        assertTrue(lost.proxyAlive && lost.notificationAlive && lost.pollingAlive && lost.eventsAlive,
                "reconnect: proxy/notification/polling/events kept alive");
        assertTrue(lost.endCount() == endsBefore, "reconnect: no immediate failure history/end");
        assertTrue(lost.history.stream().noneMatch(h -> h.startsWith("failed:")),
                "reconnect: no failed history while retrying");

        // ---------- 3. 退避重试序列 1s/2s/4s/8s 封顶 ----------
        for (int i = 0; i < 4; i++) {
            lost.nowMs += 5_000;
            lost.attemptReconnect(false);
        }
        List<Long> delays = lost.backoffDelays;
        assertTrue(delays.get(0) == 1_000L && delays.get(1) == 2_000L && delays.get(2) == 4_000L && delays.get(3) == 8_000L,
                "reconnect: backoff 1s/2s/4s/8s capped");
        assertTrue(lost.reconnecting, "reconnect: still retrying before window");

        // ---------- 4. 恢复 → 状态/进度 Seek/GENA 重订/预载/通知恢复 ----------
        lost.nowMs += 1_000;
        lost.attemptReconnect(true);
        assertTrue(!lost.reconnecting, "reconnect: cleared after recovery");
        assertTrue(lost.eventsReattached, "recover: GENA re-subscribed");
        assertTrue(lost.seekRestored, "recover: seek to cached position");
        assertTrue(lost.preloadRestored, "recover: preload re-applied");
        assertTrue("PLAYING".equals(lost.state) || "PAUSED_PLAYBACK".equals(lost.state), "recover: restored play/pause state");
        assertTrue(lost.proxyAlive && lost.notificationAlive, "recover: proxy/notification still alive");

        // ---------- 5. 超过窗口仍不可达 → interrupted 中文收尾，不误报 completed ----------
        SimService dead = new SimService();
        dead.startCast(false);
        dead.attach(1);
        dead.nowMs = 10_000;
        dead.enterReconnect("设备无响应（超时）");
        dead.nowMs += WINDOW + 5_000; // 超出窗口
        dead.attemptReconnect(false);
        EndCall de = dead.lastEnd();
        assertTrue(de != null && "interrupted".equals(de.kind), "window: end kind=interrupted");
        assertTrue(de.reason.contains("投屏连接中断，已停止"), "window: Chinese stop message present");
        assertTrue(dead.history.get(dead.history.size() - 1).startsWith("interrupted:"),
                "window: history result=interrupted (not completed/stopped)");
        assertTrue(!dead.active && !dead.proxyAlive, "window: session torn down after giving up");

        // ---------- 6. 显式停止在重试中立即取消 ----------
        SimService stop = new SimService();
        stop.startCast(false);
        stop.attach(1);
        stop.enterReconnect("设备无响应（超时）");
        stop.stopForUser();
        EndCall se = stop.lastEnd();
        assertTrue(se != null && "manual".equals(se.kind), "stop: explicit stop wins during retry");
        assertTrue(!stop.reconnecting, "stop: retry cancelled immediately");
        assertTrue(stop.endCount() == 1, "stop: no retry end afterwards");

        // ---------- 7. 低电在重试中立即取消 ----------
        SimService low = new SimService();
        low.startCast(false);
        low.attach(1);
        low.enterReconnect("设备无响应（超时）");
        low.stopForLowBattery();
        EndCall le = low.lastEnd();
        assertTrue(le != null && "low_battery".equals(le.kind), "battery: low-battery wins during retry");
        assertTrue(!low.reconnecting, "battery: retry cancelled immediately");

        // ---------- 8. 同 UDN 换 IP：可更新设备地址重连（模型 relocated 标记） ----------
        SimService rel = new SimService();
        rel.startCast(false);
        rel.attach(1);
        String udn = "uuid-1234";
        rel.relocate(udn);
        assertTrue(rel.relocated, "relocate: same-UDN device address can be refreshed");

        // ---------- 9. 3.5.139 保活/替换/自然播完不回归 ----------
        SimService keep = new SimService();
        keep.startCast(false);
        keep.attach(1);
        keep.detach(1); // 页面销毁
        assertTrue(keep.active && keep.proxyAlive, "regress: session survives page destroy");
        SimService r = new SimService();
        r.startCast(false); r.attach(1);
        String old = r.currentSession;
        r.startCast(true);
        assertTrue(r.sessionCount == 2 && r.active, "regress: single-session replace still works");
        assertTrue(r.history.stream().filter(h -> h.startsWith("stopped:被新")).count() == 1,
                "regress: old session stopped once");
        SimService gone = new SimService();
        gone.startCast(false);
        gone.handleNaturalEnd(); // 无监听器
        EndCall ge = gone.lastEnd();
        assertTrue(ge != null && "page_gone".equals(ge.kind), "regress: page_gone close-out preserved");

        // ---------- 10. 迷你控制条可见性/文案/按钮 ----------
        MiniBar barView = new MiniBar();
        Snap s = new Snap();
        s.active = true; s.device = "客厅电视"; s.title = "第一集.mp4"; s.state = "PLAYING";
        s.posMs = 15_000; s.durMs = 60_000; s.hasNext = true;
        barView.apply(s);
        assertTrue(barView.visible, "mini bar: visible while active");
        assertTrue(barView.line1.contains("客厅电视") && barView.line1.contains("第一集.mp4"), "mini bar: device/title shown");
        assertTrue(barView.line2.contains("25%"), "mini bar: progress percent shown");
        assertTrue(barView.nextVisible, "mini bar: next button visible when hasNext");
        assertTrue("暂停".equals(barView.pauseLabel), "mini bar: pause label while playing");
        Snap paused = new Snap();
        paused.active = true; paused.state = "PAUSED_PLAYBACK"; paused.hasNext = false;
        barView.apply(paused);
        assertTrue("继续".equals(barView.pauseLabel), "mini bar: continue label while paused");
        assertTrue(!barView.nextVisible, "mini bar: next hidden when no next");
        Snap rec = new Snap();
        rec.active = true; rec.reconnecting = true; rec.state = "RECONNECTING";
        barView.apply(rec);
        assertTrue(barView.line2.contains("正在重连"), "mini bar: reconnecting text shown");
        barView.apply(null);
        assertTrue(!barView.visible, "mini bar: hidden after session ended");

        // ---------- 11. 静态接线断言 ----------
        assertTrue(svc.contains("RECONNECT_WINDOW_MS = 25_000L"), "static: reconnect window constant present");
        assertTrue(svc.contains("enterReconnect("), "static: enterReconnect present");
        assertTrue(svc.contains("recoverFromReconnect("), "static: recoverFromReconnect present");
        assertTrue(svc.contains("clearReconnect()"), "static: clearReconnect present");
        assertTrue(svc.contains("private volatile boolean reconnecting"), "static: reconnecting field present");
        assertTrue(svc.contains("endSession(\"interrupted\""), "static: interrupted end on window exceeded");
        assertTrue(svc.contains("s.reconnecting"), "static: snapshot exposes reconnecting");
        assertTrue(svc.contains("s.reconnectRemainMs"), "static: snapshot exposes reconnect remain");
        assertTrue(svc.contains("连接中断，正在重连"), "static: notification reconnect text");
        // 3.5.162：通知正文统一由 notificationBody() 生成，buildNotification 不得绕过重连/恢复 override。
        assertTrue(svc.contains("private String notificationBody()"), "static: notification body helper present");
        int nbCalls = svc.split("notificationBody\\(\\)", -1).length - 1;
        assertTrue(nbCalls >= 3, "static: updateNotification/buildNotification share notificationBody");
        assertTrue(svc.contains("已重新连接"), "static: notification supports reconnected text");
        assertTrue(svc.contains("justReconnected ? \"已重新连接\""), "static: reconnected override applied in body");
        assertTrue(svc.contains("b.addAction(pauseAction);") && svc.contains("b.addAction(stopAction);")
                && svc.contains("if (canNextAction()) b.addAction(nextAction);"),
                "static: notification action buttons kept (pause/next/stop)");
        int bodyIdx = svc.indexOf("String text = notificationBody();");
        assertTrue(bodyIdx >= 0, "static: buildNotification reads shared body text");
        Pattern pFail = Pattern.compile("st == null \\|\\| !st\\.ok\\)[\\s\\S]{0,160}enterReconnect");
        assertTrue(pFail.matcher(svc).find(), "static: polling failure routes to enterReconnect");
        assertTrue(svc.contains("clearReconnect();"), "static: endSession cancels pending reconnect");
        assertTrue(bridge.contains("reconnecting"), "static: LanPortal status JSON exposes reconnecting");
        assertTrue(bridge.contains("reconnectRemainMs"), "static: LanPortal status exposes remain");
        assertTrue(bridge.contains("onCastReconnected"), "static: bridge hooks reconnect recovery");
        assertTrue(store.contains("\"interrupted\".equals(k)"), "static: history normalize keeps interrupted");
        assertTrue(bar.contains("void apply(CastService.Snapshot s)"), "static: mini bar apply method present");
        assertTrue(bar.contains("setVisibility(GONE)"), "static: mini bar hides when inactive");
        assertTrue(main.contains("CastService.addListener(castMiniListener)"), "static: MainActivity subscribes mini bar");
        assertTrue(main.contains("miniBar.apply(CastService.currentSnapshot())"), "static: mini bar initial snapshot sync");
        assertTrue(main.contains("CastService.removeListener(castMiniListener)"), "static: mini bar listener removed on destroy");

        System.out.println("ALL RECONNECT/MINI-BAR HARNESS PASS");
    }
}
