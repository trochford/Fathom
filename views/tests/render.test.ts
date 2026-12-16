// Tests for render.ts — verdict rendering, watermark, check_render gate.
// Requirement coverage: B-2, DR-7, E-2, E-7, I-3, I-5, A-4, NF-1, NF-3, L-10
import { describe, it, expect } from "vitest";
import {
  renderVerdict,
  renderWatermark,
  renderWarrantState,
  renderValidityState,
  checkRender,
  STANDING_LINE,
} from "../src/lib/render.js";
import type { Verdict, Watermark, WarrantState, ValidityState } from "../src/lib/types.js";

const W: Watermark = {
  syntheticFlag: true,
  assumptionsVersion: "v1.0",
  dataVersion: "d2024-06",
  evidenceCutoff: "2024-06-30",
  coreVersion: "0.1.0-SNAPSHOT",
};

describe("renderWatermark", () => {
  it("includes SYNTHETIC DATA label", () => {
    expect(renderWatermark(W)).toContain("SYNTHETIC DATA");
  });

  it("includes all version fields", () => {
    const t = renderWatermark(W);
    expect(t).toContain("v1.0");
    expect(t).toContain("d2024-06");
    expect(t).toContain("2024-06-30");
    expect(t).toContain("0.1.0-SNAPSHOT");
  });

  it("throws when syntheticFlag is false (DR-7)", () => {
    expect(() => renderWatermark({ ...W, syntheticFlag: false })).toThrow(/syntheticFlag/);
  });
});

describe("renderVerdict", () => {
  it("HoldsUp — label and reach", () => {
    const v: Verdict = { type: "HoldsUp", reach: "applies in SYN state" };
    const d = renderVerdict(v);
    expect(d.label).toBe("Holds up");
    expect(d.summary).toContain("applies in SYN state");
  });

  it("Misses — label and gap figures", () => {
    const v: Verdict = { type: "Misses", reason: "gap too wide", upperBound: 820, target: 1000 };
    const d = renderVerdict(v);
    expect(d.label).toBe("Misses");
    expect(d.summary).toContain("820");
    expect(d.summary).toContain("1000");
  });

  it("DependsOn — variable and range", () => {
    const v: Verdict = { type: "DependsOn", variable: "retention_rate", range: [0.6, 0.9] };
    const d = renderVerdict(v);
    expect(d.label).toBe("Depends on");
    expect(d.summary).toContain("retention_rate");
    expect(d.summary).toContain("0.60");
    expect(d.summary).toContain("0.90");
  });

  it("CannotTellYet — open limits listed", () => {
    const v: Verdict = { type: "CannotTellYet", openLimits: ["wage elasticity", "exit rate"] };
    const d = renderVerdict(v);
    expect(d.label).toBe("Cannot tell yet");
    expect(d.summary).toContain("wage elasticity");
  });
});

describe("renderWarrantState", () => {
  const cases: [WarrantState, string][] = [
    ["AccountingExcluded", "Accounting identity"],
    ["CapacityBounded",    "Capacity bounded"],
    ["MechanismExcluded",  "Mechanism excluded"],
    ["Bounds",             "Bounded range"],
    ["Directional",        "Directional"],
    ["Contested",          "Contested"],
  ];
  for (const [ws, label] of cases) {
    it(`${ws} → "${label}"`, () => {
      expect(renderWarrantState(ws)).toBe(label);
    });
  }
});

describe("renderValidityState", () => {
  const cases: [ValidityState, string][] = [
    ["Current",           "Current"],
    ["Aging",             "Aging"],
    ["UnderReassessment", "Under reassessment"],
    ["Stale",             "Stale"],
  ];
  for (const [vs, label] of cases) {
    it(`${vs} → "${label}"`, () => {
      expect(renderValidityState(vs)).toBe(label);
    });
  }
});

describe("checkRender — forbidden terms (I-5, A-4)", () => {
  it("passes clean text", () => {
    expect(checkRender("The plan meets the target in three scenarios.").ok).toBe(true);
  });

  it("blocks 'will' (forecast)", () => {
    const r = checkRender("This plan will add 500 slots.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("forecast");
  });

  it("blocks 'forecast' (forecast)", () => {
    const r = checkRender("Our forecast shows improvement.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("forecast");
  });

  it("blocks 'predict' (forecast)", () => {
    const r = checkRender("We predict a 10% increase.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("forecast");
  });

  it("blocks 'probability' (probability)", () => {
    const r = checkRender("There is a probability of success.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("probability");
  });

  it("blocks 'chance' (probability)", () => {
    const r = checkRender("A good chance this works.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("probability");
  });

  it("blocks 'recommend' (recommendation)", () => {
    const r = checkRender("We recommend Plan B.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("recommendation");
  });

  it("blocks 'should adopt' (recommendation)", () => {
    const r = checkRender("The state should adopt Plan A.");
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.violation).toBe("recommendation");
  });

  it("is case-insensitive", () => {
    expect(checkRender("FORECAST").ok).toBe(false);
    expect(checkRender("Probability").ok).toBe(false);
    expect(checkRender("RECOMMEND").ok).toBe(false);
  });

  it("includes offending text in detail", () => {
    const r = checkRender("We will forecast a great outcome.");
    if (!r.ok) expect(r.detail).toBeTruthy();
  });
});

describe("STANDING_LINE", () => {
  it("contains all three prohibition clauses", () => {
    expect(STANDING_LINE).toContain("No forecasts");
    expect(STANDING_LINE).toContain("No probabilities");
    expect(STANDING_LINE).toContain("No recommendation");
  });
});
