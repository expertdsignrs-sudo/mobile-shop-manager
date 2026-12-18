<?php
declare(strict_types=1);

/* Knowlixa Phones: account pages, the seller dashboard and the listing form. Loaded by market_ui.php. */

/* ---------- accounts ---------- */

function mk_safe_next(string $n): string
{
    return preg_match('~^/phones/[A-Za-z0-9/_?=&%.-]*$~', $n) === 1 && !str_contains($n, '//') ? $n : '/phones/my/';
}

function route_login(?array $me): void
{
    $err = '';
    $next = mk_safe_next((string) ($_GET['next'] ?? $_POST['next'] ?? ''));
    if ($me && ($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
        mk_redirect($next);
    }
    $email = '';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $email = mk_clean((string) ($_POST['email'] ?? ''), 190);
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } else {
            [$s, $err] = seller_login($email, (string) ($_POST['password'] ?? ''));
            if ($s) {
                seller_cookie_set($s);
                mk_redirect((int) $s['must_change'] === 1 ? '/phones/account/' : $next);
            }
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Sign in</h1><p class="sub">To list or manage phones. You can browse without an account.</p></div><div class="panel"><form method="post" action="/phones/login/" novalidate>'
        . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="next" value="' . h($next) . '">'
        . '<label for="le">E-mail</label><input id="le" name="email" type="email" autocomplete="email" value="' . h($email) . '" required>'
        . '<label for="lp">Password</label><input id="lp" name="password" type="password" autocomplete="current-password" required>'
        . '<p class="actions"><button class="btn main" type="submit">Sign in</button></p></form>'
        . '<p class="fine"><a href="/phones/register/">Create an account</a> &middot; <a href="/phones/forgot/">Forgot your password?</a></p></div></div>';
    mk_page('Sign in | Knowlixa Phones', 'Sign in to list and manage your phones.', '/phones/login/', $body, ['noindex' => true, 'status' => $err !== '' ? 200 : 200], $me);
}

function route_register(?array $me): void
{
    $errors = [];
    $v = ['name' => '', 'email' => ''];
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $v = ['name' => mk_clean((string) ($_POST['name'] ?? ''), 80), 'email' => mk_clean((string) ($_POST['email'] ?? ''), 190)];
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (trim((string) ($_POST['website'] ?? '')) !== '') {
            $errors['form'] = 'This sign-up could not be completed.';
        } else {
            [$s, $errors] = seller_register($v['name'], $v['email'], (string) ($_POST['password'] ?? ''));
            if ($s) {
                seller_cookie_set($s);
                mk_redirect(mk_safe_next((string) ($_POST['next'] ?? '')) === '/phones/my/' ? '/phones/sell/' : mk_safe_next((string) $_POST['next']));
            }
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Create a seller account</h1><p class="sub">Free. Individuals and shops are both welcome. Your e-mail is not shown to buyers.</p></div><div class="panel"><form method="post" action="/phones/register/" novalidate>'
        . mk_err($errors, 'form') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="next" value="' . h((string) ($_GET['next'] ?? '')) . '">'
        . '<label for="rn">Your name</label><input id="rn" name="name" autocomplete="name" value="' . h($v['name']) . '" required>' . mk_err($errors, 'name')
        . '<label for="re">E-mail</label><input id="re" name="email" type="email" autocomplete="email" value="' . h($v['email']) . '" required>' . mk_err($errors, 'email')
        . '<label for="rp">Password (at least 8 characters)</label><input id="rp" name="password" type="password" autocomplete="new-password" required>' . mk_err($errors, 'password')
        . '<div class="hp" aria-hidden="true"><label>Leave this empty<input name="website" tabindex="-1" autocomplete="off"></label></div>'
        . '<p class="actions"><button class="btn main" type="submit">Create account</button></p></form>'
        . '<p class="fine">We do not verify e-mail addresses or phone numbers yet. Already registered? <a href="/phones/login/">Sign in</a>.</p></div></div>';
    mk_page('Create a seller account | Knowlixa Phones', 'Create a free seller account to list your phone.', '/phones/register/', $body, ['noindex' => true], $me);
}

function route_forgot(?array $me): void
{
    $sent = false;
    $err = '';
    if (!mk_mail_enabled()) {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>Reset your password</h1></div><div class="notice"><strong>Password reset by e-mail is not switched on yet.</strong> Please message us on WhatsApp from the <a href="/contact.html">contact page</a> and we will set a temporary password for your account.</div></div>';
        mk_page('Reset your password | Knowlixa Phones', 'Reset your password.', '/phones/forgot/', $body, ['noindex' => true], $me);
    }
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $email = normalize_email((string) ($_POST['email'] ?? ''));
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif (rate_over('mk-forgot:' . client_ip(), 5, 3600)) {
            $err = 'Too many requests. Please try again later.';
        } else {
            rate_add('mk-forgot:' . client_ip());
            $q = db()->prepare("SELECT * FROM sellers WHERE email = ? AND status = 'active' AND is_house = 0");
            $q->execute([$email]);
            if (($s = $q->fetch()) !== false) {
                $tok = bin2hex(random_bytes(24));
                db()->prepare('UPDATE sellers SET reset_hash = ?, reset_exp = ? WHERE id = ?')->execute([hash('sha256', $tok), time() + 3600, $s['id']]);
                mk_send_mail($email, 'Reset your Knowlixa Phones password', "Open this link within one hour to choose a new password:\n" . MK_SITE . '/phones/reset/?k=' . $tok . "\n\nIf you did not ask for this, ignore this message.");
            }
            $sent = true; // same answer whether or not the address exists
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Reset your password</h1></div>' . ($sent ? '<div class="notice">If an account exists for that e-mail, a reset link has been sent. It works for one hour.</div>'
        : '<div class="panel"><form method="post" action="/phones/forgot/" novalidate>' . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '">'
        . '<label for="fe">E-mail</label><input id="fe" name="email" type="email" autocomplete="email" required><p class="actions"><button class="btn main" type="submit">Send reset link</button></p></form></div>') . '</div>';
    mk_page('Reset your password | Knowlixa Phones', 'Reset your password.', '/phones/forgot/', $body, ['noindex' => true], $me);
}

function route_reset(?array $me): void
{
    $k = (string) ($_GET['k'] ?? $_POST['k'] ?? '');
    $s = null;
    if (preg_match('/^[0-9a-f]{48}$/', $k) === 1) {
        $q = db()->prepare("SELECT * FROM sellers WHERE reset_hash = ? AND reset_exp > ? AND status = 'active'");
        $q->execute([hash('sha256', $k), time()]);
        $s = $q->fetch() ?: null;
    }
    $err = '';
    if ($s && ($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $pw = (string) ($_POST['password'] ?? '');
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif (($err = password_problem($pw)) === '') {
            seller_set_password((int) $s['id'], $pw);
            $s = seller_by_id((int) $s['id']);
            seller_cookie_set($s);
            mk_redirect('/phones/my/');
        }
    }
    if (!$s) {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>This link has expired</h1><p class="sub"><a href="/phones/forgot/">Ask for a new reset link</a>.</p></div></div>';
    } else {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>Choose a new password</h1></div><div class="panel"><form method="post" action="/phones/reset/" novalidate>' . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '')
            . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="k" value="' . h($k) . '"><label for="np">New password (at least 8 characters)</label><input id="np" name="password" type="password" autocomplete="new-password" required>'
            . '<p class="actions"><button class="btn main" type="submit">Save password</button></p></form></div></div>';
    }
    mk_page('Choose a new password | Knowlixa Phones', 'Choose a new password.', '/phones/reset/', $body, ['noindex' => true], $me);
}

function route_logout(?array $me): void
{
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && $me && seller_post_ok($me)) {
        db()->prepare('UPDATE sellers SET session_ver = session_ver + 1 WHERE id = ?')->execute([$me['id']]);
    }
    seller_cookie_clear();
    mk_redirect('/phones/');
}

function mk_need_login(?array $me, string $next): array
{
    if ($me === null) {
        mk_redirect('/phones/login/?next=' . urlencode($next));
    }
    if ((int) $me['must_change'] === 1 && !str_starts_with($next, '/phones/account/')) {
        mk_redirect('/phones/account/');
    }
    return $me;
}

function route_account(?array $me): void
{
    $me = mk_need_login($me, '/phones/account/');
    $msg = '';
    $errors = [];
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        if (!seller_post_ok($me)) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (($_POST['act'] ?? '') === 'password') {
            $cur = (string) ($_POST['current'] ?? '');
            $new = (string) ($_POST['new'] ?? '');
            if (!password_verify($cur, (string) $me['pass_hash'])) {
                $errors['current'] = 'Your current password is not right.';
            } elseif (($pp = password_problem($new)) !== '') {
                $errors['new'] = $pp;
            } else {
                seller_set_password((int) $me['id'], $new);
                $me = seller_by_id((int) $me['id']) ?? $me;
                seller_cookie_set($me);
                $msg = 'Password changed.';
            }
        } else {
            [$v, $e] = mk_validate(['brand' => 'other', 'model' => 'x', 'pta' => 'unknown', 'sim' => 'unknown', 'cond' => 'good', 'kind' => 'used', 'price' => '1000',
                'sname' => $_POST['sname'] ?? '', 'stype' => $_POST['stype'] ?? '', 'phone' => $_POST['phone'] ?? '', 'whatsapp' => $_POST['whatsapp'] ?? '', 'contact_pref' => $_POST['contact_pref'] ?? '', 'city' => $_POST['city'] ?? '', 'area' => $_POST['area'] ?? ''], true);
            $e = array_intersect_key($e, array_flip(['sname', 'stype', 'phone', 'whatsapp', 'contact_pref', 'city']));
            if ($e) {
                $errors = $e;
            } else {
                db()->prepare('UPDATE sellers SET name=?, type=?, city=?, area=?, phone=?, whatsapp=?, contact_pref=? WHERE id=?')->execute([$v['sname'], $v['stype'], $v['city'], $v['area'], $v['phone'], $v['whatsapp'], $v['contact_pref'], $me['id']]);
                $me = seller_by_id((int) $me['id']) ?? $me;
                $msg = 'Saved.';
            }
        }
    }
    $favs = db()->prepare("SELECT l.*, b.name AS brand_name, s.type AS seller_type, (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover
        FROM favorites f JOIN listings l ON l.id = f.listing_id JOIN mk_brands b ON b.id = l.brand_id JOIN sellers s ON s.id = l.seller_id
        WHERE f.seller_id = ? AND l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) ORDER BY f.created_at DESC LIMIT 24");
    $favs->execute([$me['id'], time()]);
    $t = h(seller_token($me));
    $val = static fn(string $k, string $d = ''): string => h((string) ($_POST[$k] ?? $d));
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Your account</h1><p class="sub">' . h($me['email']) . '</p></div>'
        . ((int) $me['must_change'] === 1 ? '<div class="notice"><strong>Please choose your own password.</strong> You are using a temporary one.</div>' : '')
        . ($msg ? '<p class="msg-ok" role="status">' . h($msg) . '</p>' : '') . mk_err($errors, 'form')
        . '<div class="panel"><h2>Contact details and preferences</h2><form method="post" action="/phones/account/" novalidate><input type="hidden" name="t" value="' . $t . '">'
        . '<label for="an">Name</label><input id="an" name="sname" value="' . $val('sname', (string) $me['name']) . '">' . mk_err($errors, 'sname')
        . '<label for="at">Seller type</label><select id="at" name="stype">' . mk_opts(MK_SELLER_TYPE, (string) ($_POST['stype'] ?? $me['type'])) . '</select>'
        . '<label for="ac">City</label><input id="ac" name="city" value="' . $val('city', (string) $me['city']) . '">' . mk_err($errors, 'city')
        . '<label for="aa">Area</label><input id="aa" name="area" value="' . $val('area', (string) $me['area']) . '">'
        . '<label for="ap">Phone number (for calls)</label><input id="ap" name="phone" inputmode="tel" value="' . $val('phone', $me['phone'] ? mk_phone_pretty((string) $me['phone']) : '') . '">' . mk_err($errors, 'phone')
        . '<label for="aw">WhatsApp number</label><input id="aw" name="whatsapp" inputmode="tel" value="' . $val('whatsapp', $me['whatsapp'] ? mk_phone_pretty((string) $me['whatsapp']) : '') . '">' . mk_err($errors, 'whatsapp')
        . '<label for="ak">Buyers may contact me by</label><select id="ak" name="contact_pref">' . mk_opts(MK_CONTACT, (string) ($_POST['contact_pref'] ?? $me['contact_pref'])) . '</select>' . mk_err($errors, 'contact_pref')
        . '<p class="fine">Your numbers are never printed on listing pages. Buyers use the WhatsApp or Call buttons, and only the ones you allow here.</p>'
        . '<p class="actions"><button class="btn main" type="submit">Save</button></p></form></div>'
        . '<div class="panel"><h2>Change password</h2><form method="post" action="/phones/account/" novalidate><input type="hidden" name="t" value="' . $t . '"><input type="hidden" name="act" value="password">'
        . '<label for="cp">Current password</label><input id="cp" name="current" type="password" autocomplete="current-password">' . mk_err($errors, 'current')
        . '<label for="npw">New password</label><input id="npw" name="new" type="password" autocomplete="new-password">' . mk_err($errors, 'new')
        . '<p class="actions"><button class="btn alt" type="submit">Change password</button></p></form></div>'
        . '<h2>Saved phones</h2>' . ($favs->rowCount() >= 0 && ($rows = $favs->fetchAll()) ? mk_cards($rows) : '<p class="muted">You have not saved any phones.</p>')
        . '<form method="post" action="/phones/logout/"><input type="hidden" name="t" value="' . $t . '"><p class="actions"><button class="btn alt" type="submit">Sign out</button></p></form></div>';
    mk_page('Your account | Knowlixa Phones', 'Your seller account.', '/phones/account/', $body, ['noindex' => true], $me);
}

function route_fav(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $l = mk_listing((int) ($_POST['l'] ?? 0));
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && seller_post_ok($me) && $l && mk_public($l)) {
        try {
            db()->prepare('INSERT INTO favorites (seller_id, listing_id, created_at) VALUES (?,?,?)')->execute([$me['id'], $l['id'], time()]);
        } catch (PDOException $e) {
            // already saved
        }
        mk_redirect('/phones/' . $l['slug']);
    }
    mk_redirect('/phones/account/');
}

