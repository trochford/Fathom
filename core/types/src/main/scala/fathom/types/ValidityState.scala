package fathom.types

// ─── Validity states (FR-G-3) ─────────────────────────────────────────────────
// Warrant state and validity state are SEPARATE fields (G-3) — never merged.

sealed trait ValidityState

/** All inputs current; no subscribed event has fired. */
case object Current extends ValidityState

/** Time has passed; no event triggered, but review date is approaching. */
case object Aging extends ValidityState

/** A subscribed event matched; claim is pending re-evaluation (G-2). */
case object UnderReassessment extends ValidityState

/** Underlying data or rule changed; claim is no longer supported. */
case object Stale extends ValidityState
