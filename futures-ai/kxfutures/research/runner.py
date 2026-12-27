"""Run Strategy V1 and its baselines over cached history for one evaluation period."""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np

from . import panel as pn
from . import portfolio, sim, v1
from .data import load

WARMUP_DAYS = 35
DAY = 86_400_000
SPLITS = (0.50, 0.25, 0.25)          # development / validation / final
PERIODS = {"dev": 0, "val": 1, "final": 2}
COOLDOWN = {"scalp": 6, "swing": 12}


def load_universe(folder: Path, max_symbols: int = 60):
    files = sorted(folder.glob("*.npz"))
    data = {}
    for f in files:
        c, ft, fr = load(f)
        data[c.symbol] = (c, ft, fr)
    # rank by average quote volume over the whole sample (static, applied to slippage tiers)
    order = sorted(data, key=lambda s: -float(np.mean(data[s][0].quote_volume)))[:max_symbols]
    return {s: data[s] for s in order}, {s: i + 1 for i, s in enumerate(order)}


def windows(data: dict) -> tuple[int, int, list[tuple[int, int]]]:
    t0 = max(int(c.ts[0]) for c, _, _ in data.values()) + WARMUP_DAYS * DAY
    t1 = min(int(c.ts[-1]) for c, _, _ in data.values())
    edges = np.cumsum((0,) + SPLITS) * (t1 - t0) + t0
    return t0, t1, [(int(edges[i]), int(edges[i + 1])) for i in range(3)]


def _cost_pct(rank: int) -> float:
    return 2 * (sim.FEE_TAKER + sim.slippage(rank))


def symbol_panel(c, ft, fr):
    P = pn.build(c)
    rate, fmask = pn.funding_series(c, ft, fr)
    return P, rate, fmask


def v1_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, min_cls=v1.WEAK) -> list[dict]:
    fn = v1.STRATEGIES[mode]
    cost = _cost_pct(rank)
    L = fn(P, rate, +1, rank, cost)
    S = fn(P, rate, -1, rank, cost)
    use_l = L["valid"] & (L["cls"] >= min_cls)
    use_s = S["valid"] & (S["cls"] >= min_cls)
    both = use_l & use_s
    pick_long = use_l & (~use_s | (L["score"] >= S["score"]))
    cand = (use_l | use_s) & (P["T"] >= lo) & (P["T"] < hi)
    out, busy = [], -1
    n = len(c)
    for i in np.flatnonzero(cand):
        if i <= busy or i + 1 >= n:
            continue
        side = 1 if pick_long[i] else -1
        src = L if side > 0 else S
        res = sim.simulate(c.open, c.high, c.low, c.close, rate, fmask, i + 1, side, float(src["dist"][i]), mode, rank)
        if res is None:
            continue
        busy = res.exit_i + COOLDOWN[mode]
        out.append({"symbol": sym, "mode": mode, "side": side, "i": int(i), "t_in": int(c.ts[i + 1]),
                    "t_out": int(c.ts[res.exit_i] + 300_000), "score": float(src["score"][i]),
                    "cls": int(src["cls"][i]), "dist_pct": float(src["dist"][i] / c.close[i] * 100), "rank": rank,
                    "r": res.r, "gross": res.gross_r, "fee": res.fee_r, "slip": res.slip_r, "fund": res.funding_r,
                    "outcome": res.outcome, "mfe": res.mfe_r, "mae": res.mae_r, "hold": res.hold_bars})
    return out


def plain_eligibility(P, rate, rank, mode):
    """Bars where a plain ATR-stop trade would be allowed: same liquidity/volatility/cost-awareness filters, no signal."""
    cost = _cost_pct(rank)
    if mode == "scalp":
        atr, ref = P["15m"]["atr"], P["15m"]["close"]
        mult, ok_time = 1.5, np.ones(len(rate), bool)
        vol_ok = (atr / ref * 100 >= 0.15) & (atr / ref * 100 <= 3.0)
    else:
        atr, ref = P["1h"]["atr"], P["1h"]["close"]
        mult, ok_time = 2.0, P["on_hour"]
        vol_ok = (atr / ref * 100 >= 0.3) & (atr / ref * 100 <= 5.0)
    dist = mult * atr
    ok = np.isfinite(dist) & vol_ok & (dist / P["5m"]["close"] >= v1.MIN_STOP_TO_COST * cost) & ok_time & np.isfinite(P["4h"]["ema200"])
    return ok, dist


def baseline_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, picks):
    """picks: list of (i, side). Sequential, no overlap, same exits and costs as V1."""
    ok, dist = plain_eligibility(P, rate, rank, mode)
    out, busy = [], -1
    for i, side in sorted(picks):
        if i <= busy or i + 1 >= len(c) or not ok[i]:
            continue
        res = sim.simulate(c.open, c.high, c.low, c.close, rate, fmask, i + 1, side, float(dist[i]), mode, rank)
        if res is None:
            continue
        busy = res.exit_i + COOLDOWN[mode]
        out.append({"r": res.r, "t_in": int(c.ts[i + 1]), "t_out": int(c.ts[res.exit_i] + 300_000)})
    return out


def ema_cross_picks(P, rate, rank, mode, lo, hi):
    ok, _ = plain_eligibility(P, rate, rank, mode)
    tf = "15m" if mode == "scalp" else "1h"
    diff = P[tf]["ema20"] - P[tf]["ema50"]
    sgn = np.sign(diff)
    prev = np.r_[np.nan, sgn[:-1]]
    cross = np.isfinite(sgn) & np.isfinite(prev) & (sgn != prev) & (sgn != 0)
    if mode == "swing":
        cross &= np.nan_to_num(P["1h"]["adx"]) >= 20
    idx = np.flatnonzero(cross & ok & (P["T"] >= lo) & (P["T"] < hi))
    return [(int(i), int(sgn[i])) for i in idx]


