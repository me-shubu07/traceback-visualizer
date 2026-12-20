"""Command-line runner used by tests and (from Phase 2) the evaluation harness.

Examples:
    python -m traceback_analyzer.cli --code-file main.py --traceback-file error.txt
    echo '{"code": "print(x)", "traceback": "..."}' | python -m traceback_analyzer.cli

Only the final JSON result is written to stdout, which keeps it easy to pipe
into evaluation scripts.
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from .analyzer import analyze_json


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="traceback_analyzer",
        description="Analyze Python code and a traceback without executing the code.",
    )
    parser.add_argument("--code-file", help="UTF-8 file containing the Python source.")
    parser.add_argument("--traceback-file", help="UTF-8 file containing the traceback text.")
    args = parser.parse_args(argv)

    try:
        if args.code_file or args.traceback_file:
            if not (args.code_file and args.traceback_file):
                parser.error("--code-file and --traceback-file must be used together")
            code = Path(args.code_file).read_text(encoding="utf-8")
            traceback_text = Path(args.traceback_file).read_text(encoding="utf-8")
        else:
            payload = json.loads(sys.stdin.read() or "{}")
            code = str(payload.get("code", ""))
            traceback_text = str(payload.get("traceback", ""))
    except (OSError, json.JSONDecodeError) as error:
        print(f"Input error: {error}", file=sys.stderr)
        return 2

    print(analyze_json(code, traceback_text))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
