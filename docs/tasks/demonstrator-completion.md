# Task: make the child care demonstrator compute what it shows, and cover the demonstration claims

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `fda9c47` (2026-12-17). Suggested location in the repo: `docs/tasks/demonstrator-completion.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-completion.md`, then `CLAUDE.md`, `core/CLAUDE.md`, `adapter/CLAUDE.md` and `docs/spec/VERSIONS.md`. Start with Phase 0. Work one phase per branch and pull request. At the end of each phase, post the phase report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Where things stand

The goal is for the demonstrator to show the nine demonstration claims (D1–D9) through scenarios S1–S12 in `docs/spec/demonstrator-requirements-v1.md`. A review of the repository found:

**Connected and working**
- Adapter pipeline (`adapter/`): delivery checks, crosswalk, quality checks, linking, writer, on the practice delivery in `fixtures/syn-state/delivery-01/`.
- Core API `/validate` (synthetic-flag check, write through `Db.scala`) and `/fingerprint`.
- Views app (`views/`) that fetches `/snapshot` and renders five panels.

**Written and unit-tested, but never run on data**
- `engine-collective`: `staffFloor`, `staffCeiling`, `excludeIfStaffingGap`.
- `engine-individual`: eligibility, schedule-fit and location constraints; entry and exit rates.
- `sweep`: the six-dimension sweep and `assignVerdict`.
- `warnings`: functions for all five warning types (K-1 to K-5).
- `interface`: shared worker pool and its flag.
- `ledger`: append-only hash chain, claim registry, `notifyEvent` moving subscribed claims to `UnderReassessment`.
- `framing`: `registerFraming`, `arbitrate` (validation only), `checkRender`.

**The central gap**
- `/snapshot` (`core/api/.../Json.scala`, `encodeSnapshot`) returns a hand-typed JSON string. Every figure, verdict, warning and study on screen is a literal, not engine output.
- `/call` (`Api.scala`, `handleCall`) returns `NOT_YET_IMPLEMENTED` for every function.

**Not built anywhere**
- Status-quo plan, cost of waiting, reversibility, action verdicts (S4)
- Trigger cards on *Depends on* verdicts (E-4)
- Licensed versus staffed definitions side by side (S1)
- Adding an account or factor and rerunning (S5)
- Firing a change event from the views or CLI (S6)
- Connected-sector plans (S7)
- Constraint inventory and can't-versus-won't (S8)
- Costed, ranked research menu (S9)
- Rule-driven warning generation (S12)
- Rival-framing decomposition and per-party views (S11)
- Click-through from any figure to its claim record and source (B-2, I-3)
- A local practice run of S1–S12 (`acceptance.yml` is a stub by design; the sealed run lives in `fathom-sealed`)

## 2. Defects found in review

Fix these in Phase 0 or the phase named. Each needs a test named after its requirement.

