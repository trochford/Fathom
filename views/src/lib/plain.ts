// Plain-language names for Fathom codes (3.2). The only place codes become display names.
// Plain names never vary by audience (I-4).

export const PLAN_NAMES: Record<string, string> = {
  "P-STATUS-QUO": "No new action",
  "P-SUBSIDY": "Subsidy only",
  "P-WAGE": "Subsidy, $17.40 pay and apprenticeships",
  "P-PARITY": "Subsidy plus pre-K pay, credentialed staff only",
};

export const EXPLANATION_NAMES: Record<string, string> = {
  "A-WORKFORCE-PAY": "Pay alone",
  "A-WORKFORCE-BEYOND-PAY": "Pay plus recruits from other jobs",
};

export const VARIABLE_NAMES: Record<string, string> = {
  "sector-switching-fraction":
    "share of workers in elder care and disability care who would move into child care",
};

export const SECTOR_NAMES: Record<string, string> = {
  CCARE: "child care",
  ELDER: "elder care",
  DISABILITY: "disability care",
  K12: "public pre-K and schools",
};

export const WARNING_NAMES: Record<string, string> = {
  OutOfRange: "Beyond past experience",
  SharedPool: "Shared workers",
  ChoiceSetChange: "New options for workers",
  HiddenAttribute: "Not measured, not zero",
  ResponderHeldFixed: "Others may respond",
};

export const STRENGTH_NAMES: Record<string, string> = {
  CapacityBounded: "Limit from past staffing records",
  AccountingExcluded: "Limit from arithmetic alone",
  MechanismExcluded: "Limit set by a rule",
  Directional: "Direction known, size not",
  Bounds: "Range known",
  Contested: "Disputed",
};

export const DEFINITION_NAMES: Record<string, string> = {
  "DEF-STAFFED": "staffed places",
  "DEF-LICENSED": "licensed places",
};

export const PLACEMENT_NAMES: Record<string, string> = {
  core: "in the analysis",
  held_fixed_and_screened: "held fixed: checked, can't change a verdict here",
  connected_system: "treated as a linked system",
  measurement_gap: "not measured yet",
  out_of_scope: "out of scope",
  core_constraint: "constraint in the analysis core",
};

export const DISPUTE_KIND_NAMES: Record<string, string> = {
  causal: "about causes",
  value: "about values",
  measurement: "about measurement",
  position: "about positions",
  scope: "about scope",
};

export const DISPUTE_STATE_NAMES: Record<string, string> = {
  live: "open",
  not_yet_swept: "not yet tested",
  swept_not_arbitrated: "tested, not yet settled",
  resolved: "resolved",
};

export const CONSTRAINT_KIND_NAMES: Record<string, string> = {
  cannot: "Can't: capacity limits",
  wont: "Looks like a preference, may be a limit",
};

export const PARTY_ROLE_NAMES: Record<string, string> = {
  provider_association: "provider association",
  state_agency: "state agency",
  family_advocacy: "family advocacy",
};

export const VALIDITY_NAMES: Record<string, string> = {
  Current: "Current",
  Aging: "Aging",
  UnderReassessment: "Under reassessment",
  Stale: "Stale",
};

export const CAUSAL_ACCOUNT_NAMES: Record<string, string> = {
  compensation: "Compensation",
  take_up: "Take-up",
  fit_and_durability: "Fit and durability",
};

export const OBJECTIVE_LABEL_NAMES: Record<string, string> = {
  provider_viability: "Provider viability",
  compensation: "Compensation",
  families_served_per_dollar: "Families served per dollar",
  regional_equity: "Regional equity",
  schedule_fit: "Schedule fit",
  arrangement_stability: "Arrangement stability",
};

export const DISPUTE_LABEL_NAMES: Record<string, string> = {
  take_up_vs_compensation: "Take-up vs compensation",
  fit_vs_take_up: "Fit vs take-up",
  provider_viability_vs_family_access: "Provider viability vs family access",
};

export const DATASET_NAMES: Record<string, string> = {
  SYN_SEC_LABOR_QTR: "Quarterly employment by sector",
  SYN_OCC_WAGE_YR: "Yearly wages by occupation",
  SYN_RULE_RATIO: "Staff-to-child ratio rules",
  SYN_LIC_PROVIDER: "Licensed provider registry",
  SYN_WFR_PERSON: "Workforce person records",
  SYN_SUB_FAMILY_MONTH: "Subsidy family-month records",
  SYN_SUB_CHILD_MONTH: "Subsidy child-month records",
  SYN_HH_SURVEY: "Household survey",
  SYN_LIC_APPLICATION: "Licensing applications",
  SYN_CRED_ELIGIBILITY: "Credential eligibility records",
  SYN_JOB_ATTRIBUTE: "Job attribute records",
};

export const RULE_NAMES: Record<string, string> = {
  SYN_RULE_RATIO: "Staff-to-child ratio rules",
  SYN_RULE_ELIG: "Eligibility rules",
};

const ALL_DICTS: Record<string, Record<string, string>> = {
  plan: PLAN_NAMES,
  explanation: EXPLANATION_NAMES,
  variable: VARIABLE_NAMES,
  sector: SECTOR_NAMES,
  warning: WARNING_NAMES,
  strength: STRENGTH_NAMES,
  definition: DEFINITION_NAMES,
  placement: PLACEMENT_NAMES,
  disputeKind: DISPUTE_KIND_NAMES,
  disputeState: DISPUTE_STATE_NAMES,
  constraintKind: CONSTRAINT_KIND_NAMES,
  partyRole: PARTY_ROLE_NAMES,
  validity: VALIDITY_NAMES,
  causalAccount: CAUSAL_ACCOUNT_NAMES,
  objectiveLabel: OBJECTIVE_LABEL_NAMES,
  disputeLabel: DISPUTE_LABEL_NAMES,
  dataset: DATASET_NAMES,
  rule: RULE_NAMES,
};

export function plain(kind: string, code: string): string {
  return ALL_DICTS[kind]?.[code] ?? code;
}
