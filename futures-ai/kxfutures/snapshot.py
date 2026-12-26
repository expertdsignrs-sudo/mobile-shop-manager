"""Market-scanner snapshot for the public page: facts about each coin, no trade instructions.

The backtest of the scoring engines found no edge (see BACKTEST_FINDINGS.md), so the page shows market conditions only:
movement, volume, trend, momentum, funding and scanner flags. There is no entry, stop, target or buy/sell label.
"""
from __future__ import annotations

import time

from . import features, scanners
from .market import DataError, Exchange, validate_candles
from .scan import pick_symbols

NOTICE = ("Market information only. This page does not tell you to buy or sell anything and is not financial advice. "
          "Crypto futures are risky and you can lose more than you deposit.")


def _trend(tf: features.TF) -> str:
    up = tf.close > tf.ema50 and tf.ema20 > tf.ema50
    down = tf.close < tf.ema50 and tf.ema20 < tf.ema50
    return "up" if up else "down" if down else "mixed"


def build(ex: Exchange, top_n: int = 60, now_ms: int | None = None) -> dict:
    now_ms = now_ms or int(time.time() * 1000)
    tickers = ex.tickers()
    rows, skipped = [], 0
    for sym in pick_symbols(tickers, top_n, movers=15):
        try:
            cs = {}
            for tf in ("15m", "1h", "4h"):
                c = ex.candles(sym, tf, 300)
                validate_candles(c, now_ms, min_bars=210)
                cs[tf] = c
            f = {k: features.compute(v) for k, v in cs.items()}
            book = ex.order_book(sym, 5)
            spread = (book["asks"][0][0] - book["bids"][0][0]) / book["bids"][0][0] * 100
            funding = ex.funding_rate(sym)
        except (DataError, KeyError, IndexError, ValueError):
            skipped += 1
            continue
        t = tickers[sym]
        hits = scanners.scan_symbol(sym, f["15m"], t)
        rows.append({
            "symbol": sym, "price": t["last"],
            "change24h": round((t["last"] / t["open24h"] - 1) * 100, 2) if t["open24h"] else None,
            "volume24h": round(t["quote_volume24h"]), "rvol": round(f["15m"].rvol, 2),
            "rsi": round(f["1h"].rsi, 1), "adx": round(f["1h"].adx, 1), "atr_pct": round(f["1h"].atr_pct, 2),
            "trend_1h": _trend(f["1h"]), "trend_4h": _trend(f["4h"]),
            "structure_1h": f["1h"].structure_trend.lower(),
            "funding_pct": round(funding * 100, 4) if funding is not None else None,
            "spread_pct": round(spread, 4), "flags": [h["scanner"] for h in hits],
            "flag_notes": {h["scanner"]: h["detail"] for h in hits}})
    trends = [r["trend_4h"] for r in rows]
    return {"generated_at": now_ms, "exchange": ex.name, "coins": len(rows), "skipped": skipped, "notice": NOTICE,
            "market": {"up_4h": trends.count("up"), "down_4h": trends.count("down"), "mixed_4h": trends.count("mixed"),
                       "advancers_24h": sum(1 for r in rows if (r["change24h"] or 0) > 0),
                       "decliners_24h": sum(1 for r in rows if (r["change24h"] or 0) < 0)},
            "rows": rows}
