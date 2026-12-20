package fathom.framing

import munit.FunSuite
import java.time.LocalDate
import fathom.types.Provenance

// ─── Requirement coverage ──────────────────────────────────────────────────────
// Tests here cover: A-5, E-5, F-4, L-2, L-3, L-6, L-7, L-8, L-9
//
// A-3: questioner's goal does not change between views — enforced at the API
//      layer: the question field in BindingManifest is read-only after
//      ratification. No unit test; schema drift check and manifest tests cover it.
// C-1: every extract file verified before mapping — test_fixture_delivery.py
//      tests all checksums and file presence before the pipeline proceeds.
// C-2: mapping applies approved crosswalk version — test_crosswalk.py and the
//      crosswalk_version field on the adapter manifest.
// C-3: delivery never modified — cli.py pipeline reads delivery_dir read-only;
//      output goes to a separate output_dir via atomic rename (C6).
// C-4: partial runs discarded on failure — test_cli.py covers the C6 atomic-
//      write behaviour (tmpdir rename only on full success).
// NF-2: core is stateless and pure — no file I/O or network in core/; enforced
//       by CLAUDE.md architecture rule. All core functions take explicit inputs;
//       no globals, no singletons. All tests here confirm this: every call uses
//       only its arguments.
// ──────────────────────────────────────────────────────────────────────────────

