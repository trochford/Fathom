# Fathom Demonstrator Data Schemas: Synthetic Extract and Core Target

> **Snapshot.** Exported 2026-12-15 from the live doc https://claude.ai/artifact/GaZah8o39quPXA6zF5BWvA (doc revision 11).

Dec 8, 2026 · @Tim Rochford

## Summary

The demonstrator's data has two schemas. The **synthetic extract** is what the generator writes: the eight dataset groups SD-1 to SD-8, in the synthetic state's own layout, with state-style field names, code lists and quirks, as an agency would deliver them. The **core target** is the state-neutral set of standard tables the engines read. Only the data adapter, driven by a versioned crosswalk, moves data from one to the other.

Keeping them separate is what makes the swap to real data cheap. Because synthetic data arrives in the state's layout, the adapter and crosswalk that will handle real extracts run throughout the demonstrator, and the real-data step changes only the input files (NF-4, DR-8).

1. The generator writes the extract files and a delivery manifest. Planted settings and planted faults are sealed with the test owner.
2. The adapter checks the delivery's fingerprints, stores it as a source record, maps it through the approved crosswalk and runs quality checks.
3. The adapter links the datasets, replaces state identifiers with pseudonymous keys and drops direct identifiers.
4. The adapter writes the core tables plus an adapter manifest. The engines read core tables only.

Four rules hold in both schemas:

- **Synthetic marking (DR-7).** Every extract record and every core row carries a synthetic flag that no step can drop.
- **Nothing reveals the plant (DR-10, DR-12).** World identity, planted weights and the fault list exist only in the sealed answer key, never as a field.
- **Missing is never filled.** A field the state does not collect becomes a measurement gap record (H-3), not an imputed column.
- **Choices stay visible.** Where a mapping is a choice, the core row keeps the state's original code beside the core code, so the alternative definition can be rerun (A-2).

## Conventions

The extract imitates a state system's habits, including its inconsistencies; the core removes them.

| Topic | Synthetic extract | Core target |
| --- | --- | --- |
| Names | Upper-case abbreviations, as in state systems (`LIC_NBR`, `FAC_TYPE_CD`) | Lower-case full words (`provider_key`, `setting_type`) |
| Files and tables | Pipe-delimited text, one header row, UTF-8; one file per table; file names start `SYN_` | Typed columnar tables (Parquet, or SQL tables in the host) |
| Dates | Mixed, as delivered: `MMDDYYYY` in licensing and workforce, `YYYY-MM-DD` in subsidy, `YYYYMM` for report months, `YYYYQn` for quarters | ISO 8601 dates; `month` as the first day of the month; `year_quarter` as `YYYY-Qn` |
| Money | Decimal text; some wage fields hold annual pay entered by mistake (a planted fault) | `decimal(10,2)`, nominal US dollars; hourly wages only |
| Identifiers | State-issued numbers (license, registry, case) plus synthetic direct identifiers (names, dates of birth, Social Security numbers) | Pseudonymous surrogate keys (`*_key`, 16-character hash) minted at linking; no direct identifiers |
| Codes | State code lists, defined in a synthetic data dictionary | Core code lists (below); each coded column with a state origin keeps it as `src_*` |
| Provenance | One source record per delivery | Provenance class per column in the column register; row lineage through `source_record_id` |
| Synthetic marking | `SYN_FLAG` = `Y` as the last field of every record | `synthetic_flag` on every row; the adapter sets it to false only when `SYN_FLAG` is absent |

Direct identifiers in the extract are synthetic but realistic, so the adapter's identifier-dropping is exercised. Synthetic Social Security numbers use area numbers 900–999, which are never issued, so any that appear past linking act as a canary.

**Core code lists.** Each list is versioned in `ref_code`. Boundaries that differ between states, such as age bands, are declared *stipulated* in `ref_age_band`.

| Code list | Values |
| --- | --- |
| `age_band` | `infant`, `toddler`, `preschool`, `school_age` (month boundaries in `ref_age_band`; default 0–11, 12–35, 36–59, 60+) |
| `setting_type` | `center`, `group_home`, `family_home`, `exempt_center`, `exempt_home`, `in_child_home` |
| `regulatory_status` | `licensed`, `exempt_registered`, `unregulated` |
| `role` | `director`, `lead_teacher`, `assistant_teacher`, `aide`, `family_provider`, `substitute` |
| `sector` | `child_care`, `elder_care`, `disability_care`, `public_prek`, `k12`, `other`, `none_in_state` |
| `provenance_class` | `stipulated`, `measured`, `measured_as_rule`, `elicited`, `estimated`, `assumed`, `imported` |

## Synthetic extract schema

The extract is 27 files in eight groups, one group per SD dataset, plus a delivery manifest. The layout is a generic composite of common state conventions until the state to emulate is chosen; that state's data dictionary then replaces it field for field. Types use the state's own terms: `char(n)`, `num`, `dec`, `date`.

### Delivery manifest

`SYN_DELIVERY_MANIFEST.json`, one per delivery.

| Field | Type | Meaning |
| --- | --- | --- |
| `delivery_id` | char(12) | Opaque identifier; carries no world label |
| `layout_version` | char(8) | Version of the state layout and data dictionary |
| `extract_date` | date | Date the extract was cut |
| `period_start`, `period_end` | date | Reference period; at least ten years (DR-1) |
| `generator_version`, `profile_version` | char(16) | Generator build and state profile used |
| `files[]` | list | Per file: `file_name`, `record_count`, `sha256` |
| `synthetic_flag` | char(1) | Always `Y` |

