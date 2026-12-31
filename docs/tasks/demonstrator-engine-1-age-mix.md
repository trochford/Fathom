# Task: demonstrator engine correction 1 (fewest staff at any mix of ages)

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `a9559c0` (2026-12-24). Suggested location in the repo: `docs/tasks/demonstrator-engine-1-age-mix.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-engine-1-age-mix.md`, then `CLAUDE.md` and `core/CLAUDE.md`. Make the changes on one branch, `fix/engine-1-age-mix`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

**Decision (Tim Rochford, 2026-12-30):** a plan is ruled out against the fewest staff that *any* mix of ages would need. School-age places count toward the target.

Today the engine tests one mix, the shares of licensed places, which needs 359 staff. The verdict rule asks for the minimum over feasible mixes (D-3, E-3). After this pull request:

- exclusions and verdicts use the true minimum, **167**;
- 359 stays on the page, labelled as today's mix, for illustration only;
- **no verdict changes.**

This replaces one rule in `demonstrator-usability-1.md`: "at least" is now correct for 167. It is still wrong for 359.

## 2. The arithmetic

Center rules allow one worker for 4 infants, 7 toddlers, 10 preschoolers or 15 school-age children. The staff total is a weighted sum, so its minimum is always at a single-age mix:

| All 2,500 places | Staff needed |
| --- | ---: |
| School-age | **167** |
| Preschool | 250 |
| Toddler | 358 |
| Infant | 625 |

Expected verdicts, worked by hand from the engine's inputs:

| Plan | Most staff, pay alone | Most staff, with 80% switching | Verdict against 167 |
| --- | ---: | ---: | --- |
| No new action | 17 | 17 | Misses |
| Subsidy only | 17 | 17 | Misses |
| Subsidy, $17.40 pay and apprenticeships | 37 | 392 | Cannot tell yet |
| Subsidy plus pre-K pay, credentialed staff only | 73 | 1,139 | Depends on |

## 3. Ground rules

- Branch and pull request. No governed paths (`core/types`, `core/types-negative`, `schemas/`, `.github/`, `deploy/`). No new dependencies.
- Never delete or weaken a test to make it pass. Section 5 lists the tests whose expected values change, and why.
- Views never compute a verdict.
- Cite requirement IDs in commits and tests.

## 4. Changes

### E1. Compute the minimum

In `CollectiveEngine.scala`, add a function beside `staffFloor`:

- **Name:** `leanestStaffFloor`
- **Inputs:** total places (`Int`) and `RatioRules`
- **Result:** the smallest, over the age bands in the rules, of `ceil(total / ratio)`
- **Conditions:**
  - `any mix of ages, school-age included`
  - `center staff-to-child ratio rules in force since 2018` (year from the rules)
  - `2,500 more staffed places` (number from the input)

Don't do this by passing single-age mixes to `staffFloor`. `AgeMix` multiplies slot counts, so nothing there makes a mix total 2,500, and rounding can add a worker. Leave `staffFloor` as it is; it still computes the today's-mix figure.

Fail clearly if the rules have no age bands. Don't return zero.

### E2. Use it for verdicts

In `RunEngine.scala`:

- `staffedFloor` returns `leanestStaffFloor` for the total of `SLOT_DELTA`. Add a comment recording the decision, name and date.
- Add `staffedFloorTodayMix`, holding the present calculation (359).
- Every sweep cell, plan result, account result and rerun cell uses `staffedFloor`. Check `rerunWithAccount`, which calls it separately.
- Add the today's-mix figure to `RunResult`. Encode it in `Json.scala` as `possibilityMap.staffFloorTodayMix`.

Update the generated text:

- **`reachText`, Misses:** "At most 17 staff would be available. At least 167 are needed, whatever ages are served."
- **`actionItemsFor`, status quo:** "Falls short by at least 150 staff, whatever ages are served." Keep the sentences after it.

### E3. Keep the staffed-versus-licensed panel at today's mix

The panel compares 359 staffed with 252 licensed, both at today's mix. Keep both. Don't put 167 beside 252: the licensed figure uses a flat 1:10 for every age, so it would appear to need *more* staff than the staffed one.

- In `measurementDefs`, use `staffedFloorTodayMix` for the staffed row, its switching threshold and the 107-worker gap.
- Start both technical notes with "At today's mix of ages:".
- In `renderMeasurementDefs` in `views/src/app.ts`, label both figures "Staff needed at today's mix of ages".

### E4. Say it on the page

Add `staffFloorTodayMix` as an optional number to `PossibilityMapPayload`. If it is missing, leave out the today's-mix wording rather than showing a blank.

