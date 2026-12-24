/* Share buttons on tool pages: copy link, and the phone's own share sheet where the browser offers one. No tracking. */
(function () {
  var copy = document.querySelector('[data-share-copy]'), nat = document.querySelector('[data-share-native]');
  if (copy) copy.addEventListener('click', function () {
    var url = copy.getAttribute('data-url'), done = function () { var o = copy.textContent; copy.textContent = 'Link copied'; setTimeout(function () { copy.textContent = o; }, 1800); };
    var fb = function () { var t = document.createElement('textarea'); t.value = url; t.setAttribute('readonly', ''); t.style.cssText = 'position:fixed;opacity:0'; document.body.appendChild(t); t.select(); try { document.execCommand('copy'); done(); } catch (e) { copy.textContent = 'Copy from the address bar'; } document.body.removeChild(t); };
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(url).then(done, fb); else fb();
  });
  if (nat && navigator.share) {
    nat.hidden = false;
    nat.addEventListener('click', function () { navigator.share({ title: nat.getAttribute('data-title'), url: nat.getAttribute('data-url') }).catch(function () {}); });
  }
})();
