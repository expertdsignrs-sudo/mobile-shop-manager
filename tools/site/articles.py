# One entry per blog article, newest first. "write today's blog" = add a new dict at the top, then run: python3 tools/site/blog.py
CATEGORIES = [
    ('pta-updates', 'PTA Updates', 'PTA registration, IMEI checks, duties and tax changes for phones in Pakistan.'),
    ('mobile-technology', 'Mobile Technology', 'How phone technology works, explained plainly.'),
    ('android-tips', 'Android Tips', 'Settings, fixes and habits that make Android phones work better.'),
    ('mobile-phones', 'Mobile Phones', 'Phone launches, prices and buying advice for Pakistan.'),
    ('ai-tools', 'AI Tools', 'What AI tools can and cannot do for everyday work, including phone shops.'),
    ('software-technology', 'Software and Technology', 'Apps, software and technology for small businesses.'),
    ('tutorials-guides', 'Tutorials and Guides', 'Step-by-step guides, including how to use Mobile Shop Manager.'),
    ("mobile-shop-management", "Mobile Shop Management", "Running a phone shop day to day: stock, staff, customers and routines."),
    ("imei-inventory", "IMEI & Inventory", "Tracking every phone by IMEI, PTA checks and keeping stock records right."),
    ("accounting-profit", "Accounting & Profit", "Pricing, margins, udhaar, expenses and knowing what you really earn."),
    ("business-tips", "Business Tips", "Practical ideas for selling more and wasting less in a phone shop."),
    ("software-guides", "Software Guides", "How to get the most from Mobile Shop Manager and other shop software."),
]

