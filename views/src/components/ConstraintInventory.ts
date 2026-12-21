// Constraint inventory — cannot vs wont (D-1, D-2, D-5, D-6, S8).
// Shows each constraint with its binding mechanism type and what would relax it.
// Never shows forecast, probability or recommendation text (I-5).

import { STANDING_LINE, renderWatermark } from "../lib/render.js";
import type { ConstraintInventoryEntry, Watermark } from "../lib/types.js";

export interface ConstraintInventoryData {
  entries: ConstraintInventoryEntry[];
  watermark: Watermark;
}

export function renderConstraintInventory(
  data: ConstraintInventoryData
): string {
  const watermarkText = renderWatermark(data.watermark);

  const cannotEntries = data.entries.filter((e) => e.isCannotOrWont === "cannot");
  const wontEntries = data.entries.filter((e) => e.isCannotOrWont === "wont");

  const cannotSection =
    cannotEntries.length > 0
      ? `<section aria-label="Cannot constraints">
      <h3>Cannot — EmpiricalCapacity constraints (D-1)</h3>
      <p class="constraint-note">
        These constraints arise from physical or institutional capacity limits.
        They bind regardless of willingness.
      </p>
      ${cannotEntries.map(renderEntry).join("\n")}
    </section>`
      : "";

  const wontSection =
    wontEntries.length > 0
      ? `<section aria-label="Wont constraints">
      <h3>Won't — InternalGovernance constraints (D-5)</h3>
      <p class="constraint-note">
        These constraints reflect internal governance decisions or preferences.
        They may relax when supply-side conditions change.
      </p>
      ${wontEntries.map(renderEntry).join("\n")}
    </section>`
      : "";

  const empty =
    data.entries.length === 0
      ? `<p class="no-constraints">No constraints recorded for this run.</p>`
      : "";

  return `
<article class="view constraint-inventory" aria-label="Constraint inventory">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <h2>Constraint inventory (D-1, D-5)</h2>
  <p class="constraint-intro">
    Each constraint is classified as "cannot" (empirical capacity limit) or
    "wont" (internal governance choice). The distinction determines which
    interventions are within scope (D-2, D-6).
  </p>

  ${empty}
  ${cannotSection}
  ${wontSection}

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

function renderEntry(e: ConstraintInventoryEntry): string {
  const historicalRange = e.historicalRange
    ? `<dt>Historical range</dt><dd>${escHtml(e.historicalRange)}</dd>`
    : "";

  return `
  <article class="constraint-entry constraint-${escHtml(e.isCannotOrWont)}" aria-label="${escHtml(e.constraintId)}">
    <header class="constraint-header">
      <span class="constraint-id">${escHtml(e.constraintId)}</span>
      <span class="constraint-badge constraint-badge-${escHtml(e.isCannotOrWont)}">${escHtml(e.isCannotOrWont)}</span>
      <span class="mechanism-type">${escHtml(e.bindingMechanismType)}</span>
    </header>
    <dl class="constraint-details">
      <dt>Actor</dt>
      <dd>${escHtml(e.actor)}</dd>
      <dt>Bound quantity</dt>
      <dd>${escHtml(e.boundQuantity)}</dd>
      <dt>Claim ceiling</dt>
      <dd>${escHtml(e.claimCeiling)}</dd>
      ${historicalRange}
      <dt>What relaxes it</dt>
      <dd>${escHtml(e.whatRelaxesIt)}</dd>
      <dt>Cost of loosening the limit</dt>
      <dd>${escHtml(e.relaxationCost)}</dd>
      <dt>Provenance</dt>
      <dd>${escHtml(e.provenance)}</dd>
      <dt>Ratified by</dt>
      <dd>${escHtml(e.ratifiedBy)}</dd>
    </dl>
  </article>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
