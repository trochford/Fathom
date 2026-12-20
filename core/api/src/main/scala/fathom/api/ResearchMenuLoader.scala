package fathom.api

// ─── Research opportunity fixture loader (H-1, H-2, H-3, S9) ────────────────
// Parses fixtures/syn-state/research-opportunities.yaml (JSON content).
// No external library — hand-rolled descent parser, same approach as ManifestJson.
// Called from RunEngine; callers pass the file content as a string (C0: core is pure).

object ResearchMenuLoader:

  // ── JSON value types ────────────────────────────────────────────────────────

  private sealed trait JV
  private final case class JVStr(v: String)               extends JV
  private final case class JVNum(v: Double)               extends JV
  private final case class JVBool(v: Boolean)             extends JV
  private case object JVNull                              extends JV
  private final case class JVObj(fields: Map[String, JV]) extends JV
  private final case class JVArr(items: Vector[JV])       extends JV

  // ── Entry point ─────────────────────────────────────────────────────────────

  def load(json: String, ratifiedBy: String = "PENDING"): Vector[ResearchMenuEntry] =
    if json.isBlank then Vector.empty
    else
      try
        val p     = new RmParser(json)
        val root  = p.parseValue()
        val items = getArr(root, "opportunities")
        items.map(parseEntry(_, ratifiedBy))
      catch
        case e: Exception =>
          throw IllegalArgumentException(s"ResearchMenuLoader: ${e.getMessage}", e)

  // ── Entry parser ────────────────────────────────────────────────────────────

  private def parseEntry(v: JV, defaultRatifiedBy: String): ResearchMenuEntry =
    val o      = asObj(v)
    val vcm    = getArr(o.getOrElse("verdicsCouldMove", JVArr(Vector.empty)), "").map(parseMove)
    val costLo = getOptNum(o, "indicativeCostLowUsd")
    val costHi = getOptNum(o, "indicativeCostHighUsd")
    val costRange: Option[String] =
      for
        lo <- costLo
        hi <- costHi
      yield formatCost(lo, hi)
    ResearchMenuEntry(
      id = getStr(o, "id"),
      rank = getInt(o, "rank"),
      awarenessOrFit = getOptStr(o, "awarenessOrFit"),
      concept = getStr(o, "concept"),
      question = getStr(o, "question"),
      discriminatingDesign = getStr(o, "discriminatingDesign"),
      indicativeCostRange = costRange,
      durationMonths = getInt(o, "durationMonths"),
      isMeasurementGap = getBool(o, "isMeasurementGap"),
      verdicsCouldMove = vcm,
      linkedClaimIds = getStrArr(o.getOrElse("linkedClaimIds", JVArr(Vector.empty))),
      ratifiedBy = defaultRatifiedBy
    )

  private def parseMove(v: JV): VerdictMove =
    val o = asObj(v)
    VerdictMove(
      planId = getStr(o, "planId"),
      from = getStr(o, "from"),
      to = getStr(o, "to"),
      condition = getStr(o, "condition")
    )

  private def formatCost(lo: Double, hi: Double): String =
    def fmt(n: Double): String =
      if n >= 1_000_000.0 then f"$$${n / 1_000_000.0}%.1fM"
      else f"$$${n / 1_000.0}%.0fk"
    s"${fmt(lo)}–${fmt(hi)}"

  // ── Field helpers ────────────────────────────────────────────────────────────

  private def asObj(v: JV): Map[String, JV] = v match
    case JVObj(m) => m
    case _        => throw IllegalArgumentException(s"Expected object, got $v")

  private def getStr(o: Map[String, JV], key: String): String = o.get(key) match
    case Some(JVStr(s)) => s
    case Some(other)    => throw IllegalArgumentException(s"Expected string for '$key', got $other")
    case None           => throw IllegalArgumentException(s"Missing key '$key'")

  private def getOptStr(o: Map[String, JV], key: String): Option[String] = o.get(key) match
    case Some(JVStr(s)) => Some(s)
    case Some(JVNull)   => None
    case None           => None
    case Some(other) =>
      throw IllegalArgumentException(s"Expected string/null for '$key', got $other")

  private def getInt(o: Map[String, JV], key: String): Int = o.get(key) match
    case Some(JVNum(n)) => n.toInt
    case Some(other)    => throw IllegalArgumentException(s"Expected number for '$key', got $other")
    case None           => throw IllegalArgumentException(s"Missing key '$key'")

  private def getOptNum(o: Map[String, JV], key: String): Option[Double] = o.get(key) match
    case Some(JVNum(n)) => Some(n)
    case _              => None

  private def getBool(o: Map[String, JV], key: String): Boolean = o.get(key) match
    case Some(JVBool(b)) => b
    case Some(other)     => throw IllegalArgumentException(s"Expected bool for '$key', got $other")
    case None            => false

  private def getArr(v: JV, key: String): Vector[JV] = v match
    case JVArr(items) => items
    case JVObj(o) =>
      o.get(key) match
        case Some(JVArr(items)) => items
        case Some(other) => throw IllegalArgumentException(s"Expected array for '$key', got $other")
        case None        => Vector.empty
    case _ => Vector.empty

  private def getStrArr(v: JV): Vector[String] = v match
    case JVArr(items) => items.collect { case JVStr(s) => s }
    case _            => Vector.empty

  // ── Minimal JSON parser ──────────────────────────────────────────────────────

  private class RmParser(input: String):
    private var pos: Int = 0

    private def skipWs(): Unit =
      while pos < input.length && input(pos).isWhitespace do pos += 1

    private def expect(c: Char): Unit =
      skipWs()
      if pos >= input.length then
        throw IllegalArgumentException(s"Expected '$c' but reached end of input")
      if input(pos) != c then
        throw IllegalArgumentException(s"Expected '$c' at $pos, got '${input(pos)}'")
      pos += 1

    def parseValue(): JV =
      skipWs()
      if pos >= input.length then throw IllegalArgumentException("Unexpected end of input")
      input(pos) match
        case '{'                        => parseObject()
        case '['                        => parseArray()
        case '"'                        => JVStr(parseString())
        case 't'                        => parseLiteral("true"); JVBool(true)
        case 'f'                        => parseLiteral("false"); JVBool(false)
        case 'n'                        => parseLiteral("null"); JVNull
        case c if c == '-' || c.isDigit => parseNumber()
        case c => throw IllegalArgumentException(s"Unexpected char '$c' at $pos")

    private def parseLiteral(lit: String): Unit =
      if !input.startsWith(lit, pos) then
        throw IllegalArgumentException(s"Expected '$lit' at $pos")
      pos += lit.length

    private def parseObject(): JVObj =
      expect('{')
      skipWs()
      if pos < input.length && input(pos) == '}' then
        pos += 1
        JVObj(Map.empty)
      else
        JVObj(parseFields(Map.empty))

    private def parseFields(acc: Map[String, JV]): Map[String, JV] =
      skipWs()
      expect('"')
      val key = parseStringContent()
      expect(':')
      val value = parseValue()
      val next  = acc + (key -> value)
      skipWs()
      if pos < input.length && input(pos) == ',' then
        pos += 1
        parseFields(next)
      else
        expect('}')
        next

    private def parseArray(): JVArr =
      expect('[')
      skipWs()
      if pos < input.length && input(pos) == ']' then
        pos += 1
        JVArr(Vector.empty)
      else
        JVArr(parseItems(Vector.empty))

    private def parseItems(acc: Vector[JV]): Vector[JV] =
      val item = parseValue()
      val next = acc :+ item
      skipWs()
      if pos < input.length && input(pos) == ',' then
        pos += 1
        parseItems(next)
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
            case '"'  => sb += '"'; pos += 2
            case '\\' => sb += '\\'; pos += 2
            case '/'  => sb += '/'; pos += 2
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

    private def parseNumber(): JVNum =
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
      JVNum(input.substring(start, pos).toDouble)
