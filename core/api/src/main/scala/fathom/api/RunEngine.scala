package fathom.api

import fathom.types.*
import fathom.manifest.{loadManifest, BindingManifest}
import fathom.engine.collective.*
import fathom.sweep.{
  Plan,
  Account,
  Scenario,
  MeasurementDefinition,
  WeightPoint,
  ObjectiveWeighting,
  SweepCell,
  CellResult,
  SweepResult
}
import fathom.sweep.assignVerdict
import fathom.warnings.{SharedPool, TriggerCard, FathomWarning}
import fathom.ledger.{
  Ledger,
  LedgerEntryId,
  EntryType,
  ClaimPayload,
  EmptyPayload,
  ClaimRecord,
  ClaimDependencies,
  EventSubscription,
  EventType,
  DependsOnMeasurement,
  DependsOnRule,
  newEntry
}
import java.time.{Instant, LocalDate}

// ─── Demo run entry point (Phase 1, C8→C9, C16) ──────────────────────────────
// Loads the manifest, computes floor and ceiling from the practice delivery,
// runs the sweep, writes claims to the ledger, and returns a RunResult.
//
// Inputs are pre-computed from delivery-01 (SYN_SEC_LABOR_QTR.txt NAICS 624410
// annual averages + SYN_OCC_WAGE_YR.txt SOC 39-9011 median hourly).  These are
// source-data values, not the figures that appear on screen (which are computed).

