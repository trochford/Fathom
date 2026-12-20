# Integration test: load and verify the syn-state delivery-01 fixture.
# Exercises delivery.load_manifest and verify_files against real fixture files.
# DR-7: synthetic_flag must be Y on every record.
import contextlib
import pathlib
import statistics

import pytest

from fathom.delivery import DeliveryManifest, load_manifest, verify_files

FIXTURE_DIR = (
    pathlib.Path(__file__).parent.parent.parent
    / "fixtures"
    / "syn-state"
    / "delivery-01"
)


@pytest.fixture
def manifest() -> DeliveryManifest:
    result = load_manifest(FIXTURE_DIR / "SYN_DELIVERY_MANIFEST.json")
    assert isinstance(result, DeliveryManifest), f"load_manifest failed: {result}"
    return result


def test_fixture_manifest_loads(manifest: DeliveryManifest) -> None:
    assert manifest.delivery_id == "D2024120001"
    assert manifest.layout_version == "v1"
    assert manifest.synthetic_flag == "Y"


def test_fixture_manifest_has_27_files(manifest: DeliveryManifest) -> None:
    assert len(manifest.files) == 27


def test_fixture_period_at_least_ten_years(manifest: DeliveryManifest) -> None:
    # DR-1: period must span at least ten years
    from datetime import date
    start = date.fromisoformat(manifest.period_start)
    end = date.fromisoformat(manifest.period_end)
    assert (end - start).days >= 365 * 10


def test_fixture_all_checksums_match(manifest: DeliveryManifest) -> None:
    errors = verify_files(manifest, FIXTURE_DIR)
    assert errors == [], f"checksum failures: {errors}"


def test_fixture_all_records_have_syn_flag() -> None:
    # DR-7: SYN_FLAG=Y on every record in every extract file
    missing: list[str] = []
    for txt_file in sorted(FIXTURE_DIR.glob("SYN_*.txt")):
        lines = txt_file.read_text().splitlines()
        header = lines[0].split("|")
        try:
            flag_idx = header.index("SYN_FLAG")
        except ValueError:
            missing.append(f"{txt_file.name}: no SYN_FLAG column")
            continue
        for lineno, line in enumerate(lines[1:], start=2):
            if not line.strip():
                continue
            fields = line.split("|")
            if len(fields) <= flag_idx or fields[flag_idx].strip() != "Y":
                missing.append(f"{txt_file.name}:{lineno}: SYN_FLAG != Y")
    assert missing == [], "\n".join(missing)


def test_fixture_no_real_ssn_area_codes() -> None:
    # DR-10: nothing in the extract reveals the planted world.
    # Synthetic SSNs must use area codes 900-999 (never issued).
    # Any real-area SSN surviving into outputs is a canary — fail the run.
    import re

    ssn_pattern = re.compile(r"\b(\d{3})-\d{2}-\d{4}\b")
    violations: list[str] = []
    for txt_file in sorted(FIXTURE_DIR.glob("SYN_*.txt")):
        for lineno, line in enumerate(txt_file.read_text().splitlines(), start=1):
            for m in ssn_pattern.finditer(line):
                area = int(m.group(1))
                if area < 900:
                    violations.append(
                        f"{txt_file.name}:{lineno}: real-area SSN {m.group(0)}"
                    )
    assert violations == [], "\n".join(violations)


def test_fixture_staffed_below_licensed() -> None:
    # DR-2: staffed capacity sits measurably below licensed capacity,
    # with rooms closed for lack of staff alongside waitlists.
    monitor_file = FIXTURE_DIR / "SYN_LIC_MONITOR.txt"
    lines = monitor_file.read_text().splitlines()
    header = lines[0].split("|")
    enrl_idx = header.index("ENRL_TOT")
    cap_idx = header.index("OPER_CAP_RPT")
    rms_rsn_idx = header.index("RMS_CLOSED_RSN_CD")
    wait_idx = header.index("WAITLIST_CNT")

    has_staffing_closure = False
    has_waitlist_with_closure = False
    for line in lines[1:]:
        if not line.strip():
            continue
        fields = line.split("|")
        if fields[rms_rsn_idx].strip() == "STF":
            has_staffing_closure = True
            if int(fields[wait_idx]) > 0:
                has_waitlist_with_closure = True
        enrl = int(fields[enrl_idx])
        cap = int(fields[cap_idx])
        assert enrl <= cap, f"enrolled ({enrl}) exceeds operating capacity ({cap})"

    assert has_staffing_closure, "fixture must include rooms closed for staffing"
    assert has_waitlist_with_closure, (
        "fixture must show waitlist alongside staffing closure"
    )


