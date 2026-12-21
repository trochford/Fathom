// View 1: Possibility map (FR-I-1).
// Shows the verdict, staff floor vs. ceiling, measurement definitions (S1),
// claim click-through (I-3, B-2, SC-3), and the standing line.
// No forecasts, no unsupported probabilities, no plan recommendations (I-5).

import {
  renderVerdict,
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import { linkTerm, linkVerdict, linkWarningType, linkWarrantState, linkProvenance } from "./Glossary.js";
import type {
  SweepResult,
  Watermark,
  FathomWarning,
  ClaimRecord,
  MeasurementDefResult,
} from "../lib/types.js";

export interface PossibilityMapData {
  question: string;
  questioner: string;
  sweepResult: SweepResult;
  staffFloor: number;
  staffCeiling: number;
  staffFloorConditions: string[];
  staffCeilingConditions: string[];
  baselinePlanId?: string;
  baselinePlanDescription?: string;
  warnings: FathomWarning[];
  watermark: Watermark;
  // SC-3: claim click-through (I-3, B-2)
  claims?: ClaimRecord[];
  // S1: measurement definitions side by side (A-2)
  measurementDefs?: MeasurementDefResult[];
}

export function renderPossibilityMap(data: PossibilityMapData): string {
  const verdictDisplay = renderVerdict(data.sweepResult.verdict);
  const watermarkText = renderWatermark(data.watermark);

  // Enforce check_render on the question text (I-5).
  const qCheck = checkRender(data.question);
  if (!qCheck.ok) {
    throw new Error(`check_render failed on question: ${qCheck.detail}`);
  }

  const warningBadges = data.warnings
    .map(
      (w) =>
        `<span class="warning-badge" role="note" aria-label="${escHtml(w.type)}">${linkWarningType(w.type)}: ${escHtml(w.description)}</span>`
    )
    .join("\n");

  const conditionList = (items: string[]) =>
    items.map((c) => `<li>${escHtml(c)}</li>`).join("");

  // SC-3 step 1: floor/ceiling values link to their claim record (I-3, B-2).
  // Claim C-001 covers both bounds (see RunEngine.scala claims).
  const claimLink = (val: number, claimId: string): string =>
    `<a class="claim-link" href="#claim-${escHtml(claimId)}" title="Trace to claim ${escHtml(claimId)}">${val.toLocaleString()}</a>`;

  const floorValueHtml =
    (data.claims ?? []).length > 0
      ? claimLink(data.staffFloor, "C-001")
      : data.staffFloor.toLocaleString();
  const ceilValueHtml =
    (data.claims ?? []).length > 0
      ? claimLink(data.staffCeiling, "C-001")
      : data.staffCeiling.toLocaleString();

  // S1: measurement definitions side by side
  const measurementDefsHtml =
    (data.measurementDefs ?? []).length > 0
      ? renderMeasurementDefs(data.measurementDefs!)
      : "";

  // SC-3 step 2: claim records section
  const claimsHtml =
    (data.claims ?? []).length > 0
      ? renderClaims(data.claims!)
      : "";

  return `
<article class="view possibility-map" aria-label="Possibility map">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <div class="question-box" role="region" aria-label="Question">
    <span class="label">THE QUESTION</span>
    <p class="question-text">${escHtml(data.question)}</p>
    <span class="questioner">Goal and horizon: chosen by ${escHtml(data.questioner)} · <span class="provenance-badge">${linkProvenance("stipulated")}</span></span>
  </div>

  ${data.warnings.length > 0 ? `<div class="warnings-section" role="region" aria-label="Warnings before testing">${warningBadges}</div>` : ""}

  <section class="verdict-section" aria-labelledby="verdict-heading">
    ${data.baselinePlanDescription
      ? `<p class="baseline-plan-label"><span class="label">PLAN TESTED</span> ${escHtml(data.baselinePlanDescription)}</p>`
      : ""}
    <div class="verdict-badge ${verdictDisplay.cssClass}">${linkVerdict(verdictDisplay.label)}</div>
    <h1 id="verdict-heading">${escHtml(verdictDisplay.summary)}</h1>
  </section>

  <section class="staffing-bounds" aria-label="Staffing bounds">
    <div class="bound" aria-label="Staff floor">
      <span class="bound-label">${linkTerm("g-staffing-floor", "Fewest staff needed (N_min)")} <span class="provenance-badge">${linkProvenance("measured")}</span></span>
      <span class="bound-value">${floorValueHtml}</span>
      <ul class="conditions" aria-label="Conditions">${conditionList(data.staffFloorConditions)}</ul>
    </div>
    <div class="bound" aria-label="Staff ceiling">
      <span class="bound-label">${linkTerm("g-staffing-ceiling", "Most staff available (S_max)")} <span class="provenance-badge">${linkProvenance("measured")}</span></span>
      <span class="bound-value">${ceilValueHtml}</span>
      <ul class="conditions" aria-label="Conditions">${conditionList(data.staffCeilingConditions)}</ul>
    </div>
  </section>

  ${measurementDefsHtml}

  ${claimsHtml}

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

function ratificationLabel(d: MeasurementDefResult): string {
  if (!d.ratifiedBy || d.ratifiedBy === "PENDING" || !d.ratifiedAt) {
    return "PENDING ratification";
  }
  return `Ratified ${d.ratifiedAt} by ${d.ratifiedBy}`;
}

// S1: render measurement definitions comparison (A-2)
function renderMeasurementDefs(defs: MeasurementDefResult[]): string {
  const rows = defs
    .map(
      (d) => {
        const vd = renderVerdict(d.verdictForWagePlan);
        return `
      <tr>
        <td><strong>${escHtml(d.definitionId)}</strong><br/><span class="def-label">${escHtml(d.outcomeLabel)}</span><br/><span class="def-ratification">${escHtml(ratificationLabel(d))}</span></td>
        <td>${d.floor.toLocaleString()}</td>
        <td><span class="verdict-badge ${vd.cssClass}">${escHtml(vd.label)}</span></td>
        <td class="threshold-note">${escHtml(d.thresholdNote)}</td>
      </tr>`;
      }
    )
    .join("");

  return `
<section class="measurement-defs" aria-label="Measurement definitions side by side">
  <h2>Measurement definitions (A-2)</h2>
  <p class="def-note">The choice of definition changes the floor.</p>
  <table>
    <thead>
      <tr>
        <th scope="col">Definition</th>
        <th scope="col">Floor (N_min)</th>
        <th scope="col">P-PARITY verdict</th>
        <th scope="col">Threshold note</th>
      </tr>
    </thead>
    <tbody>${rows}</tbody>
  </table>
</section>`;
}

function renderDependencyEdge(e: import("../lib/types.js").DependencyEdge): string {
  switch (e.type) {
    case "measurement":
      return `${escHtml(e.datasetId ?? "")} · ${escHtml(e.fieldId ?? "")}`;
    case "rule":
      return `${escHtml(e.ruleDocId ?? "")} §${escHtml(e.ruleSection ?? "")}`;
    case "assumption":
      return `assumption: ${escHtml(e.assumptionId ?? "")}`;
    case "account":
      return `account: ${escHtml(e.accountId ?? "")}`;
    case "claim":
      return `claim: ${escHtml(e.claimId ?? "")}`;
    default:
      return escHtml(e.type);
  }
}

// SC-3 step 2: render claim records with source links (I-3, B-2)
function renderClaims(claims: ClaimRecord[]): string {
  const items = claims
    .map((c) => {
      const deps = c.dependencies?.dependsOn ?? [];
      const depsHtml =
        deps.length > 0
          ? `<ul class="claim-deps" aria-label="Sources">${deps.map((d) => `<li>${renderDependencyEdge(d)}</li>`).join("")}</ul>`
          : "";
      return `
    <li id="claim-${escHtml(c.claimId)}" class="claim-record" aria-label="Claim ${escHtml(c.claimId)}">
      <span class="claim-id">${escHtml(c.claimId)}</span>
      <span class="claim-warrant">warrant: ${linkWarrantState(c.warrantState)}</span>
      <span class="claim-validity">validity: ${escHtml(c.validityState)}</span>
      <span class="claim-cutoff">evidence cutoff: ${escHtml(c.evidenceCutoff)}</span>
      ${depsHtml}
    </li>`;
    })
    .join("");

  return `
<section class="claims-pane" aria-label="Claim records">
  <h2>Claim records (SC-3 step 2)</h2>
  <p class="claims-note">Each figure above links to the claim that bounds it. The claim links to source measurements (step 3).</p>
  <ul class="claims-list">${items}</ul>
</section>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
