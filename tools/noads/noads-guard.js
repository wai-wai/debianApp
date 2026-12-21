(function(){
  if (window.__noadsGuard) return;
  window.__noadsGuard = 1;
  var BLOCK = /(maccms\.la|zhenduandashi|11166)/i;
  function hostOf(u){ try{ var a=document.createElement('a'); a.href=u; return a.host||''; }catch(e){ return ''; } }
  function sameHost(u){ var h=hostOf(u); return !h || h===location.host; }
  function rep(k,u,x){
    try{
      var q='/adcatch.php?k='+encodeURIComponent(k)+'&u='+encodeURIComponent(String(u).slice(0,300))
        +'&p='+encodeURIComponent(location.pathname)+'&x='+encodeURIComponent(String(x||'').slice(0,300));
      (new Image()).src=q;
    }catch(e){}
  }
  var _open = window.open;
  window.open = function(u){
    if (u && !sameHost(u)) { rep('open', u, (new Error()).stack||''); return null; }
    return _open.apply(window, arguments);
  };
  document.addEventListener('click', function(e){
    var t = e.target, a = null;
    while (t && t !== document) { if (t.tagName && t.tagName.toUpperCase()==='A' && t.href) { a = t; break; } t = t.parentNode; }
    if (a) { var h = hostOf(a.href); if (h && h !== location.host) { rep('click', a.href); e.preventDefault(); e.stopPropagation(); } }
  }, true);
  function scan(n){
    if (!n || !n.tagName) return;
    var t = n.tagName.toUpperCase();
    if (t !== 'SCRIPT' && t !== 'IFRAME') return;
    var src = n.src || (n.getAttribute && n.getAttribute('src')) || '';
    if (!src) return;
    if (!sameHost(src)) { rep('inject-'+t.toLowerCase(), src, (new Error()).stack||''); try{ n.parentNode.removeChild(n); }catch(e){} }
  }
  try{
    new MutationObserver(function(ms){
      for (var i=0;i<ms.length;i++){
        var nodes = ms[i].addedNodes;
        for (var j=0;j<nodes.length;j++){
          var n = nodes[j];
          if (n && n.tagName) scan(n);
          else if (n && n.childNodes) for (var k=0;k<n.childNodes.length;k++) scan(n.childNodes[k]);
        }
      }
    }).observe(document.documentElement, {childList:true, subtree:true});
  }catch(e){}
})();