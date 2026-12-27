<?php
// Knowlixa market-scanner refresh (PHP port of futures-ai/kxfutures snapshot.py, features.py, scanners.py, indicators.py).
// Market facts only: no entries, stops, targets, direction, score or buy/sell labels. Public OKX data, no API key.
// Usage: php refresh.php <output scanner.json> [log file]
// Env FX_FIXTURE=<file.json> replaces HTTP with recorded responses (used by tests). FX_NOW_MS fixes the clock (tests).
declare(strict_types=1);

const NOTICE = "Market information only. This page does not tell you to buy or sell anything and is not financial advice. Crypto futures are risky and you can lose more than you deposit.";
const MIN_QUOTE_VOLUME = 5000000;
const TF_MS = ['15m' => 900000, '1h' => 3600000, '4h' => 14400000];
const BAR = ['15m' => '15m', '1h' => '1H', '4h' => '4H'];
const MIN_COINS_TO_PUBLISH = 30;

class DataError extends Exception {}

// ---------------- HTTP ----------------
$FIXTURE = null;
function http_json(string $path, array $params): array {
    global $FIXTURE;
    ksort($params);
    if ($FIXTURE !== null) {
        $key = $path . '?' . http_build_query($params);
        if (!isset($FIXTURE[$key])) throw new DataError("fixture missing $key");
        return $FIXTURE[$key]["data"];
    }
    $url = 'https://www.okx.com' . $path . ($params ? '?' . http_build_query($params) : '');
    $err = '';
    for ($a = 0; $a < 4; $a++) {
        usleep(120000);
        $ch = curl_init($url);
        curl_setopt_array($ch, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 15, CURLOPT_CONNECTTIMEOUT => 8, CURLOPT_USERAGENT => 'knowlixa-scanner/1.0']);
        $body = curl_exec($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $cerr = curl_error($ch);
        curl_close($ch);
        if ($body === false) { $err = $cerr; usleep(500000 * ($a + 1)); continue; }
        if ($code === 429) { $err = 'rate limited'; usleep((int)(1500000 * ($a + 1))); continue; }
        $j = json_decode($body, true);
        if ($code >= 400 || !is_array($j)) { $err = "http $code"; usleep(500000 * ($a + 1)); continue; }
        if (($j['code'] ?? '') !== '0') {
            if (($j['code'] ?? '') === '50011') { $err = 'rate limited'; usleep((int)(1500000 * ($a + 1))); continue; }
            throw new DataError("OKX $path code " . ($j['code'] ?? '?'));
        }
        return $j['data'];
    }
    throw new DataError("OKX $path failed: $err");
}

function to_symbol(string $id): string { return str_replace(['-SWAP', '-'], '', $id); }

// ---------------- candles ----------------
function parse_candles(array $rows): array {
    $seen = []; $recs = [];
    foreach ($rows as $r) {
        if (count($r) < 9 || $r[8] !== '1') continue;
        $ts = (int)$r[0];
        if (isset($seen[$ts])) continue;
        $seen[$ts] = true;
        $recs[] = [$ts, (float)$r[1], (float)$r[2], (float)$r[3], (float)$r[4], (float)$r[6], (float)$r[7]];
    }
    usort($recs, fn($a, $b) => $a[0] <=> $b[0]);
    $c = ['ts' => [], 'o' => [], 'h' => [], 'l' => [], 'c' => [], 'v' => []];
    foreach ($recs as $x) { $c['ts'][] = $x[0]; $c['o'][] = $x[1]; $c['h'][] = $x[2]; $c['l'][] = $x[3]; $c['c'][] = $x[4]; $c['v'][] = $x[5]; }
    return $c;
}

