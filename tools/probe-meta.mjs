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
  if (m.result && m.result.exceptionDetails) return 'ERR ' + JSON.stringify(m.result.exceptionDetails.exception || m.result.exceptionDetails.text);
  return m.result && m.result.result ? m.result.result.value : null;
};
await send('Page.enable'); await send('Runtime.enable');
await send('Page.navigate', { url: PLAY });
await new Promise((res) => setTimeout(res, 10000));
console.log('pa       ' + await ev(`(function(){
  var pa = window.player_aaaa || {};
  return JSON.stringify({ keys: Object.keys(pa), vod: pa.vod_data ? Object.keys(pa.vod_data) : null, name: pa.vod_data ? pa.vod_data.vod_name : null });
})()`));
console.log('clean    ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var ls=f.contentWindow.localStorage, del=[];
  for(var i=0;i<ls.length;i++){ var k=ls.key(i); if(k.indexOf('macprog:')===0||k.indexOf('macmeta:')===0) del.push(k); }
  del.forEach(function(k){ ls.removeItem(k); });
  return 'cleared ' + del.length;
})()`));
console.log('seek     ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var v=f.contentDocument.querySelector('video'); if(!v) return 'novideo';
  v.currentTime=300; return 't=' + v.currentTime;
})()`));
await new Promise((res) => setTimeout(res, 9000));
console.log('store    ' + await ev(`(function(){
  var all=document.querySelectorAll('iframe'), f=null;
  for(var i=0;i<all.length;i++){ if((all[i].src||'').indexOf('dplayer.html')>=0) f=all[i]; }
  var ls=f.contentWindow.localStorage, out=[];
  for(var i=0;i<ls.length;i++){ var k=ls.key(i); if(k.indexOf('macprog:')===0||k.indexOf('macmeta:')===0) out.push(k+'='+ls.getItem(k)); }
  return out.join(' ; ') || 'empty';
})()`));
ws.close(); process.exit(0);