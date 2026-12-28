import json, subprocess, sys, numpy as np
sys.path.insert(0, "/home/claude/msm-remote/futures-ai")
from kxfutures import indicators as I
d = json.load(open("/tmp/pd/candles/ETHUSDT-1h.json"))["candles"]
a = np.array(d, float); h, l, c = a[:,2], a[:,3], a[:,4]
js = subprocess.run(["node","-e","""
const I=require('/home/claude/web/tools/site/futures/fx-ind.js');const d=JSON.parse(require('fs').readFileSync('/tmp/pd/candles/ETHUSDT-1h.json')).candles;
const h=d.map(x=>x[2]),l=d.map(x=>x[3]),c=d.map(x=>x[4]);const m=I.macd(c),ad=I.adx(h,l,c);
console.log(JSON.stringify({ema20:I.ema(c,20),ema50:I.ema(c,50),rsi:I.rsi(c),macd:m.line,sig:m.signal,hist:m.hist,adx:ad.adx}))"""],capture_output=True,text=True).stdout
j = json.loads(js)
def cmp(name, py, jsv):
    py = np.array(py, float); jv = np.array([np.nan if v is None else v for v in jsv], float)
    ok = np.allclose(py, jv, equal_nan=True, rtol=1e-9, atol=1e-9); print(name, "OK" if ok else "MISMATCH", int(np.isfinite(jv).sum()))
    assert ok
cmp("ema20", I.ema(c,20), j["ema20"]); cmp("ema50", I.ema(c,50), j["ema50"]); cmp("rsi", I.rsi(c), j["rsi"])
ln, sg, hs = I.macd(c); cmp("macd", ln, j["macd"]); cmp("signal", sg, j["sig"]); cmp("hist", hs, j["hist"])
A=I.adx(h,l,c); cmp("adx", A[0], j["adx"])
