"""Scalping and swing scoring engines. Signal-only: nothing here places orders.

Each engine scores a LONG and a SHORT candidate 0-100 from weighted components, applies mandatory rejection
filters, and builds entry / stop / targets from ATR and market structure. The higher valid side is reported.
"""
from __future__ import annotations

from dataclasses import dataclass, field

from .features import TF
from .risk import MIN_RR, reward_risk

WEIGHTS = {
    "scalp": {"trend": 20, "momentum": 15, "volume": 20, "structure": 15, "futures": 15, "entry": 15},
    "swing": {"trend": 25, "momentum": 15, "volume": 15, "structure": 20, "futures": 10, "entry": 15},
}
TIMEFRAMES = {"scalp": ("5m", "15m", "1h"), "swing": ("1h", "4h", "4h")}  # entry, mid, high
MIN_QUOTE_VOLUME = 5_000_000
MAX_SPREAD_PCT = 0.10


def label(score: float) -> str:
    if score < 60: return "NO TRADE"
    if score < 70: return "WATCHLIST"
    if score < 80: return "POTENTIAL"
    if score < 90: return "STRONG"
    return "VERY STRONG"


@dataclass
class Context:
    quote_volume24h: float
    spread_pct: float | None
    funding: float | None
    open_interest: float | None
    book_imbalance: float | None   # (bid depth - ask depth) / total, -1..1


@dataclass
class Result:
    direction: str
    mode: str
    score: float
    label: str
    components: dict
    entry: float | None = None
    stop: float | None = None
    targets: list = field(default_factory=list)
    rr: float | None = None
    rejections: list = field(default_factory=list)
    reasons: list = field(default_factory=list)


def _clip(x, lo=0.0, hi=1.0):
    return max(lo, min(hi, x))


def _sgn(direction):
    return 1.0 if direction == "LONG" else -1.0


def _components(d: str, e: TF, m: TF, hi: TF, ctx: Context) -> tuple[dict, list]:
    s = _sgn(d)
    why = []
    # trend
    t = 0.0
    t += 0.35 * (1 if s * (hi.ema20 - hi.ema50) > 0 and s * (hi.close - hi.ema50) > 0 else 0)
    t += 0.30 * (1 if s * (m.ema20 - m.ema50) > 0 and s * (m.close - m.ema50) > 0 else 0)
    t += 0.15 * _clip((m.adx - 15) / 15)
    t += 0.20 * (1 if s * (e.ema20 - e.ema50) > 0 else 0)
    if t >= .7: why.append("trend aligned across timeframes")
    # momentum
    rsi = e.rsi if d == "LONG" else 100 - e.rsi
    r = 1.0 if 50 <= rsi <= 68 else 0.6 if 68 < rsi <= 78 else 0.3 if 45 <= rsi < 50 else 0.0
    hist_ok = s * e.macd_hist > 0
    rising = s * (e.macd_hist - e.macd_hist_prev) > 0
    mo = 0.5 * r + 0.3 * hist_ok + 0.2 * rising
    if mo >= .7: why.append("momentum confirming")
    # volume
    vol = 0.6 * _clip(e.rvol / 2.0) + 0.4 * _clip(0.5 + s * e.obv_slope)
    if e.rvol >= 1.5: why.append(f"relative volume {e.rvol:.1f}x")
    # structure
    st = 0.5 * (e.structure_trend == ("UP" if d == "LONG" else "DOWN")) + \
        0.2 * (m.structure_trend == ("UP" if d == "LONG" else "DOWN"))
    ev = e.last_event
    if ev and ev[0] <= 20 and ev[1].endswith("UP" if d == "LONG" else "DOWN"):
        st += 0.3
        why.append(f"{ev[1].replace('_', ' ')} {ev[0]} bars ago")
    # futures
    f = 0.0
    if ctx.funding is not None:
        crowded = s * ctx.funding  # positive funding with a long = crowded
        f += 0.35 * (1 if crowded < 0.0003 else 0.4 if crowded < 0.001 else 0)
    else:
        f += 0.15
    if ctx.spread_pct is not None:
        f += 0.25 * _clip(1 - ctx.spread_pct / MAX_SPREAD_PCT)
    if ctx.book_imbalance is not None:
        f += 0.25 * _clip(0.5 + s * ctx.book_imbalance)
    else:
        f += 0.1
    if ctx.open_interest is not None:
        f += 0.15
    # entry quality / volatility
    ext = s * (e.close - e.ema20) / e.atr if e.atr > 0 else 9
    q = 0.5 * (1 if -0.5 <= ext <= 1.5 else 0.4 if ext <= 2.5 else 0) + \
        0.3 * (1 if 0.15 <= e.atr_pct <= 2.5 else 0.3) + 0.2 * (1 if s * (e.close - e.vwap) > 0 else 0)
    comp = {"trend": t, "momentum": mo, "volume": vol, "structure": _clip(st), "futures": f, "entry": q}
    return comp, why


