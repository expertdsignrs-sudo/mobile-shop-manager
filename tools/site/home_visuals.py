"""Icons, hero-carousel slides and illustrations, and per-tool guide copy for the Knowlixa home page and tool pages.
Everything here describes tools that exist; add a slide only when its route exists."""
import html, random

# ---------- icon sprite (24x24, stroke icons, currentColor) ----------
ICONS = {
 "qr": '<rect x="3.5" y="3.5" width="7" height="7" rx="1.5"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.5"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.5"/><path d="M14 14h2.5v2.5H14zM18 18h2.5M18 14h2.5M14 19v1.5"/>',
 "pdf": '<path d="M7 3h7l4 4v14H7z"/><path d="M14 3v4h4M9.5 13h5M9.5 16.5h5M9.5 9.5H11"/>',
 "img": '<rect x="3.5" y="4.5" width="17" height="15" rx="2.5"/><circle cx="9" cy="10" r="1.7"/><path d="m4 17 5-4.5 3.5 3L16 12l4 4.5"/>',
 "profit": '<path d="M4 19V9m6 10V5m6 14v-7m4 7H3"/><path d="m14 5 3 0 0 3"/>',
 "imei": '<rect x="6.5" y="2.5" width="11" height="19" rx="2.5"/><path d="m9.5 11.5 2 2 3.5-4M10.5 18.5h3"/>',
 "tax": '<path d="M7 3h10v18l-2.5-1.7L12 21l-2.5-1.7L7 21z"/><path d="m9.5 15 5-6M9.8 9.6h.01M14.2 14.4h.01"/>',
 "app": '<rect x="5.5" y="2.5" width="13" height="19" rx="3"/><path d="M9 7h6M9 11h6M9 15h3"/>',
 "merge": '<path d="M5 4v5a4 4 0 0 0 4 4h6M19 4v5a4 4 0 0 1-4 4"/><path d="M12 13v7m-3-3 3 3 3-3"/>',
 "compress": '<path d="M4 9h5V4M20 9h-5V4M4 15h5v5M20 15h-5v5"/>',
 "resize": '<path d="M4 14v6h6M20 10V4h-6M4 20l7-7M20 4l-7 7"/>',
 "imgpdf": '<rect x="3.5" y="3.5" width="9" height="9" rx="1.5"/><path d="m4 11 3-3 2.5 2L12 8"/><path d="M14 13h6.5v8H14zM16 16h2.5M16 18.5h2.5"/>',
 "words": '<path d="M4 6h16M4 11h16M4 16h10"/><path d="M17 15l1.5 3 3-.5"/>',
 "age": '<rect x="3.5" y="5" width="17" height="15.5" rx="2.5"/><path d="M3.5 10h17M8 3v4M16 3v4M8 14.5h.01M12 14.5h.01M16 14.5h.01"/>',
 "percent": '<path d="M19 5 5 19"/><circle cx="7" cy="7" r="2.5"/><circle cx="17" cy="17" r="2.5"/>',
 "guide": '<path d="M5 4.5A1.5 1.5 0 0 1 6.5 3H19v15H6.5A1.5 1.5 0 0 0 5 19.5z"/><path d="M5 19.5A1.5 1.5 0 0 0 6.5 21H19v-3M9 8h6M9 11.5h4"/>',
 "arrow": '<path d="M5 12h14m0 0-6-6m6 6-6 6"/>',
 "prev": '<path d="m15 5-7 7 7 7"/>', "next": '<path d="m9 5 7 7-7 7"/>',
 "pause": '<path d="M8 5v14M16 5v14"/>', "play": '<path d="M7 4.5v15l12-7.5z"/>',
 "lock": '<rect x="5" y="10.5" width="14" height="10" rx="2.5"/><path d="M8 10.5V8a4 4 0 0 1 8 0v2.5M12 14.5v2.5"/>',
 "free": '<path d="M3.5 12.5 12 4h7.5v7.5L11 20z"/><circle cx="15.5" cy="8.5" r="1.2"/>',
 "shop": '<path d="M4 9.5 5.5 4h13L20 9.5M4 9.5V20h16V9.5M4 9.5a2.7 2.7 0 0 0 5.3 0 2.7 2.7 0 0 0 5.4 0 2.7 2.7 0 0 0 5.3 0M10 20v-5h4v5"/>',
 "check": '<circle cx="12" cy="12" r="9"/><path d="m8 12.3 2.8 2.8L16 9.5"/>',
 "grid": '<rect x="4" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5"/>',
 "upload": '<path d="M12 16V4m-4 4 4-4 4 4M5 14v5h14v-5"/>',
 "download": '<path d="M12 4v12m-4-4 4 4 4-4M5 20h14"/>',
 "market": '<path d="M3 12 12 4l9 8M5.5 10.5V20h13v-9.5M10 20v-5h4v5"/>',
 "book": '<path d="M12 6.5C10.5 5 8 4.5 4 4.5v13c4 0 6.5.5 8 2 1.5-1.5 4-2 8-2v-13c-4 0-6.5.5-8 2zM12 6.5v13"/>',
}