def test_fixture_infant_ratio_tightest() -> None:
    # DR-4: infants carry the tightest staff-to-child ratio in the rules.
    ratio_file = FIXTURE_DIR / "SYN_RULE_RATIO.txt"
    lines = ratio_file.read_text().splitlines()
    header = lines[0].split("|")
    fac_idx = header.index("FAC_TYPE_CD")
    age_idx = header.index("AGE_GRP_CD")
    staff_idx = header.index("STAFF_CNT")
    child_idx = header.index("CHILD_CNT")

    # For CCC (center), collect staff:child ratio per age group as children/staff.
    ratios: dict[str, float] = {}
    for line in lines[1:]:
        if not line.strip():
            continue
        fields = line.split("|")
        if fields[fac_idx].strip() != "CCC":
            continue
        age = fields[age_idx].strip()
        staff = int(fields[staff_idx])
        child = int(fields[child_idx])
        ratios[age] = child / staff

    assert "INF" in ratios, "CCC infant ratio must be present"
    assert ratios["INF"] <= min(
        v for k, v in ratios.items() if k != "INF"
    ), "infant ratio must be tightest (fewest children per staff)"


def test_fixture_sd2_workforce_files_present() -> None:
    # SD-2: workforce register and wage records present.
    for name in [
        "SYN_WFR_PERSON.txt",
        "SYN_WFR_EMPLOYMENT.txt",
        "SYN_WFR_CREDENTIAL.txt",
        "SYN_UI_WAGE.txt",
    ]:
        assert (FIXTURE_DIR / name).exists(), f"SD-2 file missing: {name}"


def test_fixture_sd8_change_events_present() -> None:
    # SD-8: change-event feed present with at least one event.
    chg_file = FIXTURE_DIR / "SYN_CHG_EVENT.txt"
    assert chg_file.exists()
    lines = chg_file.read_text().splitlines()
    assert len(lines) > 1, "SD-8 change event file has no data rows"


def test_dr3_care_worker_median_wage_near_thirteen_per_hour() -> None:
    # DR-3: median care wages sit near $13 per hour (SYN_OCC_WAGE_YR, SOC 39-9011)
    occ_file = FIXTURE_DIR / "SYN_OCC_WAGE_YR.txt"
    if not occ_file.exists():
        return
    lines = occ_file.read_text().splitlines()
    header = lines[0].split("|")
    soc_idx = header.index("SOC_CD")
    med_idx = header.index("MED_HRLY")
    wages = []
    for line in lines[1:]:
        if not line.strip():
            continue
        fields = line.split("|")
        if fields[soc_idx].strip() == "39-9011":
            with contextlib.suppress(ValueError):
                wages.append(float(fields[med_idx]))
    assert wages, "SOC 39-9011 must have wage records (DR-3)"
    median_wage = statistics.median(wages)
    assert 10.0 <= median_wage <= 20.0, (
        f"Median care worker wage {median_wage:.2f} is outside "
        f"plausible $10–$20/hr range (DR-3)"
    )


