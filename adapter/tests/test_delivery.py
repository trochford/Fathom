"""Tests for delivery manifest verification (C3, C6)."""

from __future__ import annotations

import hashlib
import json
from pathlib import Path

from fathom.delivery import (
    DeliveryError,
    DeliveryManifest,
    FileRecord,
    load_manifest,
    verify_files,
)


def _write_manifest(tmp_path: Path, data: dict) -> Path:
    p = tmp_path / "SYN_DELIVERY_MANIFEST.json"
    p.write_text(json.dumps(data), encoding="utf-8")
    return p


MINIMAL_MANIFEST = {
    "delivery_id": "TEST000001",
    "layout_version": "1.0",
    "extract_date": "2026-01-01",
    "period_start": "2015-01-01",
    "period_end": "2025-12-31",
    "generator_version": "v0.1",
    "profile_version": "v0.1",
    "files": [],
    "synthetic_flag": "Y",
}


def test_load_manifest_ok(tmp_path: Path) -> None:
    p = _write_manifest(tmp_path, MINIMAL_MANIFEST)
    result = load_manifest(p)
    assert isinstance(result, DeliveryManifest)
    assert result.delivery_id == "TEST000001"
    assert result.synthetic_flag == "Y"


def test_load_manifest_missing_synthetic_flag(tmp_path: Path) -> None:
    bad = {**MINIMAL_MANIFEST, "synthetic_flag": "N"}
    p = _write_manifest(tmp_path, bad)
    result = load_manifest(p)
    assert isinstance(result, DeliveryError)
    assert result.code == "MISSING_SYNTHETIC_FLAG"


def test_load_manifest_bad_json(tmp_path: Path) -> None:
    p = tmp_path / "SYN_DELIVERY_MANIFEST.json"
    p.write_text("not json", encoding="utf-8")
    result = load_manifest(p)
    assert isinstance(result, DeliveryError)
    assert result.code == "MANIFEST_PARSE_ERROR"


def test_verify_files_ok(tmp_path: Path) -> None:
    content = b"hello world"
    digest = hashlib.sha256(content).hexdigest()
    (tmp_path / "SYN_LIC_PROVIDER.txt").write_bytes(content)
    manifest = DeliveryManifest(
        delivery_id="X",
        layout_version="1.0",
        extract_date="2026-01-01",
        period_start="2015-01-01",
        period_end="2025-12-31",
        generator_version="v0.1",
        profile_version="v0.1",
        files=(FileRecord("SYN_LIC_PROVIDER.txt", 1, digest),),
        synthetic_flag="Y",
    )
    errors = verify_files(manifest, tmp_path)
    assert errors == []


def test_verify_files_mismatch(tmp_path: Path) -> None:
    (tmp_path / "SYN_LIC_PROVIDER.txt").write_bytes(b"hello world")
    manifest = DeliveryManifest(
        delivery_id="X",
        layout_version="1.0",
        extract_date="2026-01-01",
        period_start="2015-01-01",
        period_end="2025-12-31",
        generator_version="v0.1",
        profile_version="v0.1",
        files=(FileRecord("SYN_LIC_PROVIDER.txt", 1, "0" * 64),),
        synthetic_flag="Y",
    )
    errors = verify_files(manifest, tmp_path)
    assert len(errors) == 1
    assert errors[0].code == "FILE_CHECKSUM_MISMATCH"


def test_verify_files_missing(tmp_path: Path) -> None:
    manifest = DeliveryManifest(
        delivery_id="X",
        layout_version="1.0",
        extract_date="2026-01-01",
        period_start="2015-01-01",
        period_end="2025-12-31",
        generator_version="v0.1",
        profile_version="v0.1",
        files=(FileRecord("SYN_MISSING.txt", 0, "0" * 64),),
        synthetic_flag="Y",
    )
    errors = verify_files(manifest, tmp_path)
    assert len(errors) == 1
    assert errors[0].code == "FILE_MISSING"
