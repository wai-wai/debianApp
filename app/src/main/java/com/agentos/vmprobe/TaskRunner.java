package com.agentos.vmprobe;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 任务队列。native 监督器是单例（全局 rootfs / tracee 表），所以同一时刻只能跑一条命令，
 * 多任务在这里排队串行执行。任务状态与输出都落盘，进程被杀后仍能看历史。
 */
final class TaskRunner {

    interface Listener {
        /** 任务状态变化（排队/运行/结束） */
        void onTaskChanged(Task t);

        /** 运行中任务的增量输出 */
        void onOutput(Task t, String delta);

        /** 队列整体变化（列表重建） */
        void onListChanged();
    }

    static final String QUEUED = "排队中", RUNNING = "运行中", DONE = "完成", FAILED = "失败", CANCELLED = "已取消";

    static final class Task {
        int id;
        String cmd = "";
        /** 人话名字（「体检一下」「重启 2 个服务」）：卡片和列表优先显示它，命令退到第二行 */
        String label = "";
        String state = QUEUED;
        long start, end;
        int exit = -1;
        File out;
        /** 内部查询（包管理页的 apt-cache/dpkg-query）：不进历史、不落索引 */
        boolean silent;
        /** native 会话槽：0/1 两路并行，由执行它的工作线程固定占用 */
        int slot;
        /** 3.4.74：主命令已退出、后台还留着服务进程（native 回调过），任务已提前算完成 */
        boolean detached;
        /** 逻辑槽是否还占着（native 回调或任务结束时归还，只归还一次） */
        boolean slotHeld;
        /** 静默任务的输出全文（UI 侧按任务对象取，避免「任务跑完才给 pkgTask 赋值」导致的丢输出） */
        final StringBuilder text = new StringBuilder();

        void appendText(String s) {
            if (!silent || s == null || s.isEmpty()) return;
            synchronized (text) {
                if (text.length() < (1 << 20)) text.append(s);
            }
        }

        String textNow() {
            synchronized (text) {
                return text.toString();
            }
        }

        boolean finished() {
            return DONE.equals(state) || FAILED.equals(state) || CANCELLED.equals(state);
        }

        long costMs() {
            if (start <= 0) return 0;
            return (end > 0 ? end : System.currentTimeMillis()) - start;
        }
    }

    /** 并行度：两条任务可以同时跑（native 侧 0/1 号会话槽），终端另占 2 号槽，界面查询占 3 号 */
    static final int PARALLEL = 2;

