"""Futures market scanner page. Output: knowlixa-site/futures-ai/ (index.html, scanner.css, scanner.js).
Run: python3 tools/site/futures_ai.py   (not linked from the nav or sitemap until the owner approves going live)"""
import pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import page, ROOT

OUT = ROOT / "knowlixa-site/futures-ai"

BODY = """
<div class="wrap fx">
 <p class="kicker">Market scanner</p>
 <h1>Crypto Futures Market Scanner</h1>
 <p class="lead">What is moving on the biggest USDT perpetual futures markets right now: price change, volume, trend, momentum and funding. The data refreshes about every 10 minutes. The time of the last successful update is shown below.</p>
 <p class="fx-note"><strong>Information only.</strong> This page does not tell you to buy or sell anything and is not financial advice. Crypto futures are risky and you can lose more than you deposit. We tested our own trade-signal ideas on real history and they did not beat trading costs, so we do not show signals.</p>
 <p class="fx-note"><strong>Research status.</strong> Our experimental trading strategies were tested on free OKX data, including a final test on data they had never seen. They did not produce reliable results, so this page shows market information only. It does not give buy or sell signals, and nothing here is financial advice.</p>
 <div id="fx-status" class="fx-status" role="status">Loading market data...</div>
 <section id="fx-summary" class="fx-cards" hidden aria-label="Market summary"></section>
 <section class="fx-controls" aria-label="Filters">
  <label>Show <select id="fx-filter"><option value="all">All coins</option><option value="flagged">Flagged by a scanner</option><option value="PUMP">Pumping</option><option value="DUMP">Dumping</option><option value="BREAKOUT">Breaking out</option><option value="BREAKDOWN">Breaking down</option><option value="REVERSAL">Possible reversal</option><option value="VOLUME">Volume surge</option><option value="ALTCOIN">Altcoin movers</option></select></label>
  <label>Sort by <select id="fx-sort"><option value="volume24h">24h volume</option><option value="change24h">24h change (high first)</option><option value="change24h-asc">24h change (low first)</option><option value="rvol">Relative volume</option><option value="adx">Trend strength (ADX)</option><option value="rsi">RSI</option><option value="funding_pct">Funding rate</option></select></label>
  <label>Search <input id="fx-search" type="search" placeholder="BTC, SOL..." autocomplete="off"></label>
 </section>
 <div class="fx-tablewrap"><table class="fx-table" id="fx-table" aria-live="polite">
  <thead><tr><th>Coin</th><th>Price</th><th>24h</th><th>24h volume</th><th>Rel. volume</th><th>Trend 1h</th><th>Trend 4h</th><th>RSI</th><th>ADX</th><th>Funding</th><th>Flags</th></tr></thead>
  <tbody></tbody></table></div>
 <p id="fx-empty" class="fx-empty" hidden>No coins match this filter right now.</p>
 <section class="fx-explain">
  <h2>How to read this page</h2>
  <ul>
   <li><strong>Relative volume</strong> compares the latest 15 minutes with the average of the 20 before. 3x means three times the usual trading.</li>
   <li><strong>Trend 1h / 4h</strong> is up when price and the 20 and 50 period averages are lined up above, down when lined up below, mixed otherwise.</li>
   <li><strong>RSI</strong> above 70 or below 30 means a move has been stretched. It does not say the move will reverse.</li>
   <li><strong>ADX</strong> above 25 means the trend is strong, in either direction.</li>
   <li><strong>Funding</strong> is paid between longs and shorts every few hours. A high positive number means many traders are long.</li>
   <li><strong>Flags</strong> mark unusual activity, such as a 24h move of 8% or more, a close above the last 20-candle high, or a volume surge. A flag is something to look at, not a reason to trade.</li>
  </ul>
  <p>Data comes from OKX public market data. Prices can change within seconds, so numbers here may already be out of date. Nothing on this page is advice.</p>
 </section>
</div>
"""