def icon(name, cls="ic"):
    return '<svg class="%s" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><use href="#i-%s"/></svg>' % (cls, name)

def sprite():
    sy = "".join('<symbol id="i-%s" viewBox="0 0 24 24">%s</symbol>' % (k, v) for k, v in ICONS.items())
    return ('<svg width="0" height="0" style="position:absolute" aria-hidden="true" focusable="false"><defs>%s'
            '<linearGradient id="hg-glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".30"/><stop offset="1" stop-color="#fff" stop-opacity=".07"/></linearGradient>'
            '<linearGradient id="hg-card" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff"/><stop offset="1" stop-color="#E8EEF9"/></linearGradient>'
            '</defs>%s</svg>') % ("", sy)

# ---------- illustrations (viewBox 0 0 440 340). Accent comes from CSS color on .hc-art ----------
def _qr_cells():
    rnd = random.Random(7); n = 21; g = [[rnd.random() < .5 for _ in range(n)] for _ in range(n)]
    def clear(r0, c0):
        for r in range(r0 - 1, r0 + 8):
            for c in range(c0 - 1, c0 + 8):
                if 0 <= r < n and 0 <= c < n: g[r][c] = False
    for r0, c0 in ((0, 0), (0, 14), (14, 0)): clear(r0, c0)
    out = []
    for r in range(n):
        for c in range(n):
            if g[r][c]: out.append('<rect x="%d" y="%d" width="8" height="8" rx="1.6"/>' % (c * 8, r * 8))
    for r0, c0 in ((0, 0), (0, 14), (14, 0)):
        x, y = c0 * 8, r0 * 8
        out.append('<rect x="%d" y="%d" width="56" height="56" rx="10" fill="none" stroke="#0B1F3A" stroke-width="8"/><rect x="%d" y="%d" width="24" height="24" rx="5"/>' % (x + 4, y + 4, x + 16, y + 16))
    return "".join(out)

def art_qr():
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of a QR code card with Wi-Fi and WhatsApp labels">'
            '<rect x="70" y="30" width="230" height="270" rx="30" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".35"/>'
            '<g class="fl"><rect x="96" y="52" width="196" height="196" rx="22" fill="url(#hg-card)"/><g transform="translate(112 68)" fill="#0B1F3A" transform-origin="0 0"><g transform="scale(.9)">%s</g></g></g>'
            '<rect x="96" y="262" width="120" height="14" rx="7" fill="#fff" fill-opacity=".35"/>'
            '<g class="fl2"><rect x="270" y="60" width="140" height="48" rx="24" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="296" cy="84" r="12" fill="currentColor"/><text x="316" y="89" fill="#fff" font-size="15" font-weight="700">Wi-Fi</text></g>'
            '<g class="fl3"><rect x="250" y="208" width="168" height="48" rx="24" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="276" cy="232" r="12" fill="#5EE29A"/><text x="296" y="237" fill="#fff" font-size="15" font-weight="700">WhatsApp</text></g>'
            '<g class="fl"><rect x="300" y="150" width="110" height="40" rx="20" fill="currentColor"/><text x="324" y="176" fill="#0B1F3A" font-size="14" font-weight="800">PNG · SVG</text></g></svg>') % _qr_cells()

