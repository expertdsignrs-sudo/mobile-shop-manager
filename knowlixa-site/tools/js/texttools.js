/* Knowlixa text and developer tools. All processing happens in the browser. Logic is exported as KXTxt for tests. */
(function (root) {
  var T = {};
  function lines(s) { return String(s == null ? '' : s).split(/\r\n|\r|\n/); }
  function words(s) { return String(s).replace(/([\p{Ll}\p{N}])(\p{Lu})/gu, '$1 $2').match(/[\p{L}\p{N}]+/gu) || []; }
  function cap(w) { return w ? w.charAt(0).toUpperCase() + w.slice(1) : w; }

  /* ---- case converter ---- */
  T.convertCase = function (text, kind) {
    text = String(text == null ? '' : text);
    if (kind === 'upper') return text.toUpperCase();
    if (kind === 'lower') return text.toLowerCase();
    if (kind === 'title') return text.toLowerCase().replace(/\p{L}[\p{L}\p{M}'\u2019]*/gu, cap);
    if (kind === 'sentence') return text.toLowerCase().replace(/(^\s*|[.!?\u06D4]\s+|\n\s*)(\p{L})/gu, function (m, a, b) { return a + b.toUpperCase(); });
    return lines(text).map(function (l) {
      var w = words(l).map(function (x) { return x.toLowerCase(); });
      if (!w.length) return '';
      if (kind === 'camel') return w[0] + w.slice(1).map(cap).join('');
      if (kind === 'pascal') return w.map(cap).join('');
      if (kind === 'snake') return w.join('_');
      if (kind === 'kebab') return w.join('-');
      if (kind === 'constant') return w.join('_').toUpperCase();
      return l;
    }).join('\n');
  };

  /* ---- remove duplicate lines ---- */
  T.dedupe = function (text, o) {
    o = o || {}; var seen = Object.create(null), out = [], all = lines(text), removed = 0;
    if (String(text) === '') return { text: '', removed: 0, kept: 0, total: 0 };
    all.forEach(function (l) {
      var k = o.trim ? l.trim() : l; if (o.ignoreCase) k = k.toLowerCase();
      if (k === '' && o.keepBlank) { out.push(l); return; }
      if (seen[k]) { removed++; return; }
      seen[k] = 1; out.push(l);
    });
    return { text: out.join('\n'), removed: removed, kept: out.length, total: all.length };
  };

  /* ---- sorter ---- */
  T.sortLines = function (text, o) {
    o = o || {}; var a = lines(text); if (String(text) === '') return '';
    if (o.removeBlank) a = a.filter(function (l) { return l.trim() !== ''; });
    var order = o.order || 'az', cmp = function (x, y) { return x.localeCompare(y, undefined, { sensitivity: o.ignoreCase ? 'base' : 'variant', numeric: !!o.natural }); };
    var idx = a.map(function (v, i) { return { v: v, i: i }; });
    if (order === 'az') idx.sort(function (p, q) { return cmp(p.v, q.v) || p.i - q.i; });
    else if (order === 'za') idx.sort(function (p, q) { return cmp(q.v, p.v) || p.i - q.i; });
    else if (order === 'len') idx.sort(function (p, q) { return p.v.length - q.v.length || p.i - q.i; });
    else if (order === 'numeric') idx.sort(function (p, q) {
      var x = parseFloat(p.v.replace(/,/g, '')), y = parseFloat(q.v.replace(/,/g, '')), nx = isNaN(x), ny = isNaN(y);
      if (nx && ny) return p.i - q.i; if (nx) return 1; if (ny) return -1; return x - y || p.i - q.i;
    });
    else if (order === 'reverse') idx.reverse();
    return idx.map(function (p) { return p.v; }).join('\n');
  };

  /* ---- spaces ---- */
  T.cleanSpaces = function (text, o) {
    o = o || {}; text = String(text == null ? '' : text);
    var a = lines(text).map(function (l) {
      if (o.collapse) l = l.replace(/[ \t\u00A0\u3000]{2,}/g, ' ');
      if (o.trimLines) l = l.trim();
      return l;
    });
    if (o.removeBlank) a = a.filter(function (l) { return l.trim() !== ''; });
    var out = a.join('\n');
    if (o.collapseBlank && !o.removeBlank) out = out.replace(/\n{3,}/g, '\n\n');
    if (o.trimAll) out = out.trim();
    return { text: out, removed: text.length - out.length };
  };

  /* ---- find and replace ---- */
  T.findReplace = function (text, find, repl, o) {
    o = o || {}; text = String(text == null ? '' : text); find = String(find == null ? '' : find); repl = String(repl == null ? '' : repl);
    if (find === '') return { text: text, count: 0, error: '' };
    var re, flags = 'g' + (o.matchCase ? '' : 'i');
    try {
      if (o.regex) re = new RegExp(find, flags);
      else {
        var esc = find.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        if (o.whole) esc = '(?<![\\p{L}\\p{N}_])' + esc + '(?![\\p{L}\\p{N}_])';
        re = new RegExp(esc, flags + 'u');
      }
    } catch (e) { return { text: text, count: 0, error: 'That pattern is not valid: ' + e.message.replace(/^Invalid regular expression: /, '') }; }
    var count = (text.match(re) || []).length;
    var out = o.regex ? text.replace(re, repl) : text.replace(re, function () { return repl; });
    return { text: out, count: count, error: '' };
  };

  /* ---- slug ---- */
  T.slugify = function (text, o) {
    o = o || {}; var sep = o.sep === '_' ? '_' : '-', max = parseInt(o.maxLen, 10) || 0, empty = 0;
    var out = lines(text).map(function (l) {
      if (!l.trim()) return '';
      var s = l.normalize('NFKD').replace(/\p{M}+/gu, '').toLowerCase().replace(/&/g, ' and ').replace(/[^a-z0-9]+/g, sep);
      s = s.replace(new RegExp('^\\' + sep + '+|\\' + sep + '+$', 'g'), '');
      if (max > 0 && s.length > max) { s = s.slice(0, max); var cut = s.lastIndexOf(sep); if (cut > max * 0.5) s = s.slice(0, cut); s = s.replace(new RegExp('\\' + sep + '+$'), ''); }
      if (!s) empty++;
      return s;
    });
    return { text: out.join('\n'), empty: empty };
  };

  /* ---- json ---- */
  function sortKeys(v) {
    if (Array.isArray(v)) return v.map(sortKeys);
    if (v && typeof v === 'object') { var r = {}; Object.keys(v).sort().forEach(function (k) { r[k] = sortKeys(v[k]); }); return r; }
    return v;
  }
  T.json = function (text, o) {
    o = o || {}; text = String(text == null ? '' : text);
    if (!text.trim()) return { ok: false, error: 'Paste some JSON first.' };
    var v;
    try { v = JSON.parse(text); } catch (e) {
      var msg = e.message, m = /position (\d+)/.exec(msg), where = '';
      if (m) { var pos = +m[1], before = text.slice(0, pos).split('\n'); where = ' (line ' + before.length + ', column ' + (before[before.length - 1].length + 1) + ')'; }
      return { ok: false, error: 'Not valid JSON: ' + msg.replace(/ in JSON at position \d+.*/, '').replace(/^JSON\.parse: /, '') + where };
    }
    var kind = Array.isArray(v) ? 'array with ' + v.length + (v.length === 1 ? ' item' : ' items') : (v && typeof v === 'object') ? 'object with ' + Object.keys(v).length + (Object.keys(v).length === 1 ? ' key' : ' keys') : typeof v;
    if (o.sortKeys) v = sortKeys(v);
    var mode = o.mode || 'format', out;
    if (mode === 'minify') out = JSON.stringify(v);
    else if (mode === 'validate') out = '';
    else out = JSON.stringify(v, null, o.indent === 'tab' ? '\t' : (parseInt(o.indent, 10) || 2));
    return { ok: true, text: out, info: 'Valid JSON: ' + kind + '.' };
  };

  /* ---- base64 ---- */
  T.base64 = function (text, o) {
    o = o || {}; text = String(text == null ? '' : text);
    try {
      if ((o.mode || 'encode') === 'encode') {
        var bytes = new TextEncoder().encode(text), bin = '';
        for (var i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
        var b = btoa(bin);
        if (o.urlSafe) b = b.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
        return { ok: true, text: b };
      }
      var s = text.replace(/\s+/g, '').replace(/-/g, '+').replace(/_/g, '/');
      if (!s) return { ok: true, text: '' };
      if (/[^A-Za-z0-9+/=]/.test(s) || s.replace(/=+$/, '').length % 4 === 1) return { ok: false, error: 'That is not valid Base64. Check for missing or extra characters.' };
      while (s.length % 4) s += '=';
      var raw = atob(s), arr = new Uint8Array(raw.length);
      for (var j = 0; j < raw.length; j++) arr[j] = raw.charCodeAt(j);
      return { ok: true, text: new TextDecoder('utf-8', { fatal: true }).decode(arr) };
    } catch (e) { return { ok: false, error: (o.mode === 'decode') ? 'The decoded data is not readable UTF-8 text. It may be a file or other binary data.' : 'Could not encode that text.' }; }
  };

  /* ---- lorem ipsum ---- */
  var LW = ('lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod tempor incididunt ut labore et dolore magna aliqua enim ad minim veniam quis nostrud exercitation ullamco laboris nisi aliquip ex ea commodo consequat duis aute irure in reprehenderit voluptate velit esse cillum fugiat nulla pariatur excepteur sint occaecat cupidatat non proident sunt culpa qui officia deserunt mollit anim id est laborum').split(' ');
  function rng(seed) { var s = seed >>> 0 || 1; return function () { s = (Math.imul(s, 1664525) + 1013904223) >>> 0; return s / 4294967296; }; }
  T.lorem = function (o) {
    o = o || {}; var type = o.type || 'paragraphs', n = Math.max(1, Math.min(type === 'words' ? 1000 : 100, parseInt(o.count, 10) || 1)), r = rng(2027), classic = o.classic !== false;
    function pick() { return LW[Math.floor(r() * LW.length)]; }
    function sentence(first) {
      var len = 6 + Math.floor(r() * 9), w = [];
      if (first) w = LW.slice(0, 8).slice(0, Math.min(len, 8)); 
      while (w.length < len) w.push(pick());
      var s = cap(w.join(' ')); if (len > 9) { var p = s.split(' '); p[4] = p[4] + ','; s = p.join(' '); }
      return s + '.';
    }
    if (type === 'words') { var w = []; if (classic) w = LW.slice(0, Math.min(n, 8)); while (w.length < n) w.push(pick()); return w.join(' '); }
    if (type === 'sentences') { var a = []; for (var i = 0; i < n; i++) a.push(sentence(classic && i === 0)); return a.join(' '); }
    var ps = []; for (var k = 0; k < n; k++) { var c = 3 + Math.floor(r() * 4), s = []; for (var j = 0; j < c; j++) s.push(sentence(classic && k === 0 && j === 0)); ps.push(s.join(' ')); }
    return ps.join('\n\n');
  };

  /* ---- uuid v4 ---- */
  T.uuid = function (o) {
    o = o || {}; var n = Math.max(1, Math.min(100, parseInt(o.count, 10) || 1)), c = root.crypto;
    if (!c || !c.getRandomValues) return { ok: false, error: 'This browser cannot create secure random values.' };
    var out = [];
    for (var i = 0; i < n; i++) {
      var b = new Uint8Array(16); c.getRandomValues(b); b[6] = (b[6] & 15) | 64; b[8] = (b[8] & 63) | 128;
      var h = Array.prototype.map.call(b, function (x) { return (x + 256).toString(16).slice(1); }).join('');
      var u = h.slice(0, 8) + '-' + h.slice(8, 12) + '-' + h.slice(12, 16) + '-' + h.slice(16, 20) + '-' + h.slice(20);
      if (o.noHyphens) u = u.replace(/-/g, ''); if (o.upper) u = u.toUpperCase(); out.push(u);
    }
    return { ok: true, text: out.join('\n') };
  };

  root.KXTxt = T;
  if (typeof module !== 'undefined' && module.exports) module.exports = T;
  if (typeof document === 'undefined') return;
  var host = document.querySelector('[data-tool="txt"]'); if (!host) return;

  /* ---- page wiring ---- */
  var mode = host.getAttribute('data-mode'), K = root.KX, $ = K.$, inp = $('in'), out = $('out');
  function opts() {
    var o = {}; host.querySelectorAll('[data-opt]').forEach(function (e) { o[e.getAttribute('data-opt')] = e.type === 'checkbox' ? e.checked : e.value; }); return o;
  }
  function show(res) {
    var bad = res.error || (res.ok === false && res.error);
    K.showError($('err'), bad || ''); out.value = bad ? '' : (res.text == null ? '' : res.text);
    $('info').textContent = bad ? '' : (res.info || ''); var has = !bad && out.value !== '';
    ['copy', 'dl', 'use'].forEach(function (id) { if ($(id)) $(id).disabled = !has; });
  }
  function run() {
    var o = opts(), t = inp ? inp.value : '', r;
    if (mode === 'case') r = { text: T.convertCase(t, o.kind) };
    else if (mode === 'dedupe') { var d = T.dedupe(t, o); r = { text: d.text, info: t ? d.removed + ' duplicate ' + (d.removed === 1 ? 'line' : 'lines') + ' removed. ' + d.kept + ' of ' + d.total + ' lines kept.' : '' }; }
    else if (mode === 'sort') r = { text: T.sortLines(t, o) };
    else if (mode === 'spaces') { var c = T.cleanSpaces(t, o); r = { text: c.text, info: t ? c.removed + ' characters removed.' : '' }; }
    else if (mode === 'replace') { var f = T.findReplace(t, o.find, o.repl, o); r = { text: f.text, error: f.error, info: o.find ? f.count + (f.count === 1 ? ' match replaced.' : ' matches replaced.') : '' }; }
    else if (mode === 'slug') { var s = T.slugify(t, o); r = { text: s.text, info: s.empty ? s.empty + ' line(s) had no letters A to Z or digits, so nothing was left. Write the title in English letters.' : '' }; }
    else if (mode === 'json') r = T.json(t, o);
    else if (mode === 'base64') r = T.base64(t, o);
    else if (mode === 'lorem') r = { text: T.lorem(o) };
    else if (mode === 'uuid') r = T.uuid(o);
    show(r);
  }
  if (inp) inp.addEventListener('input', run);
  host.addEventListener('change', run);
  host.addEventListener('input', function (e) { if (e.target !== inp && e.target.hasAttribute && e.target.hasAttribute('data-opt')) run(); });
  if ($('gen')) $('gen').addEventListener('click', run);
  $('copy').addEventListener('click', function () {
    var b = $('copy'), v = out.value, done = function () { b.textContent = 'Copied'; setTimeout(function () { b.textContent = 'Copy result'; }, 1500); };
    if (navigator.clipboard) navigator.clipboard.writeText(v).then(done, function () { out.select(); document.execCommand('copy'); done(); }); else { out.select(); document.execCommand('copy'); done(); }
  });
  $('dl').addEventListener('click', function () { K.download(new Blob([out.value], { type: 'text/plain;charset=utf-8' }), host.getAttribute('data-file') || 'result.txt'); });
  if ($('use')) $('use').addEventListener('click', function () { inp.value = out.value; run(); inp.focus(); });
  if ($('clear')) $('clear').addEventListener('click', function () { if (inp) inp.value = ''; run(); if (inp) inp.focus(); });
  run();
})(typeof window !== 'undefined' ? window : globalThis);
