#!/usr/bin/env python3
"""
Fathom synthetic fixture generator — demonstrator scale
Minnesota DHS layout (mn-dhs-v1)

Generates all 27 pipe-delimited extract files at demonstrator scale.
Scale: ~300 providers, ~1 500 workers, ~5 000 subsidy family-months,
       ~500 household survey records.

Usage:
    python generate.py                       # defaults
    python generate.py --seed 42 --out ../syn-state/delivery-01

Planted faults (5 — position, not identity, is what the adapter tests):
  F1  Duplicate-on-ownership-change  L0000299 (closed VOL 2019-03-31) →
        L0000300 (opened 2019-04-15, same address 600 Valley Road, 27145/C)
  F2  Annual-wage-in-hourly          REG001001 employment HRLY_WAGE=28860.00
        (annual salary entered instead of hourly; wkly_hrs=38)
  F3  DOB-mismatch                   REG001002 WFR_PERSON DOB 1985-06-14
        but TRN_ENROLLMENT for same person records DOB 1985-06-15
  F4  Exempt-no-license              SUB_PROVIDER P_EXMPT has blank LIC_NBR
  F5  Missing-subsidy-month          C0000600 (NE region) present in 202401
        and 202403 but absent from 202402

No dependencies beyond the Python 3.12 standard library.
"""

import argparse
import hashlib
import json
import pathlib
import random
from datetime import date, timedelta

GENERATOR_VERSION = "0.2.0"
LAYOUT_VERSION = "v1"
DELIVERY_ID = "D2024120001"
PROFILE_VERSION = "syn-mn-v1"
PERIOD_START = "2014-01-01"
PERIOD_END = "2024-11-30"

# ---------------------------------------------------------------------------
# Minnesota geography
# ---------------------------------------------------------------------------

# (fips, region, zip5, weight)
MN_COUNTIES = [
    ("27053", "M",  "55401", 25),  # Hennepin / Minneapolis
    ("27123", "M",  "55101", 15),  # Ramsey / St. Paul
    ("27037", "M",  "55123",  8),  # Dakota / Eagan
    ("27019", "M",  "55317",  5),  # Carver / Chaska
    ("27109", "SE", "55901",  8),  # Olmsted / Rochester
    ("27049", "SE", "55066",  4),  # Goodhue / Red Wing
    ("27137", "NE", "55802",  6),  # St. Louis / Duluth
    ("27075", "NE", "56601",  3),  # Itasca / Bemidji
    ("27145", "C",  "56301",  8),  # Stearns / St. Cloud
    ("27171", "C",  "55388",  5),  # Wright / Buffalo
]

COUNTY_FIPS   = [c[0] for c in MN_COUNTIES]
COUNTY_REGION = {c[0]: c[1] for c in MN_COUNTIES}
COUNTY_ZIP    = {c[0]: c[2] for c in MN_COUNTIES}
COUNTY_WTS    = [c[3] for c in MN_COUNTIES]

# ---------------------------------------------------------------------------
# Code tables
# ---------------------------------------------------------------------------

FAC_TYPES = ["CCC", "FCH", "GCH"]
FAC_TYPE_WTS = [55, 35, 10]

AGE_GROUPS_CCC = ["INF", "TOD", "PRE", "SCH"]
AGE_GROUPS_FCH = ["INF", "TOD", "PRE"]
AGE_GROUPS_GCH = ["INF", "TOD", "PRE"]

POSITIONS = {
    "CCC": ["DIR", "LT", "AT", "AIDE", "SUB"],
    "FCH": ["FCCP", "AT"],
    "GCH": ["FCCP", "LT", "AT"],
}
POS_WTS = {
    "CCC": [5, 30, 35, 20, 10],
    "FCH": [70, 30],
    "GCH": [60, 20, 20],
}

CRED_CODES = ["CDA", "ITC", "AAECE", "BAECE", "PKCERT"]
ED_CODES   = ["HS", "SOME_COL", "AA", "BA", "MA"]
CAREER_LVL = ["1", "2", "3", "4", "5", "6"]

DAYS_OPEN_OPTIONS  = ["MTWRF", "MTWRFSU"]
DAYS_WTS           = [80, 20]

INCOME_CATS = ["A", "B", "C"]   # A=low, B=mid, C=higher
REASON_CARE = ["EMP", "EMP", "EMP", "TRN", "BOTH"]   # weighted EMP
SCHEDULE_CD = ["SD", "NS", "IR", "EV"]
SCHEDULE_WTS = [60, 15, 20, 5]

# MN Parent Aware QRIS 1–4 (0 = not rated)
QRIS_WTS = [25, 15, 20, 20, 20]  # 0,1,2,3,4

NAICS_CC    = "624410"
NAICS_ELDER = "624120"
NAICS_K12   = "611110"
NAICS_NURS  = "623110"

SOC_CODES = {
    "39-9011": "Childcare workers",
    "25-2011": "Preschool teachers",
    "25-2012": "Kindergarten teachers",
    "31-1122": "Personal care aides",
}

VISIT_TYPES = ["ANN", "COMP", "REINSP"]

PROG_CODES = ["CDAP", "ITCP", "AAECP", "ECAPP"]

# Synthetic first/last name pools (diverse but clearly synthetic)
LAST_NAMES = [
    "Anderson", "Baker", "Carter", "Davis", "Evans", "Foster", "Garcia",
    "Hansen", "Ibarra", "Jensen", "Kim", "Lopez", "Miller", "Nguyen",
    "Olson", "Patel", "Quinn", "Rivera", "Simmons", "Thompson", "Unger",
    "Vance", "Walker", "Xiong", "Young", "Zander", "Berg", "Chen",
    "Diaz", "Ellis", "Flores", "Green", "Harris", "Ivanov", "Jones",
    "Kumar", "Lewis", "Moore", "Nelson", "Park", "Reed", "Santos",
    "Taylor", "Urabe", "Vogel", "White", "Xu", "Yang", "Zhou",
]

FIRST_NAMES = [
    "Aaliyah", "Benjamin", "Clara", "David", "Elena", "Fabian", "Grace",
    "Hana", "Ivan", "Julia", "Kevin", "Laura", "Marcus", "Nadia",
    "Omar", "Priya", "Quinn", "Rachel", "Samuel", "Tanya", "Uma",
    "Victor", "Wendy", "Xavier", "Yara", "Zoe", "Aaron", "Brianna",
    "Carlos", "Diana", "Eric", "Faith", "George", "Helena", "Isaac",
    "Jasmine", "Kyle", "Lisa", "Michael", "Nina", "Oscar", "Paula",
    "Robert", "Sandra", "Thomas", "Ursula", "Vincent", "Wanda", "Yusuf",
]

STREET_NAMES = [
    "Elm", "Oak", "Maple", "River", "Lake", "Pine", "Cedar", "Birch",
    "Spruce", "Willow", "Ash", "Poplar", "Cherry", "Walnut", "Chestnut",
    "Valley", "Hill", "Park", "Garden", "Forest", "Meadow", "Prairie",
    "Summit", "Ridge", "Bluff", "Creek", "Brook", "Falls", "Glen",
    "Sunrise", "Sunset", "Lakeview", "Riverside", "Parkview", "Hillside",
]

STREET_TYPES = ["Street", "Avenue", "Road", "Drive", "Boulevard", "Lane",
                "Way", "Court", "Circle", "Place"]

CENTER_WORDS  = ["Sunrise", "Meadow", "Bright", "Little", "Happy", "Growing",
                 "Rainbow", "Lakeview", "Northstar", "Prairie", "Riverside",
                 "Summit", "Cedar", "Birchwood", "Oakwood", "Pinecrest",
                 "Horizons", "Discovery", "Creative", "Caring"]
