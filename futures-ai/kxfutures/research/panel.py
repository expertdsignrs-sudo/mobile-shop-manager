"""Causal indicator panel: every array is aligned to the 5-minute bars and holds only what was known when that
5-minute bar CLOSED. Higher-timeframe values come from the last higher-timeframe bar that had fully closed by then."""
from __future__ import annotations

import numpy as np
import pandas as pd

from .. import indicators as ind
from ..history import resample
from ..market import Candles

SPAN = {"5m": 300_000, "15m": 900_000, "1h": 3_600_000, "4h": 14_400_000}


def _ffill(x: np.ndarray) -> np.ndarray:
    return pd.Series(x).ffill().to_numpy()


def _swing_levels(h, l, left=3, right=3):
    """Last and second-last CONFIRMED swing high / low, forward-filled on the bar where each became known."""
    highs, lows = ind.swing_points(h, l, left, right)
    n = len(h)
    out = {}
    for name, pts in (("sh", highs), ("sl", lows)):
        at = np.full(n, np.nan)
        prev_at = np.full(n, np.nan)
        last = np.nan
        for _, price, conf in pts:
            if conf < n:
                prev_at[conf] = last
                at[conf] = price
                last = price
        out[name] = _ffill(at)
        out[name + "_prev"] = _ffill(prev_at)
    return out


def block(c: Candles, emas=(20, 50), roll: int = 0) -> dict:
    h, l, cl, v = c.high, c.low, c.close, c.volume
    d = {"open": c.open, "high": h, "low": l, "close": cl}
    for n in emas:
        d[f"ema{n}"] = ind.ema(cl, n)
    d["rsi"] = ind.rsi(cl)
    _, _, hist = ind.macd(cl)
    d["macd_hist"] = hist
    a, pdi, mdi = ind.adx(h, l, cl)
    d["adx"], d["pdi"], d["mdi"] = a, pdi, mdi
    d["atr"] = ind.atr(h, l, cl)
    d["rvol"] = ind.relative_volume(v)
    d["prev_high"] = np.r_[np.nan, h[:-1]]
    d["prev_low"] = np.r_[np.nan, l[:-1]]
    if roll:
        d["min_low"] = pd.Series(l).rolling(roll).min().to_numpy()
        d["max_high"] = pd.Series(h).rolling(roll).max().to_numpy()
    d.update(_swing_levels(h, l))
    return d


def _map(arr: np.ndarray, idx: np.ndarray) -> np.ndarray:
    out = np.full(len(idx), np.nan)
    ok = idx >= 0
    out[ok] = arr[idx[ok]]
    return out


def build(c5: Candles) -> dict:
    """Returns {'ts': decision times, '5m': {...}, '15m': {...}, '1h': {...}, '4h': {...}} all length len(c5)."""
    c15, c1h, c4h = (resample(c5, t) for t in ("15m", "1h", "4h"))
    T = c5.ts + SPAN["5m"]  # decision time = close of each 5m bar
    panel = {"ts": c5.ts, "T": T}
    own = block(c5, emas=(20,))
    panel["5m"] = own
    for name, c, roll, emas in (("15m", c15, 8, (20, 50)), ("1h", c1h, 10, (20, 50)), ("4h", c4h, 0, (20, 50, 200))):
        b = block(c, emas=emas, roll=roll)
        idx = np.searchsorted(c.ts + SPAN[name], T, side="right") - 1
        panel[name] = {k: _map(v, idx) for k, v in b.items()}
        panel[name]["_idx"] = idx
    # first bar of each hour-aligned decision (used by the swing strategy)
    panel["on_hour"] = (T % SPAN["1h"]) == 0
    return panel


def funding_series(c5: Candles, f_ts: np.ndarray, f_rate: np.ndarray):
    """Per-5m-bar funding rate in force (NaN where history is unavailable) and a mask of bars that contain a funding time."""
    n = len(c5)
    rate = np.full(n, np.nan)
    if len(f_ts):
        j = np.searchsorted(f_ts, c5.ts + SPAN["5m"], side="right") - 1
        ok = j >= 0
        rate[ok] = f_rate[j[ok]]
        # a rate is only valid up to 8h after its funding time; beyond the recorded window leave NaN
        age = np.full(n, np.inf)
        age[ok] = (c5.ts[ok] + SPAN["5m"]) - f_ts[j[ok]]
        rate[age > 9 * 3_600_000] = np.nan
    cross = (c5.ts // 28_800_000) != ((c5.ts + SPAN["5m"] - 1) // 28_800_000)
    # funding settles at 00:00, 08:00 and 16:00 UTC: mark the bar whose interval contains such a boundary
    boundary = ((c5.ts + SPAN["5m"] - 1) // 28_800_000) * 28_800_000
    mask = (boundary >= c5.ts) & (boundary < c5.ts + SPAN["5m"])
    return rate, mask
