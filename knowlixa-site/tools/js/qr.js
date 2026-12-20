/* QR code generator. Uses the bundled qrcode-generator library (MIT). Payload builders are pure and tested in Node. */
(function (root) {
  var Q = {};
  function esc(s) { return String(s).replace(/([\\;,:"])/g, '\\$1'); }
  Q.wifi = function (ssid, pass, type, hidden) {
    if (!ssid) return { ok: false, error: 'Enter the network name (SSID).' };
    type = type || 'WPA';
    if (type !== 'nopass' && !pass) return { ok: false, error: 'Enter the Wi-Fi password, or choose "No password".' };
    return { ok: true, text: 'WIFI:T:' + (type === 'nopass' ? 'nopass' : type) + ';S:' + esc(ssid) + ';' + (type === 'nopass' ? '' : 'P:' + esc(pass) + ';') + (hidden ? 'H:true;' : '') + ';' };
  };
  Q.phone = function (n) { var d = String(n || '').replace(/[^\d+]/g, ''); if (d.replace(/\D/g, '').length < 7) return { ok: false, error: 'Enter a phone number with at least 7 digits.' }; return { ok: true, text: 'tel:' + d }; };
  Q.whatsapp = function (n, msg) {
    var d = String(n || '').replace(/\D/g, '');
    if (d.length < 8 || d.length > 15) return { ok: false, error: 'Enter the number with country code, for example 923001234567.' };
    return { ok: true, text: 'https://wa.me/' + d + (msg ? '?text=' + encodeURIComponent(msg) : '') };
  };
  Q.text = function (t) { t = String(t == null ? '' : t); if (!t.trim()) return { ok: false, error: 'Enter some text or a web address.' }; return { ok: true, text: t.trim() }; };
  Q.contrast = function (fg, bg) {
    function lum(h) { var c = [1, 3, 5].map(function (i) { var v = parseInt(h.substr(i, 2), 16) / 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); }); return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]; }
    var a = lum(fg), b = lum(bg), hi = Math.max(a, b), lo = Math.min(a, b); return (hi + 0.05) / (lo + 0.05);
  };
  root.KXQr = Q;
  if (typeof module !== 'undefined' && module.exports) module.exports = Q;
  if (typeof document === 'undefined' || !document.querySelector('[data-tool="qr"]')) return;
  var K = root.KX, $ = K.$, kind = 'text', last = null;
  function payload() {
    if (kind === 'text') return Q.text($('t-text').value);
    if (kind === 'wifi') return Q.wifi($('w-ssid').value, $('w-pass').value, $('w-type').value, $('w-hidden').checked);
    if (kind === 'phone') return Q.phone($('p-num').value);
    return Q.whatsapp($('a-num').value, $('a-msg').value);
  }
  function modules(text, level) {
    var qr = root.qrcode(0, level); qr.addData(text, 'Byte'); qr.make(); return qr;
  }
  function paint(qr, size, margin, fg, bg, canvas) {
    var n = qr.getModuleCount(), cell = Math.max(1, Math.floor(size / (n + margin * 2))), total = cell * (n + margin * 2);
    canvas.width = total; canvas.height = total; var g = canvas.getContext('2d');
    g.fillStyle = bg; g.fillRect(0, 0, total, total); g.fillStyle = fg;
    for (var r = 0; r < n; r++) for (var c = 0; c < n; c++) if (qr.isDark(r, c)) g.fillRect((c + margin) * cell, (r + margin) * cell, cell, cell);
    return total;
  }
  function svg(qr, margin, fg, bg) {
    var n = qr.getModuleCount(), t = n + margin * 2, d = '';
    for (var r = 0; r < n; r++) for (var c = 0; c < n; c++) if (qr.isDark(r, c)) d += 'M' + (c + margin) + ' ' + (r + margin) + 'h1v1h-1z';
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ' + t + ' ' + t + '" shape-rendering="crispEdges"><rect width="' + t + '" height="' + t + '" fill="' + bg + '"/><path d="' + d + '" fill="' + fg + '"/></svg>';
  }
  function make(e) {
    if (e) e.preventDefault();
    var p = payload(), err = $('err'); K.showError(err, '');
    if (!p.ok) { $('out').hidden = true; K.showError(err, p.error); return; }
    var fg = $('fg').value, bg = $('bg').value, ratio = Q.contrast(fg, bg);
    $('warn').hidden = ratio >= 4; if (ratio < 4) $('warn').textContent = 'Low contrast between the two colours. Many phones will not be able to scan this code. Use a dark colour on a light background.';
    var qr;
    try { qr = modules(p.text, $('ec').value); } catch (x) { $('out').hidden = true; K.showError(err, 'That is too much data for one QR code. Shorten the text or lower the error correction level.'); return; }
    var total = paint(qr, Number($('size').value), Number($('margin').value), fg, bg, $('cv'));
    last = { qr: qr, fg: fg, bg: bg, margin: Number($('margin').value), text: p.text };
    $('out').hidden = false; $('meta').textContent = total + ' x ' + total + ' px | ' + qr.getModuleCount() + ' x ' + qr.getModuleCount() + ' modules';
  }
  function setKind(k) { kind = k; ['text', 'wifi', 'phone', 'whatsapp'].forEach(function (x) { $('k-' + x).setAttribute('aria-pressed', String(x === k)); $('box-' + x).hidden = x !== k; }); $('out').hidden = true; K.showError($('err'), ''); }
  ['text', 'wifi', 'phone', 'whatsapp'].forEach(function (k) { $('k-' + k).addEventListener('click', function () { setKind(k); }); });
  $('f').addEventListener('submit', make);
  $('png').addEventListener('click', function () { if (!last) return; $('cv').toBlob(function (b) { K.download(b, 'qr-code.png'); }, 'image/png'); });
  $('svg').addEventListener('click', function () { if (!last) return; K.download(new Blob([svg(last.qr, last.margin, last.fg, last.bg)], { type: 'image/svg+xml' }), 'qr-code.svg'); });
  $('reset').addEventListener('click', function () { HTMLFormElement.prototype.reset.call($('f')); setKind('text'); last = null; $('out').hidden = true; });
  $('size').addEventListener('input', function () { $('sv').textContent = $('size').value + ' px'; }); $('sv').textContent = $('size').value + ' px';
  setKind('text');
})(typeof window !== 'undefined' ? window : globalThis);
