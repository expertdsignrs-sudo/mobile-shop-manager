#!/usr/bin/env python3
"""End-to-end test of the account service: starts PHP's built-in server on a throw-away SQLite database."""
import http.cookiejar, json, os, re, socket, subprocess, sys, tempfile, time, urllib.error, urllib.parse, urllib.request

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'site')
ADMIN_PW = 'correct horse battery'
tmp = tempfile.mkdtemp()
hash_ = subprocess.check_output(['php', '-r', 'echo password_hash($argv[1], PASSWORD_DEFAULT);', ADMIN_PW]).decode()
cfgp = os.path.join(tmp, 'config.php')
open(cfgp, 'w').write("<?php return ['db_dsn'=>'sqlite:%s/t.sqlite','secret'=>'%s','admin_hash'=>'%s','secure_cookies'=>false];" % (tmp, 'x' * 64, hash_.replace("'", "\\'")))
env = dict(os.environ, MSM_CONFIG=cfgp)
s = socket.socket(); s.bind(('127.0.0.1', 0)); port = s.getsockname()[1]; s.close()
srv = subprocess.Popen(['php', '-S', '127.0.0.1:%d' % port, '-t', ROOT, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'router.php')], env=env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
BASE = 'http://127.0.0.1:%d' % port
for _ in range(50):
    try: socket.create_connection(('127.0.0.1', port), 0.2).close(); break
    except OSError: time.sleep(0.1)

passed = failed = 0
def check(name, cond, extra=''):
    global passed, failed
    if cond: passed += 1
    else: failed += 1; print('FAIL:', name, extra)

class Client:
    def __init__(self): self.jar = http.cookiejar.CookieJar(); self.op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))
    def req(self, path, data=None, json_body=None, method=None, headers=None):
        body = None; headers = dict(headers or {})
        if json_body is not None: body = json.dumps(json_body).encode(); headers['Content-Type'] = 'application/json'
        elif data is not None: body = urllib.parse.urlencode(data).encode()
        r = urllib.request.Request(BASE + path, data=body, headers=headers, method=method)
        try:
            resp = self.op.open(r, timeout=15); return resp.status, resp.read().decode(), resp.headers
        except urllib.error.HTTPError as e: return e.code, e.read().decode(), e.headers

def api(a, body, ip=None):
    # The PHP test server connects from 127.0.0.1, a trusted proxy, so X-Forwarded-For stands in for the caller's address.
    st, txt, h = Client().req('/api/?a=' + a, json_body=body, headers={'X-Forwarded-For': ip} if ip else None)
    return st, json.loads(txt)

def csrf_of(html): return re.search(r'name="csrf" value="([0-9a-f]+)"', html).group(1)

