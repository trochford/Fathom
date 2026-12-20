// Change event panel — fire an event from SYN_CHG_EVENT.txt; show claims
// under reassessment and their dependency paths (G-1, G-2, G-3, S6).
// Never shows forecast, probability or recommendation text (I-5).

import { STANDING_LINE, renderWatermark } from "../lib/render.js";
import type {
  ClaimReassessment,
  EventFireResult,
  Watermark,
} from "../lib/types.js";

export interface ChangeEventPanelData {
  watermark: Watermark;
  apiBase: string;
}

const KNOWN_EVENT_IDS = [
  "EV00000001",
  "EV00000002",
  "EV00000003",
  "EV00000004",
  "EV00000005",
  "EV00000006",
];

export function renderChangeEventPanel(data: ChangeEventPanelData): string {
  const watermarkText = renderWatermark(data.watermark);
  const options = KNOWN_EVENT_IDS.map(
    (id) => `<option value="${escHtml(id)}">${escHtml(id)}</option>`
  ).join("\n        ");

  return `
<article class="view change-event-panel" aria-label="Change event monitor">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <h2>Fire a change event (G-2, S6)</h2>
  <p class="event-description">
    Select a change event from the synthetic event register (SYN_CHG_EVENT.txt).
    Claims that subscribe to the event type move to UnderReassessment (G-2).
    The dependency path for each affected claim is shown below (G-1).
    Warrant state is kept separate from validity state (G-3).
  </p>

  <form class="event-form" id="event-fire-form" aria-label="Fire event form">
    <div class="form-row">
      <label for="event-id-select">Event ID</label>
      <select id="event-id-select" name="eventId" required aria-required="true">
        <option value="">— select —</option>
        ${options}
      </select>
    </div>
    <button type="submit" class="event-submit">Fire event</button>
  </form>

  <div id="event-fire-result" class="event-fire-result" aria-live="polite"></div>

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

export function renderEventFireResult(r: EventFireResult): string {
  const affected = r.affectedClaims
    .map((c) => renderReassessmentRow(c))
    .join("\n");
  const unaffected =
    r.unaffectedClaims.length > 0
      ? `<p class="unaffected-claims">Unaffected: ${r.unaffectedClaims.map(escHtml).join(", ")}</p>`
      : "";

  return `
<section class="event-result" aria-label="Event fire result for ${escHtml(r.eventId)}">
  <h3>Event: ${escHtml(r.eventId)} — ${escHtml(r.eventType)}</h3>
  <p class="event-fired-desc">${escHtml(r.description)}</p>
  <p class="event-fired-at">Fired at: ${escHtml(r.firedAt)}</p>
  ${
    r.affectedClaims.length > 0
      ? `<h4>Claims under reassessment (${r.affectedClaims.length})</h4>
  <ul class="reassessment-list" aria-label="Claims moved to UnderReassessment">
    ${affected}
  </ul>`
      : `<p class="no-affected">No claims affected by this event.</p>`
  }
  ${unaffected}
</section>`.trim();
}

function renderReassessmentRow(c: ClaimReassessment): string {
  const path =
    c.dependencyPath.length > 0
      ? `<ol class="dep-path" aria-label="Dependency path for ${escHtml(c.claimId)}">${c.dependencyPath.map((p) => `<li>${escHtml(p)}</li>`).join("")}</ol>`
      : `<p class="no-path">No dependency path recorded.</p>`;

  return `
    <li class="reassessment-item">
      <strong>${escHtml(c.claimId)}</strong>
      <dl class="claim-states">
        <dt>Warrant</dt><dd>${escHtml(c.warrantState)}</dd>
        <dt>Validity</dt><dd class="validity-under-reassessment">${escHtml(c.validityState)}</dd>
      </dl>
      <details>
        <summary>Dependency path (G-1)</summary>
        ${path}
      </details>
    </li>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