| # | Where | Defect | Requirement |
| --- | --- | --- | --- |
| 1 | `engine-collective/CollectiveEngine.scala`, `staffCeiling` | Ignores the proposed wage; `wageProposal` only appears in the conditions text. The ceiling must be Σ_k max_t g_k(t, w_p). | D-3, Verdict logic |
| 2 | Same function | Sums maximum *total headcount* per pool, but the floor counts *net new* staff. The ceiling must be the most favorable historical *growth* over the horizon, by worker source k. | D-3, E-3 |
| 3 | `staffFloor` | Uses one age mix and multiplies band slot counts by mix weights. It must minimize over feasible age mixes M. | D-3, Verdict logic |
| 4 | `excludeIfStaffingGap` | Labels the exclusion `AccountingExcluded`. Per Verdict logic, N_min alone is accounting-excluded; the comparison with S_max is capacity-bounded because it assumes the historical range transfers. | D-2, E-3 |
| 5 | `sweep/Sweep.scala`, `assignVerdict` | `HoldsUp(reach = "N cells")` is not a reach statement (E-7). The *Depends on* separator logic picks the first weight variable, not the one that separates the cells. | E-2, E-7, K-7 |
| 6 | `warnings/Warnings.scala`, `hiddenAttributeWarning` | Always returns `Some`. It must fire by rule: a plan narrows the gap on an attribute that drove historical choices, while other attributes did not vary enough to be weighed. | K-2, K-7 |
| 7 | `ledger/Ledger.scala`, `computeHash` | The hash excludes `payload`, so an entry's content can change without breaking the chain. | NF-5 |
| 8 | `framing/Framing.scala`, `checkRender` | Matches substrings: "will" matches "willing" and "goodwill". "projected" matches the K-3 warning's own description ("projected at"). It needs word boundaries, a review of the term list, and a structural check for probability fields. | I-5 |
| 9 | `Json.scala`, snapshot | Calls the staff floor (1,682) "target"; the target is slots. | E-3 |
| 10 | Snapshot | "Full parity package" gets *Holds up* with warrant `AccountingExcluded`, and its contents aren't defined anywhere. | E-2, D-2 |
| 11 | Snapshot | The subsidy-only exclusion lists "wage scenario 15% above 2023 median", which is the wage-parity plan's wage. | E-3 |
| 12 | Snapshot | Questioner "Department of Children, Youth and Families" is a real agency name. The requirements make this a legislature's question about a synthetic state. | A-1, DR-7 |
| 13 | Snapshot | Question "How many staffed slots can the state reach…?" invites a forecast. Restate it as whether each plan can reach the stated target by the horizon. | I-5, A-4 |
| 14 | `views/src/components/Glossary.ts` | "Account" is defined as a tracked quantity, and "Explanation" as rival framings. The requirements glossary defines an account as one competing explanation and keeps framings separate. | I-2, C-1, FR-L |

## 3. Ground rules

These restate the repository rules that matter most for this task. The repository files win if anything here conflicts.

- **Governed paths need a person.** `core/types`, `core/types-negative`, `schemas/`, `.github/`, `deploy/` (CODEOWNERS). If a phase needs a change there (a new verdict field, a plan type with reversibility, a new ledger schema, DDL), draft the change and a decision record in `docs/adr/`, open the pull request, and stop. Don't work around a governed type with an ungoverned copy.
- **No new public constructors in `core/types`** without approval; `tools/construction-routes` must pass.
- **No new dependencies.** ADR-0009 approves hand-rolled JSON for the API. Extend it for the shapes this task needs. If you conclude a JSON library is required, write a proposed ADR and stop.
- **Only the core builds claims, verdicts, labels and ledger entries.** Python and TypeScript read generated record types. The views never compute a verdict.
- **The core stays pure.** It opens no files and makes no network calls. File and database access belongs in `api/` (and the adapter), per `core/CLAUDE.md`.
- **No literal results in code.** After Phase 1, no figure, verdict or warning text that appears on screen may be a literal in Scala, TypeScript or Python source. Inputs come from the practice delivery, the binding manifest and fixture YAML; outputs come from the engine.
- **Agents propose stipulations; people decide them.** Every stipulated value you introduce (the target, plan definitions, account list, definition choices, mechanism typing, study costs, seeded framings) goes in a fixture or manifest file with `provenance: stipulated`, a `ratified_by` field left as `PENDING`, and alternatives where the specs ask for them. The views must show `PENDING` ratification visibly.
- **Open decisions stay open.** The state to emulate, the target size, indicative study costs and which framings to seed are undecided (`docs/adr/README.md`). Use clearly marked placeholders; never invent a value and present it as settled.
- **Nothing from `fathom-sealed`.** Never try to infer or reconstruct world identity, planted weights or planted faults (DR-10, DR-12). Build the engine behaviour the sealed run will test. Use only the practice deliveries in `fixtures/`.
- **Spec conflicts aren't resolved in code.** Note them in the pull request with the section cited.
- **Cite requirement IDs** in commits, tests and pull requests. `tools/traceability` must pass for every Must requirement you touch.
- **Before reporting any task done:** `sbt compile test`, `tools/banlist core/`, `sbt scalafmtCheckAll`; `uv run pytest`, `uv run ruff check`, `uv run pyright` in `adapter/`; `pnpm test` and `pnpm tsc --noEmit` in `views/`.

