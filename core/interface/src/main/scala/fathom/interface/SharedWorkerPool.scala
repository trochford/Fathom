package fathom.interface

import fathom.types.*
import fathom.engine.collective.*

// ─── Cross-engine interface — shared worker pool (FR-F, CBS §12.1) ────────────
// The care-worker pool is the one resource that crosses the collective and
// individual engines. It is a *measured primitive* owned by the collective
// engine; the individual engine reads it as a declared variable.
// FR-F-1: care-worker pool declared across child, elder, disability, pre-K.

// ─── Domain types ─────────────────────────────────────────────────────────────

enum CareSubsector:
  case ChildCare, ElderCare, DisabilityCare, PreK

final case class SubsectorRecord(
    subsector: CareSubsector,
    headcountByYear: Map[Int, Int],      // historical year → worker count
    scope: String,
    provenance: Provenance)              // must be Measured or Stipulated

final case class SharedWorkerPool(
    sectors: Vector[SubsectorRecord],
    totalByYear: Map[Int, Int],          // derived: sum across sectors
    evidenceCutoff: java.time.LocalDate,
    sourceDatasetIds: Vector[String],    // SD-2, SD-6
    provenance: Provenance)

// A SharedPool warning (K-5) is raised when a plan's staffing demand touches
// workers counted in more than one sector of the shared pool.
final case class SharedPoolWarning(
    affectedSectors: Vector[CareSubsector],
    description: String,
    warrantState: WarrantState)          // CapacityBounded

// ─── Pool constructor (FR-F-1) ────────────────────────────────────────────────

def buildSharedPool(
    sectors: Vector[SubsectorRecord],
    evidenceCutoff: java.time.LocalDate): SharedWorkerPool =
  val allYears = sectors.flatMap(_.headcountByYear.keys).toSet
  val totalByYear = allYears.map { year =>
    year -> sectors.flatMap(_.headcountByYear.get(year)).sum
  }.toMap
  SharedWorkerPool(
    sectors         = sectors,
    totalByYear     = totalByYear,
    evidenceCutoff  = evidenceCutoff,
    sourceDatasetIds = Vector("SD-2", "SD-6"),
    provenance      = weakestProvenance(sectors.map(_.provenance)))

// Return the provenance class with the weakest epistemic weight.
// Order: Stipulated > Assumed > Estimated > Elicited > Measured > Imported
private def weakestProvenance(ps: Vector[Provenance]): Provenance =
  def rank(p: Provenance): Int = p match
    case Provenance.Imported   => 0
    case Provenance.Measured   => 1
    case Provenance.Elicited   => 2
    case Provenance.Estimated  => 3
    case Provenance.Assumed    => 4
    case Provenance.Stipulated => 5
  ps.minByOption(rank).getOrElse(Provenance.Assumed)

// ─── Shared pool flag (K-5, F-2) ─────────────────────────────────────────────

final case class PlanWorkerDemand(
    planId: String,
    demandBySubsector: Map[CareSubsector, Int])

def sharedPoolFlag(
    demand: PlanWorkerDemand,
    pool: SharedWorkerPool): Option[SharedPoolWarning] =
  val touched = demand.demandBySubsector
    .filter { (_, count) => count > 0 }
    .keys
    .toVector
  if touched.size > 1 then
    Some(SharedPoolWarning(
      affectedSectors = touched,
      description =
        s"Plan ${demand.planId} draws workers from ${touched.mkString(", ")}; " +
        "shared-pool capacity may be over-counted.",
      warrantState = CapacityBounded))
  else None
