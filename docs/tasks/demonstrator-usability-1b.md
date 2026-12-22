# Task: demonstrator usability, pull request 1b (fixes and a compact opening screen)

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `0c6f03d` (2026-12-22). Suggested location in the repo: `docs/tasks/demonstrator-usability-1b.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-usability-1b.md`, then `docs/tasks/demonstrator-usability-1.md`, `CLAUDE.md` and `core/CLAUDE.md`. Make the changes on one branch, `fix/demonstrator-usability-1b`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

A fourth review of the live site, checked against the code, found two defects introduced by pull request #16. It also found work the usability 1 task file asked for that wasn't done. This pull request fixes those, then makes the opening screen compact enough to show all four plans on the first screen.

It changes no verdict or figure. The engine corrections are a separate task.

After it:

- the plan table gives the right staffing numbers;
- the Evidence tab shows each claim's sources again;
- no internal code appears on the five main tabs;
- the four plans fit in about 400 px at 1024 × 768, with every "ruled out" finding's assumptions still visible;
- nothing on the page claims more than the engine has computed.

## 2. Ground rules

All ground rules in `demonstrator-usability-1.md` section 2 still apply, including the table of wording that must not appear in the plain layer. In particular:

- branch and pull request; no governed paths; no new dependencies;
- no verdict or figure may change (359 needed; 17, 17, 37 and 73 available);
- no figure on screen may be a literal in source;
- every visible string passes `checkRender`;
- views arrange and name values; they never decide what a value means.

**New in this task: assumptions behind a "ruled out" finding may be shortened or shared, never hidden** (JWC §5.3). The reviewer suggested collapsing them. Don't.

## 3. Changes

### Part A. Defects (do these first)

#### A1. Wrong staffing number in the plan table

**Defect:** `renderWhyCell` (`views/src/app.ts`, line 190) subtracts supply from need and labels the result as the need. The page says "Needs 342 more staff… at most 17", when it should say 359. `Misses.target` holds staff needed, not slots. (E-3)

**Fix:** for "Misses", write:

> Needs {target} more staff at today's mix of ages; at most {upperBound} would be available, {target − upperBound} short.

Don't write "at least": 359 uses one age mix, not the leanest.

**Test:** rendering the fixture, the subsidy row contains "Needs 359", "at most 17" and "342 short". No row contains "Needs 342".

#### A2. Evidence tab lost its sources

**Defect:** the new `renderEvidenceTab` shows only ID, strength, validity and cutoff. The old `renderClaims` in `PossibilityMap.ts` also listed sources, which are still in `claims[].dependencies`. (B-2, I-3, SC-3)

**Fix:**

- Each claim record shows its strength and validity in plain words, then a "Sources" list, one item per dependency, each with a plain name first and the code after it. For example: "Quarterly employment by sector (SYN_SEC_LABOR_QTR · EMPL_AVG)".
- Add dataset and rule names to `plain.ts`: `SYN_SEC_LABOR_QTR` "Quarterly employment by sector", `SYN_OCC_WAGE_YR` "Yearly wages by occupation", `SYN_RULE_RATIO` "Staff-to-child ratio rules". Use a fallback for any others.
- Keep each record's `id="claim-…"` anchor.
- Delete the unused `renderClaims` and `renderDependencyEdge` from `PossibilityMap.ts` if nothing else calls them.

**Tests:**

- The Evidence tab lists all three sources of C-001, each with its plain name.
- Every dependency in the fixture has a plain name.

The claim record has no statement of what it claims (JWC §4.4 lists one). Don't add it here. Report it for usability 2.

#### A3. Hard-coded strength and link on the ruled-out card

**Defect:** `renderRuledOutCard` types "Strength: Limit from past staffing records · Validity: Current", and links to `#evidence` rather than the claim. If the claim's status changed, the card wouldn't. (G-3, I-3)

**Fix:** read strength and validity from the claim that the card's figures link to. In the current data that is C-001; use the first claim if the snapshot names none, and report that. Show strength through `plain("strength", …)`. Link to `#claim-{id}`. If validity isn't "Current", show it prominently, never hidden (JWC §5.3).

**Test:** in a copy of the fixture with C-001's validity set to "UnderReassessment", the card shows "Under reassessment".

#### A4. Common ground claims what wasn't computed

**Defect:** the heading "Common ground — what holds under every framing" sits directly under the notice saying the engine hasn't computed per-party results. (L-6, I-5)

