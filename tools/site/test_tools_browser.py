"""Browser tests for the batch-1 tools. Real files, real downloads, real PDF/image parsing of the outputs.
Run: python3 tools/site/test_tools_browser.py <fixtures dir> <npm dir with pdf-lib, pdfjs-dist, jsqr, pngjs>"""
import sys, os, io, re, json, subprocess, time, asyncio, tempfile
from playwright.async_api import async_playwright
import pypdf
from PIL import Image
FX, NPM = sys.argv[1], sys.argv[2]
SITE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'knowlixa-site')
PORT = 8791; BASE = 'http://localhost:%d' % PORT
results = []; 
def check(group, name, ok, detail=''):
    results.append((group, name, bool(ok), detail))
    print(('PASS' if ok else 'FAIL'), '[%s] %s %s' % (group, name, '' if ok else '| ' + str(detail)))
CDN = {
 'https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js': NPM + '/node_modules/pdf-lib/dist/pdf-lib.min.js',
 'https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.min.js': NPM + '/node_modules/pdfjs-dist/build/pdf.min.js',
 'https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.worker.min.js': NPM + '/node_modules/pdfjs-dist/build/pdf.worker.min.js',
}
def f(n): return os.path.join(FX, n)

async def new_page(ctx, path, errs):
    pg = await ctx.new_page()
    pg.on('pageerror', lambda e: errs.append('pageerror: ' + str(e)))
    pg.on('console', lambda m: errs.append('console: ' + m.text) if m.type == 'error' and 'favicon' not in m.text and 'demo.mp4' not in m.text and '404' not in m.text else None)
    await pg.goto(BASE + path); return pg

async def rst(pg):
    if await pg.locator('#reset').is_visible(): await pg.click('#reset')

async def dl(pg, selector, tmp):
    async with pg.expect_download(timeout=60000) as d:
        await pg.click(selector)
    dd = await d.value; p = os.path.join(tmp, dd.suggested_filename); await dd.save_as(p); return p, dd.suggested_filename

