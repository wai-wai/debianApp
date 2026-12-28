package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.5.121：maccms 本地站「去会员入口 / 会员页面」幂等自愈。
 *
 * 背景（真机实测根因）：
 *   ① 「导入片库」脚本会 DROP DATABASE maccms10 再整库导入，只保留 mac_admin；
 *      而片库 SQL 里 mac_group 为空，type-grant.sql 只有 UPDATE、没有 INSERT，
 *      于是游客用户组不存在 → maccms 的 check_user_popedom() 拒绝所有详情/分类页，
 *      自动跳到 /index.php/user/index（会员中心）——用户看到的「会员页面」就是它。
 *   ② 模板里的「分享邀请」面板（invite-vip-note / VIP限时特惠）、消息中心铃铛、
 *      充值/升级弹窗会在换皮肤、重装模板或缓存命中时回退；
 *   ③ bottom-nav.js 没有版本戳，WebView 旧缓存可能继续生成「会员」tab；
 *   ④ /index.php/user/* 与 /user/* 路由本身可达，直接打开就是会员中心/登录页。
 *
 * 本类直接读写 rootfs 文件（升级/重装/换皮肤后打开 App、打开站点或点「修复网站」都会跑），
 * 同时用 guest 命令恢复 mac_group + 分类授权、reload nginx 并清 PHP 模板缓存：
 *   - 文件写入全部幂等（内容相同就不写），修改前保留 .bak-agentos-guard 备份；
 *   - 覆盖 template/* 各套皮肤以及 static / static_new 下可能存在的 bottom-nav.js；
 *   - 前端守卫脚本 + CSS 作为最后一道保险，WebView 每次打开影视站清缓存并重新注入。
 */
final class MaccmsSiteGuard {
    static final String VERSION = "2026122802";
    private static final String PREFS = "maccms_site_guard";
    private static final String LOG_REL = "rootfs/var/log/agentos-site-guard.log";
    private static final String MARK = "AGENTOS-SITE-GUARD";
    private static final String CSS_MARK = "AGENTOS-SITE-GUARD-CSS";
    private static final String SHARE_EMPTY = "<!-- agentos-site-guard: share/invite/vip panel removed -->\n";
    private static final String BELL_EMPTY = "<!-- agentos-site-guard: notify bell removed -->\n";
    private static final String RECHARGE_EMPTY = "<!-- agentos-site-guard: recharge modal removed -->\n";
    private static final String GATE_EMPTY = "<!-- agentos-site-guard: popedom upgrade gate removed -->\n";

    private MaccmsSiteGuard() {
    }

    static final class Status {
        boolean installed;
        boolean guardJs;
        boolean guardCss;
        boolean includeHooked;
        boolean navVersioned;
        boolean shareNeutralized;
        boolean nginxRule;
        String state = "未安装";
        String summary = "";
        String lastResult = "";
        long lastTime;
    }

    static final class Result {
        boolean ok;
        boolean changed;
        boolean pendingDb;
        String message = "";
        Status status;
    }

    private static File root(Context c) {
        return new File(c.getFilesDir(), "rootfs/opt/maccms10");
    }

    private static File logFile(Context c) {
        return new File(c.getFilesDir(), LOG_REL);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String readText(File f) {
        if (f == null || !f.isFile()) return "";
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable e) {
            return "";
        }
    }

