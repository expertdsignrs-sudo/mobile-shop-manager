"""Strategy V1: signal logic for the Scalp and Swing modes. Fully vectorised over a causal panel (see panel.py).

Every number below is a stated starting hypothesis, fixed BEFORE any result was seen. None was tuned on data.
Score points are experimental. Classification: AVOID / WAIT / Weak Opportunity / Strong Candidate.
"""
from __future__ import annotations

import numpy as np

AVOID, WAIT, WEAK, STRONG = 0, 1, 2, 3
CLASS_NAMES = {AVOID: "AVOID", WAIT: "WAIT", WEAK: "Weak Opportunity", STRONG: "Strong Candidate"}
THRESH = {"avoid_below": 45, "wait_below": 60, "strong_from": 75}     # experimental
MIN_STOP_TO_COST = 4.0          # stop distance must be at least 4x the round-trip fee+slippage
FUNDING_CROWDED = 0.0005        # 0.05% per 8h
STOP_CAP_ATR = {"scalp": 3.0, "swing": 4.0}


def _classify(score, hard_ok):
    cls = np.full(score.shape, AVOID, dtype=np.int8)
    cls[score >= THRESH["avoid_below"]] = WAIT
    cls[score >= THRESH["wait_below"]] = WEAK
    cls[score >= THRESH["strong_from"]] = STRONG
    cls[~hard_ok] = AVOID
    return cls


def _pts(cond, points):
    return np.where(np.nan_to_num(cond.astype(float), nan=0.0) > 0, points, 0.0)


def _gt(a, b):
    with np.errstate(invalid="ignore"):
        return a > b


def _between(x, lo, hi):
    with np.errstate(invalid="ignore"):
        return (x >= lo) & (x <= hi)


def scalp(P: dict, funding: np.ndarray, side: int, rank: int, cost_pct: float) -> dict:
    """Scalp: 1h/4h trend, 15m pullback, 5m trigger. side +1 long, -1 short."""
    s = float(side)
    m5, m15, h1, h4 = P["5m"], P["15m"], P["1h"], P["4h"]
    cl = m5["close"]
    # --- hard filters (any failure => AVOID)
    crowd = (funding > FUNDING_CROWDED) if side > 0 else (funding < -FUNDING_CROWDED)
    h4_against = ~((h4["close"] - h4["ema50"]) * s < 0) | ~((h4["ema20"] - h4["ema50"]) * s < 0)
    atr_pct = m15["atr"] / m15["close"] * 100
    vol_ok = _between(atr_pct, 0.15, 3.0)
    # --- stop: farther of (confirmed 15m swing +- 0.2 ATR) and 1.5 ATR, never more than 3 ATR
    swing = m15["sl"] if side > 0 else m15["sh"]
    cand1 = (cl - (swing - 0.2 * m15["atr"])) if side > 0 else ((swing + 0.2 * m15["atr"]) - cl)
    cand1 = np.where(cand1 > 0, cand1, np.nan)
    dist = np.fmax(cand1, 1.5 * m15["atr"])
    cap_ok = dist <= STOP_CAP_ATR["scalp"] * m15["atr"]
    cost_ok = dist / cl >= MIN_STOP_TO_COST * cost_pct
    hard = (~np.nan_to_num(crowd.astype(float), nan=0) .astype(bool)) & h4_against.astype(bool) & vol_ok & cap_ok & cost_ok
    # --- score (100 points)
    trend = (_pts((h1["ema20"] - h1["ema50"]) * s > 0, 6) + _pts((h1["close"] - h1["ema50"]) * s > 0, 6)
             + _pts(h1["adx"] >= 20, 8) + _pts((h1["pdi"] - h1["mdi"]) * s > 0, 5)
             + _pts((h4["ema20"] - h4["ema50"]) * s > 0, 5))
    touch = (m15["min_low"] <= m15["ema20"] + 0.3 * m15["atr"]) if side > 0 else (m15["max_high"] >= m15["ema20"] - 0.3 * m15["atr"])
    rsi15 = _between(m15["rsi"], 40, 65) if side > 0 else _between(m15["rsi"], 35, 60)
    macd15 = (m15["macd_hist"] - np.r_[np.nan, m15["macd_hist"][:-1]]) * s > 0
    setup = _pts(touch, 10) + _pts(rsi15, 5) + _pts(macd15, 5)
    brk = (cl > m5["prev_high"]) if side > 0 else (cl < m5["prev_low"])
    above = ((cl - m5["ema20"]) * s > 0)
    macd5 = ((m5["macd_hist"] > 0) if side > 0 else (m5["macd_hist"] < 0)) | ((m5["macd_hist"] - np.r_[np.nan, m5["macd_hist"][:-1]]) * s > 0)
    rsi5 = _between(m5["rsi"], 50, 75) if side > 0 else _between(m5["rsi"], 25, 50)
    trigger_pts = _pts(brk, 8) + _pts(above, 4) + _pts(macd5, 4) + _pts(rsi5, 4)
    vol = _pts(m5["rvol"] >= 1.2, 8) + _pts(m5["rvol"] >= 2.0, 4) + _pts(m15["rvol"] >= 1.0, 3)
    fund_ok = np.where(np.isnan(funding), True, ~crowd)
    fund_fav = np.where(np.isnan(funding), False, (funding * s) < 0)
    fut = _pts(fund_ok, 7) + (4.0 if rank <= 30 else 0.0) + _pts(fund_fav, 4)
    score = trend + setup + trigger_pts + vol + fut
    trigger = np.nan_to_num(brk.astype(float)) > 0
    warm = np.isfinite(h4["ema50"]) & np.isfinite(m15["atr"]) & np.isfinite(m15["ema20"]) & np.isfinite(m5["ema20"]) \
        & np.isfinite(h1["adx"]) & np.isfinite(m5["rvol"]) & np.isfinite(m15["rsi"])
    hard = hard & warm
    cls = _classify(score, hard)
    return {"score": score, "cls": cls, "trigger": trigger, "dist": dist, "valid": hard & trigger,
            "parts": {"trend": trend, "setup": setup, "trigger": trigger_pts, "volume": vol, "futures": fut}}


