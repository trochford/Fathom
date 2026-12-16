// Read-only ledger client (C17 public API).
// Views read; they never construct core types.

import type { ClaimRecord, SweepResult, FathomWarning, Watermark } from "./types.js";

export interface LedgerSnapshot {
  watermark: Watermark;
  sweepResult: SweepResult;
  claims: ClaimRecord[];
  warnings: FathomWarning[];
}

export type LedgerError =
  | { type: "NetworkError"; detail: string }
  | { type: "SchemaVersionMismatch"; expected: string; actual: string }
  | { type: "SyntheticFlagMissing" };

export async function fetchSnapshot(
  ledgerUrl: string,
  coreSchemaVersion: string
): Promise<LedgerSnapshot | LedgerError> {
  try {
    const resp = await fetch(`${ledgerUrl}/snapshot`, {
      headers: { "X-Core-Schema-Version": coreSchemaVersion },
    });
    if (!resp.ok) {
      return { type: "NetworkError", detail: `HTTP ${resp.status}` };
    }
    const data = (await resp.json()) as Record<string, unknown>;

    // Verify synthetic flag before consuming any data (DR-7).
    const wm = data["watermark"] as Record<string, unknown> | undefined;
    if (!wm || wm["syntheticFlag"] !== true) {
      return { type: "SyntheticFlagMissing" };
    }

    return data as unknown as LedgerSnapshot;
  } catch (err) {
    return { type: "NetworkError", detail: String(err) };
  }
}
