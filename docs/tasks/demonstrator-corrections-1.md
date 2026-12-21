# Task: demonstrator corrections, pull request 1

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `f965ba3` (2026-12-21). Suggested location in the repo: `docs/tasks/demonstrator-corrections-1.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-corrections-1.md`, then `CLAUDE.md` and `core/CLAUDE.md`. Make the changes on one branch, `fix/demonstrator-corrections-1`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

The public demonstrator currently says several things that aren't true, and the last commit left the core tests out of step with the code. This pull request fixes both. It adds no features and doesn't change the staffing calculation.

After it:

- no real agency has invented words attributed to it;
- the page doesn't claim an analysis that wasn't run;
- the plan file, the engine and the tests agree;
- requirements that aren't met yet show up as known failures, not as passes.

## 2. Ground rules

- **Use a branch and a pull request.** `core.yml` and `views.yml` run only on pull requests. `f965ba3` went straight to main, so neither ran on it.
- **Governed paths are off limits here:** `core/types`, `core/types-negative`, `schemas/`, `.github/`, `deploy/`. Nothing below needs them.
- **No new dependencies.**
- **Never delete or weaken a test to make it pass.** Where a test reports a real gap, use munit's expected-failure form, `test("...".fail)`. It passes while the gap exists and fails once the gap is closed, so nobody can forget to update it.
- **Agents propose stipulations; people decide them.** The new party names (change 1) and the $15.13 wage (change 4) are proposals until Tim approves the pull request. Say so in its description.
- **Cite requirement IDs** in commits and tests.

## 3. Changes

### Change 1: fictional party names, labelled as illustrative

**Why:** "MN DHS" is the usual short name of a real agency, the Minnesota Department of Human Services. The page gives it a question, objectives and concerns that it never submitted. Framings must be shown as illustrative, never as statements by a real organization. (A-5, L-1; RFA §10)

**Rename everywhere in these files:** `fixtures/syn-state/framing-register.yaml`, `core/api/src/test/scala/fathom/api/RunEngineTest.scala`, `views/tests/components.test.ts`.

| Current | Replace with |
| --- | --- |
| `MN Provider Association` | `SYN Child Care Providers Association` |
| `MN DHS` | `SYN Child Care Agency` |
| `MN Families United` | `SYN Families for Child Care` |
| `obj-dhs-1`, `obj-dhs-2` | `obj-agency-1`, `obj-agency-2` |
| `obj-fmu-1`, `obj-fmu-2` | `obj-families-1`, `obj-families-2` |

The names follow the existing questioner, "SYN Legislature Workforce Study Committee". In the register they appear in `holdsUnder`, `partyId`, `parties`, `raisedBy` and one dispute `description`. All must match exactly, because the view joins on them.

**Leave these alone:**

- Rule and bulletin citations in `fixtures/generator/`, `delivery-01/` and `adapter/crosswalks/mn-dhs/`. They cite where a rule comes from; they don't put words in anyone's mouth.
- "MN DHS" in `LoadManifestTest`, `SweepTest` and `WarningsTest`. It is never displayed.

**Add a notice** as the first thing inside the rival-framings view (`views/src/components/RivalFramings.ts`), above common ground. Define it as an exported constant beside `STANDING_LINE` in `views/src/lib/render.ts`:

> Illustrative framings. These three parties are invented for this demonstration. No real organization submitted, confirmed or endorsed them. The common ground and disputes below were entered by hand. The engine has not yet computed results for each party.

**Tests:**

- The rendered view contains the notice, and it comes before "Common ground".
- The register fixture contains none of the three old names.

### Change 2: stop saying value differences were "swept"

**Why:** the page shows `swept_not_arbitrated`, but every sweep cell uses the single `WEIGHTING_NEUTRAL`. No plan has been tested against any party's objectives. (L-4, L-8)

**In `framing-register.yaml`:**

| Dispute | Field | New value |
| --- | --- | --- |
| D-3 | `currentState` | `not_yet_swept` |
| D-3 | `resolutionRoute` | `Sweep each party's objectives (L-4). Not yet run.` |
| D-3 | `description` | `Provider viability (obj-pa-1) and family access (obj-families-1, obj-families-2) are both legitimate objectives. Evidence cannot settle which matters more. No plan has yet been tested against either party's objectives.` |
| D-1 | `description` | `Both the compensation account and the take-up account are live. No current verdict tests the difference between them. A discriminating study would separate them.` |