def summarize(trades: list[dict]) -> dict:
    if not trades:
        return {"trades": 0}
    r = np.array([t["r"] for t in trades])
    s = portfolio.stats(r)
    s["gross_avg_r"] = round(float(np.mean([t["gross"] for t in trades])), 3)
    s["avg_fee_r"] = round(float(np.mean([t["fee"] for t in trades])), 3)
    s["avg_slip_r"] = round(float(np.mean([t["slip"] for t in trades])), 3)
    s["avg_funding_r"] = round(float(np.mean([t["fund"] for t in trades])), 3)
    s["avg_mfe_r"] = round(float(np.mean([t["mfe"] for t in trades])), 2)
    s["avg_mae_r"] = round(float(np.mean([t["mae"] for t in trades])), 2)
    s["avg_stop_pct"] = round(float(np.mean([t["dist_pct"] for t in trades])), 2)
    s["avg_hold_hours"] = round(float(np.mean([t["hold"] for t in trades])) * 5 / 60, 1)
    return s


def run(folder: Path, period: str, draws: int = 15, seed: int = 7, final_ok: bool = False, min_symbols: int = 20) -> dict:
    if period == "final" and not final_ok:
        raise SystemExit("The final period is sealed. It is run once, after V1 is frozen, with --final.")
    data, ranks = load_universe(folder)
    if len(data) < min_symbols:
        raise SystemExit(f"only {len(data)} symbols with usable data: refusing to report a result")
    t0, t1, wins = windows(data)
    lo, hi = wins[PERIODS[period]]
    rep = {"period": period, "window_days": round((hi - lo) / DAY, 1), "symbols": len(data), "window_ms": [lo, hi],
           "sealed_windows_not_touched": [k for k in PERIODS if k != period and k != "dev"] if period == "dev" else []}
    rng = np.random.default_rng(seed)
    per_mode = {m: [] for m in ("scalp", "swing")}
    base = {m: {"random": [[] for _ in range(draws)], "long": [[] for _ in range(draws)], "short": [[] for _ in range(draws)], "ema_cross": []}
            for m in per_mode}
    counts = {}
    for sym, (c, ft, fr) in data.items():
        P, rate, fmask = symbol_panel(c, ft, fr)
        rank = ranks[sym]
        for mode in per_mode:
            tr = v1_trades(sym, c, P, rate, fmask, rank, mode, lo, hi)
            per_mode[mode] += tr
            elig, _ = plain_eligibility(P, rate, rank, mode)
            pool = np.flatnonzero(elig & (P["T"] >= lo) & (P["T"] < hi))
            k = len(tr)
            if k and len(pool):
                for d in range(draws):
                    idx = rng.choice(pool, size=min(k * 2, len(pool)), replace=False)  # oversample: overlaps are dropped
                    sides = rng.choice([-1, 1], size=len(idx))
                    base[mode]["random"][d] += baseline_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, list(zip(idx[:k * 2], sides)))[:k]
                    base[mode]["long"][d] += baseline_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, [(i, 1) for i in idx])[:k]
                    base[mode]["short"][d] += baseline_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, [(i, -1) for i in idx])[:k]
            base[mode]["ema_cross"] += baseline_trades(sym, c, P, rate, fmask, rank, mode, lo, hi, ema_cross_picks(P, rate, rank, mode, lo, hi))
        counts[sym] = rank
    rep["modes"] = {}
    for mode, trades in per_mode.items():
        weak = trades
        strong = [t for t in trades if t["cls"] >= v1.STRONG]
        block = {"all_weak_plus": summarize(weak), "strong_only": summarize(strong),
                 "by_side": {"LONG": summarize([t for t in weak if t["side"] > 0]), "SHORT": summarize([t for t in weak if t["side"] < 0])},
                 "by_rank": {"top10": summarize([t for t in weak if t["rank"] <= 10]),
                             "11_30": summarize([t for t in weak if 10 < t["rank"] <= 30]),
                             "31_plus": summarize([t for t in weak if t["rank"] > 30])},
                 "by_outcome": {}, "portfolio_weak_plus": portfolio.replay(weak),
                 "portfolio_strong_only": portfolio.replay(strong)}
        for o in sorted({t["outcome"] for t in weak}):
            block["by_outcome"][o] = {"n": sum(1 for t in weak if t["outcome"] == o),
                                      "avg_r": round(float(np.mean([t["r"] for t in weak if t["outcome"] == o])), 2)}
        b = {}
        for name in ("random", "long", "short"):
            avgs = [float(np.mean([t["r"] for t in d])) for d in base[mode][name] if d]
            b[name] = {"draws": len(avgs), "mean_of_avg_r": round(float(np.mean(avgs)), 3) if avgs else None,
                       "p5_p95_avg_r": [round(float(np.percentile(avgs, 5)), 3), round(float(np.percentile(avgs, 95)), 3)] if avgs else None,
                       "avg_trades": round(float(np.mean([len(d) for d in base[mode][name]])), 0)}
        b["ema_cross"] = summarize([{**t, "gross": 0, "fee": 0, "slip": 0, "fund": 0, "mfe": 0, "mae": 0, "dist_pct": 0, "hold": 0} for t in base[mode]["ema_cross"]])
        if b["random"]["draws"]:
            rnd = [float(np.mean([t["r"] for t in d])) for d in base[mode]["random"] if d]
            v = block["all_weak_plus"].get("avg_r")
            b["v1_percentile_vs_random_direction"] = round(float(np.mean([x < v for x in rnd])) * 100, 0) if v is not None else None
        block["baselines"] = b
        rep["modes"][mode] = block
    return rep


def write(rep: dict, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(rep, indent=1))
