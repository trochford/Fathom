// SDF revision 3, section 14.2 "The specification": listing extracted from SDF-rev3.pdf (pages 57-63).
// NOT build-verified (SDF section 14 says so). Extraction may have broken indentation at page
// breaks: compare against the PDF before compiling. This file seeds core/types; it is not core/types.

// ─── Timescales, and the ordering that licenses parameterisation ─────────

sealed trait Timescale
sealed trait Phylogenetic extends Timescale                     // S0
sealed trait Developmental extends Timescale                    // S1
sealed trait Commitment    extends Timescale                    // S2
sealed trait Learning      extends Timescale                    // S3
sealed trait Deployment    extends Timescale                    // S4

@implicitNotFound(
  "No evidence that ${A} changes more slowly than ${B}. A faster process may " +
  "not parameterise a slower one; it can only be evidence for it."
)
sealed trait Slower[A <: Timescale, B <: Timescale]

object Slower:
  private def ev[A <: Timescale, B <: Timescale]: Slower[A, B] = new Slower[A, B] {}
  given Slower[Phylogenetic, Developmental] = ev
  given Slower[Developmental, Commitment]    = ev
  given Slower[Commitment,    Learning]      = ev
  given Slower[Learning,      Deployment]    = ev
  // ... the remaining six ordered pairs; no instance runs the other way

// ─── Uncertainty: no estimated quantity is ever a point ──────────────────

/** Deliberately has no `point: A` member. §10 licenses probabilistic,
  * bounded and comparative claims about parameters — never exact ones. */
trait Posterior[A]:
  def credibleInterval(mass: Double): (A, A)
  def versus(other: Posterior[A]): Posterior[Comparison]
  def reliability: Reliability

// ─── Reward units: beta and value must share a scale ─────────────────────

sealed trait RewardUnit
sealed trait Utils extends RewardUnit
sealed trait Currency extends RewardUnit

object Units:
  opaque type Value[U <: RewardUnit]   = Double
  opaque type InvTemp[U <: RewardUnit] = Double

  /** The shared `U` is the whole point (§2.2). */
  def softmax[U <: RewardUnit](qs: Vector[Value[U]], beta: InvTemp[U]): Vector[Double]

  /** beta = k·a/s² compounds value sensitivity with caution. The absence of
    * any inverse constructor records that the reduction is lossy. */
  final case class Accumulator[U <: RewardUnit](
      sensitivity: Double, boundary: Double, diffusion: Double):
    def asInvTemp: InvTemp[U] = sensitivity * boundary / diffusion

// ─── Constraint: hard truncates, soft prices ─────────────────────────────

enum Constraint:
  case Hard(removes: Set[OptionId])        // truncation
  case Soft(price: ShadowPrice)            // pricing

object Feasible:
  opaque type Actual[A]    = Vector[A]
  opaque type Perceived[A] = Vector[A]

  /** The only route to an Actual set: screening must actually happen. */
  def screen[A](op: Operator[A])(e: Environment, s: PersonState): Actual[A]

  /** Belief about availability is a separate object with its own
    * constructor. There is no conversion in either direction. */

def believed[A](options: Vector[A]): Perceived[A]

/** The divergence is a first-class value, not measurement error (§6.2). */
final case class FeasibilityGap[A](
    actual: Feasible.Actual[A], perceived: Feasible.Perceived[A])

// ─── Motivation: weights exist only as hierarchical marginals ────────────

object Motives:
  opaque type MotiveWeights = Map[MotiveDomain, Double]

  /** Weights are identified only up to scale (§5.5), so a weight vector
    * cannot exist without a normalisation attached. */
  enum Normalization:
    case Anchor(dimension: MotiveDomain)
    case UnitNorm
    case FixedRewardVariance(v: Double)

  /** No public constructor: an individual weight vector is not a free
    * quantity, only the individual-level marginal of a fitted model (§8.1). */
  private[strata] def unsafeWeights(
      m: Map[MotiveDomain, Double])(using Normalization): MotiveWeights

  /** Levels are not identified; ratios are. There is no `level` accessor. */
  extension (w: MotiveWeights)
    def rateOfSubstitution(j: MotiveDomain, k: MotiveDomain): Double

/** Individual estimates are reachable only through a fit whose parameter
  * recovery passed — "recover before you interpret" (§8.3), as a type. */
