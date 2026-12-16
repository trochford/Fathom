# Architecture decision records

One file per decision, numbered in order. A decision record is required for any change to `core/types`, for a breaking schema change, and whenever a specification snapshot in `docs/spec/` is replaced (Repository Specification, "Changing the specification").

Format: **Status** (proposed, accepted, superseded by NNNN) · **Context** · **Decision** · **Consequences** · **Sources**. Never edit an accepted record's decision; write a new record that supersedes it.

| # | Decision | Status |
| --- | --- | --- |
| [0001](0001-scala-3-core.md) | Scala 3 for the core; Python for the adapter and estimation; TypeScript for the views | Accepted |
| [0002](0002-python-reaches-core-through-api.md) | Python components reach the core through the `fathom-core` API, never in process | Accepted |
| [0003](0003-two-repositories-sealed-material.md) | Two repositories; generator settings and answer keys only in `fathom-sealed` | Accepted |
| [0004](0004-containers-and-offline-bundles.md) | Deliver to hosts as signed containers with an offline bundle | Accepted |
| [0005](0005-delivery-form-web-views-and-notebooks.md) | Web views for decision makers and notebooks for analysts, over one engine and ledger | Accepted |
| [0006](0006-spec-snapshots-in-repo.md) | Commit read-only snapshots of the pinned specifications under `docs/spec/` | Accepted |
| [0007](0007-cbs-a1-adopted-in-part.md) | CBS Amendment A1: scope and reach fields adopted; county and cross-border data deferred | Accepted |
| [0008](0008-function-naming.md) | Contract names in snake_case, Scala names in camelCase | Accepted |

Not yet decided (no record until they are): core table storage (Parquet files or the host's database), the state to emulate, the target size, indicative study costs, which framings to seed in S11.
