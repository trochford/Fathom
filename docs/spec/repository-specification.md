# Fathom Repository Specification

> **Snapshot.** Exported 2026-12-15 from the live doc https://claude.ai/artifact/Ry398CkeYE9sYB7fzUGULV (doc revision 38). The flow diagram is in `figures/repositories-and-flows.png`.

Dec 15, 2026 · @Tim Rochford

## Summary

Fathom's code is split between two GitHub repositories. The main repository, `fathom`, holds everything that is built and shipped. A second, private repository, `fathom-sealed`, holds the synthetic data generator and the two-world test's sealed answer key, and only the test owner can open it.

The layout follows the technical decisions taken for Fathom so far:

- **Scala 3 core.** The core is the type-level specification of SDF §14, compiled and enforced.
- **Python** for the data adapter and, later, for statistical estimation.
- **TypeScript** for the views.
- **Containers** as the way Fathom is delivered to a host institution.

Three rules shape everything below:

- **The type core is governed.** Changes to `core/types` need the architect's approval. Each expression that §14.3 rejects is a test that must keep failing to compile.
- **No real data, ever.** The repositories hold code, schemas and small synthetic samples only.
- **Every run traces back to exact code.** Released images are signed, and their digests are recorded next to the manifest and data versions (NF-1).

Requirement IDs refer to *Fathom Demonstrator Requirements – Child Care v1* and *Fathom Demonstrator Data Schemas v1*.

## Repositories and visibility

Two repositories, because GitHub sets permissions per repository: there is no way to hide one folder of a repository from people who can read the rest. DR-10 and DR-12 require the build team never to see which world a delivery comes from, the planted weights or the planted faults. That material therefore cannot live in the main repository.

| Repository | Holds | Who can read | Who can write |
| --- | --- | --- | --- |
| `fathom` | Type core, engines, adapter, views, schemas, deployment files, architecture decisions | Build team, coding agents; partners on invitation | Build team, through pull requests only |
| `fathom-sealed` | Generator for the synthetic extracts SD-1 to SD-8, state profiles, seeds, which world each delivery comes from, planted weights, planted fault list, sealed deliveries, acceptance workflows | Test owner only | Test owner only |
| `fathom-schemas` (public, read-only) | The open schemas from `fathom/schemas`, published at each release (NF-3) | Anyone | Release workflow only |

**Why one main repository rather than several.** A single pull request can change a type, the engine that uses it, the schema and the view together. A single CI run then checks that all four still agree, and one version number covers them all.

**How the two sides meet.** For acceptance, `fathom-sealed` pulls the released images by digest and runs them against sealed deliveries; it reports back only pass or fail and the criteria that failed. For day-to-day development, the test owner publishes *practice deliveries*: the seeds and fault lists for these are published too, so the build team can use them in tests and fixtures.

![Code flows one way; the sealed key never reaches the build team (repositories, registry and host · what flows between them)](figures/repositories-and-flows.png)

Only images cross from `fathom` to the registry and the host. Only pass or fail results and practice deliveries come back from `fathom-sealed`.

## Directory layout

The main repository is organized by component. Within `core/`, each sbt module matches a component in the demonstrator's engine scope.

