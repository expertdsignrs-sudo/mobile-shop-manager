"""Batch 3: four calculators and one image converter. Script: tools/js/calc2.js"""
import html
E = html.escape

def fld(name, label, typ="number", ph="", val="", extra=""):
    return '<div><label for="f-%s">%s</label><input type="%s" id="f-%s" data-f="%s" placeholder="%s" value="%s" inputmode="decimal" %s></div>' % (name, label, typ, name, name, E(ph), val, extra)
def fsel(name, label, opts, default):
    return '<div><label for="f-%s">%s</label><select id="f-%s" data-f="%s">%s</select></div>' % (name, label, name, name, "".join('<option value="%s"%s>%s</option>' % (v, " selected" if v == default else "", E(t)) for v, t in opts))
def row(*i): return '<div class="row2" style="margin-top:12px">%s</div>' % "".join(i)

META = [
 ("discount-calculator", "Discount Calculator", "Work out the sale price, the amount saved and the final price with tax. Add a second discount, or find the original price from a sale price.", "Discount Calculator: Sale Price, Savings and Tax", "calculators", "sale off percent price shop", "Sale price, savings and tax after one or two discounts.", "percent"),
 ("bmi-calculator", "BMI Calculator", "Calculate body mass index in kilograms and centimetres or pounds and feet. Shows the WHO adult category and a weight range for your height.", "BMI Calculator: Metric and Imperial, WHO Categories", "calculators", "body mass index weight height health", "Body mass index with WHO adult categories.", "age"),
 ("date-difference-calculator", "Date Difference Calculator", "Find the time between two dates in years, months, days, weeks and weekdays. Useful for deadlines, warranties and installment plans.", "Date Difference Calculator: Days Between Two Dates", "calculators", "days between dates duration weekdays warranty", "Years, months, days and weekdays between two dates.", "age"),
 ("loan-installment-calculator", "Loan and Installment Calculator", "Monthly installment, total markup and a payment schedule for a loan or a phone on installments. Reducing balance or flat rate, with a down payment.", "Loan and Installment Calculator With Schedule", "calculators", "emi monthly payment installment flat rate markup financing", "Monthly installment and schedule, reducing balance or flat rate.", "profit"),
 ("image-converter", "Image Converter: JPG, PNG, WebP", "Convert images between JPG, PNG and WebP in your browser. Choose quality, convert several files and download each. Nothing is uploaded.", "Image Converter: JPG, PNG and WebP, No Upload", "image", "jpg png webp convert format jpeg", "Convert photos between JPG, PNG and WebP.", "img"),
]
CFG = {
 "discount-calculator": dict(mode="discount", kicker="Calculator", sub="See what you pay after a discount, or work backwards to the original price.",
   fields=lambda: fsel("mode", "What do you want to find?", [("forward", "Final price after discount"), ("reverse", "Original price from a sale price")], "forward") + row(fld("price", "Original price (or sale price)", ph="e.g. 45,000", typ="text"), fld("pct", "Discount (%)", ph="e.g. 15")) + row(fld("pct2", "Extra discount (%), optional", ph="0"), fld("tax", "Tax added after discount (%), optional", ph="0")),
   steps=["Enter the original price and the discount percentage.", "Add a second discount or a tax rate if the offer has them.", "Read the final price and what you save. To work backwards, choose Original price from a sale price and enter the sale price."],
   limits=["A second discount is taken off the already-reduced price, not added to the first. Two 10% discounts equal 19%, not 20%.", "Tax is added after the discounts. Check how your seller calculates it.", "In the reverse mode only the first discount box is used, and the extra discount and tax boxes are ignored."],
   what="Finds the price after one or two discounts and tax, or the original price before a discount.", who="Shoppers comparing offers and shop owners setting sale prices.", out="Final price, amount saved and the total discount percentage.",
   faq=[("How is a discount calculated?", "Multiply the price by the discount percentage and divide by 100. That amount is taken off the price."), ("Why are two 10% discounts not 20%?", "The second 10% is taken from the price after the first discount, so the total is 19%."), ("How do I find the original price?", "Choose Original price from a sale price, then enter the sale price and the discount. The original is the sale price divided by one minus the discount rate."), ("Does it work in any currency?", "Yes. It only works with numbers, so rupees, dollars or any other currency work the same.")]),
 "bmi-calculator": dict(mode="bmi", kicker="Health calculator", sub="Body mass index from your height and weight, with the WHO adult categories.",
   fields=lambda: fsel("units", "Units", [("metric", "Metric (kg, cm)"), ("imperial", "Imperial (lb, ft, in)")], "metric") + row(fld("w", '<span id="wlab">Weight (kg)</span>', ph="e.g. 70"), fld("h1", '<span id="h1lab">Height (cm)</span>', ph="e.g. 170")) + '<div id="h2wrap" hidden style="margin-top:12px">' + fld("h2", "Height: inches", ph="e.g. 7") + "</div>",
   steps=["Choose metric or imperial units.", "Enter your weight and height.", "Read your BMI, the category and the weight range for your height."],
   limits=["BMI is a screening number for adults aged 18 and over. It is not a diagnosis.", "It does not separate muscle from fat, so it can mislead for athletes, older adults, pregnancy and growing children.", "For health advice, speak to a doctor. This tool gives general information only."],
   what="Calculates body mass index from weight and height and shows the WHO adult category.", who="Adults who want a quick screening number.", out="Your BMI, its category and a healthy weight range for your height.",
   faq=[("What are the BMI categories?", "For adults, the WHO lists under 18.5 as underweight, 18.5 to 24.9 as normal weight, 25 to 29.9 as overweight and 30 or more as obesity."), ("Is BMI accurate?", "It is a simple screening measure. It cannot tell muscle from fat and does not replace a medical check."), ("Can I use it for children?", "No. Children and teenagers are assessed against growth charts for their age and sex, which this tool does not use."), ("Is my data stored?", "No. The calculation is done in your browser and nothing is saved or sent.")]),
 "date-difference-calculator": dict(mode="datediff", kicker="Calculator", sub="How long is it between two dates? See years, months, days, weeks and working days.",
   fields=lambda: row(fld("a", "Start date", "date"), fld("b", "End date", "date")),
   steps=["Choose the start date and the end date. The end date starts as today.", "Read the gap in years, months and days, in total days and in weekdays.", "If the dates are the wrong way round, the earlier one is used as the start."],
   limits=["Weekdays count Monday to Friday. Public holidays are not removed.", "The end date is not counted as a full extra day. From 1 January to 2 January is 1 day.", "Months follow the calendar. One month after 31 January is taken as the last day of February, so a month can be 28 to 31 days."],
   what="Finds the time between two dates in several units.", who="Anyone checking a deadline, warranty period, notice period or installment plan.", out="Years, months and days, total days, weeks and weekdays.",
   faq=[("Is the end date included?", "No. The tool counts the days from the start date up to the end date, so 1 January to 2 January is 1 day. Add 1 if you want both dates counted."), ("What are weekdays?", "Monday to Friday. Weekends are left out. Public holidays are not removed because they differ by country."), ("Why are the months different from the days?", "Calendar months have 28 to 31 days, so the years, months and days breakdown follows the calendar, while total days is an exact count."), ("Are my dates sent anywhere?", "No. Everything is calculated in your browser.")]),
 "loan-installment-calculator": dict(mode="loan", kicker="Calculator", sub="Work out a monthly installment and the full schedule for a loan or a phone bought on installments.",
   fields=lambda: row(fld("amount", "Price or loan amount", ph="e.g. 120,000", typ="text"), fld("down", "Down payment, optional", ph="0", typ="text")) + row(fld("rate", "Yearly rate or markup (%)", ph="e.g. 18"), fld("months", "Term (months)", ph="e.g. 12")) + fsel("method", "How is the rate applied?", [("reducing", "Reducing balance (normal bank loan)"), ("flat", "Flat rate on the amount financed (shop installments)")], "reducing"),
   steps=["Enter the price or loan amount and any down payment.", "Enter the yearly rate and the number of months.", "Choose reducing balance or flat rate, then read the installment, the total and the schedule."],
   limits=["This is an estimate. A lender's own terms, fees and rounding can change the real installment.", "A flat rate charges the same markup on the full amount for the whole term, so it costs more than a reducing-balance rate with the same number.", "Insurance, processing fees and late charges are not included."],
   what="Calculates a monthly installment, total cost and payment schedule.", who="Buyers comparing offers and shops setting installment plans.", out="Monthly installment, total markup, total paid and a month-by-month schedule.",
   faq=[("What is the difference between flat and reducing balance?", "On a reducing balance the interest is worked out on what you still owe each month. On a flat rate it is worked out on the original amount for the whole term, so the real cost is higher."), ("Does it include the down payment?", "The down payment is taken off the price before the installments are worked out, and it is added back in the total paid."), ("Can I enter a zero rate?", "Yes. The amount financed is simply divided by the number of months."), ("Is this financial advice?", "No. It is a calculator. Check the terms with your lender before you sign.")]),
}

