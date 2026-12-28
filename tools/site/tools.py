"""Builds /tools/: index, IMEI checker, PTA tax guide, margin calculator. Run from the repo root: python3 tools/site/tools.py"""
import html, json, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import page, OUT
SITE = "https://knowlixa.com"
D = OUT / "tools"

TOOLS = [
    ("imei-checker", "IMEI Checker for Pakistan", "Check that an IMEI is typed correctly, then check its PTA status through PTA's own channels.", "IMEI Checker: Validate and Check PTA Status"),
    ("pta-tax-guide", "PTA Mobile Tax Guide", "Reported changes to PTA duties and taxes on phones, with dates and links. No invented rates.", "PTA Mobile Tax Guide 2026-27: What Is Reported"),
    ("profit-margin-calculator", "Phone Profit Calculator", "Cost, extra costs and selling price in; profit, margin, markup and partner share out.", "Phone Profit and Margin Calculator for Shops"),
    ("pdf-merger", "PDF Merger", "Combine several PDF files into one in your browser. Reorder, preview and download. Your files are never uploaded.", "PDF Merger: Combine PDF Files Free, No Upload"),
    ("pdf-compressor", "PDF Compressor", "Make a PDF smaller for email and uploads. Light mode keeps text, strong mode shrinks scans. Runs in your browser; nothing is uploaded.", "PDF Compressor: Reduce PDF Size Free, No Upload"),
    ("image-compressor", "Image Compressor", "Reduce JPG, PNG and WebP file size with a quality slider. See before and after sizes and preview the result. Nothing is uploaded.", "Image Compressor: Reduce JPG, PNG, WebP Size Free"),
    ("image-resizer", "Image Resizer", "Resize images by pixels or percentage and keep proportions. Preview the new size, then download. Done in your browser, no upload.", "Image Resizer: Change Photo Size in Pixels Online"),
    ("image-to-pdf", "Image to PDF Converter", "Convert JPG, PNG and WebP images to one PDF. Set page order, size and margin, preview and download. Nothing is uploaded.", "Image to PDF Converter: JPG, PNG to PDF Free"),
    ("qr-code-generator", "QR Code Generator", "Create QR codes for links, text, Wi-Fi, phone numbers and WhatsApp. Download PNG or SVG. Made in your browser; nothing is sent.", "QR Code Generator for Links, Wi-Fi and WhatsApp"),
    ("word-counter", "Word and Character Counter", "Count words, characters, sentences and paragraphs, with reading time and a character limit check. Works with English and Urdu.", "Word and Character Counter for English and Urdu"),
    ("age-calculator", "Age Calculator", "Find exact age in years, months and days, total days lived and the next birthday, on today's date or any date.", "Age Calculator: Exact Age in Years, Months, Days"),
    ("percentage-calculator", "Percentage Calculator", "Five percentage calculations: percent of a number, what percent, percentage change, increase or decrease, and finding the whole.", "Percentage Calculator: Percent Of, Change, Increase"),
    ("pakistan-salary-tax-calculator", "Pakistan Salary Tax Calculator", "Estimate salary income tax in Pakistan for tax year 2027 using FBR slabs. Shows the year, slabs, sources and assumptions.", "Pakistan Salary Tax Calculator, Tax Year 2027"),
]
# Adding a tool: append a tuple above, give it a category here, add keywords, and register its page builder in BUILDERS below.
CATEGORIES = [
    ("phone", "Phone and shop", "Tools for buying, selling and running a mobile phone shop."),
    ("pdf", "PDF", "Merge, compress and create PDF files in your browser."),
    ("image", "Image", "Compress and resize images in your browser."),
    ("text", "Text", "Count and check your writing."),
    ("calculators", "Calculators", "Age, percentage and Pakistan salary tax."),
    ("utilities", "Utilities", "Small everyday helpers."),
]
CAT = {"imei-checker": "phone", "pta-tax-guide": "phone", "profit-margin-calculator": "phone", "pdf-merger": "pdf", "pdf-compressor": "pdf", "image-to-pdf": "pdf",
       "image-compressor": "image", "image-resizer": "image", "word-counter": "text", "age-calculator": "calculators", "percentage-calculator": "calculators",
       "pakistan-salary-tax-calculator": "calculators", "qr-code-generator": "utilities"}
