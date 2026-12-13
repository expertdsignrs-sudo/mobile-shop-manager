<?php
declare(strict_types=1);

/* Form tokens and the admin cookie. Needs lib.php. Nothing here uses PHP session storage. */

/* ---------- cookie-light form tokens and admin cookie (no PHP session storage) ---------- */

function hmac_hex(string $d): string
{
    return hash_hmac('sha256', $d, (string) cfg('secret'));
}

/** A signed, time-limited form token. It does not need a cookie, so a cached or cookie-less page still works. */
function form_token(string $scope): string
{
    $t = sprintf('%08x', time());
    $n = bin2hex(random_bytes(8));
    return $t . $n . hmac_hex("form|$scope|$t$n");
}

function form_token_ok(string $scope, string $tok, int $maxAge = 7200): bool
{
    if (!preg_match('/^([0-9a-f]{8})([0-9a-f]{16})([0-9a-f]{64})$/', $tok, $m)) {
        return false;
    }
    if (!hash_equals(hmac_hex("form|$scope|$m[1]$m[2]"), $m[3])) {
        return false;
    }
    $age = time() - (int) hexdec($m[1]);
    return $age >= -60 && $age <= $maxAge;
}

const ADMIN_COOKIE = 'msm_admin';

function admin_cookie_opts(int $expires): array
{
    return ['expires' => $expires, 'path' => '/admin', 'secure' => (bool) cfg('secure_cookies', true), 'httponly' => true, 'samesite' => 'Lax'];
}

/**
 * Changes whenever the admin password changes or the admin signs out. It is part of every admin cookie, so bumping it
 * retires all cookies issued before (stolen ones included).
 */
function admin_epoch(): string
{
    return substr(hmac_hex('epoch|' . admin_hash() . '|' . (setting_get('admin_epoch') ?? '0')), 0, 16);
}

function admin_epoch_bump(): void
{
    setting_set('admin_epoch', bin2hex(random_bytes(8)));
}

function admin_cookie_set(string $nonce, int $iat): void
{
    $body = sprintf('%08x%08x', $iat, time()) . $nonce . admin_epoch();
    setcookie(ADMIN_COOKIE, $body . hmac_hex("admin|$body"), admin_cookie_opts(0));
}

function admin_cookie_clear(): void
{
    setcookie(ADMIN_COOKIE, '', admin_cookie_opts(time() - 3600));
}

/** @return array{iat:int,last:int,nonce:string}|null */
function admin_cookie_read(): ?array
{
    $v = (string) ($_COOKIE[ADMIN_COOKIE] ?? '');
    if (!preg_match('/^([0-9a-f]{8})([0-9a-f]{8})([0-9a-f]{16})([0-9a-f]{16})([0-9a-f]{64})$/', $v, $m)) {
        return null;
    }
    if (!hash_equals(hmac_hex("admin|$m[1]$m[2]$m[3]$m[4]"), $m[5])) {
        return null;
    }
    if (!hash_equals(admin_epoch(), $m[4])) {
        return null; // issued before the last password change or sign-out
    }
    return ['iat' => (int) hexdec($m[1]), 'last' => (int) hexdec($m[2]), 'nonce' => $m[3]];
}

function admin_csrf(string $nonce): string
{
    return hmac_hex("act|$nonce");
}

/** True when the request came from our own page. Prefers the browser's Sec-Fetch-Site header, which a CDN cannot rewrite. */
function request_is_ours(): bool
{
    $fetchSite = $_SERVER['HTTP_SEC_FETCH_SITE'] ?? '';
    if ($fetchSite !== '') {
        return $fetchSite === 'same-origin' || $fetchSite === 'none';
    }
    return same_origin();
}
