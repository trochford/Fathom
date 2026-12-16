"""Crosswalk engine — applies state-layout YAML to extract rows.

Each mapping that is a choice is recorded as a definition_choice record
(adapter/CLAUDE.md, DR-7). Silent defaults are forbidden.
"""

from __future__ import annotations

import contextlib
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

_yaml_module: Any = None
with contextlib.suppress(ImportError):
    import yaml as _yaml_module  # type: ignore[import-untyped]


@dataclass(frozen=True)
class FieldMapping:
    src_field: str
    dst_field: str
    transform: str          # "identity", "code_lookup", "date_reformat", "numeric"
    code_map: dict[str, str] = field(default_factory=dict[str, str])
    definition_choice_id: str | None = None   # set if mapping is a choice


@dataclass(frozen=True)
class TableMapping:
    src_table: str
    dst_table: str
    field_mappings: tuple[FieldMapping, ...]
    synthetic_flag_field: str = "SYN_FLAG"


@dataclass(frozen=True)
class CrosswalkConfig:
    state_layout: str
    crosswalk_version: str
    supported_layout_versions: tuple[str, ...]
    tables: tuple[TableMapping, ...]


@dataclass(frozen=True)
class MappedRow:
    dst_table: str
    row: dict[str, Any]


@dataclass(frozen=True)
class MappingError:
    src_table: str
    record_number: int
    field_name: str
    code: str
    detail: str


def load_crosswalk(crosswalk_path: Path) -> CrosswalkConfig | MappingError:
    """Load a crosswalk YAML. Returns config or error on parse failure."""
    if _yaml_module is None:
        return MappingError(
            src_table="<crosswalk>",
            record_number=0,
            field_name="<config>",
            code="YAML_NOT_AVAILABLE",
            detail="PyYAML is not installed; crosswalk loading requires it",
        )
    try:
        raw = _yaml_module.safe_load(crosswalk_path.read_text(encoding="utf-8"))
    except (OSError, Exception) as exc:  # noqa: BLE001
        return MappingError(
            src_table="<crosswalk>",
            record_number=0,
            field_name="<config>",
            code="CROSSWALK_PARSE_ERROR",
            detail=str(exc),
        )

    tables = tuple(
        TableMapping(
            src_table=t["src_table"],
            dst_table=t["dst_table"],
            field_mappings=tuple(
                FieldMapping(
                    src_field=m["src"],
                    dst_field=m["dst"],
                    transform=m.get("transform", "identity"),
                    code_map=m.get("code_map", {}),
                    definition_choice_id=m.get("definition_choice_id"),
                )
                for m in t.get("fields", [])
            ),
        )
        for t in raw.get("tables", [])
    )
    return CrosswalkConfig(
        state_layout=raw["state_layout"],
        crosswalk_version=raw["crosswalk_version"],
        supported_layout_versions=tuple(raw.get("supported_layout_versions", [])),
        tables=tables,
    )


def apply_mapping(
    src_row: dict[str, str],
    table_mapping: TableMapping,
    record_number: int,
) -> MappedRow | MappingError:
    """Apply one table mapping to one source row."""
    if src_row.get(table_mapping.synthetic_flag_field) != "Y":
        return MappingError(
            src_table=table_mapping.src_table,
            record_number=record_number,
            field_name=table_mapping.synthetic_flag_field,
            code="MISSING_SYNTHETIC_FLAG",
            detail="SYN_FLAG must be Y on every extract record (DR-7)",
        )

    dst: dict[str, Any] = {"synthetic_flag": True}

    for fm in table_mapping.field_mappings:
        raw_val = src_row.get(fm.src_field, "")
        mapped = _apply_transform(raw_val, fm)
        if isinstance(mapped, MappingError):
            return MappingError(
                src_table=table_mapping.src_table,
                record_number=record_number,
                field_name=fm.src_field,
                code=mapped.code,
                detail=mapped.detail,
            )
        if fm.code_map and fm.src_field != fm.dst_field:
            dst[f"src_{fm.dst_field}"] = raw_val
        dst[fm.dst_field] = mapped

    return MappedRow(dst_table=table_mapping.dst_table, row=dst)


def _apply_transform(val: str, fm: FieldMapping) -> Any | MappingError:
    match fm.transform:
        case "identity":
            return val or None
        case "code_lookup":
            if val not in fm.code_map:
                return MappingError(
                    src_table="",
                    record_number=0,
                    field_name=fm.src_field,
                    code="UNKNOWN_CODE",
                    detail=f"Code not in dictionary (field={fm.src_field})",
                )
            return fm.code_map[val]
        case "numeric":
            if not val:
                return None
            try:
                return float(val)
            except ValueError:
                return MappingError(
                    src_table="",
                    record_number=0,
                    field_name=fm.src_field,
                    code="NUMERIC_PARSE_ERROR",
                    detail=f"Cannot parse numeric value (field={fm.src_field})",
                )
        case "date_reformat":
            return _reformat_date(val, fm.src_field)
        case _:
            return val or None


def _reformat_date(val: str, field_name: str) -> str | None | MappingError:
    """Convert MMDDYYYY → ISO 8601 date, or pass through YYYY-MM-DD."""
    if not val:
        return None
    if len(val) == 8 and val.isdigit():
        return f"{val[4:8]}-{val[0:2]}-{val[2:4]}"
    if len(val) == 10 and val[4] == "-" and val[7] == "-":
        return val
    return MappingError(
        src_table="",
        record_number=0,
        field_name=field_name,
        code="DATE_FORMAT_UNRECOGNISED",
        detail=f"Cannot parse date (field={field_name})",
    )