D-1 changes because it says verdicts that turn on the dispute report *Depends on*. No verdict currently does.

**In `RivalFramings.ts`:** show `not_yet_swept` as "not yet tested: a difference in values, which evidence cannot settle", in both the per-party list and the disputes table. Show other states as they are now. Correct the file's header comment about value disputes.

**In `RunResult.scala` and `views/src/lib/types.ts`:** add `not_yet_swept` to the comment listing allowed states. Keep `swept_not_arbitrated` for when a sweep really runs.

**Tests:**

- `RunEngineTest`, the L-8 value-dispute test: keep the check that the kind is `value`; expect `not_yet_swept`; rename the test to match.
- `PracticeAcceptanceSuite`, S11: it currently claims a pass. Split it in two:
  - `S11 partial: 3 party views, common ground CapacityBounded, value dispute recorded as not yet swept`
  - `"S11 L-4 L-8: value dispute swept across party objectives".fail`, asserting `swept_not_arbitrated`.
- `components.test.ts`: update the L-8 test and the fixture; expect the new display text, and expect `swept_not_arbitrated` to be absent.

### Change 3: correct what the switching study can change

**Why:** the research menu says the study could move the wage-parity plan to *Holds up*. It can't. (H-1, E-2)

- Below the threshold, both explanations put the most staff available under the need, so the plan misses.
- Above it, "Explanation: pay" still tops out at 73 against a need of 359. *Holds up* requires every explanation to hold, so the verdict stays *Depends on*.

The menu also says the study could move the $17 wage plan from *Cannot tell yet* to *Depends on* while training completion is still open. `assignVerdict` returns *Cannot tell yet* as long as an open limit remains, so that move is wrong too.

**In `research-opportunities.yaml`, entry `RO-SWITCHING`,** replace `verdicsCouldMove` with one entry:

- `planId`: `P-PARITY`
- `from`: `DependsOn`
- `to`: `Misses`
- `condition`: `If the switching fraction is measured below the staffing threshold, P-PARITY misses under both tested explanations. If it is measured above, staffing no longer rules the plan out, and the verdict stays DependsOn.`

Leave the threshold number out, because it will change when the staffing minimum is corrected. Leave `RO-PIPELINE` as it is: it does close the training limit, so its P-WAGE move is right and keeps H-1 covered for that plan.

**Tests in `RunEngineTest`** (H-1), using `RunEngine.workerPools`, a $21.45 wage proposal and `267 + 177 + 889` adjacent workers:

- `payAccountCeiling` is below `staffedFloor`. This holds at every switching fraction, so *Holds up* is unreachable.
- `switchingCeiling` is below the floor at 0.1 and above it at 0.8.
- No menu entry moves `P-PARITY` to `HoldsUp`.

### Change 4: make the plan file and the engine agree

**Why:** `plans.yaml` still gives the subsidy plan $14.78, and the engine now uses $15.13. (E-1, B-2)

- In `plans.yaml`, set `P-SUBSIDY` `proposedWageUsd` to `15.13`. Change its note to: `Proposed wage held at the 2024 median, the same base as the status quo, because the plan adds no wage supplement. Adjacent sectors not drawn in (no wage incentive to switch). S2 scenario.`
- Don't change the other plans. The $17.00 plan is still defined against the 2023 median; note that in the pull request as a question for Tim.

**Tests in `RunEngineTest`:**

- Update `S2 staffCeiling equals 16 for P-SUBSIDY at $14.78` to 17 at $15.13. Its comment should say the growth is 2021 to 2024.
- Add: the subsidy and status-quo ceilings are equal, since neither plan changes the wage.
- Add: for all four plans, `proposedWageUsd` in `plans.yaml` equals the wage in that plan's ceiling conditions. Read the file with a small pattern match; don't add a parser.

### Change 5: record cost of waiting as a known gap