def art_pdf():
    pages = "".join('<g transform="translate(%d %d) rotate(%d)"><rect width="110" height="146" rx="12" fill="url(#hg-card)"/><rect x="16" y="20" width="60" height="8" rx="4" fill="#0B1F3A" fill-opacity=".75"/><rect x="16" y="40" width="78" height="6" rx="3" fill="#0B1F3A" fill-opacity=".2"/><rect x="16" y="54" width="70" height="6" rx="3" fill="#0B1F3A" fill-opacity=".2"/><rect x="16" y="68" width="78" height="6" rx="3" fill="#0B1F3A" fill-opacity=".2"/></g>' % p for p in ((40, 40, -8), (54, 92, 3), (36, 150, -3)))
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of three pages merging into one PDF">%s'
            '<path d="M170 170h70" stroke="currentColor" stroke-width="5" stroke-linecap="round" stroke-dasharray="2 12"/><path d="m232 156 16 14-16 14" fill="none" stroke="currentColor" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>'
            '<g class="fl"><rect x="262" y="52" width="140" height="190" rx="18" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><rect x="278" y="68" width="108" height="158" rx="12" fill="url(#hg-card)"/>'
            '<rect x="290" y="82" width="46" height="22" rx="7" fill="currentColor"/><text x="297" y="98" fill="#0B1F3A" font-size="13" font-weight="800">PDF</text>'
            '<rect x="290" y="118" width="84" height="7" rx="3.5" fill="#0B1F3A" fill-opacity=".25"/><rect x="290" y="134" width="70" height="7" rx="3.5" fill="#0B1F3A" fill-opacity=".25"/><rect x="290" y="150" width="84" height="7" rx="3.5" fill="#0B1F3A" fill-opacity=".25"/><rect x="290" y="166" width="58" height="7" rx="3.5" fill="#0B1F3A" fill-opacity=".25"/></g>'
            '<g class="fl2"><rect x="286" y="262" width="130" height="42" rx="21" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="308" cy="283" r="10" fill="#5EE29A"/><text x="326" y="288" fill="#fff" font-size="14" font-weight="700">In your browser</text></g></svg>') % pages

def art_img():
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of a photo being resized and compressed">'
            '<g class="fl"><rect x="60" y="50" width="270" height="200" rx="24" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><rect x="76" y="66" width="238" height="168" rx="16" fill="#1B3A6B"/>'
            '<circle cx="262" cy="108" r="20" fill="currentColor"/><path d="M76 200 150 130l54 52 34-30 76 62v20H92a16 16 0 0 1-16-16z" fill="#2E63C8"/><path d="m150 130 40 38-26 18-44-40z" fill="#fff" fill-opacity=".14"/></g>'
            '<rect x="92" y="82" width="206" height="136" rx="6" fill="none" stroke="#fff" stroke-width="2.5" stroke-dasharray="7 6"/>'
            '<g fill="#fff"><rect x="86" y="76" width="12" height="12" rx="3"/><rect x="292" y="76" width="12" height="12" rx="3"/><rect x="86" y="212" width="12" height="12" rx="3"/><rect x="292" y="212" width="12" height="12" rx="3"/></g>'
            '<g class="fl2"><rect x="270" y="236" width="140" height="46" rx="23" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><path d="M296 252v14m-6-6 6 6 6-6" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/><text x="312" y="264" fill="#fff" font-size="15" font-weight="700">Smaller file</text></g>'
            '<g class="fl3"><rect x="316" y="60" width="96" height="40" rx="20" fill="currentColor"/><text x="334" y="86" fill="#0B1F3A" font-size="14" font-weight="800">W × H</text></g></svg>')

def art_profit():
    bars = "".join('<rect x="%d" y="%d" width="30" height="%d" rx="9" fill="%s"/>' % (x, 236 - h, h, c) for x, h, c in ((88, 50, "#fff\" fill-opacity=\".35"), (128, 80, "#fff\" fill-opacity=\".35"), (168, 70, "#fff\" fill-opacity=\".35"), (208, 120, "currentColor"), (248, 150, "currentColor")))
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of a profit chart with margin and partner share labels">'
            '<g class="fl"><rect x="64" y="40" width="236" height="236" rx="28" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/>%s<path d="M80 236h204" stroke="#fff" stroke-opacity=".35" stroke-width="2"/>'
            '<path d="M102 160 142 130 182 140 222 96 262 70" fill="none" stroke="#fff" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"/><circle cx="262" cy="70" r="7" fill="#fff"/></g>'
            '<g class="fl2"><rect x="300" y="110" width="116" height="42" rx="21" fill="currentColor"/><text x="320" y="136" fill="#0B1F3A" font-size="14" font-weight="800">Profit</text></g>'
            '<g class="fl3"><rect x="292" y="176" width="124" height="42" rx="21" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><text x="312" y="202" fill="#fff" font-size="14" font-weight="700">Margin</text></g>'
            '<g class="fl"><rect x="286" y="240" width="132" height="42" rx="21" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><text x="302" y="266" fill="#fff" font-size="14" font-weight="700">Partner share</text></g></svg>') % bars