The seed, the world (A or B), the planted weights and the planted faults are not in the manifest. They sit in the test owner's sealed key.

### SD-1 Licensing register

**`SYN_LIC_PROVIDER`**: one row per license.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `LIC_NBR` | char(8) | License number; a new number is issued on change of ownership |
| `PRV_NAME`, `OWNER_NM`, `ADDR_LINE1` | char(60) | Direct identifiers (synthetic) |
| `FAC_TYPE_CD` | char(3) | `CCC` center, `GCH` group home, `FCH` family home, `EXC` exempt center, `EXH` exempt home |
| `LIC_STATUS_CD` | char(1) | `A` active, `P` provisional, `S` suspended, `C` closed, `R` revoked |
| `ORIG_LIC_DT`, `LIC_EFF_DT`, `LIC_EXP_DT`, `CLOSE_DT` | date | License dates |
| `CLOSE_RSN_CD` | char(3) | `VOL` voluntary, `ENF` enforcement, `OWN` ownership change, `UNK` |
| `COUNTY_FIPS`, `SVC_REGION_CD`, `ZIP5` | char | Location |
| `TOT_LIC_CAP` | num | Total licensed capacity |
| `HRS_OPEN`, `HRS_CLOSE`, `DAYS_OPEN` | char | Operating hours; days as `MTWRFSU` |
| `EVE_WKND_IND` | char(1) | Offers evening or weekend care |
| `CCDF_ACCEPT_IND` | char(1) | Accepts subsidy |
| `QRIS_LVL` | num | Quality rating, 1–5 |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_LIC_CAPACITY`**: one row per license, age group and effective date.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `LIC_NBR` | char(8) | License |
| `AGE_GRP_CD` | char(3) | `INF` 6 weeks–17 months, `TOD` 18–35 months, `PRE` 3 years to kindergarten, `SCH` school age. The state's infant band deliberately differs from the core's |
| `LIC_CAP_NBR` | num | Licensed slots for the age group |
| `CAP_EFF_DT` | date | Effective date |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_LIC_MONITOR`**: one row per monitoring visit. This file carries the staffed-versus-licensed gap (DR-2).

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `LIC_NBR`, `VISIT_DT` | char, date | Visit |
| `VISIT_TYPE_CD` | char(3) | `ANN` annual, `CMP` complaint, `REN` renewal, `FUP` follow-up |
| `ENRL_TOT` | num | Children enrolled |
| `OPER_CAP_RPT` | num | Operating capacity reported by the provider |
| `RMS_CLOSED_CNT` | num | Classrooms closed |
| `RMS_CLOSED_RSN_CD` | char(3) | `STF` staffing, `FAC` facility, `ENR` low enrollment |
| `WAITLIST_CNT` | num | Children on the provider's waitlist |
| `STAFF_ONSITE_CNT` | num | Staff present at the visit |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_LIC_APPLICATION`**: one row per licensing application. This file carries licensing throughput (S8).

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `APP_NBR` | char(10) | Application |
| `LIC_NBR` | char(8) | Existing license, if any |
| `APP_TYPE_CD` | char(3) | `NEW`, `CAP` capacity increase, `REN` renewal |
| `RECV_DT`, `COMPLETE_DT`, `INSPECT_DT`, `DECISION_DT` | date | Processing stages |
| `DECISION_CD` | char(3) | `APR`, `DEN`, `WDR` withdrawn, `PND` pending |
| `REQ_CAP` | num | Slots requested |
| `SYN_FLAG` | char(1) | `Y` |

### SD-2 Workforce register and wage records

Real registries rarely record where a leaver goes next. The next employer's sector is derived in the core from unemployment insurance (UI) wage records, so the extract delivers those as a separate file, as a state would.

**`SYN_WFR_PERSON`**: one row per registered worker.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `REG_ID` | char(9) | Registry identifier |
| `LAST_NM`, `FIRST_NM`, `DOB`, `SSN` | char | Direct identifiers (synthetic) |
| `HIGHEST_ED_CD` | char(2) | `HS`, `SC` some college, `AA`, `BA`, `MA` |
| `CAREER_LVL_CD` | num | State career lattice level, 1–10 |
| `REG_DT` | date | Registration date |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_WFR_EMPLOYMENT`**: one row per job held at a licensed provider.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `REG_ID`, `LIC_NBR` | char | Worker and provider |
| `POSITION_CD` | char(4) | `DIR`, `LT` lead teacher, `AT` assistant, `AIDE`, `FCCP` family provider, `SUB` |
| `PRIM_AGE_GRP_CD` | char(3) | Main age group taught; state codes as in SD-1 |
| `HIRE_DT`, `SEP_DT` | date | Start and end |
| `SEP_RSN_CD` | char(3) | `VOL`, `INV`, `CLS` program closed, `UNK` |
| `HRLY_WAGE` | dec | Hourly wage; some rows hold annual pay (planted fault) |
| `WKLY_HRS` | num | Usual weekly hours |
| `HLTH_BEN_IND` | char(1) | `Y`, `N`, `U` |
| `LAST_VERIFIED_DT` | date | Last time the record was confirmed |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_WFR_CREDENTIAL`**: one row per credential held.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `REG_ID` | char(9) | Worker |
| `CRED_CD` | char(6) | `CDA`, `ITC` infant-toddler credential, `AAECE`, `BAECE`, `PKCERT` pre-K teaching certificate |
| `AWARD_DT`, `EXP_DT` | date | Award and expiry |
| `ISSUER_CD` | char(4) | Issuing body |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_UI_WAGE`**: one row per person, quarter and employer, for registered workers only.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `SSN` | char(9) | Link to `SYN_WFR_PERSON` |
| `YR_QTR` | char(6) | `YYYYQn` |
| `EMPLOYER_UI_NBR` | char(10) | Employer account |
| `EMPLOYER_NAICS6` | char(6) | Industry, e.g. 624410 child day care, 623110 nursing care, 623210 intellectual and developmental disability residences, 624120 services for the elderly and persons with disabilities, 611110 elementary and secondary schools |
| `EMPLOYER_OWN_CD` | char(1) | `1` private, `3` local government |
| `QTR_WAGES` | dec | Earnings in the quarter |
| `SYN_FLAG` | char(1) | `Y` |