final class HierarchicalFit[P](
    val population: Posterior[P],
    marginal: PersonId => Posterior[P],
    val recovery: RecoveryReport):
  def individual(id: PersonId): Either[RecoveryFailure, Posterior[P]] =
    if recovery.recovered then Right(marginal(id))
    else Left(RecoveryFailure(s"recovery failed at r=${recovery.maxParamCorr}"))

// ─── Reflexivity: a modelled object is not the object (§7) ───────────────

sealed trait Owner
case object Self extends Owner
/** Owner identity is carried at the value level, not the type level: the
  * type distinguishes self from other from category, the `id` distinguishes
  * one person from another. Singleton types per person would be unusable. */
final case class Other(id: PersonId) extends Owner
final case class Category(label: String) extends Owner

/** A representation is a POSTERIOR over A, never an A (§7.3), and it carries
  * the referent's timescale so that a jump in the posterior over a slow
  * quantity is attributed to prior error rather than to change (§7.7). */
opaque type Model[O <: Owner, A, T <: Timescale] = ModelBody[O, A, T]

/** Witness tying the type-level referent rate to a value. The constructor is
  * private and the only instances are the closed givens below, so
  * `TimescaleTag[Developmental](Learning)` cannot be built. A tag typed at T
  * necessarily carries T's own rate. */
sealed abstract class TimescaleTag[T <: Timescale](val rate: Timescale)

object TimescaleTag:
  given TimescaleTag[Phylogenetic] = new TimescaleTag[Phylogenetic](Phylo) {}
  given TimescaleTag[Developmental] = new TimescaleTag[Developmental](Devel) {}
  given TimescaleTag[Commitment]    = new TimescaleTag[Commitment](Commit) {}
  given TimescaleTag[Learning]      = new TimescaleTag[Learning](Learn) {}
  given TimescaleTag[Deployment]    = new TimescaleTag[Deployment](Deploy) {}

/** The three rates of §7.7 are all here: the update rate is S3 by
  * construction, `referent` carries the referent's rate, and this record
  * gives evidence ARRIVAL — which needs THREE quantities, not a count,

  * because severing and scarcity are different failures. */
final case class EvidenceRecord(
    potential: ExposureDenominator, // NOT observed — see below
    sampled: Int,            // occasions the agent actually created or took
    received: Int,           // occasions that actually yielded a signal
    elapsed: Duration):

  /** The actor's own selection: how much of the available opportunity the
    * agent's policy declined. This is the R3 quantity. */
  def samplingRatio: Double = sampled.toDouble / math.max(potential.value, 1)

  /** The channel's reliability, conditional on having tried. Not R3. */
  def yieldRatio: Double = received.toDouble / math.max(sampled, 1)

  /** R3 made REPRESENTABLE — and computable only once `potential` is
    * supplied, which it never is by observation. The canonical case is
    * `sampled == 0`: the agent believed the option unavailable, never
    * attempted it, and so generated no opportunity for correction. A severed
    * channel is not the same as an externally sparse one, which shows up as

    * a low yieldRatio with samplingRatio intact. */
  def severed(using cfg: ReflexiveConfig): Boolean =
    potential.value > 0 && samplingRatio < cfg.severanceThreshold

  def arrivalRate: Double = received.toDouble / math.max(elapsed.toSeconds, 1L)

/** "Occasions on which evidence COULD have been sought" is counterfactual —
  * how many jobs could this person reasonably have applied to, how many
  * unlike-minded people could they plausibly have met. It is never read off
  * data. It is a binding with declared provenance, and the R3 diagnostic is
  * only as good as it is. */
final case class ExposureDenominator(
    value: Int,
    provenance: Provenance,      // Stipulated or Estimated — never Measured
    basis: String)

/** Thresholds are bindings, not architecture. */
final case class ReflexiveConfig(severanceThreshold: Double, level0: Level0Policy)

enum Level0Policy:
  case UniformRandom, SalienceFollowing, NaiveBestResponse

final case class ModelBody[O <: Owner, A, T <: Timescale](
    owner: O,                     // Other(alex) and Other(bob) stay distinct
    belief: Posterior[A],
    referent: TimescaleTag[T],
    sampling: EvidenceRecord,
    provenance: Provenance,       // own inference, testimony, transmission
    knownBias: Option[String])

