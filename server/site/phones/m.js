/* Knowlixa Phones: listing form steps, photo manager (compress, preview, reorder, remove), gallery, confirm prompts. No dependencies. */
(function () {
  'use strict';
  // ---- confirm before destructive buttons
  document.querySelectorAll('[data-confirm]').forEach(function (b) {
    b.addEventListener('click', function (e) { if (!window.confirm(b.getAttribute('data-confirm'))) e.preventDefault(); });
  });
  // ---- gallery
  var main = document.getElementById('mk-main');
  if (main) {
    var big = main.querySelector('img');
    document.querySelectorAll('.mk-thumbs a').forEach(function (a) {
      a.addEventListener('click', function (e) { e.preventDefault(); big.src = a.getAttribute('data-full'); main.href = a.getAttribute('data-full'); });
    });
  }
  // ---- listing form
  var form = document.getElementById('mk-form');
  if (!form) return;
  var fields = [].slice.call(form.querySelectorAll('fieldset[data-step]'));
  var steps = document.getElementById('mk-steps');
  var next = document.getElementById('mk-next'), back = document.getElementById('mk-back');
  var cur = 0;
  var items = []; // {tok:'e12'|'n0', url, file?}
  var list = document.getElementById('mk-photos');
  var input = document.getElementById('f-photos');
  var seq = document.getElementById('mk-seq');
  var MAX = 8;

  [].slice.call(list.querySelectorAll('li[data-tok]')).forEach(function (li) {
    items.push({ tok: li.getAttribute('data-tok'), url: li.querySelector('img').src });
  });

  function show(i) {
    cur = Math.max(0, Math.min(fields.length - 1, i));
    fields.forEach(function (f, n) { f.hidden = n !== cur; });
    [].slice.call(steps.children).forEach(function (li, n) { li.classList.toggle('on', n === cur); li.classList.toggle('done', n < cur); li.setAttribute('aria-current', n === cur ? 'step' : 'false'); });
    back.hidden = cur === 0;
    next.hidden = cur === fields.length - 1;
    form.querySelector('.mk-final').hidden = cur !== fields.length - 1;
    if (cur === fields.length - 1) preview();
    window.scrollTo({ top: steps.getBoundingClientRect().top + window.pageYOffset - 90, behavior: 'smooth' });
  }
  function val(n) { var e = form.elements[n]; return e ? e.value.trim() : ''; }
  function sel(n) { var e = form.elements[n]; return e && e.selectedIndex >= 0 ? e.options[e.selectedIndex].text : ''; }
  function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); }
  function preview() {
    var p = document.getElementById('mk-preview');
    var title = [val('brand') ? sel('brand') : '', val('model'), val('storage')].join(' ').replace(/\s+/g, ' ').trim() || 'Your phone';
    var price = val('price').replace(/[^\d]/g, '');
    var html = '<div class="mk-card"><div class="mk-thumb">' + (items[0] ? '<img src="' + items[0].url + '" alt="Cover photo">' : '<div class="mk-noimg">No photo yet</div>') + '</div><div class="mk-card-body"><h3>' + esc(title) + '</h3>' +
      '<p class="mk-price">' + (price ? 'Rs ' + Number(price).toLocaleString('en-US') : 'No price') + '</p><p class="mk-meta"><span>' + esc(sel('cond')) + '</span><span>' + esc(sel('pta')) + '</span></p>' +
      '<p class="mk-foot">' + esc(val('city')) + ' &middot; ' + esc(sel('stype')) + '</p></div></div>' +
      '<ul class="mk-sum"><li>Photos: ' + items.length + ' (need at least 3)</li><li>Contact: ' + esc(sel('contact_pref')) + '</li><li>' + esc(val('description').slice(0, 160)) + '</li></ul>';
    p.innerHTML = html;
  }
  function render() {
    list.innerHTML = '';
    items.forEach(function (it, i) {
      var li = document.createElement('li');
      li.innerHTML = '<img src="' + it.url + '" width="120" height="90" alt="Photo ' + (i + 1) + '">' + (i === 0 ? '<span class="mk-cover">Cover</span>' : '') +
        '<div class="mk-pbtn"><button type="button" data-a="left" aria-label="Move photo ' + (i + 1) + ' earlier"' + (i === 0 ? ' disabled' : '') + '>&larr;</button>' +
        '<button type="button" data-a="right" aria-label="Move photo ' + (i + 1) + ' later"' + (i === items.length - 1 ? ' disabled' : '') + '>&rarr;</button>' +
        '<button type="button" data-a="del" aria-label="Remove photo ' + (i + 1) + '">&times;</button></div>';
      li.addEventListener('click', function (e) {
        var a = e.target.getAttribute && e.target.getAttribute('data-a'); if (!a) return;
        if (a === 'del') items.splice(i, 1);
        else { var j = a === 'left' ? i - 1 : i + 1; var t = items[i]; items[i] = items[j]; items[j] = t; }
        render();
      });
      list.appendChild(li);
    });
  }
  // compress to max 1600 px JPEG in the browser; the server re-encodes again and is the real check
  function compress(file) {
    return new Promise(function (res) {
      if (!window.createImageBitmap) return res(file);
      createImageBitmap(file).then(function (bmp) {
        var s = Math.min(1, 1600 / Math.max(bmp.width, bmp.height)), c = document.createElement('canvas');
        c.width = Math.round(bmp.width * s); c.height = Math.round(bmp.height * s);
        c.getContext('2d').drawImage(bmp, 0, 0, c.width, c.height);
        c.toBlob(function (b) { res(b ? new File([b], 'photo.jpg', { type: 'image/jpeg' }) : file); }, 'image/jpeg', 0.85);
      }).catch(function () { res(file); });
    });
  }
  var newFiles = [];
  input.addEventListener('change', function () {
    var files = [].slice.call(input.files);
    input.value = '';
    var chain = Promise.resolve();
    files.forEach(function (f) {
      chain = chain.then(function () {
        if (items.length >= MAX) return;
        if (!/^image\/(jpeg|png|webp)$/.test(f.type)) { alert('Only JPEG, PNG or WebP photos can be used.'); return; }
        if (f.size > 10 * 1024 * 1024 * 3) { alert('That photo is too large.'); return; }
        return compress(f).then(function (c) {
          var tok = 'n' + newFiles.length; newFiles.push(c);
          items.push({ tok: tok, url: URL.createObjectURL(c) });
        });
      });
    });
    chain.then(render);
  });
  render();

  fields.forEach(function (f) { f.classList.add('stepped'); });
  steps.hidden = false;
  next.addEventListener('click', function () { show(cur + 1); });
  back.addEventListener('click', function () { show(cur - 1); });
  steps.addEventListener('click', function (e) { var li = e.target.closest('li'); if (li) show([].indexOf.call(steps.children, li)); });
  show(0);

  // submit through fetch so the picture order and compressed files are sent; fall back to a normal post if it fails
  var busy = false;
  form.addEventListener('submit', function (e) {
    var btn = e.submitter; if (!btn || !window.FormData || !window.fetch) return;
    e.preventDefault(); if (busy) return; busy = true;
    var fd = new FormData(form);
    fd.delete('photos[]');
    var order = [];
    items.forEach(function (it) {
      if (it.tok[0] === 'e') order.push(it.tok);
      else { var idx = Number(it.tok.slice(1)); fd.append('photos[]', newFiles[idx], 'p' + order.length + '.jpg'); order.push('n' + (fd.getAll('photos[]').length - 1)); }
    });
    fd.set('seq', order.join(',') || 'none');
    fd.set('act', btn.value);
    [].slice.call(form.querySelectorAll('button')).forEach(function (b) { b.disabled = true; });
    fetch(form.action, { method: 'POST', body: fd, headers: { 'X-Requested-With': 'fetch' }, credentials: 'same-origin' })
      .then(function (r) { return r.json().then(function (j) { return { s: r.status, j: j }; }); })
      .then(function (r) {
        if (r.j.ok) { window.location.href = r.j.redirect; return; }
        throw r.j;
      })
      .catch(function (j) {
        busy = false; [].slice.call(form.querySelectorAll('button')).forEach(function (b) { b.disabled = false; });
        var errs = (j && j.errors) || { form: 'Something went wrong. Please try again.' };
        form.querySelectorAll('.ferr.js').forEach(function (n) { n.remove(); });
        var firstStep = fields.length;
        Object.keys(errs).forEach(function (k) {
          var el = form.elements[k === 'photos' ? 'photos[]' : k]; var p = document.createElement('p'); p.className = 'ferr js'; p.setAttribute('role', 'alert'); p.textContent = errs[k];
          var fs = el && (el.closest ? el.closest('fieldset') : null) || (k === 'photos' ? fields[2] : fields[fields.length - 1]);
          fs.appendChild(p); var n = fields.indexOf(fs); if (n >= 0 && n < firstStep) firstStep = n;
        });
        if (firstStep < fields.length) show(firstStep);
      });
  });
})();
