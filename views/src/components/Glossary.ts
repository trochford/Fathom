// Glossary — shown at the foot of every view (I-2).
// Terms link from views via dotted underline.

export interface GlossaryTerm {
  id: string;    // e.g. "g-accounting"
  term: string;
  definition: string;
}

export const GLOSSARY_TERMS: GlossaryTerm[] = [
  { id: "g-accounting", term: "Accounting bound", definition: "A limit derived from arithmetic alone — ratio rules times slot counts. It does not depend on a behavioural assumption or an estimated parameter." },
  { id: "g-capacity", term: "Capacity bound", definition: "A limit derived from observed or recorded capacity, such as the most staff a sector has ever supplied. It depends on the data, not an estimation model." },
  { id: "g-claim-record", term: "Claim record", definition: "The full trace for one claim: its content, warrant state, validity state, evidence cutoff, the routines that produced it, and links to the measurements and rules it depends on." },
  { id: "g-cutoff", term: "Evidence cutoff", definition: "The date after which no new data were included in this analysis. Claims based on data newer than the cutoff are not part of this run." },
  { id: "g-manifest", term: "Assumptions list", definition: "The binding manifest: the question, objective set, decision horizon, target unit, actors, held-fixed systems and interface variables that frame this analysis. Version-controlled." },
  { id: "g-synthetic", term: "Synthetic data", definition: "All records in this demonstrator are machine-generated. No real person, provider, family or worker is represented." },
  { id: "g-stipulated", term: "Stipulated", definition: "A value chosen and recorded by a named person as a premise for the analysis. It is not estimated from data." },
  { id: "g-measured", term: "Measured", definition: "A value read from a data record. The source file, record and field are traceable in three steps." },
  { id: "g-elicited", term: "Elicited", definition: "A value reported by a respondent — a survey answer or interview response." },
  { id: "g-estimated", term: "Estimated", definition: "A value inferred by a statistical model from data. The model and its recovery report are part of the claim record." },
  { id: "g-assumed", term: "Assumed", definition: "A value held fixed for the analysis without data support. Its sensitivity is swept." },
  { id: "g-imported", term: "Imported", definition: "A value from an external source not controlled by this analysis, such as a commercial data vendor." },
  { id: "g-verdict", term: "Verdict", definition: "One of four conclusions: Holds up, Misses, Depends on, or Cannot tell yet. No verdict is a recommendation of which plan to adopt." },
  { id: "g-holds-up", term: "Holds up", definition: "The plan meets the target in every tested account, scenario, measurement definition, weight range and objective weighting." },
  { id: "g-misses", term: "Misses", definition: "The plan's upper bound falls below the target in every tested cell. The gap is not closed by any swept weight or scenario." },
  { id: "g-depends-on", term: "Depends on", definition: "Some tested cells hold, some miss. The verdict depends on the value of a named variable — a quantity the records cannot pin down." },
  { id: "g-cannot-tell-yet", term: "Cannot tell yet", definition: "Open limits prevent a verdict. One or more factors whose weight the records cannot identify would need to be resolved first." },
  { id: "g-warrant", term: "Warrant state", definition: "How strongly the claim is supported: accounting identity, capacity bound, mechanism excluded, bounded range, directional, or contested." },
  { id: "g-validity", term: "Validity state", definition: "Whether the claim is still current: Current, Aging, Under reassessment, or Stale. Automatically updated when a subscribed change event fires." },
  { id: "g-trigger-card", term: "Trigger card", definition: "An indicator, threshold, review date and rationale attached to each second-order warning. It tells reviewers what to watch and when to revisit." },
  { id: "g-warning", term: "Warning", definition: "A second-order concern raised before the verdict: choice-set change, hidden attribute, out-of-range input, responder held fixed, or shared worker pool." },
  { id: "g-choice-set", term: "Choice set", definition: "The set of options available to an actor. If a plan changes the choice set, the change is computed and flagged before the verdict." },
  { id: "g-hidden-attribute", term: "Hidden attribute", definition: "A job or care attribute that is not measured in the data. A plan that claims to close a gap on such an attribute gets a warning; the gap is never estimated." },
  { id: "g-shared-pool", term: "Shared worker pool", definition: "Care workers counted across child care, elder care, disability care and public pre-K. A plan drawing from more than one sector of the pool gets a capacity-bounded warning." },
  { id: "g-staffing-gap", term: "Staffing gap", definition: "The difference between N_min (fewest staff the plan needs) and S_max (most staff the sector could supply). The gap is an accounting result, not a forecast." },
  { id: "g-horizon", term: "Decision horizon", definition: "The time window chosen by the questioner. All accounts and scenarios are evaluated within this window." },
  { id: "g-account", term: "Account", definition: "One competing explanation for a gap or outcome. The option screen tests each account independently and shows verdicts as columns." },
  { id: "g-scenario", term: "Scenario", definition: "A set of held-fixed assumptions about the world. The plan is tested against each scenario independently." },
  { id: "g-explanation", term: "Explanation", definition: "One reason offered for why child care is scarce or inaccessible. Each explanation is an account; claims about it are tested against the same evidence and given the same label for every audience." },
  { id: "g-framing", term: "Framing", definition: "A decomposition submitted by one party: observations, question, accounts, objectives, levers and factors. All framings are recorded; none is privileged." },
  { id: "g-measurement-gap", term: "Measurement gap", definition: "A concept relevant to the analysis that the available data do not capture. Each gap is a research opportunity." },
  { id: "g-definition-choice", term: "Definition choice", definition: "A mapping decision made when converting extract data to core tables. Each choice is stipulated, ratified by a named analyst, and recorded with alternatives." },
  { id: "g-provenance", term: "Provenance", definition: "The class of a value: Stipulated, Measured, Elicited, Estimated, Assumed, or Imported. Every value in the analysis carries one." },
  { id: "g-crosswalk", term: "Crosswalk", definition: "A versioned YAML file that maps a state's extract layout to the state-neutral core tables. One crosswalk per state layout version." },
  { id: "g-synthetic-flag", term: "Synthetic flag", definition: "A marker on every record and every output indicating that the data are machine-generated. No step may drop it." },
  { id: "g-fingerprint", term: "Fingerprint", definition: "A cryptographic hash of a file or component version, recorded with every output so the exact code that produced it can be identified." },
  { id: "g-reach", term: "Reach statement", definition: "The scope and conditions under which a 'holds up' verdict applies. It describes what the evidence covers, not what will happen." },
  { id: "g-staffing-floor", term: "Staff floor (N_min)", definition: "The fewest workers the target could need under the ratio rules, whatever mix of ages is served. It uses center rules; home-based care needs more staff per child." },
  { id: "g-staffing-ceiling", term: "Staff ceiling (S_max)", definition: "The maximum number of workers the sector could supply, computed as: sum over worker pools of the maximum headcount across historical years at the proposed wage." },
  { id: "g-accounting-excluded", term: "Accounting excluded", definition: "The strongest claim an accounting identity can support: a plan is ruled out because the arithmetic alone shows it cannot work." },
  { id: "g-capacity-bounded", term: "Capacity bounded", definition: "A claim supported by observed or recorded capacity: a plan is ruled out because the most the sector has ever supplied is still below what the plan needs." },
  { id: "g-mechanism-excluded", term: "Mechanism excluded", definition: "A claim supported by an external rule or authority: a plan is ruled out because a binding mechanism prevents it." },
  { id: "g-directional", term: "Directional", definition: "A claim supported by a professional norm or convention: the direction of an effect is known but its size is not." },
  { id: "g-contested", term: "Contested", definition: "A claim that is disputed between parties. The dispute is recorded; no value is used until it is resolved." },
  { id: "g-no-forecast", term: "No forecast", definition: "Fathom does not produce forecasts. Its verdicts describe what the evidence can and cannot rule out, not what will happen." },
  { id: "g-no-recommendation", term: "No recommendation", definition: "Fathom does not recommend which plan to adopt. It tests plans against a questioner's stated goal and reports what the evidence can distinguish." },
  { id: "g-adm-bound", term: "Admissibility bound", definition: "The floor on the warrant state a claim must have before it can be used in a verdict. Set by the type of question and the account." },
  { id: "g-unidentified-weight", term: "Unidentified weight", definition: "A factor whose magnitude the records cannot pin down. Its value is swept over a range; the range itself must be traceable. It is never estimated." },
  { id: "g-rival-framing", term: "Rival framing", definition: "An alternative decomposition submitted by a party. All rival framings are recorded in the framing register and arbitrated before the verdict." },
  { id: "g-arbitration", term: "Arbitration", definition: "The process of deciding where each raised factor goes in the analysis: in an account, a scenario, deferred, or out of scope. Decided by a named person." },
];