## 4. Phases

Each phase is one branch and one pull request. Each lists what to build, the requirements it closes, and the checks that show it's done.

### Phase 0: Baseline and correctness

1. Run every build and test suite and record the results in the PR, including anything already failing.
2. Fix defects 1–8 in section 2, each with a test named for its requirement. For defects 1–3, add a property test that the floor and the ceiling are in the same units: both count net new staff over the same horizon, and raising the proposed wage never lowers the ceiling.
3. As a stopgap until Phase 1 replaces it, correct defects 9–13 in the snapshot text, and defect 14 in the glossary.

**Done when:** all suites pass; every fixed defect has a named test.

### Phase 1: Wire the engine end to end

This is the most important phase. Afterward, everything on screen comes from a run.

1. **Binding manifest for the demo question** (A-1, A-4). Create `fixtures/syn-state/manifest-demo.yaml`, validated by `load_manifest`. It holds the question (whether each plan reaches T staffed slots by horizon h), objective set, horizon, target unit and its alternative (licensed), actors, held-fixed systems, interface variables and provenance on every binding. The target is a placeholder, stipulated, `ratified_by: PENDING`.
2. **Run request to staged claim set** (C8 → C9). Implement the C0 functions behind `/call`, and add a run entry point in `api/`. It loads the validated core tables and the manifest, calls the engines and the sweep, generates warnings, and writes claims, warnings and trigger cards to the ledger. If storage needs DDL in `schemas/`, that's governed: draft and stop.
3. **Snapshot from the ledger** (C16, I-1, NF-1). Replace `encodeSnapshot` with a function that serializes ledger contents after a run. It carries the release tag, manifest version, data version and evidence cutoff. Delete the literal JSON.
4. **Every figure traces to its source** (B-1, B-2, I-3). Every number in the snapshot carries its claim id and provenance class. Each claim record links to source records, transformation and data version in three steps or fewer.
5. **Tests:** a golden test that the snapshot for `delivery-01` equals a fresh run; a test that fails if `Json.scala` or `views/src` contains a numeric literal that appears in the snapshot; a test that removing a worker source from the input changes S_max and triggers a recheck (S2).

**Done when:** S2 passes on the practice delivery from a live run. The views render the run's output with nothing hard-coded.

### Phase 2: Plans, verdicts and what to watch

1. **The four plans from Scope**, as fixture data, not code: status quo; subsidy only; revised plan (subsidy, wage supplement, funded apprenticeship); variant 3b (supplement at parity with public pre-K pay, paid only to credentialed staff). Plan 4, another party's plan, is Should. Remove "Full parity package" unless a person defines it.
2. **Status quo always present** (E-1), with **cost of waiting** as the shift in the earliest feasible date per year of delay (E-5). Add **action verdicts** such as "start pipeline expansion now" (S4), and **reach and non-reach statements** (E-7). Reversibility is Should (E-6). If `Plan` or `Verdict` needs new fields in `core/types`, draft the governed change and stop.
3. **Trigger card on every *Depends on* verdict** (E-4): indicators, warning threshold, review date, linked claims.
4. **Seven accounts as whole records** (C-1): affordability; workforce pay; workforce beyond pay; awareness; fit; durability; refusal. Show them on the option screen as columns. Show the **consensus core** apart from the **contested structure** (C-2).
5. **Measurement definitions** (A-2, A-3, A-4): licensed and staffed capacity side by side, with the gap traced to rooms closed for staffing. The practice delivery already plants this. Report verdicts under each definition where the choice changes them.
6. **Warrant labels follow mechanism ceilings** (D-2). An accounting identity never supports *Holds up* on its own.

**Done when:** S1, S2, S3 and S4 pass locally.

### Phase 3: The four views

