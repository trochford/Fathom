package fathom.api

import fathom.types.*
import fathom.framing.{checkRender, RenderViolation}
import java.sql.Connection
import java.nio.file.{Files, Path}

// ─── Core API — dispatch and validation logic (C0a) ──────────────────────────
// HTTP transport: Server.scala (Java built-in HttpServer, ADR-0009).
// JSON utilities: Json.scala (hand-rolled, no external library).

val CORE_VERSION = "0.1.0-SNAPSHOT"

def currentFingerprint(manifestVersion: String, dataVersion: String): Fingerprint =
  Fingerprint(
    releaseTag = CORE_VERSION,
    imageDigest = "sha256:0000000000000000000000000000000000000000000000000000000000000000",
    manifestVersion = manifestVersion,
    dataVersion = dataVersion,
    recordedAt = java.time.Instant.now()
  )

// ─── /validate (C7: core checks every table on reading) ───────────────────────

def handleValidate(
    req: ValidateRequest,
    conn: Option[Connection] = None
): ValidationResult =
  if req.tableId.isBlank then
    ValidationFailed(
      tableId = req.tableId,
      violations = Vector("tableId must not be blank"),
      refusal = refusal(
        code = "MISSING_TABLE_ID",
        contract = "C7",
        rule = "schema-version-required",
        detail = "tableId was blank",
        where = "request.tableId",
        retryable = true,
        requestId = ""
      )
    )
  else if req.schemaVersion.isBlank then
    ValidationFailed(
      tableId = req.tableId,
      violations = Vector("schemaVersion must not be blank"),
      refusal = refusal(
        code = "MISSING_SCHEMA_VERSION",
        contract = "C7",
        rule = "schema-version-required",
        detail = "schemaVersion was blank",
        where = "request.schemaVersion",
        retryable = true,
        requestId = ""
      )
    )
  else
    Json.checkSynFlag(req.records) match
      case Some(msg) =>
        ValidationFailed(
          tableId = req.tableId,
          violations = Vector(msg),
          refusal = refusal(
            code = "DR7_VIOLATION",
            contract = "C7",
            rule = "syn-flag-required",
            detail = msg,
            where = "request.records",
            retryable = false,
            requestId = ""
          )
        )
      case None =>
        val rowCount = Json.countRecords(req.records)
        conn.foreach(c => Db.writeValidated(c, req.tableId, req.records, rowCount))
        ValidationOk(rowCount = rowCount, tableId = req.tableId)

// ─── /call ────────────────────────────────────────────────────────────────────

def handleCall(
    req: CallRequest,
    manifestVersion: String,
    dataVersion: String
): CallResult =
  C0Function.fromString(req.function) match
    case None =>
      CallFailed(refusal(
        code = "UNSUPPORTED_FUNCTION",
        contract = "C0a",
        rule = "supported-functions-only",
        detail = s"Function '${req.function}' is not a C0 function.",
        where = "request.function",
        retryable = false,
        requestId = req.requestId
      ))
    case Some(fn) =>
      // Dispatch is a stub; actual implementation requires JSON parsing (library TBD).
      // Each branch returns CallFailed with a typed "not yet implemented" refusal.
      CallFailed(refusal(
        code = "NOT_YET_IMPLEMENTED",
        contract = "C0a",
        rule = "implementation-pending",
        detail = s"Function '${fn}' dispatch pending JSON library approval.",
        where = "request.function",
        retryable = true,
        requestId = req.requestId
      ))

// ─── /fingerprint ─────────────────────────────────────────────────────────────

def handleFingerprint(manifestVersion: String, dataVersion: String): Fingerprint =
  currentFingerprint(manifestVersion, dataVersion)

// ─── /snapshot — live S2 run (subsidy-only → Misses) (C16) ───────────────────

