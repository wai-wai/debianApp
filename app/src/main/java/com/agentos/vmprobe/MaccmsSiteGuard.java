package com.agentos.vmprobe;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;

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
    static final String VERSION = "2026123001";
    private static final String PREFS = "maccms_site_guard";
    private static final int MAX_LOG_LINES = 60;
    private static final String LOG_REL = "rootfs/var/log/agentos-site-guard.log";
    private static final String MARK = "AGENTOS-SITE-GUARD";
    private static final String CSS_MARK = "AGENTOS-SITE-GUARD-CSS";
    private static final String SHARE_EMPTY = "<!-- agentos-site-guard: share/invite/vip panel removed -->\n";
    private static final String COPY_EMPTY = "<!-- agentos-site-guard: share copy modal removed -->\n";
    private static final String BELL_EMPTY = "<!-- agentos-site-guard: notify bell removed -->\n";
    private static final String RECHARGE_EMPTY = "<!-- agentos-site-guard: recharge modal removed -->\n";
    private static final String GATE_EMPTY = "<!-- agentos-site-guard: popedom upgrade gate removed -->\n";
    private static final Pattern VIP_RE = Pattern.compile("VIP|invite-vip-note|VIP限时特惠");
    private static final Pattern SHARE_RE = Pattern.compile(
            "open-share|am-share|play_share|btn_share|share-drop-wrap|invite-share-panel|data-share-mid");
    private static final Pattern P_SHARE_LI = Pattern.compile(
            "<li[^>]*play-but-item--share[^>]*>[\\s\\S]*?</li>\\s*");
    private static final Pattern P_SHARE_BTN_DIV = Pattern.compile(
            "<div class=\"playbtn o_share[^\"]*\">[\\s\\S]*?</div>\\s*");
    private static final Pattern P_PLAY_SHARE = Pattern.compile(
            "<div class=\"play_share\"[^>]*>[\\s\\S]*?</div>\\s*");
    private static final Pattern P_OPEN_SHARE_A = Pattern.compile(
            "<a\\b[^>]*class=\"[^\"]*open-share[^\"]*\"[^>]*>[\\s\\S]*?</a>\\s*");
    private static final Pattern P_INVITE_JS = Pattern.compile(
            "<script[^>]*auth-invite-collapsible\\.js[^>]*>\\s*</script>\\s*");

    private MaccmsSiteGuard() {
    }

    static final class Check {
        boolean ok;
        boolean skip;
        String name = "";
        String detail = "";

        Check(boolean ok, boolean skip, String name, String detail) {
            this.ok = ok;
            this.skip = skip;
            this.name = name == null ? "" : name;
            this.detail = detail == null ? "" : detail;
        }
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
        long lastCheckTime;
        int lastChanges;
        String lastLog = "";
        /** 3.5.132：持久化的最近 60 条修复/自愈日志原文（重启后仍可查看/复制/导出） */
        String fullLog = "";
        final List<Check> checks = new ArrayList<>();
        int okCount;
        int failCount;
        int skipCount;
    }

    static final class Result {
        boolean ok;
        boolean changed;
        boolean pendingDb;
        long elapsedMs;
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
    private static String removeBottomNavUserCalls(String s) {
        String[] needles = {"i.push({role:\"user\"", "i.push({role:'user'"};
        for (String needle : needles) {
            int guard = 0;
            while (guard++ < 32) {
                int idx = s.indexOf(needle);
                if (idx < 0) break;
                int p = s.indexOf('(', idx);
                if (p < 0) break;
                int depth = 0;
                boolean inStr = false, esc = false;
                char q = 0;
                int end = -1;
                for (int k = p; k < s.length(); k++) {
                    char ch = s.charAt(k);
                    if (inStr) {
                        if (esc) { esc = false; continue; }
                        if (ch == '\\') { esc = true; continue; }
                        if (ch == q) inStr = false;
                    } else if (ch == '\"' || ch == '\'') {
                        inStr = true; q = ch;
                    } else if (ch == '(') {
                        depth++;
                    } else if (ch == ')') {
                        depth--;
                        if (depth == 0) { end = k + 1; break; }
                    }
                }
                if (end < 0) break;
                int start = idx;
                boolean prevComma = start > 0 && s.charAt(start - 1) == ',';
                if (prevComma) {
                    start--;
                } else if (end < s.length() && (s.charAt(end) == ',' || s.charAt(end) == ';')) {
                    /* 非逗号表达式场景：顺便吃掉调用后的分隔符（含 3.5.131 兼容的 i.push({role:"user",...}); 写法） */
                    end++;
                }
                s = s.substring(0, start) + s.substring(end);
            }
        }
        return s;
    }

    static boolean patchBottomNavFile(File f, boolean backup) {
        if (f == null || !f.isFile()) return false;
        try {
            String s = readText(f);
            String patched = removeBottomNavUserCalls(s);
            if (patched.equals(s)) return false;
            return writeIfChanged(f, patched, backup);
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

    /** 3.5.132：清理前台模板残留的 VIP 文案与分享/邀请推广锚点（不改动播放列表、选集、投屏脚本） */
    static String cleanVipShareHtml(String s) {
        if (s == null || s.isEmpty()) return s;
        if (!s.contains("VIP") && !s.contains("open-share") && !s.contains("am-share")
                && !s.contains("play_share") && !s.contains("btn_share") && !s.contains("data-share-mid")
                && !s.contains("auth-invite-collapsible")) return s;
        String out = s;
        out = P_INVITE_JS.matcher(out).replaceAll("");
        out = P_SHARE_LI.matcher(out).replaceAll("");
        out = P_SHARE_BTN_DIV.matcher(out).replaceAll("");
        out = P_PLAY_SHARE.matcher(out).replaceAll("");
        out = P_OPEN_SHARE_A.matcher(out).replaceAll("");
        out = out.replace("<span class=\"mac_vip_badge\">VIP</span>", "");
        out = out.replace("在线播放,在线播放,开通VIP体验更畅快。", "在线播放");
        out = out.replace("提示：购买VIP会员组，享受超级权限，谢谢支持", "观看完整内容");
        out = out.replace("VIP限时特惠，畅看全场", "");
        /* 前台模板里残留的大写 VIP 只可能是可见文案/角标；用户中心页面已被 nginx 302 且不在清理范围 */
        out = out.replace("VIP", "");
        return out;
    }

    private static boolean isBackupName(String name) {
        return name == null || name.contains(".bak") || name.endsWith(".orig")
                || name.endsWith(".agentos-tmp") || name.endsWith(".md");
    }

    private static int patchVipShareTree(File dir, File htmlRoot, boolean userDir) {
        if (dir == null || !dir.isDirectory()) return 0;
        int n = 0;
        File[] cs = dir.listFiles();
        if (cs == null) return 0;
        for (File f : cs) {
            if (f.isDirectory()) {
                n += patchVipShareTree(f, htmlRoot, userDir || "user".equals(f.getName()));
                continue;
            }
            if (userDir || isBackupName(f.getName()) || !f.getName().endsWith(".html")) continue;
            try {
                String old = readText(f);
                String cleaned = cleanVipShareHtml(old);
                if (!cleaned.equals(old) && writeIfChanged(f, cleaned, true)) n++;
            } catch (Throwable ignored) {
            }
        }
        return n;
    }

    private static void collectResidual(File dir, File htmlRoot, Pattern pat, boolean userDir,
                                        List<String> hits, int limit) {
        if (dir == null || !dir.isDirectory() || hits.size() >= limit) return;
        File[] cs = dir.listFiles();
        if (cs == null) return;
        for (File f : cs) {
            if (hits.size() >= limit) return;
            if (f.isDirectory()) {
                collectResidual(f, htmlRoot, pat, userDir || "user".equals(f.getName()), hits, limit);
                continue;
            }
            if (userDir || isBackupName(f.getName()) || !f.getName().endsWith(".html")) continue;
            String s = readText(f);
            if (s.isEmpty()) continue;
            Matcher m = pat.matcher(s);
            int cnt = 0;
            while (m.find() && cnt < 99) cnt++;
            if (cnt > 0) {
                String rel = f.getAbsolutePath();
                String rootPath = htmlRoot.getAbsolutePath() + File.separator;
                if (rel.startsWith(rootPath)) rel = rel.substring(rootPath.length());
                hits.add(rel.replace('\\', '/') + "（" + cnt + " 处）");
            }
        }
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
            /* 3.5.132：分享复制弹窗整份换成空壳，并清理前台模板残留 VIP 文案/分享锚点 */
            File copy = new File(html, "widget/copy.html");
            if (copy.isFile() && writeIfChanged(copy, COPY_EMPTY, true)) n++;
            n += patchVipShareTree(html, html, false);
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

    private static final String KEY_REPAIR_LOG = "repair_log";

    /** 3.5.132：日志/报告/导出里对 token、sid、口令等敏感参数脱敏，避免复制或导出时泄露 */
    static String redactSensitive(String s) {
        if (s == null) return "";
        String r = s.replaceAll(
                "(?i)((?:^|[?&\\s\"'<(]))(token|sid|access_token|password|passwd|pwd)=([^&\\s\"'<>)]*)",
                "$1$2=***");
        r = r.replaceAll("(?i)(Authorization\\s*[:=]\\s*(?:Bearer|Basic)\\s+)[A-Za-z0-9._~+/=-]+", "$1***");
        return r;
    }

    private static String readRepairLog(Context c) {
        String s = "";
        try {
            s = prefs(c).getString(KEY_REPAIR_LOG, "");
        } catch (Throwable ignored) {
        }
        if (s == null) s = "";
        if (s.trim().isEmpty()) s = readTailText(logFile(c), 8192).trim();
        return redactSensitive(s);
    }

    private static void appendLog(Context c, String line) {
        line = redactSensitive(line);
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
        try {
            /* 3.5.132：最近 60 条修复/自愈日志落 SharedPreferences，重启后不会被 startup-retry 挤出 */
            String old = prefs(c).getString(KEY_REPAIR_LOG, "");
            String all = (old == null || old.isEmpty()) ? line : old + "\n" + line;
            String[] arr = all.replace("\r", "").split("\n");
            if (arr.length > MAX_LOG_LINES) {
                StringBuilder sb = new StringBuilder();
                for (int i = arr.length - MAX_LOG_LINES; i < arr.length; i++) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(arr[i]);
                }
                all = sb.toString();
            }
            prefs(c).edit().putString(KEY_REPAIR_LOG, all).apply();
        } catch (Throwable ignored) {
        }
    }

    private static String tailLines(String s, int lines) {
        if (s == null) return "";
        String[] a = s.replace("\r", "").split("\n");
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, a.length - Math.max(1, lines));
        for (int i = start; i < a.length; i++) {
            if (a[i].trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(a[i].trim());
        }
        return sb.toString();
    }

    /** 3.5.132：把最近一次完整体检报告保存下来（重启后导出/查看仍包含完整报告） */
    private static void saveReportSnapshot(SharedPreferences sp, Status st) {
        try {
            JSONArray arr = new JSONArray();
            for (Check ck : st.checks) {
                JSONArray row = new JSONArray();
                row.put(ck.skip ? "skip" : (ck.ok ? "ok" : "fail"));
                row.put(ck.name);
                row.put(redactSensitive(ck.detail));
                arr.put(row);
            }
            sp.edit().putString("last_report_state", st.state)
                    .putString("last_report_summary", st.summary)
                    .putString("last_report_checks", arr.toString())
                    .putLong("last_report_time", st.lastCheckTime)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    /** 卡片「查看完整日志/复制/导出」用：最近体检报告 + 最近修复记录 + 最近 60 条日志原文 */
    static String exportReport(Context c, Status st) {
        StringBuilder sb = new StringBuilder();
        sb.append("网站守卫体检报告\n");
        if (st == null) {
            sb.append("（无体检数据）\n");
            return sb.toString();
        }
        sb.append("状态：").append(st.state).append("（").append(st.summary).append("）\n");
        sb.append("最近检查：").append(fmtTime(st.lastCheckTime)).append('\n');
        sb.append("最近修复：").append(fmtTime(st.lastTime))
                .append(" · 修复项数 ").append(Math.max(0, st.lastChanges)).append('\n');
        if (!st.lastResult.isEmpty()) sb.append("最近修复记录：").append(st.lastResult).append('\n');
        for (Check ck : st.checks) {
            sb.append(ck.skip ? "○ " : (ck.ok ? "✓ " : "✗ "))
                    .append(ck.name).append("：").append(ck.detail).append('\n');
        }
        String log = st.fullLog == null || st.fullLog.isEmpty() ? readRepairLog(c) : st.fullLog;
        sb.append("\n最近修复日志（最多 ").append(MAX_LOG_LINES).append(" 条）：\n");
        sb.append(log == null || log.trim().isEmpty() ? "暂无记录" : log.trim()).append('\n');
        return redactSensitive(sb.toString());
    }

    private static String fmtTime(long t) {
        if (t <= 0) return "尚未记录";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(t));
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

    private static String readTailText(File f, int maxBytes) {
        if (f == null || !f.isFile()) return "";
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            if (len <= 0) return "";
            int toRead = (int) Math.min(len, Math.max(256, maxBytes));
            byte[] buf = new byte[toRead];
            raf.seek(len - toRead);
            int n = raf.read(buf);
            if (n <= 0) return "";
            String s = new String(buf, 0, n, "UTF-8");
            if (toRead < len) {
                int nl = s.indexOf('\n');
                if (nl >= 0) s = s.substring(nl + 1);
            }
            return s;
        } catch (Throwable e) {
            return "";
        }
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] cs = dir.listFiles();
        if (cs == null) return 0;
        int n = 0;
        for (File f : cs) {
            if (f.isDirectory()) n += countFiles(f);
            else n++;
        }
        return n;
    }

    private static String joinNames(List<String> names) {
        StringBuilder sb = new StringBuilder();
        for (String s : names) {
            if (sb.length() > 0) sb.append("、");
            sb.append(s);
        }
        return sb.toString();
    }

    private static void addCheck(Status st, boolean ok, boolean skip, String name, String detail) {
        st.checks.add(new Check(ok, skip, name, detail));
        if (skip) st.skipCount++;
        else if (ok) st.okCount++;
        else st.failCount++;
    }

    private static void finishStatus(Status st) {
        if (!st.installed) {
            st.state = "未安装";
            st.summary = "未安装苹果CMS影视站";
            return;
        }
        if (st.failCount > 0) st.state = "待修复";
        else if (st.skipCount > 0) st.state = "部分待验";
        else st.state = "已通过";
        StringBuilder sb = new StringBuilder();
        sb.append("通过 ").append(st.okCount).append(" 项");
        if (st.failCount > 0) sb.append(" · 待修复 ").append(st.failCount).append(" 项");
        if (st.skipCount > 0) sb.append(" · 未运行/未验 ").append(st.skipCount).append(" 项");
        st.summary = sb.toString();
    }

    private static Status inspectInternal(Context c, boolean deep, boolean nginxUp, boolean phpUp, boolean dbUp) {
        Status st = new Status();
        File dir = root(c);
        SharedPreferences sp = prefs(c);
        st.lastResult = sp.getString("last_result", "");
        st.lastTime = sp.getLong("last_time", 0L);
        st.lastChanges = sp.getInt("last_changes", 0);
        /* 3.5.132：手动修复记录单独持久化，启动自愈不会把它覆盖或从最近日志里挤出 */
        if (sp.getLong("manual_time", 0L) > 0L) {
            st.lastResult = sp.getString("manual_result", st.lastResult);
            st.lastTime = sp.getLong("manual_time", st.lastTime);
            st.lastChanges = sp.getInt("manual_changes", st.lastChanges);
        }
        st.lastCheckTime = sp.getLong("last_check_time", 0L);
        st.fullLog = readRepairLog(c);
        st.lastLog = tailLines(st.fullLog, 6);
        if (!dir.isDirectory()) {
            st.installed = false;
            addCheck(st, false, false, "站点档案", "未安装苹果CMS影视站（/opt/maccms10 不存在）");
            finishStatus(st);
            return st;
        }
        st.installed = true;
        File theme = new File(dir, "template/default");

        /* 1) 站点档案：目录 + 安装锁 + 数据库配置 */
        boolean dbPhp = new File(dir, "application/database.php").isFile();
        boolean lock = new File(dir, "application/data/install/install.lock").isFile();
        boolean archiveOk = dbPhp && lock;
        if (archiveOk) {
            addCheck(st, true, false, "站点档案", "/opt/maccms10 · install.lock 与 database.php 就绪");
        } else {
            List<String> miss = new ArrayList<>();
            if (!lock) miss.add("application/data/install/install.lock");
            if (!dbPhp) miss.add("application/database.php");
            addCheck(st, false, false, "站点档案", "站点目录存在，但缺少 " + joinNames(miss));
        }

        /* 2) 守卫脚本：模板 JS/CSS + 站点 SQL/SH */
        File jsF = new File(theme, "asset/js/agentos-site-guard.js");
        File cssF = new File(theme, "asset/css/agentos-site-guard.css");
        File sqlF = new File(dir, "agentos-site-guard.sql");
        File shF = new File(dir, "agentos-site-guard.sh");
        st.guardJs = jsF.isFile();
        st.guardCss = cssF.isFile();
        boolean jsOk = st.guardJs && readText(jsF).contains("AGENTOS-SITE-GUARD");
        boolean cssOk = st.guardCss && readText(cssF).contains("AGENTOS-SITE-GUARD-CSS");
        boolean sqlOk = sqlF.isFile() && readText(sqlF).contains("AGENTOS-SITE-GUARD-SQL");
        boolean shOk = shF.isFile() && readText(shF).contains("AGENTOS-SITE-GUARD-SH");
        boolean guardScriptsOk = jsOk && cssOk && sqlOk && shOk;
        int cacheN = countFiles(new File(dir, "runtime/temp")) + countFiles(new File(dir, "runtime/cache"));
        if (guardScriptsOk && cacheN == 0) {
            addCheck(st, true, false, "守卫脚本", "JS / CSS / SQL / SH 齐全并带版本标记 · 模板缓存已清空");
        } else if (guardScriptsOk) {
            addCheck(st, false, false, "守卫脚本", "脚本齐全，但模板缓存残留 " + cacheN + " 个文件（一键修复会清空）");
        } else {
            List<String> miss = new ArrayList<>();
            if (!jsOk) miss.add("守卫 JS");
            if (!cssOk) miss.add("守卫 CSS");
            if (!sqlOk) miss.add("恢复 SQL");
            if (!shOk) miss.add("执行 SH");
            if (cacheN > 0) miss.add("模板缓存 " + cacheN + " 个");
            addCheck(st, false, false, "守卫脚本", "缺少或未就绪：" + joinNames(miss));
        }

        /* 2.1) 3.5.146：PHP ajax/data 日期兼容修复状态（common.php + Ajax.php） */
        File commonF = new File(dir, "application/common.php");
        File ajaxCtlF = new File(dir, "application/index/controller/Ajax.php");
        if (!commonF.isFile() || !ajaxCtlF.isFile()) {
            addCheck(st, false, true, "PHP ajax 日期修复", "未找到 common.php / Ajax.php（模板不适用）");
        } else {
            String cs = readText(commonF);
            String as = readText(ajaxCtlF);
            boolean commonFixed = cs.contains("is_numeric($info['vod_time'])");
            boolean ajaxFixed = as.contains("is_numeric($v[$pre.'_time'])");
            if (commonFixed && ajaxFixed) {
                addCheck(st, true, false, "PHP ajax 日期修复", "common.php / Ajax.php 已兼容字符串日期与数字时间戳（PHP 8 下 ajax/data 不再 500）");
            } else {
                List<String> bad = new ArrayList<>();
                if (!commonFixed) bad.add("common.php");
                if (!ajaxFixed) bad.add("Ajax.php");
                addCheck(st, false, false, "PHP ajax 日期修复", "仍有 date() 字符串 TypeError 风险：" + joinNames(bad) + "（一键修复会幂等修补）");
            }
        }

        /* 3) CSS/JS 版本戳：include 挂载 + bottom-nav 版本戳与当前 VERSION 一致 */
        String inc = readText(new File(theme, "html/public/include.html"));
        st.includeHooked = inc.contains("agentos-site-guard.js") && inc.contains("agentos-ui.css");
        String foot = readText(new File(theme, "html/widget/foot_nav.html"));
        boolean hasBottomRef = foot.contains("bottom-nav.js");
        boolean navVersionOk = !hasBottomRef || foot.contains("bottom-nav.js?v=" + VERSION);
        st.navVersioned = navVersionOk;
        boolean uiCssVer = inc.contains("agentos-ui.css?v=" + VERSION);
        boolean guardCssVer = inc.contains("agentos-site-guard.css?v=" + VERSION);
        boolean guardJsVer = inc.contains("agentos-site-guard.js?v=" + VERSION);
        boolean versionOk = st.includeHooked && uiCssVer && guardCssVer && guardJsVer && navVersionOk;
        if (versionOk) {
            addCheck(st, true, false, "CSS/JS 版本戳", "include 与底部导航版本戳均为 v" + VERSION);
        } else {
            List<String> bad = new ArrayList<>();
            if (!uiCssVer) bad.add("agentos-ui.css");
            if (!guardCssVer) bad.add("守卫 CSS");
            if (!guardJsVer) bad.add("守卫 JS");
            if (!navVersionOk) bad.add("bottom-nav.js");
            addCheck(st, false, false, "CSS/JS 版本戳", "未带当前版本戳 v" + VERSION + "：" + joinNames(bad));
        }

        /* 4) bottom-nav 导航：去掉生成「会员」tab 的 push */
        String navContent = "";
        File navFile = new File(theme, "asset/js/bottom-nav.js");
        boolean navFound = navFile.isFile();
        if (navFound) navContent = readText(navFile);
        for (String rel : new String[]{"static/js/bottom-nav.js", "static_new/js/bottom-nav.js"}) {
            if (!navFound) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    navFound = true;
                    navContent = readText(f);
                }
            }
        }
        boolean navHasUser = navContent.contains("role:\"user\"") || navContent.contains("role:'user'");
        if (!navFound) {
            addCheck(st, false, true, "bottom-nav 导航", "未发现 bottom-nav.js（模板不适用）");
        } else if (navHasUser) {
            addCheck(st, false, false, "bottom-nav 导航", "bottom-nav.js 仍含会员 tab 生成逻辑");
        } else {
            addCheck(st, true, false, "bottom-nav 导航", "含会员 tab 的 push 已移除");
        }

        /* 5) 会员入口清理：分享/充值/升级门/铃铛/头像入口 */
        File shareF = new File(theme, "html/widget/share.html");
        String share = readText(shareF);
        st.shareNeutralized = share.trim().equals(SHARE_EMPTY.trim());
        boolean shareOk = !shareF.isFile() || st.shareNeutralized;
        File rcF = new File(theme, "html/widget/recharge_modal.html");
        boolean rcOk = !rcF.isFile() || readText(rcF).trim().equals(RECHARGE_EMPTY.trim());
        File gateF = new File(theme, "html/widget/popedom_upgrade_gate.html");
        boolean gateOk = !gateF.isFile() || readText(gateF).trim().equals(GATE_EMPTY.trim());
        File bellF = new File(theme, "html/module/notify_bell.html");
        boolean bellOk = !bellF.isFile() || readText(bellF).trim().equals(BELL_EMPTY.trim());
        boolean headOk = true;
        for (String rel : new String[]{
                "widget/head_block_mobile_default.html",
                "widget/head_block_pc.html",
                "module/mac_catalog_filter_head.html"}) {
            File hf = new File(theme, "html/" + rel);
            if (!hf.isFile()) continue;
            String hs = readText(hf);
            if (hs.contains("class=\"mac_user top_link\"")
                    || hs.contains("{include file=\"module/notify_bell\"")
                    || hs.contains("mac-notify-bell")) {
                headOk = false;
            }
        }
        boolean memberEntriesOk = shareOk && rcOk && gateOk && bellOk && headOk;
        if (memberEntriesOk) {
            addCheck(st, true, false, "会员入口清理", "分享/VIP、充值弹窗、升级门、铃铛与头部会员入口已清理");
        } else {
            List<String> bad = new ArrayList<>();
            if (!shareOk) bad.add("分享/VIP 面板");
            if (!rcOk) bad.add("充值弹窗");
            if (!gateOk) bad.add("升级门");
            if (!bellOk) bad.add("消息铃铛");
            if (!headOk) bad.add("头部会员入口");
            addCheck(st, false, false, "会员入口清理", "仍残留：" + joinNames(bad));
        }

        /* 5.1) 3.5.132：前台模板残留 VIP 文案与分享/邀请推广锚点检查（user/* 已被 nginx 302 且不参与前台展示） */
        File htmlRoot = new File(theme, "html");
        List<String> vipHits = new ArrayList<>();
        collectResidual(htmlRoot, htmlRoot, VIP_RE, false, vipHits, 4);
        if (vipHits.isEmpty()) {
            addCheck(st, true, false, "VIP 文案清理", "前台模板未发现 VIP 文案/角标残留");
        } else {
            addCheck(st, false, false, "VIP 文案清理", "仍残留 " + joinNames(vipHits) + "（一键修复会清理）");
        }
        List<String> shareHits = new ArrayList<>();
        collectResidual(htmlRoot, htmlRoot, SHARE_RE, false, shareHits, 4);
        if (shareHits.isEmpty()) {
            addCheck(st, true, false, "分享锚点清理", "前台模板未发现分享锚点/复制弹窗残留");
        } else {
            addCheck(st, false, false, "分享锚点清理", "仍残留 " + joinNames(shareHits) + "（一键修复会清理）");
        }

        /* 6) 会员路由 302：nginx 配置规则 */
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
        boolean nginxReturn302 = nginxAll.indexOf("return 302") >= 0;

        /* 7) 模板缓存状态已并入「守卫脚本」体检项（3.5.146 保持 14 项体检含 PHP ajax 日期修复） */

        /* 8) 运行态探测：数据库用户组/分类授权 + 会员路由实测（仅后台线程体检调用） */
        String rt = "";
        if (deep && (dbUp || nginxUp)) {
            try {
                String checkAsset = readAsset(c, "tpl/maccms-site-guard-check.sh");
                if (!checkAsset.isEmpty()) {
                    File tmpScript = new File(c.getFilesDir(), "rootfs/tmp/agentos-site-guard-check.sh");
                    writeIfChanged(tmpScript, checkAsset, false);
                    rt = runGuest(c, "sh /tmp/agentos-site-guard-check.sh 2>&1");
                }
            } catch (Throwable e) {
                rt = "执行失败：" + e;
            }
        }
        boolean dbQuery = false;
        int dbG1 = -1, dbG = 0, dbT = 0, dbLenT = 0, dbLenP = 0;
        String routeCode = "";
        boolean tblParsed = false;
        int tblGood = 0, tblBad = 0, tblMissing = 0;
        String tblBadNames = "none", tblEngines = "unknown";
        if (rt != null && !rt.isEmpty()) {
            for (String raw : rt.replace("\r", "").split("\n")) {
                String line = raw.trim();
                if (line.startsWith("SITE-GUARD-CHECK-DB ")) {
                    String[] p = line.substring("SITE-GUARD-CHECK-DB ".length()).trim().split("\\s+");
                    if (p.length >= 5) {
                        try {
                            dbG1 = Integer.parseInt(p[0]);
                            dbG = Integer.parseInt(p[1]);
                            dbT = Integer.parseInt(p[2]);
                            dbLenT = Integer.parseInt(p[3]);
                            dbLenP = Integer.parseInt(p[4]);
                            dbQuery = true;
                        } catch (Throwable ignored) {
                        }
                    }
                } else if (line.startsWith("SITE-GUARD-CHECK-ROUTE ")) {
                    routeCode = line.substring("SITE-GUARD-CHECK-ROUTE ".length()).trim();
                } else if (line.startsWith("SITE-GUARD-CHECK-TABLES ")) {
                    try {
                        for (String kv : line.substring("SITE-GUARD-CHECK-TABLES ".length()).trim().split("\\s+")) {
                            int eq = kv.indexOf('=');
                            if (eq <= 0) continue;
                            String k = kv.substring(0, eq), v = kv.substring(eq + 1);
                            if ("good".equals(k)) tblGood = Integer.parseInt(v);
                            else if ("bad".equals(k)) tblBad = Integer.parseInt(v);
                            else if ("missing".equals(k)) tblMissing = Integer.parseInt(v);
                            else if ("badnames".equals(k)) tblBadNames = v;
                            else if ("engines".equals(k)) tblEngines = v;
                        }
                        tblParsed = true;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }

        /* 9) 会员路由 302 体检项（文件规则 + 可选实测响应码） */
        if (!st.nginxRule || !nginxReturn302) {
            addCheck(st, false, false, "会员路由 302",
                    st.nginxRule ? "存在 agentos-no-member 规则但缺少 return 302" : "缺少 /user/* 与 /index.php/user/* 的 302 路由规则");
        } else if (deep && !routeCode.isEmpty() && !"302".equals(routeCode) && !"000".equals(routeCode)) {
            addCheck(st, false, false, "会员路由 302", "nginx 规则已配置，但实测会员入口返回 HTTP " + routeCode);
        } else if (deep && "302".equals(routeCode)) {
            addCheck(st, true, false, "会员路由 302", "nginx 规则已配置 · 实测 HTTP 302 → 首页");
        } else {
            addCheck(st, true, false, "会员路由 302", deep
                    ? "nginx 规则已配置（302 → 首页；服务未运行或未取得实测响应）"
                    : "nginx 规则已配置（302 → 首页）");
        }

        /* 10) 运行态项：mac_group、分类授权、PHP-FPM、nginx */
        if (!deep) {
            addCheck(st, false, true, "mac_group 用户组", "运行态项目需在体检报告执行");
            addCheck(st, false, true, "分类授权", "运行态项目需在体检报告执行");
            addCheck(st, false, true, "PHP-FPM 状态", "运行态项目需在体检报告执行");
            addCheck(st, false, true, "nginx 状态", "运行态项目需在体检报告执行");
        } else {
            if (!dbUp) {
                addCheck(st, false, true, "mac_group 用户组", "数据库未运行（3306 未监听），启动影视站后重新体检");
                addCheck(st, false, true, "分类授权", "数据库未运行（3306 未监听），启动影视站后重新体检");
            } else if (!dbQuery) {
                String why = rt == null || rt.trim().isEmpty() ? "体检脚本无输出" : tail(rt, 1);
                addCheck(st, false, false, "mac_group 用户组", "数据库查询失败：" + why);
                addCheck(st, false, false, "分类授权", "数据库查询失败：" + why);
            } else {
                boolean groupOk = dbG1 >= 1 && dbG >= 1;
                addCheck(st, groupOk, false, "mac_group 用户组", groupOk
                        ? "游客 group_id=1 存在，共 " + dbG + " 个用户组"
                        : "缺少游客用户组 group_id=1（共 " + dbG + " 个用户组）");
                boolean authOk = dbT > 0 && dbLenT > 2 && dbLenP > 2;
                addCheck(st, authOk, false, "分类授权", dbT <= 0
                        ? "mac_type 分类表为空，需先导入片库/分类"
                        : ("mac_type " + dbT + " 个 · 授权长度 " + dbLenT + "/" + dbLenP + (authOk ? "（已授权全部类目）" : "（授权未同步到全部类目）")));
            }
            addCheck(st, phpUp, !phpUp, "PHP-FPM 状态", phpUp
                    ? "运行中（127.0.0.1:9000 可连接）"
                    : "未运行（9000 端口未监听，启动影视站后重新体检）");
            addCheck(st, nginxUp, !nginxUp, "nginx 状态", nginxUp
                    ? "运行中（8091 端口可连接）"
                    : "未运行（8091 端口未监听，启动影视站后重新体检）");
            /* 3.5.145：搜索索引表健康（CHECK TABLE） */
            if (!dbUp) {
                addCheck(st, false, true, "索引表健康", "数据库未运行（3306 未监听），启动影视站后重新体检");
            } else if (!tblParsed) {
                addCheck(st, false, false, "索引表健康", "未取得 CHECK TABLE 结果" + (rt == null || rt.trim().isEmpty() ? "（体检脚本无输出）" : "：" + tail(rt, 1)));
            } else if (tblBad > 0) {
                addCheck(st, false, false, "索引表健康", "检测到 " + tblBad + " 张搜索索引表异常：" + tblBadNames + "（引擎 " + tblEngines + "）；一键修复会先 REPAIR TABLE，仍失败则安全重建搜索索引并后台重新构建（保留片库/配置）");
            } else if (tblGood == 0 && tblMissing >= 3) {
                addCheck(st, true, false, "索引表健康", "搜索索引表尚未建立（首次打开站内搜索时自动创建，重建表引擎为 InnoDB）");
            } else if (tblMissing > 0) {
                addCheck(st, true, false, "索引表健康", "CHECK TABLE：" + tblGood + " 张正常，" + tblMissing + " 张尚未建立（首次构建自动创建）· 引擎 " + tblEngines);
            } else {
                addCheck(st, true, false, "索引表健康", "3 张搜索索引表 CHECK TABLE 均正常（引擎 " + tblEngines + "）");
            }
        }

        if (deep) {
            long now = System.currentTimeMillis();
            st.lastCheckTime = now;
            try {
                prefs(c).edit().putLong("last_check_time", now).apply();
            } catch (Throwable ignored) {
            }
            finishStatus(st);
            saveReportSnapshot(prefs(c), st);
            return st;
        }
        finishStatus(st);
        return st;
    }

    static Status inspect(Context c) {
        return inspectInternal(c, false, false, false, false);
    }

    /** 3.5.131：后台线程调用的完整体检报告（文件项 + 数据库/路由/进程端口运行态） */
    static Status inspectDeep(Context c, boolean nginxUp, boolean phpUp, boolean dbUp) {
        return inspectInternal(c, true, nginxUp, phpUp, dbUp);
    }

    /**
     * 幂等修复入口。可在后台线程反复调用；文件内容一致时不会重复写，也不会覆盖备份。
     *
     * @param trigger    startup / siteview-open / manual / install / vod-import
     * @param runShell   true 时同步执行 guest 脚本（恢复数据库用户组 + reload nginx + 清 PHP 缓存）
     */
    static Result heal(Context c, String trigger, boolean runShell) {
        long t0 = System.currentTimeMillis();
        Result r = new Result();
        r.status = inspect(c);
        File dir = root(c);
        if (!dir.isDirectory()) {
            r.ok = true;
            r.elapsedMs = System.currentTimeMillis() - t0;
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
            File ajaxFixF = new File(dir, "agentos-fix-ajax-date.php");
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.sql", sqlF, false)) changes++;
            if (writeAssetIfChanged(c, "tpl/maccms-site-guard.sh", shF, false)) changes++;
            if (writeAssetIfChanged(c, "tpl/maccms-fix-ajax-date.php", ajaxFixF, false)) changes++;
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
        boolean tblRepaired = shellOut.contains("SITE-GUARD-TABLE-REPAIR ");
        boolean tblRebuilt = shellOut.contains("SITE-GUARD-TABLE-REBUILD ");
        boolean ajaxDateFixed = shellOut.contains("SITE-GUARD-AJAX-DATE-FIXED");
        if (tblRebuilt) {
            /* 3.5.145：索引表被安全删除重建后，后台重新构建倒排索引（init + step，仅动搜索索引，不动片库/配置） */
            scheduleSearchReindex(c);
        }
        r.pendingDb = runShell && !dbFail
                && (shellOut.contains("SITE-GUARD-DB-SKIP-NOT-RUNNING") || shellOut.contains("SITE-GUARD-NGINX-SKIP-NOT-RUNNING"));
        if (runShell) r.ok = r.ok && !dbFail;
        r.changed = changes > 0 || tblRepaired || tblRebuilt || ajaxDateFixed;
        String tableNote = "";
        if (ajaxDateFixed) tableNote += "；已修复 ajax/data 时间格式化（PHP 8 兼容）";
        if (tblRebuilt) {
            tableNote = "；搜索索引表 CHECK 异常且 REPAIR 后仍失败，已安全删除并重建（原始片库/配置未动），搜索索引正在后台重新构建（新表 InnoDB）";
        } else if (tblRepaired) {
            tableNote = "；搜索索引表 CHECK 异常已 REPAIR 修复恢复正常";
        }
        if (r.message == null || r.message.isEmpty()) {
            if (!runShell) {
                r.message = changes > 0 ? "网站会员入口已修复（" + changes + " 项文件/缓存）" : "网站会员入口已是最新";
            } else if (r.ok && r.pendingDb) {
                r.message = (changes > 0 ? "网站会员入口文件已修复（" + changes + " 项）" : "网站会员入口文件已是最新")
                        + "；影视站服务尚未启动，数据库用户组/路由待服务就绪后自动补齐";
            } else if (r.ok) {
                r.message = (changes > 0 ? "网站会员入口已修复（" + changes + " 项文件/缓存）" : "网站会员入口已是最新")
                        + "；用户组/分类授权已恢复，路由已重载，缓存已清" + tableNote;
            } else {
                r.message = "网站会员入口文件已处理，但数据库/路由自愈未完成：" + tail(shellOut, 4);
            }
        }
        if (tblRepaired || tblRebuilt) {
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            appendLog(c, ts + " [table-health] " + (tblRebuilt ? "搜索索引表损坏：已安全 DROP 并重建（片库/配置保留），后台重新构建倒排索引" : "搜索索引表损坏：REPAIR TABLE 修复成功"));
            LogUtil.log("maccmsTableHealth " + (tblRebuilt ? "rebuild" : "repair"));
        }
        r.status = inspect(c);
        try {
            SharedPreferences.Editor ed = prefs(c).edit();
            long now = System.currentTimeMillis();
            ed.putString("last_result", r.message);
            ed.putLong("last_time", now);
            ed.putInt("last_changes", changes);
            if ("manual".equals(trigger)) {
                ed.putString("manual_result", r.message);
                ed.putLong("manual_time", now);
                ed.putInt("manual_changes", changes);
            }
            ed.apply();
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            appendLog(c, ts + " [" + trigger + "] changed=" + changes + " ok=" + r.ok
                    + " :: " + r.message + (shellOut.isEmpty() ? "" : " || " + tail(shellOut, 6)));
            if (changes > 0 || !r.ok || !"startup".equals(trigger)) {
                LogUtil.log("heal[" + trigger + "] " + r.message);
            }
        } catch (Throwable ignored) {
        }
        r.elapsedMs = System.currentTimeMillis() - t0;
        return r;
    }

    /* 3.5.145：搜索索引表损坏重建后，后台用站内搜索索引接口重新 init + step 构建倒排索引。 */
    private static final java.util.concurrent.atomic.AtomicBoolean SEARCH_REINDEX_RUNNING =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private static String doSearchReindex(Context c) {
        try {
            boolean inited = false;
            for (int attempt = 0; attempt < 25 && !inited; attempt++) {
                if (attempt > 0) Thread.sleep(3000);
                String r = httpGetLocal("http://127.0.0.1:8091/vod-search-index.php?action=init", 8000);
                if (r != null && r.contains("\"code\":1")) inited = true;
            }
            if (!inited) {
                String m = "搜索索引重建：初始化未完成（影视站服务未就绪），下次打开继续";
                appendLog(c, m);
                return m;
            }
            int steps = 0;
            boolean done = false;
            for (int i = 0; i < 900; i++) {
                String r = httpGetLocal("http://127.0.0.1:8091/vod-search-index.php?action=step&limit=800", 25000);
                if (r == null) { Thread.sleep(1200); continue; }
                if (r.contains("\"busy\":true")) { Thread.sleep(800); continue; }
                if (r.contains("\"done\":true")) { done = true; break; }
                steps++;
                Thread.sleep(60);
            }
            String m = done
                    ? "搜索索引重建完成（处理 " + steps + " 批，索引表 InnoDB，片库/配置保留）"
                    : "搜索索引重建仍在后台构建，下次打开继续";
            appendLog(c, m);
            return m;
        } catch (Throwable e) {
            String m = "搜索索引重建异常：" + e;
            appendLog(c, m);
            return m;
        }
    }

    private static void scheduleSearchReindex(final Context c) {
        if (!SEARCH_REINDEX_RUNNING.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                doSearchReindex(c);
            } finally {
                SEARCH_REINDEX_RUNNING.set(false);
            }
        }, "maccms-search-reindex").start();
    }

    /** 3.5.146：站点守卫面板/LanPortal 手动「重建搜索索引」，同步执行并返回中文结果与耗时。 */
    static Result rebuildSearchIndex(Context c, String trigger) {
        long t0 = System.currentTimeMillis();
        Result r = new Result();
        if (!SEARCH_REINDEX_RUNNING.compareAndSet(false, true)) {
            r.ok = false;
            r.message = "搜索索引正在后台重建，请稍候（不会重复启动）";
            r.status = inspect(c);
            r.elapsedMs = System.currentTimeMillis() - t0;
            return r;
        }
        try {
            String m = doSearchReindex(c);
            r.message = m;
            r.ok = m.startsWith("搜索索引重建完成");
            r.changed = r.ok;
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            appendLog(c, ts + " [" + (trigger == null ? "reindex" : trigger) + "] " + m);
            LogUtil.log("reindex[" + trigger + "] " + m);
        } finally {
            SEARCH_REINDEX_RUNNING.set(false);
        }
        r.elapsedMs = System.currentTimeMillis() - t0;
        r.status = inspect(c);
        return r;
    }

    private static String jesc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) b.append(String.format(Locale.US, "\\u%04x", (int) ch));
                    else b.append(ch);
            }
        }
        return b.toString();
    }

    /** 3.5.146：给 LanPortal / API 的体检状态 JSON。 */
    static String statusJson(Status st) {
        if (st == null) return "{\"ok\":false,\"error\":\"尚未体检\"}";
        StringBuilder b = new StringBuilder(1024);
        b.append("{\"ok\":true,\"state\":\"").append(jesc(st.state)).append("\",\"summary\":\"")
                .append(jesc(st.summary)).append("\",\"installed\":").append(st.installed)
                .append(",\"total\":").append(st.checks.size()).append(",\"okCount\":").append(st.okCount)
                .append(",\"failCount\":").append(st.failCount).append(",\"skipCount\":").append(st.skipCount)
                .append(",\"lastCheckTime\":").append(st.lastCheckTime).append(",\"lastTime\":").append(st.lastTime)
                .append(",\"lastChanges\":").append(st.lastChanges).append(",\"lastResult\":\"")
                .append(jesc(st.lastResult)).append("\",\"checks\":[");
        for (int i = 0; i < st.checks.size(); i++) {
            Check ck = st.checks.get(i);
            if (i > 0) b.append(',');
            b.append("{\"ok\":").append(ck.ok).append(",\"skip\":").append(ck.skip)
                    .append(",\"name\":\"").append(jesc(ck.name)).append("\",\"detail\":\"")
                    .append(jesc(ck.detail)).append("\"}");
        }
        b.append("]}");
        return b.toString();
    }

    static String resultJson(Result r) {
        if (r == null) return "{\"ok\":false,\"message\":\"无结果\"}";
        StringBuilder b = new StringBuilder(512);
        b.append("{\"ok\":").append(r.ok).append(",\"changed\":").append(r.changed)
                .append(",\"pendingDb\":").append(r.pendingDb).append(",\"elapsedMs\":").append(r.elapsedMs)
                .append(",\"message\":\"").append(jesc(r.message)).append("\"");
        if (r.status != null) b.append(",\"status\":").append(statusJson(r.status));
        b.append("}");
        return b.toString();
    }

    static boolean tcpOpen(int port) {
        try (java.net.Socket s = new java.net.Socket()) {
            s.connect(new java.net.InetSocketAddress("127.0.0.1", port), 500);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    static Status inspectAuto(Context c) {
        return inspectDeep(c, tcpOpen(8091), tcpOpen(9000), tcpOpen(3306));
    }

    /** 3.5.146：LanPortal 站点守卫 API 统一入口（heal / reindex / export / status）。 */
    static String actionJson(Context c, String action) {
        String a = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if ("export".equals(a)) {
            Status st = inspectAuto(c);
            return "{\"ok\":true,\"report\":\"" + jesc(exportReport(c, st)) + "\"}";
        }
        if ("status".equals(a)) {
            return statusJson(inspectAuto(c));
        }
        if ("reindex".equals(a) || "rebuild".equals(a)) {
            return resultJson(rebuildSearchIndex(c, "lanportal"));
        }
        Result r = heal(c, "manual", true);
        return resultJson(r);
    }

    private static String httpGetLocal(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(Math.min(timeoutMs, 6000));
            conn.setReadTimeout(timeoutMs);
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (in == null) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
                char[] buf = new char[2048];
                int n;
                while ((n = br.read(buf)) > 0) sb.append(buf, 0, n);
            }
            return sb.toString();
        } catch (Throwable e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}