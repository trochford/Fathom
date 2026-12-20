package fathom.api

import fathom.types.*
import fathom.engine.collective.{StaffNeeded, StaffAvailable}
import fathom.sweep.{SweepResult, Plan, MeasurementDefinition}
import fathom.warnings.{FathomWarning, TriggerCard}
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
    accountResults: Vector[AccountResult],    // C-1: per-account breakdown
    costOfWaiting: Option[String],            // E-5
    actionItems: Vector[String],              // S4 / E-5 action items
    dependsOnTriggerCard: Option[TriggerCard] // E-4
)

final case class MeasurementDefResult(
    definition: MeasurementDefinition,
    floor: StaffNeeded,
    verdictForWagePlan: Verdict, // S1: show DependsOn threshold per definition
    thresholdNote: String
)

final case class RunResult(
    syntheticFlag: Boolean,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String,
    evidenceCutoff: String,
    question: String,
    questioner: String,
    floor: StaffNeeded,      // DEF-STAFFED floor (overall)
    ceiling: StaffAvailable, // ceiling at base wage (subsidy plan)
    sweepResult: SweepResult,
    warnings: Vector[FathomWarning],
    plans: Vector[PlanRunResult],
    claims: Vector[ClaimRecord],
    ledger: Ledger,
    measurementDefs: Vector[MeasurementDefResult] // S1: licensed vs staffed side by side
)
