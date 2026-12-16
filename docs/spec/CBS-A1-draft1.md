# CBS Amendment A1: Scope for Each Binding

> **Snapshot.** Exported 2026-12-15 from the live doc https://claude.ai/artifact/VrfUTMj9AMAsigffpzHuqC (doc revision 8). Status: adopted in part. The scope field on every binding and the reach field on every claim are adopted through Component Contracts C0 (`load_manifest`, `Claim.new`). County and cross-border commuting-zone data (the *Should* changes to SD-2, SD-3 and SD-6) are deferred. Everything else is draft: do not build it without a decision record.

Dec 4, 2026 · @Tim Rochford · Draft for review. Amends the Collective Binding Specification, rev 2.

## Purpose

Amendment A1 replaces the single arena boundary in CBS §2.1 with a scope declared for each binding. Rules, administrative capacity and resource pools bind in different jurisdictions. Today a topic declares one boundary, so the analysis either holds actors fixed without noticing or applies measurements to areas they don't describe.

Three cases from the child care work show the gap:

- **Funding that bypasses the state.** Head Start money flows from the federal government straight to local grantees. A state-only arena holds those grantees fixed without saying so.
- **Capacity that binds below the state.** Where counties administer subsidy eligibility, processing capacity binds county by county. A statewide throughput rate averages away the county where the limit actually bites.
- **Pools that cross borders.** The care-worker pool binds at the commuting zone, which crosses county and state lines.

The same pattern appears in housing, health care, elder care, education, water, criminal justice and transportation, so A1 is written for the engine generally, not as a special case for child care. It changes what is declared and adds one inclusion rule. Claim categories and their ceilings are unchanged.

## Amended §2.1 Scope bindings

Replace the §2.1 table with the table below. The arena boundary row becomes the scope map, and two rows are added. The Change column is for review only and is dropped when the amendment is applied.

| Variable | What it fixes | Change |
| --- | --- | --- |
| Question | The collective outcome or feasibility question, stated as an observation or a conditional, never as a forecast | Unchanged |
| Time window | Observation period and sampling of the evidence | Unchanged |
| Decision horizon and consequence horizon | As in XS: how long a decision claim must hold, and when effects land | Unchanged |
| Objective set | For decision claims only: what a collective option is judged against, with weightings swept (XS BS-8) | Unchanged |
| Unit declaration | For each collective: *unitary actor*, *coalition* or *arena*, declared per question, time window and scope (§4) | Amended: scope added |
| Actor set | Which collectives are in scope, selected by the inclusion rule (§2.1a.2), and which are held fixed as environment | Amended: inclusion rule added |
| Scope map | For each binding, the jurisdiction or functional area over which it holds, with its class (§2.1a.1). The question's own scope is the *question scope*. Every other binding either declares its own scope or names the question scope; none inherits it silently | Replaces arena boundary |
| Scope relations | How the declared scopes relate to each other: nested, overlapping, crossing or disjoint. Each relation names the crosswalk that maps one scope onto another, or records that none exists | New |
| Jurisdiction profile | The checklist of jurisdiction classes, actor types and boundaries typical for the domain, taken from the domain library. Used as the starting candidate list for the actor set and scope map | New |
| Interface position | Which variables cross to or from the individual engine, and in which direction (§12) | Unchanged |

## New §2.1a Scope declaration

Insert after §2.1. Every binding carries a scope of one of the classes below. Actors enter the analysis by a single inclusion rule. Scopes are declared, related and rolled up under the rules that follow.

### 2.1a.1 Jurisdiction classes

| Class | Examples | What typically binds at this scope |
| --- | --- | --- |
| Federal | Federal agencies, federal funding programs | Funding streams and the rules attached to them; programs that bypass states |
| Tribal | Tribal nations and tribal program grantees | Sovereign rules and directly funded programs. A tribal scope sits alongside a state's, not inside it |
| Territorial | Puerto Rico, Guam, other territories | State-like for some programs, different for others; declared per program |
| State | Legislature, state agencies, licensing bodies | Statutes, licensing rules, rate schedules, state budgets |
| County | County human services, health departments, sheriffs | Administration and processing capacity where counties run programs |
| Municipal | Cities and towns | Zoning, building and fire codes, local licensing, local funding |
| Special district | School, water, hospital, transit districts; housing authorities | Single-purpose authority and capacity; districts are often the competing employer or provider |
| Regional or multi-state | Councils of governments, workforce boards, planning organizations, interstate compacts | Planning, coordinated funding, rules shared across states |
| Functional area | Commuting zones, labor market areas, housing markets, hospital referral regions, river basins, service areas | Pools and markets: where supply and demand actually meet |
| Non-governmental rule-setter | Accreditors, credentialing bodies, collective bargaining units, large private funders | Who counts as qualified, contracted rates, eligibility for private programs |

Governmental scopes overlap rather than nest cleanly. Functional areas usually cross governmental lines. A non-governmental rule-setter's scope is its membership or contract, not a territory.

