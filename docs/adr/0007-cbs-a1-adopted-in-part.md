# 0007. CBS Amendment A1 adopted in part

**Status:** Accepted, 2026-12-15

## Context

CBS Amendment A1 (draft 1) replaces the single arena boundary with a scope declared for each binding. Rules, administrative capacity and worker pools bind in different jurisdictions (federal Head Start funding, county-run subsidy processing, commuting zones that cross state lines). Adding scope fields to the governed type core later would need a decision record, the architect's approval and a major schema version, while the extra data is the expensive part.

## Decision

- **Adopted now:** every binding names its own scope or the question scope, with its source's coverage recorded separately; every claim carries a reach no wider than the scope of the bindings it depends on. These are enforced by `load_manifest` and `Claim.new` (Component Contracts C0).
- **In the first build,** every binding names the state as its scope.
- **Deferred:** county administration data and a cross-border commuting zone (the *Should* changes to SD-2, SD-3 and SD-6).
- Tribal programs are recorded as a measurement gap.
- The rest of A1 remains draft.

## Consequences

- Requirements A-1 and K-4 do not yet reflect A1. Update them in the project.

## Sources

`docs/spec/CBS-A1-draft1.md`; Component Contracts C0.
