"""Run Strategy V2 for one period. Usage: research_v2.py data_dir period out.json   (period: dev | val | final)
The stage guards in runner_v2 enforce the pre-registered order and forbid reruns."""
import json
import sys
from pathlib import Path

sys.path.insert(0, ".")
from kxfutures.research import runner_v2  # noqa: E402

folder, period, out = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3])
rep = runner_v2.run(folder, period)


def _js(o):
    import numpy as np
    if isinstance(o, np.generic):
        return o.item()
    raise TypeError(type(o))


out.write_text(json.dumps(rep, indent=1, default=_js))
slim = {k: v for k, v in rep.items() if k != "trades"}
print(json.dumps(slim, indent=1, default=_js))
print("VERDICT", rep["verdict"])
