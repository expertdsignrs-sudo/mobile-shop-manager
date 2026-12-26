"""Technical indicators on plain numpy arrays (oldest bar first).

Every function returns arrays the same length as its input. Bars that do not have enough history yet are NaN.
Nothing here looks ahead: the value at bar i uses bars 0..i only, and a swing point is only reported once
`right` further bars have closed (so it could have been known at that time).
"""
from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np


def _arr(x) -> np.ndarray:
    return np.asarray(x, dtype=float)


def sma(x, n: int) -> np.ndarray:
    x = _arr(x)
    out = np.full(len(x), np.nan)
    if n < 1 or len(x) < n:
        return out
    c = np.cumsum(np.insert(x, 0, 0.0))
    out[n - 1:] = (c[n:] - c[:-n]) / n
    return out


def ema(x, n: int) -> np.ndarray:
    """Exponential moving average seeded with the simple average of the first n values."""
    x = _arr(x)
    out = np.full(len(x), np.nan)
    if n < 1 or len(x) < n:
        return out
    k = 2.0 / (n + 1)
    out[n - 1] = x[:n].mean()
    for i in range(n, len(x)):
        out[i] = x[i] * k + out[i - 1] * (1 - k)
    return out


def rma(x, n: int) -> np.ndarray:
    """Wilder's smoothing (alpha = 1/n), seeded with the simple average of the first n values."""
    x = _arr(x)
    out = np.full(len(x), np.nan)
    if n < 1 or len(x) < n:
        return out
    out[n - 1] = x[:n].mean()
    for i in range(n, len(x)):
        out[i] = (out[i - 1] * (n - 1) + x[i]) / n
    return out


def rsi(close, n: int = 14) -> np.ndarray:
    c = _arr(close)
    out = np.full(len(c), np.nan)
    if len(c) <= n:
        return out
    d = np.diff(c)
    gain = np.where(d > 0, d, 0.0)
    loss = np.where(d < 0, -d, 0.0)
    ag = rma(gain, n)
    al = rma(loss, n)
    with np.errstate(divide="ignore", invalid="ignore"):
        rs = ag / al
        r = 100.0 - 100.0 / (1.0 + rs)
    r = np.where(al == 0, np.where(ag == 0, 50.0, 100.0), r)
    out[1:] = r
    out[:n] = np.nan
    return out


def macd(close, fast: int = 12, slow: int = 26, signal: int = 9):
    c = _arr(close)
    line = ema(c, fast) - ema(c, slow)
    sig = np.full(len(c), np.nan)
    valid = ~np.isnan(line)
    if valid.sum() >= signal:
        first = int(np.argmax(valid))
        sig[first:] = ema(line[first:], signal)
    return line, sig, line - sig


def true_range(high, low, close) -> np.ndarray:
    h, l, c = _arr(high), _arr(low), _arr(close)
    tr = h - l
    if len(c) > 1:
        tr[1:] = np.maximum.reduce([h[1:] - l[1:], np.abs(h[1:] - c[:-1]), np.abs(l[1:] - c[:-1])])
    return tr


def atr(high, low, close, n: int = 14) -> np.ndarray:
    return rma(true_range(high, low, close), n)


def adx(high, low, close, n: int = 14):
    """Returns (adx, +DI, -DI) using Wilder's method."""
    h, l, c = _arr(high), _arr(low), _arr(close)
    size = len(c)
    nan = np.full(size, np.nan)
    if size < 2 * n:
        return nan.copy(), nan.copy(), nan.copy()
    up = h[1:] - h[:-1]
    down = l[:-1] - l[1:]
    plus_dm = np.where((up > down) & (up > 0), up, 0.0)
    minus_dm = np.where((down > up) & (down > 0), down, 0.0)
    tr = true_range(h, l, c)[1:]
    atr_s, p_s, m_s = rma(tr, n), rma(plus_dm, n), rma(minus_dm, n)
    with np.errstate(divide="ignore", invalid="ignore"):
        pdi = 100.0 * p_s / atr_s
        mdi = 100.0 * m_s / atr_s
        dx = 100.0 * np.abs(pdi - mdi) / (pdi + mdi)
    dx = np.where(np.isnan(dx), np.nan, np.where((pdi + mdi) == 0, 0.0, dx))
    adx_s = np.full(len(dx), np.nan)
    valid = ~np.isnan(dx)
    if valid.sum() >= n:
        first = int(np.argmax(valid))
        adx_s[first:] = rma(dx[first:], n)
    a, p, m = nan.copy(), nan.copy(), nan.copy()
    a[1:], p[1:], m[1:] = adx_s, pdi, mdi
    return a, p, m


def bollinger(close, n: int = 20, k: float = 2.0):
    """Returns (middle, upper, lower, percent_b, bandwidth). Standard deviation is the population one, as charting tools use."""
    c = _arr(close)
    mid = sma(c, n)
    sd = np.full(len(c), np.nan)
    for i in range(n - 1, len(c)):
        sd[i] = c[i - n + 1:i + 1].std()
    up, lo = mid + k * sd, mid - k * sd
    with np.errstate(divide="ignore", invalid="ignore"):
        pb = (c - lo) / (up - lo)
        bw = (up - lo) / mid
    return mid, up, lo, pb, bw


def obv(close, volume) -> np.ndarray:
    c, v = _arr(close), _arr(volume)
    out = np.zeros(len(c))
    for i in range(1, len(c)):
        out[i] = out[i - 1] + (v[i] if c[i] > c[i - 1] else -v[i] if c[i] < c[i - 1] else 0.0)
    return out


