package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.79.0：模板服务的「常用设置」——把配置文件里最常改的那几个值摊成表单。
 *
 * <p>为什么还要在「改配置」之外再来一层：整份配置文件对新手是劝退的。aria2 的启动脚本是
 * 一段 shell、frp 的是 TOML、Syncthing 的是 XML、OpenList 的是 JSON——四个格式四种语法，
 * 而人真正想改的往往只有「服务器地址填哪个」「密钥改成什么」这一两个值。让他在一百行里
 * 找那一行、还不能碰坏引号，这是一次很不划算的交易。
 *
 * <p>怎么做到不改坏：**不做格式解析、不重建文件**。每个字段就是一个正则，第 1 个分组
 * 圈住「值」本身，写入时只把那段字符换掉、其余一个字节不动。这样缩进、注释、字段顺序、
 * 引号风格、BOM 全都原样保留，也不会像「读成对象再写回」那样把注释吃掉。
 * 正则没命中（配置被人手改过、换成了别的写法）就不写，让用户回「改配置」里自己看。
 *
 * <p>为什么不给每个模板都上表单：FileBrowser 的配置是 Bolt 数据库（二进制），没有可编辑的
 * 文本；Gitea 的密码有自己的 CLI（0.78.0 那条路）。这几个模板这里返回空表，详情页就不出卡片。
 */
final class CfgForm {

    /** 一个可改的字段：一条正则 + 一句人话解释 + 一份校验 */
    static final class Field {
        /** 内部标识，日志和 prefs 用 */
        final String key;
        /** 界面上显示的名字，尽量用中文，别用配置里的英文键名 */
        final String label;
        /** port / num / text / path / bool / host / token，决定怎么校验 */
        final String kind;
        /** 一句话说清这个值影响什么 */
        final String hint;
        /** 第 1 个分组必须是值本身；其余部分保证「只改这个值」 */
        final String regex;
        /** 读不到时拿来垫着的默认值（只用于显示，不回写） */
        final String def;
        /** 正则里哪一组是「值」：多数是第 1 组，带前缀属性的（XML 属性）要另指 */
        final int grp;
        /** 3.4.91：同一项在文件里出现多次时（如 qBittorrent 的 DefaultSavePath），是否所有命中都替换 */
        final boolean all;

        Field(String key, String label, String kind, String hint, String regex, String def) {
            this(key, label, kind, hint, regex, def, 1, false);
        }

        Field(String key, String label, String kind, String hint, String regex, String def, int grp) {
            this(key, label, kind, hint, regex, def, grp, false);
        }

        Field(String key, String label, String kind, String hint, String regex, String def, int grp, boolean all) {
            this.key = key;
            this.label = label;
            this.kind = kind;
            this.hint = hint;
            this.regex = regex;
            this.def = def == null ? "" : def;
            this.grp = grp;
            this.all = all;
        }

        /** 从整份配置里取出当前值；读不到返回 null（说明这份配置里没这一行） */
        String read(String text) {
            if (text == null || text.isEmpty()) return null;
            Matcher m = Pattern.compile(regex).matcher(text);
            return m.find() ? m.group(grp) : null;
        }

        /** 把这一项换成 v，返回改好的整份文本；没找到这一行返回 null（调用方据此不写盘） */
        String write(String text, String v) {
            if (text == null) return null;
            Matcher m = Pattern.compile(regex).matcher(text);
            if (!m.find()) return null;
            if (!all) return text.substring(0, m.start(grp)) + v + text.substring(m.end(grp));
            List<int[]> spans = new ArrayList<>();
            do {
                spans.add(new int[]{m.start(grp), m.end(grp)});
            } while (m.find());
            String out = text;
            for (int i = spans.size() - 1; i >= 0; i--) {
                out = out.substring(0, spans.get(i)[0]) + v + out.substring(spans.get(i)[1]);
            }
            return out;
        }

        /** 值合不合法：返回 null 表示没问题，否则返回一句能直接给用户看的原因 */
        String check(String v) {
            String t = v == null ? "" : v.trim();
            if (t.length() > 200) return "太长了（超过 200 字）";
            if (t.isEmpty()) {
                /* 只有「对外访问地址」允许留空：留空就是「跟着当前访问地址走」 */
                if ("url".equals(kind)) return null;
                return "不能留空";
            }
            switch (kind) {
                case "port": {
                    int p;
                    try {
                        p = Integer.parseInt(t);
                    } catch (Exception e) {
                        return "端口得是数字";
                    }
                    if (p < 1 || p > 65535) return "端口得在 1–65535 之间";
                    return null;
                }
                case "num": {
                    try {
                        int n = Integer.parseInt(t);
                        if (n < 1 || n > 64) return "这个数得在 1–64 之间";
                    } catch (Exception e) {
                        return "得填数字";
                    }
                    return null;
                }
                case "bool":
                    if (!"true".equals(t) && !"false".equals(t)) return "只能填 true 或 false";
                    return null;
                case "path":
                    if (!t.startsWith("/")) return "得是 / 开头的绝对路径";
                    if (t.contains(" ")) return "路径里别带空格";
                    return null;
                case "host":
                    if (!t.matches("[A-Za-z0-9._:\\-\\[\\]]+")) return "只填域名或 IP，别带空格和路径";
                    return null;
                case "url":
                    if (!t.matches("https?://\\S+")) return "要填 http:// 或 https:// 开头（留空表示跟着当前访问地址走）";
                    return null;
                case "token":
                    if (!t.matches("[A-Za-z0-9_.\\-]{1,64}"))
                        return "只能用字母、数字和 _ . -（这些值会被塞进脚本或引号里，别的字符会把它弄坏）";
                    return null;
                default:
                    if (t.contains("\n") || t.contains("\"")) return "别带换行和引号";
                    return null;
            }
        }
    }

