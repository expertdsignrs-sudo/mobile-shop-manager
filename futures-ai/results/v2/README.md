# V2 results log
- Stage 1 Development: CI run 52095947321, PASS_STAGE1 (dev_result.json).
- Stage 2 Validation, first attempt: CI run 52096200593 crashed while writing its report (numpy bool not JSON serialisable). No result was printed or saved, so nothing was seen. The fix only changes serialisation (bool casts + json default); no strategy, parameter, gate or data logic changed. The stage guard still allows exactly one completed Validation run.
