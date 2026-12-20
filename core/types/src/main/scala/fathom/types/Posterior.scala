package fathom.types

// ─── Uncertainty: no estimated quantity is ever a point ──────────────────────
// SDF §14.2, §10.3

/** Deliberately has no `point: A` member. §10 licenses probabilistic, bounded and comparative
  * claims about parameters — never exact ones.
  */
trait Posterior[A]:
  def credibleInterval(mass: Double): (A, A)
  def versus(other: Posterior[A]): Posterior[Comparison]
  def reliability: Reliability
