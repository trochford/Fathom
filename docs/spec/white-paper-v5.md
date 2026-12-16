# Fathom: Auditable Reasoning Infrastructure for Contested Social Questions

*Strategic White Paper, v5. Reorganized from Strategic Summary, Revision 3. Snapshot of the Fathom project doc "Auditable_Reasoning_Infrastructure_Strategic_White_Paper - v5.md"; the two flow figures, single-cell boxes in the source, are written here as arrow sequences. Text otherwise unchanged.*

An open platform for reasoning, decision support, and collective evidence creation under uncertainty

*Useful without pretending certainty. Uncertain without becoming useless.*

# Summary

Many consequential social questions are difficult not because evidence is absent, but because different mechanisms can fit the same observations, institutions and individuals require different analytical treatment, and the available evidence often does not support the point forecasts demanded by public discussion. Fathom is designed for this operating environment.

Fathom is best understood as an open platform — auditable reasoning and knowledge infrastructure that others can build on under their own names — rather than as a forecasting tool or an AI truth engine. At its center is a protected core that separates what was observed from what was assumed, preserves competing explanatory accounts, identifies the strongest exclusions and invariants available, and maintains a living record of what the evidence currently supports.

The core uses separate reasoning engines for individual or household behavior and for collective or institutional behavior, joined by a declared interface. A machine-readable binding manifest exposes scope decisions, assumptions, data sources, parameter estimates, and imported evidence, while an Evidence Status Ledger carries each important claim together with its provenance, scope, dependencies, competing explanations, freshness, and the evidence that could change its status.

Decision support is built around the possibility space rather than a single forecast. Fathom asks what is ruled out, what remains feasible, which options remain robust across credible accounts, which decisions depend on named assumptions, which mistakes can be reversed, what waiting costs, and what observable trigger should cause reassessment. The same platform can convert unresolved questions into costed research opportunities when additional evidence could materially change a conclusion or decision.

Artificial intelligence can assist with discovery, literature synthesis, candidate-model generation, simulation, explanation, monitoring, and maintenance of the analytical record. Provenance, model-recovery requirements, explicit bindings, and human audit constrain the places where AI-generated assumptions could otherwise silently become facts.

### Terms used in this paper

| **Term** | **Meaning** |
| --- | --- |
| **Fathom (the platform)** | The whole: the core, the pipeline that carries topics through it, the loops that revise it, and the partners and funders who build on it and steer it. |
| **The core** | What Fathom maintains and protects: the reasoning engines, binding manifests, the Evidence Status Ledger, and the provenance and audit rules. The core speaks only at its warrant. |
| **The pipeline** | The staged path a topic follows, from detecting a phenomenon to public explanation and decision support (Section 3), taken deeper in tiers only where depth pays (Section 7). |
| **The loops** | The feedback paths that revise what Fathom holds: how claims are explained, what evidence status they carry, which evidence is produced next, and which claims a changed dependency reopens. |
| **The engines** | The separate reasoning machinery for individual and household behavior and for collective and institutional behavior. |

"System" is reserved for the social, institutional, and technical systems Fathom analyzes. "Architecture" refers to Fathom's design.

# Contents

1. The Operating Problem
2. Design Requirements for Contested Social Questions
3. Operating Model
4. Core Architecture
5. Knowledge and Explanation Services
6. Decision Support Without False Precision
7. Scaling the Analysis
8. Collective Evidence Creation
9. Monitoring, Governance, and Updating
10. Potential Beneficial Impacts
11. What Is Technologically Distinctive
12. What Fathom Deliberately Does Not Promise
13. Overall Perspective

# 1. The Operating Problem

Many important societal questions share a common information problem: the evidence rarely supports the simple causal story that public discussion demands.

Housing, labor participation, demographic change, education, technology adoption, social norms, public-health behavior, and similar issues are produced by interacting mechanisms operating at different levels and on different time scales. Different explanations can fit the same observations. Constraints can be mistaken for preferences. Beliefs about what is possible can be mistaken for actual feasibility. Individual behavior may not explain aggregate outcomes, and a simulation can reproduce a pattern without establishing that the simulated mechanism caused it.