CSS = """
.fx{padding-top:32px;padding-bottom:56px}.fx .kicker{color:var(--gold,#b8923a);font-weight:700;letter-spacing:.08em;text-transform:uppercase;font-size:.8rem;margin:0}
.fx-note{border-left:4px solid var(--gold,#b8923a);background:rgba(184,146,58,.1);padding:12px 14px;border-radius:6px;margin:16px 0}
.fx section{padding:0;min-height:0}.fx-status{margin:12px 0;font-size:.95rem;opacity:.85}
.fx-cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin:16px 0}
.fx-card{border:1px solid rgba(128,128,128,.3);border-radius:10px;padding:12px}.fx-card b{display:block;font-size:1.4rem}.fx-card span{font-size:.82rem;opacity:.8}
.fx-controls{display:flex;flex-wrap:wrap;gap:12px;margin:16px 0}.fx-controls label{display:flex;flex-direction:column;font-size:.85rem;gap:4px}
.fx-controls select,.fx-controls input{min-height:40px;padding:6px 8px;border-radius:8px;border:1px solid rgba(128,128,128,.5);background:transparent;color:inherit;font:inherit}
.fx-tablewrap{overflow-x:auto;border:1px solid rgba(128,128,128,.3);border-radius:10px}
.fx-table{border-collapse:collapse;width:100%;min-width:860px;font-size:.9rem}.fx-table th,.fx-table td{padding:9px 10px;text-align:right;white-space:nowrap;border-bottom:1px solid rgba(128,128,128,.2)}
.fx-table th:first-child,.fx-table td:first-child,.fx-table th:last-child,.fx-table td:last-child{text-align:left}
.fx-table th{position:sticky;top:0;background:var(--bg,#fff);font-size:.78rem;text-transform:uppercase;letter-spacing:.04em}
.fx-up{color:#12805c}.fx-down{color:#c0392b}.fx-mixed{opacity:.7}
.fx-flag{display:inline-block;margin:0 4px 2px 0;padding:1px 7px;border-radius:999px;border:1px solid var(--gold,#b8923a);font-size:.72rem}
.fx-stale{color:#c0392b;font-weight:600}.fx-empty{padding:16px;opacity:.8}.fx-explain{margin-top:32px;max-width:760px}.fx-explain li{margin:8px 0}
@media (prefers-color-scheme:dark){.fx-table th{background:#09111F}.fx-up{color:#4cd6a0}.fx-down{color:#ff8b7e}}
:root[data-theme=dark] .fx-table th{background:#09111F}:root[data-theme=dark] .fx-up{color:#4cd6a0}:root[data-theme=dark] .fx-down{color:#ff8b7e}
:root[data-theme=light] .fx-table th{background:#fff}:root[data-theme=light] .fx-up{color:#12805c}:root[data-theme=light] .fx-down{color:#c0392b}
"""