KEYWORDS = {"imei-checker": "pta imei check mobile registration", "pta-tax-guide": "pta tax duty phone customs", "profit-margin-calculator": "profit margin markup shop partner",
            "pdf-merger": "combine join pdf", "pdf-compressor": "reduce shrink pdf size", "image-compressor": "reduce jpg png webp photo size", "image-resizer": "photo size pixels width height",
            "image-to-pdf": "jpg png convert pdf", "qr-code-generator": "qr barcode wifi whatsapp", "word-counter": "characters sentences urdu reading time", "age-calculator": "date of birth birthday",
            "percentage-calculator": "percent increase decrease change", "pakistan-salary-tax-calculator": "fbr income tax slabs salaried"}
FEATURED = ["imei-checker", "profit-margin-calculator", "pdf-merger", "image-compressor", "qr-code-generator", "pakistan-salary-tax-calculator"]
import tools_batch2 as B2, tools_batch3 as B3, tools_batch4 as B4
TOOLS += B2.TOOLS + B3.TOOLS + B4.TOOLS; CAT.update(B2.CAT); CAT.update(B3.CAT); CAT.update(B4.CAT); KEYWORDS.update(B2.KEYWORDS); KEYWORDS.update(B3.KEYWORDS); KEYWORDS.update(B4.KEYWORDS)
CATEGORIES[3] = ("text", "Text", "Count, clean, sort and convert your writing.")
CATEGORIES.insert(5, ("developer", "Developer", "JSON, Base64 and UUID helpers that run in your browser."))
# Futures AI is a full page at /futures-ai/, not a /tools/<slug>/ page. It is listed in the directory under its own category.
CATEGORIES.append(("finance", "Finance & Trading", "Market data and research pages. Information only, no trading advice."))
EXTRA = [("futures-ai", "Futures AI: Market Intelligence", "Heatmap, strength against Bitcoin, momentum, volume and volatility for the biggest crypto futures markets, with real candlestick charts. Information only, no trade signals.", "Futures AI")]
CAT["futures-ai"] = "finance"; KEYWORDS["futures-ai"] = "crypto futures bitcoin okx market heatmap rsi macd trading scanner"
T = {t[0]: t for t in TOOLS}

def crumbs(name):
    return '<nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / <a href="/tools/">Tools</a> / %s</nav>' % html.escape(name)

def ld(slug, name, desc, faq, extra=None):
    url = "%s/tools/%s/" % (SITE, slug)
    g = [{"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
        {"@type": "ListItem", "position": 1, "name": "Home", "item": SITE + "/"},
        {"@type": "ListItem", "position": 2, "name": "Tools", "item": SITE + "/tools/"},
        {"@type": "ListItem", "position": 3, "name": name, "item": url}]},
         {"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [{"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in faq]},
         {"@context": "https://schema.org", "@type": "WebApplication", "name": name, "description": desc, "url": url, "applicationCategory": "UtilitiesApplication", "operatingSystem": "Any (web browser)", "isAccessibleForFree": True,
          "offers": {"@type": "Offer", "price": "0", "priceCurrency": "PKR"}, "publisher": {"@type": "Organization", "name": "Knowlixa", "url": SITE + "/"}}]
    if extra == "article":
        g = g[:2]
    return "".join('<script type="application/ld+json">%s</script>\n' % json.dumps(x, ensure_ascii=False) for x in g)

def faq_html(faq):
    return "<h2>Questions</h2>" + "".join('<details class="q"><summary>%s</summary><p>%s</p></details>' % (html.escape(q), html.escape(a)) for q, a in faq)

SHARE_JS = '<script src="/tools/share.js" defer></script>'
def og(doc, img, alt):
    """Give a page its own 1200x630 social image instead of the generic home image."""
    u = "https://knowlixa.com/img/tools/%s.webp" % img
    doc = doc.replace("https://knowlixa.com/img/home.webp", u)
    return doc.replace('<meta name="twitter:card"', '<meta property="og:image:width" content="1200"><meta property="og:image:height" content="630"><meta property="og:image:alt" content="%s"><meta name="twitter:card"' % html.escape(alt + " on Knowlixa", quote=True), 1)

