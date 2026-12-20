package fathom.types

// ─── Reward units: beta and value must share a scale ─────────────────────────
// SDF §14.2, §2.2

sealed trait RewardUnit
sealed trait Utils    extends RewardUnit
sealed trait Currency extends RewardUnit

object Units:
  opaque type Value[U <: RewardUnit]   = Double
  opaque type InvTemp[U <: RewardUnit] = Double

  /** The shared `U` is the whole point (§2.2). */
  def softmax[U <: RewardUnit](qs: Vector[Value[U]], beta: InvTemp[U]): Vector[Double] =
    val shifted = qs.map(_ - qs.max)
    val exps    = shifted.map(q => math.exp(q * beta))
    val total   = exps.sum
    exps.map(_ / total)

  /** beta = k·a/s² compounds value sensitivity with caution. The absence of any inverse constructor
    * records that the reduction is lossy.
    */
  final case class Accumulator[U <: RewardUnit](
      sensitivity: Double,
      boundary: Double,
      diffusion: Double
  ):
    def asInvTemp: InvTemp[U] = sensitivity * boundary / diffusion
