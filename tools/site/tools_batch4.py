"""Batch 4: WhatsApp link generator, password generator, zakat calculator, unit converter, colour converter. Script: knowlixa-site/tools/js/calc3.js"""
import html
from tools_batch3 import fld, fsel, row
E = html.escape

def chk(name, label, on=True):
    return '<label class="kx-chk"><input type="checkbox" data-f="%s"%s> %s</label>' % (name, " checked" if on else "", E(label))

META = [
 ("whatsapp-link-generator", "WhatsApp Link Generator", "Make a wa.me link that opens a WhatsApp chat with your number and a ready message. Copy it or turn it into a QR code. Nothing is sent to us.", "WhatsApp Link Generator: Click-to-Chat Link, Free",
  "utilities", "wa.me click to chat link message number business", "Create a click-to-chat link with a ready-typed message.", "app"),
 ("password-generator", "Password Generator", "Create strong random passwords with the length and characters you choose. Made on your device with the secure random generator. Never stored or sent.", "Password Generator: Strong Random Passwords, Free",
  "utilities", "random secure strong passcode symbols length", "Strong random passwords made on your own device.", "lock"),
 ("zakat-calculator", "Zakat Calculator", "Work out zakat on cash, gold, silver, business stock and money owed to you, minus debts. You enter today's gold and silver prices. Estimate only.", "Zakat Calculator: Cash, Gold, Silver and Business",
  "calculators", "zakat nisab gold silver wealth 2.5 percent business stock", "Zakat on cash, gold, silver and stock, with the nisab.", "percent"),
 ("unit-converter", "Unit Converter", "Convert length, weight, area, volume, temperature and data size. Includes tola, marla and kanal. Instant results, nothing leaves your browser.", "Unit Converter: Length, Weight, Area, Tola, Marla",
  "calculators", "convert metric feet inches tola marla kanal kg lb celsius fahrenheit mb gb", "Length, weight, area, volume, temperature and data.", "resize"),
 ("color-converter", "Colour Converter: HEX, RGB, HSL", "Convert a colour between HEX, RGB and HSL, pick one visually and check its contrast on white and black. Copy any format. Works in your browser.", "Color Converter: HEX, RGB, HSL and Contrast Check",
  "developer", "color colour hex rgb hsl picker css contrast wcag", "HEX, RGB and HSL, with a contrast check.", "img"),
]

