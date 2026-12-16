# Fathom Demonstrator Requirements: Child Care

> **Snapshot.** Exported 2026-12-15 from the live doc https://claude.ai/artifact/3pNDuhc6gDGBtFNLfujHZo (doc revision 64), which includes the Dec 1 revisions (FR-K, FR-L, S11 and S12 as Must) and the settled delivery form. The architecture diagram is in `figures/demonstrator-architecture.png`. CBS Amendment A1 is not yet reflected in A-1 or K-4.

Dec 1, 2026 · @Tim Rochford

## Summary

The demonstrator is a small, working Fathom instance for one synthetic state's child care system. It must show analysts and decision makers nine things Fathom does that their current tools do not. The first is the headline: Fathom can rule a plan out, under conditions anyone can check, without first settling why child care is scarce.

It runs on realistic synthetic data shaped like real state records, so state data analysts can later swap in their own. It answers one legislative question, tests three or four plans against it, and keeps every figure traceable to its source.

The November 20 discussion set the direction. The researcher valued three things: tracking an interconnected problem, involving her data analysts, and a demonstrator on realistic synthetic data. She did not engage with the formal vocabulary. So this document leads each requirement with what a child care analyst would see, then gives the formal statement that design and engineering will build against.

**How to read it.** Sections on the promise, stakeholders and scope are written for people who know child care but not Fathom. Sections on requirements, records and logic carry the formal language, with spec references (SDF, BS, JWC, CBS, RFA). The traceability matrix ties each stakeholder need to a claim, the requirements that deliver it, and the scenario that proves it.

**Priority labels.** *Must* = needed to show the promise; the demonstrator fails without it. *Should* = strengthens the case; cut only under time pressure. Anything else is a non-goal.

## The promise to demonstrate

The demonstrator succeeds if a child care analyst leaves able to say: "I can now act on what is firmly known, see exactly where the rest depends on something unsettled, and know which study would settle it." Nine demonstration claims make that concrete. Each is something a viewer can watch happen on screen.

| ID | What the viewer sees (plain language) | Why it matters in child care | Material impact |
| --- | --- | --- | --- |
| D1 | **It rules things out before it predicts.** A plan is shown unable to reach its target, by arithmetic on staff, ratios and training time, whichever explanation of the shortage is right. | Debates over affordability, workforce or awareness can stall a decision that does not depend on them. | Budget staff can drop a plan that cannot work without waiting for the causal debate to end. |
| D2 | **It gives plain verdicts on plans.** Each plan gets one of: *holds up*, *misses the target*, *depends on X (watch this, look again on this date)*, or *cannot tell yet (this would tell us)*. Waiting is assessed too. | Legislators need an answer they can act on, and to know what delay costs. | Decisions come with their conditions, a warning signal and a review date attached. |
| D3 | **It shows the choices hidden in the question.** Licensed versus staffed slots, which families count as eligible, which workers count as supply: each is labelled as a choice, with its source. | Licensed capacity overstates usable slots; a target set in one unit is judged in another. | No figure passes as fact when it was a choice. Disputes about definitions separate from disputes about causes. |
| D4 | **It keeps competing explanations side by side, and absorbs new ones.** An analyst adds a factor (care that does not fit work hours; arrangements that break within months) and sees what it changes and what it does not. | Experts can name "12 more things that should go in." Today each one reopens the whole analysis. | The analysis grows without restarting. Each new factor is tested against each decision. |
| D5 | **It tells "can't" apart from "won't."** Every limit on a family, provider or agency is labelled by what makes it bind: arithmetic, capacity, a rule, or a habit that could change. | A stated preference for home care can vanish once a free center slot appears. A provider "choosing" not to expand may be blocked by licensing throughput. | Providers and agencies get citable evidence about which rules really bind, which supports changing them. |
| D6 | **It tracks the connected system.** Child care, elder care, disability care and public pre-K draw on the same pool of workers. A plan that hires from that pool is flagged as moving a shortage, not closing it. | Oklahoma's wage-parity effort lost infant and toddler teachers to public schools anyway. | One workforce study can inform four plans at once. Plans stop quietly assuming the same workers. |
| D7 | **It stays current.** When a rule, rate or system changes, every conclusion that leaned on it is flagged for review automatically. | Ratio rules, subsidy rates and federal requirements change; old analyses keep circulating. | Agencies and staff see which conclusions a change affects, the day it happens. |
| D8 | **It names the study worth paying for.** Each open question becomes a costed study design, ranked by whether its result could change a plan. | Research money often buys precision nobody uses. | Funders and researchers see which study would change a decision, and by how much. |
| D9 | **It warns where a plan changes the game.** Before a plan is tested, the demonstrator flags where it opens or closes options for workers, families or providers, or removes the difference people were choosing on, and says what would show the effect starting. | In Oklahoma, closing the pay gap with public schools left hours, workload and summers off to decide, and teachers left. As Steve Rosenberg put it, nobody thought about it "until it started to happen." | Decision makers see where a plan's result rests on behaviour the records have never shown, and get an early signal instead of a surprise years later. |

One property runs under all nine: **it says "cannot tell" when it cannot.** The demonstrator proves this with a two-world test (see Synthetic data and scenario S10).

## Stakeholders and their needs

The state is the most likely main user: it has the system view and the legislation, but often lacks integrated data and the tools to use it. The demonstrator is therefore built around a state agency analyst answering a legislature's question, with other stakeholders watching the same record. Needs below come from the stakeholder interactions model and the benefit rankings; "top benefit" is that group's rank-1 item.

