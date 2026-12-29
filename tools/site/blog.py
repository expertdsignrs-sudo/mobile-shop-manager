"""Builds /blog/: index, reusable template and every article in articles.py, plus sitemap.xml entries.
Run from the repo root: python3 tools/site/blog.py"""
import html, json, pathlib, re, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import header, footer, OUT
from articles import ARTICLES, CATEGORIES
ARTICLES = [a for a in ARTICLES if a["lang"] == "en"]  # English only: Roman Urdu articles are not published
import math
CAT = {c[0]: c for c in CATEGORIES}

def minutes(a):
    txt = re.sub(r'<[^>]+>', ' ', a['intro'] + a['body'] + ''.join(q + ' ' + x for q, x in a['faq']))
    return max(1, math.ceil(len(txt.split()) / 200))

def hero(a):
    """Optional featured picture: put img/<slug>.webp (or .jpg/.png) in knowlixa-site and rebuild. Urdu articles reuse their English pair's picture."""
    for slug in (a["slug"], a.get("alt", "")):
        for ext in ("webp", "jpg", "png"):
            f = OUT / "img" / ("%s.%s" % (slug, ext))
            if slug and f.exists():
                try:
                    from PIL import Image
                    w, h = Image.open(f).size
                except Exception:
                    w, h = 1600, 900
                return "/img/%s.%s" % (slug, ext), w, h
    return None

def used_cats():
    return [c for c in CATEGORIES if any(a['category'] == c[0] for a in ARTICLES)]


BLOG = OUT / "blog"
SITE = "https://knowlixa.com"

def head(title, desc, canon, extra="", robots=""):
    return ('<!doctype html>\n<html lang="en">\n<head>\n<meta charset="utf-8">\n<meta name="viewport" content="width=device-width, initial-scale=1">\n'
            '<title>%s</title>\n<meta name="description" content="%s">\n<meta name="theme-color" content="#FBFAF6">\n<link rel="alternate" type="application/rss+xml" title="Knowlixa Blog" href="/blog/feed.xml">\n%s'
            '<link rel="canonical" href="%s">\n%s<link rel="stylesheet" href="/site.css">\n</head>\n<body>\n%s\n<main>\n') % (
            title, desc, robots, canon, extra, header("/blog/"))

TAIL = "\n</main>\n%s\n</body>\n</html>\n"

CTA = ('<div class="cta-band"><h2>Download Mobile Shop Manager</h2>'
       '<p>Free Android app for mobile shops: IMEI stock, udhaar ledger and profit reports. You need an approved account to sign in.</p>'
       '<div class="actions"><a class="btn main" href="/#download">Download for Android</a><a class="btn alt" href="/account/">Ask for an account</a></div><p><a href="/questions.html">Read the questions and answers about the app</a></p></div>')

TEMPLATE_BODY = """<article class="article" lang="{{LANG}}">
<nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / <a href="/blog/">Blog</a> / <a href="/blog/category/{{CAT_SLUG}}/">{{CAT_NAME}}</a></nav>
<h1>{{H1}}</h1>
<p class="post-meta">By <strong>Ghulam Fareed</strong>, Knowlixa &middot; <time datetime="{{DATE}}">{{DATE_HUMAN}}</time>{{UPDATED}} &middot; {{MINUTES}} min read</p>
<p class="intro">{{INTRO}}</p>
{{FIGURE}}
{{TOC}}
{{BODY}}
<h2>{{FAQ_TITLE}}</h2>
{{FAQ}}
<h2>Sources</h2>
<ol class="sources">{{SOURCES}}</ol>
<p class="fine">Prices, taxes and dates change often. Please check the official source to confirm before you act.</p>
{{LANGLINK}}
{{SHARE}}
{{RELATED}}
""" + CTA + """
<a class="back" href="/blog/">&larr; Back to Blog</a>
</article>"""

