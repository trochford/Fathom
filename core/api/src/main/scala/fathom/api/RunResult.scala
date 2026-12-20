package fathom.api

import fathom.types.*
import fathom.engine.collective.{StaffNeeded, StaffAvailable}
import fathom.sweep.{SweepResult, Plan}
import fathom.warnings.FathomWarning
import fathom.ledger.{Ledger, ClaimRecord}

// ─── Run result types (Phase 1: C16, I-1, NF-1) ──────────────────────────────
// Everything in a RunResult is computed — no literals survive into the snapshot.

final case class PlanRunResult(
    plan: Plan,
    floor: StaffNeeded,
    ceiling: StaffAvailable,
    verdict: Verdict,
    warrantState: WarrantState,
    reachStatement: String,
    conditions: Vector[String]
)

final case class RunResult(
    syntheticFlag: Boolean,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String,
    evidenceCutoff: String,
    question: String,
    questioner: String,
    floor: StaffNeeded,      // overall floor across all plans
    ceiling: StaffAvailable, // ceiling for the base plan (subsidy-only)
    sweepResult: SweepResult,
    warnings: Vector[FathomWarning],
    plans: Vector[PlanRunResult],
    claims: Vector[ClaimRecord],
    ledger: Ledger
)