def _plan(d: str, mode: str, e: TF, m: TF) -> tuple[dict | None, str | None]:
    """Entry at the last close; stop beyond the latest swing or 1.2 ATR; targets 1.5R / 2.5R / 4R."""
    s = _sgn(d)
    entry = e.close
    atr = e.atr
    k = 1.2 if mode == "scalp" else 1.5
    if d == "LONG":
        base = entry - k * atr
        stop = min(base, (e.swing_low - 0.2 * atr)) if e.swing_low and e.swing_low < entry else base
    else:
        base = entry + k * atr
        stop = max(base, (e.swing_high + 0.2 * atr)) if e.swing_high and e.swing_high > entry else base
    risk = abs(entry - stop)
    if risk <= 0:
        return None, "no valid stop"
    if risk > 3.0 * atr:
        return None, "stop too far (more than 3 ATR)"
    targets = [entry + s * risk * x for x in (1.5, 2.5, 4.0)]
    # a strong opposing level before 2R makes the trade unattractive
    for price, touches in e.levels + m.levels:
        if touches >= 2 and s * (price - entry) > 0 and s * (price - entry) < 2.0 * risk:
            return None, "blocked by nearby support/resistance before 2R"
    return {"entry": entry, "stop": stop, "targets": targets,
            "rr": reward_risk(entry, stop, targets[1], d)}, None


def evaluate(mode: str, tfs: dict[str, TF], ctx: Context) -> Result:
    """Return the better valid side for this symbol; if neither is valid, the stronger side with its rejections."""
    names = TIMEFRAMES[mode]
    e, m, hi = tfs[names[0]], tfs[names[1]], tfs[names[2]]
    w = WEIGHTS[mode]
    best = None
    for d in ("LONG", "SHORT"):
        comp, why = _components(d, e, m, hi, ctx)
        score = round(sum(w[k] * comp[k] for k in w), 1)
        rej = []
        if ctx.quote_volume24h < MIN_QUOTE_VOLUME: rej.append("24h volume too low")
        if ctx.spread_pct is not None and ctx.spread_pct > MAX_SPREAD_PCT: rej.append("spread too wide")
        if not (0.1 <= e.atr_pct <= 4.0): rej.append("volatility outside tradable range")
        if e.rvol < 0.8: rej.append("relative volume too low")
        if _sgn(d) * (hi.close - hi.ema50) < 0 and hi.adx > 25: rej.append("against strong higher-timeframe trend")
        if e.atr > 0 and abs(e.close - e.ema20) > 3 * e.atr: rej.append("price overextended from EMA20")
        plan, perr = _plan(d, mode, e, m)
        if perr: rej.append(perr)
        elif plan["rr"] < MIN_RR: rej.append(f"reward:risk {plan['rr']:.2f} below {MIN_RR}")
        sc = score if not rej else min(score, 59.0)
        r = Result(d, mode, sc, label(sc), {k: round(w[k] * comp[k], 1) for k in w}, rejections=rej,
                   reasons=why, **({"entry": plan["entry"], "stop": plan["stop"], "targets": plan["targets"],
                                    "rr": round(plan["rr"], 2)} if plan else {}))
        r.raw_score = score  # type: ignore[attr-defined]
        if best is None or (sc, score) > (best.score, best.raw_score):  # type: ignore[attr-defined]
            best = r
    return best