### SD-3 Subsidy administrative records

The layout follows the monthly case-level structure states already report federally (ACF-801), split into family and child records as most state systems hold them.

**`SYN_SUB_FAMILY_MONTH`**: one row per case and report month.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `RPT_MO` | char(6) | `YYYYMM` |
| `CASE_NBR` | char(10) | Case |
| `HOH_LAST_NM`, `HOH_FIRST_NM`, `HOH_DOB`, `HOH_SSN` | char | Direct identifiers (synthetic) |
| `FAM_SIZE` | num | Family size |
| `MO_INCOME` | dec | Countable monthly income |
| `REASON_CARE_CD` | char(4) | `EMP` employment, `TRN` training or education, `BOTH`, `PROT` protective services, `OTH` |
| `TANF_IND` | char(1) | Receives cash assistance |
| `COPAY_AMT` | dec | Monthly family copayment |
| `HOME_ZIP5`, `COUNTY_FIPS` | char | Location |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_SUB_CHILD_MONTH`**: one row per child, provider and report month.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `RPT_MO`, `CASE_NBR`, `CHILD_SEQ` | char | Child within case |
| `CHILD_NM`, `CHILD_DOB` | char | Direct identifiers (synthetic) |
| `PRV_ID` | char(10) | Subsidy system's own provider number, not the license number |
| `SETTING_CD` | char(2) | `01` child's home, `02` family home, `03` group home, `04` center |
| `REG_STATUS_CD` | char(1) | `L` licensed, `E` exempt |
| `AUTH_START_DT`, `AUTH_END_DT` | date | Current authorization |
| `CARE_HRS_MO` | num | Hours of care in the month |
| `PAID_AMT_MO` | dec | Paid to the provider |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_SUB_PROVIDER`**: one row per subsidy provider number.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `PRV_ID` | char(10) | Subsidy provider number |
| `LIC_NBR` | char(8) | License number; blank for exempt providers and some stale records |
| `RATE_TIER_CD` | char(2) | Payment tier |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_SUB_APPLICATION`**: one row per application.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `APP_ID` | char(10) | Application |
| `CASE_NBR` | char(10) | Case opened, if any |
| `APP_DT`, `DECISION_DT` | date | Applied and decided |
| `DECISION_CD` | char(4) | `APR`; `DINC` over income, `DACT` no qualifying activity, `DDOC` incomplete; `WDR` withdrawn |
| `WAITLIST_IND` | char(1) | Placed on a waitlist |
| `CHILD_CNT` | num | Children on the application |
| `SYN_FLAG` | char(1) | `Y` |

### SD-4 Household file

A household survey, delivered with its design variables. Every item is a respondent's answer, so the whole file is *elicited*. It is never linked to administrative records.

**`SYN_HH_SURVEY`**: one row per responding household.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `HH_ID` | char(10) | Survey household identifier |
| `SURVEY_YR` | num | Survey year |
| `STRATUM`, `PSU` | char | Sample design |
| `HH_WT` | dec | Final household weight |
| `SVC_REGION_CD`, `COUNTY_FIPS` | char | Location |
| `HH_INC_CAT` | char(2) | Income band |
| `FPL_PCT` | num | Income as % of the federal poverty level |
| `N_ADULTS` | num | Adults in the household |
| `P1_WORK_HRS`, `P2_WORK_HRS` | num | Usual weekly work hours, first and second parent |
| `P1_SCHED_CD`, `P2_SCHED_CD` | char(2) | `SD` standard weekday daytime, `NS` evenings, nights or weekends, `IR` irregular or rotating, `NW` not working |
| `COMMUTE_MIN` | num | Usual one-way commute |
| `HEARD_PROG_IND` | char(1) | Has heard of the subsidy program |
| `BELIEVES_ELIG_CD` | char(2) | Thinks the family qualifies: `Y`, `N`, `DK` |
| `EVER_APPLIED_IND` | char(1) | Has ever applied |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_HH_CHILD`**: one row per child under 13 in a responding household.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `HH_ID`, `CHILD_NBR` | char | Child within household |
| `AGE_MO` | num | Age in months |
| `CUR_CARE_CD` | char(3) | Main current arrangement: `PAR` parent, `RLU` relative unpaid, `RLP` relative paid, `HBN` home-based non-relative, `CTR` center, `PK` public pre-K, `HS` Head Start, `NON` |
| `CUR_CARE_HRS` | num | Weekly hours in that arrangement |
| `CUR_SUB_IND` | char(1) | Arrangement is subsidized |
| `PREF_CARE_CD` | char(3) | Preferred arrangement; same codes |
| `FREE_CTR_USE_CD` | char(2) | Would use a free center slot within 15 minutes: `Y`, `N`, `DK` (DR-6) |
| `CARE_ENDED_12M_IND` | char(1) | An arrangement ended in the past 12 months |
| `CARE_END_RSN_CD` | char(3) | `HRS` hours did not fit, `CST` cost, `LOC` location, `QUA` quality or trust, `PCL` provider closed, `OTH` |
| `OFFER_REFUSED_IND` | char(1) | Turned down an offered slot in the past 12 months |
| `REFUSE_RSN_CD` | char(3) | Same codes as `CARE_END_RSN_CD` |
| `SYN_FLAG` | char(1) | `Y` |