def share_html(name, url):
    import urllib.parse as up
    msg = up.quote("%s, a free tool on Knowlixa: %s" % (name, url), safe="")
    return ('<section class="kx-share" aria-label="Share this tool"><strong>Found it useful? Share it.</strong><div class="kx-share-btns">'
            '<a class="btn alt" href="https://wa.me/?text=%s" target="_blank" rel="noopener nofollow">WhatsApp</a>'
            '<a class="btn alt" href="https://www.facebook.com/sharer/sharer.php?u=%s" target="_blank" rel="noopener nofollow">Facebook</a>'
            '<a class="btn alt" href="https://twitter.com/intent/tweet?text=%s" target="_blank" rel="noopener nofollow">X</a>'
            '<button class="btn alt" type="button" data-share-copy data-url="%s">Copy link</button>'
            '<button class="btn main" type="button" data-share-native data-url="%s" data-title="%s" hidden>Share&hellip;</button></div></section>') % (
        msg, up.quote(url, safe=""), msg, url, url, html.escape(name, quote=True))

def write(slug, body, faq, extra_scripts="", extra=None, head_extra=""):
    t = T[slug]
    url = "%s/tools/%s/" % (SITE, slug)
    desc = t[2]
    assert len(t[3]) <= 60, (slug, len(t[3]))
    assert len(desc) <= 155
    (D / slug).mkdir(parents=True, exist_ok=True)
    import home_visuals
    if "<h2>Questions</h2>" in body: body = body.replace("<h2>Questions</h2>", home_visuals.guide_html(slug) + "<h2>Questions</h2>", 1)
    else: raise SystemExit("no FAQ heading to anchor the quick guide in " + slug)
    if "tool.css" not in head_extra: head_extra = '<link rel="stylesheet" href="/tools/tool.css">\n' + head_extra
    body = body.replace("<h2>Questions</h2>", share_html(t[1], url) + "<h2>Questions</h2>", 1)
    out = page(t[3], html.escape(desc, quote=True), url, body, "/tools/%s/" % slug, head_extra + ld(slug, t[1], desc, faq, extra), extra_scripts + SHARE_JS)
    (D / slug / "index.html").write_text(og(out, slug, t[1]))
    md = "# %s\n\n%s\n\nOpen the interactive page: %s\n\n" % (t[1], desc, url) + "".join("## %s\n\n%s\n\n" % (q, a) for q, a in faq)
    (D / slug / "index.md").write_text(md)

