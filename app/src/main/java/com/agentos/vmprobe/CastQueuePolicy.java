package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 3.5.150：投屏播放队列纯 JVM 状态机。
 *
 * <p>统一处理队列重排、移除当前项后的新当前/下标、下一项计算（seq/list/one/shuffle）、
 * 单曲循环下的手动切项/手动下一项覆盖、空队列停止判定与历史快照同步。
 * 不依赖 Android / 文件 / 网络，便于主机 CastQueueHarness 直接验证。
 */
public final class CastQueuePolicy {

    public static final String MODE_SEQ = "seq";
    public static final String MODE_LIST = "list";
    public static final String MODE_ONE = "one";
    public static final String MODE_SHUFFLE = "shuffle";

    private CastQueuePolicy() {
    }

    /** 队列项（rel/title/mime/kind/durationMs）。 */
    public static final class Item {
        public String rel;
        public String title;
        public String mime;
        public String kind;
        public long durationMs;

        public Item(String rel, String title, String mime, String kind, long durationMs) {
            this.rel = rel == null ? "" : rel;
            this.title = title == null || title.isEmpty() ? baseName(this.rel) : title;
            this.mime = mime == null ? "" : mime;
            this.kind = kind == null || kind.isEmpty() ? kindOf(this.mime, this.rel) : kind;
            this.durationMs = Math.max(0L, durationMs);
        }

        public Item copy() {
            return new Item(rel, title, mime, kind, durationMs);
        }
    }

    /** 可编辑队列状态。current 为当前项下标（空队列为 -1），manualNextRel 为手动下一项的一次性覆盖。 */
    public static final class State {
        public ArrayList<Item> items = new ArrayList<>();
        public int current = -1;
        public String mode = MODE_SEQ;
        public String manualNextRel = "";

        public State copy() {
            State s = new State();
            for (Item it : items) if (it != null) s.items.add(it.copy());
            s.current = current;
            s.mode = mode;
            s.manualNextRel = manualNextRel == null ? "" : manualNextRel;
            return s;
        }

        public List<String> queueRels() {
            ArrayList<String> out = new ArrayList<>();
            for (Item it : items) if (it != null && !safe(it.rel).isEmpty()) out.add(it.rel);
            return out;
        }

        public Item currentItem() {
            return current >= 0 && current < items.size() ? items.get(current) : null;
        }

        public String currentRel() {
            Item it = currentItem();
            return it == null ? "" : it.rel;
        }
    }

    /** 操作结果：ok/错误中文提示、是否变更、是否需重启当前会话、是否需停止、下一项是否变化。 */
    public static final class Result {
        public boolean ok;
        public boolean changed;
        public boolean needsRestart;
        public boolean needsStop;
        public boolean nextChanged;
        public int index = -1;
        public String error = "";
        public String message = "";
        public State state;

        static Result fail(String error, State state) {
            Result r = new Result();
            r.ok = false;
            r.error = error == null ? "队列操作失败" : error;
            r.state = state;
            return r;
        }
    }

    public static String safe(String s) {
        return s == null ? "" : s;
    }

    public static String normalizeMode(String mode) {
        String m = safe(mode).trim().toLowerCase(Locale.ROOT);
        if (MODE_LIST.equals(m) || MODE_ONE.equals(m) || MODE_SHUFFLE.equals(m) || MODE_SEQ.equals(m)) {
            return m;
        }
        return MODE_SEQ;
    }

    public static String baseName(String rel) {
        String r = safe(rel);
        int i = r.lastIndexOf('/');
        return i >= 0 && i + 1 < r.length() ? r.substring(i + 1) : r;
    }

    public static String kindOf(String mime, String rel) {
        String m = safe(mime).toLowerCase(Locale.ROOT);
        if (m.startsWith("image/")) return "image";
        if (m.startsWith("audio/")) return "audio";
        if (m.startsWith("video/")) return "video";
        String r = safe(rel).toLowerCase(Locale.ROOT);
        if (r.matches(".*\\.(mp3|m4a|wav|ogg|flac|aac)$")) return "audio";
        if (r.matches(".*\\.(png|jpe?g|gif|webp|bmp)$")) return "image";
        return "video";
    }

