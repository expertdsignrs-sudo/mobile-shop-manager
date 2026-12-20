"""Batch 2: ten text and developer tools that share one page template and one script (tools/js/texttools.js)."""
import html
E = html.escape

def sel(name, label, options, default=None):
    o = "".join('<option value="%s"%s>%s</option>' % (v, " selected" if v == default else "", E(t)) for v, t in options)
    return '<div><label for="o-%s">%s</label><select id="o-%s" data-opt="%s">%s</select></div>' % (name, E(label), name, name, o)

def chk(name, label, on=False):
    return '<label class="kx-chk"><input type="checkbox" data-opt="%s"%s> %s</label>' % (name, " checked" if on else "", E(label))

def num(name, label, lo, hi, val):
    return '<div><label for="o-%s">%s</label><input type="number" id="o-%s" data-opt="%s" min="%d" max="%d" value="%d" inputmode="numeric"></div>' % (name, E(label), name, name, lo, hi, val)

def txt(name, label, ph=""):
    return '<div><label for="o-%s">%s</label><input type="text" id="o-%s" data-opt="%s" placeholder="%s" autocomplete="off" spellcheck="false"></div>' % (name, E(label), name, name, E(ph))

def row(*items): return '<div class="row2" style="margin-top:12px">%s</div>' % "".join(items)
def checks(*items): return '<div class="kx-checks" style="margin-top:12px;display:flex;flex-wrap:wrap;gap:6px 18px">%s</div>' % "".join(items)

# slug, name, description (<=155), title (<=60), category, keywords, one-liner, icon
META = [
 ("case-converter", "Case Converter", "Change text to UPPERCASE, lowercase, Title Case, Sentence case, camelCase, snake_case or kebab-case. Runs in your browser.", "Case Converter: Upper, Lower, Title, camelCase Online", "text", "uppercase lowercase title sentence camel snake kebab", "Upper, lower, title, sentence, camel and snake case.", "words"),
 ("remove-duplicate-lines", "Remove Duplicate Lines", "Delete repeated lines from a list and keep the first of each. Optionally ignore case and spaces. Shows how many were removed.", "Remove Duplicate Lines From Text: Free Online Tool", "text", "dedupe unique list repeated lines", "Delete repeated lines and keep the first of each.", "words"),
 ("text-sorter", "Text Sorter", "Sort lines of text A to Z, Z to A, by length or by number. Ignore case, use natural order and drop blank lines. Private, in your browser.", "Text Sorter: Sort Lines A to Z, Z to A, by Length", "text", "alphabetical order lines list numbers", "Sort a list A to Z, Z to A, by length or by number.", "words"),
 ("remove-extra-spaces", "Remove Extra Spaces", "Remove double spaces, trim each line and delete blank lines from pasted text. Shows how many characters were removed.", "Remove Extra Spaces and Blank Lines From Text", "text", "whitespace trim blank lines clean paste", "Clean double spaces, trailing spaces and blank lines.", "words"),
 ("find-replace-text", "Find and Replace Text", "Find and replace words or patterns in your text. Match case, whole words, or use a regular expression. Shows the match count.", "Find and Replace Text Online, With Regex Option", "text", "search replace regex substitute", "Find and replace text, with optional regular expressions.", "words"),
 ("url-slug-generator", "URL Slug Generator", "Turn a title into a clean, lowercase URL slug with hyphens or underscores. Removes accents and symbols. Set a maximum length.", "URL Slug Generator: Clean SEO-Friendly Slugs", "text", "permalink seo url title hyphen", "Turn a page title into a clean URL slug.", "words"),
 ("lorem-ipsum-generator", "Lorem Ipsum Generator", "Generate lorem ipsum placeholder text as paragraphs, sentences or words. Copy it or download it as a text file.", "Lorem Ipsum Generator: Paragraphs, Sentences, Words", "text", "placeholder dummy filler design text", "Placeholder text by paragraphs, sentences or words.", "words"),
 ("json-formatter", "JSON Formatter and Validator", "Format, minify and validate JSON in your browser. Points to the line and column of an error. Nothing is sent to a server.", "JSON Formatter and Validator: Beautify, Minify", "developer", "json beautify pretty print validate minify", "Format, minify and validate JSON with error positions.", "code"),
 ("base64-encoder-decoder", "Base64 Encoder and Decoder", "Encode text to Base64 or decode Base64 back to text. Handles Urdu and emoji (UTF-8) and URL-safe Base64. Runs in your browser.", "Base64 Encode and Decode Online, UTF-8 Safe", "developer", "base64 encode decode utf-8 url safe", "Encode and decode Base64 text, UTF-8 safe.", "code"),
 ("uuid-generator", "UUID Generator", "Create random version 4 UUIDs, one or up to 100 at a time, using your browser's secure random generator. Copy or download.", "UUID v4 Generator: Create Random UUIDs in Bulk", "developer", "guid unique id random identifier", "Random version 4 UUIDs, up to 100 at once.", "code"),
]