| Stakeholder | Need, in their words | Top benefit (rank) | What the demonstrator must show them | Claims |
| --- | --- | --- | --- | --- |
| **State child care agency analysts** (primary user) | "We have the records but not a system view. When a rule changes, which of our numbers still hold?" | Flags conclusions when their footing changes (1); shows what institutions can deliver (3) | Their own kinds of records joined into one auditable picture; an audit of each series (licensed vs staffed); flags when a rule changes | D3, D5, D7, D6 |
| **Legislative and fiscal staff** | "Will this proposal reach its target? What happens if we wait a year? What will it do that we haven't thought of?" | Plain verdicts on plans (1); what institutions can deliver (2) | A verdict per plan with its conditions, what to watch, a review date, and the cost of waiting; warnings where a plan changes other people's choices. Nothing shown to them before others | D2, D1, D5, D9 |
| **Child care researchers and their data analysts** (e.g., workforce research centers) | "Track this interconnected problem so I stop losing factors. Let my analysts work in it." | Names gaps with the study that would fill them (1); competing explanations side by side (2) | An analyst adds an explanation or factor and sees what it changes; costed study designs; realistic data they can critique; warnings on effects the records cannot size | D4, D8, D6, D9 |
| **Provider and workforce organizations** | "Show which rules actually stop us expanding, in a form we can cite." | Tells can't from won't (1); what institutions can deliver (2) | A typed inventory of the rules that bind them; workforce limits beyond pay (difficulty of infant work, career paths) | D5, D6 |
| **Families and care workers** (represented, not simulated) | "Count what actually works for us: hours, location, trust, type of care." | (Represented through sentinel panels and data) | Demand-side explanations beyond awareness: fit, durability, refusals of offered care. Their views come only from data labelled *elicited*, never simulated | D4, D5 |
| **Advocates, journalists, teachers** | "Where does the disagreement actually start?" | Competing explanations side by side (1) | The consensus core apart from the contested part; labels that cannot be stripped | D4, D3 |
| **Funders (seed, science, commissioners)** | "What will this money change?" | Names gaps with the study that would fill them (1) | A ranked menu of studies, each with cost and the verdict it could change | D8 |

Two stakeholder rules from the interactions model apply inside the demonstrator. Every viewer sees the same claims and labels at the same moment; no audience gets a private or reworded version. And no stakeholder, including whoever commissions the question, can set or edit a verdict or evidence label.

A third rule comes from the Rival Framings and Arbitration specification (RFA): any party can submit its own framing of the problem. The demonstrator splits it into the parts evidence can settle and the parts it cannot, and handles every party's framing by the same rules (FR-L).

## Scope of the minimum demonstrator

One synthetic state, one legislative question, four plans, one three-year horizon. That is enough to show all nine claims; anything wider adds build cost without adding a new kind of evidence.

**The question.** A legislature asks whether a proposal will add a target number of child care slots within three years. The target is scaled to the synthetic state, in the spirit of the essay's 10,000 slots for Wisconsin. The goal and horizon are set by the questioner and recorded as theirs.

**The plans tested.**

1. **Status quo.** No new action; always present as a baseline row.
2. **Subsidy only.** Raise subsidy payment rates.
3. **Revised plan.** Subsidy plus a wage supplement for care staff plus a funded apprenticeship route. Variant 3b (used in S12): the wage supplement is set at parity with public pre-K pay and paid only to staff who hold a specified credential.
4. **A plan from a different party** *(Should)*. For example, a provider association's proposal centered on compensation and career paths, or an agency's proposal centered on take-up by eligible families.

**Explanations kept in play.** Affordability; workforce (pay); workforce beyond pay (difficulty of infant work, career paths, home-based providers not pressing for pay); awareness of eligibility; fit (hours, location, trust, type of care); durability (arrangements that break within months); refusal of offered care. Parental leave is a connected policy that lowers demand for infant care.

**Connected systems.** Elder care, disability care and public pre-K / K-12, represented only as competing employers drawing on the same pool of workers.

| In scope | Out of scope (see Non-goals) |
| --- | --- |
| Synthetic data mirroring real state record structures | Real or identifiable data |
| Constraint, capacity and accounting analysis (the cheap, strong tiers) | Game-theoretic sweeps of institutional strategy |
| Demand-side take-up and fit, as constraints on families | Structural estimation of individual preferences (full SDF strata) |
| Verdicts, trigger cards, cost of waiting; second-order warnings on plans (choice-set changes, hidden attributes, out-of-range inputs, shared pool, responders held fixed) | Forecasts, probabilities, recommendations; a size for a second-order effect the records cannot identify |
| Change events and dependency flags | Live data feeds |
| Costed study menu | The public funding and allocation mechanism (shown as a static mock at most) |
| AI-drafted, human-ratified constraint inventory *(Should)* | Autonomous AI analysis or simulated respondents |

## Synthetic data requirements

The synthetic data must be realistic enough that state data analysts recognize their own records, and structured so they can later replace it with real extracts. It must also carry known, planted mechanisms, so the demonstrator can be checked against a truth the viewers cannot see.

### Datasets

| ID | Synthetic dataset | Mirrors (real-world analogue) | Key fields |
| --- | --- | --- | --- |
| SD-1 | Licensing register | State child care licensing database | Provider ID, type (center, family, group), region, licensed capacity by age band, licence dates |
| SD-2 | Workforce register | State workforce registry; wage surveys | Staff ID, provider, role, qualification, hourly wage, hire and exit dates, next employer sector |
| SD-3 | Subsidy administrative records | CCDF case records | Family ID, eligibility basis, application, authorization, provider, start and end dates of each arrangement |
| SD-4 | Household file | Census household survey; national early care household survey | Children by age, parents' work hours and schedule, location, income, eligibility, belief about own eligibility, current and preferred care type |
| SD-5 | Training pipeline | Credential and apprenticeship records | Enrollments, completions and time to qualify, by program and year; the sectors and roles each credential qualifies a holder for |
| SD-6 | Connected sectors | Labor-market wage and employment series | Hires, wages and vacancies in elder care, disability care, public pre-K and K-12; job attributes by sector (daily hours, annual calendar, age group served, credential required) |
| SD-7 | Rules and instruments | Licensing rules; subsidy rate schedule; statutes | Staff-to-child ratios by age, rates, eligibility thresholds; each as a dated text with its source |
| SD-8 | Change-event feed | Register of rule and system changes | Dated events used in scenarios S6 and S12 (for example, a ratio amendment or a pre-K wage-parity law) |

### Required realism