Some questions also depend on collective actors and institutions - firms, agencies, courts, governments, parties, organizations, and institutional arenas - whose behavior cannot always be reduced to the choices of individual members. Authority, internal coalitions, implementation capacity, rules, vetoes, and strategic interaction require a different evidential treatment from individual decision making.

This creates a tension familiar in highly dynamic operating environments. Decision makers need useful conclusions, yet the underlying system may not support precise prediction. A useful analytical infrastructure therefore has to remain conservative about what is known without allowing uncertainty to become a reason for paralysis.

The central question is not simply "What will happen?" but "What can responsibly be said, how strongly is it supported, what remains unresolved, and does that uncertainty actually matter for a decision?"

# 2. Design Requirements for Contested Social Questions

Operating in this environment imposes several requirements on the analytical infrastructure.

## Separate observation from interpretation

Phenomena should first be described without embedding a preferred causal explanation. Measurement, composition, denominator, timing, and sampling effects should be tested before a substantive causal problem is declared.

## Preserve competing explanations

Where multiple coherent accounts remain consistent with the evidence, the analysis should retain them as an ensemble rather than selecting one because it is more familiar, easier to communicate, or more numerically precise.

## Establish constraints and exclusions first

The strongest knowledge in complex systems often concerns what cannot happen under specified conditions. Accounting identities, feasibility conditions, capacity bounds, and binding institutional mechanisms can support stronger claims than behavioral forecasts.

## Keep provenance visible

Analyst choices, measured quantities, elicited beliefs, estimated parameters, assumptions, and imported findings should not carry the same authority. Their provenance has to remain explicit throughout the analytical chain.

## Use the appropriate unit of analysis

Individual and household mechanisms should not be applied automatically to firms, courts, agencies, or governments. Shared subject matter does not imply shared evidential machinery.

## Treat uncertainty as structured

Where a probability distribution is not warranted, the analysis should preserve a set of possibilities and the conditions attached to them rather than manufacture odds.

## Connect analysis to decisions

Unresolved causal disagreement has practical significance only when it changes the options available or their consequences. Decision support should therefore test whether uncertainty is decision-relevant before purchasing more analytical precision.

## Support revision over time

Claims should remain connected to the assumptions, rules, capacities, and measurements on which they depend so that relevant changes can trigger reassessment.

# 3. Operating Model

The pipeline is the path every topic follows through Fathom. It begins with the observed world rather than with a preselected narrative and progressively converts observations into warranted claims, public explanation, and decision support. Example inputs include official statistical series such as employment, prices, and birth rates; administrative records; survey panels; published research; and changes to laws and institutional rules.

**Observed world** → **Phenomenon detection** → **Measurement and decomposition checks** → **Alternative questions** → **Competing explanatory families** → **Route to the appropriate reasoning engine(s)** → **Evidence assessment and Evidence Status Ledger** → **Public explanation and decision support**

Discovery searches for trend breaks, divergences, constraint changes, gaps between stated preferences and behavior, institutional changes, prediction failures, and persistent disagreement. A decomposition step then asks whether the apparent phenomenon is instead produced by definitions, composition, denominators, timing, sampling, or related measurement effects.

If a substantive explanatory problem remains, the pipeline generates materially different families of explanation across the relevant levels - individual, household, network, institutional, market, or population. Diversity is defined by mechanism and level of analysis rather than by artificial ideological balance.

The resulting model ensemble is evidence-qualified. Instead of constructing a single supposedly correct causal graph, the pipeline identifies what competing accounts share, where they diverge, and which disagreements remain unresolved. Those records then feed the Evidence Status Ledger.

# 4. Core Architecture

The core is what Fathom maintains and protects: two reasoning engines joined by a declared interface, an audit and control layer, and validity rules that tie each claim to its dependencies.

## 4.1 Individual and household reasoning

The individual and household engine separates forces that are often conflated in conventional analysis. Constraints determine which choices are actually available. Motivation affects how available choices are valued. Beliefs and reflexivity affect how people perceive themselves, other people, and their opportunities. Learning changes values and beliefs over time, while social feedback connects behavior back into institutions, norms, and future environments.