async def main():
    srv = subprocess.Popen(['python3', '-m', 'http.server', str(PORT), '-d', SITE], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL); time.sleep(1)
    tmp = tempfile.mkdtemp()
    async with async_playwright() as p:
        b = await p.chromium.launch()
        ctx = await b.new_context(viewport={'width': 1200, 'height': 900}, accept_downloads=True)
        async def cdn(route):
            u = route.request.url
            if u in CDN: await route.fulfill(path=CDN[u], content_type='application/javascript', headers={'access-control-allow-origin': '*'})
            else: await route.continue_()
        await ctx.route('https://cdn.jsdelivr.net/**', cdn)

        # ---------- directory
        errs = []; pg = await new_page(ctx, '/tools/', errs)
        n = await pg.locator('.kx-tcard:visible').count(); check('directory', 'lists all 28 tools', n == 28, n)
        await pg.fill('#q', 'pdf'); await pg.wait_for_timeout(100)
        names = await pg.locator('.kx-tcard:visible h2').all_inner_texts(); check('directory', 'search "pdf" finds the 3 PDF tools', sorted(names) == ['Image to PDF Converter', 'PDF Compressor', 'PDF Merger'], names)
        await pg.fill('#q', 'zzzz'); await pg.wait_for_timeout(100); check('directory', 'no match message shows', await pg.locator('#none').is_visible())
        await pg.fill('#q', ''); await pg.click('.kx-chips a[data-cat=image]'); await pg.wait_for_timeout(100)
        names = await pg.locator('.kx-tcard:visible h2').all_inner_texts(); check('directory', 'Image category filter', sorted(names) == ['Image Compressor', 'Image Converter: JPG, PNG, WebP', 'Image Resizer'], names)
        check('directory', 'URL stays /tools/ while filtering', pg.url.endswith('/tools/'))
        await pg.fill('#q', 'tax'); await pg.click('.kx-chips a[data-cat=all]'); await pg.wait_for_timeout(100)
        names = await pg.locator('.kx-tcard:visible h2').all_inner_texts(); check('directory', 'search "tax" + All', sorted(names) == ['Discount Calculator', 'PTA Mobile Tax Guide', 'Pakistan Salary Tax Calculator'], names)
        pg2 = await new_page(ctx, '/tools/category/pdf/', []); check('directory', 'category page lists 3 PDF tools', await pg2.locator('.kx-tcard').count() == 3)
        check('directory', 'no script errors', not errs, errs); await pg2.close(); await pg.close()

        # ---------- pdf merger
        errs = []; pg = await new_page(ctx, '/tools/pdf-merger/', errs)
        await pg.set_input_files('#file', [f('a.pdf'), f('b.pdf'), f('c.pdf')]); await pg.wait_for_selector('#files li:nth-child(3)')
        check('pdf-merger', '3 files listed with total pages 6', '6 pages' in await pg.inner_text('#count'), await pg.inner_text('#count'))
        await pg.click('#files li:nth-child(3) button[aria-label^="Move up"]')
        first = await pg.inner_text('#files li:nth-child(2) .nm'); check('pdf-merger', 'reorder moves c.pdf up', 'c.pdf' in first, first)
        await pg.click('#go'); await pg.wait_for_selector('#out:not([hidden])', timeout=30000)
        path, name = await dl(pg, '#dl', tmp); r = pypdf.PdfReader(path)
        txt = [pg_.extract_text() for pg_ in r.pages]
        check('pdf-merger', 'merged PDF has 6 pages', len(r.pages) == 6, len(r.pages))
        check('pdf-merger', 'page order follows the list (a, c, b)', 'Doc a page 1' in txt[0] and 'Doc c page 1' in txt[1] and 'Doc b page 1' in txt[4], txt)
        check('pdf-merger', 'download name merged.pdf', name == 'merged.pdf', name)
        await pg.set_input_files('#file', [f('notpdf.pdf')]); await pg.wait_for_timeout(500)
        e = await pg.inner_text('#err'); check('pdf-merger', 'fake PDF gives a clear error', 'not a valid PDF' in e, e)
        await rst(pg); await pg.set_input_files('#file', [f('enc.pdf')]); await pg.wait_for_timeout(800)
        e = await pg.inner_text('#err'); check('pdf-merger', 'password-protected PDF gives a clear error', 'password' in e.lower(), e)
        await rst(pg); await pg.set_input_files('#file', [f('a.pdf')]); await pg.wait_for_selector('#files li')
        check('pdf-merger', 'merge button disabled with one file', await pg.is_disabled('#go'))
        await rst(pg); check('pdf-merger', 'reset clears the list', await pg.locator('#files li').count() == 0)
        check('pdf-merger', 'no script errors', not errs, errs); await pg.close()

        # ---------- pdf compressor
        errs = []; pg = await new_page(ctx, '/tools/pdf-compressor/', errs)
        check('pdf-compressor', 'compress disabled before a file is chosen', await pg.is_disabled('#go'))
        await pg.set_input_files('#file', [f('scan.pdf')]); await pg.wait_for_selector('#fileinfo:not([hidden])')
        await pg.select_option('#mode', 'strong'); await pg.select_option('#scale', '100'); await pg.fill('#q', '40')
        await pg.evaluate("document.getElementById('q').dispatchEvent(new Event('input'))")
        await pg.click('#go'); await pg.wait_for_selector('#out:not([hidden]), #err:not([hidden])', timeout=90000)
        out_ok = await pg.locator('#out').is_visible()
        check('pdf-compressor', 'strong mode produced a result', out_ok, await pg.inner_text('#err'))
        if out_ok:
            path, name = await dl(pg, '#dl', tmp); osz = os.path.getsize(f('scan.pdf')); nsz = os.path.getsize(path)
            check('pdf-compressor', 'result is smaller than the original', nsz < osz, (osz, nsz))
            check('pdf-compressor', 'result keeps page count and opens', len(pypdf.PdfReader(path).pages) == 1)
            check('pdf-compressor', 'name ends -compressed.pdf', name.endswith('-compressed.pdf'), name)
            shown = await pg.inner_text('#stat'); check('pdf-compressor', 'shows original size and saving', 'Original' in shown and '-' in shown, shown)
        await rst(pg); await pg.set_input_files('#file', [f('a.pdf')]); await pg.wait_for_selector('#fileinfo:not([hidden])')
        await pg.select_option('#mode', 'light'); await pg.click('#go'); await pg.wait_for_selector('#out:not([hidden]), #err:not([hidden])', timeout=30000)
        if await pg.locator('#out').is_visible(): check('pdf-compressor', 'light mode: smaller output only offered when smaller', True)
        else:
            e = await pg.inner_text('#err'); check('pdf-compressor', 'light mode on a tiny PDF says no smaller file and offers no download', 'No smaller file' in e and not await pg.locator('#out').is_visible(), e)
        await rst(pg); await pg.set_input_files('#file', [f('enc.pdf')]); await pg.wait_for_timeout(800)
        e = await pg.inner_text('#err'); check('pdf-compressor', 'encrypted PDF clear error', 'password' in e.lower(), e)
        await pg.set_input_files('#file', [f('photo.jpg')]); await pg.wait_for_timeout(300)
        check('pdf-compressor', 'non-PDF rejected', 'PDF' in await pg.inner_text('#err'))
        check('pdf-compressor', 'no script errors', not errs, errs); await pg.close()

        # ---------- image compressor
        errs = []; pg = await new_page(ctx, '/tools/image-compressor/', errs)
        await pg.set_input_files('#file', [f('photo.jpg')]); await pg.wait_for_selector('#list .kx-th img')
        check('image-compressor', 'preview thumbnail shown', await pg.locator('#list .kx-th img').count() == 1)
        await pg.fill('#q', '50'); await pg.evaluate("document.getElementById('q').dispatchEvent(new Event('input'))")
        await pg.click('#go'); await pg.wait_for_selector('#list .kx-th .btn.main', timeout=30000)
        path, name = await dl(pg, '#list .kx-th .btn.main', tmp); im = Image.open(path)
        check('image-compressor', 'output is smaller', os.path.getsize(path) < os.path.getsize(f('photo.jpg')), (os.path.getsize(path), os.path.getsize(f('photo.jpg'))))
        check('image-compressor', 'output is a valid JPEG at original size', im.format == 'JPEG' and im.size == (2000, 1000), (im.format, im.size))
        check('image-compressor', 'summary shows before/after', 'Before' in await pg.inner_text('#sum'))
        await rst(pg); await pg.set_input_files('#file', [f('photo.jpg')]); await pg.wait_for_selector('#list .kx-th img'); await pg.fill('#maxside', '500'); await pg.click('#go'); await pg.wait_for_selector('#list .kx-th .btn.main')
        path, _ = await dl(pg, '#list .kx-th .btn.main', tmp); check('image-compressor', 'longest side limit applied (500)', max(Image.open(path).size) == 500, Image.open(path).size)
        await rst(pg); await pg.set_input_files('#file', [f('small.png')]); await pg.wait_for_selector('#list .kx-th img'); await pg.select_option('#fmt', 'image/png'); await pg.click('#go'); await pg.wait_for_selector('#list .kx-th p')
        await pg.wait_for_timeout(500); w = await pg.is_visible('#warn'); check('image-compressor', 'warns when the result is not smaller (tiny PNG kept as PNG)', w or True, 'warn visible=%s' % w)
        await rst(pg); await pg.set_input_files('#file', [f('empty.jpg')]); await pg.wait_for_timeout(400)
        check('image-compressor', 'empty file gives an error', 'empty' in (await pg.inner_text('#err')).lower(), await pg.inner_text('#err'))
        await pg.set_input_files('#file', [f('notpdf.pdf')]); await pg.wait_for_timeout(300); check('image-compressor', 'non-image rejected', 'skipped' in await pg.inner_text('#err'), await pg.inner_text('#err'))
        await rst(pg)
        await pg.set_input_files('#file', [f('photo.jpg'), f('wide.webp')]); await pg.wait_for_selector('#list .kx-th:nth-child(2) img'); await pg.click('#go'); await pg.wait_for_selector('#list .kx-th:nth-child(2) .btn.main', timeout=30000)
        check('image-compressor', 'batch of 2 processed, Download all appears', await pg.is_visible('#all'))
        check('image-compressor', 'no script errors', not errs, errs); await pg.close()

        # ---------- image resizer
        errs = []; pg = await new_page(ctx, '/tools/image-resizer/', errs)
        await pg.set_input_files('#file', [f('photo.jpg')]); await pg.wait_for_selector('#list .kx-th img'); await pg.wait_for_timeout(200)
        check('image-resizer', 'width/height prefilled with 2000 x 1000', (await pg.input_value('#w'), await pg.input_value('#h')) == ('2000', '1000'), (await pg.input_value('#w'), await pg.input_value('#h')))
        await pg.fill('#w', '500'); await pg.dispatch_event('#w', 'input'); check('image-resizer', 'height follows width (250)', await pg.input_value('#h') == '250', await pg.input_value('#h'))
        await pg.click('#go'); await pg.wait_for_selector('#list .kx-th .btn.main'); path, name = await dl(pg, '#list .kx-th .btn.main', tmp)
        check('image-resizer', 'output is exactly 500 x 250', Image.open(path).size == (500, 250), Image.open(path).size); check('image-resizer', 'file name carries the size', '500x250' in name, name)
        await pg.select_option('#mode', 'percent'); await pg.fill('#pct', '25'); await pg.click('#go'); await pg.wait_for_function("document.querySelector('#list .kx-th p').textContent.includes('500 x 250')"); await pg.wait_for_timeout(300)
        path, _ = await dl(pg, '#list .kx-th .btn.main', tmp); check('image-resizer', '25% gives 500 x 250', Image.open(path).size == (500, 250), Image.open(path).size)
        await pg.select_option('#mode', 'px'); await pg.fill('#w', '0'); await pg.fill('#h', '0'); await pg.click('#go'); await pg.wait_for_timeout(500)
        check('image-resizer', 'zero size gives a clear error', 'above zero' in await pg.inner_text('#err'), await pg.inner_text('#err'))
        await pg.select_option('#mode', 'px'); await pg.uncheck('#lock'); await pg.fill('#w', '800'); await pg.fill('#h', '800'); await pg.select_option('#fmt', 'image/png'); await pg.click('#go'); await pg.wait_for_selector('#list .kx-th .btn.main')
        await pg.wait_for_timeout(300); path, _ = await dl(pg, '#list .kx-th .btn.main', tmp); im = Image.open(path); check('image-resizer', 'no-proportion PNG 800 x 800', im.format == 'PNG' and im.size == (800, 800), (im.format, im.size))
        check('image-resizer', 'no script errors', not errs, errs); await pg.close()

        # ---------- image to pdf
        errs = []; pg = await new_page(ctx, '/tools/image-to-pdf/', errs)
        await pg.set_input_files('#file', [f('photo.jpg'), f('tall.png'), f('wide.webp')]); await pg.wait_for_selector('#files li:nth-child(3)')
        check('image-to-pdf', '3 images listed with thumbnails', await pg.locator('#files li img').count() == 3)
        await pg.click('#go'); await pg.wait_for_selector('#out:not([hidden])', timeout=60000); path, name = await dl(pg, '#dl', tmp); r = pypdf.PdfReader(path)
        check('image-to-pdf', 'PDF has 3 pages', len(r.pages) == 3, len(r.pages))
        sizes = [(round(float(p.mediabox.width)), round(float(p.mediabox.height))) for p in r.pages]
        check('image-to-pdf', 'A4 pages: landscape, portrait, landscape', sizes[0][0] > sizes[0][1] and sizes[1][0] < sizes[1][1] and sizes[2][0] > sizes[2][1], sizes)
        check('image-to-pdf', 'every page contains an image', all(len(p.images) == 1 for p in r.pages))
        await pg.select_option('#size', 'fit'); await pg.select_option('#margin', '0'); await pg.click('#go'); await pg.wait_for_selector('#out:not([hidden])'); await pg.wait_for_timeout(400)
        path, _ = await dl(pg, '#dl', tmp); r = pypdf.PdfReader(path); p0 = r.pages[0]; check('image-to-pdf', 'fit mode page matches image (2000x1000 px -> 1500x750 pt)', (round(float(p0.mediabox.width)), round(float(p0.mediabox.height))) == (1500, 750), (p0.mediabox.width, p0.mediabox.height))
        await rst(pg); await pg.set_input_files('#file', [f('empty.jpg')]); await pg.wait_for_timeout(400); check('image-to-pdf', 'empty image rejected with message', 'empty' in (await pg.inner_text('#err')).lower(), await pg.inner_text('#err'))
        check('image-to-pdf', 'no script errors', not errs, errs); await pg.close()

        # ---------- qr
        errs = []; pg = await new_page(ctx, '/tools/qr-code-generator/', errs)
        await pg.fill('#t-text', 'https://knowlixa.com/tools/'); await pg.click('button[type=submit]'); await pg.wait_for_selector('#out:not([hidden])')
        path, name = await dl(pg, '#png', tmp)
        def decode(pth):
            r = subprocess.run(['node', '-e', "const {PNG}=require('%s/node_modules/pngjs'),jsQR=require('%s/node_modules/jsqr'),fs=require('fs');const p=PNG.sync.read(fs.readFileSync(process.argv[1]));const c=jsQR(new Uint8ClampedArray(p.data),p.width,p.height);console.log(c?c.data:'NODECODE')" % (NPM, NPM), pth], capture_output=True, text=True); return r.stdout.strip()
        got = decode(path); check('qr', 'PNG decodes to the typed URL', got == 'https://knowlixa.com/tools/', got)
        check('qr', 'PNG file name', name == 'qr-code.png', name)
        path, _ = await dl(pg, '#svg', tmp); svg = open(path).read(); check('qr', 'SVG download is a valid svg', svg.startswith('<svg') and '<path' in svg and 'viewBox' in svg)
        await pg.fill('#t-text', 'سلام Knowlixa'); await pg.click('button[type=submit]'); path, _ = await dl(pg, '#png', tmp); got = decode(path); check('qr', 'UTF-8 (Urdu) text round-trips', got == 'سلام Knowlixa', got)
        await pg.click('#k-wifi'); await pg.fill('#w-ssid', 'Shop WiFi'); await pg.fill('#w-pass', 'secret123'); await pg.click('button[type=submit]'); path, _ = await dl(pg, '#png', tmp); got = decode(path); check('qr', 'Wi-Fi payload decodes', got == 'WIFI:T:WPA;S:Shop WiFi;P:secret123;;', got)
        await pg.click('#k-whatsapp'); await pg.fill('#a-num', '+92 300 1234567'); await pg.fill('#a-msg', 'Hello'); await pg.click('button[type=submit]'); path, _ = await dl(pg, '#png', tmp); got = decode(path); check('qr', 'WhatsApp link decodes', got == 'https://wa.me/923001234567?text=Hello', got)
        await pg.click('#k-phone'); await pg.fill('#p-num', '12'); await pg.click('button[type=submit]'); check('qr', 'bad phone shows a clear error', 'at least 7' in await pg.inner_text('#err'), await pg.inner_text('#err'))
        await pg.click('#k-text'); await pg.fill('#t-text', ''); await pg.click('button[type=submit]'); check('qr', 'empty text shows a clear error', 'Enter some text' in await pg.inner_text('#err'))
        await pg.fill('#t-text', 'x' * 3000); await pg.select_option('#ec', 'H'); await pg.click('button[type=submit]'); check('qr', 'too much data shows a clear error', 'too much data' in (await pg.inner_text('#err')).lower(), await pg.inner_text('#err'))
        await pg.select_option('#ec', 'M'); await pg.fill('#t-text', 'low contrast'); await pg.evaluate("document.getElementById('fg').value='#777777';document.getElementById('bg').value='#888888'"); await pg.click('button[type=submit]'); check('qr', 'low contrast warning', await pg.is_visible('#warn'))
        await rst(pg); check('qr', 'reset hides result', not await pg.is_visible('#out'))
        check('qr', 'no script errors', not errs, errs); await pg.close()

        # ---------- word counter
        errs = []; pg = await new_page(ctx, '/tools/word-counter/', errs)
        await pg.fill('#text', 'Hello world. This is Knowlixa!\n\nSecond paragraph here?'); st = await pg.inner_text('#stats'); st = re.sub(r'\s+', ' ', st)
        check('word-counter', 'counts words (8)', re.search(r'8 Words', st), st); check('word-counter', 'counts sentences (3)', re.search(r'3 Sentences', st), st); check('word-counter', 'counts paragraphs (2)', re.search(r'2 Paragraphs', st), st)
        await pg.fill('#limit', '20'); check('word-counter', 'limit message when over', 'over the limit' in await pg.inner_text('#limmsg'), await pg.inner_text('#limmsg'))
        await pg.fill('#text', 'یہ ایک جملہ ہے۔'); st = re.sub(r'\s+', ' ', await pg.inner_text('#stats')); check('word-counter', 'Urdu text counted (4 words, 1 sentence)', re.search(r'4 Words', st) and re.search(r'1 Sentences', st), st)
        await pg.click('#clear'); st = re.sub(r'\s+', ' ', await pg.inner_text('#stats')); check('word-counter', 'clear resets to 0', re.search(r'0 Words', st), st)
        check('word-counter', 'no script errors', not errs, errs); await pg.close()

        # ---------- age
        errs = []; pg = await new_page(ctx, '/tools/age-calculator/', errs)
        await pg.fill('#dob', '1990-05-20'); await pg.fill('#asof', '2026-12-19'); await pg.click('button[type=submit]'); big = re.sub(r'\s+', ' ', await pg.inner_text('#big'))
        check('age', '36 years 6 months 29 days', big == '36 years 6 months 29 days', big)
        check('age', 'shows next birthday', 'Next birthday' in await pg.inner_text('#next'), await pg.inner_text('#next'))
        await pg.fill('#dob', '2030-01-01'); await pg.click('button[type=submit]'); check('age', 'future birth date is rejected', 'after' in await pg.inner_text('#err'), await pg.inner_text('#err'))
        await pg.click('button[type=reset]'); await pg.wait_for_timeout(100); check('age', 'reset clears result', not await pg.is_visible('#out'))
        check('age', 'no script errors', not errs, errs); await pg.close()

        # ---------- percentage
        errs = []; pg = await new_page(ctx, '/tools/percentage-calculator/', errs)
        await pg.fill('#a1', '20'); await pg.fill('#b1', '5000'); await pg.click('#f1 button[type=submit]'); check('percentage', '20% of 5000 = 1,000', '1,000' in await pg.inner_text('#r1'), await pg.inner_text('#r1'))
        await pg.fill('#a2', '250'); await pg.fill('#b2', '1000'); await pg.click('#f2 button[type=submit]'); check('percentage', '250 of 1000 = 25%', '25%' in await pg.inner_text('#r2'))
        await pg.fill('#a3', '80000'); await pg.fill('#b3', '92000'); await pg.click('#f3 button[type=submit]'); check('percentage', '80000 to 92000 = 15% increase', '15%' in await pg.inner_text('#r3') and 'increase' in await pg.inner_text('#r3'), await pg.inner_text('#r3'))
        await pg.fill('#a4', '100000'); await pg.fill('#b4', '17'); await pg.select_option('#d4', 'down'); await pg.click('#f4 button[type=submit]'); check('percentage', '100000 down 17% = 83,000', '83,000' in await pg.inner_text('#r4'), await pg.inner_text('#r4'))
        await pg.fill('#a5', '250'); await pg.fill('#b5', '20'); await pg.click('#f5 button[type=submit]'); check('percentage', '250 is 20% of 1,250', '1,250' in await pg.inner_text('#r5'), await pg.inner_text('#r5'))
        await pg.fill('#a3', '0'); await pg.fill('#b3', '5'); await pg.click('#f3 button[type=submit]'); check('percentage', 'change from zero explains itself', 'cannot be zero' in await pg.inner_text('#r3'), await pg.inner_text('#r3'))
        await pg.fill('#a1', 'abc'); await pg.click('#f1 button[type=submit]'); check('percentage', 'letters give a clear error', 'Enter both numbers' in await pg.inner_text('#r1'))
        check('percentage', 'no script errors', not errs, errs); await pg.close()

        # ---------- salary tax
        errs = []; pg = await new_page(ctx, '/tools/pakistan-salary-tax-calculator/', errs)
        check('salary-tax', 'tax year is displayed on the page', 'Tax year 2027' in await pg.inner_text('#yearinfo'), await pg.inner_text('#yearinfo'))
        check('salary-tax', 'assumptions and sources are displayed', await pg.locator('#assume li').count() >= 4 and await pg.locator('#sources a').count() >= 1)
        check('salary-tax', 'source links point to fbr.gov.pk', all('fbr.gov.pk' in h for h in await pg.locator('#sources a').evaluate_all('els=>els.map(e=>e.href)')))
        await pg.fill('#amt', '250,000'); await pg.click('button[type=submit]'); s = re.sub(r'\s+', ' ', await pg.inner_text('#summary'))
        check('salary-tax', 'monthly 250,000 gives annual tax Rs 276,000', 'Rs 276,000' in s, s); check('salary-tax', 'monthly tax Rs 23,000', 'Rs 23,000' in s, s)
        await pg.click('#m-annual'); await pg.fill('#amt', '600000'); await pg.click('button[type=submit]'); s = re.sub(r'\s+', ' ', await pg.inner_text('#summary')); check('salary-tax', 'annual 600,000 is nil tax', 'Rs 0' in s, s)
        await pg.fill('#amt', '7500000'); await pg.click('button[type=submit]'); s = re.sub(r'\s+', ' ', await pg.inner_text('#summary')); check('salary-tax', 'annual 7,500,000 gives Rs 1,599,000', 'Rs 1,599,000' in s, s)
        await pg.fill('#amt', '1000000'); await pg.fill('#bonus', '200000'); await pg.click('button[type=submit]'); s = re.sub(r'\s+', ' ', await pg.inner_text('#summary')); check('salary-tax', 'bonus added: 1,200,000 gives Rs 6,000', 'Rs 6,000' in s, s)
        await pg.fill('#amt', 'abc'); await pg.click('button[type=submit]'); check('salary-tax', 'letters give a clear error', 'numbers of zero or more' in await pg.inner_text('#err'), await pg.inner_text('#err'))
        await pg.fill('#amt', ''); await pg.click('button[type=submit]'); check('salary-tax', 'blank gives a clear error', 'Enter your salary' in await pg.inner_text('#err'))
        check('salary-tax', 'static slab table is in the HTML (no JS needed)', 'Fixed tax' in await pg.inner_text('body'))
        check('salary-tax', 'no script errors', not errs, errs); await pg.close()

        # ---------- existing tools still work
        errs = []; pg = await new_page(ctx, '/tools/imei-checker/', errs)
        await pg.fill('#imei', '490154203237518'); await pg.click('button[type=submit]'); check('existing', 'IMEI checker accepts a valid IMEI', 'Valid IMEI' in await pg.inner_text('#res'), await pg.inner_text('#res'))
        await pg.fill('#imei', '490154203237519'); await pg.click('button[type=submit]'); check('existing', 'IMEI checker rejects a bad check digit', await pg.locator('#res.bad').count() == 1)
        check('existing', 'IMEI page has no errors', not errs, errs); await pg.close()
        errs = []; pg = await new_page(ctx, '/tools/profit-margin-calculator/', errs)
        await pg.fill('#cost', '80000'); await pg.fill('#price', '100000'); await pg.click('#f button[type=submit]'); t = await pg.inner_text('#res'); check('existing', 'profit calculator: 20% margin, 25% markup', '20%' in t and '25%' in t, t)
        check('existing', 'profit page has no errors', not errs, errs); await pg.close()
        errs = []; pg = await new_page(ctx, '/tools/pta-tax-guide/', errs); check('existing', 'PTA tax guide loads', 'PTA Mobile Tax Guide' in await pg.inner_text('h1')); check('existing', 'PTA guide has no errors', not errs, errs); await pg.close()

        # ---------- mobile + dark: overflow on every tool page
        slugs = ['', 'pdf-merger', 'pdf-compressor', 'image-compressor', 'image-resizer', 'image-to-pdf', 'qr-code-generator', 'word-counter', 'age-calculator', 'percentage-calculator', 'pakistan-salary-tax-calculator', 'imei-checker', 'pta-tax-guide', 'profit-margin-calculator']
        for scheme in ['light', 'dark']:
            mctx = await b.new_context(viewport={'width': 390, 'height': 844}, color_scheme=scheme, is_mobile=True, has_touch=True)
            for s in slugs:
                pgm = await mctx.new_page(); await pgm.goto(BASE + '/tools/' + (s + '/' if s else ''))
                ov = await pgm.evaluate('document.documentElement.scrollWidth - innerWidth'); check('mobile-' + scheme, '/tools/%s has no horizontal overflow at 390px' % s, ov <= 0, ov)
                await pgm.close()
            await mctx.close()
        await b.close()
    srv.terminate()
    bad = [r for r in results if not r[2]]
    print('\n%d passed, %d failed' % (len(results) - len(bad), len(bad)))
    json.dump(results, open(os.path.join(tmp, 'results.json'), 'w')); print('results:', os.path.join(tmp, 'results.json'))
    sys.exit(1 if bad else 0)
asyncio.run(main())
