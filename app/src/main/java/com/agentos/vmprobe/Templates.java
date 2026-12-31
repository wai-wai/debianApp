package com.agentos.vmprobe;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务模板：把「新手想装一个能用的服务」这件事从「查文档 + 敲一堆命令」变成点两下。
 *
 * <p>为什么要有模板：手动登记一个服务只填了端口和名字，用户还得自己先把程序装上、写对启动参数、
 * 记得开自启——三件事缺一件就是「装了个 App 但什么都没跑起来」。模板把这四件事一起给出来：
 * 装什么（下载地址或 apt 包）、装到哪（目录）、怎么起（启动命令）、起完从哪个端口进。
 *
 * <p>字段为什么这么设计：rootfs 是裸 Debian，**没有 curl/wget**（连 python3 都可能没有），
 * 所以下载统一由 App 侧的 Java 做（能跟着系统代理、能显示进度、能按顺序换镜像），
 * 装完的解包/赋权才交给 guest 里的 shell。apt 类模板则直接走已有的 apt 通道。
 */
final class Templates {

    static final class Tpl {
        /** 内部标识，也用作下载临时文件名 */
        final String key;
        final String name;
        final String port;
        final String dir;
        /** 一句话说清「它是干什么的」，别用官网的营销话术 */
        final String note;
        /** 下载地址，按顺序试：国内镜像在前，官方在最后兜底 */
        final String[] urls;
        /** 下载落到 rootfs 里的路径（guest 视角的绝对路径；为空表示这个模板不用下载） */
        final String saveAs;
        /** 下载完成后在 guest 里执行的解包/赋权命令 */
        final String after;
        /** apt 包名，多个用空格分开；为空表示不用 apt */
        final String apt;
        /** 登记到「我的服务」的启动命令（自带 setsid、日志、pid 文件，跟一键起网站同一套） */
        final String start;
        /** 0.68 的「编辑配置」用：核心配置文件的 guest 路径 */
        final String config;
        /** 本版还装不了时写清原因，UI 上直接显示，不做静默失败 */
        final String todo;
        /**
         * 主端口之外还要一起占的端口（空格分开）。现在只有 aria2：6800 是 AriaNg 网页，6801 是 RPC。
         *
         * <p>为什么要单独列出来：真机踩过——6800 查着空着就把 aria2 装上去了，可 6801 还被上一轮
         * 留下的 aria2c 占着，结果 aria2c 起来就报 `failed to bind TCP port 6801`，网页能开、RPC 全废，
         * 用户只会看到「AriaNg 连不上下载器」。装之前就该把这条模板要的每个端口都看一遍。
         */
        final String extra;
        /**
         * 随包带的附加文件（APK assets 里的路径）。为空表示只下载 {@link #urls}。
         *
         * <p>为什么要有它：苹果CMS 这类站点的插件官方只给「在线升级」，手机里点升级要它自己
         * 去 www.mycj.pro 拉包，实测经常 TLS 超时/下不动；而且它的整包不在官网公开地址上，
         * 只有一份「已跑通的实例」能保证装完就能采集。所以把插件打包进 APK，装的时候直接落到
         * {@link #assetSaveAs}，再交给 after 脚本解开、建表、启用——不依赖手机那一刻的网。
         */
        final String asset;
        /** 附加文件落到 guest 里的路径（为空表示没有附加文件） */
        final String assetSaveAs;

        Tpl(String key, String name, String port, String dir, String note,
            String[] urls, String saveAs, String after, String apt, String start,
            String config, String todo) {
            this(key, name, port, dir, note, urls, saveAs, after, apt, start, config, todo, "", "", "");
        }

        Tpl(String key, String name, String port, String dir, String note,
            String[] urls, String saveAs, String after, String apt, String start,
            String config, String todo, String extra) {
            this(key, name, port, dir, note, urls, saveAs, after, apt, start, config, todo, extra, "", "");
        }

        Tpl(String key, String name, String port, String dir, String note,
            String[] urls, String saveAs, String after, String apt, String start,
            String config, String todo, String extra, String asset, String assetSaveAs) {
            this.asset = asset == null ? "" : asset;
            this.assetSaveAs = assetSaveAs == null ? "" : assetSaveAs;
            this.extra = extra == null ? "" : extra;
            this.key = key;
            this.name = name;
            this.port = port;
            this.dir = dir;
            this.note = note;
            this.urls = urls == null ? new String[0] : urls;
            this.saveAs = saveAs == null ? "" : saveAs;
            this.after = after == null ? "" : after;
            this.apt = apt == null ? "" : apt;
            this.start = start;
            this.config = config == null ? "" : config;
            this.todo = todo == null ? "" : todo;
        }

        boolean ready() {
            return todo.isEmpty();
        }

        /** 这条模板一共要占哪些端口：主端口在前，extra 依次跟上（写错的数字直接跳过，不抛） */
        List<Integer> portList() {
            List<Integer> out = new ArrayList<>();
            String all = (port == null ? "" : port) + " " + extra;
            for (String one : all.trim().split("\\s+")) {
                if (one.isEmpty()) continue;
                try {
                    int p = Integer.parseInt(one);
                    if (p > 0 && !out.contains(p)) out.add(p);
                } catch (NumberFormatException ignored) {
                }
            }
            return out;
        }

        /** 下载包大概多大（MB），用来在确认框里先说清楚要下多少 */
        int sizeMb() {
            switch (key) {
                case "openlist": return 57;
                case "filebrowser": return 9;
                case "syncthing": return 35;
                case "gitea": return 102;
                case "maccms": return 34;
                case "aria2": return 40;
                case "dufs": return 2;
                case "adguardhome": return 12;
                case "memos": return 24;
                case "frp": return 12;
                case "mihomo": return 27;
                case "navidrome": return 24;
                case "gotify": return 15;
                case "qbittorrent": return 68;
                case "caddy": return 16;
                case "vaultwarden": return 34;
                case "ntfy": return 32;
                case "radicale": return 20;
                case "shiori": return 13;
                case "readeck": return 27;
                case "restic": return 4;
                case "gatus": return 25;
                case "adminer": return 1;
                case "ittools": return 4;
                case "privatebin": return 1;
                case "phpsysinfo": return 2;
                case "dokuwiki": return 6;
                case "glance": return 6;
                case "picoshare": return 8;
                case "librespeed": return 22;
                case "freshrss": return 6;
                case "mailpit": return 10;
                case "vikunja": return 51;
                case "sftpgo": return 16;
                case "beszel": return 12;
                case "kanboard": return 5;
                case "homebox": return 12;
                case "baikal": return 4;
                case "shaarli": return 8;
                case "statping": return 13;
                case "cloudreve": return 39;
                case "gokapi": return 16;
                case "linkstack": return 24;
                case "silverbullet": return 15;
                case "grocy": return 30;
                case "linkace": return 25;
                case "netdata": return 14;
                case "glances": return 3;
                case "microbin": return 7;
                case "miniserve": return 2;
                case "rssbridge": return 3;
                case "tiddlywiki": return 20;
                case "nodered": return 30;
                case "goatcounter": return 13;
                case "ttyd": return 2;
                case "cyberchef": return 85;
                case "pocketbase": return 12;
                case "ddnsgo": return 5;
                case "olivetin": return 8;
                case "gopeed": return 52;
                case "bentopdf": return 128;
                case "sshwifty": return 15;
                case "uptimekuma": return 14;
                case "rclone": return 28;
                case "kopia": return 16;
                case "wakapi": return 16;
                case "wallabag": return 67;
                case "go2rtc": return 8;
                case "shlink": return 10;
                case "calibreweb": return 12;
                case "searxng": return 7;
                case "jellyfin": return 145;
                case "owncast": return 30;
                case "mediamtx": return 35;
                default: return 0;
            }
        }
    }

    private Templates() {
    }

    /**
     * 起服务的命令跟「一键起网站」保持同一套：setsid 脱离、日志落 /tmp/agentos-svc-&lt;端口&gt;.log、
     * pid 写 /tmp/agentos-svc-&lt;端口&gt;.pid。这样详情页的「看日志 / 停止 / 内存 CPU」全都能直接用，
     * 不用为模板服务另写一套。
     */
    /**
     * 同一个 GitHub 地址给三个下载入口：两个国内镜像在前，官方留最后兜底。
     *
     * <p>实测（2026-12-08）`ghfast.top` 走得最快，`gh-proxy.com` 备用；官方地址在墙内时通时不通，
     * 但国外网络/代理环境下它才是稳的，所以不能去掉。
     */
    private static String[] mirror(String github) {
        return new String[]{
                "https://ghfast.top/" + github,
                "https://gh-proxy.com/" + github,
                /* 3.4.11：前面两个同时抽风时总得还有一条路。这两个偶尔慢，但能过就比从头再试快 */
                "https://ghproxy.net/" + github,
                "https://gh-proxy.net/" + github,
                github
        };
    }

    /**
     * 3.4.60-d：模板附件首选 Gitee Release（tag tpl）——国内直连、稳、不受 GitHub 加速镜像
     * 抽风影响；GitHub 官方地址与加速镜像整体留作兜底，Gitee 附件缺失或 404 时自动落到下一级。
     * 附件由发版流程上传（tools/ 侧），文件名与本参数一致。
     */
    private static String[] preferGitee(String giteeFile, String github) {
        String[] fb = mirror(github);
        String[] out = new String[fb.length + 1];
        out[0] = "https://gitee.com/smalleryuan/debian-app/releases/download/tpl/" + giteeFile;
        System.arraycopy(fb, 0, out, 1, fb.length);
        return out;
    }

    /**
     * 3.5.88：近期新增模板把 gh-proxy.com 放第一位（实测比 ghfast.top 快很多），其余镜像与官方仍保留兜底。
     */
    private static String[] proxyFirst(String github) {
        return new String[]{
                "https://gh-proxy.com/" + github,
                "https://ghfast.top/" + github,
                "https://ghproxy.net/" + github,
                "https://gh-proxy.net/" + github,
                github
        };
    }

    /**
     * 模板起的服务统一带上 rootfs 的 PATH。
     *
     * <p>踩过的坑：Gitea 装到一半报 `Could not test 'git' command: exec: "git": executable file not found in $PATH`
     * ——git 真装了，是服务进程继承了 Android 那边的 PATH，里面没有 /usr/bin。任何要调外部命令的服务
     * （gitea 调 git、hook 脚本、随手续调 curl）都会中同一枪，所以统一在起服务的壳里 export 一次。
     */
    private static final String SVC_PATH =
            "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin";

    /**
     * Gitea 装完那一步：解包、写一份能直接用的 app.ini、建库、建管理员。
     *
     * <p>踩过的坑（都是 0.72.0 之后在真机上撞出来的）：
     *
     * <ul>
     *   <li>光把二进制放好、起 web，第一次打开是「安装向导」，八个字段全靠手填；INSTALL_LOCK 提前写进 app.ini 就直接进登录页。</li>
     *   <li>SECRET_KEY / INTERNAL_TOKEN 必须落在 app.ini 里，否则每次启动都判未安装；用 {@code ./gitea generate secret} 现生成。</li>
     *   <li>{@code migrate} 和 {@code admin user create} 同样以 root 跑，也会被「Gitea is not supposed to be run as root」拦住，所以这一串命令都要先 export 那个跳过开关。</li>
     *   <li>数据库、仓库根目录显式写进 app.ini，别指望默认值——默认会把数据放到工作目录下的 data/，跟「目录」那一栏对不上。</li>
     *   <li>已经改过配置的用户不能被覆盖：app.ini 非空就整段跳过。</li>
     * </ul>
     */
    private static String giteaAfter() {
        String writeIni = "if [ ! -s custom/conf/app.ini ]; then"
                + " SK=$(./gitea generate secret SECRET_KEY)"
                + " && IT=$(./gitea generate secret INTERNAL_TOKEN)"
                + " && printf '%s\\n'"
                + " 'APP_NAME = Gitea 私有 Git'"
                + " 'RUN_USER = root'"
                + " 'RUN_MODE = prod'"
                + " ''"
                + " '[server]'"
                + " 'PROTOCOL = http'"
                + " 'HTTP_ADDR = 0.0.0.0'"
                + " 'HTTP_PORT = 3000'"
                /* 本机浏览器走 127.0.0.1、同 WiFi 的电脑走局域网 IP，两个都得能用；
                   装的时候由 App 把当前 WiFi 的 IP 填进 __LAN_IP__（拿不到就退回 127.0.0.1）。
                   0.78.0：这一行只是个初值——手机换 WiFi、换热点，IP 就变了，写死的地址会让网页里
                   每个链接都跳到旧地址（手机自己能开、电脑怎么点都不通）。所以 App 在每次起服务前
                   按当前 IP 把这一行改回来，这里不再需要它永远对。 */
                + " 'ROOT_URL = http://__LAN_IP__:3000/'"
                + " 'DISABLE_SSH = true'"
                + " 'START_SSH_SERVER = false'"
                + " 'OFFLINE_MODE = true'"
                + " ''"
                + " '[database]'"
                + " 'DB_TYPE = sqlite3'"
                + " 'PATH = /opt/gitea/data/gitea.db'"
                + " ''"
                + " '[repository]'"
                + " 'ROOT = /opt/gitea/data/gitea-repositories'"
                + " ''"
                + " '[security]'"
                + " 'INSTALL_LOCK = true'"
                + " \"SECRET_KEY = $SK\""
                + " \"INTERNAL_TOKEN = $IT\" > custom/conf/app.ini"
                + " && ./gitea migrate --config custom/conf/app.ini"
                + " ; fi";
        return "export GITEA_I_AM_BEING_UNSAFE_RUNNING_AS_ROOT=true"
                + " && cd /opt/gitea"
                /* 3.4.60-d：附件是 gzip 过的（裸二进制 102MB 超 Gitee 单附件 100MB 上限，
                   压完 39MB），落地先解压；解出来的 gitea.bin 照旧当下载缓存没用——缓存本身就是
                   gitea.bin.gz（39MB），重装更快。 */
                + " && gzip -dc gitea.bin.gz > gitea.bin"
                + " && chmod +x gitea.bin"
                /* 0.76.0：以前这里用 mv 把 gitea.bin 改名成 gitea，下完的文件就没了，
                   下次重装又得下 102 MB。改成复制：gitea.bin 留着当下载缓存，重装直接复用。
                   而且复制不做「改名覆盖」，老进程还开着这个二进制时也不会撞 Text file busy。 */
                + " && cp -f gitea.bin gitea"
                + " && ./gitea --version"
                + " && mkdir -p custom/conf data"
                + " && " + writeIni
                /* 账号已存在（重装/复装）时 create 会报错，不能因此让整条装流水线红掉；
                   只用括号把这一步的失败吞掉，前面的解包/写配置/migrate 出错照样要红。
                   0.78.0：密码不再写死 agentos123——装之前 App 问一句、由用户自己定，
                   再用 __GITEA_PWD__ 填进来；密码里有单引号也安全（App 侧转义过）。 */
                + " && ( ./gitea --config custom/conf/app.ini admin user create --admin"
                + " --username agentos --password '__GITEA_PWD__' --email agentos@local"
                + " --must-change-password=false || true )";
    }

