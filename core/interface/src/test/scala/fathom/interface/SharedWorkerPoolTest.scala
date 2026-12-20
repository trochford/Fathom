package fathom.interface

import munit.FunSuite
import fathom.types.{Provenance, CapacityBounded}
import java.time.LocalDate

class SharedWorkerPoolTest extends FunSuite:

  val sectors: Vector[SubsectorRecord] = Vector(
    SubsectorRecord(
      CareSubsector.ChildCare,
      Map(2021 -> 500, 2022 -> 510),
      "MN",
      Provenance.Measured
    ),
    SubsectorRecord(
      CareSubsector.ElderCare,
      Map(2021 -> 300, 2022 -> 290),
      "MN",
      Provenance.Measured
    ),
    SubsectorRecord(CareSubsector.DisabilityCare, Map(2022 -> 150), "MN", Provenance.Estimated)
  )

  // FR-F-1
  test("buildSharedPool aggregates headcounts across all years") {
    val pool = buildSharedPool(sectors, LocalDate.of(2024, 12, 1))
    // 2021: 500+300 = 800; 2022: 510+290+150 = 950
    assertEquals(pool.totalByYear.get(2021), Some(800))
    assertEquals(pool.totalByYear.get(2022), Some(950))
  }

  // FR-F-1: weakest provenance propagates
  test("buildSharedPool uses weakest provenance across sectors") {
    val pool = buildSharedPool(sectors, LocalDate.of(2024, 12, 1))
    // Measured(rank=1) + Estimated(rank=3) → weakest (most uncertain) is Estimated
    assertEquals(pool.provenance, Provenance.Estimated)
  }

  test("buildSharedPool with Assumed sector returns Assumed as weakest") {
    val withAssumed =
      sectors :+ SubsectorRecord(CareSubsector.PreK, Map(2022 -> 100), "MN", Provenance.Assumed)
    val pool = buildSharedPool(withAssumed, LocalDate.of(2024, 12, 1))
    assertEquals(pool.provenance, Provenance.Assumed)
  }

  // F-3, K-5; F-2
  test("sharedPoolFlag returns Some when plan draws from multiple sectors") {
    val pool = buildSharedPool(sectors, LocalDate.of(2024, 12, 1))
    val demand = PlanWorkerDemand(
      planId = "PLAN-A",
      demandBySubsector = Map(CareSubsector.ChildCare -> 50, CareSubsector.ElderCare -> 20)
    )
    sharedPoolFlag(demand, pool) match
      case Some(w) =>
        assert(w.affectedSectors.size == 2)
        assertEquals(w.warrantState, CapacityBounded)
      case None => fail("Expected SharedPoolWarning for multi-sector demand")
  }

  // K-5
  test("sharedPoolFlag returns None for single-sector demand") {
    val pool   = buildSharedPool(sectors, LocalDate.of(2024, 12, 1))
    val demand = PlanWorkerDemand("PLAN-B", Map(CareSubsector.ChildCare -> 50))
    assertEquals(sharedPoolFlag(demand, pool), None)
  }

  test("sharedPoolFlag returns None when demand is zero in all sectors") {
    val pool = buildSharedPool(sectors, LocalDate.of(2024, 12, 1))
    val demand =
      PlanWorkerDemand("PLAN-C", Map(CareSubsector.ChildCare -> 0, CareSubsector.ElderCare -> 0))
    assertEquals(sharedPoolFlag(demand, pool), None)
  }
