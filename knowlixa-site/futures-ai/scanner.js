(function(){
// The scanner job refreshes this file every 15 minutes (GitHub Actions, free). It is market facts only.
var DATA_URL = (window.FX_DATA_URL) || 'https://raw.githubusercontent.com/expertdsignrs-sudo/mobile-shop-manager/scanner-data/scanner.json';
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
  fetch(DATA_URL,{cache:'no-store'}).then(function(r){if(!r.ok)throw 0;return r.json()}).then(function(p){
    payload=p; rows=p.rows||[];
    var age=Math.round((Date.now()-p.generated_at)/60000), st=$('fx-status');
    if(!rows.length){st.textContent='The scanner has no data right now. Please try again in a few minutes.';return}
    st.textContent='Updated '+(age<1?'just now':age+' minute'+(age===1?'':'s')+' ago')+(age>45?'. This data is old: the scanner may be paused.':'')+'. Source: '+p.exchange.toUpperCase()+' public data.';
    summary(p); render();
  }).catch(function(){$('fx-status').textContent='Market data could not be loaded. Please try again later.'});
}
['fx-filter','fx-sort'].forEach(function(i){$(i).addEventListener('change',render)});$('fx-search').addEventListener('input',render);
load(); setInterval(load,120000);
})();
