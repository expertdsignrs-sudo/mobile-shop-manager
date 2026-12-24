/* Knowlixa tools batch 4: WhatsApp link, password generator, zakat, unit converter, colour converter. Runs in the browser. Logic exported as KXTools for tests. */
(function (root) {
  var T = {};
  function num(v) { if (v === '' || v == null) return NaN; return Number(String(v).replace(/,/g, '')); }
  function r2(x) { return Math.round((x + Number.EPSILON) * 100) / 100; }
  T.fmt = function (n, d) { d = d == null ? 2 : d; return Number(n).toLocaleString('en-US', { minimumFractionDigits: d, maximumFractionDigits: d }); };

  /* ---- WhatsApp link ---- */
  T.waLink = function (country, number, message) {
    var raw = String(number || '').trim(), cc = String(country || '').replace(/\D/g, '');
    if (!raw) return { ok: false, error: 'Enter a phone number.' };
    if (/[^\d\s+()\-.]/.test(raw)) return { ok: false, error: 'The number can only contain digits, spaces and + ( ) - .' };
    var digits = raw.replace(/\D/g, ''), full;
    if (raw.charAt(0) === '+') full = digits;
    else if (digits.indexOf('00') === 0) full = digits.replace(/^0+/, '');
    else { if (!cc) return { ok: false, error: 'Enter the country code, or start the number with +.' }; full = cc + digits.replace(/^0+/, ''); }
    if (full.length < 8 || full.length > 15) return { ok: false, error: 'A full international number has 8 to 15 digits. This one has ' + full.length + '.' };
    var msg = String(message || '').trim(), link = 'https://wa.me/' + full + (msg ? '?text=' + encodeURIComponent(msg) : '');
    return { ok: true, number: full, link: link };
  };

  /* ---- password generator ---- */
  var SETS = { lower: 'abcdefghijkmnopqrstuvwxyz', upper: 'ABCDEFGHJKLMNPQRSTUVWXYZ', digits: '23456789', symbols: '!@#$%^&*()-_=+[]{};:,.?' };
  var FULL = { lower: 'abcdefghijklmnopqrstuvwxyz', upper: 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', digits: '0123456789' };
  T.randInt = function (n) {
    var c = root.crypto, buf = new Uint32Array(1), lim = Math.floor(4294967296 / n) * n;
    do { c.getRandomValues(buf); } while (buf[0] >= lim);
    return buf[0] % n;
  };
  T.password = function (len, opts, rnd) {
    rnd = rnd || T.randInt; len = Math.floor(num(len));
    if (!(len >= 4 && len <= 128)) return { ok: false, error: 'Choose a length from 4 to 128.' };
    var names = ['lower', 'upper', 'digits', 'symbols'].filter(function (k) { return opts[k]; });
    if (!names.length) return { ok: false, error: 'Select at least one type of character.' };
    if (len < names.length) return { ok: false, error: 'The length must be at least ' + names.length + ' to use every selected type.' };
    var sets = names.map(function (k) { return opts.noAmbiguous || k === 'symbols' ? SETS[k] : FULL[k]; });
    var pool = sets.join(''), out = sets.map(function (s) { return s.charAt(rnd(s.length)); });
    while (out.length < len) out.push(pool.charAt(rnd(pool.length)));
    for (var i = out.length - 1; i > 0; i--) { var j = rnd(i + 1), t = out[i]; out[i] = out[j]; out[j] = t; }
    var bits = Math.round(len * Math.log(pool.length) / Math.LN2), label = bits < 40 ? 'Weak' : bits < 60 ? 'Fair' : bits < 80 ? 'Strong' : 'Very strong';
    return { ok: true, password: out.join(''), bits: bits, label: label, poolSize: pool.length };
  };

  /* ---- zakat ---- */
  T.GOLD_NISAB_G = 87.48; T.SILVER_NISAB_G = 612.36;
  T.zakat = function (a) {
    var f = {}, k, keys = ['cash', 'gold', 'silver', 'goldPrice', 'silverPrice', 'business', 'receivable', 'debts'];
    for (var i = 0; i < keys.length; i++) { k = keys[i]; f[k] = a[k] === '' || a[k] == null ? 0 : num(a[k]); if (!(f[k] >= 0)) return { ok: false, error: 'Every amount must be a number, zero or more.' }; }
    var basis = a.basis === 'gold' ? 'gold' : 'silver';
    if (f.gold > 0 && !(f.goldPrice > 0)) return { ok: false, error: 'Enter today\u2019s price per gram of gold, to value your gold.' };
    if (f.silver > 0 && !(f.silverPrice > 0)) return { ok: false, error: 'Enter today\u2019s price per gram of silver, to value your silver.' };
    var nisabPrice = basis === 'gold' ? f.goldPrice : f.silverPrice;
    if (!(nisabPrice > 0)) return { ok: false, error: 'Enter today\u2019s price per gram of ' + basis + ' to find the nisab.' };
    var nisab = (basis === 'gold' ? T.GOLD_NISAB_G : T.SILVER_NISAB_G) * nisabPrice;
    var goldV = f.gold * f.goldPrice, silverV = f.silver * f.silverPrice, assets = f.cash + goldV + silverV + f.business + f.receivable, net = assets - f.debts;
    var due = net >= nisab && net > 0 ? net * 0.025 : 0;
    return { ok: true, assets: r2(assets), debts: r2(f.debts), net: r2(net), nisab: r2(nisab), basis: basis, payable: net >= nisab && net > 0, due: r2(due), goldValue: r2(goldV), silverValue: r2(silverV) };
  };

  /* ---- unit converter ---- */
  T.UNITS = {
    length: { base: 'm', u: { mm: ['Millimetre', 0.001], cm: ['Centimetre', 0.01], m: ['Metre', 1], km: ['Kilometre', 1000], in: ['Inch', 0.0254], ft: ['Foot', 0.3048], yd: ['Yard', 0.9144], mi: ['Mile', 1609.344] } },
    weight: { base: 'kg', u: { mg: ['Milligram', 1e-6], g: ['Gram', 0.001], kg: ['Kilogram', 1], t: ['Metric tonne', 1000], oz: ['Ounce', 0.028349523125], lb: ['Pound', 0.45359237], tola: ['Tola', 0.0116638038] } },
    area: { base: 'sq m', u: { sqm: ['Square metre', 1], sqft: ['Square foot', 0.09290304], sqyd: ['Square yard', 0.83612736], marla: ['Marla (272.25 sq ft)', 25.29285264], kanal: ['Kanal (20 marla)', 505.8570528], acre: ['Acre', 4046.8564224], ha: ['Hectare', 10000], sqkm: ['Square kilometre', 1000000] } },
    volume: { base: 'L', u: { ml: ['Millilitre', 0.001], l: ['Litre', 1], m3: ['Cubic metre', 1000], floz: ['US fluid ounce', 0.0295735295625], cup: ['US cup', 0.2365882365], gal: ['US gallon', 3.785411784] } },
    data: { base: 'B', u: { b: ['Byte', 1], kb: ['Kilobyte (1,000 B)', 1e3], mb: ['Megabyte (1,000,000 B)', 1e6], gb: ['Gigabyte (10^9 B)', 1e9], tb: ['Terabyte (10^12 B)', 1e12], kib: ['Kibibyte (1,024 B)', 1024], mib: ['Mebibyte (1,048,576 B)', 1048576], gib: ['Gibibyte (1,073,741,824 B)', 1073741824] } },
    temperature: { base: '', u: { c: ['Celsius', 0], f: ['Fahrenheit', 0], k: ['Kelvin', 0] } }
  };
  T.convert = function (cat, from, to, value) {
    var g = T.UNITS[cat], v = num(value);
    if (!g || !g.u[from] || !g.u[to]) return { ok: false, error: 'Choose the units.' };
    if (!isFinite(v)) return { ok: false, error: 'Enter a number to convert.' };
    var out;
    if (cat === 'temperature') {
      var c = from === 'c' ? v : from === 'f' ? (v - 32) * 5 / 9 : v - 273.15;
      if (c < -273.15 - 1e-9) return { ok: false, error: 'That is below absolute zero.' };
      out = to === 'c' ? c : to === 'f' ? c * 9 / 5 + 32 : c + 273.15;
    } else out = v * g.u[from][1] / g.u[to][1];
    return { ok: true, value: out };
  };
  T.fmtUnit = function (x) {
    if (x === 0) return '0'; var a = Math.abs(x);
    if (a >= 1e12 || a < 1e-6) return x.toExponential(6).replace(/\.?0+e/, 'e');
    return Number(x.toPrecision(10)).toLocaleString('en-US', { maximumFractionDigits: 10 });
  };

  /* ---- colour converter ---- */
  function clamp(x, a, b) { return Math.min(b, Math.max(a, x)); }
  function hex2(n) { var s = Math.round(n).toString(16); return s.length < 2 ? '0' + s : s; }
  T.rgbToHsl = function (r, g, b) {
    r /= 255; g /= 255; b /= 255; var mx = Math.max(r, g, b), mn = Math.min(r, g, b), h = 0, s = 0, l = (mx + mn) / 2, d = mx - mn;
    if (d) { s = l > 0.5 ? d / (2 - mx - mn) : d / (mx + mn); h = mx === r ? (g - b) / d + (g < b ? 6 : 0) : mx === g ? (b - r) / d + 2 : (r - g) / d + 4; h *= 60; }
    return [Math.round(h) % 360, Math.round(s * 100), Math.round(l * 100)];
  };
  T.hslToRgb = function (h, s, l) {
    h = ((h % 360) + 360) % 360 / 360; s /= 100; l /= 100;
    if (!s) { var v = Math.round(l * 255); return [v, v, v]; }
    var q = l < 0.5 ? l * (1 + s) : l + s - l * s, p = 2 * l - q;
    function f(t) { t = (t + 1) % 1; return t < 1 / 6 ? p + (q - p) * 6 * t : t < 0.5 ? q : t < 2 / 3 ? p + (q - p) * (2 / 3 - t) * 6 : p; }
    return [Math.round(f(h + 1 / 3) * 255), Math.round(f(h) * 255), Math.round(f(h - 1 / 3) * 255)];
  };
  function lum(r, g, b) { var a = [r, g, b].map(function (c) { c /= 255; return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); }); return 0.2126 * a[0] + 0.7152 * a[1] + 0.0722 * a[2]; }
  T.contrast = function (rgb1, rgb2) { var a = lum(rgb1[0], rgb1[1], rgb1[2]), b = lum(rgb2[0], rgb2[1], rgb2[2]); return r2((Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)); };
  T.colour = function (input) {
    var s = String(input || '').trim().toLowerCase(), m, rgb;
    if (!s) return { ok: false, error: 'Enter a colour such as #1b3a6b, rgb(27, 58, 107) or hsl(217, 59%, 26%).' };
    if ((m = /^#?([0-9a-f]{3}|[0-9a-f]{6})$/.exec(s))) { var h = m[1]; if (h.length === 3) h = h.replace(/./g, '$&$&'); rgb = [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)]; }
    else if ((m = /^rgb\(\s*(\d{1,3})\s*[, ]\s*(\d{1,3})\s*[, ]\s*(\d{1,3})\s*\)$/.exec(s))) { rgb = [+m[1], +m[2], +m[3]]; if (rgb.some(function (x) { return x > 255; })) return { ok: false, error: 'RGB values go from 0 to 255.' }; }
    else if ((m = /^hsl\(\s*(-?\d+(?:\.\d+)?)\s*[, ]\s*(\d{1,3})%?\s*[, ]\s*(\d{1,3})%?\s*\)$/.exec(s))) { if (+m[2] > 100 || +m[3] > 100) return { ok: false, error: 'Saturation and lightness go from 0 to 100 percent.' }; rgb = T.hslToRgb(+m[1], +m[2], +m[3]); }
    else return { ok: false, error: 'Not recognised. Use #rrggbb, rgb(r, g, b) or hsl(h, s%, l%).' };
    var hsl = T.rgbToHsl(rgb[0], rgb[1], rgb[2]);
    return { ok: true, rgb: rgb, hsl: hsl, hex: '#' + hex2(rgb[0]) + hex2(rgb[1]) + hex2(rgb[2]), cssRgb: 'rgb(' + rgb.join(', ') + ')', cssHsl: 'hsl(' + hsl[0] + ', ' + hsl[1] + '%, ' + hsl[2] + '%)',
      onWhite: T.contrast(rgb, [255, 255, 255]), onBlack: T.contrast(rgb, [0, 0, 0]) };
  };

  root.KXTools = T;
  if (typeof module !== 'undefined' && module.exports) module.exports = T;
  if (typeof document === 'undefined') return;
  var K = root.KX, $ = K && K.$;
  var host = document.querySelector('[data-tool="calc3"]');
  if (!host) return;
  var mode = host.getAttribute('data-mode');
  var v = function (n) { var e = host.querySelector('[data-f="' + n + '"]'); return e ? (e.type === 'checkbox' ? e.checked : e.value) : ''; };
  var cell = function (a, b) { return '<div><b>' + a + '</b><span>' + b + '</span></div>'; };
  var esc = function (s) { return String(s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); };
  var copy = function (text, btn) {
    var done = function () { var o = btn.textContent; btn.textContent = 'Copied'; setTimeout(function () { btn.textContent = o; }, 1500); };
    if (root.navigator && navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(done, function () { fallback(); }); else fallback();
    function fallback() { var t = document.createElement('textarea'); t.value = text; t.setAttribute('readonly', ''); t.style.position = 'fixed'; t.style.opacity = '0'; document.body.appendChild(t); t.select(); try { document.execCommand('copy'); done(); } catch (e) { btn.textContent = 'Press Ctrl+C'; } document.body.removeChild(t); }
  };
  var showCells = function (cells, err, extra) { K.showError($('err'), err || ''); $('res').innerHTML = err ? '' : cells.map(function (c) { return cell(c[0], c[1]); }).join(''); $('extra').innerHTML = err ? '' : (extra || ''); };

  if (mode === 'wa') {
    var runWa = function () {
      if (v('number') === '') { showCells([], ''); return; }
      var r = T.waLink(v('cc'), v('number'), v('msg'));
      if (!r.ok) { showCells([], r.error); return; }
      showCells([['+' + r.number, 'Full number']], '', '<div class="kx-linkbox"><label for="wlink">Your link</label><input id="wlink" type="text" readonly value="' + esc(r.link) + '"><div class="kx-bar"><button class="btn main" type="button" id="wcopy">Copy link</button><a class="btn alt" id="wopen" href="' + esc(r.link) + '" target="_blank" rel="noopener">Open in WhatsApp</a></div></div>');
      $('wcopy').addEventListener('click', function () { copy(r.link, this); });
    };
    host.addEventListener('input', runWa); runWa();
  } else if (mode === 'pw') {
    var cur = '';
    var runPw = function () {
      var r = T.password(v('len'), { lower: v('lower'), upper: v('upper'), digits: v('digits'), symbols: v('symbols'), noAmbiguous: v('amb') });
      $('lenv').textContent = v('len');
      if (!r.ok) { showCells([], r.error); cur = ''; return; }
      cur = r.password;
      showCells([[r.label, 'Strength (about ' + r.bits + ' bits)'], [String(r.password.length), 'Characters']], '', '<div class="kx-linkbox"><label for="pwout">Your password</label><input id="pwout" type="text" readonly value="' + esc(r.password) + '" spellcheck="false" autocomplete="off"><div class="kx-bar"><button class="btn main" type="button" id="pwcopy">Copy</button><button class="btn alt" type="button" id="pwnew">Generate another</button></div></div>');
      $('pwcopy').addEventListener('click', function () { copy(cur, this); }); $('pwnew').addEventListener('click', runPw);
    };
    host.addEventListener('change', runPw); $('f-len').addEventListener('input', runPw); runPw();
  } else if (mode === 'zakat') {
    var runZ = function () {
      var keys = ['cash', 'gold', 'silver', 'goldPrice', 'silverPrice', 'business', 'receivable', 'debts'], a = { basis: v('basis') }, any = false;
      keys.forEach(function (k) { a[k] = v(k); if (a[k] !== '') any = true; });
      if (!any) { showCells([], ''); return; }
      var r = T.zakat(a), f = T.fmt;
      if (!r.ok) { showCells([], r.error); return; }
      showCells([[f(r.due), r.payable ? 'Zakat due (2.5%)' : 'Zakat due'], [f(r.net), 'Net zakatable wealth'], [f(r.nisab), 'Nisab (' + r.basis + ')'], [f(r.assets), 'Total assets'], [f(r.debts), 'Debts deducted']], '',
        '<p class="hint">' + (r.payable ? 'Your net wealth is at or above the nisab, so zakat of 2.5% applies if you have held it for a full lunar year.' : 'Your net wealth is below the nisab, so zakat is not due on this calculation.') + '</p>');
    };
    host.addEventListener('input', runZ); host.addEventListener('change', runZ); runZ();
  } else if (mode === 'units') {
    var cat = $('f-cat'), from = $('f-from'), to = $('f-to');
    var fill = function () {
      var g = T.UNITS[cat.value], opts = Object.keys(g.u).map(function (k) { return '<option value="' + k + '">' + esc(g.u[k][0]) + '</option>'; }).join('');
      from.innerHTML = opts; to.innerHTML = opts; var ks = Object.keys(g.u); from.value = ks[cat.value === 'temperature' ? 0 : 2 % ks.length]; to.value = ks[1];
    };
    var runU = function () {
      if (v('val') === '') { showCells([], ''); return; }
      var r = T.convert(cat.value, from.value, to.value, v('val'));
      showCells(r.ok ? [[T.fmtUnit(r.value), T.UNITS[cat.value].u[to.value][0]]] : [], r.error);
    };
    cat.addEventListener('change', function () { fill(); runU(); }); host.addEventListener('input', runU); host.addEventListener('change', runU);
    $('swap').addEventListener('click', function () { var t = from.value; from.value = to.value; to.value = t; runU(); });
    fill(); runU();
  } else if (mode === 'colour') {
    var picker = $('f-pick'), txt = $('f-in');
    var runC = function (fromPicker) {
      if (fromPicker) txt.value = picker.value;
      var r = T.colour(txt.value); if (!txt.value) { showCells([], ''); $('sw').style.background = 'transparent'; return; }
      if (!r.ok) { showCells([], r.error); return; }
      $('sw').style.background = r.hex; picker.value = r.hex;
      var cells = [[r.hex, 'HEX'], [r.cssRgb, 'RGB'], [r.cssHsl, 'HSL'], [r.onWhite + ' : 1', 'Contrast on white'], [r.onBlack + ' : 1', 'Contrast on black']];
      showCells(cells, '', '<div class="kx-bar"><button class="btn main" type="button" data-c="' + esc(r.hex) + '">Copy HEX</button><button class="btn alt" type="button" data-c="' + esc(r.cssRgb) + '">Copy RGB</button><button class="btn alt" type="button" data-c="' + esc(r.cssHsl) + '">Copy HSL</button></div><p class="hint">WCAG asks for at least 4.5 : 1 for normal text and 3 : 1 for large text.</p>');
      Array.prototype.forEach.call($('extra').querySelectorAll('[data-c]'), function (b) { b.addEventListener('click', function () { copy(b.getAttribute('data-c'), b); }); });
    };
    txt.addEventListener('input', function () { runC(false); }); picker.addEventListener('input', function () { runC(true); }); txt.value = '#1b3a6b'; runC(false);
  }
})(typeof window !== 'undefined' ? window : globalThis);