object Model:
  /** Takes evidence, never a truth value. There is no constructor that
    * accepts an A, and no accessor that returns one. */
  def from[O <: Owner, A, T <: Timescale](
      owner: O, prior: Posterior[A], evidence: Vector[Likelihood[A]])(
      using TimescaleTag[T]): Model[O, A, T]

  /** Common ground is a flag rather than an infinite belief tower (§7.6) —
    * but a BELIEVED one, since people are routinely wrong about what
    * everyone knows. It governs the ROBUSTNESS of a mistaken consensus, not
    * its existence: pluralistic ignorance needs only B_i(w_others) to differ
    * from actual endorsement (§9.2). What believed common ground adds is
    * resistance to a single public defection, which does not disturb it. */
  final case class BelievedCommonGround[A](
      content: A, credence: Double, establishedBy: String)

/** Mentalising inverts this same architecture on observed behaviour, so it
  * inherits the analyst's identification problem from worse data (§7.4).
  *

  * The model of another person is NOT one object with one timescale. Its
  * parts have different referents at different rates, so each carries its
  * own T — a single `Model[Other, EverythingAboutJ, Learning]` would violate
  * §7.7 by asserting one rate for referents that plainly differ.
  *
  * Keeping them separate is not tidiness. It is what lets the mentaliser
  * hold a CONFIDENT model of j's beliefs alongside a VAGUE model of j's
  * constraints — which is exactly the correspondence-bias asymmetry of §7.7.
  * Bundled under one posterior, that asymmetry cannot be expressed at all. */
/** Generic in the owner AND in what is being modelled about them, because an
  * individual and a category are not modelled with the same kind of object.

  *
  * A person has a motive vector. A CATEGORY does not — "people in occupation
  * X" has a distribution over motive vectors. So a stereotype is properly
  * `Model[Category, Distribution[MotiveWeights], T]`, which makes it a
  * SHRINKAGE PRIOR in the sense of §8.1: the agent categorising is doing
  * informally what the analyst does formally, placing an individual under a
  * population distribution. Over-reliance on the category model is
  * over-shrinkage, which gives stereotyping a mechanism rather than a label.
  *
  * Generic in TA too: another's actual feasibility has no universal rate. */
final case class AgentModel[O <: Owner, F[_], TA <: Timescale](
    weights:    Model[O, F[MotiveWeights], Developmental],
    beliefs:    Model[O, F[WorldModel], Learning],
    perceived: Model[O, F[Feasible.Perceived[OptionId]], Learning],
    actual:     Model[O, F[Feasible.Actual[OptionId]], TA], // weakly identified
    policy:     Model[O, F[Double], Deployment])

type Id[A] = A
/** A person model is over individual values… */
type OtherModel[TA <: Timescale]    = AgentModel[Other, Id, TA]
/** …a category model is over distributions of them — hyperparameters, not a
  * representative member. Person → Posterior[w_j]; category → Posterior[μ, Σ]. */
type CategoryModel[TA <: Timescale] = AgentModel[Category, Distribution, TA]

/** A caution the type cannot carry. `Feasible.Actual` is DERIVED from the
  * constraint inventory of §6.1, whose members have heterogeneous rates —
  * eligibility over years, vacancies over days, health variably, geography
  * immediately. A single TA is therefore an approximation; the faithful
  * design types each constraint with its own rate and derives the set. */

trait Mentalise:
  def invert[TA <: Timescale](observed: Vector[ObservedBehaviour])(
      using ReflexiveConfig, TimescaleTag[TA]): OtherModel[TA]

  /** Categorising returns hyperparameters, not a representative member. */
  def categorise[TA <: Timescale](label: String, observed: Vector[ObservedBehaviour])(
      using ReflexiveConfig, TimescaleTag[TA]): CategoryModel[TA]

/** Reflexive operations are episodic, and may not rewrite slow state directly:
  * an operator that rewrote `w` on demand would destroy the timescale
  * separation the whole stack rests on (§7.8). */
enum ReflexiveTrigger:
  case LargePredictionError, CommitmentCollapse, NormativeChallenge

/** Writing a REPRESENTATION is ordinary S3 inference and needs no trigger,
  * whatever the referent's rate (§7.8). Comparing an inherited binding
  * against an external standard is this operation, not a gated one. */
def reviseRepresentation[O <: Owner, A, T <: Timescale](
    m: Model[O, A, T], standard: Posterior[A]): Model[O, A, T]

/** Writing S2 OPERATIVE state is gated, because commitments are slow enough
  * that free rewriting would erode the timescale separation. */
def reviseCommitment(s: S2State, revised: Model[Self.type, ?, ?])(
    using ReflexiveTrigger): S2State

