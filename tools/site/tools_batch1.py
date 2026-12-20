"""Page bodies for the first batch of browser tools. Registry, categories and the directory live in tools.py."""
import html, json, subprocess, pathlib
E = html.escape
ROOT = pathlib.Path(__file__).resolve().parents[2]

def hero(kicker, h1, sub):
    return '<div class="blog-hero"><div class="kicker">%s</div><h1>%s</h1><p class="sub">%s</p></div>' % (E(kicker), E(h1), E(sub))

def drop(accept, multiple, title, hint):
    return ('<label class="kx-drop" id="zone"><strong>%s</strong><span>%s</span>'
            '<input type="file" id="file" accept="%s"%s></label>') % (E(title), E(hint), accept, " multiple" if multiple else "")

PROG = '<div class="kx-prog" hidden><i id="prog"></i></div>'
ERR = '<div id="err" class="kx-err" role="alert" hidden></div>'
PRIV = '<p class="kx-privacy">Private by design: your files are processed on your own device and are never uploaded to Knowlixa.</p>'

def steps(items):
    return "<h2>How to use it</h2><ol>" + "".join("<li>%s</li>" % i for i in items) + "</ol>"

def limits(items):
    return "<h2>Limits to know about</h2><ul>" + "".join("<li>%s</li>" % i for i in items) + "</ul>"

def wrap(crumb_html, inner, faq_html, related_html, tool_attr):
    return '<div class="wrap tool kx-tool" data-tool="%s">%s%s%s%s</div>' % (tool_attr, crumb_html, inner, related_html, faq_html)

# ---------------------------------------------------------------- PDF merger
def pdf_merger():
    inner = hero("PDF tool", "PDF Merger", "Combine several PDF files into one. Put them in order, merge, check the result and download it. Nothing is uploaded.") + """
<div class="panel">%s%s
<div id="tools" hidden><ul id="files" class="kx-files" aria-label="Files to merge"></ul><p class="hint" id="count"></p>
<div class="kx-bar"><button class="btn main" id="go" type="button" disabled>Merge PDFs</button><button class="btn alt" id="reset" type="button">Reset</button></div>%s<p id="status" class="hint" role="status"></p></div>
<div id="out" class="kx-out" hidden><h2>Your merged PDF</h2><div id="stat" class="kx-stat"></div>
<div class="kx-bar"><button class="btn alt" id="open" type="button">Preview in a new tab</button><button class="btn main" id="dl" type="button">Download merged.pdf</button></div></div>
%s</div>""" % (drop("application/pdf,.pdf", True, "Drop PDF files here, or tap to choose", "Select two or more PDFs. They are merged in the order shown."), ERR, PROG, PRIV)
    inner += steps(["Add two or more PDF files by dragging them in or choosing them from your device.", "Use the arrow buttons to put them in the order you want, or remove any file.", "Press <strong>Merge PDFs</strong>, preview the result, then download it."])
    inner += limits(["Password-protected PDFs must be unlocked first. The tool tells you which file is protected.", "Very large files depend on your device's memory. If the page slows down, merge in smaller groups.", "Form fields and bookmarks of the original files may not be kept in the merged file."])
    return inner

PDF_MERGER_FAQ = [
 ("Are my PDF files uploaded to a server?", "No. The merge runs in your browser using a library that is loaded to your device. Your files never leave it."),
 ("Can I change the order of the files?", "Yes. Use the up and down arrows next to each file before you press Merge. You can also remove a file."),
 ("Why does it say a PDF is password protected?", "Encrypted PDFs cannot be read by the merger. Open the file in a PDF reader, save an unprotected copy, and add that copy instead."),
 ("Is there a limit on file size or number of files?", "Knowlixa sets no limit, but your browser does. Large files use a lot of memory, so merge in smaller groups if the page becomes slow."),
 ("Will the merged PDF look the same as the originals?", "Pages are copied as they are, so text and images look the same. Interactive form fields, bookmarks and attachments may not carry over."),
]