function validate_candles(array $c, string $tf, int $now, int $min_bars): void {
    $step = TF_MS[$tf]; $n = count($c['ts']);
    if ($n < $min_bars) throw new DataError("$n bars, need $min_bars");
    foreach (['o', 'h', 'l', 'c', 'v'] as $k) foreach ($c[$k] as $x) if (!is_finite($x)) throw new DataError("non-finite $k");
    for ($i = 1; $i < $n; $i++) {
        $d = $c['ts'][$i] - $c['ts'][$i - 1];
        if ($d <= 0) throw new DataError('timestamps not ascending');
        if ($d !== $step) throw new DataError('gap in candles');
    }
    for ($i = 0; $i < $n; $i++) {
        $o = $c['o'][$i]; $h = $c['h'][$i]; $l = $c['l'][$i]; $cl = $c['c'][$i];
        if ($l <= 0 || $h < $l || $h < max($o, $cl) || $l > min($o, $cl) || $c['v'][$i] < 0) throw new DataError('impossible OHLCV values');
    }
    if ($now - ($c['ts'][$n - 1] + $step) > 3.0 * $step) throw new DataError('stale');
}

// ---------------- indicators (last value only, same maths as indicators.py) ----------------
function ema_last(array $x, int $n): float {
    $len = count($x); if ($len < $n) return NAN;
    $k = 2.0 / ($n + 1); $o = array_sum(array_slice($x, 0, $n)) / $n;
    for ($i = $n; $i < $len; $i++) $o = $x[$i] * $k + $o * (1 - $k);
    return $o;
}
function ema_series(array $x, int $n): array {
    $len = count($x); $out = array_fill(0, $len, NAN);
    if ($n < 1 || $len < $n) return $out;
    $k = 2.0 / ($n + 1); $out[$n - 1] = array_sum(array_slice($x, 0, $n)) / $n;
    for ($i = $n; $i < $len; $i++) $out[$i] = $x[$i] * $k + $out[$i - 1] * (1 - $k);
    return $out;
}
function macd_hist_last(array $c): float {   // MACD(12,26,9) histogram, last value
    $f = ema_series($c, 12); $s = ema_series($c, 26); $line = [];
    foreach ($f as $i => $v) $line[] = $v - $s[$i];
    $first = null; foreach ($line as $i => $v) if (!is_nan($v)) { $first = $i; break; }
    if ($first === null || count($line) - $first < 9) return NAN;
    $sig = ema_series(array_slice($line, $first), 9);
    return $line[count($line) - 1] - $sig[count($sig) - 1];
}
function rma(array $x, int $n): array {   // returns array with NAN for warm-up
    $len = count($x); $out = array_fill(0, $len, NAN);
    if ($len < $n) return $out;
    $out[$n - 1] = array_sum(array_slice($x, 0, $n)) / $n;
    for ($i = $n; $i < $len; $i++) $out[$i] = ($out[$i - 1] * ($n - 1) + $x[$i]) / $n;
    return $out;
}
function rsi_last(array $c, int $n = 14): float {
    if (count($c) <= $n) return NAN;
    $g = []; $l = [];
    for ($i = 1; $i < count($c); $i++) { $d = $c[$i] - $c[$i - 1]; $g[] = $d > 0 ? $d : 0.0; $l[] = $d < 0 ? -$d : 0.0; }
    $ag = rma($g, $n); $al = rma($l, $n); $j = count($g) - 1;
    if ($al[$j] == 0) return $ag[$j] == 0 ? 50.0 : 100.0;
    return 100.0 - 100.0 / (1.0 + fdiv($ag[$j], $al[$j]));
}
function true_range(array $h, array $l, array $c): array {
    $tr = [];
    for ($i = 0; $i < count($c); $i++) $tr[] = $i === 0 ? $h[0] - $l[0] : max($h[$i] - $l[$i], abs($h[$i] - $c[$i - 1]), abs($l[$i] - $c[$i - 1]));
    return $tr;
}
function atr_last(array $h, array $l, array $c, int $n = 14): float { $r = rma(true_range($h, $l, $c), $n); return $r[count($r) - 1]; }
function adx_last(array $h, array $l, array $c, int $n = 14): float {
    $size = count($c); if ($size < 2 * $n) return NAN;
    $pdm = []; $mdm = [];
    for ($i = 1; $i < $size; $i++) {
        $up = $h[$i] - $h[$i - 1]; $dn = $l[$i - 1] - $l[$i];
        $pdm[] = ($up > $dn && $up > 0) ? $up : 0.0; $mdm[] = ($dn > $up && $dn > 0) ? $dn : 0.0;
    }
    $tr = array_slice(true_range($h, $l, $c), 1);
    $a = rma($tr, $n); $p = rma($pdm, $n); $m = rma($mdm, $n);
    $dx = [];
    foreach ($a as $i => $av) {
        $pdi = 100.0 * fdiv($p[$i], $av); $mdi = 100.0 * fdiv($m[$i], $av);
        $dx[] = is_nan($pdi) || is_nan($mdi) ? NAN : (($pdi + $mdi) == 0 ? 0.0 : 100.0 * fdiv(abs($pdi - $mdi), $pdi + $mdi));
    }
    $first = null; foreach ($dx as $i => $v) if (!is_nan($v)) { $first = $i; break; }
    if ($first === null) return NAN;
    $valid = 0; foreach ($dx as $v) if (!is_nan($v)) $valid++;
    if ($valid < $n) return NAN;
    $r = rma(array_slice($dx, $first), $n);
    return $r[count($r) - 1];
}
function rvol_last(array $v, int $n = 20): float {
    $len = count($v); if ($len <= $n) return NAN;
    $base = array_sum(array_slice($v, $len - 1 - $n, $n)) / $n;
    return $base > 0 ? $v[$len - 1] / $base : NAN;
}
function market_structure(array $h, array $l, array $c, int $left = 3, int $right = 3): array {
    $n = count($c); $byH = []; $byL = [];
    for ($i = $left; $i < $n - $right; $i++) {
        $wh = array_slice($h, $i - $left, $left + $right + 1); $wl = array_slice($l, $i - $left, $left + $right + 1);
        if ($h[$i] == max($wh) && count(array_filter($wh, fn($x) => $x == $h[$i])) == 1) $byH[$i + $right][] = $h[$i];
        if ($l[$i] == min($wl) && count(array_filter($wl, fn($x) => $x == $l[$i])) == 1) $byL[$i + $right][] = $l[$i];
    }
    $trend = 'RANGE'; $events = []; $sh = $sl = null; $shb = $slb = false;
    for ($i = 0; $i < $n; $i++) {
        foreach ($byH[$i] ?? [] as $p) { $sh = $p; $shb = false; }
        foreach ($byL[$i] ?? [] as $p) { $sl = $p; $slb = false; }
        if ($sh !== null && !$shb && $c[$i] > $sh) { $events[] = [$i, $trend === 'DOWN' ? 'CHOCH_UP' : 'BOS_UP', $sh]; $trend = 'UP'; $shb = true; }
        elseif ($sl !== null && !$slb && $c[$i] < $sl) { $events[] = [$i, $trend === 'UP' ? 'CHOCH_DOWN' : 'BOS_DOWN', $sl]; $trend = 'DOWN'; $slb = true; }
    }
    return [$trend, $events];
}