ARTICLES = [

    {
        "slug": "ai-for-phone-shops-what-it-can-and-cannot-do",
        "category": "ai-tools",
        "lang": "en",
        "alt": "",
        "date": "2026-12-16",
        "date_human": "16 December 2026",
        "main_keyword": "AI for phone shops",
        "keywords": ["AI for phone shops", "ChatGPT for mobile shop", "AI for small shop owners", "can AI manage shop stock", "AI customer replies WhatsApp", "AI mistakes small business"],
        "title": "AI for Phone Shops: What It Can and Cannot Do",
        "desc": "AI for phone shops: where ChatGPT saves time (ads, replies, wording) and where your stock, IMEI and money records must stay in your own hands.",
        "h1": "AI for Phone Shops: What It Can Do, and What Your Records Must Do",
        "card": "Where AI saves a phone shop time, where it can quietly cost you money, and a simple rule for telling the two apart.",
        "img": "/img/ledger.webp",
        "img_alt": "A customer ledger in Mobile Shop Manager listing each sale and payment with a running balance and WhatsApp reminder buttons (sample data)",
        "infographic": {"src": "/img/ai-vs-records.svg", "w": 700, "h": 690, "alt": "Two columns. Let AI help with phone ads, customer replies, translating messages and polite reminder wording. Keep in your records stock and IMEI numbers, customer and supplier balances, cost, profit and cash, and PTA and tax status.", "caption": "A simple rule: AI writes, your records decide."},
        "intro": "Everyone is telling shop owners to use AI, and it really can save time. But <strong>AI for phone shops</strong> works best when you know where to stop. AI is good with words: ads, replies, translations. It is not a source of truth for your stock, your balances or your tax status, and a confident wrong answer can cost real money. This guide shows what to hand to AI, what to keep in your own records, and how to use it without leaking your customers' details.",
        "body": """
<h2>Where AI helps a phone shop</h2>
<p>AI tools such as ChatGPT are strong at turning rough notes into clear text. That fits several jobs in a shop.</p>
<ul>
<li><strong>Phone ads.</strong> Give it the real details of the phone and ask for a short ad. Our guide to the <a href="/blog/phone-listing-description-ai-prompts.html">phone listing description</a> has copy-ready prompts.</li>
<li><strong>Customer replies.</strong> Draft a polite answer to "last price?" or "is it PTA approved?", then edit it before you send.</li>
<li><strong>Translating and tidying.</strong> Turn a rushed Urdu or Roman Urdu message into clean English, or the other way round.</li>
<li><strong>Wording for reminders.</strong> Ask for a firm but friendly way to remind a customer about a payment.</li>
</ul>
<p>In every case you read the result before anyone else does. AI writes the first draft. You are the editor.</p>

<h2>Where AI should not be your source</h2>
<h3>Stock and IMEI numbers</h3>
<p>An AI chat does not know what is on your shelf. If you ask it, it may still answer. Salesforce explains that generative AI can return incorrect information and present it as correct, and that a language model is not a source of truth: when it lacks an answer, it may guess. Your stock list, with each phone's IMEI, must come from your own records.</p>
<h3>Balances, cost and profit</h3>
<p>What a customer owes, what you paid a supplier and what you earned this month are facts that live in your records. Do not ask a chatbot to work them out from memory. Record each sale and payment as it happens, so the balance is always the sum of real entries.</p>
<h3>PTA and tax status</h3>
<p>Rules, rates and registration status change, and AI can repeat old or invented numbers. Check the official PTA and FBR sources, as explained in our <a href="/blog/pta-tax-imei-check-pakistan-phone-shops.html">PTA tax and IMEI check guide</a>.</p>

<h2>Protect your customers' details</h2>
<p>Bitdefender's guide to AI chatbot mistakes lists habits that expose small-business data. Three matter most for a phone shop:</p>
<ul>
<li><strong>Uploading customer data.</strong> Names, phone numbers and invoices are not needed to write a reply. Remove identifying details first.</li>
<li><strong>Assuming the chat is private.</strong> You are using an online service with its own privacy policy, and chats may be stored.</li>
<li><strong>Sharing more than the task needs.</strong> Bitdefender suggests asking: does the AI tool really need this information to do the job?</li>
</ul>
<p>It also warns about fake AI apps and extensions that steal logins, and says to download AI apps only from official app stores.</p>

<h2>Three safe prompts to copy</h2>
<p>Notice the placeholders. You fill in the real name only in your own message, never in the chat.</p>
<h3>1. A reply to a price question</h3>
<pre>Write a short, polite WhatsApp reply in simple English.
A customer asks for the last price of a [brand and model].
Our price is [price]. We can lower it by [amount] if they visit the shop today.
Do not mention any feature that is not listed here.</pre>
<h3>2. A payment reminder</h3>
<pre>Write a friendly payment reminder in simple Roman Urdu, under 40 words.
The customer is [CUSTOMER]. The amount due is [AMOUNT].
Be polite and clear. Do not threaten.</pre>
<h3>3. A staff rule sheet</h3>
<pre>Write a one-page AI rule sheet for a small phone shop.
Include: which tools staff may use, what information must never be pasted
(customer names, numbers, IMEIs, prices from suppliers), and when a person
must check the AI's answer before it is sent.</pre>
<p>That last prompt follows Bitdefender's advice to give staff a short guide instead of letting each person choose their own tool and habits.</p>

<h2>What good records look like</h2>
<p>AI can write the words around a payment, but the amount must come from the ledger. In Mobile Shop Manager, each customer's ledger lists every sale and payment with a running balance, and has WhatsApp reminder buttons in Urdu and English. The screenshot above shows sample data. The app does not use AI, and it keeps shop records on your own phone. <a href="/#download">Download the app</a> or read the <a href="/questions.html">questions and answers</a>.</p>

<h2>A simple rule to remember</h2>
<p><strong>AI writes. Your records decide.</strong> If the answer is a fact about your shop, such as what is in stock, who owes what or what you earned, it comes from your records. If it is wording, AI can help, and you check it.</p>
""",
        "faq": [
            ("Can AI manage my phone shop stock?", "It should not be your stock record. AI can state false details confidently, and a chat does not know what is on your shelf. Keep each phone's IMEI, cost and status in your own stock records."),
            ("What can I safely use ChatGPT for in a phone shop?", "Drafting ads, customer replies, translations and reminder wording from facts you supply. Read and edit every result before it is used."),
            ("Is it safe to paste customer names and numbers into an AI chat?", "Bitdefender advises removing identifying details and sharing only what the task needs. Use placeholders such as [CUSTOMER] and fill in the real details in your own message."),
            ("Does Mobile Shop Manager use AI?", "No. It keeps your stock, IMEI records, ledgers and reports on your own phone and does not send shop records anywhere."),
        ],
        "sources": [
            ("Bitdefender: 10 AI chatbot mistakes that can expose your small business data (4 Aug 2026)", "https://www.bitdefender.com/en-us/blog/hotforsecurity/ai-chatbot-business-data-mistakes"),
            ("Salesforce: Generative AI hallucinations (updated 13 Feb 2025)", "https://www.salesforce.com/blog/generative-ai-hallucinations/"),
        ],
        "social": {"headline": "AI writes. Your records decide.", "text": "Where AI saves a phone shop time, and where it can quietly cost you money. Three safe prompts inside: https://knowlixa.com/blog/ai-for-phone-shops-what-it-can-and-cannot-do.html", "tags": "#PhoneShop #AIForBusiness #MobileShop #SmallBusiness #MobileShopManager"},
    },
{
 "slug": "phone-listing-description-ai-prompts", "category": "ai-tools",
 "infographic": {"src": "/img/listing-checklist.svg", "w": 1200, "h": 380, "alt": "Checklist: check specs, remove extra features, use real photos, confirm PTA status.", "caption": "Run this checklist before you post any phone ad."},
 "lang": "en", "alt": "",
 "date": "2026-12-15",
 "date_human": "15 December 2026",
 "main_keyword": "phone listing description",
 "keywords": ["phone listing description", "AI prompts for phone ads", "how to write a used phone ad", "ChatGPT for phone shop", "OLX phone ad", "WhatsApp status phone sale", "sell used phone online"],
 "title": "Phone Listing Description: AI Prompts for OLX and WhatsApp",
 "desc": "Write a better phone listing description with AI. Copy-ready prompts for OLX, Facebook and WhatsApp status, plus a checklist so the ad stays honest.",
 "h1": "Phone Listing Description: AI Prompts for OLX, Facebook and WhatsApp Status",
 "card": "Copy-ready AI prompts that turn your phone's real details into a clear ad, and a checklist to keep AI from inventing specs.",
 "img": "/img/stock.webp",
 "img_alt": "The Stock screen of Mobile Shop Manager showing phones with their details and price",
 "intro": "Most phone ads are three words and a price. A clear <strong>phone listing description</strong> gets more serious messages and fewer time-wasters, and AI can write it in seconds. The catch is that AI writes confidently even when it is wrong, so the facts must come from you. This guide gives prompts you can copy for OLX, Facebook and WhatsApp status, and a checklist to keep every ad honest.",
 "body": """
<h2>The one rule: you supply the facts</h2>
<p>Shopify's guide to ChatGPT prompts says to give the model the product's key features and a target length, and to verify facts before publishing, because AI can state false details confidently. For phones this matters twice over. If you do not tell the AI the storage, condition and battery health, it may make them up, and a wrong spec in your ad becomes your problem.</p>

<h2>What to collect before you write the prompt</h2>
<ul>
<li>Brand, model and colour.</li>
<li>Storage and RAM, exactly as shown in the phone's settings.</li>
<li>Condition: screen, body, any scratches, any repairs.</li>
<li>Battery health, if the phone shows it.</li>
<li>What is in the box: charger, box, receipt, case.</li>
<li>PTA status, checked on the official source. If you are not sure, say so in the ad or leave it out.</li>
<li>Your price and whether it is negotiable.</li>
</ul>
<p>If your stock list already holds these details, copy them from there. Keep the full IMEI out of public ads. Share it only with a serious buyer who asks.</p>

<h2>Prompt 1: a clear ad for OLX or Facebook</h2>
<pre>Write a phone ad of about 100 words in simple English.
Use only the facts below. Do not add any spec, feature or claim that is not listed.
Phone: [brand and model], [colour]
Storage/RAM: [storage] / [RAM]
Condition: [describe screen, body, repairs]
Battery health: [percentage or "not checked"]
In the box: [items]
Price: [amount], [negotiable or fixed]
End with: "Message me to see the phone in person."</pre>

<h2>Prompt 2: a short WhatsApp status</h2>
<pre>Turn the ad below into a WhatsApp status of at most 30 words.
Keep the model, storage, condition and price. Do not add anything new.
[paste your ad]</pre>

<h2>Prompt 3: honest answers to common questions</h2>
<pre>A buyer asks: "[question]". My phone details are: [facts].
Write a polite reply of two sentences. If the details do not answer the question, say I will check and get back.</pre>
<p>The last line stops the AI from guessing.</p>

<div class="note"><p><strong>Privacy:</strong> Bitdefender's small-business guide to ChatGPT advises not to share sensitive business or customer data, such as names, addresses or payment details, and to use placeholders instead. For a phone shop, that means no customer names or phone numbers, and no IMEI lists, in a public AI chat.</p></div>

<h2>Checklist before you post</h2>
<ol>
<li>Read the ad and check every number against the phone in your hand.</li>
<li>Remove any feature you did not give the AI. AI likes to add "fast charging" or "great camera" on its own.</li>
<li>Check the price is the one you want to honour.</li>
<li>Use real photos of this exact phone.</li>
<li>Confirm PTA status on the official source before you write anything about it.</li>
<li>If the result is weak, ask the AI to revise it, as Shopify suggests, instead of starting over.</li>
</ol>

<h2>Where the details come from</h2>
<p>AI can write the words, but it cannot remember what each phone cost you, who it came from, or which phones are still unsold. <a href="/#features">Mobile Shop Manager</a> keeps each phone's <strong>IMEI in stock</strong> with its cost, price and status, plus a <strong>credit ledger</strong> and <strong>profit</strong> reports, so the facts you paste into a prompt are already in one place. It does not write ads for you. It is a free Android app, and you need an account we have approved to sign in. See the <a href="/#download">download section</a> or <a href="/account/">ask for an account</a>.</p>

<h2>Summary</h2>
<ul>
<li>Give the AI facts and tell it not to add anything else.</li>
<li>Use one prompt for the full ad and one to shorten it for WhatsApp status.</li>
<li>Check every spec, price and PTA claim before posting.</li>
<li>Keep customer data and full IMEI numbers out of public AI chats.</li>
</ul>
""",
 "faq": [
  ("Can ChatGPT write a phone ad for me?", "Yes. Give it the real details of the phone and tell it to use only those facts. Then check every spec and price yourself, because AI can state false details confidently."),
  ("What should I put in a phone listing description?", "Brand and model, storage and RAM, condition, battery health if known, what is in the box, price, and PTA status confirmed from the official source."),
  ("Is it safe to paste customer details into ChatGPT?", "Bitdefender advises not sharing sensitive business or customer data, such as names, addresses or payment details, and using placeholders instead."),
  ("Does Mobile Shop Manager write phone ads?", "No. It keeps each phone's IMEI, cost, price and status in one place so you can copy the facts into your ad."),
 ],
 "sources": [
  ("Shopify: ChatGPT prompts (27 Aug 2026)", "https://www.shopify.com/blog/chatgpt-prompts"),
  ("Bitdefender: How to Use ChatGPT for Your Small Business, What to Know and Where to Start (13 Aug 2025)", "https://www.bitdefender.com/en-us/blog/hotforsecurity/how-to-use-chatgpt-for-your-small-business-what-to-know-and-where-to-start"),
 ],
 "social": {
  "headline": "Stop posting phone ads with three words and a price.",
  "text": "Copy-ready AI prompts for OLX, Facebook and WhatsApp status, plus a checklist so AI never invents a spec: https://knowlixa.com/blog/phone-listing-description-ai-prompts.html",
  "tags": "#PhoneShop #ChatGPT #OLX #MobileShop #MobileShopManager",
 },
},
{
 "slug": "phone-shop-pricing-iphone-18-pro-pixel-11", "category": "mobile-phones",
 "infographic": {"src": "/img/pricing-routine.svg", "w": 1400, "h": 380, "alt": "Diagram of five steps: record the full cost, set a margin, reprice when cost changes, watch slow stock, check IMEI and tax.", "caption": "A five-step pricing routine for a small phone shop."},
 "lang": "en", "alt": "naye-phone-ki-qeemat-dukan-stock-guide",
 "date": "2026-12-15",
 "date_human": "15 December 2026",
 "main_keyword": "phone shop pricing",
 "keywords": ["phone shop pricing", "how to price phones in a shop", "iPhone 18 Pro price", "Pixel 11 price", "phone prices rising 2026", "phone shop stock planning", "mobile shop profit margin"],
 "title": "Phone Shop Pricing in the iPhone 18 Pro and Pixel 11 Era",
 "desc": "Phone shop pricing when new phones cost more: launch prices of iPhone 18 Pro and Pixel 11, why memory costs matter, and how to protect your margin.",
 "h1": "Phone Shop Pricing in the iPhone 18 Pro and Pixel 11 Era: How to Stock and Protect Your Margin",
 "card": "New flagships cost more. What the launch prices say, why memory costs matter, and a simple way for a small shop to price and stock.",
 "img": "/img/reports.webp",
 "img_alt": "The Reports screen of Mobile Shop Manager",
 "intro": "The newest flagships cost more than last year's. For a small shop that makes <strong>phone shop pricing</strong> harder: you buy at a higher price, customers compare online, and one slow phone ties up a lot of cash. This guide uses published launch prices and one analyst report to show what changed, then gives a simple routine to price and stock without guessing.",
 "body": """
<h2>What the launch prices show</h2>
<ul>
<li><strong>Pixel 11 (August 2026).</strong> TechCrunch reports that the Pixel 11 starts at $899 in the US, $100 more than the Pixel 10, and the base storage is now 256GB. The Pixel 11 Pro starts at $1,099 against $999 for the Pixel 10 Pro.</li>
<li><strong>iPhone 18 Pro (September 2026).</strong> Daily Pakistan reports that Apple raised both Pro models by $100: the 256GB iPhone 18 Pro starts at $1,199 and the 256GB Pro Max at $1,299.</li>
</ul>
<p>Both prices went up. For a shop, the lesson is not the exact number but the direction: the cost of one flagship in your stock is higher, so a mistake costs more.</p>

<h2>Why memory costs matter</h2>
<p>9to5Google, reporting on Counterpoint Research (April 2026), says rising memory and storage costs make smartphone price hikes in 2026 &ldquo;inevitable&rdquo;. The report says entry-level phones under $200 are hit hardest, because memory and storage can be about 43% of the bill of materials in one example model. For flagships above $800 it estimates the bill of materials could rise by $100 to $150 in the second quarter of 2026. These are Counterpoint's estimates and examples, not prices you can quote to a customer.</p>
<p>What it means for a shop: budget phones may get more expensive too, so the stock you bought last month can be worth more or less than you think. You need to know what each phone cost you and when you bought it.</p>

<h2>A real example: estimates are not prices</h2>
<p>Before the iPhone 18 Pro reached Pakistan, Daily Pakistan published an estimate of about Rs582,000 for the 18 Pro after PTA charges. It said clearly that the PTA figure was an estimate, not an official tariff. When Mercantile launched the phone officially on 25 September, ProPakistani reported starting prices of Rs565,000 (18 Pro) and Rs605,000 (Pro Max), with a two-year warranty and PTA approval. The lesson: do not quote a customer an estimate. Use a confirmed price and check the official source.</p>

<h2>A simple pricing routine for a small shop</h2>
<ol>
<li><strong>Write the full cost of every phone.</strong> Purchase price, plus any tax, shipping or repair you paid.</li>
<li><strong>Set the margin you need.</strong> Selling price = cost + the profit you want. Pick a minimum you will not go below.</li>
<li><strong>Reprice when your cost changes.</strong> If a new batch costs more, the old price may no longer protect your margin.</li>
<li><strong>Watch slow stock.</strong> A flagship that sits for weeks ties up cash. Decide in advance how long you will wait before you lower the price.</li>
<li><strong>Buy fewer flagships, more often.</strong> With higher prices, a smaller order lowers the risk.</li>
<li><strong>Check the IMEI and tax status</strong> on the official source before you buy or sell.</li>
</ol>

<h2>Keeping the numbers in one place</h2>
<p><a href="/#features">Mobile Shop Manager</a> keeps each phone's <strong>IMEI in stock</strong> with its cost and selling price, and the reports show your <strong>profit</strong>. A <strong>credit ledger</strong> tracks what customers owe. The app does not set prices or check tax status for you; it keeps your records so you can decide. It is a free Android app, and you need an account we have approved to sign in. See the <a href="/#download">download section</a> or <a href="/account/">ask for an account</a>.</p>

<h2>Summary</h2>
<ul>
<li>Pixel 11 and iPhone 18 Pro both launched $100 higher than their predecessors, according to the reports above.</li>
<li>Analysts expect memory costs to push phone prices up in 2026, with budget phones hit hardest.</li>
<li>Never quote an estimate. Use confirmed prices and official sources.</li>
<li>Track cost, margin and slow stock for every phone.</li>
</ul>
""",
 "faq": [
  ("How much did the Pixel 11 price go up?", "TechCrunch reported in August 2026 that the Pixel 11 starts at $899 in the US, $100 more than the Pixel 10, with 256GB base storage. The Pixel 11 Pro starts at $1,099 against $999."),
  ("What is the iPhone 18 Pro price in Pakistan?", "ProPakistani reported on 25 September 2026 that Mercantile launched it officially at Rs565,000 for the 18 Pro and Rs605,000 for the Pro Max. Check the distributor or official source for today's price."),
  ("Why are phone prices going up in 2026?", "9to5Google, reporting on Counterpoint Research, says rising memory and storage costs make price hikes in 2026 inevitable, with entry-level phones hit hardest. These are analyst estimates."),
  ("Does Mobile Shop Manager set my prices?", "No. It stores each phone's IMEI, cost and selling price and shows profit in reports. You decide the price."),
 ],
 "sources": [
  ("Daily Pakistan: iPhone 18 Pro, 18 Pro Max expected price, PTA taxes in Pakistan (10 Sep 2026)", "https://en.dailypakistan.com.pk/10-Sep-2026/iphone-18-pro-18-pro-max-expected-price-pta-taxes-in-pakistan"),
  ("ProPakistani: Mercantile launches iPhone 18 Pro and iPhone 18 Pro Max officially in Pakistan (25 Sep 2026)", "https://propakistani.pk/2026/09/25/mercantile-launches-iphone-18-pro-and-iphone-18-pro-max-officially-in-pakistan/"),
  ("TechCrunch: Google unveils Pixel 11 lineup (12 Aug 2026)", "https://techcrunch.com/2026/08/12/google-unveils-pixel-11-lineup-new-airtag-rival-and-gemini-features-at-made-by-google-2026/"),
  ("9to5Google: Smartphone price hikes report, citing Counterpoint Research (2 Apr 2026)", "https://9to5google.com/2026/04/02/smartphone-price-hikes-report/"),
 ],
 "social": {
  "headline": "New flagships cost more. Is your shop pricing for it?",
  "text": "iPhone 18 Pro and Pixel 11 both launched $100 higher. A simple routine to price and stock phones without guessing: https://knowlixa.com/blog/phone-shop-pricing-iphone-18-pro-pixel-11.html",
  "tags": "#PhoneShop #iPhone18Pro #Pixel11 #MobileShop #MobileShopManager",
 },
},
{
 "slug": "naye-phone-ki-qeemat-dukan-stock-guide", "category": "mobile-phones",
 "lang": "ur-Latn", "alt": "phone-shop-pricing-iphone-18-pro-pixel-11",
 "date": "2026-12-15",
 "date_human": "15 December 2026",
 "main_keyword": "naye phone ki qeemat",
 "keywords": ["naye phone ki qeemat", "iphone 18 pro price in pakistan", "pixel 11 price", "mobile shop stock kaise khareedein", "phone ka munafa", "mobile shop pricing", "آئی فون 18 پرو"],
 "title": "Naye Phone Ki Qeemat Aur Dukan Ka Stock: Aasan Guide",
 "desc": "Naye phone ki qeemat barh rahi hai. iPhone 18 Pro aur Pixel 11 ke launch rate, aur dukan mein stock aur rate tay karne ka aasan tareeqa.",
 "h1": "Naye Phone Ki Qeemat Barh Rahi Hai: Dukan Mein Stock Aur Rate Kaise Tay Karein",
 "card": "iPhone 18 Pro aur Pixel 11 ke launch rate kya kehte hain, aur dukandar ko stock aur qeemat kaise tay karni chahiye.",
 "img": "/img/reports.webp",
 "img_alt": "Mobile Shop Manager ki Reports screen",
 "intro": "Naye flagship phone pichle saal se mehnge aaye hain. Is liye <strong>naye phone ki qeemat</strong> tay karna dukandar ke liye mushkil ho gaya hai: khareed mehngi, customer online rate dekh kar aata hai, aur ek rukka hua phone bohat saara paisa phansa deta hai. Is article mein chhapi hui qeematon aur ek analyst report se dekhte hain ke kya badla, phir stock aur rate tay karne ka aasan tareeqa.",
 "body": """
<h2>Launch qeematein kya batati hain</h2>
<ul>
<li><strong>Pixel 11 (August 2026).</strong> TechCrunch ke mutabiq Pixel 11 America mein $899 se shuru hota hai, yani Pixel 10 se $100 zyada, aur base storage ab 256GB hai. Pixel 11 Pro $1,099 se shuru hota hai, jabke Pixel 10 Pro $999 tha.</li>
<li><strong>iPhone 18 Pro (September 2026).</strong> Daily Pakistan ke mutabiq Apple ne dono Pro model $100 mehnge kiye: 256GB iPhone 18 Pro $1,199 aur Pro Max $1,299 se shuru hota hai.</li>
</ul>
<p>Dono ki qeemat barhi hai. Dukandar ke liye asal baat number nahi, rukh hai: stock mein ek flagship ki laagat zyada hai, is liye ghalti ka nuqsan bhi zyada hai.</p>

<h2>Memory ki laagat kyun ahem hai</h2>
<p>9to5Google ne April 2026 mein Counterpoint Research ki report ka hawala diya, jis ke mutabiq memory aur storage ki barhti laagat se 2026 mein phone ki qeemat barhna \"na-guzeer\" hai. Report ke mutabiq $200 se sasta (entry-level) phone sab se zyada mutassir hota hai, kyunke ek misali model mein memory aur storage bill of materials ka taqreeban 43% hain. $800 se upar ke flagship ke liye report ka andaza hai ke dosri timahi 2026 mein laagat $100 se $150 barh sakti hai. Yeh Counterpoint ke andaze aur misalein hain, customer ko batane wali qeematein nahi.</p>
<p>Dukan ke liye matlab: sasta phone bhi mehnga ho sakta hai, is liye pichle mahine ka stock aap ke andaze se zyada ya kam qeemat ka ho sakta hai. Har phone ki laagat aur khareed ki tareekh yaad honi chahiye.</p>

<h2>Misal: andaza qeemat nahi hota</h2>
<p>iPhone 18 Pro Pakistan aane se pehle Daily Pakistan ne PTA charges ke baad taqreeban Rs582,000 ka andaza chhapa tha, aur saaf likha tha ke PTA ki raqam andaza hai, official tariff nahi. 25 September ko Mercantile ne official launch kiya to ProPakistani ke mutabiq shuruaati qeemat 18 Pro ki Rs565,000 aur Pro Max ki Rs605,000 thi, do saal ki warranty aur PTA approval ke saath. Sabaq: customer ko andaza na batayein. Tasdeeq shuda qeemat batayein aur official source dekh lein.</p>

<h2>Chhoti dukan ke liye aasan tareeqa</h2>
<ol>
<li><strong>Har phone ki poori laagat likhein.</strong> Khareed ki qeemat, aur tax, kiraya ya marammat ka jo kharcha hua.</li>
<li><strong>Munafa tay karein.</strong> Bechne ki qeemat = laagat + wo munafa jo chahiye. Ek kam az kam hadd rakhein jis se neeche na jayein.</li>
<li><strong>Laagat badle to rate dobara dekhein.</strong> Naya maal mehnga aya to purana rate munafa nahi bachayega.</li>
<li><strong>Rukka hua stock dekhein.</strong> Jo flagship hafton para rahe wo cash phansa deta hai. Pehle se tay kar lein ke kitna intezar kar ke rate kam karna hai.</li>
<li><strong>Kam flagship, baar baar khareedein.</strong> Qeemat zyada ho to chhota order risk kam karta hai.</li>
<li><strong>Khareedne ya bechne se pehle IMEI aur tax status</strong> official source se check karein.</li>
</ol>

<h2>Sab hisaab ek jagah</h2>
<p><a href="/#features">Mobile Shop Manager</a> har phone ka <strong>IMEI stock</strong> mein laagat aur bechne ki qeemat ke saath rakhta hai, aur reports mein <strong>munafa</strong> dikhata hai. <strong>Udhaar ledger</strong> se customer ka baqaya yaad rehta hai. App rate tay nahi karta aur tax status check nahi karta; yeh aap ka record rakhta hai taake faisla aap kar saken. Android ke liye free hai aur sign in ke liye humare approve kiye hue account ki zaroorat hoti hai. <a href="/#download">Download ka safha</a> dekhein ya <a href="/account/">account ke liye request</a> karein.</p>

<h2>Khulasa</h2>
<ul>
<li>Reports ke mutabiq Pixel 11 aur iPhone 18 Pro dono $100 mehnge launch hue.</li>
<li>Analysts ke andaze mein 2026 mein memory ki laagat se phone mehnge hongay, sasta phone sab se zyada.</li>
<li>Andaza qeemat na batayein. Tasdeeq shuda qeemat aur official source istemal karein.</li>
<li>Har phone ki laagat, munafa aur rukka hua stock dekhte rahein.</li>
</ul>
""",
 "faq": [
  ("Pixel 11 ki qeemat kitni barhi?", "TechCrunch ke mutabiq August 2026 mein Pixel 11 America mein $899 se shuru hua, yani Pixel 10 se $100 zyada, aur base storage 256GB hai. Pixel 11 Pro $1,099 se shuru hota hai."),
  ("Pakistan mein iPhone 18 Pro ki qeemat kitni hai?", "ProPakistani ne 25 September 2026 ko likha ke Mercantile ne official launch par 18 Pro Rs565,000 aur Pro Max Rs605,000 se shuru kiya. Aaj ki qeemat distributor ya official source se dekhein."),
  ("2026 mein phone mehnge kyun ho rahe hain?", "9to5Google ne Counterpoint Research ke hawale se likha ke memory aur storage ki barhti laagat se 2026 mein qeemat barhna na-guzeer hai, aur sasta phone sab se zyada mutassir hoga. Yeh analyst ke andaze hain."),
  ("Kya Mobile Shop Manager rate tay karta hai?", "Nahi. Yeh har phone ka IMEI, laagat aur bechne ki qeemat rakhta hai aur reports mein munafa dikhata hai. Rate aap tay karte hain."),
 ],
 "sources": [
  ("Daily Pakistan: iPhone 18 Pro, 18 Pro Max expected price, PTA taxes in Pakistan (10 Sep 2026)", "https://en.dailypakistan.com.pk/10-Sep-2026/iphone-18-pro-18-pro-max-expected-price-pta-taxes-in-pakistan"),
  ("ProPakistani: Mercantile launches iPhone 18 Pro and iPhone 18 Pro Max officially in Pakistan (25 Sep 2026)", "https://propakistani.pk/2026/09/25/mercantile-launches-iphone-18-pro-and-iphone-18-pro-max-officially-in-pakistan/"),
  ("TechCrunch: Google unveils Pixel 11 lineup (12 Aug 2026)", "https://techcrunch.com/2026/08/12/google-unveils-pixel-11-lineup-new-airtag-rival-and-gemini-features-at-made-by-google-2026/"),
  ("9to5Google: Smartphone price hikes report, citing Counterpoint Research (2 Apr 2026)", "https://9to5google.com/2026/04/02/smartphone-price-hikes-report/"),
 ],
 "social": {
  "headline": "Naya phone mehnga, kya aap ki dukan ka rate tayyar hai?",
  "text": "iPhone 18 Pro aur Pixel 11 dono $100 mehnge launch hue. Stock aur rate tay karne ka aasan tareeqa: https://knowlixa.com/blog/naye-phone-ki-qeemat-dukan-stock-guide.html",
  "tags": "#iPhone18Pro #Pixel11 #MobileShop #Pakistan #MobileShopManager",
 },
},
{
 "slug": "pta-tax-imei-check-pakistan-phone-shops", "hero_alt": "A smartphone on a shop counter with a magnifying glass, a barcode label and a gold shield with a checkmark, showing an IMEI and PTA check", "category": "pta-updates",
 "infographic": {"src": "/img/pta-roles.svg", "w": 1000, "h": 340, "alt": "Diagram: the IMEI identifies the phone, PTA registers it through DIRBS, and the FBR charges and collects the tax.", "caption": "Who does what, based on the ProPakistani report of August 2026."},
 "lang": "en", "alt": "pta-tax-imei-check-kaise-karein",
 "date": "2026-12-14",
 "date_human": "14 December 2026",
 "main_keyword": "PTA tax IMEI check",
 "keywords": ["PTA tax IMEI check", "how to check PTA tax Pakistan", "check IMEI before buying phone Pakistan", "PTA approved phone check", "DIRBS registration", "mobile shop record keeping", "FBR mobile phone tax"],
 "title": "PTA Tax IMEI Check in Pakistan: A Guide for Phone Shops",
 "desc": "PTA tax IMEI check in Pakistan: what a phone shop should verify before buying or selling a phone, who charges the tax, and how to keep IMEI records.",
 "h1": "PTA Tax IMEI Check in Pakistan: A Practical Guide for Mobile Phone Shops",
 "card": "What to verify before you buy or sell a phone in Pakistan, who charges the tax, and how to keep an IMEI record that protects your shop.",
 "img": "/img/stock.webp",
 "img_alt": "The Stock screen of Mobile Shop Manager listing phones with their IMEI and price",
 "intro": "Every phone shop in Pakistan hears the same question sooner or later: \"Is this phone PTA approved? Has the tax been paid?\" Without a habit of <strong>PTA tax IMEI check</strong>, one wrong phone can cost a shop money and its good name. This guide explains in plain English what to check, who is responsible for what, and how to keep an IMEI record. It is useful for shop owners, for overseas Pakistanis who buy phones for family, and for anyone who wants to understand how phone registration works in Pakistan.",
 "body": """
<h2>How PTA, FBR and the IMEI fit together</h2>
<p>A phone is identified by its <strong>IMEI number</strong>. PTA runs the registration system, called DIRBS. According to a ProPakistani report of August 2026, a PTA official told a Senate committee that PTA does not charge mobile phone tax. The <strong>FBR</strong> charges and collects it, and the FBR sets a phone's tax through its IMEI.</p>
<p>The same report says the registration system does not tell new and used phones apart for tax purposes. For a shop the point is simple: <strong>the phone's IMEI must be registered in the right category and its tax must be paid.</strong></p>

<h2>What to check before you buy or sell a phone</h2>
<ul>
<li><strong>Write down the IMEI.</strong> Dial <code>*#06#</code> to see it on the phone. It should match the box and the label on the device.</li>
<li><strong>Check the status on PTA's official website or official channel.</strong> The way to check can change, so confirm the current method on the official PTA site.</li>
<li><strong>Look at the category.</strong> A PTA advisory reported by The News in February 2025 said a phone should be registered under the correct CNIC or passport category.</li>
<li><strong>Pay tax only through authorised banking channels.</strong> The same advisory warned about fraudulent intermediaries.</li>
<li><strong>Keep the box and accessories complete.</strong> It helps the buyer trust that the phone is genuine.</li>
</ul>
<div class="note"><p><strong>Important:</strong> tax amounts, deadlines (for example a 60-day window) and rules change. Confirm any number or date with the official FBR and PTA websites before you quote it to a customer.</p></div>

<h2>Instalments for PTA tax</h2>
<p>A ProPakistani report of 23 June 2026 said the Finance Bill 2026-27 allows PTA tax on imported phones to be paid in instalments. According to the report, the procedure was still to be notified and all instalments had to be paid before the end of the financial year in which the phone was imported. <strong>Check how this works today before you promise it to a customer.</strong></p>

<h2>Why a shop needs its own IMEI record</h2>
<p>A customer returns a month later and says the phone has a problem or the network stopped working. If you cannot show when you bought the phone, from whom, and to whom you sold it, the argument drags on. A few notes prevent that.</p>
<h3>When you buy</h3>
<ul>
<li>Model, colour, storage and IMEI.</li>
<li>Seller, purchase price and date.</li>
<li>The date you checked the tax status.</li>
</ul>
<h3>When you sell</h3>
<ul>
<li>Buyer's name and phone number.</li>
<li>Selling price and date.</li>
<li>If it is on credit (udhaar), the due date and the balance.</li>
</ul>

<h2>Credit and profit depend on the same record</h2>
<p>When the IMEI, purchase price and selling price sit in one place, the profit on each phone is easy to see. When the customer's credit balance is kept there too, nobody has to rely on memory or a paper register to know who owes what.</p>

<h2>Keeping it all in one place</h2>
<p><a href="/#features">Mobile Shop Manager</a> is built for this. You can enter each phone's <strong>IMEI in stock</strong>, keep a <strong>credit ledger</strong> for every customer, and see <strong>profit</strong> in the reports. To be clear: the app keeps your records, it does not check PTA or FBR tax status for you. You still check that on the official site. The app is a free Android download and you need an account we have approved to sign in. See the <a href="/#download">download section</a>, <a href="/account/">ask for an account</a>, or read <a href="/about.html">about us</a>.</p>

<h2>Summary</h2>
<ul>
<li>The FBR charges the tax, PTA handles registration, and the IMEI links them.</li>
<li>Check the IMEI and tax status on an official source before you buy or sell.</li>
<li>Record IMEI, purchase, sale and credit for every phone.</li>
<li>Rules change, so confirm figures and dates on the official sites.</li>
</ul>
""",
 "faq": [
  ("Who charges mobile phone tax in Pakistan, PTA or FBR?", "According to a ProPakistani report of August 2026, a PTA official said PTA does not charge the tax. The FBR charges and collects it, and PTA registers devices through DIRBS."),
  ("Is the tax different for new and used phones?", "The same report says the registration system does not tell new and used phones apart for tax purposes. Customs duty is calculated separately. Check the FBR website for amounts."),
  ("Can PTA tax be paid in instalments?", "A June 2026 ProPakistani report said the Finance Bill 2026-27 allows instalments for imported phones, with the details to be notified later. Confirm the current rules on an official source."),
  ("Does Mobile Shop Manager check PTA tax status?", "No. It records your phones' IMEI, purchases, sales, credit and profit. You check PTA or FBR status on the official website."),
 ],
 "sources": [
  ("ProPakistani: PTA confirms tax on old and new phones is still the same (21 Aug 2026)", "https://propakistani.pk/2026/08/21/pta-confirms-tax-on-old-and-new-phones-is-still-the-same/"),
  ("ProPakistani: Govt officially confirms installment plans for PTA tax (23 June 2026)", "https://propakistani.pk/2026/06/23/govt-officially-confirms-installment-plans-for-pta-tax/"),
  ("The News: PTA warns mobile buyers to verify FBR tax compliance before purchase (Feb 2025)", "https://thenews.com.pk/print/1280450-pta-warns-mobile-buyers-to-verify-fbr-tax-compliance-before-purchase"),
 ],
 "social": {
  "headline": "Selling phones in Pakistan? Check the IMEI first.",
  "text": "Who charges phone tax in Pakistan, what to verify before you buy or sell, and how to keep an IMEI record. A plain-English guide for phone shops: https://knowlixa.com/blog/pta-tax-imei-check-pakistan-phone-shops.html",
  "tags": "#PTA #IMEI #Pakistan #MobileShop #MobileShopManager",
 },
},
{
 "slug": "pta-tax-imei-check-kaise-karein", "category": "pta-updates",
 "lang": "ur-Latn", "alt": "pta-tax-imei-check-pakistan-phone-shops",
 "date": "2026-12-14",
 "date_human": "14 December 2026",
 "main_keyword": "PTA tax IMEI check",
 "keywords": ["pta tax imei check kaise karein", "mobile imei check", "pta approved mobile check", "پی ٹی اے ٹیکس", "mobile shop imei record", "mobile bechne se pehle pta check", "mobile shop ka hisaab"],
 "title": "PTA Tax IMEI Check Kaise Karein: Dukandar Guide",
 "desc": "PTA tax IMEI check kaise karein? Mobile bechne ya khareedne se pehle kya dekhein, aur IMEI ka record kaise rakhein. Dukandaron ke liye aasan guide.",
 "h1": "PTA Tax IMEI Check Kaise Karein: Mobile Shop Walon Ke Liye Aasan Guide",
 "card": "Phone bechne ya khareedne se pehle PTA tax aur IMEI ka status kyun dekhna zaroori hai, aur dukan mein iska record kaise rakhein.",
 "img": "/img/stock.webp",
 "img_alt": "Mobile Shop Manager ki Stock screen jis mein phones ke IMEI aur qeemat nazar aati hain",
 "intro": "Har mobile shop wale ko kabhi na kabhi customer ka yeh sawal sunna parta hai: \"Bhai, yeh phone PTA approved hai? Tax pay hua hai?\" Agar <strong>PTA tax IMEI check</strong> ki aadat na ho to ek ghalat phone aap ki dukan ka naam aur paisa dono kharab kar sakta hai. Is article mein hum aasan zaban mein dekhte hain ke kya check karna hai, kis ki zimmedari kya hai, aur IMEI ka record kaise rakhein.",
 "body": """
<h2>PTA tax aur IMEI ka rishta kya hai?</h2>
<p>Pakistan mein phone ki pehchan us ke <strong>IMEI number</strong> se hoti hai. PTA ka nizam DIRBS phone ko registered karta hai. ProPakistani ki August 2026 ki report ke mutabiq PTA ke ek afsar ne Senate ki committee ko bataya ke tax PTA nahi, balkeh <strong>FBR</strong> lagata aur wasool karta hai, aur FBR phone ka tax us ke IMEI ke zariye tay karta hai.</p>
<p>Isi report mein yeh bhi kaha gaya ke registration ka nizam tax ke maqsad se naye aur purane phone mein farq nahi karta. Yani dukandar ke liye asal baat yeh hai: <strong>phone ka IMEI sahi category mein registered ho aur us ka tax ada ho chuka ho.</strong></p>

<h2>Bechne ya khareedne se pehle kya check karein</h2>
<ul>
<li><strong>IMEI number likh lein.</strong> Phone ki dialer mein <code>*#06#</code> dabane se IMEI nazar aata hai. Box, phone ke peeche ya settings mein likha hua IMEI aapas mein milna chahiye.</li>
<li><strong>PTA ki official website ya official channel se status dekhein.</strong> Tax ka status aur registration check karne ka tareeqa waqt ke saath badal sakta hai, is liye taza tareeqa PTA ki official website se confirm karein.</li>
<li><strong>Sahi category dekhein.</strong> PTA ki Feb 2025 ki advisory ke mutabiq phone CNIC ya passport ki sahi category mein registered hona chahiye (The News ki report).</li>
<li><strong>Sirf bank ke manzoor-shuda raaste se tax ada karein.</strong> Advisory mein dalalon aur fraud se bachne ki hidayat di gayi thi.</li>
<li><strong>Box aur accessories poore hon.</strong> Isse phone ki asliyat par customer ka bharosa barhta hai.</li>
</ul>
<div class="note"><p><strong>Zaroori:</strong> tax ki raqam, muddat (jaise 60 din ka waqt) aur rules badalte rehte hain. Koi bhi number ya tareekh aage bataane se pehle FBR aur PTA ki official website se confirm karein.</p></div>

<h2>Naye budget mein qiston ka zikr</h2>
<p>ProPakistani ki 23 June 2026 ki report ke mutabiq Finance Bill 2026-27 mein daramad shuda mobile par PTA tax qiston mein ada karne ki gunjaish rakhi gayi thi. Report ke mutabiq qiston ka tareeqa aur shartein alag se notify honi thin, aur sab qistein us maali saal ke khatam hone se pehle ada karni thin jis mein phone import hua. <strong>Apne customer ko batane se pehle check karein ke yeh sahulat ab kis shakal mein lagu hai.</strong> Official source se confirm kiye baghair wada na karein.</p>

<h2>Dukan mein IMEI ka record kyun rakhein</h2>
<p>Customer ek mahine baad aa kar kehta hai ke phone ka masla hai ya network band ho gaya. Agar aap ke paas yeh record nahi ke phone kis se kab kitne ka aya aur kis ko kab bika, to bahas lambi ho jati hai. Chhoti si aadat bachat karti hai:</p>
<h3>Khareedte waqt</h3>
<ul>
<li>Model, rang, storage aur IMEI likhein.</li>
<li>Kis se khareeda, kitne ka khareeda aur kis tareekh ko, yeh likhein.</li>
<li>Tax status check kar ke yaad rakhein ke kis tareekh ko dekha.</li>
</ul>
<h3>Bechte waqt</h3>
<ul>
<li>Jis customer ko becha us ka naam aur number likhein.</li>
<li>Bechne ki qeemat aur tareekh likhein.</li>
<li>Agar udhaar hai to wapsi ki tareekh aur baqaya saaf likhein.</li>
</ul>

<h2>Udhaar aur munafa bhi isi record se jura hai</h2>
<p>Jab IMEI, khareed ki qeemat aur bechne ki qeemat ek jagah hon, to har phone ka munafa nikalna aasan ho jata hai. Aur jab customer ka udhaar usi jagah darj ho, to \"kis ne kitna dena hai\" yaad rakhne ke liye register ya yaadasht par bharosa nahi karna parta.</p>

<h2>Yeh sab ek jagah rakhna ho to</h2>
<p><a href="/#features">Mobile Shop Manager</a> isi kaam ke liye banaya gaya hai. Isme aap phone ka <strong>IMEI stock</strong> mein darj kar sakte hain, customer ka <strong>udhaar ledger</strong> rakh sakte hain aur reports mein <strong>munafa</strong> dekh sakte hain. Zaroori baat: yeh app aap ka record rakhta hai, yeh PTA ya FBR se tax status khud check nahi karta. Tax status aap ko PTA ki official website se hi dekhna hoga. App Android ke liye free hai aur sign in ke liye humare approve kiye hue account ki zaroorat hoti hai. <a href="/#download">Download ka safha</a> dekhein ya <a href="/account/">account ke liye request</a> karein. Humare baare mein <a href="/about.html">yahan</a> parh sakte hain.</p>

<h2>Khulasa</h2>
<ul>
<li>Tax FBR lagata hai, PTA registration dekhta hai, IMEI dono ko jorta hai.</li>
<li>Bechne ya khareedne se pehle IMEI aur tax status official source se check karein.</li>
<li>Har phone ka IMEI, khareed, bikri aur udhaar ka record likh kar rakhein.</li>
<li>Rules badalte rehte hain, is liye official website se confirm karte rahein.</li>
</ul>
""",
 "faq": [
  ("PTA tax kaun lagata hai, PTA ya FBR?", "ProPakistani ki August 2026 ki report ke mutabiq PTA ke afsar ne kaha ke PTA tax nahi lagata. Tax FBR lagata hai aur wasool karta hai, aur PTA DIRBS ke zariye registration dekhta hai."),
  ("Kya purane aur naye phone ka tax alag hota hai?", "Isi report ke mutabiq registration ka nizam tax ke maqsad se naye aur purane phone mein farq nahi karta. Customs duty ka hisaab alag hota hai. Raqam ke liye FBR ki official website dekhein."),
  ("Kya tax qiston mein ada ho sakta hai?", "ProPakistani ki June 2026 ki report ke mutabiq Finance Bill 2026-27 mein daramad shuda phone ke PTA tax ki qiston ki gunjaish rakhi gayi thi, aur tafseel baad mein notify honi thi. Ab ki sahi shartein official source se confirm karein."),
  ("Kya Mobile Shop Manager PTA tax check karta hai?", "Nahi. Yeh app aap ke phone ka IMEI, khareed aur bikri, udhaar aur munafa ka record rakhta hai. PTA ya FBR ka status aap ko official website se dekhna hoga."),
 ],
 "sources": [
  ("ProPakistani: PTA confirms tax on old and new phones is still the same (21 Aug 2026)", "https://propakistani.pk/2026/08/21/pta-confirms-tax-on-old-and-new-phones-is-still-the-same/"),
  ("ProPakistani: Govt officially confirms installment plans for PTA tax (23 June 2026)", "https://propakistani.pk/2026/06/23/govt-officially-confirms-installment-plans-for-pta-tax/"),
  ("The News: PTA warns mobile buyers to verify FBR tax compliance before purchase (Feb 2025)", "https://thenews.com.pk/print/1280450-pta-warns-mobile-buyers-to-verify-fbr-tax-compliance-before-purchase"),
 ],
 "social": {
  "headline": "Phone bechne se pehle yeh ek check na bhoolein!",
  "text": "PTA tax aur IMEI check kiye baghair phone bechna dukan ke liye risk hai. Kya dekhna hai aur record kaise rakhna hai, aasan Roman Urdu guide parhein: https://knowlixa.com/blog/pta-tax-imei-check-kaise-karein.html",
  "tags": "#PTA #IMEI #MobileShop #Pakistan #MobileShopManager",
 },
},
]
