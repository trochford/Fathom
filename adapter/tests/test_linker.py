"""Tests for linker — pseudonymous keys, identifier dropping, canary check.

Requirement coverage: DR-7 (synthetic_flag survives all transformations),
  B-5 (no AI-simulated identifiers reach outputs; canary check blocks SSN leaks).
"""

from __future__ import annotations

from fathom.linker import (
    canary_check,
    drop_direct_identifiers,
    link_exact,
    make_surrogate_key,
)

SECRET = b"test-secret-key"


def test_surrogate_key_stable() -> None:
    # NF-4: pseudonymous keys are stable across deliveries for the same entity
    k1 = make_surrogate_key("person", "REG001", SECRET)
    k2 = make_surrogate_key("person", "REG001", SECRET)
    assert k1 == k2
    assert len(k1) == 16


def test_surrogate_key_distinct_entities() -> None:
    k1 = make_surrogate_key("person", "REG001", SECRET)
    k2 = make_surrogate_key("provider", "REG001", SECRET)
    assert k1 != k2


def test_drop_direct_identifiers() -> None:
    row = {"person_key": "abc123", "HOH_SSN": "900-00-0001", "income": 50000}
    result = drop_direct_identifiers(row, frozenset(["HOH_SSN"]))
    assert "HOH_SSN" not in result
    assert result["person_key"] == "abc123"
    assert result["income"] == 50000


def test_canary_check_clean() -> None:
    rows = [{"person_key": "abc", "earnings": 1000}]
    assert canary_check(rows) == []


def test_canary_check_detects_ssn() -> None:
    rows = [{"note": "SSN 999-00-0001 appeared here"}]
    hits = canary_check(rows)
    assert len(hits) == 1


def test_link_exact_ok() -> None:
    left = [{"REG_ID": "P001", "NAME": "X"}, {"REG_ID": "P002", "NAME": "Y"}]
    right = [{"SSN": "900000001", "REG_ID": "P001", "WAGES": 1000}]
    result, report = link_exact(
        "run-001", left, right, "REG_ID", "REG_ID",
        "SYN_WFR_PERSON", "SYN_UI_WAGE",
    )
    assert "P001" in result
    assert report.match_rate == 0.5
    assert report.passed is False   # 0.5 < default threshold 0.80


def test_link_exact_passes_threshold() -> None:
    left = [{"REG_ID": "P001"}]
    right = [{"REG_ID": "P001", "WAGES": 1000}]
    _, report = link_exact(
        "run-001", left, right, "REG_ID", "REG_ID",
        "left", "right", threshold=0.50,
    )
    assert report.passed is True


def test_synthetic_flag_survives() -> None:
    # Property: synthetic_flag must survive drop_direct_identifiers
    row = {"synthetic_flag": True, "SSN": "900-00-0001"}
    result = drop_direct_identifiers(row, frozenset(["SSN"]))
    assert result.get("synthetic_flag") is True
