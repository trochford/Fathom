// View 3: Trigger cards — what to watch (FR-K, FR-I-1, E-4).
// Displays warning trigger cards and DependsOn trigger cards from plans.
// Never shows forecast, probability or recommendation text (I-5).

import {
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import { plain } from "../lib/plain.js";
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

  const WARNING_PLAIN_NAMES: Record<string, string> = {
    OutOfRange:        "Beyond past experience",
    SharedPool:        "Shared workers",
    ChoiceSetChange:   "New options for workers",
    HiddenAttribute:   "Not measured, not zero",
    ResponderHeldFixed: "Others may respond",
  };

  const warningCards = data.warnings
    .map((w) => {
      const check = checkRender(w.description);
      if (!check.ok) {
        throw new Error(`check_render failed on warning ${w.warningId}: ${check.detail}`);
      }
      const plainName = WARNING_PLAIN_NAMES[w.type] ?? w.type;
      const planSuffix =
        w.informsPlans.length > 0
          ? ` — ${w.informsPlans.map((p) => plain("plan", p)).join(", ")}`
          : "";
      const heading = `${plainName}${planSuffix}`;
      return renderCard({
        heading,
        headingHtml: `${escHtml(plainName)}${escHtml(planSuffix)}`,
        headingTechnical: `${linkWarningType(w.type)} · ${escHtml(w.warningId)}`,
        badge: "",
        description: w.description,
        triggerCard: w.triggerCard,
        cssClass: "warning-trigger-card",
      });
    })
    .join("\n");

  const dependsOnCards = (data.planTriggerCards ?? [])
    .map((ptc) => {
      const planPlain = plain("plan", ptc.planId);
      const headingText = `Depends on — ${planPlain}`;
      const headingHtml = `Depends on — ${escHtml(planPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(ptc.planId)}</details>`;
      return renderCard({
        heading: headingText,
        headingHtml,
        badge: "",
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
      ? `<section aria-label="DependsOn trigger cards"><h2>What to watch — unidentified weights</h2>${dependsOnCards}</section>`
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
  headingTechnical?: string;
  badge: string;
  description: string;
  triggerCard: TriggerCard;
  cssClass: string;
}): string {
  const { heading, headingHtml, headingTechnical, badge, description, triggerCard, cssClass } = opts;
  const techHeading = headingTechnical
    ? `<details class="technical"><summary>Technical detail</summary>${headingTechnical}</details>`
    : "";
  const badgeHtml = badge
    ? `<details class="technical"><summary>Technical detail</summary><span class="warning-id">${escHtml(badge)}</span></details>`
    : "";
  return `
  <article class="trigger-card ${escHtml(cssClass)}" aria-label="${escHtml(heading)}">
    <header>
      <span class="warning-type-badge">${headingHtml ?? escHtml(heading)}${techHeading}</span>
      ${badgeHtml}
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
      <dd><details class="technical"><summary>Technical detail</summary>${escHtml(triggerCard.rationale)}</details></dd>
    </dl>
    ${
      triggerCard.linkedClaimIds.length > 0
        ? `<p class="linked-claims"><details class="technical"><summary>Technical detail</summary>Linked claims: ${triggerCard.linkedClaimIds.map(escHtml).join(", ")}</details></p>`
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
