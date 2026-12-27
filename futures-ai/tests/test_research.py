import numpy as np
import pytest

from kxfutures.market import Candles
from kxfutures.research import panel as pn, portfolio, sim, v1
from kxfutures.research import data as rdata, runner

S = 300_000
T0 = 1_700_006_400_000  # a multiple of 4h


def synth(n=288 * 70, seed=1, drift=0.0004, vol=0.0025, t0=T0, sym="SYN"):
    rng = np.random.default_rng(seed)
    ret = rng.normal(drift * 0.01, vol * 0.3, n) + 0.002 * np.sin(np.arange(n) / 350) * 0.01
    close = 100 * np.exp(np.cumsum(ret))
    o = np.r_[close[0], close[:-1]]
    h = np.maximum(o, close) * (1 + np.abs(rng.normal(0, vol * 0.15, n)))
    l = np.minimum(o, close) * (1 - np.abs(rng.normal(0, vol * 0.15, n)))
    v = rng.uniform(80, 120, n)
    return Candles(sym, "5m", t0 + np.arange(n, dtype=np.int64) * S, o, h, l, close, v, v * close)


def test_panel_is_causal_no_lookahead():
    c = synth(n=288 * 45)
    full = pn.build(c)
    cut = 288 * 30 + 17
    part = pn.build(Candles(c.symbol, "5m", *[getattr(c, k)[:cut] for k in ("ts", "open", "high", "low", "close", "volume", "quote_volume")]))
    for tf in ("5m", "15m", "1h", "4h"):
        for key in ("ema20", "rsi", "adx", "atr", "macd_hist", "sl", "sh"):
            if key in full[tf]:
                a, b = full[tf][key][:cut], part[tf][key]
                assert np.allclose(a, b, equal_nan=True), (tf, key)


def test_htf_values_only_use_closed_bars():
    c = synth(n=288 * 10)
    P = pn.build(c)
    # at the 5m bar that closes exactly at an hour boundary the 1h bar that just closed is usable; one bar earlier it is not
    i = int(np.flatnonzero(P["on_hour"])[40])
    j = P["1h"]["_idx"][i]
    assert j == P["1h"]["_idx"][i - 1] + 1
    assert P["1h"]["close"][i] == pytest.approx(c.close[i])   # last 5m close inside that hour equals the 1h close


def _flat(n, p=100.0):
    a = np.full(n, p)
    return a, a + 0.01, a - 0.01, a


def run_sim(path, side=1, dist=2.0, rate=None, fmask=None, mode="scalp", rank=5):
    p = np.array(path, float)
    o, h, l, c = p[:, 0], p[:, 1], p[:, 2], p[:, 3]
    n = len(o)
    return sim.simulate(o, h, l, c, np.full(n, np.nan) if rate is None else rate, np.zeros(n, bool) if fmask is None else fmask, 0, side, dist, mode, rank)


def test_sim_stop_costs_and_gross():
    r = run_sim([(100, 100.1, 99.9, 100), (100, 100.1, 97.0, 98)] + [(98, 98.1, 97.9, 98)] * 3)
    assert r.outcome == "stop" and r.gross_r == pytest.approx(-1.0)
    assert r.r < r.gross_r and r.fee_r > 0 and r.slip_r > 0
    assert r.r == pytest.approx(r.gross_r - r.fee_r - r.slip_r - r.funding_r)


def test_sim_targets_and_breakeven():
    full = run_sim([(100, 100.1, 99.9, 100), (100, 106.5, 99.5, 106)] + [(106, 106.1, 105.9, 106)] * 3)
    assert full.outcome == "TP3"
    assert full.gross_r == pytest.approx(0.4 * 1.5 + 0.3 * 2.0 + 0.3 * 3.0)
    be = run_sim([(100, 100.1, 99.9, 100), (100, 103.2, 99.9, 103), (103, 103.1, 99.0, 99.5)] + [(99.5, 99.6, 99.4, 99.5)] * 2)
    assert be.outcome == "stop after TP1" and be.gross_r == pytest.approx(0.4 * 1.5)
    both = run_sim([(100, 100.1, 99.9, 100), (100, 110, 90, 100)] + [(100, 100.1, 99.9, 100)] * 2)
    assert both.outcome == "stop"          # stop assumed first within a single bar


def test_sim_short_and_funding_sign():
    p = [(100, 100.1, 99.9, 100)] + [(100, 100.2, 99.8, 100)] * 40
    n = len(p)
    fm = np.zeros(n, bool); fm[10] = True
    pos = run_sim(p, side=1, rate=np.full(n, 0.001), fmask=fm)
    neg = run_sim(p, side=-1, rate=np.full(n, 0.001), fmask=fm)
    assert pos.funding_r > 0 and neg.funding_r < 0                 # longs pay positive funding, shorts receive it
    fb = run_sim(p, side=-1, fmask=fm)                              # no history: a conservative cost for either side
    assert fb.funding_r > 0
    sh = run_sim([(100, 100.1, 99.9, 100), (100, 100.2, 93.0, 94)] + [(94, 94.1, 93.9, 94)] * 2, side=-1)
    assert sh.outcome == "TP3" and sh.gross_r > 2


