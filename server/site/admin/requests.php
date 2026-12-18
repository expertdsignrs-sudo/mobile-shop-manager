<?php
declare(strict_types=1);

/* Admin: phone sell / exchange requests from knowlixa.com/sell/. Uses the same sign-in cookie as the accounts page. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/sell.php';

secure_headers();
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');

const STATUSES = ['new', 'contacted', 'done', 'spam'];
$msg = null;
$err = null;
$c = null;

try {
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
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        if (!(hash_equals(admin_csrf($c['nonce']), (string) ($_POST['csrf'] ?? '')) && request_is_ours())) {
            $err = 'This page expired. Please reload the page and try again.';
        } else {
            $act = (string) ($_POST['act'] ?? '');
            $id = (int) ($_POST['id'] ?? 0);
            if (in_array($act, STATUSES, true)) {
                db()->prepare('UPDATE sell_requests SET status = ? WHERE id = ?')->execute([$act, $id]);
                $msg = 'Marked as ' . $act . '.';
            } elseif ($act === 'delete') {
                if (($_POST['confirm'] ?? '') !== '1') {
                    $err = 'Tick "sure" to delete a request.';
                } else {
                    db()->prepare('DELETE FROM sell_requests WHERE id = ?')->execute([$id]);
                    audit('admin', 'sell_delete', null, (string) $id);
                    $msg = 'Request deleted.';
                }
            }
        }
    }
    admin_cookie_set($c['nonce'], $c['iat']);
} catch (Throwable $e) {
    error_log('msm admin requests: ' . $e->getMessage());
    $err = 'The service is not available right now.';
}

$csrf = $c !== null ? admin_csrf($c['nonce']) : '';
$filter = (string) ($_GET['f'] ?? 'new');
if (!in_array($filter, array_merge(STATUSES, ['all']), true)) {
    $filter = 'new';
}
$rows = [];
$counts = array_fill_keys(STATUSES, 0);
try {
    sell_ready();
    foreach (db()->query('SELECT status, COUNT(*) AS n FROM sell_requests GROUP BY status') as $r) {
        $counts[$r['status']] = (int) $r['n'];
    }
    if ($filter === 'all') {
        $rows = db()->query('SELECT * FROM sell_requests ORDER BY created_at DESC LIMIT 300')->fetchAll();
    } else {
        $s = db()->prepare('SELECT * FROM sell_requests WHERE status = ? ORDER BY created_at DESC LIMIT 300');
        $s->execute([$filter]);
        $rows = $s->fetchAll();
    }
} catch (Throwable $e) {
    error_log('msm admin requests: ' . $e->getMessage());
    $err = $err ?? 'The service is not available right now.';
}
$cond = ['like_new' => 'Like new', 'good' => 'Good', 'used' => 'Used', 'damaged' => 'Damaged'];
$fmt = static fn($t): string => $t ? date('d M Y, h:i a', (int) $t) : '-';

page_head('Phone requests - Admin');
?>
<div class="row" style="justify-content:space-between;align-items:center">
  <h1>Phone requests</h1>
  <div class="row"><a class="btn" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="market.php">Phones marketplace</a> <a class="btn" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="./">Accounts</a></div>
</div>
<?php if ($msg): ?><div class="msg ok"><?= h($msg) ?></div><?php endif; ?>
<?php if ($err): ?><div class="msg err"><?= h($err) ?></div><?php endif; ?>
<div class="row">
  <?php foreach (STATUSES as $f): ?>
    <a class="btn" style="<?= $filter === $f ? '' : 'background:transparent;color:var(--gold);border:1px solid var(--gold)' ?>" href="?f=<?= $f ?>"><?= ucfirst($f) ?> (<?= $counts[$f] ?>)</a>
  <?php endforeach; ?>
  <a class="btn" style="background:transparent;color:var(--gold);border:1px solid var(--gold)" href="?f=all">All</a>
</div>
<div class="card scroll">
<?php if (!$rows): ?>
  <p class="muted">Nothing here.</p>
<?php else: ?>
  <table>
    <tr><th>Person</th><th>Phone</th><th>Wants</th><th>Actions</th></tr>
    <?php foreach ($rows as $r): ?>
    <tr>
      <td><strong><?= h($r['name']) ?></strong><br><a href="https://wa.me/<?= h(whatsapp_number($r['phone'])) ?>" rel="noopener noreferrer"><?= h($r['phone']) ?></a><br><?= h($r['city']) ?><br><span class="muted"><?= h($fmt($r['created_at'])) ?></span></td>
      <td><strong><?= h($r['brand'] . ' ' . $r['model']) ?></strong><?= $r['storage'] !== '' ? '<br>' . h($r['storage']) : '' ?><br><?= h($cond[$r['cond']] ?? $r['cond']) ?><?= $r['accessories'] !== '' ? '<br>With: ' . h($r['accessories']) : '' ?></td>
      <td><span class="tag <?= $r['status'] === 'new' ? 'pending' : ($r['status'] === 'spam' ? 'blocked' : 'approved') ?>"><?= h($r['status']) ?></span><br>
        <?= $r['want'] === 'exchange' ? 'Exchange for: ' . h($r['wanted_phone']) : 'Sell' ?><br>
        <?= $r['expected_price'] !== null ? 'Expects Rs ' . h(number_format((int) $r['expected_price'])) : 'No price given' ?>
        <?= $r['note'] !== '' ? '<br><span class="muted">' . h($r['note']) . '</span>' : '' ?></td>
      <td><div class="row">
        <form method="post" action="market.php"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="house"><input type="hidden" name="brand" value="<?= h(preg_replace('/[^a-z0-9]+/', '-', strtolower($r['brand'])) ?? '') ?>"><input type="hidden" name="model" value="<?= h($r['model']) ?>"><input type="hidden" name="storage" value="<?= h($r['storage']) ?>"><button class="sec" type="submit">List this phone</button></form>
        <?php foreach (STATUSES as $st): if ($st === $r['status']) continue; ?>
        <form method="post" action="requests.php?f=<?= h($filter) ?>"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="<?= $st ?>"><input type="hidden" name="id" value="<?= (int) $r['id'] ?>"><button class="sec" type="submit"><?= ucfirst($st) ?></button></form>
        <?php endforeach; ?>
        <form method="post" action="requests.php?f=<?= h($filter) ?>"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="delete"><input type="hidden" name="id" value="<?= (int) $r['id'] ?>"><label style="display:inline;margin:0 4px 0 0"><input type="checkbox" name="confirm" value="1" required> sure</label><button class="bad" type="submit">Delete</button></form>
      </div></td>
    </tr>
    <?php endforeach; ?>
  </table>
<?php endif; ?>
</div>
<?php page_end();
