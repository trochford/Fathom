# 0009. HTTP layer: Java built-in; database: PostgreSQL JDBC

**Status:** Accepted, 2026-12-16

## Context

`core/api` (C0a) needs two plumbing decisions before it can serve real requests:

1. **HTTP library.** The module already has handler functions for `/validate`, `/call`, and `/fingerprint`. They need a transport.
2. **Database driver.** The ratified storage-backend decision (see project decision log, 2026-12-16) requires a JDBC driver for `api` to write validated tables into PostgreSQL.

The root CLAUDE.md bans new dependencies unless a person approves them. The two decisions below constitute that approval.

## Decisions

**HTTP:** Use `com.sun.net.httpserver.HttpServer` from the JDK 17 standard library. No new artifact on the classpath. The `jdk.httpserver` module is accessible from the unnamed module under JDK 17 and is promoted to a supported public API in JDK 18 (JEP 408).

**JSON:** Hand-rolled serialiser/deserialiser for the two flat request shapes (`ValidateRequest`, `CallRequest`) and their responses. The shapes are fixed by contract C0a and do not need a general-purpose library.

**Database:** Add `org.postgresql:postgresql:42.7.3` to the `api` module only. No other module touches the JDBC driver. The connection URL, user, and password come from environment variables (`FATHOM_DB_URL`, `FATHOM_DB_USER`, `FATHOM_DB_PASS`); the core remains pure and stateless from the caller's perspective — the write side-effect is isolated in `Db.scala`.

## Consequences

- Zero new library dependencies for the HTTP and JSON layers.
- One new library dependency (`postgresql` JDBC) gated to the `api` module.
- The `api` module remains the only place that holds a database connection; no other module imports `java.sql`.
- Schema DDL is not yet generated (Phase 3, governed); actual `INSERT` paths in `Db.scala` are stubs until schemas exist.

## Sources

Component Contracts v1, C0a; ADR-0002 (Python reaches core through API); project decision log (storage backend = PostgreSQL, 2026-12-16); JEP 408.
