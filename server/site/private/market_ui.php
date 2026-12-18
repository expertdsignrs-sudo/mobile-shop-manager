<?php
declare(strict_types=1);

/* Knowlixa Phones: pages. Needs lib.php, forms.php, market.php. One function per page, called from phones/index.php. */

const MK_SITE = 'https://knowlixa.com';
const MK_NOTICE = 'Always inspect the phone in person, check the IMEI yourself (dial *#06#), check PTA status through PTA\'s official channels, do not send advance payments to people you do not know, and meet in a safe public place. Knowlixa does not inspect phones and does not guarantee the condition, authenticity or PTA status of any listing.';

function mk_shell(string $f): string
{
    $p = __DIR__ . '/' . $f;
    return is_file($p) ? (string) file_get_contents($p) : '';
}

function mk_headers(): void
{
    header('X-Content-Type-Options: nosniff');
    header('Referrer-Policy: strict-origin-when-cross-origin');
    header('X-Frame-Options: DENY');
    header('Cache-Control: no-store');
    header('Pragma: no-cache');
    header('X-LiteSpeed-Cache-Control: no-cache');
    header('CDN-Cache-Control: no-store');
    header('Content-Type: text/html; charset=utf-8');
    header("Content-Security-Policy: default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'");
}

/**
 * @param array{noindex?:bool,image?:string,ld?:array,js?:bool,prev?:string,next?:string,status?:int} $o
 */
function mk_page(string $title, string $desc, string $path, string $body, array $o = [], ?array $seller = null): void
{
    mk_headers();
    http_response_code((int) ($o['status'] ?? 200));
    $url = MK_SITE . $path;
    $img = $o['image'] ?? MK_SITE . '/img/home.webp';
    $robots = !empty($o['noindex']) ? '<meta name="robots" content="noindex, follow">' : '';
    $ld = '';
    foreach ($o['ld'] ?? [] as $j) {
        $ld .= '<script type="application/ld+json">' . str_replace('</', '<\\/', (string) json_encode($j, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES)) . "</script>\n";
    }
    $rel = (!empty($o['prev']) ? '<link rel="prev" href="' . h(MK_SITE . $o['prev']) . '">' : '') . (!empty($o['next']) ? '<link rel="next" href="' . h(MK_SITE . $o['next']) . '">' : '');
    echo '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">'
        . '<title>' . h($title) . '</title><meta name="description" content="' . h($desc) . '"><meta name="theme-color" content="#FBFAF6">' . $robots
        . '<link rel="canonical" href="' . h($url) . '">' . $rel
        . '<meta property="og:type" content="' . (isset($o['image']) ? 'product' : 'website') . '"><meta property="og:site_name" content="Knowlixa"><meta property="og:title" content="' . h($title) . '"><meta property="og:description" content="' . h($desc) . '"><meta property="og:url" content="' . h($url) . '"><meta property="og:image" content="' . h($img) . '">'
        . '<meta name="twitter:card" content="summary_large_image"><meta name="twitter:title" content="' . h($title) . '"><meta name="twitter:description" content="' . h($desc) . '"><meta name="twitter:image" content="' . h($img) . '">'
        . '<link rel="stylesheet" href="/site.css"><link rel="stylesheet" href="/market.css">' . $ld . '</head><body>'
        . mk_shell('shell_header_phones.html') . '<main>'
        . '<div class="mk-sub"><div class="wrap"><a class="mk-sub-brand" href="/phones/">Knowlixa Phones</a><nav aria-label="Phones">'
        . '<a href="/phones/browse/">Browse Phones</a><a href="/phones/sell/">Sell Your Phone</a><a href="/phones/my/">My Listings</a>'
        . ($seller ? '<a href="/phones/account/">' . h(explode(' ', (string) $seller['name'])[0]) . '</a>' : '<a href="/phones/login/">Sign in</a>')
        . '</nav></div></div>' . $body . '</main>' . mk_shell('shell_footer.html')
        . (!empty($o['js']) ? '<script src="/phones/m.js" defer></script>' : '') . '</body></html>';
    exit;
}

function mk_redirect(string $to): void
{
    header('Location: ' . $to);
    http_response_code(303);
    exit;
}

function mk_err(array $errors, string $k): string
{
    return isset($errors[$k]) ? '<p class="ferr" role="alert">' . h($errors[$k]) . '</p>' : '';
}

function mk_opts(array $opts, string $sel): string
{
    $o = '';
    foreach ($opts as $k => $label) {
        $o .= '<option value="' . h((string) $k) . '"' . ((string) $k === $sel ? ' selected' : '') . '>' . h((string) $label) . '</option>';
    }
    return $o;
}

function mk_brand_opts(string $sel, bool $any = false): string
{
    $o = $any ? '<option value="">All brands</option>' : '<option value="">Choose&hellip;</option>';
    foreach (db()->query('SELECT slug, name FROM mk_brands WHERE active = 1 ORDER BY sort, name')->fetchAll() as $b) {
        $o .= '<option value="' . h($b['slug']) . '"' . ($b['slug'] === $sel ? ' selected' : '') . '>' . h($b['name']) . '</option>';
    }
    return $o;
}

/* ---------- cards ---------- */

function mk_card(array $l): string
{
    $img = !empty($l['cover']) ? '<img src="' . h(mk_thumb((string) $l['cover'])) . '" width="480" height="360" loading="lazy" decoding="async" alt="' . h($l['title']) . '">' : '<div class="mk-noimg">No photo</div>';
    $meta = [MK_COND[$l['cond']] ?? '', MK_PTA[$l['pta']] ?? ''];
    return '<article class="mk-card"><a class="mk-thumb" href="/phones/' . h($l['slug']) . '">' . $img . ($l['featured'] ? '<span class="mk-badge">Featured</span>' : '') . '</a>'
        . '<div class="mk-card-body"><h3><a href="/phones/' . h($l['slug']) . '">' . h($l['title']) . '</a></h3>'
        . '<p class="mk-price">' . h(mk_money((int) $l['price'])) . ($l['negotiable'] ? ' <span>negotiable</span>' : '') . '</p>'
        . '<p class="mk-meta"><span>' . h($meta[0]) . '</span><span>' . h($meta[1]) . '</span>' . ($l['ram'] ? '<span>' . h($l['ram']) . ' RAM</span>' : '') . '</p>'
        . '<p class="mk-foot">' . h($l['city']) . ' &middot; ' . h(mk_date((int) $l['approved_at'])) . ' &middot; ' . h(MK_SELLER_TYPE[$l['seller_type'] ?? 'individual'] ?? '') . '</p></div></article>';
}

function mk_cards(array $rows): string
{
    return '<div class="mk-grid">' . implode('', array_map('mk_card', $rows)) . '</div>';
}

function mk_section(string $title, array $rows, string $more): string
{
    if (!$rows) {
        return '';
    }
    return '<section class="mk-sec"><div class="mk-sec-head"><h2>' . h($title) . '</h2><a href="' . h($more) . '">See all &rarr;</a></div>' . mk_cards($rows) . '</section>';
}

function mk_url(array $f, array $over = []): string
{
    $f = array_merge($f, $over);
    $q = [];
    foreach (['q', 'brand', 'model', 'city', 'cond', 'kind', 'pta', 'storage', 'ram', 'seller'] as $k) {
        if (($f[$k] ?? '') !== '') {
            $q[$k] = $f[$k];
        }
    }
    foreach (['min', 'max', 'featured'] as $k) {
        if (!empty($f[$k])) {
            $q[$k] = $f[$k];
        }
    }
    if (($f['sort'] ?? 'new') !== 'new') {
        $q['sort'] = $f['sort'];
    }
    if (!empty($f['page']) && $f['page'] > 1) {
        $q['page'] = $f['page'];
    }
    return '/phones/browse/' . ($q ? '?' . http_build_query($q) : '');
}

/* ---------- home ---------- */

