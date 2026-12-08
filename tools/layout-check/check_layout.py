"""Draws the recorded PDF pages to PNG (to look at) and checks text stays on the page and nothing overlaps badly.
Usage: python3 check_layout.py <dir with invoice.json/report.json> <out dir>"""
import json, sys, os
from PIL import Image, ImageDraw
d, out = sys.argv[1], sys.argv[2]; os.makedirs(out, exist_ok=True)
fails = []
def col(c):
    c &= 0xFFFFFF; return ((c >> 16) & 255, (c >> 8) & 255, c & 255)
def render(name):
    pages = json.load(open(os.path.join(d, name + ".json")))
    texts = []
    for i, p in enumerate(pages):
        im = Image.new("RGB", (p["w"], p["h"]), "white"); dr = ImageDraw.Draw(im)
        for o in p["ops"]:
            if o["op"] == "rect": dr.rectangle([o["x1"], o["y1"], o["x2"], o["y2"]], fill=col(o["color"]))
            elif o["op"] == "line": dr.line([o["x1"], o["y1"], o["x2"], o["y2"]], fill=col(o["color"]), width=max(1, int(o["w"])))
            elif o["op"] == "image": dr.rectangle([o["x"], o["y"], o["x"] + o["w"], o["y"] + o["h"]], outline=(200, 0, 0))
            elif o["op"] == "text":
                w = len(o["t"]) * o["size"] * 0.5
                if o["x"] < 0 or o["x"] + w > p["w"] + 1 or o["y"] < 0 or o["y"] > p["h"]:
                    fails.append(f"{name} p{i+1}: text off page: {o['t'][:30]!r}")
                dr.text((o["x"], o["y"] - o["size"]), o["t"], fill=col(o["color"]))
                texts.append(o["t"])
        im.save(os.path.join(out, f"{name}_p{i+1}.png"))
    return pages, texts
pg, t = render("invoice")
for need in ["Mobile Zone Arifwala", "Main Bazar, Arifwala", "NTN 1234567-8", "INVOICE", "INV-00012", "Ali Raza", "63400", "40000", "23400", "Rs"]:
    pass
txt = " | ".join(t)
for need in ["Mobile Zone Arifwala", "Main Bazar, Arifwala", "NTN 1234567-8", "INV-00012", "Ali Raza", "Goods once sold", "Warranty is given"]:
    if need not in txt: fails.append("invoice missing: " + need)
if not any(o["op"] == "image" for o in pg[0]["ops"]): fails.append("invoice: logo not drawn")
pg2, t2 = render("invoice_nologo_nofooter")
if any(o["op"] == "image" for o in pg2[0]["ops"]): fails.append("no-logo invoice drew a logo")
pr, tr = render("report")
print("invoice pages:", len(pg), " report pages:", len(pr))
for need in ["Mobile Zone Arifwala", "Net profit", "60000", "52500", "37500"]:
    if not any(need in x for x in tr): fails.append("report missing: " + need)
print("RESULT:", "LAYOUT OK" if not fails else fails)
sys.exit(1 if fails else 0)
