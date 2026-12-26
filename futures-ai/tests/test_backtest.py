import numpy as np
import pytest

from kxfutures import backtest as bt
from kxfutures.history import resample
from kxfutures.market import Candles

S = 300_000


def bars(path, symbol="T", t0=0):
    """path: list of (open, high, low, close)"""
    a = np.array(path, float)
    n = len(a)
    v = np.full(n, 10.0)
    return Candles(symbol, "5m", t0 + np.arange(n, dtype=np.int64) * S, a[:, 0], a[:, 1], a[:, 2], a[:, 3], v, v * a[:, 3])


def flat(n, p=100.0):
    return [(p, p + .01, p - .01, p)] * n


PLAN_L = {"direction": "LONG", "entry": 100.0, "stop": 98.0}


def r_of(c, plan=PLAN_L, mode="scalp"):
    return bt.simulate(plan, c, 0, mode)


def test_stop_loss_is_about_minus_one_r_after_costs():
    c = bars([(100, 100.1, 99.9, 100)] + [(100, 100.1, 97.0, 98)] + flat(5, 98))
    r, j, out = r_of(c)
    assert out == "stop" and j == 1
    assert -1.4 < r < -1.0  # one R plus fees and slippage


def test_full_target_run_pays_weighted_r():
    c = bars([(100, 100.1, 99.9, 100), (100, 108.5, 99.5, 108)] + flat(3, 108))
    r, j, out = r_of(c)
    assert out == "TP3"
    gross = 0.4 * 1.5 + 0.3 * 2.5 + 0.3 * 4.0
    assert gross - 0.15 < r < gross
    

def test_tp1_then_return_to_entry_exits_at_breakeven():
    c = bars([(100, 100.1, 99.9, 100), (100, 103.5, 99.9, 103), (103, 103.1, 99.0, 99.5)] + flat(3, 99.5))
    r, j, out = r_of(c)
    assert out == "stop after TP1"
    assert 0.4 < r < 0.6  # 40% of 1.5R (=0.6R) locked in, rest about 0, minus costs


def test_same_bar_stop_and_target_counts_stop_first():
    c = bars([(100, 100.1, 99.9, 100), (100, 110, 90, 100)] + flat(3))
    assert r_of(c)[2] == "stop"


def test_short_mirrors_long():
    plan = {"direction": "SHORT", "entry": 100.0, "stop": 102.0}
    c = bars([(100, 100.1, 99.9, 100), (100, 100.5, 91.0, 92)] + flat(3, 92))
    r, _, out = bt.simulate(plan, c, 0, "scalp")
    assert out == "TP3" and r > 2.0


def test_expiry_closes_at_market():
    n = bt.EXPIRY_MS["scalp"] // S + 10
    c = bars([(100, 100.2, 99.8, 100)] * n)
    r, j, out = r_of(c)
    assert out == "expired" and j == bt.EXPIRY_MS["scalp"] // S
    assert r < 0  # only costs


def test_resample_aggregates_and_drops_partials():
    # 15m bars start at multiples of 900000; begin mid-bucket so the first bucket is partial
    path = [(i, i + 2, i - 1, i + 1) for i in range(1, 11)]
    c = bars(path, t0=S)  # buckets: [0..2] partial (2 bars), [3..5], [6..8], [9] partial
    r = resample(c, "15m")
    assert len(r) == 2
    assert r.ts[0] == 900_000 and r.open[0] == path[2][0] and r.close[0] == path[4][3]
    assert r.high[0] == max(p[1] for p in path[2:5]) and r.low[0] == min(p[2] for p in path[2:5])
    assert r.volume[0] == 30.0


def test_stats_math():
    t = lambda r: bt.Trade("T", "scalp", "LONG", 70, 0, 0, r, "x")  # noqa: E731
    s = bt.stats([t(2), t(-1), t(-1), t(1)])
    assert s["trades"] == 4 and s["win_rate"] == 0.5 and s["avg_r"] == 0.25 and s["total_r"] == 1.0
    assert s["profit_factor"] == 1.5 and s["max_drawdown_r"] == 2.0
    assert bt.stats([]) == {"trades": 0}


def test_walk_forward_chooses_on_fold1_only_and_scores_later_folds():
    rng = np.random.default_rng(0)
    trades = []
    for k in range(300):
        score = [62, 72, 85][k % 3]
        # high scores win more often by construction, so threshold 80 should be chosen
        win = rng.random() < {62: .3, 72: .4, 85: .7}[score]
        trades.append(bt.Trade("T", "scalp", "LONG", score, k * 10, k * 10 + 1, 1.5 if win else -1.0, "x"))
    wf = bt.walk_forward(trades, 0, 3000, min_train_trades=10)
    assert wf["chosen_threshold"] == 80
    assert wf["out_of_sample"]["trades"] > 0
    # nothing from fold 1 leaks into the out-of-sample set
    assert wf["out_of_sample"]["trades"] == sum(v["trades"] for v in wf["oos_by_fold"].values())


def test_run_symbol_has_no_lookahead_and_runs():
    rng = np.random.default_rng(5)
    n = 288 * 50
    close = 100 + np.cumsum(rng.normal(0, 0.15, n)) + np.sin(np.arange(n) / 400) * 3
    o = np.r_[close[0], close[:-1]]
    h = np.maximum(o, close) + 0.1
    l = np.minimum(o, close) - 0.1
    v = rng.uniform(80, 120, n)
    t0 = 1_700_006_400_000
    c = Candles("SYN", "5m", t0 + np.arange(n, dtype=np.int64) * S, o, h, l, close, v, v * close)
    start = t0 + 40 * 86_400_000
    a = bt.run_symbol(c, "scalp", start, 0.0)
    assert a and all(t.opened >= start for t in a)
    # chop off the future: trades opened before the cut are identical
    cut = n - 600
    c2 = Candles("SYN", "5m", c.ts[:cut], c.open[:cut], c.high[:cut], c.low[:cut], c.close[:cut], c.volume[:cut], c.quote_volume[:cut])
    b = bt.run_symbol(c2, "scalp", start, 0.0)
    horizon = int(c2.ts[-1]) - bt.EXPIRY_MS["scalp"]
    early_a = [(t.opened, t.direction, round(t.r, 6)) for t in a if t.closed < c2.ts[-1] and t.opened < horizon]
    early_b = [(t.opened, t.direction, round(t.r, 6)) for t in b if t.opened < horizon]
    assert early_a == early_b
