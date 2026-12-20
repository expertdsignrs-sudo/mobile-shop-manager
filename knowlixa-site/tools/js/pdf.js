/* PDF merger, PDF compressor and image-to-PDF. Files are processed in the browser with pdf-lib (and pdf.js for the strong compression mode). */
(function (root) {
  var P = {};
  P.A4 = { w: 595.28, h: 841.89 };
  P.isPdfBytes = function (b) { if (!b || b.length < 5) return false; var s = ''; for (var i = 0; i < Math.min(1024, b.length - 4); i++) { if (b[i] === 0x25 && b[i + 1] === 0x50 && b[i + 2] === 0x44 && b[i + 3] === 0x46 && b[i + 4] === 0x2d) return true; } return false; };
  /* Page size for an image: "fit" makes the page the image size (in points at 96 dpi); "a4" fits the image inside A4 with a margin, choosing portrait or landscape to match the image. */
  P.imagePage = function (iw, ih, size, margin) {
    margin = Math.max(0, Number(margin) || 0);
    if (!(iw > 0 && ih > 0)) return null;
    if (size === 'fit') { var w = iw * 0.75, h = ih * 0.75; return { pw: w + margin * 2, ph: h + margin * 2, x: margin, y: margin, w: w, h: h }; }
    var land = iw > ih, pw = land ? P.A4.h : P.A4.w, ph = land ? P.A4.w : P.A4.h;
    var aw = pw - margin * 2, ah = ph - margin * 2, s = Math.min(aw / iw, ah / ih), w2 = iw * s, h2 = ih * s;
    return { pw: pw, ph: ph, x: (pw - w2) / 2, y: (ph - h2) / 2, w: w2, h: h2 };
  };
  P.pct = function (a, b) { return a > 0 ? Math.round((1 - b / a) * 100) : 0; };
  P.move = function (arr, i, d) { var j = i + d; if (j < 0 || j >= arr.length) return arr; var c = arr.slice(); var t = c[i]; c[i] = c[j]; c[j] = t; return c; };
  root.KXPdf = P;
  if (typeof module !== 'undefined' && module.exports) module.exports = P;
  if (typeof document === 'undefined') return;
  var tool = document.querySelector('[data-tool="pdf-merge"]') ? 'merge' : document.querySelector('[data-tool="pdf-compress"]') ? 'compress' : document.querySelector('[data-tool="image-pdf"]') ? 'img' : null;
  if (!tool) return;
  var K = root.KX, $ = K.$, items = [], result = null, busy = false;
  function msgFor(e) {
    var m = (e && e.message) || String(e);
    if (/encrypt/i.test(m)) return 'This PDF is password protected. Remove the password first, then try again.';
    if (/No PDF header|Failed to parse|Invalid|header/i.test(m)) return 'This file is not a valid PDF, or it is damaged.';
    return m;
  }
  function setBusy(b, text) { busy = b; $('go').disabled = b; $('status').textContent = text || ''; $('prog').parentNode.hidden = !b; }
  function progress(p) { $('prog').style.width = Math.round(p * 100) + '%'; }
  function showResult(blob, name, extra) {
    result = { blob: blob, name: name };
    $('out').hidden = false;
    $('stat').innerHTML = '<div><b>' + K.bytes(blob.size) + '</b><span>Result size</span></div>' + (extra || '');
  }
  function clearResult() { result = null; $('out').hidden = true; if ($('thumb')) $('thumb').innerHTML = ''; }
  $('dl').addEventListener('click', function () { if (result) K.download(result.blob, result.name); });
  $('open').addEventListener('click', function () { if (result) K.openBlob(result.blob); });
  $('reset').addEventListener('click', function () { items.forEach(function (x) { if (x.url) URL.revokeObjectURL(x.url); }); items = []; clearResult(); K.showError($('err'), ''); if (tool !== 'compress') draw(); else { $('fileinfo').hidden = true; $('go').disabled = true; } });

  /* ---------- list UI for merge / image-to-pdf ---------- */
  function draw() {
    var ul = $('files'); ul.innerHTML = '';
    items.forEach(function (it, i) {
      var li = document.createElement('li'); li.className = 'kx-file';
      if (it.url) { var im = document.createElement('img'); im.src = it.url; im.alt = 'Preview of ' + it.file.name; li.appendChild(im); }
      var nm = document.createElement('span'); nm.className = 'nm'; nm.textContent = (i + 1) + '. ' + it.file.name; li.appendChild(nm);
      var mt = document.createElement('span'); mt.className = 'mt'; mt.textContent = K.bytes(it.file.size) + (it.pages ? ' | ' + it.pages + ' page' + (it.pages > 1 ? 's' : '') : '') + (it.w ? ' | ' + it.w + ' x ' + it.h : ''); li.appendChild(mt);
      [['Move up', '\u2191', function () { items = P.move(items, i, -1); clearResult(); draw(); }, i === 0], ['Move down', '\u2193', function () { items = P.move(items, i, 1); clearResult(); draw(); }, i === items.length - 1], ['Remove', '\u00d7', function () { if (it.url) URL.revokeObjectURL(it.url); items.splice(i, 1); clearResult(); draw(); }, false]].forEach(function (b) {
        var bt = document.createElement('button'); bt.type = 'button'; bt.className = 'kx-ib'; bt.textContent = b[1]; bt.setAttribute('aria-label', b[0] + ' ' + it.file.name); bt.disabled = b[3]; bt.addEventListener('click', b[2]); li.appendChild(bt);
      });
      ul.appendChild(li);
    });
    $('go').disabled = items.length < (tool === 'merge' ? 2 : 1) || busy;
    $('tools').hidden = items.length === 0;
    $('count').textContent = items.length ? items.length + ' file' + (items.length > 1 ? 's' : '') + (tool === 'merge' ? ' (' + items.reduce(function (s, x) { return s + (x.pages || 0); }, 0) + ' pages)' : '') : '';
  }

  /* ---------- merge ---------- */
  if (tool === 'merge') {
    K.drop({ zone: $('zone'), input: $('file'), test: K.isPdf, onFiles: async function (files, bad) {
      K.showError($('err'), bad.length ? bad.length + ' file(s) skipped because they are not PDFs.' : ''); clearResult();
      var lib; try { lib = await K.loadPdfLib(); } catch (e) { K.showError($('err'), e.message); return; }
      var problems = [];
      for (var i = 0; i < files.length; i++) {
        var f = files[i];
        try {
          if (f.size === 0) throw new Error('The file is empty.');
          var bytes = await K.readBytes(f);
          if (!P.isPdfBytes(bytes)) throw new Error('This file is not a valid PDF.');
          var d = await lib.PDFDocument.load(bytes);
          items.push({ file: f, bytes: bytes, pages: d.getPageCount() });
        } catch (e) { problems.push(f.name + ': ' + msgFor(e)); }
      }
      if (problems.length) K.showError($('err'), problems.join(' ')); draw();
    } });
    $('go').addEventListener('click', async function () {
      if (busy || items.length < 2) return; clearResult(); K.showError($('err'), '');
      setBusy(true, 'Merging...'); progress(0.05);
      try {
        var lib = await K.loadPdfLib(), out = await lib.PDFDocument.create();
        for (var i = 0; i < items.length; i++) {
          var src = await lib.PDFDocument.load(items[i].bytes), pgs = await out.copyPages(src, src.getPageIndices());
          pgs.forEach(function (p) { out.addPage(p); }); progress((i + 1) / items.length * 0.9);
        }
        out.setProducer('Knowlixa PDF Merger'); out.setCreator('Knowlixa');
        var bytes = await out.save(), blob = new Blob([bytes], { type: 'application/pdf' });
        showResult(blob, 'merged.pdf', '<div><b>' + out.getPageCount() + '</b><span>Pages</span></div><div><b>' + items.length + '</b><span>Files merged</span></div>');
        setBusy(false, '');
      } catch (e) { setBusy(false, ''); K.showError($('err'), 'The merge failed. ' + msgFor(e)); }
    });
  }

  /* ---------- image to pdf ---------- */
  if (tool === 'img') {
    function bmpOf(file) {
      return new Promise(function (ok, no) { var u = URL.createObjectURL(file), im = new Image(); im.onload = function () { URL.revokeObjectURL(u); ok(im); }; im.onerror = function () { URL.revokeObjectURL(u); no(new Error('This image could not be opened.')); }; im.src = u; });
    }
    K.drop({ zone: $('zone'), input: $('file'), test: K.isImage, onFiles: async function (files, bad) {
      K.showError($('err'), bad.length ? bad.length + ' file(s) skipped. Use JPG, PNG, WebP, GIF or BMP images.' : ''); clearResult();
      var problems = [];
      for (var i = 0; i < files.length; i++) {
        var f = files[i];
        try { if (f.size === 0) throw new Error('The file is empty.'); var im = await bmpOf(f); items.push({ file: f, url: URL.createObjectURL(f), w: im.naturalWidth, h: im.naturalHeight }); } catch (e) { problems.push(f.name + ': ' + e.message); }
      }
      if (problems.length) K.showError($('err'), problems.join(' ')); draw();
    } });
    async function jpegBytes(file, im) { // re-encode anything that is not JPEG or PNG
      var c = document.createElement('canvas'); c.width = im.naturalWidth; c.height = im.naturalHeight; var g = c.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.drawImage(im, 0, 0);
      var b = await new Promise(function (ok) { c.toBlob(ok, 'image/jpeg', 0.92); }); return K.readBytes(b);
    }
    $('go').addEventListener('click', async function () {
      if (busy || !items.length) return; clearResult(); K.showError($('err'), '');
      setBusy(true, 'Creating PDF...'); progress(0.05);
      try {
        var lib = await K.loadPdfLib(), doc = await lib.PDFDocument.create(), size = $('size').value, margin = Number($('margin').value);
        for (var i = 0; i < items.length; i++) {
          var f = items[i].file, bytes = await K.readBytes(f), emb;
          if (f.type === 'image/jpeg' || /\.jpe?g$/i.test(f.name)) emb = await doc.embedJpg(bytes);
          else if (f.type === 'image/png' || /\.png$/i.test(f.name)) emb = await doc.embedPng(bytes);
          else { var im = await bmpOf(f); emb = await doc.embedJpg(await jpegBytes(f, im)); }
          var L = P.imagePage(emb.width, emb.height, size, margin), page = doc.addPage([L.pw, L.ph]);
          page.drawImage(emb, { x: L.x, y: L.y, width: L.w, height: L.h }); progress((i + 1) / items.length * 0.9);
        }
        doc.setProducer('Knowlixa Image to PDF'); doc.setCreator('Knowlixa');
        var out = await doc.save(), blob = new Blob([out], { type: 'application/pdf' });
        showResult(blob, 'images.pdf', '<div><b>' + doc.getPageCount() + '</b><span>Pages</span></div>');
        setBusy(false, '');
      } catch (e) { setBusy(false, ''); K.showError($('err'), 'The PDF could not be created. ' + msgFor(e)); }
    });
  }

  /* ---------- compress ---------- */
  if (tool === 'compress') {
    var cur = null;
    K.drop({ zone: $('zone'), input: $('file'), test: K.isPdf, onFiles: async function (files, bad) {
      clearResult(); K.showError($('err'), bad.length ? 'Only PDF files can be compressed here.' : '');
      if (!files.length) return; var f = files[0];
      try {
        if (f.size === 0) throw new Error('The file is empty.');
        var bytes = await K.readBytes(f); if (!P.isPdfBytes(bytes)) throw new Error('This file is not a valid PDF.');
        var lib = await K.loadPdfLib(), d = await lib.PDFDocument.load(bytes);
        cur = { file: f, bytes: bytes, pages: d.getPageCount() };
        $('fileinfo').hidden = false; $('fileinfo').textContent = f.name + ' | ' + K.bytes(f.size) + ' | ' + cur.pages + ' page' + (cur.pages > 1 ? 's' : ''); $('go').disabled = false;
      } catch (e) { cur = null; $('fileinfo').hidden = true; $('go').disabled = true; K.showError($('err'), f.name + ': ' + msgFor(e)); }
    } });
    function syncMode() { var s = $('mode').value === 'strong'; $('strongopts').hidden = !s; $('lightnote').hidden = s; }
    $('mode').addEventListener('change', syncMode); syncMode();
    $('q').addEventListener('input', function () { $('qv').textContent = $('q').value + '%'; }); $('qv').textContent = $('q').value + '%';
    $('go').disabled = true;
    $('go').addEventListener('click', async function () {
      if (busy || !cur) return; clearResult(); K.showError($('err'), ''); setBusy(true, 'Compressing...'); progress(0.05);
      try {
        var lib = await K.loadPdfLib(), blob;
        if ($('mode').value === 'light') {
          var d = await lib.PDFDocument.load(cur.bytes, { updateMetadata: false });
          d.setTitle(''); d.setAuthor(''); d.setSubject(''); d.setKeywords([]); d.setProducer('Knowlixa PDF Compressor'); d.setCreator('Knowlixa');
          blob = new Blob([await d.save({ useObjectStreams: true })], { type: 'application/pdf' });
        } else {
          var pdfjs = await K.loadPdfJs(), task = pdfjs.getDocument({ data: cur.bytes.slice() }), src = await task.promise, out = await lib.PDFDocument.create();
          var scale = Number($('scale').value) / 72, q = Number($('q').value) / 100;
          for (var n = 1; n <= src.numPages; n++) {
            var pg = await src.getPage(n), vp = pg.getViewport({ scale: scale }), c = document.createElement('canvas');
            c.width = Math.ceil(vp.width); c.height = Math.ceil(vp.height);
            var g = c.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
            await pg.render({ canvasContext: g, viewport: vp }).promise;
            var jb = await new Promise(function (ok) { c.toBlob(ok, 'image/jpeg', q); }), emb = await out.embedJpg(await K.readBytes(jb));
            var base = pg.getViewport({ scale: 1 }), page = out.addPage([base.width, base.height]); page.drawImage(emb, { x: 0, y: 0, width: base.width, height: base.height });
            c.width = c.height = 0; progress(n / src.numPages * 0.95);
          }
          out.setProducer('Knowlixa PDF Compressor'); out.setCreator('Knowlixa');
          blob = new Blob([await out.save({ useObjectStreams: true })], { type: 'application/pdf' });
        }
        var saved = P.pct(cur.file.size, blob.size);
        if (blob.size >= cur.file.size) {
          setBusy(false, ''); clearResult();
          K.showError($('err'), 'No smaller file could be made with these settings (' + K.bytes(blob.size) + ' against ' + K.bytes(cur.file.size) + '). ' + ($('mode').value === 'light' ? 'Try the strong mode.' : 'Try a lower quality or resolution.') + ' Your original file is unchanged.');
          return;
        }
        showResult(blob, KX.baseName(cur.file.name) + '-compressed.pdf', '<div><b>' + K.bytes(cur.file.size) + '</b><span>Original</span></div><div><b>-' + saved + '%</b><span>Smaller</span></div>');
        setBusy(false, '');
      } catch (e) { setBusy(false, ''); K.showError($('err'), 'The PDF could not be compressed. ' + msgFor(e)); }
    });
  }
  if (tool !== 'compress') draw();
})(typeof window !== 'undefined' ? window : globalThis);
