package fathom.types

// ─── The five strata and their state types ───────────────────────────────────
// SDF §14.2

final case class S0State(domains: Set[MotiveDomain])

final case class S1State(
    weights: Posterior[Motives.MotiveWeights],
    discount: Posterior[Discount],
    priorPrecision: Posterior[Precision]
)

final case class S2State(
    goals: Set[Goal],
    identities: Map[Identity, Investment],
    attainability: Map[Goal, Posterior[Probability]]
)

/** Representations live at S3 (§7.7), so they are part of S3's state. */
final case class ReflexiveState(
    selfModels: Map[String, ModelBody[Self.type, ?, ?]],
    otherModels: Map[PersonId, OtherModel[?]],
    categoryModels: Map[String, CategoryModel[?]],
    commonGround: Vector[Model.BelievedCommonGround[?]],
    confidence: Map[OptionId, Posterior[Double]], // second-order accuracy
    depth: 0 | 1 | 2
) // stipulated, not fitted

final case class S3State[U <: RewardUnit](
    values: Map[OptionId, Posterior[Units.Value[U]]],
    beliefs: Posterior[WorldModel],
    uncertainty: Map[OptionId, Precision],
    reflexive: ReflexiveState
)

final case class S4State[U <: RewardUnit](
    accumulated: Double,
    fixation: Option[OptionId],
    boundary: Double
)

/** Observed behaviour: the input to mentalising and S1 updating. */
final case class ObservedBehaviour(
    who: PersonId,
    choice: Choice,
    context: Environment
)

// ─── Transitions ──────────────────────────────────────────────────────────────
// SDF §14.2: the `using` clauses are the dependency declaration;
// each transition may name only state belonging to strata above it.

object Transitions:
  def stepS1(s: S1State, e: CohortEvidence)(using S0State): S1State = ???

  def stepS2(s: S2State, e: Vector[AttemptResult])(
      using
      S1State,
      FeasibilityGap[OptionId]
  ): S2State = ???

  /** Ordinary S3 updating also consumes evidence about minds (§7.8). Revalidation is NOT here — it
    * targets slow state and stays behind its trigger, appearing as `reviseCommitment` in
    * Owner.scala.
    */
  def stepS3[U <: RewardUnit](
      s: S3State[U],
      o: Outcome[U],
      social: Vector[ObservedBehaviour]
  )(
      using
      S1State,
      S2State,
      ReflexiveConfig
  ): S3State[U] = ???

  def stepS4[U <: RewardUnit](s: S4State[U], p: Percept)(
      using
      S3State[U],
      AttentionPolicy,
      TimeCost
  ): S4State[U] = ???

// ─── Valuation ────────────────────────────────────────────────────────────────

object Valuation:
  /** Accepts only a screened set, and the *perceived* one, since behaviour follows belief about
    * availability (§6.5).
    */
  def value[A, U <: RewardUnit](options: Feasible.Perceived[A])(
      using
      Motives.MotiveWeights,
      ShadowPrices,
      Attributes[A, U]
  ): Vector[Units.Value[U]] = ???

// ─── Social closure ───────────────────────────────────────────────────────────

final case class Lagged[T <: Timescale, A](value: A, years: Double)

object Aggregate:
  def apply(behaviour: Vector[Choice], e: Environment): Environment = ???

  /** Calibration reaches S1 only through a lag at developmental scale. */
  def calibrate(e: Environment): Lagged[Developmental, S1State => S1State] = ???
