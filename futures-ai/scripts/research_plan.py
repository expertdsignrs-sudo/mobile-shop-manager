"""Print the research universe as JSON (candidate symbols by 24h volume, best first)."""
import json
import sys

sys.path.insert(0, ".")
from kxfutures.okx import OkxExchange  # noqa: E402
from kxfutures.research.data import plan_universe  # noqa: E402

syms = plan_universe(OkxExchange(), int(sys.argv[1]) if len(sys.argv) > 1 else 60)
print(json.dumps(syms))