def handleSnapshot(): String =
  val manifestPath = sys.env.getOrElse(
    "FATHOM_MANIFEST_PATH",
    "../fixtures/syn-state/manifest-demo.yaml"
  )
  scala.util.Try(Files.readString(Path.of(manifestPath))) match
    case scala.util.Failure(ex) =>
      Json.encodeRefusal(refusal(
        code = "MANIFEST_NOT_FOUND",
        contract = "C0a",
        rule = "manifest-required",
        detail = s"Cannot read manifest at $manifestPath: ${ex.getMessage}",
        where = "FATHOM_MANIFEST_PATH",
        retryable = true,
        requestId = ""
      ))
    case scala.util.Success(manifestJson) =>
      val fixturesDir = Path.of(manifestPath).getParent
      val researchJson = scala.util.Try(
        Files.readString(fixturesDir.resolve("research-opportunities.yaml"))
      ).getOrElse("{}")
      val framingJson =
        scala.util.Try(Files.readString(fixturesDir.resolve("framing-register.yaml"))).getOrElse("")
      RunEngine.demoRun(manifestJson, researchJson, framingJson) match
        case Left(err) =>
          Json.encodeRefusal(refusal(
            code = "MANIFEST_INVALID",
            contract = "C0a",
            rule = "manifest-valid",
            detail = err,
            where = "manifest",
            retryable = false,
            requestId = ""
          ))
        case Right(result) =>
          Json.encodeRunResult(result)

// ─── /rerun — C-3, C-4, S5: rerun with an analyst-added account ──────────────

def handleRerun(accountId: String, description: String): String =
  val manifestPath = sys.env.getOrElse(
    "FATHOM_MANIFEST_PATH",
    "../fixtures/syn-state/manifest-demo.yaml"
  )
  scala.util.Try(Files.readString(Path.of(manifestPath))) match
    case scala.util.Failure(ex) =>
      Json.encodeRefusal(refusal(
        code = "MANIFEST_NOT_FOUND",
        contract = "C0a",
        rule = "manifest-required",
        detail = s"Cannot read manifest: ${ex.getMessage}",
        where = "FATHOM_MANIFEST_PATH",
        retryable = true,
        requestId = ""
      ))
    case scala.util.Success(manifestJson) =>
      RunEngine.rerunWithAccount(manifestJson, accountId, description) match
        case Left(err) =>
          Json.encodeRefusal(refusal(
            code = "RERUN_FAILED",
            contract = "C0a",
            rule = "rerun-valid",
            detail = err,
            where = "accountId",
            retryable = false,
            requestId = ""
          ))
        case Right(result) =>
          Json.encodeRerunResult(result)

// ─── /events/fire — G-2, S6: fire a change event from SYN_CHG_EVENT.txt ──────

def handleFireEvent(eventId: String): String =
  val manifestPath = sys.env.getOrElse(
    "FATHOM_MANIFEST_PATH",
    "../fixtures/syn-state/manifest-demo.yaml"
  )
  scala.util.Try(Files.readString(Path.of(manifestPath))) match
    case scala.util.Failure(ex) =>
      Json.encodeRefusal(refusal(
        code = "MANIFEST_NOT_FOUND",
        contract = "C0a",
        rule = "manifest-required",
        detail = s"Cannot read manifest: ${ex.getMessage}",
        where = "FATHOM_MANIFEST_PATH",
        retryable = true,
        requestId = ""
      ))
    case scala.util.Success(manifestJson) =>
      RunEngine.fireEvent(manifestJson, eventId) match
        case Left(err) =>
          Json.encodeRefusal(refusal(
            code = "UNKNOWN_EVENT",
            contract = "C0a",
            rule = "known-event-id",
            detail = err,
            where = "eventId",
            retryable = false,
            requestId = ""
          ))
        case Right(result) =>
          Json.encodeEventFireResult(result)

// ─── Refusal record factory (private) ─────────────────────────────────────────

private def refusal(
    code: String,
    contract: String,
    rule: String,
    detail: String,
    where: String,
    retryable: Boolean,
    requestId: String
): RefusalRecord =
  RefusalRecord(
    code = code,
    contract = contract,
    rule = rule,
    detail = detail,
    where = where,
    retryable = retryable,
    requestId = requestId,
    refusedAt = java.time.Instant.now()
  )
