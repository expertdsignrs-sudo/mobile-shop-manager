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
srv = subprocess.Popen(['php', '-S', '127.0.0.1:%d' % port, '-t', ROOT], env=env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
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

    # ---- phones for sale
    def multipart(fields, files):
        bd = '----msmtest' + os.urandom(6).hex(); out = b''
        for k, v in fields.items(): out += ('--%s\r\nContent-Disposition: form-data; name="%s"\r\n\r\n%s\r\n' % (bd, k, v)).encode()
        for k, fn, ct, data in files: out += ('--%s\r\nContent-Disposition: form-data; name="%s"; filename="%s"\r\nContent-Type: %s\r\n\r\n' % (bd, k, fn, ct)).encode() + data + b'\r\n'
        return out + ('--%s--\r\n' % bd).encode(), {'Content-Type': 'multipart/form-data; boundary=' + bd}
    def post_form(cl, path, fields, files=()):
        body, hd = multipart(fields, files)
        r = urllib.request.Request(BASE + path, data=body, headers=hd)
        try: resp = cl.op.open(r, timeout=20); return resp.status, resp.read().decode()
        except urllib.error.HTTPError as e: return e.code, e.read().decode()
    jpeg = subprocess.check_output(['php', '-r', '$i=imagecreatetruecolor(1600,1200);imagefill($i,0,0,imagecolorallocate($i,200,40,40));ob_start();imagejpeg($i);echo ob_get_clean();'])
    png = subprocess.check_output(['php', '-r', '$i=imagecreatetruecolor(50,50);ob_start();imagepng($i);echo ob_get_clean();'])
    st, pubp, ph = Client().req('/phones/')
    check('phones page loads and shows the empty message', st == 200 and 'No phones are listed' in pubp and 'Phones' in pubp, pubp[:200])
    anon = Client(); st, pg2, _ = anon.req('/admin/phones.php')
    check('phones admin page needs the admin sign-in', 'Admin password' in pg2)
    st, pg, _ = a.req('/admin/phones.php'); tk = csrf_of(pg)
    base = {'csrf': tk, 'act': 'add', 'brand': 'Samsung', 'model': 'Galaxy A54', 'storage': '128 GB', 'cond': 'good', 'price': '52,000', 'details': 'PTA approved <b>box</b>'}
    st, pg = post_form(a, '/admin/phones.php', dict(base, csrf='bad'))
    check('adding a phone needs the CSRF token', 'expired' in pg)
    st, pg = post_form(a, '/admin/phones.php', dict(base, price='abc'))
    check('price must be a number', 'as a number' in pg)
    st, pg = post_form(a, '/admin/phones.php', dict(base, model=''))
    check('model is required', 'Enter the model' in pg)
    st, pg = post_form(a, '/admin/phones.php', base, [('photos[]', 'x.jpg', 'image/jpeg', b'<?php echo 1; ?>')])
    check('a non-image file is refused', 'JPEG, PNG or WebP' in pg and 'Added' not in pg, pg[:300])
    st, pg = post_form(a, '/admin/phones.php', base, [('photos[]', 'a%d.jpg' % i, 'image/jpeg', jpeg) for i in range(4)])
    check('more than three photos are refused', 'at most 3' in pg and 'Added' not in pg)
    imgdir = os.path.join(ROOT, 'phones', 'img')
    check('a refused upload leaves no photo files behind', not os.path.isdir(imgdir) or [f for f in os.listdir(imgdir) if f.endswith('.jpg')] == [])
    st, pg = post_form(a, '/admin/phones.php', base, [('photos[]', 'front.jpg', 'image/jpeg', jpeg), ('photos[]', 'back.png', 'image/png', png)])
    check('admin adds a phone with two photos', 'Added' in pg, pg[:300])
    files = [f for f in os.listdir(imgdir) if f.endswith('.jpg')]
    check('photos are stored as re-encoded jpg files with random names', len(files) == 2 and all(re.fullmatch(r'[0-9a-f]{16}\.jpg', f) for f in files), files)
    dims = subprocess.check_output(['php', '-r', 'echo implode("x", array_slice(getimagesize($argv[1]), 0, 2));', os.path.join(imgdir, sorted(files, key=lambda f: -os.path.getsize(os.path.join(imgdir, f)))[0])]).decode()
    check('big photos are scaled down to 1200 px wide', dims.startswith('1200x'), dims)
    st, pubp, ph = Client().req('/phones/')
    check('public page shows the phone, price and photos', 'Galaxy A54' in pubp and 'Rs 52,000' in pubp and pubp.count('/phones/img/') == 2 and 'Ask about this phone' in pubp and '128 GB' in pubp, pubp[:400])
    check('phone details are escaped on the public page', '&lt;b&gt;box&lt;/b&gt;' in pubp and '<b>box</b>' not in pubp)
    check('public page has no seller data and is not an open frame', 'Ali' not in pubp and ph.get('X-Frame-Options') == 'DENY')
    with urllib.request.urlopen(BASE + '/phones/img/' + files[0], timeout=15) as ir:
        check('a photo is served as an image', ir.status == 200 and 'image/jpeg' in ir.headers.get('Content-Type', '') and ir.read(2) == b'\xff\xd8')
    st, pg, _ = a.req('/admin/phones.php'); pid = re.search(r'name="id" value="(\d+)"', pg).group(1); tk = csrf_of(pg)
    st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'price', 'id': pid, 'price': '49500'})
    check('admin changes the price', 'Price updated' in pg3)
    check('new price shows on the public page', 'Rs 49,500' in Client().req('/phones/')[1])
    st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'sold', 'id': pid})
    check('marking a phone sold removes it from the public page', 'Marked as sold' in pg3 and 'Galaxy A54' not in Client().req('/phones/')[1])
    st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'live', 'id': pid})
    check('showing it again puts it back', 'Galaxy A54' in Client().req('/phones/')[1])
    st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'hidden', 'id': pid})
    check('hiding a phone removes it from the public page', 'Galaxy A54' not in Client().req('/phones/')[1])
    st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'delete', 'id': pid})
    check('deleting a phone needs the "sure" tick', 'Tick &quot;sure&quot;' in pg3 and len(os.listdir(imgdir)) >= 2)
    # "List this phone" from a request: needs a request first
    sc2 = Client(); xf = {'X-Forwarded-For': '203.0.113.9'}; st, sp, _ = sc2.req('/sell/', headers=xf); t0 = csrf_of(sp); time.sleep(3.2)
    st, pg, _ = sc2.req('/sell/', headers=xf, data={'csrf': t0, 'want': 'sell', 'brand': 'Oppo', 'model': 'Reno 8', 'storage': '256 GB', 'cond': 'like_new', 'name': 'Bilal', 'phone': '0301 7654321', 'city': 'Arifwala', 'consent': '1'})
    check('a request to list from is created', 'Thank you' in pg, pg[:200])
    st, pg, _ = a.req('/admin/requests.php')
    m = re.search(r'phones\.php\?from=(\d+)', pg)
    check('requests page offers "List this phone"', m is not None)
    st, pg, _ = a.req('/admin/phones.php?from=' + m.group(1))
    check('the add form starts filled from the request', 'value="Oppo"' in pg and 'value="Reno 8"' in pg and 'value="256 GB"' in pg and 'value="like_new" selected' in pg, pg[:200])
    tk = csrf_of(pg)
    st, pg = post_form(a, '/admin/phones.php', {'csrf': tk, 'act': 'add', 'from': m.group(1), 'brand': 'Oppo', 'model': 'Reno 8', 'storage': '256 GB', 'cond': 'like_new', 'price': '60000'})
    check('adding without photos works', 'Added' in pg)
    check('the public page shows it with a "no photo" box', 'Reno 8' in Client().req('/phones/')[1] and 'No photo yet' in Client().req('/phones/')[1])
    check('the request is marked done once the phone is listed', 'Reno 8' in a.req('/admin/requests.php?f=done')[1])
    st, pg, _ = a.req('/admin/phones.php?f=all'); tk = csrf_of(pg)
    for pid in sorted(set(re.findall(r'name="act" value="delete"><input type="hidden" name="id" value="(\d+)"', pg))):
        st, pg3, _ = a.req('/admin/phones.php', data={'csrf': tk, 'act': 'delete', 'id': pid, 'confirm': '1'})
    check('deleting phones removes their photo files', 'Phone deleted' in pg3 and [f for f in os.listdir(imgdir) if f.endswith('.jpg')] == [])
    st, pg, _ = a.req('/admin/requests.php?f=all'); tk = csrf_of(pg)
    for rid in sorted(set(re.findall(r'name="act" value="delete"><input type="hidden" name="id" value="(\d+)"', pg))):
        a.req('/admin/requests.php', data={'csrf': tk, 'act': 'delete', 'id': rid, 'confirm': '1'})
    os.remove(os.path.join(imgdir, '.htaccess')) if os.path.exists(os.path.join(imgdir, '.htaccess')) else None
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
