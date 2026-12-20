"""Check traceability references against the current repository."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / 'docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md'


def main():
    text = DOC.read_text(encoding='utf-8-sig')
    tests = {p.stem for p in (ROOT / 'backend/src/test').rglob('*.java')}
    names = set(re.findall(r'\b[A-Z][A-Za-z0-9]+Test\b', text))
    missing = sorted(names - tests)
    for target in re.findall(r'\[[^\]]*\]\(([^)]+)\)', text):
        target = target.split('#')[0]
        if target and not (DOC.parent / target).exists():
            missing.append(target)
    rows = [line for line in text.splitlines() if line.startswith('| ') and line.count('|') == 7]
    if len(rows) < 20 or missing:
        raise ValueError(f'Traceability incomplete: rows={len(rows)}, missing={missing}')
    print(f'Verified {len(names)} test class references and {len(rows)-2} requirement rows')


if __name__ == '__main__':
    main()