    /**
     * 苹果CMS（maccms10，官方 v2026.1000.4059）装完那一步。
     *
     * <p>它不是单个二进制，是「nginx + php-fpm + MariaDB + 一套 ThinkPHP 站点」，跟前几个模板
     * 差别最大。整套流程按真机上手工趟通的那条路固化下来：
     *
     * <ul>
     *   <li>解包只在「没有源码」时做：已经装过、还带 install.lock 的实例重装时原样保留，别把库里的数据冲掉。</li>
     *   <li>MariaDB 只能用抽象 socket 起：guest 里文件型 AF_UNIX 的 bind 恒失败（三条路径都 ENOENT）。</li>
     *   <li>root 是 unix_socket 认证，TCP 连不上，所以单建一个 mac/mac123 给站点用。</li>
     *   <li>安装器不是 /install.php/index/step/4，是 POST <code>?step=4</code>（建表）、<code>?step=5</code>（建管理员）。</li>
     *   <li>step5 会读 runtime/temp 里缓存的旧连接串：装之前必须清 runtime，否则报 Access denied 却是旧账号的锅。</li>
     *   <li>admin.php 装完会被它自己拦下并提示改名，照惯例留一份 admin8.php 当后台入口。</li>
     *   <li>php-fpm 用自带的一份 fpm.conf + 独立 pool：默认 www.conf 监听的是文件 socket，起不来。</li>
     *   <li>安装要一个能跑的 web，装完把 nginx 停掉，交给统一 startCmd 的 start-all.sh 拉起
     *       （否则这里起一个、那里 exec 一个，8091 直接 address in use）。</li>
     * </ul>
     */
    private static String maccmsAfter() {
        String app = "/opt/maccms10";
        String db = "mariadbd --user=root --datadir=/var/lib/mysql --socket=@agentos-mysql"
                + " --port=3306 --bind-address=127.0.0.1 --skip-name-resolve"
                + " --character-set-server=utf8mb4 --innodb-buffer-pool-size=64M";
        return "export PATH=" + SVC_PATH + "\n"
                + "AP=" + app + "\n"
                /* 1) 源码：没有才解包（GitHub 的 zip 里多一层 maccms10-<版本>/） */
                + "if [ ! -s \"$AP/application/extra/version.php\" ]; then\n"
                + "  rm -rf /opt/_mac10\n"
                + "  unzip -q -o /opt/maccms.zip -d /opt/_mac10 || exit 1\n"
                + "  D=$(ls -d /opt/_mac10/*/ | head -n 1)\n"
                + "  rm -rf \"$AP\"\n"
                + "  mv \"$D\" \"$AP\" || exit 1\n"
                + "  rmdir /opt/_mac10 2>/dev/null\n"
                + "fi\n"
                + "cd \"$AP\" || exit 1\n"
                + "echo '【1/8】目录与权限'\n"
                /* 3.1.0：留一份「出厂配置」。真机上见过安装器把 maccms.php 写成只剩
                   api/interface/app/ai_search 几个默认键的 2.5 KB 小文件（配置数组在 step5
                   读到的是空数组），前端于是全部走 template///public/close.html，打开首页 503。
                   装之前把带 template_dir 的原件存到 /opt/maccms-default.php，装完残缺就还原。 */
                + "if [ ! -s /opt/maccms-default.php ] && grep -q \"'template_dir'\""
                + " \"$AP/application/extra/maccms.php\" 2>/dev/null; then"
                + " cp -f \"$AP/application/extra/maccms.php\" /opt/maccms-default.php; fi\n"
                + "mkdir -p runtime/temp runtime/cache runtime/log application/data\n"
                /* 只给安装器要写的那几个目录开 777：整棵 application/ 递归 chmod 在真机上要跑好几分钟
                   （每个文件的 chmod 都要过一遍 syscall 垫片），是「解包这步卡在 90%」的真凶 */
                + "chmod 777 runtime application application/extra application/data 2>/dev/null\n"
                /* 2) 后台入口改名：admin.php 留着，另存 admin8.php */
                + "cp -f admin.php admin8.php 2>/dev/null\n"
                /* 3) php-fpm：自带 fpm.conf + 独立 pool（默认 www.conf 是文件 socket，起不来） */
                + "echo '【2/8】写 php-fpm 配置'\n"
                + "mkdir -p \"$AP/pool.d\"\n"
                + "printf '%s\\n' '[global]' 'pid = /tmp/maccms-fpm.pid'"
                + " 'error_log = /tmp/maccms-fpm.log' 'daemonize = no'"
                + " 'include = /opt/maccms10/pool.d/*.conf' > \"$AP/fpm.conf\"\n"
                + "printf '%s\\n' '[maccms]' 'user = root' 'group = root'"
                /* 3.3.2：手机上的站点一开详情页会并发拉 6~8 个接口，4 个 worker 一打满整站就排队
                   超时，皮肤那边就弹「加载失败」。放到 8 个，并给每请求 30 秒硬顶（卡死的请求
                   不会永久占着 worker），worker 跑满 300 个请求就换新的，避免长跑吃内存。 */
                + " 'listen = 127.0.0.1:9000' 'pm = dynamic' 'pm.max_children = 8'"
                + " 'pm.start_servers = 3' 'pm.min_spare_servers = 2' 'pm.max_spare_servers = 4'"
                + " 'pm.max_requests = 300' 'request_terminate_timeout = 30s'"
                /* 3.4.0：这里原来显式写着 opcache.enable = off——每开一个页面都要把 ThinkPHP 跟
                   皮肤那几百个 PHP 文件重新解析编译一遍，手机上光编译就得几百毫秒。打开之后
                   同一个详情页 0.58 s → 0.32 s。模板改动要生效靠 validate_timestamps + 2 秒
                   重校验，不用为了让它立刻生效而关掉缓存。 */
                + " 'catch_workers_output = yes' 'php_admin_flag[opcache.enable] = on'"
                + " 'php_admin_value[opcache.memory_consumption] = 64'"
                + " 'php_admin_value[opcache.interned_strings_buffer] = 8'"
                + " 'php_admin_value[opcache.max_accelerated_files] = 8000'"
                + " 'php_admin_value[opcache.validate_timestamps] = 1'"
                + " 'php_admin_value[opcache.revalidate_freq] = 2'"
                + " > \"$AP/pool.d/maccms.conf\"\n"
                /* www-data 在这套运行时里写不了 app 私有目录（SELinux 只认 app uid，不认降权后的 33），
                   实测安装器一直报「[app/database.php]无读写权限！」。所以 nginx 工人与 fpm pool 都不降权：
                   都跑在 app 自己的 uid 上（guest 里就是 root），启动时再用 -R 允许 fpm 以 root 跑。 */
                + "sed -i 's/^user .*/user root;/' /etc/nginx/nginx.conf\n"
                /* 4) nginx 站点：8091，maccms 官方那四条 rewrite + 敏感目录拒绝 */
                + "echo '【3/8】写 nginx 站点'\n"
                + "mkdir -p /etc/nginx/sites-enabled\n"
                /* 3.2.2-h：apt 装来的 nginx 自带 default 站点，监听 80。guest 里没有特权端口权限，
                   nginx 一起来就 [emerg] bind() to 0.0.0.0:80 failed (13: Permission denied) 直接退出，
                   后面的静默安装（要访问 127.0.0.1:8091）就永远等不到页面。先把这个默认站点摘掉。 */
                + "rm -f /etc/nginx/sites-enabled/default /etc/nginx/conf.d/default.conf"
                + " /etc/nginx/sites-enabled/default.dpkg-dist 2>/dev/null\n"
                /* 3.4.0：站点配置不再用一长串 printf 拼（转义太容易出错），改成随包的
                   site/nginx/maccms.conf 直接铺过去。文件里带的东西：
                   ① 手机上一页要下 49 个 js/css、未压缩合计 1.09 MB，开 gzip 后首页
                      97,606 → 15,915 B、详情页 74,088 → 13,501 B；
                   ② 静态资源 30 天强缓存，第二次打开几乎不回源（换版本靠文件名上的 ?v= / ?t=）；
                   ③ fastcgi 走上游 keepalive，一页八个并发接口不用每次重连 php-fpm；
                   ④ 皮肤里跟本机站点无关的重资源直接 204：vendor-lottie 305 KB 只是 logo 动画、
                      tagwall 的样式 3.2.8 就收掉了、ads-ads_icon1.css 是作者塞的广告位样式。 */
                /* 3.4.72：站点指令拆成 snippets/maccms-shared.conf，8091 与 8443 两套 server 共用；
                   8443 那份放在 sites-available，链过去才算开（见下面【3/8】HTTPS 那段）。 */
                + "mkdir -p /etc/nginx/snippets /etc/nginx/sites-available\n"
                + "if [ -s /tmp/agentos-maccms-site.conf ] && [ -s /tmp/agentos-maccms-shared.conf ]; then\n"
                + "  cp -f /tmp/agentos-maccms-shared.conf /etc/nginx/snippets/maccms-shared.conf\n"
                + "  cp -f /tmp/agentos-maccms-site.conf /etc/nginx/sites-enabled/maccms.conf\n"
                + "elif [ -s /tmp/agentos-maccms-site.conf ]; then\n"
                + "  cp -f /tmp/agentos-maccms-site.conf /etc/nginx/sites-enabled/maccms.conf\n"
                + "elif [ -s /opt/_mycj/site/nginx/maccms.conf ]; then\n"
                + "  cp -f /opt/_mycj/site/nginx/maccms.conf /etc/nginx/sites-enabled/maccms.conf\n"
                + "else\n"
                + "  echo '【3/8】缺 site/nginx/maccms.conf，先写最小站点配置'\n"
                + "  printf '%s\\n' 'server {' '    listen 8091;' '    server_name _;'"
                + " '    root /opt/maccms10;' '    index index.php index.html;'"
                + " '    location / { if (!-e $request_filename) { rewrite ^/(.*)$ /index.php?s=$1 last; } }'"
                + " '    location ~ \\.php(.*)$ {' '        fastcgi_pass 127.0.0.1:9000;'"
                + " '        fastcgi_index index.php;'"
                + " '        fastcgi_param SCRIPT_FILENAME $document_root$fastcgi_script_name;'"
                + " '        include fastcgi_params;' '    }'"
                + " '}' > /etc/nginx/sites-enabled/maccms.conf\n"
                + "fi\n"
                /* 4.5) 3.4.72：站点门户 + HTTPS。三步都成功才算开：证书生成 → 软链到
                       sites-enabled → nginx -t 过。任何一步不成就把软链撤掉，
                       8091 那套配置一个字都不动，最坏情况只是没有门户/https。 */
                + "mkdir -p /opt/portal\n"
                + "[ -s /tmp/agentos-portal-index.html ] &&"
                + " cp -f /tmp/agentos-portal-index.html /opt/portal/index.html\n"
                + "if [ -s /tmp/agentos-portal.conf ] && [ -s /tmp/agentos-maccms-tls-gen.sh ]; then\n"
                + "  cp -f /tmp/agentos-portal.conf /etc/nginx/sites-available/agentos-portal.conf\n"
                + "  cp -f /tmp/agentos-maccms-tls-gen.sh \"$AP/tls-gen.sh\"\n"
                + "  chmod +x \"$AP/tls-gen.sh\"\n"
                + "  if sh \"$AP/tls-gen.sh\" >/tmp/tls-gen.log 2>&1; then\n"
                + "    ln -sfn ../sites-available/agentos-portal.conf"
                + " /etc/nginx/sites-enabled/agentos-portal.conf\n"
                + "    if nginx -t >/tmp/tls-nginx-test.log 2>&1; then\n"
                + "      echo '【3/8】门户与 HTTPS 已开：http://<IP>:8090 · https://<IP>:8443 · 影视站 https://<IP>:8444'\n"
                + "    else\n"
                + "      rm -f /etc/nginx/sites-enabled/agentos-portal.conf\n"
                + "      echo '【3/8】门户没过 nginx -t，先关掉（8091 不受影响）'"
                + "; tail -n 3 /tmp/tls-nginx-test.log\n"
                + "    fi\n"
                + "  else\n"
                + "    echo '【3/8】证书没生成，先不开门户/HTTPS（8091 不受影响）'"
                + "; tail -n 2 /tmp/tls-gen.log\n"
                + "  fi\n"
                + "fi\n"
                /* 5) 一套自启脚本：先把库拉起来（抽象 socket），再拉 php-fpm，最后 nginx 前台占住 pid。
                      老进程一律先收掉：自启会重跑这套，8091/9000 被上一轮占着时 nginx 会直接 address in use。 */
                + "printf '%s\\n' '#!/bin/sh'"
                + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                + " 'AP=/opt/maccms10'"
                + " 'timeout 10 nginx -s quit >/dev/null 2>&1; sleep 1'"
                + " 'pkill -f \"php-fpm: mast[e]r\" 2>/dev/null; sleep 1'"
                + " 'if ! mariadb --socket=@agentos-mysql -uroot -N -e \"select 1\" >/dev/null 2>&1; then'"
                + " '  cd \"$AP\"'"
                + " '  pkill -f \"mariadbd .*--socket=@agentos-mysql\" 2>/dev/null; sleep 1'"
                + " '  rm -f @agentos-mysql'"
                + " '  setsid " + db + " </dev/null >>/tmp/mariadb-maccms.log 2>&1 &'"
                + " '  n=0; while [ $n -lt 40 ]; do sleep 1;"
                + " mariadb --socket=@agentos-mysql -uroot -N -e \"select 1\" >/dev/null 2>&1 && break;"
                + " n=$((n+1)); done'"
                + " 'fi'"
                + " 'if ! mariadb --socket=@agentos-mysql -uroot -N -e \"select 1\" >/dev/null 2>&1; then"
                + " echo \"✗ MySQL 40 秒内未就绪，maccms 启动中止（看 /tmp/mariadb-maccms.log）\"; exit 1; fi'"
                + " 'setsid php-fpm8.2 -y $AP/fpm.conf -F -R </dev/null >>/tmp/maccms-fpm-boot.log 2>&1 &'"
                + " 'sleep 2'"
                + " 'sh $AP/tls-gen.sh >/tmp/tls-gen.log 2>&1 || true'"
                + " 'exec nginx -g \"daemon off;\"' > \"$AP/start-all.sh\"\n"
                + "chmod +x \"$AP/start-all.sh\" && sh -n \"$AP/start-all.sh\" || exit 1\n"
                /* 6) 起库 + 建站点账号（root 是 unix_socket 认证，TCP 连不上） */
                + "echo '【4/8】起数据库、建站点账号'\n"
                /* 3.2.2-h：只装 mariadb-server-core，系统库不在包里，得自己初始化一次 */
                + "if [ ! -d /var/lib/mysql/mysql ]; then\n"
                + "  echo '  · 初始化数据库目录（第一次装）'\n"
                + "  mkdir -p /var/lib/mysql\n"
                + "  timeout 180 mariadb-install-db --user=root --datadir=/var/lib/mysql"
                + " --auth-root-authentication-method=normal >/tmp/mariadb-init.log 2>&1"
                + " || { tail -n 3 /tmp/mariadb-init.log; exit 1; }\n"
                + "fi\n"
                + "if ! mariadb --socket=@agentos-mysql -uroot -N -e 'select 1' >/dev/null 2>&1; then\n"
                + "  setsid " + db + " </dev/null >/tmp/mariadb-maccms.log 2>&1 &\n"
                + "  n=0; while [ $n -lt 40 ]; do sleep 1;"
                + " mariadb --socket=@agentos-mysql -uroot -N -e 'select 1' >/dev/null 2>&1 && break;"
                + " n=$((n+1)); done\n"
                + "fi\n"
                + "timeout 30 mariadb --socket=@agentos-mysql -uroot -e \"CREATE USER IF NOT EXISTS 'mac'@'%'"
                + " IDENTIFIED BY 'mac123'; GRANT ALL PRIVILEGES ON *.* TO 'mac'@'%'"
                + " WITH GRANT OPTION; FLUSH PRIVILEGES;\" || exit 1\n"
                /* 7) 静默安装：没 install.lock 才做；先清 runtime，不然 step5 会拿旧连接串报 Access denied */
                + "if [ ! -s \"$AP/application/data/install/install.lock\" ]; then\n"
                + "  echo '【5/8】静默安装站点（建表 + 建管理员，最长几分钟）'\n"
                /* 3.5.157：重装/半途失败重试时，旧站点可能留着 extra/maccms.php（里面 db 段还是上一次的
                   root/root 或别的旧密码），而 step4 只重写 application/database.php；step5 走 maccms.php
                   的 db 段连库，就会报 Access denied for user 'root'@'127.0.0.1' 导致建表失败、没 install.lock。
                   没 install.lock 就是还没装成，先把 db 段对齐到本模板建的 mac/mac123，再让安装器跑。 */
                + "  MC0=\"$AP/application/extra/maccms.php\"\n"
                + "  if [ -s \"$MC0\" ]; then\n"
                + "    sed -i \"/^  'db' =>/,/^  ),/ {"
                + " s/'server' => '[^']*'/'server' => '127.0.0.1'/;"
                + " s/'port' => '[^']*'/'port' => '3306'/;"
                + " s/'name' => '[^']*'/'name' => 'maccms10'/;"
                + " s/'user' => '[^']*'/'user' => 'mac'/;"
                + " s/'pass' => '[^']*'/'pass' => 'mac123'/;"
                + " s/'tablepre' => '[^']*'/'tablepre' => 'mac_'/;"
                + " }\" \"$MC0\" 2>/dev/null && echo '  · 旧配置里的数据库账号已对齐（mac/mac123）'\n"
                + "  fi\n"
                + "  rm -rf \"$AP/runtime/\"*\n"
                + "  pkill -f 'nginx: mast[e]r' 2>/dev/null; sleep 1\n"
                + "  setsid sh \"$AP/start-all.sh\" </dev/null >/tmp/maccms-boot.log 2>&1 &\n"
                + "  n=0; while [ $n -lt 60 ]; do sleep 1;"
                + " curl -s --max-time 3 -o /dev/null http://127.0.0.1:8091/install.php && break; n=$((n+1)); done\n"
                + "  curl -s --max-time 60 -c /tmp/ckmac -b /tmp/ckmac"
                + " -d 'hostname=127.0.0.1&hostport=3306&database=maccms10&username=mac&password=mac123&prefix=mac_&cover=1'"
                + " 'http://127.0.0.1:8091/install.php?step=4' -o /tmp/mac-step4.html\n"
                /* step4 刚把 database.php 重写完，opcache 默认 2 秒才重校验：不等这一下，step5 还会按
                   旧配置（root/root）去连库，报 Access denied——真机就是这么栽的，所以 pool 里也关了 opcache */
                + "  sleep 2\n"
                + "  curl -s --max-time 280 -c /tmp/ckmac -b /tmp/ckmac"
                + " -d 'account=admin&password=admin888&install_dir=/&initdata=1'"
                + " 'http://127.0.0.1:8091/install.php?step=5' -o /tmp/mac-step5.html\n"
                + "  sleep 2\n"
                /* 3.5.157：step5 失败时 HTTP 也可能是 200（错误页），不拦就会白跑后面 7/8 步、最后只打印
                   step4（数据库连接成功）让人看不出真正原因。这里直接判 install.lock，缺了就打印 step5 的
                   PDO 错误并退出 1，任务失败原因一眼能看到。 */
                + "  if [ ! -s \"$AP/application/data/install/install.lock\" ]; then\n"
                + "    echo '✘ 安装器 step5 没跑完，错误：'\n"
                + "    grep -o '<p class=\"error\">[^<]*' /tmp/mac-step5.html 2>/dev/null | head -n 2\n"
                + "    timeout 10 nginx -s quit 2>/dev/null; sleep 1\n"
                + "    exit 1\n"
                + "  fi\n"
                /* 安装器新写出来的 database.php / maccms.php 也归它自己管，留一次 chmod 给后面的重装/改配置 */
                + "  chmod 777 \"$AP/application\" \"$AP/application/extra\" \"$AP/application/data\" \"$AP/runtime\" 2>/dev/null\n"
                + "  timeout 10 nginx -s quit 2>/dev/null; sleep 1\n"
                + "fi\n"
                /* 6.5) 配置残缺兜底：安装器把 extra/maccms.php 写小过（见【1/8】那段注释），
                       还原出厂配置，并把 db 段换成本模板建的 mac/mac123 */
                + "if ! grep -q \"'template_dir'\" \"$AP/application/extra/maccms.php\" 2>/dev/null"
                + " && [ -s /opt/maccms-default.php ]; then\n"
                + "  echo '【6/8】配置文件被写残，换回干净默认值'\n"
                + "  sed -e \"s/'server' => 'db'/'server' => '127.0.0.1'/\""
                + " -e \"s/'user' => 'root'/'user' => 'mac'/\""
                + " -e \"s/'pass' => 'root'/'pass' => 'mac123'/\""
                + " /opt/maccms-default.php > \"$AP/application/extra/maccms.php\"\n"
                + "  chmod 777 \"$AP/application/extra/maccms.php\" 2>/dev/null\n"
                + "  rm -rf \"$AP/runtime/temp/\"* \"$AP/runtime/cache/\"* 2>/dev/null\n"
                + "fi\n"
                /* 6.6) 站点地址不要写死：官方包 extra/maccms.php 里 site_url/site_wapurl 是 demo 的
                       "192.168.0.63:8080"，模板 JS 拿它拼绝对地址，手机/电脑都连不上 → 首页弹
                       「加载失败，请稍后重试」，页面内容区空转。置空即回落当前访问的 Host。 */
                + "MC=\"$AP/application/extra/maccms.php\"\n"
                + "if [ -f \"$MC\" ]; then\n"
                + "  sed -i \"s/'site_url' => '[^']*'/'site_url' => ''/\" \"$MC\"\n"
                + "  sed -i \"s/'site_wapurl' => '[^']*'/'site_wapurl' => ''/\" \"$MC\"\n"
                + "  echo '【6/8】站点地址已置空（跟着访问地址走）'\n"
                + "fi\n"
                /* 6.7) 采集插件常用播放组先备好：没有同编码播放器时，采集入库会把播放地址整批跳过
                       （日志「播放组(hnm3u8)未配置同编码的播放器，已跳过」），站点有片名却点不开播 */
                + "VP=\"$AP/application/extra/vodplayer.php\"\n"
                + "if [ -f \"$VP\" ]; then\n"
                + "  for pf in hnm3u8 ffm3u8 gsm3u8 gsyun mdzy; do\n"
                + "    grep -q \"'$pf'\" \"$VP\" && continue\n"
                + "    sed '$d' \"$VP\" > /tmp/vp.new\n"
                + "    cat >> /tmp/vp.new <<VPEOF\n"
                + "  '$pf' => array('status'=>'1','from'=>'$pf','show'=>'$pf','des'=>'m3u8 直链','target'=>'_self','ps'=>'0','parse'=>'','sort'=>'20','tip'=>'','id'=>'$pf'),\n"
                + "VPEOF\n"
                + "    echo ');' >> /tmp/vp.new\n"
                + "    mv /tmp/vp.new \"$VP\"; chmod 777 \"$VP\" 2>/dev/null\n"
                + "  done\n"
                + "  rm -rf \"$AP/runtime/temp/\"* \"$AP/runtime/cache/\"* 2>/dev/null\n"
                + "  echo '【6/8】已补 m3u8 播放组（hnm3u8/ffm3u8/gsm3u8/gsyun/mdzy）'\n"
                + "fi\n"
                /* 6.8) 采集插件（萌芽 Pro v10.7.6）随包带进来，这里铺文件 + 建表 + 启用。
                       官方只给「在线升级」，手机里点它自己的升级常卡在 TLS/超时；包直接内置最省事。
                       站点实际读的是 static_new / view_new（static/ 与 view/ 是旧皮肤目录），
                       所以两份都要铺，少一份就是「页面版本号空白 + 一直提示发现新版本」。 */
                + "PZ=/opt/mycj.zip\n"
                + "if [ -s \"$PZ\" ]; then\n"
                + "  echo '【7/8】装采集插件（萌芽 Pro v10.7.6）'\n"
                + "  rm -rf /opt/_mycj && mkdir -p /opt/_mycj\n"
                + "  unzip -q -o \"$PZ\" -d /opt/_mycj || echo '插件包解不开（后面步骤会继续，站本身不受影响）'\n"
                + "  mkdir -p \"$AP/addons\" \"$AP/application/admin/controller\""
                + " \"$AP/application/admin/view\" \"$AP/application/admin/view_new\""
                + " \"$AP/static\" \"$AP/static_new\" \"$AP/application/extra\"\n"
                + "  cp -rf /opt/_mycj/addons/. \"$AP/addons/\" 2>/dev/null\n"
                + "  cp -f /opt/_mycj/application/admin/controller/Mycj.php"
                + " \"$AP/application/admin/controller/\" 2>/dev/null\n"
                + "  for d in view view_new; do\n"
                + "    [ -d /opt/_mycj/application/admin/view/mycj ] &&"
                + " cp -rf /opt/_mycj/application/admin/view/mycj \"$AP/application/admin/$d/\" 2>/dev/null\n"
                + "  done\n"
                + "  for d in static static_new; do\n"
                + "    [ -d /opt/_mycj/static/mycj ] && cp -rf /opt/_mycj/static/mycj \"$AP/$d/\" 2>/dev/null\n"
                + "  done\n"
                + "  cp -f /opt/_mycj/application/extra/cjversion.php \"$AP/application/extra/\" 2>/dev/null\n"
                /* 3.2.2-i：插件的「文件自检页」会挡住面板（页面只剩一串红字：artplayer 文件夹不存在、
                   Autotasks.php / cjuser.php / cjfaves.php 不存在），必须先齐了才能进面板。
                   这四个是插件运行必需：播放器目录、定时任务控制器、两个运行时配置（缺了自动建不出来）。 */
                + "  mkdir -p \"$AP/application/api/controller\" \"$AP/static/player\"\n"
                + "  cp -f /opt/_mycj/application/api/controller/Autotasks.php"
                + " \"$AP/application/api/controller/\" 2>/dev/null\n"
                + "  for f in cjuser cjfaves; do\n"
                + "    if [ ! -s \"$AP/application/extra/$f.php\" ]; then\n"
                + "      printf '<?php\\nreturn array (\\n);\\n' > \"$AP/application/extra/$f.php\"\n"
                + "    fi\n"
                + "  done\n"
                + "  if [ -d /opt/_mycj/static/player/artplayer ]; then\n"
                + "    cp -rf /opt/_mycj/static/player/. \"$AP/static/player/\" 2>/dev/null\n"
                + "  fi\n"
                /* 3.2.2-h：插件自带的「教程/源码」文档用的是 GBK 文件名（字节不是合法 UTF-8）。
                   这种名字会让 App 侧列目录时 JNI 直接 abort（二号机就是这么一启动就崩的：
                   JNI DETECTED ERROR: input is not valid Modified UTF-8: illegal start byte 0xb5）。
                   它们本来也是插件自己的推广件，装的时候一律清掉。 */
                + "  rm -f \"$AP\"/addons/mycj/*.docx \"$AP\"/addons/mycj/*.bat"
                + " \"$AP\"/addons/mycj/*.txt \"$AP\"/addons/mycj/application/admin/*.docx"
                + " \"$AP\"/addons/mycj/application/admin/*.bat 2>/dev/null\n"
                /* 建表：插件自己的 5 张表（采集内容/历史/节点/弹幕/替换日志）。
                       installer 只建核心表，不建插件的；缺了表后台一点采集就白屏。
                       脚本里是 CREATE TABLE IF NOT EXISTS，重装不会覆盖已采的数据。 */
                + "  if [ -s /opt/_mycj/mycj_schema.sql ]; then\n"
                + "    mysql -h127.0.0.1 -P3306 -umac -pmac123 maccms10"
                + " < /opt/_mycj/mycj_schema.sql 2>/dev/null && echo '插件表已就绪'\n"
                + "  fi\n"
                /* 启用：苹果CMS 的插件启用在 application/extra/addons.php 的 hooks 里登记，
                       没有 mycj 才写（别把用户自己挂的别的钩子冲掉） */
                + "  AD=\"$AP/application/extra/addons.php\"\n"
                + "  if ! grep -q \"'mycj'\" \"$AD\" 2>/dev/null; then\n"
                + "    printf '%s\\n' '<?php' '' 'return array ('"
                + " \"  'autoload' => false,\" \"  'hooks' =>\" '  array ('"
                + " \"    'delquick' =>\" '    array (' \"      0 => 'mycj',\" '    ),' '  ),'"
                + " \"  'route' =>\" '  array (' '  ),' ');' > \"$AD\"\n"
                + "    chmod 777 \"$AD\" 2>/dev/null\n"
                + "    echo '插件已启用（hooks: delquick → mycj）'\n"
                + "  fi\n"
                /* 只给会写的目录开权限：整棵递归 chmod 在真机要几分钟（每个文件都过一次垫片） */
                + "  chmod 777 \"$AP/addons/mycj\" \"$AP/application/extra\" \"$AP/runtime\" 2>/dev/null\n"
                + "  rm -rf \"$AP/runtime/temp/\"* \"$AP/runtime/cache/\"* 2>/dev/null\n"
                /* 3.4.9：这里原来是 rm -rf /opt/_mycj——可后面【7.6】整块的 site/*（nginx 站点配置、
                   去推广弹窗、简版首页…）都是从这里取的。删早了，重装模板时 site 步骤全部走不进 if，
                   结果 nginx 回落到下面那条 401 B 的最小配置：后台 /admin8.php/admin/index/login.html
                   直接 403（php-fpm 认 $fastcgi_script_name 带 PATH_INFO 不是 .php），定时采集也跟着
                   登录不了。清理挪到整段最后。 */
                + "fi\n"
                /* 3.4.40 / 3.4.41：这套皮肤的「授权校验」是看视频中途弹广告的源头——
                   ① public-home-stack.js 末尾有一段混淆 IIFE，运行时往页面里插
                      https://check.maccms.la/auth/template?v=<ts>，这个远程脚本就负责弹窗，
                      加载失败还会给 <html> 加 license-locked 把整页藏掉；
                   ② static/js/player.js 是加密混淆版，Show() 里有一段只在非 Win/Mac 执行的
                      base64 注入（//union.maccms.la/html/top10.js）。
                   随包带一份补好的 player.js（明文 MacPlayer + 结尾 Init()，不注入任何外域脚本）、
                   一份兜底守护（拦外域 open/动态 script、删外域 iframe）和拦截埋点，
                   顺手把顶部右上角那个「会员」头像入口也去掉。素材在 site/noads/。 */
                + "NS=/opt/_mycj/site/noads\n"
                + "if [ -d \"$NS\" ] && [ -d \"$AP/static/js\" ]; then\n"
                + "  echo '【7.5/8】去广告 + 去右上角会员入口'\n"
                + "  PJ=\"$AP/static/js/player.js\"\n"
                + "  if [ -f \"$PJ\" ] && [ ! -f \"$PJ.bak-noads\" ]; then cp -f \"$PJ\" \"$PJ.bak-noads\" 2>/dev/null; fi\n"
                + "  cp -f \"$NS/player.js\" \"$PJ\" 2>/dev/null\n"
                + "  cp -f \"$NS/noads-guard.js\" \"$AP/static/js/noads-guard.js\" 2>/dev/null\n"
                + "  cp -f \"$NS/adcatch.php\" \"$AP/adcatch.php\" 2>/dev/null\n"
                /* 3.4.44：下集 / 选集按钮原来是整页跳，一跳全屏就没了。这个小脚本把它们改成
                   往播放器 iframe 发 switch_next，让 dplayer.html 原地换源，页面不导航。 */
                + "  cp -f \"$NS/vod-play-next.js\" \"$AP/template/default/asset/js/vod-play-next.js\" 2>/dev/null\n"
                + "  for hs in public-home-stack.js user-home-stack.js; do\n"
                + "    HF=\"$AP/template/default/asset/js/$hs\"\n"
                + "    [ -f \"$HF\" ] && sed -i '/license-locked/d' \"$HF\" 2>/dev/null\n"
                + "  done\n"
                + "  AL=\"$AP/application/common/controller/All.php\"\n"
                + "  if [ -f \"$AL\" ] && [ -f \"$NS/allphp.sed\" ]; then sed -i -f \"$NS/allphp.sed\" \"$AL\" 2>/dev/null; fi\n"
                + "  for inc in public/include.html user/include.html; do\n"
                + "    IF=\"$AP/template/default/html/$inc\"\n"
                + "    [ -f \"$IF\" ] || continue\n"
                + "    grep -q noads-guard \"$IF\" || sed -i '1a <script type=\"text/javascript\" src=\"{$maccms.path}static/js/noads-guard.js?v=20261216\"></script>' \"$IF\"\n"
                + "    sed -i 's|home-stack\\.js?v=202607301|home-stack.js?v=202612152|g' \"$IF\" 2>/dev/null\n"
                + "  done\n"
                + "  for hf in widget/head_block_mobile_default.html widget/head_block_pc.html module/mac_catalog_filter_head.html; do\n"
                + "    HQ=\"$AP/template/default/html/$hf\"\n"
                + "    [ -f \"$HQ\" ] || continue\n"
                + "    sed -i '/class=\"mac_user top_link\"/,/<\\/li>/d' \"$HQ\" 2>/dev/null\n"
                + "  done\n"
                + "  AUC=\"$AP/template/default/asset/css/agentos-ui.css\"\n"
                + "  if [ -f \"$AUC\" ] && ! grep -q 'agentos-hide-vip-entry' \"$AUC\"; then\n"
                + "    printf '\\n/* agentos-hide-vip-entry */\\n.head_user .mac_user{display:none !important;}\\n' >> \"$AUC\"\n"
                + "  fi\n"
                + "  chmod 644 \"$PJ\" \"$AP/static/js/noads-guard.js\" \"$AP/adcatch.php\" \"$AP/template/default/asset/js/vod-play-next.js\" 2>/dev/null\n"
                /* 3.4.42：播完自动下一集，而且不离开播放器。官方 dplayer.html 的 ended 里是
                   top.location.href 整页跳转——手机上就是「刚播完立刻退出全屏、页面缩小」。
                   换成取下一集的 player_aaaa 在同一个 video 上换源，全屏保持；顺带把
                   播放器壳（hnm3u8/ffm3u8/gsm3u8/gsyun/mdzy 共用）的缓存戳一起换掉。 */
                + "  if [ -f \"$NS/dplayer.html\" ] && [ -d \"$AP/static/player\" ]; then\n"
                + "    cp -f \"$NS/dplayer.html\" \"$AP/static/player/dplayer.html\" 2>/dev/null\n"
                + "    chmod 644 \"$AP/static/player/dplayer.html\" 2>/dev/null\n"
                + "  fi\n"
                + "  if [ -f \"$NS/hnm3u8.js\" ] && [ -d \"$AP/static/player\" ]; then\n"
                + "    for pf in hnm3u8 ffm3u8 gsm3u8 gsyun mdzy dplayer; do\n"
                + "      cp -f \"$NS/hnm3u8.js\" \"$AP/static/player/$pf.js\" 2>/dev/null\n"
                + "    done\n"
                + "    chmod 644 \"$AP/static/player/hnm3u8.js\" 2>/dev/null\n"
                + "  fi\n"
                /* 3.4.43：采集源的 from 是 hnm3u8/gsm3u8，原模板只在 from=dplayer|videojs 时才加载
                   vod-play-fullscreen.js，于是「全屏」只能走浏览器原生播放器——换源/连播必被踢出全屏。
                   把这一条 from 判断去掉，网页全屏（父页铺满）对所有源生效。 */
                + "  if [ -f \"$NS/fixplayfull.php\" ] && [ -f \"$AP/template/default/html/vod/play.html\" ]; then\n"
                + "    php \"$NS/fixplayfull.php\" \"$AP/template/default/html/vod/play.html\" >/dev/null 2>&1 || true\n"
                + "  fi\n"
                + "  echo '去广告补丁已铺（补全版 player.js + 兜底守护 + 去会员入口 + 播完自动下一集 + 网页全屏 + 下集原地换）'\n"
                + "fi\n"
                /* 7.6) 站点实用化：装完立刻能采能播，而不是「能进后台但什么都干不了」。
                       四件事，都在这一块做完（手机里没有编辑器，事后补一次要连 adb，很痛）：
                       ① bind.php：资源站分类 → 本地分类的绑定表。缺它采集显示成功、入库 0 条；
                       ② 播放器别名：from=hnm3u8/ffm3u8 没有对应 js，播放页就是一块黑；
                       ③ 分类授权：新建分类要进 group_type + group_popedom，否则前台直接
                          「您没有权限访问此数据，请升级会员」（这条坑最深，权限 JSON 手改易坏）；
                       ④ 模板推广弹窗：site_card_modal.html 原版是「最新域名 + 下载APP + 翻墙」，
                          整份换成隐藏空壳（.bak 留原版，想恢复就换回来）。 */
                + "if [ -d /opt/_mycj/site ]; then\n"
                + "  echo '【7.6/8】站点实用化（采集绑定 / 播放器别名 / 分类授权 / 去推广弹窗）'\n"
                + "  cp -f /opt/_mycj/site/bind.php \"$AP/application/extra/bind.php\" 2>/dev/null\n"
                + "  chmod 666 \"$AP/application/extra/bind.php\" 2>/dev/null\n"
                + "  if [ -s \"$AP/static/player/dplayer.js\" ]; then\n"
                + "    for f in hnm3u8 ffm3u8 gsm3u8 gsyun mdzy; do\n"
                + "      [ -s \"$AP/static/player/$f.js\" ] ||"
                + " cp -f \"$AP/static/player/dplayer.js\" \"$AP/static/player/$f.js\" 2>/dev/null\n"
                + "    done\n"
                + "  fi\n"
                + "  SC=\"$AP/template/default/html/public/site_card_modal.html\"\n"
                + "  if [ -f \"$SC\" ] && [ -s /opt/_mycj/site/site_card_modal.html ]; then\n"
                + "    [ -f \"$SC.bak\" ] || cp -f \"$SC\" \"$SC.bak\" 2>/dev/null\n"
                + "    cp -f /opt/_mycj/site/site_card_modal.html \"$SC\" 2>/dev/null\n"
                + "  fi\n"
                + "  if [ -s /opt/_mycj/site/type-grant.sql ]; then\n"
                + "    mysql -h127.0.0.1 -P3306 -umac -pmac123 maccms10"
                + " < /opt/_mycj/site/type-grant.sql 2>/dev/null && echo '分类授权已同步'\n"
                + "  fi\n"
                /* 首页换成一个纯服务端渲染的简版：原皮肤的手机首页全靠 js 拉 api 再塞卡片，
                       这套 js 在手机 WebView 里跑不动，结果就是「一大片空骨架 + 几块假演示词」。
                       新首页只用 maccms:vod 标签出横滑卡片，无 js 依赖，断网也能看见已有片子。
                       原模板留 index.html.orig，想还原就覆盖回去。 */
                + "  IDX=\"$AP/template/default/html/index/index.html\"\n"
                + "  if [ -f \"$IDX\" ] && [ -s /opt/_mycj/site/index.html ]; then\n"
                + "    [ -f \"$IDX.orig\" ] || cp -f \"$IDX\" \"$IDX.orig\" 2>/dev/null\n"
                + "    cp -f /opt/_mycj/site/index.html \"$IDX\" 2>/dev/null\n"
                + "  fi\n"
                /* 后台「采当天」原来点了等于没点：模板把 page={page}&limit={limit} 原样写进
                   data-href，前端没有替换逻辑，服务端收到 page=%7Bpage%7D 就一条都不采。
                   换成打好补丁的那份（整段去掉这两个参数，窗口 24h → 7 天）。 */
                + "  CV=\"$AP/application/admin/view_new/collect/vod.html\"\n"
                + "  if [ -f \"$CV\" ] && [ -s /opt/_mycj/site/collect_vod.html ]; then\n"
                + "    [ -f \"$CV.bak\" ] || cp -f \"$CV\" \"$CV.bak\" 2>/dev/null\n"
                + "    cp -f /opt/_mycj/site/collect_vod.html \"$CV\" 2>/dev/null"
                + " && echo '后台采集页补丁已铺（采当天 7 天窗口）'\n"
                + "  fi\n"
                /* 前台观感 + 品牌图标：皮肤默认在 body 上挂一张青绿渐变大图，整屏发绿；
                   底部导航选中态是整格绿块。铺一份覆盖样式（只覆盖、不动结构），
                   include.html 里补一行 link（幂等，已有就跳过）；顺手把 favicon / PWA 图标
                   换成自己的，manifest 的主题色也从 #40cc92 改成 #12b981。 */
                + "  UIS=/opt/_mycj/site/ui\n"
                + "  INC=\"$AP/template/default/html/public/include.html\"\n"
                + "  if [ -d \"$UIS\" ]; then\n"
                + "    if [ -s \"$UIS/agentos-ui.css\" ]; then\n"
                + "      cp -f \"$UIS/agentos-ui.css\" \"$AP/template/default/asset/css/agentos-ui.css\" 2>/dev/null\n"
                + "      if [ -f \"$INC\" ] && ! grep -q 'agentos-ui.css' \"$INC\"; then\n"
                + "        [ -f \"$INC.bak\" ] || cp -f \"$INC\" \"$INC.bak\" 2>/dev/null\n"
                + "        printf '%s\\n' '<link rel=\"stylesheet\" href=\"{$maccms.path}template/default/asset/css/agentos-ui.css?v=202612130\">' >> \"$INC\"\n"
                + "        echo '前台覆盖样式已挂进 head'\n"
                + "      fi\n"
                + "    fi\n"
                /* 搜索框热词：皮肤给的是一列竖直滚动的词，22px 视口里上下各露半行，
                   看着像两行字压在一起。铺一段小脚本改成整条位移轮播（js 不跑时 CSS 降级成单条）。 */
                + "    if [ -s \"$UIS/hot-roll.js\" ]; then\n"
                + "      cp -f \"$UIS/hot-roll.js\" \"$AP/template/default/asset/js/agentos-hot.js\" 2>/dev/null\n"
                + "      if [ -f \"$INC\" ] && ! grep -q 'agentos-hot.js' \"$INC\"; then\n"
                + "        [ -f \"$INC.bak\" ] || cp -f \"$INC\" \"$INC.bak\" 2>/dev/null\n"
                + "        printf '%s\\n' '<script src=\"{$maccms.path}template/default/asset/js/agentos-hot.js?v=202612130\"></script>' >> \"$INC\"\n"
                + "        echo '搜索框热词轮播脚本已挂进 head'\n"
                + "      fi\n"
                + "    fi\n"
                /* 详情页的「猜你喜欢」原来由皮肤 js 拉跨类热榜（短剧页里全是动漫），
                   脚本换成按 type_id 拉同类；顺手收掉「评论加载失败」和空的「推荐阅读」块。 */
                + "    if [ -s \"$UIS/rel-render.js\" ]; then\n"
                + "      cp -f \"$UIS/rel-render.js\" \"$AP/template/default/asset/js/agentos-rel.js\" 2>/dev/null\n"
                + "      if [ -f \"$INC\" ] && ! grep -q 'agentos-rel.js' \"$INC\"; then\n"
                + "        [ -f \"$INC.bak\" ] || cp -f \"$INC\" \"$INC.bak\" 2>/dev/null\n"
                + "        printf '%s\\n' '<script src=\"{$maccms.path}template/default/asset/js/agentos-rel.js?v=202612130\"></script>' >> \"$INC\"\n"
                + "        echo '详情页同类推荐脚本已挂进 head'\n"
                + "      fi\n"
                + "    fi\n"
                /* 3.4.50：头部「播放记录」原本 href=javascript:; 点了没反应。铺一段小脚本接管点击，
                   把本地存的播放进度（dplayer 的 macprog:*）列成「继续观看」面板，点条目直接跳那一集，
                   播放器自动续播。 */
                + "    if [ -s \"$UIS/mac-continue.js\" ]; then\n"
                + "      cp -f \"$UIS/mac-continue.js\" \"$AP/template/default/asset/js/mac-continue.js\" 2>/dev/null\n"
                + "      if [ -f \"$INC\" ] && ! grep -q 'mac-continue.js' \"$INC\"; then\n"
                + "        [ -f \"$INC.bak\" ] || cp -f \"$INC\" \"$INC.bak\" 2>/dev/null\n"
                + "        printf '%s\\n' '<script src=\"{$maccms.path}template/default/asset/js/mac-continue.js?v=202612210\"></script>' >> \"$INC\"\n"
                + "        echo '继续观看面板脚本已挂进 head'\n"
                + "      fi\n"
                + "    fi\n"
                + "    [ -s \"$UIS/favicon.ico\" ] && cp -f \"$UIS/favicon.ico\" \"$AP/template/default/asset/img/favicon.ico\" 2>/dev/null\n"                + "    [ -s \"$UIS/ios_fav.png\" ] && cp -f \"$UIS/ios_fav.png\" \"$AP/template/default/asset/img/ios_fav.png\" 2>/dev/null\n"
                + "    if [ -d \"$UIS/pwa\" ]; then\n"
                + "      mkdir -p \"$AP/template/default/asset/img/pwa\" 2>/dev/null\n"
                + "      for f in icon-192.png icon-512.png icon-512-maskable.png; do\n"
                + "        [ -s \"$UIS/pwa/$f\" ] && cp -f \"$UIS/pwa/$f\" \"$AP/template/default/asset/img/pwa/$f\" 2>/dev/null\n"
                + "      done\n"
                + "    fi\n"
                + "    PWAF=\"$AP/application/index/controller/Pwa.php\"\n"
                + "    [ -f \"$PWAF\" ] && sed -i \"s|'theme_color' => '#40cc92'|'theme_color' => '#12b981'|\" \"$PWAF\" 2>/dev/null\n"
                + "    echo '站点图标与主题色已更新'\n"
                + "  fi\n"
                /* 3.4.1：皮肤 logo 其实是 lottie 动画（<img src="…/logo.json">），
                   vendor-lottie.js 被 204 掐掉之后那块就空着；主题配置改成静态 png，
                   同时摘掉 widget 上的 *-pending 类（它等 js 加载完才显形）。
                   海报加原生 loading="lazy"：首页原来一次拉 78 张图、单张回源 1~2s，
                   现在首屏只拉看得见的六张，滚动到底再补。 */
                + "  LOGH=\"$AP/template/default/html/widget/logo.html\"\n"
                + "  if [ -f \"$LOGH\" ]; then\n"
                + "    sed -i 's| mac-logo--head-pending||g; s| mac-logo--foot-pending||g' \"$LOGH\" 2>/dev/null\n"
                + "  fi\n"
                + "  MTH=\"$AP/application/extra/mctheme.php\"\n"
                + "  if [ -f \"$MTH\" ]; then\n"
                + "    sed -i \"s|'bpic' => 'template/default/asset/lottie/logo/logo-black.json'|'bpic' => 'template/default/images/la/logo-mobile-white.png'|\" \"$MTH\" 2>/dev/null\n"
                + "    sed -i \"s|'wpic' => 'template/default/asset/lottie/logo/logo.json'|'wpic' => 'template/default/images/la/logo-mobile-black.png'|\" \"$MTH\" 2>/dev/null\n"
                + "    sed -i \"s|'foot_bpic' => 'template/default/asset/lottie/logo/foot-logo.json'|'foot_bpic' => 'template/default/images/la/logo_white.png'|\" \"$MTH\" 2>/dev/null\n"
                + "    sed -i \"s|'foot_wpic' => 'template/default/asset/lottie/logo/foot-logo.json'|'foot_wpic' => 'template/default/images/la/logo_black.png'|\" \"$MTH\" 2>/dev/null\n"
                + "  fi\n"
                + "  for PIDX in \"$AP/template/default/html/index/index.html\" \"$AP/template/default/html/vod/detail.html\"; do\n"
                + "    [ -f \"$PIDX\" ] || continue\n"
                + "    grep -q 'loading=\"lazy\" decoding=\"async\"' \"$PIDX\" && continue\n"
                + "    sed -i 's|src=\"{$vo.vod_pic}\" loading=\"lazy\"|src=\"{$vo.vod_pic}\"|g' \"$PIDX\" 2>/dev/null\n"
                + "    sed -i 's|src=\"{$vo.vod_pic}\"|src=\"{$vo.vod_pic}\" loading=\"lazy\" decoding=\"async\"|g' \"$PIDX\" 2>/dev/null\n"
                + "  done\n"
                /* 3.4.28：播放页「猜你喜欢」那 6 张卡用的是 {maccms:vod by="rnd"}，落到 SQL 就是
                   ORDER BY RAND()，在 11.8 万行的片库里每次都要整表随机——真机上实测把播放页
                   拖到 8~20 秒（模板换成一个纯文本文件后立刻降到 0.03 秒，逐块删 include 才定位到
                   widget/play_list_con.html）。改成按入库时间倒序：同类最新 6 部，语义没变，代价归零。
                   （真机复测：443 从 8.28s → 0.07s，517 从 20s → 0.44s，253 → 0.94s） */
                + "  PLC=\"$AP/template/default/html/widget/play_list_con.html\"\n"
                + "  if [ -f \"$PLC\" ] && grep -q 'by=\"rnd\"' \"$PLC\"; then\n"
                + "    sed -i 's|by=\"rnd\"|by=\"time\"|g' \"$PLC\" 2>/dev/null\n"
                + "    echo '播放页推荐位已去掉 ORDER BY RAND()（改按入库时间倒序）'\n"
                + "  fi\n"
                /* 3.4.31：采集来的片源里，排在第一位的「光速云」(gsyun) 给的是要网页解析的
                   播放页 https://v.gsuus.com/play/xxxVod，手机端解析不出来，一进播放页就是
                   「视频加载失败」；同片的 gsm3u8 / hnm3u8 才是能直接喂给 hls.js 的
                   index.m3u8。这段前端脚本在「当前地址不是 .m3u8 直链」时自动切到同片的
                   m3u8 源（优先红牛），最多试 3 轮，跳过的 sid 记在 sessionStorage，
                   用户手动切也不会被反复弹回。全库 8.8 万条片默认源都是 gsyun，这一条
                   把「点开就失败」变成「点开就能播」。 */
                + "  PY=\"$AP/template/default/html/vod/play.html\"\n"
                + "  if [ -f \"$PY\" ] && ! grep -q 'autosrc.js' \"$PY\"; then\n"
                + "    mkdir -p \"$AP/static/js\"\n"
                + "    cat > \"$AP/static/js/autosrc.js\" <<'EOAS'\n"
                + "(function(){try{\n"
                + "var pa=window.player_aaaa;if(!pa||!pa.url)return;\n"
                + "var u=String(pa.url).split('?')[0];\n"
                + "if(/[.]m3u8$/i.test(u))return;\n"
                + "var re=new RegExp('/sid/([0-9]+)/');\n"
                + "var cur=(location.pathname.match(re)||[])[1]||'';\n"
                + "var tried=[];try{tried=JSON.parse(sessionStorage.getItem('__autosrc')||'[]')}catch(e){tried=[]}\n"
                + "if(tried.indexOf(cur)<0)tried.push(cur);\n"
                + "try{sessionStorage.setItem('__autosrc',JSON.stringify(tried))}catch(e){}\n"
                + "if(tried.length>3)return;\n"
                + "var tabs=[],as=document.querySelectorAll('a[href*=\"/sid/\"]');\n"
                + "for(var i=0;i<as.length;i++){var h=as[i].getAttribute('href')||'',m=h.match(re);if(!m)continue;\n"
                + "var dup=false;for(var k=0;k<tabs.length;k++)if(tabs[k].sid===m[1])dup=true;if(dup)continue;\n"
                + "tabs.push({sid:m[1],href:h,title:(as[i].getAttribute('title')||as[i].textContent||'').trim()})}\n"
                + "function rk(t){if(t.indexOf('红牛')>=0)return 0;if(/m3u8/i.test(t))return 1;return 2}\n"
                + "tabs.sort(function(a,b){return rk(a.title)-rk(b.title)});\n"
                + "for(var j=0;j<tabs.length;j++){if(tabs[j].sid===cur)continue;\n"
                + "if(tried.indexOf(tabs[j].sid)>=0)continue;location.replace(tabs[j].href);return}\n"
                + "}catch(e){}})();\n"
                + "EOAS\n"
                + "    sed -i 's|</body>|<script src=\"/static/js/autosrc.js?v=202612141\"></script>\\n</body>|' \"$PY\" 2>/dev/null\n"
                + "    echo '播放页自动跳源已装（光速云→m3u8 直链）'\n"
                + "  fi\n"
                /* 3.4.32：自用影视站不需要收钱，也不需要给别人导流。
                   ① 充值/会员弹窗（widget/recharge_modal）会去请求 /api.php/payment/get_config，
                      站点没配支付就永远停在「加载失败，请稍后重试」，还把播放页垫了一层遮罩；
                   ② 友情链接区（public/friendLink）是站外广告位，后台默认带一堆推广域名。
                   两处都在模板层关掉，不动 PHP，播放链路不受影响。 */
                + "  for DAD in vod/play vod/confirm manga/play manga/confirm art/read art/confirm; do\n"
                + "    DAF=\"$AP/template/default/html/$DAD.html\"\n"
                + "    [ -f \"$DAF\" ] || continue\n"
                + "    sed -i 's|{include file=\"widget/recharge_modal\" /}|<!-- de-ad: recharge modal removed -->|g' \"$DAF\" 2>/dev/null\n"
                + "  done\n"
                + "  DAFL=\"$AP/template/default/html/public/friendLink.html\"\n"
                + "  if [ -f \"$DAFL\" ] && ! grep -q 'de-ad' \"$DAFL\"; then\n"
                + "    [ -f \"$DAFL.orig\" ] || cp -f \"$DAFL\" \"$DAFL.orig\" 2>/dev/null\n"
                + "    printf '%s\\n' '{* de-ad: friend links / ads disabled *}' > \"$DAFL\"\n"
                + "    echo '友情链接/推广外链区已关闭'\n"
                + "  fi\n"
                + "  [ -f \"$PY\" ] && sed -i 's|{include file=\"public/friendLink\" }|{* de-ad *}|g' \"$PY\" 2>/dev/null\n"
                /* 3.4.50：播放页控制条下面那条「聊天室 / 输入弹幕」要登录才能发，
                   本地站没有账号体系，点开只会弹「请先登录」。整块社交区关掉：
                   CSS 里 .play-but-social 已 display:none，这里再把 social 配置的
                   enabled/chatEnabled 置 false，省掉没意义的 /api.php 请求。 */
                + "  if [ -f \"$PY\" ]; then\n"
                + "    sed -i 's/\"chatEnabled\":true/\"chatEnabled\":false/g; s/\"enabled\":true,\"chatEnabled\"/\"enabled\":false,\"chatEnabled\"/g' \"$PY\" 2>/dev/null\n"
                + "    sed -i 's/{if condition=\"$play_chatroom_enabled\"}true{else\\/}false{\\/if}/false/' \"$PY\" 2>/dev/null\n"
                + "  fi\n"
                /* 3.4.33：3.4.0 为了少让手机下载重资源，在 nginx 层把详情页播放墙 tagwall 的
                   js/css 和 logo lottie 一起 204 掐掉了。真机上的副作用是详情页那块空白、
                   偶尔还弹「加载失败，请稍后重试」——前端等这些资源到手才继续，拿到空响应就停住。
                   现在只保留「广告位图标样式」那一条 204，其余放开（文件模板自带，不用另拷）。
                   注意：conf 备份只能放 /tmp，放在 sites-enabled 下会被 nginx 当配置加载，
                   报 duplicate upstream php_fpm_k 直接 emerg 起不来（本轮就是这么翻车的）。 */
                + "  NGX=/etc/nginx/sites-enabled/maccms.conf\n"
                + "  if [ -f \"$NGX\" ] && grep -q 'vod-play-tagwall.js' \"$NGX\"; then\n"
                + "    [ -f /tmp/maccms.conf.bak-33 ] || cp -f \"$NGX\" /tmp/maccms.conf.bak-33\n"
                + "    sed -i '\\|asset/js/vendor-lottie.js|d; \\|asset/js/mac-logo-lottie.js|d; \\|asset/js/vod-play-tagwall.js|d; \\|asset/css/vod-play-tagwall.css|d' \"$NGX\" 2>/dev/null\n"
                + "    nginx -s reload 2>/dev/null\n"
                + "    echo '详情页标签墙与 logo 动画资源已放开（只留广告图标样式 204）'\n"
                + "  fi\n"
                /* 3.4.33：底部导航最后一项「会员」是 bottom-nav.js 里硬编码 push 进去的，
                   站点既没有支付也没开登录，点进去只有升级/充值页，对自用站点没意义，去掉。 */
                + "  BNJS=\"$AP/template/default/asset/js/bottom-nav.js\"\n"
                + "  if [ -f \"$BNJS\" ] && grep -q 'role:\"user\"' \"$BNJS\"; then\n"
                + "    [ -f \"$BNJS.bak-33\" ] || cp -f \"$BNJS\" \"$BNJS.bak-33\" 2>/dev/null\n"
                + "    sed -i 's|i\\.push({role:\"user\",href:a,dataLang:\"string_hy\",label:[^}]*icons:y()}),i}|i}|' \"$BNJS\" 2>/dev/null\n"
                + "    grep -q 'role:\"user\"' \"$BNJS\" || echo '底部导航已去掉「会员」tab'\n"
                + "  fi\n"
                + "  rm -rf \"$AP/runtime/temp/\"* \"$AP/runtime/cache/\"* 2>/dev/null\n"
                + "  echo '海报懒加载与静态 logo 已就位'\n"
                /* 详情页「剧情介绍」原来靠前端 js 去拉接口再塞进 span，接口一不通用就永远空白，
                   页面上留着一个空标题。换成服务端直接输出 {$obj.vod_content}，CSS 截 4 行。 */
                + "  DTL=\"$AP/template/default/html/vod/detail.html\"\n"
                + "  if [ -f \"$DTL\" ] && [ -s /opt/_mycj/site/detail.html ]; then\n"
                + "    [ -f \"$DTL.orig\" ] || cp -f \"$DTL\" \"$DTL.orig\" 2>/dev/null\n"
                + "    cp -f /opt/_mycj/site/detail.html \"$DTL\" 2>/dev/null"
                + " && echo '详情页剧情介绍已改服务端渲染'\n"
                + "  fi\n"
                /* 站内搜索的「热门词」默认是模板作者的演示词（变形金刚/火影忍者…），
                       换成自己站里真有的分类，点进去才有结果。 */
                + "  MC=\"$AP/application/extra/maccms.php\"\n"
                + "  if [ -f \"$MC\" ]; then\n"
                + "    sed -i \"s|'search_hot' => '.*'|'search_hot' => '电影,电视剧,综艺,动漫,短剧,纪录片'|\""
                + " \"$MC\" 2>/dev/null && echo '搜索热词已换成站内分类'\n"
                + "  fi\n"
                /* 三份覆盖资源统一抬一次版本号：老站点 include 里已经挂着旧的 ?v=，
                   文件虽然被覆盖了，浏览器还在用缓存，界面看不到变化 */
                + "  if [ -f \"$INC\" ]; then\n"
                + "    sed -i \"s|agentos-ui.css?v=[0-9]*|agentos-ui.css?v=202612210|\" \"$INC\" 2>/dev/null\n"
                + "    sed -i \"s|agentos-hot.js?v=[0-9]*|agentos-hot.js?v=202612143|\" \"$INC\" 2>/dev/null\n"
                + "    sed -i \"s|agentos-rel.js?v=[0-9]*|agentos-rel.js?v=202612143|\" \"$INC\" 2>/dev/null\n"
                + "    sed -i \"s|mac-continue.js?v=[0-9]*|mac-continue.js?v=202612210|\" \"$INC\" 2>/dev/null\n"
                + "  fi\n"
                /* 搜索框里那行「域名: 192.168.0.14」是皮肤 widget 里的 data-permanent-hot，
                   中文「域名:」+ 内网 IP 摆在搜索框里很难看，顺手也把内网地址暴露了。
                   模板里把这个属性清空，js 就只渲染 search_hot 里的真热词。
                   （hot-roll 里那句按文本藏域名项的兜底还留着，双保险） */
                + "  for W in head_search_capsule_mobile.html head_search_capsule_pc.html; do\n"
                + "    WT=\"$AP/template/default/html/widget/$W\"\n"
                + "    if [ -f \"$WT\" ] && [ -s \"/opt/_mycj/site/widget/$W\" ]; then cp -f \"/opt/_mycj/site/widget/$W\" \"$WT\" 2>/dev/null; fi\n"
                + "  done\n"
                + "  SHB=\"$AP/template/default/html/vod/search_hub.html\"\n"
                + "  if [ -f \"$SHB\" ] && [ -s /opt/_mycj/site/vod/search_hub.html ]; then cp -f /opt/_mycj/site/vod/search_hub.html \"$SHB\" 2>/dev/null; fi\n"
                /* 播放器的「预加载 / 缓冲」页默认指向官方联盟 union.maccms.la，点开播放会先载入
                   那个 iframe（推广页，手机上实测会直接跳到色情广告站）。清空，播放器用本地提示 */
                + "  if [ -f \"$MC\" ]; then\n"
                + "    sed -i \"s|'prestrain' => '.*'|'prestrain' => ''|\" \"$MC\" 2>/dev/null\n"
                + "    sed -i \"s|'buffer' => '.*'|'buffer' => ''|\" \"$MC\" 2>/dev/null\n"
                + "  fi\n"
                + "  for PCJ in \"$AP/static/js/playerconfig.js\" \"$AP/static_new/js/playerconfig.js\"; do\n"
                + "    [ -f \"$PCJ\" ] && sed -i \"s|prestrain\\\":\\\"[^\\\"]*\\\"|prestrain\\\":\\\"\\\"|;"
                + " s|buffer\\\":\\\"[^\\\"]*\\\"|buffer\\\":\\\"\\\"|\" \"$PCJ\" 2>/dev/null\n"
                + "  done\n"
                /* playerconfig.js 的引用带 ?t=模板时间戳，文件内容改了但 URL 没变，手机浏览器
                   会一直用缓存里的旧副本（旧的 prestrain 还在，播放照样跳广告站）。抬成固定值 */
                + "  if [ -f \"$AP/application/common/controller/All.php\" ]; then\n"
                + "    cat > /tmp/_asp.sed <<'EOS'\n"
                + "s|playerconfig\\.js?t='\\.\\$this->_tsp\\.'\">|playerconfig.js?t=20261213\">|\n"
                + "EOS\n"
                + "    sed -i -f /tmp/_asp.sed \"$AP/application/common/controller/All.php\" 2>/dev/null\n"
                + "  fi\n"
                + "  echo '播放器官方推广预载页已清空（不再跳广告站）'\n"
                + "  rm -rf \"$AP/runtime/temp/\"* \"$AP/runtime/cache/\"* 2>/dev/null\n"
                + "  echo '【7.6/8】完成（想恢复原推广弹窗：把 site_card_modal.html.bak 覆盖回去）'\n"
                + "fi\n"
                /* 3.4.9：site/* 全取完了才清插件解包目录（见上面插件块里的说明） */
                + "rm -rf /opt/_mycj\n"
                /* 3.4.12：后台登录验证码必须关掉。开着的时候「每天自动采集」登不进去（登录页多一个
                   verify 输入框，脚本拿不到，后台回「验证码错误」），13 个分类全空。开关在
                   application/extra/maccms.php 的 app 段（admin_login_verify），一号机上本来是 0，
                   二号机升上来是 1 —— 装模板时统一按 0 收口，别让新机器踩同一个坑。 */
                + "CFG=$AP/application/extra/maccms.php\n"
                + "if [ -f \"$CFG\" ]; then\n"
                + "  if grep -q \"'admin_login_verify'[[:space:]]*=>[[:space:]]*'1'\" \"$CFG\"; then\n"
                + "    cp -f \"$CFG\" \"$CFG.bak-nocap\" 2>/dev/null\n"
                + "    sed -i \"s/'admin_login_verify'[[:space:]]*=>[[:space:]]*'1'/"
                + "'admin_login_verify' => '0'/\" \"$CFG\"\n"
                + "    echo '后台登录验证码已关（开着的话每天自动采集登录不进去）'\n"
                + "  else\n"
                + "    echo '后台登录验证码本来就是关的'\n"
                + "  fi\n"
                + "fi\n"
                /* 3.4.26：分类页、详情页「猜你喜欢」都是 WHERE vod_status=1 AND type_id=? ORDER BY
                   vod_time_add DESC。官方表只有 (vod_status,vod_time_add) 这个索引，type_id 不在里
                   面，11 万条时要按时间倒序一路扫、凑满 6 条得扫上百行；补一条
                   (vod_status,type_id,vod_time_add) 后直接落到分类再取前几行。重装站点会重建表，
                   索引跟着丢，所以装完这里补一次（已存在就跳过）。 */
                + "if timeout 20 mariadb -h127.0.0.1 -P3306 -umac -pmac123 -N -e"
                + " \"select 1 from information_schema.statistics where table_schema='maccms10'"
                + " and table_name='mac_vod' and index_name='idx_st_type_time' limit 1\""
                + " 2>/dev/null | grep -q 1; then\n"
                + "  echo '列表索引已在（分类/猜你喜欢走索引）'\n"
                + "else\n"
                + "  timeout 240 mariadb -h127.0.0.1 -P3306 -umac -pmac123 -e"
                + " \"ALTER TABLE maccms10.mac_vod ADD INDEX idx_st_type_time"
                + " (vod_status,type_id,vod_time_add)\" 2>/dev/null"
                + " && echo '列表索引已补（分类/猜你喜欢走索引）'"
                + " || echo '列表索引没加上（表还没建时不强求，站点不受影响）'\n"
                + "fi\n"
                + "# 8) 收尾自检：装上了才算成，否则把安装器的页面尾巴打出来让人能查\n"
                + "echo '【8/8】自检'\n"
                + "if [ -s \"$AP/application/data/install/install.lock\" ]; then\n"
                + "  echo 安装完成：$(timeout 30 mariadb -h127.0.0.1 -P3306 -umac -pmac123 -N"
                + " -e \"select count(*) from information_schema.tables where table_schema='maccms10'\") 张表\n"
                /* 插件自检：文件在不在、5 张表齐不齐、钩子登没登。三条全绿才算「装完就能采集」 */
                + "  PJ=$(timeout 20 mariadb -h127.0.0.1 -P3306 -umac -pmac123 -N -e"
                + " \"select count(*) from information_schema.tables where table_schema='maccms10'"
                + " and table_name in ('mac_cj_content','mac_cj_history','mac_cj_node',"
                + "'mac_danmuku_list','mac_replace_log')\")\n"
                + "  if [ -s \"$AP/addons/mycj/Mycj.php\" ] && [ \"$PJ\" = \"5\" ]"
                + " && grep -q \"'mycj'\" \"$AP/application/extra/addons.php\" 2>/dev/null; then\n"
                + "    echo \"采集插件：已装好并启用（v10.7.6，自建表 $PJ/5）\"\n"
                + "  else\n"
                + "    echo \"采集插件没装全：文件=$([ -s \"$AP/addons/mycj/Mycj.php\" ] && echo 在 || echo 缺)\""
                + " \"表=$PJ/5\" \"钩子=$(grep -c \"'mycj'\" \"$AP/application/extra/addons.php\" 2>/dev/null)\"\n"
                + "  fi\n"
                + "  echo '后台入口：http://<本机IP>:8091/admin8.php （admin / admin888）'\n"
                + "else\n"
                + "  echo 安装器没跑完，安装页与启动日志：;"
                + " grep -o '<p class=\"error\">[^<]*' /tmp/mac-step5.html 2>/dev/null | head -n 2;"
                + " tail -n 8 /tmp/maccms-boot.log 2>/dev/null\n"
                + "  exit 1\n"
                + "fi";
    }

