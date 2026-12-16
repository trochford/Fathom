"""Core table validation via fathom-core API (C0a, C7).

Validates each table through POST /validate before writing.
Stops on any refusal — no partial writes (C6).
"""

from __future__ import annotations

import json
import urllib.request
from dataclasses import dataclass
from typing import Any


@dataclass(frozen=True)
class ValidationOk:
    table_name: str
    row_count: int


@dataclass(frozen=True)
class ValidationFailed:
    table_name: str
    code: str
    detail: str
    violations: list[str]


def validate_table(
    api_base_url: str,
    table_name: str,
    schema_version: str,
    rows: list[dict[str, Any]],
) -> ValidationOk | ValidationFailed:
    """POST to /validate; return Ok or Failed."""
    payload = {
        "tableId": table_name,
        "schemaVersion": schema_version,
        "records": json.dumps(rows),
    }
    body = json.dumps(payload).encode("utf-8")
    url = f"{api_base_url.rstrip('/')}/validate"

    try:
        req = urllib.request.Request(
            url,
            data=body,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=30) as resp:  # noqa: S310
            result: dict[str, Any] = json.loads(resp.read())
    except Exception as exc:  # noqa: BLE001
        return ValidationFailed(
            table_name=table_name,
            code="API_UNREACHABLE",
            detail=str(exc),
            violations=[],
        )

    if result.get("ok") is True:
        return ValidationOk(
            table_name=table_name,
            row_count=result.get("rowCount", len(rows)),
        )
    # Failures carry a nested "refusal" object (encodeValidationFailed); fall
    # back to flat fields to handle any future response shape changes.
    raw_refusal: Any = result.get("refusal")
    refusal: dict[str, Any] = raw_refusal if isinstance(raw_refusal, dict) else {}  # type: ignore[assignment]
    return ValidationFailed(
        table_name=table_name,
        code=str(refusal.get("code") or result.get("code") or "VALIDATION_FAILED"),
        detail=str(
            refusal.get("detail") or result.get("detail") or "API refused the table"
        ),
        violations=result.get("violations", []),
    )