- **DR-1 (Must).** Records span at least ten synthetic years so "most favorable historical rate" bounds can be computed.
- **DR-2 (Must).** Staffed capacity sits measurably below licensed capacity, with rooms closed for lack of staff alongside waitlists.
- **DR-3 (Must).** Subsidy reaches roughly 14–15% of eligible families, and median care wages sit near $13 an hour, matching figures raised in the November 20 discussion.
- **DR-4 (Must).** Infant care is the most staff-intensive age band under the ratio rules.
- **DR-5 (Must).** Workers flow between child care and the connected sectors, including to public pre-K when its pay rises.
- **DR-6 (Should).** Demand-side patterns: care that does not fit work schedules; arrangements that end within months even when subsidized; a stated preference for home care that falls when a free center slot is offered; regional mismatch between new slots and waiting families.
- **DR-7 (Must).** Every dataset, chart and export is watermarked *synthetic*, and every figure is described as illustrative.
- **DR-8 (Must).** Schemas, field names and code lists follow real state conventions closely enough that a real extract can be mapped with a documented crosswalk. Validated by researchers' data analysts before build.

### The two-world test

- **DR-9 (Must).** Generate two synthetic worlds, A and B, that produce the same published aggregates but run on different planted mechanisms. In World A, unused eligibility comes mostly from families not knowing they qualify. In World B, it comes mostly from care that does not fit their hours or location.
- **DR-10 (Must).** Analysts and the demonstrator see only the observable records, never which world they are in. The planted mechanism is held by a test owner outside the build team.

The test passes when Fathom gives the same verdicts in both worlds wherever the evidence cannot tell them apart, reports *cannot tell yet* where the plan's success turns on the difference, and names a study that would separate them. A demonstrator that confidently picks a world from aggregates alone fails. This is the clearest proof of the property analysts doubt most: that the system knows what it does not know.

### The planted second-order effect

- **DR-11 (Must).** Plant the Oklahoma mechanism. Public pre-K jobs carry non-wage advantages over infant and toddler care (shorter days, a school-year calendar, less physically demanding work). Throughout the ten historical years, public pre-K pay stays well above child care pay, so moves between the two sectors are driven by the pay gap, and the non-wage advantages cannot be weighed from the records. Workers who complete the credential in SD-5 become eligible for public pre-K roles. When the parity event in SD-8 closes the gap, exits from child care to public pre-K rise, concentrated among credentialed infant and toddler staff.
- **DR-12 (Must).** The planted weight on the non-wage advantages, and the credential's effect on eligibility, are held by the test owner (DR-10) and never visible to the build team. The data must be generated so that no fit to the pre-event records can recover the weight.

## Functional requirements

Each group opens with what a child care analyst experiences, then lists the formal requirements. Terms in the formal statements are defined in the Formal and technical requirements section and the Glossary.

### FR-A. Posing and checking the question

*Plain:* Before any analysis, the analyst sees whether the question is well posed, which hidden choices it contains, and what each choice would change.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| A-1 | Record the question, objective set, decision horizon and target unit in a binding manifest, each with provenance class *stipulated* and the stipulating party named. | Must | D2, D3 |
| A-2 | For each measured outcome, list the alternative measurement definitions (e.g., licensed vs staffed capacity) and show the outcome value under each. | Must | D3 |
| A-3 | Run a measurement and decomposition check before any mechanism is named, and report whether the apparent gap is real, definitional or compositional. | Must | D3 |
| A-4 | Never alter the questioner's goal; where a definitional choice changes a verdict, report the verdict under each definition. | Must | D2, D3 |
| A-5 | Record competing framings of the problem from named parties (legislature, agency, provider association, family advocates) in a framing register, each decomposed and handled under FR-L and the Rival Framings and Arbitration specification (RFA). | Must | D4 |

### FR-B. Sources and provenance

*Plain:* Every number can be clicked back to where it came from, and to whether it was observed, estimated, assumed or chosen.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| B-1 | Attach one of six provenance classes (stipulated, measured, elicited, estimated, assumed, imported) to every binding and every input value. | Must | D3 |
| B-2 | Link every displayed figure to its source record, transformation and data version, reachable in no more than three steps. | Must | D3 |
| B-3 | Display *de jure* and *de facto* separately: a rule's text is *measured as rule*; that it binds is a separate typed claim with operational evidence. | Must | D5 |
| B-4 | Label any figure from another jurisdiction as *imported*, with a comparability declaration. | Should | D3 |
| B-5 | Reject any input derived from AI-simulated respondents, officials or populations. | Must | all |

### FR-C. Explanations and new factors

*Plain:* The competing explanations of the shortage sit side by side. An analyst can add a new one and immediately see which verdicts it changes.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| C-1 | Hold an explanation ensemble of at least the seven accounts in Scope, each as a whole account with its variables, scope, assumptions and provenance. | Must | D4 |
| C-2 | Display the consensus core (what all accounts imply) separately from the contested structure (where they diverge). | Must | D4 |
| C-3 | Let an analyst add an account or factor through a form, without developer help, and bind it in the manifest with provenance. | Must | D4 |
| C-4 | On adding an account, rerun all affected verdicts and report, per verdict, *unchanged*, *changed (from → to)*, or *now open*. | Must | D4, D2 |
| C-5 | Retire an account only on a recorded discriminating result; keep retired accounts visible with the result that retired them. | Should | D4 |

### FR-D. Constraints, capacity and institutions

*Plain:* The analyst sees what families, providers and agencies cannot do within the horizon, why, and how firm each limit is.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| D-1 | Maintain a constraint inventory in which each constraint is typed by binding mechanism (accounting identity, empirical capacity, technical system, external enforcement, internal governance, professional norm, distributed strategic enforcement, convention). | Must | D5 |
| D-2 | Assign each constraint its claim ceiling by mechanism type (e.g., only accounting identities support unconditional exclusion). | Must | D1, D5 |
| D-3 | Compute accounting bounds (staff × ratio ≥ slots, by age band) and capacity bounds (workforce growth, licensing throughput) from records, each with its historical range and transfer assumption. | Must | D1 |
| D-4 | Separate announcement, authority and capacity for each implementing body along the implementation chain. | Should | D5 |
| D-5 | Represent family-side limits (schedule fit, location, eligibility belief) as constraints on the choice set before any preference is inferred, enforcing the sourcing order. | Must | D5 |
| D-6 | Show, for any constraint, what would relax it and at what cost, without choosing among relaxations (e.g., looser ratios trade capacity against quality). | Must | D1, D5 |

### FR-E. Plan testing and verdicts

