"""Build the WP11 review index without assigning owner dispositions."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "docs/closure/visual-review.json"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    items = []
    directory = ROOT / "docs/evidence/wp11-20261218-integrity"
    manifest = json.loads((directory / "manifest.json").read_text(encoding="utf-8-sig"))
    for capture in manifest["captures"]:
        path = directory / capture["file"]
        assert digest(path).lower() == capture["sha256"].lower()
        name = path.name
        if name.startswith("matrix-"):
            screen, width = name.removeprefix("matrix-").removesuffix(".png").rsplit("-", 1)
            viewport = {"width": int(width), "height": {"390": 844, "900": 900, "1440": 960}[width]}
            state = screen.split("-")[-1]
            expected = {
                "workspace": "Sample workspace clearly identifies its illustrative scope and keeps navigation and controls reachable.",
                "materials": "Materials heading, quantities and sample limitations are readable.",
                "validation": "Review findings and their sample status are readable.",
                "instructions": "Instruction steps and sample status are readable.",
                "export": "Export preview clearly communicates unavailable or gated actions.",
                "dashboard": "Project heading, search and creation navigation remain reachable.",
                "project": "Project creation fields and actions fit the viewport.",
                "auth": "Sign-in fields have visible labels and reachable actions.",
                "entry": "Studio entry identifies the available calculation workflow and keeps its action reachable.",
            }.get(state, "Review heading, labels, actions and navigation.")
            expected += " The main landmark remains visible without horizontal overflow."
        else:
            screen = capture["state"]
            viewport = capture["viewport"]
            expected = "Review the recorded state, its labels, available actions and visible feedback."
        items.append({"id": "archive-" + name.removesuffix(".png"), "screen": screen,
                      "viewport": viewport, "evidence": str(path.relative_to(ROOT)).replace("\\", "/"),
                      "sha256": digest(path), "sourceIdentity": manifest["sourceIdentity"],
                      "scope": "historical capture; matrix viewport inferred from filename where metadata is malformed",
                      "expected": expected, "disposition": "PENDING", "reviewer": None,
                      "reviewedAt": None, "notes": None})
    current = ROOT / "docs/evidence/acceptance-gates-20261219/brick-caption"
    captures = json.loads((current / "captures.json").read_text(encoding="utf-8-sig"))
    for capture in captures["captures"]:
        path = current / capture["file"]
        assert digest(path).lower() == capture["sha256"].lower()
        items.append({"id": "current-" + path.stem, "screen": "Brick sample caption",
                      "viewport": capture["viewport"], "evidence": str(path.relative_to(ROOT)).replace("\\", "/"),
                      "sha256": digest(path), "scope": "current prototype capture",
                      "sourceIdentity": "source-set-sha256:6f40ab1a7f28befeb49164a4ef0784d45b6c6329d3a91423c238a4257575802f",
                      "expected": "Caption is readable and does not overlap canvas controls.",
                      "disposition": "PENDING", "reviewer": None, "reviewedAt": None, "notes": None})
    workflows = [
        ("account", "auth-flow.spec.ts", "Registration, verification, reset and session navigation remain usable."),
        ("projects", "brick-calculation.spec.ts", "Owner-scoped listing, detail and rename give clear feedback."),
        ("book", "book-calculation.spec.ts", "Both bindings support save, reopen, validation and export."),
        ("brick", "brick-calculation.spec.ts", "Catalogue, editing, read-only history and current export remain clear."),
        ("keyboard", "prototype.spec.ts", "Keyboard focus is visible and returns to the initiating control."),
        ("accessibility", "accessibility.spec.ts", "Automated accessibility checks pass on covered routes."),
        ("paper", "paper-disposable-api.spec.ts", "Disposable HTTP behavior is verified; general Paper workspace remains gated."),
    ]
    for key, filename, expected in workflows:
        path = ROOT / "frontend/tests" / filename
        items.append({"id": "workflow-" + key, "screen": key, "viewport": "as specified by test",
                      "evidence": str(path.relative_to(ROOT)).replace("\\", "/"), "sha256": digest(path),
                      "scope": "test source; execution evidence in campaign regression record",
                      "expected": expected, "disposition": "PENDING", "reviewer": None,
                      "reviewedAt": None, "notes": None})
    assert len({item["id"] for item in items}) == len(items)
    OUT.write_text(json.dumps({"schemaVersion": 1, "gate": "WP11", "status": "NOT_ACCEPTED",
                               "items": items}, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