    public static State normalized(State in) {
        State s = new State();
        if (in != null) {
            for (Item it : in.items) {
                if (it == null || safe(it.rel).trim().isEmpty()) continue;
                Item copy = it.copy();
                copy.rel = safe(copy.rel).trim();
                copy.title = safe(copy.title).isEmpty() ? baseName(copy.rel) : copy.title;
                copy.mime = safe(copy.mime);
                copy.kind = kindOf(copy.mime, copy.rel);
                s.items.add(copy);
            }
            s.mode = normalizeMode(in.mode);
            s.manualNextRel = safe(in.manualNextRel).trim();
            int cur = in.current;
            if (s.items.isEmpty()) cur = -1;
            else if (cur < 0 || cur >= s.items.size()) cur = 0;
            s.current = cur;
            if (!s.manualNextRel.isEmpty() && findRel(s, s.manualNextRel) < 0) {
                s.manualNextRel = "";
            }
        }
        return s;
    }

    private static int findRel(State s, String rel) {
        String target = safe(rel);
        if (s == null || target.isEmpty()) return -1;
        for (int i = 0; i < s.items.size(); i++) {
            Item it = s.items.get(i);
            if (it != null && target.equals(it.rel)) return i;
        }
        return -1;
    }

    /**
     * 计算下一项下标：
     * - 空队列/非法当前项：-1；
     * - manualNextRel 指向其它有效项时优先返回（one 模式手动置下一项的一次性覆盖，播到该项后清除）；
     * - seq：当前+1，末尾 -1；
     * - list：末尾回到首项；
     * - one：当前项（单曲循环）；
     * - shuffle：n>1 时在当前项之后轮转一位（与旧实现确定性一致），n==1 返回当前项。
     */
    public static int nextIndexOf(List<Item> items, int current, String mode, String manualNextRel) {
        if (items == null || items.isEmpty()) return -1;
        int n = items.size();
        if (current < 0 || current >= n) return -1;
        String override = safe(manualNextRel).trim();
        if (!override.isEmpty()) {
            for (int i = 0; i < n; i++) {
                Item it = items.get(i);
                if (it != null && override.equals(it.rel) && i != current) return i;
            }
        }
        String m = normalizeMode(mode);
        if (MODE_ONE.equals(m)) return current;
        if (MODE_LIST.equals(m)) return (current + 1) % n;
        if (MODE_SHUFFLE.equals(m)) return n > 1 ? (current + 1) % n : current;
        return current + 1 < n ? current + 1 : -1;
    }

    /** 兼容旧列表接口的下一项下标（不带手动覆盖）。 */
    public static int nextIndexFor(List<String> rels, int current, String mode, String manualNextRel) {
        if (rels == null || rels.isEmpty()) return -1;
        int n = rels.size();
        if (current < 0 || current >= n) return -1;
        String override = safe(manualNextRel).trim();
        if (!override.isEmpty()) {
            for (int i = 0; i < n; i++) {
                if (i != current && override.equals(safe(rels.get(i)))) return i;
            }
        }
        String m = normalizeMode(mode);
        if (MODE_ONE.equals(m)) return current;
        if (MODE_LIST.equals(m)) return (current + 1) % n;
        if (MODE_SHUFFLE.equals(m)) return n > 1 ? (current + 1) % n : current;
        return current + 1 < n ? current + 1 : -1;
    }

    public static int nextIndex(State s) {
        if (s == null) return -1;
        return nextIndexOf(s.items, s.current, s.mode, s.manualNextRel);
    }

    public static String nextRel(State s) {
        int ni = nextIndex(s);
        if (s == null || ni < 0 || ni >= s.items.size()) return "";
        return safe(s.items.get(ni).rel);
    }

