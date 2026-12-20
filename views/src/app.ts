// App shell — fetches /snapshot, validates syntheticFlag, renders all views.
// Views never construct core types (C0, root CLAUDE.md boundaries).

import type { LedgerSnapshot } from "./lib/ledger.js";
import { renderPossibilityMap, type PossibilityMapData } from "./components/PossibilityMap.js";
import { renderOptionScreen, type PlanRow, type OptionScreenData } from "./components/OptionScreen.js";
import { renderTriggerCards, type TriggerCardsData, type PlanTriggerCard } from "./components/TriggerCards.js";
import { renderResearchMenu, type StudyEntry, type ResearchMenuData } from "./components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "./components/Glossary.js";
import type { MeasurementDefResult, ClaimRecord } from "./lib/types.js";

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
  researchMenu: { studies: StudyEntry[] };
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

  const { watermark, sweepResult, warnings, possibilityMap, optionScreen, researchMenu } = data;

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
    studies: researchMenu.studies,
    watermark,
  };

  app.innerHTML = [
    renderPossibilityMap(pmData),
    renderOptionScreen(osData),
    renderTriggerCards(tcData),
    renderResearchMenu(rmData),
    renderGlossary(GLOSSARY_TERMS),
  ].join("\n\n");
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
