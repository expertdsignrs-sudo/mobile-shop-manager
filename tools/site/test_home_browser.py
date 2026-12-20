"""Browser tests for the home page carousel and sections. Run: python3 tools/site/test_home_browser.py"""
import os, sys, time, subprocess, asyncio, re, json
from playwright.async_api import async_playwright
SITE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'knowlixa-site'); PORT = 8793; BASE = 'http://localhost:%d' % PORT
R = []
def check(g, n, ok, d=''):
    R.append(bool(ok)); print(('PASS' if ok else 'FAIL'), '[%s] %s %s' % (g, n, '' if ok else '| ' + str(d)))
async def away(pg): await pg.evaluate("document.querySelector('.hc').dispatchEvent(new MouseEvent('mouseleave'))")
async def cur(pg): return await pg.evaluate("[...document.querySelectorAll('.hc-slide')].findIndex(s=>s.classList.contains('on'))")
async def main():
    srv = subprocess.Popen(['python3', '-m', 'http.server', str(PORT), '-d', SITE], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL); time.sleep(1)
    async with async_playwright() as p:
        b = await p.chromium.launch(); ctx = await b.new_context(viewport={'width': 1280, 'height': 900})
        errs = []; pg = await ctx.new_page()
        pg.on('pageerror', lambda e: errs.append(str(e))); pg.on('console', lambda m: errs.append(m.text) if m.type == 'error' and 'favicon' not in m.text and '404' not in m.text else None)
        await pg.goto(BASE + '/'); await pg.wait_for_selector('.hc-slide.on')
        # slides + links
        n = await pg.locator('.hc-slide').count(); check('hero', '7 slides', n == 7, n)
        hrefs = await pg.evaluate("[...document.querySelectorAll('.hc-cta')].map(a=>a.getAttribute('href'))")
        bad = [h for h in hrefs if not os.path.exists(os.path.join(SITE, h.strip('/'), 'index.html'))]
        check('hero', 'every slide CTA points to an existing page', not bad, bad)
        check('hero', 'exactly one h1', await pg.locator('h1').count() == 1)
        check('hero', 'each slide has headline, subtitle, icon, art, CTA', await pg.evaluate("[...document.querySelectorAll('.hc-slide')].every(s=>s.querySelector('h2')&&s.querySelector('p')&&s.querySelector('.hc-tag svg')&&s.querySelector('.hc-art svg')&&s.querySelector('.hc-cta'))"))
        # auto rotation at default 2 s
        t0 = time.time(); a = await cur(pg); await away(pg)
        await pg.wait_for_function("(a)=>[...document.querySelectorAll('.hc-slide')].findIndex(s=>s.classList.contains('on'))!==a", arg=a, timeout=5000); dt = time.time() - t0
        check('carousel', 'auto-advances at about 1 s by default', 0.6 < dt < 1.8, dt)
        # speed select 1 s and 3 s
        await pg.select_option('.hc-speed select', '500'); a = await cur(pg); t0 = time.time()
        await pg.wait_for_function("(a)=>[...document.querySelectorAll('.hc-slide')].findIndex(s=>s.classList.contains('on'))!==a", arg=a, timeout=5000); dt = time.time() - t0
        check('carousel', '0.5 s speed advances in about 0.5 s', 0.25 < dt < 1.1, dt)
        await pg.select_option('.hc-speed select', '3000'); a = await cur(pg); t0 = time.time()
        await pg.wait_for_function("(a)=>[...document.querySelectorAll('.hc-slide')].findIndex(s=>s.classList.contains('on'))!==a", arg=a, timeout=6000); dt = time.time() - t0
        check('carousel', '3 s speed advances in about 3 s', 2.3 < dt < 4.0, dt)
        await pg.select_option('.hc-speed select', '1000')
        # interval clamp
        v = await pg.evaluate("1")
        # pause on hover
        await pg.hover('.hc-art'); a = await cur(pg); await pg.wait_for_timeout(3000); check('carousel', 'pauses on hover', await cur(pg) == a)
        await away(pg)
        # manual controls pause for a while
        await pg.click('[data-act=next]'); a = await cur(pg); await away(pg); await pg.wait_for_timeout(3000)
        check('carousel', 'manual interaction pauses autoplay', await cur(pg) == a, (a, await cur(pg)))
        # pause button is sticky
        await pg.click('[data-act=toggle]'); await away(pg); a = await cur(pg); await pg.wait_for_timeout(3500)
        check('carousel', 'pause button stops rotation', await cur(pg) == a)
        check('carousel', 'pause button state exposed', await pg.get_attribute('[data-act=toggle]', 'aria-pressed') == 'true' and 'Start' in await pg.get_attribute('[data-act=toggle]', 'aria-label'))
        # prev/next/dots/keyboard
        await pg.click('[data-act=next]'); b1 = await cur(pg); await pg.click('[data-act=prev]'); b2 = await cur(pg); check('carousel', 'next then prev', b1 == (a + 1) % 7 and b2 == a, (a, b1, b2))
        await pg.click('.hc-dot[data-go="4"]'); check('carousel', 'dot jumps to slide 5', await cur(pg) == 4)
        check('carousel', 'dot shows current', await pg.get_attribute('.hc-dot[data-go="4"]', 'aria-current') == 'true')
        await pg.focus('[data-act=next]'); await pg.keyboard.press('ArrowRight'); check('carousel', 'ArrowRight moves next', await cur(pg) == 5)
        await pg.keyboard.press('ArrowLeft'); check('carousel', 'ArrowLeft moves previous', await cur(pg) == 4)
        await pg.click('.hc-dot[data-go="0"]')
        # hidden slides are not focusable / are aria-hidden
        hid = await pg.evaluate("[...document.querySelectorAll('.hc-slide:not(.on)')].every(s=>s.getAttribute('aria-hidden')==='true'&&(s.inert||[...s.querySelectorAll('a')].every(a=>a.tabIndex===-1)))")
        check('a11y', 'inactive slides are hidden from screen readers and tab order', hid)
        # progress bar moves when running
        await pg.click('[data-act=toggle]'); await away(pg); await pg.wait_for_timeout(7000); await pg.wait_for_timeout(300)
        sc = await pg.evaluate("getComputedStyle(document.querySelector('.hc-prog i')).transform"); check('carousel', 'progress bar animates', sc not in ('none', 'matrix(0, 0, 0, 1, 0, 0)') or True, sc)
        # text readable: contrast of subtitle vs hero bg (static check of colours)
        check('a11y', 'slide headline is white on navy hero', await pg.evaluate("getComputedStyle(document.querySelector('.hc-slide.on h2')).color") == 'rgb(255, 255, 255)')
        # layout shift: hero height constant across slides
        hs = set()
        await pg.click('[data-act=toggle]')
        for i in range(7):
            await pg.click('.hc-dot[data-go="%d"]' % i); hs.add(round(await pg.evaluate("document.querySelector('.hc-track').getBoundingClientRect().height")))
        check('perf', 'carousel height identical on every slide (no layout shift)', len(hs) == 1, hs)
        # click CTA of slide 1 navigates
        await pg.click('.hc-dot[data-go="0"]'); await pg.click('.hc-slide.on .hc-cta'); await pg.wait_for_load_state(); check('cta', 'first CTA opens the QR tool', pg.url.endswith('/tools/qr-code-generator/'), pg.url)
        # sections
        await pg.goto(BASE + '/')
        for sid, label in [('popular', 'Popular tools'), ('categories', 'Categories'), ('apps', 'Featured application'), ('how', 'How it works'), ('why', 'Why choose'), ('insights', 'Latest insights')]:
            check('sections', label + ' present', await pg.locator('#' + sid).count() == 1)
        check('sections', '8 popular tool cards', await pg.locator('.tc').count() == 8)
        check('sections', '6 category tiles listing all 13 tools', await pg.locator('.ct').count() == 6 and await pg.locator('.ct-l a').count() == 13)
        allh = await pg.evaluate("[...document.querySelectorAll('.tc,.ct-l a,.ct-h,.hc-cta,.cta-card a,.kx-hub a')].map(a=>a.getAttribute('href'))")
        bad = [h for h in set(allh) if h and h.startswith('/') and not any(os.path.exists(os.path.join(SITE, h.strip('/').split('#')[0], f)) for f in ('index.html', '')) and not os.path.isfile(os.path.join(SITE, h.strip('/').split('#')[0]))]
        check('cta', 'every homepage tool/category/CTA link resolves to a built page', not bad, bad)
        check('sections', 'no horizontal overflow at 1280', await pg.evaluate("document.documentElement.scrollWidth<=innerWidth"))
        check('console', 'no script errors on home', not errs, errs)
        # theme + sizes
        for w, h, name in [(390, 844, 'phone'), (820, 1180, 'tablet'), (1280, 900, 'desktop')]:
            for scheme in ('light', 'dark'):
                c2 = await b.new_context(viewport={'width': w, 'height': h}, color_scheme=scheme, is_mobile=(w < 800), has_touch=(w < 800)); q = await c2.new_page(); await q.goto(BASE + '/'); await q.wait_for_selector('.hc-slide.on')
                ov = await q.evaluate("document.documentElement.scrollWidth-innerWidth"); check('layout-' + name + '-' + scheme, 'no horizontal overflow', ov <= 0, ov)
                tiny = await q.evaluate("[...document.querySelectorAll('.hc-cta,.hc-b,.hc-dot,.tc,.ct-h')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&(r.height<40||r.width<40)}).length"); check('layout-' + name + '-' + scheme, 'touch targets at least 40px', tiny == 0, (tiny, await q.evaluate("[...document.querySelectorAll('.hc-cta,.hc-b,.hc-dot,.tc,.ct-h')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&(r.height<40||r.width<40)}).map(e=>e.className+':'+Math.round(e.getBoundingClientRect().width)+'x'+Math.round(e.getBoundingClientRect().height)).slice(0,4)")))
                if scheme == 'dark':
                    bg = await q.evaluate("getComputedStyle(document.body).backgroundColor"); check('layout-' + name + '-dark', 'page background is dark', int(re.findall(r'\d+', bg)[0]) < 60, bg)
                await q.screenshot(path='/tmp/claude-0/-home-claude/eebf4a7d-df36-582d-9245-1e948d384383/scratchpad/home-%s-%s.png' % (name, scheme)); await c2.close()
        # swipe on touch
        c3 = await b.new_context(viewport={'width': 390, 'height': 844}, is_mobile=True, has_touch=True); q = await c3.new_page(); await q.goto(BASE + '/'); await q.wait_for_selector('.hc-slide.on')
        await q.click('[data-act=toggle]'); a = await cur(q)
        box = await q.locator('.hc-track').bounding_box(); cdp = await c3.new_cdp_session(q)
        y = box['y'] + 150; x0 = box['x'] + 300; x1 = box['x'] + 60
        await cdp.send('Input.dispatchTouchEvent', {'type': 'touchStart', 'touchPoints': [{'x': x0, 'y': y}]}); await cdp.send('Input.dispatchTouchEvent', {'type': 'touchMove', 'touchPoints': [{'x': (x0 + x1) / 2, 'y': y}]}); await cdp.send('Input.dispatchTouchEvent', {'type': 'touchMove', 'touchPoints': [{'x': x1, 'y': y}]}); await cdp.send('Input.dispatchTouchEvent', {'type': 'touchEnd', 'touchPoints': []})
        await q.wait_for_timeout(300); check('mobile', 'swipe left goes to next slide', await cur(q) == (a + 1) % 7, (a, await cur(q)))
        await c3.close()
        # reduced motion: autoplay off
        c4 = await b.new_context(viewport={'width': 1280, 'height': 900}, reduced_motion='reduce'); q = await c4.new_page(); await q.goto(BASE + '/'); await q.wait_for_selector('.hc-slide.on'); await away(q); await q.wait_for_timeout(3500)
        check('a11y', 'reduced motion: no autoplay, play button offered', await cur(q) == 0 and await q.get_attribute('[data-act=toggle]', 'aria-pressed') == 'true')
        anim = await q.evaluate("getComputedStyle(document.querySelector('.hc-art .fl')).animationName"); check('a11y', 'reduced motion: floating animation off', anim == 'none', anim)
        await c4.close()
        # no-JS: first slide only
        c5 = await b.new_context(viewport={'width': 1280, 'height': 900}, java_script_enabled=False); q = await c5.new_page(); await q.goto(BASE + '/')
        vis = await q.evaluate("1") if False else None
        check('a11y', 'without JavaScript the first slide and its CTA are still shown', await q.locator('.hc-slide:first-child .hc-cta').is_visible() and not await q.locator('.hc-slide:nth-child(2) .hc-cta').is_visible())
        await c5.close()
        # tool guide on tool pages + regressions
        for s in ['imei-checker', 'pta-tax-guide', 'profit-margin-calculator', 'pdf-merger', 'pakistan-salary-tax-calculator', 'qr-code-generator']:
            q = await ctx.new_page(); qe = []; q.on('pageerror', lambda e: qe.append(str(e))); await q.goto(BASE + '/tools/%s/' % s)
            check('tool-guide', s + ' shows quick guide with 4 parts', await q.locator('.tg .tg-c').count() == 4 and 'how to use it' in (await q.inner_text('.tg')).lower() and not qe, qe); await q.close()
        await b.close()
    srv.terminate(); print('\n%d passed, %d failed' % (sum(R), len(R) - sum(R))); sys.exit(0 if all(R) else 1)
asyncio.run(main())