### SD-5 Training pipeline

**`SYN_TRN_PROGRAM`**: one row per program and year.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `PROG_CD`, `PROG_YR` | char, num | Program and year |
| `PROG_NM` | char(60) | Name |
| `CRED_CD` | char(6) | Credential it leads to; SD-2 codes |
| `NOMINAL_MO` | num | Nominal months to complete |
| `SEATS_YR` | num | Enrollment capacity in the year |
| `APPRENTICE_IND`, `FUNDED_IND` | char(1) | Apprenticeship route; publicly funded |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_TRN_ENROLLMENT`**: one row per enrollment.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `ENRL_ID` | char(10) | Enrollment |
| `REG_ID` | char(9) | Workforce registry ID; blank for students not yet working |
| `STUDENT_NM`, `DOB` | char | Direct identifiers (synthetic) |
| `PROG_CD` | char(6) | Program |
| `ENRL_DT`, `EXIT_DT` | date | Start and exit |
| `EXIT_CD` | char(3) | `CMP` completed, `WDR` withdrew, `ACT` still enrolled, `TRF` transferred |
| `CRED_AWARDED_CD` | char(6) | Credential awarded, if any |
| `SPONSOR_LIC_NBR` | char(8) | Sponsoring employer for apprentices |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_CRED_ELIGIBILITY`**: one row per credential and role it qualifies the holder for. This is the published eligibility rule; how often holders act on it is planted and hidden (DR-12).

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `CRED_CD` | char(6) | Credential |
| `SECTOR_CD` | char(3) | `CC` child care, `PK` public pre-K, `K12`, `EC` elder care, `DC` disability care |
| `ROLE_CD` | char(4) | Role the credential qualifies for in that sector |
| `EFF_DT`, `END_DT` | date | Period the rule applies |
| `RULE_ID` | char(10) | Rule in SD-7 |
| `SYN_FLAG` | char(1) | `Y` |

### SD-6 Connected sectors

Aggregate series only; no person-level records.

**`SYN_SEC_LABOR_QTR`**: one row per area, quarter, industry and ownership, in the style of the Quarterly Census of Employment and Wages.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `YR_QTR`, `AREA_CD` | char | Quarter; state or service region |
| `NAICS6`, `OWN_CD` | char | Industry and ownership, as in `SYN_UI_WAGE` |
| `EMPL_AVG`, `HIRES`, `SEPS` | num | Average employment, hires, separations |
| `AVG_WKLY_WAGE` | dec | Average weekly wage |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_OCC_WAGE_YR`**: one row per area, year and occupation, in the style of Occupational Employment and Wage Statistics.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `SURVEY_YR`, `AREA_CD` | num, char | Year and area |
| `SOC_CD` | char(7) | e.g. 39-9011 childcare workers, 25-2011 preschool teachers, 25-2012 kindergarten teachers, 31-1122 personal care aides |
| `EMPL`, `MED_HRLY`, `P25_HRLY`, `P75_HRLY` | num, dec | Employment and hourly wage percentiles |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_SEC_PAY_SCHEDULE`**: one row per year, sector, role and credential.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `PAY_YR`, `SECTOR_CD`, `ROLE_CD`, `CRED_CD` | char | Cell of the schedule |
| `ANNUAL_SALARY` | dec | Scheduled salary |
| `CONTRACT_DAYS` | num | Paid working days per year |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_JOB_ATTRIBUTE`**: one row per sector, role, attribute and period. These are the non-wage attributes of DR-11; their values barely change across the ten years.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `SECTOR_CD`, `ROLE_CD` | char | Job |
| `ATTR_CD` | char(4) | `DHRS` typical daily hours, `CALM` months worked per year, `AGES` age group served, `CRED` credential required, `PHYS` physical demand (1–3) |
| `ATTR_VAL` | char(20) | Value |
| `EFF_DT`, `END_DT` | date | Period |
| `SRC_DOC` | char(60) | Job description or contract it came from |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_POSTINGS_QTR`**: one row per area, quarter and sector; online job postings bought from a vendor, so *imported*.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `YR_QTR`, `AREA_CD`, `SECTOR_CD` | char | Cell |
| `POSTINGS`, `MED_DAYS_OPEN` | num | Postings and median days open |
| `SYN_FLAG` | char(1) | `Y` |

