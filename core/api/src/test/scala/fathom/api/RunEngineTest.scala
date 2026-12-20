package fathom.api

import munit.FunSuite
import fathom.types.*
import fathom.engine.collective.{staffCeiling, WorkerPool, WageProposal}
import fathom.manifest.loadManifest
import java.time.Instant
import java.nio.file.{Files, Path}

// Tests are named after the requirement or scenario they cover.
class RunEngineTest extends FunSuite:

  private val MANIFEST_PATH = Path.of("../fixtures/syn-state/manifest-demo.yaml")
  private val JSON_SCALA_PATH =
    Path.of("api/src/main/scala/fathom/api/Json.scala")

  private lazy val manifestJson: String =
    Files.readString(MANIFEST_PATH)

  private lazy val runResult: RunResult =
    RunEngine.demoRunAt(manifestJson, Instant.EPOCH) match
      case Right(r)  => r
      case Left(err) => throw new AssertionError(s"RunEngine failed: $err")

  // ── A-1: fixture file is well-formed ────────────────────────────────────────

  // A-1
  test("A-1 manifest-demo.yaml parses correctly with loadManifest") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH (run sbt from core/)")
    loadManifest(manifestJson) match
      case Right(m) =>
        assertEquals(m.manifestVersion, "1.0")
        assertEquals(m.questioner, "SYN Legislature Workforce Study Committee (synthetic state)")
        assertEquals(m.evidenceCutoff.toString, "2024-06-30")
        assert(m.objectives.nonEmpty, "manifest must have objectives")
        assert(m.actors.nonEmpty, "manifest must have actors")
      case Left(err) => fail(s"loadManifest returned Left: $err")
  }

  // ── S1: measurement definitions side by side (A-2) ───────────────────────────

  // A-2: licensed vs staffed definitions both present in RunResult
  test("S1 RunResult carries two measurement definitions (DEF-STAFFED and DEF-LICENSED)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val defIds = runResult.measurementDefs.map(_.definition.definitionId)
    assert(defIds.contains("DEF-STAFFED"), s"measurementDefs must include DEF-STAFFED, got $defIds")
    assert(
      defIds.contains("DEF-LICENSED"),
      s"measurementDefs must include DEF-LICENSED, got $defIds"
    )
  }

  // A-2: DEF-STAFFED floor is strictly greater than DEF-LICENSED floor
  test("S1 DEF-STAFFED floor > DEF-LICENSED floor (gap = rooms closed for staffing)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val staffedDef = runResult.measurementDefs.find(_.definition.definitionId == "DEF-STAFFED").get
    val licensedDef =
      runResult.measurementDefs.find(_.definition.definitionId == "DEF-LICENSED").get
    assert(
      staffedDef.floor.value > licensedDef.floor.value,
      s"DEF-STAFFED floor (${staffedDef.floor.value}) must exceed DEF-LICENSED floor (${licensedDef.floor.value})"
    )
  }

  // A-2: DEF-STAFFED floor correct for 2500 target with MN Rules 9502
  test("S1 DEF-STAFFED floor equals 359 for 2500-slot target with MN Rules 9502") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.floor.value, 359)
  }

  // A-2: DEF-LICENSED floor correct for 2500 target with 1:10 opening ratio
  test("S1 DEF-LICENSED floor equals 252 for 2500-slot target with 1:10 opening ratio") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val licensedDef =
      runResult.measurementDefs.find(_.definition.definitionId == "DEF-LICENSED").get
    assertEquals(licensedDef.floor.value, 252)
  }

  // A-2: both definitions give DependsOn for the wage-parity plan
  test("S1 both measurement definitions give DependsOn verdict for P-PARITY") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for defResult <- runResult.measurementDefs do
      defResult.verdictForWagePlan match
        case DependsOn(variable, (lo, hi)) =>
          assertEquals(variable, "sector-switching-fraction")
          assert(lo < hi, s"DependsOn range must have lo < hi: [$lo, $hi]")
        case other =>
          fail(s"${defResult.definition.definitionId}: expected DependsOn but got $other")
  }

  // ── S2: subsidy-only → Misses ────────────────────────────────────────────────

  // S2: staff ceiling at subsidy-only wage = 16 (CCARE organic growth 2020→2023)
  test("S2 staffCeiling equals 16 for P-SUBSIDY at $14.78 proposed wage") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.ceiling.value, 16)
  }

  // S2: P-SUBSIDY plan produces Misses
  test("S2 P-SUBSIDY plan produces Misses verdict") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val subsidyPlan = runResult.plans.find(_.plan.planId == "P-SUBSIDY").get
    subsidyPlan.verdict match
      case Misses(_, ub, t) =>
        assert(ub < t, s"upperBound $ub must be < target $t")
      case other => fail(s"P-SUBSIDY: expected Misses, got $other")
  }

  // S2: P-STATUS-QUO also Misses
  test("S2 P-STATUS-QUO plan produces Misses verdict") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqPlan = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get
    sqPlan.verdict match
      case Misses(_, _, _) => ()
      case other           => fail(s"P-STATUS-QUO: expected Misses, got $other")
  }

  // S2: removing the worker source changes staffCeiling (recheck)
  test("S2 removing worker source reduces staffCeiling to 0") {
    val emptyPools  = Map.empty[String, WorkerPool]
    val historYears = Set(2020, 2021, 2022, 2023, 2024)
    val subsidyWage = WageProposal(14.78, "USD/hr", Provenance.Measured)
    val noPool      = staffCeiling(emptyPools, historYears, subsidyWage, 3)
    assertEquals(noPool.value, 0)
    val withPool = staffCeiling(
      Map("CCARE" -> RunEngine.workerPools("CCARE")),
      historYears,
      subsidyWage,
      3
    )
    assert(withPool.value > 0)
    assert(
      noPool.value != withPool.value,
      "removing worker source must change staffCeiling (S2 recheck)"
    )
  }

  // ── S3: wage-parity plan → DependsOn ────────────────────────────────────────

  // S3: P-PARITY produces DependsOn on sector-switching-fraction
  test("S3 P-PARITY produces DependsOn on sector-switching-fraction") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    parityPlan.verdict match
      case DependsOn(variable, (lo, hi)) =>
        assertEquals(variable, "sector-switching-fraction")
        assert(lo >= 0.0 && hi <= 1.0, s"range must be in [0, 1]: [$lo, $hi]")
      case other => fail(s"P-PARITY: expected DependsOn(sector-switching-fraction), got $other")
  }

  // E-4: DependsOn plans carry a trigger card
  test("E-4 P-PARITY DependsOn verdict carries a trigger card") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    assert(
      parityPlan.dependsOnTriggerCard.isDefined,
      "P-PARITY must carry a dependsOnTriggerCard"
    )
    parityPlan.dependsOnTriggerCard.foreach { tc =>
      assert(tc.indicator.nonEmpty, "trigger card indicator must be non-empty")
      assert(tc.threshold.nonEmpty, "trigger card threshold must be non-empty")
    }
  }

  // S3: P-PARITY A-WORKFORCE-BEYOND-PAY ceiling at θ=0.8 exceeds floor
  test("S3 P-PARITY beyond-pay account ceiling at high θ exceeds DEF-STAFFED floor") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    val beyondAcc  = parityPlan.accountResults.find(_.accountId == "A-WORKFORCE-BEYOND-PAY").get
    val highCeiling = RunEngine.switchingCeiling(
      WageProposal(21.45, "USD/hr", Provenance.Measured),
      RunEngine.workerPools,
      1333,
      0.8
    )
    assert(
      highCeiling.value > runResult.floor.value,
      s"At θ=0.8, ceiling ${highCeiling.value} must exceed floor ${runResult.floor.value}"
    )
  }

  // ── S4: status quo Misses with action items; P-WAGE CannotTellYet ───────────

  // S4: P-STATUS-QUO Misses and carries action items (E-5)
  test("S4 P-STATUS-QUO Misses and carries non-empty action items") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqPlan = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get
    sqPlan.verdict match
      case Misses(_, _, _) => ()
      case other           => fail(s"P-STATUS-QUO expected Misses, got $other")
    assert(sqPlan.actionItems.nonEmpty, "P-STATUS-QUO must carry action items (S4)")
  }

  // S4: E-5 cost-of-waiting is set for Misses plans
  test("S4 P-STATUS-QUO carries cost-of-waiting text (E-5)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqPlan = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get
    assert(sqPlan.costOfWaiting.isDefined, "P-STATUS-QUO must carry cost-of-waiting (E-5)")
    sqPlan.costOfWaiting.foreach { cow =>
      assert(
        cow.contains("shortfall") || cow.contains("Shortfall"),
        s"cost-of-waiting must mention shortfall, got: $cow"
      )
    }
  }

  // S4: P-WAGE produces CannotTellYet (open limit: training completion rate)
  test("S4 P-WAGE produces CannotTellYet due to pipeline open limit") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val wagePlan = runResult.plans.find(_.plan.planId == "P-WAGE").get
    wagePlan.verdict match
      case CannotTellYet(limits) =>
        assert(limits.nonEmpty, "CannotTellYet must have non-empty open limits")
        assert(
          limits.exists(l =>
            l.toLowerCase.contains("completion") || l.toLowerCase.contains("training")
          ),
          s"open limits must mention training/completion, got: $limits"
        )
      case other => fail(s"P-WAGE: expected CannotTellYet, got $other")
  }

  // ── NF-1: provenance fields ──────────────────────────────────────────────────

  // NF-1
  test("NF-1 RunResult carries coreVersion, manifestVersion and dataVersion") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assert(runResult.coreVersion.nonEmpty, "coreVersion must be non-empty")
    assertEquals(runResult.manifestVersion, "1.0")
    assertEquals(runResult.dataVersion, RunEngine.DATA_VERSION)
    assert(runResult.syntheticFlag, "syntheticFlag must be true (DR-7)")
  }

  // ── S5: analyst adds account; rerun shows verdicts unchanged (C-3, C-4) ───────

  // C-3/C-4/S5: adding a stub account with no supply leaves plan-level verdicts unchanged
  test("S5 rerun with zero-supply account leaves all plan verdicts unchanged") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.rerunWithAccount(manifestJson, "A-ANALYST-TEST", "Analyst-added stub") match
      case Left(err) => fail(s"rerunWithAccount failed: $err")
      case Right(r) =>
        assertEquals(r.addedAccountId, "A-ANALYST-TEST")
        for change <- r.changes do
          assertEquals(
            change.status,
            "unchanged",
            s"${change.planId}: expected unchanged but got ${change.status} " +
              s"(before=${change.before}, after=${change.after})"
          )
  }

  // C-4/S5: S2 exclusion (P-SUBSIDY) stays Misses after rerun
  test("S5 P-SUBSIDY stays Misses after adding stub account (S2 exclusion unchanged)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.rerunWithAccount(manifestJson, "A-ANALYST-TEST", "Analyst-added stub") match
      case Left(err) => fail(s"rerunWithAccount failed: $err")
      case Right(r) =>
        val subsidyChange = r.changes.find(_.planId == "P-SUBSIDY").getOrElse(
          fail("P-SUBSIDY not in rerun changes")
        )
        subsidyChange.after match
          case Misses(_, _, _) => ()
          case other           => fail(s"P-SUBSIDY should stay Misses after rerun, got $other")
  }

  // ── S6: fire EV00000003 → C-001 goes to UnderReassessment (G-1, G-2, G-3) ────

  // G-2/S6: firing EV00000003 (WageParityEvent) moves C-001 to UnderReassessment
  test("S6 fireEvent EV00000003 moves C-001 to UnderReassessment") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.fireEvent(manifestJson, "EV00000003") match
      case Left(err) => fail(s"fireEvent failed: $err")
      case Right(r) =>
        assertEquals(r.eventId, "EV00000003")
        assertEquals(r.eventType, "WageParityEvent")
        val c001 = r.affectedClaims.find(_.claimId == "C-001").getOrElse(
          fail(s"C-001 not in affectedClaims; got ${r.affectedClaims.map(_.claimId)}")
        )
        assertEquals(c001.validityState, "UnderReassessment")
  }

  // G-1/S6: C-001 dependency path is non-empty (traceability)
  test("S6 C-001 dependency path is non-empty after EV00000003") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.fireEvent(manifestJson, "EV00000003") match
      case Left(err) => fail(s"fireEvent failed: $err")
      case Right(r) =>
        val c001 = r.affectedClaims.find(_.claimId == "C-001").getOrElse(
          fail("C-001 not in affectedClaims")
        )
        assert(c001.dependencyPath.nonEmpty, "C-001 must have a non-empty dependency path (G-1)")
  }

  // ── S7: connected sectors; reach limited to child care (F-2, F-3) ────────────

  // F-2/S7: P-WAGE and P-PARITY reach statements say "child care only"
  test("S7 P-WAGE reach statement says child care only (F-2)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val wagePlan = runResult.plans.find(_.plan.planId == "P-WAGE").get
    assert(
      wagePlan.reachStatement.toLowerCase.contains("child care"),
      s"P-WAGE reach must mention 'child care', got: ${wagePlan.reachStatement}"
    )
  }

  test("S7 P-PARITY reach statement says child care only (F-2)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    assert(
      parityPlan.reachStatement.toLowerCase.contains("child care"),
      s"P-PARITY reach must mention 'child care', got: ${parityPlan.reachStatement}"
    )
  }

  // F-3/S7: shared worker pool spans at least 3 sectors
  test("S7 SharedWorkerPoolInfo covers child care plus adjacent sectors (F-1, F-3)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assert(
      runResult.connectedSectorInfo.sectors.size >= 3,
      s"shared pool must span ≥3 sectors (CCARE + adjacents), got ${runResult.connectedSectorInfo.sectors}"
    )
    assert(
      runResult.connectedSectorInfo.sectors.contains("CCARE"),
      "shared pool must include CCARE"
    )
  }

  // ── S8: constraint inventory — cannot vs wont (D-1, D-5) ─────────────────────

  // D-1/S8: CON-HOME-PREF is present and classified as wont/InternalGovernance
  test("S8 CON-HOME-PREF is in constraint inventory as wont (D-1)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val entry = runResult.constraintInventory.find(_.constraintId == "CON-HOME-PREF").getOrElse(
      fail(
        s"CON-HOME-PREF not in constraintInventory; got ${runResult.constraintInventory.map(_.constraintId)}"
      )
    )
    assertEquals(entry.isCannotOrWont, "wont")
    assertEquals(entry.bindingMechanismType, "InternalGovernance")
  }

  // D-5/S8: CON-PROV-EXPAND is present and classified as cannot/EmpiricalCapacity
  test("S8 CON-PROV-EXPAND is in constraint inventory as cannot (D-5)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val entry = runResult.constraintInventory.find(_.constraintId == "CON-PROV-EXPAND").getOrElse(
      fail(s"CON-PROV-EXPAND not in constraintInventory")
    )
    assertEquals(entry.isCannotOrWont, "cannot")
    assertEquals(entry.bindingMechanismType, "EmpiricalCapacity")
  }

  // ── Literal guard ────────────────────────────────────────────────────────────

  // NF-1 / C16: computed values must not be hard-coded in the serialiser
  test("no stale snapshot literals in Json.scala source") {
    assume(
      Files.exists(JSON_SCALA_PATH),
      s"Json.scala not found at $JSON_SCALA_PATH (run sbt from core/)"
    )
    val src = Files.readString(JSON_SCALA_PATH)
    assert(!src.contains("1682"), "Json.scala must not contain stale hard-coded floor value 1682")
    assert(!src.contains("1247"), "Json.scala must not contain stale hard-coded ceiling value 1247")
  }
