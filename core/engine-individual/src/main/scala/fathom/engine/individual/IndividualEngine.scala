package fathom.engine.individual

import fathom.types.*
import fathom.manifest.*

// ─── Individual engine — Strong tier (SDF constraint channel) ─────────────────
// Eligibility belief, schedule fit, location; worker entry and exit as bounded
// rates; choice-set deltas; unidentified weights swept, never estimated.

// ─── Domain types ─────────────────────────────────────────────────────────────

final case class FamilyRecord(
    familyId: PersonId,
    incomeLevel: Double,
    childAges: Vector[Int],
    workSchedule: WorkSchedule,
    location: GeoLocation,
    provenance: Provenance)

final case class WorkSchedule(
    hoursPerWeek: Double,
    earlyStart: Boolean,
    lateEnd: Boolean,
    weekendWork: Boolean)

final case class GeoLocation(
    countyFips: String,
    travelTimeMinutes: Int,
    provenance: Provenance)  // measured or stipulated

final case class EligibilityRules(
    incomeThreshold: Double,
    maxChildAge: Int,
    residencyRequired: Boolean,
    effectiveDate: java.time.LocalDate,
    source: String)

final case class ArrangementRecord(
    arrangementId: String,
    providerType: String,
    hoursOffered: WorkSchedule,
    location: GeoLocation,
    provenance: Provenance)

final case class ProviderInventory(
    providers: Vector[ArrangementRecord],
    coverageScope: String)

final case class WorkforceRecord(
    workerId: PersonId,
    sector: String,
    entryYear: Option[Int],
    exitYear: Option[Int],
    provenance: Provenance)

final case class Rates(
    entryRatePerYear: Double,
    exitRatePerYear: Double,
    historicalYears: Set[Int],
    conditions: Vector[String])

// ─── Choice-set constraints (FR-D-5) ─────────────────────────────────────────

def eligibilityConstraint(
    family: FamilyRecord,
    rules: EligibilityRules): Constraint =
  val eligible =
    family.incomeLevel <= rules.incomeThreshold &&
    family.childAges.forall(_ <= rules.maxChildAge)
  if eligible then
    Constraint.Soft(ShadowPrice(0.0))  // no cost barrier
  else
    Constraint.Hard(Set())             // removed from option set entirely

def scheduleFitConstraint(
    arrangement: ArrangementRecord,
    schedule: WorkSchedule): Constraint =
  val fits =
    arrangement.hoursOffered.hoursPerWeek >= schedule.hoursPerWeek &&
    (!schedule.earlyStart || arrangement.hoursOffered.earlyStart) &&
    (!schedule.lateEnd    || arrangement.hoursOffered.lateEnd) &&
    (!schedule.weekendWork || arrangement.hoursOffered.weekendWork)
  if fits then Constraint.Soft(ShadowPrice(0.0))
  else Constraint.Hard(Set())

def locationConstraint(
    family: FamilyRecord,
    inventory: ProviderInventory): Constraint =
  val reachable = inventory.providers.exists { p =>
    p.location.travelTimeMinutes <= family.location.travelTimeMinutes
  }
  if reachable then Constraint.Soft(ShadowPrice(0.0))
  else Constraint.Hard(Set())

// ─── Worker entry and exit rates ──────────────────────────────────────────────

def entryExitRates(
    workers: Vector[WorkforceRecord],
    historicalYears: Set[Int]): Rates =
  val enterers = workers.count(w => w.entryYear.exists(historicalYears.contains))
  val exiters  = workers.count(w => w.exitYear.exists(historicalYears.contains))
  val n        = workers.size.max(1)
  Rates(
    entryRatePerYear = enterers.toDouble / historicalYears.size.max(1) / n,
    exitRatePerYear  = exiters.toDouble  / historicalYears.size.max(1) / n,
    historicalYears  = historicalYears,
    conditions       = Vector(s"n=${n}", s"years=${historicalYears.toSeq.sorted.mkString(",")}")
  )
