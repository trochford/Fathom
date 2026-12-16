package fathom.engine.collective

import munit.FunSuite
import fathom.types.{AccountingExcluded, CapacityBounded, Directional, MechanismExcluded}
import java.time.LocalDate

class CollectiveEngineTest extends FunSuite:

  // ─── MN Rules 9502 ratios (demonstrator fixture) ──────────────────────────

  val mnRatios: RatioRules = RatioRules(
    ratioByAgeBand = Map("INF" -> 4.0, "TOD" -> 7.0, "PRE" -> 10.0, "SCH" -> 15.0),
    source         = "MN Rules 9502.0435",
    effectiveDate  = LocalDate.of(2018, 1, 1))

  val identityMix: AgeMix = AgeMix(Map(
    "INF" -> 1.0, "TOD" -> 1.0, "PRE" -> 1.0, "SCH" -> 1.0))

  // ─── staffFloor ───────────────────────────────────────────────────────────

  // D-3, S1; staff_floor
  test("staffFloor computes N_min from MN 9502 ratios") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("INF" -> 100, "TOD" -> 140, "PRE" -> 200, "SCH" -> 300),
      description    = "Plan A slot delta")
    val floor = staffFloor(slots, mnRatios, identityMix)
    // ceil(100/4) + ceil(140/7) + ceil(200/10) + ceil(300/15) = 25 + 20 + 20 + 20 = 85
    assertEquals(floor.value, 85)
    assert(floor.conditions.nonEmpty, "conditions must be non-empty (S1)")
  }

  // staff_floor: ratio ceiling with fractional bands rounds up (conservative)
  test("staffFloor rounds up fractional staff need") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("INF" -> 5),
      description    = "Infant-only partial group")
    val floor = staffFloor(slots, mnRatios, identityMix)
    // ceil(5/4) = 2
    assertEquals(floor.value, 2)
  }

  // staff_floor: missing ratio band defaults to 1:1 (conservative fallback)
  test("staffFloor defaults to 1:1 for unknown age band") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("UNKNOWN_BAND" -> 10),
      description    = "Unknown band")
    val floor = staffFloor(slots, mnRatios, identityMix)
    // ratio defaults to 1.0 → ceil(10/1) = 10
    assertEquals(floor.value, 10)
  }

  // ─── staffCeiling ─────────────────────────────────────────────────────────

  // D-3, S1; staff_ceiling
  test("staffCeiling computes S_max from historical headcounts") {
    val pools = Map("CCARE" -> WorkerPool(
      sector          = "CCARE",
      headcountByYear = Map(2021 -> 480, 2022 -> 490, 2023 -> 500),
      scope           = "MN"))
    val ceiling = staffCeiling(pools, Set(2021, 2022, 2023),
                               WageProposal(20.0, "USD/hr", fathom.types.Provenance.Stipulated))
    assertEquals(ceiling.value, 500)
    assert(ceiling.conditions.nonEmpty, "conditions must be non-empty (S1)")
  }

  test("staffCeiling returns 0 when no historical years match") {
    val pools = Map("CCARE" -> WorkerPool("CCARE", Map(2021 -> 480), "MN"))
    val ceiling = staffCeiling(pools, Set(2025, 2026),
                               WageProposal(20.0, "USD/hr", fathom.types.Provenance.Stipulated))
    assertEquals(ceiling.value, 0)
  }

  // ─── excludeIfStaffingGap (S2 — AccountingExcluded) ──────────────────────

  // S2; FR-E-3; staff_floor; staff_ceiling
  test("excludeIfStaffingGap returns Some(StaffingExclusion) when gap exists (S2)") {
    val floor   = StaffNeeded(85,  Vector("plan A, MN 9502"))
    val ceiling = StaffAvailable(60, Vector("historical max 2023"))
    excludeIfStaffingGap(floor, ceiling) match
      case Some(excl) =>
        assertEquals(excl.warrantState, AccountingExcluded)
        assertEquals(excl.floor.value, 85)
        assertEquals(excl.ceiling.value, 60)
        assert(excl.conditions.nonEmpty, "exclusion must carry conditions (S1)")
      case None => fail("Expected exclusion when floor > ceiling")
  }

  // S2
  test("excludeIfStaffingGap returns None when no gap") {
    val floor   = StaffNeeded(50,  Vector("plan B"))
    val ceiling = StaffAvailable(80, Vector("expanded pool"))
    assertEquals(excludeIfStaffingGap(floor, ceiling), None)
  }

  test("excludeIfStaffingGap returns None when floor equals ceiling") {
    val floor   = StaffNeeded(70, Vector("exact fit"))
    val ceiling = StaffAvailable(70, Vector("exact pool"))
    assertEquals(excludeIfStaffingGap(floor, ceiling), None)
  }

  // ─── claimCeiling / mechanism typing (CBS §18) ───────────────────────────

  // B-3, D-1: de jure rule (AccountingIdentity) and de facto capacity
  // (EmpiricalCapacity) produce separate warrant states
  test("AccountingIdentity mechanism maps to AccountingExcluded warrant") {
    assertEquals(claimCeiling(MechanismType.AccountingIdentity), AccountingExcluded)
  }

  test("EmpiricalCapacity mechanism maps to CapacityBounded warrant") {
    assertEquals(claimCeiling(MechanismType.EmpiricalCapacity), CapacityBounded)
  }

  test("ExternalEnforcement mechanism maps to MechanismExcluded warrant") {
    assertEquals(claimCeiling(MechanismType.ExternalEnforcement), MechanismExcluded)
  }

  test("Convention mechanism maps to Directional warrant (weakest)") {
    assertEquals(claimCeiling(MechanismType.Convention), Directional)
  }

  // ─── typeMechanism pass-through ───────────────────────────────────────────

  // D-1: typeMechanism classifies every constraint record
  test("typeMechanism returns mechanism from constraint record") {
    val cr = ConstraintRecord(
      constraintId        = "CR-01",
      actor               = "PROV",
      boundQuantity       = "staffed slots",
      mechanism           = MechanismType.AccountingIdentity,
      historicalRange     = (400.0, 600.0),
      transferAssumption  = None,
      relaxationOptions   = Vector.empty,
      scope               = "Minnesota",
      provenance          = fathom.types.Provenance.Measured,
      ratifiedBy          = "Tim Rochford",
      ratifiedAt          = LocalDate.of(2026, 12, 16))
    assertEquals(typeMechanism(cr), MechanismType.AccountingIdentity)
  }

  // ─── relaxation options (D-6) ─────────────────────────────────────────────

  // D-6: relaxation options attach to each constrained slot
  test("ConstraintRecord carries relaxation options for constrained slots") {
    val relaxations = Vector(
      RelaxationOption(
        description   = "Relax infant staff:child ratio from 1:4 to 1:6",
        estimatedCost = None,
        provenance    = fathom.types.Provenance.Stipulated),
      RelaxationOption(
        description   = "Allow multi-site combined staffing",
        estimatedCost = None,
        provenance    = fathom.types.Provenance.Stipulated))
    val cr = ConstraintRecord(
      constraintId        = "CR-INF-RATIO",
      actor               = "PROV",
      boundQuantity       = "infant staffed slots",
      mechanism           = MechanismType.AccountingIdentity,
      historicalRange     = (400.0, 600.0),
      transferAssumption  = None,
      relaxationOptions   = relaxations,
      scope               = "Minnesota",
      provenance          = fathom.types.Provenance.Measured,
      ratifiedBy          = "Tim Rochford",
      ratifiedAt          = LocalDate.of(2026, 12, 16))
    assertEquals(cr.relaxationOptions.size, 2)
    assert(cr.relaxationOptions.head.description.nonEmpty)
  }
