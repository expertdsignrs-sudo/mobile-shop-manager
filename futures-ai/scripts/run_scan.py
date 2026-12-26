"""One real scan against OKX. Usage (from futures-ai/): python scripts/run_scan.py [out.json] [previous.json]"""
import json
import sys
from pathlib import Path

sys.path.insert(0, ".")
from kxfutures import scan  # noqa: E402
from kxfutures.okx import OkxExchange  # noqa: E402

out = sys.argv[1] if len(sys.argv) > 1 else "signals.json"
prev = json.loads(Path(sys.argv[2]).read_text()) if len(sys.argv) > 2 and Path(sys.argv[2]).exists() else None
payload = scan.run(OkxExchange(), prev, top_n=40)
scan.write(payload, out)
sig = payload["signals"]
print(f"scanned {payload['symbols_scanned']}, skipped {len(payload['symbols_skipped'])}, "
      f"open signals {len(sig)}, scanner hits {len(payload['scanner_hits'])}, no_signal={payload['no_signal']}")
for s in sig[:10]:
    print(f"{s['symbol']:14} {s['mode']:5} {s['direction']:5} score {s['score']:5} {s['label']:11} {s['status']} rr {s['rr']}")
for k in payload["symbols_skipped"][:10]:
    print("skipped", k)
