"""Export the evaluated evidence candidate bound to a protected intake journal."""
import argparse
from contextlib import closing
import hashlib
import json
from pathlib import Path
import re
import sqlite3

from evaluate import ROOT, load
from receipt_journal import canonical, read_chain


def export_candidate(root, report_path, database, expected_head, output_name):
    if not re.fullmatch(r"[0-9a-f]{64}", expected_head or ""):
        raise ValueError("Independent journal head required")
    if (not isinstance(output_name, str) or Path(output_name).is_absolute()
            or ".." in Path(output_name).parts or "\\" in output_name):
        raise ValueError("Repository-relative output required")
    output = (root / output_name).resolve()
    if not output.is_relative_to(root.resolve()) or not output.parent.is_dir():
        raise ValueError("Output outside protected checkout")
    report = load(Path(report_path))
    uri = Path(database).resolve().as_uri() + "?mode=ro"
    with closing(sqlite3.connect(uri, uri=True, timeout=15)) as db:
        head, entries = read_chain(db)
    if not entries or head != expected_head:
        raise ValueError("Journal checkpoint mismatch")
    entry = entries[-1]
    if not isinstance(report, dict) or not isinstance(report.get("journal"), dict):
        raise ValueError("Malformed intake report")
    candidate = report.get("candidateEvidenceForReview")
    if (report.get("status") != "VERIFIED_FOR_INTAKE"
            or report.get("journal", {}).get("sha256") != head
            or report["journal"].get("sequence") != len(entries)
            or report.get("records") != entry["context"].get("records")
            or report.get("transitions") != entry.get("transitions")
            or not isinstance(candidate, dict)
            or hashlib.sha256(canonical(candidate)).hexdigest() != entry["context"].get("candidateEvidenceSha256")):
        raise ValueError("Report or evidence candidate differs from journal")
    with output.open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(candidate, stream, indent=2, ensure_ascii=False, allow_nan=False)
        stream.write("\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("report", "database", "journal-head", "output"):
        parser.add_argument("--" + name, required=True)
    args = parser.parse_args()
    try:
        export_candidate(ROOT, args.report, args.database, args.journal_head, args.output)
    except (ValueError, KeyError, TypeError, OSError, sqlite3.Error):
        print("REJECTED: candidate export or journal verification failed")
        return 1
    print("CANDIDATE_EXPORTED_FOR_REVIEW")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
