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
      <h3>Can't: capacity limits</h3>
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
      <h3>Looks like a preference, may be a limit</h3>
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

  <h2>Limits on providers and families</h2>
  <p class="constraint-intro">
    Each constraint is classified as "cannot" (a capacity limit) or
    "wont" (a governance choice). The distinction determines which
    interventions are within scope.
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
    ? `<dt>Historical range</dt><dd><details class="technical"><summary>Technical detail</summary>${escHtml(e.historicalRange)}</details></dd>`
    : "";

  return `
  <article class="constraint-entry constraint-${escHtml(e.isCannotOrWont)}" aria-label="${escHtml(e.constraintId)}">
    <header class="constraint-header">
      <span class="constraint-id"><details class="technical"><summary>Technical detail</summary>${escHtml(e.constraintId)}</details></span>
      <span class="constraint-badge constraint-badge-${escHtml(e.isCannotOrWont)}">${escHtml(e.isCannotOrWont)}</span>
      <span class="mechanism-type"><details class="technical"><summary>Technical detail</summary>${escHtml(e.bindingMechanismType)}</details></span>
    </header>
    <dl class="constraint-details">
      <dt>Actor</dt>
      <dd>${escHtml(e.actor)}</dd>
      <dt>Bound quantity</dt>
      <dd>${escHtml(e.boundQuantity)}</dd>
      <dt>Claim ceiling</dt>
      <dd><details class="technical"><summary>Technical detail</summary>${escHtml(e.claimCeiling)}</details></dd>
      ${historicalRange}
      <dt>What relaxes it</dt>
      <dd>${escHtml(e.whatRelaxesIt)}</dd>
      <dt>Cost</dt>
      <dd>${escHtml(e.relaxationCost)}</dd>
      <dt>Provenance</dt>
      <dd><details class="technical"><summary>Technical detail</summary>${escHtml(e.provenance)}</details></dd>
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
