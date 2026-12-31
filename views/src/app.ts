// App shell — fetches /snapshot, validates syntheticFlag, renders all views.
// Views never construct core types (C0, root CLAUDE.md boundaries).
// renderApp is a pure function; main() does side-effects.

import type { LedgerSnapshot } from "./lib/ledger.js";
import { renderOptionScreen, type PlanRow, type OptionScreenData } from "./components/OptionScreen.js";
import { renderTriggerCards, type TriggerCardsData, type PlanTriggerCard } from "./components/TriggerCards.js";
import { renderResearchMenu, type ResearchMenuData } from "./components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "./components/Glossary.js";
import { renderAnalystPanel, renderRerunResult } from "./components/AnalystPanel.js";
import { renderChangeEventPanel, renderEventFireResult } from "./components/ChangeEventPanel.js";
import { renderConnectedSectors, type ConnectedSectorsData } from "./components/ConnectedSectors.js";
import { renderConstraintInventory, type ConstraintInventoryData } from "./components/ConstraintInventory.js";
import { renderRivalFramings, type RivalFramingsData } from "./components/RivalFramings.js";
import {
  renderVerdict,
  renderWatermark,
  STANDING_LINE,
  EXPLANATIONS_NOTICE,
  SCOPE_NOTICE,
} from "./lib/render.js";
import { plain } from "./lib/plain.js";
import type {
  MeasurementDefResult,
  SharedWorkerPoolInfo,
  ConstraintInventoryEntry,
  RerunResult,
  EventFireResult,
  ResearchMenuEntry,
  FramingResult,
  Verdict,
  Watermark,
  ClaimRecord,
} from "./lib/types.js";

export type Route =
  | "ruled-out"
  | "plans"
  | "parties"
  | "watch"
  | "studies"
  | "evidence"
  | "analyst"
  | "glossary";

const VALID_ROUTES: Route[] = [
  "ruled-out",
  "plans",
  "parties",
  "watch",
  "studies",
  "evidence",
  "analyst",
  "glossary",
];

export function getRoute(hash: string): Route {
  const h = hash.startsWith("#") ? hash.slice(1) : hash;
  if (h.startsWith("claim-")) return "evidence";
  return (VALID_ROUTES.includes(h as Route) ? h : "ruled-out") as Route;
}

interface PossibilityMapPayload {
  question: string;
  questioner: string;
  staffFloor: number;
  staffFloorTodayMix?: number;
  staffCeiling: number;
  staffFloorConditions: string[];
  staffCeilingConditions: string[];
  baselinePlanId?: string;
  baselinePlanDescription?: string;
  targetSlots?: number;
  horizonYears?: number;
}

export interface DemoSnapshot extends LedgerSnapshot {
  possibilityMap: PossibilityMapPayload;
  measurementDefinitions?: MeasurementDefResult[];
  optionScreen: { plans: PlanRow[] };
  researchMenu: { opportunities: ResearchMenuEntry[] };
  connectedSectors?: SharedWorkerPoolInfo;
  constraintInventory?: ConstraintInventoryEntry[];
  framingResult?: FramingResult | null;
}

// ── HTML helpers ──────────────────────────────────────────────────────────────