def swing(P: dict, funding: np.ndarray, side: int, rank: int, cost_pct: float) -> dict:
    """Swing: 4h trend and structure, 1h pullback and trigger. Evaluated on 1h closes only."""
    s = float(side)
    m5, h1, h4 = P["5m"], P["1h"], P["4h"]
    cl = m5["close"]
    crowd = (funding > FUNDING_CROWDED) if side > 0 else (funding < -FUNDING_CROWDED)
    aligned = ((h4["ema20"] - h4["ema50"]) * s > 0) & ((h4["ema50"] - h4["ema200"]) * s > 0) & ((h4["close"] - h4["ema50"]) * s > 0)
    adx_ok = h4["adx"] >= 18
    atr_pct = h1["atr"] / h1["close"] * 100
    vol_ok = _between(atr_pct, 0.3, 5.0)
    swing_pt = h1["sl"] if side > 0 else h1["sh"]
    cand1 = (cl - (swing_pt - 0.2 * h1["atr"])) if side > 0 else ((swing_pt + 0.2 * h1["atr"]) - cl)
    cand1 = np.where(cand1 > 0, cand1, np.nan)
    dist = np.fmax(cand1, 2.0 * h1["atr"])
    cap_ok = dist <= STOP_CAP_ATR["swing"] * h1["atr"]
    cost_ok = dist / cl >= MIN_STOP_TO_COST * cost_pct
    hard = (~np.nan_to_num(crowd.astype(float), nan=0).astype(bool)) & np.nan_to_num(aligned.astype(float)).astype(bool) \
        & np.nan_to_num(adx_ok.astype(float)).astype(bool) & vol_ok & cap_ok & cost_ok & P["on_hour"]
    trend = (_pts(aligned, 12) + _pts(h4["adx"] >= 25, 6) + _pts((h1["ema20"] - h1["ema50"]) * s > 0, 6)
             + _pts((h4["pdi"] - h4["mdi"]) * s > 0, 6)) * (25.0 / 30.0)
    touch = (h1["min_low"] <= h1["ema20"] + 0.3 * h1["atr"]) if side > 0 else (h1["max_high"] >= h1["ema20"] - 0.3 * h1["atr"])
    rsi1 = _between(h1["rsi"], 40, 62) if side > 0 else _between(h1["rsi"], 38, 60)
    macd1 = (h1["macd_hist"] - np.r_[np.nan, h1["macd_hist"][:-1]]) * s > 0
    setup = (_pts(touch, 10) + _pts(rsi1, 6) + _pts(macd1, 4))
    brk = (h1["close"] > h1["prev_high"]) if side > 0 else (h1["close"] < h1["prev_low"])
    trig = _pts(brk, 10) + _pts((h1["close"] - h1["ema20"]) * s > 0, 5) + _pts((h1["rsi"] - np.r_[np.nan, h1["rsi"][:-1]]) * s > 0, 5)
    vol = _pts(h1["rvol"] >= 1.0, 5) + _pts(h1["rvol"] >= 1.5, 5)
    # market structure: 4h higher low (long) / lower high (short); 1h close beyond the last confirmed 1h swing
    hl = (h4["sl"] > h4["sl_prev"]) if side > 0 else (h4["sh"] < h4["sh_prev"])
    beyond = (h1["close"] > h1["sh"]) if side > 0 else (h1["close"] < h1["sl"])
    struct = _pts(hl, 5) + _pts(beyond, 5)
    fund_ok = np.where(np.isnan(funding), True, ~crowd)
    fund_fav = np.where(np.isnan(funding), False, (funding * s) < 0)
    fut = _pts(fund_ok, 8) + _pts(fund_fav, 4) + (3.0 if rank <= 30 else 0.0)
    score = trend + setup * (20.0 / 20.0) + trig + vol + struct + fut
    trigger = np.nan_to_num(brk.astype(float)) > 0
    warm = np.isfinite(h4["ema200"]) & np.isfinite(h1["atr"]) & np.isfinite(h1["ema20"]) & np.isfinite(h4["adx"]) & np.isfinite(h1["rvol"])
    hard = hard & warm
    cls = _classify(score, hard)
    return {"score": score, "cls": cls, "trigger": trigger, "dist": dist, "valid": hard & trigger,
            "parts": {"trend": trend, "setup": setup, "trigger": trig, "volume": vol, "structure": struct, "futures": fut}}


STRATEGIES = {"scalp": scalp, "swing": swing}
