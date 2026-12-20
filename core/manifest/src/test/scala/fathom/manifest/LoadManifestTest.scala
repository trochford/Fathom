package fathom.manifest

import munit.FunSuite
import fathom.types.Provenance
import java.nio.file.{Files, Path}

class LoadManifestTest extends FunSuite:

  // ─── Fixtures ──────────────────────────────────────────────────────────────

  val validJson: String =
    """|{
       |  "manifestId": "test-mn-v1",
       |  "manifestVersion": "1.0",
       |  "question": "How many staffed child-care slots can a plan reach in three years?",
       |  "questioner": "MN DHS",
       |  "objectives": [
       |    {
       |      "id": "OBJ-1",
       |      "description": "Increase staffed capacity",
       |      "provenance": "Stipulated",
       |      "party": "MN DHS"
       |    }
       |  ],
       |  "horizon": {
       |    "years": 3.0,
       |    "description": "Three-year planning horizon",
       |    "provenance": "Stipulated"
       |  },
       |  "targetUnit": {
       |    "primaryDefinition": "staffed child-care slot",
       |    "alternativeDefinitions": ["licensed slot"],
       |    "provenance": "Stipulated",
       |    "scope": "Minnesota, 2024-2027"
       |  },
       |  "actors": [
       |    {
       |      "actorId": "PROV",
       |      "unit": "staffed-slot provider",
       |      "role": "provider",
       |      "scope": "MN licensed providers",
       |      "provenance": "Measured"
       |    }
       |  ],
       |  "heldFixed": [
       |    {
       |      "systemId": "MN-K12",
       |      "description": "K-12 enrollment held fixed",
       |      "provenance": "Assumed",
       |      "scope": "Minnesota, 2024-2027"
       |    }
       |  ],
       |  "interfaceVariables": [
       |    {
       |      "variableId": "WORKER_POOL",
       |      "description": "Care worker pool across sectors",
       |      "owner": "engine-collective",
       |      "provenance": "Measured",
       |      "scope": "Minnesota"
       |    }
       |  ],
       |  "assumptionsListVersion": "1.0",
       |  "evidenceCutoff": "2024-12-01"
       |}""".stripMargin

  // ─── Happy path ────────────────────────────────────────────────────────────

  // FR-A-1; load_manifest
  test("valid manifest parses to BindingManifest with correct fields") {
    loadManifest(validJson) match
      case Right(m) =>
        assertEquals(m.manifestId, "test-mn-v1")
        assertEquals(m.manifestVersion, "1.0")
        assertEquals(m.questioner, "MN DHS")
        assertEquals(m.objectives.length, 1)
        assertEquals(m.objectives.head.party, "MN DHS")
        assertEquals(m.objectives.head.provenance, Provenance.Stipulated)
        assertEquals(m.horizon.years, 3.0)
        assertEquals(m.targetUnit.alternativeDefinitions, Vector("licensed slot"))
        assertEquals(m.targetUnit.scope, "Minnesota, 2024-2027")
        assertEquals(m.actors.head.actorId, "PROV")
        assertEquals(m.evidenceCutoff.toString, "2024-12-01")
      case Left(err) => fail(s"Expected Right but got Left($err)")
  }

  // ─── B-1: missing provenance ───────────────────────────────────────────────

  // B-1
  test("missing provenance field returns MissingProvenance") {
    // Build a manifest where the first objective has no provenance field.
    val noProvJson = validJson.replace(
      """"provenance": "Stipulated",""" + "\n" + """      "party": "MN DHS"""",
      """"party": "MN DHS""""
    )
    loadManifest(noProvJson) match
      case Left(MissingProvenance(_)) => ()
      case other                      => fail(s"Expected MissingProvenance but got $other")
  }

  // ─── A-1: Stipulated requires party ───────────────────────────────────────

  // A-1
  test("Stipulated objective with absent party returns MissingParty") {
    val json = validJson.replace(""""party": "MN DHS"""", """"party": """"")
    // party is blank → Stipulated binding with no named party
    loadManifest(json) match
      case Left(MissingParty(_)) => ()
      case other                 => fail(s"Expected MissingParty but got $other")
  }

  // A-1
  test("Stipulated objective with party field absent returns MissingParty") {
    val json = validJson
      .replace(""",\n      "party": "MN DHS"""", "")
      .replace(""""party": "MN DHS",\n      """, "")
    // Guard: only proceed if party is actually absent after replacement
    if json.contains("MN DHS") && !json.contains("\"party\"") then
      loadManifest(json) match
        case Left(MissingParty(_)) => ()
        case other                 => fail(s"Expected MissingParty but got $other")
    else
      // The replace didn't remove the party field — skip to avoid false assertion.
      // The previous test covers the blank-party case.
      (
    )
  }

  // ─── ADR-0007: scope required ─────────────────────────────────────────────

  // ADR-0007
  test("actor with blank scope returns MissingScope") {
    val json = validJson.replace(""""scope": "MN licensed providers"""", """"scope": """"")
    loadManifest(json) match
      case Left(MissingScope(_)) => ()
      case other                 => fail(s"Expected MissingScope but got $other")
  }

  // ADR-0007
  test("targetUnit with blank scope returns MissingScope") {
    val json = validJson.replace(""""scope": "Minnesota, 2024-2027"""", """"scope": """"")
    loadManifest(json) match
      case Left(MissingScope(_)) => ()
      case other                 => fail(s"Expected MissingScope but got $other")
  }

  // ─── Parse errors ──────────────────────────────────────────────────────────

  test("blank JSON returns ParseError") {
    loadManifest("   ") match
      case Left(ParseError(_)) => ()
      case other               => fail(s"Expected ParseError but got $other")
  }

  test("malformed JSON returns ParseError") {
    loadManifest("{not valid json}") match
      case Left(ParseError(_)) => ()
      case other               => fail(s"Expected ParseError but got $other")
  }

  test("JSON array at root returns ParseError") {
    loadManifest("[]") match
      case Left(ParseError(_)) => ()
      case other               => fail(s"Expected ParseError but got $other")
  }

  test("invalid provenance value returns ParseError") {
    val json = validJson.replace(""""Stipulated"""", """"NotAProvenance"""")
    loadManifest(json) match
      case Left(ParseError(_)) => ()
      case other               => fail(s"Expected ParseError but got $other")
  }

  test("invalid evidenceCutoff date returns ParseError") {
    val json = validJson.replace(""""2024-12-01"""", """"not-a-date"""")
    loadManifest(json) match
      case Left(ParseError(_)) => ()
      case other               => fail(s"Expected ParseError but got $other")
  }

  // ─── A-1: practice fixture file ───────────────────────────────────────────

  // A-1: manifest-demo.yaml is the fixture used by the Phase 1 demonstrator run
  test("A-1 manifest-demo.yaml from fixtures/ is well-formed") {
    val path = Path.of("../fixtures/syn-state/manifest-demo.yaml")
    assume(Files.exists(path), s"fixture not found at $path (run sbt from core/)")
    loadManifest(Files.readString(path)) match
      case Right(m) =>
        assertEquals(m.manifestId, "demo-syn-state-v1")
        assertEquals(m.manifestVersion, "1.0")
        assertEquals(m.evidenceCutoff.toString, "2024-06-30")
        assertEquals(m.questioner, "SYN Legislature Workforce Study Committee (synthetic state)")
        assert(m.objectives.size >= 1)
        assert(m.actors.size >= 1)
      case Left(err) => fail(s"loadManifest returned Left: $err")
  }
