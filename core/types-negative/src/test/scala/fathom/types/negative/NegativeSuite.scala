package fathom.types.negative

// §14.3 rejected expressions: each test asserts that a specific expression
// fails to compile. If a test starts passing (i.e., typeCheckErrors returns
// empty), a type-level guarantee has been lost — stop and report.
class NegativeSuite extends munit.FunSuite:

  import scala.compiletime.testing.typeCheckErrors

  // ── §10.3: Posterior has no point accessor ──────────────────────────────────
  // "A `point` accessor on `Posterior`, or any way to read a single value
  //  out of an estimate."
  test("Posterior[A] has no .point accessor") {
    assert(
      typeCheckErrors(
        "import fathom.types.*; val p: Posterior[Int] = ???; p.point"
      ).nonEmpty,
      "Expected Posterior[Int].point to fail: no point accessor exists"
    )
  }

  // ── §6.2: Feasible.Actual and Feasible.Perceived are not interconvertible ───
  // "A conversion in either direction between `Feasible.Actual` and
  //  `Feasible.Perceived`."
  test("Feasible.Actual[A] cannot be passed where Feasible.Perceived[A] is required") {
    assert(
      typeCheckErrors("""
        import fathom.types.*
        import fathom.types.Feasible.*
        def needsPerceived(p: Perceived[Int]): Unit = ()
        val actual: Actual[Int] = screen(_ => Set(1, 2, 3))(???, ???)
        needsPerceived(actual)
      """).nonEmpty,
      "Expected Actual[A] → Perceived[A] conversion to fail"
    )
  }

  test("Feasible.Perceived[A] cannot be passed where Feasible.Actual[A] is required") {
    assert(
      typeCheckErrors("""
        import fathom.types.*
        import fathom.types.Feasible.*
        def needsActual(a: Actual[Int]): Unit = ()
        val perceived: Perceived[Int] = believed(Vector(1, 2, 3))
        needsActual(perceived)
      """).nonEmpty,
      "Expected Perceived[A] → Actual[A] conversion to fail"
    )
  }

  // ── §2.2: Value[U] and InvTemp[U] must share reward unit U ─────────────────
  // "Value[U] and InvTemp[U] mixed across reward units (§2.2)."
  test("softmax rejects Value[Utils] with InvTemp[Currency]") {
    assert(
      typeCheckErrors("""
        import fathom.types.*
        import fathom.types.Units.*
        val qs: Vector[Value[Utils]]      = ???
        val beta: InvTemp[Currency]       = ???
        softmax(qs, beta)
      """).nonEmpty,
      "Expected softmax[U] to reject mismatched reward units"
    )
  }

  // ── §10.2: Inference.exclude requires IrreversibleStep witness ──────────────
  // "An exclusion without an explicit `IrreversibleStep` witness (§10.2)."
  test("Inference.exclude fails without IrreversibleStep in scope") {
    assert(
      typeCheckErrors("""
        import fathom.types.*
        val p: Posterior[Int] = ???
        Inference.exclude(p, (_: Int) => false)
      """).nonEmpty,
      "Expected Inference.exclude to require IrreversibleStep"
    )
  }

  // ── EvidenceFor: fast evidence cannot parameterise slow timescale ───────────
  // "A faster process may not parameterise a slower one; it can only be
  //  evidence for it." (Slower implicitNotFound message)
  test("EvidenceFor[Slow, Fast] requires Slower[Slow, Fast], not Slower[Fast, Slow]") {
    assert(
      typeCheckErrors("""
        import fathom.types.*
        val f: Int => Likelihood[String] = ???
        EvidenceFor[Deployment, Phylogenetic, Int, String](f)
      """).nonEmpty,
      "Expected EvidenceFor[Deployment, Phylogenetic] to fail: Deployment is faster than Phylogenetic"
    )
  }