# ---------------------------------------------------------------- PDF compressor
def pdf_compressor():
    inner = hero("PDF tool", "PDF Compressor", "Make a PDF smaller for email and uploads. Choose a light clean-up that keeps text, or a strong mode that shrinks scanned documents. Nothing is uploaded.") + """
<div class="panel">%s%s
<p id="fileinfo" class="kx-note" hidden></p>
<div class="row2" style="margin-top:16px"><div><label for="mode">Compression mode</label><select id="mode"><option value="light">Light: keep text and quality</option><option value="strong">Strong: turn pages into images</option></select>
<p class="hint" id="lightnote">Light mode removes extra data and re-packs the file. It keeps text selectable and usually saves only a little, sometimes nothing.</p></div>
<div id="strongopts" hidden><label for="scale">Page resolution</label><select id="scale"><option value="100">Low (100 dpi): smallest file</option><option value="150" selected>Medium (150 dpi)</option><option value="200">High (200 dpi)</option></select>
<label for="q" style="margin-top:12px">Image quality: <span id="qv"></span></label><input type="range" id="q" min="30" max="95" value="65">
<p class="hint">Strong mode turns every page into a picture. Text can no longer be selected or searched afterwards. Best for scanned documents and photos.</p></div></div>
<div class="kx-bar"><button class="btn main" id="go" type="button" disabled>Compress PDF</button><button class="btn alt" id="reset" type="button">Reset</button></div>%s<p id="status" class="hint" role="status"></p>
<div id="out" class="kx-out" hidden><h2>Your compressed PDF</h2><div id="stat" class="kx-stat"></div>
<div class="kx-bar"><button class="btn alt" id="open" type="button">Preview in a new tab</button><button class="btn main" id="dl" type="button">Download compressed PDF</button></div></div>
%s</div>""" % (drop("application/pdf,.pdf", False, "Drop a PDF here, or tap to choose", "One PDF at a time."), ERR, PROG, PRIV)
    inner += steps(["Add the PDF you want to shrink.", "Pick <strong>Light</strong> to keep text, or <strong>Strong</strong> for scans and photo-heavy files, then set the quality.", "Press <strong>Compress PDF</strong>. If the result is not smaller, the tool tells you and gives you no file, so you never download something bigger."])
    inner += limits(["Compression depends on what is inside the PDF. A PDF that is already optimised may not get smaller.", "Strong mode removes selectable text, links and form fields because pages become images.", "Password-protected PDFs must be unlocked first.", "Large PDFs with many pages take time and memory in strong mode, because each page is drawn on your device."])
    return inner

PDF_COMPRESSOR_FAQ = [
 ("Does the PDF compressor upload my file?", "No. Compression happens on your device. The PDF is never sent to Knowlixa."),
 ("What is the difference between light and strong mode?", "Light mode removes extra data and re-packs the file, so text stays selectable, but the saving is often small. Strong mode turns each page into an image, which can save a lot on scanned documents but removes selectable text."),
 ("Why did it say it could not make the file smaller?", "Some PDFs are already well compressed. When the result would be the same size or larger, the tool does not offer it, and your original stays as it is. Try strong mode or a lower quality."),
 ("Will the quality drop?", "Light mode keeps quality. Strong mode lowers it, and you control how much with the resolution and quality settings. Check the preview before you use the file."),
 ("Can I compress a password-protected PDF?", "Not directly. Remove the password in a PDF reader first and compress the unprotected copy."),
]

# ---------------------------------------------------------------- image tools
IMG_FMT = '<option value="same">Same type as the original</option><option value="image/jpeg">JPEG</option><option value="image/webp">WebP</option><option value="image/png">PNG (no quality loss)</option>'
IMG_LIST = '<div id="tools" hidden><div id="list" class="kx-thumbs"></div><div id="sum" class="kx-stat" hidden></div><p id="warn" class="kx-note" hidden></p>'

