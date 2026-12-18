<?php
declare(strict_types=1);

/* Admin panel: sign in with the admin password, then approve, decline or block shopkeeper accounts. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/sell.php';

secure_headers();
// Never let a CDN or the web server cache a page that carries a session cookie or a CSRF token.
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');

const IDLE_SECONDS = 1800;
$msg = null;
$err = null;

$c = null;
$in = false;
$temp = null;
try {
    $c = admin_cookie_read();
    // Sign out after 30 minutes without activity, and always after 12 hours.
    if ($c !== null && (time() - $c['last'] > IDLE_SECONDS || time() - $c['iat'] > 43200)) {
        $c = null;
        admin_cookie_clear();
        $err = 'You were signed out. Please sign in again.';
    }
    $in = $c !== null;
    $post = ($_SERVER['REQUEST_METHOD'] ?? '') === 'POST';

    if (!$in && !$post && ($_GET['in'] ?? '') === '1') {
        $err = 'Your browser did not keep the sign-in cookie. Allow cookies for knowlixa.com and try again.';
    }
    if ($post) {
        $tok = (string) ($_POST['csrf'] ?? '');
        $tokOk = $in ? hash_equals(admin_csrf($c['nonce']), $tok) : form_token_ok('login', $tok);
        if (!($tokOk && request_is_ours())) {
            $err = 'This page expired. Please reload the page and try again.';
            $post = false;
        }
    }

    if ($post && !$in) {
        $ip = client_ip();
        if (rate_over('admin:ip:' . $ip, 8, 900) || rate_over('admin:all', 30, 900)) {
            $err = 'Too many attempts. Wait 15 minutes.';
        } else {
            $hash = admin_hash();
            if ($hash !== '' && password_verify((string) ($_POST['password'] ?? ''), $hash)) {
                admin_cookie_set(bin2hex(random_bytes(8)), time());
                audit('admin', 'login', null, $ip);
                header('Location: ./?in=1');
                exit;
            } else {
                rate_add('admin:ip:' . $ip);
                rate_add('admin:all');
                $err = 'Wrong password.';
            }
        }
    } elseif ($post && $in) {
        $act = (string) ($_POST['act'] ?? '');
        $id = (int) ($_POST['id'] ?? 0);
        if ($act === 'logout') {
            admin_epoch_bump(); // every admin cookie issued so far stops working, not only this browser's
            admin_cookie_clear();
            header('Location: ./');
            exit;
        }
        if ($act === 'password') {
            $cur = (string) ($_POST['current'] ?? '');
            $new = (string) ($_POST['new'] ?? '');
            if (!password_verify($cur, admin_hash())) {
                $err = 'The current password is wrong.';
            } elseif (strlen($new) < 10) {
                $err = 'Use at least 10 characters for the new password.';
            } elseif ($new !== (string) ($_POST['again'] ?? '')) {
                $err = 'The two new passwords are not the same.';
            } else {
                setting_set('admin_hash', password_hash($new, PASSWORD_DEFAULT));
                admin_epoch_bump(); // other browsers (and anyone holding an old cookie) are signed out; this one is re-issued below
                audit('admin', 'password_changed', null);
                $msg = 'Password changed. Other signed-in browsers were signed out.';
            }
        } elseif (in_array($act, ['approve', 'decline', 'block', 'delete', 'reset'], true)) {
            $u = user_by_id($id);
            if ($u === null) {
                $err = 'That account no longer exists.';
            } elseif ($act === 'reset') {
                if (($_POST['confirm'] ?? '') !== '1') {
                    $err = 'Tick "sure" to reset a password.';
                } else {
                    $temp = ['name' => $u['name'], 'email' => $u['email'], 'pw' => admin_reset_password($id)];
                    $msg = 'Temporary password set. All sign-ins of this account were ended.';
                }
            } elseif ($act === 'delete') {
                if (($_POST['confirm'] ?? '') !== '1') {
                    $err = 'Tick "sure" to delete an account.';
                } else {
                    db()->prepare('DELETE FROM users WHERE id = ?')->execute([$id]);
                    audit('admin', 'delete', $id, $u['email']);
                    $msg = 'Account deleted.';
                }
            } else {
                $to = ['approve' => 'approved', 'decline' => 'declined', 'block' => 'blocked'][$act];
                // Changing the status also retires every token handed out before, so a block takes effect at the next check.
                db()->prepare('UPDATE users SET status = ?, decided_at = ?, token_version = token_version + 1 WHERE id = ?')->execute([$to, time(), $id]);
                audit('admin', $act, $id, $u['email']);
                $msg = $u['name'] . ': ' . $to . '.';
            }
        }
    }
    if ($in && $c !== null) {
        admin_cookie_set($c['nonce'], $c['iat']);
    }
} catch (Throwable $e) {
    error_log('msm admin: ' . $e->getMessage());
    $err = 'The service is not available right now.';
    $in = false;
}

$csrf = $in && $c !== null ? admin_csrf($c['nonce']) : form_token('login');
page_head('Admin - Mobile Shop Manager');

if (!$in) {
    ?>
<h1>Admin</h1>
<?php if ($err): ?><div class="msg err"><?= h($err) ?></div><?php endif; ?>
<div class="card" style="max-width:420px">
  <form method="post">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
    <label for="password">Admin password</label><input id="password" type="password" name="password" required autocomplete="current-password">
    <p><button type="submit">Sign in</button></p>
  </form>
</div>
<?php
    page_end();
    exit;
}

$filter = (string) ($_GET['f'] ?? 'pending');
if (!in_array($filter, ['pending', 'approved', 'declined', 'blocked', 'all'], true)) {
    $filter = 'pending';
}
$counts = ['pending' => 0, 'approved' => 0, 'declined' => 0, 'blocked' => 0];
foreach (db()->query('SELECT status, COUNT(*) AS n FROM users GROUP BY status') as $row) {
    $counts[$row['status']] = (int) $row['n'];
}
if ($filter === 'all') {
    $users = db()->query('SELECT * FROM users ORDER BY created_at DESC LIMIT 300')->fetchAll();
} else {
    $s = db()->prepare('SELECT * FROM users WHERE status = ? ORDER BY created_at DESC LIMIT 300');
    $s->execute([$filter]);
    $users = $s->fetchAll();
}
$log = db()->query('SELECT * FROM audit ORDER BY id DESC LIMIT 15')->fetchAll();
$fmt = static fn($t): string => $t ? date('d M Y, h:i a', (int) $t) : '-';
$newReq = 0;
try {
    sell_ready();
    $newReq = (int) db()->query("SELECT COUNT(*) FROM sell_requests WHERE status = 'new'")->fetchColumn();
} catch (Throwable $e) {
    // the table is created on first use; nothing to show yet
}
?>
<div class="row" style="justify-content:space-between;align-items:center">
  <h1>Accounts</h1>
  <form method="post"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="logout"><button class="sec" type="submit">Sign out</button></form>
</div>
<?php if ($msg): ?><div class="msg ok"><?= h($msg) ?></div><?php endif; ?>
<?php if ($err): ?><div class="msg err"><?= h($err) ?></div><?php endif; ?>
<?php if ($temp): ?><div class="msg ok">Temporary password for <strong><?= h($temp['name']) ?></strong> (<?= h($temp['email']) ?>):
  <p style="font-size:1.4em;letter-spacing:.05em"><code><?= h($temp['pw']) ?></code></p>
  Pass it on privately. It is shown only once and is not saved anywhere readable. The owner must sign in at knowlixa.com/account, use "Change my password", and choose a new one before the app will let them in.</div><?php endif; ?>

<div class="row" style="margin-bottom:10px"><a class="btn" href="requests.php">Phone requests (<?= $newReq ?> new)</a> <a class="btn" href="market.php">Phones marketplace</a></div>
<div class="row">
  <?php foreach (['pending', 'approved', 'declined', 'blocked'] as $f): ?>
    <a class="btn <?= $filter === $f ? '' : 'sec' ?>" style="<?= $filter === $f ? '' : 'background:transparent;color:var(--gold);border:1px solid var(--gold)' ?>" href="?f=<?= $f ?>"><?= ucfirst($f) ?> (<?= $counts[$f] ?>)</a>
  <?php endforeach; ?>
  <a class="btn" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="?f=all">All</a>
</div>

<div class="card scroll">
<?php if (!$users): ?>
  <p class="muted">Nothing here.</p>
<?php else: ?>
  <table>
    <tr><th>Person</th><th>Contact</th><th>Status</th><th>Actions</th></tr>
    <?php foreach ($users as $u): ?>
    <tr>
      <td><strong><?= h($u['name']) ?></strong><br><?= h($u['shop']) ?><br><span class="muted">Asked <?= h($fmt($u['created_at'])) ?></span></td>
      <td><?= h($u['email']) ?><br><a href="https://wa.me/<?= h(whatsapp_number($u['phone'])) ?>" rel="noopener noreferrer"><?= h($u['phone']) ?></a><br><span class="muted">Last sign-in <?= h($fmt($u['last_login'])) ?></span></td>
      <td><span class="tag <?= h($u['status']) ?>"><?= h($u['status']) ?></span><br><span class="muted"><?= $u['decided_at'] ? h($fmt($u['decided_at'])) : '' ?></span></td>
      <td>
        <div class="row">
          <?php foreach ([['approve', 'Approve', ''], ['decline', 'Decline', 'sec'], ['block', 'Block', 'sec'], ['reset', 'Reset password', 'sec'], ['delete', 'Delete', 'bad']] as [$act, $label, $cls]):
              if (($act === 'approve' && $u['status'] === 'approved') || ($act === 'decline' && $u['status'] === 'declined') || ($act === 'block' && $u['status'] === 'blocked')) continue; ?>
          <form method="post">
            <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="<?= $act ?>"><input type="hidden" name="id" value="<?= (int) $u['id'] ?>">
            <?php if ($act === 'delete' || $act === 'reset'): ?><label style="display:inline;margin:0 4px 0 0"><input type="checkbox" name="confirm" value="1" required> sure</label><?php endif; ?>
            <button class="<?= $cls ?>" type="submit"><?= $label ?></button>
          </form>
          <?php endforeach; ?>
        </div>
      </td>
    </tr>
    <?php endforeach; ?>
  </table>
<?php endif; ?>
</div>

<div class="card">
  <h2>Change admin password</h2>
  <form method="post" style="max-width:420px">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="password">
    <label for="current">Current password</label><input id="current" type="password" name="current" required autocomplete="current-password">
    <label for="new">New password (at least 10 characters)</label><input id="new" type="password" name="new" required minlength="10" autocomplete="new-password">
    <label for="again">New password again</label><input id="again" type="password" name="again" required minlength="10" autocomplete="new-password">
    <p><button type="submit">Change password</button></p>
  </form>
</div>

<p class="muted">The server sees your address as <?= h(client_ip()) ?> (connection from <?= h((string) ($_SERVER['REMOTE_ADDR'] ?? '')) ?>). Rate limits use the first one; if it shows the same address for everybody, add your host's proxy range to "trusted_proxies" in config.php.</p>
<div class="card scroll">
  <h2>Recent activity</h2>
  <table>
    <?php foreach ($log as $l): ?>
    <tr><td><?= h($fmt($l['ts'])) ?></td><td><?= h($l['actor']) ?></td><td><?= h($l['action']) ?></td><td class="muted"><?= h((string) $l['detail']) ?></td></tr>
    <?php endforeach; ?>
  </table>
</div>
<?php page_end();
