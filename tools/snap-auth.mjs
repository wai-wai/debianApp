const CDP = 'http://127.0.0.1:9222';
const URLS = [
  ['b2-play', 'http://192.168.0.14:8091/index.php/vod/play/id/253/sid/1/nid/1.html'],
  ['b2-detail', 'http://192.168.0.14:8091/index.php/vod/detail/id/253.html'],
];
const fs = await import('node:fs');
for (const [name, url] of URLS) {
  const r = await fetch(CDP + '/json/new?' + encodeURIComponent(url), { method: 'PUT' });
  const t = await r.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  let seq = 0; const pend = new Map();
  ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } };
  await new Promise((res) => { ws.onopen = res; });
  const send = (method, params = {}) => new Promise((res) => { const i = ++seq; pend.set(i, res); ws.send(JSON.stringify({ id: i, method, params })); });
  const ev = async (expr) => {
    const m = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
    if (m.result && m.result.exceptionDetails) return 'ERR';
    return m.result && m.result.result ? m.result.result.value : null;
  };
  await send('Page.enable'); await send('Runtime.enable');
  await send('Emulation.setDeviceMetricsOverride', { width: 412, height: 900, deviceScaleFactor: 2, mobile: true });
  await send('Page.navigate', { url });
  await new Promise((res) => setTimeout(res, 9000));
  console.log(name + ' auth ' + await ev(`(function(){
    var out=[];
    var all=document.querySelectorAll('a,button');
    for(var i=0;i<all.length;i++){
      var el=all[i];
      var tx=(el.textContent||'').trim();
      var ti=el.getAttribute('title')||el.getAttribute('data-title')||'';
      var cl=el.className||'';
      if(/登录|登陆|会员|注册|VIP|vip/.test(tx+ti+cl)){
        var r=el.getBoundingClientRect();
        if(r.width>0&&r.height>0) out.push(cl.slice(0,40)+'|'+tx.slice(0,20)+'|'+ti+'|'+Math.round(r.x)+','+Math.round(r.y)+' '+Math.round(r.width)+'x'+Math.round(r.height));
      }
    }
    var inv=document.querySelector('[class*="invite"],[class*="vip"],[class*="recharge"]');
    return out.join(' ;; ') + (inv? ' [INV:'+inv.className+']' : '');
  })()`));
  const shot = await send('Page.captureScreenshot', { format: 'png' });
  if (shot.result && shot.result.data) {
    fs.writeFileSync('D:/work/virtual/artifacts/3.4.50/' + name + '.png', Buffer.from(shot.result.data, 'base64'));
    console.log(name + ' shot ok');
  }
  ws.close();
}
process.exit(0);