# 0005. Web views and notebooks over one engine and ledger

**Status:** Accepted, 2026-12-15. Closes the requirements' open decision on delivery form.

## Context

The requirements left open whether the demonstrator is a web application or a guided notebook. A web app suits decision makers and the interaction requirements (four views, plain names first, click-through to sources, adding a factor through a form, one view per party). A notebook suits the state's data analysts and is cheaper. The November 20 discussion pointed toward analysts first, but the success measures depend on both groups.

## Decision

Build both, over the same engine and ledger:

- **Web views** (`views/`, the `fathom-views` image) for legislative and agency staff and the four views of I-1.
- **Notebooks** inside the host's environment (F3) for analysts, calling the core through the command-line tool or the API (0002).

Every view reads from the ledger, so neither front end holds rules. Integrity rules that are hard to enforce in a notebook (I-4: nobody edits a label or verdict) are enforced by the core and the integrity gate, not by the front end.

## Consequences

- The mocked views in `docs/spec/view-mocks/` are the starting design for `views/`.
- Notebook work needs the `fathom-core` API available inside F3.

## Sources

"Demonstrator design planning" chat (Dec 2026); Repository Specification (`views/`); Component Contracts C0a, C8, C9 and C12; requirements I-1 to I-5.