    private static String startCmd(String dir, String run, String port) {
        return "{ export PATH=" + SVC_PATH + "; cd '" + dir + "' && exec setsid " + run + " ; }"
                + " </dev/null >/tmp/agentos-svc-" + port + ".log 2>&1 &"
                + " echo $! > /tmp/agentos-svc-" + port + ".pid"
                + "; sleep 2"
                /* $! 不一定就是最后那个进程：setsid 会另起会话，Gitea 这类程序自己还会 re-exec，
                   pid 文件写完就过期，详情页自检于是报「有人听，但不是登记的进程」。
                   这里 pid 已死就按「命令行里带这个端口」重找一个（跳开自己这条 shell） */
                + "; kp=$(cat /tmp/agentos-svc-" + port + ".pid 2>/dev/null)"
                + "; if [ -z \"$kp\" ] || ! kill -0 $kp 2>/dev/null; then"
                + " for d in /proc/[0-9]*; do i=${d#/proc/}; [ \"$i\" = \"$$\" ] && continue;"
                + " t=$(tr '\\0' ' ' < $d/cmdline 2>/dev/null);"
                + " case \"$t\" in \"\") continue;; esac;"
                + " case \"$t\" in *create_connection*) continue;; esac;"
                + " case \"$t\" in *" + port + "*) echo $i > /tmp/agentos-svc-" + port + ".pid; break;; esac; done; fi"
                /* 3.5.158：nginx 这类命令行不带端口的常驻进程，setsid 包装退出后按 cwd 落在服务目录找回真正的 master */
                + "; kp=$(cat /tmp/agentos-svc-" + port + ".pid 2>/dev/null)"
                + "; if [ -z \"$kp\" ] || ! kill -0 $kp 2>/dev/null; then"
                + " for d in /proc/[0-9]*; do i=${d#/proc/}; [ \"$i\" = \"$$\" ] && continue;"
                + " t=$(tr '\\0' ' ' < $d/cmdline 2>/dev/null);"
                + " case \"$t\" in \"\") continue;; esac;"
                + " case \"$t\" in *create_connection*) continue;; esac;"
                + " w=$(readlink $d/cwd 2>/dev/null);"
                + " case \"$w\" in *\"/rootfs" + dir + "\") echo $i > /tmp/agentos-svc-" + port + ".pid; break;; esac; done; fi"
                + "; sleep 1"
                /* 裸 base 没有 python3，探端口只能看进程活没活：程序自己会退（端口被占/缺库），
                   kill -0 立刻就能看出来，比等超时实在 */
                + "; if kill -0 $(cat /tmp/agentos-svc-" + port + ".pid 2>/dev/null) 2>/dev/null;"
                + " then echo 已经跑起来了：端口 " + port + ";"
                + " else echo 没起来，日志 /tmp/agentos-svc-" + port + ".log 最后几行：;"
                + " tail -n 8 /tmp/agentos-svc-" + port + ".log; fi";
    }

    /** 服务商店分类顺序；{@link #catOf(String)} 必须都落在这里的某一项里 */
    static final String[] CATS = {"文件同步", "影音下载", "开发网站", "网络安全", "备忘提醒", "监控运维"};

    /** 独立后台入口路径：没有独立后台（或本身就是一个管理界面）返回空串 */
    static String adminPathOf(String key) {
        if (key == null) return "";
        switch (key) {
            case "openlist": return "/@manage";
            case "filebrowser": return "/settings";
            case "gitea": return "/-/admin";
            case "maccms": return "/admin8.php";
            case "vaultwarden": return "/admin";
            case "sftpgo": return "/web/admin";
            case "baikal": return "/admin/";
            case "statping": return "/dashboard";
            case "cloudreve": return "/admin";
            case "gokapi": return "/admin";
            case "linkace": return "/dashboard";
            case "shaarli": return "/admin";
            case "dokuwiki": return "/doku.php?id=start&do=admin";
            case "picoshare": return "/login";
            case "pocketbase": return "/_/";
            case "wallabag": return "/settings";
            case "calibreweb": return "/admin/view";
            case "owncast": return "/admin";
            case "mediamtx": return "/";
            default: return "";
        }
    }

    /** 3.5.86：给每个模板归一个用途分类，商店里能按类筛，不用在二十多个卡片里翻 */
    static String catOf(String key) {
        if (key == null) return "其他";
        switch (key) {
            case "openlist":
            case "filebrowser":
            case "syncthing":
            case "dufs":
            case "picoshare":
            case "sftpgo":
            case "cloudreve":
            case "gokapi":
            case "microbin":
            case "miniserve":
            case "rclone":
            case "pairdrop":
                return "文件同步";
            case "maccms":
            case "aria2":
            case "navidrome":
            case "qbittorrent":
            case "gopeed":
            case "jellyfin":
            case "owncast":
            case "mediamtx":
                return "影音下载";
            case "gitea":
            case "caddy":
            case "adminer":
            case "ittools":
            case "mailpit":
            case "cyberchef":
            case "pocketbase":
            case "bentopdf":
            case "shlink":
            case "searxng":
                return "开发网站";
            case "adguardhome":
            case "frp":
            case "mihomo":
            case "vaultwarden":
            case "ddnsgo":
            case "sshwifty":
            case "rustdesk":
                return "网络安全";
            case "memos":
            case "shiori":
            case "readeck":
            case "radicale":
            case "gotify":
            case "ntfy":
            case "privatebin":
            case "dokuwiki":
            case "freshrss":
            case "vikunja":
            case "kanboard":
            case "homebox":
            case "baikal":
            case "shaarli":
            case "linkstack":
            case "silverbullet":
            case "grocy":
            case "linkace":
            case "rssbridge":
            case "tiddlywiki":
            case "wakapi":
            case "wallabag":
            case "calibreweb":
            case "drawio":
                return "备忘提醒";
            case "restic":
            case "gatus":
            case "phpsysinfo":
            case "glance":
            case "netdata":
            case "glances":
            case "librespeed":
            case "beszel":
            case "statping":
            case "nodered":
            case "goatcounter":
            case "ttyd":
            case "olivetin":
            case "uptimekuma":
            case "kopia":
            case "go2rtc":
                return "监控运维";
            default:
                return "其他";
        }
    }

    /** 3.5.86：审核后挑出的「装上就能明显省事」的一档，在商店卡片上标 ★ 推荐 */
    static boolean recommended(String key) {
        if (key == null) return false;
        switch (key) {
            case "openlist":
            case "syncthing":
            case "maccms":
            case "memos":
            case "adminer":
            case "ittools":
            case "privatebin":
            case "phpsysinfo":
            case "dokuwiki":
            case "glance":
            case "picoshare":
            case "freshrss":
            case "vikunja":
            case "sftpgo":
            case "beszel":
            case "kanboard":
            case "homebox":
            case "baikal":
            case "shaarli":
            case "statping":
            case "cloudreve":
            case "gokapi":
            case "linkstack":
            case "silverbullet":
            case "grocy":
            case "linkace":
            case "netdata":
            case "microbin":
            case "rssbridge":
            case "tiddlywiki":
            case "nodered":
            case "goatcounter":
            case "ttyd":
            case "cyberchef":
            case "pocketbase":
            case "ddnsgo":
            case "olivetin":
            case "gopeed":
            case "bentopdf":
            case "sshwifty":
            case "uptimekuma":
            case "rclone":
            case "kopia":
            case "wakapi":
            case "wallabag":
            case "go2rtc":
            case "shlink":
            case "calibreweb":
            case "searxng":
            case "pairdrop":
            case "drawio":
            case "rustdesk":
            case "jellyfin":
            case "owncast":
            case "mediamtx":
                return true;
            default:
                return false;
        }
    }

    private static volatile List<Tpl> ALL_CACHE;

    /** 3.5.132：模板字段全是只读配置，构建一次后缓存复用；避免每次进商店/点模板都重现拼 77 条大字符串 */
    static List<Tpl> all() {
        List<Tpl> c = ALL_CACHE;
        if (c != null) return c;
        synchronized (Templates.class) {
            c = ALL_CACHE;
            if (c != null) return c;
            c = java.util.Collections.unmodifiableList(buildAll());
            ALL_CACHE = c;
            return c;
        }
    }