IN_LABEL = "Your text"
PH = {"case-converter": "Type or paste text here", "remove-duplicate-lines": "One item per line", "text-sorter": "One item per line", "remove-extra-spaces": "Paste text with extra spaces", "find-replace-text": "Paste your text here",
      "url-slug-generator": "Type a page title, one per line", "json-formatter": '{"name": "Knowlixa", "tools": [1, 2, 3]}', "base64-encoder-decoder": "Type text to encode, or paste Base64 to decode"}

CFG = {
 "case-converter": dict(mode="case", file="converted.txt", kicker="Writing tool", sub="Change the capitalisation of any text. Choose a style and the result updates as you type.",
    opts=lambda: row(sel("kind", "Style", [("upper", "UPPERCASE"), ("lower", "lowercase"), ("title", "Title Case"), ("sentence", "Sentence case"), ("camel", "camelCase"), ("pascal", "PascalCase"), ("snake", "snake_case"), ("kebab", "kebab-case"), ("constant", "CONSTANT_CASE")], "title")),
    steps=["Type or paste your text in the box.", "Pick a style from the list. The result appears straight away.", "Copy the result, or download it as a text file."],
    limits=["camelCase, snake_case and similar styles are applied to each line separately, so a list of names becomes a list of identifiers.", "Title Case capitalises every word. It does not follow a style guide that keeps small words such as <em>of</em> in lower case.", "Case rules apply to scripts that have letter case. Urdu and Arabic letters have no upper or lower case and stay as they are."],
    what="Changes the capitalisation of your text to the style you pick.", who="Writers, students, developers and anyone fixing text typed in the wrong case.", out="The converted text, ready to copy or download.",
    faq=[("Does it work on several lines?", "Yes. Upper, lower, title and sentence case work on the whole text. Code styles such as camelCase and snake_case convert each line on its own."), ("What is the difference between Title Case and Sentence case?", "Title Case capitalises the first letter of every word. Sentence case capitalises only the first letter of each sentence."), ("Is my text sent anywhere?", "No. The conversion runs in your browser and nothing is stored."), ("Why did my Urdu text not change?", "Urdu letters have no capital or small forms, so case conversion cannot change them. English words in the same text are converted.")]),
 "remove-duplicate-lines": dict(mode="dedupe", file="unique-lines.txt", kicker="Writing tool", sub="Paste a list and remove every repeated line. The first copy of each line is kept, in its original order.",
    opts=lambda: checks(chk("ignoreCase", "Ignore upper and lower case"), chk("trim", "Ignore spaces at the start and end", True), chk("keepBlank", "Keep blank lines")),
    steps=["Paste your list, one item per line.", "Choose whether to ignore case and surrounding spaces.", "Read how many lines were removed, then copy or download the clean list."],
    limits=["Only whole lines are compared. Two lines that differ by one character are both kept.", "The order of the lines you keep never changes.", "Very long lists depend on your device's memory, but tens of thousands of lines are normally fine."],
    what="Removes repeated lines from a list and keeps the first one of each.", who="Anyone cleaning email lists, product names, keywords, IMEI lists or any list copied from a spreadsheet.", out="A list with no repeats and a count of what was removed.",
    faq=[("Which copy of a duplicate is kept?", "The first one. Later copies are removed and the order of the remaining lines is unchanged."), ("Can it ignore capital letters?", "Yes. Tick the box to treat Apple and apple as the same line. The first spelling is the one kept."), ("Does it remove spaces inside a line?", "No. It only compares lines. To clean spaces use the Remove Extra Spaces tool."), ("Is the list uploaded?", "No. It stays in your browser.")]),
 "text-sorter": dict(mode="sort", file="sorted.txt", kicker="Writing tool", sub="Sort a list of lines alphabetically, by length or by number.",
    opts=lambda: row(sel("order", "Sort order", [("az", "A to Z"), ("za", "Z to A"), ("len", "Shortest first"), ("numeric", "By number, smallest first"), ("reverse", "Reverse the current order")], "az")) + checks(chk("ignoreCase", "Ignore upper and lower case"), chk("natural", "Natural order (item 2 before item 10)"), chk("removeBlank", "Remove blank lines")),
    steps=["Paste your list, one item per line.", "Choose the order and options.", "Copy the sorted list or download it."],
    limits=["Alphabetical order follows your browser's language rules, so accented letters sort sensibly.", "In number order, lines that do not start with a number go to the end in their original order.", "Sorting is stable: lines that compare equal keep their original order."],
    what="Sorts the lines of your text in the order you choose.", who="Anyone tidying lists: names, product lists, price lists, keywords and notes.", out="The sorted list, ready to copy or download.",
    faq=[("How does it sort numbers?", "Choose By number. It reads the number at the start of each line, so 5 comes before 40. Commas inside a number, as in 1,200, are allowed."), ("What is natural order?", "It treats digits as numbers, so item 2 comes before item 10. Without it, item 10 comes first because 1 is smaller than 2."), ("Can I sort by length?", "Yes. Choose Shortest first."), ("Is my text uploaded?", "No. Sorting happens in your browser.")]),
 "remove-extra-spaces": dict(mode="spaces", file="cleaned.txt", kicker="Writing tool", sub="Clean pasted text: collapse double spaces, trim each line and remove blank lines.",
    opts=lambda: checks(chk("collapse", "Replace repeated spaces and tabs with one space", True), chk("trimLines", "Trim spaces at the start and end of each line", True), chk("collapseBlank", "Shrink several blank lines to one", True), chk("removeBlank", "Remove all blank lines"), chk("trimAll", "Trim the whole text", True)),
    steps=["Paste your text.", "Tick the clean-ups you want. The result updates as you change them.", "Copy the result or download it."],
    limits=["The tool changes spaces and blank lines only. It does not fix spelling or punctuation.", "Spaces inside quoted code or preformatted tables will be collapsed too if the first option is on."],
    what="Removes repeated spaces, trailing spaces and blank lines from text.", who="People pasting text from PDFs, emails or web pages who need it tidy.", out="Clean text and a count of the characters removed.",
    faq=[("Does it remove line breaks?", "It can remove blank lines. Lines that contain text keep their own line break."), ("Does it also remove non-breaking spaces?", "Yes. Non-breaking and wide spaces are treated as spaces when the first option is on."), ("Will it change my words?", "No. Only spaces and blank lines are changed."), ("Is my text stored?", "No. It stays in your browser.")]),
 "find-replace-text": dict(mode="replace", file="replaced.txt", kicker="Writing tool", sub="Find a word or pattern and replace every match. See how many were changed.",
    opts=lambda: row(txt("find", "Find", "Text to find"), txt("repl", "Replace with", "Replacement (can be empty)")) + checks(chk("matchCase", "Match case"), chk("whole", "Whole words only"), chk("regex", "Use a regular expression")),
    steps=["Paste your text.", "Type what to find and what to replace it with. Leave the replacement empty to delete matches.", "Check the match count, then copy or download the result."],
    limits=["With a regular expression, $1 and $2 in the replacement refer to groups in the pattern.", "Whole words only is ignored when a regular expression is used. Add word boundaries, such as \\b, in the pattern instead.", "An invalid pattern shows an error and leaves your text unchanged."],
    what="Replaces every match of a word or pattern in your text.", who="Writers, editors and developers making the same change in many places.", out="The updated text and the number of matches replaced.",
    faq=[("Can I delete a word?", "Yes. Leave the Replace with box empty."), ("What does Use a regular expression mean?", "It lets the Find box hold a pattern, for example \\d+ to find numbers. If you are not sure, leave it off and the text is matched exactly."), ("Is it case sensitive?", "Not by default. Tick Match case to make it so."), ("Is my text sent to a server?", "No. Replacing happens in your browser.")]),
 "url-slug-generator": dict(mode="slug", file="slugs.txt", kicker="Writing tool", sub="Turn page titles into short, clean URL slugs. One slug per line.",
    opts=lambda: row(sel("sep", "Separator", [("-", "Hyphen (recommended)"), ("_", "Underscore")], "-"), num("maxLen", "Maximum length (0 = no limit)", 0, 200, 0)),
    steps=["Type or paste a title. For several slugs, put one title on each line.", "Choose a separator and, if you need one, a maximum length.", "Copy the slug and use it in your page address."],
    limits=["Only the letters A to Z and the digits 0 to 9 are kept. Accents are removed, so <em>caf\u00e9</em> becomes <em>cafe</em>.", "Urdu, Arabic and other non-Latin scripts cannot be turned into a slug. Write the title in English letters.", "A slug is only one part of good page addresses. Keep them short and do not change a live page's address without a redirect."],
    what="Turns a title into a lowercase address-friendly slug.", who="Bloggers, shop owners and developers who publish pages and need tidy addresses.", out="One slug per line, ready to paste.",
    faq=[("Hyphen or underscore?", "Use hyphens. Search engines treat a hyphen as a word separator, while an underscore joins words."), ("What happens to symbols?", "They are removed or turned into the separator. An ampersand becomes the word and."), ("Why is my slug empty?", "The title had no letters A to Z or digits. Urdu and other scripts are not converted."), ("Does a shorter slug rank better?", "There is no guarantee. Short slugs are easier to read and share, which is the real benefit.")]),
 "lorem-ipsum-generator": dict(mode="lorem", file="lorem-ipsum.txt", kicker="Writing tool", gen=True, noinput=True, sub="Create placeholder text for designs and layouts.",
    opts=lambda: row(sel("type", "Make", [("paragraphs", "Paragraphs"), ("sentences", "Sentences"), ("words", "Words")], "paragraphs"), num("count", "How many", 1, 1000, 3)) + checks(chk("classic", 'Start with "Lorem ipsum dolor sit amet"', True)),
    steps=["Choose paragraphs, sentences or words, and how many.", "Press Generate. Change an option and the text updates.", "Copy it or download it as a text file."],
    limits=["Up to 100 paragraphs or sentences, or 1,000 words, at a time.", "The same settings always give the same text, so a layout test can be repeated.", "Placeholder text should be replaced with real copy before a page is published."],
    what="Creates lorem ipsum placeholder text in the amount you ask for.", who="Designers, developers and writers who need filler text for a layout.", out="Placeholder paragraphs, sentences or words to copy or download.",
    faq=[("What is lorem ipsum?", "It is scrambled Latin-looking text used to fill a layout so people judge the design and not the wording."), ("Is the text real Latin?", "It uses words from a classical passage but in random order, so it does not make sense."), ("Can I get the same text again?", "Yes. The same settings always give the same result."), ("Does the tool send anything to a server?", "No. The text is generated in your browser.")]),
 "json-formatter": dict(mode="json", file="data.json", kicker="Developer tool", sub="Make JSON readable, shrink it, or check that it is valid. Errors show the line and column.",
    opts=lambda: row(sel("mode", "Action", [("format", "Format (pretty print)"), ("minify", "Minify"), ("validate", "Validate only")], "format"), sel("indent", "Indent", [("2", "2 spaces"), ("4", "4 spaces"), ("tab", "Tab")], "2")) + checks(chk("sortKeys", "Sort object keys A to Z")),
    steps=["Paste JSON into the box.", "Choose Format, Minify or Validate only.", "Read the result or the error message, then copy or download the JSON."],
    limits=["JSON must follow the strict standard: double quotes, no trailing commas and no comments.", "Numbers larger than 9,007,199,254,740,991 lose precision because browsers read them as floating-point numbers.", "Sorting keys changes the order of the keys in objects but never the order of array items."],
    what="Pretty-prints, minifies and validates JSON and reports where an error is.", who="Developers, testers and anyone reading data from an API or a settings file.", out="Formatted or minified JSON, or a clear error with its line and column.",
    faq=[("Is my JSON sent to a server?", "No. It is parsed in your browser. This matters if the data is private."), ("Why does it say my JSON is invalid?", "Common causes are single quotes, a trailing comma, a missing quote or a comment. The message shows the line and column of the problem."), ("What does minify do?", "It removes all spaces and line breaks so the data is as small as possible."), ("Does formatting change my data?", "No. Only the layout changes. The values stay the same, apart from the precision limit for very large numbers.")]),
 "base64-encoder-decoder": dict(mode="base64", file="base64.txt", kicker="Developer tool", sub="Encode text as Base64 or decode it back. Urdu, accents and emoji are handled correctly.",
    opts=lambda: row(sel("mode", "Action", [("encode", "Encode text to Base64"), ("decode", "Decode Base64 to text")], "encode")) + checks(chk("urlSafe", "URL-safe Base64 (uses - and _, no padding)")),
    steps=["Choose Encode or Decode.", "Type or paste your text or Base64.", "Copy the result or download it."],
    limits=["Base64 is an encoding, not encryption. Anyone can decode it, so never use it to protect a secret.", "This tool decodes to text. Decoded files such as images are not shown.", "Line breaks inside Base64 are ignored when decoding."],
    what="Converts text to Base64 and Base64 back to text, using UTF-8.", who="Developers working with APIs, tokens, data URLs and email headers.", out="The encoded or decoded text.",
    faq=[("Is Base64 encryption?", "No. It only changes how data is written. Anyone can reverse it, so it gives no security."), ("Does it work with Urdu or emoji?", "Yes. Text is converted to UTF-8 first, so all characters round-trip correctly."), ("What is URL-safe Base64?", "A variant that replaces + and / with - and _ and drops the = padding, so it can be used inside web addresses."), ("Why does decoding fail?", "The input has characters outside the Base64 set, is cut short, or decodes to binary data rather than text.")]),
 "uuid-generator": dict(mode="uuid", file="uuids.txt", kicker="Developer tool", gen=True, noinput=True, sub="Generate random version 4 UUIDs for databases, tests and identifiers.",
    opts=lambda: row(num("count", "How many (1 to 100)", 1, 100, 5)) + checks(chk("upper", "Uppercase"), chk("noHyphens", "Remove hyphens")),
    steps=["Choose how many UUIDs you need.", "Press Generate. Change an option and the list updates.", "Copy the list or download it."],
    limits=["A new set is created each time you press Generate.", "Version 4 UUIDs are random. They are not sorted by time, so they are not ideal as database keys where ordering matters.", "Randomness comes from the browser's secure random generator."],
    what="Creates random version 4 UUIDs in bulk.", who="Developers and testers who need unique identifiers.", out="A list of UUIDs to copy or download.",
    faq=[("What is a UUID?", "A 128-bit identifier written as 32 hex digits in five groups. Version 4 is made from random numbers."), ("Can two UUIDs be the same?", "It is possible in theory but the chance is so small that it is ignored in practice."), ("Is it safe to use as a secret token?", "A secure random UUID is hard to guess, but a UUID is meant to be an identifier. For secrets, use a dedicated token generator."), ("Is anything sent to a server?", "No. The values are made in your browser.")]),
}

