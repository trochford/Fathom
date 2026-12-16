"""Tests for quality checks — six fault types (adapter/CLAUDE.md).

Requirement coverage: DR-9, DR-12 (planted faults must be caught),
  DR-2 (duplicate-provider check covers ownership-change fault).
"""

from __future__ import annotations

from fathom.quality import (
    check_annual_wage_in_hourly,
    check_dob_mismatch,
    check_duplicate_providers,
    check_exempt_no_license,
    check_missing_subsidy_month,
    check_unknown_codes,
)

RUN_ID = "run-001"


def test_no_duplicate_providers() -> None:
    rows = [{"LIC_NBR": "A"}, {"LIC_NBR": "B"}]
    assert check_duplicate_providers(RUN_ID, rows) == []


def test_duplicate_providers() -> None:
    rows = [{"LIC_NBR": "A"}, {"LIC_NBR": "A"}, {"LIC_NBR": "B"}]
    issues = check_duplicate_providers(RUN_ID, rows)
    assert len(issues) == 1
    assert issues[0].check_id == "DUP_PROVIDER"
    assert issues[0].severity == "warn"


def test_annual_wage_in_hourly_flagged() -> None:
    # Wage of 52000 at 40 hours/week: 52000 / (40 × 52) = 25/hr — but
    # the raw value 52000 >> PLAUSIBLE_HOURLY_WAGE_MAX
    rows = [{"HRLY_WAGE": "52000", "WKLY_HRS": "40"}]
    issues = check_annual_wage_in_hourly(RUN_ID, rows)
    assert len(issues) == 1
    assert issues[0].check_id == "ANNUAL_WAGE_IN_HOURLY"
    assert issues[0].action == "corrected"


def test_annual_wage_in_hourly_ok() -> None:
    rows = [{"HRLY_WAGE": "18.50", "WKLY_HRS": "40"}]
    assert check_annual_wage_in_hourly(RUN_ID, rows) == []


def test_dob_mismatch() -> None:
    persons = [{"REG_ID": "P001", "DOB": "19900101"}]
    enrollments = [{"REG_ID": "P001", "DOB": "19901001"}]
    issues = check_dob_mismatch(RUN_ID, persons, enrollments)
    assert len(issues) == 1
    assert issues[0].check_id == "DOB_MISMATCH"


def test_dob_match() -> None:
    persons = [{"REG_ID": "P001", "DOB": "19900101"}]
    enrollments = [{"REG_ID": "P001", "DOB": "19900101"}]
    assert check_dob_mismatch(RUN_ID, persons, enrollments) == []


def test_exempt_no_license() -> None:
    rows = [{"PRV_ID": "X1", "LIC_NBR": ""}, {"PRV_ID": "X2", "LIC_NBR": "LIC001"}]
    issues = check_exempt_no_license(RUN_ID, rows)
    assert len(issues) == 1
    assert issues[0].row_count == 1


def test_unknown_codes() -> None:
    rows = [{"FAC_TYPE_CD": "ZZZ"}, {"FAC_TYPE_CD": "CCC"}]
    allowed = frozenset(["CCC", "GCH", "FCH", "EXC", "EXH"])
    issues = check_unknown_codes(
        RUN_ID, "SYN_LIC_PROVIDER", "FAC_TYPE_CD", allowed, rows
    )
    assert len(issues) == 1
    assert issues[0].row_count == 1
    assert issues[0].action == "excluded"


def test_missing_subsidy_month_halt() -> None:
    rows = [{"RPT_MO": "202601", "COUNTY_FIPS": "01001"}]
    expected_months = ["202601", "202602"]
    expected_regions = ["01001"]
    issues = check_missing_subsidy_month(
        RUN_ID, rows, expected_months, expected_regions
    )
    assert len(issues) == 1
    assert issues[0].severity == "halt"
    assert issues[0].row_count == 1  # one month missing


def test_all_months_present() -> None:
    rows = [
        {"RPT_MO": "202601", "COUNTY_FIPS": "01001"},
        {"RPT_MO": "202602", "COUNTY_FIPS": "01001"},
    ]
    expected_months = ["202601", "202602"]
    expected_regions = ["01001"]
    result = check_missing_subsidy_month(
        RUN_ID, rows, expected_months, expected_regions
    )
    assert result == []
