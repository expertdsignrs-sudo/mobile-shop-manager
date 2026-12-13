<?php
// Copy to config.php on the server and fill in. config.php is never committed.
return [
    'db_dsn'   => 'mysql:host=127.0.0.1;port=3306;dbname=DATABASE;charset=utf8mb4',
    'db_user'  => 'DB_USER',
    'db_pass'  => 'DB_PASSWORD',
    // 64+ random characters. Changing it signs every app out.
    'secret'   => 'RANDOM_SECRET',
    // password_hash() of the first admin password. The admin page can change it afterwards.
    'admin_hash' => 'HASH',
    'secure_cookies' => true,
    // Proxies or CDN ranges whose X-Forwarded-For header may be believed, besides private addresses.
    // Leave empty unless the admin page shows the same address for every visitor. Never list a range you do not control.
    'trusted_proxies' => [],
];