### 2.1a.2 Inclusion rule

An actor enters the actor set if it holds authority, a veto or capacity at any link of the implementation chain, within the decision horizon and inside the scope of the binding that link depends on.

- Candidates start from the domain's jurisdiction profile. A profile entry left out of the actor set is recorded with the reason.
- An actor that fails the rule is held fixed as environment.
- A held-fixed actor with power to respond to an option raises a responder-held-fixed warning, and its fixed behaviour is bound with provenance *assumed*.

### 2.1a.3 Declaring scope for each binding

1. **Scope is where the binding holds, not where its data were collected.** The data's coverage is recorded separately, on the source record.
2. **Rules** take the scope of the issuing authority, narrowed by any exemptions, waivers or opt-outs.
3. **Capacity** takes the scope of the unit that holds the stock or performs the throughput. A rate measured at a coarser scope carries an assumption that it applies evenly within that scope. The assumption is swept or flagged.
4. **Pools and markets** take a functional area, named with the source of its delineation. The choice of delineation is stipulated and recorded with its alternatives.
5. **Mismatched coverage.** Where a source covers a different area from the binding, the value is mapped through a declared crosswalk. Its provenance becomes *estimated*, not *measured*.
6. **Claim reach.** A claim states its reach explicitly. That reach may not exceed what every binding it depends on covers. Any part of the reach that no binding covers is recorded as an open limit.
7. **Who declares.** Scope is stipulated by a human. Where it is contested, alternatives are recorded, and conclusions sensitive to the choice are swept over them.

### 2.1a.4 Nested bindings and roll-up

A topic may hold a parent manifest and one child binding per jurisdiction.

- **What children inherit:** candidate explanations, structural bindings, domain routines, mechanism-type templates and the jurisdiction profile.
- **What children never inherit:** measured values, mechanism typings, capacity transfer assumptions and comparability declarations. A value carried from another jurisdiction is *imported* and needs a comparability declaration (§9).
- **Roll-up is not summation.** A parent verdict is computed at the parent scope, never by adding child verdicts.
- **Cross-boundary quantities.** Quantities that cross child boundaries, such as a shared worker pool or a federal lever, are owned once: at the parent, or as a shared measured primitive. The §12.1 rule applies between children: two children may not derive the same quantity under different assumptions and count their agreement as corroboration.
- **Rolling up exclusions.** An accounting exclusion rolls up only when its identity is additive across children and no cross-boundary flow is left out.
- **Sovereign scopes.** Tribal nations are siblings of states in the tree, not their children.

## Consequential amendments

A1 touches 14 places in CBS and five in other documents. The most important is the sourcing order: the scope map now comes before the actor set, because the inclusion rule depends on it.

| Document and section | Change |
| --- | --- |
| CBS §2.2 Actor and authority inventories | Each actor and each formal power is recorded with its scope |
| CBS §2.5 Evidential bindings | Each source record carries its coverage scope, kept separate from the scope of the bindings it supports |
| CBS §4.1 Unit declaration | Declared per question, time window and scope. The same agency can be unitary within one county and part of an arena across the state |
| CBS §5.1 Provenance failures | Stipulated: a scope drawn so that a veto holder or responder falls outside it. Imported: a value carried across scopes without a crosswalk |
| CBS §5.2 Sourcing order | Becomes `scope & unit → scope map → actor set → authority → veto map → binding mechanisms → capacity → information structure → internal aggregation → game family → payoffs` |
| CBS §7.2 Capacity inventory | Each link records the scope of the unit that holds the stock or performs the throughput |
| CBS §9 Comparative inference | The comparability declaration names the jurisdiction class of each case. A comparison across classes, such as county to state, is declared explicitly |
| CBS §10 Claim categories | A fourth collective field, *reach*, joins unit declaration, binding mechanism and game family |
| CBS §12.1 Variable states | A shared measured primitive carries a scope. Using it at another scope requires a crosswalk |
| CBS §13.1 Subscriptions | Claims subscribe to events at every scope in the scope map: county rules, municipal codes, compact amendments, accreditor standards, not only those at the question scope |
| CBS §15 Delegation | New rows: scope map and relations (agent drafts from the jurisdiction profile, human ratifies); applying the inclusion rule (agent, human ratifies each omission); crosswalks (agent, with typed units); functional-area delineation (agent drafts alternatives, human selects) |
| CBS §16 Manifest | The `arena:` line is replaced by `scope_map:` and `scope_relations:` blocks (see the worked fragment below) |
| CBS §18 Own bindings | Add A1's bindings, listed below |
| CBS §19 Amendments | Add the JWC, BS, demonstrator and white paper changes in this table |
| JWC §4.4 Claim record | Add *reach* to the collective fields |
| JWC §12 Tripwires | Add: a claim whose reach exceeds the scope of a binding it depends on; an actor with authority inside the scope held fixed without a warning; a value used outside its scope without a crosswalk |
| BS §1 Scope bindings | Population and setting bindings that refer to a jurisdiction use the classes in §2.1a.1, so the two engines share one vocabulary at the interface |
| Demonstrator requirements | A-1 records the scope map. K-4 cites the inclusion rule. *Should:* SD-3 adds county administration for one program, and SD-2 and SD-6 add a commuting zone that crosses the state line, so S7 can show a pool wider than the state |
| Strategic white paper §11 | Add jurisdiction profiles and scope maps to the potential durable assets |