```
fathom/
├── core/                     Scala 3, sbt multi-module build
│   ├── types/                SDF §14 specification, compiled (governed)
│   ├── types-negative/       §14.3 rejected expressions as typeCheckErrors tests (governed)
│   ├── manifest/             binding manifest parsing and validation
│   ├── ledger/               Evidence Status Ledger, dependency graph, append-only audit (NF-5)
│   ├── engine-collective/    CBS: accounting identities, capacity, binding-mechanism typing
│   ├── engine-individual/    SDF constraint channel: choice-set deltas, bounded rates
│   ├── interface/            declared variables crossing between the engines
│   ├── sweep/                plans x accounts x scenarios x definitions x weight ranges
│   ├── warnings/             the five warning types and trigger cards
│   ├── framing/              framing register (FR-L)
│   └── api/                  HTTP API the views read from
├── adapter/                  Python: delivery checks, crosswalk, linking, quality report
│   ├── crosswalks/           versioned crosswalks, one folder per state layout
│   └── tests/
├── estimation/               Python + Stan; deferred, README only for now
├── views/                    TypeScript web app: the four views
├── schemas/                  open schemas (NF-3)
│   ├── manifest/             generated from Scala types
│   ├── ledger/               generated from Scala types
│   ├── core-tables/          the 40 core tables, matching column_register
│   └── extract/              synthetic extract layout and delivery manifest
├── fixtures/                 practice deliveries and small samples; SYN_FLAG = Y throughout
├── deploy/
│   ├── images/               one Dockerfile per image
│   ├── compose/              compose.yaml for a single-host install
│   └── offline/              bundle script and install runbook for disconnected hosts
├── docs/
│   ├── adr/                  architecture decision records
│   ├── spec/                 pinned specification snapshots and version index
│   └── runbooks/
├── tools/                    banlist, construction-route check, SSN canary, traceability report
├── .github/                  workflows, CODEOWNERS, issue and PR templates
├── CLAUDE.md                 instructions for coding agents (one more per component)
├── .scalafmt.conf
└── renovate.json
```

The specifications themselves (SDF, BS, CBS, JWC, RFA and the demonstrator requirements) are maintained in the Fathom project, and each pinned version is committed under `docs/spec/` as a read-only snapshot, so coding agents work from the same text the code implements. Snapshots carry their true revision numbers (SDF rev 3, BS rev 3, JWC rev 3), whatever the project file is named. `docs/spec/` also holds a version index listing each snapshot's revision, date and status (normative, partly adopted or background), so that a change to a specification shows up as a change in the repository.

Four documents that these specifications cite are left out on purpose: the Regime Map specification, the Cross-System Scope and Core and Rings change sets, and the Strategic Summary. The demonstrator does not need them, and the parts it uses are already in the SDF and BS revision 3 text and the strategic white paper. The root `CLAUDE.md` says so, so agents do not go looking for them.

## Components and toolchains

Each component has one build tool, one way of locking dependency versions and one type checker. CI runs exactly the same commands a developer runs locally.

| Component | Language | Build, versions and tests | Lint and type checks |
| --- | --- | --- | --- |
| `core/` | Scala 3, the current LTS release, pinned | sbt; munit; ScalaCheck for algebraic laws and invariants | Compiler flags and banlist (Governed code); scalafmt |
| `adapter/` | Python 3.12 | uv with a committed lockfile; pytest; Hypothesis | ruff; pyright in strict mode |
| `estimation/` | Python and Stan, via CmdStan | uv; Stan models compiled when the image is built | ruff; pyright in strict mode |
| `views/` | TypeScript | pnpm with a lockfile; Vitest; Playwright | eslint; `tsc --strict`; axe accessibility checks (NF-7) |
| `schemas/` | JSON Schema; YAML table definitions | Generated or checked in CI | Drift and compatibility checks |
| `deploy/` | Dockerfiles; Compose | Docker Buildx | hadolint |

**Where each schema is defined.** The manifest and ledger schemas are generated from the Scala types and committed. CI fails if what is committed no longer matches the types. The core table definitions in `schemas/core-tables/` are the single source for both sides: the adapter checks what it writes against them, and the core checks what it reads against them. That way the Python side and the Scala side cannot drift apart without a failing check.

**Inside `fathom-sealed`.** The generator is Python, using the same toolchain as `adapter/`. Its acceptance workflows use the published images and never build from source, so what gets tested is exactly what ships.

## Governed code: the type core

`core/types` is SDF §14 as working Scala 3 code, and every other module depends on it. The specification has never been compiled, so the first task in the repository is to compile it as it stands.

**Compiler flags,** applied to every module in `core/`:

