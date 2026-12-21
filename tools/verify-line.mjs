const CDP = 'http://127.0.0.1:9222';
const TARGET = process.argv[2] || 'http://192.168.0.14:8091/index.php/vod/play/id/100500/sid/1/nid/1.html';
const r = await fetch(CDP + '/json/new?' + encodeURIComponent(TARGET), { method: 'PUT' });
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
const probe = `(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var w=f?f.contentWindow:null, v=w?w.document.querySelector('video'):null;
  var lf=w?w.document.getElementById('mac-line-float'):null;
  var lp=w?w.document.getElementById('mac-line-panel'):null;
  var grid=w?w.document.getElementById('mac-line-grid'):null;
  return JSON.stringify({
    href:location.href.replace(location.origin,''),
    sid:(window.player_aaaa&&player_aaaa.sid)||null,
    nid:(window.player_aaaa&&player_aaaa.nid)||null,
    bodyFull:(document.body.className||'').indexOf('mac-play-web-fullscreen')>=0,
    lineFloat:!lf?'none':(lf.style.display||'visible'),
    linePanel:!lp?'none':(lp.style.display||'shown'),
    lineItems:grid?Array.from(grid.children).map(function(c){return c.textContent}).join(' | '):'',
    src:v?(v.currentSrc||v.src||'').slice(-42):null,
    dur:v?(isFinite(v.duration)?Math.round(v.duration):v.duration):null,
    t:v?Math.round(v.currentTime):null,
    paused:v?v.paused:null,
    dbg:w?w.__macNextDbg:null
  });
})()`;
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
await new Promise((res) => setTimeout(res, 9000));
console.log('load    ' + await ev(probe));
console.log('fs      ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  if(!f) return 'noiframe';
  document.body.classList.add('mac-play-web-fullscreen');
  return 'marked';
})()`));
await new Promise((res) => setTimeout(res, 1800));
console.log('float   ' + await ev(probe));
console.log('open    ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var lf=f.contentDocument.getElementById('mac-line-float');
  if(!lf) return 'nofloat';
  lf.click(); return 'clicked';
})()`));
await new Promise((res) => setTimeout(res, 1200));
console.log('panel   ' + await ev(probe));
console.log('switch  ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var g=f.contentDocument.getElementById('mac-line-grid');
  if(!g) return 'nogrid';
  var cand=null;
  for(var i=0;i<g.children.length;i++){ if(g.children[i].textContent.indexOf('（当前）')<0){ cand=g.children[i]; break; } }
  if(!cand) return 'only-current';
  cand.click(); return 'clicked:'+cand.textContent;
})()`));
await new Promise((res) => setTimeout(res, 20000));
console.log('after1  ' + await ev(probe));
await new Promise((res) => setTimeout(res, 8000));
console.log('after2  ' + await ev(probe));
ws.close(); process.exit(0);