    private static boolean writeIfChanged(File f, String content, boolean backup) throws IOException {
        if (f == null) return false;
        String old = f.isFile() ? readText(f) : "";
        if (f.isFile() && content.equals(old)) return false;
        if (backup && f.isFile()) {
            File bak = new File(f.getParentFile(), f.getName() + ".bak-agentos-guard");
            if (!bak.isFile()) copyFile(f, bak);
        }
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        File tmp = new File(f.getParentFile(), f.getName() + ".agentos-tmp");
        try (FileOutputStream fo = new FileOutputStream(tmp)) {
            fo.write(content.getBytes("UTF-8"));
        }
        if (f.exists()) //noinspection ResultOfMethodCallIgnored
            f.delete();
        if (!tmp.renameTo(f)) {
            copyFile(tmp, f);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        return true;
    }

    private static void copyFile(File src, File dst) {
        try (InputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (Throwable ignored) {
        }
    }

    private static String readAsset(Context c, String path) {
        try (InputStream in = c.getAssets().open(path)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable e) {
            return "";
        }
    }

    private static boolean writeAssetIfChanged(Context c, String asset, File dst, boolean backup)
            throws IOException {
        String s = readAsset(c, asset);
        if (s.isEmpty()) return false;
        return writeIfChanged(dst, s, backup);
    }

    /** 递归清理目录内容，返回删除的文件数量（目录保留） */
    private static int clearDir(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] cs = dir.listFiles();
        if (cs == null) return 0;
        int n = 0;
        for (File f : cs) {
            if (f.isDirectory()) {
                n += clearDir(f);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            } else {
                if (f.delete()) n++;
            }
        }
        return n;
    }

    /** 去掉 bottom-nav.js 里生成「会员」tab 的 push（保留 data-bnav-user 的通用渲染器，CSS/JS 兜底隐藏） */
    static boolean patchBottomNavFile(File f, boolean backup) {
        if (f == null || !f.isFile()) return false;
        try {
            String s = readText(f);
            String orig = s;
            int idx = s.indexOf("i.push({role:\"user\"");
            if (idx >= 0) {
                int close = s.indexOf("}),i}", idx);
                if (close > idx) {
                    int start = (idx > 0 && s.charAt(idx - 1) == ',') ? idx - 1 : idx;
                    s = s.substring(0, start) + s.substring(close + 2);
                }
            }
            int idx2 = s.indexOf("i.push({role:'user'");
            if (idx2 >= 0) {
                int close = s.indexOf("}),i}", idx2);
                if (close > idx2) {
                    int start = (idx2 > 0 && s.charAt(idx2 - 1) == ',') ? idx2 - 1 : idx2;
                    s = s.substring(0, start) + s.substring(close + 2);
                }
            }
            if (s.equals(orig)) return false;
            return writeIfChanged(f, s, backup);
        } catch (Throwable e) {
            return false;
        }
    }

    /** 递归找 bottom-nav.js（最多 depth 层，避免全站大遍历） */
    private static int patchBottomNavTree(File dir, int depth) {
        if (dir == null || !dir.isDirectory() || depth < 0) return 0;
        int n = 0;
        File[] cs = dir.listFiles();
        if (cs == null) return 0;
        for (File f : cs) {
            if (f.isDirectory()) {
                n += patchBottomNavTree(f, depth - 1);
            } else if ("bottom-nav.js".equals(f.getName())) {
                if (patchBottomNavFile(f, true)) n++;
            }
        }
        return n;
    }

    private static String removeNotifyBellBlock(String s) {
        try {
            Pattern p = Pattern.compile("\\{if condition=\"\\$GLOBALS\\['config'\\]\\['user'\\]\\['status'\\] eq 1\"\\}\\s*"
                    + "\\{include file=\"module/notify_bell\" /\\}\\s*<li class=\"top_ico\">\\s*\\{/if\\}\\s*");
            Matcher m = p.matcher(s);
            if (m.find()) return m.replaceAll("");
            s = s.replace("{include file=\"module/notify_bell\" /}", "{* agentos-site-guard: notify bell removed *}");
            return s;
        } catch (Throwable e) {
            return s;
        }
    }

    private static String removeMacUserBlock(String s) {
        if (s == null || !s.contains("class=\"mac_user top_link\"")) return s;
        StringBuilder sb = new StringBuilder();
        boolean skipping = false;
        for (String line : s.split("\n", -1)) {
            if (!skipping && line.contains("class=\"mac_user top_link\"")) skipping = true;
            if (!skipping) sb.append(line).append('\n');
            if (skipping && line.contains("</li>")) skipping = false;
        }
        String out = sb.toString();
        return out.endsWith("\n") && !s.endsWith("\n") ? out.substring(0, out.length() - 1) : out;
    }

    private static String bumpInclude(String inc) {
        String s = inc;
        /* 修正旧补丁可能写坏的反斜杠占位符 */
        s = s.replace("{\\$maccms.path_tpl}", "{$maccms.path_tpl}");
        /* agentos-ui.css 版本戳升级，避免旧 CSS 缓存 */
        if (s.contains("agentos-ui.css")) {
            s = s.replaceAll("agentos-ui\\.css(?:\\?v=[^\"']*)?", "agentos-ui.css?v=" + VERSION);
        } else {
            s = s + "\n<link rel=\"stylesheet\" href=\"{$maccms.path_tpl}asset/css/agentos-ui.css?v=" + VERSION + "\">";
        }
        if (!s.contains("agentos-site-guard.css")) {
            s = s + "\n<link rel=\"stylesheet\" href=\"{$maccms.path_tpl}asset/css/agentos-site-guard.css?v=" + VERSION + "\">";
        } else {
            s = s.replaceAll("agentos-site-guard\\.css(?:\\?v=[^\"']*)?", "agentos-site-guard.css?v=" + VERSION);
        }
        if (!s.contains("agentos-site-guard.js")) {
            s = s + "\n<script src=\"{$maccms.path_tpl}asset/js/agentos-site-guard.js?v=" + VERSION + "\"></script>";
        } else {
            s = s.replaceAll("agentos-site-guard\\.js(?:\\?v=[^\"']*)?", "agentos-site-guard.js?v=" + VERSION);
        }
        if (!s.endsWith("\n")) s = s + "\n";
        return s;
    }

    private static String bumpBottomNavTag(String footNav) {
        if (footNav == null || !footNav.contains("bottom-nav.js")) return footNav;
        return footNav.replaceAll("bottom-nav\\.js(?:\\?v=[^\"'\\s<]*)?", "bottom-nav.js?v=" + VERSION);
    }

    private static int patchTheme(Context c, File theme) {
        int n = 0;
        File html = new File(theme, "html");
        if (!html.isDirectory()) return 0;
        try {
            /* 1) 分享/邀请/VIP 面板整份换成空壳（原文件只备份一次） */
            File share = new File(html, "widget/share.html");
            if (share.isFile() && writeIfChanged(share, SHARE_EMPTY, true)) n++;
            /* 2) 充值弹窗、会员升级门、消息中心铃铛：空壳 */
            File rc = new File(html, "widget/recharge_modal.html");
            if (rc.isFile() && writeIfChanged(rc, RECHARGE_EMPTY, true)) n++;
            File gate = new File(html, "widget/popedom_upgrade_gate.html");
            if (gate.isFile() && writeIfChanged(gate, GATE_EMPTY, true)) n++;
            File bell = new File(html, "module/notify_bell.html");
            if (bell.isFile() && writeIfChanged(bell, BELL_EMPTY, true)) n++;
            /* 3) 头部：消息中心 / 会员登录头像入口 */
            for (String rel : new String[]{
                    "widget/head_block_mobile_default.html",
                    "widget/head_block_pc.html",
                    "module/mac_catalog_filter_head.html"}) {
                File hf = new File(html, rel);
                if (!hf.isFile()) continue;
                String old = readText(hf);
                String s = removeNotifyBellBlock(old);
                s = removeMacUserBlock(s);
                if (!s.equals(old) && writeIfChanged(hf, s, true)) n++;
            }
            /* 4) bottom-nav.js 去会员 tab + 模板引用加版本戳（缓存失效） */
            File navJs = new File(theme, "asset/js/bottom-nav.js");
            if (patchBottomNavFile(navJs, true)) n++;
            File footNav = new File(html, "widget/foot_nav.html");
            if (footNav.isFile()) {
                String old = readText(footNav);
                String s = bumpBottomNavTag(old);
                if (!s.equals(old) && writeIfChanged(footNav, s, true)) n++;
            }
            /* 5) 铺守卫脚本/CSS 到皮肤资源目录 */
            File gjs = new File(theme, "asset/js/agentos-site-guard.js");
            File gcss = new File(theme, "asset/css/agentos-site-guard.css");
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.js", gjs, false)) n++;
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.css", gcss, false)) n++;
            /* 6) include.html 挂守卫并刷新版本戳 */
            File inc = new File(html, "public/include.html");
            if (inc.isFile()) {
                String old = readText(inc);
                String s = bumpInclude(old);
                if (!s.equals(old) && writeIfChanged(inc, s, true)) n++;
            }
            /* 7) 其他模板意外残留的 bottom-nav.js 也一并处理 */
            n += patchBottomNavTree(new File(theme, "asset"), 3);
        } catch (Throwable e) {
            LogUtil.log("site-guard patchTheme " + theme.getName() + ": " + e);
        }
        return n;
    }

    private static final class LogUtil {
        static void log(String s) {
            try {
                android.util.Log.i("MaccmsSiteGuard", s == null ? "" : s);
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean patchNginxFile(File f) {
        if (f == null || !f.isFile()) return false;
        try {
            String s = readText(f);
            if (s.contains("agentos-no-member")) return false;
            if (!s.contains("root /opt/maccms10;")) return false;
            String rule = "\n# agentos-no-member 3.5.121: 本地站无账号体系，会员/登录/充值/邀请页统一回首页\n"
                    + "location ~* ^/(index\\.php/)?user(/|$) {\n"
                    + "    return 302 /;\n"
                    + "}\n";
            int idx = s.indexOf("root /opt/maccms10;");
            int eol = s.indexOf('\n', idx);
            String out = (eol >= 0)
                    ? s.substring(0, eol + 1) + rule + s.substring(eol + 1)
                    : s + "\n" + rule;
            return writeIfChanged(f, out, true);
        } catch (Throwable e) {
            return false;
        }
    }

    private static int patchNginx(Context c) {
        int n = 0;
        File nginx = new File(c.getFilesDir(), "rootfs/etc/nginx");
        if (!nginx.isDirectory()) return 0;
        for (String sub : new String[]{"snippets", "sites-enabled"}) {
            File d = new File(nginx, sub);
            File[] fs = d.listFiles();
            if (fs == null) continue;
            for (File f : fs) {
                if (f.isFile() && (f.getName().endsWith(".conf") || !f.getName().contains("."))) {
                    if (patchNginxFile(f)) n++;
                }
            }
        }
        /* 3.4.72 的 https-toggle on / 模板重装会把 rootfs/tmp 里的模板配置重新拷进 sites-enabled，
         * 只改活性配置会被覆盖回旧版（3.5.121 真机复现）。这里把两份模板源也同步打上规则。 */
        for (String rel : new String[]{
                "rootfs/tmp/agentos-maccms-shared.conf",
                "rootfs/tmp/maccms-shared.conf",
                "rootfs/tmp/agentos-maccms-site.conf",
                "rootfs/tmp/maccms-site.conf"}) {
            File f = new File(c.getFilesDir(), rel);
            if (f.isFile() && patchNginxFile(f)) n++;
        }
        return n;
    }

    private static String runGuest(Context c, String cmd) {
        File out = new File(c.getCacheDir(), "maccms-site-guard.out");
        //noinspection ResultOfMethodCallIgnored
        out.delete();
        String ret = null;
        int[] slots = {3, 0, 1};
        for (int sl : slots) {
            try {
                ret = MainActivity.nativeExecExternal(c.getFilesDir().getAbsolutePath(),
                        cmd, out.getAbsolutePath(), sl);
            } catch (Throwable e) {
                ret = "执行失败：" + e;
                break;
            }
            if (ret != null && ret.contains("繁忙")) continue;
            break;
        }
        String fileOut = readText(out).trim();
        if (!fileOut.isEmpty()) return fileOut;
        return ret == null ? "" : ret.trim();
    }

    private static void appendLog(Context c, String line) {
        try {
            File lf = logFile(c);
            File parent = lf.getParentFile();
            if (parent != null && !parent.exists()) //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            try (FileOutputStream fo = new FileOutputStream(lf, true)) {
                fo.write((line + "\n").getBytes("UTF-8"));
            }
        } catch (Throwable ignored) {
        }
    }

    private static String tail(String s, int lines) {
        if (s == null) return "";
        String[] a = s.replace("\r", "").split("\n");
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, a.length - lines);
        for (int i = start; i < a.length; i++) {
            if (a[i].trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(a[i].trim());
        }
        return sb.toString();
    }

    static Status inspect(Context c) {
        Status st = new Status();
        File dir = root(c);
        if (!dir.isDirectory()) {
            st.installed = false;
            st.state = "未安装";
            return st;
        }
        st.installed = true;
        File theme = new File(dir, "template/default");
        st.guardJs = new File(theme, "asset/js/agentos-site-guard.js").isFile();
        st.guardCss = new File(theme, "asset/css/agentos-site-guard.css").isFile();
        String inc = readText(new File(theme, "html/public/include.html"));
        st.includeHooked = inc.contains("agentos-site-guard.js") && inc.contains("agentos-ui.css");
        String foot = readText(new File(theme, "html/widget/foot_nav.html"));
        st.navVersioned = foot.contains("bottom-nav.js?v=" + VERSION);
        String share = readText(new File(theme, "html/widget/share.html"));
        st.shareNeutralized = share.trim().equals(SHARE_EMPTY.trim());
        StringBuilder nginxAll = new StringBuilder();
        File nginx = new File(c.getFilesDir(), "rootfs/etc/nginx");
        for (String sub : new String[]{"snippets", "sites-enabled"}) {
            File d = new File(nginx, sub);
            File[] fs = d.listFiles();
            if (fs == null) continue;
            for (File f : fs) {
                if (f.isFile()) nginxAll.append(readText(f)).append('\n');
            }
        }
        st.nginxRule = nginxAll.indexOf("agentos-no-member") >= 0;
        int ok = (st.guardJs ? 1 : 0) + (st.guardCss ? 1 : 0) + (st.includeHooked ? 1 : 0)
                + (st.navVersioned ? 1 : 0) + (st.shareNeutralized ? 1 : 0) + (st.nginxRule ? 1 : 0);
        st.state = ok >= 6 ? "已启用" : (ok == 0 ? "未修复" : "待补齐");
        st.summary = "守卫脚本 " + (st.guardJs ? "✓" : "✗")
                + " · CSS " + (st.guardCss ? "✓" : "✗")
                + " · include 挂载 " + (st.includeHooked ? "✓" : "✗")
                + " · 导航版本戳 " + (st.navVersioned ? "✓" : "✗")
                + " · 分享/VIP弹窗清除 " + (st.shareNeutralized ? "✓" : "✗")
                + " · 会员页路由重定向 " + (st.nginxRule ? "✓" : "✗");
        SharedPreferences sp = prefs(c);
        st.lastResult = sp.getString("last_result", "");
        st.lastTime = sp.getLong("last_time", 0L);
        return st;
    }

    /**
     * 幂等修复入口。可在后台线程反复调用；文件内容一致时不会重复写，也不会覆盖备份。
     *
     * @param trigger    startup / siteview-open / manual / install / vod-import
     * @param runShell   true 时同步执行 guest 脚本（恢复数据库用户组 + reload nginx + 清 PHP 缓存）
     */
    static Result heal(Context c, String trigger, boolean runShell) {
        Result r = new Result();
        r.status = inspect(c);
        File dir = root(c);
        if (!dir.isDirectory()) {
            r.ok = true;
            r.status.state = "未安装";
            r.message = "未安装苹果CMS影视站，跳过修复";
            return r;
        }
        int changes = 0;
        r.ok = true;
        try {
            /* 0) 把 SQL/脚本写入站点目录（供 guest 执行） */
            File sqlF = new File(dir, "agentos-site-guard.sql");
            File shF = new File(dir, "agentos-site-guard.sh");
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.sql", sqlF, false)) changes++;
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.sh", shF, false)) changes++;
            //noinspection ResultOfMethodCallIgnored
            shF.setExecutable(true, false);
            /* 1) 所有皮肤目录 */
            File tplRoot = new File(dir, "template");
            File[] themes = tplRoot.listFiles();
            if (themes != null) {
                for (File theme : themes) {
                    if (theme.isDirectory()) changes += patchTheme(c, theme);
                }
            }
            /* 2) static / static_new 等实际加载路径里的 bottom-nav.js 兜底 */
            changes += patchBottomNavTree(new File(dir, "static"), 3);
            changes += patchBottomNavTree(new File(dir, "static_new"), 3);
            /* 3) nginx：/user/* 与 /index.php/user/* 重定向首页 */
            changes += patchNginx(c);
            /* 4) 清 PHP 模板/数据缓存（文件层先清一遍，脚本里再清一遍） */
            int cleared = clearDir(new File(dir, "runtime/temp")) + clearDir(new File(dir, "runtime/cache"));
            if (cleared > 0) changes++;
        } catch (Throwable e) {
            r.ok = false;
            r.message = "写入站点文件失败：" + e;
        }
        String shellOut = "";
        if (runShell) {
            try {
                shellOut = runGuest(c, "sh /opt/maccms10/agentos-site-guard.sh 2>&1");
            } catch (Throwable e) {
                shellOut = "执行失败：" + e;
            }
        }
        boolean dbFail = shellOut.contains("SITE-GUARD-DB-FAIL") || shellOut.contains("SITE-GUARD-NGINX-TEST-FAIL");
        r.pendingDb = runShell && !dbFail
                && (shellOut.contains("SITE-GUARD-DB-SKIP-NOT-RUNNING") || shellOut.contains("SITE-GUARD-NGINX-SKIP-NOT-RUNNING"));
        if (runShell) r.ok = r.ok && !dbFail;
        r.changed = changes > 0;
        if (r.message == null || r.message.isEmpty()) {
            if (!runShell) {
                r.message = changes > 0 ? "网站会员入口已修复（" + changes + " 项文件/缓存）" : "网站会员入口已是最新";
            } else if (r.ok && r.pendingDb) {
                r.message = (changes > 0 ? "网站会员入口文件已修复（" + changes + " 项）" : "网站会员入口文件已是最新")
                        + "；影视站服务尚未启动，数据库用户组/路由待服务就绪后自动补齐";
            } else if (r.ok) {
                r.message = (changes > 0 ? "网站会员入口已修复（" + changes + " 项文件/缓存）" : "网站会员入口已是最新")
                        + "；用户组/分类授权已恢复，路由已重载，缓存已清";
            } else {
                r.message = "网站会员入口文件已处理，但数据库/路由自愈未完成：" + tail(shellOut, 4);
            }
        }
        r.status = inspect(c);
        try {
            SharedPreferences.Editor ed = prefs(c).edit();
            ed.putString("last_result", r.message);
            ed.putLong("last_time", System.currentTimeMillis());
            ed.apply();
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            appendLog(c, ts + " [" + trigger + "] changed=" + changes + " ok=" + r.ok
                    + " :: " + r.message + (shellOut.isEmpty() ? "" : " || " + tail(shellOut, 6)));
            if (changes > 0 || !r.ok || !"startup".equals(trigger)) {
                LogUtil.log("heal[" + trigger + "] " + r.message);
            }
        } catch (Throwable ignored) {
        }
        return r;
    }
}