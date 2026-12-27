"""Strategy V2 evaluation: swing-only, Bitcoin-relative-strength gate. Rules are fixed in docs/STRATEGY_V2_PREREGISTRATION.md."""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
import pandas as pd

from . import panel as pn
from . import portfolio, runner, sim, v1
from ..history import resample

EXCLUDE = {"NVDAUSDT", "MSTRUSDT", "SOXSUSDT", "SOXLUSDT", "SNDKUSDT", "SKHYNIXUSDT", "MUUSDT", "CLUSDT", "XAUUSDT",
           "SPCXUSDT", "KORUUSDT", "ANTHROPICUSDT"}
BENCH = "BTCUSDT"
ROC_BARS_5M = 20 * 48          # 20 four-hour bars expressed in 5-minute bars
RANK_CUT = 0.30
MIN_CROSS = 20
RESULTS = Path(__file__).resolve().parents[2] / "results" / "v2"


def _h4_close_mapped(c5, T):
    c4 = resample(c5, "4h")
    idx = np.searchsorted(c4.ts + pn.SPAN["4h"], T, side="right") - 1
    return pn._map(c4.close, idx)


def _align(ref_ts, ref_arr, ts):
    """Values of ref_arr at the timestamps `ts` (NaN where the reference has no bar at that exact time)."""
    j = np.searchsorted(ref_ts, ts)
    j = np.clip(j, 0, len(ref_ts) - 1)
    out = np.where(ref_ts[j] == ts, ref_arr[j], np.nan)
    return out


def relative_strength(data: dict):
    """Returns per-symbol (roc, rank, btc_up) arrays on each symbol's own 5m grid."""
    btc_c = data[BENCH][0]
    Pb = pn.build(btc_c)
    btc_close4, btc_ema50 = Pb["4h"]["close"], Pb["4h"]["ema50"]
    roc, series = {}, {}
    for sym, (c, _, _) in data.items():
        if sym == BENCH or sym in EXCLUDE:
            continue
        T = c.ts + pn.SPAN["5m"]
        a4 = _h4_close_mapped(c, T)
        b4 = _align(btc_c.ts, btc_close4, c.ts)
        rs = a4 / b4
        r = np.full(len(rs), np.nan)
        r[ROC_BARS_5M:] = rs[ROC_BARS_5M:] / rs[:-ROC_BARS_5M] - 1
        roc[sym] = r
        hour = (T % pn.SPAN["1h"]) == 0
        series[sym] = pd.Series(r[hour], index=T[hour])
    df = pd.DataFrame(series)
    cnt = df.notna().sum(axis=1)
    rank = df.rank(axis=1, pct=True)
    rank[cnt < MIN_CROSS] = np.nan
    out = {}
    for sym, (c, _, _) in data.items():
        if sym not in roc:
            continue
        T = c.ts + pn.SPAN["5m"]
        rk = rank[sym].reindex(T).to_numpy()
        up = _align(btc_c.ts, btc_close4, c.ts) > _align(btc_c.ts, btc_ema50, c.ts)
        down = _align(btc_c.ts, btc_close4, c.ts) < _align(btc_c.ts, btc_ema50, c.ts)
        out[sym] = (roc[sym], rk, up, down)
    return out


def v2_trades(sym, c, P, rate, fmask, rk, rsinfo, lo, hi):
    roc, rank, btc_up, btc_down = rsinfo
    rk_rank = rk
    cost = runner._cost_pct(rk_rank)
    L = v1.swing(P, rate, +1, rk_rank, cost)
    S = v1.swing(P, rate, -1, rk_rank, cost)
    with np.errstate(invalid="ignore"):
        use_l = L["valid"] & (L["cls"] >= v1.WEAK) & (roc > 0) & (rank >= 1 - RANK_CUT) & btc_up
        use_s = S["valid"] & (S["cls"] >= v1.WEAK) & (roc < 0) & (rank <= RANK_CUT) & btc_down
    pick_long = use_l & (~use_s | (L["score"] >= S["score"]))
    cand = (use_l | use_s) & (P["T"] >= lo) & (P["T"] < hi)
    out, busy, n = [], -1, len(c)
    for i in np.flatnonzero(cand):
        if i <= busy or i + 1 >= n:
            continue
        side = 1 if pick_long[i] else -1
        src = L if side > 0 else S
        res = sim.simulate(c.open, c.high, c.low, c.close, rate, fmask, i + 1, side, float(src["dist"][i]), "swing", rk_rank)
        if res is None:
            continue
        busy = res.exit_i + runner.COOLDOWN["swing"]
        out.append({"symbol": sym, "mode": "swing", "side": side, "i": int(i), "t_in": int(c.ts[i + 1]),
                    "t_out": int(c.ts[res.exit_i] + 300_000), "score": float(src["score"][i]), "cls": int(src["cls"][i]),
                    "dist_pct": float(src["dist"][i] / c.close[i] * 100), "rank": rk_rank, "r": res.r, "gross": res.gross_r,
                    "fee": res.fee_r, "slip": res.slip_r, "fund": res.funding_r, "outcome": res.outcome, "mfe": res.mfe_r,
                    "mae": res.mae_r, "hold": res.hold_bars})
    return out


