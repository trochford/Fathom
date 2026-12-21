# Task: demonstrator usability, pull request 1 (plain language, tabs, opening screen)

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `5797f8d` (2026-12-21). Suggested location in the repo: `docs/tasks/demonstrator-usability-1.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-usability-1.md`, then `CLAUDE.md`, `core/CLAUDE.md` and `docs/spec/view-mocks/README.md`, and look at the four mock screenshots in `docs/spec/view-mocks/`. Make the changes on one branch, `feat/demonstrator-usability-1`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

Two reviewers found the demonstrator hard to use. The page runs about 18 screens. Internal codes appear before any finding, and the most distinctive material sits about 10 screens down. This pull request makes the page usable by someone who has never heard of Fathom. It doesn't change what the engine computes.

After it:

- the page has tabs, and opens on a screen that answers the question;
- every label leads with a plain name, and codes appear only in a "Technical detail" layer;
- warnings are summarized in one line above the verdicts;
- the plain wording claims no more than the engine has shown.

**Who the first screen is for:** legislative and agency staff who know child care but not Fathom. Analyst detail is one click down. Everyone sees the same findings and labels (I-4). There are no separate modes for different audiences.

## 2. Ground rules

- **Use a branch and a pull request,** so `core.yml` and `views.yml` run.
- **No verdict or figure may change.** Core changes in this pull request are text only. The run must still give 359 staff needed, with 17, 17, 37 and 73 available, and the same four verdicts.
- **Governed paths are off limits:** `core/types` (including `Verdict.scala`), `core/types-negative`, `schemas/`, `.github/`, `deploy/`.
- **No new dependencies.** Draw the bars with HTML and CSS.
- **Views never compute a verdict.** They may arrange, name, count and draw values from the snapshot. They may not decide what a value means.
- **No figure on screen may be a literal in source.** The existing literal-figure test must keep passing.
- **Every visible string must pass `checkRender`.** It bans "will", "forecast", "predict", "recommend" and similar words.
- **Plain names are proposals.** They go to Tim for approval in the pull request (section 7).

### Wording that must not appear in the plain layer

The engine doesn't support these statements yet. The fixes are in another pull request.

| Don't write | Why | Write instead |
| --- | --- | --- |
| "at least 359", "minimum staff", "fewest possible" | 359 uses one age mix, not the leanest | "at today's mix of ages" |
| "21.5%", "one in five", any switching threshold | The figure depends on who is counted in the recruitment pool | No number; see the wage-parity wording in 3.6 |
| "sufficient", "would work", "meets the requirement" | Supply above the line means staffing no longer rules a plan out, nothing more | "staffing no longer rules it out" |
| "all 7 explanations", "whichever explanation is right" | Two closely related explanations are built | "both explanations tested so far" |
| "tested across stakeholder perspectives" | No party's question has a verdict yet | Leave it out |

## 3. Changes

### 3.1 A testable app shell

`views/src/app.ts` fetches the snapshot and writes HTML in one function. Split it:

- `renderApp(data: DemoSnapshot, route: Route): string` is a pure function that returns the whole page for one route.
- `main()` fetches the data, calls `renderApp`, wires the interactive panels, and listens for `hashchange`.

Add a fixture, `views/tests/fixtures/snapshot-delivery-01.json`: the `/snapshot` output from the core run locally at the start of this branch. Most new tests render from it. Note in the file's header comment that it must be regenerated when the core output changes.

### 3.2 One plain-language dictionary

Create `views/src/lib/plain.ts`. It is the only place a code is turned into a display name. Export one lookup per kind, plus a `plain(kind, code)` helper that falls back to the code.

The starting names are below. Follow the same style for the rest.

| Kind | Code | Plain name |
| --- | --- | --- |
| Plan, short | `P-STATUS-QUO` | No new action |
| | `P-SUBSIDY` | Subsidy only |
| | `P-WAGE` | Subsidy, $17.40 pay and apprenticeships |
| | `P-PARITY` | Subsidy plus pre-K pay, credentialed staff only |
| Explanation | `A-WORKFORCE-PAY` | Pay alone |
| | `A-WORKFORCE-BEYOND-PAY` | Pay plus recruits from other jobs |
| Variable | `sector-switching-fraction` | share of workers in other care jobs and schools who would move into child care |
| Sector | `CCARE` / `ELDER` / `DISABILITY` / `K12` | child care / elder care / disability care / public pre-K and schools |
| Warning | `OutOfRange` | Beyond past experience |
| | `SharedPool` | Shared workers |
| | `ChoiceSetChange` | New options for workers |
| | `HiddenAttribute` | Not measured, not zero |
| | `ResponderHeldFixed` | Others may respond |
| Strength | `CapacityBounded` | Limit from past staffing records |
| | `AccountingExcluded` | Limit from arithmetic alone |
| | `MechanismExcluded` | Limit set by a rule |
| | `Directional` | Direction known, size not |
| | `Bounds` | Range known |
| | `Contested` | Disputed |
| Definition | `DEF-STAFFED` / `DEF-LICENSED` | staffed places / licensed places |
| Placement | `core` | in the analysis |
| | `held_fixed_and_screened` | held fixed: checked, can't change a verdict here |
| | `connected_system` | treated as a linked system |
| | `measurement_gap` | not measured yet |
| | `out_of_scope` | out of scope |
| Dispute kind | `causal` / `value` | about causes / about values |
| Dispute state | `live` | open |
| Constraint kind | `cannot` | Can't: capacity limits |
| | `wont` | Looks like a preference, may be a limit |

