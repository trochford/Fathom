# Specification snapshots: version index

The specifications are maintained in the Fathom project. Each file here is a read-only snapshot of the version the code implements. To change a specification, change it in the project, then replace the snapshot here in a pull request that carries a decision record in `docs/adr/` (Repository Specification, "Changing the specification").

Snapshot date for every file below: 2026-12-15.

Spec abbreviations used across the code and docs: **SDF** Stratified Decision Framework · **BS** Binding Specification · **JWC** Joining Warrant and Comprehension · **CBS** Collective Binding Specification · **RFA** Rival Framings and Arbitration.

## Status key

- **Normative:** build to it. A conflict between the code and the document is a bug in one of them; raise it, don't resolve it silently.
- **Design:** how this repository and its components are built. Normative for the build.
- **Adopted in part:** only the parts named in the Notes column are in force.
- **Design reference:** a picture to match, not a specification. The requirements win where they differ.
- **Background:** context for decisions. Don't build from it.

## Index

| File | Document | Revision | Status | Source and notes |
| --- | --- | --- | --- | --- |
| `demonstrator-requirements-v1.md` | Fathom Demonstrator Requirements: Child Care | v1, Dec 1 revisions applied | Normative | Live doc, revision 64; delivery form settled (ADR 0005). Defines requirements FR-A to FR-L, the records, the verdict logic and scenarios S1–S12 (the acceptance suite). Diagram: `figures/demonstrator-architecture.png` |
| `data-schemas-v1.md` | Fathom Demonstrator Data Schemas: Synthetic Extract and Core Target | v1 (Dec 8) | Normative | Live doc, revision 11. The extract (SD-1 to SD-8), the 40 core tables, the crosswalk and the 8 definition choices |
| `CBS-rev2.md` | Collective Binding Specification ("Binding a Collective Question") | rev 2 | Normative | Project copy, 2026-11-30. Collective engine |
| `RFA-rev1.md` | Rival Framings and Arbitration | rev 1 | Normative | Project copy. FR-L and S11 |
| `BS-rev3.pdf`, `BS-rev3.txt` | Binding a Topic to the Framework (Binding Specification) | rev 3 | Normative | The project file is named `binding-specification_2.pdf` but holds revision 3. The PDF is authoritative; the `.txt` is a text extraction for searching |
| `JWC-rev3.pdf`, `JWC-rev3.txt` | Joining Warrant and Comprehension | rev 3 | Normative for §4 (claim record), §5 (notation), §8 (decision support) and §14 (tripwires); background elsewhere | Project file `joining-warrant-and-comprehension_3.pdf`. Discovery, syndication, financing and the public simulators are outside the demonstrator |
| `SDF-rev3.pdf`, `SDF-rev3.txt` | Stratified Decision Framework | rev 3 | Normative for §6 (constraint operator), §5.5 (unidentified weights, used by warning K-2), §9.1, §10 (epistemic categories) and §14 (type-level specification); background elsewhere | The project file is named `stratified-decision-framework_2.pdf` but holds revision 3. The demonstrator uses the individual engine through the constraint channel only |
| `SDF-rev3-s14.2-listing.scala` | SDF §14.2 listing | rev 3 | Normative, as the seed for `core/types` | Extracted from the PDF. Never compiled. At the page break before `stepS3` (PDF p. 63) the PDF itself drops two spaces of indentation from `stepS3`, `stepS4` and a comment line inside `object Transitions`; under Scala 3 indentation syntax that ends the object early. Expect more faults of this kind when compiling it for the first time |
| `repository-specification.md` | Fathom Repository Specification | Dec 15, 2026 | Design | Live doc, revision 38. Diagram: `figures/repositories-and-flows.png` |
| `component-contracts-v1.md` | Fathom Component Contracts | v1, with C0a | Design | Live doc, revision 41. Diagram: `figures/contract-map.png` |
| `view-mocks/` | Fathom demonstrator: four views (mock) | Dec 2, 2026 | Design reference | Mocked possibility map, option screen, trigger cards, research menu and glossary, as HTML pages and screenshots. Numbers are hand-worked from the Wisconsin example. See `view-mocks/README.md` |
| `CBS-A1-draft1.md` | CBS Amendment A1: Scope for Each Binding | draft 1 | Adopted in part | In force: a scope on every binding, a reach on every claim (Contracts C0: `load_manifest`, `Claim.new`). Deferred: county and cross-border commuting-zone data. The rest is draft. Requirements A-1 and K-4 don't yet reflect A1 |
| `white-paper-v5.md` | Auditable Reasoning Infrastructure: Strategic White Paper | v5 | Background | Cited by the requirements for trigger cards (§6) and research opportunities (§8) |
| `feedback-assessment-2026-11-20.md` | Child care discussion: feedback assessment | 2026-11-20 | Background | Why the demonstrator leads with plain language and puts analysts at the controls |
| `benefit-rankings-by-stakeholder.csv`, `top-benefit-by-stakeholder.csv` | Fathom benefit rankings by stakeholder | Nov 9, 2026 | Background | From `Fathom_benefit_rankings_by_stakeholder.xlsx`. Judgements, not survey results |

## Left out on purpose

These are cited by the specifications above but are not needed for the demonstrator. Don't go looking for them.

| Document | Why it isn't needed |
| --- | --- |
| Regime Map specification | Regime maps are out of scope. Ignore the "occupied/strained" claim category in CBS §10 |
| Cross-System Scope (XS) change set | Its normative amendments (horizons, objective sweep BS-8, held-fixed declarations) are in the BS and SDF revision 3 text |
| Core and Rings (CR) change set | Its C-2 rule (no early access for any party) is the same as requirement I-4 |
| Strategic Summary (SS), revision 3 | Superseded by the white paper v5, which was reorganized from it |
| SDF Intro / Fathom Intro: Motivation (v4, v5) | Persuasive essays. The requirements already encode their worked example, and its figures are illustrative only |
| SDF Stakeholder Interactions (PDF) | The rules that bear on the build (everyone sees the same thing at the same moment; nobody sets or edits a label) are requirements I-4 and I-5 |
| Earlier `.docx` versions of the intro and white paper | Superseded by v5 |

## Never in this repository

The synthetic generator's sealed settings (which world a delivery comes from, the planted weights, the planted faults, seeds for sealed deliveries) live only in `fathom-sealed` (DR-10, DR-12). Practice deliveries and their published seeds are the only generator output that may appear here.
