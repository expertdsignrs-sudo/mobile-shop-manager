<?php
declare(strict_types=1);

/*
 * Knowlixa Phones: the buy and sell marketplace. Data layer, seller accounts, validation, photos and search.
 * Needs lib.php and forms.php. Tables are created the first time they are needed (market_ready).
 * Sellers are separate from the Mobile Shop Manager accounts in `users`: a seller account never gives app access.
 */

const MK_BRANDS = ['Apple', 'Samsung', 'Xiaomi', 'Infinix', 'Tecno', 'Vivo', 'Oppo', 'Realme', 'Google', 'OnePlus', 'Other'];
const MK_PTA = ['pta_approved' => 'PTA approved', 'non_pta' => 'Non-PTA', 'cpid' => 'CPID / patch', 'unknown' => 'Unknown'];
const MK_SIM = ['dual' => 'Dual SIM', 'single' => 'Single SIM', 'esim' => 'SIM + eSIM', 'locked' => 'SIM locked', 'unknown' => 'Not sure'];
const MK_COND = ['new' => 'Brand new', 'like_new' => 'Like new', 'excellent' => 'Excellent', 'good' => 'Good', 'fair' => 'Fair'];
const MK_KIND = ['used' => 'Used', 'new' => 'Brand new', 'refurbished' => 'Refurbished'];
const MK_SELLER_TYPE = ['individual' => 'Individual', 'shop' => 'Mobile shop'];
const MK_CONTACT = ['whatsapp' => 'WhatsApp', 'call' => 'Phone call', 'both' => 'WhatsApp or call'];
const MK_REPORT = ['scam' => 'Looks like a scam', 'fake' => 'Fake or misleading details', 'sold' => 'Already sold', 'stolen' => 'May be stolen', 'photos' => 'Photos are not of this phone', 'other' => 'Something else'];
const MK_MAX_PHOTOS = 8;
const MK_MIN_PHOTOS = 3;
const MK_MAX_BYTES = 10485760;
const MK_LIVE_DAYS = 45;
const MK_PAGE = 12;
const MK_RESERVED = ['browse', 'sell', 'my', 'login', 'register', 'logout', 'forgot', 'reset', 'account', 'fav', 'report', 'go', 'sitemap', 'img', 'edit', 'api'];
const MK_COOKIE = 'kx_seller';

/* ---------- schema ---------- */

function market_ready(): void
{
    static $done = false;
    if ($done) {
        return;
    }
    $p = db();
    $mysql = $p->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    $id = $mysql ? 'BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY' : 'INTEGER PRIMARY KEY AUTOINCREMENT';
    $eng = $mysql ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    $p->exec("CREATE TABLE IF NOT EXISTS sellers (
        id $id, email VARCHAR(190) NOT NULL UNIQUE, pass_hash VARCHAR(255) NOT NULL, name VARCHAR(80) NOT NULL,
        type VARCHAR(12) NOT NULL DEFAULT 'individual', city VARCHAR(40) NOT NULL DEFAULT '', area VARCHAR(60) NOT NULL DEFAULT '',
        phone VARCHAR(20) NOT NULL DEFAULT '', whatsapp VARCHAR(20) NOT NULL DEFAULT '', contact_pref VARCHAR(10) NOT NULL DEFAULT 'whatsapp',
        status VARCHAR(10) NOT NULL DEFAULT 'active', session_ver INT NOT NULL DEFAULT 1, must_change INT NOT NULL DEFAULT 0,
        is_house INT NOT NULL DEFAULT 0, reset_hash VARCHAR(64) NULL, reset_exp BIGINT NULL, created_at BIGINT NOT NULL, last_login BIGINT NULL
    )$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS mk_brands (id $id, slug VARCHAR(60) NOT NULL UNIQUE, name VARCHAR(60) NOT NULL, active INT NOT NULL DEFAULT 1, sort INT NOT NULL DEFAULT 0)$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS mk_models (id $id, brand_id BIGINT NOT NULL, name VARCHAR(80) NOT NULL, active INT NOT NULL DEFAULT 1, UNIQUE (brand_id, name))$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS mk_categories (id $id, slug VARCHAR(40) NOT NULL UNIQUE, name VARCHAR(60) NOT NULL, active INT NOT NULL DEFAULT 1)$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS listings (
        id $id, seller_id BIGINT NOT NULL, brand_id BIGINT NOT NULL, category_id BIGINT NOT NULL DEFAULT 1, model VARCHAR(80) NOT NULL, slug VARCHAR(140) NOT NULL UNIQUE,
        title VARCHAR(160) NOT NULL, storage VARCHAR(12) NOT NULL DEFAULT '', ram VARCHAR(12) NOT NULL DEFAULT '', color VARCHAR(30) NOT NULL DEFAULT '',
        pta VARCHAR(14) NOT NULL DEFAULT 'unknown', sim VARCHAR(10) NOT NULL DEFAULT 'unknown', cond VARCHAR(12) NOT NULL DEFAULT 'good', kind VARCHAR(12) NOT NULL DEFAULT 'used',
        box INT NOT NULL DEFAULT 0, accessories VARCHAR(150) NOT NULL DEFAULT '', price BIGINT NOT NULL DEFAULT 0, negotiable INT NOT NULL DEFAULT 0,
        description TEXT NOT NULL, purchase_date VARCHAR(10) NOT NULL DEFAULT '', reason VARCHAR(200) NOT NULL DEFAULT '',
        city VARCHAR(40) NOT NULL DEFAULT '', area VARCHAR(60) NOT NULL DEFAULT '',
        status VARCHAR(10) NOT NULL DEFAULT 'draft', reject_reason VARCHAR(300) NOT NULL DEFAULT '', featured INT NOT NULL DEFAULT 0, flag VARCHAR(120) NOT NULL DEFAULT '',
        fingerprint VARCHAR(40) NOT NULL DEFAULT '', created_at BIGINT NOT NULL, updated_at BIGINT NOT NULL, submitted_at BIGINT NULL, approved_at BIGINT NULL,
        expires_at BIGINT NULL, sold_at BIGINT NULL, renewed INT NOT NULL DEFAULT 0
    )$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS listing_images (id $id, listing_id BIGINT NOT NULL, file VARCHAR(40) NOT NULL, hash VARCHAR(40) NOT NULL DEFAULT '', pos INT NOT NULL DEFAULT 0)$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS favorites (seller_id BIGINT NOT NULL, listing_id BIGINT NOT NULL, created_at BIGINT NOT NULL, PRIMARY KEY (seller_id, listing_id))$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS reports (id $id, listing_id BIGINT NOT NULL, reason VARCHAR(12) NOT NULL, note VARCHAR(300) NOT NULL DEFAULT '', ip_hash VARCHAR(32) NOT NULL, status VARCHAR(8) NOT NULL DEFAULT 'open', created_at BIGINT NOT NULL)$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS listing_stats (listing_id BIGINT NOT NULL, day VARCHAR(10) NOT NULL, views INT NOT NULL DEFAULT 0, wa INT NOT NULL DEFAULT 0, calls INT NOT NULL DEFAULT 0, PRIMARY KEY (listing_id, day))$eng");
    $p->exec("CREATE TABLE IF NOT EXISTS moderation (id $id, listing_id BIGINT NOT NULL, actor VARCHAR(40) NOT NULL, action VARCHAR(20) NOT NULL, note VARCHAR(300) NOT NULL DEFAULT '', ts BIGINT NOT NULL)$eng");
    foreach (['CREATE INDEX listings_status ON listings (status, approved_at)', 'CREATE INDEX listings_seller ON listings (seller_id)', 'CREATE INDEX listings_brand ON listings (brand_id)',
              'CREATE INDEX listings_city ON listings (city)', 'CREATE INDEX images_listing ON listing_images (listing_id, pos)', 'CREATE INDEX reports_listing ON reports (listing_id, status)'] as $ddl) {
        try {
            $p->exec($ddl);
        } catch (PDOException $e) {
            // already there
        }
    }
    if ((int) $p->query('SELECT COUNT(*) FROM mk_brands')->fetchColumn() === 0) {
        $ins = $p->prepare('INSERT INTO mk_brands (slug, name, sort) VALUES (?, ?, ?)');
        foreach (MK_BRANDS as $i => $b) {
            $ins->execute([mk_slug($b), $b, $i]);
        }
    }
    if ((int) $p->query('SELECT COUNT(*) FROM mk_categories')->fetchColumn() === 0) {
        $ins = $p->prepare('INSERT INTO mk_categories (slug, name) VALUES (?, ?)');
        foreach (['smartphones' => 'Smartphones', 'feature-phones' => 'Feature phones', 'tablets' => 'Tablets'] as $s => $n) {
            $ins->execute([$s, $n]);
        }
    }
    $done = true;
}