Also cover: actor types and added options in choice-set warnings, the hidden attribute label, party roles, objective labels, dispute labels, and research study types. A test must check that every code in the fixture has an entry.

**Plain names never vary by audience** (I-4). Where a name links to a glossary entry, keep the existing `linkTerm` helpers and update the glossary text to match.

### 3.3 A technical layer

Put every code, file name, requirement ID, claim ID, internal threshold and formula inside a collapsed block:

```html
<details class="technical"><summary>Technical detail</summary> … </details>
```

This includes `θ`, `N_min`, `S_max`, NAICS codes, `SYN_*` file names, warning IDs such as `K3-…`, IDs such as `RO-*` and `CON-*`, scenario IDs, rule sections, and the measurement-definition threshold notes.

**Remove requirement IDs from every heading,** for example "(A-2)", "(SC-3 step 2)", "(F-1)", "(D-1, D-5)", "(E-4)", "(C-3)" and "(G-2, S6)". They may stay in code comments and tests.

**Two things may never go in the technical layer** (JWC §5.3):

- the conditions on a "ruled out" finding;
- validity ("Current", "Under reassessment").

Both stay in plain view.

**Test:** render each of the five main tabs (3.5) from the fixture. Remove `.technical` blocks. Then fail if the remaining text contains any of:

- a plan, explanation, account, definition, warning, study or constraint ID;
- a code-style name such as `CapacityBounded`, `DependsOn`, `swept_not_arbitrated` or `held_fixed_and_screened`;
- `NAICS`, `SYN_`, `N_min`, `S_max`, `θ` or `sector-switching-fraction`;
- a requirement ID matching `\b(A|B|C|D|E|F|G|H|I|J|K|L|DR|NF|SC|S)-\d+\b`. Allow "K-12".

The Evidence and Analyst tools tabs are exempt, but still lead with plain names.

### 3.4 Core text edits (text only)

Some user-facing sentences are built in core. Rewrite these in plain language, without changing any logic, type or verdict.

| Where | Current text (example) | New text (example) |
| --- | --- | --- |
| `CollectiveEngine.scala`, floor conditions | `age mix (minimising): INF -> 1.0, …` | `today's mix of ages (shares of licensed places)` |
| | `ratio rules: SYN_RULE_RATIO R000006 v2 …` | `staff-to-child ratio rules in force since 2018` |
| | `slots requested: 2500` | `2,500 more staffed places` |
| `CollectiveEngine.scala`, ceiling conditions | `sectors: CCARE`; `historical years: 2020…2024`; `proposed wage: 15.13 USD/hr` | `child care workers only`; `best growth in any three years, 2020–2024`; `pay of $15.13 an hour` |
| `RunEngine.scala`, `reachText` | `Staff supply ceiling (17.0) falls 342 short of minimum staff required (359) …` | `At most 17 staff would be available against 359 needed at today's mix of ages.` |
| | `… Reach limited to child care (NAICS 624410) only … (K-5, F-2).` | `Applies to the child care target only. Other care sectors and schools hire from the same workers.` |
| `RunEngine.scala`, `actionItemsFor` | `… K-7 open limit: structural barriers beyond wage …` | `Barriers other than pay are not yet in the records.` |
| `RunEngine.scala`, open limit | `Training completion rate not in SYN_TRN_ENROLLMENT (…)` | `Training records don't link completions to plan-funded places, so the training route can't be counted.` |
| `RunEngine.scala`, `dependsOnCard` | indicator `Unidentified weight: sector-switching-fraction`; threshold `θ in [0.0, 0.8] — verdict flips …` | indicator `Share of workers in other care jobs and schools moving into child care`; threshold `Watch for a measured share; the records can't say yet` |
| `Warnings.scala`, trigger cards | indicators such as `CCARE-proposed-wage-P-WAGE`; rationale `K-3: extrapolation must be flagged.` | Plain indicators; move the rule citation into a separate sentence the view can put under Technical detail |

