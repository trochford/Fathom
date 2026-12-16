# Fathom: instructions for coding agents

Fathom is auditable reasoning infrastructure for contested social questions. This repository builds the **child care demonstrator**: a working Fathom instance for one synthetic state that answers one legislative question, tests three or four plans against it, and keeps every figure traceable to its source.

*Draft, 2026-12-15. Commands below are placeholders until each component is scaffolded; update them then.*

## Three rules

1. **The type core is governed.** `core/types` is SDF §14 as working Scala 3. Changes to `core/types` or `core/types-negative` need the architect's approval and a decision record in `docs/adr/`. Each expression that §14.3 rejects is a test that must keep failing to compile.
2. **No real data, ever.** Code, schemas and small synthetic samples only. Every record carries a synthetic flag that no step may drop (DR-7).
3. **Every run traces back to exact code.** Outputs record the release tag, image digests, and the manifest and data versions (NF-1).

## Where the specifications are

Read `docs/spec/VERSIONS.md` first. It lists every specification snapshot, its revision and its status (normative, design, adopted in part, background), and the documents left out on purpose.

| Need | Read |
| --- | --- |
| What to build and how it is accepted | `docs/spec/demonstrator-requirements-v1.md` (FR-A to FR-L, NF-1 to NF-7, scenarios S1–S12) |
| Data layouts, the crosswalk and definition choices | `docs/spec/data-schemas-v1.md` |
| Repositories, toolchains, CI, releases | `docs/spec/repository-specification.md` |
| What each component promises the next | `docs/spec/component-contracts-v1.md` (C0, C0a, C1–C17) |
| Collective engine | `docs/spec/CBS-rev2.md`, plus the adopted parts of `CBS-A1-draft1.md` |
| Rival framings | `docs/spec/RFA-rev1.md` |
| Provenance classes, binding manifest, sourcing order | `docs/spec/BS-rev3.pdf` (search `BS-rev3.txt`) |
| Claim record, notation, tripwires | `docs/spec/JWC-rev3.pdf` §4, §5, §8, §14 |
| Decisions already made, and why | `docs/adr/` (start with its README) |
| What the views should look like | `docs/spec/view-mocks/` |
| The types the core encodes | `docs/spec/SDF-rev3.pdf` §14; seed listing `SDF-rev3-s14.2-listing.scala` |

Requirement IDs (A-1, K-4, DR-12, NF-6, S10…) refer to the demonstrator requirements and the data schemas. Cite them in commit messages, tests and pull requests. The `traceability` workflow fails a Must requirement that has no test.

## Components

| Path | Language | Build and test (placeholder) |
| --- | --- | --- |
| `core/` | Scala 3 (current LTS, pinned), sbt | `sbt compile test` |
| `adapter/` | Python 3.12, uv | `uv run pytest`; `uv run ruff check`; `uv run pyright` |
| `views/` | TypeScript, pnpm | `pnpm test`; `pnpm tsc --noEmit` |
| `schemas/` | JSON Schema and YAML | regenerated from the Scala types; CI fails on drift |
| `deploy/` | Dockerfiles, Compose | `docker buildx build` |

`core/CLAUDE.md` and `adapter/CLAUDE.md` add component rules (Scala 3 forms only, §14 as house style; definition choices recorded, never silent defaults).

## Boundaries

- **Only the core holds the rules.** A provenance label, a labelled value, a claim, a verdict or a ledger entry is built only inside the Scala core. Python and TypeScript read the generated record types; they never construct these.
- **Python reaches the core through the API** in `fathom-core` (contract C0a). Notebooks may also use the `fathom` command-line tool. Nothing loads the core into a Python process.
- **Adapters validate every core table through the API before writing it.** The core checks again on reading (C7).
- **Estimation output is untrusted input.** The core builds a `HierarchicalFit` only after checking the recovery report itself.

## What the demonstrator must never show

The acceptance run fails if any view, export or test fixture contains:

- a forecast of how many slots the state will have, or a probability that a plan succeeds (I-5);
- a probability without a warranted model;
- a recommendation of which plan to adopt, or a change to the questioner's goal (A-4, I-5);
- an input derived from AI-simulated parents, care workers or officials (B-5);
- an unlabelled input, or a figure without a path to its source in three steps (B-1, B-2);
- different labels, scope or timing for different audiences (I-4, L-10);
- a size for a second-order effect whose driving weight the records cannot identify (K-7).

## Limits on agents

- **Governed paths need a person's approval:** `core/types`, `core/types-negative`, `schemas/`, `.github/`, `deploy/` (CODEOWNERS).
- **No new public constructor, `apply` or factory in `core/types`** without the architect's approval. `tools/construction-routes` will fail CI.
- **No new dependencies.** Open an issue instead.
- **Agents propose stipulations; people decide them.** Crosswalk definition choices, binding-mechanism typing and candidate vocabularies are drafted with alternatives and ratified by a named person (`ratified_by`).
- **No access to `fathom-sealed`.** Never try to infer or reconstruct which world a delivery comes from, the planted weights or the planted faults (DR-10, DR-12). Use practice deliveries in `fixtures/`.
- **After each edit,** compile the module you touched and run `tools/banlist` on `core/`. Don't report a task as done while either fails.

## When a specification looks wrong

Don't resolve it in code. Note the conflict in the pull request, cite the section, and leave it for a person to settle in the project and a decision record.
