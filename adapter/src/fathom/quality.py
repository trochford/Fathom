"""Quality checks — six fault types → quality_issue records.

Fault types (adapter/CLAUDE.md):
  1. Duplicate providers after ownership change
  2. Annual pay entered in HRLY_WAGE (definition_choice 7)
  3. Mistyped dates of birth that break a link
  4. Exempt providers with no license number
  5. Code outside the data dictionary
  6. Month missing from one region's subsidy file
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Literal

Severity = Literal["info", "warn", "halt"]
Action = Literal["kept", "corrected", "excluded", "gap_recorded"]


@dataclass(frozen=True)
class QualityIssue:
    adapter_run_id: str
    check_id: str
    table_name: str
    severity: Severity
    row_count: int
    action: Action


PLAUSIBLE_HOURLY_WAGE_MAX = 200.0
PLAUSIBLE_ANNUAL_WAGE_MIN = 10_000.0


def check_duplicate_providers(
    adapter_run_id: str,
    provider_rows: list[dict[str, Any]],
) -> list[QualityIssue]:
    """Fault 1: Duplicate license numbers from ownership changes."""
    seen: dict[str, int] = {}
    for row in provider_rows:
        lic = row.get("LIC_NBR", "")
        if lic:
            seen[lic] = seen.get(lic, 0) + 1
    duplicates = sum(1 for c in seen.values() if c > 1)
    if duplicates == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id="DUP_PROVIDER",
            table_name="SYN_LIC_PROVIDER",
            severity="warn",
            row_count=duplicates,
            action="kept",
        )
    ]


def check_annual_wage_in_hourly(
    adapter_run_id: str,
    employment_rows: list[dict[str, Any]],
) -> list[QualityIssue]:
    """Fault 2: Annual pay entered in HRLY_WAGE (definition_choice 7)."""
    affected = 0
    for row in employment_rows:
        try:
            wage = float(row.get("HRLY_WAGE", "") or "0")
        except ValueError:
            continue
        weekly_hrs = float(row.get("WKLY_HRS", "") or "0")
        if wage > PLAUSIBLE_HOURLY_WAGE_MAX and weekly_hrs > 0:
            annual_equiv = weekly_hrs * 52
            if wage > annual_equiv * 0.5:
                affected += 1
    if affected == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id="ANNUAL_WAGE_IN_HOURLY",
            table_name="SYN_WFR_EMPLOYMENT",
            severity="warn",
            row_count=affected,
            action="corrected",
        )
    ]


def check_dob_mismatch(
    adapter_run_id: str,
    person_rows: list[dict[str, Any]],
    enrollment_rows: list[dict[str, Any]],
) -> list[QualityIssue]:
    """Fault 3: Mistyped DOB breaks linkage between registry and training."""
    reg_dobs: dict[str, str] = {
        r.get("REG_ID", ""): r.get("DOB", "")
        for r in person_rows
        if r.get("REG_ID")
    }
    broken = 0
    for row in enrollment_rows:
        reg_id = row.get("REG_ID", "")
        enrl_dob = row.get("DOB", "")
        if (
            reg_id and enrl_dob and reg_id in reg_dobs
            and reg_dobs[reg_id] and reg_dobs[reg_id] != enrl_dob
        ):
            broken += 1
    if broken == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id="DOB_MISMATCH",
            table_name="SYN_TRN_ENROLLMENT",
            severity="warn",
            row_count=broken,
            action="gap_recorded",
        )
    ]


def check_exempt_no_license(
    adapter_run_id: str,
    subsidy_provider_rows: list[dict[str, Any]],
) -> list[QualityIssue]:
    """Fault 4: Exempt providers with no license number."""
    # We identify these by having an empty LIC_NBR and a RATE_TIER_CD that
    # suggests exempt status. The state's data dictionary defines the tier codes;
    # here we simply flag rows where LIC_NBR is blank.
    affected = sum(
        1 for r in subsidy_provider_rows if not r.get("LIC_NBR", "").strip()
    )
    if affected == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id="EXEMPT_NO_LICENSE",
            table_name="SYN_SUB_PROVIDER",
            severity="info",
            row_count=affected,
            action="gap_recorded",
        )
    ]


def check_unknown_codes(
    adapter_run_id: str,
    table_name: str,
    field_name: str,
    allowed_codes: frozenset[str],
    rows: list[dict[str, Any]],
) -> list[QualityIssue]:
    """Fault 5: Code outside data dictionary for a given field."""
    affected = sum(
        1 for r in rows if r.get(field_name, "") not in allowed_codes
    )
    if affected == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id=f"UNKNOWN_CODE_{field_name}",
            table_name=table_name,
            severity="warn",
            row_count=affected,
            action="excluded",
        )
    ]


def check_missing_subsidy_month(
    adapter_run_id: str,
    subsidy_month_rows: list[dict[str, Any]],
    expected_months: list[str],
    expected_regions: list[str],
) -> list[QualityIssue]:
    """Fault 6: A month missing from one region's subsidy file."""
    present: set[tuple[str, str]] = set()
    for row in subsidy_month_rows:
        mo = row.get("RPT_MO", "")
        region = row.get("COUNTY_FIPS", row.get("SVC_REGION_CD", ""))
        if mo and region:
            present.add((mo, region))

    missing = sum(
        1
        for mo in expected_months
        for region in expected_regions
        if (mo, region) not in present
    )
    if missing == 0:
        return []
    return [
        QualityIssue(
            adapter_run_id=adapter_run_id,
            check_id="MISSING_SUBSIDY_MONTH",
            table_name="SYN_SUB_FAMILY_MONTH",
            severity="halt",
            row_count=missing,
            action="gap_recorded",
        )
    ]
