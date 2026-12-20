/* Percentage calculator: pure functions (tested in Node) plus the page wiring. */
(function (root) {
  var P = {};
  function num(v) { if (v === '' || v == null) return NaN; var n = Number(String(v).replace(/,/g, '').trim()); return isFinite(n) ? n : NaN; }
  P.parse = num;
  P.percentOf = function (pct, of) { pct = num(pct); of = num(of); if (isNaN(pct) || isNaN(of)) return { ok: false, error: 'Enter both numbers.' }; return { ok: true, value: pct / 100 * of, formula: pct + '% of ' + of + ' = ' + pct + ' / 100 x ' + of }; };
  P.whatPercent = function (part, whole) { part = num(part); whole = num(whole); if (isNaN(part) || isNaN(whole)) return { ok: false, error: 'Enter both numbers.' }; if (whole === 0) return { ok: false, error: 'The whole cannot be zero.' }; return { ok: true, value: part / whole * 100, formula: part + ' / ' + whole + ' x 100' }; };
  P.change = function (from, to) { from = num(from); to = num(to); if (isNaN(from) || isNaN(to)) return { ok: false, error: 'Enter both numbers.' }; if (from === 0) return { ok: false, error: 'The starting value cannot be zero, because a change from zero has no percentage.' }; var v = (to - from) / Math.abs(from) * 100; return { ok: true, value: v, direction: v > 0 ? 'increase' : v < 0 ? 'decrease' : 'no change', formula: '(' + to + ' - ' + from + ') / ' + Math.abs(from) + ' x 100' }; };
  P.adjust = function (base, pct, dir) { base = num(base); pct = num(pct); if (isNaN(base) || isNaN(pct)) return { ok: false, error: 'Enter both numbers.' }; var f = dir === 'down' ? -1 : 1; return { ok: true, value: base * (1 + f * pct / 100), amount: base * pct / 100, formula: base + ' x (1 ' + (f > 0 ? '+' : '-') + ' ' + pct + '/100)' }; };
  P.reverse = function (part, pct) { part = num(part); pct = num(pct); if (isNaN(part) || isNaN(pct)) return { ok: false, error: 'Enter both numbers.' }; if (pct === 0) return { ok: false, error: 'The percentage cannot be zero.' }; return { ok: true, value: part / (pct / 100), formula: part + ' / (' + pct + ' / 100)' }; };
  root.KXPercent = P;
  if (typeof module !== 'undefined' && module.exports) module.exports = P;
  if (typeof document === 'undefined' || !document.querySelector('[data-tool="percentage"]')) return;
  var K = root.KX, $ = K.$;
  function bind(formId, outId, fn, render) {
    var form = $(formId), out = $(outId);
    function run(e) {
      if (e) e.preventDefault();
      var r = fn();
      out.hidden = false;
      if (!r.ok) { out.className = 'res bad'; out.textContent = r.error; return; }
      out.className = 'res good kx-res'; out.innerHTML = render(r);
    }
    form.addEventListener('submit', run);
    form.querySelectorAll('input,select').forEach(function (i) { i.addEventListener('input', function () { var any = true; form.querySelectorAll('input[type=text]').forEach(function (x) { if (x.value === '') any = false; }); if (any) run(); }); });
    form.addEventListener('reset', function () { out.hidden = true; });
  }
  var f = K.fmtNum;
  bind('f1', 'r1', function () { return P.percentOf($('a1').value, $('b1').value); }, function (r) { return '<b>' + f(r.value) + '</b><div class="hint">' + r.formula + '</div>'; });
  bind('f2', 'r2', function () { return P.whatPercent($('a2').value, $('b2').value); }, function (r) { return '<b>' + f(r.value) + '%</b><div class="hint">' + r.formula + '</div>'; });
  bind('f3', 'r3', function () { return P.change($('a3').value, $('b3').value); }, function (r) { return '<b>' + f(Math.abs(r.value)) + '%</b> ' + r.direction + '<div class="hint">' + r.formula + '</div>'; });
  bind('f4', 'r4', function () { return P.adjust($('a4').value, $('b4').value, $('d4').value); }, function (r) { return '<b>' + f(r.value) + '</b> (' + f(Math.abs(r.amount)) + ' ' + ($('d4').value === 'down' ? 'taken off' : 'added') + ')<div class="hint">' + r.formula + '</div>'; });
  bind('f5', 'r5', function () { return P.reverse($('a5').value, $('b5').value); }, function (r) { return '<b>' + f(r.value) + '</b><div class="hint">' + r.formula + '</div>'; });
})(typeof window !== 'undefined' ? window : globalThis);