def vwap(ts_ms, high, low, close, volume) -> np.ndarray:
    """Volume-weighted average price that restarts at 00:00 UTC each day."""
    t, h, l, c, v = _arr(ts_ms), _arr(high), _arr(low), _arr(close), _arr(volume)
    out = np.full(len(c), np.nan)
    day = (t // 86_400_000).astype(np.int64)
    pv = vol = 0.0
    prev = None
    for i in range(len(c)):
        if day[i] != prev:
            pv = vol = 0.0
            prev = day[i]
        typical = (h[i] + l[i] + c[i]) / 3.0
        pv += typical * v[i]
        vol += v[i]
        out[i] = pv / vol if vol > 0 else typical
    return out


def relative_volume(volume, n: int = 20) -> np.ndarray:
    """Volume of each bar divided by the average of the n bars before it (the bar itself is not included)."""
    v = _arr(volume)
    out = np.full(len(v), np.nan)
    for i in range(n, len(v)):
        base = v[i - n:i].mean()
        out[i] = v[i] / base if base > 0 else np.nan
    return out


def swing_points(high, low, left: int = 3, right: int = 3):
    """Confirmed pivots. A pivot high at i needs the highest high of bars i-left..i+right.

    Returns two lists of (index, price, confirmed_at) where confirmed_at = index + right: the first bar on which
    the pivot could be known. Use confirmed_at when replaying history, never index.
    """
    h, l = _arr(high), _arr(low)
    highs, lows = [], []
    for i in range(left, len(h) - right):
        wh, wl = h[i - left:i + right + 1], l[i - left:i + right + 1]
        if h[i] == wh.max() and (wh == h[i]).sum() == 1:
            highs.append((i, float(h[i]), i + right))
        if l[i] == wl.min() and (wl == l[i]).sum() == 1:
            lows.append((i, float(l[i]), i + right))
    return highs, lows


@dataclass
class Structure:
    trend: str = "RANGE"  # UP, DOWN or RANGE
    last_swing_high: float | None = None
    last_swing_low: float | None = None
    events: list = field(default_factory=list)  # (bar_index, "BOS_UP" | "BOS_DOWN" | "CHOCH_UP" | "CHOCH_DOWN", level)


def market_structure(high, low, close, left: int = 3, right: int = 3) -> Structure:
    """Break of structure (BOS) and change of character (CHoCH), replayed bar by bar without look-ahead.

    A close above the last confirmed swing high is a BOS up when the trend was already up (or unknown) and a CHoCH up
    when the trend was down; the mirror image applies to a close below the last swing low. Each level breaks once.
    """
    h, l, c = _arr(high), _arr(low), _arr(close)
    highs, lows = swing_points(h, l, left, right)
    by_confirm_h = {}
    by_confirm_l = {}
    for p in highs:
        by_confirm_h.setdefault(p[2], []).append(p)
    for p in lows:
        by_confirm_l.setdefault(p[2], []).append(p)
    st = Structure()
    sh = sl = None
    sh_broken = sl_broken = False
    for i in range(len(c)):
        for p in by_confirm_h.get(i, []):
            sh, sh_broken = p[1], False
        for p in by_confirm_l.get(i, []):
            sl, sl_broken = p[1], False
        if sh is not None and not sh_broken and c[i] > sh:
            st.events.append((i, "CHOCH_UP" if st.trend == "DOWN" else "BOS_UP", sh))
            st.trend, sh_broken = "UP", True
        elif sl is not None and not sl_broken and c[i] < sl:
            st.events.append((i, "CHOCH_DOWN" if st.trend == "UP" else "BOS_DOWN", sl))
            st.trend, sl_broken = "DOWN", True
    st.last_swing_high, st.last_swing_low = sh, sl
    return st


def support_resistance(high, low, close, atr_value: float, left: int = 3, right: int = 3, max_levels: int = 8):
    """Price levels where confirmed swing points cluster (within half an ATR). Returns [(level, touches)] strongest first."""
    highs, lows = swing_points(high, low, left, right)
    prices = sorted([p[1] for p in highs] + [p[1] for p in lows])
    if not prices or not atr_value or atr_value <= 0:
        return []
    tol = 0.5 * atr_value
    clusters, cur = [], [prices[0]]
    for p in prices[1:]:
        if p - cur[-1] <= tol:
            cur.append(p)
        else:
            clusters.append(cur)
            cur = [p]
    clusters.append(cur)
    levels = [(float(np.mean(cl)), len(cl)) for cl in clusters]
    levels.sort(key=lambda x: (-x[1], x[0]))
    return levels[:max_levels]


def volume_profile(high, low, close, volume, bins: int = 24):
    """Point of control and the 70% value area from the typical price of each bar. Needs at least 50 bars."""
    h, l, c, v = _arr(high), _arr(low), _arr(close), _arr(volume)
    if len(c) < 50 or v.sum() <= 0:
        return None
    typical = (h + l + c) / 3.0
    lo, hi = float(l.min()), float(h.max())
    if hi <= lo:
        return None
    edges = np.linspace(lo, hi, bins + 1)
    idx = np.clip(np.digitize(typical, edges) - 1, 0, bins - 1)
    hist = np.zeros(bins)
    for k, vol in zip(idx, v):
        hist[k] += vol
    poc = int(hist.argmax())
    inside = {poc}
    total = hist.sum()
    acc = hist[poc]
    a = b = poc
    while acc < 0.7 * total and (a > 0 or b < bins - 1):
        up = hist[b + 1] if b < bins - 1 else -1
        dn = hist[a - 1] if a > 0 else -1
        if up >= dn:
            b += 1
            acc += hist[b]
        else:
            a -= 1
            acc += hist[a]
    mid = lambda k: float((edges[k] + edges[k + 1]) / 2)
    return {"poc": mid(poc), "vah": float(edges[b + 1]), "val": float(edges[a])}
