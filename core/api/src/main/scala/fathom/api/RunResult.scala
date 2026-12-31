package fathom.api

import fathom.types.*
import fathom.engine.collective.{StaffNeeded, StaffAvailable}
import fathom.sweep.{SweepResult, Plan, MeasurementDefinition}
import fathom.warnings.{
  FathomWarning,
  TriggerCard,
  ChoiceSetChange,
  HiddenAttribute,
  OutOfRange,
  SharedPool,
  ResponderHeldFixed
}
import fathom.ledger.{Ledger, ClaimRecord}

// ─── Run result types (C16, I-1, NF-1) ───────────────────────────────────────
// Everything in a RunResult is computed — no literals survive into the snapshot.

final case class AccountResult(
    accountId: String,
    description: String,
    floor: StaffNeeded,
    ceiling: StaffAvailable,
    verdict: Verdict,
    isConsensus: Boolean // C-2: true if all plans agree on this account's verdict
)

final case class PlanRunResult(
    plan: Plan,
    floor: StaffNeeded,      // DEF-STAFFED floor
    ceiling: StaffAvailable, // ceiling at low weight point
    verdict: Verdict,
    warrantState: WarrantState,
    reachStatement: String,
    conditions: Vector[String],
    accountResults: Vector[AccountResult],     // C-1: per-account breakdown
    costOfWaiting: Option[String],             // E-5
    actionItems: Vector[String],               // S4 / E-5 action items
    dependsOnTriggerCard: Option[TriggerCard], // E-4
    warnings: Vector[FathomWarning]            // K-1 to K-5: rule-driven per-plan (Phase 5)
)

final case class MeasurementDefResult(
    definition: MeasurementDefinition,
    floor: StaffNeeded,
    verdictForWagePlan: Verdict, // S1: show DependsOn threshold per definition
    thresholdNote: String
)

// ─── S7: Connected sector / shared worker pool (F-1, F-2, F-3) ───────────────

final case class SectorStudy(
    studyId: String,
    question: String,
    informsPlans: Vector[String],
    indicativeCost: String
)

final case class SharedWorkerPoolInfo(
    sectors: Vector[String],
    sharedAssumption: String,
    sectorsDrawnFrom: Map[String, Vector[String]], // planId → sectors used
    sharedStudy: SectorStudy
)

// ─── S8: Constraint inventory (D-1, D-2, D-5, D-6) ──────────────────────────

final case class ConstraintInventoryEntry(
    constraintId: String,
    actor: String,
    boundQuantity: String,
    bindingMechanismType: String, // EmpiricalCapacity|InternalGovernance|ExternalEnforcement|…
    claimCeiling: String,
    historicalRange: Option[String],
    whatRelaxesIt: String,
    relaxationCost: String,
    isCannotOrWont: String, // "cannot" | "wont"
    ratifiedBy: String,
    provenance: String
)

// ─── C-4, S5: Rerun result ────────────────────────────────────────────────────

final case class RerunVerdictChange(
    planId: String,
    before: Verdict,
    after: Verdict,
    status: String // "unchanged" | "changed" | "now-open"
)

final case class RerunResult(
    addedAccountId: String,
    addedAccountDescription: String,
    changes: Vector[RerunVerdictChange],
    rerunTimeMs: Long
)

// ─── G-1, G-2, S6: Event fire result ─────────────────────────────────────────

final case class ClaimReassessment(
    claimId: String,
    warrantState: String,
    validityState: String,
    dependencyPath: Vector[String]
)

final case class EventFireResult(
    eventId: String,
    eventType: String,
    description: String,
    affectedClaims: Vector[ClaimReassessment],
    unaffectedClaims: Vector[String],
    firedAt: String
)

// ─── H-1, H-2, H-3, S9: Research menu ───────────────────────────────────────

final case class VerdictMove(
    planId: String,
    from: String,
    to: String,
    condition: String
)