    private static List<Tpl> buildAll() {
        List<Tpl> out = new ArrayList<>();

        out.add(new Tpl(
                "openlist",
                "OpenList 网盘",
                "5244",
                "/opt/openlist",
                "网页版网盘：把手机里的目录、阿里云盘、OneDrive 挂到同一个页面里浏览和分享"
                        + "（管理员 admin，首次装完自动初始化并设随机强密码，详情页可看可复制）",
                new String[]{
                        /* 3.4.60-d：Gitee 附件首选，GitHub 镜像兜底 */
                        "https://gitee.com/smalleryuan/debian-app/releases/download/tpl/openlist-linux-arm64.tar.gz",
                        "https://ghfast.top/https://github.com/OpenListTeam/OpenList/releases/download/v4.2.10/openlist-linux-arm64.tar.gz",
                        "https://gh-proxy.com/https://github.com/OpenListTeam/OpenList/releases/download/v4.2.10/openlist-linux-arm64.tar.gz",
                        "https://github.com/OpenListTeam/OpenList/releases/download/v4.2.10/openlist-linux-arm64.tar.gz"
                },
                "/opt/openlist/openlist.tar.gz",
                "cd /opt/openlist"
                        + " && tar xzf openlist.tar.gz"
                        /* 0.76.0：压缩包留着当缓存，重装时下载器看到本地这份已经是完整的就不重下 */
                        + " && chmod +x openlist"
                        + " && mkdir -p data"
                        + " && ./openlist version 2>&1 | head -n 3",
                "",
                startCmd("/opt/openlist", "./openlist server --data /opt/openlist/data", "5244"),
                "/opt/openlist/data/config.json",
                ""));

        out.add(new Tpl(
                "filebrowser",
                "FileBrowser 文件管理",
                "8080",
                "/opt/filebrowser",
                "网页版文件管理器：在电脑浏览器里翻 rootfs 的目录、上传下载、改名，也能当简易网盘"
                        + "（账号 admin，密码装的时候随机生成，详情页可看可复制）",
                preferGitee("linux-arm64-filebrowser.tar.gz",
                        "https://github.com/filebrowser/filebrowser/releases/download/v2.42.2/linux-arm64-filebrowser.tar.gz"),
                "/opt/filebrowser/fb.tar.gz",
                "cd /opt/filebrowser"
                        + " && tar xzf fb.tar.gz"
                        /* 0.76.0：包留着当缓存，重装不重下 */
                        + " && chmod +x filebrowser"
                        + " && ./filebrowser version"
                        /* 3.4.91：新装生成 16 位随机管理员密码；重装已有 fb.db 则保留原密码 */
                        + " && if [ ! -s fb.db ]; then P=$(od -An -N8 -tx1 /dev/urandom | tr -d ' \\n');"
                        + " printf '%s' \"$P\" > .admin-pwd;"
                        + " ./filebrowser -d /opt/filebrowser/fb.db config init -a 0.0.0.0 -p 8080 >/dev/null"
                        + " && ./filebrowser -d /opt/filebrowser/fb.db users add admin \"$P\" --perm.admin >/dev/null; fi"
                        + " && test -s fb.db",
                "",
                /* 默认建 admin 用户，初始密码在日志第一行（安装完详情页「看日志」就能抄） */
                startCmd("/opt/filebrowser",
                        "./filebrowser -d /opt/filebrowser/fb.db -r /root -a 0.0.0.0 -p 8080", "8080"),
                /* 配置文件是 Bolt 数据库（二进制），不给文本编辑器碰，所以这里留空 */
                "",
                ""));

        out.add(new Tpl(
                "syncthing",
                "Syncthing 同步盘",
                "8384",
                "/opt/syncthing",
                "手机和电脑互相同步目录，不经过任何云：两边填同一个设备 ID 就能对传"
                        + "（管理页 admin，密码自动生成随机强密码，详情页可看可复制）",
                new String[0],
                "",
                "syncthing --version 2>&1 | head -n 2",
                /* Debian 源里有 syncthing，走 apt 最稳（不用管架构和依赖） */
                "syncthing",
                startCmd("/opt/syncthing",
                        "syncthing --home=/opt/syncthing --gui-address=0.0.0.0:8384 --no-browser",
                        "8384"),
                "/opt/syncthing/config.xml",
                ""));

        out.add(new Tpl(
                "gitea",
                "Gitea 私有 Git",
                "3000",
                "/opt/gitea",
                "自己的一台 Git 服务器：网页建仓库、看提交、发 Issue，数据全在手机上"
                        + "（管理员用户名 agentos，密码装的时候你自己定，服务详情页也能看和改）",
                preferGitee("gitea-1.24.2-linux-arm64.gz",
                        "https://github.com/go-gitea/gitea/releases/download/v1.24.2/gitea-1.24.2-linux-arm64"),
                "/opt/gitea/gitea.bin.gz",
                giteaAfter(),
                /* gitea 要调 git 命令，裸 base 里没有 */
                "git",
                /* Gitea 1.21+ 起检测到自己以 root 跑就直接 Fatal 退出（真机日志原文：
                   Gitea is not supposed to be run as root）。guest 里所有进程都是 root，
                   也不能切用户，只能用官方给的这个环境变量显式跳过这道检查。 */
                startCmd("/opt/gitea",
                        "env GITEA_WORK_DIR=/opt/gitea GITEA_CUSTOM=/opt/gitea/custom"
                                + " GITEA_I_AM_BEING_UNSAFE_RUNNING_AS_ROOT=true"
                                + " ./gitea web --port 3000"
                                + " --custom-path /opt/gitea/custom --config /opt/gitea/custom/conf/app.ini",
                        "3000"),
                "/opt/gitea/custom/conf/app.ini",
                ""));

        out.add(new Tpl(
                "maccms",
                "苹果CMS 影视站",
                "8091",
                "/opt/maccms10",
                "手机上的影视站（苹果CMS v10 官方最新版）：装完就有前台首页和一套后台，"
                        + "采集插件（萌芽 Pro v10.7.6）已经随包装好并启用，后台进去挑个资源站点一次「采集数据」就能出片。"
                        + "后台 http://<本机IP>:8091/admin8.php，"
                        + "账号 admin / admin888（进去第一件事先改密码）",
                preferGitee("maccms-v2026.1000.4059.zip",
                        "https://github.com/magicblack/maccms10/archive/refs/tags/v2026.1000.4059.zip"),
                "/opt/maccms.zip",
                maccmsAfter(),
                /* 3.2.2：nginx / php-fpm / MariaDB 不能指望「guest 里预装」——真机上换一台新机器
                   （二号机 V1986A）装模板就栽在这：/etc/nginx/nginx.conf 不存在、mariadbd 找不到。
                   一套 LAMP 交给 apt 装齐，装完再写配置。
                   3.2.2-h：MariaDB 只装 server-core，不装 mariadb-server 整包——整包的 preinst 会调
                   systemctl/invoke-rc.d 去停已有实例，guest 里没有 init 时它拿到的退出码既不是 0
                   也不是它认的 100，于是「There is a MariaDB server running, but we failed to stop it」
                   直接 exit 1，dpkg 报 error code (1)（二号机真机日志原文如此）。
                   我们自己用 start-all.sh 拉 mariadbd，根本不需要它的服务脚本；数据目录改由
                   maccmsAfter 里的 mariadb-install-db 初始化。 */
                "unzip curl nginx php8.2-fpm php8.2-mysql php8.2-mbstring php8.2-curl"
                        + " php8.2-xml php8.2-gd php8.2-zip mariadb-server-core mariadb-client",
                startCmd("/opt/maccms10", "sh /opt/maccms10/start-all.sh", "8091"),
                /* 详情页「改配置」：数据库连接（库名/账号/前缀）都在这里 */
                "/opt/maccms10/application/database.php",
                "",
                "",
                /* 采集插件整包随 APK 带，装完不用联网再拉一次（官方在线升级在手机里常失败） */
                "tpl/mycj-10.7.6.zip",
                "/opt/mycj.zip"));

        out.add(new Tpl(
                "aria2",
                "aria2 下载机 + AriaNg",
                "6800",
                "/opt/ariang",
                "手机当下载机：HTTP / BT / 磁力都能挂；6800 是 AriaNg 网页，详情页那颗「打开 AriaNg」已经把 RPC 地址和密钥带上了，点开就能加任务（密钥装的时候自己生成，也能在详情页看和复制）",
                preferGitee("AriaNg-1.3.8.zip",
                        "https://github.com/mayswind/AriaNg/releases/download/1.3.8/AriaNg-1.3.8.zip"),
                "/opt/ariang/AriaNg.zip",
                "cd /opt/ariang"
                        + " && unzip -o AriaNg.zip >/dev/null 2>&1"
                        /* 0.76.0：zip 留着当缓存，重装不重下 */
                        /* AriaNg 是纯前端页面，得有东西把它发出去；rootfs 里没有 nginx/busybox httpd，
                           用 python3 起一个最省的静态服务（不碰 getfqdn，那个在精简 rootfs 上会崩）。
                           base 里其实没预装 python3，所以 apt 那边一起装上，PATH 也显式给全——
                           自启时是 setsid 起的裸 sh，PATH 跟登录 shell 不一样。 */
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/ariang'"
                        + " 'mkdir -p /root/Downloads'"
                        + " 'pkill -9 -f SimpleHTTPRequestHandler 2>/dev/null'"
                        + " 'sleep 1'"
                        + " 'python3 -c \"import socketserver,http.server;socketserver.TCPServer.allow_reuse_address=True;socketserver.TCPServer((\\\"0.0.0.0\\\",6800),http.server.SimpleHTTPRequestHandler).serve_forever()\" &'"
                        /* 这里必须是 exec 一把梭，不能套 while 循环重拉：这套运行时的 exec 只在
                           「被启动的那个进程」上生效，serve.sh 里 fork 出来的子进程再 exec 会拿到
                           EACCES（真机日志：aria2c: Permission denied / Bad system call），
                           循环重拉只会把日志刷满。
                           另外 /root/Downloads 得自己建——base rootfs 里没这个目录。 */
                        + " 'exec aria2c --enable-rpc --rpc-listen-all=true --rpc-allow-origin-all"
                        + " --rpc-listen-port=6801 --rpc-secret=__RPC_SECRET__ --dir=/root/Downloads"
                        + " --continue=true --max-connection-per-server=8'"
                        + " > serve.sh"
                        /* 3.4.98：RPC 密钥用 16 位随机强密钥（安全体检要求 ≥12 位），老装的 10 位由自动加固升级 */
                        + " && RPC=\"$(head -c 96 /dev/urandom | tr -dc A-Za-z0-9 | head -c 16)\""
                        + " && printf '%s' \"$RPC\" > .rpc-secret"
                        + " && sed -i \"s/__RPC_SECRET__/$RPC/\" serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && ls index.html",
                "aria2 unzip python3",
                startCmd("/opt/ariang", "./serve.sh", "6800"),
                "/opt/ariang/serve.sh",
                "",
                /* 6801 是 RPC，跟着 6800 一起占；装之前两个都要查，不然 RPC 会静默绑不上 */
                "6801"));

        out.add(new Tpl(
                "dufs",
                "dufs 文件服务（WebDAV）",
                "5050",
                "/opt/dufs",
                "手机目录变成网页 + WebDAV：电脑浏览器直接翻 /root 里的文件、上传下载，电脑的 WebDAV 客户端"
                        + "（RaiDrive、Windows 映射网络驱动器 http://<本机IP>:5050）也能直接挂载"
                        + "（账号 admin，密码装的时候随机生成，服务详情页可看可复制）",
                proxyFirst("https://github.com/sigoden/dufs/releases/download/v0.48.0/dufs-v0.48.0-aarch64-unknown-linux-musl.tar.gz"),
                "/opt/dufs/dufs.tar.gz",
                "cd /opt/dufs"
                        + " && tar xzf dufs.tar.gz"
                        /* 0.76.0：包留着当缓存，重装不重下 */
                        + " && chmod +x dufs"
                        + " && timeout 10 ./dufs -V"
                        + " && if [ ! -s .dufs-pwd ]; then head -c 64 /dev/urandom | tr -dc A-Za-z0-9 | head -c 10 > .dufs-pwd; fi"
                        + " && PWDV=$(cat .dufs-pwd)"
                        + " && printf '%s\\n' '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/dufs'"
                        /* 3.5.106：不能绑 0.0.0.0——dufs 0.48 绑通配地址会先 getifaddrs 枚举网卡，
                           Android 11+ 的 guest 进程被系统拒绝（EACCES），报 Failed to get local interface addresses。
                           改读 App 每次执行前写好的 /tmp/agentos-lan-ip 绑具体局域网 IP；旧安装由 App 升级迁移。 */
                        + " 'IP=$(cat /tmp/agentos-lan-ip 2>/dev/null)'"
                        + " 'if [ -z \"$IP\" ]; then IP=__LAN_IP__; fi'"
                        + " 'if [ \"$IP\" = \"127.0.0.1\" ]; then BIND=127.0.0.1; else BIND=127.0.0.1,$IP; fi'"
                        + " \"exec ./dufs --allow-all --auth admin:$PWDV@/:rw -b \\$BIND -p 5050 /root\""
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && grep -q admin serve.sh",
                "",
                startCmd("/opt/dufs", "./serve.sh", "5050"),
                "/opt/dufs/serve.sh",
                /* 3.5.88：换 v0.48.0 重新上架试试；同时把 -b 拆成 -b 0.0.0.0 -p 5050、给 auth 补 :rw。
                   旧版 0.43/0.41 musl 在一号机上「Listening 打印了但 TCP refused」，先看新版是否还复现。 */
                ""));

        out.add(new Tpl(
                "adguardhome",
                "AdGuard Home 广告过滤",
                "5060",
                "/opt/adguardhome",
                "家里的电视/手机把 DNS 指到这台手机，广告域名在源头就被拦掉，网页上还能看拦截统计"
                        + "（管理页 http://<本机IP>:5060，账号 admin，密码装的时候随机生成，详情页可查；"
                        + "DNS 端口 6053——安卓不让绑 53，客户端要手动填 <本机IP>:6053）",
                preferGitee("AdGuardHome_linux_arm64.tar.gz",
                        "https://github.com/AdguardTeam/AdGuardHome/releases/download/v1.0.2/AdGuardHome_linux_arm64.tar.gz"),
                "/opt/adguardhome/aghome.tar.gz",
                "cd /opt/adguardhome"
                        + " && tar xzf aghome.tar.gz"
                        /* 官方包内是 AdGuardHome/AdGuardHome 一层目录，目录名和二进制同名，
                           直接 mv 会把二进制挪进目录里（一号机实测报 Is a directory）。
                           先挪成临时名，删掉目录再改回来。 */
                        + " && mv AdGuardHome/AdGuardHome ./aghome.bin"
                        + " && rm -rf AdGuardHome"
                        + " && mv aghome.bin AdGuardHome"
                        + " && chmod +x AdGuardHome"
                        + " && mkdir -p data"
                        + " && ./AdGuardHome --version"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/adguardhome'"
                        + " 'mkdir -p data'"
                        + " 'exec ./AdGuardHome --no-check-update --no-permcheck -c /opt/adguardhome/AdGuardHome.yaml -w data'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh init.sh"
                        + " && grep -q '0.0.0.0:5060' AdGuardHome.yaml"
                        + " && grep -q 'password:' AdGuardHome.yaml",
                "curl python3",
                startCmd("/opt/adguardhome", "./serve.sh", "5060"),
                "/opt/adguardhome/AdGuardHome.yaml",
                "",
                "6053",
                "tpl/adguard-init.sh",
                "/opt/adguardhome/init.sh"));

        out.add(new Tpl(
                "memos",
                "Memos 轻量笔记",
                "5230",
                "/opt/memos",
                "打开网页随手记：碎片想法、待办、链接，支持 Markdown 和贴图，数据全存在手机里"
                        + "（http://<本机IP>:5230，管理员 admin，密码装完后自动随机生成，详情页可看可复制）",
                preferGitee("memos-26.11.3-arm64.tar.gz",
                        "https://github.com/usememos/memos/releases/download/26.11.3/memos_26.11.3_linux_arm64.tar.gz"),
                "/opt/memos/memos.tar.gz",
                "cd /opt/memos"
                        + " && tar xzf memos.tar.gz"
                        + " && chmod +x memos"
                        + " && ./memos --version"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/memos'"
                        + " 'mkdir -p data'"
                        + " 'exec ./memos --port 5230 --data /opt/memos/data'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh",
                "",
                startCmd("/opt/memos", "./serve.sh", "5230"),
                "/opt/memos/serve.sh",
                ""));

        out.add(new Tpl(
                "frp",
                "frp 内网穿透",
                "7400",
                "/opt/frp",
                "把这台手机上的服务映射到有公网 IP 的服务器；7400 是它自己的状态页（要先填服务器地址才能连）",
                preferGitee("frp_0.62.1_linux_arm64.tar.gz.b64",
                        "https://github.com/fatedier/frp/releases/download/v0.62.1/frp_0.62.1_linux_arm64.tar.gz"),
                "/opt/frp/frp.tar.gz.b64",
                "cd /opt/frp"
                /* 3.4.60-d：Gitee 附件是 base64 版（frpc 二进制特征被 Gitee 恶意文件扫描误杀，
                   明文 tar.gz 传不上去）；GitHub 兜底源下的仍是原始 tar.gz。落地的文件先看
                   头两个字节：已是 gzip（1f 8b）就直接当 tar.gz 用，否则 base64 解码。 */
                        + " && if head -c 2 frp.tar.gz.b64 | od -An -tx1 | grep -q '1f 8b';"
                        + " then cp -f frp.tar.gz.b64 frp.tar.gz;"
                        + " else base64 -d frp.tar.gz.b64 > frp.tar.gz; fi"
                        + " && gzip -t frp.tar.gz"
                        + " && tar xzf frp.tar.gz"
                        + " && mv -f frp_0.62.1_linux_arm64/frpc ."
                        + " && mv -f frp_0.62.1_linux_arm64/frps ."
                        + " && rm -rf frp_0.62.1_linux_arm64"
                        + " && chmod +x frpc frps"
                        + " && printf '%s\\n'"
                        + " 'serverAddr = \"__FRP_ADDR__\"'"
                        + " 'serverPort = 7000'"
                        + " 'auth.method = \"token\"'"
                        + " 'auth.token = \"__FRP_TOKEN__\"'"
                        + " 'webServer.addr = \"0.0.0.0\"'"
                        + " 'webServer.port = 7400'"
                        + " 'webServer.user = \"admin\"'"
                        + " 'webServer.password = \"admin\"'"
                        + " '[[proxies]]'"
                        + " 'name = \"web\"'"
                        + " 'type = \"tcp\"'"
                        + " 'localIP = \"127.0.0.1\"'"
                        + " 'localPort = 8080'"
                        + " 'remotePort = 16080'"
                        + " > frpc.toml"
                        + " && ./frpc -v",
                "",
                startCmd("/opt/frp", "./frpc -c /opt/frp/frpc.toml", "7400"),
                "/opt/frp/frpc.toml",
                ""));

        out.add(new Tpl(
                "mihomo",
                "代理加速（Clash 内核）",
                "7890",
                "/opt/mihomo",
                "给手机上的 Debian 环境开一条代理通道：apt / curl / git 走 7890 出去，Google、GitHub "
                        + "这些直连卡死的站点就能正常下载。7890 是代理口，9090 是网页控制台"
                        + "（http://<本机IP>:9090/ui，选节点、看延迟都在网页上点）。"
                        + "装的时候要填一个机场订阅链接（Clash 格式）",
                preferGitee("mihomo-v1.19.35-linux-arm64-ui.tar.gz",
                        "https://github.com/MetaCubeX/mihomo/releases/download/v1.19.35/mihomo-linux-arm64-v1.19.35.gz"),
                "/opt/mihomo/mihomo.pkg",
                "cd /opt/mihomo"
                /* Gitee 附件是我们自己打的 tar.gz（mihomo 二进制 + metacubexd 网页台 ui/）；
                   GitHub 兜底源下的是官方单文件 .gz（解出来就一个二进制）。先看包里有没有 ui/：
                   有就整包解开，没有就当单文件 gz 解出二进制，再从镜像拉一份网页台补上。 */
                        + " && if tar tzf mihomo.pkg 2>/dev/null | grep -q '^ui/';"
                        + " then tar xzf mihomo.pkg;"
                        + " else gzip -dc mihomo.pkg > mihomo && chmod +x mihomo"
                        + " && curl -sL --max-time 120 -o ui.tgz"
                        + " https://ghfast.top/https://github.com/MetaCubeX/metacubexd/releases/latest/download/compressed-dist.tgz"
                        + " && mkdir -p ui && tar xzf ui.tgz -C ui; fi"
                        + " && chmod +x mihomo"
                        + " && ./mihomo -v | head -n 1"
                        + " && printf '%s\\n'"
                        + " 'mixed-port: 7890'"
                        + " 'allow-lan: true'"
                        + " 'bind-address: \"*\"'"
                        + " 'mode: rule'"
                        + " 'log-level: info'"
                        + " 'external-controller: 0.0.0.0:9090'"
                        + " 'secret: \"__MIHOMO_SECRET__\"'"
                        + " 'external-ui: ui'"
                        + " 'profile:'"
                        + " '  store-selected: true'"
                        + " 'proxy-providers:'"
                        + " '  sub:'"
                        + " '    type: http'"
                        + " '    url: \"__SUB_URL__\"   # AGENTOS-SUB'"
                        + " '    interval: 86400'"
                        + " '    path: ./providers/sub.yaml'"
                        + " '    health-check:'"
                        + " '      enable: true'"
                        + " '      url: \"https://www.gstatic.com/generate_204\"'"
                        + " '      interval: 600'"
                        + " 'proxy-groups:'"
                        + " '  - name: PROXY'"
                        + " '    type: select'"
                        + " '    use: [sub]'"
                        + " '  - name: AUTO'"
                        + " '    type: url-test'"
                        + " '    use: [sub]'"
                        + " '    url: \"https://www.gstatic.com/generate_204\"'"
                        + " '    interval: 600'"
                        + " 'rules:'"
                        + " '  - IP-CIDR,192.168.0.0/16,DIRECT'"
                        + " '  - IP-CIDR,10.0.0.0/8,DIRECT'"
                        + " '  - IP-CIDR,172.16.0.0/12,DIRECT'"
                        + " '  - IP-CIDR,127.0.0.0/8,DIRECT'"
                        + " '  - MATCH,PROXY'"
                        + " > config.yaml.new"
                        + " && { [ -s config.yaml ] && cp config.yaml config.yaml.bak || true; }"
                        + " && mv -f config.yaml.new config.yaml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/mihomo'"
                        + " 'mkdir -p providers'"
                        + " 'exec ./mihomo -d /opt/mihomo -f /opt/mihomo/config.yaml'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && grep -q AGENTOS-SUB config.yaml",
                "curl unzip",
                startCmd("/opt/mihomo", "./serve.sh", "7890"),
                "/opt/mihomo/config.yaml",
                "",
                "9090"));

        out.add(new Tpl(
                "navidrome",
                "Navidrome 音乐库",
                "4533",
                "/opt/navidrome",
                "把手机里存的音乐变成网页音乐库：电脑、手机浏览器打开就能按专辑/歌手/歌单播放，"
                        + "也能接音流、Symfonium 等 Subsonic 客户端。把歌放进 /opt/navidrome/music，"
                        + "管理员账号 admin、密码装完后自动随机生成，详情页可看可复制（http://<本机IP>:4533）",
                preferGitee("navidrome-0.65.0-linux-arm64.tar.gz",
                        "https://github.com/navidrome/navidrome/releases/download/v0.65.0/navidrome_0.65.0_linux_arm64.tar.gz"),
                "/opt/navidrome/navidrome.pkg",
                "cd /opt/navidrome"
                        + " && tar xzf navidrome.pkg"
                        + " && chmod +x navidrome"
                        + " && mkdir -p data music"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/navidrome'"
                        + " 'export ND_ADDRESS=0.0.0.0'"
                        + " 'export ND_PORT=4533'"
                        + " 'export ND_DATAFOLDER=/opt/navidrome/data'"
                        + " 'export ND_MUSICFOLDER=/opt/navidrome/music'"
                        + " 'export ND_LOGLEVEL=info'"
                        + " 'exec ./navidrome'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -x navidrome",
                "",
                startCmd("/opt/navidrome", "./serve.sh", "4533"),
                "/opt/navidrome/serve.sh",
                ""));

        out.add(new Tpl(
                "gotify",
                "Gotify 消息推送",
                "5255",
                "/opt/gotify",
                "自己的消息推送服务器：在网页里建一个应用拿到 token，脚本或别的服务 POST 一条就能把通知推到手机"
                        + "（http://<本机IP>:5255，账号 admin，密码装的时候随机生成，详情页可看可复制）。"
                        + "适合让定时任务、采集脚本把结果推过来",
                preferGitee("gotify-3.2.0-linux-arm64.zip",
                        "https://github.com/gotify/server/releases/download/v3.2.0/gotify-linux-arm64.zip"),
                "/opt/gotify/gotify.pkg",
                "cd /opt/gotify"
                        + " && unzip -o gotify.pkg >/dev/null"
                        + " && mv -f gotify-linux-arm64 gotify"
                        + " && chmod +x gotify"
                        + " && mkdir -p data"
                        /* 3.4.91：新装生成随机管理员密码；老库已有则保留原密码（由 App 自动迁移） */
                        + " && if [ ! -s data/gotify.db ] && [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && P=$(cat .admin-pwd 2>/dev/null || true); [ -n \"$P\" ] || P=admin"
                        /* gotify 3.2 真机实测：工作目录里的 config.yml 没被读（照样绑 :80 报 permission denied），
                           改成用它的 GOTIFY_* 环境变量（和官方 Docker 镜像同一套），端口/账号直接写在 serve.sh 里。 */
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/gotify'"
                        + " 'export GOTIFY_SERVER_PORT=5255'"
                        + " 'export GOTIFY_SERVER_LISTENADDR=0.0.0.0'"
                        + " 'export GOTIFY_DATABASE_DIALECT=sqlite3'"
                        + " 'export GOTIFY_DATABASE_CONNECTION=data/gotify.db'"
                        + " 'export GOTIFY_DEFAULTUSER_NAME=admin'"
                        + " 'export GOTIFY_DEFAULTUSER_PASS=__PWD__'"
                        + " 'exec ./gotify'"
                        + " > serve.sh"
                        + " && sed -i \"s/__PWD__/$P/\" serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && grep -q GOTIFY_SERVER_PORT serve.sh"
                        + " && test -x gotify",
                "unzip",
                startCmd("/opt/gotify", "./serve.sh", "5255"),
                "/opt/gotify/serve.sh",
                ""));

        out.add(new Tpl(
                "qbittorrent",
                "qBittorrent 下载机",
                "8085",
                "/opt/qbittorrent",
                "手机当 BT / 磁力下载机：网页版 qBittorrent，能挂种子、磁力链接和普通下载链接；"
                        + "单文件静态包，不用装别的依赖（http://<本机IP>:8085，账号 admin，密码装的时候随机生成，"
                        + "详情页可看可复制）。下载的文件存在 /opt/qbittorrent/downloads",
                proxyFirst("https://github.com/userdocs/qbittorrent-nox-static/releases/download/release-5.3.1_v2.1.3/aarch64-qbittorrent-nox"),
                "/opt/qbittorrent/qbittorrent.pkg",
                "cd /opt/qbittorrent"
                        + " && cp -f qbittorrent.pkg qbittorrent-nox"
                        + " && chmod +x qbittorrent-nox"
                        + " && mkdir -p config/qBittorrent/config downloads"
                        /* 3.4.91：只在新装（conf 不存在）时写默认配置；密码用 App 生成的 PBKDF2 随机哈希，
                           重装保留已有 conf 与原密码 */
                        + " && if [ ! -s config/qBittorrent/config/qBittorrent.conf ]; then printf '%s\\n'"
                        + " '[LegalNotice]'"
                        + " 'Accepted=true'"
                        + " ''"
                        + " '[BitTorrent]'"
                        + " 'Session\\DefaultSavePath=/opt/qbittorrent/downloads'"
                        + " ''"
                        + " '[Preferences]'"
                        + " 'WebUI\\Address=*'"
                        + " 'WebUI\\Port=8085'"
                        + " 'WebUI\\Username=admin'"
                        + " 'WebUI\\Password_PBKDF2=\"__QB_HASH__\"'"
                        + " 'Session\\DefaultSavePath=/opt/qbittorrent/downloads'"
                        /* 真机实测（5.3.1）：--profile=/opt/qbittorrent/config 时它实际读的配置目录是
                           <profile>/qBittorrent/config（日志里 "Using config directory: ..." 那一行），
                           conf 必须写进这一层，否则端口/账号/密码全不生效 */
                        + " > config/qBittorrent/config/qBittorrent.conf"
                        + " && printf '%s' '__QB_PWD__' > .admin-pwd; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/qbittorrent'"
                        + " 'exec ./qbittorrent-nox --profile=/opt/qbittorrent/config'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && grep -q 'Port=8085' config/qBittorrent/config/qBittorrent.conf"
                        + " && test -x qbittorrent-nox",
                "",
                startCmd("/opt/qbittorrent", "./serve.sh", "8085"),
                "/opt/qbittorrent/config/qBittorrent/config/qBittorrent.conf",
                ""));

        out.add(new Tpl(
                "caddy",
                "Caddy 网站服务器",
                "8088",
                "/opt/caddy",
                "网页服务器：把 /opt/caddy/www 里的网页发到 http://<本机IP>:8088 给手机/电脑打开（目录浏览）；"
                        + "已开启 HTTP Basic Auth（账号 admin，密码装的时候随机生成，详情页可看可复制）；"
                        + "配置文件在 /opt/caddy/Caddyfile，改端口、加反向代理都写在那里，改完在详情页点「重新启动」生效",
                preferGitee("caddy_2.11.9_linux_arm64.tar.gz",
                        "https://github.com/caddyserver/caddy/releases/download/v2.11.9/caddy_2.11.9_linux_arm64.tar.gz"),
                "/opt/caddy/caddy.tar.gz",
                "cd /opt/caddy"
                        + " && mkdir -p www data"
                        + " && tar -xzf caddy.tar.gz"
                        + " && chmod +x caddy"
                        /* 3.4.91：随机管理员密码 + bcrypt 哈希，Caddyfile 开启 Basic Auth */
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && P=$(cat .admin-pwd)"
                        + " && H=$(printf '%s' \"$P\" | ./caddy hash-password)"
                        + " && printf '%s' \"$H\" > .admin-hash"
                        + " && printf '%s\\n'"
                        + " '{'"
                        + " '    admin off'"
                        + " '    persist_config off'"
                        + " '}'"
                        + " ':8088 {'"
                        + " '    basic_auth {'"
                        + " '        admin __HASH__'"
                        + " '    }'"
                        + " '    root * /opt/caddy/www'"
                        + " '    file_server browse'"
                        + " '}'"
                        + " > Caddyfile"
                        + " && sed -i \"s|__HASH__|$H|\" Caddyfile"
                        + " && ./caddy fmt --overwrite Caddyfile"
                        + " && printf '%s\\n'"
                        + " '<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Caddy 网站服务器</title></head><body style=\"font-family:sans-serif;padding:24px\"><h2>Caddy 网站服务器已就绪</h2><p>把网页文件放进 /opt/caddy/www 就能在这里打开；改端口或加反向代理编辑 /opt/caddy/Caddyfile 后重启服务。</p></body></html>'"
                        + " > www/index.html"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'export HOME=/root'"
                        /* 真机踩坑：Caddy 启动日志先打一条 warn "failed to set GOMAXPROCS: open /dev/cpuctl/cpu.cfs_quota_us:
                           no such file or directory"，App 的日志体检按 "no such file" 误判成「要启动的文件不在了」；
                           显式给 GOMAXPROCS 后 Go 不再读 cgroup 配额，这条假警告就没了 */
                        + " 'export GOMAXPROCS=2'"
                        + " 'export XDG_DATA_HOME=/opt/caddy/data'"
                        + " 'export XDG_CONFIG_HOME=/opt/caddy/data'"
                        + " 'cd /opt/caddy'"
                        + " 'exec ./caddy run --config /opt/caddy/Caddyfile --adapter caddyfile'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && XDG_DATA_HOME=/opt/caddy/data XDG_CONFIG_HOME=/opt/caddy/data ./caddy validate --config Caddyfile --adapter caddyfile"
                        + " && grep -qF ':8088' Caddyfile",
                "",
                startCmd("/opt/caddy", "./serve.sh", "8088"),
                "/opt/caddy/Caddyfile",
                ""));

        /* 3.4.99：Vaultwarden / ntfy / Radicale 三个轻服务 */
        out.add(new Tpl(
                "vaultwarden",
                "Vaultwarden 密码库",
                "8222",
                "/opt/vaultwarden",
                "Bitwarden 兼容的私人密码管理器：账号密码加密存在手机里，手机/电脑浏览器和 App 都能连"
                        + "（http://<本机IP>:8222）；首次打开先注册一个账号，注册成功后自动关闭注册；"
                        + "管理后台 /admin 的令牌在详情页可看可复制",
                preferGitee("vaultwarden-arm64.tar.gz",
                        "https://gitee.com/smalleryuan/debian-app/releases/download/tpl/vaultwarden-arm64.tar.gz"),
                "/opt/vaultwarden/vaultwarden.tar.gz",
                "cd /opt/vaultwarden"
                        + " && tar xzf vaultwarden.tar.gz"
                        + " && chmod +x vaultwarden"
                        + " && mkdir -p data"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && ./vaultwarden --version"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/vaultwarden'"
                        + " 'export DATA_FOLDER=/opt/vaultwarden/data'"
                        + " 'export WEB_VAULT_ENABLED=true'"
                        + " 'export WEB_VAULT_FOLDER=/opt/vaultwarden/web-vault'"
                        + " 'export ROCKET_ADDRESS=0.0.0.0'"
                        + " 'export ROCKET_PORT=8222'"
                        + " 'export ADMIN_TOKEN=\"$(cat /opt/vaultwarden/.admin-pwd)\"'"
                        + " 'export SIGNUPS_ALLOWED=true'"
                        + " 'while true; do'"
                        + " '  U=0'"
                        + " '  if [ -s data/db.sqlite3 ]; then U=$(sqlite3 data/db.sqlite3 \"select count(*) from users;\" 2>/dev/null || echo 0); fi'"
                        + " '  if [ \"${U:-0}\" -gt 0 ]; then export SIGNUPS_ALLOWED=false; fi'"
                        + " '  ./vaultwarden &'"
                        + " '  VP=$!'"
                        + " '  ( while kill -0 $VP 2>/dev/null; do'"
                        + " '      sleep 5'"
                        + " '      [ -s data/db.sqlite3 ] || continue'"
                        + " '      C=$(sqlite3 data/db.sqlite3 \"select count(*) from users;\" 2>/dev/null || echo 0)'"
                        + " '      if [ \"${C:-0}\" -gt 0 ] && [ \"$SIGNUPS_ALLOWED\" = true ]; then kill -TERM $VP 2>/dev/null; fi'"
                        + " '    done ) &'"
                        + " '  wait $VP'"
                        + " '  sleep 2'"
                        + " 'done'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -x vaultwarden",
                "sqlite3",
                startCmd("/opt/vaultwarden", "./serve.sh", "8222"),
                "/opt/vaultwarden/serve.sh",
                ""));

        out.add(new Tpl(
                "ntfy",
                "ntfy 消息推送",
                "8093",
                "/opt/ntfy",
                "自己家的通知推送：手机/电脑往里发一条 HTTP 消息，订阅的 App 或网页立刻收到；"
                        + "已开启登录认证（账号 admin，密码随机生成，详情页可看可复制；"
                        + "打开 http://<本机IP>:8093 登录后订阅 topic 即可）",
                preferGitee("ntfy_2.38.4_linux_arm64.tar.gz",
                        "https://github.com/binwiederhier/ntfy/releases/download/v2.38.4/ntfy_2.38.4_linux_arm64.tar.gz"),
                "/opt/ntfy/ntfy.tar.gz",
                "cd /opt/ntfy"
                        + " && tar xzf ntfy.tar.gz"
                        + " && mv -f ntfy_2.38.4_linux_arm64/ntfy ntfy"
                        + " && chmod +x ntfy"
                        + " && mkdir -p attachments"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && P=$(cat .admin-pwd)"
                        + " && printf '%s\\n'"
                        + " 'base-url: \"http://__LAN_IP__:8093\"'"
                        + " 'listen-http: \"0.0.0.0:8093\"'"
                        + " 'cache-file: \"/opt/ntfy/cache.db\"'"
                        + " 'auth-file: \"/opt/ntfy/auth.db\"'"
                        + " 'auth-default-access: \"deny-all\"'"
                        + " 'behind-proxy: true'"
                        + " 'attachment-cache-dir: \"/opt/ntfy/attachments\"'"
                        + " > server.yml"
                        + " && if [ ! -s auth.db ]; then"
                        + " ( ./ntfy serve --config server.yml >/tmp/ntfy-init.log 2>&1 & IP=$!; i=0; while [ $i -lt 40 ]; do [ -s auth.db ] && break; sleep 0.2; i=$((i+1)); done; kill $IP 2>/dev/null; wait $IP 2>/dev/null; true );"
                        + " NTFY_CONFIG_FILE=/opt/ntfy/server.yml NTFY_PASSWORD=\"$P\" ./ntfy user add --role=admin admin >/dev/null;"
                        + " fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/ntfy'"
                        + " 'exec ./ntfy serve --config /opt/ntfy/server.yml'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && ./ntfy --version",
                "",
                startCmd("/opt/ntfy", "./serve.sh", "8093"),
                "/opt/ntfy/server.yml",
                ""));

        out.add(new Tpl(
                "radicale",
                "Radicale 日历/通讯录",
                "5232",
                "/opt/radicale",
                "私人日历（CalDAV）和通讯录（CardDAV）：手机自带日历/通讯录里添加账户，"
                        + "服务器填 http://<本机IP>:5232，账号 admin，密码随机生成（详情页可看可复制）；"
                        + "数据存在手机里，不经过第三方云",
                new String[0],
                "",
                "mkdir -p /opt/radicale/data"
                        + " && cd /opt/radicale"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && P=$(cat .admin-pwd)"
                        + " && H=$(python3 -c 'import bcrypt,sys;print(bcrypt.hashpw(sys.argv[1].encode(),bcrypt.gensalt(10)).decode())' \"$P\")"
                        + " && printf '%s\\n' \"admin:$H\" > users"
                        + " && chmod 600 users"
                        + " && printf '%s\\n'"
                        + " '[server]'"
                        + " 'hosts = 0.0.0.0:5232'"
                        + " 'max_connections = 20'"
                        + " '[logging]'"
                        + " 'level = info'"
                        + " '[auth]'"
                        + " 'type = htpasswd'"
                        + " 'htpasswd_filename = /opt/radicale/users'"
                        + " 'htpasswd_encryption = bcrypt'"
                        + " '[storage]'"
                        + " 'filesystem_folder = /opt/radicale/data'"
                        + " '[rights]'"
                        + " 'type = owner_only'"
                        + " '[web]'"
                        + " 'type = internal'"
                        + " > config"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/radicale'"
                        + " 'exec python3 -m radicale --config /opt/radicale/config'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && python3 -m radicale --version",
                /* 真机踩坑：Debian 的 radicale 包 postinst 会 adduser/groupadd，Android 沙箱里
                   groupadd 打不开 audit 接口直接失败；python3-radicale 只装代码、不建用户，
                   用 python3 -m radicale 起服务，绕开它的 postinst。 */
                "python3-radicale python3-bcrypt python3-passlib",
                startCmd("/opt/radicale", "./serve.sh", "5232"),
                "/opt/radicale/config",
                ""));

        /* 3.5.0：书签/稍后读（Shiori、Readeck）与 restic REST 备份仓库 */
        out.add(new Tpl(
                "shiori",
                "Shiori 书签稍后读",
                "8094",
                "/opt/shiori",
                "私人书签管理器：把网页链接存进手机，自动抓正文与配图，手机/电脑浏览器都能翻看和搜索；"
                        + "已开启登录认证（账号 shiori，密码随机生成，详情页可看可复制；"
                        + "打开 http://<本机IP>:8094 登录即可）",
                preferGitee("shiori_Linux_aarch64_1.8.0.tar.gz",
                        "https://github.com/go-shiori/shiori/releases/download/v1.8.0/shiori_Linux_aarch64_1.8.0.tar.gz"),
                "/opt/shiori/shiori.tar.gz",
                "mkdir -p /opt/shiori/data"
                        + " && cd /opt/shiori"
                        + " && tar xzf shiori.tar.gz"
                        + " && chmod +x shiori"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && if [ ! -s .secret-key ]; then od -An -N24 -tx1 /dev/urandom | tr -d ' \\n' > .secret-key; fi"
                        + " && chmod 600 .admin-pwd .secret-key"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -s data/shiori.db ]; then"
                        + " ( SHIORI_DIR=/opt/shiori/data ./shiori server -a 127.0.0.1 -p 18094 >/tmp/shiori-init.log 2>&1 & IP=$!; i=0; while [ $i -lt 60 ]; do [ -s data/shiori.db ] && break; sleep 0.2; i=$((i+1)); done; sleep 0.3; kill $IP 2>/dev/null; wait $IP 2>/dev/null; true );"
                        + " fi"
                        + " && python3 -c 'import bcrypt,sqlite3,sys;h=bcrypt.hashpw(sys.argv[2].encode(),bcrypt.gensalt(10)).decode();c=sqlite3.connect(sys.argv[1]);c.execute(\"update account set password=? where username=?\",(h,\"shiori\"));c.commit()' /opt/shiori/data/shiori.db \"$P\""
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/shiori'"
                        + " 'export SHIORI_DIR=/opt/shiori/data'"
                        + " 'export SHIORI_HTTP_ADDRESS=0.0.0.0:'"
                        + " 'export SHIORI_HTTP_PORT=8094'"
                        + " 'export SHIORI_HTTP_SECRET_KEY=\"$(cat /opt/shiori/.secret-key)\"'"
                        + " 'exec ./shiori server'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && ./shiori version",
                "python3-bcrypt",
                startCmd("/opt/shiori", "./serve.sh", "8094"),
                "/opt/shiori/serve.sh",
                ""));

        out.add(new Tpl(
                "readeck",
                "Readeck 稍后读",
                "8095",
                "/opt/readeck",
                "稍后读与网页归档：收藏文章后自动抓取正文、离线保存并去掉广告，支持标签/收藏夹和手机阅读；"
                        + "已开启登录认证（账号 admin，密码随机生成，详情页可看可复制；"
                        + "打开 http://<本机IP>:8095 登录即可）",
                new String[]{
                        "https://gitee.com/smalleryuan/debian-app/releases/download/tpl/readeck-0.23.6-linux-arm64.gz",
                        "https://codeberg.org/readeck/readeck/releases/download/0.23.6/readeck-0.23.6-linux-arm64"
                },
                "/opt/readeck/readeck.gz",
                "mkdir -p /opt/readeck/data"
                        + " && cd /opt/readeck"
                        + " && if gzip -t readeck.gz 2>/dev/null; then gzip -dc readeck.gz > readeck; else cp -f readeck.gz readeck; fi"
                        + " && chmod +x readeck"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && printf '%s\\n' '[main]' 'data_directory = \"/opt/readeck/data\"' '[server]' 'host = \"0.0.0.0\"' 'port = 8095' > config.toml"
                        + " && ./readeck user -config /opt/readeck/config.toml -user admin -email admin@readeck.local -password \"$P\" >/dev/null"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/readeck'"
                        + " 'exec ./readeck serve -config /opt/readeck/config.toml'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && ./readeck version",
                "",
                startCmd("/opt/readeck", "./serve.sh", "8095"),
                "/opt/readeck/config.toml",
                ""));