*Plain:* Each plan gets a plain verdict with its conditions, what to watch, when to look again, and what waiting costs.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| E-1 | Evaluate every plan, including the status quo, across every live account and every declared scenario of the held-fixed conditions. | Must | D2 |
| E-2 | Assign each plan exactly one verdict class: *holds up*, *misses the target*, *depends on \[named variable\]*, or *cannot tell yet*, using the rules in Verdict logic. | Must | D2 |
| E-3 | Issue an exclusion only when the upper bound on supply is below the lower bound on need, under stated conditions; publish both bounds and the conditions. | Must | D1 |
| E-4 | Attach to every *depends on* verdict a trigger card: indicators to watch, warning threshold, and review date. | Must | D2, D7 |
| E-5 | Show the cost of waiting for each option, including the status quo (e.g., each year without pipeline expansion delays the earliest feasible date by about a year). | Must | D2 |
| E-6 | Mark each option's reversibility and whether an error would reveal itself before the review date. | Should | D2 |
| E-7 | State each verdict's reach ("holds for the child care target only") and what it does not cover ("covers starting, not scale"). | Must | D2, D6 |

### FR-F. The connected system

*Plain:* Plans in other sectors that rely on the same workers show up as linked, so one shortage is not counted as solved twice.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| F-1 | Model the care-worker pool as a shared measured primitive drawn on by child care, elder care, disability care and public pre-K/K-12. | Must | D6 |
| F-2 | Flag any verdict whose success draws workers from the shared pool, and limit its reach accordingly. | Must | D6 |
| F-3 | Show shared vulnerable assumptions across plans in different sectors, and the single study that would inform all of them. | Must | D6, D8 |
| F-4 | Prohibit two components from deriving the same quantity from different assumptions and presenting agreement as corroboration. | Must | D6 |

### FR-G. Staying current

*Plain:* When a rule or rate changes, the analyst sees exactly which conclusions are affected and why.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| G-1 | Maintain a dependency graph from every claim to the measurements, rules, assumptions and accounts it rests on. | Must | D7 |
| G-2 | Subscribe claims to the events they depend on; on a matching event from SD-8, set affected claims to *under reassessment* within the same session. | Must | D7 |
| G-3 | Keep warrant state and validity state as separate fields and render them differently (a strong-but-stale claim never looks like a weak one). | Must | D7 |
| G-4 | When a claim stops holding, record which of three cases applies: dependency changed, outcome inside the published set, or analysis wrong. | Should | D7 |

### FR-H. Research opportunities

*Plain:* Each open question becomes a study proposal with a price and a statement of what its result could change.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| H-1 | Generate a research-opportunity record for every *depends on* and *cannot tell yet* verdict: discriminating design, indicative cost, and which verdicts each possible result would move. | Must | D8 |
| H-2 | Rank opportunities by decision relevance (verdicts that could change), not by statistical precision gained. | Must | D8 |
| H-3 | Record measurement gaps (things not measured at all) as their own records, eligible for a protected share. | Should | D8 |

### FR-I. Presentation and audit

*Plain:* Every viewer sees the same thing, in plain words first, with the formal record one click away.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| I-1 | Present four views: possibility map, option screen (plans × accounts), trigger cards, and research menu. | Must | all |
| I-2 | Lead every label with its plain name and show the formal term on demand. | Must | all |
| I-3 | Link every rendered claim to its full claim record. | Must | D3 |
| I-4 | Render identical claims, labels and scope to all audiences; allow re-wording of explanations but never of labels or scope. | Must | all |
| I-5 | Never display an unconditional forecast, a probability without a warranted model, or a recommendation of which plan to adopt. | Must | all |

### FR-J. AI assistance with human ratification *(Should)*

*Plain:* AI drafts the tedious parts; a named person approves each judgment before it counts.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| J-1 | Let an AI agent draft the constraint inventory and mechanism typing from SD-7, with alternatives, held as drafts until a named person ratifies them. | Should | D5 |
| J-2 | Let an AI agent propose candidate explanations, recorded as proposals with their origin. | Should | D4 |
| J-3 | Reserve to people: scope, framing adoption, mechanism-type ratification and claim-category assignment, each with the ratifier and date in the audit field. | Must (if J-1 or J-2 built) | all |

### FR-K. Second-order warnings

