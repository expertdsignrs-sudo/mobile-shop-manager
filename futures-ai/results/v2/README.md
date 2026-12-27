# V2 results log
- Stage 1 Development: CI run 52095947321, PASS_STAGE1 (dev_result.json).
- Stage 2 Validation, first attempt: CI run 52096200593 crashed while writing its report (numpy bool not JSON serialisable). No result was printed or saved, so nothing was seen. The fix only changes serialisation (bool casts + json default); no strategy, parameter, gate or data logic changed. The stage guard still allows exactly one completed Validation run.
- Stage 2 Validation (35.5 days): CI run 52096450709, all 7 gates passed (226 trades, net +0.426R, but 216 of 226 were SHORTs in a falling market; matched random timing averaged +0.337R, 95th percentile 0.420). Saved as val_result.json.
- Stage 3 Final (35.5 days, sealed until Stage 2 passed): CI run 52096713222. FAILED: 188 trades, net -0.142R (CI -0.316 to +0.032), PF 0.78, portfolio -4.52%, max drawdown 5.81%; matched random timing +0.072R (90th pct 0.229). Saved as final_result.json.
- Verdict: V2 REJECTED per pre-registration. No second attempt on this data. The site keeps only the Research Scanner.
