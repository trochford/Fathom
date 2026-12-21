// Tests for view component renderers — watermark, standing line, check_render enforcement.
// Requirement coverage: A-2, B-1, B-2, C-1, C-2, C-3, C-4, D-1, D-5, DR-7, E-4, E-5,
//   F-1, F-2, F-3, G-1, G-2, G-3, H-1, H-2, I-1, I-2, I-3, I-4, I-5, NF-1,
//   E-2, K-1, K-5, L-10, A-4, SC-3, S5, S6, S7, S8
import { describe, it, expect } from "vitest";
import { renderPossibilityMap } from "../src/components/PossibilityMap.js";
import { renderOptionScreen } from "../src/components/OptionScreen.js";
import { renderTriggerCards, type PlanTriggerCard } from "../src/components/TriggerCards.js";
import { renderResearchMenu } from "../src/components/ResearchMenu.js";
import { renderGlossary, GLOSSARY_TERMS } from "../src/components/Glossary.js";
import { renderAnalystPanel, renderRerunResult } from "../src/components/AnalystPanel.js";
import { renderChangeEventPanel, renderEventFireResult } from "../src/components/ChangeEventPanel.js";
import { renderConnectedSectors } from "../src/components/ConnectedSectors.js";
import { renderConstraintInventory } from "../src/components/ConstraintInventory.js";
import { renderRivalFramings } from "../src/components/RivalFramings.js";
import { STANDING_LINE } from "../src/lib/render.js";
import type {
  Watermark,
  Verdict,
  FathomWarning,
  TriggerCard,
  ResearchMenuEntry,
  VerdictMove,
  AccountResult,
  MeasurementDefResult,
  ClaimRecord,
  SharedWorkerPoolInfo,
  ConstraintInventoryEntry,
  RerunResult,
  EventFireResult,
  FramingResult,
  FramingPartyView,
  DisputeEntry,
  FactorPlacementEntry,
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
  const makeEntry = (overrides: Partial<ResearchMenuEntry> = {}): ResearchMenuEntry => ({
    id: "RO-TEST",
    rank: 1,
    awarenessOrFit: "fit",
    concept: "Direct care worker retention rate",
    question: "What share of workers remain employed in child care after one year?",
    discriminatingDesign: "Linked employment records. Data: SYN_WFR_EMPLOYMENT.",
    indicativeCostRange: null,
    durationMonths: 12,
    isMeasurementGap: false,
    verdicsCouldMove: [],
    linkedClaimIds: [],
    ratifiedBy: "PENDING",
    ...overrides,
  });

  const makeMove = (overrides: Partial<VerdictMove> = {}): VerdictMove => ({
    planId: "P-PARITY",
    from: "DependsOn",
    to: "HoldsUp",
    condition: "If retention rate confirmed above threshold.",
    ...overrides,
  });

  it("contains watermark", () => {
    const html = renderResearchMenu({ opportunities: [makeEntry()], watermark: W });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line", () => {
    const html = renderResearchMenu({ opportunities: [makeEntry()], watermark: W });
    expect(html).toContain(STANDING_LINE);
  });

  it("renders entry concept", () => {
    const html = renderResearchMenu({ opportunities: [makeEntry()], watermark: W });
    expect(html).toContain("Direct care worker retention rate");
  });

  it("shows 'Not yet costed' when indicativeCostRange is null", () => {
    const html = renderResearchMenu({ opportunities: [makeEntry()], watermark: W });
    expect(html).toContain("Not yet costed");
  });

  it("shows cost when indicativeCostRange is provided", () => {
    const html = renderResearchMenu({
      opportunities: [makeEntry({ indicativeCostRange: "$200k–$400k" })],
      watermark: W,
    });
    expect(html).toContain("$200k–$400k");
  });

  it("renders empty-state when no opportunities", () => {
    const html = renderResearchMenu({ opportunities: [], watermark: W });
    expect(html).toContain("No research opportunities recorded");
  });

  it("throws when concept contains forbidden term (I-5)", () => {
    expect(() =>
      renderResearchMenu({
        opportunities: [makeEntry({ concept: "Forecast entry-rate trend." })],
        watermark: W,
      })
    ).toThrow(/check_render/);
  });

  // H-2: awareness and fit type labels are shown
  it("H-2 renders awareness type label", () => {
    const html = renderResearchMenu({
      opportunities: [makeEntry({ awarenessOrFit: "awareness" })],
      watermark: W,
    });
    expect(html).toContain("awareness");
  });

  it("H-2 renders fit type label", () => {
    const html = renderResearchMenu({
      opportunities: [makeEntry({ awarenessOrFit: "fit" })],
      watermark: W,
    });
    expect(html).toContain("fit");
  });

  // H-1: verdicts that could move are shown
  it("H-1 renders verdicts that could move", () => {
    const html = renderResearchMenu({
      opportunities: [makeEntry({ verdicsCouldMove: [makeMove()] })],
      watermark: W,
    });
    expect(html).toContain("P-PARITY");
    expect(html).toContain("DependsOn");
    expect(html).toContain("HoldsUp");
  });

  // H-3: measurement gaps appear in separate section
  it("H-3 measurement gap entry renders in measurement gaps section", () => {
    const html = renderResearchMenu({
      opportunities: [makeEntry({ isMeasurementGap: true })],
      watermark: W,
    });
    expect(html).toContain("Measurement gaps");
    expect(html).toContain("measurement gap");
  });

  // S9: ranked list with both study types and measurement gap
  it("S9 renders ranked study list with awareness and fit studies and measurement gap", () => {
    const html = renderResearchMenu({
      opportunities: [
        makeEntry({ id: "RO-1", rank: 1, awarenessOrFit: "fit", concept: "Sector switching study" }),
        makeEntry({ id: "RO-2", rank: 2, awarenessOrFit: "awareness", concept: "Pipeline completion study" }),
        makeEntry({ id: "RO-3", rank: 3, isMeasurementGap: true, concept: "Schedule fit gap" }),
      ],
      watermark: W,
    });
    expect(html).toContain("Study designs ranked by decision relevance");
    expect(html).toContain("Measurement gaps");
    expect(html).toContain("Sector switching study");
    expect(html).toContain("Pipeline completion study");
    expect(html).toContain("Schedule fit gap");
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

  // C-1: account grid columns rendered with human-readable display names
  it("C-1 renders account column headers", () => {
    const html = renderOptionScreen({ plans: [planRow], watermark: W });
    expect(html).toContain("Explanation: pay");
    expect(html).toContain("Explanation: sector switching");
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

  // A-2, NF-5: ratification shown as PENDING when ratifiedBy absent (change 6 — reads from data)
  it("A-2 NF-5 shows PENDING ratification when ratifiedBy is absent", () => {
    const html = renderPossibilityMap(makePMFull());
    expect(html).toContain("PENDING ratification");
  });

  // A-2, NF-5: ratification text read from data, not hardcoded (change 6)
  it("A-2 NF-5 reads ratification date and ratifier from data, not hardcoded", () => {
    const defs: MeasurementDefResult[] = [
      { ...makeMeasurementDef("DEF-STAFFED", 359), ratifiedBy: "Tim Rochford", ratifiedAt: "2026-12-20" },
    ];
    const html = renderPossibilityMap({ ...makePMFull(), measurementDefs: defs });
    expect(html).toContain("Ratified 2026-12-20 by Tim Rochford");
    expect(html).not.toContain("PENDING ratification");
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
    // warrant state is now rendered as a linked term; check the display label and term id
    expect(html).toContain("Capacity bounded");
    expect(html).toContain("g-capacity-bounded");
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

// ── Phase 4: C-3, C-4, S5 — Analyst panel ───────────────────────────────────

const makeRerunResult = (): RerunResult => ({
  addedAccountId: "A-ANALYST-TEST",
  addedAccountDescription: "Analyst-added stub",
  rerunTimeMs: 42,
  changes: [
    {
      planId: "P-STATUS-QUO",
      before: { type: "Misses", reason: "gap", upperBound: 0, target: 359 },
      after: { type: "Misses", reason: "gap", upperBound: 0, target: 359 },
      status: "unchanged",
    },
    {
      planId: "P-PARITY",
      before: { type: "DependsOn", variable: "sector-switching-fraction", range: [0, 0.8] },
      after: { type: "DependsOn", variable: "sector-switching-fraction", range: [0, 0.8] },
      status: "unchanged",
    },
  ],
});

describe("renderAnalystPanel — Phase 4 (C-3, C-4, S5)", () => {
  // C-3/S5: form renders with accountId and description fields
  it("C-3 renders analyst form with required fields", () => {
    const html = renderAnalystPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain("analyst-account-id");
    expect(html).toContain("analyst-description");
    expect(html).toContain("Rerun");
  });

  it("contains watermark (DR-7)", () => {
    const html = renderAnalystPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line (I-5)", () => {
    const html = renderAnalystPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain(STANDING_LINE);
  });

  // C-4/S5: rerun result shows plan-level verdict changes
  it("C-4 renderRerunResult shows plan IDs and statuses", () => {
    const html = renderRerunResult(makeRerunResult());
    expect(html).toContain("P-STATUS-QUO");
    expect(html).toContain("P-PARITY");
    expect(html).toContain("unchanged");
  });

  // C-4/S5: rerun time shown
  it("C-4 renderRerunResult shows rerun time", () => {
    const html = renderRerunResult(makeRerunResult());
    expect(html).toContain("42 ms");
  });

  // C-4/S5: S2 exclusion stays Misses label
  it("S5 Misses verdict label appears in rerun result", () => {
    const html = renderRerunResult(makeRerunResult());
    expect(html).toContain("Misses");
  });

  // HTML escaping
  it("HTML-escapes account description", () => {
    const r: RerunResult = {
      ...makeRerunResult(),
      addedAccountDescription: '<script>alert("xss")</script>',
    };
    const html = renderRerunResult(r);
    expect(html).not.toContain("<script>");
    expect(html).toContain("&lt;script&gt;");
  });
});

// ── Phase 4: G-1, G-2, G-3, S6 — Change event panel ────────────────────────

const makeEventFireResult = (): EventFireResult => ({
  eventId: "EV00000003",
  eventType: "WageParityEvent",
  description: "MN wage parity supplement enacted.",
  firedAt: "2026-12-20T00:00:00Z",
  affectedClaims: [
    {
      claimId: "C-001",
      warrantState: "CapacityBounded",
      validityState: "UnderReassessment",
      dependencyPath: ["SYN_SEC_LABOR_QTR", "SYN_OCC_WAGE_YR", "SYN_RULE_RATIO"],
    },
  ],
  unaffectedClaims: ["C-002", "C-003"],
});

describe("renderChangeEventPanel — Phase 4 (G-1, G-2, G-3, S6)", () => {
  // G-2/S6: form renders with event ID select
  it("G-2 renders event form with event-id select", () => {
    const html = renderChangeEventPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain("event-id-select");
    expect(html).toContain("EV00000003");
  });

  it("contains watermark (DR-7)", () => {
    const html = renderChangeEventPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line (I-5)", () => {
    const html = renderChangeEventPanel({ watermark: W, apiBase: "/api" });
    expect(html).toContain(STANDING_LINE);
  });

  // G-2/S6: event fire result shows C-001 as UnderReassessment
  it("G-2 renderEventFireResult shows C-001 as UnderReassessment", () => {
    const html = renderEventFireResult(makeEventFireResult());
    expect(html).toContain("C-001");
    expect(html).toContain("UnderReassessment");
  });

  // G-1/S6: dependency path shown
  it("G-1 renderEventFireResult shows dependency path", () => {
    const html = renderEventFireResult(makeEventFireResult());
    expect(html).toContain("SYN_SEC_LABOR_QTR");
    expect(html).toContain("SYN_RULE_RATIO");
  });

  // G-3/S6: warrant state shown separately from validity state
  it("G-3 renderEventFireResult shows warrant state separately", () => {
    const html = renderEventFireResult(makeEventFireResult());
    expect(html).toContain("CapacityBounded");
    expect(html).toContain("UnderReassessment");
  });

  // unaffected claims listed
  it("renders unaffected claims", () => {
    const html = renderEventFireResult(makeEventFireResult());
    expect(html).toContain("C-002");
  });

  // empty affected claims
  it("renders empty-state when no affected claims", () => {
    const r: EventFireResult = { ...makeEventFireResult(), affectedClaims: [] };
    const html = renderEventFireResult(r);
    expect(html).toContain("No claims affected");
  });
});

// ── Phase 4: F-1, F-2, F-3, S7 — Connected sectors ─────────────────────────

const makeConnectedSectors = (): SharedWorkerPoolInfo => ({
  sectors: ["CCARE", "ELDER", "DISABILITY", "K12"],
  sharedAssumption:
    "No simultaneous demand shock in adjacent sectors during the planning horizon.",
  sectorsDrawnFrom: {
    "P-STATUS-QUO": ["CCARE"],
    "P-SUBSIDY": ["CCARE"],
    "P-WAGE": ["CCARE", "ELDER", "DISABILITY"],
    "P-PARITY": ["CCARE", "ELDER", "DISABILITY", "K12"],
  },
  sharedStudy: {
    studyId: "RO-SWITCHING",
    question: "What fraction of ELDER, DISABILITY and K12 workers would enter CCARE?",
    informsPlans: ["P-STATUS-QUO", "P-SUBSIDY", "P-WAGE", "P-PARITY"],
    indicativeCost: "$400,000–$600,000",
  },
});

describe("renderConnectedSectors — Phase 4 (F-1, F-2, F-3, S7)", () => {
  // F-1/S7: sector badges rendered
  it("F-1 renders sector badges for all sectors", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html).toContain("CCARE");
    expect(html).toContain("ELDER");
    expect(html).toContain("DISABILITY");
    expect(html).toContain("K12");
  });

  // F-2/S7: reach note says child care only
  it("F-2 reach note mentions child care only restriction", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html.toLowerCase()).toContain("child care");
  });

  // F-3/S7: shared study rendered
  it("F-3 renders shared study details", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html).toContain("RO-SWITCHING");
    expect(html).toContain("$400,000–$600,000");
  });

  // F-3/S7: shared study informs all four plans
  it("F-3 shared study informs all four plans", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html).toContain("P-PARITY");
    expect(html).toContain("P-WAGE");
  });

  it("contains watermark (DR-7)", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line (I-5)", () => {
    const html = renderConnectedSectors({ info: makeConnectedSectors(), watermark: W });
    expect(html).toContain(STANDING_LINE);
  });
});

