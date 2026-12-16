"""Record linkage and pseudonymous key generation.

Keys are stable across deliveries for the same entity (C7).
Direct identifiers are dropped after linking; they never appear in core tables.
SSN canary check: 900-999 area numbers must not appear after linking (DR-10).
"""

from __future__ import annotations

import hashlib
import hmac
import re
from dataclasses import dataclass
from typing import Any

SSN_CANARY_RE = re.compile(r"\b9\d{2}-?\d{2}-?\d{4}\b")

CANARY_CHECK_FIELDS = frozenset(["HOH_SSN", "SSN", "source_record_id"])


@dataclass(frozen=True)
class LinkReport:
    adapter_run_id: str
    left_dataset: str
    right_dataset: str
    method: str
    match_rate: float
    uncertain_count: int
    threshold: float
    passed: bool


def make_surrogate_key(entity_type: str, natural_key: str, secret: bytes) -> str:
    """HMAC-SHA256 keyed hash → 16-character hex prefix. Stable for same inputs."""
    msg = f"{entity_type}:{natural_key}".encode()
    h = hmac.new(secret, msg, hashlib.sha256)
    return h.hexdigest()[:16]


def drop_direct_identifiers(
    row: dict[str, Any], id_fields: frozenset[str]
) -> dict[str, Any]:
    """Return a new row with all direct-identifier fields removed."""
    return {k: v for k, v in row.items() if k not in id_fields}


def canary_check(rows: list[dict[str, Any]]) -> list[str]:
    """Return field paths where a synthetic SSN canary appears after linking.

    Any SSN with area 900-999 surviving into output is a data-guard failure.
    """
    hits: list[str] = []
    for i, row in enumerate(rows):
        for key, val in row.items():
            if isinstance(val, str) and SSN_CANARY_RE.search(val):
                hits.append(f"row={i} field={key}")
    return hits


def link_exact(
    adapter_run_id: str,
    left_rows: list[dict[str, Any]],
    right_rows: list[dict[str, Any]],
    left_key: str,
    right_key: str,
    left_dataset: str,
    right_dataset: str,
    threshold: float = 0.80,
) -> tuple[dict[str, dict[str, Any]], LinkReport]:
    """Exact-ID linkage. Returns (right_by_left_key, link_report)."""
    right_index: dict[str, dict[str, Any]] = {}
    for row in right_rows:
        k = row.get(right_key, "")
        if k:
            right_index[k] = row

    matched = 0
    result: dict[str, dict[str, Any]] = {}
    for row in left_rows:
        k = row.get(left_key, "")
        if k and k in right_index:
            matched += 1
            result[k] = right_index[k]

    total = len(left_rows)
    match_rate = matched / max(total, 1)
    report = LinkReport(
        adapter_run_id=adapter_run_id,
        left_dataset=left_dataset,
        right_dataset=right_dataset,
        method="exact_id",
        match_rate=match_rate,
        uncertain_count=0,
        threshold=threshold,
        passed=match_rate >= threshold,
    )
    return result, report
