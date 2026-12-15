<?php
declare(strict_types=1);

/*
 * "Sell or exchange your old phone": a form for people who want an offer for their used phone, or want to trade it in
 * towards another one. Requests are stored and shown to the admin at /admin/requests.php. Nothing is promised here: the
 * shop replies with an offer and agrees the next step on WhatsApp or by phone.
 */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/sell.php';

const SHOP_WA = '923151053057';
const CONDITIONS = [
    'like_new' => 'Like new, no marks',
    'good' => 'Good, light marks',
    'used' => 'Used, visible scratches or dents',
    'damaged' => 'Damaged, cracked or not working',
];

header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');
header('X-Frame-Options: DENY');
header('Cache-Control: no-store');
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');
header('Content-Type: text/html; charset=utf-8');
header("Content-Security-Policy: default-src 'none'; style-src 'self'; img-src 'self' data:; form-action 'self'; frame-ancestors 'none'; base-uri 'none'");

$v = ['name' => '', 'phone' => '', 'city' => '', 'brand' => '', 'model' => '', 'storage' => '', 'cond' => 'good', 'accessories' => '', 'price' => '', 'want' => 'sell', 'wanted_phone' => '', 'note' => ''];
$errors = [];
$done = false;
$busy = false;

function field(string $k, int $max): string
{
    $s = trim((string) ($_POST[$k] ?? ''));
    $s = preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', $s) ?? '';
    return mb_substr($s, 0, $max);
}

try {
    sell_ready();
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        foreach (['name' => 120, 'phone' => 30, 'city' => 80, 'brand' => 60, 'model' => 100, 'storage' => 30, 'accessories' => 200, 'price' => 12, 'wanted_phone' => 120, 'note' => 500] as $k => $max) {
            $v[$k] = field($k, $max);
        }
        $v['cond'] = (string) ($_POST['cond'] ?? 'good');
        $v['want'] = ($_POST['want'] ?? 'sell') === 'exchange' ? 'exchange' : 'sell';
        $tok = (string) ($_POST['csrf'] ?? '');
        $ip = client_ip();

        if (!request_is_ours() || !form_token_ok('sell', $tok)) {
            $errors['form'] = 'This page expired. Please reload it and send the form again.';
        } elseif (trim((string) ($_POST['website'] ?? '')) !== '') {
            $done = true; // a robot filled the hidden field: pretend it worked and store nothing
        } elseif (time() - (int) hexdec(substr($tok, 0, 8)) < 3) {
            $errors['form'] = 'That was very quick. Please check the details and send again.';
        } elseif (rate_over('sell:ip:' . $ip, 5, 3600) || rate_over('sell:all', 150, 86400)) {
            $busy = true;
        } else {
            if (mb_strlen($v['name']) < 2) $errors['name'] = 'Enter your name.';
            $digits = preg_replace('/\D+/', '', $v['phone']) ?? '';
            if (strlen($digits) < 10 || strlen($digits) > 15) $errors['phone'] = 'Enter a phone number, for example 0300 1234567.';
            if (mb_strlen($v['city']) < 2) $errors['city'] = 'Enter your city.';
            if (mb_strlen($v['brand']) < 2) $errors['brand'] = 'Enter the brand.';
            if (mb_strlen($v['model']) < 2) $errors['model'] = 'Enter the model.';
            if (!isset(CONDITIONS[$v['cond']])) $errors['cond'] = 'Choose the condition.';
            $price = null;
            if ($v['price'] !== '') {
                $p = preg_replace('/[,\s]/', '', $v['price']) ?? '';
                if (!ctype_digit($p) || strlen($p) > 9) {
                    $errors['price'] = 'Enter the price as a number, for example 45000.';
                } else {
                    $price = (int) $p;
                }
            }
            if ($v['want'] === 'exchange' && mb_strlen($v['wanted_phone']) < 2) $errors['wanted_phone'] = 'Tell us which phone you would like.';
            if (($_POST['consent'] ?? '') !== '1') $errors['consent'] = 'Please tick the box so we can contact you.';
            if (!$errors) {
                $dup = db()->prepare('SELECT COUNT(*) FROM sell_requests WHERE phone = ? AND model = ? AND created_at > ?');
                $dup->execute([$digits, $v['model'], time() - 600]);
                if ((int) $dup->fetchColumn() === 0) {
                    db()->prepare('INSERT INTO sell_requests (created_at, name, phone, city, brand, model, storage, cond, accessories, expected_price, want, wanted_phone, note, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)')
                        ->execute([time(), $v['name'], $digits, $v['city'], $v['brand'], $v['model'], $v['storage'], $v['cond'], $v['accessories'], $price, $v['want'], $v['want'] === 'exchange' ? $v['wanted_phone'] : '', $v['note'], 'new']);
                    rate_add('sell:ip:' . $ip);
                    rate_add('sell:all');
                }
                $done = true;
            }
        }
    }
} catch (Throwable $e) {
    error_log('msm sell: ' . $e->getMessage());
    $errors['form'] = 'The service is not available right now. Please message us on WhatsApp instead.';
}

