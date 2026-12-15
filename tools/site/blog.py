"""Builds /blog/: index, reusable template and every article in articles.py, plus sitemap.xml entries.
Run from the repo root: python3 tools/site/blog.py"""
import html, json, pathlib, re, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import header, footer, OUT
from articles import ARTICLES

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
       '<div class="actions"><a class="btn main" href="/#download">Download for Android</a><a class="btn alt" href="/account/">Ask for an account</a></div></div>')

TEMPLATE_BODY = """<article class="article" lang="{{LANG}}">
<p class="post-meta"><a href="/blog/">Blog</a> &middot; <time datetime="{{DATE}}">{{DATE_HUMAN}}</time></p>
<h1>{{H1}}</h1>
<p class="intro">{{INTRO}}</p>
{{FIGURE}}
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
    art = {"@context": "https://schema.org", "@type": "Article", "headline": a["title"], "description": a["desc"],
           "datePublished": a["date"], "dateModified": a["date"], "inLanguage": a["lang"], "mainEntityOfPage": url,
           "image": SITE + a["img"], "keywords": ", ".join(a["keywords"]),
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
    import urllib.parse as up
    q = up.quote(url, safe="")
    t = up.quote(a["title"] + " " + url, safe="")
    share = ('<div class="share"><strong>%s</strong> <a href="https://wa.me/?text=%s" rel="noopener">WhatsApp</a> <a href="https://www.facebook.com/sharer/sharer.php?u=%s" rel="noopener">Facebook</a> '
             '<a href="https://www.linkedin.com/sharing/share-offsite/?url=%s" rel="noopener">LinkedIn</a> <a href="https://twitter.com/intent/tweet?url=%s&amp;text=%s" rel="noopener">X</a></div>') % (
             "Share this article:" if en else "Share:", t, q, q, q, up.quote(a["title"], safe=""))
    others = [x for x in ARTICLES if x["slug"] != a["slug"] and x["lang"] == a["lang"]]
    rel = ""
    if others:
        rel = '<h2>%s</h2><ul>%s</ul>' % ("Read next" if en else "Aur parhein", "".join('<li><a href="/blog/%s.html">%s</a></li>' % (x["slug"], html.escape(x["title"])) for x in others))
    bc = {"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
        {"@type": "ListItem", "position": 1, "name": "Home", "item": SITE + "/"},
        {"@type": "ListItem", "position": 2, "name": "Blog", "item": SITE + "/blog/"},
        {"@type": "ListItem", "position": 3, "name": a["title"], "item": url}]}
    return fill(template_page(), {
        "LANG": a["lang"], "SHARE": share, "RELATED": rel, "BREADCRUMB_JSONLD": json.dumps(bc, ensure_ascii=False), "FAQ_TITLE": "Frequently asked questions" if en else "Aksar pooche jane wale sawal", "HREFLANG": hl, "LANGLINK": ll,
        "TITLE": html.escape(a["title"]), "DESC": html.escape(a["desc"], quote=True), "CANONICAL": url, "OG_IMAGE": SITE + a["img"],
        "ARTICLE_JSONLD": json.dumps(art, ensure_ascii=False).replace("</", "<\\/"), "FAQ_JSONLD": json.dumps(fq, ensure_ascii=False).replace("</", "<\\/"),
        "DATE": a["date"], "DATE_HUMAN": a["date_human"], "H1": html.escape(a["h1"]), "INTRO": a["intro"],
        "FIGURE": fig, "BODY": a["body"], "FAQ": faq, "SOURCES": src,
    }).replace('<meta name="robots" content="noindex">\n', "")

def index_page():
    cards = "".join('<article class="post-card"><time datetime="%s">%s</time> <span class="lang">%s</span><h2><a href="/blog/%s.html">%s</a></h2><p>%s</p>'
                    '<a class="more" href="/blog/%s.html">Read more &rarr;</a></article>' % (
                    a["date"], a["date_human"], "English" if a["lang"]=="en" else "Roman Urdu", a["slug"], html.escape(a["title"]), html.escape(a["card"]), a["slug"]) for a in ARTICLES)
    title = "Blog | Mobile Shop Manager by Knowlixa"
    desc = "Practical articles for mobile shop owners in Pakistan: PTA and IMEI, udhaar, stock and profit. By the team behind Mobile Shop Manager."
    ld = json.dumps({"@context": "https://schema.org", "@type": "Blog", "name": title, "url": SITE + "/blog/", "inLanguage": "en",
                     "publisher": {"@type": "Organization", "name": "Knowlixa", "url": SITE + "/"}}, ensure_ascii=False)
    h = head(title, desc, SITE + "/blog/",
             '<meta property="og:type" content="website"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="%s">'
             '<meta property="og:description" content="%s"><meta property="og:url" content="%s/blog/">\n<script type="application/ld+json">%s</script>\n' % (title, desc, SITE, ld))
    body = ('<div class="wrap"><div class="blog-hero"><div class="kicker">Blog</div><h1>For mobile shop owners</h1>'
            '<p class="sub">Short, practical articles on PTA and IMEI, udhaar, stock and profit, written for shops in Pakistan. Articles come in English and in Roman Urdu.</p></div>'
            '<div class="cards">%s</div></div>') % cards
    return h + body + TAIL % footer()

def feed():
    from email.utils import format_datetime
    import datetime
    items = "".join("<item><title>%s</title><link>%s/blog/%s.html</link><guid>%s/blog/%s.html</guid><pubDate>%s</pubDate><description>%s</description></item>" % (
        html.escape(a["title"]), SITE, a["slug"], SITE, a["slug"],
        format_datetime(datetime.datetime.fromisoformat(a["date"]).replace(hour=9, tzinfo=datetime.timezone.utc)), html.escape(a["card"])) for a in ARTICLES if a["lang"] == "en")
    (BLOG / "feed.xml").write_text('<?xml version="1.0" encoding="UTF-8"?>\n<rss version="2.0"><channel><title>Knowlixa Blog</title><link>%s/blog/</link><description>Practical articles for mobile shop owners.</description><language>en</language>%s</channel></rss>\n' % (SITE, items))

def sitemap():
    p = OUT / "sitemap.xml"
    s = p.read_text()
    s = re.sub(r"\s*<url>\s*<loc>https://knowlixa\.com/blog/[^<]*</loc>.*?</url>", "", s, flags=re.S)
    urls = [("/blog/", max(a["date"] for a in ARTICLES), "0.7")] + [("/blog/%s.html" % a["slug"], a["date"], "0.7") for a in ARTICLES]
    add = "".join("\n  <url>\n    <loc>%s%s</loc>\n    <lastmod>%s</lastmod>\n    <priority>%s</priority>\n  </url>" % (SITE, u, d, pr) for u, d, pr in urls)
    p.write_text(s.replace("</urlset>", add.lstrip("\n").join(["  ", "\n</urlset>"]) if False else add + "\n</urlset>"))

if __name__ == "__main__":
    BLOG.mkdir(exist_ok=True)
    (OUT / "index.html").write_text(__import__("build").home())
    (BLOG / "index.html").write_text(index_page())
    (BLOG / "article-template.html").write_text(template_page())
    for a in ARTICLES:
        (BLOG / (a["slug"] + ".html")).write_text(article_page(a))
    feed()
    sitemap()
    print("ok", len(ARTICLES), "article(s)")
