// View 3: Trigger cards — what to watch (FR-K, FR-I-1).
// Displays each warning's trigger card before the verdict is shown.
// Never shows forecast, probability or recommendation text (I-5).

import {
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import type { FathomWarning, Watermark } from "../lib/types.js";

export interface TriggerCardsData {
  warnings: FathomWarning[];
  watermark: Watermark;
}

export function renderTriggerCards(data: TriggerCardsData): string {
  const watermarkText = renderWatermark(data.watermark);

  const cards = data.warnings
    .map((w) => {
      const check = checkRender(w.description);
      if (!check.ok) {
        throw new Error(`check_render failed on warning ${w.warningId}: ${check.detail}`);
      }
      return `
    <article class="trigger-card" aria-label="${escHtml(w.type)}">
      <header>
        <span class="warning-type-badge">${escHtml(w.type)}</span>
        <span class="warning-id">${escHtml(w.warningId)}</span>
      </header>
      <p class="description">${escHtml(w.description)}</p>
      <dl class="trigger-details">
        <dt>Indicator</dt>
        <dd>${escHtml(w.triggerCard.indicator)}</dd>
        <dt>Threshold</dt>
        <dd>${escHtml(w.triggerCard.threshold)}</dd>
        <dt>Review date</dt>
        <dd>${escHtml(w.triggerCard.reviewDate)}</dd>
        <dt>Rationale</dt>
        <dd>${escHtml(w.triggerCard.rationale)}</dd>
      </dl>
      ${
        w.triggerCard.linkedClaimIds.length > 0
          ? `<p class="linked-claims">Linked claims: ${w.triggerCard.linkedClaimIds.map(escHtml).join(", ")}</p>`
          : ""
      }
    </article>`;
    })
    .join("\n");

  const emptyState =
    data.warnings.length === 0
      ? `<p class="no-warnings">No warnings raised for this plan.</p>`
      : "";

  return `
<article class="view trigger-cards" aria-label="What to watch">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <section aria-label="Trigger cards">
    <h2>Warnings raised before testing</h2>
    ${emptyState}
    ${cards}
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
