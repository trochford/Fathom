// Generated read-only types from schemas/ledger/ and schemas/core-tables/.
// Views NEVER construct core types — they read them (C0, boundaries in root CLAUDE.md).

export type WarrantState =
  | "AccountingExcluded"
  | "CapacityBounded"
  | "MechanismExcluded"
  | "Bounds"
  | "Directional"
  | "Contested";

export type ValidityState = "Current" | "Aging" | "UnderReassessment" | "Stale";

export type Provenance =
  | "Stipulated"
  | "Measured"
  | "Elicited"
  | "Estimated"
  | "Assumed"
  | "Imported";

// FR-E-2 verdict classes
export type Verdict =
  | { type: "HoldsUp"; reach: string }
  | { type: "Misses"; reason: string; upperBound: number; target: number }
  | { type: "DependsOn"; variable: string; range: [number, number] }
  | { type: "CannotTellYet"; openLimits: string[] };

export type WarningType =
  | "ChoiceSetChange"
  | "HiddenAttribute"
  | "OutOfRange"
  | "ResponderHeldFixed"
  | "SharedPool";

export interface TriggerCard {
  indicator: string;
  threshold: string;
  reviewDate: string;
  linkedClaimIds: string[];
  rationale: string;
}

export interface FathomWarning {
  type: WarningType;
  warningId: string;
  description: string;
  informsPlans: string[];
  triggerCard: TriggerCard;
}

export interface DependencyEdge {
  type: "measurement" | "rule" | "assumption" | "account" | "claim";
  datasetId?: string;
  fieldId?: string;
  ruleDocId?: string;
  ruleSection?: string;
  assumptionId?: string;
  accountId?: string;
  claimId?: string;
}

export interface ClaimRecord {
  claimId: string;
  warrantState: WarrantState;
  validityState: ValidityState;
  evidenceCutoff: string;
  registeredAt: string;
  dependencies?: {
    claimId: string;
    dependsOn: DependencyEdge[];
  };
}

export interface SweepResult {
  verdict: Verdict;
  coreVersion: string;
  manifestVersion: string;
  dataVersion: string;
}

export interface Plan {
  planId: string;
  description: string;
  horizon: number;
}

export interface Account {
  accountId: string;
  description: string;
  units: string;
}

// C-1: per-account result row in a plan row
export interface AccountResult {
  accountId: string;
  description: string;
  floor: number;
  ceiling: number;
  verdict: Verdict;
  isConsensus: boolean; // C-2: true when all plans agree on this account
}

// S1: measurement definition result — licensed vs staffed side by side
export interface MeasurementDefResult {
  definitionId: string;
  outcomeLabel: string;
  floor: number;
  verdictForWagePlan: Verdict;
  thresholdNote: string;
  ratifiedBy?: string;
  ratifiedAt?: string;
}

// Watermark metadata (DR-7, NF-1)
export interface Watermark {
  syntheticFlag: boolean;
  assumptionsVersion: string;
  dataVersion: string;
  evidenceCutoff: string;
  coreVersion: string;
}

// H-1, H-2, H-3, S9: Research menu
export interface VerdictMove {
  planId: string;
  from: string;
  to: string;
  condition: string;
}

export interface ResearchMenuEntry {
  id: string;
  rank: number;
  awarenessOrFit: string | null; // "awareness" | "fit" | null
  concept: string;
  question: string;
  discriminatingDesign: string;
  indicativeCostRange: string | null;
  durationMonths: number;
  isMeasurementGap: boolean;
  verdicsCouldMove: VerdictMove[];
  linkedClaimIds: string[];
  ratifiedBy: string;
}

// S7: shared worker pool (F-1, F-2, F-3)
export interface SectorStudy {
  studyId: string;
  question: string;
  informsPlans: string[];
  indicativeCost: string;
}

export interface SharedWorkerPoolInfo {
  sectors: string[];
  sharedAssumption: string;
  sectorsDrawnFrom: Record<string, string[]>; // planId → sectors
  sharedStudy: SectorStudy;
}

// S8: constraint inventory (D-1, D-2, D-5, D-6)
export interface ConstraintInventoryEntry {
  constraintId: string;
  actor: string;
  boundQuantity: string;
  bindingMechanismType: string;
  claimCeiling: string;
  historicalRange: string | null;
  whatRelaxesIt: string;
  relaxationCost: string;
  isCannotOrWont: "cannot" | "wont";
  ratifiedBy: string;
  provenance: string;
}

// C-4, S5: rerun result
export interface RerunVerdictChange {
  planId: string;
  before: Verdict;
  after: Verdict;
  status: "unchanged" | "changed" | "now-open";
}

export interface RerunResult {
  addedAccountId: string;
  addedAccountDescription: string;
  changes: RerunVerdictChange[];
  rerunTimeMs: number;
}

// G-1, G-2, S6: event fire result
export interface ClaimReassessment {
  claimId: string;
  warrantState: string;
  validityState: string;
  dependencyPath: string[];
}

export interface EventFireResult {
  eventId: string;
  eventType: string;
  description: string;
  affectedClaims: ClaimReassessment[];
  unaffectedClaims: string[];
  firedAt: string;
}

// FR-L, A-5, S11: Rival framings (L-1 to L-10, RFA)
export interface FramingObjective {
  id: string;
  label: string;
  statement: string;
  technical?: string;
}

export interface FramingFactorRaised {
  factor: string;
  placement: string; // "core" | "connected_system" | "held_fixed_and_screened" | "out_of_scope" | "measurement_gap" | "core_constraint"
  reason: string;
  technical?: string;
}

export interface FramingPartyView {
  partyId: string;
  partyRole: string;
  questionRestated: string;
  causalAccountLabel: string;
  causalAccountAdmitted: boolean;
  objectives: FramingObjective[];
  factorsRaised: FramingFactorRaised[];
  ratifiedBy: string;
  technical?: string;
}

export interface DisputeEntry {
  disputeId: string;
  kind: string; // "causal" | "value" | "measurement" | "position" | "scope"
  label: string;
  parties: string[];
  description: string;
  technical?: string;
  currentState: string; // "live" | "not_yet_swept" | "swept_not_arbitrated" | "resolved"
  researchOpportunity: string | null;
}

export interface FactorPlacementEntry {
  factor: string;
  raisedBy: string;
  placement: string;
  reason: string;
  technical?: string;
}

export interface FramingCommonGround {
  description: string;
  warrantClass: string;
  holdsUnder: string[];
  sourceScenario: string;
}

export interface FramingResult {
  commonGround: FramingCommonGround;
  partyViews: FramingPartyView[];
  disputes: DisputeEntry[];
  factorPlacements: FactorPlacementEntry[];
  ratifiedBy: string;
}

// PlanRow: one row in the option screen (I-1, C-1, C-2, E-4, E-5, S4, K-1 to K-5)
export interface PlanRow {
  plan: Plan;
  verdict: Verdict;
  warrantState: WarrantState;
  reachStatement: string;    // must pass check_render
  conditions: string[];
  // Phase 2 extensions (optional for backward compat with tests)
  accountResults?: AccountResult[];          // C-1
  costOfWaiting?: string | null;             // E-5
  actionItems?: string[];                    // S4
  dependsOnTriggerCard?: TriggerCard | null; // E-4
  warnings?: FathomWarning[];               // K-1 to K-5 (Phase 5)
}
