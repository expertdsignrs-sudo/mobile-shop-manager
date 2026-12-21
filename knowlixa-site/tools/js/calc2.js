/* Knowlixa calculators and image converter (batch 3). Everything runs in the browser. Logic exported as KXCalc for tests. */
(function (root) {
  var C = {};
  function num(v) { if (v === '' || v == null) return NaN; return Number(String(v).replace(/,/g, '')); }
  function r2(x) { return Math.round((x + Number.EPSILON) * 100) / 100; }
  C.fmt = function (n, d) { return Number(n).toLocaleString('en-US', { minimumFractionDigits: d == null ? 2 : d, maximumFractionDigits: d == null ? 2 : d }); };

  /* ---- discount ---- */
  C.discount = function (price, pct, pct2, tax) {
    price = num(price); pct = num(pct); pct2 = num(pct2 == null || pct2 === '' ? 0 : pct2); tax = num(tax == null || tax === '' ? 0 : tax);
    if (!(price >= 0)) return { ok: false, error: 'Enter the original price as a number, zero or more.' };
    if (!(pct >= 0 && pct <= 100)) return { ok: false, error: 'The discount must be between 0 and 100 percent.' };
    if (!(pct2 >= 0 && pct2 <= 100)) return { ok: false, error: 'The extra discount must be between 0 and 100 percent.' };
    if (!(tax >= 0 && tax <= 100)) return { ok: false, error: 'The tax must be between 0 and 100 percent.' };
    var a1 = price * pct / 100, p1 = price - a1, a2 = p1 * pct2 / 100, p2 = p1 - a2, t = p2 * tax / 100, fin = p2 + t, saved = price - p2;
    return { ok: true, price: price, firstOff: r2(a1), secondOff: r2(a2), afterDiscount: r2(p2), tax: r2(t), final: r2(fin), saved: r2(saved), effectivePct: price ? r2(saved / price * 100) : 0 };
  };
  C.originalFromSale = function (sale, pct) {
    sale = num(sale); pct = num(pct);
    if (!(sale >= 0)) return { ok: false, error: 'Enter the sale price as a number, zero or more.' };
    if (!(pct >= 0 && pct < 100)) return { ok: false, error: 'The discount must be at least 0 and less than 100 percent.' };
    var o = sale / (1 - pct / 100); return { ok: true, original: r2(o), saved: r2(o - sale) };
  };

  /* ---- BMI ---- */
  C.bmi = function (units, w, h1, h2) {
    w = num(w); h1 = num(h1); h2 = num(h2 == null || h2 === '' ? 0 : h2); var kg, m;
    if (units === 'imperial') { if (!(h1 >= 0) || !(h2 >= 0)) return { ok: false, error: 'Enter your height in feet and inches.' }; kg = w * 0.45359237; m = (h1 * 12 + h2) * 0.0254; }
    else { kg = w; m = h1 / 100; }
    if (!(kg >= 10 && kg <= 500)) return { ok: false, error: units === 'imperial' ? 'Enter a weight between 22 and 1,100 lb.' : 'Enter a weight between 10 and 500 kg.' };
    if (!(m >= 0.5 && m <= 2.6)) return { ok: false, error: units === 'imperial' ? 'Enter a height between 1 ft 8 in and 8 ft 6 in.' : 'Enter a height between 50 and 260 cm.' };
    var b = kg / (m * m), cat = b < 18.5 ? 'Underweight' : b < 25 ? 'Normal weight' : b < 30 ? 'Overweight' : 'Obesity';
    var lo = 18.5 * m * m, hi = 24.9 * m * m;
    return { ok: true, bmi: Math.round(b * 10) / 10, category: cat, lowKg: Math.round(lo * 10) / 10, highKg: Math.round(hi * 10) / 10, lowLb: Math.round(lo / 0.45359237), highLb: Math.round(hi / 0.45359237) };
  };

  /* ---- date difference ---- */
  function parse(s) { var m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(s || '')); if (!m) return null; var d = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3])); return d.getUTCFullYear() === +m[1] && d.getUTCMonth() === +m[2] - 1 && d.getUTCDate() === +m[3] ? d : null; }
  C.dateDiff = function (a, b) {
    var x = parse(a), y = parse(b); if (!x || !y) return { ok: false, error: 'Choose both dates.' };
    var swapped = false; if (x > y) { var t = x; x = y; y = t; swapped = true; }
    function addM(d, k) { var Y = d.getUTCFullYear(), M = d.getUTCMonth() + k, last = new Date(Date.UTC(Y, M + 1, 0)).getUTCDate(); return new Date(Date.UTC(Y, M, Math.min(d.getUTCDate(), last))); }
    var tm = (y.getUTCFullYear() - x.getUTCFullYear()) * 12 + y.getUTCMonth() - x.getUTCMonth(); if (addM(x, tm) > y) tm--;
    var yr = Math.floor(tm / 12), mo = tm % 12, dy = Math.round((y - addM(x, tm)) / 86400000);
    var days = Math.round((y - x) / 86400000), full = Math.floor(days / 7), bd = 0;
    var wd = x.getUTCDay(); bd = full * 5; for (var i = 0; i < days % 7; i++) { var w = (wd + i) % 7; if (w !== 0 && w !== 6) bd++; }
    return { ok: true, years: yr, months: mo, days: dy, totalDays: days, weeks: Math.floor(days / 7), remDays: days % 7, businessDays: bd, swapped: swapped };
  };

  /* ---- loan / installment ---- */
  C.loan = function (amount, rate, months, method, down) {
    amount = num(amount); rate = num(rate == null || rate === '' ? 0 : rate); months = Math.round(num(months)); down = num(down == null || down === '' ? 0 : down);
    if (!(amount > 0)) return { ok: false, error: 'Enter the price or loan amount, above zero.' };
    if (!(down >= 0 && down < amount)) return { ok: false, error: 'The down payment must be zero or more and less than the price.' };
    if (!(rate >= 0 && rate <= 200)) return { ok: false, error: 'Enter a yearly rate between 0 and 200 percent.' };
    if (!(months >= 1 && months <= 360)) return { ok: false, error: 'Enter a term between 1 and 360 months.' };
    var P = amount - down, pay, total, rows = [];
    if (method === 'flat') {
      var interest = P * rate / 100 * months / 12; total = P + interest; pay = total / months;
      var bal = P, ip = interest / months, pp = P / months;
      for (var i = 1; i <= months; i++) { bal -= pp; rows.push({ n: i, payment: r2(pay), principal: r2(pp), interest: r2(ip), balance: r2(Math.max(0, bal)) }); }
    } else {
      var r = rate / 1200;
      pay = r === 0 ? P / months : P * r / (1 - Math.pow(1 + r, -months)); total = pay * months;
      var b = P; for (var k = 1; k <= months; k++) { var ii = b * r, pr = pay - ii; b -= pr; rows.push({ n: k, payment: r2(pay), principal: r2(pr), interest: r2(ii), balance: r2(Math.max(0, Math.abs(b) < 0.005 ? 0 : b)) }); }
    }
    return { ok: true, financed: r2(P), monthly: r2(pay), total: r2(total), interest: r2(total - P), totalWithDown: r2(total + down), rows: rows, method: method === 'flat' ? 'flat' : 'reducing' };
  };

  root.KXCalc = C;
  if (typeof module !== 'undefined' && module.exports) module.exports = C;
  if (typeof document === 'undefined') return;
  var K = root.KX, $ = K && K.$;

  /* ---- calculators wiring ---- */
  var host = document.querySelector('[data-tool="calc2"]');
  if (host) {
    var mode = host.getAttribute('data-mode');
    var v = function (n) { var e = host.querySelector('[data-f="' + n + '"]'); return e ? e.value : ''; };
    var cell = function (a, b) { return '<div><b>' + a + '</b><span>' + b + '</span></div>'; };
    var show = function (cells, err, extra) {
      K.showError($('err'), err || ''); $('res').innerHTML = err ? '' : cells.map(function (c) { return cell(c[0], c[1]); }).join(''); $('extra').innerHTML = err ? '' : (extra || '');
    };
    var run = function () {
      var r, f = C.fmt;
      if (mode === 'discount') {
        if (v('mode') === 'reverse') { r = C.originalFromSale(v('price'), v('pct')); show(r.ok ? [[f(r.original), 'Original price'], [f(r.saved), 'You save']] : [], r.error); return; }
        if (v('price') === '' && v('pct') === '') { show([], ''); return; }
        r = C.discount(v('price'), v('pct'), v('pct2'), v('tax')); show(r.ok ? [[f(r.final), 'Final price'], [f(r.saved), 'You save'], [f(r.effectivePct) + '%', 'Total discount'], [f(r.afterDiscount), 'Price after discount'], [f(r.tax), 'Tax added']] : [], r.error);
      } else if (mode === 'bmi') {
        var imp = v('units') === 'imperial'; $('h2wrap').hidden = !imp; $('h1lab').textContent = imp ? 'Height: feet' : 'Height (cm)'; $('wlab').textContent = imp ? 'Weight (lb)' : 'Weight (kg)';
        if (v('w') === '' && v('h1') === '') { show([], ''); return; }
        r = C.bmi(v('units'), v('w'), v('h1'), v('h2'));
        show(r.ok ? [[r.bmi.toFixed(1), 'Your BMI'], [r.category, 'WHO adult category'], [imp ? r.lowLb + ' to ' + r.highLb + ' lb' : r.lowKg + ' to ' + r.highKg + ' kg', 'Weight range for BMI 18.5 to 24.9 at this height']] : [], r.error);
      } else if (mode === 'datediff') {
        r = C.dateDiff(v('a'), v('b')); if (!v('a') && !v('b')) { show([], ''); return; }
        show(r.ok ? [[r.years + ' y ' + r.months + ' m ' + r.days + ' d', 'Years, months and days'], [f(r.totalDays, 0), 'Total days'], [r.weeks + ' w ' + r.remDays + ' d', 'Weeks and days'], [f(r.businessDays, 0), 'Weekdays (Mon to Fri)']] : [], r.error, r.swapped ? '<p class="hint">The earlier date was used as the start.</p>' : '');
      } else if (mode === 'loan') {
        r = C.loan(v('amount'), v('rate'), v('months'), v('method'), v('down')); if (v('amount') === '') { show([], ''); return; }
        var tbl = '';
        if (r.ok) tbl = '<details class="q"><summary>Payment schedule (' + r.rows.length + ' months)</summary><div style="overflow:auto"><table class="kx-tbl"><thead><tr><th>#</th><th class="n">Payment</th><th class="n">Principal</th><th class="n">Interest</th><th class="n">Balance</th></tr></thead><tbody>' +
          r.rows.map(function (x) { return '<tr><td>' + x.n + '</td><td class="n">' + f(x.payment) + '</td><td class="n">' + f(x.principal) + '</td><td class="n">' + f(x.interest) + '</td><td class="n">' + f(x.balance) + '</td></tr>'; }).join('') + '</tbody></table></div></details>';
        show(r.ok ? [[f(r.monthly), 'Monthly installment'], [f(r.financed), 'Amount financed'], [f(r.interest), 'Total markup or interest'], [f(r.total), 'Total of installments'], [f(r.totalWithDown), 'Total paid including down payment']] : [], r.error, tbl);
      }
    };
    host.addEventListener('input', run); host.addEventListener('change', run);
    if (mode === 'datediff' && !v('a')) { var t = new Date(), iso = function (d) { return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); }; host.querySelector('[data-f=b]').value = iso(t); }
    run();
  }

  /* ---- image converter ---- */
  var ic = document.querySelector('[data-tool="imgconv"]');
  if (ic) {
    var files = [], list = $('list'), fmt = $('fmt'), q = $('q');
    var ext = { 'image/png': 'png', 'image/jpeg': 'jpg', 'image/webp': 'webp' };
    var sync = function () { $('qrow').hidden = fmt.value === 'image/png'; $('qv').textContent = Math.round(q.value * 100) + '%'; };
    var render = function () {
      list.innerHTML = ''; files.forEach(function (f, i) {
        var li = document.createElement('li'); li.className = 'kx-file'; var s = document.createElement('span'); s.textContent = f.name + ' (' + K.bytes(f.size) + ')';
        var st = document.createElement('span'); st.id = 'st' + i; st.className = 'hint'; li.appendChild(s); li.appendChild(st); list.appendChild(li);
      });
      $('go').disabled = !files.length; $('tools').hidden = !files.length;
    };
    var add = function (fl) {
      K.showError($('err'), ''); var bad = [];
      Array.prototype.forEach.call(fl, function (f) { if (/^image\/(png|jpeg|webp|gif|bmp)$/.test(f.type) && f.size < 50 * 1048576) files.push(f); else bad.push(f.name); });
      if (bad.length) K.showError($('err'), 'Skipped (not a supported image or over 50 MB): ' + bad.join(', ')); render();
    };
    $('file').addEventListener('change', function (e) { add(e.target.files); e.target.value = ''; });
    fmt.addEventListener('change', sync); q.addEventListener('input', sync); sync();
    $('reset').addEventListener('click', function () { files = []; $('outlist').innerHTML = ''; $('out').hidden = true; K.showError($('err'), ''); render(); });
    $('go').addEventListener('click', async function () {
      var type = fmt.value, done = 0; $('outlist').innerHTML = ''; $('go').disabled = true; K.showError($('err'), '');
      for (var i = 0; i < files.length; i++) {
        var f = files[i], st = $('st' + i);
        try {
          st.textContent = 'Converting...';
          var bmp = await createImageBitmap(f), cv = document.createElement('canvas'); cv.width = bmp.width; cv.height = bmp.height; var cx = cv.getContext('2d');
          if (type === 'image/jpeg') { cx.fillStyle = '#ffffff'; cx.fillRect(0, 0, cv.width, cv.height); }
          cx.drawImage(bmp, 0, 0); if (bmp.close) bmp.close();
          var blob = await new Promise(function (ok) { cv.toBlob(ok, type, type === 'image/png' ? undefined : +q.value); });
          if (!blob || blob.type !== type) throw new Error('This browser cannot save ' + ext[type].toUpperCase() + ' files.');
          var name = K.baseName(f.name) + '.' + ext[type]; st.textContent = 'Done: ' + K.bytes(blob.size); done++;
          var li = document.createElement('li'); li.className = 'kx-file'; var span = document.createElement('span'); span.textContent = name + ' (' + K.bytes(blob.size) + ', ' + cv.width + ' x ' + cv.height + ')';
          var b = document.createElement('button'); b.type = 'button'; b.className = 'btn alt'; b.textContent = 'Download'; (function (bl, nm) { b.addEventListener('click', function () { K.download(bl, nm); }); })(blob, name);
          li.appendChild(span); li.appendChild(b); $('outlist').appendChild(li);
        } catch (e) { st.textContent = 'Failed'; K.showError($('err'), (e && e.message) || 'One file could not be converted. It may be damaged.'); }
      }
      $('out').hidden = !done; $('go').disabled = false;
    });
    render();
  }
})(typeof window !== 'undefined' ? window : globalThis);