def image_compressor():
    inner = hero("Image tool", "Image Compressor", "Reduce the file size of JPG, PNG and WebP images. See the before and after size, preview the result, then download. Nothing is uploaded.") + """
<div class="panel">%s%s
<div class="row3" style="margin-top:16px"><div><label for="fmt">Output type</label><select id="fmt">%s</select></div>
<div id="qwrap"><label for="q">Quality: <span id="qv"></span></label><input type="range" id="q" min="30" max="95" value="75"></div>
<div><label for="maxside">Longest side, pixels (optional)</label><input type="number" id="maxside" min="1" inputmode="numeric" placeholder="Keep original size"></div></div>
%s<div class="kx-bar"><button class="btn main" id="go" type="button">Compress images</button><button class="btn alt" id="all" type="button" hidden>Download all</button><button class="btn alt" id="reset" type="button">Reset</button></div>%s</div>
%s</div>""" % (drop("image/jpeg,image/png,image/webp,image/gif,image/bmp,.jpg,.jpeg,.png,.webp", True, "Drop images here, or tap to choose", "JPG, PNG, WebP, GIF or BMP. You can add several."), ERR, IMG_FMT, IMG_LIST, PROG, "</div>" + PRIV)
    inner += steps(["Add one or more images.", "Choose the output type and quality. Lower quality means a smaller file. Optionally set a maximum size for the longest side.", "Press <strong>Compress images</strong>, compare the sizes under each preview, and download."])
    inner += limits(["PNG files do not shrink much when kept as PNG. Choose JPEG or WebP for photos. Transparent areas become white in JPEG.", "HEIC photos from some iPhones are not supported by browsers. Convert them to JPG first.", "Animated GIFs are saved as a single still image.", "If a result is the same size or larger than the original, the tool says so. Keep the original file in that case."])
    return inner

IMAGE_COMPRESSOR_FAQ = [
 ("Are my images uploaded?", "No. Images are redrawn and compressed in your browser and never sent to Knowlixa."),
 ("How much smaller will my image get?", "It depends on the picture and the quality you choose. Photos usually shrink a lot at 70 to 80 percent quality with little visible change. The tool shows the exact before and after size for every image."),
 ("Which output type should I choose?", "JPEG for photos that must open everywhere. WebP is smaller at the same quality and works in all modern browsers and apps. PNG keeps every pixel but rarely gets smaller."),
 ("Why did my compressed image come out bigger?", "Images that were already compressed, or screenshots saved as PNG, can grow when they are re-encoded. The tool warns you when this happens. Keep the original in that case."),
 ("Can I compress many images at once?", "Yes. Add several images, compress them together and download each one. The Download all button saves them one after another, and your browser may ask permission for multiple downloads."),
]

def image_resizer():
    inner = hero("Image tool", "Image Resizer", "Change the width and height of an image in pixels or by percentage. Keep the proportions, preview the new size and download. Nothing is uploaded.") + """
<div class="panel">%s%s
<div class="row3" style="margin-top:16px"><div><label for="mode">Resize by</label><select id="mode"><option value="px">Pixels</option><option value="percent">Percentage</option></select></div>
<div id="pxbox" class="row2" style="grid-column:span 2"><div><label for="w">Width (px)</label><input type="number" id="w" min="1" inputmode="numeric"></div><div><label for="h">Height (px)</label><input type="number" id="h" min="1" inputmode="numeric"></div></div>
<div id="pctbox" hidden><label for="pct">Percent of original size</label><input type="number" id="pct" min="1" value="50" inputmode="decimal"></div></div>
<p><label style="display:inline-flex;gap:8px;align-items:center;font-weight:600"><input type="checkbox" id="lock" checked> Keep proportions</label></p>
<p class="hint">Quick widths:
<button class="btn alt" type="button" data-preset="1080" style="min-height:40px">1080</button> <button class="btn alt" type="button" data-preset="1920" style="min-height:40px">1920</button> <button class="btn alt" type="button" data-preset="800" style="min-height:40px">800</button> <button class="btn alt" type="button" data-preset="400" style="min-height:40px">400</button></p>
<div class="row2"><div><label for="fmt">Output type</label><select id="fmt">%s</select></div><div id="qwrap"><label for="q">Quality: <span id="qv"></span></label><input type="range" id="q" min="50" max="100" value="90"></div></div>
%s<div class="kx-bar"><button class="btn main" id="go" type="button">Resize images</button><button class="btn alt" id="all" type="button" hidden>Download all</button><button class="btn alt" id="reset" type="button">Reset</button></div>%s</div>
%s</div>""" % (drop("image/jpeg,image/png,image/webp,image/gif,image/bmp,.jpg,.jpeg,.png,.webp", True, "Drop images here, or tap to choose", "JPG, PNG, WebP, GIF or BMP. The same size is applied to every image."), ERR, IMG_FMT, IMG_LIST, PROG, "</div>" + PRIV)
    inner += steps(["Add an image. Its current size fills the width and height boxes.", "Type a new width or height, or choose a percentage. Keep proportions on to avoid stretching.", "Press <strong>Resize images</strong>, check the preview and size, and download."])
    inner += limits(["Making an image larger than the original does not add detail. It only makes the same pixels bigger.", "With several images and a fixed width and height, each image is resized to those values. Use percentage to keep different proportions.", "HEIC photos are not supported by browsers. Convert them to JPG first.", "Very large sizes (over 100 megapixels) are refused because a browser cannot handle them."])
    return inner

