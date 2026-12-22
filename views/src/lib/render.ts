// Verdict rendering — four verdict classes with visual treatment (FR-E-2).
// check_render enforced: no forecast, probability, or recommendation text (I-5).

import type { Verdict, WarrantState, ValidityState, Watermark } from "./types.js";

export interface VerdictDisplay {
  label: string;
  cssClass: string;
  summary: string;
  color: string;
}

export function renderVerdict(v: Verdict): VerdictDisplay {
  switch (v.type) {
    case "HoldsUp":
      return {
        label: "Holds up",
        cssClass: "verdict-holds-up",
        summary: `The plan holds up across all tested accounts and scenarios. Reach: ${v.reach}.`,
        color: "#2d6a2d",
      };
    case "Misses":
      return {
        label: "Misses",
        cssClass: "verdict-misses",
        summary: `${v.reason} Upper bound ${v.upperBound.toFixed(0)} is below target ${v.target.toFixed(0)}.`,
        color: "#8b1a1a",
      };
    case "DependsOn":
      return {
        label: "Depends on",
        cssClass: "verdict-depends-on",
        summary: `Whether this holds depends on the value of "${v.variable}" (range ${v.range[0].toFixed(2)}–${v.range[1].toFixed(2)}).`,
        color: "#6b4c11",
      };
    case "CannotTellYet":
      return {
        label: "Cannot tell yet",
        cssClass: "verdict-cannot-tell-yet",
        summary: `Open limits prevent a verdict: ${v.openLimits.join("; ")}.`,
        color: "#2a3d6b",
      };
  }
}

export function renderWarrantState(w: WarrantState): string {
  const labels: Record<WarrantState, string> = {
    AccountingExcluded: "Accounting identity",
    CapacityBounded:    "Capacity bounded",
    MechanismExcluded:  "Mechanism excluded",
    Bounds:             "Bounded range",
    Directional:        "Directional",
    Contested:          "Contested",
  };
  return labels[w];
}

export function renderValidityState(v: ValidityState): string {
  const labels: Record<ValidityState, string> = {
    Current:          "Current",
    Aging:            "Aging",
    UnderReassessment: "Under reassessment",
    Stale:            "Stale",
  };
  return labels[v];
}

// Watermark text shown on every view (DR-7, NF-1).
export function renderWatermark(w: Watermark): string {
  if (!w.syntheticFlag) {
    throw new Error("renderWatermark: syntheticFlag must be true");
  }
  return [
    "SYNTHETIC DATA — illustrative figures only.",
    `Assumptions: ${w.assumptionsVersion}`,
    `Data: ${w.dataVersion}`,
    `Evidence cutoff: ${w.evidenceCutoff}`,
    `Core: ${w.coreVersion}`,
  ].join(" · ");
}

// Standing line required on every view (I-5).
export const STANDING_LINE =
  "No forecasts. No probabilities the evidence cannot support. " +
  "No recommendation of which plan to adopt.";

// Explanations notice — appears in the "Explanations tested" section of the opening screen.
export const EXPLANATIONS_NOTICE =
  "Two versions of the workforce explanation are tested so far: pay alone, and pay plus workers moving in " +
  "from other care jobs and schools. The other explanations named in the requirements (affordability, " +
  "awareness of eligibility, fit, durability and refusal of offered care) are not yet built.";

// Scope notice — appears at top of opening screen (C3).
export const SCOPE_NOTICE =
  "These results test staffing only. Other limits, such as rooms, licensing and whether families would use the places, are not yet examined.";

// Entry tag for hand-entered vs computed data (A4).
export function renderEntryTag(kind: "computed" | "manual"): string {
  if (kind === "manual") {
    return `<span class="entry-tag entry-tag-manual">Entered by hand · not yet computed</span>`;
  }
  return `<span class="entry-tag entry-tag-computed">Computed by the engine</span>`;
}

// Illustrative framings notice (A-5, L-1). Must appear before common ground in the rival-framings view.
export const ILLUSTRATIVE_FRAMINGS_NOTICE =
  "Illustrative framings. These three parties are invented for this demonstration. " +
  "No real organization submitted, confirmed or endorsed them. " +
  "The common ground and disputes below were entered by hand. " +
  "The engine has not yet computed results for each party.";

// check_render: refuse any string that contains a forbidden term (I-5, A-4).
const FORBIDDEN_FORECAST = /\b(will|forecast|predict|project)\b/i;
const FORBIDDEN_PROBABILITY = /\b(probability|chance|likelihood of|odds)\b/i;
const FORBIDDEN_RECOMMENDATION = /\b(recommend|should adopt|best plan|advise)\b/i;

export type RenderCheckResult =
  | { ok: true }
  | { ok: false; violation: "forecast" | "probability" | "recommendation"; detail: string };

export function checkRender(text: string): RenderCheckResult {
  if (FORBIDDEN_FORECAST.test(text)) {
    return { ok: false, violation: "forecast", detail: `Forbidden forecast term in: "${text.slice(0, 80)}"` };
  }
  if (FORBIDDEN_PROBABILITY.test(text)) {
    return { ok: false, violation: "probability", detail: `Forbidden probability term in: "${text.slice(0, 80)}"` };
  }
  if (FORBIDDEN_RECOMMENDATION.test(text)) {
    return { ok: false, violation: "recommendation", detail: `Forbidden recommendation term in: "${text.slice(0, 80)}"` };
  }
  return { ok: true };
}
