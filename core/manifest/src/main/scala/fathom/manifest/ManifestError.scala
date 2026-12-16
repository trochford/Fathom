package fathom.manifest

// Typed errors from loadManifest — C0 refusal record fields (Contracts, refusal record).
sealed trait ManifestError:
  def code: String
  def rule: String
  def detail: String

final case class MissingProvenance(field: String) extends ManifestError:
  val code   = "MANIFEST_MISSING_PROVENANCE"
  val rule   = "B-1"
  val detail = s"Binding '$field' has no provenance class"

final case class MissingParty(field: String) extends ManifestError:
  val code   = "MANIFEST_MISSING_PARTY"
  val rule   = "A-1"
  val detail = s"Stipulated binding '$field' has no named party"

final case class MissingScope(field: String) extends ManifestError:
  val code   = "MANIFEST_MISSING_SCOPE"
  val rule   = "ADR-0007"
  val detail = s"Binding '$field' has no scope (every binding must name scope)"

final case class ParseError(message: String) extends ManifestError:
  val code   = "MANIFEST_PARSE_ERROR"
  val rule   = "C0"
  val detail = message
