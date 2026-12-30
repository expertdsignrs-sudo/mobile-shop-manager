"""Homepage motion layer: hero, ecosystem illustration, workflow and showcase illustrations. Original Knowlixa artwork.
Only describes things that exist on the site. The Futures AI picture is an illustration and shows no market data."""
import html, json
from home_visuals import icon

def words(text, cls="xm-w"):
    """Split a headline into word spans so the title can animate word by word. Plain text stays readable without JS."""
    return " ".join('<span class="%s"><span>%s</span></span>' % (cls, w) for w in text.split(" "))

# five products around the Knowlixa core. angle in degrees, 0 = top
NODES = [
    ("tools", "Free tools", "/tools/", "grid", -90 + 0, "#35D6FF"),
    ("apps", "Apps", "/apps/", "app", -90 + 72, "#E3B847"),
    ("phones", "Phones", "/phones/browse/", "market", -90 + 144, "#168BFF"),
    ("fx", "Futures AI", "/futures-ai/", "trend", -90 + 216, "#A78BFA"),
    ("guides", "Guides", "/blog/", "book", -90 + 288, "#4ADE80"),
]

NODES3D = [
    {"label": "Free tools", "sub": "33 tools, no sign-up", "href": "/tools/", "color": "#35D6FF"},
    {"label": "Apps", "sub": "Mobile Shop Manager", "href": "/apps/", "color": "#E3B847"},
    {"label": "Phones", "sub": "Marketplace", "href": "/phones/browse/", "color": "#168BFF"},
    {"label": "Futures AI", "sub": "Market information", "href": "/futures-ai/", "color": "#A78BFA"},
    {"label": "Guides", "sub": "Blog and how-tos", "href": "/blog/", "color": "#4ADE80"},
]

def ecosystem(cls="xm-eco"):
    import math
    cx = cy = 260; R = 178
    parts = []
    lines = []; packets = []; nodes = []
    for i, (k, label, href, ic, ang, col) in enumerate(NODES):
        a = math.radians(ang); x = cx + R * math.cos(a); y = cy + R * math.sin(a)
        lines.append('<line class="xm-ln" x1="%d" y1="%d" x2="%.1f" y2="%.1f" stroke="%s"/>' % (cx, cy, x, y, col))
        packets.append('<circle class="xm-pk" cx="%d" cy="%d" r="4.5" fill="%s" style="--dx:%.1fpx;--dy:%.1fpx;animation-delay:%.1fs"/>' % (cx, cy, col, x - cx, y - cy, i * .7))
        nodes.append(
            '<a class="xm-nd" href="%s" aria-label="%s" style="--c:%s"><g transform="translate(%.1f %.1f)"><g class="xm-nd-in">'
            '<circle r="39" class="xm-nd-bg"/><circle r="39" class="xm-nd-ring"/>'
            '<g transform="translate(-13 -19) scale(1.08)" stroke="%s" fill="none" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><use href="#i-%s" width="24" height="24"/></g>'
            '<text y="25" text-anchor="middle" class="xm-nd-t">%s</text></g></g></a>' % (href, html.escape(label), col, x, y, col, ic, html.escape(label)))
    return (
        '<div class="%s" data-xm-parallax><svg viewBox="0 0 520 520" role="group" aria-label="Knowlixa ecosystem: free tools, apps, phones marketplace, Futures AI and guides around one platform">'
        '<defs><radialGradient id="xmcore" cx=".5" cy=".4" r=".7"><stop offset="0" stop-color="#35D6FF"/><stop offset=".55" stop-color="#168BFF"/><stop offset="1" stop-color="#1B2C6B"/></radialGradient>'
        '<radialGradient id="xmhalo"><stop offset="0" stop-color="#35D6FF" stop-opacity=".35"/><stop offset="1" stop-color="#35D6FF" stop-opacity="0"/></radialGradient></defs>'
        '<circle cx="260" cy="260" r="250" fill="url(#xmhalo)"/>'
        '<circle class="xm-orb-r r1" cx="260" cy="260" r="178"/><circle class="xm-orb-r r2" cx="260" cy="260" r="120"/><circle class="xm-orb-r r3" cx="260" cy="260" r="244"/>'
        '%s%s'
        '<g class="xm-core"><circle cx="260" cy="260" r="62" fill="url(#xmcore)"/><circle cx="260" cy="260" r="62" fill="none" stroke="rgba(255,255,255,.45)"/>'
        '<text x="260" y="278" text-anchor="middle" class="xm-core-k">K</text></g>'
        '<text x="260" y="352" text-anchor="middle" class="xm-core-t">Knowlixa</text>'
        '%s</svg></div>') % (cls, "".join(lines), "".join(packets), "".join(nodes))

