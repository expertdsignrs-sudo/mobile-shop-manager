"""Pull real OKX data and report what came back. Run from futures-ai/: python scripts/live_check.py"""
import json
import sys
import time

sys.path.insert(0, ".")
from kxfutures import indicators as ind  # noqa: E402
from kxfutures.market import DataError, validate_candles  # noqa: E402
from kxfutures.okx import OkxExchange  # noqa: E402

ex = OkxExchange()
ins = ex.instruments()
tk = ex.tickers()
print(f"instruments: {len(ins)} USDT perpetuals, tickers: {len(tk)}")
top = sorted(tk.items(), key=lambda kv: -kv[1]["quote_volume24h"])[:5]
report = {"instruments": len(ins), "tickers": len(tk), "symbols": []}
now = int(time.time() * 1000)
for sym, t in top:
    row = {"symbol": sym, "last": t["last"], "quote_volume24h": round(t["quote_volume24h"])}
    for tf in ("5m", "15m", "1h", "4h"):
        try:
            c = ex.candles(sym, tf, 300)
            validate_candles(c, now, min_bars=200)
            a = ind.adx(c.high, c.low, c.close)[0]
            row[tf] = {"bars": len(c), "rsi": round(float(ind.rsi(c.close)[-1]), 2),
                       "adx": round(float(a[-1]), 2), "atr": float(ind.atr(c.high, c.low, c.close)[-1]),
                       "ema200": float(ind.ema(c.close, 200)[-1]), "close": float(c.close[-1])}
        except DataError as e:
            row[tf] = {"error": str(e)}
    row["funding"] = ex.funding_rate(sym)
    row["open_interest"] = ex.open_interest(sym)
    book = ex.order_book(sym)
    row["spread_pct"] = round((book["asks"][0][0] - book["bids"][0][0]) / book["bids"][0][0] * 100, 5)
    report["symbols"].append(row)
print(json.dumps(report, indent=1))
bad = [s["symbol"] for s in report["symbols"] if any("error" in s.get(tf, {}) for tf in ("5m", "15m", "1h", "4h"))]
if bad or report["instruments"] < 50:
    print("FAILED", bad)
    sys.exit(1)
