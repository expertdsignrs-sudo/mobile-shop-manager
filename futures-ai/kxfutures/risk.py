"""Position sizing and portfolio guards. Pure functions; state lives in the caller."""
from __future__ import annotations

from dataclasses import dataclass

RISK_PER_TRADE = 0.005      # 0.5% of equity
MAX_OPEN_RISK = 0.015       # 1.5% combined
MAX_DAILY_LOSS = 0.02       # 2%
MAX_CONSECUTIVE_LOSSES = 3
MIN_RR = 2.0


def position_size(equity: float, entry: float, stop: float, risk_fraction: float = RISK_PER_TRADE) -> dict:
    """Units so that hitting the stop loses risk_fraction of equity (before fees/slippage)."""
    dist = abs(entry - stop)
    if equity <= 0 or entry <= 0 or dist <= 0:
        raise ValueError("equity, entry and a stop different from entry are required")
    risk_cash = equity * risk_fraction
    units = risk_cash / dist
    notional = units * entry
    return {"risk_cash": risk_cash, "units": units, "notional": notional, "leverage_needed": notional / equity}


def reward_risk(entry: float, stop: float, target: float, direction: str) -> float:
    risk = (entry - stop) if direction == "LONG" else (stop - entry)
    gain = (target - entry) if direction == "LONG" else (entry - target)
    return gain / risk if risk > 0 else 0.0


@dataclass
class Guard:
    open_risk: float = 0.0          # fraction of equity currently at risk
    day_pnl: float = 0.0            # fraction of equity, today
    consecutive_losses: int = 0

    def allow(self, new_risk: float = RISK_PER_TRADE) -> tuple[bool, str]:
        if self.day_pnl <= -MAX_DAILY_LOSS:
            return False, "daily loss limit reached"
        if self.consecutive_losses >= MAX_CONSECUTIVE_LOSSES:
            return False, "paused after consecutive losses"
        if self.open_risk + new_risk > MAX_OPEN_RISK + 1e-12:
            return False, "combined open risk limit"
        return True, "ok"

    def record(self, pnl_fraction: float) -> None:
        self.day_pnl += pnl_fraction
        self.consecutive_losses = self.consecutive_losses + 1 if pnl_fraction < 0 else 0

    def new_day(self) -> None:
        self.day_pnl = 0.0
