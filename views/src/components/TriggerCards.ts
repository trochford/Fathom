// View 3: Trigger cards — what to watch (FR-K, FR-I-1, E-4).
// Displays warning trigger cards and DependsOn trigger cards from plans.
// Never shows forecast, probability or recommendation text (I-5).

import {
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import { linkWarningType } from "./Glossary.js";
import type { FathomWarning, TriggerCard, Watermark } from "../lib/types.js";

export interface PlanTriggerCard {
  planId: string;
  planDescription: string;
  triggerCard: TriggerCard;
}

export interface TriggerCardsData {
  warnings: FathomWarning[];
  watermark: Watermark;
  // E-4: DependsOn trigger cards from plan rows
  planTriggerCards?: PlanTriggerCard[];
}

export function renderTriggerCards(data: TriggerCardsData): string {
  const watermarkText = renderWatermark(data.watermark);

  const warningCards = data.warnings
    .map((w) => {
      const check = checkRender(w.description);
      if (!check.ok) {
        throw new Error(`check_render failed on warning ${w.warningId}: ${check.detail}`);
      }
      return renderCard({
        heading: w.type,
        headingHtml: linkWarningType(w.type),
        badge: w.warningId,
        description: w.description,
        triggerCard: w.triggerCard,
        cssClass: "warning-trigger-card",
      });
    })
    .join("\n");

  const dependsOnCards = (data.planTriggerCards ?? [])
    .map((ptc) => {
      return renderCard({
        heading: `Depends on — ${ptc.planId}`,
        badge: ptc.planId,
        description: ptc.planDescription,
        triggerCard: ptc.triggerCard,
        cssClass: "depends-on-trigger-card",
      });
    })
    .join("\n");

  const hasCards =
    data.warnings.length > 0 || (data.planTriggerCards ?? []).length > 0;
  const emptyState = !hasCards
    ? `<p class="no-warnings">No trigger cards raised for this run.</p>`
    : "";

  const warningSection =
    data.warnings.length > 0
      ? `<section aria-label="Warning trigger cards"><h2>Warnings before testing</h2>${warningCards}</section>`
      : "";

  const dependsOnSection =
    (data.planTriggerCards ?? []).length > 0
      ? `<section aria-label="DependsOn trigger cards"><h2>What to watch — unidentified weights (E-4)</h2>${dependsOnCards}</section>`
      : "";

  return `
<article class="view trigger-cards" aria-label="What to watch">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  ${emptyState}
  ${warningSection}
  ${dependsOnSection}

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

function renderCard(opts: {
  heading: string;
  headingHtml?: string;
  badge: string;
  description: string;
  triggerCard: TriggerCard;
  cssClass: string;
}): string {
  const { heading, headingHtml, badge, description, triggerCard, cssClass } = opts;
  return `
  <article class="trigger-card ${escHtml(cssClass)}" aria-label="${escHtml(heading)}">
    <header>
      <span class="warning-type-badge">${headingHtml ?? escHtml(heading)}</span>
      <span class="warning-id">${escHtml(badge)}</span>
    </header>
    <p class="description">${escHtml(description)}</p>
    <dl class="trigger-details">
      <dt>Indicator</dt>
      <dd>${escHtml(triggerCard.indicator)}</dd>
      <dt>Threshold</dt>
      <dd>${escHtml(triggerCard.threshold)}</dd>
      <dt>Review date</dt>
      <dd>${escHtml(triggerCard.reviewDate)}</dd>
      <dt>Rationale</dt>
      <dd>${escHtml(triggerCard.rationale)}</dd>
    </dl>
    ${
      triggerCard.linkedClaimIds.length > 0
        ? `<p class="linked-claims">Linked claims: ${triggerCard.linkedClaimIds.map(escHtml).join(", ")}</p>`
        : ""
    }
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
