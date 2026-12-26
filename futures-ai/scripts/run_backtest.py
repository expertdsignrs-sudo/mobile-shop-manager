"""Backtest the scalp and swing engines on real OKX history.
Usage (from futures-ai/): python scripts/run_backtest.py [days=90] [symbols=12] [out=backtest.json]
The first 35 days of every download are warm-up (the 4h EMA200 needs it); results cover the rest."""
import json
import sys
import time
from concurrent.futures import ProcessPoolExecutor

sys.path.insert(0, ".")
from kxfutures import backtest as bt  # noqa: E402
from kxfutures.history import download_5m  # noqa: E402
from kxfutures.market import DataError  # noqa: E402
from kxfutures.okx import OkxExchange  # noqa: E402

import os  # noqa: E402

if os.environ.get("NO_COSTS") == "1":   # diagnostic only: shows how much of the result is trading costs
    bt.FEE = bt.SLIP = bt.FUNDING_PER_8H = 0.0

WARMUP_DAYS = 35
DAY = 86_400_000


def work(args):
    sym, days = args
    ex = OkxExchange()
    ex.instruments()
    try:
        c5 = download_5m(ex, sym, days)
    except DataError as e:
        return sym, None, str(e)
    start = int(c5.ts[0]) + WARMUP_DAYS * DAY
    out = []
    for mode in ("scalp", "swing"):
        out += bt.run_symbol(c5, mode, start, 60.0)
    return sym, [t.__dict__ for t in out], (int(c5.ts[0]), int(c5.ts[-1]), start)


def main():
    days = int(sys.argv[1]) if len(sys.argv) > 1 else 90
    n = int(sys.argv[2]) if len(sys.argv) > 2 else 12
    out_path = sys.argv[3] if len(sys.argv) > 3 else "backtest.json"
    ex = OkxExchange()
    ex.instruments()
    tk = ex.tickers()
    syms = [s for s, _ in sorted(tk.items(), key=lambda kv: -kv[1]["quote_volume24h"])][:n]
    print("symbols:", syms, flush=True)
    t0 = time.time()
    with ProcessPoolExecutor(2) as pool:
        res = list(pool.map(work, [(s, days) for s in syms]))
    trades, used, notes = [], [], []
    starts = []
    for sym, tr, meta in res:
        if tr is None:
            notes.append(f"{sym}: {meta}")
            continue
        used.append(sym)
        starts.append(meta)
        trades += [bt.Trade(**t) for t in tr]
    if not trades:
        print("no trades", notes)
        sys.exit(1)
    t_start = max(m[2] for m in starts)
    t_end = min(m[1] for m in starts)
    trades = [t for t in trades if t_start <= t.opened <= t_end]
    report = {"days_requested": days, "symbols": used, "notes": notes,
              "test_window_days": round((t_end - t_start) / DAY, 1), "no_costs_diagnostic": os.environ.get("NO_COSTS") == "1", "assumptions": {
                  "fee_per_side": bt.FEE, "slippage_per_side": bt.SLIP, "funding_per_8h": bt.FUNDING_PER_8H,
                  "futures_component": "neutral (order book, open interest and funding history are not free)"}}
    for mode in ("scalp", "swing", "all"):
        sel = [t for t in trades if mode == "all" or t.mode == mode]
        report[mode] = {"overall": bt.stats(sel),
                        "by_threshold": {th: bt.stats([t for t in sel if t.score >= th]) for th in (60, 70, 80)},
                        "by_direction": {d: bt.stats([t for t in sel if t.direction == d]) for d in ("LONG", "SHORT")},
                        "walk_forward": bt.walk_forward(sel, t_start, t_end)}
    report["runtime_s"] = round(time.time() - t0)
    json.dump(report, open(out_path, "w"), indent=1)
    print(json.dumps(report, indent=1))


if __name__ == "__main__":
    main()
