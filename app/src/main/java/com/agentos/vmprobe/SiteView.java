package com.agentos.vmprobe;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 3.4.29：App 内置的站点浏览器（含播放）。
 *
 * <p>为什么要有它：真机上用系统浏览器打开播放页，vivo 浏览器会把 m3u8 嗅探走，
 * 弹自己的「流畅播」浮层，甚至直接跳到色情广告站。站点侧已经查干净了（播放页、
 * dplayer.html、playerconfig.js 都没有外链广告，prestrain 也是空的），问题在浏览器，
 * 站点改不动。所以在 App 里自己做一层 WebView：页面里的 DPlayer + hls.js 直接播 m3u8，
 * 谁也嗅不走。
 *
 * <p>顺带把「广告外链」一起治了：所有主框架跳转都过白名单，站内（内网 IP / localhost）
 * 和播放必需的 CDN 放行，其余一律拦下并提示。广告站基本都靠 location.href / window.open
 * 跳主框架，这一刀正好砍在它们身上；页面里的子资源（海报、分片）不受影响。
 */
public class SiteView extends Activity {

    /** 站内 + 播放必需的站外域名。子资源本来不受限，这里只挡「整页跳转」。 */
    private static final String[] ALLOW_HOSTS = {
            "bfvvs.com",          // 红牛 m3u8
            "gsuus.com",          // 光速云
            "guangsuimage.com",   // 光速海报
            "hongniuzyimage.com", // 红牛海报
            "bfzycdn.com",
            "qq.com",             // 部分源站用腾讯云播放器
    };

    /** 3.4.46：盯 body 上的 mac-play-web-fullscreen（站点侧网页全屏时加的），
     一变就通知原生收/放工具栏。__agentosExitFull 供返回键用。 */
    private static final String FS_HOOK_JS =
            "(function(){"
            + "if(window.__agentosFsHook)return;window.__agentosFsHook=1;var last=null;"
            + "function cur(){var b=document.body;if(!b)return false;"
            + "var s=' '+((b.className||'')+' ');return s.indexOf(' mac-play-web-fullscreen ')>=0;}"
            + "function sync(){var on=cur();if(on===last)return;last=on;"
            + "try{window.agentosUi.setImmersive(on);}catch(e){}}"
            + "try{new MutationObserver(sync).observe(document.body,"
            + "{attributes:true,attributeFilter:['class']});}catch(e){}"
            + "window.__agentosExitFull=function(){"
            /* 站点自己的全屏对象：apply(false) 会摘掉 is-mac-web-fullscreen / mac-play-web-fullscreen
               并还原内联高度；_userExited 必须置 true，否则它每 2 秒的 tryAutofull 又会拉回全屏。 */
            + "try{var mf=window.MacPlayWebFullscreen;"
            + "if(mf){mf._userExited=true;if(typeof mf.apply==='function')mf.apply(false);}}catch(e){}"
            + "try{"
            + "var fr=document.querySelector('.MacPlayer iframe');"
            + "if(fr&&fr.contentWindow&&fr.contentWindow.document){"
            + "var d=fr.contentWindow.document;"
            + "var pc=d.getElementById('playerCnt');"
            + "if(pc&&pc.classList.contains('dplayer-fulled')){pc.classList.remove('dplayer-fulled');"
            + "if(d.body)d.body.classList.remove('dplayer-web-fullscreen-fix');}}}catch(e){}"
            + "try{if(document.body)document.body.classList.remove('mac-play-web-fullscreen');}catch(e){}"
            + "sync();};"
            + "setTimeout(sync,300);sync();})();";

    private WebView web;
    private FrameLayout root;
    private LinearLayout barWrap;
    private FrameLayout.LayoutParams webLp;
    /** 3.4.46：网页全屏进行中 —— 顶部工具栏收起、系统栏隐藏 */
    private boolean immersive;
    private TextView title;
    private ProgressBar pb;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private String home;
    private long lastBlockToast;
    private boolean errShown;
    private final List<String> blockedHosts = new ArrayList<>();
    /** 3.4.72：本机自签证书的 DER-SHA256（site.crt / ca.crt 都收），用来放行 https 门户 */
    private java.util.Set<String> trustFp;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        String url = null;
        if (getIntent() != null && getIntent().getData() != null) {
            url = getIntent().getData().toString();
        }
        if (url == null || url.isEmpty()) url = "http://127.0.0.1:8091/";
        home = url;

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        barWrap = new LinearLayout(this);
        barWrap.setOrientation(LinearLayout.VERTICAL);
        barWrap.setBackgroundColor(Color.parseColor("#111418"));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(6);
        bar.setPadding(pad, dp(4), pad, dp(4));

