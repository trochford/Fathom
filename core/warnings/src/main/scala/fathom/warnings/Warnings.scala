package fathom.warnings

import fathom.types.*
import fathom.sweep.*
import fathom.manifest.*
import fathom.engine.individual.*
import fathom.engine.collective.*
import fathom.interface.*

// ─── Warning generation (FR-K) ────────────────────────────────────────────────
// Rule-driven from manifest + inventory + records. Never estimates unmeasured
// weights (K-7). Each function returns a warning or None; callers collect all.

// K-1: Choice-set change warning
def choiceSetChangeWarning(
    plan: Plan,
    actorType: String,
    before: Vector[OptionId],
    after: Vector[OptionId],
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): Option[ChoiceSetChange] =
  val added   = after.filterNot(before.contains)
  val removed = before.filterNot(after.contains)
  if added.isEmpty && removed.isEmpty then None
  else Some(ChoiceSetChange(
    warningId     = s"K1-${plan.planId}-$actorType",
    actorType     = actorType,
    addedOptions  = added,
    removedOptions = removed,
    description   = s"Plan ${plan.planId} changes choice set for $actorType: " +
                    s"${added.size} added, ${removed.size} removed.",
    triggerCard   = TriggerCard(
      indicator      = s"Choice set size for $actorType",
      threshold      = s"Any change from baseline",
      reviewDate     = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale      = "K-1: choice-set changes must be computed before the verdict.")))

// K-2: Hidden attribute warning
def hiddenAttributeWarning(
    plan: Plan,
    attributeLabel: String,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): Option[HiddenAttribute] =
  Some(HiddenAttribute(
    warningId       = s"K2-${plan.planId}-$attributeLabel",
    attributeLabel  = attributeLabel,
    planId          = plan.planId,
    description     = s"Plan ${plan.planId} may narrow the gap on '$attributeLabel', " +
                      "which is not measured in the available data.",
    triggerCard     = TriggerCard(
      indicator      = s"Coverage of '$attributeLabel'",
      threshold      = "Any plan effect claimed on this attribute",
      reviewDate     = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale      = "K-2: unmeasured attributes must be flagged, never estimated.")))

// K-3: Out-of-range warning
def outOfRangeWarning(
    inputId: String,
    historicalRange: (Double, Double),
    projectedValue: Double,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): Option[OutOfRange] =
  val (lo, hi) = historicalRange
  if projectedValue >= lo && projectedValue <= hi then None
  else Some(OutOfRange(
    warningId       = s"K3-$inputId",
    inputId         = inputId,
    historicalRange = historicalRange,
    projectedValue  = projectedValue,
    description     = s"$inputId projected at $projectedValue, outside historical " +
                      s"range [$lo, $hi].",
    triggerCard     = TriggerCard(
      indicator      = inputId,
      threshold      = s"Outside [$lo, $hi]",
      reviewDate     = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale      = "K-3: extrapolation must be flagged.")))

// K-4: Responder held fixed warning
def responderHeldFixedWarning(
    actorId: String,
    heldFixedAs: String,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): Option[ResponderHeldFixed] =
  Some(ResponderHeldFixed(
    warningId   = s"K4-$actorId",
    actorId     = actorId,
    heldFixedAs = heldFixedAs,
    description = s"Actor '$actorId' is modelled as fixed environment '$heldFixedAs'; " +
                  "strategic response is not modelled.",
    triggerCard = TriggerCard(
      indicator      = s"Actor '$actorId' response",
      threshold      = "Any plan that changes incentives for this actor",
      reviewDate     = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale      = "K-4: held-fixed authorities may respond; flag before verdict.")))

// K-5: Shared pool warning (wraps the flag from core/interface)
def sharedPoolWarningFromFlag(
    flag: SharedPoolWarning,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): SharedPool =
  SharedPool(
    warningId       = s"K5-${flag.affectedSectors.mkString("-")}",
    affectedSectors = flag.affectedSectors.map(_.toString),
    description     = flag.description,
    triggerCard     = TriggerCard(
      indicator      = "Care-worker pool cross-sector demand",
      threshold      = "Any plan drawing workers from more than one sector",
      reviewDate     = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale      = "K-5: shared-pool capacity may be over-counted."))

// ─── Collect all warnings for a plan run ──────────────────────────────────────

final case class WarningSet(warnings: Vector[FathomWarning])

def generateWarnings(
    plan: Plan,
    sharedPoolFlag: Option[SharedPoolWarning],
    choiceSetChanges: Vector[(String, Vector[OptionId], Vector[OptionId])],
    hiddenAttributes: Vector[String],
    outOfRangeInputs: Vector[(String, (Double, Double), Double)],
    heldFixedActors: Vector[(String, String)],
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]): WarningSet =
  val ws = scala.collection.mutable.ArrayBuffer.empty[FathomWarning]
  for (actorType, before, after) <- choiceSetChanges do
    choiceSetChangeWarning(plan, actorType, before, after, reviewDate, linkedClaimIds)
      .foreach(ws.addOne)
  for attr <- hiddenAttributes do
    hiddenAttributeWarning(plan, attr, reviewDate, linkedClaimIds).foreach(ws.addOne)
  for (inputId, range, projected) <- outOfRangeInputs do
    outOfRangeWarning(inputId, range, projected, reviewDate, linkedClaimIds)
      .foreach(ws.addOne)
  for (actorId, heldAs) <- heldFixedActors do
    responderHeldFixedWarning(actorId, heldAs, reviewDate, linkedClaimIds)
      .foreach(ws.addOne)
  sharedPoolFlag.foreach { flag =>
    ws.addOne(sharedPoolWarningFromFlag(flag, reviewDate, linkedClaimIds))
  }
  WarningSet(ws.toVector)
