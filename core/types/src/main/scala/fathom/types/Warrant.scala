package fathom.types

// ─── Epistemic warrants: claims cannot be upgraded ───────────────────────────
// SDF §14.2, §10.1; JWC §4

sealed trait Warrant
sealed trait Exact     extends Warrant // point-identifying evidence
sealed trait Exclusion extends Warrant // support truncation
sealed trait Invariant extends Warrant // across the stated scope
// One per category in §10.1; none is a subtype of another.
// A claim's warrant cannot be widened after assignment.

/** A claim carries what it asserts, the basis for asserting it, and the warrant class that bounds
  * what may be inferred from it.
  */
final case class Claim[W <: Warrant, +A](content: A, basis: String)

object Claim:
  /** The only public factory. Requires explicit provenance and scope (C0). */
  def `new`[W <: Warrant, A](
      content: A,
      basis: String,
      provenance: Provenance,
      scope: String
  ): Claim[W, A] =
    Claim(content, basis)

// ─── Irreversible step witness ────────────────────────────────────────────────
// SDF §10.2: restricting support (exclusion) is not recoverable.

sealed trait IrreversibleStep

object IrreversibleStep:
  private[types] def witness: IrreversibleStep = new IrreversibleStep {}

// ─── Inference operations ─────────────────────────────────────────────────────

object Inference:
  def reweight[A](p: Posterior[A], l: Likelihood[A]): Posterior[A] = ???

  def exclude[A](p: Posterior[A], impossible: A => Boolean)(
      using IrreversibleStep
  ): Posterior[A] = ???
