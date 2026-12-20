/* Word and character counter. Works for English, Urdu and any script that separates words with spaces. */
(function (root) {
  var W = {};
  var seg = (typeof Intl !== 'undefined' && Intl.Segmenter) ? new Intl.Segmenter(undefined, { granularity: 'grapheme' }) : null;
  function graphemes(s) { if (seg) { var n = 0; for (var x of seg.segment(s)) { n++; void x; } return n; } return Array.from(s).length; }
  W.count = function (text) {
    text = String(text == null ? '' : text);
    var trimmed = text.trim();
    var words = trimmed ? trimmed.split(/\s+/).filter(Boolean) : [];
    var noSpace = text.replace(/\s/g, '');
    var sentences = trimmed ? (trimmed.match(/[^.!?\u06D4\u061F]+[.!?\u06D4\u061F]+|[^.!?\u06D4\u061F]+$/g) || []).filter(function (s) { return /\S/.test(s); }).length : 0;
    var paragraphs = trimmed ? trimmed.split(/\n\s*\n/).filter(function (p) { return /\S/.test(p); }).length : 0;
    var lines = text === '' ? 0 : text.split(/\r\n|\r|\n/).length;
    var freq = {};
    words.forEach(function (w) { var k = w.toLowerCase().replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, ''); if (k.length > 2) freq[k] = (freq[k] || 0) + 1; });
    var top = Object.keys(freq).map(function (k) { return { word: k, count: freq[k] }; }).sort(function (a, b) { return b.count - a.count || (a.word < b.word ? -1 : 1); }).slice(0, 8);
    var longest = words.reduce(function (a, w) { var c = w.replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, ''); return c.length > a.length ? c : a; }, '');
    return {
      words: words.length, characters: graphemes(text), charactersNoSpaces: graphemes(noSpace), sentences: sentences, paragraphs: paragraphs, lines: lines,
      readingMinutes: words.length / 200, speakingMinutes: words.length / 130, top: top, longest: longest
    };
  };
  W.minutes = function (m) { if (m === 0) return '0 sec'; if (m < 1) return Math.max(1, Math.round(m * 60)) + ' sec'; var mm = Math.floor(m), s = Math.round((m - mm) * 60); return mm + ' min' + (s ? ' ' + s + ' sec' : ''); };
  root.KXWords = W;
  if (typeof module !== 'undefined' && module.exports) module.exports = W;
  if (typeof document === 'undefined' || !document.querySelector('[data-tool="wordcount"]')) return;
  var K = root.KX, $ = K.$, ta = $('text');
  function render() {
    var r = W.count(ta.value), f = function (n) { return K.fmtNum(n, 0); };
    var cells = [[f(r.words), 'Words'], [f(r.characters), 'Characters'], [f(r.charactersNoSpaces), 'No spaces'], [f(r.sentences), 'Sentences'], [f(r.paragraphs), 'Paragraphs'], [f(r.lines), 'Lines'], [W.minutes(r.readingMinutes), 'Reading time'], [W.minutes(r.speakingMinutes), 'Speaking time']];
    $('stats').innerHTML = cells.map(function (x) { return '<div><b>' + x[0] + '</b><span>' + x[1] + '</span></div>'; }).join('');
    var lim = parseInt($('limit').value, 10);
    $('limmsg').textContent = lim > 0 ? (r.characters <= lim ? f(lim - r.characters) + ' characters left of ' + f(lim) : f(r.characters - lim) + ' characters over the limit of ' + f(lim)) : '';
    var tb = $('top'); tb.innerHTML = '';
    r.top.forEach(function (t) { var tr = document.createElement('tr'), a = document.createElement('td'), b = document.createElement('td'); a.textContent = t.word; b.textContent = t.count; b.className = 'n'; tr.appendChild(a); tr.appendChild(b); tb.appendChild(tr); });
    $('topwrap').hidden = !r.top.length;
  }
  ta.addEventListener('input', render); $('limit').addEventListener('input', render);
  $('clear').addEventListener('click', function () { ta.value = ''; render(); ta.focus(); });
  $('copy').addEventListener('click', function () { var s = ta.value; if (navigator.clipboard) navigator.clipboard.writeText(s).then(function () { $('copy').textContent = 'Copied'; setTimeout(function () { $('copy').textContent = 'Copy text'; }, 1500); }, function () { ta.select(); }); else ta.select(); });
  render();
})(typeof window !== 'undefined' ? window : globalThis);
