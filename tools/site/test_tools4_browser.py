"""Browser tests for tools batch 4. Run: python3 tools/site/test_tools4_browser.py"""
import os, time, subprocess, asyncio, base64
from playwright.async_api import async_playwright
SITE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'knowlixa-site'); PORT = 8796; BASE = 'http://localhost:%d' % PORT
R = []
def check(g, n, ok, d=''):
    R.append(bool(ok)); print(('PASS' if ok else 'FAIL'), '[%s] %s %s' % (g, n, '' if ok else '| ' + str(d)))
SLUGS = "whatsapp-link-generator password-generator zakat-calculator unit-converter color-converter".split()
PNG = base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAEklEQVR4nGM4ISf3Hx9mGBkKAFNGgMHUn6b2AAAAAElFTkSuQmCC')
async def main():
    srv = subprocess.Popen(['python3', '-m', 'http.server', str(PORT), '-d', SITE], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL); time.sleep(1)
    async with async_playwright() as p:
        b = await p.chromium.launch(); ctx = await b.new_context(viewport={'width': 390, 'height': 844}, accept_downloads=True)
        pg = await ctx.new_page(); errs = []; pg.on('pageerror', lambda e: errs.append(str(e))); pg.on('console', lambda m: errs.append(m.text) if m.type == 'error' else None)
        for s in SLUGS:
            await pg.goto('%s/tools/%s/' % (BASE, s)); await pg.wait_for_selector('.panel')
            check(s, 'one h1, canonical, 3 ld+json, guide, FAQ', await pg.locator('h1').count()==1 and await pg.locator('link[rel=canonical]').count()==1 and await pg.locator('script[type="application/ld+json"]').count()==3 and await pg.locator('.tg').count()==1 and await pg.locator('details.q').count()>=4)
            check(s, 'no horizontal overflow at 390', await pg.evaluate("document.documentElement.scrollWidth<=innerWidth"))
        async def res(): return await pg.inner_text('#res')
        await pg.goto(BASE + '/tools/whatsapp-link-generator/'); await pg.fill('[data-f=number]', '0300 1234567'); await pg.fill('[data-f=msg]', 'Hello there')
        check('wa', 'link built', await pg.input_value('#wlink') == 'https://wa.me/923001234567?text=Hello%20there', await pg.input_value('#wlink'))
        check('wa', 'open button href', (await pg.get_attribute('#wopen', 'href')).startswith('https://wa.me/92300'))
        await pg.fill('[data-f=number]', '12'); check('wa', 'short number error', await pg.is_visible('#err'))
        await pg.goto(BASE + '/tools/password-generator/'); a = await pg.input_value('#pwout'); check('pw', '16 chars by default', len(a) == 16, a)
        await pg.click('#pwnew'); b2 = await pg.input_value('#pwout'); check('pw', 'generate another differs', a != b2)
        await pg.fill('#f-len', '30'); await pg.evaluate("document.getElementById('f-len').dispatchEvent(new Event('input',{bubbles:true}))"); check('pw', 'length 30', len(await pg.input_value('#pwout')) == 30)
        for k in ['lower', 'upper', 'digits', 'symbols']: await pg.uncheck('[data-f=%s]' % k)
        check('pw', 'no types shows error', await pg.is_visible('#err'))
        await pg.goto(BASE + '/tools/zakat-calculator/'); await pg.fill('[data-f=silverPrice]', '250'); await pg.fill('[data-f=cash]', '500000'); r = await res()
        check('zakat', 'due 12,500 on cash', '12,500.00' in r and '153,090.00' in r, r)
        await pg.fill('[data-f=cash]', '1000'); check('zakat', 'below nisab text', 'below the nisab' in await pg.inner_text('#extra'))
        await pg.goto(BASE + '/tools/unit-converter/'); await pg.select_option('#f-cat', 'area'); await pg.select_option('#f-from', 'marla'); await pg.select_option('#f-to', 'sqft'); await pg.fill('#f-val', '1'); r = await res(); check('units', '1 marla = 272.25 sq ft', '272.25' in r, r)
        await pg.click('#swap'); await pg.fill('#f-val', '544.5'); r = await res(); check('units', 'swap then 544.5 sq ft = 2 marla', r.strip().startswith('2'), r)
        await pg.select_option('#f-cat', 'temperature'); await pg.select_option('#f-from', 'c'); await pg.select_option('#f-to', 'f'); await pg.fill('#f-val', '100'); r = await res(); check('units', '100 C = 212 F', r.strip().startswith('212'), r)
        await pg.goto(BASE + '/tools/color-converter/'); r = await res(); check('colour', 'default hex/rgb/hsl', '#1b3a6b' in r and 'rgb(27, 58, 107)' in r, r)
        await pg.fill('#f-in', 'rgb(255, 0, 0)'); r = await res(); check('colour', 'red hex', '#ff0000' in r, r); check('colour', 'swatch painted', 'rgb(255, 0, 0)' in await pg.evaluate("document.getElementById('sw').style.background"))
        await pg.fill('#f-in', 'nope'); check('colour', 'bad input error', await pg.is_visible('#err'))
        await pg.goto(BASE + '/tools/'); await pg.wait_for_selector('#grid'); check('dir', '33 tool cards', await pg.locator('.kx-tcard').count() == 33, await pg.locator('.kx-tcard').count())
        check('console', 'no console or page errors', not errs, errs[:3])
        await b.close()
    srv.terminate(); print('\n%d passed, %d failed' % (sum(R), len(R) - sum(R)))
    raise SystemExit(0 if all(R) else 1)
asyncio.run(main())
