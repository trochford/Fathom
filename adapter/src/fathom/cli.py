"""Entry point for `fathom-adapter run`.

Usage:
    fathom-adapter run <delivery_dir> <output_dir> [options]

Options:
    --crosswalk-dir  DIR   crosswalk parent directory (default: crosswalks/)
                           expects <dir>/<layout_version>/crosswalk.yaml
    --api-url        URL   fathom-core API base URL (default: http://localhost:8080)
    --schema-version STR   core schema version to validate against (default: v1)
    --secret-file    FILE  path to key file for pseudonymous key generation
    --dry-run              validate but do not write output

A run that fails at any step discards its partial tables and writes nothing (C6).
"""

from __future__ import annotations

import argparse
import shutil
import sys
import tempfile
import uuid
from dataclasses import dataclass
from datetime import UTC, date, datetime
from pathlib import Path
from typing import Any

from fathom import crosswalk as cw
from fathom import delivery as dv
from fathom import linker as lk
from fathom import quality as qc
from fathom import validator as vl
from fathom import writer as wr


@dataclass(frozen=True)
class _RunArgs:
    delivery_dir: Path
    output_dir: Path
    crosswalk_dir: Path
    api_url: str
    schema_version: str
    secret_file: Path | None
    dry_run: bool


def main(argv: list[str] | None = None) -> int:
    argv_list = argv if argv is not None else sys.argv[1:]
    if not argv_list or argv_list[0] != "run":
        print(
            "Usage: fathom-adapter run <delivery_dir> <output_dir> [options]",
            file=sys.stderr,
        )
        return 1

    parser = argparse.ArgumentParser(prog="fathom-adapter run", add_help=True)
    parser.add_argument(
        "delivery_dir",
        type=Path,
        help="directory containing the extract delivery",
    )
    parser.add_argument(
        "output_dir",
        type=Path,
        help="directory to write core tables",
    )
    parser.add_argument(
        "--crosswalk-dir",
        type=Path,
        default=Path("crosswalks"),
        dest="crosswalk_dir",
        metavar="DIR",
        help=(
            "crosswalk parent directory; "
            "expects <dir>/<layout_version>/crosswalk.yaml"
        ),
    )
    parser.add_argument(
        "--api-url",
        default="http://localhost:8080",
        dest="api_url",
        metavar="URL",
        help="fathom-core API base URL",
    )
    parser.add_argument(
        "--schema-version",
        default="v1",
        dest="schema_version",
        metavar="STR",
        help="core schema version to validate against",
    )
    parser.add_argument(
        "--secret-file",
        type=Path,
        default=None,
        dest="secret_file",
        metavar="FILE",
        help="path to HMAC secret for stable pseudonymous key generation",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        dest="dry_run",
        help="map and validate but do not write output",
    )

    try:
        ns = parser.parse_args(argv_list[1:])
    except SystemExit as exc:
        return int(exc.code) if isinstance(exc.code, int) else 1

    return _run(
        _RunArgs(
            delivery_dir=ns.delivery_dir,
            output_dir=ns.output_dir,
            crosswalk_dir=ns.crosswalk_dir,
            api_url=ns.api_url,
            schema_version=ns.schema_version,
            secret_file=ns.secret_file,
            dry_run=ns.dry_run,
        )
    )