function page_home(?array $seller): void
{
    $base = mk_filters([]);
    [$recent] = mk_search($base, 1, 8);
    [$featured] = mk_search(array_merge($base, ['featured' => 1]), 1, 4);
    [$used] = mk_search(array_merge($base, ['kind' => 'used']), 1, 4);
    [$new] = mk_search(array_merge($base, ['kind' => 'new']), 1, 4);
    [$pta] = mk_search(array_merge($base, ['pta' => 'pta_approved']), 1, 4);
    [$budget] = mk_search(array_merge($base, ['max' => 30000, 'sort' => 'low']), 1, 4);
    [, $total] = mk_search($base, 1, 1);
    $brands = mk_facets('b.slug');
    $cities = mk_facets('l.city');
    $chips = '';
    foreach ($brands as $b) {
        $chips .= '<a class="mk-chip" href="/phones/browse/?brand=' . h($b['v']) . '">' . h($b['label']) . ' <span>' . (int) $b['n'] . '</span></a>';
    }
    $cityChips = '';
    foreach ($cities as $c) {
        $cityChips .= '<a class="mk-chip" href="/phones/browse/?city=' . h(urlencode((string) $c['v'])) . '">' . h($c['v']) . ' <span>' . (int) $c['n'] . '</span></a>';
    }
    $body = '<div class="wrap"><div class="mk-hero"><div class="kicker">Knowlixa Phones</div><h1>Buy &amp; sell mobile phones in Pakistan</h1>'
        . '<p class="sub">Anyone can list a phone: individuals and mobile shops, used, new or refurbished. Browse, compare and contact sellers directly. Free to list.</p>'
        . '<form class="searchbar" role="search" action="/phones/browse/" method="get"><label class="sr" for="mq">Search brand, model or keyword</label><input id="mq" name="q" type="search" placeholder="Search brand, model or keyword, e.g. iPhone 13" autocomplete="off"><button class="btn main" type="submit">Search</button></form>'
        . '<p class="actions"><a class="btn alt" href="/phones/sell/">Sell your phone</a><a class="btn alt" href="/phones/browse/">Browse all phones' . ($total ? ' (' . $total . ')' : '') . '</a></p></div>'
        . ($chips ? '<section class="mk-sec"><h2>Browse by brand</h2><div class="mk-chips">' . $chips . '</div></section>' : '')
        . mk_section('Recently listed', $recent, '/phones/browse/')
        . mk_section('Featured listings', $featured, '/phones/browse/?featured=1')
        . mk_section('Latest used phones', $used, '/phones/browse/?kind=used')
        . mk_section('Brand new phones', $new, '/phones/browse/?kind=new')
        . mk_section('PTA approved phones', $pta, '/phones/browse/?pta=pta_approved')
        . ($cityChips ? '<section class="mk-sec"><h2>Phones by city</h2><div class="mk-chips">' . $cityChips . '</div></section>' : '')
        . mk_section('Budget-friendly phones (up to Rs 30,000)', $budget, '/phones/browse/?max=30000&sort=low');
    if ($total === 0) {
        $body .= '<div class="notice"><strong>No phones are listed yet.</strong> Be the first: it takes a few minutes and is free.</div>';
    }
    $body .= '<div class="cta-band"><h2>Have a phone to sell?</h2><p>List it for free. Listings are checked by our team before they go live, and buyers contact you directly.</p>'
        . '<div class="actions"><a class="btn main" href="/phones/sell/">Sell your phone</a></div></div>'
        . '<p class="fine mk-safe">' . h(MK_NOTICE) . '</p></div>';
    $ld = [['@context' => 'https://schema.org', '@type' => 'CollectionPage', 'name' => 'Knowlixa Phones', 'url' => MK_SITE . '/phones/', 'description' => 'Buy and sell mobile phones in Pakistan.']];
    mk_page('Knowlixa Phones: Buy & Sell Mobile Phones in Pakistan', 'Browse used, new and refurbished mobile phones from individuals and shops across Pakistan, or list your own phone for free.', '/phones/', $body, ['ld' => $ld], $seller);
}

/* ---------- browse ---------- */

function page_browse(?array $seller): void
{
    $f = mk_filters($_GET);
    $page = max(1, min(500, (int) ($_GET['page'] ?? 1)));
    [$rows, $total] = mk_search($f, $page);
    $pages = max(1, (int) ceil($total / MK_PAGE));
    if ($page > $pages) {
        $page = $pages;
        [$rows, $total] = mk_search($f, $page);
    }
    $filtered = array_filter($f, static fn($v, $k) => $k !== 'sort' && $v !== '' && $v !== 0, ARRAY_FILTER_USE_BOTH) || $f['sort'] !== 'new';
    $cities = mk_facets('l.city');
    $storages = mk_facets('l.storage');
    $rams = mk_facets('l.ram');
    $sel = static function (array $facet, string $cur): string {
        $o = '<option value="">Any</option>';
        foreach ($facet as $r) {
            $o .= '<option value="' . h((string) $r['v']) . '"' . (strcasecmp((string) $r['v'], $cur) === 0 ? ' selected' : '') . '>' . h((string) $r['label']) . ' (' . (int) $r['n'] . ')</option>';
        }
        return $o;
    };
    $form = '<form class="mk-filters" method="get" action="/phones/browse/"><div class="mk-fgrid">'
        . '<div class="full"><label for="fq">Search</label><input id="fq" name="q" type="search" value="' . h($f['q']) . '" placeholder="Brand, model or keyword"></div>'
        . '<div><label for="fb">Brand</label><select id="fb" name="brand">' . mk_brand_opts($f['brand'], true) . '</select></div>'
        . '<div><label for="fm">Model</label><input id="fm" name="model" value="' . h($f['model']) . '" placeholder="e.g. 13 Pro"></div>'
        . '<div><label for="fmin">Min price (Rs)</label><input id="fmin" name="min" inputmode="numeric" value="' . ($f['min'] ?: '') . '"></div>'
        . '<div><label for="fmax">Max price (Rs)</label><input id="fmax" name="max" inputmode="numeric" value="' . ($f['max'] ?: '') . '"></div>'
        . '<div><label for="fc">City</label><select id="fc" name="city">' . $sel($cities, $f['city']) . '</select></div>'
        . '<div><label for="fk">Type</label><select id="fk" name="kind"><option value="">Any</option>' . mk_opts(MK_KIND, $f['kind']) . '</select></div>'
        . '<div><label for="fcd">Condition</label><select id="fcd" name="cond"><option value="">Any</option>' . mk_opts(MK_COND, $f['cond']) . '</select></div>'
        . '<div><label for="fp">PTA status</label><select id="fp" name="pta"><option value="">Any</option>' . mk_opts(MK_PTA, $f['pta']) . '</select></div>'
        . '<div><label for="fs">Storage</label><select id="fs" name="storage">' . $sel($storages, $f['storage']) . '</select></div>'
        . '<div><label for="fr">RAM</label><select id="fr" name="ram">' . $sel($rams, $f['ram']) . '</select></div>'
        . '<div><label for="fsl">Seller</label><select id="fsl" name="seller"><option value="">Any</option>' . mk_opts(MK_SELLER_TYPE, $f['seller']) . '</select></div>'
        . '<div><label for="fo">Sort</label><select id="fo" name="sort">' . mk_opts(['new' => 'Newest first', 'low' => 'Price: low to high', 'high' => 'Price: high to low'], $f['sort']) . '</select></div>'
        . '</div><p class="actions"><button class="btn main" type="submit">Show phones</button> <a class="btn alt" href="/phones/browse/">Clear filters</a></p></form>';
    $pg = '';
    if ($pages > 1) {
        $pg = '<nav class="mk-pages" aria-label="Pages">';
        if ($page > 1) {
            $pg .= '<a rel="prev" href="' . h(mk_url($f, ['page' => $page - 1])) . '">&larr; Previous</a>';
        }
        $pg .= '<span>Page ' . $page . ' of ' . $pages . '</span>';
        if ($page < $pages) {
            $pg .= '<a rel="next" href="' . h(mk_url($f, ['page' => $page + 1])) . '">Next &rarr;</a>';
        }
        $pg .= '</nav>';
    }
    $body = '<div class="wrap"><nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / <a href="/phones/">Phones</a> / Browse</nav><div class="mk-head"><h1>Browse phones</h1><p class="sub">' . $total . ' phone' . ($total === 1 ? '' : 's') . ' found</p></div>'
        . '<details class="mk-fwrap"' . ($filtered ? ' open' : '') . '><summary>Search and filters</summary>' . $form . '</details>'
        . ($rows ? mk_cards($rows) . $pg : '<div class="notice"><strong>No phones match.</strong> Try removing a filter, or <a href="/phones/browse/">see all phones</a>.</div>')
        . '<p class="fine mk-safe">' . h(MK_NOTICE) . '</p></div>';
    $o = ['noindex' => (bool) $filtered || $page > 1 && false];
    if ($page > 1) {
        $o['prev'] = $page === 2 ? mk_url($f, ['page' => 1]) : mk_url($f, ['page' => $page - 1]);
    }
    if ($page < $pages) {
        $o['next'] = mk_url($f, ['page' => $page + 1]);
    }
    $canon = $filtered ? '/phones/browse/' : ($page > 1 ? '/phones/browse/?page=' . $page : '/phones/browse/');
    mk_page('Browse Phones for Sale in Pakistan | Knowlixa Phones' . ($page > 1 ? ' (page ' . $page . ')' : ''), 'Search used, new and refurbished phones by brand, model, price, city, condition and PTA status.', $canon, $body, $o, $seller);
}

/* ---------- listing page ---------- */

