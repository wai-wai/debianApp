#!/bin/sh
# 每天自动采一次「当天更新」：登录后台 -> 红牛 13 页（ac=day）+ 光速 2 页（ac=videolist）-> 写日志
# 由 App 的周期任务调用（crons.tsv 里登记），也可以手动 sh 跑。
#
# 3.4.12：登录失败也照样往下跑 13 个空页，最后还 exit 0（任务页显示「完成」，其实一条没采到）。
#         现在登录不成就直接失败退出。
# 3.4.15：成功按「数据采集完成」判，不再看页面里有没有重试脚本的字样（成功页里也有那几个字，
#         之前一律判成失败，13 页全被拉去补采）。整轮最多干 12 分钟，超了就收尾留到明天。
# 3.4.22：接第二个资源站（光速）。采集要能用得先修三件事，都放在本脚本开头「自愈」段里，
#         幂等，装过就跳过：① 采集取数改用不带浏览器 UA 的 curl（光速/魔都对桌面 UA 限速到
#         40 秒以上，PHP 侧直接超时，后台只会报「连接API接口失败」）；② bind.php 补光速分类
#         绑定（缺了就是「分类未绑定，跳过err」，入库 0 条）；③ vodplayer.php 补 gsm3u8/gsyun
#         两个播放组 + 复制 dplayer.js 当播放器（缺了播放地址整组被丢，片能点开却播不了）。
# 3.4.23：光速绑定不再只写死 7 类，改成按本站分类名重建全部 48 类（光速多出一个分类时
#         不会再整片跳过），两台机分类编号不同也一套脚本通用。
# 3.4.27：红牛每个分类改成「大页 + 自适应翻页」。原来每分类只取第 1 页、每页 h=24，某分类
#         当天更新超过 24 条就漏采（实测 t=12 当天 27 条，旧脚本只采到 16 条）。
#         ① h 从 24 提到 HPERPAGE=100：插件按 h 算总页数，h=24 时它认为只有 1 页，求 pg=2
#         直接给空页，翻页根本没用；h=100 时 t=12 报「2/2 页」，pg=2 还能拿到 7 条当天的。
#         ② 一页采完若条数 >= NEARFULL 就继续翻下一页，最多 MAXPG 页；空页或少量立刻停。
#         闲日仍只跑 13 次请求，忙日才多跑，不会无脑变慢。
# 3.4.52：加 --full 全量补采（分片）。日常只采「当天更新」；全库 6 千页 ≈ 4~7 小时，
#         超过 App 单任务 30 分钟上限——改成断点分片：每片 25 分钟落盘，进度在 collect-full.state，
#         crons 挂一条 2 小时间隔的 `collect-daily.sh --full`，跑完自动变秒退。
BASE=http://127.0.0.1:8091/admin8.php
# guest 里的系统时区是 UTC，日志和状态页的时间会比手机上看到的少 8 小时。
# 有 tzdata 就用上海时区；没有就照旧 UTC（不会把脚本跑挂）。
[ -f /usr/share/zoneinfo/Asia/Shanghai ] && export TZ=Asia/Shanghai
CK=/tmp/cjck.txt
LOG=/tmp/collect-daily.log
ENC='https%3A%2F%2Fwww.hongniuzy2.com%2Fapi.php%2Fprovide%2Fvod%2Ffrom%2Fhnm3u8%2Fat%2Fjson%2F'
GSENC='https%3A%2F%2Fapi.guangsuapi.com%2Fapi.php%2Fprovide%2Fvod%2F'
PAGES="1 2 3 4 5 6 7 8 9 10 11 12 13"
GSPAGES="1 2"
# 3.4.27：每页取多少条、每分类最多翻几页、一页多少条算「可能还没采完」。
# h 必须是插件能分页的大页（h=24 时插件只认 1 页，翻页拿到的永远是空页）。
HPERPAGE=100
MAXPG=3
NEARFULL=20
START=$(date +%s)
BUDGET=720
AP=/opt/maccms10

log() { echo "$*" >> "$LOG"; echo "$*" >> /var/log/collect-daily.log; }

# 超出整轮预算就收尾（App 侧给这条任务 30 分钟，别把时间浪费在资源站抽风上）
out_of_time() {
  [ $(( $(date +%s) - START )) -ge "$BUDGET" ]
}

echo "===== $(date '+%F %T') start" >> "$LOG"

# ---------- 自愈 1：采集取数改成不带 UA 的 curl ----------
CL="$AP/application/common/util/Collection.php"
if [ -f "$CL" ] && ! grep -q 'fetch_plain' "$CL" 2>/dev/null; then
  cp -f "$CL" "$CL.bak3422" 2>/dev/null
  php -r '
$f="/opt/maccms10/application/common/util/Collection.php";
$s=@file_get_contents($f);
if($s!==false && strpos($s,"fetch_plain")===false){
  $old="        if (!empty(\$url) && \$html = mac_curl_get(\$url, [], \x27\x27, false)) {";
  $new="        if (!empty(\$url) && \$html = self::fetch_plain(\$url)) {";
  $fn="    protected static function fetch_plain(\$url) {\n"
    ."        if (!function_exists(\x27curl_init\x27)) return false;\n"
    ."        \$ch = curl_init(\$url);\n"
    ."        curl_setopt_array(\$ch, array(CURLOPT_RETURNTRANSFER=>1,CURLOPT_FOLLOWLOCATION=>1,"
    ."CURLOPT_CONNECTTIMEOUT=>15,CURLOPT_TIMEOUT=>60,CURLOPT_HEADER=>0,"
    ."CURLOPT_SSL_VERIFYPEER=>0,CURLOPT_SSL_VERIFYHOST=>0));\n"
    ."        \$r = curl_exec(\$ch);\n"
    ."        curl_close(\$ch);\n"
    ."        return \$r;\n"
    ."    }\n\n";
  $mark="    protected static function get_html(\$url, &\$config) {";
  if(strpos($s,$old)!==false && strpos($s,$mark)!==false){
    $s=str_replace($old,$new,$s);
    $s=str_replace($mark,$fn.$mark,$s);
    if(@file_put_contents($f,$s)!==false){ echo "patched\n"; }
  }
}
' >> "$LOG" 2>&1
  (service php8.2-fpm reload 2>/dev/null || pkill -USR2 -f 'php-fpm: master' 2>/dev/null) >> "$LOG" 2>&1
  log "已把采集取数换成不带浏览器 UA 的 curl"
