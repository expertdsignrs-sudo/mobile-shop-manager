"""Exchange-neutral market data types, validation and the adapter interface."""
from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass

import numpy as np

TIMEFRAME_MS = {"1m": 60_000, "5m": 300_000, "15m": 900_000, "1h": 3_600_000, "4h": 14_400_000}


class DataError(Exception):
    """Market data that cannot be trusted."""


@dataclass
class Candles:
    symbol: str
    timeframe: str
    ts: np.ndarray      # bar open time, ms, ascending
    open: np.ndarray
    high: np.ndarray
    low: np.ndarray
    close: np.ndarray
    volume: np.ndarray  # base-currency volume
    quote_volume: np.ndarray

    def __len__(self) -> int:
        return len(self.ts)


@dataclass
class Instrument:
    symbol: str          # exchange-neutral, e.g. BTCUSDT
    native_id: str       # exchange id, e.g. BTC-USDT-SWAP
    tick_size: float
    contract_value: float
    min_size: float


def validate_candles(c: Candles, now_ms: int, min_bars: int = 1, max_age_bars: float = 3.0) -> None:
    """Raise DataError when candles are unusable: too few, unsorted, duplicated, gapped, impossible prices or stale."""
    step = TIMEFRAME_MS[c.timeframe]
    n = len(c)
    if n < min_bars:
        raise DataError(f"{c.symbol} {c.timeframe}: {n} bars, need {min_bars}")
    if n == 0:
        return
    for name in ("open", "high", "low", "close", "volume"):
        if not np.all(np.isfinite(getattr(c, name))):
            raise DataError(f"{c.symbol} {c.timeframe}: non-finite {name}")
    d = np.diff(c.ts)
    if n > 1 and np.any(d <= 0):
        raise DataError(f"{c.symbol} {c.timeframe}: timestamps not strictly ascending (duplicates or disorder)")
    if n > 1 and np.any(d != step):
        raise DataError(f"{c.symbol} {c.timeframe}: gap in candles")
    if np.any(c.low <= 0) or np.any(c.high < c.low) or np.any(c.high < np.maximum(c.open, c.close)) \
            or np.any(c.low > np.minimum(c.open, c.close)) or np.any(c.volume < 0):
        raise DataError(f"{c.symbol} {c.timeframe}: impossible OHLCV values")
    if now_ms - (int(c.ts[-1]) + step) > max_age_bars * step:
        raise DataError(f"{c.symbol} {c.timeframe}: stale, last bar closed too long ago")


class Exchange(ABC):
    """Everything the scanner needs from an exchange. Add a new exchange by implementing this class."""

    name: str

    @abstractmethod
    def instruments(self) -> list[Instrument]: ...

    @abstractmethod
    def tickers(self) -> dict[str, dict]:
        """symbol -> {last, open24h, high24h, low24h, quote_volume24h, ts}"""

    @abstractmethod
    def candles(self, symbol: str, timeframe: str, limit: int = 300) -> Candles:
        """Closed candles only, ascending. The still-forming bar is dropped."""

    @abstractmethod
    def funding_rate(self, symbol: str) -> float | None: ...

    @abstractmethod
    def open_interest(self, symbol: str) -> float | None: ...

    @abstractmethod
    def order_book(self, symbol: str, depth: int = 20) -> dict:
        """{'bids': [(price, size)], 'asks': [(price, size)]}, best first."""