The engine operates across multiple time scales, from immediate decisions through learning, commitment, and long-term adaptation. Its strongest claims concern constraints, exclusions, and invariants. It is deliberately weaker at precise prediction of individual choices or future social equilibria.

This produces an inversion of conventional analytics: ask first what cannot happen and what remains feasible; then ask what direction a change would push the system; only after that ask what can reasonably be predicted.

## 4.2 Collective and institutional reasoning

Some causal accounts require collective or institutional states that cannot be derived from member states plus aggregation. The core therefore uses a separate collective or institutional engine with shared provenance and audit rules but different methods and evidence ceilings.

The unit of analysis is declared for each question and time window. The same institution may be treated as a unitary actor for one question, a coalition for another, and an arena for a third. A unitary declaration can be stress-tested by splitting the collective into factions and varying the aggregation rule; if the conclusion changes, internal aggregation becomes part of the finding.

A collective constraint is only as hard as the mechanism that makes it binding. Accounting identities, empirical capacity, technical systems, external enforcement, internal governance, professional norms, distributed strategic enforcement, and conventions are therefore kept distinct.

### Selected collective Evidence Status categories

| **Evidence Status** | **Meaning** | **Interpretation** |
| --- | --- | --- |
| **Accounting-excluded** | Cannot happen given stated primitives, by arithmetic. | Strongest; unconditional given the stated primitives. |
| **Capacity-bounded** | Cannot happen within the window unless throughput exceeds the historical range. | Strong, but conditional on a transfer assumption. |
| **Mechanism-excluded** | A rule, procedure, or system blocks the action unless the named mechanism fails or changes. | Conditional exclusion. |
| **Robust within game family** | Holds in every equilibrium of every swept game form and payoff specification in the declared family. | Robust to the tested strategic uncertainty, not to all possible games. |
| **Equilibrium-dependent** | Holds in some equilibria, payoff specifications, or game forms and not others. | Set of possibilities; no point outcome by default. |

## 4.3 The declared interface between engines

Variables crossing the boundary between individual and collective reasoning are explicitly owned. A quantity may be derived in one engine and consumed as an input in the other, consumed by both as a shared measured primitive, or owned by a joint model when the coupling is simultaneous.

The coupling regime is also declared. Sequential links permit one-way treatment with a stated lag; lagged feedback permits two-way influence on a known cycle; simultaneous mutual anticipation requires a joint model and lowers the strength of the resulting claims. This prevents two models from deriving the same quantity from different assumptions and then treating their agreement as independent evidence.

## 4.4 Audit and control layer

Every applied analysis specifies its population, time period, outcome, possible actions, constraints, motive vocabulary, beliefs, parameters, data sources, and identification strategy. The practical artifact is a machine-readable binding manifest.

The binding manifest functions much like a typed interface in software or data infrastructure. Different classes of information cannot be silently mixed together, and inputs that cannot be validated by the analysis itself must be exposed and tested against alternatives.

### Core provenance classes

| **Provenance** | **Meaning** |
| --- | --- |
| **Stipulated** | Chosen by the analyst. |
| **Measured** | Directly observed. |
| **Elicited** | Reported by people through surveys or experiments. |
| **Estimated** | Inferred statistically. |
| **Assumed** | Treated as true but not tested in the analysis. |
| **Imported** | Taken from outside research. |

## 4.5 Event-triggered validity

Institutional claims often change because a rule, precedent, system, coalition, officeholder, or other dependency changes rather than because the claim has simply become old. Evidence Status records can therefore subscribe to the dependencies on which they rely and flag affected claims for reassessment when a relevant event occurs.

Collective actors may also react to the analysis itself. When a published claim stops holding, Fathom distinguishes a changed dependency or strategic state, a realization that was already inside the licensed set, and an analytical failure. State changes must be evidenced independently of the realized outcome, and licensed possibilities must have been published in advance.

# 5. Knowledge and Explanation Services

## 5.1 Evidence-qualified model ensemble

The core maintains coherent competing explanations rather than a collection of independently rated causal edges. Each account carries its own variables, scope, assumptions, and provenance. The ensemble identifies a consensus core - what the accounts share - and contested structure - where they genuinely diverge.

