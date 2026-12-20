/* Pakistan salary tax calculator. Reads its rules from tax-rules.js. */
(function (root) {
  var S = {};
  var Rules = (typeof module !== 'undefined' && module.exports) ? require('./tax-rules.js') : root.KXTaxRules;
  S.years = function () { return Object.keys(Rules.years); };
  S.rules = function (year) { return Rules.years[year]; };
  S.tax = function (annual, year) {
    var y = Rules.years[year];
    if (!y) return { ok: false, error: 'Unknown tax year.' };
    annual = Number(annual);
    if (!isFinite(annual) || annual < 0) return { ok: false, error: 'Enter a salary of zero or more.' };
    var slab = null, i;
    for (i = 0; i < y.slabs.length; i++) { var s = y.slabs[i]; if (annual > s.from || i === 0) { if (s.to == null || annual <= s.to) { slab = s; break; } } }
    if (!slab) slab = y.slabs[y.slabs.length - 1];
    var base = slab.fixed + Math.max(0, annual - slab.from) * slab.rate;
    var surcharge = 0;
    if (y.surcharge && annual > y.surcharge.over) surcharge = base * y.surcharge.rate;
    var tax = Math.round(base + surcharge);
    // breakdown: how much of the income falls in each slab and what it adds (fixed amounts are the sum of the lower slabs)
    var rows = y.slabs.map(function (s) {
      var upper = s.to == null ? Infinity : s.to, inSlab = Math.max(0, Math.min(annual, upper) - s.from);
      return { from: s.from, to: s.to, rate: s.rate, income: inSlab, tax: inSlab * s.rate };
    });
    return { ok: true, year: year, annual: annual, tax: tax, monthlyTax: tax / 12, takeHomeAnnual: annual - tax, takeHomeMonthly: (annual - tax) / 12, effectiveRate: annual > 0 ? tax / annual : 0, marginalRate: slab.rate, surcharge: Math.round(surcharge), slabIndex: y.slabs.indexOf(slab), rows: rows };
  };
  root.KXSalaryTax = S;
  if (typeof module !== 'undefined' && module.exports) module.exports = S;
  if (typeof document === 'undefined' || !document.querySelector('[data-tool="salarytax"]')) return;
  var K = root.KX, $ = K.$, f = K.fmtNum;
  var sel = $('year');
  S.years().forEach(function (y) { var o = document.createElement('option'); o.value = y; o.textContent = Rules.years[y].label; sel.appendChild(o); });
  sel.value = Rules.defaultYear;
  var mode = 'monthly';
  function setMode(m) { mode = m; ['monthly', 'annual'].forEach(function (k) { $('m-' + k).setAttribute('aria-pressed', String(k === m)); }); $('amtlabel').textContent = m === 'monthly' ? 'Monthly taxable salary (Rs)' : 'Annual taxable salary (Rs)'; }
  $('m-monthly').addEventListener('click', function () { setMode('monthly'); }); $('m-annual').addEventListener('click', function () { setMode('annual'); });
  function showYear() {
    var y = Rules.years[sel.value];
    $('yearinfo').innerHTML = '<strong>' + y.label + '</strong>. Figures last checked by a person on ' + y.verified + '.';
    $('assume').innerHTML = y.assumptions.map(function (a) { return '<li>' + a.replace(/&/g, '&amp;').replace(/</g, '&lt;') + '</li>'; }).join('');
    $('sources').innerHTML = y.sources.map(function (s) { return '<li><a href="' + s.url + '" rel="noopener" target="_blank">' + s.name + '</a></li>'; }).join('');
    $('slabtable').innerHTML = y.slabs.map(function (s) { return '<tr><td>' + (s.from === 0 ? 'Up to ' + f(s.to, 0) : s.to == null ? 'Over ' + f(s.from, 0) : f(s.from + 1, 0) + ' to ' + f(s.to, 0)) + '</td><td class="n">' + f(s.fixed, 0) + '</td><td class="n">' + (s.rate * 100) + '%</td></tr>'; }).join('');
  }
  sel.addEventListener('change', function () { showYear(); run(); });
  function run(e) {
    if (e) e.preventDefault();
    var raw = $('amt').value.replace(/,/g, '').trim(), bonus = $('bonus').value.replace(/,/g, '').trim();
    var out = $('out'); K.showError($('err'), '');
    if (raw === '') { out.hidden = true; if (e) K.showError($('err'), 'Enter your salary.'); return; }
    var a = Number(raw), b = bonus === '' ? 0 : Number(bonus);
    if (!isFinite(a) || a < 0 || !isFinite(b) || b < 0) { out.hidden = true; K.showError($('err'), 'Enter numbers of zero or more.'); return; }
    var annual = (mode === 'monthly' ? a * 12 : a) + b, r = S.tax(annual, sel.value);
    if (!r.ok) { out.hidden = true; K.showError($('err'), r.error); return; }
    out.hidden = false;
    $('summary').innerHTML = [[ 'Rs ' + f(r.tax, 0), 'Income tax for the year'], ['Rs ' + f(Math.round(r.monthlyTax), 0), 'Tax per month'], ['Rs ' + f(Math.round(r.takeHomeMonthly), 0), 'Salary left per month, after income tax'], [(Math.round(r.effectiveRate * 1000) / 10) + '%', 'Average rate'], [(r.marginalRate * 100) + '%', 'Rate on your next rupee']].map(function (x) { return '<div><b>' + x[0] + '</b><span>' + x[1] + '</span></div>'; }).join('');
    $('annualline').textContent = 'Annual taxable income used: Rs ' + f(r.annual, 0) + ' (' + Rules.years[r.year].short + ').';
    $('rows').innerHTML = r.rows.filter(function (x) { return x.income > 0; }).map(function (x) { return '<tr><td>' + (x.from === 0 ? 'Up to ' + f(x.to, 0) : x.to == null ? 'Over ' + f(x.from, 0) : f(x.from + 1, 0) + ' to ' + f(x.to, 0)) + '</td><td class="n">' + f(x.income, 0) + '</td><td class="n">' + (x.rate * 100) + '%</td><td class="n">' + f(Math.round(x.tax), 0) + '</td></tr>'; }).join('');
  }
  $('f').addEventListener('submit', run);
  ['amt', 'bonus'].forEach(function (id) { $(id).addEventListener('input', function () { if ($('amt').value.trim() !== '') run(); }); });
  $('f').addEventListener('reset', function () { setTimeout(function () { $('out').hidden = true; K.showError($('err'), ''); }, 0); });
  showYear(); setMode('monthly');
})(typeof window !== 'undefined' ? window : globalThis);
