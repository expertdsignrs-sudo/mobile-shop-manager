"""Makes one 1200x630 social-share image per tool (knowlixa-site/img/tools/<slug>.jpg) in the Knowlixa navy and gold. Run: python3 tools/site/og_images.py"""
import pathlib, sys, textwrap
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, str(pathlib.Path(__file__).parent))
ROOT = pathlib.Path(__file__).resolve().parents[2] / "knowlixa-site"
OUT = ROOT / "img" / "tools"
FD = "/usr/share/fonts/opentype/inter/"
def font(name, size): return ImageFont.truetype(FD + name, size)
NAVY, NAVY2, GOLD, WHITE, MUTED = (9, 17, 31), (27, 58, 107), (232, 185, 74), (255, 255, 255), (176, 190, 220)

def make(slug, title, desc, label):
    W, H = 1200, 630
    im = Image.new("RGB", (W, H), NAVY); px = im.load()
    for y in range(H):
        for x in range(0, W):
            t = min(1, max(0, (x * 0.55 + (H - y) * 0.9) / (W * 0.55 + H * 0.9)))
            px[x, y] = tuple(int(NAVY[i] + (NAVY2[i] - NAVY[i]) * t * 0.9) for i in range(3))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((70, 66, 134, 130), 16, fill=NAVY2, outline=GOLD, width=3); d.text((102, 99), "K", font=font("Inter-Bold.otf", 40), fill=GOLD, anchor="mm")
    d.text((152, 98), "Knowlixa", font=font("Inter-Bold.otf", 34), fill=WHITE, anchor="lm")
    tag = label.upper(); tf = font("Inter-SemiBold.otf", 24); tw = d.textlength(tag, font=tf) + 40
    d.rounded_rectangle((W - 70 - tw, 74, W - 70, 124), 25, outline=GOLD, width=2); d.text((W - 70 - tw / 2, 99), tag, font=tf, fill=GOLD, anchor="mm")
    size = 76; tfont = font("Inter-ExtraBold.otf", size)
    lines = textwrap.wrap(title, 22)
    while len(lines) > 3 or max(d.textlength(l, font=tfont) for l in lines) > W - 140:
        size -= 4; tfont = font("Inter-ExtraBold.otf", size); lines = textwrap.wrap(title, 24 if size < 66 else 22)
    y = 210
    for l in lines: d.text((70, y), l, font=tfont, fill=WHITE); y += int(size * 1.12)
    d.rectangle((70, y + 14, 190, y + 20), fill=GOLD)
    df = font("Inter-Medium.otf", 30); y += 50
    for l in textwrap.wrap(desc, 52)[:2]: d.text((70, y), l, font=df, fill=MUTED); y += 42
    d.text((70, H - 62), "knowlixa.com/tools  \u00b7  Free  \u00b7  Private  \u00b7  No sign-up", font=font("Inter-SemiBold.otf", 26), fill=GOLD, anchor="lm")
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT / (slug + ".jpg"), quality=88, optimize=True, progressive=True)

if __name__ == "__main__":
    import tools as T
    names = {c[0]: c[1] for c in T.CATEGORIES}
    for t in T.TOOLS: make(t[0], t[1], t[2].split(". ")[0].rstrip(".") + ".", names[T.CAT[t[0]]])
    make("index", "Free Online Tools", "PDF, image, QR, calculators and more. Free, private, in your browser.", "Tools")
    print("og images ok: %d" % (len(T.TOOLS) + 1))
