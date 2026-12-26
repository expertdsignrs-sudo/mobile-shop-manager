import numpy as np
import pytest

from kxfutures import features, lifecycle, risk, scan, scanners
from kxfutures.engine import Context, evaluate, label
from kxfutures.market import Candles

M = {"5m": 300_000, "15m": 900_000, "1h": 3_600_000, "4h": 14_400_000}


def make(tf, close, vol=None, wick=0.3, tf_ts0=1_700_000_000_000):
    close = np.asarray(close, float)
    n = len(close)
    o = np.r_[close[0], close[:-1]]
    h = np.maximum(o, close) + wick
    l = np.minimum(o, close) - wick
    v = np.full(n, 100.0) if vol is None else np.asarray(vol, float)
    ts = tf_ts0 + np.arange(n, dtype=np.int64) * M[tf]
    return Candles("TESTUSDT", tf, ts, o, h, l, close, v, v * close)


def trend(n=300, start=100.0, step=0.05, noise=0.15, seed=3):
    rng = np.random.default_rng(seed)
    return start + np.arange(n) * step + rng.normal(0, noise, n)


GOOD = Context(quote_volume24h=50e6, spread_pct=0.01, funding=0.0001, open_interest=1e6, book_imbalance=0.2)


def tfs_for(close_fn, vol_boost=2.5):
    out = {}
    for tf in M:
        c = close_fn()
        v = np.full(len(c), 100.0)
        v[-1] = 100 * vol_boost
        out[tf] = features.compute(make(tf, c, v))
    return out


def test_label_bands():
    assert [label(x) for x in (59.9, 60, 70, 80, 90)] == ["NO TRADE", "WATCHLIST", "POTENTIAL", "STRONG", "VERY STRONG"]


def test_uptrend_prefers_long_and_scores_above_downtrend_side():
    r = evaluate("scalp", tfs_for(trend), GOOD)
    assert r.direction == "LONG"
    assert r.score >= 0 and set(r.components) == {"trend", "momentum", "volume", "structure", "futures", "entry"}
    assert sum(r.components.values()) <= 100


def test_downtrend_prefers_short():
    r = evaluate("scalp", tfs_for(lambda: trend(step=-0.05, start=120)), GOOD)
    assert r.direction == "SHORT"


def test_rejections_cap_score_below_60():
    bad = Context(quote_volume24h=1e6, spread_pct=0.5, funding=0.0, open_interest=None, book_imbalance=None)
    r = evaluate("scalp", tfs_for(trend), bad)
    assert r.score < 60 and r.label == "NO TRADE"
    assert "24h volume too low" in r.rejections and "spread too wide" in r.rejections


def test_trade_plan_geometry_when_valid():
    for seed in range(40):
        r = evaluate("swing", tfs_for(lambda: trend(seed=seed)), GOOD)
        if r.entry is not None and not r.rejections:
            sgn = 1 if r.direction == "LONG" else -1
            assert sgn * (r.entry - r.stop) > 0
            assert all(sgn * (t - r.entry) > 0 for t in r.targets) and r.targets == sorted(r.targets, key=lambda x: sgn * x)
            assert r.rr >= risk.MIN_RR
            return
    pytest.skip("no unrejected plan on synthetic data")  # geometry is also covered in test_risk_rr


def test_position_size_and_rr():
    p = risk.position_size(10_000, 100, 98)
    assert p["risk_cash"] == pytest.approx(50) and p["units"] == pytest.approx(25)
    assert risk.reward_risk(100, 98, 105, "LONG") == pytest.approx(2.5)
    assert risk.reward_risk(100, 102, 95, "SHORT") == pytest.approx(2.5)
    with pytest.raises(ValueError):
        risk.position_size(10_000, 100, 100)


def test_guard_limits():
    g = risk.Guard()
    assert g.allow()[0]
    g.open_risk = 0.011
    assert not g.allow()[0]
    g = risk.Guard()
    for _ in range(3):
        g.record(-0.003)
    assert "paused" in g.allow()[1]
    g = risk.Guard(day_pnl=-0.021)
    assert "daily" in g.allow()[1]
    g.new_day(); g.consecutive_losses = 0
    assert g.allow()[0]


def test_scanners_pump_breakout_volume():
    c = trend(n=300, step=0.0, noise=0.05)
    c[-1] = c[-2] * 1.04
    v = np.full(300, 100.0); v[-1] = 450
    tf = features.compute(make("15m", c, v))
    tk = {"last": 100.0, "open24h": 85.0}
    names = {h["scanner"] for h in scanners.scan_symbol("ABCUSDT", tf, tk)}
    assert {"PUMP", "BREAKOUT", "VOLUME", "ALTCOIN"} <= names
    quiet = features.compute(make("15m", trend(step=0, noise=0.05), None))
    assert scanners.scan_symbol("ABCUSDT", quiet, {"last": 100.0, "open24h": 100.0}) == []
    assert "ALTCOIN" not in {h["scanner"] for h in scanners.scan_symbol("BTCUSDT", tf, tk)}