function features(array $c): array {
    $n = count($c['c']); [$trend, $events] = market_structure($c['h'], $c['l'], $c['c']);
    $ev = $events ? [$n - 1 - end($events)[0], end($events)[1], end($events)[2]] : null;
    $atr = atr_last($c['h'], $c['l'], $c['c']);
    return ['close' => $c['c'][$n - 1], 'ema20' => ema_last($c['c'], 20), 'ema50' => ema_last($c['c'], 50), 'rsi' => rsi_last($c['c']),
        'adx' => adx_last($c['h'], $c['l'], $c['c']), 'atr' => $atr, 'rvol' => rvol_last($c['v']), 'macd_hist' => macd_hist_last($c['c']), 'structure' => strtolower($trend),
        'last_event' => $ev, 'n' => $n, 'high' => $c['h'], 'low' => $c['l'], 'closes' => $c['c']];
}
function trend_of(array $f): string {
    if ($f['close'] > $f['ema50'] && $f['ema20'] > $f['ema50']) return 'up';
    if ($f['close'] < $f['ema50'] && $f['ema20'] < $f['ema50']) return 'down';
    return 'mixed';
}

// ---------------- scanners (same thresholds as scanners.py) ----------------
function fmt_g(float $x): string {   // Python's format(x, 'g')
    if ($x == 0) return '0';
    $e = (int)floor(log10(abs($x)));
    $r = (float)sprintf('%.5e', $x); $e = (int)floor(log10(abs($r)));
    if ($e < -4 || $e >= 6) {
        $m = rtrim(rtrim(sprintf('%.5f', $r / pow(10, $e)), '0'), '.');
        return $m . 'e' . ($e < 0 ? '-' : '+') . str_pad((string)abs($e), 2, '0', STR_PAD_LEFT);
    }
    $s = sprintf('%.' . max(0, 5 - $e) . 'f', $r);
    return str_contains($s, '.') ? rtrim(rtrim($s, '0'), '.') : $s;
}
function scan_symbol(string $sym, array $f, array $t): array {
    $hits = [];
    $day = $t['open24h'] ? ($t['last'] / $t['open24h'] - 1) * 100 : NAN;
    $cl = $f['closes']; $n = count($cl);
    $hr = ($n <= 4 || $cl[$n - 5] <= 0) ? NAN : ($cl[$n - 1] / $cl[$n - 5] - 1) * 100;
    $rv = $f['rvol'];
    $d = sprintf('%+.1f%% 24h, %+.1f%% 1h, rvol %.1fx', $day, $hr, $rv);
    if ($day >= 8.0 || ($hr >= 3.0 && $rv >= 2.0)) $hits[] = ['PUMP', $d];
    if ($day <= -8.0 || ($hr <= -3.0 && $rv >= 2.0)) $hits[] = ['DUMP', $d];
    $ph = $pl = NAN;
    if ($f['n'] > 21) { $ph = max(array_slice($f['high'], $f['n'] - 21, 20)); $pl = min(array_slice($f['low'], $f['n'] - 21, 20)); }
    if ($f['close'] > $ph && $rv >= 1.5) $hits[] = ['BREAKOUT', sprintf('closed above 20-bar high %s, rvol %.1fx', fmt_g($ph), $rv)];
    if ($f['close'] < $pl && $rv >= 1.5) $hits[] = ['BREAKDOWN', sprintf('closed below 20-bar low %s, rvol %.1fx', fmt_g($pl), $rv)];
    $ev = $f['last_event'];
    if ($ev && $ev[0] <= 5) {
        if ($f['rsi'] <= 35 && $ev[1] === 'CHOCH_UP') $hits[] = ['REVERSAL', sprintf('bullish change of character, RSI %.0f', $f['rsi'])];
        if ($f['rsi'] >= 65 && $ev[1] === 'CHOCH_DOWN') $hits[] = ['REVERSAL', sprintf('bearish change of character, RSI %.0f', $f['rsi'])];
    }
    if ($rv >= 3.0) $hits[] = ['VOLUME', sprintf('relative volume %.1fx', $rv)];
    $names = array_column($hits, 0);
    if (!in_array($sym, ['BTCUSDT', 'ETHUSDT'], true) && array_intersect($names, ['PUMP', 'VOLUME', 'BREAKOUT'])) $hits[] = ['ALTCOIN', 'non-major with momentum and volume'];
    return $hits;
}