function mk_ld_listing(array $l, array $imgs, array $seller): array
{
    $cond = ['new' => 'NewCondition'];
    $item = $l['kind'] === 'refurbished' ? 'RefurbishedCondition' : ($l['kind'] === 'new' ? 'NewCondition' : 'UsedCondition');
    return [[
        '@context' => 'https://schema.org', '@type' => 'Product', 'name' => $l['title'], 'description' => mb_substr((string) $l['description'] ?: $l['title'], 0, 300),
        'brand' => ['@type' => 'Brand', 'name' => $l['brand_name']], 'url' => MK_SITE . '/phones/' . $l['slug'],
        'image' => array_map(static fn($i) => MK_SITE . mk_full($i['file']), $imgs),
        'offers' => ['@type' => 'Offer', 'price' => (string) (int) $l['price'], 'priceCurrency' => 'PKR', 'itemCondition' => 'https://schema.org/' . $item,
            'availability' => $l['status'] === 'sold' ? 'https://schema.org/SoldOut' : 'https://schema.org/InStock', 'url' => MK_SITE . '/phones/' . $l['slug'],
            'seller' => ['@type' => $seller['type'] === 'shop' ? 'Organization' : 'Person', 'name' => explode(' ', (string) $seller['name'])[0] . ($seller['type'] === 'shop' ? '' : '')]],
    ], ['@context' => 'https://schema.org', '@type' => 'BreadcrumbList', 'itemListElement' => [
        ['@type' => 'ListItem', 'position' => 1, 'name' => 'Phones', 'item' => MK_SITE . '/phones/'],
        ['@type' => 'ListItem', 'position' => 2, 'name' => $l['brand_name'], 'item' => MK_SITE . '/phones/browse/?brand=' . $l['brand_slug']],
        ['@type' => 'ListItem', 'position' => 3, 'name' => $l['title'], 'item' => MK_SITE . '/phones/' . $l['slug']]]]];
}

function page_listing(string $slug, ?array $me): void
{
    $l = mk_listing_by_slug($slug);
    if ($l === null) {
        page_404($me);
    }
    $owner = $me !== null && (int) $me['id'] === (int) $l['seller_id'];
    $pub = mk_public($l);
    $soldPublic = $l['status'] === 'sold' && ($s0 = seller_by_id((int) $l['seller_id'])) !== null && $s0['status'] === 'active';
    $expired = mk_state($l) === 'expired';
    $preview = $owner && isset($_GET['preview']);
    if (!$pub && !$soldPublic && !$expired && !$preview) {
        page_404($me);
    }
    if ($expired && !$preview && !$owner) {
        // expired listings stay reachable for old links but are not indexed and show no contact options
    }
    $seller = seller_by_id((int) $l['seller_id']) ?? [];
    $imgs = mk_images((int) $l['id']);
    if ($pub && !$owner && stripos((string) ($_SERVER['HTTP_USER_AGENT'] ?? ''), 'bot') === false) {
        mk_stat((int) $l['id'], 'views');
    }
    $gal = '';
    if ($imgs) {
        $gal = '<div class="mk-gallery"><a class="mk-main" id="mk-main" href="' . h(mk_full($imgs[0]['file'])) . '"><img src="' . h(mk_full($imgs[0]['file'])) . '" width="1200" height="900" alt="' . h($l['title']) . ', photo 1"></a><ul class="mk-thumbs">';
        foreach ($imgs as $i => $im) {
            $gal .= '<li><a href="' . h(mk_full($im['file'])) . '" data-full="' . h(mk_full($im['file'])) . '"><img src="' . h(mk_thumb($im['file'])) . '" width="160" height="120" loading="lazy" alt="' . h($l['title']) . ', photo ' . ($i + 1) . '"></a></li>';
        }
        $gal .= '</ul></div>';
    } else {
        $gal = '<div class="mk-gallery"><div class="mk-noimg">No photos</div></div>';
    }
    $spec = [['Brand', $l['brand_name']], ['Model', $l['model']], ['Storage', $l['storage']], ['RAM', $l['ram']], ['Colour', $l['color']], ['Type', MK_KIND[$l['kind']] ?? ''], ['Condition', MK_COND[$l['cond']] ?? ''],
        ['PTA status', MK_PTA[$l['pta']] ?? ''], ['SIM', MK_SIM[$l['sim']] ?? ''], ['Box', $l['box'] ? 'Included' : 'Not included'], ['Accessories', $l['accessories']],
        ['Bought', $l['purchase_date'] !== '' ? date('M Y', (int) strtotime($l['purchase_date'])) : ''], ['Reason for selling', $l['reason']]];
    $rows = '';
    foreach ($spec as [$k, $v]) {
        if ((string) $v !== '') {
            $rows .= '<tr><th scope="row">' . h($k) . '</th><td>' . h((string) $v) . '</td></tr>';
        }
    }
    $banner = '';
    if ($l['status'] === 'sold') {
        $banner = '<div class="notice mk-sold"><strong>This phone has been sold.</strong> <a href="/phones/browse/?brand=' . h($l['brand_slug']) . '">See other ' . h($l['brand_name']) . ' phones</a>.</div>';
    } elseif ($expired) {
        $banner = '<div class="notice mk-sold"><strong>This listing has expired</strong> and may no longer be available. <a href="/phones/browse/?brand=' . h($l['brand_slug']) . '">See other ' . h($l['brand_name']) . ' phones</a>.</div>';
    } elseif ($preview && $l['status'] !== 'approved') {
        $banner = '<div class="notice"><strong>Preview.</strong> Only you can see this. Status: ' . h(mk_state($l)) . '.</div>';
    }
    $contact = '';
    if ($pub) {
        $co = mk_contact_options($seller);
        if ($co['wa']) {
            $contact .= '<a class="btn main" href="/phones/go/?l=' . (int) $l['id'] . '&amp;t=wa" rel="nofollow noopener">WhatsApp seller</a> ';
        }
        if ($co['call']) {
            $contact .= '<a class="btn alt" href="/phones/go/?l=' . (int) $l['id'] . '&amp;t=call" rel="nofollow">Call seller</a>';
        }
        if ($contact === '') {
            $contact = '<p class="muted">This seller has not enabled contact options.</p>';
        }
    }
    $sim = mk_similar($l);
    $fav = '';
    if ($pub) {
        $fav = $me ? '<form method="post" action="/phones/fav/" class="inline"><input type="hidden" name="t" value="' . h(seller_token($me)) . '"><input type="hidden" name="l" value="' . (int) $l['id'] . '"><button class="btn alt" type="submit">Save this phone</button></form>' : '<a class="btn alt" href="/phones/login/?next=' . h(urlencode('/phones/' . $l['slug'])) . '">Sign in to save</a>';
    }
    $body = '<div class="wrap mk-detail"><nav class="crumbs" aria-label="Breadcrumb"><a href="/">Home</a> / <a href="/phones/">Phones</a> / <a href="/phones/browse/?brand=' . h($l['brand_slug']) . '">' . h($l['brand_name']) . '</a> / ' . h($l['title']) . '</nav>' . $banner
        . '<div class="mk-cols"><div>' . $gal . '</div><div class="mk-side"><h1>' . h($l['title']) . '</h1>'
        . '<p class="mk-price big">' . h(mk_money((int) $l['price'])) . ($l['negotiable'] ? ' <span>negotiable</span>' : '') . '</p>'
        . '<p class="mk-meta"><span>' . h(MK_COND[$l['cond']] ?? '') . '</span><span>' . h(MK_PTA[$l['pta']] ?? '') . '</span><span>' . h($l['city'] . ($l['area'] ? ', ' . $l['area'] : '')) . '</span></p>'
        . '<p class="fine">Listed ' . h(mk_date((int) ($l['approved_at'] ?: $l['created_at']))) . '</p>'
        . '<div class="mk-seller"><strong>' . h(explode(' ', (string) $seller['name'])[0] . ($seller['type'] === 'shop' ? ' (' . $seller['name'] . ')' : '')) . '</strong><br><span class="muted">' . h(MK_SELLER_TYPE[$seller['type']] ?? '') . ' seller &middot; ' . h($l['city']) . '</span></div>'
        . '<div class="actions">' . $contact . '</div><div class="actions">' . $fav . ($pub ? ' <a class="btn alt" href="/phones/report/?l=' . (int) $l['id'] . '" rel="nofollow">Report listing</a>' : '') . '</div>'
        . '<div class="mk-warn"><strong>Stay safe</strong><p>' . h(MK_NOTICE) . '</p></div></div></div>'
        . ($l['description'] !== '' ? '<h2>Description</h2><p class="mk-desc">' . nl2br(h($l['description'])) . '</p>' : '')
        . '<h2>Specifications</h2><table class="tbl mk-spec"><tbody>' . $rows . '</tbody></table>'
        . ($sim ? '<section class="mk-sec"><div class="mk-sec-head"><h2>Similar phones</h2></div>' . mk_cards($sim) . '</section>' : '') . '</div>';
    $o = ['js' => true, 'noindex' => !$pub, 'image' => $imgs ? MK_SITE . mk_full($imgs[0]['file']) : MK_SITE . '/img/home.webp'];
    if ($pub) {
        $o['ld'] = mk_ld_listing($l, $imgs, $seller);
    }
    $title = mb_substr($l['title'] . ' for sale in ' . $l['city'] . ' | Knowlixa Phones', 0, 70);
    $desc = mb_substr($l['title'] . ', ' . (MK_COND[$l['cond']] ?? '') . ', ' . (MK_PTA[$l['pta']] ?? '') . ', ' . mk_money((int) $l['price']) . ' in ' . $l['city'] . '. ' . $l['description'], 0, 155);
    mk_page($title, $desc, '/phones/' . $l['slug'], $body, $o, $me);
}