def art_imei():
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of a phone showing an IMEI number with a check mark">'
            '<g class="fl"><rect x="120" y="20" width="170" height="300" rx="36" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".45" stroke-width="2"/><rect x="134" y="38" width="142" height="264" rx="26" fill="#0E2447"/>'
            '<rect x="178" y="46" width="54" height="8" rx="4" fill="#fff" fill-opacity=".25"/><text x="148" y="110" fill="#fff" fill-opacity=".6" font-size="12" font-weight="700">IMEI</text>'
            '<text x="148" y="140" fill="#fff" font-size="13.5" font-weight="800" font-family="ui-monospace,Menlo,Consolas,monospace">490154203237518</text>'
            '<rect x="148" y="166" width="114" height="8" rx="4" fill="#fff" fill-opacity=".14"/><rect x="148" y="184" width="84" height="8" rx="4" fill="#fff" fill-opacity=".14"/>'
            '<rect x="148" y="228" width="114" height="40" rx="20" fill="currentColor"/><text x="160" y="253" fill="#0B1F3A" font-size="13" font-weight="800">Check number</text></g>'
            '<g class="fl2"><rect x="296" y="86" width="132" height="48" rx="24" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="318" cy="110" r="12" fill="#5EE29A"/><path d="m312 110 4.500 4.500 8-8.500" fill="none" stroke="#0B1F3A" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/><text x="336" y="115" fill="#fff" font-size="13" font-weight="700">Valid format</text></g>'
            '<g class="fl3"><rect x="4" y="196" width="116" height="48" rx="24" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><text x="18" y="225" fill="#fff" font-size="13.5" font-weight="700">SMS to 8484</text></g></svg>')

def art_tax():
    steps = "".join('<rect x="%d" y="%d" width="26" height="%d" rx="7" fill="%s"/>' % (84 + i * 32, 250 - h, h, "currentColor" if i == 3 else '#fff" fill-opacity=".32') for i, h in enumerate((20, 44, 74, 104, 134, 164)))
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Illustration of tax slabs as a rising staircase for tax year 2027">'
            '<g class="fl"><rect x="56" y="36" width="248" height="250" rx="28" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/>%s<path d="M76 250h226" stroke="#fff" stroke-opacity=".35" stroke-width="2"/>'
            '<text x="76" y="74" fill="#fff" fill-opacity=".7" font-size="13" font-weight="700">TAX SLABS</text></g>'
            '<g class="fl2"><rect x="290" y="70" width="130" height="44" rx="22" fill="currentColor"/><text x="308" y="97" fill="#0B1F3A" font-size="14" font-weight="800">Tax year 2027</text></g>'
            '<g class="fl3"><rect x="290" y="244" width="124" height="44" rx="22" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><text x="308" y="271" fill="#fff" font-size="14" font-weight="700">Sources shown</text></g></svg>') % steps

def art_app():
    return ('<svg viewBox="0 0 440 340" role="img" aria-label="Mobile Shop Manager app screen with IMEI stock and udhaar ledger labels">'
            '<g class="fl"><rect x="150" y="42" width="140" height="256" rx="26" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".45" stroke-width="2"/>'
            '<image href="/img/home.webp" x="158" y="50" width="124" height="240" preserveAspectRatio="xMidYMid slice" clip-path="inset(0 round 20px)"/></g>'
            '<g class="fl2"><rect x="6" y="84" width="128" height="44" rx="22" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="30" cy="106" r="9" fill="currentColor"/><text x="46" y="111" fill="#fff" font-size="13.5" font-weight="700">IMEI stock</text></g>'
            '<g class="fl3"><rect x="296" y="150" width="140" height="44" rx="22" fill="url(#hg-glass)" stroke="#fff" stroke-opacity=".4"/><circle cx="318" cy="172" r="9" fill="#5EE29A"/><text x="333" y="177" fill="#fff" font-size="13.5" font-weight="700">Udhaar ledger</text></g>'
            '<g class="fl"><rect x="8" y="236" width="124" height="44" rx="22" fill="currentColor"/><text x="22" y="263" fill="#0B1F3A" font-size="13.5" font-weight="800">Free \u00b7 Android</text></g></svg>')

