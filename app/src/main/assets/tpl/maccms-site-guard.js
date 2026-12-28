/* AGENTOS-SITE-GUARD 2026122801
   maccms 本地站不提供账号/会员/充值/邀请体系：把残留的会员入口与弹窗在渲染时兜底清掉。
   PHP 模板、nginx 路由和 App 的 MaccmsSiteGuard 会同时处理；这里的脚本是最后一层保险，
   即使模板被换皮肤/重装/缓存回退，也能保证页面里看不到会员入口。 */
(function () {
  if (window.__agentosSiteGuard === '2026122801') return;
  window.__agentosSiteGuard = '2026122801';
  var SEL = [
    '.head_user .mac_user',
    '.head_user .mac-notify-bell',
    '.mac-notify-bell',
    '.mac-notify-bell__dropdown',
    'a.np2-top__user',
    '.np2-top__user-dd',
    '.np2-user-dd__menu',
    '.bottom-nav-item[data-bnav-user="1"]',
    '.share-drop-wrap',
    '.invite-share-panel',
    '.invite-vip-note',
    '#recharge-overlay',
    '.recharge-modal',
    '.popedom-upgrade-gate',
    '.player_showtry',
    '.player_popeom'
  ].join(',');
  var MEMBER_RE = /(^|\/)(?:index\.php\/)?(?:user|vip|pay|invite|recharge)(?:\/|$|\?|\.)/i;
  var MEMBER_PAGE_RE = /(^|\/)(?:index\.php\/)?(?:user|vip|pay|invite|recharge)(?:\/|$)/i;

  function isMemberHref(h) {
    h = String(h || '').trim();
    if (!h || h === '#' || h.indexOf('javascript:') === 0) return false;
    return /(^|\/)(?:index\.php\/)?(?:user|vip|pay|invite)(?:\/|$|\?|\.)/i.test(h) ||
      /(^|\/)(?:user)\/(?:index|notify|login|register|reg|invite|pay|buy|upgrade|benefits|recharge|mall|orders|reward|checkin|cash|cards|favs|plays|downs|plog|dynamics)/i.test(h);
  }

  function removeNode(n) {
    try {
      if (!n) return;
      if (n.classList && n.classList.contains('bottom-nav-item')) { n.remove(); return; }
      if (n.classList && (n.classList.contains('mac-notify-bell') ||
          n.classList.contains('mac_user') ||
          n.classList.contains('share-drop-wrap') ||
          n.classList.contains('invite-share-panel'))) {
        var li = n.closest ? n.closest('li.top_ico') : null;
        (li || n).remove();
        return;
      }
      n.style.setProperty('display', 'none', 'important');
      n.style.setProperty('visibility', 'hidden', 'important');
    } catch (e) {}
  }

  function clean() {
    try {
      /* 被缓存的旧链接/旧页落到会员中心、登录页、充值/邀请页：直接回首页 */
      if (MEMBER_PAGE_RE.test(location.pathname || '') || /会员中心|用户登录|登录\s*\/\s*注册/.test(document.title || '')) {
        if (!window.__agentosGuardRedir) {
          window.__agentosGuardRedir = 1;
          location.replace(location.origin + '/');
        }
        return;
      }
      var nodes = document.querySelectorAll(SEL);
      for (var i = 0; i < nodes.length; i++) removeNode(nodes[i]);
      var as = document.querySelectorAll('a[href]');
      for (var j = 0; j < as.length; j++) {
        var a = as[j];
        if (isMemberHref(a.getAttribute('href'))) {
          var chrome = a.closest ? a.closest('#topnav,.head_user,.head_box,#bottomNav,.foot,.np2-top,.share-drop-wrap,.popedom-upgrade-gate,.recharge-modal,.mac-notify-bell') : null;
          if (chrome) {
            var li2 = a.closest('li.top_ico');
            (li2 || a).remove();
          } else {
            a.style.setProperty('display', 'none', 'important');
            a.setAttribute('data-agentos-blocked', '1');
          }
        }
      }
    } catch (e) {}
  }

  clean();
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', clean);
  window.addEventListener('load', clean);
  setTimeout(clean, 300);
  setTimeout(clean, 1200);
  try {
    new MutationObserver(function () {
      clearTimeout(window.__agentosGuardTimer);
      window.__agentosGuardTimer = setTimeout(clean, 60);
    }).observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
  document.addEventListener('click', function (ev) {
    try {
      var el = ev.target && ev.target.closest ? ev.target.closest('a[href],button,[data-href]') : null;
      if (!el) return;
      var h = el.getAttribute('href') || el.getAttribute('data-href') || '';
      if (isMemberHref(h) || (el.closest && el.closest('.popedom-upgrade-gate,.recharge-modal,#recharge-overlay,.share-drop-wrap,.mac-notify-bell,.player_popeom'))) {
        ev.preventDefault();
        ev.stopPropagation();
      }
    } catch (e) {}
  }, true);
})();