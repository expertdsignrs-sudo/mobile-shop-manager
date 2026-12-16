<?php
declare(strict_types=1);

/* "Phones for sale": the phones Mobile Zone Arifwala has in stock. Managed at /admin/phones.php. Nothing here is a booking: the buyer asks on WhatsApp. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/phones.php';

const SHOP_WA = '923151053057';

header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');
header('X-Frame-Options: DENY');
header('Cache-Control: no-cache');
header('Content-Type: text/html; charset=utf-8');
header("Content-Security-Policy: default-src 'none'; style-src 'self'; img-src 'self'; frame-ancestors 'none'; base-uri 'none'");

$rows = [];
$problem = false;
try {
    phones_ready();
    $rows = db()->query("SELECT * FROM phones WHERE status = 'live' ORDER BY created_at DESC LIMIT 100")->fetchAll();
} catch (Throwable $e) {
    error_log('msm phones: ' . $e->getMessage());
    $problem = true;
}

$shell = static function (string $f): string {
    $p = __DIR__ . '/../private/' . $f;
    return is_file($p) ? (string) file_get_contents($p) : '';
};
$title = 'Phones for Sale | Mobile Zone Arifwala';
$desc = 'Phones in stock at Mobile Zone Arifwala, with photos, condition and price. Ask about any phone on WhatsApp.';
$wa = static fn(string $text): string => 'https://wa.me/' . SHOP_WA . '?text=' . rawurlencode($text);
?>
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title><?= h($title) ?></title>
<meta name="description" content="<?= h($desc) ?>">
<meta name="theme-color" content="#FBFAF6">
<link rel="canonical" href="https://knowlixa.com/phones/">
<meta property="og:type" content="website"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="<?= h($title) ?>"><meta property="og:description" content="<?= h($desc) ?>"><meta property="og:url" content="https://knowlixa.com/phones/">
<link rel="stylesheet" href="/site.css">
</head>
<body>
<?= $shell('shell_header_phones.html') ?>
<main>
<div class="wrap sell">
  <div class="blog-hero"><div class="kicker">Mobile Zone Arifwala</div>
  <h1>Phones for sale</h1>
  <p class="sub">Phones we have in stock right now. Message us on WhatsApp to ask about one, see it in the shop, or trade in your old phone.</p></div>
<?php if ($problem): ?>
  <p class="notice">The list is not available right now. Please message us on WhatsApp.</p>
<?php elseif (!$rows): ?>
  <p class="notice">No phones are listed at the moment. Message us on WhatsApp and tell us which phone you are looking for.</p>
<?php else: ?>
  <div class="stocklist">
<?php foreach ($rows as $r):
    $name = trim($r['brand'] . ' ' . $r['model']);
    $photos = phone_photo_names((string) $r['photos']); ?>
    <article class="stock">
      <?php if ($photos): ?><img src="/phones/img/<?= h($photos[0]) ?>" alt="<?= h($name) ?>" loading="lazy" width="600" height="450"><?php else: ?><div class="nophoto" role="img" aria-label="No photo yet">No photo yet</div><?php endif; ?>
      <?php if (count($photos) > 1): ?><div class="more"><?php foreach (array_slice($photos, 1) as $p): ?><img src="/phones/img/<?= h($p) ?>" alt="<?= h($name) ?>, another view" loading="lazy" width="120" height="90"><?php endforeach; ?></div><?php endif; ?>
      <h2><?= h($name) ?></h2>
      <p class="meta"><?= h(PHONE_COND[$r['cond']] ?? (string) $r['cond']) ?><?= $r['storage'] !== '' ? ' &middot; ' . h($r['storage']) : '' ?></p>
      <p class="price">Rs <?= h(number_format((int) $r['price'])) ?></p>
      <?php if ($r['details'] !== ''): ?><p class="det"><?= h($r['details']) ?></p><?php endif; ?>
      <a class="btn main" href="<?= h($wa('Hello, I am interested in the ' . $name . ' (Rs ' . number_format((int) $r['price']) . ') on your website.')) ?>" rel="noopener">Ask about this phone</a>
    </article>
<?php endforeach; ?>
  </div>
<?php endif; ?>
  <p class="fine">Prices and stock can change. Please ask about PTA status and what is in the box before you buy. Want to sell or trade in your own phone? <a href="/sell/">Ask for an offer</a>.</p>
</div>
</main>
<?= $shell('shell_footer.html') ?>
</body>
</html>