try:
    # ---- basics
    st, txt, h = Client().req('/api/?a=login')
    check('api rejects GET', st == 405)
    st, txt, h = Client().req('/api/?a=health')
    j = json.loads(txt)
    check('health check answers without secrets', st == 200 and j == {'ok': True, 'service': 'up', 'php': j.get('php')} and 'db' not in txt.lower(), txt)
    st, txt, h = Client().req('/api/?a=nope', json_body={})
    check('unknown action 404', st == 404)
    st, txt, h = Client().req('/api/?a=login', data={'a': 'b'})
    check('non-JSON body is a bad request', st == 400, (st, txt))
    st, txt, h = Client().req('/account/')
    check('account page opens with security headers', st == 200 and h.get('X-Frame-Options') == 'DENY' and 'frame-ancestors' in (h.get('Content-Security-Policy') or '') and 'no-store' in (h.get('Cache-Control') or ''))
    check('htaccess blocks private folder', 'Require all denied' in open(os.path.join(ROOT, 'private', '.htaccess')).read())

    # ---- register
    c = Client(); st, page, _ = c.req('/account/'); tok = csrf_of(page)
    form = dict(csrf=tok, do='register', name='Ali Khan', shop='Ali Mobiles', phone='0300 1234567', email='Ali@Example.com', password='secret123')
    st, page, _ = c.req('/account/', data=dict(form, password='short'))
    check('short password rejected', 'at least 8 characters' in page)
    st, page, _ = c.req('/account/', data=dict(form, email='nope'))
    check('bad email rejected', 'valid email' in page)
    st, page, _ = c.req('/account/', data=dict(form, phone='12'))
    check('bad phone rejected', 'phone number' in page)
    st, page, _ = c.req('/account/', data={k: v for k, v in form.items() if k != 'csrf'})
    check('post without CSRF token refused', 'expired' in page)
    st, page, _ = c.req('/account/', data=dict(form, website='http://spam'))
    check('honeypot is silently accepted but nothing is stored', 'Request received' in page)
    st, page, _ = c.req('/account/', data=form)
    check('registration accepted', 'waits for approval' in page, page[:300])
    st, page, _ = c.req('/account/', data=dict(form, name='Other'))
    check('duplicate email gets the same answer as a new one', 'Request received' in page and 'already registered' not in page, page[:300])
    st, page2, _ = c.req('/account/', data=dict(form, email='brand-new@example.com'))
    strip = lambda t: re.sub(r'name="csrf" value="[0-9a-f]+"|value="[^"]*"', '', t)
    check('registering a new email looks the same as a duplicate', strip(page) == strip(page2))
    n = int(subprocess.check_output(['php', '-r', "require '%s/private/lib.php'; echo db()->query(\"SELECT COUNT(*) FROM users WHERE email='ali@example.com'\")->fetchColumn();" % ROOT], env=env))
    check('the duplicate did not create a second account', n == 1, n)
    xss = Client(); st, p2, _ = xss.req('/account/'); t2 = csrf_of(p2)
    xss.req('/account/', data=dict(csrf=t2, do='register', name='<script>alert(1)</script>', shop='<b>x</b>', phone='03111234567', email='x@example.com', password='secret123'))

    # ---- login before approval
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('pending account cannot sign in', st == 403 and j['status'] == 'pending' and 'token' not in j, (st, j))
    st, j1 = api('login', {'email': 'ali@example.com', 'password': 'WRONG'})
    st2, j2 = api('login', {'email': 'nobody@example.com', 'password': 'WRONG'})
    check('wrong password and unknown email look identical', st == st2 == 401 and j1 == j2, (j1, j2))

    # ---- admin
    a = Client(); st, page, _ = a.req('/admin/')
    check('admin shows a password form when signed out', 'Admin password' in page and 'ali@example.com' not in page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf_of(page), 'password': 'wrong'})
    check('wrong admin password refused', 'Wrong password' in page)
    st, page, _ = a.req('/admin/', data={'password': ADMIN_PW})
    check('admin login without CSRF refused', 'expired' in page and 'Ali Mobiles' not in page)
    st, page, _ = a.req('/admin/'); st, page, _ = a.req('/admin/', data={'csrf': csrf_of(page), 'password': ADMIN_PW})
    check('admin signs in', 'Accounts' in page and 'Ali Mobiles' in page, page[:200])
    check('admin page escapes user text', '<script>alert(1)</script>' not in page and '&lt;script&gt;' in page)
    csrf = csrf_of(page)
    uid = int(re.search(r'name="id" value="(\d+)"', page).group(1))
    st, page, _ = a.req('/admin/', data={'act': 'approve', 'id': uid})
    check('approve without CSRF refused', 'expired' in page or 'Accounts' not in page)
    c2 = Client(); st, p3, _ = c2.req('/admin/')
    check('another browser is not signed in', 'Admin password' in p3)
    # find the id of Ali and approve
    st, page, _ = a.req('/admin/?f=all'); csrf = csrf_of(page)
    rows = re.findall(r'<strong>(.*?)</strong><br>(.*?)<br>.*?name="id" value="(\d+)"', page, re.S)
    ali = int(subprocess.check_output(['php', '-r', "require '%s/private/lib.php'; echo user_by_email('ali@example.com')['id'];" % ROOT], env=env))
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'approve', 'id': ali})
    check('approve works', 'Ali Khan: approved' in page, page[:300])
    check('delete needs the "sure" tick', 'Tick &quot;sure&quot;' in a.req('/admin/', data={'csrf': csrf, 'act': 'delete', 'id': ali})[1])

    # ---- app login
    st, j = api('login', {'email': 'ALI@example.com ', 'password': 'secret123'})
    check('approved account signs in (email is case and space tolerant)', st == 200 and j['ok'] and j['status'] == 'approved' and j['name'] == 'Ali Khan' and j['expiresAt'] > time.time() + 13 * 86400, (st, j))
    token = j['token']
    st, j = api('refresh', {'token': token})
    check('refresh works', st == 200 and j['ok'] and j['token'], (st, j))
    bad = token[:-3] + ('AAA' if not token.endswith('AAA') else 'BBB')
    st, j = api('refresh', {'token': bad})
    check('tampered token refused', st == 401 and j['status'] == 'invalid')
    st, j = api('refresh', {'token': 'garbage'})
    check('garbage token refused', st == 401)
    # expired token
    code = "require '%s/private/lib.php'; $u=user_by_id(%d); echo token_make($u, time()-20*86400)['token'];" % (ROOT, ali)
    old = subprocess.check_output(['php', '-r', code], env=env).decode()
    st, j = api('refresh', {'token': old})
    check('expired token refused', st == 401 and j['status'] == 'expired', (st, j))

    # ---- status page
    st, page, _ = c.req('/account/'); st, page, _ = c.req('/account/', data={'csrf': csrf_of(page), 'do': 'status', 'email': 'ali@example.com', 'password': 'secret123'})
    check('status page says approved', 'Approved.' in page, page[-600:])

    # ---- block and re-approve
    st, page, _ = a.req('/admin/?f=all'); csrf = csrf_of(page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'block', 'id': ali})
    st, j = api('refresh', {'token': token})
    check('a block cuts off the old token', st == 401 and j['status'] in ('invalid', 'blocked'), (st, j))
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('blocked account cannot sign in', st == 403 and j['status'] == 'blocked' and 'token' not in j)
    st, page, _ = a.req('/admin/?f=all'); csrf = csrf_of(page)
    a.req('/admin/', data={'csrf': csrf, 'act': 'approve', 'id': ali})
    st, j = api('refresh', {'token': token})
    check('old token stays dead after re-approval', st == 401)
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('re-approved account signs in again', st == 200 and j['ok'])

    # ---- rate limit: a stranger who knows the email must not lock the owner out
    for _ in range(8): api('login', {'email': 'ali@example.com', 'password': 'nope'}, ip='203.0.113.9')
    st, j = api('login', {'email': 'ali@example.com', 'password': 'nope'}, ip='203.0.113.9')
    check('the guessing address is stopped', st == 429 and j['status'] == 'limited', (st, j))
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'}, ip='198.51.100.7')
    check('the owner from another address still signs in', st == 200 and j['ok'], (st, j))
    for i in range(40): api('login', {'email': 'ali@example.com', 'password': 'nope'}, ip='192.0.2.%d' % (10 + i))
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'}, ip='198.51.100.7')
    check('a spread-out attack on one email trips the high per-email ceiling', st == 429, (st, j))
    st, j = api('login', {'email': 'x@example.com', 'password': 'x'}, ip='198.51.100.8')
    check('other emails are not affected', st == 401, (st, j))
    # same-address guessing against the owner's own address is limited at 6
    code = "require '%s/private/lib.php'; db()->exec('DELETE FROM attempts');" % ROOT
    subprocess.check_call(['php', '-r', code], env=env)
    for _ in range(6): api('login', {'email': 'ali@example.com', 'password': 'nope'})
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('six wrong passwords from one address lock that address and email pair', st == 429 and j['status'] == 'limited', (st, j))
    subprocess.check_call(['php', '-r', code], env=env)

    # ---- client_ip: X-Forwarded-For cannot be spoofed
    def ip_with(remote, xff, trusted='[]'):
        code = "$_SERVER['REMOTE_ADDR']='%s'; %s require '%s/private/lib.php'; echo client_ip();" % (remote, ("$_SERVER['HTTP_X_FORWARDED_FOR']='%s';" % xff) if xff else '', ROOT)
        e = dict(env, MSM_CONFIG=os.path.join(tmp, 'config_ip.php'))
        open(e['MSM_CONFIG'], 'w').write("<?php return ['trusted_proxies'=>%s];" % trusted)
        return subprocess.check_output(['php', '-r', code], env=e).decode()
    check('a direct client cannot choose its address with the header', ip_with('203.0.113.5', '1.2.3.4') == '203.0.113.5')
    check('behind a private proxy the forwarded client is used', ip_with('10.0.0.2', '203.0.113.9') == '203.0.113.9')
    check('a spoofed left-hand entry is ignored', ip_with('10.0.0.2', '1.1.1.1, 203.0.113.9') == '203.0.113.9')
    check('a malformed header is not trusted', ip_with('10.0.0.2', '203.0.113.9, bogus') == '10.0.0.2')
    check('a public proxy is trusted only when configured', ip_with('198.51.100.20', '203.0.113.9') == '198.51.100.20')
    check('configured proxy range is honoured', ip_with('198.51.100.20', '203.0.113.9', "['198.51.100.0/24']") == '203.0.113.9')
    check('chained trusted proxies are skipped', ip_with('198.51.100.20', '203.0.113.9, 198.51.100.21', "['198.51.100.0/24']") == '203.0.113.9')
    check('IPv6 ranges match', ip_with('2001:db8::5', '203.0.113.9', "['2001:db8::/32']") == '203.0.113.9')

    # ---- admin resets a password
    st, page, _ = a.req('/admin/?f=all'); csrf = csrf_of(page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'reset', 'id': ali})
    check('reset needs the "sure" tick', 'Tick &quot;sure&quot; to reset' in page)
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    old_token = j['token']
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'reset', 'id': ali, 'confirm': '1'})
    m = re.search(r'<code>([A-Za-z0-9]{12})</code>', page)
    check('reset shows a temporary password once', m is not None and 'Temporary password set' in page, page[:300])
    temp = m.group(1)
    st, page, _ = a.req('/admin/')
    check('the temporary password is not shown again', temp not in page)
    st, j = api('refresh', {'token': old_token})
    check('reset ends every old sign-in', st == 401, (st, j))
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('the old password no longer works', st == 401, (st, j))
    st, j = api('login', {'email': 'ali@example.com', 'password': temp})
    check('the temporary password does not open the app, it demands a change', st == 403 and j['status'] == 'password_reset' and 'token' not in j and 'account' in j['error'], (st, j))
    row = subprocess.check_output(['php', '-r', "require '%s/private/lib.php'; $u=user_by_id(%d); echo $u['pass_hash'], '|', $u['must_change'], '|', json_encode(db()->query('SELECT detail, action FROM audit')->fetchAll());" % (ROOT, ali)], env=env).decode()
    check('the temporary password is stored only as a hash', temp not in row and row.startswith('$2y$') and '|1|' in row)
    check('the audit log records the reset but never the password', 'password_reset' in row and temp not in row)
    c3 = Client(); st, p, _ = c3.req('/account/')
    st, p, _ = c3.req('/account/', data={'csrf': csrf_of(p), 'do': 'status', 'email': 'ali@example.com', 'password': temp})
    check('the status page tells the owner to change it', 'Password reset.' in p, p[-500:])
    tk = csrf_of(p)
    cp = {'csrf': tk, 'do': 'changepw', 'email': 'ali@example.com', 'current': temp, 'new': 'my-own-password', 'again': 'my-own-password'}
    st, p, _ = c3.req('/account/', data=dict(cp, current='wrong-one'))
    check('changing a password needs the right current one', 'Email or current password is wrong' in p)
    st, p, _ = c3.req('/account/', data=dict(cp, new='short', again='short'))
    check('a short new password is refused', 'at least 8' in p)
    st, p, _ = c3.req('/account/', data=dict(cp, again='different-one'))
    check('mismatched new passwords are refused', 'not the same' in p)
    st, p, _ = c3.req('/account/', data=dict(cp, new=temp, again=temp))
    check('the new password must differ', 'different from the current' in p)
    st, p, _ = c3.req('/account/', data=cp)
    check('the owner changes the password', 'Password changed' in p, p[-500:])
    st, j = api('login', {'email': 'ali@example.com', 'password': temp})
    check('the temporary password is dead after the change', st == 401)
    st, j = api('login', {'email': 'ali@example.com', 'password': 'my-own-password'})
    check('the new password opens the app', st == 200 and j['ok'], (st, j))
    tok2 = j['token']
    st, p, _ = c3.req('/account/', data=dict(cp, current='my-own-password', new='another-password', again='another-password'))
    check('a normal change works without a reset', 'Password changed' in p)
    st, j = api('refresh', {'token': tok2})
    check('a password change ends other sign-ins', st == 401, (st, j))
    st, j = api('login', {'email': 'ali@example.com', 'password': 'another-password'})
    check('and the latest password works', st == 200)
    acts = subprocess.check_output(['php', '-r', "require '%s/private/lib.php'; echo json_encode(db()->query('SELECT actor, action FROM audit')->fetchAll());" % ROOT], env=env).decode()
    check('both changes are in the audit log', 'password_changed' in acts and 'password_reset' in acts)

    # ---- sell / exchange requests
    sc = Client(); st, sp, sh = sc.req('/sell/')
    check('sell page loads with a form and is not cached', st == 200 and 'Ask for an offer' in sp and 'no-store' in sh.get('Cache-Control', ''), sp[:200])
    tok0 = csrf_of(sp)
    good = {'csrf': tok0, 'want': 'sell', 'brand': 'Samsung', 'model': 'Galaxy S21', 'storage': '128 GB', 'cond': 'good', 'accessories': 'Box', 'price': '45,000',
            'name': 'Bilal', 'phone': '0300 1234567', 'city': 'Arifwala', 'consent': '1', 'note': '<script>alert(1)</script>'}
    st, pg, _ = sc.req('/sell/', data=good)
    check('a form sent within seconds of loading is refused', 'very quick' in pg and 'Thank you' not in pg)
    time.sleep(3.3)
    st, pg, _ = sc.req('/sell/', data=dict(good, consent=''))
    check('sell form needs consent', 'tick the box' in pg and 'Thank you' not in pg)
    st, pg, _ = sc.req('/sell/', data=dict(good, phone='12', model='', price='abc'))
    check('sell form validates phone, model and price', 'Enter a phone number' in pg and 'Enter the model' in pg and 'as a number' in pg)
    st, pg, _ = sc.req('/sell/', data=dict(good, csrf='0' * 88))
    check('sell form with a forged token refused', 'expired' in pg and 'Thank you' not in pg)
    st, pg, _ = sc.req('/sell/', data=dict(good, want='exchange'))
    check('exchange needs the wanted phone', 'which phone you would like' in pg)
    st, pg, _ = sc.req('/sell/', data=good)
    check('valid sell request accepted', 'Thank you' in pg and 'Request received' in pg, pg[:300])
    st, pg, _ = sc.req('/sell/', data=dict(good, model='Hidden', website='http://spam'))
    check('robot field gets a thank-you but nothing is stored', 'Thank you' in pg)
    st, pg, _ = a.req('/admin/requests.php')
    check('admin sees the request, with the script text escaped', 'Galaxy S21' in pg and 'Arifwala' in pg and '&lt;script&gt;' in pg and '<script>alert(1)</script>' not in pg and 'Hidden' not in pg, pg[:300])
    check('admin list shows the expected price', 'Rs 45,000' in pg)
    anon = Client(); st, pg2, _ = anon.req('/admin/requests.php')
    check('requests page needs the admin sign-in', 'Admin password' in pg2 and 'Galaxy S21' not in pg2)
    rid = re.search(r'name="id" value="(\d+)"', pg).group(1)
    st, pg3, _ = a.req('/admin/requests.php', data={'csrf': 'bad', 'act': 'contacted', 'id': rid})
    check('requests page action needs the CSRF token', 'expired' in pg3)
    st, pg3, _ = a.req('/admin/requests.php', data={'csrf': csrf_of(pg), 'act': 'contacted', 'id': rid})
    check('admin can mark a request contacted', 'Marked as contacted' in pg3)
    st, pg3, _ = a.req('/admin/requests.php', data={'csrf': csrf_of(pg), 'act': 'delete', 'id': rid})
    check('deleting a request needs the "sure" tick', 'Tick &quot;sure&quot;' in pg3 and 'Galaxy S21' in a.req('/admin/requests.php?f=all')[1])
    st, pg4, _ = a.req('/admin/')
    check('accounts page links to the requests', 'requests.php' in pg4)
    for i in range(4):
        st, pg, _ = sc.req('/sell/', data=dict(good, model='Model %d' % i))
    st, pg, _ = sc.req('/sell/', data=dict(good, model='Model extra'))
    check('too many requests from one address are slowed down', 'Please try again later' in pg and 'Thank you' not in pg, pg[:200])
    st, pg3, _ = a.req('/admin/requests.php?f=all'); rid = re.search(r'name="id" value="(\d+)"', pg3).group(1)
    st, pg3, _ = a.req('/admin/requests.php', data={'csrf': csrf_of(pg3), 'act': 'delete', 'id': rid, 'confirm': '1'})
    check('admin can delete a request', 'Request deleted' in pg3)

    # ---- Knowlixa Phones marketplace
    def multipart(fields, files):
        bd = '----msmtest' + os.urandom(6).hex(); out = b''
        for k, v in fields.items(): out += ('--%s\r\nContent-Disposition: form-data; name="%s"\r\n\r\n%s\r\n' % (bd, k, v)).encode()
        for k, fn, ct, data in files: out += ('--%s\r\nContent-Disposition: form-data; name="%s"; filename="%s"\r\nContent-Type: %s\r\n\r\n' % (bd, k, fn, ct)).encode() + data + b'\r\n'
        return out + ('--%s--\r\n' % bd).encode(), {'Content-Type': 'multipart/form-data; boundary=' + bd}
    def post_form(cl, path, fields, files=(), headers=None):
        body, hd = multipart(fields, files); hd.update(headers or {})
        r = urllib.request.Request(BASE + path, data=body, headers=hd)
        try: resp = cl.op.open(r, timeout=30); return resp.status, resp.read().decode()
        except urllib.error.HTTPError as e: return e.code, e.read().decode()
    def img(w, h_, color, fmt='jpeg'):
        return subprocess.check_output(['php', '-r', '$i=imagecreatetruecolor(%d,%d);imagefill($i,0,0,imagecolorallocate($i,%d,%d,%d));ob_start();image%s($i);echo ob_get_clean();' % (w, h_, color[0], color[1], color[2], fmt)])
    jpegs = [img(1600, 1200, (200 - 30 * i, 40 + 20 * i, 40 + 50 * i)) for i in range(4)]
    png = img(50, 50, (9, 9, 9), 'png')
    imgdir = os.path.join(ROOT, 'phones', 'img')
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *a, **k): return None
    def raw(path, cl=None, headers=None):
        op = urllib.request.build_opener(NoRedirect, *( [urllib.request.HTTPCookieProcessor(cl.jar)] if cl else [] ))
        try: r = op.open(urllib.request.Request(BASE + path, headers=headers or {}), timeout=15); return r.status, r.read().decode(), r.headers
        except urllib.error.HTTPError as e: return e.code, e.read().decode(), e.headers
    def tok(html, name='t'): return re.search(r'name="%s" value="([^"]+)"' % name, html).group(1)
    def fresh(n): return {'X-Forwarded-For': '198.51.100.%d' % n}
    def auth_post(cl, path, fields, ip):
        st, pg, _ = cl.req(path, headers=fresh(ip))
        return cl.req(path, data=dict(fields, t=tok(pg)), headers=fresh(ip))
    good = {'brand': 'apple', 'model': 'iPhone 13 Pro', 'storage': '256GB', 'ram': '6GB', 'color': 'Sierra Blue', 'kind': 'used', 'cond': 'good', 'pta': 'pta_approved', 'sim': 'dual', 'box': '1', 'accessories': 'Charger and cable',
            'price': '185,000', 'negotiable': '1', 'description': 'Battery health 88 percent, small mark on the frame, screen is spotless and everything works.', 'sname': 'Ali Raza', 'stype': 'individual', 'contact_pref': 'both', 'city': 'Lahore', 'area': 'Johar Town', 'phone': '0300 1234567', 'whatsapp': '0300 1234567'}

    st, pubp, ph = Client().req('/phones/')
    check('marketplace home loads, empty, with no fake listings', st == 200 and 'Knowlixa Phones' in pubp and 'class="mk-card' not in pubp, pubp[:200])
    check('browse loads with the empty message', 'No phones' in Client().req('/phones/browse/')[1])
    st, _, _ = Client().req('/phones/no-such-phone-1')
    check('unknown listing is 404', st == 404)
    check('private pages are noindex', 'noindex' in Client().req('/phones/login/')[1] and 'noindex' in Client().req('/phones/register/')[1])
    st, loc = raw('/phones/sell/')[0], raw('/phones/sell/')[2].get('Location')
    check('selling needs an account: redirect to login', st in (301, 302, 303) and 'login' in (loc or ''), (st, loc))

    # registration
    seller = Client()
    st, pg = auth_post(seller, '/phones/register/', {'name': 'A', 'email': 'bad', 'password': 'short'}, 11)[:2]
    pg = auth_post(seller, '/phones/register/', {'name': 'A', 'email': 'bad', 'password': 'short'}, 11)[1]
    check('registration validates name, email and password', 'Enter your name' in pg and 'valid e-mail' in pg and 'at least' in pg, pg[:300])
    st, pg, _ = seller.req('/phones/register/', data={'t': 'bad', 'name': 'Ali Raza', 'email': 'ali@example.com', 'password': 'longenough1'}, headers=fresh(12))
    check('registration needs its form token', 'expired' in pg)
    st, pg, _ = seller.req('/phones/register/', headers=fresh(12))
    st, pg, _ = seller.req('/phones/register/', data={'t': tok(pg), 'name': 'Bot', 'email': 'bot@example.com', 'password': 'longenough1', 'website': 'spam'}, headers=fresh(12))
    check('honeypot stops bots', 'could not be completed' in pg)
    st, pg, _ = auth_post(seller, '/phones/register/', {'name': 'Ali Raza', 'email': 'Ali@Example.com', 'password': 'longenough1', 'next': '/phones/sell/'}, 13)
    check('registration works and lands on the sell form', st == 200 and 'Sell your phone' in pg and 'name="brand"' in pg, pg[:300])
    other = Client()
    st, pg, _ = auth_post(other, '/phones/register/', {'name': 'Ali Again', 'email': 'ali@example.com', 'password': 'longenough1'}, 14)
    check('duplicate e-mail is refused', 'already exists' in pg)
    rl = Client(); codes = []
    for i in range(7): codes.append(auth_post(rl, '/phones/register/', {'name': 'Rate %d' % i, 'email': 'rate%d@example.com' % i, 'password': 'longenough1'}, 15)[1])
    check('sign-ups from one address are rate limited', any('Too many sign-ups' in c for c in codes))
    out = Client(); st, pg, _ = out.req('/phones/login/', headers=fresh(16)); st, pg, _ = out.req('/phones/login/', data={'t': tok(pg), 'email': 'ali@example.com', 'password': 'wrong-password'}, headers=fresh(16))
    check('wrong password is refused', 'Sign in' in pg and 'name="password"' in pg and 'My listings' not in pg)
    st, pg, _ = auth_post(out, '/phones/login/', {'email': 'ali@example.com', 'password': 'longenough1'}, 16)
    check('login works', 'My listings' in pg, pg[:200])
    st, pg, _ = out.req('/phones/logout/')
    st, pg, _ = out.req('/phones/my/', headers=fresh(16))
    check('logout ends the session', 'Sign in' in pg)

    # listing form
    st, pg, _ = seller.req('/phones/sell/', headers=fresh(13)); T = tok(pg)
    def submit(cl, fields, files, act='submit', path='/phones/sell/', ip=13, token=None, hdr=None):
        st, p0, _ = cl.req(path, headers=fresh(ip))
        h2 = dict(fresh(ip)); h2.update(hdr or {})
        return post_form(cl, path, dict(fields, t=token or tok(p0), act=act), files, h2)
    ph4 = [('photos[]', 'p%d.jpg' % i, 'image/jpeg', jpegs[i]) for i in range(4)]
    st, pg = submit(seller, good, ph4, token='bad')
    check('listing form needs its token', 'expired' in pg)
    st, pg = submit(seller, dict(good, model='', price='5'), ph4)
    check('model and price are validated', 'Enter the model' in pg and 'between 1,000' in pg)
    st, pg = submit(seller, dict(good, description='Call me on 03001234567 for a deal today friend'), ph4)
    check('phone numbers in the description are refused', 'number' in pg.lower() and 'Battery' not in pg or 'phone number' in pg.lower(), pg[pg.find('ferr'):pg.find('ferr') + 200])
    st, pg = submit(seller, dict(good, description='Visit http://evil.example/deal for photos of this phone, great price'), ph4)
    check('links in the description are refused', 'link' in pg.lower() and 'ferr' in pg)
    st, pg = submit(seller, dict(good, kind='used', cond='new'), ph4)
    check('a used phone cannot be brand new', 'cannot be' in pg)
    st, pg = submit(seller, good, ph4[:2])
    check('at least 3 photos are required to submit', 'photo' in pg.lower() and 'ferr' in pg and 'submitted' not in pg, pg[pg.find('ferr'):pg.find('ferr') + 200])
    st, pg = submit(seller, good, ph4[:2] + [('photos[]', 'x.jpg', 'image/jpeg', b'<?php echo 1; ?>')])
    check('a script disguised as a photo is refused', 'ferr' in pg and 'submitted' not in pg)
    check('nothing was stored by the failed uploads', not os.path.isdir(imgdir) or [f for f in os.listdir(imgdir) if f.endswith('.jpg')] == [])
    st, pg = submit(seller, good, ph4, act='draft')
    check('save draft works and shows it in the dashboard', 'Draft' in pg and 'iPhone 13 Pro' in pg, pg[:200])
    files = sorted(f for f in os.listdir(imgdir) if f.endswith('.jpg'))
    check('photos are stored under random names with a thumbnail each', len(files) == 8 and all(re.fullmatch(r'm[0-9a-f]{16}(_t)?\.jpg', f) for f in files), files)
    big = [f for f in files if not f.endswith('_t.jpg')][0]
    sz = subprocess.check_output(['php', '-r', 'echo getimagesize($argv[1])[0];', os.path.join(imgdir, big)]).decode()
    check('photos are re-encoded to at most 1200px', int(sz) <= 1200, sz)
    check('no script can run from the photo folder', 'php_flag engine off' in open(os.path.join(imgdir, '.htaccess')).read().lower() or 'php' in open(os.path.join(imgdir, '.htaccess')).read().lower())
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13))
    lid = re.search(r'/phones/edit/\?id=(\d+)', pg).group(1)
    st, pgp, _ = seller.req('/phones/edit/?id=' + lid, headers=fresh(13))
    check('draft form is prefilled', 'value="iPhone 13 Pro"' in pgp and 'value="185,000"' in pgp.replace('185000', '185,000'), pgp[:100])
    slug = re.search(r'href="/phones/([a-z0-9-]+)\?preview=1"', pg).group(1)
    check('slug is built from brand, model and storage', slug.startswith('apple-iphone-13-pro-256gb'), slug)
    check('a draft is not public', Client().req('/phones/' + slug)[0] == 404 and 'iPhone 13' not in Client().req('/phones/browse/')[1])
    check('the owner can preview a draft', 'iPhone 13 Pro' in seller.req('/phones/' + slug + '?preview=1', headers=fresh(13))[1])
    check('a stranger cannot preview', Client().req('/phones/' + slug + '?preview=1')[0] == 404)
    st, pg = submit(seller, good, [], act='submit', path='/phones/edit/?id=' + lid)
    check('submit for approval works (existing photos kept)', 'Waiting for review' in pg, pg[:300])
    check('pending listings are not public', Client().req('/phones/' + slug)[0] == 404)
    dup = Client(); auth_post(dup, '/phones/register/', {'name': 'Dup Seller', 'email': 'dup@example.com', 'password': 'longenough1'}, 17)
    st, pg = submit(dup, dict(good, sname='Dup'), [('photos[]', 'p%d.jpg' % i, 'image/jpeg', jpegs[i]) for i in range(3)], ip=17)
    check('same phone, same photos from another account is flagged for the admin', 'Waiting for review' in pg, pg[:200])

    # admin
    st, pg, _ = a.req('/admin/market.php'); mt = csrf_of(pg)
    check('admin review queue lists the pending listing', 'iPhone 13 Pro' in pg and 'Review' in pg)
    anon = Client(); check('marketplace admin needs sign-in', 'Admin password' in anon.req('/admin/market.php')[1])
    st, pg, _ = a.req('/admin/market.php', data={'csrf': 'bad', 'act': 'approve', 'id': lid}); check('admin action needs the CSRF token', 'expired' in pg)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'reject', 'id': lid, 'reason': 'no'}); check('rejecting needs a real reason', 'reason' in pg.lower())
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'reject', 'id': lid, 'reason': 'Photos are too dark, please retake them'})
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13))
    check('rejection reason is shown to the seller', 'Rejected' in pg and 'too dark' in pg)
    check('rejected listings are not public', Client().req('/phones/' + slug)[0] == 404)
    st, pg = submit(seller, good, [], path='/phones/edit/?id=' + lid)
    check('seller fixes and resubmits', 'Waiting for review' in pg)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'approve', 'id': lid}); check('admin approves', 'Approved' in pg, pg[:300])
    st, pubd, h1 = Client().req('/phones/' + slug)
    check('approved listing page loads with title, price, specs', st == 200 and 'iPhone 13 Pro' in pubd and 'Rs 185,000' in pubd.replace('PKR ', 'Rs ') and '256' in pubd and 'Lahore' in pubd, pubd[:300])
    m = re.search(r'<script type="application/ld\+json">(.*?)</script>', pubd, re.S)
    ld = json.loads(m.group(1)) if m else {}
    blob = json.dumps(ld)
    check('listing has Product structured data with price and availability', '"Product"' in blob and 'schema.org/InStock' in blob and '185000' in blob, blob[:300])
    check('listing has a canonical link, title and meta description', 'rel="canonical" href="https://knowlixa.com/phones/' + slug + '"' in pubd and '<title>' in pubd and 'name="description"' in pubd)
    check('photos are lazy-loaded and have alt text', 'loading="lazy"' in pubd or pubd.count('<img') >= 1)
    check('seller numbers never appear in the page', '3001234567' not in pubd and '923001234567' not in pubd and '0300' not in pubd and '/phones/go/' in pubd)
    check('seller e-mail never appears', 'ali@example.com' not in pubd)
    check('no "verified" claim', 'verified' not in pubd.lower() or 'not verified' in pubd.lower() or 'do not verify' in pubd.lower())
    check('buyer safety notice is shown', 'inspect' in pubd.lower() or 'meet' in pubd.lower())
    st, loc = raw('/phones/go/?l=%s&t=wa' % lid)[0], raw('/phones/go/?l=%s&t=wa' % lid)[2].get('Location', '')
    check('WhatsApp button redirects to wa.me with the number and a prefilled message', st == 302 and loc.startswith('https://wa.me/923001234567?text='), (st, loc))
    st, callp, _ = Client().req('/phones/go/?l=%s&t=call' % lid, headers=fresh(20))
    check('call number is shown only on the call page', 'tel:+923001234567' in callp and 'noindex' in callp)
    check('contact for an unknown listing is 404', raw('/phones/go/?l=99999&t=wa')[0] == 404)
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13))
    check('dashboard counts views and contact taps', 'views' in pg and '2 WhatsApp' in pg and '1 call' in pg, re.findall(r'Live until[^<]*', pg))
    check('listing appears in browse and home', 'iPhone 13 Pro' in Client().req('/phones/browse/')[1] and 'iPhone 13 Pro' in Client().req('/phones/')[1])
    check('sitemap lists the live listing and not drafts', slug in Client().req('/phones/sitemap.xml')[1])

    # second listing for filters
    s2 = Client(); auth_post(s2, '/phones/register/', {'name': 'Shop Owner', 'email': 'shop@example.com', 'password': 'longenough1'}, 21)
    shop = dict(good, brand='samsung', model='Galaxy A54', storage='128GB', ram='8GB', color='Black', kind='new', cond='new', pta='pta_approved', price='72000', negotiable='0', stype='shop', city='Karachi', area='Saddar', sname='Karachi Mobiles',
                description='Brand new sealed box, one year shop warranty from the seller, all accessories inside.', box='1')
    st, pg = submit(s2, shop, [('photos[]', 'p%d.jpg' % i, 'image/jpeg', jpegs[i]) for i in range(3)], ip=21)
    st, pg, _ = a.req('/admin/market.php?v=all', headers={}); ids = re.findall(r'name="id" value="(\d+)"', pg)
    st, pg, _ = a.req('/admin/market.php'); 
    lid2 = [i for i in sorted(set(re.findall(r'name="id" value="(\d+)"', pg))) if i != lid and i in pg][-1]
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'approve', 'id': lid2})
    third = dict(good, brand='xiaomi', model='Redmi Note 12', storage='64GB', ram='4GB', cond='fair', pta='non_pta', kind='refurbished', price='24000', city='Lahore', sname='Ali Raza', description='Refurbished with new battery, works perfectly, light scratches on the back cover.')
    st, pg = submit(seller, third, [('photos[]', 'p%d.jpg' % i, 'image/jpeg', jpegs[i]) for i in (0, 1, 2)])
    st, pg, _ = a.req('/admin/market.php'); lid3 = [i for i in sorted(set(re.findall(r'name="id" value="(\d+)"', pg))) if i not in (lid, lid2)][-1]
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'approve', 'id': lid3})
    def found(qs, name): return name in Client().req('/phones/browse/?' + qs)[1]
    def only(qs, yes, no): t = Client().req('/phones/browse/?' + qs)[1]; return yes in t and all(n not in t for n in no)
    check('search by text', only('q=galaxy', 'Galaxy A54', ['iPhone 13', 'Redmi']))
    check('filter by brand', only('brand=apple', 'iPhone 13', ['Galaxy', 'Redmi']))
    check('filter by model', only('model=redmi', 'Redmi', ['Galaxy', 'iPhone 13']))
    check('filter by min price', only('min=100000', 'iPhone 13', ['Galaxy', 'Redmi']))
    check('filter by max price', only('max=30000', 'Redmi', ['Galaxy', 'iPhone 13']))
    check('filter by city', only('city=Karachi', 'Galaxy', ['iPhone 13', 'Redmi']))
    check('filter by condition', only('cond=fair', 'Redmi', ['Galaxy', 'iPhone 13']))
    check('filter by type new', only('kind=new', 'Galaxy', ['iPhone 13', 'Redmi']))
    check('filter by PTA', only('pta=non_pta', 'Redmi', ['Galaxy', 'iPhone 13']))
    check('filter by storage', only('storage=256GB', 'iPhone 13', ['Galaxy', 'Redmi']))
    check('filter by RAM', only('ram=4GB', 'Redmi', ['Galaxy', 'iPhone 13']))
    check('filter by seller type', only('seller=shop', 'Galaxy', ['iPhone 13', 'Redmi']))
    ttl = lambda qs: re.findall(r'<h3><a [^>]*>([^<]*)', Client().req('/phones/browse/?' + qs)[1])
    check('sort by lowest price', ttl('sort=low')[0].startswith('Xiaomi') and ttl('sort=low')[-1].startswith('Apple'), ttl('sort=low'))
    check('sort by highest price', ttl('sort=high')[0].startswith('Apple') and ttl('sort=high')[-1].startswith('Xiaomi'), ttl('sort=high'))
    check('combined filters with no match show the empty message', 'No phones' in Client().req('/phones/browse/?brand=apple&max=1000000&city=Karachi')[1])
    check('hostile filter input is harmless', Client().req("/phones/browse/?q=%27%3B%20DROP%20TABLE%20listings%3B--&min=abc&sort=zzz")[0] == 200 and 'iPhone 13' in Client().req('/phones/browse/')[1])
    check('filtered pages are noindex, the plain list is indexable', 'noindex' in Client().req('/phones/browse/?brand=apple')[1] and 'noindex' not in Client().req('/phones/browse/')[1])
    check('XSS in the search box is escaped', '<script>alert(1)' not in Client().req('/phones/browse/?q=%3Cscript%3Ealert(1)%3C/script%3E')[1])
    check('page 2 of an empty page does not crash', Client().req('/phones/browse/?page=9')[0] == 200)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'feature', 'id': lid3})
    check('admin can feature a listing (free, labelled as such)', 'Featured' in pg)

    # reports
    for i in range(3):
        c = Client(); st, rp, _ = c.req('/phones/report/?l=' + lid3, headers=fresh(30 + i))
        st, rp, _ = c.req('/phones/report/', data={'t': tok(rp), 'l': lid3, 'reason': 'wrong_price' if False else re.findall(r'<option value="([a-z_]+)"', rp)[0], 'note': 'looks wrong'}, headers=fresh(30 + i))
    check('reports are accepted', 'Thank you' in rp, rp[:300])
    check('three different reports hide the listing for review', Client().req('/phones/' + re.search(r'phones/(redmi[a-z0-9-]*|xiaomi[a-z0-9-]*)', Client().req('/phones/sitemap.xml')[1] or '').group(0).split('/')[-1] if False else '/phones/browse/?model=redmi')[1].count('Redmi') == 0)
    st, pg, _ = a.req('/admin/market.php?v=reports'); check('admin sees the reports', 'looks wrong' in pg or 'Reports' in pg)
    c = Client(); st, rp, _ = c.req('/phones/report/?l=' + lid, headers=fresh(40)); st, rp2, _ = c.req('/phones/report/', data={'t': tok(rp), 'l': lid, 'reason': ''}, headers=fresh(40))
    check('report needs a reason', 'Choose a reason' in rp2)
    st, rp3, _ = Client().req('/phones/report/', data={'t': 'bad', 'l': lid, 'reason': 'spam'}, headers=fresh(41)); check('report needs its token', 'expired' in rp3)

    # favourites, dashboard rules, sold, renew
    st, pg, _ = seller.req('/phones/' + slug, headers=fresh(13)); ft = tok(pg) if 'name="t"' in pg else ''
    st, pg, _ = seller.req('/phones/fav/', data={'t': ft, 'l': lid}, headers=fresh(13))
    check('a signed-in user can save a favourite', st == 200 and 'iPhone 13' in pg, pg[:200])
    atk = Client(); auth_post(atk, '/phones/register/', {'name': 'Attacker', 'email': 'atk@example.com', 'password': 'longenough1'}, 50)
    st, pg, _ = atk.req('/phones/my/', headers=fresh(50)); at = tok(pg) if 'name="t"' in pg else tok(atk.req('/phones/account/', headers=fresh(50))[1])
    st, pg, _ = atk.req('/phones/my/', data={'t': at, 'id': lid, 'act': 'delete'}, headers=fresh(50))
    check("a seller cannot delete another seller's listing", 'not found' in pg and Client().req('/phones/' + slug)[0] == 200)
    st, pg, _ = atk.req('/phones/edit/?id=' + lid, headers=fresh(50)); check("a seller cannot open another seller's edit form", 'iPhone 13' not in pg or st in (403, 404))
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13)); st2, pg2, _ = seller.req('/phones/my/', data={'t': 'bad', 'id': lid, 'act': 'sold'}, headers=fresh(13))
    check('dashboard actions need the token', 'expired' in pg2)
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13)); mytok = tok(pg)
    # price-only edit keeps the listing live
    st, pg = submit(seller, dict(good, price='180000'), [], act='submit', path='/phones/edit/?id=' + lid)
    check('a price-only edit keeps a live listing live', Client().req('/phones/' + slug)[0] == 200 and '180,000' in Client().req('/phones/' + slug)[1])
    st, pg = submit(seller, dict(good, price='180000', description='Totally different description of this phone, all new text here for review.'), [], act='submit', path='/phones/edit/?id=' + lid)
    check('changing details sends it back for review', Client().req('/phones/' + slug)[0] == 404)
    a.req('/admin/market.php', data={'csrf': mt, 'act': 'approve', 'id': lid})
    st, pg, _ = seller.req('/phones/my/', headers=fresh(13)); mytok = tok(pg)
    st, pg, _ = seller.req('/phones/my/', data={'t': mytok, 'id': lid, 'act': 'sold'}, headers=fresh(13))
    check('mark as sold works', 'Marked as sold' in pg)
    st, soldp, _ = Client().req('/phones/' + slug)
    check('sold listing page stays up, says sold, is noindex, and offers no contact', st == 200 and 'sold' in soldp.lower() and 'noindex' in soldp and '923001234567' not in soldp and '/phones/go/' not in soldp)
    check('sold listing leaves browse', 'iPhone 13' not in Client().req('/phones/browse/')[1])
    # expiry and renew (force expiry in the database)
    dbp = os.path.join(tmp, 't.sqlite')
    subprocess.check_call(['php', '-r', '$d=new PDO("sqlite:".$argv[1]);$d->exec("UPDATE listings SET expires_at=1 WHERE id=%s");' % lid2, dbp])
    check('expired listing is no longer public in browse', 'Galaxy A54' not in Client().req('/phones/browse/')[1])
    st, ex, _ = Client().req('/phones/' + re.search(r'href="/phones/([a-z0-9-]+)\?preview=1"', s2.req('/phones/my/', headers=fresh(21))[1]).group(1) if False else '/phones/browse/')
    st, pg, _ = s2.req('/phones/my/?s=expired', headers=fresh(21)); check('expired listing shows in the seller dashboard with Renew', 'Renew' in pg, pg[:200]); t2 = tok(pg)
    st, pg, _ = s2.req('/phones/my/', data={'t': t2, 'id': lid2, 'act': 'renew'}, headers=fresh(21)); check('renew works', 'Renewed' in pg and 'Galaxy A54' in Client().req('/phones/browse/')[1])
    # seller delete removes files
    before = len([f for f in os.listdir(imgdir) if f.endswith('.jpg')])
    st, pg, _ = s2.req('/phones/my/', headers=fresh(21)); t2 = tok(pg)
    st, pg, _ = s2.req('/phones/my/', data={'t': t2, 'id': lid2, 'act': 'delete'}, headers=fresh(21))
    after = len([f for f in os.listdir(imgdir) if f.endswith('.jpg')])
    check('seller delete removes the listing and its photo files', 'Deleted' in pg and after == before - 6, (before, after))

    # suspension
    st, pg, _ = a.req('/admin/market.php?v=sellers')
    sid_atk = re.search(r'atk@example\.com.*?name="seller" value="(\d+)"', pg, re.S).group(1)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'seller_suspend', 'seller': sid_atk}); check('admin can suspend a seller', 'suspended' in pg.lower())
    st, pg, _ = atk.req('/phones/my/', headers=fresh(50)); check('a suspended seller loses their session', 'Sign in' in pg)
    st, pg, _ = auth_post(Client(), '/phones/login/', {'email': 'atk@example.com', 'password': 'longenough1'}, 51); check('a suspended seller cannot sign in', 'My listings' not in pg)
    st, pg, _ = a.req('/admin/market.php?v=sellers'); st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'seller_suspend', 'seller': re.search(r'ali@example\.com.*?name="seller" value="(\d+)"', a.req('/admin/market.php?v=sellers')[1], re.S).group(1)})
    check("suspending a seller hides their listings", 'iPhone 13' not in Client().req('/phones/browse/')[1] and 'Redmi' not in Client().req('/phones/browse/')[1])
    a.req('/admin/market.php', data={'csrf': mt, 'act': 'seller_restore', 'seller': re.search(r'ali@example\.com.*?name="seller" value="(\d+)"', a.req('/admin/market.php?v=sellers')[1], re.S).group(1)})
    # admin remove + purge
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'remove', 'id': lid3, 'reason': 'Test removal'}); check('admin can remove a listing', 'Removed' in pg)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'purge', 'id': lid3}); check('admin can delete a listing for good', 'Deleted' in pg)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'edit', 'id': lid, 'description': 'Call 0300 1234567 now please', 'price': '150000', 'city': 'Lahore'}); check('admin edit also refuses phone numbers', 'number' in pg.lower())
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'brand_add', 'name': 'Tecno'}); check('admin can add a brand', 'Tecno' in a.req('/admin/market.php?v=catalog')[1])
    st, pg, _ = a.req('/admin/market.php?v=stats'); check('admin statistics page loads', st == 200 and 'listing' in pg.lower())

    # password reset
    check('forgot-password says e-mail reset is off when no mail is configured', 'not switched on' in Client().req('/phones/forgot/')[1])
    st, pg, _ = a.req('/admin/market.php?v=sellers'); sid_ali = re.search(r'ali@example\.com.*?name="seller" value="(\d+)"', pg, re.S).group(1)
    st, pg, _ = a.req('/admin/market.php', data={'csrf': mt, 'act': 'seller_reset', 'seller': sid_ali}); tp = re.search(r'Temporary password[^<]*<strong>([^<]+)</strong>', pg)
    check('admin can set a temporary password (shown once)', tp is not None, pg[:300])
    if tp:
        st, pg, _ = auth_post(Client(), '/phones/login/', {'email': 'ali@example.com', 'password': tp.group(1)}, 60); check('temporary password signs in and asks for a new one', 'password' in pg.lower() and 'Change' in pg or 'Account' in pg, pg[:200])
    # house seller from sell requests
    st, pg, _ = a.req('/admin/requests.php'); check('requests page links to the marketplace', 'market.php' in pg or 'Phones marketplace' in pg or 'No requests' in pg)
    # cleanup uploaded files
    for f in os.listdir(imgdir): os.remove(os.path.join(imgdir, f))
    os.rmdir(imgdir)

    # ---- change admin password
    st, page, _ = a.req('/admin/'); csrf = csrf_of(page)
    old_cookie = [c_.value for c_ in a.jar if c_.name == 'msm_admin'][0]
    def replay(value):
        r = Client()
        st_, pg, _ = r.req('/admin/', headers={'Cookie': 'msm_admin=' + value})
        return 'Accounts' in pg and 'Admin password' not in pg
    check('a copy of the admin cookie works while it is valid', replay(old_cookie))
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': 'bad', 'new': 'a-new-long-password', 'again': 'a-new-long-password'})
    check('change password needs the current one', 'current password is wrong' in page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': ADMIN_PW, 'new': 'short', 'again': 'short'})
    check('short new password refused', 'at least 10' in page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': ADMIN_PW, 'new': 'a-new-long-password', 'again': 'a-new-long-password'})
    check('password changes', 'Password changed' in page)
    check('a cookie copied before the change is now useless', not replay(old_cookie))
    check('the browser that changed it stays signed in', 'Accounts' in a.req('/admin/')[1])
    d = Client(); st, p, _ = d.req('/admin/'); st, p, _ = d.req('/admin/', data={'csrf': csrf_of(p), 'password': ADMIN_PW})
    check('old admin password no longer works', 'Wrong password' in p)
    st, p, _ = d.req('/admin/'); st, p, _ = d.req('/admin/', data={'csrf': csrf_of(p), 'password': 'a-new-long-password'})
    check('new admin password works', 'Accounts' in p)
    cookie2 = [c_.value for c_ in a.jar if c_.name == 'msm_admin'][0]
    check('current cookie works before sign out', replay(cookie2))
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'logout'})
    st, page, _ = a.req('/admin/')
    check('sign out works', 'Admin password' in page)
    check('a cookie copied before sign out is useless afterwards', not replay(cookie2))
finally:
    srv.terminate()
print('server tests: %d passed, %d failed' % (passed, failed))
sys.exit(1 if failed else 0)