```scala
scalacOptions ++= Seq("-source:future", "-deprecation", "-feature", "-Werror")
```

**Banlist.** `tools/banlist` runs over `core/` after every edit an agent makes, and again in CI. Each error message names the Scala 3 replacement to use.

| Banned in `core/` | Use instead |
| --- | --- |
| `extends AnyVal` | `opaque type` with a constructor private to the package |
| `implicit` in any form | `given` and `using`; conversions need the architect's approval |
| `scala.language.implicitConversions` | No implicit conversions between governed types |
| `package object` | Top-level definitions |
| `scala.reflect.macros`, `shapeless` | Scala 3 `inline` and `Mirror` |
| `_2.13` artifacts, `for3Use2_13` | The library's Scala 3 build, or ask first |

**Negative tests.** `core/types-negative` holds one test per row of the §14.3 "rejected expressions" table, named after that row. Each test asserts that the expression fails to compile, using `typeCheckErrors`. If an expression starts compiling, a guarantee has been lost, and the build fails, whatever change caused it.

**Construction routes.** `tools/construction-routes` reads the compiled core and lists every public constructor, `apply` method and factory for each type in `core/types`. That list is committed. A change to it fails CI until the architect approves it, so a new way to build a `Feasible.Actual`, a `MotiveWeights` or a warranted claim can't be added without notice.

**Boundaries with Python.** Data from the adapter enters the core only after it passes the core table schemas. The adapter runs that check by calling the API in `fathom-core` before it writes each table, so the check applies the core's own rules, and the core checks the tables again when it reads them. Output from estimation is treated as untrusted input. In particular, the core builds a `HierarchicalFit` only after it has checked the recovery report itself.

**Notebooks.** A Python or R notebook cannot load the Scala core into its own process. Notebooks reach the core through the `fathom` command-line tool or the API in `fathom-core`, never through a copy of its rules. They read results through Python types generated from the published JSON Schema files. Those types are read-only: a labelled value, a claim or a verdict is built only inside the core (Component Contracts, C0).

## AI coding agents

Coding agents may write any code in `fathom` except the governed paths. Repository settings enforce that limit; it does not depend on the agent following instructions.

**Instructions.** `CLAUDE.md` at the root covers the three rules in the Summary, the commands for each component and the requirement IDs. Each component has its own `CLAUDE.md` as well:

- `core/CLAUDE.md` maps Scala 2 forms to their Scala 3 replacements and names §14 as the house style.
- `adapter/CLAUDE.md` says that a mapping that is a choice becomes a `definition_choice` record, never a silent default.

**Hooks.** After each file edit, the agent's session compiles the module it touched and runs the banlist. The agent cannot report a task as done while either one fails.

**Limits.**

- **Paths agents cannot merge.** CODEOWNERS requires a person's approval for `core/types`, `core/types-negative`, `schemas/`, `.github/` and `deploy/`.
- **No new dependencies.** An agent that needs a library opens an issue instead.
- **No access to `fathom-sealed`.** Agent tokens are scoped to `fathom` alone.
- **Agents propose stipulations; people decide them.** This covers crosswalk definition choices, binding-mechanism typing and candidate vocabularies. An agent drafts the alternatives, and a named person ratifies one, recorded in `ratified_by` (BS §5.3, CBS §3).
- **Labelling and review.** Pull requests opened by an agent carry the label `agent-authored`, and are reviewed by someone who did not direct that agent's session.

## Branches, reviews and ownership

Every change reaches `main` through a reviewed pull request, and CODEOWNERS decides who must approve it.

**Branch rules for `main`.** A GitHub ruleset enforces all of the following:

- a pull request is required, with at least one approval
- the required checks must pass
- commits must be signed
- no force pushes and no deletion
- history stays linear (squash merge)

Work branches are short-lived and named `<type>/<issue>-<slug>`, for example `feat/142-sweep-weights`.

**Owners.** The team names below are placeholders until the roles are filled.

