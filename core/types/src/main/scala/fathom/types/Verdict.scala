package fathom.types

// ─── Verdict classes (FR-E-2, E-2) ───────────────────────────────────────────
// The four classes are mutually exclusive; a plan-×-account-×-scenario cell
// always receives exactly one.

sealed trait Verdict

/** ∀ account, scenario: L ≥ T ∧ no open limit. */
final case class HoldsUp(reach: String) extends Verdict

/** ∀ account, scenario: upper bound U < target T. */
final case class Misses(
    reason: String,
    upperBound: Double,
    target: Double
) extends Verdict

/** Some cells hold up, some miss; variable v separates them (FR-E-4). */
final case class DependsOn(
    variable: String,
    range: (Double, Double)
) extends Verdict

/** Bounds straddle T, or a required limit is unexamined. */
final case class CannotTellYet(openLimits: Vector[String]) extends Verdict
