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
$changed = null;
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
                // The same answer whether or not the email is already registered, so this page cannot be used to find out.
                register_user($clean);
                $notice = 'Request received. If this email was not registered before, the account now waits for approval. Once it is approved, sign in on the app with this email and password. If you already have an account, use "Check my status" below.';
                $old = ['name' => '', 'shop' => '', 'phone' => '', 'email' => ''];
            }
        } elseif ($do === 'status') {
            $tab = 'status';
            $r = check_credentials(normalize_email((string) ($_POST['email'] ?? '')), (string) ($_POST['password'] ?? ''));
            $words = [
                'pending' => ['Waiting for approval', 'We have your request. You will be able to sign in on the app once it is approved.'],
                'approved' => ['Approved', 'You can sign in on the app with this email and password.'],
                'declined' => ['Declined', 'This request was not approved.'],
                'blocked' => ['Blocked', 'This account has been blocked.'],
                'reset' => ['Password reset', 'This is a temporary password. Use "Change my password" below to choose your own, then sign in on the app.'],
            ];
            if ($r['code'] === 'limited') {
                $errors['status'] = 'Too many attempts. Please wait 15 minutes.';
            } elseif ($r['code'] === 'invalid') {
                $errors['status'] = 'Email or password is wrong.';
            } else {
                $status = $words[$r['code']] ?? ['Unknown', ''];
            }
        } elseif ($do === 'changepw') {
            $tab = 'changepw';
            $email = normalize_email((string) ($_POST['email'] ?? ''));
            $new = (string) ($_POST['new'] ?? '');
            $r = credentials_state($email, (string) ($_POST['current'] ?? ''));
            if ($r['code'] === 'limited') {
                $errors['changepw'] = 'Too many attempts. Please wait 15 minutes.';
            } elseif ($r['code'] !== 'ok') {
                $errors['changepw'] = 'Email or current password is wrong.';
            } elseif (password_problem($new) !== '') {
                $errors['changepw'] = password_problem($new);
            } elseif ($new !== (string) ($_POST['again'] ?? '')) {
                $errors['changepw'] = 'The two new passwords are not the same.';
            } elseif (hash_equals((string) $_POST['current'], $new)) {
                $errors['changepw'] = 'Choose a password different from the current one.';
            } else {
                change_password($r['user'], $new);
                $changed = 'Password changed. Sign in on the app with the new password. Any phone that was signed in will ask you to sign in again.';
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
<div class="card">
  <h2>Change my password</h2>
  <form method="post" autocomplete="on">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="do" value="changepw">
    <label for="cemail">Email</label><input id="cemail" type="email" name="email" required maxlength="190" autocomplete="email">
    <label for="ccur">Current (or temporary) password</label><input id="ccur" type="password" name="current" required maxlength="200" autocomplete="current-password">
    <label for="cnew">New password (at least 8 characters)</label><input id="cnew" type="password" name="new" required minlength="8" maxlength="200" autocomplete="new-password">
    <label for="cagain">New password again</label><input id="cagain" type="password" name="again" required minlength="8" maxlength="200" autocomplete="new-password">
    <?php if (isset($errors['changepw'])): ?><div class="msg err"><?= h($errors['changepw']) ?></div><?php endif; ?>
    <?php if ($changed): ?><div class="msg ok"><?= h($changed) ?></div><?php endif; ?>
    <p><button class="sec" type="submit">Change password</button></p>
  </form>
</div>
<p class="muted"><a href="/privacy.html">Privacy policy</a></p>
<?php page_end();