### SD-7 Rules and instruments

Rule text is held as dated documents; the numbers in it are also given as tables, so each value traces to its text (B-3).

**`SYN_RULE_DOC`**: one row per rule version.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `RULE_ID`, `VERSION_NBR` | char, num | Rule and version |
| `CITATION` | char(40) | e.g. synthetic administrative code section |
| `RULE_TYPE_CD` | char(4) | `RATO` ratios and group size, `RATE` subsidy rates, `ELIG` eligibility, `CRED` credential eligibility, `WSUP` wage supplement |
| `ISSUING_BODY_CD` | char(4) | Regulator, subsidy agency, legislature, education department |
| `EFF_DT`, `END_DT` | date | In force |
| `TEXT_FILE` | char(80) | Path to the rule text in the delivery |
| `SYN_FLAG` | char(1) | `Y` |

**`SYN_RULE_RATIO`**: `RULE_ID`, `VERSION_NBR`, `FAC_TYPE_CD`, `AGE_GRP_CD`, `STAFF_CNT`, `CHILD_CNT`, `MAX_GROUP`, `SYN_FLAG`. Infants carry the tightest ratio (DR-4).

**`SYN_RULE_RATE`**: `RULE_ID`, `VERSION_NBR`, `FAC_TYPE_CD`, `AGE_GRP_CD`, `SVC_REGION_CD`, `QRIS_LVL`, `RATE_UNIT_CD` (`WK`, `DAY`, `HR`), `RATE_AMT`, `SYN_FLAG`.

**`SYN_RULE_ELIG`**: `RULE_ID`, `VERSION_NBR`, `FAM_SIZE`, `INCOME_LIMIT_MO`, `PCT_SMI` (share of state median income), `SYN_FLAG`.

### SD-8 Change-event feed

**`SYN_CHG_EVENT`**: one row per event.

| Field | Type | Meaning and codes |
| --- | --- | --- |
| `EVENT_ID` | char(10) | Event |
| `EVENT_TYPE_CD` | char(4) | `RAMD` rule amendment, `RATE` rate change, `WPAR` wage parity, `PROG` new program, `FEDR` federal requirement, `LAYO` extract layout change |
| `ANNOUNCE_DT`, `EFF_DT` | date | Announced and effective |
| `RULE_ID`, `NEW_VERSION_NBR` | char, num | Rule version it creates, if any |
| `SUMMARY` | char(200) | One-line description |
| `SRC_CITATION` | char(80) | Source |
| `SYN_FLAG` | char(1) | `Y` |

### Planted faults

The generator also plants faults a real extract would have, listed only in the sealed key: duplicate providers after an ownership change, annual pay in `HRLY_WAGE`, mistyped dates of birth that break a link, exempt providers with no license number, a code outside the dictionary, and a month missing from one region's subsidy file. The adapter passes acceptance only if its quality report catches them.

## Core target schema

The core target is 40 tables in nine groups, the same for every state. Data tables hold what the records say; derived tables apply a named, versioned rule; metadata tables say where everything came from. Every data and derived row also carries `source_record_id` (string) and `synthetic_flag` (bool), not repeated below. Keys in **bold** form each table's primary key.

Types: `string`, `int`, `decimal` (10,2), `date`, `bool`, `enum(list)` from the core code lists, `array`.

### Reference

| Table | Grain | Columns |
| --- | --- | --- |
| `ref_code` | Code list × code × version | **`code_list`**, **`code`**, **`version`**, `label`, `valid_from`, `valid_to` |
| `ref_age_band` | Age band × version | **`age_band`**, **`version`**, `min_months` int, `max_months` int, `provenance_class` (always `stipulated`), `definition_id` |
| `ref_region` | Region | **`region_key`**, `src_region_cd`, `name`, `county_fips` array |

### Providers and capacity

**`provider`**: one row per provider, after duplicates from ownership changes are merged.

| Column | Type | Notes |
| --- | --- | --- |
| **`provider_key`** | string | Pseudonymous; one key across licensing and subsidy systems |
| `setting_type` | enum(setting\_type) |  |
| `regulatory_status` | enum(regulatory\_status) |  |
| `region_key`, `county_fips` | string |  |
| `accepts_subsidy` | bool |  |
| `nonstandard_hours` | bool | Evening or weekend care offered |
| `quality_level` | int | 1–5; null if unrated |
| `src_fac_type_cd` | string | State code, kept for alternative definitions |

**`provider_license_spell`**: one row per continuous license period.

| Column | Type | Notes |
| --- | --- | --- |
| **`provider_key`**, **`spell_start`** | string, date |  |
| `spell_end` | date | Null while open |
| `status` | enum(active, provisional, suspended, closed, revoked) |  |
| `close_reason` | enum(voluntary, enforcement, ownership\_change, unknown) |  |

**`capacity_licensed`**: one row per provider, age band and validity period.

| Column | Type | Notes |
| --- | --- | --- |
| **`provider_key`**, **`age_band`**, **`valid_from`** | string, enum, date |  |
| `valid_to` | date |  |
| `licensed_slots` | decimal | Decimal because a state band split across core bands may be apportioned |
| `src_age_grp_cd` | string | State band the slots came from |
| `apportion_rule` | string | Null if mapped one to one; else the `definition_choice` applied |

