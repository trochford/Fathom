package fathom.manifest

import fathom.types.Provenance
import java.time.LocalDate

// ─── Minimal JSON parser for binding manifests ───────────────────────────────
// No external library. Schema is fixed by the binding manifest spec (FR-A-1).
// Private to the manifest package; callers use loadManifest.

// ── JSON value types ──────────────────────────────────────────────────────────

private sealed trait JValue
private final case class JStr(v: String)                   extends JValue
private final case class JNum(v: Double)                   extends JValue
private final case class JBool(v: Boolean)                 extends JValue
private case object JNull                                   extends JValue
private final case class JObj(fields: Map[String, JValue]) extends JValue
private final case class JArr(items: Vector[JValue])       extends JValue

// ── Recursive descent parser ──────────────────────────────────────────────────

private class JsonParser(input: String):
  private var pos: Int = 0

  private def skipWs(): Unit =
    while pos < input.length && input(pos).isWhitespace do pos += 1

  private def expect(c: Char): Unit =
    skipWs()
    if pos >= input.length then
      throw IllegalArgumentException(s"Expected '$c' but reached end of input at $pos")
    if input(pos) != c then
      throw IllegalArgumentException(
        s"Expected '$c' at position $pos, found '${input(pos)}'")
    pos += 1

  def parseValue(): JValue =
    skipWs()
    if pos >= input.length then
      throw IllegalArgumentException("Unexpected end of input")
    input(pos) match
      case '{'                        => parseObject()
      case '['                        => parseArray()
      case '"'                        => JStr(parseString())
      case 't'                        => parseLiteral("true"); JBool(true)
      case 'f'                        => parseLiteral("false"); JBool(false)
      case 'n'                        => parseLiteral("null"); JNull
      case c if c == '-' || c.isDigit => parseNumber()
      case c =>
        throw IllegalArgumentException(s"Unexpected character '$c' at position $pos")

  private def parseLiteral(lit: String): Unit =
    if !input.startsWith(lit, pos) then
      throw IllegalArgumentException(s"Expected literal '$lit' at position $pos")
    pos += lit.length

  private def parseObject(): JObj =
    expect('{')
    skipWs()
    if pos < input.length && input(pos) == '}' then
      pos += 1; JObj(Map.empty)
    else
      JObj(parseObjectFields(Map.empty))

  private def parseObjectFields(acc: Map[String, JValue]): Map[String, JValue] =
    skipWs()
    expect('"')
    val key   = parseStringContent()
    expect(':')
    val value = parseValue()
    val next  = acc + (key -> value)
    skipWs()
    if pos < input.length && input(pos) == ',' then
      pos += 1
      parseObjectFields(next)
    else
      expect('}')
      next

  private def parseArray(): JArr =
    expect('[')
    skipWs()
    if pos < input.length && input(pos) == ']' then
      pos += 1; JArr(Vector.empty)
    else
      JArr(parseArrayItems(Vector.empty))

  private def parseArrayItems(acc: Vector[JValue]): Vector[JValue] =
    val item = parseValue()
    val next = acc :+ item
    skipWs()
    if pos < input.length && input(pos) == ',' then
      pos += 1
      parseArrayItems(next)
    else
      expect(']')
      next

  private def parseString(): String =
    expect('"')
    parseStringContent()

  private def parseStringContent(): String =
    val sb = new StringBuilder
    while pos < input.length && input(pos) != '"' do
      if input(pos) == '\\' && pos + 1 < input.length then
        input(pos + 1) match
          case '"'  => sb += '"';  pos += 2
          case '\\' => sb += '\\'; pos += 2
          case '/'  => sb += '/';  pos += 2
          case 'n'  => sb += '\n'; pos += 2
          case 'r'  => sb += '\r'; pos += 2
          case 't'  => sb += '\t'; pos += 2
          case 'b'  => sb += '\b'; pos += 2
          case 'f'  => sb += '\f'; pos += 2
          case 'u' if pos + 5 < input.length =>
            val hex = input.substring(pos + 2, pos + 6)
            sb += Integer.parseInt(hex, 16).toChar
            pos += 6
          case c => sb += '\\'; sb += c; pos += 2
      else
        sb += input(pos)
        pos += 1
    if pos >= input.length then
      throw IllegalArgumentException("Unterminated string literal")
    pos += 1
    sb.toString

  private def parseNumber(): JNum =
    val start = pos
    if pos < input.length && input(pos) == '-' then pos += 1
    while pos < input.length && input(pos).isDigit do pos += 1
    if pos < input.length && input(pos) == '.' then
      pos += 1
      while pos < input.length && input(pos).isDigit do pos += 1
    if pos < input.length && (input(pos) == 'e' || input(pos) == 'E') then
      pos += 1
      if pos < input.length && (input(pos) == '+' || input(pos) == '-') then pos += 1
      while pos < input.length && input(pos).isDigit do pos += 1
    JNum(input.substring(start, pos).toDouble)