IMAGE_RESIZER_FAQ = [
 ("Does the image resizer upload my pictures?", "No. Resizing happens in your browser. The image is never sent to Knowlixa."),
 ("How do I resize without stretching the image?", "Leave Keep proportions switched on and type only the width or only the height. The other value follows automatically."),
 ("What size should I use for social media or a website?", "There is no single rule, and platforms change their sizes. As a guide, 1080 pixels wide suits most social posts and 1920 pixels wide suits full-width web images. Check the platform's current guidance."),
 ("Can I make an image bigger?", "You can, but it will look soft or blurry, because no new detail is created. Use the original photo at its largest size where you can."),
 ("Which output type keeps the best quality?", "PNG keeps every pixel. For photos, JPEG or WebP at 90 percent quality looks almost identical and is much smaller."),
]

def image_to_pdf():
    inner = hero("PDF tool", "Image to PDF Converter", "Turn JPG, PNG and WebP images into one PDF. Put them in order, choose the page size and download. Nothing is uploaded.") + """
<div class="panel">%s%s
<div id="tools" hidden><ul id="files" class="kx-files" aria-label="Images to convert"></ul><p class="hint" id="count"></p>
<div class="row2"><div><label for="size">Page size</label><select id="size"><option value="a4">A4 page, image fitted inside</option><option value="fit">Same size as each image</option></select></div>
<div><label for="margin">Margin around the image</label><select id="margin"><option value="0">None</option><option value="18" selected>Small</option><option value="36">Medium</option></select></div></div>
<div class="kx-bar"><button class="btn main" id="go" type="button" disabled>Create PDF</button><button class="btn alt" id="reset" type="button">Reset</button></div>%s<p id="status" class="hint" role="status"></p></div>
<div id="out" class="kx-out" hidden><h2>Your PDF</h2><div id="stat" class="kx-stat"></div>
<div class="kx-bar"><button class="btn alt" id="open" type="button">Preview in a new tab</button><button class="btn main" id="dl" type="button">Download images.pdf</button></div></div>
%s</div>""" % (drop("image/jpeg,image/png,image/webp,image/gif,image/bmp,.jpg,.jpeg,.png,.webp", True, "Drop images here, or tap to choose", "Each image becomes one page, in the order shown."), ERR, PROG, PRIV)
    inner += steps(["Add the images. Each one becomes a page.", "Use the arrows to set the page order. Pick the page size and margin.", "Press <strong>Create PDF</strong>, preview it, and download."])
    inner += limits(["JPEG and PNG images are embedded as they are. WebP, GIF and BMP are converted to JPEG first, and transparency becomes white.", "Animated GIFs use their first frame.", "HEIC photos are not supported by browsers. Convert them to JPG first.", "A PDF with many large photos can be big. Use the Image Compressor first to shrink them."])
    return inner

IMAGE_TO_PDF_FAQ = [
 ("Are my images uploaded to create the PDF?", "No. The PDF is built in your browser and your images never leave your device."),
 ("Can I put several images into one PDF?", "Yes. Add as many as you like, set their order with the arrows, and each becomes one page."),
 ("What does the page size option do?", "A4 fits every image inside an A4 page and picks portrait or landscape to match the image. Same size makes each page exactly as large as its image, which avoids white space."),
 ("Will image quality be reduced?", "JPEG and PNG images are placed in the PDF without recompression. Other formats are converted to high-quality JPEG."),
 ("Why is my PDF so large?", "A PDF is as large as the images inside it. Shrink the pictures first with the Image Compressor, then convert them."),
]