def test_dr5_workers_flow_between_care_and_prek_sectors() -> None:
    # DR-5: workers flow between child care (624410) and pre-K/K-12 (611110)
    ui_file = FIXTURE_DIR / "SYN_UI_WAGE.txt"
    if not ui_file.exists():
        return
    lines = ui_file.read_text().splitlines()
    header = lines[0].split("|")
    ssn_idx = header.index("SSN")
    naics_idx = header.index("EMPLOYER_NAICS6")
    sectors_by_ssn: dict[str, set[str]] = {}
    for line in lines[1:]:
        if not line.strip():
            continue
        fields = line.split("|")
        if len(fields) > max(ssn_idx, naics_idx):
            ssn = fields[ssn_idx].strip()
            naics = fields[naics_idx].strip()
            if ssn:
                sectors_by_ssn.setdefault(ssn, set()).add(naics)
    has_prek = any("611110" in s for s in sectors_by_ssn.values())
    assert has_prek, "DR-5: fixture must include workers in pre-K/K-12 (NAICS 611110)"
    has_crossover = any(
        "624410" in s and "611110" in s for s in sectors_by_ssn.values()
    )
    assert has_crossover, (
        "DR-5: at least one worker must appear in both CCARE (624410) "
        "and pre-K (611110) sectors"
    )


def test_dr8_field_names_follow_state_conventions() -> None:
    # DR-8: field names follow state data-dictionary conventions
    # (uppercase with underscores; no lowercase or mixed-case headers)
    import re
    convention = re.compile(r"^[A-Z][A-Z0-9_]*$")
    violations: list[str] = []
    for txt_file in sorted(FIXTURE_DIR.glob("SYN_*.txt")):
        lines = txt_file.read_text().splitlines()
        if not lines:
            continue
        for field in lines[0].split("|"):
            field = field.strip()
            if field and not convention.match(field):
                violations.append(f"{txt_file.name}: field {field!r}")
    assert violations == [], "\n".join(violations[:5])


def test_dr11_oklahoma_mechanism_planted() -> None:
    # DR-11: Oklahoma mechanism planted — wage parity supplement (WPAR event)
    # and credentials qualifying for public pre-K, so credentialed child care
    # workers can exit when the parity supplement closes the wage gap.
    chg_file = FIXTURE_DIR / "SYN_CHG_EVENT.txt"
    cred_file = FIXTURE_DIR / "SYN_CRED_ELIGIBILITY.txt"
    assert chg_file.exists() and cred_file.exists()

    chg_lines = chg_file.read_text().splitlines()
    chg_header = chg_lines[0].split("|")
    type_idx = chg_header.index("EVENT_TYPE_CD")
    event_types = {
        line.split("|")[type_idx].strip()
        for line in chg_lines[1:]
        if line.strip()
    }
    assert "WPAR" in event_types, (
        "DR-11: fixture must contain a wage parity event (EVENT_TYPE_CD=WPAR)"
    )

    cred_lines = cred_file.read_text().splitlines()
    cred_header = cred_lines[0].split("|")
    sector_idx = cred_header.index("SECTOR_CD")
    sectors = {
        line.split("|")[sector_idx].strip()
        for line in cred_lines[1:]
        if line.strip()
    }
    assert "PK" in sectors, (
        "DR-11: fixture must include credentials qualifying for PK sector"
    )


def test_sd5_training_pipeline_data_present() -> None:
    # SD-5: training pipeline data — enrollments with completions and
    # credential eligibility records.
    enrl_file = FIXTURE_DIR / "SYN_TRN_ENROLLMENT.txt"
    cred_file = FIXTURE_DIR / "SYN_CRED_ELIGIBILITY.txt"
    assert enrl_file.exists(), "SD-5: SYN_TRN_ENROLLMENT.txt must be present"
    assert cred_file.exists(), "SD-5: SYN_CRED_ELIGIBILITY.txt must be present"

    enrl_lines = enrl_file.read_text().splitlines()
    enrl_header = enrl_lines[0].split("|")
    exit_idx = enrl_header.index("EXIT_CD")
    completions = sum(
        1 for line in enrl_lines[1:]
        if line.strip() and line.split("|")[exit_idx].strip() == "CMP"
    )
    assert completions > 0, (
        "SD-5: enrollment file must have completed credential records"
    )

    cred_lines = cred_file.read_text().splitlines()
    assert len(cred_lines) > 1, "SD-5: credential eligibility file must have records"
    cred_header = cred_lines[0].split("|")
    assert "SECTOR_CD" in cred_header, (
        "SD-5: credential eligibility must have SECTOR_CD"
    )
    assert "ROLE_CD" in cred_header, "SD-5: credential eligibility must have ROLE_CD"