*Plain:* Before a plan is tested, the analyst sees where it changes what other people can choose, or removes the difference they were choosing on. These are the places where the records cannot say how people will respond. Each warning comes with the signal that would show the effect starting.

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| K-1 | **Choice-set change.** For each plan, compute the options added or removed for every actor type in the actor inventory by changes to eligibility, credentials, licensing or rules, and show them before any verdict (e.g., a credential required for the wage supplement also qualifies the holder for public pre-K roles, per SD-5). | Must | D9, D5 |
| K-2 | **Hidden attribute exposed.** Raise a warning when a plan narrows or closes the gap on an attribute that has driven historical choices between two options, and the options also differ on attributes that did not vary enough in the records to be weighed. Name those attributes and state that their influence is *not measured*, not zero. | Must | D9 |
| K-3 | **Outside the observed range.** Raise a warning when a plan moves any input beyond its historical range in the records (DR-1), and mark every bound that relies on extrapolating past that range. | Must | D9, D1 |
| K-4 | **Responder held fixed.** Raise a warning for every actor in the authority inventory with power to respond to the plan (set wages, prices, eligibility or hiring) that the manifest holds fixed as environment, and show that binding with provenance *assumed* (e.g., a school district raising aide pay; providers raising tuition when subsidy rates rise). | Should | D9, D5 |
| K-5 | **Shared pool.** Treat the shared-pool flag of F-2 as a warning type, and show all warnings for a plan together on the option screen and in the plan's claim record. | Must | D9, D6 |
| K-6 | Attach to every warning a trigger card naming the indicator that would show the effect starting, a threshold and a review date (e.g., the share of child care leavers whose next employer is public pre-K, from SD-2). Record a warning with no measurable indicator as a measurement gap (H-3). | Must | D9, D2, D8 |
| K-7 | Generate each warning by rule from the manifest, the constraint and authority inventories, and the records, with the rule and evidence that fired it shown. Never estimate the size of an effect whose driving weight the records cannot identify: a plan whose verdict turns on such a weight receives *depends on* or *cannot tell yet* (see Verdict logic). | Must | D9, D2 |
| K-8 | Let an analyst add an anticipated consequence directly (e.g., a precedent from another state, or a domain expert's report), recorded as an account with provenance *imported* or *elicited* and rerun under C-4. | Should | D9, D4 |

### FR-L. Rival framings

*Plain:* Any party (the agency, a provider association, family advocates, employers) can put in its own framing of the problem. The demonstrator splits it into the parts evidence can settle and the parts it cannot, answers each party's question from the same record, and shows every party first what they already agree on. Rules: Rival Framings and Arbitration specification (RFA).

| ID | The demonstrator shall… | Priority | Claim |
| --- | --- | --- | --- |
| L-1 | Decompose each submitted framing into observations, question, causal accounts, objectives, levers and factors (RFA §1). Hold the decomposition as a draft until the submitting party confirms it and an analyst ratifies it; record any objection. | Must | D4 |
| L-2 | Restate each party's question as an observation or a conditional, accepted by the party. Give every question in the question set its own verdicts; never merge questions into one. | Must | D2, D4 |
| L-3 | Admit a party's causal account to the ensemble only if it implies an observable difference from every rival; otherwise record it in the ontology margin with what would make it testable. The submitting party's identity, size or number of endorsers never affects a warrant label. | Must | D4 |
| L-4 | Record each party's objective set as stipulated by that party. Sweep weightings across all parties' objectives, and report each plan as holding under every party's objectives, under some (naming whose), or under none. | Must | D2 |
| L-5 | Build each party's option set from its authority inventory. Route options a party can only propose to the holder of the authority, with that holder's veto map. | Should | D5 |
| L-6 | Open every party's view on common ground: the exclusions, bounds and consensus core that hold under every framing. Then show where its framing forks from each other party's, labelled by dispute kind: measurement, causal, value, position or scope. | Must | D4, D1 |
| L-7 | Place every factor any party raises (in the core, connected system, held fixed and screened, out of scope with reason, or not yet representable). Give each party a "where did my factor go" view showing each placement and whether it changed any verdict. | Must | D4 |
| L-8 | Settle disputes by the RFA arbitration rule (§7): measurement by running both definitions; causal by evidence only, with each unresolved dispute generating a research opportunity; value never arbitrated; position by documentary and operational evidence; scope by the materiality screen. | Must | D4, D8 |
| L-9 | Record a party's statements and reported constraints as *elicited*, and check a reported constraint against operational records before it types a constraint (CBS §3). | Must | D5 |
| L-10 | Publish every party's view to every party at the same moment. Let any party contest a decomposition, placement or classification, and log the contest and its resolution. | Must | all |

## Formal and technical requirements

The demonstrator is a thin slice of the full architecture: both engines at their cheapest tiers, joined by a declared interface, writing to one Evidence Status Ledger. This section fixes the records, the verdict logic and the engine scope that functional and technical design will build against.

### Architecture

![Every view reads from one ledger; change events flag what they touch (demonstrator architecture · inputs, manifest, two engines, sweep, ledger, four views)](figures/demonstrator-architecture.png)

Records and analysts' additions enter through the manifest; both engines feed one sweep, and every view reads from the ledger. Change events go straight to the ledger, which flags the claims that depend on them.

### Core records

| Record | Purpose | Required fields | Basis |
| --- | --- | --- | --- |
| Binding manifest | Typed declaration of everything the analysis assumes | Question; objective set; decision and consequence horizons; target unit and alternatives; actor set with unit declarations; held-fixed systems with coarse states; interface variables with direction, lag and coupling regime; provenance class on every binding | BS §1; CBS §2, §16 |
| Source record | One per dataset or instrument | Source, version, extract date, transformation, synthetic flag, provenance class | BS §1.5 |
| Account | One competing explanation | Mechanism, variables, scope, assumptions, provenance, origin (human or AI-proposed), status (live or retired, with retiring result) | JWC §4 |
| Constraint | One limit on an actor | Actor, bound quantity, binding mechanism type, claim ceiling, historical range, transfer assumption, what relaxes it and at what cost, ratifier | CBS §3, §7 |
| Plan | One option, including status quo | Components, proposer, target, horizon, reversibility | JWC §8; CBS §14 |
| Claim (ledger entry) | One finding or verdict | Claim; warrant state; basis; provenance; depends-on; scope; live alternatives; excluded alternatives; discriminating design; validity state; evidence cutoff; audit. Collective claims add unit declaration and binding mechanism | JWC §4.4; CBS §10 |
| Trigger card | Turns a dependency into something to watch | Indicators, warning threshold, review date, linked claims | Strategic white paper §6 |
| Research opportunity | A costed way to move a claim | Question, discriminating design, indicative cost, claims each possible result would move, protected-share eligibility | White paper §8 |
| Event and subscription | Keeps claims current | Event type, date, source; subscribing claims; resulting validity change | CBS §13 |
| Framing entry | A party's view of the problem | Party; date; submitted text, verbatim; decomposition (observations, question, accounts, objectives, levers, factors); party confirmation; analyst ratification; linked actor entry; status; contests | RFA §2, §11; feedback assessment, gap 1 |
| Placement | Where a factor any party raised sits in the analysis | Factor; raised by; placement (core, connected system, held fixed and screened, out of scope, not yet representable); reason; materiality result; verdicts it could move; review trigger; ratifier | RFA §6, §11; BS §3.4 |
| Dispute | One disagreement between framings, and how it is being settled | Parties; kind (measurement, causal, value, position, scope); framing parts involved; resolution route; current state; linked research opportunity; panel review and dissent | RFA §7, §11 |
| Warning | One second-order effect a plan may set off | Plan; warning type (choice-set change, hidden attribute, outside observed range, responder held fixed, shared pool); affected actor; attribute or variable; rule that fired it; evidence (historical range, observed variation, eligibility change); identified or unidentified; linked trigger card; claims affected | SDF §6 and its note on attributes that do not vary; CBS §2 |

Warrant state and validity state are separate fields. Warrant: what the evidence licenses (e.g., accounting-excluded, capacity-bounded, directional, contested). Validity: whether that judgment still stands (current, aging, under reassessment, stale).

### Verdict logic

For plan *p*, target *T* (staffed slots by horizon *h*), live accounts *A*, and declared scenarios *S* of the held-fixed conditions, the engines return bounds on delivered staffed slots for every pair (*a*, *s*): a lower bound *L* and an upper bound *U*.

```latex
\text{misses}(p) \iff \forall a \in A,\ \forall s \in S:\ U_{p,a,s} < T \\
\text{holds up}(p) \iff \forall a \in A,\ \forall s \in S:\ L_{p,a,s} \ge T \ \wedge\ \text{no open limit} \\
\text{depends on}(p, v) \iff \text{some cells hold up, some miss, and variable } v \text{ separates them} \\
\text{cannot tell}(p) \iff \text{otherwise (bounds straddle } T \text{, or a required limit is unexamined)}
```

The staffing exclusion in the worked example is the special case below. The floor on staff needed minimizes over feasible age mixes *m* and ratio rules *r* by age band *b*. The ceiling on staff available sums, over every identified worker source *k*, the most favorable historical rate at the plan's wage *w*.

```latex
N_{\min} = \min_{m \in M} \sum_{b} \frac{\Delta\,\text{slots}_b(m)}{r_b}
\qquad
S_{\max} = \sum_{k \in K} \max_{t \in H} g_k(t, w_p)
\qquad
\text{exclude if } S_{\max} < N_{\min}
```

The exclusion carries the conditions *M*, *r*, *K*, *H* and *w*. Adding a worker source to *K* forces a recheck. *N*-min alone is accounting-excluded; the comparison with *S*-max is capacity-bounded, because it assumes the historical range *H* transfers.

An action verdict such as "begin pipeline expansion now" holds up when every feasible path to *T* within *h* requires it, under every live account. Its cost of waiting is the shift in the earliest feasible date per year of delay.

**Second-order warnings in the sweep.** Each unidentified weight flagged under K-2, and each out-of-range input flagged under K-3, adds a sweep dimension Θ spanning its admissible range, declared with provenance *assumed*. The quantifiers above then run over *A* × *S* × Θ. A plan holds up only if it holds up for every admissible value; where cells split along θ, the verdict is *depends on* θ, with the trigger card from K-6. Exits to a connected sector are a loss term in the worker-source rates *g*, so a choice-set change under K-1 that opens a new exit route adds a term and forces a recheck, as adding a source to *K* does.

**Rival framings in the sweep.** Each question *q* in the question set *Q* has its own target and bounds; questions that share a target quantity share bounds, so the arithmetic is done once. Every party's objective set is declared *stipulated* by that party, and together they form a weighting space *W*. Verdicts are computed per question over *A* × *S* × Θ × *W*. Where a plan's verdict class differs across *W*, it is reported by whose objectives it holds under (RFA §3.4), never collapsed to one class. Which party submitted an account or a plan never enters the computation.

### Engine scope

| Component | In the demonstrator | Claim categories it may produce | Deferred |
| --- | --- | --- | --- |
| Collective engine (CBS) | Implementing bodies (licensing regulator, subsidy agency, training providers) as declared units; accounting identities first; capacity inventory; binding-mechanism typing; light veto map; authority inventory used by K-4 | Accounting-excluded; capacity-bounded; mechanism-excluded | Game-family sweeps; equilibrium claims; unitary stress test *(Should)* |
| Individual engine (SDF, BS) | Families and workers through the constraint channel only: eligibility belief, schedule fit, location; worker entry and exit as bounded rates; per-actor choice-set deltas (K-1); unidentified attribute weights carried as swept ranges, never estimated (K-2) | Bounds; directional | Motive and belief estimation; strata dynamics |
| Interface | Funded slots by region → family choice sets (lag 1 year); worker entry and exit → capacity (annual, lagged); credentials → worker choice sets in connected sectors; care-worker pool as shared measured primitive | — | Simultaneous joint models |
| Sweep runner | Plans × accounts × scenarios × measurement definitions × unidentified-weight ranges | Verdict classes | Large-scale simulation |
| Ledger and dependency graph | All claims, warnings, dependencies, subscriptions, audit | — | Syndication feed |
| Warning generator | Rules for the five warning types run over every plan before the sweep; writes warning records and trigger cards to the ledger | Warnings (not verdicts) | Automated search for precedents in other jurisdictions |
| Framing register | Decomposed framings, question set, per-party objective sets, placements and disputes; feeds the sweep and the per-party views (FR-L) | None: framing entries, placements and disputes, not verdicts | Panel review workflow; automated decomposition without party confirmation |

### Non-functional requirements

| ID | Requirement | Priority |
| --- | --- | --- |
| NF-1 | Every output is reproducible from a manifest version and data version; both are shown on every view. | Must |
| NF-2 | Adding an account or factor and rerunning affected verdicts completes within a live working session. Proposed target: under two minutes. | Must |
| NF-3 | Manifest and ledger use open, documented schemas and export without loss. | Must |
| NF-4 | A data adapter layer lets real extracts replace synthetic data through a documented crosswalk, with no engine changes. | Must |
| NF-5 | The audit log is append-only and records who ratified each judgment, when, and any dissent. | Must |
| NF-6 | The demonstrator can run inside a host institution's secure environment without sending data out. | Should |
| NF-7 | Views meet common accessibility standards and lead with plain language. | Should |

## Demonstration scenarios and acceptance tests

Twelve scenarios make up the demonstration script; each is also an acceptance test. S1–S4 follow the worked example in order. S5–S7 show what analysts said they lacked: a way to absorb new factors, stay current, and see connected systems. S12 answers the question of unintended consequences. S10 is the integrity test and is run without an audience.

| ID | Scenario: what the audience watches | Passes when | Claims | Priority |
| --- | --- | --- | --- | --- |
| S1 | **Check the question.** The legislature's target is entered. The demonstrator shows licensed and staffed capacity side by side and how far apart they are. | Both definitions shown with sources; the gap traced to closed rooms; the target unit recorded as the questioner's choice | D3 | Must |
| S2 | **Rule a plan out.** Subsidy-only is tested against all seven explanations. | *Misses the target* under every account; staff floor and ceiling shown with conditions; an added worker source triggers a recheck | D1 | Must |
| S3 | **A conditional verdict.** The revised plan is tested. | *Depends on staffing* with the range of extra staff needed, a trigger card (vacancy rate, wage index, panel retention intent; warning sign; review date), and remaining limits marked *open* | D2 | Must |
| S4 | **The cost of waiting.** The status quo and "start pipeline expansion now" are assessed. | Pipeline expansion *holds up* for the child care target under every account; delay cost stated in time; reach limited to starting, not scale | D2 | Must |
| S5 | **Add a factor, live.** An analyst adds "care that doesn't fit work schedules" and "arrangements that break within months." | Added without developer help; each verdict reported as unchanged, changed or now open; the S2 exclusion unchanged and shown as such | D4 | Must |
| S6 | **A rule changes.** An event from the feed amends infant ratios, or enacts pre-K wage parity. | Every dependent claim flagged *under reassessment*; the dependency path shown; unaffected claims stay current | D7 | Must |
| S7 | **The shared pool.** Elder care, disability care and pre-K plans are loaded as competing employers. | Revised-plan verdict scoped to child care only; the shared assumption shown across four plans; one study shown informing all four | D6 | Must |
| S8 | **Can't versus won't.** Two "preferences" are examined: families preferring home care; providers not expanding. | Home-care preference shown to fall where a free center slot exists; provider non-expansion traced to licensing throughput (capacity-bounded) | D5 | Must |
| S9 | **What to study next.** The research menu opens. | At least two costed designs, ranked by which verdicts they could move; awareness and fit studies distinguished; one measurement gap listed | D8 | Must |
| S10 | **Two-world test** (run blind, results shown afterwards). | Identical verdicts in Worlds A and B wherever the data cannot tell them apart; *cannot tell yet* where success turns on the difference; a study named that would separate them | all | Must |
| S11 | **Rival framings.** Three parties submit framings: a provider association (compensation), the state agency (take-up) and a family advocacy group (fit). Each is decomposed and confirmed, then every party's view opens. | Each framing decomposed into its parts and confirmed; each party's question answered separately from the same evidence record; every view opens on the S2 staffing exclusion as common ground; take-up against compensation shown as a causal dispute with a named, costed discriminating study; provider viability against family access shown as a value dispute, swept, with verdicts reported by whose objectives they hold under; every factor raised has a placement; no label differs between parties' views | D4, D2, D8 | Must |
| S12 | **A plan changes the game.** Plan 3b (wage parity with public pre-K, tied to a credential) is loaded. Before any event, its warnings appear. The parity event from SD-8 then fires and the synthetic years run forward. | Before the event: a choice-set change (the credential opens public pre-K roles), a hidden-attribute warning (pay gap closed; hours, calendar and workload named as *not measured*) and a shared-pool warning, each showing the rule and evidence that fired it; the staffing verdict is *depends on* the unidentified weight, never *holds up*, and no size is given for the exit effect; a trigger card on next-employer sector from SD-2. After the event: the planted exits cross the trigger threshold within the first synthetic year, and the dependent claims go to *under reassessment*. The planted weight stays hidden from the build team throughout (DR-12) | D9, D6, D7 | Must |

Across every scenario, the run fails if any view shows an unconditional forecast, an unlabeled input, a probability without a warranted model, or a recommendation of which plan to adopt.

## Traceability matrix

Every stakeholder need reaches at least one Must requirement and one Must scenario. Read across a row to see how a need becomes something built and tested.

| Stakeholder need | Claim | Requirements | Scenario |
| --- | --- | --- | --- |
| Budget staff: "Will this proposal reach its target?" | D1, D2 | E-1, E-2, E-3, D-3 | S2, S3 |
| Budget staff: "What does waiting a year cost?" | D2 | E-5, E-6 | S4 |
| Budget staff: the same answer as everyone else, at the same time | all | I-4, I-5 | all |
| Agency analysts: "Which of our numbers still hold after a rule change?" | D7 | G-1, G-2, G-3, E-4 | S6 |
| Agency analysts: audits of their own series | D3 | A-2, A-3, B-1, B-2 | S1 |
| Agency analysts: what implementing bodies can actually deliver | D5 | D-3, D-4, B-3 | S8 |
| Researchers: track an interconnected problem without losing factors | D4, D6 | C-1, C-3, C-4, F-1, F-3 | S5, S7 |
| Researchers: involve their data analysts; realistic data | D3 | DR-1 to DR-8, NF-4, C-3 | S1, S5 |
| Researchers and funders: a costed study that would change a decision | D8 | H-1, H-2, H-3, F-3 | S9 |
| Providers: citable evidence of which rules bind | D5 | D-1, D-2, D-6, J-1 | S8 |
| Providers: workforce limits beyond pay | D4, D5 | C-1, D-5 | S5, S8 |
| Families and workers: counted by what works for them, never simulated | D4, D5 | C-1, D-5, B-5 | S5, S8 |
| Advocates and journalists: where the disagreement starts | D4 | C-2, I-2, I-3 | S2, S5 |
| Multiple parties: their framing of the problem heard | D4, D2 | A-5, C-1, L-1 to L-10 | S11 |
| State, providers and advocates: see what they already agree on before where they differ | D4, D1 | L-6, L-7, C-2 | S11 |
| Everyone: confidence that the system knows its limits | all | E-2, I-5, K-7, DR-9, DR-10 | S10, S12 |
| Budget staff: "What will this do that we haven't thought of?" | D9 | K-1 to K-7, F-2 | S12 |
| Researchers: see which effects the records cannot size, and what would show them starting | D9, D8 | K-2, K-6, K-7, H-3, DR-11, DR-12 | S12 |

## How success is judged

Success is judged by what viewers understand and would do differently, not by whether they were persuaded. A viewer who leaves more confident than the evidence warrants counts as a failure.

| ID | Measure | Proposed threshold | Who judges |
| --- | --- | --- | --- |
| SC-1 | Viewers can state what was ruled out and the conditions it rests on | At least 4 of 5 analysts, unprompted, after the session | Session facilitator, using a short written check |
| SC-2 | Viewers' confidence in each verdict matches its label (calibration, not agreement) | No viewer rates a *depends on* or *cannot tell* verdict as settled | Written check against the ledger's labels |
| SC-3 | An analyst traces any figure to its source | Within three steps, without help | Observed in session |
| SC-4 | A researcher's data analyst adds a factor and reads the result | Without developer help, within the session | Observed in S5 |
| SC-5 | The synthetic data is judged realistic | Data analysts who know state sources sign off on DR-1 to DR-8 | Researchers' data analysts |
| SC-6 | The two-world test passes | All S10 criteria met | Test owner outside the build team |
| SC-7 | Decision makers name a concrete use | At least one budget or agency participant names a pending decision they would bring | Follow-up interview |
| SC-8 | Zero integrity violations | No forecast, unlabeled input, invented probability or recommendation found in any view | Independent reviewer |
| SC-9 | Viewers can name, for plan 3b, the effect the records cannot size and the signal that would show it starting | At least 4 of 5 analysts, before the parity event is run | Session facilitator, using the SC-1 written check |
| SC-10 | Viewers from different parties can each name the common ground, the first point where their framings fork, and whether that fork is a causal or a value dispute | At least one participant from each of two parties, after S11 | Session facilitator, using the SC-1 written check |

Thresholds are proposals for the team to confirm. Sessions should run as working sessions with analysts at the controls, keeping presentation under a third of the time; the November 20 discussion produced its best material once the presenting stopped.

## Non-goals and guardrails

The demonstrator proves the method, not the platform. These are deliberately left out, and some are forbidden outright because showing them would undercut the promise.

**Not built (deferred to later phases):**

- Real or identifiable data, data-sharing agreements, or a host institution's secure environment beyond NF-6.
- Game-theoretic analysis of legislative or agency strategy, and equilibrium claims.
- Estimation of individual motives and beliefs (the full SDF strata).
- The public funding pool, equal-share allocation and citizens' panel; at most a static illustration.
- Syndication feeds, live data subscriptions and multi-state comparison.
- Automated search of other jurisdictions for precedents of second-order effects; analysts add these by hand under K-8.

**Never shown, in any form:**

- A forecast of how many slots the state will have, or a probability that a plan succeeds.
- A recommendation of which plan to adopt, or a change to the questioner's goal.
- AI-simulated parents, care workers or officials standing in for real people.
- A private or early view for any audience, including the commissioner of the question.
- A synthetic figure presented as a real finding.
- A size for a second-order effect whose driving weight the records cannot identify.

## Open decisions

- [ ] **Which real state to emulate** in the synthetic data. Ask the researcher's data analysts which state's records and agency would make the most credible user.
- [x] **The arbitration rule for rival framings.** Settled by the Rival Framings and Arbitration specification (RFA, rev 1). S11 is now Must.
- [ ] **Which framings to seed in S11, and who confirms them.** Ask Kathryn Tout's colleagues which provider association, agency and family-organization framings are typical, and who can confirm a decomposition in a demonstration without speaking for a real organization.
- [ ] **Which demand-side explanations to plant** in Worlds A and B, and who holds the answer key.
- [x] **Delivery form.** A web application analysts operate, or a guided notebook. A web application better serves decision makers; a notebook is cheaper and suits data analysts. Settled Dec 15, 2026: both, over one engine and ledger. Web views serve decision makers and the four views of I-1; notebooks inside the host's environment serve analysts and reach the core through its command-line tool or API (fathom repository, decision record 0005).
- [ ] **Whether AI drafting (FR-J) is in the first build.** Showing agent-drafts, person-ratifies is distinctive, but adds build cost.
- [ ] **Target size and indicative study costs** for the synthetic state. Both need a plausible basis before S2 and S9 are scripted.
- [ ] **Success thresholds** in SC-1 to SC-10, and who runs the sessions.
- [ ] **How the Oklahoma mechanism is planted** (DR-11): non-wage job attributes, the credential opening public pre-K roles, or both. Confirm with Kathryn Tout what Oklahoma's parity program actually required and which channel drove the exits, so the planted case is faithful and labelled as illustrative.

## Glossary

Plain names lead in everything a viewer sees; formal names appear on demand and in design documents.

| Plain name | Formal term | Meaning |
| --- | --- | --- |
| Ruled out | Accounting-excluded; capacity-bounded; mechanism-excluded | Cannot happen under stated conditions; the label says whether arithmetic, historical capacity or a named rule makes it so |
| Holds up / misses / depends on / can't tell yet | Verdict classes | The four answers a plan can receive; see Verdict logic |
| Where a number came from | Provenance class | Stipulated, measured, elicited, estimated, assumed or imported |
| The list of assumptions | Binding manifest | The typed record of every choice and input an analysis rests on |
| The record of findings | Evidence Status Ledger | All claims, each with its warrant, scope, dependencies and validity |
| How strong a finding is | Warrant state | What the evidence licenses |
| Whether a finding is still current | Validity state | Current, aging, under reassessment or stale |
| Competing explanations | Explanation ensemble | Whole accounts kept side by side; split into a consensus core and contested structure |
| What makes a limit firm | Binding mechanism | The thing that makes a constraint bind, which sets how strong a claim it can support |
| Can't versus won't | Constraint before preference (sourcing order) | Limits are mapped before any preference is inferred |
| What to watch | Trigger card | Indicators, warning threshold and review date for a conditional verdict |
| A study worth funding | Research opportunity | A costed design, with the verdicts its result could move |
| The shared pool of workers | Shared measured primitive | One quantity, measured once, used by both engines and all sectors |
| Families and workers | Individual engine | Reasoning about people and households |
| Agencies, regulators, providers | Collective engine | Reasoning about institutions and their rules, vetoes and capacity |
| A plan changes the game | Second-order warning | A flag, raised by rule before a plan is tested, that it changes other actors' options or exposes behaviour the records cannot size |
| New doors, closed doors | Choice-set change | Options a plan adds or removes for an actor, through eligibility, credentials, licensing or rules |
| Not measured, not zero | Unidentified weight | The influence of an attribute that never varied enough in the records to be weighed; swept across a range, never estimated |
| A party's framing | Framing entry | A party's view of the problem, split into observations, question, causal accounts, objectives, levers and factors (RFA §1) |
| Common ground | Shared exclusions and consensus core | What holds whoever frames the problem; every party's view opens with it |
| Causes versus values | Dispute kind | Measurement, causal, value, position or scope; evidence settles causal disputes, and values are swept, never arbitrated |
| Where did my factor go | Placement | Where a factor a party raised sits in the analysis, and whether it changes any verdict |

Spec references: SDF = Stratified Decision Framework; BS = Binding Specification; JWC = Joining Warrant and Comprehension; CBS = Collective Binding Specification, rev 2; RFA = Rival Framings and Arbitration, rev 1.
