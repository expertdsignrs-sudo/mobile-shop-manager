<?php
// Stands in for phones/.htaccess when the tests run on PHP's built-in server.
$root = dirname(__DIR__) . '/site';
$path = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH);
if (preg_match('#^/phones/([A-Za-z0-9.-]+)/?$#', $path, $m) && !is_file($root . $path) && !is_dir($root . $path)) {
    $_GET['r'] = $m[1];
    chdir($root . '/phones');
    require $root . '/phones/index.php';
    return true;
}
return false;