def hero(n_tools):
    return ('<section class="xm-hero" id="top"><canvas class="xm-fx" aria-hidden="true"></canvas><div class="xm-grid" aria-hidden="true"></div>'
            '<div class="wrap xm-hero-in"><div class="xm-hero-copy">'
            '<p class="xm-eyebrow" data-xm="up"><i></i>Pakistan&rsquo;s platform for phone shops and everyday tools</p>'
            '<h1 class="xm-title" aria-label="Smart Tools. Powerful Apps. One Platform.">'
            '<span class="xm-line" aria-hidden="true">%s</span><span class="xm-line" aria-hidden="true">%s</span><span class="xm-line xm-grad" aria-hidden="true">%s</span></h1>'
            '<p class="xm-lede" data-xm="up">%d free online tools, an Android app for phone shops, a phones marketplace and a live crypto market view. Free to use, and built in a real shop in Arifwala.</p>'
            '<div class="actions" data-xm="up"><a class="btn main xm-mag" href="/tools/">Explore free tools</a><a class="btn glass xm-mag" href="/apps/mobile-shop-manager/">Get the app</a></div>'
            '<ul class="xm-trust" data-xm="up"><li>No sign-up for tools</li><li>Files stay in your browser</li><li>Shop data stays on your phone</li></ul></div>'
            '<div class="xm-hero-art">%s<div class="xm-3d" data-nodes=\'%s\'></div></div></div></section>') % (words("Smart Tools."), words("Powerful Apps."), words("One Platform."), n_tools, ecosystem(), html.escape(json.dumps(NODES3D), quote=False).replace("'", "&#39;"))

def stats(n_tools, n_cats):
    items = [(n_tools, "", "Free online tools"), (n_cats, "", "Tool categories"), (1, "", "Android app for phone shops"), (1, "", "Live crypto market view")]
    return '<ul class="xm-stats">%s</ul>' % "".join('<li><b data-count="%d">%d</b><span>%s</span></li>' % (n, n, t) for n, _, t in items)

def clip_panel(n_tools, n_cats):
    cards = [
        ("tools", "#35D6FF", "grid", "Free tools", "%d tools in %d categories for PDFs, images, text, calculators and phone buyers. Processed in your browser." % (n_tools, n_cats), "/tools/", "Browse tools"),
        ("apps", "#E3B847", "app", "Mobile Shop Manager", "IMEI stock, sales, ledgers and reports. Free Android app; records stay on your phone.", "/apps/mobile-shop-manager/", "See the app"),
        ("phones", "#168BFF", "market", "Knowlixa Phones", "A simple marketplace for used and new phones. Free to list, reviewed before it shows.", "/phones/browse/", "Browse phones"),
        ("fx", "#A78BFA", "trend", "Futures AI", "Crypto futures market information from public data. No signals, no advice.", "/futures-ai/", "Open Futures AI"),
    ]
    return ('<section class="xm-clip" id="platform"><div class="xm-clip-panel"><div class="wrap">'
            '<p class="xm-kicker">One platform</p><h2 class="xm-h2" data-split>One idea behind everything: <em>make the work simpler.</em></h2>%s'
            '</div></div></section>') % stats(n_tools, n_cats)

WF = [
    ("buy", "Buy", "Record the purchase from a supplier with the phone&rsquo;s IMEI.", "market"),
    ("stock", "Stock", "Each phone is its own record. Search by IMEI or model.", "imei"),
    ("sell", "Sell", "Pick the phone, set the price, take full or partial payment.", "profit"),
    ("ledger", "Ledger", "The customer balance and cash update on their own.", "book"),
    ("profit", "Profit", "Reports show profit and the partner share for any period.", "trend"),
]
def workflow():
    li = "".join('<li class="xm-wf-s" data-xm="up"><span class="xm-wf-n">%s</span><span class="xm-wf-i">%s</span><strong>%s</strong><span>%s</span></li>' % (i + 1, icon(ic), t, d) for i, (_, t, d, ic) in enumerate(WF))
    return '<div class="xm-wf xm-wf1" aria-label="How Mobile Shop Manager connects the day-to-day work of a phone shop"><div class="xm-wf-line" aria-hidden="true"><i></i></div><ol>%s</ol></div>' % li