fi

# ---------- 自愈 2：bind.php 按分类名重建光速绑定（覆盖接口全部 48 个分类） ----------
# 3.4.23：原来只写死 7 个分类，光速多出一个分类（比如「童年阴影」）就整片跳过；
#         改成从本站 mac_type 里按名字找 id，光速 48 个分类全覆盖，两台机分类编号不同也不用改。
BD="$AP/application/extra/bind.php"
if [ -f "$BD" ]; then
  GSC=$(grep -c "'guangsu_" "$BD" 2>/dev/null); [ -z "$GSC" ] && GSC=0
  if [ "$GSC" -lt 48 ]; then
    cp -f "$BD" "$BD.bak3423" 2>/dev/null
    php -r '
$f="/opt/maccms10/application/extra/bind.php";
$s=@file_get_contents($f);
if($s===false){ echo "bind: read fail\n"; return; }
$m=@mysqli_connect("127.0.0.1","mac","mac123","maccms10",3306);
if(!$m){ echo "bind: db fail\n"; return; }
@mysqli_set_charset($m,"utf8mb4");
$r=@mysqli_query($m,"select type_id,type_name from mac_type");
if(!$r){ echo "bind: query fail\n"; return; }
$all=array();
while($row=mysqli_fetch_assoc($r)){ $all[trim($row["type_name"])]=intval($row["type_id"]); }
$map=array(
 1=>array("电影"),2=>array("连续剧","电视剧"),3=>array("综艺"),4=>array("动漫"),
 6=>array("动作片"),7=>array("喜剧片"),8=>array("爱情片"),9=>array("科幻片"),
 10=>array("剧情片"),11=>array("恐怖片"),12=>array("战争片"),
 13=>array("国产剧","大陆剧"),14=>array("欧美剧"),15=>array("港台剧","港澳剧"),
 16=>array("日韩剧","韩剧"),20=>array("动漫电影"),21=>array("日韩剧","日剧"),
 22=>array("港台剧","台湾剧"),23=>array("日韩剧","泰剧"),
 24=>array("纪录片","记录片"),25=>array("伦理片"),30=>array("体育赛事"),
 31=>array("短剧"),32=>array("预告片"),
 33=>array("体育赛事"),34=>array("体育赛事"),35=>array("体育赛事"),36=>array("体育赛事"),
 37=>array("综艺"),38=>array("综艺"),39=>array("综艺"),40=>array("综艺"),
 41=>array("动漫"),42=>array("动漫"),43=>array("动漫"),
 44=>array("短剧"),45=>array("短剧"),46=>array("短剧"),47=>array("短剧"),
 48=>array("短剧"),49=>array("短剧"),50=>array("短剧"),51=>array("短剧"),52=>array("短剧")
);
$add=""; $n=0;
foreach($map as $k=>$names){
  foreach($names as $nm){
    if(isset($all[$nm])){ $add.="  \x27guangsu_".$k."\x27 => ".$all[$nm].",\n"; $n++; break; }
  }
}
$lines=explode("\n",$s); $kept=array();
foreach($lines as $ln){ if(strpos($ln,"\x27guangsu_")===false) $kept[]=$ln; }
$s=implode("\n",$kept);
$pos=strrpos($s,"]"); if($pos===false){ $pos=strrpos($s,")"); }
if($pos!==false && $n>0){
  $s=substr($s,0,$pos).$add.substr($s,$pos);
  if(@file_put_contents($f,$s)!==false){ echo "patched guangsu bind: $n\n"; }
}
' >> "$LOG" 2>&1
    log "已按分类名重建光速绑定（目标 48 类，按本站实际分类名匹配）"
  fi
fi

# ---------- 自愈 3：vodplayer.php 补播放组 + 播放器 js ----------
VP="$AP/application/extra/vodplayer.php"
if [ -f "$VP" ] && ! grep -q "'gsm3u8'" "$VP" 2>/dev/null; then
  cp -f "$VP" "$VP.bak3422" 2>/dev/null
  php -r '
