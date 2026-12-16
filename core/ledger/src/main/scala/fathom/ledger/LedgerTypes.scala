package fathom.ledger

import fathom.types.*

// ─── Evidence Status Ledger domain types ─────────────────────────────────────
// FR-G, NF-5, Contracts C13–C15

// ─── Ledger entry ─────────────────────────────────────────────────────────────

opaque type LedgerEntryId = String
object LedgerEntryId:
  def apply(s: String): LedgerEntryId = s

// Append-only ledger entry.
final case class LedgerEntry(
    entryId: LedgerEntryId,
    chainPosition: Long,                 // monotonically increasing; gap = missing entry
    previousHash: String,                // SHA-256 of previous entry's bytes
    entryHash: String,                   // SHA-256 of this entry's bytes
    gateSignature: String,               // gate's signature (NF-5, C13)
    policyVersion: String,               // the policy that approved this write
    requesterId: String,                 // who requested the write
    entryType: EntryType,
    payload: LedgerPayload,
    recordedAt: java.time.Instant)

enum EntryType:
  case ClaimProposed, ClaimApproved, ClaimRetracted
  case FramingSubmitted, FramingAdopted
  case DisputeOpened, DisputeResolved
  case RoutineRegistered, RoutineSuperseded
  case EventRecorded, PublicationSnapshot
  case CorrectionOf(correctedEntryId: LedgerEntryId)  // corrections are new entries

sealed trait LedgerPayload
final case class ClaimPayload(record: ClaimRecord)              extends LedgerPayload
final case class EventPayload(event: ChangeEvent)               extends LedgerPayload
final case class FramingPayload(party: String, framingId: String) extends LedgerPayload
case object EmptyPayload                                        extends LedgerPayload

// ─── Dependency graph ─────────────────────────────────────────────────────────
// FR-G-1: every claim traces to its measurements, rules, assumptions, accounts.

final case class ClaimDependencies(
    claimId: String,
    dependsOn: Vector[DependencyEdge])

sealed trait DependencyEdge
final case class DependsOnMeasurement(datasetId: String, fieldId: String)  extends DependencyEdge
final case class DependsOnRule(ruleDocId: String, ruleSection: String)     extends DependencyEdge
final case class DependsOnAssumption(assumptionId: String)                 extends DependencyEdge
final case class DependsOnAccount(accountId: String)                       extends DependencyEdge
final case class DependsOnClaim(claimId: String)                           extends DependencyEdge

// ─── Event subscription (FR-G-2) ─────────────────────────────────────────────

final case class ChangeEvent(
    eventId: String,
    eventType: EventType,
    sourceDatasetId: String,
    effectiveDate: java.time.LocalDate,
    description: String,
    provenance: Provenance)

enum EventType:
  case RatioAmendment     // staff-child ratio change
  case RateChange         // subsidy rate change
  case WageParityEvent    // wage parity policy enacted
  case NewProgram         // new program or instrument
  case FederalRequirement // new federal requirement
  case LayoutChange       // data layout version change (LAYO)
  case RuleDocUpdate      // rule document updated

// A claim subscribes to event types that could invalidate it (FR-G-2).
final case class EventSubscription(
    claimId: String,
    subscribedEvents: Set[EventType])

// When a subscribed event fires, claim validity moves to UnderReassessment.
// FR-G-3: warrant state and validity state are separate fields, never merged.
final case class ClaimRecord(
    claimId: String,
    warrantState: WarrantState,     // from fathom.types
    validityState: ValidityState,   // from fathom.types
    dependencies: ClaimDependencies,
    subscriptions: EventSubscription,
    evidenceCutoff: java.time.LocalDate,
    registeredAt: java.time.Instant)

// ─── Validity transitions (FR-G-3, G-4) ──────────────────────────────────────

enum ValidityChangeReason:
  case DependencyChanged
  case OutcomeOutsideSet
  case AnalysisError
  case ReviewDatePassed
  case EventSubscriptionFired(eventId: String)
