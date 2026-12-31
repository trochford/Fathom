package fathom.api

import fathom.types.*
import fathom.manifest.{loadManifest, BindingManifest}
import fathom.engine.collective.*
import fathom.sweep.{
  Plan,
  Account,
  Scenario,
  MeasurementDefinition,
  WeightRange,
  WeightPoint,
  ObjectiveWeighting,
  SweepCell,
  CellResult,
  SweepResult
}
import fathom.sweep.assignVerdict
import fathom.warnings.{
  SharedPool,
  TriggerCard,
  FathomWarning,
  generateWarnings,
  sharedPoolWarningFromFlag
}
import fathom.interface.{SharedPoolWarning, CareSubsector, PlanWorkerDemand, sharedPoolFlag}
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
  ChangeEvent,
  DependsOnMeasurement,
  DependsOnRule,
  DependsOnAssumption,
  DependsOnAccount,
  DependsOnClaim,
  notifyEvent,
  newEntry
}
import java.time.{Instant, LocalDate}

// ─── Demo run entry point (Phase 2, C8→C9, C16) ──────────────────────────────
// Four plans, two accounts, two measurement definitions, one weight range.
// Inputs are pre-computed from delivery-01 (SYN_SEC_LABOR_QTR.txt + SYN_OCC_WAGE_YR.txt).
//
// Target: 2,500 net new staffed slots (ratified 2026-12-20 by Tim Rochford).
// See fixtures/syn-state/plans.yaml.

