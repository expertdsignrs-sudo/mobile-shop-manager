"""Cache-busting: append ?v=<content hash> to every local .css/.js reference in the generated HTML.
Run LAST in the build chain (after build/shell/blog/tools/oldpages). Idempotent."""
import re, hashlib, pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2] / "knowlixa-site"
REF = re.compile(r'((?:href|src)=")(/[^"?#]+\.(?:css|js))(?:\?v=[0-9a-zA-Z]+)?(")')
cache = {}
def ver(p):
    if p not in cache:
        f = ROOT / p.lstrip("/")
        cache[p] = hashlib.sha256(f.read_bytes()).hexdigest()[:8] if f.is_file() else None
    return cache[p]
n = 0
for f in ROOT.rglob("*.html"):
    s = f.read_text(encoding="utf-8")
    def sub(m):
        v = ver(m.group(2))
        return m.group(0) if v is None else "%s%s?v=%s%s" % (m.group(1), m.group(2), v, m.group(3))
    t = REF.sub(sub, s)
    if t != s: f.write_text(t, encoding="utf-8"); n += 1
print("assetver: %d pages updated" % n)
