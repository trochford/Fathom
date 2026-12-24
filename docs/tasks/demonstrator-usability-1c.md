# Task: demonstrator usability, pull request 1c (visible defects and the tests that catch them)

*Instructions for Claude Code. Repository: `trochford/fathom`. Written against commit `d876591` (2026-12-24). Suggested location in the repo: `docs/tasks/demonstrator-usability-1c.md`.*

**Kickoff prompt to paste:**

> Read `docs/tasks/demonstrator-usability-1c.md`, then `docs/tasks/demonstrator-usability-1.md`, and `CLAUDE.md`. Make the changes on one branch, `fix/demonstrator-usability-1c`, and open one pull request to main. Don't push to main and don't deploy. Finish with the report described at the bottom of the task file, and stop if anything in "Stop and ask" applies.

---

## 1. Goal

A fifth review of the live site found defects that pull requests #16 and #18 introduced or left in place. All of them are about how the page looks or behaves, and none is caught by the current tests, which check the HTML as text.

This pull request:

- fixes those defects;
- adds tests that would have caught each one;
- makes a check of the page in a browser part of every pull request.

It is deliberately small. It changes no verdict, figure, layout or wording beyond what is listed here. Everything else from the fifth review waits for the next task.

## 2. Ground rules

All ground rules in `demonstrator-usability-1.md` section 2 apply. In particular:

- branch and pull request; no governed paths; no new dependencies;
- no verdict or figure may change (359 needed; 17, 17, 37 and 73 available);
- views arrange and name values, and never decide what a value means.

This task touches only `views/` and `docs/tasks/`. If a fix seems to need a core change, stop and ask.

## 3. Changes

### D1. Verdict labels are invisible on the opening tab

**Defect:** in the plan table, each verdict label is drawn in the same colour as its badge background, so "Misses", "Depends on" and "Cannot tell yet" can't be read. The cause is `views/src/app.ts`, line 309:

```html
<span class="verdict-badge ${vd.cssClass}" style="color:${vd.color}">
```

`vd.color` is the badge's background colour. Pull request #18 moved the class onto the badge but kept the inline colour.

**Fix:**

- Remove the inline `style` from the badge. `.verdict-badge` in `style.css` already sets white text.
- Check every other place that renders a verdict badge (`PossibilityMap.ts`, `OptionScreen.ts`) for the same pattern.
- If nothing else uses `VerdictDisplay.color`, remove the field; otherwise leave it and say where it is used.

**Tests:**

- No element with class `verdict-badge` in any tab's HTML carries a `style` attribute.
- **Contrast:** read `views/src/style.css`. For each `.verdict-*` background colour, compute the contrast ratio against the `.verdict-badge` text colour, using the WCAG formula. Each must be at least 4.5:1. Write the formula as a small helper in the test; don't add a library.

### D2. "Full claim record" doesn't open the claim

**Defect:** the link points to `#claim-C-001`, but `getRoute` returns `ruled-out` for any hash it doesn't know. The Evidence tab stays hidden and nothing seems to happen. Usability 1 (section 3.5) asked for claim links to open Evidence and scroll to the claim.

**Fix:**

- In `getRoute`, return `evidence` for any hash starting with `claim-`.
- In `main()`, after rendering (on load and on `hashchange`), if the hash starts with `claim-`:
  - scroll that row into view;
  - give it a class `claim-highlight` with a visible background;
  - move keyboard focus to it (add `tabindex="-1"` to claim rows).
- Add a link at the top of the Evidence tab: "Back to the finding". It goes back if the visitor came from another tab (`history.length > 1` and the referrer is this page), and otherwise to `#ruled-out`.

**Tests:**

- `getRoute("#claim-C-001")` returns `"evidence"`.
- `renderApp(fixture, getRoute("#claim-C-001"))` shows the Evidence tab without `hidden`, and it contains the row `id="claim-C-001"` with `tabindex="-1"`.
- The opening tab's "Full claim record" link points to an ID that exists in the Evidence tab.

### D3. The two bars look the same

**Defect:** on the subsidy card, the bars for 359 and 17 both look like plain grey tracks. The HTML uses `bar-fill`, `bar-needed` and `bar-available`, but `style.css` defines `.bar`, `.bar-need` and `.bar-avail`. None of the classes in use has a colour.

**Fix:**

- Use one set of names: rename the CSS rules to `.bar-fill`, `.bar-needed` and `.bar-available`.
- Remove the old rules if nothing else uses them.
- Check the 17 bar is visible at 5% width. Give `.bar-fill` a small minimum width, such as 3px, so a small non-zero value never disappears.

