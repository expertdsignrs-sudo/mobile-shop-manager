/* Navigation behaviour: dropdowns (hover, click, keyboard, Escape, outside click) and the mobile menu. No dependencies. */
(function () {
  var nav = document.querySelector('.nv'); if (!nav) return;
  var burger = nav.querySelector('.nv-burger');
  var items = [].slice.call(nav.querySelectorAll('.nv-item.has-menu'));
  var desktop = function () { return window.matchMedia('(min-width: 901px)').matches; };
  var hoverOK = window.matchMedia('(hover: hover) and (pointer: fine)');
  var timer;
  function btn(it) { return it.querySelector(':scope > .nv-link'); }
  function close(it, focus) { it.dataset.hover = ''; it.classList.remove('open'); btn(it).setAttribute('aria-expanded', 'false'); if (focus) btn(it).focus(); }
  function closeAll(except) { items.forEach(function (it) { if (it !== except) close(it); }); }
  function open(it) { closeAll(it); it.classList.add('open'); btn(it).setAttribute('aria-expanded', 'true'); }
  items.forEach(function (it) {
    var b = btn(it), links = [].slice.call(it.querySelectorAll('.nv-menu a'));
    b.addEventListener('click', function (e) {
      e.preventDefault();
      if (it.dataset.hover === '1') { it.dataset.hover = ''; return; } // opened by hover a moment ago: a click pins it open
      it.classList.contains('open') ? close(it) : open(it);
    });
    it.addEventListener('mouseenter', function () { if (desktop() && hoverOK.matches) { clearTimeout(timer); if (!it.classList.contains('open')) { open(it); it.dataset.hover = '1'; } } });
    it.addEventListener('mouseleave', function () { if (desktop() && hoverOK.matches) { timer = setTimeout(function () { if (it.dataset.hover === '1') close(it); }, 160); } });
    b.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowDown') { e.preventDefault(); open(it); links[0] && links[0].focus(); }
    });
    links.forEach(function (a, i) {
      a.addEventListener('keydown', function (e) {
        if (e.key === 'ArrowDown') { e.preventDefault(); (links[i + 1] || links[0]).focus(); }
        else if (e.key === 'ArrowUp') { e.preventDefault(); (links[i - 1] || links[links.length - 1]).focus(); }
        else if (e.key === 'Home') { e.preventDefault(); links[0].focus(); }
        else if (e.key === 'End') { e.preventDefault(); links[links.length - 1].focus(); }
      });
    });
    it.addEventListener('focusout', function (e) { if (desktop() && !it.contains(e.relatedTarget)) close(it); });
  });
  document.addEventListener('click', function (e) { if (!nav.contains(e.target)) { closeAll(); setMenu(false); } });
  document.addEventListener('keydown', function (e) {
    if (e.key !== 'Escape') return;
    var openIt = items.filter(function (i) { return i.classList.contains('open'); })[0];
    if (openIt) { close(openIt, true); return; }
    if (nav.classList.contains('is-open')) { setMenu(false); burger.focus(); }
  });
  function setMenu(on) { nav.classList.toggle('is-open', on); burger.setAttribute('aria-expanded', on ? 'true' : 'false'); if (!on) closeAll(); }
  burger.addEventListener('click', function () { setMenu(!nav.classList.contains('is-open')); });
  nav.querySelectorAll('.nv-panel a').forEach(function (a) { a.addEventListener('click', function () { setMenu(false); closeAll(); }); });
  var tb = nav.querySelector('.nv-theme');
  function isDark() { var a = document.documentElement.getAttribute('data-theme'); return a ? a === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches; }
  if (tb) {
    tb.setAttribute('aria-pressed', isDark() ? 'true' : 'false');
    tb.addEventListener('click', function () {
      var next = isDark() ? 'light' : 'dark';
      document.documentElement.setAttribute('data-theme', next);
      tb.setAttribute('aria-pressed', next === 'dark' ? 'true' : 'false');
      try { localStorage.setItem('kx-theme', next); } catch (e) {}
    });
  }
  window.addEventListener('resize', function () { if (desktop()) setMenu(false); closeAll(); });
})();