# ---------- IMEI checker ----------
IMEI_FAQ = [
 ("Does this page check PTA registration?", "No. PTA does not offer a public lookup that other websites can use. This page checks that the 15 digits are a valid IMEI, then points you to PTA's own channels: an SMS to 8484, the PTA DVS website and the PTA DVS app."),
 ("What does it mean when the last digit does not match?", "The 15th digit of an IMEI is a check digit worked out from the first 14. If it does not match, the number was typed wrongly or is not a genuine IMEI. Dial *#06# on the phone and type the number again."),
 ("My phone has two SIM slots. Which IMEI do I check?", "Check every IMEI the phone shows. A dual-SIM phone has two, and a phone with an eSIM can show more. Dial *#06# to see them all."),
 ("What do the PTA statuses mean?", "Compliant means the phone is registered and works on Pakistani networks. GSMA Valid means a genuine IMEI that is not yet registered in Pakistan; duties must be paid within the period PTA states, which PTA's FAQ gives as 60 days from first use on a local network. Non-Compliant means it is blocked or will be. Stolen and Fraudulent Activity mean the IMEI has been reported. Read the wording on PTA's own FAQ page."),
 ("Is my IMEI sent to Knowlixa?", "No. The check runs in your browser. Nothing you type is sent to our server. The SMS button opens your own messaging app."),
 ("Can I trust a seller's screenshot of PTA status?", "No. Check the IMEI yourself, from the phone's own *#06# screen, before you pay."),
]
def imei():
    body = """<div class="wrap tool">%s
<div class="blog-hero"><div class="kicker">Tool</div><h1>IMEI Checker for Pakistan</h1>
<p class="sub">Step 1: check the IMEI is typed correctly. Step 2: check its PTA status with PTA itself. We do not pretend to be PTA.</p></div>
<div class="panel">
<form id="f" novalidate><label for="imei">IMEI (15 digits)</label>
<input id="imei" name="imei" inputmode="numeric" autocomplete="off" maxlength="24" placeholder="e.g. 35 123456 654321 0" aria-describedby="res">
<div class="actions"><button class="btn main" type="submit">Check the number</button></div></form>
<div id="res" role="status" aria-live="polite" class="res" hidden></div>
</div>
<div id="next" class="panel" hidden><h2>Step 2: check PTA status</h2>
<p>Use one of PTA&rsquo;s own channels. Check every IMEI on dual-SIM phones.</p>
<div class="actions"><a class="btn main" id="sms" href="sms:8484">SMS the IMEI to 8484</a><a class="btn alt" href="https://dvs.pta.gov.pk/" rel="noopener">Open PTA DVS website</a></div>
<p class="fine">The SMS button opens your messaging app with the IMEI filled in. Standard SMS charges may apply. Source: <a href="https://dirbs.pta.gov.pk/faqs" rel="noopener">PTA DIRBS FAQs</a>.</p></div>
<noscript><p class="notice">This checker needs JavaScript for the digit check. You can still use PTA&rsquo;s channels: SMS the 15-digit IMEI to 8484 or visit <a href="https://dvs.pta.gov.pk/">dvs.pta.gov.pk</a>.</p></noscript>
<h2>How to find the IMEI</h2><ol><li>Open the phone app and dial <strong>*#06#</strong>. The IMEI appears on screen.</li><li>Or look in Settings &rarr; About phone, or on the box and the SIM tray.</li><li>Make sure the number on the screen matches the box and the seller&rsquo;s paper.</li></ol>
<h2>What the PTA statuses mean</h2>
<table class="tbl"><thead><tr><th>Status</th><th>Meaning, as PTA describes it</th></tr></thead><tbody>
<tr><td>Compliant</td><td>Registered; works on Pakistani networks.</td></tr>
<tr><td>GSMA Valid</td><td>Genuine IMEI, not yet registered in Pakistan. Register and pay the duties within the period PTA states (60 days from first local use in PTA&rsquo;s FAQ).</td></tr>
<tr><td>Non-Compliant</td><td>Blocked, or will be blocked after first use on a Pakistani network.</td></tr>
<tr><td>Stolen / Fraudulent Activity</td><td>The IMEI has been reported. Do not buy.</td></tr></tbody></table>
<p class="fine">Always confirm the wording and time limits on <a href="https://dirbs.pta.gov.pk/faqs" rel="noopener">PTA&rsquo;s page</a>; rules change.</p>
<h2>Shop owner?</h2><p>Mobile Shop Manager records every phone by IMEI from purchase to sale, so you can see what is in stock and what each phone earned. <a href="/apps/mobile-shop-manager/#download">Download it free</a>. Related reading: <a href="/blog/pta-tax-imei-check-pakistan-phone-shops.html">PTA tax and IMEI checks for phone shops</a>.</p>
%s</div>""" % (crumbs("IMEI Checker"), faq_html(IMEI_FAQ))
    js = """<script src="/tools/imei.js"></script><script>
(function(){var f=document.getElementById('f'),i=document.getElementById('imei'),r=document.getElementById('res'),n=document.getElementById('next'),s=document.getElementById('sms');
f.addEventListener('submit',function(e){e.preventDefault();var a=Imei.analyse(i.value);r.hidden=false;n.hidden=true;
if(a.ok){r.className='res good';r.innerHTML='<strong>Valid IMEI format.</strong> Type allocation code (first 8 digits): '+a.tac+'. Serial: '+a.serial+'. Check digit: '+a.check+'.<br>This only proves the digits are consistent. It does not show PTA status.';
n.hidden=false;s.href='sms:8484?body='+a.imei;}
else{r.className='res bad';r.textContent=a.error}});})();</script>"""
    write("imei-checker", body, IMEI_FAQ, js)