def build(slug):
    c = CFG[slug]
    name = next(m[1] for m in META if m[0] == slug)
    parts = ['<div class="blog-hero"><div class="kicker">%s</div><h1>%s</h1><p class="sub">%s</p></div>' % (E(c["kicker"]), E(name), E(c["sub"])),
             '<div class="panel" data-tool="txt" data-mode="%s" data-file="%s">' % (c["mode"], c["file"])]
    if not c.get("noinput"):
        parts.append('<label for="in">%s</label><textarea id="in" dir="auto" placeholder="%s" spellcheck="false"></textarea>' % (IN_LABEL, E(PH.get(slug, ""))))
    parts.append(c["opts"]())
    if c.get("gen"): parts.append('<div class="kx-bar"><button class="btn main" id="gen" type="button">Generate</button></div>')
    parts.append('<div id="err" class="kx-err" role="alert" hidden></div><label for="out" style="margin-top:14px">Result</label><textarea id="out" readonly dir="auto"></textarea><p class="hint" id="info" role="status"></p>')
    bar = '<button class="btn main" id="copy" type="button" disabled>Copy result</button><button class="btn alt" id="dl" type="button" disabled>Download</button>'
    if not c.get("noinput"): bar += '<button class="btn alt" id="use" type="button" disabled>Use result as input</button><button class="btn alt" id="clear" type="button">Clear</button>'
    parts.append('<div class="kx-bar">%s</div><p class="kx-privacy">Your text stays in your browser. It is not saved or sent anywhere.</p></div>' % bar)
    parts.append("<h2>How to use it</h2><ol>" + "".join("<li>%s</li>" % s for s in c["steps"]) + "</ol>")
    parts.append("<h2>Limits to know about</h2><ul>" + "".join("<li>%s</li>" % s for s in c["limits"]) + "</ul>")
    return "".join(parts), c["faq"]

TOOLS = [(m[0], m[1], m[2], m[3]) for m in META]
CAT = {m[0]: m[4] for m in META}
KEYWORDS = {m[0]: m[5] for m in META}
ONE = {m[0]: m[6] for m in META}
TICON = {m[0]: m[7] for m in META}
GUIDE = {s: (c["what"], c["who"], c["steps"], c["out"]) for s, c in CFG.items()}
