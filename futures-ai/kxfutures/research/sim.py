"""Trade simulation with an explicit cost model. All prices are per unit; R = result / initial risk."""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np

TARGET_R = (1.5, 2.0, 3.0)      # initial test hypotheses (1:1.5, 1:2, 1:3)
SPLIT = (0.4, 0.3, 0.3)         # share of the position closed at each target
FEE_TAKER = 0.0005              # OKX regular tier, USDT perpetual: market orders
FEE_MAKER = 0.0002              # take-profit exits are resting limit orders
FUNDING_FALLBACK = 0.0001       # per 8h, always a cost, used where funding history is not available
MAX_HOLD_BARS = {"scalp": 144, "swing": 2880}   # 12 hours / 10 days of 5m bars


def slippage(rank: int) -> float:
    """Per-side slippage on market orders by liquidity rank of the coin (assumption, stated in the strategy document)."""
    return 0.0002 if rank <= 10 else 0.0004 if rank <= 30 else 0.0008


@dataclass
class Result:
    r: float            # net R
    gross_r: float      # R before any cost
    fee_r: float
    slip_r: float
    funding_r: float
    exit_i: int
    outcome: str
    mfe_r: float        # best excursion in R before exit
    mae_r: float        # worst excursion in R (negative)
    hold_bars: int


def simulate(o, h, l, c, rate, fmask, i0: int, side: int, dist: float, mode: str, rank: int,
             stop_at_breakeven_after_tp1: bool = True) -> Result | None:
    """Enter at the open of bar i0 (side +1 long / -1 short) with a stop `dist` away, targets at TARGET_R multiples."""
    slip = slippage(rank)
    entry = o[i0]           # gross is measured from the open; slippage is charged separately below
    risk = dist
    if risk <= 0 or not np.isfinite(risk):
        return None
    stop = entry - side * risk
    tgt = [entry + side * risk * m for m in TARGET_R]
    last = min(len(o) - 1, i0 + MAX_HOLD_BARS[mode])
    rem, gross, fee, slp, fund = 1.0, 0.0, FEE_TAKER * entry, slip * entry, 0.0
    cur_stop, hit, outcome, j = stop, 0, "expired", i0
    best = worst = 0.0
    for j in range(i0, last + 1):
        hi, lo = h[j], l[j]
        if fmask[j]:
            rt = rate[j]
            fund += (FUNDING_FALLBACK if not np.isfinite(rt) else side * rt) * rem * entry
        stop_hit = (lo <= cur_stop) if side > 0 else (hi >= cur_stop)
        fav = (hi - entry) if side > 0 else (entry - lo)
        adv = (lo - entry) if side > 0 else (entry - hi)
        best, worst = max(best, fav), min(worst, adv)
        if stop_hit:                                     # the stop is assumed first when both fall in one bar
            px = cur_stop
            gross += rem * (cur_stop - entry) * side
            slp += rem * slip * cur_stop
            fee += rem * FEE_TAKER * px
            rem = 0.0
            outcome = "stop" if hit == 0 else f"stop after TP{hit}"
            break
        while hit < 3 and ((hi >= tgt[hit]) if side > 0 else (lo <= tgt[hit])):
            part = SPLIT[hit]
            gross += part * (tgt[hit] - entry) * side
            fee += part * FEE_MAKER * tgt[hit]
            rem -= part
            hit += 1
            if hit == 1 and stop_at_breakeven_after_tp1:
                cur_stop = entry
        if hit == 3:
            rem = 0.0
            outcome = "TP3"
            break
    if rem > 1e-9:                                       # time exit at the close, as a market order
        px = c[j]
        gross += rem * (c[j] - entry) * side
        slp += rem * slip * c[j]
        fee += rem * FEE_TAKER * px
        outcome = "expired" if hit == 0 else f"expired after TP{hit}"
    net = gross - fee - slp - fund
    return Result(net / risk, gross / risk, fee / risk, slp / risk, fund / risk, j, outcome,
                  best / risk, worst / risk, j - i0 + 1)
