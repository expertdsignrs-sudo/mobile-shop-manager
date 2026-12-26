"""Market scanners. Each returns a list of hit tags for one symbol; thresholds are explicit and tested."""
from __future__ import annotations

import numpy as np

from .features import TF

PUMP_24H = 8.0       # % 24h change
PUMP_1H = 3.0        # % over the last four 15m bars
VOLUME_HUNT_RVOL = 3.0
MAJORS = {"BTCUSDT", "ETHUSDT"}


def change_pct(closes: np.ndarray, bars: int) -> float:
    if len(closes) <= bars or closes[-1 - bars] <= 0:
        return float("nan")
    return float((closes[-1] / closes[-1 - bars] - 1) * 100)


def scan_symbol(symbol: str, tf15: TF, ticker: dict) -> list[dict]:
    hits = []
    day = (ticker["last"] / ticker["open24h"] - 1) * 100 if ticker.get("open24h") else float("nan")
    hr = change_pct(tf15.closes, 4)
    if (day >= PUMP_24H) or (hr >= PUMP_1H and tf15.rvol >= 2.0):
        hits.append({"scanner": "PUMP", "detail": f"{day:+.1f}% 24h, {hr:+.1f}% 1h, rvol {tf15.rvol:.1f}x"})
    if (day <= -PUMP_24H) or (hr <= -PUMP_1H and tf15.rvol >= 2.0):
        hits.append({"scanner": "DUMP", "detail": f"{day:+.1f}% 24h, {hr:+.1f}% 1h, rvol {tf15.rvol:.1f}x"})
    prior_high = float(tf15.high[-21:-1].max()) if tf15.n > 21 else float("nan")
    prior_low = float(tf15.low[-21:-1].min()) if tf15.n > 21 else float("nan")
    if tf15.close > prior_high and tf15.rvol >= 1.5:
        hits.append({"scanner": "BREAKOUT", "detail": f"closed above 20-bar high {prior_high:g}, rvol {tf15.rvol:.1f}x"})
    if tf15.close < prior_low and tf15.rvol >= 1.5:
        hits.append({"scanner": "BREAKDOWN", "detail": f"closed below 20-bar low {prior_low:g}, rvol {tf15.rvol:.1f}x"})
    ev = tf15.last_event
    if ev and ev[0] <= 5:
        if tf15.rsi <= 35 and ev[1] == "CHOCH_UP":
            hits.append({"scanner": "REVERSAL", "detail": f"bullish change of character, RSI {tf15.rsi:.0f}"})
        if tf15.rsi >= 65 and ev[1] == "CHOCH_DOWN":
            hits.append({"scanner": "REVERSAL", "detail": f"bearish change of character, RSI {tf15.rsi:.0f}"})
    if tf15.rvol >= VOLUME_HUNT_RVOL:
        hits.append({"scanner": "VOLUME", "detail": f"relative volume {tf15.rvol:.1f}x"})
    if symbol not in MAJORS and any(h["scanner"] in ("PUMP", "VOLUME", "BREAKOUT") for h in hits):
        hits.append({"scanner": "ALTCOIN", "detail": "non-major with momentum and volume"})
    return hits
