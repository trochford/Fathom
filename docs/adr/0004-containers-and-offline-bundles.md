# 0004. Deliver to hosts as signed containers with an offline bundle

**Status:** Accepted, 2026-12-15

## Context

The demonstrator should be able to run inside a host institution's secure environment without sending data out (NF-6). Every output must be reproducible from exact code (NF-1).

## Decision

- A release is a signed set of images: `fathom-core`, `fathom-adapter`, `fathom-views`, and later `fathom-estimation`.
- Every image: base pinned by digest, non-root, read-only filesystem, no outbound network at run time, data and secrets mounted at run time, with an SBOM, a vulnerability scan, a signature and a build provenance attestation.
- Release assets: `compose.yaml` referring to images by digest; an offline bundle (image tarballs, compose file, install runbook, checksums); fallback artifacts for hosts that refuse containers (a single JAR for the core, wheels for the adapter).
- Each minor release is rehearsed by installing from the offline bundle on a machine with no network.

## Consequences

- Outputs record the release tag, image digests, and the manifest and data versions.
- Views must not load fonts or anything else from the internet at run time. The view mocks in `docs/spec/view-mocks/` load Google Fonts; the built views must bundle their fonts.

## Sources

Repository Specification, "Releases, containers and offline bundles" and "Versioning and provenance"; requirements NF-1, NF-6.
