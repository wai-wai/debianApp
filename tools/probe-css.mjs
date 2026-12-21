const CDP = 'http://127.0.0.1:9222';
const PLAY = 'http://127.0.0.1:8080/index.php/vod/play/id/100500/sid/1/nid/1.html';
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
await send('Page.navigate', { url: PLAY });
await new Promise((res) => setTimeout(res, 9000));
console.log('inline  ' + await ev(`(function(){
  var s=document.querySelector('.play-but-social');
  return s? (s.getAttribute('style')||'(none)') + ' | display=' + getComputedStyle(s).display : 'no';
})()`));
console.log('sheets  ' + await ev(`(function(){
  var out=[];
  for(var i=0;i<document.styleSheets.length;i++){
    var sh=document.styleSheets[i];
    var href=sh.href||'(inline)';
    var n=0, hit=0;
    try{ var rs=sh.cssRules; for(var k=0;k<rs.length;k++){ n++; var tx=rs[k].cssText||''; if(tx.indexOf('play-but-social')>=0) hit++; } }catch(e){ out.push(href+' ERR'); continue; }
    out.push(href.split('/').pop()+' rules='+n+' hit='+hit);
  }
  return out.join(' ;; ');
})()`));
ws.close(); process.exit(0);