def _pct_above(v, draws, q):
    return bool(v > np.percentile(draws, q)) if draws else False


def gates(period: str, rep: dict) -> dict:
    s = rep["v2"]["overall"]
    n, avg = s.get("trades", 0), s.get("avg_r")
    b = rep["baselines"]["matched_random_timing"]
    draws = b["draw_avgs"]
    g = {}
    if period == "dev":
        g["n_at_least_100"] = n >= 100
        g["net_avg_r_above_0"] = avg is not None and avg > 0
        g["above_90th_pct_of_matched_baseline"] = avg is not None and _pct_above(avg, draws, 90)
        verdict = "PASS_STAGE1" if all(g.values()) else "FAIL"
    elif period == "val":
        g["n_at_least_80"] = n >= 80
        g["net_avg_r_at_least_0.05"] = avg is not None and avg >= 0.05
        g["above_95th_pct_of_matched_baseline"] = avg is not None and _pct_above(avg, draws, 95)
        p = rep["v2"]["portfolio"]
        g["portfolio_return_positive_and_drawdown_under_10pct"] = p["return_pct"] > 0 and p["max_drawdown_pct"] < 10
        sides = rep["v2"]["by_side"]
        side_ok = []
        for k in ("LONG", "SHORT"):
            t = sides[k]
            side_ok.append(True if t.get("trades", 0) < 20 else t["avg_r"] > -0.05)
        g["each_side_above_minus_0.05_or_insufficient"] = all(side_ok)
        g["still_positive_after_removing_top3_coins"] = rep["v2"]["avg_r_without_top3_coins"] is not None and rep["v2"]["avg_r_without_top3_coins"] > 0
        g["still_positive_with_double_slippage"] = rep["v2"]["avg_r_double_slippage"] is not None and rep["v2"]["avg_r_double_slippage"] > 0
        verdict = "PASS" if all(g.values()) else "FAIL"
    else:
        g["n_at_least_50"] = n >= 50
        g["net_avg_r_above_0"] = avg is not None and avg > 0
        g["above_90th_pct_of_matched_baseline"] = avg is not None and _pct_above(avg, draws, 90)
        p = rep["v2"]["portfolio"]
        g["portfolio_return_positive_and_drawdown_under_10pct"] = p["return_pct"] > 0 and p["max_drawdown_pct"] < 10
        verdict = "PASS" if all(g.values()) else "FAIL"
    return {"gates": {k: bool(v) for k, v in g.items()}, "verdict": verdict}


def _stage_guard(period: str):
    if period == "val":
        f = RESULTS / "dev_result.json"
        if not f.exists() or json.loads(f.read_text()).get("verdict") != "PASS_STAGE1":
            raise SystemExit("Validation is locked: the Development gate has not been passed (results/v2/dev_result.json).")
    if period == "final":
        f = RESULTS / "val_result.json"
        if not f.exists() or json.loads(f.read_text()).get("verdict") != "PASS":
            raise SystemExit("Final is sealed: Validation has not been passed (results/v2/val_result.json).")
        if (RESULTS / "final_result.json").exists():
            raise SystemExit("Final was already run once. It cannot be run again.")
    if (RESULTS / f"{period}_result.json").exists():
        raise SystemExit(f"{period} was already run once for V2. No reruns: results/v2/{period}_result.json exists.")


