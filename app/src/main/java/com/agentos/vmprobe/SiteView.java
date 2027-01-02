package com.agentos.vmprobe;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.SimpleAdapter;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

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

    /* 3.5.111：投屏媒体捕获脚本（注入到顶层页面，并递归遍历同源 iframe）。
       首选 MacPlayer.PlayUrl / player_aaaa / DPlayer / hls.js 实例；同时给 fetch/XHR/Hls.loadSource
       挂钩子，blob:/MSE 时用最近一次网络 m3u8/mp4 兜底；进度取实际 <video> 的 currentTime/duration。 */
    private static final String CAST_HOOK_JS = """
            (function(){
              function mediaExt(u){
                if(!u) return false;
                var s=String(u).split('#')[0].split('?')[0].toLowerCase();
                var ex=['.m3u8','.mpd','.mp4','.m4v','.flv','.mkv','.webm'];
                for(var i=0;i<ex.length;i++){ if(s.length>=ex[i].length && s.lastIndexOf(ex[i])===s.length-ex[i].length) return true; }
                return s.indexOf('/index.m3u8')>=0;
              }
              function isSupportedExt(u){
                if(!u) return false;
                var s=String(u).split('#')[0].split('?')[0].toLowerCase();
                return (s.length>=5 && s.lastIndexOf('.m3u8')===s.length-5) ||
                       (s.length>=4 && s.lastIndexOf('.mpd')===s.length-4) ||
                       (s.length>=4 && s.lastIndexOf('.mp4')===s.length-4) ||
                       (s.length>=4 && s.lastIndexOf('.m4v')===s.length-4) ||
                       (s.length>=4 && s.lastIndexOf('.flv')===s.length-4) ||
                       (s.length>=4 && s.lastIndexOf('.mkv')===s.length-4) ||
                       s.indexOf('/index.m3u8')>=0;
              }
              /* 3.5.127：兼容常见解析源/聚合播放器——把 ?url=/v=/vid= 等参数里的真实媒体地址解出来（最多 3 层） */
              function unwrapMediaUrl(u){
                try{
                  u=String(u||'').trim();
                  if(!u) return '';
                  for(var k=0;k<3;k++){
                    var changed=false;
                    if(/^https?%3a/i.test(u)){ try{ u=decodeURIComponent(u); changed=true; }catch(e){} }
                    var qi=u.indexOf('?');
                    if(qi>=0){
                      var ps=u.slice(qi+1).split('&#38;').join('&').split('&');
                      for(var i=0;i<ps.length;i++){
                        var eq=ps[i].indexOf('='); if(eq<0) continue;
                        var key=''; try{ key=decodeURIComponent(ps[i].slice(0,eq)).toLowerCase(); }catch(e){ key=ps[i].slice(0,eq).toLowerCase(); }
                        if(key!=='url'&&key!=='v'&&key!=='vid'&&key!=='src'&&key!=='playurl'&&key!=='mp4'&&key!=='m3u8'&&key!=='video') continue;
                        var val=ps[i].slice(eq+1);
                        try{ val=decodeURIComponent(val); }catch(e){}
                        if(val.indexOf('//')===0) val=location.protocol+val;
                        if((val.indexOf('http://')===0||val.indexOf('https://')===0)&&val!==u){ u=val; changed=true; break; }
                      }
                    }
                    if(!changed) break;
                  }
                  return u;
                }catch(e){ return ''; }
              }
              function note(w,u){
                try{
                  if(!u || !mediaExt(u)) return;
                  if(u.indexOf('http://')!==0 && u.indexOf('https://')!==0) return;
                  var a=w.__agentosNetMedia=w.__agentosNetMedia||[];
                  if(a.indexOf(u)<0){ a.push(u); if(a.length>30) a.shift(); }
                }catch(e){}
              }
              function ensureHooks(w){
                if(!w) return;
                try{
                  if(w.__agentosCastHooks) return;
                  w.__agentosCastHooks=true;
                  try{
                    var of=w.fetch;
                    if(typeof of==='function' && !of.__agentosWrapped){
                      var nf=function(input){
                        try{ note(w, typeof input==='string'?input:(input&&input.url)||''); }catch(e){}
                        return of.apply(this,arguments);
                      };
                      nf.__agentosWrapped=true;
                      try{ w.fetch=nf; }catch(e){}
                    }
                  }catch(e){}
                  try{
                    var XP=w.XMLHttpRequest && w.XMLHttpRequest.prototype;
                    if(XP && typeof XP.open==='function' && !XP.__agentosOpenWrapped){
                      var oo=XP.open;
                      XP.open=function(m,u){ try{ note(w,u); }catch(e){} return oo.apply(this,arguments); };
                      XP.__agentosOpenWrapped=true;
                    }
                  }catch(e){}
                  try{
                    var H=w.Hls;
                    if(typeof H==='function' && !H.__agentosHlsWrapped){
                      try{
                        var HP=H.prototype;
                        if(HP && typeof HP.loadSource==='function' && !HP.__agentosLoadWrapped){
                          var ol=HP.loadSource;
                          HP.loadSource=function(src){
                            try{ if(src){ w.__agentosHlsUrl=String(src); note(w,String(src)); } }catch(e){}
                            return ol.apply(this,arguments);
                          };
                          HP.__agentosLoadWrapped=true;
                        }
                      }catch(e){}
                      var P=new Proxy(H,{
                        construct:function(target,args){
                          var inst=Reflect.construct(target,args,target);
                          try{
                            var arr=w.__agentosHls=w.__agentosHls||[];
                            arr.push(inst); if(arr.length>8) arr.shift();
                            if(inst && typeof inst.on==='function'){
                              try{
                                inst.on(H.Events && H.Events.MANIFEST_PARSED, function(){
                                  try{ if(inst.url){ w.__agentosHlsUrl=String(inst.url); note(w,String(inst.url)); } }catch(e){}
                                });
                              }catch(e){}
                            }
                          }catch(e){}
                          return inst;
                        },
                        get:function(target,prop){
                          var v=target[prop];
                          if(typeof v==='function') return v.bind(target);
                          return v;
                        }
                      });
                      try{ P.__agentosHlsWrapped=true; }catch(e){}
                      try{ w.Hls=P; }catch(e){}
                    }
                  }catch(e){}
                }catch(e){}
              }
              function walk(w,cb,depth){
                if(!w || depth>6) return;
                try{ cb(w); }catch(e){}
                var n=0;
                try{ n=w.frames?w.frames.length:0; }catch(e){ n=0; }
                for(var i=0;i<n;i++){
                  try{ walk(w.frames[i],cb,depth+1); }catch(e){}
                }
              }
              function scanMedia(){
                var out={url:'',source:'',title:'',pageUrl:'',currentMs:0,durationMs:0,paused:true,subtitleUrl:'',parserUrl:'',candidates:[]};
                var cands=[]; var progressScore=-1;
                function add(u,src,pri){
                  try{
                    u=String(u||'').trim();
                    if(!u) return;
                    if(u.indexOf('//')===0) u=location.protocol+u;
                    if(u.indexOf('http://')!==0 && u.indexOf('https://')!==0 && u.indexOf('blob:')!==0) return;
                    for(var i=0;i<cands.length;i++){ if(cands[i].url===u) return; }
                    cands.push({url:u,source:src,pri:pri||1});
                  }catch(e){}
                }
                function addSmart(u,src,pri,isParser){
                  try{
                    u=String(u||'').trim();
                    if(!u) return;
                    if((u.indexOf('http://')===0||u.indexOf('https://')===0) && !mediaExt(u) && isParser && !out.parserUrl) out.parserUrl=u;
                    add(u,src,pri);
                    var x=unwrapMediaUrl(u);
                    if(x && x!==u){
                      if(mediaExt(x)) add(x,src+'.parsed',(pri||1)+2);
                      else if(x.indexOf('http://')===0||x.indexOf('https://')===0){
                        add(x,src+'.parsed',(pri||1)-1);
                        if(!out.parserUrl) out.parserUrl=x;
                      }
                    }
                  }catch(e){}
                }
                function useVideo(v,srcName,pri,d,prefix){
                  try{
                    var src=v.currentSrc||v.src||'';
                    if(src){
                      if(src.indexOf('blob:')===0 || src.indexOf('data:')===0) add(src,'video.blob',1);
                      else addSmart(src,srcName,pri,false);
                    }
                    try{
                      var ss=v.querySelectorAll?v.querySelectorAll('source'):[];
                      for(var si=0;si<ss.length;si++){
                        var su=ss[si].src||ss[si].getAttribute('src')||'';
                        if(su) addSmart(su,'video.source',(pri||1)-1,false);
                      }
                    }catch(e){}
                    var du=Number(v.duration); if(!isFinite(du) || du<0) du=0;
                    var ct=Number(v.currentTime)||0;
                    var rs=Number(v.readyState)||0;
                    var score=rs*10+(v.paused?0:6)+(du>0?4:0);
                    if(score>=progressScore){
                      progressScore=score;
                      out.currentMs=Math.round(ct*1000);
                      out.durationMs=Math.round(du*1000);
                      out.paused=!!v.paused;
                    }
                    try{
                      var tr=v.querySelectorAll?v.querySelectorAll('track'):[];
                      var best=null, bestScore=-1;
                      for(var i=0;i<tr.length;i++){
                        var ts=tr[i].src||tr[i].getAttribute('src')||'';
                        if(!ts) continue;
                        try{
                          var abs=new URL(ts,(d&&d.baseURI)||location.href).href;
                          if(abs.indexOf('blob:')===0 || abs.indexOf('data:')===0) continue;
                          var lab=String(tr[i].label||tr[i].getAttribute('label')||'');
                          var lang=String(tr[i].srclang||tr[i].getAttribute('srclang')||'');
                          var low=(lab+' '+lang).toLowerCase();
                          var sc=1;
                          if(tr[i].default || tr[i].getAttribute('default')!==null) sc+=8;
                          if(low.indexOf('zh')>=0 || low.indexOf('chi')>=0 || low.indexOf('中文')>=0 || low.indexOf('简')>=0 || low.indexOf('繁')>=0) sc+=20;
                          else if(low.indexOf('en')>=0) sc+=3;
                          if(!out.subtitleUrl) sc+=2;
                          if(sc>bestScore){ bestScore=sc; best={url:abs,label:lab,lang:lang}; }
                        }catch(e){}
                      }
                      if(best){
                        out.subtitleUrl=best.url;
                        var fn=best.url.split('?')[0].split('#')[0]; fn=fn.substring(fn.lastIndexOf('/')+1);
                        try{ fn=decodeURIComponent(fn); }catch(e){}
                        out.subtitleName=best.label||fn||'外挂字幕';
                        out.subtitleLang=best.lang||'zh-CN';
                        var ex=fn.toLowerCase(); out.subtitleMime=(ex.indexOf('.vtt')>=0?'text/vtt':(ex.indexOf('.ass')>=0||ex.indexOf('.ssa')>=0?'text/x-ssa':'application/x-subrip'));
                      }
                    }catch(e){}
                  }catch(e){}
                }
                function visit(w,depth){
                  if(!w || depth>6) return;
                  var d=null; try{ d=w.document; }catch(e){ d=null; }
                  try{
                    var mp=w.MacPlayer;
                    if(mp){
                      if(mp.PlayUrl) addSmart(mp.PlayUrl,'MacPlayer.PlayUrl',10,true);
                      if(mp.Name) out.title=String(mp.Name);
                    }
                  }catch(e){}
                  try{
                    var pa=w.player_aaaa;
                    if(pa){
                      var u=pa.url?String(pa.url):'';
                      try{
                        if(String(pa.encrypt)==='1') u=unescape(u);
                        else if(String(pa.encrypt)==='2' && typeof base64decode==='function') u=unescape(base64decode(u));
                      }catch(e){}
                      if(u) addSmart(u,'player_aaaa.url',9,true);
                      try{
                        var vd=pa.vod_data||{};
                        if(vd.vod_name) out.title=String(vd.vod_name);
                      }catch(e){}
                    }
                  }catch(e){}
                  try{
                    if(w.__agentosMediaUrl) add(w.__agentosMediaUrl,'page.__agentosMediaUrl',11);
                    if(typeof w.__agentosGetMedia==='function'){
                      var gm=w.__agentosGetMedia();
                      if(gm){
                        if(gm.url) add(gm.url,'page.__agentosGetMedia.url',11);
                        if(gm.mediaUrl) add(gm.mediaUrl,'page.__agentosMediaUrl',11);
                        if(gm.hlsUrl) add(gm.hlsUrl,'page.__agentosHlsUrl',10);
                        if(progressScore<0 && ((Number(gm.currentTime)||0)>0 || (Number(gm.duration)||0)>0)){
                          out.currentMs=Math.round((Number(gm.currentTime)||0)*1000);
                          out.durationMs=Math.round((Number(gm.duration)||0)*1000);
                          out.paused=!!gm.paused;
                        }
                      }
                    }
                  }catch(e){}
                  try{
                    var dp=w.__agentosDp||w.dp||w.dplayer;
                    if(dp){
                      if(dp.options && dp.options.video && dp.options.video.url) addSmart(dp.options.video.url,'DPlayer.options.video.url',8,false);
                      if(dp.video) useVideo(dp.video,'DPlayer.video',5,d,'dp');
                    }
                  }catch(e){}
                  try{
                    var art=w.art||w.artplayer;
                    if(art){
                      if(typeof art.url==='string') addSmart(art.url,'artplayer.url',8,false);
                      if(art.option && typeof art.option.url==='string') addSmart(art.option.url,'artplayer.option.url',8,false);
                      if(art.video) useVideo(art.video,'ArtPlayer.video',5,d,'art');
                    }
                  }catch(e){}
                  try{
                    var vj=w.videojs;
                    if(typeof vj==='function'){
                      var vps=[];
                      try{ if(typeof vj.getPlayers==='function') vps=vj.getPlayers()||[]; }catch(e){}
                      for(var vpi=0;vpi<vps.length;vpi++){
                        try{
                          var vv=vps[vpi]; var vu=(vv.currentSrc&&vv.currentSrc())||(vv.src&&vv.src())||'';
                          if(vu) addSmart(vu,'videojs.currentSrc',6,false);
                        }catch(e){}
                      }
                      if(!vps.length && typeof vj.currentSrc==='function'){
                        var vu2=vj.currentSrc()||''; if(vu2) addSmart(vu2,'videojs.currentSrc',6,false);
                      }
                    }
                  }catch(e){}
                  try{ if(w.plyr && w.plyr.media) useVideo(w.plyr.media,'plyr.media',5,d,'plyr'); }catch(e){}
                  try{
                    var pls=w.__agentosPlayers||[];
                    for(var pli=0;pli<pls.length;pli++){
                      try{
                        var pl=pls[pli]; var plu=(pl.currentSrc&&pl.currentSrc())||pl.url||pl.src||'';
                        if(typeof plu==='string' && plu) addSmart(plu,'page.players',6,false);
                      }catch(e){}
                    }
                  }catch(e){}
                  try{
                    var hs=w.__agentosHls||w.hlsInstances||[];
                    for(var hi=0;hi<hs.length;hi++){
                      try{
                        var h=hs[hi];
                        if(h){
                          if(h.url) add(h.url,'hlsInstances.url',7);
                          if(h.__agentosUrl) add(h.__agentosUrl,'hlsInstances.loadSource',7);
                        }
                      }catch(e){}
                    }
                    if(w.__agentosHlsUrl) add(w.__agentosHlsUrl,'Hls.loadSource',6);
                  }catch(e){}
                  try{
                    var nm=w.__agentosNetMedia||[];
                    for(var ni=nm.length-1;ni>=0;ni--) add(nm[ni],'network',4);
                  }catch(e){}
                  if(d){
                    try{
                      var vs=d.querySelectorAll('video');
                      for(var vi=0;vi<vs.length;vi++) useVideo(vs[vi],'video.currentSrc',5,d,'dom');
                    }catch(e){}
                    try{
                      var ms=d.querySelectorAll('meta[property="og:video"],meta[property="og:video:url"],meta[property="og:video:secure_url"],meta[itemprop="contentUrl"]');
                      for(var mi=0;mi<ms.length;mi++){
                        var mc=ms[mi].getAttribute('content')||'';
                        if(mc) addSmart(mc,'meta.video',4,false);
                      }
                    }catch(e){}
                    try{
                      for(var fi=0;fi<w.frames.length;fi++) visit(w.frames[fi],depth+1);
                    }catch(e){}
                  }
                }
                visit(window,0);
                var supported=[]; var other=[];
                for(var i=0;i<cands.length;i++){
                  var c=cands[i];
                  if((c.url.indexOf('http://')===0 || c.url.indexOf('https://')===0) && isSupportedExt(c.url)) supported.push(c);
                  else other.push(c);
                }
                supported.sort(function(a,b){return b.pri-a.pri;});
                other.sort(function(a,b){return b.pri-a.pri;});
                var all=supported.concat(other);
                out.candidates=all.slice(0,16);
                if(supported.length){ out.url=supported[0].url; out.source=supported[0].source; }
                else if(all.length){ out.url=all[0].url; out.source=all[0].source; }
                try{ out.pageUrl=location.href; }catch(e){}
                if(!out.title){ try{ out.title=document.title||''; }catch(e){} }
                return out;
              }
              window.__agentosScanMedia=scanMedia;
              window.__agentosInstallCastHooks=function(){ try{ walk(window,ensureHooks,0); }catch(e){} };
              try{
                walk(window,ensureHooks,0);
                if(!window.__agentosCastHookTimer){
                  window.__agentosCastHookTimer=setInterval(function(){
                    try{ walk(window,ensureHooks,0); }catch(e){}
                  },400);
                }
                if(!window.__agentosCastMsgBound){
                  window.__agentosCastMsgBound=true;
                  window.addEventListener('message',function(e){
                    try{
                      var d=e && e.data;
                      if(!d || d.source!=='mac-player') return;
                      var payload=JSON.stringify({type:String(d.type||''),nid:String(d.nid||''),reason:String(d.reason||''),autoNext:!!d.autoNext});
                      if(window.agentosUi && window.agentosUi.onPlayerMessage) window.agentosUi.onPlayerMessage(payload);
                    }catch(_e){}
                  });
                }
              }catch(e){}
              return 'ok';
            })();
            """;

    private static final String CAPTURE_AND_HOOKS_JS = CAST_HOOK_JS
            + "\n;(function(){try{return JSON.stringify(window.__agentosScanMedia?window.__agentosScanMedia():{});}"
            + "catch(e){return JSON.stringify({error:String(e)});}})()";

    /* 3.5.127：页面级「下一集」兜底探测——没有 __agentosGoNext 的播放器/遇到 DASH 等 notdirect 时，
       从 maccms 的 link_next / link_next 拼接、DOM 的「下一集」链接或可点击按钮中找下一集入口。 */
    private static final String GENERIC_NEXT_PROBE_JS = """
            (function(){try{
              function abs(u){
                try{var a=document.createElement('a');a.href=String(u||'');return a.href;}catch(e){return '';}
              }
              var next='';
              function fromState(w){
                try{
                  var pa=w.player_aaaa||{}; var mp=w.MacPlayer||{};
                  var l=mp.PlayLinkNext||pa.link_next||'';
                  if(l && !next) next=String(l);
                }catch(e){}
              }
              function walkW(w,d){
                if(!w||d>6||next) return;
                fromState(w);
                try{for(var i=0;i<w.frames.length;i++){walkW(w.frames[i],d+1);if(next)return;}}catch(e){}
              }
              walkW(window,0);
              try{
                if(!next){
                  var m=location.pathname.match(/play\\/id\\/([0-9]+)\\/sid\\/([0-9]+)\\/nid\\/([0-9]+)/);
                  if(m) next='/index.php/vod/play/id/'+m[1]+'/sid/'+m[2]+'/nid/'+(parseInt(m[3],10)+1)+'.html';
                }
              }catch(e){}
              var curNid=0;
              try{
                var mm=location.pathname.match(/nid\\/([0-9]+)/);
                if(mm) curNid=parseInt(mm[1],10);
                if(!curNid){ var pa2=window.player_aaaa||{}; curNid=parseInt(pa2.nid||0,10); }
              }catch(e){}
              var nextTextRe=/(下一集|下集|下一话|下一期|播放下一|next[ ]*ep|next)/i;
              var all=document.querySelectorAll('a[href],button,[role="button"],[onclick]');
              var clickEl=null;
              for(var i=0;i<all.length;i++){
                var el=all[i];
                var tx=(el.innerText||el.textContent||el.getAttribute('aria-label')||el.getAttribute('title')||'').trim();
                var href=el.getAttribute('href')||'';
                var cls=String(el.className||'');
                var dis=!!el.disabled || /disabled|is-disabled/.test(cls);
                if(dis) continue;
                var isNext=nextTextRe.test(tx)||/(^|[ _-])next([ _-]|$)/i.test(cls)||(el.getAttribute('rel')||'').toLowerCase()==='next';
                if(!isNext) continue;
                if(!next && href && href!=='#' && !/^javascript:/i.test(href) && !/^mailto:/i.test(href)){
                  next=abs(href); break;
                }
                if(!clickEl) clickEl=el;
              }
              if(!next && curNid>0){
                var ls=document.querySelectorAll('a[href]');
                for(var j=0;j<ls.length;j++){
                  var h=ls[j].getAttribute('href')||'';
                  var nn=h.match(/nid\\/([0-9]+)/);
                  if(nn && parseInt(nn[1],10)===curNid+1){ next=abs(h); break; }
                }
              }
              if(next){
                next=abs(next);
                if(next && next!==location.href) return JSON.stringify({ok:true,mode:'nav',nextUrl:next});
              }
              if(clickEl){
                var label=(clickEl.innerText||clickEl.textContent||'').trim().slice(0,20);
                try{ clickEl.click(); return JSON.stringify({ok:true,mode:'click',label:label}); }
                catch(e){ return JSON.stringify({ok:false,error:'click:'+String(e)}); }
              }
              return JSON.stringify({ok:false,error:'nonext'});
            }catch(e){return JSON.stringify({ok:false,error:String(e)});}})()
            """;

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
    /** 3.5.121：maccms 站点（8091 HTTP / 8444 HTTPS）会员入口自愈开关与注入脚本 */
    private boolean maccmsPage;
    private String maccmsGuardJs;
    private boolean maccmsHealing;
    /** 3.4.72：本机自签证书的 DER-SHA256（site.crt / ca.crt 都收），用来放行 https 门户 */
    private java.util.Set<String> trustFp;

    // ---------------- 3.5.114：DLNA 投屏 UI（会话由 CastService 前台服务持有） ----------------
    private final Handler castUi = new Handler(Looper.getMainLooper());

    private TextView castBtn;
    private LinearLayout castPanel;
    private TextView castStatusTv;
    private TextView castTimeTv;
    private TextView castPauseBtn;
    private TextView castMuteBtn;
    private TextView castNextBtn;
    private SeekBar castSeek;
    private android.widget.CheckBox castAutoNextCb;
    // 3.5.116：自然播完自动连播下一集
    private boolean castAutoNextActive;
    private boolean castPageHasNext;
    private boolean castAutoNextInFlight;
    private int castAutoNextReqGen;
    // 3.5.127：非标准播放器 / DASH 等无法走 __agentosGoNext 时的页面级兜底
    private boolean castAutoNextFallbackTried;
    private boolean castAutoNextNavPending;
    private String castAutoNextNavUrl = "";
    private boolean castManualNextWaiting;
    private long castNextQueryAt;
    private Runnable castAutoNextTimeoutRunnable;
    private Runnable castManualNextTimeoutRunnable;

    private AlertDialog deviceDialog;
    private TextView deviceStatusTv;
    private SimpleAdapter deviceAdapter;
    private final List<Map<String, String>> deviceRows = new ArrayList<>();
    private final List<DlnaSender.Device> deviceList = new ArrayList<>();
    private boolean deviceDialogSearching;
    private boolean deviceDialogSwitchMode;
    private DlnaSender.Device lastSeenDevice;
    private int discoverySeq;

    /** 本地 UI 镜像（真实会话状态在 CastService 中） */
    private volatile boolean casting;
    private DlnaSender.MediaInfo pendingMedia;
    private String castSourceUrl = "";
    private String castPageUrl = "";
    private String castDeviceName = "";
    private String castDeviceIp = "";
    private String castTitle = "";
    private int castProxyPort;
    private String castSessionId = "";
    private long castPosMs;
    private long castDurMs;
    private String castState = "";
    private boolean castSeeking;
    private boolean castMuted;
    private String castEventsHint = "";
    private String castLastError = "";
    private boolean castLeaving;

    private final CastService.Listener castListener = new CastService.Listener() {
        @Override
        public boolean handlesAutoNext() {
            return true;
        }

        @Override
        public void onCastState(CastService.Snapshot s) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (s == null || !s.active) {
                    clearCastLocalUi();
                    return;
                }
                applyCastSnapshot(s);
            });
        }

        @Override
        public void onCastEnded(CastService.EndInfo end) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                handleCastEnded(end);
            });
        }

        @Override
        public void onCastNotice(String message) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (message != null && !message.isEmpty()) toast(CastFailureHintPolicy.toastMessage(message));
            });
        }

        @Override
        public void onAutoNextRequested(int gen) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || castLeaving) return;
                startAutoNextRequest(gen);
            });
        }

        @Override
        public void onNextRequested() {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || castLeaving) return;
                onCastNextClicked("notification");
            });
        }
    };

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
        maccmsPage = isMaccmsUrl(url);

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

        // 3.5.111：maccms 播放页投屏入口
        castBtn = tool("投屏", 12);
        castBtn.setTextColor(Color.parseColor("#7FD1FF"));
        castBtn.setOnClickListener(v -> onCastButton());
        bar.addView(castBtn);

        /* 3.5.121：影视站「修复网站」入口——重新自愈模板/用户组/路由并清 WebView 缓存 */
        if (maccmsPage) {
            TextView fixBtn = tool("修复", 12);
            fixBtn.setTextColor(Color.parseColor("#FFD580"));
            fixBtn.setOnClickListener(v -> repairMaccmsSite());
            bar.addView(fixBtn);
        }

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
        buildCastPanel();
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
        /* 3.5.121：打开影视站前先清 WebView 缓存，并在后台跑一遍幂等自愈；完成后强制重载一次 */
        if (maccmsPage) {
            try { web.clearCache(true); } catch (Throwable ignored) {}
            startMaccmsHealAndReload("siteview-open", false);
        }
        web.loadUrl(url);
    }

    private static boolean isMaccmsUrl(String u) {
        if (u == null) return false;
        return u.contains(":8091") || u.contains(":8444") || u.contains("/maccms");
    }

    /** 会员中心/登录/充值/邀请路由（/index.php/user/*、/user/* 等） */
    private static boolean isMemberPath(Uri u) {
        if (u == null) return false;
        String p = u.getPath();
        if (p == null) p = "";
        p = p.toLowerCase(Locale.ROOT);
        return p.matches("^/(index\\.php/)?(user|vip|pay|invite|recharge)(/.*)?$");
    }

    private String maccmsGuardJs() {
        if (maccmsGuardJs == null) {
            try (java.io.InputStream in = getAssets().open("tpl/maccms-site-guard.js")) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[4096];
                int n;
                while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                maccmsGuardJs = new String(bo.toByteArray(), "UTF-8");
            } catch (Throwable e) {
                maccmsGuardJs = "";
            }
        }
        return maccmsGuardJs;
    }

    private void startMaccmsHealAndReload(String trigger, boolean forceReload) {
        if (!maccmsPage || maccmsHealing) return;
        maccmsHealing = true;
        final boolean reload = forceReload;
        new Thread(() -> {
            MaccmsSiteGuard.Result r = MaccmsSiteGuard.heal(getApplicationContext(), trigger, true);
            runOnUiThread(() -> {
                maccmsHealing = false;
                if (isFinishing() || isDestroyed()) return;
                Log.i("SiteView", "site-guard[" + trigger + "]: " + r.message);
                if (!reload) {
                    try { web.clearCache(true); } catch (Throwable ignored) {}
                    String cur = web.getUrl();
                    if (cur == null || cur.isEmpty() || isMaccmsPageUrl(cur)) {
                        if (isMemberPageUrl(cur)) web.loadUrl(home);
                        else web.reload();
                    }
                }
            });
        }, "site-guard-" + trigger).start();
    }

    private boolean isMaccmsPageUrl(String u) {
        return maccmsPage && u != null && isMaccmsUrl(u);
    }

    private boolean isMemberPageUrl(String u) {
        if (u == null) return false;
        try {
            return isMemberPath(Uri.parse(u));
        } catch (Throwable e) {
            return false;
        }
    }

    private void repairMaccmsSite() {
        if (!maccmsPage) return;
        if (maccmsHealing) {
            toast("正在修复网站，请稍候…");
            return;
        }
        toast("正在修复网站（会员入口/用户组权限/缓存）…");
        maccmsHealing = true;
        new Thread(() -> {
            MaccmsSiteGuard.Result r = MaccmsSiteGuard.heal(getApplicationContext(), "siteview-toolbar", true);
            runOnUiThread(() -> {
                maccmsHealing = false;
                if (isFinishing() || isDestroyed()) return;
                toast(r.message);
                try { web.clearCache(true); } catch (Throwable ignored) {}
                web.loadUrl(home);
            });
        }, "site-guard-toolbar").start();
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
                @JavascriptInterface
                public void setImmersive(final boolean on) {
                    runOnUiThread(() -> applyImmersive(on));
                }

                @JavascriptInterface
                public void onPlayerMessage(final String json) {
                    runOnUiThread(() -> handlePlayerMessage(json));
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
                if (isInternal(u)) {
                    /* 3.5.121：本地站没有账号体系，会员中心/登录/充值/邀请路由一律回首页 */
                    if (maccmsPage && u != null && isMemberPath(u)) {
                        toast("本地站不提供会员/登录页，已回首页");
                        web.loadUrl(home);
                        return true;
                    }
                    return false;
                }
                onBlocked(u);
                return true;
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                errShown = false;
                pb.setVisibility(View.VISIBLE);
                /* 3.5.121：兜底拦截直接落到会员中心/登录页的导航（包括 location.href/重定向） */
                if (maccmsPage && url != null) {
                    try {
                        if (isMemberPath(Uri.parse(url))) {
                            toast("本地站不提供会员/登录页，已回首页");
                            v.stopLoading();
                            v.loadUrl(home);
                            return;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                // 换页了就把全屏态收回来，免得工具栏一直藏着
                applyImmersive(false);
                // 3.5.139：主框架跳转别的页面不再停止投屏；会话由 CastService 前台服务持有，
                // 导航离开只解绑本地 UI，代理/轮询/GENA/通知/历史保持存活。自动连播换源由
                // onPageFinished 捕获新媒体后再切换，未捕获前不动会话。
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
                // 3.5.111：安装媒体捕获钩子（遍历同源 iframe + fetch/XHR/Hls 钩子 + 播放器消息桥）
                try {
                    v.evaluateJavascript(CAST_HOOK_JS, null);
                } catch (Throwable ignored) {
                }
                /* 3.5.121：会员入口/弹窗运行时兜底清除；若缓存旧页仍渲染会员中心则直接回首页 */
                if (maccmsPage) {
                    try {
                        String t = v.getTitle();
                        if (t != null && (t.contains("会员中心") || t.contains("用户登录"))) {
                            if (url != null && isMaccmsUrl(url)) {
                                web.loadUrl(home);
                                return;
                            }
                        }
                        String g = maccmsGuardJs();
                        if (!g.isEmpty()) v.evaluateJavascript(g, null);
                    } catch (Throwable ignored) {
                    }
                }
                // 3.5.127：自动连播兜底已跳到下一集页面，等待页面初始化后轮询捕获新媒体
                if (castAutoNextInFlight && castAutoNextNavPending) {
                    final int navGen = castAutoNextReqGen;
                    castUi.postDelayed(() -> {
                        if (castAutoNextInFlight && castAutoNextNavPending && castAutoNextReqGen == navGen) {
                            pollAutoNextFallbackCapture(navGen, 0);
                        }
                    }, 900);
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
        // 3.5.139：导航离开不再停止投屏；会话由 CastService 前台服务持有，这里只解绑本地 UI 镜像，
        // 不触碰 CastService/代理/通知。本地播放器暂停随页面销毁自然结束。
        clearCastLocalUi();
        if (web == null) return;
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
    protected void onStart() {
        super.onStart();
        attachCastUi();
    }

    @Override
    protected void onStop() {
        // 3.5.116：投屏中允许 Activity 进入后台后继续接收自然播完回调并触发页面自动连播；
        // 监听在 onDestroy 统一移除（addListener 对重复注册是幂等的）。
        super.onStop();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null) setIntent(intent);
        CastService.Snapshot s = CastService.currentSnapshot();
        String target = intent != null && intent.getData() != null ? intent.getData().toString() : "";
        if (s != null && s.active && s.pageUrl != null && !s.pageUrl.isEmpty()) target = s.pageUrl;
        if (web != null && !target.isEmpty() && !target.equals(web.getUrl())) {
            try { web.loadUrl(target); } catch (Throwable ignored) {}
        }
        attachCastUi();
    }

    private void attachCastUi() {
        CastService.addListener(castListener);
        CastService.Snapshot s = CastService.currentSnapshot();
        if (s != null && s.active) {
            applyCastSnapshot(s);
        } else {
            clearCastLocalUi();
        }
        CastService.EndInfo end = CastService.consumePendingEnd();
        if (end != null) handleCastEnded(end);
        int pendingAutoNext = CastService.consumePendingAutoNext();
        if (pendingAutoNext > 0 && (casting || CastService.isCasting())) {
            startAutoNextRequest(pendingAutoNext);
        }
        if (CastService.consumePendingManualNext() && (casting || CastService.isCasting())) {
            onCastNextClicked("notification");
        }
        if (casting || CastService.isCasting()) {
            castUi.postDelayed(() -> maybeRefreshNextAvailability(true), 300);
        }
    }

    private void applyCastSnapshot(CastService.Snapshot s) {
        if (s == null || !s.active) return;
        casting = true;
        castDeviceName = s.deviceName == null ? "" : s.deviceName;
        castDeviceIp = s.deviceIp == null ? "" : s.deviceIp;
        castProxyPort = s.proxyPort;
        castSessionId = s.sessionId == null ? "" : s.sessionId;
        castSourceUrl = s.sourceUrl == null ? "" : s.sourceUrl;
        castPageUrl = s.pageUrl == null ? "" : s.pageUrl;
        castTitle = s.title == null ? "" : s.title;
        castPosMs = Math.max(0, s.posMs);
        castDurMs = Math.max(0, s.durMs);
        castState = s.state == null ? "" : s.state;
        castMuted = s.muted;
        castEventsHint = s.eventsHint == null ? "" : s.eventsHint;
        castLastError = s.lastError == null ? "" : s.lastError;
        castAutoNextActive = s.autoNextActive;
        castPageHasNext = s.hasNext;
        if (castBtn != null) castBtn.setText("投屏中");
        if (castPanel != null) castPanel.setVisibility(View.VISIBLE);
        maybeRefreshNextAvailability(false);
        updateCastPanel();
    }

    private void clearCastLocalUi() {
        casting = false;
        castDeviceName = "";
        castDeviceIp = "";
        castProxyPort = 0;
        castSessionId = "";
        castSourceUrl = "";
        castPageUrl = "";
        castTitle = "";
        castPosMs = 0;
        castDurMs = 0;
        castState = "";
        castSeeking = false;
        castMuted = false;
        castEventsHint = "";
        castLastError = "";
        castAutoNextActive = false;
        castPageHasNext = false;
        castNextQueryAt = 0;
        castAutoNextInFlight = false;
        castAutoNextReqGen = 0;
        castAutoNextFallbackTried = false;
        castAutoNextNavPending = false;
        castAutoNextNavUrl = "";
        castManualNextWaiting = false;
        cancelCastAutoNextTimers();
        if (castPanel != null) castPanel.setVisibility(View.GONE);
        if (castBtn != null) castBtn.setText("投屏");
    }

    private void handleCastEnded(CastService.EndInfo e) {
        if (e == null) return;
        clearCastLocalUi();
        String kind = e.kind == null ? "" : e.kind;
        if ("navigation".equals(kind)) return;
        if (isFinishing() || isDestroyed() || castLeaving) return;
        if ("manual".equals(kind)) {
            resumeLocalAt(e.posMs);
            toast("已停止投屏，回到本地播放");
            return;
        }
        if ("notification".equals(kind)) {
            resumeLocalAt(e.posMs);
            toast(e.reason == null || e.reason.isEmpty() ? "投屏已在通知栏停止，回到本地播放" : e.reason);
            return;
        }
        if ("start_failed".equals(kind)) {
            resumeLocalAt(e.posMs);
            String reason = e.reason == null || e.reason.trim().isEmpty() ? "接收端未响应" : e.reason;
            CastFailureHintPolicy.Hint hint = CastFailureHintPolicy.hintFor(reason);
            showCastDialog("投屏失败 · " + hint.title, "接收端投递失败：" + reason
                    + "\n" + hint.advice
                    + "\n已保持本地播放（进度 " + fmtTime(e.posMs) + "）。");
            return;
        }
        if ("interrupted".equals(kind)) {
            resumeLocalAt(e.posMs);
            String msg = e.reason == null || e.reason.trim().isEmpty() ? "投屏会话异常" : e.reason;
            CastFailureHintPolicy.Hint hint = CastFailureHintPolicy.hintFor(msg);
            showCastDialog("投屏中断 · " + hint.title, msg
                    + "\n" + hint.advice
                    + "\n已自动切回本地播放，保留进度 " + fmtTime(e.posMs) + "。"
                    + "\n可点击首页「投屏已中断」卡片的「切换设备续播」改用其他在线设备。");
            return;
        }
        if ("completed".equals(kind)) {
            resumeLocalAt(e.posMs);
            String msg = e.reason == null || e.reason.trim().isEmpty()
                    ? "播放结束，已停止投屏，回到本地播放" : e.reason;
            toast(msg);
            return;
        }
        if ("page_gone".equals(kind)) {
            resumeLocalAt(e.posMs);
            String msg = e.reason == null || e.reason.trim().isEmpty() ? "已播完，离开播放页未自动连播" : e.reason;
            toast(msg);
            return;
        }
        if ("auto_next_end".equals(kind)) {
            resumeLocalAt(e.posMs);
            String msg = e.reason == null || e.reason.trim().isEmpty()
                    ? "已到最后一集或没有下一集，已停止投屏并回到本地播放" : e.reason;
            Log.i("SiteView", "cast auto-next ended: " + msg);
            toast(msg);
            showCastDialog("投屏已结束", msg + "\n已切回本地播放。");
            return;
        }
        if ("low_battery".equals(kind)) {
            resumeLocalAt(e.posMs);
            String msg = e.reason == null || e.reason.trim().isEmpty()
                    ? "低电量已停止投屏，已回到本地播放" : e.reason;
            Log.i("SiteView", "cast low-battery ended: " + msg);
            toast(msg);
            showCastDialog("低电量已停止投屏", msg + "\n充电或电量恢复后可手动重新投屏。");
        }
    }

    @Override
    protected void onDestroy() {
        // 3.5.114：投屏会话由前台服务持有；只有真正退出页面（finishing）才停止并清理，
        // 系统回收后台 Activity 或返回 App 时改为重新连接当前会话。
        castLeaving = true;
        try {
            // 3.5.139：Activity 销毁/退出页面不再停止投屏；会话由 CastService 前台服务持有。
            // 这里只解绑监听器与本地 UI，代理/轮询/GENA/通知/历史继续存活；页面销毁后自然播完
            // 由 CastService 按「无 UI 附着」分支收尾（离开播放页未自动连播）。
            CastService.removeListener(castListener);
            castUi.removeCallbacksAndMessages(null);
            if (deviceDialog != null) {
                try {
                    deviceDialog.dismiss();
                } catch (Throwable ignored) {
                }
                deviceDialog = null;
            }
        } catch (Throwable ignored) {
        }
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

    // ==================================================================
    // 3.5.111：maccms 播放页投屏（DLNA DMC + 手机局域网媒体代理）
    // ==================================================================

    private void buildCastPanel() {
        castPanel = new LinearLayout(this);
        castPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#EE151A20"));
        bg.setCornerRadius(dp(12));
        castPanel.setBackground(bg);
        castPanel.setPadding(dp(10), dp(8), dp(10), dp(8));
        castPanel.setVisibility(View.GONE);

        castStatusTv = new TextView(this);
        castStatusTv.setTextColor(Color.parseColor("#E6EAF0"));
        castStatusTv.setTextSize(12);
        castStatusTv.setSingleLine(true);
        castStatusTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        castPanel.addView(castStatusTv);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        castTimeTv = new TextView(this);
        castTimeTv.setTextColor(Color.parseColor("#9FB0C0"));
        castTimeTv.setTextSize(11);
        castTimeTv.setPadding(0, 0, dp(6), 0);
        castTimeTv.setText("00:00 / 00:00");
        timeRow.addView(castTimeTv);
        castSeek = new SeekBar(this);
        castSeek.setMax(1000);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        timeRow.addView(castSeek, slp);
        castSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && castDurMs > 0) {
                    castTimeTv.setText(fmtTime(castDurMs * progress / 1000) + " / " + fmtTime(castDurMs));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                castSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                castSeeking = false;
                if (!casting || castDurMs <= 0) {
                    updateCastPanel();
                    return;
                }
                doCastSeek(castDurMs * seekBar.getProgress() / 1000);
            }
        });
        castPanel.addView(timeRow);

        // 3.5.116：播完自动连播下一集（默认开启，持久化 cast_prefs）+ 手动下一集
        LinearLayout optRow = new LinearLayout(this);
        optRow.setOrientation(LinearLayout.HORIZONTAL);
        optRow.setGravity(Gravity.CENTER_VERTICAL);
        castAutoNextCb = new android.widget.CheckBox(this);
        castAutoNextCb.setText("播完自动连播下一集");
        castAutoNextCb.setTextColor(Color.parseColor("#E6EAF0"));
        castAutoNextCb.setTextSize(12);
        castAutoNextCb.setPadding(0, 0, 0, 0);
        castAutoNextCb.setChecked(CastService.isAutoNextEnabled(this));
        castAutoNextCb.setOnCheckedChangeListener((b, checked) -> {
            CastService.setAutoNextEnabled(this, checked);
            Log.i("SiteView", "cast auto-next pref=" + checked);
        });
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        optRow.addView(castAutoNextCb, cbLp);
        castNextBtn = smallBtn("下一集");
        castNextBtn.setOnClickListener(v -> onCastNextClicked());
        optRow.addView(castNextBtn);
        castPanel.addView(optRow);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        castPauseBtn = smallBtn("暂停");
        castPauseBtn.setOnClickListener(v -> onCastPauseClicked());
        btnRow.addView(castPauseBtn);
        TextView stopBtn = smallBtn("停止");
        stopBtn.setOnClickListener(v -> onCastStopClicked());
        btnRow.addView(stopBtn);
        TextView switchDevBtn = smallBtn("换设备");
        switchDevBtn.setOnClickListener(v -> openDeviceDialogForSwitch());
        btnRow.addView(switchDevBtn);
        TextView volDown = smallBtn("音量−");
        volDown.setOnClickListener(v -> adjustCastVolume(-5));
        btnRow.addView(volDown);
        castMuteBtn = smallBtn("静音");
        castMuteBtn.setOnClickListener(v -> toggleCastMute());
        btnRow.addView(castMuteBtn);
        TextView volUp = smallBtn("音量+");
        volUp.setOnClickListener(v -> adjustCastVolume(5));
        btnRow.addView(volUp);
        TextView diagBtn = smallBtn("诊断");
        diagBtn.setOnClickListener(v -> showCastDiagnostic());
        btnRow.addView(diagBtn);
        castPanel.addView(btnRow);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        lp.bottomMargin = dp(8);
        root.addView(castPanel, lp);
    }

    private TextView smallBtn(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(Color.parseColor("#E6EAF0"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#26303A"));
        g.setCornerRadius(dp(8));
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        t.setLayoutParams(lp);
        return t;
    }

    private void onCastButton() {
        if (CastService.isCasting()) {
            CastService.Snapshot s = CastService.currentSnapshot();
            if (s != null && s.active) applyCastSnapshot(s);
            if (castPanel != null) castPanel.setVisibility(View.VISIBLE);
            return;
        }
        if (casting) {
            if (castPanel != null) castPanel.setVisibility(View.VISIBLE);
            return;
        }
        if (web == null) return;
        captureAndPickDevice();
    }

    private void captureAndPickDevice() {
        try {
            web.evaluateJavascript(CAPTURE_AND_HOOKS_JS, raw -> {
                try {
                    JSONObject o = parseJsObject(raw);
                    handleCaptured(o);
                } catch (Throwable e) {
                    Log.w("SiteView", "cast capture parse: " + e.getClass().getSimpleName());
                    showCaptureFailure("读取当前播放信息失败，已保持本地播放。");
                }
            });
        } catch (Throwable e) {
            showCaptureFailure("当前页面不支持投屏捕获，已保持本地播放。");
        }
    }

    private JSONObject parseJsObject(String raw) throws Exception {
        if (raw == null) return new JSONObject();
        String t = raw.trim();
        if (t.isEmpty() || "null".equals(t)) return new JSONObject();
        Object v = new JSONTokener(t).nextValue();
        if (v instanceof String) {
            String s = ((String) v).trim();
            return s.isEmpty() ? new JSONObject() : new JSONObject(s);
        }
        if (v instanceof JSONObject) return (JSONObject) v;
        return new JSONObject(String.valueOf(v));
    }

    private DlnaSender.MediaInfo mediaInfoFrom(JSONObject o) {
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = o.optString("url", "");
        info.source = o.optString("source", "");
        info.title = o.optString("title", "");
        info.pageUrl = o.optString("pageUrl", "");
        info.currentMs = o.optLong("currentMs", 0);
        info.durationMs = o.optLong("durationMs", 0);
        info.paused = o.optBoolean("paused", true);
        info.subtitleUrl = o.optString("subtitleUrl", "");
        info.subtitleName = o.optString("subtitleName", "");
        info.subtitleMime = o.optString("subtitleMime", "");
        String subLang = o.optString("subtitleLang", "");
        if (subLang != null && !subLang.trim().isEmpty()) info.subtitleLang = subLang.trim();
        JSONArray arr = o.optJSONArray("candidates");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                try {
                    JSONObject c = arr.optJSONObject(i);
                    if (c == null) continue;
                    String u = c.optString("url", "");
                    if (!u.isEmpty()) info.candidates.add(u);
                } catch (Throwable ignored) {
                }
            }
        }
        return info;
    }

    private void handleCaptured(JSONObject o) {
        String parseErr = o.optString("error", "");
        if (!parseErr.isEmpty()) {
            showCaptureFailure("读取当前播放信息失败，已保持本地播放。");
            return;
        }
        DlnaSender.MediaInfo info = mediaInfoFrom(o);
        String pickedUrl = "";
        String pickedSrc = "";
        String pickedKind = "";
        // 1) 优先候选里第一个 http(s) 且格式受支持的地址（JS 已排序，这里再兜底校验一次）
        for (String u : info.candidates) {
            if (!isHttpMedia(u)) continue;
            String k = CastMediaProxy.kindForUrl(u);
            if (!k.isEmpty()) {
                pickedUrl = u;
                pickedKind = k;
                pickedSrc = info.source;
                break;
            }
        }
        // 2) 再检查主 url
        if (pickedUrl.isEmpty() && isHttpMedia(info.url)) {
            String k = CastMediaProxy.kindForUrl(info.url);
            if (!k.isEmpty()) {
                pickedUrl = info.url;
                pickedKind = k;
                pickedSrc = info.source;
            }
        }
        if (pickedUrl.isEmpty()) {
            showCaptureFailure(captureFailureMessage(o, info));
            return;
        }
        info.url = pickedUrl;
        info.kind = pickedKind;
        info.source = pickedSrc;
        if (info.title == null || info.title.trim().isEmpty()) {
            try {
                info.title = String.valueOf(title.getText());
            } catch (Throwable ignored) {
                info.title = "AgentOS 投屏";
            }
        }
        // 先试一次局域网地址，避免设备都搜完了才发现无法投屏
        String lanIp = DlnaSender.pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) {
            showCaptureFailure("未找到手机局域网地址，请先连接 Wi-Fi 后再试。");
            return;
        }
        pendingMedia = info;
        deviceDialogSwitchMode = false;
        // 3.5.133：DASH（.mpd）经手机代理重写 MPD 后投递；DASH/字幕/GIF 需接收端 1.0.6+。
        if ("flv".equals(pickedKind) || "mkv".equals(pickedKind) || "dash".equals(pickedKind)) {
            final String fmt = "dash".equals(pickedKind) ? "DASH" : pickedKind.toUpperCase(Locale.US);
            final String receiverNote;
            final String fmtNote;
            if ("dash".equals(pickedKind)) {
                receiverNote = "• DASH / 中文字幕 / GIF 动图需 AgentOS 投屏接收端 1.0.6+；旧版接收端可能无法播放 DASH、字幕不显示或 GIF 只显示首帧\n";
                fmtNote = "• 通用电视/盒子对 DASH 支持不一；如无法播放请改用 HLS/MP4 片源或本地播放\n";
            } else if ("mkv".equals(pickedKind)) {
                receiverNote = "• MKV 建议 AgentOS 投屏接收端 1.0.6+；旧版对部分非标准封装 MKV 可能解析失败\n";
                fmtNote = "• 通用电视/盒子可能不支持 MKV，如无法播放请改用 HLS/MP4 片源或本地播放\n";
            } else {
                receiverNote = "• FLV 建议 AgentOS 投屏接收端 1.0.6+；旧版兼容性可能不完整\n";
                fmtNote = "• 通用电视/盒子可能不支持 FLV，如无法播放请改用 HLS/MP4 片源或本地播放\n";
            }
            new AlertDialog.Builder(this)
                    .setTitle(fmt + " 投屏兼容性提示")
                    .setMessage("当前片源为 " + fmt + " 直链，将经手机代理"
                            + ("dash".equals(pickedKind) ? "重写 MPD 与分片地址后" : "原样") + "投递给接收端。\n\n"
                            + receiverNote
                            + fmtNote
                            + "\n本地播放不受影响，是否继续选择投屏设备？")
                    .setPositiveButton("继续选择设备", (d, w) -> openDeviceDialog())
                    .setNegativeButton("取消", (d, w) -> pendingMedia = null)
                    .show();
        } else {
            openDeviceDialog();
        }
    }

    private boolean isHttpMedia(String u) {
        if (u == null) return false;
        String low = u.toLowerCase(Locale.US);
        return low.startsWith("http://") || low.startsWith("https://");
    }

    /** 3.5.127：无法捕获媒体地址时给出可操作的中文提示（区分解析源、blob/MSE、不支持的扩展与未播放） */
    private String captureFailureMessage(JSONObject o, DlnaSender.MediaInfo info) {
        String rawUrl = info == null || info.url == null ? "" : info.url.trim();
        String parser = o == null ? "" : o.optString("parserUrl", "").trim();
        String low = rawUrl.toLowerCase(Locale.US);
        if (low.startsWith("blob:") || low.startsWith("data:")) {
            return "当前播放器使用 blob:/MSE 播放，未能从网络请求中捕获原始媒体地址。\n"
                    + "建议：先让页面缓冲几秒，或切换清晰度/线路后再点「投屏」；仍不行请改用 HLS(m3u8)/MP4 直链线路。";
        }
        if (!parser.isEmpty()) {
            String shortUrl = parser.length() > 72 ? parser.substring(0, 72) + "…" : parser;
            return "检测到解析/跳转地址（" + shortUrl + "），尚未解析出可直接投屏的媒体流。\n"
                    + "建议：等待页面解析完成并开始播放几秒后重试，或在页面切换其他播放线路（优先 HLS m3u8 / MP4 直链）。";
        }
        if (!rawUrl.isEmpty()) {
            String ext = "";
            try {
                String p = low;
                int q = p.indexOf('?'); if (q >= 0) p = p.substring(0, q);
                int h = p.indexOf('#'); if (h >= 0) p = p.substring(0, h);
                int dot = p.lastIndexOf('.');
                if (dot >= 0 && dot < p.length() - 1) ext = p.substring(dot + 1).toUpperCase(Locale.US);
            } catch (Throwable ignored) {
            }
            return "已捕获到片源地址，但格式暂不支持投屏" + (ext.isEmpty() ? "" : "（" + ext + "）") + "。\n"
                    + "当前支持 HLS(m3u8) / DASH(mpd) / MP4 / FLV / MKV；请切换其他播放线路或使用本地播放。";
        }
        return "未在当前页面检测到正在播放的视频。\n"
                + "建议：先点击播放并等待 2~3 秒后再点「投屏」；若使用第三方解析源，请等解析完成或切换线路后重试。";
    }

    private void showCaptureFailure(String msg) {
        if (isFinishing() || castLeaving) return;
        Log.i("SiteView", "cast capture rejected: " + msg);
        new AlertDialog.Builder(this)
                .setTitle("无法投屏")
                .setMessage(msg + "\n\n本地播放不受影响，继续使用当前播放器。")
                .setPositiveButton("继续本地播放", null)
                .show();
    }

    private void showCastDialog(String titleText, String msg) {
        if (isFinishing() || castLeaving) return;
        new AlertDialog.Builder(this)
                .setTitle(titleText)
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }

    // ---------------- 设备选择弹层（3.5.113：记住上次 DMR / 置顶默认 / 重新搜索 / 切换设备） ----------------

    private static final String CAST_PREF = "cast_prefs";

    private android.content.SharedPreferences castPrefs() {
        return getSharedPreferences(CAST_PREF, MODE_PRIVATE);
    }

    private boolean hasLastDevicePref() {
        android.content.SharedPreferences sp = castPrefs();
        return !CastManualStore.lastKey(this).isEmpty()
                || !sp.getString("lastUdn", "").isEmpty()
                || !sp.getString("lastIp", "").isEmpty()
                || !sp.getString("lastName", "").isEmpty();
    }

    private String lastDeviceLabel() {
        DlnaSender.Device ld = CastManualStore.lastDevice(this);
        if (ld != null) {
            String label = CastManualStore.viewLabel(this, ld);
            String addr = CastManualStore.deviceAddressText(ld);
            if (!addr.isEmpty()) return label + "（" + addr + "）";
            if (!label.isEmpty()) return label;
        }
        android.content.SharedPreferences sp = castPrefs();
        String name = sp.getString("lastName", "");
        String ip = sp.getString("lastIp", "");
        if (name.isEmpty()) name = "上次设备";
        return ip.isEmpty() ? name : name + "（" + ip + "）";
    }

    private void saveLastDevice(DlnaSender.Device d) {
        if (d == null) return;
        try {
            castPrefs().edit()
                    .putString("lastUdn", d.udn == null ? "" : d.udn)
                    .putString("lastIp", d.ip == null ? "" : d.ip)
                    .putString("lastName", d.displayName())
                    .putLong("lastAt", System.currentTimeMillis())
                    .apply();
            CastManualStore.rememberLastDevice(this, d);
        } catch (Throwable ignored) {
        }
    }

    private DlnaSender.Device matchLastDevice(List<DlnaSender.Device> devices) {
        if (devices == null || devices.isEmpty()) return null;
        // 3.5.126：优先使用 CastManualStore 中记录的 lastUsed 标记
        for (DlnaSender.Device d : devices) {
            if (d != null && d.lastUsed) return d;
        }
        android.content.SharedPreferences sp = castPrefs();
        String key = CastManualStore.lastKey(this);
        if (key.isEmpty()) key = sp.getString("lastUdn", "");
        String ip = sp.getString("lastIp", "");
        String name = sp.getString("lastName", "");
        if (!key.isEmpty()) {
            for (DlnaSender.Device d : devices) {
                if (d == null) continue;
                if (key.equalsIgnoreCase(d.udn)
                        || (d.location != null && key.equals(d.location))
                        || (d.avControlUrl != null && key.equals(d.avControlUrl))) return d;
            }
        }
        if (!ip.isEmpty()) {
            for (DlnaSender.Device d : devices) {
                if (d != null && ip.equals(d.ip)
                        && (name.isEmpty() || name.equals(d.displayName()))) return d;
            }
        }
        return null;
    }

    private boolean sameDevice(DlnaSender.Device a, DlnaSender.Device b) {
        if (a == null || b == null) return false;
        if (a.udn != null && !a.udn.isEmpty() && b.udn != null && !b.udn.isEmpty()) {
            return a.udn.equalsIgnoreCase(b.udn);
        }
        return a.ip != null && a.ip.equals(b.ip) && a.displayName().equals(b.displayName());
    }

    private void updateDeviceActionButton() {
        if (deviceDialog == null || !deviceDialog.isShowing()) return;
        try {
            android.widget.Button pb = deviceDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (pb == null) return;
            if (!hasLastDevicePref()) {
                pb.setVisibility(View.GONE);
                return;
            }
            pb.setVisibility(View.VISIBLE);
            if (lastSeenDevice != null) {
                boolean online = lastSeenDevice.online;
                pb.setEnabled(online);
                if (online) {
                    pb.setText(deviceDialogSwitchMode ? "切到上次设备" : "投上次设备");
                } else {
                    pb.setText("上次设备离线");
                }
            } else {
                pb.setEnabled(false);
                pb.setText(deviceDialogSearching ? "投上次设备" : "上次设备离线");
            }
        } catch (Throwable ignored) {
        }
    }

    private void openDeviceDialog() {
        if (isFinishing()) return;
        try {
            if (deviceDialog != null && deviceDialog.isShowing()) deviceDialog.dismiss();
        } catch (Throwable ignored) {
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        box.setPadding(pad, dp(8), pad, 0);

        deviceStatusTv = new TextView(this);
        deviceStatusTv.setTextColor(Color.parseColor("#B8C2CC"));
        deviceStatusTv.setTextSize(12);
        deviceStatusTv.setPadding(0, 0, 0, dp(8));
        box.addView(deviceStatusTv);

        ListView list = new ListView(this);
        deviceRows.clear();
        deviceAdapter = new SimpleAdapter(this, deviceRows,
                android.R.layout.simple_list_item_2,
                new String[]{"name", "ip"},
                new int[]{android.R.id.text1, android.R.id.text2});
        list.setAdapter(deviceAdapter);
        list.setOnItemClickListener((AdapterView<?> parent, View view, int position, long id) -> {
            if (position < deviceList.size()) {
                DlnaSender.Device d = deviceList.get(position);
                if (d != null && !d.online) {
                    toast("该设备当前离线，请检查设备电源/网络后点「检测连通性」重试");
                    return;
                }
                boolean switchMode = deviceDialogSwitchMode;
                try {
                    if (deviceDialog != null) deviceDialog.dismiss();
                } catch (Throwable ignored) {
                }
                if (switchMode) switchCastingTo(d);
                else startCasting(d);
            } else if (!deviceDialogSearching) {
                refreshDiscovery();
            }
        });
        list.setOnItemLongClickListener((AdapterView<?> parent, View view, int position, long id) -> {
            if (position >= 0 && position < deviceList.size()) {
                DlnaSender.Device d = deviceList.get(position);
                if (d != null) {
                    toggleFavoriteDevice(d);
                    return true;
                }
            }
            return false;
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        box.addView(list, llp);

        // 3.5.126：手动添加 / 设备别名 / 编辑手动设备 / 删除 / 连通性检测
        LinearLayout manualActions = new LinearLayout(this);
        manualActions.setOrientation(LinearLayout.VERTICAL);
        manualActions.setPadding(0, dp(6), 0, dp(2));
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        Button addManualBtn = new Button(this);
        addManualBtn.setText("＋ 手动添加");
        addManualBtn.setAllCaps(false);
        addManualBtn.setTextSize(12);
        addManualBtn.setOnClickListener(v -> showAddManualDialog());
        Button renameBtn = new Button(this);
        renameBtn.setText("设置别名");
        renameBtn.setAllCaps(false);
        renameBtn.setTextSize(12);
        renameBtn.setOnClickListener(v -> showRenameDeviceDialog());
        Button editManualBtn = new Button(this);
        editManualBtn.setText("编辑手动设备");
        editManualBtn.setAllCaps(false);
        editManualBtn.setTextSize(12);
        editManualBtn.setOnClickListener(v -> showEditManualDialog());
        Button delManualBtn = new Button(this);
        delManualBtn.setText("删除手动设备");
        delManualBtn.setAllCaps(false);
        delManualBtn.setTextSize(12);
        delManualBtn.setOnClickListener(v -> showDeleteManualDialog());
        Button probeBtn = new Button(this);
        probeBtn.setText("检测连通性");
        probeBtn.setAllCaps(false);
        probeBtn.setTextSize(12);
        probeBtn.setOnClickListener(v -> refreshDiscovery(true));
        Button historyBtn = new Button(this);
        historyBtn.setText("最近投屏");
        historyBtn.setAllCaps(false);
        historyBtn.setTextSize(12);
        historyBtn.setOnClickListener(v -> showCastHistoryDialog());
        Button favBtn = new Button(this);
        favBtn.setText("★ 收藏/取消");
        favBtn.setAllCaps(false);
        favBtn.setTextSize(12);
        favBtn.setOnClickListener(v -> showFavoriteDeviceDialog());
        row1.addView(addManualBtn, blp);
        row1.addView(renameBtn, blp);
        row1.addView(editManualBtn, blp);
        row2.addView(delManualBtn, blp);
        row2.addView(probeBtn, blp);
        row2.addView(historyBtn, blp);
        row3.addView(favBtn, blp);
        manualActions.addView(row1);
        manualActions.addView(row2);
        manualActions.addView(row3);
        box.addView(manualActions);

        deviceDialog = new AlertDialog.Builder(this)
                .setTitle(deviceDialogSwitchMode ? "切换投屏设备" : "选择投屏设备")
                .setView(box)
                .setNegativeButton("取消", null)
                .setNeutralButton("重新搜索", null)
                .setPositiveButton("投上次设备", null)
                .create();
        deviceDialog.setOnShowListener(dlg -> {
            try {
                android.widget.Button nb = deviceDialog.getButton(AlertDialog.BUTTON_NEUTRAL);
                if (nb != null) nb.setOnClickListener(v -> refreshDiscovery());
                android.widget.Button pb = deviceDialog.getButton(AlertDialog.BUTTON_POSITIVE);
                if (pb != null) {
                    pb.setOnClickListener(v -> {
                        DlnaSender.Device d = lastSeenDevice;
                        if (d == null) return;
                        if (!d.online) {
                            toast("上次设备当前离线，请检查设备或点「检测连通性」重试");
                            return;
                        }
                        boolean switchMode = deviceDialogSwitchMode;
                        try {
                            deviceDialog.dismiss();
                        } catch (Throwable ignored) {
                        }
                        if (switchMode) switchCastingTo(d);
                        else startCasting(d);
                    });
                }
            } catch (Throwable ignored) {
            }
            updateDeviceActionButton();
        });
        deviceDialog.setOnDismissListener(dlg -> {
            discoverySeq++;
            deviceDialog = null;
            deviceDialogSwitchMode = false;
            lastSeenDevice = null;
        });
        deviceDialog.show();
        refreshDiscovery();
    }

    private void openDeviceDialogForSwitch() {
        if (!casting && !CastService.isCasting()) return;
        if (castSourceUrl == null || castSourceUrl.isEmpty()) {
            toast("未找到当前剧集地址，请停止后重新投屏");
            return;
        }
        DlnaSender.MediaInfo info = new DlnaSender.MediaInfo();
        info.url = castSourceUrl;
        info.kind = CastMediaProxy.kindForUrl(castSourceUrl);
        try {
            info.title = castTitle != null && !castTitle.isEmpty()
                    ? castTitle : (title != null ? String.valueOf(title.getText()) : "AgentOS 投屏");
        } catch (Throwable ignored) {
            info.title = "AgentOS 投屏";
        }
        info.pageUrl = castPageUrl;
        info.currentMs = Math.max(0, castPosMs);
        info.durationMs = Math.max(0, castDurMs);
        pendingMedia = info;
        deviceDialogSwitchMode = true;
        openDeviceDialog();
    }

    private void switchCastingTo(final DlnaSender.Device newDev) {
        if ((!casting && !CastService.isCasting()) || newDev == null) return;
        if (castDeviceName != null && !castDeviceName.isEmpty()
                && sameDeviceNameIp(castDeviceName, castDeviceIp, newDev)) {
            pendingMedia = null;
            toast("当前已投屏到该设备");
            return;
        }
        pendingMedia = null;
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            clearCastLocalUi();
            toast("投屏会话已结束");
            return;
        }
        svc.switchDevice(newDev);
        try {
            saveLastDevice(newDev);
            CastManualStore.markUsed(this, newDev);
        } catch (Throwable ignored) {
        }
    }

    private static boolean sameDeviceNameIp(String name, String ip, DlnaSender.Device d) {
        if (d == null) return false;
        if (ip != null && !ip.isEmpty() && ip.equals(d.ip)) {
            return name == null || name.isEmpty() || name.equals(d.displayName());
        }
        return false;
    }

    // 3.5.125：手动添加设备（IP 或 IP:端口，主动探测 desc.xml 后持久化）
    private void showAddManualDialog() {
        if (isFinishing()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        box.setPadding(pad, dp(8), pad, 0);
        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#B8C2CC"));
        hint.setTextSize(12);
        hint.setText("输入投屏设备的 IP 或 IP:端口（如 192.168.1.20 或 192.168.1.20:49155）。\n不填端口时会依次探测 1400/49152/49153/80/8080 等常见 DLNA 端口。");
        box.addView(hint);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("例如 192.168.1.20:49155");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView errTv = new TextView(this);
        errTv.setTextColor(Color.parseColor("#FF6B6B"));
        errTv.setTextSize(12);
        errTv.setPadding(0, dp(4), 0, 0);
        box.addView(errTv);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("手动添加投屏设备")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("添加", null)
                .create();
        dialog.setOnShowListener(d -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (ok == null) return;
            ok.setOnClickListener(v -> {
                String addr = input.getText() == null ? "" : input.getText().toString().trim();
                if (addr.isEmpty()) {
                    errTv.setText("请输入设备 IP 或 IP:端口（如 192.168.1.20:49155）");
                    input.requestFocus();
                    return;
                }
                errTv.setText("");
                ok.setEnabled(false);
                ok.setText("正在探测…");
                new Thread(() -> {
                    LanCastBridge.ManualResult r = LanCastBridge.addManualDevice(SiteView.this, addr);
                    runOnUiThread(() -> {
                        if (isFinishing()) return;
                        if (r.ok) {
                            toast(r.message == null || r.message.isEmpty() ? "已添加设备" : r.message);
                            try {
                                dialog.dismiss();
                            } catch (Throwable ignored) {
                            }
                            if (deviceDialog != null && deviceDialog.isShowing()) refreshDiscovery();
                        } else {
                            ok.setEnabled(true);
                            ok.setText("添加");
                            errTv.setText(r.error == null || r.error.isEmpty() ? "添加设备失败" : r.error);
                            input.requestFocus();
                        }
                    });
                }, "cast-manual-add").start();
            });
        });
        dialog.show();
    }

    private void showDeleteManualDialog() {
        if (isFinishing()) return;
        final List<DlnaSender.Device> manuals = CastManualStore.list(this);
        if (manuals.isEmpty()) {
            toast("没有手动添加的设备");
            return;
        }
        String[] labels = new String[manuals.size()];
        for (int i = 0; i < manuals.size(); i++) {
            DlnaSender.Device d = manuals.get(i);
            String addr = CastManualStore.deviceAddressText(d);
            labels[i] = CastManualStore.viewLabel(this, d) + (addr.isEmpty() ? "" : "（" + addr + "）");
        }
        new AlertDialog.Builder(this)
                .setTitle("删除手动设备")
                .setItems(labels, (dlg, which) -> {
                    if (which < 0 || which >= manuals.size()) return;
                    DlnaSender.Device d = manuals.get(which);
                    boolean removed = LanCastBridge.removeManualDevice(SiteView.this, CastManualStore.keyOf(d));
                    toast(removed ? "已删除手动设备：" + CastManualStore.viewLabel(SiteView.this, d) : "删除失败，设备可能已不存在");
                    if (deviceDialog != null && deviceDialog.isShowing()) refreshDiscovery();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // 3.5.173：收藏/取消收藏（自动/手动/别名设备统一 key；在线收藏置顶，长按列表也可切换）
    private void showFavoriteDeviceDialog() {
        if (isFinishing()) return;
        if (deviceList.isEmpty()) {
            toast("请先等待设备搜索完成，或点「检测连通性」");
            return;
        }
        final List<DlnaSender.Device> candidates = new ArrayList<>(deviceList);
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            DlnaSender.Device d = candidates.get(i);
            boolean fav = CastManualStore.isFavorite(this, d);
            String base = CastManualStore.viewLabel(this, d);
            String ip = d.ip == null || d.ip.isEmpty() ? "" : " · " + d.ip;
            labels[i] = (fav ? "★ 收藏 · " : "☆ 未收藏 · ") + base + ip
                    + (d.online ? "" : " · 离线");
        }
        new AlertDialog.Builder(this)
                .setTitle("收藏/取消收藏（★ 收藏置顶）")
                .setItems(labels, (dlg, which) -> {
                    if (which < 0 || which >= candidates.size()) return;
                    toggleFavoriteDevice(candidates.get(which));
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void toggleFavoriteDevice(final DlnaSender.Device d) {
        if (d == null || isFinishing()) return;
        final String key = CastManualStore.keyOf(d);
        final boolean want = !CastManualStore.isFavorite(this, d);
        final String name = CastManualStore.viewName(this, d);
        new Thread(() -> {
            LanCastBridge.FavoriteResult r = LanCastBridge.favoriteDevice(SiteView.this, key, want ? "1" : "0");
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (r != null && r.ok) {
                    toast(r.message == null || r.message.isEmpty()
                            ? CastFavoritePolicy.toggleMessage(want, name) : r.message);
                    if (deviceDialog != null && deviceDialog.isShowing()) {
                        // 不重新 SSDP：按同一策略立即重排当前列表并刷新星标/离线标记。
                        LanCastBridge.resortDevices(SiteView.this, deviceList);
                        updateDeviceRows();
                        updateDeviceActionButton();
                    }
                } else {
                    toast(r == null || r.error == null || r.error.isEmpty()
                            ? "收藏操作失败，请刷新设备列表后重试" : r.error);
                }
            });
        }, "cast-favorite").start();
    }

    // 3.5.126：设备别名（自动/手动设备均支持，留空保存=恢复原名）
    private void showRenameDeviceDialog() {
        if (isFinishing()) return;
        if (deviceList.isEmpty()) {
            toast("请先等待设备搜索完成，或点「检测连通性」");
            return;
        }
        final List<DlnaSender.Device> candidates = new ArrayList<>(deviceList);
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            DlnaSender.Device d = candidates.get(i);
            String alias = d.alias != null && !d.alias.isEmpty()
                    ? d.alias : CastManualStore.aliasOfDevice(this, d);
            String orig = d.displayName();
            String base = alias.isEmpty() || alias.equals(orig) ? orig : alias + "（原名：" + orig + "）";
            String ip = d.ip == null || d.ip.isEmpty() ? "" : " · " + d.ip;
            labels[i] = base + ip + (d.manual ? " · 手动" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle("设置设备别名")
                .setItems(labels, (dlg, which) -> {
                    if (which < 0 || which >= candidates.size()) return;
                    showAliasInputDialog(candidates.get(which));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showAliasInputDialog(final DlnaSender.Device d) {
        if (d == null || isFinishing()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        box.setPadding(pad, dp(8), pad, 0);
        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#B8C2CC"));
        hint.setTextSize(12);
        final String orig = d.displayName();
        final String oldAlias = d.alias != null && !d.alias.isEmpty()
                ? d.alias : CastManualStore.aliasOfDevice(this, d);
        hint.setText("设备原名：" + orig + "\n输入别名（如 客厅电视），留空保存表示清除别名、恢复原名；最多 32 个字符。");
        box.addView(hint);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("输入别名");
        input.setText(oldAlias);
        input.setSelection(input.getText() == null ? 0 : input.getText().length());
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView errTv = new TextView(this);
        errTv.setTextColor(Color.parseColor("#FF6B6B"));
        errTv.setTextSize(12);
        errTv.setPadding(0, dp(4), 0, 0);
        box.addView(errTv);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("设置别名")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(dlg -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (ok == null) return;
            ok.setOnClickListener(v -> {
                final String alias = input.getText() == null ? "" : input.getText().toString().trim();
                errTv.setText("");
                ok.setEnabled(false);
                ok.setText("保存中…");
                final String key = CastManualStore.keyOf(d);
                new Thread(() -> {
                    LanCastBridge.RenameResult r = LanCastBridge.renameDevice(SiteView.this, key, alias);
                    runOnUiThread(() -> {
                        if (isFinishing()) return;
                        if (r != null && r.ok) {
                            toast(r.message == null || r.message.isEmpty()
                                    ? (alias.isEmpty() ? "已清除别名" : "已保存别名") : r.message);
                            try {
                                dialog.dismiss();
                            } catch (Throwable ignored) {
                            }
                            if (deviceDialog != null && deviceDialog.isShowing()) refreshDiscovery();
                        } else {
                            ok.setEnabled(true);
                            ok.setText("保存");
                            errTv.setText(r == null || r.error == null || r.error.isEmpty()
                                    ? "设置别名失败" : r.error);
                            input.requestFocus();
                        }
                    });
                }, "cast-alias").start();
            });
        });
        dialog.show();
    }

    // 3.5.126：编辑手动设备 IP/端口（探测失败保留旧记录并显示中文错误）
    private void showEditManualDialog() {
        if (isFinishing()) return;
        final List<DlnaSender.Device> manuals = CastManualStore.list(this);
        if (manuals.isEmpty()) {
            toast("没有手动添加的设备，可先点「＋ 手动添加」按 IP 直连");
            return;
        }
        String[] labels = new String[manuals.size()];
        for (int i = 0; i < manuals.size(); i++) {
            DlnaSender.Device d = manuals.get(i);
            labels[i] = CastManualStore.viewLabel(this, d)
                    + "（" + CastManualStore.deviceAddressText(d) + "）";
        }
        new AlertDialog.Builder(this)
                .setTitle("编辑手动设备地址")
                .setItems(labels, (dlg, which) -> {
                    if (which < 0 || which >= manuals.size()) return;
                    showEditManualInputDialog(manuals.get(which));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showEditManualInputDialog(final DlnaSender.Device d) {
        if (d == null || isFinishing()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        box.setPadding(pad, dp(8), pad, 0);
        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#B8C2CC"));
        hint.setTextSize(12);
        hint.setText("修改手动设备 IP 或 IP:端口；只有探测成功才会替换，失败会保留原地址。\n当前设备：" + CastManualStore.viewLabel(this, d));
        box.addView(hint);
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("例如 192.168.1.20:49155");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        String currentAddr = CastManualStore.deviceAddressText(d);
        input.setText(currentAddr);
        input.setSelection(input.getText() == null ? 0 : input.getText().length());
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView errTv = new TextView(this);
        errTv.setTextColor(Color.parseColor("#FF6B6B"));
        errTv.setTextSize(12);
        errTv.setPadding(0, dp(4), 0, 0);
        box.addView(errTv);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("编辑手动设备")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(dlg -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (ok == null) return;
            ok.setOnClickListener(v -> {
                String addr = input.getText() == null ? "" : input.getText().toString().trim();
                if (addr.isEmpty()) {
                    errTv.setText("请输入设备 IP 或 IP:端口（如 192.168.1.20:49155）");
                    input.requestFocus();
                    return;
                }
                errTv.setText("");
                ok.setEnabled(false);
                ok.setText("正在探测…");
                final String key = CastManualStore.keyOf(d);
                new Thread(() -> {
                    LanCastBridge.ManualResult r = LanCastBridge.updateManualDevice(SiteView.this, key, addr);
                    runOnUiThread(() -> {
                        if (isFinishing()) return;
                        if (r != null && r.ok) {
                            toast(r.message == null || r.message.isEmpty() ? "已更新设备地址" : r.message);
                            try {
                                dialog.dismiss();
                            } catch (Throwable ignored) {
                            }
                            if (deviceDialog != null && deviceDialog.isShowing()) refreshDiscovery(true);
                        } else {
                            ok.setEnabled(true);
                            ok.setText("保存");
                            errTv.setText(r == null || r.error == null || r.error.isEmpty()
                                    ? "更新设备地址失败，已保留原地址" : r.error);
                            input.requestFocus();
                        }
                    });
                }, "cast-manual-edit").start();
            });
        });
        dialog.show();
    }

    private void refreshDiscovery() {
        refreshDiscovery(false);
    }

    private void refreshDiscovery(final boolean forceProbe) {
        if (deviceDialog == null) return;
        final int seq = ++discoverySeq;
        deviceDialogSearching = true;
        deviceList.clear();
        lastSeenDevice = null;
        if (deviceStatusTv != null) {
            String searching = deviceDialogSwitchMode
                    ? "正在重新搜索投屏设备…（选择新设备会停止旧会话并保留进度切换）"
                    : "正在搜索局域网内的投屏设备（MediaRenderer）…";
            if (forceProbe) searching = "正在检测投屏设备连通性与延迟…";
            deviceStatusTv.setText(searching);
        }
        updateDeviceRows();
        updateDeviceActionButton();
        LanCastBridge.discoverDevices(this, forceProbe, (devices, error) -> castUi.post(() -> {
            if (seq != discoverySeq || deviceDialog == null || !deviceDialog.isShowing()) return;
            deviceDialogSearching = false;
            deviceList.clear();
            lastSeenDevice = null;
            boolean hadLast = hasLastDevicePref();
            String oldIp = castPrefs().getString("lastIp", "");
            DlnaSender.Device found = matchLastDevice(devices);
            if (found != null) lastSeenDevice = found;
            if (devices != null) {
                // 3.5.173：LanCastBridge 已按 在线收藏→其他在线(上次使用/延迟)→离线收藏→其他离线 稳定排序
                for (DlnaSender.Device d : devices) {
                    if (d != null) deviceList.add(d);
                }
            }
            if (deviceList.isEmpty()) {
                if (deviceStatusTv != null) {
                    String msg = error == null || error.isEmpty()
                            ? "未发现设备：请确认电视/盒子/接收端已开启，且与手机在同一局域网。"
                            : error;
                    if (hadLast) msg += "\n上次使用的设备「" + lastDeviceLabel() + "」当前离线或未发现";
                    msg += "\n也可点「＋ 手动添加」输入 IP 或 IP:端口直连";
                    deviceStatusTv.setText(msg);
                }
            } else if (deviceStatusTv != null) {
                int online = 0;
                for (DlnaSender.Device d : deviceList) if (d != null && d.online) online++;
                int offline = deviceList.size() - online;
                String msg = "发现 " + deviceList.size() + " 台设备（在线 " + online
                        + "，离线 " + offline + "），点击在线设备选择；长按或点「★ 收藏/取消」收藏，在线收藏置顶";
                if (lastSeenDevice != null) {
                    String lastLabel = CastManualStore.viewLabel(this, lastSeenDevice);
                    if (lastSeenDevice.online) {
                        msg += "\n★ 上次使用的「" + lastLabel + "」已置顶（在线）";
                    } else {
                        msg += "\n★ 上次使用的「" + lastLabel + "」已置顶（离线），未自动起播";
                    }
                    if (!oldIp.isEmpty() && !oldIp.equals(lastSeenDevice.ip)) {
                        msg += "（设备地址已变更 " + oldIp + " → " + lastSeenDevice.ip + "）";
                    }
                } else if (hadLast) {
                    msg += "\n上次使用的「" + lastDeviceLabel() + "」当前离线或未发现，已列出当前设备";
                }
                deviceStatusTv.setText(msg);
            }
            updateDeviceRows();
            updateDeviceActionButton();
        }));
    }

    private void updateDeviceRows() {
        deviceRows.clear();
        if (deviceList.isEmpty()) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("name", deviceDialogSearching ? "正在搜索…" : "未发现设备");
            row.put("ip", deviceDialogSearching ? "媒体渲染端会在 1-3 秒内出现" : "点「重新搜索」或「＋ 手动添加」按 IP 直连");
            deviceRows.add(row);
        } else {
            for (DlnaSender.Device d : deviceList) {
                Map<String, String> row = new LinkedHashMap<>();
                boolean isLast = d.lastUsed || (lastSeenDevice != null && sameDevice(d, lastSeenDevice));
                boolean isFav = CastManualStore.isFavorite(this, d);
                String orig = d.displayName();
                String alias = d.alias != null && !d.alias.isEmpty()
                        ? d.alias : CastManualStore.aliasOfDevice(this, d);
                boolean hasAlias = !alias.isEmpty() && !alias.equals(orig);
                String mainName = CastFavoritePolicy.starPrefix(isFav)
                        + (isLast ? "★ 上次使用 · " : "")
                        + (d.manual ? "【手动】" : "")
                        + (hasAlias ? alias + "（" + orig + "）" : orig);
                String addr = CastManualStore.deviceAddressText(d);
                StringBuilder sub = new StringBuilder();
                if (d.online) {
                    sub.append("在线");
                    if (d.latencyMs > 0) sub.append(" · ").append(d.latencyMs).append(" ms");
                } else {
                    sub.append("离线");
                }
                if (hasAlias) sub.append(" · 原名：").append(orig);
                if (!addr.isEmpty()) sub.append(" · ").append(addr);
                if (d.manual) sub.append(" · 手动直连");
                sub.append(d.hasRenderingControl() ? " · AVTransport / RenderingControl" : " · AVTransport");
                try {
                    String failTag = CastFailureStore.tagForDevice(this, d, System.currentTimeMillis());
                    if (!failTag.isEmpty()) sub.append(" · ").append(failTag);
                } catch (Throwable ignored) {
                }
                row.put("name", mainName);
                row.put("ip", sub.toString());
                deviceRows.add(row);
            }
        }
        if (deviceAdapter != null) deviceAdapter.notifyDataSetChanged();
    }

    // ---------------- 建立投屏会话 / 控制 ----------------

private void startCasting(DlnaSender.Device d) {
        if (d == null || casting || CastService.isCasting()) return;
        DlnaSender.MediaInfo info = pendingMedia;
        pendingMedia = null;
        if (info == null || info.url == null || info.url.isEmpty()) return;
        String page = web != null ? web.getUrl() : "";
        String histPageTitle;
        try {
            histPageTitle = title != null ? String.valueOf(title.getText()) : "AgentOS 投屏";
        } catch (Throwable ignored) {
            histPageTitle = "AgentOS 投屏";
        }
        String histTitle = info.title != null && !info.title.trim().isEmpty() ? info.title : histPageTitle;
        String histSource = CastHistoryStore.sourceFromPage(page);
        String histId = CastHistoryStore.newId("mm");
        long histStartAt = System.currentTimeMillis();
        // 3.5.117：低电保护期间禁止新建投屏；充电/电量恢复后不自动恢复，允许用户手动重新投
        if (PowerGuard.castBlockedByPower(this)) {
            Log.i("SiteView", "cast blocked: low battery protection");
            String lowMsg = "低电保护中，已禁止新建投屏";
            CastHistoryStore.recordAsync(this, CastHistoryStore.makeEntry(histId, histSource, histTitle, "",
                    page, d.displayName(), d.ip == null ? "" : d.ip, d.udn == null ? "" : d.udn,
                    histStartAt, System.currentTimeMillis(), "low_battery", lowMsg, 0,
                    Math.max(0, info.durationMs)));
            toast(lowMsg);
            showCastDialog("低电保护中", "当前电量低于保护阈值且未充电，已禁止新建投屏。\n请先充电或等电量恢复后再手动投屏。");
            return;
        }
        String lanIp = DlnaSender.pickLanIp();
        if (lanIp == null || lanIp.isEmpty()) {
            CastHistoryStore.recordAsync(this, CastHistoryStore.makeEntry(histId, histSource, histTitle, "",
                    page, d.displayName(), d.ip == null ? "" : d.ip, d.udn == null ? "" : d.udn,
                    histStartAt, System.currentTimeMillis(), "failed",
                    "未找到手机局域网地址，请先连接 Wi-Fi。", 0, Math.max(0, info.durationMs)));
            showCastDialog("投屏失败", "未找到手机局域网地址，请先连接 Wi-Fi。\n本地播放不受影响。");
            return;
        }
        String ua = web != null ? web.getSettings().getUserAgentString() : "";
        String pageTitle = histPageTitle;
        // 先把 UI 镜像切到「连接中」，真实代理/远端状态由 CastService 回调刷新。
        casting = true;
        castDeviceName = d.displayName();
        castDeviceIp = d.ip == null ? "" : d.ip;
        castProxyPort = 0;
        castSessionId = "";
        castSourceUrl = info.url;
        castPageUrl = page == null ? "" : page;
        castTitle = info.title == null || info.title.trim().isEmpty() ? pageTitle : info.title;
        castPosMs = Math.max(0, info.currentMs);
        castDurMs = Math.max(0, info.durationMs);
        castState = "TRANSITIONING";
        castMuted = false;
        castEventsHint = "";
        castLastError = "";
        castAutoNextActive = false;
        castPageHasNext = false;
        castNextQueryAt = 0;
        castAutoNextInFlight = false;
        castAutoNextReqGen = 0;
        castManualNextWaiting = false;
        cancelCastAutoNextTimers();
        if (castBtn != null) castBtn.setText("投屏中");
        if (castPanel != null) castPanel.setVisibility(View.VISIBLE);
        updateCastPanel();
        // 手机本地先暂停（保留播放器与进度），投屏失败/停止时再按远端进度恢复
        pauseLocalMedia();
        ensureCastNotificationPermission();
        final long resumePos = castPosMs;
        boolean started = CastService.startCast(this, info, d, ua, castPageUrl, pageTitle,
                histSource, "", histId);
        if (!started) {
            boolean lowNow = PowerGuard.castBlockedByPower(this);
            String failMsg = lowNow ? "低电保护中，已禁止新建投屏" : "无法启动投屏前台服务。";
            CastHistoryStore.recordAsync(this, CastHistoryStore.makeEntry(histId, histSource, castTitle, "",
                    castPageUrl, d.displayName(), d.ip == null ? "" : d.ip, d.udn == null ? "" : d.udn,
                    histStartAt, System.currentTimeMillis(), lowNow ? "low_battery" : "failed",
                    failMsg, castPosMs, castDurMs));
            clearCastLocalUi();
            resumeLocalAt(resumePos);
            if (lowNow) {
                toast("低电保护中，已禁止新建投屏");
                showCastDialog("低电保护中", "当前电量低于保护阈值且未充电，已禁止新建投屏。\n本地播放不受影响，请先充电或等电量恢复后再手动投屏。");
            } else {
                showCastDialog("投屏失败", "无法启动投屏前台服务。\n本地播放不受影响。");
            }
            return;
        }
        // 3.5.126：接通上次设备记忆（legacy cast_prefs + CastManualStore meta），下次打开置顶
        try {
            saveLastDevice(d);
            CastManualStore.markUsed(this, d);
        } catch (Throwable ignored) {
        }
        // 3.5.117：查询页面下一集可用性，用于通知栏「下一集」按钮显隐与面板按钮状态
        castUi.postDelayed(() -> maybeRefreshNextAvailability(true), 700);
        // 3.5.141：把页面解析出的下一集线索随会话交给 CastService 持久保存，供离开页面后的后台续投使用
        castUi.postDelayed(() -> attachCastNextClue(), 900);
    }

    private void ensureCastNotificationPermission() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 90114);
            }
        } catch (Throwable ignored) {
        }
    }

    private void updateCastPanel() {
        if (castPanel == null || castStatusTv == null) return;
        if (!casting || castDeviceName == null || castDeviceName.isEmpty()) {
            castPanel.setVisibility(View.GONE);
            return;
        }
        if (castAutoNextCb != null) {
            boolean on = CastService.isAutoNextEnabled(this);
            if (castAutoNextCb.isChecked() != on) castAutoNextCb.setChecked(on);
        }
        String up = castState == null ? "" : castState.toUpperCase(Locale.US);
        String label;
        if (castAutoNextActive && "TRANSITIONING".equals(up)) label = "自动连播下一集…";
        else if ("PLAYING".equals(up)) label = "正在播放";
        else if ("PAUSED_PLAYBACK".equals(up)) label = "已暂停";
        else if ("TRANSITIONING".equals(up)) label = "缓冲中…";
        else if ("STOPPED".equals(up)) label = "已停止";
        else if ("NO_MEDIA_PRESENT".equals(up)) label = "无媒体";
        else label = "已连接";
        String status = "投屏到 " + castDeviceName
                + (castDeviceIp == null || castDeviceIp.isEmpty() ? "" : "（" + castDeviceIp + "）")
                + " · " + label;
        if (castAutoNextActive && !"自动连播下一集…".equals(label)) status += " · 自动连播下一集";
        if (castProxyPort > 0) status += " · 手机代理 :" + castProxyPort;
        if (castEventsHint != null && !castEventsHint.isEmpty()) status += " · " + castEventsHint;
        castStatusTv.setText(status);
        if (castNextBtn != null) {
            boolean canNext = casting && castPageHasNext && !castAutoNextInFlight && !castManualNextWaiting
                    && !"TRANSITIONING".equals(up);
            castNextBtn.setEnabled(canNext);
            castNextBtn.setAlpha(canNext ? 1f : 0.45f);
        }
        if (castPauseBtn != null) {
            castPauseBtn.setText("PAUSED_PLAYBACK".equals(up) ? "继续" : "暂停");
        }
        if (castMuteBtn != null) castMuteBtn.setText(castMuted ? "取消静音" : "静音");
        if (castTimeTv != null) {
            castTimeTv.setText(fmtTime(castPosMs) + " / " + fmtTime(Math.max(0, castDurMs)));
        }
        if (castSeek != null && !castSeeking) {
            if (castDurMs > 0) {
                castSeek.setEnabled(true);
                int prog = (int) Math.max(0, Math.min(1000, castPosMs * 1000 / castDurMs));
                castSeek.setProgress(prog);
            } else {
                castSeek.setEnabled(false);
                castSeek.setProgress(0);
            }
        }
    }

    private void onCastPauseClicked() {
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            clearCastLocalUi();
            toast("投屏会话已结束");
            return;
        }
        svc.togglePause();
    }

    private void doCastSeek(long ms) {
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            clearCastLocalUi();
            return;
        }
        svc.seekTo(ms);
    }

    private void adjustCastVolume(final int delta) {
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            clearCastLocalUi();
            toast("投屏会话已结束");
            return;
        }
        svc.adjustVolume(delta);
    }

    private void toggleCastMute() {
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            clearCastLocalUi();
            toast("投屏会话已结束");
            return;
        }
        svc.toggleMute();
    }

    private void onCastStopClicked() {
        CastService svc = CastService.peek();
        if (svc != null && CastService.isCasting()) {
            svc.stopForUser();
            return;
        }
        long pos = castPosMs;
        clearCastLocalUi();
        resumeLocalAt(pos);
        toast("已停止投屏，回到本地播放");
    }

    private void showCastDiagnostic() {
        final String text = CastService.diagnosticText();
        new AlertDialog.Builder(this)
                .setTitle("投屏诊断")
                .setMessage(text)
                .setPositiveButton("复制", (d, w) -> {
                    try {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("投屏诊断", text));
                            toast("诊断信息已复制");
                        }
                    } catch (Throwable e) {
                        toast("复制失败");
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    /** 3.5.129：主 App「最近投屏」入口——读取与 LanPortal 同源的持久化历史，支持查看/刷新/清空；3.5.165 支持换设备续播。 */
    private boolean historySwitchable(CastHistoryStore.Entry e) {
        if (e == null) return false;
        String kind = CastHistoryStore.normalizeKind(e.kind, e.path);
        if ("image".equals(kind)) return false;
        if ("lanportal".equals(e.source)) {
            File share = new File(getFilesDir(), "rootfs/root/share");
            return CastHistoryStore.existsInShare(share, e.path);
        }
        if ("maccms".equals(e.source)) return CastHistorySwitchPolicy.isHttpUrl(e.mediaUrl);
        return false;
    }

    private void showCastHistoryDialog() {
        toast("正在读取投屏历史…");
        CastHistoryStore.listAsync(this, 15, list -> {
            if (isFinishing() || isDestroyed()) return;
            float dp = getResources().getDisplayMetrics().density;
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (16 * dp);
            root.setPadding(pad, pad, pad, pad);
            TextView head = new TextView(this);
            head.setTextSize(13);
            head.setTextColor(0xFF657086);
            head.setPadding(0, 0, 0, (int) (8 * dp));
            head.setText("最近投屏（最多保留 30 条）\n共享文件/影视站视频音频历史可点「换设备续播」，切换后以静音 / 音量 0 按原进度继续。");
            root.addView(head);
            if (list == null || list.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setTextSize(14);
                empty.setPadding(0, (int) (6 * dp), 0, (int) (6 * dp));
                empty.setText("暂无投屏记录。\n完成一次投屏后，最近 30 条记录会保存在这里（影视站与共享文件投屏同源）。");
                root.addView(empty);
            } else {
                int n = Math.min(list.size(), 15);
                java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
                for (int i = 0; i < n; i++) {
                    CastHistoryStore.Entry e = list.get(i);
                    if (e == null) continue;
                    String titleText = e.title == null || e.title.trim().isEmpty()
                            ? (e.path == null || e.path.trim().isEmpty() ? "未命名内容" : e.path) : e.title;
                    StringBuilder sb = new StringBuilder();
                    sb.append(i + 1).append(". ").append(titleText).append("\n");
                    sb.append(CastHistoryStore.sourceLabel(e.source)).append(" · ")
                            .append(e.deviceName == null || e.deviceName.isEmpty() ? "未知设备" : e.deviceName)
                            .append(" · ").append(CastHistoryStore.resultLabel(e.result)).append("\n");
                    String timeText = e.startAt > 0 ? fmt.format(new java.util.Date(e.startAt)) : "时间未知";
                    sb.append(timeText).append(" · 时长 ")
                            .append(fmtTime(Math.max(0, e.durationMs)));
                    String kind = CastHistoryStore.normalizeKind(e.kind, e.path);
                    if (CastResumePolicy.isResumeable(kind, e.positionMs, e.mediaDurationMs)) {
                        sb.append(" · 上次进度 ").append(fmtTime(e.positionMs));
                    }
                    sb.append("\n");
                    if (e.reason != null && !e.reason.trim().isEmpty()
                            && !"stopped".equals(e.result) && !"completed".equals(e.result)) {
                        sb.append("原因：").append(e.reason.trim()).append("\n");
                    }
                    if (e.pageUrl != null && !e.pageUrl.isEmpty()) {
                        sb.append("页面：").append(e.pageUrl).append("\n");
                    }
                    TextView tv = new TextView(this);
                    tv.setTextSize(14);
                    tv.setPadding(0, (int) (8 * dp), 0, (int) (4 * dp));
                    tv.setText(sb.toString());
                    root.addView(tv);
                    if (historySwitchable(e)) {
                        Button sw = new Button(this);
                        sw.setText("换设备续播");
                        sw.setAllCaps(false);
                        sw.setTextSize(13);
                        sw.setOnClickListener(v -> showHistorySwitchDialog(e));
                        root.addView(sw);
                    }
                }
                if (list.size() > n) {
                    TextView more = new TextView(this);
                    more.setTextSize(13);
                    more.setText("…仅显示最近 " + n + " 条");
                    root.addView(more);
                }
            }
            ScrollView sv = new ScrollView(this);
            sv.addView(root);
            AlertDialog.Builder b = new AlertDialog.Builder(this)
                    .setTitle("最近投屏（最多保留 30 条）")
                    .setView(sv)
                    .setNegativeButton("关闭", null)
                    .setPositiveButton("刷新", (d, w) -> showCastHistoryDialog());
            if (list != null && !list.isEmpty()) {
                b.setNeutralButton("清空历史", (d, w) -> CastHistoryStore.clearAsync(this, ok ->
                        toast(ok ? "已清空投屏历史" : "清空投屏历史失败")));
            }
            b.show();
        });
    }

    /** 3.5.165：历史记录「换设备续播」弹窗——列在线接收端（别名优先、排除原设备、含手动设备）。 */
    private void showHistorySwitchDialog(CastHistoryStore.Entry entry) {
        if (entry == null || entry.id == null || entry.id.isEmpty()) return;
        toast("正在搜索在线接收端…");
        final android.content.Context app = getApplicationContext();
        final String historyId = entry.id;
        new Thread(() -> {
            LanCastBridge.HistoryCandidatesResult r;
            try {
                r = LanCastBridge.historyCandidates(app, null, historyId);
            } catch (Throwable t) {
                r = null;
            }
            final LanCastBridge.HistoryCandidatesResult rr = r;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (rr == null || !rr.ok) {
                    new AlertDialog.Builder(this).setTitle("换设备续播")
                            .setMessage("读取在线接收端失败：" + (rr == null || rr.error == null || rr.error.isEmpty()
                                    ? "请稍后重试" : rr.error))
                            .setPositiveButton("关闭", null).show();
                    return;
                }
                if (!rr.eligible) {
                    new AlertDialog.Builder(this).setTitle("换设备续播")
                            .setMessage("无法换设备续播：" + (rr.ineligibleReason.isEmpty() ? "该历史记录不可续播" : rr.ineligibleReason))
                            .setPositiveButton("关闭", null).show();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append("历史：").append(rr.title.isEmpty() ? (entry.path == null ? "未命名内容" : entry.path) : rr.title).append("\n");
                sb.append("原设备：").append(rr.originalNote == null || rr.originalNote.isEmpty()
                        ? (rr.originalName.isEmpty() ? "未知设备" : rr.originalName) : rr.originalNote).append("\n");
                if (rr.resumeMs > 0) sb.append("续播位置：").append(fmtTime(rr.resumeMs)).append("（按历史进度继续）\n");
                else sb.append("续播位置：从头播放").append(rr.resumeNote.isEmpty() ? "" : "（" + rr.resumeNote + "）").append("\n");
                if (rr.queueLength > 1) {
                    sb.append("播放队列：共 ").append(rr.queueLength).append(" 项")
                            .append(rr.nextRel.isEmpty() ? "" : "，下一项 " + rr.nextRel).append("\n");
                }
                sb.append("自动连播：").append(rr.autoNextEnabled ? "开启" : "关闭");
                sb.append("\n切换后将以静音 / 音量 0 起播。");
                if (!rr.hasCandidates()) {
                    String noMsg = rr.message == null || rr.message.isEmpty()
                            ? "当前没有其他在线的 DLNA 接收端，请检查设备电源和 Wi-Fi 后再试" : rr.message;
                    new AlertDialog.Builder(this).setTitle("没有可用的接收端")
                            .setMessage(sb.toString() + "\n\n" + noMsg)
                            .setPositiveButton("关闭", null).show();
                    return;
                }
                final String[] labels = new String[rr.candidates.size()];
                final String[] udns = new String[rr.candidates.size()];
                for (int i = 0; i < rr.candidates.size(); i++) {
                    CastDeviceSwitchPolicy.Candidate c = rr.candidates.get(i);
                    udns[i] = c.udn;
                    labels[i] = c.label() + (c.ip.isEmpty() ? "" : "（" + c.ip + "）")
                            + (c.manual ? " · 手动" : "") + (c.latencyMs > 0 ? " · " + c.latencyMs + " ms" : "")
                            + (c.failureTag == null || c.failureTag.isEmpty() ? "" : " · " + c.failureTag);
                }
                final int[] chosen = new int[]{0};
                AlertDialog.Builder b = new AlertDialog.Builder(this)
                        .setTitle("换设备续播")
                        .setMessage(sb.toString())
                        .setSingleChoiceItems(labels, 0, (d, which) -> chosen[0] = which)
                        .setPositiveButton("开始续播", (d, w) -> {
                            int idx = Math.max(0, Math.min(chosen[0], udns.length - 1));
                            startHistorySwitch(entry.id, udns[idx], labels[idx]);
                        })
                        .setNegativeButton("取消", null);
                b.show();
            });
        }, "cast-history-candidates").start();
    }

    /** 3.5.165：调用 LanCastBridge 按历史记录向新接收端续播；失败保留原历史并中文提示。 */
    private void startHistorySwitch(String historyId, String udn, String label) {
        String nm = label == null ? "新接收端" : label;
        int p = nm.indexOf('（');
        if (p > 0) nm = nm.substring(0, p);
        final String devName = nm;
        toast("正在切换到 " + devName + " 续播…");
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            LanCastBridge.HistorySwitchResult r;
            try {
                r = LanCastBridge.historySwitch(app, null, historyId, udn);
            } catch (Throwable t) {
                r = null;
            }
            final LanCastBridge.HistorySwitchResult rr = r;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (rr != null && rr.ok) {
                    StringBuilder msg = new StringBuilder(rr.message == null ? ("正在切换到 " + devName + " 续播…") : rr.message);
                    if (rr.resumeMs > 0) msg.append("（从 ").append(fmtTime(rr.resumeMs)).append(" 继续，静音起播）");
                    else if (!rr.resumeNote.isEmpty()) msg.append("（").append(rr.resumeNote).append("）");
                    toast(msg.toString());
                } else {
                    String err = rr == null || rr.error == null || rr.error.isEmpty()
                            ? "请稍后重试" : rr.error;
                    toast("换设备续播失败：" + err + "；原历史记录已保留\n" + CastFailureHintPolicy.advice(err));
                }
            });
        }, "cast-history-switch").start();
    }

    private void stopCastForNavigation() {
        // 3.5.139：导航离开不再停 CastService；仅清理本地投屏 UI 镜像（会话/代理/通知保持存活）。
        clearCastLocalUi();
    }

    // ---------------- 换集检测（原地换源不导航）与 3.5.116 自动连播 ----------------

    private void cancelCastAutoNextTimeout() {
        if (castAutoNextTimeoutRunnable != null) {
            castUi.removeCallbacks(castAutoNextTimeoutRunnable);
            castAutoNextTimeoutRunnable = null;
        }
    }

    private void cancelCastManualNextTimeout() {
        if (castManualNextTimeoutRunnable != null) {
            castUi.removeCallbacks(castManualNextTimeoutRunnable);
            castManualNextTimeoutRunnable = null;
        }
    }

    private void cancelCastAutoNextTimers() {
        cancelCastAutoNextTimeout();
        cancelCastManualNextTimeout();
    }

    private void handlePlayerMessage(String json) {
        if ((!casting && !CastService.isCasting()) || castLeaving || json == null) return;
        String type = "";
        String reason = "";
        boolean autoNext = false;
        try {
            JSONObject o = new JSONObject(json);
            type = o.optString("type", "");
            reason = o.optString("reason", "");
            autoNext = o.optBoolean("autoNext", false);
        } catch (Throwable ignored) {
        }
        if ("next_fail".equals(type)) {
            if (castAutoNextInFlight) {
                // 3.5.127：dplayer 等播放器无法直接换源（notdirect/nonext/解析失败）时，先尝试页面级下一集兜底
                if (!castAutoNextFallbackTried && !"busy".equals(reason)) {
                    Log.i("SiteView", "auto-next player next_fail reason=" + reason + ", trying page fallback");
                    tryAutoNextFallback(castAutoNextReqGen, reason);
                    return;
                }
                String msg;
                if ("nonext".equals(reason)) {
                    msg = "当前已是最后一集或没有下一集，已停止投屏并回到本地播放";
                } else if ("busy".equals(reason)) {
                    msg = "播放器正在切换，未能自动连播下一集，已停止投屏并回到本地播放";
                } else if ("notdirect".equals(reason)) {
                    msg = "下一集不是可直接投屏的地址，已停止投屏并回到本地播放";
                } else {
                    msg = "获取下一集失败（" + (reason.isEmpty() ? "未知原因" : reason)
                            + "），已停止投屏并回到本地播放";
                }
                failAutoNext(msg);
            } else if (castManualNextWaiting) {
                castManualNextWaiting = false;
                cancelCastManualNextTimeout();
                toast("nonext".equals(reason) ? "已是最后一集或没有下一集"
                        : "获取下一集失败：" + (reason.isEmpty() ? "未知原因" : reason));
                maybeRefreshNextAvailability(true);
            }
            return;
        }
        if ("play_ok".equals(type) || "switch_line_ok".equals(type)
                || "switch_next".equals(type) || "play_fail".equals(type)) {
            if ("play_ok".equals(type) && castAutoNextInFlight
                    && (autoNext || castAutoNextInFlight)) {
                final int reqGen = castAutoNextReqGen;
                castUi.postDelayed(() -> {
                    if (castAutoNextInFlight && castAutoNextReqGen == reqGen) {
                        checkMediaChanged(true, reqGen);
                    }
                }, 500);
                return;
            }
            if ("play_ok".equals(type) && castManualNextWaiting) {
                castManualNextWaiting = false;
                cancelCastManualNextTimeout();
                Log.i("SiteView", "manual next play_ok, waiting media change");
            }
            castUi.postDelayed(this::checkMediaChanged, 700);
        }
    }

    /**
     * 3.5.117：查询页面播放器「下一集」可用性（递归 iframe 找 __agentosNextState），
     * 同步给 CastService 控制通知栏「下一集」按钮显隐；页面没有该接口时视为不可下一集。
     */
    /** 3.5.141：提取页面下一集线索（MacPlayer.PlayLinkNext / player_aaaa.link_next / nid+1 相对链接）交给 CastService。 */
    private void attachCastNextClue() {
        if (web == null || castLeaving) return;
        final String ua = web.getSettings().getUserAgentString();
        final String page = web.getUrl();
        String js = "(function(){try{var mp=window.MacPlayer||{};var pa=window.player_aaaa||{};"
                + "var nx=mp.PlayLinkNext||pa.link_next||'';"
                + "if(!nx){var m=location.pathname.match(/play\\/id\\/([0-9]+)\\/sid\\/([0-9]+)\\/nid\\/([0-9]+)/);"
                + "if(m)nx='/index.php/vod/play/id/'+m[1]+'/sid/'+m[2]+'/nid/'+(parseInt(m[3],10)+1)+'.html';}"
                + "return JSON.stringify({nx:nx});}catch(e){return JSON.stringify({nx:''});}})()";
        try {
            web.evaluateJavascript(js, raw -> {
                if (castLeaving) return;
                String href = "";
                try {
                    JSONObject r = parseJsObject(raw);
                    href = r.optString("nx", "");
                } catch (Throwable ignored) {}
                CastService svc = CastService.peek();
                if (svc != null && CastService.isCasting()) svc.attachNextClue(href, page, ua);
            });
        } catch (Throwable ignored) {}
    }

    private void maybeRefreshNextAvailability(boolean force) {
        if (web == null || (!casting && !CastService.isCasting()) || castLeaving) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (!force && now - castNextQueryAt < 2500) return;
        castNextQueryAt = now;
        String js = "(function(){try{var target=null;"
                + "function walk(w,d){if(!w||d>6||target)return;try{if(typeof w.__agentosNextState==='function'){target=w;return;}}catch(e){}"
                + "try{for(var i=0;i<w.frames.length;i++){walk(w.frames[i],d+1);if(target)return;}}catch(e){}}"
                + "walk(window,0);if(!target){"
                + "var nx='';try{var mp=window.MacPlayer||{};var pa=window.player_aaaa||{};nx=mp.PlayLinkNext||pa.link_next||'';}catch(e){}"
                + "if(!nx){try{var m=location.pathname.match(/play\\/id\\/([0-9]+)\\/sid\\/([0-9]+)\\/nid\\/([0-9]+)/);if(m)nx='/index.php/vod/play/id/'+m[1]+'/sid/'+m[2]+'/nid/'+(parseInt(m[3],10)+1)+'.html';}catch(e){}}"
                + "if(!nx){try{var els=document.querySelectorAll('a[href],button,[role=button]');for(var i=0;i<els.length;i++){var el=els[i];var tx=(el.innerText||el.textContent||'').trim();if(/下一集|下集|下一话|next/i.test(tx)&&!el.disabled){nx='dom';break;}}}catch(e){}}"
                + "if(nx)return JSON.stringify({found:true,hasNext:true,busy:false,dbg:'generic'});"
                + "return JSON.stringify({found:false});}var st=null;"
                + "try{st=target.__agentosNextState();}catch(e){}st=st||{};"
                + "return JSON.stringify({found:true,hasNext:!!st.hasNext,busy:!!st.busy,dbg:String(st.dbg||'')});"
                + "}catch(e){return JSON.stringify({found:false});}})()";
        try {
            web.evaluateJavascript(js, raw -> {
                if (castLeaving) return;
                boolean avail = false;
                try {
                    JSONObject r = parseJsObject(raw);
                    boolean found = r.optBoolean("found", false);
                    boolean hasNext = r.optBoolean("hasNext", false);
                    boolean busy = r.optBoolean("busy", false);
                    String dbg = r.optString("dbg", "");
                    avail = found && hasNext && !busy && !dbg.contains("nonext");
                } catch (Throwable ignored) {
                }
                CastService svc = CastService.peek();
                if (svc != null && CastService.isCasting()) {
                    svc.setPageNextAvailable(avail);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void checkMediaChanged() {
        checkMediaChanged(false, 0);
    }

    private void checkMediaChanged(final boolean autoNext, final int reqGen) {
        if ((!casting && !CastService.isCasting()) || castLeaving || web == null) {
            if (autoNext) failAutoNext("页面不可用，已停止投屏并回到本地播放");
            return;
        }
        if (autoNext && (!castAutoNextInFlight || castAutoNextReqGen != reqGen)) return;
        final String oldSource = castSourceUrl == null ? "" : castSourceUrl;
        try {
            web.evaluateJavascript(CAPTURE_AND_HOOKS_JS, raw -> {
                if ((!casting && !CastService.isCasting()) || castLeaving) {
                    if (autoNext) failAutoNext("页面已离开，已停止投屏并回到本地播放");
                    return;
                }
                if (autoNext && (!castAutoNextInFlight || castAutoNextReqGen != reqGen)) return;
                try {
                    JSONObject o = parseJsObject(raw);
                    DlnaSender.MediaInfo info = mediaInfoFrom(o);
                    String picked = "";
                    String kind = "";
                    for (String u : info.candidates) {
                        if (!isHttpMedia(u)) continue;
                        String k = CastMediaProxy.kindForUrl(u);
                        if (!k.isEmpty()) {
                            picked = u;
                            kind = k;
                            break;
                        }
                    }
                    if (picked.isEmpty() && isHttpMedia(info.url)) {
                        String k = CastMediaProxy.kindForUrl(info.url);
                        if (!k.isEmpty()) {
                            picked = info.url;
                            kind = k;
                        }
                    }
                    if (picked.isEmpty()) {
                        if (autoNext) {
                            failAutoNext("获取下一集失败：未捕获到受支持的片源，已停止投屏并回到本地播放");
                            return;
                        }
                        String rawNew = info.url == null ? "" : info.url;
                        if (!rawNew.isEmpty() && !rawNew.startsWith("blob:")
                                && !rawNew.equals(oldSource)) {
                            CastService svc = CastService.peek();
                            if (svc != null && CastService.isCasting()) {
                                svc.failFromUi("新片源格式暂不支持投屏");
                            }
                        }
                        return;
                    }
                    if (picked.equals(oldSource)) {
                        if (autoNext) {
                            failAutoNext("获取下一集失败：播放器未切换片源，已停止投屏并回到本地播放");
                        }
                        return;
                    }
                    if (info.title == null || info.title.trim().isEmpty()) {
                        info.title = "AgentOS 投屏";
                    }
                    info.url = picked;
                    info.kind = kind;
                    if (autoNext) {
                        castAutoNextInFlight = false;
                        castAutoNextReqGen = 0;
                        castAutoNextNavPending = false;
                        castAutoNextNavUrl = "";
                        cancelCastAutoNextTimeout();
                        castAutoNextActive = true;
                    }
                    switchCastTo(info, autoNext, reqGen);
                } catch (Throwable e) {
                    if (autoNext) failAutoNext("获取下一集失败：解析播放信息异常，已停止投屏并回到本地播放");
                }
            });
        } catch (Throwable e) {
            if (autoNext) failAutoNext("获取下一集失败：读取页面异常，已停止投屏并回到本地播放");
        }
    }

    private void invokePlayerGoNext(final boolean manual) {
        if (web == null) {
            if (manual) {
                castManualNextWaiting = false;
                cancelCastManualNextTimeout();
                toast("当前页面不可用");
            } else {
                failAutoNext("页面不可用，已停止投屏并回到本地播放");
            }
            return;
        }
        String js = "(function(){try{var target=null;"
                + "function walk(w,d){if(!w||d>6||target)return;try{if(typeof w.__agentosGoNext==='function'){target=w;return;}}catch(e){}"
                + "try{for(var i=0;i<w.frames.length;i++){walk(w.frames[i],d+1);if(target)return;}}catch(e){}}"
                + "walk(window,0);if(!target)return JSON.stringify({ok:false,error:'nofn'});"
                + "try{target.__agentosGoNext();}catch(e){return JSON.stringify({ok:false,error:String(e&&e.message||e)});}"
                + "return JSON.stringify({ok:true});}catch(e){return JSON.stringify({ok:false,error:String(e)});}})()";
        try {
            web.evaluateJavascript(js, raw -> {
                try {
                    JSONObject r = parseJsObject(raw);
                    if (r.optBoolean("ok", false)) return;
                    String err = r.optString("error", "");
                    if (manual) {
                        castManualNextWaiting = false;
                        cancelCastManualNextTimeout();
                        toast("没找到下一集入口：" + (err.isEmpty() ? "页面不支持" : err));
                        maybeRefreshNextAvailability(true);
                    } else {
                        // 3.5.127：页面没有 __agentosGoNext（非 dplayer/非标准播放器）时走页面级兜底
                        Log.i("SiteView", "auto-next __agentosGoNext unavailable: " + err + ", trying page fallback");
                        tryAutoNextFallback(castAutoNextReqGen, err.isEmpty() ? "nofn" : err);
                    }
                } catch (Throwable e) {
                    if (!manual) failAutoNext("获取下一集失败：调用播放器异常，已停止投屏并回到本地播放");
                }
            });
        } catch (Throwable e) {
            if (manual) {
                castManualNextWaiting = false;
                cancelCastManualNextTimeout();
                toast("获取下一集失败");
            } else {
                failAutoNext("获取下一集失败：调用播放器异常，已停止投屏并回到本地播放");
            }
        }
    }

    private void startAutoNextRequest(int reqGen) {
        if ((!casting && !CastService.isCasting()) || castLeaving) return;
        if (castAutoNextInFlight && castAutoNextReqGen == reqGen) return;
        castAutoNextInFlight = true;
        castAutoNextReqGen = reqGen;
        castAutoNextActive = true;
        castAutoNextFallbackTried = false;
        castAutoNextNavPending = false;
        castAutoNextNavUrl = "";
        castManualNextWaiting = false;
        cancelCastManualNextTimeout();
        if (castAutoNextTimeoutRunnable != null) castUi.removeCallbacks(castAutoNextTimeoutRunnable);
        castAutoNextTimeoutRunnable = () -> {
            if (castAutoNextInFlight && castAutoNextReqGen == reqGen) {
                queryNextStateAndFail(reqGen);
            }
        };
        castUi.postDelayed(castAutoNextTimeoutRunnable, 7000);
        Log.i("SiteView", "auto-next request gen=" + reqGen + " casting=" + casting);
        invokePlayerGoNext(false);
    }

    private void queryNextStateAndFail(final int reqGen) {
        if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
        if (web == null) {
            failAutoNext("获取下一集超时，已停止投屏并回到本地播放");
            return;
        }
        String js = "(function(){try{var target=null;"
                + "function walk(w,d){if(!w||d>6||target)return;try{if(typeof w.__agentosNextState==='function'){target=w;return;}}catch(e){}"
                + "try{for(var i=0;i<w.frames.length;i++){walk(w.frames[i],d+1);if(target)return;}}catch(e){}}"
                + "walk(window,0);if(!target)return JSON.stringify({found:false});var st=null;"
                + "try{st=target.__agentosNextState();}catch(e){}return JSON.stringify({found:true,st:st||{}});"
                + "}catch(e){return JSON.stringify({found:false,error:String(e)});}})()";
        try {
            web.evaluateJavascript(js, raw -> {
                if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
                String msg = "获取下一集超时，已停止投屏并回到本地播放";
                try {
                    JSONObject r = parseJsObject(raw);
                    JSONObject st = r.optJSONObject("st");
                    if (st != null) {
                        boolean hasNext = st.optBoolean("hasNext", true);
                        String dbg = st.optString("dbg", "");
                        boolean busy = st.optBoolean("busy", false);
                        if (!hasNext || dbg.contains("nonext")) {
                            msg = "当前已是最后一集或没有下一集，已停止投屏并回到本地播放";
                        } else if (busy) {
                            msg = "播放器正在切换，未能自动连播下一集，已停止投屏并回到本地播放";
                        }
                    }
                } catch (Throwable ignored) {
                }
                failAutoNext(msg);
            });
        } catch (Throwable e) {
            failAutoNext("获取下一集超时，已停止投屏并回到本地播放");
        }
    }

    private void failAutoNext(String msg) {
        if (!castAutoNextInFlight) return;
        castAutoNextInFlight = false;
        castAutoNextReqGen = 0;
        castAutoNextFallbackTried = false;
        castAutoNextNavPending = false;
        castAutoNextNavUrl = "";
        castManualNextWaiting = false;
        cancelCastAutoNextTimers();
        Log.i("SiteView", "auto-next failed: " + msg);
        CastService svc = CastService.peek();
        if (svc != null && CastService.isCasting()) {
            svc.autoNextFailed(msg);
        } else {
            clearCastLocalUi();
            showCastDialog("投屏已结束", msg + "\n已切回本地播放。");
        }
    }

    /** 3.5.127：__agentosGoNext 不可用、notdirect/nonext 或超时前的页面级兜底 */
    private void tryAutoNextFallback(final int reqGen, final String reason) {
        if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
        if (castAutoNextFallbackTried) {
            failAutoNext("当前页面播放器不支持自动连播（"
                    + (reason == null || reason.isEmpty() ? "无下一集入口" : reason)
                    + "），已停止投屏并回到本地播放");
            return;
        }
        castAutoNextFallbackTried = true;
        if (web == null) {
            failAutoNext("页面不可用，无法自动连播下一集，已停止投屏并回到本地播放");
            return;
        }
        Log.i("SiteView", "auto-next fallback probe gen=" + reqGen + " reason=" + reason);
        try {
            web.evaluateJavascript(GENERIC_NEXT_PROBE_JS, raw -> {
                if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
                try {
                    JSONObject r = parseJsObject(raw);
                    boolean ok = r.optBoolean("ok", false);
                    String mode = r.optString("mode", "");
                    String nextUrl = r.optString("nextUrl", "");
                    if (ok && "nav".equals(mode) && !nextUrl.isEmpty()) {
                        String curUrl = web == null ? "" : String.valueOf(web.getUrl());
                        String curHost = Uri.parse(curUrl).getHost();
                        String nHost = Uri.parse(nextUrl).getHost();
                        if (curHost != null && nHost != null && !curHost.equalsIgnoreCase(nHost)) {
                            failAutoNext("下一集地址不是当前站点，已停止投屏并回到本地播放");
                            return;
                        }
                        if (nextUrl.equals(curUrl)) {
                            failAutoNext("下一集地址与当前页面相同，未找到下一集，已停止投屏并回到本地播放");
                            return;
                        }
                        castAutoNextNavPending = true;
                        castAutoNextNavUrl = nextUrl;
                        cancelCastAutoNextTimeout();
                        final int g = reqGen;
                        castAutoNextTimeoutRunnable = () -> {
                            if (castAutoNextInFlight && castAutoNextReqGen == g) {
                                failAutoNext("自动跳转下一集超时，未捕获到新的投屏片源，已停止投屏并回到本地播放");
                            }
                        };
                        castUi.postDelayed(castAutoNextTimeoutRunnable, 14000);
                        Log.i("SiteView", "auto-next fallback navigate to " + nextUrl);
                        web.loadUrl(nextUrl);
                        return;
                    }
                    if (ok && "click".equals(mode)) {
                        Log.i("SiteView", "auto-next fallback clicked next control label=" + r.optString("label", ""));
                        cancelCastAutoNextTimeout();
                        final int g = reqGen;
                        castAutoNextTimeoutRunnable = () -> {
                            if (castAutoNextInFlight && castAutoNextReqGen == g) {
                                failAutoNext("点击页面下一集后未捕获到新的投屏片源，已停止投屏并回到本地播放");
                            }
                        };
                        castUi.postDelayed(castAutoNextTimeoutRunnable, 9000);
                        pollAutoNextFallbackCapture(reqGen, 0);
                        return;
                    }
                    String err = r.optString("error", "");
                    if ("nonext".equals(err) || "nonext".equals(reason)) {
                        failAutoNext("当前已是最后一集或页面没有下一集入口，已停止投屏并回到本地播放");
                    } else {
                        failAutoNext("当前页面不支持自动连播（" + (err.isEmpty() ? reason : err)
                                + "），未找到下一集入口，已停止投屏并回到本地播放");
                    }
                } catch (Throwable e) {
                    failAutoNext("获取下一集失败：解析下一集入口异常，已停止投屏并回到本地播放");
                }
            });
        } catch (Throwable e) {
            failAutoNext("获取下一集失败：无法读取页面下一集入口，已停止投屏并回到本地播放");
        }
    }

    /** 3.5.127：兜底跳转/点击后轮询捕获新媒体；仅在发现不同且受支持片源后切换投屏 */
    private void pollAutoNextFallbackCapture(final int reqGen, final int attempt) {
        if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
        if (web == null) {
            failAutoNext("页面不可用，已停止投屏并回到本地播放");
            return;
        }
        try {
            web.evaluateJavascript(CAPTURE_AND_HOOKS_JS, raw -> {
                if (!castAutoNextInFlight || castAutoNextReqGen != reqGen) return;
                try {
                    JSONObject o = parseJsObject(raw);
                    DlnaSender.MediaInfo info = mediaInfoFrom(o);
                    String oldSource = castSourceUrl == null ? "" : castSourceUrl;
                    String picked = "";
                    String kind = "";
                    for (String u : info.candidates) {
                        if (!isHttpMedia(u)) continue;
                        String k = CastMediaProxy.kindForUrl(u);
                        if (!k.isEmpty()) { picked = u; kind = k; break; }
                    }
                    if (picked.isEmpty() && isHttpMedia(info.url)) {
                        String k = CastMediaProxy.kindForUrl(info.url);
                        if (!k.isEmpty()) { picked = info.url; kind = k; }
                    }
                    if (!picked.isEmpty() && !picked.equals(oldSource)) {
                        String titleText = info.title == null ? "" : info.title.trim();
                        if (titleText.isEmpty()) {
                            titleText = castTitle == null ? "" : castTitle.trim();
                        }
                        if (titleText.isEmpty()) titleText = "AgentOS 投屏";
                        info.title = titleText;
                        info.url = picked;
                        info.kind = kind;
                        cancelCastAutoNextTimeout();
                        castAutoNextNavPending = false;
                        castAutoNextNavUrl = "";
                        castAutoNextInFlight = false;
                        castAutoNextReqGen = 0;
                        castAutoNextActive = true;
                        Log.i("SiteView", "auto-next fallback captured new media attempt=" + attempt + " kind=" + kind + " url=" + picked);
                        switchCastTo(info, true, reqGen);
                        return;
                    }
                    if (attempt < 12) {
                        castUi.postDelayed(() -> pollAutoNextFallbackCapture(reqGen, attempt + 1), 700);
                    } else {
                        failAutoNext("已尝试页面下一集兜底，但未捕获到新的可投屏片源（可能是解析源或非标准播放器），已停止投屏并回到本地播放");
                    }
                } catch (Throwable e) {
                    if (attempt < 12) {
                        castUi.postDelayed(() -> pollAutoNextFallbackCapture(reqGen, attempt + 1), 700);
                    } else {
                        failAutoNext("获取下一集失败：解析新媒体信息异常，已停止投屏并回到本地播放");
                    }
                }
            });
        } catch (Throwable e) {
            failAutoNext("获取下一集失败：读取页面媒体异常，已停止投屏并回到本地播放");
        }
    }

    private void onCastNextClicked() {
        onCastNextClicked("panel");
    }

    private void onCastNextClicked(String source) {
        if ((!casting && !CastService.isCasting()) || castLeaving || web == null) {
            toast("当前没有投屏会话");
            return;
        }
        if (castAutoNextInFlight) {
            toast("正在自动连播下一集…");
            return;
        }
        if (castManualNextWaiting) {
            toast("正在获取下一集…");
            return;
        }
        castManualNextWaiting = true;
        cancelCastManualNextTimeout();
        castManualNextTimeoutRunnable = () -> {
            if (castManualNextWaiting) {
                castManualNextWaiting = false;
                toast("获取下一集超时");
            }
        };
        castUi.postDelayed(castManualNextTimeoutRunnable, 6000);
        Log.i("SiteView", "manual next requested source=" + source);
        invokePlayerGoNext(true);
    }

    private void switchCastTo(final DlnaSender.MediaInfo info) {
        switchCastTo(info, false, 0);
    }

    private void switchCastTo(final DlnaSender.MediaInfo info, final boolean autoNext, int reqGen) {
        if ((!casting && !CastService.isCasting()) || info == null
                || info.url == null || info.url.isEmpty()) {
            if (autoNext) failAutoNext("获取下一集失败：片源信息为空，已停止投屏并回到本地播放");
            return;
        }
        CastService svc = CastService.peek();
        if (svc == null || !CastService.isCasting()) {
            if (autoNext) failAutoNext("投屏会话已结束，已回到本地播放");
            else clearCastLocalUi();
            return;
        }
        castSourceUrl = info.url;
        castTitle = info.title == null ? "" : info.title;
        castPosMs = 0;
        castDurMs = Math.max(0, info.durationMs);
        castState = "TRANSITIONING";
        castEventsHint = "";
        castLastError = "";
        castAutoNextActive = autoNext;
        castAutoNextNavPending = false;
        castAutoNextNavUrl = "";
        castPageHasNext = false;
        if (castPanel != null) castPanel.setVisibility(View.VISIBLE);
        updateCastPanel();
        pauseLocalMedia();
        if (autoNext) svc.autoNextReady(info);
        else svc.switchMedia(info);
        castUi.postDelayed(() -> maybeRefreshNextAvailability(true), 900);
    }

    // ---------------- 本地播放器 JS 控制 ----------------

    private void pauseLocalMedia() {
        if (web == null) return;
        String js = "(function(){try{function walk(w,d){if(!w||d>6)return;try{var vs=w.document&&w.document.querySelectorAll('video');"
                + "if(vs){for(var i=0;i<vs.length;i++){try{vs[i].pause();}catch(e){}}}}catch(e){}"
                + "try{for(var j=0;j<w.frames.length;j++)walk(w.frames[j],d+1);}catch(e){}}walk(window,0);}catch(e){}})();";
        try {
            web.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    private void resumeLocalAt(long posMs) {
        if (web == null) return;
        long pos = Math.max(0, posMs);
        boolean doSeek = pos > 300;
        double sec = pos / 1000.0;
        String js = "(function(){try{var vids=[];function walk(w,d){if(!w||d>6)return;"
                + "try{var dc=w.document;if(dc){var vs=dc.querySelectorAll('video');for(var i=0;i<vs.length;i++)vids.push(vs[i]);}}catch(e){}"
                + "try{for(var j=0;j<w.frames.length;j++)walk(w.frames[j],d+1);}catch(e){}}walk(window,0);"
                + "if(!vids.length)return 'novideo';var best=null;"
                + "for(var k=0;k<vids.length;k++){var v=vids[k];if(!best||(v.readyState||0)>(best.readyState||0))best=v;}"
                + (doSeek ? "try{if(isFinite(best.duration)&&(best.duration<=0||" + fmtSec(sec)
                + "<best.duration-1))best.currentTime=" + fmtSec(sec) + ";}catch(e){}" : "")
                + "try{var p=best.play();if(p&&p.catch)p.catch(function(){});}catch(e){}return 'ok';}catch(e){return 'err';}})()";
        try {
            web.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    private static String fmtSec(double sec) {
        return String.format(Locale.US, "%.3f", sec);
    }

    private static String fmtTime(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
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
