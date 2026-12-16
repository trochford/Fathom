"""Tests for core table writer — synthetic_flag and definition_choice gating."""

from __future__ import annotations

import json
from pathlib import Path

import pytest

from fathom.writer import write_definition_choices, write_tables


def test_write_tables_ok(tmp_path: Path) -> None:
    row = {"provider_key": "abc1abc2abc3abc4", "synthetic_flag": True}
    tables = {"provider": [row]}
    write_tables(tmp_path, tables)
    out = tmp_path / "provider.ndjson"
    assert out.exists()
    row = json.loads(out.read_text())
    assert row["synthetic_flag"] is True


def test_write_tables_missing_synthetic_flag(tmp_path: Path) -> None:
    tables = {"provider": [{"provider_key": "abc1abc2abc3abc4"}]}
    with pytest.raises(ValueError, match="synthetic_flag"):
        write_tables(tmp_path, tables)


def test_write_definition_choices_requires_ratification(tmp_path: Path) -> None:
    choices = [
        {
            "choice_id": "choice-1",
            "description": "test",
            "adopted_option": "opt-a",
            "alternatives": ["opt-b"],
            "provenance_class": "stipulated",
            "affects": [],
            "ratified_by": "",
            "ratified_date": None,
        }
    ]
    with pytest.raises(ValueError, match="ratified_by"):
        write_definition_choices(tmp_path, choices)


def test_write_definition_choices_ok(tmp_path: Path) -> None:
    choices = [
        {
            "choice_id": "choice-1",
            "description": "test",
            "adopted_option": "opt-a",
            "alternatives": ["opt-b"],
            "provenance_class": "stipulated",
            "affects": [],
            "ratified_by": "Jane Analyst",
            "ratified_date": "2026-12-16",
        }
    ]
    write_definition_choices(tmp_path, choices)
    out = tmp_path / "definition_choice.ndjson"
    assert out.exists()
    row = json.loads(out.read_text().strip())
    assert row["ratified_by"] == "Jane Analyst"
