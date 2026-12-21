const CDP = 'http://127.0.0.1:9222';
const TARGET = process.argv[2] || 'http://127.0.0.1:8080/index.php/vod/play/id/115960/sid/1/nid/1.html';
const r = await fetch(CDP + '/json/new?' + encodeURIComponent(TARGET), { method: 'PUT' });
const t = await r.json();
const ws = new WebSocket(t.webSocketDebuggerUrl);
let seq = 0; const pend = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } };
await new Promise((res) => { ws.onopen = res; });
const send = (method, params = {}) => new Promise((res) => { const i = ++seq; pend.set(i, res); ws.send(JSON.stringify({ id: i, method, params })); });
const ev = async (expr) => {
  const m = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
  if (m.result && m.result.exceptionDetails) return 'ERR ' + JSON.stringify(m.result.exceptionDetails);
  return m.result && m.result.result ? m.result.result.value : null;
};
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: TARGET });
for (const wait of [6000, 6000, 6000]) {
  await new Promise((res) => setTimeout(res, wait));
  const info = await ev(`(function(){
    var out={href:location.href, iframes:[], videos:0};
    var all=document.querySelectorAll('iframe');
    for(var i=0;i<all.length;i++){
      var f=all[i];
      var o={src:(f.src||'').slice(0,90), rs:null, vids:0};
      try{ o.rs=f.contentDocument?f.contentDocument.readyState:'x'; o.vids=f.contentDocument?f.contentDocument.querySelectorAll('video').length:0; }catch(e){ o.rs='x-origin'; }
      out.iframes.push(o);
      if(o.vids) out.videos+=o.vids;
    }
    try{
      out.mp={url:(MacPlayer.PlayUrl||'').slice(0,60), next:(MacPlayer.PlayUrlNext||'').slice(0,60), link:(MacPlayer.PlayLinkNext||'').slice(0,60)};
    }catch(e){ out.mp='no'; }
    return JSON.stringify(out);
  })()`);
  console.log('probe ' + info);
}
ws.close(); process.exit(0);