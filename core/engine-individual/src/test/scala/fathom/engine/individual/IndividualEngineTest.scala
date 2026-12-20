package fathom.engine.individual

import munit.FunSuite
import fathom.types.{Constraint, Provenance}
import java.time.LocalDate

class IndividualEngineTest extends FunSuite:

  // ─── Shared fixtures ───────────────────────────────────────────────────────

  val ccapRules: EligibilityRules = EligibilityRules(
    incomeThreshold = 85.0, // % SMI
    maxChildAge = 12,
    residencyRequired = true,
    effectiveDate = LocalDate.of(2024, 7, 1),
    source = "MN Statutes §119B.09"
  )

  val standardSchedule: WorkSchedule = WorkSchedule(
    hoursPerWeek = 40.0,
    earlyStart = false,
    lateEnd = false,
    weekendWork = false
  )

  val earlySchedule: WorkSchedule = WorkSchedule(
    hoursPerWeek = 40.0,
    earlyStart = true,
    lateEnd = false,
    weekendWork = false
  )

  def family(
      income: Double,
      ages: Vector[Int],
      schedule: WorkSchedule = standardSchedule
  ): FamilyRecord =
    FamilyRecord(
      familyId = fathom.types.PersonId("FAM-001"),
      incomeLevel = income,
      childAges = ages,
      workSchedule = schedule,
      location = GeoLocation("27053", 20, Provenance.Measured),
      provenance = Provenance.Measured
    )

  def arrangement(
      hours: WorkSchedule,
      countyFips: String = "27053",
      travelMin: Int = 15
  ): ArrangementRecord =
    ArrangementRecord(
      arrangementId = "ARR-001",
      providerType = "CCC",
      hoursOffered = hours,
      location = GeoLocation(countyFips, travelMin, Provenance.Measured),
      provenance = Provenance.Measured
    )

  // ─── eligibilityConstraint ────────────────────────────────────────────────

  // FR-D-5; CCAP eligibility (MN 119B)
  test("eligible family returns Soft constraint (zero shadow price)") {
    val f = family(income = 70.0, ages = Vector(3, 5))
    eligibilityConstraint(f, ccapRules) match
      case Constraint.Soft(_) => ()
      case c                  => fail(s"Expected Soft but got $c")
  }

  test("over-income family returns Hard constraint") {
    val f = family(income = 90.0, ages = Vector(3))
    eligibilityConstraint(f, ccapRules) match
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  test("over-age child returns Hard constraint") {
    val f = family(income = 70.0, ages = Vector(13))
    eligibilityConstraint(f, ccapRules) match
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  test("family with mixed ages: over-age sibling returns Hard") {
    val f = family(income = 70.0, ages = Vector(4, 14))
    eligibilityConstraint(f, ccapRules) match
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  // ─── scheduleFitConstraint ────────────────────────────────────────────────

  // FR-D-5; ST-3
  test("arrangement with matching hours returns Soft") {
    val arr = arrangement(standardSchedule)
    scheduleFitConstraint(arr, standardSchedule) match
      case Constraint.Soft(_) => ()
      case c                  => fail(s"Expected Soft but got $c")
  }

  test("arrangement lacking early-morning hours returns Hard (ST-3)") {
    val arr = arrangement(standardSchedule) // earlyStart = false
    scheduleFitConstraint(arr, earlySchedule) match // family needs earlyStart
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  test("arrangement with more hours than family needs returns Soft") {
    val arr =
      arrangement(WorkSchedule(50.0, earlyStart = true, lateEnd = true, weekendWork = false))
    scheduleFitConstraint(arr, standardSchedule) match
      case Constraint.Soft(_) => ()
      case c                  => fail(s"Expected Soft but got $c")
  }

  // ─── locationConstraint ───────────────────────────────────────────────────

  test("provider within travel time returns Soft") {
    val f = family(70.0, Vector(3)) // family at travelTimeMinutes = 20
    val inv = ProviderInventory(
      providers = Vector(arrangement(standardSchedule, travelMin = 10)),
      coverageScope = "MN Metro"
    )
    locationConstraint(f, inv) match
      case Constraint.Soft(_) => ()
      case c                  => fail(s"Expected Soft but got $c")
  }

  test("no provider within travel time returns Hard") {
    val f = family(70.0, Vector(3)) // travelTimeMinutes = 20
    val inv = ProviderInventory(
      providers = Vector(arrangement(standardSchedule, travelMin = 25)),
      coverageScope = "MN Metro"
    )
    locationConstraint(f, inv) match
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  test("empty provider inventory returns Hard") {
    val f   = family(70.0, Vector(3))
    val inv = ProviderInventory(providers = Vector.empty, coverageScope = "MN")
    locationConstraint(f, inv) match
      case Constraint.Hard(_) => ()
      case c                  => fail(s"Expected Hard but got $c")
  }

  // ─── entryExitRates ───────────────────────────────────────────────────────

  test("entry and exit rates computed from historical headcounts") {
    val workers = Vector(
      WorkforceRecord(fathom.types.PersonId("W1"), "CCARE", Some(2021), None, Provenance.Measured),
      WorkforceRecord(
        fathom.types.PersonId("W2"),
        "CCARE",
        Some(2022),
        Some(2022),
        Provenance.Measured
      ),
      WorkforceRecord(fathom.types.PersonId("W3"), "CCARE", None, Some(2023), Provenance.Measured),
      WorkforceRecord(fathom.types.PersonId("W4"), "CCARE", Some(2023), None, Provenance.Measured)
    )
    val rates = entryExitRates(workers, Set(2021, 2022, 2023))
    // 3 enterers across 3 years, 4 workers total → entry rate = 3/(3*4) = 0.25
    // 2 exiters  across 3 years, 4 workers total → exit rate  = 2/(3*4) ≈ 0.167
    assert(rates.entryRatePerYear > 0.0, "entry rate must be positive")
    assert(rates.exitRatePerYear > 0.0, "exit rate must be positive")
    assertEquals(rates.historicalYears, Set(2021, 2022, 2023))
    assert(rates.conditions.nonEmpty, "conditions must be non-empty")
  }

  test("no matching historical years gives zero rates") {
    val workers = Vector(
      WorkforceRecord(fathom.types.PersonId("W1"), "CCARE", Some(2019), None, Provenance.Measured)
    )
    val rates = entryExitRates(workers, Set(2021, 2022, 2023))
    assertEquals(rates.entryRatePerYear, 0.0)
    assertEquals(rates.exitRatePerYear, 0.0)
  }
