#!/usr/bin/env python3
"""Builds the knowlixa.com pages that share one header and footer. Run from the repo root: python3 tools/site/build.py"""
import pathlib, re, urllib.parse
ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "knowlixa-site"
PARTS = ROOT / "tools/site/parts"
PHONE = "923151053057"
WA = "https://wa.me/%s?text=%s" % (PHONE, urllib.parse.quote("Hello, I would like to know about Mobile Shop Manager."))
NAV = [("Tools", "/tools/"), ("Apps", "/apps/"), ("Mobile Shop Manager", "/apps/mobile-shop-manager/"), ("Download", "/apps/mobile-shop-manager/#download"), ("Marketplace", "/phones/"), ("Browse Phones", "/phones/browse/"), ("Sell Phone", "/phones/sell/"), ("Blog", "/blog/"), ("FAQs", "/questions.html"), ("About", "/about.html"), ("Contact", "/contact.html"), ("Privacy", "/privacy.html")]

CHEV = '<svg class="nv-chev" viewBox="0 0 20 20" fill="none" aria-hidden="true"><path d="m5 7.5 5 5 5-5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>'
DL = '<svg viewBox="0 0 20 20" fill="none" aria-hidden="true"><path d="M10 3v9m0 0-3.5-3.5M10 12l3.5-3.5M4 15.5h12" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>'
THEME_ICON = '<svg class="t-moon" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/></svg><svg class="t-sun" viewBox="0 0 24 24" fill="none" aria-hidden="true"><circle cx="12" cy="12" r="4" stroke="currentColor" stroke-width="1.8"/><path d="M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M18.7 5.3l-1.6 1.6M6.9 17.1l-1.6 1.6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>'
# Only pages that exist. Guides has no page yet, so it is not listed.
MENUS = [
    ("tools", "Tools", "/tools/", [
        ("/tools/imei-checker/", "IMEI Checker", "Validate an IMEI, then check PTA status"),
        ("/tools/pta-tax-guide/", "PTA Tax Guide", "Reported duty changes, with sources"),
        ("/tools/profit-margin-calculator/", "Profit Calculator", "Profit, margin and partner share"),
        ("/tools/", "All tools", "")]),
    ("apps", "Apps", "/apps/", [
        ("/apps/mobile-shop-manager/", "Mobile Shop Manager", "Stock, sales and ledgers for phone shops"),
        ("/apps/", "All apps", "")]),
    ("market", "Marketplace", ("/phones/", "/sell/"), [
        ("/phones/", "Knowlixa Phones", "Buy and sell mobile phones"),
        ("/phones/browse/", "Browse Phones", "Search by brand, price and city"),
        ("/phones/sell/", "Sell Your Phone", "List your phone for free"),
        ("/phones/my/", "My Listings", "Manage your listings"),
        ("/sell/", "Sell to our shop", "Get an offer from Mobile Zone")]),
    ("insights", "Insights", ("/blog/", "/questions"), [
        ("/blog/", "Blog", "Articles for phone buyers and shop owners"),
        ("/questions.html", "FAQs", "Plain answers about the app")]),
]

