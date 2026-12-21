// 3.4.42 验证：播完最后一秒，看播放器是否在原 iframe 内换到下一集（不整页跳转、不丢全屏）
const CDP = 'http://127.0.0.1:9222';
const TARGET = process.argv[2] || 'http://127.0.0.1:8080/index.php/vod/play/id/115960/sid/1/nid/1.html';

const r = await fetch(CDP + '/json/new?' + encodeURIComponent(TARGET), { method: 'PUT' });
const t = await r.json();
const ws = new WebSocket(t.webSocketDebuggerUrl);
let seq = 0;
const pend = new Map();
ws.onmessage = (e) => {
  const m = JSON.parse(e.data);
  if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); }
};
await new Promise((res) => { ws.onopen = res; });
const send = (method, params = {}) => new Promise((res) => { const i = ++seq; pend.set(i, res); ws.send(JSON.stringify({ id: i, method, params })); });
const ev = async (expr) => {
  const m = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
  if (m.result && m.result.exceptionDetails) return 'ERR ' + JSON.stringify(m.result.exceptionDetails.text);
  return m.result && m.result.result ? m.result.result.value : null;
};

await send('Page.enable');
await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
await new Promise((res) => setTimeout(res, 9000));

const probe = `(function(){
  var f=null, all=document.querySelectorAll('iframe');
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  if(!f) return JSON.stringify({frame:false});
  var w=f.contentWindow, d=w.dp, v=d&&d.video;
  return JSON.stringify({
    frame:true,
    hasDp:!!d,
    src:v?(v.src||'').slice(0,70):'',
    dur:v?v.duration:0,
    cur:v?v.currentTime:0,
    paused:v?v.paused:null,
    macGoNext:typeof w.macGoNext,
    href:location.href
  });
})()`;

console.log('state1 ' + await ev(probe));

// 跳到片尾前 2 秒并播放，让 ended 自然触发
console.log('seek ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'),f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  if(!f) return 'noframe';
  var w=f.contentWindow,d=w.dp,v=d.video;
  if(!isFinite(v.duration)||v.duration<5) return 'duration='+v.duration;
  v.currentTime = v.duration - 2;
  var p=v.play(); if(p&&p.catch) p.catch(function(){});
  return 'ok '+v.duration;
})()`));

await new Promise((res) => setTimeout(res, 9000));
console.log('state2 ' + await ev(probe));
ws.close();
process.exit(0);