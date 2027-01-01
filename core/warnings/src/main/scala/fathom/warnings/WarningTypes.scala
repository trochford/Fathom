package fathom.warnings

import fathom.types.*
import fathom.sweep.*
import fathom.engine.individual.*

// ─── Five warning types (FR-K) ────────────────────────────────────────────────

sealed trait FathomWarning:
  def warningId: String
  def description: String
  def triggerCard: TriggerCard
  def informsPlans: Vector[String]

// K-1: Plan changes the choice set for some actor type before the verdict is run.
final case class ChoiceSetChange(
    warningId: String,
    actorType: String,
    addedOptions: Vector[OptionId],
    removedOptions: Vector[OptionId],
    description: String,
    triggerCard: TriggerCard,
    informsPlans: Vector[String] = Vector.empty
) extends FathomWarning

// K-2: Plan narrows gap on an attribute not measured in the data.
final case class HiddenAttribute(
    warningId: String,
    attributeLabel: String,
    planId: String,
    description: String,
    triggerCard: TriggerCard,
    informsPlans: Vector[String] = Vector.empty
) extends FathomWarning

// K-3: Input pushed beyond the historical range.
final case class OutOfRange(
    warningId: String,
    inputId: String,
    historicalRange: (Double, Double),
    projectedValue: Double,
    description: String,
    triggerCard: TriggerCard,
    informsPlans: Vector[String] = Vector.empty
) extends FathomWarning

// K-4: An authority is modelled as a fixed environment (not a responding actor).
final case class ResponderHeldFixed(
    warningId: String,
    actorId: String,
    heldFixedAs: String,
    description: String,
    triggerCard: TriggerCard,
    informsPlans: Vector[String] = Vector.empty
) extends FathomWarning

// K-5: Shared worker pool flag raised.
final case class SharedPool(
    warningId: String,
    affectedSectors: Vector[String],
    description: String,
    triggerCard: TriggerCard,
    informsPlans: Vector[String] = Vector.empty
) extends FathomWarning

// ─── Trigger card (K-6) ───────────────────────────────────────────────────────
// Each warning carries a trigger card: indicator, threshold, review date, claims.

final case class TriggerCard(
    indicator: String,
    threshold: String,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String],
    rationale: String
)
