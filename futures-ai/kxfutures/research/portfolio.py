"""Portfolio replay with the balanced risk rules, plus summary statistics."""
from __future__ import annotations

import numpy as np

RISK_PER_TRADE = 0.005
MAX_OPEN_RISK = 0.015
MAX_DAILY_LOSS = 0.02
MAX_CONSEC_LOSSES = 3
DAY = 86_400_000


def stats(r) -> dict:
    r = np.asarray(r, float)
    n = len(r)
    if n == 0:
        return {"trades": 0}
    eq = np.cumsum(r)
    peak = np.maximum.accumulate(np.r_[0.0, eq])
    dd = float((peak - np.r_[0.0, eq]).max())
    w, lo = r[r > 0], r[r <= 0]
    se = float(r.std(ddof=1) / np.sqrt(n)) if n > 1 else None
    return {"trades": n, "win_rate": round(float((r > 0).mean()), 3), "avg_r": round(float(r.mean()), 3),
            "se_r": round(se, 3) if se is not None else None,
            "ci95_r": [round(float(r.mean() - 1.96 * se), 3), round(float(r.mean() + 1.96 * se), 3)] if se is not None else None,
            "profit_factor": round(float(w.sum() / -lo.sum()), 2) if lo.sum() < 0 else None,
            "total_r": round(float(r.sum()), 1), "max_drawdown_r": round(dd, 1)}


def replay(trades: list[dict], equity: float = 10_000.0) -> dict:
    """trades need: t_in, t_out, r. Applies: 0.5% risk, 1.5% combined open risk, 2% daily loss halt, pause after 3 losses
    until the next UTC day. Trades that the rules would not allow are skipped and counted."""
    eq = equity
    peak = equity
    max_dd = 0.0
    open_: list[tuple[int, float]] = []   # (t_out, risk_cash)
    day, day_pnl, streak, pause_day = None, 0.0, 0, None
    taken = skipped = 0
    skip_reasons = {"open_risk": 0, "daily_loss": 0, "loss_streak": 0}
    pending: list[tuple[int, float]] = []  # (t_out, pnl) settled when time passes
    for t in sorted(trades, key=lambda x: x["t_in"]):
        d = t["t_in"] // DAY
        if d != day:
            day, day_pnl = d, 0.0
            if pause_day is not None and d > pause_day:
                streak, pause_day = 0, None
        # settle trades that closed before this entry
        done = [p for p in pending if p[0] <= t["t_in"]]
        for tout, pnl in sorted(done):
            eq += pnl
            day_pnl += pnl / equity
            streak = streak + 1 if pnl < 0 else 0
            if streak >= MAX_CONSEC_LOSSES:
                pause_day = tout // DAY
            peak = max(peak, eq)
            max_dd = max(max_dd, (peak - eq) / peak)
        pending = [p for p in pending if p[0] > t["t_in"]]
        open_ = [o for o in open_ if o[0] > t["t_in"]]
        if pause_day is not None and d <= pause_day:
            skipped += 1; skip_reasons["loss_streak"] += 1; continue
        if day_pnl <= -MAX_DAILY_LOSS:
            skipped += 1; skip_reasons["daily_loss"] += 1; continue
        if sum(o[1] for o in open_) + RISK_PER_TRADE * eq > MAX_OPEN_RISK * eq + 1e-9:
            skipped += 1; skip_reasons["open_risk"] += 1; continue
        risk_cash = RISK_PER_TRADE * eq
        open_.append((t["t_out"], risk_cash))
        pending.append((t["t_out"], t["r"] * risk_cash))
        taken += 1
    for tout, pnl in sorted(pending):
        eq += pnl
        peak = max(peak, eq)
        max_dd = max(max_dd, (peak - eq) / peak)
    return {"taken": taken, "skipped": skipped, "skip_reasons": skip_reasons,
            "return_pct": round((eq / equity - 1) * 100, 2), "max_drawdown_pct": round(max_dd * 100, 2)}