# ---------------------------------------------------------------- QR
def qr_generator():
    inner = hero("Utility", "QR Code Generator", "Make a QR code for a link, text, Wi-Fi network, phone number or WhatsApp chat. Download it as PNG or SVG. Nothing is sent to a server.") + """
<div class="panel"><form id="f" novalidate>
<div class="kx-seg" role="group" aria-label="What is the QR code for?"><button type="button" id="k-text" aria-pressed="true">Link or text</button><button type="button" id="k-wifi" aria-pressed="false">Wi-Fi</button><button type="button" id="k-phone" aria-pressed="false">Phone</button><button type="button" id="k-whatsapp" aria-pressed="false">WhatsApp</button></div>
<div style="margin-top:16px"><div id="box-text"><label for="t-text">Web address or text</label><textarea id="t-text" style="min-height:110px" placeholder="https://knowlixa.com"></textarea></div>
<div id="box-wifi" hidden class="row2"><div><label for="w-ssid">Network name (SSID)</label><input type="text" id="w-ssid" autocomplete="off"></div><div><label for="w-pass">Password</label><input type="text" id="w-pass" autocomplete="off"></div>
<div><label for="w-type">Security</label><select id="w-type"><option value="WPA">WPA or WPA2</option><option value="WEP">WEP</option><option value="nopass">No password</option></select></div><div><label style="display:inline-flex;gap:8px;align-items:center;margin-top:30px"><input type="checkbox" id="w-hidden"> Hidden network</label></div></div>
<div id="box-phone" hidden><label for="p-num">Phone number</label><input type="tel" id="p-num" placeholder="+92 300 1234567"></div>
<div id="box-whatsapp" hidden class="row2"><div><label for="a-num">Number with country code</label><input type="tel" id="a-num" placeholder="923001234567"></div><div><label for="a-msg">First message (optional)</label><input type="text" id="a-msg" placeholder="Hello"></div></div></div>
<div class="row3" style="margin-top:16px"><div><label for="ec">Error correction</label><select id="ec"><option value="L">Low (L): most data</option><option value="M" selected>Medium (M)</option><option value="Q">Quartile (Q)</option><option value="H">High (H): most robust</option></select></div>
<div><label for="size">Image size: <span id="sv"></span></label><input type="range" id="size" min="200" max="1200" step="50" value="400"></div>
<div><label for="margin">Quiet zone (modules)</label><select id="margin"><option value="2">2</option><option value="4" selected>4 (recommended)</option><option value="6">6</option></select></div></div>
<div class="row2" style="margin-top:12px"><div><label for="fg">Code colour</label><input type="color" id="fg" value="#000000"></div><div><label for="bg">Background colour</label><input type="color" id="bg" value="#ffffff"></div></div>
<div class="kx-bar"><button class="btn main" type="submit">Generate QR code</button><button class="btn alt" id="reset" type="button">Reset</button></div></form>
<div id="err" class="kx-err" role="alert" hidden></div><p id="warn" class="kx-note" hidden></p>
<div id="out" class="kx-out kx-qr" hidden><h2>Your QR code</h2><canvas id="cv" role="img" aria-label="Generated QR code"></canvas><p class="hint" id="meta"></p>
<div class="kx-bar"><button class="btn main" id="png" type="button">Download PNG</button><button class="btn alt" id="svg" type="button">Download SVG</button></div></div>
<p class="kx-privacy">The code is generated on your device. What you type is never sent to Knowlixa.</p></div>"""
    inner += steps(["Choose what the code is for and fill in the details.", "Press <strong>Generate QR code</strong> and scan the preview with your phone to check it.", "Download the PNG, or the SVG for printing at any size."])
    inner += limits(["Always scan the code with a phone before printing it.", "Keep strong contrast: a dark code on a light background. The tool warns you when contrast is low.", "Longer text makes a denser code that is harder to scan when small. Use a short link where you can.", "Wi-Fi codes contain the password in plain form. Anyone who scans the code can read it."])
    return inner

QR_FAQ = [
 ("Is the QR code generator free, and does it expire?", "It is free. These are static QR codes: the data is stored inside the code itself, so they never expire and do not depend on Knowlixa."),
 ("Is what I type sent to a server?", "No. The code is created in your browser."),
 ("Which format should I download?", "PNG for screens and documents. SVG for printing, because it stays sharp at any size."),
 ("What does error correction do?", "It lets a code still scan if part of it is dirty or covered. Higher levels survive more damage but need a denser code. Medium suits most uses."),
 ("Can I make a WhatsApp QR code?", "Yes. Choose WhatsApp, enter the number with the country code (for example 923001234567) and an optional first message. Scanning opens a chat with that number."),
]