def test_sim_expiry_and_slippage_tiers():
    n = sim.MAX_HOLD_BARS["scalp"] + 20
    r = run_sim([(100, 100.05, 99.95, 100)] * n)
    assert r.outcome == "expired" and r.hold_bars == sim.MAX_HOLD_BARS["scalp"] + 1
    assert sim.slippage(5) < sim.slippage(20) < sim.slippage(50)


def test_portfolio_rules():
    t = lambda a, b, r: {"t_in": a, "t_out": b, "r": r}  # noqa: E731
    H = 3_600_000
    # four overlapping trades: only three fit under 1.5% combined risk (3 x 0.5%)
    rep = portfolio.replay([t(i, 10 * H, 1.0) for i in range(4)])
    assert rep["taken"] == 3 and rep["skip_reasons"]["open_risk"] == 1
    # three losses in a row pause the rest of the day, trading resumes next UTC day
    seq = [t(k * H, k * H + 1000, -1.0) for k in range(1, 4)] + [t(5 * H, 5 * H + 1000, 1.0), t(86_400_000 + H, 86_400_000 + 2 * H, 1.0)]
    rep = portfolio.replay(seq)
    assert rep["skip_reasons"]["loss_streak"] == 1 and rep["taken"] == 4
    # daily loss limit: 4 x -1R at 0.5% = -2%
    seq = [t(k * H, k * H + 10, -1.0) for k in range(1, 5)] + [t(6 * H, 6 * H + 10, 1.0)]
    rep = portfolio.replay(seq)
    assert rep["skip_reasons"]["loss_streak"] + rep["skip_reasons"]["daily_loss"] >= 1
    assert portfolio.replay([])["taken"] == 0


def test_stats():
    s = portfolio.stats([2, -1, -1, 1])
    assert s["avg_r"] == 0.25 and s["profit_factor"] == 1.5 and s["max_drawdown_r"] == 2.0


def test_v1_direction_follows_trend_and_shapes():
    up = synth(n=288 * 60, drift=0.9, seed=3)
    P = pn.build(up)
    rate = np.full(len(up), 0.0001)
    L = v1.scalp(P, rate, +1, 5, 0.0014)
    S = v1.scalp(P, rate, -1, 5, 0.0014)
    ok = np.isfinite(L["score"]) & np.isfinite(S["score"])
    assert L["score"].shape == (len(up),) and L["cls"].dtype == np.int8
    assert np.nanmean(L["score"][P["T"] > T0 + 40 * 86_400_000]) > np.nanmean(S["score"][P["T"] > T0 + 40 * 86_400_000])
    assert L["score"].max() <= 100 and S["score"].max() <= 100
    sw = v1.swing(P, rate, +1, 5, 0.0014)
    assert sw["score"].max() <= 100.0001
    # swing decisions happen only on hour closes
    assert not np.any(sw["valid"] & ~P["on_hour"])
    # a trade is only ever proposed when the trigger fired
    assert not np.any(L["valid"] & ~L["trigger"])


def test_crowded_funding_blocks_longs():
    up = synth(n=288 * 60, drift=0.9, seed=3)
    P = pn.build(up)
    base = v1.scalp(P, np.full(len(up), 0.0001), +1, 5, 0.0014)
    crowd = v1.scalp(P, np.full(len(up), 0.002), +1, 5, 0.0014)
    assert crowd["valid"].sum() == 0 and base["valid"].sum() >= crowd["valid"].sum()


def test_cost_aware_filter_blocks_tight_stops():
    up = synth(n=288 * 60, drift=0.9, seed=3)
    P = pn.build(up)
    cheap = v1.scalp(P, np.full(len(up), 0.0001), +1, 5, 0.0001)
    pricey = v1.scalp(P, np.full(len(up), 0.0001), +1, 5, 0.05)
    assert pricey["valid"].sum() == 0 and cheap["valid"].sum() >= 0


def test_runner_end_to_end_and_final_is_sealed(tmp_path):
    for k, seed in enumerate((11, 12, 13)):
        c = synth(n=288 * 110, drift=0.5, seed=seed, sym=f"S{k}USDT")
        rdata.save(c, [], tmp_path)
    rep = runner.run(tmp_path, "dev", draws=3, min_symbols=1)
    with pytest.raises(SystemExit):
        runner.run(tmp_path, "dev", draws=3)   # too few symbols: refuses to report
    assert rep["symbols"] == 3 and set(rep["modes"]) == {"scalp", "swing"}
    for m in rep["modes"].values():
        assert "baselines" in m and "portfolio_weak_plus" in m
    with pytest.raises(SystemExit):
        runner.run(tmp_path, "final")


def test_windows_split_in_time_order(tmp_path):
    c = synth(n=288 * 120, sym="AUSDT")
    rdata.save(c, [], tmp_path)
    data, _ = runner.load_universe(tmp_path)
    t0, t1, w = runner.windows(data)
    assert w[0][0] == t0 and w[0][1] == w[1][0] and w[1][1] == w[2][0] and w[2][1] == t1
    assert (w[0][1] - w[0][0]) == pytest.approx(0.5 * (t1 - t0), abs=2)