Build to the mocks in `docs/spec/view-mocks/`; the requirements win where they differ.

1. **Four views** (I-1): possibility map, option screen (plans × accounts grid), trigger cards, research menu; glossary at the foot of each.
2. **Plain names first** (I-2), formal terms on demand, dotted-underlined terms linked to the glossary. Align glossary text with the requirements glossary (defect 14).
3. **Click-through** from every figure and label to its claim record (I-3, B-2), and provenance badges on every input value (B-1).
4. **Same labels for every audience** (I-4); the standing I-5 line on every view; watermark and versions on every view (DR-7, NF-1).
5. **Bundle fonts**; no outbound network (NF-6). **Accessibility** basics (NF-7, Should).

**Done when:** SC-3 (trace any figure in three steps) can be demonstrated; view tests cover each view and the click-through.

### Phase 4: Analysts at the controls

1. **Add an account or factor through a form** (C-3), bind it in the manifest with provenance, rerun affected verdicts, and report each as *unchanged*, *changed (from → to)* or *now open* (C-4). Target under two minutes (NF-2). The S2 exclusion must stay unchanged and be shown as such (S5).
2. **Dependency graph** from every claim to its measurements, rules, assumptions and accounts (G-1). **Fire a change event** from the views or CLI using the SD-8 events in the practice delivery (for example the ratio amendment). Affected claims go to *under reassessment* and the dependency path is shown; unaffected claims stay current (G-2, S6). Render warrant and validity differently (G-3).
3. **Connected sectors** (F-1 to F-4, S7): load elder care, disability care and public pre-K/K-12 plans as competing employers from fixtures. Limit the revised plan's reach to child care. Show the shared assumption across the four plans and the one study that informs all of them. Forbid two components deriving one quantity and presenting agreement as corroboration (F-4).
4. **Constraint inventory and can't versus won't** (D-1, D-2, D-5, D-6, S8): constraints typed by binding mechanism with claim ceilings; family-side limits mapped before any preference is inferred. Show what would relax each constraint and at what cost, without choosing. Trace provider non-expansion to licensing throughput (capacity-bounded). Show a stated home-care preference falling where a free center slot exists, if the practice data supports it (DR-6, Should); if not, add it to the practice generator.

**Done when:** S5, S6, S7 and S8 pass locally; S5's rerun time is reported.

### Phase 5: Side effects flagged before testing

1. **Generate warnings by rule** from the manifest, the constraint and authority inventories, and the records (K-7). Show the rule and evidence that fired each one. Callers must no longer pass precomputed warning inputs.
    - K-1 choice-set change from eligibility and credential rules (the practice delivery has `SYN_CRED_ELIGIBILITY` and the SD-5 credential data).
    - K-2 hidden attribute from `SYN_JOB_ATTRIBUTE` and the historical variation in pay gaps (defect 6).
    - K-3 out of observed range; mark every bound that extrapolates.
    - K-4 responder held fixed (Should).
    - K-5 shared pool.
2. **Trigger card on every warning** (K-6). A warning with no measurable indicator becomes a measurement gap record (H-3).
3. **Unidentified weights as a sweep dimension Θ** (Verdict logic). A plan whose verdict turns on one is *Depends on* θ or *Cannot tell yet*, never *Holds up*. No size is ever given for its effect (K-7).
4. **Practice analogue only.** The practice delivery already carries a wage-parity event (`EV00000003`, type `WPAR`). Exercise S12's flow on it: warnings before the event, then the event fires and dependent claims go to *under reassessment*. Never try to reproduce the sealed planted weight (DR-12).
5. Analysts can add an anticipated consequence by hand, recorded as an imported or elicited account (K-8, Should).

**Done when:** the S12 flow runs end to end on the practice delivery. A test asserts that no warning or verdict carries a size for an unidentified effect.

### Phase 6: Research menu