    private static boolean validIndex(State s, int index) {
        return s != null && index >= 0 && index < s.items.size();
    }

    private static String itemLabel(State s, int index) {
        if (!validIndex(s, index)) return "";
        return safe(s.items.get(index).title);
    }

    private static Result okResult(State s, String message) {
        Result r = new Result();
        r.ok = true;
        r.changed = true;
        r.state = s;
        r.index = s.current;
        r.message = message == null ? "" : message;
        return r;
    }

    /** 上移一项；轻量移动，不重启播放。 */
    public static Result moveUp(State in, int index) {
        State s = normalized(in);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法调整顺序", s);
        if (!validIndex(s, index)) return Result.fail("队列下标不合法（" + index + "），无法上移", s);
        if (index == 0) return Result.fail("已经是队列第一项，无法上移", s);
        String beforeNext = nextRel(s);
        String label = itemLabel(s, index);
        Item moved = s.items.remove(index);
        s.items.add(index - 1, moved);
        if (s.current == index) s.current = index - 1;
        else if (s.current == index - 1) s.current = index;
        Result r = okResult(s, "已上移「" + label + "」");
        r.nextChanged = !beforeNext.equals(nextRel(s));
        return r;
    }

    /** 下移一项；轻量移动，不重启播放。 */
    public static Result moveDown(State in, int index) {
        State s = normalized(in);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法调整顺序", s);
        if (!validIndex(s, index)) return Result.fail("队列下标不合法（" + index + "），无法下移", s);
        if (index >= s.items.size() - 1) return Result.fail("已经是队列最后一项，无法下移", s);
        String beforeNext = nextRel(s);
        String label = itemLabel(s, index);
        Item moved = s.items.remove(index);
        s.items.add(index + 1, moved);
        if (s.current == index) s.current = index + 1;
        else if (s.current == index + 1) s.current = index;
        Result r = okResult(s, "已下移「" + label + "」");
        r.nextChanged = !beforeNext.equals(nextRel(s));
        return r;
    }

    /**
     * 移除一项：
     * - 移除当前项：队列非空自动切到后继（原位置的新项；若当前是最后一项则回退到前一项），needsRestart=true；
     * - 队列被移空：needsStop=true，current=-1；
     * - 移除其它项：仅重算下标与下一项，不打断当前播放。
     */
    public static Result remove(State in, int index) {
        State s = normalized(in);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法移除", s);
        if (!validIndex(s, index)) return Result.fail("队列下标不合法（" + index + "），无法移除", s);
        String beforeNext = nextRel(s);
        String label = itemLabel(s, index);
        boolean wasCurrent = index == s.current;
        Item removed = s.items.remove(index);
        if (!safe(s.manualNextRel).isEmpty() && safe(s.manualNextRel).equals(removed.rel)) {
            s.manualNextRel = "";
        }
        if (s.items.isEmpty()) {
            s.current = -1;
            s.manualNextRel = "";
            Result r = okResult(s, "已移除「" + label + "」，播放队列已空，已停止投屏");
            r.needsStop = true;
            r.needsRestart = false;
            r.nextChanged = !beforeNext.equals(nextRel(s));
            r.index = -1;
            return r;
        }
        if (wasCurrent) {
            int newCur = index < s.items.size() ? index : s.items.size() - 1;
            s.current = newCur;
            String succ = itemLabel(s, newCur);
            Result r = okResult(s, "已移除当前播放项，自动切换到「" + succ + "」");
            r.needsRestart = true;
            r.nextChanged = !beforeNext.equals(nextRel(s));
            r.index = s.current;
            return r;
        }
        if (index < s.current) s.current--;
        if (s.current < 0) s.current = 0;
        if (s.current >= s.items.size()) s.current = s.items.size() - 1;
        Result r = okResult(s, "已移除「" + label + "」");
        r.nextChanged = !beforeNext.equals(nextRel(s));
        r.index = s.current;
        return r;
    }

