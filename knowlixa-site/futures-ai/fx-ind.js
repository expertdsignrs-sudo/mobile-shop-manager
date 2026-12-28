/* Indicator maths for the chart panel. Same definitions as kxfutures/indicators.py (EMA seeded with an SMA, Wilder RMA). */
(function (root) {
  function ema(x, n) {
    var o = new Array(x.length).fill(null); if (n < 1 || x.length < n) return o;
    var k = 2 / (n + 1), s = 0, i; for (i = 0; i < n; i++) s += x[i]; o[n - 1] = s / n;
    for (i = n; i < x.length; i++) o[i] = x[i] * k + o[i - 1] * (1 - k); return o;
  }
  function rma(x, n) {
    var o = new Array(x.length).fill(null); if (x.length < n) return o;
    var s = 0, i; for (i = 0; i < n; i++) s += x[i]; o[n - 1] = s / n;
    for (i = n; i < x.length; i++) o[i] = (o[i - 1] * (n - 1) + x[i]) / n; return o;
  }
  function rsi(c, n) {
    n = n || 14; var o = new Array(c.length).fill(null); if (c.length <= n) return o;
    var g = [], l = [], i; for (i = 1; i < c.length; i++) { var d = c[i] - c[i - 1]; g.push(d > 0 ? d : 0); l.push(d < 0 ? -d : 0); }
    var ag = rma(g, n), al = rma(l, n);
    for (i = 0; i < g.length; i++) if (ag[i] !== null) o[i + 1] = al[i] === 0 ? (ag[i] === 0 ? 50 : 100) : 100 - 100 / (1 + ag[i] / al[i]);
    return o;
  }
  function macd(c) {
    var f = ema(c, 12), s = ema(c, 26), line = [], i, first = -1;
    for (i = 0; i < c.length; i++) { line.push(f[i] === null || s[i] === null ? null : f[i] - s[i]); if (first < 0 && line[i] !== null) first = i; }
    var sig = new Array(c.length).fill(null), hist = new Array(c.length).fill(null);
    if (first >= 0 && c.length - first >= 9) {
      var e = ema(line.slice(first), 9); for (i = 0; i < e.length; i++) if (e[i] !== null) { sig[first + i] = e[i]; hist[first + i] = line[first + i] - e[i]; }
    }
    return { line: line, signal: sig, hist: hist };
  }
  function adx(h, l, c, n) {
    n = n || 14; var size = c.length, o = new Array(size).fill(null); if (size < 2 * n) return { adx: o, pdi: o.slice(), mdi: o.slice() };
    var pdm = [], mdm = [], tr = [], i;
    for (i = 1; i < size; i++) {
      var up = h[i] - h[i - 1], dn = l[i - 1] - l[i];
      pdm.push(up > dn && up > 0 ? up : 0); mdm.push(dn > up && dn > 0 ? dn : 0);
      tr.push(Math.max(h[i] - l[i], Math.abs(h[i] - c[i - 1]), Math.abs(l[i] - c[i - 1])));
    }
    var a = rma(tr, n), p = rma(pdm, n), m = rma(mdm, n), dx = [], pdi = new Array(size).fill(null), mdi = new Array(size).fill(null);
    for (i = 0; i < a.length; i++) {
      if (a[i] === null || a[i] === 0) { dx.push(null); continue; }
      var pi = 100 * p[i] / a[i], mi = 100 * m[i] / a[i]; pdi[i + 1] = pi; mdi[i + 1] = mi;
      dx.push(pi + mi === 0 ? 0 : 100 * Math.abs(pi - mi) / (pi + mi));
    }
    var first = dx.findIndex(function (v) { return v !== null; });
    if (first < 0) return { adx: o, pdi: pdi, mdi: mdi };
    var r = rma(dx.slice(first), n); for (i = 0; i < r.length; i++) if (r[i] !== null) o[first + i + 1] = r[i];
    return { adx: o, pdi: pdi, mdi: mdi };
  }
  var api = { ema: ema, rma: rma, rsi: rsi, macd: macd, adx: adx };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.FXI = api;
})(typeof window !== 'undefined' ? window : this);
