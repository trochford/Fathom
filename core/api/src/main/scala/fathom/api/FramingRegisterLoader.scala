package fathom.api

// ─── Framing register fixture loader (FR-L, L-1–L-10, S11) ──────────────────
// Parses fixtures/syn-state/framing-register.yaml (JSON content).
// No external library — hand-rolled descent parser, same approach as ResearchMenuLoader.
// Called from RunEngine; callers pass the file content as a string (C0: core is pure).

object FramingRegisterLoader:

  // ── JSON value types ────────────────────────────────────────────────────────

  private sealed trait JV
  private final case class JVStr(v: String)               extends JV
  private final case class JVNum(v: Double)               extends JV
  private final case class JVBool(v: Boolean)             extends JV
  private case object JVNull                              extends JV
  private final case class JVObj(fields: Map[String, JV]) extends JV
  private final case class JVArr(items: Vector[JV])       extends JV

  // ── Entry point ─────────────────────────────────────────────────────────────

  def load(json: String): Option[FramingResult] =
    if json.isBlank then None
    else
      try
        val p    = new FrParser(json)
        val root = p.parseValue()
        Some(parseFramingResult(root))
      catch
        case e: Exception =>
          throw IllegalArgumentException(s"FramingRegisterLoader: ${e.getMessage}", e)

  // ── Top-level parse ──────────────────────────────────────────────────────────

  private def parseFramingResult(v: JV): FramingResult =
    val o          = asObj(v)
    val ratifiedBy = getStr(o, "ratifiedBy")
    val cg         = parseCommonGround(getObj(o, "commonGround"))
    val framings   = getArr(o, "framings").map(parsePartyView(_, ratifiedBy))
    val disputes   = getArr(o, "disputes").map(parseDispute)
    val placements = getArr(o, "factorPlacements").map(parsePlacement)
    FramingResult(
      commonGround = cg,
      partyViews = framings,
      disputes = disputes,
      factorPlacements = placements,
      ratifiedBy = ratifiedBy
    )

  private def parseCommonGround(o: Map[String, JV]): FramingCommonGround =
    FramingCommonGround(
      description = getStr(o, "description"),
      warrantClass = getStr(o, "warrantClass"),
      holdsUnder = getStrArr(o.getOrElse("holdsUnder", JVArr(Vector.empty))),
      sourceScenario = getStr(o, "sourceScenario")
    )

  private def parsePartyView(v: JV, defaultRatifiedBy: String): FramingPartyView =
    val o  = asObj(v)
    val rb = getOptStr(o, "ratifiedBy").getOrElse(defaultRatifiedBy)
    val d  = getObj(o, "decomposition")
    val objs = getArr(d, "objectives").map { ov =>
      val om = asObj(ov)
      FramingObjective(
        id = getStr(om, "id"),
        label = getStr(om, "label"),
        statement = getStr(om, "statement"),
        technical = getOptStr(om, "technical")
      )
    }
    val factors = getArr(d, "factorsRaised").map { fv =>
      val fm = asObj(fv)
      FramingFactorRaised(
        factor = getStr(fm, "factor"),
        placement = getStr(fm, "placement"),
        reason = getStr(fm, "reason"),
        technical = getOptStr(fm, "technical")
      )
    }
    FramingPartyView(
      partyId = getStr(o, "partyId"),
      partyRole = getStr(o, "partyRole"),
      questionRestated = getStr(d, "questionRestated"),
      causalAccountLabel = getStr(d, "causalAccountLabel"),
      causalAccountAdmitted = getBool(d, "causalAccountAdmitted"),
      objectives = objs,
      factorsRaised = factors,
      ratifiedBy = rb,
      technical = getOptStr(d, "technical")
    )

  private def parseDispute(v: JV): DisputeEntry =
    val o  = asObj(v)
    val ro = getOptStr(o, "researchOpportunity")
    DisputeEntry(
      disputeId = getStr(o, "disputeId"),
      kind = getStr(o, "kind"),
      label = getStr(o, "label"),
      parties = getStrArr(o.getOrElse("parties", JVArr(Vector.empty))),
      description = getStr(o, "description"),
      technical = getOptStr(o, "technical"),
      currentState = getStr(o, "currentState"),
      researchOpportunity = ro
    )

  private def parsePlacement(v: JV): FactorPlacementEntry =
    val o = asObj(v)
    FactorPlacementEntry(
      factor = getStr(o, "factor"),
      raisedBy = getStr(o, "raisedBy"),
      placement = getStr(o, "placement"),
      reason = getStr(o, "reason"),
      technical = getOptStr(o, "technical")
    )

  // ── Field helpers ────────────────────────────────────────────────────────────

  private def asObj(v: JV): Map[String, JV] = v match
    case JVObj(m) => m
    case _        => throw IllegalArgumentException(s"Expected object, got $v")

  private def getObj(o: Map[String, JV], key: String): Map[String, JV] = o.get(key) match
    case Some(JVObj(m)) => m
    case Some(other)    => throw IllegalArgumentException(s"Expected object for '$key', got $other")
    case None           => throw IllegalArgumentException(s"Missing key '$key'")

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

  private def getBool(o: Map[String, JV], key: String): Boolean = o.get(key) match
    case Some(JVBool(b)) => b
    case Some(other)     => throw IllegalArgumentException(s"Expected bool for '$key', got $other")
    case None            => false

  private def getArr(o: Map[String, JV], key: String): Vector[JV] = o.get(key) match
    case Some(JVArr(items)) => items
    case Some(other) => throw IllegalArgumentException(s"Expected array for '$key', got $other")
    case None        => Vector.empty

  private def getStrArr(v: JV): Vector[String] = v match
    case JVArr(items) => items.collect { case JVStr(s) => s }
    case _            => Vector.empty

  // ── Minimal JSON parser ──────────────────────────────────────────────────────

  private class FrParser(input: String):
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
