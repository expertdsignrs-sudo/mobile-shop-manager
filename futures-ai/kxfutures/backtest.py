"""Event-driven backtest of the scoring engines on historical candles.

Rules (all fixed in code, none fitted to the data):
* A decision is taken only on data that was closed at that moment; the entry fills at the OPEN of the next 5m bar.
* Costs: taker fee 0.05% per side, slippage 0.03% per side on entry and on stop/expiry exits, funding charged at a
  conservative 0.01% per 8 hours against every position whatever its side.
* Exits: 40% at TP1, 30% at TP2, 30% at TP3. After TP1 the stop moves to the entry price. If a stop and a target fall
  inside the same bar, the stop is assumed first. Unfinished trades close at market after the mode's expiry.
* One open trade per symbol and mode.
* Not available for free in history: order book, open interest and funding. The futures component of the score is
  therefore fixed at a neutral value, so this tests the price/volume/structure part of the system only.
"""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from . import features
from .engine import Context, evaluate
from .history import resample
from .lifecycle import EXPIRY_MS
from .market import Candles

FEE = 0.0005
SLIP = 0.0003
FUNDING_PER_8H = 0.0001
SPLIT = (0.4, 0.3, 0.3)
NEUTRAL = dict(spread_pct=0.02, funding=0.0001, open_interest=1.0, book_imbalance=0.0)
STEP_BARS = {"scalp": 6, "swing": 12}      # decide every 30 min (scalp) / hour (swing), on 5m bars
WINDOW = {"5m": 260, "15m": 260, "1h": 260, "4h": 260}


@dataclass
class Trade:
    symbol: str
    mode: str
    direction: str
    score: float
    opened: int
    closed: int
    r: float
    outcome: str


def _window(c: Candles, end_ts_excl: int, n: int) -> Candles | None:
    i = int(np.searchsorted(c.ts, end_ts_excl, side="left"))
    if i < n:
        return None
    s = slice(i - n, i)
    return Candles(c.symbol, c.timeframe, c.ts[s], c.open[s], c.high[s], c.low[s], c.close[s], c.volume[s], c.quote_volume[s])


def simulate(plan: dict, c5: Candles, i0: int, mode: str) -> tuple[float, int, str]:
    """Walk 5m bars from index i0 (entry bar). Returns (R multiple after costs, exit bar index, outcome)."""
    long = plan["direction"] == "LONG"
    s = 1 if long else -1
    entry = c5.open[i0] * (1 + s * SLIP)
    stop0 = plan["stop"]
    risk = abs(plan["entry"] - stop0)
    if (entry - stop0) * s <= 0:
        return 0.0, i0, "skipped"
    # keep the planned distances, applied to the real fill price
    stop = entry - s * risk
    targets = [entry + s * risk * m for m in (1.5, 2.5, 4.0)]
    remaining, pnl = 1.0, 0.0
    hit = 0
    limit = EXPIRY_MS[mode] // 300_000
    cur_stop = stop
    last = min(len(c5) - 1, i0 + limit)
    outcome = "expired"
    j = i0
    for j in range(i0, last + 1):
        hi, lo = c5.high[j], c5.low[j]
        if (lo <= cur_stop) if long else (hi >= cur_stop):
            px = cur_stop * (1 - s * SLIP)
            pnl += remaining * (px - entry) * s
            remaining = 0.0
            outcome = "stop" if hit == 0 else f"stop after TP{hit}"
            break
        while hit < 3 and ((hi >= targets[hit]) if long else (lo <= targets[hit])):
            pnl += SPLIT[hit] * (targets[hit] - entry) * s
            remaining -= SPLIT[hit]
            hit += 1
            if hit == 1:
                cur_stop = entry
        if hit == 3:
            remaining = 0.0
            outcome = "TP3"
            break
    else:
        j = last
    if remaining > 1e-9:
        px = c5.close[j] * (1 - s * SLIP)
        pnl += remaining * (px - entry) * s
        if outcome == "expired" and hit:
            outcome = f"expired after TP{hit}"
    hold_h = (j - i0 + 1) * 5 / 60
    costs = FEE * 2 * entry + FUNDING_PER_8H * hold_h / 8 * entry
    return (pnl - costs) / risk, j, outcome