# ---------------------------------------------------------------- word counter
def word_counter():
    inner = hero("Writing tool", "Word and Character Counter", "Paste or type text to count words, characters, sentences, paragraphs and reading time. Works with English and Urdu.") + """
<div class="panel"><label for="text">Your text</label><textarea id="text" placeholder="Type or paste your text here" dir="auto"></textarea>
<div class="row2" style="margin-top:12px"><div><label for="limit">Character limit (optional)</label><input type="number" id="limit" min="1" inputmode="numeric" placeholder="e.g. 160 for one SMS"><p class="hint" id="limmsg" role="status"></p></div></div>
<div id="stats" class="kx-stats-grid" aria-live="polite"></div>
<div id="topwrap" hidden><h2>Most used words</h2><table class="kx-tbl"><thead><tr><th>Word</th><th class="n">Times</th></tr></thead><tbody id="top"></tbody></table></div>
<div class="kx-bar"><button class="btn alt" id="copy" type="button">Copy text</button><button class="btn alt" id="clear" type="button">Clear</button></div>
<p class="kx-privacy">Your text stays in your browser. It is not saved or sent anywhere.</p></div>"""
    inner += "<h2>How the counts work</h2><ul><li><strong>Words</strong> are groups of characters separated by spaces or line breaks.</li><li><strong>Characters</strong> count what you see as one character, so an emoji or an Urdu letter with marks counts once. A second number leaves out spaces.</li><li><strong>Sentences</strong> end with . ! ? or the Urdu full stop \u06d4 and question mark \u061f.</li><li><strong>Reading time</strong> assumes 200 words a minute, and speaking time 130 words a minute. They are averages.</li></ul>"
    return inner

WORD_FAQ = [
 ("Does the counter work with Urdu?", "Yes. Words are counted by spaces, which Urdu uses, and sentences are detected using the Urdu full stop and question mark as well as English punctuation."),
 ("Is my text saved or uploaded?", "No. Counting happens in your browser as you type, and nothing is stored or sent."),
 ("What is the difference between characters and characters without spaces?", "The first counts every character including spaces and line breaks. The second ignores all spaces and line breaks. Some forms and platforms use one, some the other."),
 ("How is reading time worked out?", "By dividing the word count by 200 words per minute, a common average for silent reading. Speaking time uses 130 words per minute. Real speed varies."),
 ("How do I check a message against a limit?", "Type the limit into the character limit box. The tool shows how many characters are left or how many you are over."),
]

# ---------------------------------------------------------------- age calculator
def age_calculator():
    inner = hero("Calculator", "Age Calculator", "Enter a date of birth to see exact age in years, months and days, total days lived and the next birthday.") + """
<div class="panel"><form id="f" novalidate class="row2"><div><label for="dob">Date of birth</label><input type="date" id="dob" required></div><div><label for="asof">Age on this date</label><input type="date" id="asof" required></div>
<div class="kx-bar" style="grid-column:1/-1"><button class="btn main" type="submit">Calculate age</button><button class="btn alt" type="reset">Reset</button></div></form>
<div id="err" class="kx-err" role="alert" hidden></div>
<div id="out" class="kx-out" hidden><p class="kx-res" id="big"></p><div id="stats" class="kx-stats-grid"></div><p id="next"></p></div>
<p class="kx-privacy">The dates you enter stay in your browser.</p></div>
<h2>How age is worked out</h2><p>We count complete years, then complete months, then the remaining days, using the calendar. Time zones do not matter because only dates are used. If you were born on 29 February, your birthday is counted on 28 February in years that are not leap years.</p>"""
    return inner

AGE_FAQ = [
 ("How is the age calculated?", "By calendar: complete years, then complete months, then remaining days between the date of birth and the chosen date."),
 ("Can I find my age on a past or future date?", "Yes. Change the Age on this date box. This helps with eligibility dates, school admission cut-offs and forms that ask for age on a set date."),
 ("What happens with a 29 February birthday?", "In years that are not leap years, the birthday is counted on 28 February."),
 ("Is my date of birth stored?", "No. It is used only in your browser to work out the result."),
 ("Is this accepted as proof of age?", "No. It is a calculator for your information. Official documents such as a CNIC or birth certificate decide your legal age."),
]