**Test (catches this whole kind of defect):** collect every class used in the rendered HTML of the five main tabs and the Evidence tab. For each class beginning with `bar-`, `verdict-`, `claim-` or `tab-`, check that `style.css` has a rule for it. Fail with the list of missing classes.

### D4. Evidence shows file codes, and hides the claim

**Defect:** each source on the Evidence tab is shown by its file code, such as `SYN_SEC_LABOR_QTR`, because `plain.ts` has no names for datasets or rules. The claim ID, the one thing a visitor arriving from a link looks for, is hidden inside Technical detail.

**Fix:**

- Add `DATASET_NAMES` and `RULE_NAMES` to `plain.ts`, registered in `ALL_DICTS` as `dataset` and `rule`:
  - `SYN_SEC_LABOR_QTR`: Quarterly employment by sector
  - `SYN_OCC_WAGE_YR`: Yearly wages by occupation
  - `SYN_RULE_RATIO`: Staff-to-child ratio rules
  - Use the same style for any other dataset in the fixture.
- In `renderEvidenceTab`, show each source as its plain name, with the code and field or section in Technical detail.
- Show the claim ID in plain view, as the first column. The Evidence tab is exempt from the banned-code test.

**Tests:**

- The Evidence tab contains all three plain source names for C-001.
- "C-001" appears outside any `details` element.
- Every dataset and rule ID in the fixture's claim dependencies has a plain name.

### D5. "Add an explanation" doesn't say it adds a placeholder

**Defect:** the Analyst tools tab says the engine reruns "with this account added (zero supply, zero ceiling)". Usability 1 (section 3.7) asked for a plain notice that this shows how a rerun works and doesn't test the explanation.

**Fix:** in `AnalystPanel.ts`, replace that sentence with:

> This adds a placeholder explanation with no supply. It shows how a rerun works; it doesn't test the explanation. Verdict changes per plan are shown below.

Remove "(C-3)" from the heading.

**Test:** the Analyst tools tab contains "placeholder" and not "zero supply".

### D6. Disclosure controls look disabled

**Defect:** "Technical detail" and "Assumptions behind this finding…" are grey (#888) with no marker, so they look like disabled text.

**Fix in `style.css`:**

- Give `details summary` a link colour, such as the tab colour `#1a3a6a`, an underline on hover, and the default disclosure triangle. Don't hide the triangle.
- Keep the technical text inside small and grey. Only the summary changes.
- Make sure the summary has a visible focus outline for keyboard users.

**Test:** `style.css` sets a colour on `details summary` other than #888, and sets no `list-style: none` on it.

## 4. A browser check in every pull request

The usability 1 and 1b task files asked for a check of the page in a browser. These defects suggest it wasn't done, or couldn't be.

1. Run every command in `demonstrator-usability-1.md` section 4, and paste the summaries into the report.
2. Run the core and views locally. Open the page in a browser at 1024 × 768 and check:
   - [ ] The four verdict labels in the plan table can be read.
   - [ ] The two bars differ visibly in length.
   - [ ] "Full claim record" opens Evidence with C-001 highlighted; "Back to the finding" returns.
   - [ ] Evidence shows three named sources and the claim ID.
   - [ ] Disclosure controls look clickable.
   - [ ] Verdicts and figures are unchanged.
3. **Attach screenshots** of the opening tab and the Evidence tab. If you can't open a browser or take screenshots, say so plainly at the top of the report, so Tim knows to do this check himself before merging.

Also add a section to `docs/tasks/README.md`, creating the file if needed, titled **Every pull request that changes views**. It should require the browser check and screenshots above. It is not a governed path.

## 5. Not in this pull request

These come from the fifth review and wait for the next task:

- compacting the page furniture so all four plans show on the first screen;
- the count row and short summary;
- "342 staff short" per row;
- the Plans tab's column names and per-plan agreement;
- splitting What to watch into limits now and what could change a finding;
- claim statements;
- event descriptions and renaming Analyst tools.

The engine corrections and interactive explorers are separate.

## 6. Stop and ask

Stop, open the pull request with what you have, and ask when:

- a fix would need a change outside `views/` or `docs/tasks/`;
- a verdict or figure changes;
- a verdict colour fails the 4.5:1 contrast test. Propose a darker colour; don't change it silently.

## 7. Report

Post this on the pull request:

1. **Whether you could check the page in a browser.** First line.
2. **Changes made,** numbered D1 to D6, each with the tests that cover it.
3. **Checks:** the command summaries and the browser checklist, with screenshots.
4. **Found but not fixed:** anything else that looks or behaves wrongly in the browser.

## 8. After merging (for Tim)

Redeploy the views app (`deploy/fly/README.md`). The core is unchanged. Then repeat the browser checklist on the live site.
