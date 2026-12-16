// View 4: Research menu — studies worth funding (FR-H, FR-I-1).
// Shows measurement gaps and indicative study costs where available.
// Costs are shown only when ratified (H-3, open decision).

import {
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import type { ResearchOpportunity, Watermark } from "../lib/types.js";

export interface StudyEntry {
  opportunity: ResearchOpportunity;
  indicativeCostRange: string | null;  // null = not yet costed (open decision)
  linkedClaimIds: string[];
}

export interface ResearchMenuData {
  studies: StudyEntry[];
  watermark: Watermark;
}

export function renderResearchMenu(data: ResearchMenuData): string {
  const watermarkText = renderWatermark(data.watermark);

  const rows = data.studies
    .map((s) => {
      const conceptCheck = checkRender(s.opportunity.concept);
      if (!conceptCheck.ok) {
        throw new Error(`check_render on gap ${s.opportunity.gapId}: ${conceptCheck.detail}`);
      }
      const costCell =
        s.indicativeCostRange !== null
          ? escHtml(s.indicativeCostRange)
          : "<span class='not-costed'>Not yet costed</span>";
      return `
    <tr>
      <td>${escHtml(s.opportunity.concept)}</td>
      <td>${escHtml(s.opportunity.expectedTable ?? "—")}</td>
      <td>${escHtml(s.opportunity.reason ?? "—")}</td>
      <td>${costCell}</td>
    </tr>`;
    })
    .join("\n");

  const emptyState =
    data.studies.length === 0
      ? `<p class="no-gaps">No measurement gaps recorded.</p>`
      : "";

  return `
<article class="view research-menu" aria-label="Studies worth funding">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <section aria-label="Research opportunities">
    <h2>Measurement gaps — studies that would reduce open limits</h2>
    ${emptyState}
    ${
      data.studies.length > 0
        ? `
    <table>
      <thead>
        <tr>
          <th scope="col">Concept not measured</th>
          <th scope="col">Expected in</th>
          <th scope="col">Why it matters</th>
          <th scope="col">Indicative cost</th>
        </tr>
      </thead>
      <tbody>
        ${rows}
      </tbody>
    </table>`
        : ""
    }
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
