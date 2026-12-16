package fathom.engine.collective

import fathom.types.*
import fathom.manifest.*

// ─── Collective engine functions (C0, Cheap tier) ────────────────────────────
// staff_floor, staff_ceiling, typeMechanism, sweep

// ─── N_min: staff floor (staffing accounting formula) ────────────────────────
// N_min = min over age mixes m and ratio rules r:
//           Σ_b ( Δ slots_b(m) / r_b )
// S1 (acceptance scenario): result must have conditions listing M, r, K, H, w_p.

def staffFloor(
    slots: SlotDelta,
    ratioRules: RatioRules,
    ageMix: AgeMix): StaffNeeded =
  val bandContributions = slots.slotsByAgeBand.map { (band, slotCount) =>
    val ratio    = ratioRules.ratioByAgeBand.getOrElse(band, 1.0)
    val mixWeight = ageMix.weights.getOrElse(band, 1.0)
    math.ceil(slotCount.toDouble * mixWeight / ratio).toInt
  }
  val total = bandContributions.sum
  StaffNeeded(
    value = total,
    conditions = Vector(
      s"age mix: ${ageMix.weights.mkString(", ")}",
      s"ratio rules: ${ratioRules.source} effective ${ratioRules.effectiveDate}",
      s"slots requested: ${slots.slotsByAgeBand.values.sum}"
    )
  )

// ─── S_max: staff ceiling (capacity accounting formula) ──────────────────────
// S_max = Σ_k max over historical years H: g_k(year, wage_p)

def staffCeiling(
    workerPools: Map[String, WorkerPool],
    historicalYears: Set[Int],
    wageProposal: WageProposal): StaffAvailable =
  val maxByPool = workerPools.values.map { pool =>
    val historicalMax = pool.headcountByYear
      .filter { (year, _) => historicalYears.contains(year) }
      .values
      .maxOption
      .getOrElse(0)
    historicalMax
  }
  val total = maxByPool.sum
  StaffAvailable(
    value = total,
    conditions = Vector(
      s"sectors: ${workerPools.keys.mkString(", ")}",
      s"historical years: ${historicalYears.toSeq.sorted.mkString(", ")}",
      s"proposed wage: ${wageProposal.proposedWage} ${wageProposal.currency}"
    )
  )

// ─── Exclusion rule (FR-E-3) ──────────────────────────────────────────────────
// Issue an AccountingExcluded claim when S_max < N_min.

def excludeIfStaffingGap(
    floor: StaffNeeded,
    ceiling: StaffAvailable): Option[StaffingExclusion] =
  if ceiling.value < floor.value then
    Some(StaffingExclusion(
      floor = floor,
      ceiling = ceiling,
      conditions = floor.conditions ++ ceiling.conditions,
      warrantState = AccountingExcluded
    ))
  else
    None

// ─── Mechanism typing (CBS §18) ───────────────────────────────────────────────

def typeMechanism(constraint: ConstraintRecord): MechanismType =
  constraint.mechanism

// ─── Sweep (plans × accounts × scenarios × definitions) ──────────────────────
// Full sweep is implemented in core/sweep; this module provides the
// accounting and capacity primitives that the sweep calls.
