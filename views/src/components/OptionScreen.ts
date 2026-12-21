// View 2: Option screen — plans × accounts grid (FR-I-1, C-1, C-2, E-4, E-5, S4).
// Shows each plan's verdict and per-account breakdown.
// Consensus core separated from contested structure (C-2).
// No forecasts, no plan recommendations (I-5).

import {
  renderVerdict,
  renderWatermark,
  STANDING_LINE,
  checkRender,
} from "../lib/render.js";
import { linkVerdict, linkWarrantState, linkWarningType } from "./Glossary.js";
import type { Plan, Verdict, WarrantState, Watermark, AccountResult, TriggerCard, FathomWarning } from "../lib/types.js";

export interface PlanRow {
  plan: Plan;
  verdict: Verdict;
  warrantState: WarrantState;
  reachStatement: string;    // must pass check_render
  conditions: string[];
  // C-1: per-account breakdown
  accountResults?: AccountResult[];
  // E-5: cost of waiting
  costOfWaiting?: string | null;
  // S4: action items
  actionItems?: string[];
  // E-4: DependsOn trigger card
  dependsOnTriggerCard?: TriggerCard | null;
  // K-1 to K-5: rule-driven warnings (Phase 5)
  warnings?: FathomWarning[];
}

export interface OptionScreenData {
  plans: PlanRow[];
  watermark: Watermark;
}

export function renderOptionScreen(data: OptionScreenData): string {
  const watermarkText = renderWatermark(data.watermark);

  // Gather unique account IDs from all plans (preserving first occurrence order)
  const accountIds: string[] = [];
  for (const pr of data.plans) {
    for (const ar of pr.accountResults ?? []) {
      if (!accountIds.includes(ar.accountId)) accountIds.push(ar.accountId);
    }
  }

  // C-2: an account is "consensus" if isConsensus=true on any plan row that has it
  const consensusAccountIds = new Set<string>(
    data.plans
      .flatMap((pr) => pr.accountResults ?? [])
      .filter((ar) => ar.isConsensus)
      .map((ar) => ar.accountId)
  );

  const hasAccounts = accountIds.length > 0;

  const ACCOUNT_DISPLAY_NAMES: Record<string, string> = {
    "A-WORKFORCE-PAY":          "Explanation: pay",
    "A-WORKFORCE-BEYOND-PAY":   "Explanation: sector switching",
  };

  const WARNING_PLAIN_NAMES: Record<string, string> = {
    OutOfRange:        "Beyond past experience",
    SharedPool:        "Shared workers",
    ChoiceSetChange:   "New options for workers",
    HiddenAttribute:   "Not measured, not zero",
    ResponderHeldFixed: "Others may respond",
  };

  const accountHeaders = hasAccounts
    ? accountIds
        .map((id) => {
          const isConsensus = consensusAccountIds.has(id);
          const displayName = ACCOUNT_DISPLAY_NAMES[id] ?? id;
          const badge = isConsensus
            ? ` <span class="consensus-badge" title="All tested explanations converge on this">consensus</span>`
            : ` <span class="contested-badge" title="Explanations diverge — this drives the analysis">contested</span>`;
          return `<th scope="col">${escHtml(displayName)}${badge}</th>`;
        })
        .join("")
    : "";

  const rows = data.plans
    .map((pr) => {
      const check = checkRender(pr.reachStatement);
      if (!check.ok) {
        throw new Error(`check_render failed on plan ${pr.plan.planId}: ${check.detail}`);
      }
      const vd = renderVerdict(pr.verdict);

      const accountCells = hasAccounts
        ? accountIds
            .map((id) => {
              const ar = (pr.accountResults ?? []).find((a) => a.accountId === id);
              if (!ar) return `<td class="no-data">—</td>`;
              const avd = renderVerdict(ar.verdict);
              const consensusCls = ar.isConsensus ? " consensus-cell" : " contested-cell";
              return `<td class="account-cell${consensusCls}"><span class="verdict-badge ${avd.cssClass}" title="${escHtml(avd.summary)}">${escHtml(avd.label)}</span></td>`;
            })
            .join("")
        : "";

      const extraRows: string[] = [];
      if (pr.costOfWaiting) {
        extraRows.push(
          `<tr class="plan-detail-row"><td colspan="${3 + accountIds.length}" class="cost-of-waiting">Cost of waiting: ${escHtml(pr.costOfWaiting)}</td></tr>`
        );
      }
      if (pr.actionItems && pr.actionItems.length > 0) {
        const items = pr.actionItems.map((a) => `<li>${escHtml(a)}</li>`).join("");
        extraRows.push(
          `<tr class="plan-detail-row"><td colspan="${3 + accountIds.length}" class="action-items"><strong>Action items:</strong><ul>${items}</ul></td></tr>`
        );
      }
      if (pr.dependsOnTriggerCard) {
        const tc = pr.dependsOnTriggerCard;
        extraRows.push(
          `<tr class="plan-detail-row"><td colspan="${3 + accountIds.length}" class="depends-on-card"><strong>Depends on:</strong> ${escHtml(tc.indicator)} · threshold: ${escHtml(tc.threshold)} · review ${escHtml(tc.reviewDate)}</td></tr>`
        );
      }
      if (pr.warnings && pr.warnings.length > 0) {
        const badges = pr.warnings
          .map(
            (w) => {
              const plainName = WARNING_PLAIN_NAMES[w.type] ?? w.type;
              return `<span class="warning-badge" title="${escHtml(w.description)}">${escHtml(plainName)}<details class="technical"><summary>Technical detail</summary>${linkWarningType(w.type)} · ${escHtml(w.warningId)}</details></span>`;
            }
          )
          .join(" ");
        extraRows.push(
          `<tr class="plan-detail-row"><td colspan="${3 + accountIds.length}" class="warnings-section" aria-label="Warnings">${badges}</td></tr>`
        );
      }

      return `
    <tr>
      <td>${escHtml(pr.plan.description)}</td>
      <td><span class="verdict-badge ${vd.cssClass}">${linkVerdict(vd.label)}</span></td>
      <td>${linkWarrantState(pr.warrantState)}</td>
      ${accountCells}
    </tr>${extraRows.join("")}`;
    })
    .join("\n");

  const consensusCols = accountIds.filter((id) => consensusAccountIds.has(id));
  const contestedCols  = accountIds.filter((id) => !consensusAccountIds.has(id));
  const c2Note =
    hasAccounts && (consensusCols.length > 0 || contestedCols.length > 0)
      ? `<p class="c2-note"><span class="consensus-badge">consensus</span> all tested explanations converge on this. <span class="contested-badge">contested</span> explanations diverge — these drive the analysis.</p>`
      : "";

  return `
<article class="view option-screen" aria-label="Plans">
  <header class="watermark-bar" aria-label="Data provenance">
    <span>${escHtml(watermarkText)}</span>
  </header>

  ${c2Note}

  <section aria-label="Plan comparison table">
    <table>
      <thead>
        <tr>
          <th scope="col">Plan</th>
          <th scope="col">Verdict</th>
          <th scope="col">Strength</th>
          ${accountHeaders}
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
