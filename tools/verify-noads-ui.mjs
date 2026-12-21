const CDP = 'http://127.0.0.1:9222';
const PLAY = 'http://127.0.0.1:8080/index.php/vod/play/id/100500/sid/1/nid/1.html';
const fs = await import('node:fs');
const r = await fetch(CDP + '/json/new?' + encodeURIComponent(PLAY), { method: 'PUT' });
const t = await r.json();
const ws = new WebSocket(t.webSocketDebuggerUrl);
let seq = 0; const pend = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } };
await new Promise((res) => { ws.onopen = res; });
const send = (method, params = {}) => new Promise((res) => { const i = ++seq; pend.set(i, res); ws.send(JSON.stringify({ id: i, method, params })); });
const ev = async (expr) => {
  const m = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
  if (m.result && m.result.exceptionDetails) return 'ERR ' + JSON.stringify(m.result.exceptionDetails.text);
  return m.result && m.result.result ? m.result.result.value : null;
};
await send('Page.enable'); await send('Runtime.enable');
await send('Emulation.setDeviceMetricsOverride', { width: 412, height: 900, deviceScaleFactor: 2, mobile: true });
await send('Page.navigate', { url: PLAY });
await new Promise((res) => setTimeout(res, 10000));
console.log('social ' + await ev(`(function(){
  var s=document.querySelector('.play-but-social');
  return s ? getComputedStyle(s).display : 'no-element';
})()`));
console.log('chatBtn ' + await ev(`(function(){
  var b=document.querySelector('.mac-play-chat-launch');
  if(!b) return 'no-btn';
  var r=b.getBoundingClientRect();
  return getComputedStyle(b.parentNode).display + ' / w=' + Math.round(r.width);
})()`));
console.log('visibleAuth ' + await ev(`(function(){
  var out=[], all=document.querySelectorAll('a,button,div');
  for(var i=0;i<all.length;i++){
    var el=all[i], tx=(el.textContent||'').trim();
    if(tx.length>16) continue;
    if(/^(请先登录|去登录|登录|注册|会员登录)$/.test(tx)){
      var r=el.getBoundingClientRect();
      if(r.width>0&&r.height>0&&getComputedStyle(el).visibility!=='hidden'&&getComputedStyle(el).display!=='none') out.push(tx+'@'+Math.round(r.x)+','+Math.round(r.y));
    }
  }
  return out.join(' ; ') || 'none';
})()`));
const shot = await send('Page.captureScreenshot', { format: 'png' });
if (shot.result && shot.result.data) {
  fs.writeFileSync('D:/work/virtual/artifacts/3.4.50/docker-play.png', Buffer.from(shot.result.data, 'base64'));
  console.log('shot ok');
}
ws.close(); process.exit(0);