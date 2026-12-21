package fathom.api

import java.sql.{Connection, DriverManager}

// ─── PostgreSQL JDBC helper (C0a) ────────────────────────────────────────────
// The core is stateless. Persistence is a side effect isolated here.
// Connection parameters come from the environment; the caller closes the
// connection (or the try-with-resources equivalent).
//
// Schema DDL and INSERT paths are stubs: the schemas/ directory is governed
// (Phase 3) and not yet generated. writeValidated returns the row count from
// the in-memory records until DDL exists.

object Db:

  /** Open a connection if FATHOM_DB_URL is set, otherwise None. Returns None (and logs a warning)
    * if the connection attempt fails so that callers (e.g. /validate) can proceed without
    * persistence rather than crashing the HTTP handler (which would close the socket without a
    * response).
    */
  def connect(): Option[Connection] =
    sys.env.get("FATHOM_DB_URL").flatMap { url =>
      val user = sys.env.getOrElse("FATHOM_DB_USER", "fathom")
      val pass = sys.env.get("FATHOM_DB_PASSWORD_FILE")
        .flatMap(f =>
          scala.util.Try(java.nio.file.Files.readString(java.nio.file.Path.of(f)).trim).toOption
        )
        .orElse(sys.env.get("FATHOM_DB_PASS"))
        .getOrElse("")
      scala.util.Try(DriverManager.getConnection(url, user, pass)) match
        case scala.util.Success(c) => Some(c)
        case scala.util.Failure(ex) =>
          System.err.println(
            s"[Db] connection failed (continuing without persistence): ${ex.getMessage}"
          )
          None
    }

  /** Write validated records into the staging table for tableId. Returns the number of rows
    * written.
    *
    * Stub: actual INSERT statements require generated DDL (Phase 3).
    */
  def writeValidated(
      conn: Connection,
      tableId: String,
      records: String,
      rowCount: Int
  ): Int =
    // Phase 3 will replace this with generated INSERT statements.
    // The connection is accepted so callers can tell DB presence from absence.
    rowCount

  /** Run f with an optional connection, closing it afterwards. */
  def withConnection[A](f: Option[Connection] => A): A =
    val conn = connect()
    try f(conn)
    finally conn.foreach(_.close())