Cross-engine disagreements remain contested rather than being resolved in favor of whichever side produces more numerical precision. Models that cannot be expressed within the preferred representation are retained rather than discarded simply because they do not fit the tooling.

## 5.2 Evidence Status Ledger

The Evidence Status Ledger is the central operating record. Each important claim can carry its evidence category, supporting evidence, provenance, scope, assumptions, dependencies, competing explanations, the evidence that could change its status, freshness, and audit history.

Taken together, these records form an epistemic dependency graph. When an upstream measurement, assumption, model, or institutional dependency changes, the affected downstream conclusions can be identified for reassessment.

## 5.3 A living map of what the evidence supports

The public representation does not force every question into a binary true-or-false judgment. It distinguishes strongly established findings, directional or conditional support, plausible but unresolved mechanisms, actively contested claims, and configurations ruled out under stated conditions.

The intended user outcome is confidence matched to the evidence: high confidence where the support is strong, appropriate uncertainty where mechanisms remain disputed, and the ability to distinguish the two.

## 5.4 Separate learning from truth

Fathom keeps separate loops for improving explanation and for improving the underlying evidence assessment. If users misunderstand an explanation, Fathom may change the visualization, analogy, language, or educational sequence. User comprehension cannot strengthen the evidence status of the causal claim being explained.

New admissible evidence can alter Evidence Status. Persuasiveness cannot.

# 6. Decision Support Without False Precision

Fathom is designed to help people act under uncertainty without pretending that unresolved causal questions have been settled.

For a decision, Fathom asks whether different credible explanations actually imply different choices. If several live causal accounts leave the same option robust, resolving their theoretical disagreement may have little decision value.

Fathom's user-facing tools can therefore show what is strongly established, what has been ruled out under stated conditions, what credible explanations agree on, where they diverge, what is merely possible, which assumptions matter, what evidence would distinguish the remaining alternatives, and whether the uncertainty changes a decision the user faces.

Waiting is made explicit rather than treated as a neutral default. Reversibility, downside characteristics, and the cost of delay can be shown alongside active options. Open-ended forecasts can be converted into observable triggers for reconsideration.

Fathom structures the decision but does not make it for the user. Values, risk tolerance, distributional preferences, and choices among acceptable trade-offs remain outside what the evidence can settle on its own.

### Decision-support outputs

| **Output** | **Purpose** |
| --- | --- |
| **Possibility map** | Shows ruled-out configurations, surviving explanations, and remaining arrangements without implying unsupported likelihoods. |
| **Robustness screen** | Identifies options that hold across multiple accounts and the assumptions or states that cause conclusions to change. |
| **Reversibility and downside view** | Makes the cost of a wrong move visible, including whether errors will reveal themselves quickly enough to correct. |
| **Cost of waiting** | Treats delay as an option with consequences rather than as a costless baseline. |
| **Trigger card** | Defines the observation or event that should cause the decision or analysis to be revisited. |

# 7. Scaling the Analysis

Full causal analysis is expensive, so the pipeline does not attempt maximum analytical depth on every discovered issue. It runs in tiers, pursuing the cheapest and strongest forms of knowledge first.

| **Stage** | **Purpose** |
| --- | --- |
| **Triage** | Is the phenomenon real and the question well posed? |
| **Candidate explanations** | What materially different mechanisms could account for it? |
| **Constraint analysis** | What is already ruled out, infeasible, or capacity bounded? |
| **Reconcile competing models** | What do surviving accounts share and where do they diverge? |
| **Deep estimation or causal research** | Purchase additional evidence only where it can change an Evidence Status or a decision-relevant distinction. |

This is different from automatically purchasing more statistical precision because it is technically possible. Fathom can cover a broad portfolio at shallow but defensible levels and invest more deeply where new information has high decision value.

Collective and institutional topics follow the same economics. Veto maps, accounting inventories, and capacity analysis are relatively inexpensive and often produce the strongest useful constraints. Explicit games, equilibrium-selection models, process tracing, and fully coupled individual-institutional models are purchased later when the additional complexity can change the result.

# 8. Collective Evidence Creation

The platform can go beyond describing missing evidence by providing a disciplined mechanism for deciding which missing evidence should be produced next.