// ── Field extraction helpers ──────────────────────────────────────────────────

private def fStr(obj: JObj, key: String, path: String): Either[ManifestError, String] =
  obj.fields.get(key) match
    case Some(JStr(v)) => Right(v)
    case Some(_)       => Left(ParseError(s"$path.$key must be a string"))
    case None          => Left(ParseError(s"$path.$key is required"))

private def fDbl(obj: JObj, key: String, path: String): Either[ManifestError, Double] =
  obj.fields.get(key) match
    case Some(JNum(v)) => Right(v)
    case Some(_)       => Left(ParseError(s"$path.$key must be a number"))
    case None          => Left(ParseError(s"$path.$key is required"))

private def fObj(obj: JObj, key: String, path: String): Either[ManifestError, JObj] =
  obj.fields.get(key) match
    case Some(o: JObj) => Right(o)
    case Some(_)       => Left(ParseError(s"$path.$key must be an object"))
    case None          => Left(ParseError(s"$path.$key is required"))

private def fArr(obj: JObj, key: String, path: String): Either[ManifestError, Vector[JValue]] =
  obj.fields.get(key) match
    case Some(JArr(v)) => Right(v)
    case Some(_)       => Left(ParseError(s"$path.$key must be an array"))
    case None          => Left(ParseError(s"$path.$key is required"))

private def fStrArr(
    obj: JObj, key: String, path: String): Either[ManifestError, Vector[String]] =
  fArr(obj, key, path).flatMap { items =>
    items.zipWithIndex.foldLeft[Either[ManifestError, Vector[String]]](Right(Vector.empty)) {
      case (acc, (JStr(s), _)) => acc.map(_ :+ s)
      case (_, (_, i))         => Left(ParseError(s"$path.$key[$i] must be a string"))
    }
  }

// B-1: missing provenance field on any binding → MissingProvenance.
private def fProvenance(obj: JObj, path: String): Either[ManifestError, Provenance] =
  obj.fields.get("provenance") match
    case None          => Left(MissingProvenance(path))
    case Some(JStr(s)) =>
      Provenance.values.find(_.toString == s)
        .toRight(ParseError(s"$path.provenance: unknown value '$s'"))
    case Some(_)       => Left(ParseError(s"$path.provenance must be a string"))

// A-1: Stipulated binding must name a party.
private def fParty(
    obj: JObj, prov: Provenance, path: String): Either[ManifestError, String] =
  obj.fields.get("party") match
    case Some(JStr(s)) if !s.isBlank             => Right(s)
    case Some(JStr(_)) if prov == Provenance.Stipulated => Left(MissingParty(path))
    case Some(JStr(s))                           => Right(s)
    case None if prov == Provenance.Stipulated   => Left(MissingParty(path))
    case None                                    => Right("")
    case Some(_)                                 => Left(ParseError(s"$path.party must be a string"))

private def fDate(s: String, path: String): Either[ManifestError, LocalDate] =
  scala.util.Try(LocalDate.parse(s)).toEither
    .left.map(_ => ParseError(s"$path: '$s' is not a valid ISO date (YYYY-MM-DD)"))

// ── Sub-parsers for each binding type ─────────────────────────────────────────

private def parseObjective(v: JValue, path: String): Either[ManifestError, Objective] =
  v match
    case obj: JObj =>
      for
        id    <- fStr(obj, "id",          path)
        desc  <- fStr(obj, "description", path)
        prov  <- fProvenance(obj,          path)
        party <- fParty(obj, prov,         path)
      yield Objective(id, desc, prov, party)
    case _ => Left(ParseError(s"$path must be a JSON object"))

