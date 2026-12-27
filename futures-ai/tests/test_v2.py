import json

import numpy as np
import pytest

from kxfutures.research import data as rdata, runner_v2 as v2
from test_research import synth


def _folder(tmp_path, n_alts=24, days=120):
    rdata.save(synth(n=288 * days, drift=0.3, seed=1, sym="BTCUSDT"), [], tmp_path)
    for k in range(n_alts):
        rdata.save(synth(n=288 * days, drift=0.3, seed=100 + k, sym=f"A{k}USDT"), [], tmp_path)
    return tmp_path


def test_v2_runs_and_reports(tmp_path):
    rep = v2.run(_folder(tmp_path), "dev", draws=3, enforce_guard=False)
    assert rep["alt_coins"] == 24 and rep["verdict"] in ("PASS_STAGE1", "FAIL")
    assert set(rep["gates"]) == {"n_at_least_100", "net_avg_r_above_0", "above_90th_pct_of_matched_baseline"}
    assert "matched_random_timing" in rep["baselines"]


def test_rs_gate_direction_and_exclusions(tmp_path):
    data, _ = v2.runner.load_universe(_folder(tmp_path))
    data["NVDAUSDT"] = data["A0USDT"]
    rs = v2.relative_strength(data)
    assert "NVDAUSDT" not in rs and "BTCUSDT" not in rs and len(rs) == 24
    roc, rank, up, down = rs["A1USDT"]
    ok = np.isfinite(rank)
    assert ok.any() and np.nanmin(rank) > 0 and np.nanmax(rank) <= 1
    assert not (up & down).any()


def test_rs_needs_enough_coins(tmp_path):
    data, _ = v2.runner.load_universe(_folder(tmp_path, n_alts=10))
    rs = v2.relative_strength(data)
    assert all(not np.isfinite(r[1]).any() for r in rs.values())


def test_stage_guards(tmp_path, monkeypatch):
    monkeypatch.setattr(v2, "RESULTS", tmp_path / "res")
    (tmp_path / "res").mkdir()
    with pytest.raises(SystemExit):
        v2._stage_guard("val")            # dev not passed
    with pytest.raises(SystemExit):
        v2._stage_guard("final")
    (tmp_path / "res" / "dev_result.json").write_text(json.dumps({"verdict": "FAIL"}))
    with pytest.raises(SystemExit):
        v2._stage_guard("val")
    with pytest.raises(SystemExit):
        v2._stage_guard("dev")            # no reruns
    (tmp_path / "res" / "dev_result.json").write_text(json.dumps({"verdict": "PASS_STAGE1"}))
    v2._stage_guard("val")
    (tmp_path / "res" / "val_result.json").write_text(json.dumps({"verdict": "FAIL"}))
    with pytest.raises(SystemExit):
        v2._stage_guard("final")


def test_gate_logic():
    base = {"v2": {"overall": {"trades": 120, "avg_r": 0.2}}, "baselines": {"matched_random_timing": {"draw_avgs": [0.0, 0.01, 0.02, 0.03, 0.05]}}}
    assert v2.gates("dev", base)["verdict"] == "PASS_STAGE1"
    base["v2"]["overall"]["trades"] = 99
    assert v2.gates("dev", base)["verdict"] == "FAIL"
