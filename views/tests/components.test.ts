// Tests for view component renderers — watermark, standing line, check_render enforcement.
// Requirement coverage: A-2, B-1, B-2, C-1, C-2, DR-7, E-4, E-5, H-1, H-2, I-1, I-2, I-3, I-4, I-5, NF-1, E-2, K-1, K-5, L-10, A-4, SC-3
import { describe, it, expect } from "vitest";
import { renderPossibilityMap } from "../src/components/PossibilityMap.js";
import { renderOptionScreen } from "../src/components/OptionScreen.js";
import { renderTriggerCards, type PlanTriggerCard } from "../src/components/TriggerCards.js";
import { renderResearchMenu } from "../src/components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "../src/components/Glossary.js";
import { STANDING_LINE } from "../src/lib/render.js";
import type {
  Watermark,
  Verdict,
  FathomWarning,
  TriggerCard,
  ResearchOpportunity,
  AccountResult,
  MeasurementDefResult,
  ClaimRecord,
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
    expect(html).toContain("No trigger cards raised");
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

  // I-2 / defect-14: account defined as "competing explanation", not "tracked quantity"
  it("Account glossary entry uses requirements-correct definition (I-2, defect-14)", () => {
    const acc = GLOSSARY_TERMS.find((t) => t.id === "g-account");
    expect(acc).toBeDefined();
    expect(acc!.definition.toLowerCase()).toContain("explanation");
    expect(acc!.definition.toLowerCase()).not.toContain("tracked quantity");
  });
});

// ── Phase 3: C-1, C-2, E-4, E-5, S1, SC-3, I-3, B-1, B-2 ──────────────────

const makeAccountResult = (id: string, isConsensus: boolean): AccountResult => ({
  accountId: id,
  description: `${id} description`,
  floor: 359,
  ceiling: 16,
  verdict: { type: "Misses", reason: "gap", upperBound: 16, target: 359 },
  isConsensus,
});

const makeDependsOnAccountResult = (id: string): AccountResult => ({
  accountId: id,
  description: `${id} description`,
  floor: 359,
  ceiling: 391,
  verdict: { type: "DependsOn", variable: "sector-switching-fraction", range: [0, 0.8] },
  isConsensus: false,
});

const makeDepCard = (): TriggerCard => ({
  indicator: "sector-switching-fraction",
  threshold: "θ in [0, 0.8]",
  reviewDate: "2027-06-30",
  linkedClaimIds: ["C-001"],
  rationale: "E-4: unidentified weight trigger card.",
});

const makeClaim = (): ClaimRecord => ({
  claimId: "C-001",
  warrantState: "CapacityBounded",
  validityState: "Current",
  evidenceCutoff: "2024-06-30",
  registeredAt: "2026-12-20T00:00:00Z",
});

const makeMeasurementDef = (id: string, floor: number): MeasurementDefResult => ({
  definitionId: id,
  outcomeLabel: `${id} slot`,
  floor,
  verdictForWagePlan: { type: "DependsOn", variable: "sector-switching-fraction", range: [0, 0.8] },
  thresholdNote: `Floor=${floor}, θ_crit=0.215`,
});

// ── C-1, C-2: OptionScreen accounts grid ────────────────────────────────────

describe("renderOptionScreen — Phase 3 (C-1, C-2)", () => {
  const plan = { planId: "P-PARITY", description: "Wage parity", horizon: 3 };
  const parity: Verdict = { type: "DependsOn", variable: "sector-switching-fraction", range: [0, 0.8] };

  const planRow = {
    plan,
    verdict: parity,
    warrantState: "CapacityBounded" as const,
    reachStatement: "Depends on sector switching.",
    conditions: [],
    accountResults: [
      makeAccountResult("A-WORKFORCE-PAY", true),
      makeDependsOnAccountResult("A-WORKFORCE-BEYOND-PAY"),
    ],
    costOfWaiting: "Shortfall: 343 net new staff.",
    actionItems: ["Commission a sector-switching study."],
    dependsOnTriggerCard: makeDepCard(),
  };

  // C-1: account grid columns rendered
  it("C-1 renders account column headers", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("A-WORKFORCE-PAY");
    expect(html).toContain("A-WORKFORCE-BEYOND-PAY");
  });

  // C-2: consensus badge on consensus accounts
  it("C-2 renders consensus badge on consensus accounts", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("consensus");
  });

  // C-2: contested badge on contested accounts
  it("C-2 renders contested badge on contested accounts", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("contested");
  });

  // E-5: cost-of-waiting row rendered
  it("E-5 renders cost-of-waiting when present", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("Shortfall: 343");
  });

  // S4: action items rendered
  it("S4 renders action items when present", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("sector-switching study");
  });

  // E-4: DependsOn trigger card rendered in plan row
  it("E-4 renders DependsOn trigger card in plan row", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("sector-switching-fraction");
    expect(html).toContain("2027-06-30");
  });

  // backward compat: works without accountResults
  it("renders without accountResults (backward compat)", () => {
    const bare = { plan, verdict: parity, warrantState: "CapacityBounded" as const,
      reachStatement: "Depends on sector switching.", conditions: [] };
    expect(() => renderOptionScreen({ plans: [bare], watermark: W })).not.toThrow();
  });
});

