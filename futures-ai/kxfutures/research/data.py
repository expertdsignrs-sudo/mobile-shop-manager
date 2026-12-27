"""Download and cache 5-minute history plus funding history for the research universe."""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np

from ..history import download_5m
from ..market import Candles, DataError
from ..okx import OkxExchange


def save(c: Candles, funding: list[tuple[int, float]], folder: Path) -> None:
    folder.mkdir(parents=True, exist_ok=True)
    np.savez_compressed(folder / f"{c.symbol}.npz", ts=c.ts, o=c.open, h=c.high, l=c.low, c=c.close, v=c.volume,
                        q=c.quote_volume, f_ts=np.array([t for t, _ in funding], dtype=np.int64),
                        f_rate=np.array([r for _, r in funding], dtype=float))


def load(path: Path) -> tuple[Candles, np.ndarray, np.ndarray]:
    z = np.load(path)
    sym = path.stem
    return (Candles(sym, "5m", z["ts"], z["o"], z["h"], z["l"], z["c"], z["v"], z["q"]), z["f_ts"], z["f_rate"])


def plan_universe(ex: OkxExchange, n: int = 60) -> list[str]:
    ex.instruments()
    tk = ex.tickers()
    return [s for s, _ in sorted(tk.items(), key=lambda kv: -kv[1]["quote_volume24h"])][:n + 25]


def fetch_symbol(ex: OkxExchange, symbol: str, days: int, folder: Path, min_days: float) -> dict:
    """Download one symbol. Returns a status row; symbols with too little history are dropped (data-quality rule)."""
    try:
        c = download_5m(ex, symbol, days)
    except DataError as e:
        return {"symbol": symbol, "ok": False, "reason": str(e)[:120]}
    span = (c.ts[-1] - c.ts[0]) / 86_400_000
    gaps = int((np.diff(c.ts) != 300_000).sum())
    if span < min_days:
        return {"symbol": symbol, "ok": False, "reason": f"only {span:.0f} days of history"}
    if gaps > 0.002 * len(c):
        return {"symbol": symbol, "ok": False, "reason": f"{gaps} gaps in candles"}
    try:
        f = ex.funding_history(symbol)
    except DataError:
        f = []
    save(c, f, folder)
    return {"symbol": symbol, "ok": True, "bars": len(c), "days": round(span, 1), "gaps": gaps, "funding_points": len(f)}


def write_status(rows: list[dict], path: Path) -> None:
    path.write_text(json.dumps(rows, indent=1))
