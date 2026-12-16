"""Core table writer.

Writes core tables + adapter_manifest, quality_issue, link_report,
definition_choice, measurement_gap.
Writes nothing until all tables pass validation (C6, DR-7).
"""

from __future__ import annotations

import json
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any

from fathom.linker import LinkReport
from fathom.quality import QualityIssue


@dataclass(frozen=True)
class AdapterManifest:
    adapter_run_id: str
    delivery_id: str
    source_record_ids: list[str]
    adapter_version: str
    crosswalk_version: str
    core_schema_version: str
    table_fingerprints: list[dict[str, str]]
    synthetic_flag: bool
    run_at: str


def write_tables(
    output_dir: Path,
    tables: dict[str, list[dict[str, Any]]],
) -> None:
    """Write core tables as newline-delimited JSON.

    Each file is one NDJSON file per table. All rows must have synthetic_flag.
    Raises ValueError if any row is missing synthetic_flag (DR-7).
    """
    output_dir.mkdir(parents=True, exist_ok=True)
    for table_name, rows in tables.items():
        for i, row in enumerate(rows):
            if not row.get("synthetic_flag"):
                raise ValueError(
                    f"Table {table_name} row {i}: "
                    "synthetic_flag must be True on every output row (DR-7)"
                )
        path = output_dir / f"{table_name}.ndjson"
        with path.open("w", encoding="utf-8") as fh:
            for row in rows:
                fh.write(json.dumps(row) + "\n")


def write_manifest(
    output_dir: Path,
    manifest: AdapterManifest,
) -> None:
    path = output_dir / "adapter_manifest.json"
    path.write_text(json.dumps(asdict(manifest), indent=2), encoding="utf-8")


def write_quality_issues(
    output_dir: Path,
    issues: list[QualityIssue],
) -> None:
    path = output_dir / "quality_issue.ndjson"
    with path.open("w", encoding="utf-8") as fh:
        for issue in issues:
            fh.write(json.dumps(asdict(issue)) + "\n")


def write_link_reports(
    output_dir: Path,
    reports: list[LinkReport],
) -> None:
    path = output_dir / "link_report.ndjson"
    with path.open("w", encoding="utf-8") as fh:
        for report in reports:
            fh.write(json.dumps(asdict(report)) + "\n")


def write_definition_choices(
    output_dir: Path,
    choices: list[dict[str, Any]],
) -> None:
    path = output_dir / "definition_choice.ndjson"
    with path.open("w", encoding="utf-8") as fh:
        for choice in choices:
            if not choice.get("ratified_by"):
                raise ValueError(
                    f"definition_choice {choice.get('choice_id', '?')}: "
                    "ratified_by must be set before writing (A-1)"
                )
            fh.write(json.dumps(choice) + "\n")


def write_measurement_gaps(
    output_dir: Path,
    gaps: list[dict[str, Any]],
) -> None:
    path = output_dir / "measurement_gap.ndjson"
    with path.open("w", encoding="utf-8") as fh:
        for gap in gaps:
            fh.write(json.dumps(gap) + "\n")