// ── S1, A-2: PossibilityMap measurement definitions ─────────────────────────

describe("renderPossibilityMap — Phase 3 (S1, A-2, SC-3, I-3, B-1, B-2)", () => {
  const holdsUp: Verdict = { type: "HoldsUp", reach: "SYN state only" };

  function makePMFull() {
    return {
      question: "Can each plan reach 2,500 net new staffed slots in three years?",
      questioner: "Legislature",
      sweepResult: { verdict: holdsUp, coreVersion: "0.1.0", manifestVersion: "1.0", dataVersion: "d1" },
      staffFloor: 359,
      staffCeiling: 16,
      staffFloorConditions: ["MN Rules 9502"],
      staffCeilingConditions: ["CCARE 2020-2024"],
      warnings: [],
      watermark: W,
      claims: [makeClaim()],
      measurementDefs: [
        makeMeasurementDef("DEF-STAFFED", 359),
        makeMeasurementDef("DEF-LICENSED", 252),
      ],
    };
  }

  // S1: both measurement definitions rendered
  it("S1 renders both DEF-STAFFED and DEF-LICENSED", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("DEF-STAFFED");
    expect(html).toContain("DEF-LICENSED");
  });

  // S1: measurement definitions section present
  it("S1 measurement definitions section has PENDING note", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("PENDING");
  });

  // SC-3 / I-3 / B-2: floor value links to claim record
  it("SC-3 floor value is a claim link when claims are provided", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("href=\"#claim-C-001\"");
  });

  // SC-3: claim record section rendered
  it("SC-3 claim record section is rendered", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("id=\"claim-C-001\"");
    expect(html).toContain("CapacityBounded");
  });

  // B-1: provenance badge on floor/ceiling labels
  it("B-1 provenance badge appears on staff floor label", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("provenance-badge");
    expect(html).toContain("measured");
  });

  // SC-3: no claim links without claims
  it("SC-3 no claim link when claims array is empty", () => {
    const html = renderPossibilityMap({ ...makePMFull(), claims: [] });
    expect(html).not.toContain("claim-link");
  });
});

// ── E-4: TriggerCards — plan DependsOn cards ────────────────────────────────

describe("renderTriggerCards — Phase 3 (E-4)", () => {
  const ptc: PlanTriggerCard = {
    planId: "P-PARITY",
    planDescription: "Wage parity plan",
    triggerCard: makeDepCard(),
  };

  // E-4: DependsOn trigger card section rendered
  it("E-4 renders DependsOn trigger card section when planTriggerCards provided", () => {
    const html = renderTriggerCards({ warnings: [], watermark: W, planTriggerCards: [ptc] });
    expect(html).toContain("Depends on");
    expect(html).toContain("P-PARITY");
    expect(html).toContain("sector-switching-fraction");
  });

  // E-4: trigger card threshold rendered
  it("E-4 renders trigger card threshold and review date", () => {
    const html = renderTriggerCards({ warnings: [], watermark: W, planTriggerCards: [ptc] });
    expect(html).toContain("θ in [0, 0.8]");
    expect(html).toContain("2027-06-30");
  });

  // backward compat: empty planTriggerCards
  it("renders correctly without planTriggerCards", () => {
    expect(() => renderTriggerCards({ warnings: [], watermark: W })).not.toThrow();
  });
});
