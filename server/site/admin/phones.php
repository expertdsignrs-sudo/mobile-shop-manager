<?php
declare(strict_types=1);

/* Admin: the phones the shop shows on knowlixa.com/phones/. Same sign-in cookie as the accounts page. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/sell.php';
require __DIR__ . '/../private/phones.php';

secure_headers();
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');

$msg = null;
$err = null;
$c = null;
$v = ['brand' => '', 'model' => '', 'storage' => '', 'cond' => 'good', 'price' => '', 'details' => '', 'from' => 0];

function pfield(string $k, int $max): string
{
    $s = trim((string) ($_POST[$k] ?? ''));
    $s = preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', $s) ?? '';
    return mb_substr($s, 0, $max);
}

try {
    phones_ready();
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
            if ($act === 'add') {
                foreach (['brand' => 60, 'model' => 100, 'storage' => 30, 'price' => 12, 'details' => 500] as $k => $max) {
                    $v[$k] = pfield($k, $max);
                }
                $v['cond'] = (string) ($_POST['cond'] ?? 'good');
                $v['from'] = (int) ($_POST['from'] ?? 0);
                $price = preg_replace('/[,\s]/', '', $v['price']) ?? '';
                if (mb_strlen($v['brand']) < 2) {
                    $err = 'Enter the brand.';
                } elseif (mb_strlen($v['model']) < 2) {
                    $err = 'Enter the model.';
                } elseif (!isset(PHONE_COND[$v['cond']])) {
                    $err = 'Choose the condition.';
                } elseif (!ctype_digit($price) || (int) $price < 1 || strlen($price) > 9) {
                    $err = 'Enter the price as a number, for example 45000.';
                } else {
                    try {
                        $names = phone_save_photos('photos', PHONE_MAX_PHOTOS);
                        db()->prepare('INSERT INTO phones (created_at, brand, model, storage, cond, price, details, photos, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)')
                            ->execute([time(), $v['brand'], $v['model'], $v['storage'], $v['cond'], (int) $price, $v['details'], implode(',', $names), 'live']);
                        if ($v['from'] > 0) {
                            db()->prepare("UPDATE sell_requests SET status = 'done' WHERE id = ?")->execute([$v['from']]);
                        }
                        audit('admin', 'phone_add', null, $v['brand'] . ' ' . $v['model']);
                        $msg = 'Added. It is now shown on the phones page.';
                        $v = ['brand' => '', 'model' => '', 'storage' => '', 'cond' => 'good', 'price' => '', 'details' => '', 'from' => 0];
                    } catch (RuntimeException $e) {
                        $err = $e->getMessage();
                    }
                }
            } elseif (in_array($act, ['live', 'sold', 'hidden'], true)) {
                db()->prepare('UPDATE phones SET status = ? WHERE id = ?')->execute([$act, $id]);
                $msg = 'Marked as ' . $act . '.';
            } elseif ($act === 'price') {
                $price = preg_replace('/[,\s]/', '', pfield('price', 12)) ?? '';
                if (!ctype_digit($price) || (int) $price < 1 || strlen($price) > 9) {
                    $err = 'Enter the price as a number, for example 45000.';
                } else {
                    db()->prepare('UPDATE phones SET price = ? WHERE id = ?')->execute([(int) $price, $id]);
                    $msg = 'Price updated.';
                }
            } elseif ($act === 'delete') {
                if (($_POST['confirm'] ?? '') !== '1') {
                    $err = 'Tick "sure" to delete a phone.';
                } else {
                    $s = db()->prepare('SELECT photos FROM phones WHERE id = ?');
                    $s->execute([$id]);
                    $photos = $s->fetchColumn();
                    db()->prepare('DELETE FROM phones WHERE id = ?')->execute([$id]);
                    if (is_string($photos)) {
                        phone_photo_delete($photos);
                    }
                    audit('admin', 'phone_delete', null, (string) $id);
                    $msg = 'Phone deleted.';
                }
            }
        }
    } elseif (isset($_GET['from'])) {
        // "List this phone" from a request: start the form with what the seller told us.
        $s = db()->prepare('SELECT * FROM sell_requests WHERE id = ?');
        $s->execute([(int) $_GET['from']]);
        $r = $s->fetch();
        if (is_array($r)) {
            $v['brand'] = (string) $r['brand'];
            $v['model'] = (string) $r['model'];
            $v['storage'] = (string) $r['storage'];
            $v['cond'] = isset(PHONE_COND[$r['cond']]) ? (string) $r['cond'] : 'used';
            $v['from'] = (int) $r['id'];
        }
    }
    admin_cookie_set($c['nonce'], $c['iat']);
} catch (Throwable $e) {
    error_log('msm admin phones: ' . $e->getMessage());
    $err = 'The service is not available right now.';
}

$csrf = $c !== null ? admin_csrf($c['nonce']) : '';
$filter = (string) ($_GET['f'] ?? 'live');
if (!in_array($filter, ['live', 'sold', 'hidden', 'all'], true)) {
    $filter = 'live';
}
$rows = [];
$counts = ['live' => 0, 'sold' => 0, 'hidden' => 0];
try {
    phones_ready();
    foreach (db()->query('SELECT status, COUNT(*) AS n FROM phones GROUP BY status') as $r) {
        $counts[$r['status']] = (int) $r['n'];
    }
    if ($filter === 'all') {
        $rows = db()->query('SELECT * FROM phones ORDER BY created_at DESC LIMIT 300')->fetchAll();
    } else {
        $s = db()->prepare('SELECT * FROM phones WHERE status = ? ORDER BY created_at DESC LIMIT 300');
        $s->execute([$filter]);
        $rows = $s->fetchAll();
    }
} catch (Throwable $e) {
    error_log('msm admin phones: ' . $e->getMessage());
    $err = $err ?? 'The service is not available right now.';
}
$fmt = static fn($t): string => $t ? date('d M Y', (int) $t) : '-';
$outline = 'background:transparent;color:var(--gold);border:1px solid var(--gold)';

page_head('Phones for sale - Admin');
?>
<style>select,textarea,input[type=file],input[type=number]{width:100%;padding:12px;border-radius:10px;border:1px solid var(--line);background:var(--navy3);color:var(--text);font:inherit}.two{display:grid;grid-template-columns:1fr 1fr;gap:12px}@media(max-width:600px){.two{grid-template-columns:1fr}}.thumb{width:64px;height:64px;object-fit:cover;border-radius:8px;border:1px solid var(--line);margin-right:4px}</style>
<div class="row" style="justify-content:space-between;align-items:center">
  <h1>Phones for sale</h1>
  <div class="row"><a class="btn" style="<?= $outline ?>" href="requests.php">Requests</a> <a class="btn" style="<?= $outline ?>" href="./">Accounts</a> <a class="btn" style="<?= $outline ?>" href="/phones/" rel="noopener">View page</a></div>
</div>
<?php if ($msg): ?><div class="msg ok"><?= h($msg) ?></div><?php endif; ?>
<?php if ($err): ?><div class="msg err"><?= h($err) ?></div><?php endif; ?>

<div class="card">
  <h2>Add a phone</h2>
  <form method="post" action="phones.php" enctype="multipart/form-data">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="add"><input type="hidden" name="from" value="<?= (int) $v['from'] ?>">
    <div class="two">
      <div><label for="brand">Brand</label><input id="brand" type="text" name="brand" maxlength="60" required value="<?= h($v['brand']) ?>"></div>
      <div><label for="model">Model</label><input id="model" type="text" name="model" maxlength="100" required value="<?= h($v['model']) ?>"></div>
    </div>
    <div class="two">
      <div><label for="storage">Storage / RAM (optional)</label><input id="storage" type="text" name="storage" maxlength="30" placeholder="128 GB / 8 GB" value="<?= h($v['storage']) ?>"></div>
      <div><label for="cond">Condition</label><select id="cond" name="cond"><?php foreach (PHONE_COND as $k => $label): ?><option value="<?= h($k) ?>" <?= $v['cond'] === $k ? 'selected' : '' ?>><?= h($label) ?></option><?php endforeach; ?></select></div>
    </div>
    <label for="price">Price in Rs</label><input id="price" type="text" inputmode="numeric" name="price" maxlength="12" required placeholder="45000" value="<?= h($v['price']) ?>">
    <label for="details">Details (optional): PTA status, battery, box, warranty</label><textarea id="details" name="details" rows="3" maxlength="500"></textarea>
    <label for="photos">Photos (up to <?= PHONE_MAX_PHOTOS ?>, JPEG, PNG or WebP)</label><input id="photos" type="file" name="photos[]" accept="image/jpeg,image/png,image/webp" multiple>
    <p><button type="submit">Add to the phones page</button></p>
  </form>
</div>

<div class="row">
  <?php foreach (['live', 'sold', 'hidden'] as $f): ?>
    <a class="btn" style="<?= $filter === $f ? '' : $outline ?>" href="?f=<?= $f ?>"><?= ucfirst($f) ?> (<?= $counts[$f] ?>)</a>
  <?php endforeach; ?>
  <a class="btn" style="<?= $outline ?>" href="?f=all">All</a>
</div>
<div class="card scroll">
<?php if (!$rows): ?>
  <p class="muted">Nothing here.</p>
<?php else: ?>
  <table>
    <tr><th>Phone</th><th>Price</th><th>Status</th><th>Actions</th></tr>
    <?php foreach ($rows as $r): ?>
    <tr>
      <td><?php foreach (phone_photo_names((string) $r['photos']) as $n): ?><img class="thumb" src="/phones/img/<?= h($n) ?>" alt=""><?php endforeach; ?><br><strong><?= h($r['brand'] . ' ' . $r['model']) ?></strong><?= $r['storage'] !== '' ? '<br>' . h($r['storage']) : '' ?><br><?= h(PHONE_COND[$r['cond']] ?? $r['cond']) ?><br><span class="muted">Added <?= h($fmt($r['created_at'])) ?></span></td>
      <td>
        <form method="post" action="phones.php?f=<?= h($filter) ?>"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="price"><input type="hidden" name="id" value="<?= (int) $r['id'] ?>">
          <input type="text" inputmode="numeric" name="price" value="<?= (int) $r['price'] ?>" maxlength="12" style="width:110px;padding:8px;border-radius:8px;border:1px solid var(--line);background:var(--navy3);color:var(--text)"> <button class="sec" type="submit">Save</button></form></td>
      <td><span class="tag <?= $r['status'] === 'live' ? 'approved' : ($r['status'] === 'sold' ? 'pending' : 'blocked') ?>"><?= h($r['status']) ?></span></td>
      <td><div class="row">
        <?php foreach (['live' => 'Show', 'sold' => 'Sold', 'hidden' => 'Hide'] as $st => $label): if ($st === $r['status']) continue; ?>
        <form method="post" action="phones.php?f=<?= h($filter) ?>"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="<?= $st ?>"><input type="hidden" name="id" value="<?= (int) $r['id'] ?>"><button class="sec" type="submit"><?= $label ?></button></form>
        <?php endforeach; ?>
        <form method="post" action="phones.php?f=<?= h($filter) ?>"><input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="act" value="delete"><input type="hidden" name="id" value="<?= (int) $r['id'] ?>"><label style="display:inline;margin:0 4px 0 0"><input type="checkbox" name="confirm" value="1" required> sure</label><button class="bad" type="submit">Delete</button></form>
      </div></td>
    </tr>
    <?php endforeach; ?>
  </table>
<?php endif; ?>
</div>
<?php page_end();
