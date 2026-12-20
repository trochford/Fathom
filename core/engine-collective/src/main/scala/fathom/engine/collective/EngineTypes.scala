package fathom.engine.collective

import fathom.types.*
import fathom.manifest.*

// ─── Collective engine domain types ──────────────────────────────────────────
// CBS engine — Cheap tier (accounting identities, capacity bounds, mechanism typing)
// Demonstrator scope: accounting + capacity; veto map deferred.

// ─── Mechanism types (CBS §18) ────────────────────────────────────────────────
// Eight typed mechanisms; each determines the claim ceiling.

enum MechanismType:
  case AccountingIdentity      // math alone; strongest claim: accounting-excluded
  case EmpiricalCapacity       // operational constraint measured in records
  case TechnicalSystem         // system design imposes ceiling; strongest: capacity-bounded
  case ExternalEnforcement     // external authority enforces; strongest: mechanism-excluded
  case InternalGovernance      // internal policy; strongest: mechanism-excluded
  case ProfessionalNorm        // norm-driven; strongest: directional
  case DistributedStrategicEnf // distributed strategic enforcement
  case Convention              // convention; weakest; strongest: directional

// Map mechanism type to the strongest WarrantState it supports.
def claimCeiling(m: MechanismType): WarrantState =
  m match
    case MechanismType.AccountingIdentity      => AccountingExcluded
    case MechanismType.EmpiricalCapacity       => CapacityBounded
    case MechanismType.TechnicalSystem         => CapacityBounded
    case MechanismType.ExternalEnforcement     => MechanismExcluded
    case MechanismType.InternalGovernance      => MechanismExcluded
    case MechanismType.ProfessionalNorm        => Directional
    case MechanismType.DistributedStrategicEnf => Bounds
    case MechanismType.Convention              => Directional

// ─── Constraint record (FR-D-1, D-2) ─────────────────────────────────────────

final case class ConstraintRecord(
    constraintId: String,
    actor: String,
    boundQuantity: String,
    mechanism: MechanismType,
    historicalRange: (Double, Double),  // (min, max) over recorded years
    transferAssumption: Option[String], // what must hold for this constraint to transfer
    relaxationOptions: Vector[RelaxationOption],
    scope: String,
    provenance: Provenance,
    ratifiedBy: String,
    ratifiedAt: java.time.LocalDate
)

final case class RelaxationOption(
    description: String,
    estimatedCost: Option[Double], // in units; None = not yet costed
    provenance: Provenance
)

// ─── Staffing formula inputs (demonstrator Cheap tier) ───────────────────────
// N_min = min over age mixes m and ratio rules r: Σ_b (Δ slots_b(m) / r_b)
// S_max = Σ_k max over historical years H: g_k(year, wage_p)

final case class SlotDelta(
    slotsByAgeBand: Map[String, Int], // age band label → additional slots
    description: String
)

final case class RatioRules(
    ratioByAgeBand: Map[String, Double], // age band → staff per child
    source: String,
    effectiveDate: java.time.LocalDate
)

final case class AgeMix(weights: Map[String, Double]) // sum ≈ 1.0

final case class WorkerPool(
    sector: String,
    headcountByYear: Map[Int, Int], // historical year → worker count
    scope: String,
    wageByYear: Map[Int, Double] = Map.empty
) // actual wage by year; empty = all years eligible

final case class WageProposal(
    proposedWage: Double,
    currency: String,
    provenance: Provenance
)

// ─── Staffing exclusion result ────────────────────────────────────────────────

final case class StaffNeeded(value: Int, conditions: Vector[String])
final case class StaffAvailable(value: Int, conditions: Vector[String])

final case class StaffingExclusion(
    floor: StaffNeeded,
    ceiling: StaffAvailable,
    conditions: Vector[String], // "holds only if" statements
    warrantState: WarrantState
) // AccountingExcluded or CapacityBounded

// ─── Scope type (adopted from CBS Amendment A1) ──────────────────────────────

final case class BindingScope(
    geographicScope: String, // e.g. "state", "county", "federal"
    jurisdictionClass: String,
    coverageNote: String
)