CENTER_SUFFIX = ["Child Care Center", "Learning Academy", "Kids' Center",
                 "Child Development Center", "Early Learning Center",
                 "Children's Academy", "Learning Center"]

OWNER_SUFFIXES = ["LLC", "Inc.", "Corp.", "Ltd.", "Group", "Partners"]

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def mmddyyyy(d: date) -> str:
    return d.strftime("%m%d%Y")

def iso(d: date) -> str:
    return d.isoformat()

def yrqtr(d: date) -> str:
    q = (d.month - 1) // 3 + 1
    return f"{d.year}Q{q}"

def rptmo(d: date) -> str:
    return d.strftime("%Y%m")

def sha256_file(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()

def wchoice(rng, population, weights):
    return rng.choices(population, weights=weights, k=1)[0]

def pick_county(rng):
    return wchoice(rng, COUNTY_FIPS, COUNTY_WTS)

def synssn(rng, area=None):
    if area is None:
        area = rng.randint(900, 999)
    grp  = rng.randint(1, 99)
    ser  = rng.randint(1, 9999)
    return f"{area:03d}-{grp:02d}-{ser:04d}"

def syndate_between(rng, start: date, end: date) -> date:
    delta = (end - start).days
    return start + timedelta(days=rng.randint(0, delta))

def gen_address(rng) -> str:
    num  = rng.randint(100, 9999)
    name = rng.choice(STREET_NAMES)
    stype = rng.choice(STREET_TYPES)
    return f"{num} {name} {stype}"

def gen_center_name(rng) -> str:
    word   = rng.choice(CENTER_WORDS)
    suffix = rng.choice(CENTER_SUFFIX)
    return f"{word} {suffix}"

def gen_owner_nm(rng, last_nm=None) -> str:
    if last_nm and rng.random() < 0.4:
        suffix = rng.choice(OWNER_SUFFIXES)
        return f"{last_nm} {suffix}"
    w1 = rng.choice(STREET_NAMES)
    suffix = rng.choice(OWNER_SUFFIXES)
    return f"{w1} {suffix}"

def write_pipe(path: pathlib.Path, header: list[str], rows: list[list]) -> None:
    lines = ["|".join(header)]
    for row in rows:
        lines.append("|".join(str(v) for v in row))
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")

# ---------------------------------------------------------------------------
# Main generation
# ---------------------------------------------------------------------------

def generate(seed: int, out_dir: pathlib.Path, n_providers: int = 300) -> None:
    rng = random.Random(seed)
    out_dir.mkdir(parents=True, exist_ok=True)

    # --- 1. Providers (SD-1) ------------------------------------------------

    providers = []  # list of dicts
    n_fault_reserved = 2  # F1: ownership change pair at the end

    for i in range(1, n_providers - n_fault_reserved + 1):
        fips   = pick_county(rng)
        region = COUNTY_REGION[fips]
        zip5   = COUNTY_ZIP[fips]
        ftype  = wchoice(rng, FAC_TYPES, FAC_TYPE_WTS)
        status = wchoice(rng, ["A", "A", "A", "A", "P", "P", "S"],
                         [70, 70, 70, 70, 10, 10, 5])
        orig_yr = rng.randint(2008, 2022)
        orig_dt = date(orig_yr, rng.randint(1, 12), rng.randint(1, 28))
        eff_dt  = date(2024, rng.randint(1, 11), rng.randint(1, 28))
        exp_dt  = date(2025, eff_dt.month, eff_dt.day)
        qris    = wchoice(rng, [0, 1, 2, 3, 4], QRIS_WTS)
        cap_tot = {
            "CCC": rng.randint(20, 100),
            "FCH": rng.randint(6, 14),
            "GCH": rng.randint(10, 20),
        }[ftype]
        last  = rng.choice(LAST_NAMES)
        if ftype == "CCC":
            name  = gen_center_name(rng)
            owner = gen_owner_nm(rng)
        else:
            fname = rng.choice(FIRST_NAMES)
            name  = f"{fname} {last} Family Child Care"
            owner = f"{fname} {last}"
        addr    = gen_address(rng)
        hrs_o   = wchoice(rng, ["0630", "0700", "0730"], [30, 50, 20])
        hrs_c   = wchoice(rng, ["1730", "1800", "1830"], [20, 50, 30])
        days    = wchoice(rng, DAYS_OPEN_OPTIONS, DAYS_WTS)
        eve     = "Y" if days == "MTWRFSU" else "N"
        ccdf    = wchoice(rng, ["Y", "N"], [85, 15])

        providers.append({
            "lic_nbr":    f"L{i:07d}",
            "name":       name,
            "owner":      owner,
            "addr":       addr,
            "ftype":      ftype,
            "status":     status,
            "orig_dt":    orig_dt,
            "eff_dt":     eff_dt,
            "exp_dt":     exp_dt,
            "close_dt":   "",
            "close_rsn":  "",
            "fips":       fips,
            "region":     region,
            "zip5":       zip5,
            "cap_tot":    cap_tot,
            "hrs_o":      hrs_o,
            "hrs_c":      hrs_c,
            "days":       days,
            "eve":        eve,
            "ccdf":       ccdf,
            "qris":       qris,
        })

    # F1 — ownership-change pair (closed + new)
    fault_addr  = "600 Valley Road"
    fault_fips  = "27145"
    fault_region = "C"
    fault_zip   = "56301"
    orig_close  = date(2014, 4, 1)
    close_dt    = date(2019, 3, 31)
    new_open    = date(2019, 4, 15)
    new_eff     = date(2024, 4, 15)
    new_exp     = date(2025, 4, 15)

    idx = n_providers - n_fault_reserved + 1

    providers.append({
        "lic_nbr":    f"L{idx:07d}",
        "name":       "Valley View Child Care",
        "owner":      "Valley View LLC",
        "addr":       fault_addr,
        "ftype":      "CCC",
        "status":     "C",
        "orig_dt":    orig_close,
        "eff_dt":     orig_close,
        "exp_dt":     close_dt,
        "close_dt":   close_dt,
        "close_rsn":  "VOL",
        "fips":       fault_fips,
        "region":     fault_region,
        "zip5":       fault_zip,
        "cap_tot":    40,
        "hrs_o":      "0700",
        "hrs_c":      "1800",
        "days":       "MTWRF",
        "eve":        "N",
        "ccdf":       "Y",
        "qris":       2,
    })
    idx += 1
    providers.append({
        "lic_nbr":    f"L{idx:07d}",
        "name":       "Valley View Child Care",
        "owner":      "New Owners Group",
        "addr":       fault_addr,
        "ftype":      "CCC",
        "status":     "A",
        "orig_dt":    new_open,
        "eff_dt":     new_eff,
        "exp_dt":     new_exp,
        "close_dt":   "",
        "close_rsn":  "",
        "fips":       fault_fips,
        "region":     fault_region,
        "zip5":       fault_zip,
        "cap_tot":    44,
        "hrs_o":      "0700",
        "hrs_c":      "1800",
        "days":       "MTWRF",
        "eve":        "N",
        "ccdf":       "Y",
        "qris":       3,
    })

    # Build LIC_NBR → provider map
    prv_by_id = {p["lic_nbr"]: p for p in providers}

    # Write LIC_PROVIDER
    hdr = ["LIC_NBR", "PRV_NAME", "OWNER_NM", "ADDR_LINE1", "FAC_TYPE_CD",
           "LIC_STATUS_CD", "ORIG_LIC_DT", "LIC_EFF_DT", "LIC_EXP_DT",
           "CLOSE_DT", "CLOSE_RSN_CD", "COUNTY_FIPS", "SVC_REGION_CD",
           "ZIP5", "TOT_LIC_CAP", "HRS_OPEN", "HRS_CLOSE", "DAYS_OPEN",
           "EVE_WKND_IND", "CCDF_ACCEPT_IND", "QRIS_LVL", "SYN_FLAG"]
    rows = []
    for p in providers:
        rows.append([
            p["lic_nbr"], p["name"], p["owner"], p["addr"], p["ftype"],
            p["status"],
            mmddyyyy(p["orig_dt"]), mmddyyyy(p["eff_dt"]), mmddyyyy(p["exp_dt"]),
            mmddyyyy(p["close_dt"]) if p["close_dt"] else "",
            p["close_rsn"],
            p["fips"], p["region"], p["zip5"], p["cap_tot"],
            p["hrs_o"], p["hrs_c"], p["days"], p["eve"], p["ccdf"],
            p["qris"], "Y",
        ])
    write_pipe(out_dir / "SYN_LIC_PROVIDER.txt", hdr, rows)

    # --- 2. Capacity (SD-1) -------------------------------------------------

    cap_rows = []
    cap_hdr = ["LIC_NBR", "AGE_GRP_CD", "LIC_CAP_NBR", "CAP_EFF_DT", "SYN_FLAG"]
    for p in providers:
        if p["status"] == "C":
            continue
        age_groups = {
            "CCC": AGE_GROUPS_CCC,
            "FCH": AGE_GROUPS_FCH,
            "GCH": AGE_GROUPS_GCH,
        }[p["ftype"]]
        n_grps  = len(age_groups)
        base    = p["cap_tot"] // n_grps
        for ag in age_groups:
            slots = max(2, base + rng.randint(-2, 2))
            cap_rows.append([p["lic_nbr"], ag, slots,
                             mmddyyyy(p["orig_dt"]), "Y"])
    write_pipe(out_dir / "SYN_LIC_CAPACITY.txt", cap_hdr, cap_rows)

    # --- 3. Monitoring visits (SD-1) ----------------------------------------

    mon_hdr = ["LIC_NBR", "VISIT_DT", "VISIT_TYPE_CD", "ENRL_TOT",
               "OPER_CAP_RPT", "RMS_CLOSED_CNT", "RMS_CLOSED_RSN_CD",
               "WAITLIST_CNT", "STAFF_ONSITE_CNT", "SYN_FLAG"]
    mon_rows = []
    stf_planted = False
    for p in providers:
        if p["status"] == "C":
            continue
        for yr in [2022, 2023, 2024]:
            vdt = date(yr, rng.randint(2, 11), rng.randint(1, 28))
            enrl = int(p["cap_tot"] * rng.uniform(0.65, 0.95))
            # Plant STF closure once (satisfies test_fixture_staffed_below_licensed)
            if not stf_planted:
                rms_closed = 1
                rms_rsn    = "STF"
                waitlist   = rng.randint(1, 5)
                stf_planted = True
            else:
                rms_closed = 0
                rms_rsn    = ""
                waitlist   = rng.randint(0, 2)
            staff = max(1, enrl // 6)
            mon_rows.append([
                p["lic_nbr"], mmddyyyy(vdt),
                wchoice(rng, VISIT_TYPES, [70, 20, 10]),
                enrl, p["cap_tot"], rms_closed, rms_rsn, waitlist, staff, "Y",
            ])
    write_pipe(out_dir / "SYN_LIC_MONITOR.txt", mon_hdr, mon_rows)

    # --- 4. Licensing applications (SD-1) ------------------------------------

    app_hdr = ["APP_NBR", "LIC_NBR", "APP_TYPE_CD", "RECV_DT", "COMPLETE_DT",
               "INSPECT_DT", "DECISION_DT", "DECISION_CD", "REQ_CAP", "SYN_FLAG"]
    app_rows = []
    app_seq  = 1
    for p in providers:
        # Initial application
        recv = p["orig_dt"] - timedelta(days=rng.randint(60, 120))
        comp = recv + timedelta(days=rng.randint(14, 30))
        insp = comp + timedelta(days=rng.randint(7, 21))
        dec  = insp + timedelta(days=rng.randint(5, 14))
        app_rows.append([
            f"A{app_seq:07d}", p["lic_nbr"], "INIT",
            mmddyyyy(recv), mmddyyyy(comp), mmddyyyy(insp), mmddyyyy(dec),
            "APR", p["cap_tot"], "Y",
        ])
        app_seq += 1
        # Renewal for active providers
        if p["status"] == "A" and rng.random() < 0.6:
            r2 = p["eff_dt"] - timedelta(days=rng.randint(60, 90))
            app_rows.append([
                f"A{app_seq:07d}", p["lic_nbr"], "REN",
                mmddyyyy(r2),
                mmddyyyy(r2 + timedelta(days=14)),
                mmddyyyy(r2 + timedelta(days=28)),
                mmddyyyy(r2 + timedelta(days=40)),
                "APR", p["cap_tot"], "Y",
            ])
            app_seq += 1
    write_pipe(out_dir / "SYN_LIC_APPLICATION.txt", app_hdr, app_rows)

    # --- 5. Workforce persons (SD-2) ----------------------------------------

    n_workers = 1500
    persons   = []
    ssn_used  = set()

    def unique_ssn(r, area=None):
        for _ in range(100):
            s = synssn(r, area)
            if s not in ssn_used:
                ssn_used.add(s)
                return s
        raise RuntimeError("SSN space exhausted")

    for i in range(1, n_workers + 1):
        last  = rng.choice(LAST_NAMES)
        first = rng.choice(FIRST_NAMES)
        dob   = syndate_between(rng, date(1960, 1, 1), date(2000, 1, 1))
        ssn   = unique_ssn(rng)
        ed    = wchoice(rng, ED_CODES, [10, 25, 25, 30, 10])
        lvl   = wchoice(rng, CAREER_LVL, [15, 20, 25, 20, 15, 5])
        reg   = syndate_between(rng, date(2010, 1, 1), date(2024, 1, 1))
        persons.append({
            "reg_id":  f"REG{i:06d}",
            "last":    last,
            "first":   first,
            "dob":     dob,
            "ssn":     ssn,
            "ed":      ed,
            "lvl":     lvl,
            "reg_dt":  reg,
        })

    # F3 — DOB mismatch: REG001002 has dob 1985-06-14 in WFR_PERSON;
    #       TRN_ENROLLMENT will record 1985-06-15 for the same person
    persons[1001]["dob"] = date(1985, 6, 14)  # index 1001 = REG001002

    per_hdr = ["REG_ID", "LAST_NM", "FIRST_NM", "DOB", "SSN",
               "HIGHEST_ED_CD", "CAREER_LVL_CD", "REG_DT", "SYN_FLAG"]
    per_rows = [[p["reg_id"], p["last"], p["first"], iso(p["dob"]),
                 p["ssn"], p["ed"], p["lvl"], mmddyyyy(p["reg_dt"]), "Y"]
                for p in persons]
    write_pipe(out_dir / "SYN_WFR_PERSON.txt", per_hdr, per_rows)

    # --- 6. Employment records (SD-2) ----------------------------------------

    # Assign workers to providers; active providers only
    active_prvs = [p for p in providers if p["status"] == "A"]
    emp_hdr = ["REG_ID", "LIC_NBR", "POSITION_CD", "PRIM_AGE_GRP_CD",
               "HIRE_DT", "SEP_DT", "SEP_RSN_CD", "HRLY_WAGE", "WKLY_HRS",
               "HLTH_BEN_IND", "LAST_VERIFIED_DT", "SYN_FLAG"]
    emp_rows = []
    worker_prv = {}   # reg_id → current lic_nbr (for UI wages)

    for idx_p, p in enumerate(persons):
        prv = rng.choice(active_prvs)
        ftype = prv["ftype"]
        pos   = wchoice(rng, POSITIONS[ftype], POS_WTS[ftype])
        ag    = rng.choice(["INF", "TOD", "PRE", "SCH"][:len(AGE_GROUPS_CCC)])
        hire  = syndate_between(rng, prv["orig_dt"], date(2024, 6, 1))
        is_sep = idx_p >= 1200  # last 300 workers are historical (separated)
        if is_sep:
            sep_min = hire + timedelta(days=90)
            sep_max = date(2023, 12, 31)
            if sep_min >= sep_max:
                sep_max = sep_min + timedelta(days=90)
            sep_dt  = syndate_between(rng, sep_min, sep_max)
            sep_rsn = wchoice(rng, ["VOL", "INV", "CLS", "UNK"], [60, 15, 15, 10])
            sep_str = mmddyyyy(sep_dt)
        else:
            sep_dt  = None
            sep_rsn = ""
            sep_str = ""

        base_wage = {
            "DIR": rng.uniform(18.0, 28.0),
            "LT":  rng.uniform(14.0, 20.0),
            "AT":  rng.uniform(12.0, 17.0),
            "AIDE": rng.uniform(11.0, 15.0),
            "SUB":  rng.uniform(10.0, 14.0),
            "FCCP": rng.uniform(12.0, 18.0),
        }[pos]
        wage     = round(base_wage, 2)
        wkly_hrs = rng.choice([20, 25, 30, 35, 38, 40])
        hlth     = wchoice(rng, ["Y", "N"], [45, 55])
        verified = date(2024, rng.randint(1, 11), rng.randint(1, 28))
        worker_prv[p["reg_id"]] = prv["lic_nbr"]
        emp_rows.append([
            p["reg_id"], prv["lic_nbr"], pos, ag,
            mmddyyyy(hire), sep_str, sep_rsn,
            f"{wage:.2f}", wkly_hrs, hlth, mmddyyyy(verified), "Y",
        ])

    # F2 — annual wage in HRLY_WAGE for REG001001 (index 1000)
    emp_rows[1000][7] = "28860.00"   # annual salary, not hourly

    write_pipe(out_dir / "SYN_WFR_EMPLOYMENT.txt", emp_hdr, emp_rows)

    # --- 7. Credentials (SD-2) -----------------------------------------------

    cred_hdr = ["REG_ID", "CRED_CD", "AWARD_DT", "EXP_DT", "ISSUER_CD", "SYN_FLAG"]
    cred_rows = []
    for p in persons[:1050]:  # ~70 % have credentials
        n_creds = rng.choices([1, 2], weights=[80, 20])[0]
        for _ in range(n_creds):
            cred = rng.choice(CRED_CODES)
            award = syndate_between(rng, date(2010, 1, 1), date(2023, 1, 1))
            if cred in ("CDA", "ITC"):
                exp = award + timedelta(days=3 * 365)
            else:
                exp = date(2027, 12, 31)
            issuer = "SNCC" if cred in ("CDA", "ITC", "AAECE") else "MNDE"
            cred_rows.append([p["reg_id"], cred, mmddyyyy(award),
                              mmddyyyy(exp), issuer, "Y"])
    write_pipe(out_dir / "SYN_WFR_CREDENTIAL.txt", cred_hdr, cred_rows)

    # --- 8. UI wages (SD-3) --------------------------------------------------

    # Quarters 2020Q1 – 2024Q4
    quarters = []
    for yr in range(2020, 2025):
        for q in range(1, 5):
            quarters.append((yr, q))

    ui_hdr  = ["SSN", "YR_QTR", "EMPLOYER_UI_NBR", "EMPLOYER_NAICS6",
               "EMPLOYER_OWN_CD", "QTR_WAGES", "SYN_FLAG"]
    ui_rows = []
    ui_seq  = 1

    for idx_p, p in enumerate(persons):
        # Find hire and sep from emp_rows
        hire_str = emp_rows[idx_p][4]
        sep_str_ = emp_rows[idx_p][5]
        try:
            hire_dt = date(int(hire_str[4:8]), int(hire_str[:2]), int(hire_str[2:4]))
        except Exception:
            hire_dt = date(2020, 1, 1)
        if sep_str_:
            try:
                sep_date = date(int(sep_str_[4:8]), int(sep_str_[:2]),
                                int(sep_str_[2:4]))
            except Exception:
                sep_date = date(2024, 12, 31)
        else:
            sep_date = date(2024, 12, 31)

        wkly_hrs = emp_rows[idx_p][8]
        try:
            hrly = float(emp_rows[idx_p][7])
        except ValueError:
            hrly = 15.0
        qtr_wage = round(hrly * int(wkly_hrs) * 13, 2)

        emp_naics = NAICS_CC
        emp_ui    = f"UI{ui_seq:07d}"
        ui_seq   += 1

        for yr, q in quarters:
            qstart = date(yr, (q - 1) * 3 + 1, 1)
            if qstart < hire_dt or qstart > sep_date:
                continue
            # ~90 % appearance rate per active quarter
            if rng.random() > 0.90:
                continue
            noise = round(rng.uniform(-50, 50), 2)
            ui_rows.append([p["ssn"], f"{yr}Q{q}", emp_ui, emp_naics,
                            "1", f"{max(0, qtr_wage + noise):.2f}", "Y"])

        # Leavers get some K12/elder quarters after separation
        if sep_str_:
            other_naics = rng.choice([NAICS_K12, NAICS_ELDER, NAICS_NURS])
            for yr, q in quarters:
                qstart = date(yr, (q - 1) * 3 + 1, 1)
                if qstart <= sep_date or qstart > sep_date + timedelta(days=365):
                    continue
                if rng.random() > 0.6:
                    continue
                other_wage = round(qtr_wage * rng.uniform(0.9, 1.3), 2)
                other_ui   = f"UI{ui_seq:07d}"
                ui_seq    += 1
                ui_rows.append([p["ssn"], f"{yr}Q{q}", other_ui, other_naics,
                                "1", f"{other_wage:.2f}", "Y"])

    write_pipe(out_dir / "SYN_UI_WAGE.txt", ui_hdr, ui_rows)

    # --- 9. Household survey (SD-4) ------------------------------------------

    hh_hdr = ["HH_ID", "SURVEY_YR", "STRATUM", "PSU", "HH_WT",
               "SVC_REGION_CD", "COUNTY_FIPS", "HH_INC_CAT", "FPL_PCT",
               "N_ADULTS", "P1_WORK_HRS", "P2_WORK_HRS", "P1_SCHED_CD",
               "P2_SCHED_CD", "COMMUTE_MIN", "HEARD_PROG_IND",
               "BELIEVES_ELIG_CD", "EVER_APPLIED_IND", "SYN_FLAG"]
    hh_rows = []
    hh_child_rows = []
    hh_child_hdr  = ["HH_ID", "CHILD_NBR", "AGE_MO", "CUR_CARE_CD",
                     "CUR_CARE_HRS", "CUR_SUB_IND", "PREF_CARE_CD",
                     "FREE_CTR_USE_CD", "CARE_ENDED_12M_IND", "CARE_END_RSN_CD",
                     "OFFER_REFUSED_IND", "REFUSE_RSN_CD", "SYN_FLAG"]

    psu_seq = {county: 1 for county in COUNTY_FIPS}
    for i in range(1, 501):
        yr    = rng.choice([2022, 2023])
        fips  = pick_county(rng)
        region = COUNTY_REGION[fips]
        psu_id = f"PSU{psu_seq[fips]:03d}"
        psu_seq[fips] += 1
        stratum = f"{region}{rng.choice(['A','B'])}"
        wt    = round(rng.uniform(1500, 2500), 1)
        inc   = wchoice(rng, INCOME_CATS, [30, 45, 25])
        fpl   = {"A": rng.randint(60, 130),
                 "B": rng.randint(130, 220),
                 "C": rng.randint(220, 350)}[inc]
        n_ad  = rng.choice([1, 2])
        p1_hrs = rng.choice([20, 25, 28, 30, 32, 35, 38, 40])
        p2_hrs = rng.choice([0, 12, 20, 30, 38, 40]) if n_ad == 2 else 0
        p1_sch = wchoice(rng, SCHEDULE_CD, SCHEDULE_WTS)
        p2_sch = wchoice(rng, SCHEDULE_CD, SCHEDULE_WTS) if p2_hrs > 0 else ""
        comm   = rng.randint(10, 55)
        heard  = rng.choice(["Y", "N"])
        elig   = rng.choice(["Y", "N", "DK"])
        applied = "Y" if elig == "Y" and rng.random() < 0.6 else "N"
        hh_rows.append([
            f"HH{i:06d}", yr, stratum, psu_id, wt, region, fips,
            inc, fpl, n_ad, p1_hrs, p2_hrs, p1_sch, p2_sch,
            comm, heard, elig, applied, "Y",
        ])
        # 1-2 children per HH
        n_ch = rng.choices([1, 2], weights=[70, 30])[0]
        for cn in range(1, n_ch + 1):
            age_mo  = rng.randint(0, 143)
            care_cd = rng.choice(["CTR", "FCH", "REL", "NCARE", "NONE"])
            hrs     = rng.randint(10, 50) if care_cd != "NONE" else 0
            sub_ind = "Y" if applied == "Y" and rng.random() < 0.5 else "N"
            pref    = rng.choice(["CTR", "FCH", "REL", "NCARE"])
            free    = rng.choice(["Y", "N"])
            ended   = rng.choice(["Y", "N"])
            end_rsn = rng.choice(["COST", "QUAL", "MOVE", ""]) if ended == "Y" else ""
            refused = "N"
            ref_rsn = ""
            hh_child_rows.append([
                f"HH{i:06d}", cn, age_mo, care_cd, hrs, sub_ind,
                pref, free, ended, end_rsn, refused, ref_rsn, "Y",
            ])
    write_pipe(out_dir / "SYN_HH_SURVEY.txt", hh_hdr, hh_rows)
    write_pipe(out_dir / "SYN_HH_CHILD.txt", hh_child_hdr, hh_child_rows)

    # --- 10. Subsidy (SD-5) --------------------------------------------------

    n_families = 600
    fam_hdr = ["RPT_MO", "CASE_NBR", "HOH_LAST_NM", "HOH_FIRST_NM",
               "HOH_DOB", "HOH_SSN", "FAM_SIZE", "MO_INCOME",
               "REASON_CARE_CD", "TANF_IND", "COPAY_AMT",
               "HOME_ZIP5", "COUNTY_FIPS", "SYN_FLAG"]
    fam_rows   = []
    child_rows = []
    prv_rows   = []  # SUB_PROVIDER rows
    sub_app_rows = []
    sub_prv_seen = {}  # lic_nbr → prv_id
    sub_prv_seq  = 1

    child_hdr = ["RPT_MO", "CASE_NBR", "CHILD_SEQ", "CHILD_NM", "CHILD_DOB",
                 "PRV_ID", "SETTING_CD", "REG_STATUS_CD", "AUTH_START_DT",
                 "AUTH_END_DT", "CARE_HRS_MO", "PAID_AMT_MO", "SYN_FLAG"]

    sub_prv_hdr = ["PRV_ID", "LIC_NBR", "RATE_TIER_CD", "SYN_FLAG"]

    sub_app_hdr = ["APP_ID", "CASE_NBR", "APP_DT", "DECISION_DT",
                   "DECISION_CD", "WAITLIST_IND", "CHILD_CNT", "SYN_FLAG"]
    sub_app_seq = 1

    # Base months: Jan 2024 – May 2024; some families start earlier
    all_months = []
    for yr in [2023, 2024]:
        for mo in range(1, 13):
            if yr == 2023 and mo < 10:
                continue
            if yr == 2024 and mo > 5:
                continue
            all_months.append((yr, mo))

    # Active providers that accept CCDF
    ccdf_prvs = [p for p in active_prvs if p["ccdf"] == "Y"]

    ssn_used_fam = set()

    for fi in range(1, n_families + 1):
        case_nbr = f"C{fi:07d}"
        last     = rng.choice(LAST_NAMES)
        first    = rng.choice(FIRST_NAMES)
        dob_hoh  = syndate_between(rng, date(1975, 1, 1), date(2000, 1, 1))
        ssn_hoh  = unique_ssn(rng)
        fips     = pick_county(rng)
        region   = COUNTY_REGION[fips]
        zip5     = COUNTY_ZIP[fips]
        fam_sz   = rng.randint(2, 6)
        income   = round(fam_sz * rng.uniform(400, 900), 2)
        reason   = rng.choice(REASON_CARE)
        tanf     = "Y" if rng.random() < 0.08 else "N"
        copay    = round(rng.uniform(0, 200), 2)
        n_ch     = rng.choices([1, 2], weights=[65, 35])[0]

        # Assign a provider for this family
        if ccdf_prvs:
            prv = rng.choice(ccdf_prvs)
        else:
            prv = rng.choice(active_prvs)
        lic_nbr = prv["lic_nbr"]

        # Ensure PRV_ID registered
        if lic_nbr not in sub_prv_seen:
            prv_id = f"P{sub_prv_seq:07d}"
            sub_prv_seen[lic_nbr] = prv_id
            tier = wchoice(rng, ["T1", "T2", "T3", "T4"], [10, 20, 40, 30])
            prv_rows.append([prv_id, lic_nbr, tier, "Y"])
            sub_prv_seq += 1
        prv_id = sub_prv_seen[lic_nbr]

        # Subsidy application
        app_dt = date(2023, rng.randint(9, 12), rng.randint(1, 28))
        dec_dt = app_dt + timedelta(days=rng.randint(20, 45))
        sub_app_rows.append([
            f"SA{sub_app_seq:06d}", case_nbr, iso(app_dt), iso(dec_dt),
            "APR", "N", n_ch, "Y",
        ])
        sub_app_seq += 1

        # F5 — missing subsidy month: C0000600 (NE region) skips 202402
        # Force C0000600 into NE region
        if fi == 600:
            fips   = "27137"  # St. Louis (NE)
            region = "NE"
            zip5   = "55802"

        # Active months
        n_months_active = rng.randint(3, len(all_months))
        active_months   = sorted(rng.sample(all_months, n_months_active))
        # Remove Feb 2024 for C0000600 (F5)
        if fi == 600:
            active_months = [(yr, mo) for yr, mo in active_months
                            if not (yr == 2024 and mo == 2)]
            # Ensure 2024-01 and 2024-03 present
            if (2024, 1) not in active_months:
                active_months.append((2024, 1))
            if (2024, 3) not in active_months:
                active_months.append((2024, 3))
            active_months = sorted(set(active_months))

        for yr, mo in active_months:
            rptmo_str = f"{yr}{mo:02d}"
            fam_rows.append([
                rptmo_str, case_nbr, last, first, iso(dob_hoh), ssn_hoh,
                fam_sz, f"{income:.2f}", reason, tanf,
                f"{copay:.2f}", zip5, fips, "Y",
            ])
            # Children
            for cn in range(1, n_ch + 1):
                child_dob = syndate_between(rng, date(2016, 1, 1), date(2024, 1, 1))
                age_mo    = (date(yr, mo, 1) - child_dob).days // 30
                if age_mo < 0:
                    child_dob = date(yr - 1, mo, 1)
                    age_mo    = 12
                ag = ("INF" if age_mo < 17 else
                      "TOD" if age_mo < 36 else
                      "PRE" if age_mo < 60 else "SCH")
                rate = {
                    "INF": rng.uniform(220, 300),
                    "TOD": rng.uniform(195, 265),
                    "PRE": rng.uniform(175, 240),
                    "SCH": rng.uniform(150, 200),
                }[ag]
                auth_start = date(yr, mo, 1)
                end_mo     = mo + 6
                end_yr     = yr
                if end_mo > 12:
                    end_mo -= 12
                    end_yr += 1
                auth_end   = date(end_yr, end_mo, 28)
                child_rows.append([
                    rptmo_str, case_nbr, cn,
                    f"{last} Child{cn}",
                    iso(child_dob), prv_id,
                    "04",  # center-based
                    "L" if lic_nbr else "U",
                    iso(auth_start), iso(auth_end),
                    rng.randint(80, 175),
                    f"{rate * 4:.2f}", "Y",
                ])

    # F4 — exempt provider no license: add one entry with blank LIC_NBR
    prv_rows.append(["P_EXMPT", "", "T1", "Y"])

    write_pipe(out_dir / "SYN_SUB_FAMILY_MONTH.txt", fam_hdr, fam_rows)
    write_pipe(out_dir / "SYN_SUB_CHILD_MONTH.txt",  child_hdr, child_rows)
    write_pipe(out_dir / "SYN_SUB_PROVIDER.txt",     sub_prv_hdr, prv_rows)
    write_pipe(out_dir / "SYN_SUB_APPLICATION.txt",  sub_app_hdr, sub_app_rows)

    # --- 11. Aggregate labor / wage tables (SD-6, SD-7) ---------------------

    areas = ["SYN", "M", "SE", "NE", "C"]
    area_empl_wt = {"SYN": 1.0, "M": 0.6, "SE": 0.15, "NE": 0.10, "C": 0.15}

    sec_hdr = ["YR_QTR", "AREA_CD", "NAICS6", "OWN_CD",
               "EMPL_AVG", "HIRES", "SEPS", "AVG_WKLY_WAGE", "SYN_FLAG"]
    sec_rows = []
    base_empl = {"SYN": 420, "M": 250, "SE": 65, "NE": 42, "C": 63}
    for yr in range(2020, 2025):
        for q in range(1, 5):
            yq = f"{yr}Q{q}"
            for area in areas:
                for naics, own, base, wage_base in [
                    (NAICS_CC,    "1", base_empl[area],       540),
                    (NAICS_NURS,  "1", int(base_empl[area]*0.6), 490),
                    (NAICS_ELDER, "1", int(base_empl[area]*0.4), 460),
                    (NAICS_K12,   "3", int(base_empl[area]*2.0), 850),
                ]:
                    growth = 1 + (yr - 2020) * 0.015
                    empl   = max(1, int(base * growth + rng.randint(-3, 3)))
                    hires  = max(0, int(empl * 0.05 + rng.randint(0, 3)))
                    seps   = max(0, int(empl * 0.05 + rng.randint(0, 3)))
                    wage   = round(wage_base * growth + rng.uniform(-10, 10), 2)
                    sec_rows.append([yq, area, naics, own, empl,
                                     hires, seps, wage, "Y"])
    write_pipe(out_dir / "SYN_SEC_LABOR_QTR.txt", sec_hdr, sec_rows)

    occ_hdr = ["SURVEY_YR", "AREA_CD", "SOC_CD", "EMPL",
               "MED_HRLY", "P25_HRLY", "P75_HRLY", "SYN_FLAG"]
    occ_rows = []
    for yr in range(2020, 2025):
        for area in areas:
            for soc, med, p25, p75 in [
                ("39-9011", 13.75, 11.25, 16.50),
                ("25-2011", 19.50, 16.75, 23.00),
                ("25-2012", 24.00, 20.50, 28.00),
                ("31-1122", 13.25, 11.00, 15.50),
            ]:
                g    = 1 + (yr - 2020) * 0.025
                empl = max(5, int(base_empl[area] * g + rng.randint(-5, 5)))
                occ_rows.append([yr, area, soc,
                                 empl,
                                 round(med * g, 2),
                                 round(p25 * g, 2),
                                 round(p75 * g, 2), "Y"])
    write_pipe(out_dir / "SYN_OCC_WAGE_YR.txt", occ_hdr, occ_rows)

    post_hdr = ["YR_QTR", "AREA_CD", "SECTOR_CD",
                "POSTINGS", "MED_DAYS_OPEN", "SYN_FLAG"]
    post_rows = []
    for yr in range(2020, 2025):
        for q in range(1, 5):
            yq = f"{yr}Q{q}"
            for area in areas:
                g = 1 + (yr - 2020) * 0.03
                post_rows.append([yq, area, "CC",
                                   max(5, int(28 * g + rng.randint(-3, 3))),
                                   rng.randint(30, 55), "Y"])
    write_pipe(out_dir / "SYN_POSTINGS_QTR.txt", post_hdr, post_rows)

    pay_hdr = ["PAY_YR", "SECTOR_CD", "ROLE_CD", "CRED_CD",
               "ANNUAL_SALARY", "CONTRACT_DAYS", "SYN_FLAG"]
    # Copy from existing reference
    pay_rows = [
        [2023,"PK","LT","PKCERT","52000.00",185,"Y"],
        [2023,"PK","LT","BAECE", "50000.00",185,"Y"],
        [2023,"PK","LT","AAECE", "46000.00",185,"Y"],
        [2023,"PK","DIR","BAECE","62000.00",185,"Y"],
        [2023,"K12","LT","PKCERT","56000.00",185,"Y"],
        [2023,"K12","LT","BAECE", "54000.00",185,"Y"],
        [2022,"PK","LT","PKCERT","49500.00",185,"Y"],
        [2022,"PK","LT","BAECE", "47800.00",185,"Y"],
        [2022,"PK","DIR","BAECE","59000.00",185,"Y"],
        [2021,"PK","LT","PKCERT","47200.00",185,"Y"],
        [2021,"PK","LT","BAECE", "45500.00",185,"Y"],
        [2021,"PK","DIR","BAECE","56500.00",185,"Y"],
        [2020,"PK","LT","PKCERT","45000.00",185,"Y"],
        [2020,"PK","LT","BAECE", "43500.00",185,"Y"],
        [2020,"PK","DIR","BAECE","54000.00",185,"Y"],
    ]
    write_pipe(out_dir / "SYN_SEC_PAY_SCHEDULE.txt", pay_hdr, pay_rows)

    job_hdr = ["SECTOR_CD","ROLE_CD","ATTR_CD","ATTR_VAL",
               "EFF_DT","END_DT","SRC_DOC","SYN_FLAG"]
    job_rows = [
        ["CC","LT","DHRS","8","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","LT","CALM","11","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","LT","AGES","INF-SCH","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","LT","CRED","CDA","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","LT","PHYS","2","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","AT","DHRS","8","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","AT","CALM","11","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","AT","CRED","CDA","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","AT","PHYS","2","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","DIR","DHRS","8","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","DIR","CALM","12","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["CC","DIR","CRED","BAECE","01012010","","MN-CC-JOB-DESC-2010","Y"],
        ["PK","LT","DHRS","6.5","01012010","","MN-PK-CONTRACT-2010","Y"],
        ["PK","LT","CALM","10","01012010","","MN-PK-CONTRACT-2010","Y"],
        ["PK","LT","AGES","PRE","01012010","","MN-PK-CONTRACT-2010","Y"],
        ["PK","LT","CRED","PKCERT","01012010","","MN-PK-CONTRACT-2010","Y"],
        ["PK","LT","PHYS","1","01012010","","MN-PK-CONTRACT-2010","Y"],
        ["EC","AT","DHRS","8","01012015","","MN-EC-JOB-DESC-2015","Y"],
        ["EC","AT","CALM","12","01012015","","MN-EC-JOB-DESC-2015","Y"],
        ["EC","AT","PHYS","3","01012015","","MN-EC-JOB-DESC-2015","Y"],
    ]
    write_pipe(out_dir / "SYN_JOB_ATTRIBUTE.txt", job_hdr, job_rows)

    # --- 12. Training enrollment (SD-2 adjacent) ----------------------------

    trn_hdr = ["ENRL_ID", "REG_ID", "STUDENT_NM", "DOB", "PROG_CD",
               "ENRL_DT", "EXIT_DT", "EXIT_CD", "CRED_AWARDED_CD",
               "SPONSOR_LIC_NBR", "SYN_FLAG"]
    trn_rows = []
    for i in range(1, 201):
        p     = persons[rng.randint(0, 1499)]
        prog  = rng.choice(PROG_CODES)
        enrl  = syndate_between(rng, date(2020, 1, 1), date(2023, 6, 1))
        dur   = {"CDAP": 365, "ITCP": 275, "AAECP": 730, "ECAPP": 548}[prog]
        exit_ = enrl + timedelta(days=dur + rng.randint(-30, 30))
        cred  = {"CDAP": "CDA", "ITCP": "ITC", "AAECP": "AAECE",
                 "ECAPP": "CDA"}[prog]
        sponsor = rng.choice(active_prvs[:50])["lic_nbr"] if rng.random() < 0.5 else ""
        # F3 — plant DOB mismatch for REG001002 in one TRN record
        dob_str = iso(p["dob"])
        if p["reg_id"] == "REG001002":
            dob_str = "1985-06-15"  # one day off from WFR_PERSON (1985-06-14)
        trn_rows.append([
            f"E{i:07d}", p["reg_id"],
            f"{p['last']} {p['first']}",
            dob_str, prog,
            mmddyyyy(enrl), mmddyyyy(exit_), "CMP", cred,
            sponsor, "Y",
        ])
    write_pipe(out_dir / "SYN_TRN_ENROLLMENT.txt", trn_hdr, trn_rows)

    # --- 13. Reference / rule tables (mostly copied) -------------------------

    # TRN_PROGRAM
    write_pipe(out_dir / "SYN_TRN_PROGRAM.txt",
               ["PROG_CD","PROG_YR","PROG_NM","CRED_CD","NOMINAL_MO",
                "SEATS_YR","APPRENTICE_IND","FUNDED_IND","SYN_FLAG"],
               [["CDAP",2022,"Child Development Associate Program","CDA",12,20,"N","Y","Y"],
                ["CDAP",2023,"Child Development Associate Program","CDA",12,20,"N","Y","Y"],
                ["CDAP",2024,"Child Development Associate Program","CDA",12,22,"N","Y","Y"],
                ["ITCP",2022,"Infant-Toddler Credential Program","ITC",9,12,"N","Y","Y"],
                ["ITCP",2023,"Infant-Toddler Credential Program","ITC",9,12,"N","Y","Y"],
                ["ITCP",2024,"Infant-Toddler Credential Program","ITC",9,14,"N","Y","Y"],
                ["AAECP",2022,"Associate Degree in Early Childhood Education","AAECE",24,30,"N","N","Y"],
                ["AAECP",2023,"Associate Degree in Early Childhood Education","AAECE",24,30,"N","N","Y"],
                ["AAECP",2024,"Associate Degree in Early Childhood Education","AAECE",24,32,"N","N","Y"],
                ["ECAPP",2023,"Early Childhood Apprenticeship Program","CDA",18,8,"Y","Y","Y"],
                ["ECAPP",2024,"Early Childhood Apprenticeship Program","CDA",18,10,"Y","Y","Y"]])

    # CRED_ELIGIBILITY
    write_pipe(out_dir / "SYN_CRED_ELIGIBILITY.txt",
               ["CRED_CD","SECTOR_CD","ROLE_CD","EFF_DT","END_DT","RULE_ID","SYN_FLAG"],
               [["CDA","CC","LT","01012010","","R000001","Y"],
                ["CDA","CC","AT","01012010","","R000001","Y"],
                ["CDA","CC","FCCP","01012010","","R000001","Y"],
                ["ITC","CC","LT","01012010","","R000001","Y"],
                ["ITC","CC","AT","01012010","","R000001","Y"],
                ["AAECE","CC","LT","01012010","","R000002","Y"],
                ["AAECE","CC","DIR","01012010","","R000002","Y"],
                ["AAECE","PK","LT","01012010","","R000003","Y"],
                ["BAECE","CC","LT","01012010","","R000002","Y"],
                ["BAECE","CC","DIR","01012010","","R000002","Y"],
                ["BAECE","PK","LT","01012010","","R000003","Y"],
                ["BAECE","K12","LT","01012010","","R000004","Y"],
                ["PKCERT","PK","LT","01012010","","R000003","Y"],
                ["PKCERT","K12","LT","01012010","","R000004","Y"],
                ["CDA","EC","AT","01012015","","R000005","Y"],
                ["CDA","DC","AT","01012015","","R000005","Y"]])

    # RULE_RATIO (MN 9502.0435)
    write_pipe(out_dir / "SYN_RULE_RATIO.txt",
               ["RULE_ID","VERSION_NBR","FAC_TYPE_CD","AGE_GRP_CD",
                "STAFF_CNT","CHILD_CNT","MAX_GROUP","SYN_FLAG"],
               [["R000006",2,"CCC","INF",1,4,8,"Y"],
                ["R000006",2,"CCC","TOD",1,7,14,"Y"],
                ["R000006",2,"CCC","PRE",1,10,20,"Y"],
                ["R000006",2,"CCC","SCH",1,15,30,"Y"],
                ["R000006",2,"GCH","INF",1,3,6,"Y"],
                ["R000006",2,"GCH","TOD",1,4,8,"Y"],
                ["R000006",2,"GCH","PRE",1,6,12,"Y"],
                ["R000006",2,"FCH","INF",1,2,4,"Y"],
                ["R000006",2,"FCH","TOD",1,3,6,"Y"],
                ["R000006",2,"FCH","PRE",1,4,8,"Y"],
                ["R000006",1,"CCC","INF",1,4,8,"Y"],
                ["R000006",1,"CCC","TOD",1,6,12,"Y"],
                ["R000006",1,"CCC","PRE",1,12,20,"Y"],
                ["R000006",1,"CCC","SCH",1,15,24,"Y"]])

    # RULE_RATE
    write_pipe(out_dir / "SYN_RULE_RATE.txt",
               ["RULE_ID","VERSION_NBR","FAC_TYPE_CD","AGE_GRP_CD",
                "SVC_REGION_CD","QRIS_LVL","RATE_UNIT_CD","RATE_AMT","SYN_FLAG"],
               [["R000007",1,"CCC","INF","M",4,"WK","280.00","Y"],
                ["R000007",1,"CCC","INF","M",3,"WK","250.00","Y"],
                ["R000007",1,"CCC","INF","M",1,"WK","220.00","Y"],
                ["R000007",1,"CCC","TOD","M",4,"WK","250.00","Y"],
                ["R000007",1,"CCC","TOD","M",3,"WK","225.00","Y"],
                ["R000007",1,"CCC","PRE","M",4,"WK","215.00","Y"],
                ["R000007",1,"CCC","PRE","M",3,"WK","195.00","Y"],
                ["R000007",1,"CCC","SCH","M",4,"WK","180.00","Y"],
                ["R000007",1,"CCC","INF","SE",4,"WK","265.00","Y"],
                ["R000007",1,"CCC","INF","SE",3,"WK","238.00","Y"],
                ["R000007",1,"CCC","PRE","SE",4,"WK","205.00","Y"],
                ["R000007",1,"CCC","PRE","SE",3,"WK","185.00","Y"],
                ["R000007",1,"FCH","INF","M",3,"WK","230.00","Y"],
                ["R000007",1,"FCH","PRE","M",3,"WK","175.00","Y"],
                ["R000007",1,"GCH","INF","SE",3,"WK","235.00","Y"],
                ["R000007",1,"GCH","PRE","SE",3,"WK","180.00","Y"]])

    # RULE_ELIG
    write_pipe(out_dir / "SYN_RULE_ELIG.txt",
               ["RULE_ID","VERSION_NBR","FAM_SIZE","INCOME_LIMIT_MO",
                "PCT_SMI","SYN_FLAG"],
               [["R000008",1,1,"2080.00",85,"Y"],
                ["R000008",1,2,"2805.00",85,"Y"],
                ["R000008",1,3,"3530.00",85,"Y"],
                ["R000008",1,4,"4255.00",85,"Y"],
                ["R000008",1,5,"4980.00",85,"Y"],
                ["R000008",1,6,"5705.00",85,"Y"],
                ["R000008",1,7,"6430.00",85,"Y"],
                ["R000008",1,8,"7155.00",85,"Y"]])

    # RULE_DOC (MN citations)
    write_pipe(out_dir / "SYN_RULE_DOC.txt",
               ["RULE_ID","VERSION_NBR","CITATION","RULE_TYPE_CD",
                "ISSUING_BODY_CD","EFF_DT","END_DT","TEXT_FILE","SYN_FLAG"],
               [["R000001",1,"MN Rules 9502.0335 (child care center licensing)","CRED","MNDHS","01012010","","rules/MN-R000001-v1.txt","Y"],
                ["R000001",2,"MN Rules 9502.0335 (amended 2020)","CRED","MNDHS","01012020","","rules/MN-R000001-v2.txt","Y"],
                ["R000002",1,"MN Rules 9502.0375 (family child care licensing)","CRED","MNDHS","01012010","","rules/MN-R000002-v1.txt","Y"],
                ["R000003",1,"MN Statutes §124D.165 (Voluntary Pre-Kindergarten)","CRED","MNDE","01012010","","rules/MN-R000003-v1.txt","Y"],
                ["R000004",1,"MN Rules 8710.6000 (early childhood teacher licensure)","CRED","MNDE","01012010","","rules/MN-R000004-v1.txt","Y"],
                ["R000005",1,"MN Rules 9502.0435 (staff qualifications)","CRED","MNDHS","01012015","","rules/MN-R000005-v1.txt","Y"],
                ["R000006",1,"MN Rules 9502.0435 (staff-to-child ratios, superseded)","RATO","MNDHS","01012010","","rules/MN-R000006-v1.txt","Y"],
                ["R000006",2,"MN Rules 9502.0435 (staff-to-child ratios)","RATO","MNDHS","01012018","","rules/MN-R000006-v2.txt","Y"],
                ["R000007",1,"MN DHS CCAP Rate Schedule FY2024 (Bulletin 24-68-05)","RATE","MNDHS","07012023","06302024","rules/MN-R000007-v1.txt","Y"],
                ["R000008",1,"MN Statutes §119B.09 (CCAP eligibility criteria)","ELIG","MNDHS","01012018","","rules/MN-R000008-v1.txt","Y"]])

    # CHG_EVENT (MN citations)
    write_pipe(out_dir / "SYN_CHG_EVENT.txt",
               ["EVENT_ID","EVENT_TYPE_CD","ANNOUNCE_DT","EFF_DT","RULE_ID",
                "NEW_VERSION_NBR","SUMMARY","SRC_CITATION","SYN_FLAG"],
               [["EV00000001","RAMD","11012019","01012020","R000001",2,
                 "MN Rules 9502 amended: ITC added as qualifying credential for lead teacher role",
                 "MN Rules 9502.0335 (2019 amendment)","Y"],
                ["EV00000002","RATE","06012023","07012023","R000007",1,
                 "FY2024 MN CCAP rate schedule adopted; average rate increase 4.2 percent",
                 "MN DHS Bulletin 24-68-05","Y"],
                ["EV00000003","WPAR","03012024","07012024","",0,
                 "MN wage parity supplement for licensed child care workers; pending legislative approval",
                 "MN HF 4249 (2024 session)","Y"],
                ["EV00000004","FEDR","08012023","10012023","",0,
                 "Federal CCDBG reauthorization expands income eligibility ceiling to 85 percent SMI",
                 "P.L. 118-50","Y"],
                ["EV00000005","PROG","01012024","09012024","",0,
                 "MN early childhood apprenticeship pathway launched under MN DOL-DEED agreement",
                 "MN DOL MOU 2024-01","Y"],
                ["EV00000006","RULE","04012024","01012025","R000008",2,
                 "MN Statutes §119B eligibility rules updated to align with federal 85 pct SMI ceiling",
                 "MN Session Law 2024 Ch. 80 Art. 2","Y"]])

    # --- 14. Manifest --------------------------------------------------------

    all_files = sorted(f.name for f in out_dir.glob("*.txt"))
    file_entries = []
    for fname in all_files:
        path = out_dir / fname
        digest = sha256_file(path)
        # Count data rows (lines minus header)
        lines = path.read_text(encoding="utf-8").splitlines()
        data_rows = sum(1 for ln in lines if ln.strip() and not ln.startswith(
            lines[0].split("|")[0]))
        file_entries.append({
            "file_name":    fname,
            "record_count": data_rows,
            "sha256":       digest,
        })

    manifest = {
        "delivery_id":        DELIVERY_ID,
        "layout_version":     LAYOUT_VERSION,
        "extract_date":       "2024-12-01",
        "period_start":       PERIOD_START,
        "period_end":         PERIOD_END,
        "generator_version":  GENERATOR_VERSION,
        "generator_seed":     seed,
        "profile_version":    PROFILE_VERSION,
        "synthetic_flag":     "Y",
        "files":              file_entries,
    }
    (out_dir / "SYN_DELIVERY_MANIFEST.json").write_text(
        json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    # Summary
    total_rows = sum(e["record_count"] for e in file_entries)
    print(f"Generated {len(all_files)} files, {total_rows:,} total data rows")
    print(f"Output: {out_dir}")


# ---------------------------------------------------------------------------

def main() -> None:
    ap = argparse.ArgumentParser(description="Fathom synthetic fixture generator")
    ap.add_argument("--seed", type=int, default=42)
    ap.add_argument("--out",  default=str(
        pathlib.Path(__file__).parent.parent / "syn-state" / "delivery-01"))
    ap.add_argument("--n-providers", type=int, default=300)
    args = ap.parse_args()
    generate(args.seed, pathlib.Path(args.out), args.n_providers)


if __name__ == "__main__":
    main()
