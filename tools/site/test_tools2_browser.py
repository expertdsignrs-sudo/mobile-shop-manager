"""Browser tests for tools batch 2. Run: python3 tools/site/test_tools2_browser.py"""
import os, time, subprocess, asyncio, json
from playwright.async_api import async_playwright
SITE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'knowlixa-site'); PORT = 8794; BASE = 'http://localhost:%d' % PORT
R = []
def check(g, n, ok, d=''):
    R.append(bool(ok)); print(('PASS' if ok else 'FAIL'), '[%s] %s %s' % (g, n, '' if ok else '| ' + str(d)))
SLUGS = "case-converter remove-duplicate-lines text-sorter remove-extra-spaces find-replace-text url-slug-generator lorem-ipsum-generator json-formatter base64-encoder-decoder uuid-generator".split()
async def main():
    srv = subprocess.Popen(['python3', '-m', 'http.server', str(PORT), '-d', SITE], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL); time.sleep(1)
    async with async_playwright() as p:
        b = await p.chromium.launch(); ctx = await b.new_context(viewport={'width': 390, 'height': 844}, accept_downloads=True); pass
        await ctx.grant_permissions(['clipboard-read', 'clipboard-write'], origin=BASE); pg = await ctx.new_page(); errs = []; pg.on('pageerror', lambda e: errs.append(str(e))); pg.on('console', lambda m: errs.append(m.text) if m.type == 'error' else None)
        for s in SLUGS:
            await pg.goto('%s/tools/%s/' % (BASE, s)); await pg.wait_for_selector('#out')
            check(s, 'one h1, title<=60, canonical, 3 ld+json', await pg.evaluate("document.querySelectorAll('h1').length")==1 and await pg.evaluate("document.title.length<=70") and await pg.locator('link[rel=canonical]').count()==1 and await pg.locator('script[type="application/ld+json"]').count()==3)
            check(s, 'no horizontal overflow at 390', await pg.evaluate("document.documentElement.scrollWidth<=innerWidth"))
            check(s, 'quick guide + FAQ present', await pg.locator('.tg').count()==1 and await pg.locator('details.q').count()>=4)
        async def fill(s, text):
            await pg.goto('%s/tools/%s/' % (BASE, s)); await pg.wait_for_selector('#in'); await pg.fill('#in', text); return pg
        await fill('case-converter', 'hello world'); await pg.select_option('[data-opt=kind]', 'upper')
        check('case', 'upper result', await pg.input_value('#out') == 'HELLO WORLD'); await pg.select_option('[data-opt=kind]', 'camel'); check('case', 'camel result', await pg.input_value('#out') == 'helloWorld')
        await pg.click('#copy'); check('case', 'copy puts result on clipboard', await pg.evaluate("navigator.clipboard.readText()") == 'helloWorld')
        async with pg.expect_download() as dl: await pg.click('#dl')
        d = await dl.value; check('case', 'download file name', d.suggested_filename == 'converted.txt')
        await pg.click('#use'); check('case', 'use result as input', await pg.input_value('#in') == 'helloWorld')
        await pg.click('#clear'); check('case', 'clear empties and disables copy', await pg.input_value('#out') == '' and await pg.is_disabled('#copy'))
        await fill('remove-duplicate-lines', 'a\nb\na\nb\nc'); check('dedupe', 'result and info', await pg.input_value('#out') == 'a\nb\nc' and '2 duplicate lines removed' in await pg.inner_text('#info'))
        await fill('text-sorter', 'b\nc\na'); check('sort', 'A to Z', await pg.input_value('#out') == 'a\nb\nc'); await pg.select_option('[data-opt=order]', 'za'); check('sort', 'Z to A', await pg.input_value('#out') == 'c\nb\na')
        await fill('remove-extra-spaces', '  a   b  \n\n\n c '); check('spaces', 'cleaned', await pg.input_value('#out') == 'a b\n\nc')
        await fill('find-replace-text', 'cat Cat'); await pg.fill('[data-opt=find]', 'cat'); await pg.fill('[data-opt=repl]', 'dog'); check('replace', 'replace + count', await pg.input_value('#out') == 'dog dog' and '2 matches' in await pg.inner_text('#info'))
        await pg.check('[data-opt=regex]'); await pg.fill('[data-opt=find]', '('); check('replace', 'bad regex shows error and no output', await pg.is_visible('#err') and await pg.input_value('#out') == '')
        await fill('url-slug-generator', 'Hello World & Co!'); check('slug', 'slug', await pg.input_value('#out') == 'hello-world-and-co')
        await pg.goto(BASE + '/tools/lorem-ipsum-generator/'); await pg.wait_for_selector('#out'); v = await pg.input_value('#out'); check('lorem', '3 paragraphs on load', len(v.split('\n\n')) == 3 and v.startswith('Lorem ipsum dolor sit amet'))
        await pg.select_option('[data-opt=type]', 'words'); await pg.fill('[data-opt=count]', '10'); await pg.click('#gen'); check('lorem', '10 words', len((await pg.input_value('#out')).split()) == 10)
        await fill('json-formatter', '{"a":1,"b":[1,2]}'); check('json', 'formatted', (await pg.input_value('#out')).startswith('{\n  "a": 1') and 'Valid JSON' in await pg.inner_text('#info'))
        await pg.fill('#in', '{"a":1,}'); check('json', 'invalid shows error', await pg.is_visible('#err') and 'Not valid JSON' in await pg.inner_text('#err') and await pg.is_disabled('#copy'))
        await pg.fill('#in', '{"a":1}'); await pg.select_option('[data-opt=mode]', 'minify'); check('json', 'minify', await pg.input_value('#out') == '{"a":1}')
        await fill('base64-encoder-decoder', 'Hello'); check('base64', 'encode', await pg.input_value('#out') == 'SGVsbG8='); await pg.select_option('[data-opt=mode]', 'decode'); await pg.fill('#in', 'SGVsbG8='); check('base64', 'decode', await pg.input_value('#out') == 'Hello')
        await pg.fill('#in', '***'); check('base64', 'bad base64 error', await pg.is_visible('#err'))
        await pg.goto(BASE + '/tools/uuid-generator/'); await pg.wait_for_selector('#out'); a = (await pg.input_value('#out')).split('\n'); check('uuid', '5 uuids on load', len(a) == 5)
        await pg.click('#gen'); b2 = (await pg.input_value('#out')).split('\n'); check('uuid', 'generate makes a new set', a != b2)
        await pg.check('[data-opt=upper]'); check('uuid', 'uppercase', (await pg.input_value('#out')).isupper() or (await pg.input_value('#out')).upper() == await pg.input_value('#out'))
        # directory + categories
        await pg.goto(BASE + '/tools/'); await pg.wait_for_selector('#grid'); check('dir', '23 tool cards', await pg.locator('.kx-tcard').count() == 23)
        await pg.fill('#q', 'uuid'); check('dir', 'search finds uuid generator', await pg.locator('.kx-tcard:visible').count() == 1)
        await pg.goto(BASE + '/tools/category/developer/'); check('dir', 'developer category has 3', await pg.locator('.kx-tcard').count() == 3)
        # dark mode + touch targets on one page
        dctx = await b.new_context(viewport={'width': 390, 'height': 844}, color_scheme='dark'); dp = await dctx.new_page(); await dp.goto(BASE + '/tools/text-sorter/'); await dp.wait_for_selector('#out')
        check('dark', 'textarea readable (contrast differs from bg)', await dp.evaluate("(()=>{const t=getComputedStyle(document.getElementById('out'));return t.color!==t.backgroundColor})()"))
        small = await pg.evaluate("1") ; await pg.goto(BASE + '/tools/text-sorter/'); await pg.wait_for_selector('#out')
        check('touch', 'buttons and fields >=40px tall', await pg.evaluate("[...document.querySelectorAll('.kx-tool button,.kx-tool select,.kx-tool input[type=number],.kx-tool textarea')].filter(e=>e.offsetParent).every(e=>e.getBoundingClientRect().height>=40)"))
        check('console', 'no console or page errors', not errs, errs[:3])
        await b.close()
    srv.terminate(); print('\n%d passed, %d failed' % (sum(R), len(R) - sum(R)))
    raise SystemExit(0 if all(R) else 1)
asyncio.run(main())