def phones_art():
    chips = "".join('<rect x="%d" y="30" width="%d" height="26" rx="13" class="a-chip"/>' % (x, w) for x, w in ((30, 70), (110, 86), (206, 64)))
    cards = ""
    for i, (x, y) in enumerate(((30, 76), (240, 76), (30, 214), (240, 214))):
        cards += ('<g class="a-card" style="--i:%d"><rect x="%d" y="%d" width="190" height="122" rx="16" class="a-cardbg"/>'
                  '<rect x="%d" y="%d" width="52" height="92" rx="9" class="a-ph"/><rect x="%d" y="%d" width="14" height="3" rx="1.5" class="a-ph-n"/>'
                  '<rect x="%d" y="%d" width="96" height="9" rx="4.5" class="a-bar"/><rect x="%d" y="%d" width="64" height="9" rx="4.5" class="a-bar s"/>'
                  '<rect x="%d" y="%d" width="82" height="22" rx="11" class="a-wa"/></g>') % (i, x, y, x + 14, y + 15, x + 33, y + 22, x + 80, y + 24, x + 80, y + 44, x + 80, y + 82)
    return ('<svg class="xm-art" viewBox="0 0 460 350" role="img" aria-label="Illustration of the phones marketplace: filter chips and four phone listing cards with a WhatsApp contact button">'
            '<rect x="6" y="6" width="448" height="338" rx="26" class="a-frame"/>%s%s</svg>') % (chips, cards)

def futures_art():
    bars = ""
    seq = [(10, 40, 22, 1), (30, 34, 26, 1), (50, 46, 18, 0), (70, 30, 30, 1), (90, 22, 24, 0), (110, 28, 34, 1), (130, 18, 30, 1), (150, 26, 26, 0), (170, 14, 36, 1), (190, 20, 28, 1), (210, 10, 32, 1), (230, 18, 20, 0)]
    for i, (x, top, h, up) in enumerate(seq):
        X = 36 + x * 1.7
        bars += ('<g class="a-cd %s" style="--i:%d"><line x1="%.1f" y1="%d" x2="%.1f" y2="%d"/><rect x="%.1f" y="%d" width="12" height="%d" rx="2.5"/></g>') % (
            "u" if up else "d", i, X + 6, 70 + top - 8, X + 6, 70 + top + h + 8, X, 70 + top, h)
    return ('<svg class="xm-art" viewBox="0 0 460 300" role="img" aria-label="Illustration of a candlestick chart. It is artwork and does not show real market data.">'
            '<rect x="6" y="6" width="448" height="288" rx="26" class="a-frame"/>'
            '<g class="a-grid"><path d="M30 80H430M30 130H430M30 180H430M30 230H430"/></g>'
            '%s<path class="a-ema" d="M40 190C90 180 120 160 170 150S260 120 300 112 380 90 426 84"/>'
            '<text x="30" y="276" class="a-cap">Illustration only. Not live data.</text></svg>') % bars


# ---------------------------------------------------------------- round 2: advanced experiences
def marquee():
    w = ["Tools", "Apps", "Phones", "Futures AI", "Guides"]
    row = "".join('<span>%s</span><i aria-hidden="true"></i>' % x for x in w) * 2
    return '<div class="xm-marq" aria-hidden="true"><div class="xm-marq-t">%s</div></div>' % (row * 2)

def _tools_art():
    return ('<svg class="xm-sv" viewBox="0 0 480 360" role="img" aria-label="Illustration: a file goes into a tool and comes out converted, in the browser">'
            '<rect class="sv-fr" x="8" y="8" width="464" height="344" rx="28"/>'
            '<g class="sv-doc"><rect x="48" y="118" width="96" height="124" rx="12"/><path d="M68 156h56M68 178h56M68 200h36"/></g>'
            '<path class="sv-flow" d="M156 180H318"/><circle class="sv-dot" r="6" cx="156" cy="180"/>'
            '<g class="sv-tool"><rect x="196" y="140" width="88" height="80" rx="20"/><path d="M222 180l12 12 24-26"/></g>'
            '<g class="sv-out"><rect x="332" y="86" width="96" height="62" rx="12"/><rect x="332" y="160" width="96" height="62" rx="12"/><rect x="332" y="234" width="96" height="62" rx="12"/>'
            '<text x="380" y="124">PDF</text><text x="380" y="198">JPG</text><text x="380" y="272">QR</text></g>'
            '<text class="sv-cap" x="240" y="334">Your files stay in your browser</text></svg>')