// ---------------- snapshot ----------------
function pick_symbols(array $tickers, int $top_n, int $movers): array {
    $liquid = array_filter($tickers, fn($t) => $t['vol'] >= MIN_QUOTE_VOLUME);
    $byVol = array_keys($liquid);
    usort($byVol, fn($a, $b) => $liquid[$b]['vol'] <=> $liquid[$a]['vol']);
    $byVol = array_slice($byVol, 0, $top_n);
    $byMove = array_keys($liquid);
    $mv = fn($s) => $liquid[$s]['open24h'] ? abs($liquid[$s]['last'] / $liquid[$s]['open24h'] - 1) : 0;
    usort($byMove, fn($a, $b) => $mv($b) <=> $mv($a));
    $out = $byVol;
    foreach ($byMove as $s) { if (count($out) >= $top_n + $movers) break; if (!in_array($s, $out, true)) $out[] = $s; }
    return $out;
}

function pct_change(array $c, int $bars): ?float {
    $n = count($c);
    return ($n > $bars && $c[$n - 1 - $bars] > 0) ? round(($c[$n - 1] / $c[$n - 1 - $bars] - 1) * 100, 2) : null;
}
$KX_CANDLES = [];   // symbol => tf => candle arrays (written next to scanner.json for the charts)

function build(int $now, int $top_n = 60): array {
    global $KX_CANDLES;
    $KX_CANDLES = [];
    $tickers = [];
    foreach (http_json('/api/v5/market/tickers', ['instType' => 'SWAP']) as $r) {
        if (!str_ends_with($r['instId'], '-USDT-SWAP')) continue;
        if (!is_numeric($r['last'] ?? null) || !is_numeric($r['open24h'] ?? null) || !is_numeric($r['volCcy24h'] ?? null)) continue;
        $last = (float)$r['last'];
        $tickers[to_symbol($r['instId'])] = ['id' => $r['instId'], 'last' => $last, 'open24h' => (float)$r['open24h'], 'vol' => (float)$r['volCcy24h'] * $last];
    }
    $rows = []; $skipped = 0;
    foreach (pick_symbols($tickers, $top_n, 15) as $sym) {
        $t = $tickers[$sym];
        try {
            $f = [];
            foreach (['15m', '1h', '4h'] as $tf) {
                $c = parse_candles(http_json('/api/v5/market/candles', ['bar' => BAR[$tf], 'instId' => $t['id'], 'limit' => '300']));
                validate_candles($c, $tf, $now, 210);
                $f[$tf] = features($c);
                $KX_CANDLES[$sym][$tf] = $c;
            }
            $book = http_json('/api/v5/market/books', ['instId' => $t['id'], 'sz' => '5']);
            $ask = (float)$book[0]['asks'][0][0]; $bid = (float)$book[0]['bids'][0][0];
            $spread = ($ask - $bid) / $bid * 100;
            $fd = http_json('/api/v5/public/funding-rate', ['instId' => $t['id']]);
            $funding = isset($fd[0]['fundingRate']) && is_numeric($fd[0]['fundingRate']) ? (float)$fd[0]['fundingRate'] : null;
        } catch (DataError | TypeError | ValueError | Error $e) { $skipped++; continue; }
        $hits = scan_symbol($sym, $f['15m'], $t);
        $rows[] = ['symbol' => $sym, 'price' => $t['last'],
            'change24h' => $t['open24h'] ? round(($t['last'] / $t['open24h'] - 1) * 100, 2) : null,
            'volume24h' => (int)round($t['vol']), 'rvol' => round($f['15m']['rvol'], 2),
            'rsi' => round($f['1h']['rsi'], 1), 'adx' => round($f['1h']['adx'], 1),
            'atr_pct' => round($f['1h']['atr'] / $f['1h']['close'] * 100, 2),
            'trend_1h' => trend_of($f['1h']), 'trend_4h' => trend_of($f['4h']), 'structure_1h' => $f['1h']['structure'],
            'funding_pct' => $funding !== null ? round($funding * 100, 4) : null, 'spread_pct' => round($spread, 4),
            'flags' => array_column($hits, 0), 'flag_notes' => (object)array_column($hits, 1, 0),
            'chg_1h' => pct_change($f['15m']['closes'], 4), 'chg_4h' => pct_change($f['1h']['closes'], 4), 'chg_7d' => pct_change($f['4h']['closes'], 42),
            'trend_15m' => trend_of($f['15m']), 'macd_1h' => is_nan($f['1h']['macd_hist']) ? null : ($f['1h']['macd_hist'] > 0 ? 'bullish' : 'bearish'),
            'macd_hist_pct' => is_nan($f['1h']['macd_hist']) ? null : round($f['1h']['macd_hist'] / $f['1h']['close'] * 100, 4)];
    }
    $tr = array_column($rows, 'trend_4h'); $cnt = array_count_values($tr);
    return ['generated_at' => $now, 'exchange' => 'okx', 'coins' => count($rows), 'skipped' => $skipped, 'notice' => NOTICE,
        'market' => ['up_4h' => $cnt['up'] ?? 0, 'down_4h' => $cnt['down'] ?? 0, 'mixed_4h' => $cnt['mixed'] ?? 0,
            'advancers_24h' => count(array_filter($rows, fn($r) => ($r['change24h'] ?? 0) > 0)),
            'decliners_24h' => count(array_filter($rows, fn($r) => ($r['change24h'] ?? 0) < 0))],
        'rows' => $rows];
}

