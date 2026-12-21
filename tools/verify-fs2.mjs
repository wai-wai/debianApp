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
const inFrame = (body) => `(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  if(!f) return 'noframe';
  var d=f.contentDocument, w=f.contentWindow;
  ${body}
})()`;
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
await new Promise((res) => setTimeout(res, 9000));
console.log('btns    ' + await ev(inFrame(`
  var names=[];
  d.querySelectorAll('.dplayer-icons-right [class*=full], .dplayer-icons-right button').forEach(function(b){names.push(b.className);});
  return JSON.stringify({btns:names, hasFullIn:!!d.querySelector('.dplayer-full-in-icon'), hasFull:!!d.querySelector('.dplayer-full-icon'), pc:(d.getElementById('playerCnt')||{}).className});
`)));
console.log('manual  ' + await ev(inFrame(`w.enterWebFullscreen ? (w.enterWebFullscreen(), 'called') : 'nofn'`)));
await new Promise((res) => setTimeout(res, 1200));
console.log('afterMan' + await ev(inFrame(`return JSON.stringify({pc:(d.getElementById('playerCnt')||{}).className, body:d.body.className});`)));
console.log('clickIn ' + await ev(inFrame(`var b=d.querySelector('.dplayer-full-in-icon'); if(!b) return 'none'; b.click(); return 'ok';`)));
await new Promise((res) => setTimeout(res, 1200));
console.log('afterClk' + await ev(inFrame(`return JSON.stringify({pc:(d.getElementById('playerCnt')||{}).className, body:d.body.className});`)));
ws.close(); process.exit(0);