// View 1: Possibility map (FR-I-1).
// Shows the verdict, staff floor vs. ceiling, and the standing line.
// No forecasts, no unsupported probabilities, no plan recommendations (I-5).

import {
  renderVerdict,
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import type { SweepResult, Watermark, FathomWarning } from "../lib/types.js";

export interface PossibilityMapData {
  question: string;
  questioner: string;
  sweepResult: SweepResult;
  staffFloor: number;
  staffCeiling: number;
  staffFloorConditions: string[];
  staffCeilingConditions: string[];
  warnings: FathomWarning[];
  watermark: Watermark;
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
        `<span class="warning-badge" role="note" aria-label="${w.type}">${w.type}: ${escHtml(w.description)}</span>`
    )
    .join("\n");

  const conditionList = (items: string[]) =>
    items.map((c) => `<li>${escHtml(c)}</li>`).join("");

  return `
<article class="view possibility-map" aria-label="Possibility map">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <div class="question-box" role="region" aria-label="Question">
    <span class="label">THE QUESTION</span>
    <p class="question-text">${escHtml(data.question)}</p>
    <span class="questioner">Goal and horizon: chosen by ${escHtml(data.questioner)} · stipulated</span>
  </div>

  ${data.warnings.length > 0 ? `<div class="warnings-section" role="region" aria-label="Warnings before testing">${warningBadges}</div>` : ""}

  <section class="verdict-section" aria-labelledby="verdict-heading">
    <div class="verdict-badge ${verdictDisplay.cssClass}">${escHtml(verdictDisplay.label)}</div>
    <h1 id="verdict-heading">${escHtml(verdictDisplay.summary)}</h1>
  </section>

  <section class="staffing-bounds" aria-label="Staffing bounds">
    <div class="bound" aria-label="Staff floor">
      <span class="bound-label">Fewest staff needed (N_min)</span>
      <span class="bound-value">${data.staffFloor.toLocaleString()}</span>
      <ul class="conditions" aria-label="Conditions">${conditionList(data.staffFloorConditions)}</ul>
    </div>
    <div class="bound" aria-label="Staff ceiling">
      <span class="bound-label">Most staff available (S_max)</span>
      <span class="bound-value">${data.staffCeiling.toLocaleString()}</span>
      <ul class="conditions" aria-label="Conditions">${conditionList(data.staffCeilingConditions)}</ul>
    </div>
  </section>

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
