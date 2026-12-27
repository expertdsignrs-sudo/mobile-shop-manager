# Strategy V2.0: pre-registration (written BEFORE any V2 result exists)

This file is committed and pushed before the V2 code is run. It fixes the hypothesis, every parameter and every pass/fail
rule. Changing any of it after a result is seen makes that version invalid.

## What V2 is
One hypothesis only: **in a market where Bitcoin is trending, altcoins that are clearly outperforming (or underperforming)
Bitcoin keep doing so for a few days, and a swing pullback entry in that direction beats entering at a random time.**

Scalping is suspended. V2 is swing-only. V2 is "V1 swing plus a Bitcoin-relative-strength gate". Nothing else changes: same
swing score, same Weak-or-better threshold (score at least 60) and trigger, same stops, same targets (1.5R, 2R, 3R,
40/30/30, stop to entry after the first target), same 10-day limit, same costs (OKX fees, slippage tiers, real funding),
same balanced risk rules.

## Honest disclosure about the data
The idea of using relative strength was chosen after seeing V1's Development-period results (V1 swing longs did better than
shorts, and always-long beat V1). The Development period is therefore NOT independent evidence for V2. It is only a first
gate. Validation and Final data have not been looked at by anyone.

## The added rules (the only new parameters)
* Universe: the same 60 coins as V1, minus BTC (the benchmark) and minus coins that are not cryptocurrencies:
  NVDA, MSTR, SOXS, SOXL, SNDK, SKHYNIX, MU, CL, XAU, SPCX, KORU, ANTHROPIC. (List fixed here, not derived from results.)
* Relative strength line: RS = coin 4h close divided by BTC 4h close, using only fully closed 4h bars.
* RS change: RS now divided by RS 20 four-hour bars earlier (about 3.3 days), minus 1.
* Rank: at every hourly decision, the RS change of each coin is ranked against all other coins (at least 20 coins required).
* LONG allowed only if: RS change is above 0, rank is in the top 30%, and BTC 4h close is above BTC 4h EMA50.
* SHORT allowed only if: RS change is below 0, rank is in the bottom 30%, and BTC 4h close is below BTC 4h EMA50.
* All V1 swing hard filters and the V1 swing score still apply.
No parameter will be changed after the first Development run (20 bars, 30%, EMA50 are the only choices and were not searched).

## Baselines (all with the same stops, targets and costs)
1. Matched random timing: for each coin, the same number of LONG and SHORT trades as V2 took, at random eligible hourly times in
   the same period. 20 draws. This cancels out the market's drift and the coin mix. It is the main statistical test.
2. V1 swing on the same coins and period.
3. Always-long and always-short at random times.

## Stages and gates (all must pass, in order, no retries)
**Stage 1, Development (one run).** Pass if: at least 100 trades; net average R above 0; net average R above the 90th percentile
of the matched random-timing baseline. If this fails, V2 is rejected and nothing else is run.

**Stage 2, Validation (one run, only if Stage 1 passed; code frozen).** All of:
 1. at least 80 trades;
 2. net average R at least +0.05 and above the 95th percentile of the matched random-timing baseline;
 3. portfolio replay (balanced risk rules): return above 0 and maximum drawdown below 10%;
 4. LONG and SHORT each have net average R above -0.05 (a side with fewer than 20 trades is reported as insufficient and that
    side will not be shown as a signal);
 5. after removing the three coins with the highest total R, net average R is still above 0;
 6. with slippage doubled, net average R is still above 0.

**Stage 3, Final (one run, only if Stage 2 passed; code frozen; sealed until then).** All of: at least 50 trades; net average R
above 0; above the 90th percentile of the matched baseline; portfolio return above 0 and maximum drawdown below 10%.

## Outcomes
* Any gate failed: V2 is rejected. The website keeps only the Research Scanner (market facts, no LONG/SHORT recommendations).
  No second attempt on the same data. A new idea needs new, later data.
* All gates passed: V2 may be shown only as "Experimental paper-trading signals", with its limits stated. It is still not
  proof of future profit, and there is no real-money execution, no exchange connection and no automatic trading.
