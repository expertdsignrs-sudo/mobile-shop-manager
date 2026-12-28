/* Coin analysis panel: real OKX candles (saved by the website's refresh job) drawn with TradingView Lightweight Charts (Apache-2.0).
   Indicators are calculated in the browser from those candles with the same formulas as our Python scanner. */
(function () {
'use strict';
var BASE = '/futures-ai/', S, H, cache = {}, charts = [], tf = '1h', cur = null, syncing = false, lastFocus = null;
var $ = function (id) { return document.getElementById(id); };
var TFS = { '15m': '15 min', '1h': '1 hour', '4h': '4 hours' };
var C = { up: '#1EC98E', down: '#FF5A6E', gold: '#E3B847', grid: 'rgba(160,180,210,.08)', text: '#9FB0C8', blue: '#5AA9FF', violet: '#B08CFF' };

function fetchCandles(sym, t) {
  var k = sym + t + (S.payload ? S.payload.generated_at : 0); if (cache[k]) return cache[k];
  return cache[k] = fetch(BASE + 'candles/' + sym + '-' + t + '.json?_=' + (S.payload ? S.payload.generated_at : 0)).then(function (r) { if (!r.ok) throw new Error('missing'); return r.json(); });
}
function prec(p) { return p >= 1000 ? 1 : p >= 100 ? 2 : p >= 1 ? 3 : p >= 0.01 ? 5 : 7; }
function mk(el, h, opt) {
  var c = window.LightweightCharts.createChart(el, Object.assign({ height: h, autoSize: true, layout: { attributionLogo: el.id === 'fxp-main', background: { type: 'solid', color: 'transparent' }, textColor: C.text, fontFamily: 'inherit', fontSize: 11 }, grid: { vertLines: { color: C.grid }, horzLines: { color: C.grid } }, rightPriceScale: { borderVisible: false, scaleMargins: { top: .08, bottom: .06 } }, timeScale: { borderVisible: false, timeVisible: true, secondsVisible: false, rightOffset: 4 }, crosshair: { mode: 0 }, handleScale: { axisPressedMouseMove: true }, localization: { locale: 'en' } }, opt || {}));
  charts.push(c); return c;
}
function clear() { charts.forEach(function (c) { try { c.remove(); } catch (e) {} }); charts = []; ['fxp-main', 'fxp-rsi', 'fxp-macd', 'fxp-adx', 'fxp-rs'].forEach(function (i) { $(i).innerHTML = ''; }); }
function link() {
  charts.forEach(function (c, i) {
    c.timeScale().subscribeVisibleLogicalRangeChange(function (r) { if (syncing || !r) return; syncing = true; charts.forEach(function (o, j) { if (j !== i) o.timeScale().setVisibleLogicalRange(r); }); syncing = false; });
  });
}
function S5(c, kind, opts) { return c.addSeries(window.LightweightCharts[kind], opts); }   // Lightweight Charts v5 API
function line(c, color, w, data, o) { var s = S5(c, 'LineSeries', Object.assign({ color: color, lineWidth: w, priceLineVisible: false, lastValueVisible: false, crosshairMarkerVisible: false }, o || {})); s.setData(data); return s; }
function pts(t, v) { var o = []; for (var i = 0; i < t.length; i++) if (v[i] != null && isFinite(v[i])) o.push({ time: t[i], value: v[i] }); return o; }

function draw(j, btcJ) {
  clear();
  var d = j.candles, t = d.map(function (x) { return x[0] / 1000; }), o = d.map(function (x) { return x[1]; }), h = d.map(function (x) { return x[2]; }), l = d.map(function (x) { return x[3]; }), c = d.map(function (x) { return x[4]; }), v = d.map(function (x) { return x[5]; });
  var p = prec(c[c.length - 1]), fmt = { type: 'price', precision: p, minMove: Math.pow(10, -p) };
  var main = mk($('fxp-main'), 300);
  var cs = S5(main, 'CandlestickSeries', { upColor: C.up, downColor: C.down, borderVisible: false, wickUpColor: C.up, wickDownColor: C.down, priceFormat: fmt });
  cs.setData(d.map(function (x) { return { time: x[0] / 1000, open: x[1], high: x[2], low: x[3], close: x[4] }; }));
  var e20 = window.FXI.ema(c, 20), e50 = window.FXI.ema(c, 50);
  line(main, C.gold, 1.5, pts(t, e20), { title: 'EMA 20' }); line(main, C.blue, 1.5, pts(t, e50), { title: 'EMA 50' });
  var vs = S5(main, 'HistogramSeries', { priceFormat: { type: 'volume' }, priceScaleId: 'vol', priceLineVisible: false, lastValueVisible: false });
  main.priceScale('vol').applyOptions({ scaleMargins: { top: .82, bottom: 0 } });
  vs.setData(d.map(function (x) { return { time: x[0] / 1000, value: x[5], color: x[4] >= x[1] ? 'rgba(30,201,142,.28)' : 'rgba(255,90,110,.28)' }; }));
  main.timeScale().fitContent();
  // RSI
  var rs = mk($('fxp-rsi'), 110, { rightPriceScale: { borderVisible: false, scaleMargins: { top: .1, bottom: .1 } } }), r = window.FXI.rsi(c);
  line(rs, C.violet, 1.6, pts(t, r), { lastValueVisible: true, priceFormat: { type: 'price', precision: 1, minMove: .1 } });
  [30, 70].forEach(function (lv) { S5(rs, 'LineSeries', { color: 'rgba(0,0,0,0)', priceLineVisible: false, lastValueVisible: false }).createPriceLine({ price: lv, color: lv === 70 ? 'rgba(255,90,110,.5)' : 'rgba(30,201,142,.5)', lineWidth: 1, lineStyle: 2, axisLabelVisible: true, title: '' }); });
  // MACD
  var mc = mk($('fxp-macd'), 120), m = window.FXI.macd(c);
  var hs = S5(mc, 'HistogramSeries', { priceLineVisible: false, lastValueVisible: false, priceFormat: { type: 'price', precision: p + 1, minMove: Math.pow(10, -p - 1) } });
  hs.setData(m.hist.map(function (x, i) { return x == null ? null : { time: t[i], value: x, color: x >= 0 ? 'rgba(30,201,142,.6)' : 'rgba(255,90,110,.6)' }; }).filter(Boolean));
  line(mc, C.blue, 1.4, pts(t, m.line)); line(mc, C.gold, 1.4, pts(t, m.signal));
  // ADX
  var ax = mk($('fxp-adx'), 110), a = window.FXI.adx(h, l, c);
  line(ax, C.gold, 1.8, pts(t, a.adx), { lastValueVisible: true, priceFormat: { type: 'price', precision: 1, minMove: .1 } }); line(ax, 'rgba(30,201,142,.7)', 1, pts(t, a.pdi)); line(ax, 'rgba(255,90,110,.7)', 1, pts(t, a.mdi));
  S5(ax, 'LineSeries', { color: 'rgba(0,0,0,0)', priceLineVisible: false, lastValueVisible: false }).createPriceLine({ price: 25, color: 'rgba(160,180,210,.5)', lineWidth: 1, lineStyle: 2, axisLabelVisible: true, title: '' });
  // Relative strength vs BTC
  var box = $('fxp-rs-wrap'), note = $('fxp-rs-note');
  if (cur === 'BTCUSDT' || !btcJ) { box.hidden = true; }
  else {
    var bm = {}; btcJ.candles.forEach(function (x) { bm[x[0]] = x[4]; });
    var rt = [], rv = [], base = null;
    d.forEach(function (x) { var b = bm[x[0]]; if (b) { var q = x[4] / b; if (base == null) base = q; rt.push(x[0] / 1000); rv.push(q / base * 100); } });
    if (rv.length < 10) { box.hidden = true; } else {
      box.hidden = false; var rc = mk($('fxp-rs'), 110); line(rc, C.gold, 1.8, pts(rt, rv), { lastValueVisible: true, priceFormat: { type: 'price', precision: 1, minMove: .1 } });
      S5(rc, 'LineSeries', { color: 'rgba(0,0,0,0)', priceLineVisible: false, lastValueVisible: false }).createPriceLine({ price: 100, color: 'rgba(160,180,210,.5)', lineWidth: 1, lineStyle: 2, axisLabelVisible: false, title: '' });
      var last = rv[rv.length - 1]; note.textContent = 'Over the 300 bars shown, ' + H.name(cur) + ' ' + (last >= 100 ? 'gained ' + (last - 100).toFixed(1) + '% more than' : 'lost ' + (100 - last).toFixed(1) + '% more than') + ' BTC (ratio rebased to 100 at the start).';
    }
  }
  link(); var lr = charts[0].timeScale().getVisibleLogicalRange(); if (lr) { syncing = true; charts.forEach(function (x) { x.timeScale().setVisibleLogicalRange({ from: Math.max(0, d.length - 110), to: d.length + 3 }); }); syncing = false; }
  var li = c.length - 1, vc = { rsi: r[li], adx: a.adx[li], pdi: a.pdi[li], mdi: a.mdi[li], hist: m.hist[li], e20: e20[li], e50: e50[li], last: c[li] };
  $('fxp-ind-rsi').textContent = vc.rsi == null ? '-' : vc.rsi.toFixed(1) + (vc.rsi >= 70 ? ' (above 70)' : vc.rsi <= 30 ? ' (below 30)' : '');
  $('fxp-ind-macd').textContent = vc.hist == null ? '-' : (vc.hist >= 0 ? 'histogram above zero' : 'histogram below zero');
  $('fxp-ind-adx').textContent = vc.adx == null ? '-' : vc.adx.toFixed(1) + (vc.adx >= 25 ? ' (trending)' : ' (weak trend)');
  $('fxp-ind-ema').textContent = e50[li] == null ? '-' : 'price ' + (vc.last > e50[li] ? 'above' : 'below') + ' EMA 50; EMA 20 ' + (e20[li] > e50[li] ? 'above' : 'below') + ' EMA 50';
  $('fxp-asof').textContent = 'Candles as of ' + new Date(j.generated_at).toLocaleString(undefined, { hour: '2-digit', minute: '2-digit', day: 'numeric', month: 'short' }) + '. Last bar may still be forming. Chart tools: TradingView Lightweight Charts.';
}
function facts(r) {
  var f = [['Price', '$' + H.price(r.price)], ['24h', H.pct(r.change24h), H.cls(r.change24h)], ['1h', H.pct(r.chg_1h), H.cls(r.chg_1h)], ['4h', H.pct(r.chg_4h), H.cls(r.chg_4h)], ['7d', H.pct(r.chg_7d), H.cls(r.chg_7d)],
    ['24h vs BTC', r.symbol === 'BTCUSDT' ? '-' : H.pct(r.rs24), H.cls(r.rs24)], ['RS rank score', r.rsScore == null ? '-' : r.rsScore + '/100'], ['Momentum score', r.momScore == null ? '-' : r.momScore + '/100'],
    ['Volume 24h', H.money(r.volume24h)], ['Relative volume', r.rvol.toFixed(1) + 'x'], ['Volatility (1h ATR)', r.atr_pct.toFixed(2) + '% · ' + r.vcls[1]], ['Funding rate', r.funding_pct == null ? '-' : r.funding_pct.toFixed(4) + '%'], ['Spread', r.spread_pct.toFixed(4) + '%'], ['1h structure', r.structure_1h === 'up' ? 'Higher highs' : r.structure_1h === 'down' ? 'Lower lows' : 'Range'],
    ['Trend 15m', H.TREND[r.trend_15m] || 'Neutral'], ['Trend 1h', H.TREND[r.trend_1h]], ['Trend 4h', H.TREND[r.trend_4h]], ['MACD (1h)', r.macd_1h ? r.macd_1h.charAt(0).toUpperCase() + r.macd_1h.slice(1) : '-']];
  $('fxp-facts').innerHTML = f.map(function (x) { return '<div><span>' + x[0] + '</span><b class="' + (x[2] || '') + '">' + H.esc(x[1]) + '</b></div>'; }).join('');
  var fl = r.flags.map(function (n) { return '<li><b>' + (H.FLAGS[n] || n) + '</b> ' + H.esc(r.flag_notes[n] || '') + '<small>' + H.FLAGHELP[n] + '</small></li>'; }).join('');
  $('fxp-flags').innerHTML = fl || '<li class="fx-none">No scanner flags on this coin in the latest refresh.</li>';
}
function header(r) {
  $('fxp-title').textContent = H.name(r.symbol) + ' / USDT perpetual'; live(r); syncStar();
}
function live(r) { $('fxp-price').textContent = '$' + H.price(r.price); var c = $('fxp-chg'); c.textContent = H.pct(r.change24h) + ' 24h'; c.className = H.cls(r.change24h); }
function syncStar() { var b = $('fxp-star'), w = S.watch.indexOf(P.sym) >= 0; b.textContent = w ? '★ On watchlist' : '☆ Add to watchlist'; b.setAttribute('aria-pressed', w); }
function load() {
  var sym = P.sym, tfv = tf; $('fxp-err').hidden = true; $('fxp-wrap').classList.add('loading'); cur = sym;
  Promise.all([fetchCandles(sym, tfv), sym === 'BTCUSDT' ? Promise.resolve(null) : fetchCandles('BTCUSDT', tfv).catch(function () { return null; })]).then(function (a) {
    if (sym !== P.sym || tfv !== tf) return; try { draw(a[0], a[1]); } catch (e) { console.error(e); throw e; } $('fxp-wrap').classList.remove('loading');
  }).catch(function () { $('fxp-wrap').classList.remove('loading'); clear(); $('fxp-err').hidden = false; });
}
var P = {
  sym: null,
  init: function (state, helpers) { if (S) return; S = state; H = helpers; var self = this;
    $('fxp-close').addEventListener('click', function () { self.close(); });
    $('fx-panel').addEventListener('click', function (e) { if (e.target.id === 'fx-panel') self.close(); });
    document.addEventListener('keydown', function (e) { if (!P.sym) return; if (e.key === 'Escape') self.close(); if (e.key === 'Tab') { var f = Array.prototype.slice.call($('fx-panel').querySelectorAll('button:not([disabled]),a[href]')).filter(function (x) { return x.offsetParent; }); if (!f.length) return; var a = f[0], b = f[f.length - 1]; if (e.shiftKey && document.activeElement === a) { e.preventDefault(); b.focus(); } else if (!e.shiftKey && document.activeElement === b) { e.preventDefault(); a.focus(); } } });
    Array.prototype.forEach.call(document.querySelectorAll('[data-tf]'), function (b) { b.addEventListener('click', function () { tf = b.dataset.tf; Array.prototype.forEach.call(document.querySelectorAll('[data-tf]'), function (x) { x.setAttribute('aria-pressed', x === b); }); load(); }); });
    $('fxp-star').addEventListener('click', function () { H.toggleWatch(P.sym); });
  },
  open: function (sym) { var r = S.by[sym]; if (!r) return; lastFocus = document.activeElement; P.sym = sym; var el = $('fx-panel'); el.hidden = false; document.documentElement.classList.add('fx-modal'); header(r); facts(r); load(); setTimeout(function () { $('fxp-close').focus(); }, 30); },
  close: function () { P.sym = null; $('fx-panel').hidden = true; document.documentElement.classList.remove('fx-modal'); clear(); if (lastFocus) try { lastFocus.focus(); } catch (e) {} },
  reload: function () { var r = S.by[P.sym]; if (!r) return; header(r); facts(r); load(); },
  live: live, syncStar: syncStar
};
window.FXPanel = P;
})();
