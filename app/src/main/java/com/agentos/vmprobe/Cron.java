package com.agentos.vmprobe;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 周期任务：把「这条命令每隔一段时间跑一次」做成一条可开关的记录。
 *
 * <p>为什么用它：服务是长驻进程，但很多事是「隔一阵做一遍」——同步一次目录、备份一次配置、
 * 拉取一次更新。没有这层，用户只能自己记着进来点一下。
 *
 * <p>为什么用 AlarmManager 而不是定时线程：App 一被系统回收线程就没了，手机一重启更是什么都不剩；
 * 系统闹钟即使进程死了也会把 {@link CronReceiver} 叫起来，重启后补一条 {@link #scheduleAll} 就能恢复。
 *
 * <p>间隔为什么最小 15 分钟：`setExactAndAllowWhileIdle` 在 Doze 下系统本来就不允许 9 分钟内重复触发，
 * 而我们又不该为了「精确」去申请更危险的后台豁免，所以干脆不提供 1 分钟这种选项，免得用户以为它不准。
 */
final class Cron {

    /** 一条周期任务，字段与 `files/crons.tsv` 一一对应 */
    static final class Item {
        int id;
        String name = "";
        String cmd = "";
        /** 间隔分钟数，最小 15 */
        int everyMin = 60;
        boolean on = true;
        long lastAt;
        /** 上次退出码；-999 表示还没跑过 */
        int lastExit = -999;
        String lastNote = "";

        long nextAt() {
            if (lastAt <= 0) return 0;
            return lastAt + everyMin * 60000L;
        }
    }

    static final int MIN_EVERY = 15;

    private Cron() {
    }

    static File file(Context c) {
        File f = new File(c.getFilesDir(), "crons.tsv");
        File p = f.getParentFile();
        if (p != null && !p.exists()) //noinspection ResultOfMethodCallIgnored
            p.mkdirs();
        return f;
    }

    static synchronized List<Item> all(Context c) {
        List<Item> out = new ArrayList<>();
        File f = file(c);
        if (!f.isFile()) return out;
        try {
            String body = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            for (String line : body.split("\n")) {
                if (line.trim().isEmpty()) continue;
                /* 用 split(…, 8) 而不是固定长度：命令里可能什么都没有，但名字里可能带制表符以外的任何东西；
                   末尾那条命令允许含空格，所以它必须是最后一列 */
                String[] p = line.split("\t", 8);
                if (p.length < 8) continue;
                Item it = new Item();
                it.id = parseInt(p[0], 0);
                it.name = p[1];
                it.everyMin = Math.max(MIN_EVERY, parseInt(p[2], 60));
                it.on = "1".equals(p[3]);
                it.lastAt = parseLong(p[4]);
                it.lastExit = parseInt(p[5], -999);
                it.lastNote = p[6];
                it.cmd = p[7].replace("\r", "");
                out.add(it);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    static synchronized void save(Context c, List<Item> list) {
        StringBuilder sb = new StringBuilder();
        for (Item it : list) {
            sb.append(it.id).append('\t')
                    .append(clean(it.name)).append('\t')
                    .append(it.everyMin).append('\t')
                    .append(it.on ? "1" : "0").append('\t')
                    .append(it.lastAt).append('\t')
                    .append(it.lastExit).append('\t')
                    .append(clean(it.lastNote)).append('\t')
                    .append(it.cmd == null ? "" : it.cmd.replace("\n", " ").replace("\t", " "))
                    .append('\n');
        }
        try {
            Files.write(file(c).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\t", " ").replace("\n", " ");
    }

    static Item find(Context c, int id) {
        for (Item it : all(c)) if (it.id == id) return it;
        return null;
    }

    /** 加一条，返回带 id 的新对象（id 取现有最大值 + 1，删掉中间某条也不会撞号） */
    static synchronized Item add(Context c, String name, String cmd, int everyMin) {
        List<Item> list = all(c);
        Item it = new Item();
        int max = 0;
        for (Item o : list) max = Math.max(max, o.id);
        it.id = max + 1;
        it.name = name;
        it.cmd = cmd;
        it.everyMin = Math.max(MIN_EVERY, everyMin);
        it.on = true;
        list.add(it);
        save(c, list);
        schedule(c, it);
        return it;
    }

    static synchronized void update(Context c, int id, java.util.function.Consumer<Item> f) {
        List<Item> list = all(c);
        for (Item it : list) {
            if (it.id != id) continue;
            f.accept(it);
            save(c, list);
            if (it.on) schedule(c, it);
            else cancel(c, it);
            return;
        }
    }

    static synchronized void remove(Context c, int id) {
        List<Item> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id != id) continue;
            cancel(c, list.get(i));
            list.remove(i);
            save(c, list);
            return;
        }
    }

    /* ----------------------------- 排程 ----------------------------- */

    private static PendingIntent pi(Context c, int id) {
        Intent i = new Intent(c, CronReceiver.class)
                .setAction("com.agentos.vmprobe.CRON_" + id)
                .putExtra("id", id);
        return PendingIntent.getBroadcast(c, 7000 + id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c, Item it) {
        if (it == null || !it.on || it.cmd.trim().isEmpty()) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long next = it.nextAt();
        long now = System.currentTimeMillis();
        if (next <= now) next = now + 5000;   // 新建/刚跑完：5 秒后就来一次，用户能立刻看到效果
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(c, it.id));
        } catch (Throwable t) {
            /* 个别机型对精确闹钟有额外限制，退回不精确的也比不排强 */
            try {
                am.set(AlarmManager.RTC_WAKEUP, next, pi(c, it.id));
            } catch (Throwable ignored) {
            }
        }
    }

    static void cancel(Context c, Item it) {
        if (it == null) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            am.cancel(pi(c, it.id));
        } catch (Throwable ignored) {
        }
    }

    /** 开机、装新包、App 打开时都调一次：闹钟在重启后一定会丢，不重排就等于这条任务没了 */
    static void scheduleAll(Context c) {
        for (Item it : all(c)) {
            if (it.on && !it.cmd.trim().isEmpty()) schedule(c, it);
        }
    }

    /** 跑完之后：记时间、排下一次（失败也要继续跑，不然一次网络抖动就把任务废掉） */
    static void afterRun(Context c, int id, int exit, String note) {
        List<Item> list = all(c);
        for (Item it : list) {
            if (it.id != id) continue;
            it.lastAt = System.currentTimeMillis();
            it.lastExit = exit;
            it.lastNote = note == null ? "" : note;
            save(c, list);
            if (it.on) schedule(c, it);
            return;
        }
    }

    /* ----------------------------- 展示用 ----------------------------- */

    static String everyText(int min) {
        if (min % 1440 == 0) return "每 " + (min / 1440) + " 天";
        if (min % 60 == 0) return "每 " + (min / 60) + " 小时";
        return "每 " + min + " 分钟";
    }

    static String whenText(long ts) {
        if (ts <= 0) return "还没跑过";
        return new SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(new Date(ts));
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable e) {
            return def;
        }
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Throwable e) {
            return 0;
        }
    }
}