<?php
declare(strict_types=1);

/* Public page: a shopkeeper asks for an account, or checks whether it has been approved. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';

secure_headers();
// Never let a CDN or the web server cache a page that carries a session cookie or a CSRF token.
header('Pragma: no-cache');
header('X-LiteSpeed-Cache-Control: no-cache');
header('CDN-Cache-Control: no-store');

$errors = [];
$notice = null;
$status = null;
$old = ['name' => '', 'shop' => '', 'phone' => '', 'email' => ''];
$tab = 'register';

try {
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $do = (string) ($_POST['do'] ?? '');
        if (!form_token_ok('account', (string) ($_POST['csrf'] ?? '')) || !request_is_ours()) {
            $errors['form'] = 'This page expired. Please try again.';
        } elseif (!empty($_POST['website'])) {
            $notice = 'Request received.'; // hidden field filled in: a bot. Pretend it worked.
        } elseif ($do === 'register') {
            $tab = 'register';
            $ip = 'reg:ip:' . client_ip();
            [$clean, $errors] = validate_registration($_POST);
            $old = ['name' => $clean['name'], 'shop' => $clean['shop'], 'phone' => $clean['phone'], 'email' => $clean['email']];
            if (!$errors && rate_over($ip, 8, 3600)) {
                $errors['form'] = 'Too many requests from this connection. Please try again later.';
            }
            if (!$errors) {
                rate_add($ip);
                if (register_user($clean)) {
                    $notice = 'Request received. Your account is waiting for approval. Once it is approved, sign in on the app with this email and password.';
                    $old = ['name' => '', 'shop' => '', 'phone' => '', 'email' => ''];
                } else {
                    $errors['email'] = 'This email is already registered. Use "Check my status" to see where it stands.';
                }
            }
        } elseif ($do === 'status') {
            $tab = 'status';
            $r = check_credentials(normalize_email((string) ($_POST['email'] ?? '')), (string) ($_POST['password'] ?? ''));
            $words = [
                'pending' => ['Waiting for approval', 'We have your request. You will be able to sign in on the app once it is approved.'],
                'approved' => ['Approved', 'You can sign in on the app with this email and password.'],
                'declined' => ['Declined', 'This request was not approved.'],
                'blocked' => ['Blocked', 'This account has been blocked.'],
            ];
            if ($r['code'] === 'limited') {
                $errors['status'] = 'Too many attempts. Please wait 15 minutes.';
            } elseif ($r['code'] === 'invalid') {
                $errors['status'] = 'Email or password is wrong.';
            } else {
                $status = $words[$r['code']] ?? ['Unknown', ''];
            }
        }
    }
} catch (Throwable $e) {
    error_log('msm account: ' . $e->getMessage());
    $errors['form'] = 'The service is not available right now. Please try again later.';
}

$csrf = form_token('account');
page_head('Create an account - Mobile Shop Manager');
?>
<p><a href="/">&larr; Mobile Shop Manager</a></p>
<h1>Account for Mobile Shop Manager</h1>
<p class="muted">Ask for an account. We approve it by hand, then you sign in on the app. Your shop's own data stays on your phone and is never sent here.</p>

<?php if (isset($errors['form'])): ?><div class="msg err"><?= h($errors['form']) ?></div><?php endif; ?>
<?php if ($notice): ?><div class="msg ok"><?= h($notice) ?></div><?php endif; ?>

<div class="card">
  <h2>Create an account</h2>
  <form method="post" autocomplete="on">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="do" value="register">
    <div class="hp" aria-hidden="true"><label>Website <input type="text" name="website" tabindex="-1" autocomplete="off"></label></div>
    <label for="name">Your name</label><input id="name" type="text" name="name" value="<?= h($old['name']) ?>" required maxlength="120" autocomplete="name">
    <?php if (isset($errors['name'])): ?><div class="msg err"><?= h($errors['name']) ?></div><?php endif; ?>
    <label for="shop">Shop name</label><input id="shop" type="text" name="shop" value="<?= h($old['shop']) ?>" required maxlength="160" autocomplete="organization">
    <?php if (isset($errors['shop'])): ?><div class="msg err"><?= h($errors['shop']) ?></div><?php endif; ?>
    <label for="phone">Phone / WhatsApp</label><input id="phone" type="tel" name="phone" value="<?= h($old['phone']) ?>" required maxlength="30" autocomplete="tel">
    <?php if (isset($errors['phone'])): ?><div class="msg err"><?= h($errors['phone']) ?></div><?php endif; ?>
    <label for="email">Email</label><input id="email" type="email" name="email" value="<?= h($old['email']) ?>" required maxlength="190" autocomplete="email">
    <?php if (isset($errors['email'])): ?><div class="msg err"><?= h($errors['email']) ?></div><?php endif; ?>
    <label for="password">Password (at least 8 characters)</label><input id="password" type="password" name="password" required minlength="8" maxlength="200" autocomplete="new-password">
    <?php if (isset($errors['password'])): ?><div class="msg err"><?= h($errors['password']) ?></div><?php endif; ?>
    <p><button type="submit">Request account</button></p>
  </form>
</div>

<div class="card">
  <h2>Check my status</h2>
  <form method="post" autocomplete="on">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="do" value="status">
    <label for="semail">Email</label><input id="semail" type="email" name="email" required maxlength="190" autocomplete="email">
    <label for="spass">Password</label><input id="spass" type="password" name="password" required maxlength="200" autocomplete="current-password">
    <?php if (isset($errors['status'])): ?><div class="msg err"><?= h($errors['status']) ?></div><?php endif; ?>
    <?php if ($status): ?><div class="msg ok"><strong><?= h($status[0]) ?>.</strong> <?= h($status[1]) ?></div><?php endif; ?>
    <p><button class="sec" type="submit">Check</button></p>
  </form>
</div>
<p class="muted"><a href="/privacy.html">Privacy policy</a></p>
<?php page_end();