    private final File files;
    private final File index;
    /* 3.4.74：以前用固定 2 线程的线程池——服务类命令主进程退出后 native 还会守着后台服务不返回，
       线程被永久占住，两个服务一拉起来任务队列就全堵死（界面上一排「排队中」，服务拉不起来）。
       现在每条任务自己一个线程，并发靠下面的逻辑槽位控制：native 回调「主命令已退出」就立刻归还，
       线程留在 native 里守服务即可，不再挡着后面的任务。 */
    private final ExecutorService exec = Executors.newCachedThreadPool(new java.util.concurrent.ThreadFactory() {
        private int n = 0;

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "task-runner-" + (n++));
            t.setDaemon(true);
            return t;
        }
    });
    private final Object slotLock = new Object();
    private final boolean[] slotUsed = new boolean[PARALLEL];
    private final Task[] slotOwner = new Task[PARALLEL];
    private final LinkedList<Task> tasks = new LinkedList<>();
    private Listener listener;
    private int nextId = 1;
    /** 静默任务用负数 id，避免与历史任务撞号 */
    private int nextSilentId = -1;
    /** 装/卸/更新索引会改 dpkg 数据库，必须串行，否则第二个 apt 直接报锁冲突 */
    private final java.util.concurrent.locks.ReentrantLock pkgLock = new java.util.concurrent.locks.ReentrantLock();

    TaskRunner(File files) {
        this.files = files;
        this.index = new File(files, "tasks/index.tsv");
        load();
    }

    void setListener(Listener l) {
        this.listener = l;
    }

    synchronized List<Task> tasks() {
        return new ArrayList<>(tasks);
    }

    synchronized Task find(int id) {
        for (Task t : tasks) if (t.id == id) return t;
        return null;
    }

    /** 提交一条命令：入队，队列空了就立刻开始跑 */
    Task submit(String cmd) {
        return submit(cmd, null);
    }

    /** 带人话名字的提交：名字只用来显示，不影响执行 */
    Task submit(String cmd, String label) {
        Task t = new Task();
        synchronized (this) {
            t.id = nextId++;
            t.cmd = cmd;
            t.label = label == null ? "" : label;
            t.out = new File(files, "tasks/" + t.id + ".out");
            tasks.addFirst(t);   // 新的排在最上面
            persist();
        }
        notifyChanged(t);
        exec.submit(() -> runOne(t));
        return t;
    }

    /** 内部查询：跑一条命令拿输出，不进历史也不落索引（包管理页用来查 apt-cache / dpkg-query） */
    Task submitSilent(String cmd) {
        return submitSilent(cmd, null);
    }

    /**
     * 带完成回调的静默查询。回调按任务对象派发，不依赖调用方「先提交再赋字段」——
     * dpkg-query 这类命令几十毫秒就结束，靠 `t == pkgTask` 比较会漏掉（字段还没赋值）。
     */
    Task submitSilent(String cmd, java.util.function.Consumer<Task> onDone) {
        Task t = new Task();
        synchronized (this) {
            t.id = nextSilentId--;
            t.cmd = cmd;
            t.silent = true;
            // 每个静默查询用独立输出文件：共用 internal.out 时，后跑的 delete() 会把
            // 并发查询（包管理页同时查「已安装」和「可升级」）的结果一起删掉
            t.out = new File(files, "tasks/internal-" + (-t.id) + ".out");
            if (onDone != null) silentDone.put(t, onDone);
        }
        notifyChanged(t);
        exec.submit(() -> runOne(t));
        return t;
    }

    private final java.util.Map<Task, java.util.function.Consumer<Task>> silentDone =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 取消：运行中的杀进程组，排队的直接标成已取消 */
    void cancel(Task t) {
        if (t == null) return;
        synchronized (this) {
            if (QUEUED.equals(t.state)) {
                t.state = CANCELLED;
                t.end = System.currentTimeMillis();
                persist();
                synchronized (slotLock) {
                    slotLock.notifyAll();   // 叫醒正等着槽位的排队线程，让它看到已取消直接退出
                }
            } else if (RUNNING.equals(t.state)) {
                try {
                    if (!t.detached) MainActivity.nativeKillExternal(t.slot);
                } catch (Throwable ignored) {
                }
                t.state = CANCELLED;
                t.end = System.currentTimeMillis();
                persist();
            } else {
                return;
            }
        }
        notifyChanged(t);
    }

    /** 抢一个逻辑槽位（对应 native 0/1 会话槽）；排不上就在这儿等，等到别的任务结束或被取消 */
    private int acquireSlot(Task t) {
        synchronized (slotLock) {
            while (true) {
                if (CANCELLED.equals(t.state)) return -1;
                for (int i = 0; i < PARALLEL; i++) {
                    if (!slotUsed[i]) {
                        slotUsed[i] = true;
                        slotOwner[i] = t;
                        t.slot = i;
                        t.slotHeld = true;
                        return i;
                    }
                }
                try {
                    slotLock.wait(1000);
                } catch (InterruptedException e) {
                    return -1;
                }
            }
        }
    }

    /** 归还逻辑槽位（可重复调用，只有还占着的那次生效） */
    private void releaseSlot(Task t) {
        synchronized (slotLock) {
            int s = t.slot;
            if (!t.slotHeld || s < 0 || s >= PARALLEL) return;
            t.slotHeld = false;
            slotUsed[s] = false;
            if (slotOwner[s] == t) slotOwner[s] = null;
            slotLock.notifyAll();
        }
    }

    /**
     * 3.4.74：native 回调——服务类命令的主进程已退出（exit 0 即拉起成功），但后台服务进程还活着。
     * 任务到此就算结束、立刻归还槽位，界面不再钉着一条「运行中」，后面的任务也不用排队干等。
     * native 线程会继续守着后台服务，直到服务自己退出。
     */
    void onMainExited(int slot, int exit) {
        Task t;
        synchronized (this) {
            t = (slot >= 0 && slot < PARALLEL) ? slotOwner[slot] : null;
            if (t == null || t.detached) return;
            t.detached = true;
            if (!CANCELLED.equals(t.state)) {
                t.exit = exit;
                t.end = System.currentTimeMillis();
                t.state = (exit == 0) ? DONE : FAILED;
            }
            persist();
            releaseSlot(t);
        }
        notifyChanged(t);
        /* 详情页里「重新启动 / 自检」走的是静默任务：完成回调也必须在主命令退出时就派发，
           否则要等到服务死了才回调，界面一直停在「正在跑…」 */
        java.util.function.Consumer<Task> cb = silentDone.remove(t);
        if (cb != null) {
            try {
                cb.accept(t);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 正在跑几条（0/1/2），UI 用来显示「并行」状态 */
    int runningCount() {
        int n = 0;
        synchronized (this) {
            for (Task t : tasks) if (RUNNING.equals(t.state)) n++;
        }
        return n;
    }

    boolean busy() {
        return runningCount() > 0;
    }

    /** 排队等槽位的条数（第 3 条起） */
    int queuedCount() {
        int n = 0;
        synchronized (this) {
            for (Task t : tasks) if (QUEUED.equals(t.state)) n++;
        }
        return n;
    }

    /** 删一条历史：运行中的不让删（还占着监督器），输出文件一起删 */
    boolean delete(Task t) {
        if (t == null) return false;
        synchronized (this) {
            if (RUNNING.equals(t.state)) return false;
            if (!tasks.remove(t)) return false;
            if (t.out != null) {
                //noinspection ResultOfMethodCallIgnored
                t.out.delete();
            }
            persist();
        }
        return true;
    }

    /** 清空历史：运行中的那条留着，其余连输出一起删；返回删掉的条数 */
    int clearHistory() {
        return clearHistory(2);
    }

    /**
     * 按结果挑着清：mode 0 只清跑通的、1 只清失败的（含中途停）、2 全清。
     * 运行中和排队中的永远留着——排队中的还没结果，按结果删会把它静悄悄扔掉。
     */
    int clearHistory(int mode) {
        int n = 0;
        synchronized (this) {
            java.util.Iterator<Task> it = tasks.iterator();
            while (it.hasNext()) {
                Task t = it.next();
                if (RUNNING.equals(t.state) || QUEUED.equals(t.state)) continue;
                boolean ok = DONE.equals(t.state) && t.exit == 0;
                if (mode == 0 && !ok) continue;
                if (mode == 1 && ok) continue;
                if (t.out != null) {
                    //noinspection ResultOfMethodCallIgnored
                    t.out.delete();
                }
                it.remove();
                n++;
            }
            if (n > 0) persist();
        }
        return n;
    }

    // ---------------- 执行 ----------------

    private void runOne(Task t) {
        int sl = acquireSlot(t);
        if (sl < 0) return;
        synchronized (this) {
            if (CANCELLED.equals(t.state)) {
                releaseSlot(t);
                return;
            }
            t.slot = sl;
            t.state = RUNNING;
            t.start = System.currentTimeMillis();
            persist();
        }
        notifyChanged(t);

        //noinspection ResultOfMethodCallIgnored
        t.out.delete();

        final boolean[] done = {false};
        Thread tail = new Thread(() -> tailLoop(t, done), "tail-" + t.id);
        tail.start();

        /* 装/卸/更新索引要串行：dpkg 数据库 + /var/lib/dpkg/lock 只有一份，
           两个 apt 撞上去第二个直接 exit 100，还会留下一堆半装状态 */
        boolean pkgTxn = isPkgTxn(t.cmd);
        if (pkgTxn) pkgLock.lock();

        String summary = null;
        try {
            /* 3.4.70：开了「命令默认走代理」时，非静默、非定时的命令自动套上 mihomo 7890 环境前缀
               （用户命令里已经自己带了 http_proxy 就不重复加；7890 没在跑时 proxyPrefix 返回空串回落直连）。
               定时任务（每日采集/备份）保持直连：片源站和备份都不需要代理，代理挂了会把定时任务带崩。 */
            String execCmd = t.cmd;
            boolean isCron = t.label != null && t.label.startsWith("定时");
            if (!t.silent && !isCron && t.cmd != null && !t.cmd.contains("http_proxy")) {
                String px = MainActivity.proxyPrefix();
                if (!px.isEmpty()) execCmd = px + t.cmd;
            }
            summary = MainActivity.nativeExecExternal(files.getAbsolutePath(), execCmd,
                    t.out.getAbsolutePath(), t.slot);
        } catch (Throwable e) {
            summary = "[error] " + e + "\nexit=-1";
        } finally {
            if (pkgTxn) pkgLock.unlock();
        }
        done[0] = true;
        // 耗时只算 native 执行段：tail 线程每 250ms 轮询，算进来会虚增一个轮询周期
        long endAt = System.currentTimeMillis();
        try {
            tail.join();
        } catch (InterruptedException ignored) {
        }

        int exit = -1;
        int i = summary == null ? -1 : summary.lastIndexOf("exit=");
        if (i >= 0) {
            try {
                String s = summary.substring(i + 5).trim();
                int j = s.indexOf(' ');
                exit = Integer.parseInt(j > 0 ? s.substring(0, j) : s);
            } catch (Throwable ignored) {
            }
        }

        /* 3.4.74：服务类命令已在 native 回调里提前结束（detached）——这里不再改状态。
           普通命令照旧在这一步落终态。 */
        synchronized (this) {
            if (!t.detached) {
                t.exit = exit;
                t.end = endAt;
                if (CANCELLED.equals(t.state) || exit == 137) {
                    t.state = CANCELLED;
                } else {
                    t.state = exit == 0 ? DONE : FAILED;
                }
                persist();
            }
        }
        releaseSlot(t);
        if (!t.detached) notifyChanged(t);
        java.util.function.Consumer<Task> cb = silentDone.remove(t);
        if (cb != null) {
            try {
                cb.accept(t);
            } catch (Throwable ignored) {
            }
        }
        if (t.silent && t.out != null) {
            //noinspection ResultOfMethodCallIgnored
            t.out.delete();   // 静默查询的输出已经通过 onOutput 交给调用方，文件不必留
        }
    }

    /** 会改 dpkg 数据库的命令：装、卸、清、更新索引 */
    private static boolean isPkgTxn(String cmd) {
        if (cmd == null) return false;
        return cmd.startsWith("apt-get install") || cmd.startsWith("apt-get remove")
                || cmd.startsWith("apt-get purge") || cmd.startsWith("apt-get update")
                || cmd.startsWith("apt install") || cmd.startsWith("apt remove")
                || cmd.startsWith("dpkg -i") || cmd.startsWith("dpkg --configure");
    }

    /** 边跑边读落盘输出，交给 UI 增量追加 */
    private void tailLoop(Task t, boolean[] done) {
        long pos = 0;
        Utf8Tail dec = new Utf8Tail();
        while (!done[0] && !t.detached) {
            pos = readFrom(t, pos, dec);
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                return;
            }
        }
        readFrom(t, pos, dec);
        String rest = dec.finish();
        if (!rest.isEmpty()) {
            t.appendText(rest);
            if (listener != null) listener.onOutput(t, rest);
        }
    }

    private long readFrom(Task t, long pos, Utf8Tail dec) {
        File f = t.out;
        if (f == null || !f.exists()) return pos;
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            while (len > pos) {
                raf.seek(pos);
                byte[] b = new byte[(int) Math.min(len - pos, 262144)];
                int n = raf.read(b);
                if (n <= 0) break;
                pos += n;
                String s = dec.push(b, n);
                if (!s.isEmpty()) {
                    t.appendText(s);
                    if (listener != null) listener.onOutput(t, s);
                }
            }
        } catch (Throwable ignored) {
        }
        return pos;
    }

    private void notifyChanged(Task t) {
        Listener l = listener;
        if (l != null) l.onTaskChanged(t);
    }

    private void notifyList() {
        Listener l = listener;
        if (l != null) l.onListChanged();
    }

    // ---------------- 持久化 ----------------

    private void persist() {
        StringBuilder sb = new StringBuilder();
        for (Task t : tasks) {
            sb.append(t.id).append('\t')
                    .append(t.state).append('\t')
                    .append(t.start).append('\t')
                    .append(t.end).append('\t')
                    .append(t.exit).append('\t')
                    .append(t.cmd.replace('\t', ' ').replace('\n', ' ')).append('\t')
                    .append(t.label.replace('\t', ' ').replace('\n', ' ')).append('\n');
        }
        try {
            File parent = index.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) return;
            try (FileOutputStream fos = new FileOutputStream(index)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
        notifyList();
    }

    private void load() {
        File dir = new File(files, "tasks");
        if (!dir.exists() && !dir.mkdirs()) return;
        if (!index.exists()) return;
        try {
            String all = new String(java.nio.file.Files.readAllBytes(index.toPath()), StandardCharsets.UTF_8);
            for (String line : all.split("\n")) {
                if (line.trim().isEmpty()) continue;
                /* 第 7 列是后加的人话名字：老索引只有 6 列，仍然照旧读 */
                String[] p = line.split("\t", 7);
                if (p.length < 6) continue;
                Task t = new Task();
                t.id = Integer.parseInt(p[0].trim());
                t.state = p[1];
                t.start = Long.parseLong(p[2].trim());
                t.end = Long.parseLong(p[3].trim());
                t.exit = Integer.parseInt(p[4].trim());
                t.cmd = p[5];
                t.label = p.length > 6 ? p[6] : "";
                t.out = new File(dir, t.id + ".out");
                // 上次进程被杀时还在跑的任务，标记为中断
                if (RUNNING.equals(t.state) || QUEUED.equals(t.state)) t.state = FAILED;
                tasks.add(t);
                if (t.id >= nextId) nextId = t.id + 1;
            }
        } catch (Throwable ignored) {
        }
    }

    /** UTF-8 增量解码：跨读边界切断的多字节字符留到下一轮 */
    static final class Utf8Tail {
        private final java.nio.charset.CharsetDecoder dec =
                StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPLACE)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPLACE);
        private java.nio.ByteBuffer in = java.nio.ByteBuffer.allocate(16384);

        String push(byte[] b, int n) {
            if (in.remaining() < n) {
                java.nio.ByteBuffer nb = java.nio.ByteBuffer.allocate(
                        Math.max(in.capacity() * 2, in.position() + n + 64));
                in.flip();
                nb.put(in);
                in = nb;
            }
            in.put(b, 0, n);
            in.flip();
            java.nio.CharBuffer cb = java.nio.CharBuffer.allocate(in.remaining() + 8);
            dec.decode(in, cb, false);
            in.compact();
            cb.flip();
            return cb.toString();
        }

        String finish() {
            in.flip();
            java.nio.CharBuffer cb = java.nio.CharBuffer.allocate(in.remaining() + 8);
            dec.decode(in, cb, true);
            dec.flush(cb);
            in.clear();
            cb.flip();
            return cb.toString();
        }
    }
}