function page_404(?array $me): void
{
    mk_page('Phone not found | Knowlixa Phones', 'This page is not available.', '/phones/', '<div class="wrap"><div class="mk-head"><h1>This phone is not available</h1><p class="sub">It may have been sold, removed or never existed. <a href="/phones/browse/">Browse other phones</a>.</p></div></div>', ['noindex' => true, 'status' => 404], $me);
}

/* ---------- contact (redirect so numbers are not in the page) ---------- */

function route_go(?array $me): void
{
    $l = mk_listing((int) ($_GET['l'] ?? 0));
    $t = (string) ($_GET['t'] ?? '');
    if ($l === null || !mk_public($l) || !in_array($t, ['wa', 'call'], true)) {
        page_404($me);
    }
    if (rate_over('mk-go:' . client_ip(), 40, 3600)) {
        mk_page('Please wait | Knowlixa Phones', 'Too many requests.', '/phones/', '<div class="wrap"><div class="mk-head"><h1>Please try again later</h1><p class="sub">You have opened many contacts in the last hour.</p></div></div>', ['noindex' => true, 'status' => 429], $me);
    }
    rate_add('mk-go:' . client_ip());
    $s = seller_by_id((int) $l['seller_id']) ?? [];
    $co = mk_contact_options($s);
    if (!$co[$t]) {
        page_404($me);
    }
    if ($t === 'wa') {
        mk_stat((int) $l['id'], 'wa');
        header('X-Robots-Tag: noindex');
        $text = 'Hello, I saw your ' . $l['title'] . ' (' . mk_money((int) $l['price']) . ') on Knowlixa Phones: ' . MK_SITE . '/phones/' . $l['slug'];
        header('Location: https://wa.me/' . $s['whatsapp'] . '?text=' . rawurlencode($text));
        http_response_code(302);
        exit;
    }
    mk_stat((int) $l['id'], 'calls');
    $body = '<div class="wrap"><div class="mk-head"><h1>Call the seller</h1><p class="sub">' . h($l['title']) . '</p></div><div class="panel"><p class="mk-bignum"><a href="tel:+' . h($s['phone']) . '">' . h(mk_phone_pretty($s['phone'])) . '</a></p>'
        . '<p class="fine">' . h(MK_NOTICE) . '</p><p><a class="btn alt" href="/phones/' . h($l['slug']) . '">Back to the listing</a></p></div></div>';
    mk_page('Call the seller | Knowlixa Phones', 'Seller phone number.', '/phones/', $body, ['noindex' => true], $me);
}

/* ---------- report ---------- */

function route_report(?array $me): void
{
    $l = mk_listing((int) ($_GET['l'] ?? $_POST['l'] ?? 0));
    if ($l === null || !mk_public($l)) {
        page_404($me);
    }
    $msg = '';
    $err = '';
    $done = false;
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $reason = (string) ($_POST['reason'] ?? '');
        $note = mk_clean((string) ($_POST['note'] ?? ''), 300);
        if (!form_token_ok('mk-report', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif (trim((string) ($_POST['website'] ?? '')) !== '') {
            $done = true; // honeypot: pretend it worked
        } elseif (!isset(MK_REPORT[$reason])) {
            $err = 'Choose a reason.';
        } elseif (rate_over('mk-report:' . client_ip(), 6, 86400)) {
            $err = 'You have sent several reports today. Thank you, please try again tomorrow.';
        } else {
            rate_add('mk-report:' . client_ip());
            $ih = mk_ip_hash();
            $dup = db()->prepare("SELECT COUNT(*) FROM reports WHERE listing_id = ? AND ip_hash = ? AND status = 'open'");
            $dup->execute([$l['id'], $ih]);
            if ((int) $dup->fetchColumn() === 0) {
                db()->prepare('INSERT INTO reports (listing_id, reason, note, ip_hash, created_at) VALUES (?,?,?,?,?)')->execute([$l['id'], $reason, $note, $ih, time()]);
                $n = db()->prepare("SELECT COUNT(DISTINCT ip_hash) FROM reports WHERE listing_id = ? AND status = 'open'");
                $n->execute([$l['id']]);
                if ((int) $n->fetchColumn() >= 3) {
                    db()->prepare("UPDATE listings SET status = 'pending', flag = 'Hidden after 3 reports' WHERE id = ? AND status = 'approved'")->execute([$l['id']]);
                    mk_log((int) $l['id'], 'system', 'hidden', '3 reports');
                }
            }
            $done = true;
        }
    }
    if ($done) {
        $body = '<div class="wrap"><div class="mk-head"><h1>Thank you</h1><p class="sub">We will review your report. <a href="/phones/browse/">Back to the phones</a>.</p></div></div>';
    } else {
        $body = '<div class="wrap"><div class="mk-head"><h1>Report this listing</h1><p class="sub">' . h($l['title']) . '</p></div><div class="panel"><form method="post" action="/phones/report/" novalidate>'
            . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '')
            . '<input type="hidden" name="t" value="' . h(form_token('mk-report')) . '"><input type="hidden" name="l" value="' . (int) $l['id'] . '">'
            . '<label for="rr">What is wrong?</label><select id="rr" name="reason"><option value="">Choose&hellip;</option>' . mk_opts(MK_REPORT, '') . '</select>'
            . '<label for="rn">Details (optional)</label><textarea id="rn" name="note" rows="4" maxlength="300"></textarea>'
            . '<div class="hp" aria-hidden="true"><label>Leave this empty<input name="website" tabindex="-1" autocomplete="off"></label></div>'
            . '<p class="actions"><button class="btn main" type="submit">Send report</button> <a class="btn alt" href="/phones/' . h($l['slug']) . '">Cancel</a></p></form></div></div>';
    }
    mk_page('Report a listing | Knowlixa Phones', 'Report a listing.', '/phones/', $body, ['noindex' => true], $me);
}

/* ---------- accounts ---------- */

function mk_safe_next(string $n): string
{
    return preg_match('~^/phones/[A-Za-z0-9/_?=&%.-]*$~', $n) === 1 && !str_contains($n, '//') ? $n : '/phones/my/';
}