object RunEngine:

  // ── Pre-computed inputs from delivery-01 ─────────────────────────────────

  // SYN_SEC_LABOR_QTR.txt: NAICS 624410 (child day care), SYN area, annual average EMPL_AVG
  private val CCARE_HEADCOUNT: Map[Int, Int] =
    Map(2020 -> 420, 2021 -> 426, 2022 -> 432, 2023 -> 436, 2024 -> 443)

  // SYN_OCC_WAGE_YR.txt: SOC 39-9011 (child care workers), SYN area, MED_HRLY
  private val CCARE_WAGES: Map[Int, Double] =
    Map(2020 -> 13.75, 2021 -> 14.09, 2022 -> 14.44, 2023 -> 14.78, 2024 -> 15.13)

  // SYN_SEC_LABOR_QTR.txt: NAICS 623110 (elder care), SYN area, annual average EMPL_AVG
  private val ELDER_HEADCOUNT: Map[Int, Int] =
    Map(2020 -> 252, 2021 -> 256, 2022 -> 256, 2023 -> 264, 2024 -> 267)

  // SYN_SEC_LABOR_QTR.txt: NAICS 624120 (disability care), SYN area, annual average EMPL_AVG
  private val DISABILITY_HEADCOUNT: Map[Int, Int] =
    Map(2020 -> 169, 2021 -> 169, 2022 -> 171, 2023 -> 175, 2024 -> 177)

  // SYN_SEC_LABOR_QTR.txt: NAICS 611110 (K-12/pre-K), SYN area, annual average EMPL_AVG
  private val K12_HEADCOUNT: Map[Int, Int] =
    Map(2020 -> 841, 2021 -> 853, 2022 -> 864, 2023 -> 877, 2024 -> 889)

  // SYN_OCC_WAGE_YR.txt: SOC 31-1122 (home health/personal care aide, proxy for elder+disability),
  // SYN area, MED_HRLY
  private val ADJACENT_WAGES: Map[Int, Double] =
    Map(2020 -> 13.25, 2021 -> 13.58, 2022 -> 13.91, 2023 -> 14.24, 2024 -> 14.58)

  // SYN_OCC_WAGE_YR.txt: SOC 25-2011 (preschool/kindergarten teachers, proxy for K-12),
  // SYN area, MED_HRLY
  private val K12_WAGES: Map[Int, Double] =
    Map(2020 -> 19.50, 2021 -> 19.99, 2022 -> 20.48, 2023 -> 20.96, 2024 -> 21.45)

  private val HISTORICAL_YEARS: Set[Int] = Set(2020, 2021, 2022, 2023, 2024)
  val DATA_VERSION                       = "delivery-01"

  // SYN_LIC_CAPACITY.txt: 2,500 target apportioned by licensed capacity age distribution
  // (INF 2884/11015, TOD 2831/11015, PRE 2882/11015, SCH 2418/11015 × 2500)
  // Total licensed: 11,015. Proportional allocation: INF=654, TOD=642, PRE=654, SCH=550.
  private val SLOT_DELTA = SlotDelta(
    slotsByAgeBand = Map("INF" -> 654, "TOD" -> 642, "PRE" -> 654, "SCH" -> 550),
    description =
      "2,500 net new slots apportioned by licensed capacity age distribution (SYN_LIC_CAPACITY.txt)"
  )

  // SYN_RULE_RATIO.txt: rule_id R000006 version 2 (MN Rules 9502)
  private val RATIO_RULES = RatioRules(
    ratioByAgeBand = Map("INF" -> 4.0, "TOD" -> 7.0, "PRE" -> 10.0, "SCH" -> 15.0),
    source = "SYN_RULE_RATIO R000006 v2",
    effectiveDate = LocalDate.of(2018, 1, 1)
  )

  // DEF-LICENSED: opening staffing ratio 1:10 for all age bands (stipulated, ratified 2026-12-20).
  // Represents the minimum workers needed to open slots to licensed status.
  private val LICENSED_RATIO_RULES = RatioRules(
    ratioByAgeBand = Map("INF" -> 10.0, "TOD" -> 10.0, "PRE" -> 10.0, "SCH" -> 10.0),
    source = "stipulated opening ratio 1:10 (all bands, ratified 2026-12-20 by Tim Rochford)",
    effectiveDate = LocalDate.of(2024, 1, 1)
  )

  private val IDENTITY_MIX = AgeMix(Map("INF" -> 1.0, "TOD" -> 1.0, "PRE" -> 1.0, "SCH" -> 1.0))

  // ── Worker pools ─────────────────────────────────────────────────────────

  private def ccarePool: WorkerPool = WorkerPool(
    sector = "CCARE",
    headcountByYear = CCARE_HEADCOUNT,
    scope = "SYN state-wide NAICS 624410",
    wageByYear = CCARE_WAGES
  )

  private def elderPool: WorkerPool = WorkerPool(
    sector = "ELDER",
    headcountByYear = ELDER_HEADCOUNT,
    scope = "SYN state-wide NAICS 623110",
    wageByYear = ADJACENT_WAGES
  )

  private def disabilityPool: WorkerPool = WorkerPool(
    sector = "DISABILITY",
    headcountByYear = DISABILITY_HEADCOUNT,
    scope = "SYN state-wide NAICS 624120",
    wageByYear = ADJACENT_WAGES
  )

  private def k12Pool: WorkerPool = WorkerPool(
    sector = "K12",
    headcountByYear = K12_HEADCOUNT,
    scope = "SYN state-wide NAICS 611110",
    wageByYear = K12_WAGES
  )

  /** All worker pools; exposed for S2 recheck tests. */
  def workerPools: Map[String, WorkerPool] = Map(
    "CCARE"      -> ccarePool,
    "ELDER"      -> elderPool,
    "DISABILITY" -> disabilityPool,
    "K12"        -> k12Pool
  )

  // ── Plans (fixtures/syn-state/plans.yaml) ────────────────────────────────

  val PLAN_STATUS_QUO: Plan = Plan(
    planId = "P-STATUS-QUO",
    description = "Status quo — no new intervention",
    interventions = Vector.empty,
    horizon = 3
  )

  val PLAN_SUBSIDY: Plan = Plan(
    planId = "P-SUBSIDY",
    description = "Subsidy expansion only (expand CCAP eligibility to 85% SMI)",
    interventions = Vector("Expand CCAP eligibility to 85% SMI"),
    horizon = 3
  )

  val PLAN_WAGE: Plan = Plan(
    planId = "P-WAGE",
    description = "Subsidy expansion plus 15% wage supplement above 2024 median ($17.40/hr)",
    interventions = Vector(
      "Expand CCAP eligibility to 85% SMI",
      "Wage supplement: 15% above 2024 CCARE median ($17.40/hr)",
      "Funded apprenticeship pipeline"
    ),
    horizon = 3
  )

  val PLAN_PARITY: Plan = Plan(
    planId = "P-PARITY",
    description = "Subsidy plus pre-K pay, credentialed staff only",
    interventions = Vector(
      "Expand CCAP eligibility to 85% SMI",
      "Wage at parity with SOC 25-2011 2024 median ($21.45/hr)",
      "Credential pathway funding"
    ),
    horizon = 3
  )

  // Proposed wages by plan (see plans.yaml)
  private val WAGE_STATUS_QUO = WageProposal(15.13, "USD/hr", Provenance.Measured)
  private val WAGE_SUBSIDY    = WageProposal(15.13, "USD/hr", Provenance.Measured)
  private val WAGE_WAGE       = WageProposal(17.40, "USD/hr", Provenance.Stipulated)
  private val WAGE_PARITY     = WageProposal(21.45, "USD/hr", Provenance.Measured)

  // Growth pool: child care workers only. Used for all pay-account ceilings.
  // Decision (Tim Rochford, 2026-12-30): past growth in other care sectors is not counted
  // as child care supply — those workers joined other sectors.
  // Decision (Tim Rochford, 2026-12-30): public pre-K and school staff are not counted as
  // recruits — the plan matches their median pay, so it offers them no raise at the median.
  def growthPool: Map[String, WorkerPool] = Map("CCARE" -> ccarePool)

  // Switching sources: workers in adjacent sectors who could move in under higher-pay plans.
  // Source: SYN_SEC_LABOR_QTR.txt (2024 headcounts). No switching under status-quo or subsidy.
  val SWITCHING_ADJACENT: Map[String, Int] = Map("ELDER" -> 267, "DISABILITY" -> 177)

  private val ADJACENT_WORKERS_WAGE: Int   = SWITCHING_ADJACENT.values.sum // 444
  private val ADJACENT_WORKERS_PARITY: Int = SWITCHING_ADJACENT.values.sum // 444

  // ── Accounts ─────────────────────────────────────────────────────────────

  private val ACCOUNT_WORKFORCE_PAY = Account(
    accountId = "A-WORKFORCE-PAY",
    description =
      "Workforce compensation account: child care's own net growth, in years where the actual wage was at or below the proposed wage. Covers retention and direct-hire effects within the existing wage-eligible pool.",
    units = "net new staff",
    scope = "SYN state-wide NAICS 624410",
    provenance = Provenance.Measured
  )

  private val ACCOUNT_WORKFORCE_BEYOND_PAY = Account(
    accountId = "A-WORKFORCE-BEYOND-PAY",
    description =
      "Sector-switching account: workers drawn from adjacent care sectors (NAICS 623110, 624120) by the wage offer. Note: requirements define a broader 'beyond pay' account covering non-wage barriers (difficulty of work, career paths); that account is not yet implemented. Supply is scaled by sector-switching-fraction θ ∈ [0.0, 0.8]. K-5: shared pool — over-counting risk noted.",
    units = "net new staff",
    scope = "SYN state-wide NAICS 623110 + 624120 (adjacent to NAICS 624410)",
    provenance = Provenance.Measured
  )

  // ── Scenarios ────────────────────────────────────────────────────────────

  private val SCENARIO_BASELINE = Scenario(
    scenarioId = "S2",
    description = "Subsidy-only plan baseline (S2 exclusion)",
    assumptions =
      Vector(
        "Current wage trajectory unchanged",
        "Historical growth rate transfers to planning horizon"
      ),
    heldFixed = Vector("Federal funding rules", "MN Rules 9502 ratios")
  )

  private val SCENARIO_WAGE_PARITY = Scenario(
    scenarioId = "S3",
    description = "Wage-parity / sector-switching scenario",
    assumptions = Vector(
      "Wage offer draws workers from adjacent care sectors",
      "Sector-switching fraction θ unidentified — swept over [0.0, 0.8]",
      "Adjacent sectors: NAICS 623110, 624120"
    ),
    heldFixed = Vector("K-12 enrollment held fixed (no net K-12 job loss)", "MN Rules 9502 ratios")
  )

  // ── Measurement definitions ───────────────────────────────────────────────

  private val DEFINITION_STAFFED = MeasurementDefinition(
    definitionId = "DEF-STAFFED",
    outcomeLabel = "staffed child-care slot",
    description = "Slot staffed to MN Rules 9502 ratios (primary definition). DC-08.",
    choiceRationale = "Preferred over licensed count; reflects operational capacity.",
    ratifiedBy = "Tim Rochford",
    ratifiedAt = LocalDate.of(2026, 12, 20)
  )

  private val DEFINITION_LICENSED = MeasurementDefinition(
    definitionId = "DEF-LICENSED",
    outcomeLabel = "licensed child-care slot",
    description =
      "Slot licensed regardless of staffing status. Opening staffing ratio 1:10 for all age bands (stipulated, ratified 2026-12-20).",
    choiceRationale =
      "Alternative to DEF-STAFFED; gap between definitions = rooms closed for staffing.",
    ratifiedBy = "Tim Rochford",
    ratifiedAt = LocalDate.of(2026, 12, 20)
  )

  // ── Weight range (K-7) ───────────────────────────────────────────────────
  // sector-switching-fraction θ: fraction of adjacent wage-eligible workers that
  // enter the child care sector under the plan. Never estimated; swept over [0.0, 0.8].

  private val WEIGHT_RANGE_SWITCHING = WeightRange(
    variableId = "sector-switching-fraction",
    low = 0.0,
    high = 0.8,
    source = "SYN_SEC_LABOR_QTR.txt (adjacent sector headcounts; no switching data present — K-7)",
    provenance = Provenance.Stipulated
  )

  private val WP_LOW  = WeightPoint("sector-switching-fraction", 0.0)
  private val WP_HIGH = WeightPoint("sector-switching-fraction", 0.8)

  private val WEIGHTING_NEUTRAL = ObjectiveWeighting(
    party = "neutral",
    weights = Map.empty,
    source = "No objective weighting applied for capacity bound",
    provenance = Provenance.Stipulated
  )

  // ── S7: Connected worker pool info (F-1, F-3) ────────────────────────────

  private val CONNECTED_SECTOR_INFO = SharedWorkerPoolInfo(
    sectors = Vector("CCARE", "ELDER", "DISABILITY", "K12"),
    sharedAssumption =
      "No simultaneous demand shock in adjacent sectors during 2025–2027 planning horizon. " +
        "If another sector raises wages or expands simultaneously, available switching workers " +
        "decline and all plans drawing from the shared pool are affected.",
    sectorsDrawnFrom = Map(
      "P-STATUS-QUO" -> Vector("CCARE"),
      "P-SUBSIDY"    -> Vector("CCARE"),
      "P-WAGE"       -> Vector("CCARE", "ELDER", "DISABILITY"),
      "P-PARITY"     -> Vector("CCARE", "ELDER", "DISABILITY")
    ),
    sharedStudy = SectorStudy(
      studyId = "RO-SWITCHING",
      question =
        "What fraction of elder care and disability care workers would enter child care " +
          "under the wage offer of each plan?",
      informsPlans = Vector("P-WAGE", "P-PARITY"),
      indicativeCost =
        "$400,000–$600,000: linked survey of workers in adjacent sectors; 12 months."
    )
  )

  // ── S8: Constraint inventory (D-1, D-5) ─────────────────────────────────

  private val CONSTRAINT_INVENTORY: Vector[ConstraintInventoryEntry] = Vector(
    ConstraintInventoryEntry(
      constraintId = "CON-HOME-PREF",
      actor = "Families",
      boundQuantity = "Take-up of center-based care",
      bindingMechanismType = "InternalGovernance",
      claimCeiling =
        "Directional — preference may change when care options change; " +
          "not an accounting ceiling (D-5: constraint on choice set, not preference)",
      historicalRange = Some(
        "SYN_HH_SURVEY 2022–2023: 23% of single-schedule households have irregular hours " +
          "(P1_SCHED_CD=IR); co-varies with awareness but no explicit care-type preference field " +
          "in available records (DR-6 measurement gap)"
      ),
      whatRelaxesIt =
        "Availability of a free or affordable center slot that fits the household's " +
          "work hours in its region.",
      relaxationCost =
        "No direct cost — the constraint relaxes when supply-side conditions change. " +
          "Preference is not inferred before slots exist.",
      isCannotOrWont = "wont",
      ratifiedBy = "Tim Rochford",
      provenance = "Measured (SYN_HH_SURVEY 2022–2023)"
    ),
    ConstraintInventoryEntry(
      constraintId = "CON-PROV-EXPAND",
      actor = "Licensed child care providers",
      boundQuantity = "New licensed slots (provider expansion speed)",
      bindingMechanismType = "EmpiricalCapacity",
      claimCeiling =
        "CapacityBounded — licensing throughput creates a physical ceiling on expansion speed, " +
          "independent of demand or willingness (B-3: de jure rule is §119B; de facto constraint is processing capacity)",
      historicalRange = Some(
        "SYN_LIC_APPLICATION.txt 2010–2024: median ~45 days processing per INIT application " +
          "(RECV_DT to DECISION_DT); approximately 8 new INIT licenses issued per year state-wide"
      ),
      whatRelaxesIt =
        "Increase in licensing agency throughput: additional inspector FTEs, digital intake " +
          "system, or rule streamlining. " +
          "Provider non-expansion is traced to this throughput limit, not to unwillingness.",
      relaxationCost =
        "$200,000–$500,000 annually per additional inspector FTE + digital intake; " +
          "stipulated, ratified 2026-12-20 by Tim Rochford",
      isCannotOrWont = "cannot",
      ratifiedBy = "Tim Rochford",
      provenance =
        "Measured (SYN_LIC_APPLICATION.txt 2010–2024) + Stipulated (cost estimate, ratified 2026-12-20)"
    )
  )

  // ── Event type registry (SYN_CHG_EVENT.txt) ──────────────────────────────

  private val KNOWN_EVENTS: Map[String, (EventType, String)] = Map(
    "EV00000001" -> (EventType.RatioAmendment, "MN Rules 9502 amended: ITC added as qualifying credential for lead teacher role"),
    "EV00000002" -> (EventType.RateChange, "FY2024 MN CCAP rate schedule adopted; average rate increase 4.2 percent"),
    "EV00000003" -> (EventType.WageParityEvent, "MN wage parity supplement for licensed child care workers; pending legislative approval"),
    "EV00000004" -> (EventType.FederalRequirement, "Federal CCDBG reauthorization expands income eligibility ceiling to 85 percent SMI"),
    "EV00000005" -> (EventType.NewProgram, "MN early childhood apprenticeship pathway launched"),
    "EV00000006" -> (EventType.RuleDocUpdate, "MN Statutes §119B eligibility rules updated to align with federal 85 pct SMI ceiling")
  )

  // ── Warning inputs derived from fixture data (Phase 5, K-1 to K-5) ──────────

  // SYN_CRED_ELIGIBILITY.txt: credential roles in child care before credential push
  // CDA → CC/LT, CC/AT, CC/FCCP (R000001). No K12 access.
  private val CRED_ROLES_BEFORE_PARITY: Vector[OptionId] = Vector(
    OptionId("CC-LT"),  // CDA|CC|LT R000001
    OptionId("CC-AT"),  // CDA|CC|AT R000001
    OptionId("CC-FCCP") // CDA|CC|FCCP R000001
  )

  // After P-PARITY credential pathway: BAECE added → BAECE|K12|LT R000004
  private val CRED_ROLES_AFTER_PARITY: Vector[OptionId] = Vector(
    OptionId("CC-LT"),
    OptionId("CC-AT"),
    OptionId("CC-FCCP"),
    OptionId("K12-LT") // BAECE|K12|LT SYN_CRED_ELIGIBILITY R000004
  )

  // SYN_OCC_WAGE_YR: CCARE median hourly wage range 2020–2024
  val CCARE_WAGE_HIST_RANGE: (Double, Double) = (13.75, 15.13)

  // Warning review date: end of planning horizon
  private val WARNING_REVIEW_DATE: LocalDate = LocalDate.of(2027, 6, 30)

  // SharedPoolWarning for P-WAGE and P-PARITY (draw from adjacent sectors)
  private def sharedPoolFlagForAdjacent: SharedPoolWarning =
    SharedPoolWarning(
      affectedSectors =
        Vector(CareSubsector.ChildCare, CareSubsector.ElderCare, CareSubsector.DisabilityCare),
      description =
        "Child care workers share a workforce with elder care and disability care workers. " +
          "Plans drawing from adjacent sectors may over-count available capacity " +
          "if those sectors face simultaneous demand growth.",
      warrantState = CapacityBounded
    )

  private def sharedPoolFlagForParity: SharedPoolWarning =
    SharedPoolWarning(
      affectedSectors = Vector(
        CareSubsector.ChildCare,
        CareSubsector.ElderCare,
        CareSubsector.DisabilityCare,
        CareSubsector.PreK
      ),
      description =
        "This plan draws on child care, elder care and disability care workers. " +
          "Public pre-K and schools hire from the same workers, and could draw staff away. " +
          "They are not counted as a source.",
      warrantState = CapacityBounded
    )

  // Rule-driven warnings per plan (K-1 to K-5)
  private def warningsForPlan(
      plan: Plan,
      wage: WageProposal,
      linkedClaimIds: Vector[String]
  ): Vector[FathomWarning] =
    // K-1: credential opens K12 roles — only for P-PARITY (credential pathway funding)
    val choiceSetChanges: Vector[(String, Vector[OptionId], Vector[OptionId])] =
      if plan.planId == "P-PARITY" then
        Vector(
          (
            "credentialed care workers", // actor type
            CRED_ROLES_BEFORE_PARITY,    // before: CDA roles only
            CRED_ROLES_AFTER_PARITY      // after: BAECE adds K12-LT
          )
        )
      else Vector.empty

    // K-2: schedule-fit and workload for K12 not in SYN_JOB_ATTRIBUTE
    // For P-PARITY: pay gap closes but hours/calendar/workload not measured for K12
    // historicalVariation > 0: pay gap 2020-2024 ranged $5.75-$6.32 (measurable)
    // otherAttributesVaried = false: CC/LT DHRS=8/CALM=11 constant; K12 LT not in data
    val hiddenAttributes: Vector[(String, Double, Boolean)] =
      if plan.planId == "P-PARITY" then
        Vector(("hours, calendar and workload", 5.75, false))
      else Vector.empty

    // K-3: proposed wage outside historical CCARE range (13.75, 15.13)
    val outOfRangeInputs: Vector[(String, (Double, Double), Double)] =
      if wage.proposedWage > CCARE_WAGE_HIST_RANGE._2 then
        Vector(
          (
            s"pay-${plan.planId}",
            CCARE_WAGE_HIST_RANGE,
            wage.proposedWage
          )
        )
      else Vector.empty

    // K-5: shared pool — plans that draw from adjacent sectors
    val spFlag: Option[SharedPoolWarning] = plan.planId match
      case "P-PARITY" => Some(sharedPoolFlagForParity)
      case "P-WAGE"   => Some(sharedPoolFlagForAdjacent)
      case _          => None

    generateWarnings(
      plan,
      spFlag,
      choiceSetChanges,
      hiddenAttributes,
      outOfRangeInputs,
      Vector.empty, // K-4 (Should)
      WARNING_REVIEW_DATE,
      linkedClaimIds
    ).warnings

  // ── Main entry points ─────────────────────────────────────────────────────────────────

  def demoRun(
      manifestJson: String,
      researchOpportunitiesJson: String = "{}",
      framingRegisterJson: String = ""
  ): Either[String, RunResult] =
    loadManifest(manifestJson).left.map(_.toString).map { manifest =>
      runWithManifest(manifest, Instant.now(), researchOpportunitiesJson, framingRegisterJson)
    }

  def demoRunAt(
      manifestJson: String,
      now: Instant,
      researchOpportunitiesJson: String = "{}",
      framingRegisterJson: String = ""
  ): Either[String, RunResult] =
    loadManifest(manifestJson).left.map(_.toString).map { manifest =>
      runWithManifest(manifest, now, researchOpportunitiesJson, framingRegisterJson)
    }

  // ── C-3, C-4, S5: rerun with an analyst-added account ────────────────────
  // The new account gets stub cells (zero supply, all miss). Plan-level
  // verdicts are recomputed over the original cells + stub cells.
  // S2 exclusion stays Misses because all existing subsidy cells already miss.

  def rerunWithAccount(
      manifestJson: String,
      accountId: String,
      description: String
  ): Either[String, RerunResult] =
    val start = System.currentTimeMillis()
    demoRunAt(manifestJson, Instant.now()).map { base =>
      val stubAccount = Account(
        accountId = accountId,
        description = description,
        units = "net new staff",
        scope = "not yet measured in available records",
        provenance = Provenance.Elicited
      )
      val floor = staffedFloor.value.toDouble

      def stubCellsFor(plan: Plan, scenario: Scenario): Vector[SweepCell] =
        Vector(WP_LOW, WP_HIGH).map { wp =>
          SweepCell(
            plan = plan,
            account = stubAccount,
            scenario = scenario,
            definition = DEFINITION_STAFFED,
            weightPoint = wp,
            weighting = WEIGHTING_NEUTRAL,
            result = CellResult(
              value = 0.0,
              target = floor,
              upperBound = 0.0,
              openLimits = Vector.empty,
              warrantState = CapacityBounded,
              conditions = Vector(s"$accountId: not yet measured in available records")
            )
          )
        }

      val planIdToCells = base.sweepResult.cells.groupBy(_.plan.planId)

      def verdictClass(v: Verdict): String = v match
        case _: HoldsUp       => "HoldsUp"
        case _: Misses        => "Misses"
        case _: DependsOn     => "DependsOn"
        case _: CannotTellYet => "CannotTellYet"

      val changes = base.plans.map { pr =>
        val before        = pr.verdict
        val existingCells = planIdToCells.getOrElse(pr.plan.planId, Vector.empty)
        val scenario =
          if pr.plan.planId == "P-WAGE" || pr.plan.planId == "P-PARITY"
          then SCENARIO_WAGE_PARITY
          else SCENARIO_BASELINE
        val after = assignVerdict(existingCells ++ stubCellsFor(pr.plan, scenario))
        val status =
          if verdictClass(before) == verdictClass(after) then "unchanged"
          else
            after match
              case _: CannotTellYet => "now-open"
              case _                => "changed"
        RerunVerdictChange(pr.plan.planId, before, after, status)
      }

      RerunResult(accountId, description, changes, System.currentTimeMillis() - start)
    }

  // ── C2 harness: compare two runs for the two-world S10 test ─────────────
  // Returns one entry per plan showing whether the two world-runs are
  // indistinguishable on that plan's verdict, and—if not—which research
  // opportunity would discriminate them.
  //
  // `fathom-sealed` submits world-A and world-B results; this function
  // tells it which plans still cannot be told apart. The harness never
  // receives the planted weights or world identity (DR-10, DR-12).

  def compareRuns(
      worldA: RunResult,
      worldB: RunResult
  ): Vector[WorldComparison] =
    val planIds = worldA.plans.map(_.plan.planId).toSet | worldB.plans.map(_.plan.planId).toSet
    planIds.toVector.sorted.map { pid =>
      val va                = worldA.plans.find(_.plan.planId == pid).map(_.verdict)
      val vb                = worldB.plans.find(_.plan.planId == pid).map(_.verdict)
      val indistinguishable = verdictClass(va) == verdictClass(vb)
      val discriminating =
        if indistinguishable then None
        else
          // Name the first research opportunity that could move a verdict on this plan.
          worldA.researchMenu
            .find(_.verdicsCouldMove.exists(vm => vm.planId == pid))
            .map(_.id)
      WorldComparison(
        planId = pid,
        worldAVerdict = va.getOrElse(CannotTellYet(Vector("plan absent in world A"))),
        worldBVerdict = vb.getOrElse(CannotTellYet(Vector("plan absent in world B"))),
        indistinguishable = indistinguishable,
        discriminatingStudy = discriminating
      )
    }

  private def verdictClass(v: Option[Verdict]): String = v match
    case Some(_: HoldsUp)       => "HoldsUp"
    case Some(_: Misses)        => "Misses"
    case Some(_: DependsOn)     => "DependsOn"
    case Some(_: CannotTellYet) => "CannotTellYet"
    case None                   => "absent"

  // ── G-2, S6: fire a change event from SYN_CHG_EVENT.txt ─────────────────
  // Maps event ID → EventType, calls notifyEvent on the base ledger,
  // returns affected claims with their dependency paths. G-3: warrant state
  // is preserved; only validity state moves to UnderReassessment.

  def fireEvent(manifestJson: String, eventId: String): Either[String, EventFireResult] =
    KNOWN_EVENTS.get(eventId) match
      case None =>
        Left(s"Unknown eventId: $eventId. Known: ${KNOWN_EVENTS.keys.mkString(", ")}")
      case Some((evType, description)) =>
        demoRunAt(manifestJson, Instant.now()).map { base =>
          val now = Instant.now()
          val event = ChangeEvent(
            eventId = eventId,
            eventType = evType,
            sourceDatasetId = "SYN_CHG_EVENT",
            effectiveDate = java.time.LocalDate.of(2024, 7, 1),
            description = description,
            provenance = Provenance.Measured
          )
          val (updatedLedger, affectedIds) = notifyEvent(base.ledger, event)

          def dependencyPath(c: ClaimRecord): Vector[String] =
            c.dependencies.dependsOn.map {
              case DependsOnMeasurement(ds, fld) => s"${c.claimId} → $ds.$fld (measurement)"
              case DependsOnRule(doc, sec)       => s"${c.claimId} → $doc $sec (rule)"
              case DependsOnAssumption(id)       => s"${c.claimId} → assumption:$id"
              case DependsOnAccount(id)          => s"${c.claimId} → account:$id"
              case DependsOnClaim(id)            => s"${c.claimId} → claim:$id"
            }

          val affectedClaims = affectedIds.flatMap { claimId =>
            updatedLedger.claimRecords.get(claimId).map { cr =>
              ClaimReassessment(
                claimId = claimId,
                warrantState = cr.warrantState.toString,
                validityState = "UnderReassessment",
                dependencyPath = dependencyPath(cr)
              )
            }
          }

          val unaffectedClaims = updatedLedger.claimRecords.keys
            .filterNot(affectedIds.contains)
            .toVector

          EventFireResult(
            eventId,
            evType.toString,
            description,
            affectedClaims,
            unaffectedClaims,
            now.toString
          )
        }

  // ── Floor / ceiling helpers ───────────────────────────────────────────────

  // Decision 2026-12-30 (Tim Rochford): rule out plans against the fewest staff any mix of ages
  // would need. School-age places count toward the target.
  def staffedFloor: StaffNeeded =
    leanestStaffFloor(SLOT_DELTA.slotsByAgeBand.values.sum, RATIO_RULES)

  /** Today's-mix floor for the DEF-STAFFED panel (illustrative; not used for exclusion). */
  def staffedFloorTodayMix: StaffNeeded = staffFloor(SLOT_DELTA, RATIO_RULES, Vector(IDENTITY_MIX))

  /** DEF-LICENSED floor (opening ratio 1:10). */
  def licensedFloor: StaffNeeded =
    staffFloor(SLOT_DELTA, LICENSED_RATIO_RULES, Vector(IDENTITY_MIX))

  /** Organic ceiling for a plan's wage proposal and eligible pools (A-WORKFORCE-PAY). */
  def payAccountCeiling(
      wageProposal: WageProposal,
      pools: Map[String, WorkerPool]
  ): StaffAvailable =
    staffCeiling(pools, HISTORICAL_YEARS, wageProposal, 3)

  /** Sector-switching ceiling for A-WORKFORCE-BEYOND-PAY at weight point θ. */
  def switchingCeiling(
      wageProposal: WageProposal,
      pools: Map[String, WorkerPool],
      adjacentWorkers: Int,
      theta: Double
  ): StaffAvailable =
    val organic       = staffCeiling(pools, HISTORICAL_YEARS, wageProposal, 3)
    val switchWorkers = math.round(adjacentWorkers.toDouble * theta).toInt
    StaffAvailable(
      value = organic.value + switchWorkers,
      conditions = organic.conditions ++ Vector(
        s"sector-switching-fraction θ = $theta",
        s"adjacent wage-eligible workers: $adjacentWorkers",
        s"switching contribution: $switchWorkers"
      )
    )

  private def runWithManifest(
      manifest: BindingManifest,
      now: Instant,
      researchOpportunitiesJson: String = "{}",
      framingRegisterJson: String = ""
  ): RunResult =

    // ── 1. Floors ────────────────────────────────────────────────────────
    val floorStaffed         = staffedFloor
    val floorStaffedTodayMix = staffedFloorTodayMix
    val floorLicensed        = licensedFloor

    // ── 2. Build sweep cells for all 4 plans × 2 accounts × 2 weight points ──

    def makeCells(
        plan: Plan,
        wageProposal: WageProposal,
        adjacentWorkers: Int,
        includesPipeline: Boolean,
        scenario: Scenario
    ): Vector[SweepCell] =

      val floor = floorStaffed.value.toDouble

      // F2: extra conditions for plans drawing from adjacent sectors (replaces "child care workers only")
      val switchingNote: Vector[String] =
        if adjacentWorkers > 0 then
          Vector(
            "elder care and disability care staff could switch in; those sectors' own growth is not counted"
          ) ++ (
            if wageProposal.proposedWage > CCARE_WAGE_HIST_RANGE._2 then
              Vector(
                f"past growth was at pay of $$${CCARE_WAGE_HIST_RANGE._1}%.2f–$$${CCARE_WAGE_HIST_RANGE._2}%.2f an hour; this plan pays more"
              )
            else Vector.empty[String]
          ) ++ (
            if plan.planId == "P-PARITY" then
              Vector(
                "public pre-K and school staff not counted as recruits (the plan matches their median pay)"
              )
            else Vector.empty[String]
          )
        else Vector.empty[String]

      // A-WORKFORCE-PAY cells: organic growth only, weight point has no effect
      val payCeiling = payAccountCeiling(wageProposal, growthPool)
      val planConditions =
        if switchingNote.nonEmpty then switchingNote ++ payCeiling.conditions.drop(1)
        else payCeiling.conditions
      val payLow = SweepCell(
        plan = plan,
        account = ACCOUNT_WORKFORCE_PAY,
        scenario = scenario,
        definition = DEFINITION_STAFFED,
        weightPoint = WP_LOW,
        weighting = WEIGHTING_NEUTRAL,
        result = CellResult(
          value = payCeiling.value.toDouble,
          target = floor,
          upperBound = payCeiling.value.toDouble,
          openLimits = Vector.empty,
          warrantState = CapacityBounded,
          conditions = floorStaffed.conditions ++ planConditions
        )
      )
      val payHigh = payLow.copy(weightPoint = WP_HIGH)

      // A-WORKFORCE-BEYOND-PAY cells: switching effect applies
      val beyondLowCeiling =
        switchingCeiling(wageProposal, growthPool, adjacentWorkers, WP_LOW.value)
      val beyondHighCeiling =
        switchingCeiling(wageProposal, growthPool, adjacentWorkers, WP_HIGH.value)

      val pipelineOpenLimits: Vector[String] =
        if includesPipeline then
          Vector(
            "Training records don't link completions to plan-funded places, so the training route can't be counted."
          )
        else Vector.empty

      val beyondLowConditions =
        if switchingNote.nonEmpty then switchingNote ++ beyondLowCeiling.conditions.drop(1)
        else beyondLowCeiling.conditions
      val beyondHighConditions =
        if switchingNote.nonEmpty then switchingNote ++ beyondHighCeiling.conditions.drop(1)
        else beyondHighCeiling.conditions
      val beyondLow = SweepCell(
        plan = plan,
        account = ACCOUNT_WORKFORCE_BEYOND_PAY,
        scenario = scenario,
        definition = DEFINITION_STAFFED,
        weightPoint = WP_LOW,
        weighting = WEIGHTING_NEUTRAL,
        result = CellResult(
          value = beyondLowCeiling.value.toDouble,
          target = floor,
          upperBound = beyondHighCeiling.value.toDouble, // upper bound uses high θ
          openLimits = pipelineOpenLimits,
          warrantState = CapacityBounded,
          conditions = floorStaffed.conditions ++ beyondLowConditions
        )
      )
      val beyondHigh = beyondLow.copy(
        weightPoint = WP_HIGH,
        result = beyondLow.result.copy(
          value = beyondHighCeiling.value.toDouble,
          conditions = floorStaffed.conditions ++ beyondHighConditions
        )
      )

      Vector(payLow, payHigh, beyondLow, beyondHigh)

    val statusQuoCells = makeCells(PLAN_STATUS_QUO, WAGE_STATUS_QUO, 0, false, SCENARIO_BASELINE)
    val subsidyCells   = makeCells(PLAN_SUBSIDY, WAGE_SUBSIDY, 0, false, SCENARIO_BASELINE)
    val wageCells =
      makeCells(PLAN_WAGE, WAGE_WAGE, ADJACENT_WORKERS_WAGE, true, SCENARIO_WAGE_PARITY)
    val parityCells =
      makeCells(PLAN_PARITY, WAGE_PARITY, ADJACENT_WORKERS_PARITY, false, SCENARIO_WAGE_PARITY)

    val allCells = statusQuoCells ++ subsidyCells ++ wageCells ++ parityCells

    // ── 3. Assign verdicts per plan ───────────────────────────────────────

    def planVerdict(cells: Vector[SweepCell]): Verdict = assignVerdict(cells)

    val verdictStatusQuo = planVerdict(statusQuoCells)
    val verdictSubsidy   = planVerdict(subsidyCells)
    val verdictWage      = planVerdict(wageCells)
    val verdictParity    = planVerdict(parityCells)

    // Overall sweep result (using base-plan cells for the main verdict)
    val sweepResult = SweepResult(
      cells = allCells,
      verdict = verdictSubsidy,
      coreVersion = CORE_VERSION,
      manifestVersion = manifest.manifestVersion,
      dataVersion = DATA_VERSION
    )

    // ── 4. Floors for A-WORKFORCE-PAY account results ─────────────────────

    def accountResults(
        plan: Plan,
        wageProposal: WageProposal,
        adjacentWorkers: Int,
        includesPipeline: Boolean,
        cells: Vector[SweepCell]
    ): Vector[AccountResult] =
      val payCeiling    = payAccountCeiling(wageProposal, growthPool)
      val payVerdict    = assignVerdict(cells.filter(_.account.accountId == "A-WORKFORCE-PAY"))
      val beyondCells   = cells.filter(_.account.accountId == "A-WORKFORCE-BEYOND-PAY")
      val beyondVerdict = assignVerdict(beyondCells)
      val beyondCeiling = switchingCeiling(wageProposal, growthPool, adjacentWorkers, WP_LOW.value)
      Vector(
        AccountResult(
          accountId = "A-WORKFORCE-PAY",
          description = ACCOUNT_WORKFORCE_PAY.description,
          floor = floorStaffed,
          ceiling = payCeiling,
          verdict = payVerdict,
          isConsensus = true // all plans Miss on this account
        ),
        AccountResult(
          accountId = "A-WORKFORCE-BEYOND-PAY",
          description = ACCOUNT_WORKFORCE_BEYOND_PAY.description,
          floor = floorStaffed,
          ceiling = beyondCeiling,
          verdict = beyondVerdict,
          isConsensus = false
        )
      )

    // ── 5. Warnings — rule-driven per plan (Phase 5, K-1 to K-5) ────────────
    // Inputs derived from SYN_CRED_ELIGIBILITY, SYN_JOB_ATTRIBUTE, SYN_OCC_WAGE_YR.
    // generateWarnings is called per plan; the aggregate is kept for the top-level field.
    val planWarnings: Map[String, Vector[FathomWarning]] = Map(
      PLAN_STATUS_QUO.planId -> warningsForPlan(PLAN_STATUS_QUO, WAGE_STATUS_QUO, Vector("C-001")),
      PLAN_SUBSIDY.planId    -> warningsForPlan(PLAN_SUBSIDY, WAGE_SUBSIDY, Vector("C-001")),
      PLAN_WAGE.planId       -> warningsForPlan(PLAN_WAGE, WAGE_WAGE, Vector("C-001")),
      PLAN_PARITY.planId     -> warningsForPlan(PLAN_PARITY, WAGE_PARITY, Vector("C-001"))
    )
    // Top-level aggregate: distinct warnings across plans (deduplicated by warningId)
    val warnings: Vector[FathomWarning] =
      planWarnings.values.flatten.toVector
        .distinctBy(_.warningId)

    // ── 6. Claims and ledger ──────────────────────────────────────────────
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

    // ── 7. Per-plan results ───────────────────────────────────────────────

    def reachText(plan: Plan, v: Verdict, f: Int, ub: Int): String = v match
      case Misses(_, u, t) =>
        s"At most $u staff would be available. At least ${t.toInt} are needed, whatever ages are served."
      case HoldsUp(r)       => r
      case DependsOn(vr, _) =>
        // S7/E-7: revised plan (P-WAGE) and parity plan (P-PARITY) draw from the shared pool.
        // Reach is limited to child care only; adjacent sectors are competing employers.
        val sharedNote =
          if plan.planId == "P-WAGE" || plan.planId == "P-PARITY"
          then
            " Applies to the child care target only. Other care sectors and schools hire from the same workers."
          else ""
        s"Depends on how many workers in elder care and disability care would move into child care. The records can't say.$sharedNote"
      case CannotTellYet(_) =>
        val sharedNote =
          if plan.planId == "P-WAGE"
          then
            " Applies to the child care target only. Other care sectors and schools hire from the same workers."
          else ""
        s"Open measurement gaps prevent a verdict on at least one account.$sharedNote"

    def costOfWaitingText(v: Verdict): Option[String] =
      None // E-5 implementation deferred: requires shift in earliest feasible date per year of delay

    def actionItemsFor(plan: Plan, v: Verdict, ceilo: StaffAvailable): Vector[String] =
      v match
        case Misses(_, ub, t) if plan.planId == "P-STATUS-QUO" =>
          Vector(
            s"Falls short by at least ${t.toInt - ub.toInt} staff, whatever ages are served. " +
              "Credential training typically takes 18–24 months. " +
              "Barriers other than pay are not yet in the records."
          )
        case Misses(_, _, _) =>
          Vector("Staffing misses across all tested accounts and scenarios.")
        case DependsOn(variable, (lo, hi)) =>
          Vector(
            "Verdict depends on how many workers would move in from elder care and disability care " +
              s"(the share was swept from $lo to $hi). The share is not in the records."
          )
        case CannotTellYet(limits) =>
          limits.map(l => s"Collect data: $l")
        case HoldsUp(_) => Vector.empty

    def dependsOnCard(v: Verdict): Option[TriggerCard] = v match
      case DependsOn(variable, (lo, hi)) =>
        Some(TriggerCard(
          indicator = "Share of workers in elder care and disability care moving into child care",
          threshold = "Watch for a measured share; the records can't say yet",
          reviewDate = LocalDate.of(2027, 6, 30),
          linkedClaimIds = Vector("C-001"),
          rationale =
            s"No size estimate. K-7 prohibits estimating unidentified weights."
        ))
      case _ => None

    def makePlanResult(
        plan: Plan,
        wageProposal: WageProposal,
        adjacentWorkers: Int,
        includesPipeline: Boolean,
        cells: Vector[SweepCell],
        verdict: Verdict
    ): PlanRunResult =
      val ceilingBase = payAccountCeiling(wageProposal, growthPool)
      // F2: same switching conditions as makeCells
      val switchingNote: Vector[String] =
        if adjacentWorkers > 0 then
          Vector(
            "elder care and disability care staff could switch in; those sectors' own growth is not counted"
          ) ++ (
            if wageProposal.proposedWage > CCARE_WAGE_HIST_RANGE._2 then
              Vector(
                f"past growth was at pay of $$${CCARE_WAGE_HIST_RANGE._1}%.2f–$$${CCARE_WAGE_HIST_RANGE._2}%.2f an hour; this plan pays more"
              )
            else Vector.empty[String]
          ) ++ (
            if plan.planId == "P-PARITY" then
              Vector(
                "public pre-K and school staff not counted as recruits (the plan matches their median pay)"
              )
            else Vector.empty[String]
          )
        else Vector.empty[String]
      val planConditions =
        if switchingNote.nonEmpty then switchingNote ++ ceilingBase.conditions.drop(1)
        else ceilingBase.conditions
      val planWarnVector = planWarnings.getOrElse(plan.planId, Vector.empty)
      PlanRunResult(
        plan = plan,
        floor = floorStaffed,
        ceiling = ceilingBase,
        verdict = verdict,
        warrantState = CapacityBounded,
        reachStatement = reachText(plan, verdict, floorStaffed.value, ceilingBase.value),
        conditions = floorStaffed.conditions ++ planConditions,
        accountResults =
          accountResults(plan, wageProposal, adjacentWorkers, includesPipeline, cells),
        costOfWaiting = costOfWaitingText(verdict),
        actionItems = actionItemsFor(plan, verdict, ceilingBase),
        dependsOnTriggerCard = dependsOnCard(verdict),
        warnings = planWarnVector
      )

    val planResults = Vector(
      makePlanResult(PLAN_STATUS_QUO, WAGE_STATUS_QUO, 0, false, statusQuoCells, verdictStatusQuo),
      makePlanResult(PLAN_SUBSIDY, WAGE_SUBSIDY, 0, false, subsidyCells, verdictSubsidy),
      makePlanResult(PLAN_WAGE, WAGE_WAGE, ADJACENT_WORKERS_WAGE, true, wageCells, verdictWage),
      makePlanResult(
        PLAN_PARITY,
        WAGE_PARITY,
        ADJACENT_WORKERS_PARITY,
        false,
        parityCells,
        verdictParity
      )
    )

    // ── 8. Measurement definition results (S1) ────────────────────────────
    // Show DEF-STAFFED and DEF-LICENSED side by side for the wage-parity plan.
    val licensedParityCeiling =
      switchingCeiling(WAGE_PARITY, growthPool, ADJACENT_WORKERS_PARITY, WP_HIGH.value)
    val licensedParityVerdict = {
      val lFloor = floorLicensed.value.toDouble
      val lowC   = switchingCeiling(WAGE_PARITY, growthPool, ADJACENT_WORKERS_PARITY, WP_LOW.value)
      val highC  = switchingCeiling(WAGE_PARITY, growthPool, ADJACENT_WORKERS_PARITY, WP_HIGH.value)
      val cells2 = Vector(
        SweepCell(
          PLAN_PARITY,
          ACCOUNT_WORKFORCE_BEYOND_PAY,
          SCENARIO_WAGE_PARITY,
          DEFINITION_LICENSED,
          WP_LOW,
          WEIGHTING_NEUTRAL,
          CellResult(
            lowC.value.toDouble,
            lFloor,
            highC.value.toDouble,
            Vector.empty,
            CapacityBounded,
            Vector.empty
          )
        ),
        SweepCell(
          PLAN_PARITY,
          ACCOUNT_WORKFORCE_BEYOND_PAY,
          SCENARIO_WAGE_PARITY,
          DEFINITION_LICENSED,
          WP_HIGH,
          WEIGHTING_NEUTRAL,
          CellResult(
            highC.value.toDouble,
            lFloor,
            highC.value.toDouble,
            Vector.empty,
            CapacityBounded,
            Vector.empty
          )
        )
      )
      assignVerdict(cells2)
    }
    // θ_critical: the switching fraction at which ceiling = floor.
    // Both panels use today's-mix floor (E3: keep the staffed-vs-licensed panel at today's mix).
    val organicParity = payAccountCeiling(WAGE_PARITY, growthPool).value
    val thetaCritStaffed = if ADJACENT_WORKERS_PARITY > 0 then
      f"${(floorStaffedTodayMix.value.toDouble - organicParity) / ADJACENT_WORKERS_PARITY}%.3f"
    else "N/A"
    val thetaCritLicensed = if ADJACENT_WORKERS_PARITY > 0 then
      f"${(floorLicensed.value.toDouble - organicParity) / ADJACENT_WORKERS_PARITY}%.3f"
    else "N/A"

    val measurementDefs = Vector(
      MeasurementDefResult(
        definition = DEFINITION_STAFFED,
        floor = floorStaffedTodayMix,
        verdictForWagePlan = verdictParity,
        thresholdNote =
          s"At today's mix of ages: DEF-STAFFED floor=${floorStaffedTodayMix.value}. P-PARITY DependsOn sector-switching-fraction θ > $thetaCritStaffed (organic growth=$organicParity, adjacent pool=$ADJACENT_WORKERS_PARITY)."
      ),
      MeasurementDefResult(
        definition = DEFINITION_LICENSED,
        floor = floorLicensed,
        verdictForWagePlan = licensedParityVerdict,
        thresholdNote =
          s"At today's mix of ages: DEF-LICENSED floor=${floorLicensed.value} (opening ratio 1:10). P-PARITY DependsOn θ > $thetaCritLicensed. Gap of ${floorStaffedTodayMix.value - floorLicensed.value} workers = rooms closed for staffing."
      )
    )

    // ── 9. Research menu (H-1, H-2, H-3, S9) ────────────────────────────────
    val researchMenu = ResearchMenuLoader.load(researchOpportunitiesJson)

    // ── 10. Rival framings (FR-L, L-1–L-10, S11) ─────────────────────────
    val framingResult = FramingRegisterLoader.load(framingRegisterJson)

    // ── 11. Assemble RunResult ────────────────────────────────────────────
    RunResult(
      syntheticFlag = true,
      coreVersion = CORE_VERSION,
      manifestVersion = manifest.manifestVersion,
      dataVersion = DATA_VERSION,
      evidenceCutoff = manifest.evidenceCutoff.toString,
      question = manifest.question,
      questioner = manifest.questioner,
      floor = floorStaffed,
      staffedFloorTodayMix = floorStaffedTodayMix,
      ceiling = payAccountCeiling(WAGE_SUBSIDY, growthPool),
      sweepResult = sweepResult,
      warnings = warnings,
      plans = planResults,
      claims = Vector(c001),
      ledger = ledger,
      measurementDefs = measurementDefs,
      connectedSectorInfo = CONNECTED_SECTOR_INFO,
      constraintInventory = CONSTRAINT_INVENTORY,
      researchMenu = researchMenu,
      framingResult = framingResult,
      targetSlots = SLOT_DELTA.slotsByAgeBand.values.sum,
      horizonYears = manifest.horizon.years
    )