// ── Term-linking helpers ───────────────────────────────────────────────────
// Return a <span class="term"> that the tooltip JS in app.ts will pick up.
// Use these in place of escHtml() wherever a hard-coded label maps to a glossary entry.

export function linkTerm(id: string, displayText?: string): string {
  const term = GLOSSARY_TERMS.find((t) => t.id === id);
  const text = displayText ?? term?.term ?? id;
  return `<span class="term" data-term-id="${escHtml(id)}" tabindex="0">${escHtml(text)}</span>`;
}

const VERDICT_TERM_IDS: Record<string, string> = {
  "Holds up":        "g-holds-up",
  "Misses":          "g-misses",
  "Depends on":      "g-depends-on",
  "Cannot tell yet": "g-cannot-tell-yet",
};

export function linkVerdict(label: string): string {
  const id = VERDICT_TERM_IDS[label];
  return id ? linkTerm(id, label) : escHtml(label);
}

const WARNING_TERM_IDS: Record<string, string> = {
  ChoiceSetChange:    "g-choice-set",
  HiddenAttribute:    "g-hidden-attribute",
  OutOfRange:         "g-warning",
  ResponderHeldFixed: "g-warning",
  SharedPool:         "g-shared-pool",
};

export function linkWarningType(type: string): string {
  const id = WARNING_TERM_IDS[type];
  return id ? linkTerm(id, type) : escHtml(type);
}

