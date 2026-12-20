// App shell — fetches /snapshot, validates syntheticFlag, renders all views.
// Views never construct core types (C0, root CLAUDE.md boundaries).

import type { LedgerSnapshot } from "./lib/ledger.js";
import { renderPossibilityMap, type PossibilityMapData } from "./components/PossibilityMap.js";
import { renderOptionScreen, type PlanRow, type OptionScreenData } from "./components/OptionScreen.js";
import { renderTriggerCards, type TriggerCardsData, type PlanTriggerCard } from "./components/TriggerCards.js";
import { renderResearchMenu, type ResearchMenuData } from "./components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "./components/Glossary.js";
import { renderAnalystPanel, renderRerunResult } from "./components/AnalystPanel.js";
import { renderChangeEventPanel, renderEventFireResult } from "./components/ChangeEventPanel.js";
import { renderConnectedSectors, type ConnectedSectorsData } from "./components/ConnectedSectors.js";
import { renderConstraintInventory, type ConstraintInventoryData } from "./components/ConstraintInventory.js";
import { renderRivalFramings, type RivalFramingsData } from "./components/RivalFramings.js";
import type {
  MeasurementDefResult,
  SharedWorkerPoolInfo,
  ConstraintInventoryEntry,
  RerunResult,
  EventFireResult,
  ResearchMenuEntry,
  FramingResult,
} from "./lib/types.js";

const API_BASE: string = import.meta.env.VITE_API_URL ?? "/api";

interface PossibilityMapPayload {
  question: string;
  questioner: string;
  staffFloor: number;
  staffCeiling: number;
  staffFloorConditions: string[];
  staffCeilingConditions: string[];
}

interface DemoSnapshot extends LedgerSnapshot {
  possibilityMap: PossibilityMapPayload;
  measurementDefinitions?: MeasurementDefResult[];
  // claims is inherited as ClaimRecord[] (non-optional) from LedgerSnapshot
  optionScreen: { plans: PlanRow[] };
  researchMenu: { opportunities: ResearchMenuEntry[] };
  connectedSectors?: SharedWorkerPoolInfo;        // S7: F-1, F-3
  constraintInventory?: ConstraintInventoryEntry[]; // S8: D-1, D-5
  framingResult?: FramingResult | null;            // S11: FR-L
}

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

  const {
    watermark,
    sweepResult,
    warnings,
    possibilityMap,
    optionScreen,
    researchMenu,
    connectedSectors,
    constraintInventory,
  } = data;

  const pmData: PossibilityMapData = {
    question: possibilityMap.question,
    questioner: possibilityMap.questioner,
    sweepResult,
    staffFloor: possibilityMap.staffFloor,
    staffCeiling: possibilityMap.staffCeiling,
    staffFloorConditions: possibilityMap.staffFloorConditions,
    staffCeilingConditions: possibilityMap.staffCeilingConditions,
    warnings,
    watermark,
    // SC-3: claim click-through
    claims: data.claims ?? [],
    // S1: measurement definitions side by side
    measurementDefs: data.measurementDefinitions ?? [],
  };

  const osData: OptionScreenData = {
    plans: optionScreen.plans,
    watermark,
  };

  // E-4: extract DependsOn trigger cards from plans
  const planTriggerCards: PlanTriggerCard[] = optionScreen.plans
    .filter((pr) => pr.dependsOnTriggerCard != null)
    .map((pr) => ({
      planId: pr.plan.planId,
      planDescription: pr.plan.description,
      triggerCard: pr.dependsOnTriggerCard!,
    }));

  const tcData: TriggerCardsData = {
    warnings,
    watermark,
    planTriggerCards,
  };

  const rmData: ResearchMenuData = {
    opportunities: researchMenu.opportunities,
    watermark,
  };

  // S7: connected sectors (F-1, F-3)
  const csHtml = connectedSectors
    ? renderConnectedSectors({ info: connectedSectors, watermark } as ConnectedSectorsData)
    : "";

  // S8: constraint inventory (D-1, D-5)
  const ciHtml = renderConstraintInventory({
    entries: constraintInventory ?? [],
    watermark,
  } as ConstraintInventoryData);

  // S11: rival framings (FR-L, L-1–L-10)
  const rfHtml = data.framingResult
    ? renderRivalFramings({ framing: data.framingResult, watermark } as RivalFramingsData)
    : "";

  // C-3/S5: analyst panel (interactive — wired after render)
  const apHtml = renderAnalystPanel({ watermark, apiBase: API_BASE });

  // G-2/S6: change event panel (interactive — wired after render)
  const cepHtml = renderChangeEventPanel({ watermark, apiBase: API_BASE });

  app.innerHTML = [
    renderPossibilityMap(pmData),
    renderOptionScreen(osData),
    renderTriggerCards(tcData),
    csHtml,
    ciHtml,
    renderResearchMenu(rmData),
    rfHtml,
    apHtml,
    cepHtml,
    renderGlossary(GLOSSARY_TERMS),
  ]
    .filter(Boolean)
    .join("\n\n");

  wireAnalystPanel(API_BASE);
  wireChangeEventPanel(API_BASE);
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

function showError(el: HTMLElement, msg: string): void {
  el.innerHTML = `<p class="error">Could not load Fathom data: ${escHtml(msg)}</p>`;
}

function escHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

main().catch((err: unknown) => {
  const app = document.getElementById("app");
  if (app) {
    app.innerHTML = `<p class="error">Unexpected error: ${escHtml(String(err))}</p>`;
  }
});