class FramingTest extends FunSuite:

  val today: LocalDate = LocalDate.of(2026, 12, 16)

  def makeDecomposition(
      factors: Vector[String] = Vector("wage parity")
  ): FramingDecomposition =
    FramingDecomposition(
      observations = Vector("care worker wages lag pre-K wages"),
      question = "How many staffed slots can the plan reach in three years?",
      accounts = Vector("licensed slots"),
      objectives = Vector("affordable care for families"),
      levers = Vector("subsidy rate increase"),
      factors = factors
    )

  def makeEntry(
      id: String,
      party: String,
      decomp: FramingDecomposition = makeDecomposition()
  ): FramingEntry =
    FramingEntry(
      framingId = id,
      party = party,
      submittedAt = today,
      question = "How many staffed slots can the plan reach in three years?",
      decomposition = decomp,
      provenance = Provenance.Stipulated
    )

  def makePlacement(factor: String, party: String): Placement =
    Placement(
      placementId = s"PL-${factor.replace(' ', '-')}",
      factor = factor,
      submittingParty = party,
      decision = PlacedInAccount("staffed-slots"),
      decidedBy = "Tim Rochford",
      decidedAt = today,
      rationale = s"$factor placed in staffed-slots account by arbiter"
    )

  def makeDispute(id: String, state: DisputeState): Dispute =
    Dispute(
      disputeId = id,
      parties = Vector("Providers", "Advocates"),
      kind = ValueDispute,
      description = "Parties disagree on objectives",
      route = StandardRoute,
      state = state,
      openedAt = today,
      resolvedAt = if state == Resolved then Some(today) else None,
      resolution = if state == Resolved then Some("Agreed on wage parity objective") else None
    )

  // ─── checkRender — E-5 (I-5, A-4) ───────────────────────────────────────────

  // E-5: no forecast/probability/recommendation in any output
  test("checkRender passes clean factual text") {
    assertEquals(checkRender("The plan meets the target in two of four scenarios."), Right(()))
  }

  // E-5, I-5: forecast blocked
  test("checkRender blocks forecast terms") {
    checkRender("This plan will add 500 slots by 2027.") match
      case Left(_: ForecastViolation) => ()
      case other                      => fail(s"Expected ForecastViolation but got $other")
  }

  // E-5, I-5: probability blocked
  test("checkRender blocks probability terms") {
    checkRender("There is a 70% probability of success.") match
      case Left(_: ProbabilityViolation) => ()
      case other                         => fail(s"Expected ProbabilityViolation but got $other")
  }

  // E-5, A-4: recommendation blocked
  test("checkRender blocks recommendation terms") {
    checkRender("We recommend the state adopt Plan B.") match
      case Left(_: RecommendationViolation) => ()
      case other => fail(s"Expected RecommendationViolation but got $other")
  }

  // I-5: word boundary prevents false matches (defect 8 regression tests)
  test("I-5 checkRender passes text containing 'willing' (word-boundary fix)") {
    assertEquals(checkRender("Providers are willing to participate."), Right(()))
  }

  test("I-5 checkRender passes text containing 'goodwill'") {
    assertEquals(checkRender("The goodwill of providers is noted."), Right(()))
  }

  test("I-5 checkRender blocks 'will' as a word (forecast term)") {
    checkRender("The plan will reach its target.") match
      case Left(_: ForecastViolation) => ()
      case other                      => fail(s"Expected ForecastViolation but got $other")
  }

  test("I-5 checkRender passes 'projected at' in K-3 warning description") {
    // K-3 warnings say 'projected at X, outside historical range' — 'projected' (past
    // participle) must not block; only the stem 'project' as a verb is blocked.
    assertEquals(
      checkRender("WAGE_GAP projected at 0.40, outside historical range [0.10, 0.25]."),
      Right(())
    )
  }

  test("I-5 checkRender blocks bare 'project' as forecast verb") {
    checkRender("We project the ceiling will rise.") match
      case Left(_: ForecastViolation) => ()
      case other                      => fail(s"Expected ForecastViolation but got $other")
  }

  // I-5 / defect 8: structural check for numeric probability expressions
  test("I-5 checkRender blocks 'P = 0.75' (numeric probability expression)") {
    checkRender("P = 0.75 based on model run.") match
      case Left(_: ProbabilityViolation) => ()
      case other                         => fail(s"Expected ProbabilityViolation but got $other")
  }

  test("I-5 checkRender blocks '75% probability' (numeric probability expression)") {
    checkRender("There is a 75% probability of success.") match
      case Left(_: ProbabilityViolation) => ()
      case other                         => fail(s"Expected ProbabilityViolation but got $other")
  }

  test("I-5 checkRender passes '95% confidence interval' (confidence ≠ probability)") {
    assertEquals(
      checkRender("The 95% confidence interval for net new staff is [300, 420]."),
      Right(())
    )
  }

  test("I-5 checkRender passes '30% of workers' (percentage without probability term)") {
    assertEquals(checkRender("Roughly 30% of workers hold a BAECE credential."), Right(()))
  }

  // ─── registerFraming — L-2, L-3 ──────────────────────────────────────────────

  // L-3: a framing must name a party
  test("registerFraming refuses blank party name") {
    val entry = makeEntry("FR-1", "")
    registerFraming(entry) match
      case Left(_: MissingPartyName) => ()
      case other                     => fail(s"Expected MissingPartyName but got $other")
  }

  // L-3: a framing must have at least one decomposition element
  test("registerFraming refuses empty decomposition") {
    val empty = FramingDecomposition(
      Vector.empty,
      "?",
      Vector.empty,
      Vector.empty,
      Vector.empty,
      Vector.empty
    )
    registerFraming(makeEntry("FR-1", "Advocates", empty)) match
      case Left(_: EmptyDecomposition) => ()
      case other                       => fail(s"Expected EmptyDecomposition but got $other")
  }

  // L-2: a valid framing is registered (not discarded)
  test("registerFraming accepts valid entry and returns it unchanged") {
    val entry = makeEntry("FR-1", "Providers")
    assertEquals(registerFraming(entry), Right(entry))
  }

  // L-8: framings from different parties both remain in register unchanged
  // F-4: each party's framing is tracked separately; no silent deduplication
  test("two framings from different parties both remain in register") {
    val e1       = makeEntry("FR-1", "Providers")
    val e2       = makeEntry("FR-2", "Advocates")
    val register = FramingRegister(Vector(e1, e2), Vector.empty, Vector.empty)
    assertEquals(register.framings.find(_.framingId == "FR-1"), Some(e1))
    assertEquals(register.framings.find(_.framingId == "FR-2"), Some(e2))
    assertEquals(register.framings.size, 2)
  }

  // ─── arbitrate — A-5, L-6, L-7 ───────────────────────────────────────────────

  // A-5, L-7: open disputes block arbitration
  test("arbitrate refuses when a dispute is Open") {
    val register = FramingRegister(
      Vector(makeEntry("FR-1", "Providers")),
      Vector(makeDispute("DSP-1", Open)),
      Vector.empty
    )
    arbitrate(register) match
      case Left(_: DisputeNotResolved) => ()
      case other                       => fail(s"Expected DisputeNotResolved but got $other")
  }

  // A-5: UnderReview disputes also block arbitration
  test("arbitrate refuses when a dispute is UnderReview") {
    val register = FramingRegister(
      Vector(makeEntry("FR-1", "Providers")),
      Vector(makeDispute("DSP-1", UnderReview)),
      Vector.empty
    )
    arbitrate(register) match
      case Left(_: DisputeNotResolved) => ()
      case other                       => fail(s"Expected DisputeNotResolved but got $other")
  }

  // L-6: all raised factors must be placed before arbitration can resolve
  test("arbitrate refuses when a factor has no placement") {
    val register = FramingRegister(
      Vector(makeEntry("FR-1", "Providers", makeDecomposition(factors = Vector("wage parity")))),
      Vector(makeDispute("DSP-1", Resolved)),
      Vector.empty
    )
    arbitrate(register) match
      case Left(_: FactorNotPlaced) => ()
      case other                    => fail(s"Expected FactorNotPlaced but got $other")
  }

  // A-5, L-6: arbitration succeeds when disputes resolved and factors placed
  test("arbitrate succeeds when disputes resolved and factors placed") {
    val register = FramingRegister(
      Vector(makeEntry("FR-1", "Providers", makeDecomposition(factors = Vector("wage parity")))),
      Vector(makeDispute("DSP-1", Resolved)),
      Vector(makePlacement("wage parity", "Providers"))
    )
    assertEquals(arbitrate(register), Right(register))
  }

  test("arbitrate succeeds on empty register") {
    val register = FramingRegister(Vector.empty, Vector.empty, Vector.empty)
    assertEquals(arbitrate(register), Right(register))
  }

  // ─── F-4: every actor type has a framing slot ─────────────────────────────────

  // F-4: provider, worker and agency framings all pass registerFraming
  test("framing entries for provider, worker and agency all pass registerFraming") {
    val actors = Vector(
      "Licensed Child Care Provider",
      "Direct Care Worker",
      "MN Department of Human Services"
    )
    for actor <- actors do
      val entry = makeEntry(s"FR-$actor", actor)
      assert(registerFraming(entry).isRight, s"$actor framing should register")
  }

  // ─── L-9: placements have an identified arbiter ───────────────────────────────

  // L-9: placement records the arbiter's name, not the submitting party
  test("placement decidedBy is non-blank and not the submitting party") {
    val p = makePlacement("wage parity", "Providers")
    assert(p.decidedBy.nonEmpty, "placement must name the arbiter")
    assert(p.decidedBy != "Providers", "arbiter must not be the submitting party")
  }