def build(slug):
    c = CFG[slug]; name = next(m[1] for m in META if m[0] == slug)
    body = ('<div class="blog-hero"><div class="kicker">%s</div><h1>%s</h1><p class="sub">%s</p></div><div class="panel" data-tool="calc2" data-mode="%s">%s'
            '<div id="err" class="kx-err" role="alert" hidden></div><div id="res" class="kx-stats-grid" aria-live="polite" style="margin-top:16px"></div><div id="extra"></div>'
            '<p class="kx-privacy">Your numbers stay in your browser. Nothing is saved or sent anywhere.</p></div>') % (E(c["kicker"]), E(name), E(c["sub"]), c["mode"], c["fields"]())
    body += "<h2>How to use it</h2><ol>" + "".join("<li>%s</li>" % s for s in c["steps"]) + "</ol><h2>Limits to know about</h2><ul>" + "".join("<li>%s</li>" % s for s in c["limits"]) + "</ul>"
    return body, c["faq"]

FAQ_IMG = [("Are my images uploaded?", "No. They are converted in your browser using your device and never leave it."), ("Why is my PNG bigger than the JPG?", "PNG keeps every pixel exactly, while JPG throws away detail to save space, so a PNG of a photo is usually much larger."), ("What happens to transparency?", "PNG and WebP keep it. JPG does not support it, so transparent areas are filled with white."), ("Which format should I choose?", "Use JPG for photos, PNG for screenshots, logos and images that need transparency, and WebP when you want smaller files for websites."), ("Does converting reduce quality?", "Converting to PNG does not. Converting to JPG or WebP at less than full quality does lose a little detail, set by the quality slider.")]