# ---------- PTA tax guide ----------
TAX_FAQ = [
 ("What is the PTA tax on my phone?", "It depends on the phone's declared value band and on the rules in force on the day you register it. The only exact figure is the one PTA shows for your IMEI. Use PTA's own channels, listed on this page."),
 ("Why does this page not have a calculator?", "We could not find an official, notified rate table. Calculators that exist elsewhere label their results approximate and cite no official source. A calculator on our site would only be guessing, so we list what has been reported, with dates and links."),
 ("Are the figures on this page official?", "No. They are taken from news reports of announcements in June and September 2026 and neither report names a notification number. Treat them as background and confirm with PTA or FBR."),
 ("Did phone taxes go down in 2026?", "News reports say duties on many imported phones were cut for FY2026-27. See the dated list on this page and check the official notification before you price a phone."),
 ("Who pays the tax on a phone brought into Pakistan?", "The person registering the phone pays the duties and taxes when registering it with PTA. Shops should include any such cost in the phone's cost price when they work out profit."),
]
def tax():
    body = """<div class="wrap tool">%s
<div class="blog-hero"><div class="kicker">Guide &middot; reviewed 17 December 2026</div><h1>PTA Mobile Tax Guide 2026-27</h1>
<p class="sub">What the press has reported about duties and taxes on phones this year, with dates and links. We do not publish a calculator, because we have not found an official rate table to calculate from.</p></div>
<p class="notice"><strong>Not official.</strong> These are news reports, not a government notification. For the exact amount on a phone, ask PTA: <a href="https://dvs.pta.gov.pk/" rel="noopener">PTA DVS website</a>, SMS to 8484, or the PTA DVS app.</p>
<h2>Reported changes, newest first</h2>
<div class="timeline">
<div class="tl"><time datetime="2026-09-10">10 September 2026</time><p>ProPakistani reported cuts to regulatory duty on fully built smartphones across all value bands, plus lower additional customs duty, attributed to a Commerce Ministry brief. No notification number was given. <a href="https://propakistani.pk/2026/09/10/pakistan-cuts-smartphone-duty-by-up-to-20/" rel="noopener">Read the report</a>.</p>
<table class="tbl"><caption>Regulatory duty per phone, before and after, as reported (Rs)</caption><thead><tr><th>Value band</th><th>Before</th><th>After</th></tr></thead><tbody>
<tr><td>Up to $30</td><td>300</td><td>240</td></tr><tr><td>$30 to $100</td><td>3,000</td><td>2,400</td></tr><tr><td>$100 to $200</td><td>7,500</td><td>6,000</td></tr><tr><td>$200 to $350</td><td>11,000</td><td>8,800</td></tr><tr><td>$350 to $500</td><td>15,000</td><td>12,000</td></tr><tr><td>Over $500</td><td>22,000</td><td>17,600</td></tr></tbody></table></div>
<div class="tl"><time datetime="2026-06-24">24 June 2026</time><p>ProPakistani reported that the Finance Act 2026-27 cuts duty and tax on phones valued $101 to $200 from 1 July: regulatory duty from Rs 7,500 to Rs 6,000, income tax from Rs 930 to Rs 100, and the mobile levy from Rs 600 to Rs 20 (as reported). Sales tax stayed at 18%%. <a href="https://propakistani.pk/2026/06/24/govt-reduces-pta-tax-on-mid-range-mobile-phones/" rel="noopener">Read the report</a>.</p></div>
<div class="tl"><time datetime="2026-06-22">22 June 2026</time><p>ProPakistani reported that imported high-end phones would become cheaper from 1 July. <a href="https://propakistani.pk/2026/06/22/imported-high-end-phones-to-become-rs-14000-cheaper-from-july-1/" rel="noopener">Read the report</a>.</p></div>
</div>
<h2>How to get the exact amount</h2>
<ol><li>Find the IMEI with *#06# and <a href="/tools/imei-checker/">check it is typed correctly</a>.</li><li>Check it with PTA: SMS to 8484, the PTA DVS website or the DVS app.</li><li>If the phone is GSMA Valid, PTA shows what is payable. Pay through the official channel only.</li></ol>
<h2>For shop owners</h2>
<p>Add the tax you paid to the phone&rsquo;s cost before you set a price, or your profit will look bigger than it is. The <a href="/tools/profit-margin-calculator/">profit calculator</a> has a box for extra costs. Read the full guide: <a href="/blog/pta-tax-imei-check-pakistan-phone-shops.html">PTA tax and IMEI checks for phone shops</a>.</p>
%s</div>""" % (crumbs("PTA Mobile Tax Guide"), faq_html(TAX_FAQ))
    write("pta-tax-guide", body, TAX_FAQ, "", "article")

