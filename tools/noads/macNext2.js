/* 把一集的状态同步到父页：MacPlayer 各字段、player_aaaa、地址栏、选集高亮。
	   每一项单独 try —— 任何一项抛错都不该打断换源。 */
	function macSyncState(o) {
		try { parent.MacPlayer.PlayUrl = o.url; } catch (e1) {}
		try { parent.MacPlayer.PlayUrlNext = o.url_next || ''; } catch (e2) {}
		try { parent.MacPlayer.PlayLinkNext = o.link_next || ''; } catch (e3) {}
		try { parent.MacPlayer.PlayLinkPre = o.link_pre || ''; } catch (e4) {}
		try { parent.MacPlayer.Nid = o.nid; parent.MacPlayer.Sid = o.sid; parent.MacPlayer.Id = o.id; } catch (e5) {}
		try { if (o.from) parent.MacPlayer.PlayFrom = o.from; } catch (e5b) {}
		try {
			if (parent.player_aaaa) {
				parent.player_aaaa.url = o.url;
				parent.player_aaaa.url_next = o.url_next || '';
				parent.player_aaaa.link_next = o.link_next || '';
				parent.player_aaaa.nid = o.nid;
				if (o.from) parent.player_aaaa.from = o.from;
			}
		} catch (e6) {}
		try {
			var u = decodeURIComponent(o.link || '');
			if (u) {
				parent.history.replaceState(parent.history.state || {}, '', u);
				parent.MacPlayer.Link = u;
				window.__macNextDbg = 'replaced';
			}
		} catch (e7) {
			window.__macNextDbg = 'repl-err:' + (e7 && e7.name);
		}
		try {
			var re = new RegExp('/sid/' + o.sid + '/nid/' + o.nid + '\\.html');
			var la = parent.document.querySelectorAll('.play_but a[href], .play-but-strip a[href], .title_nav a[href]');
			for (var i = 0; i < la.length; i++) {
				if (!re.test(la[i].getAttribute('href') || '')) continue;
				la[i].classList.add('active');
			}
		} catch (e8) {}
	}

	function macParsePage(txt) {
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
		return o;
	}

	/* 播完自动下一集：取下一集的播放页，在同一个 video 上换源，别整页跳（跳了就丢全屏） */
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
			var o = macParsePage(txt);
			macSyncState(o);
			if (!macLoadUrl(o.url)) {
				/* 下一集不是 m3u8（要走解析页）：只能整页跳，保底能接着看 */
				top.location.href = decodeURIComponent(o.link_next || nextLink);
				return;
			}
			macNextBusy = false;
		}).catch(function (e) {
			window.__macNextDbg = 'fail:' + (e && e.message);
			macNextBusy = false;
		});
	}

	/* 当前这条线路放不出来时，父页（vod-play-failover.js）会让我们原地换到另一条线路，
	   同样不整页跳：拿目标线路的播放页、取 m3u8、在同一个 video 上换源。 */
	function macSwitchLine(href) {
		if (!href) return;
		macNextBusy = true;
		window.__macNextDbg = 'line';
		fetch(href, { credentials: 'same-origin', cache: 'no-store' }).then(function (r) {
			if (!r.ok) throw new Error('http' + r.status);
			return r.text();
		}).then(function (txt) {
			var o = macParsePage(txt);
			macSyncState(o);
			if (!macLoadUrl(o.url)) throw new Error('notm3u8');
			macNextBusy = false;
			window.__macNextDbg = 'line-ok';
		}).catch(function (e) {
			window.__macNextDbg = 'line-fail:' + (e && e.message);
			macNextBusy = false;
			/* 原地换不了：交给父页整页跳（它会走 location.assign） */
		});
	}