**Fix:**

- Retitle it "Possible common ground".
- Add a tag beside the heading: "Entered by hand · not yet computed".
- Rename "Holds under" to "Entered as holding for".
- Add a small reusable tag in `render.ts` with two values: "Computed by the engine" and "Entered by hand". Use "Entered by hand" on common ground, disputes and factor placements. Use nothing elsewhere for now.
- Rewrite `commonGround.description` in `framing-register.yaml`:

> Staffing rules out subsidy only for the legislature's question. This was entered by hand as holding for every party. The engine has not yet checked it against each party's own question.

**Test:** the parties tab contains "Possible common ground" and "Entered by hand", and doesn't contain "holds under every framing".

#### A5. Small presentation defects

- **Red block:** the verdict class is on the table cell (`<td class="verdict-cell verdict-misses">`), so the whole cell fills with red. Put the class on a `<span class="verdict-badge …">` inside the cell. The label text stays.
- **Duplicate description:** show the plan description under the short name only when the two differ.
- **Double full stop:** in "Can't tell yet: …", remove the trailing full stop from each open limit before joining.
- **Plain sector names in conditions:** `CollectiveEngine.scala` prints "3 sectors" and "4 sectors". Name them instead, for example "child care, elder care and disability care workers". This is a text-only core change.

**Tests:** for each defect, plus a check that no verdict-cell `td` carries a `verdict-*` class.

### Part B. Finish what usability 1 asked for

#### B1. Banned-code test on all five main tabs

**Gap:** the test covers only "What can be ruled out", with eleven codes. The task asked for all five main tabs, all IDs and requirement IDs. The live page still shows codes on Plans, Parties, What to watch and Studies: plan IDs, `K-7`, `NAICS`, `SYN_` file names, `CapacityBounded`, `CannotTellYet`, `S2` and snake_case labels such as `provider_viability`.

**Fix the test first, then fix what it finds.** For each of the five tabs, rendered from the fixture with `.technical` blocks removed, fail on:

- any plan, explanation, definition, warning, study, constraint or claim ID (`P-…`, `A-…`, `DEF-…`, `K1-…` to `K5-…`, `RO-…`, `CON-…`, `C-0…`, `EV0…`);
- code-style names (`CapacityBounded`, `DependsOn`, `CannotTellYet`, `HoldsUp`, `swept_not_arbitrated`, `not_yet_swept` and the others in usability 1, 3.3);
- `NAICS`, `SOC`, `SYN_`, `N_min`, `S_max`, `θ`, `CCARE`, `ELDER`, `DISABILITY`, `K12`, `sector-switching-fraction`;
- requirement IDs matching `\b(A|B|C|D|E|F|G|H|I|J|K|L|DR|NF|SC|S)-\d+\b`, allowing "K-12";
- any snake_case word matching `\b[a-z]+_[a-z_]+\b`.

**Where the leaks come from, and the fix for each:**

- **View code** (plan IDs in tables, explanation column headers, sector codes): use `plain()`, with the code in Technical detail.
- **Objective labels** such as `provider_viability`: add plain names to `plain.ts`.
- **Text in `framing-register.yaml`** (placement reasons, dispute descriptions, party questions that cite SOC codes):
  - add an optional `technical` field to each such entry;
  - move the codes and file names into it, and rewrite the main text in plain words;
  - pass `technical` through `FramingRegisterLoader.scala` and `Json.scala`;
  - show it in Technical detail.
  - Don't change meaning: a reason that says a weight isn't identified must still say so.
- **Core-built text** (connected-sector assumption, trigger-card indicators): rewrite in plain words, as in usability 1, 3.4.

The Evidence and Analyst tools tabs stay exempt, but lead with plain names.

### Part C. A compact opening screen

#### C1. Shared assumptions line

Compute the conditions common to every plan, and show them once, directly above the plan table:

> All findings assume: {shared conditions, joined with " · "}

In the current data that is today's mix of ages, ratio rules in force since 2018, 2,500 more staffed places and best growth in any three years, 2020–2024. Each row then shows only its own conditions: which workers count and the pay.

- For "Misses" rows, show the row's own conditions in plain view.
- For other rows, they may sit in a `details` element. Never hide anything on a "Misses" row.
- If the plans share no conditions, show each row's full list, as now.

