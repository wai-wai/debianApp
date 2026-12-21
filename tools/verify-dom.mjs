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
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
await new Promise((res) => setTimeout(res, 9000));
console.log(JSON.stringify(await ev(`(function(){
  var pv=document.querySelector('#play_page .player_video');
  var any=document.querySelector('.player_video');
  var mp=document.querySelector('.MacPlayer');
  var ifr=document.querySelectorAll('iframe');
  var srcs=[]; for(var i=0;i<ifr.length;i++){srcs.push((ifr[i].getAttribute('src')||'').slice(0,60));}
  return {
    playPage:document.querySelectorAll('#play_page').length,
    pvInPlayPage:!!pv,
    anyPlayerVideo:!!any,
    anyPvCls:any?any.className:'',
    macPlayer:!!mp,
    macPlayerIframe:mp?mp.querySelectorAll('iframe').length:0,
    iframes:srcs,
    hasFsObj:!!window.MacPlayWebFullscreen,
    fsIframe:!!(window.MacPlayWebFullscreen&&window.MacPlayWebFullscreen.iframe),
    bodyCls:document.body.className
  };
})()`, null, 1)));
ws.close(); process.exit(0);