/** There is deliberately no `reviseWeights`. S1 weights change only through
  * the five channels of §5.5; reflexivity reaches them via S2 and behaviour

  * (§9.1, channel C) or not at all. */

// ─── Epistemic warrants: claims cannot be upgraded ───────────────────────

sealed trait Warrant
sealed trait Exact extends Warrant
sealed trait Exclusion extends Warrant
sealed trait Invariant extends Warrant
// ... one per category in §10.1; none is a subtype of another

final case class Claim[W <: Warrant, +A](content: A, basis: String)

/** Reweighting the measure is recoverable; restricting the support is not
  * (§10.2). Exclusion therefore demands an explicitly summoned capability. */
sealed trait IrreversibleStep

object Inference:
  def reweight[A](p: Posterior[A], l: Likelihood[A]): Posterior[A]
  def exclude[A](p: Posterior[A], impossible: A => Boolean)(
      using IrreversibleStep): Posterior[A]

// ─── The strata, and the dependencies between them ───────────────────────

final case class S0State(domains: Set[MotiveDomain])

final case class S1State(
    weights: Posterior[MotiveWeights],
    discount: Posterior[Discount],
    priorPrecision: Posterior[Precision])

final case class S2State(
    goals: Set[Goal],
    identities: Map[Identity, Investment],
    attainability: Map[Goal, Posterior[Probability]])

/** Representations live at S3 (§7.7), so they are part of S3's state rather
  * than a parallel collection of types. */
final case class ReflexiveState(
    selfModels: Map[String, ModelBody[Self.type, ?, ?]],
    otherModels: Map[PersonId, OtherModel[?]],
    categoryModels: Map[String, CategoryModel[?]],
    commonGround: Vector[Model.BelievedCommonGround[?]],
    confidence: Map[OptionId, Posterior[Double]],   // second-order accuracy
    depth: 0 | 1 | 2)                               // stipulated, not fitted

final case class S3State[U <: RewardUnit](
    values: Map[OptionId, Posterior[Value[U]]],
    beliefs: Posterior[WorldModel],
    uncertainty: Map[OptionId, Precision],
    reflexive: ReflexiveState)

final case class S4State[U <: RewardUnit](
    accumulated: Double, fixation: Option[OptionId], boundary: Double)

/** The `using` clauses are the dependency declaration: each transition can
  * name only state belonging to strata above it. */
final case class ObservedBehaviour(who: PersonId, choice: Choice, context: Environment)

object Transitions:
  def stepS1(s: S1State, e: CohortEvidence)(using S0State): S1State

  def stepS2(s: S2State, e: Vector[AttemptResult])(
      using S1State, FeasibilityGap[OptionId]): S2State

  /** Ordinary S3 updating also consumes evidence about minds — observed
    * behaviour of others, testimony, introspective signal. This is
    * monitoring and attribution, which target fast state and are therefore
    * ungated (§7.8). Revalidation is NOT here: it targets slow state, stays

  * behind its trigger, and appears as `revalidate` below. */
def stepS3[U <: RewardUnit](
    s: S3State[U], o: Outcome[U], social: Vector[ObservedBehaviour])(
    using S1State, S2State, ReflexiveConfig): S3State[U]

def stepS4[U <: RewardUnit](s: S4State[U], p: Percept)(
    using S3State[U], AttentionPolicy, TimeCost): S4State[U]

/** Valuation accepts only a screened set, and the *perceived* one, since
  * behaviour follows belief about availability (§6.5). */
object Valuation:
  def value[A, U <: RewardUnit](options: Feasible.Perceived[A])(
      using MotiveWeights, ShadowPrices, Attributes[A, U]): Vector[Value[U]]

// ─── Upward flow: fast observations are evidence for slow state ──────────

object EvidenceFor:
  /** Construction requires the Slower witness with the slow scale first, so
    * evidence can only be claimed to flow upward. */
  def apply[Slow <: Timescale, Fast <: Timescale, Obs, St](
      f: Obs => Likelihood[St])(
      using Slower[Slow, Fast]): EvidenceFor[Slow, Fast, Obs, St]

// ─── Social closure ──────────────────────────────────────────────────────

final case class Lagged[T <: Timescale, A](value: A, years: Double)

object Aggregate:
  def apply(behaviour: Vector[Choice], e: Environment): Environment
  /** Calibration reaches S1 only through a lag at developmental scale. */
  def calibrate(e: Environment): Lagged[Developmental, S1State => S1State]
