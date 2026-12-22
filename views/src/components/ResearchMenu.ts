// View 4: Research menu — studies worth funding (FR-H, H-1, H-2, H-3, S9).
// Shows ranked study designs, awareness/fit distinction, measurement gaps,
// and verdicts that could move. Costs shown when costed (H-2 open decision closed).

import {
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import { plain } from "../lib/plain.js";
import type { ResearchMenuEntry, Watermark } from "../lib/types.js";

export interface ResearchMenuData {
  opportunities: ResearchMenuEntry[];
  watermark: Watermark;
}

export function renderResearchMenu(data: ResearchMenuData): string {
  const watermarkText = renderWatermark(data.watermark);

  const sorted = [...data.opportunities].sort((a, b) => a.rank - b.rank);
  const allRows = sorted.map((e) => encodeEntry(e)).join("\n");

  const tableSection =
    data.opportunities.length > 0
      ? `
  <section aria-label="Research and measurement">
    <h2>What evidence would help</h2>
    <table>
      <thead>
        <tr>
          <th scope="col">Rank</th>
          <th scope="col">Kind</th>
          <th scope="col">Concept</th>
          <th scope="col">Could change</th>
          <th scope="col">Indicative cost</th>
          <th scope="col">Duration (months)</th>
        </tr>
      </thead>
      <tbody>
        ${allRows}
      </tbody>
    </table>
  </section>`
      : `<section aria-label="Research and measurement"><p class="no-studies">No research opportunities recorded.</p></section>`;

  return `
<article class="view research-menu" aria-label="Research menu">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  ${tableSection}

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

const VERDICT_PLAIN_LABELS: Record<string, string> = {
  HoldsUp:       "Holds up",
  Misses:        "Misses",
  DependsOn:     "Depends on",
  CannotTellYet: "Cannot tell yet",
};

function encodeEntry(e: ResearchMenuEntry): string {
  const conceptCheck = checkRender(e.concept);
  if (!conceptCheck.ok) {
    throw new Error(`check_render on entry ${e.id}: ${conceptCheck.detail}`);
  }
  const kindLabel = e.isMeasurementGap ? "Measurement gap" : "Study";
  const typeLabel = e.isMeasurementGap ? "measurement gap" : (e.awarenessOrFit ?? "—");
  const costCell =
    e.indicativeCostRange !== null
      ? escHtml(e.indicativeCostRange)
      : "<span class='not-costed'>Not yet costed</span>";
  const movesText =
    e.verdicsCouldMove.length > 0
      ? e.verdicsCouldMove
          .map((vm) => {
            const planName  = plain("plan", vm.planId);
            const fromPlain = VERDICT_PLAIN_LABELS[vm.from] ?? vm.from;
            const toPlain   = VERDICT_PLAIN_LABELS[vm.to]   ?? vm.to;
            return `${escHtml(planName)}: from ${escHtml(fromPlain)} to ${escHtml(toPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(vm.planId)} · ${escHtml(vm.from)}→${escHtml(vm.to)}</details>`;
          })
          .join("; ")
      : "Not yet linked to any finding";
  return `
    <tr>
      <td>${e.rank}</td>
      <td class="study-kind">${escHtml(kindLabel)}<details class="technical"><summary>Technical detail</summary>${escHtml(typeLabel)}</details></td>
      <td>${escHtml(e.concept)}</td>
      <td class="verdict-moves">${movesText}</td>
      <td>${costCell}</td>
      <td>${e.durationMonths}</td>
    </tr>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