def template_page():
    t = head("{{TITLE}}", "{{DESC}}", "{{CANONICAL}}",
             '<meta property="og:type" content="article"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="{{TITLE}}">'
             '<meta property="og:description" content="{{DESC}}"><meta property="og:url" content="{{CANONICAL}}"><meta property="og:image" content="{{OG_IMAGE}}">\n'
             '<meta name="twitter:card" content="summary_large_image"><meta name="twitter:title" content="{{TITLE}}"><meta name="twitter:description" content="{{DESC}}"><meta name="twitter:image" content="{{OG_IMAGE}}">\n'
             '{{HREFLANG}}<script type="application/ld+json">{{ARTICLE_JSONLD}}</script>\n<script type="application/ld+json">{{FAQ_JSONLD}}</script>\n<script type="application/ld+json">{{BREADCRUMB_JSONLD}}</script>\n',
             '<meta name="robots" content="noindex">\n')
    return t + TEMPLATE_BODY + TAIL % footer()

def fill(t, d):
    for k, v in d.items():
        t = t.replace("{{%s}}" % k, v)
    left = re.findall(r"\{\{[A-Z_]+\}\}", t)
    assert not left, left
    return t

def with_toc(body):
    """Adds ids to h2 headings and returns (body, toc html). The contents list appears when there are 3 or more headings."""
    heads = []
    def sub(m):
        t = re.sub(r"<[^>]+>", "", m.group(1)).strip()
        i = re.sub(r"[^a-z0-9]+", "-", html.unescape(t).lower()).strip("-")[:50] or "section"
        base, n = i, 2
        while any(h[0] == i for h in heads):
            i = "%s-%d" % (base, n); n += 1
        heads.append((i, t))
        return '<h2 id="%s">%s</h2>' % (i, m.group(1))
    body = re.sub(r"<h2>(.*?)</h2>", sub, body, flags=re.S)
    toc = ""
    if len(heads) >= 3:
        toc = '<nav class="toc" aria-label="Contents"><strong>In this article</strong><ol>%s</ol></nav>' % "".join('<li><a href="#%s">%s</a></li>' % (i, t) for i, t in heads)
    return body, toc