def run(folder: Path, period: str, draws: int = 20, seed: int = 11, min_symbols: int = 20, enforce_guard: bool = True) -> dict:
    if enforce_guard:
        _stage_guard(period)
    data, ranks = runner.load_universe(folder)
    if len(data) < min_symbols or BENCH not in data:
        raise SystemExit("not enough usable symbols (or BTC missing): refusing to report")
    t0, t1, wins = runner.windows(data)
    lo, hi = wins[runner.PERIODS[period]]
    rs = relative_strength(data)
    rng = np.random.default_rng(seed)
    trades, v1sw, matched, longs, shorts = [], [], [[] for _ in range(draws)], [[] for _ in range(draws)], [[] for _ in range(draws)]
    for sym, (c, ft, fr) in data.items():
        if sym not in rs:
            continue
        P, rate, fmask = runner.symbol_panel(c, ft, fr)
        rank = ranks[sym]
        tr = v2_trades(sym, c, P, rate, fmask, rank, rs[sym], lo, hi)
        trades += tr
        v1sw += runner.v1_trades(sym, c, P, rate, fmask, rank, "swing", lo, hi)
        elig, _ = runner.plain_eligibility(P, rate, rank, "swing")
        pool = np.flatnonzero(elig & (P["T"] >= lo) & (P["T"] < hi))
        nl, ns = sum(1 for t in tr if t["side"] > 0), sum(1 for t in tr if t["side"] < 0)
        if len(pool) and (nl or ns):
            for d in range(draws):
                pl = rng.choice(pool, size=min(nl, len(pool)), replace=False) if nl else []
                ps = rng.choice(pool, size=min(ns, len(pool)), replace=False) if ns else []
                picks = [(int(i), 1) for i in pl] + [(int(i), -1) for i in ps]
                matched[d] += runner.baseline_trades(sym, c, P, rate, fmask, rank, "swing", lo, hi, picks)
                k = nl + ns
                pa = rng.choice(pool, size=min(k, len(pool)), replace=False)
                longs[d] += runner.baseline_trades(sym, c, P, rate, fmask, rank, "swing", lo, hi, [(int(i), 1) for i in pa])
                shorts[d] += runner.baseline_trades(sym, c, P, rate, fmask, rank, "swing", lo, hi, [(int(i), -1) for i in pa])
        del P
    def avg(d):
        return float(np.mean([t["r"] for t in d])) if d else float("nan")
    m_draws = [avg(d) for d in matched if d]
    by_coin = {}
    for t in trades:
        by_coin[t["symbol"]] = by_coin.get(t["symbol"], 0.0) + t["r"]
    top3 = sorted(by_coin, key=lambda k: -by_coin[k])[:3]
    rest = [t["r"] for t in trades if t["symbol"] not in top3]
    rep = {"period": period, "window_days": round((hi - lo) / runner.DAY, 1), "window_ms": [lo, hi], "alt_coins": len(rs),
           "preregistration": "docs/STRATEGY_V2_PREREGISTRATION.md",
           "v2": {"overall": runner.summarize(trades),
                  "by_side": {"LONG": runner.summarize([t for t in trades if t["side"] > 0]),
                              "SHORT": runner.summarize([t for t in trades if t["side"] < 0])},
                  "portfolio": portfolio.replay(trades), "top3_coins_by_total_r": top3,
                  "avg_r_without_top3_coins": round(float(np.mean(rest)), 3) if rest else None,
                  "avg_r_double_slippage": round(float(np.mean([t["r"] - t["slip"] for t in trades])), 3) if trades else None,
                  "coins_traded": len(by_coin)},
           "baselines": {"matched_random_timing": {"draws": len(m_draws), "draw_avgs": [round(x, 4) for x in m_draws],
                                                   "mean": round(float(np.mean(m_draws)), 3) if m_draws else None,
                                                   "p5_p50_p90_p95": [round(float(np.percentile(m_draws, q)), 3) for q in (5, 50, 90, 95)] if m_draws else None},
                         "v1_swing_same_coins": runner.summarize(v1sw),
                         "always_long_random_times": {"mean_of_avg_r": round(float(np.nanmean([avg(d) for d in longs if d])), 3)},
                         "always_short_random_times": {"mean_of_avg_r": round(float(np.nanmean([avg(d) for d in shorts if d])), 3)}}}
    rep.update(gates(period, rep))
    rep["trades"] = [{k: (round(v, 4) if isinstance(v, float) else v) for k, v in t.items() if k in ("symbol", "side", "t_in", "t_out", "score", "r", "gross", "slip", "outcome")} for t in trades]
    return rep
