/* Home page behaviour: the pinned phone follows the feature step in view. No dependencies; does nothing without IntersectionObserver. */
(function () {
  var steps = [].slice.call(document.querySelectorAll('.kf-step'));
  var imgs = [].slice.call(document.querySelectorAll('.kf-device img'));
  if (!steps.length || !imgs.length || !('IntersectionObserver' in window)) { steps.forEach(function (s) { s.classList.add('on'); }); return; }
  var io = new IntersectionObserver(function (es) {
    es.forEach(function (e) {
      if (!e.isIntersecting) return;
      var i = +e.target.getAttribute('data-i');
      steps.forEach(function (s, k) { s.classList.toggle('on', k === i); });
      imgs.forEach(function (m, k) { m.classList.toggle('on', k === i); });
    });
  }, { rootMargin: '-45% 0px -45% 0px' });
  steps.forEach(function (s) { io.observe(s); });
  steps[0].classList.add('on');
})();

/* Hero carousel: automatic rotation every 0.5 s (data-interval, 500-3000 ms), dots, progress bar, swipe, arrow keys; pauses while hovered, focused or touched. No dependencies. */
(function () {
  var root = document.querySelector('.hc'); if (!root) return;
  var slides = [].slice.call(root.querySelectorAll('.hc-slide')), dots = [].slice.call(root.querySelectorAll('.hc-dot'));
  var track = root.querySelector('.hc-track'), bar = root.querySelector('.hc-prog i');
  var n = slides.length, cur = 0, iv = clamp(+root.getAttribute('data-interval') || 500), elapsed = 0, last = 0, raf = 0;
  var userPaused = false, hover = false, focus = false, hold = 0, visible = true, touching = false;
  function clamp(v) { return Math.min(3000, Math.max(500, v)); }
  function show(i, dir) {
    i = (i + n) % n; if (i === cur) return;
    slides[cur].classList.remove('on'); slides[cur].setAttribute('aria-hidden', 'true'); setInert(slides[cur], true);
    cur = i; slides[cur].classList.add('on'); slides[cur].removeAttribute('aria-hidden'); setInert(slides[cur], false);
    dots.forEach(function (d, k) { if (k === cur) d.setAttribute('aria-current', 'true'); else d.removeAttribute('aria-current'); });
    elapsed = 0;
  }
  function setInert(el, on) { if ('inert' in el) el.inert = on; else { [].slice.call(el.querySelectorAll('a,button')).forEach(function (a) { a.tabIndex = on ? -1 : 0; }); } }
  slides.forEach(function (s, k) { if (k) { s.setAttribute('aria-hidden', 'true'); setInert(s, true); } });
  function running() { return !userPaused && !hover && !focus && !touching && visible && !document.hidden && Date.now() >= hold; }
  function tick(t) {
    if (last && running()) { elapsed += t - last; if (elapsed >= iv) { show(cur + 1); } }
    last = t; bar.style.transform = 'scaleX(' + Math.min(1, elapsed / iv) + ')'; raf = requestAnimationFrame(tick);
  }
  function manual(i) { show(i); hold = Date.now() + 6000; }
  dots.forEach(function (d) { d.addEventListener('click', function () { manual(+d.getAttribute('data-go')); }); });
  root.addEventListener('mouseenter', function () { hover = true; }); root.addEventListener('mousemove', function () { hover = true; }); root.addEventListener('mouseleave', function () { hover = false; });
  root.addEventListener('focusin', function () { focus = true; }); root.addEventListener('focusout', function (e) { if (!root.contains(e.relatedTarget)) focus = false; });
  root.addEventListener('keydown', function (e) {
    if (e.key === 'ArrowRight') { e.preventDefault(); manual(cur + 1); } else if (e.key === 'ArrowLeft') { e.preventDefault(); manual(cur - 1); }
  });
  var sx = 0, sy = 0, tracking = false;
  track.addEventListener('pointerdown', function (e) { if (e.pointerType === 'mouse' && e.button !== 0) return; sx = e.clientX; sy = e.clientY; tracking = true; touching = e.pointerType !== 'mouse'; });
  function end(e) {
    if (!tracking) return; tracking = false; touching = false;
    var dx = e.clientX - sx, dy = e.clientY - sy;
    if (Math.abs(dx) > 40 && Math.abs(dx) > Math.abs(dy) * 1.4) manual(dx < 0 ? cur + 1 : cur - 1); else if (e.pointerType !== 'mouse') hold = Date.now() + 6000;
  }
  track.addEventListener('pointerup', end); track.addEventListener('pointercancel', function () { tracking = false; touching = false; });
  if ('IntersectionObserver' in window) new IntersectionObserver(function (es) { visible = es[0].isIntersecting; }, { threshold: .2 }).observe(root);
  raf = requestAnimationFrame(tick);
})();
