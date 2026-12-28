"""Futures AI market intelligence page. Output: knowlixa-site/futures-ai/ (index.html, fx.css, fx.js, fx-ind.js, fx-chart.js, vendor/).
Run: python3 tools/site/futures_ai.py
Market facts only. No buy/sell signals (research status: V0, V1, V2 failed validation)."""
import pathlib, shutil, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import page, ROOT

OUT = ROOT / "knowlixa-site/futures-ai"
SRC = pathlib.Path(__file__).parent / "futures"
LW = SRC / "vendor"

INFO_NOTE = ('<p class="fx-note"><strong>Information only.</strong> This page does not tell you to buy or sell anything and is not financial advice. '
             'Crypto futures are risky and you can lose more than you deposit. We tested our own trade-signal ideas on real history and they did not beat trading costs, so we do not show signals.</p>')
RESEARCH = ('<p class="fx-note"><strong>Research status.</strong> Our experimental trading strategies were tested on free OKX data, including a final test on data they had never seen. '
            'They did not produce reliable results, so this page shows market information only. It does not give buy or sell signals, and nothing here is financial advice.</p>')

def lst(i, cls="fx-list"):
    return '<ul class="%s" id="%s"></ul>' % (cls, i)

BODY = """
<div class="fxp" id="fx-top">
<section class="fx-hero"><div class="wrap">
 <div class="fx-hero-grid">
  <div>
   <span class="fx-pill">Live market data from OKX</span>
   <p class="fx-kick">Knowlixa Futures AI</p>
   <h1>Crypto futures <em>market intelligence</em></h1>
   <p class="fx-lead">See what is moving across the biggest USDT perpetual markets: strength against Bitcoin, momentum, unusual volume and volatility, with real charts for every coin. Market information, not trading advice.</p>
   <div class="fx-cta"><a class="fx-btn gold" href="#fx-heatmap">Explore the market</a><a class="fx-btn" href="#fx-scanner">Open the scanner</a></div>
  </div>
  <div class="fx-live-card" aria-label="Bitcoin and market mood">
   <div class="fx-btc"><div><small>Bitcoin (BTC-USDT perpetual)</small><span class="fx-btc-price" id="fx-btc-price">-</span></div><span class="fx-btc-chg" id="fx-btc-chg"></span></div>
   <svg id="fx-spark" class="fx-spark" viewBox="0 0 600 170" preserveAspectRatio="none" role="img" aria-label="Bitcoin hourly price, last 4 days"></svg>
   <p class="fx-cap" id="fx-spark-cap">Loading chart...</p>
   <div class="fx-mood"><div class="fx-gauge" aria-hidden="true"><i id="fx-gauge-needle"></i></div><div><div class="fx-mood-label" id="fx-mood-label">-</div><small id="fx-mood-note">Based on the 4h and 1h trend of every coin tracked.</small></div></div>
  </div>
 </div>
 <div id="fx-status" class="fx-status" role="status">Loading market data...</div>
 <div class="fx-notes">__INFO____RESEARCH__</div>
</div></section>

<div class="fx-ticker" aria-label="Market ticker, largest markets by 24h volume"><div class="fx-ticker-track" id="fx-ticker-track"></div></div>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Market at a glance</h2><p class="fx-sub2">Counts from the latest snapshot of every coin tracked.</p>
 <div class="fx-stats">
  <div class="fx-stat"><b id="fx-s-coins">0</b><span>Coins tracked</span></div>
  <div class="fx-stat"><b class="up" id="fx-s-up">0</b><span>Up in 24h</span></div>
  <div class="fx-stat"><b class="down" id="fx-s-down">0</b><span>Down in 24h</span></div>
  <div class="fx-stat"><b id="fx-s-flag">0</b><span>Flagged by a scanner</span></div>
  <div class="fx-stat"><b id="fx-s-vol">0</b><span>Unusual volume (2x or more)</span></div>
  <div class="fx-stat"><b id="fx-s-hi">0</b><span>High volatility</span></div>
 </div>
 <div class="fx-card" style="margin-top:14px"><h3>Bullish, neutral and bearish<small>Share of coins by trend on each timeframe. Trend = price and the 20 and 50 period averages lined up.</small></h3><div id="fx-dist"></div></div>
</div></section>

<section class="fx-sec fx-reveal" id="fx-heatmap"><div class="wrap">
 <h2>Market heatmap</h2><p class="fx-sub2">Every tile is a coin. Bigger tile = more 24h volume. Tap a tile to open its charts.</p>
 <div class="fx-chips" role="group" aria-label="Heatmap colour metric">
  <button type="button" class="fx-chip" data-metric="change24h" aria-pressed="true">24h change</button>
  <button type="button" class="fx-chip" data-metric="chg_4h" aria-pressed="false">4h change</button>
  <button type="button" class="fx-chip" data-metric="chg_1h" aria-pressed="false">1h change</button>
  <button type="button" class="fx-chip" data-metric="rs24" aria-pressed="false">Strength vs BTC (24h)</button>
 </div>
 <div class="fx-heat" id="fx-heat" role="group" aria-label="Market heatmap"></div>
 <p class="fx-heat-note" id="fx-heat-scale"></p>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Top movers</h2><p class="fx-sub2">Biggest 24h moves among the coins tracked.</p>
 <div class="fx-grid2">
  <div class="fx-card"><h3>Top gainers</h3>__GAINERS__</div>
  <div class="fx-card"><h3>Top losers</h3>__LOSERS__</div>
 </div>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Strength against Bitcoin</h2><p class="fx-sub2">Relative strength compares each coin's move with Bitcoin over 4h, 24h and 7 days. A coin can fall and still be strong if Bitcoin falls more. This is a ranking of what happened, not a forecast.</p>
 <div class="fx-grid2">
  <div class="fx-card"><h3>Strongest altcoins<small>Best 24h performance against BTC</small></h3>__STRONG__</div>
  <div class="fx-card"><h3>Weakest altcoins<small>Worst 24h performance against BTC</small></h3>__WEAK__</div>
 </div>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Momentum</h2><p class="fx-sub2">Score from 0 to 100: where each coin ranks among all coins on 1h, 4h and 24h change, RSI and MACD histogram. High means recent momentum is strong. It says nothing about what comes next.</p>
 <div class="fx-grid2">
  <div class="fx-card"><h3>Strongest momentum</h3>__MT__</div>
  <div class="fx-card"><h3>Weakest momentum</h3>__MB__</div>
 </div>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Volume and volatility</h2><p class="fx-sub2">Unusual volume compares the latest 15 minutes with the average of the 20 before. Volatility is the hourly average true range as a share of price.</p>
 <div class="fx-grid2">
  <div class="fx-card"><h3>Unusual volume<small>Relative volume, latest 15 minutes</small></h3>__UNUSUAL__</div>
  <div class="fx-card"><h3>Volatility classes<small>Calm under 0.5%, Normal under 1.2%, High under 2.5%, Extreme above</small></h3><div class="fx-vcs" id="fx-volat"></div>__VOLATL__</div>
 </div>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>Your watchlist</h2><p class="fx-sub2">Star coins in the scanner to follow them here. The list is saved only in this browser and never sent to us.</p>
 <div class="fx-card">
  <p id="fx-watch-empty" class="fx-none">No coins yet. Tap the star next to a coin below.</p>
  <div class="fx-wcs" id="fx-watch-cards"></div>
  <div class="fx-tools"><button type="button" class="fx-btn" id="fx-notify" aria-pressed="false">Turn on alerts for my watchlist</button></div>
  <p class="fx-tool-note" id="fx-notify-note">Alerts are optional and ask your permission. They work only while this page is open in your browser, and only report new scanner flags on your starred coins. They are not buy or sell alerts.</p>
 </div>
</div></section>

<section class="fx-sec fx-reveal" id="fx-scanner"><div class="wrap">
 <h2>Scanner</h2><p class="fx-sub2">Search, filter and sort every coin. Tap a coin for candlestick charts with EMA, RSI, MACD, ADX and strength against BTC.</p>
 <div class="fx-controls">
  <label>Search <input id="fx-search" type="search" placeholder="BTC, SOL..." autocomplete="off"></label>
  <label>Show <select id="fx-filter"><option value="all">All coins</option><option value="watch">My watchlist</option><option value="flagged">Flagged by a scanner</option><option value="bull">Bullish 4h trend</option><option value="bear">Bearish 4h trend</option><option value="neutral">Neutral 4h trend</option><option value="vol_hi">High volatility</option><option value="PUMP">Pumping</option><option value="DUMP">Dumping</option><option value="BREAKOUT">Breaking out</option><option value="BREAKDOWN">Breaking down</option><option value="REVERSAL">Possible reversal</option><option value="VOLUME">Volume surge</option><option value="ALTCOIN">Altcoin movers</option></select></label>
  <label>Sort by <select id="fx-sort"><option value="volume24h">24h volume</option><option value="change24h">24h change (high first)</option><option value="change24h-asc">24h change (low first)</option><option value="chg_4h">4h change</option><option value="rs24">Strength vs BTC (24h)</option><option value="rsScore">BTC strength rank score</option><option value="momScore">Momentum score</option><option value="rvol">Relative volume</option><option value="atr_pct">Volatility</option><option value="adx">Trend strength (ADX)</option><option value="rsi">RSI</option><option value="funding_pct">Funding rate</option></select></label>
  <button type="button" class="fx-btn" id="fx-csv">Export CSV</button>
 </div>
 <div class="fx-meta"><span id="fx-count"></span><span>Scroll sideways on small screens</span></div>
 <div class="fx-tablewrap"><table class="fx-table"><thead><tr><th scope="col">Coin</th><th scope="col">Price</th><th scope="col">24h</th><th scope="col">4h</th><th scope="col">vs BTC</th><th scope="col">RSI</th><th scope="col">ADX</th><th scope="col">Vol x</th><th scope="col">Volatility</th><th scope="col">Trend 15m/1h/4h</th><th scope="col">MACD 1h</th><th scope="col">Funding</th><th scope="col">Flags</th></tr></thead><tbody id="fx-rows"></tbody></table></div>
 <p id="fx-empty" class="fx-empty" hidden>No coins match this filter right now.</p>
 <div class="fx-tools"><button type="button" class="fx-btn" id="fx-live" aria-pressed="false">Live prices (optional)</button></div>
 <p class="fx-tool-note" id="fx-live-note">Optional. Connects your browser straight to the OKX public price feed so prices tick between refreshes. Indicators and flags still update with each snapshot.</p>
</div></section>

<section class="fx-sec fx-reveal"><div class="wrap">
 <h2>How to read this page</h2>
 <div class="fx-how">
  <div class="fx-card"><h3>Where the data comes from</h3><p>OKX public market data, no account needed. A free scheduled job on our own hosting refreshes it about every 10 minutes. The time of the last successful update is shown at the top. If a refresh fails, the page shows a red warning and never presents old data as current.</p></div>
  <div class="fx-card"><h3>What the numbers mean</h3><ul><li><strong>RSI</strong> over 70 or under 30 means a stretched move, not a reversal.</li><li><strong>ADX</strong> over 25 means a strong trend in either direction.</li><li><strong>MACD</strong> compares two moving averages of price.</li><li><strong>Strength vs BTC</strong> is the coin's move minus Bitcoin's.</li><li><strong>Funding</strong> is paid between longs and shorts. High positive means many traders are long.</li></ul></div>
  <div class="fx-card"><h3>What this page is not</h3><p>It is not a signal service. Rankings and scores describe the past few hours and days using public data and fixed formulas. They do not predict price. Charts are drawn from real OKX candles; indicators are calculated in your browser.</p></div>
 </div>
 <p class="fx-fine">Prices can change within seconds, so figures may already be out of date. Charts by <a href="https://www.tradingview.com/" rel="noopener" target="_blank">TradingView Lightweight Charts</a> (Apache-2.0 licence, self-hosted, see <a href="/futures-ai/vendor/LICENSE">licence</a>).</p>
</div></section>
</div>

<div class="fxp fx-panel" id="fx-panel" role="dialog" aria-modal="true" aria-labelledby="fxp-title" hidden>
 <div class="fx-sheet">
  <div class="fx-sheet-h"><div><h2 id="fxp-title">-</h2><div class="fxp-px"><span id="fxp-price">-</span><span id="fxp-chg"></span></div></div>
   <div style="display:flex;gap:8px"><button type="button" class="fx-star" id="fxp-star" aria-label="Add to watchlist">&#9734;</button><button type="button" class="fx-x" id="fxp-close" aria-label="Close">&times;</button></div></div>
  <div class="fx-tfs" role="group" aria-label="Timeframe"><button type="button" class="fx-chip" data-tf="15m" aria-pressed="false">15m</button><button type="button" class="fx-chip" data-tf="1h" aria-pressed="true">1h</button><button type="button" class="fx-chip" data-tf="4h" aria-pressed="false">4h</button></div>
  <div class="fx-wrapc loading" id="fxp-wrap">
   <div class="fx-sub-h"><b>Price, EMA 20 and EMA 50, volume</b><span id="fxp-ind-ema"></span></div><div class="fx-ch" id="fxp-main"></div>
   <div class="fx-sub-h"><b>RSI (14)</b><span id="fxp-ind-rsi"></span></div><div class="fx-ch s" id="fxp-rsi"></div>
   <div class="fx-sub-h"><b>MACD (12, 26, 9)</b><span id="fxp-ind-macd"></span></div><div class="fx-ch m" id="fxp-macd"></div>
   <div class="fx-sub-h"><b>ADX (14) with +DI and -DI</b><span id="fxp-ind-adx"></span></div><div class="fx-ch m" id="fxp-adx"></div>
   <div id="fxp-rs-wrap"><div class="fx-sub-h"><b>Strength vs BTC (ratio, start = 100)</b><span id="fxp-rs-note"></span></div><div class="fx-ch m" id="fxp-rs"></div></div>
  </div>
  <p class="fx-err" id="fxp-err" hidden>Candle data for this coin could not be loaded. Nothing is shown rather than guessing.</p>
  <p class="fx-cap" id="fxp-asof"></p>
  <div class="fx-facts" id="fxp-facts"></div>
  <h3 style="font-size:1rem">Scanner flags</h3><ul class="fx-flaglist" id="fxp-flags"></ul>
  <p class="fx-fine">Information only. Not financial advice.</p>
 </div>
</div>
"""

