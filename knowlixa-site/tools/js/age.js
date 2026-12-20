/* Age calculator: calendar method (years, months, days). Dates are plain calendar dates, so time zones do not matter. */
(function (root) {
  var A = {};
  var DAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
  function parse(s) {
    var m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(s || '').trim());
    if (!m) return null;
    var y = +m[1], mo = +m[2], d = +m[3], dt = new Date(Date.UTC(y, mo - 1, d));
    if (dt.getUTCFullYear() !== y || dt.getUTCMonth() !== mo - 1 || dt.getUTCDate() !== d) return null;
    return { y: y, m: mo, d: d, utc: dt.getTime() };
  }
  function dim(y, m) { return new Date(Date.UTC(y, m, 0)).getUTCDate(); } // m is 1-12
  A.parse = parse;
  A.calc = function (dobStr, asOfStr) {
    var b = parse(dobStr), t = parse(asOfStr);
    if (!b) return { ok: false, error: 'Enter a valid date of birth.' };
    if (!t) return { ok: false, error: 'Enter a valid "age on" date.' };
    if (b.y < 1900) return { ok: false, error: 'The date of birth must be 1900 or later.' };
    if (b.utc > t.utc) return { ok: false, error: 'The date of birth is after the "age on" date.' };
    // largest whole number of months n such that DOB + n months (day clamped to the end of a shorter month) is not after the date
    var n = (t.y - b.y) * 12 + (t.m - b.m);
    function anchor(k) { var idx = b.y * 12 + (b.m - 1) + k, ay = Math.floor(idx / 12), am = idx % 12 + 1; return Date.UTC(ay, am - 1, Math.min(b.d, dim(ay, am))); }
    while (n > 0 && anchor(n) > t.utc) n -= 1;
    var years = Math.floor(n / 12), months = n % 12, days = Math.round((t.utc - anchor(n)) / 86400000);
    var totalDays = Math.round((t.utc - b.utc) / 86400000);
    // next birthday: 29 Feb birthdays are counted on 28 Feb in years that are not leap years
    function bday(y) { if (b.m === 2 && b.d === 29 && dim(y, 2) === 28) return Date.UTC(y, 1, 28); return Date.UTC(y, b.m - 1, b.d); }
    var ny = t.y; if (bday(ny) < t.utc) ny += 1;
    var next = bday(ny), toNext = Math.round((next - t.utc) / 86400000);
    var nd = new Date(next);
    return {
      ok: true, years: years, months: months, days: days, totalDays: totalDays, totalWeeks: Math.floor(totalDays / 7), totalMonths: years * 12 + months,
      totalHours: totalDays * 24, bornOn: DAYS[new Date(b.utc).getUTCDay()],
      nextBirthday: { date: nd.getUTCFullYear() + '-' + ('0' + (nd.getUTCMonth() + 1)).slice(-2) + '-' + ('0' + nd.getUTCDate()).slice(-2), inDays: toNext, turning: ny - b.y, weekday: DAYS[nd.getUTCDay()] }
    };
  };
  root.KXAge = A;
  if (typeof module !== 'undefined' && module.exports) module.exports = A;
  if (typeof document === 'undefined' || !document.querySelector('[data-tool="age"]')) return;
  var K = root.KX, $ = K.$;
  var today = new Date(); var iso = today.getFullYear() + '-' + ('0' + (today.getMonth() + 1)).slice(-2) + '-' + ('0' + today.getDate()).slice(-2);
  $('asof').value = iso; $('dob').max = iso;
  function run(e) {
    if (e) e.preventDefault();
    var r = A.calc($('dob').value, $('asof').value), out = $('out'), err = $('err');
    K.showError(err, r.ok ? '' : r.error); out.hidden = !r.ok;
    if (!r.ok) return;
    var f = K.fmtNum;
    $('big').innerHTML = '<b>' + r.years + '</b> years <b>' + r.months + '</b> months <b>' + r.days + '</b> days';
    $('stats').innerHTML = [[f(r.totalMonths, 0), 'Total months'], [f(r.totalWeeks, 0), 'Total weeks'], [f(r.totalDays, 0), 'Total days'], [f(r.totalHours, 0), 'Total hours'], [r.bornOn, 'Born on a']].map(function (x) { return '<div><b>' + x[0] + '</b><span>' + x[1] + '</span></div>'; }).join('');
    $('next').textContent = r.nextBirthday.inDays === 0 ? 'Birthday today. Turning ' + r.nextBirthday.turning + '.' : 'Next birthday: ' + r.nextBirthday.weekday + ', ' + r.nextBirthday.date + ' (in ' + f(r.nextBirthday.inDays, 0) + ' days), turning ' + r.nextBirthday.turning + '.';
  }
  $('f').addEventListener('submit', run);
  $('f').addEventListener('reset', function () { setTimeout(function () { $('asof').value = iso; $('out').hidden = true; K.showError($('err'), ''); }, 0); });
})(typeof window !== 'undefined' ? window : globalThis);
