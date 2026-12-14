#!/usr/bin/env python3
"""Turns the raw demo screenshots into small WebP files for the website. Usage: images.py <folder with 1-home.png ...>"""
import sys, pathlib
from PIL import Image
src = pathlib.Path(sys.argv[1]); out = pathlib.Path(__file__).resolve().parents[2] / "knowlixa-site/img"; out.mkdir(exist_ok=True)
names = {"1-home": "home", "2-stock": "stock", "3-sales": "sales", "4-reports": "reports", "5-accounts": "accounts", "5b-ledger": "ledger", "5c-customers": "customers"}
for k, v in names.items():
    f = src / (k + ".png")
    if not f.exists(): continue
    im = Image.open(f).convert("RGB")
    im = im.crop((0, 84, im.width, im.height))          # drop the status bar (clock, battery)
    im = im.resize((360, round(im.height * 360 / im.width)), Image.LANCZOS)
    im.save(out / (v + ".webp"), "WEBP", quality=80, method=6)
    print(v, im.size, (out / (v + ".webp")).stat().st_size)
