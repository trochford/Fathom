package fathom.api

import fathom.framing.checkRender

// ─── Integrity gate (SC-8, I-5, I-4, B-1, B-2) ───────────────────────────────
// Structural checks run over every snapshot before publication.
// Returns a list of violations; empty means clean.

object IntegrityGate:

  sealed trait IntegrityViolation:
    def description: String

  final case class StructuralViolation(description: String) extends IntegrityViolation
  final case class TextViolation(field: String, violation: String) extends IntegrityViolation:
    def description = s"Text violation in '$field': $violation"

  // ── Entry point: check a JSON-encoded snapshot ───────────────────────────────
  // SC-8: no forecast, unlabeled input, invented probability or recommendation
  // in any snapshot, view or export.

  def checkSnapshot(json: String): Vector[IntegrityViolation] =
    val v = Vector.newBuilder[IntegrityViolation]

    // Required structural fields (DR-7, NF-1)
    if !json.contains("\"syntheticFlag\"") then
      v += StructuralViolation("SC-8: syntheticFlag missing from snapshot (DR-7)")
    if !json.contains("\"coreVersion\"") then
      v += StructuralViolation("SC-8: coreVersion missing from snapshot (NF-1)")
    if !json.contains("\"evidenceCutoff\"") then
      v += StructuralViolation("SC-8: evidenceCutoff missing from snapshot (NF-1)")

    // No probability field (I-5): a field named "probability" implies unsupported estimate
    if probabilityFieldRE.findFirstIn(json).isDefined then
      v += StructuralViolation(
        "SC-8: 'probability' field found in snapshot — only warranted models may include probabilities (I-5)"
      )
    // No forecast field (I-5, A-4)
    if forecastFieldRE.findFirstIn(json).isDefined then
      v += StructuralViolation(
        "SC-8: 'forecast' field found in snapshot — forecasts are forbidden (I-5, A-4)"
      )

    // Text-content checks using checkRender on extracted string fields (I-5)
    for m <- stringFieldRE.findAllMatchIn(json) do
      val field = m.group(1)
      val text  = m.group(2)
      checkRender(text) match
        case Left(rv) => v += TextViolation(field, rv.toString)
        case Right(_) => ()

    v.result()

  // ── Helpers ──────────────────────────────────────────────────────────────────

  // JSON field patterns for structural checks.
  private val probabilityFieldRE = raw""""probability"\s*:""".r
  private val forecastFieldRE    = raw""""forecast"\s*:""".r

  // Extract named string fields from JSON (field: "value") for text-content checks.
  // Covers reachStatement, questionRestated, description, reason, statement — text
  // fields that could carry forbidden content (I-5, SC-8).
  private val stringFieldRE =
    raw""""(reachStatement|questionRestated|reason|statement|question)\"\s*:\s*\"((?:[^"\\]|\\.)*)"""".r
