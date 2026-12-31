package fathom.api

import munit.FunSuite
import fathom.types.*
import fathom.engine.collective.{
  staffCeiling,
  leanestStaffFloor,
  WorkerPool,
  WageProposal,
  RatioRules
}
import fathom.manifest.loadManifest
import fathom.warnings.{FathomWarning, ChoiceSetChange, HiddenAttribute, OutOfRange, SharedPool}
import java.time.{Instant, LocalDate}
import java.nio.file.{Files, Path}

// Tests are named after the requirement or scenario they cover.
class RunEngineTest extends FunSuite:

  private val MANIFEST_PATH     = Path.of("../fixtures/syn-state/manifest-demo.yaml")
  private val RESEARCH_OPP_PATH = Path.of("../fixtures/syn-state/research-opportunities.yaml")
  private val FRAMING_REG_PATH  = Path.of("../fixtures/syn-state/framing-register.yaml")
  private val JSON_SCALA_PATH =
    Path.of("api/src/main/scala/fathom/api/Json.scala")

  private lazy val manifestJson: String =
    Files.readString(MANIFEST_PATH)

  private lazy val runResult: RunResult =
    RunEngine.demoRunAt(manifestJson, Instant.EPOCH) match
      case Right(r)  => r
      case Left(err) => throw new AssertionError(s"RunEngine failed: $err")

  private lazy val researchRunResult: RunResult =
    assume(
      Files.exists(RESEARCH_OPP_PATH),
      s"research-opportunities.yaml not found at $RESEARCH_OPP_PATH (run sbt from core/)"
    )
    RunEngine.demoRunAt(manifestJson, Instant.EPOCH, Files.readString(RESEARCH_OPP_PATH)) match
      case Right(r)  => r
      case Left(err) => throw new AssertionError(s"RunEngine (research) failed: $err")

  private lazy val framingRunResult: RunResult =
    assume(
      Files.exists(FRAMING_REG_PATH),
      s"framing-register.yaml not found at $FRAMING_REG_PATH (run sbt from core/)"
    )
    RunEngine.demoRunAt(
      manifestJson,
      Instant.EPOCH,
      Files.readString(RESEARCH_OPP_PATH),
      Files.readString(FRAMING_REG_PATH)
    ) match
      case Right(r)  => r
      case Left(err) => throw new AssertionError(s"RunEngine (framing) failed: $err")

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

  // A-2, D-3: exclusion floor is the minimum over all age mixes (decision Tim Rochford 2026-12-30)
  test("S1 leanestStaffFloor equals 167 for 2500 slots under center rules (D-3, E-2)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.floor.value, 167)
  }

  // A-2: today's-mix floor stays at 359 for the DEF-STAFFED panel
  test("S1 staffedFloorTodayMix equals 359 and DEF-STAFFED panel uses it") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.staffedFloorTodayMix.value, 359)
    val staffedDef = runResult.measurementDefs.find(_.definition.definitionId == "DEF-STAFFED").get
    assertEquals(staffedDef.floor.value, 359)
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

  // ── leanestStaffFloor (D-3, E-1) ────────────────────────────────────────────

  private val CENTER_RULES = RatioRules(
    ratioByAgeBand = Map("INF" -> 4.0, "TOD" -> 7.0, "PRE" -> 10.0, "SCH" -> 15.0),
    source = "test",
    effectiveDate = LocalDate.of(2018, 1, 1)
  )

  test("E-1 leanestStaffFloor gives 167 for 2500 places under center rules") {
    val result = leanestStaffFloor(2500, CENTER_RULES)
    assertEquals(result.value, 167)
  }

  test(
    "E-1 leanestStaffFloor is never above staffFloor for single-age and today's-mix mixes (D-3)"
  ) {
    val slotDelta = RunEngine.staffedFloor.value         // leanest floor
    val todayMix  = RunEngine.staffedFloorTodayMix.value // today's mix
    assert(
      slotDelta <= todayMix,
      s"leanestStaffFloor ($slotDelta) must be <= today's mix ($todayMix)"
    )
    // Single-age mixes: all 2500 in one band each
    val singleBandResults = Map(
      "INF" -> math.ceil(2500.0 / 4).toInt,  // 625
      "TOD" -> math.ceil(2500.0 / 7).toInt,  // 358
      "PRE" -> math.ceil(2500.0 / 10).toInt, // 250
      "SCH" -> math.ceil(2500.0 / 15).toInt  // 167
    )
    for (band, expected) <- singleBandResults do
      assert(
        slotDelta <= expected,
        s"leanestStaffFloor ($slotDelta) must be <= single-band $band ($expected)"
      )
  }

  test("E-1 leanestStaffFloor fails on empty rules") {
    val empty = RatioRules(Map.empty, "test", LocalDate.of(2018, 1, 1))
    intercept[IllegalArgumentException] {
      leanestStaffFloor(2500, empty)
    }
  }

  test("E-2 four verdict classes match section 2 table against floor 167") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val verdicts = runResult.plans.map(pr => pr.plan.planId -> pr.verdict).toMap
    verdicts("P-STATUS-QUO") match
      case Misses(_, _, _) => ()
      case other           => fail(s"P-STATUS-QUO: expected Misses, got $other")
    verdicts("P-SUBSIDY") match
      case Misses(_, _, _) => ()
      case other           => fail(s"P-SUBSIDY: expected Misses, got $other")
    verdicts("P-WAGE") match
      case CannotTellYet(_) => ()
      case other            => fail(s"P-WAGE: expected CannotTellYet, got $other")
    verdicts("P-PARITY") match
      case DependsOn(_, _) => ()
      case other           => fail(s"P-PARITY: expected DependsOn, got $other")
  }

  test("E-3 both Misses plans have target 167 and upperBound 17") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for planId <- Seq("P-STATUS-QUO", "P-SUBSIDY") do
      val pr = runResult.plans.find(_.plan.planId == planId).get
      pr.verdict match
        case Misses(_, ub, t) =>
          assertEquals(t.toInt, 167, s"$planId: target must be 167")
          assertEquals(ub.toInt, 17, s"$planId: upperBound must be 17")
        case other => fail(s"$planId: expected Misses, got $other")
  }

  test("JSON carries staffFloor 167 and staffFloorTodayMix 359") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val json = Json.encodeRunResult(runResult)
    assert(json.contains(""""staffFloor": 167"""), s"JSON must carry staffFloor 167")
    assert(
      json.contains(""""staffFloorTodayMix": 359"""),
      s"JSON must carry staffFloorTodayMix 359"
    )
    assert(!json.contains(""""staffFloor": 359"""), s"JSON must not carry staffFloor 359")
  }

  // ── S2: subsidy-only → Misses ────────────────────────────────────────────────

  // S2: staff ceiling at subsidy-only wage = 17 (CCARE organic growth 2021→2024, $15.13)
  test("S2 staffCeiling equals 17 for P-SUBSIDY at $15.13 proposed wage (2021–2024 growth)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.ceiling.value, 17)
  }

  // E-1/B-2: P-SUBSIDY and P-STATUS-QUO ceilings are equal (neither plan changes the wage)
  test("E-1 P-SUBSIDY and P-STATUS-QUO ceilings are equal (same wage, same pool)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqCeiling  = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get.ceiling.value
    val subCeiling = runResult.plans.find(_.plan.planId == "P-SUBSIDY").get.ceiling.value
    assertEquals(sqCeiling, subCeiling, "P-STATUS-QUO and P-SUBSIDY ceilings must be equal (E-1)")
  }

  // B-2: proposedWageUsd in plans.yaml matches the wage used in each plan's ceiling conditions
  test("B-2 plans.yaml proposedWageUsd matches wage in ceiling conditions for each plan") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val PLANS_PATH = Path.of("../fixtures/syn-state/plans.yaml")
    assume(Files.exists(PLANS_PATH), s"plans.yaml not found at $PLANS_PATH")
    val plansYaml = Files.readString(PLANS_PATH)
    // Extract proposedWageUsd values by pattern: "planId": "P-X" ... "proposedWageUsd": N.NN
    val wagePattern = """"planId":\s*"([^"]+)"[^}]*?"proposedWageUsd":\s*([\d.]+)""".r
    val yamlWages =
      wagePattern.findAllMatchIn(plansYaml).map(m => m.group(1) -> m.group(2).toDouble).toMap
    for plan <- runResult.plans do
      val planId = plan.plan.planId
      yamlWages.get(planId).foreach { yamlWage =>
        val condText = plan.ceiling.conditions.mkString(" ")
        val rounded  = f"$yamlWage%.2f"
        assert(
          condText.contains(rounded) || condText.contains(f"$yamlWage%.0f"),
          s"B-2: $planId ceiling conditions must mention proposedWageUsd $yamlWage; got: $condText"
        )
      }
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
    val subsidyWage = WageProposal(15.13, "USD/hr", Provenance.Measured)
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
    val adjacentWorkers = RunEngine.SWITCHING_ADJACENT.values.sum // 444
    val highCeiling = RunEngine.switchingCeiling(
      WageProposal(21.45, "USD/hr", Provenance.Measured),
      RunEngine.growthPool,
      adjacentWorkers,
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

  // S4: E-5 cost-of-waiting is not yet implemented (requires earliest-feasible-date definition)
  test(
    "S4 P-STATUS-QUO carries cost-of-waiting text mentioning earliest feasible date (E-5)".fail
  ) {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqPlan = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get
    assert(sqPlan.costOfWaiting.isDefined, "P-STATUS-QUO must carry cost-of-waiting (E-5)")
    sqPlan.costOfWaiting.foreach { cow =>
      assert(
        cow.toLowerCase.contains("earliest feasible date"),
        s"cost-of-waiting must mention earliest feasible date (E-5), got: $cow"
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

  // ── S12: rule-driven warnings per plan (K-1 to K-5, Phase 5) ────────────────

  // K-1/S12: P-PARITY has a ChoiceSetChange warning (BAECE opens K12-LT role)
  test("S12 P-PARITY has K-1 ChoiceSetChange warning (BAECE opens K12-LT)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    val k1         = parityPlan.warnings.collectFirst { case w: ChoiceSetChange => w }
    assert(
      k1.isDefined,
      s"P-PARITY must have a ChoiceSetChange (K-1) warning; got ${parityPlan.warnings.map(_.warningId)}"
    )
    k1.foreach { w =>
      assert(
        w.addedOptions.exists(_.value == "K12-LT"),
        s"K-1 addedOptions must include K12-LT; got ${w.addedOptions.map(_.value)}"
      )
      assertEquals(w.actorType, "credentialed care workers")
    }
  }

  // K-2/S12: P-PARITY has a HiddenAttribute warning (schedule-fit vs K12 not measured)
  test("S12 P-PARITY has K-2 HiddenAttribute warning (schedule-fit vs K12)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    val k2         = parityPlan.warnings.collectFirst { case w: HiddenAttribute => w }
    assert(
      k2.isDefined,
      s"P-PARITY must have a HiddenAttribute (K-2) warning; got ${parityPlan.warnings.map(_.warningId)}"
    )
    k2.foreach { w =>
      assert(
        w.attributeLabel.contains("schedule-fit") || w.attributeLabel.contains("workload"),
        s"K-2 attributeLabel must reference schedule-fit or workload; got ${w.attributeLabel}"
      )
    }
  }

  // K-3/S12: P-PARITY has an OutOfRange warning (wage $21.45 > historical max $15.13)
  test("S12 P-PARITY has K-3 OutOfRange warning (wage beyond historical range)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    val k3         = parityPlan.warnings.collectFirst { case w: OutOfRange => w }
    assert(
      k3.isDefined,
      s"P-PARITY must have an OutOfRange (K-3) warning; got ${parityPlan.warnings.map(_.warningId)}"
    )
    k3.foreach { w =>
      assert(
        w.projectedValue > w.historicalRange._2,
        s"K-3 projectedValue (${w.projectedValue}) must exceed historicalRange max (${w.historicalRange._2})"
      )
    }
  }

  // K-5/S12: P-PARITY has a SharedPool warning covering ≥4 sectors (CCARE+ELDER+DISABILITY+K12)
  test("S12 P-PARITY has K-5 SharedPool warning covering 4 sectors") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val parityPlan = runResult.plans.find(_.plan.planId == "P-PARITY").get
    val k5         = parityPlan.warnings.collectFirst { case w: SharedPool => w }
    assert(
      k5.isDefined,
      s"P-PARITY must have a SharedPool (K-5) warning; got ${parityPlan.warnings.map(_.warningId)}"
    )
    k5.foreach { w =>
      assert(
        w.affectedSectors.size >= 4,
        s"P-PARITY K-5 must cover ≥4 sectors (CCARE+ELDER+DISABILITY+K12); got ${w.affectedSectors}"
      )
    }
  }

  // K-3/K-5/S12: P-WAGE has K-3 and K-5 warnings (wage $17.40 > range; draws from adjacent)
  test("S12 P-WAGE has K-3 OutOfRange and K-5 SharedPool warnings") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val wagePlan = runResult.plans.find(_.plan.planId == "P-WAGE").get
    assert(
      wagePlan.warnings.exists(_.isInstanceOf[OutOfRange]),
      s"P-WAGE must have K-3 OutOfRange warning; got ${wagePlan.warnings.map(_.warningId)}"
    )
    assert(
      wagePlan.warnings.exists(_.isInstanceOf[SharedPool]),
      s"P-WAGE must have K-5 SharedPool warning; got ${wagePlan.warnings.map(_.warningId)}"
    )
  }

  // K-5/S12: P-WAGE SharedPool warning covers exactly CCARE+ELDER+DISABILITY (not K12)
  test("S12 P-WAGE SharedPool warning covers 3 adjacent sectors (not K12)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val wagePlan = runResult.plans.find(_.plan.planId == "P-WAGE").get
    val k5       = wagePlan.warnings.collectFirst { case w: SharedPool => w }
    k5.foreach { w =>
      assert(
        w.affectedSectors.size == 3,
        s"P-WAGE K-5 must cover exactly 3 sectors (CCARE+ELDER+DISABILITY); got ${w.affectedSectors}"
      )
    }
  }

  // S12: P-STATUS-QUO has zero warnings (wage within range, no adjacent sector draw)
  test("S12 P-STATUS-QUO has no warnings") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val sqPlan = runResult.plans.find(_.plan.planId == "P-STATUS-QUO").get
    assertEquals(
      sqPlan.warnings.size,
      0,
      s"P-STATUS-QUO must have zero warnings; got ${sqPlan.warnings.map(_.warningId)}"
    )
  }

  // S12: P-SUBSIDY has zero warnings (wage within range, no adjacent sector draw)
  test("S12 P-SUBSIDY has no warnings") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val subsidyPlan = runResult.plans.find(_.plan.planId == "P-SUBSIDY").get
    assertEquals(
      subsidyPlan.warnings.size,
      0,
      s"P-SUBSIDY must have zero warnings; got ${subsidyPlan.warnings.map(_.warningId)}"
    )
  }

  // K-7/S12: no warning description claims a size for an unidentified effect
  // (warnings may describe existence of a gap, but never provide a numeric magnitude
  //  for a weight that the records cannot identify — K-7)
  test("K-7 no warning description contains a size for an unidentified effect") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val allWarnings: Vector[FathomWarning] = runResult.warnings
    val sizePattern =
      raw"(?i)(increases?\s+by|decreases?\s+by|reduces?\s+by|effect\s+of\s+\d|\d+\s*%\s+of\s+the\s+unidentified|\bestimated\s+to\s+be\b)".r
    for w <- allWarnings do
      assert(
        sizePattern.findFirstIn(w.description).isEmpty,
        s"Warning ${w.warningId} description claims a size for an unidentified effect: ${w.description}"
      )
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

  // ── H-1, H-2, H-3, S9: Research menu ────────────────────────────────────────

  // H-1: RO-SWITCHING can move P-PARITY from DependsOn to Misses (not HoldsUp — pay account
  // tops out at 17 against a need of 167, so HoldsUp is unreachable even at high θ)
  test("H-1 RO-SWITCHING covers P-PARITY DependsOn → Misses (not HoldsUp)") {
    val menu = researchRunResult.researchMenu
    assert(menu.nonEmpty, "researchMenu must be non-empty when fixture is loaded")
    val movesParity = menu.flatMap(_.verdicsCouldMove).filter(vm =>
      vm.planId == "P-PARITY" && vm.from == "DependsOn"
    )
    assert(movesParity.nonEmpty, "at least one VerdictMove must target P-PARITY DependsOn (H-1)")
    assert(
      movesParity.forall(_.to != "HoldsUp"),
      s"no P-PARITY move should target HoldsUp: pay account never reaches floor (H-1, E-2)"
    )
  }

  // H-1: no menu entry moves P-PARITY to HoldsUp (pay account ceiling < floor at every θ)
  test("H-1 payAccountCeiling is below staffedFloor for P-PARITY at every switching fraction") {
    val parityWage = WageProposal(21.45, "USD/hr", Provenance.Measured)
    val payCeiling = RunEngine.payAccountCeiling(parityWage, RunEngine.growthPool)
    val floor      = runResult.floor.value
    assert(
      payCeiling.value < floor,
      s"H-1/E-2: pay account ceiling (${payCeiling.value}) must be below staffed floor ($floor) — HoldsUp is unreachable"
    )
  }

  // H-1: switchingCeiling for P-PARITY is below floor at θ=0.05 and above at θ=0.8.
  // Adjacent pool = 444 (ELDER 267 + DISABILITY 177; K12 excluded per 2026-12-30 decision).
  // At θ=0.05: 17 + round(444 × 0.05) = 17 + 22 = 39 < 167.
  // At θ=0.8: 17 + round(444 × 0.8) = 17 + 355 = 372 > 167.
  test("H-1 P-PARITY switchingCeiling is below floor at θ=0.05 and above at θ=0.8") {
    val parityWage      = WageProposal(21.45, "USD/hr", Provenance.Measured)
    val adjacentWorkers = RunEngine.SWITCHING_ADJACENT.values.sum // 444
    val floor           = runResult.floor.value
    val lowCeiling =
      RunEngine.switchingCeiling(parityWage, RunEngine.growthPool, adjacentWorkers, 0.05)
    val highCeiling =
      RunEngine.switchingCeiling(parityWage, RunEngine.growthPool, adjacentWorkers, 0.8)
    assert(
      lowCeiling.value < floor,
      s"H-1: at θ=0.05, switching ceiling ${lowCeiling.value} must be < floor $floor"
    )
    assert(
      highCeiling.value > floor,
      s"H-1: at θ=0.8, switching ceiling ${highCeiling.value} must be > floor $floor"
    )
  }

  // H-1
  test("H-1 research opportunity covers P-WAGE CannotTellYet verdict") {
    val menu = researchRunResult.researchMenu
    val movesWage = menu.flatMap(_.verdicsCouldMove).filter(vm =>
      vm.planId == "P-WAGE" && vm.from == "CannotTellYet"
    )
    assert(movesWage.nonEmpty, "at least one VerdictMove must target P-WAGE CannotTellYet (H-1)")
  }

  // H-2
  test("H-2 research menu is ordered by rank (rank-1 entry precedes rank-2 entry)") {
    val menu = researchRunResult.researchMenu
    assert(menu.size >= 2, "need at least two entries to check ordering (H-2)")
    val r1 = menu.find(_.rank == 1)
    val r2 = menu.find(_.rank == 2)
    assert(r1.isDefined && r2.isDefined, "entries with rank 1 and 2 must both exist")
    val idx1 = menu.indexOf(r1.get)
    val idx2 = menu.indexOf(r2.get)
    assert(
      idx1 < idx2,
      s"rank-1 entry must appear before rank-2 entry (H-2): idx1=$idx1 idx2=$idx2"
    )
  }

  // H-3
  test("H-3 research menu includes at least one measurement-gap entry") {
    val menu = researchRunResult.researchMenu
    assert(
      menu.exists(_.isMeasurementGap),
      "at least one ResearchMenuEntry must have isMeasurementGap=true (H-3)"
    )
  }

  // S9
  test("S9 research menu has at least two costed study designs") {
    val menu   = researchRunResult.researchMenu
    val costed = menu.count(_.indicativeCostRange.isDefined)
    assert(costed >= 2, s"S9 requires at least 2 costed designs; found $costed")
  }

  // S9
  test("S9 research menu contains both awareness and fit studies") {
    val menu  = researchRunResult.researchMenu
    val types = menu.flatMap(_.awarenessOrFit).toSet
    assert(types.contains("awareness"), "S9 requires at least one awareness study")
    assert(types.contains("fit"), "S9 requires at least one fit study")
  }

  // S9
  test("S9 research menu contains at least one measurement gap (H-3 from S9 angle)") {
    val menu = researchRunResult.researchMenu
    val gaps = menu.count(_.isMeasurementGap)
    assert(gaps >= 1, s"S9 requires at least one measurement-gap entry (H-3); found $gaps")
  }

  // S9 — Json encoding round-trip
  test("S9 Json.encodeRunResult includes researchMenu opportunities array") {
    assume(
      Files.exists(RESEARCH_OPP_PATH),
      s"research-opportunities.yaml not found at $RESEARCH_OPP_PATH (run sbt from core/)"
    )
    val json = Json.encodeRunResult(researchRunResult)
    assert(json.contains("\"opportunities\""), "encoded JSON must have opportunities key")
    assert(
      json.contains("RO-SWITCHING"),
      "encoded JSON must include first fixture entry RO-SWITCHING"
    )
    assert(
      json.contains("RO-CLM-GAP"),
      "encoded JSON must include measurement-gap entry RO-CLM-GAP"
    )
  }

  // ── FR-L, A-5, S11: Rival framings ───────────────────────────────────────────

  // A-5, L-1
  test("S11 framing register loads 3 party views (L-1)") {
    val fr = framingRunResult.framingResult
    assert(fr.isDefined, "framingResult must be Some when fixture is loaded")
    val views = fr.get.partyViews
    assertEquals(views.size, 3, s"expected 3 parties, got ${views.size}")
  }

  // L-6: common ground stated first, holds under all parties
  test("S11 L-6 common ground holds under all three parties") {
    val cg = framingRunResult.framingResult.get.commonGround
    assert(
      cg.holdsUnder.contains("SYN Child Care Providers Association"),
      "common ground must hold under PA"
    )
    assert(cg.holdsUnder.contains("SYN Child Care Agency"), "common ground must hold under DHS")
    assert(
      cg.holdsUnder.contains("SYN Families for Child Care"),
      "common ground must hold under FMU"
    )
  }

  // L-6: common ground warrant matches S2 exclusion
  test("S11 L-6 common ground warrantClass is CapacityBounded (matches S2 exclusion)") {
    val cg = framingRunResult.framingResult.get.commonGround
    assertEquals(cg.warrantClass, "CapacityBounded")
    assertEquals(cg.sourceScenario, "S2")
  }

  // L-2: each party question is a conditional (restated form)
  test("S11 L-2 each party question is restated as a conditional (Under which conditions)") {
    val views = framingRunResult.framingResult.get.partyViews
    for v <- views do
      assert(
        v.questionRestated.toLowerCase.startsWith("under which conditions"),
        s"party ${v.partyId} question restated must be a conditional; got: ${v.questionRestated.take(60)}"
      )
  }

  // L-3: causal accounts admitted
  test("S11 L-3 all three causal accounts are admitted") {
    val views = framingRunResult.framingResult.get.partyViews
    for v <- views do
      assert(v.causalAccountAdmitted, s"causal account for ${v.partyId} must be admitted (L-3)")
  }

  // L-4: each party has objective labels
  test("S11 L-4 each party has at least two objectives") {
    val views = framingRunResult.framingResult.get.partyViews
    for v <- views do
      assert(v.objectives.size >= 2, s"party ${v.partyId} must have at least 2 objectives (L-4)")
  }

  // L-7: every factor raised has a placement
  test("S11 L-7 every factor raised has an entry in factorPlacements") {
    val fr            = framingRunResult.framingResult.get
    val raisedFactors = fr.partyViews.flatMap(_.factorsRaised).map(_.factor).toSet
    val placedFactors = fr.factorPlacements.map(_.factor).toSet
    val unplaced      = raisedFactors -- placedFactors
    assert(unplaced.isEmpty, s"factors raised but not placed (L-7): $unplaced")
  }

  // L-8: take_up_vs_compensation is a causal dispute
  test("S11 L-8 take_up_vs_compensation is a causal dispute with a research opportunity") {
    val disputes = framingRunResult.framingResult.get.disputes
    val d        = disputes.find(_.label == "take_up_vs_compensation")
    assert(d.isDefined, "dispute take_up_vs_compensation must exist (L-8)")
    assertEquals(d.get.kind, "causal", "take_up_vs_compensation must be a causal dispute")
    assert(d.get.researchOpportunity.isDefined, "causal dispute must name a research opportunity")
  }

  // L-8: provider_viability_vs_family_access is a value dispute, not yet swept (L-4 not yet run)
  test("S11 L-8 provider_viability_vs_family_access is a value dispute recorded as not yet swept") {
    val disputes = framingRunResult.framingResult.get.disputes
    val d        = disputes.find(_.label == "provider_viability_vs_family_access")
    assert(d.isDefined, "dispute provider_viability_vs_family_access must exist (L-8)")
    assertEquals(d.get.kind, "value", "provider_viability_vs_family_access must be a value dispute")
    assertEquals(
      d.get.currentState,
      "not_yet_swept",
      "value dispute must be recorded as not_yet_swept (L-4 objective sweep not yet run)"
    )
  }

  // I-4, L-10: no label differs between parties' views (common ground warrantClass is shared)
  test("S11 I-4 L-10 common ground warrantClass label is identical for all parties") {
    val fr   = framingRunResult.framingResult.get
    val cgWC = fr.commonGround.warrantClass
    // The warrantClass on commonGround is what every party's view opens on.
    // It must equal what the S2 exclusion reports in the plan results.
    val subsidyPlan = framingRunResult.plans.find(_.plan.planId == "P-SUBSIDY").get
    val planWarrant = subsidyPlan.warrantState
    assertEquals(
      planWarrant.toString,
      cgWC,
      "common ground warrantClass must match P-SUBSIDY warrantState (I-4, L-10)"
    )
  }

  // S11 — Json encoding round-trip
  test("S11 Json.encodeRunResult includes framingResult with all three parties") {
    assume(
      Files.exists(FRAMING_REG_PATH),
      s"framing-register.yaml not found at $FRAMING_REG_PATH (run sbt from core/)"
    )
    val json = Json.encodeRunResult(framingRunResult)
    assert(json.contains("\"framingResult\""), "encoded JSON must have framingResult key")
    assert(
      json.contains("SYN Child Care Providers Association"),
      "encoded JSON must include PA party"
    )
    assert(json.contains("SYN Families for Child Care"), "encoded JSON must include FMU party")
    assert(json.contains("commonGround"), "encoded JSON must have commonGround")
    assert(json.contains("take_up_vs_compensation"), "encoded JSON must include causal dispute")
  }

  // ── Engine correction 2: who counts as a recruit (D-3, E-3, F-1, K-3) ───────

  // D-3: pay-alone ceiling is 17 for all four plans (child care growth only)
  test("D-3 pay-alone ceiling is 17 for all four plans") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      assertEquals(
        plan.ceiling.value,
        17,
        s"${plan.plan.planId}: pay-alone ceiling must be 17 (D-3)"
      )
  }

  // F-4: ceiling at 80% switching is 372 for P-WAGE and P-PARITY
  // 17 + round(444 × 0.8) = 17 + 355 = 372
  test("F-4 ceiling at θ=0.8 is 372 for P-WAGE and P-PARITY") {
    val adjacentWorkers = RunEngine.SWITCHING_ADJACENT.values.sum // 444
    for (planId, wage) <- Seq("P-WAGE" -> 17.40, "P-PARITY" -> 21.45) do
      val c = RunEngine.switchingCeiling(
        WageProposal(wage, "USD/hr", Provenance.Measured),
        RunEngine.growthPool,
        adjacentWorkers,
        0.8
      )
      assertEquals(c.value, 372, s"$planId: ceiling at θ=0.8 must be 372")
  }

  // F-4: growthPool contains only CCARE — elder and disability past headcounts are excluded
  // from payAccountCeiling, so changing them cannot affect any plan's ceiling.
  test("F-4 growthPool contains only CCARE (elder and disability excluded from ceiling)") {
    assertEquals(
      RunEngine.growthPool.keySet,
      Set("CCARE"),
      "growthPool must contain only CCARE (F-4): elder and disability history must not affect ceiling"
    )
  }

  // E-3/K-3: "child care workers only" appears on the first two plans only
  test("E-3 'child care workers only' condition appears on P-STATUS-QUO and P-SUBSIDY only") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      val conditions      = plan.conditions.mkString(" ")
      val hasChildOnly    = conditions.contains("child care workers only")
      val expectChildOnly = Seq("P-STATUS-QUO", "P-SUBSIDY").contains(plan.plan.planId)
      assertEquals(
        hasChildOnly,
        expectChildOnly,
        s"${plan.plan.planId}: 'child care workers only' expected=$expectChildOnly, got=$hasChildOnly"
      )
  }

  // E-3/K-3: switching condition appears on P-WAGE and P-PARITY only
  test("E-3 switching condition appears on P-WAGE and P-PARITY only") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      val conditions   = plan.conditions.mkString(" ")
      val hasSwitch    = conditions.contains("elder care and disability care staff could switch in")
      val expectSwitch = Seq("P-WAGE", "P-PARITY").contains(plan.plan.planId)
      assertEquals(
        hasSwitch,
        expectSwitch,
        s"${plan.plan.planId}: switching condition expected=$expectSwitch, got=$hasSwitch"
      )
  }

  // K-3: pay-range condition appears on P-WAGE and P-PARITY (wages above historical range)
  test("K-3 pay-range condition appears on P-WAGE and P-PARITY") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      val conditions  = plan.conditions.mkString(" ")
      val hasRange    = conditions.contains("past growth was at pay of")
      val expectRange = Seq("P-WAGE", "P-PARITY").contains(plan.plan.planId)
      assertEquals(
        hasRange,
        expectRange,
        s"${plan.plan.planId}: pay-range condition expected=$expectRange, got=$hasRange"
      )
  }

  // F2: school exclusion note appears on P-PARITY only
  test("F2 school-exclusion condition appears on P-PARITY only") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      val conditions = plan.conditions.mkString(" ")
      val hasSchool  = conditions.contains("public pre-K and school staff not counted as recruits")
      assertEquals(
        hasSchool,
        plan.plan.planId == "P-PARITY",
        s"${plan.plan.planId}: school-exclusion condition expected=${plan.plan.planId == "P-PARITY"}, got=$hasSchool"
      )
  }

  // F-1: sectorsDrawnFrom for P-PARITY excludes K12, while sectors includes K12
  test("F-1 sectorsDrawnFrom P-PARITY excludes K12; sectors includes K12") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val info   = runResult.connectedSectorInfo
    val parity = info.sectorsDrawnFrom.getOrElse("P-PARITY", Vector.empty)
    assert(
      !parity.contains("K12"),
      s"P-PARITY sectorsDrawnFrom must not contain K12; got $parity"
    )
    assert(
      info.sectors.contains("K12"),
      s"sectors must still contain K12; got ${info.sectors}"
    )
  }

  // plans.yaml eligibleSectors must match sectorsDrawnFrom for all four plans
  test("plans.yaml eligibleSectors matches sectorsDrawnFrom for all four plans") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    val PLANS_PATH = Path.of("../fixtures/syn-state/plans.yaml")
    assume(Files.exists(PLANS_PATH), s"plans.yaml not found at $PLANS_PATH")
    val info = runResult.connectedSectorInfo
    val yaml = Files.readString(PLANS_PATH)
    for (planId, fromEngine) <- info.sectorsDrawnFrom do
      val planBlock = yaml.drop(yaml.indexOf(s""""planId": "$planId""""))
      val start     = planBlock.indexOf("\"eligibleSectors\"")
      val arr       = planBlock.drop(start).dropWhile(_ != '[').drop(1).takeWhile(_ != ']')
      val fromYaml  = arr.split(",").map(_.replaceAll("[\"\\ \n]", "")).filter(_.nonEmpty).toSet
      assertEquals(
        fromEngine.toSet,
        fromYaml,
        s"$planId: sectorsDrawnFrom ${fromEngine.toSet} must equal eligibleSectors $fromYaml"
      )
  }

  // No plan conditions carry old wording
  test("no plan conditions contain 'other care jobs and schools' or 'school-age care workers'") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    for plan <- runResult.plans do
      val conditions = plan.conditions.mkString(" ")
      assert(
        !conditions.contains("other care jobs and schools"),
        s"${plan.plan.planId}: conditions must not contain 'other care jobs and schools'"
      )
      assert(
        !conditions.contains("school-age care workers"),
        s"${plan.plan.planId}: conditions must not contain 'school-age care workers'"
      )
  }