# ---------- margin calculator ----------
MARGIN_FAQ = [
 ("What is the difference between margin and markup?", "Margin is profit as a share of the selling price. Markup is profit as a share of the cost. A phone bought for Rs 80,000 and sold for Rs 100,000 has a 20% margin and a 25% markup."),
 ("Should I include repairs and PTA tax in the cost?", "Yes. Anything you spent to get the phone ready to sell belongs in the cost, otherwise the profit shown is too high. Use the extra costs box."),
 ("What does the partner share do?", "If you split profit with a partner, enter their percentage and the page shows each share. If the phone sold at a loss, the loss is shown as it is."),
 ("Are my numbers saved or sent anywhere?", "No. The calculation happens in your browser and nothing is sent to our server."),
]
def margin():
    body = """<div class="wrap tool">%s
<div class="blog-hero"><div class="kicker">Tool</div><h1>Phone Profit and Margin Calculator</h1>
<p class="sub">Type what the phone cost you and what you sold it for. Everything is calculated in your browser, from your numbers only.</p></div>
<div class="panel"><form id="f" novalidate class="grid2">
<div><label for="cost">Cost price (Rs)</label><input id="cost" inputmode="decimal" autocomplete="off"></div>
<div><label for="extra">Extra costs: repair, tax, accessories (Rs)</label><input id="extra" inputmode="decimal" autocomplete="off" placeholder="0"></div>
<div><label for="price">Selling price (Rs)</label><input id="price" inputmode="decimal" autocomplete="off"></div>
<div><label for="partner">Partner&rsquo;s share of profit (%%)</label><input id="partner" inputmode="decimal" autocomplete="off" placeholder="0"></div>
<div class="full actions"><button class="btn main" type="submit">Calculate</button></div></form>
<div id="res" role="status" aria-live="polite" class="res" hidden></div></div>
<div class="panel"><h2>What price do I need?</h2><form id="g" novalidate class="grid2">
<div><label for="c2">Cost including extra costs (Rs)</label><input id="c2" inputmode="decimal" autocomplete="off"></div>
<div><label for="m2">Margin I want (%%)</label><input id="m2" inputmode="decimal" autocomplete="off" placeholder="10"></div>
<div class="full actions"><button class="btn alt" type="submit">Find the price</button></div></form>
<div id="res2" role="status" aria-live="polite" class="res" hidden></div></div>
<p class="fine">Margin is profit divided by selling price. Markup is profit divided by cost. They are not the same number.</p>
<h2>Track it automatically</h2><p>Mobile Shop Manager records each phone&rsquo;s cost and sale price and splits profit between partners for you. <a href="/apps/mobile-shop-manager/#download">Download it free</a>. See also <a href="/blog/phone-shop-pricing-iphone-18-pro-pixel-11.html">how to price a new phone for your shop</a>.</p>
%s</div>""" % (crumbs("Profit Calculator"), faq_html(MARGIN_FAQ))
    js = """<script src="/tools/margin.js"></script><script>
(function(){function $(i){return document.getElementById(i)}function rs(n){return 'Rs '+Math.round(n).toLocaleString('en-US')}function pc(n){return (Math.round(n*10)/10)+'%'}
$('f').addEventListener('submit',function(e){e.preventDefault();var r=$('res'),p=Margin.profit($('cost').value,$('extra').value,$('price').value,$('partner').value);r.hidden=false;
if(!p.ok){r.className='res bad';r.textContent=p.error;return}
var h='<strong>'+(p.profit>=0?'Profit ':'Loss ')+rs(Math.abs(p.profit))+'</strong><br>Total cost '+rs(p.totalCost)+' &middot; Margin '+pc(p.marginPct)+' &middot; Markup '+pc(p.markupPct);
if(parseFloat($('partner').value)>0)h+='<br>Partner '+rs(p.partnerShare)+' &middot; You '+rs(p.yourShare);
r.className='res '+(p.profit>=0?'good':'bad');r.innerHTML=h});
$('g').addEventListener('submit',function(e){e.preventDefault();var r=$('res2'),p=Margin.priceFor($('c2').value,0,$('m2').value);r.hidden=false;
if(!p.ok){r.className='res bad';r.textContent=p.error;return}r.className='res good';r.innerHTML='<strong>Sell at '+rs(p.price)+'</strong> to earn a '+pc(parseFloat($('m2').value))+' margin.'});})();</script>"""
    write("profit-margin-calculator", body, MARGIN_FAQ, js)

