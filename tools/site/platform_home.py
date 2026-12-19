"""The Knowlixa platform home page: tools, apps, marketplace and insights. Only real features are described."""
import html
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
    steps = "".join('<div class="kf-step" data-i="%d"><h3>%s</h3><p>%s</p><div class="kf-inline">%s</div></div>' % (
        i, t, d, shot(n, a, w=360, h=612)) for i, (n, t, d, a) in enumerate(STEPS))
    stack = "".join('<img src="/img/%s.webp" width="360" height="612" alt="%s" loading="lazy" decoding="async"%s>' % (n, a, ' class="on"' if i == 0 else "") for i, (n, t, d, a) in enumerate(STEPS))
    body = """
<section class="kx-hero" aria-labelledby="kx-h1">
  <div class="kx-orb o1"></div><div class="kx-orb o2"></div><div class="kx-orb o3"></div>
  <div class="wrap kx-hero-in">
    <div class="kx-copy">
      <p class="kx-eyebrow">Knowlixa &middot; Arifwala, Pakistan</p>
      <h1 id="kx-h1">Technology,<br>made <em>useful.</em></h1>
      <p class="kx-lede">Smart tools. Powerful apps. One platform. Free tools for phone buyers, an Android app for phone shops, and a marketplace to buy and sell phones.</p>
      <div class="actions"><a class="btn main" href="#ecosystem">Explore the platform</a><a class="btn glass" href="/phones/browse/">Browse phones</a></div>
    </div>
    <div class="kx-stage" aria-hidden="false">
      <div class="kx-phone"><img src="/img/home.webp" width="360" height="612" alt="Mobile Shop Manager home screen showing today's sales, profit and recent transactions" fetchpriority="high"></div>
      <span class="kx-chip c1"><i></i>IMEI stock</span>
      <span class="kx-chip c2"><i></i>Udhaar ledger</span>
      <span class="kx-chip c3"><i></i>PTA tools</span>
    </div>
  </div>
</section>

<section class="kx-eco" id="ecosystem">
  <div class="wrap">
    <p class="kx-kicker">The ecosystem</p>
    <h2 class="kx-h2">Four parts. One platform.</h2>
    <div class="eco">
      %(eco)s
    </div>
  </div>
</section>

<section class="kx-feature" id="apps">
  <div class="wrap">
    <p class="kx-kicker">Featured app</p>
    <h2 class="kx-h2">Mobile Shop Manager</h2>
    <p class="kx-sub">Accounts for a mobile phone shop, on the owner&rsquo;s own phone. Your shop records stay on your device.</p>
    <div class="kf">
      <div class="kf-pin"><div class="kf-device">%(stack)s</div></div>
      <div class="kf-steps">%(steps)s
        <div class="actions"><a class="btn main" href="/apps/mobile-shop-manager/#download">Download for Android</a><a class="btn alt" href="/apps/mobile-shop-manager/">See the full app page</a></div>
        <p class="fine">Free &middot; Android 7 and newer &middot; an approved account is needed to sign in</p>
      </div>
    </div>
  </div>
</section>

<section class="kx-tools" id="tools-home">
  <div class="wrap">
    <p class="kx-kicker">Free tools</p>
    <h2 class="kx-h2">Useful before you buy or sell a phone</h2>
    <div class="cards">%(tools)s</div>
    <p class="more-row"><a href="/tools/">All tools &rarr;</a></p>
  </div>
</section>

<section class="kx-market" id="marketplace">
  <div class="wrap km">
    <div>
      <p class="kx-kicker">Knowlixa Phones</p>
      <h2 class="kx-h2">Find it. Compare it. <em>Make it yours.</em></h2>
      <p class="kx-sub">A simple marketplace for used and new phones in Pakistan. Search by brand, price and city, then contact the seller on WhatsApp.</p>
      <div class="actions"><a class="btn main" href="/phones/browse/">Browse phones</a><a class="btn alt" href="/phones/sell/">Sell your phone</a></div>
    </div>
    <ul class="km-list">
      <li><strong>Free to list</strong><span>Sellers add a phone with photos, price and city at no charge.</span></li>
      <li><strong>Checked before it shows</strong><span>Each listing is reviewed by us, and listings that get reports are hidden.</span></li>
      <li><strong>PTA status is stated by the seller</strong><span>Always verify the IMEI yourself. Our <a href="/tools/imei-checker/">IMEI checker</a> shows how.</span></li>
      <li><strong>Listings expire after 45 days</strong><span>So old, sold phones do not clutter the search.</span></li>
    </ul>
  </div>
</section>

<section class="kx-hub" id="insights">
  <div class="wrap">
    <p class="kx-kicker">Insights</p>
    <h2 class="kx-h2">Guides for phone buyers and shop owners</h2>
    <div class="cards">%(latest)s</div>
    <p class="more-row"><a href="/blog/">All articles &rarr;</a> &nbsp; <a href="/questions.html">FAQs &rarr;</a></p>
  </div>
</section>

<section class="kx-statement">
  <div class="wrap">
    <p class="kx-big rise">Built in Arifwala. <em>Used in a real shop.</em></p>
    <p class="kx-who rise">Knowlixa is made by Ghulam Fareed, co-owner of Mobile Zone. Every tool here exists because a phone shop needed it. If something does not work for you, you talk to the person who built it.</p>
    <div class="actions"><a class="btn main" href="/contact.html">Contact us</a><a class="btn alt" href="/about.html">About Knowlixa</a></div>
  </div>
</section>
""" % dict(
        eco="".join([
            eco_row("01", "Tools", "Free IMEI, PTA tax and profit tools that run in your browser.", "/tools/", "Open tools"),
            eco_row("02", "Apps", "Mobile Shop Manager: IMEI stock, sales and ledgers for phone shops.", "/apps/", "See apps"),
            eco_row("03", "Marketplace", "Knowlixa Phones: browse, list and contact sellers on WhatsApp.", "/phones/", "Browse phones"),
            eco_row("04", "Insights", "Plain-language guides on PTA, pricing and running a phone shop.", "/blog/", "Read guides")]),
        stack=stack, steps=steps, tools=home_tools(), latest=home_latest())
    ld = (PARTS / "ld.html").read_text().replace('"dateModified": "2026-12-12"', '"dateModified": "2026-12-19"')
    head = '<link rel="stylesheet" href="/home.css">\n' + ld + "\n"
    scripts = '<script src="/home.js" defer></script>\n'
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
    return page("Knowlixa Apps: Mobile Shop Manager for Android", "Apps built by Knowlixa. Mobile Shop Manager is a free Android app for mobile phone shops with IMEI stock, sales, ledgers and reports.", "https://knowlixa.com/apps/", body, "/apps/index.md", '<link rel="stylesheet" href="/home.css">\n', REVEAL + "\n")
