package fathom.api

import fathom.types.*
import fathom.warnings.{
  FathomWarning,
  SharedPool,
  ChoiceSetChange,
  HiddenAttribute,
  OutOfRange,
  ResponderHeldFixed,
  TriggerCard
}
import fathom.ledger.{
  ClaimRecord,
  DependencyEdge,
  DependsOnMeasurement,
  DependsOnRule,
  DependsOnAssumption,
  DependsOnAccount,
  DependsOnClaim
}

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

  /** Count records in a JSON array of flat objects by counting synthetic_flag keys. DR-7: every
    * core table record must carry synthetic_flag, so this count is exact. (The raw extract uses
    * SYN_FLAG; the adapter maps it to synthetic_flag on ingestion.)
    */
  def countRecords(recordsJson: String): Int =
    var count  = 0
    var i      = 0
    val needle = "\"synthetic_flag\""
    while i <= recordsJson.length - needle.length do
      if recordsJson.startsWith(needle, i) then
        count += 1
        i += needle.length
      else
        i += 1
    count

  /** DR-7 check: every record in the array must carry synthetic_flag=true (or "Y" for raw-extract
    * pass-through). Returns Some(message) if violated, None if clean. Core table field:
    * synthetic_flag (boolean). Raw extract field: SYN_FLAG="Y".
    */
  def checkSynFlag(recordsJson: String): Option[String] =
    val t = recordsJson.trim
    if !t.startsWith("[") || !t.endsWith("]") then
      return Some("records must be a JSON array")
    if t == "[]" then return None
    // Accept both core-table form (synthetic_flag: true) and raw-extract form (SYN_FLAG: "Y")
    val hasCoreFlag    = t.contains("\"synthetic_flag\"")
    val hasExtractFlag = t.contains("\"SYN_FLAG\"")
    if !hasCoreFlag && !hasExtractFlag then
      return Some(
        "DR-7: synthetic_flag field missing; synthetic flag must be present on every record"
      )
    // Reject explicit false in core-table form
    if t.contains(""""synthetic_flag":false""") || t.contains(""""synthetic_flag": false""") then
      return Some(
        "DR-7: one or more records carry synthetic_flag=false; synthetic flag must not be dropped"
      )
    // Reject "N" in raw-extract form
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

  // ── /snapshot — C16: serialise RunResult to JSON (I-1, NF-1) ─────────────────

  def encodeRunResult(r: RunResult): String =
    val cv           = escape(r.coreVersion)
    val mv           = escape(r.manifestVersion)
    val dv           = escape(r.dataVersion)
    val verdictJson  = encodeVerdict(r.sweepResult.verdict)
    val claimsJson   = r.claims.map(encodeClaim).mkString("[", ",\n    ", "]")
    val warningsJson = r.warnings.map(encodeWarning).mkString("[", ",\n    ", "]")
    val plansJson    = r.plans.map(encodePlanRow).mkString("[", ",\n    ", "]")
    val floorConds   = r.floor.conditions.map(c => s""""${escape(c)}"""").mkString("[", ", ", "]")
    val ceilConds    = r.ceiling.conditions.map(c => s""""${escape(c)}"""").mkString("[", ", ", "]")
    val defResults = r.measurementDefs.map(encodeMeasurementDefResult).mkString("[", ",\n    ", "]")
    val csiJson    = encodeSharedWorkerPoolInfo(r.connectedSectorInfo)
    val constrJson = r.constraintInventory.map(encodeConstraintRecord).mkString("[", ",\n    ", "]")
    val menuJson   = r.researchMenu.map(encodeResearchMenuEntry).mkString("[", ",\n    ", "]")
    val framingJson    = r.framingResult.map(encodeFramingResult).getOrElse("null")
    val baselinePlan   = r.plans.find(_.plan.planId == "P-SUBSIDY")
    val baselinePlanId = baselinePlan.map(p => s""""${escape(p.plan.planId)}"""").getOrElse("null")
    val baselinePlanDesc =
      baselinePlan.map(p => s""""${escape(p.plan.description)}"""").getOrElse("null")
    s"""{
       |  "watermark": {
       |    "syntheticFlag": ${r.syntheticFlag},
       |    "assumptionsVersion": "$mv",
       |    "dataVersion": "$dv",
       |    "evidenceCutoff": "${escape(r.evidenceCutoff)}",
       |    "coreVersion": "$cv"
       |  },
       |  "sweepResult": {
       |    "verdict": $verdictJson,
       |    "coreVersion": "$cv",
       |    "manifestVersion": "$mv",
       |    "dataVersion": "$dv"
       |  },
       |  "claims": $claimsJson,
       |  "warnings": $warningsJson,
       |  "possibilityMap": {
       |    "question": "${escape(r.question)}",
       |    "questioner": "${escape(r.questioner)}",
       |    "staffFloor": ${r.floor.value},
       |    "staffFloorTodayMix": ${r.staffedFloorTodayMix.value},
       |    "staffCeiling": ${r.ceiling.value},
       |    "staffFloorConditions": $floorConds,
       |    "staffCeilingConditions": $ceilConds,
       |    "baselinePlanId": $baselinePlanId,
       |    "baselinePlanDescription": $baselinePlanDesc,
       |    "targetSlots": ${r.targetSlots},
       |    "horizonYears": ${r.horizonYears}
       |  },
       |  "measurementDefinitions": $defResults,
       |  "optionScreen": {
       |    "plans": $plansJson
       |  },
       |  "connectedSectors": $csiJson,
       |  "constraintInventory": $constrJson,
       |  "researchMenu": {
       |    "opportunities": $menuJson
       |  },
       |  "framingResult": $framingJson
       |}""".stripMargin

  private def encodeVerdict(v: Verdict): String = v match
    case HoldsUp(reach) =>
      s"""{"type": "HoldsUp", "reach": "${escape(reach)}"}"""
    case Misses(reason, ub, t) =>
      s"""{"type": "Misses", "reason": "${escape(
          reason
        )}", "upperBound": ${ub.toInt}, "target": ${t.toInt}}"""
    case DependsOn(variable, range) =>
      s"""{"type": "DependsOn", "variable": "${escape(
          variable
        )}", "range": [${range._1}, ${range._2}]}"""
    case CannotTellYet(limits) =>
      val ls = limits.map(l => s""""${escape(l)}"""").mkString("[", ", ", "]")
      s"""{"type": "CannotTellYet", "openLimits": $ls}"""

  private def encodeWarrantState(ws: WarrantState): String = ws match
    case AccountingExcluded => "AccountingExcluded"
    case CapacityBounded    => "CapacityBounded"
    case MechanismExcluded  => "MechanismExcluded"
    case Bounds             => "Bounds"
    case Directional        => "Directional"
    case Contested          => "Contested"

  private def encodeValidityState(vs: ValidityState): String = vs match
    case Current           => "Current"
    case Aging             => "Aging"
    case UnderReassessment => "UnderReassessment"
    case Stale             => "Stale"

  private def encodeTriggerCard(tc: TriggerCard): String =
    val ids = tc.linkedClaimIds.map(id => s""""${escape(id)}"""").mkString("[", ", ", "]")
    s"""{"indicator": "${escape(tc.indicator)}", "threshold": "${escape(
        tc.threshold
      )}", "reviewDate": "${tc.reviewDate}", "linkedClaimIds": $ids, "rationale": "${escape(
        tc.rationale
      )}"}"""

  private def warningTypeName(w: FathomWarning): String = w match
    case _: SharedPool         => "SharedPool"
    case _: ChoiceSetChange    => "ChoiceSetChange"
    case _: HiddenAttribute    => "HiddenAttribute"
    case _: OutOfRange         => "OutOfRange"
    case _: ResponderHeldFixed => "ResponderHeldFixed"

  private def encodeWarning(w: FathomWarning): String =
    val tpe       = warningTypeName(w)
    val tc        = encodeTriggerCard(w.triggerCard)
    val plansJson = w.informsPlans.map(p => s""""${escape(p)}"""").mkString("[", ", ", "]")
    val baseJson = s"""{"type": "$tpe", "warningId": "${escape(
        w.warningId
      )}", "description": "${escape(
        w.description
      )}", "informsPlans": $plansJson, "triggerCard": $tc"""
    val extra = w match
      case c: ChoiceSetChange =>
        val added = c.addedOptions.map(o => s""""${escape(o.value)}"""").mkString("[", ", ", "]")
        val removed =
          c.removedOptions.map(o => s""""${escape(o.value)}"""").mkString("[", ", ", "]")
        s""", "actorType": "${escape(
            c.actorType
          )}", "addedOptions": $added, "removedOptions": $removed"""
      case h: HiddenAttribute =>
        s""", "attributeLabel": "${escape(h.attributeLabel)}", "planId": "${escape(h.planId)}""""
      case o: OutOfRange =>
        s""", "historicalRange": [${o.historicalRange._1}, ${o.historicalRange._2}], "projectedValue": ${o.projectedValue}"""
      case s: SharedPool =>
        val sectors = s.affectedSectors.map(sec => s""""${escape(sec)}"""").mkString("[", ", ", "]")
        s""", "affectedSectors": $sectors"""
      case r: ResponderHeldFixed =>
        s""", "actorId": "${escape(r.actorId)}", "heldFixedAs": "${escape(r.heldFixedAs)}""""
    s"$baseJson$extra}"

  private def encodeDependencyEdge(e: DependencyEdge): String = e match
    case DependsOnMeasurement(ds, fld) =>
      s"""{"type": "measurement", "datasetId": "${escape(ds)}", "fieldId": "${escape(fld)}"}"""
    case DependsOnRule(doc, sec) =>
      s"""{"type": "rule", "ruleDocId": "${escape(doc)}", "ruleSection": "${escape(sec)}"}"""
    case DependsOnAssumption(id) =>
      s"""{"type": "assumption", "assumptionId": "${escape(id)}"}"""
    case DependsOnAccount(id) =>
      s"""{"type": "account", "accountId": "${escape(id)}"}"""
    case DependsOnClaim(id) =>
      s"""{"type": "claim", "claimId": "${escape(id)}"}"""

  private def encodeClaim(c: ClaimRecord): String =
    val ws   = encodeWarrantState(c.warrantState)
    val vs   = encodeValidityState(c.validityState)
    val deps = c.dependencies.dependsOn.map(encodeDependencyEdge).mkString("[", ", ", "]")
    s"""{"claimId": "${escape(
        c.claimId
      )}", "warrantState": "$ws", "validityState": "$vs", "evidenceCutoff": "${c.evidenceCutoff}", "registeredAt": "${c.registeredAt}", "dependencies": {"claimId": "${escape(
        c.dependencies.claimId
      )}", "dependsOn": $deps}}"""

  private def encodeAccountResult(ar: AccountResult): String =
    val verdict = encodeVerdict(ar.verdict)
    s"""{"accountId": "${escape(ar.accountId)}", "description": "${escape(
        ar.description
      )}", "floor": ${ar.floor.value}, "ceiling": ${ar.ceiling.value}, "verdict": $verdict, "isConsensus": ${ar.isConsensus}}"""

  private def encodeMeasurementDefResult(md: MeasurementDefResult): String =
    val verdict = encodeVerdict(md.verdictForWagePlan)
    s"""{"definitionId": "${escape(md.definition.definitionId)}", "outcomeLabel": "${escape(
        md.definition.outcomeLabel
      )}", "floor": ${md.floor.value}, "verdictForWagePlan": $verdict, "thresholdNote": "${escape(
        md.thresholdNote
      )}", "ratifiedBy": "${escape(
        md.definition.ratifiedBy
      )}", "ratifiedAt": "${md.definition.ratifiedAt}"}"""

  private def encodePlanRow(pr: PlanRunResult): String =
    val p            = pr.plan
    val verdict      = encodeVerdict(pr.verdict)
    val ws           = encodeWarrantState(pr.warrantState)
    val conds        = pr.conditions.map(c => s""""${escape(c)}"""").mkString("[", ", ", "]")
    val accounts     = pr.accountResults.map(encodeAccountResult).mkString("[", ",\n      ", "]")
    val actions      = pr.actionItems.map(a => s""""${escape(a)}"""").mkString("[", ", ", "]")
    val cowJson      = pr.costOfWaiting.map(c => s""""${escape(c)}"""").getOrElse("null")
    val depCardJson  = pr.dependsOnTriggerCard.map(encodeTriggerCard).getOrElse("null")
    val planWarnJson = pr.warnings.map(encodeWarning).mkString("[", ",\n      ", "]")
    s"""{
       |    "plan": {"planId": "${escape(p.planId)}", "description": "${escape(
        p.description
      )}", "horizon": ${p.horizon}},
       |    "verdict": $verdict,
       |    "warrantState": "$ws",
       |    "reachStatement": "${escape(pr.reachStatement)}",
       |    "conditions": $conds,
       |    "accountResults": $accounts,
       |    "costOfWaiting": $cowJson,
       |    "actionItems": $actions,
       |    "dependsOnTriggerCard": $depCardJson,
       |    "warnings": $planWarnJson
       |  }""".stripMargin

  // ── S7: Connected sector / shared worker pool ─────────────────────────────

  private def encodeSharedWorkerPoolInfo(info: SharedWorkerPoolInfo): String =
    val sectors = info.sectors.map(s => s""""${escape(s)}"""").mkString("[", ", ", "]")
    val drawnFrom = info.sectorsDrawnFrom.map { case (planId, secs) =>
      val ss = secs.map(s => s""""${escape(s)}"""").mkString("[", ", ", "]")
      s""""${escape(planId)}": $ss"""
    }.mkString("{", ", ", "}")
    val studyInfoPlans =
      info.sharedStudy.informsPlans.map(p => s""""${escape(p)}"""").mkString("[", ", ", "]")
    s"""{
       |  "sectors": $sectors,
       |  "sharedAssumption": "${escape(info.sharedAssumption)}",
       |  "sectorsDrawnFrom": $drawnFrom,
       |  "sharedStudy": {
       |    "studyId": "${escape(info.sharedStudy.studyId)}",
       |    "question": "${escape(info.sharedStudy.question)}",
       |    "informsPlans": $studyInfoPlans,
       |    "indicativeCost": "${escape(info.sharedStudy.indicativeCost)}"
       |  }
       |}""".stripMargin

  // ── S8: Constraint inventory ──────────────────────────────────────────────

  private def encodeConstraintRecord(c: ConstraintInventoryEntry): String =
    val hr = c.historicalRange.map(r => s""""${escape(r)}"""").getOrElse("null")
    s"""{
       |    "constraintId": "${escape(c.constraintId)}",
       |    "actor": "${escape(c.actor)}",
       |    "boundQuantity": "${escape(c.boundQuantity)}",
       |    "bindingMechanismType": "${escape(c.bindingMechanismType)}",
       |    "claimCeiling": "${escape(c.claimCeiling)}",
       |    "historicalRange": $hr,
       |    "whatRelaxesIt": "${escape(c.whatRelaxesIt)}",
       |    "relaxationCost": "${escape(c.relaxationCost)}",
       |    "isCannotOrWont": "${escape(c.isCannotOrWont)}",
       |    "ratifiedBy": "${escape(c.ratifiedBy)}",
       |    "provenance": "${escape(c.provenance)}"
       |  }""".stripMargin

  // ── H-1, H-2, H-3, S9: Research menu ────────────────────────────────────

  private def encodeVerdictMove(vm: VerdictMove): String =
    s"""{
       |    "planId": "${escape(vm.planId)}",
       |    "from": "${escape(vm.from)}",
       |    "to": "${escape(vm.to)}",
       |    "condition": "${escape(vm.condition)}"
       |  }""".stripMargin

  private def encodeResearchMenuEntry(e: ResearchMenuEntry): String =
    val aof     = e.awarenessOrFit.map(s => s""""${escape(s)}"""").getOrElse("null")
    val costR   = e.indicativeCostRange.map(s => s""""${escape(s)}"""").getOrElse("null")
    val moves   = e.verdicsCouldMove.map(encodeVerdictMove).mkString("[", ",\n    ", "]")
    val linkIds = e.linkedClaimIds.map(s => s""""${escape(s)}"""").mkString("[", ", ", "]")
    s"""{
       |    "id": "${escape(e.id)}",
       |    "rank": ${e.rank},
       |    "awarenessOrFit": $aof,
       |    "concept": "${escape(e.concept)}",
       |    "question": "${escape(e.question)}",
       |    "discriminatingDesign": "${escape(e.discriminatingDesign)}",
       |    "indicativeCostRange": $costR,
       |    "durationMonths": ${e.durationMonths},
       |    "isMeasurementGap": ${e.isMeasurementGap},
       |    "verdicsCouldMove": $moves,
       |    "linkedClaimIds": $linkIds,
       |    "ratifiedBy": "${escape(e.ratifiedBy)}"
       |  }""".stripMargin

  // ── FR-L, S11: Rival framings ─────────────────────────────────────────────

  private def encodeFramingObjective(o: FramingObjective): String =
    val techJson = o.technical.fold("")(t => s""", "technical": "${escape(t)}"""")
    s"""{"id": "${escape(o.id)}", "label": "${escape(o.label)}", "statement": "${escape(
        o.statement
      )}"$techJson}"""

  private def encodeFramingFactorRaised(f: FramingFactorRaised): String =
    val techJson = f.technical.fold("")(t => s""", "technical": "${escape(t)}"""")
    s"""{"factor": "${escape(f.factor)}", "placement": "${escape(
        f.placement
      )}", "reason": "${escape(f.reason)}"$techJson}"""

  private def encodeFramingPartyView(p: FramingPartyView): String =
    val objs     = p.objectives.map(encodeFramingObjective).mkString("[", ", ", "]")
    val factors  = p.factorsRaised.map(encodeFramingFactorRaised).mkString("[", ", ", "]")
    val techJson = p.technical.fold("")(t => s""",\n    "technical": "${escape(t)}"""")
    s"""{
       |    "partyId": "${escape(p.partyId)}",
       |    "partyRole": "${escape(p.partyRole)}",
       |    "questionRestated": "${escape(p.questionRestated)}",
       |    "causalAccountLabel": "${escape(p.causalAccountLabel)}",
       |    "causalAccountAdmitted": ${p.causalAccountAdmitted},
       |    "objectives": $objs,
       |    "factorsRaised": $factors,
       |    "ratifiedBy": "${escape(p.ratifiedBy)}"$techJson
       |  }""".stripMargin

  private def encodeDisputeEntry(d: DisputeEntry): String =
    val parties  = d.parties.map(s => s""""${escape(s)}"""").mkString("[", ", ", "]")
    val ro       = d.researchOpportunity.map(s => s""""${escape(s)}"""").getOrElse("null")
    val techJson = d.technical.fold("")(t => s""",\n    "technical": "${escape(t)}"""")
    s"""{
       |    "disputeId": "${escape(d.disputeId)}",
       |    "kind": "${escape(d.kind)}",
       |    "label": "${escape(d.label)}",
       |    "parties": $parties,
       |    "description": "${escape(d.description)}"$techJson,
       |    "currentState": "${escape(d.currentState)}",
       |    "researchOpportunity": $ro
       |  }""".stripMargin

  private def encodeFactorPlacementEntry(fp: FactorPlacementEntry): String =
    val techJson = fp.technical.fold("")(t => s""",\n    "technical": "${escape(t)}"""")
    s"""{
       |    "factor": "${escape(fp.factor)}",
       |    "raisedBy": "${escape(fp.raisedBy)}",
       |    "placement": "${escape(fp.placement)}",
       |    "reason": "${escape(fp.reason)}"$techJson
       |  }""".stripMargin

  private def encodeFramingResult(fr: FramingResult): String =
    val cg         = fr.commonGround
    val holdsUnder = cg.holdsUnder.map(s => s""""${escape(s)}"""").mkString("[", ", ", "]")
    val partyViews = fr.partyViews.map(encodeFramingPartyView).mkString("[", ",\n    ", "]")
    val disputes   = fr.disputes.map(encodeDisputeEntry).mkString("[", ",\n    ", "]")
    val placements =
      fr.factorPlacements.map(encodeFactorPlacementEntry).mkString("[", ",\n    ", "]")
    s"""{
       |  "commonGround": {
       |    "description": "${escape(cg.description)}",
       |    "warrantClass": "${escape(cg.warrantClass)}",
       |    "holdsUnder": $holdsUnder,
       |    "sourceScenario": "${escape(cg.sourceScenario)}"
       |  },
       |  "partyViews": $partyViews,
       |  "disputes": $disputes,
       |  "factorPlacements": $placements,
       |  "ratifiedBy": "${escape(fr.ratifiedBy)}"
       |}""".stripMargin

  // ── C-4, S5: Rerun result ─────────────────────────────────────────────────

  def encodeRerunResult(r: RerunResult): String =
    val changes = r.changes.map { ch =>
      val before = encodeVerdict(ch.before)
      val after  = encodeVerdict(ch.after)
      s"""{"planId": "${escape(
          ch.planId
        )}", "before": $before, "after": $after, "status": "${escape(ch.status)}"}"""
    }.mkString("[", ",\n    ", "]")
    s"""{
       |  "addedAccountId": "${escape(r.addedAccountId)}",
       |  "addedAccountDescription": "${escape(r.addedAccountDescription)}",
       |  "changes": $changes,
       |  "rerunTimeMs": ${r.rerunTimeMs}
       |}""".stripMargin

  // ── G-2, S6: Event fire result ────────────────────────────────────────────

  def encodeEventFireResult(r: EventFireResult): String =
    val affected = r.affectedClaims.map { cr =>
      val path = cr.dependencyPath.map(p => s""""${escape(p)}"""").mkString("[", ", ", "]")
      s"""{"claimId": "${escape(cr.claimId)}", "warrantState": "${escape(
          cr.warrantState
        )}", "validityState": "${escape(cr.validityState)}", "dependencyPath": $path}"""
    }.mkString("[", ",\n    ", "]")
    val unaffected = r.unaffectedClaims.map(id => s""""${escape(id)}"""").mkString("[", ", ", "]")
    s"""{
       |  "eventId": "${escape(r.eventId)}",
       |  "eventType": "${escape(r.eventType)}",
       |  "description": "${escape(r.description)}",
       |  "affectedClaims": $affected,
       |  "unaffectedClaims": $unaffected,
       |  "firedAt": "${escape(r.firedAt)}"
       |}""".stripMargin