def header(current=""):
    def on(prefixes):
        return bool(current) and any(current.startswith(x) for x in ([prefixes] if isinstance(prefixes, str) else prefixes))
    def plain(name, url, match=None):
        act = on(match or url) if url != "/#features" else False
        return '<li class="nv-item"><a class="nv-link" href="%s"%s>%s</a></li>' % (url, ' aria-current="page"' if act else "", name)
    def menu(key, name, match, entries):
        lis = "".join('<li><a href="%s"%s><strong>%s</strong>%s</a></li>' % (u, ' class="nv-all"' if t.startswith("All") else "", t, "<span>%s</span>" % d if d else "") for u, t, d in entries)
        return ('<li class="nv-item has-menu"><button type="button" class="nv-link%s" aria-expanded="false" aria-haspopup="true" aria-controls="nv-m-%s">%s%s</button>'
                '<ul class="nv-menu" id="nv-m-%s">%s</ul></li>') % (" is-active" if on(match) else "", key, name, CHEV, key, lis)
    items = "".join(menu(*m) for m in MENUS) + plain("Futures AI", "/futures-ai/") + plain("About", "/about.html") + plain("Contact", "/contact.html")
    return ('<div class="nv"><link rel="stylesheet" href="/nav.css"><noscript><style>.nv-burger{display:none}.nv-panel{position:static!important;max-height:none!important;visibility:visible!important}.nv-menu{position:static!important;opacity:1!important;visibility:visible!important;transform:none!important;max-height:none!important;box-shadow:none!important;border:0!important}</style></noscript>'
            '<div class="nv-bar"><a class="nv-brand" href="/"><span class="nv-mark" aria-hidden="true">K</span>Knowlixa</a>'
            '<button type="button" class="nv-burger" aria-expanded="false" aria-controls="nv-panel" aria-label="Menu"><span></span></button>'
            '<div class="nv-panel" id="nv-panel" role="navigation" aria-label="Main"><ul class="nv-links">%s</ul>'
            '<div class="nv-cta-wrap"><button type="button" class="nv-theme" aria-label="Switch between light and dark theme" aria-pressed="false">%s</button><a class="nv-cta" href="/apps/mobile-shop-manager/#download">%sDownload App</a></div></div></div>'
            '<script src="/nav.js" defer></script></div>') % (items, THEME_ICON, DL)

def footer():
    return ('<footer class="site-footer"><div class="wrap foot"><div><strong class="foot-brand">Knowlixa</strong><br>'
            'Smart tools. Powerful apps. One platform. Made by Ghulam Fareed in Arifwala, Pakistan.<br>'
            '<a href="tel:+%s">0315 1053057</a> &middot; <a href="%s">WhatsApp</a> &middot; <a href="mailto:expertdsignrs@gmail.com">expertdsignrs@gmail.com</a></div>'
            '<nav aria-label="Footer">%s<a href="/llms.txt">llms.txt</a></nav></div></footer>') % (
        PHONE, WA, "".join('<a href="%s">%s</a>' % (u, n) for n, u in NAV))

def page(title, desc, canonical, body, md=None, extra_head="", extra_scripts=""):
    return ('<!doctype html>\n<html lang="en" class="no-js">\n<head>\n<meta charset="utf-8">\n<meta name="viewport" content="width=device-width, initial-scale=1">\n'
            '<script>document.documentElement.className="js"</script>\n<script src="/theme.js"></script>\n'
            '<title>%s</title>\n<meta name="description" content="%s">\n<meta name="theme-color" content="#FBFAF6" media="(prefers-color-scheme: light)"><meta name="theme-color" content="#09111F" media="(prefers-color-scheme: dark)">\n'
            '<link rel="canonical" href="%s">\n%s'
            '<link rel="alternate" type="text/markdown" href="%s">\n<link rel="describedby" type="text/plain" href="/llms.txt">\n'
            '<meta property="og:type" content="website"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="%s"><meta property="og:description" content="%s"><meta property="og:url" content="%s"><meta property="og:image" content="https://knowlixa.com/img/home.webp"><meta name="twitter:card" content="summary_large_image"><meta name="twitter:title" content="%s"><meta name="twitter:description" content="%s"><meta name="twitter:image" content="https://knowlixa.com/img/home.webp">\n'
            '<link rel="stylesheet" href="/site.css">\n%s</head>\n<body>\n%s\n<main>\n%s\n</main>\n%s\n%s</body>\n</html>\n') % (
        title, desc, canonical, "", md or "/index.md", title, desc, canonical, title, desc, extra_head, header(__import__('urllib.parse').parse.urlparse(canonical).path), body, footer(), extra_scripts)

REVEAL = """<script>
(function(){var els=document.querySelectorAll('.rise');if(!('IntersectionObserver' in window)||matchMedia('(prefers-reduced-motion: reduce)').matches){els.forEach(function(e){e.classList.add('in')});return}
var io=new IntersectionObserver(function(es){es.forEach(function(e){if(e.isIntersecting){e.target.classList.add('in');io.unobserve(e.target)}})},{rootMargin:'0px 0px -8% 0px'});els.forEach(function(e){io.observe(e)})})();
</script>"""

