package fathom.types

// BS §2: six provenance classes, ordered by falsifiability.
// Stipulated and Assumed cannot be corrected by data; they must be
// enumerated and swept (BS §3.3, FR-B-1).
enum Provenance:
  case Stipulated // declared by a named party; no data settles it
  case Measured   // recorded observation with a documented protocol
  case Elicited   // expert or stakeholder judgment; documented process
  case Estimated  // derived by a statistical model from measured quantities
  case Assumed    // inherited default; not checked against data
  case Imported   // from another jurisdiction; comparability declared
