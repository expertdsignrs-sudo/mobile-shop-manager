# Backtest findings (Knowlixa Futures AI)

Tested on real OKX history: 12 of the most liquid USDT perpetuals, a test window of about 61 days after a 35-day warm-up,
5-minute candles aggregated to 15m, 1h and 4h. Rules were fixed before the run (see `kxfutures/backtest.py`). Costs: taker
fee 0.05% and slippage 0.03% per side, funding 0.01% per 8 hours. Order book, open interest and funding history are not
available free, so the "futures" part of the score was held neutral in the test.

| Run | Mode | Trades | Win rate | Average result per trade | Profit factor |
|---|---|---|---|---|---|
| With costs (run 51935476042) | scalp | 681 | 39.5% | -0.22R | 0.69 |
| With costs (run 51935476042) | swing | 144 | 36.8% | -0.13R | 0.79 |
| With costs (run 51954846373) | scalp | 656 | 37.3% | -0.25R | 0.66 |
| With costs (run 51954846373) | swing | 137 | 38.7% | -0.08R | 0.86 |
| Costs set to zero (same run) | scalp | 547 | 39.7% | -0.06R | 0.89 |
| Costs set to zero (same run) | swing | 140 | 42.9% | +0.01R | 1.02 |

(The two "with costs" runs differ because the data window moved forward by a few hours between runs.)

Walk-forward: the score threshold was chosen on the first third of the data and judged on the last two thirds, which it
never saw. Out of sample the result stayed negative in every run, for scalp and for swing.

## What this means
* The scoring engines show no edge. Before costs they are about break-even; after costs they lose.
* Higher scores did not give better results, so the 0-100 score does not rank trades usefully.
* Costs alone took about 0.18R off every scalp trade.
* One 60-day window and 12 coins is a small sample, and it was a mostly falling market. A negative result here does not
  prove no strategy can work, but it gives no reason to trust these signals.

## Decision (owner, 26 Dec 2026)
The public page shows market conditions only (movement, volume, trend, momentum, funding, scanner flags). It does not show
entries, stops, targets or buy/sell labels. Any new strategy must beat costs on data it has never been tuned on before it
is shown as a signal.