VIDEO = """<script>
// The YouTube player is created only after the visitor presses play (privacy-friendly embed).
(function(){var b=document.getElementById('yt');if(!b)return;var btn=b.querySelector('.yt-play');if(!btn)return;
btn.addEventListener('click',function(){var f=document.createElement('iframe');
f.src='https://www.youtube-nocookie.com/embed/'+b.getAttribute('data-id')+'?autoplay=1&rel=0';
f.title='Knowlixa Mobile Shop Manager | Complete Urdu Tutorial';f.allow='accelerometer; autoplay; encrypted-media; gyroscope; picture-in-picture; fullscreen';
f.setAttribute('allowfullscreen','');f.referrerPolicy='strict-origin-when-cross-origin';b.classList.add('on');b.innerHTML='';b.appendChild(f);f.focus()})})();
</script>"""

def shot(name, alt, big=False, lazy=True, w=360, h=612):
    return ('<div class="phone%s"><img src="/img/%s.webp" width="%d" height="%d" alt="%s"%s></div>' %
            (" big" if big else "", name, w, h, alt, ' loading="lazy" decoding="async"' if lazy else ' fetchpriority="high"'))

def home_tools():
    from tools import TOOLS, FEATURED
    return "".join('<article class="post-card"><div class="pc-body"><h3><a href="/tools/%s/">%s</a></h3><p>%s</p><p class="pc-foot"><a class="more" href="/tools/%s/">Open &rarr;</a></p></div></article>' % (t[0], t[1], t[2], t[0]) for t in TOOLS if t[0] in FEATURED)

def home_latest():
    from articles import ARTICLES
    import html
    en = [a for a in ARTICLES if a["lang"] == "en"][:3]
    return "".join('<article class="post-card"><div class="pc-body"><h3><a href="/blog/%s.html">%s</a></h3><p>%s</p><p class="pc-foot"><time datetime="%s">%s</time> &middot; <a class="more" href="/blog/%s.html">Read &rarr;</a></p></div></article>' % (
        a["slug"], html.escape(a["title"]), html.escape(a["card"]), a["date"], a["date_human"], a["slug"]) for a in en)