**`capacity_observed`**: one row per provider and observation date. Holds what the staffed-capacity definitions are computed from (A-2).

| Column | Type | Notes |
| --- | --- | --- |
| **`provider_key`**, **`observed_date`** | string, date |  |
| `observation_type` | enum(annual, complaint, renewal, follow\_up) |  |
| `enrolled` | int |  |
| `operating_capacity_reported` | int | Provider's own figure |
| `rooms_closed` | int |  |
| `rooms_closed_reason` | enum(staffing, facility, low\_enrollment) |  |
| `waitlist` | int |  |
| `staff_on_site` | int |  |

**`licensing_application`**: one row per application.

| Column | Type | Notes |
| --- | --- | --- |
| **`application_key`** | string |  |
| `provider_key` | string | Null for a new provider not yet licensed |
| `application_type` | enum(new, capacity\_increase, renewal) |  |
| `received_date`, `complete_date`, `inspection_date`, `decision_date` | date |  |
| `decision` | enum(approved, denied, withdrawn, pending) |  |
| `requested_slots` | int |  |

### Workforce

| Table | Grain | Columns |
| --- | --- | --- |
| `person` | Worker | **`person_key`**, `highest_education` enum(hs, some\_college, aa, ba, ma), `career_level` int, `registered_date` |
| `employment_spell` | Job held at a provider | **`spell_key`**, `person_key`, `provider_key`, `role` enum(role), `age_band_primary`, `start_date`, `end_date`, `separation_reason` enum(voluntary, involuntary, program\_closed, unknown), `hourly_wage` decimal, `wage_converted` bool (annual pay divided by stated hours), `weekly_hours` int, `health_benefit` bool, `last_verified_date` |
| `credential_award` | Credential held | **`person_key`**, **`credential`**, **`award_date`**, `expiry_date`, `issuer` |
| `person_quarter_earnings` | Person × quarter × employer | **`person_key`**, **`year_quarter`**, **`employer_key`**, `sector` enum(sector), `src_naics6`, `src_ownership`, `earnings` decimal |

**`worker_transition`** (derived): one row per exit from child care. This is where the next employer's sector lives, and the source of the K-6 trigger indicator.

| Column | Type | Notes |
| --- | --- | --- |
| **`person_key`**, **`exit_spell_key`** | string |  |
| `exit_quarter` | string |  |
| `from_role`, `from_age_band` | enum |  |
| `credentials_held` | array | Credentials held at exit |
| `next_sector` | enum(sector) | First sector with earnings within the window |
| `quarters_to_next` | int |  |
| `window_quarters` | int | Window used; a `definition_choice` |
| `rule_version` | string | Derivation rule |

### Families and subsidy

| Table | Grain | Columns |
| --- | --- | --- |
| `family` | Subsidy case | **`family_key`**, `region_key`, `county_fips` |
| `subsidy_family_month` | Family × month | **`family_key`**, **`month`**, `family_size` int, `monthly_income` decimal, `pct_smi` decimal, `reason_for_care` enum(employment, training, both, protective, other), `tanf` bool, `copay` decimal |
| `subsidy_child_month` | Child × provider × month | **`child_key`**, **`month`**, **`provider_key`**, `family_key`, `age_months` int, `age_band`, `setting_type`, `regulatory_status`, `authorized_from`, `authorized_to`, `care_hours` int, `paid_amount` decimal, `src_setting_cd` |
| `subsidy_application` | Application | **`application_key`**, `family_key` (null if no case opened), `applied_date`, `decision_date`, `decision` enum(approved, over\_income, no\_activity, incomplete, withdrawn), `waitlisted` bool, `children` int |

**`subsidy_arrangement`** (derived): one row per continuous period a child spends with one provider. Carries durability (DR-6).

| Column | Type | Notes |
| --- | --- | --- |
| **`arrangement_key`** | string |  |
| `child_key`, `provider_key` | string |  |
| `start_month`, `end_month` | date | `end_month` null while running |
| `duration_months` | int |  |
| `gap_months_allowed` | int | Months without payment before an arrangement counts as ended; a `definition_choice` |
| `next_provider_key` | string | Null if the child left subsidy |
| `rule_version` | string |  |

### Household survey

Survey tables keep their own keys and are never joined to administrative records. Analyses weight by `weight` and use `stratum` and `psu` for variance. Every column is *elicited*.

| Table | Grain | Columns |
| --- | --- | --- |
| `hh_survey` | Responding household | **`hh_key`**, `survey_year`, `stratum`, `psu`, `weight` decimal, `region_key`, `income_band`, `pct_fpl` int, `adults` int, `p1_hours`, `p2_hours` int, `p1_schedule`, `p2_schedule` enum(standard, nonstandard, irregular, not\_working), `commute_minutes` int, `aware_of_program` bool, `believes_eligible` enum(yes, no, dont\_know), `ever_applied` bool |
| `hh_child` | Child in household | **`hh_key`**, **`child_seq`**, `age_months`, `age_band`, `current_care` enum(parent, relative\_unpaid, relative\_paid, home\_nonrelative, center, public\_prek, head\_start, none), `current_care_hours` int, `subsidized` bool, `preferred_care` (same list), `would_use_free_center` enum(yes, no, dont\_know), `care_ended_12m` bool, `care_end_reason` enum(hours, cost, location, quality\_trust, provider\_closed, other), `offer_refused_12m` bool, `refusal_reason` (same list) |

