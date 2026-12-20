/* Image compressor and image resizer. Everything is done on a canvas in the browser. */
(function (root) {
  var I = {};
  I.MAX_PIXELS = 100000000; // refuse absurd sizes that would crash the browser tab
  I.resizeDims = function (w, h, o) {
    w = Number(w); h = Number(h);
    if (!(w > 0 && h > 0)) return { ok: false, error: 'The image size could not be read.' };
    var nw, nh;
    if (o.mode === 'percent') {
      var p = Number(o.percent);
      if (!(p > 0)) return { ok: false, error: 'Enter a percentage above zero.' };
      nw = w * p / 100; nh = h * p / 100;
    } else {
      var ew = o.width === '' || o.width == null ? NaN : Number(o.width), eh = o.height === '' || o.height == null ? NaN : Number(o.height);
      if (isNaN(ew) && isNaN(eh)) return { ok: false, error: 'Enter a width, a height, or both.' };
      if ((!isNaN(ew) && !(ew > 0)) || (!isNaN(eh) && !(eh > 0))) return { ok: false, error: 'Width and height must be above zero.' };
      if (o.keepRatio) {
        if (!isNaN(ew) && !isNaN(eh)) { var s = Math.min(ew / w, eh / h); nw = w * s; nh = h * s; }
        else if (!isNaN(ew)) { nw = ew; nh = h * ew / w; }
        else { nh = eh; nw = w * eh / h; }
      } else { nw = isNaN(ew) ? w : ew; nh = isNaN(eh) ? h : eh; }
    }
    nw = Math.max(1, Math.round(nw)); nh = Math.max(1, Math.round(nh));
    if (nw * nh > I.MAX_PIXELS) return { ok: false, error: 'That size is too large for a browser to handle. Choose a smaller size.' };
    return { ok: true, w: nw, h: nh };
  };
  I.limitDims = function (w, h, maxSide) { // shrink so the longest side is at most maxSide; never enlarge
    maxSide = Number(maxSide);
    if (!(maxSide > 0) || Math.max(w, h) <= maxSide) return { w: w, h: h };
    var s = maxSide / Math.max(w, h); return { w: Math.max(1, Math.round(w * s)), h: Math.max(1, Math.round(h * s)) };
  };
  I.extFor = function (mime) { return mime === 'image/jpeg' ? 'jpg' : mime === 'image/webp' ? 'webp' : 'png'; };
  I.outName = function (name, mime, suffix) { return String(name || 'image').replace(/\.[^.]+$/, '') + suffix + '.' + I.extFor(mime); };
  I.savings = function (before, after) { return before > 0 ? Math.round((1 - after / before) * 100) : 0; };
  root.KXImage = I;
  if (typeof module !== 'undefined' && module.exports) module.exports = I;
  if (typeof document === 'undefined') return;
  var mode = document.querySelector('[data-tool="image-compress"]') ? 'compress' : document.querySelector('[data-tool="image-resize"]') ? 'resize' : null;
  if (!mode) return;
  var K = root.KX, $ = K.$, items = [], busy = false;

  function loadBitmap(file) {
    if (root.createImageBitmap) return createImageBitmap(file).catch(function () { return viaImg(file); });
    return viaImg(file);
  }
  function viaImg(file) {
    return new Promise(function (ok, no) {
      var u = URL.createObjectURL(file), im = new Image();
      im.onload = function () { URL.revokeObjectURL(u); ok(im); };
      im.onerror = function () { URL.revokeObjectURL(u); no(new Error('This image could not be opened. It may be damaged or in a format your browser cannot read (for example HEIC).')); };
      im.src = u;
    });
  }
  function toBlob(canvas, type, q) { return new Promise(function (ok, no) { canvas.toBlob(function (b) { b ? ok(b) : no(new Error('Your browser could not create this file type.')); }, type, q); }); }
  function render(bmp, w, h, type) {
    var c = document.createElement('canvas'); c.width = w; c.height = h;
    var g = c.getContext('2d');
    if (type === 'image/jpeg') { g.fillStyle = '#ffffff'; g.fillRect(0, 0, w, h); } // JPEG has no transparency
    g.imageSmoothingQuality = 'high'; g.drawImage(bmp, 0, 0, w, h);
    return c;
  }
  function chosenType(file) {
    var v = $('fmt').value;
    if (v === 'same') return file.type === 'image/png' ? 'image/png' : file.type === 'image/webp' ? 'image/webp' : 'image/jpeg';
    return v;
  }
  async function process(it) {
    var bmp = await loadBitmap(it.file), w = bmp.width, h = bmp.height;
    if (w * h > I.MAX_PIXELS) throw new Error('This image is too large to process in a browser.');
    var type = chosenType(it.file), nw = w, nh = h;
    if (mode === 'resize') {
      var d = I.resizeDims(w, h, { mode: $('mode').value, width: $('w').value, height: $('h').value, percent: $('pct').value, keepRatio: $('lock').checked });
      if (!d.ok) throw new Error(d.error);
      nw = d.w; nh = d.h;
    } else {
      var l = I.limitDims(w, h, $('maxside').value); nw = l.w; nh = l.h;
    }
    var c = render(bmp, nw, nh, type), q = Number($('q').value) / 100;
    var blob = await toBlob(c, type, type === 'image/png' ? undefined : q);
    if (blob.type && blob.type !== type) throw new Error('Your browser cannot save ' + type.replace('image/', '').toUpperCase() + ' files. Choose JPEG instead.');
    if (bmp.close) bmp.close();
    return { blob: blob, type: type, w: nw, h: nh, ow: w, oh: h };
  }
  function draw() {
    var list = $('list'); list.innerHTML = '';
    items.forEach(function (it, i) {
      var li = document.createElement('div'); li.className = 'kx-th';
      var im = document.createElement('img'); im.alt = 'Preview of ' + it.file.name; im.src = it.url; li.appendChild(im);
      var p = document.createElement('p');
      if (it.error) p.textContent = it.file.name + ': ' + it.error;
      else if (it.res) p.textContent = it.file.name + ' | ' + K.bytes(it.file.size) + ' to ' + K.bytes(it.res.blob.size) + ' (' + (it.res.blob.size <= it.file.size ? '-' + I.savings(it.file.size, it.res.blob.size) + '%' : '+' + Math.abs(I.savings(it.file.size, it.res.blob.size)) + '%, larger') + ') | ' + it.res.w + ' x ' + it.res.h;
      else p.textContent = it.file.name + ' | ' + K.bytes(it.file.size) + (it.ow ? ' | ' + it.ow + ' x ' + it.oh : '');
      li.appendChild(p);
      var row = document.createElement('div');
      if (it.res) { var b = document.createElement('button'); b.type = 'button'; b.className = 'btn main'; b.textContent = 'Download'; b.addEventListener('click', function () { K.download(it.res.blob, I.outName(it.file.name, it.res.type, mode === 'compress' ? '-compressed' : '-' + it.res.w + 'x' + it.res.h)); }); li.appendChild(b); }
      var rm = document.createElement('button'); rm.type = 'button'; rm.className = 'btn alt'; rm.textContent = 'Remove'; rm.addEventListener('click', function () { URL.revokeObjectURL(it.url); items.splice(i, 1); draw(); }); li.appendChild(rm);
      list.appendChild(li);
    });
    $('tools').hidden = items.length === 0;
    var done = items.filter(function (x) { return x.res; });
    $('all').hidden = done.length < 2;
    if (done.length) {
      var before = done.reduce(function (s, x) { return s + x.file.size; }, 0), after = done.reduce(function (s, x) { return s + x.res.blob.size; }, 0);
      $('sum').hidden = false;
      $('sum').innerHTML = '<div><b>' + done.length + '</b><span>Images done</span></div><div><b>' + K.bytes(before) + '</b><span>Before</span></div><div><b>' + K.bytes(after) + '</b><span>After</span></div><div><b>' + (after <= before ? '-' + I.savings(before, after) + '%' : '+' + Math.abs(I.savings(before, after)) + '%') + '</b><span>Change</span></div>';
    } else $('sum').hidden = true;
  }
  async function run() {
    if (busy || !items.length) return;
    busy = true; K.showError($('err'), ''); $('go').disabled = true; var errs = [];
    for (var i = 0; i < items.length; i++) {
      $('prog').style.width = Math.round(i / items.length * 100) + '%'; $('prog').parentNode.hidden = false;
      try { items[i].res = await process(items[i]); items[i].error = ''; } catch (e) { items[i].res = null; items[i].error = e.message; errs.push(items[i].file.name + ': ' + e.message); }
    }
    $('prog').style.width = '100%'; setTimeout(function () { $('prog').parentNode.hidden = true; }, 600);
    busy = false; $('go').disabled = false; draw();
    if (errs.length) K.showError($('err'), errs.join(' '));
    var warn = items.filter(function (x) { return x.res && x.res.blob.size >= x.file.size; }).length;
    $('warn').hidden = !warn; if (warn) $('warn').textContent = warn + ' image(s) came out the same size or larger than the original. Lower the quality, reduce the size, or keep the original file.';
  }
  async function add(files, bad) {
    K.showError($('err'), bad.length ? bad.length + ' file(s) skipped. Use JPG, PNG, WebP, GIF or BMP images. HEIC photos are not supported by browsers.' : '');
    for (var i = 0; i < files.length; i++) {
      var f = files[i];
      if (f.size === 0) { K.showError($('err'), f.name + ' is empty.'); continue; }
      var it = { file: f, url: URL.createObjectURL(f), res: null, error: '' };
      try { var b = await loadBitmap(f); it.ow = b.width; it.oh = b.height; if (b.close) b.close(); } catch (e) { URL.revokeObjectURL(it.url); K.showError($('err'), f.name + ': ' + e.message); continue; }
      items.push(it);
    }
    draw();
    if (mode === 'resize' && items[0] && !$('w').value && !$('h').value && $('mode').value === 'px') { $('w').value = items[0].ow; $('h').value = items[0].oh; ratio = items[0].ow / items[0].oh; }
  }
  var ratio = 1;
  KX.drop({ zone: $('zone'), input: $('file'), test: KX.isImage, onFiles: add });
  $('go').addEventListener('click', run);
  $('reset').addEventListener('click', function () { items.forEach(function (x) { URL.revokeObjectURL(x.url); }); items = []; K.showError($('err'), ''); $('warn').hidden = true; draw(); });
  $('all').addEventListener('click', function () { var done = items.filter(function (x) { return x.res; }); done.forEach(function (it, i) { setTimeout(function () { K.download(it.res.blob, I.outName(it.file.name, it.res.type, mode === 'compress' ? '-compressed' : '-' + it.res.w + 'x' + it.res.h)); }, i * 400); }); });
  $('q').addEventListener('input', function () { $('qv').textContent = $('q').value + '%'; });
  $('qv').textContent = $('q').value + '%';
  if (mode === 'resize') {
    function sync() { var p = $('mode').value === 'percent'; $('pxbox').hidden = p; $('pctbox').hidden = !p; }
    $('mode').addEventListener('change', sync); sync();
    $('w').addEventListener('input', function () { if ($('lock').checked && $('w').value && items[0]) $('h').value = Math.round(Number($('w').value) / ratio); });
    $('h').addEventListener('input', function () { if ($('lock').checked && $('h').value && items[0]) $('w').value = Math.round(Number($('h').value) * ratio); });
    document.querySelectorAll('[data-preset]').forEach(function (b) { b.addEventListener('click', function () { $('mode').value = 'px'; sync(); $('lock').checked = true; $('w').value = b.getAttribute('data-preset'); $('h').value = ''; if (items[0]) $('h').value = Math.round(Number($('w').value) / ratio); }); });
  }
  $('fmt').addEventListener('change', function () { var png = $('fmt').value === 'image/png'; $('qwrap').hidden = png; });
})(typeof window !== 'undefined' ? window : globalThis);