def article_page(a):
    url = "%s/blog/%s.html" % (SITE, a["slug"])
    assert len(a["title"]) <= 60, len(a["title"])
    assert len(a["desc"]) <= 155, len(a["desc"])
    mk = a["main_keyword"].lower()
    assert mk in a["title"].lower() and mk in re.sub("<[^>]+>", "", a["intro"]).lower() and mk.replace(" ", "-") .split("-")[0] in a["slug"]
    faq = "".join('<details class="q"><summary>%s</summary><p>%s</p></details>' % (html.escape(q), html.escape(ans)) for q, ans in a["faq"])
    src = "".join('<li><a href="%s" rel="noopener">%s</a></li>' % (u, html.escape(n)) for n, u in a["sources"])
    fig = ('<figure><div class="phone"><img src="%s" alt="%s" width="360" height="612" loading="lazy"></div>'
           '<figcaption>%s</figcaption></figure>') % (a["img"], html.escape(a["img_alt"], quote=True), html.escape(a["img_alt"]))
    hr = hero(a)
    if hr:
        fig = ('<figure class="hero"><img src="%s" alt="%s" width="%d" height="%d" fetchpriority="high"></figure>' % (hr[0], html.escape(a.get("hero_alt", a["title"]), quote=True), hr[1], hr[2])) + fig
    art = {"@context": "https://schema.org", "@type": "Article", "headline": a["title"], "description": a["desc"],
           "datePublished": a["date"], "dateModified": a.get("updated", a["date"]), "articleSection": CAT[a["category"]][1], "wordCount": len(re.sub(r"<[^>]+>", " ", a["intro"] + a["body"]).split()), "inLanguage": a["lang"], "mainEntityOfPage": url,
           "image": SITE + (hr[0] if hr else a["img"]), "keywords": ", ".join(a["keywords"]),
           "author": {"@type": "Person", "name": "Ghulam Fareed"},
           "publisher": {"@type": "Organization", "name": "Knowlixa", "url": SITE + "/"}}
    fq = {"@context": "https://schema.org", "@type": "FAQPage",
          "mainEntity": [{"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": ans}} for q, ans in a["faq"]]}
    by = {x["slug"]: x for x in ARTICLES}
    alt = by.get(a.get("alt", ""))
    hl = '<link rel="alternate" hreflang="%s" href="%s">\n' % (a["lang"], url)
    ll = ""
    if alt:
        hl += '<link rel="alternate" hreflang="%s" href="%s/blog/%s.html">\n' % (alt["lang"], SITE, alt["slug"])
        ll = '<p class="fine"><a href="/blog/%s.html" hreflang="%s" lang="%s">%s</a></p>' % (alt["slug"], alt["lang"], alt["lang"], "Read this article in Roman Urdu" if alt["lang"] != "en" else "Read this article in English")
    en = a["lang"] == "en"
    info = ""
    if a.get("infographic"):
        g = a["infographic"]
        info = '<figure class="info"><img src="%s" width="%d" height="%d" alt="%s" loading="lazy"><figcaption>%s</figcaption></figure>' % (g["src"], g["w"], g["h"], html.escape(g["alt"], quote=True), html.escape(g["caption"]))
    import urllib.parse as up
    q = up.quote(url, safe="")
    t = up.quote(a["title"] + " " + url, safe="")
    share = ('<div class="share"><strong>%s</strong> <a href="https://wa.me/?text=%s" rel="noopener">WhatsApp</a> <a href="https://www.facebook.com/sharer/sharer.php?u=%s" rel="noopener">Facebook</a> '
             '<a href="https://www.linkedin.com/sharing/share-offsite/?url=%s" rel="noopener">LinkedIn</a> <a href="https://twitter.com/intent/tweet?url=%s&amp;text=%s" rel="noopener">X</a></div>') % (
             "Share this article:" if en else "Share:", t, q, q, q, up.quote(a["title"], safe=""))
    others = [x for x in ARTICLES if x["slug"] != a["slug"] and x["lang"] == a["lang"]]
    others.sort(key=lambda x: x["category"] != a["category"])
    others = others[:3]
    rel = ""
    if others:
        rel = '<h2>%s</h2><ul>%s</ul>' % ("Read next" if en else "Aur parhein", "".join('<li><a href="/blog/%s.html">%s</a></li>' % (x["slug"], html.escape(x["title"])) for x in others))
    bc = {"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
        {"@type": "ListItem", "position": 1, "name": "Home", "item": SITE + "/"},
        {"@type": "ListItem", "position": 2, "name": "Blog", "item": SITE + "/blog/"},
        {"@type": "ListItem", "position": 3, "name": CAT[a["category"]][1], "item": "%s/blog/category/%s/" % (SITE, a["category"])},
        {"@type": "ListItem", "position": 4, "name": a["title"], "item": url}]}
    return fill(template_page(), {
        "LANG": a["lang"], "SHARE": share, "RELATED": rel, "BREADCRUMB_JSONLD": json.dumps(bc, ensure_ascii=False), "FAQ_TITLE": "Frequently asked questions" if en else "Aksar pooche jane wale sawal", "HREFLANG": hl, "LANGLINK": ll,
        "TITLE": html.escape(a["title"]), "DESC": html.escape(a["desc"], quote=True), "CANONICAL": url, "OG_IMAGE": SITE + (hr[0] if hr else a["img"]),
        "ARTICLE_JSONLD": json.dumps(art, ensure_ascii=False).replace("</", "<\\/"), "FAQ_JSONLD": json.dumps(fq, ensure_ascii=False).replace("</", "<\\/"),
        "DATE": a["date"], "DATE_HUMAN": a["date_human"], "CAT_SLUG": a["category"], "CAT_NAME": CAT[a["category"]][1], "MINUTES": str(minutes(a)),
        "UPDATED": (' &middot; Updated <time datetime="%s">%s</time>' % (a["updated"], a["updated_human"])) if a.get("updated") else "", "H1": html.escape(a["h1"]), "INTRO": a["intro"],
        "FIGURE": fig + info, "BODY": with_toc(a["body"])[0], "TOC": with_toc(a["body"])[1], "FAQ": faq, "SOURCES": src,
    }).replace('<meta name="robots" content="noindex">\n', "")