// [termId, display label]
const WARRANT_ENTRIES: Record<string, [string, string]> = {
  AccountingExcluded: ["g-accounting-excluded", "Accounting identity"],
  CapacityBounded:    ["g-capacity-bounded",    "Capacity bounded"],
  MechanismExcluded:  ["g-mechanism-excluded",  "Mechanism excluded"],
  Bounds:             ["g-warrant",              "Bounded range"],
  Directional:        ["g-directional",          "Directional"],
  Contested:          ["g-contested",            "Contested"],
};

export function linkWarrantState(state: string): string {
  const entry = WARRANT_ENTRIES[state];
  if (!entry) return escHtml(state);
  return linkTerm(entry[0], entry[1]);
}

const PROVENANCE_TERM_IDS: Record<string, string> = {
  stipulated: "g-stipulated",
  measured:   "g-measured",
  elicited:   "g-elicited",
  estimated:  "g-estimated",
  assumed:    "g-assumed",
  imported:   "g-imported",
};

export function linkProvenance(text: string): string {
  const id = PROVENANCE_TERM_IDS[text.toLowerCase()];
  return id ? linkTerm(id, text) : escHtml(text);
}

export function renderGlossary(terms: GlossaryTerm[]): string {
  const items = terms
    .map(
      (t) =>
        `<dt id="${escHtml(t.id)}">${escHtml(t.term)}</dt><dd>${escHtml(t.definition)}</dd>`
    )
    .join("\n");
  return `
<section class="glossary" id="glossary" aria-label="Glossary">
  <h2>Glossary</h2>
  <dl>${items}</dl>
</section>`.trim();
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