### Training pipeline

| Table | Grain | Columns |
| --- | --- | --- |
| `training_program` | Program × year | **`program_key`**, **`year`**, `credential`, `nominal_months` int, `seats` int, `apprenticeship` bool, `funded` bool |
| `training_enrollment` | Enrollment | **`enrollment_key`**, `person_key` (null until the student appears in the registry), `program_key`, `enrolled_date`, `exit_date`, `exit_status` enum(completed, withdrew, active, transferred), `credential_awarded`, `sponsor_provider_key` |
| `credential_eligibility` | Credential × sector × role × period | **`credential`**, **`sector`**, **`role`**, **`valid_from`**, `valid_to`, `rule_key`. K-1 reads choice-set changes from here |

### Connected sectors

| Table | Grain | Columns |
| --- | --- | --- |
| `sector_labor_quarter` | Area × quarter × sector | **`area_key`**, **`year_quarter`**, **`sector`**, `employment` int, `hires` int, `separations` int, `avg_weekly_wage` decimal, `src_naics6` array |
| `occupation_wage_year` | Area × year × occupation | **`area_key`**, **`year`**, **`soc_code`**, `employment` int, `median_hourly`, `p25_hourly`, `p75_hourly` decimal |
| `sector_pay_schedule` | Year × sector × role × credential | **`year`**, **`sector`**, **`role`**, **`credential`**, `annual_salary` decimal, `contract_days` int, `hourly_equivalent` decimal (annual salary ÷ contract days ÷ a stated daily hours value) |
| `job_attribute` | Sector × role × attribute × period | **`sector`**, **`role`**, **`attribute`** enum(daily\_hours, months\_per\_year, ages\_served, credential\_required, physical\_demand), **`valid_from`**, `valid_to`, `value` string, `source_document` |
| `job_postings_quarter` | Area × quarter × sector | **`area_key`**, **`year_quarter`**, **`sector`**, `postings` int, `median_days_open` int. Provenance *imported* |

`job_attribute` is long rather than wide, so a new attribute needs no schema change. K-2 measures each attribute's historical variation from it; an attribute that barely varied is flagged as an unidentified weight, never given one.

### Rules and events

Every value in these tables is *measured as rule*: it records what the text says, not that the rule binds (B-3).

| Table | Grain | Columns |
| --- | --- | --- |
| `rule` | Rule × version | **`rule_key`**, **`version`**, `citation`, `rule_type` enum(ratio, rate, eligibility, credential, wage\_supplement), `issuing_body`, `effective_from`, `effective_to`, `text_ref` (stored text, fingerprinted) |
| `rule_ratio` | Rule version × setting × age band | **`rule_key`**, **`version`**, **`setting_type`**, **`age_band`**, `staff` int, `children` int, `max_group` int, `src_age_grp_cd` |
| `rule_rate` | Rule version × setting × age band × region × quality level | **`rule_key`**, **`version`**, **`setting_type`**, **`age_band`**, **`region_key`**, **`quality_level`**, `rate_unit` enum(week, day, hour), `rate` decimal |
| `rule_eligibility` | Rule version × family size | **`rule_key`**, **`version`**, **`family_size`**, `income_limit_month` decimal, `pct_smi` decimal |
| `change_event` | Event | **`event_key`**, `event_type` enum(rule\_amendment, rate\_change, wage\_parity, new\_program, federal\_requirement, layout\_change), `announced_date`, `effective_date`, `rule_key`, `new_version`, `summary`, `source`. The ledger subscribes claims to these (G-2) |

### Metadata

These tables travel with the data and make every core figure traceable to its delivery in three steps (B-2).

| Table | Grain | Columns |
| --- | --- | --- |
| `source_record` | Delivered file | **`source_record_id`**, `source` (dataset and system), `version`, `extract_date`, `delivery_id`, `file_sha256`, `transformation` (adapter run that read it), `synthetic_flag`, `provenance_class` |
| `adapter_manifest` | Adapter run | **`adapter_run_id`**, `delivery_id`, `source_record_ids` array, `adapter_version`, `crosswalk_version`, `core_schema_version`, `quality_report_ref`, `link_report_ref`, `table_fingerprints` array, `synthetic_flag`, `run_at` |
| `column_register` | Core column × schema version | **`table_name`**, **`column_name`**, **`core_schema_version`**, `type`, `unit`, `code_list`, `provenance_class`, `definition_id`, `src_fields` array |
| `definition_choice` | Mapping choice | **`choice_id`**, `description`, `adopted_option`, `alternatives` array, `provenance_class` (always `stipulated`), `affects` array, `ratified_by`, `ratified_date` |
| `measurement_gap` | Concept not collected | **`gap_id`**, `concept`, `expected_table`, `expected_column`, `reason`, `raised_by_run`. Feeds research opportunities (H-3) |
| `link_report` | Dataset pair × adapter run | **`adapter_run_id`**, **`left_dataset`**, **`right_dataset`**, `method` enum(exact\_id, deterministic, probabilistic), `match_rate` decimal, `uncertain_count` int, `threshold` decimal, `passed` bool |
| `quality_issue` | Check × adapter run | **`adapter_run_id`**, **`check_id`**, `table_name`, `severity` enum(info, warn, halt), `row_count` int, `action` enum(kept, corrected, excluded, gap\_recorded) |

