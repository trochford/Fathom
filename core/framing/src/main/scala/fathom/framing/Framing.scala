package fathom.framing

import fathom.types.*

// ─── Framing operations (FR-L, RFA §5) ───────────────────────────────────────

// ─── check_render (C0 contract) ───────────────────────────────────────────────
// Refuses if a claim contains a forecast, unsupported probability, or
// recommendation. This is the only gate that all rendered content must pass.
// Requirement: I-5, A-4.

sealed trait RenderViolation
final case class ForecastViolation(detail: String)       extends RenderViolation
final case class ProbabilityViolation(detail: String)    extends RenderViolation
final case class RecommendationViolation(detail: String) extends RenderViolation

// Forbidden terms that signal a constraint violation in textual content.
private val forecastTerms      = Set("will", "forecast", "predicted", "projected")
private val probabilityTerms   = Set("probability", "chance", "likelihood of", "odds")
private val recommendationTerms = Set("recommend", "should adopt", "best plan", "advise")

/** check_render (C0 contract name: `check_render`).
  *
  * Checks that the textual content of a claim does not contain a forecast,
  * unsupported probability, or recommendation.
  * Requirements: I-5, A-4.
  */
def checkRender(content: String): Either[RenderViolation, Unit] =
  val lower = content.toLowerCase
  forecastTerms.collectFirst { case t if lower.contains(t) =>
    ForecastViolation(s"Forbidden forecast term '$t' found.")
  }.toLeft(())
  .flatMap { _ =>
    probabilityTerms.collectFirst { case t if lower.contains(t) =>
      ProbabilityViolation(s"Forbidden probability term '$t' found.")
    }.toLeft(())
  }
  .flatMap { _ =>
    recommendationTerms.collectFirst { case t if lower.contains(t) =>
      RecommendationViolation(s"Forbidden recommendation term '$t' found.")
    }.toLeft(())
  }

// ─── Register a framing (validation) ─────────────────────────────────────────

sealed trait FramingError
final case class MissingPartyName(framingId: String)   extends FramingError
final case class EmptyDecomposition(framingId: String) extends FramingError

def registerFraming(
    entry: FramingEntry): Either[FramingError, FramingEntry] =
  if entry.party.isBlank then Left(MissingPartyName(entry.framingId))
  else if entry.decomposition.factors.isEmpty &&
          entry.decomposition.accounts.isEmpty &&
          entry.decomposition.objectives.isEmpty then
    Left(EmptyDecomposition(entry.framingId))
  else Right(entry)

// ─── Arbitration ──────────────────────────────────────────────────────────────

sealed trait ArbitrationError
final case class DisputeNotResolved(disputeId: String) extends ArbitrationError
final case class FactorNotPlaced(factor: String)       extends ArbitrationError

def arbitrate(
    register: FramingRegister): Either[ArbitrationError, FramingRegister] =
  val openDisputes = register.disputes.filter(_.state != Resolved)
  openDisputes.headOption match
    case Some(d) => Left(DisputeNotResolved(d.disputeId))
    case None =>
      val allFactors = register.framings.flatMap(_.decomposition.factors).distinct
      val placedFactors = register.placements.map(_.factor).toSet
      allFactors.find(!placedFactors.contains(_)) match
        case Some(f) => Left(FactorNotPlaced(f))
        case None    => Right(register)
