package fathom.ledger

import munit.FunSuite
import fathom.types.{
  Provenance,
  WarrantState,
  ValidityState,
  Current,
  UnderReassessment,
  AccountingExcluded
}
import java.time.{Instant, LocalDate}

class LedgerTest extends FunSuite:

  // ─── Fixtures ──────────────────────────────────────────────────────────────

  def makeEntry(ledger: Ledger, requesterId: String = "test"): LedgerEntry =
    newEntry(
      entryId = LedgerEntryId(s"E${ledger.nextPosition}"),
      chainPosition = ledger.nextPosition,
      previousHash = ledger.lastHash,
      gateSignature = "sig-test",
      policyVersion = "v1",
      requesterId = requesterId,
      entryType = EntryType.EventRecorded,
      payload = EmptyPayload
    )

  def makeClaimRecord(claimId: String): ClaimRecord =
    ClaimRecord(
      claimId = claimId,
      warrantState = AccountingExcluded,
      validityState = Current,
      dependencies = ClaimDependencies(claimId, Vector.empty),
      subscriptions = EventSubscription(claimId, Set(EventType.RatioAmendment)),
      evidenceCutoff = LocalDate.of(2024, 12, 1),
      registeredAt = Instant.EPOCH
    )

  // ─── appendEntry / chain ───────────────────────────────────────────────────

  // NF-3, NF-5; C13
  test("empty ledger accepts first entry with genesis previous-hash") {
    val e = makeEntry(Ledger.empty)
    appendEntry(Ledger.empty, e) match
      case Right(l)  => assertEquals(l.size, 1)
      case Left(err) => fail(s"Unexpected error: $err")
  }

  // NF-5
  test("second entry chains correctly") {
    val e1 = makeEntry(Ledger.empty)
    val l1 = appendEntry(Ledger.empty, e1).getOrElse(fail("first append failed"))
    val e2 = makeEntry(l1)
    appendEntry(l1, e2) match
      case Right(l2) => assertEquals(l2.size, 2)
      case Left(err) => fail(s"Unexpected error: $err")
  }

  // NF-5
  test("wrong position returns PositionGap") {
    val e = makeEntry(Ledger.empty).copy(chainPosition = 99L)
    appendEntry(Ledger.empty, e) match
      case Left(PositionGap(1L, 99L)) => ()
      case other                      => fail(s"Expected PositionGap but got $other")
  }

  // NF-5
  test("wrong previousHash returns HashMismatch") {
    val e = makeEntry(Ledger.empty).copy(previousHash = "badhash")
    appendEntry(Ledger.empty, e) match
      case Left(HashMismatch(1L, _, "badhash")) => ()
      case other                                => fail(s"Expected HashMismatch but got $other")
  }

  // ─── verifyChain ───────────────────────────────────────────────────────────

  // NF-5
  test("verifyChain on empty ledger returns Right") {
    assertEquals(verifyChain(Ledger.empty), Right(()))
  }

  // NF-5
  test("verifyChain on valid chain returns Right") {
    val e1 = makeEntry(Ledger.empty)
    val l1 = appendEntry(Ledger.empty, e1).getOrElse(fail("append 1 failed"))
    val e2 = makeEntry(l1)
    val l2 = appendEntry(l1, e2).getOrElse(fail("append 2 failed"))
    assertEquals(verifyChain(l2), Right(()))
  }

  // NF-5
  test("verifyChain detects corrupted entryHash") {
    val e1        = makeEntry(Ledger.empty)
    val l1        = appendEntry(Ledger.empty, e1).getOrElse(fail("append failed"))
    val corrupted = l1.copy(entries = l1.entries.map(_.copy(entryHash = "0" * 64)))
    verifyChain(corrupted) match
      case Left(CorruptEntry(1L, _)) => ()
      case other                     => fail(s"Expected CorruptEntry but got $other")
  }

  // ─── registerClaim / claimState ───────────────────────────────────────────

  // B-2, C14; FR-G-1
  test("registerClaim stores claim; claimState retrieves it") {
    val cr = makeClaimRecord("CLM-001")
    val l  = registerClaim(Ledger.empty, cr).getOrElse(fail("register failed"))
    assertEquals(claimState(l, "CLM-001").map(_.claimId), Some("CLM-001"))
    assertEquals(claimState(l, "CLM-001").map(_.validityState), Some(Current))
  }

  test("registerClaim refuses duplicate claimId") {
    val cr = makeClaimRecord("CLM-001")
    val l  = registerClaim(Ledger.empty, cr).getOrElse(fail("first register failed"))
    registerClaim(l, cr) match
      case Left(DuplicateClaimId("CLM-001")) => ()
      case other                             => fail(s"Expected DuplicateClaimId but got $other")
  }

  // ─── notifyEvent ──────────────────────────────────────────────────────────

  // C15; FR-G-2; FR-G-3
  test("notifyEvent moves subscribed claims to UnderReassessment") {
    val cr = makeClaimRecord("CLM-002") // subscribed to RatioAmendment
    val l1 = registerClaim(Ledger.empty, cr).getOrElse(fail("register failed"))
    val event = ChangeEvent(
      eventId = "EVT-01",
      eventType = EventType.RatioAmendment,
      sourceDatasetId = "SYN_RULE_RATIO",
      effectiveDate = LocalDate.of(2024, 1, 1),
      description = "Ratio rule update",
      provenance = Provenance.Measured
    )
    val (l2, affected) = notifyEvent(l1, event)
    assertEquals(affected, Vector("CLM-002"))
    assertEquals(claimState(l2, "CLM-002").map(_.validityState), Some(UnderReassessment))
  }

  // FR-G-3: warrant state must not change when event fires
  test("notifyEvent does not change warrant state (FR-G-3)") {
    val cr = makeClaimRecord("CLM-003")
    val l1 = registerClaim(Ledger.empty, cr).getOrElse(fail("register failed"))
    val event = ChangeEvent(
      eventId = "EVT-02",
      eventType = EventType.RatioAmendment,
      sourceDatasetId = "SYN_RULE_RATIO",
      effectiveDate = LocalDate.of(2024, 1, 1),
      description = "Another ratio update",
      provenance = Provenance.Measured
    )
    val (l2, _) = notifyEvent(l1, event)
    assertEquals(
      claimState(l2, "CLM-003").map(_.warrantState),
      Some(AccountingExcluded: WarrantState)
    )
  }

  // NF-5: payload must be in hash so content changes break the chain
  test("NF-5 payload mutation breaks the chain") {
    val e1 = makeEntry(Ledger.empty)
    val l1 = appendEntry(Ledger.empty, e1).getOrElse(fail("append failed"))
    // Build a second entry with a different payload; its hash should differ from EmptyPayload.
    val e1WithPayload = newEntry(
      entryId = LedgerEntryId("E1"),
      chainPosition = 1L,
      previousHash = Ledger.GENESIS_HASH,
      gateSignature = "sig-test",
      policyVersion = "v1",
      requesterId = "test",
      entryType = EntryType.EventRecorded,
      payload = FramingPayload("party-a", "FR-001")
    )
    assertNotEquals(
      e1.entryHash,
      e1WithPayload.entryHash,
      "entries with different payloads must have different hashes"
    )
    // Swapping payload after the fact breaks verifyChain.
    val tampered = l1.copy(entries =
      l1.entries.map(
        _.copy(payload = FramingPayload("party-a", "FR-001"))
      )
    )
    verifyChain(tampered) match
      case Left(CorruptEntry(1L, _)) => ()
      case other => fail(s"Expected CorruptEntry after payload mutation, got $other")
  }

  // C15
  test("notifyEvent leaves unsubscribed claims unchanged") {
    val cr = makeClaimRecord("CLM-004") // subscribed only to RatioAmendment
    val l1 = registerClaim(Ledger.empty, cr).getOrElse(fail("register failed"))
    val event = ChangeEvent(
      eventId = "EVT-03",
      eventType = EventType.RateChange, // different type
      sourceDatasetId = "SYN_RULE_DOC",
      effectiveDate = LocalDate.of(2024, 1, 1),
      description = "Rate change",
      provenance = Provenance.Measured
    )
    val (l2, affected) = notifyEvent(l1, event)
    assertEquals(affected, Vector.empty[String])
    assertEquals(claimState(l2, "CLM-004").map(_.validityState), Some(Current))
  }
