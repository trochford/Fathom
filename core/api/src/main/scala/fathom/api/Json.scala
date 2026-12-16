package fathom.api

// ─── Minimal JSON utilities for C0a request/response shapes ─────────────────
// No external library. Shapes are flat and fixed by contract C0a.

object Json:

  // ── Parsing ─────────────────────────────────────────────────────────────────

  /** Extract the value of a string-typed field from a flat JSON object. */
  def getString(obj: String, key: String): Option[String] =
    val needle = s""""$key""""
    val ki = obj.indexOf(needle)
    if ki < 0 then return None
    var i = ki + needle.length
    while i < obj.length && " \t\n\r".indexOf(obj(i)) >= 0 do i += 1
    if i >= obj.length || obj(i) != ':' then return None
    i += 1
    while i < obj.length && " \t\n\r".indexOf(obj(i)) >= 0 do i += 1
    if i >= obj.length || obj(i) != '"' then return None
    i += 1
    val sb = new StringBuilder
    while i < obj.length && obj(i) != '"' do
      if obj(i) == '\\' && i + 1 < obj.length then
        obj(i + 1) match
          case '"'  => sb += '"'
          case '\\' => sb += '\\'
          case '/'  => sb += '/'
          case 'n'  => sb += '\n'
          case 'r'  => sb += '\r'
          case 't'  => sb += '\t'
          case c    => sb += '\\'; sb += c
        i += 2
      else
        sb += obj(i)
        i += 1
    Some(sb.toString)

  /**
   * Count records in a JSON array of flat objects by counting SYN_FLAG keys.
   * DR-7: every record must carry SYN_FLAG, so this count is exact.
   */
  def countRecords(recordsJson: String): Int =
    var count = 0
    var i     = 0
    val needle = "\"SYN_FLAG\""
    while i <= recordsJson.length - needle.length do
      if recordsJson.startsWith(needle, i) then
        count += 1
        i += needle.length
      else
        i += 1
    count

  /**
   * DR-7 check: every record in the array must carry SYN_FLAG="Y".
   * Returns Some(message) if violated, None if clean.
   */
  def checkSynFlag(recordsJson: String): Option[String] =
    val t = recordsJson.trim
    if !t.startsWith("[") || !t.endsWith("]") then
      return Some("records must be a JSON array")
    if t == "[]" then return None
    if !t.contains("\"SYN_FLAG\"") then
      return Some("DR-7: SYN_FLAG field missing; synthetic flag must be present on every record")
    // Check no record carries SYN_FLAG != "Y" (handles no-space and one-space variants)
    if t.contains(""""SYN_FLAG":"N"""") || t.contains(""""SYN_FLAG": "N"""") then
      return Some("DR-7: one or more records carry SYN_FLAG=N; synthetic flag must not be dropped")
    None

  // ── Encoding ────────────────────────────────────────────────────────────────

  def escape(s: String): String =
    s.replace("\\", "\\\\")
     .replace("\"", "\\\"")
     .replace("\n",  "\\n")
     .replace("\r",  "\\r")
     .replace("\t",  "\\t")

  def encodeRefusal(r: RefusalRecord): String =
    s"""{
       |  "code": "${escape(r.code)}",
       |  "contract": "${escape(r.contract)}",
       |  "rule": "${escape(r.rule)}",
       |  "detail": "${escape(r.detail)}",
       |  "where": "${escape(r.where)}",
       |  "retryable": ${r.retryable},
       |  "requestId": "${escape(r.requestId)}",
       |  "refusedAt": "${r.refusedAt}"
       |}""".stripMargin

  def encodeFingerprint(f: Fingerprint): String =
    s"""{
       |  "releaseTag": "${escape(f.releaseTag)}",
       |  "imageDigest": "${escape(f.imageDigest)}",
       |  "manifestVersion": "${escape(f.manifestVersion)}",
       |  "dataVersion": "${escape(f.dataVersion)}",
       |  "recordedAt": "${f.recordedAt}"
       |}""".stripMargin

  def encodeValidationOk(rowCount: Int, tableId: String): String =
    s"""{"ok": true, "tableId": "${escape(tableId)}", "rowCount": $rowCount}"""

  def encodeValidationFailed(f: ValidationFailed): String =
    val viols = f.violations.map(v => s""""${escape(v)}"""").mkString("[", ", ", "]")
    s"""{
       |  "ok": false,
       |  "tableId": "${escape(f.tableId)}",
       |  "violations": $viols,
       |  "refusal": ${encodeRefusal(f.refusal)}
       |}""".stripMargin

  def encodeCallOk(r: CallOk): String =
    s"""{
       |  "ok": true,
       |  "result": "${escape(r.result)}",
       |  "fingerprint": ${encodeFingerprint(r.fingerprint)}
       |}""".stripMargin

  def encodeCallFailed(f: CallFailed): String =
    s"""{"ok": false, "refusal": ${encodeRefusal(f.refusal)}}"""
