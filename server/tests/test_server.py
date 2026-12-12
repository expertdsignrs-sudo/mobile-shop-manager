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
    def req(self, path, data=None, json_body=None, method=None):
        body = None; headers = {}
        if json_body is not None: body = json.dumps(json_body).encode(); headers['Content-Type'] = 'application/json'
        elif data is not None: body = urllib.parse.urlencode(data).encode()
        r = urllib.request.Request(BASE + path, data=body, headers=headers, method=method)
        try:
            resp = self.op.open(r, timeout=15); return resp.status, resp.read().decode(), resp.headers
        except urllib.error.HTTPError as e: return e.code, e.read().decode(), e.headers

def api(a, body, raw=False):
    st, txt, h = Client().req('/api/?a=' + a, json_body=body)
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
    check('registration accepted', 'waiting for approval' in page, page[:300])
    st, page, _ = c.req('/account/', data=dict(form, name='Other'))
    check('duplicate email refused', 'already registered' in page)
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
    ali = [int(r[2]) for r in rows if r[0] == 'Ali Khan'][0]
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

    # ---- rate limit
    for _ in range(6): api('login', {'email': 'ali@example.com', 'password': 'nope'})
    st, j = api('login', {'email': 'ali@example.com', 'password': 'secret123'})
    check('too many wrong passwords locks the account for a while (even the right one)', st == 429 and j['status'] == 'limited', (st, j))

    # ---- change admin password
    st, page, _ = a.req('/admin/'); csrf = csrf_of(page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': 'bad', 'new': 'a-new-long-password', 'again': 'a-new-long-password'})
    check('change password needs the current one', 'current password is wrong' in page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': ADMIN_PW, 'new': 'short', 'again': 'short'})
    check('short new password refused', 'at least 10' in page)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'password', 'current': ADMIN_PW, 'new': 'a-new-long-password', 'again': 'a-new-long-password'})
    check('password changes', 'Password changed' in page)
    d = Client(); st, p, _ = d.req('/admin/'); st, p, _ = d.req('/admin/', data={'csrf': csrf_of(p), 'password': ADMIN_PW})
    check('old admin password no longer works', 'Wrong password' in p)
    st, p, _ = d.req('/admin/'); st, p, _ = d.req('/admin/', data={'csrf': csrf_of(p), 'password': 'a-new-long-password'})
    check('new admin password works', 'Accounts' in p)
    st, page, _ = a.req('/admin/', data={'csrf': csrf, 'act': 'logout'})
    st, page, _ = a.req('/admin/')
    check('sign out works', 'Admin password' in page)
finally:
    srv.terminate()
print('server tests: %d passed, %d failed' % (passed, failed))
sys.exit(1 if failed else 0)
