"""OKX public REST adapter (USDT-margined perpetual swaps). No API key is used or needed."""
from __future__ import annotations

import time

import numpy as np
import requests

from .market import Candles, DataError, Exchange, Instrument

BASE = "https://www.okx.com"
BAR = {"1m": "1m", "5m": "5m", "15m": "15m", "1h": "1H", "4h": "4H"}


def to_symbol(inst_id: str) -> str:
    return inst_id.replace("-SWAP", "").replace("-", "")


def parse_instruments(rows: list[dict]) -> list[Instrument]:
    out = []
    for r in rows:
        if r.get("instType") != "SWAP" or r.get("settleCcy") != "USDT" or r.get("ctType") != "linear" \
                or r.get("state") != "live":
            continue
        try:
            out.append(Instrument(to_symbol(r["instId"]), r["instId"], float(r["tickSz"]),
                                  float(r["ctVal"]), float(r["minSz"])))
        except (KeyError, ValueError):
            continue
    return out


def parse_candles(symbol: str, timeframe: str, rows: list[list[str]]) -> Candles:
    """OKX returns newest first as [ts, o, h, l, c, vol(contracts), volCcy(base), volCcyQuote, confirm].
    Unconfirmed (still forming) bars are dropped, duplicates removed, order made ascending."""
    seen, recs = set(), []
    for r in rows:
        if len(r) < 9 or r[8] != "1":
            continue
        ts = int(r[0])
        if ts in seen:
            continue
        seen.add(ts)
        recs.append((ts, float(r[1]), float(r[2]), float(r[3]), float(r[4]), float(r[6]), float(r[7])))
    recs.sort(key=lambda x: x[0])
    a = np.array(recs, dtype=float).reshape(-1, 7)
    return Candles(symbol, timeframe, a[:, 0].astype(np.int64), a[:, 1], a[:, 2], a[:, 3], a[:, 4], a[:, 5], a[:, 6])


class OkxExchange(Exchange):
    name = "okx"

    def __init__(self, session: requests.Session | None = None, pause: float = 0.12, retries: int = 4):
        self.s = session or requests.Session()
        self.pause = pause
        self.retries = retries
        self._native: dict[str, str] = {}

    def _get(self, path: str, params: dict) -> list:
        err = None
        for attempt in range(self.retries):
            time.sleep(self.pause)
            try:
                r = self.s.get(BASE + path, params=params, timeout=15)
                if r.status_code == 429:
                    time.sleep(1.5 * (attempt + 1))
                    err = "rate limited (429)"
                    continue
                r.raise_for_status()
                j = r.json()
                if j.get("code") != "0":
                    if j.get("code") == "50011":  # OKX too many requests
                        time.sleep(1.5 * (attempt + 1))
                        err = "rate limited (50011)"
                        continue
                    raise DataError(f"OKX {path}: code {j.get('code')} {j.get('msg')}")
                return j["data"]
            except (requests.RequestException, ValueError) as e:
                err = str(e)
                time.sleep(0.5 * (attempt + 1))
        raise DataError(f"OKX {path} failed after {self.retries} tries: {err}")

    def instruments(self) -> list[Instrument]:
        ins = parse_instruments(self._get("/api/v5/public/instruments", {"instType": "SWAP"}))
        self._native = {i.symbol: i.native_id for i in ins}
        return ins

    def _id(self, symbol: str) -> str:
        if not self._native:
            self.instruments()
        try:
            return self._native[symbol]
        except KeyError:
            raise DataError(f"unknown symbol {symbol}") from None

    def tickers(self) -> dict[str, dict]:
        out = {}
        for r in self._get("/api/v5/market/tickers", {"instType": "SWAP"}):
            if not r["instId"].endswith("-USDT-SWAP"):
                continue
            try:
                out[to_symbol(r["instId"])] = {
                    "last": float(r["last"]), "open24h": float(r["open24h"]), "high24h": float(r["high24h"]),
                    "low24h": float(r["low24h"]), "quote_volume24h": float(r["volCcy24h"]) * float(r["last"]),
                    "ts": int(r["ts"])}
            except (KeyError, ValueError):
                continue
        return out

    def candles(self, symbol: str, timeframe: str, limit: int = 300) -> Candles:
        rows = self._get("/api/v5/market/candles", {"instId": self._id(symbol), "bar": BAR[timeframe],
                                                     "limit": str(min(limit, 300))})
        return parse_candles(symbol, timeframe, rows)

    def funding_rate(self, symbol: str) -> float | None:
        d = self._get("/api/v5/public/funding-rate", {"instId": self._id(symbol)})
        try:
            return float(d[0]["fundingRate"])
        except (IndexError, KeyError, ValueError):
            return None

    def funding_history(self, symbol: str, max_pages: int = 12) -> list[tuple[int, float]]:
        """[(funding_time_ms, rate)] ascending. OKX keeps only a limited window, so older periods come back empty."""
        out, after = {}, None
        for _ in range(max_pages):
            p = {"instId": self._id(symbol), "limit": "100"}
            if after:
                p["after"] = after
            page = self._get("/api/v5/public/funding-rate-history", p)
            if not page:
                break
            for r in page:
                try:
                    out[int(r["fundingTime"])] = float(r.get("realizedRate") or r["fundingRate"])
                except (KeyError, ValueError):
                    continue
            after = page[-1]["fundingTime"]
            if len(page) < 100:
                break
        return sorted(out.items())

    def open_interest(self, symbol: str) -> float | None:
        d = self._get("/api/v5/public/open-interest", {"instType": "SWAP", "instId": self._id(symbol)})
        try:
            return float(d[0]["oiCcy"])
        except (IndexError, KeyError, ValueError):
            return None

    def order_book(self, symbol: str, depth: int = 20) -> dict:
        d = self._get("/api/v5/market/books", {"instId": self._id(symbol), "sz": str(depth)})
        try:
            return {"bids": [(float(x[0]), float(x[1])) for x in d[0]["bids"]],
                    "asks": [(float(x[0]), float(x[1])) for x in d[0]["asks"]]}
        except (IndexError, KeyError, ValueError):
            raise DataError(f"bad order book for {symbol}") from None
