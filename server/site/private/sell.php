<?php
declare(strict_types=1);

/* Storage for the "sell or exchange your phone" requests. Needs lib.php. The table is created the first time it is needed. */

function sell_ready(): void
{
    static $done = false;
    if ($done) {
        return;
    }
    $p = db();
    $mysql = $p->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    $id = $mysql ? 'BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY' : 'INTEGER PRIMARY KEY AUTOINCREMENT';
    $eng = $mysql ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    $p->exec("CREATE TABLE IF NOT EXISTS sell_requests (
        id $id,
        created_at BIGINT NOT NULL,
        name VARCHAR(120) NOT NULL,
        phone VARCHAR(30) NOT NULL,
        city VARCHAR(80) NOT NULL,
        brand VARCHAR(60) NOT NULL,
        model VARCHAR(100) NOT NULL,
        storage VARCHAR(30) NOT NULL DEFAULT '',
        cond VARCHAR(40) NOT NULL,
        accessories VARCHAR(200) NOT NULL DEFAULT '',
        expected_price BIGINT NULL,
        want VARCHAR(10) NOT NULL DEFAULT 'sell',
        wanted_phone VARCHAR(120) NOT NULL DEFAULT '',
        note VARCHAR(500) NOT NULL DEFAULT '',
        status VARCHAR(12) NOT NULL DEFAULT 'new'
    )$eng");
    $done = true;
}