        out.add(new Tpl(
                "restic",
                "restic 备份仓库",
                "8096",
                "/opt/restic",
                "给手机/电脑上的 restic 备份客户端提供私有仓库（REST Server）："
                        + "已开启 Basic 认证与私有仓库隔离（账号 admin，密码随机生成，详情页可看可复制）；"
                        + "备份工具里仓库地址填 rest:http://<本机IP>:8096/，用户名 admin、密码填详情页密码",
                preferGitee("rest-server_0.15.0_linux_arm64.tar.gz",
                        "https://github.com/restic/rest-server/releases/download/v0.15.0/rest-server_0.15.0_linux_arm64.tar.gz"),
                "/opt/restic/rest-server.tgz",
                "mkdir -p /opt/restic/data"
                        + " && cd /opt/restic"
                        + " && tar xzf rest-server.tgz"
                        + " && mv -f rest-server_0.15.0_linux_arm64/rest-server rest-server"
                        + " && chmod +x rest-server"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && H=$(python3 -c 'import bcrypt,sys;print(bcrypt.hashpw(sys.argv[1].encode(),bcrypt.gensalt(10)).decode())' \"$P\")"
                        + " && printf '%s\\n' \"admin:$H\" > .htpasswd"
                        + " && chmod 600 .htpasswd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/restic'"
                        + " 'exec ./rest-server --path /opt/restic/data --listen 0.0.0.0:8096 --private-repos --htpasswd-file /opt/restic/.htpasswd'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && ./rest-server --version",
                "python3-bcrypt",
                startCmd("/opt/restic", "./serve.sh", "8096"),
                "/opt/restic/serve.sh",
                ""));

        out.add(new Tpl(
                "gatus",
                "Gatus 健康监控",
                "8097",
                "/opt/gatus",
                "给自己的内置服务做定时健康巡检与状态页（Gatus）："
                        + "已开启 Basic 认证（账号 admin，密码随机生成，详情页可看可复制）；"
                        + "默认每 5 分钟巡检一次自身，可在 /opt/gatus/config.yaml 里添加要监控的网址",
                new String[]{"https://gitee.com/smalleryuan/debian-app/releases/download/tpl/gatus-linux-arm64.tgz"},
                "/opt/gatus/gatus.tgz",
                "mkdir -p /opt/gatus"
                        + " && cd /opt/gatus"
                        + " && tar xzf gatus.tgz"
                        + " && chmod +x gatus"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && H=$(python3 -c 'import bcrypt,base64,sys;print(base64.urlsafe_b64encode(bcrypt.hashpw(sys.argv[1].encode(),bcrypt.gensalt(10))).decode())' \"$P\")"
                        + " && B=$(printf 'admin:%s' \"$P\" | base64 | tr -d '\\r\\n')"
                        + " && printf '%s\\n'"
                        + " 'web:'"
                        + " '  address: \"0.0.0.0\"'"
                        + " '  port: 8097'"
                        + " 'storage:'"
                        + " '  type: memory'"
                        + " 'security:'"
                        + " '  basic:'"
                        + " '    username: \"admin\"'"
                        + " \"    password-bcrypt-base64: $H\""
                        + " 'endpoints:'"
                        + " '  - name: \"Gatus 状态页\"'"
                        + " '    group: \"本机\"'"
                        + " '    url: \"http://127.0.0.1:8097/\"'"
                        + " '    interval: 5m'"
                        + " '    conditions:'"
                        + " '      - \"[STATUS] == 200\"'"
                        + " '    headers:'"
                        + " \"      Authorization: Basic $B\""
                        + " > config.yaml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'export GATUS_CONFIG_PATH=/opt/gatus/config.yaml'"
                        + " 'cd /opt/gatus'"
                        + " 'exec ./gatus'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -x ./gatus && echo GATUS-OK",
                "python3-bcrypt",
                startCmd("/opt/gatus", "./serve.sh", "8097"),
                "/opt/gatus/config.yaml",
                ""));

        /* 3.5.86：审核后补的一批「装上就省事」的服务——数据库管理、浏览器工具箱、密文剪贴板、系统状态页 */
        out.add(new Tpl(
                "adminer",
                "Adminer 数据库管理",
                "8099",
                "/opt/adminer",
                "网页版数据库管理（Adminer）：连内置苹果CMS的 MariaDB 或 SQLite，"
                        + "建库、改表、改数据、导出 SQL 都在浏览器里完成；"
                        + "打开后用数据库自己的账号登录（影视站默认 127.0.0.1 / mac / mac123，库 maccms10，改过就用新密码）；"
                        + "Adminer 自身没有独立的登录门，只建议在内网使用",
                preferGitee("adminer-4.8.1-en.php",
                        "https://github.com/vrana/adminer/releases/download/v4.8.1/adminer-4.8.1-en.php"),
                "/opt/adminer/adminer.php",
                "chmod 644 /opt/adminer/adminer.php"
                        + " && php -l /opt/adminer/adminer.php",
                "php8.2-cli php8.2-mysql php8.2-sqlite3",
                startCmd("/opt/adminer",
                        "php -S 0.0.0.0:8099 -t /opt/adminer /opt/adminer/adminer.php", "8099"),
                "",
                ""));

        out.add(new Tpl(
                "ittools",
                "IT-Tools 在线工具箱",
                "8100",
                "/opt/ittools",
                "离线开发者工具箱：JSON / Base64 / 哈希 / 正则 / IP 计算 / 时间戳 / 二维码等几十种小工具，"
                        + "数据都在浏览器本地算，不联网也能用；手机和电脑打开同一个地址就能随手查",
                preferGitee("it-tools-2024.10.22-7ca5933.zip",
                        "https://github.com/CorentinTh/it-tools/releases/download/v2024.10.22-7ca5933/it-tools-2024.10.22-7ca5933.zip"),
                "/opt/ittools/it-tools.zip",
                "cd /opt/ittools"
                        + " && unzip -qo it-tools.zip"
                        + " && test -s dist/index.html"
                        + " && echo ITTOOLS-OK",
                "python3 unzip",
                startCmd("/opt/ittools/dist",
                        "python3 -m http.server 8100 --bind 0.0.0.0", "8100"),
                "",
                ""));

        out.add(new Tpl(
                "privatebin",
                "PrivateBin 密文剪贴板",
                "8102",
                "/opt/privatebin",
                "浏览器端加密的剪贴板：粘贴文字或链接生成一条分享链接，可设密码、过期时间和阅后即焚，"
                        + "服务器只存密文；手机和电脑之间临时传文本、配置片段很方便，不用注册账号",
                preferGitee("privatebin-2.1.1.zip",
                        "https://github.com/PrivateBin/PrivateBin/archive/refs/tags/2.1.1.zip"),
                "/opt/privatebin/privatebin.zip",
                "mkdir -p /opt/privatebin/data"
                        + " && cd /opt/privatebin"
                        + " && unzip -qo privatebin.zip"
                        + " && cp -a PrivateBin-2.1.1/. ."
                        + " && rm -rf PrivateBin-2.1.1"
                        + " && mkdir -p data cfg"
                        + " && chmod 777 data"
                        + " && test -s index.php"
                        + " && test -s vendor/autoload.php"
                        + " && php -l index.php"
                        + " && echo PRIVATEBIN-OK",
                "unzip php8.2-cli php8.2-mbstring php8.2-gd",
                startCmd("/opt/privatebin",
                        "php -S 0.0.0.0:8102 -t /opt/privatebin", "8102"),
                "",
                ""));

        out.add(new Tpl(
                "phpsysinfo",
                "phpSysInfo 系统状态",
                "8101",
                "/opt/phpsysinfo",
                "手机作为服务器的可视化状态页：CPU、内存、磁盘、网络流量、运行时间和系统概况一眼可见；"
                        + "打开 http://<本机IP>:8101 就能看，排障前先扫一眼比翻终端快",
                preferGitee("phpsysinfo-3.4.7.zip",
                        "https://github.com/phpsysinfo/phpsysinfo/archive/refs/tags/v3.4.7.zip"),
                "/opt/phpsysinfo/phpsysinfo.zip",
                "mkdir -p /opt/phpsysinfo"
                        + " && cd /opt/phpsysinfo"
                        + " && unzip -qo phpsysinfo.zip"
                        + " && cp -a phpsysinfo-3.4.7/. ."
                        + " && rm -rf phpsysinfo-3.4.7"
                        + " && cp -f phpsysinfo.ini.new phpsysinfo.ini"
                        + " && test -s index.php"
                        + " && test -s phpsysinfo.ini"
                        + " && php -l index.php"
                        + " && echo PHPSYSINFO-OK",
                "unzip php8.2-cli php8.2-xml php8.2-mbstring",
                startCmd("/opt/phpsysinfo",
                        "php -S 0.0.0.0:8101 -t /opt/phpsysinfo", "8101"),
                "",
                ""));

        /* 3.5.87：第二批「审核后补的省事服务」——知识库、导航首页、临时快传、局域网测速 */
        out.add(new Tpl(
                "dokuwiki",
                "DokuWiki 知识库",
                "8103",
                "/opt/dokuwiki",
                "纯文件版团队百科：不用数据库，页面以文本文件保存，手机和电脑浏览器都能编辑、搜索、上传附件；"
                        + "装完自动建好管理员 admin 和随机强密码（详情页可看可复制），访客只读、登录后可写",
                preferGitee("dokuwiki-2026-07-14d.zip",
                        "https://github.com/dokuwiki/dokuwiki/releases/download/release-2026-07-14d/dokuwiki-2026-07-14d.zip"),
                "/opt/dokuwiki/dokuwiki.zip",
                "mkdir -p /opt/dokuwiki && cd /opt/dokuwiki"
                        + " && unzip -qo dokuwiki.zip"
                        + " && cp -a dokuwiki-2026-07-14d/. ."
                        + " && rm -rf dokuwiki-2026-07-14d"
                        + " && mkdir -p data conf"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s conf/local.php ]; then"
                        + " printf '%s\\n'"
                        + " '<?php'"
                        + " '$conf[\"title\"] = \"AgentOS 知识库\";'"
                        + " '$conf[\"lang\"] = \"zh\";'"
                        + " '$conf[\"license\"] = \"none\";'"
                        + " '$conf[\"useacl\"] = 1;'"
                        + " '$conf[\"superuser\"] = \"@admin\";'"
                        + " '$conf[\"disableactions\"] = \"register\";'"
                        + " > conf/local.php"
                        + " && P=$(cat .admin-pwd)"
                        + " && export DW_PWD=\"$P\""
                        + " && H=$(php -r 'echo password_hash(getenv(\"DW_PWD\"), PASSWORD_BCRYPT);')"
                        + " && unset DW_PWD"
                        + " && printf '%s\\n'"
                        + " '# users.auth.php'"
                        + " '# <?php exit()?>'"
                        + " '# Format: login:passwordhash:Real Name:email:groups'"
                        + " \"admin:$H:管理员:admin@local:admin,user\""
                        + " > conf/users.auth.php"
                        + " && printf '%s\\n'"
                        + " '# acl.auth.php'"
                        + " '# <?php exit()?>'"
                        + " '*               @ALL          1'"
                        + " '*               @user         8'"
                        + " > conf/acl.auth.php"
                        + " && printf '%s\\n' '<?php' '// AgentOS template init' > conf/plugins.local.php"
                        + " ; fi"
                        + " && php -l conf/local.php"
                        + " && test -s conf/users.auth.php"
                        + " && test -s conf/acl.auth.php"
                        + " && test -s inc/init.php"
                        + " && echo DOKUWIKI-OK",
                "unzip php8.2-cli php8.2-xml php8.2-mbstring php8.2-gd",
                startCmd("/opt/dokuwiki",
                        "php -S 0.0.0.0:8103 -t /opt/dokuwiki", "8103"),
                "/opt/dokuwiki/conf/local.php",
                ""));

        out.add(new Tpl(
                "glance",
                "Glance 导航面板",
                "8104",
                "/opt/glance",
                "单文件自建导航首页：一屏聚合时钟、日历和常用服务书签，手机/电脑打开都是清爽卡片；"
                        + "装完已把内网服务台、统一门户和常用工具入口排好，改 /opt/glance/glance.yml 就能加链接",
                preferGitee("glance-linux-arm64.tar.gz",
                        "https://github.com/glanceapp/glance/releases/download/v0.8.8/glance-linux-arm64.tar.gz"),
                "/opt/glance/glance-linux-arm64.tar.gz",
                "cd /opt/glance"
                        + " && tar xzf glance-linux-arm64.tar.gz"
                        + " && chmod +x glance"
                        + " && if [ ! -s glance.yml ]; then"
                        + " printf '%s\\n'"
                        + " 'server:'"
                        + " '  port: 8104'"
                        + " 'pages:'"
                        + " '  - name: 首页'"
                        + " '    columns:'"
                        + " '      - size: small'"
                        + " '        widgets:'"
                        + " '          - type: clock'"
                        + " '            hour-format: 24h'"
                        + " '          - type: calendar'"
                        + " '            first-day-of-week: monday'"
                        + " '      - size: full'"
                        + " '        widgets:'"
                        + " '          - type: bookmarks'"
                        + " '            groups:'"
                        + " '              - title: 本机服务入口'"
                        + " '                links:'"
                        + " '                  - title: 内网服务台'"
                        + " '                    url: http://__LAN_IP__:8086/'"
                        + " '                  - title: 统一 HTTPS 门户'"
                        + " '                    url: https://__LAN_IP__:8448/'"
                        + " '                  - title: IT-Tools 工具箱'"
                        + " '                    url: http://__LAN_IP__:8100/'"
                        + " '                  - title: Memos 笔记'"
                        + " '                    url: http://__LAN_IP__:5230/'"
                        + " > glance.yml; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/glance'"
                        + " 'exec ./glance --config /opt/glance/glance.yml'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -x ./glance"
                        + " && echo GLANCE-OK",
                "",
                startCmd("/opt/glance", "./serve.sh", "8104"),
                "/opt/glance/glance.yml",
                ""));

        out.add(new Tpl(
                "picoshare",
                "PicoShare 快传文件",
                "8105",
                "/opt/picoshare",
                "极简文件分享：把文件拖进网页就生成直链和二维码，对方免登录下载，不限制大小和类型；"
                        + "适合手机与电脑互传大文件、临时发给同事；管理页口令装完随机生成（详情页可看可复制）",
                preferGitee("picoshare-v1.5.5-linux-arm64.tar.gz",
                        "https://github.com/mtlynch/picoshare/releases/download/v1.5.5/picoshare-v1.5.5-linux-arm64.tar.gz"),
                "/opt/picoshare/picoshare.tar.gz",
                "cd /opt/picoshare"
                        + " && tar xzf picoshare.tar.gz"
                        + " && chmod +x picoshare"
                        + " && mkdir -p data"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/picoshare'"
                        + " 'export PORT=8105'"
                        + " 'export PS_SHARED_SECRET_FILE=/opt/picoshare/.admin-pwd'"
                        + " 'exec ./picoshare -db /opt/picoshare/data/store.db'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -x ./picoshare"
                        + " && echo PICOSHARE-OK",
                "",
                startCmd("/opt/picoshare", "./serve.sh", "8105"),
                "/opt/picoshare/serve.sh",
                ""));

        out.add(new Tpl(
                "librespeed",
                "LibreSpeed 局域网测速",
                "8106",
                "/opt/librespeed",
                "自建网页测速：手机或电脑访问后直接测本机 WiFi 到服务器之间的下载/上传/延迟，"
                        + "排查是宽带慢还是手机旁边信号差很直观；不保存结果、不依赖外部测速网站",
                preferGitee("librespeed-6.3.3.zip",
                        "https://github.com/librespeed/speedtest/archive/refs/tags/v6.3.3.zip"),
                "/opt/librespeed/librespeed.zip",
                "mkdir -p /opt/librespeed && cd /opt/librespeed"
                        + " && unzip -qo librespeed.zip"
                        + " && cp -a speedtest-6.3.3/. ."
                        + " && rm -rf speedtest-6.3.3 .github charts docker examples .logo"
                        + " && mkdir -p results backend"
                        + " && test -s index.html"
                        + " && test -s speedtest_worker.js"
                        + " && test -s backend/garbage.php"
                        + " && test -s backend/empty.php"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/librespeed'"
                        + " 'export PHP_CLI_SERVER_WORKERS=8'"
                        + " 'exec php -S 0.0.0.0:8106 -t /opt/librespeed'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo LIBRESPEED-OK",
                "unzip php8.2-cli php8.2-gd",
                startCmd("/opt/librespeed", "./serve.sh", "8106"),
                "/opt/librespeed/serve.sh",
                ""));

        /* 3.5.88：第三批便捷服务——RSS 阅读、开发邮件捕获、待办清单、多协议文件传输 */
        out.add(new Tpl(
                "freshrss",
                "FreshRSS RSS 阅读器",
                "8107",
                "/opt/freshrss",
                "自建 RSS 订阅阅读器：把常看的博客、新闻、镜像源订阅链接放进来，网页按时间线阅读；"
                        + "免数据库（SQLite），装完自动建好 admin 随机强密码（详情页可看可复制），支持标签、收藏与 API",
                proxyFirst("https://github.com/FreshRSS/FreshRSS/archive/refs/tags/1.31.0.zip"),
                "/opt/freshrss/freshrss.zip",
                "mkdir -p /opt/freshrss && cd /opt/freshrss"
                        + " && unzip -qo freshrss.zip"
                        + " && cp -a FreshRSS-1.31.0/. ."
                        + " && rm -rf FreshRSS-1.31.0 tests docs Docker .devcontainer .github"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && mkdir -p data"
                        + " && if [ ! -s data/applied_migrations.txt ]; then"
                        + " ./cli/prepare.php"
                        + " && ./cli/do-install.php --default-user admin --environment production"
                        + " --base-url http://__LAN_IP__:8107/p --language zh-CN --title 'AgentOS RSS'"
                        + " --api-enabled --disable-update --db-type sqlite --db-base freshrss --db-prefix freshrss_"
                        + " && P=$(cat .admin-pwd)"
                        + " && export FR_PWD=\"$P\""
                        + " && ./cli/create-user.php --user admin --password \"$FR_PWD\" --language zh-CN"
                        + " --email admin@example.com --no-default-feeds"
                        + " && unset FR_PWD; fi"
                        + " && test -s data/config.php"
                        + " && test -s data/users/admin/config.php"
                        + " && echo FRESHRSS-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-xml php8.2-mbstring php8.2-curl php8.2-gd php8.2-zip php8.2-intl",
                startCmd("/opt/freshrss",
                        "php -S 0.0.0.0:8107 -t /opt/freshrss", "8107"),
                "/opt/freshrss/data/config.php",
                ""));

        out.add(new Tpl(
                "mailpit",
                "Mailpit 邮件测试",
                "8108",
                "/opt/mailpit",
                "开发联调用的邮件捕获箱：业务代码把 SMTP 指向本机 1025 端口，发出的测试邮件不会真寄出；"
                        + "网页 8108 实时查看邮件内容、附件与原始源码，注册/找回密码流程调试不用再连真实邮箱",
                proxyFirst("https://github.com/axllent/mailpit/releases/download/v1.35.1/mailpit-linux-arm64.tar.gz"),
                "/opt/mailpit/mailpit-linux-arm64.tar.gz",
                "mkdir -p /opt/mailpit && cd /opt/mailpit"
                        + " && tar xzf mailpit-linux-arm64.tar.gz"
                        + " && chmod +x mailpit"
                        + " && ./mailpit version >/dev/null"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/mailpit'"
                        + " 'exec ./mailpit --listen 0.0.0.0:8108 --smtp 0.0.0.0:1025 --database /opt/mailpit/mailpit.db --max 500'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo MAILPIT-OK",
                "",
                startCmd("/opt/mailpit", "./serve.sh", "8108"),
                "/opt/mailpit/serve.sh",
                ""));

        out.add(new Tpl(
                "vikunja",
                "Vikunja 待办清单",
                "8109",
                "/opt/vikunja",
                "开源团队待办与项目管理：列表、看板、截止日期、提醒、标签和子任务都能用，数据全在手机里；"
                        + "装完自动建好 admin 随机强密码（详情页可看可复制），也支持 CalDAV 接系统日历",
                proxyFirst("https://github.com/go-vikunja/vikunja/releases/download/v2.9.1/vikunja-v2.9.1-linux-arm64-full.zip"),
                "/opt/vikunja/vikunja.zip",
                "mkdir -p /opt/vikunja/files /opt/vikunja/logs && cd /opt/vikunja"
                        + " && unzip -qo vikunja.zip"
                        + " && cp -f vikunja-v2.9.1-linux-arm64 vikunja"
                        + " && chmod +x vikunja"
                        + " && rm -f vikunja-v2.9.1-linux-arm64 vikunja-v2.9.1-linux-arm64.sha256 LICENSE config.yml.sample"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && ./vikunja version >/dev/null"
                        + " && if [ ! -s config.yml ]; then"
                        + " SK=$(od -An -N32 -tx1 /dev/urandom | tr -d ' \\n')"
                        + " && printf '%s\\n'"
                        + " 'service:'"
                        + " \"  secret: \\\"$SK\\\"\""
                        + " \"  interface: \\\"0.0.0.0:8109\\\"\""
                        + " \"  publicurl: \\\"http://__LAN_IP__:8109/\\\"\""
                        + " '  rootpath: /opt/vikunja'"
                        + " '  enableregistration: false'"
                        + " 'database:'"
                        + " '  type: sqlite'"
                        + " '  path: /opt/vikunja/vikunja.db'"
                        + " 'files:'"
                        + " '  basepath: /opt/vikunja/files'"
                        + " 'log:'"
                        + " '  enabled: true'"
                        + " '  path: /opt/vikunja/logs'"
                        + " '  level: INFO'"
                        + " > config.yml; fi"
                        + " && if ! ./vikunja --config /opt/vikunja/config.yml user list 2>/dev/null | grep -q 'admin'; then"
                        + " P=$(cat .admin-pwd)"
                        + " && ./vikunja --config /opt/vikunja/config.yml user create -u admin -e admin@example.com -p \"$P\""
                        + " ; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/vikunja'"
                        + " 'exec ./vikunja --config /opt/vikunja/config.yml web'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -s vikunja.db"
                        + " && echo VIKUNJA-OK",
                "unzip",
                startCmd("/opt/vikunja", "./serve.sh", "8109"),
                "/opt/vikunja/config.yml",
                ""));

        out.add(new Tpl(
                "sftpgo",
                "SFTPGo 文件传输",
                "8110",
                "/opt/sftpgo",
                "多协议文件服务器：电脑用 FileZilla / WinSCP 走 SFTP 2022，或浏览器进 8110 管理台与文件客户端；"
                        + "支持多用户、目录配额与虚拟目录，装完自动建好 admin 随机强密码（详情页可看可复制），"
                        + "默认文件根目录是共享文件夹 /root/share",
                proxyFirst("https://github.com/drakkan/sftpgo/releases/download/v2.8.0/sftpgo_v2.8.0_linux_arm64.tar.xz"),
                "/opt/sftpgo/sftpgo.tar.xz",
                "mkdir -p /opt/sftpgo /root/share && cd /opt/sftpgo"
                        + " && tar xJf sftpgo.tar.xz"
                        + " && chmod +x sftpgo"
                        + " && test -x sftpgo"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/sftpgo'"
                        + " 'P=$(cat .admin-pwd)'"
                        + " 'export SFTPGO_CONFIG_DIR=/opt/sftpgo'"
                        + " 'export SFTPGO_DEFAULT_ADMIN_USERNAME=admin'"
                        + " 'export SFTPGO_DEFAULT_ADMIN_PASSWORD=\"$P\"'"
                        + " 'export SFTPGO_DATA_PROVIDER__CREATE_DEFAULT_ADMIN=true'"
                        + " 'export SFTPGO_HTTPD__BINDINGS__0__PORT=8110'"
                        + " 'export SFTPGO_HTTPD__BINDINGS__0__ADDRESS=0.0.0.0'"
                        + " 'export SFTPGO_SFTPD__BINDINGS__0__PORT=2022'"
                        + " 'export SFTPGO_SFTPD__BINDINGS__0__ADDRESS=0.0.0.0'"
                        + " 'export SFTPGO_DATA_PROVIDER__USERS_BASE_DIR=/root/share'"
                        + " 'exec ./sftpgo serve'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo SFTPGO-OK",
                "",
                startCmd("/opt/sftpgo", "./serve.sh", "8110"),
                "/opt/sftpgo/serve.sh",
                ""));

        /* 3.5.89：第四批便捷服务——资源监控、轻量看板、家庭物品台账 */
        out.add(new Tpl(
                "beszel",
                "Beszel 资源监控面板",
                "8111",
                "/opt/beszel",
                "轻量服务器资源监控中心：网页查看 CPU / 内存 / 磁盘 / 网络历史曲线与告警；"
                        + "装完自动建好管理员 admin@example.com 随机强密码（详情页可看可复制），"
                        + "在面板里添加系统后按提示部署 Agent 即可监控多台设备",
                proxyFirst("https://github.com/henrygd/beszel/releases/download/v0.21.2/beszel_linux_arm64.tar.gz"),
                "/opt/beszel/beszel.tar.gz",
                "mkdir -p /opt/beszel && cd /opt/beszel"
                        + " && tar xzf beszel.tar.gz"
                        + " && rm -f readme.md LICENSE"
                        + " && chmod +x beszel"
                        + " && timeout 10 ./beszel --version"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/beszel'"
                        + " 'P=$(cat .admin-pwd)'"
                        + " 'export USER_EMAIL=\"admin@example.com\"'"
                        + " 'export USER_PASSWORD=\"$P\"'"
                        + " 'export APP_URL=\"http://__LAN_IP__:8111\"'"
                        + " 'exec ./beszel serve --http 0.0.0.0:8111 --dir /opt/beszel/beszel_data'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo BESZEL-OK",
                "",
                startCmd("/opt/beszel", "./serve.sh", "8111"),
                "/opt/beszel/serve.sh",
                ""));

        out.add(new Tpl(
                "kanboard",
                "Kanboard 任务看板",
                "8112",
                "/opt/kanboard",
                "极简看板式任务管理：泳道 / 列拖拽、子任务、截止日期、附件与评论，资源占用远低于大型项目管理；"
                        + "PHP + SQLite 免数据库，装完自动把默认口令改为 admin 随机强密码（详情页可看可复制）",
                proxyFirst("https://github.com/kanboard/kanboard/archive/refs/tags/v1.2.60.zip"),
                "/opt/kanboard/kanboard.zip",
                "mkdir -p /opt/kanboard && cd /opt/kanboard"
                        + " && unzip -qo kanboard.zip"
                        + " && cp -a kanboard-1.2.60/. ."
                        + " && rm -rf kanboard-1.2.60"
                        + " && mkdir -p data"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && php cli db:migrate >/dev/null"
                        + " && P=$(cat .admin-pwd)"
                        + " && printf '%s\\n%s\\n' \"$P\" \"$P\" | php cli user:reset-password admin >/dev/null"
                        + " && test -s data/db.sqlite"
                        + " && echo KANBOARD-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-gd php8.2-mbstring php8.2-xml",
                startCmd("/opt/kanboard",
                        "php -S 0.0.0.0:8112 -t /opt/kanboard", "8112"),
                "",
                ""));

        out.add(new Tpl(
                "homebox",
                "HomeBox 家庭物品管理",
                "8113",
                "/opt/homebox",
                "给家里的东西建电子台账：按房间 / 箱子分层的位置、标签、照片附件、购买价格与保修提醒，"
                        + "找东西、搬家、盘点时手机打开就能查；单二进制 + SQLite，装完自动建好 admin@example.com "
                        + "随机强密码（详情页可看可复制）并关闭后续注册",
                proxyFirst("https://github.com/hay-kot/homebox/releases/download/v0.10.3/homebox_Linux_arm64.tar.gz"),
                "/opt/homebox/homebox.tar.gz",
                "mkdir -p /opt/homebox/data && cd /opt/homebox"
                        + " && tar xzf homebox.tar.gz"
                        + " && chmod +x homebox"
                        + " && timeout 10 ./homebox --version >/dev/null"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s .initialized ]; then"
                        + " printf '%s\\n'"
                        + " 'import json, urllib.request'"
                        + " 'p = open(\"/opt/homebox/.admin-pwd\").read().strip()'"
                        + " 'data = json.dumps({\"email\": \"admin@example.com\", \"name\": \"admin\", \"password\": p}).encode()'"
                        + " 'req = urllib.request.Request(\"http://127.0.0.1:18113/api/v1/users/register\", data=data, headers={\"Content-Type\": \"application/json\"}, method=\"POST\")'"
                        + " 'with urllib.request.urlopen(req, timeout=5) as r:'"
                        + " '    print(r.status)'"
                        + " > init.py;"
                        + " ./homebox --web-host 127.0.0.1 --web-port 18113 --storage-data /opt/homebox/data"
                        + " --storage-sqlite-url 'file:/opt/homebox/data/homebox.db?_pragma=busy_timeout(999)&_pragma=journal_mode(WAL)&_pragma=foreign_keys(1)'"
                        + " --options-allow-registration true >/opt/homebox/init.log 2>&1 &"
                        + " HP=$!;"
                        + " i=0; while [ $i -lt 40 ]; do"
                        + " python3 -c 'import urllib.request; urllib.request.urlopen(\"http://127.0.0.1:18113/api/v1/status\", timeout=1)' >/dev/null 2>&1 && break;"
                        + " i=$((i+1)); sleep 0.5; done;"
                        + " python3 init.py || { kill $HP 2>/dev/null; wait $HP 2>/dev/null; cat /opt/homebox/init.log; exit 1; };"
                        + " kill $HP 2>/dev/null; wait $HP 2>/dev/null;"
                        + " printf 'ok\\n' > .initialized;"
                        + " fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/homebox'"
                        + " 'export HBOX_OPTIONS_ALLOW_REGISTRATION=false'"
                        + " 'exec ./homebox --web-host 0.0.0.0 --web-port 8113 --storage-data /opt/homebox/data --storage-sqlite-url \"file:/opt/homebox/data/homebox.db?_pragma=busy_timeout(999)&_pragma=journal_mode(WAL)&_pragma=foreign_keys(1)\"'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -s data/homebox.db"
                        + " && test -s .initialized"
                        + " && echo HOMEBOX-OK",
                "",
                startCmd("/opt/homebox", "./serve.sh", "8113"),
                "/opt/homebox/serve.sh",
                ""));

