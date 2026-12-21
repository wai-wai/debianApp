function macGoNext() {
		if (macNextBusy) return;
		var pa0 = (parent && parent.player_aaaa) || {};
		var nextLink = (parent.MacPlayer && parent.MacPlayer.PlayLinkNext) || pa0.link_next || '';
		if (!nextLink) return;
		macNextBusy = true;
		window.__macNextDbg = 'fetch';
		fetch(nextLink, { credentials: 'same-origin', cache: 'no-store' }).then(function (r) {
			if (!r.ok) throw new Error('http' + r.status);
			return r.text();
		}).then(function (txt) {
			var m = txt.match(/player_aaaa\s*=\s*(\{[\s\S]*?\})<\/script>/);
			if (!m) throw new Error('nojson');
			var o = JSON.parse(m[1]);
			if (o.encrypt == '1') {
				o.url = unescape(o.url);
				o.url_next = unescape(o.url_next || '');
			} else if (o.encrypt == '2') {
				try {
					o.url = unescape(parent.base64decode(o.url));
					o.url_next = unescape(parent.base64decode(o.url_next || ''));
				} catch (eD) {}
			}
			if (!o.url) throw new Error('nourl');
			/* 父页状态一项一项地改：任何一项失败都不能连带后面的换源和地址栏 */
			try { parent.MacPlayer.PlayUrl = o.url; } catch (e1) {}
			try { parent.MacPlayer.PlayUrlNext = o.url_next || ''; } catch (e2) {}
			try { parent.MacPlayer.PlayLinkNext = o.link_next || ''; } catch (e3) {}
			try { parent.MacPlayer.PlayLinkPre = o.link_pre || ''; } catch (e4) {}
			try { parent.MacPlayer.Nid = o.nid; parent.MacPlayer.Sid = o.sid; parent.MacPlayer.Id = o.id; } catch (e5) {}
			try {
				if (parent.player_aaaa) {
					parent.player_aaaa.url = o.url;
					parent.player_aaaa.url_next = o.url_next || '';
					parent.player_aaaa.link_next = o.link_next || '';
					parent.player_aaaa.nid = o.nid;
				}
			} catch (e6) {}
			/* 地址栏跟着换成下一集：不刷新页面，全屏和播放器都不动 */
			try {
				var u = decodeURIComponent(o.link || '');
				if (u) {
					parent.history.replaceState(parent.history.state || {}, '', u);
					parent.MacPlayer.Link = u;
					window.__macNextDbg = 'replaced';
				}
			} catch (e7) {
				window.__macNextDbg = 'repl-err:' + (e7 && e7.name) + ':' + (e7 && e7.message);
			}
			try {
				var re = new RegExp('/sid/' + o.sid + '/nid/' + o.nid + '\\.html');
				var la = parent.document.querySelectorAll('.play_but a[href], .play-but-strip a[href]');
				for (var i = 0; i < la.length; i++) {
					if (!re.test(la[i].getAttribute('href') || '')) continue;
					la[i].classList.add('active');
				}
			} catch (e8) {}
			if (!macLoadUrl(o.url)) {
				top.location.href = decodeURIComponent(o.link_next || nextLink);
				return;
			}
			macNextBusy = false;
		}).catch(function (e) {
			window.__macNextDbg = 'fail:' + (e && e.message);
			macNextBusy = false;
		});
	}