function route_login(?array $me): void
{
    $err = '';
    $next = mk_safe_next((string) ($_GET['next'] ?? $_POST['next'] ?? ''));
    if ($me && ($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
        mk_redirect($next);
    }
    $email = '';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $email = mk_clean((string) ($_POST['email'] ?? ''), 190);
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } else {
            [$s, $err] = seller_login($email, (string) ($_POST['password'] ?? ''));
            if ($s) {
                seller_cookie_set($s);
                mk_redirect((int) $s['must_change'] === 1 ? '/phones/account/' : $next);
            }
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Sign in</h1><p class="sub">To list or manage phones. You can browse without an account.</p></div><div class="panel"><form method="post" action="/phones/login/" novalidate>'
        . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="next" value="' . h($next) . '">'
        . '<label for="le">E-mail</label><input id="le" name="email" type="email" autocomplete="email" value="' . h($email) . '" required>'
        . '<label for="lp">Password</label><input id="lp" name="password" type="password" autocomplete="current-password" required>'
        . '<p class="actions"><button class="btn main" type="submit">Sign in</button></p></form>'
        . '<p class="fine"><a href="/phones/register/">Create an account</a> &middot; <a href="/phones/forgot/">Forgot your password?</a></p></div></div>';
    mk_page('Sign in | Knowlixa Phones', 'Sign in to list and manage your phones.', '/phones/login/', $body, ['noindex' => true, 'status' => $err !== '' ? 200 : 200], $me);
}

function route_register(?array $me): void
{
    $errors = [];
    $v = ['name' => '', 'email' => ''];
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $v = ['name' => mk_clean((string) ($_POST['name'] ?? ''), 80), 'email' => mk_clean((string) ($_POST['email'] ?? ''), 190)];
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (trim((string) ($_POST['website'] ?? '')) !== '') {
            $errors['form'] = 'This sign-up could not be completed.';
        } else {
            [$s, $errors] = seller_register($v['name'], $v['email'], (string) ($_POST['password'] ?? ''));
            if ($s) {
                seller_cookie_set($s);
                mk_redirect(mk_safe_next((string) ($_POST['next'] ?? '')) === '/phones/my/' ? '/phones/sell/' : mk_safe_next((string) $_POST['next']));
            }
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Create a seller account</h1><p class="sub">Free. Individuals and shops are both welcome. Your e-mail is not shown to buyers.</p></div><div class="panel"><form method="post" action="/phones/register/" novalidate>'
        . mk_err($errors, 'form') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="next" value="' . h((string) ($_GET['next'] ?? '')) . '">'
        . '<label for="rn">Your name</label><input id="rn" name="name" autocomplete="name" value="' . h($v['name']) . '" required>' . mk_err($errors, 'name')
        . '<label for="re">E-mail</label><input id="re" name="email" type="email" autocomplete="email" value="' . h($v['email']) . '" required>' . mk_err($errors, 'email')
        . '<label for="rp">Password (at least 8 characters)</label><input id="rp" name="password" type="password" autocomplete="new-password" required>' . mk_err($errors, 'password')
        . '<div class="hp" aria-hidden="true"><label>Leave this empty<input name="website" tabindex="-1" autocomplete="off"></label></div>'
        . '<p class="actions"><button class="btn main" type="submit">Create account</button></p></form>'
        . '<p class="fine">We do not verify e-mail addresses or phone numbers yet. Already registered? <a href="/phones/login/">Sign in</a>.</p></div></div>';
    mk_page('Create a seller account | Knowlixa Phones', 'Create a free seller account to list your phone.', '/phones/register/', $body, ['noindex' => true], $me);
}

function route_forgot(?array $me): void
{
    $sent = false;
    $err = '';
    if (!mk_mail_enabled()) {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>Reset your password</h1></div><div class="notice"><strong>Password reset by e-mail is not switched on yet.</strong> Please message us on WhatsApp from the <a href="/contact.html">contact page</a> and we will set a temporary password for your account.</div></div>';
        mk_page('Reset your password | Knowlixa Phones', 'Reset your password.', '/phones/forgot/', $body, ['noindex' => true], $me);
    }
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $email = normalize_email((string) ($_POST['email'] ?? ''));
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif (rate_over('mk-forgot:' . client_ip(), 5, 3600)) {
            $err = 'Too many requests. Please try again later.';
        } else {
            rate_add('mk-forgot:' . client_ip());
            $q = db()->prepare("SELECT * FROM sellers WHERE email = ? AND status = 'active' AND is_house = 0");
            $q->execute([$email]);
            if (($s = $q->fetch()) !== false) {
                $tok = bin2hex(random_bytes(24));
                db()->prepare('UPDATE sellers SET reset_hash = ?, reset_exp = ? WHERE id = ?')->execute([hash('sha256', $tok), time() + 3600, $s['id']]);
                mk_send_mail($email, 'Reset your Knowlixa Phones password', "Open this link within one hour to choose a new password:\n" . MK_SITE . '/phones/reset/?k=' . $tok . "\n\nIf you did not ask for this, ignore this message.");
            }
            $sent = true; // same answer whether or not the address exists
        }
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Reset your password</h1></div>' . ($sent ? '<div class="notice">If an account exists for that e-mail, a reset link has been sent. It works for one hour.</div>'
        : '<div class="panel"><form method="post" action="/phones/forgot/" novalidate>' . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '">'
        . '<label for="fe">E-mail</label><input id="fe" name="email" type="email" autocomplete="email" required><p class="actions"><button class="btn main" type="submit">Send reset link</button></p></form></div>') . '</div>';
    mk_page('Reset your password | Knowlixa Phones', 'Reset your password.', '/phones/forgot/', $body, ['noindex' => true], $me);
}

function route_reset(?array $me): void
{
    $k = (string) ($_GET['k'] ?? $_POST['k'] ?? '');
    $s = null;
    if (preg_match('/^[0-9a-f]{48}$/', $k) === 1) {
        $q = db()->prepare("SELECT * FROM sellers WHERE reset_hash = ? AND reset_exp > ? AND status = 'active'");
        $q->execute([hash('sha256', $k), time()]);
        $s = $q->fetch() ?: null;
    }
    $err = '';
    if ($s && ($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $pw = (string) ($_POST['password'] ?? '');
        if (!form_token_ok('mk-auth', (string) ($_POST['t'] ?? '')) || !request_is_ours()) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif (($err = password_problem($pw)) === '') {
            seller_set_password((int) $s['id'], $pw);
            $s = seller_by_id((int) $s['id']);
            seller_cookie_set($s);
            mk_redirect('/phones/my/');
        }
    }
    if (!$s) {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>This link has expired</h1><p class="sub"><a href="/phones/forgot/">Ask for a new reset link</a>.</p></div></div>';
    } else {
        $body = '<div class="wrap narrow"><div class="mk-head"><h1>Choose a new password</h1></div><div class="panel"><form method="post" action="/phones/reset/" novalidate>' . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '')
            . '<input type="hidden" name="t" value="' . h(form_token('mk-auth')) . '"><input type="hidden" name="k" value="' . h($k) . '"><label for="np">New password (at least 8 characters)</label><input id="np" name="password" type="password" autocomplete="new-password" required>'
            . '<p class="actions"><button class="btn main" type="submit">Save password</button></p></form></div></div>';
    }
    mk_page('Choose a new password | Knowlixa Phones', 'Choose a new password.', '/phones/reset/', $body, ['noindex' => true], $me);
}

function route_logout(?array $me): void
{
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && $me && seller_post_ok($me)) {
        db()->prepare('UPDATE sellers SET session_ver = session_ver + 1 WHERE id = ?')->execute([$me['id']]);
    }
    seller_cookie_clear();
    mk_redirect('/phones/');
}

function mk_need_login(?array $me, string $next): array
{
    if ($me === null) {
        mk_redirect('/phones/login/?next=' . urlencode($next));
    }
    if ((int) $me['must_change'] === 1 && !str_starts_with($next, '/phones/account/')) {
        mk_redirect('/phones/account/');
    }
    return $me;
}