function esc(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function watermarkBar(w: Watermark): string {
  return `<div class="watermark-bar" role="note">${esc(renderWatermark(w))}</div>`;
}

function standingLine(): string {
  return `<p class="standing-line">${esc(STANDING_LINE)}</p>`;
}

// ── Tab structure ─────────────────────────────────────────────────────────────

const TAB_DEFS: { route: Route; label: string; secondary?: boolean }[] = [
  { route: "ruled-out", label: "What can be ruled out" },
  { route: "plans", label: "Plans" },
  { route: "parties", label: "Where parties agree and differ" },
  { route: "watch", label: "What to watch" },
  { route: "studies", label: "What evidence would help" },
  { route: "evidence", label: "Evidence", secondary: true },
  { route: "analyst", label: "Analyst tools", secondary: true },
  { route: "glossary", label: "Glossary", secondary: true },
];

function renderTabBar(active: Route): string {
  const primary = TAB_DEFS.filter((t) => !t.secondary);
  const secondary = TAB_DEFS.filter((t) => t.secondary);
  const makeTab = (t: { route: Route; label: string }) => {
    const isCurrent = t.route === active;
    return `<a href="#${t.route}" class="tab-link${isCurrent ? " tab-active" : ""}" role="link"${isCurrent ? ' aria-current="page"' : ""}>${esc(t.label)}</a>`;
  };
  return `<nav class="tab-bar" aria-label="Page sections">
  <div class="tab-bar-primary">${primary.map(makeTab).join("\n  ")}</div>
  <div class="tab-bar-secondary">${secondary.map(makeTab).join("\n  ")}</div>
</nav>`;
}

function pageHeader(): string {
  return `<header class="page-header">
  <span class="page-title">Fathom · Synthetic state · Child care</span>
  <span class="page-note">Everyone sees the same findings and labels at the same time</span>
</header>`;
}

// ── Warning line (3.6) ────────────────────────────────────────────────────────

function buildWarningLine(plans: PlanRow[]): string {
  const byType = new Map<string, Set<string>>();
  for (const pr of plans) {
    for (const w of pr.warnings ?? []) {
      if (!byType.has(w.type)) byType.set(w.type, new Set());
      byType.get(w.type)!.add(pr.plan.planId);
    }
  }
  if (byType.size === 0) return "";

  const phrases: string[] = [];

  const outOfRange = byType.get("OutOfRange");
  if (outOfRange) {
    const n = outOfRange.size;
    phrases.push(
      `${n === 1 ? "one plan goes" : `${n} plans go`} beyond any child care pay in the records`,
    );
  }

  const sharedPool = byType.get("SharedPool");
  if (sharedPool) {
    const n = sharedPool.size;
    phrases.push(
      `${n === 1 ? "one draws on" : `${n} draw on`} workers other sectors also need`,
    );
  }

  const choiceSet = byType.get("ChoiceSetChange");
  if (choiceSet) {
    const names = [...choiceSet].map((id) => plain("plan", id));
    phrases.push(`${names.map(esc).join(", ")}: credential opens more job options for workers`);
  }

  const hidden = byType.get("HiddenAttribute");
  if (hidden) {
    phrases.push("hours, calendar and workload are not measured");
  }

  const responder = byType.get("ResponderHeldFixed");
  if (responder) {
    phrases.push("others may respond to the plan");
  }

  const count = byType.size;
  const countWords = ["zero","one","two","three","four","five","six","seven","eight","nine"];
  const countWord = countWords[count] ?? String(count);
  return `Read these results with ${countWord} caution${count === 1 ? "" : "s"}: ${phrases.join(" · ")}. Details in Plans.`;
}

// ── Why column (3.6 plan table) ───────────────────────────────────────────────

function renderWhyCell(verdict: Verdict, staffFloorTodayMix?: number): string {
  switch (verdict.type) {
    case "HoldsUp":
      return `Staffing no longer rules it out. Reach: ${esc(verdict.reach)}.`;
    case "Misses": {
      const gap = verdict.target - verdict.upperBound;
      let text = `Needs at least ${verdict.target.toLocaleString()} more staff, whatever ages are served; at most ${verdict.upperBound.toLocaleString()} would be available, so at least ${gap.toLocaleString()} short.`;
      if (staffFloorTodayMix !== undefined) {
        const todayGap = staffFloorTodayMix - verdict.upperBound;
        text += ` At today's mix of ages: ${staffFloorTodayMix.toLocaleString()} needed, ${todayGap.toLocaleString()} short.`;
      }
      return text;
    }
    case "DependsOn": {
      const lo = Math.round(verdict.range[0] * 100);
      const hi = Math.round(verdict.range[1] * 100);
      return (
        `Depends on how many workers in elder care and disability care would move into child care ` +
        `(tested from ${lo}% to ${hi}%). The records can't say. ` +
        `Even if enough did, that only removes staffing as an obstacle.`
      );
    }
    case "CannotTellYet": {
      const limitsText = verdict.openLimits
        .map((l) => { const s = esc(l); return s.endsWith(".") ? s.slice(0, -1) : s; })
        .join("; ");
      return `Can't tell yet: ${limitsText}.`;
    }
  }
}

// ── Opening screen (3.6) ──────────────────────────────────────────────────────

function computeSharedConditions(plans: PlanRow[]): string[] {
  if (plans.length === 0) return [];
  const allSets = plans.map((pr) => new Set(pr.conditions));
  return [...allSets[0]!].filter((c) => allSets.every((s) => s.has(c)));
}

function buildVerdictSummary(plans: PlanRow[]): string {
  const missedBoth = plans.filter((pr) => {
    const ar = pr.accountResults ?? [];
    const pay = ar.find((a) => a.accountId === "A-WORKFORCE-PAY");
    const beyond = ar.find((a) => a.accountId === "A-WORKFORCE-BEYOND-PAY");
    if (pay && beyond) return pay.verdict.type === "Misses" && beyond.verdict.type === "Misses";
    return pr.verdict.type === "Misses";
  }).length;
  const dependsOn = plans.filter((pr) => pr.verdict.type === "DependsOn").length;
  const cannotTell = plans.filter((pr) => pr.verdict.type === "CannotTellYet").length;
  const holdsUp = plans.filter((pr) => pr.verdict.type === "HoldsUp").length;
  const nums = ["zero","one","two","three","four","five","six","seven","eight","nine"];
  const word = (n: number) => nums[n] ?? String(n);
  const lines: string[] = [];
  if (missedBoth > 0) {
    const w = word(missedBoth);
    lines.push(`${w.charAt(0).toUpperCase() + w.slice(1)} ${missedBoth === 1 ? "plan is" : "plans are"} ruled out by staffing under both explanations tested so far.`);
  }
  const rest: string[] = [];
  if (dependsOn > 0) rest.push(dependsOn === 1
    ? "one depends on how many workers would move in from elder care and disability care"
    : `${word(dependsOn)} depend on how many workers would move in from elder care and disability care`);
  if (cannotTell > 0) rest.push(cannotTell === 1
    ? "one can't be judged yet because training records are incomplete"
    : `${word(cannotTell)} can't be judged yet because training records are incomplete`);
  if (holdsUp > 0) rest.push(holdsUp === 1 ? "one holds up" : `${word(holdsUp)} hold up`);
  if (rest.length > 0) {
    const last = rest[rest.length - 1]!;
    const before = rest.slice(0, -1);
    const joined = before.length > 0 ? `${before.join(", ")}, and ${last}` : last;
    lines.push(`${joined.charAt(0).toUpperCase() + joined.slice(1)}.`);
  }
  return lines.join(" ");
}

function renderOpeningScreen(data: DemoSnapshot): string {
  const pm = data.possibilityMap;
  const plans = data.optionScreen.plans;
  const claims: ClaimRecord[] = data.claims ?? [];
  const targetSlots = pm.targetSlots ?? 2500;
  const horizonYears = pm.horizonYears ?? 3;

  // 1. The question
  const questionHtml = `<section class="question-section">
  <p class="question-text">${esc(pm.question)}</p>
  <p class="question-meta">Goal and horizon chosen by: ${esc(pm.questioner)} <span class="badge-stipulated">stipulated</span></p>
</section>`;

  // 2. Warning line (before any verdict)
  const warnText = buildWarningLine(plans);
  const warnHtml = warnText
    ? `<div class="warning-line" role="note">${esc(warnText)}</div>`
    : "";

  // 3. Shared conditions (C1) + verdict summary (C3) + scope notice (C3)
  const sharedConds = computeSharedConditions(plans);
  const sharedLine = sharedConds.length > 0
    ? `<div class="shared-assumption-line" role="note">All findings assume: ${sharedConds.map(esc).join(" · ")}</div>`
    : "";
  const verdictSummary = buildVerdictSummary(plans);
  const introHtml = `<div class="verdict-intro" role="note">
  ${verdictSummary ? `<p class="verdict-summary">${verdictSummary}</p>` : ""}
  <p class="scope-notice">${esc(SCOPE_NOTICE)}</p>
</div>`;

  // 4. Plan table
  const planRows = plans
    .map((pr) => {
      const vd = renderVerdict(pr.verdict);
      const isMisses = pr.verdict.type === "Misses";
      const plainName = plain("plan", pr.plan.planId);
      const nameCell = pr.plan.description !== plainName
        ? `<strong>${esc(plainName)}</strong><br><small>${esc(pr.plan.description)}</small>`
        : `<strong>${esc(plainName)}</strong>`;
      const ownConditions = pr.conditions.filter((c) => !sharedConds.includes(c));
      const conditionsHtml = ownConditions.length
        ? ownConditions.map((c) => `<li>${esc(c)}</li>`).join("")
        : "<li>None beyond the shared assumptions.</li>";
      // Conditions on "Misses" rows must never be collapsed (3.3, JWC §5.3)
      const conditionsBlock = isMisses
        ? `<ul class="conditions-list">${conditionsHtml}</ul>`
        : `<details class="technical"><summary>Assumptions behind this finding…</summary><ul class="conditions-list">${conditionsHtml}</ul></details>`;
      return `<tr>
  <td class="plan-name-cell">${nameCell}</td>
  <td class="verdict-cell">
    <span class="verdict-badge ${vd.cssClass}">${esc(vd.label)}</span>
  </td>
  <td class="why-cell">${renderWhyCell(pr.verdict, pm.staffFloorTodayMix)}</td>
  <td class="conditions-cell">${conditionsBlock}</td>
</tr>`;
    })
    .join("\n");

  const planTableHtml = `<section class="plan-table-section">
  <h2>Plans</h2>
  ${sharedLine}
  <table class="plan-table">
    <thead><tr>
      <th>Plan</th><th>Finding</th><th>Why</th><th>Assumptions behind this finding</th>
    </tr></thead>
    <tbody>${planRows}</tbody>
  </table>
</section>`;

  // 5. Ruled-out card for the baseline plan (P-SUBSIDY)
  const baselineId = pm.baselinePlanId ?? "P-SUBSIDY";
  const baseline = plans.find((p) => p.plan.planId === baselineId);
  const ruledOutHtml = baseline
    ? renderRuledOutCard(baseline, pm.staffFloor, pm.staffCeiling, targetSlots, horizonYears, claims, pm.staffFloorTodayMix)
    : "";

  // 5. What counts as a place
  const mdHtml = renderMeasurementDefs(data.measurementDefinitions ?? []);

  // 6. Explanations tested
  const explHtml = renderExplanationsTested(plans);

  return [questionHtml, warnHtml, introHtml, planTableHtml, ruledOutHtml, mdHtml, explHtml]
    .filter(Boolean)
    .join("\n\n");
}

function renderRuledOutCard(
  plan: PlanRow,
  staffFloor: number,
  staffCeiling: number,
  targetSlots: number,
  horizonYears: number,
  claims: ClaimRecord[],
  staffFloorTodayMix?: number,
): string {
  const hasToday = staffFloorTodayMix !== undefined;
  const scale = Math.max(staffFloor, hasToday ? staffFloorTodayMix! : staffFloor, staffCeiling);
  const pctNeeded = scale > 0 ? Math.round((staffFloor / scale) * 100) : 100;
  const pctAvail = scale > 0 ? Math.round((staffCeiling / scale) * 100) : 0;
  const conditionsHtml = plan.conditions.map((c) => `<li>${esc(c)}</li>`).join("");
  const planName = esc(plain("plan", plan.plan.planId));
  // A3: find backing claim for strength/validity
  const backingClaim = claims.length > 0 ? claims[0] : null;
  const strengthText = backingClaim
    ? esc(plain("strength", backingClaim.warrantState))
    : "Limit from past staffing records";
  const validityText = backingClaim
    ? esc(plain("validity", backingClaim.validityState) ?? backingClaim.validityState)
    : "Current";
  const claimHref = backingClaim ? `#claim-${esc(backingClaim.claimId)}` : "#evidence";
  const validityNote = backingClaim && backingClaim.validityState !== "Current"
    ? ` <span class="validity-note">${validityText}</span>`
    : "";
  const minGap = staffFloor - staffCeiling;
  const gapLine = hasToday
    ? `Short by at least ${minGap.toLocaleString()} staff; ${(staffFloorTodayMix! - staffCeiling).toLocaleString()} at today's mix of ages.`
    : `Short by at least ${minGap.toLocaleString()} staff.`;
  const todayBar = hasToday
    ? `<div class="bar-row">
      <span class="bar-label">Staff needed at today's mix of ages · for illustration</span>
      <div class="bar-track">
        <div class="bar-fill bar-today" style="width:100%"></div>
      </div>
      <span class="bar-value">${staffFloorTodayMix!.toLocaleString()}</span>
    </div>`
    : "";
  return `<section class="ruled-out-card">
  <h2>${planName} cannot reach ${targetSlots.toLocaleString()} more staffed places in ${horizonYears} years</h2>
  <p>The most staff the best past growth could add is below the fewest this target could need, whatever ages are served. This holds under both explanations tested so far.</p>
  <div class="bar-chart" aria-label="Staff needed versus staff available">
    <div class="bar-row">
      <span class="bar-label">Fewest staff needed · any mix of ages, center ratio rules</span>
      <div class="bar-track">
        <div class="bar-fill bar-needed" style="width:${pctNeeded}%"></div>
      </div>
      <span class="bar-value">${staffFloor.toLocaleString()}</span>
    </div>
    ${todayBar}
    <div class="bar-row">
      <span class="bar-label">Most staff available · best growth in any three years, at proposed pay</span>
      <div class="bar-track">
        <div class="bar-fill bar-available" style="width:${pctAvail}%"></div>
      </div>
      <span class="bar-value">${staffCeiling.toLocaleString()}</span>
    </div>
    <p class="bar-gap">${gapLine}</p>
  </div>
  <div class="conditions-panel">
    <strong>Assumptions behind this finding:</strong>
    <ul class="conditions-list">${conditionsHtml}</ul>
    <p class="strength-line">Strength: ${strengthText}${validityNote}</p>
    <a href="${claimHref}" class="claim-link">Full claim record</a>
  </div>
</section>`;
}

function renderMeasurementDefs(defs: MeasurementDefResult[]): string {
  if (!defs.length) return "";
  const rows = defs
    .map((d) => {
      const vd = renderVerdict(d.verdictForWagePlan);
      const ratifiedLine =
        d.ratifiedBy && d.ratifiedAt
          ? `Ratified ${esc(d.ratifiedAt)} by ${esc(d.ratifiedBy)}`
          : "PENDING ratification";
      const thresholdDetails = d.thresholdNote
        ? `<details class="technical"><summary>Technical detail</summary><p>${esc(d.thresholdNote)}</p></details>`
        : "";
      return `<td class="def-cell">
  <strong>${esc(plain("definition", d.definitionId))}</strong><br>
  <span class="def-outcome">${esc(d.outcomeLabel)}</span><br>
  Staff needed at today's mix of ages: ${d.floor.toLocaleString()}<br>
  Pre-K pay plan: <span class="verdict-inline">${esc(vd.label)}</span><br>
  <small>${ratifiedLine}</small>
  ${thresholdDetails}
</td>`;
    })
    .join("\n");
  return `<section class="what-counts-section">
  <h2>What counts as a place</h2>
  <p>The questioner chose staffed places.</p>
  <table class="def-table">
    <tbody><tr>${rows}</tr></tbody>
  </table>
</section>`;
}

function renderExplanationsTested(plans: PlanRow[]): string {
  const ruledOutByBoth: string[] = [];
  const differsByExplanation: string[] = [];

  for (const pr of plans) {
    const ar = pr.accountResults ?? [];
    if (ar.length < 2) continue;
    const payResult = ar.find((a) => a.accountId === "A-WORKFORCE-PAY");
    const beyondResult = ar.find((a) => a.accountId === "A-WORKFORCE-BEYOND-PAY");
    if (!payResult || !beyondResult) continue;
    if (payResult.verdict.type === "Misses" && beyondResult.verdict.type === "Misses") {
      ruledOutByBoth.push(plain("plan", pr.plan.planId));
    } else if (payResult.verdict.type !== beyondResult.verdict.type) {
      differsByExplanation.push(plain("plan", pr.plan.planId));
    }
  }

  const lines: string[] = [];
  if (ruledOutByBoth.length) {
    lines.push(`Both explanations rule out: ${ruledOutByBoth.map(esc).join(", ")}.`);
  }
  if (differsByExplanation.length) {
    lines.push(`They differ on: ${differsByExplanation.map(esc).join(", ")}.`);
  }
  lines.push(esc(EXPLANATIONS_NOTICE));

  return `<section class="explanations-section">
  <h2>Explanations tested</h2>
  ${lines.map((l) => `<p>${l}</p>`).join("\n  ")}
</section>`;
}

// ── Evidence tab ──────────────────────────────────────────────────────────────

function renderEvidenceTab(data: DemoSnapshot): string {
  const { watermark } = data;
  const claims = data.claims ?? [];
  const wm = watermarkBar(watermark);
  const sl = standingLine();
  const backLink = `<p class="evidence-back"><a href="#ruled-out" class="back-link">← Back to the finding</a></p>`;
  if (!claims || claims.length === 0) {
    return `<div>${wm}${sl}${backLink}<p>No claim records loaded.</p></div>`;
  }
  const rows = claims
    .map((c) => {
      const deps = c.dependencies?.dependsOn ?? [];
      const sourceItems = deps.map((e) => {
        if (e.type === "measurement") {
          const name = esc(plain("dataset", e.datasetId ?? ""));
          const code = esc(`${e.datasetId ?? ""} · ${e.fieldId ?? ""}`);
          return `<li>${name}<details class="technical"><summary>Technical detail</summary>${code}</details></li>`;
        } else if (e.type === "rule") {
          const name = esc(plain("rule", e.ruleDocId ?? ""));
          const code = esc(`${e.ruleDocId ?? ""} · ${e.ruleSection ?? ""}`);
          return `<li>${name}<details class="technical"><summary>Technical detail</summary>${code}</details></li>`;
        } else {
          return `<li><details class="technical"><summary>Technical detail</summary>${esc(e.type)}${e.assumptionId ? ` · ${esc(e.assumptionId)}` : ""}${e.claimId ? ` · ${esc(e.claimId)}` : ""}</details></li>`;
        }
      });
      const sourcesCell = sourceItems.length > 0
        ? `<ul class="source-list">${sourceItems.join("")}</ul>`
        : "—";
      return `<tr id="claim-${esc(c.claimId)}" tabindex="-1">
  <td class="claim-id-cell">${esc(c.claimId)}</td>
  <td>${esc(plain("strength", c.warrantState))}</td>
  <td>${esc(plain("validity", c.validityState))}</td>
  <td>${esc(c.evidenceCutoff)}</td>
  <td>${sourcesCell}</td>
</tr>`;
    })
    .join("\n");
  return `<div>${wm}${sl}
${backLink}
<h2>Claim records</h2>
<table class="claims-table">
  <thead><tr><th>Claim</th><th>Strength</th><th>Validity</th><th>Evidence cutoff</th><th>Sources</th></tr></thead>
  <tbody>${rows}</tbody>
</table>
</div>`;
}

// ── Main renderApp ─────────────────────────────────────────────────────────────

export function renderApp(data: DemoSnapshot, route: Route, apiBase = "/api"): string {
  const { watermark } = data;
  if (!watermark.syntheticFlag) {
    throw new Error("renderApp: syntheticFlag must be true (DR-7)");
  }

  const planTriggerCards: PlanTriggerCard[] = data.optionScreen.plans
    .filter((pr) => pr.dependsOnTriggerCard != null)
    .map((pr) => ({
      planId: pr.plan.planId,
      planDescription: pr.plan.description,
      triggerCard: pr.dependsOnTriggerCard!,
    }));

  const tcData: TriggerCardsData = {
    warnings: data.warnings,
    watermark,
    planTriggerCards,
  };

  const rmData: ResearchMenuData = {
    opportunities: data.researchMenu.opportunities,
    watermark,
  };

  const osData: OptionScreenData = {
    plans: data.optionScreen.plans,
    watermark,
  };

  const csHtml = data.connectedSectors
    ? renderConnectedSectors({ info: data.connectedSectors, watermark } as ConnectedSectorsData)
    : "";

  const ciHtml = renderConstraintInventory({
    entries: data.constraintInventory ?? [],
    watermark,
  } as ConstraintInventoryData);

  const rfHtml = data.framingResult
    ? renderRivalFramings({ framing: data.framingResult, watermark } as RivalFramingsData)
    : `<div>${watermarkBar(watermark)}${standingLine()}<p>No framing data loaded.</p></div>`;

  const tabs: { route: Route; content: string }[] = [
    {
      route: "ruled-out",
      content: `${watermarkBar(watermark)}${standingLine()}
${renderOpeningScreen(data)}`,
    },
    {
      route: "plans",
      content: [renderOptionScreen(osData), csHtml, ciHtml].filter(Boolean).join("\n\n"),
    },
    {
      route: "parties",
      content: rfHtml,
    },
    {
      route: "watch",
      content: renderTriggerCards(tcData),
    },
    {
      route: "studies",
      content: renderResearchMenu(rmData),
    },
    {
      route: "evidence",
      content: renderEvidenceTab(data),
    },
    {
      route: "analyst",
      content: `${renderAnalystPanel({ watermark, apiBase })}
${renderChangeEventPanel({ watermark, apiBase })}`,
    },
    {
      route: "glossary",
      content: `${watermarkBar(watermark)}${standingLine()}
${renderGlossary(GLOSSARY_TERMS)}`,
    },
  ];

  const tabsHtml = tabs
    .map(
      (t) =>
        `<section class="tab-content"${t.route === route ? "" : " hidden"} id="tab-${t.route}">
${t.content}
</section>`,
    )
    .join("\n");

  return `${pageHeader()}
${renderTabBar(route)}
${tabsHtml}`;
}

// ── Side-effect entry point ───────────────────────────────────────────────────

const API_BASE: string = import.meta.env.VITE_API_URL ?? "/api";

async function main(): Promise<void> {
  const app = document.getElementById("app");
  if (!app) return;

  app.innerHTML = `<p class="loading">Loading Fathom demonstrator…</p>`;

  let data: DemoSnapshot;
  try {
    const resp = await fetch(`${API_BASE}/snapshot`, {
      headers: { "X-Core-Schema-Version": "0.1.0-SNAPSHOT" },
    });
    if (!resp.ok) {
      showError(app, `HTTP ${resp.status} from ${API_BASE}/snapshot`);
      return;
    }
    const raw = (await resp.json()) as Record<string, unknown>;
    const wm = raw["watermark"] as Record<string, unknown> | undefined;
    if (!wm || wm["syntheticFlag"] !== true) {
      showError(app, "Synthetic flag missing — refusing to render (DR-7).");
      return;
    }
    data = raw as unknown as DemoSnapshot;
  } catch (err) {
    showError(app, String(err));
    return;
  }

  const route = getRoute(window.location.hash);
  app.innerHTML = renderApp(data, route, API_BASE);
  wireAnalystPanel(API_BASE);
  wireChangeEventPanel(API_BASE);
  wireGlossaryTooltips();
  highlightClaimIfNeeded(window.location.hash);

  window.addEventListener("hashchange", () => {
    const newRoute = getRoute(window.location.hash);
    app.innerHTML = renderApp(data, newRoute, API_BASE);
    wireAnalystPanel(API_BASE);
    wireChangeEventPanel(API_BASE);
    wireGlossaryTooltips();
    highlightClaimIfNeeded(window.location.hash);
  });
}

function highlightClaimIfNeeded(hash: string): void {
  const h = hash.startsWith("#") ? hash.slice(1) : hash;
  if (!h.startsWith("claim-")) return;
  const el = document.getElementById(h);
  if (!el) return;
  el.scrollIntoView({ behavior: "smooth", block: "center" });
  el.classList.add("claim-highlight");
  el.focus();
}

function wireAnalystPanel(apiBase: string): void {
  const form = document.getElementById("analyst-rerun-form") as HTMLFormElement | null;
  const resultDiv = document.getElementById("analyst-rerun-result");
  if (!form || !resultDiv) return;

  form.addEventListener("submit", (e: Event) => {
    e.preventDefault();
    const fd = new FormData(form);
    const accountId = (fd.get("accountId") as string | null) ?? "";
    const description = (fd.get("description") as string | null) ?? "";
    if (!accountId.trim()) return;

    resultDiv.innerHTML = `<p class="loading">Running…</p>`;

    fetch(`${apiBase}/rerun`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ accountId: accountId.trim(), description: description.trim() }),
    })
      .then((r) => r.json())
      .then((json: unknown) => {
        const r = json as RerunResult;
        resultDiv.innerHTML = renderRerunResult(r);
      })
      .catch((err: unknown) => {
        resultDiv.innerHTML = `<p class="error">Rerun failed: ${escHtml(String(err))}</p>`;
      });
  });
}