    /** 某个模板有哪些可改字段；没有就返回空表 */
    static List<Field> of(String tplKey) {
        List<Field> out = new ArrayList<>();
        if (tplKey == null) return out;
        switch (tplKey) {
            case "aria2":
                /* serve.sh 里的 aria2c 参数：一行一个 --flag=值，改值不动别的参数 */
                out.add(new Field("rpcSecret", "RPC 密钥", "token",
                        "AriaNg 网页连下载器要用的密钥；改完网页里也要跟着改，否则连不上",
                        "--rpc-secret=([^\\s']+)", "agentos"));
                out.add(new Field("maxConn", "每台服务器最多连几个", "num",
                        "同一个地址并发下几个连接，墙内网盘一般 4–8 就够了",
                        "--max-connection-per-server=(\\d+)", "8"));
                out.add(new Field("dlDir", "下载存到哪个目录", "path",
                        "BT / HTTP 下完的文件落在这里，在「文件」页能翻到",
                        "--dir=([^\\s']+)", "/root/Downloads"));
                break;
            case "frp":
                /* frpc.toml：简单 key = value，另外 [[proxies]] 段里也有 localPort / remotePort */
                out.add(new Field("serverAddr", "服务器地址", "host",
                        "有公网 IP 的那台机器的域名或 IP；还是 127.0.0.1 就说明没配过，连不上",
                        "(?m)^serverAddr = \"([^\"]*)\"", "127.0.0.1"));
                out.add(new Field("serverPort", "服务器端口", "port",
                        "frps 监听的那个端口，默认 7000",
                        "(?m)^serverPort = (\\d+)", "7000"));
                out.add(new Field("token", "鉴权 token", "token",
                        "要跟服务器上 frps.toml 里写的 token 一模一样，否则握手会被拒",
                        "(?m)^auth\\.token = \"([^\"]*)\"", "CHANGE_ME"));
                out.add(new Field("localPort", "映射本机哪个端口", "port",
                        "这条映射指向手机上的哪个服务，比如 8080 的 FileBrowser",
                        "(?m)^localPort = (\\d+)", "8080"));
                out.add(new Field("remotePort", "服务器上开哪个端口", "port",
                        "外网访问时用的端口，在服务器的防火墙/安全组里要放开",
                        "(?m)^remotePort = (\\d+)", "16080"));
                break;
            case "syncthing":
                /* config.xml 里的值都是同名标签，这里只挑「改了不会把同步弄坏」的那一个：
                   默认文件夹落在手机上哪个目录。真机上看过一份配置，没有 deviceName 这一项。 */
                out.add(new Field("syncDir", "同步目录", "path",
                        "手机上跟电脑互传的那个文件夹，默认 /root/Sync；在「文件」页能翻到",
                        "(?m)^(\\s*<folder id=\"default\"[^>]*?path=\")([^\"]*)(\")", "/root/Sync", 2));
                break;
            case "openlist":
                /* data/config.json 是它自己写的 JSON，只动字符串值，不重排格式 */
                out.add(new Field("siteUrl", "对外访问地址", "url",
                        "分享链接、直链会用它拼出来；留空就跟着你当前访问的地址走",
                        "\"site_url\"\\s*:\\s*\"([^\"]*)\"", ""));
                out.add(new Field("tempDir", "临时目录", "path",
                        "上传中转、压缩包解压都落在这里，空间不够可以挪到大一点的盘",
                        "\"temp_dir\"\\s*:\\s*\"([^\"]*)\"", "/opt/openlist/data/temp"));
                break;
            case "gitea":
                /* app.ini 是 INI：这里只放「改了不会把服务改坏」的项——站点名字。
                   ROOT_URL 由 0.78.0 自己跟着网络改，密码有自己的 CLI，都不在这张表里。 */
                out.add(new Field("appName", "站点名称", "text",
                        "网页左上角、浏览器标题里显示的名字；给朋友看的就写清楚点",
                        "(?m)^APP_NAME = (.+)$", "Gitea 私有 Git"));
                break;
            case "navidrome":
                /* 3.4.91：serve.sh 里的环境变量；改完把歌挪到新目录再重启 */
                out.add(new Field("musicDir", "音乐目录", "path",
                        "放歌的目录，默认 /opt/navidrome/music；改完把歌挪过去再重启服务",
                        "ND_MUSICFOLDER=([^\\s']+)", "/opt/navidrome/music"));
                break;
            case "qbittorrent":
                /* 3.4.91：qBittorrent.conf 里 DefaultSavePath 在 [BitTorrent] 和 [Preferences] 各有一行，
                   两行都要改，否则重启后它自己又把旧值写回来 */
                out.add(new Field("savePath", "下载存到哪个目录", "path",
                        "BT / 磁力下完的文件落在这里，默认 /opt/qbittorrent/downloads；改完重启生效",
                        "(?m)^Session\\\\DefaultSavePath=([^\\r\\n]+)",
                        "/opt/qbittorrent/downloads", 1, true));
                break;
            case "memos":
                /* 3.4.91：serve.sh 里的 --data 参数；换位置前先把原目录内容拷过去，否则打开像丢了笔记 */
                out.add(new Field("dataDir", "笔记数据目录", "path",
                        "笔记和贴图都存在这里，默认 /opt/memos/data；换位置前先把原目录内容拷过去再重启",
                        "(--data\\s+)([^\\s']+)", "/opt/memos/data", 2));
                break;
            default:
                break;
        }
        return out;
    }

    /** 这个模板有没有表单可出（没配置文的、配置是二进制的都返回 false） */
    static boolean hasForm(String tplKey) {
        return !of(tplKey).isEmpty();
    }
}