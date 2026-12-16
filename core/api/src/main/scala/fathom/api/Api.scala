package fathom.api

import fathom.types.*
import fathom.framing.{checkRender, RenderViolation}

// ─── Core API — HTTP layer (C0a) ──────────────────────────────────────────────
// Pure routing and validation logic; the actual HTTP server is deferred pending
// a dependency approved by the architect (e.g. http4s or Tapir).
// This module provides the dispatch and refusal logic only.

val CORE_VERSION = "0.1.0-SNAPSHOT"

def currentFingerprint(manifestVersion: String, dataVersion: String): Fingerprint =
  Fingerprint(
    releaseTag      = CORE_VERSION,
    imageDigest     = "sha256:0000000000000000000000000000000000000000000000000000000000000000",
    manifestVersion = manifestVersion,
    dataVersion     = dataVersion,
    recordedAt      = java.time.Instant.now())

// ─── /validate (C7: core checks every table on reading) ───────────────────────

def handleValidate(
    req: ValidateRequest): ValidationResult =
  if req.tableId.isBlank then
    ValidationFailed(
      tableId    = req.tableId,
      violations = Vector("tableId must not be blank"),
      refusal    = refusal(
        code     = "MISSING_TABLE_ID",
        contract = "C7",
        rule     = "schema-version-required",
        detail   = "tableId was blank",
        where    = "request.tableId",
        retryable = true,
        requestId = ""))
  else if req.schemaVersion.isBlank then
    ValidationFailed(
      tableId    = req.tableId,
      violations = Vector("schemaVersion must not be blank"),
      refusal    = refusal(
        code     = "MISSING_SCHEMA_VERSION",
        contract = "C7",
        rule     = "schema-version-required",
        detail   = "schemaVersion was blank",
        where    = "request.schemaVersion",
        retryable = true,
        requestId = ""))
  else
    // JSON schema validation is deferred pending a library approval.
    // For now, record acceptance without structural validation.
    ValidationOk(rowCount = 0, tableId = req.tableId)

// ─── /call ────────────────────────────────────────────────────────────────────

def handleCall(
    req: CallRequest,
    manifestVersion: String,
    dataVersion: String): CallResult =
  C0Function.fromString(req.function) match
    case None =>
      CallFailed(refusal(
        code      = "UNSUPPORTED_FUNCTION",
        contract  = "C0a",
        rule      = "supported-functions-only",
        detail    = s"Function '${req.function}' is not a C0 function.",
        where     = "request.function",
        retryable = false,
        requestId = req.requestId))
    case Some(fn) =>
      // Dispatch is a stub; actual implementation requires JSON parsing (library TBD).
      // Each branch returns CallFailed with a typed "not yet implemented" refusal.
      CallFailed(refusal(
        code      = "NOT_YET_IMPLEMENTED",
        contract  = "C0a",
        rule      = "implementation-pending",
        detail    = s"Function '${fn}' dispatch pending JSON library approval.",
        where     = "request.function",
        retryable = true,
        requestId = req.requestId))

// ─── /fingerprint ─────────────────────────────────────────────────────────────

def handleFingerprint(manifestVersion: String, dataVersion: String): Fingerprint =
  currentFingerprint(manifestVersion, dataVersion)

// ─── Refusal record factory (private) ─────────────────────────────────────────

private def refusal(
    code: String,
    contract: String,
    rule: String,
    detail: String,
    where: String,
    retryable: Boolean,
    requestId: String): RefusalRecord =
  RefusalRecord(
    code      = code,
    contract  = contract,
    rule      = rule,
    detail    = detail,
    where     = where,
    retryable = retryable,
    requestId = requestId,
    refusedAt = java.time.Instant.now())
