package fathom.framing

import fathom.types.*

// ─── Framing register (FR-L, RFA) ─────────────────────────────────────────────
// Each party submits a Framing. Disputes are opened when framings conflict.
// Arbitration produces Placements that say where each factor goes.

// ─── Framing entry ────────────────────────────────────────────────────────────

final case class FramingEntry(
    framingId: String,
    party: String,
    submittedAt: java.time.LocalDate,
    question: String,                     // the legislative question as this party sees it
    decomposition: FramingDecomposition,
    provenance: Provenance)               // must be Stipulated (party name required)

final case class FramingDecomposition(
    observations: Vector[String],         // empirical claims the party accepts
    question: String,                     // how the party frames the question
    accounts: Vector[String],             // accounts the party considers relevant
    objectives: Vector[String],           // objectives the party holds
    levers: Vector[String],               // levers the party says the plan can pull
    factors: Vector[String])              // factors the party raises as relevant

// ─── Dispute ─────────────────────────────────────────────────────────────────

sealed trait DisputeKind
case object MeasurementDispute  extends DisputeKind  // empirical claims conflict
case object CausalDispute       extends DisputeKind  // causal chain differs
case object ValueDispute        extends DisputeKind  // objectives differ
case object PositionDispute     extends DisputeKind  // lever scope differs
case object ScopeDispute        extends DisputeKind  // geographic/demographic scope

sealed trait DisputeRoute
case object StandardRoute       extends DisputeRoute  // arbitration panel
case object ExpertReferral      extends DisputeRoute  // refer to domain expert
case object MeasurementReview   extends DisputeRoute  // request re-measurement
case object ScopeNegotiation    extends DisputeRoute  // parties negotiate scope

sealed trait DisputeState
case object Open                extends DisputeState
case object UnderReview         extends DisputeState
case object Resolved            extends DisputeState

final case class Dispute(
    disputeId: String,
    parties: Vector[String],
    kind: DisputeKind,
    description: String,
    route: DisputeRoute,
    state: DisputeState,
    openedAt: java.time.LocalDate,
    resolvedAt: Option[java.time.LocalDate],
    resolution: Option[String])

// ─── Placement ────────────────────────────────────────────────────────────────
// Where each raised factor goes in the analysis after arbitration.

sealed trait PlacementDecision
final case class PlacedInAccount(accountId: String)  extends PlacementDecision
final case class PlacedInScenario(scenarioId: String) extends PlacementDecision
final case class DeferredPending(reason: String)       extends PlacementDecision
final case class OutOfScope(reason: String)            extends PlacementDecision

final case class Placement(
    placementId: String,
    factor: String,
    submittingParty: String,
    decision: PlacementDecision,
    decidedBy: String,
    decidedAt: java.time.LocalDate,
    rationale: String)

// ─── Framing register ─────────────────────────────────────────────────────────

final case class FramingRegister(
    framings: Vector[FramingEntry],
    disputes: Vector[Dispute],
    placements: Vector[Placement])