/* ---------- small helpers ---------- */

function mk_slug(string $s): string
{
    $s = strtolower(trim((string) preg_replace('/[^a-z0-9]+/i', '-', (string) iconv('UTF-8', 'ASCII//TRANSLIT//IGNORE', $s))));
    return trim($s, '-');
}

function mk_money(int $n): string
{
    return 'Rs ' . number_format($n);
}

function mk_date(?int $ts): string
{
    return $ts ? date('j M Y', $ts) : '';
}

function mk_clean(string $s, int $max): string
{
    $s = (string) preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', trim($s));
    return mb_substr($s, 0, $max);
}

/** Pakistani mobile number as 923XXXXXXXXX, or '' when it is not one. */
function mk_phone(string $raw): string
{
    $d = (string) preg_replace('/\D+/', '', $raw);
    $d = whatsapp_number($d);
    return preg_match('/^923\d{9}$/', $d) === 1 ? $d : '';
}

function mk_phone_pretty(string $n): string
{
    return preg_match('/^92(3\d{2})(\d{7})$/', $n, $m) === 1 ? '0' . $m[1] . ' ' . $m[2] : $n;
}

/** True when the text holds a link, an e-mail address or a long digit run (phone or IMEI). Keeps contact details in the contact fields. */
function mk_text_problem(string $s): string
{
    if (preg_match('~(https?:|ftp:|www\.|\b[a-z0-9-]+\.(com|pk|net|org|info|xyz|link|ly|me|co|io|app|shop|store|click|top)\b|@[a-z0-9.-]+\.[a-z]{2,})~i', $s) === 1) {
        return 'Links and e-mail addresses are not allowed. Buyers contact you through the buttons on your listing.';
    }
    if (preg_match('/(?:\d[\s.\-]?){10,}/', $s) === 1) {
        return 'Please do not put phone numbers or IMEI numbers in the text. Use the contact fields; buyers can ask for the IMEI when they meet you.';
    }
    return '';
}

function mk_ip_hash(): string
{
    return substr(hash_hmac('sha256', client_ip(), (string) cfg('secret')), 0, 32);
}

/* ---------- seller session ---------- */

function seller_cookie_set(array $s): void
{
    $body = sprintf('%010x%08x%08x', (int) $s['id'], time(), (int) $s['session_ver']);
    $val = $body . hmac_hex("seller|$body");
    setcookie(MK_COOKIE, $val, ['expires' => time() + 30 * 86400, 'path' => '/', 'secure' => (bool) cfg('secure_cookies', true), 'httponly' => true, 'samesite' => 'Lax']);
    $_COOKIE[MK_COOKIE] = $val;
}

function seller_cookie_clear(): void
{
    setcookie(MK_COOKIE, '', ['expires' => time() - 3600, 'path' => '/', 'secure' => (bool) cfg('secure_cookies', true), 'httponly' => true, 'samesite' => 'Lax']);
    unset($_COOKIE[MK_COOKIE]);
}