        TextView back = tool("‹", 26);
        back.setOnClickListener(v -> goBackOrFinish());
        bar.addView(back);

        title = new TextView(this);
        title.setTextColor(Color.parseColor("#E6EAF0"));
        title.setTextSize(13);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        title.setPadding(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bar.addView(title, tlp);
        // 长按标题栏：手动输地址（内置浏览器没有地址栏，个别页面点不动时用这个兜底）
        title.setOnLongClickListener(v -> {
            showGotoDialog();
            return true;
        });

        TextView reload = tool("⟳", 20);
        reload.setOnClickListener(v -> web.reload());
        bar.addView(reload);

        TextView homeBtn = tool("⌂", 20);
        homeBtn.setOnClickListener(v -> web.loadUrl(home));
        bar.addView(homeBtn);

        TextView ext = tool("↗", 18);
        ext.setOnClickListener(v -> openOutside());
        bar.addView(ext);

        TextView close = tool("✕", 18);
        close.setOnClickListener(v -> finish());
        bar.addView(close);

        barWrap.addView(bar);

        pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        barWrap.addView(pb, plp);

        root.addView(barWrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        webLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        webLp.topMargin = dp(56);
        root.addView(web, webLp);

        setupWeb();
        setContentView(root);
        /* 3.5.104：go2rtc 走 HTTP Basic（realm=go2rtc）；加载前先把随机密码注册给 WebView，
           避免 Android 10 上首次挑战时回调时机不稳而弹系统登录框 */
        try {
            if (url.contains(":8142")) {
                String gp = readSvcPwd("rootfs/opt/go2rtc/.admin-pwd");
                if (!gp.isEmpty()) {
                    web.setHttpAuthUsernamePassword("127.0.0.1", "go2rtc", "admin", gp);
                    web.setHttpAuthUsernamePassword("localhost", "go2rtc", "admin", gp);
                }
            }
            /* 3.5.105：SearXNG(8145) 的 HTTP Basic（realm=SearXNG）同样在加载前预注册随机密码 */
            if (url.contains(":8145")) {
                String sp = readSvcPwd("rootfs/opt/searxng/.admin-pwd");
                if (!sp.isEmpty()) {
                    web.setHttpAuthUsernamePassword("127.0.0.1", "SearXNG", "admin", sp);
                    web.setHttpAuthUsernamePassword("localhost", "SearXNG", "admin", sp);
                }
            }
            /* 3.5.106：dufs(5050) 也是 HTTP Basic（账号 admin，密码在 .dufs-pwd） */
            if (url.contains(":5050")) {
                String dp = readSvcPwd("rootfs/opt/dufs/.dufs-pwd");
                if (!dp.isEmpty()) {
                    web.setHttpAuthUsernamePassword("127.0.0.1", "dufs", "admin", dp);
                    web.setHttpAuthUsernamePassword("127.0.0.1", "DUFS", "admin", dp);
                    web.setHttpAuthUsernamePassword("localhost", "dufs", "admin", dp);
                }
            }
            /* 3.5.109：Owncast(8150) 后台与 MediaMTX(8159) 网页管理同为 HTTP Basic，预注册随机密码 */
            if (url.contains(":8150")) {
                String op = readSvcPwd("rootfs/opt/owncast/.admin-pwd");
                if (!op.isEmpty()) {
                    web.setHttpAuthUsernamePassword("127.0.0.1", "Owncast Authenticated Request", "admin", op);
                    web.setHttpAuthUsernamePassword("localhost", "Owncast Authenticated Request", "admin", op);
                }
            }
            if (url.contains(":8159")) {
                String mp = readSvcPwd("rootfs/opt/mediamtx/.admin-pwd");
                if (!mp.isEmpty()) {
                    web.setHttpAuthUsernamePassword("127.0.0.1", "mediamtx", "admin", mp);
                    web.setHttpAuthUsernamePassword("localhost", "mediamtx", "admin", mp);
                }
            }
        } catch (Throwable ignored) {
        }
        web.loadUrl(url);
    }

    private String readSvcPwd(String rel) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), rel);
            if (!f.isFile()) return "";
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                byte[] b = new byte[128];
                int n = in.read(b);
                return n > 0 ? new String(b, 0, n, "UTF-8").trim() : "";
            }
        } catch (Throwable ignored) {
            return "";
        }
    }

    private void setupWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        try {
            web.addJavascriptInterface(new Object() {
                @android.webkit.JavascriptInterface
                public void setImmersive(final boolean on) {
                    runOnUiThread(() -> applyImmersive(on));
                }
            }, "agentosUi");
        } catch (Throwable ignored) {
        }
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        // 页面里的播放器要能自己起播，不靠点击手势
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        // 站点是 http，视频分片常是 https，不放开就会被拦
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        // 伪装成普通 Chrome：WebView 的 UA 带 "; wv" 和 "Version/4.0"，
        // 有些页面会因此走精简分支或把播放器降级
        try {
            String ua = s.getUserAgentString();
            ua = ua.replace("; wv", "").replace("Version/4.0 ", "");
            s.setUserAgentString(ua);
        } catch (Throwable ignored) {
        }

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            /* 3.4.91：Caddy 8088/8448 加了 Basic Auth，App 内门户用保存的随机账号密码自动回填 */
            @Override
            public void onReceivedHttpAuthRequest(WebView v, android.webkit.HttpAuthHandler handler,
                                                  String host, String realm) {
                try {
                    boolean local = host != null && (host.equals("localhost") || host.startsWith("127.")
                            || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("172."));
                    if (local) {
                        /* 3.5.103：Kopia 网页走 HTTP Basic（端口 8139），用 Kopia 自己的随机密码；
                           3.5.104：go2rtc 网页同理走 Basic（端口 8142），用 go2rtc 自己的随机密码；
                           其余本机 Basic 入口仍按 Caddy 门户密码回填 */
                        String cur = v == null ? null : v.getUrl();
                        /* 3.5.104：首次 Basic 挑战时 WebView 的 getUrl() 可能还没填上，退回打开时的入口地址 */
                        if (cur == null || cur.isEmpty() || cur.equals("about:blank")) cur = home;
                        boolean kop = cur != null && cur.contains(":8139");
                        boolean g2 = (cur != null && cur.contains(":8142"))
                                || (realm != null && realm.toLowerCase().contains("go2rtc"));
                        boolean sx = (cur != null && cur.contains(":8145"))
                                || (realm != null && realm.toLowerCase().contains("searxng"));
                        boolean df = (cur != null && cur.contains(":5050"))
                                || (realm != null && realm.toLowerCase().contains("dufs"));
                        boolean oc = (cur != null && cur.contains(":8150"))
                                || (realm != null && realm.toLowerCase().contains("owncast"));
                        boolean mt = (cur != null && cur.contains(":8159"))
                                || (realm != null && realm.toLowerCase().contains("mediamtx"));
                        String key = kop ? "kopia" : (g2 ? "go2rtc" : (sx ? "searxng" : (df ? "dufs"
                                : (oc ? "owncast" : (mt ? "mediamtx" : "caddy")))));
                        String rel = kop ? "rootfs/opt/kopia/.admin-pwd"
                                : (g2 ? "rootfs/opt/go2rtc/.admin-pwd"
                                : (sx ? "rootfs/opt/searxng/.admin-pwd"
                                : (df ? "rootfs/opt/dufs/.dufs-pwd"
                                : (oc ? "rootfs/opt/owncast/.admin-pwd"
                                : (mt ? "rootfs/opt/mediamtx/.admin-pwd"
                                : "rootfs/opt/caddy/.admin-pwd")))));
                        android.content.SharedPreferences sp = getSharedPreferences("svcauth", MODE_PRIVATE);
                        String pwd = sp.getString(key, "");
                        if (pwd.isEmpty()) {
                            pwd = readSvcPwd(rel);
                            if (!pwd.isEmpty()) sp.edit().putString(key, pwd).apply();
                        }
                        if (!pwd.isEmpty()) {
                            handler.proceed("admin", pwd);
                            return;
                        }
                    }
                } catch (Throwable ignored) {
                }
                super.onReceivedHttpAuthRequest(v, handler, host, realm);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (isInternal(u)) return false;
                onBlocked(u);
                return true;
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                errShown = false;
                pb.setVisibility(View.VISIBLE);
                // 换页了就把全屏态收回来，免得工具栏一直藏着
                applyImmersive(false);
            }

            /* 打不开时把真实原因写在标题栏上，别再只显示网页错误页 */
            @Override
            public void onReceivedError(WebView v, WebResourceRequest req,
                                        WebResourceError err) {
                if (req != null && !req.isForMainFrame()) return;
                int code = err == null ? 0 : err.getErrorCode();
                String desc = err == null ? "" : String.valueOf(err.getDescription());
                errShown = true;
                android.util.Log.e("SiteView", "load error " + code + " " + desc);
                title.setText("打不开(" + code + ") " + desc);
            }

            /* 3.4.72：站点自己开的 https（8443 门户 / 8444 影视站）用的是本机自签证书，
               WebView 默认一律拦。这里按「证书 DER 指纹 == 本机生成的那张」放行，
               别的一律拦下——不因为图省事把 SSL 错误全点掉。 */
            @Override
            public void onReceivedSslError(WebView v, android.webkit.SslErrorHandler handler,
                                           android.net.http.SslError err) {
                if (isOwnCert(err)) {
                    handler.proceed();
                    return;
                }
                handler.cancel();
                title.setText("证书不受信任，已拦下");
                toast("这个 https 证书不是本机签的，已拦下");
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                pb.setVisibility(View.GONE);
                if (!errShown && v.getTitle() != null && !v.getTitle().isEmpty()) {
                    title.setText(v.getTitle());
                }
                /* 3.4.46：页面进入「网页全屏」时把 App 自己的工具栏和系统栏一起收起来，
                   退出时恢复。状态由页面 body 上的 class 驱动，这里只做观察。 */
                try {
                    v.evaluateJavascript(FS_HOOK_JS, null);
                } catch (Throwable ignored) {
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                pb.setProgress(p);
                pb.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onReceivedTitle(WebView v, String t) {
                if (!errShown && t != null && !t.isEmpty()) title.setText(t);
            }

            /* window.open / target=_blank：直接丢掉。广告最常见的两种打开方式之一，
               另一种是 location.href，那个走 shouldOverrideUrlLoading。 */
            @Override
            public boolean onCreateWindow(WebView v, boolean isDialog,
                                          boolean isUserGesture, android.os.Message resultMsg) {
                runOnUiThread(() -> toast("已拦截弹窗"));
                return false;
            }

            /* 视频全屏：页面里点全屏按钮时把画面接到 Activity 上，横屏铺满 */
            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customView != null) {
                    cb.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCb = cb;
                setRequestedOrientation(android.content.pm.ActivityInfo
                        .SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                barWrap.setVisibility(View.GONE);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
                root.addView(view, lp);
                hideSystemBars();
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView);
                customView = null;
                setRequestedOrientation(android.content.pm.ActivityInfo
                        .SCREEN_ORIENTATION_UNSPECIFIED);
                barWrap.setVisibility(View.VISIBLE);
                showSystemBars();
                if (customCb != null) {
                    customCb.onCustomViewHidden();
                    customCb = null;
                }
            }

            @Override
            public void onPermissionRequest(
                    android.webkit.PermissionRequest request) {
                // 只要播放，不要摄像头/麦克风
                request.deny();
            }
        });
    }

    /** 站内（内网 IP、localhost、file）与白名单 CDN 放行，其余拦 */
    private boolean isInternal(Uri u) {
        if (u == null) return true;
        String scheme = u.getScheme();
        if (scheme == null) return true;
        if (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https")
                && !scheme.equalsIgnoreCase("about") && !scheme.equalsIgnoreCase("data")
                && !scheme.equalsIgnoreCase("blob")) {
            return false; // intent:// market:// tel:// 之类一律不放
        }
        String h = u.getHost();
        if (h == null) return true;
        h = h.toLowerCase();
        if (h.equals("localhost") || h.equals("127.0.0.1") || h.equals("0.0.0.0")) return true;
        if (h.startsWith("192.168.") || h.startsWith("10.") || h.startsWith("172.")) return true;
        for (String d : ALLOW_HOSTS) {
            if (h.equals(d) || h.endsWith("." + d)) return true;
        }
        return false;
    }

    /** 本机自签证书的指纹集合（rootfs 里 tls-gen.sh 生成的那两份 PEM） */
    private java.util.Set<String> trustFingerprints() {
        if (trustFp != null) return trustFp;
        java.util.Set<String> s = new java.util.HashSet<>();
        String[] rels = {
                "rootfs/etc/nginx/agentos-tls/site.crt",
                "rootfs/etc/nginx/agentos-tls/ca.crt"
        };
        for (String rel : rels) {
            File f = new File(getFilesDir(), rel);
            if (!f.isFile()) continue;
            try (java.io.InputStream in = new java.io.FileInputStream(f)) {
                java.security.cert.Certificate c = java.security.cert.CertificateFactory
                        .getInstance("X.509").generateCertificate(in);
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] d = md.digest(c.getEncoded());
                StringBuilder sb = new StringBuilder();
                for (byte b : d) sb.append(String.format("%02x", b));
                s.add(sb.toString());
            } catch (Throwable ignored) {
            }
        }
        trustFp = s;
        return s;
    }

    private boolean isOwnCert(android.net.http.SslError err) {
        try {
            if (err == null) return false;
            android.net.http.SslCertificate sc = err.getCertificate();
            if (sc == null) return false;
            java.security.cert.X509Certificate x = sc.getX509Certificate();
            if (x == null) return false;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(x.getEncoded());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return trustFingerprints().contains(sb.toString());
        } catch (Throwable t) {
            return false;
        }
    }

    private void onBlocked(Uri u) {
        String h = u.getHost() == null ? u.toString() : u.getHost();
        if (!blockedHosts.contains(h)) blockedHosts.add(h);
        long now = System.currentTimeMillis();
        if (now - lastBlockToast > 1500) {
            lastBlockToast = now;
            toast("已拦截站外跳转：" + h);
        }
    }

    /** 长按标题栏弹地址输入框 */
    private void showGotoDialog() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setSingleLine(true);
        et.setText(web.getUrl() == null ? home : web.getUrl());
        et.setSelection(et.getText().length());
        et.setHint("http://127.0.0.1:8091/");
        new android.app.AlertDialog.Builder(this)
                .setTitle("打开地址")
                .setView(et)
                .setPositiveButton("打开", (d, w) -> {
                    String u = et.getText().toString().trim();
                    if (u.isEmpty()) return;
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://" + u;
                    web.loadUrl(u);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openOutside() {
        String url = web.getUrl();
        if (url == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("没有能打开网页的应用");
        }
    }

    private void goBackOrFinish() {
        if (web.canGoBack()) {
            web.goBack();
            /* 3.4.33：从播放页后退回详情页时，WebView 常把上一页直接交给 bfcache，
               真机上表现为整页白屏（只剩标题栏），必须点一下刷新才恢复。
               后退后做一次「白屏体检」：文档高度为 0 或拿不到 URL 就补一次 reload。 */
            web.postDelayed(this::recoverIfBlank, 700);
        } else {
            finish();
        }
    }

    /** 后退后若页面空白就补一次刷新，避免用户盯着白屏 */
    private void recoverIfBlank() {
        try {
            if (web == null) return;
            String u = web.getUrl();
            if (u == null || u.isEmpty()) {
                web.reload();
                return;
            }
            web.evaluateJavascript(
                    "(function(){var b=document.body;return b?((b.scrollHeight||0)+(b.offsetHeight||0)):0})()",
                    val -> {
                        try {
                            if (web == null) return;
                            int h = 0;
                            if (val != null) {
                                String t = val.replace("\"", "").trim();
                                if (!t.isEmpty() && !"null".equals(t)) {
                                    h = (int) Double.parseDouble(t);
                                }
                            }
                            if (h < 50) {
                                android.util.Log.w("SiteView", "back blank, reload " + web.getUrl());
                                web.reload();
                            }
                        } catch (Throwable ignored) {
                        }
                    });
        } catch (Throwable ignored) {
        }
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK) {
            // 全屏视频先退全屏
            if (customView != null) {
                // 交给 WebChromeClient 的 hidden 流程
                customCb.onCustomViewHidden();
                return true;
            }
            // 网页全屏：先把工具栏和系统栏放回来，再让页面退出全屏
            if (immersive) {
                try {
                    web.evaluateJavascript(
                            "(function(){try{window.__agentosExitFull&&window.__agentosExitFull();}catch(e){}})();",
                            null);
                } catch (Throwable ignored) {
                }
                applyImmersive(false);
                return true;
            }
            goBackOrFinish();
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override
    protected void onDestroy() {
        try {
            if (web != null) {
                root.removeView(web);
                web.destroy();
                web = null;
            }
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    /** 3.4.46：网页全屏时把 App 工具栏收起、WebView 顶到状态栏下沿之外，系统栏也藏掉；
        退出时原样恢复。原生 video 全屏（customView）走的是另一套，别互相打架。 */
    private void applyImmersive(boolean on) {
        if (immersive == on) return;
        if (customView != null && !on) return;
        immersive = on;
        if (barWrap != null) barWrap.setVisibility(on ? View.GONE : View.VISIBLE);
        if (webLp != null && web != null) {
            webLp.topMargin = on ? 0 : dp(56);
            web.setLayoutParams(webLp);
        }
        if (on) hideSystemBars();
        else showSystemBars();
    }

    private void hideSystemBars() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void showSystemBars() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private TextView tool(String text, int sp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor("#E6EAF0"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(9), dp(3), dp(9), dp(3));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#1B2026"));
        g.setCornerRadius(dp(9));
        t.setBackground(g);
        return t;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