object RunEngine:

  // ── Pre-computed inputs from delivery-01 ─────────────────────────────────

  // SYN_SEC_LABOR_QTR.txt: NAICS 624410 (child day care), SYN area, annual average EMPL_AVG
  private val CCARE_HEADCOUNT: Map[Int, Int] =
    Map(2020 -> 420, 2021 -> 426, 2022 -> 432, 2023 -> 436, 2024 -> 443)

  // SYN_OCC_WAGE_YR.txt: SOC 39-9011 (child care workers), SYN area, MED_HRLY
  private val CCARE_WAGES: Map[Int, Double] =
    Map(2020 -> 13.75, 2021 -> 14.09, 2022 -> 14.44, 2023 -> 14.78, 2024 -> 15.13)

  private val HISTORICAL_YEARS: Set[Int] = Set(2020, 2021, 2022, 2023, 2024)
  val DATA_VERSION                       = "delivery-01"

  // SYN_LIC_CAPACITY.txt: 8,400 target apportioned by licensed capacity age distribution
  // (INF 2884/11015, TOD 2831/11015, PRE 2882/11015, SCH 2418/11015 × 8400)
  private val SLOT_DELTA = SlotDelta(
    slotsByAgeBand = Map("INF" -> 2199, "TOD" -> 2159, "PRE" -> 2198, "SCH" -> 1844),
    description =
      "8,400 net new slots apportioned by licensed capacity age distribution (SYN_LIC_CAPACITY.txt)"
  )

  // SYN_RULE_RATIO.txt: rule_id R000006 version 2
  private val RATIO_RULES = RatioRules(
    ratioByAgeBand = Map("INF" -> 4.0, "TOD" -> 7.0, "PRE" -> 10.0, "SCH" -> 15.0),
    source = "SYN_RULE_RATIO R000006 v2",
    effectiveDate = LocalDate.of(2018, 1, 1)
  )

  private val IDENTITY_MIX = AgeMix(Map("INF" -> 1.0, "TOD" -> 1.0, "PRE" -> 1.0, "SCH" -> 1.0))

  private def ccarePool: WorkerPool = WorkerPool(
    sector = "CCARE",
    headcountByYear = CCARE_HEADCOUNT,
    scope = "SYN state-wide NAICS 624410",
    wageByYear = CCARE_WAGES
  )

  // P-SUBSIDY: proposed wage = 2023 median hourly (no increase under subsidy-only plan)
  private val SUBSIDY_WAGE = WageProposal(
    proposedWage = 14.78,
    currency = "USD/hr",
    provenance = Provenance.Measured
  )

  val PLAN_SUBSIDY: Plan = Plan(
    planId = "P-SUBSIDY",
    description = "Subsidy expansion only",
    interventions = Vector("Expand CCAP eligibility"),
    horizon = 3
  )

  private val ACCOUNT_CAPACITY = Account(
    accountId = "A-CAPACITY",
    description = "Staff supply capacity bound: net new workers available over horizon",
    units = "net new staff",
    scope = "SYN state-wide",
    provenance = Provenance.Measured
  )

  private val SCENARIO_S2 = Scenario(
    scenarioId = "S2",
    description = "Subsidy-only plan baseline",
    assumptions = Vector(
      "Current wage trajectory unchanged",
      "Historical growth rate transfers to planning horizon"
    ),
    heldFixed = Vector("Federal funding rules", "MN Rules 9502 ratios")
  )

  private val DEFINITION_STAFFED = MeasurementDefinition(
    definitionId = "DEF-STAFFED",
    outcomeLabel = "staffed child-care slot",
    description = "Slot staffed to MN Rules 9502 ratios (primary definition)",
    choiceRationale = "Preferred over licensed count; reflects operational capacity (DC-08)",
    ratifiedBy = "PENDING",
    ratifiedAt = LocalDate.of(2026, 12, 15)
  )

  private val WEIGHTING_NEUTRAL = ObjectiveWeighting(
    party = "neutral",
    weights = Map.empty,
    source = "No objective weighting applied for capacity bound",
    provenance = Provenance.Stipulated
  )

  // ── Main entry points ─────────────────────────────────────────────────────

  /** Pure run (uses live clock for ledger timestamps). */
  def demoRun(manifestJson: String): Either[String, RunResult] =
    loadManifest(manifestJson).left.map(_.toString).map { manifest =>
      runWithManifest(manifest, Instant.now())
    }

  /** Version with a fixed clock for deterministic testing. */
  def demoRunAt(manifestJson: String, now: Instant): Either[String, RunResult] =
    loadManifest(manifestJson).left.map(_.toString).map { manifest =>
      runWithManifest(manifest, now)
    }

  /** Expose the worker pool map for S2 recheck tests. */
  def workerPools: Map[String, WorkerPool] = Map("CCARE" -> ccarePool)

  private def runWithManifest(manifest: BindingManifest, now: Instant): RunResult =
    // ── 1. Compute floor and ceiling ─────────────────────────────────────
    val floor   = staffFloor(SLOT_DELTA, RATIO_RULES, Vector(IDENTITY_MIX))
    val ceiling = staffCeiling(workerPools, HISTORICAL_YEARS, SUBSIDY_WAGE, 3)

    // ── 2. Build a single sweep cell for S2 ──────────────────────────────
    // Sentinel weight (no unidentified weight to sweep in Phase 1)
    val wp = WeightPoint("capacity-constraint", 1.0)

    val cellResult = CellResult(
      value = ceiling.value.toDouble,
      target = floor.value.toDouble,
      upperBound = ceiling.value.toDouble,
      openLimits = Vector.empty,
      warrantState = CapacityBounded,
      conditions = floor.conditions ++ ceiling.conditions
    )
    val cell = SweepCell(
      plan = PLAN_SUBSIDY,
      account = ACCOUNT_CAPACITY,
      scenario = SCENARIO_S2,
      definition = DEFINITION_STAFFED,
      weightPoint = wp,
      weighting = WEIGHTING_NEUTRAL,
      result = cellResult
    )

    val verdict = assignVerdict(Vector(cell))
    val sweepResult = SweepResult(
      cells = Vector(cell),
      verdict = verdict,
      coreVersion = CORE_VERSION,
      manifestVersion = manifest.manifestVersion,
      dataVersion = DATA_VERSION
    )

    // ── 3. Warnings ───────────────────────────────────────────────────────
    // K-5: shared pool — CCARE workers overlap with elder care and disability sectors
    val sharedPoolWarn = SharedPool(
      warningId = "K5-CCARE",
      affectedSectors = Vector("CCARE", "ELDER", "DISABILITY"),
      description =
        "Child care workers share a workforce with elder care (NAICS 623110), " +
          "disability care (NAICS 624120), and public pre-K/K-12 (NAICS 611110). " +
          "Plans drawing from this pool may over-count available capacity.",
      triggerCard = TriggerCard(
        indicator = "Care-worker pool cross-sector demand",
        threshold = "Any plan drawing workers from more than one sector",
        reviewDate = LocalDate.of(2027, 6, 30),
        linkedClaimIds = Vector("C-001"),
        rationale = "K-5: shared-pool capacity may be over-counted across sectors."
      )
    )
    val warnings: Vector[FathomWarning] = Vector(sharedPoolWarn)

    // ── 4. Claim records ──────────────────────────────────────────────────
    val c001 = ClaimRecord(
      claimId = "C-001",
      warrantState = CapacityBounded,
      validityState = Current,
      dependencies = ClaimDependencies(
        claimId = "C-001",
        dependsOn = Vector(
          DependsOnMeasurement("SYN_SEC_LABOR_QTR", "EMPL_AVG"),
          DependsOnMeasurement("SYN_OCC_WAGE_YR", "MED_HRLY"),
          DependsOnRule("SYN_RULE_RATIO", "R000006 v2")
        )
      ),
      subscriptions = EventSubscription(
        claimId = "C-001",
        subscribedEvents = Set(EventType.RatioAmendment, EventType.WageParityEvent)
      ),
      evidenceCutoff = manifest.evidenceCutoff,
      registeredAt = now
    )

    // ── 5. Append to ledger ───────────────────────────────────────────────
    val e1 = newEntry(
      entryId = LedgerEntryId("E-001"),
      chainPosition = 1L,
      previousHash = Ledger.GENESIS_HASH,
      gateSignature = "demo-gate",
      policyVersion = "demo-policy-v1",
      requesterId = "RunEngine",
      entryType = EntryType.ClaimProposed,
      payload = ClaimPayload(c001),
      recordedAt = now
    )
    val e2 = newEntry(
      entryId = LedgerEntryId("E-002"),
      chainPosition = 2L,
      previousHash = e1.entryHash,
      gateSignature = "demo-gate",
      policyVersion = "demo-policy-v1",
      requesterId = "RunEngine",
      entryType = EntryType.PublicationSnapshot,
      payload = EmptyPayload,
      recordedAt = now
    )
    val ledger = Ledger(entries = Vector(e1, e2), claimRecords = Map("C-001" -> c001))

    // ── 6. Per-plan result ────────────────────────────────────────────────
    val reachStatement = verdict match
      case Misses(_, ub, t) =>
        s"Staff supply ceiling (${ub.toInt}) falls below minimum staff required (${t.toInt}) " +
          "across all tested accounts."
      case HoldsUp(r)       => r
      case DependsOn(v, _)  => s"Verdict depends on $v."
      case CannotTellYet(_) => "Open measurement gaps prevent a verdict."

    val planResult = PlanRunResult(
      plan = PLAN_SUBSIDY,
      floor = floor,
      ceiling = ceiling,
      verdict = verdict,
      warrantState = CapacityBounded,
      reachStatement = reachStatement,
      conditions = floor.conditions ++ ceiling.conditions
    )

    RunResult(
      syntheticFlag = true,
      coreVersion = CORE_VERSION,
      manifestVersion = manifest.manifestVersion,
      dataVersion = DATA_VERSION,
      evidenceCutoff = manifest.evidenceCutoff.toString,
      question = manifest.question,
      questioner = manifest.questioner,
      floor = floor,
      ceiling = ceiling,
      sweepResult = sweepResult,
      warnings = warnings,
      plans = Vector(planResult),
      claims = Vector(c001),
      ledger = ledger
    )
