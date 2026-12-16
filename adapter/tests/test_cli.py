"""Tests for the fathom-adapter CLI pipeline."""

from __future__ import annotations

import pathlib

from fathom.cli import _all_year_months, _derive_regions, _read_pipe_table, main

FIXTURE_DIR = (
    pathlib.Path(__file__).parent.parent.parent
    / "fixtures"
    / "syn-state"
    / "delivery-01"
)


# ── Argument parsing ───────────────────────────────────────────────────────────


def test_main_no_args_returns_1() -> None:
    assert main([]) == 1


def test_main_wrong_subcommand_returns_1() -> None:
    assert main(["ingest"]) == 1


def test_main_run_missing_positional_returns_error() -> None:
    # argparse exits with code 2 when required positional args are missing
    result = main(["run"])
    assert result == 2


def test_main_run_one_positional_returns_error() -> None:
    result = main(["run", "/tmp/delivery"])
    assert result == 2


# ── Delivery-dir not found ─────────────────────────────────────────────────────


def test_main_delivery_dir_not_found(tmp_path: pathlib.Path) -> None:
    result = main(
        ["run", str(tmp_path / "nonexistent"), str(tmp_path / "out")]
    )
    assert result == 1


# ── Crosswalk not found (fixture delivery exists, crosswalk dir does not) ─────


def test_main_crosswalk_dir_not_found(tmp_path: pathlib.Path) -> None:
    if not FIXTURE_DIR.exists():
        return  # fixture not generated yet
    result = main(
        [
            "run",
            str(FIXTURE_DIR),
            str(tmp_path / "out"),
            "--crosswalk-dir",
            str(tmp_path / "crosswalks"),
            "--dry-run",
        ]
    )
    assert result == 1


# ── _read_pipe_table ───────────────────────────────────────────────────────────


def test_read_pipe_table_ok(tmp_path: pathlib.Path) -> None:
    f = tmp_path / "data.txt"
    f.write_text("A|B|C\n1|2|3\n4|5|6\n", encoding="utf-8")
    rows, err = _read_pipe_table(f)
    assert err is None
    assert len(rows) == 2
    assert rows[0] == {"A": "1", "B": "2", "C": "3"}


def test_read_pipe_table_empty(tmp_path: pathlib.Path) -> None:
    f = tmp_path / "empty.txt"
    f.write_text("", encoding="utf-8")
    rows, err = _read_pipe_table(f)
    assert err is None
    assert rows == []


def test_read_pipe_table_header_only(tmp_path: pathlib.Path) -> None:
    f = tmp_path / "header.txt"
    f.write_text("A|B|C\n", encoding="utf-8")
    rows, err = _read_pipe_table(f)
    assert err is None
    assert rows == []


def test_read_pipe_table_missing_file() -> None:
    rows, err = _read_pipe_table(pathlib.Path("/nonexistent/file.txt"))
    assert err is not None
    assert rows == []


def test_read_pipe_table_skips_blank_lines(tmp_path: pathlib.Path) -> None:
    f = tmp_path / "data.txt"
    f.write_text("A|B\n1|2\n\n3|4\n", encoding="utf-8")
    rows, err = _read_pipe_table(f)
    assert err is None
    assert len(rows) == 2


# ── _all_year_months ───────────────────────────────────────────────────────────


def test_all_year_months_single_month() -> None:
    months = _all_year_months("2024-01-01", "2024-01-31")
    assert months == ["202401"]


def test_all_year_months_spans_year() -> None:
    months = _all_year_months("2023-11-01", "2024-02-28")
    assert months == ["202311", "202312", "202401", "202402"]


def test_all_year_months_full_year() -> None:
    months = _all_year_months("2024-01-01", "2024-12-31")
    assert len(months) == 12
    assert months[0] == "202401"
    assert months[-1] == "202412"


# ── _derive_regions ────────────────────────────────────────────────────────────


def test_derive_regions_county_fips() -> None:
    rows = [
        {"RPT_MO": "202401", "COUNTY_FIPS": "27053"},
        {"RPT_MO": "202402", "COUNTY_FIPS": "27053"},
        {"RPT_MO": "202401", "COUNTY_FIPS": "27137"},
    ]
    regions = _derive_regions(rows)
    assert sorted(regions) == ["27053", "27137"]


def test_derive_regions_empty() -> None:
    assert _derive_regions([]) == []


def test_derive_regions_no_region_field() -> None:
    rows = [{"RPT_MO": "202401", "OTHER": "x"}]
    assert _derive_regions(rows) == []
