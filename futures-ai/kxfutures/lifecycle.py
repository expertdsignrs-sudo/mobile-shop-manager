"""Signal lifecycle: DETECTED -> CONFIRMED -> ACTIVE -> TP1 -> TP2 -> TP3, or STOP LOSS / EXPIRED / INVALIDATED.

Progress is judged from the extreme prices seen since the previous scan (high/low of the candles in between), not
just the last price, so a spike through a level between scans is not missed. Within one scan window the order of a
stop and a target touched in the same bar is unknown; the stop is assumed first (the conservative choice).
"""
from __future__ import annotations

EXPIRY_MS = {"scalp": 6 * 3_600_000, "swing": 48 * 3_600_000}
OPEN = ("DETECTED", "CONFIRMED", "ACTIVE", "TP1", "TP2")  # TP3 and all later states are closed
MIN_SCORE = 60.0
ACTIVATE_R = 0.25


def sid(symbol: str, mode: str, direction: str) -> str:
    return f"{symbol}:{mode}:{direction}"


def new_signal(r, symbol: str, now_ms: int) -> dict:
    return {"id": sid(symbol, r.mode, r.direction), "symbol": symbol, "mode": r.mode, "direction": r.direction,
            "score": r.score, "label": r.label, "components": r.components, "entry": r.entry, "stop": r.stop,
            "targets": r.targets, "rr": r.rr, "reasons": r.reasons, "status": "DETECTED", "first_seen": now_ms,
            "last_seen": now_ms, "scans_seen": 1, "best_r": 0.0}


def _r_multiple(sig: dict, price: float) -> float:
    risk = abs(sig["entry"] - sig["stop"])
    move = price - sig["entry"] if sig["direction"] == "LONG" else sig["entry"] - price
    return move / risk if risk else 0.0


ORDER = ["DETECTED", "CONFIRMED", "ACTIVE", "TP1", "TP2", "TP3"]


def advance(sig: dict, hi: float, lo: float, now_ms: int) -> dict:
    """Move one open signal forward using the highest and lowest price since the last scan."""
    if sig["status"] not in OPEN:
        return sig
    long = sig["direction"] == "LONG"
    rank = ORDER.index(sig["status"])
    stop_hit = lo <= sig["stop"] if long else hi >= sig["stop"]
    if stop_hit:
        sig["status"] = "STOP LOSS" if rank >= 2 else "INVALIDATED"
        sig["closed_at"] = now_ms
        return sig
    best = max(_r_multiple(sig, hi if long else lo), sig.get("best_r", 0.0))
    sig["best_r"] = round(best, 2)
    if rank >= 1:  # targets and activation only count once a second scan has confirmed the signal
        if best >= ACTIVATE_R:
            rank = max(rank, 2)
        reached = 0
        for t in sig["targets"]:
            if (hi >= t) if long else (lo <= t):
                reached += 1
            else:
                break
        if reached and rank >= 2:
            rank = max(rank, 2 + reached)
        sig["status"] = ORDER[rank]
        if rank == 5:
            sig["closed_at"] = now_ms
    if sig["status"] in OPEN and now_ms - sig["first_seen"] > EXPIRY_MS[sig["mode"]]:
        sig["status"] = "EXPIRED"
        sig["closed_at"] = now_ms
    return sig


def update(prev_open: list[dict], results: dict[str, object], extremes: dict[str, tuple[float, float]], now_ms: int):
    """prev_open: signals from last run; results: symbol->{mode->Result} from this scan; extremes: symbol->(hi, lo).

    Returns (open_signals, closed_signals).
    """
    open_, closed = [], []
    seen = set()
    for sig in prev_open:
        hi, lo = extremes.get(sig["symbol"], (None, None))
        if hi is not None:
            advance(sig, hi, lo, now_ms)
        cur = results.get(sig["symbol"], {}).get(sig["mode"])
        if sig["status"] in OPEN:
            same = cur is not None and cur.direction == sig["direction"] and cur.score >= MIN_SCORE
            if same:
                sig["scans_seen"] += 1
                sig["last_seen"] = now_ms
                sig["score"], sig["label"] = cur.score, cur.label
                if sig["status"] == "DETECTED":
                    sig["status"] = "CONFIRMED"
            elif sig["status"] in ("DETECTED", "CONFIRMED"):
                sig["status"] = "INVALIDATED"
                sig["closed_at"] = now_ms
        (open_ if sig["status"] in OPEN else closed).append(sig)
        seen.add(sig["id"])
    for sym, modes in results.items():
        for mode, r in modes.items():
            i = sid(sym, mode, r.direction)
            if r.score >= MIN_SCORE and r.entry is not None and i not in seen:
                open_.append(new_signal(r, sym, now_ms))
    return open_, closed