final case class ResearchMenuEntry(
    id: String,
    rank: Int,                      // H-2: decision relevance rank
    awarenessOrFit: Option[String], // "awareness" | "fit" | null
    concept: String,                // short concept label
    question: String,
    discriminatingDesign: String,
    indicativeCostRange: Option[String], // "$400k–$600k" or None when not yet costed
    durationMonths: Int,
    isMeasurementGap: Boolean,             // H-3
    verdicsCouldMove: Vector[VerdictMove], // H-1
    linkedClaimIds: Vector[String],
    ratifiedBy: String
)

// ─── S11: Rival framings (FR-L, A-5, L-1 to L-10, RFA) ──────────────────────

final case class FramingObjective(
    id: String,
    label: String,
    statement: String,
    technical: Option[String] = None
)

final case class FramingFactorRaised(
    factor: String,
    placement: String, // "core" | "connected_system" | "held_fixed_and_screened" | "out_of_scope" | "measurement_gap" | "core_constraint"
    reason: String,
    technical: Option[String] = None
)

final case class FramingPartyView(
    partyId: String,
    partyRole: String,
    questionRestated: String,
    causalAccountLabel: String,
    causalAccountAdmitted: Boolean,
    objectives: Vector[FramingObjective],
    factorsRaised: Vector[FramingFactorRaised],
    ratifiedBy: String,
    technical: Option[String] = None
)

final case class DisputeEntry(
    disputeId: String,
    kind: String, // "causal" | "value" | "measurement" | "position" | "scope"
    label: String,
    parties: Vector[String],
    description: String,
    technical: Option[String] = None,
    currentState: String, // "live" | "not_yet_swept" | "swept_not_arbitrated" | "resolved"
    researchOpportunity: Option[String] // links to RO-* id
)

final case class FactorPlacementEntry(
    factor: String,
    raisedBy: String,
    placement: String,
    reason: String,
    technical: Option[String] = None
)

final case class FramingCommonGround(
    description: String,
    warrantClass: String, // must match the S2 exclusion warrant
    holdsUnder: Vector[String],
    sourceScenario: String
)

final case class FramingResult(
    commonGround: FramingCommonGround,
    partyViews: Vector[FramingPartyView],
    disputes: Vector[DisputeEntry],
    factorPlacements: Vector[FactorPlacementEntry],
    ratifiedBy: String
)

// ─── C2: two-world comparison (S10 harness) ───────────────────────────────────

final case class WorldComparison(
    planId: String,
    worldAVerdict: Verdict,
    worldBVerdict: Verdict,
    indistinguishable: Boolean,         // true → cannot tell the worlds apart on this plan
    discriminatingStudy: Option[String] // research opportunity that would separate them
)

// ─── Main run result ──────────────────────────────────────────────────────────

final case class RunResult(
    syntheticFlag: Boolean,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String,
    evidenceCutoff: String,
    question: String,
    questioner: String,
    floor: StaffNeeded,                // minimum over all age mixes (used for exclusion)
    staffedFloorTodayMix: StaffNeeded, // today's-mix floor (illustrative; not used for exclusion)
    ceiling: StaffAvailable,           // ceiling at base wage (subsidy plan)
    sweepResult: SweepResult,
    warnings: Vector[FathomWarning],
    plans: Vector[PlanRunResult],
    claims: Vector[ClaimRecord],
    ledger: Ledger,
    measurementDefs: Vector[MeasurementDefResult],         // S1: licensed vs staffed side by side
    connectedSectorInfo: SharedWorkerPoolInfo,             // S7: shared worker pool (F-1, F-3)
    constraintInventory: Vector[ConstraintInventoryEntry], // S8: constraint inventory (D-1, D-5)
    researchMenu: Vector[ResearchMenuEntry],               // S9: research menu (H-1, H-2, H-3)
    framingResult: Option[FramingResult],                  // S11: rival framings (FR-L, L-1–L-10)
    targetSlots: Int,    // sum of SLOT_DELTA (2500) — not yet in manifest as a number
    horizonYears: Double // from manifest.horizon.years
)