**Plan table, Misses rows** (`renderWhyCell`; pass the today's-mix figure in):

> Needs at least 167 more staff, whatever ages are served; at most 17 would be available, so at least 150 short. At today's mix of ages: 359 needed, 342 short.

**Ruled-out card:**

- Sentence: "The most staff the best past growth could add is below the fewest this target could need, whatever ages are served. This holds under both explanations tested so far."
- Three bars on one scale, with the longest at 100%:
  - "Fewest staff needed · any mix of ages, center ratio rules": 167
  - "Staff needed at today's mix of ages · for illustration": 359, in a lighter colour
  - "Most staff available · best growth in any three years, at proposed pay": 17
- Gap line: "Short by at least 150 staff; 342 at today's mix of ages."

**`PossibilityMap.ts`:** apply the same labels wherever it shows the floor.

**Glossary, "Staff floor (N_min)":** "The fewest workers the target could need under the ratio rules, whatever mix of ages is served. It uses center rules; home-based care needs more staff per child."

### E5. Record the choice

Append to the target's `notes` in `fixtures/syn-state/plans.yaml`, leaving the existing text:

> 2026-12-30, Tim Rochford: school-age places count toward the target. Plans are ruled out against the fewest staff any mix of ages would need (167). 359 is today's mix, shown for illustration.

## 5. Tests

**New**

- `leanestStaffFloor` gives 167 for 2,500 places under the center rules.
- For a range of whole-number mixes that each total 2,500, `leanestStaffFloor` is never above `staffFloor`. Include the four single-age mixes and today's mix. (D-3)
- It fails on empty rules.
- The four verdict classes match the table in section 2. (E-2)
- Both Misses plans have `target` 167 and `upperBound` 17. (E-3)
- The JSON carries `staffFloor` 167 and `staffFloorTodayMix` 359.
- The opening tab contains "at least 167", "at least 150 short" and "At today's mix of ages: 359". It never contains "at least 359".
- Without `staffFloorTodayMix`, the page renders without the illustration, and without "undefined" or "NaN".

**Expected values that change**

| Test | Change | Why |
| --- | --- | --- |
| `RunEngineTest`, "S1 DEF-STAFFED floor equals 359" | `runResult.floor` is 167. Move the 359 check to `staffedFloorTodayMix` and the staffed definition row | 359 is no longer the exclusion floor |
| `RunEngineTest`, "H-1 … below floor at θ=0.1" | Use θ = 0.05 | At 0.1 supply is 206, now above 167. At 0.05 it is 140 |
| `RunEngineTest`, comment "against a need of 359" | 167 | Wording |
| `components.test.ts`: 359 bar, 342 gap, "Needs 359", shared conditions | New figures and wording | E4 |
| `snapshot-delivery-01.json` | Regenerate from the core; don't edit by hand | New figures |

These must pass **unchanged**: staffed above licensed (`RunEngineTest`, `PracticeAcceptanceSuite`), licensed equals 252, and every `.fail` test still failing as expected.

## 6. Checks

- **In `core/`:** `sbt scalafmtAll`, `sbt compile test`, `sbt scalafmtCheckAll`.
- **From the root:** `bash tools/banlist core/`, `bash tools/construction-routes`, `bash tools/traceability`.
- **In `views/`:** `pnpm test`, `pnpm tsc --noEmit`.
- **In a browser at 1024 × 768,** following `docs/tasks/README.md`. Where that checklist says figures are unchanged, use this instead:
  - [ ] The four verdicts are the same as before.
  - [ ] Both Misses rows read as in E4.
  - [ ] The three bars differ visibly, and 359 looks like an illustration.
  - [ ] The definitions panel shows 359 and 252, both labelled as today's mix.
  - [ ] The assumptions line says "any mix of ages, school-age included".

Attach screenshots of the opening tab, including the ruled-out card.

## 7. Not in this pull request

- Whether school staff already at the parity wage can be recruited (waiting on Tim)
- Staff leaving child care for pre-K
- A ceiling used as if it were guaranteed supply
- Splitting claim C-001, or adding the capacity file to its sources
- Any switching slider or threshold in plain view

## 8. Stop and ask

Stop, open the pull request with what you have, and ask when:

- any verdict class changes;
- a change would touch a governed path;
- a test fails that section 5 doesn't mention;
- a `.fail` test unexpectedly passes.

## 9. Report

1. **Whether you could check the page in a browser.** First line.
2. **Changes made,** E1 to E5, each with its tests.
3. **Verdicts before and after,** all four plans.
4. **Checks:** command summaries, browser checklist, screenshots.
5. **For Tim to approve:** the new wording in E4 and the note in E5.
6. **Found but not fixed.**

## 10. After merging (for Tim)

Redeploy both apps, core first (`deploy/fly/README.md`), then repeat the browser checklist on the live site.
