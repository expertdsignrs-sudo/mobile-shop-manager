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
]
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

def write(slug, body, faq, extra_scripts="", extra=None):
    t = T[slug]
    url = "%s/tools/%s/" % (SITE, slug)
    desc = t[2]
    assert len(t[3]) <= 60, (slug, len(t[3]))
    assert len(desc) <= 155
    (D / slug).mkdir(parents=True, exist_ok=True)
    (D / slug / "index.html").write_text(page(t[3], html.escape(desc, quote=True), url, body, "/tools/%s/" % slug, ld(slug, t[1], desc, faq, extra), extra_scripts))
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
<h2>Shop owner?</h2><p>Mobile Shop Manager records every phone by IMEI from purchase to sale, so you can see what is in stock and what each phone earned. <a href="/#download">Download it free</a>. Related reading: <a href="/blog/pta-tax-imei-check-pakistan-phone-shops.html">PTA tax and IMEI checks for phone shops</a>.</p>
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
<h2>Track it automatically</h2><p>Mobile Shop Manager records each phone&rsquo;s cost and sale price and splits profit between partners for you. <a href="/#download">Download it free</a>. See also <a href="/blog/phone-shop-pricing-iphone-18-pro-pixel-11.html">how to price a new phone for your shop</a>.</p>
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

def index():
    cards = "".join('<article class="post-card"><div class="pc-body"><h2><a href="/tools/%s/">%s</a></h2><p>%s</p><p class="pc-foot"><a class="more" href="/tools/%s/">Open &rarr;</a></p></div></article>' % (t[0], html.escape(t[1]), html.escape(t[2]), t[0]) for t in TOOLS)
    body = ('<div class="wrap tool"><nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / Tools</nav><div class="blog-hero"><div class="kicker">Free tools</div><h1>Tools for phone buyers and shops</h1>'
            '<p class="sub">Small, honest utilities. They run in your browser, send nothing to us, and never claim to be PTA or the government.</p></div><div class="cards">%s</div>'
            '<h2>More from Knowlixa</h2><p>Need help with Android or mobile phones? See the <a href="/blog/">blog</a>. Running a shop? <a href="/#download">Mobile Shop Manager</a> is a free Android app that tracks every phone by IMEI.</p></div>') % cards
    ldx = json.dumps({"@context": "https://schema.org", "@type": "CollectionPage", "name": "Knowlixa Tools", "url": SITE + "/tools/", "hasPart": [{"@type": "WebApplication", "name": t[1], "url": "%s/tools/%s/" % (SITE, t[0])} for t in TOOLS]})
    (D / "index.html").write_text(page("Free Tools for Phone Buyers and Shops | Knowlixa", "Free browser tools: IMEI checker, PTA mobile tax guide and a phone profit calculator. No sign-up, nothing sent to our server.", SITE + "/tools/", body, "/tools/", '<script type="application/ld+json">%s</script>\n' % ldx))
    (D / "index.md").write_text("# Knowlixa tools\n\n" + "".join("- [%s](%s/tools/%s/): %s\n" % (t[1], SITE, t[0], t[2]) for t in TOOLS))

if __name__ == "__main__":
    D.mkdir(exist_ok=True)
    imei(); tax(); margin(); index()
    print("tools ok")