def run_symbol(c5: Candles, mode: str, test_start_ts: int, min_score: float = 60.0) -> list[Trade]:
    c15, c1h, c4h = (resample(c5, t) for t in ("15m", "1h", "4h"))
    full = {"5m": c5, "15m": c15, "1h": c1h, "4h": c4h}
    trades, busy_until = [], -1
    start = int(np.searchsorted(c5.ts, test_start_ts))
    step = STEP_BARS[mode]
    for i in range(start, len(c5) - 2, step):
        if i <= busy_until:
            continue
        now = int(c5.ts[i])               # bar i has NOT closed at its own open time: use only bars before it
        tfs = {}
        ok = True
        for name, c in full.items():
            # a higher-timeframe bar is usable only once it has fully closed: open + length <= now
            span = {"5m": 300_000, "15m": 900_000, "1h": 3_600_000, "4h": 14_400_000}[name]
            w = _window(c, now - span + 1, WINDOW[name])
            if w is None or len(w) < 210:
                ok = False
                break
            tfs[name] = features.compute(w)
        if not ok:
            continue
        vol24 = float(c5.quote_volume[max(0, i - 288):i].sum())
        r = evaluate(mode, tfs, Context(quote_volume24h=vol24, **NEUTRAL))
        if r.score < min_score or r.entry is None:
            continue
        plan = {"direction": r.direction, "entry": r.entry, "stop": r.stop}
        rr, j, outcome = simulate(plan, c5, i, mode)
        if outcome == "skipped":
            continue
        trades.append(Trade(c5.symbol, mode, r.direction, r.score, now, int(c5.ts[j]), rr, outcome))
        busy_until = j
    return trades


def stats(trades: list[Trade]) -> dict:
    n = len(trades)
    if n == 0:
        return {"trades": 0}
    r = np.array([t.r for t in trades])
    wins, losses = r[r > 0], r[r <= 0]
    eq = np.cumsum(r)
    dd = float((np.maximum.accumulate(np.r_[0, eq]) - np.r_[0, eq]).max())
    return {"trades": n, "win_rate": round(float((r > 0).mean()), 3), "avg_r": round(float(r.mean()), 3),
            "std_err_r": round(float(r.std(ddof=1) / np.sqrt(n)), 3) if n > 1 else None,
            "profit_factor": round(float(wins.sum() / -losses.sum()), 2) if losses.sum() < 0 else None,
            "total_r": round(float(r.sum()), 1), "max_drawdown_r": round(dd, 1)}


def walk_forward(trades: list[Trade], t0: int, t1: int, thresholds=(60, 70, 80), min_train_trades=20) -> dict:
    """Three equal time folds. The score threshold is chosen on fold 1 only (best average R with enough trades) and then
    judged on folds 2 and 3, which it never saw."""
    edges = np.linspace(t0, t1, 4)
    fold = lambda t: int(np.searchsorted(edges, t.opened, side="right") - 1)  # noqa: E731
    train = [t for t in trades if fold(t) == 0]
    best, best_avg = None, -1e9
    table = {}
    for th in thresholds:
        sel = [t for t in train if t.score >= th]
        st = stats(sel)
        table[th] = st
        if st["trades"] >= min_train_trades and st["avg_r"] > best_avg:
            best, best_avg = th, st["avg_r"]
    out = {"train_by_threshold": table, "chosen_threshold": best}
    if best is not None:
        oos = [t for t in trades if fold(t) >= 1 and t.score >= best]
        out["out_of_sample"] = stats(oos)
        out["oos_by_fold"] = {f: stats([t for t in oos if fold(t) == f]) for f in (1, 2)}
    return out
