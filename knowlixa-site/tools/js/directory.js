/* Tools directory: live search and category filter. Without JavaScript, the chips are normal links to category pages. */
(function () {
  var q = document.getElementById('q'), grid = document.getElementById('grid');
  if (!q || !grid) return;
  var cards = [].slice.call(grid.querySelectorAll('.kx-tcard')), chips = [].slice.call(document.querySelectorAll('.kx-chips a'));
  var active = (chips.filter(function (c) { return c.getAttribute('aria-current') === 'true'; })[0] || { getAttribute: function () { return 'all'; } }).getAttribute('data-cat');
  var allCards = cards;
  function apply() {
    var term = q.value.trim().toLowerCase(), words = term ? term.split(/\s+/) : [], shown = 0;
    cards.forEach(function (c) {
      var ok = (active === 'all' || c.getAttribute('data-cat') === active) && words.every(function (w) { return c.getAttribute('data-text').indexOf(w) !== -1; });
      c.hidden = !ok; if (ok) shown++;
    });
    document.getElementById('count').textContent = shown + (shown === 1 ? ' tool' : ' tools');
    document.getElementById('none').hidden = shown !== 0;
  }
  q.addEventListener('input', apply);
  chips.forEach(function (c) {
    c.addEventListener('click', function (e) {
      if (grid.getAttribute('data-all') !== '1') return; // category pages only list their own tools, so let the link navigate
      e.preventDefault(); active = c.getAttribute('data-cat');
      chips.forEach(function (x) { x.removeAttribute('aria-current'); }); c.setAttribute('aria-current', 'true'); apply();
    });
  });
  var m = /[?&]q=([^&]*)/.exec(location.search); if (m) { q.value = decodeURIComponent(m[1].replace(/\+/g, ' ')); }
  apply();
})();
