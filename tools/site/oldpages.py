"""Puts the shared navigation on the older hand-written pages (about, contact, privacy). Idempotent. Run: python3 tools/site/oldpages.py"""
import pathlib, re, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import header, OUT
for name in ("about", "contact", "privacy"):
    f = OUT / (name + ".html")
    s = f.read_text()
    block = "<!--nv-->%s<!--/nv-->" % header("/%s.html" % name)
    if "<!--nv-->" in s:
        s = re.sub(r"<!--nv-->.*?<!--/nv-->", lambda m: block, s, flags=re.S)
    else:
        s = re.sub(r"<header>.*?</header>", "", s, count=1, flags=re.S)
        s = s.replace('<body>\n<div class="wrap">', "<body>\n%s\n<div class=\"wrap\">" % block, 1)
    assert "<!--nv-->" in s, name
    f.write_text(s)
print("ok")
