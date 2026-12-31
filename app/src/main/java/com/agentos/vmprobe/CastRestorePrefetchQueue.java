package com.agentos.vmprobe;

/**
 * 3.5.153：主进程重建恢复期间，LanCastBridge 尚未附着/尚未重建直连会话时，
 * 把当前会话与 Next 预载请求暂存在本队列，等 bridge/UI 附着后按代次与会话键校验自动重放。
 *
 * 纯 JVM，无 Android 依赖，便于单测与 harness 覆盖：
 * - 未附着期间 peek 不清空 Next；
 * - bridge 延迟附着可 replay；
 * - 新投屏/Stop/恢复失败调用 cancelAll 作废旧代次并清空；
 * - 附着期间队列被再次编辑（旧请求 sessionKey/代次不匹配）时拒绝重放并作废。
 */
public final class CastRestorePrefetchQueue {

    public static final class Request {
        public final long id;
        public final int gen;
        public final String sessionKey;
        public final String deviceUdn;
        public final String nextRel;
        public final String nextTitle;
        public final String nextUrl;
        public final String nextKind;
        public final boolean direct;
        public final String lanIp;
        public final int portalPort;
        public final String currentUrl;
        public final long createdAtMs;

        public Request(long id, int gen, String sessionKey, String deviceUdn, String nextRel, String nextTitle,
                String nextUrl, String nextKind, boolean direct, String lanIp, int portalPort,
                String currentUrl, long createdAtMs) {
            this.id = id;
            this.gen = gen;
            this.sessionKey = sessionKey == null ? "" : sessionKey;
            this.deviceUdn = deviceUdn == null ? "" : deviceUdn;
            this.nextRel = nextRel == null ? "" : nextRel;
            this.nextTitle = nextTitle == null ? "" : nextTitle;
            this.nextUrl = nextUrl == null ? "" : nextUrl;
            this.nextKind = nextKind == null ? "" : nextKind;
            this.direct = direct;
            this.lanIp = lanIp == null ? "" : lanIp;
            this.portalPort = portalPort;
            this.currentUrl = currentUrl == null ? "" : currentUrl;
            this.createdAtMs = createdAtMs;
        }

        public boolean hasNext() {
            return !nextRel.isEmpty() || !nextUrl.isEmpty();
        }
    }

    private Request pending;
    private long seq;
    private int generation;

    public synchronized Request enqueue(int gen, String sessionKey, String deviceUdn, String nextRel,
                                        String nextTitle, String nextUrl, String nextKind,
                                        boolean direct, String lanIp, int portalPort,
                                        String currentUrl, long nowMs) {
        // 新入队即视为恢复代次推进：旧请求自动作废。
        generation++;
        Request r = new Request(++seq, gen, sessionKey, deviceUdn, nextRel, nextTitle, nextUrl,
                nextKind, direct, lanIp, portalPort, currentUrl, nowMs);
        pending = r;
        return r;
    }

    public synchronized Request peek() {
        return pending;
    }

    public synchronized boolean isEmpty() {
        return pending == null;
    }

    public synchronized int generation() {
        return generation;
    }

    /** 只有代次、会话键与设备 UDN 都匹配当前活跃会话时才允许重放。 */
    public synchronized boolean replayable(Request r, int currentGen, String currentSessionKey,
                                           String currentDeviceUdn, long nowMs, long maxAgeMs) {
        if (r == null || pending == null || pending.id != r.id) return false;
        if (r.gen != currentGen) return false;
        if (r.deviceUdn.isEmpty() || currentDeviceUdn == null || !r.deviceUdn.equalsIgnoreCase(currentDeviceUdn)) {
            return false;
        }
        if (r.sessionKey.isEmpty() || currentSessionKey == null || !r.sessionKey.equals(currentSessionKey)) {
            return false;
        }
        if (maxAgeMs > 0 && nowMs - r.createdAtMs > maxAgeMs) return false;
        return true;
    }

    /** 取走并清空待重放请求（仅当仍可重放）；附着方成功处理/优雅降级后调用。 */
    public synchronized Request takeIfReplayable(Request r, int currentGen, String currentSessionKey,
                                                String currentDeviceUdn, long nowMs, long maxAgeMs) {
        if (!replayable(r, currentGen, currentSessionKey, currentDeviceUdn, nowMs, maxAgeMs)) return null;
        Request out = pending;
        pending = null;
        return out;
    }

    /** 新投屏 / Stop / 结束 / 恢复失败：作废旧代次并取消待重放。 */
    public synchronized int cancelAll() {
        generation++;
        pending = null;
        return generation;
    }

    /** 仅队列编辑导致原请求失效但尚未有新 cast 时：丢弃 pending 并推进代次。 */
    public synchronized int invalidate(Request expected) {
        if (expected == null || pending == null || pending.id != expected.id) return generation;
        generation++;
        pending = null;
        return generation;
    }
}
