package fathom.api

import fathom.types.*

// ─── HTTP API types (C0a) ─────────────────────────────────────────────────────
// Stateless JSON/HTTP API for Python callers. No outbound network calls.
// Endpoints: POST /validate, POST /call, GET /fingerprint

// ─── Refusal record (Contracts specification) ─────────────────────────────────

final case class RefusalRecord(
    code: String,
    contract: String,
    rule: String,
    detail: String,
    where: String,          // field path, never data
    retryable: Boolean,
    requestId: String,
    refusedAt: java.time.Instant)

// ─── Fingerprint (NF-1) ───────────────────────────────────────────────────────
// Records release tag, image digest, manifest version, data version.

final case class Fingerprint(
    releaseTag: String,
    imageDigest: String,
    manifestVersion: String,
    dataVersion: String,
    recordedAt: java.time.Instant)

// ─── Validate request (POST /validate) ───────────────────────────────────────

final case class ValidateRequest(
    tableId: String,
    schemaVersion: String,
    records: String)         // JSON array of records

sealed trait ValidationResult
final case class ValidationOk(rowCount: Int, tableId: String) extends ValidationResult
final case class ValidationFailed(
    tableId: String,
    violations: Vector[String],
    refusal: RefusalRecord) extends ValidationResult

// ─── Call request (POST /call) ────────────────────────────────────────────────

final case class CallRequest(
    function: String,       // snake_case C0 function name
    arguments: String,      // JSON object of named arguments
    requestId: String,
    requestedAt: java.time.Instant)

sealed trait CallResult
final case class CallOk(result: String, fingerprint: Fingerprint) extends CallResult
final case class CallFailed(refusal: RefusalRecord)               extends CallResult

// ─── Supported C0 function names (C0a) ───────────────────────────────────────

enum C0Function:
  case load_manifest
  case staff_floor
  case staff_ceiling
  case sweep
  case classify
  case check_render

object C0Function:
  def fromString(s: String): Option[C0Function] =
    C0Function.values.find(_.toString == s)
