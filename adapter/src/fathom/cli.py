"""Entry point for `fathom-adapter run`.

Usage:
    fathom-adapter run <delivery_dir> <output_dir> [options]

Options:
    --crosswalk-dir  DIR   path to crosswalk YAML folder (default: crosswalks/)
    --api-url        URL   fathom-core API base URL (default: http://localhost:8080)
    --schema-version STR   core schema version to validate against
    --secret-file    FILE  path to key file for pseudonymous key generation
    --dry-run              validate but do not write output

A run that fails at any step discards its partial tables and writes nothing (C6).
"""

from __future__ import annotations

import sys


def main(argv: list[str] | None = None) -> int:
    args = argv if argv is not None else sys.argv[1:]
    if not args or args[0] != "run":
        print("Usage: fathom-adapter run <delivery_dir> <output_dir> [options]")
        return 1

    # Argument parsing is a stub; a full implementation requires the
    # argparse stdlib module (no extra dependency).
    if len(args) < 3:  # noqa: PLR2004
        print("Error: delivery_dir and output_dir are required")
        return 1

    delivery_dir = args[1]
    output_dir = args[2]

    print(f"fathom-adapter run: delivery={delivery_dir} output={output_dir}")
    print(
        "Note: full pipeline implementation is pending "
        "crosswalk ratification and API deployment"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
