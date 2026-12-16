# adapter/: instructions for coding agents

The adapter turns a delivery in a state's own layout (the extract) into the state-neutral core tables the engines read. It is the only component that touches the extract, and the only one that sees direct identifiers, which it drops. Source: `docs/spec/data-schemas-v1.md`; contracts C3, C6, C7 and C0a in `docs/spec/component-contracts-v1.md`.

*Draft, 2026-12-15. Read the root `CLAUDE.md` first.*

## The one rule that matters most

**A mapping that is a choice becomes a `definition_choice` record, never a silent default.** If two reasonable people could map a field differently, the mapping is a choice. Record it as *stipulated*, with the adopted option and the alternatives, keep the state's original code beside the core code (`src_*` columns), and leave it unratified until a named data analyst signs it off (`ratified_by`, `ratified_date`). The sweep reruns every alternative wherever a choice changes a verdict (A-2, A-4).

You may draft a choice and its alternatives. You may not ratify one.

## What a run does

1. **Check the delivery.** Verify each file's SHA-256 against the delivery manifest and that `layout_version` is one the crosswalk supports. Store the delivery read-only as a source record. Never modify it (C3, C6).
2. **Map it** through the approved crosswalk version in `crosswalks/<state layout>/`, and run the quality checks.
3. **Link the datasets,** then replace state identifiers with pseudonymous keys (`*_key`, a keyed hash; the host holds the secret) and drop every direct identifier.
4. **Validate each core table through the `fathom-core` API** against `schemas/core-tables/` at the declared `core_schema_version` (C0a). Write a table only after the API accepts it. On any refusal, stop.
5. **Write the core tables and the adapter manifest,** plus `quality_issue`, `link_report`, `definition_choice` and `measurement_gap` records.

A run that fails at any step discards its partial tables and writes nothing (C6). A halt-severity quality issue or a link rate below its threshold is a failure.

## Rules that hold in every table

- **Synthetic marking (DR-7).** Every core row carries `synthetic_flag`. Set it from `SYN_FLAG`; no step may drop it. It is false only when `SYN_FLAG` is absent.
- **Nothing reveals the plant (DR-10, DR-12).** No field, file name, ordering or log line may carry a world label, a planted weight or a fault list. Never write code that tries to infer them.
- **Missing is never filled.** A concept the state does not collect becomes a `measurement_gap` record (H-3), not an imputed column.
- **Choices stay visible.** Every coded column with a state origin keeps the state's code in `src_*`.
- **Provenance per column.** Every core column has a provenance class in `column_register`: `stipulated`, `measured`, `measured_as_rule`, `elicited`, `estimated`, `assumed` or `imported`. The household survey (SD-4) is *elicited* throughout; job postings are *imported*; rule tables are *measured as rule*.
- **The household survey is never linked** to administrative records. It keeps its own keys and design variables.
- **Hourly wages only, in nominal dollars,** as `decimal(10,2)`. ISO 8601 dates.

## Identifiers

- Link on a direct identifier (for example SSN, to attach UI wage records) **before** dropping it. After linking, no direct identifier survives into any core table, log or report.
- Synthetic SSNs use area numbers 900–999, which are never issued. Any that appears after linking is a canary: fail the run (`data-guard` checks this in CI).
- Pseudonymous keys must stay stable across deliveries for the same person, provider or family (C7).
- Never print record contents in errors, logs or test output. Name the file, record number and field.

## The eight definition choices already recorded

Each is a `definition_choice` row with its default and alternatives (Data Schemas, "Definition choices the crosswalk must record"). Don't change a default; propose an alternative instead.

| # | Choice | Default |
| --- | --- | --- |
| 1 | State infant band (to 17 months) against core infant band (to 11 months) | Apportion slots by the age mix of enrolled subsidy children |
| 2 | License-exempt home care | Its own setting type, `exempt_home` |
| 3 | NAICS 624120 covers elder and disability services | Split by state program flags where present, else elder care |
| 4 | Public pre-K and K-12 share NAICS 611110 | One combined `k12` sector, with a measurement gap recorded for pre-K |
| 5 | Window for a leaver's next sector | 2 quarters |
| 6 | When a subsidy arrangement has ended | After 1 month with no payment |
| 7 | Wage entries far above a plausible hourly rate | Divide by usual weekly hours × 52 and flag `wage_converted` |
| 8 | Staffed capacity | Licensed slots minus slots in rooms closed for staffing |

Choice 4 matters most for scenario S12: the K-6 trigger counts leavers whose next employer is public pre-K, which UI wage records cannot show directly. Handle the limit as specified; don't assume it away.

## Faults the adapter must catch

Real extracts have faults, and so do the synthetic ones. The fault types are published; where they are and how many is sealed. The quality report must catch every one:

- duplicate providers after an ownership change (a new license number for the same provider);
- annual pay entered in `HRLY_WAGE`;
- mistyped dates of birth that break a link;
- exempt providers with no license number;
- a code outside the data dictionary;
- a month missing from one region's subsidy file.

Each finding is a `quality_issue` row with a severity (`info`, `warn`, `halt`) and an action (`kept`, `corrected`, `excluded`, `gap_recorded`). The `adapter` CI workflow runs every practice delivery in `fixtures/` and fails if any published fault goes uncaught.

## Crosswalks

- One folder per state layout under `crosswalks/`. The current layout is a generic composite until the state to emulate is chosen; that state's data dictionary then replaces field names and code lists, and the core target does not change.
- A crosswalk change is versioned (`crosswalk_version`) and recorded in the adapter manifest. A new state layout needs a researcher's data analyst as reviewer (DR-8; CODEOWNERS on `adapter/crosswalks/`).
- A layout change in a delivery is a `LAYO` change event and needs a new adapter version (C6).

## Checks before you report a task done

```sh
uv run ruff check
uv run pyright            # strict mode
uv run pytest             # including Hypothesis property tests
```

Property tests worth having: `synthetic_flag` survives every transformation; no direct identifier reaches any output; keys are stable across two deliveries of the same entities; a table the adapter writes is one the API accepts.

## Boundaries

- **No rules here.** The adapter never builds a labelled value, claim or verdict, and never imports a copy of the core's rules. Generated Python record types are read-only (C0).
- **No access to `fathom-sealed`,** and no code that reads seeds, world labels or fault lists from anywhere. Practice deliveries in `fixtures/` are the only generator output you may use.
- **No new dependencies** without an issue and approval. `uv.lock` is committed.