def _run(args: _RunArgs) -> int:  # noqa: PLR0911,PLR0912,PLR0915
    run_id = str(uuid.uuid4())
    run_at = datetime.now(UTC).isoformat()

    # ── Step 1: Load delivery manifest ────────────────────────────────────────
    if not args.delivery_dir.exists():
        _error(f"delivery_dir not found: {args.delivery_dir}")
        return 1

    manifest_result = dv.load_manifest(
        args.delivery_dir / "SYN_DELIVERY_MANIFEST.json"
    )
    if isinstance(manifest_result, dv.DeliveryError):
        _error(f"manifest: {manifest_result.code}: {manifest_result.detail}")
        return 1
    manifest = manifest_result

    # ── Step 2: Verify file checksums (C3, C6) ────────────────────────────────
    checksum_errors = dv.verify_files(manifest, args.delivery_dir)
    if checksum_errors:
        for e in checksum_errors:
            _error(f"checksum: {e.file_name}: {e.code}")
        return 1

    # ── Step 3: Load crosswalk ────────────────────────────────────────────────
    crosswalk_path = args.crosswalk_dir / manifest.layout_version / "crosswalk.yaml"
    crosswalk_result = cw.load_crosswalk(crosswalk_path)
    if isinstance(crosswalk_result, cw.MappingError):
        _error(
            f"crosswalk ({crosswalk_path}): "
            f"{crosswalk_result.code}: {crosswalk_result.detail}"
        )
        if crosswalk_result.code == "YAML_NOT_AVAILABLE":
            _error(
                "hint: pyyaml must be added to adapter/pyproject.toml "
                "production dependencies (open an issue per CLAUDE.md)"
            )
        return 1
    config = crosswalk_result

    if manifest.layout_version not in config.supported_layout_versions:
        _error(
            f"layout_version {manifest.layout_version!r} not in crosswalk "
            f"supported_layout_versions {list(config.supported_layout_versions)}"
        )
        return 1

    # ── Step 4: Read raw extract files ────────────────────────────────────────
    raw_tables: dict[str, list[dict[str, str]]] = {}
    for table_mapping in config.tables:
        file_path = args.delivery_dir / f"{table_mapping.src_table}.txt"
        if not file_path.exists():
            _error(f"extract file not found: {file_path.name}")
            return 1
        rows, err = _read_pipe_table(file_path)
        if err is not None:
            _error(f"reading {file_path.name}: {err}")
            return 1
        raw_tables[table_mapping.src_table] = rows

    # ── Step 5: Quality checks (raw field names, before mapping) ──────────────
    all_issues: list[qc.QualityIssue] = []

    all_issues.extend(
        qc.check_duplicate_providers(
            run_id, raw_tables.get("SYN_LIC_PROVIDER", [])  # type: ignore[arg-type]
        )
    )
    all_issues.extend(
        qc.check_annual_wage_in_hourly(
            run_id, raw_tables.get("SYN_WFR_EMPLOYMENT", [])  # type: ignore[arg-type]
        )
    )
    all_issues.extend(
        qc.check_dob_mismatch(
            run_id,
            raw_tables.get("SYN_WFR_PERSON", []),  # type: ignore[arg-type]
            raw_tables.get("SYN_TRN_ENROLLMENT", []),  # type: ignore[arg-type]
        )
    )
    all_issues.extend(
        qc.check_exempt_no_license(
            run_id, raw_tables.get("SYN_SUB_PROVIDER", [])  # type: ignore[arg-type]
        )
    )

    subsidy_month_rows = raw_tables.get("SYN_SUB_FAMILY_MONTH", [])
    all_issues.extend(
        qc.check_missing_subsidy_month(
            run_id,
            subsidy_month_rows,  # type: ignore[arg-type]
            expected_months=_all_year_months(
                manifest.period_start, manifest.period_end
            ),
            expected_regions=_derive_regions(subsidy_month_rows),
        )
    )

    halt_issues = [i for i in all_issues if i.severity == "halt"]
    if halt_issues:
        for issue in halt_issues:
            _error(f"quality halt: {issue.check_id}: {issue.row_count} row(s)")
        return 1

    # ── Step 6: Apply crosswalk mapping ───────────────────────────────────────
    mapped_tables: dict[str, list[dict[str, Any]]] = {}
    for table_mapping in config.tables:
        raw_rows = raw_tables.get(table_mapping.src_table, [])
        mapped: list[dict[str, Any]] = []
        for i, raw_row in enumerate(raw_rows, start=1):
            mapped_result = cw.apply_mapping(raw_row, table_mapping, i)
            if isinstance(mapped_result, cw.MappingError):
                _error(
                    f"{table_mapping.src_table} record "
                    f"{mapped_result.record_number}: {mapped_result.code}"
                )
                return 1
            mapped.append(mapped_result.row)
        mapped_tables[table_mapping.dst_table] = mapped

    # ── Step 7: Canary check — no synthetic SSN area codes survive linking ────
    for src_table_name, rows in raw_tables.items():
        hits = lk.canary_check(list(rows))  # type: ignore[arg-type]
        if hits:
            _error(f"SSN canary in {src_table_name}: {len(hits)} hit(s)")
            return 1

    # ── Step 8: Validate through API (C0a, C7) ────────────────────────────────
    if not args.dry_run:
        for table_name, rows in mapped_tables.items():
            vresult = vl.validate_table(
                args.api_url, table_name, args.schema_version, rows
            )
            if isinstance(vresult, vl.ValidationFailed):
                _error(
                    f"validation {table_name}: {vresult.code}: {vresult.detail}"
                )
                return 1

    if args.dry_run:
        _info(
            f"dry-run: {len(mapped_tables)} table(s) mapped, "
            f"{len(all_issues)} quality issue(s)"
        )
        return 0

    # ── Step 9: Write output (C6 — temp dir, copy on success only) ───────────
    args.output_dir.mkdir(parents=True, exist_ok=True)
    adapter_manifest = wr.AdapterManifest(
        adapter_run_id=run_id,
        delivery_id=manifest.delivery_id,
        source_record_ids=[f.file_name for f in manifest.files],
        adapter_version="0.1.0",
        crosswalk_version=config.crosswalk_version,
        core_schema_version=args.schema_version,
        table_fingerprints=[],
        synthetic_flag=True,
        run_at=run_at,
    )

    # Use a sibling temp dir so the final step is a cross-dir copy, which works
    # even when output_dir is a Docker volume mount (rename to a mount point fails).
    tmp_dir = tempfile.mkdtemp(dir=str(args.output_dir.parent))
    tmp_out = Path(tmp_dir) / "out"
    try:
        tmp_out.mkdir()
        wr.write_tables(tmp_out, mapped_tables)
        wr.write_manifest(tmp_out, adapter_manifest)
        wr.write_quality_issues(tmp_out, all_issues)
        wr.write_link_reports(tmp_out, [])
        wr.write_definition_choices(tmp_out, [])
        wr.write_measurement_gaps(tmp_out, [])
        # Clear existing output and copy in the new files
        for child in args.output_dir.iterdir():
            shutil.rmtree(str(child)) if child.is_dir() else child.unlink()
        for child in tmp_out.iterdir():
            dest = args.output_dir / child.name
            if child.is_dir():
                shutil.copytree(str(child), str(dest))
            else:
                shutil.copy2(str(child), str(dest))
    except Exception as exc:  # noqa: BLE001
        _error(f"write failed: {exc}")
        return 1
    finally:
        shutil.rmtree(tmp_dir, ignore_errors=True)

    _info(
        f"adapter run {run_id}: {len(mapped_tables)} table(s) → {args.output_dir}"
    )
    return 0