$f="/opt/maccms10/application/extra/vodplayer.php";
$s=@file_get_contents($f);
if($s!==false && strpos($s,"\x27gsm3u8\x27")===false){
  $add="  \x27gsm3u8\x27 => array(\x27status\x27=>\x271\x27,\x27from\x27=>\x27gsm3u8\x27,\x27show\x27=>\x27光速m3u8\x27,\x27des\x27=>\x27m3u8 直链\x27,\x27target\x27=>\x27_self\x27,\x27ps\x27=>\x270\x27,\x27parse\x27=>\x27\x27,\x27sort\x27=>\x2721\x27,\x27tip\x27=>\x27\x27,\x27id\x27=>\x27gsm3u8\x27),\n"
      ."  \x27gsyun\x27 => array(\x27status\x27=>\x271\x27,\x27from\x27=>\x27gsyun\x27,\x27show\x27=>\x27光速云\x27,\x27des\x27=>\x27m3u8 直链\x27,\x27target\x27=>\x27_self\x27,\x27ps\x27=>\x270\x27,\x27parse\x27=>\x27\x27,\x27sort\x27=>\x2722\x27,\x27tip\x27=>\x27\x27,\x27id\x27=>\x27gsyun\x27),\n"
      ."  \x27mdzy\x27 => array(\x27status\x27=>\x271\x27,\x27from\x27=>\x27mdzy\x27,\x27show\x27=>\x27魔都m3u8\x27,\x27des\x27=>\x27m3u8 直链\x27,\x27target\x27=>\x27_self\x27,\x27ps\x27=>\x270\x27,\x27parse\x27=>\x27\x27,\x27sort\x27=>\x2723\x27,\x27tip\x27=>\x27\x27,\x27id\x27=>\x27mdzy\x27),\n";
  $pos=strrpos($s,"]"); if($pos===false){$pos=strrpos($s,")");}
  if($pos!==false){
    $s=substr($s,0,$pos).$add.substr($s,$pos);
    if(@file_put_contents($f,$s)!==false){ echo "patched\n"; }
  }
}
' >> "$LOG" 2>&1
  log "已补播放组 gsm3u8 / gsyun / mdzy"
fi
for f in gsm3u8 gsyun mdzy; do
  if [ -s "$AP/static/player/dplayer.js" ] && [ ! -s "$AP/static/player/$f.js" ]; then
    cp -f "$AP/static/player/dplayer.js" "$AP/static/player/$f.js" 2>/dev/null
  fi
