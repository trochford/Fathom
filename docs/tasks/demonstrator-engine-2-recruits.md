# Task: demonstrator engine correction 2 (who counts as a recruit)

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `a9559c0` (2026-12-24), assuming engine correction 1 (age mix) has merged. Suggested location in the repo: `docs/tasks/demonstrator-engine-2-recruits.md`.*

*Revised 2026-12-30, 8:40 pm: now covers two decisions, school staff and growth in other care sectors. It replaces the earlier version, which covered school staff only.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-engine-2-recruits.md`, then `CLAUDE.md` and `core/CLAUDE.md`. Confirm that engine correction 1 (`leanestStaffFloor`) is on main; if not, stop and say so. Make the changes on one branch, `fix/engine-2-recruits`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

**Decisions (Tim Rochford, 2026-12-30):**

1. **Public pre-K and school staff are not counted as recruits.** The pre-K pay plan matches their pay, so it offers them no raise at the median.
2. **Past growth in elder care and disability care is not counted as child care supply.** Those workers joined other sectors.

People *now working* in elder care and disability care can still switch into child care under the two higher-pay plans. That is the unknown the "Depends on" finding turns on, and it stays.

Schools stay in the analysis as a **competing employer**, with their warnings.

**No verdict changes.**

## 2. The arithmetic

Against 167 staff needed:

| | $17.40 plan, before | $17.40 plan, after | Pre-K pay plan, before | Pre-K pay plan, after |
| --- | ---: | ---: | ---: | ---: |
| Most staff, pay alone | 37 | **17** | 73 | **17** |
| Workers in other sectors who could switch | 444 | 444 | 1,333 | **444** |
| Most staff, with 80% switching | 392 | **372** | 1,139 | **372** |
| Verdict | Cannot tell yet | Cannot tell yet | Depends on | Depends on |

- The 73 was child care's growth of 17, plus elder care 12, disability care 8 and schools 36. Only the 17 remains.
- 372 is 17 plus 80% of 444, rounded.
- No new action and subsidy only stay at 17.

**Two results to expect.** Report them; don't adjust for them.

- All four plans now show 17 on pay alone.
- The two higher-pay plans have identical supply figures. The model lists who *could* be recruited at a given wage. It doesn't say that higher pay recruits more of them.

## 3. Ground rules

- Branch and pull request. No governed paths (`core/types`, `core/types-negative`, `schemas/`, `.github/`, `deploy/`). No new dependencies.
- Never delete or weaken a test to make it pass.
- Views never compute a verdict.
- Cite requirement IDs in commits and tests.

## 4. Changes

### F1. Separate growth from switching

In `RunEngine.scala`, one map per plan now does two jobs: whose past growth counts, and whose staff could switch. Split them.

- **Growth:** child care only, for all four plans. Every `payAccountCeiling` and `switchingCeiling` call takes this pool.
- **Switching:** a map from sector to 2024 headcount.
  - No new action, subsidy only: none
  - $17.40 plan and pre-K pay plan: elder care 267, disability care 177
- Compute the adjacent-worker count from that map. Don't type totals.
- Replace the comment "A pool is eligible when its workers' wages are <= proposed wage" with the rule: another sector is a switching source only when the plan pays **more** than that sector's median, and its own growth never counts. Record both decisions, name and date.
- Expose both maps, so tests use the engine's own inputs.
- Keep `workerPools` with all four sectors. Connected-sector work still needs it.
- Update the `ACCOUNT_WORKFORCE_PAY` description: child care's own net growth.

**Don't change the wage test inside `staffCeiling`.** Its `<=` is right for child care's own workers: the first two plans pay exactly the child care median, and a strict test would cut their 17.

### F2. State the assumptions where the finding is shown

`staffCeiling` will now label every plan "child care workers only". That is right for the first two plans and wrong for the other two, so set their conditions in `RunEngine.scala`.

| Plan | Conditions |
| --- | --- |
| No new action; subsidy only | Unchanged: "child care workers only" |
| $17.40 plan; pre-K pay plan | Replace that line with "elder care and disability care staff could switch in; those sectors' own growth is not counted" |
| $17.40 plan; pre-K pay plan | Add "past growth was at pay of $13.75–$15.13 an hour; this plan pays more" |
| Pre-K pay plan only | Add "public pre-K and school staff not counted as recruits (the plan matches their median pay)" |

They must show with each plan's assumptions on the opening tab and in its sweep cells (E-3). The pay-range line meets K-3, which requires every bound that reaches past the historical range to be marked. Take its figures from `CCARE_WAGE_HIST_RANGE`, and apply it by rule to any plan paying above that range.

### F3. Schools compete; they are not a source

- `CONNECTED_SECTOR_INFO`: remove `K12` from the P-PARITY entry in `sectorsDrawnFrom`. Keep it in `sectors`.
- `sharedPoolFlagForParity`: keep all four sectors, and change the description to: "This plan draws on child care, elder care and disability care workers. Public pre-K and schools hire from the same workers, and could draw staff away. They are not counted as a source." Keep the source citation.
- Leave the "new options for workers" and "not measured" warnings alone. Both concern staff leaving for schools.
- `ACCOUNT_WORKFORCE_BEYOND_PAY` and `SCENARIO_WAGE_PARITY`: remove 611110 from the sectors workers are drawn from.
- Leave the interface variable `WORKER_POOL` in the manifest as it is. The pool is still shared.

### F4. Plain wording

Replace "other care jobs and schools", as a source of recruits, with "elder care and disability care":

- `RunEngine.scala`: `reachText`, `actionItemsFor`, `dependsOnCard`
- `views/src/app.ts`: `renderWhyCell`, `buildVerdictSummary`
- `views/src/lib/render.ts`: `EXPLANATIONS_NOTICE`
- `views/src/lib/plain.ts`: the switching variable's name

**Keep** "Other care sectors and schools hire from the same workers." It is still true.

Also fix a wrong label in `CollectiveEngine.scala`: `SECTOR_PLAIN` calls K12 "school-age care". Use "public pre-K and school", so that it reads correctly before "workers".

### F5. Data files

- `plans.yaml`, P-PARITY: remove `K12` from `eligibleSectors`. Replace the sentence saying K-12 is wage-eligible with: "School staff (NAICS 611110) are not counted as recruits, because the plan matches their median pay (Tim Rochford, 2026-12-30)."
- `plans.yaml`, P-WAGE and P-PARITY: append to the notes: "Elder care and disability care staff may switch in; those sectors' own past growth is not counted as child care supply (Tim Rochford, 2026-12-30)."
- `research-opportunities.yaml`, `RO-SWITCHING`: remove K-12 workers from the question, and 611110 from the design. Make the same change to `sharedStudy` in `RunEngine.scala`. Leave the cost and duration as they are, and list them for Tim: the study now covers two sectors, not three.

## 5. Tests

**New**

- Pay-alone ceiling is 17 for all four plans. (D-3)
- The ceiling at 80% switching is 372 for both higher-pay plans.
- Changing elder care's or disability care's past headcounts, with 2024 held fixed, changes no plan's ceiling. (F-4)
- All four verdict classes are unchanged. (E-2)
- Conditions appear on exactly the plans in the F2 table. "Child care workers only" appears on the first two plans only. (E-3, K-3)
- `sectorsDrawnFrom` for P-PARITY excludes `K12`, while `sectors` includes it. (F-1)
- `eligibleSectors` in `plans.yaml` matches `sectorsDrawnFrom` for all four plans.
- No tab contains "other care jobs and schools" or "school-age care workers".

**Existing tests to update**

| Test in `RunEngineTest` | Change |
| --- | --- |
| "S3 P-PARITY beyond-pay account ceiling at high θ…" | Use the engine's growth pool and switching count, not `workerPools` and 1333 |
| "H-1 payAccountCeiling is below staffedFloor…" | Use the engine's growth pool |
| "H-1 P-PARITY switchingCeiling is below floor…" | Use the engine's growth pool and switching count, not 267 + 177 + 889 |
| Comment "tops out at 73" | 17 |

Without this change these tests would still pass, while testing a pool the plan no longer uses.

Regenerate `snapshot-delivery-01.json` from the core. In `components.test.ts`, update the connected-sector fixture and any changed wording.

These must pass **unchanged**: the P-PARITY shared-pool warning covers at least four sectors; the K-1 and K-2 warnings; S7; every `.fail` test.

## 6. Checks

- **In `core/`:** `sbt scalafmtAll`, `sbt compile test`, `sbt scalafmtCheckAll`.
- **From the root:** `bash tools/banlist core/`, `bash tools/construction-routes`, `bash tools/traceability`.
- **In `views/`:** `pnpm test`, `pnpm tsc --noEmit`.
- **In a browser at 1024 × 768,** following `docs/tasks/README.md`. Where that checklist says figures are unchanged, use this instead:
  - [ ] The four verdicts are the same as before.
  - [ ] Each plan's assumptions match the F2 table.
  - [ ] Plans: both higher-pay plans draw from three sectors, and schools still appear in the shared pool.
  - [ ] What to watch: the shared-workers, new-options and not-measured warnings are all present for the pre-K pay plan.
  - [ ] 167, 359 and 17 are unchanged on the opening tab.

Attach screenshots of the opening tab and the connected-sectors part of Plans.

## 7. Not in this pull request

- Whether growth seen at pay up to $15.13 can cap growth at higher pay (waiting on Tim). F2 marks the bound; it doesn't change how the verdict uses it.
- Staff leaving child care for pre-K
- Limiting recruits to people who hold the credential
- A ceiling used as if it were guaranteed supply
- Any switching threshold in plain view

## 8. Stop and ask

Stop, open the pull request with what you have, and ask when:

- engine correction 1 is not on main;
- any verdict class changes, or a figure changes that section 2 doesn't list;
- a change would touch a governed path;
- a test fails that section 5 doesn't mention;
- a `.fail` test unexpectedly passes.

## 9. Report

1. **Whether you could check the page in a browser.** First line.
2. **Changes made,** F1 to F5, each with its tests.
3. **Ceilings and verdicts before and after,** all four plans.
4. **Checks:** command summaries, browser checklist, screenshots.
5. **For Tim to approve:** the F2 and F3 wording, and whether `RO-SWITCHING` should cost less.
6. **Found but not fixed.**

## 10. After merging (for Tim)

Redeploy both apps, core first (`deploy/fly/README.md`), then repeat the browser checklist on the live site. You can deploy corrections 1 and 2 together.
