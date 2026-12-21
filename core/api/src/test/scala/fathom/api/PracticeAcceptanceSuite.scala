package fathom.api

import munit.FunSuite
import fathom.types.*
import java.time.Instant
import java.nio.file.{Files, Path}

// ─── Practice acceptance suite (Phase 8) ─────────────────────────────────────
// Runs S1–S9, S11 and S12 against fixtures/syn-state/ and checks each scenario's
// "passes when" criteria from demonstrator-requirements-v1.md.
//
// S10 (two-world test): the full S10 run requires fathom-sealed deliveries.
// This suite verifies the C2 harness exists and that compareRuns reports
// identical verdicts when given two identical runs — confirming the engine
// returns "indistinguishable" correctly. Creating actual A/B data is out of
// scope here (ADR-0003; ask a person before proceeding).
//
// Add this suite to component CI only once it no longer touches .github/.

class PracticeAcceptanceSuite extends FunSuite:

  private val MANIFEST_PATH     = Path.of("../fixtures/syn-state/manifest-demo.yaml")
  private val RESEARCH_OPP_PATH = Path.of("../fixtures/syn-state/research-opportunities.yaml")
  private val FRAMING_REG_PATH  = Path.of("../fixtures/syn-state/framing-register.yaml")

  private lazy val run: RunResult =
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH (run sbt from core/)")
    RunEngine.demoRunAt(Files.readString(MANIFEST_PATH), Instant.EPOCH) match
      case Right(r)  => r
      case Left(err) => throw AssertionError(s"RunEngine failed: $err")

  private lazy val runWithResearch: RunResult =
    assume(Files.exists(MANIFEST_PATH) && Files.exists(RESEARCH_OPP_PATH), "fixtures missing")
    RunEngine.demoRunAt(
      Files.readString(MANIFEST_PATH),
      Instant.EPOCH,
      Files.readString(RESEARCH_OPP_PATH)
    ) match
      case Right(r)  => r
      case Left(err) => throw AssertionError(s"RunEngine (research) failed: $err")

  private lazy val runWithFraming: RunResult =
    assume(
      Files.exists(MANIFEST_PATH) && Files.exists(RESEARCH_OPP_PATH) && Files.exists(
        FRAMING_REG_PATH
      ),
      "fixtures missing"
    )
    RunEngine.demoRunAt(
      Files.readString(MANIFEST_PATH),
      Instant.EPOCH,
      Files.readString(RESEARCH_OPP_PATH),
      Files.readString(FRAMING_REG_PATH)
    ) match
      case Right(r)  => r
      case Left(err) => throw AssertionError(s"RunEngine (framing) failed: $err")

  // ── S1: measurement definitions side by side ─────────────────────────────────
  // Passes when: DEF-STAFFED and DEF-LICENSED floors differ (gap = rooms closed for
  // staffing); P-PARITY verdict is DependsOn under both definitions (A-2, A-3).

  test("S1 passes: two measurement definitions present and DEF-STAFFED floor > DEF-LICENSED") {
    val defs = run.measurementDefs
    assert(defs.exists(_.definition.definitionId == "DEF-STAFFED"), "DEF-STAFFED missing")
    assert(defs.exists(_.definition.definitionId == "DEF-LICENSED"), "DEF-LICENSED missing")
    val staffed  = defs.find(_.definition.definitionId == "DEF-STAFFED").get
    val licensed = defs.find(_.definition.definitionId == "DEF-LICENSED").get
    assert(staffed.floor.value > licensed.floor.value, "DEF-STAFFED floor must exceed DEF-LICENSED")
  }

  test("S1 passes: P-PARITY DependsOn under both measurement definitions (A-2)") {
    for d <- run.measurementDefs do
      d.verdictForWagePlan match
        case DependsOn(_, _) => ()
        case other => fail(s"${d.definition.definitionId}: expected DependsOn, got $other")
  }

  // ── S2: subsidy-only → Misses; exclusion is CapacityBounded (E-3, D-2) ────────
  // Passes when: P-SUBSIDY verdict is Misses; warrantState is CapacityBounded;
  // staff floor and ceiling are displayed with conditions; removing any worker
  // source changes the ceiling (source traceability).

  test("S2 passes: P-SUBSIDY Misses with CapacityBounded warrant") {
    val p = run.plans.find(_.plan.planId == "P-SUBSIDY").get
    p.verdict match
      case Misses(_, ub, t) => assert(ub < t, s"P-SUBSIDY upper bound $ub must be < target $t")
      case other            => fail(s"P-SUBSIDY: expected Misses, got $other")
    assertEquals(p.warrantState.toString, "CapacityBounded")
  }

  test("S2 passes: staff floor and ceiling carry conditions (traceability)") {
    assert(run.floor.conditions.nonEmpty, "floor must carry conditions")
    assert(run.ceiling.conditions.nonEmpty, "ceiling must carry conditions")
  }

  // ── S3: wage-parity → DependsOn; trigger card present (E-4) ─────────────────
  // Passes when: P-PARITY verdict is DependsOn(sector-switching-fraction); a
  // trigger card accompanies the verdict with indicator and threshold.

  test("S3 passes: P-PARITY DependsOn sector-switching-fraction with trigger card") {
    val p = run.plans.find(_.plan.planId == "P-PARITY").get
    p.verdict match
      case DependsOn(variable, (lo, hi)) =>
        assertEquals(variable, "sector-switching-fraction")
        assert(lo >= 0.0 && hi <= 1.0, s"range must be in [0,1]: [$lo,$hi]")
      case other => fail(s"P-PARITY: expected DependsOn, got $other")
    assert(p.dependsOnTriggerCard.isDefined, "P-PARITY must carry a trigger card (E-4)")
  }

  // ── S4: status quo Misses with action items; P-WAGE CannotTellYet (E-5) ───────
  // Passes when: P-STATUS-QUO is Misses with action items;
  // P-WAGE is CannotTellYet with named open limits (pipeline completion rate).
  // E-5 cost-of-waiting is a known gap — see S4 partial fail test below.

  test("S4 partial: P-STATUS-QUO Misses with action items (E-5)") {
    val sq = run.plans.find(_.plan.planId == "P-STATUS-QUO").get
    sq.verdict match
      case Misses(_, _, _) => ()
      case other           => fail(s"P-STATUS-QUO: expected Misses, got $other")
    assert(sq.actionItems.nonEmpty, "P-STATUS-QUO must carry action items")
  }

  // E-5: cost-of-waiting not yet implemented — requires earliest-feasible-date definition
  test("S4 E-5: P-STATUS-QUO carries cost-of-waiting mentioning earliest feasible date".fail) {
    val sq = run.plans.find(_.plan.planId == "P-STATUS-QUO").get
    assert(sq.costOfWaiting.isDefined, "P-STATUS-QUO must carry cost-of-waiting (E-5)")
    sq.costOfWaiting.foreach { cow =>
      assert(
        cow.toLowerCase.contains("earliest feasible date"),
        s"cost-of-waiting must mention earliest feasible date (E-5), got: $cow"
      )
    }
  }

  test("S4 passes: P-WAGE CannotTellYet (pipeline open limit)") {
    val pw = run.plans.find(_.plan.planId == "P-WAGE").get
    pw.verdict match
      case CannotTellYet(limits) =>
        assert(limits.nonEmpty, "CannotTellYet must have open limits")
        assert(
          limits.exists(l =>
            l.toLowerCase.contains("completion") || l.toLowerCase.contains("training")
          ),
          s"open limits must name training/completion; got $limits"
        )
      case other => fail(s"P-WAGE: expected CannotTellYet, got $other")
  }

  // ── S5: analyst adds account; plan verdicts unchanged (C-3, C-4) ──────────────
  // Passes when: adding a zero-supply account to the manifest leaves every plan
  // verdict unchanged (status = "unchanged"); the S2 exclusion stays Misses.

  test("S5 passes: rerun with stub account leaves all verdicts unchanged") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.rerunWithAccount(
      Files.readString(MANIFEST_PATH),
      "A-ACCEPT-TEST",
      "Practice acceptance stub"
    ) match
      case Left(err) => fail(s"rerunWithAccount: $err")
      case Right(r) =>
        for c <- r.changes do
          assertEquals(c.status, "unchanged", s"${c.planId}: expected unchanged, got ${c.status}")
  }

  // ── S6: fire EV00000003 → C-001 goes to UnderReassessment (G-1, G-2, G-3) ────
  // Passes when: firing the wage-parity event moves C-001 to UnderReassessment
  // with a non-empty dependency path.

  test("S6 passes: EV00000003 fires and C-001 goes to UnderReassessment (G-2)") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    RunEngine.fireEvent(Files.readString(MANIFEST_PATH), "EV00000003") match
      case Left(err) => fail(s"fireEvent: $err")
      case Right(r) =>
        val c = r.affectedClaims.find(_.claimId == "C-001").getOrElse(fail("C-001 not affected"))
        assertEquals(c.validityState, "UnderReassessment")
        assert(c.dependencyPath.nonEmpty, "C-001 must have a dependency path (G-1)")
  }

  // ── S7: connected sectors; P-WAGE reach limited to child care (F-1, F-2, F-3) ─
  // Passes when: shared worker pool spans ≥3 sectors including CCARE;
  // P-WAGE and P-PARITY reach statements say "child care".

  test("S7 passes: shared pool spans ≥3 sectors including CCARE (F-1, F-3)") {
    val info = run.connectedSectorInfo
    assert(info.sectors.size >= 3, s"shared pool must span ≥3 sectors; got ${info.sectors}")
    assert(info.sectors.contains("CCARE"), "shared pool must include CCARE")
  }

  test("S7 passes: P-WAGE and P-PARITY reach limited to child care (F-2)") {
    for pid <- Vector("P-WAGE", "P-PARITY") do
      val p = run.plans.find(_.plan.planId == pid).get
      assert(
        p.reachStatement.toLowerCase.contains("child care"),
        s"$pid reach must say 'child care'; got: ${p.reachStatement}"
      )
  }

  // ── S8: constraint inventory; CON-HOME-PREF wont; CON-PROV-EXPAND cannot ──────
  // Passes when: both constraints appear in the inventory with correct mechanism
  // types and cannot/wont classifications (D-1, D-5).

  test("S8 passes: CON-HOME-PREF in inventory as wont/InternalGovernance (D-1)") {
    val e = run.constraintInventory.find(_.constraintId == "CON-HOME-PREF").getOrElse(
      fail("CON-HOME-PREF not in constraint inventory")
    )
    assertEquals(e.isCannotOrWont, "wont")
    assertEquals(e.bindingMechanismType, "InternalGovernance")
  }

  test("S8 passes: CON-PROV-EXPAND in inventory as cannot/EmpiricalCapacity (D-5)") {
    val e = run.constraintInventory.find(_.constraintId == "CON-PROV-EXPAND").getOrElse(
      fail("CON-PROV-EXPAND not in constraint inventory")
    )
    assertEquals(e.isCannotOrWont, "cannot")
    assertEquals(e.bindingMechanismType, "EmpiricalCapacity")
  }

  // ── S9: costed research menu, ranked, with measurement gaps (H-1, H-2, H-3) ──
  // Passes when: menu has ≥2 costed studies, rank-1 appears before rank-2,
  // at least one measurement-gap entry, and the menu covers both P-PARITY
  // DependsOn and P-WAGE CannotTellYet verdicts.

  test("S9 passes: research menu covers DependsOn and CannotTellYet verdicts (H-1)") {
    val menu = runWithResearch.researchMenu
    assert(menu.nonEmpty, "research menu must be non-empty")
    assert(
      menu.flatMap(_.verdicsCouldMove).exists(vm => vm.planId == "P-PARITY"),
      "menu must cover P-PARITY DependsOn (H-1)"
    )
    assert(
      menu.flatMap(_.verdicsCouldMove).exists(vm => vm.planId == "P-WAGE"),
      "menu must cover P-WAGE CannotTellYet (H-1)"
    )
    val costed = menu.count(_.indicativeCostRange.isDefined)
    assert(costed >= 2, s"S9 requires ≥2 costed studies; found $costed")
    val r1 = menu.find(_.rank == 1).getOrElse(fail("rank-1 entry missing"))
    val r2 = menu.find(_.rank == 2).getOrElse(fail("rank-2 entry missing"))
    assert(menu.indexOf(r1) < menu.indexOf(r2), "rank-1 must precede rank-2 (H-2)")
    assert(menu.exists(_.isMeasurementGap), "menu must include ≥1 measurement-gap entry (H-3)")
  }

  // ── S10: two-world test — C2 harness ─────────────────────────────────────────
  // Full S10 requires two sealed deliveries (ADR-0003). This test verifies the
  // C2 harness is wired: compareRuns on two identical runs reports all plans
  // as indistinguishable. Building practice A/B data is out of scope here.

  test("S10 C2 harness: compareRuns on identical runs → all plans indistinguishable") {
    val r    = run
    val cmp  = RunEngine.compareRuns(r, r)
    val diff = cmp.filter(!_.indistinguishable)
    assert(
      diff.isEmpty,
      s"S10: comparing identical runs should yield no distinguishable plans; got diffs on: ${diff.map(_.planId)}"
    )
  }

  test("S10 C2 harness: compareRuns on different verdicts detects difference") {
    // Synthetic: build a second result where P-SUBSIDY verdict is changed.
    // This confirms compareRuns can detect a real difference.
    val r = run
    val pls = r.plans.map { p =>
      if p.plan.planId == "P-SUBSIDY"
      then p.copy(verdict = HoldsUp(s"synthetic override for S10 test"))
      else p
    }
    val modified = r.copy(plans = pls)
    val cmp      = RunEngine.compareRuns(r, modified)
    val subsidyCmp =
      cmp.find(_.planId == "P-SUBSIDY").getOrElse(fail("P-SUBSIDY not in comparison"))
    assert(
      !subsidyCmp.indistinguishable,
      "S10: P-SUBSIDY must be distinguishable when verdicts differ"
    )
  }

  // ── S11: rival framings; common ground; disputes classified (FR-L, L-1–L-10) ──
  // Passes when: 3 party views load; common ground warrantClass = CapacityBounded
  // (matches S2 exclusion); value dispute recorded as not_yet_swept (L-4 not yet run).
  // L-4 objective sweep is a known gap — see S11 fail test below.

  test(
    "S11 partial: 3 party views, common ground CapacityBounded, value dispute recorded as not yet swept"
  ) {
    val fr = runWithFraming.framingResult.getOrElse(fail("framingResult missing"))
    assertEquals(fr.partyViews.size, 3, "S11 requires 3 party views")
    assertEquals(fr.commonGround.warrantClass, "CapacityBounded", "S11 common ground must match S2")
    val valueDispute = fr.disputes.find(_.kind == "value").getOrElse(fail("value dispute missing"))
    assertEquals(
      valueDispute.currentState,
      "not_yet_swept",
      "value dispute must be recorded as not_yet_swept (L-4 objective sweep not yet run)"
    )
  }

  // L-4, L-8: value dispute swept across party objectives — not yet implemented
  test("S11 L-4 L-8: value dispute swept across party objectives".fail) {
    val fr           = runWithFraming.framingResult.getOrElse(fail("framingResult missing"))
    val valueDispute = fr.disputes.find(_.kind == "value").getOrElse(fail("value dispute missing"))
    assertEquals(
      valueDispute.currentState,
      "swept_not_arbitrated",
      "value dispute must be swept_not_arbitrated once L-4 objective sweep runs"
    )
  }

  // ── S12: rule-driven warnings; five types fire before event (K-1–K-5) ─────────
  // Passes when: P-PARITY has K-1 (ChoiceSetChange), K-2 (HiddenAttribute),
  // K-3 (OutOfRange), K-5 (SharedPool) warnings; no warning carries a size
  // estimate for an unidentified effect (K-7); the EV00000003 flow exercises
  // the full S6/G-2 path.

  test("S12 passes: P-PARITY has all four required warning types (K-1 to K-5)") {
    import fathom.warnings.{ChoiceSetChange, HiddenAttribute, OutOfRange, SharedPool}
    val p = run.plans.find(_.plan.planId == "P-PARITY").get
    assert(p.warnings.exists(_.isInstanceOf[ChoiceSetChange]), "K-1 ChoiceSetChange missing")
    assert(p.warnings.exists(_.isInstanceOf[HiddenAttribute]), "K-2 HiddenAttribute missing")
    assert(p.warnings.exists(_.isInstanceOf[OutOfRange]), "K-3 OutOfRange missing")
    assert(p.warnings.exists(_.isInstanceOf[SharedPool]), "K-5 SharedPool missing")
  }

  test("S12 passes: no warning carries a size for an unidentified effect (K-7)") {
    val sizeRE =
      raw"(?i)(increases?\s+by|decreases?\s+by|reduces?\s+by|effect\s+of\s+\d|\bestimated\s+to\s+be\b)".r
    for w <- run.warnings do
      assert(
        sizeRE.findFirstIn(w.description).isEmpty,
        s"K-7: warning ${w.warningId} claims a size: ${w.description}"
      )
  }

  // ── Integrity gate (SC-8) ────────────────────────────────────────────────────
  // Passes when: the JSON snapshot carries no forecast, unsupported probability,
  // or recommendation in any text field; structural fields are present.

  test("SC-8 integrity gate passes on the demo run snapshot") {
    val json       = Json.encodeRunResult(run)
    val violations = IntegrityGate.checkSnapshot(json)
    assert(
      violations.isEmpty,
      s"SC-8: integrity gate found ${violations.size} violation(s):\n${violations.map(_.description).mkString("\n")}"
    )
  }

  test("SC-8 integrity gate detects injected forecast text in scanned fields") {
    val json = Json.encodeRunResult(run)
    // Inject a forbidden "will" term into a scanned field (reason) alongside valid content
    val dirty = json.replace(
      "\"reason\": \"",
      "\"reason\": \"This plan will reach target. "
    )
    val violations = IntegrityGate.checkSnapshot(dirty)
    val hasTextViol = violations.exists { v =>
      val d = v.description.toLowerCase
      d.contains("will") || d.contains("forecastviolation")
    }
    assert(hasTextViol, s"SC-8: injected forecast not detected; violations: $violations")
  }
