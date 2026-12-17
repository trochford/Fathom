package fathom.api

import fathom.types.*
import fathom.framing.{checkRender, RenderViolation}
import java.sql.Connection

// ─── Core API — dispatch and validation logic (C0a) ──────────────────────────
// HTTP transport: Server.scala (Java built-in HttpServer, ADR-0009).
// JSON utilities: Json.scala (hand-rolled, no external library).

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
    req: ValidateRequest,
    conn: Option[Connection] = None): ValidationResult =
  if req.tableId.isBlank then
    ValidationFailed(
      tableId    = req.tableId,
      violations = Vector("tableId must not be blank"),
      refusal    = refusal(
        code      = "MISSING_TABLE_ID",
        contract  = "C7",
        rule      = "schema-version-required",
        detail    = "tableId was blank",
        where     = "request.tableId",
        retryable = true,
        requestId = ""))
  else if req.schemaVersion.isBlank then
    ValidationFailed(
      tableId    = req.tableId,
      violations = Vector("schemaVersion must not be blank"),
      refusal    = refusal(
        code      = "MISSING_SCHEMA_VERSION",
        contract  = "C7",
        rule      = "schema-version-required",
        detail    = "schemaVersion was blank",
        where     = "request.schemaVersion",
        retryable = true,
        requestId = ""))
  else
    Json.checkSynFlag(req.records) match
      case Some(msg) =>
        ValidationFailed(
          tableId    = req.tableId,
          violations = Vector(msg),
          refusal    = refusal(
            code      = "DR7_VIOLATION",
            contract  = "C7",
            rule      = "syn-flag-required",
            detail    = msg,
            where     = "request.records",
            retryable = false,
            requestId = ""))
      case None =>
        val rowCount = Json.countRecords(req.records)
        conn.foreach(c => Db.writeValidated(c, req.tableId, req.records, rowCount))
        ValidationOk(rowCount = rowCount, tableId = req.tableId)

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

// ─── /snapshot — pre-computed S2 scenario (subsidy-only → Misses) ─────────────

def handleSnapshot(manifestVersion: String, dataVersion: String): String =
  Json.encodeSnapshot(CORE_VERSION, manifestVersion, dataVersion)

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
