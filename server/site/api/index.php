<?php
declare(strict_types=1);

/*
 * JSON service for the Android app.
 *   POST ?a=login    {"email": "...", "password": "..."}
 *   POST ?a=refresh  {"token": "..."}
 * An approved account gets a signed token valid for 14 days. Nothing about the shop's own data is sent here.
 */

require __DIR__ . '/../private/lib.php';

// A plain GET to ?a=health says whether the service and its database are up. It reveals nothing else.
if (($_SERVER['REQUEST_METHOD'] ?? '') === 'GET' && ($_GET['a'] ?? '') === 'health') {
    try {
        db()->query('SELECT 1')->fetchColumn();
        json_out(200, ['ok' => true, 'service' => 'up', 'php' => PHP_MAJOR_VERSION . '.' . PHP_MINOR_VERSION]);
    } catch (Throwable $e) {
        error_log('msm health: ' . $e->getMessage());
        json_out(503, ['ok' => false, 'service' => 'down', 'code' => get_class($e) . ':' . (string) $e->getCode()]);
    }
}
if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    json_out(405, ['ok' => false, 'status' => 'error', 'error' => 'Use POST.']);
}
$raw = file_get_contents('php://input', false, null, 0, 4096);
$in = json_decode($raw === false ? '' : $raw, true);
if (!is_array($in)) {
    json_out(400, ['ok' => false, 'status' => 'error', 'error' => 'Bad request.']);
}

$messages = [
    'invalid' => 'Email or password is wrong.',
    'limited' => 'Too many attempts. Please wait 15 minutes and try again.',
    'pending' => 'Your account is waiting for approval.',
    'declined' => 'Your account request was declined.',
    'blocked' => 'Your account has been blocked.',
    'expired' => 'Please sign in again.',
    'password_reset' => 'Your password was reset. Open knowlixa.com/account, choose "Change my password", then sign in here again.',
];

$action = (string) ($_GET['a'] ?? '');
try {
    if ($action === 'login') {
        $r = check_credentials(normalize_email((string) ($in['email'] ?? '')), (string) ($in['password'] ?? ''));
        if ($r['code'] === 'approved') {
            $u = $r['user'];
            $t = token_make($u);
            db()->prepare('UPDATE users SET last_login = ? WHERE id = ?')->execute([time(), $u['id']]);
            json_out(200, ['ok' => true, 'status' => 'approved', 'name' => $u['name'], 'shop' => $u['shop'], 'email' => $u['email'], 'token' => $t['token'], 'expiresAt' => $t['expiresAt']]);
        }
        if ($r['code'] === 'reset') {
            $r['code'] = 'password_reset';
        }
        $http = $r['code'] === 'limited' ? 429 : ($r['code'] === 'invalid' ? 401 : 403);
        json_out($http, ['ok' => false, 'status' => $r['code'], 'error' => $messages[$r['code']] ?? 'Not allowed.']);
    }

    if ($action === 'refresh') {
        if (rate_over('refresh:ip:' . client_ip(), 120, 900)) {
            json_out(429, ['ok' => false, 'status' => 'limited', 'error' => $messages['limited']]);
        }
        rate_add('refresh:ip:' . client_ip());
        $r = token_check((string) ($in['token'] ?? ''));
        if ($r['code'] === 'ok') {
            $u = $r['user'];
            $t = token_make($u);
            json_out(200, ['ok' => true, 'status' => 'approved', 'name' => $u['name'], 'shop' => $u['shop'], 'email' => $u['email'], 'token' => $t['token'], 'expiresAt' => $t['expiresAt']]);
        }
        json_out(401, ['ok' => false, 'status' => $r['code'], 'error' => $messages[$r['code']] ?? 'Please sign in again.']);
    }

    json_out(404, ['ok' => false, 'status' => 'error', 'error' => 'Unknown request.']);
} catch (Throwable $e) {
    error_log('msm api: ' . $e->getMessage());
    json_out(500, ['ok' => false, 'status' => 'error', 'error' => 'The service is not available right now.']);
}