    /** 立即播放某一项：立即生效（包括 one 单曲循环模式），需要重启会话切到该项。 */
    public static Result playNow(State in, int index) {
        State s = normalized(in);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法切项播放", s);
        if (!validIndex(s, index)) return Result.fail("队列下标不合法（" + index + "），无法播放该项", s);
        if (index == s.current) return Result.fail("该项已经是当前播放项", s);
        String beforeNext = nextRel(s);
        String label = itemLabel(s, index);
        s.current = index;
        if (safe(s.manualNextRel).equals(s.items.get(index).rel)) s.manualNextRel = "";
        Result r = okResult(s, "立即播放「" + label + "」");
        r.needsRestart = true;
        r.nextChanged = !beforeNext.equals(nextRel(s));
        r.index = s.current;
        return r;
    }

    /**
     * 将某一项置为下一项：把该项移动到当前项之后，并设置一次性 manualNextRel 覆盖
     * （seq/list/shuffle 本来就会走下一项；one 模式以此实现“手动下一项立即生效”，播到该项后恢复单曲循环）。
     */
    public static Result playNext(State in, int index) {
        State s = normalized(in);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法设置下一项", s);
        if (!validIndex(s, index)) return Result.fail("队列下标不合法（" + index + "），无法设为下一项", s);
        if (index == s.current) return Result.fail("当前播放项不能设为下一项", s);
        if (s.items.size() == 1) return Result.fail("播放队列只有一项，无法设置下一项", s);
        String beforeNext = nextRel(s);
        String label = itemLabel(s, index);
        String prevMode = s.mode;
        String prevManual = s.manualNextRel;
        int prevCur = s.current;
        Item moved = s.items.remove(index);
        int curAfter = s.current;
        if (index < curAfter) curAfter--;
        s.current = Math.max(0, Math.min(curAfter, s.items.size() - 1));
        int targetPos = s.current + 1 <= s.items.size() ? s.current + 1 : s.items.size();
        if (targetPos > s.items.size()) targetPos = s.items.size();
        s.items.add(targetPos, moved);
        s.manualNextRel = moved.rel;
        boolean samePlace = targetPos == index && prevMode.equals(s.mode) && prevCur == s.current
                && prevManual.equals(s.manualNextRel);
        Result r = okResult(s, "已将「" + label + "」置为下一项");
        r.changed = !samePlace;
        r.nextChanged = !beforeNext.equals(nextRel(s));
        r.index = s.current;
        return r;
    }

    /** 切换播放模式：seq 顺序（末尾停）/list 列表循环/one 单曲循环/shuffle 随机（确定性轮转）/ */
    public static Result setMode(State in, String mode) {
        State s = normalized(in);
        String m = normalizeMode(mode);
        if (s.items.isEmpty()) return Result.fail("播放队列为空，无法切换播放模式", s);
        if (m.equals(s.mode)) return Result.fail("播放模式未变化（" + modeLabel(m) + "）", s);
        String beforeNext = nextRel(s);
        s.mode = m;
        s.manualNextRel = "";
        Result r = okResult(s, "播放模式已切换为「" + modeLabel(m) + "」");
        r.nextChanged = !beforeNext.equals(nextRel(s));
        r.index = s.current;
        return r;
    }

    public static String modeLabel(String mode) {
        String m = normalizeMode(mode);
        if (MODE_LIST.equals(m)) return "列表循环";
        if (MODE_ONE.equals(m)) return "单曲循环";
        if (MODE_SHUFFLE.equals(m)) return "随机播放";
        return "顺序播放";
    }

    /** 接收端自动推进到预载下一项后同步策略状态：清除已消费的手动覆盖，更新 current。 */
    public static void consumeAdvance(State in, int newCurrent) {
        if (in == null) return;
        if (in.items.isEmpty()) {
            in.current = -1;
            in.manualNextRel = "";
            return;
        }
        in.current = Math.max(0, Math.min(newCurrent, in.items.size() - 1));
        if (safe(in.manualNextRel).equals(in.currentRel())) in.manualNextRel = "";
    }
}
