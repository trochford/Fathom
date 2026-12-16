// Tests for view component renderers — watermark, standing line, check_render enforcement.
// Requirement coverage: DR-7, E-4, H-1, H-2, I-1, I-2, I-3, I-4, I-5, NF-1, E-2, K-1, K-5, L-10, A-4
import { describe, it, expect } from "vitest";
import { renderPossibilityMap } from "../src/components/PossibilityMap.js";
import { renderOptionScreen } from "../src/components/OptionScreen.js";
import { renderTriggerCards } from "../src/components/TriggerCards.js";
import { renderResearchMenu } from "../src/components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "../src/components/Glossary.js";
import { STANDING_LINE } from "../src/lib/render.js";
import type {
  Watermark,
  Verdict,
  FathomWarning,
  TriggerCard,
  ResearchOpportunity,
} from "../src/lib/types.js";

const W: Watermark = {
  syntheticFlag: true,
  assumptionsVersion: "v1.0",
  dataVersion: "d2024-06",
  evidenceCutoff: "2024-06-30",
  coreVersion: "0.1.0-SNAPSHOT",
};

const makeTriggerCard = (): TriggerCard => ({
  indicator: "hire_rate",
  threshold: "< 0.05",
  reviewDate: "2025-06-30",
  linkedClaimIds: ["CLM-001"],
  rationale: "Hiring below threshold invalidates the account.",
});

const makeWarning = (id: string): FathomWarning => ({
  type: "SharedPool",
  warningId: id,
  description: "The plan draws from a shared worker pool.",
  triggerCard: makeTriggerCard(),
});

// ── PossibilityMap ──────────────────────────────────────────────────────────

function makeSweepResult(verdict: Verdict) {
  return {
    verdict,
    coreVersion: "0.1.0-SNAPSHOT",
    manifestVersion: "v1.0",
    dataVersion: "d2024-06",
  };
}

function makePMData(verdict: Verdict, overrides: Partial<{ staffFloor: number; staffCeiling: number; watermark: Watermark }> = {}) {
  return {
    question: "How many staffed slots can the plan reach in three years?",
    questioner: "Legislature",
    sweepResult: makeSweepResult(verdict),
    staffFloor: overrides.staffFloor ?? 1200,
    staffCeiling: overrides.staffCeiling ?? 1800,
    staffFloorConditions: [],
    staffCeilingConditions: [],
    warnings: [],
    watermark: overrides.watermark ?? W,
  };
}

describe("renderPossibilityMap", () => {
  const holdsUp: Verdict = { type: "HoldsUp", reach: "SYN state only" };

  it("contains watermark (DR-7)", () => {
    const html = renderPossibilityMap(makePMData(holdsUp));
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line (I-5)", () => {
    const html = renderPossibilityMap(makePMData(holdsUp));
    expect(html).toContain(STANDING_LINE);
  });

  it("throws when syntheticFlag is false", () => {
    expect(() =>
      renderPossibilityMap(makePMData(holdsUp, { watermark: { ...W, syntheticFlag: false } }))
    ).toThrow(/syntheticFlag/);
  });

  it("renders Misses verdict label", () => {
    const v: Verdict = { type: "Misses", reason: "gap", upperBound: 800, target: 1000 };
    const html = renderPossibilityMap(makePMData(v, { staffFloor: 1000, staffCeiling: 800 }));
    expect(html).toContain("Misses");
  });

  it("renders DependsOn verdict label", () => {
    const v: Verdict = { type: "DependsOn", variable: "wage_premium", range: [0.1, 0.4] };
    const html = renderPossibilityMap(makePMData(v));
    expect(html).toContain("Depends on");
  });

  it("renders CannotTellYet verdict label", () => {
    const v: Verdict = { type: "CannotTellYet", openLimits: ["exit rate"] };
    const html = renderPossibilityMap(makePMData(v));
    expect(html).toContain("Cannot tell yet");
  });

  it("HTML-escapes reach text", () => {
    const v: Verdict = { type: "HoldsUp", reach: '<script>alert("xss")</script>' };
    const html = renderPossibilityMap(makePMData(v));
    expect(html).not.toContain("<script>");
    expect(html).toContain("&lt;script&gt;");
  });

  it("throws when question contains forbidden forecast term (I-5)", () => {
    expect(() =>
      renderPossibilityMap({
        ...makePMData(holdsUp),
        question: "Will this plan succeed?",
      })
    ).toThrow(/check_render/);
  });
});

// ── OptionScreen ────────────────────────────────────────────────────────────

describe("renderOptionScreen", () => {
  const plan = { planId: "P1", description: "Subsidy only", horizon: 3 };
  const holdsUp: Verdict = { type: "HoldsUp", reach: "SYN state" };

  it("contains watermark", () => {
    const html = renderOptionScreen({
      plans: [{ plan, verdict: holdsUp, warrantState: "CapacityBounded", reachStatement: "Applies if wage floor holds.", conditions: [] }],
      watermark: W,
    });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line", () => {
    const html = renderOptionScreen({
      plans: [{ plan, verdict: holdsUp, warrantState: "CapacityBounded", reachStatement: "Applies if wage floor holds.", conditions: [] }],
      watermark: W,
    });
    expect(html).toContain(STANDING_LINE);
  });

  it("renders plan description", () => {
    const html = renderOptionScreen({
      plans: [{ plan, verdict: holdsUp, warrantState: "AccountingExcluded", reachStatement: "Within SYN state accounting.", conditions: [] }],
      watermark: W,
    });
    expect(html).toContain("Subsidy only");
  });

  it("throws when reach statement contains forbidden term", () => {
    expect(() =>
      renderOptionScreen({
        plans: [{ plan, verdict: holdsUp, warrantState: "Bounds", reachStatement: "We recommend Plan A.", conditions: [] }],
        watermark: W,
      })
    ).toThrow(/check_render/);
  });

  it("HTML-escapes plan description", () => {
    const html = renderOptionScreen({
      plans: [{
        plan: { ...plan, description: '<b>bold</b>' },
        verdict: holdsUp,
        warrantState: "Directional",
        reachStatement: "Plausible under low turnover.",
        conditions: [],
      }],
      watermark: W,
    });
    expect(html).not.toContain("<b>bold</b>");
    expect(html).toContain("&lt;b&gt;");
  });
});