1. **A research-opportunity record for every *Depends on* and *Cannot tell yet* verdict** (H-1): discriminating design, indicative cost, and which verdicts each possible result would move. Read costs from `fixtures/syn-state/research-opportunities.yaml`. Costs are an open decision: mark them stipulated and `PENDING`, and show "not yet costed" where absent.
2. **Rank by decision relevance** (H-2): verdicts that could change, not precision gained.
3. **Measurement gaps as their own records** (H-3), eligible for the protected share.

**Done when:** S9 passes locally.

### Phase 7: Rival framings

Follow `docs/spec/RFA-rev1.md` and FR-L, starting from `fixtures/syn-state/framing-register.yaml`. Which framings to seed is an open decision: treat the fixture's framings as illustrative, never as statements by a real organization.

1. **Decompose each framing** into observations, question, accounts, objectives, levers and factors. Hold each part as a draft until the party confirms it and an analyst ratifies it (L-1). Restate each question as a conditional (L-2).
2. **Admission screen** for each party's accounts (L-3); per-party objective sets swept, with verdicts reported by whose objectives they hold under (L-4). Party identity never enters a computation.
3. **Per-party views** that open on common ground: the S2 exclusion, shared bounds, the consensus core. Then show forks labeled by dispute kind (L-6). Add a "where did my factor go" view (L-7).
4. **Arbitration** per RFA §7 (L-8): causal disputes generate research opportunities; value disputes are swept, never arbitrated. Elicited constraints are checked against operational records (L-9).
5. **Same-moment publication** to every party, and a logged contest flow (L-10).

**Done when:** S11 passes locally, including "no label differs between parties' views".

### Phase 8: Integrity and the local acceptance run

1. **Practice acceptance suite.** Add a local suite that runs S1–S9, S11 and S12 against `fixtures/` and checks each scenario's "passes when" criteria. Keep `acceptance.yml` as the sealed trigger; add the practice suite to the existing component workflows only if that doesn't touch `.github/` (otherwise draft and stop).
2. **S10 (two-world test).** Don't build or generate a two-world pair here (ADR-0003). Make sure the engine can return *cannot tell yet* where verdicts turn on an unidentified difference, and name the discriminating study. Expose the harness `fathom-sealed` needs (C2). Ask before creating any practice A/B data.
3. **Integrity gate.** The strengthened `checkRender` (defect 8) plus a structural check over every snapshot, view and export: no forecast, no probability without a warranted model, no recommendation, no unlabeled input, no figure without a three-step source path, no audience-specific label (SC-8).
4. **Traceability** passes for every Must requirement.

**Done when:** the practice suite passes; the integrity gate runs in CI for every view and export.

## 5. Out of scope

Don't build these; they are deferred or forbidden by the requirements' Non-goals and `core/CLAUDE.md`:

- Game-family sweeps, equilibrium claims, or any modeling of legislative or agency strategy
- Motive or belief estimation (the full SDF strata)
- The public funding pool, equal-share allocation and citizens' panel (a static illustration at most, and only if asked)
- Real or identifiable data, live feeds, syndication, multi-state comparison
- Automated search for precedents in other jurisdictions
- AI drafting with human ratification (FR-J): an open decision. Skip unless a person says it's in.

## 6. Stop and ask

Stop, open the pull request with what you have, and ask a person when:

- a change touches a governed path;
- you'd add a dependency or a public constructor in `core/types`;
- a specification looks wrong or two specifications conflict;
- a value would have to be invented to proceed (target size, study costs, plan definitions, seeded framings, the state to emulate);
- a test in `core/types-negative` starts compiling;
- a step would need anything from `fathom-sealed`.

## 7. Phase report

Post this at the end of every phase:

1. **Requirements closed:** IDs, each with the test that covers it.
2. **Scenarios:** a table of S1–S12, each marked pass, fail, partial or not started, on the practice delivery.
3. **Stipulations introduced:** each new stipulated value, its file, and its alternatives, all `ratified_by: PENDING`.
4. **Blocked:** governed changes drafted, open decisions hit, spec conflicts found.
5. **Checks:** the output summary of every build and test command in section 3.
