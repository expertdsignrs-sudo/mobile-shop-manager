<?php
declare(strict_types=1);

/* Knowlixa Phones: the front controller for /phones/. The .htaccess in this folder sends every address that is not a real file here with ?r=<name>. */

require __DIR__ . '/../private/lib.php';
require __DIR__ . '/../private/forms.php';
require __DIR__ . '/../private/market.php';
require __DIR__ . '/../private/market_ui.php';

$r = trim((string) ($_GET['r'] ?? ''), '/');
try {
    market_ready();
    $me = seller_current();
    switch ($r) {
        case '':
            page_home($me);
            break;
        case 'browse':
            page_browse($me);
            break;
        case 'sell':
            route_listing_form($me, null, false);
            break;
        case 'edit':
            route_edit($me);
            break;
        case 'my':
            route_my($me);
            break;
        case 'login':
            route_login($me);
            break;
        case 'register':
            route_register($me);
            break;
        case 'forgot':
            route_forgot($me);
            break;
        case 'reset':
            route_reset($me);
            break;
        case 'logout':
            route_logout($me);
            break;
        case 'account':
            route_account($me);
            break;
        case 'fav':
            route_fav($me);
            break;
        case 'report':
            route_report($me);
            break;
        case 'go':
            route_go($me);
            break;
        case 'sitemap.xml':
            route_sitemap();
            break;
        default:
            if (preg_match('/^[a-z0-9][a-z0-9-]{1,150}$/', $r) === 1) {
                page_listing($r, $me);
            } else {
                page_404($me);
            }
    }
} catch (Throwable $e) {
    error_log('phones: ' . $e->getMessage() . ' @' . $e->getFile() . ':' . $e->getLine());
    mk_headers();
    http_response_code(503);
    echo '<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex"><title>Knowlixa Phones</title><link rel="stylesheet" href="/site.css"><main class="wrap"><h1>Knowlixa Phones is not available right now</h1><p>Please try again in a few minutes.</p></main>';
}