| Path | Required approver |
| --- | --- |
| `core/types/`, `core/types-negative/` | `fathom-architects` |
| `schemas/` | `fathom-architects` and `fathom-data` |
| `adapter/crosswalks/` | `fathom-data`, plus a researcher's data analyst for a new state layout (DR-8) |
| `.github/`, `deploy/` | `fathom-maintainers` |
| `docs/adr/` | `fathom-architects` |
| Everything else | Any member of `fathom-build` |

**Changing the specification.** A pull request that changes `core/types` must include a decision record in `docs/adr/`. The record names the specification section that changed and lists the modules affected. It also updates `docs/spec/` if a project specification has a new version. In this process the architect authorizes the change and the agent carries it out across the code.

## Continuous integration

GitHub Actions runs eight workflows. The first six block a merge when they fail. Acceptance runs outside `fathom`, in `fathom-sealed`, and blocks a release rather than a merge.

| Workflow | Runs on | Checks | Blocks |
| --- | --- | --- | --- |
| `core` | Pull requests touching `core/` or `schemas/` | Compile with the governed flags; unit and property tests; negative tests; scalafmt; banlist; construction routes | Merge |
| `adapter` | Pull requests touching `adapter/` or `schemas/` | ruff; pyright strict; pytest; crosswalk validation; a full run on each practice delivery, which must catch every published fault | Merge |
| `views` | Pull requests touching `views/` | `tsc --strict`; eslint; Vitest; Playwright with axe | Merge |
| `schemas` | Every pull request | Regenerate from the Scala types and fail on any difference; compatibility with the last release | Merge |
| `data-guard` | Every pull request | Secret scanning; SSN canary; size and file-type limits on data files | Merge |
| `traceability` | Every pull request and `main` | Matrix linking requirement IDs to tests, posted as a comment | Merge, for a Must requirement left without a test |
| `images` | `main` and version tags | Build images; SBOM; vulnerability scan; signing; build provenance | Release |
| `acceptance` (in `fathom-sealed`) | Release candidates | Pull images by digest; run S10 and adapter acceptance on sealed deliveries; report pass or fail only | Release |

Third-party actions are pinned by commit SHA, not by tag. Renovate opens the update pull requests for sbt, Python, npm, Docker and Actions, and those go through the same checks as any other change.

## Releases, containers and offline bundles

A release is a signed set of container images, plus files that let a host institution install them without network access (NF-6).

**Images.**

| Image | Contents |
| --- | --- |
| `fathom-core` | JVM runtime and the core modules, including the API |
| `fathom-adapter` | Python runtime, the adapter and the crosswalks. No Java runtime: the adapter validates its tables through the `fathom-core` API, so `fathom-core` must be running whenever an adapter job runs |
| `fathom-views` | The built web app and a small static web server |
| `fathom-estimation` | Python, CmdStan and the compiled Stan models; added once estimation is in scope |

Every image meets the same rules:

- base image pinned by digest
- runs as a non-root user, on a read-only filesystem
- needs no outbound network at run time
- data and secrets mounted at run time, never built into the image
- ships with an SBOM, a vulnerability scan report, a signature and a build provenance attestation
- pushed to a private registry

**Release steps.**

1. Tag `vX.Y.Z` on `main`.
2. The `images` workflow builds a release candidate.
3. The test owner runs `acceptance` in `fathom-sealed` against that candidate.
4. If it passes, the release is published. If it fails, the version is not reused.

**Release assets.**

- `compose.yaml`, referring to every image by digest
- An offline bundle: the image tarballs, the compose file, the install runbook and checksums
- Fallback artifacts for hosts that do not allow containers: a single JAR file for the core, plus the adapter and its dependencies as wheel packages

**Rehearsal.** Each minor release is installed once from the offline bundle on a machine with no network. This shows NF-6 can be met before any host's security review begins.

## Versioning and provenance

To reproduce any output (NF-1), you need three things: the release tag, the image digests and the manifest and data versions. Every output records all three.

