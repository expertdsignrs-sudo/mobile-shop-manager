"""The PHP refresh script that runs on the website hosting must produce the same market snapshot as the Python scanner.
Both read the same recorded OKX-format responses. Skipped when php is not installed."""
import json
import shutil
import subprocess
import urllib.parse
from pathlib import Path

import numpy as np
import pytest

from kxfutures import snapshot
from kxfutures.okx import OkxExchange

PHP = Path(__file__).resolve().parents[1] / "php" / "refresh.php"
NOW = 1_798_400_000_000
STEP = {"15m": 900_000, "1h": 3_600_000, "4h": 14_400_000}
BAR = {"15m": "15m", "1h": "1H", "4h": "4H"}


def candles(rng, tf, kind, price):
    step, n = STEP[tf], 300
    last_close_open = (NOW // step) * step - step           # newest confirmed bar
    ts = last_close_open - step * np.arange(n)[::-1]
    r = rng.normal(0, 0.004, n)
    if kind == "up":
        r += 0.0015
    if kind == "down":
        r -= 0.0015
    if kind in ("rev_up", "rev_down"):
        sg = -1 if kind == "rev_up" else 1
        r[-70:] = sg * 0.01 + rng.normal(0, 0.001, 70)
        r[-70::5] = -sg * 0.012
        r[-1] = -sg * 0.07
    if kind == "turn":
        r[-30:] = np.abs(r[-30:]) * -1.2
        r[-6:] = 0.02
    close = price * np.exp(np.cumsum(r))
    open_ = np.r_[close[0], close[:-1]]
    hi = np.maximum(open_, close) * (1 + np.abs(rng.normal(0, 0.002, n)))
    lo = np.minimum(open_, close) * (1 - np.abs(rng.normal(0, 0.002, n)))
    vol = rng.uniform(80, 120, n)
    if kind == "spike":
        vol[-1] *= 5
        close[-1] = hi[-21:-1].max() * 1.01
        hi[-1] = close[-1] * 1.001
    if kind == "pump":
        vol[-1] *= 2.6
        close[-4:] = close[-5] * np.array([1.01, 1.02, 1.03, 1.045])
        hi[-4:] = close[-4:] * 1.001
        lo[-4:] = np.minimum(lo[-4:], close[-4:] * 0.999)
        open_[-4:] = np.r_[close[-5], close[-4:-1]]
    rows = [[str(int(ts[i])), repr(float(open_[i])), repr(float(hi[i])), repr(float(lo[i])), repr(float(close[i])),
             "1", repr(float(vol[i])), repr(float(vol[i] * close[i])), "1"] for i in range(n)][::-1]
    rows.insert(0, [str(int(ts[-1] + step)), "1", "1", "1", "1", "1", "1", "1", "0"])   # forming bar, must be ignored
    return rows, float(close[-1])


def make_fixture():
    rng = np.random.default_rng(5)
    kinds = ["up", "down", "flat", "spike", "pump", "turn", "rev_up", "rev_down"]
    fx, tickers = {}, []
    for i in range(48):
        name = f"C{i}"
        inst = f"{name}-USDT-SWAP"
        kind = kinds[i % len(kinds)]
        price = float(rng.uniform(0.01, 500))
        last = None
        for tf in ("15m", "1h", "4h"):
            rows, last = candles(rng, tf, kind, price)
            if i == 40 and tf == "1h":
                del rows[50]                                   # gap: symbol must be skipped
            if i == 41 and tf == "4h":
                rows = rows[3:]                                # stale: skipped
            fx["/api/v5/market/candles?" + urllib.parse.urlencode(sorted({"instId": inst, "bar": BAR[tf], "limit": "300"}.items()))] = {"code": "0", "data": rows}
        open24 = last / (1.12 if kind == "pump" else 1.0 + float(rng.normal(0, 0.03)))
        vol_ccy = float(rng.uniform(2e6, 3e8)) / last
        tickers.append({"instId": inst, "last": repr(last), "open24h": repr(open24), "high24h": repr(last), "low24h": repr(last),
                        "volCcy24h": repr(vol_ccy), "ts": str(NOW)})
        fx["/api/v5/market/books?" + urllib.parse.urlencode(sorted({"instId": inst, "sz": "5"}.items()))] = {"code": "0", "data": [{"bids": [[repr(last * 0.9995), "5", "0", "1"]], "asks": [[repr(last * 1.0004), "5", "0", "1"]]}]}
        fr = {"code": "0", "data": [{"fundingRate": "0.0001" if i % 7 else "-0.00031234"}]} if i != 42 else {"code": "0", "data": []}
        fx["/api/v5/public/funding-rate?" + urllib.parse.urlencode(sorted({"instId": inst}.items()))] = fr
    tickers.append({"instId": "BTC-USD-SWAP", "last": "1", "open24h": "1", "high24h": "1", "low24h": "1", "volCcy24h": "1", "ts": str(NOW)})
    fx["/api/v5/public/instruments?instType=SWAP"] = {"code": "0", "data": [{"instType": "SWAP", "settleCcy": "USDT", "ctType": "linear", "state": "live", "instId": t["instId"], "tickSz": "0.01", "ctVal": "1", "minSz": "1"} for t in tickers if t["instId"].endswith("USDT-SWAP")]}
    fx["/api/v5/market/tickers?instType=SWAP"] = {"code": "0", "data": tickers}
    return fx


class Resp:
    status_code = 200

    def __init__(self, j):
        self.j = j

    def raise_for_status(self):
        pass

    def json(self):
        return self.j


class FakeSession:
    def __init__(self, fx):
        self.fx = fx

    def get(self, url, params=None, timeout=0):
        path = url.replace("https://www.okx.com", "")
        key = path + "?" + urllib.parse.urlencode(sorted((params or {}).items()))
        return Resp(self.fx[key])


@pytest.mark.skipif(shutil.which("php") is None, reason="php not installed")
def test_php_snapshot_matches_python(tmp_path):
    fx = make_fixture()
    f = tmp_path / "fx.json"
    f.write_text(json.dumps(fx))
    py = snapshot.build(OkxExchange(session=FakeSession(fx), pause=0), 60, now_ms=NOW)
    out = tmp_path / "scanner.json"
    env = {"FX_FIXTURE": str(f), "FX_NOW_MS": str(NOW), "PATH": "/usr/bin:/bin"}
    r = subprocess.run(["php", str(PHP), str(out), str(tmp_path / "log.txt")], env=env, capture_output=True, text=True)
    assert r.returncode == 0, r.stdout + r.stderr
    ph = json.loads(out.read_text())
    assert ph["coins"] == py["coins"] and ph["skipped"] == py["skipped"] and ph["coins"] >= 40
    assert ph["market"] == py["market"] and ph["notice"] == py["notice"] and ph["generated_at"] == py["generated_at"]
    assert any(r["flags"] for r in py["rows"]), "fixture should trigger some scanner flags"
    for a, b in zip(py["rows"], ph["rows"]):
        assert a["symbol"] == b["symbol"] and set(a) <= set(b)
        for k in a:
            if k == "flag_notes":
                assert set(a[k]) == set(b[k])
            elif isinstance(a[k], float):
                assert b[k] == pytest.approx(a[k], abs=1.5e-4 if k == "spread_pct" else 0.011), (a["symbol"], k)
            else:
                assert a[k] == b[k], (a["symbol"], k, a[k], b[k])
    # extra fields added for the Futures AI platform (the Python scanner has none of them): check against Python indicators
    from kxfutures import features as F, indicators as I, okx as O
    for b in ph["rows"]:
        inst = b["symbol"][:-4] + "-USDT-SWAP"
        def cd(tf):
            key = "/api/v5/market/candles?" + urllib.parse.urlencode(sorted({"instId": inst, "bar": BAR[tf], "limit": "300"}.items()))
            return O.parse_candles(b["symbol"], tf, fx[key]["data"])
        c15, c1h, c4h = cd("15m"), cd("1h"), cd("4h")
        ch = lambda c, k: round((c.close[-1] / c.close[-1 - k] - 1) * 100, 2)
        assert b["chg_1h"] == pytest.approx(ch(c15, 4), abs=0.011) and b["chg_4h"] == pytest.approx(ch(c1h, 4), abs=0.011)
        assert b["chg_7d"] == pytest.approx(ch(c4h, 42), abs=0.011)
        hist = I.macd(c1h.close)[2][-1]
        assert b["macd_1h"] == ("bullish" if hist > 0 else "bearish")
        assert b["macd_hist_pct"] == pytest.approx(round(hist / c1h.close[-1] * 100, 4), abs=1.5e-4)
        e20, e50, last = I.ema(c15.close, 20)[-1], I.ema(c15.close, 50)[-1], c15.close[-1]
        assert b["trend_15m"] == ("up" if last > e50 and e20 > e50 else "down" if last < e50 and e20 < e50 else "mixed")
        tf = out.parent / "candles" / f"{b['symbol']}-1h.json"
        saved = json.loads(tf.read_text())
        assert saved["generated_at"] == NOW and len(saved["candles"]) == len(c1h.close) and saved["candles"][-1][4] == c1h.close[-1]
    kinds = {f for r in ph["rows"] for f in r["flags"]}
    assert {"PUMP", "BREAKOUT", "VOLUME", "ALTCOIN"} <= kinds, kinds


@pytest.mark.skipif(shutil.which("php") is None, reason="php not installed")
@pytest.mark.parametrize("rsi,ev,expect", [(30.0, [2, "CHOCH_UP", 1.0], "REVERSAL"), (70.0, [1, "CHOCH_DOWN", 1.0], "REVERSAL"),
                                            (30.0, [6, "CHOCH_UP", 1.0], None), (50.0, [2, "CHOCH_UP", 1.0], None)])
def test_reversal_rule_matches(rsi, ev, expect):
    from types import SimpleNamespace as NS

    from kxfutures import scanners
    closes = [100.0 + i * 0.01 for i in range(40)]
    tf = NS(closes=np.array(closes), rvol=1.2, high=np.array(closes) + 0.1, low=np.array(closes) - 0.1, n=40, close=closes[-1],
            rsi=rsi, last_event=tuple(ev))
    t = {"last": 100.4, "open24h": 100.0}
    py = [h["scanner"] for h in scanners.scan_symbol("XUSDT", tf, t)]
    f = {"closes": closes, "rvol": 1.2, "high": [c + 0.1 for c in closes], "low": [c - 0.1 for c in closes], "n": 40, "close": closes[-1],
         "rsi": rsi, "last_event": ev}
    code = ("include '%s'; echo json_encode(array_column(scan_symbol('XUSDT', json_decode('%s', true), "
            "['last'=>100.4,'open24h'=>100.0]), 0));" % (PHP, json.dumps(f)))
    out = subprocess.run(["php", "-r", code], capture_output=True, text=True)
    assert out.returncode == 0, out.stderr
    assert json.loads(out.stdout) == py
    assert ("REVERSAL" in py) == (expect == "REVERSAL")


@pytest.mark.skipif(shutil.which("php") is None, reason="php not installed")
def test_failure_keeps_old_file_and_logs(tmp_path):
    fx = make_fixture()
    fx["/api/v5/market/tickers?instType=SWAP"]["data"] = fx["/api/v5/market/tickers?instType=SWAP"]["data"][:10]   # too few coins
    f = tmp_path / "fx.json"
    f.write_text(json.dumps(fx))
    out, log = tmp_path / "scanner.json", tmp_path / "log.txt"
    out.write_text('{"old": true}')
    env = {"FX_FIXTURE": str(f), "FX_NOW_MS": str(NOW), "PATH": "/usr/bin:/bin"}
    r = subprocess.run(["php", str(PHP), str(out), str(log)], env=env, capture_output=True, text=True)
    assert r.returncode == 1
    assert out.read_text() == '{"old": true}' and not (tmp_path / "scanner.json.tmp").exists()
    assert "FAIL" in log.read_text() and "old file kept" in log.read_text()
    # an API outage (missing responses) must also leave the old file in place
    f.write_text(json.dumps({}))
    r = subprocess.run(["php", str(PHP), str(out), str(log)], env=env, capture_output=True, text=True)
    assert r.returncode == 1 and out.read_text() == '{"old": true}'
