const CDP = 'http://127.0.0.1:9222';
const TARGET = process.argv[2] || 'http://127.0.0.1:8080/index.php/vod/play/id/115950/sid/1/nid/1.html';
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
  return JSON.stringify({
    href:location.href.replace('http://127.0.0.1:8080',''),
    dbg:w?w.__macNextDbg:null,
    nid:(window.player_aaaa&&player_aaaa.nid)||(window.MacPlayer&&MacPlayer.Nid)||null,
    mpUrl:(window.MacPlayer&&MacPlayer.PlayUrl||'').slice(0,52),
    vsrc:v?(v.src||'').slice(0,20):'',
    dur:v?(isFinite(v.duration)?Math.round(v.duration):v.duration):null,
    t:v?Math.round(v.currentTime):null,
    paused:v?v.paused:null
  });
})()`;
const fire = (tag) => ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  if(!f) return 'noframe';
  var v=f.contentDocument.querySelector('video');
  if(!v) return 'novideo';
  v.dispatchEvent(new Event('ended'));
  return '${tag}';
})()`);
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
await new Promise((res) => setTimeout(res, 10000));
console.log('before ' + await ev(probe));
console.log('fire1 ' + await fire('fired1'));
await new Promise((res) => setTimeout(res, 5000));
console.log('after1 ' + await ev(probe));
console.log('fire2 ' + await fire('fired2'));
await new Promise((res) => setTimeout(res, 5000));
console.log('after2 ' + await ev(probe));
ws.close(); process.exit(0);