# 0001. Scala 3 for the core

**Status:** Accepted, 2026-12-15

## Context

SDF §14 states Fathom's procedural commitments as Scala 3 types: opaque types with private constructors, closed `given` instances, no conversion between `Feasible.Actual` and `Feasible.Perceived`, no `point` on `Posterior`. BS §5.4 argues that types are the audit mechanism that makes delegation to coding agents safe. Translating the specification into Python would turn those compile-time guarantees into runtime checks and lint rules, because Python cannot control how values are constructed.

The demonstrator's first scope is mostly typed bookkeeping (manifest, accounting identities, sweeps, ledger, verdict classes), not numerical estimation, so Python's statistical libraries are barely needed in the core.

## Decision

- **Core** (manifest, ledger, claim records, engines, verdict logic, sweep runner, API): Scala 3, current LTS, pinned. `core/types` is SDF §14 compiled.
- **Data adapter and crosswalk:** Python 3.12. State data analysts work in Python and must be able to validate mappings (DR-8).
- **Estimation,** once in scope: Python with Stan (CmdStan). Its output is untrusted input to the core.
- **Views:** TypeScript. They read from the ledger and hold no guarantees of their own.

## Consequences

- Each row of SDF §14.3 becomes a `typeCheckErrors` test in `core/types-negative`.
- Coding agents tend to write Scala 2. Controls: compiler flags (`-source:future -deprecation -feature -Werror`), `tools/banlist`, scalafmt with Scala 3 rewrites, negative tests, and review of new construction routes (`core/CLAUDE.md`).
- Fewer developers know Scala, and partners' analysts won't read the core. Partners work through the open schemas (NF-3), not the code.
- Revisit if the team that will maintain the core works only in Python, or if estimation becomes most of the work before the ledger and sweep are stable.

## Sources

"Technical questions" chat (2026-12-15); Repository Specification, Summary and "Components and toolchains"; SDF §14; BS §5.4.