# (id, accent, tool label, icon, headline, subtitle, cta, href, art)
SLIDES = [
 ("qr", "#6FA8FF", "QR Code Generator", "qr", "Make a QR code for anything.", "Links, Wi-Fi, WhatsApp chats and phone numbers. Download as PNG or SVG.", "Create QR code", "/tools/qr-code-generator/", art_qr),
 ("pdf", "#FF9B7A", "PDF tools", "pdf", "Merge, shrink and build PDFs.", "Combine files, reduce their size or turn images into a PDF. Nothing is uploaded.", "Open PDF tools", "/tools/category/pdf/", art_pdf),
 ("img", "#7FE0C3", "Image tools", "img", "Resize and compress photos.", "Make pictures smaller for sharing, forms and websites. Preview before you download.", "Open image tools", "/tools/category/image/", art_img),
 ("profit", "#E3B847", "Phone Profit Calculator", "profit", "Know your profit on every phone.", "Enter cost, extra costs and selling price. See profit, margin, markup and partner share.", "Calculate profit", "/tools/profit-margin-calculator/", art_profit),
 ("imei", "#8FB4FF", "IMEI Checker", "imei", "Check an IMEI before you buy.", "Verify the 15 digits, then check PTA status through PTA\u2019s own channels.", "Check an IMEI", "/tools/imei-checker/", art_imei),
 ("tax", "#B79CFF", "Salary Tax Calculator", "tax", "Estimate your salary tax.", "Pakistan tax year 2027 slabs from FBR, with sources and assumptions shown.", "Calculate tax", "/tools/pakistan-salary-tax-calculator/", art_tax),
 ("app", "#E3B847", "Mobile Shop Manager", "app", "Run your phone shop from your phone.", "IMEI stock, sales, udhaar ledgers and reports. A free Android app; your shop records stay on your device.", "See the app", "/apps/mobile-shop-manager/", art_app),
]

def carousel():
    sl = []
    for i, (sid, ac, label, ic, h, sub, cta, href, art) in enumerate(SLIDES):
        sl.append('<article class="hc-slide%s" id="hc-%s" role="group" aria-roledescription="slide" aria-label="%d of %d: %s" style="--ac:%s">'
                  '<div class="hc-copy"><span class="hc-tag">%s%s</span><h2>%s</h2><p>%s</p>'
                  '<a class="btn main hc-cta" href="%s">%s%s</a></div><div class="hc-art" style="color:%s">%s</div></article>' % (
                      " on" if i == 0 else "", sid, i + 1, len(SLIDES), html.escape(label), ac, icon(ic), html.escape(label), html.escape(h), html.escape(sub), href, html.escape(cta), icon("arrow"), ac, art()))
    dots = "".join('<button type="button" class="hc-dot" data-go="%d" aria-label="Go to slide %d: %s"%s><i></i></button>' % (i, i + 1, html.escape(s[2]), ' aria-current="true"' if i == 0 else "") for i, s in enumerate(SLIDES))
    return ('<section class="hc" aria-roledescription="carousel" aria-label="Featured Knowlixa tools and apps" data-interval="1000">'
            '<div class="hc-glow g1"></div><div class="hc-glow g2"></div>'
            '<div class="wrap hc-in"><h1 class="vh">Knowlixa: smart tools, powerful apps, one platform</h1>'
            '<div class="hc-track" aria-live="off">%s</div>'
            '<div class="hc-bar"><div class="hc-btns"><button type="button" class="hc-b" data-act="prev" aria-label="Previous slide">%s</button>'
            '<button type="button" class="hc-b" data-act="toggle" aria-label="Pause automatic slides" aria-pressed="false"><span class="hc-p">%s</span><span class="hc-pl">%s</span></button>'
            '<button type="button" class="hc-b" data-act="next" aria-label="Next slide">%s</button></div>'
            '<div class="hc-dots">%s</div>'
            '<label class="hc-speed">Speed <select aria-label="Seconds per slide"><option value="500">0.5 s</option><option value="1000" selected>1 s</option><option value="2000">2 s</option><option value="3000">3 s</option></select></label></div>'
            '<div class="hc-prog" aria-hidden="true"><i></i></div></div></section>') % ("".join(sl), icon("prev"), icon("pause"), icon("play"), icon("next"), dots)