private def parseHorizon(obj: JObj, path: String): Either[ManifestError, Horizon] =
  for
    years <- fDbl(obj, "years",       path)
    desc  <- fStr(obj, "description", path)
    prov  <- fProvenance(obj,          path)
  yield Horizon(years, desc, prov)

private def parseTargetUnit(obj: JObj, path: String): Either[ManifestError, TargetUnit] =
  for
    primary  <- fStr(obj, "primaryDefinition",    path)
    alts     <- fStrArr(obj, "alternativeDefinitions", path)
    prov     <- fProvenance(obj,                   path)
    scope    <- fStr(obj, "scope",                path)
  yield TargetUnit(primary, alts, prov, scope)

private def parseActor(v: JValue, path: String): Either[ManifestError, ActorEntry] =
  v match
    case obj: JObj =>
      for
        id    <- fStr(obj, "actorId",  path)
        unit  <- fStr(obj, "unit",     path)
        role  <- fStr(obj, "role",     path)
        scope <- fStr(obj, "scope",    path)
        prov  <- fProvenance(obj,       path)
      yield ActorEntry(id, unit, role, scope, prov)
    case _ => Left(ParseError(s"$path must be a JSON object"))

private def parseHeldFixed(v: JValue, path: String): Either[ManifestError, HeldFixed] =
  v match
    case obj: JObj =>
      for
        id    <- fStr(obj, "systemId",    path)
        desc  <- fStr(obj, "description", path)
        prov  <- fProvenance(obj,          path)
        scope <- fStr(obj, "scope",       path)
      yield HeldFixed(id, desc, prov, scope)
    case _ => Left(ParseError(s"$path must be a JSON object"))

private def parseInterfaceVariable(
    v: JValue, path: String): Either[ManifestError, InterfaceVariable] =
  v match
    case obj: JObj =>
      for
        id    <- fStr(obj, "variableId",  path)
        desc  <- fStr(obj, "description", path)
        owner <- fStr(obj, "owner",       path)
        prov  <- fProvenance(obj,          path)
        scope <- fStr(obj, "scope",       path)
      yield InterfaceVariable(id, desc, owner, prov, scope)
    case _ => Left(ParseError(s"$path must be a JSON object"))

// ── parseObjArray: parse a homogeneous array of objects ───────────────────────

private def parseObjArray[A](
    root: JObj, key: String,
    parser: (JValue, String) => Either[ManifestError, A]): Either[ManifestError, Vector[A]] =
  fArr(root, key, "root").flatMap { items =>
    items.zipWithIndex.foldLeft[Either[ManifestError, Vector[A]]](Right(Vector.empty)) {
      case (acc, (item, i)) => acc.flatMap(as => parser(item, s"$key[$i]").map(as :+ _))
    }
  }

// ── Top-level manifest parser ─────────────────────────────────────────────────

private[manifest] def parseManifest(root: JObj): Either[ManifestError, BindingManifest] =
  for
    mId       <- fStr(root, "manifestId",           "root")
    mVer      <- fStr(root, "manifestVersion",      "root")
    question  <- fStr(root, "question",             "root")
    questioner<- fStr(root, "questioner",           "root")
    objs      <- parseObjArray(root, "objectives",  parseObjective)
    hzObj     <- fObj(root, "horizon",              "root")
    horizon   <- parseHorizon(hzObj,                "horizon")
    tuObj     <- fObj(root, "targetUnit",           "root")
    tu        <- parseTargetUnit(tuObj,             "targetUnit")
    acts      <- parseObjArray(root, "actors",      parseActor)
    hf        <- parseObjArray(root, "heldFixed",   parseHeldFixed)
    ivs       <- parseObjArray(root, "interfaceVariables", parseInterfaceVariable)
    asmV      <- fStr(root, "assumptionsListVersion","root")
    cutStr    <- fStr(root, "evidenceCutoff",       "root")
    cutoff    <- fDate(cutStr,                      "evidenceCutoff")
  yield BindingManifest(mId, mVer, question, questioner, objs, horizon, tu,
                        acts, hf, ivs, asmV, cutoff)

// ── Entry point: parse JSON string into JValue ────────────────────────────────

private[manifest] def parseJson(json: String): Either[ManifestError, JValue] =
  scala.util.Try(JsonParser(json).parseValue()).toEither
    .left.map(e => ParseError(s"JSON parse error: ${e.getMessage}"))
