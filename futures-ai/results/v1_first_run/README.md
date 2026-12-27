# Strategy V1.0, first backtest (Development period only)

Run 52062631971 (GitHub Actions), 60 OKX USDT perpetuals, 71-day Development window, 5-minute data, costs on.
Validation and Final periods were NOT run and remain sealed. Raw numbers: `dev_run_52062631971.json`.
An earlier attempt (run 52059218130) produced no result because a downloader bug capped history at 139 days and every coin
was rejected; it was fixed and rerun. Nothing from that attempt is reported.

| | Trades | Win rate | Gross avg R | Net avg R (95% CI) | Profit factor |
|---|---|---|---|---|---|
| Scalp, Weak+ | 11,215 | 40.5% | +0.003 | -0.137 (-0.160 to -0.114) | 0.79 |
| Scalp, Strong only | 2,758 | 39.9% | 0.000 | -0.142 (-0.190 to -0.095) | 0.78 |
| Swing, Weak+ | 1,189 | 44.4% | +0.118 | +0.044 (-0.031 to +0.120) | 1.07 |
| Swing, Strong only | 526 | 42.0% | +0.075 | +0.003 (-0.111 to +0.117) | 1.00 |

Baselines on the same window, stops, targets and costs (average net R per trade):
* Scalp: random direction -0.161, always long -0.112, always short -0.201, EMA cross -0.142.
* Swing: random direction -0.085, always long +0.075, always short -0.216, EMA cross -0.065.

Portfolio replay with the balanced risk rules: scalp -36.1% (max drawdown 38.7%, 475 trades taken of 11,215 signals);
swing -2.9% (max drawdown 6.7%, 91 taken of 1,189).

Verdict against the pre-declared criteria (STRATEGY_V1.md section 12): FAIL for both modes. Not sent to Validation.
