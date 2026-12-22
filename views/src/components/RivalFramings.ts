// View 5: Rival framings — per-party views, common ground, disputes (FR-L, S11).
// Every party's view opens on the illustrative notice, then common ground (L-6).
// Causal disputes show the named discriminating study (L-8).
// Value disputes: "swept_not_arbitrated" = objective sweep ran; "not_yet_swept" = not yet run (L-8).
// Each party gets a "where did my factor go" section (L-7).
// No label differs between parties' views (I-4, L-10).

import { renderWatermark, STANDING_LINE, ILLUSTRATIVE_FRAMINGS_NOTICE, checkRender, renderEntryTag } from "../lib/render.js";
import { plain } from "../lib/plain.js";
import type {
  FramingResult,
  FramingPartyView,
  DisputeEntry,
  FactorPlacementEntry,
  Watermark,
} from "../lib/types.js";

export interface RivalFramingsData {
  framing: FramingResult;
  watermark: Watermark;
}

export function renderRivalFramings(data: RivalFramingsData): string {
  const { framing, watermark } = data;
  const watermarkText = renderWatermark(watermark);

  const commonGroundSection = renderCommonGround(framing);
  const partySections = framing.partyViews.map((pv) => renderPartyView(pv, framing)).join("\n\n");
  const disputeSection = renderDisputes(framing.disputes);

  return `
<article class="view rival-framings" aria-label="Rival framings">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  <div class="illustrative-notice" role="note" aria-label="Illustrative framings notice">
    <p>${escHtml(ILLUSTRATIVE_FRAMINGS_NOTICE)}</p>
  </div>

  ${commonGroundSection}

  <section aria-label="Per-party views">
    <h2>What each party sees</h2>
    ${partySections}
  </section>

  ${disputeSection}

  <footer class="standing-line" role="note">
    <p>${escHtml(STANDING_LINE)}</p>
  </footer>
</article>`.trim();
}

const WARRANT_PLAIN_NAMES: Record<string, string> = {
  CapacityBounded:   "Limit from past staffing records",
  AccountingExcluded: "Limit from arithmetic alone",
  MechanismExcluded:  "Limit set by a rule",
  Directional:        "Direction known, size not",
  Bounds:             "Range known",
  Contested:          "Disputed",
};

const PLACEMENT_PLAIN_NAMES: Record<string, string> = {
  core:                    "in the analysis",
  held_fixed_and_screened: "held fixed: checked, can't change a verdict here",
  connected_system:        "treated as a linked system",
  measurement_gap:         "not measured yet",
  out_of_scope:            "out of scope",
  core_constraint:         "constraint in the analysis core",
};

const PARTY_ROLE_PLAIN_NAMES: Record<string, string> = {
  provider_association: "provider association",
  state_agency:         "state agency",
  family_advocacy:      "family advocacy",
};

function renderCommonGround(fr: FramingResult): string {
  const cg          = fr.commonGround;
  const holdsUnder  = cg.holdsUnder.map(escHtml).join(", ");
  const warrantPlain = WARRANT_PLAIN_NAMES[cg.warrantClass] ?? cg.warrantClass;
  return `
  <section class="common-ground" aria-label="Common ground">
    <h2>Possible common ground ${renderEntryTag("manual")}</h2>
    <p>${escHtml(cg.description)}</p>
    <dl class="common-ground-meta">
      <dt>Warrant</dt><dd>${escHtml(warrantPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(cg.warrantClass)}</details></dd>
      <dt>Entered as holding for</dt><dd>${holdsUnder}</dd>
      <dt>Source scenario</dt><dd><details class="technical"><summary>Technical detail</summary>${escHtml(cg.sourceScenario)}</details></dd>
    </dl>
  </section>`;
}

