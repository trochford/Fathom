# Fathom Component Contracts - v1

> **Snapshot.** Exported 2026-12-15 from the live doc https://claude.ai/artifact/87wtG37otfMhyRdcpq7Upw (doc revision 41), including C0a and the function-name rule. The contract map is in `figures/contract-map.png`.

Dec 15, 2026 · @Tim Rochford

## Purpose and how to read the contracts

Seventeen contracts, numbered C1 to C17, plus the core library's own interface fix what each Fathom component promises the next. A component may change freely inside as long as its contracts hold. That makes the contracts part of the fixed layer of the build, alongside the integrity rules and the verdict logic.

The contracts cover the components of the recommended architecture, grouped by the domains and firewalls F1 to F4. Data layouts are defined in the [Fathom Demonstrator Data Schemas](https://claude.ai/artifact/GaZah8o39quPXA6zF5BWvA); the contracts refer to them and do not repeat them.

Each contract is stated in the same seven terms:

| Term | What it says |
| --- | --- |
| Parties | Who provides and who calls, and in which domain each runs |
| Carries | The request, file or bundle that passes between them, and its format |
| Caller must | What the caller guarantees before the provider acts |
| Provider guarantees | What the provider promises in return, including what it never does |
| Refused when | The conditions under which the provider returns a typed refusal and changes nothing |
| Trust | The signatures it checks and the sign-in that applies |
| Version | How the contract is versioned and what counts as a breaking change |

Three conventions apply throughout:

- **Refusals are typed and change nothing.** A refusal returns the standard refusal record described under cross-cutting rules, and leaves no partial result.
- **Synthetic marking survives every contract.** Any record, row, claim or bundle derived from synthetic data carries the synthetic flag, and no contract may drop it (DR-7).
- **No contract crosses F3 live.** Every exchange across F3 is a signed file passed through the host's transfer folders.

## Contract map

Every exchange between components is one of seventeen numbered contracts, and eight of them cross a firewall: C1, C3 and C6 into F3, C11 out of it, C2 out of F1, C4 and C5 across F2, and C16 across F4.

![Seventeen contracts link the components; only signed files cross a firewall (contract map · 17 contracts across four firewalls)](figures/contract-map.png)

Releases and drafts flow down into F3 and the gate; claims leave F3 only as C11; only C16 crosses F4. The core library (C0) is built into every JVM component shown; the adapters and notebooks reach it through its API (C0a). Neither is drawn.

## C0. Core library interface

Components built on the JVM call the core library as functions inside its own process, at one pinned version. Python components cannot load the Scala core into their process. Notebooks call it through the `fathom` command-line tool or the API in `fathom-core`. Data adapters call the API to validate each core table against the core table schemas before writing it, and the core checks the tables again when it reads them (C7). The core is the only place the rules live: a verdict label, a provenance label or a ledger entry can be produced only through its functions.

**Parties.** Provider: the core library. Callers: data adapters, engine runner, notebooks, export packager, integrity gate, ledger service, publisher.

**Caller must:**

- Pin an exact core version and fingerprint in its build, and refuse to start if the loaded core reports a different fingerprint. A caller using the command-line tool or the API pins the `fathom-core` image digest instead, and refuses to run if the core reports a different fingerprint.
- Pass in every input it reads; the core opens no files and makes no network calls of its own.

**Provider guarantees:**

- The same inputs and version always give the same outputs.
- Every object it returns carries the core version fingerprint, and every claim carries the fingerprints of the registered routines that produced it.
- Record formats are published as JSON Schema files generated from the core itself, for callers in other languages. Python types generated from them are read-only: labelled values, claims and verdicts are built only inside the core.

| Function group | Main functions | Guarantees | Refuses when |
| --- | --- | --- | --- |
| Assumptions list | `load_manifest` | Every binding carries a provenance class; question, goal and horizon recorded as stipulated with the stipulating party; every binding names its own scope or the question scope, with its source's coverage recorded separately (CBS Amendment A1) | A binding has no provenance class, or a stipulated value has no named party, or a binding has no scope |
| Labeled values | `Value`, arithmetic on values | A result carries the weakest provenance of its inputs; values cannot be unlabeled | An input has no label, or a value derives from simulated respondents (B-5) |
| Bounds and verdicts | `staff_floor`, `staff_ceiling`, `sweep`, `classify` | Exactly the verdict rules of the requirements; claim strength capped by the binding mechanism of each constraint | A required cell of the sweep is missing, or a strength above the mechanism's ceiling is requested |
| Claims | `Claim.new` | Basis, scope, reach, alternatives, dependencies, conditions and evidence cutoff all present | Any required field is missing, or the claim cites an unregistered routine, or its reach exceeds the scope of a binding it depends on |
| Display checks | `check_render` | No forecast, no probability without a supporting model, no recommendation, labels and scope unchanged | Any of those appears in the payload |
| Bundles | `pack`, `verify` | Manifest included, fingerprints match contents, signatures valid for the named keys | A fingerprint or signature fails, or a required signature is absent |
| Ledger entries | `append` | Entry linked into the hash chain; corrections are new entries pointing to the one they replace | The entry lacks a valid gate signature, or would edit or delete an existing entry |

**Version.** Semantic versioning. A change to any guarantee or refusal above is a major version and needs a new conformance pass before any host imports it.

### C0a. Core API for Python callers

Python components reach the core through an HTTP API served by `fathom-core`. The API runs the C0 functions and adds no rules of its own.

| Term | Contract |
| --- | --- |
| Parties | `fathom-core` provides, inside F3 beside the components that call it. Data adapters call it to validate each core table before writing it; notebooks call it to run C0 functions and to build claims for staging (C9) |
| Carries | HTTPS requests with JSON bodies, matching the published JSON Schema files. Operations: validate a core table against `schemas/core-tables/` at a stated `core_schema_version`; call a C0 function; report the core version, fingerprint and image digest. Tables are passed by reference to a staged file on a mount both containers share; the API layer reads it and hands its contents to the core, which still opens no files itself |
| Caller must | Pin the `fathom-core` image digest, and refuse to run if the API reports a different core fingerprint; send the `core_schema_version` it wrote against; write a table only after the API accepts it, and stop on a refusal |
| Provider guarantees | The same results as calling C0 in process at the same version; every response carries the core version fingerprint; validation applies exactly the checks the core makes when it reads a table (C7), so a table it accepts is one the core will read; keeps nothing between requests and writes nothing; makes no outbound network calls |
| Refused when | A request does not match its schema; the `core_schema_version` is not supported; a table fails a column, type, code-list or `synthetic_flag` check, with the refusal naming the table, column and check; or the C0 function refuses, in which case its refusal is passed through unchanged as the standard refusal record |
| Trust | Reachable only on the deployment's internal network, never from outside F3. Adapter jobs sign in with the host's service accounts, and notebooks with analysts' host accounts |
| Version | Follows the core's major version, as the command-line tool does. An added operation or optional field is a minor change; a removed or changed one is major |

## Foundation contracts (C1–C3)

The foundation domain hands three things outward: signed releases to hosts, sealed test results to the build team, and synthetic deliveries to the adapters.

### C1. Release bundle

| Term | Contract |
| --- | --- |
| Parties | Release build (foundation) provides; the host's enclave administrator imports it into F3 |
| Carries | One archive: core library, domain library, components, every dependency, a component list, a vulnerability scan report, the generated JSON Schema files, a release manifest, and signatures |
| Caller must | Check the release signature and every fingerprint before import; run the conformance suite inside F3 before acceptance |
| Provider guarantees | Built the same way every time from tagged source; installs offline; makes no network calls at runtime; no critical findings in the scan; core and domain library versions named in the manifest |
| Refused when | The host's import process rejects it: bad signature, fingerprint mismatch, a critical scan finding, or a failed conformance run |
| Trust | Signed with the release key held in key management; the host verifies against the published public key |
| Version | Release version plus the core, domain library and schema versions it contains; a host may pin any accepted release |

### C2. Sealed test run

| Term | Contract |
| --- | --- |
| Parties | The test owner provides results; the release pipeline and the build team submit to it |
| Carries | In: a signed submission (verdicts per dataset, release version). Out: a signed result of pass or fail per suite |
| Caller must | Commit the submission to the ledger before the test owner scores it; stay within the agreed number of scored attempts |
| Provider guarantees | A published fingerprint of each sealed key before any run; results as pass or fail only, never which cells failed, until the key is revealed; each revealed key never reused |
| Refused when | The submission is unsigned or uncommitted, or the attempt limit is reached |
| Trust | Submissions signed with the build team's key; results signed with the test owner's key; the sealed key is held encrypted by the test owner alone |
| Version | Each key has an identifier and fingerprint; results name the key they were scored against |

### C3. Synthetic delivery

| Term | Contract |
| --- | --- |
| Parties | The synthetic generator provides; the data adapters consume, inside the synthetic host's F3 |
| Carries | Extract files in the synthetic state's layout plus `SYN_DELIVERY_MANIFEST.json`, exactly as defined in the Data Schemas doc |
| Caller must | Treat the delivery exactly as a real extract: verify fingerprints, store it read-only, map it through the approved crosswalk |
| Provider guarantees | Every record carries `SYN_FLAG = Y`; no field, file name, size or ordering reveals the world, planted weights or planted faults; the same seed gives the same delivery |
| Refused when | The adapter's fingerprint check fails, or the manifest's layout version is not one the crosswalk supports |
| Trust | The manifest is signed by the test owner, who chose the sealed settings and ran the generator |
| Version | `layout_version` and `generator_version` in the manifest; a layout change is announced as a change event of type `LAYO` |

A real agency extract follows the same contract shape (C6), so the adapter cannot tell the two apart except by the synthetic flag.

## Generation contracts (C4–C5)

AI drafting runs behind F2, sees only documentation and domain templates, and produces drafts that are never claims until a named person approves them.

### C4. Draft request

| Term | Contract |
| --- | --- |
| Parties | The integrity gate sends; the drafting runner accepts and starts one sandbox per request |
| Carries | A job specification: what to draft (a crosswalk, a constraint typing, a candidate explanation, a routine), the requesting analyst, and the list of permitted inputs (rule texts, data dictionaries, research, domain templates, synthetic data in the state's layout) |
| Caller must | Accept the request only from a signed-in analyst; list only inputs that hold no linked records |
| Provider guarantees | A fresh sandbox per job; only the listed inputs are copied in; the sandbox is destroyed when the job ends, with its log kept |
| Refused when | An input is not on the permitted list, or the requester lacks the analyst role |
| Trust | The gate issues a short-lived job token tied to this one job; the token expires at the job's time limit |
| Version | Job specification schema version, set by the core |

### C5. Draft bundle

| Term | Contract |
| --- | --- |
| Parties | The drafting runner sends; the integrity gate receives and places it in the review queue |
| Carries | The draft, each item tagged with its origin (which model, which inputs, which template), the job specification, and the sandbox log summary |
| Caller must | Sign the bundle with the job token before it expires |
| Provider guarantees | The draft enters the ledger as a draft only; it cannot become a claim, a constraint typing or a registered routine until a named person who did not request it approves it (J-3) |
| Refused when | The token is invalid or expired, an origin tag is missing, or the bundle cites an input outside the job's list |
| Trust | Job token signature, checked by the gate |
| Version | Draft bundle schema version, set by the core |

An approved draft reaches F3 only inside the next signed binding package or release (C1), never directly.

## Host contracts inside F3 (C6–C11)

Inside the host's secure environment, data moves one way: extract, core tables, claims, export. Only C11 leaves F3, and only after the host's output check.

### C6. Extract delivery

| Term | Contract |
| --- | --- |
| Parties | The state agency delivers; the data adapters consume |
| Carries | Extract files in the agency's own layout, with its data dictionary and a delivery manifest giving record counts and SHA-256 fingerprints (same shape as C3) |
| Caller must | Deliver through the host's inbound folder, encrypted, with the layout version declared |
| Provider guarantees | The delivery is stored read-only as a source record and never modified; it is mapped only through the approved crosswalk version; a quality report is produced for every delivery |
| Refused when | A fingerprint does not match, the layout version is unknown, a quality check reaches halt severity, or a link rate falls below its threshold. The adapter discards partial tables and notifies the state analyst |
| Trust | Host sign-in and the host's delivery encryption key |
| Version | `layout_version`; a layout change is a `LAYO` change event and needs a new adapter version |

### C7. Core tables and adapter manifest

| Term | Contract |
| --- | --- |
| Parties | The data adapters provide; the engine runner and notebooks read |
| Carries | The core target tables and the metadata tables (`adapter_manifest`, `quality_issue`, `link_report`, `definition_choice`, `measurement_gap`), as defined in the Data Schemas doc |
| Caller must | Read core tables only, never the extract; check `core_schema_version` and every table fingerprint against the adapter manifest |
| Provider guarantees | Tables match the core schema version exactly; no direct identifiers; pseudonymous keys stay stable across deliveries for the same person, provider or family (a keyed hash whose secret the host holds); `synthetic_flag` and `src_*` columns kept; missing concepts recorded as gaps, never filled |
| Refused when | The reader finds a fingerprint mismatch or an unsupported schema version, and stops |
| Trust | Host accounts; readers have read-only access |
| Version | `core_schema_version`; an added column is a minor change, a removed or renamed one is major |

### C8. Run request

| Term | Contract |
| --- | --- |
| Parties | An analyst or the host's scheduler calls; the engine runner runs |
| Carries | `fathom run --manifest <file> --data <adapter_run_id> [--targets <ids>]` |
| Caller must | Name an approved assumptions list version, or mark the run as exploratory; name an accepted adapter run |
| Provider guarantees | Checks the core fingerprint, the assumptions list and the data fingerprints; recomputes only the targets the dependency graph marks as affected; the same inputs give the same claims; exits with a refusal and stages nothing on any failure |
| Refused when | A routine is unregistered, a fingerprint fails, a required sweep cell is missing, or an exploratory run is marked for export |
| Trust | Host account, or the scheduler's service account |
| Version | Command-line interface follows the core's major version |

### C9. Staged claim set

| Term | Contract |
| --- | --- |
| Parties | The engine runner and notebooks write; the staging area holds; the export packager reads |
| Carries | Claims built by `Claim.new`, plus a run manifest: assumptions list version, adapter run, core and routine fingerprints |
| Caller must | Stage only objects the core built; include no row-level data |
| Provider guarantees | A staged set is immutable; only its analyst and the export packager can see it |
| Refused when | An object lacks the core fingerprint, or carries a row-level field |
| Trust | Host accounts |
| Version | Claim schema version, set by the core |

### C10. Export request and disclosure decision

| Term | Contract |
| --- | --- |
| Parties | An analyst requests; the export packager runs pre-checks; the disclosure officer decides |
| Carries | Selected staged sets, the pre-check results, and the officer's decision with reasons |
| Caller must | Select only staged sets; include any new routine code or crosswalk files intended for registration |
| Provider guarantees | Pre-checks for counts below the host's minimum (11 in the synthetic host), counts recoverable by subtraction, identifier patterns and canary fingerprints, and data inside code files; refused sets go back with reasons; the officer decides within the host's stated time (5 business days in the synthetic host) |
| Refused when | A pre-check fails (it never reaches the officer), or the officer refuses |
| Trust | The analyst's host sign-in; the officer's own sign-in and personal signing key |
| Version | Thresholds come from the host profile version, which the decision records |

### C11. Outbound claim bundle

| Term | Contract |
| --- | --- |
| Parties | The export packager writes it to the outbound folder; the host's transfer process carries it; the integrity gate receives it |
| Carries | Claims, run manifests, a summary of the adapter manifest and quality report (no rows), and any routine code or crosswalk files for registration |
| Caller must | Write only approved bundles; sign with the host key and the officer key |
| Provider guarantees | The gate verifies both signatures, every fingerprint and the core version's conformance, then checks each claim with the core; accepted claims enter the ledger as proposed, awaiting approval where a named person must approve |
| Refused when | Either signature is missing or invalid, the core version is not accepted, row-level data is present, or a claim cites a routine neither registered nor included for registration |
| Trust | Host signing key held in the enclave's key management; the officer's key |
| Version | Bundle schema version, set by the core |

## Ledger domain contracts (C12–C15)

In the ledger domain every request goes through the integrity gate, and only gate-signed entries reach the ledger.

### C12. Gate API

| Term | Contract |
| --- | --- |
| Parties | The integrity gate provides; the workbench, staff views and notebooks in the ledger domain, party submission forms, the drafting runner (C5) and the host transfer process (C11) call it |
| Carries | HTTPS requests with JSON bodies. Operations: submit a framing, plan or contest; request a draft; propose a claim; approve or refuse an item; register a routine; record a change event; import a bundle; read |
| Caller must | Sign in through the organization's single sign-on with multi-factor authentication, or present a service certificate; send an idempotency key with every write |
| Provider guarantees | Every request is checked for identity, role, policy and, for content, by the core; accepted writes are signed and passed to the ledger; every decision, accepted or refused, is logged with the policy version applied; repeated requests with the same key have one effect; unpublished content is readable only by ledger staff roles |
| Refused when | The role lacks the permission; the requester would approve their own draft; a policy is broken (early publication, a missing provenance class, a simulated respondent, a label differing by audience); or a core check fails |
| Trust | OIDC or SAML tokens from the organization; certificates for services |
| Version | Path-versioned (`/v1`); adding an operation or field is minor, removing or changing one is major |

### C13. Signed write

| Term | Contract |
| --- | --- |
| Parties | The integrity gate writes; the ledger service appends |
| Carries | One entry, the gate's signature, the policy version, and the requester's identity |
| Caller must | Connect over mutually authenticated TLS; sign every entry |
| Provider guarantees | Appends only gate-signed entries and returns the entry id and chain position; accepts no other write path; emergency access needs two people and is logged and reported |
| Refused when | The signature is invalid; the entry would edit or delete an existing one; or the nightly chain check has failed, in which case all writes stop until it is restored |
| Trust | Gate signing key in key management; certificates on both sides |
| Version | Entry schema version, set by the core |

### C14. Routine registry

| Term | Contract |
| --- | --- |
| Parties | The gate registers routines; the core looks them up, in the ledger domain directly and in F3 through a registry copy shipped in each release or binding package (C1) |
| Carries | Per routine: id, layer (core, domain library or topic binding), version, code fingerprint, declared inputs and outputs with their provenance labels, tests passed, author, approver, effective date, and the version it replaces |
| Caller must | Register a new version, never overwrite; include the test evidence and a named approver who is not the author |
| Provider guarantees | A fingerprint is never reassigned; registering a new version raises a change event that flags every claim built on the old one; entries are append-only |
| Refused when | Test evidence is missing, the approver is the author, or a declared input or output has no provenance label |
| Trust | Gate signature on each registry entry |
| Version | Registry schema version, set by the core |

### C15. Change feed

| Term | Contract |
| --- | --- |
| Parties | The ledger service publishes; the summaries, the publisher, the reassessment process and audit subscribe |
| Carries | Every appended entry, in chain order, with its id and position |
| Caller must | Process entries idempotently by entry id; write back only through the gate (C12), never to the ledger |
| Provider guarantees | Ordered, at-least-once delivery of every entry; a subscriber can resume from any chain position |
| Refused when | A subscriber requests a position beyond the chain's end |
| Trust | Service certificates |
| Version | Feed schema version, set by the core |

The reassessment process is how change events act: on a rule amendment, rate change or layout change, it asks the gate to set every dependent claim to under reassessment (G-2). Public events such as a rule amendment are recorded through the gate from their published source; a layout change arrives from F3 inside an outbound bundle.

## Publication contracts across F4 (C16–C17)

Nothing crosses F4 except a signed snapshot, released to every audience in one switch.

### C16. Publication snapshot

| Term | Contract |
| --- | --- |
| Parties | The publisher provides; the public site and every subscriber receive |
| Carries | All published content up to one chain position: claims, labels, trigger cards, research menu, glossary, the assumptions list and manifests, plus the chain position, the checkpoint hash and the publisher's signature |
| Caller must | Trigger publication only on the published schedule or by a governance-approved trigger recorded in the ledger |
| Provider guarantees | Runs the final display check (`check_render`) on everything; releases to all audiences at the same moment; records the publication as a ledger entry; publishes nothing if any step fails |
| Refused when | A display check fails, the trigger is not recorded, or the chain check fails |
| Trust | Publisher signing key in key management; public key published |
| Version | Snapshot schema version, set by the core; each snapshot names the core, domain library and registry versions behind it |

### C17. Public read and verification

| Term | Contract |
| --- | --- |
| Parties | The public site and read-only API provide; anyone reads |
| Carries | The current snapshot and every earlier one, as pages, exports and JSON; a verification tool |
| Caller must | Nothing; no sign-in is needed |
| Provider guarantees | Serves only signed snapshots; identical content and labels for every reader (I-4); the verification tool checks the snapshot signature and the hash chain from any checkpoint; earlier snapshots stay available |
| Refused when | A write is attempted; the API is read only |
| Trust | None required to read; the publisher's public key to verify |
| Version | Read API path-versioned (`/v1`) |

## Cross-cutting rules

Five rules apply to every contract: one set of keys, one versioning scheme, one naming rule for functions, one refusal record and one audit event format.

### Keys and signatures

Signatures carry trust across every firewall; no session crosses F3.

| Key | Held by | Signs | Checked by |
| --- | --- | --- | --- |
| Release key | Foundation key management | Release bundles and binding packages (C1) | Host import process; conformance suite |
| Test owner key | The test owner | Sealed key fingerprints, synthetic delivery manifests, test results (C2, C3) | Build team; anyone after a key is revealed |
| Job token | Issued by the gate, one per job | Draft bundles (C5) | Integrity gate |
| Host key | The enclave's key management | Outbound claim bundles (C11) | Integrity gate |
| Officer key | The disclosure officer | Disclosure decisions (C10, C11) | Integrity gate |
| Gate key | Ledger domain key management | Ledger and registry entries (C13, C14) | Ledger service; public verification |
| Publisher key | Ledger domain key management | Publication snapshots (C16) | Anyone |
| Service certificates | Each service | Mutually authenticated connections (C12, C13, C15) | The connecting peer |

Sign-in by domain: the host's own single sign-on and multi-factor authentication inside F3; the organization's single sign-on and multi-factor authentication in the ledger domain; none in the public domain. In the demonstrator, keys are files flagged as stand-ins and roles are chosen at sign-in.

### Versioning

- Every contract's payload carries a schema version, following semantic versioning. A reader accepts any version with its own major number.
- A new major version of the core or of any contract needs a fresh conformance run and a fresh host acceptance before use.
- Every claim records the versions it rests on: assumptions list, data (adapter run), core, domain library, routine fingerprints and gate policy. Any claim can be reproduced from those.

### Function names

The contracts name functions in snake\_case, for example `load_manifest`. In the Scala code the same functions use camelCase (`loadManifest`), and each one's doc comment carries its contract name, so the traceability check can match code to contract. Names in the generated JSON Schema files and the API follow the contracts.

### Refusal record

Every refusal in every contract returns the same record and changes nothing.

| Field | Meaning |
| --- | --- |
| `code` | Short refusal code, such as `signature_invalid` or `self_approval` |
| `contract` | C0 to C17 |
| `rule` | The requirement or policy broken, such as `B-5` or `policy.embargo` |
| `detail` | One plain sentence for the person who will fix it |
| `where` | Field path or file and record, never the data itself |
| `retryable` | Whether resending unchanged could succeed |
| `request_id`, `refused_at` | For tracing in the audit log |

### Audit events

Each contract emits `received`, `accepted` or `refused`, and `completed` events, prefixed with its number (`C11.refused`). Every event records its id, time, actor, contract, versions, outcome and refusal code. Events inside F3 go to the host's log and never leave it; each outbound bundle carries only a summary. Events in the ledger domain go to the append-only audit log, which auditors can read in full.

## Open questions

Seven decisions are needed before these contracts are final.

- [ ] **Signature technology.** X.509 certificates with a host-run authority, OpenPGP, or a transparency-log service such as Sigstore. The choice must work offline inside F3.
- [ ] **Key custody in each host.** Whether the host's key management can hold the host key and the officer's key, or the officer signs with a hardware token.
- [ ] **Output check thresholds.** The minimum count of 11 and the 5-day decision time are the synthetic host's settings; each real host's own rules replace them in its profile.
- [ ] **Registry copy inside F3.** Shipping the registry in each release or binding package (C14) means new routines wait for the next import. Confirm whether the host allows a faster route for registry and crosswalk files.
- [ ] **Gate API transport.** HTTPS with JSON is assumed; confirm it fits the organizations' sign-in systems and any network rules in the ledger domain's hosting.
- [ ] **Storage format behind C7.** Parquet files or tables in the host's database, as also open in the Data Schemas doc.
- [ ] **Local AI inside F3.** If a host allows a model on its own hardware, a further contract is needed between that model and the notebooks, and F2 as drawn no longer holds for that host.
