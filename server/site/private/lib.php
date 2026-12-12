<?php
declare(strict_types=1);

/*
 * Shared code for the Mobile Shop Manager account service (registration, admin approval, app login).
 * This folder is blocked from the web by private/.htaccess. Secrets live in config.php, which is never committed.
 */

const TOKEN_DAYS = 14;
// A real bcrypt hash of a random string: checked when an email is unknown so timing does not reveal which emails exist.
const DUMMY_HASH = '$2y$10$gPUQzp0AFto8Ua47EgxWOuH0EnCWymcZNx1XNZhd0GzYhLybfGeHi';

date_default_timezone_set('Asia/Karachi');

function cfg(string $key, $default = null)
{
    static $c = null;
    if ($c === null) {
        $path = getenv('MSM_CONFIG') ?: __DIR__ . '/config.php';
        $c = is_file($path) ? (require $path) : [];
    }
    return array_key_exists($key, $c) ? $c[$key] : $default;
}

function db(): PDO
{
    static $pdo = null;
    if ($pdo !== null) {
        return $pdo;
    }
    $pdo = new PDO((string) cfg('db_dsn'), (string) cfg('db_user', ''), (string) cfg('db_pass', ''), [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
    migrate($pdo);
    return $pdo;
}

function migrate(PDO $p): void
{
    $mysql = $p->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    $id = $mysql ? 'BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY' : 'INTEGER PRIMARY KEY AUTOINCREMENT';
    $eng = $mysql ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    $p->exec("CREATE TABLE IF NOT EXISTS users (
        id $id,
        name VARCHAR(120) NOT NULL,
        shop VARCHAR(160) NOT NULL,
        phone VARCHAR(30) NOT NULL,
        email VARCHAR(190) NOT NULL UNIQUE,
        pass_hash VARCHAR(255) NOT NULL,
        status VARCHAR(12) NOT NULL DEFAULT 'pending',
        token_version INT NOT NULL DEFAULT 1,
        created_at BIGINT NOT NULL,
        decided_at BIGINT NULL,
        last_login BIGINT NULL
    )$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS attempts (
        id $id,
        bucket VARCHAR(190) NOT NULL,
        ts BIGINT NOT NULL
    )$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS audit (
        id $id,
        ts BIGINT NOT NULL,
        actor VARCHAR(60) NOT NULL,
        action VARCHAR(40) NOT NULL,
        user_id BIGINT NULL,
        detail VARCHAR(255) NULL
    )$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS settings (
        k VARCHAR(40) NOT NULL PRIMARY KEY,
        v TEXT NOT NULL
    )$eng");
    try {
        $p->exec('CREATE INDEX attempts_bucket ON attempts (bucket, ts)');
    } catch (PDOException $e) {
        // already there
    }
}

/* ---------- output ---------- */

function h(?string $s): string
{
    return htmlspecialchars((string) $s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

function secure_headers(bool $json = false): void
{
    header('X-Content-Type-Options: nosniff');
    header('Referrer-Policy: no-referrer');
    header('X-Frame-Options: DENY');
    header('Cache-Control: no-store');
    if ($json) {
        header('Content-Type: application/json; charset=utf-8');
    } else {
        header('Content-Type: text/html; charset=utf-8');
        header("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'");
    }
}

function json_out(int $code, array $body): void
{
    secure_headers(true);
    http_response_code($code);
    echo json_encode($body, JSON_UNESCAPED_UNICODE);
    exit;
}

function page_head(string $title): void
{
    echo '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">'
        . '<meta name="robots" content="noindex"><title>' . h($title) . '</title><style>'
        . ':root{--navy:#0B1F3A;--navy2:#13294B;--navy3:#0D2342;--gold:#D4A63A;--gold2:#E8C46A;--text:#EAF0F8;--muted:#9FB0C8;--line:#27406A;--ink:#1a1405;--bad:#ff8a80;--good:#8be39a}'
        . '*{box-sizing:border-box}body{margin:0;background:var(--navy);color:var(--text);font:16px/1.55 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}'
        . 'a{color:var(--gold)}main{max-width:980px;margin:0 auto;padding:24px 16px 64px}h1{color:var(--gold);font-size:1.7rem;margin:.2em 0}h2{font-size:1.15rem;margin:0 0 .6em}'
        . '.card{background:var(--navy2);border:1px solid var(--line);border-radius:16px;padding:20px;margin:16px 0}.muted{color:var(--muted)}'
        . 'label{display:block;margin:12px 0 4px;font-size:.9rem;color:var(--muted)}'
        . 'input[type=text],input[type=email],input[type=password],input[type=tel]{width:100%;padding:12px;border-radius:10px;border:1px solid var(--line);background:var(--navy3);color:var(--text);font-size:1rem}'
        . 'button,.btn{background:var(--gold);color:var(--ink);font-weight:700;border:0;border-radius:10px;padding:11px 18px;font-size:1rem;cursor:pointer;text-decoration:none;display:inline-block}'
        . 'button.sec{background:transparent;color:var(--gold);border:1px solid var(--gold)}button.bad{background:#7a2b2b;color:#fff}'
        . '.msg{padding:10px 14px;border-radius:10px;margin:12px 0}.err{background:#3a1a1a;color:var(--bad)}.ok{background:#14301d;color:var(--good)}'
        . '.hp{position:absolute;left:-9999px;height:0;overflow:hidden}'
        . 'table{width:100%;border-collapse:collapse;font-size:.92rem}th,td{padding:9px 8px;border-bottom:1px solid var(--line);text-align:left;vertical-align:top}th{color:var(--muted);font-weight:600}'
        . '.tag{display:inline-block;padding:2px 9px;border-radius:999px;font-size:.78rem;border:1px solid var(--line)}'
        . '.tag.pending{color:var(--gold2);border-color:var(--gold)}.tag.approved{color:var(--good)}.tag.declined,.tag.blocked{color:var(--bad)}'
        . '.row{display:flex;gap:8px;flex-wrap:wrap}.row form{margin:0}.scroll{overflow-x:auto}'
        . '</style></head><body><main>';
}

function page_end(): void
{
    echo '</main></body></html>';
}

/* ---------- request helpers ---------- */

function client_ip(): string
{
    $ip = (string) ($_SERVER['REMOTE_ADDR'] ?? '0.0.0.0');
    // Behind a proxy or CDN the connection address is private or reserved; only then trust the forwarded address.
    $public = filter_var($ip, FILTER_VALIDATE_IP, FILTER_FLAG_NO_PRIV_RANGE | FILTER_FLAG_NO_RES_RANGE) !== false;
    if (!$public && !empty($_SERVER['HTTP_X_FORWARDED_FOR'])) {
        $first = trim(explode(',', (string) $_SERVER['HTTP_X_FORWARDED_FOR'])[0]);
        if (filter_var($first, FILTER_VALIDATE_IP) !== false) {
            return $first;
        }
    }
    return $ip;
}

function start_session(string $path): void
{
    if (session_status() === PHP_SESSION_ACTIVE) {
        return;
    }
    session_name('msm_sid');
    session_set_cookie_params([
        'lifetime' => 0,
        'path' => $path,
        'secure' => (bool) cfg('secure_cookies', true),
        'httponly' => true,
        'samesite' => 'Strict',
    ]);
    session_start();
}

function csrf_token(): string
{
    if (empty($_SESSION['csrf'])) {
        $_SESSION['csrf'] = bin2hex(random_bytes(24));
    }
    return (string) $_SESSION['csrf'];
}

function csrf_ok(): bool
{
    $sent = (string) ($_POST['csrf'] ?? '');
    return $sent !== '' && isset($_SESSION['csrf']) && hash_equals((string) $_SESSION['csrf'], $sent);
}

function same_origin(): bool
{
    $origin = $_SERVER['HTTP_ORIGIN'] ?? '';
    if ($origin === '') {
        return true; // some browsers omit it on same-origin form posts; the CSRF token still applies
    }
    $o = parse_url($origin);
    if (!is_array($o) || empty($o['host'])) {
        return false;
    }
    $host = $o['host'] . (isset($o['port']) ? ':' . $o['port'] : '');
    return strcasecmp($host, (string) ($_SERVER['HTTP_HOST'] ?? '')) === 0;
}

/* ---------- rate limiting ---------- */

function rate_add(string $bucket): void
{
    db()->prepare('INSERT INTO attempts (bucket, ts) VALUES (?, ?)')->execute([$bucket, time()]);
    if (random_int(1, 50) === 1) {
        db()->prepare('DELETE FROM attempts WHERE ts < ?')->execute([time() - 86400]);
    }
}

function rate_over(string $bucket, int $max, int $windowSeconds): bool
{
    $s = db()->prepare('SELECT COUNT(*) FROM attempts WHERE bucket = ? AND ts > ?');
    $s->execute([$bucket, time() - $windowSeconds]);
    return (int) $s->fetchColumn() >= $max;
}

/* ---------- users ---------- */

function normalize_email(string $e): string
{
    return strtolower(trim($e));
}

function user_by_email(string $email): ?array
{
    $s = db()->prepare('SELECT * FROM users WHERE email = ?');
    $s->execute([$email]);
    $r = $s->fetch();
    return $r === false ? null : $r;
}

function user_by_id(int $id): ?array
{
    $s = db()->prepare('SELECT * FROM users WHERE id = ?');
    $s->execute([$id]);
    $r = $s->fetch();
    return $r === false ? null : $r;
}

function audit(string $actor, string $action, ?int $userId, string $detail = ''): void
{
    db()->prepare('INSERT INTO audit (ts, actor, action, user_id, detail) VALUES (?, ?, ?, ?, ?)')
        ->execute([time(), $actor, $action, $userId, mb_substr($detail, 0, 250)]);
}

/** @return array{0: array<string,string>, 1: array<string,string>} [clean values, errors] */
function validate_registration(array $in): array
{
    $e = [];
    $name = trim((string) ($in['name'] ?? ''));
    $shop = trim((string) ($in['shop'] ?? ''));
    $phone = trim((string) ($in['phone'] ?? ''));
    $email = normalize_email((string) ($in['email'] ?? ''));
    $pass = (string) ($in['password'] ?? '');
    if (mb_strlen($name) < 2 || mb_strlen($name) > 120) $e['name'] = 'Enter your name.';
    if (mb_strlen($shop) < 2 || mb_strlen($shop) > 160) $e['shop'] = 'Enter your shop name.';
    $digits = preg_replace('/\D+/', '', $phone) ?? '';
    if (strlen($digits) < 10 || strlen($digits) > 15) $e['phone'] = 'Enter a phone number, for example 0300 1234567.';
    if (!filter_var($email, FILTER_VALIDATE_EMAIL) || strlen($email) > 190) $e['email'] = 'Enter a valid email address.';
    if (strlen($pass) < 8) $e['password'] = 'Use at least 8 characters.';
    if (strlen($pass) > 200) $e['password'] = 'That password is too long.';
    return [['name' => $name, 'shop' => $shop, 'phone' => $digits, 'email' => $email, 'password' => $pass], $e];
}

/** Creates a pending account. Returns false when the email is already registered. */
function register_user(array $clean): bool
{
    if (user_by_email($clean['email']) !== null) {
        return false;
    }
    try {
        db()->prepare('INSERT INTO users (name, shop, phone, email, pass_hash, status, token_version, created_at) VALUES (?, ?, ?, ?, ?, ?, 1, ?)')
            ->execute([$clean['name'], $clean['shop'], $clean['phone'], $clean['email'], password_hash($clean['password'], PASSWORD_DEFAULT), 'pending', time()]);
    } catch (PDOException $e) {
        return false; // a parallel request registered the same email
    }
    $u = user_by_email($clean['email']);
    audit('user', 'register', $u ? (int) $u['id'] : null, $clean['shop']);
    return true;
}

/**
 * Checks an email and password. code is one of: invalid, limited, pending, approved, declined, blocked.
 * The status of an account is only revealed after the right password, so a stranger learns nothing.
 *
 * @return array{code: string, user: ?array}
 */
function check_credentials(string $email, string $password): array
{
    $ip = client_ip();
    $byIp = 'login:ip:' . $ip;
    $byEmail = 'login:email:' . sha1($email);
    if (rate_over($byIp, 60, 900) || rate_over($byEmail, 6, 900)) {
        return ['code' => 'limited', 'user' => null];
    }
    $u = user_by_email($email);
    $valid = password_verify($password, $u['pass_hash'] ?? DUMMY_HASH) && $u !== null;
    if (!$valid) {
        rate_add($byIp);
        rate_add($byEmail);
        return ['code' => 'invalid', 'user' => null];
    }
    return ['code' => (string) $u['status'], 'user' => $u];
}

/* ---------- app tokens ---------- */

function b64u(string $s): string
{
    return rtrim(strtr(base64_encode($s), '+/', '-_'), '=');
}

function b64u_decode(string $s): string
{
    return (string) base64_decode(strtr($s, '-_', '+/'), true);
}

function token_make(array $user, ?int $now = null): array
{
    $now = $now ?? time();
    $exp = $now + TOKEN_DAYS * 86400;
    $payload = b64u((string) json_encode(['u' => (int) $user['id'], 'v' => (int) $user['token_version'], 'e' => $exp]));
    $sig = b64u(hash_hmac('sha256', $payload, (string) cfg('secret'), true));
    return ['token' => $payload . '.' . $sig, 'expiresAt' => $exp];
}

/** @return array{code: string, user: ?array} code: ok, invalid, expired, pending, declined, blocked */
function token_check(string $token, ?int $now = null): array
{
    $now = $now ?? time();
    $parts = explode('.', $token);
    if (count($parts) !== 2 || strlen($token) > 400) {
        return ['code' => 'invalid', 'user' => null];
    }
    $want = b64u(hash_hmac('sha256', $parts[0], (string) cfg('secret'), true));
    if (!hash_equals($want, $parts[1])) {
        return ['code' => 'invalid', 'user' => null];
    }
    $p = json_decode(b64u_decode($parts[0]), true);
    if (!is_array($p) || !isset($p['u'], $p['v'], $p['e'])) {
        return ['code' => 'invalid', 'user' => null];
    }
    if ((int) $p['e'] < $now) {
        return ['code' => 'expired', 'user' => null];
    }
    $u = user_by_id((int) $p['u']);
    if ($u === null || (int) $u['token_version'] !== (int) $p['v']) {
        return ['code' => 'invalid', 'user' => null];
    }
    if ($u['status'] !== 'approved') {
        return ['code' => (string) $u['status'], 'user' => $u];
    }
    return ['code' => 'ok', 'user' => $u];
}

/* ---------- admin ---------- */

function setting_get(string $k): ?string
{
    $s = db()->prepare('SELECT v FROM settings WHERE k = ?');
    $s->execute([$k]);
    $v = $s->fetchColumn();
    return $v === false ? null : (string) $v;
}

function setting_set(string $k, string $v): void
{
    $s = db()->prepare('DELETE FROM settings WHERE k = ?');
    $s->execute([$k]);
    db()->prepare('INSERT INTO settings (k, v) VALUES (?, ?)')->execute([$k, $v]);
}

function admin_hash(): string
{
    return setting_get('admin_hash') ?? (string) cfg('admin_hash', '');
}

function whatsapp_number(string $digits): string
{
    if (str_starts_with($digits, '00')) $digits = substr($digits, 2);
    if (str_starts_with($digits, '0') && strlen($digits) >= 10 && strlen($digits) <= 11) return '92' . substr($digits, 1);
    if (strlen($digits) === 10 && $digits[0] === '3') return '92' . $digits;
    return $digits;
}