// ── Phase 4: D-1, D-5, S8 — Constraint inventory ────────────────────────────

const makeConstraintEntries = (): ConstraintInventoryEntry[] => [
  {
    constraintId: "CON-HOME-PREF",
    actor: "Families",
    boundQuantity: "Take-up of center-based care",
    bindingMechanismType: "InternalGovernance",
    claimCeiling: "Directional",
    historicalRange: "SYN_HH_SURVEY 2022–2023: 23% irregular hours",
    whatRelaxesIt: "Availability of a free slot that fits work hours.",
    relaxationCost: "No direct cost.",
    isCannotOrWont: "wont",
    ratifiedBy: "PENDING",
    provenance: "Measured (SYN_HH_SURVEY)",
  },
  {
    constraintId: "CON-PROV-EXPAND",
    actor: "Licensed child care providers",
    boundQuantity: "New licensed slots",
    bindingMechanismType: "EmpiricalCapacity",
    claimCeiling: "CapacityBounded",
    historicalRange: "~45 days processing per INIT application",
    whatRelaxesIt: "Increased DWLD licensing throughput.",
    relaxationCost: "$2.1M–$3.4M additional funding.",
    isCannotOrWont: "cannot",
    ratifiedBy: "PENDING",
    provenance: "Measured (SYN_LIC_APPLICATION.txt)",
  },
];

