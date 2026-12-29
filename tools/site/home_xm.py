"""Homepage motion layer: hero, ecosystem illustration, workflow and showcase illustrations. Original Knowlixa artwork.
Only describes things that exist on the site. The Futures AI picture is an illustration and shows no market data."""
import html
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
            '<div class="xm-hero-art">%s</div></div></section>') % (words("Smart Tools."), words("Powerful Apps."), words("One Platform."), n_tools, ecosystem())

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
    c = "".join('<a class="xm-pc xm-tilt" href="%s" style="--c:%s" data-xm="up"><span class="xm-pc-ic">%s</span><strong>%s</strong><span class="xm-pc-d">%s</span><span class="xm-pc-go">%s%s</span></a>' % (h, col, icon(ic), t, d, cta, icon("arrow")) for _, col, ic, t, d, h, cta in cards)
    return ('<section class="xm-clip" id="platform"><div class="xm-clip-panel"><div class="wrap">'
            '<p class="xm-kicker">One platform</p><h2 class="xm-h2" data-split>Everything starts from one useful idea: <em>make the work simpler.</em></h2>%s'
            '<div class="xm-pcs">%s</div></div></div></section>') % (stats(n_tools, n_cats), c)

WF = [
    ("buy", "Buy", "Record the purchase from a supplier with the phone&rsquo;s IMEI.", "market"),
    ("stock", "Stock", "Each phone is its own record. Search by IMEI or model.", "imei"),
    ("sell", "Sell", "Pick the phone, set the price, take full or partial payment.", "profit"),
    ("ledger", "Ledger", "The customer balance and cash update on their own.", "book"),
    ("profit", "Profit", "Reports show profit and the partner share for any period.", "trend"),
]
def workflow():
    li = "".join('<li class="xm-wf-s" data-xm="up"><span class="xm-wf-n">%s</span><span class="xm-wf-i">%s</span><strong>%s</strong><span>%s</span></li>' % (i + 1, icon(ic), t, d) for i, (_, t, d, ic) in enumerate(WF))
    return '<div class="xm-wf" aria-label="How Mobile Shop Manager connects the day-to-day work of a phone shop"><div class="xm-wf-line" aria-hidden="true"><i></i></div><ol>%s</ol></div>' % li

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
