package fathom.types

// ─── Warrant states (CBS §10, FR-G-3) ────────────────────────────────────────
// Eight categories from CBS §10; stored separately from ValidityState (G-3).
// The claim ceiling is determined by the binding mechanism that produces it.

sealed trait WarrantState

/** An accounting identity holds and its terms are measured; impossible to
  * exceed by plan design. */
case object AccountingExcluded extends WarrantState

/** Supply or capacity is bounded by an operational constraint. */
case object CapacityBounded extends WarrantState

/** The mechanism type legally or institutionally prohibits the outcome. */
case object MechanismExcluded extends WarrantState

/** Bounded: upper and lower bounds are both identified. */
case object Bounds extends WarrantState

/** Directional: sign or direction is identified; magnitude is not. */
case object Directional extends WarrantState

/** Multiple accounts agree on direction but disagree on mechanism or size. */
case object Contested extends WarrantState