        /* 3.5.90：第五批便捷服务——日历通讯录同步、轻量书签、状态页监控 */
        out.add(new Tpl(
                "baikal",
                "Baikal 日历通讯录同步",
                "8114",
                "/opt/baikal",
                "手机 / 电脑自带日历与通讯录通过 CalDAV / CardDAV 双向同步，多设备共享同一份日程和联系人；"
                        + "PHP + SQLite 免配置数据库，装完自动建好 admin 随机强密码（详情页可看可复制），"
                        + "管理后台与 DAV 入口共用同一个地址",
                proxyFirst("https://github.com/sabre-io/Baikal/releases/download/0.13.1/baikal-0.13.1.zip"),
                "/opt/baikal/baikal.zip",
                "mkdir -p /opt/baikal && cd /opt/baikal"
                        + " && unzip -qo baikal.zip"
                        + " && cp -a baikal/. ."
                        + " && rm -rf baikal"
                        + " && mkdir -p Specific/db config"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s Specific/db/db.sqlite ]; then"
                        + " php -r '$db=new PDO(\"sqlite:/opt/baikal/Specific/db/db.sqlite\");"
                        + " $db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);"
                        + " $db->exec(file_get_contents(\"/opt/baikal/Core/Resources/Db/SQLite/db.sql\"));'"
                        + " ; fi"
                        + " && if [ ! -s config/baikal.yaml ]; then"
                        + " printf '%s\\n'"
                        + " '<?php'"
                        + " 'require \"/opt/baikal/vendor/autoload.php\";'"
                        + " 'use Symfony\\Component\\Yaml\\Yaml;'"
                        + " '$p = trim(file_get_contents(\"/opt/baikal/.admin-pwd\"));'"
                        + " '$cfg = ['"
                        + " '  \"system\" => ['"
                        + " '    \"configured_version\" => \"0.13.1\",'"
                        + " '    \"timezone\" => \"Asia/Shanghai\",'"
                        + " '    \"card_enabled\" => true,'"
                        + " '    \"cal_enabled\" => true,'"
                        + " '    \"invite_from\" => \"\",'"
                        + " '    \"dav_auth_type\" => \"Digest\",'"
                        + " '    \"admin_passwordhash\" => hash(\"sha256\", \"admin:BaikalDAV:\" . $p),'"
                        + " '    \"failed_access_message\" => \"user %u authentication failure for Baikal\",'"
                        + " '    \"auth_realm\" => \"BaikalDAV\",'"
                        + " '    \"base_uri\" => \"\",'"
                        + " '  ],'"
                        + " '  \"database\" => ['"
                        + " '    \"sqlite_file\" => \"/opt/baikal/Specific/db/db.sqlite\",'"
                        + " '    \"backend\" => \"sqlite\",'"
                        + " '    \"mysql_host\" => \"\",'"
                        + " '    \"mysql_dbname\" => \"\",'"
                        + " '    \"mysql_username\" => \"\",'"
                        + " '    \"mysql_password\" => \"\",'"
                        + " '    \"mysql_ca_cert\" => \"\",'"
                        + " '    \"encryption_key\" => bin2hex(random_bytes(16)),'"
                        + " '    \"pgsql_host\" => \"\",'"
                        + " '    \"pgsql_dbname\" => \"\",'"
                        + " '    \"pgsql_username\" => \"\",'"
                        + " '    \"pgsql_password\" => \"\",'"
                        + " '  ],'"
                        + " '];'"
                        + " 'file_put_contents(\"/opt/baikal/config/baikal.yaml\", Yaml::dump($cfg, 4));'"
                        + " 'echo \"BAIKAL-INIT-OK\\n\";'"
                        + " > setup.php"
                        + " && php setup.php"
                        + " && rm -f setup.php"
                        + " ; fi"
                        + " && touch Specific/INSTALL_DISABLED"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/baikal/html'"
                        + " 'exec php -S 0.0.0.0:8114 -t /opt/baikal/html'"
                        + " > /opt/baikal/serve.sh"
                        + " && chmod +x /opt/baikal/serve.sh"
                        + " && sh -n /opt/baikal/serve.sh"
                        + " && test -s Specific/db/db.sqlite"
                        + " && test -s config/baikal.yaml"
                        + " && echo BAIKAL-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-xml php8.2-mbstring php8.2-intl php8.2-curl",
                startCmd("/opt/baikal/html",
                        "php -S 0.0.0.0:8114 -t /opt/baikal/html", "8114"),
                "/opt/baikal/config/baikal.yaml",
                ""));

        out.add(new Tpl(
                "shaarli",
                "Shaarli 书签收藏",
                "8115",
                "/opt/shaarli",
                "极简书签与链接收藏：浏览器分享链接、加标签与备注、按时间线检索，支持公开分享与 RSS 输出；"
                        + "PHP 文件存储免数据库，装完自动建好 admin 随机强密码（详情页可看可复制）",
                proxyFirst("https://github.com/shaarli/Shaarli/releases/download/v0.17.0/shaarli-v0.17.0-full.zip"),
                "/opt/shaarli/shaarli.zip",
                "mkdir -p /opt/shaarli && cd /opt/shaarli"
                        + " && unzip -qo shaarli.zip"
                        + " && cp -a Shaarli/. ."
                        + " && rm -rf Shaarli"
                        + " && sed -i '53s/.*/session_set_cookie_params($cookie[\"lifetime\"], $cookiedir, \"\");/' init.php"
                        + " && sed -i '302s/.*/        session_set_cookie_params($lifeTime, $path, \"\");/' application/security/SessionManager.php"
                        + " && php -l init.php >/dev/null"
                        + " && php -l application/security/SessionManager.php >/dev/null"
                        + " && mkdir -p data cache tmp pagecache"
                        + " && chmod -R u+rwX data cache tmp pagecache"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s data/config.json.php ]; then"
                        + " printf '%s\\n'"
                        + " '<?php'"
                        + " '$p = trim(file_get_contents(\"/opt/shaarli/.admin-pwd\"));'"
                        + " '$salt = bin2hex(random_bytes(20));'"
                        + " '$conf = ['"
                        + " '  \"credentials\" => [\"login\" => \"admin\", \"hash\" => sha1($p . \"admin\" . $salt), \"salt\" => $salt],'"
                        + " '  \"general\" => [\"title\" => \"AgentOS 书签\", \"timezone\" => \"Asia/Shanghai\", \"header_link\" => \"/\", \"enabled_plugins\" => [\"qrcode\"], \"links_per_page\" => 20],'"
                        + " '  \"security\" => [\"session_protection_disabled\" => false, \"ban_after\" => 4, \"ban_duration\" => 1800, \"open_shaarli\" => false],'"
                        + " '  \"privacy\" => [\"default_private_links\" => false, \"hide_public_links\" => false, \"force_login\" => false, \"hide_timestamps\" => false, \"remember_user_default\" => true],'"
                        + " '  \"updates\" => [\"check_updates\" => false],'"
                        + " '  \"api\" => [\"enabled\" => false],'"
                        + " '];'"
                        + " '$out = \"<?php /*\\n\" . json_encode($conf, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) . \"\\n*/ ?>\";'"
                        + " 'file_put_contents(\"/opt/shaarli/data/config.json.php\", $out);'"
                        + " 'echo \"SHAARLI-INIT-OK\\n\";'"
                        + " > setup.php"
                        + " && php setup.php"
                        + " && rm -f setup.php"
                        + " ; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/shaarli'"
                        + " 'exec php -S 0.0.0.0:8115 -t /opt/shaarli'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -s data/config.json.php"
                        + " && echo SHAARLI-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-xml php8.2-mbstring php8.2-curl php8.2-gd php8.2-intl php8.2-zip",
                startCmd("/opt/shaarli",
                        "php -S 0.0.0.0:8115 -t /opt/shaarli", "8115"),
                "/opt/shaarli/data/config.json.php",
                ""));

        out.add(new Tpl(
                "statping",
                "Statping 状态监控",
                "8116",
                "/opt/statping",
                "轻量网页版服务状态页与可用性监控：HTTP / TCP / Ping 定时探测、状态页展示、故障通知与历史曲线；"
                        + "单二进制 + SQLite，装完自动建好 admin 随机强密码（详情页可看可复制）",
                proxyFirst("https://github.com/statping-ng/statping-ng/releases/download/v0.93.0/statping-linux-arm64.tar.gz"),
                "/opt/statping/statping.tar.gz",
                "mkdir -p /opt/statping && cd /opt/statping"
                        + " && tar xzf statping.tar.gz"
                        + " && chmod +x statping"
                        + " && test -x statping"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && chmod 0777 /opt/statping"
                        + " && if [ ! -s config.yml ]; then printf '%s\\n'"
                        + " 'connection: sqlite'"
                        + " 'language: en'"
                        + " 'allow_reports: false'"
                        + " 'sample_data: false'"
                        + " 'use_cdn: false'"
                        + " 'disable_colors: false'"
                        + " > config.yml; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/statping'"
                        + " 'P=$(cat .admin-pwd)'"
                        + " 'export STATPING_DIR=/opt/statping'"
                        + " 'export DB_CONN=sqlite'"
                        + " 'export ADMIN_USER=admin'"
                        + " 'export ADMIN_PASSWORD=\"$P\"'"
                        + " 'export ADMIN_EMAIL=admin@example.com'"
                        + " 'export NAME=\"AgentOS 状态监控\"'"
                        + " 'export DESCRIPTION=\"局域网服务可用性状态页\"'"
                        + " 'export DOMAIN=\"http://__LAN_IP__:8116\"'"
                        + " 'export SAMPLE_DATA=false'"
                        + " 'export ALLOW_REPORTS=false'"
                        + " 'exec ./statping --port 8116'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo STATPING-OK",
                "",
                startCmd("/opt/statping", "./serve.sh", "8116"),
                "/opt/statping/serve.sh",
                ""));

        out.add(new Tpl(
                "cloudreve",
                "Cloudreve 云盘",
                "8117",
                "/opt/cloudreve",
                "可视化个人云盘：上传 / 文件夹 / 分享链接与 WebDAV，单二进制 + SQLite，自动生成 admin 随机强密码",
                proxyFirst("https://github.com/cloudreve/Cloudreve/releases/download/4.20.0/cloudreve_4.20.0_linux_arm64.tar.gz"),
                "/opt/cloudreve/cloudreve.tar.gz",
                "mkdir -p /opt/cloudreve && cd /opt/cloudreve"
                        + " && tar xzf cloudreve.tar.gz"
                        + " && chmod +x cloudreve"
                        + " && test -x cloudreve"
                        + " && mkdir -p data"
                        + " && if [ -s data/cloudreve.db ] && ! python3 -c 'import sqlite3,sys; c=sqlite3.connect(\"/opt/cloudreve/data/cloudreve.db\"); n=c.execute(\"select count(*) from users where email=? and group_users=1\",(\"admin@cloudreve.org\",)).fetchone()[0]; c.close(); sys.exit(0 if n>=1 else 1)' >/dev/null 2>&1; then rm -f data/cloudreve.db data/cloudreve.db-shm data/cloudreve.db-wal; fi"
                        + " && if [ ! -s data/cloudreve.db ]; then rm -f .admin-pwd init.log .init.pid; fi"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s data/cloudreve.db ]; then"
                        + " (export CR_CONF_System__Listen=:8117 CR_CONF_Database__DBFile=/opt/cloudreve/data/cloudreve.db; ./cloudreve -w -c /opt/cloudreve/data/conf.ini > init.log 2>&1 & echo $! > .init.pid);"
                        + " CP=$(cat .init.pid); ok=0; i=0; while [ $i -lt 30 ]; do if python3 -c 'import urllib.request; urllib.request.urlopen(\"http://127.0.0.1:8117/\", timeout=1)' >/dev/null 2>&1; then ok=1; break; fi; i=$((i+1)); sleep 1; done;"
                        + " [ \"$ok\" = 1 ] || { cat init.log; kill \"$CP\" 2>/dev/null; rm -f .init.pid; exit 1; };"
                        + " python3 -c 'import json,urllib.request,sys; p=open(\"/opt/cloudreve/.admin-pwd\").read().strip(); d=json.dumps({\"email\":\"admin@cloudreve.org\",\"password\":p,\"language\":\"zh-CN\"}).encode(); r=urllib.request.urlopen(urllib.request.Request(\"http://127.0.0.1:8117/api/v4/user\",data=d,headers={\"Content-Type\":\"application/json\"}),timeout=10); j=json.loads(r.read().decode()); print(j); sys.exit(0 if j.get(\"code\")==0 else 1)' || { echo REGISTER_FAIL; kill \"$CP\" 2>/dev/null; rm -f .init.pid; exit 1; };"
                        + " kill \"$CP\" 2>/dev/null || true; sleep 2; kill -9 \"$CP\" 2>/dev/null || true; rm -f .init.pid;"
                        + " python3 -c 'import sqlite3; c=sqlite3.connect(\"/opt/cloudreve/data/cloudreve.db\"); n=c.execute(\"update users set group_users=1 where email=?\",(\"admin@cloudreve.org\",)).rowcount; c.commit(); print(\"ADMIN_ROWS\", n); c.close(); raise SystemExit(0 if n==1 else 1)' || { echo ADMIN_FAIL; exit 1; };"
                        + " fi"
                        + " && if [ -f data/conf.ini ]; then sed -i 's/^Listen *= *:5212.*/Listen = :8117/' data/conf.ini; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/cloudreve'"
                        + " 'export CR_CONF_System__Listen=:8117'"
                        + " 'export CR_CONF_Database__DBFile=/opt/cloudreve/data/cloudreve.db'"
                        + " 'exec ./cloudreve -w -c /opt/cloudreve/data/conf.ini'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && test -s data/cloudreve.db"
                        + " && echo CLOUDREVE-OK",
                "",
                startCmd("/opt/cloudreve", "./serve.sh", "8117"),
                "/opt/cloudreve/data/conf.ini",
                ""));

        out.add(new Tpl(
                "gokapi",
                "Gokapi 文件分享",
                "8118",
                "/opt/gokapi",
                "带过期时间的一次性文件分享：生成下载链接可设次数/密码，管理后台随机强密码",
                proxyFirst("https://github.com/Forceu/Gokapi/releases/download/v2.2.4/gokapi-2.2.4_linux-arm64.zip"),
                "/opt/gokapi/gokapi.zip",
                "mkdir -p /opt/gokapi/config /opt/gokapi/data && cd /opt/gokapi"
                        + " && unzip -qo gokapi.zip"
                        + " && chmod +x gokapi"
                        + " && test -x gokapi"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && chmod 0777 /opt/gokapi /opt/gokapi/config /opt/gokapi/data"
                        + " && if [ ! -s config/config.json ]; then"
                        + " S1=$(od -An -N15 -tx1 | tr -d ' \\n');"
                        + " S2=$(od -An -N15 -tx1 | tr -d ' \\n');"
                        + " printf '{\\n  \"Authentication\": {\\n    \"Method\": 0,\\n    \"SaltAdmin\": \"%s\",\\n    \"SaltFiles\": \"%s\",\\n    \"Username\": \"admin\",\\n    \"HeaderKey\": \"\",\\n    \"OauthProvider\": \"\",\\n    \"OAuthClientId\": \"\",\\n    \"OAuthClientSecret\": \"\",\\n    \"OauthGroupScope\": \"\",\\n    \"OAuthRecheckInterval\": 0,\\n    \"OAuthGroups\": null,\\n    \"OnlyRegisteredUsers\": false\\n  },\\n  \"Port\": \":8118\",\\n  \"ServerUrl\": \"http://__LAN_IP__:8118/\",\\n  \"RedirectUrl\": \"http://__LAN_IP__:8118/admin\",\\n  \"PublicName\": \"AgentOS 文件分享\",\\n  \"DataDir\": \"/opt/gokapi/data\",\\n  \"DatabaseUrl\": \"sqlite:///opt/gokapi/data/gokapi.sqlite\",\\n  \"ConfigVersion\": 22,\\n  \"MaxFileSizeMB\": 10240,\\n  \"MaxMemory\": 50,\\n  \"ChunkSize\": 45,\\n  \"MaxParallelUploads\": 4,\\n  \"Encryption\": {\\n    \"Level\": 0,\\n    \"Cipher\": null,\\n    \"Salt\": \"\",\\n    \"Checksum\": \"\",\\n    \"ChecksumSalt\": \"\"\\n  },\\n  \"UseSsl\": false,\\n  \"PicturesAlwaysLocal\": false,\\n  \"SaveIp\": true,\\n  \"IncludeFilename\": true\\n}\\n' \"$S1\" \"$S2\" > config/config.json;"
                        + " fi"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -s data/gokapi.sqlite ]; then ./gokapi --deployment-password \"$P\" > init.log 2>&1; fi"
                        + " && test -s config/config.json"
                        + " && test -s data/gokapi.sqlite"
                        + " && mkdir -p fakeproc"
                        + " && printf 'cpu  1 0 1 1 0 0 0 0 0 0\\ncpu0 1 0 1 1 0 0 0 0 0 0\\n' > fakeproc/stat"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOST_PROC=/opt/gokapi/fakeproc'"
                        + " 'cd /opt/gokapi'"
                        + " 'exec ./gokapi'"
                        + " > serve.sh"
                        + " && chmod +x serve.sh"
                        + " && sh -n serve.sh"
                        + " && echo GOKAPI-OK",
                "unzip",
                startCmd("/opt/gokapi", "./serve.sh", "8118"),
                "/opt/gokapi/config/config.json",
                ""));

        out.add(new Tpl(
                "linkstack",
                "LinkStack 链接页",
                "8119",
                "/opt/linkstack",
                "个人链接聚合页 / 轻量主页：后台添加社交按钮与自定义主题，Laravel + SQLite，随机强密码",
                proxyFirst("https://github.com/LinkStackOrg/LinkStack/releases/download/v4.8.8/linkstack.zip"),
                "/opt/linkstack/linkstack.zip",
                "mkdir -p /opt/linkstack && cd /opt/linkstack"
                        + " && unzip -qo linkstack.zip"
                        + " && cp -a linkstack/. ."
                        + " && rm -rf linkstack"
                        + " && rm -f INSTALLING INSTALLERLOCK"
                        + " && mkdir -p storage/app storage/framework/cache/data storage/framework/sessions storage/framework/views storage/logs bootstrap/cache"
                        + " && touch storage/app/ISINSTALLED"
                        + " && [ -f config/advanced-config.php ] || cp storage/templates/advanced-config.php config/advanced-config.php"
                        + " && chmod 0777 /opt/linkstack /opt/linkstack/storage /opt/linkstack/bootstrap/cache /opt/linkstack/database"
                        + " && chmod -R u+rwX storage bootstrap/cache database"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && sed -i 's/^APP_NAME=.*/APP_NAME=\"AgentOS LinkStack\"/' .env"
                        + " && sed -i 's/^APP_ENV=.*/APP_ENV=production/' .env"
                        + " && sed -i 's/^APP_DEBUG=.*/APP_DEBUG=false/' .env"
                        + " && sed -i 's|^APP_URL=.*|APP_URL=http://__LAN_IP__:8119|' .env"
                        + " && sed -i 's/^MAIL_MAILER=.*/MAIL_MAILER=log/' .env"
                        + " && sed -i 's/^NOTIFY_EVENTS=.*/NOTIFY_EVENTS=false/' .env"
                        + " && sed -i 's/^NOTIFY_UPDATES=.*/NOTIFY_UPDATES=false/' .env"
                        + " && sed -i 's/^ENABLE_THEME_UPDATER=.*/ENABLE_THEME_UPDATER=false/' .env"
                        + " && if ! grep -q '^APP_KEY=base64:' .env; then php artisan key:generate --force --no-interaction >/dev/null 2>&1; fi"
                        + " && grep -q '^APP_KEY=base64:' .env"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " 'require __DIR__ . \"/vendor/autoload.php\";'"
                        + " '$app = require_once __DIR__ . \"/bootstrap/app.php\";'"
                        + " '$app->make(Illuminate\\Contracts\\Console\\Kernel::class)->bootstrap();'"
                        + " '$p = trim(file_get_contents(__DIR__ . \"/.admin-pwd\"));'"
                        + " 'if (!Illuminate\\Support\\Facades\\DB::table(\"users\")->where(\"name\", \"admin\")->exists()) {'"
                        + " '  Illuminate\\Support\\Facades\\DB::table(\"users\")->insert(['"
                        + " '    \"id\" => 1,'"
                        + " '    \"name\" => \"admin\",'"
                        + " '    \"email\" => \"admin@example.com\",'"
                        + " '    \"email_verified_at\" => now(),'"
                        + " '    \"password\" => Illuminate\\Support\\Facades\\Hash::make($p),'"
                        + " '    \"littlelink_name\" => \"admin\",'"
                        + " '    \"littlelink_description\" => \"admin page\",'"
                        + " '    \"role\" => \"admin\",'"
                        + " '    \"block\" => \"no\",'"
                        + " '    \"created_at\" => now(),'"
                        + " '    \"updated_at\" => now(),'"
                        + " '  ]);'"
                        + " '}'"
                        + " 'echo \"LINKSTACK-ADMIN-OK\\n\";'"
                        + " > setup.php"
                        + " && php setup.php"
                        + " && rm -f setup.php"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$uri = urldecode(parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH));'"
                        + " 'if ($uri !== \"/\" && is_file(__DIR__ . $uri)) {'"
                        + " '  $ext = strtolower(pathinfo($uri, PATHINFO_EXTENSION));'"
                        + " '  if (in_array($ext, [\"css\", \"js\", \"map\", \"png\", \"jpg\", \"jpeg\", \"gif\", \"svg\", \"ico\", \"webp\", \"woff\", \"woff2\", \"ttf\", \"eot\", \"otf\"])) {'"
                        + " '    return false;'"
                        + " '  }'"
                        + " '  http_response_code(404);'"
                        + " '  return true;'"
                        + " '}'"
                        + " 'require_once __DIR__ . \"/index.php\";'"
                        + " 'return true;'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && test -s database/database.sqlite"
                        + " && echo LINKSTACK-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-xml php8.2-mbstring php8.2-curl php8.2-gd php8.2-intl php8.2-zip php8.2-bcmath",
                startCmd("/opt/linkstack",
                        "php -S 0.0.0.0:8119 -t /opt/linkstack /opt/linkstack/router.php", "8119"),
                "/opt/linkstack/.env",
                ""));

        out.add(new Tpl(
                "silverbullet",
                "SilverBullet 笔记",
                "8120",
                "/opt/silverbullet",
                "Markdown 笔记与轻量知识库：目录即文件、页面互链、离线可编辑，单二进制运行，随机强密码",
                proxyFirst("https://github.com/silverbulletmd/silverbullet/releases/download/2.11.1/silverbullet-server-linux-aarch64.zip"),
                "/opt/silverbullet/sb.zip",
                "mkdir -p /opt/silverbullet && cd /opt/silverbullet"
                        + " && unzip -qo sb.zip"
                        + " && rm -f sb.zip"
                        + " && chmod +x silverbullet"
                        + " && test -x silverbullet"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s index.md ]; then printf '# Home\\n\\n欢迎使用 SilverBullet 笔记。\\n' > index.md; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export SB_HOSTNAME=0.0.0.0'"
                        + " 'export SB_PORT=8120'"
                        + " 'export SB_FOLDER=/opt/silverbullet'"
                        + " 'export SB_USER=\"admin:$(cat /opt/silverbullet/.admin-pwd)\"'"
                        + " 'exec ./silverbullet'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo SILVERBULLET-OK",
                "unzip",
                startCmd("/opt/silverbullet", "sh start.sh", "8120"),
                "/opt/silverbullet/index.md",
                ""));

        out.add(new Tpl(
                "grocy",
                "Grocy 家庭管家",
                "8121",
                "/opt/grocy",
                "家庭库存、购物清单、家务与保质期提醒：PHP + SQLite 免数据库，随机强密码",
                proxyFirst("https://github.com/grocy/grocy/releases/download/v4.5.0/grocy_4.5.0.zip"),
                "/opt/grocy/grocy.zip",
                "mkdir -p /opt/grocy/data && cd /opt/grocy"
                        + " && unzip -qo grocy.zip"
                        + " && rm -f grocy.zip"
                        + " && [ -f data/config.php ] || cp -f config-dist.php data/config.php"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && sed -i \"s#password_hash('admin', PASSWORD_DEFAULT)#password_hash(trim(file_get_contents('/opt/grocy/.admin-pwd')), PASSWORD_DEFAULT)#\" migrations/0027.php"
                        + " && grep -q 'file_get_contents.*admin-pwd' migrations/0027.php"
                        + " && chmod -R 0777 data"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$uri = parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH);'"
                        + " '$file = __DIR__ . \"/public\" . $uri;'"
                        + " 'if ($uri !== \"/\" && is_file($file)) {'"
                        + " '  return false;'"
                        + " '}'"
                        + " 'require __DIR__ . \"/public/index.php\";'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && php -l migrations/0027.php >/dev/null"
                        + " && echo GROCY-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-mbstring php8.2-intl php8.2-gd php8.2-zip php8.2-curl php8.2-xml",
                startCmd("/opt/grocy",
                        "php -S 0.0.0.0:8121 -t /opt/grocy/public /opt/grocy/router.php", "8121"),
                "/opt/grocy/data/config.php",
                ""));

        out.add(new Tpl(
                "linkace",
                "LinkAce 书签管理",
                "8122",
                "/opt/linkace",
                "带网页归档、标签分类和全文搜索的书签收藏库：PHP + SQLite，装完自带随机管理员密码",
                proxyFirst("https://github.com/Kovah/LinkAce/releases/download/v2.6.5/linkace-v2.6.5.zip"),
                "/opt/linkace/linkace.zip",
                "mkdir -p /opt/linkace && cd /opt/linkace"
                        + " && unzip -qo linkace.zip"
                        + " && rm -f linkace.zip"
                        + " && cp -f .env.sqlite.production .env"
                        + " && sed -i 's|^APP_URL=.*|APP_URL=http://__LAN_IP__:8122|' .env"
                        + " && sed -i 's|^DB_DATABASE=.*|DB_DATABASE=/opt/linkace/database/database.sqlite|' .env"
                        + " && printf '\\nAPP_ENV=production\\nAPP_DEBUG=false\\nLOG_CHANNEL=daily\\n' >> .env"
                        + " && mkdir -p storage/app/public storage/app/backups storage/app/temp storage/framework/cache/data storage/framework/sessions storage/framework/views storage/logs bootstrap/cache database"
                        + " && chmod -R 0777 storage bootstrap/cache database"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && (grep -q '^APP_KEY=base64:' .env || php artisan key:generate --force --no-interaction >/dev/null)"
                        + " && grep -q '^APP_KEY=base64:' .env"
                        + " && php artisan migrate --force --no-interaction"
                        + " && php artisan setup:complete --no-interaction"
                        + " && (php -r '$db=new PDO(\"sqlite:/opt/linkace/database/database.sqlite\"); exit($db->query(\"select count(*) from users where id>0\")->fetchColumn()>0?0:1);' || php artisan registeruser admin admin@example.com \"$(cat /opt/linkace/.admin-pwd)\" --admin --no-interaction)"
                        + " && (php artisan storage:link --no-interaction >/dev/null 2>&1 || true)"
                        + " && (php artisan optimize:clear --no-interaction >/dev/null 2>&1 || true)"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$uri = urldecode(parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH));'"
                        + " 'if ($uri !== \"/\" && is_file(__DIR__ . \"/public\" . $uri)) { return false; }'"
                        + " 'require_once __DIR__ . \"/public/index.php\";'"
                        + " 'return true;'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && test -s database/database.sqlite"
                        + " && test -s .env"
                        + " && echo LINKACE-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-mbstring php8.2-intl php8.2-gd php8.2-zip php8.2-curl php8.2-xml php8.2-bcmath",
                startCmd("/opt/linkace",
                        "php -S 0.0.0.0:8122 -t /opt/linkace/public /opt/linkace/router.php", "8122"),
                "/opt/linkace/.env",
                ""));

        out.add(new Tpl(
                "netdata",
                "Netdata 实时监控",
                "19999",
                "/opt/netdata",
                "实时监控图表：内存占用、磁盘空间、运行时长等，秒级刷新（Android 权限限制下 CPU/网络/进程图表可能为空；仅内网使用，无内置登录）",
                new String[]{},
                "",
                "mkdir -p /opt/netdata/debs /opt/netdata/etc /opt/netdata/cache /opt/netdata/lib /opt/netdata/log /opt/netdata/run"
                        + " && cd /opt/netdata/debs"
                        + " && apt-get -o APT::Sandbox::User=root download netdata-core netdata-web netdata-plugins-bash >/dev/null 2>&1"
                        + " && rm -rf /opt/netdata/pkg && mkdir -p /opt/netdata/pkg"
                        + " && for f in *.deb; do dpkg-deb -x \"$f\" /opt/netdata/pkg; done"
                        + " && cp -a /opt/netdata/pkg/usr/. /usr/"
                        + " && rm -rf /opt/netdata/pkg"
                        + " && test -x /usr/sbin/netdata"
                        + " && test -f /usr/share/netdata/web/index.html"
                        + " && printf '%s\\n'"
                        + " '[global]'"
                        + " '    run as user = root'"
                        + " '    bind socket to IP = 0.0.0.0'"
                        + " ''"
                        + " '[web]'"
                        + " '    bind to = *'"
                        + " '    default port = 19999'"
                        + " ''"
                        + " '[directories]'"
                        + " '    config = /opt/netdata/etc'"
                        + " '    stock config = /usr/lib/netdata/conf.d'"
                        + " '    cache = /opt/netdata/cache'"
                        + " '    lib = /opt/netdata/lib'"
                        + " '    log = /opt/netdata/log'"
                        + " '    run = /opt/netdata/run'"
                        + " '    web = /usr/share/netdata/web'"
                        + " ''"
                        + " '[logs]'"
                        + " '    error log = /opt/netdata/log/error.log'"
                        + " '    debug log = /opt/netdata/log/debug.log'"
                        + " '    access log = /opt/netdata/log/access.log'"
                        + " ''"
                        + " '[plugins]'"
                        + " '    apps = no'"
                        + " '    charts.d = no'"
                        + " '    cups = no'"
                        + " '    go.d = no'"
                        + " '    nfacct = no'"
                        + " '    node.d = no'"
                        + " '    perf = no'"
                        + " '    python.d = no'"
                        + " '    statsd = no'"
                        + " '    tc = no'"
                        + " '    idlejitter = no'"
                        + " > /opt/netdata/netdata.conf"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec /usr/sbin/netdata -D -c /opt/netdata/netdata.conf -p 19999 >/dev/null 2>&1'"
                        + " > /opt/netdata/start.sh"
                        + " && chmod +x /opt/netdata/start.sh"
                        + " && sh -n /opt/netdata/start.sh"
                        + " && echo NETDATA-OK",
                "libcap2-bin lsb-base libjson-c5 liblz4-1 libmnl0 libnetfilter-acct1 libssl3 libuv1 fonts-font-awesome fonts-glyphicons-halflings libjs-bootstrap",
                startCmd("/opt/netdata", "sh start.sh", "19999"),
                "/opt/netdata/netdata.conf",
                ""));

        out.add(new Tpl(
                "glances",
                "Glances 系统监控",
                "61208",
                "/opt/glances",
                "轻量监控网页：网页登录后查看内存占用等基础指标（Android 权限限制下仅启用可用指标），随机强密码",
                new String[]{},
                "",
                "mkdir -p /opt/glances/debs"
                        + " && cd /opt/glances/debs"
                        + " && apt-get -o APT::Sandbox::User=root download glances >/dev/null 2>&1"
                        + " && rm -rf /opt/glances/pkg && mkdir -p /opt/glances/pkg"
                        + " && dpkg-deb -x glances_*.deb /opt/glances/pkg"
                        + " && cp -a /opt/glances/pkg/usr/. /usr/"
                        + " && rm -rf /opt/glances/pkg"
                        + " && test -x /usr/bin/glances"
                        + " && if [ ! -s /opt/glances/.admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > /opt/glances/.admin-pwd; fi"
                        + " && chmod 600 /opt/glances/.admin-pwd"
                        + " && mkdir -p /root/.config/glances"
                        + " && python3 -c \"import hashlib,secrets; p=open('/opt/glances/.admin-pwd').read().strip(); s=secrets.token_hex(8); h=hashlib.sha256((s+hashlib.sha256(p.encode()).hexdigest()).encode()).hexdigest(); open('/root/.config/glances/admin.pwd','w').write(s+chr(36)+h)\""
                        + " && chmod 600 /root/.config/glances/admin.pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export HOME=/root'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec /usr/bin/glances -w -B 0.0.0.0 -p 61208 -u admin --disable-plugin all --enable-plugin mem,fs >/dev/null 2>&1'"
                        + " > /opt/glances/start.sh"
                        + " && chmod +x /opt/glances/start.sh"
                        + " && sh -n /opt/glances/start.sh"
                        + " && echo GLANCES-OK",
                "python3-pkg-resources python3-defusedxml python3-packaging python3-psutil python3-ujson python3-bottle",
                startCmd("/opt/glances", "sh start.sh", "61208"),
                "/opt/glances/start.sh",
                ""));

        out.add(new Tpl(
                "microbin",
                "MicroBin 临时分享",
                "8123",
                "/opt/microbin",
                "临时文本/文件/短链接分享：单二进制 + SQLite，支持二维码、过期时间与阅后即焚，HTTP Basic 随机强密码",
                proxyFirst("https://github.com/szabodanika/microbin/releases/download/v2.1.0/microbin-v2.1.0-aarch64-unknown-linux-musl.tar.gz"),
                "/opt/microbin/microbin.tar.gz",
                "mkdir -p /opt/microbin/data && cd /opt/microbin"
                        + " && tar xzf microbin.tar.gz"
                        + " && chmod +x microbin"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'P=$(cat /opt/microbin/.admin-pwd)'"
                        + " 'exec /opt/microbin/microbin -p 8123 -b 0.0.0.0 --data-dir /opt/microbin/data --auth-basic-username admin --auth-basic-password \"$P\" --auth-admin-username admin --auth-admin-password \"$P\" --title \"MicroBin 临时分享\" --disable-telemetry --disable-update-checking'"
                        + " > /opt/microbin/start.sh"
                        + " && chmod +x /opt/microbin/start.sh"
                        + " && sh -n /opt/microbin/start.sh"
                        + " && test -x microbin"
                        + " && echo MICROBIN-OK",
                "",
                startCmd("/opt/microbin", "sh start.sh", "8123"),
                "/opt/microbin/start.sh",
                ""));

        out.add(new Tpl(
                "miniserve",
                "Miniserve 局域网文件分享",
                "8124",
                "/opt/miniserve",
                "局域网临时文件分享：单二进制，网页上传/下载、二维码、在线打包 ZIP，HTTP Basic 随机强密码",
                proxyFirst("https://github.com/svenstaro/miniserve/releases/download/v0.35.0/miniserve-0.35.0-aarch64-unknown-linux-musl"),
                "/opt/miniserve/miniserve",
                "mkdir -p /opt/miniserve/files && cd /opt/miniserve"
                        + " && chmod +x miniserve"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'P=$(cat /opt/miniserve/.admin-pwd)'"
                        + " 'exec /opt/miniserve/miniserve -p 8124 -a \"admin:$P\" -u -q -z -o rename -t \"Miniserve 局域网文件分享\" /opt/miniserve/files'"
                        + " > /opt/miniserve/start.sh"
                        + " && chmod +x /opt/miniserve/start.sh"
                        + " && sh -n /opt/miniserve/start.sh"
                        + " && test -x miniserve"
                        + " && echo MINISERVE-OK",
                "",
                startCmd("/opt/miniserve", "sh start.sh", "8124"),
                "/opt/miniserve/start.sh",
                ""));

        out.add(new Tpl(
                "rssbridge",
                "RSS-Bridge 信息源生成",
                "8125",
                "/opt/rssbridge",
                "把没有 RSS 的网站生成 RSS 源，配合 FreshRSS 订阅；PHP 应用 + 随机 Basic 认证（账号 admin）",
                proxyFirst("https://github.com/RSS-Bridge/rss-bridge/archive/refs/tags/2026-12-19.zip"),
                "/opt/rssbridge/rssbridge.zip",
                "mkdir -p /opt/rssbridge && cd /opt/rssbridge"
                        + " && unzip -qo rssbridge.zip"
                        + " && cp -a rss-bridge-2026-12-19/. ."
                        + " && rm -rf rss-bridge-2026-12-19"
                        + " && mkdir -p cache caches"
                        + " && chmod -R 0777 cache caches"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && (test -s config.ini.php || cp config.default.ini.php config.ini.php)"
                        + " && sed -i 's|^timezone = .*|timezone = \"Asia/Shanghai\"|' config.ini.php"
                        + " && if [ ! -f vendor/autoload.php ]; then"
                        + " (curl -fsSL https://mirrors.aliyun.com/composer/composer.phar -o composer.phar || curl -fsSL https://getcomposer.org/download/latest-stable/composer.phar -o composer.phar)"
                        + " && COMPOSER_ALLOW_SUPERUSER=1 php composer.phar config repo.packagist composer https://mirrors.aliyun.com/composer/"
                        + " && COMPOSER_ALLOW_SUPERUSER=1 php composer.phar install --no-dev --no-interaction --prefer-dist --optimize-autoloader --no-progress"
                        + " ; fi"
                        + " && test -f vendor/autoload.php"
                        + " && rm -f composer.phar"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$pwd = trim(@file_get_contents(__DIR__ . \"/.admin-pwd\"));'"
                        + " '$u = isset($_SERVER[\"PHP_AUTH_USER\"]) ? $_SERVER[\"PHP_AUTH_USER\"] : \"\";'"
                        + " '$p = isset($_SERVER[\"PHP_AUTH_PW\"]) ? $_SERVER[\"PHP_AUTH_PW\"] : \"\";'"
                        + " 'if ($u === \"\" && !empty($_SERVER[\"HTTP_AUTHORIZATION\"]) && preg_match(\"/^Basic\\s+(.+)$/i\", $_SERVER[\"HTTP_AUTHORIZATION\"], $m)) {'"
                        + " '    $d = base64_decode($m[1]);'"
                        + " '    if (strpos($d, \":\") !== false) { list($u, $p) = explode(\":\", $d, 2); }'"
                        + " '}'"
                        + " 'if ($pwd === \"\" || $u !== \"admin\" || !hash_equals($pwd, $p)) {'"
                        + " '    header(\"WWW-Authenticate: Basic realm=\\\"RSS-Bridge\\\"\");'"
                        + " '    http_response_code(401);'"
                        + " '    echo \"Authentication required\";'"
                        + " '    exit;'"
                        + " '}'"
                        + " '$uri = urldecode(parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH));'"
                        + " 'if ($uri !== \"/\" && is_file(__DIR__ . $uri)) { return false; }'"
                        + " 'require __DIR__ . \"/index.php\";'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && echo RSSBRIDGE-OK",
                "unzip php8.2-cli php8.2-sqlite3 php8.2-mbstring php8.2-intl php8.2-gd php8.2-zip php8.2-curl php8.2-xml php8.2-bcmath curl",
                startCmd("/opt/rssbridge", "php -S 0.0.0.0:8125 -t /opt/rssbridge /opt/rssbridge/router.php", "8125"),
                "/opt/rssbridge/config.ini.php",
                ""));

        out.add(new Tpl(
                "tiddlywiki",
                "TiddlyWiki 个人维基",
                "8126",
                "/opt/tiddlywiki",
                "个人维基笔记：Node 单文件运行，支持双向链接、标签与图文条目，HTTP Basic 随机强密码（账号 admin）",
                new String[]{
                        "https://registry.npmmirror.com/tiddlywiki/-/tiddlywiki-5.3.8.tgz",
                        "https://registry.npmjs.org/tiddlywiki/-/tiddlywiki-5.3.8.tgz"
                },
                "/opt/tiddlywiki/tiddlywiki.tgz",
                "mkdir -p /opt/tiddlywiki && cd /opt/tiddlywiki"
                        + " && if [ ! -f package/tiddlywiki.js ]; then tar xzf tiddlywiki.tgz; fi"
                        + " && test -f package/tiddlywiki.js"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -f wiki/tiddlywiki.info ]; then node package/tiddlywiki.js wiki --init server; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'P=$(cat /opt/tiddlywiki/.admin-pwd)'"
                        + " 'exec node /opt/tiddlywiki/package/tiddlywiki.js /opt/tiddlywiki/wiki --listen host=0.0.0.0 port=8126 username=admin password=\"$P\"'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo TIDDLYWIKI-OK",
                "nodejs",
                startCmd("/opt/tiddlywiki", "sh start.sh", "8126"),
                "/opt/tiddlywiki/start.sh",
                ""));

        out.add(new Tpl(
                "nodered",
                "Node-RED 自动化流程",
                "8127",
                "/opt/nodered",
                "可视化拖拽自动化：把定时、HTTP、文件与通知节点连成流程，网页编辑器带随机强密码（账号 admin）",
                new String[]{
                        "https://registry.npmmirror.com/npm/-/npm-10.9.2.tgz",
                        "https://registry.npmjs.org/npm/-/npm-10.9.2.tgz"
                },
                "/opt/nodered/npm.tgz",
                "mkdir -p /opt/nodered && cd /opt/nodered"
                        + " && if [ ! -f npm/package/bin/npm-cli.js ]; then mkdir -p npm && tar xzf npm.tgz -C npm; fi"
                        + " && test -f npm/package/bin/npm-cli.js"
                        + " && if [ ! -f node_modules/node-red/red.js ]; then"
                        + " npm_config_cache=/opt/nodered/.npm node npm/package/bin/npm-cli.js install --omit=dev --no-audit --no-fund --registry=https://registry.npmmirror.com node-red@4.1.20"
                        + " ; fi"
                        + " && rm -rf /opt/nodered/.npm"
                        + " && test -f node_modules/node-red/red.js"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && HASH=$(NODE_PATH=/opt/nodered/node_modules node -e 'try{var b=require(\"bcryptjs\")}catch(e){var b=require(\"/opt/nodered/node_modules/node-red/node_modules/bcryptjs\")}process.stdout.write(b.hashSync(process.argv[1],8))' \"$P\")"
                        + " && test -n \"$HASH\""
                        + " && printf '%s\\n'"
                        + " 'module.exports = {'"
                        + " '    uiPort: 8127,'"
                        + " '    uiHost: \"0.0.0.0\",'"
                        + " '    flowFile: \"flows.json\",'"
                        + " '    credentialSecret: false,'"
                        + " '    userDir: \"/opt/nodered\",'"
                        + " '    adminAuth: {'"
                        + " '        type: \"credentials\",'"
                        + " '        users: [{ username: \"admin\", password: \"__HASH__\", permissions: \"*\" }]'"
                        + " '    },'"
                        + " '    editorTheme: { projects: { enabled: false } },'"
                        + " '    logging: { console: { level: \"info\", metrics: false, audit: false } }'"
                        + " '};'"
                        + " > settings.js"
                        + " && sed -i \"s|__HASH__|$HASH|\" settings.js"
                        + " && node -e 'require(\"/opt/nodered/settings.js\")'"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec node /opt/nodered/node_modules/node-red/red.js --userDir /opt/nodered --settings /opt/nodered/settings.js'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo NODERED-OK",
                "nodejs",
                startCmd("/opt/nodered", "sh start.sh", "8127"),
                "/opt/nodered/settings.js",
                ""));

        out.add(new Tpl(
                "goatcounter",
                "GoatCounter 网站统计",
                "8128",
                "/opt/goatcounter",
                "轻量网站访问统计：单二进制 + SQLite，不采集 Cookie 与个人画像，自带管理后台（登录邮箱 admin@goatcounter.local）",
                proxyFirst("https://github.com/arp242/goatcounter/releases/download/v2.7.0/goatcounter-v2.7.0-linux-arm64.gz"),
                "/opt/goatcounter/goatcounter.gz",
                "mkdir -p /opt/goatcounter && cd /opt/goatcounter"
                        + " && if [ ! -x goatcounter ]; then gzip -dc goatcounter.gz > goatcounter && chmod +x goatcounter; fi"
                        + " && ./goatcounter version"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -s db.sqlite3 ]; then ./goatcounter db create site -createdb -db \"sqlite+/opt/goatcounter/db.sqlite3\" -vhost=\"__LAN_IP__\" -user.email=\"admin@goatcounter.local\" -user.password=\"$P\"; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/goatcounter'"
                        + " 'exec /opt/goatcounter/goatcounter serve -listen :8128 -tls http -public-port 8128 -db \"sqlite+/opt/goatcounter/db.sqlite3\" -automigrate'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo GOATCOUNTER-OK",
                "",
                startCmd("/opt/goatcounter", "sh start.sh", "8128"),
                "/opt/goatcounter/start.sh",
                ""));

        out.add(new Tpl(
                "ttyd",
                "ttyd 网页终端",
                "8129",
                "/opt/ttyd",
                "浏览器里的 Debian 终端：网页执行命令、看日志、改文件，HTTP Basic 随机强密码（账号 admin）",
                proxyFirst("https://github.com/tsl0922/ttyd/releases/download/1.7.7/ttyd.aarch64"),
                "/opt/ttyd/ttyd",
                "mkdir -p /opt/ttyd && cd /opt/ttyd"
                        + " && chmod +x ttyd"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'export TERM=xterm-256color'"
                        + " 'P=$(cat /opt/ttyd/.admin-pwd)'"
                        + " 'exec /opt/ttyd/ttyd -p 8129 -i 0.0.0.0 -c \"admin:$P\" -t disableLeaveAlert=true -t fontSize=15 /bin/bash'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && test -x ttyd"
                        + " && echo TTYD-OK",
                "",
                startCmd("/opt/ttyd", "sh start.sh", "8129"),
                "/opt/ttyd/start.sh",
                ""));

        out.add(new Tpl(
                "cyberchef",
                "CyberChef 编解码工具箱",
                "8130",
                "/opt/cyberchef",
                "浏览器里的数据处理神器：Base64、URL、哈希、加解密、JSON/CSV 转换与正则提取，HTTP Basic 随机强密码（账号 admin）",
                proxyFirst("https://github.com/gchq/CyberChef/releases/download/v11.7.0/CyberChef_2380912b8dc8bff57db7bee5826f03ce1ea9cbba.zip"),
                "/opt/cyberchef/cyberchef.zip",
                "mkdir -p /opt/cyberchef && cd /opt/cyberchef"
                        + " && unzip -qo cyberchef.zip"
                        + " && rm -f cyberchef.zip"
                        + " && test -f CyberChef_v11.7.0.html"
                        + " && cp -f CyberChef_v11.7.0.html index.html"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$pwd = trim(@file_get_contents(__DIR__ . \"/.admin-pwd\"));'"
                        + " '$u = isset($_SERVER[\"PHP_AUTH_USER\"]) ? $_SERVER[\"PHP_AUTH_USER\"] : \"\";'"
                        + " '$p = isset($_SERVER[\"PHP_AUTH_PW\"]) ? $_SERVER[\"PHP_AUTH_PW\"] : \"\";'"
                        + " 'if ($u === \"\" && !empty($_SERVER[\"HTTP_AUTHORIZATION\"]) && preg_match(\"/^Basic\\\\s+(.+)$/i\", $_SERVER[\"HTTP_AUTHORIZATION\"], $m)) {'"
                        + " '    $d = base64_decode($m[1]);'"
                        + " '    if (strpos($d, \":\") !== false) { list($u, $p) = explode(\":\", $d, 2); }'"
                        + " '}'"
                        + " 'if ($pwd === \"\" || $u !== \"admin\" || !hash_equals($pwd, $p)) {'"
                        + " '    header(\"WWW-Authenticate: Basic realm=\\\"CyberChef\\\"\");'"
                        + " '    http_response_code(401);'"
                        + " '    echo \"Authentication required\";'"
                        + " '    exit;'"
                        + " '}'"
                        + " '$uri = urldecode(parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH));'"
                        + " 'if ($uri === \"/\" || is_file(__DIR__ . $uri)) { return false; }'"
                        + " 'http_response_code(404); echo \"Not found\"; exit;'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && test -s index.html"
                        + " && echo CYBERCHEF-OK",
                "unzip php8.2-cli",
                startCmd("/opt/cyberchef", "php -S 0.0.0.0:8130 -t /opt/cyberchef /opt/cyberchef/router.php", "8130"),
                "/opt/cyberchef/router.php",
                ""));

        out.add(new Tpl(
                "pocketbase",
                "PocketBase 轻量后端",
                "8131",
                "/opt/pocketbase",
                "单文件数据库 + REST API + 管理后台：SQLite 存储、表结构可视化设计，适合做小工具后端（登录邮箱 admin@pocketbase.local）",
                proxyFirst("https://github.com/pocketbase/pocketbase/releases/download/v0.40.6/pocketbase_0.40.6_linux_arm64.zip"),
                "/opt/pocketbase/pocketbase.zip",
                "mkdir -p /opt/pocketbase/pb_data && cd /opt/pocketbase"
                        + " && unzip -qo pocketbase.zip"
                        + " && rm -f pocketbase.zip"
                        + " && chmod +x pocketbase"
                        + " && ./pocketbase --version"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -f .admin-created ]; then ./pocketbase superuser create admin@pocketbase.local \"$P\" --dir /opt/pocketbase/pb_data && touch .admin-created; fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec /opt/pocketbase/pocketbase serve --http=0.0.0.0:8131 --dir=/opt/pocketbase/pb_data'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo POCKETBASE-OK",
                "unzip",
                startCmd("/opt/pocketbase", "sh start.sh", "8131"),
                "/opt/pocketbase/start.sh",
                ""));

        out.add(new Tpl(
                "ddnsgo",
                "ddns-go 动态域名",
                "8132",
                "/opt/ddns-go",
                "把家里宽带的动态公网 IP 自动同步到域名：支持阿里云、腾讯云、Cloudflare、DNSPod 等常见 DNS，网页登录账号 admin 随机强密码",
                proxyFirst("https://github.com/jeessy2/ddns-go/releases/download/v6.18.3/ddns-go_6.18.3_linux_arm64.tar.gz"),
                "/opt/ddns-go/ddns-go.tar.gz",
                "mkdir -p /opt/ddns-go && cd /opt/ddns-go"
                        + " && tar xzf ddns-go.tar.gz ddns-go"
                        + " && chmod +x ddns-go"
                        + " && ./ddns-go -v"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s config.yaml ]; then printf 'Username: admin\\nPassword: %s\\nNotAllowWanAccess: false\\nLang: zh\\n' \"$(cat .admin-pwd)\" > config.yaml; fi"
                        + " && chmod 600 config.yaml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec /opt/ddns-go/ddns-go -l :8132 -f 300 -c /opt/ddns-go/config.yaml'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo DDNSGO-OK",
                "",
                startCmd("/opt/ddns-go", "sh start.sh", "8132"),
                "/opt/ddns-go/config.yaml",
                ""));

        out.add(new Tpl(
                "olivetin",
                "OliveTin 网页运维面板",
                "8133",
                "/opt/olivetin",
                "把常用运维命令做成网页按钮：查看磁盘、内存、系统信息、IP、进程与生成随机密码，点一下直接执行，登录账号 admin 随机强密码",
                proxyFirst("https://github.com/OliveTin/OliveTin/releases/download/3000.24.3/OliveTin-linux-arm64.tar.gz"),
                "/opt/olivetin/olivetin.tar.gz",
                "mkdir -p /opt/olivetin && cd /opt/olivetin && rm -rf OliveTin-linux-arm64 webui"
                        + " && tar xzf olivetin.tar.gz OliveTin-linux-arm64/OliveTin OliveTin-linux-arm64/webui"
                        + " && rm -f olivetin.tar.gz"
                        + " && mv -f OliveTin-linux-arm64/OliveTin OliveTin"
                        + " && mv -f OliveTin-linux-arm64/webui webui"
                        + " && rm -rf OliveTin-linux-arm64"
                        + " && chmod +x OliveTin"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && rm -rf .boot && mkdir -p .boot"
                        + " && printf 'listenAddressSingleHTTPFrontend: 127.0.0.1:8133\\nlogLevel: \"WARN\"\\nactions: []\\n' > .boot/config.yaml"
                        + "; ./OliveTin -configdir .boot >/opt/olivetin/.boot.log 2>&1 & LP=$!"
                        + "; printf '{\"password\":\"%s\"}' \"$P\" > .boot/pw.json"
                        + "; i=0; H=''"
                        + "; while [ $i -lt 20 ] && [ -z \"$H\" ]; do sleep 1"
                        + "; R=$(curl -sS --max-time 10 -H 'Content-Type: application/json' --data-binary @.boot/pw.json http://127.0.0.1:8133/api/PasswordHash 2>/dev/null)"
                        + "; H=$(printf '%s' \"$R\" | sed -n 's/.*\"hash\":\"\\([^\"]*\\)\".*/\\1/p')"
                        + "; i=$((i+1)); done"
                        + "; kill $LP 2>/dev/null; wait $LP 2>/dev/null"
                        + "; case \"$H\" in \\$argon2id\\$*) rm -rf .boot .boot.log ;; *) echo OLIVETIN-HASH-FAIL; tail -n 5 .boot.log 2>/dev/null; exit 1;; esac"
                        + " && printf '%s\\n'"
                        + " 'listenAddressSingleHTTPFrontend: 0.0.0.0:8133'"
                        + " 'logLevel: \"INFO\"'"
                        + " 'authRequireGuestsToLogin: true'"
                        + " 'authLocalUsers:'"
                        + " '  enabled: true'"
                        + " '  users:'"
                        + " '    - username: \"admin\"'"
                        + " '      usergroup: \"admins\"'"
                        + " \"      password: \\\"$H\\\"\""
                        + " 'defaultPermissions:'"
                        + " '  view: false'"
                        + " '  exec: false'"
                        + " '  logs: false'"
                        + " '  kill: false'"
                        + " 'accessControlLists:'"
                        + " '  - name: admin_acl'"
                        + " '    matchUsergroups: [\"admins\"]'"
                        + " '    addToEveryAction: true'"
                        + " '    policy:'"
                        + " '      showDiagnostics: true'"
                        + " '      showLogList: true'"
                        + " '    permissions:'"
                        + " '      view: true'"
                        + " '      exec: true'"
                        + " '      logs: true'"
                        + " '      kill: true'"
                        + " 'actions:'"
                        + " '  - title: \"查看磁盘空间\"'"
                        + " '    icon: \"disk\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"df -h / /opt 2>/dev/null | head -n 8\"'"
                        + " '  - title: \"查看内存占用\"'"
                        + " '    icon: \"logs\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"free -h 2>/dev/null || head -n 5 /proc/meminfo\"'"
                        + " '  - title: \"查看系统信息\"'"
                        + " '    icon: \"logs\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"uname -a; uptime\"'"
                        + " '  - title: \"查看本机 IP\"'"
                        + " '    icon: \"ping\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"hostname -I 2>/dev/null || ip -4 addr show 2>/dev/null | grep inet\"'"
                        + " '  - title: \"查看前 12 个进程\"'"
                        + " '    icon: \"logs\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"ps aux 2>/dev/null | head -n 12 || ls /proc | head -n 20\"'"
                        + " '  - title: \"生成随机密码\"'"
                        + " '    icon: \"backup\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"head -c 12 /dev/urandom | base64\"'"
                        + " '  - title: \"查看 /opt 占用\"'"
                        + " '    icon: \"disk\"'"
                        + " '    onclick: execution-dialog'"
                        + " '    shell: \"du -sh /opt/* 2>/dev/null | sort -h | tail -n 10\"'"
                        + " > config.yaml"
                        + " && chmod 600 config.yaml"
                        + " && test -s config.yaml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/olivetin'"
                        + " '[ -s /opt/olivetin/sessions.yaml ] || printf \"{}\\n\" > /opt/olivetin/sessions.yaml'"
                        + " 'exec /opt/olivetin/OliveTin -configdir /opt/olivetin'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && test -x OliveTin"
                        + " && echo OLIVETIN-OK",
                "curl",
                startCmd("/opt/olivetin", "sh start.sh", "8133"),
                "/opt/olivetin/config.yaml",
                ""));

        out.add(new Tpl(
                "gopeed",
                "Gopeed 全能下载器",
                "8134",
                "/opt/gopeed",
                "手机里的全能下载机：支持 HTTP/HTTPS、FTP、HLS、BitTorrent 与磁力链接，网页管理任务与进度，登录账号 admin 随机强密码",
                proxyFirst("https://github.com/GopeedLab/gopeed/releases/download/v2.0.0/gopeed-web-v2.0.0-linux-arm64.zip"),
                "/opt/gopeed/gopeed.zip",
                "mkdir -p /opt/gopeed/data /root/Downloads && cd /opt/gopeed"
                        + " && unzip -qo gopeed.zip"
                        + " && rm -f gopeed.zip"
                        + " && mv -f gopeed-web-v2.0.0-linux-arm64/gopeed ./gopeed"
                        + " && rm -rf gopeed-web-v2.0.0-linux-arm64"
                        + " && chmod +x gopeed"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'P=$(cat /opt/gopeed/.admin-pwd)'"
                        + " 'exec /opt/gopeed/gopeed -A 0.0.0.0 -P 8134 -u admin -p \"$P\" -d /opt/gopeed/data'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && test -x gopeed"
                        + " && echo GOPEED-OK",
                "unzip",
                startCmd("/opt/gopeed", "sh start.sh", "8134"),
                "/opt/gopeed/start.sh",
                ""));

        out.add(new Tpl(
                "bentopdf",
                "BentoPDF 本地 PDF 工具箱",
                "8135",
                "/opt/bentopdf",
                "浏览器里处理 PDF：合并、拆分、压缩、转换、加水印、加页码与权限设置，文件只在本机浏览器处理，HTTP Basic 随机强密码（账号 admin）",
                proxyFirst("https://github.com/alam00000/bentopdf/releases/download/v2.8.12/dist-simple-2.8.12.zip"),
                "/opt/bentopdf/bentopdf.zip",
                "mkdir -p /opt/bentopdf && cd /opt/bentopdf"
                        + " && unzip -qo bentopdf.zip"
                        + " && rm -f bentopdf.zip"
                        + " && test -f index.html"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$pwd = trim(@file_get_contents(__DIR__ . \"/.admin-pwd\"));'"
                        + " '$u = isset($_SERVER[\"PHP_AUTH_USER\"]) ? $_SERVER[\"PHP_AUTH_USER\"] : \"\";'"
                        + " '$p = isset($_SERVER[\"PHP_AUTH_PW\"]) ? $_SERVER[\"PHP_AUTH_PW\"] : \"\";'"
                        + " 'if ($u === \"\" && !empty($_SERVER[\"HTTP_AUTHORIZATION\"]) && preg_match(\"/^Basic\\\\s+(.+)$/i\", $_SERVER[\"HTTP_AUTHORIZATION\"], $m)) {'"
                        + " '    $d = base64_decode($m[1]);'"
                        + " '    if (strpos($d, \":\") !== false) { list($u, $p) = explode(\":\", $d, 2); }'"
                        + " '}'"
                        + " 'if ($pwd === \"\" || $u !== \"admin\" || !hash_equals($pwd, $p)) {'"
                        + " '    header(\"WWW-Authenticate: Basic realm=\\\"BentoPDF\\\"\");'"
                        + " '    http_response_code(401);'"
                        + " '    echo \"Authentication required\";'"
                        + " '    exit;'"
                        + " '}'"
                        + " 'header(\"Cross-Origin-Opener-Policy: same-origin\");'"
                        + " 'header(\"Cross-Origin-Embedder-Policy: credentialless\");'"
                        + " '$uri = urldecode(parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH));'"
                        + " 'if ($uri === \"/router.php\" || strpos($uri, \"..\") !== false || strpos($uri, \"/.\") !== false) { http_response_code(404); echo \"Not found\"; exit; }'"
                        + " '$path = __DIR__ . $uri;'"
                        + " 'if ($uri === \"/\") { $path = __DIR__ . \"/index.html\"; }'"
                        + " 'if (is_dir($path)) { $path = rtrim($path, \"/\") . \"/index.html\"; }'"
                        + " 'if (!is_file($path)) {'"
                        + " '    if (is_file(__DIR__ . $uri . \".html\")) { $path = __DIR__ . $uri . \".html\"; }'"
                        + " '    elseif (is_file(__DIR__ . rtrim($uri, \"/\") . \"/index.html\")) { $path = __DIR__ . rtrim($uri, \"/\") . \"/index.html\"; }'"
                        + " '    else {'"
                        + " '        http_response_code(404);'"
                        + " '        if (is_file(__DIR__ . \"/404.html\")) { header(\"Content-Type: text/html; charset=utf-8\"); readfile(__DIR__ . \"/404.html\"); } else { echo \"Not found\"; }'"
                        + " '        exit;'"
                        + " '    }'"
                        + " '}'"
                        + " '$ext = strtolower(pathinfo($path, PATHINFO_EXTENSION));'"
                        + " '$mime = array(\"html\" => \"text/html; charset=utf-8\", \"htm\" => \"text/html; charset=utf-8\", \"js\" => \"text/javascript; charset=utf-8\", \"mjs\" => \"text/javascript; charset=utf-8\", \"css\" => \"text/css; charset=utf-8\", \"json\" => \"application/json; charset=utf-8\", \"map\" => \"application/json\", \"svg\" => \"image/svg+xml\", \"png\" => \"image/png\", \"jpg\" => \"image/jpeg\", \"jpeg\" => \"image/jpeg\", \"gif\" => \"image/gif\", \"webp\" => \"image/webp\", \"ico\" => \"image/x-icon\", \"wasm\" => \"application/wasm\", \"woff\" => \"font/woff\", \"woff2\" => \"font/woff2\", \"ttf\" => \"font/ttf\", \"otf\" => \"font/otf\", \"pdf\" => \"application/pdf\", \"txt\" => \"text/plain; charset=utf-8\", \"xml\" => \"application/xml\", \"webmanifest\" => \"application/manifest+json\", \"zip\" => \"application/zip\", \"gz\" => \"application/gzip\", \"mp4\" => \"video/mp4\", \"webm\" => \"video/webm\", \"mp3\" => \"audio/mpeg\", \"wav\" => \"audio/wav\");'"
                        + " 'header(\"Content-Type: \" . (isset($mime[$ext]) ? $mime[$ext] : \"application/octet-stream\"));'"
                        + " 'header(\"Content-Length: \" . filesize($path));'"
                        + " 'header(\"X-Content-Type-Options: nosniff\");'"
                        + " 'header($ext === \"html\" ? \"Cache-Control: no-cache\" : \"Cache-Control: public, max-age=86400\");'"
                        + " 'readfile($path);'"
                        + " 'exit;'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && test -x /usr/bin/php"
                        + " && echo BENTOPDF-OK",
                "unzip php8.2-cli",
                startCmd("/opt/bentopdf", "php -S 0.0.0.0:8135 -t /opt/bentopdf /opt/bentopdf/router.php", "8135"),
                "/opt/bentopdf/router.php",
                ""));

        out.add(new Tpl(
                "sshwifty",
                "SSHwifty 网页 SSH 客户端",
                "8136",
                "/opt/sshwifty",
                "浏览器里连接远程 SSH/Telnet：不用装终端 App，网页输入访问口令后即可连服务器或其他手机，访问口令随机生成",
                proxyFirst("https://github.com/nirui/sshwifty/releases/download/0.4.15-beta-release-prebuild/sshwifty_0.4.15-beta-release_linux_arm64.tar.gz"),
                "/opt/sshwifty/sshwifty.tar.gz",
                "mkdir -p /opt/sshwifty && cd /opt/sshwifty"
                        + " && tar xzf sshwifty.tar.gz sshwifty_linux_arm64"
                        + " && rm -f sshwifty.tar.gz"
                        + " && mv -f sshwifty_linux_arm64 sshwifty"
                        + " && chmod +x sshwifty"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s sshwifty.conf.json ]; then P=$(cat .admin-pwd); printf '{\"HostName\":\"\",\"SharedKey\":\"%s\",\"DialTimeout\":10,\"Socks5\":\"\",\"Socks5User\":\"\",\"Socks5Password\":\"\",\"Hooks\":{\"before_connecting\":[]},\"HookTimeout\":30,\"PinnedSSHFingerprints\":{},\"Servers\":[{\"ListenInterface\":\"0.0.0.0\",\"ListenPort\":8136,\"InitialTimeout\":10,\"ReadTimeout\":120,\"WriteTimeout\":120,\"HeartbeatTimeout\":15,\"ReadDelay\":10,\"WriteDelay\":10,\"AllowedOrigins\":\"\",\"TLSCertificateFile\":\"\",\"TLSCertificateKeyFile\":\"\",\"ServerMessage\":\"\"}],\"Presets\":[],\"OnlyAllowPresetRemotes\":false}' \"$P\" > sshwifty.conf.json; fi"
                        + " && chmod 600 sshwifty.conf.json"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export SSHWIFTY_CONFIG=/opt/sshwifty/sshwifty.conf.json'"
                        + " 'exec /opt/sshwifty/sshwifty'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && test -x sshwifty"
                        + " && echo SSHWIFTY-OK",
                "",
                startCmd("/opt/sshwifty", "sh start.sh", "8136"),
                "/opt/sshwifty/sshwifty.conf.json",
                ""));

        out.add(new Tpl(
                "uptimekuma",
                "Uptime Kuma 网站监控",
                "8137",
                "/opt/uptime-kuma",
                "可视化网站与服务监控：HTTP、TCP、Ping、DNS 与证书到期监测，宕机可发告警通知，网页管理"
                        + "（账号 admin，装时自动创建随机强密码并跳过首次安装向导）",
                new String[]{
                        /* 3.5.103：源码 + 前端 dist + npm 10.9.2 + arm64 sqlite 预编译打成一个包传到 Gitee tpl，
                           手机端只下这一个文件，再本地 npm install，不依赖 GitHub */
                        "https://gitee.com/smalleryuan/debian-app/releases/download/tpl/uptime-kuma-1.23.16-bundle.tar.gz"
                },
                "/opt/uptime-kuma/bundle.tar.gz",
                "mkdir -p /opt/uptime-kuma && cd /opt/uptime-kuma"
                        + " && if [ ! -f app/server/server.js ] || [ ! -f app/dist/index.html ] || [ ! -f npm/package/bin/npm-cli.js ] || [ ! -f prebuilt/node_sqlite3.node ]; then rm -rf app npm prebuilt && tar xzf bundle.tar.gz; fi"
                        + " && test -f app/server/server.js && test -f app/dist/index.html && test -f npm/package/bin/npm-cli.js && test -f prebuilt/node_sqlite3.node"
                        + " && if [ ! -f app/node_modules/@louislam/sqlite3/package.json ]; then (cd app && npm_config_cache=/opt/uptime-kuma/.npm node ../npm/package/bin/npm-cli.js install --omit=dev --ignore-scripts --no-audit --no-fund --registry=https://registry.npmmirror.com); fi"
                        + " && rm -rf /opt/uptime-kuma/.npm"
                        + " && mkdir -p app/node_modules/@louislam/sqlite3/lib/binding/napi-v6-linux-arm64"
                        + " && cp -f prebuilt/node_sqlite3.node app/node_modules/@louislam/sqlite3/lib/binding/napi-v6-linux-arm64/node_sqlite3.node"
                        + " && (cd app && node -e 'var s=require(\"@louislam/sqlite3\");var d=new s.Database(\":memory:\");d.close();')"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && printf '%s\\n'"
                        + " 'const { io } = require(\"/opt/uptime-kuma/app/node_modules/socket.io-client\");'"
                        + " 'const P = process.argv[2];'"
                        + " 'const s = io(\"http://127.0.0.1:8137\", { transports: [\"websocket\"], reconnection: false, timeout: 8000 });'"
                        + " 'let done = false;'"
                        + " 'function fin(n) { if (done) return; done = true; try { s.close(); } catch (e) {} process.exit(n); }'"
                        + " 's.on(\"connect\", () => {'"
                        + " '  s.emit(\"setup\", \"admin\", P, (r) => {'"
                        + " '    if (r && r.ok) { console.log(\"ADMIN-CREATED\"); fin(0); return; }'"
                        + " '    s.emit(\"login\", { username: \"admin\", password: P, token: \"\" }, (r2) => {'"
                        + " '      if (r2 && r2.ok) { console.log(\"ADMIN-EXISTS\"); fin(0); }'"
                        + " '      else { console.error(\"SETUP-FAIL\", JSON.stringify(r), JSON.stringify(r2 && r2.msg)); fin(1); }'"
                        + " '    });'"
                        + " '  });'"
                        + " '});'"
                        + " 's.on(\"connect_error\", (e) => { console.error(\"CONNECT-FAIL\", e.message); fin(2); });'"
                        + " 'setTimeout(() => { console.error(\"TIMEOUT\"); fin(3); }, 15000);'"
                        + " > setup-admin.js"
                        + " && node --check setup-admin.js"
                        + " && if [ ! -f app/data/kuma.db ]; then"
                        + " ( cd app && PORT=8137 UPTIME_KUMA_PORT=8137 exec node /opt/uptime-kuma/app/server/server.js > /opt/uptime-kuma/.boot.log 2>&1 ) & echo $! > /opt/uptime-kuma/.boot.pid;"
                        + " i=0; while [ $i -lt 40 ]; do node -e 'var h=require(\"http\");var q=h.get(\"http://127.0.0.1:8137/\",function(r){process.exit(r.statusCode<500?0:1);});q.on(\"error\",function(){process.exit(1);});q.setTimeout(1500,function(){process.exit(1);});' && break; sleep 1; i=$((i+1)); done;"
                        + " if [ $i -ge 40 ]; then echo 'Uptime Kuma 临时启动超时'; tail -n 20 /opt/uptime-kuma/.boot.log; kill $(cat /opt/uptime-kuma/.boot.pid) 2>/dev/null; exit 1; fi;"
                        + " node setup-admin.js \"$P\" || { echo '管理员初始化失败'; tail -n 20 /opt/uptime-kuma/.boot.log; kill $(cat /opt/uptime-kuma/.boot.pid) 2>/dev/null; exit 1; };"
                        + " kill $(cat /opt/uptime-kuma/.boot.pid) 2>/dev/null; sleep 1; rm -f /opt/uptime-kuma/.boot.pid;"
                        + " fi"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'cd /opt/uptime-kuma/app'"
                        + " 'export PORT=8137'"
                        + " 'export UPTIME_KUMA_PORT=8137'"
                        + " 'export NODE_ENV=production'"
                        + " 'exec node /opt/uptime-kuma/app/server/server.js'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo UPTIMEKUMA-OK",
                "nodejs curl",
                startCmd("/opt/uptime-kuma", "sh start.sh", "8137"),
                "/opt/uptime-kuma/start.sh",
                ""));

        out.add(new Tpl(
                "rclone",
                "Rclone 云盘传输",
                "8138",
                "/opt/rclone",
                "网页管理 40 多种云盘与对象存储：同步、复制、校验与挂载，图形界面配置远程与任务"
                        + "（账号 admin，密码随机生成；网页自动登录，无需手工填 API 地址）",
                proxyFirst("https://github.com/rclone/rclone/releases/download/v1.76.1/rclone-v1.76.1-linux-arm64.zip"),
                "/opt/rclone/rclone.zip",
                "mkdir -p /opt/rclone/config /opt/rclone/cache && cd /opt/rclone"
                        + " && if [ ! -x rclone ]; then unzip -qo rclone.zip && mv -f rclone-v1.76.1-linux-arm64/rclone ./rclone && rm -rf rclone-v1.76.1-linux-arm64 && rm -f rclone.zip; fi"
                        + " && chmod +x rclone"
                        + " && ln -sf /opt/rclone/rclone /opt/rclone/rclone-8138"
                        + " && ./rclone version | head -n 1"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s rclone.conf ]; then : > rclone.conf; fi"
                        + " && chmod 600 rclone.conf"
                        + " && printf '%s\\n'"
                        + " '#!/usr/bin/env python3'"
                        + " 'import os, sys, subprocess, threading'"
                        + " 'from http.server import BaseHTTPRequestHandler, HTTPServer'"
                        + " 'from urllib.parse import quote'"
                        + " ''"
                        + " 'def main():'"
                        + " '    pwd = open(\"/opt/rclone/.admin-pwd\").read().strip()'"
                        + " '    proc = subprocess.Popen([\"/opt/rclone/rclone-8138\", \"gui\", \"--config\", \"/opt/rclone/rclone.conf\", \"--addr\", \"0.0.0.0:18138\", \"--api-addr\", \"0.0.0.0:5572\", \"--no-open-browser\", \"--user\", \"admin\", \"--pass\", pwd])'"
                        + " '    def watch():'"
                        + " '        proc.wait()'"
                        + " '        os._exit(1)'"
                        + " '    threading.Thread(target=watch, daemon=True).start()'"
                        + " '    class H(BaseHTTPRequestHandler):'"
                        + " '        def log_message(self, *a):'"
                        + " '            pass'"
                        + " '        def do_GET(self):'"
                        + " '            host = (self.headers.get(\"Host\") or \"127.0.0.1:8138\").split(\":\")[0]'"
                        + " '            if not host or host == \"0.0.0.0\":'"
                        + " '                host = \"127.0.0.1\"'"
                        + " '            api = \"http://%s:5572/\" % host'"
                        + " '            loc = \"http://%s:18138/login?user=admin&pass=%s&url=%s\" % (host, quote(pwd, safe=\"\"), quote(api, safe=\"\"))'"
                        + " '            self.send_response(302)'"
                        + " '            self.send_header(\"Location\", loc)'"
                        + " '            self.send_header(\"Cache-Control\", \"no-store\")'"
                        + " '            self.end_headers()'"
                        + " '        do_POST = do_GET'"
                        + " '    HTTPServer((\"0.0.0.0\", 8138), H).serve_forever()'"
                        + " ''"
                        + " 'if __name__ == \"__main__\":'"
                        + " '    main()'"
                        + " > gui-8138.py"
                        + " && python3 -c 'import ast;ast.parse(open(\"/opt/rclone/gui-8138.py\").read());print(\"GUI-PY-OK\")'"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'export XDG_CONFIG_HOME=/opt/rclone/config'"
                        + " 'export XDG_CACHE_HOME=/opt/rclone/cache'"
                        + " 'exec python3 /opt/rclone/gui-8138.py'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo RCLONE-OK",
                "unzip python3",
                startCmd("/opt/rclone", "sh start.sh", "8138"),
                "/opt/rclone/rclone.conf",
                "",
                "5572 18138"));

        out.add(new Tpl(
                "kopia",
                "Kopia 备份恢复",
                "8139",
                "/opt/kopia",
                "网页管理加密增量备份：快照、保留策略与恢复，备份仓库保存在手机本机目录，网页带随机强密码"
                        + "（账号 admin；该密码同时用于加密备份仓库，请妥善保存）",
                proxyFirst("https://github.com/kopia/kopia/releases/download/v0.23.1/kopia-0.23.1-linux-arm64.tar.gz"),
                "/opt/kopia/kopia.tar.gz",
                "mkdir -p /opt/kopia/repo /opt/kopia/config /opt/kopia/cache && cd /opt/kopia"
                        + " && if [ ! -x kopia ]; then tar xzf kopia.tar.gz kopia-0.23.1-linux-arm64/kopia && mv -f kopia-0.23.1-linux-arm64/kopia ./kopia && rm -rf kopia-0.23.1-linux-arm64 && rm -f kopia.tar.gz; fi"
                        + " && chmod +x kopia"
                        + " && ./kopia --version | head -n 1"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -f config/repository.config ]; then ./kopia repository create filesystem --path=/opt/kopia/repo --config-file=/opt/kopia/config/repository.config --cache-directory=/opt/kopia/cache --password=\"$P\" --override-hostname=agentos --override-username=admin; fi"
                        + " && test -f config/repository.config"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'P=$(cat /opt/kopia/.admin-pwd)'"
                        + " 'exec /opt/kopia/kopia server start --insecure --address=http://0.0.0.0:8139 --server-username=admin --server-password=\"$P\" --config-file=/opt/kopia/config/repository.config --cache-directory=/opt/kopia/cache --password=\"$P\"'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo KOPIA-OK",
                "tar",
                startCmd("/opt/kopia", "sh start.sh", "8139"),
                "/opt/kopia/start.sh",
                ""));

        out.add(new Tpl(
                "wakapi",
                "Wakapi 编程统计",
                "8140",
                "/opt/wakapi",
                "自托管 WakaTime 兼容编程统计：记录各项目与语言的编码时长，网页查看日报、周报与排行"
                        + "（账号 admin，装时自动创建随机强密码并关闭后续注册）",
                proxyFirst("https://github.com/muety/wakapi/releases/download/2.20.0/wakapi_linux_arm64.zip"),
                "/opt/wakapi/wakapi.zip",
                "mkdir -p /opt/wakapi/data && cd /opt/wakapi"
                        + " && if [ ! -x wakapi ] || [ ! -f config.yml ]; then unzip -qo wakapi.zip && rm -f wakapi.zip; fi"
                        + " && chmod +x wakapi"
                        + " && ./wakapi -version | head -n 1"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s .salt ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .salt; fi"
                        + " && chmod 600 .salt"
                        + " && P=$(cat .admin-pwd) && S=$(cat .salt)"
                        + " && sed -i \"s/^  listen_ipv4:.*/  listen_ipv4: 0.0.0.0/; s/^  listen_ipv6:.*/  listen_ipv6: ''/; s/^  port: 3000.*/  port: 8140/; s|^  name: wakapi_db.db.*|  name: /opt/wakapi/data/wakapi.db|; s/^  password_salt:.*/  password_salt: $S/; s/^  allow_signup:.*/  allow_signup: true/; s/^  invite_codes:.*/  invite_codes: false/\" config.yml"
                        + " && if [ ! -f data/.admin-ready ]; then"
                        + " ./wakapi -config /opt/wakapi/config.yml > .boot.log 2>&1 & BP=$!;"
                        + " i=0; while [ $i -lt 40 ]; do curl -fsS http://127.0.0.1:8140/api/health >/dev/null 2>&1 && break; sleep 1; i=$((i+1)); done;"
                        + " if [ $i -ge 40 ]; then echo 'Wakapi 临时启动超时'; tail -n 30 .boot.log; kill $BP 2>/dev/null; exit 1; fi;"
                        + " CODE=$(curl -sS -o .signup.out -w '%{http_code}' -X POST --data-urlencode \"username=admin\" --data-urlencode \"email=\" --data-urlencode \"password=$P\" --data-urlencode \"password_repeat=$P\" http://127.0.0.1:8140/signup || true);"
                        + " if [ \"$CODE\" != \"302\" ] && [ \"$CODE\" != \"409\" ] && [ \"$CODE\" != \"200\" ]; then echo \"Wakapi 管理员创建失败 HTTP $CODE\"; head -c 500 .signup.out; echo; tail -n 25 .boot.log; kill $BP 2>/dev/null; exit 1; fi;"
                        + " kill $BP 2>/dev/null; sleep 1; rm -f .signup.out .boot.log;"
                        + " touch data/.admin-ready;"
                        + " fi"
                        + " && sed -i \"s/^  allow_signup:.*/  allow_signup: false/; s/^  invite_codes:.*/  invite_codes: false/\" config.yml"
                        + " && chmod 600 config.yml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'cd /opt/wakapi'"
                        + " 'exec /opt/wakapi/wakapi -config /opt/wakapi/config.yml'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo WAKAPI-OK",
                "curl unzip",
                startCmd("/opt/wakapi", "sh start.sh", "8140"),
                "/opt/wakapi/config.yml",
                ""));

        out.add(new Tpl(
                "wallabag",
                "Wallabag 稍后读",
                "8141",
                "/opt/wallabag",
                "自托管稍后读与网页收藏：一键抓取文章正文、去广告并离线保存，支持标签、全文搜索与阅读列表"
                        + "（账号 admin，装时自动创建随机强密码并关闭注册）",
                proxyFirst("https://github.com/wallabag/wallabag/releases/download/2.6.19/wallabag-2.6.19.tar.gz"),
                "/opt/wallabag/wallabag.tar.gz",
                "mkdir -p /opt/wallabag/data/db /opt/wallabag/var/cache /opt/wallabag/var/logs /opt/wallabag/var/sessions && cd /opt/wallabag"
                        + " && if [ ! -f .extracted ]; then rm -rf app bin src templates translations vendor web wallabag-2.6.19 && tar xzf wallabag.tar.gz --strip-components=1 && rm -f wallabag.tar.gz && touch .extracted; fi"
                        + " && test -f web/app.php && test -f bin/console"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && if [ ! -s .secret ]; then od -An -N16 -tx1 /dev/urandom | tr -d ' \\n' > .secret; fi"
                        + " && chmod 600 .secret"
                        + " && P=$(cat .admin-pwd) && S=$(cat .secret)"
                        + " && if [ ! -f app/config/parameters.yml ] || ! grep -q 'database_path: \"%kernel.project_dir%/data/db/wallabag.sqlite\"' app/config/parameters.yml; then printf '%s\\n'"
                        + " 'parameters:'"
                        + " '    database_driver: pdo_sqlite'"
                        + " '    database_host: 127.0.0.1'"
                        + " '    database_port: null'"
                        + " '    database_name: wallabag'"
                        + " '    database_user: root'"
                        + " '    database_password: null'"
                        + " '    database_path: \"%kernel.project_dir%/data/db/wallabag.sqlite\"'"
                        + " '    database_table_prefix: wallabag_'"
                        + " '    database_socket: null'"
                        + " '    database_charset: utf8'"
                        + " '    domain_name: http://127.0.0.1:8141'"
                        + " '    server_name: Wallabag'"
                        + " '    mailer_dsn: smtp://127.0.0.1'"
                        + " '    locale: zh'"
                        + " '    secret: CHANGE_ME'"
                        + " '    twofactor_sender: no-reply@wallabag.org'"
                        + " '    fosuser_registration: false'"
                        + " '    fosuser_confirmation: false'"
                        + " '    fos_oauth_server_access_token_lifetime: 3600'"
                        + " '    fos_oauth_server_refresh_token_lifetime: 1209600'"
                        + " '    from_email: no-reply@wallabag.org'"
                        + " '    rss_limit: 50'"
                        + " '    rabbitmq_host: localhost'"
                        + " '    rabbitmq_port: 5672'"
                        + " '    rabbitmq_user: guest'"
                        + " '    rabbitmq_password: guest'"
                        + " '    rabbitmq_prefetch_count: 10'"
                        + " '    redis_scheme: redis'"
                        + " '    redis_host: localhost'"
                        + " '    redis_port: 6379'"
                        + " '    redis_path: null'"
                        + " '    redis_password: null'"
                        + " '    sentry_dsn: null'"
                        + " > app/config/parameters.yml"
                        + " && sed -i \"s/^    secret:.*/    secret: $S/\" app/config/parameters.yml; fi"
                        + " && if [ ! -f data/db/wallabag.sqlite ]; then php bin/console wallabag:install --env=prod --no-interaction > .install.log 2>&1 || { echo 'Wallabag 建库失败'; tail -n 50 .install.log; exit 1; }; fi"
                        + " && php bin/console fos:user:create admin admin@wallabag.local \"$P\" --super-admin --env=prod --no-interaction >> .install.log 2>&1 || true"
                        + " && php bin/console fos:user:deactivate wallabag --env=prod --no-interaction >> .install.log 2>&1 || true"
                        + " && php bin/console fos:user:promote admin ROLE_SUPER_ADMIN --env=prod --no-interaction >> .install.log 2>&1 || true"
                        + " && php -r '$p=new PDO(\"sqlite:/opt/wallabag/data/db/wallabag.sqlite\"); exit((int)$p->query(\"SELECT COUNT(*) FROM wallabag_user WHERE username=char(97,100,109,105,110) AND enabled=1\")->fetchColumn()>0?0:1);'"
                        + " || { echo 'Wallabag 管理员校验失败'; tail -n 30 .install.log; exit 1; }"
                        + " && rm -f .install.log"
                        + " && printf '%s\\n'"
                        + " '<?php'"
                        + " '$path = parse_url($_SERVER[\"REQUEST_URI\"], PHP_URL_PATH);'"
                        + " '$file = __DIR__ . \"/web\" . $path;'"
                        + " 'if ($path !== \"/\" && is_file($file) && substr($file, -4) !== \".php\") {'"
                        + " '    return false;'"
                        + " '}'"
                        + " 'require __DIR__ . \"/web/app.php\";'"
                        + " > router.php"
                        + " && php -l router.php >/dev/null"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'cd /opt/wallabag'"
                        + " 'exec php -d opcache.enable_cli=1 -d opcache.memory_consumption=64 -d opcache.validate_timestamps=0 -d opcache.max_accelerated_files=20000 -S 0.0.0.0:8141 -t /opt/wallabag/web /opt/wallabag/router.php'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo WALLABAG-OK",
                "tar php8.2-tidy",
                startCmd("/opt/wallabag", "sh start.sh", "8141"),
                "/opt/wallabag/start.sh",
                ""));

        out.add(new Tpl(
                "go2rtc",
                "go2rtc 摄像头网关",
                "8142",
                "/opt/go2rtc",
                "把 RTSP 摄像头接入浏览器、Home Assistant 或播放器：多协议转发与网页预览"
                        + "（账号 admin，随机密码同时保护网页与 RTSP；额外端口 8554 / 8555）",
                proxyFirst("https://github.com/AlexxIT/go2rtc/releases/download/v1.11.0/go2rtc_linux_arm64.tar.gz"),
                "/opt/go2rtc/go2rtc.tar.gz",
                "mkdir -p /opt/go2rtc && cd /opt/go2rtc"
                        + " && if [ ! -x go2rtc ]; then tar xzf go2rtc.tar.gz && chmod +x go2rtc_linux_arm64 && mv -f go2rtc_linux_arm64 go2rtc && rm -f go2rtc.tar.gz; fi"
                        + " && chmod +x go2rtc"
                        + " && ./go2rtc -version | head -n 1"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && P=$(cat .admin-pwd)"
                        + " && if [ ! -s go2rtc.yaml ]; then printf '%s\\n'"
                        + " 'api:'"
                        + " '  listen: 0.0.0.0:8142'"
                        + " '  username: admin'"
                        + " \"  password: $P\""
                        + " '  local_auth: true'"
                        + " 'rtsp:'"
                        + " '  listen: 0.0.0.0:8554'"
                        + " '  username: admin'"
                        + " \"  password: $P\""
                        + " 'webrtc:'"
                        + " \"  listen: ':8555'\""
                        + " > go2rtc.yaml; fi"
                        + " && chmod 600 go2rtc.yaml"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'export HOME=/root'"
                        + " 'cd /opt/go2rtc'"
                        + " 'exec /opt/go2rtc/go2rtc -config /opt/go2rtc/go2rtc.yaml'"
                        + " > start.sh"
                        + " && chmod +x start.sh"
                        + " && sh -n start.sh"
                        + " && echo GO2RTC-OK",
                "tar",
                startCmd("/opt/go2rtc", "sh start.sh", "8142"),
                "/opt/go2rtc/go2rtc.yaml",
                "",
                "8554 8555"));

        out.add(new Tpl(
                "shlink",
                "Shlink 短链接",
                "8143",
                "/opt/shlink",
                "自托管短链接服务：把长网址变短、看点击统计（打开 :8143 自动进入网页管理界面 /web/；"
                        + "首次进入网页客户端填服务器地址 http://<本机IP>:8143 与下方 API Key，详情页可看可复制）",
                proxyFirst("https://github.com/getshlink/shlink/releases/download/v4.3.1/shlink4.3.1_php8.2_dist.zip"),
                "/opt/shlink/shlink.zip",
                "mkdir -p /opt/shlink && cd /opt/shlink"
                        + " && if [ -f shlink.zip ]; then unzip -o -q shlink.zip -d _dist && cp -a _dist/*/. ./ && rm -rf _dist; fi"
                        + " && rm -rf _ws && mkdir -p _ws && unzip -o -q webclient.zip patch_sqlite.py -d _ws && python3 _ws/patch_sqlite.py && rm -rf _ws"
                        + " && mkdir -p data/proxies data/cache data/locks data/log"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && export APP_ENV=prod DB_DRIVER=sqlite IS_HTTPS_ENABLED=false SHLINK_RUNTIME=php-s"
                        + " && php bin/cli db:create --no-interaction"
                        + " && php bin/cli db:migrate --no-interaction"
                        + " && php bin/doctrine orm:generate-proxies >/dev/null"
                        + " && php bin/cli api-key:initial \"$(cat .admin-pwd)\" --no-interaction"
                        + " && rm -rf webclient-tmp webclient && mkdir -p webclient-tmp webclient"
                        + " && unzip -o -q webclient.zip -d webclient-tmp"
                        + " && cp -f webclient-tmp/router.php webclient-tmp/start.sh ."
                        + " && cp -a webclient-tmp/webclient-dist/. webclient/"
                        + " && rm -rf webclient-tmp"
                        + " && sh -n start.sh && php -l router.php >/dev/null"
                        + " && echo SHLINK-OK",
                "curl unzip php8.2-cli php8.2-sqlite3 php8.2-intl php8.2-gd php8.2-mbstring php8.2-xml php8.2-curl php8.2-bcmath",
                startCmd("/opt/shlink", "sh start.sh", "8143"),
                "/opt/shlink/start.sh",
                "",
                "",
                "tpl/shlink-web-client.zip",
                "/opt/shlink/webclient.zip"));

        out.add(new Tpl(
                "calibreweb",
                "Calibre-Web 电子书库",
                "8144",
                "/opt/calibre-web",
                "个人电子书库：上传 EPUB / PDF 等电子书，在网页里在线阅读、按作者标签整理与搜索"
                        + "（账号 admin，装时自动创建随机强密码与空书库；源码版 Python 运行，不依赖 calibre 转换工具）",
                proxyFirst("https://github.com/janeczku/calibre-web/archive/refs/tags/0.6.28.tar.gz"),
                "/opt/calibre-web/calibre-web.tar.gz",
                "mkdir -p /opt/calibre-web/data /opt/calibre-web/library /opt/calibre-web/cache /opt/calibre-web/.tmp"
                        + " && cd /opt/calibre-web"
                        + " && unzip -o -q seed.zip"
                        + " && if [ ! -d calibre-web-0.6.28 ]; then tar -xzf calibre-web.tar.gz; fi"
                        + " && rm -rf venv && python3 -m venv venv"
                        + " && venv/bin/pip install --no-cache-dir -q --retries 3 --timeout 60 -i https://pypi.tuna.tsinghua.edu.cn/simple --upgrade pip setuptools wheel"
                        + " && venv/bin/pip install --no-cache-dir -q --retries 3 --timeout 60 --only-binary=:all: --find-links /opt/calibre-web -i https://pypi.tuna.tsinghua.edu.cn/simple -r calibre-web-0.6.28/requirements.txt"
                        + " && P=$(python3 -c \"import secrets; print('Cw'+secrets.token_hex(8)+'!a')\")"
                        + " && CALIBRE_PORT=8144 CALIBRE_DBPATH=/opt/calibre-web/data CACHE_DIRECTORY=/opt/calibre-web/cache TMPDIR=/opt/calibre-web/.tmp"
                        + " venv/bin/python calibre-web-0.6.28/cps.py -p /opt/calibre-web/data/app.db -s \"admin:$P\""
                        + " && python3 seed_metadata.py /opt/calibre-web/library"
                        + " && python3 seed_app_settings.py 8144"
                        + " && printf '%s' \"$P\" > .admin-pwd && chmod 600 .admin-pwd"
                        + " && sh -n start.sh"
                        + " && echo CALIBREWEB-OK",
                "python3 python3-venv python3-pip libmagic1",
                startCmd("/opt/calibre-web", "sh start.sh", "8144"),
                "/opt/calibre-web/start.sh",
                "",
                "",
                "tpl/calibre-web-seed.zip",
                "/opt/calibre-web/seed.zip"));

        out.add(new Tpl(
                "searxng",
                "SearXNG 元搜索",
                "8145",
                "/opt/searxng",
                "隐私元搜索：聚合 Google / Bing / DuckDuckGo 等多个搜索引擎，不追踪、不画像，返回网页与 JSON 结果"
                        + "（HTTP Basic 账号 admin，随机强密码；App 内置浏览器自动回填）",
                /* 3.5.106：改走 Gitee Release tpl 附件（国内直连），GitHub 镜像留兜底；
                   一号机反馈「下载安装失败」，GitHub 加速镜像在个别网络会返回 200 错误页/超时。 */
                preferGitee("searxng-83df62b0.tar.gz",
                        "https://github.com/searxng/searxng/archive/83df62b08fba75f8bc54de31e44a105291cbd125.tar.gz"),
                "/opt/searxng/searxng.tar.gz",
                "mkdir -p /opt/searxng && cd /opt/searxng"
                        + " && unzip -o -q seed.zip"
                        + " && if [ ! -d searxng-83df62b08fba75f8bc54de31e44a105291cbd125 ]; then tar -xzf searxng.tar.gz; fi"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd"
                        + " && SRC=/opt/searxng/searxng-83df62b08fba75f8bc54de31e44a105291cbd125"
                        + " && printf '%s\\n'"
                        + " 'VERSION_STRING = \"2026.12.23+83df62b0\"'"
                        + " 'VERSION_TAG = \"2026.12.23+83df62b0\"'"
                        + " 'DOCKER_TAG = \"2026.12.23-83df62b0\"'"
                        + " 'GIT_URL = \"https://github.com/searxng/searxng\"'"
                        + " 'GIT_BRANCH = \"master\"'"
                        + " > \"$SRC/searx/version_frozen.py\""
                        + " && if [ ! -x venv/bin/pip ]; then rm -rf venv; python3 -m venv venv; fi"
                        + " && ( venv/bin/pip install --no-cache-dir -q --prefer-binary --retries 3 --timeout 60 -i https://pypi.tuna.tsinghua.edu.cn/simple -r \"$SRC/requirements.txt\""
                        + " || venv/bin/pip install --no-cache-dir -q --prefer-binary --retries 3 --timeout 60 -i https://mirrors.aliyun.com/pypi/simple -r \"$SRC/requirements.txt\" )"
                        + " && cp \"$SRC/searx/limiter.toml\" limiter.toml"
                        + " && SECRET=$(od -An -N16 -tx1 /dev/urandom | tr -d ' \\n')"
                        + " && sed -i \"s/REPLACE_BY_AFTER_SCRIPT/$SECRET/\" settings.yml"
                        + " && chmod +x start.sh && sh -n start.sh"
                        + " && venv/bin/python -c \"import ast;ast.parse(open('auth_wrapper.py').read())\""
                        + " && echo SEARXNG-OK",
                "python3 python3-venv python3-pip unzip",
                startCmd("/opt/searxng", "sh start.sh", "8145"),
                "/opt/searxng/settings.yml",
                "",
                "",
                "tpl/searxng-seed.zip",
                "/opt/searxng/seed.zip"));


        out.add(new Tpl(
                "pairdrop",
                "PairDrop 局域网互传",
                "8146",
                "/opt/pairdrop",
                "局域网设备互传：手机、电脑打开同一页面就能互相发现，拖拽文件或文字点对点直传（WebRTC，文件不经过服务器）",
                preferGitee("pairdrop-1.11.5-bundle.tar.gz",
                        "https://github.com/schlagmichdoch/PairDrop/archive/refs/tags/v1.11.5.tar.gz"),
                "/opt/pairdrop/pairdrop.tar.gz",
                "mkdir -p /opt/pairdrop && cd /opt/pairdrop"
                        + " && if [ ! -f pairdrop/server/index.js ]; then rm -rf pairdrop; tar xzf pairdrop.tar.gz; fi"
                        + " && test -f pairdrop/server/index.js"
                        + " && test -f pairdrop/node_modules/express/package.json"
                        + " && test -f pairdrop/node_modules/ws/package.json"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'cd /opt/pairdrop/pairdrop || exit 1'"
                        + " 'PORT=8146 exec node server/index.js'"
                        + " > start.sh && chmod +x start.sh && sh -n start.sh"
                        + " && echo PAIRDROP-OK",
                "nodejs",
                startCmd("/opt/pairdrop", "sh start.sh", "8146"),
                "/opt/pairdrop/start.sh",
                "",
                "",
                "",
                ""));

        out.add(new Tpl(
                "drawio",
                "Draw.io 离线流程图",
                "8147",
                "/opt/drawio",
                "离线流程图与架构图：浏览器里拖拽画流程图、架构图、UML、ER 图，支持导出 PNG/SVG/PDF，装完断网也能用",
                proxyFirst("https://github.com/jgraph/drawio/releases/download/v21.6.8/draw.war"),
                "/opt/drawio/drawio.zip",
                "mkdir -p /opt/drawio && cd /opt/drawio"
                        + " && if [ ! -f web/index.html ] || [ ! -f .version ] || [ \"$(cat .version)\" != \"21.6.8\" ]; then rm -rf web; mkdir -p web; unzip -q -o drawio.zip -d web; echo 21.6.8 > .version; fi"
                        + " && test -f web/index.html && test -f web/js/app.min.js"
                        + " && printf '%s\\n'"
                        + " '#!/bin/sh'"
                        + " 'export PATH=" + SVC_PATH + "'"
                        + " 'exec php -S 0.0.0.0:8147 -t /opt/drawio/web'"
                        + " > start.sh && chmod +x start.sh && sh -n start.sh"
                        + " && echo DRAWIO-OK",
                "php8.2-cli unzip",
                startCmd("/opt/drawio", "sh start.sh", "8147"),
                "/opt/drawio/start.sh",
                "",
                "",
                "",
                ""));

        out.add(new Tpl(
                "rustdesk",
                "RustDesk 远程中继",
                "8148",
                "/opt/rustdesk",
                "RustDesk 服务端 hbbs+hbbr：自建 ID/打洞与中继，8148 状态页显示服务器地址和公钥，客户端使用 21115-21119 端口",
                preferGitee("rustdesk-server-linux-arm64v8.zip",
                        "https://github.com/rustdesk/rustdesk-server/releases/download/1.1.16/rustdesk-server-linux-arm64v8.zip"),
                "/opt/rustdesk/rustdesk.zip",
                "mkdir -p /opt/rustdesk && cd /opt/rustdesk"
                        + " && unzip -o -q seed.zip"
                        + " && unzip -o -q rustdesk.zip"
                        + " && cp -f arm64v8/hbbs arm64v8/hbbr . && chmod +x hbbs hbbr start.sh"
                        + " && rm -rf arm64v8 rustdesk-utils rustdesk.zip"
                        + " && ( ./hbbs -p 21116 > /tmp/agentos-tpl-rdkey.log 2>&1 & echo $! > .keygen.pid )"
                        + " && sleep 2 && ( kill $(cat .keygen.pid) 2>/dev/null; rm -f .keygen.pid )"
                        + " && if [ -s id_ed25519.pub ]; then cp -f id_ed25519.pub .admin-pwd && chmod 600 .admin-pwd; fi"
                        + " && test -x hbbs && test -x hbbr && test -s id_ed25519.pub && test -s .admin-pwd"
                        + " && sh -n start.sh && php -l web/index.php >/dev/null"
                        + " && echo RUSTDESK-OK",
                "php8.2-cli unzip",
                startCmd("/opt/rustdesk", "sh start.sh", "8148"),
                "/opt/rustdesk/start.sh",
                "",
                "21115 21116 21117 21118 21119",
                "tpl/rustdesk-seed.zip",
                "/opt/rustdesk/seed.zip"));

        /* 3.5.109：影音三条线——Jellyfin 媒体库 / Owncast 直播 / MediaMTX 流媒体网关。
           Jellyfin 12.4 需要 ffmpeg 8，模板用南阳理工镜像下载便携 ffmpeg；首次安装自动完成向导并设随机管理员密码。 */
        out.add(new Tpl(
                "jellyfin",
                "Jellyfin 影音媒体中心",
                "8149",
                "/opt/jellyfin",
                "家庭影音媒体库：电影、剧集、音乐集中管理与网页播放，支持手机/电脑/TV 客户端（账号 admin，随机强密码，装时自动完成首次向导；内置 ffmpeg 转码）",
                new String[]{
                        "https://mirror4.nyist.edu.cn/jellyfin/files/server/linux/stable/v12.4/arm64/jellyfin_12.4-arm64.tar.xz",
                        "https://repo.jellyfin.org/files/server/linux/latest-stable/arm64/jellyfin_12.4-arm64.tar.xz"
                },
                "/opt/jellyfin/jellyfin.tar.xz",
                "mkdir -p /opt/jellyfin/data /opt/jellyfin/cache /opt/jellyfin/config /opt/jellyfin/log /opt/jellyfin/media/movies /opt/jellyfin/media/music /opt/jellyfin/media/tv"
                        + " && cd /opt/jellyfin"
                        + " && if [ ! -f jellyfin/jellyfin.dll ]; then tar -xJf jellyfin.tar.xz && rm -f jellyfin.tar.xz; fi"
                        + " && if [ ! -x ffmpeg/ffmpeg ]; then"
                        + " ( curl -fL --retry 2 --connect-timeout 20 -A 'AgentOS/1.0 (Android)' -o ffmpeg.tar.xz 'https://mirror4.nyist.edu.cn/jellyfin/ffmpeg/linux/8.x/8.1.3-2/arm64/jellyfin-ffmpeg_8.1.3-2_portable_linuxarm64-gpl.tar.xz'"
                        + " || curl -fL --retry 2 --connect-timeout 20 -A 'curl/8.0' -o ffmpeg.tar.xz 'https://repo.jellyfin.org/files/ffmpeg/linux/latest-8.x/arm64/jellyfin-ffmpeg_8.1.3-2_portable_linuxarm64-gpl.tar.xz' )"
                        + " && mkdir -p ffmpeg && tar -xJf ffmpeg.tar.xz -C ffmpeg && rm -f ffmpeg.tar.xz"
                        + " && find ffmpeg -maxdepth 2 -type f -name 'ff*' -exec chmod +x {} \\;; fi"
                        + " && chmod +x jellyfin/jellyfin"
                        + " && test -x ffmpeg/ffmpeg && test -x ffmpeg/ffprobe"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd && P=$(cat .admin-pwd)"
                        + " && if [ ! -f config/network.xml ]; then printf '%s\\n'"
                        + " '<?xml version=\"1.0\" encoding=\"utf-8\"?>'"
                        + " '<NetworkConfiguration xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xmlns:xsd=\"http://www.w3.org/2001/XMLSchema\">'"
                        + " '  <RequireHttps>false</RequireHttps>' '  <InternalHttpPort>8149</InternalHttpPort>' '  <PublicPort>8149</PublicPort>'"
                        + " '  <EnableHttps>false</EnableHttps>' '  <EnableIPV6>false</EnableIPV6>' '  <EnableIPV4>true</EnableIPV4>'"
                        + " '  <AutoDiscovery>false</AutoDiscovery>' '  <EnableUPnP>false</EnableUPnP>' '  <EnableRemoteAccess>false</EnableRemoteAccess>'"
                        + " '</NetworkConfiguration>' > config/network.xml; fi"
                        + " && printf '%s\\n' 'import ctypes, os, sys' 'base = \"/opt/jellyfin\"' 'jdir = os.path.join(base, \"jellyfin\")'"
                        + " 'lib = ctypes.CDLL(os.path.join(jdir, \"libhostfxr.so\"))' 'lib.hostfxr_main.argtypes = [ctypes.c_int, ctypes.POINTER(ctypes.c_char_p)]'"
                        + " 'lib.hostfxr_main.restype = ctypes.c_int' 'args = [b\"dotnet\", os.path.join(jdir, \"jellyfin.dll\").encode(\"utf-8\")] + [a.encode(\"utf-8\") for a in sys.argv[1:]]'"
                        + " 'arr = (ctypes.c_char_p * len(args))(*args)' 'rc = lib.hostfxr_main(len(args), arr)' 'sys.exit(rc)' > jf-launch.py"
                        + " && python3 -c 'import ast; ast.parse(open(\"/opt/jellyfin/jf-launch.py\").read())'"
                        + " && printf '%s\\n' '#!/bin/sh' 'export HOME=/opt/jellyfin' 'export PATH=/opt/jellyfin/ffmpeg:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec python3 /opt/jellyfin/jf-launch.py -d /opt/jellyfin/data -C /opt/jellyfin/cache -c /opt/jellyfin/config -l /opt/jellyfin/log' > start.sh"
                        + " && chmod +x start.sh && sh -n start.sh"
                        + " && if [ -f data/.admin-ready ]; then echo JELLYFIN-OK; exit 0; fi"
                        + " && ( sh start.sh > .boot.log 2>&1 & echo $! > .boot.pid )"
                        + " && i=0; while [ $i -lt 240 ]; do curl -fsS http://127.0.0.1:8149/Startup/User >/dev/null 2>&1 && break; sleep 1; i=$((i+1)); done"
                        + " && if [ $i -ge 240 ]; then echo 'Jellyfin 启动超时'; tail -n 30 .boot.log; kill $(cat .boot.pid) 2>/dev/null; exit 1; fi"
                        + " && CODE=$(curl -sS -o /dev/null -w '%{http_code}' http://127.0.0.1:8149/Startup/User || true)"
                        + " && if [ \"$CODE\" = \"200\" ]; then"
                        + " curl -fsS -X POST -H 'Content-Type: application/json' --data-binary \"{\\\"Name\\\":\\\"admin\\\",\\\"Password\\\":\\\"$P\\\"}\" http://127.0.0.1:8149/Startup/User >/dev/null"
                        + " && curl -fsS -X POST http://127.0.0.1:8149/Startup/Complete >/dev/null; fi"
                        + " && AUTH=$(curl -sS -o .auth.json -w '%{http_code}' -X POST -H 'Content-Type: application/json'"
                        + " -H 'Authorization: MediaBrowser Client=\"AgentOS\", Device=\"vivo\", DeviceId=\"agentos\", Version=\"1.0\"'"
                        + " --data-binary \"{\\\"Username\\\":\\\"admin\\\",\\\"Pw\\\":\\\"$P\\\"}\" http://127.0.0.1:8149/Users/AuthenticateByName || true)"
                        + " && if [ \"$AUTH\" != \"200\" ]; then echo \"Jellyfin 管理员初始化失败 HTTP $AUTH\"; head -c 400 .auth.json; echo; tail -n 30 .boot.log; kill $(cat .boot.pid) 2>/dev/null; exit 1; fi"
                        + " && kill $(cat .boot.pid) 2>/dev/null; sleep 2; kill -9 $(cat .boot.pid) 2>/dev/null || true"
                        + " && rm -f .boot.pid .boot.log .auth.json && touch data/.admin-ready"
                        + " && echo JELLYFIN-OK",
                "tar xz-utils python3 curl ca-certificates",
                startCmd("/opt/jellyfin", "sh start.sh", "8149"),
                "/opt/jellyfin/start.sh",
                "",
                "",
                "",
                "/opt/jellyfin/jellyfin.tar.xz"));

        out.add(new Tpl(
                "owncast",
                "Owncast 直播服务器",
                "8150",
                "/opt/owncast",
                "自建直播与互动聊天：OBS 推流到 RTMP 1935，观众用网页看直播（后台 /admin，账号 admin，随机强密码；推流密钥在凭据卡；需 ffmpeg）",
                preferGitee("owncast-0.3.0-linux-arm64.zip",
                        "https://github.com/owncast/owncast/releases/download/v0.3.0/owncast-0.3.0-linux-arm64.zip"),
                "/opt/owncast/owncast.zip",
                "mkdir -p /opt/owncast/data /opt/owncast/log && cd /opt/owncast"
                        + " && if [ ! -x owncast ]; then unzip -qo owncast.zip && rm -f owncast.zip && chmod +x owncast; fi"
                        + " && if [ ! -s .admin-pwd ]; then printf 'Ow%s!a' \"$(od -An -N8 -tx1 /dev/urandom | tr -d ' \\n')\" > .admin-pwd; fi"
                        + " && if [ ! -s .stream-key ]; then printf 'St%s' \"$(od -An -N8 -tx1 /dev/urandom | tr -d ' \\n')\" > .stream-key; fi"
                        + " && chmod 600 .admin-pwd .stream-key"
                        + " && test -f data/owncast.db || rm -f data/.admin-ready"
                        + " && printf '%s\\n' '#!/bin/sh' 'export HOME=/opt/owncast' 'export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin'"
                        + " 'exec /opt/owncast/owncast --webserverport 8150 --rtmpport 1935 --database /opt/owncast/data/owncast.db --logdir /opt/owncast/log' > start.sh"
                        + " && chmod +x start.sh && sh -n start.sh"
                        + " && if [ -f data/.admin-ready ]; then echo OWNCAST-OK; exit 0; fi"
                        + " && P=$(cat .admin-pwd) && K=$(cat .stream-key)"
                        + " && ( ./owncast --webserverport 8150 --rtmpport 1935 --adminpassword \"$P\" --database /opt/owncast/data/owncast.db --logdir /opt/owncast/log > .boot.log 2>&1 & echo $! > .boot.pid )"
                        + " && i=0; while [ $i -lt 30 ]; do curl -fsS http://127.0.0.1:8150/api/status >/dev/null 2>&1 && break; sleep 1; i=$((i+1)); done"
                        + " && if [ $i -ge 30 ]; then echo 'Owncast 启动超时'; tail -n 30 .boot.log; kill $(cat .boot.pid) 2>/dev/null; exit 1; fi"
                        + " && CODE=$(curl -sS -o .keys.json -w '%{http_code}' -u \"admin:$P\" -H 'Content-Type: application/json' -X POST"
                        + " --data-binary \"{\\\"value\\\":[{\\\"key\\\":\\\"$K\\\",\\\"comment\\\":\\\"默认推流密钥\\\"}]}\" http://127.0.0.1:8150/api/admin/config/streamkeys || true)"
                        + " && if [ \"$CODE\" != \"200\" ]; then echo \"Owncast 推流密钥设置失败 HTTP $CODE\"; cat .keys.json; echo; tail -n 30 .boot.log; kill $(cat .boot.pid) 2>/dev/null; exit 1; fi"
                        + " && kill $(cat .boot.pid) 2>/dev/null; sleep 2; kill -9 $(cat .boot.pid) 2>/dev/null || true"
                        + " && rm -f .boot.pid .boot.log .keys.json && touch data/.admin-ready"
                        + " && echo OWNCAST-OK",
                "unzip curl ffmpeg",
                startCmd("/opt/owncast", "sh start.sh", "8150"),
                "/opt/owncast/start.sh",
                "",
                "1935",
                "",
                "/opt/owncast/owncast.zip"));

        out.add(new Tpl(
                "mediamtx",
                "MediaMTX 流媒体网关",
                "8159",
                "/opt/mediamtx",
                "RTMP/RTSP 转 HLS 的轻量流媒体网关：OBS 或摄像头推流，浏览器/HLS 播放；网页管理 https://手机IP:8159（账号 admin，随机强密码），推流需同账号密码，HLS 播放公开",
                preferGitee("mediamtx_v1.23.0_linux_arm64.tar.gz",
                        "https://github.com/bluenviron/mediamtx/releases/download/v1.23.0/mediamtx_v1.23.0_linux_arm64.tar.gz"),
                "/opt/mediamtx/mediamtx.tar.gz",
                "mkdir -p /opt/mediamtx && cd /opt/mediamtx"
                        + " && if [ ! -x mediamtx ]; then tar xzf mediamtx.tar.gz && rm -f mediamtx.tar.gz && chmod +x mediamtx; fi"
                        + " && mkdir -p /etc/nginx/agentos-tls"
                        + " && if [ ! -f /etc/nginx/agentos-tls/site.crt ] || [ ! -f /etc/nginx/agentos-tls/site.key ]; then openssl req -x509 -newkey rsa:2048 -nodes -days 3650 -subj '/CN=agentos' -keyout /etc/nginx/agentos-tls/site.key -out /etc/nginx/agentos-tls/site.crt >/dev/null 2>&1 || true; fi"
                        + " && if [ ! -s .admin-pwd ]; then od -An -N8 -tx1 /dev/urandom | tr -d ' \\n' > .admin-pwd; fi"
                        + " && chmod 600 .admin-pwd && P=$(cat .admin-pwd)"
                        + " && printf '%s\\n' 'logLevel: info' 'api: true' 'apiAddress: 0.0.0.0:8156' 'metrics: false'"
                        + " 'pprof: true' 'pprofAddress: 127.0.0.1:8157' 'playback: true' 'playbackAddress: 127.0.0.1:8158'"
                        + " 'ui: true' 'uiAddress: 0.0.0.0:8159' 'uiServerKey: /etc/nginx/agentos-tls/site.key' 'uiServerCert: /etc/nginx/agentos-tls/site.crt' 'uiLiveProtocol: hls'"
                        + " 'rtsp: true' 'rtspTransports: [tcp]' 'rtspAddress: 0.0.0.0:8153' 'rtmp: true' 'rtmpAddress: 0.0.0.0:8154'"
                        + " 'hls: true' 'hlsAddress: 0.0.0.0:8151' 'hlsAllowOrigins: [\"*\"]' 'webrtc: false' 'srt: false' 'moq: false'"
                        + " 'authMethod: internal' 'authInternalUsers:' '  - user: any' '    pass:' '    ips: []' '    permissions:' '      - action: read' '      - action: playback'"
                        + " '  - user: admin' '    pass: '$P'' '    ips: []' '    permissions:' '      - action: publish' '      - action: read' '      - action: playback'"
                        + " '      - action: api' '      - action: metrics' '      - action: pprof' '      - action: ui' 'paths:' '  all_others:' > mediamtx.yml"
                        + " && chmod 600 mediamtx.yml"
                        + " && printf '%s\\n' '#!/bin/sh' 'export HOME=/opt/mediamtx' 'exec /opt/mediamtx/mediamtx /opt/mediamtx/mediamtx.yml' > start.sh"
                        + " && chmod +x start.sh && sh -n start.sh && test -x mediamtx && test -f mediamtx.yml"
                        + " && echo MEDIAMTX-OK",
                "tar curl openssl",
                startCmd("/opt/mediamtx", "sh start.sh", "8159"),
                "/opt/mediamtx/mediamtx.yml",
                "",
                "8151 8153 8154 8156",
                "",
                "/opt/mediamtx/mediamtx.tar.gz"));

        return out;
    }

    static Tpl byKey(String key) {
        for (Tpl t : all()) {
            if (t.key.equals(key)) return t;
        }
        return null;
    }
}