| Version | Set by | Recorded in |
| --- | --- | --- |
| Release, `vX.Y.Z` | Git tag | Image labels; footer of every view |
| Image digests | `images` workflow | `adapter_manifest.image_digests` (new field); ledger audit entries; every view, next to the manifest and data versions |
| `core_schema_version` | `schemas/core-tables/` | `column_register`; `adapter_manifest` |
| `crosswalk_version` | `adapter/crosswalks/` | `adapter_manifest` |
| `adapter_version` | `adapter/` package | `adapter_manifest` |
| Manifest schema | `schemas/manifest/` | Every binding manifest file |
| Ledger schema | `schemas/ledger/` | Every ledger export (NF-3) |

**Schema versions** follow semantic versioning. Removing a field, renaming one or changing its type is a major change. Adding an optional field is a minor change. The `schemas` workflow refuses a major change unless the pull request carries a decision record.

**To reproduce a run:** check out the release tag, pull the images by digest, then load the manifest version and data version shown on the view.

`image_digests` is not yet in *Data Schemas v1*. It is proposed for v2 (see Open decisions).

## Data and secrets

No real or identifiable data goes in either repository, in any branch or in the history. The demonstrator does not use real data (see its Non-goals), and when that changes, real data stays inside the host's environment.

- **Synthetic deliveries are not committed.** Only practice deliveries and small samples go in `fixtures/`. Each file stays under a set size limit, proposed at 1 MB. Every row carries `SYN_FLAG = Y` (DR-7).
- **SSN canary.** `data-guard` fails if any string shaped like a Social Security number has an area number outside 900–999. That range is never issued, so the Data Schemas use it for synthetic identifiers.
- **Data file guard.** Parquet, CSV and pipe-delimited files are refused outside `fixtures/`, both by a pre-commit hook and in CI.
- **Secret scanning** with push protection is on in both repositories. Images contain no secrets; the host supplies them when the containers run.
- **Sealed material.** It lives only in `fathom-sealed`. No build-team account and no agent token has access. The test owner reviews that repository's access log at each release.
- **History rewrites.** If real data or a secret is ever pushed, the history is rewritten and every copy of the repository re-cloned. The incident is recorded in `docs/runbooks/`. Revoking a leaked secret is not enough on its own.

## Traceability to requirements

The repository keeps the requirements document's traceability matrix up to date automatically. Every requirement leads to at least one test, and every test names the requirement it serves.

- **Issues** carry labels for requirement and scenario IDs, for example `req:NF-6` or `scenario:S10`.
- **Pull requests** use a template that asks which requirement IDs and scenarios the change serves.
- **Tests** are tagged with the same IDs: munit tags, pytest markers and Playwright tags.
- **The report.** `tools/traceability` builds a matrix of requirement, test and latest result. The `traceability` workflow posts it on each pull request. A Must requirement with no test blocks the merge.
- **Scenarios S1 to S12** each become an automated end-to-end test where they can be. S10, the two-world test, runs only in `fathom-sealed`, and the result reported back is pass or fail.

## Open decisions

- [ ] Organization and repository names, and whether `fathom` is private or public.
- [ ] Licenses for the code and for the published schemas (NF-3 suggests open schemas).
- [ ] Who holds the architect role and the test owner role, for CODEOWNERS and `fathom-sealed`.
- [ ] Whether the researchers' data analysts get read access to the generator in `fathom-sealed` to validate the data's realism (DR-8). They are not on the build team, so access would not breach DR-10.
- [ ] Web application or guided notebook. A notebook adds a JupyterLab image and changes `views/`.
- [ ] sbt or Mill for the Scala build. This specification assumes sbt.
- [ ] Registry: the GitHub Container Registry, or a registry the host provides.
- [ ] Add `image_digests` to `adapter_manifest` in *Data Schemas v2*.
- [ ] Who runs the demonstrator itself: the build team, or a first host.
