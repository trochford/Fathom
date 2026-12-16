# 0008. Function names: snake_case in contracts, camelCase in Scala

**Status:** Accepted, 2026-12-15

## Decision

The contracts name functions in snake_case (`load_manifest`). The Scala code uses camelCase (`loadManifest`), and each function's doc comment carries its contract name so the traceability check can match code to contract. Names in the generated JSON Schema files and the API follow the contracts.

## Sources

Component Contracts v1, "Cross-cutting rules: Function names"; `core/CLAUDE.md`.