describe("renderConstraintInventory — Phase 4 (D-1, D-5, S8)", () => {
  // D-1/S8: cannot section rendered
  it("D-1 renders cannot section for EmpiricalCapacity constraints", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain("CON-PROV-EXPAND");
    expect(html).toContain("cannot");
    expect(html).toContain("EmpiricalCapacity");
  });

  // D-5/S8: wont section rendered
  it("D-5 renders wont section for InternalGovernance constraints", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain("CON-HOME-PREF");
    expect(html).toContain("wont");
    expect(html).toContain("InternalGovernance");
  });

  // D-5/S8: cannot vs wont distinction visible
  it("S8 cannot and wont badges both present", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain("constraint-badge-cannot");
    expect(html).toContain("constraint-badge-wont");
  });

  // D-1: historical range shown
  it("D-1 historical range is rendered when present", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain("45 days processing");
  });

  // empty state
  it("renders empty-state when no entries", () => {
    const html = renderConstraintInventory({ entries: [], watermark: W });
    expect(html).toContain("No constraints recorded");
  });

  it("contains watermark (DR-7)", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line (I-5)", () => {
    const html = renderConstraintInventory({ entries: makeConstraintEntries(), watermark: W });
    expect(html).toContain(STANDING_LINE);
  });

  // HTML escaping
  it("HTML-escapes constraint actor field", () => {
    const e: ConstraintInventoryEntry = {
      constraintId: "CON-HOME-PREF",
      actor: '<script>alert("xss")</script>',
      boundQuantity: "Take-up",
      bindingMechanismType: "InternalGovernance",
      claimCeiling: "Directional",
      historicalRange: null,
      whatRelaxesIt: "Slot availability.",
      relaxationCost: "None.",
      isCannotOrWont: "wont",
      ratifiedBy: "PENDING",
      provenance: "Measured",
    };
    const html = renderConstraintInventory({ entries: [e], watermark: W });
    expect(html).not.toContain("<script>");
    expect(html).toContain("&lt;script&gt;");
  });
});