JS = r"""(function(){
// Market facts only. /futures-ai/scanner.json is refreshed about every 10 minutes by a free Hostinger cron job; the GitHub copy is a fallback.
var DATA_URL = (window.FX_DATA_URL) || '/futures-ai/scanner.json';
var FALLBACK_URL = 'https://raw.githubusercontent.com/expertdsignrs-sudo/mobile-shop-manager/scanner-data/scanner.json';
function getData(){return fetch(DATA_URL+'?_='+Date.now(),{cache:'no-store'}).then(function(r){if(!r.ok)throw 0;return r.json()}).catch(function(){return fetch(FALLBACK_URL+'?_='+Date.now(),{cache:'no-store'}).then(function(r){if(!r.ok)throw 0;return r.json()})})}
var rows = [], payload = null;
var $ = function(id){return document.getElementById(id)};
var esc = function(s){var d=document.createElement('div');d.textContent=String(s);return d.innerHTML};
function money(v){if(v>=1e9)return '$'+(v/1e9).toFixed(2)+'B';if(v>=1e6)return '$'+(v/1e6).toFixed(1)+'M';return '$'+Math.round(v/1e3)+'K'}
function price(v){return v>=100?v.toFixed(2):v>=1?v.toFixed(3):v>=0.01?v.toFixed(5):v.toPrecision(3)}
function pct(v){return v==null?'-':(v>0?'+':'')+v.toFixed(2)+'%'}
function tr(t){return '<span class="fx-'+t+'">'+(t==='up'?'Up':t==='down'?'Down':'Mixed')+'</span>'}
function label(n){return {PUMP:'Pump',DUMP:'Dump',BREAKOUT:'Breakout',BREAKDOWN:'Breakdown',REVERSAL:'Reversal',VOLUME:'Volume',ALTCOIN:'Altcoin'}[n]||n}
function render(){
  var f=$('fx-filter').value, q=$('fx-search').value.trim().toUpperCase(), s=$('fx-sort').value;
  var list=rows.filter(function(r){
    if(q && r.symbol.indexOf(q)<0) return false;
    if(f==='all') return true; if(f==='flagged') return r.flags.length>0; return r.flags.indexOf(f)>=0;});
  var key=s.replace('-asc',''), dir=s.indexOf('-asc')>0?1:-1;
  list.sort(function(a,b){var x=a[key],y=b[key];if(x==null)x=-1e18;if(y==null)y=-1e18;return (x-y)*dir});
  $('fx-table').querySelector('tbody').innerHTML=list.map(function(r){
    var fl=r.flags.map(function(n){return '<span class="fx-flag" title="'+esc(r.flag_notes[n]||'')+'">'+label(n)+'</span>'}).join('');
    return '<tr><td><strong>'+esc(r.symbol.replace('USDT',''))+'</strong><small>/USDT</small></td><td>'+price(r.price)+'</td><td class="'+(r.change24h>0?'fx-up':r.change24h<0?'fx-down':'')+'">'+pct(r.change24h)+'</td><td>'+money(r.volume24h)+'</td><td>'+r.rvol.toFixed(1)+'x</td><td>'+tr(r.trend_1h)+'</td><td>'+tr(r.trend_4h)+'</td><td>'+r.rsi.toFixed(0)+'</td><td>'+r.adx.toFixed(0)+'</td><td>'+(r.funding_pct==null?'-':r.funding_pct.toFixed(4)+'%')+'</td><td>'+fl+'</td></tr>'}).join('');
  $('fx-empty').hidden=list.length>0;
}
function summary(p){
  var m=p.market, el=$('fx-summary'), flagged=rows.filter(function(r){return r.flags.length}).length;
  el.innerHTML=[['Coins tracked',p.coins],['Up on 24h',m.advancers_24h],['Down on 24h',m.decliners_24h],['4h trend up',m.up_4h],['4h trend down',m.down_4h],['Flagged now',flagged]].map(function(c){return '<div class="fx-card"><b>'+c[1]+'</b><span>'+c[0]+'</span></div>'}).join('');
  el.hidden=false;
}
function load(){
  getData().then(function(p){
    payload=p; rows=p.rows||[];
    var age=Math.round((Date.now()-p.generated_at)/60000), st=$('fx-status'), stale=!(age>=-5&&age<=25);
    if(!rows.length){st.textContent='The scanner has no data right now. Please try again in a few minutes.';st.className='fx-stale';return}
    var when=new Date(p.generated_at).toLocaleString(undefined,{day:'numeric',month:'short',year:'numeric',hour:'2-digit',minute:'2-digit',timeZoneName:'short'});
    var ago=age<1?'just now':age<120?age+' minute'+(age===1?'':'s')+' ago':Math.round(age/60)+' hours ago';
    st.textContent=(stale?'WARNING: this data is old and is not current. The automatic refresh may have failed. ':'')+'Last successful update: '+when+' ('+ago+'). Source: '+p.exchange.toUpperCase()+' public data.';
    st.className=stale?'fx-stale':'';
    summary(p); render();
  }).catch(function(){$('fx-status').textContent='Market data could not be loaded. Nothing shown here is current. Please try again later.';$('fx-status').className='fx-stale'});
}
['fx-filter','fx-sort'].forEach(function(i){$(i).addEventListener('change',render)});$('fx-search').addEventListener('input',render);
load(); setInterval(load,120000);
})();
"""

def build():
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "scanner.css").write_text(CSS.strip() + "\n")
    (OUT / "scanner.js").write_text(JS)
    desc = "A crypto futures market scanner: price change, volume, trend, RSI, ADX and funding for the largest USDT perpetual markets. Information only, no trade signals."
    html = page("Crypto Futures Market Scanner | Knowlixa", desc, "https://knowlixa.com/futures-ai/", BODY,
                extra_head='<link rel="stylesheet" href="/futures-ai/scanner.css">\n<meta name="robots" content="noindex">\n',
                extra_scripts='<script src="/futures-ai/scanner.js" defer></script>\n')
    (OUT / "index.html").write_text(html)

if __name__ == "__main__":
    build()
    print("wrote", OUT)