/* ---------- seller: dashboard ---------- */

function mk_state_label(string $s): string
{
    return ['draft' => 'Draft', 'pending' => 'Waiting for review', 'approved' => 'Live', 'rejected' => 'Rejected', 'sold' => 'Sold', 'expired' => 'Expired', 'removed' => 'Removed'][$s] ?? $s;
}

function route_my(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $msg = '';
    $err = '';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $l = mk_listing((int) ($_POST['id'] ?? 0));
        if (!seller_post_ok($me)) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif ($l === null || (int) $l['seller_id'] !== (int) $me['id']) {
            $err = 'That listing was not found.';
        } else {
            $act = (string) ($_POST['act'] ?? '');
            $st = mk_state($l);
            if ($act === 'sold' && in_array($st, ['approved', 'expired'], true)) {
                db()->prepare("UPDATE listings SET status = 'sold', sold_at = ?, updated_at = ? WHERE id = ?")->execute([time(), time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'sold');
                $msg = 'Marked as sold.';
            } elseif ($act === 'renew' && $st === 'expired') {
                db()->prepare("UPDATE listings SET expires_at = ?, renewed = renewed + 1, updated_at = ? WHERE id = ?")->execute([time() + MK_LIVE_DAYS * 86400, time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'renewed');
                $msg = 'Renewed for ' . MK_LIVE_DAYS . ' days.';
            } elseif ($act === 'withdraw' && in_array($st, ['pending', 'approved'], true)) {
                db()->prepare("UPDATE listings SET status = 'draft', updated_at = ? WHERE id = ?")->execute([time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'withdrawn');
                $msg = 'Moved back to drafts.';
            } elseif ($act === 'delete') {
                mk_delete_listing((int) $l['id']);
                $msg = 'Deleted.';
            } else {
                $err = 'That action is not available for this listing.';
            }
        }
    }
    $q = db()->prepare('SELECT l.*, b.name AS brand_name, (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover FROM listings l JOIN mk_brands b ON b.id = l.brand_id WHERE l.seller_id = ? ORDER BY l.updated_at DESC');
    $q->execute([$me['id']]);
    $rows = $q->fetchAll();
    $counts = ['all' => count($rows)];
    foreach ($rows as &$r) {
        $r['state'] = mk_state($r);
        $counts[$r['state']] = ($counts[$r['state']] ?? 0) + 1;
    }
    unset($r);
    $filter = (string) ($_GET['s'] ?? 'all');
    if ($filter !== 'all') {
        $rows = array_values(array_filter($rows, static fn($r) => $r['state'] === $filter));
    }
    $tabs = '<nav class="chips" aria-label="Filter">';
    foreach (['all' => 'All', 'approved' => 'Active', 'pending' => 'Pending', 'rejected' => 'Rejected', 'draft' => 'Drafts', 'sold' => 'Sold', 'expired' => 'Expired'] as $k => $label) {
        $tabs .= '<a href="/phones/my/?s=' . $k . '"' . ($filter === $k ? ' aria-current="page"' : '') . '>' . h($label) . ' (' . (int) ($counts[$k] ?? 0) . ')</a>';
    }
    $tabs .= '</nav>';
    $t = h(seller_token($me));
    $list = '';
    foreach ($rows as $r) {
        $tot = mk_totals((int) $r['id']);
        $st = $r['state'];
        $act = '<a class="btn alt sm" href="/phones/edit/?id=' . (int) $r['id'] . '">Edit</a>';
        if ($st === 'approved' || $st === 'sold') {
            $act .= ' <a class="btn alt sm" href="/phones/' . h($r['slug']) . '">View</a>';
        } else {
            $act .= ' <a class="btn alt sm" href="/phones/' . h($r['slug']) . '?preview=1">Preview</a>';
        }
        $post = static fn(string $a, string $label, string $cls = 'alt', string $confirm = ''): string => '<form method="post" action="/phones/my/" class="inline"><input type="hidden" name="t" value="' . $GLOBALS['__t'] . '"><input type="hidden" name="id" value="' . (int) $GLOBALS['__id'] . '"><input type="hidden" name="act" value="' . $a . '"><button class="btn ' . $cls . ' sm" type="submit"' . ($confirm ? ' data-confirm="' . h($confirm) . '"' : '') . '>' . $label . '</button></form>';
        $GLOBALS['__t'] = $t;
        $GLOBALS['__id'] = $r['id'];
        if ($st === 'approved') {
            $act .= ' ' . $post('sold', 'Mark sold') . ' ' . $post('withdraw', 'Unlist');
        } elseif ($st === 'expired') {
            $act .= ' ' . $post('renew', 'Renew', 'main') . ' ' . $post('sold', 'Mark sold');
        } elseif ($st === 'pending') {
            $act .= ' ' . $post('withdraw', 'Withdraw');
        }
        $act .= ' ' . $post('delete', 'Delete', 'alt', 'Delete this listing and its photos for good?');
        $list .= '<article class="mk-row"><div class="mk-row-img">' . (!empty($r['cover']) ? '<img src="' . h(mk_thumb((string) $r['cover'])) . '" width="120" height="90" loading="lazy" alt="">' : '<div class="mk-noimg">No photo</div>') . '</div>'
            . '<div class="mk-row-main"><h3>' . h($r['title']) . '</h3><p><span class="mk-state s-' . h($st) . '">' . h(mk_state_label($st)) . '</span> ' . h(mk_money((int) $r['price'])) . ' &middot; ' . h($r['city']) . '</p>'
            . ($st === 'rejected' && $r['reject_reason'] !== '' ? '<p class="ferr">Rejected: ' . h($r['reject_reason']) . ' Edit the listing and submit it again.</p>' : '')
            . ($st === 'approved' ? '<p class="fine">Live until ' . h(mk_date((int) $r['expires_at'])) . ' &middot; ' . $tot['views'] . ' views &middot; ' . $tot['wa'] . ' WhatsApp taps &middot; ' . $tot['calls'] . ' call taps</p>' : '')
            . ($st === 'expired' ? '<p class="fine">Expired on ' . h(mk_date((int) $r['expires_at'])) . '. Renew it to show it again.</p>' : '')
            . '<div class="mk-row-act">' . $act . '</div></div></article>';
    }
    $body = '<div class="wrap"><div class="mk-head"><h1>My listings</h1><p class="sub"><a class="btn main" href="/phones/sell/">Sell another phone</a> <a class="btn alt" href="/phones/account/">Contact preferences</a></p></div>'
        . ($msg ? '<p class="msg-ok" role="status">' . h($msg) . '</p>' : '') . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . $tabs
        . ($list ?: '<div class="notice">Nothing here yet. <a href="/phones/sell/">List your first phone</a>: it is free.</div>') . '</div>';
    mk_page('My listings | Knowlixa Phones', 'Manage your phone listings.', '/phones/my/', $body, ['noindex' => true, 'js' => true], $me);
}

/* ---------- seller: listing form ---------- */

function mk_form_values(?array $l, array $me): array
{
    $d = ['brand' => '', 'model' => '', 'storage' => '', 'ram' => '', 'color' => '', 'pta' => 'pta_approved', 'sim' => 'dual', 'cond' => 'good', 'kind' => 'used', 'box' => '1', 'accessories' => '',
        'price' => '', 'negotiable' => '1', 'description' => '', 'purchase_date' => '', 'reason' => '', 'city' => (string) $me['city'], 'area' => (string) $me['area'],
        'sname' => (string) $me['name'], 'stype' => (string) $me['type'], 'phone' => $me['phone'] ? mk_phone_pretty((string) $me['phone']) : '', 'whatsapp' => $me['whatsapp'] ? mk_phone_pretty((string) $me['whatsapp']) : '',
        'contact_pref' => (string) $me['contact_pref'], 'category_id' => '1'];
    if ($l) {
        foreach (['model', 'storage', 'ram', 'color', 'pta', 'sim', 'cond', 'kind', 'accessories', 'description', 'purchase_date', 'reason', 'city', 'area'] as $k) {
            $d[$k] = (string) $l[$k];
        }
        $d['brand'] = (string) $l['brand_slug'];
        $d['box'] = $l['box'] ? '1' : '0';
        $d['negotiable'] = $l['negotiable'] ? '1' : '0';
        $d['price'] = (string) $l['price'];
        $d['category_id'] = (string) $l['category_id'];
    }
    return $d;
}

function route_listing_form(?array $me, ?array $existing, bool $edit): void
{
    $path = $edit ? '/phones/edit/?id=' . (int) $existing['id'] : '/phones/sell/';
    $me = mk_need_login($me, $path);
    $errors = [];
    $vals = mk_form_values($existing, $me);
    if (!$edit && isset($_GET['from']) && ($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
        // the shop's own listing form, opened from a sell request in the admin panel
        foreach (['brand', 'model', 'storage', 'price'] as $k) {
            if (isset($_GET[$k])) {
                $vals[$k] = mk_clean((string) $_GET[$k], 80);
            }
        }
    }
    $ajax = ($_SERVER['HTTP_X_REQUESTED_WITH'] ?? '') === 'fetch';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        foreach ($vals as $k => $_) {
            if (isset($_POST[$k])) {
                $vals[$k] = (string) $_POST[$k];
            }
        }
        $vals['box'] = ($_POST['box'] ?? '') === '1' ? '1' : '0';
        $vals['negotiable'] = ($_POST['negotiable'] ?? '') === '1' ? '1' : '0';
        $submit = ($_POST['act'] ?? '') === 'submit';
        if (!seller_post_ok($me)) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (($_POST['act'] ?? '') === '' || !in_array($_POST['act'], ['draft', 'submit'], true)) {
            $errors['form'] = 'Choose Save draft or Submit for approval.';
        } else {
            [$v, $errors] = mk_validate($vals, $submit);
            if ($edit && $existing && in_array(mk_state($existing), ['sold', 'removed'], true)) {
                $errors['form'] = 'This listing can no longer be edited.';
            }
            if (!$errors && !$submit && ($v['brand_id'] === 0 || $v['model'] === '')) {
                $errors['form'] = 'A draft needs at least a brand and a model.';
            }
            if (!$errors) {
                [$lid, $errors] = mk_save_listing($me, $v, $existing, (string) ($_POST['seq'] ?? ''), $submit);
                if (!$errors) {
                    $dest = '/phones/my/?saved=' . ($submit ? 'submitted' : 'draft');
                    if ($ajax) {
                        secure_headers(true);
                        echo json_encode(['ok' => true, 'redirect' => $dest]);
                        exit;
                    }
                    mk_redirect($dest);
                }
            }
        }
        if ($ajax) {
            secure_headers(true);
            http_response_code(422);
            echo json_encode(['ok' => false, 'errors' => $errors]);
            exit;
        }
    }
    $t = h(seller_token($me));
    $v = static fn(string $k): string => h((string) ($vals[$k] ?? ''));
    $imgs = $existing ? mk_images((int) $existing['id']) : [];
    $ex = '';
    foreach ($imgs as $im) {
        $ex .= '<li data-tok="e' . (int) $im['id'] . '"><img src="' . h(mk_thumb($im['file'])) . '" width="120" height="90" alt="Saved photo"></li>';
    }
    $models = db()->query('SELECT DISTINCT name FROM mk_models WHERE active = 1 ORDER BY name LIMIT 400')->fetchAll(PDO::FETCH_COLUMN);
    $dl = '<datalist id="mk-models">' . implode('', array_map(static fn($m) => '<option value="' . h((string) $m) . '">', $models)) . '</datalist>';
    $cats = db()->query('SELECT id, name FROM mk_categories WHERE active = 1 ORDER BY id')->fetchAll();
    $catopts = '';
    foreach ($cats as $c) {
        $catopts .= '<option value="' . (int) $c['id'] . '"' . ((string) $c['id'] === (string) $vals['category_id'] ? ' selected' : '') . '>' . h($c['name']) . '</option>';
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>' . ($edit ? 'Edit your listing' : 'Sell your phone') . '</h1><p class="sub">Free to list. Our team checks every listing before it goes live.</p></div>'
        . ($edit && $existing && $existing['status'] === 'rejected' && $existing['reject_reason'] !== '' ? '<div class="notice"><strong>Rejected:</strong> ' . h($existing['reject_reason']) . ' Fix this and submit again.</div>' : '')
        . ($edit && $existing && $existing['status'] === 'approved' ? '<div class="notice">Changing the details or photos of a live listing sends it back for review. Changing only the price does not.</div>' : '')
        . mk_err($errors, 'form')
        . '<ol class="mk-steps" id="mk-steps" hidden><li>Phone</li><li>Price</li><li>Photos</li><li>You</li><li>Preview</li></ol>'
        . '<form id="mk-form" class="mk-form" method="post" action="' . h($path) . '" enctype="multipart/form-data" novalidate><input type="hidden" name="t" value="' . $t . '"><input type="hidden" name="seq" id="mk-seq" value="">'
        . '<fieldset data-step="1"><legend>1. Phone information</legend>'
        . '<label for="f-brand">Brand</label><select id="f-brand" name="brand" required>' . mk_brand_opts($vals['brand']) . '</select>' . mk_err($errors, 'brand')
        . '<label for="f-model">Model</label><input id="f-model" name="model" list="mk-models" value="' . $v('model') . '" placeholder="e.g. iPhone 13 Pro" maxlength="80" required>' . $dl . mk_err($errors, 'model')
        . '<div class="two"><div><label for="f-storage">Storage</label><input id="f-storage" name="storage" value="' . $v('storage') . '" placeholder="128GB" maxlength="12">' . mk_err($errors, 'storage') . '</div>'
        . '<div><label for="f-ram">RAM</label><input id="f-ram" name="ram" value="' . $v('ram') . '" placeholder="8GB" maxlength="12">' . mk_err($errors, 'ram') . '</div></div>'
        . '<label for="f-color">Colour</label><input id="f-color" name="color" value="' . $v('color') . '" maxlength="30">' . mk_err($errors, 'color')
        . (count($cats) > 1 ? '<label for="f-cat">Device type</label><select id="f-cat" name="category_id">' . $catopts . '</select>' : '<input type="hidden" name="category_id" value="' . h((string) $vals['category_id']) . '">')
        . '<div class="two"><div><label for="f-kind">Type</label><select id="f-kind" name="kind">' . mk_opts(MK_KIND, $vals['kind']) . '</select>' . mk_err($errors, 'kind') . '</div>'
        . '<div><label for="f-cond">Condition</label><select id="f-cond" name="cond">' . mk_opts(MK_COND, $vals['cond']) . '</select>' . mk_err($errors, 'cond') . '</div></div>'
        . '<div class="two"><div><label for="f-pta">PTA status</label><select id="f-pta" name="pta">' . mk_opts(MK_PTA, $vals['pta']) . '</select>' . mk_err($errors, 'pta') . '</div>'
        . '<div><label for="f-sim">SIM status</label><select id="f-sim" name="sim">' . mk_opts(MK_SIM, $vals['sim']) . '</select>' . mk_err($errors, 'sim') . '</div></div>'
        . '<label class="check"><input type="checkbox" name="box" value="1"' . ($vals['box'] === '1' ? ' checked' : '') . '> The box is included</label>'
        . '<label for="f-acc">Accessories included</label><input id="f-acc" name="accessories" value="' . $v('accessories') . '" maxlength="150" placeholder="Charger, cable, case">' . mk_err($errors, 'accessories') . '</fieldset>'
        . '<fieldset data-step="2"><legend>2. Price and description</legend>'
        . '<label for="f-price">Asking price (PKR)</label><input id="f-price" name="price" inputmode="numeric" value="' . $v('price') . '" required>' . mk_err($errors, 'price')
        . '<label class="check"><input type="checkbox" name="negotiable" value="1"' . ($vals['negotiable'] === '1' ? ' checked' : '') . '> Price is negotiable</label>'
        . '<label for="f-desc">Description</label><textarea id="f-desc" name="description" rows="6" maxlength="1500" placeholder="How the phone works, battery health, any marks or repairs. No phone numbers or links.">' . $v('description') . '</textarea>' . mk_err($errors, 'description')
        . '<div class="two"><div><label for="f-pd">Purchase date (optional)</label><input id="f-pd" name="purchase_date" type="date" value="' . $v('purchase_date') . '" max="' . date('Y-m-d') . '">' . mk_err($errors, 'purchase_date') . '</div>'
        . '<div><label for="f-reason">Reason for selling (optional)</label><input id="f-reason" name="reason" value="' . $v('reason') . '" maxlength="200">' . mk_err($errors, 'reason') . '</div></div></fieldset>'
        . '<fieldset data-step="3"><legend>3. Photos</legend><p class="fine">Upload real photos of this phone, at least ' . MK_MIN_PHOTOS . ' and up to ' . MK_MAX_PHOTOS . ': front, back, sides, screen condition, and the box and accessories. Stock photos are not allowed. The first photo is the cover. JPEG, PNG or WebP, up to 10 MB each; we resize them.</p>'
        . '<ul class="mk-photos" id="mk-photos">' . $ex . '</ul><p><label class="btn alt" for="f-photos">Choose photos</label><input id="f-photos" class="mk-file" type="file" name="photos[]" accept="image/jpeg,image/png,image/webp" multiple></p>' . mk_err($errors, 'photos') . '</fieldset>'
        . '<fieldset data-step="4"><legend>4. About you</legend><p class="fine">Your phone numbers are never printed on the listing. Buyers use the buttons you allow.</p>'
        . '<label for="f-sname">Your name</label><input id="f-sname" name="sname" value="' . $v('sname') . '" maxlength="80">' . mk_err($errors, 'sname')
        . '<div class="two"><div><label for="f-stype">Seller type</label><select id="f-stype" name="stype">' . mk_opts(MK_SELLER_TYPE, $vals['stype']) . '</select>' . mk_err($errors, 'stype') . '</div>'
        . '<div><label for="f-pref">Buyers may contact me by</label><select id="f-pref" name="contact_pref">' . mk_opts(MK_CONTACT, $vals['contact_pref']) . '</select>' . mk_err($errors, 'contact_pref') . '</div></div>'
        . '<div class="two"><div><label for="f-city">City</label><input id="f-city" name="city" value="' . $v('city') . '" maxlength="40">' . mk_err($errors, 'city') . '</div>'
        . '<div><label for="f-area">Area</label><input id="f-area" name="area" value="' . $v('area') . '" maxlength="60"></div></div>'
        . '<div class="two"><div><label for="f-phone">Phone number (calls)</label><input id="f-phone" name="phone" inputmode="tel" value="' . $v('phone') . '" placeholder="0300 1234567">' . mk_err($errors, 'phone') . '</div>'
        . '<div><label for="f-wa">WhatsApp number</label><input id="f-wa" name="whatsapp" inputmode="tel" value="' . $v('whatsapp') . '" placeholder="0300 1234567">' . mk_err($errors, 'whatsapp') . '</div></div></fieldset>'
        . '<fieldset data-step="5" class="mk-preview-step"><legend>5. Preview and publish</legend><div id="mk-preview" class="mk-preview" aria-live="polite"><p class="fine">Save a draft to see your listing exactly as buyers will see it, then submit it for approval.</p></div>'
        . '<p class="fine">After you submit, our team reviews the listing. It goes live only when approved. You can edit or delete it any time.</p></fieldset>'
        . '<div class="mk-nav"><button type="button" class="btn alt" id="mk-back" hidden>Back</button><button type="button" class="btn main" id="mk-next" hidden>Next</button>'
        . '<span class="mk-final"><button class="btn alt" type="submit" name="act" value="draft">Save draft</button> <button class="btn main" type="submit" name="act" value="submit">Submit for approval</button></span></div></form>'
        . '<p class="fine">' . h(MK_NOTICE) . '</p></div>';
    mk_page(($edit ? 'Edit listing' : 'Sell your phone') . ' | Knowlixa Phones', 'List your phone for sale on Knowlixa Phones.', $edit ? '/phones/edit/' : '/phones/sell/', $body, ['noindex' => true, 'js' => true], $me);
}

function route_edit(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $l = mk_listing((int) ($_GET['id'] ?? $_POST['id'] ?? 0));
    if ($l === null || (int) $l['seller_id'] !== (int) $me['id']) {
        page_404($me);
    }
    $_GET['id'] = (string) $l['id'];
    route_listing_form($me, $l, true);
}

/* ---------- sitemap ---------- */

function route_sitemap(): void
{
    header('Content-Type: application/xml; charset=utf-8');
    header('Cache-Control: public, max-age=3600');
    $q = db()->prepare("SELECT l.slug, l.updated_at FROM listings l JOIN sellers s ON s.id = l.seller_id WHERE l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) AND s.status = 'active' ORDER BY l.approved_at DESC LIMIT 5000");
    $q->execute([time()]);
    echo '<?xml version="1.0" encoding="UTF-8"?>' . "\n" . '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">' . "\n";
    echo '<url><loc>' . MK_SITE . '/phones/</loc><changefreq>daily</changefreq></url>' . "\n" . '<url><loc>' . MK_SITE . '/phones/browse/</loc><changefreq>daily</changefreq></url>' . "\n";
    foreach ($q->fetchAll() as $r) {
        echo '<url><loc>' . h(MK_SITE . '/phones/' . $r['slug']) . '</loc><lastmod>' . date('Y-m-d', (int) $r['updated_at']) . '</lastmod></url>' . "\n";
    }
    echo '</urlset>';
    exit;
}