// ── Phase 5: K-1 to K-5 per-plan warnings in OptionScreen ───────────────────

const makeParityWarnings = (): FathomWarning[] => [
  {
    type: "ChoiceSetChange",
    warningId: "K1-P-PARITY-CareWorker-with-BAECE",
    description:
      "P-PARITY adds BAECE credential pathway. Workers with BAECE gain access to K12-LT roles (SYN_CRED_ELIGIBILITY R000004). Choice set expands beyond child care.",
    triggerCard: {
      indicator: "CareWorker-with-BAECE credential role set",
      threshold: "K12-LT added to eligible roles",
      reviewDate: "2027-06-30",
      linkedClaimIds: ["C-001"],
      rationale: "K-1: choice set changes before verdict.",
    },
  },
  {
    type: "HiddenAttribute",
    warningId: "K2-P-PARITY-schedule-fit-and-workload-vs-K12",
    description:
      "P-PARITY closes the pay gap with K12 but schedule-fit and workload are not measured in SYN_JOB_ATTRIBUTE for K12-LT. Historical pay gap variation measurable; whether workers switch depends on unmeasured attributes.",
    triggerCard: {
      indicator: "schedule-fit-and-workload-vs-K12 not in SYN_JOB_ATTRIBUTE",
      threshold: "K12-LT absent from SYN_JOB_ATTRIBUTE",
      reviewDate: "2027-06-30",
      linkedClaimIds: ["C-001"],
      rationale: "K-2: plan narrows gap on unmeasured attribute.",
    },
  },
  {
    type: "OutOfRange",
    warningId: "K3-P-PARITY-CCARE-proposed-wage-P-PARITY",
    description:
      "Proposed wage $21.45/hr for P-PARITY exceeds the CCARE historical range (SYN_OCC_WAGE_YR 2020–2024: $13.75–$15.13). No historical precedent for workforce response at this wage level.",
    triggerCard: {
      indicator: "CCARE-proposed-wage-P-PARITY",
      threshold: "Historical max: $15.13/hr",
      reviewDate: "2027-06-30",
      linkedClaimIds: ["C-001"],
      rationale: "K-3: input pushed beyond historical range.",
    },
  },
  {
    type: "SharedPool",
    warningId: "K5-P-PARITY",
    description:
      "P-PARITY draws workers from child care, elder care (NAICS 623110), disability care (NAICS 624120), and public pre-K/K-12 (NAICS 611110). Simultaneous demand growth in any adjacent sector would reduce the pool.",
    triggerCard: {
      indicator: "Shared worker pool: CCARE+ELDER+DISABILITY+K12",
      threshold: "Simultaneous demand shock in adjacent sector",
      reviewDate: "2027-06-30",
      linkedClaimIds: ["C-001"],
      rationale: "K-5: shared pool flag raised.",
    },
  },
];