Codes removed from these strings must stay reachable: the claim record's dependencies already carry the source datasets and rules.

Update any core test that matched the old wording. Don't loosen a test's meaning: a test that checked a figure still checks the figure.

Add to `Json.scala`'s `possibilityMap` object: `targetSlots` and `horizonYears`. The opening card needs them, and the views must not parse them out of the question.

- `horizonYears` comes from the manifest's `horizon.years`.
- The manifest has no numeric target; it appears only in text. Take `targetSlots` from the sum of `SLOT_DELTA.slotsByAgeBand` (2,500), which is what the engine computes with. Note in the pull request that the target belongs in the manifest as a number. Adding it is a manifest change for Tim to decide.

### 3.5 Tabs

Replace the single long page with tabs. Use links with a hash (`#ruled-out`), so each tab can be bookmarked and a presenter can jump to it.

| Tab | Hash | Contents |
| --- | --- | --- |
| **What can be ruled out** (default) | `#ruled-out` | The opening screen (3.6) |
| **Plans** | `#plans` | Plan comparison by explanation; each plan's warnings in plain words; shared workers and connected sectors; limits on providers and families (the constraint inventory) |
| **Where parties agree and differ** | `#parties` | Rival framings, with the illustrative notice first |
| **What to watch** | `#watch` | Trigger cards |
| **Studies worth funding** | `#studies` | Research menu and measurement gaps |
| *Secondary, right-aligned:* Evidence | `#evidence` | Claim records with sources |
| Analyst tools | `#analyst` | Add an explanation; fire a change event |
| Glossary | `#glossary` | Glossary |

- Render all tabs, and hide inactive ones with the `hidden` attribute.
- A link to a claim (`#claim-C-001`) opens Evidence and scrolls to it.
- Every tab shows the watermark bar and the standing line (DR-7, I-5).
- Follow the mock's header: "Fathom · Synthetic state · Child care", with "Everyone sees the same findings and labels at the same time" on the right.
- The tab bar is keyboard-usable, and marks the active tab with `aria-current="page"`.

This keeps the four views I-1 requires and adds two more.

### 3.6 The opening screen

Match the layout of `1-possibility-map.png`, in this order.

**1. The question,** with who chose the goal and horizon, marked stipulated.

**2. One warning line above any verdict** (K-1). Build it from the snapshot's warnings, one phrase per warning type, naming the plans it affects by short name. For example:

> Before testing: two plans go beyond any child care pay in the records · two draw on workers other sectors also need · pre-K pay opens pre-K jobs to credentialed staff · hours, calendar and workload are not measured. *Details in Plans.*

Count and name plans from the data. The six yellow boxes move to the Plans tab.

**3. The plan table.** One row per plan, status quo first.

| Column | Content |
| --- | --- |
| Plan | Short name, with the full description beneath in smaller type |
| Finding | Verdict label and its colour. The label text is always present, so colour is never the only signal |
| Why | See below |
| Holds only if | The plan's plain conditions, in full. Never collapsed for a "Misses" row |

The "Why" column, by verdict (built in `render.ts`):

- **Misses:** "Needs {N} more staff at today's mix of ages; at most {M} would be available." The `Misses.target` field holds the staff needed, not the slot target. Label it accordingly and note this in the pull request.
- **Depends on:** "Depends on how many workers in other care jobs and schools would move into child care (tested from {lo}% to {hi}%). The records can't say. Even if enough did, that only removes staffing as an obstacle."
- **Cannot tell yet:** "Can't tell yet: {open limits}."

**4. The ruled-out card for subsidy only,** as in the mock:

- Headline: "Subsidy only cannot reach {targetSlots} more staffed places in {horizonYears} years".
- Under it: "The most staff the best past growth could add is still below what this target needs at today's mix of ages. This holds under both explanations tested so far."
- Two bars: "Staff needed · at today's mix of ages and current ratio rules" and "Most staff available · best growth in any three years, at proposed pay". Draw them to the same scale from the two snapshot figures, and show the gap.
- A "Holds only if" panel with the plain conditions, strength and validity, and a "Full claim record" link to Evidence.

**5. "What counts as a place."** Show staffed and licensed places side by side, each with its staff needed and the pre-K pay plan's verdict. Add: "The questioner chose staffed places." Show the ratification on each definition. The threshold notes go in Technical detail.

**6. "Explanations tested."** Build the first two sentences from each plan's results by explanation:

- "Both explanations rule out: {plans where every explanation misses}."
- "They differ on: {plans where results differ}."

Then add a fixed notice, `EXPLANATIONS_NOTICE`, defined beside `STANDING_LINE` in `views/src/lib/render.ts`:

> Two versions of the workforce explanation are tested so far: pay alone, and pay plus workers moving in from other care jobs and schools. The other explanations named in the requirements (affordability, awareness of eligibility, fit, durability and refusal of offered care) are not yet built.