$shell = static function (string $f): string {
    $p = __DIR__ . '/../private/' . $f;
    return is_file($p) ? (string) file_get_contents($p) : '';
};
$title = 'Sell or Exchange Your Old Phone | Mobile Zone Arifwala';
$desc = 'Tell us about your old phone and the price you expect. Mobile Zone Arifwala replies with an offer, or you can trade it in towards another phone.';
$token = form_token('sell');
$wa = 'https://wa.me/' . SHOP_WA . '?text=' . rawurlencode('Hello, I would like an offer for my old phone.');
$e = static fn(string $k): string => isset($GLOBALS['errors'][$k]) ? '<p class="ferr" role="alert">' . h($GLOBALS['errors'][$k]) . '</p>' : '';
?>
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title><?= h($title) ?></title>
<meta name="description" content="<?= h($desc) ?>">
<meta name="theme-color" content="#FBFAF6">
<link rel="canonical" href="https://knowlixa.com/sell/">
<meta property="og:type" content="website"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="<?= h($title) ?>"><meta property="og:description" content="<?= h($desc) ?>"><meta property="og:url" content="https://knowlixa.com/sell/">
<link rel="stylesheet" href="/site.css">
</head>
<body>
<?= $shell('shell_header.html') ?>
<main>
<div class="wrap sell">
<?php if ($done): ?>
  <div class="thanks">
    <div class="kicker">Request received</div>
    <h1>Thank you. We will contact you.</h1>
    <p class="sub">Mobile Zone Arifwala will message or call you on the number you gave, with an offer for your phone. There is nothing to pay and no obligation to accept.</p>
    <p><a class="btn main" href="<?= h($wa) ?>" rel="noopener">Message us on WhatsApp</a> <a class="btn alt" href="/">Back to the home page</a></p>
  </div>
<?php elseif ($busy): ?>
  <div class="thanks">
    <h1>Please try again later</h1>
    <p class="sub">We have had many requests from your connection. Message us on WhatsApp and we will help straight away.</p>
    <p><a class="btn main" href="<?= h($wa) ?>" rel="noopener">Message us on WhatsApp</a></p>
  </div>