describe("renderOptionScreen — Phase 5 (K-1 to K-5 per-plan warnings)", () => {
  const parityPlan = { planId: "P-PARITY", description: "Wage parity plan", horizon: 3 };
  const parityVerdict: Verdict = {
    type: "DependsOn",
    variable: "sector-switching-fraction",
    range: [0, 0.8],
  };

  const parityRow = {
    plan: parityPlan,
    verdict: parityVerdict,
    warrantState: "CapacityBounded" as const,
    reachStatement: "Depends on sector switching.",
    conditions: [],
    warnings: makeParityWarnings(),
  };

  // K-1/S12: ChoiceSetChange warning badge rendered for P-PARITY
  it("K-1 renders ChoiceSetChange warning badge for P-PARITY", () => {
    const html = renderOptionScreen({ plans: [parityRow], watermark: W });
    expect(html).toContain("ChoiceSetChange");
    expect(html).toContain("K1-P-PARITY");
  });

  // K-2/S12: HiddenAttribute warning badge rendered for P-PARITY
  it("K-2 renders HiddenAttribute warning badge for P-PARITY", () => {
    const html = renderOptionScreen({ plans: [parityRow], watermark: W });
    expect(html).toContain("HiddenAttribute");
    expect(html).toContain("K2-P-PARITY");
  });

  // K-3/S12: OutOfRange warning badge rendered for P-PARITY
  it("K-3 renders OutOfRange warning badge for P-PARITY", () => {
    const html = renderOptionScreen({ plans: [parityRow], watermark: W });
    expect(html).toContain("OutOfRange");
    expect(html).toContain("K3-P-PARITY");
  });

  // K-5/S12: SharedPool warning badge rendered for P-PARITY
  it("K-5 renders SharedPool warning badge for P-PARITY", () => {
    const html = renderOptionScreen({ plans: [parityRow], watermark: W });
    expect(html).toContain("SharedPool");
    expect(html).toContain("K5-P-PARITY");
  });

  // S12: plan without warnings renders no warning badges
  it("S12 plan without warnings renders no warning badges row", () => {
    const noWarnRow = {
      plan: { planId: "P-STATUS-QUO", description: "Status quo", horizon: 3 },
      verdict: { type: "Misses" as const, reason: "gap", upperBound: 16, target: 359 },
      warrantState: "CapacityBounded" as const,
      reachStatement: "Staff supply ceiling falls short.",
      conditions: [],
      warnings: [],
    };
    const html = renderOptionScreen({ plans: [noWarnRow], watermark: W });
    expect(html).not.toContain("warning-badge");
  });

  // K-7/S12: warning description HTML-escapes correctly and no size for unidentified effect
  it("K-7 warning descriptions are HTML-escaped and show no size for unidentified effect", () => {
    const badWarning: FathomWarning = {
      type: "SharedPool",
      warningId: "K5-TEST",
      description: '<script>alert("xss")</script>',
      triggerCard: makeTriggerCard(),
    };
    const row = {
      plan: parityPlan,
      verdict: parityVerdict,
      warrantState: "CapacityBounded" as const,
      reachStatement: "Depends on sector switching.",
      conditions: [],
      warnings: [badWarning],
    };
    const html = renderOptionScreen({ plans: [row], watermark: W });
    expect(html).not.toContain("<script>");
    expect(html).toContain("&lt;script&gt;");
  });

  // backward compat: works without warnings field
  it("backward compat: renders correctly when warnings field absent", () => {
    const bare = {
      plan: parityPlan,
      verdict: parityVerdict,
      warrantState: "CapacityBounded" as const,
      reachStatement: "Depends on sector switching.",
      conditions: [],
    };
    expect(() => renderOptionScreen({ plans: [bare], watermark: W })).not.toThrow();
  });
});

