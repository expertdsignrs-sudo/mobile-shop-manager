/* Applies the saved theme before the page paints. The choice is stored only in this browser. */
(function(){try{var t=localStorage.getItem('kx-theme');if(t==='dark'||t==='light')document.documentElement.setAttribute('data-theme',t)}catch(e){}})();
