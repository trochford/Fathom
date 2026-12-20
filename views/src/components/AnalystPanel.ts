// Analyst panel — add an account and see per-plan verdict changes (C-3, C-4, S5).
// Sends POST /rerun; shows "unchanged / changed / now-open" per plan.
// Never shows forecast, probability or recommendation text (I-5).

import { STANDING_LINE, renderWatermark } from "../lib/render.js";
import type {
  RerunResult,
  RerunVerdictChange,
  Watermark,
} from "../lib/types.js";

export interface AnalystPanelData {
  watermark: Watermark;
  apiBase: string;
}

export function renderAnalystPanel(data: AnalystPanelData): string {
  const watermarkText = renderWatermark(data.watermark);
  return `
<article class="view analyst-panel" aria-label="Analyst controls">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <h2>Add an account (C-3)</h2>
  <p class="analyst-description">
    Enter a new account ID and description. The engine reruns with this account
    added (zero supply, zero ceiling). Verdict changes per plan are shown below.
  </p>

  <form class="analyst-form" id="analyst-rerun-form" aria-label="Add account form">
    <div class="form-row">
      <label for="analyst-account-id">Account ID</label>
      <input
        type="text"
        id="analyst-account-id"
        name="accountId"
        placeholder="A-NEW-ACCOUNT"
        required
        aria-required="true"
      />
    </div>
    <div class="form-row">
      <label for="analyst-description">Description</label>
      <input
        type="text"
        id="analyst-description"
        name="description"
        placeholder="Describe what this account measures"
        required
        aria-required="true"
      />
    </div>
    <button type="submit" class="analyst-submit">Rerun</button>
  </form>

  <div id="analyst-rerun-result" class="analyst-rerun-result" aria-live="polite"></div>

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

export function renderRerunResult(r: RerunResult): string {
  const rows = r.changes
    .map((c) => renderChangeRow(c))
    .join("\n");
  return `
<section class="rerun-result" aria-label="Rerun result for ${escHtml(r.addedAccountId)}">
  <h3>Rerun: ${escHtml(r.addedAccountId)}</h3>
  <p class="rerun-desc">${escHtml(r.addedAccountDescription)}</p>
  <p class="rerun-time">Rerun time: ${r.rerunTimeMs} ms</p>
  <table class="rerun-table" aria-label="Verdict changes after adding account">
    <thead>
      <tr>
        <th scope="col">Plan</th>
        <th scope="col">Before</th>
        <th scope="col">After</th>
        <th scope="col">Status</th>
      </tr>
    </thead>
    <tbody>
      ${rows}
    </tbody>
  </table>
</section>`.trim();
}

function renderChangeRow(c: RerunVerdictChange): string {
  const statusClass = `rerun-status-${escHtml(c.status)}`;
  return `
      <tr>
        <td>${escHtml(c.planId)}</td>
        <td>${escHtml(verdictLabel(c.before))}</td>
        <td>${escHtml(verdictLabel(c.after))}</td>
        <td class="${statusClass}">${escHtml(c.status)}</td>
      </tr>`;
}

function verdictLabel(v: RerunVerdictChange["before"]): string {
  switch (v.type) {
    case "HoldsUp":
      return "HoldsUp";
    case "Misses":
      return `Misses (ceiling ${v.upperBound} < target ${v.target})`;
    case "DependsOn":
      return `DependsOn(${v.variable})`;
    case "CannotTellYet":
      return `CannotTellYet (${v.openLimits.length} open limit${v.openLimits.length !== 1 ? "s" : ""})`;
  }
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