**Why:** `costOfWaitingText` now returns nothing. Removing the old text was right, but E-5 is a Must and two tests correctly report it missing. (E-5, S4)

**Don't implement E-5 here.** It needs a definition of the earliest feasible date, which is a separate task.

- `RunEngineTest`, `S4 P-STATUS-QUO carries cost-of-waiting text (E-5)`: mark `.fail`. Replace the "shortfall" check with one that expects the text to mention `earliest feasible date`, which is what E-5 asks for.
- `PracticeAcceptanceSuite`, the S4 status-quo test: split it. The verdict and action-item checks pass as `S4 partial`. The cost-of-waiting check becomes its own `.fail` test.
- Remove `ccareOrganicGrowthPerYear` and the unused parameters if nothing else uses them.

### Change 6: read the ratification date from the data

**Why:** "Ratified 2026-12-20 by Tim Rochford" is typed into `PossibilityMap.ts`. It would stay on screen even if a definition changed and needed approval again. (A-2, NF-5)

- `Json.scala`, `encodeMeasurementDefResult`: add `ratifiedBy` and `ratifiedAt` from the definition.
- `views/src/lib/types.ts`: add both to `MeasurementDefResult` as optional strings.
- `PossibilityMap.ts`: remove the fixed sentence. Show ratification on each definition's row: "Ratified [date] by [name]". If either value is missing, or the name is `PENDING`, show "PENDING ratification".

**Tests:** the date and name come from the data; a missing value and `PENDING` both show as pending; the encoded JSON carries both fields.

## 4. Before opening the pull request

Run all of these and paste the summaries into the report:

- In `core/`: `sbt scalafmtAll`, then `sbt compile test` and `sbt scalafmtCheckAll`. `f965ba3` left two lines in `Api.scala` well over the 100-column limit, so expect formatting changes there.
- From the root: `bash tools/banlist core/`, `bash tools/construction-routes`, `bash tools/traceability`.
- In `views/`: `pnpm test` and `pnpm tsc --noEmit`.

Then start the core and views locally and check the page itself:

- [ ] None of the three old party names appears.
- [ ] The illustrative notice shows above common ground.
- [ ] "swept_not_arbitrated" doesn't appear.
- [ ] The switching study shows one possible change: wage parity to *Misses*.
- [ ] Both measurement definitions show who ratified them and when.
- [ ] Verdicts and staffing figures are unchanged: 359 needed; 17, 17, 37 and 73 available.

If the last check fails, something outside this task changed. Stop and report it.

## 5. Not in this pull request

- The true staffing minimum over feasible age mixes (D-3)
- Using a ceiling where the verdict rule needs a lower bound (E-2)
- Who counts in the recruitment pool: K-12 staff already at the parity wage, and staff without the credential
- Staff leaving child care for pre-K (K-1, Verdict logic)
- Cost of waiting (E-5), the objective sweep (L-4) and a verdict per party question (L-2)
- The five missing explanations (C-1)
- The new opening screen, tabs and plain-language labels
- A real version number on the page (NF-1)

## 6. Stop and ask

Stop, open the pull request with what you have, and ask when:

- a change would touch a governed path;
- a verdict or staffing figure changes;
- a core test fails for a reason not described here;
- a `.fail` test unexpectedly passes.

**One suggestion to raise, not make:** `core.yml` doesn't run on pushes to main, or when only `fixtures/` changes. Propose wording for both in the report. Tim decides, because `.github/` is governed.

## 7. Report

Post this on the pull request:

1. **Changes made,** numbered as above, each with the tests that cover it.
2. **For Tim to approve:** the three party names, the $15.13 wage, and whether the $17.00 plan should move to the 2024 median.
3. **Known gaps:** each `.fail` test with its requirement ID. State plainly that `tools/traceability` still counts these IDs as covered, because it only looks for the ID in a test file.
4. **Checks:** the summary from every command in section 4, and the page checklist.
5. **Proposed workflow change** for `core.yml`.

## 8. After merging (for Tim)

The live page keeps the old text until **both** apps are redeployed. The register and research files are built into the core image, and the notice is in the views. Use the two redeploy commands in `deploy/fly/README.md`, core first, then reload the page and repeat the checklist in section 4.