def card(a):
    return ('<article class="post-card"><a class="thumb" href="/blog/%s.html" tabindex="-1" aria-hidden="true"><img src="%s" alt="" width="400" height="225" loading="lazy"></a>'
            '<div class="pc-body"><p class="pc-meta"><a href="/blog/category/%s/">%s</a> <span class="lang">%s</span></p>'
            '<h2><a href="/blog/%s.html">%s</a></h2><p>%s</p>'
            '<p class="pc-foot"><time datetime="%s">%s</time> &middot; %d min read &middot; <a class="more" href="/blog/%s.html">Read more &rarr;</a></p></div></article>') % (
            a["slug"], (hero(a) or (a["img"],))[0], a["category"], CAT[a["category"]][1], "English" if a["lang"] == "en" else "Roman Urdu",
            a["slug"], html.escape(a["title"]), html.escape(a["card"]), a["date"], a["date_human"], minutes(a), a["slug"])

def chips(current=""):
    return '<nav class="chips" aria-label="Categories"><a href="/blog/"%s>All</a>%s</nav>' % (
        ' aria-current="page"' if not current else "",
        "".join('<a href="/blog/category/%s/"%s>%s</a>' % (c[0], ' aria-current="page"' if c[0] == current else "", c[1]) for c in used_cats()))

def category_page(c):
    items = [a for a in ARTICLES if a["category"] == c[0]]
    title = "%s | Knowlixa Blog" % c[1]
    assert len(title) <= 60
    url = "%s/blog/category/%s/" % (SITE, c[0])
    bc = {"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
        {"@type": "ListItem", "position": 1, "name": "Home", "item": SITE + "/"},
        {"@type": "ListItem", "position": 2, "name": "Blog", "item": SITE + "/blog/"},
        {"@type": "ListItem", "position": 3, "name": c[1], "item": url}]}
    h = head(title, html.escape(c[2], quote=True), url, '<script type="application/ld+json">%s</script>\n' % json.dumps(bc))
    body = ('<div class="wrap"><nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / <a href="/blog/">Blog</a> / %s</nav>'
            '<div class="blog-hero"><div class="kicker">Category</div><h1>%s</h1><p class="sub">%s</p></div>%s<div class="cards">%s</div></div>') % (
            html.escape(c[1]), html.escape(c[1]), html.escape(c[2]), chips(c[0]), "".join(card(a) for a in items))
    return h + body + TAIL % footer()

def search_index():
    import tools as T
    items = [{"t": a["title"], "u": "/blog/%s.html" % a["slug"], "d": a["card"], "c": CAT[a["category"]][1], "k": " ".join(a["keywords"]), "y": "Article" + ("" if a["lang"] == "en" else " (Roman Urdu)")} for a in ARTICLES]
    items += [{"t": t[1], "u": "/tools/%s/" % t[0], "d": t[2], "c": "Tools", "k": "", "y": "Tool"} for t in T.TOOLS]
    (BLOG / "search.json").write_text(json.dumps(items, ensure_ascii=False, separators=(",", ":")))

SEARCH_BOX = ('<form class="searchbar" role="search" action="/blog/" method="get"><label class="sr" for="q">Search articles and tools</label>'
              '<input id="q" name="q" type="search" placeholder="Search PTA, IMEI, prices, guides&hellip;" autocomplete="off"><button class="btn main" type="submit">Search</button></form>'
              '<section id="results" aria-live="polite" hidden></section>')
