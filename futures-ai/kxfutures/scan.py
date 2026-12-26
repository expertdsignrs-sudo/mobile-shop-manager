"""One scan pass: pick liquid symbols, fetch data, score, update lifecycle, write signals.json."""
from __future__ import annotations

import json
import time
from pathlib import Path

from . import features, lifecycle, scanners
from .engine import MIN_QUOTE_VOLUME, TIMEFRAMES, Context, evaluate
from .market import DataError, Exchange, validate_candles

DISCLAIMER = ("Signals are market analysis only, not financial advice and not a guarantee of profit. "
              "No orders are placed. Crypto futures can lose more than your deposit.")
NEEDED = ("5m", "15m", "1h", "4h")


def pick_symbols(tickers: dict, top_n: int, movers: int = 10) -> list[str]:
    liquid = {s: t for s, t in tickers.items() if t["quote_volume24h"] >= MIN_QUOTE_VOLUME}
    by_vol = sorted(liquid, key=lambda s: -liquid[s]["quote_volume24h"])[:top_n]
    by_move = sorted(liquid, key=lambda s: -abs(liquid[s]["last"] / liquid[s]["open24h"] - 1) if liquid[s]["open24h"] else 0)
    out = list(by_vol)
    for s in by_move:
        if len(out) >= top_n + movers:
            break
        if s not in out:
            out.append(s)
    return out


def imbalance(book: dict) -> float | None:
    b = sum(p * q for p, q in book["bids"][:10])
    a = sum(p * q for p, q in book["asks"][:10])
    return (b - a) / (a + b) if a + b > 0 else None


def run(ex: Exchange, prev: dict | None = None, top_n: int = 40, now_ms: int | None = None) -> dict:
    now_ms = now_ms or int(time.time() * 1000)
    tickers = ex.tickers()
    symbols = pick_symbols(tickers, top_n)
    results, extremes, hits, skipped = {}, {}, [], []
    prev_ts = (prev or {}).get("generated_at")
    for sym in symbols:
        try:
            cs = {}
            for tf in NEEDED:
                c = ex.candles(sym, tf, 300)
                validate_candles(c, now_ms, min_bars=210)
                cs[tf] = c
            tfs = {k: features.compute(v) for k, v in cs.items()}
            book = ex.order_book(sym, 20)
            spread = (book["asks"][0][0] - book["bids"][0][0]) / book["bids"][0][0] * 100
            ctx = Context(tickers[sym]["quote_volume24h"], spread, ex.funding_rate(sym), ex.open_interest(sym),
                          imbalance(book))
        except (DataError, KeyError, IndexError, ValueError) as e:
            skipped.append({"symbol": sym, "reason": str(e)[:160]})
            continue
        results[sym] = {m: evaluate(m, tfs, ctx) for m in TIMEFRAMES}
        hi = lo = None
        if prev_ts:
            c5 = cs["5m"]
            mask = c5.ts >= prev_ts - 300_000
            if mask.any():
                hi, lo = float(c5.high[mask].max()), float(c5.low[mask].min())
        last = tickers[sym]["last"]
        extremes[sym] = (max(hi, last), min(lo, last)) if hi is not None else (last, last)
        for h in scanners.scan_symbol(sym, tfs["15m"], tickers[sym]):
            hits.append({"symbol": sym, **h})
    open_, closed = lifecycle.update((prev or {}).get("signals", []), results, extremes, now_ms)
    history = ((prev or {}).get("history", []) + closed)
    history = [h for h in history if now_ms - h.get("closed_at", now_ms) < 7 * 86_400_000][-200:]
    open_.sort(key=lambda s: -s["score"])
    return {"generated_at": now_ms, "exchange": ex.name, "symbols_scanned": len(results), "symbols_skipped": skipped,
            "no_signal": not any(s["score"] >= 60 for s in open_), "signals": open_, "history": history,
            "scanner_hits": hits, "disclaimer": DISCLAIMER}


def write(payload: dict, path: str | Path) -> None:
    p = Path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    tmp = p.with_suffix(".tmp")
    tmp.write_text(json.dumps(payload, indent=1))
    tmp.replace(p)
