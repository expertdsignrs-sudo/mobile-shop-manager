"""Draws the blog and sell-page infographics as small SVG files in knowlixa-site/img/. Run: python3 tools/site/infographics.py
Palette follows the site: light paper, navy ink, gold for the single accent."""
import html, pathlib
OUT = pathlib.Path(__file__).resolve().parents[2] / "knowlixa-site" / "img"
INK, INK2, PAPER, TINT, LINE, GOLD = "#0B1F3A", "#34475F", "#FBFAF6", "#F3EFE3", "#E2DCC9", "#C99A2E"
FONT = "system-ui,-apple-system,'Segoe UI',Roboto,Arial,sans-serif"

def t(x, y, s, size=26, weight=400, fill=INK, anchor="start"):
    return '<text x="%s" y="%s" font-size="%s" font-weight="%s" fill="%s" text-anchor="%s">%s</text>' % (x, y, size, weight, fill, anchor, html.escape(s))

def svg(w, h, title, desc, body):
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d" width="%d" height="%d" role="img" aria-labelledby="t d" font-family="%s">'
            '<title id="t">%s</title><desc id="d">%s</desc><rect width="%d" height="%d" rx="24" fill="%s"/>%s</svg>\n') % (
            w, h, w, h, FONT, html.escape(title), html.escape(desc), w, h, PAPER, body)

def steps(title, desc, heading, items, w=1000):
    n = len(items)
    cw = (w - 80 - (n - 1) * 24) / n
    h = 340 if n <= 3 else 380
    b = t(40, 64, heading, 32, 700)
    b += '<rect x="40" y="82" width="64" height="5" rx="2.5" fill="%s"/>' % GOLD
    for i, (head, lines) in enumerate(items):
        x = 40 + i * (cw + 24)
        b += '<rect x="%.1f" y="120" width="%.1f" height="%d" rx="18" fill="%s" stroke="%s"/>' % (x, cw, h - 160, TINT, LINE)
        b += '<circle cx="%.1f" cy="164" r="22" fill="%s"/>' % (x + 36, INK) + t("%.1f" % (x + 36), 173, str(i + 1), 24, 700, "#fff", "middle")
        b += t("%.1f" % (x + 24), 226, head, 24, 700)
        for j, ln in enumerate(lines):
            b += t("%.1f" % (x + 24), 262 + j * 28, ln, 20, 400, INK2)
    return svg(w, h, title, desc, b)

def write(name, content):
    (OUT / name).write_text(content)

write("pta-roles.svg", steps("Who does what with phone tax in Pakistan", "The FBR charges and collects phone tax. PTA registers phones through DIRBS. The IMEI links the two.", "Who does what", [
    ("IMEI", ["The phone's identity.", "Dial *#06# to see it."]),
    ("PTA (DIRBS)", ["Registers the phone", "and checks the category."]),
    ("FBR", ["Charges and collects", "the tax, set by IMEI."]),
], 1000))

write("pricing-routine.svg", steps("A simple pricing routine for a phone shop", "Five steps: record the full cost, set a minimum margin, reprice when cost changes, watch slow stock, check IMEI and tax.", "Price and stock without guessing", [
    ("Full cost", ["Price paid, plus tax,", "shipping, repairs."]),
    ("Margin", ["Cost + profit you need.", "Set a minimum."]),
    ("Reprice", ["Cost went up?", "Update the price."]),
    ("Slow stock", ["Decide how long to", "wait, then lower it."]),
    ("Check", ["IMEI and tax status", "on the official site."]),
], 1400))

write("listing-checklist.svg", steps("Checklist before you post a phone ad", "Check specs, remove invented features, confirm the price, use real photos and confirm PTA status.", "Before you post", [
    ("Check specs", ["Every number matches", "the phone in your hand."]),
    ("Remove extras", ["Delete any feature", "you did not tell the AI."]),
    ("Real photos", ["Show this exact phone,", "not a catalogue image."]),
    ("PTA status", ["Confirm on the official", "source first."]),
], 1200))

def two_col(title, desc, heading, left, right, w=700):
    """Two stacked cards, so the text stays readable on a phone."""
    rows = max(len(left[1]), len(right[1]))
    ch = 90 + rows * 42
    h = 120 + 2 * ch + 24 + 30
    b = t(36, 62, heading, 32, 700) + '<rect x="36" y="80" width="64" height="5" rx="2.5" fill="%s"/>' % GOLD
    for k, (head, items, dark) in enumerate([left + (False,), right + (True,)]):
        y = 112 + k * (ch + 24)
        b += '<rect x="36" y="%d" width="%d" height="%d" rx="18" fill="%s" stroke="%s"/>' % (y, w - 72, ch, INK if dark else TINT, LINE)
        b += t(64, y + 52, head, 28, 700, GOLD if dark else INK)
        for j, ln in enumerate(items):
            b += '<circle cx="70" cy="%d" r="6" fill="%s"/>' % (y + 88 + j * 42 - 7, GOLD) + t(90, y + 88 + j * 42, ln, 22, 400, "#fff" if dark else INK2)
    return svg(w, h, title, desc, b)

write("ai-vs-records.svg", two_col("What AI can help with and what your records must hold", "AI can help with ads, customer replies, translation and wording of reminders. Stock, IMEI, balances, profit, PTA and tax status and customer details belong in your own records.", "AI writes. Your records decide.",
    ("Let AI help with", ["Phone ads and descriptions", "Replies to customer questions", "Translating and tidying messages", "Polite wording for reminders"]),
    ("Keep in your records", ["Stock and IMEI numbers", "Customer and supplier balances", "Cost, profit and cash", "PTA and tax: check the official source"])))
print("ok")