CFG = {
 "whatsapp-link-generator": dict(mode="wa", kicker="Utility", sub="Share one link that opens a chat with you, with your message already typed.",
   fields=lambda: row(fld("cc", "Country code", "text", "92", "92", 'autocomplete="off"'), fld("number", "Phone number", "tel", "e.g. 0300 1234567", "")) +
     '<div style="margin-top:12px"><label for="f-msg">Message, optional</label><textarea id="f-msg" data-f="msg" rows="3" placeholder="Hello, I saw your phone listing on Knowlixa."></textarea></div>',
   steps=["Check the country code. Pakistan is 92.", "Type the phone number. A leading 0 is removed for you.", "Copy the link or press Open in WhatsApp to test it."],
   limits=["The link opens a chat. The other person still has to reply, and you can only message people who have WhatsApp.", "Start the number with + or 00 to enter a full international number. The country code box is then ignored.", "Anyone who sees the link can see the number inside it. Do not share a private number you want to keep hidden."],
   what="Builds a click-to-chat link in WhatsApp's own wa.me format.", who="Shops, sellers and freelancers who want customers to message them in one tap.", out="A wa.me link you can copy, post or turn into a QR code.",
   faq=[("What is a wa.me link?", "It is WhatsApp's official short link format. Opening https://wa.me/ followed by a full phone number starts a chat with that number. Adding ?text= and a message fills in the message."), ("Do I need to save the number first?", "No. The link opens a chat with a number that is not in your contacts."), ("Why is my link rejected or wrong?", "Use the full international number without a leading 0 after the country code. For example, 0300 1234567 in Pakistan becomes 92 300 1234567. This tool does that for you."), ("Can I make a QR code from it?", "Yes. Copy the link into the Knowlixa QR Code Generator and choose the link option to get a scannable code."), ("Is my number sent to Knowlixa?", "No. The link is built in your browser. Nothing you type is sent to us.")]),
 "password-generator": dict(mode="pw", kicker="Security tool", sub="A random password made on your own device, never stored and never sent.",
   fields=lambda: '<div><label for="f-len">Length: <span id="lenv">16</span></label><input type="range" id="f-len" data-f="len" min="8" max="64" value="16"></div><div class="kx-checks">' + chk("lower", "Lowercase a-z") + chk("upper", "Uppercase A-Z") + chk("digits", "Numbers 0-9") + chk("symbols", "Symbols !@#$") + chk("amb", "Skip look-alike characters (O 0 l 1 I)", False) + '</div>',
   steps=["Choose a length. Longer is stronger. 16 or more is a good start.", "Choose the types of characters the site allows.", "Copy the password into your password manager or the sign-up form."],
   limits=["Use a different password for every account, and a password manager to remember them.", "The strength label is an estimate of how random the password is. It cannot protect an account if the site itself is breached.", "If a site limits which symbols you can use, untick Symbols and make the password longer instead."],
   what="Generates random passwords using your browser's cryptographic random number generator.", who="Anyone creating an account, Wi-Fi or shop login.", out="A random password and a strength estimate.",
   faq=[("Is this password generator safe?", "The password is made on your device with the browser's secure random generator, crypto.getRandomValues. It is not sent to Knowlixa or saved anywhere."), ("How long should a password be?", "At least 12 characters for ordinary accounts, and 16 or more for email, banking and anything that can reset other accounts."), ("Are symbols necessary?", "Length matters more than symbols. A longer password with letters and numbers can be stronger than a short one with symbols."), ("Why skip look-alike characters?", "O and 0, or l, 1 and I, are easy to mix up when you have to type a password by hand. Skipping them makes it easier to read and slightly weaker."), ("Should I let the browser remember it?", "A dedicated password manager is safer. Whichever you use, do not keep passwords in a chat or a note on a shared device.")]),
 "zakat-calculator": dict(mode="zakat", kicker="Calculator", sub="Add what you own, take away what you owe, and see whether zakat is due and how much.",
   fields=lambda: fsel("basis", "Nisab based on", [("silver", "Silver (612.36 g)"), ("gold", "Gold (87.48 g)")], "silver") +
     row(fld("goldPrice", "Gold price per gram", ph="today's price", typ="text"), fld("silverPrice", "Silver price per gram", ph="today's price", typ="text")) +
     row(fld("cash", "Cash, bank balance", ph="0", typ="text"), fld("business", "Business stock, at sale value", ph="0", typ="text")) +
     row(fld("gold", "Gold you own (grams)", ph="0", typ="text"), fld("silver", "Silver you own (grams)", ph="0", typ="text")) +
     row(fld("receivable", "Money owed to you, expected back", ph="0", typ="text"), fld("debts", "Debts you owe now", ph="0", typ="text")),
   steps=["Enter today's price per gram of gold and silver. Look it up from a local bullion rate you trust.", "Enter your cash, gold, silver, business stock and money owed to you, then your debts.", "Read your net wealth, the nisab and the zakat due."],
   limits=["This is an estimate for guidance, not a religious ruling. Ask a qualified scholar about your own case.", "Scholars differ on whether to use the gold or the silver nisab. Silver gives a lower nisab and is commonly used for cash. Pick the one your scholar advises.", "Zakat is due only if you have held wealth at or above the nisab for a full lunar year. This tool does not track the year.", "Items such as the home you live in, your own car and everyday goods are normally not included. Jewellery and business goods have rules that can differ, so check them."],
   what="Adds up zakatable wealth, subtracts debts, compares it with the nisab and works out 2.5%.", who="Anyone working out their yearly zakat.", out="Net wealth, the nisab, and the zakat amount if it is due.",
   faq=[("What is the nisab?", "The nisab is the minimum wealth above which zakat applies. The classical figures are 87.48 grams of gold or 612.36 grams of silver. This tool values them at the prices you enter."), ("How much is zakat?", "2.5 percent of your net zakatable wealth, if it is at or above the nisab and you have held it for a lunar year."), ("Should I use the gold or the silver nisab?", "Scholars differ. Many advise silver because it lets more people give. Ask your scholar and choose accordingly."), ("Are debts deducted?", "This tool deducts debts that are due now. Some scholars differ on long-term loans, so check with a scholar."), ("Does Knowlixa store my figures?", "No. Everything stays in your browser and is not saved or sent anywhere.")]),
 "unit-converter": dict(mode="units", kicker="Calculator", sub="Convert length, weight, area, volume, temperature and data size, including local units like tola and marla.",
   fields=lambda: fsel("cat", "What are you converting?", [("length", "Length"), ("weight", "Weight"), ("area", "Area"), ("volume", "Volume"), ("temperature", "Temperature"), ("data", "Data size")], "length") +
     row(fld("val", "Value", "text", "e.g. 10", "1"), '<div><label for="f-from">From</label><select id="f-from" data-f="from"></select></div>') +
     '<div class="row2" style="margin-top:12px"><div><label for="f-to">To</label><select id="f-to" data-f="to"></select></div><div style="align-self:end"><button class="btn alt" id="swap" type="button">Swap units</button></div></div>',
   steps=["Choose the kind of unit, then the unit to convert from and to.", "Type the value. The answer updates as you type.", "Press Swap units to convert the other way."],
   limits=["One marla is taken as 272.25 square feet and one kanal as 20 marla. Some regions and housing schemes use a different marla, so check your local record.", "A tola is 11.6638 grams. Jewellers sometimes round it to 11.66 grams.", "Kilobyte, megabyte and gigabyte use 1,000. Kibibyte, mebibyte and gibibyte use 1,024. Phone storage is usually sold in the 1,000 form."],
   what="Converts between common units of measure.", who="Shoppers, property buyers, students and anyone comparing sizes.", out="The converted value.",
   faq=[("How many square feet are in a marla?", "This tool uses 272.25 square feet, which is 30.25 square yards. Some areas use other marla sizes, so confirm in your property papers."), ("How many marla are in a kanal?", "20 marla make one kanal, which is 5,445 square feet at 272.25 square feet per marla."), ("How many grams are in a tola?", "A tola is 11.6638038 grams."), ("Why does 1 GB show as less on my phone?", "Makers count 1 GB as 1,000,000,000 bytes. Some systems count in 1,024s, so they show a smaller number for the same storage."), ("Is it accurate?", "The factors are fixed standard values, so results are exact to the precision shown.")]),
 "color-converter": dict(mode="colour", kicker="Design tool", sub="Convert a colour between HEX, RGB and HSL, and see how readable text on it will be.",
   fields=lambda: '<div class="row2"><div><label for="f-in">Colour</label><input type="text" id="f-in" data-f="in" placeholder="#1b3a6b, rgb(27, 58, 107) or hsl(217, 59%, 26%)" autocomplete="off" spellcheck="false"></div>'
     '<div><label for="f-pick">Pick a colour</label><input type="color" id="f-pick" data-f="pick" value="#1b3a6b" style="height:48px;width:100%"></div></div><div id="sw" class="kx-swatch" role="img" aria-label="Colour preview"></div>',
   steps=["Type a colour as HEX, RGB or HSL, or pick one with the colour box.", "Read the same colour in all three formats.", "Copy the format you need. Check the contrast ratios before using it for text."],
   limits=["Contrast is worked out against pure white and pure black using the WCAG formula.", "Colours convert exactly, but HSL values are rounded to whole numbers, so converting back can differ by one step.", "Transparency (alpha) is not supported."],
   what="Converts colours between HEX, RGB and HSL and checks contrast.", who="Designers, developers and shop owners making posters and web pages.", out="HEX, RGB and HSL codes plus contrast ratios.",
   faq=[("What is a HEX colour code?", "It is six hexadecimal digits after a #, two each for red, green and blue. #1b3a6b means red 27, green 58 and blue 107."), ("What contrast do I need?", "WCAG asks for at least 4.5 to 1 for normal text and 3 to 1 for large text."), ("Can I use shorthand like #fff?", "Yes. Three-digit HEX codes are expanded, so #fff becomes #ffffff."), ("Why does HSL change when I convert back?", "HSL is rounded to whole numbers, so a round trip can be off by one step. HEX and RGB are exact."), ("Is anything uploaded?", "No. It all runs in your browser.")]),
}