**Test:** with the fixture, the line holds the four shared conditions, and the subsidy row shows "child care workers only" and "pay of $15.13 an hour" outside any `details`. In a copy where one plan's ratio condition differs, that condition moves into the rows.

#### C2. "Assumptions behind this finding"

Replace every "Holds only if" (table header, details summary, ruled-out card) with "Assumptions behind this finding". The old label reads as a condition for the plan to succeed. Update the glossary if it uses the old label.

#### C3. A two-sentence summary above the table

Build the first sentence from the verdicts and from the results by explanation, as `renderExplanationsTested` already does. For the current data:

> Two plans are ruled out by staffing under both explanations tested so far. One depends on how many workers would move in from other care jobs and schools, and one can't be judged yet because training records are incomplete.

Write counts as words for one to nine. Name no plan in this sentence. Make it read correctly for any mix of verdicts, and test at least three mixes.

The second sentence is a fixed notice, `SCOPE_NOTICE`, defined beside `EXPLANATIONS_NOTICE`:

> These results test staffing only. Other limits, such as rooms, licensing and whether families would use the places, are not yet examined.

Don't write that staffing is "the principal obstacle". Only staffing has been tested, so the page can't rank it against limits it never examined.

#### C4. Warning line

Replace "Before testing:" with "Read these results with {n} cautions:", where n is the number of phrases. Don't use "Important limitations": two cautions are limits of the analysis, and two are effects of the plans.

#### C5. Target size

With A5, C1 and the duplicate-description fix, aim for the four plan rows to total no more than about 400 px at 1024 × 768. Measure each row's rendered height and report it.

### Part D. "What evidence would help"

- Rename the tab "Studies worth funding" to **What evidence would help**. The page ranks studies by the findings they could change; it doesn't weigh their value against their cost.
- Merge study designs and measurement gaps into **one table, sorted by rank.** Add a "Kind" column with "Study" or "Measurement gap". Move the existing "Type" column into Technical detail.
- In "Could change", show the plain plan name and verdict words, for example "Subsidy plus pre-K pay: from Depends on to Misses". Where a study lists nothing, write "Not yet linked to any finding".

**Test:** one table; ranks ascend; every row has a plain "Could change" entry.

## 4. Before opening the pull request

Run every command in `demonstrator-usability-1.md` section 4 and paste the summaries into the report. Then run the core and views locally and check at 1024 × 768:

- [ ] All four plans are visible on the first screen, below the summary and the warning line.
- [ ] Row heights total about 400 px or less (report each).
- [ ] The subsidy row reads "Needs 359 … at most 17 … 342 short".
- [ ] No verdict cell is a solid colour block.
- [ ] "Full claim record" opens C-001 on the Evidence tab, with three named sources.
- [ ] Parties tab: "Possible common ground", tagged "Entered by hand".
- [ ] No code is visible on the five main tabs without opening Technical detail.
- [ ] Verdicts and figures are unchanged.

## 5. Not in this pull request

- Engine corrections: the staffing minimum, using a ceiling as a lower bound, the recruitment pool, exits to pre-K, cost of waiting, the objective sweep, per-party verdicts, the missing explanations
- Separate claim records for need, supply and each verdict, and a claim statement field (usability 2)
- Expandable warnings, the range bar for pre-K pay, the shared-workers diagram (usability 2)
- The switching slider and the staffed-versus-licensed explorer (after the engine corrections; "staff needed for licensed places" needs a definition check first)
- Renaming "What can be ruled out" or "Plans"

## 6. Stop and ask

Stop, open the pull request with what you have, and ask when:

- a change would touch a governed path;
- a verdict or figure changes;
- rewriting fixture text would change its meaning;
- the four rows can't reach about 400 px without hiding a "ruled out" finding's assumptions;
- the summary sentence would need a claim the engine doesn't make.

## 7. Report

Post this on the pull request:

1. **Changes made,** numbered as in section 3, each with the tests that cover it.
2. **For Tim to approve:**
   - the rewritten fixture text (old and new side by side);
   - the new plain names;
   - the tab name "What evidence would help";
   - the summary and scope sentences.
3. **Found but not fixed:** for example, the missing claim statement, and studies ranked above others while linked to no finding (H-2).
4. **Checks:** the command summaries, the page checklist and the row heights.

## 8. After merging (for Tim)

Redeploy both apps, core first (`deploy/fly/README.md`): the fixture, loader and condition text are built into the core image. Then repeat the page checklist on the live site.
