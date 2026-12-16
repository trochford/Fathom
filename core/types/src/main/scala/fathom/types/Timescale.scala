package fathom.types

// ─── Timescales, and the ordering that licenses parameterisation ──────────────
// SDF §14.2

sealed trait Timescale
sealed trait Phylogenetic  extends Timescale  // S0
sealed trait Developmental extends Timescale  // S1
sealed trait Commitment    extends Timescale  // S2
sealed trait Learning      extends Timescale  // S3
sealed trait Deployment    extends Timescale  // S4

@scala.annotation.implicitNotFound(
  "No evidence that ${A} changes more slowly than ${B}. A faster process may " +
  "not parameterise a slower one; it can only be evidence for it."
)
sealed trait Slower[A <: Timescale, B <: Timescale]

object Slower:
  private def ev[A <: Timescale, B <: Timescale]: Slower[A, B] = new Slower[A, B] {}

  // Direct adjacencies (four pairs)
  given Slower[Phylogenetic,  Developmental] = ev
  given Slower[Developmental, Commitment]    = ev
  given Slower[Commitment,    Learning]      = ev
  given Slower[Learning,      Deployment]    = ev

  // Transitive pairs — no instance runs the other way (remaining six)
  given Slower[Phylogenetic,  Commitment]    = ev
  given Slower[Phylogenetic,  Learning]      = ev
  given Slower[Phylogenetic,  Deployment]    = ev
  given Slower[Developmental, Learning]      = ev
  given Slower[Developmental, Deployment]    = ev
  given Slower[Commitment,    Deployment]    = ev

// ─── TimescaleTag: ties the type parameter T to its runtime rate ──────────────
// Private singleton instances so the timescale traits need not be re-extended
// outside this file.

private object PhyloVal  extends Phylogenetic
private object DevelVal  extends Developmental
private object CommitVal extends Commitment
private object LearnVal  extends Learning
private object DeployVal extends Deployment

/** Witness tying the type-level referent rate to a value. The constructor is
  * private and the only instances are the closed givens below, so
  * `TimescaleTag[Developmental](Learning)` cannot be built. A tag typed at T
  * necessarily carries T's own rate. */
sealed abstract class TimescaleTag[T <: Timescale](val rate: Timescale)

object TimescaleTag:
  given TimescaleTag[Phylogenetic]  = new TimescaleTag[Phylogenetic](PhyloVal)  {}
  given TimescaleTag[Developmental] = new TimescaleTag[Developmental](DevelVal) {}
  given TimescaleTag[Commitment]    = new TimescaleTag[Commitment](CommitVal)   {}
  given TimescaleTag[Learning]      = new TimescaleTag[Learning](LearnVal)      {}
  given TimescaleTag[Deployment]    = new TimescaleTag[Deployment](DeployVal)   {}
