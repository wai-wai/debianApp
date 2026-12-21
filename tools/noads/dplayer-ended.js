/* 3.4.42：播完自动下一集，且不离开播放器。原来这里是 top.location.href 整页跳转，
	   手机上就表现为「刚播完立刻退出全屏、页面缩小」，跳转期间还要黑一下。
	   现在改成把下一集的 player_aaaa 取回来，在同一个 video 上换源，全屏状态保住。 */
	var macNextBusy = false;

	function macAttachHlsUrl(url, video) {
		var Hls = window.Hls;
		var hls = new Hls();
		var mediaRecovered = false;
		hls.on(Hls.Events.ERROR, function (evt, data) {
			if (!data || !data.fatal) return;
			if (data.type === Hls.ErrorTypes.MEDIA_ERROR && !mediaRecovered) {
				mediaRecovered = true;
				hls.recoverMediaError();
				return;
			}
			hls.destroy();
			notifyPlayFail('error');
		});
		hls.loadSource(url);
		hls.attachMedia(video);
		hlsInstances.push(hls);
	}

	function macLoadUrl(url) {
		var v = dp.video;
		while (hlsInstances.length) {
			try { hlsInstances.shift().destroy(); } catch (eN0) {}
		}
		try { v.pause(); } catch (eN1) {}
		if (/\.m3u8(\?|$)/i.test(url)) {
			if (useHlsJs) {
				try { v.removeAttribute('src'); v.load(); } catch (eN2) {}
				macAttachHlsUrl(url, v);
				try { v.play(); } catch (eN3) {}
				return true;
			}
			v.src = url;
			try { v.play(); } catch (eN4) {}
			return true;
		}
		return false;
	}

	function macGoNext() {
		if (macNextBusy) return;
		var pa0 = (parent && parent.player_aaaa) || {};
		var nextLink = (parent.MacPlayer && parent.MacPlayer.PlayLinkNext) || pa0.link_next || '';
		if (!nextLink) return;
		macNextBusy = true;
		fetch(nextLink, { credentials: 'same-origin', cache: 'no-store' }).then(function (r) {
			if (!r.ok) throw new Error('http');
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
			try {
				var M = parent.MacPlayer;
				M.PlayUrl = o.url;
				M.PlayUrlNext = o.url_next || '';
				M.PlayLinkNext = o.link_next || '';
				M.PlayLinkPre = o.link_pre || '';
				M.Nid = o.nid; M.Sid = o.sid; M.Id = o.id;
				if (o.link) {
					M.Link = decodeURIComponent(o.link);
					try { parent.history.replaceState(null, '', decodeURIComponent(o.link)); } catch (eH) {}
				}
				if (parent.player_aaaa) {
					parent.player_aaaa.url = o.url;
					parent.player_aaaa.url_next = o.url_next || '';
					parent.player_aaaa.link_next = o.link_next || '';
					parent.player_aaaa.nid = o.nid;
				}
				try {
					var re = new RegExp('/sid/' + o.sid + '/nid/' + o.nid + '\\.html');
					var la = parent.document.querySelectorAll('a[href]');
					for (var i = 0; i < la.length; i++) {
						if (!re.test(la[i].getAttribute('href') || '')) continue;
						la[i].classList.add('active');
						var li = la[i].closest ? la[i].closest('li') : null;
						if (li) li.classList.add('active');
					}
				} catch (eA) {}
			} catch (eM) {}
			if (!macLoadUrl(o.url)) {
				/* 下一集不是 m3u8（要走解析页）：只能整页跳，保底能接着看 */
				top.location.href = decodeURIComponent(o.link_next || nextLink);
				return;
			}
			macNextBusy = false;
		}).catch(function () {
			macNextBusy = false;
		});
	}

	dp.on('ended', function () {
		macGoNext();
	});