<?php
declare(strict_types=1);

/* Admin: Knowlixa Phones moderation. Same sign-in cookie as the accounts page. Only this page can approve a listing. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/sell.php';
require __DIR__ . '/../private/market.php';

secure_headers();
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');

$msg = null;
$err = null;
$newPw = null;

function mfield(string $k, int $max): string
{
    return mk_clean((string) ($_POST[$k] ?? ''), $max);
}

try {
    market_ready();
    sell_ready();
    $c = admin_cookie_read();
    if ($c !== null && (time() - $c['last'] > 1800 || time() - $c['iat'] > 43200)) {
        $c = null;
        admin_cookie_clear();
    }
    if ($c === null) {
        header('Location: ./');
        exit;
    }
    $csrf = admin_csrf($c['nonce']);
    $p = db();
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        if (!(hash_equals($csrf, (string) ($_POST['csrf'] ?? '')) && request_is_ours())) {
            $err = 'This page expired. Please reload the page and try again.';
        } else {
            $act = (string) ($_POST['act'] ?? '');
            $id = (int) ($_POST['id'] ?? 0);
            $l = $id > 0 ? mk_listing($id) : null;
            $now = time();
            switch ($act) {
                case 'approve':
                    if ($l && in_array($l['status'], ['pending', 'rejected'], true)) {
                        $p->prepare("UPDATE listings SET status='approved', approved_at=?, expires_at=?, reject_reason='', flag='', updated_at=? WHERE id=?")->execute([$now, $now + MK_LIVE_DAYS * 86400, $now, $id]);
                        try {
                            $p->prepare('INSERT INTO mk_models (brand_id, name) VALUES (?, ?)')->execute([$l['brand_id'], $l['model']]);
                        } catch (PDOException $e) {
                            // model already known
                        }
                        mk_log($id, 'admin', 'approved');
                        $msg = 'Approved. It is live for ' . MK_LIVE_DAYS . ' days.';
                    } else {
                        $err = 'That listing cannot be approved.';
                    }
                    break;
                case 'reject':
                    $why = mfield('reason', 300);
                    if (!$l) {
                        $err = 'Listing not found.';
                    } elseif (mb_strlen($why) < 5) {
                        $err = 'Write the reason so the seller can fix it.';
                    } else {
                        $p->prepare("UPDATE listings SET status='rejected', reject_reason=?, updated_at=? WHERE id=?")->execute([$why, $now, $id]);
                        mk_log($id, 'admin', 'rejected', $why);
                        $msg = 'Rejected.';
                    }
                    break;
                case 'remove':
                    if ($l) {
                        $p->prepare("UPDATE listings SET status='removed', updated_at=? WHERE id=?")->execute([$now, $id]);
                        $p->prepare("UPDATE reports SET status='closed' WHERE listing_id=?")->execute([$id]);
                        mk_log($id, 'admin', 'removed', mfield('reason', 300));
                        $msg = 'Removed from the site.';
                    }
                    break;
                case 'purge':
                    if ($l) {
                        mk_delete_listing($id);
                        $msg = 'Deleted for good.';
                    }
                    break;
                case 'edit':
                    if ($l) {
                        $desc = mfield('description', 1500);
                        $price = (string) preg_replace('/[,\s]/', '', (string) ($_POST['price'] ?? ''));
                        $city = mfield('city', 40);
                        if (($pb = mk_text_problem($desc)) !== '') {
                            $err = $pb;
                        } elseif (!ctype_digit($price) || (int) $price < 1000 || mb_strlen($city) < 2) {
                            $err = 'Enter a price of at least 1,000 and a city.';
                        } else {
                            $p->prepare('UPDATE listings SET description=?, price=?, city=?, updated_at=? WHERE id=?')->execute([$desc, (int) $price, $city, $now, $id]);
                            mk_log($id, 'admin', 'edited');
                            $msg = 'Saved.';
                        }
                    }
                    break;
                case 'feature':
                    if ($l && $l['status'] === 'approved') {
                        $p->prepare('UPDATE listings SET featured = ? WHERE id = ?')->execute([$l['featured'] ? 0 : 1, $id]);
                        mk_log($id, 'admin', $l['featured'] ? 'unfeatured' : 'featured');
                        $msg = $l['featured'] ? 'No longer featured.' : 'Featured. (Free for now: paid featuring is not switched on.)';
                    }
                    break;
                case 'renew':
                    if ($l && in_array(mk_state($l), ['expired', 'approved'], true)) {
                        $p->prepare('UPDATE listings SET expires_at=?, renewed=renewed+1 WHERE id=?')->execute([$now + MK_LIVE_DAYS * 86400, $id]);
                        mk_log($id, 'admin', 'renewed');
                        $msg = 'Renewed.';
                    }
                    break;
                case 'report_close':
                    $p->prepare("UPDATE reports SET status='closed' WHERE listing_id=?")->execute([$id]);
                    $msg = 'Reports closed.';
                    break;
                case 'seller_suspend':
                case 'seller_restore':
                    $sid = (int) ($_POST['seller'] ?? 0);
                    $s = seller_by_id($sid);
                    if ($s && !(int) $s['is_house']) {
                        $on = $act === 'seller_suspend';
                        $p->prepare('UPDATE sellers SET status = ?, session_ver = session_ver + 1 WHERE id = ?')->execute([$on ? 'suspended' : 'active', $sid]);
                        audit('admin', $on ? 'mk_suspend' : 'mk_restore', null, 'seller ' . $sid);
                        $msg = $on ? 'Seller suspended. Their listings are hidden.' : 'Seller restored.';
                    }
                    break;
                case 'seller_reset':
                    $sid = (int) ($_POST['seller'] ?? 0);
                    $s = seller_by_id($sid);
                    if ($s && !(int) $s['is_house']) {
                        $newPw = temp_password();
                        seller_set_password($sid, $newPw, true);
                        audit('admin', 'mk_reset', null, 'seller ' . $sid);
                        $msg = 'Temporary password set for ' . $s['email'] . '. Shown once below.';
                    }
                    break;
                case 'brand_add':
                    $n = mfield('name', 60);
                    if (mb_strlen($n) < 2) {
                        $err = 'Enter the brand name.';
                    } else {
                        try {
                            $p->prepare('INSERT INTO mk_brands (slug, name, sort) VALUES (?, ?, 100)')->execute([mk_slug($n), $n]);
                            $msg = 'Brand added.';
                        } catch (PDOException $e) {
                            $err = 'That brand already exists.';
                        }
                    }
                    break;
                case 'brand_toggle':
                    $p->prepare('UPDATE mk_brands SET active = 1 - active WHERE id = ?')->execute([$id]);
                    $msg = 'Updated.';
                    break;
                case 'model_add':
                    $n = mfield('name', 80);
                    $bid = (int) ($_POST['brand'] ?? 0);
                    if (mb_strlen($n) < 2 || $bid < 1) {
                        $err = 'Choose a brand and enter the model.';
                    } else {
                        try {
                            $p->prepare('INSERT INTO mk_models (brand_id, name) VALUES (?, ?)')->execute([$bid, $n]);
                            $msg = 'Model added.';
                        } catch (PDOException $e) {
                            $err = 'That model already exists for the brand.';
                        }
                    }
                    break;
                case 'model_toggle':
                    $p->prepare('UPDATE mk_models SET active = 1 - active WHERE id = ?')->execute([$id]);
                    $msg = 'Updated.';
                    break;
                case 'cat_add':
                    $n = mfield('name', 60);
                    if (mb_strlen($n) < 2) {
                        $err = 'Enter the category name.';
                    } else {
                        try {
                            $p->prepare('INSERT INTO mk_categories (slug, name) VALUES (?, ?)')->execute([mk_slug($n), $n]);
                            $msg = 'Category added.';
                        } catch (PDOException $e) {
                            $err = 'That category already exists.';
                        }
                    }
                    break;
                case 'cat_toggle':
                    $p->prepare('UPDATE mk_categories SET active = 1 - active WHERE id = ?')->execute([$id]);
                    $msg = 'Updated.';
                    break;
                case 'house':
                    $hs = house_seller();
                    seller_cookie_set($hs);
                    $q = [];
                    foreach (['brand', 'model', 'storage', 'price'] as $k) {
                        if (isset($_POST[$k]) && $_POST[$k] !== '') {
                            $q[$k] = mfield($k, 80);
                        }
                    }
                    header('Location: /phones/sell/' . ($q ? '?from=1&' . http_build_query($q) : ''));
                    exit;
                default:
                    $err = 'Unknown action.';
            }
        }
    }
} catch (Throwable $e) {
    error_log('msm admin market: ' . $e->getMessage());
    page_head('Marketplace');
    echo '<div class="card"><p class="msg err">The marketplace tables are not available right now.</p></div>';
    page_end();
    exit;
}

$view = (string) ($_GET['v'] ?? 'queue');
if (!in_array($view, ['queue', 'reports', 'listings', 'expired', 'sellers', 'catalog', 'stats'], true)) {
    $view = 'queue';
}
$counts = [];
foreach ($p->query('SELECT status, COUNT(*) n FROM listings GROUP BY status')->fetchAll() as $r) {
    $counts[$r['status']] = (int) $r['n'];
}
$openReports = (int) $p->query("SELECT COUNT(DISTINCT listing_id) FROM reports WHERE status = 'open'")->fetchColumn();
$expiredN = (int) $p->query("SELECT COUNT(*) FROM listings WHERE status='approved' AND expires_at IS NOT NULL AND expires_at <= " . time())->fetchColumn();

$post = static fn(string $act, int $id, string $label, string $cls = '', string $extra = ''): string => '<form method="post" style="display:inline"><input type="hidden" name="csrf" value="' . h($GLOBALS['csrf']) . '"><input type="hidden" name="act" value="' . $act . '"><input type="hidden" name="id" value="' . $id . '">' . $extra . '<button class="' . $cls . '" type="submit">' . $label . '</button></form>';

page_head('Marketplace admin');
echo '<h1>Knowlixa Phones</h1><div class="row"><a class="btn sec" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="./">Accounts</a> <a class="btn sec" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="requests.php">Sell requests</a></div>';
echo '<div class="row" style="margin:14px 0">';
foreach (['queue' => 'Review (' . ($counts['pending'] ?? 0) . ')', 'reports' => 'Reports (' . $openReports . ')', 'listings' => 'All listings', 'expired' => 'Expired (' . $expiredN . ')', 'sellers' => 'Sellers', 'catalog' => 'Brands and models', 'stats' => 'Statistics'] as $k => $label) {
    echo '<a class="btn' . ($view === $k ? '' : ' sec') . '" style="' . ($view === $k ? '' : 'background:transparent;color:var(--gold);border:1px solid var(--gold)') . '" href="?v=' . $k . '">' . h($label) . '</a>';
}
echo '</div>';
if ($msg) {
    echo '<p class="msg ok" role="status">' . h($msg) . '</p>';
}
if ($newPw) {
    echo '<div class="card"><p>Temporary password (shown once, not stored in clear): <strong>' . h($newPw) . '</strong></p><p class="muted">The seller must choose their own at next sign-in. Send it privately.</p></div>';
}
if ($err) {
    echo '<p class="msg err" role="alert">' . h($err) . '</p>';
}

function listing_block(array $l, callable $post, bool $moderate): void
{
    $imgs = mk_images((int) $l['id']);
    $s = seller_by_id((int) $l['seller_id']) ?? ['name' => '?', 'email' => '?', 'type' => '', 'status' => ''];
    echo '<div class="card"><h2>' . h($l['title']) . ' <span class="tag ' . h($l['status']) . '">' . h(mk_state($l)) . '</span>' . ($l['featured'] ? ' <span class="tag approved">featured</span>' : '') . '</h2>';
    echo '<p class="muted">' . h(mk_money((int) $l['price'])) . ' &middot; ' . h($l['city']) . ' &middot; ' . h(MK_KIND[$l['kind']] ?? '') . ', ' . h(MK_COND[$l['cond']] ?? '') . ', ' . h(MK_PTA[$l['pta']] ?? '') . ' &middot; seller ' . h($s['name']) . ' (' . h($s['email']) . ', ' . h($s['type']) . ($s['status'] !== 'active' ? ', ' . h($s['status']) : '') . ')</p>';
    if ($l['flag'] !== '') {
        echo '<p class="msg err">Flag: ' . h($l['flag']) . '</p>';
    }
    if ($l['reject_reason'] !== '') {
        echo '<p class="muted">Rejection reason: ' . h($l['reject_reason']) . '</p>';
    }
    echo '<p>' . nl2br(h($l['description'])) . '</p>';
    echo '<div class="row">';
    foreach ($imgs as $im) {
        echo '<a href="' . h(mk_full($im['file'])) . '" target="_blank" rel="noopener"><img src="' . h(mk_thumb($im['file'])) . '" width="120" height="90" alt="" style="border-radius:8px;object-fit:cover"></a>';
    }
    echo '</div><div class="row" style="margin-top:10px">';
    if ($moderate) {
        echo $post('approve', (int) $l['id'], 'Approve');
        echo '<form method="post" style="display:inline-flex;gap:6px"><input type="hidden" name="csrf" value="' . h($GLOBALS['csrf']) . '"><input type="hidden" name="act" value="reject"><input type="hidden" name="id" value="' . (int) $l['id'] . '"><input type="text" name="reason" placeholder="Reason for the seller" maxlength="300" aria-label="Rejection reason" required><button class="bad" type="submit">Reject</button></form>';
    }
    echo $post('feature', (int) $l['id'], $l['featured'] ? 'Unfeature' : 'Feature', 'sec');
    if (in_array(mk_state($l), ['expired', 'approved'], true)) {
        echo $post('renew', (int) $l['id'], 'Renew 45 days', 'sec');
    }
    echo $post('remove', (int) $l['id'], 'Remove', 'bad');
    echo $post('purge', (int) $l['id'], 'Delete for good', 'bad');
    echo '</div><details style="margin-top:10px"><summary>Edit text, price, city</summary><form method="post"><input type="hidden" name="csrf" value="' . h($GLOBALS['csrf']) . '"><input type="hidden" name="act" value="edit"><input type="hidden" name="id" value="' . (int) $l['id'] . '">'
        . '<label>Description</label><input type="text" name="description" value="' . h($l['description']) . '" maxlength="1500"><label>Price</label><input type="text" name="price" value="' . (int) $l['price'] . '"><label>City</label><input type="text" name="city" value="' . h($l['city']) . '"><p><button type="submit">Save</button></p></form></details>';
    echo '<p class="muted"><a href="/phones/' . h($l['slug']) . '?preview=1" target="_blank" rel="noopener">Open page</a> (public only when approved)</p></div>';
}

$sel = 'SELECT l.*, b.name AS brand_name, b.slug AS brand_slug FROM listings l JOIN mk_brands b ON b.id = l.brand_id';
if ($view === 'queue') {
    echo '<div class="card"><h2>Add a listing for the shop</h2><p class="muted">Opens the normal listing form as Mobile Zone Arifwala. It still comes back here for approval.</p><form method="post"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="house"><button type="submit">Open the shop listing form</button></form></div>';
    $rows = $p->query($sel . " WHERE l.status = 'pending' ORDER BY l.submitted_at ASC LIMIT 50")->fetchAll();
    echo $rows ? '' : '<div class="card muted">Nothing is waiting for review.</div>';
    foreach ($rows as $l) {
        listing_block($l, $post, true);
    }
} elseif ($view === 'reports') {
    $rows = $p->query("SELECT listing_id, COUNT(*) n, MAX(created_at) last FROM reports WHERE status = 'open' GROUP BY listing_id ORDER BY last DESC LIMIT 50")->fetchAll();
    echo $rows ? '' : '<div class="card muted">No open reports.</div>';
    foreach ($rows as $r) {
        $l = mk_listing((int) $r['listing_id']);
        if (!$l) {
            continue;
        }
        echo '<div class="card"><p><strong>' . (int) $r['n'] . ' report(s)</strong> on "' . h($l['title']) . '"</p><ul>';
        $q = $p->prepare("SELECT reason, note, created_at FROM reports WHERE listing_id = ? AND status = 'open' ORDER BY created_at DESC LIMIT 10");
        $q->execute([$l['id']]);
        foreach ($q->fetchAll() as $x) {
            echo '<li>' . h(MK_REPORT[$x['reason']] ?? $x['reason']) . ($x['note'] !== '' ? ': ' . h($x['note']) : '') . ' <span class="muted">' . h(date('j M H:i', (int) $x['created_at'])) . '</span></li>';
        }
        echo '</ul><div class="row">' . $post('report_close', (int) $l['id'], 'Dismiss reports', 'sec') . $post('approve', (int) $l['id'], 'Approve again', 'sec') . $post('remove', (int) $l['id'], 'Remove listing', 'bad')
            . '<form method="post" style="display:inline"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="seller_suspend"><input type="hidden" name="seller" value="' . (int) $l['seller_id'] . '"><button class="bad" type="submit">Suspend seller</button></form></div></div>';
    }
} elseif ($view === 'listings' || $view === 'expired') {
    $where = $view === 'expired' ? "l.status = 'approved' AND l.expires_at <= " . time() : '1=1';
    $stf = (string) ($_GET['s'] ?? '');
    $args = [];
    if ($view === 'listings' && in_array($stf, ['draft', 'pending', 'approved', 'rejected', 'sold', 'removed'], true)) {
        $where .= ' AND l.status = ?';
        $args[] = $stf;
    }
    $q = $p->prepare($sel . ' WHERE ' . $where . ' ORDER BY l.updated_at DESC LIMIT 60');
    $q->execute($args);
    if ($view === 'listings') {
        echo '<div class="row" style="margin-bottom:10px">';
        foreach (['' => 'All', 'draft' => 'Draft', 'pending' => 'Pending', 'approved' => 'Approved', 'rejected' => 'Rejected', 'sold' => 'Sold', 'removed' => 'Removed'] as $k => $label) {
            echo '<a class="tag" href="?v=listings&s=' . $k . '">' . h($label) . ' (' . ($k === '' ? array_sum($counts) : ($counts[$k] ?? 0)) . ')</a>';
        }
        echo '</div>';
    }
    $rows = $q->fetchAll();
    echo $rows ? '' : '<div class="card muted">Nothing here.</div>';
    foreach ($rows as $l) {
        listing_block($l, $post, in_array($l['status'], ['pending', 'rejected'], true));
    }
} elseif ($view === 'sellers') {
    $rows = $p->query('SELECT s.*, (SELECT COUNT(*) FROM listings l WHERE l.seller_id = s.id) AS n FROM sellers s ORDER BY s.created_at DESC LIMIT 100')->fetchAll();
    echo '<div class="card scroll"><table><thead><tr><th>Name</th><th>E-mail</th><th>Type</th><th>City</th><th>Listings</th><th>Status</th><th></th></tr></thead><tbody>';
    foreach ($rows as $s) {
        echo '<tr><td>' . h($s['name']) . ($s['is_house'] ? ' (shop account)' : '') . '</td><td>' . h($s['email']) . '</td><td>' . h($s['type']) . '</td><td>' . h($s['city']) . '</td><td>' . (int) $s['n'] . '</td><td><span class="tag ' . ($s['status'] === 'active' ? 'approved' : 'blocked') . '">' . h($s['status']) . '</span></td><td>';
        if (!$s['is_house']) {
            foreach ([$s['status'] === 'active' ? ['seller_suspend', 'Suspend', 'bad'] : ['seller_restore', 'Restore', 'sec'], ['seller_reset', 'Reset password', 'sec']] as [$a, $label, $cls]) {
                echo '<form method="post" style="display:inline"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="' . $a . '"><input type="hidden" name="seller" value="' . (int) $s['id'] . '"><button class="' . $cls . '" type="submit">' . $label . '</button></form> ';
            }
        }
        echo '</td></tr>';
    }
    echo '</tbody></table></div>';
} elseif ($view === 'catalog') {
    $brands = $p->query('SELECT * FROM mk_brands ORDER BY sort, name')->fetchAll();
    echo '<div class="card"><h2>Brands</h2><form method="post" class="row"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="brand_add"><input type="text" name="name" placeholder="New brand" maxlength="60" aria-label="New brand"><button type="submit">Add brand</button></form><ul>';
    foreach ($brands as $b) {
        echo '<li>' . h($b['name']) . ' ' . ($b['active'] ? '' : '<span class="tag blocked">hidden</span> ') . $post('brand_toggle', (int) $b['id'], $b['active'] ? 'Hide' : 'Show', 'sec') . '</li>';
    }
    echo '</ul></div><div class="card"><h2>Models</h2><p class="muted">Models are added automatically when a listing is approved. Add or hide models here; they appear as suggestions in the listing form.</p><form method="post" class="row"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="model_add"><select name="brand" aria-label="Brand">';
    foreach ($brands as $b) {
        echo '<option value="' . (int) $b['id'] . '">' . h($b['name']) . '</option>';
    }
    echo '</select><input type="text" name="name" placeholder="Model" maxlength="80" aria-label="Model"><button type="submit">Add model</button></form><ul>';
    foreach ($p->query('SELECT m.*, b.name AS bn FROM mk_models m JOIN mk_brands b ON b.id = m.brand_id ORDER BY b.name, m.name LIMIT 300')->fetchAll() as $m) {
        echo '<li>' . h($m['bn'] . ' ' . $m['name']) . ' ' . ($m['active'] ? '' : '<span class="tag blocked">hidden</span> ') . $post('model_toggle', (int) $m['id'], $m['active'] ? 'Hide' : 'Show', 'sec') . '</li>';
    }
    echo '</ul></div><div class="card"><h2>Categories</h2><form method="post" class="row"><input type="hidden" name="csrf" value="' . h($csrf) . '"><input type="hidden" name="act" value="cat_add"><input type="text" name="name" placeholder="New category" maxlength="60" aria-label="New category"><button type="submit">Add category</button></form><ul>';
    foreach ($p->query('SELECT * FROM mk_categories ORDER BY id')->fetchAll() as $cat) {
        echo '<li>' . h($cat['name']) . ' ' . ($cat['active'] ? '' : '<span class="tag blocked">hidden</span> ') . $post('cat_toggle', (int) $cat['id'], $cat['active'] ? 'Hide' : 'Show', 'sec') . '</li>';
    }
    echo '</ul></div>';
} else {
    $since = date('Y-m-d', time() - 30 * 86400);
    $t = $p->prepare('SELECT COALESCE(SUM(views),0) v, COALESCE(SUM(wa),0) w, COALESCE(SUM(calls),0) c FROM listing_stats WHERE day >= ?');
    $t->execute([$since]);
    $tot = $t->fetch();
    $sellers = (int) $p->query('SELECT COUNT(*) FROM sellers WHERE is_house = 0')->fetchColumn();
    echo '<div class="card"><h2>Listings</h2><table><tbody>';
    foreach (['draft' => 'Drafts', 'pending' => 'Waiting for review', 'approved' => 'Approved (includes expired)', 'rejected' => 'Rejected', 'sold' => 'Sold', 'removed' => 'Removed'] as $k => $label) {
        echo '<tr><th>' . h($label) . '</th><td>' . (int) ($counts[$k] ?? 0) . '</td></tr>';
    }
    echo '<tr><th>Expired now</th><td>' . $expiredN . '</td></tr><tr><th>Sellers</th><td>' . $sellers . '</td></tr><tr><th>Listings with open reports</th><td>' . $openReports . '</td></tr></tbody></table></div>';
    echo '<div class="card"><h2>Last 30 days</h2><p>' . (int) $tot['v'] . ' listing views &middot; ' . (int) $tot['w'] . ' WhatsApp taps &middot; ' . (int) $tot['c'] . ' call taps</p></div>';
}
page_end();
