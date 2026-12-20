package fathom.engine.collective

import munit.FunSuite
import fathom.types.{
  AccountingExcluded,
  CapacityBounded,
  Directional,
  MechanismExcluded,
  Provenance
}
import java.time.LocalDate

class CollectiveEngineTest extends FunSuite:

  // ─── MN Rules 9502 ratios (demonstrator fixture) ──────────────────────────

  val mnRatios: RatioRules = RatioRules(
    ratioByAgeBand = Map("INF" -> 4.0, "TOD" -> 7.0, "PRE" -> 10.0, "SCH" -> 15.0),
    source = "MN Rules 9502.0435",
    effectiveDate = LocalDate.of(2018, 1, 1)
  )

  val identityMix: AgeMix = AgeMix(Map(
    "INF" -> 1.0,
    "TOD" -> 1.0,
    "PRE" -> 1.0,
    "SCH" -> 1.0
  ))

  // ─── staffFloor ───────────────────────────────────────────────────────────

  // D-3, S1: staff_floor minimises over all feasible age mixes
  test("staffFloor computes N_min from MN 9502 ratios") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("INF" -> 100, "TOD" -> 140, "PRE" -> 200, "SCH" -> 300),
      description = "Plan A slot delta"
    )
    val floor = staffFloor(slots, mnRatios, Vector(identityMix))
    // ceil(100/4) + ceil(140/7) + ceil(200/10) + ceil(300/15) = 25 + 20 + 20 + 20 = 85
    assertEquals(floor.value, 85)
    assert(floor.conditions.nonEmpty, "conditions must be non-empty (S1)")
  }

  // staff_floor: ratio ceiling with fractional bands rounds up (conservative)
  test("staffFloor rounds up fractional staff need") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("INF" -> 5),
      description = "Infant-only partial group"
    )
    val floor = staffFloor(slots, mnRatios, Vector(identityMix))
    // ceil(5/4) = 2
    assertEquals(floor.value, 2)
  }

  // staff_floor: missing ratio band defaults to 1:1 (conservative fallback)
  test("staffFloor defaults to 1:1 for unknown age band") {
    val slots = SlotDelta(
      slotsByAgeBand = Map("UNKNOWN_BAND" -> 10),
      description = "Unknown band"
    )
    val floor = staffFloor(slots, mnRatios, Vector(identityMix))
    // ratio defaults to 1.0 → ceil(10/1) = 10
    assertEquals(floor.value, 10)
  }

  // D-3: floor minimises over multiple age mixes (defect 3 regression)
  test("D-3 staffFloor minimises over feasible age mixes") {
    val slots =
      SlotDelta(slotsByAgeBand = Map("INF" -> 100, "SCH" -> 100), description = "mix test")
    val heavyInfant = AgeMix(Map("INF" -> 2.0, "SCH" -> 0.5)) // more infants: expensive (25+7=32)
    val heavySch =
      AgeMix(Map("INF" -> 0.5, "SCH" -> 2.0)) // more school-age: cheaper (13+14=27? recalc)
    // INF ratio=4, SCH ratio=15
    // heavyInfant: ceil(100*2/4) + ceil(100*0.5/15) = ceil(50)+ceil(3.3) = 50+4 = 54
    // heavySch:    ceil(100*0.5/4) + ceil(100*2/15) = ceil(12.5)+ceil(13.3) = 13+14 = 27
    val floor = staffFloor(slots, mnRatios, Vector(heavyInfant, heavySch))
    assertEquals(floor.value, 27)
  }

  // ─── staffCeiling ─────────────────────────────────────────────────────────

  // D-3, E-3, S1: ceiling is max net growth over horizon, not max total headcount (defect 2)
  test("D-3 staffCeiling computes max net growth over horizon") {
    val pools = Map("CCARE" -> WorkerPool(
      sector = "CCARE",
      headcountByYear = Map(2021 -> 480, 2022 -> 490, 2023 -> 510),
      scope = "MN"
    ))
    val ceiling = staffCeiling(
      pools,
      Set(2021, 2022, 2023),
      WageProposal(20.0, "USD/hr", Provenance.Stipulated),
      horizon = 1
    )
    // 2021→2022: +10; 2022→2023: +20; max = 20
    assertEquals(ceiling.value, 20)
    assert(ceiling.conditions.nonEmpty, "conditions must be non-empty (S1)")
  }

  // D-3: wage filter excludes years where actual wage exceeded proposed wage (defect 1)
  test("D-3 staffCeiling excludes growth pairs where actual wage exceeds proposed") {
    val pools = Map("CCARE" -> WorkerPool(
      sector = "CCARE",
      headcountByYear = Map(2021 -> 480, 2022 -> 490, 2023 -> 510),
      wageByYear = Map(2021 -> 15.0, 2022 -> 18.0, 2023 -> 25.0), // 2023 above proposal
      scope = "MN"
    ))
    // proposedWage=20.0: eligible years are those where wageByYear<=20 → {2021, 2022}
    // Only valid pair: 2021→2022 (both eligible, horizon=1) → growth=10
    // 2022→2023 excluded (2023 wage 25>20)
    val ceiling = staffCeiling(
      pools,
      Set(2021, 2022, 2023),
      WageProposal(20.0, "USD/hr", Provenance.Stipulated),
      horizon = 1
    )
    assertEquals(ceiling.value, 10)
  }

  test("staffCeiling returns 0 when no valid start→end pairs exist") {
    val pools = Map("CCARE" -> WorkerPool("CCARE", Map(2021 -> 480), "MN"))
    // Set(2025) has no pair 2025→2026 (2026 not in set), so growth = 0
    val ceiling = staffCeiling(
      pools,
      Set(2025),
      WageProposal(20.0, "USD/hr", Provenance.Stipulated),
      horizon = 1
    )
    assertEquals(ceiling.value, 0)
  }

  // ─── excludeIfStaffingGap (S2 — CapacityBounded) ─────────────────────────

  // D-2, E-3, S2: gap comparison is CapacityBounded (assumes historical range transfers)
  test("D-2 excludeIfStaffingGap uses CapacityBounded warrant when gap exists (S2)") {
    val floor   = StaffNeeded(85, Vector("plan A, MN 9502"))
    val ceiling = StaffAvailable(60, Vector("historical max 2023"))
    excludeIfStaffingGap(floor, ceiling) match
      case Some(excl) =>
        assertEquals(excl.warrantState, CapacityBounded)
        assertEquals(excl.floor.value, 85)
        assertEquals(excl.ceiling.value, 60)
        assert(excl.conditions.nonEmpty, "exclusion must carry conditions (S1)")
      case None => fail("Expected exclusion when floor > ceiling")
  }

  // S2
  test("excludeIfStaffingGap returns None when no gap") {
    val floor   = StaffNeeded(50, Vector("plan B"))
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
      constraintId = "CR-01",
      actor = "PROV",
      boundQuantity = "staffed slots",
      mechanism = MechanismType.AccountingIdentity,
      historicalRange = (400.0, 600.0),
      transferAssumption = None,
      relaxationOptions = Vector.empty,
      scope = "Minnesota",
      provenance = fathom.types.Provenance.Measured,
      ratifiedBy = "Tim Rochford",
      ratifiedAt = LocalDate.of(2026, 12, 16)
    )
    assertEquals(typeMechanism(cr), MechanismType.AccountingIdentity)
  }

  // ─── relaxation options (D-6) ─────────────────────────────────────────────

  // D-6: relaxation options attach to each constrained slot
  test("ConstraintRecord carries relaxation options for constrained slots") {
    val relaxations = Vector(
      RelaxationOption(
        description = "Relax infant staff:child ratio from 1:4 to 1:6",
        estimatedCost = None,
        provenance = fathom.types.Provenance.Stipulated
      ),
      RelaxationOption(
        description = "Allow multi-site combined staffing",
        estimatedCost = None,
        provenance = fathom.types.Provenance.Stipulated
      )
    )
    val cr = ConstraintRecord(
      constraintId = "CR-INF-RATIO",
      actor = "PROV",
      boundQuantity = "infant staffed slots",
      mechanism = MechanismType.AccountingIdentity,
      historicalRange = (400.0, 600.0),
      transferAssumption = None,
      relaxationOptions = relaxations,
      scope = "Minnesota",
      provenance = fathom.types.Provenance.Measured,
      ratifiedBy = "Tim Rochford",
      ratifiedAt = LocalDate.of(2026, 12, 16)
    )
    assertEquals(cr.relaxationOptions.size, 2)
    assert(cr.relaxationOptions.head.description.nonEmpty)
  }

  // ─── Property tests for defects 1–3 (D-3) ────────────────────────────────
  // Tested over a fixed grid of wage values in lieu of property-based generators
  // (no new test dependencies permitted per repository rules).

  val propertyPool: WorkerPool = WorkerPool(
    sector = "CCARE",
    headcountByYear = Map(2019 -> 400, 2020 -> 420, 2021 -> 440, 2022 -> 450, 2023 -> 460),
    scope = "MN",
    wageByYear = Map(2019 -> 14.0, 2020 -> 15.0, 2021 -> 16.0, 2022 -> 17.0, 2023 -> 18.0)
  )

  val propertyYears: Set[Int] = Set(2019, 2020, 2021, 2022, 2023)

  val propertySlots: SlotDelta = SlotDelta(
    slotsByAgeBand = Map("INF" -> 100, "PRE" -> 200, "SCH" -> 300),
    description = "property test slots"
  )

  val wageGrid: Vector[Double] = Vector(10.0, 13.0, 15.0, 17.0, 20.0, 25.0, 30.0)

  // D-3: floor and ceiling are non-negative for all wage levels (same units: net new staff)
  test("D-3 floor and ceiling are non-negative across all tested wages") {
    val floor = staffFloor(propertySlots, mnRatios, Vector(identityMix))
    assert(floor.value >= 0, s"floor must be non-negative, got ${floor.value}")
    for wage <- wageGrid do
      val ceiling = staffCeiling(
        Map("CCARE" -> propertyPool),
        propertyYears,
        WageProposal(wage, "USD/hr", Provenance.Stipulated),
        horizon = 1
      )
      assert(
        ceiling.value >= 0,
        s"ceiling must be non-negative at wage $wage, got ${ceiling.value}"
      )
  }

  // D-3: raising the proposed wage never lowers the ceiling (monotone in wage)
  test("D-3 raising proposed wage never lowers the ceiling") {
    val ceilings = wageGrid.map { wage =>
      staffCeiling(
        Map("CCARE" -> propertyPool),
        propertyYears,
        WageProposal(wage, "USD/hr", Provenance.Stipulated),
        horizon = 1
      ).value
    }
    for (lo, hi) <- ceilings.zip(ceilings.tail) do
      assert(lo <= hi, s"ceiling must be non-decreasing in wage; got $lo then $hi")
  }