function write_candles(string $dir, int $now): int {
    global $KX_CANDLES;
    if (!is_dir($dir) && !mkdir($dir, 0755, true)) throw new DataError('cannot create candle folder');
    $n = 0;
    foreach ($KX_CANDLES as $sym => $tfs) foreach ($tfs as $tf => $c) {
        $rows = [];
        foreach ($c['ts'] as $i => $t) $rows[] = [$t, $c['o'][$i], $c['h'][$i], $c['l'][$i], $c['c'][$i], round($c['v'][$i], 4)];
        $json = json_encode(['symbol' => $sym, 'tf' => $tf, 'generated_at' => $now, 'candles' => $rows], JSON_PRESERVE_ZERO_FRACTION | JSON_THROW_ON_ERROR);
        $f = "$dir/$sym-$tf.json";
        if (file_put_contents("$f.tmp", $json) === false || !rename("$f.tmp", $f)) throw new DataError("cannot write $f");
        $n++;
    }
    return $n;
}

// ---------------- main ----------------
function logline(?string $file, string $msg): void {
    if (!$file) return;
    if (is_file($file) && filesize($file) > 200000) file_put_contents($file, '');
    file_put_contents($file, gmdate('Y-m-d H:i:s') . 'Z ' . $msg . "\n", FILE_APPEND);
}
if (PHP_SAPI === 'cli' && realpath($_SERVER['SCRIPT_FILENAME'] ?? '') === __FILE__) {
    $out = $argv[1] ?? 'scanner.json'; $log = $argv[2] ?? null;
    if (getenv('FX_FIXTURE')) $FIXTURE = json_decode(file_get_contents(getenv('FX_FIXTURE')), true);
    $lock = fopen(sys_get_temp_dir() . '/kx_scanner.lock', 'c');
    if (!$lock || !flock($lock, LOCK_EX | LOCK_NB)) { logline($log, 'SKIP another refresh is still running'); exit(0); }
    $fixed = getenv('FX_NOW_MS');
    $state_file = $log ? $log . '.state' : null;
    $state = ($state_file && is_file($state_file)) ? (json_decode((string)file_get_contents($state_file), true) ?: []) : [];
    $attempts = getenv('FX_FIXTURE') ? 1 : 3;           // up to 3 tries per run; the cron job runs again 10 minutes later
    $last_err = '';
    for ($try = 1; $try <= $attempts; $try++) {
        $now = $fixed ? (int)$fixed : (int)round(microtime(true) * 1000);
        try {
            $p = build($now);
            if ($p['coins'] < MIN_COINS_TO_PUBLISH) throw new DataError("only {$p['coins']} coins usable (need " . MIN_COINS_TO_PUBLISH . "); old file kept");
            $json = json_encode($p, JSON_UNESCAPED_SLASHES | JSON_PRETTY_PRINT | JSON_THROW_ON_ERROR | JSON_PRESERVE_ZERO_FRACTION);
            if (json_decode($json) === null) throw new DataError('invalid json');
            $nc = write_candles(dirname($out) . '/candles', $now);   // charts first, so scanner.json never points at missing data
            $tmp = $out . '.tmp';
            if (file_put_contents($tmp, $json) === false || !rename($tmp, $out)) throw new DataError('could not write output; old file kept');
            logline($log, "OK try=$try candle_files=$nc coins={$p['coins']} skipped={$p['skipped']} generated_at={$p['generated_at']}");
            if ($state_file) file_put_contents($state_file, json_encode(['last_success_ms' => $now, 'consecutive_failures' => 0]));
            exit(0);
        } catch (Throwable $e) {
            $last_err = substr($e->getMessage(), 0, 200);
            logline($log, "FAIL try=$try/$attempts $last_err");
            if ($try < $attempts) sleep(45);
        }
    }
    $n = (int)($state['consecutive_failures'] ?? 0) + 1;
    if ($state_file) file_put_contents($state_file, json_encode(['last_success_ms' => $state['last_success_ms'] ?? null, 'consecutive_failures' => $n, 'last_error' => $last_err, 'last_failure_ms' => (int)round(microtime(true) * 1000)]));
    logline($log, "ALERT run failed; consecutive failed runs: $n. Old data kept; the page shows its stale-data warning once data is 25+ minutes old.");
    exit(1);
}
