import numpy as np
import pytest

from kxfutures import indicators as ind


def test_sma_ema_known_values():
    x = [1, 2, 3, 4, 5, 6]
    assert np.allclose(ind.sma(x, 3)[2:], [2, 3, 4, 5])
    assert np.isnan(ind.sma(x, 3)[:2]).all()
    e = ind.ema(x, 3)  # seed 2, k=0.5
    assert np.allclose(e[2:], [2, 3, 4, 5])


def test_short_input_is_all_nan():
    assert np.isnan(ind.ema([1, 2], 5)).all()
    assert np.isnan(ind.rsi([1, 2, 3], 14)).all()


def test_rsi_extremes_and_flat():
    up = np.arange(1, 60, dtype=float)
    assert ind.rsi(up)[-1] == pytest.approx(100.0)
    assert ind.rsi(up[::-1])[-1] == pytest.approx(0.0)
    assert ind.rsi(np.full(40, 5.0))[-1] == pytest.approx(50.0)


def test_rsi_wilder_reference():
    # Classic worked example (Wilder / StockCharts data): RSI(14) first value ~70.46
    c = [44.34, 44.09, 44.15, 43.61, 44.33, 44.83, 45.10, 45.42, 45.84, 46.08, 45.89, 46.03, 45.61, 46.28, 46.28]
    assert ind.rsi(c, 14)[14] == pytest.approx(70.46, abs=0.1)


def test_macd_shapes_and_trend_sign():
    c = np.linspace(100, 200, 120)
    line, sig, hist = ind.macd(c)
    assert len(line) == len(sig) == len(hist) == 120
    assert line[-1] > 0 and not np.isnan(sig[-1])
    assert hist[-1] == pytest.approx(line[-1] - sig[-1])


def test_atr_constant_range():
    h = np.full(40, 11.0); l = np.full(40, 9.0); c = np.full(40, 10.0)
    assert ind.atr(h, l, c)[-1] == pytest.approx(2.0)


def test_adx_trend_vs_chop():
    n = 120
    t = np.arange(n, dtype=float)
    up = 100 + t
    a, p, m = ind.adx(up + 1, up - 1, up)
    assert a[-1] > 40 and p[-1] > m[-1]
    rng = np.random.default_rng(1)
    chop = 100 + np.sin(t / 2) * 2 + rng.normal(0, .05, n)
    a2, _, _ = ind.adx(chop + 1, chop - 1, chop)
    assert a2[-1] < a[-1]


def test_bollinger_constant_has_zero_width():
    mid, up, lo, pb, bw = ind.bollinger(np.full(30, 7.0))
    assert up[-1] == lo[-1] == mid[-1] == 7.0 and bw[-1] == 0.0


def test_obv():
    assert list(ind.obv([1, 2, 2, 1], [10, 5, 7, 3])) == [0, 5, 5, 2]


def test_vwap_resets_each_day():
    day = 86_400_000
    ts = [0, 1000, day, day + 1000]
    h = l = c = np.array([10.0, 20.0, 30.0, 50.0])
    v = np.array([1.0, 1.0, 1.0, 3.0])
    out = ind.vwap(ts, h, l, c, v)
    assert out[1] == pytest.approx(15.0)
    assert out[2] == pytest.approx(30.0)
    assert out[3] == pytest.approx((30 + 150) / 4)


def test_relative_volume_excludes_current_bar():
    v = np.array([10.0] * 20 + [30.0])
    assert ind.relative_volume(v, 20)[-1] == pytest.approx(3.0)
    assert np.isnan(ind.relative_volume(v, 20)[:20]).all()


def _zigzag():
    # highs peak at index 5 and 15; lows trough at 10 and 20
    h = np.array([1, 2, 3, 4, 5, 9, 5, 4, 3, 2, 1, 2, 3, 4, 5, 9, 5, 4, 3, 2, 1, 2, 3, 4, 5, 6], float)
    return h + 1, h - 1


def test_swing_confirmation_has_no_lookahead():
    h, l = _zigzag()
    highs, lows = ind.swing_points(h, l, 3, 3)
    assert (5, 10.0, 8) in highs
    for idx, _, conf in highs + lows:
        assert conf == idx + 3
    # truncating the data right before confirmation must not reveal the pivot
    hh, _ = ind.swing_points(h[:8], l[:8], 3, 3)
    assert all(p[0] != 5 for p in hh)


def test_structure_bos_and_choch():
    # up-leg, pullback, higher high (BOS up), then collapse through the last low (CHoCH down)
    path = [10, 11, 12, 13, 14, 15, 14, 13, 12, 13, 14, 15, 16, 17, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6]
    c = np.array(path, float)
    st = ind.market_structure(c + .1, c - .1, c, 2, 2)
    kinds = [e[1] for e in st.events]
    assert "BOS_UP" in kinds or "CHOCH_UP" in kinds
    assert kinds[-1] == "CHOCH_DOWN" and st.trend == "DOWN"


def test_support_resistance_clusters():
    h, l = _zigzag()
    lv = ind.support_resistance(h, l, (h + l) / 2, atr_value=1.0)
    assert lv and lv[0][1] >= 2


def test_volume_profile_poc_where_volume_is():
    rng = np.random.default_rng(0)
    c = 100 + rng.normal(0, 1, 200)
    v = np.where(np.abs(c - 100) < 0.3, 50.0, 1.0)
    vp = ind.volume_profile(c + .1, c - .1, c, v)
    assert abs(vp["poc"] - 100) < 1.0 and vp["val"] < vp["poc"] < vp["vah"]
    assert ind.volume_profile(c[:10], c[:10], c[:10], v[:10]) is None
