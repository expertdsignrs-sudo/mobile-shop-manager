import numpy as np
import pytest

from kxfutures.market import Candles, DataError, validate_candles
from kxfutures.okx import OkxExchange, parse_candles, parse_instruments, to_symbol

MIN5 = 300_000


def row(ts, o=10, h=11, l=9, c=10.5, confirm="1"):
    return [str(ts), str(o), str(h), str(l), str(c), "100", "50", "500", confirm]


def candles(ts_list, tf="5m"):
    n = len(ts_list)
    z = np.full(n, 10.0)
    return Candles("BTCUSDT", tf, np.array(ts_list, dtype=np.int64), z, z + 1, z - 1, z, z, z)


def test_symbol_mapping():
    assert to_symbol("BTC-USDT-SWAP") == "BTCUSDT"


def test_instrument_filter():
    rows = [
        {"instType": "SWAP", "instId": "BTC-USDT-SWAP", "settleCcy": "USDT", "ctType": "linear", "state": "live", "tickSz": "0.1", "ctVal": "0.01", "minSz": "1"},
        {"instType": "SWAP", "instId": "BTC-USD-SWAP", "settleCcy": "BTC", "ctType": "inverse", "state": "live", "tickSz": "0.1", "ctVal": "100", "minSz": "1"},
        {"instType": "SWAP", "instId": "OLD-USDT-SWAP", "settleCcy": "USDT", "ctType": "linear", "state": "suspend", "tickSz": "1", "ctVal": "1", "minSz": "1"},
        {"instType": "SWAP", "instId": "BAD-USDT-SWAP", "settleCcy": "USDT", "ctType": "linear", "state": "live"},
    ]
    out = parse_instruments(rows)
    assert [i.symbol for i in out] == ["BTCUSDT"]


def test_parse_candles_orders_dedupes_drops_forming():
    rows = [row(3 * MIN5, confirm="0"), row(2 * MIN5), row(MIN5), row(MIN5), row(0)]
    c = parse_candles("BTCUSDT", "5m", rows)
    assert list(c.ts) == [0, MIN5, 2 * MIN5]
    assert c.volume[0] == 50 and c.quote_volume[0] == 500


def test_parse_candles_empty():
    assert len(parse_candles("X", "5m", [])) == 0


def test_validate_ok():
    c = candles([0, MIN5, 2 * MIN5])
    validate_candles(c, now_ms=3 * MIN5 + 1000, min_bars=3)


def test_validate_rejections():
    now = 3 * MIN5
    with pytest.raises(DataError, match="need"):
        validate_candles(candles([0]), now, min_bars=5)
    with pytest.raises(DataError, match="gap"):
        validate_candles(candles([0, MIN5, 3 * MIN5]), now + MIN5)
    with pytest.raises(DataError, match="ascending"):
        validate_candles(candles([0, MIN5, MIN5]), now)
    with pytest.raises(DataError, match="stale"):
        validate_candles(candles([0, MIN5]), 20 * MIN5)
    bad = candles([0, MIN5])
    bad.high[1] = 5.0
    with pytest.raises(DataError, match="impossible"):
        validate_candles(bad, now)
    nan = candles([0, MIN5])
    nan.close[0] = np.nan
    with pytest.raises(DataError, match="non-finite"):
        validate_candles(nan, now)


class FakeSession:
    def __init__(self, responses):
        self.responses = list(responses)
        self.calls = 0

    def get(self, url, params=None, timeout=None):
        self.calls += 1
        return self.responses.pop(0)


class R:
    def __init__(self, status=200, body=None):
        self.status_code = status
        self._b = body

    def raise_for_status(self):
        if self.status_code >= 400:
            import requests
            raise requests.HTTPError(str(self.status_code))

    def json(self):
        return self._b


def test_retry_on_429_then_success():
    s = FakeSession([R(429), R(200, {"code": "0", "data": [1]})])
    ex = OkxExchange(session=s, pause=0)
    import kxfutures.okx as m
    m.time.sleep = lambda *_: None
    assert ex._get("/x", {}) == [1] and s.calls == 2


def test_api_error_code_raises():
    s = FakeSession([R(200, {"code": "51001", "msg": "bad", "data": []})])
    ex = OkxExchange(session=s, pause=0)
    with pytest.raises(DataError, match="51001"):
        ex._get("/x", {})


def test_gives_up_after_retries():
    s = FakeSession([R(500)] * 4)
    ex = OkxExchange(session=s, pause=0, retries=4)
    with pytest.raises(DataError, match="failed after"):
        ex._get("/x", {})
