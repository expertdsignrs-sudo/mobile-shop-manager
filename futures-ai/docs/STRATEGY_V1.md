# Knowlixa Futures AI: Strategy V1.0 (technical specification)

Status: research draft. Not validated. Not shown on the website. No trading, no order execution, no claim of profit.
Code: `kxfutures/research/` (strategy in `v1.py`, costs in `sim.py`, portfolio rules in `portfolio.py`, evaluation in `runner.py`).
Original failed V0 results are preserved unedited in `results/v0_original/`.

## 1. Purpose and honesty rules
V1 is a hypothesis, not a product. Every number below was fixed before any V1 result was seen. The tests are designed so the
strategy can fail, and every outcome (including losing runs) is reported.

1. All data is free public OKX market data. No paid service.
2. Data is split in time: Development 50%, Validation 25%, Final 25%. Only the Development period may be looked at while
   the logic is being studied. Validation is used once per frozen version. The Final period is sealed (the code refuses to run it
   without an explicit flag) and is evaluated exactly once, after the logic is frozen.
3. Nothing is optimised on Validation or Final data. If a change is made after seeing Validation results, that version is
   discarded as "validated" and needs a new, untouched period.
4. Diagnostics and baselines run before any optimisation.
5. Costs are always on: OKX fees, slippage by liquidity tier, and funding.

## 2. Universe and data quality
* OKX USDT-margined linear perpetuals. Top 60 by average traded value over the sample, chosen from the 70 most liquid at start.
  A coin is dropped if it has fewer than about 170 days of 5-minute history or more than 0.2% missing candles.
* Known bias: the universe is today's liquid coins, so coins that were delisted or collapsed earlier are missing (survivorship bias).
  Results can look better than live results because of this. It is disclosed, not corrected.
* Base data: 5-minute candles, about 180 days. 15m, 1h and 4h bars are built from them. A higher-timeframe bar is used only after
  it has fully closed. The first 35 days are warm-up (4h EMA200 needs about 33 days). Decisions are taken at the close of a 5-minute bar;
  entries fill at the open of the next bar.
* Funding: OKX funding-rate history where available. Where it is not available, a conservative 0.01% per 8 hours is charged against
  the position whatever its side.

## 3. Indicators (all computed in `indicators.py`, covered by unit tests)
EMA 20/50/200, RSI 14, MACD 12-26-9 histogram, ADX 14 with +DI and -DI, ATR 14, relative volume (bar volume divided by the average
of the 20 bars before it), confirmed swing highs and lows (3 bars each side, known only 3 bars after they form), funding rate.

## 4. Classifications
Each side (LONG, SHORT) of each coin gets a score of 0 to 100 per mode.
* AVOID: any hard filter fails, or score below 45.
* WAIT: score 45 to 59.
* Weak Opportunity: score 60 to 74.
* Strong Candidate: score 75 or higher.
The thresholds are experimental starting points. A trade is only simulated when the trigger candle has fired and the class is
Weak Opportunity or better. "Strong only" is reported separately to test whether higher scores are actually better.

## 5. Hard filters (a failure means AVOID)
* Funding not crowded: no LONG when funding is above +0.05% per 8h, no SHORT when below -0.05%.
* Volatility inside a tradable range (scalp: ATR(15m) between 0.15% and 3% of price; swing: ATR(1h) between 0.3% and 5%).
* Stop not wider than 3 ATR (scalp) or 4 ATR (swing).
* Cost awareness (new in V1, because V0 lost about 0.18R per trade to costs on tight stops): the stop distance must be at least
  4 times the round-trip fee plus slippage.
* Higher-timeframe trend not against the trade (scalp: 4h must not show both close and EMA20 on the wrong side of EMA50;
  swing: full 4h alignment, see below).

## 6. Scalp mode (trend on 1h/4h, pullback on 15m, trigger on 5m)
Mirror every rule for SHORT.

| Block | Points | Condition (LONG) |
|---|---|---|
| Trend | 30 | 1h EMA20 above EMA50 (6); 1h close above EMA50 (6); 1h ADX at least 20 (8); 1h +DI above -DI (5); 4h EMA20 above EMA50 (5) |
| Setup | 20 | a 15m low within the last 8 bars reached the 15m EMA20 plus 0.3 ATR (10); 15m RSI between 40 and 65 (5); 15m MACD histogram rising (5) |
| Trigger | 20 | 5m close above the previous 5m high (8); 5m close above 5m EMA20 (4); 5m MACD histogram positive or rising (4); 5m RSI between 50 and 75 (4) |
| Volume | 15 | 5m relative volume at least 1.2 (8), at least 2.0 (+4); 15m relative volume at least 1 (3) |
| Futures | 15 | funding not crowded (7); coin in the 30 most liquid (4); funding sign favours the trade (4) |