SEARCH_JS = '''<script>
(function(){var q=new URLSearchParams(location.search).get('q');var box=document.getElementById('q'),out=document.getElementById('results'),cards=document.querySelector('.cards');
if(!q||!box||!out)return;box.value=q;var terms=q.toLowerCase().split(/\\s+/).filter(Boolean);
fetch('/blog/search.json').then(function(r){return r.json()}).then(function(all){
var hits=all.map(function(x){var h=(x.t+' '+x.d+' '+x.c+' '+x.k).toLowerCase(),t=x.t.toLowerCase(),sc=0;
for(var i=0;i<terms.length;i++){if(h.indexOf(terms[i])<0)return null;sc+=t.indexOf(terms[i])>=0?3:1}return{x:x,s:sc}}).filter(Boolean).sort(function(a,b){return b.s-a.s});
function esc(s){return s.replace(/[&<>"]/g,function(c){return{'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]})}
out.hidden=false;if(cards)cards.hidden=true;
out.innerHTML='<h2>'+hits.length+(hits.length==1?' result':' results')+' for &ldquo;'+esc(q)+'&rdquo;</h2>'+(hits.length?'<ul class="results">'+hits.map(function(h){return '<li><a href="'+h.x.u+'">'+esc(h.x.t)+'</a><span class="rtype">'+esc(h.x.y)+' &middot; '+esc(h.x.c)+'</span><p>'+esc(h.x.d)+'</p></li>'}).join('')+'</ul>':'<p>Nothing found. Try a shorter word, or <a href="/blog/">browse all articles</a>.</p>');
}).catch(function(){out.hidden=false;out.innerHTML='<p>Search is not available right now. <a href="/blog/">Browse all articles</a>.</p>'})})();
</script>'''

def index_page():
    cards = "".join(card(a) for a in ARTICLES)
    title = "Blog | Mobile Shop Manager by Knowlixa"
    desc = "Practical articles for mobile shop owners in Pakistan: PTA and IMEI, udhaar, stock and profit. By the team behind Mobile Shop Manager."
    ld = json.dumps({"@context": "https://schema.org", "@type": "Blog", "name": title, "url": SITE + "/blog/", "inLanguage": "en",
                     "publisher": {"@type": "Organization", "name": "Knowlixa", "url": SITE + "/"}}, ensure_ascii=False)
    h = head(title, desc, SITE + "/blog/",
             '<meta property="og:type" content="website"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="%s">'
             '<meta property="og:description" content="%s"><meta property="og:url" content="%s/blog/">\n<script type="application/ld+json">%s</script>\n' % (title, desc, SITE, ld))
    body = ('<div class="wrap"><div class="blog-hero"><div class="kicker">Blog</div><h1>For mobile shop owners</h1>'
            '<p class="sub">Short, practical articles on PTA and IMEI, udhaar, stock and profit, written for shops in Pakistan.</p></div>'
            '%s%s<div class="cards">%s</div></div>') % (SEARCH_BOX, chips(), cards)
    return h + body + SEARCH_JS + TAIL % footer()

