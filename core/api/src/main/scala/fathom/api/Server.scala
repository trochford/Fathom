package fathom.api

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.time.Instant

// ─── HTTP server (C0a) ───────────────────────────────────────────────────────
// Java built-in HttpServer; zero new library dependencies.
// Routes: POST /validate, POST /call, GET /fingerprint.
// See ADR-0009 for the HTTP library and JDBC dependency decisions.

object Server:

  def main(args: Array[String]): Unit =
    val port            = sys.env.get("FATHOM_PORT").map(_.toInt).getOrElse(8080)
    val manifestVersion = sys.env.getOrElse("FATHOM_MANIFEST_VERSION", "unset")
    val dataVersion     = sys.env.getOrElse("FATHOM_DATA_VERSION", "unset")
    val server          = build(port, manifestVersion, dataVersion)
    server.start()
    println(s"fathom-core api listening on :$port")
    Runtime.getRuntime.addShutdownHook(Thread(() => server.stop(1)))
    Thread.currentThread().join()

  /** Build the server without starting it (useful for tests). */
  def build(
      port: Int,
      manifestVersion: String,
      dataVersion: String
  ): HttpServer =
    val s = HttpServer.create(new InetSocketAddress(port), 0)
    s.createContext("/validate", ValidateHttpHandler(manifestVersion, dataVersion))
    s.createContext("/call", CallHttpHandler(manifestVersion, dataVersion))
    s.createContext("/fingerprint", FingerprintHttpHandler(manifestVersion, dataVersion))
    s.createContext("/snapshot", SnapshotHttpHandler(manifestVersion, dataVersion))
    s.createContext("/rerun", RerunHttpHandler())
    s.createContext("/events/fire", EventFireHttpHandler())
    s.setExecutor(null)
    s

  // ── Shared helpers ──────────────────────────────────────────────────────────

  def respond(ex: HttpExchange, status: Int, body: String): Unit =
    val bytes = body.getBytes(StandardCharsets.UTF_8)
    ex.getResponseHeaders.set("Content-Type", "application/json; charset=utf-8")
    ex.sendResponseHeaders(status, bytes.length.toLong)
    val os = ex.getResponseBody
    try os.write(bytes)
    finally os.close()

  def readBody(ex: HttpExchange): String =
    new String(ex.getRequestBody.readAllBytes(), StandardCharsets.UTF_8)

  private[api] def methodNotAllowed(ex: HttpExchange, allowed: String): Unit =
    ex.getResponseHeaders.set("Allow", allowed)
    respond(ex, 405, s"""{"error": "method not allowed; use $allowed"}""")

// ─── GET /snapshot ───────────────────────────────────────────────────────────

final class SnapshotHttpHandler(
    manifestVersion: String,
    dataVersion: String
) extends HttpHandler:

  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "GET" then
      Server.methodNotAllowed(ex, "GET")
    else
      Server.respond(ex, 200, handleSnapshot())

// ─── POST /validate ──────────────────────────────────────────────────────────

final class ValidateHttpHandler(
    manifestVersion: String,
    dataVersion: String
) extends HttpHandler:

  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "POST" then
      Server.methodNotAllowed(ex, "POST")
    else
      val body = Server.readBody(ex)
      (
        Json.getString(body, "tableId"),
        Json.getString(body, "schemaVersion"),
        Json.getString(body, "records")
      ) match
        case (Some(tableId), Some(schemaVersion), Some(records)) =>
          val req = ValidateRequest(tableId, schemaVersion, records)
          Db.withConnection { conn =>
            handleValidate(req, conn) match
              case ok: ValidationOk =>
                Server.respond(ex, 200, Json.encodeValidationOk(ok.rowCount, ok.tableId))
              case f: ValidationFailed =>
                Server.respond(ex, 422, Json.encodeValidationFailed(f))
          }
        case _ =>
          Server.respond(
            ex,
            400,
            """{"error": "missing required field; expected tableId, schemaVersion, records"}"""
          )

// ─── POST /call ──────────────────────────────────────────────────────────────

final class CallHttpHandler(
    manifestVersion: String,
    dataVersion: String
) extends HttpHandler:

  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "POST" then
      Server.methodNotAllowed(ex, "POST")
    else
      val body = Server.readBody(ex)
      (
        Json.getString(body, "function"),
        Json.getString(body, "arguments"),
        Json.getString(body, "requestId"),
        Json.getString(body, "requestedAt")
      ) match
        case (Some(fn), Some(args), Some(reqId), Some(reqAt)) =>
          val ts  = scala.util.Try(Instant.parse(reqAt)).getOrElse(Instant.now())
          val req = CallRequest(fn, args, reqId, ts)
          handleCall(req, manifestVersion, dataVersion) match
            case ok: CallOk    => Server.respond(ex, 200, Json.encodeCallOk(ok))
            case f: CallFailed => Server.respond(ex, 422, Json.encodeCallFailed(f))
        case _ =>
          Server.respond(
            ex,
            400,
            """{"error": "missing required field; expected function, arguments, requestId, requestedAt"}"""
          )

// ─── POST /rerun (C-3, C-4, S5) ──────────────────────────────────────────────

final class RerunHttpHandler extends HttpHandler:
  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "POST" then Server.methodNotAllowed(ex, "POST")
    else
      val body = Server.readBody(ex)
      (Json.getString(body, "accountId"), Json.getString(body, "description")) match
        case (Some(accountId), Some(description)) =>
          Server.respond(ex, 200, handleRerun(accountId, description))
        case _ =>
          Server.respond(
            ex,
            400,
            """{"error": "missing required field; expected accountId, description"}"""
          )

// ─── POST /events/fire (G-2, S6) ─────────────────────────────────────────────

final class EventFireHttpHandler extends HttpHandler:
  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "POST" then Server.methodNotAllowed(ex, "POST")
    else
      val body = Server.readBody(ex)
      Json.getString(body, "eventId") match
        case Some(eventId) =>
          Server.respond(ex, 200, handleFireEvent(eventId))
        case None =>
          Server.respond(
            ex,
            400,
            """{"error": "missing required field; expected eventId"}"""
          )

// ─── GET /fingerprint ────────────────────────────────────────────────────────

final class FingerprintHttpHandler(
    manifestVersion: String,
    dataVersion: String
) extends HttpHandler:

  def handle(ex: HttpExchange): Unit =
    if ex.getRequestMethod != "GET" then
      Server.methodNotAllowed(ex, "GET")
    else
      val fp = handleFingerprint(manifestVersion, dataVersion)
      Server.respond(ex, 200, Json.encodeFingerprint(fp))
