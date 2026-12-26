import time

import numpy as np

from kxfutures import snapshot
from kxfutures.market import Exchange, Instrument
from test_engine import M, make, trend


def test_snapshot_has_no_trade_instructions_and_counts_add_up():
    now = int(time.time() * 1000)

    class Fake(Exchange):
        name = "fake"
        def instruments(self): return [Instrument("AUSDT", "A", .01, 1, 1)]
        def tickers(self):
            return {s: {"last": 105.0, "open24h": 100.0, "quote_volume24h": 5e7, "ts": now} for s in ("AUSDT", "BUSDT")}
        def candles(self, symbol, timeframe, limit=300):
            step = M[timeframe]
            sign = 1 if symbol == "AUSDT" else -1
            return make(timeframe, trend(step=0.05 * sign, start=100 if sign > 0 else 130), None,
                        tf_ts0=(now // step) * step - 300 * step)
        def funding_rate(self, symbol): return 0.0002
        def open_interest(self, symbol): return 1.0
        def order_book(self, symbol, depth=20): return {"bids": [(104.9, 1)], "asks": [(105.0, 1)]}

    p = snapshot.build(Fake(), top_n=5, now_ms=now)
    assert p["coins"] == 2 and p["notice"]
    byname = {r["symbol"]: r for r in p["rows"]}
    assert byname["AUSDT"]["trend_4h"] == "up" and byname["BUSDT"]["trend_4h"] == "down"
    assert p["market"]["up_4h"] == 1 and p["market"]["down_4h"] == 1 and p["market"]["advancers_24h"] == 2
    assert byname["AUSDT"]["funding_pct"] == 0.02
    banned = {"entry", "stop", "targets", "direction", "score", "rr", "LONG", "SHORT", "BUY", "SELL"}
    flat = str(p)
    assert not any(f"'{k}'" in flat for k in ("entry", "stop", "targets", "direction", "score", "rr"))
    assert "BUY" not in flat and "SELL" not in flat