function route_account(?array $me): void
{
    $me = mk_need_login($me, '/phones/account/');
    $msg = '';
    $errors = [];
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        if (!seller_post_ok($me)) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (($_POST['act'] ?? '') === 'password') {
            $cur = (string) ($_POST['current'] ?? '');
            $new = (string) ($_POST['new'] ?? '');
            if (!password_verify($cur, (string) $me['pass_hash'])) {
                $errors['current'] = 'Your current password is not right.';
            } elseif (($pp = password_problem($new)) !== '') {
                $errors['new'] = $pp;
            } else {
                seller_set_password((int) $me['id'], $new);
                $me = seller_by_id((int) $me['id']) ?? $me;
                seller_cookie_set($me);
                $msg = 'Password changed.';
            }
        } else {
            [$v, $e] = mk_validate(['brand' => 'other', 'model' => 'x', 'pta' => 'unknown', 'sim' => 'unknown', 'cond' => 'good', 'kind' => 'used', 'price' => '1000',
                'sname' => $_POST['sname'] ?? '', 'stype' => $_POST['stype'] ?? '', 'phone' => $_POST['phone'] ?? '', 'whatsapp' => $_POST['whatsapp'] ?? '', 'contact_pref' => $_POST['contact_pref'] ?? '', 'city' => $_POST['city'] ?? '', 'area' => $_POST['area'] ?? ''], true);
            $e = array_intersect_key($e, array_flip(['sname', 'stype', 'phone', 'whatsapp', 'contact_pref', 'city']));
            if ($e) {
                $errors = $e;
            } else {
                db()->prepare('UPDATE sellers SET name=?, type=?, city=?, area=?, phone=?, whatsapp=?, contact_pref=? WHERE id=?')->execute([$v['sname'], $v['stype'], $v['city'], $v['area'], $v['phone'], $v['whatsapp'], $v['contact_pref'], $me['id']]);
                $me = seller_by_id((int) $me['id']) ?? $me;
                $msg = 'Saved.';
            }
        }
    }
    $favs = db()->prepare("SELECT l.*, b.name AS brand_name, s.type AS seller_type, (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover
        FROM favorites f JOIN listings l ON l.id = f.listing_id JOIN mk_brands b ON b.id = l.brand_id JOIN sellers s ON s.id = l.seller_id
        WHERE f.seller_id = ? AND l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) ORDER BY f.created_at DESC LIMIT 24");
    $favs->execute([$me['id'], time()]);
    $t = h(seller_token($me));
    $val = static fn(string $k, string $d = ''): string => h((string) ($_POST[$k] ?? $d));
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>Your account</h1><p class="sub">' . h($me['email']) . '</p></div>'
        . ((int) $me['must_change'] === 1 ? '<div class="notice"><strong>Please choose your own password.</strong> You are using a temporary one.</div>' : '')
        . ($msg ? '<p class="msg-ok" role="status">' . h($msg) . '</p>' : '') . mk_err($errors, 'form')
        . '<div class="panel"><h2>Contact details and preferences</h2><form method="post" action="/phones/account/" novalidate><input type="hidden" name="t" value="' . $t . '">'
        . '<label for="an">Name</label><input id="an" name="sname" value="' . $val('sname', (string) $me['name']) . '">' . mk_err($errors, 'sname')
        . '<label for="at">Seller type</label><select id="at" name="stype">' . mk_opts(MK_SELLER_TYPE, (string) ($_POST['stype'] ?? $me['type'])) . '</select>'
        . '<label for="ac">City</label><input id="ac" name="city" value="' . $val('city', (string) $me['city']) . '">' . mk_err($errors, 'city')
        . '<label for="aa">Area</label><input id="aa" name="area" value="' . $val('area', (string) $me['area']) . '">'
        . '<label for="ap">Phone number (for calls)</label><input id="ap" name="phone" inputmode="tel" value="' . $val('phone', $me['phone'] ? mk_phone_pretty((string) $me['phone']) : '') . '">' . mk_err($errors, 'phone')
        . '<label for="aw">WhatsApp number</label><input id="aw" name="whatsapp" inputmode="tel" value="' . $val('whatsapp', $me['whatsapp'] ? mk_phone_pretty((string) $me['whatsapp']) : '') . '">' . mk_err($errors, 'whatsapp')
        . '<label for="ak">Buyers may contact me by</label><select id="ak" name="contact_pref">' . mk_opts(MK_CONTACT, (string) ($_POST['contact_pref'] ?? $me['contact_pref'])) . '</select>' . mk_err($errors, 'contact_pref')
        . '<p class="fine">Your numbers are never printed on listing pages. Buyers use the WhatsApp or Call buttons, and only the ones you allow here.</p>'
        . '<p class="actions"><button class="btn main" type="submit">Save</button></p></form></div>'
        . '<div class="panel"><h2>Change password</h2><form method="post" action="/phones/account/" novalidate><input type="hidden" name="t" value="' . $t . '"><input type="hidden" name="act" value="password">'
        . '<label for="cp">Current password</label><input id="cp" name="current" type="password" autocomplete="current-password">' . mk_err($errors, 'current')
        . '<label for="npw">New password</label><input id="npw" name="new" type="password" autocomplete="new-password">' . mk_err($errors, 'new')
        . '<p class="actions"><button class="btn alt" type="submit">Change password</button></p></form></div>'
        . '<h2>Saved phones</h2>' . ($favs->rowCount() >= 0 && ($rows = $favs->fetchAll()) ? mk_cards($rows) : '<p class="muted">You have not saved any phones.</p>')
        . '<form method="post" action="/phones/logout/"><input type="hidden" name="t" value="' . $t . '"><p class="actions"><button class="btn alt" type="submit">Sign out</button></p></form></div>';
    mk_page('Your account | Knowlixa Phones', 'Your seller account.', '/phones/account/', $body, ['noindex' => true], $me);
}

function route_fav(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $l = mk_listing((int) ($_POST['l'] ?? 0));
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && seller_post_ok($me) && $l && mk_public($l)) {
        try {
            db()->prepare('INSERT INTO favorites (seller_id, listing_id, created_at) VALUES (?,?,?)')->execute([$me['id'], $l['id'], time()]);
        } catch (PDOException $e) {
            // already saved
        }
        mk_redirect('/phones/' . $l['slug']);
    }
    mk_redirect('/phones/account/');
}

/* ---------- seller: dashboard ---------- */

function mk_state_label(string $s): string
{
    return ['draft' => 'Draft', 'pending' => 'Waiting for review', 'approved' => 'Live', 'rejected' => 'Rejected', 'sold' => 'Sold', 'expired' => 'Expired', 'removed' => 'Removed'][$s] ?? $s;
}

