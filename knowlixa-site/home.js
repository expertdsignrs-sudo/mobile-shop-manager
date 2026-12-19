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