def build_converter():
    body = ('<div class="blog-hero"><div class="kicker">Image tool</div><h1>Image Converter: JPG, PNG, WebP</h1><p class="sub">Convert photos between JPG, PNG and WebP. Pick the format and quality, convert and download. Nothing is uploaded.</p></div>'
            '<div class="panel" data-tool="imgconv"><label class="kx-drop" id="zone"><strong>Drop images here, or tap to choose</strong><span>JPG, PNG, WebP, GIF or BMP, up to 50 MB each.</span><input type="file" id="file" accept="image/png,image/jpeg,image/webp,image/gif,image/bmp" multiple></label>'
            '<div id="err" class="kx-err" role="alert" hidden></div><div id="tools" hidden><ul id="list" class="kx-files" aria-label="Images to convert"></ul>'
            '<div class="row2" style="margin-top:12px"><div><label for="fmt">Convert to</label><select id="fmt"><option value="image/jpeg">JPG</option><option value="image/png">PNG</option><option value="image/webp">WebP</option></select></div>'
            '<div id="qrow"><label for="q">Quality: <span id="qv"></span></label><input type="range" id="q" min="0.4" max="1" step="0.05" value="0.9"></div></div>'
            '<div class="kx-bar"><button class="btn main" id="go" type="button" disabled>Convert</button><button class="btn alt" id="reset" type="button">Reset</button></div></div>'
            '<div id="out" class="kx-out" hidden><h2>Converted files</h2><ul id="outlist" class="kx-files"></ul></div>'
            '<p class="kx-privacy">Private by design: your images are converted on your own device and are never uploaded to Knowlixa.</p></div>')
    body += ("<h2>How to use it</h2><ol><li>Add one or more images.</li><li>Choose JPG, PNG or WebP, and the quality for JPG and WebP.</li><li>Press Convert, then download each file.</li></ol>"
             "<h2>Limits to know about</h2><ul><li>JPG has no transparency. Transparent areas become white when you convert to JPG.</li><li>Converting a JPG to PNG makes a lossless copy of the JPG pixels. It does not restore detail that was already lost, and the file is usually larger.</li><li>Animated GIFs convert as a single still frame. Some older browsers cannot save WebP.</li></ul>")
    return body, FAQ_IMG

GUIDE_IMG = ("Converts images between JPG, PNG and WebP in your browser.", "Anyone who needs a different image format for a website, form or app.", ["Add one or more images.", "Choose the new format and quality.", "Press Convert and download each file."], "Converted image files ready to download.")

TOOLS = [(m[0], m[1], m[2], m[3]) for m in META]
CAT = {m[0]: m[4] for m in META}; KEYWORDS = {m[0]: m[5] for m in META}; ONE = {m[0]: m[6] for m in META}; TICON = {m[0]: m[7] for m in META}
GUIDE = {s: (c["what"], c["who"], c["steps"], c["out"]) for s, c in CFG.items()}; GUIDE["image-converter"] = GUIDE_IMG
