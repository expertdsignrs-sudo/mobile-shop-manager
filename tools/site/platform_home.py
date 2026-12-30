"""The Knowlixa platform home page: tools, apps, marketplace and insights. Only real features are described."""
import html
import home_xm as X
from build import page, shot, home_tools, home_latest, PARTS, REVEAL

def eco_row(n, title, text, href, cta):
    return ('<a class="eco-row rise" href="%s"><span class="eco-n" aria-hidden="true">%s</span><span class="eco-t"><strong>%s</strong>'
            '<span>%s</span></span><span class="eco-go">%s<svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M5 12h14m0 0-6-6m6 6-6 6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg></span></a>') % (href, n, title, text, cta)

STEPS = [
    ("stock", "Stock by IMEI", "Every phone is its own record, from the day you buy it until the day it is sold. Scan the IMEI barcode with the camera.", "The Stock screen listing phones with their IMEI and price"),
    ("sales", "Sales and invoices", "Pick the phone, enter the price, take the payment. Stock, the customer ledger, cash and profit all update together.", "The Sales screen listing recent sales"),
    ("ledger", "Udhaar ledgers", "Every customer and supplier balance in one list. Open any of them to see exactly how it was made, and send a WhatsApp reminder.", "A customer ledger with WhatsApp reminder buttons"),
    ("reports", "Reports and profit", "Sales, purchases, expenses and profit for any period, with PDF and Excel export and a partner profit split.", "The Reports screen"),
]