# ---------------------------------------------------------------- percentage
def percentage_calculator():
    def card(n, title, inner, btn="Calculate"):
        return '<div class="panel"><h2 style="margin-top:0">%s</h2><form id="f%d" novalidate>%s<div class="kx-bar" style="margin-top:12px"><button class="btn main" type="submit">%s</button><button class="btn alt" type="reset">Reset</button></div></form><div id="r%d" role="status" aria-live="polite" class="res" hidden></div></div>' % (title, n, inner, btn, n)
    def field(i, label, ph=""):
        return '<div><label for="%s">%s</label><input type="text" id="%s" inputmode="decimal" autocomplete="off" placeholder="%s"></div>' % (i, label, i, ph)
    inner = hero("Calculator", "Percentage Calculator", "Five common percentage calculations in one place: percent of a number, what percent, percent change, increase or decrease, and finding the whole.") + "".join([
        card(1, "What is X% of Y?", '<div class="row2">%s%s</div>' % (field("a1", "Percentage (%)", "20"), field("b1", "Of this number", "5000"))),
        card(2, "X is what percent of Y?", '<div class="row2">%s%s</div>' % (field("a2", "Part", "250"), field("b2", "Whole", "1000"))),
        card(3, "Percentage change from A to B", '<div class="row2">%s%s</div>' % (field("a3", "From (old value)", "80000"), field("b3", "To (new value)", "92000"))),
        card(4, "Increase or decrease a number by X%", '<div class="row3">%s%s<div><label for="d4">Direction</label><select id="d4"><option value="up">Increase</option><option value="down">Decrease</option></select></div></div>' % (field("a4", "Number", "100000"), field("b4", "Percentage (%)", "17"))),
        card(5, "X is P% of what number?", '<div class="row2">%s%s</div>' % (field("a5", "Value (X)", "250"), field("b5", "Percentage (P%)", "20"))),
    ])
    inner += "<h2>The formulas</h2><ul><li>Percent of a number: percentage / 100 x number.</li><li>What percent: part / whole x 100.</li><li>Change: (new - old) / |old| x 100.</li><li>Increase or decrease: number x (1 + or - percentage / 100).</li><li>Find the whole: value / (percentage / 100).</li></ul><p class=\"fine\">Results are shown to up to six decimal places with trailing zeros removed. Everything is calculated in your browser.</p>"
    return inner

PERCENT_FAQ = [
 ("How do I calculate a percentage of a number?", "Divide the percentage by 100 and multiply by the number. For example 20% of 5,000 is 20 / 100 x 5,000 = 1,000."),
 ("How do I find a percentage increase?", "Subtract the old value from the new one, divide by the old value, and multiply by 100. Going from 80,000 to 92,000 is a 15% increase."),
 ("Why can I not calculate a change from zero?", "A change from zero cannot be expressed as a percentage, because dividing by zero is undefined. The calculator tells you instead of showing a wrong number."),
 ("What is the difference between percent and percentage points?", "If a rate goes from 10% to 12%, it rose 2 percentage points, which is a 20% increase in the rate itself. The change calculator gives the second figure."),
 ("Can I use commas in my numbers?", "Yes. Commas are ignored, so 1,000,000 works the same as 1000000."),
]

# ---------------------------------------------------------------- salary tax
def _rules():
    out = subprocess.run(["node", "-e", "console.log(JSON.stringify(require('./knowlixa-site/tools/js/tax-rules.js')))"], cwd=ROOT, capture_output=True, text=True, check=True).stdout
    return json.loads(out)

def fmt(n): return "{:,}".format(int(n))