## Worked fragment: the synthetic child care state

This illustrative fragment is for the demonstrator's question. It replaces the `arena:` line of a §16-style manifest. Names and identifiers are synthetic.

```yaml
scope:
  question: >
    Can the proposal add T staffed slots in the state within three years,
    and under what conditions does it fail?
  question_scope: {class: state, id: synthetic_state}
  jurisdiction_profile: childcare-us-v1

scope_map:
  - binding: staff_to_child_ratios
    scope: {class: state, id: synthetic_state}
  - binding: ccdf_eligibility_rules
    scope: {class: federal, id: us}
    narrowed_by: state_plan_options
  - binding: subsidy_processing_capacity
    scope: {class: county, id: each_county}
    source_coverage: state            # only statewide throughput recorded
    within_scope_uniformity: assumed  # swept across counties
  - binding: head_start_funded_slots
    scope: {class: federal, id: us}
    delivered_at: {class: functional_area, id: grantee_service_areas}
  - binding: care_worker_pool
    scope: {class: functional_area, id: commuting_zones}
    delineation: federal commuting zones   # stipulated; alternative: metro areas
  - binding: tribal_child_care_program
    scope: {class: tribal, id: nation_a}

scope_relations:
  - {scopes: [county, state], relation: nested, crosswalk: county_codes}
  - {scopes: [commuting_zone, state], relation: crossing,
     crosswalk: county_to_commuting_zone, out_of_state_share: estimated}
  - {scopes: [tribal, state], relation: sibling, crosswalk: none}  # measurement gap

actor_set:
  - {actor: head_start_grantees, included: capacity at the delivery link}
  - {actor: county_subsidy_offices, unit: arena, included: processing capacity}
  - {actor: neighbouring_state_pre_k, held_fixed: true,
     warning: responder_held_fixed, provenance: assumed}
  - {actor: municipalities, omitted: true,
     reason: no zoning limit found within horizon, review_trigger: zoning amendments}
```

What the fragment changes in the readout:

- **The S2 staffing exclusion still holds.** Its worker ceiling gains a loss term for staff who commute to pre-K jobs in the neighbouring state, and that term is labelled *estimated*.
- **The processing capacity limit is reported for each county.** The binding county is shown, not the state average, and the assumption of even capacity within the county is swept.
- **Head Start slots enter the plan totals** as a federal lever, not as part of the state's environment.
- **The tribal program is recorded as a measurement gap.** No crosswalk exists, so it generates a research opportunity, not a silent omission.

## A1's own bindings

These rows are added to CBS §18.

| Binding | Class | What changes if it is wrong |
| --- | --- | --- |
| The ten jurisdiction classes are exhaustive enough for practice | Assumed | New classes are needed; bindings are mis-scoped until reclassified |
| Governmental scopes form a tree with sovereign siblings, crossed by functional areas | Assumed | A general graph replaces the tree, and the roll-up rules need revising |
| Authority, veto or capacity at an implementation link is the right test for inclusion | Stipulated | Actors who shape outcomes only through influence are missed. They currently enter through framings (RFA), not the actor set; revisit if they turn out to shape vetoes |
| Crosswalks exist for most pairs of scopes | Assumed | Many values become *estimated* rather than *measured*, and measurement-gap records multiply |
| Jurisdiction profiles can be kept current for each domain | Assumed | Stale profiles miss new actors. Profiles subscribe to structural changes such as new districts, compacts and devolved programs |
| The roll-up condition for exclusions (additive identity, no cross-boundary flow left out) is strict enough | Stipulated | Parent-level exclusions are overstated. Tripwire: a rolled-up exclusion that has no flow check |
| Declaring a scope for every binding is affordable | Assumed | Manifest cost rises. Bindings that name the question scope keep the cost low, since they need one line each |

## Open questions

- [ ] Should the individual engine adopt the full scope map, or only the shared jurisdiction vocabulary at the interface (BS §1)?
- [ ] Which commuting-zone or labor-market delineation should be the default for the care-worker pool, and which alternative should be swept?
- [ ] Should tribal programs be in scope for the demonstrator, or recorded only as a measurement gap? Ask Kathryn Tout's colleagues how state child care data systems treat tribal grantees.
- [ ] Who maintains jurisdiction profiles, and are they core assets or domain-library assets in the core-and-rings split?
- [ ] Is the demonstrator's county and cross-border data (the *Should* change to SD-2, SD-3 and SD-6) worth its build cost before the first sessions?
- [ ] Does §2.1a.4 roll-up need its own tripwire set in JWC §12, or are the three tripwires listed above enough?
