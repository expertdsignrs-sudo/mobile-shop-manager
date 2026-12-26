"""One real market snapshot. Usage (from futures-ai/): python scripts/run_snapshot.py [out.json]"""
import sys

sys.path.insert(0, ".")
from kxfutures import scan, snapshot  # noqa: E402
from kxfutures.okx import OkxExchange  # noqa: E402

p = snapshot.build(OkxExchange(), 60)
scan.write(p, sys.argv[1] if len(sys.argv) > 1 else "scanner.json")
flagged = [r for r in p["rows"] if r["flags"]]
print(f"coins {p['coins']}, skipped {p['skipped']}, flagged {len(flagged)}, market {p['market']}")
for r in sorted(flagged, key=lambda r: -abs(r["change24h"] or 0))[:8]:
    print(r["symbol"], r["change24h"], r["flags"])