FAQ_QA = [
 ("What is Mobile Shop Manager?", "Mobile Shop Manager is a free Android app by Knowlixa for mobile phone shops. It tracks every phone by IMEI from purchase to sale and keeps customer and supplier ledgers, expenses, cash and bank balances, partner profit, reports and invoices in one place."),
 ("Which app can track phones by IMEI and keep credit (udhaar) ledgers for a mobile shop?", "Mobile Shop Manager does both. Each phone is its own stock record with its cost and selling price, and customer and supplier ledgers are built from real payments. It is one option for a small shop; there are other tools, so compare features against what your shop needs."),
 ("Is Mobile Shop Manager free?", "Yes, the app is free to download and use. You need an account that we approve by hand before you can sign in."),
 ("Where is my shop data stored?", "On your own phone. The app uses the internet only to sign in to your account, to keep that sign-in valid and to check for new versions. No shop records are sent."),
 ("Is there a video that shows how to use the app?", "Yes. A complete Urdu video tutorial is on the Mobile Shop Manager page and on YouTube. It covers stock and IMEI, sales, installments, ledgers, expenses, reports and backup."),
 ("Is it on the Google Play Store?", "Not yet. For now it is downloaded from knowlixa.com."),
 ("Does it work on iPhone?", "No. It is built for Android 7.0 or newer."),
 ("Does the app check PTA or FBR tax status?", "No. It records your phones and sales. Check PTA registration and tax status on the official PTA and FBR websites."),
 ("How do I get an account?", "Create one at knowlixa.com/account. We approve accounts by hand, then you can sign in to the app."),
 ("How do I know the download is genuine?", "Each release shows a SHA-256 checksum. The app checks it before installing an update, and Android only accepts an update signed with the same key as the installed app."),
 ("What happens if I change phones?", "Make a backup from Settings and restore it on the new phone. You can protect the backup with a password."),
 ("Who makes Mobile Shop Manager?", "Knowlixa, founded by Ghulam Fareed, in Arifwala, Pakistan. Contact details are on the contact page."),
]