function wireChangeEventPanel(apiBase: string): void {
  const form = document.getElementById("event-fire-form") as HTMLFormElement | null;
  const resultDiv = document.getElementById("event-fire-result");
  if (!form || !resultDiv) return;

  form.addEventListener("submit", (e: Event) => {
    e.preventDefault();
    const fd = new FormData(form);
    const eventId = (fd.get("eventId") as string | null) ?? "";
    if (!eventId.trim()) return;

    resultDiv.innerHTML = `<p class="loading">Firing…</p>`;

    fetch(`${apiBase}/events/fire`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ eventId: eventId.trim() }),
    })
      .then((r) => r.json())
      .then((json: unknown) => {
        const r = json as EventFireResult;
        resultDiv.innerHTML = renderEventFireResult(r);
      })
      .catch((err: unknown) => {
        resultDiv.innerHTML = `<p class="error">Event fire failed: ${escHtml(String(err))}</p>`;
      });
  });
}

function wireGlossaryTooltips(): void {
  const defs = new Map<string, string>(GLOSSARY_TERMS.map((t) => [t.id, t.definition]));

  let tip = document.getElementById("fathom-tooltip") as HTMLDivElement | null;
  if (!tip) {
    tip = document.createElement("div");
    tip.id = "fathom-tooltip";
    tip.setAttribute("role", "tooltip");
    tip.hidden = true;
    document.body.appendChild(tip);
  }
  const tooltip = tip;

  let hideTimer: ReturnType<typeof setTimeout> | null = null;

  function show(anchor: Element, text: string): void {
    if (hideTimer !== null) {
      clearTimeout(hideTimer);
      hideTimer = null;
    }
    tooltip.textContent = text;
    tooltip.hidden = false;
    const rect = anchor.getBoundingClientRect();
    const maxW = Math.min(352, window.innerWidth - 16);
    const rawLeft = rect.left + rect.width / 2 - maxW / 2;
    tooltip.style.left = `${Math.max(8, Math.min(rawLeft, window.innerWidth - maxW - 8))}px`;
    tooltip.style.top = `${rect.bottom + 6}px`;
  }

  function hide(): void {
    hideTimer = setTimeout(() => {
      tooltip.hidden = true;
    }, 80);
  }

  document.querySelectorAll<HTMLElement>(".term[data-term-id]").forEach((el) => {
    const id = el.dataset["termId"] ?? "";
    const def = defs.get(id);
    if (!def) return;

    el.addEventListener("mouseenter", () => show(el, def));
    el.addEventListener("mouseleave", hide);
    el.addEventListener("focus", () => show(el, def));
    el.addEventListener("blur", hide);
    el.addEventListener("click", (e: MouseEvent) => {
      e.stopPropagation();
      tooltip.hidden ? show(el, def) : (tooltip.hidden = true);
    });
    el.addEventListener("keydown", (e: KeyboardEvent) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        tooltip.hidden ? show(el, def) : (tooltip.hidden = true);
      } else if (e.key === "Escape") {
        tooltip.hidden = true;
      }
    });
  });

  document.addEventListener("click", () => {
    tooltip.hidden = true;
  });
}

function showError(el: HTMLElement, msg: string): void {
  el.innerHTML = `<p class="error">Could not load Fathom data: ${escHtml(msg)}</p>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

if (typeof document !== "undefined") {
  main().catch((err: unknown) => {
    const app = document.getElementById("app");
    if (app) {
      app.innerHTML = `<p class="error">Unexpected error: ${escHtml(String(err))}</p>`;
    }
  });
}
