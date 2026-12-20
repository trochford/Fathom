package fathom.types

// ─── Reflexivity: a modelled object is not the object (§7) ───────────────────
// SDF §14.2

sealed trait Owner
case object Self extends Owner

/** Owner identity is carried at the value level, not the type level: the type distinguishes self
  * from other from category, the `id` distinguishes one person from another. Singleton types per
  * person would be unusable.
  */
final case class Other(id: PersonId)     extends Owner
final case class Category(label: String) extends Owner

// ─── Model: a posterior over another thing, never the thing itself ────────────
// SDF §7.3, §7.7

/** A representation is a POSTERIOR over A, never an A (§7.3), and it carries the referent's
  * timescale so that a jump in the posterior over a slow quantity is attributed to prior error
  * rather than to change (§7.7).
  */
opaque type Model[O <: Owner, A, T <: Timescale] = ModelBody[O, A, T]

/** The three rates of §7.7 are all here: the update rate is S3 by construction, `referent` carries
  * the referent's rate, and this record gives evidence ARRIVAL — which needs THREE quantities, not
  * a count, because severing and scarcity are different failures.
  */
final case class EvidenceRecord(
    potential: ExposureDenominator, // NOT observed — see below
    sampled: Int,                   // occasions the agent actually created or took
    received: Int,                  // occasions that actually yielded a signal
    elapsed: java.time.Duration
):

  /** The actor's own selection: how much of the available opportunity the agent's policy declined.
    * This is the R3 quantity.
    */
  def samplingRatio: Double = sampled.toDouble / math.max(potential.value, 1)

  /** The channel's reliability, conditional on having tried. Not R3. */
  def yieldRatio: Double = received.toDouble / math.max(sampled, 1)

  /** R3 made REPRESENTABLE — and computable only once `potential` is supplied, which it never is by
    * observation. The canonical case is `sampled == 0`: the agent believed the option unavailable,
    * never attempted it, and so generated no opportunity for correction.
    */
  def severed(using cfg: ReflexiveConfig): Boolean =
    potential.value > 0 && samplingRatio < cfg.severanceThreshold

  def arrivalRate: Double = received.toDouble / math.max(elapsed.toSeconds, 1L)

/** "Occasions on which evidence COULD have been sought" is counterfactual. It is never read off
  * data. It is a binding with declared provenance.
  */
final case class ExposureDenominator(
    value: Int,
    provenance: Provenance, // Stipulated or Estimated — never Measured
    basis: String
)

/** Thresholds are bindings, not architecture. */
final case class ReflexiveConfig(severanceThreshold: Double, level0: Level0Policy)

enum Level0Policy:
  case UniformRandom, SalienceFollowing, NaiveBestResponse

final case class ModelBody[O <: Owner, A, T <: Timescale](
    owner: O,
    belief: Posterior[A],
    referent: TimescaleTag[T],
    sampling: EvidenceRecord,
    provenance: Provenance, // own inference, testimony, transmission
    knownBias: Option[String]
)

object Model:
  /** Takes evidence, never a truth value. There is no constructor that accepts an A, and no
    * accessor that returns one.
    */
  def from[O <: Owner, A, T <: Timescale](
      owner: O,
      prior: Posterior[A],
      evidence: Vector[Likelihood[A]]
  )(
      using TimescaleTag[T]
  ): Model[O, A, T] = ???

  /** Common ground is a flag rather than an infinite belief tower (§7.6). */
  final case class BelievedCommonGround[A](
      content: A,
      credence: Double,
      establishedBy: String
  )

// ─── Mentalising ──────────────────────────────────────────────────────────────

type Id[A] = A

/** A person model is over individual values… */
type OtherModel[TA <: Timescale] = AgentModel[Other, Id, TA]

/** …a category model is over distributions of them — hyperparameters, not a representative member.
  */
type CategoryModel[TA <: Timescale] = AgentModel[Category, Distribution, TA]

final case class AgentModel[O <: Owner, F[_], TA <: Timescale](
    weights: Model[O, F[Motives.MotiveWeights], Developmental],
    beliefs: Model[O, F[WorldModel], Learning],
    perceived: Model[O, F[Feasible.Perceived[OptionId]], Learning],
    actual: Model[O, F[Feasible.Actual[OptionId]], TA],
    policy: Model[O, F[Double], Deployment]
)

trait Mentalise:
  def invert[TA <: Timescale](observed: Vector[ObservedBehaviour])(
      using
      ReflexiveConfig,
      TimescaleTag[TA]
  ): OtherModel[TA]

  def categorise[TA <: Timescale](label: String, observed: Vector[ObservedBehaviour])(
      using
      ReflexiveConfig,
      TimescaleTag[TA]
  ): CategoryModel[TA]

// ─── Reflexive operations ─────────────────────────────────────────────────────
// SDF §7.8, §9.1

enum ReflexiveTrigger:
  case LargePredictionError, CommitmentCollapse, NormativeChallenge

/** Writing a REPRESENTATION is ordinary S3 inference and needs no trigger. */
def reviseRepresentation[O <: Owner, A, T <: Timescale](
    m: Model[O, A, T],
    standard: Posterior[A]
): Model[O, A, T] = ???

/** Writing S2 OPERATIVE state is gated; free rewriting would erode timescale separation.
  */
def reviseCommitment(s: S2State, revised: ModelBody[Self.type, ?, ?])(
    using ReflexiveTrigger
): S2State = ???
// There is deliberately no `reviseWeights`. S1 weights change only through
// the five channels of §5.5 (§9.1, channel C), never directly.
