package fathom.sweep

import munit.FunSuite
import fathom.types.*
import java.time.LocalDate

class SweepTest extends FunSuite:

  // ─── Shared fixtures ───────────────────────────────────────────────────────

  def cell(
      value: Double,
      target: Double,
      upper: Double,
      openLimits: Vector[String] = Vector.empty,
      varId: String = "W1",
      varVal: Double = 0.5
  ): SweepCell =
    SweepCell(
      plan = Plan("P1", "test plan", Vector.empty, 3),
      account = Account("A1", "test", "slots", "MN", Provenance.Stipulated),
      scenario = Scenario("S1", "base", Vector.empty, Vector.empty),
      definition = MeasurementDefinition(
        "D1",
        "slots",
        "staffed slots",
        "choice-1",
        "Tim Rochford",
        LocalDate.of(2026, 12, 16)
      ),
      weightPoint = WeightPoint(varId, varVal),
      weighting =
        ObjectiveWeighting("MN DHS", Map.empty, "framing-register", Provenance.Stipulated),
      result = CellResult(value, target, upper, openLimits, AccountingExcluded, Vector.empty)
    )

  // ─── assignVerdict ────────────────────────────────────────────────────────

  // FR-E-2: HoldsUp, E-7
  test("HoldsUp when all cells meet target with no open limits") {
    val cells = Vector(cell(100.0, 80.0, 120.0), cell(90.0, 85.0, 110.0))
    assignVerdict(cells) match
      case HoldsUp(_) => ()
      case v          => fail(s"Expected HoldsUp but got $v")
  }

  // FR-E-2: Misses
  test("Misses when all cells fall below target") {
    val cells = Vector(cell(50.0, 80.0, 60.0), cell(40.0, 85.0, 50.0))
    assignVerdict(cells) match
      case Misses(_, _, _) => ()
      case v               => fail(s"Expected Misses but got $v")
  }

  // FR-E-2: DependsOn (K-7: no size estimate for unidentified weight)
  test("DependsOn on mixed cells — variable separates hold from miss") {
    val cells = Vector(
      cell(100.0, 80.0, 120.0, varId = "W1", varVal = 0.8),
      cell(50.0, 80.0, 70.0, varId = "W1", varVal = 0.2)
    )
    assignVerdict(cells) match
      case DependsOn(v, _) => assertEquals(v, "W1")
      case other           => fail(s"Expected DependsOn but got $other")
  }

  // E-7: HoldsUp reach statement must reference accounts and scenarios, not cell count
  test("E-7 HoldsUp reach names accounts and scenarios") {
    val cells = Vector(
      cell(100.0, 80.0, 120.0).copy(
        account = Account("A1", "access", "slots", "MN", Provenance.Stipulated),
        scenario = Scenario("S1", "baseline", Vector.empty, Vector.empty)
      ),
      cell(90.0, 85.0, 110.0).copy(
        account = Account("A2", "pay", "slots", "MN", Provenance.Stipulated),
        scenario = Scenario("S2", "low-wage", Vector.empty, Vector.empty)
      )
    )
    assignVerdict(cells) match
      case HoldsUp(reach) =>
        assert(reach.contains("2"), s"reach must mention 2 accounts/scenarios, got: $reach")
        assert(!reach.contains("cell"), s"reach must not say 'cells', got: $reach")
      case v => fail(s"Expected HoldsUp but got $v")
  }

  // K-7: separator is the variable with the most hold/miss pairs, not list-first
  test("K-7 DependsOn picks the best-separating variable") {
    // W1: 1 hold, 1 miss (1 pair); W2: 2 holds, 2 misses (4 pairs) — W2 separates more
    val cells = Vector(
      cell(100.0, 80.0, 120.0, varId = "W1", varVal = 0.9),
      cell(40.0, 80.0, 60.0, varId = "W1", varVal = 0.1),
      cell(100.0, 80.0, 120.0, varId = "W2", varVal = 0.9),
      cell(100.0, 80.0, 120.0, varId = "W2", varVal = 0.8),
      cell(40.0, 80.0, 60.0, varId = "W2", varVal = 0.1),
      cell(40.0, 80.0, 60.0, varId = "W2", varVal = 0.2)
    )
    assignVerdict(cells) match
      case DependsOn("W2", _) => ()
      case other              => fail(s"Expected DependsOn(W2,...) but got $other")
  }

  // FR-E-2: CannotTellYet with open limits
  test("CannotTellYet when open limits are present") {
    val cells = Vector(
      cell(100.0, 80.0, 120.0, openLimits = Vector("unidentified-weight-X")),
      cell(50.0, 80.0, 70.0)
    )
    assignVerdict(cells) match
      case CannotTellYet(_) => ()
      case v                => fail(s"Expected CannotTellYet but got $v")
  }

  // FR-E-2: empty cell set
  test("CannotTellYet on empty cell set") {
    assignVerdict(Vector.empty) match
      case CannotTellYet(_) => ()
      case v                => fail(s"Expected CannotTellYet but got $v")
  }

  // HoldsUp only if ALL cells have no open limits
  test("CannotTellYet even if values meet target when any open limit exists") {
    val cells = Vector(
      cell(100.0, 80.0, 120.0, openLimits = Vector("open-limit")),
      cell(90.0, 85.0, 110.0)
    )
    assignVerdict(cells) match
      case CannotTellYet(_) => ()
      case v                => fail(s"Expected CannotTellYet but got $v")
  }

  // ─── sweep function ───────────────────────────────────────────────────────

  // A-2, E-1, L-4: sweep integrates all dimensions
  test("sweep function produces cells for all dimension combinations") {
    val plans     = Vector(Plan("P1", "plan 1", Vector.empty, 3))
    val accounts  = Vector(Account("A1", "a1", "slots", "MN", Provenance.Stipulated))
    val scenarios = Vector(Scenario("S1", "s1", Vector.empty, Vector.empty))
    val definitions = Vector(MeasurementDefinition(
      "D1",
      "slots",
      "staffed",
      "choice-1",
      "Tim Rochford",
      LocalDate.of(2026, 12, 16)
    ))
    val weightRanges =
      Vector(WeightRange("W1", 0.0, 1.0, "framing-register", Provenance.Stipulated))
    val weightings =
      Vector(ObjectiveWeighting("MN DHS", Map.empty, "register", Provenance.Stipulated))
    def evaluate(
        plan: Plan,
        account: Account,
        scenario: Scenario,
        defn: MeasurementDefinition,
        wp: WeightPoint,
        weighting: ObjectiveWeighting
    ): CellResult =
      CellResult(wp.value * 100, 50.0, 100.0, Vector.empty, AccountingExcluded, Vector.empty)
    val result = sweep(
      plans,
      accounts,
      scenarios,
      definitions,
      weightRanges,
      weightings,
      evaluate,
      "v0.1",
      "m1.0",
      "d1.0"
    )
    // 1 plan × 1 account × 1 scenario × 1 definition × 2 weight endpoints × 1 weighting = 2 cells
    assertEquals(result.cells.size, 2)
    assertEquals(result.coreVersion, "v0.1")
  }