def related(slug):
    same = [t for t in TOOLS if CAT[t[0]] == CAT[slug] and t[0] != slug]
    other = [t for t in TOOLS if CAT[t[0]] != CAT[slug] and t[0] in FEATURED]
    pick = (same + other)[:3]
    return '<h2>More tools</h2><ul class="kx-related">%s</ul><p><a href="/tools/">All tools</a></p>' % "".join('<li><a href="/tools/%s/">%s</a>: %s</li>' % (t[0], html.escape(t[1]), html.escape(t[2])) for t in pick)

CATNAME = {c[0]: c[1] for c in CATEGORIES}

HREF = lambda s: "/futures-ai/" if s == "futures-ai" else "/tools/%s/" % s

def card(t):
    text = " ".join([t[1], t[2], CATNAME[CAT[t[0]]], KEYWORDS.get(t[0], "")]).lower()
    return ('<article class="post-card kx-tcard" data-cat="%s" data-text="%s"><div class="pc-body"><p class="kx-cat">%s</p><h2><a href="%s">%s</a></h2><p>%s</p><p class="pc-foot"><a class="more" href="%s">Open &rarr;</a></p></div></article>'
            % (CAT[t[0]], html.escape(text, quote=True), html.escape(CATNAME[CAT[t[0]]]), HREF(t[0]), html.escape(t[1]), html.escape(t[2]), HREF(t[0])))

def directory(cat=None):
    used = [c for c in CATEGORIES if any(CAT[t[0]] == c[0] for t in TOOLS + EXTRA)]
    chips = '<a href="/tools/" data-cat="all"%s>All tools</a>' % (' aria-current="true"' if cat is None else "") + "".join(
        '<a href="/tools/category/%s/" data-cat="%s"%s>%s</a>' % (c[0], c[0], ' aria-current="true"' if cat == c[0] else "", html.escape(c[1])) for c in used)
    shown = [t for t in TOOLS + EXTRA if cat is None or CAT[t[0]] == cat]
    title = "Tools for phone buyers, shops and everyday work" if cat is None else CATNAME[cat] + " tools"
    sub = "Free utilities that run in your browser. Files and numbers stay on your device, and nothing claims to be PTA or the government." if cat is None else dict((c[0], c[2]) for c in CATEGORIES)[cat]
    body = ('<div class="wrap tool kx-tool" data-tool="directory"><nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / %s</nav>'
            '<div class="blog-hero"><div class="kicker">Free tools</div><h1>%s</h1><p class="sub">%s</p></div>'
            '<div class="kx-dir-tools"><div><label for="q">Search tools</label><input type="text" id="q" placeholder="Try pdf, qr, tax, age..." autocomplete="off" aria-controls="grid"></div>'
            '<nav class="kx-chips" aria-label="Tool categories">%s</nav><p class="hint" id="count" role="status">%d tools</p></div>'
            '<div class="cards" id="grid"%s>%s</div><p id="none" class="notice" hidden>No tool matches that search. Try a shorter word, or choose All tools.</p>'
            '<h2>More from Knowlixa</h2><p>Need guidance on Android or mobile phones? See the <a href="/blog/">blog</a>. Running a shop? <a href="/apps/mobile-shop-manager/">Mobile Shop Manager</a> is a free Android app that tracks every phone by IMEI.</p></div>'
            ) % ("<a href=\"/tools/\">Tools</a> / " + html.escape(CATNAME[cat]) if cat else "Tools", html.escape(title), html.escape(sub), chips, len(shown), ' data-all="1"' if cat is None else '', "".join(card(t) for t in shown))
    return body