function renderPartyView(pv: FramingPartyView, fr: FramingResult): string {
  const qCheck = checkRender(pv.questionRestated);
  if (!qCheck.ok) {
    throw new Error(`check_render on party ${pv.partyId} question: ${qCheck.detail}`);
  }

  const objRows = pv.objectives
    .map((o) => {
      const labelPlain = plain("objectiveLabel", o.label);
      const labelCell = labelPlain !== o.label
        ? `${escHtml(labelPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(o.label)}</details>`
        : escHtml(labelPlain);
      const techBlock = o.technical
        ? `<details class="technical"><summary>Technical detail</summary>${escHtml(o.technical)}</details>`
        : "";
      return `<tr><td>${labelCell}</td><td>${escHtml(o.statement)}${techBlock}</td></tr>`;
    })
    .join("\n");

  const myPlacements = fr.factorPlacements.filter((fp) => fp.raisedBy === pv.partyId);
  const placementRows = myPlacements
    .map((fp) => {
      const placementPlain = PLACEMENT_PLAIN_NAMES[fp.placement] ?? fp.placement;
      const techBlock = fp.technical
        ? `<details class="technical"><summary>Technical detail</summary>${escHtml(fp.technical)}</details>`
        : "";
      return `<tr><td>${escHtml(fp.factor)}</td><td class="placement-tag">${escHtml(placementPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(fp.placement)}</details></td><td>${escHtml(fp.reason)}${techBlock}</td></tr>`;
    })
    .join("\n");

  const myDisputes = fr.disputes.filter((d) => d.parties.includes(pv.partyId));
  const disputeLinks = myDisputes
    .map((d) => {
      const labelPlain = plain("disputeLabel", d.label);
      const labelWithTech = labelPlain !== d.label
        ? `${escHtml(labelPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(d.label)}</details>`
        : escHtml(labelPlain);
      return `<li class="dispute-kind-${escHtml(d.kind)}">${labelWithTech} (${escHtml(plain("disputeKind", d.kind))} dispute, state: ${escHtml(renderDisputeState(d.currentState))})</li>`;
    })
    .join("\n");

  const partyRolePlain = PARTY_ROLE_PLAIN_NAMES[pv.partyRole] ?? pv.partyRole;
  return `
    <section class="party-view" aria-label="View: ${escHtml(pv.partyId)}">
      <h3>${escHtml(pv.partyId)} <span class="party-role">${escHtml(partyRolePlain)}</span></h3>

      <section aria-label="Question">
        <h4>Question</h4>
        <p>${escHtml(pv.questionRestated)}${pv.technical ? `<details class="technical"><summary>Technical detail</summary>${escHtml(pv.technical)}</details>` : ""}</p>
      </section>

      <section aria-label="Causal account">
        <h4>Causal account</h4>
        <p><strong>${escHtml(plain("causalAccount", pv.causalAccountLabel))}</strong><details class="technical"><summary>Technical detail</summary>${escHtml(pv.causalAccountLabel)}</details>
        ${pv.causalAccountAdmitted ? '<span class="admitted">admitted</span>' : '<span class="not-admitted">pending admission</span>'}</p>
      </section>

      <section aria-label="Objectives">
        <h4>Objectives</h4>
        <table>
          <thead><tr><th scope="col">Label</th><th scope="col">Statement</th></tr></thead>
          <tbody>${objRows}</tbody>
        </table>
      </section>

      <section aria-label="Where did my factor go (L-7)">
        <h4>Where did my factors go?</h4>
        ${
          myPlacements.length > 0
            ? `<table>
          <thead><tr><th scope="col">Factor</th><th scope="col">Placement</th><th scope="col">Reason</th></tr></thead>
          <tbody>${placementRows}</tbody>
        </table>`
            : `<p class="no-factors">No factors raised by this party.</p>`
        }
      </section>

      ${
        myDisputes.length > 0
          ? `<section aria-label="Disputes involving this party">
        <h4>Disputes involving this party</h4>
        <ul>${disputeLinks}</ul>
      </section>`
          : ""
      }
    </section>`;
}

function renderDisputes(disputes: DisputeEntry[]): string {
  if (disputes.length === 0) return "";
  const rows = disputes.map((d) => {
    const parties  = d.parties.map(escHtml).join(", ");
    const labelPlain = plain("disputeLabel", d.label);
    const labelCell = labelPlain !== d.label
      ? `${escHtml(labelPlain)}<details class="technical"><summary>Technical detail</summary>${escHtml(d.label)}</details>`
      : escHtml(labelPlain);
    const techBlock = d.technical
      ? `<details class="technical"><summary>Technical detail</summary>${escHtml(d.technical)}</details>`
      : "";
    const ro = d.researchOpportunity
      ? `<details class="technical"><summary>Technical detail</summary><span class="ro-link">${escHtml(d.researchOpportunity)}</span></details>`
      : "—";
    return `
    <tr>
      <td class="dispute-kind-${escHtml(d.kind)}">${escHtml(plain("disputeKind", d.kind))}<details class="technical"><summary>Technical detail</summary>${escHtml(d.kind)}</details></td>
      <td>${labelCell}</td>
      <td>${escHtml(parties)}</td>
      <td>${escHtml(d.description)}${techBlock}</td>
      <td class="dispute-state">${escHtml(renderDisputeState(d.currentState))}</td>
      <td>${ro}</td>
    </tr>`;
  });
  return `
  <section class="disputes" aria-label="Disputes between framings">
    <h2>Disputes between framings</h2>
    <table>
      <thead>
        <tr>
          <th scope="col">Kind</th>
          <th scope="col">Label</th>
          <th scope="col">Parties</th>
          <th scope="col">Description</th>
          <th scope="col">State</th>
          <th scope="col">Research opportunity</th>
        </tr>
      </thead>
      <tbody>${rows.join("\n")}</tbody>
    </table>
  </section>`;
}

function renderDisputeState(state: string): string {
  if (state === "not_yet_swept") {
    return "not yet tested: a difference in values, which evidence cannot settle";
  }
  if (state === "swept_not_arbitrated") {
    return "tested, not yet settled";
  }
  if (state === "live") return "open";
  if (state === "resolved") return "resolved";
  return state;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
