# core/: instructions for coding agents

The core is the only place Fathom's rules live. A provenance label, a labelled value, a claim, a verdict or a ledger entry can be built only here (contract C0). Everything in this file serves that one sentence.

*Draft, 2026-12-15. Read the root `CLAUDE.md` first.*

## House style: SDF §14

`core/types` is SDF §14 compiled. The seed is `docs/spec/SDF-rev3-s14.2-listing.scala`; the PDF (`docs/spec/SDF-rev3.pdf`, pp. 56–65) is authoritative. Write new code the way §14 is written:

- quantities that cannot be built the wrong way (opaque types, private constructors, closed `given` instances);
- dependencies that run one way only (`using` clauses name the slower state a transition may read);
- claims that cannot be silently upgraded (one sealed type per warrant category, none a subtype of another).

A working example is followed more reliably than a rule. When unsure how to write something, find the nearest pattern in `core/types` and copy its shape.

The §14.2 listing has never been compiled. The PDF itself loses two spaces of indentation at the page break before `stepS3`, which ends `object Transitions` early under Scala 3 indentation syntax. Expect faults like this on the first compile. Fix layout faults; anything that changes a type, a constructor's visibility or a `given` is a governed change (below).

## Governed paths

| Path | Rule |
| --- | --- |
| `core/types/` | A person approves every change (CODEOWNERS: `fathom-architects`), with a decision record in `docs/adr/` naming the §14 section that changed |
| `core/types-negative/` | One test per row of the §14.3 "rejected expressions" table, named after the row. Each asserts with `typeCheckErrors` that the expression fails to compile. Never delete, skip or weaken one. If one starts compiling, a guarantee has been lost: stop and report which change did it |
| Construction routes | `tools/construction-routes` lists every public constructor, `apply` and factory in `core/types`. Adding one fails CI until the architect approves it |

## Never write these in core

Each line is a guarantee §14 enforces. If the compiler stops you, the type is working; change your code, not the type.

- A `point` accessor on `Posterior`, or any way to read a single value out of an estimate (§10.3).
- A conversion in either direction between `Feasible.Actual` and `Feasible.Perceived` (§6.2).
- A `MotiveWeights` built without a `Normalization`, or any accessor that returns a weight's level rather than a rate of substitution (§5.5).
- A `reviseWeights` function, or anything that writes S1 weights from a self-model (§7.8, §9.1).
- An exclusion without an explicit `IrreversibleStep` witness (§10.2).
- A `Claim` whose warrant is widened (an exclusion read as exact knowledge) (§10.1).
- `Value[U]` and `InvTemp[U]` mixed across reward units (§2.2).
- An individual estimate read from a `HierarchicalFit` whose recovery report did not pass (§8.3).
- A `Model` built from a value rather than from evidence (§7.3).

## Scala 3 only

Most Scala you have seen is Scala 2, and the Scala 3 compiler still accepts much of it. Use the right-hand column.

| Scala 2 form | Write instead |
| --- | --- |
| `case class X(v: Double) extends AnyVal` | `opaque type X = Double` with a constructor private to the package |
| `implicit val` / `implicit object` (an instance) | `given` |
| `implicit` parameter list | `using` clause |
| `implicitly[T]` | `summon[T]` |
| `implicit class` | `extension` methods |
| `implicit def` conversion | Nothing. Conversions between governed types are banned; any other `Conversion` needs the architect's approval |
| `package object` | Top-level definitions |
| `sealed trait` plus `case object`s for a closed set of values | `enum` |
| `import x._` / `import x.{a => b}` | `import x.*` / `import x.a as b` |
| `P[_]` as a type wildcard | `P[?]` |
| `({ type L[A] = F[A, B] })#L` | `[A] =>> F[A, B]` |
| `def f() { … }` (procedure syntax) | `def f(): Unit = …` |
| Scala 2 macros, `scala.reflect.macros`, shapeless | `inline`, `scala.compiletime`, `scala.deriving.Mirror` |
| A `_2.13` artifact, `for3Use2_13` | The library's Scala 3 build. If none exists, open an issue |

Braces versus indentation and import syntax are fixed by `scalafmt` (`runner.dialect = scala3`, `rewrite.scala3.convertToNewSyntax = true`). Don't spend effort on them by hand.

## Checks that must pass before you report a task done

Run after every edit to `core/`; a hook does this for you, and CI repeats it.

```sh
sbt compile test          # scalacOptions: -source:future -deprecation -feature -Werror
tools/banlist core/       # the banned forms above; each error names the Scala 3 replacement
sbt scalafmtCheckAll
```

CI also runs `core/types-negative`, `tools/construction-routes` and the schema drift check (`schemas/manifest/` and `schemas/ledger/` are regenerated from the types and must match what is committed).

## Modules

| Module | Builds | Claim categories it may produce (requirements, Engine scope) |
| --- | --- | --- |
| `types/` | SDF §14, governed | — |
| `manifest/` | Binding manifest parsing and validation (`load_manifest`) | — |
| `ledger/` | Evidence Status Ledger, dependency graph, append-only hash-chained audit (NF-5) | — |
| `engine-collective/` | CBS: accounting identities first, capacity inventory, binding-mechanism typing, light veto map, authority inventory | Accounting-excluded; capacity-bounded; mechanism-excluded |
| `engine-individual/` | SDF constraint channel only: eligibility belief, schedule fit, location; worker entry and exit as bounded rates; choice-set deltas; unidentified weights swept, never estimated | Bounds; directional |
| `interface/` | Variables crossing between the engines, each with one owner (CBS §12.1) | — |
| `sweep/` | Plans × accounts × scenarios × measurement definitions × weight ranges × objective weightings | Verdict classes |
| `warnings/` | The five second-order warning types and their trigger cards (FR-K) | Warnings, not verdicts |
| `framing/` | Framing register, placements, disputes (FR-L, RFA) | None |
| `api/` | The HTTP API for Python callers and the views (C0a). It runs core functions and adds no rules | — |

Nothing outside these categories may be produced. In particular: no game-family sweeps, equilibrium claims, motive or belief estimation, or forecasts. They are deferred or forbidden (requirements, Engine scope and Non-goals).

## Conventions

- **The core is pure.** It opens no files and makes no network calls; callers pass every input in (C0). The same inputs and version always give the same outputs.
- **Everything returned carries the core version fingerprint;** every claim carries the fingerprints of the routines that produced it.
- **Refusals are typed and change nothing.** Return the standard refusal record (`code`, `contract`, `rule`, `detail`, `where`, `retryable`, `request_id`, `refused_at`; Contracts, "Refusal record"). `where` names a field path, never the data. No partial results.
- **Warrant and validity are separate fields** and are never merged (G-3).
- **Contract names in snake_case map to camelCase:** `load_manifest` is `loadManifest`. Keep the contract name in the Scaladoc so traceability can find it.
- **Tests:** munit for units; ScalaCheck for laws and invariants, such as a result carrying the weakest provenance of its inputs. Name tests after the requirement or §14.3 row they cover.

## Boundaries with other components

- Core tables arrive from the adapter already validated through `api/` against `schemas/core-tables/`. Check them again on reading, and stop on a fingerprint or schema-version mismatch (C7).
- Estimation output is untrusted. Build a `HierarchicalFit` only after checking its recovery report yourself.
- Nothing from `fathom-sealed` ever enters this repository. Tests use the practice deliveries in `fixtures/`.
