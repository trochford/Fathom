# 0003. Two repositories; sealed material only in fathom-sealed

**Status:** Accepted, 2026-12-15

## Context

DR-10 and DR-12 require that the build team never see which world (A or B) a delivery comes from, the planted weights, or the planted faults. Otherwise the two-world test (S10) and the planted second-order effect (S12) prove nothing. GitHub sets permissions per repository, so a folder cannot be hidden from people who can read the rest of a repository.

## Decision

- **`fathom`** holds everything built and shipped. The build team and coding agents can read it.
- **`fathom-sealed`** holds the synthetic generator, state profiles, seeds, world labels, planted weights, the planted fault list, sealed deliveries and the acceptance workflows. Only the test owner can open it.
- The generator reads every planted value from sealed settings. The delivery manifest carries no world label (C3).
- For acceptance, `fathom-sealed` pulls released images by digest and reports only pass or fail and the criteria that failed.
- For development, the test owner publishes practice deliveries, with their seeds and fault lists, into `fathom/fixtures/`.

## Consequences

- Agent tokens are scoped to `fathom` alone. Agents must never try to infer sealed values.
- The test owner must confirm DR-12 before handing over a delivery: no fit to the pre-event records can recover the planted weight.
- Open point for the test owner: the schema publishes the credential eligibility rule and hides only how often holders act on it. Confirm that reading of DR-12.

## Sources

Repository Specification, "Repositories and visibility"; Component Contracts C2 and C3; requirements DR-9 to DR-12; Data Schemas, "Open points".
