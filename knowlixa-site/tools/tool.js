/* Shared helpers for the Knowlixa browser tools. No dependencies. Files stay in the browser. */
(function (root) {
  var KX = {};
  KX.$ = function (id) { return document.getElementById(id); };
  KX.bytes = function (n) {
    if (!isFinite(n) || n < 0) return '';
    if (n < 1024) return n + ' B';
    if (n < 1048576) return (n / 1024).toFixed(n < 10240 ? 1 : 0) + ' KB';
    return (n / 1048576).toFixed(2) + ' MB';
  };
  KX.safeName = function (name, fallback) {
    var s = String(name || '').replace(/[\\/:*?"<>|\u0000-\u001f]+/g, '_').trim();
    return s || fallback || 'file';
  };
  KX.baseName = function (name) { return String(name || 'file').replace(/\.[^.]+$/, ''); };
  KX.showError = function (el, msg) { if (!el) return; el.textContent = msg || ''; el.hidden = !msg; };
  KX.download = function (blob, name) {
    var a = document.createElement('a');
    a.href = URL.createObjectURL(blob); a.download = KX.safeName(name, 'download'); a.rel = 'noopener';
    document.body.appendChild(a); a.click();
    setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 4000);
  };
  KX.openBlob = function (blob) { var u = URL.createObjectURL(blob); window.open(u, '_blank', 'noopener'); setTimeout(function () { URL.revokeObjectURL(u); }, 60000); };
  KX.readBytes = function (file) {
    return new Promise(function (ok, no) { var r = new FileReader(); r.onload = function () { ok(new Uint8Array(r.result)); }; r.onerror = function () { no(new Error('The file could not be read.')); }; r.readAsArrayBuffer(file); });
  };
  KX.script = function (src, integrity) {
    return new Promise(function (ok, no) {
      var s = document.createElement('script'); s.src = src; s.async = true;
      if (integrity) { s.integrity = integrity; s.crossOrigin = 'anonymous'; }
      s.onload = ok; s.onerror = function () { no(new Error('A helper library could not be loaded. Check your internet connection and try again.')); };
      document.head.appendChild(s);
    });
  };
  /* Drag-and-drop plus file picker. opts: {zone, input, test(file)->bool, onFiles(accepted, rejected)} */
  KX.drop = function (o) {
    function handle(list) {
      var ok = [], bad = [];
      Array.prototype.forEach.call(list || [], function (f) { (o.test(f) ? ok : bad).push(f); });
      o.onFiles(ok, bad);
    }
    ['dragenter', 'dragover'].forEach(function (t) { o.zone.addEventListener(t, function (e) { e.preventDefault(); o.zone.classList.add('over'); }); });
    ['dragleave', 'drop'].forEach(function (t) { o.zone.addEventListener(t, function (e) { e.preventDefault(); o.zone.classList.remove('over'); }); });
    o.zone.addEventListener('drop', function (e) { handle(e.dataTransfer && e.dataTransfer.files); });
    o.input.addEventListener('change', function () { handle(o.input.files); o.input.value = ''; });
  };
  KX.isPdf = function (f) { return f.type === 'application/pdf' || /\.pdf$/i.test(f.name); };
  KX.isImage = function (f) { return /^image\/(jpeg|png|webp|gif|bmp)$/.test(f.type) || /\.(jpe?g|png|webp|gif|bmp)$/i.test(f.name); };
  KX.LIBS = {
    pdfLib: { src: 'https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js', sri: 'sha384-weMABwrltA6jWR8DDe9Jp5blk+tZQh7ugpCsF3JwSA53WZM9/14PjS5LAJNHNjAI' },
    pdfJs: { src: 'https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.min.js', sri: 'sha384-/1qUCSGwTur9vjf/z9lmu/eCUYbpOTgSjmpbMQZ1/CtX2v/WcAIKqRv+U1DUCG6e', worker: 'https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.worker.min.js' }
  };
  KX.loadPdfLib = function () { return root.PDFLib ? Promise.resolve(root.PDFLib) : KX.script(KX.LIBS.pdfLib.src, KX.LIBS.pdfLib.sri).then(function () { return root.PDFLib; }); };
  KX.loadPdfJs = function () {
    if (root.pdfjsLib) return Promise.resolve(root.pdfjsLib);
    return KX.script(KX.LIBS.pdfJs.src, KX.LIBS.pdfJs.sri).then(function () { root.pdfjsLib.GlobalWorkerOptions.workerSrc = KX.LIBS.pdfJs.worker; return root.pdfjsLib; });
  };
  KX.fmtNum = function (n, max) {
    if (!isFinite(n)) return '';
    var s = (Math.round(n * Math.pow(10, max == null ? 6 : max)) / Math.pow(10, max == null ? 6 : max)).toString();
    if (/e/i.test(s)) s = n.toFixed(max == null ? 6 : max);
    var p = s.split('.'); p[0] = p[0].replace(/\B(?=(\d{3})+(?!\d))/g, ','); return p.join('.');
  };
  root.KX = KX;
  if (typeof module !== 'undefined' && module.exports) module.exports = KX;
})(typeof window !== 'undefined' ? window : globalThis);