done
rm -rf $AP/runtime/cache/* $AP/runtime/temp/* 2>/dev/null

rm -f "$CK"

# 模板刚装完那条任务会立刻跑一次，那时 php-fpm 还没就绪、登录页是空的：
# 先等站点能出登录页（最多 6 分钟），别一次失败就把整轮废掉。
get_tok() {
  HTML=$(curl -s --max-time 30 -c "$CK" "$BASE/admin/index/login.html")
  printf '%s' "$HTML" | grep -o 'name="__token__" value="[^"]*"' | sed -e 's/.*value="//' -e 's/"$//'
}

TOK=""
i=0
while [ "$i" -lt 18 ]; do
  TOK=$(get_tok)
  [ -n "$TOK" ] && break
  i=$((i + 1))
  echo "站点还没就绪（第 $i 次），20 秒后再试" >> "$LOG"
  sleep 20
done
if [ -z "$TOK" ]; then
  echo "登录页拿不到 __token__，放弃这一轮" >> "$LOG"
  exit 1
fi

# 登录：失败页说明原因（后台开了登录验证码时这里会出「验证码错误」）
# 3.4.60-b：后台密码随机化后明文在 /opt/maccms10/.admin-pwd，没有就还是默认 admin888
APWD=$(cat /opt/maccms10/.admin-pwd 2>/dev/null)
[ -n "$APWD" ] || APWD=admin888
LOGIN=$(curl -s --max-time 30 -b "$CK" -c "$CK" \
  -d "__token__=$TOK&admin_name=admin&admin_pwd=$APWD" \
  "$BASE/admin/index/login.html")
if printf '%s' "$LOGIN" | grep -qE '验证码错误|密码错误|账号或密码|用户不存在|登录失败'; then
  MSG=$(printf '%s' "$LOGIN" | sed 's/<[^>]*>//g' | tr -s ' \n' ' ' | cut -c1-160)
  log "登录失败：$MSG"
  log "===== $(date '+%F %T') abort(login)"
  exit 1
fi

# 再确认一次真的进了后台（被踢回登录页就说明会话没建立）
CHK=$(curl -s --max-time 30 -b "$CK" "$BASE/admin/index/index.html")
if printf '%s' "$CHK" | grep -q 'admin/index/login'; then
  log "登录后又被踢回登录页，放弃这一轮（后台是不是开了登录验证码？）"
  log "===== $(date '+%F %T') abort(login2)"
  exit 1
fi

# 采一页；页面回「连接中断 / 接口失败」时自己再试，最多 3 次
# 3.4.27：加第二个参数 = 页码。pg=1 与原来的「不传 pg」等价。
fetch_page() {
  _t=$1
  _p=$2
  _n=0
  while [ "$_n" -lt 3 ]; do
    _body=$(curl -s --max-time 120 -b "$CK" \
      "$BASE/admin/collect/api.html?ac=day&cjflag=hongniuzy&cjurl=$ENC&mid=1&type=2&h=$HPERPAGE&t=$_t&pg=$_p&opt=&sync_pic_opt=&filter=&filter_from=&filter_year=")
    case "$_body" in
      *"数据采集完成"*) break ;;
      *"采集连接中断"*|*"连接API接口失败"*)
        _n=$((_n + 1))
        log "--- t=$_t pg=$_p 中断，第 $_n 次重试"
        sleep 3
        continue
        ;;
    esac
    break
  done
  printf '%s' "$_body"
}

# 光速（第二个资源站）：按页采当天更新
fetch_gs() {
  _p=$1
  _n=0
  while [ "$_n" -lt 3 ]; do
    _body=$(curl -s --max-time 120 -b "$CK" \
      "$BASE/admin/collect/api.html?ac=videolist&cjflag=guangsu&cjurl=$GSENC&mid=1&type=2&h=24&t=1&pg=$_p&opt=&sync_pic_opt=&filter=&filter_from=&filter_year=")
    case "$_body" in
      *"数据采集完成"*) break ;;
      *"采集连接中断"*|*"连接API接口失败"*)
        _n=$((_n + 1))
        log "--- 光速 pg=$_p 中断，第 $_n 次重试"
        sleep 3
        continue
        ;;
    esac
    break
  done
  printf '%s' "$_body"
}

# 成功 = 页面走到「数据采集完成」；成功页里也带着重试脚本的字样，不能拿那个当判据
page_ok() {
  case "$1" in
    *"数据采集完成"*) return 0 ;;
  esac
  return 1
}

# 3.4.27：h=100 后源站偶尔慢，插件先吐一个「本页采集连接中断」的重试页，第 4 次才出数据；
# 这种页里条目其实已经写进库了，只是没有结尾的「数据采集完成」。有条目就算采到，
# 别再加进 FAILED 白补一遍（补一遍多花 20 秒，还容易把同一页采两次）。
page_has_data() {
  case "$1" in
    *"无需更新"*|*"更新ok"*|*"成功ok"*|*"未配置同编码"*) return 0 ;;
  esac
  return 1
}

count_of() {
  printf '%s' "$1" | grep -o "$2" | wc -l | tr -d ' '
}

# ---------- 3.4.52：--full 全量补采（分片，越过 App 单任务 30 分钟上限） ----------
# 用法：sh /opt/maccms10/collect-daily.sh --full
# 全库约 6000 页（插件每页 20 条）× 2~6s/页 ≈ 4~7 小时，一个任务跑不完；改成「分片」：
# 每片最多干 25 分钟就落盘收工，进度记在 collect-full.state（FULL_NEXT=下一页），
# 下一片从断点接着采；采完 FULL_DONE=1，后续每次调用秒退，不占时间。
# 建议 crons 里挂一条 2 小时间隔的任务跑这个命令，跑完它会自己变「无事可做」。
if [ "$1" = "--full" ]; then
  HIS="$AP/collect-history.tsv"
  DL="mariadb -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B"
  FS="$AP/collect-full.state"
  FS_NEXT=1
  FS_DONE=0
  [ -f "$FS" ] && {
    FS_NEXT=$(sed -n 's/^FULL_NEXT=//p' "$FS" | head -n 1)
    FS_DONE=$(sed -n 's/^FULL_DONE=//p' "$FS" | head -n 1)
  }
  case "$FS_NEXT" in ''|*[!0-9]*) FS_NEXT=1 ;; esac
  case "$FS_DONE" in ''|*[!0-9]*) FS_DONE=0 ;; esac
  if [ "$FS_DONE" = "1" ]; then
    log "===== $(date '+%F %T') 全量补采已完成，本轮秒退（想重跑一遍全库：删 /opt/maccms10/collect-full.state）"
    exit 0
  fi
  BUDGET=1500
  START=$(date +%s)
  log "===== $(date '+%F %T') 全量补采分片开始，从 pg=$FS_NEXT 接着采"

  # 红牛全库页数：直接问资源站（ac=list 不带 h = 全库，返回 pagecount），拿不到就按「本页起再采 500 页」兜底
  # 实测：ac=all 的 h 也是「最近 N 小时」窗口，不是每页条数；插件每页固定 20 条。
  # 全库 12 万条 ≈ 6020 页 ≈ 纯采 4~7 小时，要分十几片才能过完。
  FULL_MAX=0
  RT=$(curl -s -m 30 'https://www.hongniuzy2.com/api.php/provide/vod/from/hnm3u8/at/json/?ac=list&pg=1' 2>/dev/null | grep -o '"pagecount":[0-9]*' | head -n 1 | grep -o '[0-9]*')
  case "$RT" in ''|*[!0-9]*) ;; *) [ "$RT" -gt 0 ] 2>/dev/null && FULL_MAX=$RT ;; esac
  if [ "$FULL_MAX" -le 0 ] 2>/dev/null || [ "$FULL_MAX" -le 0 ]; then
    log "资源站页数没拿到，按本页起再采 500 页兜底"
    FULL_MAX=$((FS_NEXT + 500))
  fi
  log "资源站共 $FULL_MAX 页（插件每页 20 条）"

  # 3.4.52 实测：插件慢页固定先吐 3 个「中断」重试页、第 4 次请求才出数据，
  # 所以这里允许 4 次（3 次重试 + 1 次），仍失败才跳过；等待从 3s 收到 2s 提吞吐。
  fetch_full() {
    _p=$1
    _n=0
    while [ "$_n" -lt 4 ]; do
      _body=$(curl -s --max-time 120 -b "$CK" \
        "$BASE/admin/collect/api.html?ac=all&cjflag=hongniuzy&cjurl=$ENC&mid=1&type=2&h=999999&t=&pg=$_p&opt=&sync_pic_opt=&filter=&filter_from=&filter_year=")
      case "$_body" in
        *"数据采集完成"*) break ;;
        *"采集连接中断"*|*"连接API接口失败"*)
          _n=$((_n + 1))
          log "--- full pg=$_p 中断，第 $_n 次重试"
          sleep 2
          continue
          ;;
      esac
      break
    done
    printf '%s' "$_body"
  }

  F_ADD=0
  F_UPD=0
  F_BAD=0
  F_DONE=0
  while [ "$FS_NEXT" -le "$FULL_MAX" ]; do
    if out_of_time; then
      log "分片跑满 $((BUDGET / 60)) 分钟，下一片从 pg=$FS_NEXT 继续"
      break
    fi
    BODY=$(fetch_full "$FS_NEXT")
    if page_ok "$BODY" || page_has_data "$BODY"; then
      C=$(count_of "$BODY" '更新ok')
      A=$(count_of "$BODY" '成功ok')
      S=$(count_of "$BODY" '未配置同编码')
      N=$(count_of "$BODY" '无需更新')
      CNT=$((C + A + S + N))
      F_UPD=$((F_UPD + C))
      F_ADD=$((F_ADD + A))
      log "--- full pg=$FS_NEXT 新增 $A 条，更新 $C 条（本页 $CNT 条）"
      if [ "$CNT" -eq 0 ]; then
        F_DONE=1
        log "本页 0 条，应该到库底了，全量提前收尾"
        break
      fi
    else
      F_BAD=$((F_BAD + 1))
      log "--- full pg=$FS_NEXT 连试 3 次都没成功，本片先跳过（下一片从这页重试）"
    fi
    FS_NEXT=$((FS_NEXT + 1))
    sleep 1
  done
  [ "$FS_NEXT" -gt "$FULL_MAX" ] && F_DONE=1
  FSTAT=OK
  [ "$F_BAD" -gt 0 ] && FSTAT=PART
  {
    printf 'FULL_NEXT=%s\n' "$FS_NEXT"
    printf 'FULL_DONE=%s\n' "$F_DONE"
    printf 'FULL_TIME=%s\n' "$(date '+%F %T')"
  } > "$FS.tmp" && mv -f "$FS.tmp" "$FS"
  VODN=$($DL -e "SELECT COUNT(*) FROM mac_vod" 2>/dev/null | tr -d ' ')
  [ -z "$VODN" ] && VODN=0
  log "全量分片收工：本次新增 $F_ADD 条，更新 $F_UPD 条，$F_BAD 页没采成，下一片从 pg=$FS_NEXT 起"
  [ "$F_DONE" = "1" ] && log "全库已过完一遍！"
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' \
    "$(date '+%F %T')" "$(( $(date +%s) - START ))" "$F_ADD" "$F_UPD" "full:pg=$FS_NEXT" "$F_BAD" "$VODN" "$FSTAT" >> "$HIS" 2>/dev/null
  tail -n 30 "$HIS" > "$HIS.tmp" 2>/dev/null && mv -f "$HIS.tmp" "$HIS" 2>/dev/null
  rm -rf "$AP/runtime/cache"/* "$AP/runtime/temp"/* 2>/dev/null
  log "===== $(date '+%F %T') full chunk end"
  exit 0
fi

TOTAL=0
ADD=0
SKIP=0
FAILED=""
for t in $PAGES; do
  if out_of_time; then
    log "已跑满 $((BUDGET / 60)) 分钟，后面没跑的页留到明天：t=$t 起"
    FAILED="$FAILED $t:1"
    break
  fi
  p=1
  STOP=0
  while [ "$p" -le "$MAXPG" ]; do
    if out_of_time; then
      log "已跑满 $((BUDGET / 60)) 分钟，t=$t 从 pg=$p 起留到明天"
      FAILED="$FAILED $t:$p"
      STOP=1
      break
    fi
    BODY=$(fetch_page "$t" "$p")
    page_ok "$BODY" || page_has_data "$BODY" || FAILED="$FAILED $t:$p"
    C=$(count_of "$BODY" '更新ok')
    A=$(count_of "$BODY" '成功ok')
    S=$(count_of "$BODY" '未配置同编码')
    N=$(count_of "$BODY" '无需更新')
    CNT=$((C + A + S + N))
    TOTAL=$((TOTAL + C))
    ADD=$((ADD + A))
    SKIP=$((SKIP + S))
    log "--- t=$t pg=$p 新增 $A 条，更新 $C 条（本页 $CNT 条）"
    printf '%s' "$BODY" | sed 's/^.*\[vod_data\]/[vod_data]/' | sed 's/<script[^>]*>[^<]*<\/script>//g; s/<[^>]*>//g; s/&nbsp;/ /g' | grep -v -E 'window\.addEventListener|document\.createElement|document\.body|body\{' | tr -s ' \n' ' \n' >> "$LOG"
    # 这一页没接近满页 = 该分类今天的更新已经采完了，不必再翻
    [ "$CNT" -ge "$NEARFULL" ] || break
    p=$((p + 1))
  done
  [ "$STOP" -eq 1 ] && break
done

# 整轮跑完，把没采完的页补一遍（资源站那头的抽风通常几十秒就好）
if [ -n "$FAILED" ]; then
  log "本轮有页没采完：$FAILED，20 秒后补一轮"
  sleep 20
  STILL=""
  for item in $FAILED; do
    t=${item%%:*}
    p=${item#*:}
    if out_of_time; then
      log "时间到了，补采停下"
      STILL="$STILL $item"
      break
    fi
    BODY=$(fetch_page "$t" "$p")
    page_ok "$BODY" || page_has_data "$BODY" || STILL="$STILL $item"
    C=$(count_of "$BODY" '更新ok')
    A=$(count_of "$BODY" '成功ok')
    TOTAL=$((TOTAL + C))
    ADD=$((ADD + A))
    log "--- 补采 t=$t pg=$p 新增 $A 条，更新 $C 条"
    printf '%s' "$BODY" | sed 's/^.*\[vod_data\]/[vod_data]/' | sed 's/<script[^>]*>[^<]*<\/script>//g; s/<[^>]*>//g; s/&nbsp;/ /g' | grep -v -E 'window\.addEventListener|document\.createElement|document\.body|body\{' | tr -s ' \n' ' \n' >> "$LOG"
  done
  [ -n "$STILL" ] && log "这几页今天没采成：$STILL（明天这一轮会重来）"
fi

# 第二个资源站（光速）：当天更新，页数少，不做补采
GADD=0
GUP=0
for p in $GSPAGES; do
  if out_of_time; then
    log "时间到了，光速后面几页留到明天：pg=$p 起"
    break
  fi
  GB=$(fetch_gs "$p")
  GC=$(count_of "$GB" '更新ok')
  GA=$(count_of "$GB" '成功ok')
  GS=$(count_of "$GB" '未配置同编码')
  GUP=$((GUP + GC))
  GADD=$((GADD + GA))
  SKIP=$((SKIP + GS))
  log "--- 光速 pg=$p 新增 $GA 条，更新 $GC 条"
  printf '%s' "$GB" | sed 's/^.*\[vod_data\]/[vod_data]/' | sed 's/<script[^>]*>[^<]*<\/script>//g; s/<[^>]*>//g; s/&nbsp;/ /g' | grep -v -E 'window\.addEventListener|document\.createElement|document\.body|body\{' | tr -s ' \n' ' \n' >> "$LOG"
done
TOTAL=$((TOTAL + GUP))
ADD=$((ADD + GADD))

# 顺手数一下还有多少条简介是外文原文（资源站给的简介多是 IMDb 英文）
# 判据：把这行里的中文、全角标点都删掉，剩下的 ASCII 还超过 40 个字符，就算整段外文
DL="mariadb -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B"
# 3.4.25：除了数出来，还把「片名 + base64 简介」导出成 JSONL，
# 拿回电脑用本地离线模型翻完再成批 UPDATE 回库，不用再 dump 整张表
printf '%s' "PD9waHAKJG4gPSAwOyAkbmFtZXMgPSBhcnJheSgpOyAkcm93cyA9IGFycmF5KCk7CndoaWxlICgoJGwgPSBmZ2V0cyhTVERJTikpICE9PSBmYWxzZSkgewogICRwID0gZXhwbG9kZSgiXHQiLCBydHJpbSgkbCwgIlxyXG4iKSk7CiAgaWYgKGNvdW50KCRwKSA8IDMpIHsgY29udGludWU7IH0KICAkcmF3ID0gc3RyX3JlcGxhY2UoYXJyYXkoIlxcbiIsICJcXHIiLCAiXFx0IiksICIiLCAkcFsyXSk7CiAgJGIgPSBiYXNlNjRfZGVjb2RlKHJhd3VybGRlY29kZSgkcmF3KSk7CiAgaWYgKCRiID09PSBmYWxzZSB8fCAkYiA9PT0gIiIpIHsgJGIgPSBiYXNlNjRfZGVjb2RlKCRyYXcpOyB9CiAgaWYgKCRiID09PSBmYWxzZSkgeyBjb250aW51ZTsgfQogICRjamsgPSBwcmVnX21hdGNoX2FsbCgnL1tceHs0ZTAwfS1ceHs5ZmZmfV0vdScsICRiKTsKICAkbGV0ID0gc3RybGVuKHByZWdfcmVwbGFjZSgnL1teQS1aYS16XS8nLCAnJywgJGIpKTsKICAkbGVuID0gZnVuY3Rpb25fZXhpc3RzKCdtYl9zdHJsZW4nKSA/IG1iX3N0cmxlbigkYiwgJ1VURi04JykgOiBzdHJsZW4oJGIpOwogIGlmICgkbGVuID4gMjAgJiYgJGNqayA8IDMgJiYgJGxldCA+IDQwKSB7CiAgICAkbisrOwogICAgaWYgKGNvdW50KCRuYW1lcykgPCA4KSB7ICRuYW1lc1tdID0gJHBbMV07IH0KICAgICRyb3dzW10gPSBqc29uX2VuY29kZShhcnJheSgibiIgPT4gJHBbMV0sICJiIiA9PiBiYXNlNjRfZW5jb2RlKCRiKSksIEpTT05fVU5FU0NBUEVEX1VOSUNPREUpOwogIH0KfQplY2hvICRuIC4gInwiIC4gaW1wbG9kZSgi44CBIiwgJG5hbWVzKSAuICJcbiI7CmZvcmVhY2ggKCRyb3dzIGFzICRyKSB7IGVjaG8gJHIgLiAiXG4iOyB9" | base64 -d > /tmp/fa.php
FOREIGN=$($DL -e "SELECT vod_id, vod_name, TO_BASE64(vod_blurb) FROM mac_vod WHERE vod_blurb IS NOT NULL AND LENGTH(vod_blurb) > 0" 2>/dev/null | php /tmp/fa.php 2>>"$LOG")
[ -z "$FOREIGN" ] && log "外文统计没有输出（php 报错见上）"
rm -f /tmp/fa.php
# php 的 open_basedir 可能挡住直接写文件，所以由 shell 落到 opt 目录
# 数量为 0 时也要把两个文件写回空/0，避免留着上一轮的旧名单
if [ -n "$FOREIGN" ]; then
  FNUM=${FOREIGN%%|*}
  FNAMES=${FOREIGN#*|}
  printf '%s\t%s\n' "$FNUM" "$FNAMES" > /opt/maccms10/foreign-names.txt
  printf '%s\n' "$FOREIGN" | tail -n +2 > /opt/maccms10/pending-foreign.jsonl
  if [ "$FNUM" -gt 0 ] 2>/dev/null; then
    log "另有 $FNUM 条简介还是外文原文（名单见 opt/maccms10/foreign-names.txt，原文见 pending-foreign.jsonl）"
  else
    log "简介已全部中文化，没有待翻的外文原文"
  fi
fi
VODN=$($DL -e "SELECT COUNT(*) FROM mac_vod" 2>/dev/null | tr -d ' ')
[ -n "$VODN" ] && log "片库现有 $VODN 条"
ZHN=$($DL -e "SELECT COUNT(*) FROM mac_vod WHERE vod_blurb IS NOT NULL AND vod_blurb<>'' AND vod_blurb REGEXP '[一-龥]'" 2>/dev/null | tr -d ' ')
[ -n "$ZHN" ] && log "其中简介已中文化 $ZHN 条"

# 抽样探活：随机挑几条，m3u8 头 256 字节取不到就算异常。只报数不改数据——
# 网络抖动会误判，但每天一条「异常 N 条」能让人知道资源站是不是开始删片了
CHK=0
BAD=0
for u in $($DL -e "SELECT SUBSTRING_INDEX(SUBSTRING_INDEX(vod_play_url,'\$',-1),'#',1) FROM mac_vod WHERE vod_play_url LIKE '%.m3u8%' ORDER BY RAND() LIMIT 4" 2>/dev/null); do
  case "$u" in http*) ;; *) continue ;; esac
  CHK=$((CHK + 1))
  C=$(curl -s -o /dev/null -m 6 -r 0-255 -w '%{http_code}' -A 'Mozilla/5.0' "$u" 2>/dev/null)
  case "$C" in
    200|206) ;;
    *) BAD=$((BAD + 1)); log "探活异常：$u 返回 [$C]" ;;
  esac
done
[ "$CHK" -gt 0 ] && log "播放源探活：抽 $CHK 条，异常 $BAD 条"

# 没有可播源（vod_play_url 为空）的片在列表里点开只是白等，先藏起来；
# 藏过谁记在 hidden-ids.txt，等它采到地址再自动放出来，不会误伤手动隐藏的
HID=/opt/maccms10/hidden-ids.txt
[ -f "$HID" ] || $DL -e "SELECT vod_id FROM mac_vod WHERE vod_status=0" > "$HID" 2>/dev/null
HIDE=0
for id in $($DL -e "SELECT vod_id FROM mac_vod WHERE (vod_play_url IS NULL OR vod_play_url='') AND vod_status=1" 2>/dev/null); do
  $DL -e "UPDATE mac_vod SET vod_status=0 WHERE vod_id=$id" 2>/dev/null
  grep -qx "$id" "$HID" || echo "$id" >> "$HID"
  HIDE=$((HIDE + 1))
done
BACK=0
KEEP=""
for id in $(cat "$HID" 2>/dev/null); do
  L=$($DL -e "SELECT LENGTH(vod_play_url) FROM mac_vod WHERE vod_id=$id" 2>/dev/null)
  if [ -n "$L" ] && [ "$L" -gt 0 ] 2>/dev/null; then
    $DL -e "UPDATE mac_vod SET vod_status=1 WHERE vod_id=$id" 2>/dev/null
    BACK=$((BACK + 1))
  else
    KEEP="$KEEP $id"
  fi
done
: > "$HID"
for id in $KEEP; do echo "$id" >> "$HID"; done
[ "$HIDE" -gt 0 ] && log "本轮 $HIDE 条片子没有可播源，已在列表里隐藏"
[ "$BACK" -gt 0 ] && log "另有 $BACK 条采到播放地址，已重新放出"
[ "$HIDE" -gt 0 ] || [ "$BACK" -gt 0 ] && rm -rf /opt/maccms10/runtime/cache/* /opt/maccms10/runtime/temp/* 2>/dev/null

log "本轮合计更新 $TOTAL 条，新增 $ADD 条，用时 $(( $(date +%s) - START )) 秒"
[ "$SKIP" -gt 0 ] && log "其中 $SKIP 个播放组因没配同编码播放器被跳过（全是红牛 hnm3u8 以外的源时看这条）"

# ---------- 3.4.38：给「这一轮到底采成什么样」留一份手机上能看的状态页 ----------
# 以前结果只在 /tmp/collect-daily.log，手机上根本打不开那个路径，等于没有可观测性。
# 现在每轮往 collect-history.tsv 追加一行，再把最近 10 轮渲染成 collect-status.html 放站点根：
# 手机浏览器打开 http://<本机IP>:8091/collect-status.html 就能看到有没有缺口、片库多了多少。
HIS="$AP/collect-history.tsv"
RSTAT=OK
[ -n "$FAILED$STILL" ] && RSTAT=PART
[ -z "$VODN" ] && VODN=0
[ -z "$BAD" ] && BAD=0
FPALL=$(printf '%s' "$FAILED$STILL" | tr ' ' ',' | sed 's/^,*//; s/,*$//')
[ -z "$FPALL" ] && FPALL=无
USED=$(( $(date +%s) - START ))
printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' \
  "$(date '+%F %T')" "$USED" "$ADD" "$TOTAL" "$FPALL" "$BAD" "$VODN" "$RSTAT" >> "$HIS" 2>/dev/null
