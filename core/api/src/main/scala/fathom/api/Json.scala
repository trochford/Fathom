package fathom.api

// ─── Minimal JSON utilities for C0a request/response shapes ─────────────────
// No external library. Shapes are flat and fixed by contract C0a.

object Json:

  // ── Parsing ─────────────────────────────────────────────────────────────────

  /** Extract the value of a string-typed field from a flat JSON object. */
  def getString(obj: String, key: String): Option[String] =
    val needle = s""""$key""""
    val ki     = obj.indexOf(needle)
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

  /** Count records in a JSON array of flat objects by counting SYN_FLAG keys. DR-7: every record
    * must carry SYN_FLAG, so this count is exact.
    */
  def countRecords(recordsJson: String): Int =
    var count  = 0
    var i      = 0
    val needle = "\"SYN_FLAG\""
    while i <= recordsJson.length - needle.length do
      if recordsJson.startsWith(needle, i) then
        count += 1
        i += needle.length
      else
        i += 1
    count

  /** DR-7 check: every record in the array must carry SYN_FLAG="Y". Returns Some(message) if
    * violated, None if clean.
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
      .replace("\n", "\\n")
      .replace("\r", "\\r")
      .replace("\t", "\\t")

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

  // ── /snapshot — S2 scenario fixture (subsidy-only → Misses) ─────────────────
  // Pre-computed fixture data for pedagogical demonstration.
  // syntheticFlag is set unconditionally; no real data is ever used (DR-7).

  def encodeSnapshot(coreVersion: String, manifestVersion: String, dataVersion: String): String =
    val cv = escape(coreVersion)
    val mv = escape(manifestVersion)
    val dv = escape(dataVersion)
    s"""{
       |  "watermark": {
       |    "syntheticFlag": true,
       |    "assumptionsVersion": "$mv",
       |    "dataVersion": "$dv",
       |    "evidenceCutoff": "2024-06-30",
       |    "coreVersion": "$cv"
       |  },
       |  "sweepResult": {
       |    "verdict": {
       |      "type": "Misses",
       |      "reason": "Staff supply ceiling (1,247 net new staff) falls below the minimum staff required (1,682) to reach the slot target across all tested accounts.",
       |      "upperBound": 1247,
       |      "target": 1682
       |    },
       |    "coreVersion": "$cv",
       |    "manifestVersion": "$mv",
       |    "dataVersion": "$dv"
       |  },
       |  "claims": [
       |    {
       |      "claimId": "C-001",
       |      "warrantState": "CapacityBounded",
       |      "validityState": "Current",
       |      "evidenceCutoff": "2024-06-30",
       |      "registeredAt": "2026-12-15T00:00:00Z"
       |    },
       |    {
       |      "claimId": "C-002",
       |      "warrantState": "AccountingExcluded",
       |      "validityState": "Current",
       |      "evidenceCutoff": "2024-06-30",
       |      "registeredAt": "2026-12-15T00:00:00Z"
       |    }
       |  ],
       |  "warnings": [
       |    {
       |      "type": "SharedPool",
       |      "warningId": "W-001",
       |      "description": "Child care workers share a workforce with elder care, disability care, and public pre-K.",
       |      "triggerCard": {
       |        "indicator": "sector-crossover-rate",
       |        "threshold": "More than 15% of new hires drawn from adjacent sectors",
       |        "reviewDate": "2027-06-30",
       |        "linkedClaimIds": ["C-001"],
       |        "rationale": "A plan drawing workers from multiple care sectors reduces supply available to child care."
       |      }
       |    },
       |    {
       |      "type": "ChoiceSetChange",
       |      "warningId": "W-002",
       |      "description": "Subsidy expansion changes the financial constraint on families; the number able to access licensed care shifts.",
       |      "triggerCard": {
       |        "indicator": "subsidy-eligible-families",
       |        "threshold": "More than 20% change in eligible family count",
       |        "reviewDate": "2027-06-30",
       |        "linkedClaimIds": ["C-002"],
       |        "rationale": "Choice-set changes alter demand-side counts; computed before testing the plan."
       |      }
       |    }
       |  ],
       |  "possibilityMap": {
       |    "question": "Can each plan reach 8,400 net new staffed child care slots by the end of a 3-year horizon?",
       |    "questioner": "SYN Legislature Workforce Study Committee (synthetic state)",
       |    "slotTarget": 8400,
       |    "staffFloorRequired": 1682,
       |    "staffCeiling": 1247,
       |    "staffFloorConditions": [
       |      "Ratio rules applied: 1:4 (infant), 1:7 (toddler), 1:10 (preschool)",
       |      "Derived from slot target: 8,400 net new slots require at least 1,682 net new staff"
       |    ],
       |    "staffCeilingConditions": [
       |      "Maximum net growth from SD-2 workforce records 2019-2023 over 3-year horizon",
       |      "No wage increase under subsidy-only plan; retention effect not estimated"
       |    ]
       |  },
       |  "optionScreen": {
       |    "plans": [
       |      {
       |        "plan": { "planId": "P-SUBSIDY", "description": "Subsidy expansion only", "horizon": 3 },
       |        "verdict": {
       |          "type": "Misses",
       |          "reason": "Staff supply ceiling (1,247) falls below minimum staff required (1,682) across all tested accounts.",
       |          "upperBound": 1247,
       |          "target": 1682
       |        },
       |        "warrantState": "CapacityBounded",
       |        "reachStatement": "The capacity bound holds across all 7 tested accounts and both baseline scenarios.",
       |        "conditions": [
       |          "Shared worker pool flagged (K-5)",
       |          "No wage increase under this plan; ceiling drawn from net growth 2019-2023 at current wage"
       |        ]
       |      },
       |      {
       |        "plan": { "planId": "P-WAGE", "description": "Wage parity (15% above 2023 median)", "horizon": 3 },
       |        "verdict": {
       |          "type": "DependsOn",
       |          "variable": "wage elasticity of retention",
       |          "range": [0.3, 0.8]
       |        },
       |        "warrantState": "Bounds",
       |        "reachStatement": "Whether the ceiling clears the floor depends on the retention response to the wage increase.",
       |        "conditions": [
       |          "Wage elasticity range [0.30, 0.80] swept; not estimated",
       |          "Shared worker pool flagged (K-5)"
       |        ]
       |      },
       |      {
       |        "plan": { "planId": "P-PIPELINE", "description": "Training pipeline and subsidy", "horizon": 3 },
       |        "verdict": {
       |          "type": "CannotTellYet",
       |          "openLimits": ["Training completion rate", "Retention effect of credential award"]
       |        },
       |        "warrantState": "Directional",
       |        "reachStatement": "Open measurement gaps prevent a verdict within the 3-year horizon.",
       |        "conditions": [
       |          "Training completion rate not in SD-2",
       |          "Credential retention effect not estimated"
       |        ]
       |      },
       |      {
       |        "plan": { "planId": "P-COMBINED", "description": "Wage supplement and pipeline (combined)", "horizon": 3 },
       |        "verdict": {
       |          "type": "CannotTellYet",
       |          "openLimits": ["Training completion rate", "Retention effect of combined wage and credential award", "Plan definition PENDING ratification"]
       |        },
       |        "warrantState": "Directional",
       |        "reachStatement": "Plan definition is pending ratification (PENDING); a verdict requires a ratified plan with sourced inputs.",
       |        "conditions": [
       |          "Plan contents not yet ratified (ratified_by: PENDING)",
       |          "Shared worker pool flagged (K-5)"
       |        ]
       |      }
       |    ]
       |  },
       |  "researchMenu": {
       |    "studies": [
       |      {
       |        "opportunity": {
       |          "gapId": "G-01",
       |          "concept": "Wage elasticity of care worker retention",
       |          "expectedTable": "SD-2 (workforce)",
       |          "expectedColumn": "exit_reason",
       |          "reason": "Bounds the range for the wage-parity verdict; currently swept 0.30 to 0.80."
       |        },
       |        "indicativeCostRange": null,
       |        "linkedClaimIds": ["C-001"]
       |      },
       |      {
       |        "opportunity": {
       |          "gapId": "G-02",
       |          "concept": "Training-to-hire conversion rate for new care entrants",
       |          "expectedTable": "SD-2 (workforce)",
       |          "expectedColumn": "entry_pathway",
       |          "reason": "Required to resolve the CannotTellYet verdict on the training-pipeline plan."
       |        },
       |        "indicativeCostRange": null,
       |        "linkedClaimIds": ["C-001", "C-002"]
       |      },
       |      {
       |        "opportunity": {
       |          "gapId": "G-03",
       |          "concept": "Provider capacity utilization under subsidy",
       |          "expectedTable": "SD-1 (licensed provider)",
       |          "expectedColumn": "capacity_used_pct",
       |          "reason": "Measurement gap in definition choice DC-04; affects slot-to-staff ratio."
       |        },
       |        "indicativeCostRange": null,
       |        "linkedClaimIds": ["C-002"]
       |      }
       |    ]
       |  }
       |}""".stripMargin