// ── TriggerCards ────────────────────────────────────────────────────────────

describe("renderTriggerCards", () => {
  it("contains watermark", () => {
    const html = renderTriggerCards({ warnings: [makeWarning("W1")], watermark: W });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line", () => {
    const html = renderTriggerCards({ warnings: [makeWarning("W1")], watermark: W });
    expect(html).toContain(STANDING_LINE);
  });

  it("renders warning description", () => {
    const html = renderTriggerCards({ warnings: [makeWarning("W1")], watermark: W });
    expect(html).toContain("shared worker pool");
  });

  it("renders trigger card fields", () => {
    const html = renderTriggerCards({ warnings: [makeWarning("W1")], watermark: W });
    expect(html).toContain("hire_rate");
    expect(html).toContain("2025-06-30");
    expect(html).toContain("CLM-001");
  });

  it("renders empty-state message when no warnings", () => {
    const html = renderTriggerCards({ warnings: [], watermark: W });
    expect(html).toContain("No warnings raised");
  });

  it("throws when warning description contains forbidden term (I-5)", () => {
    const bad: FathomWarning = {
      ...makeWarning("W2"),
      description: "This plan will add 500 workers.",
    };
    expect(() => renderTriggerCards({ warnings: [bad], watermark: W })).toThrow(/check_render/);
  });
});

// ── ResearchMenu ────────────────────────────────────────────────────────────

describe("renderResearchMenu", () => {
  const gap: ResearchOpportunity = {
    gapId: "GAP-01",
    concept: "Direct care worker retention rate",
    expectedTable: "WFR_EMPLOYMENT",
    expectedColumn: "retention_flag",
    reason: "Needed for the shared-pool capacity bound.",
  };

  it("contains watermark", () => {
    const html = renderResearchMenu({
      studies: [{ opportunity: gap, indicativeCostRange: null, linkedClaimIds: [] }],
      watermark: W,
    });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line", () => {
    const html = renderResearchMenu({
      studies: [{ opportunity: gap, indicativeCostRange: null, linkedClaimIds: [] }],
      watermark: W,
    });
    expect(html).toContain(STANDING_LINE);
  });

  it("renders gap concept", () => {
    const html = renderResearchMenu({
      studies: [{ opportunity: gap, indicativeCostRange: null, linkedClaimIds: [] }],
      watermark: W,
    });
    expect(html).toContain("Direct care worker retention rate");
  });

  it("shows 'Not yet costed' when indicativeCostRange is null", () => {
    const html = renderResearchMenu({
      studies: [{ opportunity: gap, indicativeCostRange: null, linkedClaimIds: [] }],
      watermark: W,
    });
    expect(html).toContain("Not yet costed");
  });

  it("shows cost when provided", () => {
    const html = renderResearchMenu({
      studies: [{ opportunity: gap, indicativeCostRange: "$200k–$400k", linkedClaimIds: [] }],
      watermark: W,
    });
    expect(html).toContain("$200k–$400k");
  });

  it("renders empty-state when no studies", () => {
    const html = renderResearchMenu({ studies: [], watermark: W });
    expect(html).toContain("No measurement gaps recorded");
  });

  it("throws when concept contains forbidden term (I-5)", () => {
    const bad: ResearchOpportunity = { ...gap, concept: "Forecast entry-rate trend." };
    expect(() =>
      renderResearchMenu({
        studies: [{ opportunity: bad, indicativeCostRange: null, linkedClaimIds: [] }],
        watermark: W,
      })
    ).toThrow(/check_render/);
  });
});

// ── Glossary ────────────────────────────────────────────────────────────────

describe("renderGlossary", () => {
  it("renders all 50+ GLOSSARY_TERMS without throwing", () => {
    expect(() => renderGlossary(GLOSSARY_TERMS)).not.toThrow();
  });

  it("produces a <dl> element", () => {
    const html = renderGlossary(GLOSSARY_TERMS);
    expect(html).toContain("<dl>");
    expect(html).toContain("</dl>");
  });

  it("includes term IDs as id attributes", () => {
    const html = renderGlossary(GLOSSARY_TERMS);
    expect(html).toContain('id="g-verdict"');
    expect(html).toContain('id="g-synthetic-flag"');
  });

  it("HTML-escapes term content", () => {
    const html = renderGlossary([{ id: "g-xss", term: "<b>test</b>", definition: "clean" }]);
    expect(html).not.toContain("<b>test</b>");
    expect(html).toContain("&lt;b&gt;");
  });

  it("GLOSSARY_TERMS has at least 50 entries", () => {
    expect(GLOSSARY_TERMS.length).toBeGreaterThanOrEqual(50);
  });
});
