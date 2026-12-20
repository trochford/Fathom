package fathom.warnings

import munit.FunSuite
import fathom.types.{Provenance, CapacityBounded, OptionId}
import fathom.sweep.Plan
import fathom.interface.{SharedPoolWarning, CareSubsector}
import java.time.LocalDate

class WarningsTest extends FunSuite:

  val reviewDate: LocalDate      = LocalDate.of(2027, 6, 1)
  val planA: Plan                = Plan("PLAN-A", "wage supplement", Vector.empty, 3)
  val noClaimIds: Vector[String] = Vector.empty

  // ─── K-1: ChoiceSetChange ────────────────────────────────────────────────

  // K-1
  test("choiceSetChangeWarning returns None when sets are identical") {
    val opts = Vector(OptionId("OPT1"), OptionId("OPT2"))
    assertEquals(
      choiceSetChangeWarning(planA, "FAMILY", opts, opts, reviewDate, noClaimIds),
      None
    )
  }

  // K-1
  test("choiceSetChangeWarning returns Some when option added") {
    val before = Vector(OptionId("OPT1"))
    val after  = Vector(OptionId("OPT1"), OptionId("OPT2"))
    choiceSetChangeWarning(planA, "FAMILY", before, after, reviewDate, noClaimIds) match
      case Some(w) =>
        assertEquals(w.addedOptions.size, 1)
        assertEquals(w.removedOptions.size, 0)
        assert(w.triggerCard.reviewDate == reviewDate)
      case None => fail("Expected ChoiceSetChange warning")
  }

  // K-1
  test("choiceSetChangeWarning returns Some when option removed") {
    val before = Vector(OptionId("OPT1"), OptionId("OPT2"))
    val after  = Vector(OptionId("OPT1"))
    choiceSetChangeWarning(planA, "FAMILY", before, after, reviewDate, noClaimIds) match
      case Some(w) =>
        assertEquals(w.addedOptions.size, 0)
        assertEquals(w.removedOptions.size, 1)
      case None => fail("Expected ChoiceSetChange warning")
  }

  // ─── K-2: HiddenAttribute ────────────────────────────────────────────────

  // K-2, K-7: fires only when attribute drove historical choices and others didn't co-vary
  test(
    "K-2 hiddenAttributeWarning fires when attribute has historical variation and others did not co-vary"
  ) {
    hiddenAttributeWarning(
      planA,
      "cultural_linguistic_match",
      attributeHistoricalVariation = 0.15,
      otherAttributesVaried = false,
      reviewDate,
      noClaimIds
    ) match
      case Some(w) =>
        assertEquals(w.attributeLabel, "cultural_linguistic_match")
        assertEquals(w.planId, "PLAN-A")
      case None => fail("Expected HiddenAttribute warning")
  }

  // K-2, K-7: returns None when attribute has no historical variation (no basis for K-2)
  test("K-2 hiddenAttributeWarning returns None when attribute has no historical variation") {
    assertEquals(
      hiddenAttributeWarning(
        planA,
        "cultural_linguistic_match",
        attributeHistoricalVariation = 0.0,
        otherAttributesVaried = false,
        reviewDate,
        noClaimIds
      ),
      None
    )
  }

  // K-7: returns None when other attributes also varied (effect can't be isolated)
  test("K-7 hiddenAttributeWarning returns None when other attributes co-varied") {
    assertEquals(
      hiddenAttributeWarning(
        planA,
        "cultural_linguistic_match",
        attributeHistoricalVariation = 0.15,
        otherAttributesVaried = true,
        reviewDate,
        noClaimIds
      ),
      None
    )
  }

  // ─── K-3: OutOfRange ─────────────────────────────────────────────────────

  // K-3
  test("outOfRangeWarning returns None when value is within range") {
    assertEquals(
      outOfRangeWarning("WAGE_GAP", (0.10, 0.25), 0.15, reviewDate, noClaimIds),
      None
    )
  }

  // K-3
  test("outOfRangeWarning returns Some when value exceeds historical high") {
    outOfRangeWarning("WAGE_GAP", (0.10, 0.25), 0.40, reviewDate, noClaimIds) match
      case Some(w) =>
        assertEquals(w.inputId, "WAGE_GAP")
        assertEquals(w.projectedValue, 0.40)
      case None => fail("Expected OutOfRange warning")
  }

  // K-3
  test("outOfRangeWarning returns Some when value is below historical low") {
    outOfRangeWarning("WAGE_GAP", (0.10, 0.25), 0.05, reviewDate, noClaimIds) match
      case Some(w) => assert(w.projectedValue < 0.10)
      case None    => fail("Expected OutOfRange warning")
  }

  // ─── K-4: ResponderHeldFixed ─────────────────────────────────────────────

  // K-4
  test("responderHeldFixedWarning always returns Some") {
    responderHeldFixedWarning("MN_DHS", "environment", reviewDate, noClaimIds) match
      case Some(w) =>
        assertEquals(w.actorId, "MN_DHS")
        assertEquals(w.heldFixedAs, "environment")
      case None => fail("Expected ResponderHeldFixed warning")
  }

  // ─── K-5: SharedPool ─────────────────────────────────────────────────────

  // K-5, K-6
  test("sharedPoolWarningFromFlag wraps SharedPoolWarning correctly") {
    val flag = SharedPoolWarning(
      affectedSectors = Vector(CareSubsector.ChildCare, CareSubsector.ElderCare),
      description = "Plan draws from both ChildCare and ElderCare pools",
      warrantState = CapacityBounded
    )
    val w = sharedPoolWarningFromFlag(flag, reviewDate, noClaimIds)
    assertEquals(w.affectedSectors.size, 2)
    assert(w.triggerCard.rationale.contains("K-5"))
  }

  // ─── generateWarnings ─────────────────────────────────────────────────────

  // FR-K, E-4, K-6
  test("generateWarnings collects all applicable warnings") {
    val sharedFlag = Some(SharedPoolWarning(
      Vector(CareSubsector.ChildCare, CareSubsector.PreK),
      "overlap",
      CapacityBounded
    ))
    val ws = generateWarnings(
      plan = planA,
      sharedPoolFlag = sharedFlag,
      choiceSetChanges =
        Vector(("FAMILY", Vector(OptionId("O1")), Vector(OptionId("O1"), OptionId("O2")))),
      hiddenAttributes =
        Vector((
          "cultural_linguistic_match",
          0.15,
          false
        )), // variation=0.15, others did not co-vary
      outOfRangeInputs = Vector(("WAGE_GAP", (0.10, 0.25), 0.40)),
      heldFixedActors = Vector(("MN_DHS", "environment")),
      reviewDate = reviewDate,
      linkedClaimIds = noClaimIds
    )
    // 1 K1 + 1 K2 + 1 K3 + 1 K4 + 1 K5 = 5 warnings
    assertEquals(ws.warnings.size, 5)
  }

  test("generateWarnings returns empty set when no warnings apply") {
    val ws = generateWarnings(
      plan = planA,
      sharedPoolFlag = None,
      choiceSetChanges =
        Vector(("FAMILY", Vector(OptionId("O1")), Vector(OptionId("O1")))), // no change
      hiddenAttributes =
        Vector(("cultural_linguistic_match", 0.0, false)),         // no variation = no warning
      outOfRangeInputs = Vector(("WAGE_GAP", (0.10, 0.25), 0.15)), // in range
      heldFixedActors = Vector.empty,
      reviewDate = reviewDate,
      linkedClaimIds = noClaimIds
    )
    assertEquals(ws.warnings.size, 0)
  }
