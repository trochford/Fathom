# 0002. Python components reach the core through the API

**Status:** Accepted, 2026-12-15

## Context

Component Contracts v1 originally had every component call the core library inside its own process, pinning its version and fingerprint. A Scala core (0001) cannot be loaded into a Python process. Notebooks and data adapters are Python.

## Decision

- **JVM components** (engine runner, integrity gate, ledger service, publisher) call the core in process at one pinned version (C0).
- **Notebooks** call the core through the `fathom` command-line tool or the HTTP API in `fathom-core`.
- **Data adapters** call the `fathom-core` API to validate each core table against `schemas/core-tables/` before writing it. The core checks the tables again when it reads them (C7).
- The API is specified as contract **C0a**: it runs C0 functions and adds no rules; it is stateless, makes no outbound calls, and is reachable only inside F3.
- **Python types generated from the JSON Schema files are read-only.** Labelled values, claims and verdicts are built only inside the core.

## Consequences

- The `fathom-adapter` image needs no Java runtime, but `fathom-core` must be running whenever an adapter job runs.
- Callers using the tool or the API pin the `fathom-core` image digest instead of a library version.
- Tables reach the API by reference to a staged file on a mount both containers share, so the core still opens no files. If core tables move into the host's database, C0a's "Carries" term changes.

## Sources

Component Contracts v1, C0 and C0a; Repository Specification, "Boundaries with Python" and "Releases, containers and offline bundles".