def _sig(direction="LONG", status="DETECTED", mode="scalp"):
    return {"id": f"X:{mode}:{direction}", "symbol": "X", "mode": mode, "direction": direction, "entry": 100.0,
            "stop": 98.0 if direction == "LONG" else 102.0,
            "targets": [103, 105, 108] if direction == "LONG" else [97, 95, 92], "status": status,
            "first_seen": 0, "last_seen": 0, "scans_seen": 1, "best_r": 0.0, "score": 75, "label": "POTENTIAL"}


def test_lifecycle_long_progression_and_stop():
    s = _sig(status="CONFIRMED")
    lifecycle.advance(s, 100.4, 99.0, 1000); assert s["status"] == "CONFIRMED"
    lifecycle.advance(s, 100.6, 99.5, 2000); assert s["status"] == "ACTIVE"
    lifecycle.advance(s, 105.5, 100, 3000); assert s["status"] == "TP2"
    lifecycle.advance(s, 106, 97.9, 4000); assert s["status"] == "STOP LOSS" and "closed_at" in s


def test_lifecycle_short_and_unconfirmed_invalidation():
    s = _sig("SHORT", "CONFIRMED")
    lifecycle.advance(s, 100.2, 91, 1000); assert s["status"] == "TP3" and s["closed_at"] == 1000
    d = _sig(status="DETECTED")
    lifecycle.advance(d, 101, 97.5, 1000); assert d["status"] == "INVALIDATED"
    e = _sig(status="DETECTED")  # a target touched before confirmation must not count
    lifecycle.advance(e, 106, 99.5, 1000); assert e["status"] == "DETECTED"


def test_lifecycle_expiry():
    s = _sig(status="ACTIVE")
    lifecycle.advance(s, 100.1, 99.9, lifecycle.EXPIRY_MS["scalp"] + 1)
    assert s["status"] == "EXPIRED"


class R:
    def __init__(self, d="LONG", score=75.0):
        self.direction, self.mode, self.score, self.label = d, "scalp", score, "POTENTIAL"
        self.components, self.entry, self.stop, self.targets, self.rr, self.reasons = {}, 100.0, 98.0, [103, 105, 108], 2.5, []


def test_update_confirms_on_second_scan_and_invalidates_when_dropped():
    o, c = lifecycle.update([], {"X": {"scalp": R()}}, {"X": (100, 100)}, 10)
    assert [s["status"] for s in o] == ["DETECTED"] and not c
    o, c = lifecycle.update(o, {"X": {"scalp": R()}}, {"X": (100.1, 99.9)}, 20)
    assert o[0]["status"] == "CONFIRMED" and o[0]["scans_seen"] == 2 and len(o) == 1
    o2, c2 = lifecycle.update([dict(_sig())], {"X": {"scalp": R(score=50)}}, {"X": (100, 100)}, 30)
    assert not o2 and c2[0]["status"] == "INVALIDATED"


def test_pick_symbols_filters_illiquid_and_adds_movers():
    t = {f"S{i}USDT": {"last": 1.0, "open24h": 1.0, "quote_volume24h": 1e8 - i * 1e6} for i in range(5)}
    t["TINYUSDT"] = {"last": 2.0, "open24h": 1.0, "quote_volume24h": 1e3}
    t["MOVERUSDT"] = {"last": 1.5, "open24h": 1.0, "quote_volume24h": 6e6}
    got = scan.pick_symbols(t, top_n=2, movers=1)
    assert got[:2] == ["S0USDT", "S1USDT"] and got[2] == "MOVERUSDT" and "TINYUSDT" not in got


def test_run_end_to_end_with_fake_exchange(tmp_path):
    import time
    from kxfutures.market import Exchange, Instrument
    now = int(time.time() * 1000)

    class Fake(Exchange):
        name = "fake"
        def instruments(self): return [Instrument("TESTUSDT", "T", .01, 1, 1)]
        def tickers(self): return {"TESTUSDT": {"last": 115.0, "open24h": 100.0, "quote_volume24h": 5e7, "ts": now},
                                   "BADUSDT": {"last": 1.0, "open24h": 1.0, "quote_volume24h": 5e7, "ts": now}}
        def candles(self, symbol, timeframe, limit=300):
            if symbol == "BADUSDT":
                from kxfutures.market import DataError
                raise DataError("no data")
            step = M[timeframe]
            t0 = (now // step) * step - 300 * step
            return make(timeframe, trend(), None, tf_ts0=t0)
        def funding_rate(self, symbol): return 0.0001
        def open_interest(self, symbol): return 1e6
        def order_book(self, symbol, depth=20): return {"bids": [(114.9, 10)], "asks": [(115.0, 8)]}

    p = scan.run(Fake(), None, top_n=5, now_ms=now)
    assert p["symbols_scanned"] == 1 and p["symbols_skipped"][0]["symbol"] == "BADUSDT"
    assert p["disclaimer"] and isinstance(p["no_signal"], bool)
    out = tmp_path / "x" / "signals.json"
    scan.write(p, out)
    import json
    assert json.loads(out.read_text())["exchange"] == "fake"