# ---------- popular tools / categories ----------
ONE = {  # one-line explanations for cards
 "imei-checker": "Check an IMEI is typed correctly, then verify PTA status.",
 "pta-tax-guide": "Dated, sourced changes to phone duties and taxes.",
 "profit-margin-calculator": "Profit, margin, markup and partner share on a phone.",
 "pdf-merger": "Combine several PDF files into one.",
 "pdf-compressor": "Make a PDF smaller for email and uploads.",
 "image-to-pdf": "Turn photos and scans into a single PDF.",
 "image-compressor": "Shrink JPG, PNG and WebP files.",
 "image-resizer": "Set an exact size in pixels or percent.",
 "qr-code-generator": "QR codes for links, Wi-Fi, WhatsApp and calls.",
 "word-counter": "Words, characters and reading time. Urdu works.",
 "age-calculator": "Exact age in years, months and days.",
 "percentage-calculator": "Percent of, change, increase and reverse.",
 "pakistan-salary-tax-calculator": "Estimate salary tax for tax year 2027.",
}
TICON = {"imei-checker": "imei", "pta-tax-guide": "guide", "profit-margin-calculator": "profit", "pdf-merger": "merge", "pdf-compressor": "compress", "image-to-pdf": "imgpdf",
         "image-compressor": "compress", "image-resizer": "resize", "qr-code-generator": "qr", "word-counter": "words", "age-calculator": "age", "percentage-calculator": "percent",
         "pakistan-salary-tax-calculator": "tax"}
POPULAR = ["imei-checker", "profit-margin-calculator", "pdf-merger", "image-compressor", "qr-code-generator", "pakistan-salary-tax-calculator", "image-to-pdf", "word-counter"]
CATICON = {"phone": "imei", "pdf": "pdf", "image": "img", "text": "words", "calculators": "percent", "utilities": "qr"}

def popular_cards(T, CAT, CATEGORIES):
    names = {c[0]: c[1] for c in CATEGORIES}
    out = []
    for s in POPULAR:
        t = T[s]
        out.append('<a class="tc rise" href="/tools/%s/"><span class="tc-ic">%s</span><span class="tc-cat">%s</span><strong>%s</strong><span class="tc-d">%s</span><span class="tc-go">Open tool%s</span></a>' % (
            s, icon(TICON[s]), html.escape(names[CAT[s]]), html.escape(t[1]), html.escape(ONE[s]), icon("arrow")))
    return "".join(out)

def category_tiles(TOOLS, CAT, CATEGORIES):
    out = []
    for slug, name, desc in CATEGORIES:
        ts = [t for t in TOOLS if CAT[t[0]] == slug]
        chips = "".join('<a href="/tools/%s/">%s</a>' % (t[0], html.escape(t[1])) for t in ts)
        out.append('<div class="ct rise"><a class="ct-h" href="/tools/category/%s/"><span class="tc-ic">%s</span><span><strong>%s</strong><small>%d tool%s</small></span>%s</a><p>%s</p><div class="ct-l">%s</div></div>' % (
            slug, icon(CATICON[slug]), html.escape(name), len(ts), "" if len(ts) == 1 else "s", icon("arrow"), html.escape(desc), chips))
    return "".join(out)

