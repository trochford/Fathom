val scala3Version = "3.3.3"
val munitVersion  = "1.0.0"

ThisBuild / scalaVersion  := scala3Version
ThisBuild / organization  := "fathom"
ThisBuild / version       := "0.1.0-SNAPSHOT"

val commonSettings = Seq(
  scalacOptions ++= Seq(
    "-source:future",
    "-deprecation",
    "-feature",
    "-Werror",
  ),
  libraryDependencies ++= Seq(
    "org.scalameta" %% "munit" % munitVersion % Test,
  ),
)

// ── Governed modules (core/types, core/types-negative) ──────────────────────
// Changes require architect approval + ADR entry.

lazy val types = project
  .in(file("types"))
  .settings(commonSettings)

lazy val typesNegative = project
  .in(file("types-negative"))
  .settings(commonSettings)
  .dependsOn(types)

// ── Core business logic ──────────────────────────────────────────────────────

lazy val manifest = project
  .in(file("manifest"))
  .settings(commonSettings)
  .dependsOn(types)

lazy val ledger = project
  .in(file("ledger"))
  .settings(commonSettings)
  .dependsOn(types, manifest)

lazy val engineCollective = project
  .in(file("engine-collective"))
  .settings(commonSettings)
  .dependsOn(types, manifest, ledger)

lazy val engineIndividual = project
  .in(file("engine-individual"))
  .settings(commonSettings)
  .dependsOn(types, manifest, ledger)

lazy val interface = project
  .in(file("interface"))
  .settings(commonSettings)
  .dependsOn(types, engineCollective, engineIndividual)

lazy val sweep = project
  .in(file("sweep"))
  .settings(commonSettings)
  .dependsOn(types, manifest, engineCollective, engineIndividual, interface)

lazy val warnings = project
  .in(file("warnings"))
  .settings(commonSettings)
  .dependsOn(types, manifest, sweep)

lazy val framing = project
  .in(file("framing"))
  .settings(commonSettings)
  .dependsOn(types, manifest, ledger)

lazy val api = project
  .in(file("api"))
  .settings(commonSettings)
  .settings(
    // ADR-0009: PostgreSQL JDBC driver; approved with storage-backend decision.
    libraryDependencies += "org.postgresql" % "postgresql" % "42.7.3",
    // sbt-assembly: single fat JAR for Docker deployment.
    assembly / mainClass       := Some("fathom.api.Server"),
    assembly / assemblyJarName := "fathom-core.jar",
    assembly / assemblyMergeStrategy := {
      case PathList("META-INF", _*) => MergeStrategy.discard
      case x                         => MergeStrategy.defaultMergeStrategy(x)
    },
  )
  .dependsOn(
    types,
    manifest,
    ledger,
    engineCollective,
    engineIndividual,
    interface,
    sweep,
    warnings,
    framing,
  )

// ── Aggregate root ───────────────────────────────────────────────────────────

lazy val root = project
  .in(file("."))
  .aggregate(
    types,
    typesNegative,
    manifest,
    ledger,
    engineCollective,
    engineIndividual,
    interface,
    sweep,
    warnings,
    framing,
    api,
  )
  .settings(commonSettings)
