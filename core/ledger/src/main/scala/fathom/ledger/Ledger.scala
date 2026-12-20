package fathom.ledger

import fathom.types.{ValidityState, UnderReassessment}
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant

// ─── Evidence Status Ledger (FR-G, NF-5, C13–C15) ────────────────────────────
// Immutable append-only hash-chained ledger.
// All operations are pure: they return a new Ledger or an error.

final case class Ledger(
    entries: Vector[LedgerEntry],
    claimRecords: Map[String, ClaimRecord]
):

  def lastHash: String   = entries.lastOption.map(_.entryHash).getOrElse(Ledger.GENESIS_HASH)
  def nextPosition: Long = entries.length.toLong + 1L
  def size: Int          = entries.length

object Ledger:
  /** Sentinel previous-hash for the first entry. */
  val GENESIS_HASH: String = "0" * 64

  val empty: Ledger = Ledger(Vector.empty, Map.empty)

// ─── Hash computation (NF-5) ──────────────────────────────────────────────────
// The hash covers all entry fields except entryHash itself, using a
// pipe-delimited canonical encoding deterministic over the fixed scalar fields.
// NF-5: payload is included so content changes break the chain (defect 7 fix).

private def payloadCanonical(p: LedgerPayload): String = p match
  case ClaimPayload(r) =>
    s"claim:${r.claimId}|${r.warrantState}|${r.validityState}|${r.evidenceCutoff}|${r.registeredAt}"
  case EventPayload(ev) =>
    s"event:${ev.eventId}|${ev.eventType}|${ev.sourceDatasetId}|${ev.effectiveDate}"
  case FramingPayload(party, fid) => s"framing:$party|$fid"
  case EmptyPayload               => "empty"

def computeHash(e: LedgerEntry): String =
  val canonical = s"${e.entryId}|${e.chainPosition}|${e.previousHash}|" +
    s"${e.gateSignature}|${e.policyVersion}|${e.requesterId}|" +
    s"${e.entryType}|${payloadCanonical(e.payload)}|${e.recordedAt}"
  val md    = MessageDigest.getInstance("SHA-256")
  val bytes = md.digest(canonical.getBytes(StandardCharsets.UTF_8))
  bytes.map(b => "%02x".format(b & 0xff)).mkString

// ─── Entry factory ────────────────────────────────────────────────────────────
// Computes entryHash from the other fields; callers must supply previousHash
// (from ledger.lastHash) and chainPosition (from ledger.nextPosition).

def newEntry(
    entryId: LedgerEntryId,
    chainPosition: Long,
    previousHash: String,
    gateSignature: String,
    policyVersion: String,
    requesterId: String,
    entryType: EntryType,
    payload: LedgerPayload,
    recordedAt: Instant = Instant.now()
): LedgerEntry =
  val partial = LedgerEntry(
    entryId = entryId,
    chainPosition = chainPosition,
    previousHash = previousHash,
    entryHash = "", // placeholder; filled below
    gateSignature = gateSignature,
    policyVersion = policyVersion,
    requesterId = requesterId,
    entryType = entryType,
    payload = payload,
    recordedAt = recordedAt
  )
  partial.copy(entryHash = computeHash(partial))

// ─── appendEntry (C13) ────────────────────────────────────────────────────────
// Validates chain continuity and appends the entry.

def appendEntry(
    ledger: Ledger,
    entry: LedgerEntry
): Either[LedgerError, Ledger] =
  val expectedPosition = ledger.nextPosition
  if entry.chainPosition != expectedPosition then
    Left(PositionGap(expectedPosition, entry.chainPosition))
  else if entry.previousHash != ledger.lastHash then
    Left(HashMismatch(entry.chainPosition, ledger.lastHash, entry.previousHash))
  else
    Right(ledger.copy(entries = ledger.entries :+ entry))

// ─── registerClaim (C14) ─────────────────────────────────────────────────────
// Adds a ClaimRecord to the index; refuses duplicates.

def registerClaim(
    ledger: Ledger,
    record: ClaimRecord
): Either[LedgerError, Ledger] =
  if ledger.claimRecords.contains(record.claimId) then
    Left(DuplicateClaimId(record.claimId))
  else
    Right(ledger.copy(claimRecords = ledger.claimRecords + (record.claimId -> record)))

// ─── claimState (C14) ────────────────────────────────────────────────────────

def claimState(ledger: Ledger, claimId: String): Option[ClaimRecord] =
  ledger.claimRecords.get(claimId)

// ─── notifyEvent (C15, FR-G-2) ───────────────────────────────────────────────
// Fires an event: every claim subscribed to its type moves to UnderReassessment.
// FR-G-3: only validity state changes; warrant state is never touched.
// Returns (updated ledger, affected claimIds).

def notifyEvent(
    ledger: Ledger,
    event: ChangeEvent
): (Ledger, Vector[String]) =
  val affected = ledger.claimRecords.values
    .filter(_.subscriptions.subscribedEvents.contains(event.eventType))
    .map(_.claimId)
    .toVector
  val updated = affected.foldLeft(ledger.claimRecords) { (recs, claimId) =>
    recs.updatedWith(claimId)(_.map(_.copy(validityState = UnderReassessment)))
  }
  (ledger.copy(claimRecords = updated), affected)

// ─── verifyChain (NF-5) ──────────────────────────────────────────────────────
// Full chain verification: positions are consecutive, each entry's
// previousHash matches its predecessor's entryHash, and each stored
// entryHash matches the recomputed hash.

def verifyChain(ledger: Ledger): Either[LedgerError, Unit] =
  ledger.entries.zipWithIndex.foldLeft[Either[LedgerError, String]](
    Right(Ledger.GENESIS_HASH)
  ) {
    case (Left(err), _) => Left(err)
    case (Right(prevHash), (entry, i)) =>
      val expected = i.toLong + 1L
      if entry.chainPosition != expected then
        Left(PositionGap(expected, entry.chainPosition))
      else if entry.previousHash != prevHash then
        Left(HashMismatch(entry.chainPosition, prevHash, entry.previousHash))
      else
        val recomputed = computeHash(entry)
        if recomputed != entry.entryHash then
          Left(CorruptEntry(entry.chainPosition, entry.entryId.toString))
        else
          Right(entry.entryHash)
  }.map(_ => ())