def index():
    ldx = json.dumps({"@context": "https://schema.org", "@type": "CollectionPage", "name": "Knowlixa Tools", "url": SITE + "/tools/", "hasPart": [{"@type": "WebApplication", "name": t[1], "url": "%s/tools/%s/" % (SITE, t[0])} for t in TOOLS]})
    head = '<link rel="stylesheet" href="/tools/tool.css">\n<script type="application/ld+json">%s</script>\n' % ldx
    scripts = '<script src="/tools/tool.js"></script><script src="/tools/js/directory.js"></script>\n'
    (D / "index.html").write_text(og(page("Free Online Tools: PDF, Image, QR, Calculators | Knowlixa", "Free browser tools: PDF merger and compressor, image tools, QR codes, calculators, Pakistan salary tax, IMEI checker. Search and filter. No sign-up.", SITE + "/tools/", directory(), "/tools/", head, scripts), "index", "Free online tools"))
    (D / "index.md").write_text("# Knowlixa tools\n\n" + "".join("- [%s](%s/tools/%s/): %s\n" % (t[1], SITE, t[0], t[2]) for t in TOOLS))
    for c in CATEGORIES:
        if not any(CAT[t[0]] == c[0] for t in TOOLS + EXTRA): continue
        d = D / "category" / c[0]; d.mkdir(parents=True, exist_ok=True)
        (d / "index.html").write_text(page("%s Tools: Free Online | Knowlixa" % html.escape(c[1]), c[2] + " Free, in your browser, no sign-up.", "%s/tools/category/%s/" % (SITE, c[0]), directory(c[0]), "/tools/", head, scripts))

# ---------- batch 1 tools ----------
def batch1():
    import tools_batch1 as B
    CSS = '<link rel="stylesheet" href="/tools/tool.css">\n'
    def emit(slug, inner, faq, libs, name, attr):
        body = B.wrap(crumbs(name), inner, faq_html(faq), related(slug), attr)
        write(slug, body, faq, '<script src="/tools/tool.js"></script>' + B.LIBS(*libs), None, CSS)
    emit("pdf-merger", B.pdf_merger(), B.PDF_MERGER_FAQ, ["pdf"], "PDF Merger", "pdf-merge")
    emit("pdf-compressor", B.pdf_compressor(), B.PDF_COMPRESSOR_FAQ, ["pdf"], "PDF Compressor", "pdf-compress")
    emit("image-to-pdf", B.image_to_pdf(), B.IMAGE_TO_PDF_FAQ, ["pdf"], "Image to PDF Converter", "image-pdf")
    emit("image-compressor", B.image_compressor(), B.IMAGE_COMPRESSOR_FAQ, ["image"], "Image Compressor", "image-compress")
    emit("image-resizer", B.image_resizer(), B.IMAGE_RESIZER_FAQ, ["image"], "Image Resizer", "image-resize")
    write_qr = B.qr_generator()
    body = B.wrap(crumbs("QR Code Generator"), write_qr, faq_html(B.QR_FAQ), related("qr-code-generator"), "qr")
    write("qr-code-generator", body, B.QR_FAQ, '<script src="/tools/tool.js"></script><script src="/tools/vendor/qrcode.min.js"></script>' + B.LIBS("qr"), None, CSS)
    emit("word-counter", B.word_counter(), B.WORD_FAQ, ["wordcount"], "Word and Character Counter", "wordcount")
    emit("age-calculator", B.age_calculator(), B.AGE_FAQ, ["age"], "Age Calculator", "age")
    emit("percentage-calculator", B.percentage_calculator(), B.PERCENT_FAQ, ["percentage"], "Percentage Calculator", "percentage")
    for slug in [m[0] for m in B2.META]:
        inner, faq = B2.build(slug)
        emit(slug, inner, faq, ["texttools"], T[slug][1], "txt-" + slug)
    for slug in [m[0] for m in B3.META]:
        inner, faq = B3.build_converter() if slug == "image-converter" else B3.build(slug)
        emit(slug, inner, faq, ["calc2"], T[slug][1], "calc2-" + slug)
    for slug in [m[0] for m in B4.META]:
        inner, faq = B4.build(slug)
        emit(slug, inner, faq, ["calc3"], T[slug][1], "calc3-" + slug)
    inner, _ = B.salary_tax()
    emit("pakistan-salary-tax-calculator", inner, B.SALARY_FAQ, ["tax-rules", "salary-tax"], "Pakistan Salary Tax Calculator", "salarytax")

if __name__ == "__main__":
    D.mkdir(exist_ok=True)
    imei(); tax(); margin(); batch1(); index()
    print("tools ok")
