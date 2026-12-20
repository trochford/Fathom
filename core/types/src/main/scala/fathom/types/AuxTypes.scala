package fathom.types

// ─── Identifiers ─────────────────────────────────────────────────────────────

opaque type OptionId     = String
opaque type PersonId     = String
opaque type MotiveDomain = String

object OptionId:
  def apply(s: String): OptionId             = s
  extension (id: OptionId) def value: String = id

object PersonId:
  def apply(s: String): PersonId             = s
  extension (id: PersonId) def value: String = id

object MotiveDomain:
  def apply(s: String): MotiveDomain            = s
  extension (d: MotiveDomain) def value: String = d

// ─── Measurement scalars ──────────────────────────────────────────────────────

opaque type Reliability = Double // ∈ [0, 1]
opaque type Discount    = Double // ∈ (0, 1]
opaque type Precision   = Double // > 0, inverse variance
opaque type Probability = Double // ∈ [0, 1]
opaque type Investment  = Double // ≥ 0
opaque type ShadowPrice = Double

object Reliability:
  def apply(d: Double): Reliability = d
object Discount:
  def apply(d: Double): Discount = d
object Precision:
  def apply(d: Double): Precision = d
object Probability:
  def apply(d: Double): Probability = d
object Investment:
  def apply(d: Double): Investment = d
object ShadowPrice:
  def apply(d: Double): ShadowPrice = d

// ─── Domain records ───────────────────────────────────────────────────────────

final case class Goal(id: String, description: String)
final case class Identity(label: String)
final case class Choice(option: OptionId)
final case class Percept(signal: Double, source: String)

// ─── World and environment ────────────────────────────────────────────────────

sealed abstract class WorldModel
sealed abstract class Environment
sealed abstract class PersonState

// An operator is an institutional or biological mechanism that creates
// or removes options from the feasibility set (§6.1).
type Operator[A] = (Environment, PersonState) => Set[A]

// ─── Likelihood and evidence ──────────────────────────────────────────────────

// Likelihood[A]: the evidence that a parameter A takes a particular value.
// Abstract — concrete implementations live in estimation modules.
sealed abstract class Likelihood[+A]

opaque type CohortEvidence = Vector[Likelihood[Motives.MotiveWeights]]
object CohortEvidence:
  def apply(v: Vector[Likelihood[Motives.MotiveWeights]]): CohortEvidence = v

enum AttemptResult:
  case Succeeded(goal: Goal)
  case Failed(goal: Goal, reason: String)

// ─── Recovery report (§8.3: "recover before you interpret") ──────────────────

final case class RecoveryReport(
    recovered: Boolean,
    maxParamCorr: Double,
    diagnostic: String
)

final case class RecoveryFailure(message: String)

// ─── Comparison (returned by Posterior.versus) ────────────────────────────────

enum Comparison:
  case LessThan, Equal, GreaterThan

// ─── Attention and time ───────────────────────────────────────────────────────

sealed abstract class AttentionPolicy
type TimeCost = Double

// ─── Shadow prices and attributes ────────────────────────────────────────────

final case class ShadowPrices(prices: Map[String, Double])

// Attributes typeclass: maps a domain object A to its value in reward unit U.
trait Attributes[A, U <: RewardUnit]:
  def attribute(a: A): Units.Value[U]

// ─── Evidence-flow witness ───────────────────────────────────────────────────

// EvidenceFor licenses the upward flow of evidence from fast to slow timescales.
// Private constructor: only buildable via EvidenceFor.apply, which requires
// a Slower[Slow, Fast] witness (§14 EvidenceFor block).
final class EvidenceFor[Slow <: Timescale, Fast <: Timescale, Obs, St] private[types] (
    val f: Obs => Likelihood[St]
)

object EvidenceFor:
  def apply[Slow <: Timescale, Fast <: Timescale, Obs, St](
      f: Obs => Likelihood[St]
  )(
      using Slower[Slow, Fast]
  ): EvidenceFor[Slow, Fast, Obs, St] =
    new EvidenceFor(f)

// ─── Distribution over A (used for category models) ──────────────────────────

// Distribution[A] is the type parameter for category-level AgentModels.
// Concrete implementations live in estimation modules.
trait Distribution[A]:
  def quantile(p: Double): A

// ─── Outcome ──────────────────────────────────────────────────────────────────

final case class Outcome[U <: RewardUnit](
    option: OptionId,
    reward: Units.Value[U],
    nextEnv: Environment
)