## Mapping from extract to core

Most fields map one to one through code-list lookups. The work concentrates in provider matching across systems, the age-band split, deriving sectors from industry codes, and the derived tables.

| Core table | Extract source | Main transformation |
| --- | --- | --- |
| `provider`, `provider_license_spell` | `SYN_LIC_PROVIDER`, `SYN_SUB_PROVIDER` | Merge license numbers reissued on ownership change; match subsidy provider numbers to licenses, by `LIC_NBR` where present and by name and address otherwise; mint `provider_key`; drop names and addresses |
| `capacity_licensed` | `SYN_LIC_CAPACITY` | State age groups to core bands (choice 1) |
| `capacity_observed`, `licensing_application` | `SYN_LIC_MONITOR`, `SYN_LIC_APPLICATION` | Codes and dates only |
| `person`, `employment_spell`, `credential_award` | `SYN_WFR_*` | Mint `person_key`; drop names, dates of birth and Social Security numbers; convert annual pay entered as hourly (choice 7) |
| `person_quarter_earnings` | `SYN_UI_WAGE` | Link on Social Security number before it is dropped; industry and ownership to `sector` (choices 3 and 4) |
| `worker_transition` | Derived from the three tables above | Next sector within a window (choice 5) |
| `family`, `subsidy_*_month`, `subsidy_application` | `SYN_SUB_*` | Mint `family_key` and `child_key`; `SETTING_CD` plus `REG_STATUS_CD` to `setting_type` (choice 2) |
| `subsidy_arrangement` | Derived from `subsidy_child_month` | Consecutive months with one provider (choice 6) |
| `hh_survey`, `hh_child` | `SYN_HH_*` | Codes only; no linkage |
| `training_*`, `credential_eligibility` | `SYN_TRN_*`, `SYN_CRED_ELIGIBILITY` | Link enrollments to registry by `REG_ID`, or by name and date of birth |
| Connected-sector tables | `SYN_SEC_*`, `SYN_OCC_WAGE_YR`, `SYN_JOB_ATTRIBUTE`, `SYN_POSTINGS_QTR` | Industry to sector; area codes to `area_key` |
| Rules and events | `SYN_RULE_*`, `SYN_CHG_EVENT` | Rule text stored and fingerprinted; state age groups to core bands |

### Definition choices the crosswalk must record

Each choice is a `definition_choice` row, *stipulated* and ratified by the state's data analysts. Where a choice changes a verdict, the sweep runs every alternative (A-2, A-4).

| # | Choice | Adopted by default | Alternative |
| --- | --- | --- | --- |
| 1 | State infant band (to 17 months) against core infant band (to 11 months) | Apportion slots by the age mix of enrolled subsidy children | Count the whole state band as infant, which raises the staff floor |
| 2 | License-exempt home care | Its own setting type, `exempt_home` | Counted as family home care |
| 3 | NAICS 624120 covers both elder and disability services | Split by the state's own program flags where present, else counted as elder care | Counted as disability care, or as a combined sector |
| 4 | UI wage records show the employer, not the job, so public pre-K and K-12 share NAICS 611110 | One combined `k12` sector, with a measurement gap recorded for pre-K | Count as `public_prek` any school-district job held by someone with a pre-K-eligible credential |
| 5 | Window for a leaver's next sector | 2 quarters | 1 or 4 quarters |
| 6 | When a subsidy arrangement has ended | After 1 month with no payment | After 2 months |
| 7 | Wage entries far above any plausible hourly rate | Divide by usual weekly hours × 52 and flag `wage_converted` | Exclude the row |
| 8 | Staffed capacity | Licensed slots minus slots in rooms closed for staffing | Provider-reported operating capacity; or staff on site × ratio |

Choice 4 matters most for S12. The K-6 trigger counts leavers whose next employer is public pre-K, and UI wage records cannot say that directly. The synthetic layout reproduces this limit on purpose, so the demonstrator shows how it is handled rather than assuming it away.

## Open points for the data analysts' sign-off (DR-8)

- [ ] **Which state's layout to emulate.** The extract above is a generic composite. Once the state is chosen, its data dictionaries replace the field names and code lists; the core target does not change.
- [ ] **Subsidy codes.** Check `SETTING_CD`, `REASON_CARE_CD` and the monthly grain against the current ACF-801 technical bulletin and the chosen state's own case system.
- [ ] **UI wage linkage.** Confirm that the state's workforce registry can be linked to UI wage records, on what identifier, and with what lag. If it cannot, `worker_transition` becomes a measurement gap and the K-6 indicator needs another source.
- [ ] **Public pre-K in wage records (choice 4).** Ask whether any state source separates pre-K from K-12 employment, such as an education department staffing file.
- [ ] **Household file.** Confirm which survey a state would actually hold with eligibility belief, schedule and refusal items. If none exists, SD-4 stands for a commissioned survey and is labelled as such.
- [ ] **Credential eligibility and DR-12.** DR-12 hides "the credential's effect on eligibility", while K-1 needs the eligibility rule in SD-5. This schema publishes the rule and hides only how often holders act on it. Confirm that reading with the test owner.
- [ ] **Storage format.** Parquet files or tables in the host's database. The schema is the same either way; JSON Schema files for the core are generated from the core library, as planned for the release bundle.