Stop: the farther of (last confirmed 15m swing low minus 0.2 ATR) and 1.5 ATR(15m).
Maximum holding time: 12 hours. Entry requires the trigger (5m close above the previous 5m high; for SHORT, below the previous low).

## 7. Swing mode (trend and structure on 4h, pullback and trigger on 1h)
Decisions only on 1-hour closes.

| Block | Points | Condition (LONG) |
|---|---|---|
| Trend | 25 | 4h EMA20 > EMA50 > EMA200 with close above EMA50 (12); 4h ADX at least 25 (6); 1h EMA20 above EMA50 (6); 4h +DI above -DI (6); scaled to 25 |
| Setup | 20 | a 1h low within the last 10 bars reached the 1h EMA20 plus 0.3 ATR (10); 1h RSI between 40 and 62 (6); 1h MACD histogram rising (4) |
| Trigger | 20 | 1h close above the previous 1h high (10); 1h close above EMA20 (5); 1h RSI rising (5) |
| Volume | 10 | 1h relative volume at least 1.0 (5), at least 1.5 (+5) |
| Structure | 10 | 4h last confirmed swing low higher than the one before (5); 1h close above the last confirmed 1h swing high (5) |
| Futures | 15 | funding not crowded (8); funding sign favours the trade (4); coin in the 30 most liquid (3) |

Hard filters add: full 4h alignment and 4h ADX at least 18. Stop: the farther of (last confirmed 1h swing low minus 0.2 ATR) and
2 ATR(1h). Maximum holding time: 10 days.

## 8. Targets and exits
* Initial test hypotheses: take profit at 1.5R, 2R and 3R (1:1.5, 1:2, 1:3), closing 40%, 30% and 30% of the position.
* After the first target is hit, the stop moves to the entry price.
* If a stop and a target fall inside the same 5-minute bar, the stop is assumed to have been hit first.
* A trade still open at its time limit is closed at the market.

## 9. Risk management ("balanced")
Risk 0.5% of equity per trade (sized from the stop distance), at most 1.5% risk open at once (three trades), trading stops for the
rest of the UTC day after a 2% daily loss, and for the rest of the day after three losing trades in a row. These rules are applied
in the portfolio replay, and skipped trades are counted. Leverage is whatever the stop distance implies and is not capped here; the
live product would need a leverage cap.

## 10. Cost model
* Fees (OKX regular tier, assumed): 0.05% taker on entry, stop exits and time exits; 0.02% maker on take-profit exits.
  Higher VIP tiers pay less; the assumption is the conservative one for a retail account.
* Slippage per side on market orders, by liquidity rank: top 10 coins 0.02%, ranks 11 to 30 0.04%, others 0.08%. These are
  assumptions, not measurements. Order-book depth history is not free, so real slippage in fast markets can be worse.
* Funding: real history where it exists; otherwise 0.01% per 8 hours charged as a cost. Longs pay positive funding and shorts receive it.
* Every trade reports gross R and net R with fee, slippage and funding shown separately.

## 11. Baselines and diagnostics (run before any optimisation)
Same universe, period, stop rules, targets, costs and cost filters; only the entry signal differs.
1. Random direction at randomly chosen eligible times, same number of trades per coin, 15 draws. V1's average R is placed within
   this distribution (5th to 95th percentile).
2. Always LONG at random times, and always SHORT at random times. These show the market's own drift during the period.
3. Simple EMA cross: 15m EMA20/50 cross (scalp) and 1h EMA20/50 cross with ADX at least 20 (swing).
4. V0 original engines: preserved results only (different data window); a same-window re-run is a later step.
Diagnostics: gross versus net R, cost split, long versus short, liquidity tier, exit outcome mix, average best and worst excursion
in R (tells whether exits or entries are the problem), average stop size, holding time, portfolio return and drawdown.

## 12. What counts as passing independent validation (fixed in advance)
All of these on the Validation period, then again on the sealed Final period, without any change in between:
1. At least 200 trades in the mode.
2. Net average R above zero, and the lower end of its 95% confidence interval above zero.
3. Net average R above the 95th percentile of the random-direction baseline.
4. Positive net result in both LONG and SHORT trades, or an explicit explanation if one side is excluded.
5. Portfolio replay maximum drawdown under 15% with the risk rules above.
6. Not dependent on a few coins: results hold when the best three coins are removed.
A mode that fails is not shown as a signal. A pass would still not mean future profit.

## 13. Known limitations
Survivorship bias; about six months of data in one market regime; slippage and fee tiers are assumptions; no order-book or
open-interest history (so those inputs are not used in V1); exits inside a 5-minute bar are approximated; one trade per coin at a time;
the portfolio replay ignores exchange margin limits and rate limits. The live feed publishes market facts only, never entries or stops.