Important unresolved questions can be converted into costed research opportunities: what information is missing, what study could distinguish among the remaining explanations, what the study would cost, how much its result could change the current Evidence Status, and whether that change would affect an important decision.

This creates a continuing pay-as-you-go evidence-production loop in which unresolved questions become research designs, research produces new evidence, and the Evidence Status Ledger is updated.

**Unresolved question** → **Costed research design** → **Collective funding choice** → **Independent measurement or study** → **New evidence** → **Updated Evidence Status Ledger**

## 8.1 Collective influence without pay-to-control

The financing model separates contribution of money from control of the research agenda. Individuals, philanthropists, and institutions may contribute to a shared evidence pool, but contributing more money does not purchase proportionally greater influence over which individual questions receive funding.

Research designs are defined and screened before allocation decisions. Independent researchers perform the work, and results are published regardless of direction. The participatory choice concerns which qualified question should receive the next research dollar, not what answer the research should produce.

## 8.2 Three channels of collective influence

### Broad public allocation

Verified participants receive an equal allocation share over a menu of qualified research opportunities.

### Deliberative citizen allocation

A randomly selected, stratified, compensated panel reviews the questions in greater depth, creating a second view of priorities less dependent on who voluntarily participates.

### Protection for neglected questions

A reserved portion of the budget addresses measurement gaps and important domains that may have weak constituencies or low public visibility.

## 8.3 Protect the core

Collective allocation applies to the incremental evidence-production layer, not to the core that protects Fathom's integrity. Maintaining the core and the shared machinery that feeds it — the Evidence Status Ledger, governance and auditing, data registries, discovery and decomposition, model-coverage testing, and the underlying technology — requires durable funding from institutional sources, grants, philanthropy, earned service revenue, or an endowment.

The public can therefore help steer where additional knowledge is created without being able to defund the mechanisms that keep Fathom operating.

# 9. Monitoring, Governance, and Updating

Fathom is intended to maintain a living analytical state rather than a collection of static reports. Important claims remain connected to their evidence, assumptions, and dependencies so that relevant changes can be detected.

Event-triggered dependency subscriptions can flag institutional claims when rules, systems, actors, or capacities change. New evidence can update the Evidence Status Ledger, and newly discovered variables can reopen the model space. Explanations that have been ruled out retain an audit trail rather than simply disappearing.

Collective outputs carry additional safeguards because institutional maps can themselves become strategically useful. Fathom requires common publication, rejects advance access for selected actors, does not infer the intentions of named persons, and does not use simulated officials as substitutes for real decision makers.

The governance problem is not separate from the technical problem. The durable assets are the track record, audit trail, provenance infrastructure, partner register, model histories, and rules by which evidence status is revised.

# 10. Potential Beneficial Impacts

### Better public understanding without manufactured certainty

Make uncertainty legible while preserving the distinction between established knowledge and unresolved mechanisms.

### Reduced conflict caused by false factual disagreement

Separate disagreements about definitions, assumptions, causal models, and values rather than forcing them into one undifferentiated factual dispute.

### Greater resistance to misinformation and oversimplification

Expose provenance, assumptions, scope, alternatives, and evidential limits for important claims.

### More productive research spending

Prioritize measurements and research designs that can change understanding or decisions rather than adding precision for its own sake.

### Faster elimination of bad explanations

Use decomposition, constraint analysis, and elimination-oriented simulation to rule out inconsistent accounts before expensive estimation.

### Better decisions under unavoidable uncertainty

Identify decisions robust across multiple explanations, distinguish reversible from irreversible mistakes, and establish triggers for reconsideration.

### More auditable use of AI

Use AI for discovery, synthesis, model generation, simulation, explanation, and monitoring while provenance, recovery checks, and human audit constrain unsupported assumptions.

### A living map of societal knowledge

Maintain evidence status, freshness, dependencies, revision histories, and explicit paths for reopening the model space.

### Collective direction of knowledge creation

Allow participants to influence which qualified uncertainties receive incremental research investment without controlling the answer.

### More realistic institutional feasibility

Separate formal authority, the mechanism making a rule bind, and the capacity required to implement a decision.