def msm_page():
    body = """
<div class="wrap hero">
  <div>
    <div class="eyebrow">For mobile phone shops &middot; Android</div>
    <h1>Your mobile shop&rsquo;s accounts, on your phone</h1>
    <p class="lead">Know every phone by its IMEI, every customer who still owes you, and what you really earned today.</p>
    <div class="actions">
      <a class="btn main" href="#download">Download for Android</a>
      <a class="btn alt" href="%(wa)s" rel="noopener">Message us on WhatsApp</a>
    </div>
    <p class="fine">Free &middot; Needs an account that we approve &middot; Your shop records stay on your phone</p>
  </div>
  %(hero)s
</div>

<div class="wrap">
  <form class="searchbar" role="search" action="/blog/" method="get"><label class="sr" for="hq">Search articles and tools</label>
  <input id="hq" name="q" type="search" placeholder="Search PTA, IMEI, prices, guides&hellip;" autocomplete="off"><button class="btn main" type="submit">Search</button></form>
</div>

<section class="tint" id="problems">
  <div class="wrap">
    <div class="kicker">Sound familiar?</div>
    <h2>Three things that cost a shop money</h2>
    <div class="problems">
      <div class="prob rise"><h3>Udhaar gets forgotten</h3><p class="ask">Who owes you, and how much, and since when?</p>
        <p class="fix">Every customer has a ledger built from real payments. <b>Send a WhatsApp reminder</b> straight from it.</p></div>
      <div class="prob rise"><h3>An IMEI is hard to find</h3><p class="ask">The customer is waiting and the number is on a slip somewhere.</p>
        <p class="fix">Each phone is its own record. <b>Search or scan the IMEI</b> and see whether it is in stock, sold, and for how much.</p></div>
      <div class="prob rise"><h3>Profit is a guess</h3><p class="ask">Cash is in the drawer, but is the shop really making money?</p>
        <p class="fix">Sales, purchases and expenses meet in one place, so you see <b>profit for the day and the month</b>, not a feeling.</p></div>
    </div>
  </div>
</section>

<section id="features">
  <div class="wrap">
    <div class="kicker">What you get</div>
    <h2>Built around how a phone shop works</h2>

    <div class="feature rise"><div><h3>Stock by IMEI</h3><p>Every phone is tracked on its own, from the day you buy it until the day it is sold.</p>
      <ul><li>Scan the IMEI barcode with the camera</li><li>See what is unsold, what it cost and what it sold for</li></ul></div>
      <div class="shot">%(s2)s</div></div>

    <div class="feature rise"><div><h3>Sales and invoices</h3><p>Pick the phone, enter the price, take the payment. Stock, the customer&rsquo;s ledger, cash and profit all update together.</p>
      <ul><li>Part payments are fine; the rest becomes udhaar</li><li>Invoices carry your shop name</li></ul></div>
      <div class="shot">%(s3)s</div></div>

    <div class="feature rise"><div><h3>Udhaar ledgers</h3><p>See every customer and supplier balance in one list, and open any of them to see exactly how it was made.</p>
      <ul><li>Customers who owe you, suppliers you owe</li><li>Cash, bank and wallet accounts side by side</li></ul></div>
      <div class="shot">%(s5)s</div></div>

    <div class="feature rise"><div><h3>Reports</h3><p>Sales, purchases, expenses and profit for any period, ready to share or print.</p>
      <ul><li>PDF and Excel export</li><li>Partner profit split by share</li></ul></div>
      <div class="shot">%(s4)s</div></div>
  </div>
</section>

<section id="video">
  <div class="wrap"><div class="kicker">Video tutorial</div><h2>How to use Mobile Shop Manager</h2>
    <p class="vid-lead">A complete tutorial in Urdu: stock and IMEI, sales, installments, ledgers, expenses, reports and backup.</p>
    <div class="video-box yt" id="yt" data-id="vMd5b3riONQ">
      <button type="button" class="yt-play" aria-label="Play the video: Knowlixa Mobile Shop Manager, Complete Urdu Tutorial"><span class="yt-btn" aria-hidden="true"></span><span class="yt-title">Knowlixa Mobile Shop Manager<br><small>Complete Urdu Tutorial</small></span></button>
      <noscript><a class="yt-link" href="https://youtu.be/vMd5b3riONQ" rel="noopener">Watch the tutorial on YouTube</a></noscript>
    </div>
    <p class="vid-note">The video plays from YouTube once you press play. Nothing is loaded from YouTube before that. <a href="https://youtu.be/vMd5b3riONQ" rel="noopener" target="_blank">Open it on YouTube</a></p></div>
</section>

<section class="tint" id="trust">
  <div class="wrap trust">
    <div><div class="kicker">Who makes it</div><h2>Made in Arifwala, used in a real shop</h2>
      <p class="who">I am Ghulam Fareed. I co-own Mobile Zone in Arifwala and built Mobile Shop Manager for my own shop. If something does not work for your shop, you talk to me, not a call centre.</p></div>
    <dl class="facts">
      <div><dt>Where your data lives</dt><dd>On your phone. No shop records are sent to us.</dd></div>
      <div><dt>What uses the internet</dt><dd>Signing in to your account and checking for new versions. Nothing else.</dd></div>
      <div><dt>Backups</dt><dd>You make them from Settings and can protect the file with a password.</dd></div>
      <div><dt>Phone</dt><dd><a href="tel:+%(phone)s">0315 1053057</a></dd></div>
      <div><dt>WhatsApp</dt><dd><a href="%(wa)s" rel="noopener">Message on WhatsApp</a></dd></div>
      <div><dt>Email</dt><dd><a href="mailto:expertdsignrs@gmail.com">expertdsignrs@gmail.com</a></dd></div>
    </dl>
  </div>
</section>

<section id="start">
  <div class="wrap">
    <div class="kicker">How to start</div><h2>Four steps</h2>
    <ol class="start">
      <li><b>Download</b><span>Get the APK from this page and allow the install once.</span></li>
      <li><b>Create an account</b><span>Ask for one at <a href="/account/">knowlixa.com/account</a>.</span></li>
      <li><b>Wait for approval</b><span>We approve each account by hand. Then it is ready.</span></li>
      <li><b>Sign in</b><span>Open the app, sign in and set your PIN.</span></li>
    </ol>
  </div>
</section>

<section id="tools-home">
  <div class="wrap">
    <div class="kicker">Free tools</div><h2>Useful before you buy or sell a phone</h2>
    <div class="cards">%(tools)s</div>
    <p><a href="/tools/">All tools &rarr;</a></p>
  </div>
</section>

<section class="tint" id="latest">
  <div class="wrap">
    <div class="kicker">From the blog</div><h2>Latest articles</h2>
    <div class="cards">%(latest)s</div>
    <p><a href="/blog/">All articles &rarr;</a></p>
  </div>
</section>

<section class="tint" id="faq">
  <div class="wrap">
    <h2>Questions</h2>
    <details class="q"><summary>Where is my shop data stored?</summary><p>On your phone only. The app uses the internet only to sign in to your account, to keep that sign-in valid, and to look for new versions. No shop records are sent. See the <a href="/privacy.html">privacy page</a>.</p></details>
    <details class="q"><summary>Why do I need an account?</summary><p>Each shop is approved by hand before it can use the app. You ask for an account on this site, and once it is approved you sign in on your phone.</p></details>
    <details class="q"><summary>Is the file genuine?</summary><p>Each release shows its SHA-256 checksum. The app checks it before installing an update, and Android only accepts an update signed with the same key as the installed app.</p></details>
    <details class="q"><summary>Does it update by itself?</summary><p>It tells you when a new version is available and downloads it when you tap. Android always asks you to confirm the install, so it is never silent.</p></details>
    <details class="q"><summary>What if I change phones?</summary><p>Make a backup from Settings and restore it on the new phone. You can add a password to the backup file.</p></details>
    <details class="q"><summary>Is it on the Play Store?</summary><p>Not yet. For now it is downloaded from this page.</p></details>
  </div>
</section>

<div class="wrap" style="padding-top:72px">
  <div class="cta-band" id="download">
    <h2>Download Mobile Shop Manager</h2>
    <p>Free for Android 7 and newer. You need an approved account to sign in: <a href="/account/" style="color:#fff">ask for one here</a>.</p>
    <div class="actions"><a id="dl" class="btn main" aria-disabled="true" href="https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/latest">Download APK</a>
      <a class="btn alt" href="%(wa)s" rel="noopener">Message us on WhatsApp</a></div>
    <div class="ver"><strong id="ver">Checking the latest version&hellip;</strong><div id="sha"></div><pre id="notes" hidden></pre></div>
  </div>
</div>
""" % dict(wa=WA, phone=PHONE, tools=home_tools(), latest=home_latest(),
           hero=shot("home", "Mobile Shop Manager home screen showing today's sales, profit and recent transactions", big=True, lazy=False, w=360, h=612),
           s2=shot("stock", "The Stock screen listing phones with their IMEI and price"),
           s3=shot("sales", "The Sales screen listing recent sales"),
           s4=shot("reports", "The Reports screen"),
           s5=shot("ledger", "A customer ledger listing sales and payments, with WhatsApp reminder buttons in Urdu and English"))
    ld = (PARTS / "ld.html").read_text().replace('"dateModified": "2026-12-12"', '"dateModified": "2026-12-14"')
    ver = (PARTS / "version.html").read_text()
    mcp = (PARTS / "webmcp.html").read_text()
    desc = "Mobile Shop Manager: IMEI stock, sales, purchases, ledgers, expenses and partner profit for a mobile phone shop. Free Android app (an approved account is needed to sign in). Your shop data stays on your own phone."
    return page("Mobile Shop Manager: IMEI Stock and Ledger App | Knowlixa", desc, "https://knowlixa.com/apps/mobile-shop-manager/", body, "/apps/mobile-shop-manager/index.md", ld + "\n",
                REVEAL + "\n" + VIDEO + "\n" + ver + "\n" + mcp + "\n")

def home():
    from platform_home import home as _h
    return _h()

if __name__ == "__main__":
    (OUT / "apps/mobile-shop-manager").mkdir(parents=True, exist_ok=True)
    (OUT / "apps/mobile-shop-manager/index.html").write_text(msm_page())
    (OUT / "index.html").write_text(home())
    from platform_home import apps_page
    (OUT / "apps/index.html").write_text(apps_page())
    print("wrote index.html and the Mobile Shop Manager page")
