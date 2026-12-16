package fathom.manifest

import fathom.types.*

// ─── Binding manifest domain types ───────────────────────────────────────────
// FR-A-1: question, objective set, decision horizon, target unit, actor set,
// held-fixed systems, interface variables — all with provenance.

final case class Objective(
    id: String,
    description: String,
    provenance: Provenance,
    party: String)             // named party; every objective is stipulated

final case class Horizon(
    years: Double,
    description: String,
    provenance: Provenance)

final case class TargetUnit(
    primaryDefinition: String,
    alternativeDefinitions: Vector[String],  // A-2: alternatives must be listed
    provenance: Provenance,
    scope: String)                           // ADR-0007: every binding names scope

final case class ActorEntry(
    actorId: String,
    unit: String,              // unit declaration (CBS §12.1)
    role: String,
    scope: String,
    provenance: Provenance)

final case class HeldFixed(
    systemId: String,
    description: String,
    provenance: Provenance,
    scope: String)

final case class InterfaceVariable(
    variableId: String,
    description: String,
    owner: String,             // which engine "owns" this variable (CBS §12.1)
    provenance: Provenance,
    scope: String)

final case class BindingManifest(
    manifestId: String,
    manifestVersion: String,
    question: String,
    questioner: String,        // named party (A-1)
    objectives: Vector[Objective],
    horizon: Horizon,
    targetUnit: TargetUnit,
    actors: Vector[ActorEntry],
    heldFixed: Vector[HeldFixed],
    interfaceVariables: Vector[InterfaceVariable],
    assumptionsListVersion: String,
    evidenceCutoff: java.time.LocalDate)
