// Connected sectors — shared worker pool across adjacent care sectors (F-1, F-2, F-3, S7).
// Shows which sectors each plan draws from, the shared assumption, and the one study
// that informs all plans.
// Never shows forecast, probability or recommendation text (I-5).

import { STANDING_LINE, renderWatermark } from "../lib/render.js";
import { plain } from "../lib/plain.js";
import type { SharedWorkerPoolInfo, Watermark } from "../lib/types.js";

export interface ConnectedSectorsData {
  info: SharedWorkerPoolInfo;
  watermark: Watermark;
}

export function renderConnectedSectors(data: ConnectedSectorsData): string {
  const { info, watermark } = data;
  const watermarkText = renderWatermark(watermark);

  const sectorBadges = info.sectors
    .map((s) => {
      const sPlain = plain("sector", s);
      const tech = sPlain !== s ? `<details class="technical"><summary>Technical detail</summary>${escHtml(s)}</details>` : "";
      return `<span class="sector-badge">${escHtml(sPlain)}${tech}</span>`;
    })
    .join(" ");

  const planRows = Object.entries(info.sectorsDrawnFrom)
    .map(([planId, sectors]) => {
      const planPlain = plain("plan", planId);
      const planCell = planPlain !== planId
        ? `${escHtml(planPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(planId)}</details>`
        : escHtml(planPlain);
      const sectorList = sectors
        .map((s) => {
          const sp = plain("sector", s);
          return sp !== s ? `${escHtml(sp)}<details class="technical"><summary>Technical detail</summary>${escHtml(s)}</details>` : escHtml(sp);
        })
        .join(", ");
      return `
      <tr>
        <td>${planCell}</td>
        <td>${sectorList}</td>
      </tr>`;
    })
    .join("\n");

  const { sharedStudy } = info;
  const informsPlansText = sharedStudy.informsPlans
    .map((id) => {
      const planPlain = plain("plan", id);
      return planPlain !== id
        ? `${escHtml(planPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(id)}</details>`
        : escHtml(planPlain);
    })
    .join(", ");

  return `
<article class="view connected-sectors" aria-label="Connected sectors and shared worker pool">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <h2>Connected sectors — shared worker pool</h2>

  <section aria-label="Sectors in shared pool">
    <h3>Sectors in this pool</h3>
    <div class="sector-badges">${sectorBadges}</div>
    <p class="shared-assumption">${escHtml(info.sharedAssumption)}</p>
  </section>

  <section aria-label="Sectors drawn from per plan">
    <h3>Sectors drawn from per plan</h3>
    <table class="sector-draw-table" aria-label="Sectors used by each plan">
      <thead>
        <tr>
          <th scope="col">Plan</th>
          <th scope="col">Sectors</th>
        </tr>
      </thead>
      <tbody>
        ${planRows}
      </tbody>
    </table>
    <p class="reach-note">
      Reach for plans that draw from adjacent sectors is limited to child care only —
      adjacent sector workers are competing employers.
      <details class="technical"><summary>Technical detail</summary>NAICS 624410; F-2</details>
    </p>
  </section>

  <section class="shared-study" aria-label="Study that informs all plans">
    <h3>Shared study</h3>
    <dl class="study-details">
      <dt>Question</dt>
      <dd>${escHtml(sharedStudy.question)}<details class="technical"><summary>Technical detail</summary>${escHtml(sharedStudy.studyId)}</details></dd>
      <dt>Informs plans</dt>
      <dd>${informsPlansText}</dd>
      <dt>Indicative cost</dt>
      <dd>${escHtml(sharedStudy.indicativeCost)}</dd>
    </dl>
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
