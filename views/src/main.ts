// Fathom views — entry point.
// Exports all view renderers for use by the HTML shell.
// NF-6: no outbound network — fonts bundled, ledger API local.
// I-5: no forecasts, unsupported probabilities, or recommendations rendered.

export { renderPossibilityMap } from "./components/PossibilityMap.js";
export type { PossibilityMapData } from "./components/PossibilityMap.js";

export { renderOptionScreen } from "./components/OptionScreen.js";
export type { OptionScreenData, PlanRow } from "./components/OptionScreen.js";

export { renderTriggerCards } from "./components/TriggerCards.js";
export type { TriggerCardsData } from "./components/TriggerCards.js";

export { renderResearchMenu } from "./components/ResearchMenu.js";
export type { ResearchMenuData } from "./components/ResearchMenu.js";

export { renderRivalFramings } from "./components/RivalFramings.js";
export type { RivalFramingsData } from "./components/RivalFramings.js";

export { renderGlossary, GLOSSARY_TERMS } from "./components/Glossary.js";
export type { GlossaryTerm } from "./components/Glossary.js";

export { renderVerdict, renderWatermark, checkRender, STANDING_LINE } from "./lib/render.js";
export { fetchSnapshot } from "./lib/ledger.js";
export type * from "./lib/types.js";
