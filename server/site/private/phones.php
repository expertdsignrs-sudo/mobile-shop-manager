<?php
declare(strict_types=1);

/* Phones the shop has for sale, shown on /phones/ and managed at /admin/phones.php. Needs lib.php. The table is created the first time it is needed. */

const PHONE_COND = [
    'like_new' => 'Like new',
    'good' => 'Good',
    'used' => 'Used, visible marks',
];
const PHONE_STATUS = ['live', 'sold', 'hidden'];
const PHONE_MAX_PHOTOS = 3;
const PHONE_MAX_BYTES = 8388608; // 8 MB per photo before it is resized

function phones_ready(): void
{
    static $done = false;
    if ($done) {
        return;
    }
    $p = db();
    $mysql = $p->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    $id = $mysql ? 'BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY' : 'INTEGER PRIMARY KEY AUTOINCREMENT';
    $eng = $mysql ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    $p->exec("CREATE TABLE IF NOT EXISTS phones (
        id $id,
        created_at BIGINT NOT NULL,
        brand VARCHAR(60) NOT NULL,
        model VARCHAR(100) NOT NULL,
        storage VARCHAR(30) NOT NULL DEFAULT '',
        cond VARCHAR(40) NOT NULL,
        price BIGINT NOT NULL,
        details VARCHAR(500) NOT NULL DEFAULT '',
        photos VARCHAR(200) NOT NULL DEFAULT '',
        status VARCHAR(10) NOT NULL DEFAULT 'live'
    )$eng");
    $done = true;
}

/** Folder that holds the photos. It sits next to /phones/index.php so the web server can show them. */
function phone_dir(): string
{
    return dirname(__DIR__) . '/phones/img';
}

/** File names stored for a phone (only names this code made: 16 hex characters and .jpg). */
function phone_photo_names(string $stored): array
{
    $out = [];
    foreach (explode(',', $stored) as $n) {
        if (preg_match('/^[0-9a-f]{16}\.jpg$/', $n) === 1) {
            $out[] = $n;
        }
    }
    return $out;
}

/**
 * Checks and stores the uploaded photos from $_FILES[$field]. Every photo is decoded and written again as a JPEG no wider
 * than 1200 px, so nothing the visitor uploaded is served as it came. Returns the new file names, or throws RuntimeException
 * with a message for the admin.
 */
function phone_save_photos(string $field, int $room): array
{
    $f = $_FILES[$field] ?? null;
    if ($f === null || !is_array($f['name'] ?? null)) {
        return [];
    }
    if (!function_exists('imagecreatefromstring')) {
        throw new RuntimeException('Photos need the PHP GD extension, which is not installed on this server.');
    }
    $dir = phone_dir();
    if (!is_dir($dir) && !@mkdir($dir, 0755, true) && !is_dir($dir)) {
        throw new RuntimeException('The photo folder could not be created.');
    }
    if (!is_file($dir . '/.htaccess')) {
        @file_put_contents($dir . '/.htaccess', "Options -Indexes\n");
    }
    $saved = [];
    try {
        foreach ($f['name'] as $i => $orig) {
            $err = (int) ($f['error'][$i] ?? UPLOAD_ERR_NO_FILE);
            if ($err === UPLOAD_ERR_NO_FILE) {
                continue;
            }
            if (count($saved) >= $room) {
                throw new RuntimeException('A phone can have at most ' . PHONE_MAX_PHOTOS . ' photos.');
            }
            if ($err !== UPLOAD_ERR_OK) {
                throw new RuntimeException('A photo could not be uploaded (code ' . $err . '). Try a smaller file.');
            }
            $tmp = (string) $f['tmp_name'][$i];
            if (!is_uploaded_file($tmp)) {
                throw new RuntimeException('A photo could not be uploaded.');
            }
            if ((int) $f['size'][$i] > PHONE_MAX_BYTES || (int) $f['size'][$i] < 1) {
                throw new RuntimeException('Each photo must be smaller than 8 MB.');
            }
            $info = @getimagesize($tmp);
            if ($info === false || !in_array($info[2], [IMAGETYPE_JPEG, IMAGETYPE_PNG, IMAGETYPE_WEBP], true) || $info[0] * $info[1] > 40000000) {
                throw new RuntimeException('Photos must be JPEG, PNG or WebP pictures.');
            }
            $img = @imagecreatefromstring((string) file_get_contents($tmp));
            if ($img === false) {
                throw new RuntimeException('A photo could not be read. Try another one.');
            }
            $w = imagesx($img);
            if ($w > 1200) {
                $scaled = imagescale($img, 1200);
                if ($scaled !== false) {
                    $img = $scaled;
                }
            }
            $flat = imagecreatetruecolor(imagesx($img), imagesy($img));
            imagefill($flat, 0, 0, (int) imagecolorallocate($flat, 255, 255, 255));
            imagecopy($flat, $img, 0, 0, 0, 0, imagesx($img), imagesy($img));
            $name = bin2hex(random_bytes(8)) . '.jpg';
            if (!imagejpeg($flat, $dir . '/' . $name, 82)) {
                throw new RuntimeException('A photo could not be saved.');
            }
            $saved[] = $name;
        }
    } catch (Throwable $e) {
        phone_photo_delete(implode(',', $saved));
        throw $e instanceof RuntimeException ? $e : new RuntimeException('A photo could not be processed.');
    }
    return $saved;
}

function phone_photo_delete(string $stored): void
{
    foreach (phone_photo_names($stored) as $n) {
        @unlink(phone_dir() . '/' . $n);
    }
}