// ── RivalFramings (FR-L, S11) ───────────────────────────────────────────────

describe("renderRivalFramings", () => {
  const makeObjective = (label: string) => ({
    id: `obj-${label}`,
    label,
    statement: `Statement for ${label}.`,
  });

  const makeFactorRaised = (factor: string, placement: string): FactorPlacementEntry => ({
    factor,
    raisedBy: "SYN Child Care Providers Association",
    placement,
    reason: `Reason for ${factor}.`,
  });

  const makePartyView = (partyId: string, overrides: Partial<FramingPartyView> = {}): FramingPartyView => ({
    partyId,
    partyRole: "provider_association",
    questionRestated: "Under which conditions does closing the wage gap reduce the shortage within three years?",
    causalAccountLabel: "compensation",
    causalAccountAdmitted: true,
    objectives: [makeObjective("provider_viability"), makeObjective("compensation")],
    factorsRaised: [
      { factor: "Regulatory burden", placement: "held_fixed_and_screened", reason: "Held fixed." },
    ],
    ratifiedBy: "Tim Rochford",
    ...overrides,
  });

  const makeDispute = (overrides: Partial<DisputeEntry> = {}): DisputeEntry => ({
    disputeId: "D-1",
    kind: "causal",
    label: "take_up_vs_compensation",
    parties: ["SYN Child Care Providers Association", "SYN Child Care Agency"],
    description: "Both accounts are live.",
    currentState: "live",
    researchOpportunity: "RO-1",
    ...overrides,
  });

  const makeFraming = (): FramingResult => ({
    commonGround: {
      description: "The staffing exclusion holds under every framing.",
      warrantClass: "CapacityBounded",
      holdsUnder: ["SYN Child Care Providers Association", "SYN Child Care Agency", "SYN Families for Child Care"],
      sourceScenario: "S2",
    },
    partyViews: [
      makePartyView("SYN Child Care Providers Association"),
      makePartyView("SYN Child Care Agency", {
        partyRole: "state_agency",
        questionRestated: "Under which conditions does CCAP take-up rise above 25 percent within three years?",
        causalAccountLabel: "take_up",
        factorsRaised: [],
      }),
      makePartyView("SYN Families for Child Care", {
        partyRole: "family_advocacy",
        questionRestated: "Under which conditions does schedule fit exceed 70 percent within three years?",
        causalAccountLabel: "fit_and_durability",
        factorsRaised: [],
      }),
    ],
    disputes: [makeDispute(), makeDispute({ disputeId: "D-3", kind: "value", label: "provider_viability_vs_family_access", currentState: "not_yet_swept", researchOpportunity: null })],
    factorPlacements: [makeFactorRaised("Regulatory burden", "held_fixed_and_screened")],
    ratifiedBy: "Tim Rochford",
  });

  it("contains watermark", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("SYNTHETIC DATA");
  });

  it("contains standing line", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain(STANDING_LINE);
  });

  // L-6: common ground shown first
  it("L-6 renders common ground section", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("Common ground");
    expect(html).toContain("The staffing exclusion holds under every framing.");
  });

  // L-6: common ground lists all parties
  it("L-6 common ground holdsUnder lists all three parties", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("SYN Child Care Providers Association");
    expect(html).toContain("SYN Child Care Agency");
    expect(html).toContain("SYN Families for Child Care");
  });

  // L-2: each party's question is a conditional
  it("L-2 renders each party's restated question", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("Under which conditions does closing the wage gap");
    expect(html).toContain("Under which conditions does CCAP take-up");
  });

  // L-3: causal account label shown with admission status
  it("L-3 renders causal account label and admission status", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("compensation");
    expect(html).toContain("admitted");
  });

  // L-4: objective labels shown
  it("L-4 renders party objective labels", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("provider_viability");
  });

  // L-7: factor placement shown per party
  it("L-7 renders factor placement for factors raised by party", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("Regulatory burden");
    expect(html).toContain("held_fixed_and_screened");
  });

  // L-8: causal dispute shown with research opportunity
  it("L-8 renders causal dispute with research opportunity link", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("take_up_vs_compensation");
    expect(html).toContain("causal");
    expect(html).toContain("RO-1");
  });

  // L-8: value dispute with not_yet_swept shows human-readable label; raw state absent
  it("L-8 renders not_yet_swept value dispute as 'not yet tested' text; swept_not_arbitrated absent", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("provider_viability_vs_family_access");
    expect(html).toContain("value");
    expect(html).toContain("not yet tested: a difference in values, which evidence cannot settle");
    expect(html).not.toContain("swept_not_arbitrated");
  });

  // A-5, L-1: illustrative notice appears before common ground
  it("A-5 L-1 illustrative notice is rendered before common ground", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("Illustrative framings. These three parties are invented");
    const noticeIdx = html.indexOf("Illustrative framings");
    const groundIdx = html.indexOf("Common ground");
    expect(noticeIdx).toBeGreaterThan(-1);
    expect(groundIdx).toBeGreaterThan(-1);
    expect(noticeIdx).toBeLessThan(groundIdx);
  });

  // A-5: fixture contains none of the three old party names
  it("A-5 register fixture contains none of the three old party names", async () => {
    const { readFile } = await import("node:fs/promises");
    const yaml = await readFile(
      new URL("../../fixtures/syn-state/framing-register.yaml", import.meta.url),
      "utf8"
    );
    expect(yaml).not.toContain("MN Provider Association");
    expect(yaml).not.toContain("MN DHS");
    expect(yaml).not.toContain("MN Families United");
  });

  // I-5: throws when question contains forbidden term
  it("I-5 throws when party question contains forbidden forecast term", () => {
    expect(() =>
      renderRivalFramings({
        framing: {
          ...makeFraming(),
          partyViews: [makePartyView("SYN Child Care Agency", { questionRestated: "Will the shortage end by 2027?" })],
        },
        watermark: W,
      })
    ).toThrow(/check_render/);
  });

  // S11: all three parties visible in one render
  it("S11 renders all three parties' views with common ground and disputes", () => {
    const html = renderRivalFramings({ framing: makeFraming(), watermark: W });
    expect(html).toContain("What each party sees");
    expect(html).toContain("Disputes between framings");
    expect(html).toContain("SYN Child Care Providers Association");
    expect(html).toContain("SYN Families for Child Care");
  });
});
