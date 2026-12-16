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
    return HoldsUp(reach = s"${cells.size} cells")
  val allMiss = cells.forall(c => c.result.upperBound < c.result.target)
  if allMiss then
    val worstCell = cells.minBy(c => c.result.upperBound - c.result.target)
    return Misses(
      reason     = s"Upper bound below target in all ${cells.size} cells",
      upperBound = worstCell.result.upperBound,
      target     = worstCell.result.target)
  val openLimits = cells.flatMap(_.result.openLimits).distinct
  if openLimits.nonEmpty then
    return CannotTellYet(openLimits)
  // Mixed: find the weight variable that separates holds from misses (K-7).
  val holdWeights = cells.filter(c => c.result.value >= c.result.target)
                         .map(_.weightPoint.variableId).distinct
  val missWeights = cells.filter(c => c.result.value < c.result.target)
                         .map(_.weightPoint.variableId).distinct
  val separator = holdWeights.intersect(missWeights).headOption
                    .orElse(holdWeights.headOption)
                    .orElse(missWeights.headOption)
  val separatorCell = cells.find(c =>
    c.result.value >= c.result.target &&
    cells.exists(d => d.weightPoint.variableId == c.weightPoint.variableId &&
                      d.result.value < d.result.target))
  val range = separatorCell match
    case Some(c) =>
      val matchCells = cells.filter(_.weightPoint.variableId == c.weightPoint.variableId)
      (matchCells.minBy(_.weightPoint.value).weightPoint.value,
       matchCells.maxBy(_.weightPoint.value).weightPoint.value)
    case None => (0.0, 1.0)
  DependsOn(
    variable = separator.getOrElse("unknown-weight"),
    range    = range)

// ─── Full sweep (plans × accounts × scenarios × definitions × weights × weightings)

def sweep(
    plans: Vector[Plan],
    accounts: Vector[Account],
    scenarios: Vector[Scenario],
    definitions: Vector[MeasurementDefinition],
    weightRanges: Vector[WeightRange],
    weightings: Vector[ObjectiveWeighting],
    evaluate: (Plan, Account, Scenario, MeasurementDefinition, WeightPoint, ObjectiveWeighting) => CellResult,
    coreVersion: String,
    manifestVersion: String,
    dataVersion: String): SweepResult =
  // Weight ranges are sampled at their low and high endpoints only (never estimated).
  val weightPoints = weightRanges.flatMap { wr =>
    Vector(WeightPoint(wr.variableId, wr.low), WeightPoint(wr.variableId, wr.high))
  }
  val cells = for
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
