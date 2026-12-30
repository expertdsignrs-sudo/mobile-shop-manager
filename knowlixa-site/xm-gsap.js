/* Knowlixa home: scroll storytelling with GSAP + ScrollTrigger (self-hosted). Loaded by xm.js only when motion is allowed.
   If anything here fails, xm.js falls back to the static page (class xm-off) so content is never left hidden. */
(function () {
  if (!window.gsap || !window.ScrollTrigger) { document.documentElement.classList.add('xm-off'); return; }
  var root = document.documentElement;
  try {
    gsap.registerPlugin(ScrollTrigger); if (window.Flip) gsap.registerPlugin(window.Flip);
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
      $('.xm-wf').forEach(function (w) { gsap.fromTo(w, { '--p': 0 }, { '--p': 1, ease: 'none', scrollTrigger: { trigger: w, start: 'top 80%', end: 'bottom 55%', scrub: .5 } }); });
    });
    mm.add('(max-width: 720px)', function () {
      gsap.fromTo('.xm-clip-panel', { opacity: 0, scale: .96 }, { opacity: 1, scale: 1, duration: .8, ease: 'power2.out', scrollTrigger: { trigger: '.xm-clip', start: 'top 85%', once: true } });
    });


    // ---- character + word splitting for chapter titles ----
    function splitChars(el) {
      var label = el.textContent.replace(/\s+/g, ' ').trim(); el.textContent = '';
      label.split(' ').forEach(function (w, wi, arr) {
        var cw = document.createElement('span'); cw.className = 'xm-cw'; cw.setAttribute('aria-hidden', 'true');
        w.split('').forEach(function (ch) { var c = document.createElement('span'); c.className = 'xm-ch'; c.textContent = ch; cw.appendChild(c); });
        el.appendChild(cw); if (wi < arr.length - 1) el.appendChild(document.createTextNode(' '));
      });
      el.setAttribute('aria-label', label); return $('.xm-ch', el);
    }

    // ---- creative typography: the marquee slides with the scroll ----
    if ($('.xm-marq-t').length) gsap.fromTo('.xm-marq-t', { xPercent: 0 }, { xPercent: -25, ease: 'none', scrollTrigger: { trigger: '.xm-marq', start: 'top bottom', end: 'bottom top', scrub: .4 } });

    // ---- tablets and phones: stacked chapters with a simple reveal ----
    if (!matchMedia('(min-width: 1000px) and (min-height: 560px)').matches) $('.xm-pn-t, .xm-pn-m').forEach(function (e) {
      e.classList.add('xm-g');
      ScrollTrigger.create({ trigger: e, start: 'top 88%', once: true, onEnter: function () { e.classList.add('xm-shown'); } });
    });

    mm.add('(min-width: 1000px) and (min-height: 560px)', function () {
      // 1. CINEMATIC PINNED STORY: one scrubbed timeline drives the horizontal track, masks, characters, background and rail
      var st = $('.xm-story')[0]; if (!st) return;
      st.classList.add('is-h');
      var track = $('.xm-story-track', st)[0], pans = $('.xm-pn', st), bgs = $('.xm-story-bg i', st), N = pans.length, rail = $('.xm-rail li', st);
      var dist = function () { return track.scrollWidth - innerWidth; };
      var heads = pans.map(function (p) { return splitChars($('.xm-pn-h', p)[0]); });
      var tl = gsap.timeline({ defaults: { ease: 'none' }, scrollTrigger: { trigger: st, pin: true, start: 'top top', end: function () { return '+=' + dist() * 1.05; }, scrub: .8, anticipatePin: 1, invalidateOnRefresh: true,
        onUpdate: function (s) { var k = Math.round(s.progress * (N - 1)); rail.forEach(function (r, i) { r.classList.toggle('on', i === k); }); } } });
      tl.to(track, { x: function () { return -dist(); }, duration: N - 1 }, 0);
      tl.to('.xm-rail-bar i', { scaleX: 1, duration: N - 1 }, 0);
      pans.forEach(function (p, i) {
        var m = $('.xm-pn-m', p)[0], inner = m.firstElementChild, num = $('.xm-pn-n', p)[0];
        if (i > 0) {
          tl.fromTo(m, { clipPath: 'inset(0% 100% 0% 0% round 30px)' }, { clipPath: 'inset(0% 0% 0% 0% round 30px)', ease: 'power2.out', duration: .75 }, i - .9);
          if (inner) tl.fromTo(inner, { xPercent: -14, scale: 1.18 }, { xPercent: 0, scale: 1, ease: 'power2.out', duration: .9 }, i - .9);
          tl.fromTo(heads[i], { yPercent: 115, rotate: 6 }, { yPercent: 0, rotate: 0, ease: 'power3.out', duration: .5, stagger: { each: .012 } }, i - .75);
          tl.fromTo(num, { opacity: 0 }, { opacity: 1, ease: 'power2.out', duration: .6 }, i - .9);
          if (bgs[i]) tl.fromTo(bgs[i], { opacity: 0 }, { opacity: 1, ease: 'power1.inOut', duration: .7 }, i - .7);
          if (bgs[i - 1]) tl.to(bgs[i - 1], { opacity: 0, ease: 'power1.inOut', duration: .7 }, i - .7);
        } else {
          gsap.fromTo(heads[0], { yPercent: 115 }, { yPercent: 0, duration: .9, stagger: .015, ease: 'power3.out', scrollTrigger: { trigger: st, start: 'top 70%', once: true } });
        }
      });
      rail.length && rail[0].classList.add('on');

      // 2. PINNED PHONE STAGE: real app screens, a 3D phone and a workflow that follow the scroll
      var sim = $('#xm-sim')[0];
      if (sim) {
        root.classList.add('xm-sim-on');
        var imgs = $('.xm-sim-scr img', sim), items = $('.xm-sm-n', sim), ph = $('.xm-sim-ph', sim)[0], M = items.length, cur = -1, vals = $('.xm-sim-ex dd', sim);
        var setStep = function (k) {
          if (k === cur) return; cur = k;
          imgs.forEach(function (im, i) { im.classList.toggle('on', i === k); }); items.forEach(function (it, i) { it.classList.toggle('on', i === k); });
          if (k === 1) vals.forEach(function (d) { var n = +d.getAttribute('data-v'), o = { v: 0 }; if (!n) return; gsap.to(o, { v: n, duration: 1, ease: 'power2.out', onUpdate: function () { d.textContent = 'Rs ' + Math.round(o.v).toLocaleString('en-US'); } }); });
        };
        setStep(0);
        var simTl = gsap.timeline({ defaults: { ease: 'none' }, scrollTrigger: { trigger: sim, pin: true, start: 'top top', end: function () { return '+=' + innerHeight * 3.4; }, scrub: .8, anticipatePin: 1, invalidateOnRefresh: true,
          onUpdate: function (s) { setStep(Math.min(M - 1, Math.floor(s.progress * M * .999))); } } });
        simTl.fromTo(ph, { '--ry': -22, '--rx': 6 }, { '--ry': 22, '--rx': -2, duration: 1 }, 0);
        simTl.fromTo('.xm-sim-glare', { '--gx': -60 }, { '--gx': 60, duration: 1 }, 0);
      }
      return function () { st.classList.remove('is-h'); root.classList.remove('xm-sim-on'); };
    });

    // 6. SVG line draws itself
    gsap.fromTo('.a-ema', { strokeDashoffset: 900 }, { strokeDashoffset: 0, duration: 2.2, ease: 'power2.inOut', scrollTrigger: { trigger: '.a-ema', start: 'top 85%', once: true } });

    ScrollTrigger.sort(); ScrollTrigger.refresh();
    addEventListener('load', function () { ScrollTrigger.refresh(); });
  } catch (e) { root.classList.add('xm-off'); }
})();
