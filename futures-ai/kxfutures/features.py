"""Per-timeframe feature snapshot computed once from closed candles."""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from . import indicators as ind
from .market import Candles


@dataclass
class TF:
    close: float
    ema20: float
    ema50: float
    ema200: float
    rsi: float
    adx: float
    pdi: float
    mdi: float
    atr: float
    macd_hist: float
    macd_hist_prev: float
    rvol: float
    obv_slope: float      # OBV change over last 10 bars, normalised by average volume*10
    vwap: float
    bb_pctb: float
    bb_width: float
    structure_trend: str
    last_event: tuple | None   # (bars_ago, kind, level)
    swing_high: float | None
    swing_low: float | None
    levels: list              # [(price, touches)]
    n: int
    high: np.ndarray
    low: np.ndarray
    closes: np.ndarray

    @property
    def atr_pct(self) -> float:
        return self.atr / self.close * 100 if self.close else float("nan")


def compute(c: Candles) -> TF:
    h, l, cl, v = c.high, c.low, c.close, c.volume
    a = ind.atr(h, l, cl)
    adx_, pdi, mdi = ind.adx(h, l, cl)
    _, _, hist = ind.macd(cl)
    o = ind.obv(cl, v)
    avg = v[-10:].mean() if len(v) >= 10 else 0.0
    slope = (o[-1] - o[-11]) / (avg * 10) if len(o) > 10 and avg > 0 else 0.0
    st = ind.market_structure(h, l, cl)
    ev = (len(cl) - 1 - st.events[-1][0], st.events[-1][1], st.events[-1][2]) if st.events else None
    _, _, _, pb, bw = ind.bollinger(cl)
    return TF(
        close=float(cl[-1]), ema20=float(ind.ema(cl, 20)[-1]), ema50=float(ind.ema(cl, 50)[-1]),
        ema200=float(ind.ema(cl, 200)[-1]), rsi=float(ind.rsi(cl)[-1]), adx=float(adx_[-1]),
        pdi=float(pdi[-1]), mdi=float(mdi[-1]), atr=float(a[-1]), macd_hist=float(hist[-1]),
        macd_hist_prev=float(hist[-2]) if len(hist) > 1 else float("nan"),
        rvol=float(ind.relative_volume(v)[-1]), obv_slope=float(slope),
        vwap=float(ind.vwap(c.ts, h, l, cl, v)[-1]), bb_pctb=float(pb[-1]), bb_width=float(bw[-1]),
        structure_trend=st.trend, last_event=ev, swing_high=st.last_swing_high, swing_low=st.last_swing_low,
        levels=ind.support_resistance(h, l, cl, float(a[-1])), n=len(cl), high=h, low=l, closes=cl)