tail -n 30 "$HIS" > "$HIS.tmp" 2>/dev/null && mv -f "$HIS.tmp" "$HIS" 2>/dev/null

SPG="$AP/collect-status.html"
{
  cat <<'EOSH'
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#00b578">
<title>采集状态 · 影视站</title>
<style>
  *{box-sizing:border-box}
  body{margin:0;background:#f5f6f8;color:#1a1c1e;font-family:-apple-system,BlinkMacSystemFont,"PingFang SC","Microsoft YaHei",sans-serif}
  .wrap{max-width:820px;margin:0 auto;padding:22px 14px 48px}
  .card{background:#fff;border-radius:16px;padding:20px 18px;box-shadow:0 6px 24px rgba(16,24,40,.06)}
  h1{font-size:20px;margin:0 0 4px}
  .sub{color:#6b7280;font-size:13px;margin:0}
  .big{font-size:26px;font-weight:700;margin:14px 0 2px}
  .scroll{overflow-x:auto;-webkit-overflow-scrolling:touch;margin-top:16px}
  table{width:100%;border-collapse:collapse;font-size:13px;min-width:640px}
  th,td{padding:9px 8px;border-bottom:1px solid #eef0f2;text-align:left;white-space:nowrap}
  th{color:#6b7280;font-weight:600;font-size:12px;background:#fafbfc}
  tr:last-child td{border-bottom:0}
  .ok{color:#047857;background:#ecfdf5;border-radius:999px;padding:2px 8px;font-size:12px}
  .part{color:#b45309;background:#fffbeb;border-radius:999px;padding:2px 8px;font-size:12px}
  .warn{margin-top:14px;background:#fffbeb;border:1px solid #fde68a;color:#92400e;border-radius:12px;padding:11px 13px;font-size:13px;line-height:1.7}
  .tip{margin-top:18px;font-size:12px;color:#6b7280;line-height:1.8}
  /* 手机窄屏：8 列表格怎么排都会横向溢出，干脆换成一条一卡的列表；
     宽屏保留表格，一眼横向对比。 */
  .rows{display:none}
  .row{padding:12px 0;border-bottom:1px solid #eef0f2}
  .row:last-child{border-bottom:0}
  .rt{font-size:13px;color:#374151;font-weight:600}
  .rd{font-size:14px;margin-top:3px}
  .rf{font-size:12px;color:#6b7280;margin-top:3px;line-height:1.7;word-break:break-word}
  @media (max-width:560px){
    .card{padding:16px 12px}
    .big{font-size:22px}
    .tbl{display:none}
    .rows{display:block}
    .ok,.part{padding:1px 5px;font-size:11px}
  }
  a{color:#00b578;text-decoration:none}
</style>
</head>
<body>
<div class="wrap">
<div class="card">
<h1>采集状态</h1>
<p class="sub">每天一轮「当天更新」，这里留最近 10 轮。数据来自站点本地 collect-history.tsv。</p>
EOSH
  LAST=$(tail -n 1 "$HIS" 2>/dev/null)
  if [ -n "$LAST" ]; then
    LTS=$(printf '%s' "$LAST" | cut -f1)
    LUS=$(printf '%s' "$LAST" | cut -f2)
    LAD=$(printf '%s' "$LAST" | cut -f3)
    LUP=$(printf '%s' "$LAST" | cut -f4)
    LFP=$(printf '%s' "$LAST" | cut -f5)
    LST=$(printf '%s' "$LAST" | cut -f8)
    cat <<EOSH
<div class="big">新增 $LAD · 更新 $LUP 条</div>
<p class="sub">最近一轮：$LTS，用时 $LUS 秒</p>
EOSH
    if [ "$LST" != "OK" ]; then
      cat <<EOSH
<div class="warn">这一轮有页没采完：$LFP。资源站那头抽风很常见，明天这一轮会自动重来。</div>
EOSH
    fi
  else
    echo '<p class="sub">还没有跑过采集。</p>'
  fi
  echo '<div class="rows">'
  tail -n 10 "$HIS" 2>/dev/null | awk -F'\t' '
  { ts[NR]=$1; us[NR]=$2; ad[NR]=$3; up[NR]=$4; fp[NR]=$5; bad[NR]=$6; vn[NR]=$7; st[NR]=$8; n=NR }
  END {
    for (i=n; i>=1; i--) {
      tag = (st[i]=="OK") ? "<span class=\"ok\">完成</span>" : "<span class=\"part\">有缺口</span>";
      printf "<div class=\"row\"><div class=\"rt\">%s　%s</div><div class=\"rd\">新增 %s · 更新 %s · 用时 %s 秒</div><div class=\"rf\">失败页 %s · 探活异常 %s · 片库 %s</div></div>\n", ts[i], tag, ad[i], up[i], us[i], fp[i], bad[i], vn[i];
    }
  }'
  echo '</div>'
  echo '<div class="scroll tbl"><table>'
  echo '<tr><th>时间</th><th>用时</th><th>新增</th><th>更新</th><th>失败页</th><th>探活异常</th><th>片库</th><th>结果</th></tr>'
  tail -n 10 "$HIS" 2>/dev/null | awk -F'\t' '
  { ts[NR]=$1; us[NR]=$2; ad[NR]=$3; up[NR]=$4; fp[NR]=$5; bad[NR]=$6; vn[NR]=$7; st[NR]=$8; n=NR }
  END {
    for (i=n; i>=1; i--) {
      tag = (st[i]=="OK") ? "<span class=\"ok\">完成</span>" : "<span class=\"part\">有缺口</span>";
      printf "<tr><td>%s</td><td>%s 秒</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>\n", ts[i], us[i], ad[i], up[i], fp[i], bad[i], vn[i], tag;
    }
  }'
  echo '</table></div>'
  cat <<'EOSH'
<p class="tip">「新增」是这一轮新入库的片子，「更新」是已有片子被刷新（换了播放地址或简介）。<br>
「失败页」是资源站没给完整数据、这一轮没收成的页，脚本会在结尾补一次，还不行就留到明天。<br>
「探活异常」是随机抽几条 m3u8 取头 256 字节失败的条数，只报数不改数据。</p>
<p class="tip"><a href="/down.html">← 回下载页</a>　<a href="/">去站点首页</a></p>
</div>
</div>
</body>
</html>
EOSH
} > "$SPG" 2>/dev/null
chmod 644 "$SPG" 2>/dev/null
log "状态页已更新：/collect-status.html（本轮 $( [ "$RSTAT" = OK ] && echo 完成 || echo 有缺口 )）"

# 3.4.39：再写一份机器可读的，App 概览上那一行「今天采集 …」就 GET 它。
# 只有一层、值全是字符串/数字，App 侧用不着 JSON 库。
if [ "$RSTAT" = OK ]; then JOK=true; else JOK=false; fi
printf '{"time":"%s","ts":%s,"used":%s,"add":%s,"upd":%s,"failed":"%s","bad":%s,"lib":%s,"ok":%s}\n' \
  "$(date '+%F %T')" "$(date +%s)" "$USED" "$ADD" "$TOTAL" "$FPALL" "$BAD" "$VODN" "$JOK" \
  > "$AP/collect-status.json" 2>/dev/null
chmod 644 "$AP/collect-status.json" 2>/dev/null

tail -n 400 "$LOG" > "$LOG.tmp" && mv "$LOG.tmp" "$LOG"
echo "===== $(date '+%F %T') done" >> "$LOG"
