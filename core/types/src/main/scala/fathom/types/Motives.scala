package fathom.types

// ─── Motivation: weights exist only as hierarchical marginals ─────────────────
// SDF §14.2, §5.5, §8.1, §8.3

object Motives:
  opaque type MotiveWeights = Map[MotiveDomain, Double]

  /** Weights are identified only up to scale (§5.5), so a weight vector cannot exist without a
    * normalisation attached.
    */
  enum Normalization:
    case Anchor(dimension: MotiveDomain)
    case UnitNorm
    case FixedRewardVariance(v: Double)

  /** No public constructor: an individual weight vector is not a free quantity, only the
    * individual-level marginal of a fitted model (§8.1).
    */
  private[types] def unsafeWeights(
      m: Map[MotiveDomain, Double]
  )(using Normalization): MotiveWeights = m

  /** Levels are not identified; ratios are. There is no `level` accessor. */
  extension (w: MotiveWeights)
    def rateOfSubstitution(j: MotiveDomain, k: MotiveDomain): Double =
      w.getOrElse(j, 0.0) / math.max(w.getOrElse(k, 0.0), Double.MinPositiveValue)

/** Individual estimates are reachable only through a fit whose parameter recovery passed — "recover
  * before you interpret" (§8.3), as a type.
  */
final class HierarchicalFit[P](
    val population: Posterior[P],
    marginal: PersonId => Posterior[P],
    val recovery: RecoveryReport
):
  def individual(id: PersonId): Either[RecoveryFailure, Posterior[P]] =
    if recovery.recovered then Right(marginal(id))
    else Left(RecoveryFailure(s"recovery failed at r=${recovery.maxParamCorr}"))
