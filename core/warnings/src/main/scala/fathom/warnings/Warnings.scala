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
    linkedClaimIds: Vector[String]
): Option[ChoiceSetChange] =
  val added   = after.filterNot(before.contains)
  val removed = before.filterNot(after.contains)
  if added.isEmpty && removed.isEmpty then None
  else
    Some(ChoiceSetChange(
      warningId = s"K1-${plan.planId}-$actorType",
      actorType = actorType,
      addedOptions = added,
      removedOptions = removed,
      description = s"This plan changes choice set for $actorType: " +
        s"${added.size} added, ${removed.size} removed.",
      triggerCard = TriggerCard(
        indicator = s"Jobs open to $actorType",
        threshold = s"Any change from baseline",
        reviewDate = reviewDate,
        linkedClaimIds = linkedClaimIds,
        rationale = "New job options are recorded before testing. Rule K-1."
      )
    ))

// K-2, K-7: Hidden attribute warning — fires only when the attribute drove
// historical choices (attributeHistoricalVariation > 0.0) and other attributes
// did not vary enough to be weighed independently (otherAttributesVaried = false).
// When the attribute never varied historically, there is no basis to infer it
// drove choices, so the warning would assert an unidentified weight (K-7).
def hiddenAttributeWarning(
    plan: Plan,
    attributeLabel: String,
    attributeHistoricalVariation: Double, // 0.0 = no historical variation recorded
    otherAttributesVaried: Boolean,       // true = other attributes co-vary; can't isolate
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]
): Option[HiddenAttribute] =
  if attributeHistoricalVariation <= 0.0 || otherAttributesVaried then None
  else
    Some(HiddenAttribute(
      warningId = s"K2-${plan.planId}-$attributeLabel",
      attributeLabel = attributeLabel,
      planId = plan.planId,
      description = s"This plan may narrow the gap on '$attributeLabel', " +
        "which is not measured in the available data. " +
        "Historical variation recorded; other attributes did not vary enough to separate the effect.",
      triggerCard = TriggerCard(
        indicator = s"Records for $attributeLabel",
        threshold = "Any plan effect claimed on this attribute",
        reviewDate = reviewDate,
        linkedClaimIds = linkedClaimIds,
        rationale = "Not in the records; not assumed to be zero. Rule K-2."
      )
    ))

// K-3: Out-of-range warning
def outOfRangeWarning(
    inputId: String,
    historicalRange: (Double, Double),
    projectedValue: Double,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]
): Option[OutOfRange] =
  val (lo, hi) = historicalRange
  if projectedValue >= lo && projectedValue <= hi then None
  else
    Some(OutOfRange(
      warningId = s"K3-$inputId",
      inputId = inputId,
      historicalRange = historicalRange,
      projectedValue = projectedValue,
      description =
        f"Proposed pay of $$${projectedValue}%.2f an hour is above the range ($$${lo}%.2f–$$${hi}%.2f) in the records.",
      triggerCard = TriggerCard(
        indicator = f"Proposed pay of $$${projectedValue}%.2f an hour",
        threshold = f"Pay of $$${lo}%.2f–$$${hi}%.2f an hour in the records",
        reviewDate = reviewDate,
        linkedClaimIds = linkedClaimIds,
        rationale =
          f"Proposed pay of $$${projectedValue}%.2f is above any in the records ($$${lo}%.2f–$$${hi}%.2f). Rule K-3."
      )
    ))

// K-4: Responder held fixed warning
def responderHeldFixedWarning(
    actorId: String,
    heldFixedAs: String,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]
): Option[ResponderHeldFixed] =
  Some(ResponderHeldFixed(
    warningId = s"K4-$actorId",
    actorId = actorId,
    heldFixedAs = heldFixedAs,
    description = s"Actor '$actorId' is modelled as fixed environment '$heldFixedAs'; " +
      "strategic response is not modelled.",
    triggerCard = TriggerCard(
      indicator = s"Actor '$actorId' response",
      threshold = "Any plan that changes incentives for this actor",
      reviewDate = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale = "K-4: held-fixed authorities may respond; flag before verdict."
    )
  ))

// K-5: Shared pool warning (wraps the flag from core/interface)
def sharedPoolWarningFromFlag(
    flag: SharedPoolWarning,
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]
): SharedPool =
  SharedPool(
    warningId = s"K5-${flag.affectedSectors.mkString("-")}",
    affectedSectors = flag.affectedSectors.map(_.toString),
    description = flag.description,
    triggerCard = TriggerCard(
      indicator = "Supply from child care and adjoining sectors",
      threshold = "Any plan drawing workers from more than one sector",
      reviewDate = reviewDate,
      linkedClaimIds = linkedClaimIds,
      rationale =
        "Workers are counted once; plans drawing from adjacent sectors may face a smaller pool if those sectors also grow. Rule K-5."
    )
  )

// ─── Collect all warnings for a plan run ──────────────────────────────────────

final case class WarningSet(warnings: Vector[FathomWarning])

// hiddenAttributes entries: (attributeLabel, historicalVariation, otherAttributesVaried)
def generateWarnings(
    plan: Plan,
    sharedPoolFlag: Option[SharedPoolWarning],
    choiceSetChanges: Vector[(String, Vector[OptionId], Vector[OptionId])],
    hiddenAttributes: Vector[(String, Double, Boolean)],
    outOfRangeInputs: Vector[(String, (Double, Double), Double)],
    heldFixedActors: Vector[(String, String)],
    reviewDate: java.time.LocalDate,
    linkedClaimIds: Vector[String]
): WarningSet =
  val ws    = scala.collection.mutable.ArrayBuffer.empty[FathomWarning]
  val plans = Vector(plan.planId)
  for (actorType, before, after) <- choiceSetChanges do
    choiceSetChangeWarning(plan, actorType, before, after, reviewDate, linkedClaimIds)
      .foreach(w => ws.addOne(w.copy(informsPlans = plans)))
  for (attr, variation, otherVaried) <- hiddenAttributes do
    hiddenAttributeWarning(plan, attr, variation, otherVaried, reviewDate, linkedClaimIds)
      .foreach(w => ws.addOne(w.copy(informsPlans = plans)))
  for (inputId, range, projected) <- outOfRangeInputs do
    outOfRangeWarning(inputId, range, projected, reviewDate, linkedClaimIds)
      .foreach(w => ws.addOne(w.copy(informsPlans = plans)))
  for (actorId, heldAs) <- heldFixedActors do
    responderHeldFixedWarning(actorId, heldAs, reviewDate, linkedClaimIds)
      .foreach(w => ws.addOne(w.copy(informsPlans = plans)))
  sharedPoolFlag.foreach { flag =>
    ws.addOne(sharedPoolWarningFromFlag(flag, reviewDate, linkedClaimIds).copy(informsPlans =
      plans
    ))
  }
  WarningSet(ws.toVector)