/** The signed-in seller, or null. A suspended seller, a changed password or an old cookie all return null. */
function seller_current(): ?array
{
    $v = (string) ($_COOKIE[MK_COOKIE] ?? '');
    if (!preg_match('/^([0-9a-f]{10})([0-9a-f]{8})([0-9a-f]{8})([0-9a-f]{64})$/', $v, $m)) {
        return null;
    }
    if (!hash_equals(hmac_hex("seller|$m[1]$m[2]$m[3]"), $m[4]) || time() - (int) hexdec($m[2]) > 30 * 86400) {
        return null;
    }
    $s = db()->prepare('SELECT * FROM sellers WHERE id = ?');
    $s->execute([(int) hexdec($m[1])]);
    $row = $s->fetch();
    if ($row === false || $row['status'] !== 'active' || (int) $row['session_ver'] !== (int) hexdec($m[3])) {
        return null;
    }
    return $row;
}

function seller_token(array $s): string
{
    return form_token('mk|' . $s['id']);
}

function seller_post_ok(array $s): bool
{
    return ($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && form_token_ok('mk|' . $s['id'], (string) ($_POST['t'] ?? '')) && request_is_ours();
}

function seller_register(string $name, string $email, string $password): array
{
    $err = [];
    $name = mk_clean($name, 80);
    $email = normalize_email($email);
    if (mb_strlen($name) < 2) {
        $err['name'] = 'Enter your name.';
    }
    if (filter_var($email, FILTER_VALIDATE_EMAIL) === false || strlen($email) > 190) {
        $err['email'] = 'Enter a valid e-mail address.';
    }
    if (($pp = password_problem($password)) !== '') {
        $err['password'] = $pp;
    }
    if ($err) {
        return [null, $err];
    }
    if (rate_over('mk-reg:' . client_ip(), 5, 3600)) {
        return [null, ['form' => 'Too many sign-ups from this connection. Please try again in an hour.']];
    }
    rate_add('mk-reg:' . client_ip());
    $q = db()->prepare('SELECT id FROM sellers WHERE email = ?');
    $q->execute([$email]);
    if ($q->fetch() !== false) {
        return [null, ['email' => 'An account with this e-mail already exists. Sign in, or reset your password.']];
    }
    db()->prepare('INSERT INTO sellers (email, pass_hash, name, created_at) VALUES (?, ?, ?, ?)')->execute([$email, password_hash($password, PASSWORD_DEFAULT), $name, time()]);
    $id = (int) db()->lastInsertId();
    return [seller_by_id($id), []];
}

function seller_by_id(int $id): ?array
{
    $s = db()->prepare('SELECT * FROM sellers WHERE id = ?');
    $s->execute([$id]);
    $r = $s->fetch();
    return $r === false ? null : $r;
}

/** @return array{0:?array,1:string} seller and an error text */
function seller_login(string $email, string $password): array
{
    $email = normalize_email($email);
    if (rate_over('mk-login:' . client_ip(), 15, 900) || rate_over('mk-login-e:' . $email, 8, 900)) {
        return [null, 'Too many attempts. Please wait 15 minutes and try again.'];
    }
    $q = db()->prepare('SELECT * FROM sellers WHERE email = ?');
    $q->execute([$email]);
    $s = $q->fetch();
    $ok = password_verify($password, $s === false ? DUMMY_HASH : (string) $s['pass_hash']);
    if ($s === false || !$ok || (int) $s['is_house'] === 1) {
        rate_add('mk-login:' . client_ip());
        rate_add('mk-login-e:' . $email);
        return [null, 'The e-mail or password is not right.'];
    }
    if ($s['status'] !== 'active') {
        return [null, 'This account has been suspended. Contact us if you think this is a mistake.'];
    }
    db()->prepare('UPDATE sellers SET last_login = ? WHERE id = ?')->execute([time(), $s['id']]);
    return [$s, ''];
}

function seller_set_password(int $id, string $new, bool $mustChange = false): void
{
    db()->prepare('UPDATE sellers SET pass_hash = ?, session_ver = session_ver + 1, must_change = ?, reset_hash = NULL, reset_exp = NULL WHERE id = ?')
        ->execute([password_hash($new, PASSWORD_DEFAULT), $mustChange ? 1 : 0, $id]);
}

/** The account that owns the shop's own listings (Mobile Zone Arifwala). Nobody can sign in to it with a password. */
function house_seller(): array
{
    $q = db()->query('SELECT * FROM sellers WHERE is_house = 1 LIMIT 1');
    $r = $q->fetch();
    if ($r !== false) {
        return $r;
    }
    db()->prepare("INSERT INTO sellers (email, pass_hash, name, type, city, area, phone, whatsapp, contact_pref, is_house, created_at) VALUES (?, ?, 'Mobile Zone Arifwala', 'shop', 'Arifwala', '', '923151053057', '923151053057', 'both', 1, ?)")
        ->execute(['house@knowlixa.invalid', password_hash(bin2hex(random_bytes(24)), PASSWORD_DEFAULT), time()]);
    return seller_by_id((int) db()->lastInsertId()) ?? [];
}

/** Where a password reset message goes. mail_transport: 'mail' (PHP mail()), 'file' (tests) or off (default). */
function mk_mail_enabled(): bool
{
    return in_array(cfg('mail_transport', 'off'), ['mail', 'file'], true);
}

function mk_send_mail(string $to, string $subject, string $body): bool
{
    $t = cfg('mail_transport', 'off');
    if ($t === 'file') {
        return file_put_contents((string) cfg('mail_file'), "TO: $to\nSUBJECT: $subject\n$body\n---\n", FILE_APPEND) !== false;
    }
    if ($t === 'mail') {
        $from = (string) cfg('mail_from', 'no-reply@knowlixa.com');
        return @mail($to, $subject, $body, "From: Knowlixa <$from>\r\nContent-Type: text/plain; charset=utf-8");
    }
    return false;
}

/* ---------- validation ---------- */

/**
 * Checks the listing form. $final = true is the submit for approval check; false is the lenient draft check.
 * @return array{0:array,1:array} cleaned values and errors by field
 */
function mk_validate(array $in, bool $final): array
{
    $v = [];
    $e = [];
    $brand = (string) ($in['brand'] ?? '');
    $bq = db()->prepare('SELECT id FROM mk_brands WHERE slug = ? AND active = 1');
    $bq->execute([$brand]);
    $bid = $bq->fetchColumn();
    $v['brand_id'] = $bid === false ? 0 : (int) $bid;
    $v['brand'] = $brand;
    if ($v['brand_id'] === 0) {
        $e['brand'] = 'Choose the brand.';
    }
    $v['model'] = mk_clean((string) ($in['model'] ?? ''), 80);
    if (mb_strlen($v['model']) < 2 || preg_match('/^[\p{L}\p{N} +\-\/().,&\']+$/u', $v['model']) !== 1) {
        $e['model'] = 'Enter the model, for example "iPhone 13 Pro" (letters, numbers and spaces).';
    }
    $v['storage'] = strtoupper(str_replace(' ', '', mk_clean((string) ($in['storage'] ?? ''), 12)));
    if ($v['storage'] !== '' && preg_match('/^\d{1,4}(GB|TB|MB)$/', $v['storage']) !== 1) {
        $e['storage'] = 'Storage looks like 128GB or 1TB.';
    }
    $v['ram'] = strtoupper(str_replace(' ', '', mk_clean((string) ($in['ram'] ?? ''), 12)));
    if ($v['ram'] !== '' && preg_match('/^\d{1,3}GB$/', $v['ram']) !== 1) {
        $e['ram'] = 'RAM looks like 8GB.';
    }
    $v['color'] = mk_clean((string) ($in['color'] ?? ''), 30);
    foreach (['pta' => MK_PTA, 'sim' => MK_SIM, 'cond' => MK_COND, 'kind' => MK_KIND] as $k => $opts) {
        $v[$k] = (string) ($in[$k] ?? '');
        if (!isset($opts[$v[$k]])) {
            $e[$k] = 'Choose an option.';
            $v[$k] = array_key_first($opts);
        }
    }
    if ($v['kind'] === 'new') {
        $v['cond'] = 'new';
    } elseif ($v['cond'] === 'new') {
        $e['cond'] = 'A used or refurbished phone cannot be "Brand new".';
    }
    $v['box'] = ($in['box'] ?? '') === '1' ? 1 : 0;
    $v['accessories'] = mk_clean((string) ($in['accessories'] ?? ''), 150);
    $price = (string) preg_replace('/[,\s]/', '', (string) ($in['price'] ?? ''));
    $v['price'] = ctype_digit($price) && strlen($price) <= 9 ? (int) $price : 0;
    if ($v['price'] < 1000 || $v['price'] > 50000000) {
        $e['price'] = 'Enter the asking price in rupees, between 1,000 and 50,000,000.';
    }
    $v['negotiable'] = ($in['negotiable'] ?? '') === '1' ? 1 : 0;
    $v['description'] = mk_clean((string) ($in['description'] ?? ''), 1500);
    if ($final && mb_strlen($v['description']) < 20) {
        $e['description'] = 'Describe the phone in at least 20 characters: how it works, any marks, battery health.';
    }
    $v['purchase_date'] = mk_clean((string) ($in['purchase_date'] ?? ''), 10);
    if ($v['purchase_date'] !== '' && (preg_match('/^\d{4}-\d{2}-\d{2}$/', $v['purchase_date']) !== 1 || $v['purchase_date'] > date('Y-m-d') || $v['purchase_date'] < '2005-01-01')) {
        $e['purchase_date'] = 'Enter a real purchase date or leave it empty.';
    }
    $v['reason'] = mk_clean((string) ($in['reason'] ?? ''), 200);
    foreach (['description', 'accessories', 'reason', 'color'] as $k) {
        if (($pb = mk_text_problem($v[$k])) !== '') {
            $e[$k] = $pb;
        }
    }
    $v['city'] = mk_clean((string) ($in['city'] ?? ''), 40);
    $v['area'] = mk_clean((string) ($in['area'] ?? ''), 60);
    if ($final && mb_strlen($v['city']) < 2) {
        $e['city'] = 'Enter your city.';
    }
    // seller details (saved on the seller profile)
    $v['sname'] = mk_clean((string) ($in['sname'] ?? ''), 80);
    $v['stype'] = (string) ($in['stype'] ?? 'individual');
    $v['phone'] = mk_phone((string) ($in['phone'] ?? ''));
    $v['whatsapp'] = mk_phone((string) ($in['whatsapp'] ?? ''));
    $v['contact_pref'] = (string) ($in['contact_pref'] ?? 'whatsapp');
    if (!isset(MK_SELLER_TYPE[$v['stype']])) {
        $e['stype'] = 'Choose Individual or Mobile shop.';
    }
    if (!isset(MK_CONTACT[$v['contact_pref']])) {
        $e['contact_pref'] = 'Choose how buyers should contact you.';
    }
    if (trim((string) ($in['phone'] ?? '')) !== '' && $v['phone'] === '') {
        $e['phone'] = 'Enter a Pakistani mobile number such as 0300 1234567.';
    }
    if (trim((string) ($in['whatsapp'] ?? '')) !== '' && $v['whatsapp'] === '') {
        $e['whatsapp'] = 'Enter a Pakistani mobile number such as 0300 1234567.';
    }
    if ($final) {
        if (mb_strlen($v['sname']) < 2) {
            $e['sname'] = 'Enter your name.';
        }
        $pref = $v['contact_pref'];
        if (($pref === 'whatsapp' && $v['whatsapp'] === '') || ($pref === 'call' && $v['phone'] === '') || ($pref === 'both' && ($v['whatsapp'] === '' || $v['phone'] === ''))) {
            $e['contact_pref'] = 'Enter the number that matches how you want to be contacted.';
        }
    }
    $v['category_id'] = max(1, (int) ($in['category_id'] ?? 1));
    return [$v, $e];
}

/* ---------- photos ---------- */

function mk_dir(): string
{
    return dirname(__DIR__) . '/phones/img';
}

function mk_photo_ok(string $name): bool
{
    return preg_match('/^m[0-9a-f]{16}\.jpg$/', $name) === 1;
}

/**
 * Re-encodes each uploaded photo ($_FILES[$field]) as a JPEG (1200 px) plus a 480 px thumbnail, so nothing uploaded is served as it came.
 * @return array<int,array{file:string,hash:string}> in the order uploaded, keyed by upload index
 */
function mk_save_photos(string $field, int $room): array
{
    $f = $_FILES[$field] ?? null;
    if ($f === null || !is_array($f['name'] ?? null)) {
        return [];
    }
    if (!function_exists('imagecreatefromstring')) {
        throw new RuntimeException('Photo upload is not available on this server yet.');
    }
    $dir = mk_dir();
    if (!is_dir($dir) && !@mkdir($dir, 0755, true) && !is_dir($dir)) {
        throw new RuntimeException('The photo folder could not be created.');
    }
    if (!is_file($dir . '/.htaccess')) {
        @file_put_contents($dir . '/.htaccess', "Options -Indexes\nphp_flag engine off\n");
    }
    $saved = [];
    try {
        foreach ($f['name'] as $i => $orig) {
            $err = (int) ($f['error'][$i] ?? UPLOAD_ERR_NO_FILE);
            if ($err === UPLOAD_ERR_NO_FILE) {
                continue;
            }
            if (count($saved) >= $room) {
                throw new RuntimeException('A listing can have at most ' . MK_MAX_PHOTOS . ' photos.');
            }
            $tmp = (string) $f['tmp_name'][$i];
            if ($err !== UPLOAD_ERR_OK || !is_uploaded_file($tmp)) {
                throw new RuntimeException('A photo could not be uploaded. Try a smaller picture.');
            }
            if ((int) $f['size'][$i] > MK_MAX_BYTES || (int) $f['size'][$i] < 1) {
                throw new RuntimeException('Each photo must be smaller than 10 MB.');
            }
            $info = @getimagesize($tmp);
            if ($info === false || !in_array($info[2], [IMAGETYPE_JPEG, IMAGETYPE_PNG, IMAGETYPE_WEBP], true) || $info[0] * $info[1] > 40000000 || $info[0] < 200 || $info[1] < 200) {
                throw new RuntimeException('Photos must be real JPEG, PNG or WebP pictures, at least 200 px wide.');
            }
            $raw = (string) file_get_contents($tmp);
            $img = @imagecreatefromstring($raw);
            if ($img === false) {
                throw new RuntimeException('A photo could not be read. Try another one.');
            }
            $base = 'm' . bin2hex(random_bytes(8));
            foreach ([[1200, ''], [480, '_t']] as [$w, $suffix]) {
                $im = $img;
                if (imagesx($im) > $w) {
                    $sc = imagescale($im, $w);
                    if ($sc !== false) {
                        $im = $sc;
                    }
                }
                $flat = imagecreatetruecolor(imagesx($im), imagesy($im));
                imagefill($flat, 0, 0, (int) imagecolorallocate($flat, 255, 255, 255));
                imagecopy($flat, $im, 0, 0, 0, 0, imagesx($im), imagesy($im));
                if (!imagejpeg($flat, $dir . '/' . $base . $suffix . '.jpg', $suffix === '' ? 82 : 78)) {
                    throw new RuntimeException('A photo could not be saved.');
                }
            }
            $saved[(int) $i] = ['file' => $base . '.jpg', 'hash' => sha1($raw)];
        }
    } catch (Throwable $e) {
        foreach ($saved as $s) {
            mk_photo_delete($s['file']);
        }
        throw $e instanceof RuntimeException ? $e : new RuntimeException('A photo could not be processed.');
    }
    return $saved;
}

function mk_photo_delete(string $file): void
{
    if (mk_photo_ok($file)) {
        @unlink(mk_dir() . '/' . $file);
        @unlink(mk_dir() . '/' . substr($file, 0, -4) . '_t.jpg');
    }
}

function mk_thumb(string $file): string
{
    return '/phones/img/' . substr($file, 0, -4) . '_t.jpg';
}

function mk_full(string $file): string
{
    return '/phones/img/' . $file;
}

function mk_images(int $listingId): array
{
    $q = db()->prepare('SELECT * FROM listing_images WHERE listing_id = ? ORDER BY pos, id');
    $q->execute([$listingId]);
    return $q->fetchAll();
}

/* ---------- listings ---------- */

function mk_title(array $v, string $brandName): string
{
    $m = $v['model'];
    if (stripos($m, $brandName) === 0 || $brandName === 'Other') {
        $t = $m;
    } else {
        $t = $brandName . ' ' . $m;
    }
    return mb_substr(trim($t . ($v['storage'] !== '' ? ' ' . $v['storage'] : '')), 0, 160);
}

function mk_unique_slug(string $title, int $selfId = 0): string
{
    $base = mk_slug($title) ?: 'phone';
    $slug = in_array($base, MK_RESERVED, true) ? $base . '-phone' : $base;
    $n = 1;
    $q = db()->prepare('SELECT id FROM listings WHERE slug = ?');
    while (true) {
        $try = $n === 1 ? $slug : $slug . '-' . $n;
        $q->execute([$try]);
        $r = $q->fetchColumn();
        if ($r === false || (int) $r === $selfId) {
            return $try;
        }
        $n++;
    }
}

function mk_fingerprint(int $sellerId, array $v): string
{
    return sha1($sellerId . '|' . $v['brand_id'] . '|' . strtolower($v['model']) . '|' . $v['storage'] . '|' . $v['price']);
}

function mk_listing(int $id): ?array
{
    $q = db()->prepare('SELECT l.*, b.name AS brand_name, b.slug AS brand_slug FROM listings l JOIN mk_brands b ON b.id = l.brand_id WHERE l.id = ?');
    $q->execute([$id]);
    $r = $q->fetch();
    return $r === false ? null : $r;
}

function mk_listing_by_slug(string $slug): ?array
{
    $q = db()->prepare('SELECT l.*, b.name AS brand_name, b.slug AS brand_slug FROM listings l JOIN mk_brands b ON b.id = l.brand_id WHERE l.slug = ?');
    $q->execute([$slug]);
    $r = $q->fetch();
    return $r === false ? null : $r;
}

/** Is this listing shown to the public right now? (approved, not expired, seller active) */
function mk_public(array $l): bool
{
    if ($l['status'] !== 'approved' || ((int) $l['expires_at'] > 0 && (int) $l['expires_at'] <= time())) {
        return false;
    }
    $s = seller_by_id((int) $l['seller_id']);
    return $s !== null && $s['status'] === 'active';
}

/** Status as the owner should see it: an approved listing past its date is "expired". */
function mk_state(array $l): string
{
    if ($l['status'] === 'approved' && (int) $l['expires_at'] > 0 && (int) $l['expires_at'] <= time()) {
        return 'expired';
    }
    return $l['status'];
}

function mk_log(int $listingId, string $actor, string $action, string $note = ''): void
{
    db()->prepare('INSERT INTO moderation (listing_id, actor, action, note, ts) VALUES (?, ?, ?, ?, ?)')->execute([$listingId, $actor, $action, mb_substr($note, 0, 300), time()]);
}

/**
 * Creates or updates a listing and its photos. $seq is the final picture order: "e12" keeps stored image 12, "n0" is the first new upload.
 * Returns [listingId, errors]. $submit = true sends it for approval.
 */
function mk_save_listing(array $seller, array $v, ?array $existing, string $seq, bool $submit): array
{
    $p = db();
    $brand = $p->prepare('SELECT name FROM mk_brands WHERE id = ?');
    $brand->execute([$v['brand_id']]);
    $brandName = (string) ($brand->fetchColumn() ?: 'Other');
    $title = mk_title($v, $brandName);
    $old = $existing ? mk_images((int) $existing['id']) : [];
    $oldById = [];
    foreach ($old as $im) {
        $oldById[(int) $im['id']] = $im;
    }
    // new uploads
    $room = MK_MAX_PHOTOS;
    try {
        $new = mk_save_photos('photos', $room);
    } catch (RuntimeException $e) {
        return [0, ['photos' => $e->getMessage()]];
    }
    $order = [];
    foreach (array_filter(explode(',', $seq)) as $tok) {
        if (preg_match('/^e(\d+)$/', $tok, $m) && isset($oldById[(int) $m[1]])) {
            $order[] = ['old', (int) $m[1]];
        } elseif (preg_match('/^n(\d+)$/', $tok, $m) && isset($new[(int) $m[1]])) {
            $order[] = ['new', (int) $m[1]];
        }
    }
    // no sequence sent (plain form without JavaScript): keep stored pictures, then the new ones in upload order
    if ($seq === '') {
        foreach ($old as $im) {
            $order[] = ['old', (int) $im['id']];
        }
        foreach (array_keys($new) as $i) {
            $order[] = ['new', $i];
        }
    }
    $usedNew = [];
    foreach ($order as $o) {
        if ($o[0] === 'new') {
            $usedNew[$o[1]] = true;
        }
    }
    foreach ($new as $i => $n) {
        if (!isset($usedNew[$i])) {
            mk_photo_delete($n['file']);
            unset($new[$i]);
        }
    }
    $order = array_slice($order, 0, MK_MAX_PHOTOS);
    $err = [];
    if ($submit && count($order) < MK_MIN_PHOTOS) {
        $err['photos'] = 'Add at least ' . MK_MIN_PHOTOS . ' real photos of the phone: front, back and screen or sides.';
    }
    $fp = mk_fingerprint((int) $seller['id'], $v);
    if ($submit) {
        $d = $p->prepare("SELECT id FROM listings WHERE fingerprint = ? AND status IN ('pending','approved') AND id <> ?");
        $d->execute([$fp, $existing ? (int) $existing['id'] : 0]);
        if ($d->fetch() !== false) {
            $err['form'] = 'You already have an active listing for this phone at this price.';
        }
        if (rate_over('mk-submit:' . $seller['id'], 10, 86400)) {
            $err['form'] = 'You have submitted many listings today. Please try again tomorrow.';
        }
    }
    if ($err) {
        foreach ($new as $n) {
            mk_photo_delete($n['file']);
        }
        return [0, $err];
    }
    $now = time();
    $status = $existing ? $existing['status'] : 'draft';
    $material = $existing === null;
    if ($existing) {
        foreach (['brand_id', 'model', 'storage', 'ram', 'color', 'pta', 'sim', 'cond', 'kind', 'box', 'accessories', 'description', 'purchase_date', 'reason', 'city', 'area'] as $k) {
            if ((string) $existing[$k] !== (string) $v[$k]) {
                $material = true;
            }
        }
        $keptIds = array_map(static fn($o) => $o[1], array_filter($order, static fn($o) => $o[0] === 'old'));
        if ($new || count($keptIds) !== count($old) || $keptIds !== array_map(static fn($im) => (int) $im['id'], $old)) {
            $material = true;
        }
    }
    if ($submit) {
        $status = 'pending';
    } elseif ($existing && in_array($existing['status'], ['approved', 'rejected', 'pending'], true) && $material) {
        $status = $existing['status'] === 'approved' ? 'pending' : $existing['status']; // an edited live listing goes back for review
    }
    if ($existing && $existing['status'] === 'approved' && !$material) {
        $status = 'approved';
    }
    if ($existing && $existing['status'] === 'rejected' && $submit) {
        $status = 'pending';
    }
    $p->beginTransaction();
    try {
        if ($existing === null) {
            $slug = mk_unique_slug($title);
            $p->prepare('INSERT INTO listings (seller_id, brand_id, category_id, model, slug, title, storage, ram, color, pta, sim, cond, kind, box, accessories, price, negotiable, description, purchase_date, reason, city, area, status, fingerprint, created_at, updated_at, submitted_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)')->execute([
                $seller['id'], $v['brand_id'], $v['category_id'], $v['model'], $slug, $title, $v['storage'], $v['ram'], $v['color'], $v['pta'], $v['sim'], $v['cond'], $v['kind'], $v['box'], $v['accessories'],
                $v['price'], $v['negotiable'], $v['description'], $v['purchase_date'], $v['reason'], $v['city'], $v['area'], $status, $fp, $now, $now, $submit ? $now : null]);
            $lid = (int) $p->lastInsertId();
        } else {
            $lid = (int) $existing['id'];
            $slug = $existing['slug'];
            if ($existing['status'] !== 'approved' && $existing['status'] !== 'sold') {
                $slug = mk_unique_slug($title, $lid); // the address follows the name until the listing is first approved
            }
            $p->prepare('UPDATE listings SET brand_id=?, category_id=?, model=?, slug=?, title=?, storage=?, ram=?, color=?, pta=?, sim=?, cond=?, kind=?, box=?, accessories=?, price=?, negotiable=?, description=?, purchase_date=?, reason=?, city=?, area=?, status=?, fingerprint=?, updated_at=?, submitted_at=?, reject_reason=? WHERE id=?')->execute([
                $v['brand_id'], $v['category_id'], $v['model'], $slug, $title, $v['storage'], $v['ram'], $v['color'], $v['pta'], $v['sim'], $v['cond'], $v['kind'], $v['box'], $v['accessories'],
                $v['price'], $v['negotiable'], $v['description'], $v['purchase_date'], $v['reason'], $v['city'], $v['area'], $status, $fp, $now, $submit ? $now : $existing['submitted_at'],
                $submit ? '' : $existing['reject_reason'], $lid]);
        }
        $keep = [];
        foreach ($order as $o) {
            if ($o[0] === 'old') {
                $keep[] = $o[1];
            }
        }
        foreach ($oldById as $iid => $im) {
            if (!in_array($iid, $keep, true)) {
                $p->prepare('DELETE FROM listing_images WHERE id = ?')->execute([$iid]);
                mk_photo_delete($im['file']);
            }
        }
        $pos = 0;
        $flag = '';
        foreach ($order as $o) {
            if ($o[0] === 'old') {
                $p->prepare('UPDATE listing_images SET pos = ? WHERE id = ?')->execute([$pos, $o[1]]);
            } else {
                $n = $new[$o[1]];
                $p->prepare('INSERT INTO listing_images (listing_id, file, hash, pos) VALUES (?,?,?,?)')->execute([$lid, $n['file'], $n['hash'], $pos]);
                $dup = $p->prepare('SELECT COUNT(*) FROM listing_images i JOIN listings l ON l.id = i.listing_id WHERE i.hash = ? AND l.seller_id <> ?');
                $dup->execute([$n['hash'], $seller['id']]);
                if ((int) $dup->fetchColumn() > 0) {
                    $flag = 'A photo was already used by another seller';
                }
            }
            $pos++;
        }
        if ($flag !== '') {
            $p->prepare('UPDATE listings SET flag = ? WHERE id = ?')->execute([$flag, $lid]);
        }
        $p->commit();
    } catch (Throwable $e) {
        $p->rollBack();
        foreach ($new as $n) {
            mk_photo_delete($n['file']);
        }
        error_log('market save: ' . $e->getMessage());
        return [0, ['form' => 'The listing could not be saved. Please try again.']];
    }
    // seller profile follows what was typed
    $p->prepare('UPDATE sellers SET name = ?, type = ?, city = ?, area = ?, phone = ?, whatsapp = ?, contact_pref = ? WHERE id = ?')->execute([
        $v['sname'] !== '' ? $v['sname'] : $seller['name'], $v['stype'], $v['city'] !== '' ? $v['city'] : $seller['city'], $v['area'], $v['phone'], $v['whatsapp'], $v['contact_pref'], $seller['id']]);
    if ($submit) {
        rate_add('mk-submit:' . $seller['id']);
        mk_log($lid, 'seller', 'submitted');
    }
    return [$lid, []];
}

function mk_delete_listing(int $id): void
{
    foreach (mk_images($id) as $im) {
        mk_photo_delete($im['file']);
    }
    $p = db();
    foreach (['listing_images', 'favorites', 'reports', 'listing_stats', 'moderation'] as $t) {
        $p->prepare("DELETE FROM $t WHERE listing_id = ?")->execute([$id]);
    }
    $p->prepare('DELETE FROM listings WHERE id = ?')->execute([$id]);
}

/* ---------- search ---------- */

const MK_SORTS = ['new' => 'l.approved_at DESC, l.id DESC', 'low' => 'l.price ASC, l.id DESC', 'high' => 'l.price DESC, l.id DESC'];

function mk_like(string $s): string
{
    return '%' . str_replace(['\\', '%', '_'], ['\\\\', '\\%', '\\_'], $s) . '%';
}

/** Filters come from the query string. Everything is bound as a parameter. */
function mk_filters(array $q): array
{
    $f = [];
    $f['q'] = mk_clean((string) ($q['q'] ?? ''), 60);
    $f['brand'] = preg_match('/^[a-z0-9-]{1,60}$/', (string) ($q['brand'] ?? '')) === 1 ? (string) $q['brand'] : '';
    $f['model'] = mk_clean((string) ($q['model'] ?? ''), 80);
    $f['min'] = ctype_digit((string) ($q['min'] ?? '')) ? (int) $q['min'] : 0;
    $f['max'] = ctype_digit((string) ($q['max'] ?? '')) ? (int) $q['max'] : 0;
    $f['city'] = mk_clean((string) ($q['city'] ?? ''), 40);
    $f['cond'] = isset(MK_COND[(string) ($q['cond'] ?? '')]) ? (string) $q['cond'] : '';
    $f['kind'] = isset(MK_KIND[(string) ($q['kind'] ?? '')]) ? (string) $q['kind'] : '';
    $f['pta'] = isset(MK_PTA[(string) ($q['pta'] ?? '')]) ? (string) $q['pta'] : '';
    $f['storage'] = strtoupper(preg_replace('/[^0-9a-zA-Z]/', '', (string) ($q['storage'] ?? '')) ?? '');
    $f['ram'] = strtoupper(preg_replace('/[^0-9a-zA-Z]/', '', (string) ($q['ram'] ?? '')) ?? '');
    $f['seller'] = isset(MK_SELLER_TYPE[(string) ($q['seller'] ?? '')]) ? (string) $q['seller'] : '';
    $f['sort'] = isset(MK_SORTS[(string) ($q['sort'] ?? '')]) ? (string) $q['sort'] : 'new';
    $f['featured'] = ($q['featured'] ?? '') === '1' ? 1 : 0;
    return $f;
}

/** @return array{0:string,1:array} where-clause and parameters for public listings */
function mk_where(array $f): array
{
    $w = ["l.status = 'approved'", '(l.expires_at IS NULL OR l.expires_at > ?)', "s.status = 'active'"];
    $a = [time()];
    if ($f['q'] !== '') {
        foreach (preg_split('/\s+/', $f['q']) ?: [] as $t) {
            if ($t === '') {
                continue;
            }
            $w[] = "(l.title LIKE ? ESCAPE '\\' OR l.model LIKE ? ESCAPE '\\' OR b.name LIKE ? ESCAPE '\\' OR l.description LIKE ? ESCAPE '\\' OR l.color LIKE ? ESCAPE '\\')";
            array_push($a, mk_like($t), mk_like($t), mk_like($t), mk_like($t), mk_like($t));
        }
    }
    if ($f['brand'] !== '') {
        $w[] = 'b.slug = ?';
        $a[] = $f['brand'];
    }
    if ($f['model'] !== '') {
        $w[] = "l.model LIKE ? ESCAPE '\\'";
        $a[] = mk_like($f['model']);
    }
    if ($f['min'] > 0) {
        $w[] = 'l.price >= ?';
        $a[] = $f['min'];
    }
    if ($f['max'] > 0) {
        $w[] = 'l.price <= ?';
        $a[] = $f['max'];
    }
    if ($f['city'] !== '') {
        $w[] = 'LOWER(l.city) = LOWER(?)';
        $a[] = $f['city'];
    }
    foreach (['cond' => 'l.cond', 'kind' => 'l.kind', 'pta' => 'l.pta', 'storage' => 'l.storage', 'ram' => 'l.ram'] as $k => $col) {
        if ($f[$k] !== '') {
            $w[] = "$col = ?";
            $a[] = $f[$k];
        }
    }
    if ($f['seller'] !== '') {
        $w[] = 's.type = ?';
        $a[] = $f['seller'];
    }
    if ($f['featured']) {
        $w[] = 'l.featured = 1';
    }
    return [implode(' AND ', $w), $a];
}

/** @return array{0:array,1:int} rows and total count */
function mk_search(array $f, int $page, int $per = MK_PAGE): array
{
    [$w, $a] = mk_where($f);
    $from = 'FROM listings l JOIN mk_brands b ON b.id = l.brand_id JOIN sellers s ON s.id = l.seller_id WHERE ' . $w;
    $c = db()->prepare('SELECT COUNT(*) ' . $from);
    $c->execute($a);
    $total = (int) $c->fetchColumn();
    $order = ($f['sort'] === 'new' ? 'l.featured DESC, ' : '') . MK_SORTS[$f['sort']];
    $q = db()->prepare('SELECT l.*, b.name AS brand_name, b.slug AS brand_slug, s.type AS seller_type, s.name AS seller_name,
        (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover ' . $from . ' ORDER BY ' . $order . ' LIMIT ' . (int) $per . ' OFFSET ' . (int) max(0, ($page - 1) * $per));
    $q->execute($a);
    return [$q->fetchAll(), $total];
}

function mk_facets(string $col): array
{
    $allowed = ['l.city' => 'city', 'b.slug' => 'brand', 'l.storage' => 'storage', 'l.ram' => 'ram'];
    if (!isset($allowed[$col])) {
        return [];
    }
    $sel = $col === 'b.slug' ? 'b.slug AS v, b.name AS label' : "$col AS v, $col AS label";
    $q = db()->prepare("SELECT $sel, COUNT(*) AS n FROM listings l JOIN mk_brands b ON b.id = l.brand_id JOIN sellers s ON s.id = l.seller_id
        WHERE l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) AND s.status = 'active' AND $col <> '' GROUP BY v, label ORDER BY n DESC, label LIMIT 40");
    $q->execute([time()]);
    return $q->fetchAll();
}

function mk_similar(array $l, int $n = 4): array
{
    $q = db()->prepare("SELECT l.*, b.name AS brand_name, s.type AS seller_type,
        (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover
        FROM listings l JOIN mk_brands b ON b.id = l.brand_id JOIN sellers s ON s.id = l.seller_id
        WHERE l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) AND s.status = 'active' AND l.id <> ? AND (l.brand_id = ? OR l.price BETWEEN ? AND ?)
        ORDER BY (l.brand_id = ?) DESC, ABS(l.price - ?) ASC LIMIT " . (int) $n);
    $q->execute([time(), $l['id'], $l['brand_id'], (int) ($l['price'] * 0.7), (int) ($l['price'] * 1.3), $l['brand_id'], $l['price']]);
    return $q->fetchAll();
}

/* ---------- stats and contact ---------- */

function mk_stat(int $listingId, string $col): void
{
    if (!in_array($col, ['views', 'wa', 'calls'], true)) {
        return;
    }
    $day = date('Y-m-d');
    $p = db();
    $u = $p->prepare("UPDATE listing_stats SET $col = $col + 1 WHERE listing_id = ? AND day = ?");
    $u->execute([$listingId, $day]);
    if ($u->rowCount() === 0) {
        try {
            $p->prepare("INSERT INTO listing_stats (listing_id, day, $col) VALUES (?, ?, 1)")->execute([$listingId, $day]);
        } catch (PDOException $e) {
            $u->execute([$listingId, $day]); // another request created the row first
        }
    }
}

function mk_totals(int $listingId): array
{
    $q = db()->prepare('SELECT COALESCE(SUM(views),0) v, COALESCE(SUM(wa),0) w, COALESCE(SUM(calls),0) c FROM listing_stats WHERE listing_id = ?');
    $q->execute([$listingId]);
    $r = $q->fetch();
    return ['views' => (int) $r['v'], 'wa' => (int) $r['w'], 'calls' => (int) $r['c']];
}

/** Which contact buttons a listing shows, from the seller's choice. The numbers themselves are never in the page. */
function mk_contact_options(array $seller): array
{
    $pref = $seller['contact_pref'];
    return [
        'wa' => in_array($pref, ['whatsapp', 'both'], true) && $seller['whatsapp'] !== '',
        'call' => in_array($pref, ['call', 'both'], true) && $seller['phone'] !== '',
    ];
}
