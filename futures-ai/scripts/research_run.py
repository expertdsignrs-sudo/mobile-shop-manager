"""Evaluate Strategy V1 and its baselines on cached history.
Usage: research_run.py data_dir period out.json      period: dev | val   (the sealed final period needs research_final.py)"""
import json
import sys
from pathlib import Path

sys.path.insert(0, ".")
from kxfutures.research import runner  # noqa: E402

folder, period, out = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3])
if period not in ("dev", "val"):
    sys.exit("only dev or val here; the final period is sealed")
rep = runner.run(folder, period)
runner.write(rep, out)
print(json.dumps(rep, indent=1))
