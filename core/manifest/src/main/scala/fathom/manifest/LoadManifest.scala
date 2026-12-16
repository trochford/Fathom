package fathom.manifest

import fathom.types.*

// ─── load_manifest (C0) ───────────────────────────────────────────────────────
// FR-A-1; contract `load_manifest` in C0.
// The core is pure: the caller reads the file and passes its content as a String.
//
// Refuses if:
//   - any binding lacks a provenance class (B-1)
//   - a stipulated value has no named party (A-1)
//   - any binding has no scope (ADR-0007)

/** load_manifest (C0 contract name: `load_manifest`).
  *
  * Parse and validate a binding manifest from its JSON string.
  * Returns the parsed BindingManifest or the first ManifestError.
  * Does not open files or make network calls.
  *
  * JSON parsing body is pending a JSON library dependency approved by
  * the architect (see Phase 2a note in the plan).
  */
def loadManifest(json: String): Either[ManifestError, BindingManifest] = ???

// ─── Validation rules (pure, no I/O) ─────────────────────────────────────────

private[manifest] def validateManifest(
    m: BindingManifest): Either[ManifestError, BindingManifest] =
  for
    _ <- validateTargetUnit(m.targetUnit)
    _ <- validateActors(m.actors)
    _ <- validateHeldFixed(m.heldFixed)
    _ <- validateInterfaceVariables(m.interfaceVariables)
  yield m

private def validateTargetUnit(t: TargetUnit): Either[ManifestError, Unit] =
  if t.scope.isBlank then Left(MissingScope("targetUnit"))
  else Right(())

private def validateActors(actors: Vector[ActorEntry]): Either[ManifestError, Unit] =
  actors.foldLeft[Either[ManifestError, Unit]](Right(())) { (acc, a) =>
    acc.flatMap { _ =>
      if a.scope.isBlank then Left(MissingScope(s"actor:${a.actorId}"))
      else Right(())
    }
  }

private def validateHeldFixed(hf: Vector[HeldFixed]): Either[ManifestError, Unit] =
  hf.foldLeft[Either[ManifestError, Unit]](Right(())) { (acc, h) =>
    acc.flatMap { _ =>
      if h.scope.isBlank then Left(MissingScope(s"heldFixed:${h.systemId}"))
      else Right(())
    }
  }

private def validateInterfaceVariables(
    ivs: Vector[InterfaceVariable]): Either[ManifestError, Unit] =
  ivs.foldLeft[Either[ManifestError, Unit]](Right(())) { (acc, iv) =>
    acc.flatMap { _ =>
      if iv.scope.isBlank then Left(MissingScope(s"interfaceVariable:${iv.variableId}"))
      else Right(())
    }
  }
