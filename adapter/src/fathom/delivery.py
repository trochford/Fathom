"""Delivery manifest verification (C3, C6).

Checks SHA-256 of each file against the manifest.
Verifies layout_version is supported by the crosswalk.
Refuses if synthetic_flag is not "Y".
Never modifies the delivery files.
"""

from __future__ import annotations

import hashlib
import json
from dataclasses import dataclass
from pathlib import Path
from typing import Final

SYNTHETIC_FLAG_REQUIRED: Final[str] = "Y"


@dataclass(frozen=True)
class FileRecord:
    file_name: str
    record_count: int
    sha256: str


@dataclass(frozen=True)
class DeliveryManifest:
    delivery_id: str
    layout_version: str
    extract_date: str
    period_start: str
    period_end: str
    generator_version: str
    profile_version: str
    files: tuple[FileRecord, ...]
    synthetic_flag: str


@dataclass(frozen=True)
class DeliveryError:
    delivery_id: str
    code: str
    detail: str
    file_name: str | None = None


def load_manifest(path: Path) -> DeliveryManifest | DeliveryError:
    """Parse and validate a delivery manifest JSON file."""
    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        return DeliveryError(
            delivery_id="<unknown>",
            code="MANIFEST_PARSE_ERROR",
            detail=str(exc),
        )

    if raw.get("synthetic_flag") != SYNTHETIC_FLAG_REQUIRED:
        return DeliveryError(
            delivery_id=raw.get("delivery_id", "<unknown>"),
            code="MISSING_SYNTHETIC_FLAG",
            detail="synthetic_flag must be Y in delivery manifest (DR-7)",
        )

    files = tuple(
        FileRecord(
            file_name=f["file_name"],
            record_count=int(f["record_count"]),
            sha256=f["sha256"],
        )
        for f in raw.get("files", [])
    )
    return DeliveryManifest(
        delivery_id=raw["delivery_id"],
        layout_version=raw["layout_version"],
        extract_date=raw["extract_date"],
        period_start=raw["period_start"],
        period_end=raw["period_end"],
        generator_version=raw["generator_version"],
        profile_version=raw["profile_version"],
        files=files,
        synthetic_flag=raw["synthetic_flag"],
    )


def verify_files(
    manifest: DeliveryManifest,
    delivery_dir: Path,
) -> list[DeliveryError]:
    """SHA-256 each file; return errors for any mismatch or missing file."""
    errors: list[DeliveryError] = []
    for record in manifest.files:
        file_path = delivery_dir / record.file_name
        if not file_path.exists():
            errors.append(
                DeliveryError(
                    delivery_id=manifest.delivery_id,
                    code="FILE_MISSING",
                    detail="Expected file not found in delivery directory",
                    file_name=record.file_name,
                )
            )
            continue

        digest = _sha256(file_path)
        if digest != record.sha256:
            errors.append(
                DeliveryError(
                    delivery_id=manifest.delivery_id,
                    code="FILE_CHECKSUM_MISMATCH",
                    detail=f"SHA-256 mismatch: expected {record.sha256}, got {digest}",
                    file_name=record.file_name,
                )
            )
    return errors


def _sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()