function route_my(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $msg = '';
    $err = '';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $l = mk_listing((int) ($_POST['id'] ?? 0));
        if (!seller_post_ok($me)) {
            $err = 'This page expired. Please reload it and try again.';
        } elseif ($l === null || (int) $l['seller_id'] !== (int) $me['id']) {
            $err = 'That listing was not found.';
        } else {
            $act = (string) ($_POST['act'] ?? '');
            $st = mk_state($l);
            if ($act === 'sold' && in_array($st, ['approved', 'expired'], true)) {
                db()->prepare("UPDATE listings SET status = 'sold', sold_at = ?, updated_at = ? WHERE id = ?")->execute([time(), time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'sold');
                $msg = 'Marked as sold.';
            } elseif ($act === 'renew' && $st === 'expired') {
                db()->prepare("UPDATE listings SET expires_at = ?, renewed = renewed + 1, updated_at = ? WHERE id = ?")->execute([time() + MK_LIVE_DAYS * 86400, time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'renewed');
                $msg = 'Renewed for ' . MK_LIVE_DAYS . ' days.';
            } elseif ($act === 'withdraw' && in_array($st, ['pending', 'approved'], true)) {
                db()->prepare("UPDATE listings SET status = 'draft', updated_at = ? WHERE id = ?")->execute([time(), $l['id']]);
                mk_log((int) $l['id'], 'seller', 'withdrawn');
                $msg = 'Moved back to drafts.';
            } elseif ($act === 'delete') {
                mk_delete_listing((int) $l['id']);
                $msg = 'Deleted.';
            } else {
                $err = 'That action is not available for this listing.';
            }
        }
    }
    $q = db()->prepare('SELECT l.*, b.name AS brand_name, (SELECT file FROM listing_images i WHERE i.listing_id = l.id ORDER BY i.pos, i.id LIMIT 1) AS cover FROM listings l JOIN mk_brands b ON b.id = l.brand_id WHERE l.seller_id = ? ORDER BY l.updated_at DESC');
    $q->execute([$me['id']]);
    $rows = $q->fetchAll();
    $counts = ['all' => count($rows)];
    foreach ($rows as &$r) {
        $r['state'] = mk_state($r);
        $counts[$r['state']] = ($counts[$r['state']] ?? 0) + 1;
    }
    unset($r);
    $filter = (string) ($_GET['s'] ?? 'all');
    if ($filter !== 'all') {
        $rows = array_values(array_filter($rows, static fn($r) => $r['state'] === $filter));
    }
    $tabs = '<nav class="chips" aria-label="Filter">';
    foreach (['all' => 'All', 'approved' => 'Active', 'pending' => 'Pending', 'rejected' => 'Rejected', 'draft' => 'Drafts', 'sold' => 'Sold', 'expired' => 'Expired'] as $k => $label) {
        $tabs .= '<a href="/phones/my/?s=' . $k . '"' . ($filter === $k ? ' aria-current="page"' : '') . '>' . h($label) . ' (' . (int) ($counts[$k] ?? 0) . ')</a>';
    }
    $tabs .= '</nav>';
    $t = h(seller_token($me));
    $list = '';
    foreach ($rows as $r) {
        $tot = mk_totals((int) $r['id']);
        $st = $r['state'];
        $act = '<a class="btn alt sm" href="/phones/edit/?id=' . (int) $r['id'] . '">Edit</a>';
        if ($st === 'approved' || $st === 'sold') {
            $act .= ' <a class="btn alt sm" href="/phones/' . h($r['slug']) . '">View</a>';
        } else {
            $act .= ' <a class="btn alt sm" href="/phones/' . h($r['slug']) . '?preview=1">Preview</a>';
        }
        $post = static fn(string $a, string $label, string $cls = 'alt', string $confirm = ''): string => '<form method="post" action="/phones/my/" class="inline"><input type="hidden" name="t" value="' . $GLOBALS['__t'] . '"><input type="hidden" name="id" value="' . (int) $GLOBALS['__id'] . '"><input type="hidden" name="act" value="' . $a . '"><button class="btn ' . $cls . ' sm" type="submit"' . ($confirm ? ' data-confirm="' . h($confirm) . '"' : '') . '>' . $label . '</button></form>';
        $GLOBALS['__t'] = $t;
        $GLOBALS['__id'] = $r['id'];
        if ($st === 'approved') {
            $act .= ' ' . $post('sold', 'Mark sold') . ' ' . $post('withdraw', 'Unlist');
        } elseif ($st === 'expired') {
            $act .= ' ' . $post('renew', 'Renew', 'main') . ' ' . $post('sold', 'Mark sold');
        } elseif ($st === 'pending') {
            $act .= ' ' . $post('withdraw', 'Withdraw');
        }
        $act .= ' ' . $post('delete', 'Delete', 'alt', 'Delete this listing and its photos for good?');
        $list .= '<article class="mk-row"><div class="mk-row-img">' . (!empty($r['cover']) ? '<img src="' . h(mk_thumb((string) $r['cover'])) . '" width="120" height="90" loading="lazy" alt="">' : '<div class="mk-noimg">No photo</div>') . '</div>'
            . '<div class="mk-row-main"><h3>' . h($r['title']) . '</h3><p><span class="mk-state s-' . h($st) . '">' . h(mk_state_label($st)) . '</span> ' . h(mk_money((int) $r['price'])) . ' &middot; ' . h($r['city']) . '</p>'
            . ($st === 'rejected' && $r['reject_reason'] !== '' ? '<p class="ferr">Rejected: ' . h($r['reject_reason']) . ' Edit the listing and submit it again.</p>' : '')
            . ($st === 'approved' ? '<p class="fine">Live until ' . h(mk_date((int) $r['expires_at'])) . ' &middot; ' . $tot['views'] . ' views &middot; ' . $tot['wa'] . ' WhatsApp taps &middot; ' . $tot['calls'] . ' call taps</p>' : '')
            . ($st === 'expired' ? '<p class="fine">Expired on ' . h(mk_date((int) $r['expires_at'])) . '. Renew it to show it again.</p>' : '')
            . '<div class="mk-row-act">' . $act . '</div></div></article>';
    }
    $body = '<div class="wrap"><div class="mk-head"><h1>My listings</h1><p class="sub"><a class="btn main" href="/phones/sell/">Sell another phone</a> <a class="btn alt" href="/phones/account/">Contact preferences</a></p></div>'
        . ($msg ? '<p class="msg-ok" role="status">' . h($msg) . '</p>' : '') . ($err ? '<p class="ferr" role="alert">' . h($err) . '</p>' : '') . $tabs
        . ($list ?: '<div class="notice">Nothing here yet. <a href="/phones/sell/">List your first phone</a>: it is free.</div>') . '</div>';
    mk_page('My listings | Knowlixa Phones', 'Manage your phone listings.', '/phones/my/', $body, ['noindex' => true, 'js' => true], $me);
}

/* ---------- seller: listing form ---------- */

function mk_form_values(?array $l, array $me): array
{
    $d = ['brand' => '', 'model' => '', 'storage' => '', 'ram' => '', 'color' => '', 'pta' => 'pta_approved', 'sim' => 'dual', 'cond' => 'good', 'kind' => 'used', 'box' => '1', 'accessories' => '',
        'price' => '', 'negotiable' => '1', 'description' => '', 'purchase_date' => '', 'reason' => '', 'city' => (string) $me['city'], 'area' => (string) $me['area'],
        'sname' => (string) $me['name'], 'stype' => (string) $me['type'], 'phone' => $me['phone'] ? mk_phone_pretty((string) $me['phone']) : '', 'whatsapp' => $me['whatsapp'] ? mk_phone_pretty((string) $me['whatsapp']) : '',
        'contact_pref' => (string) $me['contact_pref'], 'category_id' => '1'];
    if ($l) {
        foreach (['model', 'storage', 'ram', 'color', 'pta', 'sim', 'cond', 'kind', 'accessories', 'description', 'purchase_date', 'reason', 'city', 'area'] as $k) {
            $d[$k] = (string) $l[$k];
        }
        $d['brand'] = (string) $l['brand_slug'];
        $d['box'] = $l['box'] ? '1' : '0';
        $d['negotiable'] = $l['negotiable'] ? '1' : '0';
        $d['price'] = (string) $l['price'];
        $d['category_id'] = (string) $l['category_id'];
    }
    return $d;
}

function route_listing_form(?array $me, ?array $existing, bool $edit): void
{
    $path = $edit ? '/phones/edit/?id=' . (int) $existing['id'] : '/phones/sell/';
    $me = mk_need_login($me, $path);
    $errors = [];
    $vals = mk_form_values($existing, $me);
    if (!$edit && isset($_GET['from']) && ($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
        // the shop's own listing form, opened from a sell request in the admin panel
        foreach (['brand', 'model', 'storage', 'price'] as $k) {
            if (isset($_GET[$k])) {
                $vals[$k] = mk_clean((string) $_GET[$k], 80);
            }
        }
    }
    $ajax = ($_SERVER['HTTP_X_REQUESTED_WITH'] ?? '') === 'fetch';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        foreach ($vals as $k => $_) {
            if (isset($_POST[$k])) {
                $vals[$k] = (string) $_POST[$k];
            }
        }
        $vals['box'] = ($_POST['box'] ?? '') === '1' ? '1' : '0';
        $vals['negotiable'] = ($_POST['negotiable'] ?? '') === '1' ? '1' : '0';
        $submit = ($_POST['act'] ?? '') === 'submit';
        if (!seller_post_ok($me)) {
            $errors['form'] = 'This page expired. Please reload it and try again.';
        } elseif (($_POST['act'] ?? '') === '' || !in_array($_POST['act'], ['draft', 'submit'], true)) {
            $errors['form'] = 'Choose Save draft or Submit for approval.';
        } else {
            [$v, $errors] = mk_validate($vals, $submit);
            if ($edit && $existing && in_array(mk_state($existing), ['sold', 'removed'], true)) {
                $errors['form'] = 'This listing can no longer be edited.';
            }
            if (!$errors && !$submit && ($v['brand_id'] === 0 || $v['model'] === '')) {
                $errors['form'] = 'A draft needs at least a brand and a model.';
            }
            if (!$errors) {
                [$lid, $errors] = mk_save_listing($me, $v, $existing, (string) ($_POST['seq'] ?? ''), $submit);
                if (!$errors) {
                    $dest = '/phones/my/?saved=' . ($submit ? 'submitted' : 'draft');
                    if ($ajax) {
                        secure_headers(true);
                        echo json_encode(['ok' => true, 'redirect' => $dest]);
                        exit;
                    }
                    mk_redirect($dest);
                }
            }
        }
        if ($ajax) {
            secure_headers(true);
            http_response_code(422);
            echo json_encode(['ok' => false, 'errors' => $errors]);
            exit;
        }
    }
    $t = h(seller_token($me));
    $v = static fn(string $k): string => h((string) ($vals[$k] ?? ''));
    $imgs = $existing ? mk_images((int) $existing['id']) : [];
    $ex = '';
    foreach ($imgs as $im) {
        $ex .= '<li data-tok="e' . (int) $im['id'] . '"><img src="' . h(mk_thumb($im['file'])) . '" width="120" height="90" alt="Saved photo"></li>';
    }
    $models = db()->query('SELECT DISTINCT name FROM mk_models WHERE active = 1 ORDER BY name LIMIT 400')->fetchAll(PDO::FETCH_COLUMN);
    $dl = '<datalist id="mk-models">' . implode('', array_map(static fn($m) => '<option value="' . h((string) $m) . '">', $models)) . '</datalist>';
    $cats = db()->query('SELECT id, name FROM mk_categories WHERE active = 1 ORDER BY id')->fetchAll();
    $catopts = '';
    foreach ($cats as $c) {
        $catopts .= '<option value="' . (int) $c['id'] . '"' . ((string) $c['id'] === (string) $vals['category_id'] ? ' selected' : '') . '>' . h($c['name']) . '</option>';
    }
    $body = '<div class="wrap narrow"><div class="mk-head"><h1>' . ($edit ? 'Edit your listing' : 'Sell your phone') . '</h1><p class="sub">Free to list. Our team checks every listing before it goes live.</p></div>'
        . ($edit && $existing && $existing['status'] === 'rejected' && $existing['reject_reason'] !== '' ? '<div class="notice"><strong>Rejected:</strong> ' . h($existing['reject_reason']) . ' Fix this and submit again.</div>' : '')
        . ($edit && $existing && $existing['status'] === 'approved' ? '<div class="notice">Changing the details or photos of a live listing sends it back for review. Changing only the price does not.</div>' : '')
        . mk_err($errors, 'form')
        . '<ol class="mk-steps" id="mk-steps" hidden><li>Phone</li><li>Price</li><li>Photos</li><li>You</li><li>Preview</li></ol>'
        . '<form id="mk-form" class="mk-form" method="post" action="' . h($path) . '" enctype="multipart/form-data" novalidate><input type="hidden" name="t" value="' . $t . '"><input type="hidden" name="seq" id="mk-seq" value="">'
        . '<fieldset data-step="1"><legend>1. Phone information</legend>'
        . '<label for="f-brand">Brand</label><select id="f-brand" name="brand" required>' . mk_brand_opts($vals['brand']) . '</select>' . mk_err($errors, 'brand')
        . '<label for="f-model">Model</label><input id="f-model" name="model" list="mk-models" value="' . $v('model') . '" placeholder="e.g. iPhone 13 Pro" maxlength="80" required>' . $dl . mk_err($errors, 'model')
        . '<div class="two"><div><label for="f-storage">Storage</label><input id="f-storage" name="storage" value="' . $v('storage') . '" placeholder="128GB" maxlength="12">' . mk_err($errors, 'storage') . '</div>'
        . '<div><label for="f-ram">RAM</label><input id="f-ram" name="ram" value="' . $v('ram') . '" placeholder="8GB" maxlength="12">' . mk_err($errors, 'ram') . '</div></div>'
        . '<label for="f-color">Colour</label><input id="f-color" name="color" value="' . $v('color') . '" maxlength="30">' . mk_err($errors, 'color')
        . (count($cats) > 1 ? '<label for="f-cat">Device type</label><select id="f-cat" name="category_id">' . $catopts . '</select>' : '<input type="hidden" name="category_id" value="' . h((string) $vals['category_id']) . '">')
        . '<div class="two"><div><label for="f-kind">Type</label><select id="f-kind" name="kind">' . mk_opts(MK_KIND, $vals['kind']) . '</select>' . mk_err($errors, 'kind') . '</div>'
        . '<div><label for="f-cond">Condition</label><select id="f-cond" name="cond">' . mk_opts(MK_COND, $vals['cond']) . '</select>' . mk_err($errors, 'cond') . '</div></div>'
        . '<div class="two"><div><label for="f-pta">PTA status</label><select id="f-pta" name="pta">' . mk_opts(MK_PTA, $vals['pta']) . '</select>' . mk_err($errors, 'pta') . '</div>'
        . '<div><label for="f-sim">SIM status</label><select id="f-sim" name="sim">' . mk_opts(MK_SIM, $vals['sim']) . '</select>' . mk_err($errors, 'sim') . '</div></div>'
        . '<label class="check"><input type="checkbox" name="box" value="1"' . ($vals['box'] === '1' ? ' checked' : '') . '> The box is included</label>'
        . '<label for="f-acc">Accessories included</label><input id="f-acc" name="accessories" value="' . $v('accessories') . '" maxlength="150" placeholder="Charger, cable, case">' . mk_err($errors, 'accessories') . '</fieldset>'
        . '<fieldset data-step="2"><legend>2. Price and description</legend>'
        . '<label for="f-price">Asking price (PKR)</label><input id="f-price" name="price" inputmode="numeric" value="' . $v('price') . '" required>' . mk_err($errors, 'price')
        . '<label class="check"><input type="checkbox" name="negotiable" value="1"' . ($vals['negotiable'] === '1' ? ' checked' : '') . '> Price is negotiable</label>'
        . '<label for="f-desc">Description</label><textarea id="f-desc" name="description" rows="6" maxlength="1500" placeholder="How the phone works, battery health, any marks or repairs. No phone numbers or links.">' . $v('description') . '</textarea>' . mk_err($errors, 'description')
        . '<div class="two"><div><label for="f-pd">Purchase date (optional)</label><input id="f-pd" name="purchase_date" type="date" value="' . $v('purchase_date') . '" max="' . date('Y-m-d') . '">' . mk_err($errors, 'purchase_date') . '</div>'
        . '<div><label for="f-reason">Reason for selling (optional)</label><input id="f-reason" name="reason" value="' . $v('reason') . '" maxlength="200">' . mk_err($errors, 'reason') . '</div></div></fieldset>'
        . '<fieldset data-step="3"><legend>3. Photos</legend><p class="fine">Upload real photos of this phone, at least ' . MK_MIN_PHOTOS . ' and up to ' . MK_MAX_PHOTOS . ': front, back, sides, screen condition, and the box and accessories. Stock photos are not allowed. The first photo is the cover. JPEG, PNG or WebP, up to 10 MB each; we resize them.</p>'
        . '<ul class="mk-photos" id="mk-photos">' . $ex . '</ul><p><label class="btn alt" for="f-photos">Choose photos</label><input id="f-photos" class="mk-file" type="file" name="photos[]" accept="image/jpeg,image/png,image/webp" multiple></p>' . mk_err($errors, 'photos') . '</fieldset>'
        . '<fieldset data-step="4"><legend>4. About you</legend><p class="fine">Your phone numbers are never printed on the listing. Buyers use the buttons you allow.</p>'
        . '<label for="f-sname">Your name</label><input id="f-sname" name="sname" value="' . $v('sname') . '" maxlength="80">' . mk_err($errors, 'sname')
        . '<div class="two"><div><label for="f-stype">Seller type</label><select id="f-stype" name="stype">' . mk_opts(MK_SELLER_TYPE, $vals['stype']) . '</select>' . mk_err($errors, 'stype') . '</div>'
        . '<div><label for="f-pref">Buyers may contact me by</label><select id="f-pref" name="contact_pref">' . mk_opts(MK_CONTACT, $vals['contact_pref']) . '</select>' . mk_err($errors, 'contact_pref') . '</div></div>'
        . '<div class="two"><div><label for="f-city">City</label><input id="f-city" name="city" value="' . $v('city') . '" maxlength="40">' . mk_err($errors, 'city') . '</div>'
        . '<div><label for="f-area">Area</label><input id="f-area" name="area" value="' . $v('area') . '" maxlength="60"></div></div>'
        . '<div class="two"><div><label for="f-phone">Phone number (calls)</label><input id="f-phone" name="phone" inputmode="tel" value="' . $v('phone') . '" placeholder="0300 1234567">' . mk_err($errors, 'phone') . '</div>'
        . '<div><label for="f-wa">WhatsApp number</label><input id="f-wa" name="whatsapp" inputmode="tel" value="' . $v('whatsapp') . '" placeholder="0300 1234567">' . mk_err($errors, 'whatsapp') . '</div></div></fieldset>'
        . '<fieldset data-step="5" class="mk-preview-step"><legend>5. Preview and publish</legend><div id="mk-preview" class="mk-preview" aria-live="polite"><p class="fine">Save a draft to see your listing exactly as buyers will see it, then submit it for approval.</p></div>'
        . '<p class="fine">After you submit, our team reviews the listing. It goes live only when approved. You can edit or delete it any time.</p></fieldset>'
        . '<div class="mk-nav"><button type="button" class="btn alt" id="mk-back" hidden>Back</button><button type="button" class="btn main" id="mk-next" hidden>Next</button>'
        . '<span class="mk-final"><button class="btn alt" type="submit" name="act" value="draft">Save draft</button> <button class="btn main" type="submit" name="act" value="submit">Submit for approval</button></span></div></form>'
        . '<p class="fine">' . h(MK_NOTICE) . '</p></div>';
    mk_page(($edit ? 'Edit listing' : 'Sell your phone') . ' | Knowlixa Phones', 'List your phone for sale on Knowlixa Phones.', $edit ? '/phones/edit/' : '/phones/sell/', $body, ['noindex' => true, 'js' => true], $me);
}

function route_edit(?array $me): void
{
    $me = mk_need_login($me, '/phones/my/');
    $l = mk_listing((int) ($_GET['id'] ?? $_POST['id'] ?? 0));
    if ($l === null || (int) $l['seller_id'] !== (int) $me['id']) {
        page_404($me);
    }
    $_GET['id'] = (string) $l['id'];
    route_listing_form($me, $l, true);
}

/* ---------- sitemap ---------- */

function route_sitemap(): void
{
    header('Content-Type: application/xml; charset=utf-8');
    header('Cache-Control: public, max-age=3600');
    $q = db()->prepare("SELECT l.slug, l.updated_at FROM listings l JOIN sellers s ON s.id = l.seller_id WHERE l.status = 'approved' AND (l.expires_at IS NULL OR l.expires_at > ?) AND s.status = 'active' ORDER BY l.approved_at DESC LIMIT 5000");
    $q->execute([time()]);
    echo '<?xml version="1.0" encoding="UTF-8"?>' . "\n" . '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">' . "\n";
    echo '<url><loc>' . MK_SITE . '/phones/</loc><changefreq>daily</changefreq></url>' . "\n" . '<url><loc>' . MK_SITE . '/phones/browse/</loc><changefreq>daily</changefreq></url>' . "\n";
    foreach ($q->fetchAll() as $r) {
        echo '<url><loc>' . h(MK_SITE . '/phones/' . $r['slug']) . '</loc><lastmod>' . date('Y-m-d', (int) $r['updated_at']) . '</lastmod></url>' . "\n";
    }
    echo '</urlset>';
    exit;
}
