package fathom.sweep

import fathom.types.*

// ─── Verdict computation (FR-E-2) ─────────────────────────────────────────────
// HoldsUp  — ∀ (account, scenario): L ≥ T, no open limit
// Misses   — ∀ (account, scenario): U < T
// DependsOn(v) — mixed: some cells hold, some miss; variable v separates them
// CannotTellYet — otherwise (open limits present, or partial coverage)

def assignVerdict(cells: Vector[SweepCell]): Verdict =
  if cells.isEmpty then
    return CannotTellYet(Vector("no sweep cells produced"))
  val allHold = cells.forall { c =>
    c.result.value >= c.result.target && c.result.openLimits.isEmpty
  }
  if allHold then
    // E-7: reach statement names the scope, not just a cell count.
    val accounts  = cells.map(_.account.accountId).distinct
    val scenarios = cells.map(_.scenario.scenarioId).distinct
    return HoldsUp(reach =
      s"Holds across all ${accounts.size} tested account(s) in " +
        s"${scenarios.size} scenario(s) within the analysis horizon."
    )
  val allMiss = cells.forall(c => c.result.upperBound < c.result.target)
  if allMiss then
    val worstCell = cells.minBy(c => c.result.upperBound - c.result.target)
    return Misses(
      reason = s"Upper bound below target in all ${cells.size} cells",
      upperBound = worstCell.result.upperBound,
      target = worstCell.result.target
    )
  val openLimits = cells.flatMap(_.result.openLimits).distinct
  if openLimits.nonEmpty then
    return CannotTellYet(openLimits)
  // Mixed: pick the weight variable with the most hold/miss pairs as separator (K-7).
  // This identifies the variable that actually discriminates between outcomes,
  // rather than taking the first variable in list order.
  val holdCells  = cells.filter(c => c.result.value >= c.result.target)
  val missCells  = cells.filter(c => c.result.value < c.result.target)
  val holdVars   = holdCells.map(_.weightPoint.variableId).distinct
  val missVars   = missCells.map(_.weightPoint.variableId).distinct
  val candidates = holdVars.intersect(missVars)
  val separator = if candidates.nonEmpty then
    candidates.maxBy { varId =>
      val h = holdCells.count(_.weightPoint.variableId == varId)
      val m = missCells.count(_.weightPoint.variableId == varId)
      h * m // most cross-pairs = strongest separator
    }
  else
    holdVars.headOption.orElse(missVars.headOption).getOrElse("unknown-weight")
  val separatingCells = cells.filter(_.weightPoint.variableId == separator)
  val range = if separatingCells.nonEmpty then
    (
      separatingCells.minBy(_.weightPoint.value).weightPoint.value,
      separatingCells.maxBy(_.weightPoint.value).weightPoint.value
    )
  else (0.0, 1.0)
  DependsOn(variable = separator, range = range)

// ─── Full sweep (plans × accounts × scenarios × definitions × weights × weightings)

def sweep(
    plans: Vector[Plan],
    accounts: Vector[Account],
    scenarios: Vector[Scenario],
    definitions: Vector[MeasurementDefinition],
    weightRanges: Vector[WeightRange],
    weightings: Vector[ObjectiveWeighting],
    evaluate: (
        Plan,
        Account,
        Scenario,
        MeasurementDefinition,
        WeightPoint,
        ObjectiveWeighting
    ) => CellResult,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String
): SweepResult =
  // Weight ranges are sampled at their low and high endpoints only (never estimated).
  val weightPoints = weightRanges.flatMap { wr =>
    Vector(WeightPoint(wr.variableId, wr.low), WeightPoint(wr.variableId, wr.high))
  }
  val cells =
    for
      plan       <- plans
      account    <- accounts
      scenario   <- scenarios
      definition <- definitions
      wp         <- weightPoints
      weighting  <- weightings
    yield
      val result = evaluate(plan, account, scenario, definition, wp, weighting)
      SweepCell(plan, account, scenario, definition, wp, weighting, result)
  val verdict = assignVerdict(cells)
  SweepResult(cells, verdict, coreVersion, manifestVersion, dataVersion)