def body():
    b = BODY
    reps = {"__INFO__": INFO_NOTE, "__RESEARCH__": RESEARCH,
            "__GAINERS__": lst("fx-gainers"), "__LOSERS__": lst("fx-losers"), "__STRONG__": lst("fx-strong"), "__WEAK__": lst("fx-weak"),
            "__MT__": lst("fx-mom-top"), "__MB__": lst("fx-mom-bot"), "__UNUSUAL__": lst("fx-unusual"), "__VOLATL__": lst("fx-volat-list")}
    for k, v in reps.items():
        b = b.replace(k, v)
    return b

def build():
    OUT.mkdir(parents=True, exist_ok=True)
    for old in ("scanner.css", "scanner.js"):
        p = OUT / old
        if p.exists(): p.unlink()
    for f in ("fx.css", "fx.js", "fx-ind.js", "fx-chart.js"):
        shutil.copyfile(SRC / f, OUT / f)
    (OUT / "vendor").mkdir(exist_ok=True)
    for f in LW.iterdir():
        shutil.copyfile(f, OUT / "vendor" / f.name)
    desc = "Crypto futures market intelligence: heatmap, strength against Bitcoin, momentum, volume and volatility with real candlestick charts. Information only, no trade signals."
    html = page("Futures AI: Crypto Futures Market Intelligence | Knowlixa", desc, "https://knowlixa.com/futures-ai/", body(),
                extra_head='<link rel="stylesheet" href="/futures-ai/fx.css">\n<meta name="robots" content="noindex">\n',
                extra_scripts='<script src="/futures-ai/fx.js" defer></script>\n')
    (OUT / "index.html").write_text(html)

if __name__ == "__main__":
    build()
    print("wrote", OUT)