### Better reasoning across individual and institutional levels

Represent feedback loops across people and institutions without double-counting shared variables.

### More current institutional knowledge

Flag claims for reassessment when the dependencies on which they rely change.

# 11. What Is Technologically Distinctive

The differentiation is not any single statistical model or AI algorithm. It is the architecture connecting reasoning engines, provenance, evidence assessment, model-risk management, research orchestration, public explanation, and participatory evidence creation.

Most analytical tools optimize prediction accuracy, explanatory coherence, or user engagement. Fathom instead attempts to preserve a chain of distinctions from observation through assumption, viable explanation, evidence status, unresolved questions, research opportunities, and decision relevance.

### Potential durable assets

- Structured ontologies
- Binding manifests
- Evidence Status Ledgers
- Competing-model histories
- Evidence-dependency graphs
- Discovery records
- Model-evaluation harnesses
- Research designs
- Public allocation infrastructure
- Governance processes
- Question-specific unit declarations and unitary-actor sweeps
- Binding-mechanism maps, veto structures, and capacity bounds
- Game-family and payoff-sweep histories
- Cross-engine derivation ownership and coupling records
- Event-triggered dependency subscriptions
- Track records, audit trails, and partner registers

The defensible asset, if the architecture succeeds, is therefore the accumulated auditable record and its governance rather than exclusive possession of data. This is why Fathom is an open platform: a foundation that others can build on under their own names is more consistent with the design than a proprietary data moat that recreates the single-source failure it is designed to resist.

# 12. What Fathom Deliberately Does Not Promise

Fathom is intentionally conservative about prediction.

It does not assume that sufficiently sophisticated modeling will eventually produce precise forecasts of complex social systems. When prediction is fundamentally weak, substantial useful knowledge may still exist about constraints, exclusions, robust relationships, plausible mechanisms, unresolved alternatives, and the evidence needed to distinguish among them.

For collective and institutional questions, the default output is likewise a structured set of possibilities rather than a point forecast. Fathom does not, by default, claim which equilibrium will obtain in a one-off episode, how a specific court will rule, who will win an election, whether a program will succeed, or what a named official intends.

Where comparable repeated interactions support a separately warranted selection model, a probability may be estimated, but it remains conditional on that model and on the assumption that the evidence transfers to the new case.

The core speaks only at its warrant. Forecasts, appraisals, and recommendations built on it are made by others under their own names with provenance attached. Users may explore their own assumptions inside Fathom, where those assumptions remain labeled as theirs.

The possibility map is necessarily incomplete. New variables, mechanisms, and regimes may require the model space to be reopened. Fathom is designed to preserve that incompleteness visibly rather than hide it behind a single answer.

# 13. Overall Perspective

At a grey-box level, Fathom is an open platform for contested knowledge, multilevel social reasoning, and collective evidence creation.

Raw observations and competing research enter the pipeline. Fathom detects important phenomena, separates observation from interpretation, generates competing explanatory families, routes and binds explanations to the appropriate individual, institutional, or joint engine, assesses what the evidence supports, maintains an auditable Evidence Status Ledger, explains both conclusions and uncertainty, identifies the most valuable missing evidence, allows a community to influence which qualified evidence is funded next, and feeds the resulting evidence back into the core through its loops.

This produces two complementary capabilities. The first is a knowledge layer: what do we currently know, how strongly do we know it, and where are the remaining uncertainties? The second is an evidence-production layer: of the uncertainties that could be reduced, which should we collectively pay to reduce next?

The combination is potentially more powerful than either capability alone. The knowledge layer identifies useful research opportunities. The financing mechanism allows a community to choose among them. The resulting research produces evidence, and that evidence improves the knowledge layer.

The long-term opportunity is therefore broader than producing better explanatory content. If Fathom works in deployment, it could become shared infrastructure for institutions and communities that need to reason about consequential questions where evidence is heterogeneous, causality is disputed, decisions cannot always wait for certainty, and conventional AI tools risk becoming either confidently wrong or unhelpfully noncommittal.

*Useful without pretending certainty. Uncertain without becoming useless. Collectively choose which uncertainty is worth paying to reduce next.*
