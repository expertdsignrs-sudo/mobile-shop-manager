/* Knowlixa home: interaction layer. Vanilla JS, no dependencies.
   Tilt, magnetic buttons and particles run on their own. GSAP (self-hosted) is loaded only when the visitor has not asked for reduced motion. */
(function () {
  var root = document.documentElement;
  var reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  var fine = matchMedia('(hover: hover) and (pointer: fine)').matches;
  var small = matchMedia('(max-width: 720px)').matches;
  var saver = navigator.connection && (navigator.connection.saveData || /(^|-)2g$/.test(navigator.connection.effectiveType || ''));

  // ---- 3D tilt with a cursor glow (desktop pointers only) ----
  if (fine && !reduce) {
    var targets = document.querySelectorAll('.xm .tc, .xm .ct, .xm .hw, .xm .wy, .xm .km-list li, .xm-pc, .xm .kf-device');
    [].forEach.call(targets, function (el) {
      el.classList.add('xm-tilt');
      var raf = 0, ev;
      function apply() {
        raf = 0; var r = el.getBoundingClientRect(); if (!r.width) return;
        var x = (ev.clientX - r.left) / r.width, y = (ev.clientY - r.top) / r.height;
        el.style.setProperty('--ry', ((x - .5) * 7).toFixed(2) + 'deg');
        el.style.setProperty('--rx', ((.5 - y) * 7).toFixed(2) + 'deg');
        el.style.setProperty('--mx', (x * 100).toFixed(1) + '%');
        el.style.setProperty('--my', (y * 100).toFixed(1) + '%');
      }
      el.addEventListener('pointermove', function (e) { if (e.pointerType !== 'mouse') return; ev = e; el.classList.add('xm-hot'); if (!raf) raf = requestAnimationFrame(apply); });
      el.addEventListener('pointerleave', function () { el.classList.remove('xm-hot'); el.style.setProperty('--rx', '0deg'); el.style.setProperty('--ry', '0deg'); });
    });

    // ---- magnetic buttons ----
    [].forEach.call(document.querySelectorAll('.xm-mag'), function (b) {
      b.addEventListener('pointermove', function (e) {
        var r = b.getBoundingClientRect();
        b.style.transform = 'translate(' + ((e.clientX - r.left - r.width / 2) * .22).toFixed(1) + 'px,' + ((e.clientY - r.top - r.height / 2) * .32).toFixed(1) + 'px)';
      });
      b.addEventListener('pointerleave', function () { b.style.transform = ''; });
    });

    // ---- hero illustration follows the pointer slightly ----
    var art = document.querySelector('.xm-hero-art .xm-eco'), hero = document.querySelector('.xm-hero');
    if (art && hero) {
      var pr = 0, pe;
      hero.addEventListener('pointermove', function (e) {
        if (e.pointerType !== 'mouse') return; pe = e;
        if (!pr) pr = requestAnimationFrame(function () {
          pr = 0; var r = hero.getBoundingClientRect();
          var x = (pe.clientX - r.left) / r.width - .5, y = (pe.clientY - r.top) / r.height - .5;
          art.style.setProperty('--py', (x * 8).toFixed(2) + 'deg'); art.style.setProperty('--px', (-y * 8).toFixed(2) + 'deg');
        });
      });
      hero.addEventListener('pointerleave', function () { art.style.setProperty('--py', '0deg'); art.style.setProperty('--px', '0deg'); });
    }
  }

  // ---- hero particles: light, paused when off screen, not run on phones ----
  var cv = document.querySelector('.xm-fx');
  if (cv && !reduce && !small && !saver && cv.getContext) {
    var ctx = cv.getContext('2d'), W = 0, H = 0, pts = [], run = false, vis = true, dpr = Math.min(1.5, window.devicePixelRatio || 1);
    function size() {
      var r = cv.getBoundingClientRect(); W = r.width; H = r.height; cv.width = W * dpr; cv.height = H * dpr; ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      var n = Math.min(48, Math.round(W / 30)); pts = [];
      for (var i = 0; i < n; i++) pts.push({ x: Math.random() * W, y: Math.random() * H, vx: (Math.random() - .5) * .22, vy: (Math.random() - .5) * .22, r: Math.random() * 1.4 + .5, c: i % 7 === 0 ? '167,139,250' : '53,214,255' });
    }
    function frame() {
      if (!run) return;
      ctx.clearRect(0, 0, W, H);
      for (var i = 0; i < pts.length; i++) {
        var p = pts[i]; p.x += p.vx; p.y += p.vy;
        if (p.x < 0 || p.x > W) p.vx *= -1; if (p.y < 0 || p.y > H) p.vy *= -1;
        ctx.fillStyle = 'rgba(' + p.c + ',.7)'; ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.283); ctx.fill();
        for (var j = i + 1; j < pts.length; j++) {
          var q = pts[j], dx = p.x - q.x, dy = p.y - q.y, d = dx * dx + dy * dy;
          if (d < 12100) { ctx.strokeStyle = 'rgba(53,214,255,' + (.16 * (1 - d / 12100)).toFixed(3) + ')'; ctx.beginPath(); ctx.moveTo(p.x, p.y); ctx.lineTo(q.x, q.y); ctx.stroke(); }
        }
      }
      requestAnimationFrame(frame);
    }
    function sync() { var go = vis && !document.hidden; if (go && !run) { run = true; requestAnimationFrame(frame); } else if (!go) run = false; }
    size(); var rt; addEventListener('resize', function () { clearTimeout(rt); rt = setTimeout(size, 200); });
    document.addEventListener('visibilitychange', sync);
    if ('IntersectionObserver' in window) new IntersectionObserver(function (es) { vis = es[0].isIntersecting; sync(); }).observe(cv); else sync();
  }

  // ---- all-tools gallery: filter + search + spotlight. Uses GSAP Flip for the layout animation when it is available ----
  (function () {
    var g = document.getElementById('xm-tiles'); if (!g) return;
    var tiles = [].slice.call(g.children), chips = [].slice.call(document.querySelectorAll('.xm-chip')), q = document.getElementById('xm-q');
    var cat = 'all', term = '', spot = document.querySelector('.xm-spot');
    var names = {}; chips.forEach(function (c) { names[c.getAttribute('data-cat')] = c.firstChild.textContent.trim(); });
    function apply() {
      var st = (window.Flip && window.gsap && !reduce) ? Flip.getState(tiles) : null;
      tiles.forEach(function (t) {
        var ok = (cat === 'all' || t.getAttribute('data-cat') === cat) && (!term || t.textContent.toLowerCase().indexOf(term) > -1 || t.getAttribute('data-d').toLowerCase().indexOf(term) > -1);
        t.hidden = !ok;
      });
      if (st) Flip.from(st, { duration: .65, ease: 'power3.inOut', absolute: true, scale: true, stagger: .012,
        onEnter: function (e) { return gsap.fromTo(e, { opacity: 0, scale: .6 }, { opacity: 1, scale: 1, duration: .5 }); },
        onLeave: function (e) { return gsap.to(e, { opacity: 0, scale: .6, duration: .3 }); } });
    }
    chips.forEach(function (c) { c.addEventListener('click', function () { cat = c.getAttribute('data-cat'); chips.forEach(function (x) { x.setAttribute('aria-pressed', x === c ? 'true' : 'false'); }); apply(); }); });
    if (q) q.addEventListener('input', function () { term = q.value.trim().toLowerCase(); apply(); });
    function show(t) {
      if (!spot) return; spot.querySelector('.xm-spot-h').textContent = t.querySelector('.xm-tile-n').textContent;
      spot.querySelector('.xm-spot-d').textContent = t.getAttribute('data-d'); spot.querySelector('.xm-spot-k').textContent = names[t.getAttribute('data-cat')] || 'Tool';
      var a = spot.querySelector('.xm-spot-a'); a.href = t.getAttribute('href'); a.textContent = 'Open tool';
    }
    tiles.forEach(function (t) { t.addEventListener('pointerenter', function () { show(t); }); t.addEventListener('focus', function () { show(t); }); });
  })();

  // ---- WebGL ecosystem (Three.js, self-hosted, desktop only; the SVG version stays for everyone else) ----
  (function () {
    var art = document.querySelector('.xm-hero-art'), box = art && art.querySelector('.xm-3d');
    if (!box || reduce || saver || !fine || innerWidth < 1024 || (navigator.hardwareConcurrency || 4) < 4) return;
    try { var t = document.createElement('canvas'); if (!(t.getContext('webgl2') || t.getContext('webgl'))) return; } catch (e) { return; }
    var nodes; try { nodes = JSON.parse(box.getAttribute('data-nodes')); } catch (e) { return; }
    function go() {
      import('/xm-3d.js?v=2').then(function (m) {
        art.classList.add('xm-3d-on');
        var h = m.init(box, nodes, function () { art.classList.remove('xm-3d-on'); });
        if (!h) art.classList.remove('xm-3d-on');
      }).catch(function () { art.classList.remove('xm-3d-on'); });
    }
    if (document.readyState === 'complete') setTimeout(go, 200); else addEventListener('load', function () { setTimeout(go, 200); });
  })();

  // ---- GSAP: only for scroll storytelling, only when motion is allowed ----
  if (reduce || saver || !root.classList.contains('xm-anim')) return;
  function load(src, cb) { var s = document.createElement('script'); s.src = src; s.onload = cb; s.onerror = fail; document.head.appendChild(s); }
  function fail() { root.classList.add('xm-off'); }
  load('/vendor/gsap/gsap.min.js', function () {
    load('/vendor/gsap/ScrollTrigger.min.js', function () { load('/vendor/gsap/Flip.min.js', function () { load('/xm-gsap.js', function () {}); }); });
  });
  setTimeout(function () { if (!window.__xmReady) fail(); }, 6000);
})();
