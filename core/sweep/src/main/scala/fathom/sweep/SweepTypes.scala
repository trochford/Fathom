package fathom.sweep

import fathom.types.*
import fathom.engine.collective.*
import fathom.interface.*

// ─── Sweep domain types (FR-E) ────────────────────────────────────────────────
// Five dimensions: accounts × scenarios × definitions × weight ranges × weightings

// ─── Account dimension ────────────────────────────────────────────────────────
// FR-E-1: at least 7 accounts

final case class Account(
    accountId: String,
    description: String,
    units: String,
    scope: String,
    provenance: Provenance)

// ─── Scenario dimension ───────────────────────────────────────────────────────

final case class Scenario(
    scenarioId: String,         // S1–S12
    description: String,
    assumptions: Vector[String],
    heldFixed: Vector[String])

// ─── Measurement definition dimension (FR-A-2) ────────────────────────────────
// Alternative definitions per outcome; each records the definition choice.

final case class MeasurementDefinition(
    definitionId: String,
    outcomeLabel: String,
    description: String,
    choiceRationale: String,
    ratifiedBy: String,
    ratifiedAt: java.time.LocalDate)

// ─── Unidentified weight dimension (K-7) ──────────────────────────────────────
// Swept over a range; never estimated. The range itself must be traceable.

final case class WeightRange(
    variableId: String,
    low: Double,
    high: Double,
    source: String,
    provenance: Provenance)

final case class WeightPoint(variableId: String, value: Double)

// ─── Objective-weighting dimension (FR-L-4) ──────────────────────────────────
// Each party's weighting; each weighting vector carries the party's name.

final case class ObjectiveWeighting(
    party: String,
    weights: Map[MotiveDomain, Double],  // party's objective weights
    source: String,
    provenance: Provenance)

// ─── Plan ─────────────────────────────────────────────────────────────────────

final case class Plan(
    planId: String,
    description: String,
    interventions: Vector[String],
    horizon: Int)                        // years

// ─── Cell: one intersection of all sweep dimensions ──────────────────────────

final case class SweepCell(
    plan: Plan,
    account: Account,
    scenario: Scenario,
    definition: MeasurementDefinition,
    weightPoint: WeightPoint,
    weighting: ObjectiveWeighting,
    result: CellResult)

final case class CellResult(
    value: Double,
    target: Double,
    upperBound: Double,
    openLimits: Vector[String],          // factors whose weight the records cannot identify
    warrantState: WarrantState,
    conditions: Vector[String])

// ─── Sweep result ─────────────────────────────────────────────────────────────

final case class SweepResult(
    cells: Vector[SweepCell],
    verdict: Verdict,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String)