def build(slug):
    c = CFG[slug]; name = next(m[1] for m in META if m[0] == slug)
    body = ('<div class="blog-hero"><div class="kicker">%s</div><h1>%s</h1><p class="sub">%s</p></div><div class="panel" data-tool="calc3" data-mode="%s">%s'
            '<div id="err" class="kx-err" role="alert" hidden></div><div id="res" class="kx-stats-grid" aria-live="polite" style="margin-top:16px"></div><div id="extra"></div>'
            '<p class="kx-privacy">Everything runs in your browser. Nothing you type is saved or sent anywhere.</p></div>') % (E(c["kicker"]), E(name), E(c["sub"]), c["mode"], c["fields"]())
    body += "<h2>How to use it</h2><ol>" + "".join("<li>%s</li>" % s for s in c["steps"]) + "</ol><h2>Limits to know about</h2><ul>" + "".join("<li>%s</li>" % s for s in c["limits"]) + "</ul>"
    return body, c["faq"]

TOOLS = [(m[0], m[1], m[2], m[3]) for m in META]
CAT = {m[0]: m[4] for m in META}; KEYWORDS = {m[0]: m[5] for m in META}; ONE = {m[0]: m[6] for m in META}; TICON = {m[0]: m[7] for m in META}
GUIDE = {s: (c["what"], c["who"], c["steps"], c["out"]) for s, c in CFG.items()}