# ---------- per-tool quick guide: what it does, who it is for, how to use it, what you get ----------
GUIDE = {
 "imei-checker": ("Checks that an IMEI number is typed correctly and points you to PTA\u2019s own channels for PTA status.", "Anyone buying or selling a used phone in Pakistan, and phone shops.", ["Dial *#06# on the phone to see its IMEI.", "Type the 15 digits and press Check the number.", "Send the IMEI by SMS to 8484 or use PTA\u2019s DVS website."], "A valid or invalid result for the number, plus links to check PTA status."),
 "pta-tax-guide": ("Collects reported changes to PTA duties and taxes on phones, each with a date and a link.", "Phone buyers, importers and shop owners who want to see what changed and when.", ["Read the dated list of changes.", "Open the linked source for any item.", "Confirm the current amount with PTA before paying."], "A sourced reading list. It does not calculate tax."),
 "profit-margin-calculator": ("Works out profit, margin, markup and each partner\u2019s share for a phone sale.", "Phone shop owners and partners who price used and new phones.", ["Enter what the phone cost you.", "Add extra costs and the selling price.", "Optionally set the partner split."], "Profit, margin %, markup % and the partner share, on screen."),
 "pdf-merger": ("Joins several PDF files into one document, in the order you choose.", "Students, office staff and anyone sending one file instead of many.", ["Add your PDFs or drag them in.", "Reorder with the arrows and remove any you do not need.", "Press Merge PDFs, then download."], "One merged PDF, named merged.pdf."),
 "pdf-compressor": ("Makes a PDF smaller so it fits email and upload limits.", "Anyone whose PDF is too large for a form, portal or email.", ["Add your PDF.", "Choose light (keeps text) or strong (best for scans) and set the quality.", "Compress, check the new size, then download."], "A smaller PDF, only offered when it is really smaller."),
 "image-to-pdf": ("Puts one or more images into a single PDF, one image per page.", "Anyone sending photos of documents, receipts or notes as one file.", ["Add your images and put them in order.", "Choose A4 or same-size pages and a margin.", "Press Create PDF, then download."], "One PDF with a page for each image."),
 "image-compressor": ("Reduces image file size with a quality slider and shows before and after sizes.", "People who need smaller photos for forms, email or websites.", ["Add one or more images.", "Pick the quality and the output type.", "Compress, compare the sizes, then download."], "Smaller JPG, WebP or PNG files."),
 "image-resizer": ("Changes an image to an exact size in pixels or by percentage.", "Anyone fitting a photo to a form, profile or web page.", ["Add your image.", "Type a width or height, or use a percentage or preset.", "Press Resize images, then download."], "Resized images in JPG, PNG or WebP."),
 "qr-code-generator": ("Creates QR codes for links, text, Wi-Fi, phone numbers and WhatsApp chats.", "Shops, events and anyone who wants people to scan instead of type.", ["Choose what the code should hold.", "Fill in the details and pick the colours and error correction.", "Generate, test it with a phone, then download."], "A QR code as PNG or SVG. The code is static and never expires."),
 "word-counter": ("Counts words, characters, sentences and paragraphs and estimates reading time.", "Writers, students and anyone with a word or character limit.", ["Type or paste your text.", "Read the counts as you type.", "Set a character limit to see how many are left."], "Live counts, including Urdu text."),
 "age-calculator": ("Calculates exact age in years, months and days from a date of birth.", "Anyone filling a form that asks for age on a particular date.", ["Choose the date of birth.", "Leave today\u2019s date or pick another date.", "Press Calculate age."], "Age in years, months and days, total days lived and the next birthday."),
 "percentage-calculator": ("Does five common percentage calculations in one place.", "Shop owners, students and anyone checking a discount, margin or change.", ["Pick the calculation that matches your question.", "Enter the two numbers.", "Read the answer under the form."], "The answer, with the plain-language result."),
 "pakistan-salary-tax-calculator": ("Estimates income tax on a salary using FBR salaried slabs for the tax year shown.", "Salaried people in Pakistan who want an estimate of annual and monthly tax.", ["Choose monthly or annual salary and enter the amount.", "Add a yearly bonus if you have one.", "Press Calculate tax and read the slab breakdown."], "Annual and monthly tax, effective rate and a slab-by-slab breakdown. It is an estimate."),
}

def guide_html(slug):
    if slug not in GUIDE: return ""
    what, who, steps, out = GUIDE[slug]
    li = "".join("<li>%s</li>" % html.escape(s) for s in steps)
    return ('<section class="tg" aria-labelledby="tg-h"><h2 id="tg-h">Quick guide</h2><div class="tg-grid">'
            '<div class="tg-c"><h3>What it does</h3><p>%s</p></div><div class="tg-c"><h3>Who it is for</h3><p>%s</p></div>'
            '<div class="tg-c tg-steps"><h3>How to use it</h3><ol>%s</ol></div><div class="tg-c"><h3>What you get</h3><p>%s</p></div></div></section>') % (
        html.escape(what), html.escape(who), li, html.escape(out))