def _guides_art():
    return ('<svg class="xm-sv" viewBox="0 0 480 360" role="img" aria-label="Illustration: a stack of guide pages with a checklist">'
            '<rect class="sv-fr" x="8" y="8" width="464" height="344" rx="28"/>'
            '<g class="sv-pg"><rect x="150" y="70" width="200" height="236" rx="14" style="--r:-7deg"/><rect x="140" y="62" width="200" height="236" rx="14" style="--r:-2deg"/>'
            '<rect x="130" y="54" width="200" height="236" rx="14" class="top"/><path d="M158 100h120M158 126h96M158 152h120M158 178h70"/>'
            '<path class="chk" d="M158 218l10 10 18-22M158 250l10 10 18-22"/></g></svg>')

def _app_art():
    return ('<div class="xm-sv-phone"><img src="/img/stock.webp" width="360" height="612" alt="The Stock screen of Mobile Shop Manager listing phones with their IMEI and price" loading="lazy" decoding="async"></div>')

CHAPTERS = [
    ("01", "Tools", "#35D6FF", "33 free tools that finish the job", "PDF, images, text, calculators and phone buyer checks. They run in your browser, so your files are not uploaded, and there is nothing to sign up for.", "/tools/", "Browse the tools", _tools_art),
    ("02", "Apps", "#E3B847", "A shop manager that lives on your phone", "Stock by IMEI, sales, udhaar ledgers, cash and profit. Your shop records stay on your own device.", "/apps/mobile-shop-manager/", "See Mobile Shop Manager", _app_art),
    ("03", "Phones", "#168BFF", "Find a phone. Contact the seller.", "A simple marketplace for used and new phones. Free to list, each listing is reviewed, and you reach the seller on WhatsApp.", "/phones/browse/", "Browse phones", phones_art),
    ("04", "Futures AI", "#A78BFA", "Crypto market information, not advice", "A live view of futures markets from public data, with real candlestick charts. No signals, no promises.", "/futures-ai/", "Open Futures AI", futures_art),
    ("05", "Guides", "#4ADE80", "Plain answers for phone shops", "How PTA tax works, how to price a used phone, how to check an IMEI. Written for people who run shops.", "/blog/", "Read the guides", _guides_art),
]
def story():
    pan = ""
    for i, (n, name, col, h, p, href, cta, art) in enumerate(CHAPTERS):
        pan += ('<article class="xm-pn" style="--c:%s" aria-labelledby="xmpn%d"><div class="xm-pn-in"><div class="xm-pn-t">'
                '<span class="xm-pn-n" aria-hidden="true">%s</span><p class="xm-pn-k">%s</p><h3 id="xmpn%d" class="xm-pn-h">%s</h3><p class="xm-pn-p">%s</p>'
                '<a class="btn main" href="%s">%s</a></div><div class="xm-pn-v"><div class="xm-pn-m">%s</div></div></div></article>') % (col, i, n, name, i, h, p, href, cta, art())
    rail = "".join('<li style="--c:%s"><span></span>%s</li>' % (c[2], c[1]) for c in CHAPTERS)
    bgs = "".join('<i style="--c:%s"></i>' % c[2] for c in CHAPTERS)
    return ('<section class="xm-story" id="story" aria-label="The Knowlixa platform, chapter by chapter"><div class="xm-story-bg" aria-hidden="true">%s</div>'
            '<div class="xm-story-pin"><div class="xm-story-head"><p class="xm-kicker">The platform</p><ol class="xm-rail">%s</ol><div class="xm-rail-bar" aria-hidden="true"><i></i></div></div>'
            '<div class="xm-story-track">%s</div></div></section>') % (bgs, rail, pan)

