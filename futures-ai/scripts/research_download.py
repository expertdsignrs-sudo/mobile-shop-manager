"""Download one shard of the universe. Usage: research_download.py '<json list>' shard_index shard_count days out_dir"""
import json
import sys
from pathlib import Path

sys.path.insert(0, ".")
from kxfutures.okx import OkxExchange  # noqa: E402
from kxfutures.research.data import fetch_symbol, write_status  # noqa: E402

syms = json.loads(sys.argv[1])
k, n, days, out = int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), Path(sys.argv[5])
mine = syms[k::n]
ex = OkxExchange(pause=0.13)
ex.instruments()
rows = []
for s in mine:
    r = fetch_symbol(ex, s, days, out, min_days=days - 10)
    print(r, flush=True)
    rows.append(r)
out.mkdir(parents=True, exist_ok=True)
write_status(rows, out / f"status_{k}.json")
