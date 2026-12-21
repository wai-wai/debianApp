const CDP = 'http://127.0.0.1:9222';
const HOME = 'http://127.0.0.1:8080/';
const PLAY = 'http://127.0.0.1:8080/index.php/vod/play/id/100500/sid/1/nid/1.html';

async function open(url) {
  const r = await fetch(CDP + '/json/new?' + encodeURIComponent(url), { method: 'PUT' });
  const t = await r.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  let seq = 0; const pend = new Map();
  ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } };
  await new Promise((res) => { ws.onopen = res; });
  const send = (method, params = {}) => new Promise((res) => { const i = ++seq; pend.set(i, res); ws.send(JSON.stringify({ id: i, method, params })); });
  const ev = async (expr) => {
    const m = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
    if (m.result && m.result.exceptionDetails) return 'ERR ' + JSON.stringify((m.result.exceptionDetails.exception && m.result.exceptionDetails.exception.description) || m.result.exceptionDetails.text);
    return m.result && m.result.result ? m.result.result.value : null;
  };
  await send('Page.enable'); await send('Runtime.enable');
  await send('Page.navigate', { url });
  return { ws, send, ev };
}

// 1) 首页：登录入口必须被隐藏
{
  const { ws, ev } = await open(HOME);
  await new Promise((r) => setTimeout(r, 6000));
  console.log('login-hidden ' + await ev(`(function(){
    var els = document.querySelectorAll('a.np2-top__user, .np2-top__user-dd');
    if(!els.length) return 'no-element';
    var out=[];
    for(var i=0;i<els.length;i++){ out.push(getComputedStyle(els[i]).display); }
    return els.length + ' => ' + out.join(',');
  })()`));
  console.log('head-user   ' + await ev(`(function(){
    var ul=document.querySelectorAll('.head_user ul');
    if(!ul.length) return 'none';
    var r=[];
    for(var i=0;i<ul.length;i++){
      var lis=ul[i].children;
      for(var j=0;j<lis.length;j++){
        var a=lis[j].querySelector('a');
        r.push((lis[j].className||'')+':'+(a?a.getAttribute('title')||a.getAttribute('data-title')||'':'')+':'+(a?a.getAttribute('href'):''));
      }
    }
    return r.join(' | ');
  })()`));
  ws.close();
}

// 2) 播放页：写一条进度 + 片名，然后回首页点「播放记录」
{
  const { ws, ev } = await open(PLAY);
  await new Promise((r) => setTimeout(r, 11000));
  console.log('seed ' + await ev(`(function(){
    var all=document.querySelectorAll('iframe'), f=null;
    for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
    if(!f) return 'noiframe';
    var w=f.contentWindow, v=w.document.querySelector('video');
    if(v) v.currentTime = 420;
    return 'seek420 ' + (v? v.currentTime : 'novideo');
  })()`));
  await new Promise((r) => setTimeout(r, 8000));
  console.log('store ' + await ev(`(function(){
    var all=document.querySelectorAll('iframe'), f=null;
    for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
    var ls=f.contentWindow.localStorage, out=[];
    for(var i=0;i<ls.length;i++){ var k=ls.key(i); if(k.indexOf('macprog:')===0||k.indexOf('macmeta:')===0) out.push(k+'='+ls.getItem(k)); }
    return out.join(' ; ') || 'empty';
  })()`));
  ws.close();
}

// 3) 回首页点「播放记录」，看面板
{
  const { ws, send, ev } = await open(HOME);
  await new Promise((r) => setTimeout(r, 6000));
  console.log('click ' + await ev(`(function(){
    var a=document.querySelector('.head_user .mac_head_plays');
    if(!a) return 'no-entry';
    a.click();
    return 'clicked';
  })()`));
  await new Promise((r) => setTimeout(r, 800));
  console.log('panel ' + await ev(`(function(){
    var p=document.getElementById('mac-continue-panel');
    if(!p) return 'nopanel';
    var as=p.querySelectorAll('a[data-mc]');
    var txt=[]; for(var i=0;i<as.length;i++){ txt.push(as[i].textContent.trim()+' -> '+as[i].getAttribute('href')); }
    return as.length + ' item(s): ' + txt.join(' || ');
  })()`));
  const shot = await send('Page.captureScreenshot', { format: 'png' });
  if (shot.result && shot.result.data) {
    const fs = await import('node:fs');
    fs.writeFileSync('D:/work/virtual/artifacts/3.4.50/panel.png', Buffer.from(shot.result.data, 'base64'));
    console.log('shot saved');
  }
  ws.close();
}
process.exit(0);