package fathom.types

// ─── Constraint: hard truncates, soft prices ─────────────────────────────────
// SDF §14.2, §6

enum Constraint:
  case Hard(removes: Set[OptionId]) // truncation: removes options outright
  case Soft(price: ShadowPrice)     // pricing: attaches a cost

// ─── Feasibility: actual and perceived sets ───────────────────────────────────
// SDF §6.2: the divergence is first-class, not measurement error.

object Feasible:
  opaque type Actual[A]    = Vector[A]
  opaque type Perceived[A] = Vector[A]

  /** The only route to an Actual set: screening must actually happen. */
  def screen[A](op: Operator[A])(e: Environment, s: PersonState): Actual[A] =
    op(e, s).toVector

  /** Belief about availability is a separate object with its own constructor. There is no
    * conversion in either direction.
    */
  def believed[A](options: Vector[A]): Perceived[A] = options

/** The divergence is a first-class value, not measurement error (§6.2). */
final case class FeasibilityGap[A](
    actual: Feasible.Actual[A],
    perceived: Feasible.Perceived[A]
)