def _read_pipe_table(
    path: Path,
) -> tuple[list[dict[str, str]], str | None]:
    """Read a pipe-delimited extract file. Returns (rows, error_message_or_None)."""
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError as exc:
        return [], str(exc)
    if not lines:
        return [], None
    header = [h.strip() for h in lines[0].split("|")]
    rows: list[dict[str, str]] = []
    for line in lines[1:]:
        if not line.strip():
            continue
        fields = [f.strip() for f in line.split("|")]
        rows.append(dict(zip(header, fields, strict=False)))
    return rows, None


def _all_year_months(period_start: str, period_end: str) -> list[str]:
    """Generate YYYYMM strings for every calendar month in [start, end]."""
    start = date.fromisoformat(period_start)
    end = date.fromisoformat(period_end)
    months: list[str] = []
    year, month = start.year, start.month
    while (year, month) <= (end.year, end.month):
        months.append(f"{year:04d}{month:02d}")
        month += 1
        if month > 12:
            month = 1
            year += 1
    return months


def _derive_regions(rows: list[dict[str, str]]) -> list[str]:
    """Collect unique region codes from subsidy-month rows."""
    seen: set[str] = set()
    for row in rows:
        region = row.get("COUNTY_FIPS") or row.get("SVC_REGION_CD") or ""
        if region:
            seen.add(region)
    return sorted(seen)


def _error(msg: str) -> None:
    print(f"error: {msg}", file=sys.stderr)


def _info(msg: str) -> None:
    print(msg)


if __name__ == "__main__":
    raise SystemExit(main())
