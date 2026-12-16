// View 2: Option screen — plans × explanations (FR-I-1).
// Shows each plan's verdict and warrant state.
// No forecasts, no plan recommendations (I-5).

import {
  renderVerdict,
  renderWarrantState,
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import type { Plan, Verdict, WarrantState, Watermark } from "../lib/types.js";

export interface PlanRow {
  plan: Plan;
  verdict: Verdict;
  warrantState: WarrantState;
  reachStatement: string;    // must pass check_render
  conditions: string[];
}

export interface OptionScreenData {
  plans: PlanRow[];
  watermark: Watermark;
}

export function renderOptionScreen(data: OptionScreenData): string {
  const watermarkText = renderWatermark(data.watermark);

  const rows = data.plans
    .map((pr) => {
      const check = checkRender(pr.reachStatement);
      if (!check.ok) {
        throw new Error(`check_render failed on plan ${pr.plan.planId}: ${check.detail}`);
      }
      const vd = renderVerdict(pr.verdict);
      return `
    <tr>
      <td>${escHtml(pr.plan.description)}</td>
      <td><span class="verdict-badge ${vd.cssClass}">${escHtml(vd.label)}</span></td>
      <td>${escHtml(renderWarrantState(pr.warrantState))}</td>
      <td>${escHtml(pr.reachStatement)}</td>
    </tr>`;
    })
    .join("\n");

  return `
<article class="view option-screen" aria-label="Plans">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <section aria-label="Plan comparison table">
    <table>
      <thead>
        <tr>
          <th scope="col">Plan</th>
          <th scope="col">Verdict</th>
          <th scope="col">Warrant</th>
          <th scope="col">Reach</th>
        </tr>
      </thead>
      <tbody>
        ${rows}
      </tbody>
    </table>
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