**Not on this screen:** common ground between parties. Its "holds under every party" claim is still typed in, so it stays on the parties tab, after the illustrative notice.

**Target length:** items 1 to 4 fit within about 1.5 screens at 1024 × 768.

### 3.7 Lighter changes on the other tabs

- **Plans:** use plain names in column headers and verdict cells. Give each plan its warnings as plain one-liners built from the structured fields, for example "Pay of ${value} is above any child care pay in the records (${lo}–${hi})". Show sectors by name. Keep "Reach of these verdicts" in plain words.
- **Limits on providers and families:** rename the section headings as in 3.2. Keep "What relaxes it" and the cost.
- **Where parties agree and differ:** use plain names for placements, roles, objectives, dispute kinds, states and labels. Move the strength code and "Source scenario" into Technical detail.
- **What to watch:** use the plain indicators and thresholds from 3.4. Put rule citations in Technical detail.
- **Studies worth funding:** show each possible change in words, for example "Could rule out: Subsidy plus pre-K pay". Move the "Type" column to Technical detail. It labels the switching study "fit", which looks wrong; report it, don't change it.
- **Analyst tools:** under "Add an explanation", add: "This adds a placeholder explanation with no supply. It shows how a rerun works; it doesn't test the explanation." Codes may stay on this tab.

## 4. Before opening the pull request

Run all of these and paste the summaries into the report:

- In `core/`: `sbt scalafmtAll`, then `sbt compile test` and `sbt scalafmtCheckAll`.
- From the root: `bash tools/banlist core/`, `bash tools/construction-routes`, `bash tools/traceability`.
- In `views/`: `pnpm test` and `pnpm tsc --noEmit`.

New view tests, at least:

- [ ] Default route is `#ruled-out`; every tab has the watermark and the standing line.
- [ ] The banned-code test in 3.3 passes on the five main tabs.
- [ ] Every code in the fixture has a plain name.
- [ ] On the opening tab, the warning line comes before the first verdict label.
- [ ] Each "Misses" row shows its conditions outside any `details` element.
- [ ] No wording from the table in section 2 appears in the plain layer.
- [ ] The opening tab doesn't contain the common-ground section.
- [ ] Changing one explanation's result in a copy of the fixture changes the "rule out" and "differ on" lists.
- [ ] `checkRender` passes on the visible text of every tab.

Then start the core and views locally and check by eye at 1024 × 768 and at 1440 × 900:

- [ ] The page opens on "What can be ruled out", with the question, warning line, plan table and subsidy card.
- [ ] Items 1 to 4 fit within about 1.5 screens at 1024 × 768. Report `document.documentElement.scrollHeight / innerHeight` for the opening tab. If you can't open a browser, say so.
- [ ] Each tab link works, including Back and a reload on a tab.
- [ ] Clicking a figure opens its claim record on the Evidence tab.
- [ ] Verdicts and figures are unchanged: 359 needed; 17, 17, 37 and 73 available.

## 5. Not in this pull request

- Expandable warnings that explain why each matters (next usability pull request)
- A range bar for the pre-K pay plan, and the shared-workers diagram (next usability pull request)
- Separate claim records for need, supply and each verdict (next usability pull request)
- The switching slider, the competing-explanations view, and common ground on the opening screen (wait for the engine fixes)
- All engine corrections: the staffing minimum, lower bound, recruitment pool, exits to pre-K, cost of waiting, the objective sweep, per-party verdicts
- A real version number on the page (NF-1)

## 6. Stop and ask

Stop, open the pull request with what you have, and ask when:

- a change would touch a governed path;
- a verdict or figure changes;
- plain wording would need a claim the engine doesn't make;
- a view needs a value the snapshot doesn't carry, other than `targetSlots` and `horizonYears`;
- a mock and the requirements disagree. The requirements win; report the difference.

## 7. Report

Post this on the pull request:

1. **Changes made,** numbered as in section 3, each with the tests that cover it.
2. **For Tim to approve:**
   - the plain-name dictionary, as a table;
   - the tab names;
   - the glossary as its own tab, where the mocks put it at the foot of every view;
   - the "Type" labels in the research menu;
   - the `Misses.target` field, which holds staff needed, not slots.
3. **Checks:** the summary from every command in section 4, the test list and the page checklist, with the measured opening-tab length.
4. **Screenshots** of the opening tab at both sizes, if you can take them.

## 8. After merging (for Tim)

- Redeploy both apps, core first, using `deploy/fly/README.md`. The core text edits and the new views both need it.
- Then test with people who don't know Fathom, ideally Kathryn's data analysts. Give them the SC-1, SC-2, SC-3 and SC-9 tasks, and note where they get stuck. That feedback sets the next usability pull request.