SIM = [
    ("stock", "Stock by IMEI", "Every phone is its own record, from the day you buy it until it is sold.", "The Stock screen listing phones with their IMEI and price", "imei"),
    ("sales", "Sell and invoice", "Pick the phone, set the price, take full or partial payment.", "The Sales screen listing recent sales", "profit"),
    ("ledger", "Udhaar ledgers", "Customer and supplier balances update on their own. Send a WhatsApp reminder.", "A customer ledger with WhatsApp reminder buttons", "book"),
    ("accounts", "Cash, bank, wallets", "See every account balance, and every move between them.", "The Accounts screen with cash, bank and wallet balances", "market"),
    ("reports", "Reports and profit", "Profit for any period, PDF and Excel export, and the partner split.", "The Reports screen", "trend"),
]
def sim():
    imgs = "".join('<img src="/img/%s.webp" width="360" height="612" alt="%s" loading="lazy" decoding="async"%s>' % (k, a, ' class="on"' if i == 0 else "") for i, (k, t, d, a, ic) in enumerate(SIM))
    nodes = "".join('<li class="xm-sm-n%s" data-i="%d"><span class="xm-sm-i">%s</span><span><strong>%s</strong><span>%s</span></span></li>' % (" on" if i == 0 else "", i, icon(ic), t, d) for i, (k, t, d, a, ic) in enumerate(SIM))
    return ('<div class="xm-sim" id="xm-sim"><div class="xm-sim-stage"><div class="xm-sim-l"><div class="xm-sim-ph"><div class="xm-sim-glare" aria-hidden="true"></div>'
            '<div class="xm-sim-scr">%s</div></div></div>'
            '<div class="xm-sim-r"><p class="xm-kicker">How a day in the shop flows</p><ol class="xm-sim-list">%s</ol>'
            '<div class="xm-sim-ex" aria-live="polite"><span class="xm-sim-ex-t">Example from the app&rsquo;s Stock screen</span>'
            '<dl><div><dt>Cost</dt><dd data-v="82000">Rs 82,000</dd></div><div><dt>Selling price</dt><dd data-v="91000">Rs 91,000</dd></div><div class="pf"><dt>Profit</dt><dd data-v="9000">Rs 9,000</dd></div></dl></div></div></div></div>') % (imgs, nodes)

def workflow2(steps, label):
    li = "".join('<li class="xm-wf-s" data-xm="up"><span class="xm-wf-n">%s</span><span class="xm-wf-i">%s</span><strong>%s</strong><span>%s</span></li>' % (i + 1, icon(ic), t, d) for i, (t, d, ic) in enumerate(steps))
    return '<div class="xm-wf xm-wf2" aria-label="%s"><div class="xm-wf-line" aria-hidden="true"><i></i></div><ol>%s</ol></div>' % (html.escape(label), li)

PHONE_FLOW = [("List", "A seller adds photos, price and city. Free.", "market"), ("Review", "We check each listing before it shows.", "imei"),
              ("Browse", "Search by brand, price and city.", "grid"), ("Contact", "Message the seller on WhatsApp.", "app"), ("Report", "Listings that get reports are hidden.", "book")]
FX_FLOW = [("Public data", "OKX public market data, no key and no account.", "market"), ("Refresh", "Updated about every 10 minutes, with the time shown.", "grid"),
           ("Indicators", "EMA, RSI, MACD, ADX and strength against BTC.", "profit"), ("Charts", "Candlesticks and a heatmap for every coin.", "trend"),
           ("You decide", "Information only. No buy or sell signals.", "book")]

def gallery(TOOLS, CAT, CATEGORIES):
    chips = '<button type="button" class="xm-chip" data-cat="all" aria-pressed="true">All <small>%d</small></button>' % len(TOOLS)
    for slug, name, _ in CATEGORIES:
        n = len([t for t in TOOLS if CAT[t[0]] == slug])
        if n: chips += '<button type="button" class="xm-chip" data-cat="%s" aria-pressed="false">%s <small>%d</small></button>' % (slug, html.escape(name), n)
    from home_visuals import CATICON
    tiles = ""
    for t in TOOLS:
        href = "/futures-ai/" if t[0] == "futures-ai" else "/tools/%s/" % t[0]
        tiles += ('<a class="xm-tile" data-cat="%s" data-d="%s" href="%s"><span class="xm-tile-i">%s</span><span class="xm-tile-n">%s</span></a>') % (CAT[t[0]], html.escape(t[2], quote=True), href, icon(CATICON[CAT[t[0]]]), html.escape(t[1]))
    return ('<section class="xm-gal" id="all-tools"><div class="wrap"><p class="xm-kicker">All %d free tools</p><h2 class="xm-h2">Pick a category. <em>The grid rearranges.</em></h2>'
            '<div class="xm-gal-bar"><div class="xm-chips" role="group" aria-label="Filter tools by category">%s</div>'
            '<label class="xm-search"><span class="vh">Search tools</span><input type="search" id="xm-q" placeholder="Search tools" autocomplete="off"></label></div>'
            '<div class="xm-gal-body"><div class="xm-tiles" id="xm-tiles">%s</div>'
            '<aside class="xm-spot" aria-live="polite"><p class="xm-spot-k">Tool</p><h3 class="xm-spot-h">Hover a tool</h3><p class="xm-spot-d">Move over any tile to see what it does. Select a category to filter the grid.</p><a class="xm-spot-a btn alt" href="/tools/">All tools</a></aside></div></div></section>') % (len(TOOLS), chips, tiles)