def home():
    import tools as T
    import home_visuals as V
    steps = "".join('<div class="kf-step" data-i="%d"><h3>%s</h3><p>%s</p><div class="kf-inline">%s</div></div>' % (
        i, t, d, shot(n, a, w=360, h=612)) for i, (n, t, d, a) in enumerate(STEPS))
    stack = "".join('<img src="/img/%s.webp" width="360" height="612" alt="%s" loading="lazy" decoding="async"%s>' % (n, a, ' class="on"' if i == 0 else "") for i, (n, t, d, a) in enumerate(STEPS))
    how = "".join('<div class="hw rise"><span class="hw-n" aria-hidden="true">%d</span><div class="hw-i">%s</div><h3>%s</h3><p>%s</p></div>' % (n, art, t, d) for n, art, t, d in [
        (1, V.icon("grid", "hw-ic"), "Choose a tool", "Pick what you need from the list, or search the tools directory."),
        (2, V.icon("upload", "hw-ic"), "Add your file or numbers", "Drop in a file or type your values. It is processed in your browser."),
        (3, V.icon("download", "hw-ic"), "Preview and download", "Check the result on screen, then download it or start again.")])
    why = "".join('<div class="wy rise"><span class="tc-ic">%s</span><h3>%s</h3><p>%s</p></div>' % (V.icon(i), t, d) for i, t, d in [
        ("lock", "Private by design", "Files and numbers you enter in our tools are processed in your browser. They are not sent to our server."),
        ("free", "Free, no account", "Every tool on the site is free to use without signing up."),
        ("shop", "Built in a real shop", "Made by the co-owner of Mobile Zone in Arifwala, for problems a phone shop actually has."),
        ("check", "Honest results", "We show sources and assumptions, and we say plainly what a tool cannot do.")])
    body = V.sprite() + '<div class="xm">' + X.hero(len(T.TOOLS)) + X.marquee() + V.carousel(h1=False) + """
<section class="kx-pop" id="popular"><div class="wrap">
  <p class="kx-kicker">Popular tools</p>
  <h2 class="kx-h2">Free tools that do one job well</h2>
  <div class="tcs xm-bento">%(pop)s</div>
  <p class="more-row"><a href="/tools/">See all %(n)d tools &rarr;</a></p>
</div></section>

%(gallery)s

<section class="kx-cats" id="categories"><div class="wrap">
  <p class="kx-kicker">Browse by category</p>
  <h2 class="kx-h2">Find the right tool fast</h2>
  <div class="cts">%(cats)s</div>
</div></section>

%(clip)s
%(story)s

<section class="kx-feature" id="apps">
  <div class="wrap">
    <p class="kx-kicker">Featured application</p>
    <h2 class="kx-h2">Mobile Shop Manager</h2>
    <p class="kx-sub">Accounts for a mobile phone shop, on the owner&rsquo;s own phone. Your shop records stay on your device.</p>
    %(wf)s
    %(sim)s
    <div class="kf">
      <div class="kf-pin"><div class="kf-device">%(stack)s</div></div>
      <div class="kf-steps">%(steps)s
        <div class="actions"><a class="btn main" href="/apps/mobile-shop-manager/#download">Download for Android</a><a class="btn alt" href="/apps/mobile-shop-manager/">See the full app page</a><a class="btn alt" href="/apps/mobile-shop-manager/#video">Watch the video tutorial</a></div>
        <p class="fine">Free &middot; Android 7 and newer &middot; an approved account is needed to sign in</p>
      </div>
    </div>
  </div>
</section>

<section class="kx-market" id="marketplace">
  <div class="wrap km">
    <div>
      <p class="kx-kicker">Also from Knowlixa</p>
      <h2 class="kx-h2">Knowlixa Phones: find it, compare it, <em>make it yours.</em></h2>
      <p class="kx-sub">A simple marketplace for used and new phones in Pakistan. Search by brand, price and city, then contact the seller on WhatsApp.</p>
      <div class="actions"><a class="btn main" href="/phones/browse/">Browse phones</a><a class="btn alt" href="/phones/sell/">Sell your phone</a></div>
    </div>
    <div class="km-r">%(phones_art)s<ul class="km-list">
      <li><strong>Free to list</strong><span>Sellers add a phone with photos, price and city at no charge.</span></li>
      <li><strong>Checked before it shows</strong><span>Each listing is reviewed by us, and listings that get reports are hidden.</span></li>
      <li><strong>PTA status is stated by the seller</strong><span>Always verify the IMEI yourself. Our <a href="/tools/imei-checker/">IMEI checker</a> shows how.</span></li>
      <li><strong>Listings expire after 45 days</strong><span>So old, sold phones do not clutter the search.</span></li>
    </ul></div>
  </div>
  <div class="wrap xm-flowrow"><p class="xm-kicker">How it flows</p>%(pflow)s</div>
</section>

<section class="kx-fxai" id="futures-ai"><div class="wrap kfx">
    <div>
      <p class="kx-kicker">New: Finance &amp; Trading</p>
      <h2 class="kx-h2">Futures AI: crypto futures <em>market intelligence</em></h2>
      <p class="kx-sub">A live view of the biggest crypto futures markets: heatmap, strength against Bitcoin, momentum, unusual volume and volatility, with real candlestick charts. Free, no sign-up, and information only. It does not give buy or sell signals.</p>
      <div class="actions"><a class="btn main" href="/futures-ai/">Open Futures AI</a><a class="btn alt" href="/tools/category/finance/">Finance &amp; Trading tools</a></div>
    </div>
    <div class="km-r">%(futures_art)s<ul class="km-list">
      <li><strong>Real data only</strong><span>OKX public market data, refreshed about every 10 minutes, with the exact update time shown.</span></li>
      <li><strong>Honest about the research</strong><span>Our own trading-signal experiments did not pass testing, so we show market information, not signals.</span></li>
      <li><strong>Charts for every coin</strong><span>Candlesticks with EMA, RSI, MACD, ADX and strength against BTC.</span></li>
    </ul></div>
  <div class="wrap xm-flowrow"><p class="xm-kicker">How it flows</p>%(fxflow)s</div></section>

<section class="kx-how" id="how"><div class="wrap">
  <p class="kx-kicker">How it works</p>
  <h2 class="kx-h2">Three steps. No sign-up.</h2>
  <div class="hws">%(how)s</div>
</div></section>

<section class="kx-why" id="why"><div class="wrap">
  <p class="kx-kicker">Why choose Knowlixa</p>
  <h2 class="kx-h2">Useful, private and honest</h2>
  <div class="wys">%(why)s</div>
</div></section>

<section class="kx-hub" id="insights">
  <div class="wrap">
    <p class="kx-kicker">Latest insights</p>
    <h2 class="kx-h2">Guides for phone buyers and shop owners</h2>
    <div class="cards">%(latest)s</div>
    <p class="more-row"><a href="/blog/">All articles &rarr;</a> &nbsp; <a href="/questions.html">FAQs &rarr;</a></p>
  </div>
</section>

<section class="kx-cta"><div class="wrap"><div class="cta-card rise">
  <h2>Technology, made <em>useful.</em></h2>
  <p>Start with a free tool, or put the app on your shop phone. Built in Arifwala by Ghulam Fareed, co-owner of Mobile Zone.</p>
  <div class="actions"><a class="btn main" href="/tools/">Explore all tools</a><a class="btn glass" href="/apps/mobile-shop-manager/">Get the app</a><a class="btn glass" href="/contact.html">Contact us</a></div>
</div></div></section>
</div>
""" % dict(pop=V.popular_cards(T.T, T.CAT, T.CATEGORIES), n=len(T.TOOLS), cats=V.category_tiles(T.TOOLS + T.EXTRA, T.CAT, T.CATEGORIES), stack=stack, steps=steps, how=how, why=why, latest=home_latest(), clip=X.clip_panel(len(T.TOOLS), len(T.CATEGORIES)), story=X.story(), sim=X.sim(), gallery=X.gallery(T.TOOLS, T.CAT, T.CATEGORIES), fxflow=X.workflow2(X.FX_FLOW, 'How Futures AI turns public market data into charts'), pflow=X.workflow2(X.PHONE_FLOW, 'How a listing moves through the Knowlixa phones marketplace'), wf=X.workflow(), phones_art=X.phones_art(), futures_art=X.futures_art())
    ld = (PARTS / "ld.html").read_text().replace('"dateModified": "2026-12-12"', '"dateModified": "2026-12-20"')
    head = '<link rel="stylesheet" href="/home.css?v=20261220c">\n<link rel="stylesheet" href="/xm.css">\n<script>if(!matchMedia("(prefers-reduced-motion: reduce)").matches)document.documentElement.classList.add("xm-anim")</script>\n' + ld + "\n"
    scripts = '<script src="/home.js?v=20261220c" defer></script>\n<script src="/xm.js" defer></script>\n'
    desc = "Knowlixa is a Pakistani platform of free phone tools, the Mobile Shop Manager Android app, a phone marketplace and practical guides. Smart tools. Powerful apps. One platform."
    return page("Knowlixa: Smart Tools. Powerful Apps. One Platform.", desc, "https://knowlixa.com/", body, "/index.md", head, scripts + REVEAL + "\n")


def apps_page():
    body = """
<section class="kx-hero kx-hero-sm"><div class="kx-orb o1"></div><div class="kx-orb o2"></div>
  <div class="wrap"><p class="kx-eyebrow">Knowlixa apps</p><h1>Powerful <em>apps.</em></h1>
  <p class="kx-lede">Software built for small shops, starting with the people who run mobile phone shops.</p></div></section>
<section class="kx-eco"><div class="wrap">
  <p class="kx-kicker">Available now</p>
  <div class="eco">%s</div>
  <p class="fine">One app today. When another one is ready, it will be listed here.</p>
</div></section>
""" % eco_row("01", "Mobile Shop Manager", "Android app for phone shops: IMEI stock, sales, purchases, udhaar ledgers, expenses and partner profit. Free. Your shop data stays on your phone.", "/apps/mobile-shop-manager/", "Open app page")
    return page("Knowlixa Apps: Mobile Shop Manager for Android", "Apps built by Knowlixa. Mobile Shop Manager is a free Android app for mobile phone shops with IMEI stock, sales, ledgers and reports.", "https://knowlixa.com/apps/", body, "/apps/index.md", '<link rel="stylesheet" href="/home.css?v=20261220c">\n', REVEAL + "\n")