def faq_page():
    title = "Mobile Shop Manager: Questions and Answers"
    desc = "Plain answers about Mobile Shop Manager, the free Android app for phone shops: IMEI stock, udhaar ledger, data storage, accounts and limits."
    url = SITE + "/questions.html"
    ld = json.dumps({"@context": "https://schema.org", "@type": "FAQPage", "url": url, "mainEntity": [
        {"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in FAQ_QA]}, ensure_ascii=False)
    h = head(title, desc, url, '<meta property="og:type" content="website"><meta property="og:title" content="%s"><meta property="og:description" content="%s"><meta property="og:url" content="%s">\n<script type="application/ld+json">%s</script>\n' % (title, desc, url, ld)).replace(header("/blog/"), header(""))
    body = '<article class="article"><h1>%s</h1><p class="intro">Short, honest answers about the app, including what it does not do.</p>%s%s<a class="back" href="/blog/">Read the blog &rarr;</a></article>' % (
        title, "".join("<h2>%s</h2><p>%s</p>" % (html.escape(q), html.escape(a)) for q, a in FAQ_QA), CTA)
    (OUT / "questions.html").write_text(h + body + TAIL % footer())
    md = "# %s\n\n" % title + "".join("## %s\n\n%s\n\n" % (q, a) for q, a in FAQ_QA)
    (OUT / "questions.md").write_text(md)

def to_md(a):
    t = a["body"]
    t = re.sub(r"<h2>(.*?)</h2>", r"\n## \1\n", t, flags=re.S)
    t = re.sub(r"<h3>(.*?)</h3>", r"\n### \1\n", t, flags=re.S)
    t = re.sub(r"<li>(.*?)</li>", r"- \1", t, flags=re.S)
    t = re.sub(r'<a href="(/[^"]*)">(.*?)</a>', lambda m: "[%s](%s%s)" % (m.group(2), SITE, m.group(1)), t)
    t = re.sub(r"</p>|</ul>|</ol>|</div>", "\n", t)
    t = re.sub(r"<[^>]+>", "", t)
    t = html.unescape(t)
    t = re.sub(r"\n{3,}", "\n\n", t).strip()
    intro = html.unescape(re.sub(r"<[^>]+>", "", a["intro"]))
    faq = "".join("\n### %s\n\n%s\n" % (q, ans) for q, ans in a["faq"])
    src = "".join("- [%s](%s)\n" % (n, u) for n, u in a["sources"])
    return "# %s\n\nPublished %s by Knowlixa.\n\n%s\n\n%s\n\n## Frequently asked questions\n%s\n## Sources\n\n%s" % (a["h1"], a["date_human"], intro, t, faq, src)

def feed():
    from email.utils import format_datetime
    import datetime
    items = "".join("<item><title>%s</title><link>%s/blog/%s.html</link><guid>%s/blog/%s.html</guid><pubDate>%s</pubDate><description>%s</description></item>" % (
        html.escape(a["title"]), SITE, a["slug"], SITE, a["slug"],
        format_datetime(datetime.datetime.fromisoformat(a["date"]).replace(hour=9, tzinfo=datetime.timezone.utc)), html.escape(a["card"])) for a in ARTICLES if a["lang"] == "en")
    (BLOG / "feed.xml").write_text('<?xml version="1.0" encoding="UTF-8"?>\n<rss version="2.0"><channel><title>Knowlixa Blog</title><link>%s/blog/</link><description>Practical articles for mobile shop owners.</description><language>en</language>%s</channel></rss>\n' % (SITE, items))

NEW4 = {"whatsapp-link-generator", "password-generator", "zakat-calculator", "unit-converter", "color-converter"}
def sitemap():
    p = OUT / "sitemap.xml"
    s = p.read_text()
    s = re.sub(r"\s*<url>\s*<loc>https://knowlixa\.com/(?:apps/[^<]*|blog/[^<]*|tools/[^<]*|sell/|phones/[^<]*|questions\.html)</loc>.*?</url>", "", s, flags=re.S)
    import tools as T
    urls = [("/apps/", "2026-12-19", "0.8"), ("/apps/mobile-shop-manager/", "2026-12-19", "0.9"), ("/tools/", "2026-12-17", "0.8"), ("/tools/imei-checker/", "2026-12-17", "0.8"), ("/tools/pta-tax-guide/", "2026-12-17", "0.8"), ("/tools/profit-margin-calculator/", "2026-12-17", "0.7"), ] + [("/tools/%s/" % t[0], "2026-12-24" if t[0] in NEW4 else "2026-12-19", "0.8") for t in T.TOOLS if t[0] not in ("imei-checker", "pta-tax-guide", "profit-margin-calculator")] + [("/tools/category/%s/" % c[0], "2026-12-19", "0.6") for c in T.CATEGORIES if c[0] != "finance"] + [("/sell/", "2026-12-15", "0.8"), ("/phones/", "2026-12-18", "0.8"), ("/phones/browse/", "2026-12-18", "0.8"), ("/questions.html", max(a["date"] for a in ARTICLES), "0.8"), ("/blog/", max(a["date"] for a in ARTICLES), "0.7")] + [("/blog/category/%s/" % c[0], max(a.get("updated", a["date"]) for a in ARTICLES if a["category"] == c[0]), "0.6") for c in used_cats()] + [("/blog/%s.html" % a["slug"], a.get("updated", a["date"]), "0.7") for a in ARTICLES]
    add = "".join("\n  <url>\n    <loc>%s%s</loc>\n    <lastmod>%s</lastmod>\n    <priority>%s</priority>\n  </url>" % (SITE, u, d, pr) for u, d, pr in urls)
    p.write_text(s.replace("</urlset>", add.lstrip("\n").join(["  ", "\n</urlset>"]) if False else add + "\n</urlset>"))

if __name__ == "__main__":
    BLOG.mkdir(exist_ok=True)
    (OUT / "index.html").write_text(__import__("build").home())
    (BLOG / "index.html").write_text(index_page())
    (BLOG / "article-template.html").write_text(template_page())
    for a in ARTICLES:
        (BLOG / (a["slug"] + ".html")).write_text(article_page(a))
        if a["lang"] == "en":
            (BLOG / (a["slug"] + ".md")).write_text(to_md(a))
    for c in used_cats():
        d = BLOG / "category" / c[0]
        d.mkdir(parents=True, exist_ok=True)
        (d / "index.html").write_text(category_page(c))
    faq_page()
    feed()
    search_index()
    sitemap()
    print("ok", len(ARTICLES), "article(s)")
