package fathom.engine.collective

import fathom.types.*
import fathom.manifest.*

// ─── Collective engine functions (C0, Cheap tier) ────────────────────────────
// staff_floor, staff_ceiling, typeMechanism, sweep

// ─── N_min: staff floor (staffing accounting formula) ────────────────────────
// N_min = min over feasible age mixes M and ratio rules r:
//           Σ_b ( Δ slots_b(m) / r_b )
// D-3: minimising over feasible mixes gives the most favourable (lowest) floor.
// S1: result must have conditions listing M, r, K, H, w_p.

def staffFloor(
    slots: SlotDelta,
    ratioRules: RatioRules,
    ageMixes: Vector[AgeMix]
): StaffNeeded =
  def floorForMix(ageMix: AgeMix): Int =
    slots.slotsByAgeBand.map { (band, slotCount) =>
      val ratio     = ratioRules.ratioByAgeBand.getOrElse(band, 1.0)
      val mixWeight = ageMix.weights.getOrElse(band, 1.0)
      math.ceil(slotCount.toDouble * mixWeight / ratio).toInt
    }.sum
  val candidates = if ageMixes.isEmpty then Vector(AgeMix(Map.empty)) else ageMixes
  val minFloor   = candidates.map(floorForMix).min
  val bestMix    = candidates.minBy(floorForMix)
  StaffNeeded(
    value = minFloor,
    conditions = Vector(
      "today's mix of ages (shares of licensed places)",
      s"staff-to-child ratio rules in force since ${ratioRules.effectiveDate.getYear}",
      f"${slots.slotsByAgeBand.values.sum}%,d more staffed places"
    )
  )

// ─── N_min: minimum over all single-age mixes (D-3, decision Tim Rochford 2026-12-30) ──────
// leanestStaffFloor = min over age bands b of ceil(total / r_b)
// This gives the floor for exclusion. The minimum is always at a single-band mix,
// so it suffices to test each band independently with all slots in that band.

def leanestStaffFloor(
    totalPlaces: Int,
    ratioRules: RatioRules
): StaffNeeded =
  if ratioRules.ratioByAgeBand.isEmpty then
    throw new IllegalArgumentException("leanestStaffFloor: ratioRules has no age bands")
  val minValue = ratioRules.ratioByAgeBand.values.map { ratio =>
    math.ceil(totalPlaces.toDouble / ratio).toInt
  }.min
  StaffNeeded(
    value = minValue,
    conditions = Vector(
      "any mix of ages, school-age included",
      s"center staff-to-child ratio rules in force since ${ratioRules.effectiveDate.getYear}",
      f"$totalPlaces%,d more staffed places"
    )
  )

// ─── S_max: staff ceiling (capacity accounting formula) ──────────────────────
// S_max = Σ_k max_t g_k(t, w_p)
// D-3: g_k(t, w_p) = net growth (headcount(t+h) − headcount(t)) in years where
//   the actual wage was at or below the proposed wage.  Years with wageByYear
//   absent are treated as eligible (conservative).
// D-3: raising the proposed wage can only add eligible years, never remove them,
//   so S_max is non-decreasing in the proposed wage.

def staffCeiling(
    workerPools: Map[String, WorkerPool],
    historicalYears: Set[Int],
    wageProposal: WageProposal,
    horizon: Int
): StaffAvailable =
  val maxGrowthByPool = workerPools.values.map { pool =>
    val eligibleYears = historicalYears.filter { yr =>
      pool.wageByYear.get(yr).forall(_ <= wageProposal.proposedWage)
    }
    val growths = eligibleYears.flatMap { startYr =>
      val endYr = startYr + horizon
      if !historicalYears.contains(endYr) then None
      else if !pool.wageByYear.get(endYr).forall(_ <= wageProposal.proposedWage) then None
      else
        val startCount = pool.headcountByYear.getOrElse(startYr, 0)
        val endCount   = pool.headcountByYear.getOrElse(endYr, 0)
        Some(math.max(0, endCount - startCount))
    }
    growths.maxOption.getOrElse(0)
  }
  val SECTOR_ORDER = Vector("CCARE", "ELDER", "DISABILITY", "K12")
  val SECTOR_PLAIN = Map(
    "CCARE"      -> "child care",
    "ELDER"      -> "elder care",
    "DISABILITY" -> "disability care",
    "K12"        -> "public pre-K and school"
  )
  val sectorDesc =
    if workerPools.size <= 1 then "child care workers only"
    else {
      val names =
        SECTOR_ORDER.filter(workerPools.contains).map(SECTOR_PLAIN.getOrElse(_, "workers"))
      names.length match
        case 0 => "workers"
        case 1 => names.head + " workers"
        case 2 => names.mkString(" and ") + " workers"
        case _ => names.init.mkString(", ") + " and " + names.last + " workers"
    }
  StaffAvailable(
    value = maxGrowthByPool.sum,
    conditions = Vector(
      sectorDesc,
      if historicalYears.nonEmpty then
        s"best growth in any $horizon years, ${historicalYears.min}–${historicalYears.max}"
      else s"best growth in any $horizon years",
      f"pay of $$${wageProposal.proposedWage}%.2f an hour"
    )
  )

// ─── Exclusion rule (FR-E-3) ──────────────────────────────────────────────────
// Issue a CapacityBounded claim when S_max < N_min.
// D-2, E-3: comparing floor and ceiling assumes the historical range transfers,
// so the warrant is CapacityBounded (not AccountingExcluded, which is reserved
// for arithmetic identities alone).

def excludeIfStaffingGap(
    floor: StaffNeeded,
    ceiling: StaffAvailable
): Option[StaffingExclusion] =
  if ceiling.value < floor.value then
    Some(StaffingExclusion(
      floor = floor,
      ceiling = ceiling,
      conditions = floor.conditions ++ ceiling.conditions,
      warrantState = CapacityBounded
    ))
  else
    None

// ─── Mechanism typing (CBS §18) ───────────────────────────────────────────────

def typeMechanism(constraint: ConstraintRecord): MechanismType =
  constraint.mechanism

// ─── Sweep (plans × accounts × scenarios × definitions) ──────────────────────
// Full sweep is implemented in core/sweep; this module provides the
// accounting and capacity primitives that the sweep calls.
