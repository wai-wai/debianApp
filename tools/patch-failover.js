const fs = require('fs');
const p = 'D:/work/virtual/artifacts/3.4.42/vod-play-failover.js';
let t = fs.readFileSync(p, 'utf8');

const s1 = t.indexOf('l.prototype.handlePlayFail=function(e){');
const e1 = t.indexOf('l.prototype.showArrivalToast=function()');
if (s1 < 0 || e1 < 0) { console.log('locate fail', s1, e1); process.exit(1); }

const repl = [
  'l.prototype.handlePlayFail=function(e){',
  'var t=this;if(this.switching)return;var r=Date.now();if(r-this.lastFailAt<I)return;this.lastFailAt=r;',
  'var i=this.findCurrentSource(),n=E(this.cfg)||{vodId:this.cfg.vodId,nid:this.cfg.nid,tried:[]};',
  'if(n.tried.indexOf(i.sid)===-1)n.tried.push(i.sid);',
  '/* \u5019\u9009\uff1a\u540c\u4e00\u90e8\u7247\u5176\u5b83\u8fd8\u6ca1\u8bd5\u8fc7\u7684\u7ebf\u8def */',
  'var cand=[],k,s;for(k=0;k<this.sources.length;k++){s=this.sources[k];',
  'if(!s||n.tried.indexOf(s.sid)>=0)continue;',
  'if(!s.href||s.href.indexOf("javascript:")===0)continue;cand.push(s);}',
  'N(this.cfg,i.sid,i.show,e,cand.length>0);',
  'if(!cand.length){v();m(this.sources.length<2?p("string_play_failover_single_failed","\u5F53\u524D\u7EBF\u8DEF\u65E0\u6CD5\u64AD\u653E\uFF0C\u8BF7\u7A0D\u540E\u518D\u8BD5"):p("string_play_failover_all_failed","\u6240\u6709\u7EBF\u8DEF\u5747\u65E0\u6CD5\u64AD\u653E\uFF0C\u8BF7\u7A0D\u540E\u518D\u8BD5\u6216\u66F4\u6362\u96C6\u6570"));return}',
  'O(n);this.queue=cand;this.firstCand=cand[0];this.tryNext();',
  '},',
  '/* \u9010\u6761\u5c1d\u8bd5\uff1a\u5148\u8ba9\u64AD\u653E\u5668\u5728\u539f\u5730\u6362\u6e90\uff08\u4e0d\u6253\u65ad\u5168\u5c4f\uff09\uff0c',
  '   \u6362\u4e0d\u4e86\uff08\u6bd4\u5982\u76ee\u6807\u7ebf\u8def\u662f\u89e3\u6790\u9875\uff09\u5c31\u7acb\u523b\u8bd5\u4e0b\u4e00\u6761\uff1b',
  '   \u5168\u90fd\u4e0d\u884c\u624d\u6574\u9875\u8df3\u5230\u7b2c\u4e00\u4e2a\u5019\u9009\u4fdd\u5e95\u3002*/',
  'l.prototype.tryNext=function(){var self=this;',
  'if(!this.queue||!this.queue.length){var f=this.firstCand;this.switching=false;v();',
  'if(f&&f.href)o.location.assign(f.href);return}',
  'var a=this.queue.shift();this.switching=true;this.pendingSid=a.sid;',
  'x(this.findCurrentSource().show,a.show);',
  'this.postToIframe({type:"switch_line",href:a.href,sid:a.sid,show:a.show});',
  'o.clearTimeout(this._lineTimer);',
  'this._lineTimer=o.setTimeout(function(){self.pendingSid=null,self.tryNext()},5000);',
  '};',
].join('');

t = t.slice(0, s1) + repl + t.slice(e1);

const oMsg = 'if(t.type==="play_ok"){this.lastPlayOkAt=Date.now(),v();return}t.type==="play_fail"&&this.handlePlayFail(String(t.reason||"error"))';
const nMsg = 'if(t.type==="play_ok"){this.lastPlayOkAt=Date.now(),v(),this.switching&&(this.switching=!1,this.queue=[],o.clearTimeout(this._lineTimer));return}'
  + 'if(t.type==="switch_line_fail"){this.switching&&(o.clearTimeout(this._lineTimer),this.tryNext());return}'
  + 't.type==="play_fail"&&this.handlePlayFail(String(t.reason||"error"))';
console.log('oMsg found=' + t.includes(oMsg));
t = t.replace(oMsg, nMsg);

fs.writeFileSync(p, t, 'utf8');
console.log('len=' + t.length);