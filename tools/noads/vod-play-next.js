/* 3.4.44：父页的「下集」和选集按钮原本是普通链接，点一下整页跳，
   全屏（网页全屏）随之作废。这里把它们改成在播放器 iframe 内原地换源：
   点一下只换 <video> 的地址，页面、全屏、滚动位置都不动。
   播放器里的「下集 ▶」浮标换集后也会回一条 switch_line_ok（带 nid），
   顺手把地址栏和「当前播放：第 N 集」那行字一起改掉。 */
(function (w, d) {
  'use strict';
  var PARENT_SRC = 'mac-play-parent';

  function playerIframe() {
    var mp = d.querySelector('.MacPlayer') || d.querySelector('#play_page');
    if (!mp) return null;
    var fr = mp.querySelectorAll('iframe');
    for (var i = 0; i < fr.length; i++) {
      var s = fr[i].getAttribute('src') || '';
      if (s.indexOf('dplayer.html') >= 0 || s.indexOf('videojs.html') >= 0) return fr[i];
    }
    return null;
  }

  function isEpisodeHref(href) {
    return /\/vod\/play\/id\/\d+\/sid\/\d+\/nid\/\d+\.html/.test(href);
  }

  function hrefOfNid(nid) {
    var m = /\/vod\/play\/id\/(\d+)\/sid\/(\d+)\/nid\/\d+\.html/.exec(w.location.pathname);
    if (!m || !nid) return '';
    return '/index.php/vod/play/id/' + m[1] + '/sid/' + m[2] + '/nid/' + nid + '.html';
  }

  function syncEpLabel(nid) {
    var n = parseInt(nid, 10);
    if (!n) return;
    var txt = '第' + (n < 10 ? '0' + n : String(n)) + '集';
    var nodes = d.querySelectorAll('div,span,p,h1,h2,h3,li');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (el.children && el.children.length > 4) continue;
      var s = el.textContent || '';
      if (s.indexOf('当前播放') < 0) continue;
      if (!/第\s*\d+\s*集/.test(s)) continue;
      el.innerHTML = el.innerHTML.replace(/第\s*\d+\s*集/, txt);
      return;
    }
  }

  var pending = '';
  w.addEventListener('message', function (ev) {
    if (!ev || ev.origin !== w.location.origin) return;
    var d2 = ev.data;
    if (!d2 || (d2.type !== 'switch_line_ok' && d2.type !== 'next_ok' && d2.type !== 'play_ok')) return;
    var href = pending || hrefOfNid(d2.nid);
    var nid = d2.nid || (href ? (/\/nid\/(\d+)\.html/.exec(href) || [])[1] : '');
    pending = '';
    if (href) {
      try {
        if (w.history && w.history.replaceState) w.history.replaceState(null, '', href);
      } catch (x) {}
    }
    syncEpLabel(nid);
  });

  d.addEventListener('click', function (e) {
    var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
    if (!a) return;
    var href = a.getAttribute('href') || '';
    var byNext = a.classList && a.classList.contains('js-play-link-next');
    if (!byNext && !isEpisodeHref(href)) return;
    if (!isEpisodeHref(href)) return;
    var fr = playerIframe();
    if (!fr || !fr.contentWindow) return;
    e.preventDefault();
    e.stopPropagation();
    pending = href;
    try {
      fr.contentWindow.postMessage({ source: PARENT_SRC, type: 'switch_next', href: href }, w.location.origin);
    } catch (x) {}
  }, true);
})(window, document);