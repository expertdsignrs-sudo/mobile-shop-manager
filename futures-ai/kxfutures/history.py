"""Historical candles for backtests: paged download from OKX plus aggregation of 5m bars into higher timeframes."""
from __future__ import annotations

import numpy as np

from .market import TIMEFRAME_MS, Candles, DataError
from .okx import OkxExchange, parse_candles


def download_5m(ex: OkxExchange, symbol: str, days: int) -> Candles:
    """Newest-to-oldest paging through /market/history-candles until `days` of 5m bars are collected."""
    inst = ex._id(symbol)
    want = days * 288
    rows, after, guard = [], None, 0
    max_pages = want // 100 + 100
    while len(rows) < want + 400 and guard < max_pages:
        guard += 1
        p = {"instId": inst, "bar": "5m", "limit": "100"}
        if after:
            p["after"] = after
        page = ex._get("/api/v5/market/history-candles", p)
        if not page:
            break
        rows.extend(page)
        after = page[-1][0]
    c = parse_candles(symbol, "5m", rows)
    if len(c) < 1000:
        raise DataError(f"{symbol}: only {len(c)} historical 5m bars")
    return c


def resample(c: Candles, timeframe: str) -> Candles:
    """Aggregate 5m bars into complete bars of `timeframe` (bars aligned to the epoch, partial bars dropped)."""
    step = TIMEFRAME_MS[timeframe]
    src = TIMEFRAME_MS[c.timeframe]
    per = step // src
    start_bucket = c.ts // step
    keep = np.ones(len(c), bool)
    # drop leading/trailing partial buckets
    buckets, counts = np.unique(start_bucket, return_counts=True)
    full = set(buckets[counts == per])
    keep = np.array([b in full for b in start_bucket])
    if not keep.any():
        raise DataError("nothing to aggregate")
    ts, o, h, l, cl, v, q = (a[keep] for a in (c.ts, c.open, c.high, c.low, c.close, c.volume, c.quote_volume))
    n = len(ts) // per
    ts, o, h, l, cl, v, q = (a[:n * per].reshape(n, per) for a in (ts, o, h, l, cl, v, q))
    return Candles(c.symbol, timeframe, ts[:, 0], o[:, 0], h.max(1), l.min(1), cl[:, -1], v.sum(1), q.sum(1))
