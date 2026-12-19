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
        . '<script src="/theme.js"></script><link rel="stylesheet" href="/site.css"><link rel="stylesheet" href="/market.css">' . $ld . '</head><body>'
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

require __DIR__ . '/market_forms.php';
