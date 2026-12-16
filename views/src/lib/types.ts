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
  triggerCard: TriggerCard;
}

export interface ClaimRecord {
  claimId: string;
  warrantState: WarrantState;
  validityState: ValidityState;
  evidenceCutoff: string;
  registeredAt: string;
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

// Watermark metadata (DR-7, NF-1)
export interface Watermark {
  syntheticFlag: boolean;
  assumptionsVersion: string;
  dataVersion: string;
  evidenceCutoff: string;
  coreVersion: string;
}

// Research opportunity (FR-H, H-3)
export interface ResearchOpportunity {
  gapId: string;
  concept: string;
  expectedTable: string | null;
  expectedColumn: string | null;
  reason: string | null;
}
