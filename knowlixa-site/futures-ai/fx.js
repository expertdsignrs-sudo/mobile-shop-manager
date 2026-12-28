/* Knowlixa Futures AI: market intelligence. Every number comes from scanner.json (OKX public data, refreshed by the website cron job),
   from the candle files next to it, or, if the visitor switches it on, from OKX's public WebSocket. Nothing here is simulated. */
(function () {
'use strict';
var BASE = '/futures-ai/';
var DATA_URL = window.FX_DATA_URL || BASE + 'scanner.json';
var FALLBACK_URL = 'https://raw.githubusercontent.com/expertdsignrs-sudo/mobile-shop-manager/scanner-data/scanner.json';
var STALE_MIN = 25, POLL_MS = 120000;
var $ = function (id) { return document.getElementById(id); };
var qs = function (s, r) { return (r || document).querySelector(s); };
var qsa = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
var esc = function (s) { var d = document.createElement('div'); d.textContent = String(s); return d.innerHTML; };
var reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
var S = { payload: null, rows: [], by: {}, btc: null, watch: [], sort: 'volume24h', metric: 'change24h', live: null, liveOn: false, notify: false, prevFlags: null, stale: false };

/* ---------- storage (per browser only) ---------- */
function load(k, d) { try { var v = JSON.parse(localStorage.getItem(k)); return v == null ? d : v; } catch (e) { return d; } }
function save(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} }
S.watch = load('fx-watch', []); S.notify = load('fx-notify', false) && window.Notification && Notification.permission === 'granted';

/* ---------- formatting ---------- */
function money(v) { return v >= 1e9 ? '$' + (v / 1e9).toFixed(2) + 'B' : v >= 1e6 ? '$' + (v / 1e6).toFixed(1) + 'M' : '$' + Math.round(v / 1e3) + 'K'; }
function price(v) { return v >= 1000 ? v.toLocaleString('en-US', { maximumFractionDigits: 1 }) : v >= 100 ? v.toFixed(2) : v >= 1 ? v.toFixed(3) : v >= 0.01 ? v.toFixed(5) : v.toPrecision(3); }
function pct(v, d) { return v == null || isNaN(v) ? '-' : (v > 0 ? '+' : '') + v.toFixed(d == null ? 2 : d) + '%'; }
function cls(v) { return v > 0 ? 'up' : v < 0 ? 'down' : ''; }
function name(s) { return s.replace(/USDT$/, ''); }
var FLAGS = { PUMP: 'Pump', DUMP: 'Dump', BREAKOUT: 'Breakout', BREAKDOWN: 'Breakdown', REVERSAL: 'Reversal', VOLUME: 'Volume', ALTCOIN: 'Altcoin' };
var FLAGHELP = { PUMP: 'Up 8% or more in 24h, or up 3% in 1h on 2x volume', DUMP: 'Down 8% or more in 24h, or down 3% in 1h on 2x volume', BREAKOUT: 'Closed above the 20-bar high on 1.5x volume', BREAKDOWN: 'Closed below the 20-bar low on 1.5x volume', REVERSAL: 'Change of market structure against the prior trend with an extreme RSI', VOLUME: 'Volume 3x its recent average', ALTCOIN: 'Not BTC or ETH, with momentum and volume' };
/* Volatility classes use the 1-hour ATR as a percentage of price. Fixed thresholds, shown to the visitor. */
var VOL = [['calm', 'Calm', 0.5], ['normal', 'Normal', 1.2], ['high', 'High', 2.5], ['extreme', 'Extreme', Infinity]];
function volClass(a) { for (var i = 0; i < VOL.length; i++) if (a < VOL[i][2]) return VOL[i]; return VOL[3]; }
var TREND = { up: 'Bullish', down: 'Bearish', mixed: 'Neutral' };

/* ---------- derived intelligence (all from the snapshot) ---------- */
function rankPct(vals) { // percentile rank 0..1 of each value among non-null values
  var s = vals.filter(function (v) { return v != null && !isNaN(v); }).sort(function (a, b) { return a - b; });
  return vals.map(function (v) { if (v == null || isNaN(v) || s.length < 2) return null; var lo = 0; while (lo < s.length && s[lo] < v) lo++; return lo / (s.length - 1); });
}
function derive() {
  var rows = S.rows, btc = S.btc;
  rows.forEach(function (r) { r.rs4h = btc && r.chg_4h != null && btc.chg_4h != null ? r.chg_4h - btc.chg_4h : null; r.rs24 = btc ? r.change24h - btc.change24h : null; r.rs7d = btc && r.chg_7d != null && btc.chg_7d != null ? r.chg_7d - btc.chg_7d : null; r.vcls = volClass(r.atr_pct); });
  function avgRank(lists) { return rows.map(function (_, i) { var v = lists.map(function (l) { return l[i]; }).filter(function (x) { return x != null; }); return v.length < 2 ? null : v.reduce(function (a, b) { return a + b; }, 0) / v.length; }); }
  var rs = avgRank([rankPct(rows.map(function (r) { return r.rs4h; })), rankPct(rows.map(function (r) { return r.rs24; })), rankPct(rows.map(function (r) { return r.rs7d; }))]);
  var mo = avgRank([rankPct(rows.map(function (r) { return r.chg_1h; })), rankPct(rows.map(function (r) { return r.chg_4h; })), rankPct(rows.map(function (r) { return r.change24h; })), rankPct(rows.map(function (r) { return r.rsi; })), rankPct(rows.map(function (r) { return r.macd_hist_pct; }))]);
  rows.forEach(function (r, i) { r.rsScore = rs[i] == null ? null : Math.round(rs[i] * 100); r.momScore = mo[i] == null ? null : Math.round(mo[i] * 100); });
}

/* ---------- status, staleness ---------- */
function statusText(p) {
  var age = Math.round((Date.now() - p.generated_at) / 60000), st = $('fx-status');
  S.stale = !(age >= -5 && age <= STALE_MIN);
  var when = new Date(p.generated_at).toLocaleString(undefined, { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZoneName: 'short' });
  var ago = age < 1 ? 'just now' : age < 120 ? age + ' minute' + (age === 1 ? '' : 's') + ' ago' : Math.round(age / 60) + ' hours ago';
  st.textContent = (S.stale ? 'WARNING: this data is old and is not current. The automatic refresh may have failed. ' : '') + 'Last successful update: ' + when + ' (' + ago + '). Source: ' + p.exchange.toUpperCase() + ' public data.' + (S.liveOn ? ' Live prices are on; indicators update every 10 minutes.' : '');
  st.className = 'fx-status' + (S.stale ? ' fx-stale' : '');
  document.documentElement.classList.toggle('fx-is-stale', S.stale);
}

/* ---------- counters ---------- */
function countTo(el, to, dec) {
  dec = dec || 0; if (reduced || el.dataset.done === String(to)) { el.textContent = to.toFixed(dec); el.dataset.done = to; return; }
  var from = parseFloat(el.dataset.done) || 0, t0 = performance.now(), D = 800; el.dataset.done = to;
  (function f(t) { var k = Math.min(1, (t - t0) / D), e = 1 - Math.pow(1 - k, 3); el.textContent = (from + (to - from) * e).toFixed(dec); if (k < 1) requestAnimationFrame(f); })(t0);
}

/* ---------- hero, ticker, stats ---------- */
function mood() {
  var n = S.rows.length || 1, b4 = S.rows.filter(function (r) { return r.trend_4h === 'up'; }).length, s4 = S.rows.filter(function (r) { return r.trend_4h === 'down'; }).length;
  var b1 = S.rows.filter(function (r) { return r.trend_1h === 'up'; }).length, s1 = S.rows.filter(function (r) { return r.trend_1h === 'down'; }).length;
  var score = Math.round(50 + 50 * ((b4 - s4) + (b1 - s1)) / (2 * n)); // 0 = all bearish, 100 = all bullish
  var label = score >= 60 ? 'Bullish' : score <= 40 ? 'Bearish' : 'Mixed';
  return { score: score, label: label, b4: b4, s4: s4, n: n };
}
function renderHero() {
  var m = mood(), b = S.btc;
  $('fx-mood-label').textContent = m.label; $('fx-mood-label').className = 'fx-mood-label ' + (m.score >= 60 ? 'up' : m.score <= 40 ? 'down' : 'mix');
  $('fx-gauge-needle').style.transform = 'rotate(' + (-90 + m.score * 1.8) + 'deg)';
  $('fx-mood-note').textContent = Math.round(100 * m.b4 / m.n) + '% of coins are in a 4h uptrend, ' + Math.round(100 * m.s4 / m.n) + '% in a downtrend.';
  if (b) { countTo($('fx-btc-price'), b.price, b.price >= 1000 ? 1 : 2); var c = $('fx-btc-chg'); c.textContent = pct(b.change24h) + ' in 24h'; c.className = 'fx-btc-chg ' + cls(b.change24h); }
}
function renderTicker() {
  var top = S.rows.slice().sort(function (a, b) { return b.volume24h - a.volume24h; }).slice(0, 28);
  var one = top.map(function (r) { return '<a class="fx-tk" href="#fx-scanner" data-sym="' + r.symbol + '"><b>' + esc(name(r.symbol)) + '</b><span class="fx-p" data-p="' + r.symbol + '">' + price(r.price) + '</span><span class="fx-c ' + cls(r.change24h) + '" data-c="' + r.symbol + '">' + pct(r.change24h) + '</span></a>'; }).join('');
  $('fx-ticker-track').innerHTML = '<div class="fx-tk-set">' + one + '</div><div class="fx-tk-set" aria-hidden="true">' + one + '</div>';
  $('fx-ticker-track').style.animationDuration = Math.max(40, top.length * 3.2) + 's';
}
function renderStats() {
  var m = S.payload.market, fl = S.rows.filter(function (r) { return r.flags.length; }).length;
  var items = [['fx-s-coins', S.rows.length], ['fx-s-up', m.advancers_24h], ['fx-s-down', m.decliners_24h], ['fx-s-flag', fl], ['fx-s-vol', S.rows.filter(function (r) { return r.rvol >= 2; }).length], ['fx-s-hi', S.rows.filter(function (r) { return r.vcls[0] === 'high' || r.vcls[0] === 'extreme'; }).length]];
  items.forEach(function (i) { countTo($(i[0]), i[1]); });
  var n = S.rows.length || 1;
  var html = [['15m', 'trend_15m'], ['1h', 'trend_1h'], ['4h', 'trend_4h']].map(function (t) {
    var u = S.rows.filter(function (r) { return r[t[1]] === 'up'; }).length, d = S.rows.filter(function (r) { return r[t[1]] === 'down'; }).length, x = n - u - d;
    return '<div class="fx-dist-row"><span class="fx-dist-tf">' + t[0] + '</span><div class="fx-dist-bar" role="img" aria-label="' + t[0] + ': ' + u + ' bullish, ' + x + ' neutral, ' + d + ' bearish"><i class="bull" style="width:' + (100 * u / n) + '%"></i><i class="neu" style="width:' + (100 * x / n) + '%"></i><i class="bear" style="width:' + (100 * d / n) + '%"></i></div><span class="fx-dist-n"><b class="up">' + u + '</b> / ' + x + ' / <b class="down">' + d + '</b></span></div>';
  }).join('');
  $('fx-dist').innerHTML = html;
}

/* ---------- heatmap (treemap) ---------- */
var METRICS = { change24h: ['24h change', 8], chg_4h: ['4h change', 3], chg_1h: ['1h change', 1.5], rs24: ['24h vs BTC', 8] };
function squarify(items, x, y, w, h) { // items: [{v, ...}] sorted desc; returns rects
  var out = [], total = items.reduce(function (a, i) { return a + i.v; }, 0), scale = w * h / total; items = items.map(function (i) { return { it: i, a: i.v * scale }; });
  function worst(row, side) { var s = row.reduce(function (a, r) { return a + r.a; }, 0), mx = Math.max.apply(0, row.map(function (r) { return r.a; })), mn = Math.min.apply(0, row.map(function (r) { return r.a; })); return Math.max(side * side * mx / (s * s), s * s / (side * side * mn)); }
  function layout(row, x, y, w, h) {
    var s = row.reduce(function (a, r) { return a + r.a; }, 0), i, off = 0;
    if (w >= h) { var cw = s / h; for (i = 0; i < row.length; i++) { var rh = row[i].a / cw; out.push({ it: row[i].it, x: x, y: y + off, w: cw, h: rh }); off += rh; } return [x + cw, y, w - cw, h]; }
    var ch = s / w; for (i = 0; i < row.length; i++) { var rw = row[i].a / ch; out.push({ it: row[i].it, x: x + off, y: y, w: rw, h: ch }); off += rw; } return [x, y + ch, w, h - ch];
  }
  var row = [], rest = items.slice();
  while (rest.length) {
    var side = Math.min(w, h), nx = rest[0];
    if (!row.length || worst(row.concat([nx]), side) <= worst(row, side)) { row.push(nx); rest.shift(); }
    else { var r = layout(row, x, y, w, h); x = r[0]; y = r[1]; w = r[2]; h = r[3]; row = []; }
  }
  if (row.length) layout(row, x, y, w, h);
  return out;
}
function tint(v, scale) { var k = Math.max(-1, Math.min(1, v / scale)), a = 0.22 + 0.7 * Math.abs(k); return k >= 0 ? 'rgba(30,201,142,' + a.toFixed(2) + ')' : 'rgba(255,90,110,' + a.toFixed(2) + ')'; }
function renderHeat() {
  var box = $('fx-heat'), W = box.clientWidth || 600, H = Math.round(W < 560 ? W * 1.25 : W * 0.5), M = METRICS[S.metric];
  box.style.height = H + 'px';
  var items = S.rows.filter(function (r) { return r[S.metric] != null; }).map(function (r) { return { v: Math.sqrt(r.volume24h), r: r }; }).sort(function (a, b) { return b.v - a.v; });
  var rects = squarify(items, 0, 0, W, H), old = {};
  qsa('.fx-tile', box).forEach(function (t) { old[t.dataset.sym] = t; });
  var seen = {};
  rects.forEach(function (q, idx) {
    var r = q.it.r, el = old[r.symbol], val = r[S.metric]; seen[r.symbol] = 1;
    if (!el) { el = document.createElement('button'); el.type = 'button'; el.className = 'fx-tile'; el.dataset.sym = r.symbol; el.style.animationDelay = reduced ? '0s' : Math.min(idx * 12, 500) + 'ms'; box.appendChild(el); }
    el.style.cssText += ';left:' + q.x.toFixed(1) + 'px;top:' + q.y.toFixed(1) + 'px;width:' + Math.max(0, q.w - 2).toFixed(1) + 'px;height:' + Math.max(0, q.h - 2).toFixed(1) + 'px;background:' + tint(val, M[1]);
    var small = q.w < 54 || q.h < 36, mid = q.w < 80 || q.h < 52;
    el.innerHTML = small ? '' : '<b>' + esc(name(r.symbol)) + '</b>' + (mid ? '' : '<span>' + pct(val, 1) + '</span>');
    el.title = name(r.symbol) + ': ' + M[0] + ' ' + pct(val) + ', 24h volume ' + money(r.volume24h);
    el.setAttribute('aria-label', name(r.symbol) + ' ' + M[0] + ' ' + pct(val));
    el.classList.toggle('watched', S.watch.indexOf(r.symbol) >= 0);
  });
  qsa('.fx-tile', box).forEach(function (t) { if (!seen[t.dataset.sym]) t.remove(); });
  $('fx-heat-scale').textContent = 'Tile size: 24h USDT volume (square-root scale). Colour: ' + M[0] + ', full colour at ±' + M[1] + '%.';
}

/* ---------- ranked lists ---------- */
function listHTML(rows, valFn, fmt, sub) {
  return rows.map(function (r, i) {
    var v = valFn(r); return '<li><button type="button" class="fx-li" data-sym="' + r.symbol + '"><span class="fx-rk">' + (i + 1) + '</span><b>' + esc(name(r.symbol)) + '</b><span class="fx-sub">' + (sub ? sub(r) : price(r.price)) + '</span><span class="fx-val ' + cls(v) + '">' + fmt(v) + '</span></button></li>';
  }).join('');
}
function bars(rows, key, fmt, max) {
  max = max || Math.max.apply(0, rows.map(function (r) { return Math.abs(r[key] || 0); })) || 1;
  return rows.map(function (r) { var v = r[key] || 0; return '<li><button type="button" class="fx-li fx-bar" data-sym="' + r.symbol + '"><b>' + esc(name(r.symbol)) + '</b><span class="fx-track"><i class="' + cls(v) + '" style="width:' + Math.min(100, 100 * Math.abs(v) / max).toFixed(1) + '%"></i></span><span class="fx-val ' + cls(v) + '">' + fmt(v) + '</span></button></li>'; }).join('');
}
function renderLists() {
  var R = S.rows, by = function (k, d) { return R.filter(function (r) { return r[k] != null; }).sort(function (a, b) { return d * (b[k] - a[k]); }); };
  var up = by('change24h', 1).slice(0, 8), dn = by('change24h', -1).slice(0, 8);
  $('fx-gainers').innerHTML = listHTML(up, function (r) { return r.change24h; }, pct); $('fx-losers').innerHTML = listHTML(dn, function (r) { return r.change24h; }, pct);
  var alts = R.filter(function (r) { return r.symbol !== 'BTCUSDT' && r.rsScore != null; });
  var strong = alts.slice().sort(function (a, b) { return b.rsScore - a.rsScore || b.rs24 - a.rs24; }).slice(0, 8), weak = alts.slice().sort(function (a, b) { return a.rsScore - b.rsScore || a.rs24 - b.rs24; }).slice(0, 8);
  var sub = function (r) { return 'RS ' + r.rsScore + ' &middot; 7d ' + pct(r.rs7d, 1); };
  $('fx-strong').innerHTML = listHTML(strong, function (r) { return r.rs24; }, function (v) { return pct(v) + ' vs BTC'; }, sub);
  $('fx-weak').innerHTML = listHTML(weak, function (r) { return r.rs24; }, function (v) { return pct(v) + ' vs BTC'; }, sub);
  var mom = R.filter(function (r) { return r.momScore != null; }).sort(function (a, b) { return b.momScore - a.momScore; });
  $('fx-mom-top').innerHTML = listHTML(mom.slice(0, 6), function (r) { return r.momScore; }, function (v) { return v + '/100'; }, function (r) { return '1h ' + pct(r.chg_1h, 1) + ' &middot; 4h ' + pct(r.chg_4h, 1); }).replace(/fx-val (up|down)?/g, 'fx-val up');
  $('fx-mom-bot').innerHTML = listHTML(mom.slice(-6).reverse(), function (r) { return r.momScore; }, function (v) { return v + '/100'; }, function (r) { return '1h ' + pct(r.chg_1h, 1) + ' &middot; 4h ' + pct(r.chg_4h, 1); }).replace(/fx-val (up|down)?/g, 'fx-val down');
  var uv = R.slice().sort(function (a, b) { return b.rvol - a.rvol; }).slice(0, 10);
  $('fx-unusual').innerHTML = bars(uv, 'rvol', function (v) { return v.toFixed(1) + 'x'; }).replace(/class="(up|down)?"/g, 'class="vol"');
  var counts = VOL.map(function (v) { return R.filter(function (r) { return r.vcls[0] === v[0]; }).length; }), n = R.length || 1;
  $('fx-volat').innerHTML = VOL.map(function (v, i) { return '<div class="fx-vc fx-vc-' + v[0] + '"><div class="fx-vc-bar"><i style="height:' + Math.max(4, 100 * counts[i] / Math.max.apply(0, counts)) + '%"></i></div><b>' + counts[i] + '</b><span>' + v[1] + '</span><small>' + (v[2] === Infinity ? '&ge; 2.5%' : '&lt; ' + v[2] + '%') + '</small></div>'; }).join('');
  var ext = R.filter(function (r) { return r.vcls[0] === 'extreme'; }).sort(function (a, b) { return b.atr_pct - a.atr_pct; }).slice(0, 6);
  $('fx-volat-list').innerHTML = ext.length ? listHTML(ext, function (r) { return r.atr_pct; }, function (v) { return v.toFixed(2) + '% ATR'; }, function (r) { return 'RSI ' + r.rsi; }).replace(/fx-val (up|down)?/g, 'fx-val') : '<li class="fx-none">No coin is in the extreme class right now.</li>';
}

/* ---------- scanner table ---------- */
var COLS = [['symbol', 'Coin'], ['price', 'Price'], ['change24h', '24h'], ['chg_4h', '4h'], ['rs24', 'vs BTC'], ['rsi', 'RSI'], ['adx', 'ADX'], ['rvol', 'Vol x'], ['atr_pct', 'Volatility'], ['trend_4h', 'Trend 15m/1h/4h'], ['macd_1h', 'MACD'], ['funding_pct', 'Funding'], ['flags', 'Flags']];
function visibleRows() {
  var f = $('fx-filter').value, q = $('fx-search').value.trim().toUpperCase();
  var list = S.rows.filter(function (r) {
    if (q && r.symbol.indexOf(q) < 0) return false;
    if (f === 'all') return true; if (f === 'watch') return S.watch.indexOf(r.symbol) >= 0; if (f === 'flagged') return r.flags.length > 0;
    if (f === 'bull') return r.trend_4h === 'up'; if (f === 'bear') return r.trend_4h === 'down'; if (f === 'neutral') return r.trend_4h === 'mixed';
    if (f === 'vol_hi') return r.vcls[0] === 'high' || r.vcls[0] === 'extreme';
    return r.flags.indexOf(f) >= 0;
  });
  var s = $('fx-sort').value, key = s.replace('-asc', ''), dir = s.indexOf('-asc') > 0 ? 1 : -1;
  list.sort(function (a, b) { var x = a[key], y = b[key]; if (x == null) x = -1e18; if (y == null) y = -1e18; return (x - y) * dir; });
  return list;
}
function dots(r) { return ['trend_15m', 'trend_1h', 'trend_4h'].map(function (k) { return '<i class="dot ' + (r[k] || 'mixed') + '" title="' + k.replace('trend_', '') + ': ' + (TREND[r[k]] || 'Neutral') + '"></i>'; }).join(''); }
function renderTable() {
  var list = visibleRows(), W = S.watch;
  $('fx-rows').innerHTML = list.map(function (r) {
    var fl = r.flags.map(function (n) { return '<span class="fx-flag" title="' + esc(r.flag_notes[n] || FLAGHELP[n] || '') + '">' + (FLAGS[n] || n) + '</span>'; }).join('');
    var w = W.indexOf(r.symbol) >= 0;
    return '<tr data-sym="' + r.symbol + '"><td class="fx-c1"><button type="button" class="fx-star' + (w ? ' on' : '') + '" data-star="' + r.symbol + '" aria-label="' + (w ? 'Remove ' : 'Add ') + name(r.symbol) + (w ? ' from' : ' to') + ' watchlist" aria-pressed="' + w + '">' + (w ? '★' : '☆') + '</button><button type="button" class="fx-coin" data-sym="' + r.symbol + '"><strong>' + esc(name(r.symbol)) + '</strong><small>/USDT</small></button></td>' +
      '<td class="fx-p" data-p="' + r.symbol + '">' + price(r.price) + '</td><td class="' + cls(r.change24h) + '" data-c="' + r.symbol + '">' + pct(r.change24h) + '</td><td class="' + cls(r.chg_4h) + '">' + pct(r.chg_4h) + '</td><td class="' + cls(r.rs24) + '">' + (r.symbol === 'BTCUSDT' ? '-' : pct(r.rs24)) + '</td>' +
      '<td class="' + (r.rsi >= 70 ? 'down' : r.rsi <= 30 ? 'up' : '') + '">' + r.rsi + '</td><td>' + r.adx + '</td><td class="' + (r.rvol >= 3 ? 'hot' : r.rvol >= 2 ? 'warm' : '') + '">' + r.rvol.toFixed(1) + 'x</td><td><span class="fx-vb fx-vb-' + r.vcls[0] + '">' + r.vcls[1] + '</span></td><td class="fx-dots">' + dots(r) + '</td><td class="' + (r.macd_1h === 'bullish' ? 'up' : r.macd_1h === 'bearish' ? 'down' : '') + '">' + (r.macd_1h ? r.macd_1h.charAt(0).toUpperCase() + r.macd_1h.slice(1) : '-') + '</td><td>' + (r.funding_pct == null ? '-' : r.funding_pct.toFixed(4) + '%') + '</td><td class="fx-fl">' + fl + '</td></tr>';
  }).join('');
  $('fx-empty').hidden = list.length > 0; $('fx-count').textContent = list.length + ' of ' + S.rows.length + ' coins';
}
function csv() {
  var list = visibleRows(), p = S.payload, H = ['symbol', 'price', 'change_24h_pct', 'change_1h_pct', 'change_4h_pct', 'change_7d_pct', 'vs_btc_24h_pct', 'rs_score', 'momentum_score', 'rsi_1h', 'adx_1h', 'rvol_15m', 'atr_1h_pct', 'volatility_class', 'trend_15m', 'trend_1h', 'trend_4h', 'macd_1h', 'funding_pct', 'spread_pct', 'volume_24h_usdt', 'flags', 'data_generated_at_utc'];
  var lines = [H.join(',')].concat(list.map(function (r) { return [r.symbol, r.price, r.change24h, r.chg_1h, r.chg_4h, r.chg_7d, r.rs24 == null ? '' : +r.rs24.toFixed(2), r.rsScore, r.momScore, r.rsi, r.adx, r.rvol, r.atr_pct, r.vcls[1], r.trend_15m, r.trend_1h, r.trend_4h, r.macd_1h, r.funding_pct, r.spread_pct, r.volume24h, r.flags.join('|'), new Date(p.generated_at).toISOString()].map(function (v) { return v == null ? '' : /[",\n]/.test(String(v)) ? '"' + String(v).replace(/"/g, '""') + '"' : v; }).join(','); }));
  var blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' }), a = document.createElement('a');
  a.href = URL.createObjectURL(blob); a.download = 'knowlixa-futures-market-' + new Date(p.generated_at).toISOString().slice(0, 16).replace(/[-:T]/g, '') + 'Z.csv';
  document.body.appendChild(a); a.click(); setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 500);
}

/* ---------- watchlist + notifications ---------- */
function toggleWatch(sym) { var i = S.watch.indexOf(sym); if (i >= 0) S.watch.splice(i, 1); else S.watch.push(sym); save('fx-watch', S.watch); renderWatch(); renderTable(); renderHeat(); if (window.FXPanel && FXPanel.sym === sym) FXPanel.syncStar(); }
function renderWatch() {
  var box = $('fx-watch-cards'), list = S.watch.map(function (s) { return S.by[s]; }).filter(Boolean);
  $('fx-watch-empty').hidden = list.length > 0;
  box.innerHTML = list.map(function (r) { return '<button type="button" class="fx-wc" data-sym="' + r.symbol + '"><b>' + esc(name(r.symbol)) + '</b><span class="fx-p" data-p="' + r.symbol + '">' + price(r.price) + '</span><span class="' + cls(r.change24h) + '" data-c="' + r.symbol + '">' + pct(r.change24h) + '</span><small>' + (r.flags.length ? r.flags.map(function (f) { return FLAGS[f] || f; }).join(' · ') : 'No flags') + '</small></button>'; }).join('');
  var b = $('fx-notify'); b.setAttribute('aria-pressed', S.notify); b.textContent = S.notify ? 'Alerts on (while this page is open)' : 'Turn on alerts for my watchlist';
}
function notifyChanges() {
  var cur = {}; S.rows.forEach(function (r) { cur[r.symbol] = r.flags.slice(); });
  if (S.prevFlags && S.notify && window.Notification && Notification.permission === 'granted') {
    S.watch.forEach(function (s) { var now = cur[s] || [], was = S.prevFlags[s] || [], added = now.filter(function (f) { return was.indexOf(f) < 0; }); if (added.length) { try { new Notification(name(s) + ' flagged on Knowlixa', { body: added.map(function (f) { return FLAGS[f] + ': ' + (S.by[s].flag_notes[f] || FLAGHELP[f]); }).join('\n') + '\nMarket information only, not advice.', tag: 'fx-' + s }); } catch (e) {} } });
  }
  S.prevFlags = cur;
}
function toggleNotify() {
  if (!window.Notification) { $('fx-notify-note').textContent = 'This browser does not support notifications.'; return; }
  if (S.notify) { S.notify = false; save('fx-notify', false); renderWatch(); $('fx-notify-note').textContent = 'Alerts are off.'; return; }
  Notification.requestPermission().then(function (p) {
    S.notify = p === 'granted'; save('fx-notify', S.notify); renderWatch();
    $('fx-notify-note').textContent = S.notify ? 'Alerts are on. You get a notification when a coin on your watchlist gets a new flag. This works only while this page is open in your browser; nothing is sent from our server.' : 'Notifications were not allowed in your browser settings.';
  });
}

/* ---------- optional live prices (OKX public WebSocket) ---------- */
function toLive(sym) { return sym.replace(/USDT$/, '') + '-USDT-SWAP'; }
var pend = {}, raf = 0;
function flush() { raf = 0; Object.keys(pend).forEach(function (s) { var t = pend[s], r = S.by[s]; if (!r) return; r.price = t.price; if (t.open) r.change24h = (t.price / t.open - 1) * 100; qsa('[data-p="' + s + '"]').forEach(function (e) { e.textContent = price(r.price); e.classList.remove('flash'); void e.offsetWidth; e.classList.add('flash'); }); qsa('[data-c="' + s + '"]').forEach(function (e) { e.textContent = pct(r.change24h); e.className = e.className.replace(/\b(up|down)\b/g, '').trim() + ' ' + cls(r.change24h); }); if (s === 'BTCUSDT') { $('fx-btc-price').textContent = price(r.price); $('fx-btc-price').dataset.done = r.price; } if (window.FXPanel && FXPanel.sym === s) FXPanel.live(r); }); pend = {}; }
function liveOn() {
  var b = $('fx-live'); b.disabled = true; b.textContent = 'Connecting…';
  try { S.live = new WebSocket('wss://ws.okx.com:8443/ws/v5/public'); } catch (e) { return liveFail(); }
  var opened = false, timer = setTimeout(function () { if (!opened) liveFail(); }, 8000);
  S.live.onopen = function () { opened = true; clearTimeout(timer); S.liveOn = true; S.live.send(JSON.stringify({ op: 'subscribe', args: S.rows.map(function (r) { return { channel: 'tickers', instId: toLive(r.symbol) }; }) })); b.disabled = false; b.textContent = 'Live prices: on'; b.setAttribute('aria-pressed', 'true'); document.documentElement.classList.add('fx-live-on'); statusText(S.payload); };
  S.live.onmessage = function (m) { try { var j = JSON.parse(m.data); if (!j.data || !j.arg || j.arg.channel !== 'tickers') return; var d = j.data[0], sym = d.instId.replace('-USDT-SWAP', 'USDT'); if (!S.by[sym]) return; pend[sym] = { price: parseFloat(d.last), open: parseFloat(d.open24h) }; if (!raf) raf = requestAnimationFrame(flush); } catch (e) {} };
  S.live.onerror = function () { if (!opened) liveFail(); };
  S.live.onclose = function () { if (S.liveOn) liveOff('Live connection closed. Showing the last refresh again.'); };
}
function liveFail() { liveOff('Live prices could not connect from this browser or network. The page keeps using the 10-minute data.'); }
function liveOff(msg) { var b = $('fx-live'); S.liveOn = false; try { if (S.live) { S.live.onclose = null; S.live.close(); } } catch (e) {} S.live = null; b.disabled = false; b.textContent = 'Turn on live prices'; b.setAttribute('aria-pressed', 'false'); document.documentElement.classList.remove('fx-live-on'); if (msg) $('fx-live-note').textContent = msg; if (S.payload) { S.rows.forEach(function (r, i) { var o = S.payload.rows[i]; r.price = o.price; r.change24h = o.change24h; }); renderAll(); } }
function toggleLive() { if (S.liveOn) liveOff('Live prices are off.'); else { $('fx-live-note').textContent = 'Live prices come straight from OKX’s public feed to your browser. Indicators, flags and charts still update every 10 minutes.'; liveOn(); } }

/* ---------- sparkline (real BTC 1h closes) ---------- */
function sparkline() {
  fetch(BASE + 'candles/BTCUSDT-1h.json?_=' + Math.floor(Date.now() / 600000), { cache: 'default' }).then(function (r) { if (!r.ok) throw 0; return r.json(); }).then(function (j) {
    var c = j.candles.slice(-96), v = c.map(function (x) { return x[4]; }), mn = Math.min.apply(0, v), mx = Math.max.apply(0, v), W = 600, H = 170, pad = 8;
    var pts = v.map(function (y, i) { return [pad + i * (W - 2 * pad) / (v.length - 1), pad + (H - 2 * pad) * (1 - (y - mn) / (mx - mn || 1))]; });
    var d = 'M' + pts.map(function (p) { return p[0].toFixed(1) + ' ' + p[1].toFixed(1); }).join('L'), up = v[v.length - 1] >= v[0];
    $('fx-spark').innerHTML = '<defs><linearGradient id="fxg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="' + (up ? '#1EC98E' : '#FF5A6E') + '" stop-opacity=".35"/><stop offset="1" stop-color="' + (up ? '#1EC98E' : '#FF5A6E') + '" stop-opacity="0"/></linearGradient></defs><path d="' + d + 'L' + (W - pad) + ' ' + H + 'L' + pad + ' ' + H + 'Z" fill="url(#fxg)"/><path class="fx-spark-line" d="' + d + '" fill="none" stroke="' + (up ? '#1EC98E' : '#FF5A6E') + '" stroke-width="2.2" stroke-linejoin="round" stroke-linecap="round" pathLength="1"/>';
    $('fx-spark-cap').textContent = 'Bitcoin, last 4 days, hourly closes (' + price(mn) + ' to ' + price(mx) + '). Source: OKX candles.';
  }).catch(function () { $('fx-spark-cap').textContent = 'Chart data is not available right now.'; });
}

/* ---------- main render + data loading ---------- */
function renderAll() { derive(); renderHero(); renderTicker(); renderStats(); renderHeat(); renderLists(); renderTable(); renderWatch(); }
function getData() {
  var u = function (x) { return x + '?_=' + Date.now(); };
  return fetch(u(DATA_URL), { cache: 'no-store' }).then(function (r) { if (!r.ok) throw 0; return r.json(); }).catch(function () { return fetch(u(FALLBACK_URL), { cache: 'no-store' }).then(function (r) { if (!r.ok) throw 0; return r.json(); }); });
}
var first = true;
function refresh() {
  getData().then(function (p) {
    if (!p.rows || !p.rows.length) { $('fx-status').textContent = 'The scanner has no data right now. Please try again in a few minutes.'; $('fx-status').className = 'fx-status fx-stale'; return; }
    var changed = !S.payload || p.generated_at !== S.payload.generated_at;
    S.payload = p; statusText(p);
    if (!changed && !first) return;
    S.rows = p.rows; S.by = {}; S.rows.forEach(function (r) { S.by[r.symbol] = r; }); S.btc = S.by.BTCUSDT || null;
    notifyChanges(); renderAll(); document.documentElement.classList.add('fx-ready');
    if (window.FXPanel && FXPanel.sym) FXPanel.reload();
    if (first) { first = false; sparkline(); } if (S.liveOn) statusText(p);
  }).catch(function () { var s = $('fx-status'); s.textContent = 'Market data could not be loaded. Nothing shown here is current. Please try again later.'; s.className = 'fx-status fx-stale'; document.documentElement.classList.add('fx-is-stale'); });
}

/* ---------- events ---------- */
function bind() {
  document.addEventListener('click', function (e) {
    var star = e.target.closest('[data-star]'); if (star) { toggleWatch(star.dataset.star); return; }
    var t = e.target.closest('[data-sym]'); if (t && !t.closest('#fx-panel')) { e.preventDefault(); openPanel(t.dataset.sym); }
  });
  ['fx-filter', 'fx-sort'].forEach(function (i) { $(i).addEventListener('change', renderTable); }); $('fx-search').addEventListener('input', renderTable);
  qsa('.fx-chip[data-metric]').forEach(function (b) { b.addEventListener('click', function () { S.metric = b.dataset.metric; qsa('.fx-chip[data-metric]').forEach(function (x) { x.setAttribute('aria-pressed', x === b); }); renderHeat(); }); });
  $('fx-csv').addEventListener('click', csv); $('fx-notify').addEventListener('click', toggleNotify); $('fx-live').addEventListener('click', toggleLive);
  var rt; window.addEventListener('resize', function () { clearTimeout(rt); rt = setTimeout(function () { if (S.rows.length) renderHeat(); }, 150); });
  if (window.Notification && Notification.permission === 'denied') $('fx-notify').disabled = true;
  qsa('.fx-reveal').forEach(function (el) { if ('IntersectionObserver' in window && !reduced) { new IntersectionObserver(function (es, io) { es.forEach(function (x) { if (x.isIntersecting) { x.target.classList.add('in'); io.unobserve(x.target); } }); }, { rootMargin: '0px 0px -6% 0px' }).observe(el); } else el.classList.add('in'); });
}
var chartLoading;
function openPanel(sym) {
  if (window.FXPanel) return FXPanel.open(sym);
  if (!chartLoading) chartLoading = new Promise(function (res, rej) { var n = 0, done = function () { if (++n === 3) res(); }; ['vendor/lightweight-charts.standalone.production.js', 'fx-ind.js', 'fx-chart.js'].forEach(function (f) { var s = document.createElement('script'); s.src = BASE + f + (window.FX_V ? '?v=' + window.FX_V : ''); s.onload = done; s.onerror = rej; document.head.appendChild(s); }); });
  chartLoading.then(function () { FXPanel.init(S, { price: price, pct: pct, cls: cls, name: name, esc: esc, FLAGS: FLAGS, FLAGHELP: FLAGHELP, TREND: TREND, toggleWatch: toggleWatch, money: money }); FXPanel.open(sym); }).catch(function () { alert('The chart could not be loaded. Please try again.'); chartLoading = null; });
}
window.FX_STATE = S;
bind(); refresh(); setInterval(refresh, POLL_MS); setInterval(function () { if (S.payload) statusText(S.payload); }, 30000);
})();