def salary_tax():
    R = _rules(); y = R["years"][R["defaultYear"]]
    def band(s):
        return "Up to " + fmt(s["to"]) if s["from"] == 0 else "Over " + fmt(s["from"]) if s["to"] is None else fmt(s["from"] + 1) + " to " + fmt(s["to"])
    slabs = "".join('<tr><td>%s</td><td class="n">%s</td><td class="n">%s%%</td></tr>' % (band(s), fmt(s["fixed"]), ("%g" % round(s["rate"] * 100, 4))) for s in y["slabs"])
    assume = "".join("<li>%s</li>" % E(a) for a in y["assumptions"])
    src = "".join('<li><a href="%s" rel="noopener" target="_blank">%s</a></li>' % (E(s["url"]), E(s["name"])) for s in y["sources"])
    inner = hero("Calculator", "Pakistan Salary Tax Calculator", "Estimate income tax on a salary using the slabs for the tax year shown. The year, the rules and the assumptions are displayed on this page.") + """
<div class="panel"><form id="f" novalidate>
<div class="row2"><div><label for="year">Tax year</label><select id="year"><option value="%s">%s</option></select></div>
<div><span class="kx-privacy" style="display:block;margin-bottom:6px;font-weight:700">Enter salary as</span><div class="kx-seg" role="group" aria-label="Salary period"><button type="button" id="m-monthly" aria-pressed="true">Monthly</button><button type="button" id="m-annual" aria-pressed="false">Annual</button></div></div></div>
<p class="kx-note" id="yearinfo"><strong>%s</strong>. Figures last checked by a person on %s.</p>
<div class="row2"><div><label for="amt" id="amtlabel">Monthly taxable salary (Rs)</label><input type="text" id="amt" inputmode="decimal" autocomplete="off" placeholder="e.g. 250000"></div>
<div><label for="bonus">Other taxable salary for the year, such as bonus (Rs, optional)</label><input type="text" id="bonus" inputmode="decimal" autocomplete="off" placeholder="0"></div></div>
<div class="kx-bar"><button class="btn main" type="submit">Calculate tax</button><button class="btn alt" type="reset">Reset</button></div></form>
<div id="err" class="kx-err" role="alert" hidden></div>
<div id="out" class="kx-out" hidden><div id="summary" class="kx-stats-grid" aria-live="polite"></div><p id="annualline"></p>
<h3>How the tax is built up</h3><div class="kx-scroll"><table class="kx-tbl"><thead><tr><th>Income band (Rs)</th><th class="n">Your income in band</th><th class="n">Rate</th><th class="n">Tax (Rs)</th></tr></thead><tbody id="rows"></tbody></table></div></div>
<p class="kx-privacy">Your figures stay in your browser.</p></div>
<h2>Assumptions used</h2><ul id="assume">%s</ul>
<h2>Slabs for %s</h2><div class="kx-scroll"><table class="kx-tbl"><thead><tr><th>Taxable income (Rs)</th><th class="n">Fixed tax (Rs)</th><th class="n">Rate on the part above the band start</th></tr></thead><tbody id="slabtable">%s</tbody></table></div>
<p class="fine">Tax on income in a band = fixed tax + rate x (income - the amount just below the band). The fixed tax is the total tax on all lower bands.</p>
<h2>Official sources</h2><ul id="sources">%s</ul>
<p class="notice"><strong>This is an estimate, not tax advice.</strong> Your employer's deduction and your return can differ because of exemptions, credits, other income or later changes to the law. Confirm with FBR or a tax professional.</p>""" % (
        R["defaultYear"], E(y["label"]), E(y["label"]), y["verified"], assume, E(y["short"]), slabs, src)
    return inner, y

SALARY_FAQ = [
 ("Which tax year does the calculator use?", "The year shown at the top of the calculator and on the result. Tax year 2027 runs from 1 July 2026 to 30 June 2027 and uses the salaried slabs set by the Finance Act 2026. The rules are kept in one data file, so another year can be added when it has been checked against FBR documents."),
 ("Where do the tax slabs come from?", "From the salaried individual table in FBR Circular No. 2 of 2026-27 on the Finance Act 2026, and the Finance Act itself. Links are on this page, with the date a person last checked them."),
 ("Is the result what my employer will deduct?", "Not necessarily. This is an estimate from your taxable salary. Employers apply their own payroll rules, and exempt allowances, credits and other income change the final figure."),
 ("Does the calculator include a surcharge or tax credits?", "No. The 9% surcharge on salaried individuals was withdrawn by the Finance Act 2026, according to the FBR circular. Credits and reductions for things such as teachers, senior citizens, zakat, donations or pension contributions are not applied."),
 ("Who can use the salaried slabs?", "They apply when salary is more than 75% of your total taxable income. If most of your income is from business or other sources, different rates apply."),
 ("Is my salary sent to Knowlixa?", "No. The calculation runs in your browser."),
]

# registry of batch-1 tools: slug -> (body builder, faq, scripts)
def LIBS(*names): return "".join('<script src="/tools/js/%s.js"></script>' % n for n in names)
