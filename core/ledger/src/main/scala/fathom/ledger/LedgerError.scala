package fathom.ledger

// ─── Typed ledger errors (C13–C15) ───────────────────────────────────────────

sealed trait LedgerError:
  def code: String
  def detail: String

/** Chain position is not consecutive (NF-5). */
final case class PositionGap(expected: Long, found: Long) extends LedgerError:
  val code   = "LEDGER_POSITION_GAP"
  val detail = s"Expected chain position $expected, found $found"

/** previousHash of incoming entry does not match last entry's entryHash (NF-5). */
final case class HashMismatch(position: Long, expected: String, found: String)
    extends LedgerError:
  val code   = "LEDGER_HASH_MISMATCH"
  val detail = s"Chain broken at position $position: expected hash $expected, found $found"

/** An entry's recorded entryHash does not match the recomputed hash (NF-5). */
final case class CorruptEntry(position: Long, entryId: String) extends LedgerError:
  val code   = "LEDGER_CORRUPT_ENTRY"
  val detail = s"Entry $entryId at position $position has an invalid hash"

/** A claim with this id is already registered. */
final case class DuplicateClaimId(claimId: String) extends LedgerError:
  val code   = "LEDGER_DUPLICATE_CLAIM"
  val detail = s"Claim '$claimId' is already registered"
