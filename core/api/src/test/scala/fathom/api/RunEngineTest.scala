package fathom.api

import munit.FunSuite
import fathom.types.*
import fathom.engine.collective.{staffCeiling, WorkerPool, WageProposal}
import fathom.manifest.loadManifest
import java.time.Instant
import java.nio.file.{Files, Path}

// Tests are named after the requirement or scenario they cover.
class RunEngineTest extends FunSuite:

  // Working directory when running via `sbt test` from core/ is core/.
  // The fixture is one level up at fixtures/syn-state/manifest-demo.yaml.
  private val MANIFEST_PATH = Path.of("../fixtures/syn-state/manifest-demo.yaml")
  private val JSON_SCALA_PATH =
    Path.of("api/src/main/scala/fathom/api/Json.scala")

  private lazy val manifestJson: String =
    Files.readString(MANIFEST_PATH)

  private lazy val runResult: RunResult =
    RunEngine.demoRunAt(manifestJson, Instant.EPOCH) match
      case Right(r)  => r
      case Left(err) => throw new AssertionError(s"RunEngine failed: $err")

  // ── A-1: fixture file is well-formed ────────────────────────────────────────

  // A-1: manifest-demo.yaml parses to a valid BindingManifest
  test("A-1 manifest-demo.yaml parses correctly with loadManifest") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH (run sbt from core/)")
    loadManifest(manifestJson) match
      case Right(m) =>
        assertEquals(m.manifestVersion, "1.0")
        assertEquals(m.questioner, "SYN Legislature Workforce Study Committee (synthetic state)")
        assertEquals(m.evidenceCutoff.toString, "2024-06-30")
        assert(m.objectives.nonEmpty, "manifest must have objectives")
        assert(m.actors.nonEmpty, "manifest must have actors")
      case Left(err) => fail(s"loadManifest returned Left: $err")
  }

  // ── S2: subsidy-only → Misses ────────────────────────────────────────────────

  // S2: staff floor computed from slot delta and ratio rules
  test("S2 staffFloor equals 1202 for delivery-01 inputs") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.floor.value, 1202)
  }

  // S2: staff ceiling at current wage trajectory = 16 net new workers 2020→2023
  test("S2 staffCeiling equals 16 for delivery-01 inputs") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assertEquals(runResult.ceiling.value, 16)
  }

  // S2: ceiling < floor → Misses
  test("S2 subsidy-only plan produces Misses verdict") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    runResult.sweepResult.verdict match
      case Misses(_, ub, t) =>
        assert(ub < t, s"upperBound $ub should be < target $t")
        assertEquals(ub.toInt, 16)
        assertEquals(t.toInt, 1202)
      case other => fail(s"expected Misses, got $other")
  }

  // S2: removing the worker source changes S_max (recheck trigger)
  test("S2 removing worker source reduces staffCeiling to 0") {
    val emptyPools    = Map.empty[String, WorkerPool]
    val historYears   = Set(2020, 2021, 2022, 2023, 2024)
    val subsidyWage   = WageProposal(14.78, "USD/hr", Provenance.Measured)
    val ceilingNoPool = staffCeiling(emptyPools, historYears, subsidyWage, 3)
    assertEquals(ceilingNoPool.value, 0)
    // Ceiling with the pool should be greater than zero
    val ceilingWithPool = staffCeiling(RunEngine.workerPools, historYears, subsidyWage, 3)
    assert(ceilingWithPool.value > 0, "ceiling with pool must be positive")
    assert(
      ceilingNoPool.value != ceilingWithPool.value,
      "removing worker source must change staffCeiling (S2 recheck)"
    )
  }

  // ── NF-1: provenance fields ──────────────────────────────────────────────────

  // NF-1: every output record carries the release tag, manifest version, data version
  test("NF-1 RunResult carries coreVersion, manifestVersion and dataVersion") {
    assume(Files.exists(MANIFEST_PATH), s"fixture not found at $MANIFEST_PATH")
    assert(runResult.coreVersion.nonEmpty, "coreVersion must be non-empty")
    assertEquals(runResult.manifestVersion, "1.0")
    assertEquals(runResult.dataVersion, RunEngine.DATA_VERSION)
    assert(runResult.syntheticFlag, "syntheticFlag must be true (DR-7)")
  }

  // ── Literal guard: no stale Phase 0 numbers in Json.scala ───────────────────

  // NF-1 / C16: computed values must not be hard-coded in the serialiser
  test("no stale snapshot literals in Json.scala source") {
    assume(
      Files.exists(JSON_SCALA_PATH),
      s"Json.scala not found at $JSON_SCALA_PATH (run sbt from core/)"
    )
    val src = Files.readString(JSON_SCALA_PATH)
    assert(!src.contains("1682"), "Json.scala must not contain stale hard-coded floor value 1682")
    assert(!src.contains("1247"), "Json.scala must not contain stale hard-coded ceiling value 1247")
  }