<?php else: ?>
  <div class="blog-hero"><div class="kicker">Mobile Zone Arifwala</div>
  <h1>Sell or exchange your old phone</h1>
  <p class="sub">Fill in the form. We reply with an offer, and we will try to come close to the price you have in mind. You can also trade your old phone in towards another one.</p></div>
  <ol class="howto">
    <li><strong>Fill in the form</strong><span>Your phone's model and condition, and the price you expect.</span></li>
    <li><strong>We reply</strong><span>You get an offer on WhatsApp or by phone.</span></li>
    <li><strong>Agree and hand over</strong><span>If you accept, we agree the next step together: visit the shop or send the phone.</span></li>
  </ol>
  <?php if (isset($errors['form'])) echo $e('form'); ?>
  <form class="sellform" method="post" action="/sell/" novalidate>
    <input type="hidden" name="csrf" value="<?= h($token) ?>">
    <div class="hp" aria-hidden="true"><label>Leave this empty <input type="text" name="website" tabindex="-1" autocomplete="off"></label></div>

    <fieldset><legend>What do you want to do?</legend>
      <label class="choice"><input type="radio" name="want" value="sell" <?= $v['want'] === 'sell' ? 'checked' : '' ?>> Sell my phone</label>
      <label class="choice"><input type="radio" name="want" value="exchange" <?= $v['want'] === 'exchange' ? 'checked' : '' ?>> Exchange it for another phone</label>
      <div class="field"><label for="wanted_phone">Phone you would like (only for exchange)</label><input id="wanted_phone" name="wanted_phone" maxlength="120" value="<?= h($v['wanted_phone']) ?>"><?= $e('wanted_phone') ?></div>
    </fieldset>

    <fieldset><legend>Your phone</legend>
      <div class="two">
        <div class="field"><label for="brand">Brand</label><input id="brand" name="brand" maxlength="60" required value="<?= h($v['brand']) ?>"><?= $e('brand') ?></div>
        <div class="field"><label for="model">Model</label><input id="model" name="model" maxlength="100" required value="<?= h($v['model']) ?>"><?= $e('model') ?></div>
      </div>
      <div class="two">
        <div class="field"><label for="storage">Storage / RAM (optional)</label><input id="storage" name="storage" maxlength="30" placeholder="128 GB / 8 GB" value="<?= h($v['storage']) ?>"></div>
        <div class="field"><label for="cond">Condition</label><select id="cond" name="cond"><?php foreach (CONDITIONS as $k => $label): ?><option value="<?= h($k) ?>" <?= $v['cond'] === $k ? 'selected' : '' ?>><?= h($label) ?></option><?php endforeach; ?></select><?= $e('cond') ?></div>
      </div>
      <div class="field"><label for="accessories">What comes with it (optional)</label><input id="accessories" name="accessories" maxlength="200" placeholder="Box, charger, receipt" value="<?= h($v['accessories']) ?>"></div>
      <div class="field"><label for="price">Price you expect, in Rs (optional)</label><input id="price" name="price" inputmode="numeric" maxlength="12" placeholder="45000" value="<?= h($v['price']) ?>"><?= $e('price') ?></div>
      <div class="field"><label for="note">Anything else (optional)</label><textarea id="note" name="note" rows="3" maxlength="500"><?= h($v['note']) ?></textarea></div>
    </fieldset>

    <fieldset><legend>How we reach you</legend>
      <div class="two">
        <div class="field"><label for="name">Your name</label><input id="name" name="name" maxlength="120" required autocomplete="name" value="<?= h($v['name']) ?>"><?= $e('name') ?></div>
        <div class="field"><label for="phone">Phone / WhatsApp number</label><input id="phone" name="phone" type="tel" maxlength="30" required autocomplete="tel" value="<?= h($v['phone']) ?>"><?= $e('phone') ?></div>
      </div>
      <div class="field"><label for="city">City</label><input id="city" name="city" maxlength="80" required autocomplete="address-level2" value="<?= h($v['city']) ?>"><?= $e('city') ?></div>
      <label class="choice"><input type="checkbox" name="consent" value="1"> I agree that Mobile Zone Arifwala may contact me about this phone.</label><?= $e('consent') ?>
    </fieldset>

    <p class="fine">Please do not send your IMEI, passwords or any account details through this form. We only ask for them in person. We use your details only to reply to you. See the <a href="/privacy.html">privacy policy</a>.</p>
    <p><button class="btn main" type="submit">Ask for an offer</button> <a class="btn alt" href="<?= h($wa) ?>" rel="noopener">Or message us on WhatsApp</a></p>
  </form>
<?php endif; ?>
</div>
</main>
<?= $shell('shell_footer.html') ?>
</body>
</html>
