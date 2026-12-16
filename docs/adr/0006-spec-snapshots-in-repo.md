# 0006. Commit read-only snapshots of the pinned specifications

**Status:** Accepted, 2026-12-15

## Context

The specifications are maintained in the Fathom project on claude.ai. Coding agents working in the repository cannot read that project. Two project files are named with an older revision number than the text they hold.

## Decision

- Each pinned specification is committed under `docs/spec/` as a read-only snapshot, with `docs/spec/VERSIONS.md` listing each file's revision, source, date and status.
- Snapshots carry their true revision numbers (SDF rev 3, BS rev 3, JWC rev 3), whatever the project file is named.
- PDFs are kept as the authoritative copy, with a text extraction beside each for searching.
- Documents cited by the specifications but not needed for the demonstrator (Regime Map, Cross-System Scope, Core and Rings, Strategic Summary) are listed in `VERSIONS.md` as left out on purpose.

## Consequences

- A specification change is made in the project first, then lands here as a replaced snapshot in a pull request with a decision record.
- Agents treat a conflict between code and a normative snapshot as something to report, not resolve.

## Sources

Repository Specification, "Directory layout".
