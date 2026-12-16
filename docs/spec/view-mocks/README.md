# View mocks: the four demonstrator views

Snapshot, 2026-12-15, of the design canvas "Fathom demonstrator: four views (mock)" (https://claude.ai/artifact/ERsSQ8DwPyEqynkbfXkCXp, last changed 2026-12-02). These are the starting design for `views/` (decision record 0005). They are mocks for feedback, not a specification: where they differ from the requirements, the requirements win.

| View (requirement I-1) | Page | Screenshot |
| --- | --- | --- |
| Possibility map | `1-possibility-map.html` | `1-possibility-map.png` |
| Option screen (plans × explanations) | `2-option-screen.html` | `2-option-screen.png` |
| Trigger cards (what to watch) | `3-trigger-cards.html` | `3-trigger-cards.png` |
| Research menu (studies worth funding) | `4-research-menu.html` | `4-research-menu.png` |
| Glossary, shown at the foot of every view | `glossary.html` | `glossary.png` |

## What to take from them

- Layout, navigation and wording: plain names first, with dotted-underlined terms linking to the glossary (I-2).
- The watermark bar on every view: synthetic data, illustrative figures, assumptions-list and data versions, evidence cutoff (DR-7, NF-1).
- The four verdict labels and their visual treatment (E-2), warnings raised before testing (FR-K), reach statements (E-7), and the standing line "no forecasts, no probabilities the evidence cannot support, no recommendation of which plan to adopt" (I-5).

## What not to take from them

- **The numbers.** They are worked by hand from the Wisconsin example (1,300 staff needed, 1,100 available, about 8,500 slots), not from the synthetic state. Built views show only what the ledger holds.
- **External fonts.** The pages load Inter and Space Grotesk from Google Fonts. Built views must bundle their fonts, because hosts allow no outbound network (NF-6). The screenshots were rendered without those fonts.
- **The page structure.** The HTML is static with inline styles, converted from the design canvas (its `<x-dc>` and `<helmet>` wrappers removed and links between boards rewritten). It is a picture to match, not code to reuse.
