/* Knowlixa home: scroll storytelling with GSAP + ScrollTrigger (self-hosted). Loaded by xm.js only when motion is allowed.
   If anything here fails, xm.js falls back to the static page (class xm-off) so content is never left hidden. */
(function () {
  if (!window.gsap || !window.ScrollTrigger) { document.documentElement.classList.add('xm-off'); return; }
  var root = document.documentElement;
  try {
    gsap.registerPlugin(ScrollTrigger);
    window.__xmReady = true;
    var $ = function (s, c) { return [].slice.call((c || document).querySelectorAll(s)); };
    var mm = gsap.matchMedia();

    // headline words: split text nodes into masked word spans, keep <em> and other tags
    function split(el) {
      var label = el.textContent.replace(/\s+/g, ' ').trim();
      (function walk(n) {
        [].slice.call(n.childNodes).forEach(function (c) {
          if (c.nodeType === 3) {
            var frag = document.createDocumentFragment();
            c.nodeValue.split(/(\s+)/).forEach(function (t) {
              if (!t) return;
              if (/^\s+$/.test(t)) frag.appendChild(document.createTextNode(' '));
              else { var o = document.createElement('span'); o.className = 'xm-sw'; o.setAttribute('aria-hidden', 'true'); var i = document.createElement('span'); i.textContent = t; o.appendChild(i); frag.appendChild(o); }
            });
            n.replaceChild(frag, c);
          } else if (c.nodeType === 1) walk(c);
        });
      })(el);
      el.setAttribute('aria-label', label);
      var sp = $('.xm-sw>span', el); sp.forEach(function (s) { s.classList.add('xm-run'); }); return sp;
    }

    // 1. hero intro
    $('.xm-title .xm-w>span').forEach(function (s) { s.classList.add('xm-run'); });
    var tl = gsap.timeline({ defaults: { ease: 'power3.out' } });
    tl.fromTo('.xm-title .xm-w>span', { yPercent: 112 }, { yPercent: 0, duration: 1.0, stagger: .09 }, .05)
      .fromTo('.xm-eco', { opacity: 0, scale: .9 }, { opacity: 1, scale: 1, duration: 1.2, ease: 'expo.out', clearProps: 'transform' }, .15)
      .fromTo('.xm-nd', { opacity: 0 }, { opacity: 1, duration: .6, stagger: .12 }, .5)
      .fromTo('.xm-ln', { strokeOpacity: 0 }, { strokeOpacity: .45, duration: .8, stagger: .1 }, .6);
    $('.xm-hero [data-xm=up]').forEach(function (el, i) { el.style.setProperty('--d', (.35 + i * .09) + 's'); gsap.delayedCall(.05, function () { el.classList.add('xm-shown'); }); });

    // 2. generic reveals (class driven, so they never fight the 3D tilt transforms)
    function reveal(sel) {
      var els = $(sel).filter(function (e) { return !e.closest('.xm-hero'); });
      els.forEach(function (e) { if (e.getBoundingClientRect().top < innerHeight * .9 && e.getBoundingClientRect().bottom > 0) { e.classList.add('xm-shown'); e.__s = 1; } });
      ScrollTrigger.batch(els.filter(function (e) { return !e.__s; }), {
        start: 'top 90%', once: true,
        onEnter: function (b) { b.forEach(function (e, i) { e.style.setProperty('--d', (i * .07) + 's'); e.classList.add('xm-shown'); }); }
      });
    }
    $('.xm-bento>.tc, .xm .cts>.ct').forEach(function (e) { e.classList.add('xm-g'); });
    $('.xm .hw, .xm .wy, .xm .km-list li, .xm .cards .card').forEach(function (e) { e.classList.add('xm-g'); });
    reveal('[data-xm=up], .xm-g');

    // 3. headings, word by word
    $('.xm .kx-h2, .xm-h2').forEach(function (h) {
      var spans = split(h);
      if (h.getBoundingClientRect().top < innerHeight * .9) gsap.fromTo(spans, { yPercent: 112 }, { yPercent: 0, duration: .9, stagger: .035, ease: 'power3.out' });
      else gsap.fromTo(spans, { yPercent: 112 }, { yPercent: 0, duration: .9, stagger: .035, ease: 'power3.out', scrollTrigger: { trigger: h, start: 'top 88%', once: true } });
    });

    // 4. numbers count up (real values; the HTML already holds the final number)
    $('[data-count]').forEach(function (b) {
      var n = +b.getAttribute('data-count'), o = { v: 0 }; b.textContent = '0';
      gsap.to(o, { v: n, duration: 1.4, ease: 'power2.out', onUpdate: function () { b.textContent = Math.round(o.v); }, onComplete: function () { b.textContent = n; }, scrollTrigger: { trigger: b, start: 'top 90%', once: true } });
    });

    // 5. desktop: clip-path panel opens as you scroll, hero depth, workflow line; phones: simple reveal only
    mm.add('(min-width: 721px)', function () {
      gsap.fromTo('.xm-clip-panel', { clipPath: 'inset(9% 7% 9% 7% round 70px)' }, { clipPath: 'inset(0% 0% 0% 0% round 44px)', ease: 'none', scrollTrigger: { trigger: '.xm-clip', start: 'top 92%', end: 'top 25%', scrub: .6 } });
      gsap.to('.xm-hero-art', { yPercent: -7, ease: 'none', scrollTrigger: { trigger: '.xm-hero', start: 'top top', end: 'bottom top', scrub: true } });
      gsap.to('.xm-grid', { yPercent: 12, ease: 'none', scrollTrigger: { trigger: '.xm-hero', start: 'top top', end: 'bottom top', scrub: true } });
      gsap.fromTo('.xm-wf', { '--p': 0 }, { '--p': 1, ease: 'none', scrollTrigger: { trigger: '.xm-wf', start: 'top 80%', end: 'bottom 55%', scrub: .5 } });
    });
    mm.add('(max-width: 720px)', function () {
      gsap.fromTo('.xm-clip-panel', { opacity: 0, scale: .96 }, { opacity: 1, scale: 1, duration: .8, ease: 'power2.out', scrollTrigger: { trigger: '.xm-clip', start: 'top 85%', once: true } });
    });

    // 6. SVG line draws itself
    gsap.fromTo('.a-ema', { strokeDashoffset: 900 }, { strokeDashoffset: 0, duration: 2.2, ease: 'power2.inOut', scrollTrigger: { trigger: '.a-ema', start: 'top 85%', once: true } });

    addEventListener('load', function () { ScrollTrigger.refresh(); });
  } catch (e) { root.classList.add('xm-off'); }
})();
